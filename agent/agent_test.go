package main

import (
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"strings"
	"testing"
)

func mk(t *testing.T, dir string, files ...string) {
	os.MkdirAll(dir, 0o755)
	for _, f := range files {
		os.WriteFile(filepath.Join(dir, f), []byte("server-port=25565\n"), 0o644)
	}
}

func TestScanAndRcon(t *testing.T) {
	home := t.TempDir()
	t.Setenv("USERPROFILE", home)
	mk(t, filepath.Join(home, "CogsToCosmos-Server"), "server.properties", "start-server.bat")
	mk(t, filepath.Join(home, "Desktop", "ATM10 Server"), "server.properties", "startserver.bat")
	mk(t, filepath.Join(home, "AppData", "Roaming", "PrismLauncher", "instances", "x"), "server.properties")
	found := scanServers()
	if len(found) != 2 {
		t.Fatalf("found %d: %+v", len(found), found)
	}
	if found[0].Name != "ATM10 Server" || found[1].Name != "CogsToCosmos Server" {
		t.Errorf("names: %+v", found)
	}
	d := found[1].Dir
	if err := ensureRcon(d); err != nil {
		t.Fatal(err)
	}
	gp, rp, pw := readProps(d)
	if gp != "25565" || rp != "25575" || len(pw) != 24 {
		t.Errorf("props %s %s %s", gp, rp, pw)
	}
}

func TestSwitchQueuesStart(t *testing.T) {
	a := &srv{serverCfg: serverCfg{ID: "a", Name: "A"}, state: "running", gamePort: "25565"}
	b := &srv{serverCfg: serverCfg{ID: "b", Name: "B"}, state: "stopped", gamePort: "25565"}
	servers = []*srv{a, b}
	run(&command{ID: "1", Cmd: "start", Server: "b", By: "T"})
	if b.wantStart != "T" {
		t.Errorf("start of B should wait for A to stop")
	}
	if !strings.Contains(a.detail, "") {
		t.Fail()
	}
}

func TestRegister(t *testing.T) {
	var got map[string]any
	srvr := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		json.NewDecoder(r.Body).Decode(&got)
		w.Write([]byte(`{"ok":true}`))
	}))
	defer srvr.Close()
	cfg = config{API: srvr.URL, Key: "k"}
	if err := register("heslo"); err != nil || got["action"] != "register" || got["password"] != "heslo" {
		t.Fatalf("%v %v", err, got)
	}
}

func TestTail(t *testing.T) {
	d := t.TempDir()
	os.MkdirAll(filepath.Join(d, "logs"), 0o755)
	p := filepath.Join(d, "logs", "latest.log")
	os.WriteFile(p, []byte("a\r\nb\nhalf"), 0o644)
	var tl tail
	tl.poll(d)
	if strings.Join(tl.lines, "|") != "a|b" {
		t.Fatalf("got %v", tl.lines)
	}
	f, _ := os.OpenFile(p, os.O_APPEND|os.O_WRONLY, 0)
	f.WriteString(" line\nc\n")
	f.Close()
	tl.poll(d)
	if strings.Join(tl.lines, "|") != "a|b|half line|c" {
		t.Fatalf("got %v", tl.lines)
	}
	os.WriteFile(p, []byte("new\n"), 0o644) // restart: log truncated
	tl.poll(d)
	if strings.Join(tl.lines, "|") != "new" {
		t.Fatalf("after rotate %v", tl.lines)
	}
}

func TestTrackPlayers(t *testing.T) {
	s := &srv{}
	s.con.lines = []string{
		"[21:00:00] [Server thread/INFO] [minecraft/MinecraftServer]: Tarzan joined the game",
		"[21:00:05] [Server thread/INFO] [minecraft/MinecraftServer]: KingStentik joined the game",
	}
	s.trackPlayers()
	s.con.add("[21:01:00] [Server thread/INFO] [minecraft/MinecraftServer]: Tarzan left the game")
	s.trackPlayers()
	if strings.Join(s.players, ",") != "KingStentik" {
		t.Fatalf("players %v", s.players)
	}
}

func TestJoinLineWithTitle(t *testing.T) {
	for line, want := range map[string]string{
		"[30lis2026 21:46:56.096] [Server thread/INFO] [net.minecraft.server.MinecraftServer/]: [Mechanic] KingStentik joined the game\r": "KingStentik",
		"[22:07:00] [Server thread/INFO] [net.minecraft.server.MinecraftServer/]: Hugh_Jass121 joined the game":                           "Hugh_Jass121",
		"[22:07:00] [Server thread/INFO] [net.minecraft.server.MinecraftServer/]: <Gabunka> Bob joined the game":                          "",
	} {
		m := joinRe.FindStringSubmatch(line)
		got := ""
		if m != nil {
			got = m[1]
		}
		if got != want {
			t.Errorf("%q: got %q want %q", line, got, want)
		}
	}
}

func TestBluemapInfo(t *testing.T) {
	d := t.TempDir()
	os.MkdirAll(filepath.Join(d, "mods"), 0o755)
	os.MkdirAll(filepath.Join(d, "config", "bluemap"), 0o755)
	if v, _ := bluemapInfo(d); v != "" {
		t.Fatal("no BlueMap yet")
	}
	os.WriteFile(filepath.Join(d, "mods", "bluemap-5.7-neoforge.jar"), nil, 0o644)
	os.WriteFile(filepath.Join(d, "mods", "BlueMapModelLoaders-neoforge-0.2.2.jar"), nil, 0o644)
	os.WriteFile(filepath.Join(d, "config", "bluemap", "webserver.conf"), []byte("# port: 1\nenabled: true\nwebroot: \"bluemap/web\"\nport: 8100\n"), 0o644)
	if v, p := bluemapInfo(d); v != "5.7" || p != "8100" {
		t.Fatalf("got %q %q", v, p)
	}
	os.WriteFile(filepath.Join(d, "config", "bluemap", "webserver.conf"), []byte("enabled: false\nport: 8100\n"), 0o644)
	if v, _ := bluemapInfo(d); v != "" {
		t.Fatal("webserver disabled")
	}
}
