# Real-client screenshot harness

Runs the vanilla Minecraft 26.4 client against the local Paper test server inside the container
(Xvfb + Mesa llvmpipe), drives it with scripted input, and saves screenshots. Use it to check
what players actually see: HUD, menus, item icons, tooltips, NPCs.

## One-time setup

```bash
python3 tools/client/fetch.py        # libraries (linux) + ~5.4k asset objects -> /home/user/mcclient (cache, ~35 s)
```

Cache layout (outside the repo): `/home/user/mcclient/{libraries,assets_store}`; game directory
`/home/user/mcclient/qa-game` (options.txt, servers.dat, `qa-client.log`, resourcepacks/).

## Run a script

```bash
python3 tools/client/session.py --script tools/client/scripts/smoke.yml
python3 tools/client/session.py --script tools/client/scripts/hud_1080p.yml
# options: --size 1920x1080  --gui-scale 3  --install-pack yes|no|auto  --pack path.zip
#          --deploy-plugin (copy plugin/build/libs/Resona-*.jar into the server and drop plugins/Resona/content so it
#            is re-extracted from that jar; it does NOT build)
#          --keep-open (leave client+server running after the script; Ctrl+C to stop)
#          --log-lines N (lines of client.log/server.log kept in the output folder, default 400)
#          --lock-timeout S (seconds to wait for the shared server lock, default 900)
```

Output: `resourcepack/build/screens/<name>/NN_<label>.png`, `session.json` (timings, step log),
`client.log`, `server.log` (last 400 lines). On a failing step an `NN_error_state.png` is saved.

What `session.py` does:
1. Takes `/tmp/resona-test-server.lock` with a blocking `flock` (the same lock `tools/test-server.sh` holds), so
   the two never run concurrently. Builds nothing. The lock is released only after `client.log`/`server.log`
   are copied, because the next waiter truncates `qa-session.log`/`qa-client.log` as soon as it starts.
2. Boots `/home/user/server` (`paper.jar --nogui`, log `qa-session.log`), waits for `Done (`,
   `whitelist add ResonaQA` (the test server is whitelisted), then launches the client.
3. Client joins via `--quickPlayMultiplayer localhost:25565`; the session waits for
   `ResonaQA joined the game` (fails fast with the kick reason otherwise) and ops the player.
4. Runs the script steps, then kicks the player, SIGTERMs the client, `stop`s the server, releases the lock.

## Script steps

```yaml
name: my_check
client: {size: 1280x720, gui_scale: 2, install_pack: auto, render_distance: 4, options: {}}
server: {op: true, setup: ["gamemode creative {player}"]}   # setup runs right after join
steps:
  - wait_join: 300                  # required first step
  - wait_world: 180                 # until terrain is drawn and the screen stops changing
  - server: "time set noon"         # console command(s); string or list; {player} -> username
  - chat: "/rpg"                    # T, type, Enter. Unicode (Korean) works.
  - key: e                          # key name or chord: Escape, Return, F3, "F3+d", "shift+e", 1..9
  - type: "text"
  - click: right                    # or {button: left, x: 640, y: 360}
  - mouse: {button: right, state: down}   # press only (e.g. hold to draw a bow while screenshots run); later state: up
  - keystate: {key: shift, state: down}  # hold a key across later steps (sneak + right-click); later state: up
  - move: [8, 8]                    # absolute pointer move; use only while a GUI is open
  - look: [yaw, pitch]              # deterministic camera via server teleport
  - clear_chat                      # F3+D
  - wait: 2
  - wait_log: {source: server, pattern: "regex", timeout: 30, required: false}
  - screenshot: name                # or {name: x, crop: [x0, y0, x1, y1]}
  - f3_snapshot: debug              # F3 on, capture (FPS, chunk stats), F3 off
```

Tips: after opening a GUI, `move: [8, 8]` parks the cursor so no tooltip covers the screen; to
capture a tooltip, `move` onto the slot instead (slot pixel = GUI pixel × gui scale + screen offset).
Do not `move` in-game (relative mouse mode turns the camera); use `look`. Put any world changes
back at the end of a script (the server world is shared with `tools/test-server.sh`).
The flat test world spawns hostile mobs (slimes, pillagers); a survival QA player taking hits makes
the heart row flash or vanish in captures. Use creative for UI-only shots, or remove the specific
mob types near spawn (never `kill @e` without a type filter: plugin NPCs are entities too).

## Resource pack

Until the plugin sends the server pack, `install_pack` copies
`resourcepack/build/resona-pack.zip` to `qa-game/resourcepacks/resona-pack.zip` and enables it in
`options.txt` (`resourcePacks:["vanilla","file/resona-pack.zip"]`). `auto` = only if the zip
exists. `client.log` shows `Reloading ResourceManager: vanilla, vanilla, file/resona-pack.zip`
when it is active. Server-sent packs are auto-accepted: `servers.dat` has the entry with
`acceptTextures: 1`.

## Launching the client by hand

```bash
python3 tools/client/launch.py --join none               # title screen on :99
python3 tools/client/launch.py --join localhost:25565 --install-pack --size 1920x1080 --gui-scale 3
DISPLAY=:99 import -window root shot.png                 # or python: xinput.XInput(99).screenshot(...)
```

`launch.py` writes options.txt each start: GUI scale, FOV, render distance 4, 30 FPS cap, vsync off,
music/master volume 0, narrator off, chat visible, onboarding/accessibility/multiplayer warnings
skipped, `graphicsPreset:"custom"` (otherwise the preset overrides render distance),
`preferredGraphicsBackend:"opengl"`, clouds/particles/screen effects off for stable captures.
Offline identity: username `ResonaQA`, UUID = server offline UUID (`OfflinePlayer:` MD5 v3),
access token `0`. Auth/Realms 401 errors in the client log are expected and harmless.

## Container-specific workarounds (read before debugging)

- **Client jar patch.** 26.4 creates its GL window with SDL3 and requests an sRGB-capable
  framebuffer. Xvfb's GLX has no sRGB FBConfig, so the stock jar aborts with
  `Couldn't find matching GLX visual` (Vulkan also fails: no ICD). `launch.py` builds
  `/home/user/mcclient/client-qa.jar`: one bytecode constant in
  `GlBackend.createWindow` (`SDL_GL_FRAMEBUFFER_SRGB_CAPABLE` 1 -> 0) changed, signature files
  removed. The game never enables `GL_FRAMEBUFFER_SRGB` on the window framebuffer, so output colours
  are unchanged. The title screen therefore says "Minecraft 26.4 (Modded)"; ignore it.
  Rebuilt automatically when client.jar changes; if the byte pattern disappears, launch fails loudly.
- **Input** uses XTest through ctypes (`xinput.py`); xdotool is not installed and not needed.
  Characters missing from the keymap (Hangul etc.) are typed by temporarily binding a spare
  keycode to the Unicode keysym.
- **Performance** (llvmpipe, 4 vCPU): ~19 FPS at 1280x720, ~10 FPS at 1920x1080, render distance 4.
  Server boot ~13 s, client start to join ~14-16 s, terrain settled ~13-24 s after join.
  Keys are held 150 ms so a press always spans at least one frame.
- Stuck processes after a killed session: `pkill -f qa-game/natives; pkill -f 'Xvfb :99'`.
