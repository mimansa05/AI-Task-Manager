CREATE TABLE app_user (
    id                UUID PRIMARY KEY,
    email             VARCHAR(320) NOT NULL,
    email_normalized  VARCHAR(320) NOT NULL UNIQUE,
    password_hash     TEXT NOT NULL,
    email_verified_at TIMESTAMPTZ NULL,
    time_zone         VARCHAR(64) NOT NULL DEFAULT 'UTC',
    created_at        TIMESTAMPTZ NOT NULL,
    updated_at        TIMESTAMPTZ NOT NULL
);

CREATE TABLE auth_token (
    id          UUID PRIMARY KEY,
    user_id     UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    purpose     VARCHAR(32) NOT NULL CHECK (purpose IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET')),
    token_hash  BYTEA NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ NOT NULL,
    consumed_at TIMESTAMPTZ NULL,
    created_at  TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_auth_token_expiry CHECK (expires_at > created_at)
);

CREATE INDEX idx_auth_token_user_purpose ON auth_token (user_id, purpose) WHERE consumed_at IS NULL;

CREATE TABLE refresh_session (
    id         UUID PRIMARY KEY,
    user_id    UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    token_hash BYTEA NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    rotated_at TIMESTAMPTZ NULL,
    revoked_at TIMESTAMPTZ NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT chk_refresh_session_expiry CHECK (expires_at > created_at)
);

CREATE INDEX idx_refresh_session_active ON refresh_session (user_id) WHERE revoked_at IS NULL;

CREATE TABLE email_outbox (
    id                UUID PRIMARY KEY,
    owner_id          UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    task_id           UUID NULL,
    message_type      VARCHAR(40) NOT NULL CHECK (
        message_type IN (
            'EMAIL_VERIFICATION',
            'PASSWORD_RESET',
            'REMINDER_BEFORE_24_HOURS',
            'REMINDER_AT_DEADLINE'
        )
    ),
    dedupe_key        VARCHAR(200) NOT NULL UNIQUE,
    protected_payload BYTEA NULL,
    state             VARCHAR(20) NOT NULL CHECK (state IN ('PENDING', 'CLAIMED', 'SENT', 'FAILED')),
    attempt_count     INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    next_attempt_at   TIMESTAMPTZ NOT NULL,
    sent_at           TIMESTAMPTZ NULL,
    last_error_code   VARCHAR(64) NULL,
    created_at        TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_email_outbox_due ON email_outbox (next_attempt_at) WHERE state IN ('PENDING', 'CLAIMED');
CREATE INDEX idx_email_outbox_owner ON email_outbox (owner_id, created_at);
