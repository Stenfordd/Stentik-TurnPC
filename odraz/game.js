// ODRAZ – samotná hra. Souřadnice jsou v herních pixelech uvnitř arény (0..AW, 0..AH).
const G = { st: 'boot', fast: false, demo: false, time: 0, slow: 1, stop: 0, shake: 0, flash: 0, focus: 1, phase: '', phT: 0, noBoss: true };
let AW = 172, AH = 300, FLOOR = null;
let P = null, R = null, ST = null, E = [], B = [], PR = [], OB = [], Z = [], HOLES = [], PT = [], RG = [], BO = [], NM = [], DOORSX = [];
const AIM = { on: false, dx: 0, dy: 0, x: 0, y: 0, id: null, live: false };
const has = k => (R && R.items[k]) || 0;
const luck = p => { for (let i = 0; i <= has('ctyrlist'); i++) if (random() < p) return true; return false };

// ---------- ukládání ----------
const SAVE0 = { v: 1, un: {}, knights: 0, hero: 'panda', crown: 0, maxCrown: 0, best: 0, wins: 0, runs: 0, found: {}, seen: {}, daily: {}, set: { inv: 0, snd: 1, mus: 1, shake: 1 }, run: null };
let S = (() => { try { const j = JSON.parse(localStorage.getItem('odraz1')); if (j && j.v) return { ...SAVE0, ...j, set: { ...SAVE0.set, ...j.set } } } catch (e) { } return JSON.parse(JSON.stringify(SAVE0)) })();
let cloud = null, cloudT = 0;
function save() { if (G.fast) return; try { localStorage.setItem('odraz1', JSON.stringify(S)) } catch (e) { } if (cloud) { clearTimeout(cloudT); cloudT = setTimeout(() => cloud.set({ json: JSON.stringify(S) }).catch(() => { }), 1500) } }
// v aplikaci Claude se postup navíc zálohuje do soukromého úložiště stránky
(async () => {
  try {
    if (!window.claude || !window.claude.use) return; const [db, user] = await Promise.all([claude.use('db'), claude.use('user')]); if (!db || !user) return;
    const id = await user.id(); if (!id) return; const ref = db.doc('data/users/' + id + '/odraz'), s = await ref.get();
    if (s.exists) {
      const o = JSON.parse(s.data().json); S.un = { ...o.un, ...S.un }; S.found = { ...o.found, ...S.found }; S.seen = { ...o.seen, ...S.seen }; S.daily = { ...o.daily, ...S.daily };
      for (const k of ['knights', 'maxCrown', 'best', 'wins', 'runs']) S[k] = max(S[k] || 0, o[k] || 0); if (!S.run && o.run && !R0) S.run = o.run;
    } else if (s.metadata && s.metadata.fromCache) return;
    cloud = ref; save(); if (G.st === 'title') UI.title();
  } catch (e) { }
})();
let R0 = null; // běžící run (ne ukázka)

// ---------- staty ----------
function calc() {
  const h = HEROES[R.hero], i = has, c = R.crown; const s = ST = {};
  s.maxhp = round((h.hp + 20 * i('bambus')) * (c >= 7 ? .7 : 1) / 2 ** i('sklo'));
  s.dmg = h.dmg * (1 + .25 * i('naraz')) * (1 + .6 * i('titan')) * 2 ** i('sklo');
  s.spd = h.spd * (1 + .08 * i('boty')); s.fric = .82 * (1 / (1 + .08 * i('boty'))) * .5 ** i('perpetuum');
  s.step = .3 + .08 * i('hopik'); s.cap = 8 + 4 * i('perpetuum'); s.ch = h.ch + i('pruzina');
  s.rech = 1.25 * .85 ** i('hodiny') * (c >= 5 ? 1.25 : 1); s.crit = .05 + .12 * i('zub') + .08 * i('upir');
  s.arm = 100 / (100 + 14 * i('polstar')); s.focus = 1.5 + .5 * i('hlava'); s.look = 2 + i('hlava'); s.r = 8 * min(1.8, 1.22 ** i('titan')); s.heal = c >= 3 ? .6 : 1;
  if (P) { P.r = s.r; P.hp = min(P.hp, s.maxhp); P.ch = min(P.ch, s.ch) }
}
const mult = () => 1 + min(P.b, ST.cap) * ST.step;
const speed = o => hypot(o.vx, o.vy);
const SMASH = 3; // od tolika odrazů panda rozbíjí střely
const RAM = 105, ram = () => P.fly && speed(P) > RAM;

// ---------- run ----------
function newRun(hero, crown, daily) {
  const seed = daily ? daily.seed : floor(random() * 1e9);
  R = { seed, room: 0, door: 'item', items: {}, hp: 1e9, hero, crown, daily: daily ? daily.key : null, t: 0, kills: 0, bnc: 0, hits: 0, by: {}, mx: 0, re: 2 }; G.demo = false; R0 = R; S.runs++; P = null; G.first = !!S.seen.aim; startRoom(); if (!G.first) UI.hint('Potáhni prstem dozadu a pusť. Vyletíš na druhou stranu.', 1);
}
const loopN = () => floor(R.room / 15), wi = () => floor(R.room / 5) % 3, isBoss = () => R.room % 5 === 4;
const hpS = () => (1 + .12 * R.room) * 1.5 ** loopN() * (R.crown >= 1 ? 1.2 : 1), dmS = () => (1 + .05 * R.room) * 1.15 ** loopN() * (R.crown >= 8 ? 1.4 : 1);
function startRoom() {
  const rs = seeded(R.seed * 31 + R.room * 7919 + 11); R.rs = null; calc();
  if (!P) { P = { hp: min(R.hp, ST.maxhp), ch: ST.ch, orb: 0 }; }
  Object.assign(P, { x: AW / 2, y: AH - 26, vx: 0, vy: 0, r: ST.r, fly: false, b: 0, roll: 0, d: 4, inv: .8, rt: 0, lt: 9, fk: 0, hurt: 0, bub: has('bublina'), clean: true, frz1: false, dead: false, echo: [], dc: 0, sq: 0 }); P.ch = ST.ch;
  E = []; B = []; PR = []; Z = []; HOLES = []; PT = []; RG = []; BO = []; NM = []; DOORSX = []; OB = []; G.focus = ST.focus; G.slow = 1; AIM.on = AIM.live = false;
  const w = wi(), rm = R.room % 5; SND.world = w;
  if (R.room > 0 && !(isBoss() && w === 2)) { const L = isBoss() ? pick([LAYOUTS[1], LAYOUTS[9], []], rs) : pick(LAYOUTS, rs); for (const [k, x, y] of L) { const o = { k, x: x * AW, y: y * AH, f: 0, u: x, w: y }; if (k === 'pillar') o.r = 9; else if (k === 'bumper') o.r = 11; else { o.hw = 11; o.hh = 9 } OB.push(o) } }
  FLOOR = paintRoom(w, R.seed + R.room * 77, AW, AH);
  // vlny
  G.waves = []; G.wave = 0; const W = WORLDS[w];
  if (isBoss()) G.waves = [[W.boss]];
  else {
    const n = R.room === 0 ? 1 : R.door === 'elite' ? 2 : rs() < .35 + R.room * .02 ? 3 : 2, bud = R.room === 0 ? 3 : 3.4 + R.room * .68 + loopN() * 2;
    const pool = W.pool.filter((_, i) => W.from[i] <= rm);
    for (let i = 0; i < n; i++) { let b = bud * (i ? 1.15 : 1) * (R.door === 'elite' ? .8 : 1) * (n === 3 ? .8 : 1), a = []; while (b > .9 && a.length < 9) { const o = pool.filter(k => FOES[k].c <= b + .3); if (!o.length) break; const k = pick(o, rs); a.push(k); b -= FOES[k].c } G.waves.push(a) }
  }
  G.elites = R.door === 'elite' ? 3 : R.crown >= 4 && R.room > 1 && rs() < .5 ? 1 : 0;
  G.phase = 'fight'; G.phT = .55; G.time = 0; G.bossE = null; UI.hud(true);
  if (!G.demo) {
    R.hp = P.hp; const { rs: _, ...sv } = R; S.run = JSON.parse(JSON.stringify(sv)); S.best = max(S.best, R.room + 1); save(); G.st = 'play'; UI.play(); SND.heat = isBoss() ? 2 : 1;
    if (rm === 0) UI.banner(W.n, loopN() ? 'Smyčka ' + loopN() : 'Svět ' + (w + 1)); else if (isBoss()) UI.banner(FOES[W.boss].n, 'Boss');
  }
}
function freeSpot(r, far = 62) { for (let i = 0; i < 60; i++) { const x = rnd(r + 6, AW - r - 6), y = rnd(r + 10, AH * .72); if (hypot(x - P.x, y - P.y) < far) continue; if (OB.some(o => hypot(o.x - x, o.y - y) < r + 16)) continue; if (E.some(e => hypot(e.x - x, e.y - y) < e.r + r + 4)) continue; return [x, y] } return [AW / 2, 40] }
function addFoe(t, x, y, o = {}) {
  const F = FOES[t]; const bs = F.boss ? (1 + .5 * loopN() * 2) * (R.crown >= 6 ? 1.35 : 1) * (R.crown >= 1 ? 1.2 : 1) : hpS();
  const e = { t, x, y, vx: 0, vy: 0, kx: 0, ky: 0, r: F.r, hp: F.hp * bs, dmg: F.dmg * dmS(), m: F.m, f: 0, fx: 0, fy: 1, st: 'idle', tm: rnd(.5, 1.4), ph: 0, z: 0, hit: 0, hc: 0, frz: 0, stun: 0, sh: 0, spawn: o.spawn ?? .75, boss: F.boss, al: 1, id: random(), ...o };
  if (e.el) { e.hp *= 2.1; e.dmg *= 1.25 } if (o.hpk) e.hp *= o.hpk; e.mhp = e.hp; E.push(e); return e;
}
function nextWave() { const w = G.waves[G.wave++]; for (const t of w) { const F = FOES[t]; const [x, y] = F.boss ? [AW / 2, AH * .26] : freeSpot(F.r); const el = !F.boss && G.elites > 0 && t !== 'bomb' ? (G.elites--, 1) : 0; const e = addFoe(t, x, y, { el, spawn: F.boss ? 1.1 : rnd(.6, .95) }); if (F.boss) { G.bossE = e; UI.boss(e) } } SND.play('warn') }

