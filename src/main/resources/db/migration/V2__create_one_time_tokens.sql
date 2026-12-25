-- Mã dùng một lần trong link email: xác minh email và đặt lại mật khẩu (BR-04).
-- Chỉ lưu SHA-256 của mã (NFR-01): lộ database cũng không dùng được link.
CREATE TABLE one_time_tokens (
    id         UUID        PRIMARY KEY DEFAULT uuidv7(),
    user_id    UUID        NOT NULL,
    purpose    VARCHAR(20) NOT NULL,
    token_hash CHAR(64)    NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_one_time_tokens_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT uq_one_time_tokens_hash UNIQUE (token_hash),
    CONSTRAINT ck_one_time_tokens_purpose CHECK (purpose IN ('VERIFY_EMAIL', 'RESET_PASSWORD'))
);

-- Tìm nhanh các mã còn hiệu lực của một người để vô hiệu khi gửi lại link
CREATE INDEX ix_one_time_tokens_active ON one_time_tokens (user_id, purpose) WHERE used_at IS NULL;
