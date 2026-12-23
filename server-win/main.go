// RESONA server for Windows: double-click to start. Works in a new folder and in an existing server folder (it keeps
// the world, settings and player data it finds). First start: Java 25 and Paper are downloaded from their makers and
// kept in this folder; nothing is installed on the computer. The counterpart of server-mac/start.command.
package main

import (
	"archive/zip"
	"bufio"
	"crypto/sha256"
	"encoding/hex"
	"errors"
	"fmt"
	"io"
	"net"
	"net/http"
	"os"
	"os/exec"
	"os/signal"
	"path/filepath"
	"regexp"
	"strconv"
	"strings"
)

const (
	paperURL = "https://fill-data.papermc.io/v1/objects/78efd34434bddbce82c796b2a5829ecebe1a7ef96260ecb66d380e0da5c69ddd/paper-26.4-71.jar"
	paperSHA = "78efd34434bddbce82c796b2a5829ecebe1a7ef96260ecb66d380e0da5c69ddd"
	javaURL  = "https://api.adoptium.net/v3/binary/latest/25/ga/windows/x64/jre/hotspot/normal/eclipse"
	// a new server only; an existing file is never touched
	properties = "motd=RESONA\nonline-mode=true\nspawn-protection=0\n"
)

var in = bufio.NewReader(os.Stdin)

func main() {
	console()
	exe, err := os.Executable()
	if err == nil {
		err = os.Chdir(filepath.Dir(exe))
	}
	if err == nil {
		err = run()
	}
	if err != nil {
		fmt.Printf("\n%s\n\n엔터를 누르면 닫힘 ", err)
		in.ReadString('\n')
		os.Exit(1)
	}
}

func say(format string, a ...any) { fmt.Printf("\n"+format+"\n", a...) }

func run() error {
	say("RESONA 서버")
	jars, _ := filepath.Glob("plugins/Resona-*.jar")
	switch {
	case len(jars) == 0:
		return errors.New("plugins 폴더에 Resona 플러그인 파일이 없음.\n압축을 푼 RESONA-Server 폴더 안에서 실행 필요 (압축 파일 안에서 바로 실행하면 안 됨)")
	case len(jars) > 1:
		return errors.New("plugins 폴더에 Resona 파일이 여러 개 있음. 최신 하나만 남기고 다시 실행")
	}
	java, err := findJava()
	if err != nil {
		return err
	}
	paper, err := findPaper()
	if err != nil {
		return err
	}
	if err := eula(); err != nil {
		return err
	}
	if _, err := os.Stat("server.properties"); errors.Is(err, os.ErrNotExist) {
		if err := os.WriteFile("server.properties", []byte(properties), 0o644); err != nil {
			return fmt.Errorf("이 폴더에 파일을 쓸 수 없음. 바탕 화면이나 문서 폴더로 옮긴 뒤 다시 실행\n%v", err)
		}
	}
	port := serverPort()
	l, err := net.Listen("tcp", ":"+port)
	if err != nil {
		return fmt.Errorf("서버가 이미 켜져 있거나 다른 프로그램이 %s 포트를 사용 중", port)
	}
	l.Close()

	// half of the memory, 2 to 8 GB; RESONA_MEMORY=6 sets it by hand
	mem := min(max(memoryGB()/2, 2), 8)
	if v, err := strconv.Atoi(os.Getenv("RESONA_MEMORY")); err == nil && v > 0 {
		mem = v
	}
	suffix := ""
	if port != "25565" {
		suffix = ":" + port
	}
	say("서버 켜는 중 (메모리 %dGB)", mem)
	fmt.Println("이 컴퓨터에서 접속:     localhost" + suffix)
	if ip := radmin(); ip != "" {
		fmt.Println("친구 접속 (라드민 VPN): " + ip + suffix)
	} else {
		fmt.Println("라드민 VPN 꺼져 있음:   친구를 받으려면 라드민 VPN 켜기")
	}
	fmt.Print("서버 끄기:              이 창에 stop 입력 후 엔터\n\n")

	// Ctrl+C belongs to the server, which saves and stops; an ignored signal would still end this program on Windows
	signal.Notify(make(chan os.Signal, 1), os.Interrupt)
	c := exec.Command(java, fmt.Sprintf("-Xms%dG", mem), fmt.Sprintf("-Xmx%dG", mem), "-XX:+UseG1GC", "-XX:MaxGCPauseMillis=200",
		"-XX:+ParallelRefProcEnabled", "-XX:+DisableExplicitGC", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8",
		"-Dstderr.encoding=UTF-8", "-jar", paper, "--nogui")
	c.Stdin, c.Stdout, c.Stderr = os.Stdin, os.Stdout, os.Stderr
	if err := c.Run(); err != nil {
		return fmt.Errorf("서버가 오류로 꺼짐 (%v). logs\\latest.log 파일에 기록", err)
	}
	say("서버 꺼짐. 엔터를 누르면 창이 닫힘")
	in.ReadString('\n')
	return nil
}

