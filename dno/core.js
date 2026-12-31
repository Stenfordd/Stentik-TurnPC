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
const pctN = (v, d = 0) => { if (v >= 10) return num(v, 1) + '×'; v *= 100; return (v < 1000 ? (EN() ? String(+v.toFixed(d)) : String(+v.toFixed(d)).replace('.', ',')) : num(v)) + (EN() ? '%' : ' %') };
const dur = s => { s = max(0, ceil(s)); const h = floor(s / 3600), m = floor(s % 3600 / 60); return h >= 48 ? floor(h / 24) + ' d ' + h % 24 + ' h' : h ? h + ' h ' + m + ' min' : m ? m + ' min' + (m < 10 && s % 60 ? ' ' + s % 60 + ' s' : '') : s + ' s' };
function seeded(a) { return () => { a |= 0; a = a + 0x6D2B79F5 | 0; let t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296 } }

const HPG = 1.05, JMP = 60, VP = .95, HP0 = 5, bossK = i => min(3000, 300 + 250 * i); // výdrž roste s každým metrem a v každém novém světě skočí; cena = výdrž^VP
const hpAt = r => HP0 * HPG ** max(0, r) * JMP ** worldAt(r), valAt = r => (hpAt(r) / HP0) ** VP, bossHP = i => hpAt(wEnd(i) - 1) * bossK(i);
const NEW = () => ({
  v: 1, t: Date.now(), pt: 0, seed: floor(random() * 1e9), coins: 0, life: 0, total: 0, up: { pow: 0, spd: 0, val: 0, crt: 0, bal: 0, das: 0 }, items: {}, chests: 0, offer: null, d: 0, best: 0, bk: 0, bhp: null, heat: 0, heatT: 0,
  sp: 0, spT: 0, perk: {}, falls: 0, asc: 0, wr: 0, tro: {}, skin: 'kul', q: 0, rate: 0, mr: 0, rt: 0, st: { jump: 0, blk: 0, crit: 0, dash: 0, chest: 0, boss: 0, mole: 0, tnt: 0, geo: 0, big: 0 }, set: { en: 0, snd: 1, mus: 1, vib: 1, buy: 1 },
});
const perk = id => S.perk[id] || 0, itn = id => S.items[id] || 0, itemSum = () => Object.values(S.items).reduce((a, b) => a + b, 0);
const upMul = l => (1 + l) * 2 ** floor(l / 10);
function calc() {
  const c = C = {}, u = S.up; c.tro = Object.keys(S.tro).length; c.items = itemSum();
  c.glob = (1 + .03 * c.tro);
  c.D = upMul(u.pow) * (1 + .2 * itn('tez') + .04 * itn('kor') * c.items) * 1.6 ** itn('srd') * 1.6 ** perk('dmg') * c.glob;
  c.sp = (1 + .055 * u.spd) * (1 + .05 * perk('spd')) * (1 + hyper(.07, itn('pru')));
  c.crit = .02 * u.crt + .07 * itn('lup'); c.cx = 3 + .7 * itn('coc');
  c.coin = (1 + .12 * u.val) * 2 ** floor(u.val / 10) * (1 + .18 * itn('pra')) * 1.7 ** itn('zla') * 1.6 ** perk('coin') * (1 + .15 * S.wr) * c.glob;
  c.balls = u.bal + itn('dvo') + perk('ball'); c.show = min(12, c.balls); c.small = .35 * (c.balls > 12 ? c.balls / 12 : 1);
  c.dash = 4 + u.das * .8; c.dcd = max(1.5, 6 - .15 * u.das); c.haste = 1 + .4 * itn('hod'); c.mir = 1 + itn('zrc');
  c.luck = (1 + .35 * itn('ctl')) * (1 + .25 * perk('luck')); c.bossX = 1 + .4 * perk('boss'); c.heatLen = 8 + 2 * perk('fire'); c.ref = 1 - 1 / (1 + .18 * itn('hro'));
  return c;
}
const upCost = (id, l = S.up[id]) => UPI[id].c * UPI[id].g ** l;
function upBuy(id, mode = S.set.buy) { // [kolik úrovní, cena]
  const u = UPI[id], l = S.up[id], left = (u.max ?? 1e9) - l; if (left < 1) return [0, 0]; let n = mode === 'max' ? max(1, floor(Math.log(1 + S.coins * (u.g - 1) / upCost(id)) / Math.log(u.g) + 1e-9)) : mode === 10 && u.g < 1.5 ? 10 - l % 10 : 1; n = min(n, left);
  return [n, upCost(id) * (u.g ** n - 1) / (u.g - 1)];
}
const earn = v => { S.coins += v; S.life += v; S.total += v };
const sparkGain = (d = S.d) => d < 100 ? 0 : floor((d / 60) ** 2 * 1.0118 ** d);

