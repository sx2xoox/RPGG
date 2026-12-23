#!/usr/bin/env python3
"""Publishes the client mod and the Windows installer (Worker `resona-client`).

    /manifest.json       what the mod (Updater) and the installer read: version, minecraft, file, sha256, server
    /mod/<jar>           the mod
    /RESONA-Setup.exe, /RESONA-Setup-mac.zip   the installers, when built (installer/build)
    /mac.sh              for Terminal: fetches the zip and opens the app; nothing for Gatekeeper to stop

Raise `version` in client-mod/build.gradle.kts first: installations only fetch a higher version. The server address
comes from client-mod/release.json. Needs the same Cloudflare access as tools/pack/publish_mirror.py.
"""
import hashlib
import json
import re
import sys
import time
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "tools/pack"))
import publish_mirror as cf  # noqa: E402

NAME = "resona-client"
MAC_SH = """#!/bin/sh
set -e
d=$(mktemp -d)
curl -fsSL https://%s/RESONA-Setup-mac.zip -o "$d/app.zip"
ditto -xk "$d/app.zip" "$d"
open "$d/RESONA-Setup.app"
"""
JS = """
%(imports)s
const FILES = %(table)s;
export default {
  async fetch(request) {
    const f = FILES[new URL(request.url).pathname];
    if (!f) return new Response("not found", {status: 404});
    if (request.method !== "GET" && request.method !== "HEAD") return new Response("method", {status: 405});
    const headers = {"content-type": f.type, "content-length": String(f.data.byteLength), "cache-control": f.cache};
    if (f.save) headers["content-disposition"] = "attachment; filename=" + f.save;
    return new Response(request.method === "HEAD" ? null : f.data, {headers});
  }
};
"""


def release():
    gradle = (ROOT / "client-mod/build.gradle.kts").read_text()
    version = re.search(r'^version = "([^"]+)"', gradle, re.M)[1]
    minecraft = re.search(r'val minecraft = "([^"]+)"', gradle)[1]
    jar = ROOT / f"client-mod/build/libs/resona-client-{version}.jar"
    if not jar.exists():
        sys.exit(f"{jar} is missing: build client-mod first")
    data = jar.read_bytes()
    manifest = {"version": version, "minecraft": minecraft, "file": f"mod/{jar.name}",
                "sha256": hashlib.sha256(data).hexdigest(), "size": len(data)}
    conf = ROOT / "client-mod/release.json"
    if conf.exists():
        manifest.update(json.loads(conf.read_text()))
    return manifest, data


def main():
    manifest, jar = release()
    files = [("/manifest.json", json.dumps(manifest).encode(), "application/json", "no-store", ""),
             ("/" + manifest["file"], jar, "application/java-archive", "public, max-age=31536000, immutable", "")]
    exe = ROOT / "installer/build/RESONA-Setup.exe"
    if exe.exists():
        files.append(("/RESONA-Setup.exe", exe.read_bytes(), "application/octet-stream", "no-cache", exe.name))
    mac = ROOT / "installer/build/RESONA-Setup-mac.zip"
    acc = cf.account_id()
    sub = (cf.request("GET", f"/accounts/{acc}/workers/subdomain").get("result") or {}).get("subdomain")
    if mac.exists():
        files += [("/RESONA-Setup-mac.zip", mac.read_bytes(), "application/zip", "no-cache", mac.name),
                  ("/mac.sh", (MAC_SH % f"{NAME}.{sub}.workers.dev").encode(), "text/plain; charset=utf-8", "no-cache", "")]
    if "server" not in manifest:
        print("note: no server address in client-mod/release.json, the server list entry is left out")
    parts, imports, table = [], [], []
    for i, (path, data, ctype, cache, save) in enumerate(files):
        parts.append((f"f{i}.bin", f"f{i}.bin", "application/octet-stream", data))
        imports.append(f'import f{i} from "./f{i}.bin";')
        table.append(f"{json.dumps(path)}: {{data: f{i}, type: {json.dumps(ctype)}, cache: {json.dumps(cache)}, save: {json.dumps(save)}}}")
    cf.upload(acc, NAME, JS % {"imports": "\n".join(imports), "table": "{" + ", ".join(table) + "}"}, parts, [])
    cf.request("POST", f"/accounts/{acc}/workers/scripts/{NAME}/subdomain", {"enabled": True, "previews_enabled": False})
    left = {p: d for p, d, *_ in files}
    for _ in range(15):
        for path in list(left):
            url = f"https://{NAME}.{sub}.workers.dev{path}"
            try:
                got = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "resona-client"}), timeout=60).read()
                if got == left[path]:
                    print("published", url, len(got))
                    del left[path]
            except OSError as e:
                err = e
        if not left:
            return
        time.sleep(4)
    sys.exit(f"not served yet: {list(left)}")


if __name__ == "__main__":
    main()
