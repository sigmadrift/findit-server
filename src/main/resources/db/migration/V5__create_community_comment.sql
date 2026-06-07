-- 커뮤니티 댓글
CREATE TABLE IF NOT EXISTS community_comment (
    id              VARCHAR(36) PRIMARY KEY,
    post_id         VARCHAR(36) NOT NULL,
    content         TEXT NOT NULL,
    author_id       VARCHAR(36),
    author_nickname VARCHAR(100),
    created_at      TIMESTAMP NOT NULL,
    updated_at      TIMESTAMP,
    CONSTRAINT fk_community_comment_post
        FOREIGN KEY (post_id) REFERENCES community (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_community_comment_post_created
    ON community_comment (post_id, created_at);
