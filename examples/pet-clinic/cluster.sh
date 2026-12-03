#!/usr/bin/env bash
# Launch the 9-node, 3-region CockroachDB cluster with Docker or Podman.
#
#   ./cluster.sh up            start nodes, init cluster, create petclinic DB
#   ./cluster.sh status        show nodes and their localities
#   ./cluster.sh sql [region]  SQL shell on a nyc | sfo | lon node (default nyc)
#   ./cluster.sh logs <node>   tail a node's logs, e.g. roach-lon-2
#   ./cluster.sh down          stop and remove containers (data volumes kept)
#   ./cluster.sh destroy       remove containers AND data volumes
#
# Engine selection: CONTAINER_ENGINE=docker|podman forces one; otherwise docker
# is used if present, then podman. If "<engine> compose" works it is used with
# compose.yaml; otherwise the same topology is launched with plain run commands
# (podman on macOS often has no compose provider installed).
set -euo pipefail
cd "$(dirname "$0")"

PROJECT=petclinic
NETWORK=${PROJECT}_roachnet
IMAGE=${COCKROACH_IMAGE:-docker.io/cockroachdb/cockroach:v26.3.3}
HAPROXY_IMAGE=${HAPROXY_IMAGE:-docker.io/library/haproxy:3.2-alpine}

# name  region  zone  sql-port  http-port -- keep in sync with compose.yaml
NODES=(
  "roach-nyc-1 us-east1     us-east1-a     26257 8091"
  "roach-nyc-2 us-east1     us-east1-b     26258 8092"
  "roach-nyc-3 us-east1     us-east1-c     26259 8093"
  "roach-sfo-1 us-west1     us-west1-a     26260 8094"
  "roach-sfo-2 us-west1     us-west1-b     26261 8095"
  "roach-sfo-3 us-west1     us-west1-c     26262 8096"
  "roach-lon-1 europe-west1 europe-west1-a 26263 8097"
  "roach-lon-2 europe-west1 europe-west1-b 26264 8098"
  "roach-lon-3 europe-west1 europe-west1-c 26265 8099"
)

detect_engine() {
  if [[ -n "${CONTAINER_ENGINE:-}" ]]; then
    ENGINE=$CONTAINER_ENGINE
  elif command -v docker >/dev/null 2>&1; then
    ENGINE=docker
  elif command -v podman >/dev/null 2>&1; then
    ENGINE=podman
  else
    echo "Neither docker nor podman found on PATH." >&2
    exit 1
  fi
  command -v "$ENGINE" >/dev/null 2>&1 || { echo "$ENGINE not found on PATH." >&2; exit 1; }

  if [[ "$ENGINE" == podman ]] && [[ "$(uname)" == Darwin ]]; then
    podman machine inspect --format '{{.State}}' 2>/dev/null | grep -q running || {
      echo "podman machine is not running. Start it with: podman machine start" >&2
      exit 1
    }
  fi

  if "$ENGINE" compose version >/dev/null 2>&1; then
    MODE=compose
  else
    MODE=native
  fi
  echo "Using $ENGINE ($MODE mode)"
}

compose() { "$ENGINE" compose -p "$PROJECT" -f compose.yaml "$@"; }

