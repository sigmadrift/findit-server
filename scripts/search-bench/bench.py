"""검색 쿼리의 EXPLAIN (ANALYZE, BUFFERS) 를 낱말·변형별로 되풀이해 재고 표로 낸다.

python bench.py <container> <label> <variant>[,<variant>...] [runs]

컨테이너 안의 psql 로 실행한다. 쿼리는 앱(Hibernate)이 보내는 SQL 과 같은 모양이다.
변형마다 페이지 쿼리와 건수 쿼리를 잰다. 앱은 페이지가 꽉 차거나 비었을 때 건수 쿼리도 부른다.
변형:
  old      main(484cf4f). 네 컬럼 lower() LIKE, 정렬 없음, 이스케이프 없음.
  sorted   old 조건에 최신순 정렬과 ESCAPE 만 더한 것(마이그레이션 없음).
  shipped  V11 의 search_text 생성 열에 LIKE, 최신순 정렬. 지금 코드가 보내는 쿼리.
"""
import json
import statistics
import subprocess
import sys

KEYWORDS = {"common": "지갑", "two-char": "우산", "place": "시흥경찰서", "rare": "마뗑킴"}

TABLES = {
    "found": ("found_items", "fd_ymd", ["fd_sbjt", "dep_place", "fd_prdt_nm", "prdt_cl_nm"],
              "atc_id, clr_nm, dep_place, fd_file_path_img, fd_prdt_nm, fd_sbjt, fd_sn, fd_ymd, prdt_cl_nm"),
    "lost": ("lost_items", "lst_ymd", ["lst_place", "lst_prdt_nm", "lst_sbjt", "prdt_cl_nm"],
             "atc_id, lst_place, lst_prdt_nm, lst_sbjt, lst_ymd, prdt_cl_nm, rnum"),
}


def queries(table_kind, variant, offset):
    table, ymd, cols, select_cols = TABLES[table_kind]
    if variant == "old":
        pred = " or ".join(f"lower({c}) like lower(('%'||$1||'%')) escape ''" for c in cols)
        order = ""
    elif variant == "sorted":
        pred = " or ".join(f"lower({c}) like $1 escape '\\'" for c in cols)
        order = f" order by {ymd} desc, atc_id desc"
    elif variant == "shipped":
        select_cols += ", search_text"
        pred = "search_text like $1 escape '\\'"
        order = f" order by {ymd} desc, atc_id desc"
    else:
        raise SystemExit(f"unknown variant {variant}")
    page = f"select {select_cols} from {table} where {pred}{order} offset {offset} rows fetch first 12 rows only"
    count = f"select count(atc_id) from {table} where {pred}"
    return page, count


def param(variant, keyword):
    if variant == "old":
        return keyword
    escaped = keyword.lower().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    return f"%{escaped}%"


def explain(container, sql, value):
    lit = value.replace("'", "''")
    # 앱처럼 바인드 변수로 실행한다. 계획은 값마다 새로 세운다(custom plan).
    script = (f"set plan_cache_mode = force_custom_plan;\n"
              f"prepare q(text) as {sql};\n"
              f"explain (analyze, buffers, format json) execute q('{lit}');\n")
    out = subprocess.run(["docker", "exec", "-i", container, "psql", "-U", "findit", "-d", "findit", "-At", "-q"],
                         input=script.encode(), capture_output=True, check=True).stdout.decode()
    plan = json.loads(out[out.index("["):])[0]
    nodes = []

    def walk(n):
        nodes.append(n["Node Type"] + (f"({n['Index Name']})" if "Index Name" in n else ""))
        for c in n.get("Plans", []):
            walk(c)

    walk(plan["Plan"])
    p = plan["Plan"]
    return {"ms": plan["Execution Time"], "rows": p["Actual Rows"],
            "hit": p.get("Shared Hit Blocks", 0), "read": p.get("Shared Read Blocks", 0),
            "plan": " > ".join(nodes[:5])}


def main():
    container, label, names = sys.argv[1], sys.argv[2], sys.argv[3].split(",")
    runs = int(sys.argv[4]) if len(sys.argv) > 4 else 5
    results = {}
    # 변형을 번갈아 돌려 캐시와 잡음이 어느 한쪽에 몰리지 않게 한다.
    for _ in range(runs):
        for table_kind in TABLES:
            for keyword in KEYWORDS.values():
                for offset in (0, 1200):
                    for variant in names:
                        page_sql, count_sql = queries(table_kind, variant, offset)
                        parts = [("page", page_sql)] + ([("count", count_sql)] if offset == 0 else [])
                        for part, sql in parts:
                            r = explain(container, sql, param(variant, keyword))
                            results.setdefault((table_kind, keyword, offset, part, variant), []).append(r)
    print("| rows | table | keyword | offset | query | variant | median ms | min-max ms | result rows | buffers hit/read | plan |")
    print("|---|---|---|---|---|---|---|---|---|---|---|")
    for (table_kind, keyword, offset, part, variant), rs in results.items():
        ms = [r["ms"] for r in rs]
        last = rs[-1]
        print(f"| {label} | {table_kind} | {keyword} | {offset} | {part} | {variant} | {statistics.median(ms):.1f} | "
              f"{min(ms):.1f}-{max(ms):.1f} | {last['rows']} | {last['hit']}/{last['read']} | {last['plan']} |")


if __name__ == "__main__":
    main()
