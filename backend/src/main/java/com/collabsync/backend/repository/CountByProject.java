package com.collabsync.backend.repository;

/** Projection for grouped "count per project" queries. */
public interface CountByProject {
    Long getProjectId();

    Long getTotal();
}