native_up() {
  "$ENGINE" network inspect "$NETWORK" >/dev/null 2>&1 || "$ENGINE" network create "$NETWORK" >/dev/null
  for node in "${NODES[@]}"; do
    read -r name region zone sql http <<<"$node"
    if "$ENGINE" container inspect "$name" >/dev/null 2>&1; then
      "$ENGINE" start "$name" >/dev/null
      continue
    fi
    "$ENGINE" run -d --name "$name" --hostname "$name" --network "$NETWORK" \
      --restart unless-stopped \
      -p "$sql:26257" -p "$http:8080" \
      -v "${PROJECT}_${name}:/cockroach/cockroach-data" \
      "$IMAGE" start --insecure --join=roach-nyc-1,roach-sfo-1,roach-lon-1 \
      --advertise-addr="$name" --locality="region=$region,zone=$zone" \
      --cache=64MiB --max-sql-memory=128MiB >/dev/null
    echo "  started $name ($region)"
  done
  if "$ENGINE" container inspect haproxy >/dev/null 2>&1; then
    "$ENGINE" start haproxy >/dev/null
  else
    "$ENGINE" run -d --name haproxy --hostname haproxy --network "$NETWORK" \
      --restart unless-stopped \
      -p 26256:26257 -p 8404:8404 \
      -v "$PWD/docker/haproxy.cfg:/usr/local/etc/haproxy/haproxy.cfg:ro" \
      "$HAPROXY_IMAGE" >/dev/null
    echo "  started haproxy (load balancer)"
  fi
}

native_init() {
  "$ENGINE" run --rm --network "$NETWORK" \
    -v "$PWD/docker/init-cluster.sh:/init-cluster.sh:ro" \
    --entrypoint /bin/bash "$IMAGE" /init-cluster.sh
}

native_down() {
  "$ENGINE" rm -f haproxy >/dev/null 2>&1 && echo "  removed haproxy" || true
  for node in "${NODES[@]}"; do
    read -r name _ <<<"$node"
    "$ENGINE" rm -f "$name" >/dev/null 2>&1 && echo "  removed $name" || true
  done
}

native_destroy() {
  native_down
  for node in "${NODES[@]}"; do
    read -r name _ <<<"$node"
    "$ENGINE" volume rm -f "${PROJECT}_${name}" >/dev/null 2>&1 || true
  done
  "$ENGINE" network rm "$NETWORK" >/dev/null 2>&1 || true
}

node_for_region() {
  case "${1:-nyc}" in
    nyc|ny|us-east1) echo roach-nyc-1 ;;
    sfo|sf|us-west1) echo roach-sfo-1 ;;
    lon|london|europe-west1) echo roach-lon-1 ;;
    roach-*) echo "$1" ;;
    *) echo "Unknown region '$1' (use nyc, sfo or lon)" >&2; exit 1 ;;
  esac
}

cmd=${1:-}
case "$cmd" in
  up)
    detect_engine
    if [[ $MODE == compose ]]; then
      compose up -d
      compose run --rm roach-init
    else
      native_up
      native_init
    fi
    echo
    echo "DB Console    : http://localhost:8091"
    echo "HAProxy stats : http://localhost:8404/stats"
    echo "Load balancer : jdbc:postgresql://localhost:26256/petclinic?sslmode=disable"
    echo "New York node : jdbc:postgresql://localhost:26257/petclinic?sslmode=disable"
    echo "SF node       : jdbc:postgresql://localhost:26260/petclinic?sslmode=disable"
    echo "London node   : jdbc:postgresql://localhost:26263/petclinic?sslmode=disable"
    ;;
  down)
    detect_engine
    if [[ $MODE == compose ]]; then compose down; else native_down; fi
    ;;
  destroy)
    detect_engine
    if [[ $MODE == compose ]]; then compose down -v; else native_destroy; fi
    ;;
  status)
    detect_engine
    "$ENGINE" exec roach-nyc-1 ./cockroach node status --insecure --format=tsv \
      | awk -F'\t' '{printf "%-4s %-20s %-44s %s\n", $1, $2, $7, $NF}'
    ;;
  sql)
    detect_engine
    node=$(node_for_region "${2:-nyc}")
    "$ENGINE" exec -it "$node" ./cockroach sql --insecure --database=petclinic
    ;;
  logs)
    detect_engine
    "$ENGINE" logs -f "${2:?usage: $0 logs <node>}"
    ;;
  *)
    sed -n '2,15p' "$0" | sed 's/^# \{0,1\}//'
    exit 1
    ;;
esac
