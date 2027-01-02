# FindIt 공개 서비스 전환 설계

목표는 FindIt을 불특정 다수가 가입해 쓰는 공개 서비스로 만드는 것이다. 범위는 분실물과 습득물의 통합 검색과 키워드 알림이다. 경찰청 데이터에서 시작해 수집할 수 있는 출처를 하나씩 더하고, 사용자가 직접 올리는 분실·습득 글도 같은 검색에 넣는다(운영자 결정, 2026-12-12). "여기 한 곳만 찾아도 된다"가 제품의 약속이다. 인프라는 Oracle 단일 서버와 `docker compose`를 유지한다.

이 문서는 설계와 실행 순서다. 구현은 포함하지 않는다. 각 PR은 하나의 변경과 그 변경의 증거를 가진다.

## 지금 상태에서 공개하면 안 되는 이유

아래는 모두 코드나 데이터에서 확인했다.

| 문제 | 근거 |
| --- | --- |
| API 키가 공개돼 있다 | 프론트가 `VITE_API_SECURITY_KEY`를 번들에 넣어 `X-API-KEY`로 보낸다 (`find-it/src/lib/api/auth.ts:53`). 이 키로 분실물과 습득물의 `POST`, `PUT`, `DELETE`가 된다. |
| 프로필 조회가 이메일을 공개한다 | `GET /api/profiles/**`는 `permitAll`이고 `ProfileResponse`에 `email`과 `keywords`가 있다. |
| 로그아웃 후에도 액세스 토큰이 통한다 | `JwtAuthenticationFilter`가 `ver` 클레임을 검사하지 않는다. |
| 습득물 수집이 잘린다 | 수집 상한은 실행당 1,000건이다. `dumps/found_items.csv`의 등록일별 건수 중앙값이 983건이다. 상한에 붙어 있다는 뜻이다. 실제 발생량은 그 이상으로 추정한다. |
| 알림이 유실될 수 있다 | 신규 습득물 목록이 메모리에만 있다. upsert 뒤 알림 생성 전에 프로세스가 죽으면 그 습득물의 알림은 다시 만들어지지 않는다. |
| 알림이 앱 밖으로 나가지 않는다 | 프론트가 60초마다 안 읽은 수를 조회할 뿐이다 (`NotificationBell.tsx:15`). 앱을 열지 않으면 알 수 없다. |
| 상세 화면에 연락처가 없다 | 프론트는 `tel`, `fdPlace`, `fndKeepOrgnSeNm`을 읽는다 (`getAPIData.ts`). 백엔드 `FoundItemDto`에는 이 필드가 없다. 물건을 찾아도 어디로 연락할지 알 수 없다. |
| 마이그레이션을 테스트하지 않는다 | 테스트는 H2와 `schema.sql`로 돈다. Flyway 스크립트 V1부터 V9는 운영 DB에서 처음 실행된다. |
| 경찰청 서비스 키가 로그에 남는다 | `PoliceApiClient`가 `serviceKey`가 든 URL을 INFO로 기록한다. |
| 백업이 없다 | DB와 업로드 파일이 서버 한 대의 도커 볼륨에만 있다. |
| 수집이 2026-08-01 무렵부터 멈춰 있다 | 운영 화면의 가장 최근 습득물이 2026-08-01이다. 경찰청 습득물·분실물 API가 승인 상태인데도 `SERVICE_KEY_IS_NOT_REGISTERED_ERROR`를 준다(2026-12-12 확인, `docs/SOURCES.md`). 넉 달 동안 아무 경보도 없었다. |
| 배포가 2026-06-15 이후 실패하고 있었다 | compose가 옛 소유자의 이미지 주소를 받으려 했다. PR 19에서 고쳤다. |

## PR 목록과 착지 순서

| 순서 | PR | 변경 | 선행 PR | 운영자 검토 필요 |
| --- | --- | --- | --- | --- |
| 1 | `test-postgres` | 테스트가 실제 PostgreSQL과 Flyway로 돈다 | 없음 | 아니오 |
| 2 | `subtract` | 죽은 코드, 쓰기 API, 옛 AWS 설정을 지운다 | 1 | 아니오 (삭제 승인됨) |
| 3 | `auth-boundary` | 조회는 공개, API 키 제거, 토큰 폐기 반영 | 2 | 아니오 |
| 4 | `privacy` | 프로필 공개 범위 축소, 닉네임 유일성, 탈퇴 정리 | 1 | 예 (API 계약 변경) |
| 5 | `sync-complete` | 날짜 단위로 끝까지 수집한다 | 2 | 아니오 |
| 6 | `alert-reliable` | 알림 생성을 DB 상태 기준으로 바꾼다 | 5 | 아니오 |
| 7 | `search` | 필터를 조합하는 검색과 인덱스 | 2 | 예 (API 추가) |
| 8 | `item-detail` | 상세에 연락처와 보관 기관을 채운다 | 5 | 예 (API 추가) |
| 9 | `email` | 이메일 인증과 알림 메일 | 4, 6 | 예 (Gmail 계정과 일일 한도) |
| 10 | `moderation` | 신고, 관리자 삭제, 업로드 검증 | 4 | 예 (운영 정책) |
| 11 | `ops` | 백업, 로그 회전, 헬스체크, 문서 | 없음 | 예 (버킷 생성과 자격 증명) |
| 12 | `source-portal` | 경찰청 포털기관 습득물을 둘째 출처로 더한다 | 5 | 아니오 |
| 13 | `sources-more` | 출처 조사표를 만들고 통과한 출처를 하나씩 더한다 | 12 | 예 (출처마다 이용 조건) |
| 14 | `user-reports` | 사용자가 올리는 분실·습득 글을 통합 검색과 알림에 넣는다 | 4, 7, 10 | 예 (API 추가, 연락 방식) |

