-- Migration 004: external integration tokens and config
-- Tokens are stored AES-256-GCM encrypted using TOKEN_ENCRYPTION_KEY.
-- oauth_state is a one-time CSRF token; cleared once the callback is validated.

CREATE TABLE IF NOT EXISTS integrations (
    id              UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID         NOT NULL,
    provider        VARCHAR(50)  NOT NULL,  -- gmail | google_calendar | weather
    status          VARCHAR(20)  NOT NULL DEFAULT 'disconnected',
    access_token_enc  TEXT,
    refresh_token_enc TEXT,
    expires_at      TIMESTAMPTZ,
    scopes          TEXT,
    oauth_state     UUID,
    config          JSONB        NOT NULL DEFAULT '{}',
    last_error      TEXT,
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    UNIQUE(user_id, provider)
);

CREATE INDEX IF NOT EXISTS idx_integrations_user ON integrations(user_id);
CREATE INDEX IF NOT EXISTS idx_integrations_state ON integrations(oauth_state) WHERE oauth_state IS NOT NULL;
