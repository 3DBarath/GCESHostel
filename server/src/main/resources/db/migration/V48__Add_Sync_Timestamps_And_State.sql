-- V48: Enable incremental sync - adds updated_at + sync tracking
-- After this, IncrementalSyncService can copy only rows where updated_at > last_sync

-- 1. Tracking table for last successful sync (both directions)
CREATE TABLE IF NOT EXISTS sync_state (
    id INT PRIMARY KEY DEFAULT 1,
    last_sync_at TIMESTAMPTZ NOT NULL DEFAULT NOW() - INTERVAL '10 years',
    last_sync_direction VARCHAR(20) NOT NULL DEFAULT 'none',
    CONSTRAINT single_row CHECK (id = 1)
);
INSERT INTO sync_state (id, last_sync_at) VALUES (1, NOW() - INTERVAL '10 years') ON CONFLICT (id) DO NOTHING;

-- 2. Generic trigger to auto-bump updated_at on UPDATE
CREATE OR REPLACE FUNCTION set_updated_at() RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- 3. Add updated_at + index + trigger per table (plain DDL, no DO block visibility issues)
-- users
ALTER TABLE users ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_users_updated_at ON users (updated_at);
DROP TRIGGER IF EXISTS trg_users_updated_at ON users;
CREATE TRIGGER trg_users_updated_at BEFORE UPDATE ON users FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- students
ALTER TABLE students ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_students_updated_at ON students (updated_at);
DROP TRIGGER IF EXISTS trg_students_updated_at ON students;
CREATE TRIGGER trg_students_updated_at BEFORE UPDATE ON students FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- staffs
ALTER TABLE staffs ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_staffs_updated_at ON staffs (updated_at);
DROP TRIGGER IF EXISTS trg_staffs_updated_at ON staffs;
CREATE TRIGGER trg_staffs_updated_at BEFORE UPDATE ON staffs FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- refresh_tokens
ALTER TABLE refresh_tokens ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_refresh_tokens_updated_at ON refresh_tokens (updated_at);
DROP TRIGGER IF EXISTS trg_refresh_tokens_updated_at ON refresh_tokens;
CREATE TRIGGER trg_refresh_tokens_updated_at BEFORE UPDATE ON refresh_tokens FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- user_sessions
ALTER TABLE user_sessions ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_user_sessions_updated_at ON user_sessions (updated_at);
DROP TRIGGER IF EXISTS trg_user_sessions_updated_at ON user_sessions;
CREATE TRIGGER trg_user_sessions_updated_at BEFORE UPDATE ON user_sessions FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- weekly_diet_plans
ALTER TABLE weekly_diet_plans ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_weekly_diet_plans_updated_at ON weekly_diet_plans (updated_at);
DROP TRIGGER IF EXISTS trg_weekly_diet_plans_updated_at ON weekly_diet_plans;
CREATE TRIGGER trg_weekly_diet_plans_updated_at BEFORE UPDATE ON weekly_diet_plans FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- student_daily_status
ALTER TABLE student_daily_status ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_student_daily_status_updated_at ON student_daily_status (updated_at);
DROP TRIGGER IF EXISTS trg_student_daily_status_updated_at ON student_daily_status;
CREATE TRIGGER trg_student_daily_status_updated_at BEFORE UPDATE ON student_daily_status FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- daily_mess_stats
ALTER TABLE daily_mess_stats ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_daily_mess_stats_updated_at ON daily_mess_stats (updated_at);
DROP TRIGGER IF EXISTS trg_daily_mess_stats_updated_at ON daily_mess_stats;
CREATE TRIGGER trg_daily_mess_stats_updated_at BEFORE UPDATE ON daily_mess_stats FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- menu_reviews
ALTER TABLE menu_reviews ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_menu_reviews_updated_at ON menu_reviews (updated_at);
DROP TRIGGER IF EXISTS trg_menu_reviews_updated_at ON menu_reviews;
CREATE TRIGGER trg_menu_reviews_updated_at BEFORE UPDATE ON menu_reviews FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- admin_audit_log
ALTER TABLE admin_audit_log ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_admin_audit_log_updated_at ON admin_audit_log (updated_at);
DROP TRIGGER IF EXISTS trg_admin_audit_log_updated_at ON admin_audit_log;
CREATE TRIGGER trg_admin_audit_log_updated_at BEFORE UPDATE ON admin_audit_log FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- complaints
ALTER TABLE complaints ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_complaints_updated_at ON complaints (updated_at);
DROP TRIGGER IF EXISTS trg_complaints_updated_at ON complaints;
CREATE TRIGGER trg_complaints_updated_at BEFORE UPDATE ON complaints FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- student_token_history
ALTER TABLE student_token_history ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_student_token_history_updated_at ON student_token_history (updated_at);
DROP TRIGGER IF EXISTS trg_student_token_history_updated_at ON student_token_history;
CREATE TRIGGER trg_student_token_history_updated_at BEFORE UPDATE ON student_token_history FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- menu_tokens
ALTER TABLE menu_tokens ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_menu_tokens_updated_at ON menu_tokens (updated_at);
DROP TRIGGER IF EXISTS trg_menu_tokens_updated_at ON menu_tokens;
CREATE TRIGGER trg_menu_tokens_updated_at BEFORE UPDATE ON menu_tokens FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- announcements
ALTER TABLE announcements ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_announcements_updated_at ON announcements (updated_at);
DROP TRIGGER IF EXISTS trg_announcements_updated_at ON announcements;
CREATE TRIGGER trg_announcements_updated_at BEFORE UPDATE ON announcements FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- daily_system_stats
ALTER TABLE daily_system_stats ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_daily_system_stats_updated_at ON daily_system_stats (updated_at);
DROP TRIGGER IF EXISTS trg_daily_system_stats_updated_at ON daily_system_stats;
CREATE TRIGGER trg_daily_system_stats_updated_at BEFORE UPDATE ON daily_system_stats FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- system_settings
ALTER TABLE system_settings ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_system_settings_updated_at ON system_settings (updated_at);
DROP TRIGGER IF EXISTS trg_system_settings_updated_at ON system_settings;
CREATE TRIGGER trg_system_settings_updated_at BEFORE UPDATE ON system_settings FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- weekly_menus
ALTER TABLE weekly_menus ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_weekly_menus_updated_at ON weekly_menus (updated_at);
DROP TRIGGER IF EXISTS trg_weekly_menus_updated_at ON weekly_menus;
CREATE TRIGGER trg_weekly_menus_updated_at BEFORE UPDATE ON weekly_menus FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- departments
ALTER TABLE departments ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_departments_updated_at ON departments (updated_at);
DROP TRIGGER IF EXISTS trg_departments_updated_at ON departments;
CREATE TRIGGER trg_departments_updated_at BEFORE UPDATE ON departments FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- notification_log
ALTER TABLE notification_log ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_notification_log_updated_at ON notification_log (updated_at);
DROP TRIGGER IF EXISTS trg_notification_log_updated_at ON notification_log;
CREATE TRIGGER trg_notification_log_updated_at BEFORE UPDATE ON notification_log FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- inventory_categories
ALTER TABLE inventory_categories ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_inventory_categories_updated_at ON inventory_categories (updated_at);
DROP TRIGGER IF EXISTS trg_inventory_categories_updated_at ON inventory_categories;
CREATE TRIGGER trg_inventory_categories_updated_at BEFORE UPDATE ON inventory_categories FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- inventory_items
ALTER TABLE inventory_items ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_inventory_items_updated_at ON inventory_items (updated_at);
DROP TRIGGER IF EXISTS trg_inventory_items_updated_at ON inventory_items;
CREATE TRIGGER trg_inventory_items_updated_at BEFORE UPDATE ON inventory_items FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- inventory_stocks already has updated_at, ensure index/trigger
CREATE INDEX IF NOT EXISTS idx_inventory_stocks_updated_at ON inventory_stocks (updated_at);
DROP TRIGGER IF EXISTS trg_inventory_stocks_updated_at ON inventory_stocks;
CREATE TRIGGER trg_inventory_stocks_updated_at BEFORE UPDATE ON inventory_stocks FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- join tables: add updated_at for completeness
ALTER TABLE student_active_tokens ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_student_active_tokens_updated_at ON student_active_tokens (updated_at);

ALTER TABLE student_permanent_subscriptions ADD COLUMN IF NOT EXISTS updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW();
CREATE INDEX IF NOT EXISTS idx_student_permanent_subscriptions_updated_at ON student_permanent_subscriptions (updated_at);

-- shedlock is managed by ShedLock, do not patch
