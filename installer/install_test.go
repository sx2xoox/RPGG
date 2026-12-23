package main

import (
	"crypto/sha256"
	"encoding/hex"
	"encoding/json"
	"errors"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"strings"
	"testing"
	"time"
)

const other = `{"profiles":{"abc":{"name":"내 프로필 <1>","type":"custom","lastVersionId":"1.21.4","big":12345678901234567890}},"settings":{"locale":"ko-kr","keep":true},"version":3}`

func setup(t *testing.T, sha string) *installer {
	jar := []byte("jar bytes")
	if sha == "" {
		s := sha256.Sum256(jar)
		sha = hex.EncodeToString(s[:])
	}
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		switch r.URL.Path {
		case "/manifest.json":
			json.NewEncoder(w).Encode(manifest{"1.2.0", "26.4", "mod/resona-client-1.2.0.jar", sha, int64(len(jar))})
		case "/mod/resona-client-1.2.0.jar":
			w.Write(jar)
		default:
			w.WriteHeader(404)
		}
	}))
	t.Cleanup(srv.Close)
	dir := t.TempDir()
	return &installer{minecraft: filepath.Join(dir, ".minecraft"), game: filepath.Join(dir, ".resona"), base: srv.URL + "/",
		memoryGB: 16, now: time.Date(2026, 12, 23, 1, 2, 3, 0, time.UTC)}
}

func read(t *testing.T, p string) string {
	b, err := os.ReadFile(p)
	if err != nil {
		t.Fatal(err)
	}
	return string(b)
}

func TestInstallKeepsWhatWasThere(t *testing.T) {
	in := setup(t, "")
	file := filepath.Join(in.minecraft, profileFiles[0])
	write(file, []byte(other))
	write(filepath.Join(in.minecraft, "options.txt"), []byte("fov:0.5"))
	write(filepath.Join(in.game, "mods", "resona-client-1.0.0.jar"), []byte("old"))
	write(filepath.Join(in.game, "mods", "sodium.jar"), []byte("theirs"))
	if err := in.run(); err != nil {
		t.Fatal(err)
	}
	got := read(t, file)
	for _, want := range []string{`내 프로필 <1>`, `12345678901234567890`, `"keep": true`, `"version": 3`, `"lastVersionId": "fabric-loader-0.20.1-26.4"`, `-Xmx4G`} {
		if !strings.Contains(got, want) && !strings.Contains(strings.ReplaceAll(got, `\u003c1\u003e`, "<1>"), want) {
			t.Errorf("missing %s in %s", want, got[:300])
		}
	}
	if read(t, file+".before-resona") != other {
		t.Error("no faithful backup")
	}
	if exists(filepath.Join(in.game, "mods", "resona-client-1.0.0.jar")) || !exists(filepath.Join(in.game, "mods", "sodium.jar")) {
		t.Error("only our old mod may go")
	}
	if read(t, filepath.Join(in.game, "mods", "resona-client-1.2.0.jar")) != "jar bytes" || read(t, filepath.Join(in.game, "options.txt")) != "fov:0.5" {
		t.Error("mod or options missing")
	}
	if !json.Valid([]byte(read(t, filepath.Join(in.minecraft, "versions", "fabric-loader-0.20.1-26.4", "fabric-loader-0.20.1-26.4.json")))) {
		t.Error("version file")
	}

	// a second run keeps the player's later choices
	var root map[string]map[string]map[string]any
	d := map[string]any{}
	json.Unmarshal([]byte(got), &d)
	d["profiles"].(map[string]any)["resona"].(map[string]any)["javaArgs"] = "-Xmx8G"
	b, _ := json.Marshal(d)
	write(file, b)
	write(filepath.Join(in.game, "options.txt"), []byte("fov:1"))
	if err := in.run(); err != nil {
		t.Fatal(err)
	}
	_ = root
	if !strings.Contains(read(t, file), "-Xmx8G") || read(t, filepath.Join(in.game, "options.txt")) != "fov:1" {
		t.Error("second run overwrote the player's settings")
	}
}

func TestNothingChangesOnFailure(t *testing.T) {
	in := setup(t, "00")
	if err := in.run(); !errors.Is(err, errNoLauncher) {
		t.Fatal(err)
	}
	file := filepath.Join(in.minecraft, profileFiles[1])
	write(file, []byte(other))
	if err := in.run(); !errors.Is(err, errDownload) {
		t.Fatal(err)
	}
	if read(t, file) != other || exists(in.game) {
		t.Error("a failed download must change nothing")
	}
}