// ---------- pohyb a odrazy ----------
function collide(o, slide, cb) {
  const out = (nx, ny, k, q) => { const d = o.vx * nx + o.vy * ny; if (d < 0) { const f = slide ? 1 : 2; o.vx -= f * d * nx; o.vy -= f * d * ny; cb && cb(k, nx, ny, q, -d) } };
  if (o.x < o.r) { o.x = o.r; out(1, 0, 'wall') } if (o.x > AW - o.r) { o.x = AW - o.r; out(-1, 0, 'wall') }
  if (o.y < o.r) { o.y = o.r; out(0, 1, 'wall') } if (o.y > AH - o.r) { o.y = AH - o.r; out(0, -1, 'wall') }
  for (const q of OB) {
    if (q.r) { const dx = o.x - q.x, dy = o.y - q.y, d = hypot(dx, dy) || .01, s = q.r + o.r; if (d < s) { o.x = q.x + dx / d * s; o.y = q.y + dy / d * s; out(dx / d, dy / d, q.k, q) } }
    else { const cx = clamp(o.x, q.x - q.hw, q.x + q.hw), cy = clamp(o.y, q.y - q.hh, q.y + q.hh); let dx = o.x - cx, dy = o.y - cy, d = hypot(dx, dy); if (d < o.r) { if (d < .01) { const a = o.x - q.x, b = o.y - q.y; if (abs(a) / q.hw > abs(b) / q.hh) { dx = Math.sign(a) || 1; dy = 0; o.x = q.x + dx * (q.hw + o.r) } else { dx = 0; dy = Math.sign(b) || 1; o.y = q.y + dy * (q.hh + o.r) } d = 1 } else { o.x = cx + dx / d * o.r; o.y = cy + dy / d * o.r } out(dx / d, dy / d, 'block', q) } }
  }
}
function move(o, dt, slide, cb, each) { const n = max(1, ceil(speed(o) * dt / 4)), h = dt / n; for (let i = 0; i < n; i++) { o.x += o.vx * h; o.y += o.vy * h; collide(o, slide, cb); if (each && each()) return } }
function path(x, y, dx, dy, r, nb, len) { const o = { x, y, vx: dx, vy: dy, r }, pts = [[x, y, 0]]; let b = 0, l = 0, hit = null; while (l < len && !hit) { o.x += o.vx * 2; o.y += o.vy * 2; l += 2; collide(o, false, k => { b++ }); if (b > nb) break; pts.push([o.x, o.y, b]); for (const e of E) if (!e.dead && e.spawn <= 0 && e.z < 10 && e.al > .5 && hypot(e.x - o.x, e.y - o.y) < e.r + r) { hit = e; break } } return { pts, hit, b } }

// ---------- efekty ----------
const MAXP = 260;
function puff(x, y, n, c, sp = 60, life = .45, o = {}) { if (G.fast) return; for (let i = 0; i < n && PT.length < MAXP; i++) { const a = o.a !== undefined ? o.a + rnd(-.6, .6) : random() * TAU, v = rnd(.3, 1) * sp; PT.push({ x, y, z: o.z || 5, vx: cos(a) * v, vy: sin(a) * v, vz: rnd(10, 60) * (o.up ?? 1), t: rnd(.5, 1) * life, c: Array.isArray(c) ? pick(c) : c, s: random() < .4 ? 2 : 1 }) } }
const ring = (x, y, r, c, t = .3, w = 1) => { if (!G.fast) RG.push({ x, y, r, c, t, T: t, w }) };
const num = (x, y, s, c, big = 1) => { if (!G.fast && NM.length < 40) NM.push({ x: x + rnd(-4, 4), y, s, c, t: big > 1 ? .9 : .6, big }) };
const shake = v => { G.shake = max(G.shake, v) };
function bolt(x0, y0, x1, y1, c) { if (G.fast) return; const n = max(2, floor(hypot(x1 - x0, y1 - y0) / 9)), p = [[x0, y0]]; for (let i = 1; i < n; i++)p.push([x0 + (x1 - x0) * i / n + rnd(-5, 5), y0 + (y1 - y0) * i / n + rnd(-5, 5)]); p.push([x1, y1]); BO.push({ p, t: .16, c }) }
function splat(x, y, c, r) { if (G.fast || !FLOOR) return; const z = FLOOR.getContext('2d'); z.fillStyle = c; z.globalAlpha = .34; for (let i = 0; i < 9; i++) { const a = random() * TAU, d = random() * r, s = 1 + floor(random() * 3), px0 = clamp(x + cos(a) * d, 2, AW - 5), py0 = clamp(y + sin(a) * d * .7, 2, AH - 4); z.fillRect(round(OX + px0), round(OY + py0), s + 1, s) } z.globalAlpha = 1 }

