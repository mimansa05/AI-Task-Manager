package com.aitaskmanager.domain.auth;

/**
 * Supported transactional email template identifiers.
 */
public enum EmailMessageType {
    EMAIL_VERIFICATION,
    PASSWORD_RESET,
    REMINDER_BEFORE_24_HOURS,
    REMINDER_AT_DEADLINE
}
