CREATE TABLE family_settings (
    family_id        BIGINT PRIMARY KEY REFERENCES families(id),
    cloud_ai_allowed BOOLEAN NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
