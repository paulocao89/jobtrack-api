package com.paulocao.jobtrack.application;

import com.paulocao.jobtrack.application.ApplicationDtos.JobApplicationRequest;
import com.paulocao.jobtrack.application.ApplicationDtos.JobApplicationResponse;
import com.paulocao.jobtrack.application.ApplicationDtos.StatsResponse;
import com.paulocao.jobtrack.common.BadRequestException;
import com.paulocao.jobtrack.common.NotFoundException;
import com.paulocao.jobtrack.common.PageResponse;
import com.paulocao.jobtrack.user.AppUser;
import com.paulocao.jobtrack.user.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static com.paulocao.jobtrack.application.JobApplicationSpecs.companyContains;
import static com.paulocao.jobtrack.application.JobApplicationSpecs.hasStatus;
import static com.paulocao.jobtrack.application.JobApplicationSpecs.ownedBy;

/**
 * The business logic layer. Controllers stay thin (HTTP in, HTTP out) and
 * all the rules live here, which also makes them easy to unit test.
 */
@Service
public class JobApplicationService {

    private final JobApplicationRepository applications;
    private final UserRepository users;
    private final Clock clock;

    public JobApplicationService(JobApplicationRepository applications, UserRepository users, Clock clock) {
        this.applications = applications;
        this.users = users;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<JobApplicationResponse> list(String username, ApplicationStatus status,
                                                     String company, Pageable pageable) {
        validateSort(pageable);
        AppUser owner = requireUser(username);

        Specification<JobApplication> spec = ownedBy(owner);
        if (status != null) {
            spec = spec.and(hasStatus(status));
        }
        if (company != null && !company.isBlank()) {
            spec = spec.and(companyContains(company));
        }

        return PageResponse.from(applications.findAll(spec, pageable).map(JobApplicationResponse::from));
    }

    @Transactional(readOnly = true)
    public JobApplicationResponse get(String username, Long id) {
        return JobApplicationResponse.from(requireOwned(requireUser(username), id));
    }

    @Transactional
    public JobApplicationResponse create(String username, JobApplicationRequest request) {
        JobApplication application = new JobApplication(requireUser(username));
        apply(request, application);
        return JobApplicationResponse.from(applications.save(application));
    }

    @Transactional
    public JobApplicationResponse update(String username, Long id, JobApplicationRequest request) {
        JobApplication application = requireOwned(requireUser(username), id);
        apply(request, application);
        // No save() needed: the entity is "managed", so Hibernate detects the changes ("dirty checking")
        // and writes them on commit. We flush early only so updatedAt is filled in for the response.
        applications.flush();
        return JobApplicationResponse.from(application);
    }

    @Transactional
    public JobApplicationResponse updateStatus(String username, Long id, ApplicationStatus status) {
        JobApplication application = requireOwned(requireUser(username), id);
        application.setStatus(status);
        fillAppliedDateIfMissing(application);
        applications.flush();
        return JobApplicationResponse.from(application);
    }

    @Transactional
    public void delete(String username, Long id) {
        applications.delete(requireOwned(requireUser(username), id));
    }

    @Transactional(readOnly = true)
    public StatsResponse stats(String username) {
        List<StatusCount> rows = applications.countByStatus(requireUser(username));
        return buildStats(rows);
    }

    /** Pure calculation, kept separate (and package-private) so it's simple to unit test. */
    static StatsResponse buildStats(List<StatusCount> rows) {
        Map<ApplicationStatus, Long> byStatus = new EnumMap<>(ApplicationStatus.class);
        for (ApplicationStatus s : ApplicationStatus.values()) {
            byStatus.put(s, 0L);
        }
        rows.forEach(row -> byStatus.put(row.status(), row.total()));

        long total = byStatus.values().stream().mapToLong(Long::longValue).sum();
        long submitted = total - byStatus.get(ApplicationStatus.WISHLIST);
        long responded = sum(byStatus, ApplicationStatus.RESPONDED);
        long interviews = sum(byStatus, ApplicationStatus.REACHED_INTERVIEW);

        return new StatsResponse(total, submitted, byStatus,
                percent(responded, submitted), percent(interviews, submitted));
    }

    // ---------- helpers ----------

    /** Only allow sorting on known fields, so clients can't sort by (or probe) internal ones like "owner". */
    private static final Set<String> SORTABLE =
            Set.of("createdAt", "updatedAt", "appliedDate", "company", "role", "status");

    private static void validateSort(Pageable pageable) {
        for (Sort.Order order : pageable.getSort()) {
            if (!SORTABLE.contains(order.getProperty())) {
                throw new BadRequestException("Cannot sort by '" + order.getProperty()
                        + "'. Allowed: " + String.join(", ", new TreeSet<>(SORTABLE)));
            }
        }
    }

    private void apply(JobApplicationRequest request, JobApplication application) {
        application.setCompany(request.company().trim());
        application.setRole(request.role().trim());
        application.setLocation(request.location());
        application.setStatus(request.status() != null ? request.status() : ApplicationStatus.APPLIED);
        application.setAppliedDate(request.appliedDate());
        application.setJobUrl(request.jobUrl());
        application.setNotes(request.notes());
        fillAppliedDateIfMissing(application);
    }

    /** Anything past WISHLIST has been applied to; if no date was given, assume today. */
    private void fillAppliedDateIfMissing(JobApplication application) {
        if (application.getStatus() != ApplicationStatus.WISHLIST && application.getAppliedDate() == null) {
            application.setAppliedDate(LocalDate.now(clock));
        }
    }

    private AppUser requireUser(String username) {
        return users.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    /**
     * Returns 404 (not 403) for someone else's application, so the API never
     * reveals whether an id exists for another user.
     */
    private JobApplication requireOwned(AppUser owner, Long id) {
        return applications.findByIdAndOwner(id, owner)
                .orElseThrow(() -> new NotFoundException("Application " + id + " not found"));
    }

    private static long sum(Map<ApplicationStatus, Long> byStatus, Iterable<ApplicationStatus> statuses) {
        long sum = 0;
        for (ApplicationStatus s : statuses) {
            sum += byStatus.get(s);
        }
        return sum;
    }

    private static double percent(long part, long whole) {
        if (whole == 0) {
            return 0.0;
        }
        return Math.round(part * 1000.0 / whole) / 10.0; // one decimal place, e.g. 33.3
    }
}
