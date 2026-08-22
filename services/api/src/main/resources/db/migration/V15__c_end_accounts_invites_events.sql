-- C 端第一期：平台中立账号身份、一次性邀请码与只追加操作事件。
-- 决策来源：docs/adr/0002-c-end-taro-wechat-adapter.md

CREATE TABLE member_accounts (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    member_id     BIGINT NOT NULL UNIQUE REFERENCES family_members(id),
    last_login_at TIMESTAMPTZ,
    disabled_at   TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now()
);
-- familyId 由目标成员派生（服务层校验），避免重复字段不一致。

CREATE TABLE account_identities (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    account_id        BIGINT NOT NULL REFERENCES member_accounts(id),
    provider          TEXT NOT NULL,
    provider_app_id   TEXT NOT NULL,
    provider_subject  TEXT NOT NULL,
    last_login_at     TIMESTAMPTZ,
    disabled_at       TIMESTAMPTZ,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- 同一平台身份只能绑定一个账号。
    UNIQUE (provider, provider_app_id, provider_subject),
    -- 同一账号在同一 provider/App 下只有一个身份。
    UNIQUE (account_id, provider, provider_app_id)
);
CREATE INDEX idx_identities_account ON account_identities(account_id);

CREATE TABLE family_invite_codes (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id            BIGINT NOT NULL REFERENCES families(id),
    target_member_id     BIGINT NOT NULL REFERENCES family_members(id),
    code_digest          TEXT NOT NULL UNIQUE,
    code_hint            TEXT NOT NULL,
    expires_at           TIMESTAMPTZ NOT NULL,
    used_at              TIMESTAMPTZ,
    redeemed_account_id  BIGINT REFERENCES member_accounts(id),
    disabled_at          TIMESTAMPTZ,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (disabled_at IS NULL OR used_at IS NULL)
);
CREATE INDEX idx_invites_family ON family_invite_codes(family_id);
CREATE INDEX idx_invites_member ON family_invite_codes(target_member_id);

CREATE TABLE family_activity_events (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    family_id         BIGINT NOT NULL REFERENCES families(id),
    actor_type        TEXT NOT NULL CHECK (actor_type IN ('owner', 'member')),
    actor_account_id  BIGINT REFERENCES member_accounts(id),
    actor_member_id   BIGINT REFERENCES family_members(id),
    event_type        TEXT NOT NULL,
    entity_type       TEXT NOT NULL,
    entity_id         TEXT NOT NULL,
    metadata          JSONB NOT NULL DEFAULT '{}'::jsonb,
    occurred_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_activity_family_time ON family_activity_events(family_id, occurred_at DESC);
CREATE INDEX idx_activity_entity ON family_activity_events(entity_type, entity_id);
