CREATE TABLE ai_consent (
    owner_id           UUID PRIMARY KEY REFERENCES app_user (id) ON DELETE CASCADE,
    disclosure_version VARCHAR(32) NOT NULL,
    consented_at       TIMESTAMPTZ NULL,
    revoked_at         TIMESTAMPTZ NULL
);

CREATE TABLE recommendation_run (
    id                         UUID PRIMARY KEY,
    owner_id                   UUID NOT NULL REFERENCES app_user (id) ON DELETE CASCADE,
    consent_disclosure_version VARCHAR(32) NOT NULL,
    generated_at               TIMESTAMPTZ NOT NULL,
    result_state               VARCHAR(32) NOT NULL CHECK (
        result_state IN ('READY', 'EMPTY_ELIGIBLE_TASKS', 'NOT_GENERATED')
    ),
    CONSTRAINT uq_recommendation_run_id_owner UNIQUE (id, owner_id)
);

CREATE INDEX idx_recommendation_run_owner_gen ON recommendation_run (owner_id, generated_at DESC);

CREATE TABLE recommendation_item (
    id           UUID PRIMARY KEY,
    run_id       UUID NOT NULL,
    owner_id     UUID NOT NULL,
    task_id      UUID NOT NULL,
    rank         INTEGER NOT NULL CHECK (rank >= 1),
    reason       VARCHAR(400) NOT NULL,
    dismissed_at TIMESTAMPTZ NULL,
    selected_at  TIMESTAMPTZ NULL,
    CONSTRAINT fk_rec_item_run_owner
        FOREIGN KEY (run_id, owner_id)
        REFERENCES recommendation_run (id, owner_id)
        ON DELETE CASCADE,
    CONSTRAINT fk_rec_item_task_owner
        FOREIGN KEY (task_id, owner_id)
        REFERENCES task (id, owner_id)
        ON DELETE CASCADE
);

CREATE INDEX idx_rec_item_run ON recommendation_item (run_id, rank);
