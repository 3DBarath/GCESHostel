-- Clear stale FCM tokens for students with no active session (logged-out / orphaned installs).
-- Idempotent: only clears where fcm_token is still set and no active user_sessions row exists.
UPDATE users
SET fcm_token = NULL
WHERE fcm_token IS NOT NULL
  AND id IN (SELECT user_id FROM students)
  AND NOT EXISTS (
    SELECT 1 FROM user_sessions us
    WHERE us.user_id = users.id
      AND us.is_active = true
  );
