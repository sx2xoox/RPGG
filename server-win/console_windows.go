package main

import (
	"syscall"
	"unsafe"
)

var kernel32 = syscall.NewLazyDLL("kernel32.dll")

// console switches the window to UTF-8, for our lines and the server's.
func console() {
	kernel32.NewProc("SetConsoleOutputCP").Call(65001)
	kernel32.NewProc("SetConsoleCP").Call(65001)
	title, _ := syscall.UTF16PtrFromString("RESONA 서버")
	kernel32.NewProc("SetConsoleTitleW").Call(uintptr(unsafe.Pointer(title)))
}

func memoryGB() int {
	var m struct {
		length, load uint32
		total        uint64
		rest         [6]uint64
	}
	m.length = uint32(unsafe.Sizeof(m))
	if r, _, _ := kernel32.NewProc("GlobalMemoryStatusEx").Call(uintptr(unsafe.Pointer(&m))); r == 0 {
		return 8
	}
	return int((m.total + 1<<29) >> 30)
}
