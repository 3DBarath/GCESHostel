-- 1. A student's mobile number, so the hostel office and staff can reach the student.
--    Collected in the hostel app at first sign-in; students who signed in earlier are
--    asked for it once before they can use the app. Kept as given (digits, at most 15).
ALTER TABLE students ADD COLUMN IF NOT EXISTS phone_number VARCHAR(15);

-- 2. Room numbers are collected per academic period. A hostel that has no period yet
--    (a new installation) gets one automatically the first time a student needs it,
--    instead of the office opening it by hand. Promotion still opens the next one.
ALTER TABLE academic_periods DROP CONSTRAINT IF EXISTS academic_periods_opened_reason_check;
ALTER TABLE academic_periods ADD CONSTRAINT academic_periods_opened_reason_check
    CHECK (opened_reason IN ('PROMOTION', 'OFFICE', 'AUTOMATIC'));
