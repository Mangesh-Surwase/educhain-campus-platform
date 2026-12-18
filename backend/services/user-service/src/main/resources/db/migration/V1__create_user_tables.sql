CREATE TABLE departments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    name VARCHAR(120) NOT NULL,
    code VARCHAR(20) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT uq_departments_tenant_code UNIQUE (tenant_id, code)
);

CREATE TABLE profiles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    user_id BIGINT NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    display_name VARCHAR(80) NULL,
    prn_number VARCHAR(40) NULL,
    department_id BIGINT NULL,
    year_of_study INT NULL,
    division VARCHAR(10) NULL,
    bio VARCHAR(500) NULL,
    avatar_file_id VARCHAR(36) NULL,
    linkedin_url VARCHAR(255) NULL,
    github_url VARCHAR(255) NULL,
    portfolio_url VARCHAR(255) NULL,
    skills_known_summary TEXT NULL,
    skills_wanted_summary TEXT NULL,
    languages TEXT NULL,
    timezone VARCHAR(64) NOT NULL DEFAULT 'Asia/Kolkata',
    onboarding_completed BOOLEAN NOT NULL DEFAULT FALSE,
    profile_completeness INT NOT NULL DEFAULT 0,
    reliability_score DECIMAL(5,2) NOT NULL DEFAULT 100.00,
    transcript_slug VARCHAR(64) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT uq_profiles_user_id UNIQUE (user_id),
    CONSTRAINT uq_profiles_tenant_prn UNIQUE (tenant_id, prn_number),
    CONSTRAINT uq_profiles_transcript_slug UNIQUE (transcript_slug),
    CONSTRAINT fk_profiles_dept FOREIGN KEY (department_id) REFERENCES departments (id)
);

CREATE TABLE availability (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    day_of_week INT NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    mode VARCHAR(15) NOT NULL DEFAULT 'BOTH',
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_avail_day CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT chk_avail_mode CHECK (mode IN ('ONLINE', 'CAMPUS', 'BOTH'))
);

CREATE INDEX ix_availability_user_day ON availability (user_id, day_of_week);

CREATE TABLE availability_exceptions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    exception_date DATE NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    type VARCHAR(15) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_avail_exc_type CHECK (type IN ('BLOCKED', 'EXTRA'))
);

CREATE INDEX ix_avail_exc_user_date ON availability_exceptions (user_id, exception_date);

CREATE TABLE privacy_settings (
    user_id BIGINT PRIMARY KEY,
    show_email BOOLEAN NOT NULL DEFAULT FALSE,
    show_year BOOLEAN NOT NULL DEFAULT TRUE,
    show_credits BOOLEAN NOT NULL DEFAULT TRUE,
    show_in_leaderboard BOOLEAN NOT NULL DEFAULT TRUE,
    show_transcript BOOLEAN NOT NULL DEFAULT TRUE,
    searchable BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at DATETIME(3) NOT NULL
);

CREATE TABLE notification_preferences (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    channel VARCHAR(20) NOT NULL,
    event_group VARCHAR(40) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    quiet_start TIME NULL,
    quiet_end TIME NULL,
    CONSTRAINT uq_notif_pref UNIQUE (user_id, channel, event_group)
);

CREATE TABLE blocked_users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    blocker_id BIGINT NOT NULL,
    blocked_id BIGINT NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uq_blocked_pair UNIQUE (blocker_id, blocked_id)
);

CREATE TABLE file_objects (
    id VARCHAR(36) PRIMARY KEY,
    owner_id BIGINT NOT NULL,
    bucket VARCHAR(40) NOT NULL,
    object_key VARCHAR(255) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    size_bytes BIGINT NOT NULL,
    checksum_sha256 VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME(3) NOT NULL
);

CREATE INDEX ix_file_owner ON file_objects (owner_id, bucket);

CREATE TABLE user_achievements (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(140) NOT NULL,
    category VARCHAR(30) NOT NULL,
    issuer VARCHAR(120) NULL,
    achieved_date DATE NULL,
    description VARCHAR(500) NULL,
    proof_file_id VARCHAR(36) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_achievement_cat CHECK (category IN ('HACKATHON', 'PLACEMENT', 'CERTIFICATION', 'COMPETITION', 'OTHER'))
);

CREATE INDEX ix_achievements_user ON user_achievements (user_id);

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
    CONSTRAINT uq_user_outbox_event_id UNIQUE (event_id)
);

CREATE INDEX ix_user_outbox_status ON outbox_event (status, created_at);

CREATE TABLE processed_event (
    event_id VARCHAR(36) PRIMARY KEY,
    consumer_service VARCHAR(60) NOT NULL,
    processed_at DATETIME(3) NOT NULL
);
