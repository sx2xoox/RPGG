#!/usr/bin/env python3
"""Scripted real-client QA session: test server + vanilla 26.4 client + screenshots.

    python3 tools/client/session.py --script tools/client/scripts/smoke.yml
    python3 tools/client/session.py --script ... --size 1920x1080 --gui-scale 3 --install-pack yes

Flow: take the test-server lock (/tmp/resona-test-server.lock, shared with tools/test-server.sh)
-> boot /home/user/server (nothing is built; the plugin jar already in plugins/ is used)
-> launch the client under Xvfb (tools/client/launch.py) with quick-play join
-> run the script steps -> stop client and server cleanly.
Screenshots land in resourcepack/build/screens/<script name>/NN_<label>.png together with
session.json (timings, step log) and the client/server log tails.

Script format (YAML):
    name: smoke                 # output folder (default: file stem)
    client: {size: 1280x720, gui_scale: 2, install_pack: auto, render_distance: 4}
    server: {op: true, setup: ["gamemode creative ResonaQA"]}   # setup runs after join
    steps:
      - wait_join: 240          # seconds; waits for "<name> joined the game" in the server log
      - wait_world: 90          # waits until the client has rendered terrain (screen settles)
      - server: "time set noon" # console command (string or list); "{player}" -> username
      - chat: "/rpg menu"       # opens chat, types, Enter (commands run as the player)
      - key: e                  # key or chord ("shift+e"); optional {key: e, hold: 0.3}
      - look: [0, 29]           # yaw, pitch (server-side teleport, deterministic camera)
      - clear_chat              # F3+D, removes command feedback before a screenshot
      - type: "hello"
      - click: right            # or {button: left, x: 640, y: 360}
      - move: [640, 360]
      - wait: 2
      - wait_log: {source: client|server, pattern: "regex", timeout: 30}
      - screenshot: hud         # or {name: hud, crop: [x0, y0, x1, y1]}
      - f3_snapshot: debug      # toggles F3, screenshots, toggles back (reads FPS/chunk stats)
"""
from __future__ import annotations

import argparse
import fcntl
import signal
import json
import os
import re
import shutil
import subprocess
import sys
import time
from pathlib import Path

import yaml
from PIL import Image, ImageChops, ImageStat

HERE = Path(__file__).resolve().parent
REPO = HERE.parents[1]
sys.path.insert(0, str(HERE))
import launch  # noqa: E402
from xinput import XInput  # noqa: E402

SERVER_DIR = Path(os.environ.get("RESONA_SERVER", "/home/user/server"))
LOCK_PATH = "/tmp/resona-test-server.lock"
SCREENS = REPO / "resourcepack" / "build" / "screens"


def log(msg: str) -> None:
    print(f"[session {time.strftime('%H:%M:%S')}] {msg}", flush=True)


class LogTail:
    """Incremental reader of a growing log file."""

    def __init__(self, path: Path):
        self.path = path
        self.pos = 0
        self.buf = ""

    def read_new(self) -> str:
        if not self.path.exists():
            return ""
        with open(self.path, "r", errors="replace") as f:
            f.seek(self.pos)
            data = f.read()
            self.pos = f.tell()
        self.buf += data
        return data

    def wait_for(self, pattern: str, timeout: float, alive=lambda: True) -> re.Match | None:
        rx = re.compile(pattern)
        deadline = time.time() + timeout
        while time.time() < deadline:
            self.read_new()
            m = rx.search(self.buf)
            if m:
                self.buf = self.buf[m.end():]
                return m
            if not alive():
                return None
            time.sleep(0.5)
        return None