의존 관계는 다음과 같다.

```
1 test-postgres ─┬─ 2 subtract ─┬─ 3 auth-boundary
                 │              ├─ 5 sync-complete ─┬─ 6 alert-reliable ─┐
                 │              │                   └─ 8 item-detail     ├─ 9 email
                 │              └─ 7 search                              │
                 └─ 4 privacy ──────────────────────┬────────────────────┘
                                                    └─ 10 moderation
11 ops (독립)
5 sync-complete ── 12 source-portal ── 13 sources-more
4 privacy, 7 search, 10 moderation ── 14 user-reports
```

3, 5, 7은 2 이후 서로 독립이다. 4는 1 이후 2와 독립이다. 11은 언제든 가능하다. 공개 전 필수는 1부터 6, 11, 12다. 12가 없으면 경찰서에 접수된 물건만 보여서 "한 곳"이라는 약속이 성립하지 않는다. 7부터 9는 공개 품질을 정한다. 10과 14는 함께 나간다. 신고와 삭제 수단 없이 사용자 글을 열지 않는다. 13은 공개 뒤에도 계속되는 일이다.

Flyway 버전 번호는 병합 순서대로 V10부터 매긴다.

모든 PR의 공통 검증은 `./gradlew test` 통과다. 현재 기준은 35건 통과다.

## PR 1. `test-postgres`

Flyway 스크립트를 검증할 수단이 없으면 이후 모든 스키마 변경이 운영에서 처음 실행된다. 그래서 가장 먼저 한다.

- [ ] 선행 없음
- [ ] 파일: `build.gradle`, `src/test/resources/*`, `src/test/java/**/config/*`, 리포지토리 테스트 2개
- [ ] 변경: Testcontainers PostgreSQL 16을 테스트 DB로 쓴다. `schema.sql`, `data.sql`, H2 의존성을 지운다. 테스트 프로필에서 Flyway를 켜고 `ddl-auto=validate`로 둔다.
- [ ] 결과: 테스트 시작 로그에 `Successfully applied 9 migrations`가 나온다.
- [ ] 단위: 기존 35건이 통과한다.
- [ ] 실물: `dumps/*.csv`를 빈 PostgreSQL에 넣고 앱을 띄운다. `GET /api/found-items?size=1`이 200과 `totalElements=160015`를 돌려준다.
- [ ] 성능: `./gradlew test` 소요 시간을 전후로 잰다. CI에서 3분을 넘으면 컨테이너 재사용을 켠다.

## PR 2. `subtract`

뒤에 올 PR들이 다룰 코드를 먼저 줄인다.

- [ ] 선행: 1
- [ ] 파일: `application/collection/*`, `presentation/lostitem/*`, `presentation/founditem/*`, `application/lostitem/*`, `application/founditem/*`, `config/DatabaseConfig.java`, `infrastructure/aws/*`, `application-prod.properties`, `docs/AWS_SSM_SETUP.md`, `docs/PROGRESS.md`
- [ ] 변경 1: `PoliceApiSyncService`와 `fetchAndSaveNewItems`를 지운다. 호출처가 없다.
- [ ] 변경 2: 분실물과 습득물의 `POST`, `PUT`, `DELETE`를 지운다. 데이터는 경찰청 수집으로만 들어온다.
- [ ] 변경 3: 프론트가 쓰지 않는 조회 4종을 지운다. `type`, `location`, `recent`, `date-range`이고 분실물 쪽 대응 경로도 같다. 프론트는 목록, 검색, 상세만 호출한다. PR 7이 조합 검색으로 대체한다.
- [ ] 변경 4: `DatabaseConfig`를 지우고 Spring Boot 기본 Hikari 설정을 쓴다.
- [ ] 변경 5: `application-prod.properties`, `AwsParameterStoreEnvironmentPostProcessor`, `spring.factories`, AWS 문서를 지운다. 배포는 `docker` 프로필만 쓴다. 운영자가 2026-12-12에 삭제를 승인했다.
- [ ] 결과: Swagger에 분실물과 습득물 경로가 각각 3개만 남는다.
- [ ] 단위: 지운 엔드포인트의 테스트를 함께 지운다. 남은 테스트가 통과한다.
- [ ] 실물: 프론트를 로컬 백엔드에 붙여 목록, 검색, 상세 화면을 연다. 세 화면이 데이터를 보여 준다.
- [ ] 성능: 영향 없음. 측정하지 않는다.

