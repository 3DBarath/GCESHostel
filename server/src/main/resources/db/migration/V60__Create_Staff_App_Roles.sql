-- Central per-application responsibilities for staff members.
--
-- GCESHostel `users` stays the single identity + credential store. This table
-- records which responsibilities a staff member holds in the other hostel
-- applications (Kaveri Outpass, MessReduction) and the scope of each one.
-- It is written ONLY by GCESHostel (managed from GCESOffice) and read by the
-- Outpass and MessReduction services.
--
-- Rows are never deleted when access is removed: `revoked_at` is set instead,
-- so revocations replicate through IncrementalSyncService (which is additive).
-- The id is a text UUID so rows created on different nodes never collide.

CREATE TABLE IF NOT EXISTS staff_app_roles (
    id          VARCHAR(36)  PRIMARY KEY,
    user_id     VARCHAR(255) NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    app         VARCHAR(30)  NOT NULL,
    role        VARCHAR(40)  NOT NULL,
    gender      VARCHAR(10),
    year        INTEGER,
    department  VARCHAR(255),
    granted_by  VARCHAR(255),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    revoked_at  TIMESTAMPTZ,
    revoked_by  VARCHAR(255),
    CONSTRAINT chk_staff_app_roles_app_role CHECK (
        (app = 'OUTPASS' AND role IN ('FACULTY_ADVISOR', 'WARDEN', 'CONTROLLER', 'ADMIN'))
        OR (app = 'MESS_REDUCTION' AND role IN ('DEPUTY_WARDEN', 'WARDEN', 'OFFICE', 'ADMIN'))
    ),
    CONSTRAINT chk_staff_app_roles_gender CHECK (gender IS NULL OR gender IN ('MALE', 'FEMALE')),
    CONSTRAINT chk_staff_app_roles_year CHECK (year IS NULL OR year BETWEEN 0 AND 4)
);

-- One row per (person, app, role, scope); re-granting re-activates the row.
CREATE UNIQUE INDEX IF NOT EXISTS uq_staff_app_roles_scope
    ON staff_app_roles (user_id, app, role, COALESCE(gender, ''), COALESCE(year, -1), COALESCE(department, ''));

CREATE INDEX IF NOT EXISTS idx_staff_app_roles_user_active
    ON staff_app_roles (user_id) WHERE revoked_at IS NULL;

CREATE INDEX IF NOT EXISTS idx_staff_app_roles_app_role_active
    ON staff_app_roles (app, role) WHERE revoked_at IS NULL;

-- Keep updated_at current for incremental sync (function created by V48).
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_proc WHERE proname = 'set_updated_at') THEN
        DROP TRIGGER IF EXISTS trg_staff_app_roles_updated_at ON staff_app_roles;
        CREATE TRIGGER trg_staff_app_roles_updated_at
            BEFORE UPDATE ON staff_app_roles
            FOR EACH ROW EXECUTE FUNCTION set_updated_at();
    END IF;
END $$;

-- Carry over Outpass roles if an earlier deployment added staffs.outpass_role /
-- staffs.outpass_year (the single-role design this table replaces). Those
-- columns are left in place and are no longer read.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'staffs' AND column_name = 'outpass_role'
    ) AND EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'staffs' AND column_name = 'outpass_year'
    ) THEN
        EXECUTE $sql$
            INSERT INTO staff_app_roles (id, user_id, app, role, year, department, granted_by)
            SELECT gen_random_uuid()::text,
                   s.user_id,
                   'OUTPASS',
                   s.outpass_role,
                   CASE WHEN s.outpass_role IN ('FACULTY_ADVISOR', 'WARDEN') THEN s.outpass_year END,
                   CASE WHEN s.outpass_role = 'FACULTY_ADVISOR' THEN s.department END,
                   'MIGRATION_V60'
            FROM staffs s
            WHERE s.outpass_role IN ('FACULTY_ADVISOR', 'WARDEN', 'CONTROLLER', 'ADMIN')
              AND (s.outpass_year IS NULL OR s.outpass_year BETWEEN 0 AND 4)
            ON CONFLICT DO NOTHING
        $sql$;
    END IF;
END $$;
