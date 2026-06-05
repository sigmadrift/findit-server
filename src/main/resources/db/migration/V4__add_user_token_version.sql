-- 토큰 무효화(리프레시 토큰 폐기)용 사용자별 토큰 버전 컬럼.
-- 로그아웃/비밀번호 변경/비밀번호 재설정 시 값을 증가시켜 기존 토큰을 무효화한다.

ALTER TABLE users ADD COLUMN token_version INT NOT NULL DEFAULT 0;
