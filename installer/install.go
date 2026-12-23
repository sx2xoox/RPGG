// RESONA installer: adds a "RESONA" installation (Fabric + our client mod) to the official Minecraft Launcher.
// Signing in stays entirely with the launcher; this program never sees an account.
package main

import (
	"crypto/sha256"
	_ "embed"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"io"
	"net/http"
	"os"
	"path/filepath"
	"strings"
	"time"
)

const (
	releases  = "https://resona-client.pixlab.workers.dev/"
	profileID = "resona"
	modPrefix = "resona-client-"
	maxMod    = 20 << 20
)

var (
	//go:embed assets/fabric.json
	fabricJSON []byte
	//go:embed assets/icon_profile.png
	iconPNG []byte

	errNoLauncher = errors.New("no launcher_profiles.json: the launcher is not installed or was never started")
	errDownload   = errors.New("download failed")
)

// The official launcher keeps its installations in one of these, the second for the Microsoft Store edition.
var profileFiles = []string{"launcher_profiles.json", "launcher_profiles_microsoft_store.json"}

type manifest struct {
	Version   string `json:"version"`
	Minecraft string `json:"minecraft"`
	File      string `json:"file"`
	SHA256    string `json:"sha256"`
	Size      int64  `json:"size"`
}

type installer struct {
	minecraft string // %APPDATA%\.minecraft
	game      string // %APPDATA%\.resona: own mods, options and server list; other installations stay untouched
	base      string
	memoryGB  int
	now       time.Time
	progress  func(percent int)
}

func (in *installer) step(p int) {
	if in.progress != nil {
		in.progress(p)
	}
}

func (in *installer) run() error {
	var files []string
	for _, f := range profileFiles {
		if p := filepath.Join(in.minecraft, f); exists(p) {
			files = append(files, p)
		}
	}
	if len(files) == 0 {
		return errNoLauncher
	}
	in.step(5)

	m, err := in.manifest()
	if err != nil {
		return err
	}
	var fabric struct {
		ID           string `json:"id"`
		InheritsFrom string `json:"inheritsFrom"`
	}
	if err := json.Unmarshal(fabricJSON, &fabric); err != nil {
		return err
	}
	if m.Minecraft != fabric.InheritsFrom {
		return fmt.Errorf("this installer is for Minecraft %s, the release needs %s: download the installer again", fabric.InheritsFrom, m.Minecraft)
	}
	in.step(10)

	mod, err := in.fetch(m.File, m.Size, 10, 80)
	if err != nil {
		return err
	}
	if sum := sha256.Sum256(mod); hex.EncodeToString(sum[:]) != m.SHA256 {
		return fmt.Errorf("%w: checksum of %s does not match", errDownload, m.File)
	}

	version := filepath.Join(in.minecraft, "versions", fabric.ID)
	if err := write(filepath.Join(version, fabric.ID+".json"), fabricJSON); err != nil {
		return err
	}
	mods := filepath.Join(in.game, "mods")
	name := modPrefix + m.Version + ".jar"
	if err := write(filepath.Join(mods, name), mod); err != nil {
		return err
	}
	old, _ := filepath.Glob(filepath.Join(mods, modPrefix+"*.jar"))
	for _, f := range old {
		if filepath.Base(f) != name {
			os.Remove(f) // a leftover is harmless: Fabric takes the newest
		}
	}
	in.step(88)

	// a first install starts with the player's own video, sound and key settings
	if from, to := filepath.Join(in.minecraft, "options.txt"), filepath.Join(in.game, "options.txt"); exists(from) && !exists(to) {
		if data, err := os.ReadFile(from); err == nil {
			if err := write(to, data); err != nil {
				return err
			}
		}
	}
	in.step(92)

	for _, f := range files {
		if err := in.addProfile(f, fabric.ID); err != nil {
			return fmt.Errorf("%s: %w", filepath.Base(f), err)
		}
	}
	in.step(100)
	return nil
}

