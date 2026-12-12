-- Application settings of Mess Reduction and Outpass, changed from GCES Office.
--
-- The values themselves stay where each application reads them
-- (mr_system_settings for Mess Reduction, op_settings for Outpass), so there is
-- one copy of each setting. GCES Office is the only place they are changed, and
-- every change is recorded here with the person, the reason and the old and new
-- values.
CREATE TABLE IF NOT EXISTS app_settings_audit (
    id           BIGSERIAL PRIMARY KEY,
    app          VARCHAR(32)  NOT NULL CHECK (app IN ('MESS_REDUCTION', 'OUTPASS')),
    setting_key  VARCHAR(64)  NOT NULL,
    old_value    TEXT,
    new_value    TEXT         NOT NULL,
    actor_id     VARCHAR(255) NOT NULL,
    reason       TEXT         NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_app_settings_audit_key ON app_settings_audit (app, setting_key, created_at DESC);
