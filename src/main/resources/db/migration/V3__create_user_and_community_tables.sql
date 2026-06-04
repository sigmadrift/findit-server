-- 유저 인증 / 프로필 / 커뮤니티 / 비밀번호 재설정 토큰
-- ID는 애플리케이션에서 생성하는 UUID 문자열(VARCHAR(36))로 통일하여 PostgreSQL/H2 양쪽 호환 유지.

CREATE TABLE IF NOT EXISTS users (
    id            VARCHAR(36) PRIMARY KEY,
    email         VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    created_at    TIMESTAMP NOT NULL,
    updated_at    TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS profiles (
    id         VARCHAR(36) PRIMARY KEY,
    email      VARCHAR(255),
    nickname   VARCHAR(100),
    state      VARCHAR(100),
    city       VARCHAR(100),
    keywords   TEXT,
    avatar_url VARCHAR(500),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS community (
    id              VARCHAR(36) PRIMARY KEY,
    title           VARCHAR(255) NOT NULL,
    content         TEXT NOT NULL,
    tag             VARCHAR(255),
    author_id       VARCHAR(36),
    author_nickname VARCHAR(100),
    created_at      TIMESTAMP NOT NULL,
    updated_at      TIMESTAMP
);

CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id         VARCHAR(36) PRIMARY KEY,
    user_id    VARCHAR(36) NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    used       BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_profiles_nickname ON profiles (nickname);
CREATE INDEX IF NOT EXISTS idx_community_created_at ON community (created_at);
CREATE INDEX IF NOT EXISTS idx_prt_token_hash ON password_reset_tokens (token_hash);
