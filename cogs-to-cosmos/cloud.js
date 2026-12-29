// Ukládání: vždy do prohlížeče; když je vyplněná adresa Apps Scriptu, tak i do cloudu + žebříček.
// Návod a kód serveru: cloud/README.md. Adresa není tajná, přístup k uložené hře dává jen kód hráče.
const CLOUD_URL = '';
const KEYN = 'ctc-idle1';
function save() { if (!S) return; S.t = Date.now(); try { localStorage.setItem(KEYN, JSON.stringify(S)) } catch (e) { } }
function fix(o) { // doplní chybějící pole, aby šly načíst i starší uložené hry
  const n = NEW(); if (!o || !Array.isArray(o.lv) || !(o.v >= 1)) return null; for (const k in n) if (o[k] === undefined || o[k] === null) o[k] = n[k]; for (const k of ['st', 'set', 'ship']) o[k] = { ...n[k], ...o[k] };
  for (const k of ['lv', 'cs', 'it', 'pw', 'sl']) n[k].forEach((d, i) => { if (o[k][i] == null) o[k][i] = d }); for (const k of ['cogs', 'life', 'total', 'alt', 'scrap', 'crates']) if (!isFinite(o[k])) o[k] = 0; return o;
}
function loadLocal() { try { return fix(JSON.parse(localStorage.getItem(KEYN))) } catch (e) { return null } }
const pack = o => btoa(unescape(encodeURIComponent(JSON.stringify(o)))), unpack = s => { try { return fix(JSON.parse(decodeURIComponent(escape(atob(s.trim()))))) } catch (e) { return null } };
const newCode = () => { const a = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789', b = crypto.getRandomValues(new Uint8Array(12)); return [...b].map((v, i) => (i && i % 4 === 0 ? '-' : '') + a[v % a.length]).join('') };
const Cloud = {
  on: !!CLOUD_URL, st: '', at: 0, busy: 0,
  async call(o) { const c = new AbortController(), t = setTimeout(() => c.abort(), 20000); try { const r = await fetch(CLOUD_URL, { method: 'POST', body: JSON.stringify(o), signal: c.signal }); return await r.json() } finally { clearTimeout(t) } },
  async push() { if (!this.on || this.busy || !S.code || S.total < 100) return false; this.busy = 1; try { const r = await this.call({ a: 'save', code: S.code, name: S.name, pt: round(S.pt), score: { w: S.worlds, s: S.stars, alt: S.alt, tot: Math.log10(S.total + 1) }, data: pack(S) }); this.st = r.ok ? 'ok' : r.newer ? 'newer' : 'err'; if (r.ok) this.at = Date.now(); return r } catch (e) { this.st = 'err'; return false } finally { this.busy = 0 } },
  async pull(code) { const r = await this.call({ a: 'load', code }); return r.ok && r.data ? unpack(r.data) : null },
  async board() { const r = await this.call({ a: 'board' }); return r.ok ? r.list : [] },
};
