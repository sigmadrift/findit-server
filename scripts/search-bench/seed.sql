-- 검색 벤치마크용 행을 만든다. 운영과 같은 모양을 내려고 dumps/ 의 실제 행을 견본으로 되풀이해 쓴다.
-- 날짜는 오늘(:today)에서 거꾸로 하루 2,500건(습득물), 150건(분실물)씩 채운다. 오래된 행부터 넣어
-- 힙 순서가 수집 순서(오래된 것이 앞)와 같게 한다.
--
-- psql -v found_rows=1000000 -v lost_rows=200000 -v today=2026-12-13 -v dumpdir=/dumps -f seed.sql
-- 테이블은 Flyway V1~V10 이 만든 상태여야 한다. 기존 행은 지운다.

\set ON_ERROR_STOP on
-- 도커 기본 /dev/shm(64MB) 로는 병렬 해시 조인이 공유 메모리를 못 잡는다.
SET max_parallel_workers_per_gather = 0;

TRUNCATE found_items, lost_items;

CREATE TEMP TABLE found_seed (
    atc_id text, clr_nm text, dep_place text, fd_file_path_img text,
    fd_prdt_nm text, fd_sbjt text, fd_sn text, fd_ymd text, prdt_cl_nm text
);
CREATE TEMP TABLE lost_seed (
    atc_id text, lst_place text, lst_prdt_nm text, lst_sbjt text,
    lst_ymd text, prdt_cl_nm text, rnum text
);
\set found_csv :dumpdir '/found_items.csv'
\set lost_csv :dumpdir '/lost_items.csv'
COPY found_seed FROM :'found_csv' WITH (FORMAT csv);
COPY lost_seed FROM :'lost_csv' WITH (FORMAT csv);

ALTER TABLE found_seed ADD COLUMN k bigserial;
ALTER TABLE lost_seed ADD COLUMN k bigserial;

-- 하루 2,500건 중 출처 비율: 포털기관 2,000, 경기 300, 대전 30, 나머지 경찰관서.
INSERT INTO found_items (atc_id, fd_prdt_nm, prdt_cl_nm, fd_ymd, fd_sbjt, fd_file_path_img,
                         dep_place, clr_nm, fd_sn, source, alert_processed_at)
SELECT 'F' || to_char(d, 'YYYYMMDD') || lpad(g.i::text, 8, '0'),
       s.fd_prdt_nm, s.prdt_cl_nm, to_char(d, 'YYYYMMDD'), s.fd_sbjt, s.fd_file_path_img,
       s.dep_place, s.clr_nm, s.fd_sn,
       CASE WHEN g.i % 2500 < 2000 THEN 'police-portal'
            WHEN g.i % 2500 < 2300 THEN 'police-gg'
            WHEN g.i % 2500 < 2330 THEN 'daejeon-metro'
            ELSE 'police' END,
       now()
FROM generate_series(0, :found_rows - 1) AS g(i)
CROSS JOIN LATERAL (
    SELECT (:'today'::date - ((:found_rows - 1 - g.i) / 2500)::int) AS d
) AS day
JOIN found_seed s ON s.k = (g.i::bigint * 7919) % (SELECT count(*) FROM found_seed) + 1
ORDER BY g.i;

INSERT INTO lost_items (atc_id, prdt_cl_nm, lst_place, lst_ymd, lst_prdt_nm, lst_sbjt, rnum, source)
SELECT 'L' || to_char(d, 'YYYYMMDD') || lpad(g.i::text, 8, '0'),
       s.prdt_cl_nm, s.lst_place, to_char(d, 'YYYYMMDD'), s.lst_prdt_nm, s.lst_sbjt, s.rnum, 'police'
FROM generate_series(0, :lost_rows - 1) AS g(i)
CROSS JOIN LATERAL (
    SELECT (:'today'::date - ((:lost_rows - 1 - g.i) / 150)::int) AS d
) AS day
JOIN lost_seed s ON s.k = (g.i::bigint * 7919) % (SELECT count(*) FROM lost_seed) + 1
ORDER BY g.i;

VACUUM (PARALLEL 0, ANALYZE) found_items;
VACUUM (PARALLEL 0, ANALYZE) lost_items;

SELECT 'found_items' AS t, count(*), min(fd_ymd), max(fd_ymd), pg_size_pretty(pg_total_relation_size('found_items')) FROM found_items
UNION ALL
SELECT 'lost_items', count(*), min(lst_ymd), max(lst_ymd), pg_size_pretty(pg_total_relation_size('lost_items')) FROM lost_items;
