# Windows server package (`server-win/`)

"서버 켜기.exe" (Go, `main.go`) starts the server with a double-click, in a new folder or in an existing server folder.
First start: Java 25 (Adoptium) and Paper 26.4 (pinned build, SHA-256 checked) go into that folder, and it asks for the
EULA. Memory is half of the computer's, 2 to 8 GB (`RESONA_MEMORY` overrides). A port in use is refused. It prints the
computer's Radmin VPN address (26.x) for friends. Existing worlds, settings and Paper jars are used as they are.

`pack.py` builds `build/RESONA-Server-windows.zip` with the plugin jar. When Paper is upgraded, change `paperURL` and
`paperSHA`. Tests: `go test`; `RESONA_ONLINE=1 go test` also downloads the real Java and Paper. Wine runs the starter up to
Java's first network call, which Wine itself crashes on; the server on Windows cannot be tried there.
