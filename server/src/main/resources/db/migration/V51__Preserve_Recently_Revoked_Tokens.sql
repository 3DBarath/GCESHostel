-- V51: Preserve recently-revoked refresh tokens for the rotation grace window
--
-- V33's cleanup_expired_tokens() deletes ALL revoked rows every night. The server
-- rotates (revokes) the refresh token on every use, and AuthService accepts a
-- just-revoked token within a short grace window (REFRESH_GRACE_MINUTES) so an
-- interrupted rotation (app killed between server revoke and client save) doesn't
-- log the user out. Deleting the revoked row the same night turns that replay
-- into "Invalid refresh token" (row gone, not within grace) -> hard logout.
--
-- This redefinition keeps revoked rows for 1 hour (grace window is ~2 minutes),
-- then cleans them up as before. Expired tokens are still deleted immediately.
-- Rows revoked before revoked_at existed (NULL) are hard revokes -> deleted.

CREATE OR REPLACE FUNCTION cleanup_expired_tokens() RETURNS INTEGER AS $$
DECLARE
    deleted_count INTEGER;
BEGIN
    DELETE FROM refresh_tokens
    WHERE expires_at < NOW()
       OR (is_revoked = true AND (revoked_at IS NULL OR revoked_at < NOW() - INTERVAL '1 hour'));
    GET DIAGNOSTICS deleted_count = ROW_COUNT;
    RETURN deleted_count;
END;
$$ LANGUAGE plpgsql;
