package main

// The web map while a server is off: BlueMap's own webserver lives inside the Minecraft server, so the map
// disappears with it. While a server with BlueMap is stopped, the agent runs the standalone BlueMap CLI
// (same version as the mod, webserver only, -w) on the same port and folder, so the map stays online with
// the last rendered state. Before the server starts the CLI is stopped again, so the mod gets its port back
// (with live players). A server started by hand is noticed by its log and the CLI steps aside too: the mod's
// webserver only starts near the end of the boot.

import (
	"bufio"
	"io"
	"log"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"regexp"
	"strings"
	"time"
)

type mapCLI struct {
	cmd    *exec.Cmd
	done   chan struct{}
	port   string
	failAt time.Time // when it last stopped by itself: wait before trying again
}

var (
	mapProcs = map[string]*mapCLI{}
	bluemapJ = regexp.MustCompile(`^bluemap-(\d+(?:\.\d+)+)-(?:neoforge|forge|fabric)\.jar$`)
)

// bluemapInfo: the BlueMap version in the server's mods folder and its webserver port ("" when not used).
func bluemapInfo(dir string) (ver, port string) {
	ents, _ := os.ReadDir(filepath.Join(dir, "mods"))
	for _, e := range ents {
		if m := bluemapJ.FindStringSubmatch(strings.ToLower(e.Name())); m != nil {
			ver = m[1]
		}
	}
	if ver == "" {
		return "", ""
	}
	f, err := os.Open(filepath.Join(dir, "config", "bluemap", "webserver.conf"))
	if err != nil {
		return "", ""
	}
	defer f.Close()
	port, enabled := "8100", true
	sc := bufio.NewScanner(f)
	for sc.Scan() {
		l := strings.TrimSpace(sc.Text())
		if strings.HasPrefix(l, "#") {
			continue
		}
		if v, ok := strings.CutPrefix(l, "port:"); ok {
			port = strings.TrimSpace(v)
		}
		if v, ok := strings.CutPrefix(l, "enabled:"); ok {
			enabled = strings.TrimSpace(v) == "true"
		}
	}
	if !enabled {
		return "", ""
	}
	return ver, port
}

// cliJar downloads bluemap-<ver>-cli.jar once into the agent folder.
func cliJar(ver string) (string, error) {
	p := filepath.Join(dataDir, "bluemap-"+ver+"-cli.jar")
	if st, err := os.Stat(p); err == nil && st.Size() > 100_000 {
		return p, nil
	}
	url := "https://github.com/BlueMap-Minecraft/BlueMap/releases/download/v" + ver + "/bluemap-" + ver + "-cli.jar"
	resp, err := (&http.Client{Timeout: 5 * time.Minute}).Get(url)
	if err != nil {
		return "", err
	}
	defer resp.Body.Close()
	if resp.StatusCode != 200 {
		return "", &os.PathError{Op: "download", Path: url, Err: os.ErrNotExist}
	}
	tmp := p + ".tmp"
	f, err := os.Create(tmp)
	if err != nil {
		return "", err
	}
	_, err = io.Copy(f, resp.Body)
	f.Close()
	b := make([]byte, 2)
	if r, e := os.Open(tmp); e == nil {
		io.ReadFull(r, b)
		r.Close()
	}
	if err != nil || string(b) != "PK" {
		os.Remove(tmp)
		return "", &os.PathError{Op: "download", Path: url, Err: os.ErrInvalid}
	}
	return p, os.Rename(tmp, p)
}

func (m *mapCLI) running() bool {
	if m == nil || m.cmd == nil {
		return false
	}
	select {
	case <-m.done:
		return false
	default:
		return true
	}
}

// updateMaps runs after every refresh: CLI on for stopped servers, off for everything else.
func updateMaps() {
	for _, s := range servers {
		ver, port := bluemapInfo(s.Dir)
		m := mapProcs[s.ID]
		want := ver != "" && s.state == "stopped" && s.wantStart == "" && !s.alive()
		if !want {
			if m.running() {
				stopMap(s)
			}
			continue
		}
		if m.running() {
			continue
		}
		if m != nil && time.Since(m.failAt) < 5*time.Minute {
			continue
		}
		if portUp(port) {
			continue // something else serves this port (another map, or the server after all)
		}
		startMap(s, ver, port)
	}
}

func startMap(s *srv, ver, port string) {
	m := &mapCLI{port: port}
	mapProcs[s.ID] = m
	jar, err := cliJar(ver)
	if err != nil {
		log.Printf("map %s: %v", s.Name, err)
		m.failAt = time.Now()
		return
	}
	os.MkdirAll(filepath.Join(s.Dir, "bluemap", "logs"), 0o755)
	lf, _ := os.OpenFile(filepath.Join(s.Dir, "bluemap", "logs", "cli.log"), os.O_CREATE|os.O_TRUNC|os.O_WRONLY, 0o644)
	cmd := exec.Command(findJava(s.Dir), "-Xmx512m", "-jar", jar, "-c", filepath.Join("config", "bluemap"), "-w")
	cmd.Dir = s.Dir
	if lf != nil {
		cmd.Stdout, cmd.Stderr = lf, lf
	}
	hide(cmd)
	if err := cmd.Start(); err != nil {
		log.Printf("map %s: %v", s.Name, err)
		m.failAt = time.Now()
		if lf != nil {
			lf.Close()
		}
		return
	}
	m.cmd, m.done = cmd, make(chan struct{})
	go func() {
		cmd.Wait()
		if lf != nil {
			lf.Close()
		}
		m.failAt = time.Now()
		close(m.done)
	}()
	log.Printf("map %s: BlueMap %s web map on port %s while the server is off", s.Name, ver, port)
}

// killOrphanMaps ends web maps left running by an earlier agent (a child process outlives its parent).
func killOrphanMaps() {
	k := exec.Command("powershell.exe", "-NoProfile", "-Command",
		"Get-CimInstance Win32_Process -Filter \"Name='java.exe' OR Name='javaw.exe'\" | Where-Object { $_.CommandLine -like '*StentikAgent*bluemap-*-cli.jar*' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }")
	hide(k)
	k.Run()
}

// stopMap ends the CLI and waits (up to 10 s) until its port is free for the server.
func stopMap(s *srv) {
	m := mapProcs[s.ID]
	if !m.running() {
		return
	}
	m.cmd.Process.Kill()
	select {
	case <-m.done:
	case <-time.After(5 * time.Second):
	}
	m.failAt = time.Time{}
	for i := 0; i < 10 && portUp(m.port); i++ {
		time.Sleep(time.Second)
	}
	log.Printf("map %s: web map handed back to the server", s.Name)
}
