CREATE TABLE child_rule_playbooks (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id               BIGINT NOT NULL REFERENCES families(id),
    topic_id                BIGINT NOT NULL REFERENCES child_growth_topics(id),
    experiment_id           BIGINT REFERENCES child_rule_experiments(id),
    title                   TEXT NOT NULL,
    goal                    TEXT NOT NULL,
    scenario                TEXT,
    action_steps            JSONB NOT NULL DEFAULT '[]',
    scripts                 JSONB NOT NULL DEFAULT '[]',
    avoidances              JSONB NOT NULL DEFAULT '[]',
    fallback_steps          JSONB NOT NULL DEFAULT '[]',
    success_signal          TEXT NOT NULL,
    evidence_summary        TEXT,
    status                  TEXT NOT NULL DEFAULT 'active',
    version                 INTEGER NOT NULL DEFAULT 1,
    created_from_review_id  BIGINT REFERENCES child_rule_reviews(id),
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_child_playbooks_title_present CHECK (length(btrim(title)) > 0),
    CONSTRAINT chk_child_playbooks_title_length CHECK (char_length(title) <= 120),
    CONSTRAINT chk_child_playbooks_goal_present CHECK (length(btrim(goal)) > 0),
    CONSTRAINT chk_child_playbooks_goal_length CHECK (char_length(goal) <= 1000),
    CONSTRAINT chk_child_playbooks_scenario_length CHECK (scenario IS NULL OR char_length(scenario) <= 1000),
    CONSTRAINT chk_child_playbooks_success_signal_present CHECK (length(btrim(success_signal)) > 0),
    CONSTRAINT chk_child_playbooks_success_signal_length CHECK (char_length(success_signal) <= 1000),
    CONSTRAINT chk_child_playbooks_evidence_summary_length CHECK (evidence_summary IS NULL OR char_length(evidence_summary) <= 2000),
    CONSTRAINT chk_child_playbooks_status CHECK (status IN ('active', 'superseded', 'archived')),
    CONSTRAINT chk_child_playbooks_version CHECK (version >= 1)
);

CREATE INDEX idx_child_playbooks_topic_status
    ON child_rule_playbooks(family_id, topic_id, status, updated_at DESC);

CREATE UNIQUE INDEX uq_child_playbooks_active_topic
    ON child_rule_playbooks(family_id, topic_id)
    WHERE status = 'active';

ALTER TABLE child_rule_reviews
    ADD COLUMN playbook_id BIGINT REFERENCES child_rule_playbooks(id),
    ADD COLUMN playbook_update_summary TEXT,
    ADD CONSTRAINT chk_child_reviews_playbook_update_summary_length
        CHECK (playbook_update_summary IS NULL OR char_length(playbook_update_summary) <= 2000);

CREATE INDEX idx_child_reviews_playbook
    ON child_rule_reviews(family_id, playbook_id)
    WHERE playbook_id IS NOT NULL;
