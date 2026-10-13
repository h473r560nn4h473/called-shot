# Called Shot

버튼 한 번으로 내 주변 음식점 하나와 그 가게의 메뉴 하나를 동시에 골라주는 웹 서비스.

## 구조

| 경로 | 내용 |
|---|---|
| `backend/` | Spring Boot 4 (Java 21), Spring Data JPA, Flyway, MariaDB |
| `frontend/` | React 19, React Router, TanStack Query, Tailwind CSS 4, Vite |
| `deploy/` | Docker Compose 설정 (개발용 DB, 운영 배포) |

## 사전 요구

- JDK 21
- Node.js 24
- Docker Desktop

## 개발 환경 실행

```bash
# 1. 개발용 MariaDB
docker compose -f deploy/compose.dev.yml up -d

# 2. 백엔드 (http://localhost:8080)
cd backend
./gradlew bootRun
```

키는 `backend/.env` 파일에 아래처럼 넣는다(이 파일은 git에 올라가지 않는다). 둘 다 없어도 로컬 샘플 가게 데이터로 동작한다.

```properties
# 공공데이터포털 소상공인 상가(상권)정보 인증키(디코딩 키). 가게 가져오기에 쓴다.
PUBLIC_DATA_SERVICE_KEY=발급받은_인증키
# 카카오 REST API 키. 주소·장소 이름으로 위치 찾기에 쓴다(결과는 저장하지 않는다).
KAKAO_REST_API_KEY=발급받은_REST_API_키
```

### 가게 데이터

가게 정보는 소상공인시장진흥공단 상가(상권)정보에서 음식점과 편의점을 시·도 단위로 가져온다. 웹 요청으로는 돌지 않고, 실행 옵션을 주면 가져온 뒤 서버가 끝난다.

```bash
cd backend
# 전국(처음 한 번, 시간이 걸린다)
./gradlew bootRun --args='--calledshot.import-stores=all'
# 시도코드를 골라서(예: 서울 11, 부산 26). 중간에 끊겼으면 --calledshot.import-resume 으로 끊긴 쪽부터 이어 받는다.
./gradlew bootRun --args='--calledshot.import-stores=11,26 --calledshot.import-resume'
```

다시 가져와도 관리자가 숨긴 가게(폐업 등)는 숨긴 채로 두고, 회원 제보로 고친 이름·종류·주소는 덮어쓰지 않는다. 진행 기록은 `public_data_import` 표에 남는다.

- API 문서: http://localhost:8080/api/swagger-ui.html
- 서버 상태: http://localhost:8080/api/actuator/health

### 프론트엔드

```bash
cd frontend
npm ci
npm run dev   # http://localhost:5173
```

Windows PowerShell에서는 실행 정책을 변경하지 않고 `npm.cmd`로 실행할 수 있다.

```powershell
cd frontend
npm.cmd ci
npm.cmd run dev
```

`npm.cmd`는 Node.js에 함께 설치되는 Windows용 실행 파일이다. `npm.ps1`의 스크립트 실행 제한을 해제할 필요가 없다. 다른 npm 명령도 `npm.cmd run build`처럼 실행하며, npx는 `npx.cmd`를 사용한다.

개발 서버는 `/api`와 올린 이미지(`/uploads`)를 백엔드(8080)로 넘기므로 백엔드를 먼저 띄워 둔다.
휴대폰 폭이 기본이고, 창이 1024px보다 넓으면 위쪽 메뉴 줄과 넓은 배치로 바뀐다.

카카오 지도 JavaScript 키가 있으면 `frontend/.env.local`에 넣는다(git에 올라가지 않는다). 키가 없으면 지도 대신 방향만 맞춘 그림 지도를 보여 준다.

```properties
VITE_KAKAO_JS_KEY=발급받은_JavaScript_키
```

## 운영 배포

서버 한 대에서 Docker Compose로 MariaDB, 백엔드, Nginx(화면 + `/api` 프록시)를 띄운다. 밖에서는 Tailscale Funnel이 HTTPS를 맡아 `127.0.0.1:8080`(Nginx)으로 넘긴다. DB와 백엔드는 포트를 열지 않는다.

```bash
cp deploy/.env.example deploy/.env   # 값 채우기
docker compose -f deploy/compose.prod.yml up -d --build
sudo tailscale funnel --bg 8080
```

- Nginx는 로그인, 가입, 인증코드, 토큰 재발급 요청을 IP당 횟수로 제한한다. 실제 접속 IP는 compose 망 게이트웨이(Funnel 쪽)가 보낸 `X-Forwarded-For`에서만 읽는다.
- 가게 데이터 가져오기(한 번, 끝나면 컨테이너가 멈춘다):

```bash
docker compose -f deploy/compose.prod.yml run --rm backend --calledshot.import-stores=all
```

- 관리자 계정은 웹에서 만들거나 바꿀 수 없고, 서버에서 명령으로만 다룬다. 비밀번호는 화면에 보이지 않게 두 번 묻는다. 별명은 조율자 α, β, γ … 차례로 붙는다.

```bash
./deploy/admin.sh create admin@example.com    # 만들기
./deploy/admin.sh password admin@example.com  # 비밀번호 바꾸기(모든 기기에서 소등)
./deploy/admin.sh remove admin@example.com    # 빼기(쓴 공지는 같은 이름으로 남는다)
./deploy/admin.sh list
```

## 테스트

```bash
# 백엔드 (Docker 필요: Testcontainers로 MariaDB를 띄움)
cd backend && ./gradlew test

# 프론트엔드: 린트, 테스트, 타입 검사와 빌드
cd frontend && npm run lint && npm test && npm run build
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
