#!/usr/bin/env python3
"""Packs and publishes the macOS server package (Workers `resona-mac*`), under a path that is only known by its link:

    /<key>/RESONA-Server-mac.zip   the folder: starter, readme, server.properties, plugin
    /<key>/install.sh              for Terminal: puts it in ~/RESONA-Server; on an existing one it only replaces
                                   the starter and the plugin, so it is also the update

The key is kept in server-mac/build/key (not committed): the same links stay valid for updates. Pass it as the first
argument on another machine. Needs the plugin jar (gradlew shadowJar) and the access of tools/pack/publish_mirror.py.
"""
import json
import secrets
import sys
import time
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools/pack"))
import publish_mirror as cf  # noqa: E402

HERE, NAME, FOLDER, START = ROOT / "server-mac", "resona-mac", "RESONA-Server", "서버 켜기.command"
INSTALL = """#!/bin/bash
set -e
D="$HOME/RESONA-Server"
T="$(mktemp -d)"
echo "RESONA 서버 내려받는 중"
curl -fL --progress-bar "%s" -o "$T/s.zip"
ditto -xk "$T/s.zip" "$T"
if [ -d "$D" ]; then
  mkdir -p "$D/plugins"
  rm -f "$D"/plugins/Resona-*.jar
  cp "$T"/RESONA-Server/plugins/Resona-*.jar "$D/plugins/"
  cp "$T"/RESONA-Server/*.command "$T"/RESONA-Server/*.txt "$D/"
else
  mv "$T/RESONA-Server" "$D"
fi
rm -rf "$T"
open "$D"
echo "준비 완료. 열린 폴더에서 \\"서버 켜기.command\\" 더블클릭"
"""
FRONT = """
const SIZE = %(size)d, COUNT = %(count)d, KEY = %(key)s, INSTALL = %(install)s;
export default {
  async fetch(request, env) {
    const path = new URL(request.url).pathname;
    if (path === "/" + KEY + "/install.sh")
      return new Response(INSTALL, {headers: {"content-type": "text/plain; charset=utf-8", "cache-control": "no-cache"}});
    if (path !== "/" + KEY + "/RESONA-Server-mac.zip") return new Response("not found", {status: 404});
    const headers = {"content-type": "application/zip", "content-length": String(SIZE), "cache-control": "no-cache, no-transform",
                     "content-disposition": "attachment; filename=RESONA-Server-mac.zip"};
    if (request.method === "HEAD") return new Response(null, {headers});
    const {readable, writable} = new FixedLengthStream(SIZE);
    (async () => {
      for (let i = 0; i < COUNT; i++) {
        const r = await env["C" + i].fetch("https://chunk/");
        await r.body.pipeTo(writable, {preventClose: i < COUNT - 1});
      }
    })().catch(e => writable.abort(e));
    return new Response(readable, {headers});
  }
};
"""


def pack():
    jar, = (ROOT / "plugin/build/libs").glob("Resona-*.jar")
    out = HERE / "build/RESONA-Server-mac.zip"
    out.parent.mkdir(exist_ok=True)
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        for name, data, mode in ((START, (HERE / "start.command").read_bytes(), 0o755),
                                 ("읽어주세요.txt", (HERE / "README.txt").read_bytes(), 0o644),
                                 ("server.properties", b"motd=RESONA\nonline-mode=true\nspawn-protection=0\n", 0o644),
                                 (f"plugins/{jar.name}", jar.read_bytes(), 0o644)):
            i = zipfile.ZipInfo(f"{FOLDER}/{name}", (2026, 1, 1, 0, 0, 0))
            i.create_system, i.compress_type, i.external_attr = 3, zipfile.ZIP_DEFLATED, (0o100000 | mode) << 16
            z.writestr(i, data)
    return out


def main():
    out = pack()
    if "--pack" in sys.argv:
        return print(out, out.stat().st_size)
    keyfile = HERE / "build/key"
    key = sys.argv[1] if len(sys.argv) > 1 else keyfile.read_text().strip() if keyfile.exists() else secrets.token_hex(8)
    keyfile.write_text(key)
    data, acc = out.read_bytes(), cf.account_id()
    chunks = [data[i:i + cf.CHUNK] for i in range(0, len(data), cf.CHUNK)]
    for i, c in enumerate(chunks):
        cf.upload(acc, f"{NAME}-c{i}", cf.CHUNK_JS, [("chunk.bin", "chunk.bin", "application/octet-stream", c)], [])
    sub = (cf.request("GET", f"/accounts/{acc}/workers/subdomain").get("result") or {}).get("subdomain")
    base = f"https://{NAME}.{sub}.workers.dev/{key}/"
    cf.upload(acc, NAME, FRONT % {"size": len(data), "count": len(chunks), "key": json.dumps(key),
                                  "install": json.dumps(INSTALL % (base + "RESONA-Server-mac.zip"))}, [],
              [{"type": "service", "name": f"C{i}", "service": f"{NAME}-c{i}"} for i in range(len(chunks))])
    cf.request("POST", f"/accounts/{acc}/workers/scripts/{NAME}/subdomain", {"enabled": True, "previews_enabled": False})
    for _ in range(12):
        try:
            got = urllib.request.urlopen(urllib.request.Request(base + "RESONA-Server-mac.zip", headers={"User-Agent": "resona"}), timeout=60).read()
            if got == data:
                return print("published", base + "install.sh", base + "RESONA-Server-mac.zip", len(data))
        except OSError as e:
            print("not ready yet:", e)
        time.sleep(5)
    sys.exit("not served correctly")


if __name__ == "__main__":
    main()
