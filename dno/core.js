// AŽ NA DNO – pravidla hry bez zobrazení (běží i v Node kvůli simulaci)
const { min, max, floor, ceil, round, random, sqrt, abs, sin, cos, PI, hypot, atan2, exp } = Math, TAU = PI * 2;
const clamp = (v, a, b) => v < a ? a : v > b ? b : v, pick = a => a[floor(random() * a.length)], arr = (n, f) => Array.from({ length: n }, (_, i) => typeof f === 'function' ? f(i) : f), rnd = (a, b) => a + random() * (b - a);
let S, C, EV = () => { };
const EN = () => S && S.set.en, L = (cs, en) => EN() ? en : cs, T = a => a[EN() ? 1 : 0];
const UN = ['', 'K', 'M', 'B', 'T'];
function num(v, d) {
  if (!isFinite(v)) return '∞'; if (v < 0) return '-' + num(-v, d);
  const sep = s => EN() ? s : s.replace('.', ','); if (v < 1000) return sep(v < 10 && v % 1 > .005 ? v.toFixed(d ?? (v < 1 ? 2 : 1)).replace(/\.?0+$/, '') : String(floor(v + 1e-6)));
  let e = floor(Math.log10(v) / 3 + 1e-9), m = v / 1000 ** e; if (m >= 999.5) { e++; m /= 1000 } const u = e < 5 ? UN[e] : String.fromCharCode(97 + floor((e - 5) / 26), 97 + (e - 5) % 26);
  return sep((m >= 100 ? m.toFixed(0) : m >= 10 ? m.toFixed(1) : m.toFixed(2)).replace(/\.0+$/, '')) + u;
}
const pctN = (v, d = 0) => { if (v >= 10) return num(v, 1) + '×'; v *= 100; return (EN() ? String(+v.toFixed(d)) : String(+v.toFixed(d)).replace('.', ',')) + (EN() ? '%' : ' %') };
const dur = s => { s = max(0, ceil(s)); const h = floor(s / 3600), m = floor(s % 3600 / 60); return h >= 48 ? floor(h / 24) + ' d ' + h % 24 + ' h' : h ? h + ' h ' + m + ' min' : m ? m + ' min' + (m < 10 && s % 60 ? ' ' + s % 60 + ' s' : '') : s + ' s' };
function seeded(a) { return () => { a |= 0; a = a + 0x6D2B79F5 | 0; let t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296 } }

const HPG = 1.036, JMP = 4, VP = .95, HP0 = 4, bossK = i => min(120, 8 + 4 * i); // výdrž roste s každým metrem a v novém světě skočí; cena = výdrž^VP
const HARD = 40, RMP = .8, stepAt = r => HPG ** max(0, r) * JMP ** worldAt(r), hpAt = r => HP0 * stepAt(r) * (r < 4 ? .75 : min(HARD, 1 + (r - 4) * RMP)), valAt = r => stepAt(r) ** VP, bossHP = i => hpAt(wEnd(i) - 1) * bossK(i);
const NEW = () => ({
  v: 2, t: Date.now(), pt: 0, seed: floor(random() * 1e9), coins: 0, life: 0, total: 0, up: { pow: 0, spd: 0, val: 0, das: 0, crt: 0, bal: 0, dbl: 0, cdm: 0, tra: 0, chg: 0 }, items: {}, il: {}, chests: 0, offer: null, ct: 0, cn: 0, d: 0, best: 0, bk: 0, bhp: null, heat: 0, heatT: 0,
  sp: 0, spT: 0, perk: {}, falls: 0, asc: 0, wr: 0, x2: 0, tro: {}, rel: {}, cmb: {}, mrg: null, mt: 0, seen: {}, skin: 'bila', q: 0, rate: 0, mr: 0, rt: 0, st: { blk: 0, dash: 0, chest: 0, boss: 0, tnt: 0, geo: 0, heat: 0, items: 0, mrg: 0 }, set: { en: 0, snd: 1, mus: 1, fx: 1, buy: 1, ups: 1, fast: 0 },
});
const sm = w => w !== undefined && w !== 1; // síla přesně 1 = hlavní kulička, cokoli jiného = parťák
const perk = id => S.perk[id] || 0, itn = id => S.items[id] || 0, itemSum = () => Object.values(S.items).reduce((a, b) => a + b, 0), kinds = () => Object.keys(S.items).length - (S.mrg ? 1 : 0), merged = k => !!S.mrg && (k === S.mrg.a || k === S.mrg.b), fus = f => !!S.mrg && S.mrg.f === f, fn = () => itn(S.mrg.a) + itn(S.mrg.b), slots = () => 5 + perk('slot');
const tier = (id, n = itn(id)) => n >= 25 ? 3 : n >= 10 ? 2 : n >= 5 ? 1 : 0;
const ipow = (id, n = itn(id), l = S.il[id] || 0) => n ? (1 + .25 * (n - 1)) * (1 + .08 * l) * (1 + C.rel.item) * (fus('slitina') && merged(id) ? 3 : 1) : 0;
const upMul = l => (1 + l) * 2 ** floor(l / 10);
const MATES = 14, FAST_ = 8; // FAST_: častěji než 8× se itemy nespouštějí, další zrychlení se mění v sílu (kvůli plynulosti)
const TEN = { pow: 2, val: 2, das: 2, cdm: 1.5, tra: 1.5, chg: 1.5 }, ten = (id, l = S.up[id]) => TEN[id] ** floor(l / 10); // odměna za každých 10 úrovní
function calc() {
  const c = C = { rel: {} }, u = S.up; for (const k in RTX) c.rel[k] = 0; for (const r of RELICS) if (S.rel[r.id]) c.rel[r.f] += r.v; for (const k of ['dmg', 'coin', 'spark']) c.rel[k] += c.rel.all;
  c.tro = Object.keys(S.tro).length; c.glob = 1 + .02 * c.tro; const T2 = (k, a, b) => (tier(k) > 1 ? a : 1) * (tier(k) > 2 ? b : 1);
  c.D = upMul(u.pow) * (1 + .1 * ipow('tez')) * T2('tez', 1.5, 2) * 1.5 ** perk('dmg') * c.glob * (1 + c.rel.dmg) * (fus('tize') ? 1 + .06 * fn() : 1);
  c.sp = .78 * (1 + .05 * u.spd) * (1 + .04 * perk('spd')) * (1 + hyper(.05, ipow('pru'))) * (1 + c.rel.spd);
  c.crit = .02 * u.crt + .04 * ipow('lup') + c.rel.crit + (fus('ostri') ? .06 * fn() : 0); c.dbl = .04 * u.dbl; c.cx = (3 + .25 * u.cdm) * ten('cdm') * (tier('lup') > 0 ? 1.5 : 1) * (tier('lup') > 2 ? 2 : 1);
  c.coin = (1 + .1 * u.val) * 2 ** floor(u.val / 10) * (1 + .1 * ipow('pra')) * T2('pra', 1.5, 2) * 1.5 ** perk('coin') * (1 + .1 * S.wr) * c.glob * (1 + c.rel.coin) * (fus('zlato') ? 1 + .1 * fn() : 1);
  c.balls = u.bal + perk('ball') + (fus('rodina') ? 1 + floor(fn() / 5) : 0); c.sb = (.33 + .03 * u.tra) * ten('tra'); c.bn = min(c.balls, MATES); c.small = c.sb * (c.balls > MATES ? c.balls / MATES : 1); // nad 14 parťáků už nepřibývají kuličky, jen síla (kvůli plynulosti)
  c.dash = (4 + u.das * .6) * ten('das'); c.dcd = 6 / (1 + .06 * u.das) * (tier('pru') > 1 ? .67 : 1);
  c.haste = (1 + .05 * u.chg) * ten('chg') * (1 + .06 * ipow('hod')) * (tier('hod') > 1 ? 1.3 : 1) * (1 + c.rel.time) * (fus('smycka') ? 3 : 1); c.hT = min(c.haste, FAST_); c.hP = c.haste / c.hT; c.luck = 1 + .25 * perk('luck'); c.bossX = (1 + .3 * perk('boss')) * (1 + c.rel.boss); c.heatLen = (8 + 2 * perk('fire')) * (1 + c.rel.heat);
  c.chT = 1 / ((1 + .06 * perk('nos')) * (1 + c.rel.chest) * (tier('hod') > 0 ? 1.2 : 1) * (fus('magnet') ? 2 : 1)); c.cb = {}; for (const q of COMBOS) if (itn(q.a) > 2 && itn(q.b) > 2) c.cb[q.id] = 1; return c;
}
const upOpen = u => S.best >= u.at || S.falls > 0;
const upCost = (id, l = S.up[id]) => UPI[id].c * UPI[id].g ** l;
function upBuy(id, mode = S.set.buy) { // [kolik úrovní, cena]
  const u = UPI[id], l = S.up[id], left = (u.max ?? 1e9) - l; if (left < 1) return [0, 0]; let n = mode === 'max' ? max(1, floor(Math.log(1 + S.coins * (u.g - 1) / upCost(id)) / Math.log(u.g) + 1e-9)) : mode === 10 && u.g < 100 ? 10 - l % 10 : 1; n = min(n, left);
  return [n, upCost(id) * (u.g ** n - 1) / (u.g - 1)];
}
const ilCost = k => 120 * 2.4 ** (S.il[k] || 0);
const earn = v => { S.coins += v; S.life += v; S.total += v };
const SPMIN = 160, sparkGain = (d = S.d) => d < SPMIN ? 0 : floor((d / 32) ** 2 * 1.0045 ** d * (1 + C.rel.spark));

