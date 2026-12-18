CREATE TABLE wallets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    balance DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    escrow_held DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    lifetime_earned DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    lifetime_spent DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    frozen BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT uq_credit_wallet_user UNIQUE (user_id)
);

CREATE TABLE ledger_entries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    wallet_id BIGINT NOT NULL,
    entry_type VARCHAR(32) NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    balance_after DECIMAL(12, 2) NOT NULL,
    escrow_after DECIMAL(12, 2) NOT NULL,
    related_type VARCHAR(40) NOT NULL,
    related_id BIGINT NOT NULL,
    counterparty_user_id BIGINT NULL,
    idempotency_key VARCHAR(120) NOT NULL,
    description VARCHAR(500) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uq_credit_ledger_idem UNIQUE (idempotency_key),
    CONSTRAINT fk_credit_ledger_wallet FOREIGN KEY (wallet_id) REFERENCES wallets (id) ON DELETE CASCADE,
    CONSTRAINT chk_credit_entry_type CHECK (entry_type IN (
        'WELCOME_BONUS', 'ESCROW_HOLD', 'ESCROW_RELEASE', 'TEACH_EARN',
        'LEARN_SPEND', 'QUALITY_BONUS', 'PENALTY', 'DECAY', 'ADMIN_ADJUST',
        'REFUND', 'FACULTY_CREDIT_GRANT', 'REWARD_REDEEM'
    ))
);

CREATE INDEX ix_credit_ledger_wallet_created ON ledger_entries (wallet_id, created_at);
CREATE INDEX ix_credit_ledger_type_created ON ledger_entries (wallet_id, entry_type, created_at);

CREATE TABLE escrows (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id BIGINT NOT NULL,
    session_id BIGINT NULL,
    payer_wallet_id BIGINT NOT NULL,
    payee_wallet_id BIGINT NOT NULL,
    offer_id BIGINT NULL,
    booked_minutes INT NOT NULL,
    offer_rate_per_hour DECIMAL(10, 2) NOT NULL,
    offer_verified BOOLEAN NOT NULL DEFAULT FALSE,
    amount DECIMAL(12, 2) NOT NULL,
    settled_amount DECIMAL(12, 2) NULL,
    status VARCHAR(20) NOT NULL,
    created_at DATETIME(3) NOT NULL,
    settled_at DATETIME(3) NULL,
    CONSTRAINT uq_credit_escrow_request UNIQUE (request_id),
    CONSTRAINT fk_credit_escrow_payer FOREIGN KEY (payer_wallet_id) REFERENCES wallets (id),
    CONSTRAINT fk_credit_escrow_payee FOREIGN KEY (payee_wallet_id) REFERENCES wallets (id),
    CONSTRAINT chk_credit_escrow_status CHECK (status IN ('HELD', 'SETTLED', 'REFUNDED'))
);

CREATE INDEX ix_credit_escrows_session ON escrows (session_id);
CREATE INDEX ix_credit_escrows_pair_settled ON escrows (payer_wallet_id, payee_wallet_id, status, settled_at);

CREATE TABLE credit_policies (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    version INT NOT NULL,
    effective_from DATETIME(3) NOT NULL,
    welcome_bonus DECIMAL(10, 2) NOT NULL,
    base_rate_per_hour DECIMAL(10, 2) NOT NULL,
    min_rate DECIMAL(10, 2) NOT NULL,
    max_rate DECIMAL(10, 2) NOT NULL,
    quality_multiplier_json TEXT NOT NULL,
    verified_bonus_percent DECIMAL(5, 2) NOT NULL,
    monthly_earn_cap DECIMAL(10, 2) NOT NULL,
    monthly_decay_percent DECIMAL(5, 2) NOT NULL,
    cancellation_penalty DECIMAL(10, 2) NOT NULL,
    no_show_penalty DECIMAL(10, 2) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uq_credit_policy_version UNIQUE (version)
);

INSERT INTO credit_policies (
    version, effective_from, welcome_bonus, base_rate_per_hour, min_rate, max_rate,
    quality_multiplier_json, verified_bonus_percent, monthly_earn_cap, monthly_decay_percent,
    cancellation_penalty, no_show_penalty, active, created_at
) VALUES (
    1, '2026-01-01 00:00:00.000', 20.00, 6.00, 4.00, 10.00,
    '{"highThreshold":4.5,"highMult":1.10,"midThreshold":4.0,"midMult":1.00,"lowThreshold":3.0,"lowMult":0.80}',
    10.00, 120.00, 5.00, 1.00, 2.00, TRUE, '2026-01-01 00:00:00.000'
);

