#!/bin/bash
# RESONA server for macOS: double-click to start. Works in a new folder and in a server folder copied from another
# computer (it keeps the world, settings and player data it finds). First start: Java 25 and Paper are downloaded from
# their makers and kept in this folder. Runs on the bash 3.2 that macOS ships.
cd "$(dirname "$0")" || exit 1

PAPER_URL="https://fill-data.papermc.io/v1/objects/78efd34434bddbce82c796b2a5829ecebe1a7ef96260ecb66d380e0da5c69ddd/paper-26.4-71.jar"
PAPER_SHA="78efd34434bddbce82c796b2a5829ecebe1a7ef96260ecb66d380e0da5c69ddd"

say() { printf '\n%s\n' "$*"; }
fail() { say "$*"; printf '엔터를 누르면 닫힘 '; read -r _; exit 1; }
fetch() { # url target
  curl -fL --retry 3 --progress-bar "$1" -o "$2.part" && mv "$2.part" "$2" || { rm -f "$2.part"; return 1; }
}

printf '\033]0;RESONA 서버\007'
say "RESONA 서버"

ls plugins/Resona-*.jar >/dev/null 2>&1 || fail "plugins 폴더에 Resona 플러그인 파일이 없음. RESONA-Server 폴더 안에서 실행 필요"
if [ "$(ls plugins/Resona-*.jar | wc -l)" -gt 1 ]; then fail "plugins 폴더에 Resona 파일이 여러 개 있음. 최신 하나만 남기고 다시 실행"; fi

# Java 25, only in this folder: nothing is installed on the Mac
case "$(uname -m)" in arm64|aarch64) ARCH=aarch64;; *) ARCH=x64;; esac
java_bin() { find java -type f -path '*/bin/java' 2>/dev/null | head -1; }
JAVA="$(java_bin)"
if [ -z "$JAVA" ] || ! "$JAVA" -version >/dev/null 2>&1; then
  say "Java 내려받는 중 (처음 한 번)"
  rm -rf java java.new; mkdir java.new
  fetch "https://api.adoptium.net/v3/binary/latest/25/ga/${RESONA_OS:-mac}/$ARCH/jre/hotspot/normal/eclipse" java.tar.gz \
    && tar -xzf java.tar.gz -C java.new && mv java.new java || fail "Java를 내려받지 못함. 인터넷 연결을 확인하고 다시 실행"
  rm -f java.tar.gz
  JAVA="$(java_bin)"
  "$JAVA" -version >/dev/null 2>&1 || fail "내려받은 Java가 실행되지 않음. macOS 버전 확인 필요"
fi

JAR=""
for f in paper.jar paper-*.jar server.jar; do [ -f "$f" ] && { JAR="$f"; break; }; done
if [ -z "$JAR" ]; then
  say "서버 프로그램(Paper) 내려받는 중 (처음 한 번)"
  fetch "$PAPER_URL" paper.jar || fail "Paper를 내려받지 못함. 인터넷 연결을 확인하고 다시 실행"
  if [ "$(shasum -a 256 paper.jar | cut -d' ' -f1)" != "$PAPER_SHA" ]; then rm -f paper.jar; fail "내려받은 Paper 파일이 손상됨. 다시 실행"; fi
  JAR=paper.jar
fi

if ! grep -qi '^eula=true' eula.txt 2>/dev/null; then
  say "마인크래프트 서버를 켜려면 Mojang 이용 약관(EULA) 동의 필요"
  echo "https://aka.ms/MinecraftEULA"
  printf '동의하면 y 입력 후 엔터: '; read -r answer
  case "$answer" in y|Y|ㅛ) echo "eula=true" > eula.txt;; *) fail "동의하지 않아 서버를 켜지 않음";; esac
fi

PORT="$(sed -n 's/^server-port=\([0-9]*\).*/\1/p' server.properties 2>/dev/null)"; PORT="${PORT:-25565}"
if lsof -nP -iTCP:"$PORT" -sTCP:LISTEN >/dev/null 2>&1; then fail "서버가 이미 켜져 있거나 다른 프로그램이 $PORT 포트를 사용 중"; fi

# half of the Mac's memory, 2 to 8 GB; RESONA_MEMORY=6 sets it by hand
TOTAL=$(( $(sysctl -n hw.memsize) / 1073741824 ))
MEM="${RESONA_MEMORY:-$(( TOTAL / 2 ))}"
[ "$MEM" -lt 2 ] && MEM=2
[ -z "$RESONA_MEMORY" ] && [ "$MEM" -gt 8 ] && MEM=8

IP="$(ipconfig getifaddr en0 2>/dev/null || ipconfig getifaddr en1 2>/dev/null)"
say "서버 켜는 중 (메모리 ${MEM}GB)"
echo "이 맥에서 접속:         localhost:$PORT"
[ -n "$IP" ] && echo "같은 공유기에서 접속:   $IP:$PORT"
echo "서버 끄기:              이 창에 stop 입력 후 엔터"
echo

# caffeinate keeps the Mac awake while the server runs
caffeinate -is "$JAVA" -Xms"${MEM}"G -Xmx"${MEM}"G -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -XX:+ParallelRefProcEnabled \
  -XX:+DisableExplicitGC -Dfile.encoding=UTF-8 -jar "$JAR" --nogui
CODE=$?
[ $CODE -eq 0 ] && { say "서버 꺼짐. 이 창은 닫아도 됨"; exit 0; }
fail "서버가 오류로 꺼짐 (코드 $CODE). logs/latest.log 파일에 기록"
