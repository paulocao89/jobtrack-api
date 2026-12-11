package com.paulocao.jobtrack.application;

import com.paulocao.jobtrack.user.AppUser;
import org.springframework.data.jpa.domain.Specification;

/**
 * Optional list filters, combined according to which ones the caller sent.
 */
public final class JobApplicationSpecs {

    private JobApplicationSpecs() {
    }

    public static Specification<JobApplication> ownedBy(AppUser owner) {
        return (root, query, cb) -> cb.equal(root.get("owner"), owner);
    }

    public static Specification<JobApplication> hasStatus(ApplicationStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    public static Specification<JobApplication> companyContains(String text) {
        String pattern = "%" + text.trim().toLowerCase() + "%";
        return (root, query, cb) -> cb.like(cb.lower(root.<String>get("company")), pattern);
    }
}
