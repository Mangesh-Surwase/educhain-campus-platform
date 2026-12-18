CREATE TABLE mentor_applications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    user_id BIGINT NOT NULL,
    type VARCHAR(30) NOT NULL,
    year_or_designation VARCHAR(120) NOT NULL,
    expertise_areas_json TEXT NOT NULL,
    achievements VARCHAR(2000) NOT NULL,
    proof_file_ids_json TEXT NULL,
    motivation VARCHAR(2000) NOT NULL,
    status VARCHAR(24) NOT NULL,
    reviewed_by BIGINT NULL,
    review_note VARCHAR(1000) NULL,
    reviewed_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_mentor_app_type CHECK (type IN ('SENIOR_STUDENT', 'ALUMNI', 'FACULTY', 'TA', 'CLUB_LEAD')),
    CONSTRAINT chk_mentor_app_status CHECK (status IN ('SUBMITTED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED'))
);

CREATE INDEX ix_mentor_app_user_created ON mentor_applications (user_id, created_at);
CREATE INDEX ix_mentor_app_status ON mentor_applications (status, created_at);

CREATE TABLE mentor_profiles (
    user_id BIGINT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    headline VARCHAR(180) NOT NULL,
    expertise_areas_json TEXT NOT NULL,
    mentoring_style VARCHAR(1000) NULL,
    languages_json TEXT NULL,
    max_active_mentees INT NOT NULL DEFAULT 5,
    accepting_mentees BOOLEAN NOT NULL DEFAULT TRUE,
    mentor_points INT NOT NULL DEFAULT 0,
    total_hours DECIMAL(8, 2) NOT NULL DEFAULT 0.00,
    rating DECIMAL(4, 2) NOT NULL DEFAULT 0.00,
    verifications_completed INT NOT NULL DEFAULT 0,
    broadcasts_hosted INT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL
);

CREATE INDEX ix_mentor_profile_accepting ON mentor_profiles (accepting_mentees, rating);

CREATE TABLE office_hour_slots (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    mentor_id BIGINT NOT NULL,
    weekday VARCHAR(16) NULL,
    specific_date DATE NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    capacity INT NOT NULL DEFAULT 1,
    booked_count INT NOT NULL DEFAULT 0,
    mode VARCHAR(20) NOT NULL,
    topic VARCHAR(200) NOT NULL,
    recurring BOOLEAN NOT NULL DEFAULT FALSE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_office_hour_mode CHECK (mode IN ('ONLINE', 'CAMPUS', 'HYBRID'))
);

CREATE INDEX ix_office_hour_mentor ON office_hour_slots (mentor_id, active);

CREATE TABLE office_hour_bookings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    slot_id BIGINT NOT NULL,
    mentor_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    booking_date DATE NOT NULL,
    topic_note VARCHAR(500) NULL,
    status VARCHAR(24) NOT NULL,
    session_id BIGINT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_oh_booking_status CHECK (status IN ('BOOKED', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT fk_oh_booking_slot FOREIGN KEY (slot_id) REFERENCES office_hour_slots (id)
);

CREATE INDEX ix_oh_booking_student ON office_hour_bookings (student_id, booking_date);

CREATE TABLE mentorship_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    mentor_id BIGINT NOT NULL,
    mentee_id BIGINT NOT NULL,
    goal_title VARCHAR(160) NOT NULL,
    goal_description VARCHAR(1500) NOT NULL,
    target_date DATE NULL,
    status VARCHAR(24) NOT NULL,
    decline_reason VARCHAR(500) NULL,
    created_at DATETIME(3) NOT NULL,
    decided_at DATETIME(3) NULL,
    CONSTRAINT chk_mentorship_req_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'CANCELLED'))
);

CREATE INDEX ix_mentorship_req_mentor ON mentorship_requests (mentor_id, status, created_at);
CREATE INDEX ix_mentorship_req_mentee ON mentorship_requests (mentee_id, status, created_at);

CREATE TABLE mentorships (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    mentor_id BIGINT NOT NULL,
    mentee_id BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    started_at DATETIME(3) NOT NULL,
    ended_at DATETIME(3) NULL,
    outcome_summary VARCHAR(2000) NULL,
    CONSTRAINT chk_mentorship_status CHECK (status IN ('ACTIVE', 'COMPLETED', 'PAUSED', 'CANCELLED'))
);

CREATE INDEX ix_mentorships_mentor ON mentorships (mentor_id, status);
CREATE INDEX ix_mentorships_mentee ON mentorships (mentee_id, status);

