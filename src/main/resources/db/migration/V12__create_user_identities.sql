-- 구글·카카오 계정 연결. 소셜로만 가입한 사용자는 비밀번호가 없고, 카카오는 이메일을 주지 않을 수 있다.
-- users.email 의 UNIQUE 는 그대로 둔다(PostgreSQL 은 NULL 끼리 겹쳐도 허용한다).

ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE users ALTER COLUMN email DROP NOT NULL;

CREATE TABLE user_identities (
    provider         VARCHAR(20)  NOT NULL,
    provider_user_id VARCHAR(255) NOT NULL,
    user_id          VARCHAR(36)  NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at       TIMESTAMP    NOT NULL,
    PRIMARY KEY (provider, provider_user_id)
);

CREATE INDEX idx_user_identities_user_id ON user_identities (user_id);
