CREATE TABLE locus_credentials (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id BIGINT NOT NULL REFERENCES families(id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    subject_ref UUID NOT NULL UNIQUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    revoked_at TIMESTAMPTZ
);
CREATE INDEX idx_locus_credentials_family ON locus_credentials(family_id, id);
