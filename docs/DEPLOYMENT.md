# Docker & AWS EC2 배포 가이드

## 개요
- 애플리케이션은 Spring Boot 3.x / JDK 21 환경에서 동작합니다.
- Docker 이미지는 `Dockerfile`을 사용해 빌드하며, 컨테이너 실행 시 `.env` 파일 또는 환경 변수를 통해 설정값을 주입합니다.
- 비밀 정보가 든 `.env`는 Git에 커밋하지 마세요.

## 1. 로컬 .env 구성
1. `.env.example`을 복사해 `.env`를 생성합니다.
   ```bash
   cp .env.example .env
   ```
2. 데이터베이스 접속 정보, `API_SECURITY_KEY` 등 민감한 값을 실제 값으로 수정합니다.

수집 출처의 키는 모두 선택입니다. 비우면 그 키를 쓰는 출처만 꺼지고 앱은 정상 기동합니다. 운영에서는 같은 이름의 GitHub Actions 시크릿으로 넣습니다.

| 환경 변수 | 쓰는 출처 | 발급처 |
| --- | --- | --- |
| `POLICE_API_SERVICE_KEY` | `police`, `police-portal`, `daejeon-metro` | 공공데이터포털(data.go.kr) 계정 키 |
| `GG_OPENAPI_KEY` | `police-gg`(경찰청 습득물·분실물의 경기도 분량) | 경기데이터드림(data.gg.go.kr) 인증키 |

구글·카카오 로그인 키도 선택입니다. 비우면 그 제공자만 꺼지고(`GET /api/auth/oauth/providers`에서 빠지고 프론트의 버튼이 사라진다) 앱은 정상 기동합니다. 운영에서는 같은 이름의 GitHub Actions 시크릿으로 넣습니다.

| 환경 변수 | 켜지는 조건 | 발급처 |
| --- | --- | --- |
| `GOOGLE_OAUTH_CLIENT_ID`, `GOOGLE_OAUTH_CLIENT_SECRET` | 둘 다 있어야 구글이 켜진다 | Google Cloud 콘솔 > API 및 서비스 > 사용자 인증 정보 > OAuth 클라이언트 ID(웹 애플리케이션) |
| `KAKAO_REST_API_KEY` | 있으면 카카오가 켜진다 | 카카오 개발자 콘솔 > 내 애플리케이션 > 앱 키 > REST API 키 |
| `KAKAO_CLIENT_SECRET` | 콘솔에서 Client Secret 을 켰을 때만 넣는다 | 카카오 개발자 콘솔 > 카카오 로그인 > 보안 |

제공자 콘솔에는 프론트 출처(`FRONTEND_BASE_URL`의 각 주소)마다 콜백 주소를 등록합니다. 서버는 이 모양의 주소만 받습니다.

- 구글: `https://<프론트 출처>/auth/callback/google` 를 "승인된 리디렉션 URI"에 등록한다. OAuth 동의 화면의 범위는 `openid`, `email` 이면 된다.
- 카카오: `https://<프론트 출처>/auth/callback/kakao` 를 카카오 로그인 Redirect URI 에 등록하고, 카카오 로그인을 활성화한다. 동의 항목에서 "카카오계정(이메일)"을 켜면 같은 이메일의 기존 계정에 연결된다. 켜지 않거나 사용자가 거절하면 이메일 없는 계정으로 가입된다.
- 로컬 개발은 `http://localhost:5173/auth/callback/{google|kakao}` 도 등록한다.

게시판 관리자도 선택입니다. 비우면 관리자가 없고, 신고가 쌓인 글은 숨겨진 채로 남습니다.

| 환경 변수 | 설정 키 | 기본값 |
| --- | --- | --- |
| `ADMIN_EMAILS` | `moderation.admin-emails`(쉼표 구분, 대소문자 무시) | 빈 값 |
| 없음(속성으로만 바꾼다) | `moderation.auto-hide-reports`(숨기는 데 필요한 신고 수) | `3` |

운영에서는 `ADMIN_EMAILS`를 GitHub Actions 시크릿으로 넣습니다. 이 이메일로 가입했다고 바로 관리자가 되지는 않습니다. 가입할 때 이메일 소유를 확인하지 않아, 남이 먼저 그 이메일로 가입할 수 있기 때문입니다. 다음 중 하나를 마친 계정만 관리자입니다.

- 그 이메일을 검증해 주는 구글이나 카카오 계정으로 로그인한다. 같은 이메일의 계정이 이미 있으면 연결되면서 기존 비밀번호가 지워진다. 비밀번호 로그인도 쓰려면 비밀번호 재설정으로 다시 만든다.
- 비밀번호 재설정 메일의 링크로 비밀번호를 정한다. SMTP 설정이 있어야 한다. 운영에서는 GitHub Actions 시크릿 `SMTP_HOST`, `SMTP_PORT`, `SMTP_USERNAME`, `SMTP_PASSWORD`, `MAIL_FROM`을 넣으면 배포 때 호스트의 `.env`로 전달된다. 넣지 않으면 메일 발송만 실패한다.

관리자인지는 `GET /api/auth/me`의 `admin`으로 확인합니다.

