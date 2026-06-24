CREATE TABLE families (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name        TEXT NOT NULL,
    timezone    TEXT NOT NULL DEFAULT 'Asia/Shanghai',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE family_members (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id     BIGINT NOT NULL REFERENCES families(id),
    display_name  TEXT NOT NULL,
    role          TEXT NOT NULL,
    birth_date    DATE,
    notes         TEXT,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_members_family ON family_members(family_id);

CREATE TABLE daily_journals (
    id                        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id                 BIGINT NOT NULL REFERENCES families(id),
    author_member_id          BIGINT REFERENCES family_members(id),
    journal_date              DATE NOT NULL,
    content                   TEXT NOT NULL,
    involved_member_ids       BIGINT[] NOT NULL DEFAULT '{}',
    tags                      TEXT[] NOT NULL DEFAULT '{}',
    mood                      TEXT,
    has_conflict              BOOLEAN NOT NULL DEFAULT false,
    memorable_moment          TEXT,
    tomorrow_attention        TEXT,
    sensitivity_level         TEXT NOT NULL DEFAULT 'normal',
    ai_allowed                BOOLEAN NOT NULL DEFAULT true,
    memory_candidate_allowed  BOOLEAN NOT NULL DEFAULT true,
    created_at                TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at                TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_journals_family_date ON daily_journals(family_id, journal_date);

CREATE TABLE ai_summaries (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id       BIGINT NOT NULL REFERENCES families(id),
    journal_date    DATE NOT NULL,
    summary_json    JSONB NOT NULL,
    model_provider  TEXT NOT NULL,
    model_name      TEXT NOT NULL,
    prompt_version  TEXT NOT NULL,
    stale           BOOLEAN NOT NULL DEFAULT false,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (family_id, journal_date)
);

CREATE TABLE ai_suggestions (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id           BIGINT NOT NULL REFERENCES families(id),
    source_summary_id   BIGINT NOT NULL REFERENCES ai_summaries(id),
    for_date            DATE NOT NULL,
    title               TEXT NOT NULL,
    reason              TEXT,
    steps               JSONB NOT NULL DEFAULT '[]',
    suggested_words     TEXT,
    status              TEXT NOT NULL DEFAULT 'pending',
    feedback_score      SMALLINT,
    feedback_note       TEXT,
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_suggestions_for_date ON ai_suggestions(family_id, for_date);

CREATE TABLE memory_candidates (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id          BIGINT NOT NULL REFERENCES families(id),
    source_summary_id  BIGINT NOT NULL REFERENCES ai_summaries(id),
    journal_date       DATE NOT NULL,
    source_journal_ids BIGINT[] NOT NULL DEFAULT '{}',
    title              TEXT NOT NULL,
    content            TEXT NOT NULL,
    reason             TEXT,
    sensitivity_level  TEXT NOT NULL DEFAULT 'normal',
    status             TEXT NOT NULL DEFAULT 'pending',
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_candidates_status ON memory_candidates(family_id, status);
CREATE INDEX idx_candidates_summary_status ON memory_candidates(source_summary_id, status);

CREATE TABLE family_memories (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id           BIGINT NOT NULL REFERENCES families(id),
    source_candidate_id BIGINT REFERENCES memory_candidates(id),
    title               TEXT NOT NULL,
    content             TEXT NOT NULL,
    tags                TEXT[] NOT NULL DEFAULT '{}',
    occurred_date       DATE NOT NULL,
    sensitivity_level   TEXT NOT NULL DEFAULT 'normal',
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_memories_family ON family_memories(family_id);

INSERT INTO families (name) VALUES ('我的家庭');
