package com.paulocao.jobtrack.application;

import com.paulocao.jobtrack.user.AppUser;
import org.springframework.data.jpa.domain.Specification;

/**
 * Reusable query pieces. Specifications let us build a WHERE clause from
 * whichever filters the caller actually sent, without writing a separate
 * query for every combination.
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