## PR 3. `auth-boundary`

공개된 키는 인증이 아니다. 조회는 공개로 두고 키를 없앤다. 쓰기 API는 PR 2에서 사라졌으므로 키가 지킬 대상도 없다.

- [ ] 선행: 2
- [ ] 파일: `config/security/*`, `application.properties`, `application-docker.properties`, `docker-compose.prod.yml`, `.github/workflows/ci-cd.yml`, `.env.example`
- [ ] 변경 1: `ApiKeyAuthenticationFilter`와 `SecurityProperties`의 키 설정을 지운다. `GET /api/lost-items/**`와 `GET /api/found-items/**`를 `permitAll`로 둔다. 인가 규칙은 "명시한 공개 경로 외에는 JWT 필요"로 정리한다.
- [ ] 변경 2: `JwtAuthenticationFilter`가 `users.token_version`을 조회해 `ver` 클레임과 비교한다. 다르거나 사용자가 없으면 인증을 세팅하지 않는다.
- [ ] 변경 3: `/actuator/**` 전체 공개를 `/actuator/health`만 공개로 줄인다. `prometheus`와 `metrics`는 컨테이너 내부에서만 접근한다.
- [ ] 변경 4: `AuthRateLimitFilter`가 `X-Forwarded-For`를 직접 읽지 않는다. `server.forward-headers-strategy=native`와 `getRemoteAddr()`를 쓴다. 만료된 윈도우를 주기적으로 지운다. `POST /api/auth/signup`은 시간당 5회, 공개 조회는 분당 120회로 제한한다.
- [ ] 변경(PR 2에서 발견): `GlobalExceptionHandler`의 `Exception` 처리기가 없는 경로(404)와 허용되지 않는 메서드(405)를 500으로 바꾼다. 두 예외를 원래 상태 코드로 돌려준다.
- [ ] 변경(PR 2에서 발견): `permitAll`의 `/v3/api-docs/**`가 실제 문서 경로 `/api-docs`와 다르다. 운영에서 API 문서를 공개할지 정하고 경로를 맞춘다.
- [ ] 결과: 키 없이 조회가 되고, 로그아웃한 토큰은 즉시 401이 된다.
- [ ] 단위: 로그아웃, 비밀번호 변경, 탈퇴 각각의 뒤에 기존 액세스 토큰으로 `GET /api/auth/me`를 부르면 401이다. 헤더 없는 `GET /api/found-items`는 200이다. `GET /actuator/prometheus`는 401이다.
- [ ] 실물: 운영과 같은 프록시 뒤에서 `X-Forwarded-For`를 바꿔 가며 로그인을 11번 시도한다. 11번째가 429다.
- [ ] 성능: `GET /api/auth/me`의 p95를 전후로 잰다. 1,000회 요청 기준이다. DB 조회 1회가 늘어난다. p95가 5ms 넘게 늘면 `token_version`을 30초 캐시한다.

프론트는 `X-API-KEY`를 계속 보내도 동작한다. 배포 순서를 맞출 필요가 없다. 프론트의 `VITE_API_SECURITY_KEY` 제거는 이후 별도로 한다.

## PR 4. `privacy`

- [ ] 선행: 1
- [ ] 파일: `application/profile/*`, `presentation/profile/*`, `domain/profile/*`, `application/auth/AuthApplicationService.java`, `application/community/*`, `domain/community/*`, `infrastructure/storage/*`, 새 마이그레이션
- [ ] 변경 1: 공개 프로필 응답은 `id`, `nickname`, `avatarUrl`만 가진다. `email`, `keywords`, `state`, `city`는 `GET /api/auth/me`에서만 나온다.
- [ ] 변경 2: 닉네임 중복 확인은 `GET /api/profiles/nickname-available?nickname=`이 `{available: boolean}`을 돌려준다.
- [ ] 변경 3: `profiles.nickname`에 유니크 인덱스를 건다. 마이그레이션이 기존 중복에 접미사를 붙여 정리한다. 가입과 프로필 수정이 중복이면 409를 준다.
- [ ] 변경 4: 게시글과 댓글의 작성자 닉네임을 요청 본문이 아니라 서버의 프로필에서 읽는다.
- [ ] 변경 5: `profiles.email` 컬럼을 지운다. 이메일의 출처는 `users.email` 하나다.
- [ ] 변경 6: 탈퇴가 북마크, 알림, 좋아요, 재설정 토큰, 업로드 폴더를 지운다. 게시글과 댓글은 `author_id`를 비우고 닉네임을 "탈퇴한 사용자"로 바꾼다.
- [ ] 결과: 비로그인 상태의 프로필 조회 응답에 `email` 키가 없다.
- [ ] 단위: 위 6개 변경마다 테스트 1개 이상을 둔다. 탈퇴 테스트는 7개 테이블의 잔여 행 수를 센다.
- [ ] 실물: 계정 둘을 만든다. A가 글, 댓글, 좋아요, 북마크, 아바타를 만든 뒤 탈퇴한다. B의 화면에서 글은 "탈퇴한 사용자"로 보인다. DB에 A의 `user_id` 행이 0건이다.
- [ ] 성능: 영향 없음. 측정하지 않는다.