func eula() error {
	if data, err := os.ReadFile("eula.txt"); err == nil && regexp.MustCompile(`(?mi)^eula=true`).Match(data) {
		return nil
	}
	say("마인크래프트 서버를 켜려면 Mojang 이용 약관(EULA) 동의 필요\nhttps://aka.ms/MinecraftEULA")
	fmt.Print("동의하면 y 입력 후 엔터: ")
	answer, _ := in.ReadString('\n')
	switch strings.ToLower(strings.TrimSpace(answer)) {
	case "y", "ㅛ":
		return os.WriteFile("eula.txt", []byte("eula=true\n"), 0o644)
	}
	return errors.New("동의하지 않아 서버를 켜지 않음")
}

// ---------------------------------------------------------------- Java and Paper, only in this folder

func findJava() (string, error) {
	find := func() string {
		m, _ := filepath.Glob("java/*/bin/java.exe")
		if len(m) == 0 {
			return ""
		}
		p, _ := filepath.Abs(m[0])
		if exec.Command(p, "-version").Run() != nil {
			return ""
		}
		return p
	}
	if p := find(); p != "" {
		return p, nil
	}
	say("Java 내려받는 중 (처음 한 번)")
	os.RemoveAll("java")
	defer os.Remove("java.zip")
	if err := fetch(javaURL, "java.zip"); err != nil {
		return "", fmt.Errorf("Java를 내려받지 못함. 인터넷 연결을 확인하고 다시 실행\n%v", err)
	}
	os.RemoveAll("java.new")
	if err := unzip("java.zip", "java.new"); err != nil {
		return "", fmt.Errorf("Java 압축을 풀지 못함. 디스크 공간을 확인하고 다시 실행\n%v", err)
	}
	if err := os.Rename("java.new", "java"); err != nil {
		return "", err
	}
	if p := find(); p != "" {
		return p, nil
	}
	return "", errors.New("내려받은 Java가 실행되지 않음. 64비트 윈도우 10 이상 필요")
}

func findPaper() (string, error) {
	for _, g := range []string{"paper.jar", "paper-*.jar", "server.jar"} {
		if m, _ := filepath.Glob(g); len(m) > 0 {
			return m[len(m)-1], nil
		}
	}
	say("서버 프로그램(Paper) 내려받는 중 (처음 한 번)")
	if err := fetch(paperURL, "paper.jar.new"); err != nil {
		return "", fmt.Errorf("Paper를 내려받지 못함. 인터넷 연결을 확인하고 다시 실행\n%v", err)
	}
	data, err := os.ReadFile("paper.jar.new")
	if sum := sha256.Sum256(data); err != nil || hex.EncodeToString(sum[:]) != paperSHA {
		os.Remove("paper.jar.new")
		return "", errors.New("내려받은 Paper 파일이 손상됨. 다시 실행")
	}
	return "paper.jar", os.Rename("paper.jar.new", "paper.jar")
}

func fetch(url, target string) error {
	r, err := http.Get(url)
	if err != nil {
		return err
	}
	defer r.Body.Close()
	if r.StatusCode != http.StatusOK {
		return errors.New(r.Status)
	}
	f, err := os.Create(target)
	if err != nil {
		return err
	}
	_, err = io.Copy(f, &progress{r: r.Body, size: r.ContentLength, shown: -1})
	fmt.Println()
	if e := f.Close(); err == nil {
		err = e
	}
	if err != nil {
		os.Remove(target)
	}
	return err
}

type progress struct {
	r          io.Reader
	size, done int64
	shown      int64
}

func (p *progress) Read(b []byte) (int, error) {
	n, err := p.r.Read(b)
	p.done += int64(n)
	if p.size > 0 {
		if v := p.done * 100 / p.size; v != p.shown {
			p.shown = v
			fmt.Printf("\r  %3d%%  (%d / %d MB)", v, p.done>>20, p.size>>20)
		}
	}
	return n, err
}

func unzip(file, dir string) error {
	z, err := zip.OpenReader(file)
	if err != nil {
		return err
	}
	defer z.Close()
	for _, e := range z.File {
		if !filepath.IsLocal(e.Name) {
			return fmt.Errorf("unexpected path %q", e.Name)
		}
		p := filepath.Join(dir, e.Name)
		if e.FileInfo().IsDir() {
			continue
		}
		if err := os.MkdirAll(filepath.Dir(p), 0o755); err != nil {
			return err
		}
		if err := extract(e, p); err != nil {
			return err
		}
	}
	return nil
}

func extract(e *zip.File, p string) error {
	r, err := e.Open()
	if err != nil {
		return err
	}
	defer r.Close()
	w, err := os.Create(p)
	if err != nil {
		return err
	}
	if _, err = io.Copy(w, r); err != nil {
		w.Close()
		return err
	}
	return w.Close()
}

// ---------------------------------------------------------------- network

func serverPort() string {
	data, _ := os.ReadFile("server.properties")
	if m := regexp.MustCompile(`(?m)^server-port=(\d+)`).FindSubmatch(data); m != nil {
		return string(m[1])
	}
	return "25565"
}

// radmin finds this computer's address in Radmin VPN, whose network is 26.0.0.0/8.
func radmin() string {
	addrs, _ := net.InterfaceAddrs()
	for _, a := range addrs {
		if n, ok := a.(*net.IPNet); ok {
			if ip := n.IP.To4(); ip != nil && ip[0] == 26 {
				return ip.String()
			}
		}
	}
	return ""
}
