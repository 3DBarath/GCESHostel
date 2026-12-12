-- V63: Hostel membership periods ("stays") for accurate monthly mess billing.
--
-- A stay is one continuous period a student lives in the hostel: from the day
-- they joined (charged) to their last day in the hostel (charged). The account
-- and the stay are different things: an account can be created after the
-- student joined, and removed after the student left. Billing uses the stay
-- dates, never the account dates.
--
-- Removing a student still removes the account from the active hostel (as
-- before), but the stay is closed first and keeps who the student was
-- (register number, name, branch, year, gender). So a student who left in a
-- month is still billed for the days they were in the hostel, and their token
-- history (student_token_history has no foreign key), room records and Mess
-- Reduction requests stay linked to them.
--
-- A student who leaves and later rejoins gets a new stay (and a new account, as
-- before); billing joins the stays by register number, so one register number
-- is billed once per month.

CREATE TABLE student_hostel_stays (
    id                   BIGSERIAL PRIMARY KEY,
    -- users.id of the account this stay belongs to. No foreign key: the stay
    -- outlives the account when the student is removed.
    student_id           VARCHAR(255) NOT NULL,
    -- Who the student was, refreshed while the account exists and frozen when the stay is closed.
    register_no          VARCHAR(32),
    student_name         VARCHAR(255) NOT NULL,
    dept                 VARCHAR(64),
    study_year           INTEGER,
    gender               VARCHAR(16),
    admission_category   VARCHAR(16)  NOT NULL
        CHECK (admission_category IN ('NEW', 'LATERAL', 'TRANSFER', 'REJOIN', 'OTHER')),
    -- First day in the hostel (charged). NULL = not recorded.
    joined_on            DATE,
    -- TRUE for students who were residents before stays were recorded (this
    -- migration). They count as residents from before any billed month; a
    -- joining date can still be recorded for them.
    resident_before_tracking BOOLEAN  NOT NULL DEFAULT FALSE,
    -- When the account was created; a missing joining date matters from this month.
    account_created_at   TIMESTAMPTZ,
    -- Exit. A stay is closed when exit_processed_at is set; the account is removed then.
    exit_reason          VARCHAR(16)
        CHECK (exit_reason IS NULL OR exit_reason IN ('VACATED', 'TRANSFERRED', 'DISCONTINUED', 'GRADUATED', 'OTHER')),
    -- Last day in the hostel (charged). NULL on a closed stay = not recorded yet.
    last_day             DATE,
    exit_processed_at    TIMESTAMPTZ,
    exit_processed_by    VARCHAR(255),
    -- How the exit was processed: OFFICE (Students page), APP (GCESHostel app),
    -- BULK_DELETE, FINAL_YEAR_DELETE, CASCADE_PROMOTION, MIGRATION.
    exit_via             VARCHAR(24),
    notes                VARCHAR(500),
    created_by           VARCHAR(255) NOT NULL,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_by           VARCHAR(255) NOT NULL,
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    version              BIGINT       NOT NULL DEFAULT 0,

    CONSTRAINT ck_stay_dates CHECK (joined_on IS NULL OR last_day IS NULL OR joined_on <= last_day),
    -- Exit details only on a closed stay.
    CONSTRAINT ck_stay_exit CHECK (exit_processed_at IS NOT NULL OR (exit_reason IS NULL AND last_day IS NULL))
);

-- At most one open stay per account.
CREATE UNIQUE INDEX uq_stay_open_per_student ON student_hostel_stays (student_id) WHERE exit_processed_at IS NULL;
CREATE INDEX idx_stay_register ON student_hostel_stays (register_no);
CREATE INDEX idx_stay_dates ON student_hostel_stays (joined_on, last_day);

-- Every change to a stay, with who made it and why.
CREATE TABLE student_stay_audit (
    id          BIGSERIAL PRIMARY KEY,
    stay_id     BIGINT       NOT NULL REFERENCES student_hostel_stays (id),
    actor_id    VARCHAR(255) NOT NULL,
    action      VARCHAR(24)  NOT NULL,
    reason      VARCHAR(500),
    before      JSONB,
    after       JSONB,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_stay_audit_stay ON student_stay_audit (stay_id, created_at);

-- Current residents: one open stay each. Their joining date was never
-- recorded, so it stays NULL and they are marked as residents from before
-- tracking. The category follows the register-number rule the app already uses
-- (students.student_type: LATERAL, TRANSFER, otherwise a regular admission).
INSERT INTO student_hostel_stays (student_id, register_no, student_name, dept, study_year, gender,
                                  admission_category, resident_before_tracking, account_created_at,
                                  created_by, updated_by)
SELECT u.id, CAST(u.register_number AS TEXT), COALESCE(u.name, ''), s.dept, s.year, s.gender,
       CASE UPPER(COALESCE(s.student_type, '')) WHEN 'LATERAL' THEN 'LATERAL' WHEN 'TRANSFER' THEN 'TRANSFER' ELSE 'NEW' END,
       TRUE, s.created_at, 'MIGRATION', 'MIGRATION'
FROM students s JOIN users u ON u.id = s.user_id;

-- A joining date the office already entered in a month's bill (V61) becomes the
-- stay's joining date (the latest month wins).
UPDATE student_hostel_stays st SET joined_on = a.joined_on
FROM (SELECT DISTINCT ON (ad.student_id) ad.student_id, ad.joined_on
      FROM mess_bill_adjustments ad JOIN mess_bill_periods p ON p.id = ad.period_id
      WHERE ad.joined_on IS NOT NULL
      ORDER BY ad.student_id, p.bill_year DESC, p.bill_month DESC) a
WHERE st.student_id = a.student_id;

-- Students already removed but present in a finalized mess bill (their latest
-- revision): keep them as closed stays so a reopened month still bills them.
-- The bill's joining and vacating dates are kept; a last day that was never
-- recorded stays NULL and billing asks for it.
INSERT INTO student_hostel_stays (student_id, register_no, student_name, dept, study_year, gender,
                                  admission_category, joined_on, resident_before_tracking, last_day,
                                  exit_processed_at, exit_processed_by, exit_via, created_by, updated_by)
SELECT DISTINCT ON (l.student_id) l.student_id, l.register_no, l.student_name, l.dept, l.study_year,
       CASE l.hostel WHEN 'POTHIGAI' THEN 'MALE' WHEN 'KAVERI' THEN 'FEMALE' END,
       'NEW', l.joined_on, l.joined_on IS NULL, l.vacated_on,
       now(), 'MIGRATION', 'MIGRATION', 'MIGRATION', 'MIGRATION'
FROM mess_bill_lines l
JOIN mess_bill_periods p ON p.id = l.period_id AND l.revision = p.revision
WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.id = l.student_id)
ORDER BY l.student_id, p.bill_year DESC, p.bill_month DESC;
