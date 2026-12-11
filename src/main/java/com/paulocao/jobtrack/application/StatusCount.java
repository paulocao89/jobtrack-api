package com.paulocao.jobtrack.application;

/** One row of the "count applications per status" query. */
public record StatusCount(ApplicationStatus status, Long total) {
}
