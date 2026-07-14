CREATE TABLE child_weekly_rule_reviews (
    id                       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id                BIGINT NOT NULL REFERENCES families(id),
    topic_id                 BIGINT NOT NULL REFERENCES child_growth_topics(id),
    playbook_id              BIGINT REFERENCES child_rule_playbooks(id),
    playbook_version         INTEGER,
    experiment_id            BIGINT REFERENCES child_rule_experiments(id),
    experiment_updated_at    TIMESTAMPTZ,
    week_start               DATE NOT NULL,
    week_end                 DATE NOT NULL,
    source_entry_ids         BIGINT[] NOT NULL DEFAULT '{}',
    source_review_ids        BIGINT[] NOT NULL DEFAULT '{}',
    source_task_ids          BIGINT[] NOT NULL DEFAULT '{}',
    evidence_coverage        JSONB NOT NULL DEFAULT '{}',
    summary                  TEXT NOT NULL,
    observed_patterns        JSONB NOT NULL DEFAULT '[]',
    what_worked              JSONB NOT NULL DEFAULT '[]',
    stuck_points             JSONB NOT NULL DEFAULT '[]',
    possible_reasons         JSONB NOT NULL DEFAULT '[]',
    decision                 TEXT NOT NULL,
    decision_reason          TEXT,
    next_week_focus          TEXT NOT NULL,
    next_action_title        TEXT NOT NULL,
    next_action_steps        JSONB NOT NULL DEFAULT '[]',
    playbook_update_draft    JSONB,
    experiment_update_draft  JSONB,
    task_id                  BIGINT REFERENCES family_tasks(id),
    created_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at               TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_child_weekly_reviews_week_start_monday
        CHECK (EXTRACT(ISODOW FROM week_start) = 1),
    CONSTRAINT chk_child_weekly_reviews_week_range
        CHECK (week_end = week_start + 6),
    CONSTRAINT chk_child_weekly_reviews_summary_present
        CHECK (length(btrim(summary)) > 0),
    CONSTRAINT chk_child_weekly_reviews_summary_length
        CHECK (char_length(summary) <= 2000),
    CONSTRAINT chk_child_weekly_reviews_decision
        CHECK (decision IN ('continue', 'adjust', 'pause', 'stabilize')),
    CONSTRAINT chk_child_weekly_reviews_focus_present
        CHECK (length(btrim(next_week_focus)) > 0),
    CONSTRAINT chk_child_weekly_reviews_focus_length
        CHECK (char_length(next_week_focus) <= 1000),
    CONSTRAINT chk_child_weekly_reviews_action_present
        CHECK (length(btrim(next_action_title)) > 0),
    CONSTRAINT chk_child_weekly_reviews_action_length
        CHECK (char_length(next_action_title) <= 120)
);

CREATE UNIQUE INDEX uq_child_weekly_reviews_topic_week
    ON child_weekly_rule_reviews(family_id, topic_id, week_start);

CREATE INDEX idx_child_weekly_reviews_topic_date
    ON child_weekly_rule_reviews(family_id, topic_id, week_start DESC);

ALTER TABLE family_tasks
    DROP CONSTRAINT chk_tasks_source_type;

ALTER TABLE family_tasks
    ADD CONSTRAINT chk_tasks_source_type
        CHECK (source_type IN ('ai_suggestion', 'ai_inbox', 'manual', 'child_rule_review', 'child_weekly_rule_review'));

CREATE UNIQUE INDEX uq_tasks_child_weekly_review_source
    ON family_tasks(family_id, source_id)
    WHERE source_type = 'child_weekly_rule_review' AND source_id IS NOT NULL;

ALTER TABLE memory_candidates
    DROP CONSTRAINT chk_memory_candidates_source_type;

ALTER TABLE memory_candidates
    ADD CONSTRAINT chk_memory_candidates_source_type
        CHECK (source_type IN ('ai_summary', 'child_rule_review', 'child_rule_playbook', 'child_weekly_rule_review'));
