// Společný cloud pro hry na tomhle webu: uložená hra podle kódu hráče + kámoši v žebříčku a přímo ve hře.
// Adresa není tajná. Návod a kód serveru: cogs-to-cosmos/cloud/README.md. Stejný soubor používají všechny hry s cloudem.
const CLOUD_URL = 'https://script.google.com/macros/s/AKfycbySr46F8qRrAFl2BtZ0pfMl-crlkIwNyPdwFbtc2Ylpi0_XZGHqIQoUsvsDIzVXy7hV/exec';
const HRY = ['ctc', 'boho', 'dno', 'hra5'];
const Net = {
  on: !!CLOUD_URL, g: '', me: { code: '', name: '' }, list: {}, st: '', at: 0, busy: 0, hooks: null,
  get(k) { try { return JSON.parse(localStorage.getItem(k)) } catch (e) { return null } }, put(k, v) { try { localStorage.setItem(k, JSON.stringify(v)) } catch (e) { } },
  newCode() { const a = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789', b = crypto.getRandomValues(new Uint8Array(12)); return [...b].map((v, i) => (i && i % 4 === 0 ? '-' : '') + a[v % a.length]).join('') },
  valid: c => /^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$/.test(c), pid(c) { let h = 7; for (const x of String(c)) h = (h * 33 + x.charCodeAt(0)) % 65521; return h.toString(36) },
  // hooks: { data() text hry, load(text) → objekt nebo null, pt(o?) odehrané sekundy, score() } ; kód a jméno sdílí obě hry
  init(g, hooks, old) { this.g = g; this.hooks = hooks; const m = this.get('stentik-hrac'); this.me = m && this.valid(m.code) ? m : { code: old && this.valid(old.code) ? old.code : this.newCode(), name: old && old.name || '' }; this.put('stentik-hrac', this.me); this.list = this.get('stentik-kamosi') || {} },
  setName(n) { n = String(n).trim().slice(0, 16); if (n) { this.me.name = n; this.put('stentik-hrac', this.me) } }, setCode(c) { this.me.code = c; const m = Object.values(this.list).flat().find(p => p && p.id === this.pid(c)); if (m) this.me.name = m.name; this.put('stentik-hrac', this.me) }, // s kódem se vrátí i nick
  async call(o) { const c = new AbortController(), t = setTimeout(() => c.abort(), 20000); try { const r = await fetch(CLOUD_URL, { method: 'POST', body: JSON.stringify({ g: this.g, ...o }), signal: c.signal }); return await r.json() } finally { clearTimeout(t) } },
  keep(l, g) { if (Array.isArray(l)) { this.list[g || this.g] = l; this.put('stentik-kamosi', this.list); const m = l.find(p => p.id === this.pid(this.me.code)); if (m && !this.me.name) this.setName(m.name) } }, // po načtení kódem se vrátí i nick
  // jméno musí mít každý: chybí = hra se zeptá. Vrací '' (v pořádku), 'kratky' nebo 'obsazeny'
  noName() { return this.on && !this.me.name }, badName(n) { n = String(n).trim().slice(0, 16).toLowerCase(); return n.length < 2 ? 'kratky' : HRY.some(g => this.friends(g).some(p => String(p.name).trim().toLowerCase() === n)) ? 'obsazeny' : '' },
  // nikdy nevyhazuje chybu; vrací { ok } | { newer } | null. Když už jedno ukládání běží, počká na něj a uloží nejnovější stav.
  push() { if (!this.on) return Promise.resolve(null); if (this.next) return this.next; const run = async () => { this.next = null; this.busy = 1; try { return await this.send() } finally { this.busy = 0 } }; const p = this.last ? (this.next = this.last.then(run)) : run(); this.last = p; p.then(() => { if (this.last === p) this.last = null }); return p },
  async send() {
    for (let i = 0; i < 2; i++) { // Google občas jednou vypadne, proto druhý pokus
      try { const r = await this.call({ a: 'save', code: this.me.code, name: this.me.name, pt: Math.round(this.hooks.pt()), score: this.hooks.score(), data: this.hooks.data() }); if (r.ok || r.newer || i) { this.st = r.ok ? 'ok' : r.newer ? 'newer' : 'err'; if (r.ok) { this.at = Date.now(); this.keep(r.list) } return r } } catch (e) { if (i) { this.st = 'err'; return null } }
      await new Promise(f => setTimeout(f, 1500));
    }
  },
  async pull(code) { const r = await this.call({ a: 'load', code }); return r.ok && r.data ? this.hooks.load(r.data) : null },
  norm(c) { c = String(c || '').toUpperCase().replace(/[^A-Z0-9]/g, ''); return (c.match(/.{1,4}/g) || []).join('-') }, // bere kód i s mezerami, bez pomlček nebo malými písmeny
  // Kód z jiné hry na webu: tady pod ním ještě nic není, ale hráč existuje. Převezme kód i nick, rozehraná hra zůstane. Vrací nick, nebo null.
  async join(code) {
    let ok = 0, err = null; for (const g of HRY) if (g !== this.g) try { const r = await this.call({ a: 'load', g, code }); if (r.ok && r.data) { ok = 1; await this.board(g).catch(() => { }) } } catch (e) { err = e }
    if (!ok) { if (err) throw err; return null } this.setCode(code); return this.me.name;
  },
  async board(g) { const r = await this.call({ a: 'board', g: g || this.g }); if (r.ok) this.keep(r.list, g); return this.list[g || this.g] || [] },
  friends(g) { const m = this.pid(this.me.code); return (this.list[g || this.g] || []).filter(p => p.id !== m) },
  // při startu: když je v cloudu delší hra stejného hráče (třeba z počítače), nabídni ji
  async sync() { if (!this.on) return null; try { const bs = Promise.all(HRY.map(g => this.board(g).catch(() => { }))); if (this.noName()) await bs; const o = await this.pull(this.me.code); return o && this.hooks.pt(o) > this.hooks.pt() + 60 ? o : null } catch (e) { return null } },
};
