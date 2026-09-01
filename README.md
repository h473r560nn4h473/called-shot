# called-shot

버튼 한 번으로 내 주변 음식점 하나와 그 가게의 메뉴 하나를 동시에 골라주는 웹 서비스.

## 구조

| 경로 | 내용 |
|---|---|
| `backend/` | Spring Boot 4 (Java 21), Spring Data JPA, Flyway, MariaDB |
| `deploy/` | Docker Compose 설정 (개발용 DB, 운영 배포) |

## 사전 요구

- JDK 21
- Docker Desktop

## 개발 환경 실행

```bash
# 1. 개발용 MariaDB
docker compose -f deploy/compose.dev.yml up -d

# 2. 백엔드 (http://localhost:8080)
cd backend
./gradlew bootRun
```

- API 문서: http://localhost:8080/api/swagger-ui.html
- 서버 상태: http://localhost:8080/api/actuator/health

## 테스트

```bash
# Docker 필요: Testcontainers로 MariaDB를 띄움
cd backend && ./gradlew test
```
