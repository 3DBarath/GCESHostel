-- A departure the office knows about in advance (for example a student leaving at
-- the end of the month). The account stays usable until then; billing ends the
-- stay on the planned day; removing the student afterwards takes the planned day
-- and reason as the recorded exit. Only an open stay can carry a plan.
ALTER TABLE student_hostel_stays
    ADD COLUMN IF NOT EXISTS planned_last_day     DATE,
    ADD COLUMN IF NOT EXISTS planned_exit_reason  VARCHAR(20),
    ADD COLUMN IF NOT EXISTS planned_note         TEXT,
    ADD COLUMN IF NOT EXISTS planned_by           VARCHAR(255),
    ADD COLUMN IF NOT EXISTS planned_at           TIMESTAMPTZ;

ALTER TABLE student_hostel_stays
    ADD CONSTRAINT ck_stay_planned_reason CHECK (
        planned_exit_reason IS NULL OR planned_exit_reason IN ('VACATED', 'TRANSFERRED', 'DISCONTINUED', 'GRADUATED', 'OTHER')
    ),
    ADD CONSTRAINT ck_stay_planned CHECK (
        planned_last_day IS NULL
        OR (exit_processed_at IS NULL AND planned_exit_reason IS NOT NULL
            AND (joined_on IS NULL OR planned_last_day >= joined_on))
    );

-- The nightly archive (the token ledger billing reads) skips a student whose
-- planned last day is before the meal day: they are no longer in the hostel.
-- Same signature and behaviour as V49 otherwise.
CREATE OR REPLACE FUNCTION archive_active_tokens_for_day(
    target_date DATE,
    target_day VARCHAR(255)
)
RETURNS INTEGER
LANGUAGE plpgsql
AS $$
DECLARE
    archived_count INTEGER;
BEGIN
    INSERT INTO student_token_history (student_id, date, meal_time, token_id, token_name)
    SELECT sat.student_id,
           target_date,
           mt.meal_time,
           mt.id,
           mt.token_name
    FROM student_active_tokens sat
    JOIN menu_tokens mt ON sat.token_id = mt.id
    WHERE mt.day = target_day
      AND mt.is_halted = false
      AND NOT EXISTS (
          SELECT 1
          FROM student_token_history h
          WHERE h.student_id = sat.student_id
            AND h.date = target_date
            AND h.token_id = mt.id
      )
      AND NOT EXISTS (
          SELECT 1
          FROM student_hostel_stays st
          WHERE st.student_id = sat.student_id
            AND st.exit_processed_at IS NULL
            AND st.planned_last_day IS NOT NULL
            AND st.planned_last_day < target_date
      );

    GET DIAGNOSTICS archived_count = ROW_COUNT;
    RETURN archived_count;
END;
$$;