// ---------- poškození ----------
function hurt(e, d, o = {}) {
  if (e.dead || e.spawn > 0 || e.al < .5 || e.z > 12) return false;
  if (has('paka') && e.hp > e.mhp * .9) d *= 1 + .75 * has('paka');
  if (e.st === 'dizzy') d *= 1.5; if (e.frz > 0) d *= 1.3;
  let cr = !o.nocrit && luck(ST.crit); if (cr) { d *= 2; if (has('upir')) heal(2 * has('upir'), 1) }
  if (e.sh > 0) { e.sh--; ring(e.x, e.y - 8, 14, '#a6daff', .3, 2); SND.play('block'); return false }
  const real = min(d, e.hp); e.hp -= d; e.hit = .09; R.by[o.src || 'ram'] = (R.by[o.src || 'ram'] || 0) + real; R.mx = max(R.mx, d);
  if (d >= 1) num(e.x, e.y - e.r * 1.6 - 6, String(round(d)) + (cr ? '!' : ''), cr ? '#ffcb3f' : o.ram ? '#ffffff' : '#c7b8e8', o.ram && (cr || P.b > 3) ? 2 : 1);
  if (d >= 250) feat('big');
  if (e.hp <= 0) { kill(e, o); return true } return false;
}
function kill(e, o = {}) {
  if (e.dead) return; e.dead = true; R.kills++; const F = FOES[e.t]; puff(e.x, e.y, e.boss ? 60 : 12, [F.col, '#ffffff', F.col], e.boss ? 150 : 90, e.boss ? 1 : .5); splat(e.x, e.y, F.col, e.r * 1.6); ring(e.x, e.y - 5, e.r + 12, F.col, .28, 2); SND.play(e.boss ? 'boom' : 'kill'); shake(e.boss ? 9 : 2.5);
  if (P.ch < ST.ch) { P.ch = min(ST.ch, P.ch + 1) } if (has('svacina')) heal(2 * has('svacina'), 1);
  if (P.fly) { P.fk++; if (P.fk >= 4) feat('multi') } if (e.t === 'knight' && !G.demo) { S.knights++; if (S.knights >= 15) feat('knights') }
  if (has('prach') && o.src !== 'x') explode(e.x, e.y, 26 + 5 * has('prach'), ST.dmg * (.8 + .8 * has('prach')), 'prach');
  CUR = e.t; if (e.el) for (let i = 0; i < 8; i++) shoot(e.x, e.y, i / 8 * TAU + .2, 62, e.dmg * .7, 'orb');
  if (e.t === 'slime2') for (const k of [-1, 1]) addFoe('slime', clamp(e.x + k * 9, 9, AW - 9), e.y, { spawn: .3, hpk: .6 });
  if (e.t === 'bomb' && !e.kick) explode(e.x, e.y, 30, 40 * hpS(), 'bomb');
  if (e.boss) { for (const q of E) if (!q.dead) { q.spawn = 0; q.al = 1; q.z = 0; q.t !== 'slime2' ? kill(q, { src: 'x' }) : (q.dead = true) } B = []; Z = []; G.stop = .12; feat(e.t === 'red' ? 'win' : e.t); if (P.clean) feat('flawless') }
}
function heal(n, raw) { if (!P || P.dead) return; const b = P.hp; P.hp = min(ST.maxhp, P.hp + n * ST.heal); if (P.hp > b + .5) { num(P.x, P.y - 24, '+' + max(1, round(P.hp - b)), '#73cc4e'); if (!raw) SND.play('heal') } }
function explode(x, y, r, d, src, pd = 0) { ring(x, y, r, '#ffcb3f', .32, 3); ring(x, y, r * .7, '#ff8a1f', .25, 3); puff(x, y, 14, ['#ffc53d', '#ff8a1f', '#fff6a8', '#574a74'], 130, .5); SND.play('boom'); shake(4); if (d) for (const e of [...E]) if (!e.dead && hypot(e.x - x, e.y - y) < r + e.r) { knock(e, e.x - x, e.y - y, 90); hurt(e, d, { src, nocrit: src === 'bomb' }) } if (pd && hypot(P.x - x, P.y - y) < r + P.r) hurtP(pd, 'bomb') }
function knock(e, dx, dy, f) { if (e.boss) return; const d = hypot(dx, dy) || 1, k = f * (1 + .6 * min(1, has('kladivo'))) / e.m; e.kx = dx / d * k; e.ky = dy / d * k }
let CUR = null; // kdo zrovna útočí (kvůli závěrečné obrazovce)
function hurtP(d, who) {
  if (P.inv > 0 || P.dead || G.phase !== 'fight') return false; P.inv = .85; P.bl = 1;
  if (P.bub > 0) { P.bub--; ring(P.x, P.y - 8, 18, '#a6daff', .35, 2); puff(P.x, P.y, 10, '#a6daff', 90); SND.play('block'); return true }
  if (G.demo) return true;
  d = max(1, d * ST.arm); P.hp -= d; P.clean = false; R.hits++; R.hw = R.hw || {}; R.hw[who] = round((R.hw[who] || 0) + d); R.last = who; P.hurt = .25; G.flash = .22; G.stop = .06; shake(5); SND.play('hurt'); num(P.x, P.y - 24, '-' + round(d), '#ff6a5a', 2); puff(P.x, P.y, 8, ['#c92f3f', '#ffffff'], 80);
  if (P.hp <= 0) { if (has('fenix')) { R.items.fenix--; if (!R.items.fenix) delete R.items.fenix; P.hp = ST.maxhp / 2; P.inv = 2.5; B = []; ring(P.x, P.y, 90, '#ffc53d', .6, 3); puff(P.x, P.y, 40, ['#ffc53d', '#ff8a1f', '#fff6a8'], 160, .9); SND.play('rare'); UI.toast('Fénixovo pero shořelo', 'fenix'); UI.items() } else { P.hp = 0; P.dead = true; G.phase = 'dead'; G.phT = 1.3; G.slow = .3; puff(P.x, P.y, 40, ['#ffffff', '#ffcb3f', '#4a4089'], 140, 1.1); SND.play('over'); SND.heat = 0 } }
  return true;
}
function shoot(x, y, a, v, d, k, o = {}) { if (B.length > 260) return; if (R.crown >= 2) v *= 1.2; B.push({ x, y, vx: cos(a) * v, vy: sin(a) * v, d, k, r: k === 'arrow' ? 2.5 : 3, t: 7, w: CUR, ...o }) }

