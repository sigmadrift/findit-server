-- 수집 단위를 '실행'에서 '출처별 날짜'로 바꾼다.

-- 출처·종류·날짜마다 마지막 수집 결과 한 행. fetched = total_count 이면 done.
CREATE TABLE sync_day (
    source      VARCHAR(30) NOT NULL,
    kind        VARCHAR(10) NOT NULL CHECK (kind IN ('found', 'lost')),
    ymd         DATE        NOT NULL,
    total_count INTEGER,
    fetched     INTEGER     NOT NULL,
    status      VARCHAR(10) NOT NULL CHECK (status IN ('done', 'failed')),
    finished_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (source, kind, ymd)
);

-- 기존 행은 모두 경찰청(경찰관서) 수집분이다.
ALTER TABLE found_items ADD COLUMN source VARCHAR(30) NOT NULL DEFAULT 'police';
ALTER TABLE lost_items  ADD COLUMN source VARCHAR(30) NOT NULL DEFAULT 'police';

-- 처음 저장된 시각. upsert 갱신은 이 컬럼을 건드리지 않는다. 기존 행은 마이그레이션 시각.
ALTER TABLE found_items ADD COLUMN first_seen_at TIMESTAMPTZ NOT NULL DEFAULT now();

-- 알림 생성이 끝난 시각. 기존 행은 이미 처리된 것으로 보고 마이그레이션 시각을 넣고,
-- 기본값을 지워 이후 들어오는 행은 NULL(미처리)로 시작한다. 행을 다시 쓰지 않는다.
ALTER TABLE found_items ADD COLUMN alert_processed_at TIMESTAMPTZ DEFAULT now();
ALTER TABLE found_items ALTER COLUMN alert_processed_at DROP DEFAULT;
