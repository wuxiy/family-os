CREATE TABLE family_weekly_reports (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id       BIGINT NOT NULL REFERENCES families(id),
    week_start      DATE NOT NULL,
    stats_json      JSONB NOT NULL,
    narrative_json  JSONB,
    model_provider  TEXT,
    model_name      TEXT,
    prompt_version  TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (family_id, week_start),
    CONSTRAINT chk_weekly_reports_monday CHECK (extract(isodow from week_start) = 1)
);
