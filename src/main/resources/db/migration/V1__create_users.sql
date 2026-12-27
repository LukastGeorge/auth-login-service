-- Người dùng (docs/03-design.md mục 2.1–2.3).
-- Trạng thái tài khoản KHÔNG lưu thành cột mà suy ra từ admin_locked_at, locked_until, email_verified (BR-08).
CREATE TABLE users (
    id                 UUID         PRIMARY KEY DEFAULT uuidv7(),
    email              VARCHAR(254) NOT NULL,
    password_hash      VARCHAR(60)  NOT NULL,
    role               VARCHAR(20)  NOT NULL,
    email_verified     BOOLEAN      NOT NULL DEFAULT FALSE,
    failed_login_count INTEGER      NOT NULL DEFAULT 0,
    locked_until       TIMESTAMPTZ,
    admin_locked_at    TIMESTAMPTZ,
    created_at         TIMESTAMPTZ  NOT NULL,
    updated_at         TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_failed_login_count CHECK (failed_login_count >= 0)
);
