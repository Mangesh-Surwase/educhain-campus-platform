CREATE TABLE exchange_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    requester_id BIGINT NOT NULL,
    provider_id BIGINT NOT NULL,
    offer_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL DEFAULT 'LEARN',
    message VARCHAR(500) NOT NULL,
    estimated_minutes INT NOT NULL,
    credit_amount DECIMAL(8,2) NOT NULL DEFAULT 0.00,
    swap_offer_id BIGINT NULL,
    bounty_need_id BIGINT NULL,
    agenda VARCHAR(1000) NULL,
    prep_links_json TEXT NULL,
    status VARCHAR(20) NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    accepted_at DATETIME(3) NULL,
    scheduled_at DATETIME(3) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_ex_req_type CHECK (type IN ('LEARN', 'SWAP', 'MENTOR')),
    CONSTRAINT chk_ex_req_status CHECK (status IN ('DRAFT', 'PENDING', 'ACCEPTED', 'DECLINED', 'EXPIRED', 'SCHEDULED', 'CANCELLED', 'COMPLETED'))
);

CREATE INDEX ix_ex_req_requester ON exchange_requests (requester_id, status, created_at);
CREATE INDEX ix_ex_req_provider ON exchange_requests (provider_id, status, created_at);
CREATE INDEX ix_ex_req_offer ON exchange_requests (offer_id, status);
CREATE INDEX ix_ex_req_expiry ON exchange_requests (status, expires_at);

CREATE TABLE exchange_status_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id BIGINT NOT NULL,
    from_status VARCHAR(20) NULL,
    to_status VARCHAR(20) NOT NULL,
    actor_id BIGINT NULL,
    reason VARCHAR(500) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_ex_hist_request FOREIGN KEY (request_id) REFERENCES exchange_requests (id) ON DELETE CASCADE
);

CREATE INDEX ix_ex_hist_req ON exchange_status_history (request_id, created_at);

CREATE TABLE counter_proposals (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id BIGINT NOT NULL,
    proposer_id BIGINT NOT NULL,
    proposed_minutes INT NOT NULL,
    proposed_credit DECIMAL(8,2) NOT NULL,
    note VARCHAR(500) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    created_at DATETIME(3) NOT NULL,
    decided_at DATETIME(3) NULL,
    CONSTRAINT chk_cp_status CHECK (status IN ('PENDING', 'ACCEPTED', 'SUPERSEDED', 'DECLINED')),
    CONSTRAINT fk_cp_request FOREIGN KEY (request_id) REFERENCES exchange_requests (id) ON DELETE CASCADE
);

CREATE INDEX ix_cp_req ON counter_proposals (request_id, created_at);

CREATE TABLE slot_proposals (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id BIGINT NOT NULL,
    proposer_id BIGINT NOT NULL,
    start_at DATETIME(3) NOT NULL,
    end_at DATETIME(3) NOT NULL,
    mode VARCHAR(15) NOT NULL DEFAULT 'ONLINE',
    status VARCHAR(20) NOT NULL DEFAULT 'PROPOSED',
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_sp_mode CHECK (mode IN ('ONLINE', 'CAMPUS', 'BOTH')),
    CONSTRAINT chk_sp_status CHECK (status IN ('PROPOSED', 'ACCEPTED', 'REJECTED', 'EXPIRED')),
    CONSTRAINT fk_sp_request FOREIGN KEY (request_id) REFERENCES exchange_requests (id) ON DELETE CASCADE
);

CREATE INDEX ix_sp_req ON slot_proposals (request_id, status);

CREATE TABLE booking_locks (
    user_id BIGINT PRIMARY KEY,
    updated_at DATETIME(3) NOT NULL
);

CREATE TABLE bookings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    request_id BIGINT NOT NULL,
    teacher_id BIGINT NOT NULL,
    learner_id BIGINT NOT NULL,
    start_at DATETIME(3) NOT NULL,
    end_at DATETIME(3) NOT NULL,
    mode VARCHAR(15) NOT NULL DEFAULT 'ONLINE',
    meeting_type VARCHAR(20) NOT NULL DEFAULT 'PEER',
    status VARCHAR(20) NOT NULL DEFAULT 'CONFIRMED',
    reschedule_count INT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_booking_mode CHECK (mode IN ('ONLINE', 'CAMPUS', 'BOTH')),
    CONSTRAINT chk_booking_type CHECK (meeting_type IN ('PEER', 'OFFICE_HOUR', 'VERIFICATION')),
    CONSTRAINT chk_booking_status CHECK (status IN ('CONFIRMED', 'CANCELLED', 'COMPLETED')),
    CONSTRAINT fk_booking_request FOREIGN KEY (request_id) REFERENCES exchange_requests (id) ON DELETE CASCADE
);

CREATE INDEX ix_booking_teacher ON bookings (teacher_id, status, start_at);
CREATE INDEX ix_booking_learner ON bookings (learner_id, status, start_at);
CREATE INDEX ix_booking_request ON bookings (request_id);

CREATE TABLE reschedule_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id BIGINT NOT NULL,
    old_start DATETIME(3) NOT NULL,
    old_end DATETIME(3) NOT NULL,
    new_start DATETIME(3) NOT NULL,
    new_end DATETIME(3) NOT NULL,
    by_user_id BIGINT NOT NULL,
    reason VARCHAR(500) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT fk_resched_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE CASCADE
);

CREATE INDEX ix_resched_booking ON reschedule_log (booking_id, created_at);

CREATE TABLE reminder_jobs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    booking_id BIGINT NOT NULL,
    remind_at DATETIME(3) NOT NULL,
    type VARCHAR(10) NOT NULL,
    sent_at DATETIME(3) NULL,
    CONSTRAINT chk_rem_type CHECK (type IN ('H24', 'H1', 'M10')),
    CONSTRAINT fk_rem_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE CASCADE
);

CREATE INDEX ix_rem_due ON reminder_jobs (sent_at, remind_at);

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
    CONSTRAINT uq_exchange_outbox_event_id UNIQUE (event_id)
);

CREATE INDEX ix_exchange_outbox_status ON outbox_event (status, created_at);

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
