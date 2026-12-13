-- Mess reduction requests now record the deduction (HOLIDAY_DEDUCTION_DAYS) they
-- were counted with. Reduced days are the days between the leaving day and the
-- arrival day (both billed) minus that deduction. Requests saved before this
-- keep NULL: their deduction is worked out from the days they stored with the
-- old count. Nothing existing is changed.
-- Mess Reduction creates its own tables, so this only runs where the table exists.
DO $$
BEGIN
    IF to_regclass('mr_reduction_form') IS NOT NULL THEN
        ALTER TABLE mr_reduction_form ADD COLUMN IF NOT EXISTS holiday_deduction_days INTEGER;
    END IF;
END $$;