검색엔진이 받는 페이지(`/place/{보관 장소}`, `/category/{분류}`, `/sitemap.xml`)는 이 서버가 만듭니다. 프론트 도메인의 웹 서버가 이 세 경로를 같은 경로 그대로 이 서버로 넘겨야 합니다. 설정은 기본값이 운영 주소라서 주소가 바뀔 때만 넣습니다.

| 환경 변수 | 설정 키 | 기본값 |
| --- | --- | --- |
| `SEO_SITE_URL` | `seo.site-url`(canonical 과 sitemap 주소의 바탕, 끝에 슬래시 없음) | `https://findit.devyoung.dev` |
| `SEO_SHELL_URL` | `seo.shell-url`(내용을 채워 넣을 프론트의 index.html) | `https://findit.devyoung.dev/index.html` |

Spring Boot는 `application.properties`의 `spring.config.import=optional:file:.env[.properties]` 설정을 통해 `.env` 파일을 자동으로 읽습니다.

> **참고**: 애플리케이션은 Flyway로 스키마를 관리합니다. 컨테이너가 처음 기동되면 `db/migration`에 있는 SQL이 자동으로 실행되어 테이블과 인덱스를 생성합니다.

## 2. Docker 이미지 빌드
1. 애플리케이션 JAR 빌드
   ```bash
   ./gradlew bootJar
   ```
2. Docker 이미지 생성
   ```bash
   docker build -t findit-server:latest .
   ```

## 3. Docker 컨테이너 실행 (EC2 포함)
### 3-1. .env 파일 사용
```bash
docker run -d \
  --name findit-server \
  --env-file .env \
  -p 8080:8080 \
  findit-server:latest
```

## 4. PostgreSQL 구성
- AWS RDS 또는 EC2 내 Docker 컨테이너로 PostgreSQL을 운영할 수 있습니다.
- Docker Compose를 사용하는 경우 다음과 같이 구성합니다.
  ```yaml
  services:
    db:
      image: postgres:15-alpine
      env_file:
        - .env
      environment:
        POSTGRES_DB: ${POSTGRES_DB}
        POSTGRES_USER: ${POSTGRES_USER}
        POSTGRES_PASSWORD: ${POSTGRES_PASSWORD}
      volumes:
        - postgres-data:/var/lib/postgresql/data

    app:
      image: findit-server:latest
      env_file:
        - .env
      environment:
        SPRING_DATASOURCE_URL: jdbc:postgresql://db:5432/${POSTGRES_DB}
        SPRING_DATASOURCE_USERNAME: ${POSTGRES_USER}
        SPRING_DATASOURCE_PASSWORD: ${POSTGRES_PASSWORD}
      ports:
        - "8080:8080"
      depends_on:
        - db

  volumes:
    postgres-data:
  ```

## 5. 모니터링 및 헬스 체크 / 인증 적용
- `Actuator` 엔드포인트(`/actuator/health`)를 통해 애플리케이션 상태를 확인할 수 있습니다. 해당 엔드포인트는 인증 없이 접근 가능합니다.
- 일반 API 호출 시 `X-API-KEY` 헤더에 `API_SECURITY_KEY` 값을 넣어야 하며, 올바르지 않을 경우 401 응답을 반환합니다.
- Flyway가 자동으로 실행되므로 `spring.jpa.hibernate.ddl-auto=validate` 설정이 적용되어 있습니다. 수동으로 DDL을 실행할 필요가 없습니다.
- 경찰청 API 연동은 기본적으로 활성화되어 있으므로, Health Indicator에서 외부 API 상태를 확인할 수 있습니다. 장애가 발생하면 `POLICE_API_ENABLED=false`로 임시 비활성화할 수 있습니다.

## 6. 배포 체크리스트
- [ ] `.env` 또는 환경 변수를 최신 값으로 갱신했는가?
- [ ] `./gradlew bootJar`로 최신 JAR을 생성했는가?
- [ ] Docker 이미지 태그와 레지스트리(ECR 등)를 맞게 지정했는가?
- [ ] EC2 보안 그룹에서 8080 포트를 허용했는가?
- [ ] Actuator/기본 헬스 체크를 통해 정상 동작을 확인했는가?
- [ ] 기존 데이터베이스에 이미 테이블이 있다면, Flyway baseline을 한 번 수행(예: flyway CLI로 `baselineOnMigrate=true` 실행)했는가?

## 7. 프론트(`findit.devyoung.dev`) 호스팅
- 프론트는 이 서버의 Caddy가 `/var/www/findit/current`에서 정적 파일로 내보낸다. 빌드와 배포는 `find-it` 저장소의 `.github/workflows/deploy.yml`과 `deploy/`가 맡는다. 서버 준비와 Caddy 규칙은 그 저장소 README의 배포 절에 있다.
- 프론트 배포는 파일과 링크만 바꾼다. 이 저장소의 compose 파일과 `findit-app`·`findit-db` 컨테이너는 건드리지 않는다.
- 프론트 주소가 그대로라 `FRONTEND_BASE_URL`(CORS와 소셜 로그인 콜백 허용 출처), 구글·카카오 콘솔의 콜백 주소, 카카오 JavaScript SDK 도메인은 바꾸지 않는다.
