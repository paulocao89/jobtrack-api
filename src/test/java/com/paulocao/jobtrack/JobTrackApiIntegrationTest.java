package com.paulocao.jobtrack;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests: start the whole app (security, controllers, JPA, H2)
 * and send real HTTP-style requests through MockMvc.
 */
@SpringBootTest
@AutoConfigureMockMvc
class JobTrackApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void fullFlowRegisterCreateFilterUpdateStatsDelete() throws Exception {
        String token = registerAndGetToken();

        String id = createApplication(token, "IBM", "APPLIED");
        createApplication(token, "Texas Instruments", "INTERVIEWING");
        createApplication(token, "NVIDIA", "WISHLIST");

        // list everything
        mvc.perform(get("/api/applications").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));

        // filter by status and by partial company name
        mvc.perform(get("/api/applications?status=INTERVIEWING").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].company").value("Texas Instruments"));
        mvc.perform(get("/api/applications?company=texas").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.totalElements").value(1));

        // move IBM to OFFER
        mvc.perform(patch("/api/applications/" + id + "/status")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"OFFER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OFFER"));

        // stats: 2 submitted (wishlist excluded), both got a response and an interview
        mvc.perform(get("/api/applications/stats").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.submitted").value(2))
                .andExpect(jsonPath("$.byStatus.OFFER").value(1))
                .andExpect(jsonPath("$.interviewRatePercent").value(100.0));

        // delete, then it's gone
        mvc.perform(delete("/api/applications/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/applications/" + id).header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void usersCannotSeeEachOthersApplications() throws Exception {
        String alice = registerAndGetToken();
        String bob = registerAndGetToken();
        String alicesId = createApplication(alice, "Amazon", "APPLIED");

        mvc.perform(get("/api/applications/" + alicesId).header("Authorization", bearer(bob)))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/applications").header("Authorization", bearer(bob)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void webInterfaceIsPublicButItsDataIsNot() throws Exception {
        mvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("JobTrack")));
        mvc.perform(get("/js/app.js"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/applications/stats"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthCheckIsPublicAndReportsUp() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void requestsWithoutTokenAreRejected() throws Exception {
        mvc.perform(get("/api/applications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidBodyReturnsFieldErrors() throws Exception {
        String token = registerAndGetToken();

        mvc.perform(post("/api/applications")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"company\":\"\",\"role\":\"SWE\",\"jobUrl\":\"not a url\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.company").exists())
                .andExpect(jsonPath("$.errors.jobUrl").exists());
    }

    @Test
    void sortingByUnknownFieldIsBadRequest() throws Exception {
        String token = registerAndGetToken();

        mvc.perform(get("/api/applications?sort=owner").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/applications?sort=company,asc").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    @Test
    void wrongPasswordIsUnauthorizedAndDuplicateUsernameIsConflict() throws Exception {
        String username = "user_" + UUID.randomUUID().toString().substring(0, 8);
        register(username).andExpect(status().isCreated());

        register(username).andExpect(status().isConflict());

        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ---------- helpers ----------

    private String registerAndGetToken() throws Exception {
        String username = "user_" + UUID.randomUUID().toString().substring(0, 8);
        MvcResult result = register(username)
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.token");
    }

    private org.springframework.test.web.servlet.ResultActions register(String username) throws Exception {
        return mvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"supersecret123\"}"));
    }

    private String createApplication(String token, String company, String status) throws Exception {
        String body = """
                {"company":"%s","role":"Software Engineer","status":"%s"}
                """.formatted(company, status);
        MvcResult result = mvc.perform(post("/api/applications")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/applications/")))
                .andReturn();
        Integer id = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        return String.valueOf(id);
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
