/**
 * CLOUD PRO HRY (Cogs to Cosmos: Idle, Bohobijec, Až na dno) – ukládání a žebříček, Google Apps Script.
 * Samostatný projekt, se server panelem nemá nic společného. Neotvírá tabulky, Disk ani mail,
 * všechno drží ve "Script Properties".
 *
 * Přístup k uložené hře dává jen dvanáctimístný kód hráče. Do žebříčku se kód nikdy neposílá.
 *
 * Ručně z editoru jde spustit: vypisHrace() ukáže hráče v protokolu, smazHrace() smaže toho, komu níž vyplníš jméno.
 */
var SMAZAT_JMENO = '';

var P = PropertiesService.getScriptProperties();
// hra5 až hra8 jsou volná místa pro další hry, aby se kvůli nim nemusel cloud nahrávat znovu
var GAMES = { ctc: 1, boho: 1, dno: 1, brany: 1, hra5: 1, hra6: 1, hra7: 1, hra8: 1 }, MAX_DATA = 24000, CHUNK = 8000, MAX_PLAYERS = 40, STARY = 60 * 864e5;

function doGet() { return out_({ ok: true, hry: Object.keys(GAMES) }); }

function doPost(e) {
  try {
    var r = JSON.parse(e.postData.contents);
    if (!GAMES[r.g]) return out_({ ok: false, err: 'game' });
    if (r.a === 'save') return out_(save_(r));
    if (r.a === 'load') return out_(load_(r));
    if (r.a === 'board') return out_({ ok: true, list: list_(getBoard_(r.g)) });
    return out_({ ok: false, err: 'unknown' });
  } catch (x) { return out_({ ok: false, err: 'bad request' }); }
}

function code_(c) { c = String(c || '').toUpperCase(); return /^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$/.test(c) ? c : null; }
function num_(v, m) { v = Number(v); return isFinite(v) && v >= 0 ? Math.min(v, m) : 0; }
function text_(v, n) { return String(v == null ? '' : v).replace(/[<>&"'\\\u0000-\u001f]/g, '').slice(0, n); }
function pid_(c) { var h = 7; for (var i = 0; i < c.length; i++) h = (h * 33 + c.charCodeAt(i)) % 65521; return h.toString(36); }

// výsledky: nejvýš 10 krátkých položek, čísla nebo krátké texty
function score_(s) {
  var o = {}, n = 0; s = s && typeof s === 'object' ? s : {};
  for (var k in s) { if (!/^[a-z]{1,6}$/.test(k) || ++n > 10) continue; o[k] = typeof s[k] === 'number' ? Math.round(num_(s[k], 1e15) * 100) / 100 : text_(s[k], 20); }
  return o;
}

function save_(r) {
  var c = code_(r.code), d = String(r.data || '');
  if (!c || !d || d.length > MAX_DATA || !/^[A-Za-z0-9+\/=]+$/.test(d)) return { ok: false, err: 'data' };
  var lock = LockService.getScriptLock(); lock.waitLock(8000);
  try {
    var b = getBoard_(r.g), old = b[c], pt = num_(r.pt, 1e10), now = Date.now();
    if (old && old.pt > pt + 60) return { ok: false, newer: true }; // v cloudu je delší hra: nepřepisovat
    if (!old && Object.keys(b).length >= MAX_PLAYERS) { // plno: uvolni místo po někom, kdo dva měsíce nehrál
      var dead = Object.keys(b).filter(function (k) { return now - b[k].t > STARY; }).sort(function (x, y) { return b[x].t - b[y].t; })[0];
      if (!dead) return { ok: false, err: 'full' };
      drop_(r.g, dead, b[dead].k); delete b[dead];
    }
    var n = Math.ceil(d.length / CHUNK), set = {}, i;
    for (i = 0; i < n; i++) set['s_' + r.g + '_' + c + '_' + i] = d.substr(i * CHUNK, CHUNK);
    b[c] = { n: text_(r.name, 16), pt: pt, k: n, s: score_(r.score), t: now };
    P.setProperties(set); putBoard_(r.g, b);
    return { ok: true, list: list_(b) };
  } finally { lock.releaseLock(); }
}

function load_(r) {
  var c = code_(r.code), m = c && getBoard_(r.g)[c]; if (!m) return { ok: false };
  var d = ''; for (var i = 0; i < m.k; i++) d += P.getProperty('s_' + r.g + '_' + c + '_' + i) || '';
  return { ok: true, data: d };
}

function list_(b) {
  return Object.keys(b).filter(function (c) { return b[c].n; }).map(function (c) { var o = {}, s = b[c].s; for (var k in s) o[k] = s[k]; o.name = b[c].n; o.id = pid_(c); o.t = b[c].t; return o; })
    .sort(function (x, y) { return (y.r || 0) - (x.r || 0); });
}

// hráči jedné hry po deseti v jedné vlastnosti (limit je 9 kB na vlastnost)
function getBoard_(g) { var o = {}, all = P.getProperties(); Object.keys(all).forEach(function (k) { if (k.indexOf('b_' + g + '_') === 0) { var q = JSON.parse(all[k]); for (var c in q) o[c] = q[c]; } }); return o; }
function putBoard_(g, b) { var ks = Object.keys(b), set = {}; for (var i = 0; i * 10 < MAX_PLAYERS; i++) { var q = {}; ks.slice(i * 10, i * 10 + 10).forEach(function (c) { q[c] = b[c]; }); set['b_' + g + '_' + i] = JSON.stringify(q); } P.setProperties(set); }
function drop_(g, c, k) { for (var i = 0; i < k; i++) P.deleteProperty('s_' + g + '_' + c + '_' + i); }

function vypisHrace() { Object.keys(GAMES).forEach(function (g) { list_(getBoard_(g)).forEach(function (p, i) { console.log(g + ' ' + (i + 1) + '. ' + p.name + ' ' + JSON.stringify(p)); }); }); }
function smazHrace() { if (!SMAZAT_JMENO) return; Object.keys(GAMES).forEach(function (g) { var b = getBoard_(g); Object.keys(b).forEach(function (c) { if (b[c].n === SMAZAT_JMENO) { drop_(g, c, b[c].k); delete b[c]; } }); putBoard_(g, b); }); }

function out_(o) { return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON); }
