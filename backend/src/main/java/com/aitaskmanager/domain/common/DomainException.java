package com.aitaskmanager.domain.common;

import java.util.Collections;
import java.util.Map;

/**
 * Base exception for domain and application rule violations, decoupled from transport concerns.
 */
public class DomainException extends RuntimeException {

    private final ErrorCategory category;
    private final String code;
    private final Map<String, String> fieldErrors;

    public DomainException(ErrorCategory category, String code, String message) {
        this(category, code, message, Collections.emptyMap());
    }

    public DomainException(
            ErrorCategory category,
            String code,
            String message,
            Map<String, String> fieldErrors) {
        super(message);
        this.category = category;
        this.code = code;
        this.fieldErrors = fieldErrors == null ? Collections.emptyMap() : Map.copyOf(fieldErrors);
    }

    public ErrorCategory getCategory() {
        return category;
    }

    public String getCode() {
        return code;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }

    public static DomainException validation(String code, String message) {
        return new DomainException(ErrorCategory.VALIDATION, code, message);
    }

    public static DomainException validation(String code, String message, Map<String, String> fieldErrors) {
        return new DomainException(ErrorCategory.VALIDATION, code, message, fieldErrors);
    }

    public static DomainException unauthorized(String code, String message) {
        return new DomainException(ErrorCategory.UNAUTHORIZED, code, message);
    }

    public static DomainException forbidden(String code, String message) {
        return new DomainException(ErrorCategory.FORBIDDEN, code, message);
    }

    public static DomainException notFound(String code, String message) {
        return new DomainException(ErrorCategory.NOT_FOUND, code, message);
    }

    public static DomainException conflict(String code, String message) {
        return new DomainException(ErrorCategory.CONFLICT, code, message);
    }

    public static DomainException rateLimited(String code, String message) {
        return new DomainException(ErrorCategory.RATE_LIMITED, code, message);
    }

    public static DomainException dependencyUnavailable(String code, String message) {
        return new DomainException(ErrorCategory.DEPENDENCY_UNAVAILABLE, code, message);
    }
}
