"""Custom RESONA mob voices: ``resona:mob.<family>.<event>`` sound events + procedurally made .ogg files.

Custom mobs ride silenced vanilla carriers (MobFactory setSilent) and speak only through the sounds named in
content/mobs/*.yml. Those must never be vanilla mob voices (docs/ARCHITECTURE.md, 리소스팩 규약 "몹 목소리"), so every family
here is synthesised from scratch by gen/mob_voices.py (numpy) and encoded to Ogg Vorbis with ffmpeg.

Encoding needs ffmpeg, which not every machine has, so the encoded files are kept in ``resourcepack/sounds/mob/``
(tracked) together with ``.stamp`` = hash of the generator sources. The build regenerates them only when the
stamp is stale; without ffmpeg a stale cache is a warning and the committed files are used as they are.

    python3 -m gen.mob_sounds [--force] [--wav DIR]   (from tools/pack) regenerate / dump wavs for listening
"""
from __future__ import annotations

import hashlib
import shutil
import subprocess
import zlib
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np

from . import mob_voices, sfx

HERE = Path(__file__).resolve().parent
QUALITY = "2"           # libvorbis -q:a
VERSION = "1"


def _stamp() -> str:
    h = hashlib.sha1(VERSION.encode())
    for f in ("sfx.py", "mob_voices.py", "mob_sounds.py"):
        h.update((HERE / f).read_bytes())
    h.update(f"{sfx.SR}:{QUALITY}".encode())
    return h.hexdigest()


def jobs():
    for fam in sorted(mob_voices.FAMILIES):
        for ev, count in mob_voices.EVENTS.items():
            for v in range(count):
                yield fam, ev, v


def render(fam: str, ev: str, v: int) -> np.ndarray:
    seed = zlib.crc32(f"{fam}/{ev}/{v}".encode())
    rng = np.random.default_rng(seed)
    fn = mob_voices.FAMILIES[fam][0]
    x = fn(ev, v, rng)
    max_len = mob_voices.BOSS_LEN.get(fam, {}).get(ev, mob_voices.MAX_LEN[ev])
    return sfx.master(np.asarray(x, dtype=np.float64), mob_voices.LOUDNESS[ev], max_len=max_len)


def encode(x: np.ndarray, ffmpeg: str) -> bytes:
    cmd = [ffmpeg, "-hide_banner", "-loglevel", "error", "-f", "wav", "-i", "pipe:0", "-c:a", "libvorbis",
           "-q:a", QUALITY, "-ac", "1", "-ar", str(sfx.SR), "-map_metadata", "-1", "-fflags", "+bitexact",
           "-flags:a", "+bitexact", "-f", "ogg", "pipe:1"]
    return subprocess.run(cmd, input=sfx.wav_bytes(x), capture_output=True, check=True).stdout


def _job(args):
    fam, ev, v, ffmpeg = args
    x = render(fam, ev, v)
    return fam, ev, v, encode(x, ffmpeg), float(np.abs(x).max()), len(x) / sfx.SR


def regenerate(cache: Path, ffmpeg: str) -> list:
    tmp = cache.with_name(cache.name + ".tmp")
    if tmp.exists():
        shutil.rmtree(tmp)
    tmp.mkdir(parents=True)
    report = []
    with ProcessPoolExecutor() as ex:
        for fam, ev, v, data, peak, dur in ex.map(_job, [(f, e, v, ffmpeg) for f, e, v in jobs()]):
            p = tmp / fam / f"{ev}{v + 1}.ogg"
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_bytes(data)
            report.append((fam, ev, v, peak, dur, len(data)))
    (tmp / ".stamp").write_text(_stamp() + "\n")
    if cache.exists():
        shutil.rmtree(cache)
    tmp.rename(cache)
    return report


def generate(ctx):
    cache = ctx.rp / "sounds" / "mob"
    stamp_file = cache / ".stamp"
    fresh = stamp_file.exists() and stamp_file.read_text().strip() == _stamp()
    if not fresh:
        ffmpeg = shutil.which("ffmpeg")
        if ffmpeg is None:
            if not cache.exists():
                ctx.error("mob sounds: resourcepack/sounds/mob missing and ffmpeg not found to generate it")
                return
            ctx.warn("mob sounds: generator changed but ffmpeg is missing; using the cached resourcepack/sounds/mob")
        elif getattr(ctx, "check", False):   # --check writes nothing to the tree: render into a temp dir
            import tempfile
            tmpdir = Path(tempfile.mkdtemp(prefix="resona-sounds-"))
            regenerate(tmpdir / "mob", ffmpeg)
            cache = tmpdir / "mob"
        else:
            regenerate(cache, ffmpeg)

    events = {}
    for fam, ev, v in jobs():
        p = cache / fam / f"{ev}{v + 1}.ogg"
        if not p.exists():
            ctx.error(f"mob sounds: missing {p.relative_to(ctx.root)}")
            continue
        ctx.put_bytes(f"assets/resona/sounds/mob/{fam}/{ev}{v + 1}.ogg", p.read_bytes())
        att = mob_voices.FAMILIES[fam][1]
        entry = {"name": f"resona:mob/{fam}/{ev}{v + 1}"}
        if att != 16:
            entry["attenuation_distance"] = att
        events.setdefault(f"mob.{fam}.{ev}", {"sounds": []})["sounds"].append(entry)
    ctx.put_json("assets/resona/sounds.json", {k: events[k] for k in sorted(events)})
    ctx.manifest["sounds"] = sorted(f"resona:{k}" for k in events)


if __name__ == "__main__":
    import argparse
    import sys

    ap = argparse.ArgumentParser()
    ap.add_argument("--force", action="store_true")
    ap.add_argument("--wav", help="also dump .wav files into this directory")
    ap.add_argument("--only", help="family filter (comma separated)")
    a = ap.parse_args()
    root = HERE.parent.parent.parent
    if a.wav:
        out = Path(a.wav)
        only = set(a.only.split(",")) if a.only else None
        for fam, ev, v in jobs():
            if only and fam not in only:
                continue
            x = render(fam, ev, v)
            (out / fam).mkdir(parents=True, exist_ok=True)
            (out / fam / f"{ev}{v + 1}.wav").write_bytes(sfx.wav_bytes(x))
            print(f"{fam}/{ev}{v + 1}: {len(x) / sfx.SR:.2f}s peak {np.abs(x).max():.2f}")
        sys.exit(0)
    cache = root / "resourcepack" / "sounds" / "mob"
    rep = regenerate(cache, shutil.which("ffmpeg") or sys.exit("ffmpeg not found"))
    total = sum(r[5] for r in rep)
    print(f"{len(rep)} files, {total / 1024:.0f} KiB, longest {max(r[4] for r in rep):.2f}s")
