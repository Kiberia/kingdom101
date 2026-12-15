#!/usr/bin/env bash
# One-shot Kingdom101 launch: Java server + Client2 (Vite).
# Usage: ./scripts/play.sh
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SERVER_PORT="${SERVER_PORT:-8080}"
CLIENT_PORT="${CLIENT_PORT:-5173}"
LOG_DIR="${TMPDIR:-/tmp}/kingdom101"
mkdir -p "$LOG_DIR"

server_up() {
  curl -sf "http://127.0.0.1:${SERVER_PORT}/wsjs/info" >/dev/null 2>&1
}

client_up() {
  curl -sf "http://127.0.0.1:${CLIENT_PORT}/" >/dev/null 2>&1
}

echo "== Kingdom101 =="

if server_up; then
  echo "Server already on :${SERVER_PORT}"
else
  echo "Starting server on :${SERVER_PORT}…"
  (
    cd "$ROOT/Server"
    chmod +x mvnw 2>/dev/null || true
    nohup ./mvnw -q spring-boot:run >"$LOG_DIR/server.log" 2>&1 &
    echo $! >"$LOG_DIR/server.pid"
  )
  for i in $(seq 1 90); do
    if server_up; then
      echo "Server ready."
      break
    fi
    if [[ $i -eq 90 ]]; then
      echo "Server failed to start. See $LOG_DIR/server.log" >&2
      exit 1
    fi
    sleep 1
  done
fi

if [[ ! -d "$ROOT/Client2/node_modules" ]]; then
  echo "Installing Client2 deps…"
  (cd "$ROOT/Client2" && npm install)
fi

if client_up; then
  echo "Client already on :${CLIENT_PORT}"
else
  echo "Starting Client2 on :${CLIENT_PORT}…"
  (
    cd "$ROOT/Client2"
    nohup npm run dev -- --host 0.0.0.0 --port "$CLIENT_PORT" >"$LOG_DIR/client.log" 2>&1 &
    echo $! >"$LOG_DIR/client.pid"
  )
  for i in $(seq 1 45); do
    if client_up; then
      echo "Client ready."
      break
    fi
    if [[ $i -eq 45 ]]; then
      echo "Client failed to start. See $LOG_DIR/client.log" >&2
      exit 1
    fi
    sleep 1
  done
fi

echo
echo "Open  http://127.0.0.1:${CLIENT_PORT}"
echo "Leave «Сервер» empty → Vite proxies /wsjs → :${SERVER_PORT}"
echo "Click «Играть с ботом»."
echo "Logs: $LOG_DIR/server.log  $LOG_DIR/client.log"