// ---------- hráč ----------
function launch(dx, dy) {
  if (P.dead || (G.phase !== 'fight' && G.phase !== 'doors')) return; if (P.ch < 1) { SND.play('empty'); P.nope = .3; return }
  if (G.phase === 'fight') P.ch--; const d = hypot(dx, dy) || 1; dx /= d; dy /= d; P.vx = dx * ST.spd; P.vy = dy * ST.spd; P.fly = true; P.b = 0; P.fk = 0; P.lt = 0; P.inv = max(P.inv, .2); P.frz1 = true; P.sq = .12; P.d = dirIdx(dx, dy);
  puff(P.x, P.y, 7, ['#ffffff', '#c7b8e8'], 80, .35, { a: atan2(-dy, -dx), z: 2 }); SND.play('launch'); G.first = true;
  if (has('dvojnik')) P.echo.push({ t: .28, x: P.x, y: P.y, dx, dy });
  const m = has('mini'); for (let i = 0; i < min(4, m); i++) if (PR.filter(q => q.k === 'mini').length < 8) { const a = atan2(dy, dx) + rnd(-.7, .7); PR.push({ k: 'mini', x: P.x, y: P.y, vx: cos(a) * 270, vy: sin(a) * 270, r: 5, d: ST.dmg * .7, t: 4, src: 'mini', c: .5, bn: 1, hs: {} }) }
}
function onBounce(k, nx, ny, q) {
  const s = speed(P); P.b++; R.bnc++; P.sq = .1; const cap = P.b >= ST.cap;
  if (k === 'bumper') { q.f = .18; const v = max(s, ST.spd * 1.08) / (s || 1); P.vx *= v; P.vy *= v; SND.play('bump'); ring(q.x, q.y - 6, 16, '#bff7e4', .25, 2) } else { P.vx *= .97; P.vy *= .97; SND.play('bounce', P.b) }
  P.d = dirIdx(P.vx, P.vy); puff(P.x - nx * P.r, P.y - ny * P.r, 5, HEAT(P.b), 70, .3); if (P.b > 2) shake(1);
  if (P.b >= 12) feat('bounce'); if (R.hero === 'panda' && P.b % 3 === 0 && P.ch < ST.ch) { P.ch++; ring(P.x, P.y - 8, 14, '#ffcb3f', .3, 2) }
  const x = P.x, y = P.y; if (G.phase !== 'fight') return;
  if (R.hero === 'porc') { const a = atan2(P.vy, P.vx); for (const d of [-.45, 0, .45]) PR.push({ k: 'spine', x, y, vx: cos(a + d) * 300, vy: sin(a + d) * 300, r: 3, d: ST.dmg * .4, t: .8, src: 'spine', c: .3 }) }
  if (has('hrebik')) { const L = near(x, y, 150).slice(0, 1 + has('hrebik')); for (const e of L) { const a = atan2(e.y - y, e.x - x); PR.push({ k: 'nail', x, y, vx: cos(a) * 340, vy: sin(a) * 340, r: 3, d: ST.dmg * .35, t: .7, src: 'hrebik', c: .3 }) } for (let i = L.length; i < 1 + has('hrebik') && L.length; i++) { const e = L[i % L.length], a = atan2(e.y - y, e.x - x) + rnd(-.1, .1); PR.push({ k: 'nail', x, y, vx: cos(a) * 320, vy: sin(a) * 320, r: 3, d: ST.dmg * .35, t: .7, src: 'hrebik', c: .3 }) } if (L.length) SND.play('nail') }
  if (has('dira') && ++P.dc % 6 === 0) { HOLES.push({ x, y, t: 2.4, d: ST.dmg * .8 * has('dira'), k: 0 }); SND.play('door') }
  if (has('boure') && P.b % 5 === 0) { for (const e of [...E]) if (!e.dead && e.spawn <= 0) { bolt(e.x + rnd(-20, 20), -WALLH, e.x, e.y - 8, '#a6daff'); hurt(e, ST.dmg * 1.8 * has('boure'), { src: 'boure' }) } SND.play('spark'); SND.play('boom'); G.flash2 = .12; shake(4) }
}
const near = (x, y, r) => E.filter(e => !e.dead && e.spawn <= 0 && e.al > .5 && hypot(e.x - x, e.y - y) < r).sort((a, b) => hypot(a.x - x, a.y - y) - hypot(b.x - x, b.y - y));
const HEAT = b => ['#ffffff', '#fff3a0', '#ffcb3f', '#ff9a2f', '#ff6a3a', '#ff4b5a', '#ff5fa8', '#e07aff', '#9ad8ff'][min(8, b)];
function onHit(e, coef, x, y) { // proky, spouští je náraz i část střel
  if (has('jiskra') && luck(.35 * coef)) { let from = { x, y: y - 6 }; const seen = new Set([e]); SND.play('spark'); for (let i = 0; i < 2 + has('jiskra'); i++) { const t = near(from.x, from.y, 85).find(q => !seen.has(q)) || (i === 0 && !e.dead ? e : null); if (!t) break; seen.add(t); bolt(from.x, from.y, t.x, t.y - 6, '#fff3a0'); hurt(t, ST.dmg * .9, { src: 'jiskra' }); from = { x: t.x, y: t.y - 6 } } }
  if (has('petarda') && luck(.25 * coef)) { const a = random() * TAU; PR.push({ k: 'rocket', x, y: y - 4, vx: cos(a) * 90, vy: sin(a) * 90, r: 4, d: ST.dmg * 3 * has('petarda'), t: 3, src: 'petarda', c: .5 }) }
  if (has('olej')) { e.burn = { t: 3, d: ST.dmg * .7 * has('olej') } }
}
function ramE(e) {
  const dx = P.x - e.x, dy = P.y - e.y, d = hypot(dx, dy) || 1, nx = dx / d, ny = dy / d; e.hc = .16; const s = speed(P), ux = P.vx / s, uy = P.vy / s;
  const refl = k => { const q = P.vx * nx + P.vy * ny; if (q < 0) { P.vx = (P.vx - 2 * q * nx) * k; P.vy = (P.vy - 2 * q * ny) * k; P.d = dirIdx(P.vx, P.vy) } P.x = e.x + nx * (e.r + P.r + .5); P.y = e.y + ny * (e.r + P.r + .5); P.x = clamp(P.x, P.r, AW - P.r); P.y = clamp(P.y, P.r, AH - P.r) };
  if (e.t === 'knight' && e.frz <= 0 && e.stun <= 0 && e.fx * nx + e.fy * ny > .35) { refl(.98); P.b++; R.bnc++; knock(e, -nx, -ny, 80); SND.play('block'); puff(P.x - nx * 8, P.y - ny * 8, 8, ['#ffcb3f', '#ffffff'], 110, .25); num(e.x, e.y - 26, 'BLOK', '#9ea9bf'); hint('knight'); return }
  if (e.t === 'bomb') { if (!e.kick) { e.kick = .75; e.f = 1; e.vx = ux * 290; e.vy = uy * 290; e.stun = 0; e.hc = 9; SND.play('hit', P.b); G.stop = .03; if (P.ch < ST.ch) P.ch++ } return }
  const m = mult(), dm = ST.dmg * m, b = P.b; const dead = hurt(e, dm, { ram: 1, src: 'ram' });
  G.stop = max(G.stop, min(.075, .022 + .007 * b)); shake(1.5 + b * .5); SND.play('hit', b); puff(e.x + nx * e.r, e.y + ny * e.r, 5 + b, [HEAT(b), '#ffffff'], 120, .3); ring(e.x + nx * e.r, e.y + ny * e.r - 6, 9 + b * 2, HEAT(b), .18, 2);
  if (P.frz1 && has('led') && !e.dead) { P.frz1 = false; e.frz = (1 + .4 * has('led')) * (e.boss ? .35 : 1); SND.play('freeze') }
  if (has('vlna') && b >= 2) { ring(e.x, e.y, 34, '#5dd6d8', .3, 3); for (const q of near(e.x, e.y, 34)) if (q !== e) { knock(q, q.x - e.x, q.y - e.y, 110); hurt(q, ST.dmg * has('vlna') * m * .7, { src: 'vlna' }) } }
  knock(e, -nx, -ny, 170); onHit(e, 1, P.x, P.y);
  if (!dead && R.hero !== 'arma') refl(.95); else { const v = min(ST.spd, s * 1.06) / s; P.vx *= v; P.vy *= v }
}
function stepP(dt) {
  P.lt += dt; P.inv = max(0, P.inv - dt); if (!P.inv) P.bl = 0; P.hurt = max(0, P.hurt - dt); P.sq = max(0, P.sq - dt); P.nope = max(0, (P.nope || 0) - dt); if (P.dead) { P.fly = false; return }
  if (P.ch < ST.ch) { P.rt += dt / ST.rech; if (P.rt >= 1) { P.rt = 0; P.ch++ } } else P.rt = 0;
  if (P.fly) {
    move(P, dt, false, onBounce, () => {
      if (G.phase === 'doors' && P.y < P.r + 2) { for (const d of DOORSX) if (abs(P.x - d.x) < 15) { enterDoor(d); return true } }
      if (!ram()) return false; for (const e of E) if (!e.dead && e.spawn <= 0 && e.hc <= 0 && e.z < 12 && e.al > .5 && hypot(e.x - P.x, e.y - P.y) < e.r + P.r) { ramE(e); break } return !P.fly
    });
    const s = speed(P), f = exp(-ST.fric * dt * (s < 90 ? 5 : 1)); P.vx *= f; P.vy *= f; P.roll += s * dt / 22; if (s < 16) { P.fly = false; P.vx = P.vy = 0; P.b = 0; P.fk = 0 }
    if (!G.fast && s > 150 && random() < dt * 60 * .6) PT.push({ x: P.x, y: P.y, z: 7, vx: 0, vy: 0, vz: 0, t: .22, c: HEAT(P.b), s: P.b > 2 ? 3 : 2 });
  }
  for (const q of P.echo) { q.t -= dt; if (q.t <= 0) PR.push({ k: 'echo', x: q.x, y: q.y, vx: q.dx * ST.spd, vy: q.dy * ST.spd, r: P.r, d: ST.dmg * .8 * has('dvojnik'), t: 1.1, src: 'dvojnik', c: .5, bn: 1, hs: {}, roll: 0 }) } P.echo = P.echo.filter(q => q.t > 0);
  const n = has('orbit') && 1 + has('orbit'); if (n) { P.orb += dt * 3.4; for (let i = 0; i < n; i++) { const a = P.orb + i / n * TAU, x = P.x + cos(a) * 25, y = P.y + sin(a) * 25; for (const e of E) if (!e.dead && e.spawn <= 0 && !(e.oc > 0) && hypot(e.x - x, e.y - y) < e.r + 5) { e.oc = .35; hurt(e, ST.dmg * .6, { src: 'orbit' }) } B = B.filter(b => { if (hypot(b.x - x, b.y - y) < 7) { puff(b.x, b.y, 3, '#c3ee7c', 50, .2); return false } return true }) } }
}

