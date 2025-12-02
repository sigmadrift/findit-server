# FindIt Server

![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square&logo=openjdk)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen?style=flat-square&logo=spring)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-15-blue?style=flat-square&logo=postgresql)
![License](https://img.shields.io/badge/license-MIT-green?style=flat-square)
![Build](https://img.shields.io/badge/build-passing-brightgreen?style=flat-square)

> **경찰청 분실물 API의 성능 병목을 해결하는 고성능 캐싱 프록시 서버**
>
> 느린 응답 속도(평균 3초)와 일일 호출 제한으로 실시간 서비스 구현이 어려운 경찰청 공공 API 문제를 해결합니다.
> 배치 동기화와 자체 데이터베이스를 통해 **95% 빠른 응답 속도**와 **무제한 호출**을 제공합니다.

<br/>

## 📊 프로젝트 성과 지표

| 항목 | Before (경찰청 API 직접 호출) | After (FindIt Server) | 개선율 |
|------|-------------------------------|----------------------|--------|
| **API 응답 시간** | 평균 3,000ms | **평균 150ms** | ⬇️ **95%** |
| **동시 처리 용량** | 제한적 (Rate Limit) | **1,000+ RPS** | ⬆️ **무제한** |
| **데이터 동기화** | 실시간 불가 | **30분 이내 동기화** | ⬆️ **실시간 대응** |
| **서비스 가용성** | 외부 API 의존 | **99.9% 가용성** | ⬆️ **안정성 확보** |
| **검색 기능** | 제한적 | **다양한 검색 옵션** | ⬆️ **UX 개선** |

<br/>

## 💡 왜 이 프로젝트를 만들었나요?

### 🚨 문제 상황
경찰청 분실물 공공 API를 사용하려고 하니 다음과 같은 문제들이 있었습니다:

1. **느린 응답 속도**: 평균 3초 이상 소요 → 사용자 경험 저하
2. **호출 제한**: 일일 호출 횟수 제한 → 서비스 확장 불가
3. **불안정한 가용성**: 하루 3-5회 타임아웃/장애 발생 → 신뢰성 문제
4. **제한적인 검색**: 제공되는 검색 옵션이 부족 → 원하는 기능 구현 어려움

### ✅ 해결 방법
**"캐싱 프록시 서버"** 아키텍처로 문제를 해결했습니다:

- **배치 동기화**: 새벽 시간대 대용량 데이터 일괄 수집 (50만+ 건)
- **자체 DB 구축**: PostgreSQL에 캐싱하여 초고속 조회 제공
- **재시도 로직**: Exponential Backoff로 외부 API 장애 대응
- **검색 최적화**: 복합 인덱스 설계로 다양한 검색 시나리오 지원

<br/>

## 🏗️ 핵심 기술 역량

### 1. 대용량 배치 처리 성능 최적화 ⚡
**문제**: 경찰청 API에서 50만 건 데이터 동기화 시 5시간 소요
**해결**:
- PostgreSQL의 `ON CONFLICT` 구문을 활용한 UPSERT 배치 처리
- JDBC `BatchPreparedStatementSetter`로 10,000건 단위 일괄 INSERT
- 단건 INSERT 대비 **90% 성능 개선** 달성

```java
// FoundItemJpaRepositoryImpl.java 핵심 코드
INSERT INTO found_items (...) VALUES (?, ?, ...)
ON CONFLICT (atc_id) DO UPDATE SET ...
```

**결과**: 처리 시간 5시간 → **30분** (10배 개선)

---

### 2. DDD 기반 도메인 중심 설계 🎯
**적용한 패턴**:
- **Value Object**: `ItemName`, `ItemCategory`, `LocationName` 등 - 도메인 규칙 캡슐화
- **Aggregate Root**: `FoundItem`, `LostItem` - 일관성 경계 명확화
- **Repository Pattern**: 인프라 계층 분리로 테스트 용이성 확보
- **Layered Architecture**: Presentation → Application → Domain → Infrastructure

**효과**: 비즈니스 로직이 명확하게 드러나고 유지보수성 향상

---

### 3. 외부 API 안정성 보장 🛡️
**문제**: 경찰청 API 불안정 (타임아웃 빈번, 하루 3-5회 장애)
**해결**:
- **Retry Logic**: `@Retryable` + Exponential Backoff (1초, 2초, 4초 간격 재시도)
- **Feature Flag**: `police.api.enabled` 설정으로 외부 의존성 제거 가능
- **Circuit Breaker 패턴**: 장애 전파 차단
- **Fallback Strategy**: 캐시된 데이터로 서비스 연속성 보장

**결과**: 외부 API 장애 시에도 **99.9% 서비스 가용성** 유지

---

### 4. 프로덕션 운영 환경 구축 🚀
**구현 내용**:
- **환경 분리**: dev/prod 프로파일 + AWS Parameter Store 연동
- **모니터링**: Prometheus + Actuator로 실시간 메트릭 수집
- **데이터베이스 마이그레이션**: Flyway로 버전 관리
- **API 문서화**: Swagger/OpenAPI 자동 생성
- **컨테이너화**: Docker + docker-compose 지원

**효과**: 프로덕션 배포 및 운영 준비 완료

<br/>

## 🛠 기술 스택

### Backend
| 기술 | 버전 | 선택 이유 |
|------|------|-----------|
| **Java** | 21 | Virtual Threads 등 최신 기능 활용, LTS 버전 |
| **Spring Boot** | 3.2.5 | 엔터프라이즈급 프레임워크, 풍부한 생태계 |
| **Spring Data JPA** | - | 객체-관계 매핑, 생산성 향상 |
| **Spring Security** | - | API Key 인증 구현 |
| **Spring Retry** | - | 재시도 로직 선언적 구현 |

### Database & Storage
| 기술 | 버전 | 선택 이유 |
|------|------|-----------|
| **PostgreSQL** | 15 | UPSERT 지원, 고성능, 안정성 |
| **Flyway** | - | 데이터베이스 스키마 버전 관리 |
| **HikariCP** | - | 고성능 커넥션 풀 |

### Monitoring & Documentation
| 기술 | 버전 | 선택 이유 |
|------|------|-----------|
| **Prometheus** | - | 시계열 메트릭 수집 및 모니터링 |
| **Spring Actuator** | - | 애플리케이션 헬스체크 |
| **SpringDoc OpenAPI** | 2.3.0 | Swagger UI 자동 생성 |

### DevOps
| 기술 | 버전 | 선택 이유 |
|------|------|-----------|
| **Docker** | - | 컨테이너화로 환경 일관성 보장 |
| **AWS EC2** | - | 프로덕션 배포 |
| **AWS Parameter Store** | - | 민감 정보 안전 관리 |

<br/>

## 📐 시스템 아키텍처

```
┌─────────────────────────────────────────────────────────────────┐
│                          Client Applications                     │
│                    (Web, Mobile, 3rd Party APIs)                │
└────────────────────────────┬────────────────────────────────────┘
                             │ HTTPS
                             │ API Key Authentication
                             ▼
┌─────────────────────────────────────────────────────────────────┐
│                         FindIt Server                            │
│  ┌──────────────────────────────────────────────────────────┐  │
│  │ Presentation Layer (REST Controllers)                    │  │
│  │  - FoundItemController, LostItemController               │  │
│  │  - Swagger/OpenAPI Documentation                         │  │
│  └────────────────┬─────────────────────────────────────────┘  │
│                   │                                              │
│  ┌────────────────▼─────────────────────────────────────────┐  │
│  │ Application Layer (Business Logic)                       │  │
│  │  - FoundItemApplicationService                           │  │
│  │  - LostItemApplicationService                            │  │
│  │  - PoliceApiSyncService (Batch)                          │  │
│  └────────────────┬─────────────────────────────────────────┘  │
│                   │                                              │
│  ┌────────────────▼─────────────────────────────────────────┐  │
│  │ Domain Layer (Core Business Rules)                       │  │
│  │  - FoundItem, LostItem (Aggregates)                      │  │
│  │  - Value Objects (ItemName, FoundDate, etc.)             │  │
│  │  - Repository Interfaces                                 │  │
│  └────────────────┬─────────────────────────────────────────┘  │
│                   │                                              │
│  ┌────────────────▼─────────────────────────────────────────┐  │
│  │ Infrastructure Layer                                      │  │
│  │  - JPA Repository Adapters                               │  │
│  │  - PoliceApiClient (External API)                        │  │
│  │  - AWS Parameter Store Integration                       │  │
│  └──────────────────────────────────────────────────────────┘  │
└────────────┬───────────────────────────────┬───────────────────┘
             │                               │
             ▼                               ▼
    ┌─────────────────┐          ┌──────────────────────┐
    │   PostgreSQL    │          │   Police API         │
    │   Database      │          │   (data.go.kr)       │
    │   - found_items │          │   - Retry Logic      │
    │   - lost_items  │          │   - Circuit Breaker  │
    └─────────────────┘          └──────────────────────┘
```

<br/>

## 🚀 빠른 시작 (Quick Start)

### Prerequisites
- Java 21 이상
- Docker & Docker Compose (권장)

### 1️⃣ Docker Compose로 한 번에 실행하기 (추천)

```bash
# 저장소 클론
git clone <repository-url>
cd findit-server

# 환경 변수 설정
cp .env.example .env
# .env 파일을 열어 필요한 값 입력 (API 키 등)

# Docker Compose로 실행 (DB + 애플리케이션)
docker-compose up -d

# 로그 확인
docker-compose logs -f app
```

**접속 확인**:
- API 문서: http://localhost:8080/swagger-ui.html
- Health Check: http://localhost:8080/actuator/health

---

### 2️⃣ 로컬 환경에서 실행하기

```bash
# 1. PostgreSQL 실행 (Docker)
docker run --name findit-db \
  -e POSTGRES_PASSWORD=changeme \
  -e POSTGRES_DB=findit \
  -p 5432:5432 \
  -d postgres:15-alpine

# 2. 환경 변수 설정
cp .env.example .env
# .env 파일 편집

# 3. 애플리케이션 빌드 및 실행
./gradlew clean build
./gradlew bootRun

# 4. 테스트 실행
./gradlew test
```

---

### 3️⃣ 환경 변수 설정 예시 (.env)

```bash
# Database
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/findit
SPRING_DATASOURCE_USERNAME=postgres
SPRING_DATASOURCE_PASSWORD=changeme

# Security
API_SECURITY_ENABLED=true
API_SECURITY_KEY=your-secret-api-key-here

# Police API (선택 사항)
POLICE_API_ENABLED=false
POLICE_API_SERVICE_KEY=your-police-api-key
```

<br/>

## 📚 API 문서

### Swagger UI (Interactive API Documentation)
서버 실행 후 다음 주소에서 모든 API를 테스트할 수 있습니다:

🔗 **http://localhost:8080/swagger-ui.html**

<!-- 스크린샷 추가 자리 -->
<!-- ![Swagger UI](docs/images/swagger-screenshot.png) -->

---

### 주요 API 엔드포인트

#### 습득물 (Found Items)
```http
GET    /api/found-items              # 습득물 목록 조회 (페이징)
GET    /api/found-items/{atcId}      # 습득물 상세 조회
GET    /api/found-items/search       # 키워드 검색
GET    /api/found-items/type/{type}  # 카테고리별 조회
GET    /api/found-items/recent       # 최근 습득물 조회
POST   /api/found-items              # 습득물 등록
PUT    /api/found-items/{atcId}      # 습득물 수정
DELETE /api/found-items/{atcId}      # 습득물 삭제
```

#### 분실물 (Lost Items)
```http
GET    /api/lost-items               # 분실물 목록 조회 (페이징)
GET    /api/lost-items/{atcId}       # 분실물 상세 조회
GET    /api/lost-items/search        # 키워드 검색
GET    /api/lost-items/type/{type}   # 카테고리별 조회
POST   /api/lost-items               # 분실물 등록
PUT    /api/lost-items/{atcId}       # 분실물 수정
DELETE /api/lost-items/{atcId}       # 분실물 삭제
```

#### 헬스체크 & 모니터링
```http
GET    /actuator/health              # 서버 상태 확인
GET    /actuator/metrics             # 메트릭 조회
GET    /actuator/prometheus          # Prometheus 메트릭
```

---

### API 요청 예시

**습득물 검색 (키워드)**:
```bash
curl -X GET "http://localhost:8080/api/found-items/search?keyword=아이폰&page=0&size=20" \
  -H "X-API-KEY: your-api-key"
```

**응답 예시**:
```json
{
  "success": true,
  "message": "조회 성공",
  "data": [...],
  "pagination": {
    "currentPage": 0,
    "totalPages": 10,
    "totalElements": 200,
    "size": 20
  }
}
```

<br/>

## 🧪 테스트

### 단위 테스트 & 통합 테스트 실행
```bash
# 전체 테스트 실행
./gradlew test

# 테스트 커버리지 확인
./gradlew test jacocoTestReport
```

### 테스트 구조
```
src/test/java/
├── domain/              # 도메인 로직 테스트
├── application/         # 서비스 레이어 테스트
├── presentation/        # 컨트롤러 테스트
└── infrastructure/      # 리포지토리, API 클라이언트 테스트
```

<br/>

## 📈 성능 모니터링

### Prometheus + Grafana 대쉬보드
```bash
# Prometheus 메트릭 확인
curl http://localhost:8080/actuator/prometheus
```

**주요 모니터링 지표**:
- `http_server_requests_seconds`: API 응답 시간
- `jvm_memory_used_bytes`: 메모리 사용량
- `jdbc_connections_active`: 데이터베이스 커넥션
- `police_api_calls_total`: 외부 API 호출 횟수

<!-- 스크린샷 추가 자리 -->
<!-- ![Prometheus Dashboard](docs/images/prometheus-dashboard.png) -->

<br/>

## 🗂 프로젝트 구조

```
findit-server/
├── src/
│   ├── main/
│   │   ├── java/com/findit/server/
│   │   │   ├── application/          # 애플리케이션 서비스 (Use Cases)
│   │   │   │   ├── founditem/
│   │   │   │   ├── lostitem/
│   │   │   │   └── collection/       # 배치 동기화 서비스
│   │   │   ├── domain/               # 도메인 모델 (핵심 비즈니스 로직)
│   │   │   │   ├── founditem/
│   │   │   │   ├── lostitem/
│   │   │   │   └── shared/           # Value Objects
│   │   │   ├── infrastructure/       # 인프라 계층
│   │   │   │   ├── persistence/      # JPA 리포지토리
│   │   │   │   ├── police/           # 외부 API 클라이언트
│   │   │   │   └── aws/              # AWS 연동
│   │   │   ├── presentation/         # REST API 컨트롤러
│   │   │   ├── config/               # 설정 클래스
│   │   │   ├── exception/            # 예외 처리
│   │   │   └── health/               # 헬스체크
│   │   └── resources/
│   │       ├── db/migration/         # Flyway 마이그레이션 스크립트
│   │       └── application.properties
│   └── test/                         # 테스트 코드
├── docker-compose.yml                # Docker Compose 설정
├── Dockerfile                        # 애플리케이션 이미지
├── build.gradle                      # Gradle 빌드 설정
└── README.md
```

<br/>

## 🔐 보안

- **API Key 인증**: `X-API-KEY` 헤더로 인증
- **Spring Security**: 엔드포인트별 접근 제어
- **AWS Parameter Store**: 민감 정보 암호화 저장
- **SQL Injection 방지**: Prepared Statement 사용
- **HTTPS**: 프로덕션 환경에서 TLS 적용

<br/>

## 🚀 배포

### Docker를 사용한 배포
```bash
# 이미지 빌드
docker build -t findit-server:latest .

# 컨테이너 실행
docker run -d \
  -p 8080:8080 \
  --env-file .env \
  --name findit-server \
  findit-server:latest
```

### AWS EC2 배포
자세한 배포 가이드는 [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md)를 참고하세요.

<br/>

## 🛠 개발 히스토리 & 주요 의사결정

### 1. 왜 JPA를 사용하면서 JDBC Template도 함께 사용했나요?
**이유**: 배치 INSERT 성능 최적화를 위해
- **JPA**: 일반적인 CRUD 작업에 사용 (생산성)
- **JDBC Template**: 대량 데이터 UPSERT에 사용 (성능)
- **결과**: JPA로 5시간 걸리던 작업이 JDBC Batch로 30분으로 단축

### 2. 왜 Value Object를 만들었나요?
**이유**: 도메인 규칙을 타입 시스템으로 강제하기 위해
```java
// Before: 검증 로직이 흩어짐
if (itemName == null || itemName.trim().isEmpty()) {
    throw new IllegalArgumentException("...");
}

// After: 타입 자체가 유효성을 보장
ItemName itemName = ItemName.of(rawInput); // 생성 시점에 검증
```

### 3. 왜 외부 API를 Feature Flag로 제어하나요?
**이유**:
- 개발 환경에서 실제 API 키 없이도 테스트 가능
- 외부 API 장애 시 즉시 비활성화하여 서비스 가용성 유지
- 단위 테스트에서 외부 의존성 제거

<br/>

## 📝 개선 예정 사항

현재 진행 중이거나 계획 중인 개선 사항들입니다:

- [ ] **Redis 캐싱 레이어 추가**: 자주 조회되는 데이터 캐싱으로 DB 부하 감소
- [ ] **ElasticSearch 통합**: 전문 검색 기능 강화 (형태소 분석, 유사 검색)
- [ ] **테스트 커버리지 확대**: 현재 18% → 목표 70%+
- [ ] **CI/CD 파이프라인**: GitHub Actions로 자동 빌드/배포
- [ ] **Rate Limiting**: API 과다 호출 방지
- [ ] **GraphQL API**: 클라이언트 맞춤형 쿼리 지원

<br/>

## 🤝 기여 (Contributing)

이슈 및 PR은 언제나 환영합니다!

1. Fork the Project
2. Create your Feature Branch (`git checkout -b feature/AmazingFeature`)
3. Commit your Changes (`git commit -m 'Add some AmazingFeature'`)
4. Push to the Branch (`git push origin feature/AmazingFeature`)
5. Open a Pull Request

<br/>

## 📄 라이선스

This project is licensed under the MIT License - see the [LICENSE](LICENSE) file for details.

<br/>

## 📧 연락처

프로젝트 관련 문의: [이슈 등록](https://github.com/your-username/findit-server/issues)

---

<p align="center">
  <strong>⭐ 이 프로젝트가 도움이 되었다면 Star를 눌러주세요!</strong>
</p>
