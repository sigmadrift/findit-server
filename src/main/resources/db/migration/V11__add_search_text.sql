-- 검색 대상 네 컬럼을 소문자로 이어 붙인 생성 열. 검색은 이 열 하나에 LIKE 를 건다.
-- 행마다 lower() 를 네 번 부르던 일을 저장할 때 한 번으로 옮긴다. 확장(pg_trgm)은 쓰지 않는다.
-- 구분자가 줄바꿈이라 한 줄짜리 검색어는 두 컬럼에 걸쳐 맞지 않는다.
ALTER TABLE found_items ADD COLUMN search_text TEXT GENERATED ALWAYS AS (
    lower(coalesce(fd_prdt_nm, '') || E'\n' || coalesce(dep_place, '') || E'\n'
          || coalesce(prdt_cl_nm, '') || E'\n' || coalesce(fd_sbjt, ''))
) STORED;

ALTER TABLE lost_items ADD COLUMN search_text TEXT GENERATED ALWAYS AS (
    lower(coalesce(lst_prdt_nm, '') || E'\n' || coalesce(lst_place, '') || E'\n'
          || coalesce(prdt_cl_nm, '') || E'\n' || coalesce(lst_sbjt, ''))
) STORED;
