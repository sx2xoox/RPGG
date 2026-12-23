#!/bin/sh
# Builds build/RESONA-Setup.exe on any system with Go. Window art: tools/installer_art.py.
set -e
cd "$(dirname "$0")"
go run github.com/tc-hib/go-winres@v0.3.3 make --in winres/winres.json --arch amd64 --out rsrc
CGO_ENABLED=0 GOOS=windows GOARCH=amd64 go build -trimpath -ldflags "-s -w -H windowsgui" -o build/RESONA-Setup.exe .
ls -l build/RESONA-Setup.exe
