-- V54 fixed two production audit issues. Its session-retention change is already
-- present in V52; its timezone change was never committed to this branch.
-- Apply the timezone fix here so a fresh install and existing database agree.

CREATE OR REPLACE FUNCTION sync_daily_status_from_weekly()
RETURNS TRIGGER AS $$
DECLARE
    tomorrow_day VARCHAR;
    is_verified_status BOOLEAN;
BEGIN
    tomorrow_day := TRIM(LOWER(TO_CHAR((NOW() AT TIME ZONE 'Asia/Kolkata') + INTERVAL '1 day', 'day')));

    SELECT is_verified INTO is_verified_status
    FROM student_daily_status
    WHERE student_id = NEW.student_id;

    IF is_verified_status IS FALSE OR is_verified_status IS NULL THEN
        UPDATE student_daily_status
        SET
            next_day_bf = COALESCE((NEW.meal_preferences -> tomorrow_day ->> 'breakfast')::boolean, false),
            next_day_ln = COALESCE((NEW.meal_preferences -> tomorrow_day ->> 'lunch')::boolean, false),
            next_day_dn = COALESCE((NEW.meal_preferences -> tomorrow_day ->> 'dinner')::boolean, false)
        WHERE student_id = NEW.student_id;

        IF NOT FOUND THEN
            INSERT INTO student_daily_status (student_id, next_day_bf, next_day_ln, next_day_dn, is_verified)
            VALUES (
                NEW.student_id,
                COALESCE((NEW.meal_preferences -> tomorrow_day ->> 'breakfast')::boolean, false),
                COALESCE((NEW.meal_preferences -> tomorrow_day ->> 'lunch')::boolean, false),
                COALESCE((NEW.meal_preferences -> tomorrow_day ->> 'dinner')::boolean, false),
                false
            );
        END IF;
    END IF;

    RETURN NEW;
END;
$$ LANGUAGE plpgsql;
