-- V61: Monthly mess billing (GCESOffice).
--
-- The bill is computed from the central records (students, student_token_history,
-- approved MessReduction forms). Only what the office decides is stored here:
-- the month's expense totals, approved rates, common reduction dates, the
-- purchase total and approved rate of each token type, and per-student
-- adjustments. Token types are not fixed columns: they are the tokens the mess
-- head creates in the weekly menu (menu_tokens), so a new token type needs no
-- schema change. A finalized month keeps a snapshot of every student line, so a
-- finalized bill never changes when the source data changes later.

-- Room numbers are kept per academic period in student_room_records (V62),
-- not on the student row, so a change never overwrites the history.

-- When the student record was created. Existing rows stay NULL (unknown), so
-- they are never excluded from an earlier month by mistake; new rows get the
-- insert time.
ALTER TABLE students ADD COLUMN IF NOT EXISTS created_at TIMESTAMPTZ;
ALTER TABLE students ALTER COLUMN created_at SET DEFAULT now();

CREATE TABLE mess_bill_periods (
    id                      BIGSERIAL PRIMARY KEY,
    bill_year               INTEGER      NOT NULL,
    bill_month              INTEGER      NOT NULL CHECK (bill_month BETWEEN 1 AND 12),
    status                  VARCHAR(16)  NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'FINALIZED')),
    revision                INTEGER      NOT NULL DEFAULT 0,

    -- Expense totals for both hostels (NULL = not entered yet, 0 = entered as zero)
    grocery_amount          NUMERIC(14, 2),
    rice_amount             NUMERIC(14, 2),
    vegetables_amount       NUMERIC(14, 2),
    milk_amount             NUMERIC(14, 2),
    gas_amount              NUMERIC(14, 2),
    miscellaneous_amount    NUMERIC(14, 2),
    bread_jam_amount        NUMERIC(14, 2),
    guest_income_amount     NUMERIC(14, 2),
    workers_salary_amount   NUMERIC(14, 2),

    -- Rates approved by the office (the calculated rates are derived, never stored as input)
    approved_daily_rate     NUMERIC(10, 2),
    approved_salary_rate    NUMERIC(10, 2),

    common_reduction_dates  JSONB        NOT NULL DEFAULT '[]'::jsonb,
    -- One entry per token type: [{"name": "Egg", "purchase": 8460.00, "approvedRate": 7.00}, ...]
    token_charges           JSONB        NOT NULL DEFAULT '[]'::jsonb,

    -- Figures fixed at finalization (divisors, calculated rates, totals)
    finalized_summary       JSONB,

    created_by              VARCHAR(255) NOT NULL,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_by              VARCHAR(255) NOT NULL,
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    finalized_by            VARCHAR(255),
    finalized_at            TIMESTAMPTZ,
    version                 BIGINT       NOT NULL DEFAULT 0,

    CONSTRAINT uq_mess_bill_period UNIQUE (bill_year, bill_month)
);

CREATE TABLE mess_bill_adjustments (
    id             BIGSERIAL PRIMARY KEY,
    period_id      BIGINT        NOT NULL REFERENCES mess_bill_periods (id),
    student_id     VARCHAR(255)  NOT NULL,
    joined_on      DATE,
    vacated_on     DATE,
    previous_dues  NUMERIC(12, 2) NOT NULL DEFAULT 0 CHECK (previous_dues >= 0),
    remarks        VARCHAR(500),
    updated_by     VARCHAR(255)  NOT NULL,
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uq_mess_bill_adjustment UNIQUE (period_id, student_id),
    CONSTRAINT ck_mess_bill_adjustment_dates CHECK (joined_on IS NULL OR vacated_on IS NULL OR joined_on <= vacated_on)
);

-- Snapshot of every student line at finalization. Lines of earlier revisions
-- are kept when a month is reopened and finalized again.
CREATE TABLE mess_bill_lines (
    id                BIGSERIAL PRIMARY KEY,
    period_id         BIGINT        NOT NULL REFERENCES mess_bill_periods (id),
    revision          INTEGER       NOT NULL,
    hostel            VARCHAR(16)   NOT NULL,
    serial_no         INTEGER       NOT NULL,
    student_id        VARCHAR(255)  NOT NULL,
    register_no       VARCHAR(32),
    student_name      VARCHAR(255)  NOT NULL,
    dept              VARCHAR(64),
    study_year        INTEGER,
    room_number       VARCHAR(16),
    month_days        INTEGER       NOT NULL,
    admission_days    INTEGER       NOT NULL,
    common_days       INTEGER       NOT NULL,
    reduction_days    INTEGER       NOT NULL,
    mess_days         INTEGER       NOT NULL,
    mess_amount       NUMERIC(12, 2) NOT NULL,
    -- One entry per token type of the month: [{"name": "Egg", "count": 8, "amount": 56.00}, ...]
    token_charges     JSONB         NOT NULL DEFAULT '[]'::jsonb,
    salary_amount     NUMERIC(12, 2) NOT NULL,
    current_amount    NUMERIC(12, 2) NOT NULL,
    previous_dues     NUMERIC(12, 2) NOT NULL,
    total_amount      NUMERIC(12, 2) NOT NULL,
    joined_on         DATE,
    vacated_on        DATE,
    detail            JSONB         NOT NULL DEFAULT '{}'::jsonb,
    CONSTRAINT uq_mess_bill_line UNIQUE (period_id, revision, student_id)
);

CREATE INDEX idx_mess_bill_lines_period ON mess_bill_lines (period_id, revision, hostel, serial_no);

CREATE TABLE mess_bill_audit (
    id          BIGSERIAL PRIMARY KEY,
    period_id   BIGINT       NOT NULL REFERENCES mess_bill_periods (id),
    actor_id    VARCHAR(255) NOT NULL,
    action      VARCHAR(48)  NOT NULL,
    detail      JSONB        NOT NULL DEFAULT '{}'::jsonb,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_mess_bill_audit_period ON mess_bill_audit (period_id, created_at);