// ---- šachta ----
let G = {}, dig = 0, low = -1e9; // řádky s kostkami
const rowSeed = r => seeded((r * 7919 + S.seed) | 0);
const noise = (r, c, k) => { const f = (a, b) => { let h = Math.imul(a * 374761393 + b * 668265263 + S.seed + k * 9973 | 0, 1274126177); h ^= h >>> 15; return ((h >>> 0) % 1000) / 1000 }, y = r / 3.2, x = c / 2.6, y0 = floor(y), x0 = floor(x), fy = y - y0, fx = x - x0; return (f(y0, x0) * (1 - fx) + f(y0, x0 + 1) * fx) * (1 - fy) + (f(y0 + 1, x0) * (1 - fx) + f(y0 + 1, x0 + 1) * fx) * fy };
const chestRow = k => k === 0 ? 7 : k * 20 + floor(seeded(k * 131 + S.seed)() * 12); // jedna truhla na každých 20 m
function genRow(r) {
  if (r < 0) return arr(COLS, null); const i = worldAt(r), W = WORLDS[i % WN], q = rowSeed(r), h = hpAt(r) * (r < 6 ? .55 : i ? 1 : min(5, 1 + (r - 6) / 6)); if (r >= wEnd(i) - BH) return i < S.bk ? arr(COLS, null) : arr(COLS, () => ({ t: 'B', w: i }));
  const near = r >= wEnd(i) - BH - 2 || r === wStart(i), k = floor(r / 20), cr = chestRow(k) === r ? floor(q() * COLS) : -1, geo = S.falls && r % 45 === (S.seed + floor(r / 45) * 17) % 45 ? floor(q() * COLS) : -1;
  return arr(COLS, c => {
    const a = q(), v = floor(q() * 4); let t = 'n', H = h, m = 1; if (c === cr) return { t: 'c', hp: h, mh: h, m: 3, v }; if (c === geo) return { t: 's', hp: h * 2, mh: h * 2, m: 5, v };
    if (!near && r > 3 && noise(r, c, 1) < W.cav) return null; let p = 0; const is = x => a < (p += x);
    if (is(W.tnt)) t = 't'; else if (is(W.bou)) t = 'b'; else if (W.kry && noise(r, c, 2) < W.kry * 1.7) { t = 'k'; H = h * .8; m = 1.6 } else if (W.lav && noise(r, c, 3) < W.lav * 2) { t = 'l'; H = h * .7; m = 1.3 } else if (is(W.ore * (r < 12 ? .5 : 1))) { t = 'g'; H = h * 1.5; m = 9 } else if (is(W.hard)) { t = 'h'; H = h * 2.6; m = 3 }
    return { t, hp: H, mh: H, m, v };
  });
}
const row = r => G[r] || (G[r] = genRow(r)), cell = (r, c) => c < 0 || c >= COLS || r < low ? null : row(r)[c];
const iced = q => q.ice > clk ? 1 + .6 * itn('led') * C.mir : 1; let bossIce = 0;
let balls = [], burns = [], jumpN = 0, tm = { krt: 0, led: 0, met: 0, dir: 0 }, dashT = 0, procs = 0, clk = 0, bossT = 0;
const topRow = () => S.d;
function reset(r = S.d) { // postaví šachtu kolem hloubky r
  G = {}; burns = []; que = []; dig = r; low = r - 26; for (let j = r - 26; j < r; j++) G[j] = arr(COLS, null); if (r > 0) { const i = worldAt(r); if (r >= wEnd(i) - BH && i >= S.bk) dig = r = wEnd(i) - BH }
  balls = [{ x: COLS * TL / 2, y: r * TL - 60, vx: 0, vy: 0, r: 7, main: 1, en: 0, sq: 0 }]; syncBalls(); balls.forEach(b => power(b)); dashT = 0;
}
function syncBalls() { const n = C.show + 1; while (balls.length < n) { const m = balls[0], b = { x: m.x, y: m.y - 6, vx: rnd(-60, 60), vy: -120, r: 4.5, en: 0, sq: 0, id: balls.length }; balls.push(b); power(b) } if (balls.length > n) balls.length = n }
function power(b, k = 1) { let e = C.D * (b.main ? 1 : C.small) * (S.heatT > 0 ? 3 : 1) * k; b.cr = 0; let q = C.crit; while (q > 0 && b.cr < 6) { if (random() < q) { b.cr++; q -= 1 } else break } if (b.cr) { e *= 1 + (C.cx - 1) * b.cr; S.st.crit++ } b.en = e }
// zásahy
function dmg(r, c, a, src) { const q = cell(r, c); if (!q || !(a > 0)) return false; if (q.t === 'B') { hitBoss(a, c * TL + 8, src); return !cell(r, c) } a *= iced(q); if (q.hp > a) { q.hp -= a; q.f = clk; return false } kill(r, c, src); return true }
function around(r, c, R, f) { const n = ceil(R); let bossed = 0; for (let j = -n; j <= n; j++) for (let i = -n; i <= n; i++) if (hypot(i, j) <= R + .3) { const q = cell(r + j, c + i); if (!q) continue; if (q.t === 'B') { if (bossed) continue; bossed = 1 } f(r + j, c + i, q) } }
function blast(r, c, R, a, kind) { EV('blast', c * TL + 8, r * TL + 8, R, kind); around(r, c, R, (y, x) => dmg(y, x, a, 'x')) }
function kill(r, c, src) {
  const q = cell(r, c); if (!q || q.t === 'B') return; G[r][c] = null; S.st.blk++; let v = valAt(r) * q.m * C.coin * (S.heatT > 0 ? 2 : 1), luck = 0; if (itn('min') && random() < hyper(.03, itn('min'))) { v *= 10; luck = 1 } earn(v); acc += v; EV('kill', c, r, q, v, luck, src);
  if (S.heatT <= 0) S.heat = min(1, S.heat + (q.soft ? 1 / 160 : 1 / 90));
  if (r + 1 > S.d) { S.d = r + 1; if (S.d > S.best) S.best = S.d; const w = worldAt(S.d); if (w > S.wr) { S.wr = w; calc() } EV('depth') }
  if (q.t === 'c') { S.chests++; S.st.chest++; EV('chest', c, r) } else if (q.t === 's') { const n = max(1, floor(sparkGain(max(S.best, S.d)) * .02)); S.sp += n; S.spT += n; S.st.geo++; EV('geo', c, r, n) } else if (q.t === 't') { S.st.tnt++; later(.07, () => blast(r, c, 2.5, C.D * 25 * (S.heatT > 0 ? 3 : 1), 'tnt')) } else if (q.t === 'k') { for (const [y, x] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) { const z = cell(r + y, c + x); if (z && z.t === 'k') later(.05, () => { const z = cell(r + y, c + x); if (z && z.t === 'k') dmg(r + y, c + x, C.D * 12, 'k') }) } } else if (q.t === 'l') { for (const [y, x] of [[1, 0], [0, 1], [0, -1], [1, 1], [1, -1]]) if (random() < .6) burn(r + y, c + x, C.D * 3) }
  if (procs > 24) return; procs++; const k = C.mir, D = C.D * (S.heatT > 0 ? 3 : 1);
  if (itn('roz') && random() < .12) for (let i = 0; i < k; i++) later(.06 + i * .1, () => blast(r, c, 1.4, D * .6 * itn('roz'), 'roz'));
  if (itn('str')) { const n = itn('str') * k, m = min(n, 5); for (let i = 0; i < m; i++) { const t = nearCell(r, c, 3); if (t) { EV('shard', c * TL + 8, r * TL + 8, t[1] * TL + 8, t[0] * TL + 8); later(.08, () => dmg(t[0], t[1], D * .25 * n / m, 's')) } } }
  if (itn('dom')) later(.05, () => { if (cell(r + 1, c)) { EV('hit', c * TL + 8, (r + 1) * TL, .5); dmg(r + 1, c, D * .6 * itn('dom') * k, 'd') } });
}
function nearCell(r, c, R) { const a = []; for (let j = -1; j <= R; j++) for (let i = -R; i <= R; i++) if ((i || j) && cell(r + j, c + i)) a.push([r + j, c + i]); return a.length ? pick(a) : null }
function burn(r, c, a, gen = 0) { const q = cell(r, c); if (!q) return; const b = burns.find(b => b.r === r && b.c === c); if (b) { b.a = max(b.a, a); b.t = 3 } else if (burns.length < 60) burns.push({ r, c, a, t: 3, k: 0, gen }) }
let que = []; const later = (t, f) => { if (que.length < 400) que.push([t, f]) }; let acc = 0, accR = 0, accT = 0;
// strážce
const bossOn = () => S.bk <= worldAt(dig + 14) && dig + 14 >= wEnd(S.bk) - BH, bossRow = () => wEnd(S.bk) - BH;
const bossEye = () => { const k = S.bk % 4, p = bossT, w = COLS * TL; return { x: k === 0 ? w / 2 : k === 1 ? w / 2 + sin(p * .8) * w * .32 : k === 2 ? (floor(p / 3) % 2 ? w * .24 : w * .76) : w / 2 + sin(p * 1.5) * w * .38, open: k === 0 ? p % 4 < 2.4 : k === 1 ? true : k === 2 ? p % 3 < 2.5 : p % 5 < 3.6 } };
function hitBoss(a, x, src) {
  if (S.bhp == null) S.bhp = bossHP(S.bk); const e = bossEye(), weak = e.open && abs(x - e.x) < 17; a *= C.bossX * (weak ? 3 : 1) * (bossIce > 0 ? 1 + .6 * itn('led') * C.mir : 1); const f = min(a, S.bhp), M = bossHP(S.bk), v = f / M * valAt(bossRow()) * bossK(S.bk) * C.coin * (S.heatT > 0 ? 2 : 1); earn(v); acc += v; S.bhp -= f; if (S.heatT <= 0) S.heat = min(1, S.heat + 1 / 260); EV('boss', x, a, weak, v, src);
  if (S.bhp <= M * 1e-9) { const i = S.bk, r = bossRow(); S.bk++; S.bhp = null; for (let j = 0; j < BH; j++) G[r + j] = arr(COLS, null); S.d = max(S.d, r + BH); S.best = max(S.best, S.d); const bonus = valAt(r) * bossK(i) * .5 * C.coin; earn(bonus); S.chests += 2; S.st.boss++; const w = worldAt(S.d), nw = w > S.wr; S.wr = max(S.wr, w); calc(); EV('bossdie', i, r, bonus, nw) }
}
// Když se kulička zasekne (u strážce nebo na tvrdých kostkách), sesype se shora měkká suť, ať je pořád co rozbíjet. Výdrž má podle tvé síly a cenu ve stejném poměru.
let rubT = 2, deepT = 0, deepD = 0; function rubble(dt) {
  if (S.d !== deepD) { deepD = S.d; deepT = clk } const boss = bossOn() && dig >= bossRow() - 4; rubT -= dt; if (rubT > 0 || !boss && clk - deepT < 7) return; rubT = 1.3;
  const base = boss ? bossRow() : S.d, by = floor(balls[0].y / TL), W = WORLDS[worldAt(max(0, base - 1)) % WN]; let n = 0; for (let j = -7; j <= 2; j++) for (let c = 0; c < COLS; c++) { const q = cell(base + j, c); if (q && q.soft) n++ } if (n > 20) return; let put = 0;
  for (const c of arr(COLS, i => i).sort(() => random() - .5)) { if (put > 5) break; let j = max(low, base - 9); if (cell(j, c)) continue; while (j < base + 3 && !cell(j + 1, c)) j++; if (!cell(j + 1, c) || abs(j - by) < 3 && abs(c * TL + 8 - balls[0].x) < 28 || j < base - 7) continue; const h = hpAt(j), a = random(), t = a < .1 ? 'g' : a < .15 ? 't' : a < .27 ? 'h' : W.kry && a < .42 ? 'k' : W.lav && a < .42 ? 'l' : 'n', k = { g: 1.5, h: 2.6 }[t] || 1, H = min(h, C.D * rnd(.5, 1.7)) * k, r = H / (h * k); G[j][c] = { t, hp: H, mh: H, m: ({ g: 9, h: 3 }[t] || 1) * r, v: floor(random() * 4), soft: 1, drop: clk + put * .05 }; put++ }
  if (put) EV('rubble', base);
}
// pohyb: míří na zvláštní kostky a tam, kde je díra nejhlubší
function surf(c, r) { for (let j = r - 3; j < r + 14; j++) if (cell(j, c)) return j; return r + 14 }
function aim(b) { const r = floor(b.y / TL), c0 = clamp(floor(b.x / TL), 0, COLS - 1); let best = c0, bs = -1e9; for (let c = 0; c < COLS; c++) { const s = surf(c, r), q = cell(s, c); let v = (s - r) * .55 + random() * 2.6 - abs(c - c0) * .22; if (q) v += ({ c: 7, s: 6, g: 2.2, t: 2.4, k: 1.4, b: 1.2, l: .8, h: -.8 }[q.t] || 0) + (q.mh ? (1 - q.hp / q.mh) * 3.6 : 0); if (q && q.t === 'B') { const e = bossEye(); v = -abs(c * TL + 8 - e.x) * .02 + random() * 2.2 } if (v > bs) { bs = v; best = c } } return best * TL + 8 + rnd(-3, 3) }
const GR = 640, JUMP = 215;
function launch(b, k = 1) { b.vy = -JUMP * rnd(.86, 1.08) * k; const T = 2 * -b.vy / GR + .08, tx = aim(b); b.vx = clamp((tx - b.x) / T, -190, 190); power(b, b.boost || 1); b.boost = 0; b.sq = 1; b.fall = 0; if (b.main) { S.st.jump++; jumpN++; if (itn('spu') && jumpN % 5 === 0) { b.en *= 2 + itn('spu'); b.sup = 1 } else b.sup = 0 } }
function touch(b, r, c, side) { // vrací true, když kulička kostkou proletí
  const q = cell(r, c); if (!q) return true; const D = C.D * (b.main ? 1 : C.small) * (S.heatT > 0 ? 3 : 1), x = c * TL + 8, y = r * TL + 8; let pass = false;
  if (q.t === 'B') { hitBoss(b.en, b.x, b.main ? 'b' : 'm'); b.en = 0; pass = !cell(r, c) } else if ((q.ice > clk && (q.hp /= iced(q), q.ice = 0), b.en >= q.hp)) { b.en -= q.hp * (1 - C.ref); const wide = b.main && b.en > q.hp * 14; if (q.t === 'b') { kill(r, c, 'b'); b.boost = 5; launch(b, 1.75); b.en *= 1; EV('bounce', x, y); return 'up' } kill(r, c, 'b'); pass = true; if (wide) for (const i of [-1, 1]) { const z = cell(r, c + i); if (z && z.t !== 'B') { if (b.en > z.hp) kill(r, c + i, 'w'); else z.hp -= b.en } } } else { q.hp -= b.en; q.f = clk; b.en = 0 }
  EV('hit', b.x, side ? b.y : r * TL, pass ? .4 : 1, b);
  if (random() < .15 && itn('ble')) for (let i = 0; i < C.mir; i++) { let p = [r, c]; const pts = [[b.x, b.y]]; for (let n = 0; n < min(9, 2 + itn('ble')); n++) { const t = nearCell(p[0], p[1], 3); if (!t) break; pts.push([t[1] * TL + 8, t[0] * TL + 8]); const e = D * .8 * max(1, (2 + itn('ble')) / 9); later(.03 * n + .1 * i, () => dmg(t[0], t[1], e, 'z')); p = t } if (pts.length > 1) EV('zap', pts) }
  if (itn('zap') && random() < .2) burn(r, c, D * .5 * itn('zap') * C.mir);
  if (itn('kla') && !pass && b.main) { const n = 1 + min(2, floor(itn('kla') / 3)); EV('slam', x, r * TL, n); for (let i = 1; i <= n; i++) for (const s of [-1, 1]) later(.04 * i, () => dmg(r, c + s * i, D * .4 * itn('kla') * C.mir, 'h')) }
  return pass;
}
function move(b, dt) {
  const W = COLS * TL; b.sq = max(0, b.sq - dt * 5); if (b.dash > 0) b.dash -= dt; else b.vy = min(b.vy + GR * dt, 470 + (S.heatT > 0 ? 130 : 0)); let left = dt, guard = 0;
  while (left > 1e-6 && guard++ < 40) {
    const v = max(abs(b.vx), abs(b.vy), 1), h = min(left, 5 / v); left -= h; b.x += b.vx * h; if (b.x < b.r) { b.x = b.r; b.vx = abs(b.vx); EV('wall', b) } else if (b.x > W - b.r) { b.x = W - b.r; b.vx = -abs(b.vx); EV('wall', b) }
    const q = b.r * .55; let c = floor((b.x + Math.sign(b.vx) * b.r) / TL);
    for (const y of [b.y - q, b.y + q]) { const r = floor(y / TL); if (c >= 0 && c < COLS && cell(r, c) && floor(b.x / TL) !== c) { const p = touch(b, r, c, 1); if (p === 'up') return; if (!p) { b.x = b.vx > 0 ? c * TL - b.r - .01 : (c + 1) * TL + b.r + .01; b.vx = -b.vx * .9; power(b); b.dash = 0; break } } }
    b.y += b.vy * h; const dn = b.vy > 0, r = floor((b.y + (dn ? b.r : -b.r)) / TL); const cs = [floor(b.x / TL)]; for (const o of [-q, q]) { const z = floor((b.x + o) / TL); if (z !== cs[0] && z >= 0 && z < COLS) cs.push(z) }
    for (const c of cs) if (cell(r, c)) { const p = touch(b, r, c, 0); if (p === 'up') return; if (!p) { b.dash = 0; if (dn) { b.y = r * TL - b.r - .01; launch(b) } else { b.y = (r + 1) * TL + b.r + .01; b.vy = abs(b.vy) * .4; power(b) } break } }
  }
  const r = floor(b.y / TL), c = floor(b.x / TL); if (cell(r, c)) { let j = r; while (cell(j, c) && j > r - 30) j--; b.y = (j + 1) * TL - b.r - .01; b.vy = -80 }
}
function step(dt) {
  clk += dt; procs = 0; S.pt += dt; dashT = max(0, dashT - dt); if (S.heatT > 0) { S.heatT -= dt; if (S.heatT <= 0) { S.heatT = 0; EV('heatoff') } } if (bossOn()) bossT += dt; rubble(dt);
  if (que.length) { const now = []; que = que.filter(q => (q[0] -= dt) > 0 || (now.push(q[1]), false)); for (const f of now) f() }
  const m = balls[0]; for (const b of balls) { move(b, dt * C.sp * (b.main ? 1 : 1.1)); if (!b.main && (b.y < m.y - 170 || b.y > m.y + 230)) { b.x = m.x; b.y = m.y - 8; b.vy = -100; b.vx = rnd(-80, 80); EV('warp', b) } }
  dig = max(dig, floor(m.y / TL)); const br = floor(m.y / TL), bc = clamp(floor(m.x / TL), 0, COLS - 1), D = C.D * (S.heatT > 0 ? 3 : 1), hs = dt * C.haste;
  for (const b of burns) { b.t -= dt; b.k += dt; const q = cell(b.r, b.c); if (!q) { b.t = 0; continue } if (b.k > .5) { b.k = 0; if (dmg(b.r, b.c, b.a / 6, 'f')) { b.t = 0; if (b.gen < 3) { const n = nearCell(b.r, b.c, 1); if (n) burn(n[0], n[1], b.a * .8, b.gen + 1) } } } } burns = burns.filter(b => b.t > 0 && b.r > br - 18);
  if (itn('krt') && (tm.krt += hs) > 2) { tm.krt = 0; for (let i = 0; i < C.mir; i++) { const t = nearCell(br + 1, bc, 3); if (t) { EV('mole', t[1], t[0]); later(.25, () => dmg(t[0], t[1], D * (1 + itn('krt')), 'k')) } } }
if (itn('led') && (tm.led += hs) > 7) { tm.led = 0; EV('frost', m.x, m.y); around(br + 1, bc, 4, (r, c, q) => { if (q.t === 'B') bossIce = 4; else q.ice = clk + 6 }) } bossIce = max(0, bossIce - dt);
  if (itn('met') && (tm.met += hs) > 8) { tm.met = 0; for (let i = 0; i < C.mir; i++) { const c = clamp(bc + floor(rnd(-2, 3)), 0, COLS - 1), r = surf(c, br); EV('meteor', c * TL + 8, r * TL, i * .25); later(.45 + i * .25, () => blast(r, c, 1.5, D * (4 + 5 * itn('met')), 'met')) } }
  if (itn('dir') && (tm.dir += hs) > 14) { tm.dir = 0; const r = br + 2, c = bc; EV('hole', c * TL + 8, r * TL + 8); for (let i = 0; i < 6; i++) later(.3 + i * .22, () => around(r, c, 2.8, (y, x) => dmg(y, x, D * 2 * itn('dir') * C.mir, 'o'))) }
  low = max(low, br - 28); for (const k in G) { const r = +k; if (r < low) { delete G[k] } else if (r < br - 5 && r > br - 14) { const a = G[k]; for (let c = 0; c < COLS; c++) if (a[c] && (a[c].t === 'c' || a[c].t === 's')) { EV('missed', c, r); kill(r, c, 'p') } } }
  accT += dt; if (accT >= 5) { const k = S.rt < 60 ? .3 : .08; S.rate += (acc / accT - S.rate) * k; S.mr += ((S.d - accR) / accT - S.mr) * k; S.rt += accT; acc = 0; accR = S.d; accT = 0 }
}
function dash(x, y) { const b = balls[0]; if (dashT > 0) return false; const dx = x - b.x, dy = y - b.y, d = hypot(dx, dy) || 1; if (d < 4) return false; dashT = C.dcd; b.vx = dx / d * 560; b.vy = dy / d * 560; b.dash = min(.6, d / 560 + .06); power(b, C.dash); S.st.dash++; EV('dash', b); return true }
// ---- předměty ----
function rollRar() { const l = C.luck, w = [79, 19 * l, 2 * l], q = random() * (w[0] + w[1] + w[2]); return q < w[2] ? 2 : q < w[2] + w[1] ? 1 : 0 }
function offer() { if (S.offer) return S.offer; if (S.chests < 1) return null; const o = []; let g = 0; while (o.length < 3 + perk('pick') && g++ < 200) { const r = rollRar(), k = pick(IK.filter(k => ITEMS[k].r === r)); if (!o.includes(k)) o.push(k) } return S.offer = o }
const A = {
  up(id) { const [n, c] = upBuy(id); if (!n || S.coins < c) return false; S.coins -= c; const a = floor(S.up[id] / 10); S.up[id] += n; calc(); syncBalls(); return floor(S.up[id] / 10) > a && (id === 'pow' || id === 'val') ? 'mile' : true },
  take(i) { const o = S.offer; if (!o || !o[i]) return false; const k = o[i]; S.items[k] = itn(k) + 1; S.chests--; S.offer = null; calc(); syncBalls(); return k },
  takeAll() { const got = {}; while (S.chests > 0) { const o = offer(), i = o.indexOf(o.slice().sort((a, b) => ITEMS[b].r - ITEMS[a].r || itn(b) - itn(a))[0]), k = this.take(i); got[k] = (got[k] || 0) + 1 } return got },
  heat() { if (S.heat < 1 || S.heatT > 0) return false; S.heat = 0; S.heatT = C.heatLen; S.st.heat = (S.st.heat || 0) + 1; power(balls[0]); return true },
  perk(id) { const p = PERKS.find(p => p.id === id), l = perk(id); if (l >= p.max || S.sp < p.c(l)) return false; S.sp -= p.c(l); S.perk[id] = l + 1; calc(); if (!S.asc) syncBalls(); return true },
  fall() { const g = sparkGain(); if (g < 1) return false; S.sp += g; S.spT += g; S.falls++; S.asc = g; S.st.big = max(S.st.big, g); return g },
  begin() { if (!S.asc) return false; S.asc = 0; Object.assign(S, { coins: 0, life: 0, up: NEW().up, items: {}, chests: perk('item'), offer: null, d: 0, bk: 0, bhp: null, heat: 0, heatT: 0, rate: 0, mr: 0, rt: 0, seed: floor(random() * 1e9) }); acc = accR = accT = 0; que = []; bossT = 0; const m = liftM(perk('lift')); calc(); if (m) { let v = 0; for (let r = 0; r < m; r++) v += valAt(r) * 5; while (wEnd(S.bk) <= m) { S.bk++; S.chests += 2 } if (m >= wEnd(S.bk) - BH) S.bk++; for (let k = 0; chestRow(k) < m; k++) S.chests++; S.d = m; accR = m; earn(v * C.coin) } reset(); return true },
};
// ---- trofeje a úkoly ----
const TROPHY = []; const tr = (id, ic, vs, f, n) => vs.forEach((v, i) => TROPHY.push({ id: id + i, ic, v, f, n: () => n(v.toLocaleString(EN() ? 'en-US' : 'cs-CZ')) }));
tr('d', 'jama', [20, 50, 100, 200, 300, 400, 500, 640, 800, 1000, 1200, 1400, 2000, 3000], () => S.best, v => [`Dosáhni hloubky ${v} m`, `Reach a depth of ${v} m`]);
tr('b', 'koruna', [1, 5, 15, 40, 100], () => S.st.boss, v => [`Poražení strážci: ${v}`, `Guardians beaten: ${v}`]); tr('k', 'kladivo', [100, 1e3, 1e4, 1e5, 1e6], () => S.st.blk, v => [`Rozbité kostky: ${v}`, `Blocks broken: ${v}`]);
tr('i', 'truhla', [10, 25, 50, 100, 200], () => max(S.st.items || 0, itemSum()), v => [`${v} předmětů v jednom pádu`, `${v} items in one fall`]); tr('f', 'jiskra', [1, 3, 10, 25, 60], () => S.falls, v => [`Nové pády: ${v}`, `New falls: ${v}`]);
tr('m', 'krtekz', [1, 10, 50, 200], () => S.st.mole, v => [`Chycení zlatí krtci: ${v}`, `Golden moles caught: ${v}`]); tr('t', 'petarda', [10, 100, 1000], () => S.st.tnt, v => [`Odpálené dynamity: ${v}`, `TNT set off: ${v}`]); tr('w', 'sip', [10, 200, 2000], () => S.st.dash, v => [`Výpady: ${v}`, `Dashes: ${v}`]);
function trophies() { const got = []; S.st.items = max(S.st.items || 0, itemSum()); for (const t of TROPHY) if (!S.tro[t.id] && t.f() >= t.v) { S.tro[t.id] = 1; got.push(t) } if (got.length) calc(); return got }
const QUESTS = [ // úkoly, které provedou začátkem; r: c = mince, t = truhly, s = jiskry
  { n: ['Kup 3 úrovně Síly', 'Buy 3 levels of Power'], p: () => [S.up.pow, 3], r: { c: 12 } }, { n: ['Prokopej se do 10 m', 'Dig down to 10 m'], p: () => [S.best, 10], r: { t: 1 } }, { n: ['Vyber si předmět z truhly', 'Pick an item from a chest'], p: () => [itemSum(), 1], r: { c: 25 }, go: 'chest' }, { n: ['Ťukni na kostku a pošli výpad', 'Tap a block to dash'], p: () => [S.st.dash, 3], r: { c: 30 } },
  { n: ['Kup 3 úrovně Rychlosti', 'Buy 3 levels of Speed'], p: () => [S.up.spd, 3], r: { c: 80 } }, { n: ['Rozpal kuličku Žárem', 'Set the ball on fire with Heat'], p: () => [S.st.heat || 0, 1], r: { c: 300 } }, { n: ['Poraz Krtčího krále', 'Beat the Mole King'], p: () => [S.st.boss, 1], r: { t: 1 } }, { n: ['Kup další kuličku', 'Buy another ball'], p: () => [S.up.bal + min(1, S.falls), 1], r: { c: 2000 } },
  { n: ['Dostaň se do 90 m', 'Get to 90 m'], p: () => [S.best, 90], r: { t: 1 } }, { n: ['Chyť zlatého krtka', 'Catch a golden mole'], p: () => [S.st.mole, 1], r: { t: 1 } }, { n: ['Poraz dva strážce', 'Beat two guardians'], p: () => [S.st.boss, 2], r: { t: 2 } }, { n: ['Začni nový pád', 'Start a new fall'], p: () => [S.falls, 1], r: { s: 4 }, go: 'pad' }, { n: ['Kup vylepšení za jiskry', 'Buy an upgrade with sparks'], p: () => [Object.values(S.perk).reduce((a, b) => a + b, 0), 1], r: { t: 2 }, go: 'pad' },
  ...[200, 300, 400, 500, 640, 800, 1000, 1200, 1400].map((v, i) => ({ n: [`Dostaň se do ${v} m`, `Get to ${v} m`], p: () => [S.best, v], r: { t: 2 } })),
];
const quest = () => QUESTS[S.q], questDone = () => { const q = quest(); if (!q) return false; const [a, b] = q.p(); return a >= b };
function claim() { const r = quest().r, o = { c: r.c ? max(r.c, S.rate * 60) : 0, t: r.t || 0, s: r.s || 0 }; earn(o.c); S.chests += o.t; S.sp += o.s; S.spT += o.s; S.q++; return o }
function catchMole() { S.st.mole++; const q = random(); if (q < .16) { S.chests++; return { t: 1 } } if (q < .42) { S.heatT = max(S.heatT, C.heatLen); return { h: 1 } } const c = max(valAt(S.d) * 30 * C.coin, S.rate * 90); earn(c); return { c } }
function auto() { const a = perk('auto'); if (!a || S.asc) return; const b = S.set.buy; S.set.buy = 1; for (let g = 0; g < 8; g++) { let did = 0; for (const u of UPS) { if (a < 2 && u.id !== 'pow') continue; const [n, c] = upBuy(u.id, 1); if (n && c < S.coins * (u.id === 'pow' ? .5 : .25)) { A.up(u.id); did = 1 } } if (!did) break } S.set.buy = b; if (a > 2) { if (S.heat >= 1 && A.heat()) EV('heat'); while (S.chests > 5) { offer(); const o = S.offer, k = o.slice().sort((x, y) => ITEMS[y].r - ITEMS[x].r || itn(y) - itn(x))[0]; A.take(o.indexOf(k)); EV('autopick', k) } } }
// když hráč nehraje: 90 % první 3 h, pak lineárně k nule ve 12 h (Noční směna to prodlouží)
const afkEnd = () => 12 * 3600 * AFKX[perk('off')];
function offline(sec) { if (sec < 30 || S.asc) return null; const e = afkEnd(), a = e / 4, q = min(sec, e), eff = q <= a ? .9 * q : .9 * a + .9 * ((q - a) - (q - a) ** 2 / (2 * (e - a))); const v = S.rate * eff, d0 = S.d, c0 = S.chests; earn(v); let left = eff, r = S.d, mr = S.mr; const stop = wEnd(S.bk) - BH; while (mr > 1e-6 && r < stop && r - d0 < 400) { left -= 1 / mr; if (left < 0) break; for (let k = floor(r / 20); chestRow(k) >= r; k--) { if (chestRow(k) === r) S.chests++; if (chestRow(k) < r || k <= 0) break } r++; mr /= 1.02 } S.d = r; S.best = max(S.best, r); S.wr = max(S.wr, worldAt(r)); accR = r; calc(); return { real: sec, eff, v, m: r - d0, ch: S.chests - c0, stop: sec > e } }
if (typeof module !== 'undefined') module.exports = {};