이 PR은 프론트 계약을 바꾼다. 프론트 PR과 같은 날 배포한다. 탈퇴한 사용자의 글은 지우지 않고 익명화한다(운영자 결정, 2026-12-12).

## PR 5. `sync-complete`

수집의 단위를 "실행"에서 "날짜"로 바꾼다. 날짜마다 `totalCount`를 다 받을 때까지 페이지를 넘긴다.

데이터 형태는 다음과 같다.

```
sync_day(source, kind, ymd, total_count, fetched, status, finished_at)   PK (source, kind, ymd)
found_items.source, lost_items.source   출처 키. 기존 행은 'police'다.
found_items.first_seen_at       처음 저장된 시각. upsert 갱신 때 바뀌지 않는다.
found_items.alert_processed_at  알림 생성이 끝난 시각. NULL이면 미처리다.
```

출처는 처음부터 데이터의 한 축이다. 물품 ID는 문자열 하나를 유지한다. 경찰청 ID는 그대로 두고, 이후 출처는 `<source>:<원본 ID>`로 만든다. 북마크와 알림이 ID 문자열 하나로 물품을 가리키므로 두 테이블을 고치지 않아도 된다.

수집기는 출처마다 하나의 구현이다. 형태는 `fetchDay(kind, ymd, page) → (정규화된 물품 목록, totalCount)`다. 날짜 반복, 재시도, `sync_day` 기록, upsert는 공통 코드가 한다. 출처를 더하는 일은 구현 하나와 설정 한 줄이다.

- [ ] 선행: 2
- [ ] 파일: `infrastructure/police/client/*`, `application/collection/*`, `config/SchedulingConfig.java`, `infrastructure/persistence/founditem/*`, `infrastructure/persistence/lostitem/*`, `health/PoliceApiHealthIndicator.java`, 새 마이그레이션
- [ ] 먼저 할 일: 실제 서비스 키로 최근 7일의 날짜별 `totalCount`를 출력하는 스크립트를 돌린다. 이 숫자가 수집 주기와 호출 수를 정한다.
- [ ] 변경 1: `PoliceApiClient`의 분실물과 습득물 메서드를 응답 타입만 다른 하나의 메서드로 합친다. URL 로그에서 `serviceKey`를 가린다. 원본 응답 본문은 DEBUG로 내린다.
- [ ] 변경 2: 하루치 수집은 `page * 100 >= totalCount`가 될 때까지 돈다. 페이지마다 커밋한다. 안전 상한은 300페이지다. 끝나면 `sync_day`에 기록한다. 실패한 날짜는 `failed`로 남고 다음 실행이 다시 받는다.
- [ ] 변경 3: 주기는 오늘과 어제를 하루 4번, 최근 7일 전체를 새벽 1번이다. 스크립트 결과로 일일 호출 수를 계산해 할당량 안에 들도록 조정한다.
- [ ] 변경 4: 마이그레이션이 기존 행의 `alert_processed_at`을 현재 시각으로 채운다. 채우지 않으면 PR 6이 과거 16만 건에 알림을 만든다.
- [ ] 변경 5: 마지막 성공 수집이 24시간보다 오래되면 헬스가 `DOWN`이다.
- [ ] 결과: `sync_day`에서 `fetched = total_count`인 행이 날짜마다 생긴다.
- [ ] 단위: 가짜 클라이언트가 2,350건을 24페이지로 준다. 저장이 2,350건이다. 7페이지에서 실패시키면 `failed`가 남고, 재실행 뒤 2,350건이다. 같은 날을 두 번 수집해도 `first_seen_at`이 같다.
- [ ] 실물: 운영 키로 어제 하루를 수집한다. `sync_day.fetched`가 경찰청 응답의 `totalCount`와 같다. 로그 전체에서 서비스 키 문자열을 찾으면 0건이다.
- [ ] 성능: 하루치 수집의 API 호출 수와 소요 시간을 기록한다. 현재 기준은 실행당 최대 20회 호출이다. 일일 총 호출이 할당량의 80%를 넘으면 실패다.

## PR 6. `alert-reliable`

알림 대상을 메모리 목록이 아니라 `alert_processed_at IS NULL`인 행으로 정한다. 프로세스가 중간에 죽어도 다음 실행이 이어서 처리한다.

- [ ] 선행: 5
- [ ] 파일: `application/notification/*`, `config/SchedulingConfig.java`, `infrastructure/persistence/founditem/*`, `application/profile/*`
- [ ] 변경 1: 알림 생성은 미처리 습득물을 500건씩 읽는다. 알림 저장과 `alert_processed_at` 기록을 한 트랜잭션으로 묶는다. V9의 유니크 인덱스가 중복을 막는다.
- [ ] 변경 2: 수집이 끝날 때마다 알림 생성을 부른다. 수집이 실패해도 부른다.
- [ ] 변경 3: 키워드는 사용자당 10개, 각 2자 이상 20자 이하로 제한한다. 한 글자 키워드는 거의 모든 습득물과 맞는다.
- [ ] 결과: 알림 생성 로그가 "처리 N건, 알림 M건, 남은 미처리 0건"을 남긴다.
- [ ] 단위: 저장 직후 예외를 던져 롤백시킨다. 재실행 뒤 알림 수가 정확히 1건이다. 같은 실행을 두 번 돌려도 알림 수가 같다.
- [ ] 실물: 테스트 계정에 키워드 "지갑"을 건다. 수집을 한 번 돌린다. 알림 목록의 각 항목이 "지갑"을 포함한 실제 습득물을 가리킨다.
- [ ] 성능: 사용자 1만 명, 키워드 3개씩, 신규 습득물 3,000건으로 생성 시간을 잰다. 60초를 넘으면 매칭을 SQL 조인으로 옮긴다.

