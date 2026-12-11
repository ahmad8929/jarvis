-- Migration 005: authentication fields
-- Run after 001_initial.sql

-- Add password hash to users table (nullable: existing dev-seed rows have no password)
ALTER TABLE users ADD COLUMN IF NOT EXISTS password_hash TEXT;

-- Refresh tokens table
-- token_hash is SHA-256(raw_token) so the plaintext never rests in the database.
CREATE TABLE IF NOT EXISTS refresh_tokens (
    id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash TEXT        NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_refresh_tokens_user_id   ON refresh_tokens(user_id);
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_token_hash ON refresh_tokens(token_hash);
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_expires_at ON refresh_tokens(expires_at);

-- Useful indexes for existing tables (safe to add after the fact)
CREATE INDEX IF NOT EXISTS idx_memories_user_id  ON memories(user_id);
CREATE INDEX IF NOT EXISTS idx_integrations_user ON integrations(user_id, provider);
