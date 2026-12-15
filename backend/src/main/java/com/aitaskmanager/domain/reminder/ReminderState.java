package com.aitaskmanager.domain.reminder;

/**
 * Execution state of a scheduled reminder event.
 */
public enum ReminderState {
    PENDING,
    CLAIMED,
    SENT,
    CANCELLED,
    FAILED
}