class Server:
    def __init__(self, java: str, xmx: str = "3G"):
        self.java = java
        self.xmx = xmx
        self.proc: subprocess.Popen | None = None
        self.log_path = SERVER_DIR / "qa-session.log"
        self.tail = LogTail(self.log_path)

    def start(self, timeout: float = 240) -> float:
        timeout = float(os.environ.get("RESONA_BOOT_TIMEOUT", timeout))  # raise on a loaded machine
        t0 = time.time()
        self.log_file = open(self.log_path, "w")
        self.proc = subprocess.Popen([self.java, "-Xms1G", f"-Xmx{self.xmx}", "-jar", "paper.jar", "--nogui"],
                                     cwd=SERVER_DIR, stdin=subprocess.PIPE, stdout=self.log_file,
                                     stderr=subprocess.STDOUT, text=True, start_new_session=True)
        if not self.tail.wait_for(r"Done \(", timeout, self.alive):
            raise RuntimeError(f"server did not finish booting; see {self.log_path}")
        return time.time() - t0

    def alive(self) -> bool:
        return self.proc is not None and self.proc.poll() is None

    def command(self, cmd: str) -> None:
        if not self.alive():
            raise RuntimeError("server is not running")
        self.proc.stdin.write(cmd.lstrip("/") + "\n")
        self.proc.stdin.flush()

    def stop(self, timeout: float = 60) -> None:
        if not self.alive():
            return
        try:
            self.command("stop")
            self.proc.wait(timeout)
        except Exception:  # noqa: BLE001
            pass
        if self.alive():
            self.proc.kill()
            self.proc.wait()


def screen_settled(xi: XInput, timeout: float, min_detail: float = 18.0) -> float | None:
    """Wait until the screen shows a detailed image (not the dirt/loading screen) that has stopped
    changing much between polls. Returns elapsed seconds, or None on timeout."""
    t0 = time.time()
    prev = None
    calm = 0
    while time.time() - t0 < timeout:
        img = Image.open(_grab_tmp(xi)).convert("L").resize((160, 90))
        detail = ImageStat.Stat(img).stddev[0]
        if prev is not None:
            diff = ImageStat.Stat(ImageChops.difference(img, prev)).mean[0]
            calm = calm + 1 if (diff < 3.0 and detail > min_detail) else 0
            if calm >= 2:
                return time.time() - t0
        prev = img
        time.sleep(2.0)
    return None


def _grab_tmp(xi: XInput) -> str:
    p = f"/tmp/resona-qa-probe-{os.getpid()}.png"   # per process: concurrent sessions corrupted one shared file
    xi.screenshot(p)
    return p


