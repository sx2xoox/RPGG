package main

import (
	"bytes"
	"embed"
	"errors"
	"image"
	"image/png"
	"os"
	"os/exec"
	"path/filepath"
	"runtime"
	"strings"
	"syscall"
	"time"
	"unsafe"
)

// Window pictures from tools/installer_art.py, 320 x 200 each; button and bar places as in there.
//
//go:embed assets/*.png
var art embed.FS

const (
	artW, artH             = 320, 200
	btnX, btnY, btnW, btnH = 90, 138, 140, 26
	barX, barY, barW, barH = 60, 147, 200, 8
)

var (
	user32   = syscall.NewLazyDLL("user32.dll")
	gdi32    = syscall.NewLazyDLL("gdi32.dll")
	kernel32 = syscall.NewLazyDLL("kernel32.dll")

	pDefWindowProc    = user32.NewProc("DefWindowProcW")
	pInvalidateRect   = user32.NewProc("InvalidateRect")
	pPostMessage      = user32.NewProc("PostMessageW")
	pStretchDIBits    = gdi32.NewProc("StretchDIBits")
	pSetStretchBlt    = gdi32.NewProc("SetStretchBltMode")
	pGetSystemMetrics = user32.NewProc("GetSystemMetrics")
)

const (
	wmDestroy, wmPaint, wmEraseBkgnd, wmMouseMove, wmLButtonUp, wmKeyDown, wmUpdate = 0x2, 0xF, 0x14, 0x200, 0x202, 0x100, 0x8001
)

type picture struct{ pix []byte } // bottom-up BGRX

type window struct {
	hwnd     uintptr
	scale    int
	pictures map[string]picture
	state    string
	hover    bool
	percent  int
	next     chan func() // changes from the installing goroutine, applied on the window's thread
}

var win = &window{state: "ready", pictures: map[string]picture{}, next: make(chan func(), 256)}

func load() {
	files, _ := art.ReadDir("assets")
	for _, f := range files {
		if strings.HasPrefix(f.Name(), "icon") {
			continue
		}
		data, _ := art.ReadFile("assets/" + f.Name())
		img, err := png.Decode(bytes.NewReader(data))
		if err != nil {
			panic(err)
		}
		win.pictures[strings.TrimSuffix(f.Name(), ".png")] = convert(img)
	}
}

func convert(img image.Image) picture {
	pix := make([]byte, artW*artH*4)
	for y := 0; y < artH; y++ {
		for x := 0; x < artW; x++ {
			r, g, b, _ := img.At(x, y).RGBA()
			i := ((artH-1-y)*artW + x) * 4
			pix[i], pix[i+1], pix[i+2] = byte(b>>8), byte(g>>8), byte(r>>8)
		}
	}
	return picture{pix}
}

func (w *window) paint(dc uintptr) {
	name := w.state
	if w.hover && w.state != "work" {
		name += "_hover"
	}
	p := w.pictures[name]
	if w.state == "work" {
		p = picture{bytes.Clone(p.pix)}
		for y := barY; y < barY+barH; y++ {
			for x := barX; x < barX+barW*w.percent/100; x++ {
				c := [3]byte{0x4E, 0xA8, 0xE8} // gold, lit from above
				if y == barY {
					c = [3]byte{0x9A, 0xDC, 0xFF}
				} else if y >= barY+barH-2 {
					c = [3]byte{0x2C, 0x74, 0xB4}
				}
				copy(p.pix[((artH-1-y)*artW+x)*4:], c[:])
			}
		}
	}
	info := struct {
		size         uint32
		w, h         int32
		planes, bits uint16
		rest         [6]uint32
	}{size: 40, w: artW, h: artH, planes: 1, bits: 32}
	pSetStretchBlt.Call(dc, 3) // whole pixels, no smoothing
	pStretchDIBits.Call(dc, 0, 0, uintptr(artW*w.scale), uintptr(artH*w.scale), 0, 0, artW, artH,
		uintptr(unsafe.Pointer(&p.pix[0])), uintptr(unsafe.Pointer(&info)), 0, 0x00CC0020)
	runtime.KeepAlive(p.pix)
}

