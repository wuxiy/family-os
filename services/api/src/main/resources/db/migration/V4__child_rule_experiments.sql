CREATE TABLE child_rule_experiments (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id               BIGINT NOT NULL REFERENCES families(id),
    topic_id                BIGINT NOT NULL REFERENCES child_growth_topics(id),
    title                   TEXT NOT NULL,
    hypothesis              TEXT NOT NULL,
    strategy_steps          JSONB NOT NULL DEFAULT '[]',
    success_signal          TEXT NOT NULL,
    start_date              DATE NOT NULL,
    end_date                DATE,
    status                  TEXT NOT NULL DEFAULT 'active',
    created_from_review_id  BIGINT REFERENCES child_rule_reviews(id),
    created_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_child_experiments_title_present CHECK (length(btrim(title)) > 0),
    CONSTRAINT chk_child_experiments_title_length CHECK (char_length(title) <= 120),
    CONSTRAINT chk_child_experiments_hypothesis_present CHECK (length(btrim(hypothesis)) > 0),
    CONSTRAINT chk_child_experiments_hypothesis_length CHECK (char_length(hypothesis) <= 1000),
    CONSTRAINT chk_child_experiments_success_signal_present CHECK (length(btrim(success_signal)) > 0),
    CONSTRAINT chk_child_experiments_success_signal_length CHECK (char_length(success_signal) <= 1000),
    CONSTRAINT chk_child_experiments_status CHECK (status IN ('active', 'completed', 'paused', 'archived'))
);

CREATE INDEX idx_child_experiments_topic_status
    ON child_rule_experiments(family_id, topic_id, status, updated_at DESC);

CREATE UNIQUE INDEX uq_child_experiments_active_topic
    ON child_rule_experiments(family_id, topic_id)
    WHERE status = 'active';

ALTER TABLE child_rule_reviews
    ADD COLUMN experiment_id BIGINT REFERENCES child_rule_experiments(id),
    ADD COLUMN decision TEXT,
    ADD COLUMN decision_reason TEXT,
    ADD CONSTRAINT chk_child_reviews_decision CHECK (decision IS NULL OR decision IN ('continue', 'adjust', 'pause'));

CREATE INDEX idx_child_reviews_experiment
    ON child_rule_reviews(family_id, experiment_id)
    WHERE experiment_id IS NOT NULL;
