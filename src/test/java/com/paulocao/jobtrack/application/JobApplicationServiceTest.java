package com.paulocao.jobtrack.application;

import com.paulocao.jobtrack.application.ApplicationDtos.JobApplicationRequest;
import com.paulocao.jobtrack.application.ApplicationDtos.JobApplicationResponse;
import com.paulocao.jobtrack.application.ApplicationDtos.StatsResponse;
import com.paulocao.jobtrack.common.NotFoundException;
import com.paulocao.jobtrack.user.AppUser;
import com.paulocao.jobtrack.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;

/**
 * Unit tests: no Spring, no database. Mockito fakes the repositories so we
 * test only the service's own logic, and the tests run in milliseconds.
 */
@ExtendWith(MockitoExtension.class)
class JobApplicationServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 10);

    @Mock
    private JobApplicationRepository applications;

    @Mock
    private UserRepository users;

    private JobApplicationService service;
    private final AppUser paulo = new AppUser("paulo", "hash");

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
        service = new JobApplicationService(applications, users, fixedClock);
    }

    @Test
    void createDefaultsToAppliedTodayWhenStatusAndDateMissing() {
        when(users.findByUsername("paulo")).thenReturn(Optional.of(paulo));
        when(applications.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

        JobApplicationResponse result = service.create("paulo",
                new JobApplicationRequest("  IBM ", "Software Engineer", "Austin, TX", null, null, null, null));

        assertThat(result.company()).isEqualTo("IBM");             // trimmed
        assertThat(result.status()).isEqualTo(ApplicationStatus.APPLIED);
        assertThat(result.appliedDate()).isEqualTo(TODAY);
    }

    @Test
    void wishlistItemsDoNotGetAnAppliedDate() {
        when(users.findByUsername("paulo")).thenReturn(Optional.of(paulo));
        when(applications.save(any(JobApplication.class))).thenAnswer(inv -> inv.getArgument(0));

        JobApplicationResponse result = service.create("paulo",
                new JobApplicationRequest("NVIDIA", "Hardware Engineer", null,
                        ApplicationStatus.WISHLIST, null, null, null));

        assertThat(result.appliedDate()).isNull();
    }

    @Test
    void gettingSomeoneElsesApplicationIsNotFound() {
        when(users.findByUsername("paulo")).thenReturn(Optional.of(paulo));
        when(applications.findByIdAndOwner(anyLong(), any(AppUser.class))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get("paulo", 42L))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("42");
    }

    @Test
    void statsCountEveryStatusAndComputeRates() {
        StatsResponse stats = JobApplicationService.buildStats(List.of(
                new StatusCount(ApplicationStatus.WISHLIST, 2L),
                new StatusCount(ApplicationStatus.APPLIED, 5L),
                new StatusCount(ApplicationStatus.INTERVIEWING, 2L),
                new StatusCount(ApplicationStatus.REJECTED, 3L)));

        assertThat(stats.total()).isEqualTo(12);
        assertThat(stats.submitted()).isEqualTo(10);               // wishlist excluded
        assertThat(stats.byStatus().get(ApplicationStatus.OFFER)).isZero(); // missing statuses show as 0
        assertThat(stats.responseRatePercent()).isEqualTo(50.0);  // (2 interviewing + 3 rejected) / 10
        assertThat(stats.interviewRatePercent()).isEqualTo(20.0); // 2 / 10
    }

    @Test
    void statsWithNoApplicationsDoNotDivideByZero() {
        StatsResponse stats = JobApplicationService.buildStats(List.of());

        assertThat(stats.total()).isZero();
        assertThat(stats.responseRatePercent()).isZero();
    }
}
