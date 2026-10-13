#!/usr/bin/env sh
# 관리자 계정 명령. VM 의 저장소 폴더에서 실행한다. 예: ./deploy/admin.sh create admin@example.com
# 비밀번호는 화면에 보이지 않게 두 번 묻는다. 서비스와 따로 뜨는 컨테이너에서 돌고 끝나면 지워진다.
set -eu
if [ "$#" -eq 0 ]; then
  echo "쓰는 법: ./deploy/admin.sh create|password|remove <전자우편> 또는 ./deploy/admin.sh list"
  exit 1
fi
cd "$(dirname "$0")/.."
# 스프링 시작 기록은 줄여 명령 결과만 보이게 한다
exec docker compose -f deploy/compose.prod.yml run --rm backend admin "$@" --spring.main.banner-mode=off --logging.level.root=WARN