func (w *window) redraw() { pInvalidateRect.Call(w.hwnd, 0, 0) }

// later runs f on the window's thread.
func (w *window) later(f func()) {
	w.next <- f
	pPostMessage.Call(w.hwnd, wmUpdate, 0, 0)
}

func (w *window) onButton(lp uintptr) bool {
	x, y := int(int16(lp))/w.scale, int(int16(lp>>16))/w.scale
	return x >= btnX && x < btnX+btnW && y >= btnY && y < btnY+btnH
}

func (w *window) press() {
	if w.state == "work" {
		return
	}
	if w.state == "done" {
		if openLauncher() == nil {
			user32.NewProc("PostQuitMessage").Call(0)
		}
		return
	}
	if launcherRunning() { // it writes its own copy of the installations back when it closes
		w.state = "running"
		w.redraw()
		return
	}
	w.state, w.percent = "work", 0
	w.redraw()
	go func() {
		err := install(func(p int) { w.later(func() { w.percent = p }) })
		time.Sleep(300 * time.Millisecond) // let the full bar be seen
		w.later(func() {
			switch {
			case err == nil:
				w.state = "done"
			case errors.Is(err, errNoLauncher):
				w.state = "missing"
			case errors.Is(err, errDownload):
				w.state = "offline"
			default:
				w.state = "failed"
			}
		})
	}()
}

func install(progress func(int)) error {
	roaming := os.Getenv("APPDATA")
	base := releases
	if b := os.Getenv("RESONA_RELEASES"); b != "" { // tests
		base = b
	}
	in := &installer{minecraft: filepath.Join(roaming, ".minecraft"), game: filepath.Join(roaming, ".resona"),
		base: base, memoryGB: memoryGB(), now: time.Now(), progress: progress}
	err := in.run()
	if err != nil {
		line := time.Now().Format(time.DateTime) + " " + err.Error() + "\r\n"
		os.WriteFile(filepath.Join(os.TempDir(), "RESONA-Setup.log"), []byte(line), 0o644)
	}
	return err
}

func wndProc(hwnd, msg, wp, lp uintptr) uintptr {
	w := win
	switch msg {
	case wmPaint:
		var ps [128]byte
		dc, _, _ := user32.NewProc("BeginPaint").Call(hwnd, uintptr(unsafe.Pointer(&ps)))
		w.paint(dc)
		user32.NewProc("EndPaint").Call(hwnd, uintptr(unsafe.Pointer(&ps)))
		return 0
	case wmEraseBkgnd:
		return 1
	case wmMouseMove:
		if on := w.onButton(lp); on != w.hover {
			w.hover = on
			w.redraw()
		}
		return 0
	case wmLButtonUp:
		if w.onButton(lp) {
			w.press()
		}
		return 0
	case wmKeyDown:
		if wp == 0x0D || wp == 0x20 { // Enter, Space
			w.press()
		}
		return 0
	case wmUpdate:
		for {
			select {
			case f := <-w.next:
				f()
				continue
			default:
			}
			break
		}
		w.redraw()
		return 0
	case wmDestroy:
		user32.NewProc("PostQuitMessage").Call(0)
		return 0
	}
	r, _, _ := pDefWindowProc.Call(hwnd, msg, wp, lp)
	return r
}

func metric(i uintptr) int {
	r, _, _ := pGetSystemMetrics.Call(i)
	return int(int32(r))
}