## PR 7. `search`

사용자는 "검정 지갑, 서울, 지난주"처럼 조건을 겹쳐 찾는다. 지금은 조건 하나씩만 된다.

- [ ] 선행: 2
- [ ] 파일: `presentation/founditem/*`, `presentation/lostitem/*`, `application/founditem/*`, `application/lostitem/*`, `infrastructure/persistence/founditem/*`, `infrastructure/persistence/lostitem/*`, `domain/founditem/*`, `domain/lostitem/*`, 새 마이그레이션
- [ ] 변경 1: `GET /api/found-items/search`가 `keyword`, `category`, `place`, `from`, `to`, `source`를 받는다. 응답의 각 항목에 `source`가 들어간다. 전부 선택이다. 정렬은 날짜 내림차순이다. 분실물도 같다. 기존 `keyword` 호출은 그대로 동작한다.
- [ ] 변경 2: `fd_ymd`와 `lst_ymd`를 `VARCHAR(10)`에서 `DATE`로 바꾼다.
- [ ] 변경 3: `pg_trgm` 확장을 켜고 물품명, 내용, 장소에 GIN 인덱스를 건다. 분류는 앞부분 일치로 찾는다.
- [ ] 결과: `keyword=지갑&place=서울&from=2025-09-01` 응답의 모든 항목이 세 조건을 만족한다.
- [ ] 단위: 조건 조합 6가지의 결과 집합을 검증한다. 빈 조건은 전체 목록과 같다.
- [ ] 실물: 프론트 검색 화면에서 "지갑"을 검색한다. 결과가 이전과 같은 형식으로 나온다.
- [ ] 성능: 덤프 16만 건을 넣고 `keyword=지갑`의 p95를 먼저 잰다. 200회 요청 기준이다. 변경 뒤 p95가 200ms를 넘으면 실패다. `EXPLAIN ANALYZE`에 `Bitmap Index Scan`이 보여야 한다.

## PR 8. `item-detail`

- [ ] 선행: 5
- [ ] 파일: `infrastructure/police/*`, `application/founditem/*`, `application/lostitem/*`, `domain/founditem/*`, `domain/lostitem/*`, 새 마이그레이션
- [ ] 먼저 할 일: 경찰청 상세 조회 API를 실제 키로 한 번 호출한다. 응답 필드와 할당량 차감 방식을 확인한다.
- [ ] 변경: 상세 조회가 처음 요청될 때 그 물품 출처의 상세 API를 부른다. 상세 API가 없는 출처는 목록에서 받은 필드만 준다. `tel`, 보관 기관, 습득 장소를 DB에 저장하고 응답에 넣는다. 이후 요청은 DB에서 읽는다. 상세 API가 실패하면 해당 필드만 비워 200을 준다.
- [ ] 결과: 프론트 상세 화면의 연락처 칸에 전화번호가 보인다.
- [ ] 단위: 첫 요청은 외부 호출 1회, 둘째 요청은 0회다. 외부 호출이 실패해도 200이다.
- [ ] 실물: 운영 데이터의 습득물 10건을 상세로 연다. 전화번호가 채워진 비율을 기록한다.
- [ ] 성능: 첫 상세 요청의 p95를 잰다. 외부 호출 타임아웃은 3초다. 일일 상세 호출 수가 할당량의 20%를 넘으면 수집 단계에서 미리 받는 방식으로 바꾼다.

## PR 9. `email`

알림은 앱을 열지 않은 사용자에게 닿아야 쓸모가 있다. 웹 푸시보다 구현이 작은 이메일을 먼저 한다.

