#!/bin/sh
# Runs the macOS flow on any system: launcher missing, launcher open, installed, launcher opened.
set -e
cd "$(dirname "$0")"
T=$(mktemp -d); trap 'rm -rf "$T"' EXIT
go build -tags macsim -o "$T/app" .
M="$T/home/Library/Application Support/minecraft"; mkdir -p "$T/bin" "$T/home"
cat > "$T/bin/osascript" <<'S'
#!/bin/sh
shift 2
echo "$1 | $2 | $4 | $5" >> "$T/log"
case "$1" in
*"찾지 못함") mkdir -p "$M"; echo '{"profiles":{"a":{"name":"mine"}},"version":3}' > "$M/launcher_profiles.json"; touch "$T/open";;
*"켜져 있음") rm "$T/open";;
esac
S
printf '#!/bin/sh\ntest -e "$T/open"\n' > "$T/bin/pgrep"
printf '#!/bin/sh\necho 17179869184\n' > "$T/bin/sysctl"
printf '#!/bin/sh\necho "open $*" >> "$T/log"\n' > "$T/bin/open"
chmod +x "$T"/bin/*
export T M; HOME="$T/home" PATH="$T/bin:$PATH" "$T/app"
cat "$T/log"; (cd "$T/home" && find . -type f)
grep -q '"name": "mine"' "$M/launcher_profiles.json"; grep -q 'Application Support/resona' "$M/launcher_profiles.json"; grep -q Xmx4G "$M/launcher_profiles.json"
[ "$(wc -l < "$T/log")" = 5 ]; echo OK
