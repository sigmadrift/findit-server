# 🐳 Docker 실행 가이드

FindIt Server를 Docker Compose로 쉽게 실행하는 방법을 안내합니다.

## 📋 사전 요구사항

- Docker 20.10 이상
- Docker Compose 2.0 이상

## 🚀 빠른 시작

### 1. 환경 변수 설정

```bash
# .env.example을 복사하여 .env 파일 생성
cp .env.example .env

# .env 파일을 편집하여 필요한 값 설정
# 최소한 API_SECURITY_KEY는 변경하세요!
vi .env
```

### 2. 기본 실행 (애플리케이션 + 데이터베이스)

```bash
# 백그라운드에서 실행
docker-compose up -d

# 로그 확인
docker-compose logs -f

# 특정 서비스 로그만 확인
docker-compose logs -f app
```

### 3. 모니터링 포함 실행 (Prometheus + Grafana)

```bash
# monitoring 프로파일로 실행
docker-compose --profile monitoring up -d

# 모든 서비스 로그 확인
docker-compose --profile monitoring logs -f
```

## 🔗 접속 주소

서비스가 정상 실행되면 다음 주소로 접속할 수 있습니다:

| 서비스 | URL | 설명 |
|--------|-----|------|
| **API 서버** | http://localhost:8080 | FindIt Server REST API |
| **Swagger UI** | http://localhost:8080/swagger-ui.html | API 문서 및 테스트 |
| **Health Check** | http://localhost:8080/actuator/health | 서버 상태 확인 |
| **Prometheus** | http://localhost:9090 | 메트릭 수집 (monitoring 프로파일) |
| **Grafana** | http://localhost:3000 | 대시보드 (monitoring 프로파일) |
| **PostgreSQL** | localhost:5432 | 데이터베이스 |

## 📊 헬스체크 확인

```bash
# 서버 상태 확인
curl http://localhost:8080/actuator/health

# 데이터베이스 연결 확인
curl http://localhost:8080/actuator/health/db

# 외부 API 연결 확인
curl http://localhost:8080/actuator/health/policeApi
```

## 🛠 주요 명령어

### 서비스 관리

```bash
# 서비스 시작
docker-compose up -d

# 서비스 중지
docker-compose down

# 서비스 중지 + 볼륨 삭제 (데이터 초기화)
docker-compose down -v

# 서비스 재시작
docker-compose restart

# 특정 서비스만 재시작
docker-compose restart app

# 서비스 상태 확인
docker-compose ps
```

### 로그 확인

```bash
# 전체 로그 확인
docker-compose logs

# 실시간 로그 확인
docker-compose logs -f

# 특정 서비스 로그만 확인
docker-compose logs -f app

# 최근 100줄만 확인
docker-compose logs --tail=100 app
```

### 이미지 관리

```bash
# 이미지 다시 빌드
docker-compose build

# 빌드 캐시 없이 재빌드
docker-compose build --no-cache

# 이미지 빌드 + 실행
docker-compose up -d --build
```

### 데이터베이스 접속

```bash
# PostgreSQL 컨테이너에 접속
docker-compose exec db psql -U postgres -d findit

# SQL 쿼리 실행 예시
docker-compose exec db psql -U postgres -d findit -c "SELECT COUNT(*) FROM found_items;"
```

## 🔧 트러블슈팅

### 1. 포트 충돌 에러

**증상**: `Bind for 0.0.0.0:8080 failed: port is already allocated`

**해결**:
```bash
# 사용 중인 포트 확인
lsof -i :8080

# docker-compose.yml에서 포트 변경
# ports:
#   - "8081:8080"  # 외부:8081, 내부:8080
```

### 2. 데이터베이스 연결 실패

**증상**: `Connection refused` 또는 `FATAL: database "findit" does not exist`

**해결**:
```bash
# 볼륨 삭제 후 재시작
docker-compose down -v
docker-compose up -d

# 로그에서 DB 초기화 확인
docker-compose logs db | grep "database system is ready"
```

### 3. 애플리케이션 시작 실패

**증상**: 컨테이너가 계속 재시작됨

**해결**:
```bash
# 상세 로그 확인
docker-compose logs app

# .env 파일 확인
cat .env

# 환경 변수가 제대로 전달되는지 확인
docker-compose config
```

### 4. Flyway 마이그레이션 실패

**증상**: `FlywayException: Validate failed`

**해결**:
```bash
# 데이터베이스 초기화
docker-compose down -v
docker-compose up -d

# 또는 수동으로 테이블 삭제
docker-compose exec db psql -U postgres -d findit -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"
```

## 📦 프로덕션 배포

### 최적화된 이미지 빌드

```bash
# Multi-stage 빌드로 최적화된 이미지 생성
docker build -t findit-server:1.0.0 .

# 이미지 크기 확인
docker images findit-server
```

### 환경별 설정

```bash
# 프로덕션 프로파일로 실행
SPRING_PROFILES_ACTIVE=prod docker-compose up -d

# 또는 .env 파일에서
# SPRING_PROFILES_ACTIVE=prod
```

### 리소스 제한

`docker-compose.yml`에 추가:

```yaml
services:
  app:
    deploy:
      resources:
        limits:
          cpus: '2'
          memory: 2G
        reservations:
          cpus: '1'
          memory: 1G
```

## 📈 모니터링 설정

### Grafana 대시보드 구성

1. **Grafana 접속**: http://localhost:3000
2. **로그인**: admin / admin (첫 실행 시 비밀번호 변경 필요)
3. **데이터 소스 추가**:
   - Configuration → Data Sources
   - Prometheus 선택
   - URL: `http://prometheus:9090`
   - Save & Test
4. **대시보드 Import**:
   - Dashboards → Import
   - Spring Boot 대시보드 ID 입력: `11378`

### Prometheus 쿼리 예시

```promql
# API 응답 시간 (95 percentile)
histogram_quantile(0.95, rate(http_server_requests_seconds_bucket[5m]))

# 초당 요청 수
rate(http_server_requests_seconds_count[1m])

# 에러율
rate(http_server_requests_seconds_count{status=~"5.."}[5m])
```

## 🔐 보안 권장사항

### 1. API Key 변경

```bash
# .env 파일에서 강력한 키 설정
API_SECURITY_KEY=$(openssl rand -base64 32)
echo "API_SECURITY_KEY=$API_SECURITY_KEY" >> .env
```

### 2. 데이터베이스 비밀번호 변경

```bash
# .env 파일에서
DB_PASSWORD=$(openssl rand -base64 32)
```

### 3. 외부 노출 최소화

프로덕션에서는 Prometheus, Grafana 포트를 외부에 노출하지 마세요:

```yaml
# docker-compose.yml
services:
  prometheus:
    # ports:
    #   - "9090:9090"  # 제거
    expose:
      - "9090"  # 내부 네트워크에서만 접근
```

## 🧪 개발 환경 설정

### 핫 리로드 (개발 중)

```bash
# 코드 변경 후 재빌드 + 재시작
docker-compose up -d --build app

# 또는 로컬에서 실행 (권장)
./gradlew bootRun
```

### 로컬 DB만 사용

```bash
# DB만 실행
docker-compose up -d db

# 애플리케이션은 IDE나 터미널에서 실행
./gradlew bootRun
```

## 📚 추가 리소스

- [Docker 공식 문서](https://docs.docker.com/)
- [Docker Compose 문서](https://docs.docker.com/compose/)
- [Spring Boot Docker 가이드](https://spring.io/guides/topicals/spring-boot-docker/)

---

**문제가 발생하면 [이슈](https://github.com/your-username/findit-server/issues)를 등록해주세요!**
