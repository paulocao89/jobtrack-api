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

    /** Empty if the application doesn't exist or belongs to another user. */
    Optional<JobApplication> findByIdAndOwner(Long id, AppUser owner);

    /** Counts per status in one query; statuses with no applications are absent from the result. */
    @Query("""
            select new com.paulocao.jobtrack.application.StatusCount(a.status, count(a))
            from JobApplication a
            where a.owner = :owner
            group by a.status
            """)
    List<StatusCount> countByStatus(@Param("owner") AppUser owner);
}
