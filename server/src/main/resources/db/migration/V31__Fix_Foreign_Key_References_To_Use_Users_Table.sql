-- V31: Fix Foreign Key References to Use Users Table
--
-- When JOINED inheritance was introduced (V2/V3) the foreign keys defined
-- in V1 were never updated to reference users(id) instead of students(id).
-- This broke login for staff users: session creation tries to INSERT into
-- user_sessions with userId = 'STAFF001', but the FK constraint only
-- allows userIds present in the students table -- and staff aren't students.
--
-- Tables fixed:
--   user_sessions.user_id   → REFERENCES users(id)  (was: students)
--   refresh_tokens.user_id  → REFERENCES users(id)  (was: students)
--   admin_audit_log.*       → REFERENCES users(id)  (was: students)
--
-- Tables intentionally unchanged (student-only operations):
--   weekly_diet_plans, student_daily_status, daily_confirmation_tracker
--
-- Note: V17 already fixed menu_reviews to reference users(id).

DO $$
DECLARE
    r RECORD;
BEGIN
    -- ============================================================
    -- 1. user_sessions.user_id → REFERENCES users(id)
    -- ============================================================
    FOR r IN (
        SELECT tc.constraint_name
        FROM information_schema.table_constraints tc
        JOIN information_schema.key_column_usage kcu
            ON tc.constraint_name = kcu.constraint_name
            AND tc.table_schema = kcu.table_schema
        WHERE tc.table_name = 'user_sessions'
          AND tc.constraint_type = 'FOREIGN KEY'
          AND kcu.column_name = 'user_id'
    ) LOOP
        EXECUTE 'ALTER TABLE user_sessions DROP CONSTRAINT ' || quote_ident(r.constraint_name);
    END LOOP;

    -- Remove orphaned rows before adding the new constraint
    DELETE FROM user_sessions
    WHERE user_id IS NOT NULL
      AND NOT EXISTS (SELECT 1 FROM users WHERE users.id = user_sessions.user_id);

    ALTER TABLE user_sessions
        ADD CONSTRAINT fk_user_sessions_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

    -- ============================================================
    -- 2. refresh_tokens.user_id → REFERENCES users(id)
    -- ============================================================
    FOR r IN (
        SELECT tc.constraint_name
        FROM information_schema.table_constraints tc
        JOIN information_schema.key_column_usage kcu
            ON tc.constraint_name = kcu.constraint_name
            AND tc.table_schema = kcu.table_schema
        WHERE tc.table_name = 'refresh_tokens'
          AND tc.constraint_type = 'FOREIGN KEY'
          AND kcu.column_name = 'user_id'
    ) LOOP
        EXECUTE 'ALTER TABLE refresh_tokens DROP CONSTRAINT ' || quote_ident(r.constraint_name);
    END LOOP;

    DELETE FROM refresh_tokens
    WHERE user_id IS NOT NULL
      AND NOT EXISTS (SELECT 1 FROM users WHERE users.id = refresh_tokens.user_id);

    ALTER TABLE refresh_tokens
        ADD CONSTRAINT fk_refresh_tokens_user
        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;

    -- ============================================================
    -- 3. admin_audit_log.actor_id → REFERENCES users(id)
    -- ============================================================
    FOR r IN (
        SELECT tc.constraint_name
        FROM information_schema.table_constraints tc
        JOIN information_schema.key_column_usage kcu
            ON tc.constraint_name = kcu.constraint_name
            AND tc.table_schema = kcu.table_schema
        WHERE tc.table_name = 'admin_audit_log'
          AND tc.constraint_type = 'FOREIGN KEY'
          AND kcu.column_name = 'actor_id'
    ) LOOP
        EXECUTE 'ALTER TABLE admin_audit_log DROP CONSTRAINT ' || quote_ident(r.constraint_name);
    END LOOP;

    DELETE FROM admin_audit_log
    WHERE actor_id IS NOT NULL
      AND NOT EXISTS (SELECT 1 FROM users WHERE users.id = admin_audit_log.actor_id);

    ALTER TABLE admin_audit_log
        ADD CONSTRAINT fk_admin_audit_log_actor
        FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE CASCADE;

    -- ============================================================
    -- 4. admin_audit_log.target_id → REFERENCES users(id)
    -- ============================================================
    FOR r IN (
        SELECT tc.constraint_name
        FROM information_schema.table_constraints tc
        JOIN information_schema.key_column_usage kcu
            ON tc.constraint_name = kcu.constraint_name
            AND tc.table_schema = kcu.table_schema
        WHERE tc.table_name = 'admin_audit_log'
          AND tc.constraint_type = 'FOREIGN KEY'
          AND kcu.column_name = 'target_id'
    ) LOOP
        EXECUTE 'ALTER TABLE admin_audit_log DROP CONSTRAINT ' || quote_ident(r.constraint_name);
    END LOOP;

    DELETE FROM admin_audit_log
    WHERE target_id IS NOT NULL
      AND NOT EXISTS (SELECT 1 FROM users WHERE users.id = admin_audit_log.target_id);

    ALTER TABLE admin_audit_log
        ADD CONSTRAINT fk_admin_audit_log_target
        FOREIGN KEY (target_id) REFERENCES users(id) ON DELETE CASCADE;

END $$;
