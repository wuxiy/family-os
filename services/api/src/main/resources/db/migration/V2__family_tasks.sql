CREATE TABLE family_tasks (
    id                    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id             BIGINT NOT NULL REFERENCES families(id),
    title                 TEXT NOT NULL,
    description           TEXT,
    assigned_member_id    BIGINT REFERENCES family_members(id),
    due_date              DATE,
    due_time              TIME,
    status                TEXT NOT NULL DEFAULT 'pending',
    source_type           TEXT NOT NULL,
    source_id             BIGINT,
    sensitivity_level     TEXT NOT NULL DEFAULT 'normal',
    feedback_score        SMALLINT,
    feedback_note         TEXT,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_tasks_title_present CHECK (length(btrim(title)) > 0),
    CONSTRAINT chk_tasks_title_length CHECK (char_length(title) <= 120),
    CONSTRAINT chk_tasks_description_length CHECK (description IS NULL OR char_length(description) <= 2000),
    CONSTRAINT chk_tasks_status CHECK (status IN ('pending', 'done', 'skipped', 'archived')),
    CONSTRAINT chk_tasks_source_type CHECK (source_type IN ('ai_suggestion', 'ai_inbox', 'manual')),
    CONSTRAINT chk_tasks_sensitivity CHECK (sensitivity_level IN ('normal', 'private', 'sensitive')),
    CONSTRAINT chk_tasks_feedback_score CHECK (feedback_score IS NULL OR feedback_score BETWEEN 1 AND 5),
    CONSTRAINT chk_tasks_feedback_required CHECK (
        status NOT IN ('done', 'skipped') OR feedback_score IS NOT NULL
    )
);

CREATE INDEX idx_tasks_family_due_status ON family_tasks(family_id, due_date, status);
CREATE INDEX idx_tasks_family_status ON family_tasks(family_id, status);
CREATE INDEX idx_tasks_source ON family_tasks(source_type, source_id);

CREATE UNIQUE INDEX uq_tasks_ai_suggestion_source
    ON family_tasks(family_id, source_id)
    WHERE source_type = 'ai_suggestion' AND source_id IS NOT NULL;
