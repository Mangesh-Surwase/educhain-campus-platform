CREATE TABLE reports (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    reporter_id BIGINT NOT NULL,
    target_type VARCHAR(32) NOT NULL,
    target_id BIGINT NOT NULL,
    reported_user_id BIGINT NULL,
    reason VARCHAR(2000) NOT NULL,
    category VARCHAR(48) NULL,
    severity VARCHAR(24) NULL,
    priority VARCHAR(16) NOT NULL DEFAULT 'NORMAL',
    session_id BIGINT NULL,
    incident_id BIGINT NULL,
    incident_snapshot_json TEXT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'OPEN',
    assigned_admin_id BIGINT NULL,
    resolution_note VARCHAR(1000) NULL,
    created_at DATETIME(3) NOT NULL,
    resolved_at DATETIME(3) NULL,
    CONSTRAINT chk_report_target_type CHECK (target_type IN ('USER', 'SKILL_OFFER', 'REVIEW', 'SESSION', 'COMMENT')),
    CONSTRAINT chk_report_priority CHECK (priority IN ('NORMAL', 'URGENT')),
    CONSTRAINT chk_report_status CHECK (status IN ('OPEN', 'IN_REVIEW', 'RESOLVED', 'DISMISSED'))
);

CREATE INDEX ix_reports_priority_status ON reports (priority, status, created_at);
CREATE INDEX ix_reports_reported_user ON reports (reported_user_id, created_at);

CREATE TABLE moderation_actions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_id BIGINT NULL,
    admin_id BIGINT NOT NULL,
    target_user_id BIGINT NULL,
    action_type VARCHAR(32) NOT NULL,
    note VARCHAR(1000) NULL,
    suspended_until DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_mod_action_type CHECK (action_type IN ('DISMISS', 'WARN', 'HIDE_CONTENT', 'SUSPEND_1D', 'SUSPEND_7D', 'SUSPEND_30D', 'BAN', 'UNSUSPEND')),
    CONSTRAINT fk_mod_action_report FOREIGN KEY (report_id) REFERENCES reports (id)
);

CREATE INDEX ix_mod_actions_user ON moderation_actions (target_user_id, created_at);

CREATE TABLE announcements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    admin_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(3000) NOT NULL,
    target_portal VARCHAR(24) NOT NULL DEFAULT 'ALL',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL,
    expires_at DATETIME(3) NULL,
    CONSTRAINT chk_announcement_portal CHECK (target_portal IN ('ALL', 'STUDENT', 'MENTOR'))
);

CREATE INDEX ix_announcements_active ON announcements (active, created_at);

CREATE TABLE audit_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    actor_id BIGINT NOT NULL,
    action VARCHAR(80) NOT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    details_json TEXT NULL,
    created_at DATETIME(3) NOT NULL
);

CREATE INDEX ix_audit_logs_actor ON audit_logs (actor_id, created_at);
CREATE INDEX ix_audit_logs_entity ON audit_logs (entity_type, entity_id);

CREATE TABLE analytics_daily (
    metric_date DATE PRIMARY KEY,
    urgent_reports_opened INT NOT NULL DEFAULT 0,
    reports_resolved INT NOT NULL DEFAULT 0,
    suspensions_issued INT NOT NULL DEFAULT 0,
    mentors_approved INT NOT NULL DEFAULT 0,
    announcements_published INT NOT NULL DEFAULT 0,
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
    CONSTRAINT uq_admin_outbox_event_id UNIQUE (event_id)
);

CREATE INDEX ix_admin_outbox_status ON outbox_event (status, created_at);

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
