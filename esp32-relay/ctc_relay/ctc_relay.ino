// CtC Wake-on-LAN relay for an ESP32 that stays plugged in at home.
//
// - Asks the server panel for access once (David approves it from the e-mail, like a launcher).
// - Every 15 s asks the panel whether someone pressed "Start PC"; if so it sends the Wake-on-LAN magic packet
//   as a broadcast inside the home network, which works even when the router has forgotten the sleeping PC.
// - Every 5 minutes updates the DuckDNS address to the home's current public IP.
//
// Fill in the four settings below, then upload with Arduino IDE (board: "ESP32 Dev Module").
// Everything else is automatic; the device token is created on the first start and kept in the board's memory.

#include <WiFi.h>
#include <WiFiClientSecure.h>
#include <HTTPClient.h>
#include <WiFiUdp.h>
#include <Preferences.h>

// ---------------- settings ----------------
const char* WIFI_NAME     = "";   // your Wi-Fi name
const char* WIFI_PASSWORD = "";   // your Wi-Fi password
const char* DUCK_DOMAIN   = "";   // DuckDNS name without .duckdns.org (empty = don't update DuckDNS)
const char* DUCK_TOKEN    = "";   // DuckDNS token
const char* PANEL_URL     = "";   // the panel's Apps Script /exec URL
// ------------------------------------------

const unsigned long POLL_MS = 15000, DUCK_MS = 300000, ASK_MS = 600000;
Preferences prefs;
String token;
unsigned long lastPoll = 0, lastDuck = 0, lastAsk = 0;
bool askedOnce = false;
WiFiUDP udp;

String newToken() {
  String t;
  for (int i = 0; i < 12; i++) { char b[9]; snprintf(b, sizeof b, "%08lx", (unsigned long)esp_random()); t += b; }
  return t.substring(0, 48);
}

void connectWifi() {
  if (WiFi.status() == WL_CONNECTED) return;
  Serial.printf("Wi-Fi: connecting to %s", WIFI_NAME);
  WiFi.mode(WIFI_STA);
  WiFi.setAutoReconnect(true);
  WiFi.begin(WIFI_NAME, WIFI_PASSWORD);
  for (int i = 0; i < 40 && WiFi.status() != WL_CONNECTED; i++) { delay(500); Serial.print("."); }
  Serial.println(WiFi.status() == WL_CONNECTED ? " OK, IP " + WiFi.localIP().toString() : " failed, will retry");
}

// One GET with redirects followed by hand (Apps Script answers a POST with a 302 to the result).
String httpGet(const String& url, int* code) {
  WiFiClientSecure c; c.setInsecure();
  HTTPClient h; h.setTimeout(15000);
  h.setFollowRedirects(HTTPC_FORCE_FOLLOW_REDIRECTS);
  if (!h.begin(c, url)) { *code = -1; return ""; }
  *code = h.GET();
  String body = *code > 0 ? h.getString() : "";
  h.end();
  return body;
}

String panel(const String& json) {
  WiFiClientSecure c; c.setInsecure();
  HTTPClient h; h.setTimeout(20000);
  h.setFollowRedirects(HTTPC_DISABLE_FOLLOW_REDIRECTS);
  const char* keep[] = { "Location" };
  h.collectHeaders(keep, 1);
  if (!h.begin(c, PANEL_URL)) return "";
  h.addHeader("Content-Type", "text/plain;charset=utf-8");
  int code = h.POST(json);
  String body;
  if (code == 302 || code == 303 || code == 301 || code == 307) {
    String loc = h.header("Location");
    h.end();
    int c2; body = httpGet(loc, &c2);
  } else {
    body = code > 0 ? h.getString() : "";
    h.end();
  }
  return body;
}

// tiny JSON helpers for the few fields we read
String jsonStr(const String& j, const char* key) {
  String k = String("\"") + key + "\":\"";
  int i = j.indexOf(k); if (i < 0) return "";
  i += k.length(); int e = j.indexOf('"', i);
  return e < 0 ? "" : j.substring(i, e);
}
bool jsonTrue(const String& j, const char* key) { return j.indexOf(String("\"") + key + "\":true") >= 0; }

bool parseMac(const String& s, uint8_t mac[6]) {
  int v[6];
  String t = s; t.replace('-', ':');
  if (sscanf(t.c_str(), "%x:%x:%x:%x:%x:%x", &v[0], &v[1], &v[2], &v[3], &v[4], &v[5]) != 6) return false;
  for (int i = 0; i < 6; i++) mac[i] = v[i];
  return true;
}

void sendMagic(const uint8_t mac[6]) {
  uint8_t pkt[102];
  memset(pkt, 0xFF, 6);
  for (int i = 0; i < 16; i++) memcpy(pkt + 6 + i * 6, mac, 6);
  IPAddress targets[] = { IPAddress(255, 255, 255, 255), WiFi.broadcastIP() };
  for (int r = 0; r < 3; r++)
    for (IPAddress ip : targets)
      for (int port : { 9, 7 }) { udp.beginPacket(ip, port); udp.write(pkt, sizeof pkt); udp.endPacket(); }
  Serial.println("Wake-on-LAN: magic packet sent");
}

void poll() {
  String res = panel("{\"action\":\"relay\",\"token\":\"" + token + "\",\"by\":\"ESP32 relay\"}");
  if (res.length() == 0) { Serial.println("panel: no answer"); return; }
  if (jsonTrue(res, "ok")) {
    if (askedOnce) { Serial.println("panel: access approved, relay is active"); askedOnce = false; }
    if (jsonTrue(res, "wake")) {
      uint8_t mac[6];
      if (parseMac(jsonStr(res, "mac"), mac)) sendMagic(mac); else Serial.println("panel: bad MAC");
    }
    return;
  }
  // not approved yet: ask for access (David gets an e-mail), at most every 10 minutes
  if (!askedOnce || millis() - lastAsk > ASK_MS) {
    lastAsk = millis(); askedOnce = true;
    panel("{\"action\":\"requestAccess\",\"token\":\"" + token + "\",\"name\":\"ESP32 relay\"}");
    Serial.println("panel: access requested - approve 'ESP32 relay' from the e-mail");
  }
}

void updateDuck() {
  if (strlen(DUCK_DOMAIN) == 0) return;
  int code;
  String r = httpGet(String("https://www.duckdns.org/update?domains=") + DUCK_DOMAIN + "&token=" + DUCK_TOKEN, &code);
  Serial.println("DuckDNS: " + (r.length() ? r : String(code)));
}

void setup() {
  Serial.begin(115200);
  delay(300);
  Serial.println("\nCtC Wake-on-LAN relay");
  prefs.begin("ctcrelay", false);
  token = prefs.getString("token", "");
  if (token.length() < 24) { token = newToken(); prefs.putString("token", token); }
  connectWifi();
  udp.begin(4000);
  lastPoll = millis() - POLL_MS;
  lastDuck = millis() - DUCK_MS;
}

void loop() {
  if (WiFi.status() != WL_CONNECTED) { connectWifi(); delay(2000); return; }
  if (millis() - lastPoll >= POLL_MS) { lastPoll = millis(); poll(); }
  if (millis() - lastDuck >= DUCK_MS) { lastDuck = millis(); updateDuck(); }
  delay(50);
}