- [ ] 선행: 4, 6
- [ ] 파일: `application/auth/*`, `domain/auth/*`, `domain/user/*`, `infrastructure/mail/*`, `application/notification/*`, `application/profile/*`, 새 마이그레이션
- [x] 운영자 결정: Google SMTP(`smtp.gmail.com:587`)로 보낸다(2026-12-12).
- [ ] 운영자 작업: 발송 전용 Google 계정을 만들고 2단계 인증을 켠 뒤 앱 비밀번호를 발급해 서버 `.env`에 넣는다. 저장소에는 넣지 않는다.
- [ ] 제약: Gmail은 계정당 하루 발송 수에 한도가 있다(개인 계정 약 500통, Workspace 약 2,000통으로 알고 있다. 구현 전에 Google 문서로 확인한다). 앱이 일일 발송 수를 세어 한도의 80%에서 멈추고 나머지는 다음 날로 넘긴다. 비밀번호 재설정과 인증 메일이 알림 메일보다 먼저 나간다.
- [ ] 전환 기준: 수신 설정을 켠 사용자가 일일 한도의 절반을 넘으면 전용 발송 서비스로 옮긴다. `JavaMailSender` 설정만 바꾸면 되게 둔다.
- [ ] 변경 1: `users.email_verified_at`을 추가한다. 가입 시 인증 메일을 보낸다. `password_reset_tokens`에 `purpose` 컬럼을 더해 같은 토큰 구조를 쓴다. 미인증 사용자는 로그인은 되고 메일은 받지 않는다.
- [ ] 변경 2: `profiles.email_alerts_enabled`를 추가한다. 기본값은 꺼짐이다. 사용자가 직접 켠다.
- [ ] 변경 3: 알림 생성 뒤 사용자별로 메일 1통을 보낸다. 새 매칭을 최대 10건 담는다. 하루 최대 2통이다. 메일마다 로그인 없이 동작하는 수신 거부 링크를 넣는다.
- [ ] 변경 4: 메일 발송 실패는 알림 생성을 되돌리지 않는다. 발송 여부는 `notification.emailed_at`에 남긴다.
- [ ] 결과: 키워드를 걸고 수신을 켠 계정의 메일함에 매칭 메일이 온다.
- [ ] 단위: 미인증, 수신 꺼짐, 수신 거부 각각에서 발송 0통이다. 하루 3번째 메일은 보내지 않는다.
- [ ] 실물: 실제 메일 주소로 가입, 인증, 키워드 등록, 수신 켜기를 한다. 수집 뒤 메일이 도착한다. 수신 거부 링크를 누른 뒤 다음 수집에서 메일이 오지 않는다.
- [ ] 성능: 수신자 1,000명 기준 발송 소요 시간을 잰다. 수집 스레드를 5분 넘게 잡으면 발송을 별도 스레드로 옮긴다.

## PR 10. `moderation`

- [ ] 선행: 4
- [ ] 파일: `domain/user/*`, `config/security/*`, `presentation/community/*`, `application/community/*`, `infrastructure/storage/*`, 새 패키지 `report`, 새 마이그레이션
- [ ] 운영자 결정: 신고 처리 기준과 관리자 계정을 정한다.
- [ ] 변경 1: `users.role`을 추가한다. 값은 `USER`와 `ADMIN`이다. JWT 필터가 PR 3에서 읽는 사용자 행에서 역할을 함께 읽는다.
- [ ] 변경 2: `POST /api/community/{postId}/reports`와 댓글 신고를 추가한다. 사용자당 대상당 1건이다.
- [ ] 변경 3: 관리자는 신고 목록을 보고 글과 댓글을 지운다.
- [x] 변경 4: 업로드는 내용을 실제로 풀어 사진인지 확인하고, 다시 인코딩해 촬영 위치 같은 메타데이터를 지운다. 글을 지우거나 사진을 빼면 사진 파일도 지운다.
- [ ] 변경 5: 업로드를 사용자당 하루 30개로 제한한다.
- [ ] 결과: 일반 계정의 관리자 경로 호출은 403이다.
- [ ] 단위: 권한 4가지 조합, 중복 신고, 확장자만 바꾼 텍스트 파일 업로드 거부를 검증한다.
- [ ] 실물: 계정 B가 A의 글을 신고한다. 관리자 계정이 목록에서 그 글을 지운다. B의 화면에서 글이 사라진다.
- [ ] 성능: 영향 없음. 측정하지 않는다.

## PR 11. `ops`

- [ ] 선행 없음
- [ ] 파일: `docker-compose.prod.yml`, `Dockerfile`, `.github/workflows/ci-cd.yml`, `README.md`, `docs/DEPLOYMENT.md`
- [x] 운영자 결정: 서버 밖 백업은 Oracle Object Storage 무료 구간에 둔다(2026-12-12, 잠정).
- [ ] 운영자 작업: 버킷을 만들고 쓰기 전용 자격 증명을 발급해 서버에 넣는다.
- [ ] 변경 1: 매일 `pg_dump`와 업로드 볼륨 압축본을 서버 밖 저장소에 올린다. 14일치를 보관한다.
- [ ] 변경 2: 컨테이너 로그에 `max-size`와 `max-file`을 건다.
- [ ] 변경 3: 런타임 이미지에 `curl`을 넣고 compose 헬스체크를 다시 켠다.
- [ ] 변경 4: 외부 가동 감시가 `/actuator/health`를 5분마다 확인한다. PR 5의 수집 지연이 `DOWN`으로 드러난다.
- [ ] 변경 5: README를 현재 기능과 인증 구조에 맞게 고친다.
- [ ] 결과: 백업 저장소에 날짜별 파일이 쌓인다.
- [ ] 단위: 해당 없음.
- [ ] 실물: 최신 백업을 빈 PostgreSQL에 복원한다. `users`, `found_items`, `community`의 행 수가 운영과 같다. 앱 컨테이너를 멈추면 10분 안에 감시 알림이 온다.
- [ ] 성능: 백업 소요 시간과 파일 크기를 기록한다. 백업 중 `GET /api/found-items`의 p95가 평소의 2배를 넘으면 실행 시각을 옮긴다.

