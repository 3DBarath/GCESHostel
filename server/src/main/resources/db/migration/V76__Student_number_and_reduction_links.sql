-- Keep register_number for existing clients. The text column preserves leading zeros.
ALTER TABLE users ADD COLUMN IF NOT EXISTS student_number varchar(20);
CREATE UNIQUE INDEX IF NOT EXISTS users_student_number_unique ON users(student_number) WHERE student_number IS NOT NULL;

-- Link a new MR profile in the transaction that creates it. Never transfer an
-- existing profile to another account merely because a number was re-used.
CREATE OR REPLACE FUNCTION hostel_link_new_reduction_profile() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    owner_id text;
BEGIN
    SELECT u.id INTO owner_id FROM users u JOIN students s ON s.user_id=u.id
    WHERE COALESCE(u.student_number,u.register_number::text)=trim(NEW.register_no);
    IF owner_id IS NOT NULL THEN
        INSERT INTO hostel_reduction_identity(mr_student_id,user_id)
        VALUES (NEW.student_id,owner_id) ON CONFLICT(mr_student_id) DO NOTHING;
        IF NOT EXISTS (SELECT 1 FROM hostel_reduction_identity
                       WHERE mr_student_id=NEW.student_id AND user_id=owner_id) THEN
            RAISE EXCEPTION 'Mess reduction profile already belongs to another student';
        END IF;
    END IF;
    RETURN NEW;
END $$;

DO $$
BEGIN
    IF to_regclass('public.mr_student_details') IS NOT NULL THEN
        INSERT INTO hostel_reduction_identity(mr_student_id,user_id)
        SELECT d.student_id,u.id FROM mr_student_details d
        JOIN users u ON COALESCE(u.student_number,u.register_number::text)=trim(d.register_no)
        JOIN students s ON s.user_id=u.id
        ON CONFLICT DO NOTHING;
        CREATE TRIGGER hostel_link_new_reduction_profile AFTER INSERT ON mr_student_details
            FOR EACH ROW EXECUTE FUNCTION hostel_link_new_reduction_profile();
    END IF;
END $$;

CREATE OR REPLACE FUNCTION hostel_keep_reduction_identity() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    linked bigint;
    old_number text := COALESCE(OLD.student_number, OLD.register_number::text);
    new_number text;
BEGIN
    -- Older numeric-only writers must not leave an outdated display value.
    IF NEW.register_number IS DISTINCT FROM OLD.register_number AND NEW.student_number IS NOT DISTINCT FROM OLD.student_number THEN
        NEW.student_number := NULL;
    END IF;
    new_number := COALESCE(NEW.student_number, NEW.register_number::text);
    IF to_regclass('public.mr_student_details') IS NULL OR old_number IS NULL OR new_number IS NULL
       OR old_number = new_number OR NOT EXISTS (SELECT 1 FROM students WHERE user_id=OLD.id) THEN
        RETURN NEW;
    END IF;
    SELECT mr_student_id INTO linked FROM hostel_reduction_identity WHERE user_id=OLD.id;
    IF linked IS NULL THEN
        SELECT student_id INTO linked FROM mr_student_details WHERE register_no=old_number;
        IF linked IS NOT NULL THEN
            INSERT INTO hostel_reduction_identity VALUES (linked, OLD.id);
        END IF;
    END IF;
    IF linked IS NOT NULL THEN
        UPDATE mr_student_details SET register_no=new_number,
            roll_no=CASE WHEN roll_no=old_number THEN new_number ELSE roll_no END
        WHERE student_id=linked;
    END IF;
    RETURN NEW;
END $$;

CREATE OR REPLACE TRIGGER hostel_keep_reduction_identity BEFORE UPDATE OF register_number,student_number ON users
FOR EACH ROW WHEN (OLD.register_number IS DISTINCT FROM NEW.register_number OR OLD.student_number IS DISTINCT FROM NEW.student_number)
EXECUTE FUNCTION hostel_keep_reduction_identity();
