-- 북마크(분실/습득 아이템) : 외부 경찰청 데이터라 표시에 필요한 스냅샷을 함께 저장
CREATE TABLE IF NOT EXISTS bookmark (
    id         VARCHAR(36) PRIMARY KEY,
    user_id    VARCHAR(36)  NOT NULL,
    item_id    VARCHAR(100) NOT NULL,
    item_type  VARCHAR(10),
    name       VARCHAR(255),
    place      VARCHAR(255),
    image_url  TEXT,
    category   VARCHAR(255),
    item_date  VARCHAR(20),
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uq_bookmark_user_item UNIQUE (user_id, item_id)
);
CREATE INDEX IF NOT EXISTS idx_bookmark_user_created ON bookmark (user_id, created_at);

-- 커뮤니티 좋아요(공감)
CREATE TABLE IF NOT EXISTS community_like (
    id         VARCHAR(36) PRIMARY KEY,
    user_id    VARCHAR(36) NOT NULL,
    post_id    VARCHAR(36) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    CONSTRAINT uq_like_user_post UNIQUE (user_id, post_id),
    CONSTRAINT fk_like_post FOREIGN KEY (post_id) REFERENCES community (id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS idx_like_post ON community_like (post_id);