// ---------- nepřátelé ----------
const toP = e => { const dx = P.x - e.x, dy = P.y - e.y, d = hypot(dx, dy) || 1; return [dx / d, dy / d, d] };
function turn(e, x, y, k, dt) { const a = atan2(e.fy, e.fx), b = atan2(y, x); let d = (b - a + PI * 3) % TAU - PI; d = clamp(d, -k * dt, k * dt); e.fx = cos(a + d); e.fy = sin(a + d) }
const AI = {
  slime(e, dt) { const [x, y] = toP(e); if (e.st === 'idle') { e.f = 0; e.vx = e.vy = 0; if (e.tm < .25) e.f = 1; if (e.tm <= 0) { e.st = 'hop'; e.tm = .42; e.fx = x; e.fy = y; const a = atan2(y, x) + rnd(-.35, .35), v = e.t === 'slime2' ? 100 : 84; e.vx = cos(a) * v; e.vy = sin(a) * v } } else { e.f = 2; e.hop = sin((1 - e.tm / .42) * PI) * 7; if (e.tm <= 0) { e.st = 'idle'; e.hop = 0; e.tm = rnd(.6, 1.1) } } },
  mush(e, dt) { const [x, y] = toP(e); e.vx = e.vy = 0; turn(e, x, y, 4, dt); if (e.st === 'idle') { e.f = 0; if (e.tm <= 0) { e.st = 'w'; e.tm = .55 } } else { e.f = 1; if (e.tm <= 0) { const n = 6 + min(4, 2 * wi()), o = random(); for (let i = 0; i < n; i++)shoot(e.x, e.y - 3, (i + o) / n * TAU, 50, e.dmg, 'spore'); SND.play('shoot'); e.st = 'idle'; e.tm = rnd(1.9, 2.7) } } },
  bomb(e, dt) { const [x, y, d] = toP(e); if (e.kick) { e.kick -= dt; e.kx = e.ky = 0; const hitE = E.find(q => q !== e && !q.dead && q.spawn <= 0 && hypot(q.x - e.x, q.y - e.y) < q.r + e.r); if (e.kick <= 0 || hitE || e.wall) { e.dead = true; R.kills++; explode(e.x, e.y, 36, 45 * hpS() + ST.dmg, 'bomb') } return } if (e.st === 'fuse') { e.vx = e.vy = 0; e.f = floor(e.tm * 12) % 2; if (e.tm <= 0) { e.dead = true; explode(e.x, e.y, 34, 30 * hpS(), 'bomb', e.dmg) } return } turn(e, x, y, 6, dt); e.vx = e.fx * 52; e.vy = e.fy * 52; e.f = 0; e.hop = abs(sin(G.time * 11 + e.id * 9)) * 2; if (d < 27) { e.st = 'fuse'; e.tm = .7; Z.push({ x: e.x, y: e.y, r: 34, t: .7, T: .7, own: e }); SND.play('warn') } },
  archer(e, dt) { const [x, y, d] = toP(e); if (e.st === 'idle') { e.f = 0; turn(e, x, y, 5, dt); const k = d < 70 ? -34 : d > 130 ? 28 : 0, sd = e.id > .5 ? 18 : -18; e.vx = x * k - y * sd; e.vy = y * k + x * sd; if (e.tm <= 0) { e.st = 'aim'; e.tm = .8 } } else { e.f = 1; e.vx = e.vy = 0; if (e.tm > .22) turn(e, x, y, 3.2, dt); if (e.tm <= 0) { const a = atan2(e.fy, e.fx); shoot(e.x + e.fx * 8, e.y + e.fy * 8, a, 215, e.dmg, 'arrow'); if (e.el || wi() === 2) for (const q of [-.22, .22]) shoot(e.x, e.y, a + q, 190, e.dmg, 'arrow'); SND.play('arrow'); e.st = 'idle'; e.tm = rnd(1.3, 2.1) } } },
  knight(e, dt) { const [x, y, d] = toP(e); if (e.st === 'idle') { turn(e, x, y, 1.9, dt); e.vx = e.fx * 24; e.vy = e.fy * 24; e.f = floor(G.time * 4 + e.id * 5) % 2; if (e.tm <= 0 && d < 75) { e.st = 'w'; e.tm = .5; SND.play('warn') } } else if (e.st === 'w') { e.vx = -e.fx * 14; e.vy = -e.fy * 14; if (e.tm <= 0) { e.st = 'go'; e.tm = .38 } } else { e.vx = e.fx * 185; e.vy = e.fy * 185; if (e.tm <= 0) { e.st = 'idle'; e.tm = rnd(1.6, 2.6) } } },
  ghost(e, dt) { const [x, y] = toP(e); turn(e, x, y, 6, dt); e.hop = 3 + sin(G.time * 4 + e.id * 9) * 2; if (e.st === 'idle') { e.vx = -y * 16; e.vy = x * 16; e.f = 0; if (e.tm <= 0) { e.st = 'out'; e.tm = .3 } } else if (e.st === 'out') { e.al = max(.05, e.tm / .3); if (e.tm <= 0) { [e.x, e.y] = freeSpot(e.r, 55); e.st = 'in'; e.tm = .4 } } else if (e.st === 'in') { e.al = 1 - max(0, e.tm / .4) * .9; e.f = 1; if (e.tm <= 0) { e.al = 1; e.st = 'sh'; e.tm = .3 } } else { e.f = 1; if (e.tm <= 0) { const a = atan2(P.y - e.y, P.x - e.x); for (const q of [-.3, 0, .3]) shoot(e.x, e.y - 3, a + q, 88, e.dmg, 'orb'); SND.play('shoot'); e.st = 'idle'; e.tm = rnd(1.7, 2.6) } } },
  shaman(e, dt) { const [x, y, d] = toP(e); turn(e, x, y, 5, dt); const k = d < 95 ? -30 : 0; e.vx = x * k - y * 12; e.vy = y * k + x * 12; if (e.st === 'idle') { e.f = 0; if (e.tm <= 0) { e.st = 'c'; e.tm = .6 } } else { e.f = 1; e.vx = e.vy = 0; if (e.tm <= 0) { let n = 0; for (const q of E) if (q !== e && !q.dead && q.spawn <= 0 && !q.sh && q.t !== 'bomb' && n < 2) { q.sh = 1; n++; bolt(e.x + 6, e.y - 20, q.x, q.y - 8, '#ff7af0') } if (!n) shoot(e.x, e.y - 6, atan2(y, x), 60, e.dmg, 'orb', { hom: 1.1, t: 4 }); SND.play('shoot'); hint('shaman'); e.st = 'idle'; e.tm = rnd(2.6, 3.6) } } },
  golem(e, dt) { const [x, y, d] = toP(e); if (e.st === 'idle') { e.f = 0; turn(e, x, y, 1.6, dt); e.vx = e.fx * 17; e.vy = e.fy * 17; if (e.tm <= 0 && d < 62) { e.st = 'w'; e.tm = .85; Z.push({ x: e.x, y: e.y, r: 50, t: .85, T: .85, own: e, slam: 1 }); SND.play('warn'); hint('golem') } } else { e.vx = e.vy = 0; e.f = e.tm > .1 ? 1 : 0; if (e.tm <= 0) { slam(e.x, e.y, 50, e.dmg); e.st = 'idle'; e.tm = rnd(1.4, 2.2) } } },
  queen(e, dt) {
    const [x, y] = toP(e), mad = e.hp < e.mhp * .5, C = ['hop', 'hop', 'hop', 'spit', 'hop', 'hop', 'big'], q = R.crown >= 6 ? .8 : 1; e.vx = e.vy = 0;
    if (e.st === 'idle') { turn(e, x, y, 5, dt); e.f = 0; if (e.tm <= 0) { e.st = C[e.ph++ % C.length]; e.tm = .4; e.go = 0; e.f = 1; if (e.st === 'spit') e.tm = .7 } }
    else if (e.st === 'spit') { e.f = floor(e.tm * 14) % 2; if (e.tm <= 0) { const n = E.length < 7 ? (mad ? 4 : 3) : 0; for (let i = 0; i < n; i++) { const a = i / n * TAU + .5; addFoe('slime', clamp(e.x + cos(a) * 36, 10, AW - 10), clamp(e.y + sin(a) * 30, 10, AH - 10), { spawn: .5 }) } for (let i = 0; i < 8; i++)shoot(e.x, e.y, i / 8 * TAU, 54, e.dmg * .6, 'spore'); SND.play('shoot'); e.st = 'idle'; e.tm = .8 * q } }
    else if (!e.go) { if (e.tm <= 0) { const big = e.st === 'big'; e.go = 1; e.T = e.tm = big ? 1.5 : .62; e.x0 = e.x; e.y0 = e.y; e.x1 = clamp(P.x, e.r, AW - e.r); e.y1 = clamp(P.y, e.r, AH - e.r); Z.push({ x: e.x1, y: e.y1, r: big ? 58 : 34, t: e.T, T: e.T, own: e, track: big }); SND.play('launch') } }
    else {
      const k = 1 - max(0, e.tm) / e.T, big = e.st === 'big'; e.f = 2; if (big && k < .7) { e.x1 = clamp(P.x, e.r, AW - e.r); e.y1 = clamp(P.y, e.r, AH - e.r) } e.x = e.x0 + (e.x1 - e.x0) * min(1, k * (big ? 1.3 : 1)); e.y = e.y0 + (e.y1 - e.y0) * min(1, k * (big ? 1.3 : 1)); e.z = sin(k * PI) * (big ? 170 : 46);
      if (e.tm <= 0) { e.z = 0; e.f = 1; slam(e.x, e.y, big ? 58 : 34, e.dmg, 1); const n = big ? 14 : mad ? 9 : 6, o = random(); for (let i = 0; i < n; i++)shoot(e.x, e.y, (i + o) / n * TAU, big ? 66 : 54, e.dmg * .6, 'spore'); e.st = 'idle'; e.tm = (big ? 1.7 : mad ? .5 : .75) * q }
    }
  },
  lich(e, dt) {
    const [x, y, d] = toP(e), mad = e.hp < e.mhp * .5, C = ['spiral', 'tele', 'fan', 'pil', 'tele', 'sum', 'fan', 'tele'], q = R.crown >= 6 ? .8 : 1; turn(e, x, y, 5, dt); e.hop = 3 + sin(G.time * 3) * 2; e.vx = -y * 14; e.vy = x * 14;
    if (e.st === 'idle') { e.f = 0; if (e.tm <= 0) { e.st = C[e.ph++ % C.length]; e.tm = { spiral: mad ? 2.6 : 2, tele: .35, fan: 1.5, pil: 2, sum: .7 }[e.st]; e.k = 0; e.a = random() * TAU } }
    else if (e.st === 'spiral') { e.f = 1; e.vx = e.vy = 0; e.k -= dt; if (e.k <= 0) { e.k = .13; e.a += .37; for (let i = 0; i < (mad ? 3 : 2); i++)shoot(e.x, e.y - 8, e.a + i * TAU / (mad ? 3 : 2), 60, e.dmg, 'bone'); SND.play('shoot') } if (e.tm <= 0) { e.st = 'idle'; e.tm = 1.3 * q } }
    else if (e.st === 'tele') { e.al = max(.05, e.tm / .35); if (e.tm <= 0) { [e.x, e.y] = freeSpot(e.r, 70); e.st = 'app'; e.tm = .35; ring(e.x, e.y, 24, '#a8ff5c', .35, 2) } }
    else if (e.st === 'app') { e.al = 1 - max(0, e.tm / .35); if (e.tm <= 0) { e.al = 1; e.st = 'idle'; e.tm = .55 * q } }
    else if (e.st === 'fan') { e.f = e.tm % .5 > .25 ? 1 : 0; e.k -= dt; if (e.k <= 0) { e.k = .5; const a = atan2(y, x), n = mad ? 3 : 2; for (let i = -n; i <= n; i++)shoot(e.x, e.y - 6, a + i * .24, 96, e.dmg, 'bone'); SND.play('shoot') } if (e.tm <= 0) { e.st = 'idle'; e.tm = 1.2 * q } }
    else if (e.st === 'pil') { e.f = 1; e.k -= dt; if (e.k <= 0) { e.k = mad ? .24 : .33; const lead = P.fly ? .25 : 0; Z.push({ x: clamp(P.x + P.vx * lead, 10, AW - 10), y: clamp(P.y + P.vy * lead, 10, AH - 10), r: 18, t: .8, T: .8, d: e.dmg, w: e.t, fire: '#a8ff5c' }) } if (e.tm <= 0) { e.st = 'idle'; e.tm = 1.2 * q } }
    else if (e.st === 'sum') { e.f = 1; if (e.tm <= 0) { if (E.length < 5) for (const t of (mad ? ['archer', 'ghost', 'bomb'] : ['archer', 'bomb'])) { const [a, b] = freeSpot(8); addFoe(t, a, b, { hpk: .7 }) } e.st = 'idle'; e.tm = 1 * q } }
  },
  red(e, dt) {
    const [x, y] = toP(e), mad = e.hp < e.mhp * .5, C = mad ? ['aim', 'aim', 'crown', 'aim', 'rain', 'aim', 'call'] : ['aim', 'crown', 'aim', 'rain', 'aim', 'call'], q = R.crown >= 6 ? .8 : 1;
    if (e.st === 'idle') { turn(e, x, y, 6, dt); e.vx = x * 20; e.vy = y * 20; e.f = floor(G.time * 5) % 2; if (e.tm <= 0) { e.st = C[e.ph++ % C.length]; e.tm = { aim: mad ? .7 : .9, crown: .7, rain: 1.9, call: .6 }[e.st]; e.k = 0; e.vx = e.vy = 0; if (e.st === 'aim') { let best = null; for (let i = 0; i < 30; i++) { const a = i / 30 * TAU, p = path(e.x, e.y, cos(a), sin(a), e.r, 3, 480).pts; let m = 1e9; for (const u of p) if (u[2] > 0 || i % 5 === 0) m = min(m, hypot(u[0] - P.x, u[1] - P.y)); if (!best || m < best.m) best = { m, a } } e.a = best.m < 26 ? best.a : atan2(y, x); e.fx = cos(e.a); e.fy = sin(e.a); e.path = path(e.x, e.y, e.fx, e.fy, e.r, 3, 520).pts; SND.play('warn') } } }
    else if (e.st === 'aim') { e.f = 2; e.vx = e.vy = 0; if (e.tm <= 0) { e.st = 'dash'; e.tm = 1.55; e.vx = e.fx * 390; e.vy = e.fy * 390; e.path = null; e.nb = 0; SND.play('launch') } }
    else if (e.st === 'dash') { e.roll = (e.roll || 0) + speed(e) * dt / 30; const f = exp(-.55 * dt); e.vx *= f; e.vy *= f; e.fx = e.vx; e.fy = e.vy; const s = speed(e) || 1; e.fx /= s; e.fy /= s; if (e.tm <= 0) { e.vx = e.vy = 0; const again = mad && !e.dbl; e.dbl = again; e.st = again ? 'idle' : 'dizzy'; e.tm = again ? .1 : (mad ? 1.6 : 2) * q; if (again) e.ph-- } }
    else if (e.st === 'dizzy') { e.vx = e.vy = 0; e.f = 0; if (e.tm <= 0) { e.st = 'idle'; e.tm = .45 } }
    else if (e.st === 'crown') { e.f = 2; e.vx = e.vy = 0; if (e.tm <= 0) { const n = mad ? 22 : 16, gap = random() * TAU; for (let i = 0; i < n; i++) { const a = i / n * TAU; if (abs(((a - gap + PI * 3) % TAU) - PI) > .38) shoot(e.x, e.y - 6, a, 82, e.dmg * .8, 'crown') } SND.play('shoot'); e.st = 'idle'; e.tm = .8 * q } }
    else if (e.st === 'rain') { e.f = 2; e.vx = e.vy = 0; e.k -= dt; if (e.k <= 0) { e.k = .24; const w = random() < .5; Z.push({ x: w ? P.x : rnd(14, AW - 14), y: w ? P.y : rnd(14, AH - 14), r: 20, t: .85, T: .85, d: e.dmg, w: e.t, fire: '#ff8a1f' }) } if (e.tm <= 0) { e.st = 'idle'; e.tm = .8 * q } }
    else if (e.st === 'call') { e.f = 2; e.vx = e.vy = 0; if (e.tm <= 0) { if (E.length < 4) for (const t of (mad ? ['knight', 'shaman'] : ['knight', 'bomb'])) { const [a, b] = freeSpot(8); addFoe(t, a, b, { hpk: .6 }) } e.st = 'idle'; e.tm = .6 * q } }
  },
};
AI.slime2 = AI.slime;
function slam(x, y, r, d, all) { ring(x, y, r, '#fffbe8', .35, 3); ring(x, y, r * .7, '#c7b8a8', .3, 2); puff(x, y, 18, ['#c7b8a8', '#8d89a2'], 130, .5, { z: 1 }); shake(6); SND.play('boom'); if (hypot(P.x - x, P.y - y) < r + P.r * .4 && (all ? !ram() || hypot(P.x - x, P.y - y) < r * .5 : !ram())) hurtP(d, CUR) }
function stepE(dt) {
  for (const e of E) {
    if (e.dead) continue; e.hit = max(0, e.hit - dt); e.hc -= dt; e.oc = (e.oc || 0) - dt; if (e.spawn > 0) { e.spawn -= dt; if (e.spawn <= 0) puff(e.x, e.y, 8, ['#ffffff', FOES[e.t].col], 70, .3); continue }
    if (e.burn) { e.burn.t -= dt; e.burn.k = (e.burn.k || 0) - dt; if (e.burn.k <= 0) { e.burn.k = .3; puff(e.x, e.y, 2, ['#ff8a1f', '#ffc53d'], 24, .4, { z: 10 }); if (hurt(e, e.burn.d * .3, { src: 'olej', nocrit: 1 })) continue } if (e.burn.t <= 0) e.burn = null }
    const kd = exp(-7 * dt), ks = hypot(e.kx, e.ky); e.wall = false;
    if (e.frz > 0) { e.frz -= dt; e.vx = e.vy = 0 } else if (e.stun > 0) { e.stun -= dt; e.vx = e.vy = 0 } else if (!P.dead) { e.tm -= dt; CUR = e.t; AI[e.t](e, dt); if (e.dead) continue }
    const o = { x: e.x, y: e.y, vx: e.vx + e.kx, vy: e.vy + e.ky, r: e.r };
    if (e.t === 'red' && e.st === 'dash') { o.vx = e.vx; o.vy = e.vy; move(o, dt, false, () => { e.nb++; shake(3); SND.play('bounce', e.nb); const a = atan2(P.y - o.y, P.x - o.x); for (const q of [-.35, 0, .35]) shoot(o.x, o.y, a + q, 78, e.dmg * .7, 'crown') }); e.vx = o.vx; e.vy = o.vy; e.x = o.x; e.y = o.y }
    else if (e.z < 1 && !(e.boss && e.st === 'tele')) { move(o, dt, true, (k, nx, ny) => { e.wall = true; if (e.t === 'knight' && e.st === 'go') { e.st = 'idle'; e.stun = .9; e.tm = 1.5; shake(2); SND.play('block') } if (has('kladivo') && ks > 70 && !(e.wc > G.time)) { e.wc = G.time + .5; e.stun = .5; e.hit = .1; shake(3); hurt(e, ST.dmg * 2 * has('kladivo'), { src: 'kladivo' }) } }); e.x = o.x; e.y = o.y }
    e.kx *= kd; e.ky *= kd;
    const d = hypot(e.x - P.x, e.y - P.y); if (!e.dead && !P.dead && e.z < 10 && e.al > .5 && e.frz <= 0 && e.t !== 'bomb' && d < e.r + P.r - 1) { const dash = e.t === 'red' && e.st === 'dash'; if (!ram() || dash) { if (e.hc <= 0 && e.st !== 'dizzy' && hurtP(e.dmg, e.t)) { const k = 150 / (d || 1); P.vx = (P.x - e.x) * k; P.vy = (P.y - e.y) * k; P.fly = true; P.b = 0 } } }
  }
  for (let i = 0; i < E.length; i++)for (let j = i + 1; j < E.length; j++) { const a = E[i], b = E[j]; if (a.dead || b.dead || a.spawn > 0 || b.spawn > 0 || a.z > 5 || b.z > 5) continue; const dx = b.x - a.x, dy = b.y - a.y, d = hypot(dx, dy) || 1, o = a.r + b.r - d; if (o > 0) { const t = a.m + b.m, k = o * .5; a.x -= dx / d * k * b.m / t; a.y -= dy / d * k * b.m / t; b.x += dx / d * k * a.m / t; b.y += dy / d * k * a.m / t } }
  E = E.filter(e => !e.dead);
}
function stepShots(dt) {
  const mir = has('zrcadlo') && P.fly && P.lt < .35 + .15 * has('zrcadlo');
  B = B.filter(b => {
    b.t -= dt; if (b.hom) { const a = atan2(b.vy, b.vx), g = atan2(P.y - b.y, P.x - b.x); let d = (g - a + PI * 3) % TAU - PI; d = clamp(d, -b.hom * dt, b.hom * dt); const v = speed(b); b.vx = cos(a + d) * v; b.vy = sin(a + d) * v } b.x += b.vx * dt; b.y += b.vy * dt; if (b.t <= 0 || b.x < 1 || b.y < -3 || b.x > AW - 1 || b.y > AH - 1) return false;
    for (const q of OB) if (q.k !== 'bumper' && (q.r ? hypot(b.x - q.x, b.y - q.y) < q.r : abs(b.x - q.x) < q.hw && abs(b.y - q.y) < q.hh)) { puff(b.x, b.y, 2, '#c7b8a8', 40, .2); return false }
    const d = hypot(b.x - P.x, b.y - P.y); if (mir && d < P.r + 9) { const t = near(b.x, b.y, 300)[0], a = t ? atan2(t.y - b.y, t.x - b.x) : atan2(-b.vy, -b.vx); PR.push({ k: 'refl', x: b.x, y: b.y, vx: cos(a) * 260, vy: sin(a) * 260, r: 4, d: ST.dmg * 1.5 * has('zrcadlo'), t: 1.6, src: 'zrcadlo', c: .4 }); SND.play('block'); return false }
    if (P.fly && P.b >= SMASH && d < P.r + 5) { puff(b.x, b.y, 4, [HEAT(P.b), '#ffffff'], 70, .25); SND.play('nail'); return false }
    if (d < P.r * .5 + b.r && !P.dead) { if (hurtP(b.d, b.w)) return false } return true
  });
  PR = PR.filter(q => {
    q.t -= dt; if (q.t <= 0) return false;
    if (q.k === 'rocket') { const t = near(q.x, q.y, 400)[0]; if (t) { const a = atan2(t.y - q.y, t.x - q.x), v = min(330, speed(q) + 420 * dt), c = atan2(q.vy, q.vx); let d = (a - c + PI * 3) % TAU - PI; d = clamp(d, -9 * dt, 9 * dt); q.vx = cos(c + d) * v; q.vy = sin(c + d) * v } if (random() < .5) puff(q.x, q.y, 1, ['#ffc53d', '#8475a6'], 12, .3) }
    if (q.bn) { move(q, dt, false, k => { if (q.k === 'mini') SND.play('nail') }); q.roll = (q.roll || 0) + speed(q) * dt / (q.k === 'mini' ? 12 : 22); if (q.k === 'echo') { const f = exp(-ST.fric * dt); q.vx *= f; q.vy *= f } } else { q.x += q.vx * dt; q.y += q.vy * dt; if (q.x < 0 || q.y < 0 || q.x > AW || q.y > AH) return false }
    for (const e of E) if (!e.dead && e.spawn <= 0 && e.z < 12 && e.al > .5 && hypot(e.x - q.x, e.y - q.y) < e.r + q.r + 1) { if (q.hs) { if (q.hs[e.id] > G.time) continue; q.hs[e.id] = G.time + .45 } knock(e, q.vx, q.vy, 40); hurt(e, q.d, { src: q.src }); if (q.k === 'rocket') { explode(q.x, q.y, 12, 0) } onHit(e, q.c, q.x, q.y); if (q.k === 'mini') { const dx = q.x - e.x, dy = q.y - e.y, d = hypot(dx, dy) || 1, v = speed(q); q.vx = dx / d * v; q.vy = dy / d * v } if (!q.hs) return false } return true
  });
  Z = Z.filter(z => { z.t -= dt; if (z.own && z.own.dead) return false; if (z.track) { z.x = z.own.x1; z.y = z.own.y1 } if (z.t <= 0) { if (z.d) { ring(z.x, z.y, z.r, z.fire, .3, 3); puff(z.x, z.y, 10, [z.fire, '#ffffff'], 60, .5, { up: 2 }); SND.play('shoot'); shake(1.5); if (hypot(P.x - z.x, P.y - z.y) < z.r + P.r * .3) hurtP(z.d, z.w) } return false } return true });
  HOLES = HOLES.filter(h => { h.t -= dt; h.k -= dt; for (const e of E) if (!e.dead && e.spawn <= 0) { const dx = h.x - e.x, dy = h.y - e.y, d = hypot(dx, dy) || 1; if (d < 95 && !e.boss) { const f = min(d, 95 * dt * 2 / max(1, e.m * .6)); e.x += dx / d * f; e.y += dy / d * f } if (d < 34 + e.r && h.k <= 0) hurt(e, h.d * .25, { src: 'dira' }) } if (h.k <= 0) h.k = .25; return h.t > 0 });
}

