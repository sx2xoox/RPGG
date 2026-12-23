#!/usr/bin/env python3
"""Builds build/RESONA-Setup-mac.zip: a universal (Apple silicon + Intel) app, on any system with Go, Pillow and
rcodesign (`cargo install apple-codesign`; path in RCODESIGN). The signature is ad hoc: it makes the app valid, but it
is not notarized, so macOS asks before the first start."""
import os
import plistlib
import shutil
import struct
import subprocess
import zipfile
from pathlib import Path

from PIL import Image

HERE = Path(__file__).resolve().parent
OUT = HERE / "build"
APP = OUT / "RESONA-Setup.app"
ALIGN = 1 << 14


def fat(slices):
    """The universal container: big-endian header, then each program at a 16 KB boundary."""
    head, body, at = struct.pack(">II", 0xCAFEBABE, len(slices)), b"", ALIGN
    for cpu, sub, data in slices:
        head += struct.pack(">IIIII", cpu, sub, at, len(data), 14)
        body += data + b"\0" * (-len(data) % ALIGN)
        at = ALIGN + len(body)
    return head.ljust(ALIGN, b"\0") + body


def main():
    shutil.rmtree(APP, ignore_errors=True)
    (APP / "Contents/MacOS").mkdir(parents=True)
    (APP / "Contents/Resources").mkdir()
    slices = []
    for arch, cpu, sub in (("amd64", 0x01000007, 3), ("arm64", 0x0100000C, 0)):
        part = OUT / f"mac-{arch}"
        subprocess.run(["go", "build", "-trimpath", "-ldflags", "-s -w", "-o", part, "."], cwd=HERE, check=True,
                       env=os.environ | {"CGO_ENABLED": "0", "GOOS": "darwin", "GOARCH": arch})
        slices.append((cpu, sub, part.read_bytes()))
        part.unlink()
    exe = APP / "Contents/MacOS/RESONA-Setup"
    exe.write_bytes(fat(slices))
    exe.chmod(0o755)
    icon = Image.open(HERE / "assets/icon_profile.png").convert("RGBA")
    icon.resize((1024, 1024), 0).save(APP / "Contents/Resources/icon.icns")
    (APP / "Contents/Info.plist").write_bytes(plistlib.dumps({
        "CFBundleIdentifier": "gg.resona.setup", "CFBundleName": "RESONA", "CFBundleDisplayName": "RESONA 설치",
        "CFBundleExecutable": "RESONA-Setup", "CFBundleIconFile": "icon", "CFBundlePackageType": "APPL",
        "CFBundleShortVersionString": "1.0.0", "CFBundleVersion": "1", "CFBundleInfoDictionaryVersion": "6.0",
        "LSMinimumSystemVersion": "11.0", "LSUIElement": True, "NSHighResolutionCapable": True}))
    subprocess.run([os.environ.get("RCODESIGN", "rcodesign"), "sign", str(APP)], check=True)
    target = OUT / "RESONA-Setup-mac.zip"
    with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for f in sorted(APP.rglob("*")):
            if f.is_file():
                i = zipfile.ZipInfo(str(f.relative_to(OUT)), (2026, 1, 1, 0, 0, 0))
                i.create_system, i.compress_type = 3, zipfile.ZIP_DEFLATED
                i.external_attr = (0o100755 if f == exe else 0o100644) << 16
                z.writestr(i, f.read_bytes())
    print(target, target.stat().st_size)


if __name__ == "__main__":
    main()
