package com.paulocao.jobtrack.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

/**
 * DTOs (Data Transfer Objects) are what the API sends and receives.
 * Keeping them separate from the @Entity means we never leak internal fields
 * (like the owner's password hash) and can change the database freely.
 */
public final class ApplicationDtos {

    private ApplicationDtos() {
    }

    /** Body for create (POST) and full update (PUT). status is optional and defaults to APPLIED. */
    public record JobApplicationRequest(
            @NotBlank @Size(max = 120) String company,
            @NotBlank @Size(max = 120) String role,
            @Size(max = 120) String location,
            ApplicationStatus status,
            @PastOrPresent LocalDate appliedDate,
            @URL @Size(max = 500) String jobUrl,
            @Size(max = 2000) String notes) {
    }

    /** Body for PATCH /status: just move the application to a new stage. */
    public record StatusUpdateRequest(@NotNull ApplicationStatus status) {
    }

    public record JobApplicationResponse(
            Long id,
            String company,
            String role,
            String location,
            ApplicationStatus status,
            LocalDate appliedDate,
            String jobUrl,
            String notes,
            Instant createdAt,
            Instant updatedAt) {

        public static JobApplicationResponse from(JobApplication a) {
            return new JobApplicationResponse(
                    a.getId(), a.getCompany(), a.getRole(), a.getLocation(), a.getStatus(),
                    a.getAppliedDate(), a.getJobUrl(), a.getNotes(), a.getCreatedAt(), a.getUpdatedAt());
        }
    }

    /**
     * Summary numbers for the dashboard.
     * responseRatePercent  = responded / submitted
     * interviewRatePercent = reached interview / submitted
     * "submitted" means everything except WISHLIST.
     */
    public record StatsResponse(
            long total,
            long submitted,
            Map<ApplicationStatus, Long> byStatus,
            double responseRatePercent,
            double interviewRatePercent) {
    }
}
