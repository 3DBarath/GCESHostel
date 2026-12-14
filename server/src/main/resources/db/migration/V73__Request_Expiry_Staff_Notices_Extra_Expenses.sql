-- 1. Mess Reduction requests that are not fully approved by the end of their leaving
--    day now expire (status 'Expired'). Mess Reduction creates its own tables, so the
--    status checks are only widened where the tables exist; nothing existing changes.
DO $$
DECLARE
    statuses TEXT := '''PendingWarden'', ''PendingDeputyWarden'', ''PendingOffice'', ''Approved'', '
                  || '''RejectedWarden'', ''RejectedDeputyWarden'', ''RejectedOffice'', ''Expired''';
BEGIN
    IF to_regclass('mr_reduction_form') IS NOT NULL THEN
        ALTER TABLE mr_reduction_form DROP CONSTRAINT IF EXISTS mr_reduction_form_current_status_check;
        EXECUTE 'ALTER TABLE mr_reduction_form ADD CONSTRAINT mr_reduction_form_current_status_check CHECK (current_status IN (' || statuses || '))';
        ALTER TABLE mr_reduction_form DROP CONSTRAINT IF EXISTS mr_reduction_form_rejected_stage_check;
        EXECUTE 'ALTER TABLE mr_reduction_form ADD CONSTRAINT mr_reduction_form_rejected_stage_check CHECK (rejected_stage IN (' || statuses || '))';
        ALTER TABLE mr_reduction_form DROP CONSTRAINT IF EXISTS mr_reduction_form_resume_stage_check;
        EXECUTE 'ALTER TABLE mr_reduction_form ADD CONSTRAINT mr_reduction_form_resume_stage_check CHECK (resume_stage IN (' || statuses || '))';
    END IF;
    IF to_regclass('mr_reduction_form_history') IS NOT NULL THEN
        ALTER TABLE mr_reduction_form_history DROP CONSTRAINT IF EXISTS mr_reduction_form_history_from_status_check;
        EXECUTE 'ALTER TABLE mr_reduction_form_history ADD CONSTRAINT mr_reduction_form_history_from_status_check CHECK (from_status IN (' || statuses || '))';
        ALTER TABLE mr_reduction_form_history DROP CONSTRAINT IF EXISTS mr_reduction_form_history_to_status_check;
        EXECUTE 'ALTER TABLE mr_reduction_form_history ADD CONSTRAINT mr_reduction_form_history_to_status_check CHECK (to_status IN (' || statuses || '))';
    END IF;
END $$;

-- 2. Staff notices from Mess Reduction and Outpass (new request in your queue, daily
--    summary) reach staff through the GCES Hostel app inbox and phone push.
ALTER TABLE notification_messages DROP CONSTRAINT IF EXISTS notification_messages_category_check;
ALTER TABLE notification_messages ADD CONSTRAINT notification_messages_category_check
    CHECK (category IN ('ANNOUNCEMENT', 'ROOM_UPDATE', 'MESS_BILL', 'MESS_UPDATE', 'ADMINISTRATIVE', 'MESS_REDUCTION',
                        'MESS_REDUCTION_STAFF', 'OUTPASS_STAFF'));

-- 3. Items the office adds for one month's mess bill beyond the standard expenses
--    (for example "Pasta"): [{"label": "...", "amount": 1234.50}]. They belong to that
--    month only and are part of its finalized snapshot.
ALTER TABLE mess_bill_periods ADD COLUMN IF NOT EXISTS extra_expenses JSONB NOT NULL DEFAULT '[]'::jsonb;
