-- Mess Reduction notices for students now reach the GCES Hostel app inbox: approvals,
-- rejections and the request to visit the hostel office before its final approval.
-- Sent by the system only; the office composer keeps its own categories.
ALTER TABLE notification_messages DROP CONSTRAINT IF EXISTS notification_messages_category_check;
ALTER TABLE notification_messages ADD CONSTRAINT notification_messages_category_check
    CHECK (category IN ('ANNOUNCEMENT', 'ROOM_UPDATE', 'MESS_BILL', 'MESS_UPDATE', 'ADMINISTRATIVE', 'MESS_REDUCTION'));
