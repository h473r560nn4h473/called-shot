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

## GitHub에 올리기 전 검사

실제 환경 설정(`.env`, `*.env`), 개인키·인증서 키 저장소, 업로드 이미지, 로그, DB 백업, 빌드 결과물은 `.gitignore`로 제외한다. SQL 소스는 버전 관리하는 마이그레이션·샘플 데이터만 허용한다. 일회성 메뉴 수집 도구와 수집 자료도 제외한다. `.env.example`에는 빈 값과 설명만 둔다.

[Gitleaks 8.30.1 공식 배포본](https://github.com/gitleaks/gitleaks/releases/tag/v8.30.1)을 체크섬 확인 후 설치하고 다음을 실행한다. 실행 파일을 별도 경로에 둔 경우 `GITLEAKS_BIN`으로 지정할 수 있다.

```bash
node tools/security/install-hooks.mjs
node tools/security/check-secrets.mjs
```

로컬 `pre-push`는 전체 커밋 이력과 공유 대상 파일을 검사하고, 민감한 파일 경로·비밀값·검사 오류가 있으면 전송을 막는다. 확인한 개발·테스트용 JWT 예제 값만 해당 파일에서 예외 처리한다. 테스트 디렉터리 전체를 검사에서 제외하지 않는다.

GitHub Actions도 모든 브랜치와 PR에서 같은 검사를 수행한다. Actions는 업로드 후 검사이므로, 저장소를 만든 뒤 [GitHub Push protection](https://docs.github.com/en/code-security/concepts/secret-security/push-protection)도 확인한다. Git 무시 규칙은 이미 커밋한 파일과 과거 커밋의 작성자 이메일을 지우지 않는다.
