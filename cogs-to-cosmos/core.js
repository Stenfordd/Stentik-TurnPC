// COGS TO COSMOS – pravidla hry bez zobrazení (běží i v Node kvůli simulaci)
const { min, max, floor, ceil, round, random, sqrt, abs, sin, cos, PI, hypot, atan2, exp } = Math, TAU = PI * 2;
const clamp = (v, a, b) => v < a ? a : v > b ? b : v, pick = a => a[floor(random() * a.length)];
let S, C; // S = uložený stav, C = spočítané hodnoty
const EN = () => S && S.set.en, L = (cs, en) => EN() ? en : cs, T = a => a[EN() ? 1 : 0];
const UN = ['', 'K', 'M', 'B', 'T'];
function num(v, d) { // 1,23K  45,6M  … po T následuje aa, ab, ac …
  if (!isFinite(v)) return '∞'; if (v < 0) return '-' + num(-v, d);
  const sep = s => EN() ? s : s.replace('.', ','); if (v < 1000) return sep(v < 10 && v % 1 > .005 ? v.toFixed(d ?? (v < 1 ? 2 : 1)).replace(/\.\d*?0+$/, m => m.replace(/\.?0+$/, '')) : String(floor(v + 1e-6)));
  let e = floor(Math.log10(v) / 3 + 1e-9), m = v / 1000 ** e; if (m >= 999.5) { e++; m /= 1000 } const u = e < 5 ? UN[e] : String.fromCharCode(97 + floor((e - 5) / 26), 97 + (e - 5) % 26);
  return sep((m >= 100 ? m.toFixed(0) : m >= 10 ? m.toFixed(1) : m.toFixed(2)).replace(/\.0+$/, '')) + u;
}
const pct = v => num(v * 100, 0) + ' %';
const dur = s => { s = max(0, ceil(s)); const h = floor(s / 3600), m = floor(s % 3600 / 60); return h >= 48 ? floor(h / 24) + ' d ' + h % 24 + ' h' : h ? h + ' h ' + m + ' min' : m ? m + ' min ' + (m < 10 ? s % 60 + ' s' : '') : s + ' s' };
const arr = (n, f) => Array.from({ length: n }, (_, i) => typeof f === 'function' ? f(i) : f);
const NEW = () => ({
  v: 1, t: Date.now(), pt: 0, cogs: 0, life: 0, total: 0, lv: arr(LN, 0), cs: arr(LN, 0), it: arr(LN, 0), pw: arr(POWERS.length, 0), fw: 0, hot: 0, vault: 0,
  res: {}, inv: {}, sl: arr(LN, () => []), scrap: 0, ship: { engine: 0, hull: 0, cargo: 0 }, alt: 0, cd: 0, crates: 0, crT: 0, ord: [], ordT: 0, q: 0, bp: 0, bpT: 0, perk: {}, worlds: 0, wheel: 0, stars: 0, asc: 0, lab: 0, exp: [], tro: {},
  st: { turns: 0, fly: 0, ord: 0, chips: 0, best: 0, boxes: 0, hits: 0, merge: 0 }, pl: PLNEW(), name: '', code: '', set: { e2: 1, en: 0, snd: 1, mus: 1, buy: 1, float: 1 },
});
const own = i => S.lv[i] > 0, floors = () => { let n = 0; while (n < LN && S.lv[n] > 0) n++; return n }, has = id => !!S.res[id], perk = id => S.perk[id] || 0;
const MILES = [10, 25, 50, 100]; const miles = l => { let n = 0; for (const m of MILES) if (l >= m) n++; return n + (l > 100 ? floor((l - 100) / 50) : 0) };
const nextMile = l => MILES.find(m => m > l) || 100 + (floor((l - 100) / 50) + 1) * 50;
const pwMile = l => floor(l / 25);
const vaultCap = (l = S.vault) => 144 * 4 ** l, slots = i => max(1, 1 + S.cs[i] - (S.pl && S.pl.gal === 2 ? 1 : 0));
const FWT = () => 150 * (has('lozi') ? 2 : 1), fwMax = () => S.pl.gal === 1 ? 0 : 1 + .5 * perk('fly') + (C && C.cf || 0);
const lineUse = (i, c = C) => S.lv[i] * LINES[i].su * 2 ** miles(S.lv[i]) * c.s[i]; // milník zdvojnásobí výdělek i odběr energie
function calc() {
  S.lab = S.lab || 0; S.exp = S.exp || []; if (!S.pl || !S.pl.v) S.pl = plFix(S.pl); // starší uložené hry tohle neznají
  const n = floors(), c = C = { n, x: arr(LN, 1), s: arr(LN, 1), q: arr(LN, 1), ch: arr(LN, 1), em: arr(LN, 0), vein: arr(LN, 0), afk: arr(LN, 0), ev: arr(LN, 0), out: arr(LN, 0), base: arr(LN, 0), item: arr(LN, 0) };
  let lum = 0;
  for (let i = 0; i < LN; i++) for (const s of plSl(i)) { if (!s) continue; const k = chipK(s[1]) * (s[2] || 1); switch (s[0]) {
    case 'copper': c.s[i] /= 1 + .5 * k; break; case 'iron': c.x[i] += .5 * k; break; case 'quarry': c.q[i] += 1.5 * k; break; case 'lumber': lum += .06 * k; break; case 'ember': c.em[i] += 1.2 * k; break;
    case 'kinetic': c.x[i] += 1.4 * k; c.s[i] *= 1.8; break; case 'vein': c.vein[i] += k; break; case 'night': c.afk[i] += k; break; case 'terra': c.x[i] += .005 * k * S.lv[i]; break; case 'harvest': c.x[i] += .14 * k * n; break; case 'acid': c.ch[i] /= 1 + .35 * k; break;
    case 'mercury': c.x[i] += 3.5 * k; c.noit = c.noit || {}; if (!s[2]) c.noit[i] = 1; break; case 'void': c.x[i] += 7 * k; break } }
  // bonusy od jiných pater se sčítají, teprve pak násobí – jinak by jeden druh čipu přebil celou hru
  const nb = arr(LN, 1); for (let i = 0; i < LN; i++) for (const s of plSl(i)) { if (!s) continue; const k = chipK(s[1]) * (s[2] || 1); if (s[0] === 'lunar') for (let j = i + 1; j < LN; j++) nb[j] += .35 * k; if (s[0] === 'martian') for (const j of [i - 1, i + 1]) if (nb[j]) nb[j] += 1.1 * k }
  for (let i = 0; i < LN; i++) if (S.sl[i].some(s => s && s[0] === 'void')) for (const j of [i - 1, i + 1]) if (nb[j]) nb[j] *= .75;
  plMid(c, n, nb); // planety: odlitky, páry, vrty, roj, slučování
  c.tro = Object.keys(S.tro).length;
  c.glob = (1 + .03 * S.bpT) * 1.6 ** perk('out') * (1 + .03 * c.tro) * 8 ** S.stars * 5 ** S.wheel * (has('rem') ? 1.5 : 1) * (has('cert') ? 2 : 1) * (has('smart') ? 3 : 1) * (has('regol') ? 4 : 1) * (has('rubl') ? 3 : 1) * (has('atmo') ? 5 : 1) * (has('dyson') ? 5 : 1) * (has('prazd') ? 10 : 1) * c.pg;
  c.pow = POWERS.map((p, i) => S.pw[i] * p.su * 1.5 ** pwMile(S.pw[i]));
  c.pm = (1 + lum) * 1.5 ** perk('pow') * (has('prevod') ? 1.5 : 1) * (has('supra') ? 2 : 1) * (has('fuze') ? 3 : 1) * (has('dyson') ? 5 : 1) * 2 ** S.stars * c.pe;
  c.cap = (10 + c.pow.reduce((a, b) => a + b, 0)) * c.pm; c.use = 0;
  for (let i = 0; i < n; i++) c.use += lineUse(i, c); if (c.use > c.cap) for (const i in c.dust) if (+i < n) { c.use -= lineUse(+i, c); c.dustOn = 1 } // prach: patro při nedostatku energii nebere
  c.r = c.use > c.cap ? c.cap / c.use : 1; c.fly = S.fw * fwMax();
  // podíly z laboratoře: kolik z nejlepšího patra patro dostane navíc
  const mt = c.mt = arr(LN, 0), all = S.lv.reduce((a, b) => a + b, 0), lx = 1 + LABP * max(0, S.lab - 1); let kt = 0; c.sh = arr(LN, 0); c.pair = arr(LN, 1); c.own = arr(LN, 0); c.lab = arr(LN, 0); c.mar = arr(LN, 0);
  if (S.lab) { for (let i = 0; i < n; i++) { while (mt[i] < MODT.length && S.res[`m${i}_${mt[i]}`]) mt[i]++; c.sh[i] = MODP * mt[i] * S.lv[i] / 100 * lx } for (let k = 0; k < LABS.length; k++) if (S.res['k' + k]) kt++; if (n) c.sh[0] += MIXP * kt * all / 500 * lx; PAIRS.forEach(([a, b], k) => { if (S.res['p' + k] && b < n) { c.pair[a] += PAIRP * S.lv[b] / 100; c.pair[b] += PAIRP * S.lv[a] / 100 } }) }
  const im = (has('pas') ? 2 : 1) * (has('scan') ? 4 : 1) * 1.5 ** perk('item') * c.pi;
  c.im = im; c.inc = 0; c.veinP = has('rubl') ? .02 : .01;
  for (let i = 0; i < n; i++) {
    const X = LINES[i], cs = CASES.slice(0, S.cs[i] + 1).reduce((a, q) => a * q.x, 1);
    c.own[i] = S.lv[i] * X.v * 2 ** miles(S.lv[i]) * cs * c.x[i] * nb[i] * c.px[i] * c.glob * (i < 6 && has('kompr') ? 3 : 1) * (i > 6 && has('nabl') ? 3 : 1);
  }
  c.top = c.own.indexOf(max(...c.own)); const bestO = c.own[c.top] || 0; plShare(c, n, bestO);
  for (let i = 0; i < n; i++) {
    const ri = c.dustOn && c.dust[i] ? 1 : c.helm[i] ? c.r ** (1 / (1 + 2 * c.helm[i])) : c.r, sp = ri * (1 + c.fly * (1 + c.em[i])), sp0 = ri * (1 + c.fly), hot = S.hot > 0 ? 3 : 1; c.base[i] = c.own[i] * c.pair[i]; c.lab[i] = c.sh[i] * bestO * c.pair[i] * sp0 * hot; // podíl nezesilují čipy patra
    c.mar[i] = (c.own[i] / S.lv[i] + bestO * lx * (MODP * mt[i] / 100 + (i ? 0 : MIXP * kt / 500))) * c.pair[i]; // kolik přidá jeden další stroj
    c.out[i] = c.base[i] * sp * hot + c.lab[i]; c.item[i] = c.noit && c.noit[i] ? 0 : .22 * sqrt(S.lv[i]) * (1 + S.cs[i]) * c.q[i] * c.pq[i] * im * sp;
    c.ev[i] = c.out[i] * (1 + c.vein[i] * c.veinP * 30); c.inc += c.out[i]; c.incEV = (c.incEV || 0) + c.ev[i];
  }
  c.incEV = c.incEV || 0; return c;
}
const disc = () => .92 ** perk('cheap') * (S.pl.rel.r2 ? .8 : 1);
const costN = (c, g, l, n) => c * g ** l * (g ** n - 1) / (g - 1), maxN = (c, g, l, m) => max(0, floor(Math.log(1 + m * (g - 1) / (c * g ** l)) / Math.log(g) + 1e-9));
const powC = i => LINES[POWERS[i].need].c * POWERS[i].c, resC = r => LINES[r.need].c * r.c, labC = () => LINES[LABS[S.lab].need].c * LABS[S.lab].c, resOpen = r => own(r.need) && (!r.g || S.lab >= r.lab && S.lv[r.i] >= (r.lv || 1) && (r.g === 'm' && r.t ? has(`m${r.i}_${r.t - 1}`) : r.g !== 'k' || !r.t || has('k' + (r.t - 1)))), wheelC = w => LINES[11].c * w.c;
// kolik výzkum přidá (nebo už přidává) k celému výdělku za sekundu
const resGain = r => { const on = has(r.id), a = C.inc; if (on) delete S.res[r.id]; else S.res[r.id] = 1; calc(); const b = C.inc; if (on) S.res[r.id] = 1; else delete S.res[r.id]; calc(); return on ? [a - b, a / b - 1] : [b - a, b / a - 1] };
const lineC = i => LINES[i].c * disc() * C.ch[i], floorC = i => lineC(i) * (LINES[i].first || 1); // first = sleva na samotnou stavbu patra
function buyN(c, g, l, mode = S.set.buy, mile) { return mode === 'max' ? max(1, maxN(c, g, l, S.cogs)) : mode === 'mil' ? max(1, mile(l) - l) : mode }
const lineBuy = (i, mode) => { const l = S.lv[i], n = buyN(lineC(i), LINES[i].g, l, mode, nextMile); return [n, costN(lineC(i), LINES[i].g, l, n)] };
const powBuy = (i, mode) => { const p = POWERS[i], n = buyN(powC(i) * disc(), p.g, S.pw[i], mode, l => (floor(l / 25) + 1) * 25); return [n, costN(powC(i) * disc(), p.g, S.pw[i], n)] };
const canIt = it => (it || []).every(([i, n]) => S.it[i] >= n), can = (c, it) => S.cogs >= c && canIt(it);
function pay(c, it) { if (!can(c, it)) return false; S.cogs -= c; for (const [i, n] of it || []) S.it[i] -= n; return true }
const lineOpen = i => i < LN && i === floors() && (!LINES[i].alt || S.alt >= LINES[i].alt) && (i !== 11 || keyN() === 6);
// stavba patra nesmí chtít víc, než se vejde do skladu – hráč tak pozná, že má zvětšit sklad
const A = {
  line(i, mode) { if (!own(i)) return A.floor(i); const [n, c] = lineBuy(i, mode); if (!pay(c)) return false; const m = miles(S.lv[i]); S.lv[i] += n; calc(); return miles(S.lv[i]) > m ? 'mile' : true },
  floor(i) { if (!lineOpen(i) || !pay(floorC(i), LINES[i].build)) return false; S.lv[i] = max(1, S.pl.keep[i] || 0); delete S.pl.keep[i]; calc(); return 'floor' },
  power(i, mode) { if (i && floors() <= POWERS[i].need) return false; const [n, c] = powBuy(i, mode); if (!pay(c)) return false; const m = pwMile(S.pw[i]); S.pw[i] += n; calc(); return pwMile(S.pw[i]) > m ? 'mile' : true },
  casing(i) { const k = CASES[S.cs[i] + 1]; if (!k || !own(k.need) || S.lv[i] < k.lvl || !pay(caseC(i), k.it)) return false; S.cs[i]++; calc(); return 'mile' },
  vault() { const [c, it] = vaultC(); if (!pay(c, it)) return false; S.vault++; return 'mile' },
  lab() { const q = LABS[S.lab]; if (!q || !own(q.need) || !pay(labC(), q.it)) return false; S.lab++; calc(); return 'res' },
  res(id) { const r = RES.find(r => r.id === id); if (has(id) || !resOpen(r) || !pay(resC(r), r.it)) return false; S.res[id] = 1; calc(); return 'res' },
  ship(k) { const [c, it] = shipC(k); if (S.ship[k] >= SHIP[k].max || !pay(c, it)) return false; S.ship[k]++; return 'mile' },
  perk(id) { const p = PERKS.find(p => p.id === id), l = perk(id); if (l >= p.max || S.bp < p.c(l)) return false; S.bp -= p.c(l); S.perk[id] = l + 1; if (!S.asc && (id === 'vault' || id === 'start')) startLines(); calc(); return 'mile' },
  socket(i, k, key) { const old = S.sl[i][k]; if (key) { if (!S.inv[key]) return false; add(key, -1); const [t, l] = key.split(':'); S.sl[i][k] = [t, +l] } else S.sl[i][k] = null; if (old) add(old[0] + ':' + old[1], 1); calc(); return true },
  merge(key) { if ((S.inv[key] || 0) < 3) return false; const [t, l] = key.split(':'); add(key, -3); add(t + ':' + (+l + 1), 1); S.st.merge++; S.st.best = max(S.st.best, +l + 1); return 'mile' },
  // sloučení přímo do patra: čip v patře + dva stejné ze zásoby (chybějící se složí z nižších úrovní)
  upslot(i, k) { const s = S.sl[i][k]; if (!s || chipAv(s[0], s[1]) < 2) return false; makeChips(s[0], s[1], 2); add(s[0] + ':' + s[1], -2); s[1]++; S.st.merge++; S.st.best = max(S.st.best, s[1]); calc(); return 'mile' },
  upall() { let n = 0; for (let g = 0; g < 300; g++) { let hit = 0; for (let i = LN - 1; i >= 0; i--) for (let k = 0; k < S.sl[i].length; k++) if (A.upslot(i, k)) { n++; hit = 1 } if (!hit) break } return n },
  craft() { if (S.scrap < 20) return false; S.scrap -= 20; return rollChip() },
  crate() { if (S.crates < 1) return null; S.crates--; return openCrate() },
  order(k) { const o = S.ord[k]; if (!o || S.it[o.i] < o.n) return false; S.it[o.i] -= o.n; S.st.ord++; const r = { ...o.r }; give(r); S.ord[k] = null; S.ordT = S.ordT || 0; return r },
  skip(k) { S.ord[k] = null; return true },
  wheel() { const w = WHEEL[S.wheel]; if (!w || !own(11) || !stn(S.wheel + 1) || !pay(wheelC(w), w.it)) return false; S.wheel++; calc(); return S.wheel === 5 ? 'end' : 'mile' },
  exp(i, n, t, g, r) { const e = expCalc(i, n, t, g, r); if (S.exp.length >= expSlots() || !e || !(e.v > 0) || S.it[i] < n) return false; S.it[i] -= n; S.exp.push({ i, n, g, r, j: e.j, v: e.v, sec: e.sec, t0: Date.now(), end: Date.now() + t * 60e3, l: random() < r ? 1 : 0 }); return true },
  // návrat: kola se počítají podle toho, co továrna vydělává teď, když je to víc než při odchodu
  expback(k) { const e = S.exp[k]; if (!e || Date.now() < e.end) return false; const q = e.l ? 1 / 3 : 1; let v = e.v; if (e.g === 'cogs') v = max(v, e.sec * calm()[0]); v = e.g === 'cogs' ? v * q : max(1, round(v * q)); const r = {}; if (e.g === 'item') { S.it[e.j] = max(S.it[e.j], min(capOf(e.j), S.it[e.j] + v)); r.it = [e.j, v] } else { r[e.g] = v; give(r) } S.exp.splice(k, 1); S.st.exp = (S.st.exp || 0) + 1; r.lost = e.l; return r },
  expstop(k) { const e = S.exp[k]; if (!e || Date.now() >= e.end) return false; S.it[e.i] = max(S.it[e.i], min(capOf(e.i), S.it[e.i] + e.n)); S.exp.splice(k, 1); return true },
  world() { const g = bpGain(); if (g < 1) return false; const keep = S; plWorld(S.pl); const n = NEW(); for (const k of ['pt', 'total', 'res', 'inv', 'scrap', 'ship', 'alt', 'cd', 'crates', 'crT', 'q', 'lab', 'perk', 'stars', 'tro', 'st', 'name', 'code', 'set', 'sl', 'wheel', 'pl']) n[k] = keep[k]; n.sl = keep.sl.map(a => { a.slice(1).forEach(s => s && add(s[0] + ':' + s[1], 1)); return a.slice(0, 1) }); n.inv = keep.inv; n.bp = keep.bp + g; n.bpT = keep.bpT + g; n.worlds = keep.worlds + 1; n.asc = g; n.exp = keepExp(keep); S = n; calc(); return g }, // asc: mezi světy, hráč nejdřív utratí schémata
  begin() { if (!S.asc) return false; S.asc = 0; startLines(); calc(); return true },
  galaxy(rule) { if (S.wheel < 5) return false; const k0 = S, n = NEW(); for (const k of ['pt', 'total', 'inv', 'scrap', 'crates', 'tro', 'st', 'name', 'code', 'set', 'q', 'pl', 'ship', 'alt', 'cd']) n[k] = k0[k]; plGalaxy(n.pl, rule); k0.sl.flat().forEach(s => s && add(s[0] + ':' + s[1], 1)); n.inv = k0.inv; n.stars = k0.stars + 1; n.worlds = k0.worlds + 1; n.exp = keepExp(k0); S = n; startLines(); calc(); return true },
};
// ---- výpravy ----
const expSlots = () => 1 + (S.alt >= 100 ? 1 : 0) + (S.alt >= 2e3 ? 1 : 0), keepExp = o => (o.exp || []).filter(e => e.g === 'crates' || e.g === 'scrap'); // kola a suroviny ze starého světa by nový rozbily
const calm = () => { const f = S.fw, h = S.hot; S.fw = 0; S.hot = 0; calc(); const v = [C.inc, C.im]; S.fw = f; S.hot = h; calc(); return v }; // výdělek bez kliky a horké páry
const expRate = i => .22 * sqrt(max(1, S.lv[i])) * (1 + S.cs[i]) * C.im, expMax = (i, t) => max(1, ceil(expRate(i) * t * 60 * 3)); // víc zboží, než vyrobíš za trojnásobek cesty, už nepomůže
function expCalc(i, n, t, g, r) { // zboží se cení časem, za který ho vyrobíš; odměna roste s odmocninou zboží × času
  if (!own(i) || !(n >= 1) || !EXG[g]) return null; const T0 = t * 60, sec = sqrt(min(n / expRate(i), T0 * 3) * T0) * (1 + 1.5 * r), j = i === C.n - 1 ? max(0, C.n - 2) : C.n - 1, u = (sec / 900) ** .7;
  const mx = stn(1) ? 2 : 1; return { j, sec: .3 * sec * mx, v: g === 'cogs' ? .3 * sec * mx * calm()[0] : g === 'crates' ? floor(1.2 * u * mx) : g === 'scrap' ? floor(12 * u * mx) : floor(.5 * sec * mx * expRate(j)) };
}
const add = (key, n) => { S.inv[key] = (S.inv[key] || 0) + n; if (S.inv[key] <= 0) delete S.inv[key] };
const chipAv = (t, l) => (S.inv[t + ':' + l] || 0) + (l > 1 ? floor(chipAv(t, l - 1) / 3) : 0), canUp = (i, k) => { const s = S.sl[i][k]; return !!s && chipAv(s[0], s[1]) >= 2 };
function makeChips(t, l, n) { while ((S.inv[t + ':' + l] || 0) < n) { makeChips(t, l - 1, 3); if (!A.merge(t + ':' + (l - 1))) return } }
function startLines() { S.vault = max(S.vault, perk('vault')); const p = perk('start'); for (let i = 0; i < p; i++) S.lv[i] = max(S.lv[i], 10); if (p) { S.pw[0] = max(S.pw[0], 12); if (p > 2) S.pw[1] = max(S.pw[1], 10) } }
const caseC = i => LINES[i].c * CASES[S.cs[i] + 1].c * (i < 3 && S.cs[i] === 0 ? 40 : 1);
const vaultC = (l = S.vault) => [LINES[min(l, 11)].c * (l ? 20 : 12), [[min(l, 11), round(144 * 4 ** l * .75)], ...(l ? [[l - 1, round(144 * 4 ** l * .75)]] : [])]];
// loď: suroviny na pohon se posouvají s tím, kam už doletíš
function shipC(k, l = S.ship[k]) {
  if (k === 'engine') { // [od úrovně, surovina, kusů]
    const e = [[0, 1, 40], [3, 2, 90], [6, 4, 200], [10, 5, 350], [15, 6, 800], [21, 7, 2600], [27, 8, 8e3], [32, 9, 2e4], [37, 10, 5e4], [42, 11, 15e4]].filter(x => l >= x[0]).pop(), d = l - e[0], q = round(e[2] * 1.15 ** d);
    return [LINES[e[1]].c * 25 * 2.1 ** d, [[e[1], q], [e[1] - 1, q]]];
  }
  const t = [3, 4, 5, 6, 7, 8, 10][l] ?? 11; return [LINES[t].c * 25, [[t, [150, 350, 900, 2200, 6e3, 15e3, 9e4][l] || 1e5]]];
}
const altMax = (l = S.ship.engine) => l ? 1.5 * 1.35 ** l * (has('solar') ? 1.5 : 1) * (S.pl.rel.r0 ? 1.25 : 1) : 0, shipLook = () => S.alt >= 3.2e4 ? 4 : S.alt >= 384 ? 3 : S.alt >= 100 ? 2 : S.ship.engine >= 5 ? 1 : 0;
const shipOpen = () => own(2) || S.ship.engine > 0 || S.worlds > 0, chipsOpen = () => own(2) || S.st.chips > 0 || Object.keys(S.inv).length > 0;
const FLYCD = () => 360 * (has('tank') ? .5 : 1), PILOT = 1800, afkEnd = () => 12 * 3600 * AFKX[perk('off')] * (S.pl.gal === 1 ? 4 : 1);
const bpAt = life => life < 1e13 ? 0 : floor(2.2 * (Math.log10(life) - 12) ** 2), bpGain = (life = S.life) => max(0, bpAt(life) - S.bpT); // schémata podle nejlepšího světa
function rollChip(alt = S.alt, luck = 0) { const r = random() - luck, a = CK.filter(k => !CHIPS[k].alt || alt >= CHIPS[k].alt), by = q => a.filter(k => CHIPS[k].r === q); let t = r < .015 ? 3 : r < .12 ? 2 : r < .42 ? 1 : 0; while (!by(t).length) t--; const k = pick(by(t)), l = 1 + (S.alt >= 8e3 ? 1 : 0) + (random() < .1 ? 1 : 0), key = k + ':' + l; add(key, 1); S.st.chips++; S.st.best = max(S.st.best, l); return key }
function openCrate() { S.st.boxes++; const q = random(); if (q < .62) return { chip: rollChip() }; if (q < .82) { const n = 4 + floor(random() * 6); S.scrap += n; return { scrap: n } } const v = max(50, C.inc * 240); earn(v); return { cogs: v } }
const earn = v => { S.cogs += v; S.life += v; S.total += v };
function give(r) { if (r.cogs) earn(r.cogs); if (r.scrap) S.scrap += r.scrap; if (r.crates) S.crates += r.crates; if (r.chip) for (let i = 0; i < r.chip; i++) r.key = rollChip(); if (r.fw) S.fw = 1; return r }
function makeOrder() { const n = floors(), i = max(0, n - 1 - floor(random() * min(n, 5))), t = 180 + random() * 540, a = max(10, C.item[i] * t), N = round(min(vaultCap() * .85, a)), q = random(), r = q < .4 ? { cogs: round(max(60, C.inc * (t * .9 + 120))) } : q < .7 ? { scrap: 5 + floor(random() * 6) } : q < .92 ? { crates: 1 } : { crates: 2 }; return { i, n: N >= 100 ? round(N / 10) * 10 : N, r } }
function crank(rad) { const k = has('maz') ? 2 : 1; S.fw = min(1, S.fw + rad / TAU * .085); const v = rad / TAU * k * max(1, C.inc * .6); earn(v); S.st.turns += rad / TAU; return v }
// hlavní krok; vrací události pro zobrazení
function tick(dt, ev) {
  S.pt += dt; if (S.hot > 0) S.hot = max(0, S.hot - dt);
  const lo = has('rele') ? .34 : 0; S.fw = S.fw > lo ? max(lo, S.fw - dt / FWT()) : lo; calc();
  plTick(dt); let e = C.inc * dt;
  for (let i = 0; i < C.n; i++) { const cap = capOf(i); if (S.it[i] < cap) S.it[i] = min(cap, S.it[i] + C.item[i] * dt); if (C.vein[i] && random() < C.veinP * dt) { const v = C.out[i] * 30 * C.vein[i]; e += v; ev && ev('vein', i, v) } }
  earn(e);
  if (has('pilot') && S.crates < 12) { S.crT += dt; if (S.crT >= PILOT) { S.crT = 0; S.crates++; ev && ev('crate') } }
  if (S.lv[1]) { while (S.ord.length < 3) S.ord.push(null); if (S.ord.includes(null)) { S.ordT += dt; if (S.ordT > 25) { S.ordT = 0; S.ord[S.ord.indexOf(null)] = makeOrder(); ev && ev('order') } } }
  autoT += dt; if (perk('auto') && autoT > .5) { autoT = 0; auto(); autoRich(perk('auto')) }
}
let autoT = 0, autoN = [];
// Stavitel kupuje obaly, sklad a výzkum, až když je cena proti úsporám malá: 4× víc kol a dvojnásobek surovin (nebo plný sklad)
const RICH = 4, rich = (c, it) => S.cogs >= c * RICH && (it || []).every(([i, n]) => S.it[i] >= n && S.it[i] >= min(n * 2, capOf(i) * .98));
function autoRich(a) {
  for (let i = C.n - 1; i >= 0; i--) { const k = CASES[S.cs[i] + 1]; if (k && own(k.need) && S.lv[i] >= k.lvl && rich(caseC(i), k.it) && A.casing(i)) { autoN.push(T(k.n) + ': ' + T(LINES[i].n)); return } } if (a < 2) return;
  const [c, it] = vaultC(); if (rich(c, it) && A.vault()) { autoN.push(L('Větší sklad', 'Bigger vault')); return }
  if (LABS[S.lab] && own(LABS[S.lab].need) && rich(labC(), LABS[S.lab].it) && A.lab()) { autoN.push(L('Větší laboratoř', 'Bigger laboratory')); return }
  for (const r of RES) if (!has(r.id) && resOpen(r) && rich(resC(r), r.it) && A.res(r.id)) { autoN.push(L('Výzkum: ', 'Research: ') + T(r.n)); return }
}
function auto() {
  const a = perk('auto'), bestPow = () => { let b = -1, v = 0; for (let i = 0; i < POWERS.length; i++) { if (i && floors() <= POWERS[i].need) continue; const q = POWERS[i].su * 1.5 ** pwMile(S.pw[i]) / powBuy(i, 1)[1]; if (q > v) { v = q; b = i } } return b };
  for (let g = 0; g < 6; g++) { if (C.use > C.cap * .97) { const b = bestPow(); if (powBuy(b, 1)[1] < S.cogs * .5) { A.power(b, 1); continue } } if (a < 2) return; let b = -1, v = 0; for (let i = 0; i < C.n; i++) { const q = C.mar[i] / lineBuy(i, 1)[1]; if (q > v) { v = q; b = i } } if (b >= 0 && lineBuy(b, 1)[1] < S.cogs * .25) { A.line(b, 1); continue } break }
  if (a > 2 && lineOpen(C.n) && can(floorC(C.n), LINES[C.n].build)) A.floor(C.n);
}
// bez hráče: čtvrtinu doby 90 %, pak rovnoměrně dolů až k nule. Vrací, kolika sekundám plné výroby to odpovídá.
function afkEff(t) { const b = afkEnd(), a = b / 4, u = clamp(t - a, 0, b - a); return .9 * (min(t, a) + u - u * u / (2 * (b - a))) }
function offline(real) { // co se stalo bez hráče; patra s Nočním čipem jedou pořád
  if (!(real >= 20)) return null; const sec = real; calc(); const r = { real, eff: afkEff(real), stop: real > afkEnd(), cogs: 0, it: arr(LN, 0), crates: 0 }, lo = has('rele') ? .34 : 0; S.hot = 0; plTick(real);
  const run = (d, fw, k) => { S.fw = fw; calc(); for (let i = 0; i < C.n; i++) { const t = max(d * k, d * C.afk[i]); r.cogs += C.ev[i] * t; const a = min(max(0, capOf(i) - S.it[i]), C.item[i] * t); S.it[i] += a; r.it[i] += a } };
  const f0 = S.fw, d1 = min(sec, max(0, f0 - lo) * FWT()); if (d1 > 0) run(d1, (f0 + max(lo, f0 - d1 / FWT())) / 2, afkEff(d1) / d1); if (sec > d1) run(sec - d1, lo, (r.eff - afkEff(d1)) / (sec - d1)); S.fw = max(lo, f0 - sec / FWT()); calc(); earn(r.cogs);
  if (has('pilot')) { const k = min(max(0, 12 - S.crates), floor((S.crT + min(sec, afkEnd())) / PILOT)); S.crates += k; r.crates = k; S.crT = (S.crT + sec) % PILOT } return r;
}
// kniha úkolů: vede od kliky až do prázdna. p = [mám, potřebuju], go = kam ukázat, r = odměna
const Q = (cs, en, p, r, go) => ({ n: [cs, en], p, r, go }), LQ = (i, l, r) => Q(`${LINES[i].n[0]}: úroveň ${l}`, `${LINES[i].n[1]}: level ${l}`, () => [S.lv[i], l], r, 'f' + i), BQ = (i, r) => Q(`Postav patro: ${LINES[i].k[0]}`, `Build a floor: ${LINES[i].k[1]}`, () => [own(i) ? 1 : 0, 1], r, 'top'), RQ = (id, r) => { const q = RES.find(a => a.id === id); return Q(`Vyzkoumej: ${q.n[0]}`, `Research: ${q.n[1]}`, () => [has(id) ? 1 : 0, 1], r, 'vyzkum') }, HQ = (k, r) => Q(`Doleť do výšky ${ALTS[k][0].toLocaleString('cs')} km: ${ALTS[k][1][0]}`, `Fly ${ALTS[k][0].toLocaleString('en')} km high: ${ALTS[k][1][1]}`, () => [floor(S.alt), ALTS[k][0]], r, 'lod');
const QUESTS = [
  Q('Toč klikou: přejížděj po ní prstem dokola', 'Turn the crank: run your finger around it', () => [floor(S.st.turns), 10], { cogs: 5 }, 'klika'), BQ(0, { cogs: 10 }), LQ(0, 5, { cogs: 25 }), Q('Kup dole vodní kolo: dává strojům energii', 'Buy a water wheel below: it powers your machines', () => [S.pw[0], 1], { cogs: 40 }, 'energie'), LQ(0, 10, { cogs: 150 }), RQ('maz', { cogs: 200 }), BQ(1, { cogs: 400 }),
  Q('Roztoč kliku naplno, továrna pojede rychleji', 'Spin the crank to full speed to boost the factory', () => [floor(S.fw * 100), 99], { cogs: 500 }, 'klika'), Q('Splň zakázku', 'Complete an order', () => [S.st.ord, 1], { scrap: 8 }, 'zakazky'), RQ('rem', { cogs: 3e3 }), Q('Zvětši sklad', 'Upgrade the vault', () => [S.vault, 1], { cogs: 3e3 }, 'sklad'), LQ(1, 25, { cogs: 8e3 }), BQ(2, { crates: 1 }),
  Q('Otevři bednu', 'Open a crate', () => [S.st.boxes, 1], { scrap: 20 }, 'cipy'), Q('Vyrob čip z úlomků', 'Craft a chip from scrap', () => [S.st.chips, 2], { cogs: 2e4 }, 'cipy'), Q('Zasuň čip do patra', 'Put a chip into a floor', () => [S.sl.flat().filter(Boolean).length, 1], { crates: 1 }, 'cipy'), Q('Postav vzducholoď', 'Build the airship', () => [S.ship.engine, 1], { cogs: 6e4 }, 'lod'), Q('Vzlétni', 'Take off', () => [S.st.fly, 1], { crates: 2 }, 'lod'),
  RQ('prevod', { cogs: 3e5 }), LQ(2, 25, { cogs: 4e5 }), BQ(3, { crates: 1 }), Q('Dej patru mosazný obal', 'Give a floor a brass casing', () => [max(...S.cs), 1], { crates: 2 }, 'f0'), RQ('cert', { cogs: 4e6 }), LQ(3, 25, { crates: 1 }), Q('Sluč tři stejné čipy', 'Merge three identical chips', () => [S.st.merge, 1], { scrap: 20 }, 'cipy'), BQ(4, { crates: 2 }), RQ('pilot', { crates: 2 }), HQ(0, { crates: 3 }), Q('Splň 10 zakázek', 'Complete 10 orders', () => [S.st.ord, 10], { crates: 2 }, 'zakazky'), BQ(5, { crates: 2 }), RQ('smart', { crates: 2 }), BQ(6, { crates: 3 }),
  Q('Založ nový svět', 'Start a new world', () => [S.worlds, 1], { crates: 3 }, 'svet'), HQ(1, { crates: 3 }), Q('Měj čip úrovně 3', 'Own a level 3 chip', () => [S.st.best, 3], { scrap: 40 }, 'cipy'), HQ(2, { crates: 5 }), BQ(7, { crates: 4 }), RQ('regol', { crates: 3 }), Q('Založ třetí svět', 'Start your third world', () => [S.worlds, 3], { crates: 4 }, 'svet'), HQ(3, { crates: 5 }), BQ(8, { crates: 5 }), RQ('fuze', { crates: 4 }), HQ(4, { crates: 5 }), BQ(9, { crates: 5 }), Q('Měj čip úrovně 5', 'Own a level 5 chip', () => [S.st.best, 5], { scrap: 100 }, 'cipy'), HQ(5, { crates: 6 }), BQ(10, { crates: 6 }), HQ(6, { crates: 8 }), BQ(11, { crates: 8 }), Q('Dokonči Kosmické kolo', 'Finish the Cosmic Wheel', () => [S.wheel, 5], { crates: 12 }, 'svet'), Q('Vstup do nové galaxie', 'Enter a new galaxy', () => [S.stars, 1], { crates: 12 }, 'svet')];