CREATE TABLE goals (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    mentorship_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    description VARCHAR(1500) NULL,
    target_date DATE NULL,
    status VARCHAR(24) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_goal_status CHECK (status IN ('ACTIVE', 'COMPLETED', 'DROPPED')),
    CONSTRAINT fk_goal_mentorship FOREIGN KEY (mentorship_id) REFERENCES mentorships (id)
);

CREATE TABLE milestones (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    goal_id BIGINT NOT NULL,
    title VARCHAR(180) NOT NULL,
    due_date DATE NULL,
    completed_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_milestone_goal FOREIGN KEY (goal_id) REFERENCES goals (id)
);

CREATE TABLE check_ins (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    mentorship_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    week_no INT NOT NULL,
    mood INT NOT NULL,
    progress_text VARCHAR(2000) NOT NULL,
    blockers VARCHAR(1000) NULL,
    mentor_feedback VARCHAR(1500) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_checkin_mood CHECK (mood BETWEEN 1 AND 5),
    CONSTRAINT fk_checkin_mentorship FOREIGN KEY (mentorship_id) REFERENCES mentorships (id)
);

CREATE TABLE action_items (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    mentorship_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    assigned_to BIGINT NOT NULL,
    due_date DATE NULL,
    status VARCHAR(24) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_action_item_status CHECK (status IN ('OPEN', 'IN_PROGRESS', 'DONE')),
    CONSTRAINT fk_action_item_mentorship FOREIGN KEY (mentorship_id) REFERENCES mentorships (id)
);

CREATE TABLE mentor_notes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    mentorship_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    content TEXT NOT NULL,
    visibility VARCHAR(24) NOT NULL,
    note_type VARCHAR(32) NOT NULL DEFAULT 'GENERAL',
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_mentor_note_vis CHECK (visibility IN ('SHARED', 'MENTOR_PRIVATE')),
    CONSTRAINT fk_mentor_note_mentorship FOREIGN KEY (mentorship_id) REFERENCES mentorships (id)
);

CREATE TABLE verification_tasks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    verification_id BIGINT NOT NULL,
    mentor_id BIGINT NOT NULL,
    task_description VARCHAR(1500) NOT NULL,
    due_at DATETIME(3) NULL,
    submission_url VARCHAR(500) NULL,
    outcome VARCHAR(24) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_verif_task_outcome CHECK (outcome IN ('ASSIGNED', 'SUBMITTED', 'PASSED', 'NEEDS_WORK'))
);

CREATE INDEX ix_verif_task_verif ON verification_tasks (verification_id);

CREATE TABLE broadcast_sessions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    host_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    topic_category VARCHAR(32) NOT NULL,
    company_or_tag VARCHAR(100) NULL,
    description VARCHAR(2000) NOT NULL,
    scheduled_start DATETIME(3) NOT NULL,
    duration_minutes INT NOT NULL,
    max_capacity INT NOT NULL,
    registered_count INT NOT NULL DEFAULT 0,
    status VARCHAR(24) NOT NULL,
    session_id BIGINT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_broadcast_cat CHECK (topic_category IN ('PLACEMENT_EXPERIENCE', 'TECH_TALK', 'RESUME_CLINIC', 'WORKSHOP_QNA')),
    CONSTRAINT chk_broadcast_status CHECK (status IN ('PUBLISHED', 'LIVE', 'COMPLETED', 'CANCELLED'))
);

CREATE INDEX ix_broadcast_status_start ON broadcast_sessions (status, scheduled_start);
CREATE INDEX ix_broadcast_host ON broadcast_sessions (host_id, scheduled_start);

CREATE TABLE broadcast_registrations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    broadcast_id BIGINT NOT NULL,
    student_id BIGINT NOT NULL,
    question_prompt VARCHAR(500) NULL,
    status VARCHAR(24) NOT NULL,
    registered_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_broadcast_reg_status CHECK (status IN ('REGISTERED', 'CANCELLED', 'ATTENDED')),
    CONSTRAINT uq_broadcast_reg UNIQUE (broadcast_id, student_id),
    CONSTRAINT fk_broadcast_reg_session FOREIGN KEY (broadcast_id) REFERENCES broadcast_sessions (id)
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
    CONSTRAINT uq_mentorship_outbox_event_id UNIQUE (event_id)
);

CREATE INDEX ix_mentorship_outbox_status ON outbox_event (status, created_at);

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
