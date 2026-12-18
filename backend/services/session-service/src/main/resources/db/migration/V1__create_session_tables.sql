CREATE TABLE sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    booking_id BIGINT NULL,
    request_id BIGINT NULL,
    teacher_id BIGINT NOT NULL,
    learner_id BIGINT NULL,
    room_name VARCHAR(120) NOT NULL,
    scheduled_start DATETIME(3) NOT NULL,
    scheduled_end DATETIME(3) NOT NULL,
    actual_start DATETIME(3) NULL,
    actual_end DATETIME(3) NULL,
    effective_minutes INT NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL,
    no_show_user_id BIGINT NULL,
    provider VARCHAR(20) NOT NULL DEFAULT 'JITSI',
    session_mode VARCHAR(24) NOT NULL DEFAULT 'PEER_1ON1',
    max_participants INT NOT NULL DEFAULT 2,
    safety_flagged BOOLEAN NOT NULL DEFAULT FALSE,
    agenda VARCHAR(1000) NULL,
    prep_links_json TEXT NULL,
    dispute_reason VARCHAR(1000) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT uq_sessions_booking UNIQUE (booking_id),
    CONSTRAINT uq_sessions_room UNIQUE (room_name),
    CONSTRAINT chk_session_status CHECK (status IN (
        'SCHEDULED', 'LIVE', 'AWAITING_CONFIRMATION', 'COMPLETED',
        'CANCELLED', 'NO_SHOW_TEACHER', 'NO_SHOW_LEARNER', 'DISPUTED', 'RESOLVED_BY_ADMIN'
    )),
    CONSTRAINT chk_session_provider CHECK (provider IN ('JITSI', 'AGORA')),
    CONSTRAINT chk_session_mode CHECK (session_mode IN ('PEER_1ON1', 'MENTOR_1ON1', 'BROADCAST_WEBINAR'))
);

CREATE INDEX ix_sessions_teacher_status ON sessions (teacher_id, status, scheduled_start);
CREATE INDEX ix_sessions_learner_status ON sessions (learner_id, status, scheduled_start);
CREATE INDEX ix_sessions_status_start ON sessions (status, scheduled_start);

CREATE TABLE session_participants (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    first_join_at DATETIME(3) NULL,
    last_leave_at DATETIME(3) NULL,
    total_seconds INT NOT NULL DEFAULT 0,
    confirmed_at DATETIME(3) NULL,
    CONSTRAINT uq_session_participant UNIQUE (session_id, user_id),
    CONSTRAINT fk_part_session FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE CASCADE,
    CONSTRAINT chk_part_role CHECK (role IN ('TEACHER', 'LEARNER', 'MENTOR', 'MENTEE', 'HOST', 'ATTENDEE'))
);

CREATE INDEX ix_part_user ON session_participants (user_id, session_id);

CREATE TABLE session_events (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_event_session FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE CASCADE,
    CONSTRAINT chk_event_type CHECK (type IN ('JOIN', 'LEAVE', 'HEARTBEAT'))
);

CREATE INDEX ix_session_events_lookup ON session_events (session_id, user_id, created_at);

CREATE TABLE session_notes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    content VARCHAR(2000) NOT NULL,
    visibility VARCHAR(15) NOT NULL DEFAULT 'BOTH',
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_notes_session FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE CASCADE,
    CONSTRAINT chk_note_vis CHECK (visibility IN ('BOTH', 'PRIVATE'))
);

CREATE INDEX ix_notes_session ON session_notes (session_id, created_at);

CREATE TABLE session_safety_incidents (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    reporter_id BIGINT NOT NULL,
    reported_user_id BIGINT NULL,
    category VARCHAR(32) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    participant_log_snapshot TEXT NULL,
    end_session_immediately BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_safety_session FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE CASCADE,
    CONSTRAINT chk_safety_category CHECK (category IN (
        'HARASSMENT', 'INAPPROPRIATE_LANGUAGE', 'UNSAFE_BEHAVIOR', 'SPAM', 'OTHER'
    )),
    CONSTRAINT chk_safety_severity CHECK (severity IN ('HIGH', 'CRITICAL'))
);

CREATE INDEX ix_safety_session ON session_safety_incidents (session_id, created_at);

CREATE TABLE reviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    reviewer_id BIGINT NOT NULL,
    reviewee_id BIGINT NOT NULL,
    role_of_reviewee VARCHAR(20) NOT NULL,
    rating INT NOT NULL,
    comment VARCHAR(1000) NULL,
    tags_json TEXT NULL,
    is_public BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(16) NOT NULL DEFAULT 'VISIBLE',
    edited_until DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT uq_review_session_reviewer UNIQUE (session_id, reviewer_id),
    CONSTRAINT fk_review_session FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE CASCADE,
    CONSTRAINT chk_review_rating CHECK (rating >= 1 AND rating <= 5),
    CONSTRAINT chk_review_status CHECK (status IN ('VISIBLE', 'HIDDEN'))
);

CREATE INDEX ix_reviews_reviewee ON reviews (reviewee_id, status, created_at);

CREATE TABLE reputation_scores (
    user_id BIGINT PRIMARY KEY,
    rating_count INT NOT NULL DEFAULT 0,
    rating_sum INT NOT NULL DEFAULT 0,
    bayesian_score DECIMAL(4, 2) NOT NULL DEFAULT 4.00,
    completed_sessions INT NOT NULL DEFAULT 0,
    no_shows INT NOT NULL DEFAULT 0,
    reliability DECIMAL(5, 2) NOT NULL DEFAULT 100.00,
    updated_at DATETIME(3) NOT NULL
);

CREATE TABLE outbox_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_id VARCHAR(36) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    aggregate_type VARCHAR(60) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    tenant_id BIGINT NOT NULL,
    correlation_id VARCHAR(64) NOT NULL,
    payload_json TEXT NOT NULL,
    status VARCHAR(20) NOT NULL,
    retry_count INT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    published_at DATETIME(3) NULL,
    CONSTRAINT uq_session_outbox_event_id UNIQUE (event_id)
);

CREATE INDEX ix_session_outbox_status ON outbox_event (status, created_at);

CREATE TABLE processed_event (
    event_id VARCHAR(36) PRIMARY KEY,
    consumer_service VARCHAR(60) NOT NULL,
    processed_at DATETIME(3) NOT NULL
);

CREATE TABLE shedlock (
    name VARCHAR(64) NOT NULL PRIMARY KEY,
    lock_until TIMESTAMP(3) NOT NULL,
    locked_at TIMESTAMP(3) NOT NULL,
    locked_by VARCHAR(255) NOT NULL
);
