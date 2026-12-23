#!/usr/bin/env python3
"""Launch the vanilla Minecraft 26.4 client (offline mode) under Xvfb with Mesa software GL.

Standalone usage (blocks until the client exits):
    python3 tools/client/launch.py --join localhost:25565 --install-pack

Library usage (session.py): ``Client(cfg).start()`` returns a handle with ``.proc``,
``.display``, ``.log_path``; ``.stop()`` shuts the client and Xvfb down.

Everything big lives outside the repo:
    /home/user/mcclient/{client.jar,26.4.json}   client + version manifest
    /home/user/mcclient/libraries, assets_store  filled by tools/client/fetch.py
    /home/user/mcclient/qa-game                  game directory (options.txt, servers.dat, logs, screenshots)
"""
from __future__ import annotations

import argparse
import gzip
import hashlib
import json
import os
import shutil
import signal
import struct
import subprocess
import sys
import time
import uuid
from dataclasses import dataclass, field
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
sys.path.insert(0, str(HERE))
import fetch  # noqa: E402  (same directory)

MC_DIR = Path(os.environ.get("RESONA_MC_DIR", "/home/user/mcclient"))
JAVA = os.environ.get("RESONA_JAVA", "/opt/jdk25/bin/java")
DEFAULT_PACK = REPO / "resourcepack" / "build" / "resona-pack.zip"
PACK_LINK_NAME = "resona-pack.zip"
DATA_VERSION = 5136  # version.json "world_version" inside client.jar 26.4


def offline_uuid(name: str) -> str:
    """Same derivation the server uses for offline players: UUID v3 of 'OfflinePlayer:<name>'."""
    h = bytearray(hashlib.md5(("OfflinePlayer:" + name).encode()).digest())
    h[6] = (h[6] & 0x0F) | 0x30
    h[8] = (h[8] & 0x3F) | 0x80
    return str(uuid.UUID(bytes=bytes(h)))


@dataclass
class ClientConfig:
    username: str = "ResonaQA"
    width: int = 1280
    height: int = 720
    gui_scale: int = 2
    fov: int = 70
    render_distance: int = 4
    max_fps: int = 30
    join: str | None = "localhost:25565"
    install_pack: bool = False
    pack_path: Path = DEFAULT_PACK
    game_dir: Path = MC_DIR / "qa-game"
    display: int = 99
    xvfb: bool = True
    memory_mb: int = 2048
    lang: str = "en_us"
    extra_options: dict = field(default_factory=dict)
    mod: bool = False  # Fabric + client-mod/build/libs (build it first)


# ---------------------------------------------------------------- options.txt

def read_options(path: Path) -> dict:
    opts = {}
    if path.exists():
        for line in path.read_text(encoding="utf-8").splitlines():
            if ":" in line:
                k, v = line.split(":", 1)
                opts[k] = v
    return opts


def write_options(cfg: ClientConfig) -> None:
    path = cfg.game_dir / "options.txt"
    opts = read_options(path)
    packs = ["vanilla"]
    if cfg.install_pack:
        packs.append("file/" + PACK_LINK_NAME)
    opts.update({
        # The DataFixer upgrades options from this version; keep it current so nothing is reset.
        "version": opts.get("version", str(DATA_VERSION)),
        # "custom" stops the fancy/fast preset from overwriting render distance etc. on load.
        "graphicsPreset": "\"custom\"",
        # No Vulkan ICD in the container; skip the failing Vulkan probe.
        "preferredGraphicsBackend": "\"opengl\"",
        "guiScale": str(cfg.gui_scale),
        "fov": str((cfg.fov - 70) / 40.0),  # stored normalised: 0 = 70, 1 = 110, -1 = 30
        "renderDistance": str(cfg.render_distance),
        "simulationDistance": "5",
        "maxFps": str(cfg.max_fps),
        "enableVsync": "false",
        "fullscreen": "false",
        "pauseOnLostFocus": "false",
        "narrator": "0",
        "soundCategory_master": "0.0",
        "soundCategory_music": "0.0",
        "musicToast": "\"never\"",
        "chatVisibility": "0",
        "chatOpacity": "1.0",
        "tutorialStep": "none",
        "onboardAccessibility": "false",
        "onboardingAccessibilityFinished": "true",
        "joinedFirstServer": "true",
        "skipMultiplayerWarning": "true",
        "hideServerAddress": "false",
        "realmsNotifications": "false",
        "allowServerListing": "false",
        "telemetryOptInExtra": "false",
        "lang": cfg.lang,
        "resourcePacks": json.dumps(packs),
        "incompatibleResourcePacks": "[]",
        "darkMojangStudiosBackground": "true",
        "renderClouds": "\"false\"",
        "inGameNotification": "false",
        "sharePresence": "\"none\"",
        "showAutosaveIndicator": "false",
        "menuBackgroundBlurriness": "5",
        "particles": "0",
        "entityShadows": "true",
        "biomeBlendRadius": "0",
        "screenEffectScale": "0.0",
        "fovEffectScale": "0.0",
        "damageTiltStrength": "0.0",
    })
    opts.update({k: str(v) for k, v in cfg.extra_options.items()})
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text("".join(f"{k}:{v}\n" for k, v in opts.items()), encoding="utf-8")


