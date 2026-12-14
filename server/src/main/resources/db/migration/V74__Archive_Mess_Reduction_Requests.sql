-- Mess Reduction requests are archived, not deleted, four months after the student returns.
-- Archived requests are hidden in Mess Reduction but stay here with their history, so a
-- reopened old mess bill still finds its approved reductions. Requests deleted before this
-- change cannot be brought back.
DO $$
BEGIN
    IF to_regclass('public.mr_reduction_form') IS NOT NULL THEN
        ALTER TABLE mr_reduction_form ADD COLUMN IF NOT EXISTS archived_at TIMESTAMP;
        CREATE INDEX IF NOT EXISTS idx_mr_reduction_form_archived ON mr_reduction_form (archived_at);
    END IF;
END $$;