func main() {
	runtime.LockOSThread()
	load()
	user32.NewProc("SetProcessDPIAware").Call()
	dc, _, _ := user32.NewProc("GetDC").Call(0)
	dpi, _, _ := gdi32.NewProc("GetDeviceCaps").Call(dc, 88)
	user32.NewProc("ReleaseDC").Call(0, dc)
	sw, sh := metric(0), metric(1)
	win.scale = max(2, min(int(dpi+24)/48, sw*8/10/artW, sh*8/10/artH))

	inst, _, _ := kernel32.NewProc("GetModuleHandleW").Call(0)
	class, _ := syscall.UTF16PtrFromString("ResonaSetup")
	title, _ := syscall.UTF16PtrFromString("RESONA 설치")
	cursor, _, _ := user32.NewProc("LoadCursorW").Call(0, 32512)
	icon, _, _ := user32.NewProc("LoadIconW").Call(inst, 1)
	wc := struct {
		size, style               uint32
		proc                      uintptr
		clsExtra, wndExtra        int32
		inst, icon, cursor, brush uintptr
		menu, class               *uint16
		iconSm                    uintptr
	}{proc: syscall.NewCallback(wndProc), inst: inst, icon: icon, cursor: cursor, class: class}
	wc.size = uint32(unsafe.Sizeof(wc))
	user32.NewProc("RegisterClassExW").Call(uintptr(unsafe.Pointer(&wc)))

	const style = 0x00CA0000 // caption, system menu, minimise; fixed size
	rect := [4]int32{0, 0, int32(artW * win.scale), int32(artH * win.scale)}
	user32.NewProc("AdjustWindowRect").Call(uintptr(unsafe.Pointer(&rect)), style, 0)
	ww, wh := int(rect[2]-rect[0]), int(rect[3]-rect[1])
	win.hwnd, _, _ = user32.NewProc("CreateWindowExW").Call(0, uintptr(unsafe.Pointer(class)), uintptr(unsafe.Pointer(title)),
		style, uintptr((sw-ww)/2), uintptr((sh-wh)/2), uintptr(ww), uintptr(wh), 0, 0, inst, 0)
	user32.NewProc("ShowWindow").Call(win.hwnd, 1)

	var msg [64]byte
	for {
		r, _, _ := user32.NewProc("GetMessageW").Call(uintptr(unsafe.Pointer(&msg)), 0, 0, 0)
		if int32(r) <= 0 {
			return
		}
		user32.NewProc("TranslateMessage").Call(uintptr(unsafe.Pointer(&msg)))
		user32.NewProc("DispatchMessageW").Call(uintptr(unsafe.Pointer(&msg)))
	}
}

func memoryGB() int {
	var m struct {
		length, load                uint32
		total, avail, a, b, c, d, e uint64
	}
	m.length = uint32(unsafe.Sizeof(m))
	kernel32.NewProc("GlobalMemoryStatusEx").Call(uintptr(unsafe.Pointer(&m)))
	return int((m.total + 1<<29) >> 30)
}

func launcherRunning() bool {
	snap, err := syscall.CreateToolhelp32Snapshot(syscall.TH32CS_SNAPPROCESS, 0)
	if err != nil {
		return false
	}
	defer syscall.CloseHandle(snap)
	var e syscall.ProcessEntry32
	e.Size = uint32(unsafe.Sizeof(e))
	for err = syscall.Process32First(snap, &e); err == nil; err = syscall.Process32Next(snap, &e) {
		switch strings.ToLower(syscall.UTF16ToString(e.ExeFile[:])) {
		case "minecraftlauncher.exe", "minecraft.exe":
			return true
		}
	}
	return false
}

func openLauncher() error {
	for _, dir := range []string{os.Getenv("ProgramFiles(x86)"), os.Getenv("ProgramFiles")} {
		for _, name := range []string{"Minecraft Launcher", "Minecraft"} {
			if p := filepath.Join(dir, name, "MinecraftLauncher.exe"); dir != "" && exists(p) {
				return exec.Command(p).Start()
			}
		}
	}
	return exec.Command("explorer.exe", `shell:AppsFolder\Microsoft.4297127D64EC6_8wekyb3d8bbwe!Minecraft`).Start()
}
