-- Migration 003: tasks, reminders, and routines
-- Run after migrations 001 and 002.
-- These tables are prepared for future cloud sync.
-- Android Room (SQLite) is the source of truth for now.

-- tasks -----------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS tasks (
    id          UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title       TEXT        NOT NULL,
    description TEXT,
    status      TEXT        NOT NULL CHECK (status IN ('pending', 'completed', 'cancelled')) DEFAULT 'pending',
    priority    TEXT        NOT NULL CHECK (priority IN ('low', 'normal', 'high')) DEFAULT 'normal',
    due_at      TIMESTAMPTZ,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_tasks_user_id ON tasks(user_id);
CREATE INDEX IF NOT EXISTS idx_tasks_status  ON tasks(user_id, status);

-- reminders -------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS reminders (
    id              UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title           TEXT        NOT NULL,
    description     TEXT,
    scheduled_at    TIMESTAMPTZ NOT NULL,
    status          TEXT        NOT NULL CHECK (status IN ('scheduled', 'completed', 'dismissed', 'cancelled')) DEFAULT 'scheduled',
    related_task_id UUID        REFERENCES tasks(id) ON DELETE SET NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_reminders_user_id     ON reminders(user_id);
CREATE INDEX IF NOT EXISTS idx_reminders_scheduled   ON reminders(user_id, scheduled_at);
CREATE INDEX IF NOT EXISTS idx_reminders_status      ON reminders(user_id, status);

-- routines --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS routines (
    id               UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          UUID        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title            TEXT        NOT NULL,
    description      TEXT,
    recurrence_rule  TEXT        NOT NULL, -- DAILY, WEEKLY, WEEKDAYS, WEEKENDS
    scheduled_time   TEXT        NOT NULL, -- HH:MM (local time, stored as text)
    is_enabled       BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_routines_user_id ON routines(user_id);

CREATE OR REPLACE TRIGGER tasks_updated_at
    BEFORE UPDATE ON tasks
    FOR EACH ROW EXECUTE FUNCTION update_updated_at();

CREATE OR REPLACE TRIGGER reminders_updated_at
    BEFORE UPDATE ON reminders
    FOR EACH ROW EXECUTE FUNCTION update_updated_at();

CREATE OR REPLACE TRIGGER routines_updated_at
    BEFORE UPDATE ON routines
    FOR EACH ROW EXECUTE FUNCTION update_updated_at();
