ALTER TABLE family_tasks
    DROP CONSTRAINT chk_tasks_source_type;

ALTER TABLE family_tasks
    ADD CONSTRAINT chk_tasks_source_type
        CHECK (source_type IN ('ai_suggestion', 'ai_inbox', 'manual', 'child_rule_review'));

CREATE TABLE child_growth_topics (
    id               BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id        BIGINT NOT NULL REFERENCES families(id),
    child_member_id  BIGINT NOT NULL REFERENCES family_members(id),
    title            TEXT NOT NULL,
    category         TEXT NOT NULL DEFAULT 'rule_building',
    description      TEXT,
    status           TEXT NOT NULL DEFAULT 'active',
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_child_topics_title_present CHECK (length(btrim(title)) > 0),
    CONSTRAINT chk_child_topics_title_length CHECK (char_length(title) <= 80),
    CONSTRAINT chk_child_topics_category CHECK (category IN ('rule_building')),
    CONSTRAINT chk_child_topics_status CHECK (status IN ('active', 'archived'))
);
CREATE INDEX idx_child_topics_family_status ON child_growth_topics(family_id, status);

CREATE TABLE child_growth_entries (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id          BIGINT NOT NULL REFERENCES families(id),
    topic_id           BIGINT NOT NULL REFERENCES child_growth_topics(id),
    journal_id         BIGINT NOT NULL REFERENCES daily_journals(id) ON DELETE CASCADE,
    entry_date         DATE NOT NULL,
    rule_name          TEXT NOT NULL,
    scene              TEXT,
    child_reaction     TEXT,
    parent_response    TEXT,
    outcome            TEXT,
    next_observation   TEXT,
    intensity          TEXT,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_child_entries_rule_name_present CHECK (length(btrim(rule_name)) > 0),
    CONSTRAINT chk_child_entries_rule_name_length CHECK (char_length(rule_name) <= 120),
    CONSTRAINT chk_child_entries_detail_lengths CHECK (
        (scene IS NULL OR char_length(scene) <= 1000)
        AND (child_reaction IS NULL OR char_length(child_reaction) <= 1000)
        AND (parent_response IS NULL OR char_length(parent_response) <= 1000)
        AND (outcome IS NULL OR char_length(outcome) <= 1000)
        AND (next_observation IS NULL OR char_length(next_observation) <= 1000)
    ),
    CONSTRAINT chk_child_entries_intensity CHECK (intensity IS NULL OR intensity IN ('low', 'medium', 'high')),
    CONSTRAINT chk_child_entries_min_detail CHECK (
        (CASE WHEN scene IS NULL OR length(btrim(scene)) = 0 THEN 0 ELSE 1 END)
        + (CASE WHEN child_reaction IS NULL OR length(btrim(child_reaction)) = 0 THEN 0 ELSE 1 END)
        + (CASE WHEN parent_response IS NULL OR length(btrim(parent_response)) = 0 THEN 0 ELSE 1 END)
        + (CASE WHEN outcome IS NULL OR length(btrim(outcome)) = 0 THEN 0 ELSE 1 END)
        >= 2
    )
);
CREATE INDEX idx_child_entries_topic_date ON child_growth_entries(family_id, topic_id, entry_date DESC);
CREATE UNIQUE INDEX uq_child_entries_journal ON child_growth_entries(journal_id);

CREATE TABLE child_rule_reviews (
    id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id              BIGINT NOT NULL REFERENCES families(id),
    topic_id               BIGINT NOT NULL REFERENCES child_growth_topics(id),
    review_date            DATE NOT NULL,
    source_entry_ids       BIGINT[] NOT NULL DEFAULT '{}',
    summary                TEXT NOT NULL,
    possible_reasons       JSONB NOT NULL DEFAULT '[]',
    what_worked            JSONB NOT NULL DEFAULT '[]',
    what_to_adjust         JSONB NOT NULL DEFAULT '[]',
    tomorrow_action_title  TEXT NOT NULL,
    tomorrow_action_steps  JSONB NOT NULL DEFAULT '[]',
    task_id                BIGINT REFERENCES family_tasks(id),
    created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_child_reviews_summary_present CHECK (length(btrim(summary)) > 0),
    CONSTRAINT chk_child_reviews_action_present CHECK (length(btrim(tomorrow_action_title)) > 0)
);
CREATE INDEX idx_child_reviews_topic_date ON child_rule_reviews(family_id, topic_id, review_date DESC, created_at DESC);

CREATE UNIQUE INDEX uq_tasks_child_review_source
    ON family_tasks(family_id, source_id)
    WHERE source_type = 'child_rule_review' AND source_id IS NOT NULL;

ALTER TABLE memory_candidates
    ADD COLUMN source_type TEXT NOT NULL DEFAULT 'ai_summary',
    ADD COLUMN source_id BIGINT;

UPDATE memory_candidates
SET source_id = source_summary_id
WHERE source_id IS NULL;

ALTER TABLE memory_candidates
    ALTER COLUMN source_summary_id DROP NOT NULL,
    ALTER COLUMN source_id SET NOT NULL,
    ADD CONSTRAINT chk_memory_candidates_source_type
        CHECK (source_type IN ('ai_summary', 'child_rule_review'));

CREATE INDEX idx_candidates_source ON memory_candidates(source_type, source_id);
