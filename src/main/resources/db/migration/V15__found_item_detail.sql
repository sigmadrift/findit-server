-- 습득물 상세 정보. 목록 API 에는 없고 상세 API 를 불러야 온다. 처음 열어 볼 때 채운다.
ALTER TABLE found_items
    ADD COLUMN tel               VARCHAR(50),
    ADD COLUMN org_nm            VARCHAR(200),
    ADD COLUMN fd_place          VARCHAR(200),
    ADD COLUMN fd_hor            VARCHAR(10),
    ADD COLUMN cste_ste_nm       VARCHAR(50),
    ADD COLUMN keep_orgn_se_nm   VARCHAR(100),
    ADD COLUMN uniq              TEXT,
    ADD COLUMN detail_fetched_at TIMESTAMPTZ;
