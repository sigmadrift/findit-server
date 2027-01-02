-- 글·댓글 신고와 숨김, 비밀 댓글, 이메일 소유 확인.

-- 이 이메일이 본인 것임을 확인한 시각. 이메일 가입은 소유를 확인하지 않으므로 NULL 로 시작한다.
-- 제공자 계정은 검증된 이메일이 같을 때만 연결되므로, 이미 연결된 사용자의 이메일은 확인된 것이다.
ALTER TABLE users ADD COLUMN email_verified_at TIMESTAMP;
UPDATE users
SET email_verified_at = (SELECT min(i.created_at) FROM user_identities i WHERE i.user_id = users.id)
WHERE email IS NOT NULL;

ALTER TABLE community ADD COLUMN hidden_at TIMESTAMP;
ALTER TABLE community_comment ADD COLUMN hidden_at TIMESTAMP;
ALTER TABLE community_comment ADD COLUMN secret BOOLEAN NOT NULL DEFAULT FALSE;

-- 신고 한 건. target_id 는 target_type 에 따라 글이나 댓글의 ID 이고, post_id 는 그 대상이 속한 글이다.
-- 판정 기록은 대상이 지워진 뒤에도 남으므로 글과 댓글에 외래 키를 걸지 않는다.
CREATE TABLE community_report (
    id          VARCHAR(36) PRIMARY KEY,
    target_type VARCHAR(10) NOT NULL,
    target_id   VARCHAR(36) NOT NULL,
    post_id     VARCHAR(36) NOT NULL,
    reporter_id VARCHAR(36) REFERENCES users (id) ON DELETE SET NULL,
    reason      VARCHAR(20) NOT NULL,
    detail      VARCHAR(300),
    created_at  TIMESTAMP   NOT NULL,
    resolved_at TIMESTAMP,
    resolution  VARCHAR(10),
    CONSTRAINT uq_report_target_reporter UNIQUE (target_type, target_id, reporter_id)
);

CREATE INDEX idx_report_post ON community_report (post_id);
CREATE INDEX idx_report_reporter ON community_report (reporter_id);
