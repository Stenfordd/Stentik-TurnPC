/**
 * COGS TO COSMOS: IDLE – cloud save a žebříček (Google Apps Script).
 * Samostatný projekt, se server panelem nemá nic společného. Neotvírá tabulky, Disk ani mail,
 * všechno drží v "Script Properties" (stačí to pohodlně pro desítky hráčů).
 *
 * Přístup k uložené hře dává jen dvanáctimístný kód hráče. V žebříčku se kód nikdy neposílá.
 */
var P = PropertiesService.getScriptProperties();
var MAX_DATA = 24000, CHUNK = 8000, MAX_PLAYERS = 150;

function doGet() { return out_({ ok: true, game: 'cogs-to-cosmos-idle' }); }

function doPost(e) {
  try {
    var r = JSON.parse(e.postData.contents);
    if (r.a === 'save') return out_(save_(r));
    if (r.a === 'load') return out_(load_(r));
    if (r.a === 'board') return out_({ ok: true, list: board_() });
    return out_({ ok: false, err: 'unknown' });
  } catch (x) { return out_({ ok: false, err: 'bad request' }); }
}

function code_(c) { c = String(c || '').toUpperCase(); return /^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$/.test(c) ? c : null; }
function num_(v, m) { v = Number(v); return isFinite(v) && v >= 0 ? Math.min(v, m) : 0; }

function save_(r) {
  var c = code_(r.code), d = String(r.data || '');
  if (!c || !d || d.length > MAX_DATA || !/^[A-Za-z0-9+\/=]+$/.test(d)) return { ok: false, err: 'data' };
  var lock = LockService.getScriptLock(); lock.waitLock(8000);
  try {
    var b = getBoard_(), old = b[c], pt = num_(r.pt, 1e10);
    if (!old && Object.keys(b).length >= MAX_PLAYERS) return { ok: false, err: 'full' };
    if (old && old.pt > pt + 60) return { ok: false, newer: true }; // v cloudu je delší hra: nepřepisovat
    var n = Math.ceil(d.length / CHUNK), set = {};
    for (var i = 0; i < n; i++) set['s_' + c + '_' + i] = d.substr(i * CHUNK, CHUNK);
    var s = r.score || {};
    b[c] = { n: String(r.name || '').replace(/[<>&"']/g, '').slice(0, 16), pt: pt, k: n, w: num_(s.w, 1e6), s: num_(s.s, 1e6), alt: Math.round(num_(s.alt, 1e15)), tot: Math.round(num_(s.tot, 400) * 100) / 100, t: Date.now() };
    P.setProperties(set); putBoard_(b);
    return { ok: true };
  } finally { lock.releaseLock(); }
}

function load_(r) {
  var c = code_(r.code), m = c && getBoard_()[c]; if (!m) return { ok: false };
  var d = ''; for (var i = 0; i < m.k; i++) d += P.getProperty('s_' + c + '_' + i) || '';
  return { ok: true, data: d };
}

function board_() {
  var b = getBoard_();
  return Object.keys(b).filter(function (c) { return b[c].n; }).map(function (c) { var p = b[c]; return { name: p.n, w: p.w, s: p.s, alt: p.alt, tot: p.tot, me: c.slice(-4) }; })
    .sort(function (x, y) { return y.s - x.s || y.tot - x.tot; }).slice(0, 50);
}

// seznam hráčů po dvaceti v jedné vlastnosti (limit je 9 kB na vlastnost)
function getBoard_() { var o = {}, all = P.getProperties(); Object.keys(all).forEach(function (k) { if (k.indexOf('b_') === 0) { var q = JSON.parse(all[k]); for (var c in q) o[c] = q[c]; } }); return o; }
function putBoard_(b) { var ks = Object.keys(b), set = {}; for (var i = 0; i * 20 < ks.length; i++) { var q = {}; ks.slice(i * 20, i * 20 + 20).forEach(function (c) { q[c] = b[c]; }); set['b_' + i] = JSON.stringify(q); } P.setProperties(set); }

function out_(o) { return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON); }
