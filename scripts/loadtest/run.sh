#!/usr/bin/env bash
set -euo pipefail

COMPOSE="docker compose -f scripts/loadtest/docker-compose.yml"

usage() {
  cat <<'EOF'
사용법: scripts/loadtest/run.sh <명령> [인자]

명령:
  build                  gradlew bootJar 후 도커 이미지 빌드
  seed [N]               가상 유저 N명 시드 (기본 30000, postgres 필요)
  up-single              인메모리 단일 : postgres postgres-exporter app1 + 관측 스택
  up-multi               인메모리 다중 : + app2 nginx
  up-multi-redis         redis 다중    : + redis redis-exporter, redis/lock 토글 ON
  case <C1|C2|C3|C4> <single|multi>
                         부하 케이스 실행. redis 기동 시 testid에 -redis 접미사
  down                   전체 정지 + 볼륨 삭제

케이스 프리셋 (cpus=2 mem=2g 고정):
  C1 정상    WS_CONNS=300   GAME_RATE=2                      RUN_DURATION=3m
  C2 중부하  WS_CONNS=1200  GAME_RATE=12                     RUN_DURATION=3m
  C3 고부하  WS_CONNS=2000  GAME_RATE=20                     RUN_DURATION=3m
  C4 극한    WS_CONNS=3000  GAME_RATE=10  GAME_PEAK_RATE=60  RUN_DURATION=2m

예:
  scripts/loadtest/run.sh build
  scripts/loadtest/run.sh up-single && scripts/loadtest/run.sh seed 30000
  scripts/loadtest/run.sh case C1 single
  scripts/loadtest/run.sh up-multi        && scripts/loadtest/run.sh case C2 multi
  scripts/loadtest/run.sh up-multi-redis  && scripts/loadtest/run.sh case C2 multi
  scripts/loadtest/run.sh down
EOF
}

USER_COUNT=30000

cmd="${1:-}"
case "$cmd" in
  build)
    ./gradlew bootJar
    $COMPOSE build
    ;;

  seed)
    N="${2:-30000}"
    cat scripts/loadtest/seed/seed_users.sql \
      | $COMPOSE exec -T postgres psql -U lol -d lol -v n="$N"
    ;;

  up-single)
    $COMPOSE up -d --wait postgres postgres-exporter app1 prometheus grafana loki
    ;;

  up-multi)
    $COMPOSE up -d --wait postgres postgres-exporter app1 app2 nginx prometheus grafana loki
    ;;

  up-multi-redis)
    APP_REDIS_ENABLED=true APP_LOCK_DISTRIBUTED=true \
      $COMPOSE up -d --wait postgres postgres-exporter redis redis-exporter app1 app2 nginx prometheus grafana loki
    ;;

  case)
    CASE_ID="${2:-}"
    TOPO="${3:-}"

    case "$TOPO" in
      single) TARGET="http://app1:8080"; WS_TARGET="ws://app1:8080/ws" ;;
      multi)  TARGET="http://nginx:80";  WS_TARGET="ws://nginx:80/ws" ;;
      *) echo "ERROR: topology는 single 또는 multi" >&2; usage; exit 1 ;;
    esac

    GAME_PEAK_RATE=""
    case "$CASE_ID" in
      C1) WS_CONNS=300;  GAME_RATE=2;                      RUN_DURATION=3m ;;
      C2) WS_CONNS=1200; GAME_RATE=12;                     RUN_DURATION=3m ;;
      C3) WS_CONNS=2000; GAME_RATE=20;                     RUN_DURATION=3m ;;
      C4) WS_CONNS=3000; GAME_RATE=10; GAME_PEAK_RATE=60;  RUN_DURATION=2m ;;
      *) echo "ERROR: case는 C1 C2 C3 C4 중 하나" >&2; usage; exit 1 ;;
    esac

    STAGE="$TOPO"
    if $COMPOSE ps --services --filter status=running 2>/dev/null | grep -qx redis; then
      STAGE="${TOPO}-redis"
    fi
    TESTID="${CASE_ID}-${STAGE}-$(date +%Y%m%d-%H%M%S)"
    RUN_DIR="scripts/loadtest/.data/runs/$TESTID"
    mkdir -p "$RUN_DIR"

    echo ">> $CASE_ID / $STAGE : WS_CONNS=$WS_CONNS GAME_RATE=$GAME_RATE GAME_PEAK_RATE=${GAME_PEAK_RATE:-none} RUN_DURATION=$RUN_DURATION testid=$TESTID"

    $COMPOSE --profile tools run --rm \
      -e TARGET="$TARGET" \
      -e WS_TARGET="$WS_TARGET" \
      -e USER_COUNT="$USER_COUNT" \
      -e WS_CONNS="$WS_CONNS" \
      -e GAME_RATE="$GAME_RATE" \
      -e GAME_PEAK_RATE="$GAME_PEAK_RATE" \
      -e RUN_DURATION="$RUN_DURATION" \
      -e TESTID="$TESTID" \
      k6 run -o experimental-prometheus-rw --tag testid="$TESTID" \
             --summary-export="/runs/$TESTID/summary.json" /scripts/loadtest.js

    APPS="app1"; [ "$TOPO" = "multi" ] && APPS="app1 app2"
    $COMPOSE logs $APPS > "$RUN_DIR/app.log" 2>&1 || true
    echo ">> 산출물: $RUN_DIR/ (summary.json, app.log)  |  Grafana testid=$TESTID"
    ;;

  down)
    $COMPOSE --profile tools down -v
    ;;

  *)
    usage
    exit 1
    ;;
esac
