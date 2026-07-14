#!/usr/bin/env bash
set -euo pipefail

# Run from the project root. All paths are relative to the project root.
COMPOSE="docker compose -f scripts/loadtest/docker-compose.yml"

usage() {
  cat <<'EOF'
Usage: scripts/loadtest/run.sh <command> [args]

Commands:
  build                         ./gradlew bootJar then build the docker image
  seed [N]                      Seed N deterministic virtual users (default 5000; postgres must be up)
  up-single                     Start postgres + app1 + prometheus + grafana (in-memory)
  up-multi                      Start postgres + app1 + app2 + nginx + prometheus + grafana (in-memory)
  up-single-redis               up-single + redis, APP_REDIS_ENABLED=true (redis 토글 on)
  up-multi-redis                up-multi + redis, APP_REDIS_ENABLED=true (redis 토글 on)
  case <C1|C2|C3|C4> <single|multi>
                                Run a load case against single (app1 direct) or multi (nginx).
                                The case is profile-agnostic — run after any up-* command above.
  down                          Stop everything and remove volumes

Cases (fixed presets; instance capacity is fixed at cpus=2/mem=2g per app, do not vary):
  C1  WS_CONNS=500   GAME_RATE=1                      RUN_DURATION=5m
  C2  WS_CONNS=1500  GAME_RATE=3                      RUN_DURATION=5m
  C3  WS_CONNS=3000  GAME_RATE=3   GAME_PEAK_RATE=25  RUN_DURATION=8m
  C4  WS_CONNS=3000  GAME_RATE=10  GAME_PEAK_RATE=60  RUN_DURATION=8m

Examples:
  scripts/loadtest/run.sh build
  scripts/loadtest/run.sh up-single
  scripts/loadtest/run.sh seed 5000
  scripts/loadtest/run.sh case C1 single
  scripts/loadtest/run.sh up-multi
  scripts/loadtest/run.sh case C3 multi
  scripts/loadtest/run.sh up-multi-redis
  scripts/loadtest/run.sh case C3 multi
  scripts/loadtest/run.sh down
EOF
}

cmd="${1:-}"
case "$cmd" in
  build)
    ./gradlew bootJar
    $COMPOSE build
    ;;

  seed)
    N="${2:-5000}"
    # Robust path: pipe the SQL into psql inside the postgres container.
    cat scripts/loadtest/seed/seed_users.sql \
      | $COMPOSE exec -T postgres psql -U lol -d lol -v n="$N"
    ;;

  up-single)
    $COMPOSE up -d --wait postgres app1 prometheus grafana
    ;;

  up-multi)
    $COMPOSE up -d --wait postgres app1 app2 nginx prometheus grafana
    ;;

  up-single-redis)
    APP_REDIS_ENABLED="true" $COMPOSE up -d --wait postgres redis app1 prometheus grafana
    ;;

  up-multi-redis)
    APP_REDIS_ENABLED="true" $COMPOSE up -d --wait postgres redis app1 app2 nginx prometheus grafana
    ;;

  case)
    CASE_ID="${2:-}"
    TOPO="${3:-}"

    case "$TOPO" in
      single) TARGET="http://app1:8080"; WS_TARGET="ws://app1:8080/ws" ;;
      multi)  TARGET="http://nginx:80";  WS_TARGET="ws://nginx:80/ws" ;;
      *) echo "ERROR: topology must be 'single' or 'multi'" >&2; usage; exit 1 ;;
    esac

    # per-case presets
    GAME_PEAK_RATE=""
    case "$CASE_ID" in
      C1) WS_CONNS=500;  GAME_RATE=1;                      RUN_DURATION=5m ;;
      C2) WS_CONNS=1500; GAME_RATE=3;                      RUN_DURATION=5m ;;
      C3) WS_CONNS=3000; GAME_RATE=3;  GAME_PEAK_RATE=25;  RUN_DURATION=8m ;;
      C4) WS_CONNS=3000; GAME_RATE=10; GAME_PEAK_RATE=60;  RUN_DURATION=8m ;;
      *) echo "ERROR: case must be one of C1 C2 C3 C4" >&2; usage; exit 1 ;;
    esac

    echo ">> case $CASE_ID / $TOPO : TARGET=$TARGET WS_CONNS=$WS_CONNS GAME_RATE=$GAME_RATE GAME_PEAK_RATE=${GAME_PEAK_RATE:-none} RUN_DURATION=$RUN_DURATION"

    $COMPOSE --profile tools run --rm \
      -e CASE="$CASE_ID" \
      -e TARGET="$TARGET" \
      -e WS_TARGET="$WS_TARGET" \
      -e WS_CONNS="$WS_CONNS" \
      -e GAME_RATE="$GAME_RATE" \
      -e GAME_PEAK_RATE="$GAME_PEAK_RATE" \
      -e RUN_DURATION="$RUN_DURATION" \
      k6 run /scripts/loadtest.js
    ;;

  down)
    $COMPOSE --profile tools down -v
    ;;

  *)
    usage
    exit 1
    ;;
esac