# ---------------------------------------------------------------- servers.dat (uncompressed NBT)

def _nbt_str(s: str) -> bytes:
    b = s.encode("utf-8")
    return struct.pack(">H", len(b)) + b


def write_servers_dat(cfg: ClientConfig) -> None:
    """One server entry with acceptTextures=1 so the server resource pack is auto-accepted."""
    if not cfg.join:
        return
    entry = (b"\x08" + _nbt_str("name") + _nbt_str("Resona QA")
             + b"\x08" + _nbt_str("ip") + _nbt_str(cfg.join)
             + b"\x01" + _nbt_str("acceptTextures") + b"\x01"
             + b"\x00")
    root = (b"\x0a" + _nbt_str("")
            + b"\x09" + _nbt_str("servers") + b"\x0a" + struct.pack(">i", 1) + entry
            + b"\x00")
    (cfg.game_dir / "servers.dat").write_bytes(root)


# ---------------------------------------------------------------- resource pack

def install_pack(cfg: ClientConfig) -> None:
    rp = cfg.game_dir / "resourcepacks"
    rp.mkdir(parents=True, exist_ok=True)
    dst = rp / PACK_LINK_NAME
    if dst.exists() or dst.is_symlink():
        dst.unlink()
    if not cfg.install_pack:
        return
    if not cfg.pack_path.exists():
        raise SystemExit(f"--install-pack: {cfg.pack_path} does not exist (build the pack first)")
    shutil.copy2(cfg.pack_path, dst)


# ---------------------------------------------------------------- Xvfb compatibility patch

GL_BACKEND_CLASS = "com/mojang/renderpearl/backend/opengl/GlBackend.class"
# GlBackend.createWindow(): SDL_GL_SetAttribute(SDL_GL_FRAMEBUFFER_SRGB_CAPABLE=22, 1)
#   bipush 22 ; iconst_1 ; invokestatic #89  ->  bipush 22 ; iconst_0 ; invokestatic #89
SRGB_REQUEST = bytes.fromhex("101604b80059")
SRGB_PATCHED = bytes.fromhex("101603b80059")


def patched_client_jar() -> Path:
    """Xvfb's GLX exposes no sRGB-capable FBConfig, so SDL3 fails with "Couldn't find matching
    GLX visual" and the client aborts (Vulkan has no ICD here either). The game never enables
    GL_FRAMEBUFFER_SRGB on the window framebuffer, so dropping the request is visually lossless.
    Writes /home/user/mcclient/client-qa.jar (signature files stripped); cached by source sha1."""
    import zipfile
    src = MC_DIR / "client.jar"
    dst = MC_DIR / "client-qa.jar"
    stamp = MC_DIR / "client-qa.jar.src-sha1"
    digest = fetch.sha1(src)
    if dst.exists() and stamp.exists() and stamp.read_text().strip() == digest:
        return dst
    tmp = dst.with_suffix(".tmp")
    with zipfile.ZipFile(src) as zin, zipfile.ZipFile(tmp, "w", zipfile.ZIP_DEFLATED) as zout:
        for info in zin.infolist():
            name = info.filename
            if name.startswith("META-INF/") and name.rsplit(".", 1)[-1] in ("SF", "RSA", "DSA", "EC"):
                continue
            data = zin.read(name)
            if name == "META-INF/MANIFEST.MF":
                data = b"Manifest-Version: 1.0\r\n\r\n"  # drop per-entry signature digests
            elif name == GL_BACKEND_CLASS:
                if data.count(SRGB_REQUEST) != 1:
                    raise SystemExit("GlBackend bytecode changed; update SRGB_REQUEST in launch.py")
                data = data.replace(SRGB_REQUEST, SRGB_PATCHED)
            zout.writestr(info, data)
    os.replace(tmp, dst)
    stamp.write_text(digest)
    return dst


# ---------------------------------------------------------------- Fabric + our client mod

FABRIC_PROFILE = "https://meta.fabricmc.net/v2/versions/loader/26.4/0.20.1/profile/json"


