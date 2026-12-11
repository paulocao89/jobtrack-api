package com.paulocao.jobtrack.application;

import com.paulocao.jobtrack.user.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface JobApplicationRepository
        extends JpaRepository<JobApplication, Long>, JpaSpecificationExecutor<JobApplication> {

    /** Derived query: "find by id AND owner". Returns empty if it isn't this user's application. */
    Optional<JobApplication> findByIdAndOwner(Long id, AppUser owner);

    /** A hand-written JPQL query (JPQL talks about entities and fields, not tables and columns). */
    @Query("""
            select new com.paulocao.jobtrack.application.StatusCount(a.status, count(a))
            from JobApplication a
            where a.owner = :owner
            group by a.status
            """)
    List<StatusCount> countByStatus(@Param("owner") AppUser owner);
}
