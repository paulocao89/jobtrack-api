/*
 * JobTrack front end: plain JavaScript, no build step.
 * Talks to the Spring Boot API with fetch() and a JWT in the Authorization header.
 * User-entered text is always inserted with textContent (never innerHTML) to prevent XSS.
 */
(() => {
    "use strict";

    // ---------- constants ----------

    const STAGES = [
        { value: "WISHLIST", label: "Wishlist" },
        { value: "APPLIED", label: "Applied" },
        { value: "ONLINE_ASSESSMENT", label: "Online assessment" },
        { value: "INTERVIEWING", label: "Interviewing" },
        { value: "OFFER", label: "Offer" },
        { value: "REJECTED", label: "Rejected" },
        { value: "WITHDRAWN", label: "Withdrawn" },
    ];
    const stageLabel = (value) => (STAGES.find((s) => s.value === value) || { label: value }).label;
    const PAGE_SIZE = 10;
    const MAX_STAMPS = 96; // past this, one stamp stands for several applications
    const STORAGE_KEY = "jobtrack.session";

    // ---------- state ----------

    const state = {
        token: null,
        username: null,
        authMode: "signin", // or "register"
        filterStatus: null, // null = all stages
        search: "",
        sort: "createdAt,desc",
        page: 0,
        totalPages: 0,
        stats: null,
        editingId: null,
        pendingDelete: null,
        sheetShown: false,
    };

    const $ = (id) => document.getElementById(id);

    // ---------- session storage (wrapped: storage can be blocked) ----------

    function saveSession() {
        try {
            localStorage.setItem(STORAGE_KEY, JSON.stringify({ token: state.token, username: state.username }));
        } catch (e) { /* storage unavailable: session lasts until the tab closes */ }
    }

    function loadSession() {
        try {
            const saved = JSON.parse(localStorage.getItem(STORAGE_KEY) || "null");
            if (saved && saved.token) {
                state.token = saved.token;
                state.username = saved.username;
            }
        } catch (e) { /* ignore */ }
    }

    function clearSession() {
        state.token = null;
        state.username = null;
        try { localStorage.removeItem(STORAGE_KEY); } catch (e) { /* ignore */ }
    }

    // ---------- API helper ----------

    class ApiError extends Error {
        constructor(status, body) {
            super((body && (body.detail || body.title)) || `Request failed (${status})`);
            this.status = status;
            this.body = body;
        }
    }

    async function api(path, { method = "GET", body } = {}) {
        const headers = { Accept: "application/json" };
        if (body !== undefined) headers["Content-Type"] = "application/json";
        if (state.token) headers.Authorization = `Bearer ${state.token}`;

        let res;
        try {
            res = await fetch(path, { method, headers, body: body !== undefined ? JSON.stringify(body) : undefined });
        } catch (e) {
            throw new ApiError(0, { detail: "Can't reach the server. Check that the app is running, then try again." });
        }

        if (res.status === 401 && state.token) {
            signOut("Your session expired. Sign in again to continue.");
            throw new ApiError(401, null);
        }
        if (res.status === 204) return null;

        const data = await res.json().catch(() => null);
        if (!res.ok) throw new ApiError(res.status, data);
        return data;
    }

    // ---------- toasts ----------

    function toast(message, isError = false) {
        const el = document.createElement("div");
        el.className = "toast" + (isError ? " toast--error" : "");
        el.textContent = message;
        $("toasts").append(el);
        setTimeout(() => el.remove(), isError ? 6000 : 3500);
    }

    // ---------- field errors ----------

    function setFieldError(inputId, message) {
        const input = $(inputId);
        const error = $(inputId + "-error");
        if (error) error.textContent = message || "";
        if (input) input.setAttribute("aria-invalid", message ? "true" : "false");
    }

    function clearErrors(form) {
        form.querySelectorAll(".field-error, .form-error").forEach((el) => (el.textContent = ""));
        form.querySelectorAll("[aria-invalid]").forEach((el) => el.setAttribute("aria-invalid", "false"));
    }

    function capitalize(text) {
        return text ? text.charAt(0).toUpperCase() + text.slice(1) : text;
    }

    // Shows server-side validation errors ({ errors: { field: message } }) next to each field.
    function showServerFieldErrors(err, prefix, formErrorId) {
        const fieldErrors = err.body && err.body.errors;
        if (fieldErrors) {
            let first = null;
            Object.entries(fieldErrors).forEach(([field, message]) => {
                const id = prefix + field;
                if ($(id)) {
                    setFieldError(id, capitalize(message) + ".");
                    first = first || $(id);
                }
            });
            if (first) {
                first.focus();
                return;
            }
        }
        $(formErrorId).textContent = err.message;
    }

    // ---------- view switching ----------

    function showView() {
        const signedIn = Boolean(state.token);
        $("auth-view").hidden = signedIn;
        $("app-view").hidden = !signedIn;
        document.querySelector(".skip-link").setAttribute("href", signedIn ? "#main-app" : "#main");
        document.title = signedIn ? "Your pipeline – JobTrack" : "Sign in – JobTrack";
        if (signedIn) {
            $("current-user").textContent = state.username || "";
            refresh();
        } else {
            setAuthMode(state.authMode);
        }
    }

    function signOut(message) {
        clearSession();
        state.filterStatus = null;
        state.search = "";
        state.page = 0;
        state.sheetShown = false; // the next person to sign in gets the stamps arriving too
        $("search").value = "";
        showView();
        if (message) $("auth-error").textContent = message;
        $("auth-username").focus();
    }

    // ---------- auth ----------

    function setAuthMode(mode) {
        state.authMode = mode;
        const register = mode === "register";
        $("tab-signin").setAttribute("aria-selected", String(!register));
        $("tab-register").setAttribute("aria-selected", String(register));
        $("tab-signin").tabIndex = register ? -1 : 0;
        $("tab-register").tabIndex = register ? 0 : -1;
        $("auth-tabpanel").setAttribute("aria-labelledby", register ? "tab-register" : "tab-signin");
        $("auth-submit").textContent = register ? "Create account" : "Sign in";
        $("auth-password").setAttribute("autocomplete", register ? "new-password" : "current-password");
        $("auth-password-hint").hidden = !register;
        clearErrors($("auth-form"));
    }

    function validateAuth(username, password) {
        let ok = true;
        if (!username) {
            setFieldError("auth-username", "Enter your username.");
            ok = false;
        } else if (state.authMode === "register" && !/^[a-zA-Z0-9._-]{3,50}$/.test(username)) {
            setFieldError("auth-username", "Use 3 to 50 letters, numbers, dots, dashes or underscores.");
            ok = false;
        }
        if (!password) {
            setFieldError("auth-password", "Enter your password.");
            ok = false;
        } else if (state.authMode === "register" && password.length < 8) {
            setFieldError("auth-password", "Use at least 8 characters.");
            ok = false;
        }
        return ok;
    }

    async function onAuthSubmit(event) {
        event.preventDefault();
        const form = $("auth-form");
        clearErrors(form);
        const username = $("auth-username").value.trim();
        const password = $("auth-password").value;
        if (!validateAuth(username, password)) {
            form.querySelector('[aria-invalid="true"]').focus();
            return;
        }

        const register = state.authMode === "register";
        const button = $("auth-submit");
        button.disabled = true;
        try {
            const data = await api(register ? "/api/auth/register" : "/api/auth/login", {
                method: "POST",
                body: { username, password },
            });
            state.token = data.token;
            state.username = username;
            saveSession();
            $("auth-password").value = "";
            showView();
            $("pipeline-title").focus();
            toast(register ? `Account created. Welcome, ${username}.` : `Signed in as ${username}.`);
        } catch (err) {
            if (err.status === 409) setFieldError("auth-username", "That username is taken. Try another one.");
            else if (err.status === 401) $("auth-error").textContent = "Username or password is incorrect.";
            else showServerFieldErrors(err, "auth-", "auth-error");
        } finally {
            button.disabled = false;
        }
    }

    function onAuthTabKey(event) {
        if (event.key === "ArrowRight" || event.key === "ArrowLeft") {
            const next = state.authMode === "signin" ? "register" : "signin";
            setAuthMode(next);
            $(next === "register" ? "tab-register" : "tab-signin").focus();
        }
    }

    // ---------- data loading ----------

    async function refresh() {
        await Promise.all([loadStats(), loadApplications()]);
    }

    async function loadStats() {
        try {
            state.stats = await api("/api/applications/stats");
            renderPipeline();
        } catch (err) {
            if (err.status !== 401) toast(err.message, true);
        }
    }

    async function loadApplications() {
        const params = new URLSearchParams({ page: state.page, size: PAGE_SIZE, sort: state.sort });
        if (state.filterStatus) params.set("status", state.filterStatus);
        if (state.search) params.set("company", state.search);

        const table = $("app-table");
        table.setAttribute("aria-busy", "true");
        try {
            const page = await api(`/api/applications?${params}`);
            // If we deleted the last item on a later page, step back a page.
            if (page.content.length === 0 && state.page > 0 && page.totalPages > 0) {
                state.page = page.totalPages - 1;
                return loadApplications();
            }
            state.totalPages = page.totalPages;
            renderRows(page);
        } catch (err) {
            if (err.status !== 401) toast(err.message, true);
        } finally {
            table.setAttribute("aria-busy", "false");
        }
    }

    // ---------- rendering: pipeline ----------

    function percentText(value) {
        return `${Number.isInteger(value) ? value : value.toFixed(1)}%`;
    }

    function renderPipeline() {
        const stats = state.stats;
        if (!stats) return;

        // summary sentence
        const summary = $("pipeline-summary");
        summary.textContent = "";
        if (stats.total === 0) {
            summary.textContent = "Nothing tracked yet. Add an application and your pipeline will fill in here.";
        } else if (stats.submitted === 0) {
            summary.textContent = `${stats.total} saved to your wishlist. Once you apply, your response rate will show here.`;
        } else {
            const count = (...values) => values.reduce((sum, v) => sum + (stats.byStatus[v] || 0), 0);
            // same definitions as the backend's ApplicationStatus.RESPONDED / REACHED_INTERVIEW
            const responded = count("ONLINE_ASSESSMENT", "INTERVIEWING", "OFFER", "REJECTED");
            const interviews = count("INTERVIEWING", "OFFER");
            const strong = (text) => {
                const el = document.createElement("strong");
                el.textContent = text;
                return el;
            };
            summary.append(
                `${responded} of ${stats.submitted} submitted ${stats.submitted === 1 ? "application" : "applications"} heard back (`,
                strong(percentText(stats.responseRatePercent)),
                `), and ${interviews} reached an interview (`,
                strong(percentText(stats.interviewRatePercent)),
                ")."
            );
        }

        // stamp sheet: one stamp per application, grouped by stage in pipeline order
        const sheet = $("stamp-sheet");
        sheet.textContent = "";
        const perStamp = Math.max(1, Math.ceil(stats.total / MAX_STAMPS));
        let index = 0;
        STAGES.forEach((stage) => {
            const stamps = Math.ceil((stats.byStatus[stage.value] || 0) / perStamp);
            for (let i = 0; i < stamps; i++) {
                const stamp = document.createElement("span");
                stamp.className = "stamp" + (i === 0 ? " stamp--first" : "");
                stamp.dataset.status = stage.value;
                stamp.style.setProperty("--i", String(Math.min(index++, 40)));
                sheet.append(stamp);
            }
        });
        if (stats.total === 0) {
            for (let i = 0; i < 6; i++) {
                const blank = document.createElement("span");
                blank.className = "stamp stamp--blank";
                sheet.append(blank);
            }
        }
        sheet.classList.toggle("stamp-sheet--dense", index > 24);
        $("sheet-note").textContent = perStamp > 1 ? `Each stamp stands for up to ${perStamp} applications.` : "";

        // postmarks carry the two rates (the sentence above says the same for screen readers)
        $("postmarks").hidden = stats.submitted === 0;
        $("pm-response").textContent = percentText(stats.responseRatePercent);
        $("pm-interview").textContent = percentText(stats.interviewRatePercent);

        // the stamps arrive once per visit, not on every refresh
        if (!state.sheetShown && stats.total > 0) {
            state.sheetShown = true;
            const wrap = $("sheet-wrap");
            wrap.classList.add("is-arriving");
            setTimeout(() => wrap.classList.remove("is-arriving"), 2200);
        }

        // filter tabs
        const tabs = $("stage-tabs");
        tabs.textContent = "";
        tabs.append(stageTab(null, "All", stats.total));
        STAGES.forEach((stage) => {
            const count = stats.byStatus[stage.value] || 0;
            // hide empty stages, unless it's the filter currently in use
            if (count > 0 || state.filterStatus === stage.value) tabs.append(stageTab(stage.value, stage.label, count));
        });
    }

    function stageTab(value, label, count) {
        const button = document.createElement("button");
        button.type = "button";
        button.className = "stage-tab";
        button.setAttribute("aria-pressed", String(state.filterStatus === value));
        if (value) {
            button.dataset.status = value;
            button.append(miniStamp(value));
        }
        const name = document.createElement("span");
        name.textContent = label;
        const num = document.createElement("span");
        num.className = "count";
        num.textContent = String(count);
        button.append(name, num);
        button.addEventListener("click", () => {
            state.filterStatus = value;
            state.page = 0;
            renderPipeline();
            loadApplications();
        });
        return button;
    }

    // ---------- rendering: list ----------

    function formatDate(iso) {
        if (!iso) return "Not applied yet";
        const [y, m, d] = iso.split("-").map(Number);
        return new Date(y, m - 1, d).toLocaleDateString(undefined, { month: "short", day: "numeric", year: "numeric" });
    }

    function isSafeUrl(url) {
        return typeof url === "string" && /^https?:\/\//i.test(url);
    }

    function renderRows(page) {
        const tbody = $("app-rows");
        tbody.textContent = "";

        page.content.forEach((app) => tbody.append(renderRow(app)));

        const empty = page.totalElements === 0;
        $("app-table").parentElement.hidden = empty;
        $("empty-state").hidden = !empty;
        if (empty) {
            const filtered = Boolean(state.filterStatus || state.search);
            $("empty-message").textContent = filtered
                ? "No applications match these filters."
                : "No applications yet. Add one you've sent, or one you're planning to send.";
            $("empty-action").textContent = filtered ? "Show all applications" : "Add application";
            $("empty-action").dataset.action = filtered ? "clear" : "add";
        }

        $("pager").hidden = page.totalPages <= 1;
        $("page-info").textContent = `Page ${page.page + 1} of ${Math.max(page.totalPages, 1)}`;
        $("prev-page").disabled = page.page === 0;
        $("next-page").disabled = page.page + 1 >= page.totalPages;

        $("list-status").textContent = `Showing ${page.content.length} of ${page.totalElements} applications.`;
    }

    function renderRow(app) {
        const tr = document.createElement("tr");
        tr.dataset.status = app.status;

        // company + role (+ notes)
        const tdCompany = document.createElement("td");
        tdCompany.className = "cell-company";
        let company;
        if (isSafeUrl(app.jobUrl)) {
            company = document.createElement("a");
            company.href = app.jobUrl;
            company.target = "_blank";
            company.rel = "noopener noreferrer";
            company.setAttribute("aria-label", `${app.company} (job posting, opens in a new tab)`);
        } else {
            company = document.createElement("span");
        }
        company.className = "company";
        company.textContent = app.company;
        const role = document.createElement("span");
        role.className = "role";
        role.textContent = app.role;
        tdCompany.append(company, role);
        if (app.notes) {
            const notes = document.createElement("span");
            notes.className = "notes";
            notes.textContent = app.notes;
            notes.title = app.notes;
            tdCompany.append(notes);
        }

        const tdLocation = document.createElement("td");
        tdLocation.dataset.label = "Location";
        tdLocation.textContent = app.location || "—";
        if (!app.location) tdLocation.classList.add("muted");

        const tdApplied = document.createElement("td");
        tdApplied.dataset.label = "Applied";
        tdApplied.textContent = formatDate(app.appliedDate);
        if (!app.appliedDate) tdApplied.classList.add("muted");

        // inline stage change
        const tdStage = document.createElement("td");
        tdStage.dataset.label = "Stage";
        tdStage.className = "cell-stage";
        const select = stageSelect(app.status);
        select.className = "stage-select";
        select.dataset.status = app.status;
        select.id = `stage-${app.id}`;
        const selectLabel = document.createElement("label");
        selectLabel.className = "visually-hidden";
        selectLabel.htmlFor = select.id;
        selectLabel.textContent = `Stage for ${app.company}, ${app.role}`;
        select.addEventListener("change", () => changeStage(app, select));
        tdStage.append(miniStamp(app.status), selectLabel, select);

        const tdActions = document.createElement("td");
        tdActions.className = "cell-actions";
        const edit = document.createElement("button");
        edit.type = "button";
        edit.className = "link-btn";
        edit.textContent = "Edit";
        edit.setAttribute("aria-label", `Edit ${app.company}, ${app.role}`);
        edit.addEventListener("click", () => openEditor(app));
        const del = document.createElement("button");
        del.type = "button";
        del.className = "link-btn link-btn--danger";
        del.textContent = "Delete";
        del.setAttribute("aria-label", `Delete ${app.company}, ${app.role}`);
        del.addEventListener("click", () => confirmDelete(app));
        tdActions.append(edit, " ", del);

        tr.append(tdCompany, tdLocation, tdApplied, tdStage, tdActions);
        return tr;
    }

    function miniStamp(status) {
        const stamp = document.createElement("span");
        stamp.className = "mini-stamp";
        stamp.dataset.status = status;
        stamp.setAttribute("aria-hidden", "true");
        return stamp;
    }

    function stageSelect(selected) {
        const select = document.createElement("select");
        STAGES.forEach((stage) => {
            const option = document.createElement("option");
            option.value = stage.value;
            option.textContent = stage.label;
            option.selected = stage.value === selected;
            select.append(option);
        });
        return select;
    }

    // ---------- actions ----------

    async function changeStage(app, select) {
        const newStatus = select.value;
        select.disabled = true;
        try {
            await api(`/api/applications/${app.id}/status`, { method: "PATCH", body: { status: newStatus } });
            toast(`Moved ${app.company} to ${stageLabel(newStatus)}.`);
            await refresh();
            const again = $(`stage-${app.id}`);
            if (again) again.focus();
        } catch (err) {
            select.value = app.status;
            if (err.status !== 401) toast(err.message, true);
        } finally {
            select.disabled = false;
        }
    }

    function openEditor(app) {
        const form = $("app-form");
        form.reset();
        clearErrors(form);
        state.editingId = app ? app.id : null;

        $("app-dialog-title").textContent = app ? "Edit application" : "Add application";
        $("app-save").textContent = app ? "Save changes" : "Add application";
        $("f-appliedDate").max = new Date().toLocaleDateString("en-CA"); // YYYY-MM-DD in local time

        if (app) {
            $("f-company").value = app.company;
            $("f-role").value = app.role;
            $("f-location").value = app.location || "";
            $("f-status").value = app.status;
            $("f-appliedDate").value = app.appliedDate || "";
            $("f-jobUrl").value = app.jobUrl || "";
            $("f-notes").value = app.notes || "";
        } else {
            $("f-status").value = "APPLIED";
        }

        $("app-dialog").showModal();
        $("f-company").focus();
    }

    function readAppForm() {
        const value = (id) => $(id).value.trim();
        return {
            company: value("f-company"),
            role: value("f-role"),
            location: value("f-location") || null,
            status: $("f-status").value,
            appliedDate: $("f-appliedDate").value || null,
            jobUrl: value("f-jobUrl") || null,
            notes: value("f-notes") || null,
        };
    }

    function validateAppForm(data) {
        let ok = true;
        if (!data.company) { setFieldError("f-company", "Enter the company name."); ok = false; }
        if (!data.role) { setFieldError("f-role", "Enter the role you applied for."); ok = false; }
        if (data.jobUrl && !isSafeUrl(data.jobUrl)) {
            setFieldError("f-jobUrl", "Enter a full link that starts with https://");
            ok = false;
        }
        if (data.appliedDate && data.appliedDate > $("f-appliedDate").max) {
            setFieldError("f-appliedDate", "The date can't be in the future.");
            ok = false;
        }
        return ok;
    }

    async function onAppSubmit(event) {
        event.preventDefault();
        const form = $("app-form");
        clearErrors(form);
        const data = readAppForm();
        if (!validateAppForm(data)) {
            form.querySelector('[aria-invalid="true"]').focus();
            return;
        }

        const editing = state.editingId !== null;
        const button = $("app-save");
        button.disabled = true;
        try {
            await api(editing ? `/api/applications/${state.editingId}` : "/api/applications", {
                method: editing ? "PUT" : "POST",
                body: data,
            });
            $("app-dialog").close();
            toast(editing ? `Saved changes to ${data.company}.` : `Added ${data.company}.`);
            if (!editing) state.page = 0;
            await refresh();
        } catch (err) {
            if (err.status !== 401) showServerFieldErrors(err, "f-", "app-form-error");
        } finally {
            button.disabled = false;
        }
    }

    function confirmDelete(app) {
        state.pendingDelete = app;
        $("delete-body").textContent = `${app.company}, ${app.role} will be removed from your pipeline. This can't be undone.`;
        $("delete-dialog").returnValue = ""; // so closing with Escape never reuses an old "confirm"
        $("delete-dialog").showModal();
    }

    async function onDeleteClose() {
        const app = state.pendingDelete;
        state.pendingDelete = null;
        if (!app || $("delete-dialog").returnValue !== "confirm") return;
        try {
            await api(`/api/applications/${app.id}`, { method: "DELETE" });
            toast(`Deleted ${app.company}.`);
            await refresh();
            $("add-application").focus();
        } catch (err) {
            if (err.status !== 401) toast(err.message, true);
        }
    }

    // ---------- wiring ----------

    function debounce(fn, ms) {
        let timer;
        return (...args) => {
            clearTimeout(timer);
            timer = setTimeout(() => fn(...args), ms);
        };
    }

    function init() {
        // stage options in the editor
        const fStatus = $("f-status");
        STAGES.forEach((stage) => {
            const option = document.createElement("option");
            option.value = stage.value;
            option.textContent = stage.label;
            fStatus.append(option);
        });

        $("tab-signin").addEventListener("click", () => setAuthMode("signin"));
        $("tab-register").addEventListener("click", () => setAuthMode("register"));
        $("tab-signin").addEventListener("keydown", onAuthTabKey);
        $("tab-register").addEventListener("keydown", onAuthTabKey);
        $("auth-form").addEventListener("submit", onAuthSubmit);
        $("sign-out").addEventListener("click", () => signOut());

        $("add-application").addEventListener("click", () => openEditor(null));
        $("app-form").addEventListener("submit", onAppSubmit);
        $("app-cancel").addEventListener("click", () => $("app-dialog").close());
        $("delete-dialog").addEventListener("close", onDeleteClose);

        $("search").addEventListener("input", debounce((e) => {
            state.search = e.target.value.trim();
            state.page = 0;
            loadApplications();
        }, 250));
        $("sort").addEventListener("change", (e) => {
            state.sort = e.target.value;
            state.page = 0;
            loadApplications();
        });
        $("prev-page").addEventListener("click", () => { state.page -= 1; loadApplications(); });
        $("next-page").addEventListener("click", () => { state.page += 1; loadApplications(); });
        $("empty-action").addEventListener("click", (e) => {
            if (e.target.dataset.action === "add") {
                openEditor(null);
            } else {
                state.filterStatus = null;
                state.search = "";
                $("search").value = "";
                renderPipeline();
                loadApplications();
            }
        });

        $("pipeline-title").tabIndex = -1; // lets us move focus here after sign-in

        loadSession();
        showView();
    }

    document.addEventListener("DOMContentLoaded", init);
})();
