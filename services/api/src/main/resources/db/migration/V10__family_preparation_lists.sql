ALTER TABLE family_tasks
    ADD COLUMN source_draft_key UUID;

CREATE UNIQUE INDEX uq_tasks_ai_inbox_draft_key
    ON family_tasks(family_id, source_draft_key)
    WHERE source_type = 'ai_inbox' AND source_draft_key IS NOT NULL;

CREATE TABLE family_lists (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id           BIGINT NOT NULL REFERENCES families(id),
    title               TEXT NOT NULL,
    list_type           TEXT NOT NULL,
    target_date         DATE,
    status              TEXT NOT NULL DEFAULT 'active',
    source_type         TEXT NOT NULL,
    source_draft_key    UUID,
    sensitivity_level   TEXT NOT NULL DEFAULT 'normal',
    completed_at        TIMESTAMPTZ,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_family_lists_title_present CHECK (length(btrim(title)) > 0),
    CONSTRAINT chk_family_lists_title_length CHECK (char_length(title) <= 120),
    CONSTRAINT chk_family_lists_type CHECK (
        list_type IN ('shopping', 'packing', 'medical', 'activity', 'other')
    ),
    CONSTRAINT chk_family_lists_status CHECK (
        status IN ('active', 'completed', 'archived')
    ),
    CONSTRAINT chk_family_lists_source CHECK (
        source_type IN ('manual', 'ai_inbox')
    ),
    CONSTRAINT chk_family_lists_draft_source CHECK (
        (source_type = 'ai_inbox' AND source_draft_key IS NOT NULL)
        OR (source_type = 'manual' AND source_draft_key IS NULL)
    ),
    CONSTRAINT chk_family_lists_sensitivity CHECK (
        sensitivity_level IN ('normal', 'private', 'sensitive')
    )
);

CREATE INDEX idx_family_lists_family_status_date
    ON family_lists(family_id, status, target_date);

CREATE UNIQUE INDEX uq_family_lists_ai_draft_key
    ON family_lists(family_id, source_draft_key)
    WHERE source_type = 'ai_inbox' AND source_draft_key IS NOT NULL;

CREATE TABLE family_list_items (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    list_id     BIGINT NOT NULL REFERENCES family_lists(id) ON DELETE CASCADE,
    position    INTEGER NOT NULL,
    content     TEXT NOT NULL,
    quantity    TEXT,
    note        TEXT,
    checked     BOOLEAN NOT NULL DEFAULT FALSE,
    checked_at  TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_family_list_items_position CHECK (position >= 0),
    CONSTRAINT chk_family_list_items_content_present CHECK (length(btrim(content)) > 0),
    CONSTRAINT chk_family_list_items_content_length CHECK (char_length(content) <= 200),
    CONSTRAINT chk_family_list_items_quantity_length CHECK (
        quantity IS NULL OR char_length(quantity) <= 40
    ),
    CONSTRAINT chk_family_list_items_note_length CHECK (
        note IS NULL OR char_length(note) <= 500
    ),
    CONSTRAINT uq_family_list_item_position UNIQUE (list_id, position)
);

CREATE INDEX idx_family_list_items_list_position
    ON family_list_items(list_id, position);