def install_mod(cfg: ClientConfig) -> tuple[str, list[str]]:
    """Puts the built client mod into the game directory; returns Fabric's main class and libraries."""
    import urllib.request
    profile = MC_DIR / "fabric-26.4.json"
    if not profile.exists():
        profile.write_bytes(urllib.request.urlopen(FABRIC_PROFILE, timeout=60).read())
    data = json.loads(profile.read_text())
    libs = []
    for lib in data["libraries"]:
        group, name, version = lib["name"].split(":")
        rel = f"{group.replace('.', '/')}/{name}/{version}/{name}-{version}.jar"
        dst = MC_DIR / "libraries" / rel
        if not dst.exists():
            dst.parent.mkdir(parents=True, exist_ok=True)
            dst.write_bytes(urllib.request.urlopen(lib["url"] + rel, timeout=60).read())
        libs.append(str(dst))
    jars = sorted((REPO / "client-mod/build/libs").glob("resona-client-*.jar"), key=lambda f: f.stat().st_mtime)
    if not jars:
        raise SystemExit("client-mod is not built: (cd client-mod && JAVA_HOME=/opt/jdk25 ./gradlew build)")
    mods = cfg.game_dir / "mods"
    mods.mkdir(parents=True, exist_ok=True)
    for old in mods.glob("resona-client-*.jar"):
        old.unlink()
    shutil.copy2(jars[-1], mods)
    return data["mainClass"], libs


# ---------------------------------------------------------------- command line

def build_command(cfg: ClientConfig) -> list[str]:
    version = json.load(open(MC_DIR / "26.4.json"))
    libs = []
    missing = []
    for _, art in fetch.linux_libraries(version):
        p = MC_DIR / "libraries" / art["path"]
        (libs if p.exists() else missing).append(str(p))
    if missing or not (MC_DIR / "assets_store" / "indexes").exists():
        raise SystemExit("client libraries/assets missing: run python3 tools/client/fetch.py first")
    main_class = version["mainClass"]
    if cfg.mod:
        main_class, extra = install_mod(cfg)
        libs = extra + libs
    classpath = ":".join(libs + [str(patched_client_jar())])
    natives = cfg.game_dir / "natives"
    natives.mkdir(parents=True, exist_ok=True)
    subst = {
        "natives_directory": str(natives),
        "launcher_name": "resona-qa",
        "launcher_version": "1.0",
        "classpath": classpath,
        "auth_player_name": cfg.username,
        "version_name": version["id"],
        "game_directory": str(cfg.game_dir),
        "assets_root": str(MC_DIR / "assets_store"),
        "assets_index_name": version["assetIndex"]["id"],
        "auth_uuid": offline_uuid(cfg.username).replace("-", ""),
        "auth_access_token": "0",
        "clientid": "0",
        "auth_xuid": "0",
        "version_type": "release",
        "resolution_width": str(cfg.width),
        "resolution_height": str(cfg.height),
        "quickPlayMultiplayer": cfg.join or "",
    }
    features = {"has_custom_resolution": True, "is_quick_play_multiplayer": bool(cfg.join)}

    def expand(args):
        out = []
        for a in args:
            if isinstance(a, dict):
                ok = True
                for r in a.get("rules", []):
                    if "features" in r:
                        ok = ok and all(features.get(k, False) == v for k, v in r["features"].items())
                    else:
                        ok = ok and fetch.rule_allows([r])
                if not ok:
                    continue
                vals = a["value"] if isinstance(a["value"], list) else [a["value"]]
                out.extend(vals)
            else:
                out.append(a)
        res = []
        for s in out:
            for k, v in subst.items():
                s = s.replace("${" + k + "}", v)
            res.append(s)
        return res

    jvm = [f"-Xmx{cfg.memory_mb}M", f"-Xms{min(cfg.memory_mb, 1024)}M", "-XX:+UseG1GC"]
    jvm += os.environ.get("RESONA_JVM_ARGS", "").split()
    jvm += expand(version["arguments"]["jvm"])
    game = expand(version["arguments"]["game"])
    return [JAVA] + jvm + [main_class] + game


def gl_env(display: int) -> dict:
    env = dict(os.environ)
    env.update({
        "DISPLAY": f":{display}",
        "LIBGL_ALWAYS_SOFTWARE": "1",
        "GALLIUM_DRIVER": "llvmpipe",
        "MESA_GL_VERSION_OVERRIDE": "4.6",
        "MESA_GLSL_VERSION_OVERRIDE": "460",
        "LP_NUM_THREADS": str(max(2, (os.cpu_count() or 4))),
        "vblank_mode": "0",
        "SDL_VIDEODRIVER": "x11",
        "SDL_AUDIODRIVER": "dummy",
        "ALSOFT_DRIVERS": "null",
        "XDG_RUNTIME_DIR": "/tmp/resona-qa-xdg",
    })
    os.makedirs(env["XDG_RUNTIME_DIR"], exist_ok=True)
    return env