// addProfile adds or refreshes our installation and leaves everything else in the file as it was.
func (in *installer) addProfile(file, version string) error {
	data, err := os.ReadFile(file)
	if err != nil {
		return err
	}
	root := map[string]json.RawMessage{}
	if err := json.Unmarshal(data, &root); err != nil {
		return err
	}
	profiles := map[string]json.RawMessage{}
	if raw, ok := root["profiles"]; ok && string(raw) != "null" {
		if err := json.Unmarshal(raw, &profiles); err != nil {
			return err
		}
	}
	ours := map[string]any{}
	if raw, ok := profiles[profileID]; ok {
		if err := json.Unmarshal(raw, &ours); err != nil {
			ours = map[string]any{}
		}
	}
	stamp := in.now.UTC().Format("2006-01-02T15:04:05.000Z")
	if _, ok := ours["created"]; !ok {
		ours["created"] = stamp
		if in.memoryGB >= 8 { // the launcher's own default is 2 GB; a later choice of the player stays
			ours["javaArgs"] = "-Xmx4G -XX:+UseG1GC"
		}
	}
	ours["name"] = "RESONA"
	ours["type"] = "custom"
	ours["icon"] = "data:image/png;base64," + base64.StdEncoding.EncodeToString(iconPNG)
	ours["lastUsed"] = stamp // the launcher preselects the installation used last
	ours["lastVersionId"] = version
	ours["gameDir"] = in.game

	if profiles[profileID], err = marshal(ours); err != nil {
		return err
	}
	if root["profiles"], err = marshal(profiles); err != nil {
		return err
	}
	out, err := json.MarshalIndent(root, "", "  ")
	if err != nil {
		return err
	}
	if backup := file + ".before-resona"; !exists(backup) {
		if err := write(backup, data); err != nil {
			return err
		}
	}
	return write(file, out)
}

func (in *installer) manifest() (manifest, error) {
	var m manifest
	data, err := in.fetch("manifest.json", 0, 0, 0)
	if err != nil {
		return m, err
	}
	if err := json.Unmarshal(data, &m); err != nil {
		return m, fmt.Errorf("%w: %v", errDownload, err)
	}
	if m.Version == "" || strings.ContainsAny(m.Version, `/\:`) {
		return m, fmt.Errorf("%w: unexpected version %q", errDownload, m.Version)
	}
	return m, nil
}

func (in *installer) fetch(file string, size int64, from, to int) ([]byte, error) {
	req, err := http.NewRequest("GET", in.base+file, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("User-Agent", "resona-installer")
	r, err := (&http.Client{Timeout: 3 * time.Minute}).Do(req)
	if err != nil {
		return nil, fmt.Errorf("%w: %v", errDownload, err)
	}
	defer r.Body.Close()
	if r.StatusCode != http.StatusOK {
		return nil, fmt.Errorf("%w: %s: %s", errDownload, file, r.Status)
	}
	var out []byte
	buf := make([]byte, 64<<10)
	for {
		n, err := r.Body.Read(buf)
		out = append(out, buf[:n]...)
		if len(out) > maxMod {
			return nil, fmt.Errorf("%w: %s is too large", errDownload, file)
		}
		if size > 0 {
			in.step(from + int(int64(to-from)*min(int64(len(out)), size)/size))
		}
		if err == io.EOF {
			return out, nil
		}
		if err != nil {
			return nil, fmt.Errorf("%w: %v", errDownload, err)
		}
	}
}

// marshal keeps <, > and & readable, like the launcher does.
func marshal(v any) (json.RawMessage, error) {
	var b strings.Builder
	e := json.NewEncoder(&b)
	e.SetEscapeHTML(false)
	err := e.Encode(v)
	return json.RawMessage(strings.TrimSpace(b.String())), err
}

func exists(p string) bool {
	_, err := os.Stat(p)
	return err == nil
}

// write replaces a file in one step, so a crash cannot leave half a launcher_profiles.json behind.
func write(p string, data []byte) error {
	if err := os.MkdirAll(filepath.Dir(p), 0o755); err != nil {
		return err
	}
	tmp := p + ".resona-tmp"
	if err := os.WriteFile(tmp, data, 0o644); err != nil {
		return err
	}
	if err := os.Rename(tmp, p); err != nil {
		os.Remove(tmp)
		return err
	}
	return nil
}
