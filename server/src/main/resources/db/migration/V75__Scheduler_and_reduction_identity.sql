CREATE TABLE IF NOT EXISTS shedlock (
    name varchar(64) PRIMARY KEY,
    lock_until timestamp NOT NULL,
    locked_at timestamp NOT NULL,
    locked_by varchar(255) NOT NULL
);

-- Only restore attendance that this job actually changed.
CREATE TABLE hostel_reduction_absence (
    user_id text PRIMARY KEY REFERENCES students(user_id) ON DELETE CASCADE,
    return_on date NOT NULL
);

-- Independent of MR installation order. Capture the permanent link before
-- replacing the temporary counselling number. Never reassign an existing link.
CREATE TABLE hostel_reduction_identity (
    mr_student_id bigint PRIMARY KEY,
    user_id text NOT NULL UNIQUE
);

CREATE FUNCTION hostel_keep_reduction_identity() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    linked bigint;
BEGIN
    IF to_regclass('public.mr_student_details') IS NULL OR OLD.register_number IS NULL
       OR NOT EXISTS (SELECT 1 FROM students WHERE user_id=OLD.id) THEN
        RETURN NEW;
    END IF;
    SELECT mr_student_id INTO linked FROM hostel_reduction_identity WHERE user_id=OLD.id;
    IF linked IS NULL THEN
        SELECT student_id INTO linked FROM mr_student_details WHERE register_no=OLD.register_number::text;
        IF linked IS NOT NULL THEN
            INSERT INTO hostel_reduction_identity VALUES (linked, OLD.id);
        END IF;
    END IF;
    IF linked IS NOT NULL AND NEW.register_number IS NOT NULL THEN
        UPDATE mr_student_details SET register_no=NEW.register_number::text,
            roll_no=CASE WHEN roll_no=OLD.register_number::text THEN NEW.register_number::text ELSE roll_no END
        WHERE student_id=linked;
    END IF;
    RETURN NEW;
END $$;

CREATE TRIGGER hostel_keep_reduction_identity BEFORE UPDATE OF register_number ON users
FOR EACH ROW WHEN (OLD.register_number IS DISTINCT FROM NEW.register_number)
EXECUTE FUNCTION hostel_keep_reduction_identity();

DO $$
BEGIN
    IF to_regclass('public.mr_student_details') IS NOT NULL THEN
        INSERT INTO hostel_reduction_identity
        SELECT d.student_id,u.id FROM mr_student_details d
        JOIN users u ON u.register_number::text=d.register_no
        JOIN students s ON s.user_id=u.id;
    END IF;
END $$;
