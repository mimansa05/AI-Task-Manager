CREATE TABLE category (
    id              UUID PRIMARY KEY,
    owner_id        UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    name            VARCHAR(60) NOT NULL CHECK (char_length(btrim(name)) BETWEEN 1 AND 60),
    normalized_name VARCHAR(60) NOT NULL CHECK (char_length(btrim(normalized_name)) BETWEEN 1 AND 60),
    created_at      TIMESTAMPTZ NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL,
    CONSTRAINT uq_category_owner_name UNIQUE (owner_id, normalized_name),
    CONSTRAINT uq_category_id_owner UNIQUE (id, owner_id)
);

ALTER TABLE task
    ADD CONSTRAINT fk_task_category_owner
        FOREIGN KEY (category_id, owner_id)
        REFERENCES category (id, owner_id)
        ON DELETE SET NULL (category_id);

CREATE INDEX idx_task_owner_category ON task (owner_id, category_id);

CREATE TABLE task_status_event (
    id          UUID PRIMARY KEY,
    owner_id    UUID NOT NULL,
    task_id     UUID NOT NULL,
    from_status VARCHAR(16) NULL CHECK (from_status IS NULL OR from_status IN ('TO_DO', 'IN_PROGRESS', 'DONE')),
    to_status   VARCHAR(16) NOT NULL CHECK (to_status IN ('TO_DO', 'IN_PROGRESS', 'DONE')),
    changed_at  TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_status_event_task_owner
        FOREIGN KEY (task_id, owner_id)
        REFERENCES task (id, owner_id)
        ON DELETE CASCADE
);

CREATE INDEX idx_status_event_owner_changed ON task_status_event (owner_id, changed_at);
CREATE INDEX idx_status_event_task_changed ON task_status_event (task_id, changed_at);
