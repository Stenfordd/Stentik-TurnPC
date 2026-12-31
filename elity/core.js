// CtC: ELITY – pravidla bez zobrazení (běží i v Node kvůli simulaci)
const { min, max, floor, ceil, round, random, sqrt, abs, sin, cos, PI, hypot, atan2, exp, log } = Math, TAU = PI * 2;
const clamp = (v, a, b) => v < a ? a : v > b ? b : v, pick = a => a[floor(random() * a.length)], arr = (n, f) => Array.from({ length: n }, (_, i) => typeof f === 'function' ? f(i) : f), rnd = (a, b) => a + random() * (b - a);
let S, C, EV = () => { }; const EN = () => S && S.set.en, L = (cs, en) => EN() ? en : cs, T = a => a[EN() ? 1 : 0];
const UN = ['', 'K', 'M', 'B', 'T'];
function num(v, d) {
  if (!isFinite(v)) return '∞'; if (v < 0) return '-' + num(-v, d); const sep = s => EN() ? s : s.replace('.', ','), tr = s => s.includes('.') ? s.replace(/\.?0+$/, '') : s;
  if (v < 1000) return sep(tr(v < 10 && v % 1 > .005 ? v.toFixed(d ?? (v < 1 ? 2 : 1)) : d && v < 100 ? v.toFixed(d) : String(floor(v + 1e-6))));
  let e = floor(Math.log10(v) / 3 + 1e-9), m = v / 1000 ** e; if (m >= 999.5) { e++; m /= 1000 } const u = e < 5 ? UN[e] : String.fromCharCode(97 + floor((e - 5) / 26), 97 + (e - 5) % 26); return sep(tr(m >= 100 ? m.toFixed(0) : m >= 10 ? m.toFixed(1) : m.toFixed(2))) + u;
}
const dur = s => { s = max(0, ceil(s)); const h = floor(s / 3600), m = floor(s % 3600 / 60); return h >= 48 ? floor(h / 24) + ' d ' + h % 24 + ' h' : h ? h + ' h ' + m + ' min' : m ? m + ' min' : s + ' s' };
const NEW = () => ({
  v: 1, t: Date.now(), pt: 0, z: 1, top: 1, best: 1, k: 0, gold: 0, life: 0, tap: 1, sl: arr(8, 0), pa: arr(8, ''), ro: {}, ch: {}, gv: {}, gs: ['', '', ''], pity: 0, adv: 1,
  core: 0, coreT: 0, perk: {}, doc: '', runs: 0, asc: 0, rel: {}, tro: {}, seen: {}, q: 0, w: 0, st: { tap: 0, kill: 0, elite: 0, chip: 0, boss: 0, thr: 0, act: 0, combo: 0 }, cd: {}, run: {}, way: null, offer: null, wn: 0, af: 0, fn: 0, ft: 0, fp: 0, set: { way: 0, en: 0, snd: 1, mus: 1, fx: 1, buy: 1 },
});
// ---- čísla ----
const HG = 1.58, H0 = 20, GR = .32, BHP = 10, SG = 1.07, TG = 1.066; // růst výdrže na zónu, základ, kola z výdrže, násobek bosse, zdražování
const worldOf = z => floor((z - 1) / 25) % 8, loopOf = z => floor((z - 1) / 200), inW = z => (z - 1) % 25 + 1, isBoss = z => z % 5 === 0;
const zHP = z => H0 * HG ** (min(z, 201) - 1) * 1.5 ** max(0, z - 201) * 1.6 ** min(floor((z - 1) / 25), 40), bossAt = z => BK.find(k => BOSS[k].w === worldOf(z) && BOSS[k].z === inW(z)) || '';
const seg = z => floor((z - 1) / 5), risk = (z = S.z) => S.way && seg(z) === seg(S.top) ? S.way.r : '', need = z => isBoss(z) ? 1 : 10 - (S.perk.less || 0) + (risk(z) === 'mlha' ? 3 : 0), perk = k => S.perk[k] || 0;
const lvMul = l => l * 2 ** (floor(l / 25) + (l >= 100 ? 1 : 0)), nextMile = l => (floor(l / 25) + 1) * 25;
// elita v partě: klíč 'copper' nebo 'copper+ember'; hvězdy s; síla p roste s hvězdami
const keyOf = a => a.slice().sort((x, y) => CK.indexOf(x) - CK.indexOf(y)).join('+'), chipsOf = k => k.split('+');
const pow = k => { const r = S.ro[k]; return r ? (1 + .3 * (r.s - 1)) * (k.includes('+') ? .75 : 1) : 0 }, tierOf = k => { const a = chipsOf(k); return a.reduce((q, c) => q + CHIPS[c].t, 0) * (a.length > 1 ? .8 : 1) }, edmg = k => tierOf(k) * (1 + .5 * (S.ro[k].s - 1));
const ename = (k, m) => EN() ? chipsOf(k).map(c => CHIPS[c].n[1]).join(' ') + ' ' + MOBS[m].n[1] : chipsOf(k).map(c => CHIPS[c].n[0]).join(' ') + ' ' + MOBS[m].n[0];
const slotN = () => SLOTS.filter(s => max(S.best, S.top) >= s.z).length, inParty = k => S.pa.indexOf(k);
function calc() {
  const c = C = { p: {}, f: {} }; for (const k in FX) c.f[k] = 0; for (const b in S.rel) if (BOSS[b]) c.f[BOSS[b].f] += BOSS[b].v * (1 + .5 * (S.rel[b] - 1));
  for (const k of CK) c.p[k] = 0; const n = slotN(); for (let i = 0; i < n; i++) if (S.pa[i] && S.ro[S.pa[i]] && S.sl[i]) for (const q of chipsOf(S.pa[i])) c.p[q] += pow(S.pa[i]);
  const u = k => S.run[k] || (BOONS[k].add ? 0 : 1); c.g = {}; for (const k of S.gs) if (k) c.g[k] = S.gv[k] || 0; const g = k => c.g[k] || 0, p = c.p;
  c.tro = Object.keys(S.tro).length; const hand = S.doc === 'ruka', team = S.doc === 'parta';
  c.all = 1.3 ** perk('all') * (1 + .05 * S.coreT ** .8) * (1 + .03 * c.tro) * (1 + c.f.all) * (1 + .08 * p.ember) * (1 + .25 * p.void) * u('all');
  c.boss = (1 + .15 * p.terra) * (1 + c.f.boss); c.gold = 1.5 ** perk('gold') * (1 + .2 * p.gravity) * (1 + c.f.gold) * (1 + .02 * c.tro) * u('gold');
  c.sp = 1 + .08 * p.copper; c.crit = min(.6, .06 * p.mercury); const pm = 1.4 ** perk('par') * (team ? 2.5 : hand ? .6 : 1) * (1 + .2 * p.martian) * (1 + c.f.party) * c.sp * (1 + 3 * c.crit) * u('par');
  c.d = arr(8, i => i < n && S.pa[i] && S.ro[S.pa[i]] && S.sl[i] ? SLOTS[i].d * lvMul(S.sl[i]) * edmg(S.pa[i]) * pm * c.all : 0); c.dps = c.d.reduce((a, b) => a + b, 0);
  c.tapB = lvMul(S.tap) * 1.5 ** perk('tap') * (hand ? 5 : team ? .4 : 1) * (1 + .2 * p.iron) * (1 + c.f.tap) * (1 + .4 * g('iron')) * (g('mercury') ? 1 + .8 * g('mercury') : 1) * c.all * u('tap'); c.tap = c.tapB + c.dps * (hand ? .08 : .03); // ťuknutí bere i kousek síly party
  c.tcr = .04 * perk('crit'); c.hold = max(hand ? 5 : 0, g('kinetic') ? 3 + 1.5 * g('kinetic') : 0);
  c.time = 30 + 2 * perk('time') + 1.5 * p.lunar + c.f.time + u('time'); c.elite = (.08 + .012 * perk('elite')) * (1 + .12 * p.dust) * (1 + c.f.elite); c.drop = .4 * (1 + .12 * g('dust')) * (1 + c.f.drop);
  c.cd = (1 + .08 * perk('cd')) * (1 + .1 * p.flare) * (1 + c.f.cd) * (1 + u('cd')); c.next = .42 / (1 + .15 * p.kinetic); c.auto = max(team ? 1 : 0, perk('auto')); c.defl = max(team ? .25 : 0, [0, 0, .2, .35, .5][perk('auto')]); return c;
}
// ---- nákupy ----
const costN = (c, g, l, n) => c * g ** l * (g ** n - 1) / (g - 1), maxN = (c, g, l, m) => max(0, floor(log(1 + m * (g - 1) / (c * g ** l)) / log(g) + 1e-9));
function buy(k, mode = S.set.buy) { // 'tap' nebo číslo místa → [kolik, cena]
  const t = k === 'tap', c = t ? 5 : SLOTS[k].c, g = t ? TG : SG, l = t ? S.tap : S.sl[k]; const n = mode === 'max' ? max(1, maxN(c, g, l, S.gold)) : mode === 'mil' ? nextMile(l) - l : mode; return [n, costN(c, g, l, n)];
}
const starC = k => { const s = S.ro[k].s; return s }, starOk = k => chipsOf(k).every(c => (S.ch[c] || 0) >= starC(k)), gvC = c => (S.gv[c] || 0) + 1;
const RSZ = 30, coreGain = (z = S.top) => z <= RSZ ? 0 : floor(((z - 22) / 9) ** 2.1 * 1.02 ** z);
// ---- boj ----
let E = null, wait = 0, tapN = 0, burn = 0, burnT = 0, pool = 0, poolT = 0, combo = 0, comboT = 0, fx = {}, threats = [], bT = 0, bAge = 0, atkT = 0, atkI = 0, addT = 0, stun = 0, weak = 0, party = [], storm = 0, pullN = 0, autoT = 0, hitT = 0, failed = 0, uid = 0;
const alive = () => E && E.hp > 0;
function spawn() {
  const z = S.z, w = WORLDS[worldOf(z)], lp = loopOf(z), rk = risk(); let hp = zHP(z) * (rk === 'tuhy' ? 1.6 : rk === 'peklo' ? 3 : 1), e; threats = []; bAge = 0; atkT = 3; atkI = 0; stun = 0; addT = 0;
  if (isBoss(z)) {
    const id = bossAt(z); e = id ? { boss: id, chips: [], n: T(BOSS[id].n), m: '' } : (() => { const cn = min(w.max, 1 + (inW(z) > 10 && w.max > 1 ? 1 : 0) + (w.max > 2 && inW(z) > 15 ? 1 : 0)), ch = [], src = w.chips.slice(); while (ch.length < cn) ch.push(src.splice(floor(random() * src.length), 1)[0]); const m = pick(w.mobs); return { champ: 1, chips: ch.sort((a, b) => CK.indexOf(a) - CK.indexOf(b)), m, n: '' } })();
    hp *= BHP * (id ? 1.5 : 1); e.B = 1; bT = C.time - (rk === 'spech' ? 8 : 0); e.T = bT; e.rk = rk; addT = 0;
  } else {
    const m = pick(w.mobs); e = { m, chips: [], n: '' }; let el = random() < C.elite * (rk === 'elity' ? 4 : 1) && z > 2 || storm; if (z === 2 && S.k === 3 && !Object.keys(S.ro).length) el = 2; // první elita přijde vždycky
    if (el) { const mx = max(1, min(3, w.max + (lp ? 1 : 0))); let cn = el === 2 ? 1 : 1 + (mx > 1 && random() < .3 || storm > 1 ? 1 : 0); cn += mx > 2 && cn > 1 && random() < .25 ? 1 : 0; storm = 0; const src = (lp ? CK : w.chips).slice(), ch = []; while (ch.length < cn && src.length) ch.push(el === 2 ? 'copper' : src.splice(floor(random() * src.length), 1)[0]); e.chips = ch.sort((a, b) => CK.indexOf(a) - CK.indexOf(b)); if (el === 2) e.m = 'hnil'; hp *= (1.8 + .7 * cn) * (rk === 'elity' ? 2.5 : 1) }
    if (m === 'skit' && !e.chips.length) e.sw = 3;
    if (MOBS[e.m].tr === 'stit' || rk === 'stity') e.sh = 4 + e.chips.length * 3;
  }
  if (e.chips.length) e.n = ename(e.chips.join('+'), e.m); else if (e.m) e.n = T(MOBS[e.m].n); e.id = ++uid; e.hp = e.mhp = hp; e.age = 0; e.spot = e.chips.length ? 3 : 0; e.spotOn = 0; E = e; if (e.boss) S.seen[e.boss] = 1; EV('spawn', e);
}
const bossK = () => E && (E.B || E.chips.length) ? 1 : 0;
function enemyMul() { // co všechno mění poškození do nepřítele
  let m = 1; if (E.B) m *= C.boss * (1 + .02 * C.p.acid * bAge); if (fx.ember > 0) m *= 1 + fx.emberV; if (weak > 0) m *= 2; if (threats.some(t => t.k === 'shield')) m *= .15; if (threats.some(t => t.k === 'add')) m *= .5; if (threats.some(t => t.hide)) m = 0; if (threats.some(t => t.k === 'core')) m *= 1.5; return m
}
function hurt(d, src) { if (!alive() || !(d > 0)) return; E.hp -= d; if (E.hp <= 0) { E.hp = 0; die() } }
function reward(e) { return e.mhp / (e.B ? BHP * .55 : 1) * GR * C.gold * (e.chips.length ? 1.5 + e.chips.length : 1) / 1.6 ** (floor((S.z - 1) / 25) * .35) * (risk() === 'sber' ? .67 : 1) }
const earn = v => { S.gold += v; S.life += v };
function die() {
  const e = E; const v = reward(e); earn(v); S.st.kill++; EV('kill', e, v); if (e.chips.length && !e.B) S.st.elite++;
  if (e.chips.length) drop(e);
  if (e.boss) { S.st.boss++; const q = BOSS[e.boss], first = !S.rel[e.boss]; if (first || random() < .12) { S.rel[e.boss] = (S.rel[e.boss] || 0) + 1; EV('relic', e.boss, first) } if (q.chip) chipGet(q.chip, first ? 3 : 1, e); calc() }
  E = null; threats = []; fx.lunarB = 0; wait = C.next * (e.B ? 3 : 1); S.k += e.sw && S.k < need(S.z) ? 1 : 1;
  if (pullN > 0 && !e.B) { pullN--; wait = .06 }
  if (S.z === S.top || S.k >= need(S.z)) if (S.k >= need(S.z)) { if (S.z === S.top) { if (e.B) { wayDone(); S.fn = S.af = 0 } S.top++; if (S.top > S.best) S.best = S.top; if (e.B) wayOffer(); EV('zone') } S.k = 0; if (S.adv) S.z++; const w = floor((S.z - 1) / 25); if (S.z > 1 && inW(S.z) === 1 && S.adv && w > S.w) { S.w = w; EV('world', worldOf(S.z)) } }
}
function drop(e) { // čip z elity; když ho ještě nemáš v partě, elita se přidá
  const ch = C.drop + S.pity * .2; if (random() > ch && Object.keys(S.ro).length) { S.pity++; return } S.pity = 0; const key = keyOf(e.chips);
  if (e.chips.length > 1 && !S.ro[key] && e.chips.length < 3 && random() < .45) return join(key, e.m); chipGet(pick(e.chips), e.B ? 2 : 1, e);
}
function join(key, m) { S.ro[key] = { m, s: 1 }; S.st.combo = Object.keys(S.ro).filter(k => k.includes('+')).length; const n = slotN(), i = S.pa.findIndex((q, i) => i < n && !q); if (i >= 0) { S.pa[i] = key; if (!S.sl[i] && i === 0) S.sl[0] = 1 } calc(); EV('join', key, i) }
function chipGet(c, n, e) { S.st.chip += n; if (!S.ro[c]) { join(c, e.m || pick(WORLDS[worldOf(S.z)].mobs)); n-- } if (n > 0) { S.ch[c] = (S.ch[c] || 0) + n; EV('chip', c, n) } }
// ---- ťukání; x, y jsou 0 až 1 v aréně ----
function tap(x, y, auto) {
  S.st.tap++; tapN++; if (threats.some(t => t.k === 'mirror')) { if (!auto) { hitParty(threats.find(t => t.k === 'mirror')); threats = threats.filter(t => t.k !== 'mirror') } return 'mirror' }
  if (x !== undefined) { let b = null, bd = 1e9; for (const t of threats) if (t.r) { const d = hypot(t.x - x, (t.y - y) * AR); if (d < t.r && d < bd) { bd = d; b = t } } if (b) return poke(b) }
  if (!alive()) return ''; const g = k => C.g[k] || 0; let d = C.tap, big = 0;
  if (g('copper') && tapN % 8 === 0) { d *= 6 * g('copper'); big = 'zap' } if (g('void') && tapN % 25 === 0) { d *= 40 * g('void'); big = 'void' }
  if (g('terra') && bossK()) d *= 1 + .7 * g('terra'); if (g('martian')) { combo = min(combo + 1, 30 * g('martian')); comboT = 1.2; d *= 1 + combo / 100 } if (fx.mercN > 0) { fx.mercN--; d *= fx.mercV; big = 'crit' }
  if (random() < C.tcr) { d *= 5; big = big || 'crit' } if (g('gravity')) earn(reward(E) * .02 * g('gravity')); if (g('flare')) for (const k in S.cd) S.cd[k] = max(0, S.cd[k] - .04 * g('flare')); if (g('lunar') && E.B && addT < 8) { const q = min(.04 * g('lunar'), 8 - addT); addT += q; bT += q }
  if (g('ember')) { burn += d * .35 * g('ember'); burnT = 3 } if (g('acid')) { pool += d * .6 * g('acid'); poolT = 5 }
  if (E.spotOn > 0 && x !== undefined && !auto) { const s = SPOT(); if (hypot(s[0] - x, (s[1] - y) * AR) < .11) { d *= 6; big = 'spot'; E.spotOn = 0; E.spot = 4 } }
  const co = threats.find(t => t.k === 'core'); if (co) { d *= 4; big = big || 'crit' } for (const t of threats) if (t.k === 'shield' || t.k === 'charge') { poke(t); if (t.k === 'shield') { d *= 1 / .15 * .5 } }
  if (E.sh > 0) { E.sh--; if (E.sh <= 0) EV('shbreak') } d *= enemyMul(); EV('tap', d, big, x, y); hurt(d, 'tap'); return big || 'hit';
}
let AR = .72, SPY = .55; const EX = .7, SPOT = () => [EX, SPY]; // místo čipu na nepříteli; AR mění draw.js
// ---- útoky bossů: každý přidá jednu nebo víc hrozeb. t = čas, n = ťuknutí, r = velikost, fail = co se stane, když to nestihneš ----
const add = o => { if (['core', 'charge', 'shield'].includes(o.k)) o.y = SPY - .07; const t = { T: o.t, id: ++uid, n: 1, d: 0, x0: o.x, y0: o.y, x: EX, y: .45, ...o }; t.N = t.n; threats.push(t); return t }, HZ = () => 1 + .04 * min(12, floor(S.z / 25)); // s dalšími světy jsou útoky o něco rychlejší
const ATK = {
  rush() { add({ k: 'rush', x: rnd(.3, .45), y: rnd(.4, .7), r: .16, n: 3, t: 2.6 / HZ(), fail: ['stun', 2.5] }) },
  quake() { const y = rnd(.55, .75); for (let i = 0; i < 2; i++) add({ k: 'quake', x: .18 + i * .26, y: y + (i ? .06 : -.04), r: .13, t: (2.5 + i * .5) / HZ(), fail: ['stun', 1.6] }) },
  rings() { for (let i = 0; i < 3; i++) add({ k: 'ring', x: rnd(.15, .85), y: rnd(.25, .78), r: .12, d: i * .45, t: 2.3 / HZ(), fail: ['stun', 1.2] }) },
  spears() { for (let i = 0; i < 3; i++) add({ k: 'spear', x: .16 + i * .17 + rnd(-.03, .03), y: .1, y1: .72, r: .12, d: i * .4, t: 2.4 / HZ(), fail: ['stun', 1.3] }) },
  orbs() { for (let i = 0; i < 3; i++) add({ k: 'orb', x: .62, y: .35 + i * .1, x1: rnd(.12, .35), y1: rnd(.4, .8), r: .12, d: i * .5, t: 3 / HZ(), fail: ['stun', 1.3] }) },
  rain() { for (let i = 0; i < 4; i++) add({ k: 'drop', x: rnd(.1, .55), y: .08, y1: rnd(.6, .8), r: .11, d: i * .35, t: 2.3 / HZ(), fail: ['time', 1] }) },
  charge() { add({ k: 'charge', x: EX, y: .45, r: .3, n: 12, t: 3.6 / HZ(), fail: ['stun', 4] }) },
  shield() { add({ k: 'shield', x: EX, y: .45, r: .3, n: 14, t: 9, fail: null }) },
  core() { add({ k: 'core', x: EX, y: .47, t: 3.5, fail: null }) },
  adds() { for (let i = 0; i < 3; i++) add({ k: 'add', x: .42 + i * .1, y: .42 + (i % 2) * .22, r: .11, n: 2, t: 9, fail: ['time', 1] }) },
  totems() { for (let i = 0; i < 2; i++) add({ k: 'totem', x: i ? .9 : .47, y: .66, r: .13, n: 6, t: 12, heal: .012, fail: null }) },
  drink() { add({ k: 'drink', x: .56, y: .38, r: .15, n: 5, t: 2.7 / HZ(), fail: ['heal', .14] }) },
  sand() { add({ k: 'sand', x: .5, y: .5, r: .5, n: 8, t: 5, fail: null, dim: 1 }) },
  grav() { for (let i = 0; i < 3; i++) add({ k: 'lift', x: .13 + i * .15, y: .72, y1: .3, r: .12, n: 2, d: i * .2, t: 3 / HZ(), fail: ['stun', 1.5] }) },
  hop() { const p = pick([[.25, .4], [.5, .3], [.85, .62], [.3, .68]]); add({ k: 'hop', x: p[0], y: p[1], r: .17, n: 2, t: 2.6 / HZ(), hide: 1, fail: ['stun', 2] }) },
  bury() { const g = floor(random() * 4); for (let i = 0; i < 4; i++) add({ k: 'mound', x: [.2, .45, .7, .88][i], y: [.6, .72, .62, .74][i], r: .12, t: 3.6 / HZ(), ok: i === g, hide: i === g ? 1 : 0, grp: 1, fail: i === g ? ['stun', 3] : null }) },
  clones() { const g = floor(random() * 3); for (let i = 0; i < 3; i++) add({ k: 'clone', x: [.45, .69, .9][i], y: [.5, .4, .55][i], r: .13, t: 4.2 / HZ(), ok: i === g, hide: i === g ? 1 : 0, grp: 1, fail: i === g ? ['heal', .08] : null }) },
  sun() { add({ k: 'sun', x: .3, y: .3, r: .16, n: 4, t: 3 / HZ(), fail: ['stun', 4] }) },
  floor() { for (let i = 0; i < 4; i++) add({ k: 'tile', x: .12 + i * .14, y: .78, r: .1, d: i * .25, t: 2.4 / HZ(), fail: ['stun', 1.4] }) },
  mirror() { add({ k: 'mirror', x: .3, y: .5, t: 1.9, fail: null }) },
  hands() { for (let i = 0; i < 2; i++) add({ k: 'hand', x: i ? .92 : .44, y: .6, r: .15, n: 6, t: 4.4 / HZ(), fail: ['stun', 2.5] }) },
};
function hitParty(t) { // útok prošel
  const f = t.fail || ['stun', 2]; if (fx.iron > 0) { EV('block', t); return } if (f[0] === 'stun') stun = max(stun, f[1]); else if (f[0] === 'heal') { E.hp = min(E.mhp, E.hp + E.mhp * f[1]); EV('heal', f[1]) } else bT -= f[1]; EV('hurt', t, f);
}
function poke(t) {
  if (t.d > 0) return 'miss'; if (t.grp) { if (t.ok) { threats = threats.filter(q => !q.grp); won(t) } else { t.gone = 1; threats = threats.filter(q => q !== t); bT -= 1.5; EV('fake', t) } return 'thr' }
  t.n--; EV('poke', t); if (t.n <= 0) { threats = threats.filter(q => q !== t); won(t) } return 'thr';
}
function won(t) { S.st.thr++; EV('won', t); if (['sand', 'add', 'totem'].includes(t.k) && threats.some(q => q.k === t.k)) return; if (!threats.length || t.k === 'shield') weak = max(weak, 1.8) } // odražený útok = boss chvíli bere dvojnásobek
function bossStep(dt) {
  bAge += dt; if (fx.terra > 0) { } else bT -= dt; for (const t of threats) if (t.heal && t.d <= 0) E.hp = min(E.mhp, E.hp + E.mhp * t.heal * dt);
  for (const t of threats.slice()) { if (t.d > 0) { t.d -= dt; continue } t.t -= dt; const q = 1 - t.t / t.T; if (t.x1 !== undefined) t.x = t.x0 + (t.x1 - t.x0) * q; if (t.y1 !== undefined) t.y = t.y0 + (t.y1 - t.y0) * q; if (t.t <= 0) { threats = threats.filter(q => q !== t); if (t.fail && (t.ok || !t.grp)) { if (t.grp) threats = threats.filter(q => !q.grp); if (random() < C.defl) won(t); else hitParty(t) } else if (t.k === 'mirror') won(t) } }
  if (E.boss) { const q = BOSS[E.boss], ph = q.ph ? min(3, floor((1 - E.hp / E.mhp) * 4)) : 0, a = q.ph ? q.ph[ph] : q.a; if (q.ph && ph !== E.ph) { E.ph = ph; if (bAge > .5) { threats = []; atkT = 1.4; EV('phase', ph) } } if (!threats.length) { atkT -= dt; if (atkT <= 0) { const k = a[atkI++ % a.length]; ATK[k](); atkT = q.every / HZ() * .55 / (E.rk === 'zuri' ? 1.5 : 1); if (E.rk === 'zuri') for (const t of threats) t.t = t.T *= .8; EV('attack', k) } } }
  if (bT <= 0 && alive()) { failed = S.z; EV('fail', E); E = null; threats = []; stun = 0; wait = 1; if (S.z > 1) { S.z--; S.k = 0 } S.adv = 0; autoFail() }
}
// ---- cesty ----
function wayOffer() { // lehká, střední, těžká; odměny se neopakují
  const bs = Object.keys(BOONS).sort(() => random() - .5); S.offer = [1, 2, 3].map((l, i) => ({ r: pick(Object.keys(RISKS).filter(k => RISKS[k].l === l && (S.wn > 1 || l < 3 || k !== 'tma'))), b: bs[i], l })); if (S.set.way) wayPick(S.set.way - 1); else EV('way')
}
function wayPick(i) { const o = S.offer && S.offer[i]; if (!o) return false; S.way = o; S.offer = null; S.wn++; EV('waypick', o); return true }
function wayDone() { // boss padl, odměna platí do konce výpravy
  const w = S.way; S.way = null; if (!w) return; const b = BOONS[w.b], v = b.v[w.l - 1]; if (w.b === 'chip') { const cs = WORLDS[worldOf(S.top)].chips; for (let i = 0; i < v; i++) chipGet(pick(cs), 1, E || { m: pick(WORLDS[worldOf(S.top)].mobs) }) } else S.run[w.b] = b.add ? (S.run[w.b] || 0) + v : (S.run[w.b] || 1) * v; calc(); EV('boon', w)
}
// ---- automatické cestování (S.set.way 1–3): po prohře sbírá v zóně před bossem a pak to zkusí znovu ----
const might = () => C.dps * C.boss + C.tapB; // podle čeho pozná, že je parta silnější
function autoFail() { if (!S.set.way) return; S.af = 1; S.fn++; S.ft = S.pt + min(240, 30 * 2 ** (S.fn - 1)); S.fp = might() }
function autoGo() { // znovu po odpočtu, nebo hned jak parta zesílí o čtvrtinu; po čtyřech prohrách ubere na obtížnosti
  if (!S.af || !S.set.way || S.adv || S.pt < S.ft && might() < S.fp * 1.25) return; if (S.fn > 3 && S.way && S.way.l > 1) { S.way = null; S.fn = 0; EV('wayeasy') } S.af = 0; S.adv = 1; if (S.z !== S.top) A.zone(S.top); EV('autogo')
}
// ---- schopnosti ----
const actOf = k => chipsOf(k)[0], ready = k => !(S.cd[k] > 0);
function act(key) { // obě schopnosti u komba naráz, za delší nabíjení
  if (!S.ro[key] || inParty(key) < 0 || !S.sl[inParty(key)] || !ready(key) || !alive() && !key.includes('dust')) return false; const p = pow(key), cs = chipsOf(key); let cd = 0;
  for (const c of cs) {
    cd = max(cd, CHIPS[c].cd); const D = C.dps + C.tapB * 2; switch (c) {
      case 'copper': hurt(D * 8 * p * (alive() ? enemyMul() : 0), 'act'); break; case 'iron': fx.iron = 6 + 2 * p; break; case 'ember': fx.ember = 8; fx.emberV = .5 + .25 * p; break; case 'terra': fx.terra = 3 + 2 * p; break; case 'kinetic': fx.kin = 8; fx.kinV = 6 + 3 * p; break;
      case 'lunar': fx.lunar = 8; fx.lunarV = 1.5 + .5 * p; break; case 'gravity': pullN = 2 + floor(p); break; case 'martian': fx.mars = 6; fx.marsV = 2 + .7 * p; break; case 'dust': storm = p >= 3 ? 2 : 1; break; case 'acid': if (alive()) hurt(E.mhp * min(.3, .06 + .03 * p), 'act'); break;
      case 'mercury': fx.mercN = 10; fx.mercV = 4 + 3 * p; break; case 'flare': for (const k in S.cd) if (k !== key) S.cd[k] = max(0, S.cd[k] - 10 - 5 * p); break; case 'void': hurt(D * 25 * p * (alive() ? enemyMul() : 0), 'act'); break;
    }
  } S.cd[key] = cd * (cs.length > 1 ? 1.25 : 1); S.st.act++; EV('act', key); return true;
}
let kinA = 0;
function step(dt) {
  if (S.offer) return;
  S.pt += dt; for (const k of ['iron', 'ember', 'terra', 'kin', 'lunar', 'mars']) if (fx[k] > 0) fx[k] -= dt; if (weak > 0) weak -= dt; if (stun > 0) stun -= dt; if (comboT > 0) { comboT -= dt; if (comboT <= 0) combo = 0 }
  for (const k in S.cd) if (S.cd[k] > 0) S.cd[k] = max(0, S.cd[k] - dt * C.cd * (risk() === 'vybity' ? .5 : 1));
  if (!E) { wait -= dt; if (wait <= 0) spawn(); return } E.age += dt;
  if (E.chips.length && alive()) { if (E.spotOn > 0) { E.spotOn -= dt; if (E.spotOn <= 0) E.spot = 3 } else if ((E.spot -= dt) <= 0) E.spotOn = 1.5 }
  if (E.B) { bossStep(dt); if (!alive()) return }
  if (stun <= 0 && C.dps > 0) { hitT -= dt * C.sp; let d = C.dps * dt * enemyMul() * (E.rk === 'tma' ? .25 : 1) * (fx.lunar > 0 ? fx.lunarV : 1) * (fx.mars > 0 ? fx.marsV : 1) * (E.sh > 0 ? .5 : 1); if (hitT <= 0) { hitT = .8; EV('party', d / dt) } hurt(d, 'party'); if (!alive()) return }
  if (MOBS[E.m] && MOBS[E.m].tr === 'leci' && E.hp < E.mhp) E.hp = min(E.mhp, E.hp + E.mhp * .025 * dt);
  if (burnT > 0) { const d = burn / burnT * dt; burnT -= dt; burn -= d; if (burnT <= 0) burn = 0; hurt(d * enemyMul(), 'burn'); if (!alive()) return } if (poolT > 0) { const d = pool / poolT * dt; poolT -= dt; pool -= d; if (poolT <= 0) pool = 0; hurt(d * enemyMul(), 'burn'); if (!alive()) return }
  if (fx.kin > 0) { kinA += dt * fx.kinV; while (kinA >= 1 && alive()) { kinA--; tap(undefined, undefined, 1) } }
  autoT += dt; if (autoT > .5) { autoT = 0; auto(); autoGo() }
}
function auto() {
  if (C.auto > 0 && alive() && (bossK() || E.hp > C.dps * 5)) for (const k of S.pa) if (k && ready(k)) { const c = chipsOf(k); if (c.includes('iron') && !(E.B && threats.length)) continue; if (c.includes('terra') && !E.B) continue; act(k); break }
  if (perk('auto') > 2) for (let g = 0; g < 4; g++) { let b = -1, v = 0; const n = slotN(); for (let i = 0; i < n; i++) if (S.pa[i]) { const [, c] = buy(i, 1), q = C.d[i] / max(1, S.sl[i]) / c || 1 / c; if (c < S.gold * .5 && q > v) { v = q; b = i } } if (perk('auto') > 3 && buy('tap', 1)[1] < S.gold * .15) A.buy('tap', 1); if (b < 0) break; A.buy(b, 1) }
}
const A = {
  buy(k, mode) { const [n, c] = buy(k, mode); if (n < 1 || S.gold < c || k !== 'tap' && (!S.pa[k] || k >= slotN())) return false; S.gold -= c; const l = k === 'tap' ? S.tap : S.sl[k]; if (k === 'tap') S.tap += n; else S.sl[k] += n; calc(); return floor((l + n) / 25) > floor(l / 25) ? 'mile' : true },
  put(i, key) { if (i >= slotN() || key && !S.ro[key]) return false; const j = key ? S.pa.indexOf(key) : -1; if (j >= 0) S.pa[j] = S.pa[i]; S.pa[i] = key; calc(); return true },
  star(k) { if (!S.ro[k] || !starOk(k)) return false; const n = starC(k); for (const c of chipsOf(k)) S.ch[c] -= n; S.ro[k].s++; calc(); return true },
  glove(c) { const n = gvC(c); if ((S.ch[c] || 0) < n) return false; S.ch[c] -= n; S.gv[c] = n; if (!S.gs.includes(c)) { const i = S.gs.indexOf(''); if (i >= 0) S.gs[i] = c } calc(); return true },
  sock(i, c) { const j = c ? S.gs.indexOf(c) : -1; if (j >= 0) S.gs[j] = S.gs[i]; S.gs[i] = c; calc(); return true },
  auto(i) { // 0 = vybírám sám, 1–3 = lehké, střední, těžké
    S.set.way = i; S.af = S.fn = 0; if (!i) return; if (S.offer) wayPick(i - 1); if (!S.adv) { S.adv = 1; if (S.z !== S.top) A.zone(S.top) } },
  wayQuit() { if (!S.way || S.way.r === 'klid') return false; S.way = null; if (E && seg(S.z) === seg(S.top)) { E = null; threats = []; wait = .4 } return true },
  zone(z) { if (z < 1 || z > S.top || z === S.z) return false; S.z = z; S.k = 0; E = null; threats = []; stun = 0; wait = .3; return true },
  perk(id) { const p = PERKS.find(p => p.id === id), l = perk(id); if (l >= p.max || S.core < p.c(l)) return false; S.core -= p.c(l); S.perk[id] = l + 1; calc(); return true },
  reset() { const g = floor(coreGain() * (1 + (S.run.core || 0))); if (g < 1) return false; S.core += g; S.coreT += g; S.runs++; S.asc = g; E = null; threats = []; return g },
  begin(doc) { if (!S.asc || !DOCS[doc]) return false; S.asc = 0; S.doc = doc; const z = max(1, min(1 + 5 * perk('start'), floor(S.best * .6))); Object.assign(S, { run: {}, way: null, offer: null, wn: 0, af: 0, fn: 0, z, top: z, k: 0, gold: 0, life: 0, tap: 1, sl: arr(8, 0), adv: 1, cd: {}, w: floor((z - 1) / 25) }); calc(); const n = slotN(); if (S.pa[0]) S.sl[0] = 1; S.gold = zHP(z) * GR * 60 * (z > 1 ? 1 : 0); calc(); fx = {}; burn = pool = combo = 0; wait = .5; E = null; return true },
};
function offline(sec) { // bez hráče: jen kola podle party, zóny nepřibývají
  if (sec < 60 || S.asc || C.dps <= 0) return null; const h = (4 + 4 * perk('off')) * 3600, q = .25 + .15 * perk('off'), z = isBoss(S.z) ? max(1, S.z - 1) : S.z, hp = zHP(z), per = hp / C.dps + C.next, v = hp * GR * C.gold / 1.6 ** (floor((z - 1) / 25) * .35) / per * min(sec, h) * q; earn(v); for (const k in S.cd) S.cd[k] = 0; return { v, real: sec, stop: sec > h };
}
// ---- trofeje a úkoly ----
const TROPHY = [], tr = (id, ic, vs, f, n) => vs.forEach((v, i) => TROPHY.push({ id: id + i, ic, v, f, n: () => n(v.toLocaleString(EN() ? 'en-US' : 'cs-CZ')) }));
tr('z', 'zona', [10, 25, 50, 75, 100, 125, 150, 175, 200, 250, 300, 400], () => S.best, v => [`Dojdi do zóny ${v}`, `Reach zone ${v}`]); tr('t', 'ruka', [100, 1e3, 1e4, 5e4, 2e5], () => S.st.tap, v => [`Ťukni ${v}×`, `Tap ${v} times`]); tr('k', 'mec', [100, 1e3, 1e4, 1e5], () => S.st.kill, v => [`Poražení nepřátelé: ${v}`, `Enemies beaten: ${v}`]);
tr('e', 'cip', [1, 25, 100, 500, 2e3], () => S.st.elite, v => [`Poražené elity: ${v}`, `Elites beaten: ${v}`]); tr('b', 'boss', [1, 5, 20, 60, 200], () => S.st.boss, v => [`Poražení bossové: ${v}`, `Bosses beaten: ${v}`]); tr('r', 'parta', [3, 5, 9, 13, 20, 30], () => Object.keys(S.ro).length, v => [`Elity ve sbírce: ${v}`, `Elites collected: ${v}`]);
tr('h', 'stit', [10, 100, 500, 2e3], () => S.st.thr, v => [`Odražené útoky: ${v}`, `Attacks deflected: ${v}`]); tr('s', 'hvezda', [3, 5, 8, 12], () => max(0, ...Object.values(S.ro).map(r => r.s)), v => [`Elita s ${v} hvězdami`, `An elite with ${v} stars`]); tr('n', 'jadro', [1, 3, 10, 25], () => S.runs, v => [`Nové výpravy: ${v}`, `New runs: ${v}`]);
function trophies() { const g = []; for (const t of TROPHY) if (!S.tro[t.id] && t.f() >= t.v) { S.tro[t.id] = 1; g.push(t) } if (g.length) calc(); return g }
const QUESTS = [{ n: ['Ťukej do nepřítele', 'Tap the enemy'], p: () => S.st.tap > 9 }, { n: ['Vylepši Ťukání', 'Upgrade your taps'], p: () => S.tap > 2 || S.runs }, { n: ['Poraz elitu, přidá se k tobě', 'Beat an elite and it will join you'], p: () => Object.keys(S.ro).length }, { n: ['Vylepši elitu v partě', 'Level up the elite in your party'], p: () => S.sl[0] > 1 || S.runs }, { n: ['Ťukni na elitu dole a použij její schopnost', 'Tap the elite below to use its ability'], p: () => S.st.act }, { n: ['Poraz šampiona v zóně 5', 'Beat the champion in zone 5'], p: () => S.best > 5 }, { n: ['Přidej do party druhou elitu', 'Add a second elite to the party'], p: () => S.pa.filter(Boolean).length > 1 }, { n: ['Získej druhý stejný čip a přidej elitě hvězdu', 'Find a second matching chip and add a star'], p: () => Object.values(S.ro).some(r => r.s > 1) || Object.keys(S.gv).length }, { n: ['Poraz Twin Borera v zóně 25', 'Beat the Twin Borer in zone 25'], p: () => S.rel.twin }, { n: ['Zasekl ses? Začni novou výpravu', 'Stuck? Start a new run'], p: () => S.runs }];
const quest = () => { while (QUESTS[S.q] && QUESTS[S.q].p()) S.q++; return QUESTS[S.q] || null };
if (typeof module !== 'undefined') module.exports = {};
