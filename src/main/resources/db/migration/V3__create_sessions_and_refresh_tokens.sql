-- Một phiên = một lần đăng nhập trên một thiết bị (BR-07), chính là "family" của ADR 0004.
-- Thu hồi cả phiên chỉ cần cập nhật một dòng: revoked_at.
CREATE TABLE sessions (
    id            UUID        PRIMARY KEY DEFAULT uuidv7(),
    user_id       UUID        NOT NULL,
    user_agent    VARCHAR(512),
    ip            INET,
    created_at    TIMESTAMPTZ NOT NULL,
    last_used_at  TIMESTAMPTZ NOT NULL,
    expires_at    TIMESTAMPTZ NOT NULL, -- hạn tuyệt đối 30 ngày, refresh không gia hạn được (BR-09)
    revoked_at    TIMESTAMPTZ,
    revoke_reason VARCHAR(20),
    CONSTRAINT fk_sessions_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_sessions_revoke_reason CHECK (revoke_reason IN (
        'LOGOUT', 'LOGOUT_ALL', 'SESSION_REVOKED', 'PASSWORD_CHANGED',
        'PASSWORD_RESET', 'ADMIN_LOCKED', 'ROLE_CHANGED', 'REUSE_DETECTED')),
    CONSTRAINT ck_sessions_revoked CHECK ((revoked_at IS NULL) = (revoke_reason IS NULL))
);

CREATE INDEX ix_sessions_active ON sessions (user_id) WHERE revoked_at IS NULL;

-- Mỗi lần refresh sinh một dòng mới. Token cũ được giữ lại (used_at) để nhận ra khi bị gửi lại (US-05).
CREATE TABLE refresh_tokens (
    id             UUID        PRIMARY KEY DEFAULT uuidv7(),
    session_id     UUID        NOT NULL,
    token_hash     CHAR(64)    NOT NULL,
    expires_at     TIMESTAMPTZ NOT NULL,
    used_at        TIMESTAMPTZ,
    replaced_by_id UUID,
    created_at     TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_refresh_tokens_session FOREIGN KEY (session_id) REFERENCES sessions (id) ON DELETE CASCADE,
    CONSTRAINT fk_refresh_tokens_replaced_by FOREIGN KEY (replaced_by_id) REFERENCES refresh_tokens (id) ON DELETE SET NULL,
    CONSTRAINT uq_refresh_tokens_hash UNIQUE (token_hash)
);

-- Xoá phiên thì xoá theo token; tác vụ dọn dẹp tìm token hết hạn (NFR-18)
CREATE INDEX ix_refresh_tokens_session ON refresh_tokens (session_id);
CREATE INDEX ix_refresh_tokens_expires_at ON refresh_tokens (expires_at);
