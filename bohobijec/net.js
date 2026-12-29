// Společný cloud pro hry na tomhle webu: uložená hra podle kódu hráče + kámoši v žebříčku a přímo ve hře.
// Adresa není tajná. Návod a kód serveru: cogs-to-cosmos/cloud/README.md. Stejný soubor používá Cogs to Cosmos i Bohobijec.
const CLOUD_URL = 'https://script.google.com/macros/s/AKfycbySr46F8qRrAFl2BtZ0pfMl-crlkIwNyPdwFbtc2Ylpi0_XZGHqIQoUsvsDIzVXy7hV/exec';
const Net = {
  on: !!CLOUD_URL, g: '', me: { code: '', name: '' }, list: {}, st: '', at: 0, busy: 0, hooks: null,
  get(k) { try { return JSON.parse(localStorage.getItem(k)) } catch (e) { return null } }, put(k, v) { try { localStorage.setItem(k, JSON.stringify(v)) } catch (e) { } },
  newCode() { const a = 'ABCDEFGHJKMNPQRSTUVWXYZ23456789', b = crypto.getRandomValues(new Uint8Array(12)); return [...b].map((v, i) => (i && i % 4 === 0 ? '-' : '') + a[v % a.length]).join('') },
  valid: c => /^[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$/.test(c), pid(c) { let h = 7; for (const x of String(c)) h = (h * 33 + x.charCodeAt(0)) % 65521; return h.toString(36) },
  // hooks: { data() text hry, load(text) → objekt nebo null, pt(o?) odehrané sekundy, score() } ; kód a jméno sdílí obě hry
  init(g, hooks, old) { this.g = g; this.hooks = hooks; const m = this.get('stentik-hrac'); this.me = m && this.valid(m.code) ? m : { code: old && this.valid(old.code) ? old.code : this.newCode(), name: old && old.name || '' }; this.put('stentik-hrac', this.me); this.list = this.get('stentik-kamosi') || {} },
  setName(n) { this.me.name = String(n).trim().slice(0, 16); this.put('stentik-hrac', this.me) }, setCode(c) { this.me.code = c; this.put('stentik-hrac', this.me) },
  async call(o) { const c = new AbortController(), t = setTimeout(() => c.abort(), 20000); try { const r = await fetch(CLOUD_URL, { method: 'POST', body: JSON.stringify({ g: this.g, ...o }), signal: c.signal }); return await r.json() } finally { clearTimeout(t) } },
  keep(l) { if (Array.isArray(l)) { this.list[this.g] = l; this.put('stentik-kamosi', this.list) } },
  // nikdy nevyhazuje chybu; vrací { ok } | { newer } | null. Když už jedno ukládání běží, počká na něj a uloží nejnovější stav.
  push() { if (!this.on) return Promise.resolve(null); if (this.next) return this.next; const run = async () => { this.next = null; this.busy = 1; try { return await this.send() } finally { this.busy = 0 } }; const p = this.last ? (this.next = this.last.then(run)) : run(); this.last = p; p.then(() => { if (this.last === p) this.last = null }); return p },
  async send() {
    for (let i = 0; i < 2; i++) { // Google občas jednou vypadne, proto druhý pokus
      try { const r = await this.call({ a: 'save', code: this.me.code, name: this.me.name, pt: Math.round(this.hooks.pt()), score: this.hooks.score(), data: this.hooks.data() }); if (r.ok || r.newer || i) { this.st = r.ok ? 'ok' : r.newer ? 'newer' : 'err'; if (r.ok) { this.at = Date.now(); this.keep(r.list) } return r } } catch (e) { if (i) { this.st = 'err'; return null } }
      await new Promise(f => setTimeout(f, 1500));
    }
  },
  async pull(code) { const r = await this.call({ a: 'load', code }); return r.ok && r.data ? this.hooks.load(r.data) : null },
  async board() { const r = await this.call({ a: 'board' }); if (r.ok) this.keep(r.list); return this.list[this.g] || [] },
  friends(g) { const m = this.pid(this.me.code); return (this.list[g || this.g] || []).filter(p => p.id !== m) },
  // při startu: když je v cloudu delší hra stejného hráče (třeba z počítače), nabídni ji
  async sync() { if (!this.on) return null; try { this.board().catch(() => { }); const o = await this.pull(this.me.code); return o && this.hooks.pt(o) > this.hooks.pt() + 60 ? o : null } catch (e) { return null } },
};
