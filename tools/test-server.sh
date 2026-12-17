#!/usr/bin/env bash
# Boots the local Paper 26.4 test server with the freshly built plugin, runs console commands,
# stops it, and prints Resona log lines plus every WARN/ERROR/exception.
#
# Usage: tools/test-server.sh [--fresh] [--wait SECONDS] [command ...]
#   --fresh        delete plugins/Resona data (DB, copied content) before booting
#   --wait N       seconds to keep the server running after commands (default 5)
#   command        console commands executed after startup, in order (e.g. "rpgadmin validate")
# Only one server can run at a time; concurrent callers wait on a lock.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SERVER="${RESONA_SERVER:-/home/user/server}"
JAVA="${RESONA_JAVA:-/opt/jdk25/bin/java}"
FRESH=0; WAIT=5; CMDS=()
while [[ $# -gt 0 ]]; do
  case "$1" in
    --fresh) FRESH=1; shift;;
    --wait) WAIT="$2"; shift 2;;
    *) CMDS+=("$1"); shift;;
  esac
done
exec 9>/tmp/resona-test-server.lock
flock 9
( cd "$ROOT/plugin" && JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew shadowJar -q 2>&1 | grep -v '^Picked' || true )
JAR=$(ls "$ROOT"/plugin/build/libs/Resona-*.jar | head -1)
rm -f "$SERVER"/plugins/Resona-*.jar
cp "$JAR" "$SERVER/plugins/"
# copyDefaults() never overwrites plugins/Resona/content, so drop the stale copy (DB and configs stay)
rm -rf "$SERVER/plugins/Resona/content"
[[ $FRESH == 1 ]] && rm -rf "$SERVER/plugins/Resona"
LOG="$SERVER/test-run.log"
FIFO=$(mktemp -u); mkfifo "$FIFO"
cd "$SERVER"
"$JAVA" -Xms1G -Xmx3G -jar paper.jar --nogui < "$FIFO" > "$LOG" 2>&1 &
PID=$!
exec 8>"$FIFO"
for i in $(seq 1 180); do
  grep -q 'Done (' "$LOG" 2>/dev/null && break
  kill -0 $PID 2>/dev/null || break
  sleep 1
done
for c in "${CMDS[@]:-}"; do [[ -n "$c" ]] && { echo "$c" >&8; sleep 2; }; done
sleep "$WAIT"
echo "stop" >&8
for i in $(seq 1 60); do kill -0 $PID 2>/dev/null || break; sleep 1; done
kill -9 $PID 2>/dev/null || true
exec 8>&-; rm -f "$FIFO"
echo "===== Resona lines ====="
grep -E '\[Resona\]' "$LOG" | sed -E 's/^\[[0-9:]+ //' | head -300
echo "===== WARN/ERROR/Exceptions ====="
grep -nE 'WARN|ERROR|Exception|Caused by|at gg\.resona' "$LOG" | grep -vE 'ViaVersion|ViaBackwards|spark|bStats|ADMINISTRATIVE|ROOT USER|OPENING YOURSELF|root-minecraft|\*\*\*\*|OFFLINE/INSECURE|authenticate usernames|possible to play without|online-mode' | head -200 || true
