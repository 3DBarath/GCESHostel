ALTER TABLE staffs
    ADD COLUMN IF NOT EXISTS outpass_role VARCHAR(30),
    ADD COLUMN IF NOT EXISTS outpass_year INTEGER;

ALTER TABLE staffs
    ADD CONSTRAINT chk_staffs_outpass_role
        CHECK (outpass_role IS NULL OR outpass_role IN ('FACULTY_ADVISOR', 'WARDEN', 'CONTROLLER', 'ADMIN')),
    ADD CONSTRAINT chk_staffs_outpass_year
        CHECK (outpass_year IS NULL OR outpass_year BETWEEN 0 AND 4),
    ADD CONSTRAINT chk_staffs_outpass_scope CHECK (
        outpass_role IS NULL
        OR (outpass_role = 'FACULTY_ADVISOR' AND department IS NOT NULL AND outpass_year BETWEEN 1 AND 4)
        OR (outpass_role = 'WARDEN' AND outpass_year BETWEEN 0 AND 4)
        OR (outpass_role IN ('CONTROLLER', 'ADMIN'))
    );

CREATE INDEX IF NOT EXISTS idx_staffs_outpass_role ON staffs(outpass_role);
