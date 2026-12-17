-- 이전 탈퇴는 profiles 와 users 만 지웠다. 그 사용자들의 흔적을 지금의 탈퇴와 같게 정리한다(AccountEraser 와 같은 규칙).
-- 글과 댓글은 남기고 작성자를 끊는다. 이름은 "탈퇴한 사용자"로 바꾸고, 사진 파일은 남지 않으므로 글의 사진 목록을 비운다.
-- users 에 없는 ID 를 가리키는 행만 바꾸므로 다시 돌려도 결과가 같다. users.id 는 NULL 이 없어 NOT IN 이 안전하다.

UPDATE community
SET author_id = NULL, author_nickname = '탈퇴한 사용자', image_urls = NULL
WHERE author_id IS NOT NULL AND author_id NOT IN (SELECT id FROM users);

UPDATE community_comment
SET author_id = NULL, author_nickname = '탈퇴한 사용자'
WHERE author_id IS NOT NULL AND author_id NOT IN (SELECT id FROM users);

DELETE FROM community_like WHERE user_id NOT IN (SELECT id FROM users);
DELETE FROM bookmark WHERE user_id NOT IN (SELECT id FROM users);
DELETE FROM notification WHERE user_id NOT IN (SELECT id FROM users);
DELETE FROM password_reset_tokens WHERE user_id NOT IN (SELECT id FROM users);
DELETE FROM profiles WHERE id NOT IN (SELECT id FROM users);
