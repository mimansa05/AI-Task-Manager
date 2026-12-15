CREATE TABLE task (
    id            UUID PRIMARY KEY,
    owner_id      UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    category_id   UUID NULL,
    title         VARCHAR(200) NOT NULL CHECK (char_length(btrim(title)) BETWEEN 1 AND 200),
    details       TEXT NULL CHECK (details IS NULL OR char_length(details) <= 5000),
    due_at        TIMESTAMPTZ NULL,
    due_time_zone VARCHAR(64) NULL,
    priority      VARCHAR(16) NOT NULL CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH')),
    status        VARCHAR(16) NOT NULL CHECK (status IN ('TO_DO', 'IN_PROGRESS', 'DONE')),
    completed_at  TIMESTAMPTZ NULL,
    created_at    TIMESTAMPTZ NOT NULL,
    updated_at    TIMESTAMPTZ NOT NULL,
    version       INTEGER NOT NULL DEFAULT 0 CHECK (version >= 0),
    CONSTRAINT uq_task_id_owner UNIQUE (id, owner_id)
);

CREATE INDEX idx_task_owner_status_due ON task (owner_id, status, due_at);
CREATE INDEX idx_task_owner_created ON task (owner_id, created_at);