CREATE TABLE college_credit_grants (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    source_type VARCHAR(40) NOT NULL,
    suggested_credits DECIMAL(10, 2) NOT NULL,
    approved_credits DECIMAL(10, 2) NULL,
    avg_rating_snapshot DECIMAL(4, 2) NULL,
    sessions_count_snapshot INT NOT NULL DEFAULT 0,
    status VARCHAR(24) NOT NULL,
    reviewed_by_admin_id BIGINT NULL,
    remarks VARCHAR(500) NULL,
    decided_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_credit_grant_source CHECK (source_type IN (
        'SESSION_RATING_MILESTONE', 'BROADCAST_HOST', 'MENTOR_IMPACT', 'FACULTY_AWARD'
    )),
    CONSTRAINT chk_credit_grant_status CHECK (status IN ('PENDING_APPROVAL', 'APPROVED', 'REJECTED'))
);

CREATE INDEX ix_credit_grants_user_status ON college_credit_grants (user_id, status);

CREATE TABLE reward_catalog (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    title VARCHAR(160) NOT NULL,
    description VARCHAR(500) NOT NULL,
    category VARCHAR(32) NOT NULL,
    credit_cost DECIMAL(10, 2) NOT NULL,
    stock_remaining INT NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_credit_reward_cat CHECK (category IN ('COLLEGE_CREDIT', 'EVENT_PASS', 'CERTIFICATE', 'PERK'))
);

INSERT INTO reward_catalog (tenant_id, title, description, category, credit_cost, stock_remaining, active, created_at, updated_at) VALUES
(1, 'Verified Activity Credit (+1 Co-Curricular Point)', 'Faculty-endorsed academic activity credit added to semester co-curricular transcript.', 'COLLEGE_CREDIT', 35.00, 100, TRUE, '2026-01-01 00:00:00.000', '2026-01-01 00:00:00.000'),
(1, 'Campus Tech Fest Priority Workshop Pass', 'Front-row reservation and lab kit pass for annual department symposium workshops.', 'EVENT_PASS', 20.00, 50, TRUE, '2026-01-01 00:00:00.000', '2026-01-01 00:00:00.000'),
(1, 'Dean Merit Peer-Educator Certificate', 'Signed departmental certificate recognizing peer instruction & verified session ratings.', 'CERTIFICATE', 25.00, 75, TRUE, '2026-01-01 00:00:00.000', '2026-01-01 00:00:00.000'),
(1, 'Placement Mock Interview & Resume Clinic Slot', 'Priority 1-on-1 resume audit with placed alumni & Training and Placement cell mentors.', 'PERK', 15.00, 40, TRUE, '2026-01-01 00:00:00.000', '2026-01-01 00:00:00.000');

CREATE TABLE reward_redemptions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    reward_id BIGINT NOT NULL,
    credits_spent DECIMAL(10, 2) NOT NULL,
    status VARCHAR(24) NOT NULL,
    reviewed_by BIGINT NULL,
    remarks VARCHAR(500) NULL,
    created_at DATETIME(3) NOT NULL,
    fulfilled_at DATETIME(3) NULL,
    CONSTRAINT fk_credit_redemption_reward FOREIGN KEY (reward_id) REFERENCES reward_catalog (id),
    CONSTRAINT chk_credit_redemption_status CHECK (status IN ('REQUESTED', 'APPROVED', 'FULFILLED', 'REJECTED'))
);

CREATE INDEX ix_credit_redemptions_user ON reward_redemptions (user_id, created_at);

CREATE TABLE credit_disputes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    session_id BIGINT NOT NULL,
    raised_by BIGINT NOT NULL,
    reason VARCHAR(1000) NOT NULL,
    status VARCHAR(20) NOT NULL,
    resolution VARCHAR(1000) NULL,
    resolved_by BIGINT NULL,
    created_at DATETIME(3) NOT NULL,
    resolved_at DATETIME(3) NULL,
    CONSTRAINT chk_credit_dispute_status CHECK (status IN ('OPEN', 'RESOLVED'))
);

CREATE INDEX ix_credit_disputes_status ON credit_disputes (status, created_at);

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
    CONSTRAINT uq_credit_outbox_event_id UNIQUE (event_id)
);

CREATE INDEX ix_credit_outbox_status ON outbox_event (status, created_at);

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
