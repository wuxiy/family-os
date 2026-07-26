ALTER TABLE family_tasks
    ADD COLUMN outcome_feedback JSONB;

ALTER TABLE family_tasks
    DROP CONSTRAINT chk_tasks_feedback_required;

ALTER TABLE family_tasks
    ADD CONSTRAINT chk_tasks_feedback_required CHECK (
        status NOT IN ('done', 'skipped')
        OR feedback_score IS NOT NULL
        OR outcome_feedback IS NOT NULL
    );

CREATE TABLE child_decision_sessions (
    id                            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id                     BIGINT NOT NULL REFERENCES families(id),
    child_member_id               BIGINT NOT NULL REFERENCES family_members(id),
    query                         TEXT NOT NULL,
    decision_mode                 TEXT NOT NULL,
    source_snapshot_json          JSONB NOT NULL DEFAULT '[]',
    previous_decision_session_id  BIGINT REFERENCES child_decision_sessions(id),
    adjustment_reason             TEXT,
    adjustment_observation        TEXT,
    confirmation_key              UUID NOT NULL,
    confirmed_task_id             BIGINT REFERENCES family_tasks(id),
    created_at                    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at                    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_child_decision_query_present CHECK (length(btrim(query)) > 0),
    CONSTRAINT chk_child_decision_query_length CHECK (char_length(query) <= 240),
    CONSTRAINT chk_child_decision_mode CHECK (decision_mode IN ('continue', 'adjust')),
    CONSTRAINT chk_child_decision_adjustment CHECK (
        decision_mode <> 'adjust'
        OR (previous_decision_session_id IS NOT NULL AND adjustment_reason IS NOT NULL)
    ),
    CONSTRAINT chk_child_decision_adjustment_observation_length CHECK (
        adjustment_observation IS NULL OR char_length(adjustment_observation) <= 500
    ),
    CONSTRAINT uq_child_decision_confirmation UNIQUE (family_id, confirmation_key),
    CONSTRAINT uq_child_decision_task UNIQUE (confirmed_task_id)
);

CREATE INDEX idx_child_decision_family_child_created
    ON child_decision_sessions(family_id, child_member_id, created_at DESC);

CREATE INDEX idx_child_decision_previous
    ON child_decision_sessions(previous_decision_session_id);
