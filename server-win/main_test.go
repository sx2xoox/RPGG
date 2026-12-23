package main

import (
	"os"
	"path/filepath"
	"testing"
)

// Downloads the real Java and Paper: RESONA_ONLINE=1 go test
func TestFirstStartDownloads(t *testing.T) {
	if os.Getenv("RESONA_ONLINE") == "" {
		t.Skip("needs the network")
	}
	t.Chdir(t.TempDir())
	if _, err := findJava(); err == nil {
		t.Log("java runs here")
	}
	if m, _ := filepath.Glob("java/*/bin/java.exe"); len(m) != 1 {
		t.Fatalf("java.exe: %v", m)
	}
	p, err := findPaper()
	if err != nil || p != "paper.jar" {
		t.Fatal(p, err)
	}
	if keep := os.Getenv("RESONA_KEEP"); keep != "" {
		os.Rename("java", filepath.Join(keep, "java"))
		os.Rename("paper.jar", filepath.Join(keep, "paper.jar"))
	}
}

func TestExistingServerIsKept(t *testing.T) {
	t.Chdir(t.TempDir())
	os.WriteFile("paper-26.4-70.jar", nil, 0o644)
	os.WriteFile("server.properties", []byte("motd=mine\nserver-port=25570\n"), 0o644)
	os.WriteFile("eula.txt", []byte("#x\neula=TRUE\n"), 0o644)
	if p, err := findPaper(); err != nil || p != "paper-26.4-70.jar" {
		t.Fatal(p, err)
	}
	if serverPort() != "25570" {
		t.Fatal(serverPort())
	}
	if err := eula(); err != nil {
		t.Fatal(err)
	}
}
