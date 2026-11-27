-- V32: Add Missing Foreign Key Constraints
--
-- Audit finding: two tables have user_id/student_id columns without FK
-- constraints, creating referential-integrity gaps:
--   1. announcements.user_id — no FK at all (orphaned rows possible)
--   2. student_permanent_subscriptions.student_id — no FK at all
--      (the V29 comment says "FK to students" but it was never created)

-- ============================================================
-- 1. announcements.user_id → REFERENCES users(id)
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE table_name = 'announcements'
          AND constraint_type = 'FOREIGN KEY'
          AND constraint_name = 'fk_announcements_user'
    ) THEN
        -- Remove orphaned rows before adding the constraint
        DELETE FROM announcements
        WHERE user_id IS NOT NULL
          AND NOT EXISTS (SELECT 1 FROM users WHERE users.id = announcements.user_id);

        ALTER TABLE announcements
            ADD CONSTRAINT fk_announcements_user
            FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE;
    END IF;
END $$;

-- ============================================================
-- 2. student_permanent_subscriptions.student_id → REFERENCES students(user_id)
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE table_name = 'student_permanent_subscriptions'
          AND constraint_type = 'FOREIGN KEY'
          AND constraint_name = 'fk_perm_subs_student'
    ) THEN
        -- Remove orphaned rows before adding the constraint
        DELETE FROM student_permanent_subscriptions
        WHERE student_id IS NOT NULL
          AND NOT EXISTS (SELECT 1 FROM students WHERE students.user_id = student_permanent_subscriptions.student_id);

        ALTER TABLE student_permanent_subscriptions
            ADD CONSTRAINT fk_perm_subs_student
            FOREIGN KEY (student_id) REFERENCES students(user_id) ON DELETE CASCADE;
    END IF;
END $$;
