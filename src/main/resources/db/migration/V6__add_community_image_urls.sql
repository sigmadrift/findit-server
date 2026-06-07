-- 커뮤니티 게시글 이미지 첨부 (줄바꿈 구분 URL 목록을 TEXT 로 저장)
ALTER TABLE community ADD COLUMN IF NOT EXISTS image_urls TEXT;