class Session:
    def __init__(self, args, script: dict, name: str):
        self.args = args
        self.script = script
        self.name = name
        self.out = SCREENS / name
        self.events: list[dict] = []
        self.shot_index = 0
        self.server: Server | None = None
        self.client: launch.Client | None = None
        self.xi: XInput | None = None
        self.lock_fd = None
        self.t0 = time.time()

    # ---- helpers
    def record(self, kind: str, **kw):
        ev = {"t": round(time.time() - self.t0, 2), "step": kind, **kw}
        self.events.append(ev)
        log(f"{kind} {json.dumps(kw, ensure_ascii=False)}")

    def client_cfg(self) -> launch.ClientConfig:
        c = dict(self.script.get("client") or {})
        a = self.args
        size = a.size or c.get("size", "1280x720")
        w, h = (int(x) for x in str(size).lower().split("x"))
        pack_mode = (a.install_pack or str(c.get("install_pack", "auto"))).lower()
        pack = Path(a.pack or c.get("pack", launch.DEFAULT_PACK))
        if pack_mode in ("yes", "true", "1"):
            install = True
        elif pack_mode == "auto":
            install = pack.exists()
        else:
            install = False
        return launch.ClientConfig(
            username=c.get("username", a.username), width=w, height=h,
            gui_scale=int(a.gui_scale or c.get("gui_scale", 2)), fov=int(c.get("fov", 70)),
            render_distance=int(c.get("render_distance", 4)), max_fps=int(c.get("max_fps", 30)),
            join=c.get("join", "localhost:25565"), install_pack=install, pack_path=pack,
            display=int(a.display), game_dir=Path(c.get("game_dir", launch.MC_DIR / ("qa-game-mod" if c.get("mod") else "qa-game"))),
            mod=bool(c.get("mod", False)),
            lang=c.get("lang", "en_us"), extra_options=c.get("options", {}),
            memory_mb=int(c.get("memory_mb", 2048)))  # client heap; lower it when the box is short of memory

    def acquire_lock(self, timeout: float):
        self.lock_fd = open(LOCK_PATH, "a")
        # Blocking flock (woken by the kernel on release, like tools/test-server.sh) instead of 1 s polling,
        # which lost every hand-off to blocking waiters; SIGALRM enforces the timeout.
        def _expired(*_):
            raise TimeoutError

        previous = signal.signal(signal.SIGALRM, _expired)
        signal.setitimer(signal.ITIMER_REAL, max(1.0, timeout))
        try:
            fcntl.flock(self.lock_fd, fcntl.LOCK_EX)
        except TimeoutError:
            raise RuntimeError("test server lock busy (tools/test-server.sh running?)") from None
        finally:
            signal.setitimer(signal.ITIMER_REAL, 0)
            signal.signal(signal.SIGALRM, previous)

    def deploy_plugin(self):
        """Copy the already-built plugin jar into the server (no build; run gradle first)."""
        jars = sorted((REPO / "plugin" / "build" / "libs").glob("Resona-*.jar"), key=lambda p: p.stat().st_mtime)
        if getattr(self.args, "plugin_jar", None):  # a frozen copy, so a concurrent gradle run cannot swap it
            jars = [Path(self.args.plugin_jar)]
        if not jars:
            raise RuntimeError("--deploy-plugin: no plugin/build/libs/Resona-*.jar (build it first)")
        for old in (SERVER_DIR / "plugins").glob("Resona-*.jar"):
            old.unlink()
        shutil.copy2(jars[-1], SERVER_DIR / "plugins" / jars[-1].name)
        # ContentManager.copyDefaults() never overwrites plugins/Resona/content/, so without this the
        # server keeps running whatever content was extracted the last time the folder was created.
        # The folder is only a copy of the jar's content/ (DB, zone and module configs are kept).
        shutil.rmtree(SERVER_DIR / "plugins" / "Resona" / "content", ignore_errors=True)
        self.record("deploy_plugin", jar=jars[-1].name, content="refreshed from jar")

    # ---- steps
    def shot(self, label: str, crop=None):
        self.shot_index += 1
        path = self.out / f"{self.shot_index:02d}_{label}.png"
        self.xi.screenshot(str(path), crop=tuple(crop) if crop else None)
        self.record("screenshot", path=str(path.relative_to(REPO)))

    def run_step(self, step):
        if isinstance(step, str):
            step = {step: None}
        (kind, val), = step.items()
        cfg = self.client.cfg
        if kind == "wait":
            time.sleep(float(val))
        elif kind == "wait_join":
            name = re.escape(cfg.username)
            # "logged in with entity id" too: plugins may replace the vanilla join broadcast (RESONA JoinService)
            pat = (rf"{name} joined the game|{name}\[.*\] logged in with entity id"
                   rf"|{name} \(/[^)]*\) lost connection: (?P<reason>.*)")
            m = self.server.tail.wait_for(pat, float(val or 240), lambda: self.client.alive())
            if not m or m.group("reason"):
                raise RuntimeError("client did not join the server: "
                                   + (m.group("reason") if m else "timeout (see client.log)"))
            self.timings["time_to_join_s"] = round(time.time() - self.client.started_at, 1)
            self.record("joined", seconds=self.timings["time_to_join_s"])
            self.xi.move(cfg.width // 2, cfg.height // 2)
            for cmd in (["op " + cfg.username] if (self.script.get("server") or {}).get("op", True) else []) \
                    + list((self.script.get("server") or {}).get("setup", [])):
                self.server.command(cmd)
                time.sleep(0.5)
        elif kind == "wait_world":
            el = screen_settled(self.xi, float(val or 120))
            self.timings["world_settle_s"] = None if el is None else round(el, 1)
            self.record("world", settled_after_s=self.timings["world_settle_s"])
        elif kind == "server":
            for c in ([val] if isinstance(val, str) else val):
                c = c.replace("{player}", cfg.username)
                self.server.command(c)
                self.record("server", cmd=c)
                time.sleep(0.4)
        elif kind == "chat":
            self.xi.key("t", hold=0.15)
            time.sleep(0.8)
            self.xi.type_text(str(val).replace("{player}", cfg.username))
            time.sleep(0.2)
            self.xi.key("Return", hold=0.15)
            self.record("chat", text=val)
            time.sleep(0.5)
        elif kind == "key":
            if isinstance(val, dict):
                self.xi.key(str(val["key"]), hold=float(val.get("hold", 0.15)))
            else:
                self.xi.key(str(val), hold=0.15)
            self.record("key", key=val)
        elif kind == "look":
            yaw, pitch = val
            self.server.command(f"execute as {cfg.username} at @s run tp @s ~ ~ ~ {yaw} {pitch}")
            self.record("look", yaw=yaw, pitch=pitch)
            time.sleep(1.0)
        elif kind == "clear_chat":
            self.xi.key("F3+d", hold=0.15)  # vanilla debug chord: clear chat history
            self.record("clear_chat")
            time.sleep(0.5)
        elif kind == "type":
            self.xi.type_text(str(val))
        elif kind == "click":
            if isinstance(val, dict):
                self.xi.click(val.get("button", "left"), val.get("x"), val.get("y"), hold=float(val.get("hold", 0.15)))
            else:
                self.xi.click(val or "left", hold=0.15)
            self.record("click", spec=val)
        elif kind == "move":
            self.xi.move(int(val[0]), int(val[1]))
        elif kind == "mouse":
            # press or release a button without the other half, e.g. hold right to draw a bow while screenshots
            # are taken: {mouse: {button: right, state: down}} ... {mouse: {button: right, state: up}}
            self.xi.button(val.get("button", "left"), str(val.get("state", "down")) == "down")
            self.record("mouse", spec=val)
        elif kind == "keystate":
            # hold a key across later steps, e.g. sneak while right-clicking: {keystate: {key: shift, state: down}}
            if str(val.get("state", "down")) == "down":
                self.xi.key_down(str(val["key"]))
            else:
                self.xi.key_up(str(val["key"]))
            self.record("keystate", spec=val)
        elif kind == "wait_log":
            src = self.server.tail if val.get("source", "server") == "server" else self.client_tail
            ok = src.wait_for(val["pattern"], float(val.get("timeout", 30)))
            self.record("wait_log", pattern=val["pattern"], found=bool(ok))
            if not ok and val.get("required", False):
                raise RuntimeError(f"log pattern not found: {val['pattern']}")
        elif kind == "video":
            # {video: name} films the client window until {video: stop} (lossless, next to the screenshots)
            if val == "stop":
                self.film.communicate(b"q", timeout=30)
            else:
                import subprocess
                path = self.out / f"{val}.mkv"
                self.film = subprocess.Popen(
                    ["ffmpeg", "-y", "-loglevel", "error", "-f", "x11grab", "-framerate", "30", "-video_size",
                     f"{cfg.width}x{cfg.height}", "-draw_mouse", "0", "-i", f":{self.client.display}", "-c:v", "libx264",
                     "-preset", "ultrafast", "-qp", "8", str(path)], stdin=subprocess.PIPE)
                time.sleep(1)
            self.record("video", name=val)
        elif kind == "screenshot":
            if isinstance(val, dict):
                self.shot(val["name"], val.get("crop"))
            else:
                self.shot(str(val))
        elif kind == "f3_snapshot":
            self.xi.key("F3", hold=0.15)
            time.sleep(2.5)
            self.shot(str(val or "debug"))
            self.xi.key("F3", hold=0.15)
            time.sleep(0.5)
        else:
            raise ValueError(f"unknown step {kind!r}")

    # ---- main
    def run(self) -> int:
        self.timings: dict = {}
        if self.out.exists():
            shutil.rmtree(self.out)
        self.out.mkdir(parents=True)
        status = "ok"
        err = None
        try:
            log(f"waiting for lock {LOCK_PATH}")
            self.acquire_lock(self.args.lock_timeout)
            need = int(os.environ.get("RESONA_WAIT_MEM_MB", "0"))  # opt-in: on a crowded box, wait for memory first
            for _ in range(int(os.environ.get("RESONA_WAIT_MEM_S", "900")) // 5 if need else 0):
                avail = next(int(l.split()[1]) // 1024 for l in open("/proc/meminfo") if l.startswith("MemAvailable"))
                if avail >= need:
                    break
                time.sleep(5)
            if self.args.deploy_plugin:
                self.deploy_plugin()
            self.server = Server(launch.JAVA, os.environ.get("RESONA_SERVER_XMX", "3G"))  # lower it for a small private copy
            log("booting server")
            self.timings["server_boot_s"] = round(self.server.start(), 1)
            log(f"server up in {self.timings['server_boot_s']}s")
            cfg = self.client_cfg()
            # The test server runs with a whitelist; admit the QA account before it connects.
            self.server.command(f"whitelist add {cfg.username}")
            time.sleep(0.5)
            log(f"launching client {cfg.width}x{cfg.height} gui {cfg.gui_scale} pack={cfg.install_pack}")
            self.client = launch.Client(cfg).start()
            self.client_tail = LogTail(self.client.log_path)
            # separate readers for the disconnect watch, so it never eats lines that wait_log / wait_join need
            self.watch = (LogTail(self.client.log_path), LogTail(self.server.log_path))
            self.xi = XInput(self.client.display)
            for step in self.script.get("steps", []):
                if not self.client.alive():
                    raise RuntimeError("client exited unexpectedly (see qa-client.log)")
                self.check_connected()
                self.run_step(step)
        except Exception as e:  # noqa: BLE001
            status = "error"
            err = f"{type(e).__name__}: {e}"
            log("ERROR " + err)
            if self.xi:
                try:
                    self.shot("error_state")
                except Exception:  # noqa: BLE001
                    pass
        finally:
            if self.args.keep_open and status == "ok":
                log("--keep-open: press Ctrl+C to shut down")
                try:
                    while self.client.alive():
                        time.sleep(1)
                except KeyboardInterrupt:
                    pass
            self.shutdown()
        summary = {"script": self.name, "status": status, "error": err, "timings": self.timings,
                   "events": self.events}
        (self.out / "session.json").write_text(json.dumps(summary, indent=2, ensure_ascii=False))
        for src, dst in ((self.client.log_path if self.client else None, "client.log"),
                         (self.server.log_path if self.server else None, "server.log")):
            if src and Path(src).exists():
                lines = Path(src).read_text(errors="replace").splitlines()
                (self.out / dst).write_text("\n".join(lines[-max(1, self.args.log_lines):]) + "\n")
        # release only now: the next waiter truncates qa-session.log / qa-client.log as soon as it gets the lock
        self.release_lock()
        log(f"{status}: {len([e for e in self.events if e['step'] == 'screenshot'])} screenshots in {self.out}")
        return 0 if status == "ok" else 1

    DISCONNECT = re.compile(r"Client disconnected with reason: (?P<c>.*)|(?P<n>\S+) lost connection: (?P<s>.*)")

    def check_connected(self):
        """A client that dropped off the server keeps running on its 'connection lost' screen: stop the script
        there instead of screenshotting that screen for every remaining step."""
        name = self.client.cfg.username
        for tail in self.watch:
            tail.read_new()
            for m in self.DISCONNECT.finditer(tail.buf):
                if m.group("n") not in (None, name):
                    continue
                reason = (m.group("c") or m.group("s") or "").strip()
                if "QA session finished" not in reason:
                    raise RuntimeError(f"client disconnected: {reason or 'no reason'}")
            tail.buf = tail.buf[-2000:]

    def release_lock(self):
        if self.lock_fd:
            fcntl.flock(self.lock_fd, fcntl.LOCK_UN)
            self.lock_fd.close()
            self.lock_fd = None

    def shutdown(self):
        try:
            if self.server and self.server.alive() and self.client:
                self.server.command(f"kick {self.client.cfg.username} QA session finished")
                time.sleep(1.5)
        except Exception:  # noqa: BLE001
            pass
        if self.xi:
            self.xi.close()
        if self.client:
            self.client.stop()
        if self.server:
            self.server.stop()


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--script", required=True)
    ap.add_argument("--size", help="override client size, e.g. 1920x1080")
    ap.add_argument("--gui-scale", type=int)
    ap.add_argument("--install-pack", choices=["yes", "no", "auto"],
                    help="install resourcepack/build/resona-pack.zip into the client (default: script or auto)")
    ap.add_argument("--pack", help="pack zip to install (default resourcepack/build/resona-pack.zip)")
    ap.add_argument("--username", default="ResonaQA")
    ap.add_argument("--display", default=99)
    ap.add_argument("--lock-timeout", type=float, default=900)
    ap.add_argument("--deploy-plugin", action="store_true",
                    help="copy plugin/build/libs/Resona-*.jar into the server first (does not build)")
    ap.add_argument("--plugin-jar", help="with --deploy-plugin: deploy this jar instead of the newest build output "
                    "(pair it with --pack from the same build)")
    ap.add_argument("--log-lines", type=int, default=400, help="lines of client/server log kept in the output folder")
    ap.add_argument("--keep-open", action="store_true", help="leave everything running after the script")
    a = ap.parse_args()
    script_path = Path(a.script)
    script = yaml.safe_load(script_path.read_text()) or {}
    name = script.get("name") or script_path.stem
    sys.exit(Session(a, script, name).run())


if __name__ == "__main__":
    main()
