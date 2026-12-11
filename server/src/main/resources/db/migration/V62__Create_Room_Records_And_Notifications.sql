-- V62: Academic-period room records and the notification centre.
--
-- Room records
--   An academic period is opened per hostel, either by the HEAD's promotion
--   (a new academic year) or by the hostel office (first rollout). While a
--   hostel has an open period, each of its students needs a room record in it:
--   a room number, or a declaration that no room is allotted yet.
--   Records are never overwritten. A correction or a move ends the current
--   record and points it to its replacement, so the room a student had on any
--   date can be read back for billing and audit.
--   student_id has no foreign key on purpose: graduating students are removed
--   from students and users by the existing promotion workflow, and their room
--   history must stay. The register number and name are kept as a snapshot.
--
-- Notification centre
--   One row per message and one row per recipient. Push status is recorded as
--   it is known: a message accepted by the push provider is SUBMITTED, not
--   delivered. delivered_at is set only when the student's own signed-in app
--   fetches the message from the server, and read_at when the student opens it.

CREATE TABLE academic_periods (
    id                       BIGSERIAL    PRIMARY KEY,
    hostel                   VARCHAR(16)  NOT NULL CHECK (hostel IN ('POTHIGAI', 'KAVERI')),
    label                    VARCHAR(40)  NOT NULL,
    opened_reason            VARCHAR(16)  NOT NULL CHECK (opened_reason IN ('PROMOTION', 'OFFICE')),
    opened_by                VARCHAR(64)  NOT NULL,
    opened_at                TIMESTAMPTZ  NOT NULL DEFAULT now(),
    closed_at                TIMESTAMPTZ,
    -- How long a "no room allotted yet" declaration is accepted before the
    -- student is asked again. Set by the office per period.
    not_allotted_grace_days  INT          NOT NULL DEFAULT 7 CHECK (not_allotted_grace_days BETWEEN 1 AND 60)
);
-- At most one open period per hostel.
CREATE UNIQUE INDEX uq_academic_periods_open ON academic_periods (hostel) WHERE closed_at IS NULL;

CREATE TABLE student_room_records (
    id                       BIGSERIAL    PRIMARY KEY,
    period_id                BIGINT       NOT NULL REFERENCES academic_periods (id),
    student_id               VARCHAR(255) NOT NULL,
    register_no              VARCHAR(20),
    student_name             VARCHAR(255),
    hostel                   VARCHAR(16)  NOT NULL,
    status                   VARCHAR(16)  NOT NULL CHECK (status IN ('ROOM', 'NOT_ALLOTTED')),
    room_number              VARCHAR(16),
    -- First day the student lived in this room. A correction keeps the date
    -- of the record it corrects; a move starts on the move date.
    effective_from           DATE         NOT NULL,
    source                   VARCHAR(16)  NOT NULL CHECK (source IN ('STUDENT', 'OFFICE')),
    recorded_by              VARCHAR(64)  NOT NULL,
    recorded_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    note                     VARCHAR(200),
    ended_at                 TIMESTAMPTZ,
    -- CORRECTED: the record was wrong and is void; MOVED: the student left the
    -- room on the next record's effective date; PROMOTED: the student was
    -- promoted and must confirm the room again.
    end_reason               VARCHAR(16)  CHECK (end_reason IN ('CORRECTED', 'MOVED', 'PROMOTED')),
    replaced_by              BIGINT       REFERENCES student_room_records (id),
    correction_requested_at  TIMESTAMPTZ,
    correction_requested_by  VARCHAR(64),
    correction_reason        VARCHAR(200),
    CHECK ((status = 'ROOM' AND room_number IS NOT NULL) OR (status = 'NOT_ALLOTTED' AND room_number IS NULL)),
    CHECK ((ended_at IS NULL) = (end_reason IS NULL))
);
-- At most one current record per student and period.
CREATE UNIQUE INDEX uq_room_records_current ON student_room_records (student_id, period_id) WHERE ended_at IS NULL;
CREATE INDEX idx_room_records_student ON student_room_records (student_id, effective_from);
CREATE INDEX idx_room_records_period ON student_room_records (period_id, recorded_at);

CREATE TABLE notification_messages (
    id               BIGSERIAL     PRIMARY KEY,
    category         VARCHAR(24)   NOT NULL CHECK (category IN ('ANNOUNCEMENT', 'ROOM_UPDATE', 'MESS_BILL', 'MESS_UPDATE', 'ADMINISTRATIVE')),
    title            VARCHAR(120)  NOT NULL,
    body             VARCHAR(1000) NOT NULL,
    -- An in-app screen from a fixed list (see NotificationCentreService); never a URL.
    deep_link        VARCHAR(32),
    audience_kind    VARCHAR(16)   NOT NULL CHECK (audience_kind IN ('SELECTED', 'GROUP', 'SYSTEM')),
    audience_summary VARCHAR(300)  NOT NULL,
    created_by       VARCHAR(64),
    created_at       TIMESTAMPTZ   NOT NULL DEFAULT now(),
    -- Prevents the same message being created twice (a resubmitted request, or
    -- the automatic promotion notice for the same period).
    dedupe_key       VARCHAR(160)  UNIQUE,
    recipient_count  INT           NOT NULL DEFAULT 0
);
CREATE INDEX idx_notification_messages_created ON notification_messages (created_at DESC);

CREATE TABLE notification_recipients (
    id                 BIGSERIAL    PRIMARY KEY,
    message_id         BIGINT       NOT NULL REFERENCES notification_messages (id),
    user_id            VARCHAR(255) NOT NULL,
    register_no        VARCHAR(20),
    recipient_name     VARCHAR(255),
    -- PENDING, SUBMITTED, NO_DEVICE, PROVIDER_UNAVAILABLE, FAILED, TOKEN_INVALID, SKIPPED_DISABLED
    push_status        VARCHAR(24)  NOT NULL DEFAULT 'PENDING',
    push_detail        VARCHAR(200),
    push_attempted_at  TIMESTAMPTZ,
    delivered_at       TIMESTAMPTZ,
    read_at            TIMESTAMPTZ,
    UNIQUE (message_id, user_id)
);
CREATE INDEX idx_notification_recipients_user ON notification_recipients (user_id, message_id DESC);
