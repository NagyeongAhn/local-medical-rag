CREATE TABLE app_user (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE TABLE auth_token (
    token_hash VARCHAR(64) PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_user(id) ON DELETE CASCADE,
    expires_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_auth_token_user ON auth_token(user_id);
ALTER TABLE medical_document ADD COLUMN owner_id UUID REFERENCES app_user(id);
CREATE INDEX idx_medical_document_owner_created ON medical_document(owner_id, created_at DESC);
-- 기존 문서는 보존하되 소유자를 명시적으로 배정하기 전에는 접근할 수 없습니다.
