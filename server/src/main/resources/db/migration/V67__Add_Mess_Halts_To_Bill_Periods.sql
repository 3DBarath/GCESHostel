-- Mess halts for a group of students (direct mess reduction): a date range and who it
-- applies to (all students, a hostel, departments, years, or department and year).
-- Stored with the month like the dates closed for everyone, so they are locked with
-- the month and kept in the finalized snapshot.
-- Each element: {"from":"YYYY-MM-DD","to":"YYYY-MM-DD","reason":"...","targets":[{"hostel":null,"dept":"ECE","year":3}]}
ALTER TABLE mess_bill_periods ADD COLUMN IF NOT EXISTS mess_halts JSONB NOT NULL DEFAULT '[]'::jsonb;