## PR 12. `source-portal`

경찰청 포털기관 습득물 API는 지하철, 공항, 쇼핑몰, 놀이공원 같은 기관이 LOST112에 올린 습득물을 준다. 지금 수집하는 API는 경찰관서 접수분이다. 같은 `apis.data.go.kr/1320000` 아래의 `LosPtfundInfoInqireService`이고 응답은 XML이다. 가장 적은 작업으로 범위가 가장 크게 늘어나는 출처다.

- [ ] 선행: 5
- [ ] 파일: `infrastructure/police/*`, `application/collection/*`, 설정 파일
- [ ] 운영자 작업: 공공데이터포털에서 이 API의 활용 신청을 한다. 기존 서비스 키에 권한이 붙는다.
- [ ] 먼저 할 일: 실제 키로 어제 하루를 조회한다. 오퍼레이션 이름과 응답 필드, 날짜별 `totalCount`를 확인한다. 같은 날 경찰관서 API 결과와 ID가 겹치는 건수를 센다.
- [ ] 변경 1: PR 5의 수집기 형태로 `police-portal` 출처를 구현한다. `found_items`에 저장한다.
- [ ] 변경 2: 겹치는 건수가 0이 아니면 `police` 쪽 행을 남기고 포털 쪽을 건너뛴다.
- [ ] 결과: `SELECT source, count(*) FROM found_items GROUP BY source`에 두 출처가 나온다.
- [ ] 단위: 가짜 클라이언트로 두 출처를 수집한다. 같은 원본 ID가 두 출처에 있어도 행이 섞이지 않는다.
- [ ] 실물: 어제 하루의 `sync_day.fetched`가 포털기관 API의 `totalCount`와 같다. 지하철 습득물 한 건을 프론트 검색에서 찾는다.
- [ ] 성능: 출처가 둘일 때 하루 총 호출 수와 수집 소요 시간을 기록한다. 할당량의 80%를 넘으면 실패다.

## PR 13. `sources-more`

"받을 수 있는 모든 데이터"는 목록이 정해진 일이 아니다. 출처마다 따로 판단한다. 먼저 조사표를 만들고, 기준을 통과한 출처만 하나씩 PR로 더한다.

출처를 받는 기준은 네 가지다.

- 공식 오픈 API가 있다. 웹 화면을 긁어 오는 수집은 하지 않는다. 이용 약관 위반 위험이 있고 화면이 바뀌면 조용히 깨진다.
- 하루 한 번 이상 갱신된다. 연간 갱신 파일은 검색 결과에 이미 주인을 찾은 물건만 늘린다.
- 이용 조건이 재배포를 허용한다. 출처 표시 문구를 기록한다.
- LOST112 포털기관 데이터와 겹치지 않거나, 겹치는 건을 원본 ID로 가려낼 수 있다.

- [ ] 선행: 12
- [ ] 먼저 할 일: `docs/SOURCES.md`에 조사표를 만든다. 열은 기관, API 주소, 갱신 주기, 이용 조건, LOST112 중복 여부, 판정이다. 공공데이터포털과 서울 열린데이터광장에서 "유실물", "분실물", "습득물"로 찾는다.
- [x] 조사 결과(2026-12-12, `docs/SOURCES.md`): 수집 권장은 서울시 대중교통 습득물 API(`lostArticleInfo`, 버스와 택시)와 한국산업인력공단 시험장 분실물 API다. 대구교통공사, 대전교통공사(15158791), 올림픽공원 API는 포털기관 데이터와 겹칠 가능성이 높아 PR 12 뒤에 건수를 비교해 판정한다. 파일 데이터는 모두 갱신 주기 미달로 제외했다. 인천공항, 코레일, SR, 서울교통공사, 부산교통공사는 자체 API가 없고 경찰민원24(구 LOST112)에 등록한다고 안내한다.
- [ ] 변경: 통과한 출처마다 PR 하나다. 수집기 구현 하나, 설정 한 줄, 조사표의 판정 갱신이다.
- [ ] 결과: 조사표의 "수집 중" 행 수와 `found_items`의 `source` 종류 수가 같다.
- [ ] 단위: 출처마다 응답 표본 파일로 정규화 결과를 검증한다.
- [ ] 실물: 출처마다 어제 하루의 `fetched`가 그 API의 전체 건수와 같다.
- [ ] 성능: 출처를 더할 때마다 전체 수집 소요 시간을 기록한다. 한 출처의 실패가 다른 출처의 수집을 막지 않는다.

## PR 14. `user-reports`

사용자가 "잃어버렸어요"와 "주웠어요" 글을 올린다. 이 글은 커뮤니티 게시글이면서 통합 검색과 키워드 알림의 대상이다.

데이터 형태는 다음과 같다.

```
community.kind          'free' | 'lost' | 'found'. 기존 글은 'free'다.
community.item_name, category, place, occurred_on, resolved_at   kind가 'lost'나 'found'일 때만 쓴다.
found_items / lost_items 행   source = 'user', id = 'user:<postId>'
```

