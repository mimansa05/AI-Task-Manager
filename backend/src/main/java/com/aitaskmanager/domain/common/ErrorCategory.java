package com.aitaskmanager.domain.common;

/**
 * High-level classification for domain and application failures.
 */
public enum ErrorCategory {
    VALIDATION,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    RATE_LIMITED,
    DEPENDENCY_UNAVAILABLE
}
