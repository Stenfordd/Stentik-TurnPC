//go:build windows

package main

// Idle detection for the "nobody is using the PC" e-mail: keyboard, mouse clicks/wheel and game controllers count,
// plain mouse movement does not (a nudged desk must not keep the PC awake).

import (
	"runtime"
	"sync/atomic"
	"syscall"
	"time"
	"unsafe"
)

var lastInput atomic.Int64 // unix ms

func touch() { lastInput.Store(time.Now().UnixMilli()) }

// idleSeconds: seconds since the last real input, -1 when unknown.
func idleSeconds() int {
	t := lastInput.Load()
	if t == 0 {
		return -1
	}
	return int(time.Since(time.UnixMilli(t)).Seconds())
}

func startIdleWatch() {
	touch()
	go hooks()
	go pads()
}

func hooks() {
	runtime.LockOSThread()
	user := syscall.NewLazyDLL("user32.dll")
	setHook := user.NewProc("SetWindowsHookExW")
	next := user.NewProc("CallNextHookEx")
	getMsg := user.NewProc("GetMessageW")
	kb := syscall.NewCallback(func(code int, w, l uintptr) uintptr {
		if code >= 0 {
			touch()
		}
		r, _, _ := next.Call(0, uintptr(code), w, l)
		return r
	})
	ms := syscall.NewCallback(func(code int, w, l uintptr) uintptr {
		if code >= 0 && w != 0x0200 { // anything but WM_MOUSEMOVE
			touch()
		}
		r, _, _ := next.Call(0, uintptr(code), w, l)
		return r
	})
	mod, _, _ := syscall.NewLazyDLL("kernel32.dll").NewProc("GetModuleHandleW").Call(0)
	h1, _, _ := setHook.Call(13, kb, mod, 0) // WH_KEYBOARD_LL
	h2, _, _ := setHook.Call(14, ms, mod, 0) // WH_MOUSE_LL
	if h1 == 0 && h2 == 0 {
		lastInput.Store(0)
		return
	}
	var msg [48]byte
	for {
		r, _, _ := getMsg.Call(uintptr(unsafe.Pointer(&msg[0])), 0, 0, 0)
		if int32(r) <= 0 {
			return
		}
	}
}

// pads: XInput controllers; the packet number changes whenever a button or stick changes.
func pads() {
	dll := syscall.NewLazyDLL("xinput1_4.dll")
	if dll.Load() != nil {
		return
	}
	get := dll.NewProc("XInputGetState")
	var last [4]uint32
	for {
		for i := 0; i < 4; i++ {
			var st [16]byte
			if r, _, _ := get.Call(uintptr(i), uintptr(unsafe.Pointer(&st[0]))); r == 0 {
				n := *(*uint32)(unsafe.Pointer(&st[0]))
				if last[i] != 0 && n != last[i] {
					touch()
				}
				last[i] = n
			}
		}
		time.Sleep(2 * time.Second)
	}
}
