-- A student who was already living in the hostel when they are added to the app.
-- Their stay starts on the first day of the month they are added in (set by the server).
ALTER TABLE student_hostel_stays DROP CONSTRAINT IF EXISTS student_hostel_stays_admission_category_check;
ALTER TABLE student_hostel_stays ADD CONSTRAINT student_hostel_stays_admission_category_check
    CHECK (admission_category IN ('NEW', 'LATERAL', 'TRANSFER', 'REJOIN', 'EXISTING', 'OTHER'));
