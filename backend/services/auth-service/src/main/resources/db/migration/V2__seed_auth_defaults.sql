INSERT INTO roles (name) VALUES
    ('STUDENT'),
    ('MENTOR'),
    ('FACULTY_MENTOR'),
    ('ADMIN'),
    ('SUPER_ADMIN');

INSERT INTO allowed_domains (tenant_id, domain, portal_scope, active, created_at) VALUES
    (1, 'college.edu.in', 'ALL', TRUE, CURRENT_TIMESTAMP(3));