const quest = () => QUESTS[S.q], questDone = () => { const q = quest(); if (!q) return false; const [a, b] = q.p(); return a >= b };
function claim() { if (!questDone()) return null; const r = { ...quest().r }; if (r.cogs) r.cogs = max(r.cogs, C.inc * 60); S.q++; return give(r) }
// trofeje: každá +3 % ke všemu
const TROPHY = []; const tr = (id, ic, list, f, n) => list.forEach((v, i) => TROPHY.push({ id: id + i, ic, v, f, n: () => n(v) }));
tr('turn', 'cog', [100, 1e3, 1e4], () => S.st.turns, v => [`${v.toLocaleString('cs')} otoček klikou`, `${v.toLocaleString('en')} crank turns`]);
tr('tot', 'cog', [1e6, 1e9, 1e12, 1e15, 1e18, 1e21, 1e24, 1e27, 1e30, 1e35, 1e40], () => S.total, v => [`Vydělej celkem ${num(v)}`, `Earn ${num(v)} in total`]);
tr('lvl', 'it0', [50, 100, 150, 200, 250, 300], () => max(...S.lv), v => [`Patro na úrovni ${v}`, `A floor at level ${v}`]);
tr('flo', 'it5', [3, 6, 8, 10, 12], () => floors(), v => [`${v} pater najednou`, `${v} floors at once`]);
tr('fly', 'lod', [1, 10, 50, 200], () => S.st.fly, v => [`Počet letů: ${v}`, `Flights: ${v}`]);
tr('bos', 'truhla', [1, 10, 50], () => S.st.boss || 0, v => [`Poražení strážci: ${v}`, `Guardians beaten: ${v}`]);
tr('ser', 'velkolo', [30, 80, 150], () => S.st.ser || 0, v => [`Série ${v} v jednom letu`, `A streak of ${v} in one flight`]);
[['Bouřlivák', 'Stormwing'], ['Hvězdný kraken', 'Star Kraken'], ['Oko prázdnoty', 'Void Eye']].forEach((g, k) => TROPHY.push({ id: 'gk' + k, ic: 'truhla', v: 1, f: () => (S.st.gk || [0, 0, 0])[k], n: () => [`Poražený ${g[0]}`, `${g[1]} beaten`] }));
ALTS.forEach((a, i) => TROPHY.push({ id: 'alt' + i, ic: 'lod', v: a[0], f: () => S.alt, n: () => [`Doleť: ${a[1][0]}`, `Reach: ${a[1][1]}`] }));
tr('ord', 'zakazka', [10, 50, 200, 1000], () => S.st.ord, v => [`Splněné zakázky: ${v}`, `Orders completed: ${v}`]);
tr('exp', 'zakazka', [1, 10, 50, 200], () => S.st.exp || 0, v => [`Dokončené výpravy: ${v}`, `Expeditions finished: ${v}`]);
tr('chp', 'c_iron', [10, 50, 250, 1000], () => S.st.chips, v => [`Získané čipy: ${v}`, `Chips found: ${v}`]);
tr('chl', 'c_void', [3, 5, 7, 9], () => S.st.best, v => [`Čip úrovně ${v}`, `A level ${v} chip`]);
tr('vyz', 'vyzkum', [10, 30, 60, 100, 153], () => Object.keys(S.res).length, v => [`Hotové výzkumy: ${v}`, `Research done: ${v}`]);
tr('wor', 'svet', [1, 3, 6, 10, 20], () => S.worlds, v => [`Založené světy: ${v}`, `Worlds started: ${v}`]);
tr('sta', 'hvezda', [1, 3], () => S.stars, v => [`Galaxie: ${v}`, `Galaxies: ${v}`]);
function trophies() { const n = []; for (const t of TROPHY) if (!S.tro[t.id] && t.f() >= t.v) { S.tro[t.id] = 1; n.push(t) } if (n.length) calc(); return n }

