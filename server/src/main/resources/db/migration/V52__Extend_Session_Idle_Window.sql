-- V52: Extend session idle window from 7 to 30 days
--
-- cleanup_old_sessions() deleted sessions idle for 7 days. Since AuthService now
-- heartbeats last_activity on every token refresh, the window genuinely means
-- "7 days without opening the app" — too aggressive alongside the 30-day access
-- token and 365-day refresh token. Align the idle window with the access-token
-- lifetime (30 days); the refresh-token expiry remains the absolute ceiling.

CREATE OR REPLACE FUNCTION cleanup_old_sessions() RETURNS INTEGER AS $$
DECLARE
    deleted_count INTEGER;
BEGIN
    DELETE FROM user_sessions
    WHERE last_activity < NOW() - INTERVAL '30 days';
    GET DIAGNOSTICS deleted_count = ROW_COUNT;
    RETURN deleted_count;
END;
$$ LANGUAGE plpgsql;
