-- V49: Exclude halted tokens from daily archival into student_token_history
-- Guarantees that cancelled/halted tokens do not enter the historical ledger
-- or appear on students' monthly billing reports.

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
      );

    GET DIAGNOSTICS archived_count = ROW_COUNT;
    RETURN archived_count;
END;
$$;

-- One-time cleanup: purge any records accidentally archived for currently halted
-- tokens during the current weekly cycle (including yesterday's halted token).
DELETE FROM student_token_history sth
USING menu_tokens mt
WHERE sth.token_id = mt.id
  AND mt.is_halted = true
  AND sth.date >= CURRENT_DATE - INTERVAL '7 days';