// ---- šachta ----
let G = {}, dig = 0, low = -1e9;
const rowSeed = r => seeded((r * 7919 + S.seed) | 0);
const noise = (r, c, k) => { const f = (a, b) => { let h = Math.imul(a * 374761393 + b * 668265263 + S.seed + k * 9973 | 0, 1274126177); h ^= h >>> 15; return ((h >>> 0) % 1000) / 1000 }, y = r / 3.2, x = c / 2.6, y0 = floor(y), x0 = floor(x), fy = y - y0, fx = x - x0; return (f(y0, x0) * (1 - fx) + f(y0, x0 + 1) * fx) * (1 - fy) + (f(y0 + 1, x0) * (1 - fx) + f(y0 + 1, x0 + 1) * fx) * fy };
function genRow(r) {
  if (r < 0) return arr(COLS, null); const i = worldAt(r), W = WORLDS[i % WN], q = rowSeed(r), h = hpAt(r); if (r >= wEnd(i) - BH) return i < S.bk ? arr(COLS, null) : arr(COLS, () => ({ t: 'B', w: i }));
  const near = r >= wEnd(i) - BH - 2 || r === wStart(i), geo = S.falls && r % 50 === (S.seed + floor(r / 50) * 17) % 50 ? floor(q() * COLS) : -1;
  return arr(COLS, c => {
    const a = q(), v = floor(q() * 4); let t = 'n', H = h, m = 1; if (c === geo) return { t: 's', hp: h * 2, mh: h * 2, m: 5, v };
    if (!near && r > 3 && noise(r, c, 1) < W.cav) return null; let p = 0; const is = x => a < (p += x);
    if (is(W.tnt)) t = 't'; else if (is(W.bou)) t = 'b'; else if (W.kry && noise(r, c, 2) < W.kry * 1.7) { t = 'k'; H = h * .8; m = 1.6 } else if (is(r < 6 ? 0 : W.ore)) { t = 'g'; H = h * 1.5; m = 8 } else if (is(r < 8 ? 0 : W.hard)) { t = 'h'; H = h * 2.6; m = 3 }
    return { t, hp: H, mh: H, m, v };
  });
}
const row = r => G[r] || (G[r] = genRow(r)), falls = q => q && q.drop && clk - q.drop < .3, cell = (r, c) => { if (c < 0 || c >= COLS || r < low || r >= wEnd(S.bk)) return null; const q = row(r)[c]; return falls(q) ? null : q }; // suť je pevná, až když dopadne; // pod živého strážce nic nedosáhne
let balls = [], burns = [], jumpN = 0, killN = 0, dashT = 0, procs = 0, clk = 0, bossT = 0, tm = {}, pools = [], zones = [], mines = [], booms = [], holes = [], dice = 1, diceT = 0, boomed = 0;
function reset(r = S.d) {
  G = {}; burns = []; que = []; pools = []; zones = []; mines = []; booms = []; holes = []; dice = 1; diceT = 0; const i = worldAt(max(0, r)); if (r >= wEnd(i) - BH && i >= S.bk) r = wEnd(i) - BH; dig = r; low = r - 26; for (let j = r - 26; j < r; j++) G[j] = arr(COLS, null);
  balls = [{ x: COLS * TL / 2, y: r * TL - 60, vx: 0, vy: 0, r: 6.4, main: 1, en: 0, sq: 0 }]; syncBalls(); balls.forEach(b => power(b)); dashT = 0;
}
function syncBalls() { const n = C.bn + 1; while (balls.length < n) { const m = balls[0], b = { x: m.x, y: m.y - 6, vx: rnd(-60, 60), vy: -120, r: 4.2, en: 0, sq: 0, id: balls.length, jn: 0, tm: {} }; balls.push(b); power(b) } if (balls.length > n) balls.length = n }
const hot = () => (S.heatT > 0 ? 3 : 1) * (diceT > 0 ? dice : 1), DM = () => C.D * hot(), coinX = () => C.coin * (S.heatT > 0 ? 2 : 1) * (diceT > 0 && tier('kos') > 1 ? dice : 1);
const bK = b => b.main ? 1 : C.small * (b.dT > 0 ? b.dice : 1); // parťák: třetina síly, případně jeho vlastní hozená kostka
const bw = b => { const k = bK(b); return b.main ? 1 : k === 1 ? 1.000001 : k };
function power(b, k = 1) { let e = DM() * bK(b) * k; b.cr = floor(C.crit) + (random() < C.crit % 1 ? 1 : 0); if (b.cr) e *= 1 + (C.cx - 1) * b.cr; b.en = e; b.fb = 0 }
// zesílení kostky: mráz a bažina
const poolAt = (r, c) => pools.find(p => hypot(p.r - r, p.c - c) <= p.R + .3), vuln = (q, r, c) => { let v = q.ice > clk ? 1 + .3 * ipow('led') * (q.iw || 1) : 1; if (pools.length && tier('baz') > 1) { const p = poolAt(r, c); if (p) v *= 1 + .4 * p.w } return v };
let CR = 1; // násobek mincí za kostku rozbitou kritikem (Znalec)
let SM = 0; // 1 = kostku rozbil parťák, efekt bude menší
function dmg(r, c, a, src, k = 1) { const q = cell(r, c); if (!q || !(a > 0)) return false; if (q.t === 'B') { hitBoss(a, c * TL + 8, src); return !cell(r, c) } a *= vuln(q, r, c); if (q.hp > a) { q.hp -= a; q.f = clk; return false } SM = sm(k) ? 1 : 0; kill(r, c, src); SM = 0; return true }
function around(r, c, R, f) { const n = ceil(R); let bossed = 0; for (let j = -n; j <= n; j++) for (let i = -n; i <= n; i++) if (hypot(i, j) <= R + .3) { const q = cell(r + j, c + i); if (!q) continue; if (q.t === 'B') { if (bossed) continue; bossed = 1 } f(r + j, c + i, q) } }
function blast(r, c, R, a, kind, k = 1) { if (sm(k)) R *= .75; boomed = clk; EV('blast', c * TL + 8, r * TL + 8, R, kind, k); around(r, c, R, (y, x) => { if (C.cb.palivo && random() < .5) burn(y, x, DM() * .4 * ipow('ohn') * k); dmg(y, x, a, kind, k) }); if (C.cb.dozvuk && kind !== 'zvuk') later(.35, () => blast(r, c, R / (sm(k) ? .75 : 1), a / 2, 'zvuk', k)) }
function kill(r, c, src) {
  const q = cell(r, c); if (!q || q.t === 'B') return; G[r][c] = null; S.st.blk++; killN++; let v = valAt(r) * q.m * coinX(), big = q.t === 'g'; if (tier('pra') > 0 && killN % 10 === 0) { v *= 10; big = 1 } if (CR !== 1) { v *= CR; big = 1 } if (src === 'mine' && C.cb.poklad) v *= 3; if (src === 'duc' && C.cb.pokl) { v *= 5; big = 1 } if (src === 'baz' && C.cb.zlbaz) { v *= 4; big = 1 } if (src === 'pil' && C.cb.zlatk) { v *= 4; big = 1 } if (C.cb.vyhra && random() < .01) { v *= 50; big = 1 } if (src === 'hole') v *= (tier('gra') > 1 ? 2 : 1) * (C.cb.zlatdir ? 5 : 1);
  if (itn('zon')) { let k = 0; if (tier('zon') > 2) for (const b of balls) { const R = b.main ? 44 : 24; if (abs(r * TL - b.y) < R && abs(c * TL + 8 - b.x) < R) k = max(k, b.main ? 1 : C.small) } for (const z of zones) if (hypot(z.r - r, z.c - c) <= z.R + .3) k = max(k, z.w); if (k) { v *= 1 + (.5 + .5 * ipow('zon')) * k; big = 1 } } earn(v); acc += v; EV('kill', c, r, q, v, big, src);
  if (S.heatT <= 0 && S.st.boss) S.heat = min(1, S.heat + (q.soft ? 1 / 200 : 1 / 120));
  if (r + 1 > S.d) { S.d = r + 1; if (S.d > S.best) S.best = S.d; const w = worldAt(S.d); if (w > S.wr) { S.wr = w; calc() } EV('depth') }
  if (q.t === 'c') { S.chests++; S.st.chest++; EV('chest', c, r) } else if (q.t === 's') { const n = max(1, floor(sparkGain(max(S.best, S.d)) * .02)); S.sp += n; S.spT += n; S.st.geo++; EV('geo', c, r, n) } else if (q.t === 't') { S.st.tnt++; later(.07, () => blast(r, c, 2.4, DM() * 12, 'tnt')) } else if (q.t === 'k') for (const [y, x] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const z = cell(r + y, c + x); if (z && z.t === 'k') later(.06, () => { const z = cell(r + y, c + x); if (z && z.t === 'k') dmg(r + y, c + x, DM() * 5, 'k') }) }
  if (procs > 20) return; procs++; const D = DM();
  if (itn('roz') && (src !== 'roz' || tier('roz') > 2) && random() < (tier('roz') > 0 ? .14 : .08)) later(.07, () => blast(r, c, tier('roz') > 1 ? 2 : 1.3, D * .6 * ipow('roz'), 'roz'));
  if (itn('dom') && (src !== 'dom' || random() < (tier('dom') > 1 ? .9 : .5))) { const p = D * .3 * ipow('dom') * (C.cb.retez && clk - boomed < .5 ? 3 : 1), t = tier('dom'); for (let n = 0; n < (t > 2 ? 2 : 1); n++) for (const [y, x] of t > 0 ? [[1, 0], [0, 1], [0, -1]] : [[1, 0]]) later(.06 + n * .15, () => { for (let m = 1; m <= (C.cb.perodom ? 2 : 1); m++) if (cell(r + y * m, c + x * m)) { EV('slam', c * TL + 8, r * TL + 8, (c + x * m) * TL + 8, (r + y * m) * TL + 8); let P = p; if (C.cb.presdom && random() < C.crit) P *= C.cx; if (C.cb.sestka && random() < 1 / 6) P *= 6; dmg(r + y * m, c + x * m, P, 'dom') } }) }
  if (q.ice > clk && tier('led') > 2) { EV('blast', c * TL + 8, r * TL + 8, 1.2, 'ice'); around(r, c, 1.3, (y, x) => later(.05, () => dmg(y, x, D * .5 * ipow('led'), 'ice'))) }
  if (tier('baz') > 2) { const p = poolAt(r, c); if (p && p.R < (sm(p.w) ? 2.4 : 4)) { p.R += .12; p.t += .1 } }
}
function nearCell(r, c, R, f) { const a = []; for (let j = -1; j <= R; j++) for (let i = -R; i <= R; i++) if (i || j) { const q = cell(r + j, c + i); if (q && (!f || f(q, r + j, c + i))) a.push([r + j, c + i]) } return a.length ? pick(a) : null }
function burn(r, c, a, gen = 0) { const q = cell(r, c); if (!q || !(a > 0)) return; const b = burns.find(b => b.r === r && b.c === c); if (b) { b.a = max(b.a, a); b.t = 3 } else if (burns.length < 40) burns.push({ r, c, a, t: 3, k: 0, gen }); else pick(burns).a += a }
// když je věcí na obrazovce moc, nová jen zesílí některou z těch, co tam už jsou
const put = (l, mx, o, first) => { const q = l.length >= mx * 2 ? l : sm(o.w) && l.length >= mx ? l.filter(z => sm(z.w)) : []; if (q.length) pick(q).w += o.w; else if (first) l.unshift(o); else l.push(o) };
let que = []; const later = (t, f) => { if (que.length < 900) que.push([t, f]) }; let acc = 0, accR = 0, accT = 0;
function bolt(x, y, r, c, a, k = 1) { // blesk: skáče po kostkách
  const n = tier('ble') > 0 ? 3 : 1, pts = [[x, y]]; let p = [r, c], left = n, g = 0; while (left > 0 && g++ < 14) { const t = nearCell(p[0], p[1], 3, C.cb.supra && g > n ? q => q.ice > clk : null); if (!t) break; const z = cell(t[0], t[1]), ice = z && z.ice > clk; pts.push([t[1] * TL + 8, t[0] * TL + 8]); if (tier('ble') > 1) burn(t[0], t[1], a * .5, 9); const pool = C.cb.ebaz && poolAt(t[0], t[1]); later(.03 * g, () => { if (pool && !pool.z) { pool.z = 1; EV('shock', pool); around(pool.r, pool.c, pool.R, (y, x) => dmg(y, x, a, 'ble', k)); pool.z = 0 } if (C.cb.rozbl) for (const m of mines) if (m.r === t[0] && m.c === t[1] && !m.z) { m.z = 3; m.t = 0 } dmg(t[0], t[1], a, 'ble', k) }); p = t; if (!(C.cb.supra && ice)) left-- } if (pts.length > 1) EV('zap', pts, k);
}
// ---- strážce: deska přes celou šachtu, plné poškození jen do jádra ----
const bossOn = () => S.bk <= worldAt(dig + 14) && dig + 14 >= wEnd(S.bk) - BH, bossRow = () => wEnd(S.bk) - BH, bossNear = () => bossOn() && dig >= bossRow() - 8;
function bossCores() { const k = S.bk % 5, p = bossT, w = COLS * TL; if (k === 0) return [{ x: w / 2 + sin(p * .5) * w * .3, o: 1 }]; if (!sm(k)) return [{ x: w / 2 + sin(p * .35) * w * .3, o: p % 6 < 3.6 ? 1 : 0 }]; if (k === 2) return [{ x: [.2, .75, .45, .85, .3][floor(p / 4) % 5] * w, o: p % 4 > .4 ? 1 : 0 }]; if (k === 3) return [{ x: w / 2 - w * (.16 + .14 * sin(p * .7)), o: 1 }, { x: w / 2 + w * (.16 + .14 * sin(p * .7)), o: 1 }]; return [{ x: w / 2 + sin(p * .9) * w * .34, o: 1 }] }
function hitBoss(a, x, src) {
  if (S.bhp == null) S.bhp = bossHP(S.bk); const core = bossCores().find(e => abs(x - e.x) < 20), ice = bossIce > 0 ? 1 + .3 * ipow('led') * bossIw : 1; a *= C.bossX * ice * (core ? core.o ? 1 : .08 : .3); const f = min(a, S.bhp), M = bossHP(S.bk), v = f / M * valAt(bossRow()) * bossK(S.bk) * coinX(); earn(v); acc += v; S.bhp -= f; if (S.heatT <= 0 && S.st.boss) S.heat = min(1, S.heat + 1 / 300); EV('boss', x, a, core && core.o, v, src);
  if (S.bhp <= M * 1e-9) { const i = S.bk, r = bossRow(); S.bk++; S.bhp = null; for (let j = 0; j < BH; j++) G[r + j] = arr(COLS, null); S.d = max(S.d, r + BH); S.best = max(S.best, S.d); const bonus = valAt(r) * bossK(i) * .4 * coinX(); earn(bonus); S.chests++; S.st.boss++; const w = worldAt(S.d), nw = w > S.wr; S.wr = max(S.wr, w); const rel = relicRoll(i % WN, nw); calc(); EV('bossdie', i, r, bonus, nw, rel) }
}
let bossIce = 0, bossIw = 1, waveT = 6;
// první vítězství nad strážcem dá jeho relikvii, další s šancí 15 % některou z těch, které už potkáváš
function relicRoll(w, first) { const miss = RELICS.filter(r => !S.rel[r.id]), own = miss.filter(r => r.w === w); let r = null; if (first && own.length) r = own[0]; else if (random() < .15) { const a = miss.filter(r => r.w <= S.wr); if (a.length) r = pick(a) } if (r) S.rel[r.id] = 1; return r }
// Měkká suť: u strážce, nebo když se kulička zasekne, se shora sesype pár kostek podle tvé síly. Nesou i truhly.
const RUB = 9; let sut = [], rubT = 3, deepT = 0, deepD = 0; function rubble(dt) {
  for (const f of sut) if (f.q.drop && !falls(f.q)) { f.q.drop = 0; if (G[f.r] && G[f.r][f.c] === f.q && balls.some(b => abs(b.x - f.c * TL - 8) < 8 + b.r * .7 && abs(b.y - f.r * TL - 8) < 8 + b.r * .7)) kill(f.r, f.c, 'b') } sut = sut.filter(f => f.q.drop); // co dopadne na kuličku, roztříští se
  if (S.d !== deepD) { deepD = S.d; deepT = clk } const boss = bossOn() && dig >= bossRow() - 4; rubT -= dt; if (rubT > 0 || !boss && clk - deepT < (S.d < 10 ? 25 : RUB)) return; rubT = 1.9;
  const base = boss ? bossRow() : S.d, by = floor(balls[0].y / TL), W = WORLDS[worldAt(max(0, base - 1)) % WN]; let n = 0; for (let j = -6; j <= 2; j++) for (let c = 0; c < COLS; c++) { const q = cell(base + j, c); if (q && q.soft) n++ } if (n > 14) return; let put = 0;
  for (const c of arr(COLS, i => i).sort(() => random() - .5)) { if (put > 3) break; let j = max(low, base - 8); if (cell(j, c)) continue; while (j < base + 3 && !cell(j + 1, c)) j++; if (!cell(j + 1, c) || abs(j - by) < 3 && abs(c * TL + 8 - balls[0].x) < 28 || j < base - 5) continue; const h = hpAt(j), a = random(); let t = a < .07 ? 'g' : a < .1 && W.tnt ? 't' : a < .2 ? 'h' : W.kry && a < .35 ? 'k' : 'n'; if (chestDue()) { t = 'c'; chestPut() } const k = { g: 1.5, h: 2.6 }[t] || 1, H = min(h, C.D * rnd(.4, 1.5)) * k, r = H / (h * k); G[j][c] = { t, hp: H, mh: H, m: ({ g: 8, h: 3 }[t] || 1) * r, v: floor(random() * 4), soft: 1, drop: clk + put * .07 }; sut.push({ r: j, c, q: G[j][c] }); put++ }
}
// truhly chodí podle času: první brzy, pak zhruba každé 4 minuty hraní
const chestGap = () => [70, 150, 200][S.cn] ?? 235, chestDue = () => S.ct >= chestGap() * C.chT, chestPut = () => { S.ct = 0; S.cn++ };
function chestStep(dt) { S.ct += dt; if (!chestDue()) return; const r = dig + 2 + floor(random() * 3), a = []; for (let c = 0; c < COLS; c++) { const q = cell(r, c); if (q && q.t === 'n' && !q.soft) a.push(c) } if (a.length) { const c = pick(a), q = cell(r, c); G[r][c] = { t: 'c', hp: q.hp, mh: q.mh, m: 3, v: 0, born: clk }; chestPut() } }
// ---- pohyb ----
function surf(c, r) { for (let j = r - 3; j < r + 14; j++) if (cell(j, c)) return j; return r + 14 }
function aim(b) { const r = floor(b.y / TL), c0 = clamp(floor(b.x / TL), 0, COLS - 1); let best = c0, bs = -1e9; const co = bossNear() ? bossCores() : null, sf = arr(COLS, c => surf(c, r)), top = min(...sf); for (let c = 0; c < COLS; c++) { const s = sf[c], q = cell(s, c); let v = -min(6, s - top) * WID + random() * 2.6 - abs(c - c0) * .25; if (q) v += ({ c: 9, s: 7, g: 2.2, t: 2.4, k: 1.4, b: 1.2, h: -.8 }[q.t] || 0) + (q.mh ? (1 - q.hp / q.mh) * 3.6 : 0) + (q.soft ? 1.6 : 0); if (q && q.t === 'B') { const e = co && co.reduce((m, e) => abs(c * TL + 8 - e.x) < abs(c * TL + 8 - m.x) ? e : m); v = (e ? -abs(c * TL + 8 - e.x) * .03 : 0) + random() * 2.2 } if (v > bs) { bs = v; best = c } } return best * TL + 8 + rnd(-3, 3) }
const WID = .9, GR = 640, JUMP = 215;
function launch(b, k = 1) {
  const hop = k === 1 && !b.boost && b.sl > 0; if (hop) { b.sl--; EV('hop', b) } else b.sl = floor(C.dbl) + (random() < C.dbl % 1 ? 1 : 0); // dvojskok: místo skoku jen poskočí a hned spadne znovu, nad 100 % i víckrát po sobě
  b.vy = -JUMP * rnd(.86, 1.08) * k * (hop ? .3 : 1); const t = 2 * -b.vy / GR + .08, tx = aim(b); b.vx = clamp((tx - b.x) / t, -190, 190); power(b, b.boost || 1); b.boost = 0; b.sq = 1; const n = b.main ? ++jumpN : ++b.jn; b.sup = 0; if (tier('pru') > 0 && n % 5 === 0) { b.en *= 1 + (tier('pru') > 2 ? 4 : 1) * (b.main ? 1 : C.small); b.sup = 1 } if (C.cb.dopad && n % 10 === 0) b.bomb = 1; if (C.cb.kyvadlo && clk - (b.pt || 0) > 5) { b.pt = clk; b.en *= 10; b.sup = 1 } if (C.cb.stat && n % 5 === 0) b.zp = 1 }
