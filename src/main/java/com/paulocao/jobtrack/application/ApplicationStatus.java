package com.paulocao.jobtrack.application;

import java.util.EnumSet;
import java.util.Set;

/** Where an application stands in the hiring pipeline. */
public enum ApplicationStatus {
    WISHLIST,           // saved, not applied yet
    APPLIED,
    ONLINE_ASSESSMENT,
    INTERVIEWING,
    OFFER,
    REJECTED,
    WITHDRAWN;

    /** Statuses that mean the company responded in some way. */
    public static final Set<ApplicationStatus> RESPONDED =
            EnumSet.of(ONLINE_ASSESSMENT, INTERVIEWING, OFFER, REJECTED);

    /** Statuses that mean you got at least an interview. */
    public static final Set<ApplicationStatus> REACHED_INTERVIEW =
            EnumSet.of(INTERVIEWING, OFFER);
}