검색과 알림의 대상은 물품 테이블 하나로 유지한다. 분실·습득 글을 쓰면 같은 트랜잭션에서 물품 행을 만든다. 글을 고치거나 지우면 그 행도 따라간다. 이렇게 하면 검색, 알림, 북마크, 상세가 사용자 글에 대해 추가 코드 없이 동작한다. 댓글과 사진은 게시글에 그대로 남는다.

- [ ] 선행: 4, 7, 10
- [ ] 파일: `presentation/community/*`, `application/community/*`, `domain/community/*`, `infrastructure/persistence/*`, 새 마이그레이션
- [ ] 운영자 결정: 글쓴이와 연락하는 방식을 정한다. 이 문서는 댓글만 쓰는 쪽을 택했다. 전화번호와 이메일을 글에 공개하는 칸은 만들지 않는다. 쪽지 기능은 이 PR에 없다.
- [ ] 변경 1: 게시글 작성과 수정이 `kind`와 물품 필드를 받는다. `lost`와 `found`는 물품명, 장소, 날짜가 필수다. 이메일 인증을 마친 계정만 쓸 수 있다(PR 9가 먼저 나간 경우).
- [ ] 변경 2: 작성, 수정, 삭제가 물품 행을 함께 바꾼다. 탈퇴로 익명화된 글의 물품 행은 지운다.
- [ ] 변경 3: 글쓴이가 "찾았어요"를 누르면 `resolved_at`이 찍히고 물품 행이 검색에서 빠진다. 90일이 지난 미해결 글도 검색에서 빠진다.
- [ ] 변경 4: 사용자 `found` 글도 키워드 알림을 만든다. 알림은 게시글로 연결된다. 자기 글에는 알림을 만들지 않는다.
- [ ] 변경 5: 사용자당 하루 분실·습득 글 5개로 제한한다.
- [ ] 결과: 검색 결과에 경찰청, 포털기관, 사용자 글이 출처 표시와 함께 섞여 나온다.
- [ ] 단위: 글 작성 뒤 검색에 나온다. 삭제, 해결, 90일 경과 뒤 검색에서 빠진다. 글 저장이 실패하면 물품 행도 없다.
- [ ] 실물: 계정 A가 키워드 "에어팟"을 건다. 계정 B가 "에어팟 주웠어요" 글을 올린다. A에게 알림이 오고 누르면 B의 글이 열린다. A가 댓글을 단다.
- [ ] 성능: 사용자 글 1만 건을 더한 상태에서 PR 7의 검색 p95 기준을 다시 잰다.

## 증명되지 않은 것

- 일일 호출 한도는 공공데이터포털 영문 상세 페이지 기준으로 개발계정이 습득물 100,000, 분실물 100,000, 포털기관 10,000이다. 실제 계정의 값은 마이페이지에서 확인한다. 이전에 적었던 1,000,000은 검색 요약의 오류였다.
- 포털기관 습득물 API의 오퍼레이션 이름, 응답 필드, 경찰관서 API와의 중복 여부를 호출로 확인하지 않았다.
- LOST112에 연동되지 않은 기관이 얼마나 되는지 모른다. PR 13의 조사표가 답한다.
- 실제 하루 습득물 발생량을 모른다. 덤프는 상한에 잘린 값이다.
- `START_YMD`와 `END_YMD`는 명세상 습득물과 포털기관이 습득일자, 분실물이 등록날짜다. 실제 동작은 호출로 확인하지 않았다. 습득일 기준이면 늦게 등록된 물건을 놓치므로 PR 5의 재수집 범위(최근 7일)가 충분한지 첫 호출에서 확인한다.
- LOST112가 경찰민원24로 통합된 뒤에도 `apis.data.go.kr/1320000` API가 같은 데이터를 주는지 호출로 확인하지 않았다.
- 경찰청 상세 조회 API의 필드와 존재 여부를 호출로 확인하지 않았다.
- `findit-api.devyoung.dev` 앞의 프록시 종류와 `X-Forwarded-For` 처리 방식을 모른다.
- 프론트가 PR 2에서 지우는 조회 경로를 쓰지 않는다는 판단은 `find-it` 저장소의 `c295794` 커밋을 검색한 결과다.

## 이 계획에 없는 것

- 사용자 간 쪽지와 분실 글·습득 글의 자동 짝짓기. 댓글과 키워드 알림으로 시작한다.
- 공식 API가 없는 사이트의 화면 수집.
- 웹 푸시. 이메일 알림의 사용량을 본 뒤 정한다.
- 토큰을 `localStorage`에서 `httpOnly` 쿠키로 옮기는 일. 프론트 구조 변경이 크다.
- 프론트 번들에 든 `VITE_CONSUMERSECRET`. 프론트 저장소에서 다룬다.
- 개인정보 처리방침, 이용약관, 공공데이터 출처 표시. 코드가 아니라 문서와 화면의 일이고 공개 전에 필요하다.
- 서버 다중화. 단일 서버를 유지한다.
