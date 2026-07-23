CREATE TABLE child_regulation_episodes (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id             BIGINT NOT NULL REFERENCES families(id),
    child_member_id       BIGINT NOT NULL REFERENCES family_members(id),
    journal_id            BIGINT NOT NULL REFERENCES daily_journals(id),
    episode_date          DATE NOT NULL,
    trigger               TEXT,
    observed_signals      JSONB NOT NULL DEFAULT '[]',
    parent_first_response TEXT,
    boundary_used         TEXT,
    repair_attempt        TEXT,
    recovery_outcome      TEXT,
    intensity             TEXT NOT NULL DEFAULT 'medium',
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_child_regulation_episode_intensity CHECK (intensity IN ('low', 'medium', 'high')),
    CONSTRAINT chk_child_regulation_episode_trigger_length CHECK (trigger IS NULL OR char_length(trigger) <= 1000),
    CONSTRAINT chk_child_regulation_episode_response_length CHECK (parent_first_response IS NULL OR char_length(parent_first_response) <= 1000),
    CONSTRAINT chk_child_regulation_episode_boundary_length CHECK (boundary_used IS NULL OR char_length(boundary_used) <= 1000),
    CONSTRAINT chk_child_regulation_episode_repair_length CHECK (repair_attempt IS NULL OR char_length(repair_attempt) <= 1000),
    CONSTRAINT chk_child_regulation_episode_outcome_length CHECK (recovery_outcome IS NULL OR char_length(recovery_outcome) <= 1000)
);

CREATE INDEX idx_child_regulation_episodes_family_child_date
    ON child_regulation_episodes(family_id, child_member_id, episode_date DESC);

CREATE TABLE child_regulation_reviews (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id             BIGINT NOT NULL REFERENCES families(id),
    child_member_id       BIGINT NOT NULL REFERENCES family_members(id),
    window_start          DATE NOT NULL,
    window_end            DATE NOT NULL,
    source_episode_ids    BIGINT[] NOT NULL DEFAULT '{}',
    source_task_ids       BIGINT[] NOT NULL DEFAULT '{}',
    evidence_coverage     JSONB NOT NULL DEFAULT '{}',
    facts                 JSONB NOT NULL DEFAULT '[]',
    possible_triggers     JSONB NOT NULL DEFAULT '[]',
    connection_script     TEXT NOT NULL,
    boundary_script       TEXT NOT NULL,
    repair_action         TEXT NOT NULL,
    next_observation      TEXT NOT NULL,
    support_note          TEXT,
    confidence            DOUBLE PRECISION NOT NULL DEFAULT 0.5,
    task_id               BIGINT REFERENCES family_tasks(id),
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_child_regulation_reviews_window CHECK (window_end >= window_start),
    CONSTRAINT chk_child_regulation_reviews_connection_present CHECK (length(btrim(connection_script)) > 0),
    CONSTRAINT chk_child_regulation_reviews_boundary_present CHECK (length(btrim(boundary_script)) > 0),
    CONSTRAINT chk_child_regulation_reviews_repair_present CHECK (length(btrim(repair_action)) > 0),
    CONSTRAINT chk_child_regulation_reviews_observation_present CHECK (length(btrim(next_observation)) > 0),
    CONSTRAINT chk_child_regulation_reviews_confidence CHECK (confidence >= 0 AND confidence <= 1)
);

CREATE INDEX idx_child_regulation_reviews_family_child_date
    ON child_regulation_reviews(family_id, child_member_id, window_end DESC);

ALTER TABLE family_tasks
    DROP CONSTRAINT chk_tasks_source_type;

ALTER TABLE family_tasks
    ADD CONSTRAINT chk_tasks_source_type
        CHECK (source_type IN ('ai_suggestion', 'ai_inbox', 'manual', 'child_rule_review', 'child_weekly_rule_review', 'child_regulation_review'));

CREATE UNIQUE INDEX uq_tasks_child_regulation_review_source
    ON family_tasks(family_id, source_id)
    WHERE source_type = 'child_regulation_review' AND source_id IS NOT NULL;
