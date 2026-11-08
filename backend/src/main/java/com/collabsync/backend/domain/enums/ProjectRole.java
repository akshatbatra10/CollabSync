package com.collabsync.backend.domain.enums;

/** Ordered from least to most privileged, so roles can be compared with {@link #atLeast}. */
public enum ProjectRole {
    VIEWER,
    CONTRIBUTOR,
    ADMIN;

    public boolean atLeast(ProjectRole required) {
        return this.ordinal() >= required.ordinal();
    }
}
