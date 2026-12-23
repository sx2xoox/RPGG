# macOS server package (`server-mac/`)

`start.command` (shipped as "서버 켜기.command") starts the server with a double-click. It downloads Java 25 (Adoptium) and
Paper 26.4 (pinned build, SHA-256 checked) into its own folder on the first start, asks for the EULA, picks half of the
memory (2 to 8 GB, `RESONA_MEMORY` overrides), refuses a port in use and keeps the Mac awake. An existing server folder
works the same: a `paper.jar`, `paper-*.jar` or `server.jar` that is there is used.

`publish.py` packs and publishes it together with the plugin jar. `install.sh` creates `~/RESONA-Server`, or on an
existing one replaces only the starter and the plugin (the update). When Paper is upgraded, change the two `PAPER_`
lines. Trial on Linux: `RESONA_OS=linux` and stand-ins for `caffeinate`, `sysctl`, `ipconfig` and `lsof` on the PATH.
