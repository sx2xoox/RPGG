#!/usr/bin/env python3
"""Uploads the built RESONA pack to the Cloudflare Workers mirror (https://resona-pack.<subdomain>.workers.dev).

Players then download the pack from Cloudflare instead of the server's own pack port, so nobody has to open
or forward port 26565. The plugin only offers the mirror after checking that it serves exactly the pack the
jar carries (same sha1 path, same size); otherwise it falls back to its embedded HTTP server.

A running server keeps offering the pack of the jar it was started with, so the last KEEP packs stay online:
publishing a new one must not take the pack away from servers that have not been updated yet.

How it is served: the zip is split into chunks of at most CHUNK bytes, each stored as a data module in its
own Worker (resona-pack-<sha1 start>-c0, -c1, ...). tools/pack/mirror.json (committed) lists the packs online. The front Worker `resona-pack` answers GET/HEAD
/resona-pack/<sha1>.zip by streaming the chunks in order through service bindings, with the full
Content-Length. Workers only (no R2/KV/Pages asset upload needed).

Usage: python3 tools/pack/publish_mirror.py [--zip plugin/src/main/resources/pack/resona-pack.zip]
Needs CLOUDFLARE_API_TOKEN (Workers Scripts: Edit) or the agent proxy that injects it, and
CLOUDFLARE_ACCOUNT_ID unless exactly one account is visible. Run it after every pack build that ships.
"""
import argparse
import hashlib
import json
import os
import sys
import time
import urllib.error
import urllib.request
import uuid
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
API = "https://api.cloudflare.com/client/v4"
KEEP = 4
LIST = ROOT / "tools/pack/mirror.json"
PATH_PREFIX = "resona-pack"  # must match host.path in modules/pack.yml
FRONT = "resona-pack"
CHUNK = 9 * 1024 * 1024  # stays under the 10 MB Worker size limit
COMPAT = "2025-01-01"


def request(method, url, body=None, ctype="application/json"):
    data = body if isinstance(body, (bytes, type(None))) else json.dumps(body).encode()
    req = urllib.request.Request(API + url, method=method, data=data, headers={
        "Content-Type": ctype,
        "Authorization": "Bearer " + os.environ.get("CLOUDFLARE_API_TOKEN", "x")})
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            return json.load(r)
    except urllib.error.HTTPError as e:
        try:
            return json.load(e)
        except Exception:
            return {"success": False, "errors": [str(e)]}


def multipart(parts):
    """parts: list of (name, filename, content_type, bytes)."""
    b = uuid.uuid4().hex
    out = bytearray()
    for name, filename, ctype, data in parts:
        out += f"--{b}\r\nContent-Disposition: form-data; name=\"{name}\"; filename=\"{filename}\"\r\n" \
               f"Content-Type: {ctype}\r\n\r\n".encode()
        out += data + b"\r\n"
    out += f"--{b}--\r\n".encode()
    return bytes(out), f"multipart/form-data; boundary={b}"


def upload(acc, name, js, extra_parts, bindings):
    meta = {"main_module": "index.js", "compatibility_date": COMPAT, "bindings": bindings}
    parts = [("metadata", "metadata.json", "application/json", json.dumps(meta).encode()),
             ("index.js", "index.js", "application/javascript+module", js.encode())] + extra_parts
    body, ctype = multipart(parts)
    res = request("PUT", f"/accounts/{acc}/workers/scripts/{name}", body, ctype)
    if not res.get("success"):
        sys.exit(f"upload {name} failed: {res.get('errors')}")


def account_id():
    acc = os.environ.get("CLOUDFLARE_ACCOUNT_ID")
    if acc:
        return acc
    res = request("GET", "/accounts").get("result") or []
    if len(res) != 1:
        sys.exit("set CLOUDFLARE_ACCOUNT_ID (found %d accounts)" % len(res))
    return res[0]["id"]


FRONT_JS = """
const PACKS = %(packs)s;
export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const pack = PACKS[url.pathname];
    if (!pack) return new Response("not found", {status: 404});
    if (request.method !== "GET" && request.method !== "HEAD") return new Response("method", {status: 405});
    const headers = {"content-type": "application/zip", "content-length": String(pack.size),
                     "cache-control": "public, max-age=31536000, immutable, no-transform", "etag": '"' + pack.sha1 + '"'};
    if (request.method === "HEAD") return new Response(null, {headers});
    const {readable, writable} = new FixedLengthStream(pack.size);
    (async () => {
      for (let i = 0; i < pack.count; i++) {
        const r = await env["P" + pack.slot + "C" + i].fetch("https://chunk/");
        await r.body.pipeTo(writable, {preventClose: i < pack.count - 1});
      }
    })().catch(e => writable.abort(e));
    return new Response(readable, {headers});
  }
};
"""

CHUNK_JS = """
import data from "./chunk.bin";
export default { fetch() { return new Response(data, {headers: {"content-type": "application/octet-stream"}}); } };
"""


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--zip", default=str(ROOT / "plugin/src/main/resources/pack/resona-pack.zip"))
    ap.add_argument("--older", action="store_true", help="put an earlier pack back online, behind the current ones")
    a = ap.parse_args()
    data = Path(a.zip).read_bytes()
    sha1 = hashlib.sha1(data).hexdigest()
    acc = account_id()
    chunks = [data[i:i + CHUNK] for i in range(0, len(data), CHUNK)]
    for i, c in enumerate(chunks):
        upload(acc, f"{FRONT}-{sha1[:8]}-c{i}", CHUNK_JS, [("chunk.bin", "chunk.bin", "application/octet-stream", c)], [])
    known = json.loads(LIST.read_text()) if LIST.exists() else []
    online = [{"sha1": sha1, "size": len(data), "count": len(chunks)}] + [k for k in known if k["sha1"] != sha1]
    if a.older:
        online = online[1:] + online[:1]
    online, dropped = online[:KEEP], online[KEEP:]
    path = f"/{PATH_PREFIX}/{sha1}.zip"
    js = FRONT_JS % {"packs": json.dumps({f"/{PATH_PREFIX}/{k['sha1']}.zip": {**k, "slot": n} for n, k in enumerate(online)})}
    upload(acc, FRONT, js, [], [{"type": "service", "name": f"P{n}C{i}", "service": f"{FRONT}-{k['sha1'][:8]}-c{i}"}
                                for n, k in enumerate(online) for i in range(k["count"])])
    LIST.write_text(json.dumps(online, indent=1) + "\n")
    for k in dropped:
        for i in range(k["count"]):
            request("DELETE", f"/accounts/{acc}/workers/scripts/{FRONT}-{k['sha1'][:8]}-c{i}")
    request("POST", f"/accounts/{acc}/workers/scripts/{FRONT}/subdomain", {"enabled": True, "previews_enabled": False})
    sub = (request("GET", f"/accounts/{acc}/workers/subdomain").get("result") or {}).get("subdomain")
    url = f"https://{FRONT}.{sub}.workers.dev{path}"
    # Verify the public copy byte for byte (the route can take a few seconds to appear).
    for attempt in range(12):
        try:
            # Cloudflare's bot rules refuse the default Python-urllib agent; Minecraft and Java clients pass.
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "RESONA-pack-publish/1"}),
                                        timeout=60) as r:
                got = r.read()
            if hashlib.sha1(got).hexdigest() == sha1:
                print("published", url, len(data), "bytes in", len(chunks), "chunk(s); verified")
                return
            print("mirror served a different file, retrying")
        except Exception as e:
            print("mirror not ready yet:", e)
        time.sleep(5)
    sys.exit("published but could not verify " + url)


if __name__ == "__main__":
    main()
