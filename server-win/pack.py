#!/usr/bin/env python3
"""Packs the Windows server package: build/RESONA-Server-windows.zip (starter, readme, plugin).

    server-win/pack.py [plugin jar]     default: the jar of gradlew shadowJar

Needs Go. The address in the readme comes from client-mod/release.json (not committed).
"""
import json
import os
import subprocess
import sys
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
ROOT, FOLDER = HERE.parent, "RESONA-Server"


def main():
    jar = Path(sys.argv[1]) if len(sys.argv) > 1 else next((ROOT / "plugin/build/libs").glob("Resona-*.jar"))
    subprocess.run(["go", "run", "github.com/tc-hib/go-winres@v0.3.3", "make", "--in", "winres/winres.json", "--arch", "amd64", "--out", "rsrc"],
                   cwd=HERE, check=True)
    (HERE / "build").mkdir(exist_ok=True)
    subprocess.run(["go", "build", "-trimpath", "-ldflags", "-s -w", "-o", "build/start.exe", "."], cwd=HERE, check=True,
                   env={**os.environ, "GOOS": "windows", "GOARCH": "amd64", "CGO_ENABLED": "0"})
    conf = ROOT / "client-mod/release.json"
    address = json.loads(conf.read_text()).get("server") if conf.exists() else None
    readme = (HERE / "README.txt").read_text().replace("@ADDRESS@", f"\n   지금 유저용 런처에 들어 있는 주소: {address}" if address else "")
    out = HERE / "build/RESONA-Server-windows.zip"
    with zipfile.ZipFile(out, "w", zipfile.ZIP_DEFLATED) as z:
        for name, data in (("서버 켜기.exe", (HERE / "build/start.exe").read_bytes()),
                           ("읽어주세요.txt", b"\xef\xbb\xbf" + readme.replace("\n", "\r\n").encode()),
                           ("plugins/Resona-0.1.0.jar", jar.read_bytes())):
            i = zipfile.ZipInfo(f"{FOLDER}/{name}", (2026, 1, 1, 0, 0, 0))
            i.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(i, data)
    print(out, out.stat().st_size)


if __name__ == "__main__":
    main()
