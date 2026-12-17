#!/usr/bin/env python3
"""Download the 26.4 client's libraries (linux) and assets into a cache outside the repo.

Usage: python3 tools/client/fetch.py [--mc-dir /home/user/mcclient] [--jobs 16]
Idempotent: files whose sha1 already matches are skipped.
"""
import argparse, hashlib, json, os, sys, urllib.request
from concurrent.futures import ThreadPoolExecutor

UA = {"User-Agent": "resona-qa-harness/1.0"}


def sha1(path):
    h = hashlib.sha1()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def fetch(url, dest, want_sha1=None, retries=4):
    if os.path.exists(dest) and (want_sha1 is None or sha1(dest) == want_sha1):
        return False
    os.makedirs(os.path.dirname(dest), exist_ok=True)
    last = None
    for _ in range(retries):
        try:
            tmp = dest + ".part"
            with urllib.request.urlopen(urllib.request.Request(url, headers=UA), timeout=60) as r, open(tmp, "wb") as f:
                while True:
                    b = r.read(1 << 16)
                    if not b:
                        break
                    f.write(b)
            if want_sha1 and sha1(tmp) != want_sha1:
                raise IOError(f"sha1 mismatch for {url}")
            os.replace(tmp, dest)
            return True
        except Exception as e:  # noqa: BLE001 - retry any transport error
            last = e
    raise RuntimeError(f"failed {url}: {last}")


def rule_allows(rules, os_name="linux"):
    if not rules:
        return True
    allowed = False
    for r in rules:
        if "features" in r:
            continue
        o = r.get("os")
        match = o is None or (o.get("name") in (None, os_name) and o.get("arch") in (None, "x86_64", "amd64"))
        if match:
            allowed = r["action"] == "allow"
    return allowed


def linux_libraries(version):
    for lib in version["libraries"]:
        if not rule_allows(lib.get("rules")):
            continue
        art = lib.get("downloads", {}).get("artifact")
        if art:
            yield lib["name"], art


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--mc-dir", default="/home/user/mcclient")
    ap.add_argument("--jobs", type=int, default=16)
    a = ap.parse_args()
    mc = a.mc_dir
    version = json.load(open(os.path.join(mc, "26.4.json")))

    jobs = []
    for name, art in linux_libraries(version):
        jobs.append((art["url"], os.path.join(mc, "libraries", art["path"]), art["sha1"]))

    ai = version["assetIndex"]
    idx_path = os.path.join(mc, "assets_store", "indexes", ai["id"] + ".json")
    fetch(ai["url"], idx_path, ai["sha1"])
    objects = json.load(open(idx_path))["objects"]
    for _, o in objects.items():
        h = o["hash"]
        jobs.append((f"https://resources.download.minecraft.net/{h[:2]}/{h}",
                     os.path.join(mc, "assets_store", "objects", h[:2], h), h))

    done = new = 0
    with ThreadPoolExecutor(a.jobs) as ex:
        for changed in ex.map(lambda j: fetch(*j), jobs):
            done += 1
            new += bool(changed)
            if done % 500 == 0:
                print(f"  {done}/{len(jobs)} ({new} downloaded)", flush=True)
    print(f"ok: {len(jobs)} files present, {new} downloaded this run")


if __name__ == "__main__":
    sys.exit(main())