class Client:
    def __init__(self, cfg: ClientConfig):
        self.cfg = cfg
        self.proc: subprocess.Popen | None = None
        self.xvfb: subprocess.Popen | None = None
        self.log_path = cfg.game_dir / "qa-client.log"
        self.display = cfg.display

    def prepare(self) -> None:
        self.cfg.game_dir.mkdir(parents=True, exist_ok=True)
        install_pack(self.cfg)
        write_options(self.cfg)
        write_servers_dat(self.cfg)

    def start_xvfb(self) -> None:
        if not self.cfg.xvfb:
            return
        lock = Path(f"/tmp/.X{self.display}-lock")
        if lock.exists():
            try:
                pid = int(lock.read_text().strip())
                os.kill(pid, 0)
                raise SystemExit(f"display :{self.display} already in use (pid {pid}); pass --display N")
            except (ValueError, ProcessLookupError):
                lock.unlink(missing_ok=True)
        self.xvfb = subprocess.Popen(
            ["Xvfb", f":{self.display}", "-screen", "0", f"{self.cfg.width}x{self.cfg.height}x24",
             "-nolisten", "tcp", "-ac", "+extension", "GLX", "+render", "-noreset"],
            stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, start_new_session=True)
        for _ in range(50):
            if Path(f"/tmp/.X11-unix/X{self.display}").exists():
                return
            time.sleep(0.1)
        raise SystemExit("Xvfb did not start")

    def start(self) -> "Client":
        self.prepare()
        self.start_xvfb()
        cmd = build_command(self.cfg)
        self.log_file = open(self.log_path, "w")
        self.proc = subprocess.Popen(cmd, cwd=self.cfg.game_dir, env=gl_env(self.display),
                                     stdout=self.log_file, stderr=subprocess.STDOUT, start_new_session=True)
        self.started_at = time.time()
        return self

    def alive(self) -> bool:
        return self.proc is not None and self.proc.poll() is None

    def stop(self, timeout: float = 20) -> None:
        if self.proc and self.proc.poll() is None:
            self.proc.send_signal(signal.SIGTERM)  # client installs a shutdown hook and saves options
            try:
                self.proc.wait(timeout)
            except subprocess.TimeoutExpired:
                os.killpg(self.proc.pid, signal.SIGKILL)
                self.proc.wait()
        if self.xvfb and self.xvfb.poll() is None:
            self.xvfb.terminate()
            try:
                self.xvfb.wait(5)
            except subprocess.TimeoutExpired:
                self.xvfb.kill()


def add_args(ap: argparse.ArgumentParser) -> None:
    ap.add_argument("--username", default="ResonaQA")
    ap.add_argument("--size", default="1280x720", help="window/screen size, e.g. 1280x720 or 1920x1080")
    ap.add_argument("--gui-scale", type=int, default=2)
    ap.add_argument("--fov", type=int, default=70)
    ap.add_argument("--render-distance", type=int, default=4)
    ap.add_argument("--max-fps", type=int, default=30)
    ap.add_argument("--join", default="localhost:25565", help="server address; 'none' for the title screen")
    ap.add_argument("--install-pack", action="store_true",
                    help="copy resourcepack/build/resona-pack.zip into the client and enable it")
    ap.add_argument("--pack", default=str(DEFAULT_PACK))
    ap.add_argument("--display", type=int, default=99)
    ap.add_argument("--game-dir", default=str(MC_DIR / "qa-game"))
    ap.add_argument("--lang", default="en_us")


def config_from_args(a) -> ClientConfig:
    w, h = (int(x) for x in a.size.lower().split("x"))
    return ClientConfig(username=a.username, width=w, height=h, gui_scale=a.gui_scale, fov=a.fov,
                        render_distance=a.render_distance, max_fps=a.max_fps,
                        join=None if a.join in ("", "none") else a.join, install_pack=a.install_pack,
                        pack_path=Path(a.pack), display=a.display, game_dir=Path(a.game_dir), lang=a.lang)


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    add_args(ap)
    ap.add_argument("--print-command", action="store_true")
    a = ap.parse_args()
    cfg = config_from_args(a)
    if a.print_command:
        print(" ".join(build_command(cfg)))
        return
    c = Client(cfg).start()
    print(f"client pid {c.proc.pid} on :{c.display}, log {c.log_path}")
    try:
        c.proc.wait()
    except KeyboardInterrupt:
        pass
    finally:
        c.stop()


if __name__ == "__main__":
    main()
