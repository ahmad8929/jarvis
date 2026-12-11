-- Migration 002: long-term memory table
-- Run this once after migration 001 has been applied.

CREATE TABLE IF NOT EXISTS memories (
    id           UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id      UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category     TEXT        NOT NULL CHECK (category IN ('profile', 'preference', 'routine', 'project', 'instruction', 'other')),
    memory_key   TEXT        NOT NULL,
    memory_value TEXT        NOT NULL,
    source       TEXT        NOT NULL CHECK (source IN ('explicit', 'inferred')) DEFAULT 'inferred',
    confidence   REAL        CHECK (confidence >= 0.0 AND confidence <= 1.0),
    is_active    BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    last_used_at TIMESTAMPTZ
);

-- One active memory per (user, key) — prevents duplicates.
-- Inactive memories (soft-deleted) are excluded from the unique constraint.
CREATE UNIQUE INDEX IF NOT EXISTS idx_memories_user_key_active
    ON memories(user_id, memory_key)
    WHERE is_active = TRUE;

CREATE INDEX IF NOT EXISTS idx_memories_user_id    ON memories(user_id);
CREATE INDEX IF NOT EXISTS idx_memories_category   ON memories(user_id, category);
CREATE INDEX IF NOT EXISTS idx_memories_last_used  ON memories(user_id, last_used_at DESC NULLS LAST);

-- Full-text search index on key + value for /memories/search
CREATE INDEX IF NOT EXISTS idx_memories_fulltext
    ON memories USING gin(to_tsvector('english', memory_key || ' ' || memory_value));

CREATE OR REPLACE TRIGGER memories_updated_at
    BEFORE UPDATE ON memories
    FOR EACH ROW EXECUTE FUNCTION update_updated_at();
