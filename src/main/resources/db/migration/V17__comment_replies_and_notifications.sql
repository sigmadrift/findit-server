-- 댓글의 답글과 댓글 알림.

-- 답글이 붙은 뿌리 댓글. 뿌리 댓글은 NULL 이다. 뿌리를 지우면 답글도 지워진다.
ALTER TABLE community_comment ADD COLUMN parent_id VARCHAR(36) REFERENCES community_comment (id) ON DELETE CASCADE;
CREATE INDEX idx_community_comment_parent ON community_comment (parent_id);

-- 답을 받는 사람. 답한 댓글의 작성자와, 그 댓글에 적혀 있던 닉네임이다. 뿌리 댓글이면 NULL 이고, 받는 사람이 탈퇴하면 NULL 이 된다.
-- 비밀 답글을 읽을 사람을 정하므로, 답한 댓글이 지워져도 남게 댓글이 아니라 사람을 가리킨다.
ALTER TABLE community_comment ADD COLUMN reply_to_author_id VARCHAR(36) REFERENCES users (id) ON DELETE SET NULL;
ALTER TABLE community_comment ADD COLUMN reply_to_nickname VARCHAR(100);
CREATE INDEX idx_community_comment_reply_to ON community_comment (reply_to_author_id);

-- 알림을 만든 댓글. 키워드 알림은 NULL 이다. 알림에 댓글 내용이 일부 실리므로 댓글을 지우면 알림도 지워진다.
ALTER TABLE notification ADD COLUMN comment_id VARCHAR(36) REFERENCES community_comment (id) ON DELETE CASCADE;
-- 댓글 하나는 한 사람에게 한 번만 알린다.
CREATE UNIQUE INDEX ux_notification_comment_user ON notification (comment_id, user_id);
