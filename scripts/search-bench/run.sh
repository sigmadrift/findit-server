#!/usr/bin/env bash
# 검색 벤치마크 한 판. 운영과 같은 postgres:16-alpine(기본 설정, /dev/shm 64MB)에 V1~V11 을 올리고
# dumps/ 를 견본으로 행을 채운 뒤 bench.py 로 잰다. 끝나면 컨테이너를 지운다.
#
# scripts/search-bench/run.sh <행 수> <출력 디렉터리> [trgm]
#   trgm 을 주면 pg_trgm GIN 인덱스를 search_text 에 더해 한 번 더 잰다(V11 에는 없는 선택지).
set -euo pipefail
export MSYS_NO_PATHCONV=1

rows=$1
out=$2
repo=$(cd "$(dirname "$0")/../.." && (pwd -W 2>/dev/null || pwd))
here=$(dirname "$0")
name=findit-search-bench-$rows
mkdir -p "$out"

docker rm -f "$name" >/dev/null 2>&1 || true
docker run -d --name "$name" -e POSTGRES_DB=findit -e POSTGRES_USER=findit -e POSTGRES_PASSWORD=bench \
  -v "$repo/dumps:/dumps:ro" postgres:16-alpine >/dev/null
trap 'docker rm -f "$name" >/dev/null' EXIT
until docker exec "$name" pg_isready -U findit -d findit -q; do sleep 1; done
sleep 2

for f in $(ls "$repo"/src/main/resources/db/migration/V*.sql | sort -V); do
  docker exec -i "$name" psql -q -v ON_ERROR_STOP=1 -U findit -d findit < "$f"
done
docker exec -i "$name" psql -q -U findit -d findit -v found_rows="$rows" -v lost_rows="$rows" \
  -v today=2026-12-13 -v dumpdir=/dumps < "$here/seed.sql" | tee "$out/seed-$rows.txt"

python "$here/bench.py" "$name" "$rows" old,sorted,shipped 5 | tee "$out/bench-$rows.md"

if [ "${3:-}" = trgm ]; then
  docker exec "$name" psql -U findit -d findit -c '\timing on' \
    -c 'CREATE EXTENSION IF NOT EXISTS pg_trgm' \
    -c 'CREATE INDEX found_items_search_trgm ON found_items USING gin (search_text gin_trgm_ops)' \
    -c 'CREATE INDEX lost_items_search_trgm ON lost_items USING gin (search_text gin_trgm_ops)' \
    -c 'ANALYZE found_items' -c 'ANALYZE lost_items' | tee "$out/trgm-build-$rows.txt"
  python "$here/bench.py" "$name" "$rows+trgm" shipped 5 | tee "$out/bench-$rows-trgm.md"
fi