// ---------- průběh místnosti ----------
function stepRoom(dt) {
  G.phT -= dt;
  if (G.phase === 'fight') {
    if (E.length === 0 && G.phT <= 0) {
      if (G.wave < G.waves.length) { nextWave(); G.phT = .5 }
      else if (G.demo) { G.waves = [pick([['slime', 'slime', 'mush'], ['knight', 'slime'], ['archer', 'mush', 'slime'], ['slime2', 'bomb', 'slime'], ['golem'], ['ghost', 'slime']])]; G.wave = 0 }
      else { G.phase = 'clear'; G.phT = isBoss() ? 1.5 : .75; if (!isBoss()) G.slow = .35; for (const b of B) puff(b.x, b.y, 2, '#ffffff', 40, .3); B = []; Z = []; heal(ST.maxhp * .1, 1); SND.play('clear'); SND.heat = 0; UI.boss(null) }
    }
  } else if (G.phase === 'clear' && G.phT <= 0) reward();
  else if (G.phase === 'dead' && G.phT <= 0 && G.st === 'play') { G.phase = 'over'; endRun(false) }
}
const unlocked = k => !ITEMS[k].un || S.un[ITEMS[k].un] || (R && R.daily);
function offer(kind) {
  const rs = seeded(R.seed * 17 + R.room * 6007 + R.re * 101), out = []; if (kind === 'dupl') { const o = Object.keys(R.items); while (out.length < 3 && o.length) out.push(o.splice(floor(rs() * o.length), 1)[0]); if (out.length) return out }
  for (let i = 0; i < 80 && out.length < 3; i++) { const x = rs(), r = kind === 'boss' ? 2 : kind === 'elite' ? (x < .26 ? 2 : 1) : x < .06 ? 2 : x < .36 ? 1 : 0; const o = Object.keys(ITEMS).filter(k => ITEMS[k].r === r && unlocked(k) && !out.includes(k)); if (o.length) out.push(pick(o, rs)) } return out;
}
function reward() {
  R.hp = P.hp; const last = R.room % 15 === 14; let k = isBoss() ? 'boss' : R.door; if (k === 'dupl' && !Object.keys(R.items).length) k = 'item';
  if (isBoss()) heal(ST.maxhp * .5);
  if (last && !R.won) { R.won = true; endRun(true); return }
  if (k === 'heal') { heal(ST.maxhp * .4); openDoors(); return }
  G.phase = 'reward'; UI.reward(k, offer(k));
}
function take(k) { R.items[k] = (R.items[k] || 0) + 1; if (!G.fast) S.found[k] = 1; calc(); if (k === 'bambus') heal(20); SND.play(ITEMS[k].r ? 'rare' : 'pick'); if (Object.values(R.items).reduce((a, b) => a + b, 0) >= 12) feat('hoard'); UI.items(); openDoors() }
function openDoors() {
  G.phase = 'doors'; P.ch = ST.ch; G.st = 'play'; UI.play(); const rs = seeded(R.seed * 13 + R.room * 4001 + 5), nx = R.room + 1;
  if (nx % 5 === 4) DOORSX = [{ x: AW / 2, k: 'boss' }]; else { const o = [['item', 3], ['elite', 2], ['heal', 1.7], ['dupl', Object.keys(R.items).length > 1 ? 1.4 : 0]], a = []; while (a.length < 2) { let t = rs() * o.reduce((s, q) => s + q[1], 0); for (const q of o) if ((t -= q[1]) <= 0) { a.push(q[0]); q[1] = 0; break } } DOORSX = a.map((k, i) => ({ x: AW * (i ? .72 : .28), k })) }
  SND.play('door'); UI.doors(); hint('door');
}
function enterDoor(d) { if (G.phase !== 'doors') return; G.phase = 'go'; P.fly = false; P.vx = P.vy = 0; R.hp = P.hp; const go = () => { R.room++; R.door = d.k; startRoom() }; if (G.fast) go(); else { SND.play('door'); UI.wipe(go) } }
function endRun(win) {
  if (win) { S.wins++; S.run = null; if (R.crown >= 1) feat('crown'); if (R.crown >= S.maxCrown && S.maxCrown < 8) { S.maxCrown = R.crown + 1; G.newCrown = S.maxCrown } else G.newCrown = 0 } else { S.run = null; R0 = null }
  S.best = max(S.best, R.room + 1); if (R.daily) { const o = S.daily[R.daily], n = R.room + 1; if (!o || n > o.r || (n === o.r && R.t < o.t)) S.daily[R.daily] = { r: n, t: round(R.t) } } save(); UI.end(win);
}
function feat(k) { if (G.demo || G.fast || S.un[k]) return; S.un[k] = 1; save(); const it = Object.keys(ITEMS).find(i => ITEMS[i].un === k), h = Object.keys(HEROES).find(i => HEROES[i].un === k); UI.toast(FEATS[k].n + (it ? '. Odemčeno: ' + ITEMS[it].n : h ? '. Odemčeno: ' + HEROES[h].n : ''), it || 'd_boss'); SND.play('rare') }
const HINTS = { knight: 'Štít zepředu neprorazíš. Odraz se od zdi a vezmi ho zezadu.', shaman: 'Šaman dává ostatním bublinu. Vezmi ho první.', golem: 'Otřes tě nezasáhne, když letíš.', door: 'Skoč do dveří. Ikona ukazuje odměnu v další místnosti.' };
function hint(k) { if (G.demo || G.fast || S.seen[k]) return; S.seen[k] = 1; UI.hint(HINTS[k], k === 'door') }

