CREATE TABLE skill_categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    name VARCHAR(80) NOT NULL,
    slug VARCHAR(100) NOT NULL,
    parent_id BIGINT NULL,
    icon VARCHAR(50) NULL,
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT uq_cat_slug UNIQUE (tenant_id, slug),
    CONSTRAINT fk_cat_parent FOREIGN KEY (parent_id) REFERENCES skill_categories (id)
);

CREATE TABLE skills (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    category_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    slug VARCHAR(120) NOT NULL,
    aliases TEXT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    merged_into_id BIGINT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT uq_skills_slug UNIQUE (tenant_id, slug),
    CONSTRAINT chk_skill_status CHECK (status IN ('ACTIVE', 'PENDING', 'MERGED')),
    CONSTRAINT fk_skills_cat FOREIGN KEY (category_id) REFERENCES skill_categories (id),
    CONSTRAINT fk_skills_merged FOREIGN KEY (merged_into_id) REFERENCES skills (id)
);

CREATE INDEX ix_skills_cat_status ON skills (category_id, status);

CREATE TABLE skill_offers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    owner_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    title VARCHAR(80) NOT NULL,
    description TEXT NOT NULL,
    level VARCHAR(20) NOT NULL,
    mode VARCHAR(15) NOT NULL DEFAULT 'ONLINE',
    credit_rate_per_hour DECIMAL(6,2) NOT NULL,
    session_length_options VARCHAR(64) NOT NULL DEFAULT '[30,60]',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    verified_level VARCHAR(20) NULL,
    verified_by BIGINT NULL,
    verified_until DATETIME(3) NULL,
    avg_rating DECIMAL(3,2) NOT NULL DEFAULT 0.00,
    sessions_count INT NOT NULL DEFAULT 0,
    likes_count INT NOT NULL DEFAULT 0,
    comments_count INT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_offer_level CHECK (level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    CONSTRAINT chk_offer_mode CHECK (mode IN ('ONLINE', 'CAMPUS', 'BOTH')),
    CONSTRAINT chk_offer_status CHECK (status IN ('ACTIVE', 'PAUSED', 'HIDDEN', 'DELETED')),
    CONSTRAINT fk_offer_skill FOREIGN KEY (skill_id) REFERENCES skills (id)
);

CREATE INDEX ix_offer_skill ON skill_offers (skill_id, status);
CREATE INDEX ix_offer_owner ON skill_offers (owner_id, status);
CREATE INDEX ix_offer_status_rating ON skill_offers (status, avg_rating);

CREATE TABLE learning_needs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    owner_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    title VARCHAR(100) NOT NULL,
    description TEXT NOT NULL,
    desired_level VARCHAR(20) NOT NULL,
    urgency VARCHAR(15) NOT NULL DEFAULT 'MEDIUM',
    budget_credits DECIMAL(6,2) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    bounty_status VARCHAR(20) NOT NULL DEFAULT 'NONE',
    expires_at DATETIME(3) NULL,
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_need_level CHECK (desired_level IN ('BEGINNER', 'INTERMEDIATE', 'ADVANCED')),
    CONSTRAINT chk_need_urgency CHECK (urgency IN ('LOW', 'MEDIUM', 'HIGH')),
    CONSTRAINT chk_need_status CHECK (status IN ('OPEN', 'FULFILLED', 'CLOSED')),
    CONSTRAINT chk_need_bounty_status CHECK (bounty_status IN ('NONE', 'OPEN', 'CLAIMED', 'FULFILLED', 'EXPIRED')),
    CONSTRAINT fk_need_skill FOREIGN KEY (skill_id) REFERENCES skills (id)
);

CREATE INDEX ix_need_skill_status ON learning_needs (skill_id, status);
CREATE INDEX ix_need_bounty ON learning_needs (bounty_status, urgency);
CREATE INDEX ix_need_owner ON learning_needs (owner_id, status);

CREATE TABLE skill_tags (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    tenant_id BIGINT NOT NULL DEFAULT 1,
    name VARCHAR(60) NOT NULL,
    slug VARCHAR(80) NOT NULL,
    CONSTRAINT uq_tag_slug UNIQUE (tenant_id, slug)
);

