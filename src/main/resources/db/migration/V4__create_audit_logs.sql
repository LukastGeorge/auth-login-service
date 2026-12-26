-- Nhật ký bảo mật (US-17). Bảng chỉ ghi thêm: ứng dụng không bao giờ sửa hay xoá dòng nào.
CREATE TABLE audit_logs (
    id         BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id    UUID,       -- người bị tác động; NULL khi đăng nhập bằng email không tồn tại
    event_type VARCHAR(30) NOT NULL,
    ip         INET,
    user_agent VARCHAR(512),
    details    JSONB       NOT NULL, -- không bao giờ chứa mật khẩu, token hay email đầy đủ
    created_at TIMESTAMPTZ NOT NULL,
    -- Không ON DELETE CASCADE: xoá người dùng không được làm mất bằng chứng
    CONSTRAINT fk_audit_logs_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_audit_logs_event_type CHECK (event_type IN (
        'REGISTERED', 'EMAIL_VERIFIED', 'LOGIN_SUCCEEDED', 'LOGIN_FAILED', 'ACCOUNT_TEMP_LOCKED',
        'ACCOUNT_ADMIN_LOCKED', 'ACCOUNT_UNLOCKED', 'PASSWORD_RESET', 'PASSWORD_CHANGED',
        'REFRESH_TOKEN_REUSE', 'ROLE_CHANGED'))
);

-- Mỗi index phục vụ một bộ lọc của US-17
CREATE INDEX ix_audit_logs_created_at ON audit_logs (created_at);
CREATE INDEX ix_audit_logs_user ON audit_logs (user_id, created_at);
CREATE INDEX ix_audit_logs_event_type ON audit_logs (event_type, created_at);
