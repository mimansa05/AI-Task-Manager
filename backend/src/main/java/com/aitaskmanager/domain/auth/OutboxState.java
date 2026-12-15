package com.aitaskmanager.domain.auth;

/**
 * Delivery state for transactional email outbox entries.
 */
public enum OutboxState {
    PENDING,
    CLAIMED,
    SENT,
    FAILED
}
