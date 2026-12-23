# client: the optional client mod

`client-mod/` is a Fabric mod for the server's Minecraft version; `gg.resona.client` in the plugin is its server half.
Players without it lose nothing but the extras below, and the mod does nothing on servers that do not answer it.

| | Without the mod | With the mod |
|---|---|---|
| World map | `/map`, main menu, at the upper edge | **M**, centred and enlarged (`MapView`), M closes it |
| Skills | F (casting stance), then 1-5 | R Z X C V directly, F swaps hands as in vanilla, whenever a class weapon is held |
| Skill bar | while in the stance | always with a class weapon, labelled with the player's own keys |
| Skill window | 1-5 over an icon puts it on that slot | also the skill keys; **K** opens it |
| Quests, main menu | commands, menus | **J**, **O** |
| Minimap | - | upper right; **N** on/off, **B** zoom |

A key shared with a vanilla action does only the RESONA one: skill keys while a class weapon is held (otherwise the
vanilla action works), screen keys always.

All keys are ordinary key bindings (Options > Controls > RESONA), mouse buttons included.

## Protocol (`resona:client`, raw bytes, `DataOutput` encoding)

To the server: `0` hello (version, mod version, five key names; sent again when a key changes), `1` open (0 map, 1 skills,
2 journal, 3 hub), `2` cast (slot), `3` assign (menu slot, bar slot). To the client: `0` welcome (version), `1` map (HUD
on screen?, class weapon held?, icons with position and, for players, entity id; twice a second when changed).

- A changed message needs a new `VERSION` in `ClientProtocol` and `Wire`. A client with another version stays unlinked
  and plays as without the mod.
- The server trusts nothing: 30 messages a second, key names from a fixed list, and a cast goes through the same
  `SkillService.cast` as the stance. No input during a cutscene, a conversation or a character screen.
- Only what the player's own world map shows is sent. Hidden places are left out until found.

## Minimap

Drawn from the client's loaded chunks into one wrapping 256 px texture: six chunks a tick, each again every three seconds.
Under a roof it shows the floor around the player at twice the scale.
Icons come from the world map's painters: run `python3 tools/pack/client_assets.py` after changing them (needs a built pack).

## Build and test

    cd client-mod && JAVA_HOME=/opt/jdk25 ./gradlew build        # build/libs/resona-client-<version>.jar

`mod: true` under `client:` in a `tools/client/session.py` script starts the QA client with Fabric and this jar.

## Releases and updates

`tools/client/publish_mod.py` publishes `manifest.json`, the mod jar and the installer to the Worker `resona-client`.
At every start the mod (`Updater`) reads the manifest. A higher version for the same Minecraft version is downloaded,
checked by SHA-256 and put next to the running jar; Fabric uses the newest one from the next start, which removes the
old file. To release: raise `version` in `client-mod/build.gradle.kts`, build, run the script. Installations never go
back to a lower version. `client-mod/release.json` (`{"server": "address"}`) is merged into the manifest; the mod then
keeps a "RESONA" entry with that address in the server list and joins it once per start, from the first title screen.
The file is not committed: the repository is public.

The message layout between plugin and mod is not versioned per field: when it changes, publish mod and plugin together.

## Installer (`installer/`)

`installer/build.sh` builds `RESONA-Setup.exe` (Go, no other tools). It adds a "RESONA" installation to the official
launcher (both the normal and the Microsoft Store edition), with its own game folder `%APPDATA%\.resona`, so other
installations and mods stay untouched; everything else in `launcher_profiles.json` is kept and a copy is saved as
`.before-resona` once. Running it again repairs or refreshes the installation. It refuses while the launcher is open,
because the launcher writes its own copy back. Signing in stays with the launcher. A new Minecraft or Fabric version
needs `installer/assets/fabric.json` replaced and a new installer. The exe is not code-signed: Windows SmartScreen warns.

### macOS

`installer/build_mac.py` builds `RESONA-Setup-mac.zip`, a universal app with the same `install.go`; `main_mac.go` asks
and reports in system dialogs. Places: `~/Library/Application Support/minecraft` and, for our game folder,
`~/Library/Application Support/resona`. `installer/mac_test.sh` runs the flow on any system with stand-ins for the
macOS commands. The app is signed ad hoc, not notarized (that needs a paid Apple developer account): after a browser
download macOS blocks the first start until "Open Anyway" in Privacy & Security. `curl -fsSL <worker>/mac.sh | sh` in
Terminal avoids that, because curl does not mark downloads.

## 메뉴 클릭과 O 키
- `MenuClickMixin`: `resona:menu_item` 아이템이 든 창에서는 클릭을 서버에 알리기만 하고 화면에서 먼저 옮기지 않는다. 지연이 있어도 버튼이 커서에 붙지 않는다.
- `FriendsKeyMixin`: 우리 키(O 등)와 겹치는 바닐라 친구 목록 단축키는 무시한다.
- F 는 바닐라 손 바꾸기다. 모드가 없는 플레이어만 F 로 공명 자세(1~5 시전)를 쓴다(다른 키가 없어서).
