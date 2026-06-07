-- 키워드 알림: 신규 습득물이 사용자 관심 키워드와 매칭되면 생성
CREATE TABLE IF NOT EXISTS notification (
    id         VARCHAR(36) PRIMARY KEY,
    user_id    VARCHAR(36)  NOT NULL,
    type       VARCHAR(20)  NOT NULL,
    title      VARCHAR(255) NOT NULL,
    message    VARCHAR(500),
    item_id    VARCHAR(100),
    item_type  VARCHAR(10),
    keyword    VARCHAR(100),
    is_read    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP    NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_notification_user_created ON notification (user_id, created_at);