function touch(b, r, c, side) { // vrací true, když kulička kostkou proletí
  const q = cell(r, c); if (!q) return true; const k = bK(b), D = DM() * k, x = c * TL + 8, y = r * TL + 8; let pass = false;
  if (q.t === 'B') { hitBoss(b.en, b.x, b.main ? 'b' : 'm'); b.en = 0; pass = !cell(r, c) } else { const hp = q.hp / vuln(q, r, c); if (b.en >= hp) { b.en -= hp; const wide = b.main && b.en > hp * 14; SM = b.main ? 0 : 1; if (b.cr && C.cb.znalec) CR = 1 + (C.cx - 1) * b.cr; kill(r, c, 'b'); SM = 0; CR = 1; if (q.t === 'b') { b.boost = 4; launch(b, 1.7); EV('bounce', x, y); return 'up' } pass = true; if (wide) for (const i of [-1, 1]) { const z = cell(r, c + i); if (z && z.t !== 'B') { if (b.en > z.hp) kill(r, c + i, 'w'); else z.hp -= b.en } } } else { q.hp -= b.en * vuln(q, r, c); q.f = clk; b.en = 0 } }
  EV('hit', b.x, side ? b.y : r * TL, pass, b); if (b.cr && C.cb.pohled && random() < .25) { const t = nearCell(r, c, 2, q => q.t === 'n'); if (t) { const q = cell(t[0], t[1]); q.t = 'g'; q.m *= 8 } } if (b.cr && tier('lup') > 1) { const v = valAt(max(0, r)) * .5 * coinX(); earn(v); acc += v }
  if (itn('ble') && (b.zp || random() < .12)) { b.zp = 0; bolt(b.x, b.y, r, c, D * .8 * ipow('ble'), b.main ? 1 : bw(b)) } if (itn('ohn') && random() < (tier('ohn') > 1 ? .3 : .15)) burn(r, c, D * .8 * ipow('ohn'));
  const w = b.main ? 1 : bw(b);
  if (b.bomb) { b.bomb = 0; later(.02, () => blast(r, c, 1.8, D * ipow('roz'), 'roz', w)) }
  if (itn('tez') && tier('tez') > 0 && !pass) for (const s of [-1, 1]) later(.03, () => dmg(r, c + s, D * .25, 'tez', w));
  if (itn('ech')) for (let i = 1; i <= [1, 2, 2, 4][tier('ech')]; i++) later(.38 * i, () => { EV('echo', x, y, w); const a = D * .2 * ipow('ech') * (C.cb.rezon ? max(1, C.sp) : 1); dmg(r, c, a, 'ech', w); if (tier('ech') > 1) for (const s of [-1, 1]) dmg(r, c + s, a, 'ech', w) });
  if (b.main) for (const m of mines) if (abs(m.r - r) < 2 && abs(m.c - c) < 2) m.t = min(m.t, .05);
  return pass;
}
function move(b, dt) {
  const W = COLS * TL; b.sq = max(0, b.sq - dt * 5); if (b.dash > 0) b.dash -= dt; else b.vy = min(b.vy + GR * dt, 470 + (S.heatT > 0 ? 130 : 0)); let left = dt, guard = 0;
  while (left > 1e-6 && guard++ < 40 + 10 * C.sp) {
    const v = max(abs(b.vx), abs(b.vy), 1), h = min(left, 5 / v); left -= h; b.x += b.vx * h; if (b.x < b.r) { b.x = b.r; b.vx = abs(b.vx) } else if (b.x > W - b.r) { b.x = W - b.r; b.vx = -abs(b.vx) }
    const q = b.r * .55; let c = floor((b.x + Math.sign(b.vx) * b.r) / TL);
    for (const y of [b.y - q, b.y + q]) { const r = floor(y / TL); if (c >= 0 && c < COLS && cell(r, c) && floor(b.x / TL) !== c) { const p = touch(b, r, c, 1); if (p === 'up') return; if (!p) { b.x = b.vx > 0 ? c * TL - b.r - .01 : (c + 1) * TL + b.r + .01; b.vx = -b.vx * .9; power(b); b.dash = 0; break } } }
    b.y += b.vy * h; const dn = b.vy > 0, r = floor((b.y + (dn ? b.r : -b.r)) / TL); const cs = [floor(b.x / TL)]; for (const o of [-q, q]) { const z = floor((b.x + o) / TL); if (z !== cs[0] && z >= 0 && z < COLS) cs.push(z) }
    for (const c of cs) if (cell(r, c)) { if (dn && C.cb.buchar && !b.fb) { b.fb = 1; b.en *= 1 + min(1, b.vy / 470) } const p = touch(b, r, c, 0); if (p === 'up') return; if (!p) { b.dash = 0; if (dn) { b.y = r * TL - b.r - .01; launch(b) } else { b.y = (r + 1) * TL + b.r + .01; b.vy = abs(b.vy) * .4; power(b) } break } }
  }
  const r = floor(b.y / TL), c = floor(b.x / TL); if (cell(r, c)) { let j = r; while (cell(j, c) && j > r - 30) j--; b.y = (j + 1) * TL - b.r - .01; b.vy = -80 }
}
// ---- zbraně s odpočtem ----
// Hlavní kulička i každý parťák mají vlastní pily, drony, duchy a odpočty. Parťák má všeho stejně jako hlavní kulička, ale za třetinu a v menším dosahu.
const SAWS = () => itn('pil') ? [1, 2, 2, 4][tier('pil')] : 0, sawR = b => b.main ? tier('pil') > 1 ? 29 : 21 : tier('pil') > 1 ? 16 : 12, sawPos = (i, b = balls[0]) => { const a = b.main ? clk * 3.4 + i * TAU / SAWS() : clk * 4.6 + b.id * 1.7 + i * TAU / SAWS(); return [b.x + cos(a) * sawR(b), b.y + sin(a) * sawR(b)] };
const GHOSTS = () => itn('duc') ? [1, 2, 3, 5][tier('duc')] : 0, ghostPos = (i, b) => { const n = b ? b.id * 3.7 : 0, v = b ? (b.id * .23) % .5 : 0; return [COLS * TL / 2 + sin(clk * (.7 + i * .13 + v) + i * 2.1 + n) * COLS * TL * .44, (dig + 1.6) * TL + sin(clk * (1.1 + i * .17 + v) + i + n * 1.3) * 34] }; // duchové létají po celé šachtě sami, i ti od parťáků
const DRONES = () => itn('dro') ? [1, 2, 2, 4][tier('dro')] : 0, dronePos = (i, m = balls[0]) => m.main ? [clamp(m.x + cos(clk * .9 + i * TAU / max(1, DRONES())) * 34, 6, COLS * TL - 6), m.y - 26 + sin(clk * 1.7 + i * 2) * 9] : [clamp(m.x + cos(clk * 1.4 + m.id * 1.9 + i * TAU / max(1, DRONES())) * 15, 4, COLS * TL - 4), m.y - 14 + sin(clk * 2 + m.id + i * 2) * 4];
function mine(r, c, w = 1) { if (cell(r, c)) put(mines, 28, { r, c, t: 3.6, w }) }
const bCol = m => clamp(floor(m.x / TL), 0, COLS - 1), bRow = m => m.main ? dig : min(dig + 6, surf(bCol(m), floor(m.y / TL)) - 1); // odkud zbraň míří dolů
const tpow = k => ipow(k) * C.hP;
const WPN = { // [odpočet, co se stane]; m = čí je, w = síla (1 nebo třetina)
  bum: [6, (m, w) => { for (let i = 0; i < (tier('bum') > 0 ? 2 : 1); i++) put(booms, 20, { x: m.x, r: bRow(m) + (i || sm(w) ? 1 : 0), d: i ? -1 : random() < .5 ? 1 : -1, leg: 0, legs: tier('bum') > 1 ? 4 : 2, hit: {}, w }) }],
  baz: [8, (m, w) => { const p = { r: bRow(m) + 1, c: clamp(floor(m.x / TL), 1, COLS - 2), R: (tier('baz') > 0 ? 3 : 2) * (sm(w) ? .5 : 1), t: 4, k: 0, w }; put(pools, 16, p, !sm(w)) }],
  min: [4, (m, w) => { for (let i = 0; i < (tier('min') > 0 ? 3 : 1); i++) { const t = nearCell(bRow(m) + 1, floor(m.x / TL), sm(w) ? 2 : 4); if (t) mine(t[0], t[1], w) } }],
  las: [7, (m, w) => { const c0 = bCol(m), t = tier('las'), D = DM() * .6 * tpow('las') * (C.cb.zaost ? C.cx : 1) * w, o1 = t > 2 ? 1 : 0, N = t > 0 ? 12 : 6; for (let o = -o1; o <= o1; o++) { let r = surf(c0 + o, floor(m.y / TL)), n = 0; for (; n < N && r < dig + 16; r++) { const q = cell(r, c0 + o); if (!q) continue; n++; if (!sm(w) && C.cb.prizma && q.ice > clk) { EV('beam', 0, r * TL + 8, COLS * TL, r * TL + 8); for (let c = 0; c < COLS; c++) dmg(r, c, D * .5, 'las') } dmg(r, c0 + o, D, 'las', w); if (q.t === 'B') break } } const y1 = bRow(m) + (t > 0 ? 13 : 7); EV('beam', c0 * TL + 8, m.y, c0 * TL + 8, y1 * TL, o1, w); if (t > 1) { const r = sm(w) ? bRow(m) + 1 : dig, a = sm(w) ? max(0, c0 - 2) : 0, b = sm(w) ? min(COLS - 1, c0 + 2) : COLS - 1; EV('beam', a * TL, r * TL + 8, (b + 1) * TL, r * TL + 8, 0, w); for (let c = a; c <= b; c++) dmg(r, c, D, 'las', w) } }],
  led: [9, (m, w) => { const r = floor(m.y / TL) + 1, c = floor(m.x / TL), R = (tier('led') > 0 ? 6 : 4) * (sm(w) ? .5 : 1), t = tier('led') > 1 ? 8 : 4; EV('frost', m.x, m.y, R, w); around(r, c, R, (y, x, q) => { if (q.t === 'B') { if (!sm(w) || bossIce <= 0) { bossIce = t; bossIw = w } } else if (!sm(w) || !(q.ice > clk)) { q.ice = clk + t; q.iw = w } }) }],
  zon: [12, (m, w) => { if (tier('zon') > 2) return; const r = bRow(m) + 1, c = floor(m.x / TL); put(zones, 16, { r, c: clamp(c, 1, COLS - 2), R: (tier('zon') > 0 ? 3.4 : 2.4) * (sm(w) ? .5 : 1), t: 5, w }); if (tier('zon') > 1) around(r, c, sm(w) ? 1.5 : 3, (y, x, q) => { if (q.t === 'n' && random() < .15 * w) { q.t = 'g'; q.m *= 8 } }) }],
  met: [10, (m, w) => { const n = [1, 2, 2, 5][tier('met')], s = sm(w) ? 1 : 3; for (let i = 0; i < n; i++) star(clamp(floor(m.x / TL) + floor(rnd(-s, s + 1)), 0, COLS - 1), i * .22, m, w) }],
  gra: [15, (m, w) => { const r = bRow(m) + 1, c = clamp(floor(m.x / TL), 1, COLS - 2); put(holes, 14, { r, c, R: (tier('gra') > 0 ? 3.4 : 2.3) * (sm(w) ? .5 : 1), t: C.cb.ohyb ? 4.2 : 2.1, T: C.cb.ohyb ? 4.2 : 2.1, k: 0, w }); if (C.cb.dest) for (let i = 0; i < (sm(w) ? 1 : 3); i++) star(c, .5 + i * .4, m, w) }],
  kos: [10, (m, w) => { const M = 2 + .5 * ipow('kos'), f = () => 1 + (M - 1) * random(), v = tier('kos') > 0 ? max(f(), f()) : f(), t = tier('kos') > 2 ? 11 : 5; if (m.main) { dice = v; diceT = t; EV('dice', v) } else { m.dice = 1 + (v - 1) * C.small; m.dT = t } power(m); if (C.cb.prescas) { let i = 0; for (const k in WPN) if (k !== 'kos' && itn(k)) later(.12 * ++i, () => cast(k, m)) } }],
  ble: [10, (m, w) => { if (tier('ble') < 3) return; const y = m.y - (sm(w) ? 30 : 60); for (let c = sm(w) ? bCol(m) : 0; c < COLS; c += 2) { const r = surf(c, floor(m.y / TL)); EV('zap', [[c * TL + 8, y - (sm(w) ? 0 : 60)], [c * TL + 8, r * TL]], w); later(.05, () => dmg(r, c, DM() * 2 * tpow('ble') * w, 'ble', w)); if (sm(w)) break } }],
};
const breath = (r, c, w) => { const q = C.cb.dech && cell(r, c); if (q && q.t !== 'B' && !(q.ice > clk)) { q.ice = clk + 3; q.iw = w } }; // Mrazivý dech
const cast = (k, b) => { WPN[k][1](b, b.main ? 1 : bw(b)); if (k === 'las' && C.cb.strobo) for (const t of [.18, .36]) later(t, () => WPN.las[1](b, b.main ? 1 : bw(b))) };
function star(c, t, m = balls[0], w = 1) { const r = surf(c, m.main ? dig - 1 : floor(m.y / TL)); EV('meteor', c * TL + 8, r * TL, t, w); later(.45 + t, () => { blast(r, c, C.cb.nebe ? 2.4 : 1.6, DM() * 2.5 * tpow('met') * w * (C.cb.nebe ? 2 : 1) * (C.cb.hvezda ? 1 + floor(random() * 6) : 1), 'met', w); if (C.cb.zldest) put(zones, 16, { r, c: clamp(c, 1, COLS - 2), R: sm(w) ? 1 : 1.6, t: 3, w }); if (tier('met') > 1) around(r, c, sm(w) ? 1 : 2, (y, x) => burn(y, x, DM() * .5 * tpow('met') * w)) }) }
// ---- sloučený item ----
const fOpts = (a, b) => { const q = seeded((S.seed ^ IK.indexOf(a) * 7919 ^ IK.indexOf(b) * 104729 ^ S.falls * 31) | 0), l = FK.filter(f => f !== 'smycka' || [a, b].some(k => k !== 'ble' && WPN[k] || k === 'dro' || k === 'hod')), o = []; for (let i = 0; i < 20; i++) q(); while (o.length < 3) o.push(l.splice(floor(q() * l.length), 1)[0]); return o }; // stejná dvojice dá v jednom pádu vždy stejnou nabídku
const canMerge = () => !S.mrg && !S.asc && IK.filter(k => itn(k) >= MERGE).length > 1;
const fPos = (i, b = balls[0]) => { const a = clk * (b.main ? 2.6 : 3.4) + i * PI + (b.id || 0), R = b.main ? 27 : 13; return [b.x + cos(a) * R, b.y + sin(a) * R * .8] };
let novaT = 0, starT = 0, trigK = 0;
function trig(k) { // spustí jeden item hned
  const b = balls[0], r = min(dig + 3, surf(bCol(b), floor(b.y / TL))), c = bCol(b), D = DM(); if (WPN[k] && k !== 'ble') return cast(k, b); if (k === 'ble') { const t = nearCell(r, c, 2); return t && bolt(b.x, b.y, t[0], t[1], D * .8 * ipow('ble')) }
  if (k === 'pra') { const v = valAt(max(0, S.d - 1)) * 10 * coinX() * (1 + .1 * ipow('pra')); earn(v); acc += v; return } if (k === 'hod') { for (const q in tm) tm[q] += 2; return } if (k === 'pru') { b.sl = (b.sl || 0) + 2; return } blast(r, c, 1.6, D * 3 * ipow(k), 'fus');
}
function fusion(dt) {
  if (!S.mrg) return; const D = DM(), p = ipow(S.mrg.a) + ipow(S.mrg.b), m = balls[0];
  if (fus('nova')) { novaT += dt * C.hT; if (novaT > 6) { novaT = 0; const r = surf(bCol(m), floor(m.y / TL)), c = bCol(m); EV('nova', c * TL + 8, r * TL + 8); around(r, c, 4, (y, x) => later(hypot(y - r, x - c) * .05, () => dmg(y, x, D * 3 * p * C.hP, 'fus'))) } }
  if (fus('obeh')) { starT += dt; if (starT > .15) { starT = 0; for (const b of balls) { const w = b.main ? 1 : bw(b); for (let i = 0; i < 2; i++) { const q = fPos(i, b), r = floor(q[1] / TL), c = floor(q[0] / TL); around(r, c, b.main ? 1 : .5, (y, x) => dmg(y, x, D * .45 * p * w, 'fus', w)) } } } }
  if (fus('retez') && killN - trigK >= 8) { trigK = killN; trig(S.mrg.a); later(.15, () => S.mrg && trig(S.mrg.b)) }
}
function weapons(dt) {
  const hs = dt * C.hT, D = DM(), at = (x, y) => [floor(y / TL), floor(x / TL)]; if (diceT > 0) diceT -= dt; if (bossIce > 0) bossIce -= dt;
  for (const b of balls) { if (b.dT > 0) b.dT -= dt; const q = b.main ? tm : b.tm; for (const k in WPN) if (itn(k) && !(k === 'ble' && tier(k) < 3)) { q[k] = (q[k] ?? WPN[k][0] * (b.main ? .6 : (b.id * .29) % 1)) + hs; if (q[k] >= WPN[k][0]) { q[k] = 0; cast(k, b); if (tier('hod') > 2 && random() < .1) later(.4, () => cast(k, b)) } } }
  tm.f = (tm.f || 0) + dt; if (tm.f > .15) {
    tm.f = 0; if (SAWS()) for (const b of balls) { const w = b.main ? 1 : bw(b); for (let i = 0; i < SAWS(); i++) { const p = sawPos(i, b), [r, c] = at(...p); if (cell(r, c)) { EV('spark', p[0], p[1], 'pil', w); if (C.cb.ohpil && random() < .2) burn(r, c, D * .5 * ipow('ohn') * w); dmg(r, c, D * .12 * ipow('pil') * w, 'pil', w) } } }
    const gd = D * .135 * ipow('duc') * (C.cb.posmrt ? 2 : 1); if (GHOSTS()) { for (let i = 0; i < GHOSTS(); i++) { const [r, c] = at(...ghostPos(i)); breath(r, c, 1); if (cell(r, c)) dmg(r, c, gd, 'duc'); if (C.cb.strapil) around(r, c, 1, (y, x) => dmg(y, x, gd * .5, 'duc')) } for (const b of balls) if (!b.main) for (let i = 0; i < GHOSTS(); i++) { const [r, c] = at(...ghostPos(i, b)), w = bw(b); breath(r, c, w); if (cell(r, c)) dmg(r, c, gd * w, 'duc', w); if (C.cb.strapil) around(r, c, 1, (y, x) => dmg(y, x, gd * .5 * w, 'duc', w)) } }
  }
  if (itn('dro')) for (const b of balls) { const q = b.main ? tm : b.tm; q.dro = (q.dro ?? (b.main ? 0 : (b.id * .29) % 1)) + hs; if (q.dro > 1) { q.dro = 0; const w = b.main ? 1 : bw(b); for (let i = 0; i < DRONES(); i++) { const [x, y] = dronePos(i, b); let best = null, bd = 1e9; for (let c = 0; c < COLS; c++) { const r = surf(c, floor(y / TL) + 1), d = hypot(c * TL + 8 - x, r * TL - y) + random() * 20; if (cell(r, c) && d < bd) { bd = d; best = [r, c] } } if (best) { const [r, c] = best; EV('shot', x, y, c * TL + 8, r * TL + 4, w); later(.08, () => { if (C.cb.ledstr) { const q = cell(r, c); if (q && q.t !== 'B' && !(q.ice > clk)) { q.ice = clk + 3; q.iw = w } } if (C.cb.bomb && random() < .25) mine(r + 1, c, w); for (let n = 0; n < (C.cb.zamer ? 8 : tier('dro') > 1 ? 3 : 1); n++) dmg(r + n, c, D * .4 * tpow('dro') * w, 'dro', w); if (C.cb.roj && random() < .2) bolt(c * TL + 8, r * TL, r, c, D * .8 * ipow('ble') * w, w) }) } } } }
  for (const b of booms) { b.x += b.d * 230 * dt; b.y = (b.r + .5) * TL; const c = floor(b.x / TL); for (let o = 0; o < (tier('bum') > 2 ? 2 : 1); o++) { const k = b.leg + '_' + c + '_' + o; if (!b.hit[k] && cell(b.r + o, c)) { b.hit[k] = 1; dmg(b.r + o, c, D * .7 * tpow('bum') * b.w * (C.cb.zubr ? 3 : 1), 'bum', b.w); if (C.cb.nabum && random() < 1 / 6) bolt(b.x, b.y, b.r + o, c, D * .8 * ipow('ble') * b.w, b.w); if (C.cb.vybum && random() < 1 / 6) blast(b.r + o, c, 1.3, D * .6 * ipow('roz') * b.w, 'roz', b.w); if (C.cb.kurz && random() < .25 * b.w) mine(b.r + 1, c, b.w) } } if (b.x < 2 && b.d < 0 || b.x > COLS * TL - 2 && b.d > 0) { b.d *= -1; b.leg++ } } booms = booms.filter(b => b.leg < b.legs);
  for (const p of pools) { p.t -= dt; p.k += dt; if (p.k > (C.cb.propad ? .2 : .4)) { p.k = 0; around(p.r, p.c, p.R, (y, x) => dmg(y, x, D * .2 * tpow('baz') * p.w, 'baz', p.w)) } } pools = pools.filter(p => p.t > 0); for (const z of zones) z.t -= dt; zones = zones.filter(z => z.t > 0);
  for (const m of mines) { m.t -= dt; if (!cell(m.r, m.c)) m.t = min(m.t, .02); if (m.t <= 0) { m.x = 1; blast(m.r, m.c, (tier('min') > 1 ? 2 : 1.3) + (C.cb.naloz ? sm(m.w) ? 1.3 : 1 : 0), D * .9 * tpow('min') * m.w * (m.z || 1), 'mine', m.w); if (tier('min') > 2 && !m.g && random() < .5 * m.w) for (let i = 0; i < 3; i++) { const t = nearCell(m.r, m.c, 3); if (t && mines.length < 40) mines.push({ r: t[0], c: t[1], t: .3 + i * .1, g: 1, w: m.w }) } } } mines = mines.filter(m => !m.x);
  for (const h of holes) { h.t -= dt; h.k += dt; if (h.k > .25) { h.k = 0; around(h.r, h.c, h.R, (y, x) => { if (C.cb.jadrohv) burn(y, x, D * .8 * ipow('ohn') * h.w, 9); dmg(y, x, D * .3 * tpow('gra') * h.w, 'hole', h.w) }) } if (h.t <= 0 && C.cb.propast && !h.e) later(.5, () => holes.push({ ...h, t: 1.4, T: 1.4, k: 0, e: 1 })); if (h.t <= 0 && tier('gra') > 2) { EV('blast', h.c * TL + 8, h.r * TL + 8, h.R, 'gra', h.w); around(h.r, h.c, h.R, (y, x) => dmg(y, x, D * 24 * tpow('gra') / 10 * h.w, 'hole', h.w)) } } holes = holes.filter(h => h.t > 0);
  const sp = tier('ohn') > 2 ? 2 : 1; for (const b of burns) { b.t -= dt * sp; b.k += dt * sp; if (!cell(b.r, b.c)) { b.t = 0; continue } if (b.k > .5) { b.k = 0; if (C.cb.plyn && random() < .35 && poolAt(b.r, b.c)) later(.03, () => blast(b.r, b.c, 1.3, b.a, 'plyn', b.a < D * .5 ? .33 : 1)); if (dmg(b.r, b.c, b.a / 6, 'ohn')) { b.t = 0; if (tier('ohn') > 0 && b.gen < 3) { const n = nearCell(b.r, b.c, 1); if (n) burn(n[0], n[1], b.a, b.gen + 1) } } } }
}
function step(dt) {
  clk += dt; procs = 0; S.pt += dt; dashT = max(0, dashT - dt); if (S.heatT > 0) { S.heatT -= dt; if (S.heatT <= 0) { S.heatT = 0; EV('heatoff') } }
  if (bossNear()) { bossT += dt; if (S.bk % 5 === 4) { waveT -= dt; if (waveT <= 0) { waveT = 6; EV('wave'); for (const b of balls) { b.vy = -330; b.dash = 0 } } } } rubble(dt); chestStep(dt);
  if (que.length) { const now = []; que = que.filter(q => (q[0] -= dt) > 0 || (now.push(q[1]), false)); for (const f of now) f() }
  const m = balls[0]; for (const b of balls) { move(b, dt * C.sp * (b.main ? 1 : 1.1)); if (!b.main && (b.y < m.y - 170 || b.y > m.y + 230)) { b.x = m.x; b.y = m.y - 8; b.vy = -100; b.vx = rnd(-80, 80) } }
  dig = max(dig, floor(m.y / TL)); const br = floor(m.y / TL); weapons(dt); fusion(dt); burns = burns.filter(b => b.t > 0 && b.r > br - 18);
  low = max(low, br - 28); for (const k in G) { const r = +k; if (r < low) delete G[k]; else if (r < br - 4 && r > br - 14) { const a = G[k]; for (let c = 0; c < COLS; c++) if (a[c] && (a[c].t === 'c' || a[c].t === 's')) kill(r, c, 'p') } }
  accT += dt; if (accT >= 5) { const k = S.rt < 60 ? .3 : .08; S.rate += (acc / accT - S.rate) * k; S.mr += ((S.d - accR) / accT - S.mr) * k; S.rt += accT; acc = 0; accR = S.d; accT = 0 }
}
function dash(x, y) { const b = balls[0]; if (dashT > 0 || !upOpen(UPI.das)) return false; const dx = x - b.x, dy = y - b.y, d = hypot(dx, dy) || 1; if (d < 4) return false; dashT = C.dcd; b.vx = dx / d * 540; b.vy = dy / d * 540; b.dash = min(.6, d / 540 + .06); power(b, C.dash); S.st.dash++; EV('dash', b); return true }
// ---- truhly: nabídka itemů ----
const PACK = [[100, .00004], [25, .0006], [10, .004], [5, .03], [2, .15]]; // kolik kusů naráz; štěstí posouvá šance nahoru bez stropu
const dropPool = () => IK.filter(k => ITEMS[k].w <= S.wr);
function offer() { if (S.offer) return S.offer; if (S.chests < 1) return null; const full = kinds() >= slots(), pool = (full ? Object.keys(S.items) : dropPool()), o = [], n = 3 + perk('pick'), w = k => itn(k) ? 2.2 : 1; while (o.length < n && o.length < pool.length) { const left = pool.filter(k => !o.some(q => q[0] === k) && !(S.mrg && k === S.mrg.b)); if (!left.length) break; let r = random() * left.reduce((a, k) => a + w(k), 0), k = left[0]; for (const z of left) { r -= w(z); if (r <= 0) { k = z; break } } if (!o.length && fus('magnet')) k = S.mrg.a; const l = random(); let p = 0, n = 1; for (const [m, q] of PACK) if (l < (p += q * C.luck)) { n = m; break } o.push([k, n]) } return S.offer = o }
function found() { const a = []; for (const q of COMBOS) if (C.cb[q.id] && !S.cmb[q.id]) { S.cmb[q.id] = 1; a.push(q) } return a }
const best = o => o.map((q, i) => [q[1] * 2 + (itn(q[0]) ? 1.5 : kinds() < 3 ? 1 : 0) + random() * .5, i]).sort((a, b) => b[0] - a[0])[0][1];
const A = {
  up(id) { const [n, c] = upBuy(id); if (!n || S.coins < c) return false; S.coins -= c; const a = floor(S.up[id] / 10); S.up[id] += n; calc(); syncBalls(); return floor(S.up[id] / 10) > a && TEN[id] ? 'mile' : true },
  il(k) { const c = ilCost(k); if (!itn(k) || S.coins < c) return false; S.coins -= c; S.il[k] = (S.il[k] || 0) + 1; calc(); return true },
  take(i) { const o = S.offer; if (!o || !o[i]) return false; const [k, n] = o[i], a = tier(k); S.items[k] = itn(k) + n; if (S.mrg && k === S.mrg.a) S.items[S.mrg.b] = itn(S.mrg.b) + n; S.seen[k] = 1; S.chests--; S.offer = null; S.st.items = max(S.st.items, itemSum()); calc(); syncBalls(); return { k, n, up: tier(k) > a ? tier(k) : 0, cmb: found() } },
  merge(a, b, f) { if (!canMerge() || a === b || itn(a) < MERGE || itn(b) < MERGE || !fOpts(a, b).includes(f)) return false; S.mrg = { a, b, f }; S.offer = null; S.st.mrg++; novaT = 4; trigK = killN; calc(); syncBalls(); return true },
  drop(k) { if (!itn(k) || merged(k)) return false; delete S.items[k]; delete S.il[k]; S.offer = null; calc(); return true },
  heat() { if (S.heat < 1 || S.heatT > 0) return false; S.heat = 0; S.heatT = C.heatLen; S.st.heat++; power(balls[0]); return true },
  perk(id) { const p = PERKS.find(p => p.id === id), l = perk(id); if (l >= p.max || p.f > S.falls || S.sp < p.c(l)) return false; S.sp -= p.c(l); S.perk[id] = l + 1; calc(); if (!S.asc) syncBalls(); return true },
  fall() { const g = sparkGain(); if (g < 1) return false; S.sp += g; S.spT += g; S.falls++; S.asc = g; return g },
  begin() { if (!S.asc) return false; S.asc = 0; Object.assign(S, { coins: 0, life: 0, up: NEW().up, items: {}, il: {}, mrg: null, mt: 0, chests: perk('item'), offer: null, ct: 0, cn: 0, d: 0, bk: 0, bhp: null, heat: 0, heatT: 0, rate: 0, mr: 0, rt: 0, seed: floor(random() * 1e9) }); acc = accR = accT = 0; bossT = 0; tm = {}; const m = 20 * perk('lift'); calc(); if (m) { let v = 0; for (let r = 0; r < m; r++) v += valAt(r) * 5; while (wEnd(S.bk) - BH <= m) S.bk++; S.d = m; accR = m; earn(v * C.coin) } reset(); return true },
};
function auto() { const a = perk('auto'); if (!a || S.asc) return; for (let g = 0; g < 8; g++) { let did = 0; for (const u of UPS) { if (!upOpen(u) || a < 2 && u.id !== 'pow' && u.id !== 'val') continue; const [n, c] = upBuy(u.id, 1); if (n && c < S.coins * (u.id === 'pow' ? .5 : .25)) { const b = S.set.buy; S.set.buy = 1; A.up(u.id); S.set.buy = b; did = 1 } } if (!did) break } if (a > 1 && S.heat >= 1 && A.heat()) EV('heat') }
// když je hra zavřená: nic, dokud si hráč ve stromu nekoupí „Kope i beze mě“
function offline(sec) { const [q, h] = idle(perk('off')); if (!q || sec < 60 || S.asc) return null; const eff = min(sec, h * 3600) * q, v = S.rate * eff, d0 = S.d; earn(v); let left = eff, r = S.d, mr = S.mr; const stop = wEnd(S.bk) - BH; while (mr > 1e-6 && r < stop && r - d0 < 300) { left -= 1 / mr; if (left < 0) break; r++; mr /= 1.02 } S.d = r; S.best = max(S.best, r); accR = r; calc(); return { real: sec, v, m: r - d0, stop: sec > h * 3600 } }
// ---- trofeje a úkoly na začátek ----
const TROPHY = []; const tr = (id, ic, vs, f, n) => vs.forEach((v, i) => TROPHY.push({ id: id + i, ic, v, f, n: () => n(v.toLocaleString(EN() ? 'en-US' : 'cs-CZ')) }));
tr('d', 'pad', [25, 60, 160, 300, 480, 700, 950, 1250, 1600, 2000, 2450, 2950, 4000], () => S.best, v => [`Hloubka ${v} m`, `Depth ${v} m`]); tr('b', 'boss', [1, 3, 10, 30, 80], () => S.st.boss, v => [`Poražení strážci: ${v}`, `Guardians beaten: ${v}`]);
tr('k', 'pow', [100, 1e3, 1e4, 1e5, 1e6], () => S.st.blk, v => [`Rozbité kostky: ${v}`, `Blocks broken: ${v}`]); tr('i', 'truhla', [10, 25, 50, 100], () => S.st.items, v => [`${v} itemů v jednom pádu`, `${v} items in one fall`]);
tr('c', 'kniha', [1, 5, 10, 14, 20, 29, 38, 48], () => Object.keys(S.cmb).length, v => [`Objevená komba: ${v}`, `Combos discovered: ${v}`]); tr('r', 'relik', [1, 5, 12, 22], () => Object.keys(S.rel).length, v => [`Relikvie: ${v}`, `Relics: ${v}`]); tr('m', 'duc', [1, 5, 20], () => S.st.mrg, v => [`Sloučené itemy: ${v}`, `Items merged: ${v}`]); tr('f', 'jiskra', [1, 3, 10, 30], () => S.falls, v => [`Nové pády: ${v}`, `New falls: ${v}`]);
function trophies() { const got = []; for (const t of TROPHY) if (!S.tro[t.id] && t.f() >= t.v) { S.tro[t.id] = 1; got.push(t) } if (got.length) calc(); return got }
const QUESTS = [
  { n: ['Kup Sílu', 'Buy Power'], p: () => S.up.pow > 0 }, { n: ['Kup Rychlost', 'Buy Speed'], p: () => S.up.spd > 0 }, { n: ['Vykopej truhlu a vyber si item', 'Dig up a chest and pick an item'], p: () => S.st.items > 0 }, { n: ['Ťukni do šachty a pošli výpad', 'Tap the shaft to dash'], p: () => S.st.dash > 0, at: 25 },
  { n: ['Poraz prvního strážce', 'Beat the first guardian'], p: () => S.st.boss > 0 }, { n: ['Pusť Žár, až bude plný', 'Start Heat when it is full'], p: () => S.st.heat > 0 }, { n: ['Měj jeden item 5×', 'Own five of one item'], p: () => Object.values(S.items).some(n => n > 4) || S.falls > 0 }, { n: ['Objev první kombo', 'Discover your first combo'], p: () => Object.keys(S.cmb).length > 0 }, { n: ['Začni nový pád', 'Start a new fall'], p: () => S.falls > 0 },
];
const quest = () => { while (QUESTS[S.q] && QUESTS[S.q].p()) S.q++; const q = QUESTS[S.q]; return q && S.best >= (q.at || 0) ? q : null };