// ---------- hlavní krok ----------
function step(dt) { G.time += dt; stepP(dt); stepE(dt); stepShots(dt); stepRoom(dt); for (const q of OB) q.f = max(0, q.f - dt) }
function fxStep(dt) {
  PT = PT.filter(p => { p.t -= dt; p.x += p.vx * dt; p.y += p.vy * dt; p.vz -= 190 * dt; p.z += p.vz * dt; if (p.z < 0) { p.z = 0; p.vz *= -.4; p.vx *= .6; p.vy *= .6 } return p.t > 0 });
  RG = RG.filter(r => (r.t -= dt) > 0); BO = BO.filter(b => (b.t -= dt) > 0); NM = NM.filter(n => { n.t -= dt; n.y -= 22 * dt * (n.t > .3 ? 1 : .3); return n.t > 0 });
  G.shake = max(0, G.shake - dt * 22); G.flash = max(0, G.flash - dt); G.flash2 = max(0, (G.flash2 || 0) - dt);
}

// ---------- autopilot (ukázka v menu a testy vyvážení) ----------
const BOT = { t: 0, noise: .06, every: .3 };
const danger = (x, y) => { let s = 0; for (const b of B) { const dx = x - b.x, dy = y - b.y, v = speed(b), al = (dx * b.vx + dy * b.vy) / v; if (al > -4 && al < v * .55 && abs(dx * b.vy - dy * b.vx) / v < P.r + 5) s++ } for (const z of Z) if (hypot(z.x - x, z.y - y) < z.r + 4 && z.t < .7) s += 2; for (const e of E) if (e.spawn <= 0 && e.z < 20) { const d = hypot(e.x - x, e.y - y) - e.r - P.r; if (d < (e.st === 'go' || e.st === 'dash' ? 60 : 12)) s++ ; if (e.t === 'archer' && e.st === 'aim' && e.tm < .3 && abs((x - e.x) * e.fy - (y - e.y) * e.fx) < P.r + 4) s++ } return s };
function bot(dt) {
  BOT.t -= dt; if (BOT.t > 0 || P.dead) return; BOT.t = BOT.every * rnd(.7, 1.3);
  if (G.phase === 'doors') { if (speed(P) < 60) { const d = pick(DOORSX), a = atan2(-P.y, d.x - P.x) + rnd(-.25, .25); launch(cos(a), sin(a)) } return }
  const dg = danger(P.x, P.y); if (P.ch < 1 || (P.fly && speed(P) > (P.ch > 1 ? 170 : 110) && !dg) || (P.ch < 2 && !dg && ST.ch > 2 && !B.length && P.rt < .6) || (P.fly && speed(P) > 170 && !B.some(b => hypot(b.x - P.x, b.y - P.y) < 22))) return; if (!E.some(e => e.spawn <= 0)) return;
  let best = null; for (let i = 0; i < 26; i++) { const a = i / 26 * TAU + random() * .2, p = path(P.x, P.y, cos(a), sin(a), P.r, 3, 380); let s = 0; if (p.hit) { const e = p.hit, q = p.pts[p.pts.length - 1], nx = q[0] - e.x, ny = q[1] - e.y, n = hypot(nx, ny) || 1; const bl = e.t === 'knight' && (e.fx * nx + e.fy * ny) / n > .35; s = bl ? .15 : min(1.6, ST.dmg * (1 + p.b * ST.step) / min(e.hp, 60)) + .25 * p.b; if (e.t === 'shaman') s += .3 } const L = p.pts.slice(0, 40); for (const b of B) if (L.some((u, j) => j % 4 === 0 && hypot(u[0] - b.x, u[1] - b.y) < 13)) s -= .25; for (const z of Z) { const q = p.pts[min(p.pts.length - 1, 60)]; if (hypot(q[0] - z.x, q[1] - z.y) < z.r) s -= .4 } { const q = p.pts[min(p.pts.length - 1, 110)]; s -= .25 * min(3, danger(q[0], q[1])) } if (!best || s > best.s) best = { s, a } }
  const a = best.a + rnd(-1, 1) * BOT.noise; launch(cos(a), sin(a));
}
