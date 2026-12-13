-- Mess Reduction requests now take the student's room from the hostel room records
-- (student_room_records.room_number, text such as P-401) instead of a number the
-- student types. Existing numeric room numbers are kept as their text form.
-- Mess Reduction creates its own tables, so this only runs where the table exists.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema() AND table_name = 'mr_reduction_form'
          AND column_name = 'room_no' AND data_type <> 'character varying'
    ) THEN
        ALTER TABLE mr_reduction_form ALTER COLUMN room_no TYPE VARCHAR(16) USING room_no::text;
    END IF;
END $$;
