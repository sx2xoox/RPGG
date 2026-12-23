//go:build darwin || macsim

// The macOS app: the same installation, asked and reported in system dialogs. The tag macsim builds it anywhere, so
// the flow can be tested with stand-ins for osascript, pgrep, sysctl and open on the PATH.
package main

import (
	"errors"
	"os"
	"os/exec"
	"path/filepath"
	"strconv"
	"strings"
	"time"
)

// Texts are passed as arguments, never pasted into the script. Cancelling makes osascript fail.
const dialogScript = `on run argv
	activate
	set iconFile to POSIX file (item 3 of argv)
	if (count of argv) is 5 then
		display dialog (item 1 of argv) & return & return & (item 2 of argv) with title "RESONA" buttons {item 4 of argv, item 5 of argv} default button 2 cancel button 1 with icon iconFile
	else
		display dialog (item 1 of argv) & return & return & (item 2 of argv) with title "RESONA" buttons {item 4 of argv} default button 1 with icon iconFile
	end if
end run`

func main() {
	exe, _ := os.Executable()
	icon := filepath.Join(filepath.Dir(filepath.Dir(exe)), "Resources", "icon.icns")
	ask := func(title, text string, buttons ...string) bool {
		args := append([]string{"-e", dialogScript, title, text, icon}, buttons...)
		cmd := exec.Command("osascript", args...)
		cmd.Env = append(os.Environ(), "LANG=ko_KR.UTF-8") // an app started from Finder has no locale
		return cmd.Run() == nil
	}
	if !ask("RESONA 전용 모드 설치", "마인크래프트 런처에 RESONA 프로필 추가", "취소", "설치") {
		return
	}
	for {
		title, text := attempt()
		if title == "" {
			break
		}
		if !ask(title, text, "닫기", "다시 시도") {
			return
		}
	}
	if ask("설치 완료", "런처에서 RESONA 프로필을 고르고 플레이", "닫기", "런처 열기") {
		if exec.Command("open", "-a", "Minecraft").Run() != nil {
			ask("런처를 열지 못함", "마인크래프트 런처를 직접 열고 RESONA 프로필로 플레이", "닫기")
		}
	}
}

// attempt installs once; a title means it did not work.
func attempt() (title, text string) {
	// it writes its own copy of the installations back when it closes
	if exec.Command("pgrep", "-f", "Minecraft.app/Contents/|minecraft/launcher/launcher").Run() == nil {
		return "마인크래프트 런처가 켜져 있음", "런처를 완전히 끈 뒤(⌘Q) 다시 시도"
	}
	home, err := os.UserHomeDir()
	if err == nil {
		err = installMac(home)
	}
	switch {
	case err == nil:
		return "", ""
	case errors.Is(err, errNoLauncher):
		return "마인크래프트 런처를 찾지 못함", "공식 런처를 설치하고 한 번 실행한 뒤 다시 시도"
	case errors.Is(err, errDownload):
		title, text = "내려받기 실패", "인터넷 연결을 확인한 뒤 다시 시도"
	default:
		title, text = "설치하지 못함", "자세한 내용은 ~/Library/Logs/RESONA-Setup.log 파일에 기록"
	}
	line := time.Now().Format(time.DateTime) + " " + err.Error() + "\n"
	write(filepath.Join(home, "Library", "Logs", "RESONA-Setup.log"), []byte(line))
	return title, text
}

func installMac(home string) error {
	support := filepath.Join(home, "Library", "Application Support")
	base := releases
	if b := os.Getenv("RESONA_RELEASES"); b != "" { // tests
		base = b
	}
	out, _ := exec.Command("sysctl", "-n", "hw.memsize").Output()
	bytes, _ := strconv.ParseInt(strings.TrimSpace(string(out)), 10, 64)
	in := &installer{minecraft: filepath.Join(support, "minecraft"), game: filepath.Join(support, "resona"),
		base: base, memoryGB: int(bytes >> 30), now: time.Now()}
	return in.run()
}