CREATE TABLE offer_tags (
    offer_id BIGINT NOT NULL,
    tag_id BIGINT NOT NULL,
    PRIMARY KEY (offer_id, tag_id),
    CONSTRAINT fk_ot_offer FOREIGN KEY (offer_id) REFERENCES skill_offers (id) ON DELETE CASCADE,
    CONSTRAINT fk_ot_tag FOREIGN KEY (tag_id) REFERENCES skill_tags (id) ON DELETE CASCADE
);

CREATE TABLE skill_offer_media (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    file_id VARCHAR(36) NOT NULL,
    media_type VARCHAR(20) NOT NULL,
    caption VARCHAR(200) NULL,
    sort_order INT NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_media_type CHECK (media_type IN ('IMAGE', 'CERTIFICATE', 'SCREENSHOT')),
    CONSTRAINT fk_media_offer FOREIGN KEY (offer_id) REFERENCES skill_offers (id) ON DELETE CASCADE
);

CREATE INDEX ix_media_offer ON skill_offer_media (offer_id, sort_order);

CREATE TABLE skill_offer_likes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uq_offer_like UNIQUE (offer_id, user_id),
    CONSTRAINT fk_like_offer FOREIGN KEY (offer_id) REFERENCES skill_offers (id) ON DELETE CASCADE
);

CREATE TABLE skill_offer_comments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    parent_comment_id BIGINT NULL,
    content VARCHAR(1000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'VISIBLE',
    created_at DATETIME(3) NOT NULL,
    updated_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_comment_status CHECK (status IN ('VISIBLE', 'HIDDEN')),
    CONSTRAINT fk_comment_offer FOREIGN KEY (offer_id) REFERENCES skill_offers (id) ON DELETE CASCADE,
    CONSTRAINT fk_comment_parent FOREIGN KEY (parent_comment_id) REFERENCES skill_offer_comments (id)
);

CREATE INDEX ix_comment_offer ON skill_offer_comments (offer_id, status, created_at);

CREATE TABLE skill_proofs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    type VARCHAR(20) NOT NULL,
    url_or_file_id VARCHAR(500) NOT NULL,
    description VARCHAR(300) NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT chk_proof_type CHECK (type IN ('LINK', 'FILE', 'CERTIFICATE', 'PROJECT')),
    CONSTRAINT fk_proof_offer FOREIGN KEY (offer_id) REFERENCES skill_offers (id) ON DELETE CASCADE
);

CREATE INDEX ix_proof_offer ON skill_proofs (offer_id);

CREATE TABLE skill_verifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    requested_at DATETIME(3) NOT NULL,
    assigned_mentor_id BIGINT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'REQUESTED',
    level VARCHAR(20) NULL,
    remarks VARCHAR(500) NULL,
    decided_at DATETIME(3) NULL,
    CONSTRAINT chk_verif_status CHECK (status IN ('REQUESTED', 'IN_REVIEW', 'VERIFIED', 'NEEDS_EVIDENCE', 'REJECTED')),
    CONSTRAINT fk_verif_offer FOREIGN KEY (offer_id) REFERENCES skill_offers (id) ON DELETE CASCADE
);

CREATE INDEX ix_verif_status ON skill_verifications (status, requested_at);
CREATE INDEX ix_verif_offer ON skill_verifications (offer_id, requested_at);

CREATE TABLE bookmarks (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    offer_id BIGINT NOT NULL,
    created_at DATETIME(3) NOT NULL,
    CONSTRAINT uq_bookmark_user_offer UNIQUE (user_id, offer_id),
    CONSTRAINT fk_bookmark_offer FOREIGN KEY (offer_id) REFERENCES skill_offers (id) ON DELETE CASCADE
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
    CONSTRAINT uq_skill_outbox_event_id UNIQUE (event_id)
);

CREATE INDEX ix_skill_outbox_status ON outbox_event (status, created_at);

CREATE TABLE processed_event (
    event_id VARCHAR(36) PRIMARY KEY,
    consumer_service VARCHAR(60) NOT NULL,
    processed_at DATETIME(3) NOT NULL
);
