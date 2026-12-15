CREATE TABLE reminder_schedule (
    id                  UUID PRIMARY KEY,
    owner_id            UUID NOT NULL,
    task_id             UUID NOT NULL,
    deadline_generation INTEGER NOT NULL CHECK (deadline_generation >= 1),
    kind                VARCHAR(32) NOT NULL CHECK (kind IN ('BEFORE_24_HOURS', 'AT_DEADLINE')),
    scheduled_at        TIMESTAMPTZ NOT NULL,
    state               VARCHAR(20) NOT NULL CHECK (state IN ('PENDING', 'CLAIMED', 'SENT', 'CANCELLED', 'FAILED')),
    lease_until         TIMESTAMPTZ NULL,
    attempt_count       INTEGER NOT NULL DEFAULT 0 CHECK (attempt_count >= 0),
    last_error_code     VARCHAR(64) NULL,
    created_at          TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_reminder_task_gen_kind UNIQUE (task_id, deadline_generation, kind),
    CONSTRAINT fk_reminder_task_owner
        FOREIGN KEY (task_id, owner_id)
        REFERENCES task (id, owner_id)
        ON DELETE CASCADE
);

CREATE INDEX idx_reminder_due_claim
    ON reminder_schedule (scheduled_at)
    WHERE state IN ('PENDING', 'CLAIMED');
CREATE INDEX idx_reminder_owner_task
    ON reminder_schedule (owner_id, task_id, state);

CREATE TABLE user_notification (
    id          UUID PRIMARY KEY,
    owner_id    UUID NOT NULL,
    task_id     UUID NOT NULL,
    reminder_id UUID NOT NULL UNIQUE REFERENCES reminder_schedule (id) ON DELETE CASCADE,
    created_at  TIMESTAMPTZ NOT NULL,
    read_at     TIMESTAMPTZ NULL,
    CONSTRAINT fk_notification_task_owner
        FOREIGN KEY (task_id, owner_id)
        REFERENCES task (id, owner_id)
        ON DELETE CASCADE
);

CREATE INDEX idx_notification_owner_created ON user_notification (owner_id, created_at DESC);
CREATE INDEX idx_notification_owner_unread ON user_notification (owner_id) WHERE read_at IS NULL;

ALTER TABLE email_outbox
    ADD CONSTRAINT fk_email_outbox_task_owner
        FOREIGN KEY (task_id, owner_id)
        REFERENCES task (id, owner_id)
        ON DELETE CASCADE;
