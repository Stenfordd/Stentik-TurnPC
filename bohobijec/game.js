// BOHOBIJEC – jádro hry: postava, itemy, nepřátelé, mapa. Souřadnice v herních pixelech.
const G = { st: 'boot', fast: false, demo: false, time: 0, stop: 0, shake: 0, flash: 0, flash2: 0, slow: 0, inArena: false, intro: 0 };
let W = null, P = null, R = null, ST = null, NAV = null, GRID = new Map();
let E = [], EB = [], SH = [], Z = [], PZ = [], AL = [], DR = [], PT = [], RG = [], BO = [], NM = [], CO = [];
const CAM = { x: 0, y: 0 }, MV = { x: 0, y: 0 };
const has = k => (R && R.items[k]) || 0;
const luck = p => { if (p <= 0) return false; for (let i = 0; i <= has('ctyrlist'); i++) if (random() < p) return true; return false };
const combo = k => has(COMBOS[k].a) > 0 && has(COMBOS[k].b) > 0;

// ---------- ukládání ----------
const SAVE0 = { v: 1, un: {}, found: {}, gods: {}, combos: {}, hero: 'panda', mode: 1, best: 0, bestT: 0, wins: 0, runs: 0, pt: 0, bm: [0, 0, 0], wm: [0, 0, 0], fall: null, seen: {}, set: { en: 0, card: 1, swap: 0, snd: 1, mus: 1, shake: 1, map: 1 }, run: null };
let S = (() => { try { const j = JSON.parse(localStorage.getItem('bohobijec1')); if (j && j.v) return { ...SAVE0, ...j, set: { ...SAVE0.set, ...j.set } } } catch (e) { } return JSON.parse(JSON.stringify(SAVE0)) })();
let cloud = null, cloudT = 0;
function save() { if (G.fast) return; try { localStorage.setItem('bohobijec1', JSON.stringify(S)) } catch (e) { } if (cloud) { clearTimeout(cloudT); cloudT = setTimeout(() => cloud.set({ json: JSON.stringify(S) }).catch(() => { }), 1500) } }
(async () => { // záloha postupu do soukromého úložiště stránky
  try {
    if (!window.claude || !window.claude.use) return; const [db, user] = await Promise.all([claude.use('db'), claude.use('user')]); if (!db || !user) return;
    const id = await user.id(); if (!id) return; const ref = db.doc('data/users/' + id + '/bohobijec'), s = await ref.get();
    if (s.exists) { const o = JSON.parse(s.data().json); for (const k of ['un', 'found', 'gods', 'combos', 'seen']) S[k] = { ...o[k], ...S[k] }; for (const k of ['best', 'bestT', 'wins', 'runs']) S[k] = max(S[k] || 0, o[k] || 0); if (!S.run && o.run && (!R || G.demo)) S.run = o.run } else if (s.metadata && s.metadata.fromCache) return;
    cloud = ref; save(); if (G.st === 'title') UI.title();
  } catch (e) { }
})();

// ---------- staty ----------
const dm = () => (1 + R.t / 60 * .1 * MODES[R.mode].k) * 1.62 ** R.stage; // koeficient obtížnosti
const elvl = () => 1 + (dm() - 1) / .33;
function calc() {
  const h = HEROES[R.hero], i = has, s = ST = {}, L1 = R.lvl - 1;
  s.maxhp = max(1, round((h.hp * (1 + .28 * L1) + 25 * i('bambus') + min(R.heart, 80 * i('d_heal'))) / 2 ** i('sklo')));
  s.dmg = h.dmg * (1 + .2 * L1) * (1 + .1 * i('naraz')) * 2 ** i('sklo');
  s.as0 = h.as * (1 + .15 * i('energ')); s.spd = h.spd * (1 + .1 * i('boty') + .12 * i('g_kola')); s.rng = h.rng * (1 + .25 * i('dalek'));
  s.crit = .03 + .1 * i('zub') + .05 * i('upir') + .05 * i('metron') + .15 * i('g_oko'); s.cm = 2 + i('gilot') + .3 * i('g_oko');
  s.lc = h.lc + i('pruzina'); s.lrt = 3 * .88 ** i('hodiny'); s.ld = 2.3 * (1 + .25 * i('brousek') + .2 * i('harpuna')); s.ldist = 86 * (1 + .15 * i('harpuna')); s.fg = 1 + .2 * i('chilli');
  s.arm = 100 / (100 + 14 * i('polstar')); s.shield = round(s.maxhp * ((i('stit') ? .1 * i('stit') : 0) + (i('g_perla') ? .25 + .15 * i('g_perla') : 0)));
  if (P) { P.hp = min(P.hp, s.maxhp); P.lc = min(P.lc, s.lc) }
}
const formG = () => P.form > 0 ? P.fg : null, fIs = g => P.form > 0 && P.fg === g;
const pd = () => ST.dmg * (P.form > 0 ? 1.35 : 1) * (1 + .08 * has('srp') * (P.srpT > 0 ? P.srpS : 0)); // síla seku a výpadu
const asNow = () => ST.as0 * (P.form > 0 ? 1.35 : 1) * (1 + (P.zavoj > 0 ? .6 * has('g_zavoj') : 0) + .12 * (P.metT > 0 ? P.metS : 0));
const xpNeed = l => 34 * 1.5 ** (l - 1);

// ---------- run a mapy ----------
const loopN = () => floor(R.stage / 3);
function biomeOf(stage) { const l = floor(stage / 3), r = seeded(R.seed + l * 991), a = Object.keys(BIOMES), o = []; while (a.length) o.push(a.splice(floor(r() * a.length), 1)[0]); if (l) { const pr = seeded(R.seed + (l - 1) * 991), b = Object.keys(BIOMES), q = []; while (b.length) q.push(b.splice(floor(pr() * b.length), 1)[0]); if (q[2] === o[0]) o.reverse() } return o[stage % 3] }
function newRun(hero, mode) { R = { seed: floor(random() * 1e9), hero, mode, stage: 0, t: 0, items: {}, gold: 0, lvl: 1, xp: 0, hp: 1e9, kills: 0, by: {}, mx: 0, heart: 0, gods: [], cmb: {}, angry: null, perf: 0, camps: 0, paid: 0 }; G.demo = false; P = null; S.runs++; startMap() }
function resetLists() { E = []; EB = []; SH = []; Z = []; PZ = []; AL = []; DR = []; PT = []; RG = []; BO = []; NM = []; CO = []; SL = []; G.slow = 0; G.stop = 0; G.boss = null; G.wind = null; FXZ = []; G.act = null }
function spawnP(x, y) { calc(); const hp = P ? P.hp : min(R.hp, ST.maxhp), fu = P ? P.fu : 0; P = { x, y, vx: 0, vy: 0, r: 7, hp, sh: ST.shield, shT: 0, dash: 0, lc: ST.lc, drt: 0, d: 4, fx: 0, fy: 1, atk: 0, n: 0, inv: 1, tm: {}, zavoj: 0, metS: 0, metT: 0, spdT: 0, walk: 0, hurt: 0, spin: 0, roll: 0, bub: has('bublina') ? 1 : 0, bubT: 0, heal: [], hc: 0, clean: true, orb: 0, safe: [x, y], kc: 0, fu, form: 0, fg: null, ooc: 9, act: 9, srpS: 0, srpT: 0, sw: 0 }; for (let i = 0; i < has('mini'); i++)AL.push({ k: 'mini', x: x + 10 * i, y: y + 12, vx: 0, vy: 0, t: 1e9, cd: 0 }); ravens() }
function ravens() { AL = AL.filter(a => a.k !== 'havran'); for (let i = 0; i < 2 * has('g_havrani'); i++)AL.push({ k: 'havran', x: P.x, y: P.y - 20, vx: 0, vy: 0, t: 1e9, cd: i * .3, i }) }
function startMap() {
  resetLists(); G.inArena = false; const b = biomeOf(R.stage); W = makeMap(R.seed + R.stage * 7717, b); SND.world = BIOMES[b].sc; SND.heat = 0; if (P) { P.hp = max(P.hp, 1) } R.t0 = R.t; R.peach = has('g_broskev'); R.cost = dm() ** 1.2;
  spawnP(W.start.x, W.start.y); G.dir = { cr: 10, t: 6, hord: 95 }; NAV = W.nav(P.x, P.y); G.navT = 0; G.time = 0; CAM.x = P.x; CAM.y = P.y; if (R.angry) G.champ = { t: 50, g: R.angry }; else G.champ = null; for (const o of W.objs) if (o.k === 'kotel') { const r = seeded(o.seed), kk = r() < .7 ? 0 : r() < .8 ? 1 : 2; o.item = pick(pool(kk), r) }
  if (!G.demo) { R.hp = P.hp; S.run = JSON.parse(JSON.stringify(R)); S.best = max(S.best, R.stage + 1); S.bm[R.mode] = max(S.bm[R.mode], R.stage + 1); if (typeof graves === 'function') graves(); save(); G.st = 'play'; UI.play(); UI.boss(null); const gs = W.objs.filter(o => o.k === 'oltar').map(o => GODS[o.god].n); UI.banner(BIOMES[b].n, `${L('Mapa', 'Map')} ${R.stage + 1}${loopN() ? L(', smyčka ', ', loop ') + loopN() : ''}`, L('Oltáře: ', 'Altars: ') + gs.join(L(' a ', ' and '))) }
}
function enterArena(god, other) {
  if (!G.demo && !G.fast && R.t - R.t0 < 150) feat('fast');
  R.angry = other; resetLists(); W = makeArena(god, R.seed + R.stage, W.biome); G.inArena = true; spawnP(W.start.x, W.start.y); G.champ = null; NAV = null; CAM.x = W.c; CAM.y = P.y; SND.heat = 2;
  const D = GODS[god], l = elvl(), hp = D.hp * 6.4 * (1 + .55 * (l - 1)) * MODES[R.mode].hp * 1.7 ** R.stage;
  const e = { t: god, boss: 1, x: W.c, y: W.c - 40, vx: 0, vy: 0, kx: 0, ky: 0, r: D.r, hp, mhp: hp, dmg: D.dmg * 2.6 * (1 + .5 * (l - 1)), s: D.spd, fx: 0, fy: 1, f: 0, z: 0, al: 1, id: ++UID, spawn: 1.3, inv: 0, dots: [], n: D.n, po: 100, mpo: 100, pw: 0, brk: 0 }; e.gen = BOSS[god](e); G.boss = e; E.push(e); if (god === 'drak') drakBody(e);
  if (!G.demo) { UI.boss(e); UI.banner(D.n, D.t); SND.play('god'); UI.hud(true); if (!S.seen.parry) { S.seen.parry = 1; setTimeout(() => UI.hint(L('Když bůh zlatě zableskne, proleť ho výpadem. To je paráda a rozhodí ho.', 'When a god flashes gold, lunge through him. That is a parry and it staggers him.')), 2600) } }
}
function winArena(e) {
  const g = e.t0 || e.t; G.boss = null; UI.boss(null); SND.heat = 0; EB = []; Z = []; for (const q of [...E]) if (q !== e && !q.dead) { q.dead = true; puff(q.x, q.y, 8, '#ffffff', 60) } R.gods.push(g); if (!G.demo && !G.fast) S.gods[g] = (S.gods[g] || 0) + 1;
  feat('god'); if (loopN()) feat('loop'); if (R.gods.length >= 3) feat('gods3'); if (Object.keys(S.gods).length >= 9) feat('gods9'); if (P.clean) feat('flawless');
  G.loot = { t: 1.5, L: [pick(POWERS(g)), rollItem(.8), rollItem(.35), ...Array.from({ length: min(3, loopN()) }, () => rollItem(.35))] }; heal(ST.maxhp * .5);
  const c = W.c, last = R.stage % 3 === 2; G.portT = 2.2; W.objs = last ? [{ k: 'portal', x: c - 42, y: c - 58, t: 0 }, { k: 'trun', x: c + 42, y: c - 58, t: 0 }] : [{ k: 'portal', x: c, y: c - 62, t: 0 }]; G.stop = .25; G.slow = 1.2; UI.hud(true);
}
const pool = r => Object.keys(ITEMS).filter(k => ITEMS[k].r === r && (!ITEMS[k].un || S.un[ITEMS[k].un] || G.fast));
function rollItem(q = 0) { const x = random(); return pick(pool(x < .015 + q * .08 ? 2 : x < .2 + q * .8 ? 1 : 0)) } // q posouvá šance k lepším
function drop(k, x, y) { const a = random() * TAU, v = rnd(24, 52); DR.push({ k, x, y, z: 8, vx: cos(a) * v, vy: sin(a) * v, vz: 110, t: 0 }) }
// Dá itemy. Hra se zastaví na kartě, dokud ji hráč neodklikne. ch = vyber si jeden z nabídky
function grant(list, ch) { if (G.fast || G.demo) { if (ch) giveItem(pick(list)); else list.forEach(k => giveItem(k)); return } if (ch) UI.card({ opts: list }); else if (S.set.card) list.forEach(k => UI.card({ k })); else list.forEach(k => { giveItem(k); UI.got(k) }) }
function giveItem(k) {
  R.items[k] = (R.items[k] || 0) + 1; if (!G.fast && !G.demo) S.found[k] = 1; const o = ST.maxhp; calc(); if (ST.maxhp > o) P.hp += ST.maxhp - o; if (k === 'pruzina') P.lc++; if (k === 'g_havrani') ravens(); if (k === 'mini') AL.push({ k: 'mini', x: P.x, y: P.y + 10, vx: 0, vy: 0, t: 1e9, cd: 0 }); if (k === 'bublina') P.bub = 1; if (k === 'g_broskev') R.peach = (R.peach || 0) + 1; if (k === 'stit' || k === 'g_perla') P.sh = ST.shield;
  SND.play(ITEMS[k].r > 1 ? 'rare' : 'pick'); ring(P.x, P.y, 24, ['#ffffff', '#73cc4e', '#ee5a4a', '#ffcb3f'][ITEMS[k].r], .4, 2);
  for (const c in COMBOS) if (!R.cmb[c] && combo(c)) { R.cmb[c] = 1; if (!G.fast && !G.demo) { S.combos[c] = 1; feat('combo'); UI.combo(c) } }
}

// ---------- hledání okolí ----------
let UID = 1;
function regrid() { GRID.clear(); for (const e of E) { if (e.dead) continue; const k = floor(e.x / 40) * 4096 + floor(e.y / 40); const c = GRID.get(k); if (c) c.push(e); else GRID.set(k, [e]) } }
function near(x, y, r, all) { const o = []; let bd = null; const a = floor((x - r - 26) / 40), b = floor((x + r + 26) / 40), c = floor((y - r - 26) / 40), d = floor((y + r + 26) / 40); for (let i = a; i <= b; i++)for (let j = c; j <= d; j++) { const L = GRID.get(i * 4096 + j); if (L) for (const e of L) if (!e.dead && (all || (e.spawn <= 0 && e.z < 14 && e.al > .4 && !e.inv)) && hypot(e.x - x, e.y - y) < r + e.r) { const b = e.link || (e.segs && e); if (b) { if (bd === b) continue; bd = b } o.push(e) } } return o }
const nearest = (x, y, r, f) => { let b = null, bd = 1e9; for (const e of near(x, y, r)) { if (f && !f(e)) continue; const d = hypot(e.x - x, e.y - y) - e.r; if (d < bd) { bd = d; b = e } } return b };

// ---------- efekty ----------
const vis = (x, y, m = 30) => abs(x - CAM.x) < VW / 2 + m && abs(y - CAM.y) < VH / 2 + m;
function puff(x, y, n, c, sp = 60, life = .45, o = {}) { if (G.fast || !vis(x, y)) return; for (let i = 0; i < n && PT.length < 320; i++) { const a = o.a !== undefined ? o.a + rnd(-.6, .6) : random() * TAU, v = rnd(.3, 1) * sp; PT.push({ x, y, z: o.z || 5, vx: cos(a) * v, vy: sin(a) * v, vz: rnd(10, 60) * (o.up ?? 1), t: rnd(.5, 1) * life, c: Array.isArray(c) ? pick(c) : c, s: random() < .4 ? 2 : 1 }) } }
const ring = (x, y, r, c, t = .3, w = 1) => { if (!G.fast && vis(x, y, r) && RG.length < 60) RG.push({ x, y, r, c, t, T: t, w }) };
const num = (x, y, s, c, big = 1) => { if (!G.fast && NM.length < 30 && vis(x, y)) NM.push({ x: x + rnd(-5, 5), y, s, c, t: big > 1 ? .8 : .5, big }) };
const shake = v => { G.shake = max(G.shake, v) };
function bolt(x0, y0, x1, y1, c) { if (G.fast || BO.length > 24 || !vis(x1, y1, 60)) return; const n = max(2, floor(hypot(x1 - x0, y1 - y0) / 10)), p = [[x0, y0]]; for (let i = 1; i < n; i++)p.push([x0 + (x1 - x0) * i / n + rnd(-5, 5), y0 + (y1 - y0) * i / n + rnd(-5, 5)]); p.push([x1, y1]); BO.push({ p, t: .15, c }) }

// ---------- zásahy a proky ----------
// o: c = koeficient proku, m = řetěz už použitých efektů, s = zdroj do statistiky, crit, nc = bez kritu
function hit(e, d, o = {}) {
  const el0 = e; if (e.link) e = e.link; if (e.dead || e.inv || e.spawn > 0 || e.al < .4) return; if (e.fake) { if (o.atk || o.lg || random() < .3) fakePop(e); return } if (e.imm) { if (o.atk || o.lg) { ring(e.x, e.y - 8, e.r + 8, '#a6daff', .2, 2); SND.play('block'); if (!(e.immT > G.time)) { e.immT = G.time + 1.2; num(e.x, e.y - 44, 'BLOK', '#a6daff', 2) } } return }
  const c = o.c || 0, first = !o.m; if (has('paka') && e.hp > e.mhp * .9) d *= 1 + .75 * has('paka'); if (has('terc') && (e.boss || e.el || e.champ)) d *= 1 + .2 * has('terc'); if (e.mark > 0) d *= 1 + .4 * has('g_znacka'); if (e.frz > 0) d *= 1.3; if (e.brk > 0) d *= 1.6; else if (e.weak > 0) d *= 1.35;
  const cr = !o.nc && (o.crit || (o.crit === undefined && luck(ST.crit))); if (cr) d *= ST.cm;
  const real = min(d, e.hp); e.hp -= d; if (c > 0 && !(e.hitN > G.time)) { e.hit = .06; e.hitN = G.time + .24 } const s = o.s || 'atk'; if ((o.atk || o.lg) && has('pohar')) heal(min(ST.maxhp * .02 * has('pohar'), d * .03 * has('pohar')), 1); R.by[s] = (R.by[s] || 0) + real; if (d > R.mx) { R.mx = d; if (d >= 1000) feat('big') }
  if (d >= 1) num(e.x, e.y - e.r * 2 - 6, d >= 10000 ? round(d / 1000) + 'K' : String(round(d)), cr ? '#ffcb3f' : first ? '#ffffff' : '#c7b8e8', cr && first ? 2 : 1);
  if (c > 0) proc(e, d, c, o.m || '', cr);
  if (e.hp > 0 && !e.boss && !e.champ && has('g_vahy') && e.hp < e.mhp * less(13, has('g_vahy')) * (o.s === 'g_havrani' && combo('omen') ? 2 : 1)) { ring(e.x, e.y - 6, 14, '#ffcb3f', .3, 2); e.hp = 0 }
  if (e.hp <= 0) kill(e, o);
}
function proc(e, d, c, m, cr) {
  const no = k => !m.includes(k + '|'), nx = k => m + k + '|'; P.hc++;
  if (has('pijav')) heal(has('pijav') * c, 1);
  if (cr) { if (has('upir')) heal(3 * has('upir') * c, 1); if (has('metron')) { P.metS = min(2 + has('metron'), P.metS + 1); P.metT = 3 } if (has('g_dyky') && no('g_dyky')) for (let i = 0; i <= has('g_dyky'); i++) { const t = near(e.x, e.y, 90)[i] || e, a = atan2(t.y - P.y, t.x - P.x) + rnd(-.25, .25); SH.push({ k: 'dagger', x: P.x, y: P.y, vx: cos(a) * 300, vy: sin(a) * 300, r: 4, d: d * .3, t: .8, c: .2, s: 'g_dyky', m: nx('g_dyky'), pois: 1 }) } }
  if (has('g_chaos') && P.hc % 10 === 0 && no('g_chaos')) { ring(e.x, e.y - 6, 20, '#ee5a4a', .3, 3); hit(e, d * 5 * has('g_chaos'), { c: 0, m: nx('g_chaos'), s: 'g_chaos' }) }
  if (has('jiskra') && no('jiskra') && luck(.25 * c)) { let f = e; const seen = new Set([e]); SND.play('spark'); for (let i = 0; i < 2 + has('jiskra'); i++) { const t = nearest(f.x, f.y, 70, q => !seen.has(q)); if (!t) break; seen.add(t); bolt(f.x, f.y - 8, t.x, t.y - 8, '#fff3a0'); hit(t, d * .8, { c: .2, m: nx('jiskra'), s: 'jiskra', crit: false }); f = t } }
  if (has('petarda') && no('petarda') && luck(.1 * c)) { const a = random() * TAU; SH.push({ k: 'rocket', x: P.x, y: P.y - 6, vx: cos(a) * 90, vy: sin(a) * 90, r: 5, d: d * 3 * has('petarda'), t: 3, c: 1, s: 'petarda', m: nx('petarda') }) }
  if (has('g_hrom') && no('g_hrom') && luck((combo('stormsea') && e.wet > 0 ? 1 : .12) * c)) thunder(e.x, e.y, d * 3 * has('g_hrom'), 26, nx('g_hrom'), 'g_hrom');
  if (has('titan') && no('titan')) { ring(e.x, e.y - 4, 26, '#ffcb3f', .2, 2); for (const q of near(e.x, e.y, 24)) if (q !== e) hit(q, d * (.4 + .2 * has('titan')), { c: 0, m: nx('titan'), s: 'titan', crit: false }) }
  if (has('hopik') && !m) { let n = has('hopik'); for (const t of near(e.x, e.y, 80)) { if (t === e) continue; if (n-- <= 0) break; const a = atan2(t.y - e.y, t.x - e.x); SH.push({ k: 'shard', x: e.x, y: e.y, vx: cos(a) * 280, vy: sin(a) * 280, r: 4, d: d * .5, t: .5, c: .4 * c, s: 'hopik', m: 'hopik|', skip: e.id }) } }
  if (e.dead) return;
  if (has('olej') && luck(.1 * c)) dot(e, d * 0 + ST.dmg * 2 * has('olej') / 3, 3, 'olej', '#ff8a1f'); if (has('trisky') && luck(.1 * has('trisky') * c)) dot(e, ST.dmg * 2.4 / 3, 3, 'trisky', '#c92f3f');
  if (has('led') && !e.boss && luck(less(6, has('led')) * c)) { e.frz = 1.5; SND.play('freeze') } if (has('kladivo') && !e.boss && luck(less(8, has('kladivo')) * c)) e.stun = max(e.stun || 0, 1.5);
}
function dot(e, dps, t, s, col) { if (e.dots.length < 24) e.dots.push({ dps, t, s, col }); else { const q = e.dots[floor(random() * 24)]; q.dps += dps * t / max(.5, q.t) } }
function thunder(x, y, d, r, m, s) { bolt(x + rnd(-16, 16), y - 130, x, y - 4, '#a6daff'); ring(x, y, r, '#a6daff', .25, 2); puff(x, y, 5, ['#ffffff', '#5fd0ff'], 80, .3); SND.play('thunder'); shake(1.5); for (const q of near(x, y, r)) hit(q, d, { c: 0, m, s, crit: false }) }
function kill(e, o = {}) {
  if (e.dead) return; e.dead = true; const F = FOES[e.t] || GODS[e.t] || { col: '#ffb42e' }; puff(e.x, e.y, e.boss ? 90 : 9, [F.col || '#fff', '#ffffff', F.col || '#fff'], e.boss ? 190 : 80, e.boss ? 1.3 : .45); ring(e.x, e.y - 4, e.r + 10, F.col || '#fff', .25, 2); SND.play(e.boss ? 'boom' : 'kill'); splat(e.x, e.y, F.col || '#fff', e.r * 1.5);
  if (e.boss) { shake(10); winArena(e); return } if (e.nocount) return;
  R.kills++; fury(2); if (R.kills >= 300) feat('swarm'); const gd = e.gold * (1 + .12 * has('mesec')); R.gold += gd; R.xp += e.xp; if (CO.length < 40 && !G.fast) for (let i = 0; i < min(4, 1 + gd / R.cost / 4); i++)CO.push({ x: e.x + rnd(-6, 6), y: e.y + rnd(-6, 6), t: 0, z: 6 });
  while (R.xp >= xpNeed(R.lvl)) { R.xp -= xpNeed(R.lvl); R.lvl++; const m = ST.maxhp; calc(); P.hp += ST.maxhp - m + 10; ring(P.x, P.y, 40, '#7dfff0', .5, 3); puff(P.x, P.y, 14, ['#7dfff0', '#ffffff'], 90); SND.play('lvl') }
  if (has('svacina')) heal(2 * has('svacina'), 1); if (has('d_heal') && R.heart < 80 * has('d_heal')) { R.heart++; calc(); P.hp++ } if (has('perpetuum')) { P.drt += .5 * has('perpetuum') / ST.lrt; P.spdT = 1.5 }
  if (has('prach') && o.s !== 'prach') { const r = 30; ring(e.x, e.y, r, '#ff8a1f', .3, 3); puff(e.x, e.y, 8, ['#ffc53d', '#ff8a1f'], 90); SND.play('boom'); for (const q of near(e.x, e.y, r)) hit(q, ST.dmg * 1.5 * has('prach'), { c: 0, m: 'prach|', s: 'prach', crit: false }) }
  if (has('g_vojsko') && (luck(1 - .72 ** has('g_vojsko')) || (o.s === 'g_havrani' && combo('omen'))) && AL.filter(a => a.k === 'duch').length < 14) AL.push({ k: 'duch', x: e.x, y: e.y, vx: 0, vy: 0, t: 12, cd: .3 });
  if (has('boure') && ++P.kc % 10 === 0) { G.flash2 = .1; for (const q of near(P.x, P.y, 170).slice(0, 26)) { bolt(q.x, q.y - 110, q.x, q.y - 6, '#a6daff'); hit(q, ST.dmg * 5 * has('boure'), { c: 0, m: 'boure|', s: 'boure', crit: false }) } SND.play('thunder'); shake(4) }
  if (e.el === 1) Z.push({ k: 'p', x: e.x, y: e.y, r: 16, t: 3, d: e.dmg * .4, col: '#ff6a3a', w: e.t }); if (e.el === 2) for (let i = 0; i < 8; i++)shoot(e, e.x, e.y, i / 8 * TAU, 70, e.dmg * .6, 'led');
  if (e.totem && !--e.totem.n) { drop(rollItem(.6), e.totem.x, e.totem.y); SND.play('clear') } if (e.champ) { UI.champ(null); drop(rollItem(1.2), e.x, e.y); drop(rollItem(.6), e.x, e.y); R.angry = null }
}
function splat(x, y, c, r) { if (G.fast || !W) return; const cx = floor(x / CH), cy = floor(y / CH), k = W.chunks[cx + ',' + cy]; if (!k) return; const z = k.getContext('2d'); z.fillStyle = c; z.globalAlpha = .3; for (let i = 0; i < 6; i++) { const a = random() * TAU, d = random() * r, sx = x + cos(a) * d, sy = y + sin(a) * d * .7; if (W.F(sx, sy) > 3) z.fillRect(round(sx - cx * CH), round(sy - cy * CH), 2 + floor(random() * 2), 1 + floor(random() * 2)) } z.globalAlpha = 1 }
function heal(n, raw) { if (!P || P.dead) return; const b = P.hp; P.hp = min(ST.maxhp, P.hp + n); if (!raw && P.hp > b + 1) { num(P.x, P.y - 26, '+' + round(P.hp - b), '#73cc4e'); SND.play('heal') } }
function hurtP(d, who) {
  if (P.dead || G.demo && G.st !== 'play') return false; if (P.dash > 0) return false; if (P.inv > 0 || G.portT > 0) return false; P.inv = .4;
  if (P.bub > 0) { P.bub = 0; P.bubT = 14 * .8 ** (has('bublina') - 1); ring(P.x, P.y - 8, 18, '#a6daff', .35, 2); SND.play('block'); return true }
  d = max(1, d * ST.arm * (P.form > 0 ? .65 : 1)); P.ooc = 0; P.clean = false; P.shT = 0; if (P.sh > 0) { const s = min(P.sh, d); P.sh -= s; d -= s; if (d < 1) { ring(P.x, P.y - 8, 16, '#72c9a0', .25, 2); SND.play('block'); return true } }
  P.hp -= d; P.hurt = .22; G.flash = .2; G.stop = .04; shake(4); SND.play('hurt'); num(P.x, P.y - 24, '-' + round(d), '#ff6a5a', 2); puff(P.x, P.y, 6, ['#c92f3f', '#ffffff'], 80); R.last = who; if (has('naplast')) P.heal.push({ t: 2, n: 12 * has('naplast') });
  if (P.hp <= 0) { const rev = (f, k) => { P.hp = ST.maxhp * f; P.inv = 2.5; EB = []; ring(P.x, P.y, 100, '#ffc53d', .6, 3); puff(P.x, P.y, 40, ['#ffc53d', '#ff85a9', '#fff6a8'], 160, .9); SND.play('rare'); UI.toast(ITEMS[k].n + (k === 'fenix' ? L(' shořelo', ' burned up') : L(' tě vrátila do života', ' brought you back')), k); for (const q of near(P.x, P.y, 80)) knock(q, q.x - P.x, q.y - P.y, 260) }; if (R.peach > 0) { R.peach--; rev(1, 'g_broskev') } else if (has('fenix')) { R.items.fenix--; if (!R.items.fenix) delete R.items.fenix; rev(.6, 'fenix'); UI.items() } else { P.hp = 0; P.dead = true; G.deadT = 1.6; G.slow = 1.5; puff(P.x, P.y, 40, ['#ffffff', '#ffcb3f', '#4a4089'], 140, 1.1); SND.play('over'); SND.heat = 0 } }
  return true;
}
const knock = (e, dx, dy, f) => { if (e.boss || e.link) return; const d = hypot(dx, dy) || 1, k = f / (e.r > 12 ? 4 : 1); e.kx = dx / d * k; e.ky = dy / d * k };
function shoot(e, x, y, a, v, d, k, o = {}) { if (EB.length > 280) return; EB.push({ x, y, vx: cos(a) * v, vy: sin(a) * v, d, k, r: 3, t: 5, w: e && (e.t0 || e.t), ...o }) }

// ---------- výpad: hlavní tlačítko. Útočí, neutíká. ----------
let SL = []; // stopy seků
const slash = (x, y, a, arc, r, c, o = {}) => { if (!G.fast && SL.length < 26) SL.push({ x, y, a, arc, r, c, t: .16, T: .16, ...o }) };
const fury = n => { if (P.form <= 0) P.fu = min(100, P.fu + n * ST.fg); P.act = 0 };
function lunge() {
  if (!P || P.dead) return; if (P.dash > 0 || P.lcd > G.time) { P.buf = .3; return } P.buf = 0; if (P.fu >= 100 && P.form <= 0) startForm(); const free = fIs('nezha'); if (P.lc < 1 && !free) { SND.play('empty'); P.nope = .25; return }
  let x = MV.x, y = MV.y, m = hypot(x, y), t = null, bs = 1e9; const a0 = atan2(y, x); // míří na nepřítele ve směru joysticku, bez joysticku na nejbližšího
  for (const e of near(P.x, P.y, ST.ldist + 22)) { const dx = e.x - P.x, dy = e.y - P.y, d = hypot(dx, dy), df = m > .2 ? abs(((atan2(dy, dx) - a0 + PI * 3) % TAU) - PI) : 0; if (df > .3 && d > 12) continue; const s = d + df * 60 - ((e.link || e).pw > 0 || e.st === 'w' ? 34 : 0) - (e.boss ? 10 : 0); if (s < bs) { bs = s; t = e } }
  if (!t && m < .2) for (const z of Z) if ((z.ham || z.spo) && hypot(z.x - P.x, z.y - P.y) < ST.ldist + 14) { t = z; break }
  if (t) { x = t.x - P.x; y = t.y - P.y } else if (m < .15) { x = P.fx; y = P.fy } m = hypot(x, y) || 1; x /= m; y /= m;
  if (!free) P.lc--; P.dash = ST.ldist / 470; P.ddx = x; P.ddy = y; P.par = false; P.dl = 0; P.fx = x; P.fy = y; P.d = dirIdx(x, y); P.dh = new Set(); P.hitN = P.killN = 0; P.x0 = P.x; P.y0 = P.y; SND.play('dash'); puff(P.x, P.y, 8, ['#ffffff', '#c7b8e8'], 80, .35, { a: atan2(-y, -x), z: 2 });
  const L2 = combo('tricksters') ? 2 : 1; if (has('g_klam')) AL.push({ k: 'klam', x: P.x, y: P.y, t: 3 * L2, d: P.d, cd: .5 }); if (has('g_chlup') && AL.filter(a => a.k === 'chlup').length < 6) AL.push({ k: 'chlup', x: P.x, y: P.y, t: 5 * L2, d: P.d, cd: .2 });
}
function lungeHit(e) {
  const b = e.link || e; if (P.dh.has(b)) return; P.dh.add(b); if (e.inv || e.spawn > 0 || e.al < .4) return; const par = b.pw > 0 || (!b.boss && !b.fake && (b.st === 'w' || b.st === 'j')); if (par) parry(b); const d = pd() * ST.ld * (par ? 1.6 : 1);
  if (has('g_znacka')) { b.mark = 5; ring(e.x, e.y - 8, 12, '#ffcb3f', .3, 1) } knock(b, P.ddx, P.ddy, 190); slash(e.x, e.y - 4, atan2(P.ddy, P.ddx), .5, 26, par ? '#ffcb3f' : '#7dfff0', { line: 1 });
  hit(e, d, { c: 1, s: 'lunge', lg: 1 }); if (!b.dead) stagger(b, par ? 0 : 3); P.hitN++; fury(P.hitN < 4 ? 5 : 1); if (b.dead) P.killN++; G.stop = max(G.stop, par ? .09 : .045); shake(par ? 5 : 2); SND.play('hit', par ? 7 : 3);
  if (has('retez')) { let n = 2 * has('retez'); for (const q of near(e.x, e.y, 80)) if (q !== e && !P.dh.has(q) && n-- > 0) { bolt(e.x, e.y - 6, q.x, q.y - 6, '#dde5ee'); hit(q, d * .6, { c: .4, m: 'retez|', s: 'retez' }) } }
}
function parry(e) {
  P.par = true; R.perf++; G.slow = max(G.slow, .5); P.inv = max(P.inv, .5); fury(22); ring(e.x, e.y - 8, 34, '#ffcb3f', .45, 3); ring(e.x, e.y - 8, 20, '#ffffff', .3, 3); num(e.x, e.y - 44, L('PARADA!', 'PARRY!'), '#ffcb3f', 2); puff(e.x, e.y - 6, 18, ['#ffcb3f', '#fff6a8', '#ffffff'], 150, .5); SND.play('perf'); Z = Z.filter(z => z.own !== e || z.keep);
  if (e.boss) { e.par = 1; e.pw = 0; poise(e, 34) } else { e.stun = 1.3; e.st = 'go'; e.hop = 0; e.tm = 1 }
  if (has('zelva')) { P.sh = min(ST.maxhp, P.sh + ST.maxhp * .15 * has('zelva')); P.shX = 6 } if (has('zrcadlo')) { const r = 74; ring(P.x, P.y, r, '#b9ecfb', .4, 3); EB = EB.filter(b => hypot(b.x - P.x, b.y - P.y) > r); for (const q of near(P.x, P.y, r)) if (q !== e) { knock(q, q.x - P.x, q.y - P.y, 160); hit(q, ST.dmg * 3 * has('zrcadlo'), { c: .5, m: 'zrcadlo|', s: 'zrcadlo' }) } } if (has('presyp')) { for (const q of near(P.x, P.y, 130)) if (!q.boss) q.frz = max(q.frz || 0, 1 + .5 * has('presyp')); ring(P.x, P.y, 130, '#b9ecfb', .5, 2); SND.play('freeze') }
}
function endLunge() {
  P.inv = max(P.inv, .12); if (W.F(P.x, P.y) < 2) { // dopad mimo zem: přitáhni na kraj, nebo zpět
    let ok = false; for (let r = 6; r <= 34 && !ok; r += 7)for (let i = 0; i < 12; i++) { const a = i / 12 * TAU, x = P.x + cos(a) * r, y = P.y + sin(a) * r; if (W.F(x, y) > 5) { P.x = x; P.y = y; ok = true; break } } if (!ok) { puff(P.x, P.y, 14, '#ffffff', 70);[P.x, P.y] = P.safe; P.inv = .8; ring(P.x, P.y, 20, '#ffffff', .4, 2) } }
  P.atk = 0; P.lcd = G.time + .3; if (P.par) { P.lc = min(ST.lc, P.lc + 1); ring(P.x, P.y - 6, 18, '#7dfff0', .3, 2) } else if (P.killN) P.drt += .35; if (P.killN) { if (has('srp')) { P.srpS = min(6, P.srpS + P.killN); P.srpT = 6 } }
  if (has('g_dopad')) { const r = 34 + 4 * has('g_dopad'); ring(P.x, P.y, r, '#5fd0ff', .35, 3); puff(P.x, P.y, 14, ['#5fd0ff', '#ffffff', '#8d89a2'], 120, .4, { z: 1 }); SND.play('boom'); shake(3); for (const q of near(P.x, P.y, r)) { stagger(q.link || q, 2); hit(q, ST.dmg * 3 * has('g_dopad'), { c: .5, m: 'g_dopad|', s: 'g_dopad' }) } }
  if (has('g_zavoj')) P.zavoj = 2;
}
// zásah nepřítele zarazí. Velcí a elity mají odolnost, bohové rovnováhu.
function stagger(e, p) {
  if (e.boss) { poise(e, p * 1.15); return } if (e.dead || e.fake || !FOES[e.t]) return; const big = FOES[e.t].k === 'heavy' || e.champ || e.el;
  if (big) { if (e.po === undefined) e.po = e.mp0 = e.champ ? 14 : e.el ? 5 : 8; e.po -= p; if (e.po <= 0) { e.po = e.mp0; e.stun = 1.4; e.st = 'go'; e.tm = 1.2; Z = Z.filter(z => z.own !== e); ring(e.x, e.y - 6, 22, '#ffcb3f', .35, 2) } } else if (e.st !== 'j' && (p >= 2 || (!(e.sg > G.time) && (e.st !== 'w' || p > 1.3)))) { e.sg = G.time + 1.3; e.st = 'r'; e.tm = p >= 2 ? .5 : .24; e.hop = 0 }
}
function poise(e, v) { if (e.brk > 0 || e.imm) return; e.po -= v; e.poT = G.time; if (e.po <= 0 && e.z < 2 && e.al > .9 && !e.inv) breakGod(e, 4.2) }
function breakGod(e, t) { e.brk = t; e.mpo *= 1.2; e.po = e.mpo; e.imm = 0; e.pw = 0; e.vx = e.vy = 0; e.z = 0; e.f = 0; e.free = e.t === 'drak' ? 1 : 0; e.noham = 0; Z = Z.filter(z => z.own !== e); for (const q of E) if (q.own === e && !q.dead) { q.dead = true; puff(q.x, q.y, 10, '#ffffff', 60) } if (e.skin) e.skin = null; G.wind = null; G.slow = .7; shake(8); G.stop = .1; ring(e.x, e.y, 60, '#ffcb3f', .6, 3); puff(e.x, e.y - 8, 40, ['#ffcb3f', '#ffffff'], 170, .8); num(e.x, e.y - 50, L('SEKEJ!', 'NOW!'), '#ffcb3f', 2); SND.play('rare'); SND.play('boom'); e.gen = BOSS[e.t](e) }

// ---------- zuřivost a božská forma ----------
function startForm() { P.form = 7 + 3 * has('maska'); P.formT = P.form; P.fg = R.gods[R.gods.length - 1] || 'kral'; P.lc = ST.lc; P.inv = max(P.inv, .6); P.ftk = 0; const c = P.fg === 'kral' ? '#ffcb3f' : GODS[P.fg].col; ring(P.x, P.y, 90, c, .6, 3); ring(P.x, P.y, 50, '#ffffff', .4, 3); puff(P.x, P.y, 40, [c, '#ffffff'], 190, .8); G.slow = .5; shake(7); SND.play('god'); SND.play('rare'); for (const q of near(P.x, P.y, 80)) { knock(q, q.x - P.x, q.y - P.y, 240); stagger(q.link || q, 4) } if (!G.demo) UI.form(P.fg) }
function stepForm(dt) {
  if (P.form <= 0) return; P.form -= dt; const g = P.fg, D = ST.dmg; P.fu = max(0, P.form / P.formT * 100); if (P.form <= 0) { P.fu = 0; P.fg = null; ring(P.x, P.y, 30, '#ffffff', .4, 2); return } P.ftk -= dt; if (P.ftk > 0) return; const o = { c: .25, s: 'form', m: 'form|' };
  if (g === 'anubis') { P.ftk = .5; if (AL.filter(a => a.k === 'duch').length < 10) AL.push({ k: 'duch', x: P.x + rnd(-14, 14), y: P.y + rnd(-14, 14), vx: 0, vy: 0, t: 9, cd: .2 }) } else if (g === 'ra') { P.ftk = .25; for (const q of near(P.x, P.y, 66)) hit(q, D * .55, o); const t = near(P.x, P.y, 160).sort((a, b) => b.hp - a.hp)[0]; P.ray = t ? { e: t, t: .5, fr: 1 } : null }
  else if (g === 'set') { P.ftk = .9; const t = nearest(P.x, P.y, 180); if (t && AL.filter(a => a.k === 'tor').length < 8) AL.push({ k: 'tor', x: P.x, y: P.y, vx: 0, vy: 0, t: 4.5, tg: t, cd: 0 }) } else if (g === 'loki') { P.ftk = 1.1; if (AL.filter(a => a.k === 'chlup').length < 7) AL.push({ k: 'chlup', x: P.x + rnd(-26, 26), y: P.y + rnd(-26, 26), t: 3.4, d: P.d, cd: 0 }) }
  else if (g === 'odin') { P.ftk = .16; const L1 = near(P.x, P.y, 150); if (L1.length) { const t = pick(L1); SH.push({ k: 'drop', sp: 1, x: t.x, y: t.y, h: 120, vx: 0, vy: 0, r: 12, d: D * 2, t: .25, c: .4, s: 'form', m: 'form|' }) } } else if (g === 'drak') { P.ftk = 1.3; wave(D * 2.6, 'form') } else if (g === 'nezha') { P.ftk = .2; PZ.push({ x: P.x, y: P.y, r: 14, t: 2.4, d: D * 2.4, s: 'form', k: 0 }) } else if (g === 'wukong') { P.ftk = 2; shake(2) } else P.ftk = 1;
}
function wave(d, s) { ring(P.x, P.y, 92, '#5fd0ff', .5, 3); ring(P.x, P.y, 80, '#a6daff', .45, 2); SND.play('dash'); for (const q of near(P.x, P.y, 92)) { q.wet = 6; knock(q, q.x - P.x, q.y - P.y, 220); hit(q, d, { c: .5, m: s + '|', s }) } }

// ---------- seky ----------
function swing(x, y, t, m, s = 'atk', mk = '') {
  const h = R.hero, own = s === 'atk', a = atan2(t.y - y, t.x - x), n = P.n % 3, big = fIs('wukong') ? 1.7 : 1; let r = ST.rng * big, arc = 2.3, d = pd() * m, c = '#ffffff', full = 0;
  if (h === 'panda') { if (n === 2) { full = 1; r *= 1.18; d *= 1.6 } } else if (h === 'porc') { arc = 1.7; d *= .75; for (const o of [-.26, 0, .26]) SH.push({ k: 'spine', x, y, vx: cos(a + o) * 300, vy: sin(a + o) * 300, r: 4, d: d * .4, t: .2, c: .35, s, m: mk }); if (n === 2) d *= 1.4 } else if (h === 'red') { arc = 2.9; if (n === 2) { full = 1; d *= 1.5 } } else full = 1;
  if (big > 1) full = 1; if (n === 2) { d *= 1 + .4 * has('boxer'); c = '#fff3a0' } if (own) { P.sw = .16; P.swA = a; if (h === 'arma') P.spin = .22 } slash(x, y - 5, a, full ? TAU : arc, r, fIs('wukong') ? '#ffcb3f' : c, { dir: n % 2 ? -1 : 1 });
  let k = 0; for (const q of near(x, y, r)) { if (!full) { const qa = atan2(q.y - y, q.x - x), df = abs(((qa - a + PI * 3) % TAU) - PI), al = q.r / max(6, hypot(q.x - x, q.y - y)); if (df > arc / 2 + al) continue } k++; knock(q, q.x - x, q.y - y, n === 2 ? 110 : 45); hit(q, d, { c: 1, s, m: mk, atk: own }); if (!q.dead) stagger(q.link || q, h === 'arma' ? 2.2 : n === 2 ? 1.6 : 1); if (own && fIs('thor') && k < 4) thunder(q.x, q.y, ST.dmg * 1.6, 22, 'form|', 'form') }
  if (own && k) { fury(min(6, 1.5 * k)); if (n === 2) G.stop = max(G.stop, .03); if (n === 2) shake(1.6); SND.play('hit', n === 2 ? 3 : 0) } return k;
}
function stepAttack(dt) {
  P.atk -= dt; if (P.atk > 0) return; const rr = ST.rng * (fIs('wukong') ? 1.7 : 1); const L1 = near(P.x, P.y, rr); if (!L1.length) { P.atk = 0; return } L1.sort((a, b) => hypot(a.x - P.x, a.y - P.y) - a.r - hypot(b.x - P.x, b.y - P.y) + b.r); const t = L1[0]; P.atk = 1 / asNow(); P.ax = t.x - P.x; P.ay = t.y - P.y; P.aim = .3; SND.play('slash');
  swing(P.x, P.y, t, 1); P.n++; const a = atan2(P.ay, P.ax);
  let n = has('g_hlavy'); if (n) for (const q of near(P.x, P.y, 100)) { if (L1.includes(q)) continue; if (n-- <= 0) break; const b = atan2(q.y - P.y, q.x - P.x); SH.push({ k: 'fball', x: P.x, y: P.y, vx: cos(b) * 270, vy: sin(b) * 270, r: 5, d: pd() * .7, t: .6, c: .6, s: 'g_hlavy', m: 'g_hlavy|', tg: q }) }
  if (has('ostri')) SH.push({ k: 'blade', x: P.x, y: P.y, vx: cos(a) * 260, vy: sin(a) * 260, r: 13, d: pd() * .7 * has('ostri'), t: .42, c: .5, s: 'ostri', m: 'ostri|', pierce: new Map() });
  if (has('dvojnik')) P.echo = { t: .14, e: t };
  if (has('g_tyc') && P.n % 5 === 0) { const r = 46 + 10 * has('g_tyc'); P.staff = .25; P.staffR = r; SND.play('hit', 4); shake(1.5); for (const q of near(P.x, P.y, r)) { knock(q, q.x - P.x, q.y - P.y, 120); stagger(q.link || q, 1.5); hit(q, ST.dmg * 2.5, { c: .7, m: 'g_tyc|', s: 'g_tyc' }) } if (combo('sunstaff')) for (let i = 0; i < 6; i++)PZ.push({ x: P.x + cos(i * 1.05) * r * .6, y: P.y + sin(i * 1.05) * r * .6, r: 13, t: 2, d: ST.dmg * 2 * has('g_stopa'), s: 'g_stopa', k: 0 }) }
  if (has('g_gungnir') && P.n % 8 === 0) { for (const o of combo('trident') ? [-.22, 0, .22] : [0]) SH.push({ k: 'spear', x: P.x, y: P.y, vx: cos(a + o) * 460, vy: sin(a + o) * 460, r: 9, d: ST.dmg * 5 * has('g_gungnir'), t: .5, c: 1, s: 'g_gungnir', m: 'g_gungnir|', pierce: new Map() }); SND.play('arrow') }
}
function every(k, T, dt, f) { const v = P.tm[k] = (P.tm[k] === undefined ? T * .4 : P.tm[k]) - dt; if (v <= 0) { P.tm[k] = f() === false ? .4 : T } }
function stepPowers(dt) {
  let n;
  if (n = has('g_zar')) every('zar', .3, dt, () => { for (const q of near(P.x, P.y, 38 + 8 * n)) hit(q, ST.dmg * .7 * n * .3, { c: 0, m: 'z|', s: 'g_zar', crit: false }) });
  if (n = has('g_paprsek')) if (P.form <= 0 || P.fg !== 'ra') every('ray', 6, dt, () => { const t = near(P.x, P.y, 170).sort((a, b) => b.hp - a.hp)[0]; if (!t) return false; P.ray = { e: t, t: 2.2 } }); if (P.ray) { const r = P.ray, rp = r.fr ? 3 : 4 * has('g_paprsek'); r.t -= dt; if (r.t <= 0 || r.e.dead) { const t = r.t > .3 && nearest(P.x, P.y, 170); P.ray = t ? { e: t, t: r.t } : null } else { r.k = (r.k || 0) - dt; if (r.k <= 0) { r.k = .15; hit(r.e, ST.dmg * rp * (r.fr ? 1 : 1 - r.t / 2.2 * .75) * .15, { c: .15, m: 'g_paprsek|', s: 'g_paprsek' }) } } }
  if (n = has('g_tornado')) every('tor', 4, dt, () => { const L = near(P.x, P.y, 180); if (!L.length) return false; for (let i = 0; i < n; i++) if (AL.filter(a => a.k === 'tor').length < 6) { const t = pick(L); AL.push({ k: 'tor', x: P.x, y: P.y, vx: 0, vy: 0, t: 4.5, tg: t, cd: 0 }) } });
  if (n = has('g_navrat')) every('mjo', 3, dt, () => { const t = nearest(P.x, P.y, 150); if (!t) return false; const a = atan2(t.y - P.y, t.x - P.x); SH.push({ k: 'hammer', x: P.x, y: P.y, vx: cos(a) * 290, vy: sin(a) * 290, r: 12, d: ST.dmg * 2.5 * n, t: 4, age: 0, c: .6, s: 'g_navrat', m: 'g_navrat|', pierce: new Map() }); SND.play('arrow') });
  if (n = has('g_obruce')) every('obr', 3, dt, () => { const t = nearest(P.x, P.y, 150); if (!t) return false; SH.push({ k: 'hoop', x: P.x, y: P.y, vx: 0, vy: 0, r: 7, d: ST.dmg * 2, t: 5, c: .6, s: 'g_obruce', m: 'g_obruce|', tg: t, hops: 2 + 2 * n, seen: new Set() }) });
  if (n = has('g_vlna')) every('vln', 5, dt, () => { if (!near(P.x, P.y, 100).length) return false; wave(ST.dmg * 3 * n, 'g_vlna') });
  if (n = has('g_dest')) every('des', 1 / (2 * n), dt, () => { const L = near(P.x, P.y, 135); if (!L.length) return false; const t = pick(L); SH.push({ k: 'drop', x: t.x, y: t.y, h: 90, vx: 0, vy: 0, r: 10, d: ST.dmg * 1.2, t: .3, c: .4, s: 'g_dest', m: 'g_dest|' }) });
  if (n = has('dira')) every('dira', 9 * .8 ** (n - 1), dt, () => { const t = nearest(P.x, P.y, 130); if (!t) return false; AL.push({ k: 'dira', x: t.x, y: t.y, t: 3, cd: 0 }); SND.play('door') });
  if (n = has('orbit')) { P.orb += dt * 3; for (let i = 0; i <= n; i++) { const a = P.orb + i / (n + 1) * TAU, x = P.x + cos(a) * 28, y = P.y + sin(a) * 28; for (const q of near(x, y, 5)) if (!(q.oc > G.time)) { q.oc = G.time + .4; hit(q, ST.dmg * .8, { c: .3, m: 'orbit|', s: 'orbit' }) } } EB = EB.filter(b => { const d = hypot(b.x - P.x, b.y - P.y); if (d > 21 && d < 35) for (let i = 0; i <= n; i++) { const a = P.orb + i / (n + 1) * TAU; if (hypot(b.x - P.x - cos(a) * 28, b.y - P.y - sin(a) * 28) < 8) { puff(b.x, b.y, 3, '#c3ee7c', 50, .2); return false } } return true }) }
}
function stepP(dt) {
  for (const k of ['inv', 'zavoj', 'spdT', 'hurt', 'spin', 'staff', 'aim', 'nope', 'sw', 'srpT']) P[k] = max(0, (P[k] || 0) - dt); if ((P.metT -= dt) <= 0) P.metS = 0; if (P.srpT <= 0) P.srpS = 0; P.act += dt; if (P.dead) return;
  if (P.lc < ST.lc) { P.drt += dt / ST.lrt * (P.form > 0 ? 2 : 1); while (P.drt >= 1 && P.lc < ST.lc) { P.drt--; P.lc++ } if (P.lc >= ST.lc) P.drt = 0 } else P.drt = 0;
  if (P.form <= 0 && P.act > 3.5) P.fu = max(0, P.fu - 6 * dt); stepForm(dt); P.ooc = min(P.ooc + dt, 99); if (P.act < .2) P.ooc = min(P.ooc, 2);
  P.shT += dt; const over = P.sh > ST.shield; if (over) { if ((P.shX = (P.shX || 0) - dt) <= 0) P.sh = max(ST.shield, P.sh - 40 * dt) } else if (P.shT > 5 && P.sh < ST.shield) P.sh = min(ST.shield, P.sh + ST.shield * dt); if (has('bublina') && !P.bub && (P.bubT -= dt) <= 0) P.bub = 1;
  heal(ST.maxhp * (P.ooc > 4 ? .022 + .02 * has('caj') : .003) * dt, 1); P.heal = P.heal.filter(h => { if ((h.t -= dt) <= 0) { heal(h.n); return false } return true });
  if (P.buf > 0) { P.buf -= dt; if (P.dash <= 0 && P.lcd <= G.time) lunge() }
  if (P.dash > 0) {
    const s = 470, q = min(dt, P.dash); P.x += P.ddx * s * q; P.y += P.ddy * s * q; P.x = clamp(P.x, 8, W.S - 8); P.y = clamp(P.y, 8, W.S - 8); P.dl += s * q; P.roll += dt * 22; if (G.inArena) { const f = W.F(P.x, P.y); if (f < 3) W.keep(P, 4) }
    for (const e of near(P.x, P.y, 12)) lungeHit(e); EB = EB.filter(b => { if (hypot(b.x - P.x, b.y - P.y) < 14 + b.r) { puff(b.x, b.y, 4, '#ffffff', 70, .25); fury(.6); return false } return true }); for (const z of Z) if ((z.ham || z.spo) && !z.ref && hypot(z.x - P.x, z.y - P.y) < 20) { z.ref = 1; z.reflect(z) }
    if (has('g_stopa') && P.dl > 11) { P.dl = 0; PZ.push({ x: P.x, y: P.y, r: 13, t: 2.6 + .4 * has('g_stopa'), d: ST.dmg * 2 * has('g_stopa'), s: 'g_stopa', k: 0 }) }
    if (!G.fast) PT.push({ x: P.x, y: P.y, z: 8, vx: 0, vy: 0, vz: 0, t: .2, c: P.form > 0 ? '#ffcb3f' : '#c7b8e8', s: 3 }); P.dash -= dt; if (P.dash <= 0) { P.dash = 0; endLunge(); P.vx = MV.x * ST.spd; P.vy = MV.y * ST.spd }
  } else {
    const s = ST.spd * (P.spdT > 0 ? 1.3 : 1) * (P.slow > 0 ? .6 : 1) * (P.sw > 0 ? .94 : 1) * (P.ooc > 3 && !G.inArena ? 1.12 + .2 * has('kompas') : 1) * (P.form > 0 ? 1.12 : 1); P.slow = max(0, (P.slow || 0) - dt); const m = min(1, hypot(MV.x, MV.y)), a = 1 - exp(-32 * dt); P.vx += (MV.x * s - P.vx) * a; P.vy += (MV.y * s - P.vy) * a; if (G.wind) { P.x += G.wind[0] * dt; P.y += G.wind[1] * dt }
    P.x += P.vx * dt; P.y += P.vy * dt; W.push(P); W.keep(P, 4); if (m > .15) { P.fx = MV.x / m; P.fy = MV.y / m; P.walk += dt * 9; P.d = P.aim > 0 ? dirIdx(P.ax, P.ay) : dirIdx(P.fx, P.fy) } else if (P.aim > 0) P.d = dirIdx(P.ax, P.ay);
    if (W.F(P.x, P.y) > 8) P.safe = [P.x, P.y]; if (has('g_kola') && (P.run = (P.run || 0) + speed2(P) * dt) > 62) { P.run = 0; ring(P.x, P.y, 34, '#ff8a1f', .3, 2); puff(P.x, P.y, 8, ['#ffc53d', '#ff8a1f'], 90, .3); for (const q of near(P.x, P.y, 34)) hit(q, ST.dmg * 1.2 * has('g_kola'), { c: .3, m: 'g_kola|', s: 'g_kola' }) }
    if (G.boss && !G.boss.dead && G.boss.al > .5 && G.boss.z < 8) { const b = G.boss, dx = P.x - b.x, dy = P.y - b.y, d = hypot(dx, dy) || 1, o = b.r * .8 + 5 - d; if (o > 0) { P.x += dx / d * o; P.y += dy / d * o } }
  }
  stepAttack(dt); stepPowers(dt); if (P.echo && (P.echo.t -= dt) <= 0) { const e = P.echo.e; P.echo = null; if (!e.dead) swing(P.x - P.fx * 10, P.y - P.fy * 10 + .01, e, .5 * has('dvojnik'), 'dvojnik', 'dv|') }
}
const speed2 = o => hypot(o.vx, o.vy);
function stepShots(dt) {
  SH = SH.filter(q => {
    q.t -= dt; if (q.t <= 0) { if (q.k === 'drop') { ring(q.x, q.y, 11, '#5fd0ff', .2, 1); puff(q.x, q.y, 4, ['#a6daff', '#5fd0ff'], 50, .25); for (const e of near(q.x, q.y, 10)) { e.wet = 6; hit(e, q.d, { c: q.c, s: q.s, m: q.m }) } } return false } if (q.k === 'drop') { q.h = q.t * 300; return true }
    if (q.k === 'crown' || q.k === 'hammer') { q.age += dt; const v = q.k === 'crown' ? 300 : 290, T = q.k === 'crown' ? ST.rng / 300 + .05 : .5; if (q.age > T) { const a = atan2(P.y - q.y, P.x - q.x); if (!q.bk) { q.bk = 1; q.pierce.clear() } q.vx += (cos(a) * v * 1.2 - q.vx) * min(1, dt * 9); q.vy += (sin(a) * v * 1.2 - q.vy) * min(1, dt * 9); if (hypot(P.x - q.x, P.y - q.y) < 12) return false } }
    if (q.k === 'rocket' || q.k === 'hoop' || (q.k === 'fball' && q.tg)) { let t = q.tg; if (!t || t.dead) t = q.tg = q.k === 'fball' ? null : nearest(q.x, q.y, 160, e => !q.seen || !q.seen.has(e)); if (t) { const a = atan2(t.y - q.y, t.x - q.x); if (q.k === 'hoop') { q.vx = cos(a) * 270; q.vy = sin(a) * 270 } else { const v = q.k === 'fball' ? 270 : min(330, speed2(q) + 420 * dt), c = atan2(q.vy, q.vx); let d = (a - c + PI * 3) % TAU - PI; d = clamp(d, -9 * dt, 9 * dt); q.vx = cos(c + d) * v; q.vy = sin(c + d) * v } } else if (q.k === 'hoop') return false }
    q.x += q.vx * dt; q.y += q.vy * dt;
    for (const e of near(q.x, q.y, q.r)) {
      if (e.id === q.skip) continue; if (q.pierce) { const id = (e.link || e).id; if (q.pierce.get(id) > G.time) continue; q.pierce.set(id, G.time + 9); hit(e, q.d, { c: q.c, s: q.s, m: q.m }); continue }
      if (q.k === 'hoop') { if (q.seen.has(e)) continue; q.seen.add(e); hit(e, q.d, { c: q.c, s: q.s, m: q.m }); q.tg = null; if (--q.hops <= 0) return false; continue }
      hit(e, q.d, { c: q.c, s: q.s, m: q.m }); if (q.po) poise(e.link || e, q.po); if (q.pois && !e.dead) dot(e.link || e, ST.dmg * 2 / 3, 3, 'g_dyky', '#a8ff5c'); if (q.k === 'rocket') { ring(q.x, q.y, 14, '#ff8a1f', .25, 2); puff(q.x, q.y, 6, ['#ffc53d', '#ff8a1f'], 80, .3) } return false
    } return true
  });
  EB = EB.filter(b => {
    b.t -= dt; if (b.hom) { const a = atan2(b.vy, b.vx), g = atan2(P.y - b.y, P.x - b.x); let d = (g - a + PI * 3) % TAU - PI; d = clamp(d, -b.hom * dt, b.hom * dt); const v = speed2(b); b.vx = cos(a + d) * v; b.vy = sin(a + d) * v } if (b.ac) { b.vx *= 1 + b.ac * dt; b.vy *= 1 + b.ac * dt } if (b.curve) { const c = cos(b.curve * dt), s = sin(b.curve * dt), x = b.vx; b.vx = x * c - b.vy * s; b.vy = x * s + b.vy * c }
    b.x += b.vx * dt; b.y += b.vy * dt; if (b.t <= 0) return false; if (!P.dead && hypot(b.x - P.x, b.y - P.y) < 4.5 + b.r) { if (hurtP(b.d, b.w)) { if (b.k === 'led') P.slow = 1.5; return false } } return true
  });
  PZ = PZ.filter(z => { z.t -= dt; z.k -= dt; if (z.k <= 0) { z.k = .25; for (const e of near(z.x, z.y, z.r)) if (!(e.pz > G.time)) { e.pz = G.time + .2; hit(e, z.d * .25, { c: 0, m: 'pz|', s: z.s, crit: false }) } } return z.t > 0 });
}
function stepAllies(dt) {
  for (const a of AL) {
    a.t -= dt; a.cd -= dt; const seek = (v, r = 170) => { let t = a.tg; if (!t || t.dead) t = a.tg = nearest(a.x, a.y, r); const gx = t ? t.x : P.x, gy = t ? t.y : P.y, d = hypot(gx - a.x, gy - a.y) || 1; if (t || d > 34) { a.vx += ((gx - a.x) / d * v - a.vx) * min(1, dt * 7); a.vy += ((gy - a.y) / d * v - a.vy) * min(1, dt * 7) } else { a.vx *= .9; a.vy *= .9 } a.x += a.vx * dt; a.y += a.vy * dt; return t && d < t.r + 9 ? t : null };
    if (hypot(a.x - P.x, a.y - P.y) > 300 && a.t > 100) { a.x = P.x; a.y = P.y; a.tg = null }
    if (a.k === 'duch') { const t = seek(105); if (t && a.cd <= 0) { a.cd = .7; hit(t, ST.dmg * 1.2, { c: .4, m: 'g_vojsko|', s: 'g_vojsko' }); if (combo('einherjar')) thunder(t.x, t.y, ST.dmg * 2 * has('g_hrom'), 24, 'g_hrom|', 'g_hrom') } }
    else if (a.k === 'havran') { if (a.cd > 0) { const an = G.time * 2.2 + a.i / (2 * has('g_havrani')) * TAU, gx = P.x + cos(an) * 24, gy = P.y - 14 + sin(an) * 12; a.vx = (gx - a.x) * 7; a.vy = (gy - a.y) * 7; a.x += a.vx * dt; a.y += a.vy * dt; a.tg = null } else { const t = seek(260, 140); if (t) { a.cd = 1.1; hit(t, ST.dmg * 1.5, { c: .5, m: 'g_havrani|', s: 'g_havrani' }) } } }
    else if (a.k === 'mini') { a.roll = (a.roll || 0) + dt * 9; const t = seek(170); if (t && a.cd <= 0) { a.cd = .55; hit(t, ST.dmg * 2, { c: .6, m: 'mini|', s: 'mini' }); a.vx *= -1.2; a.vy *= -1.2; a.tg = null } }
    else if (a.k === 'chlup' || (a.k === 'klam' && combo('tricksters'))) { if (a.cd <= 0) { const t = nearest(a.x, a.y, 90); if (t && hypot(t.x - a.x, t.y - a.y) > ST.rng * .8) { a.x += (t.x - a.x) * .35; a.y += (t.y - a.y) * .35 } if (t) { a.cd = 1 / ST.as0; a.d = dirIdx(t.x - a.x, t.y - a.y); swing(a.x, a.y + .01, t, .5 * max(1, has('g_chlup')), 'g_chlup', 'cl|') } } }
    else if (a.k === 'tor') { const t = a.tg && !a.tg.dead ? a.tg : a.tg = nearest(a.x, a.y, 150); if (t) { const d = hypot(t.x - a.x, t.y - a.y) || 1; a.x += (t.x - a.x) / d * 62 * dt; a.y += (t.y - a.y) / d * 62 * dt } for (const q of near(a.x, a.y, 48)) if (!q.boss && !q.link) { const dx = a.x - q.x, dy = a.y - q.y, d = hypot(dx, dy) || 1; q.x += dx / d * 46 * dt; q.y += dy / d * 46 * dt } if (a.cd <= 0) { a.cd = .3; const f = combo('firestorm'); for (const q of near(a.x, a.y, 20)) hit(q, ST.dmg * 1.5 * .3 * (f ? 3 : 1), { c: .15, m: 'g_tornado|', s: 'g_tornado' }); puff(a.x, a.y, 3, f ? ['#ff8a1f', '#ffc53d'] : ['#edc67e', '#d19a55'], 60, .4, { up: 2 }) } }
    else if (a.k === 'dira') { for (const q of near(a.x, a.y, 90)) if (!q.boss && !q.link) { const dx = a.x - q.x, dy = a.y - q.y, d = hypot(dx, dy) || 1; q.x += dx / d * min(d, 100 * dt); q.y += dy / d * min(d, 100 * dt) } if (a.cd <= 0) { a.cd = .25; for (const q of near(a.x, a.y, 34)) hit(q, ST.dmg, { c: .1, m: 'dira|', s: 'dira' }) } }
    if (a.t <= 0 && a.k === 'klam') { ring(a.x, a.y, 44, '#5fd6b8', .35, 3); puff(a.x, a.y, 16, ['#5fd6b8', '#b9529a', '#ffffff'], 120); SND.play('boom'); for (const q of near(a.x, a.y, 44)) hit(q, ST.dmg * 4 * has('g_klam'), { c: .6, m: 'g_klam|', s: 'g_klam' }) } else if (a.t <= 0 && a.t > -1) puff(a.x, a.y, 6, '#ffffff', 40, .3);
  } AL = AL.filter(a => a.t > 0);
}

// ---------- nepřátelé ----------
function addFoe(t, x, y, o = {}) { const F = FOES[t], l = elvl(), M = MODES[R.mode], el = o.el || 0, ch = o.champ; const hp = F.hp * 4.3 * (1 + .64 * (l - 1)) * M.hp * (el ? 3 : 1) * (ch ? 11 : 1); const e = { t, x, y, vx: 0, vy: 0, kx: 0, ky: 0, r: F.r + (ch ? 3 : 0), hp, mhp: hp, dmg: F.dmg * 2.7 * (1 + .52 * (l - 1)) * (el ? 1.4 : 1) * (ch ? 1.5 : 1), s: F.s * rnd(.9, 1.1), fx: 0, fy: 1, f: 0, z: 0, al: 1, st: 'go', tm: rnd(.3, 1.2), id: ++UID, spawn: .55, dots: [], gold: F.c * .05 * R.cost * (2 / (1 + dm())) ** 1.15 * (el ? 3 : 1) * (ch ? 8 : 1), xp: F.c * .5 * dm() ** .6 * (el ? 3 : 1) * (ch ? 6 : 1), los: false, lt: random() * .3, wk: random() * 9, ...o }; E.push(e); return e }
function steer(e, tx, ty, dt) { const F = FOES[e.t], dx = tx - e.x, dy = ty - e.y, d = hypot(dx, dy) || 1; if (F.k === 'fly' || F.air || G.inArena) return [dx / d, dy / d]; if ((e.lt -= dt) <= 0) { e.lt = .35; e.los = d < 190 && W.los(e.x, e.y, tx, ty) } if (e.los || !NAV) return [dx / d, dy / d]; return W.dirTo(NAV, e.x, e.y) }
// Naráz útočí jen pár nepřátel, ostatní krouží a čekají na mezeru.
const tokMax = () => min(9, 4 + floor(R.stage / 2) + (R.mode > 1 ? 1 : 0));
function wake(e) { const c = e.camp, L1 = c ? E.filter(q => q.camp === c && q.idle) : [e]; for (const q of L1) { q.idle = 0; q.tm = rnd(.2, 1); q.wake = .5 } if (c && !c.al) { c.al = 1; SND.play('warn'); SND.heat = 1 } }
function stepFoe(e, dt) {
  const F = FOES[e.t]; let T = P; if (has('g_klam')) for (const a of AL) if (a.k === 'klam' && hypot(a.x - e.x, a.y - e.y) < 130) { T = a; break }
  const dx = T.x - e.x, dy = T.y - e.y, d = hypot(dx, dy) || 1, sp = e.s * (e.slow > 0 ? .5 : 1), look = () => { e.fx = dx / d; e.fy = dy / d }, rch = e.r + P.r + 9 + (F.rch || 0); e.tm -= dt; e.f = 0; e.wk += dt * 7; e.wake = max(0, (e.wake || 0) - dt);
  if (e.idle) { e.vx = e.vy = 0; if (d < 88 || e.hp < e.mhp) wake(e); return }
  const strike = (r, m = 1) => { if (T === P && !P.dead && hypot(P.x - e.x, P.y - e.y) < r) { if (hurtP(e.dmg * m, e.t) && e.el === 2) P.slow = 1.5 } }, free = () => G.tok < tokMax() || e.champ;
  if (e.el === 3 && (e.sk = (e.sk || 2) - dt) <= 0) { e.sk = 3; for (let i = 0; i < 4; i++)shoot(e, e.x, e.y, i / 4 * TAU + random(), 80, e.dmg * .5, 'runa') }
  const go = (k = 1) => { const [x, y] = steer(e, T.x, T.y, dt); e.vx = x * sp * k; e.vy = y * sp * k; e.fx = x; e.fy = y; e.f = floor(e.wk) % 2 };
  const circle = r => { look(); const k = d < r - 8 ? -.7 : d > r + 10 ? .8 : 0, s = e.id % 2 ? .55 : -.55; e.vx = (dx / d * k - dy / d * s) * sp; e.vy = (dy / d * k + dx / d * s) * sp; e.f = floor(e.wk) % 2 };
  if (F.k === 'melee' || F.k === 'swarm') { const q = F.k === 'swarm'; if (e.st === 'go') { if (d < 66 && !free()) circle(48 + e.id % 3 * 9); else go(); if (d < rch + (q ? 4 : 14) && free()) { e.st = 'w'; e.tm = q ? .34 : .46; G.tok += q ? .5 : 1; look() } } else if (e.st === 'w') { e.vx = e.vy = 0; e.f = 2; if (e.tm < .12) { e.vx = e.fx * (q ? 90 : 130); e.vy = e.fy * (q ? 90 : 130) } if (e.tm <= 0) { strike(rch + 7); slash(e.x, e.y - 4, atan2(e.fy, e.fx), 1.5, rch + 3, '#ff6a5a'); e.st = 'r'; e.tm = q ? .55 : .75 } } else { e.vx *= .8; e.vy *= .8; if (e.tm <= 0) e.st = 'go' } }
  else if (F.k === 'lunge') { if (e.st === 'go') { if (d < 80 && !free()) circle(68); else go(d < 70 ? .4 : 1); if (d < 78 && e.tm <= 0 && (e.los || G.inArena) && free()) { e.st = 'w'; e.tm = .55; G.tok++; look() } } else if (e.st === 'w') { e.vx = e.vy = 0; e.f = 2; if (e.tm > .2) look(); if (e.tm <= 0) { e.st = 'j'; e.tm = .34; e.done = 0 } } else if (e.st === 'j') { e.f = 2; e.vx = e.fx * 250; e.vy = e.fy * 250; e.hop = sin((1 - e.tm / .34) * PI) * 7; if (!e.done && d < e.r + P.r + 2) { e.done = 1; strike(99) } if (e.tm <= 0) { e.st = 'r'; e.tm = .8; e.hop = 0 } } else { e.vx *= .8; e.vy *= .8; if (e.tm <= 0) { e.st = 'go'; e.tm = rnd(.5, 1.3) } } }
  else if (F.k === 'shoot' || F.k === 'fly') {
    const far = F.k === 'fly' ? 80 : 98; if (F.k === 'fly') e.hop = 5 + sin(e.wk * .5) * 2; if (e.st === 'go' || e.st === 'r') { if (e.st === 'r') { e.vx *= .8; e.vy *= .8; if (e.tm <= 0) { e.st = 'go'; e.tm = rnd(.6, 1.4) } return } if (d > far || !(e.los || F.k === 'fly' || G.inArena)) go(); else circle(far - 12); if (e.tm <= 0 && d < 140 && vis(e.x, e.y, -4) && G.tokR < tokMax()) { e.st = 'w'; e.tm = .6; G.tokR++; e.b = F.burst || 1 } }
    else { look(); e.vx *= .85; e.vy *= .85; e.f = 2; if (e.tm <= 0) { const a = atan2(dy, dx); if (F.ring) for (let i = 0; i < F.ring; i++)shoot(e, e.x, e.y, a + i / F.ring * TAU, F.sp, e.dmg, F.b); else if (F.fan) for (let i = 0; i < F.fan; i++)shoot(e, e.x, e.y, a + (i - (F.fan - 1) / 2) * .28, F.sp, e.dmg, F.b); else shoot(e, e.x, e.y, a, F.sp, e.dmg, F.b); SND.play('shoot'); if (--e.b > 0) e.tm = .16; else { e.st = 'go'; e.tm = rnd(2.2, 3.4) } } }
  }
  else { if (e.st === 'go' || e.st === 'r') { e.st = 'go'; go(); if (d < 54 && e.tm <= 0) { look(); e.st = 'w'; e.tm = .95; zc(e.x + e.fx * 16, e.y + e.fy * 16, 40, .95, e.dmg, { own: e, col: '#ff4b3a', boom: 1 }) } else if (F.roar && e.tm <= -3 && d < 140) { e.st = 'roar'; e.tm = .6 } } else if (e.st === 'w') { e.vx = e.vy = 0; e.f = e.tm > .12 ? 2 : 0; if (e.tm <= 0) { e.st = 'go'; e.tm = rnd(1.4, 2.2) } } else { e.vx = e.vy = 0; e.f = 2; if (e.tm <= 0) { for (let i = 0; i < 12; i++)shoot(e, e.x, e.y, i / 12 * TAU, 66, e.dmg * .5, 'ohen'); SND.play('shoot'); e.st = 'go'; e.tm = 1 } } }
}
function stepE(dt) {
  G.tok = G.tokR = 0; for (const e of E) if (!e.dead && FOES[e.t] && (e.st === 'w' || e.st === 'j') && !(e.stun > 0)) { const k = FOES[e.t].k; if (k === 'shoot' || k === 'fly') G.tokR++; else G.tok += k === 'swarm' ? .5 : 1 }
  for (const e of E) {
    if (e.dead) continue; e.hit = max(0, (e.hit || 0) - dt); e.mark = max(0, (e.mark || 0) - dt); e.wet = max(0, (e.wet || 0) - dt); if (e.spawn > 0) { e.spawn -= dt; continue }
    if (e.link) { if (e.link.dead) e.dead = true; continue } if (e.idle && hypot(e.x - P.x, e.y - P.y) > 330) continue;
    if (e.dots.length) { e.dk = (e.dk || 0) - dt; if (e.dk <= 0) { e.dk = .3; const by = {}; for (const q of e.dots) { by[q.s] = (by[q.s] || 0) + q.dps * .3; if (random() < .4) puff(e.x, e.y, 1, q.col, 26, .35, { z: 10 }) } for (const s in by) if (!e.dead) hit(e, by[s], { c: 0, m: 'dot|', s, crit: false }) } for (const q of e.dots) q.t -= dt; e.dots = e.dots.filter(q => q.t > 0); if (e.dead) continue }
    e.slow = max(0, (e.slow || 0) - dt); e.weak = max(0, (e.weak || 0) - dt); if (e.pw > 0) e.pw -= dt;
    if (e.boss || e.fake || e.gen) { if (e.boss) { if (e.po <= 0 && !e.brk && e.z < 2 && e.al > .9 && !e.inv && !e.imm) breakGod(e, 4.2); else if (G.time - (e.poT || 0) > 3.5) e.po = min(e.mpo, e.po + 5 * dt) } if (e.brk > 0) { e.brk -= dt; e.vx = e.vy = 0; if (e.brk <= 0) { e.brk = 0; ring(e.x, e.y, 40, '#ff4b3a', .4, 3); for (const q of [P]) { const dd = hypot(q.x - e.x, q.y - e.y); if (dd < 50 && !P.dash) { const k = 260 / (dd || 1); P.vx = (q.x - e.x) * k; P.vy = (q.y - e.y) * k } } } } else if (!P.dead) e.gen.next(dt); if (!e.free) { e.x += e.vx * dt; e.y += e.vy * dt; W.keep(e, 10) } }
    else if (e.frz > 0) { e.frz -= dt; e.vx = e.vy = 0 } else if (e.stun > 0) { e.stun -= dt; e.vx = e.vy = 0; if (e.st === 'w') { e.st = 'go'; e.tm = 1 } } else if (!P.dead) stepFoe(e, dt); else e.vx = e.vy = 0;
    if (!e.boss && !e.gen) { const F = FOES[e.t]; e.x += (e.vx + e.kx) * dt; e.y += (e.vy + e.ky) * dt; if (F.k !== 'fly' && !F.air) { W.push(e); W.keep(e, 3) } const k = exp(-7 * dt); e.kx *= k; e.ky *= k; for (const q of near(e.x, e.y, 1, 1)) if (q !== e && !q.boss && !q.link && q.id > e.id) { const dx = q.x - e.x, dy = q.y - e.y, d = hypot(dx, dy) || 1, o = e.r + q.r - d; if (o > 0) { const m = q.r / (e.r + q.r); e.x -= dx / d * o * .3 * m; e.y -= dy / d * o * .3 * m; q.x += dx / d * o * .3 * (1 - m); q.y += dy / d * o * .3 * (1 - m) } } }
    if (!e.boss && !G.inArena && !e.champ && !e.totem && !e.camp && hypot(e.x - P.x, e.y - P.y) > 460) e.dead = true;
  } E = E.filter(e => !e.dead);
}

// ---------- výstražné zóny nepřátel ----------
// k: c kruh, l úsečka, k kužel, s rázová vlna, p louže, b paprsek, w vlna přes arénu
const zc = (x, y, r, t, d, o = {}) => Z.push({ k: 'c', x, y, r, t, T: t, d, col: '#ff4b3a', ...o });
function inLine(z, x, y, ex = 0) { const dx = x - z.x, dy = y - z.y, u = dx * cos(z.a) + dy * sin(z.a), v = abs(-dx * sin(z.a) + dy * cos(z.a)); return u > -4 && u < z.len && v < z.w / 2 + ex }
function zHits(z) { const x = P.x, y = P.y, ex = P.r * .45; if (z.k === 'c' || z.k === 'p') return hypot(x - z.x, y - z.y) < z.r + ex; if (z.k === 'l' || z.k === 'b') return inLine(z, x, y, ex); if (z.k === 'k') { const d = hypot(x - z.x, y - z.y); let a = (atan2(y - z.y, x - z.x) - z.a + PI * 3) % TAU - PI; return d < z.r + ex && abs(a) < z.arc / 2 } if (z.k === 'h') return ((x - z.x) * cos(z.a) + (y - z.y) * sin(z.a)) > 0; return false }
function stepZones(dt) {
  Z = Z.filter(z => {
    if (z.own && z.own.dead) return false; z.t -= dt; const w = z.w0 || (z.own && (z.own.t0 || z.own.t)) || z.w;
    if (z.k === 'p') { if (z.fnS) z.fnS(z, dt); if (z.t > 0 && !P.dash && !(z.cd > G.time) && zHits(z) && hurtP(z.d, w)) z.cd = G.time + (z.ham || z.spin || z.tor ? .9 : .45); return z.t > 0 }
    if (z.k === 's') { z.r += z.v * dt; const d = hypot(P.x - z.x, P.y - z.y); if (!z.done && abs(d - z.r) < 5 && (!z.gap || abs(((atan2(P.y - z.y, P.x - z.x) - z.ga + PI * 3) % TAU) - PI) > z.gap)) { if (hurtP(z.d, w)) z.done = 1 } return z.r < z.R }
    if (z.k === 'b') { if (z.warm > 0) { z.warm -= dt; z.t += dt; if (z.va && z.wt) z.a += z.va * dt * .15; return true } z.a += (z.va || 0) * dt; if (z.own) { z.x = z.own.x; z.y = z.own.y } if (zHits(z) && !(z.block && z.block())) hurtP(z.d, w); return z.t > 0 }
    if (z.k === 'w') { if (z.warm > 0) { z.warm -= dt; return true } z.p += z.v * dt; const u = (P.x - W.c) * cos(z.a) + (P.y - W.c) * sin(z.a), v = -(P.x - W.c) * sin(z.a) + (P.y - W.c) * cos(z.a); if (!z.done && abs(u - z.p) < 7 && abs(v - z.gp) > z.gw) { if (hurtP(z.d, w)) z.done = 1 } return z.p < W.R + 10 }
    if (z.t <= 0) { if (z.hitf ? z.hitf() : zHits(z)) { if (!z.block || !z.block()) hurtP(z.d, w) } if (z.fn) z.fn(z); if (z.k === 'c') { ring(z.x, z.y, z.r, z.col, .3, 3); puff(z.x, z.y, z.boom ? 14 : 7, [z.col, '#ffffff'], z.boom ? 120 : 60, .4, { z: 1 }); if (z.boom) { SND.play('boom'); shake(3.5) } else SND.play('hit', 2) } else if (!z.quiet) { SND.play('hit', 5); shake(2) } z.live = .12; FXZ.push(z); return false } return true
  }); for (const z of FXZ) z.live -= dt; FXZ = FXZ.filter(z => z.live > 0);
}
let FXZ = [];

// ---------- tábory, hordy a šampioni ----------
function spawnCamp(c) {
  c.on = 1; const F = BIOMES[W.biome].foes; let b = (84 + c.tier * 40) * min(2.6, dm() ** .55), n = 0; const put = (t, el) => { for (let i = 0; i < 14; i++) { const a = random() * TAU, r = 14 + random() * 38, x = c.x + cos(a) * r, y = c.y + sin(a) * r; if (W.F(x, y) > 6) { addFoe(t, x, y, { el, camp: c, idle: 1, spawn: 0, fx: cos(a), fy: sin(a) }); n++; return 1 } } };
  if (c.tier === 2) { put(F[4], dm() > 2.2 && random() < .4 ? 1 + floor(random() * 3) : 0); b -= FOES[F[4]].c * .7 } if (c.tier) for (let i = 0; i < (dm() > 2.5 ? 2 : 1); i++) { put(pick(F.slice(0, 4)), 1 + floor(random() * 3)); b -= 20 } while (b > 3 && n < 20) { const o = F.slice(0, 4).filter(t => FOES[t].c <= b + 3); if (!o.length) break; const t = pick(o); put(t); b -= FOES[t].c } c.n = n;
}
function stepDirector(dt) {
  const D = G.dir; if (G.inArena || !D || P.dead) return; const k = dm(), age = R.t - R.t0; let fight = 0;
  for (const c of W.camps) { if (c.done) continue; const d = hypot(c.x - P.x, c.y - P.y); if (!c.on) { if (d < 300) spawnCamp(c); continue } const l = E.reduce((a, e) => a + (e.camp === c && !e.dead ? 1 : 0), 0); if (c.al && l) fight = 1; if (!l && c.n) { c.done = 1; R.camps++; const g = 8 * R.cost * (2 / (1 + dm())) ** .4 * (1 + c.tier * .5) * (1 + .12 * has('mesec')); R.gold += g; num(c.x, c.y - 26, '+' + round(g), '#ffcb3f', 2); SND.play('clear'); ring(c.x, c.y, 60, '#73cc4e', .6, 3); fury(12); if (has('lotos')) heal(ST.maxhp * .15 * has('lotos')); if (!S.seen.camp && !G.demo && !G.fast) { S.seen.camp = 1; UI.hint(L('Tábor je čistý. Strážená bedna je teď zadarmo.', 'Camp cleared. The guarded chest is free now.')) } } }
  SND.heat = fight || E.some(e => !e.idle && !e.dead && hypot(e.x - P.x, e.y - P.y) < 150) ? 1 : 0;
  // občasní tuláci
  D.cr += dt * (.7 + .8 * k); D.t -= dt; if (D.t <= 0) { D.t = rnd(5, 9); const F = BIOMES[W.biome].foes, act = E.filter(e => !e.idle).length; if (act < 26) { const t = pick(F.slice(0, 4)), c = FOES[t].c, n = clamp(floor(D.cr / c), 0, 4); const s = n && ringSpot(); if (s) for (let i = 0; i < n; i++) { const x = s[0] + rnd(-20, 20), y = s[1] + rnd(-20, 20); if (W.F(x, y) > 4) { addFoe(t, x, y); D.cr -= c } } } }
  // horda přijde, když se zdržuješ
  if ((D.hord -= dt) <= 0) { D.hord = max(38, 80 - age / 12); const s = ringSpot(130, 180); if (s) { const F = BIOMES[W.biome].foes; let b = 60 * k ** .6 * (1 + age / 700), n = 0; if (!G.demo) UI.toast(L('Blíží se horda!', 'A horde is coming!'), 'd_elite'); SND.play('god'); if (b > 110) { addFoe(F[4], s[0], s[1], { el: k > 2.5 ? 1 + floor(random() * 3) : 0 }); b -= 45 } while (b > 3 && n++ < 20) { const t = pick(F.slice(0, 4)), x = s[0] + rnd(-46, 46), y = s[1] + rnd(-46, 46); if (W.F(x, y) > 4) { addFoe(t, x, y, { spawn: rnd(.5, 1.6) }); b -= FOES[t].c } else b -= 2 } } else D.hord = 4 }
  if (G.champ && (G.champ.t -= dt) <= 0) { const g = G.champ.g; G.champ = null; const s = ringSpot(); if (s) { const b = Object.keys(BIOMES).find(b => BIOMES[b].gods.includes(g)); const e = addFoe(BIOMES[b].foes[4], s[0], s[1], { champ: g }); UI.champ(e, g); SND.play('god') } else G.champ = { t: 2, g } }
  if ((G.navT -= dt) <= 0) { G.navT = .3; W.nav(P.x, P.y, NAV) }
}
function ringSpot(a = 125, b = 190) { for (let i = 0; i < 40; i++) { const t = random() * TAU, d = rnd(a, b), x = P.x + cos(t) * d, y = P.y + sin(t) * d; if (W.F(x, y) > 8) { const n = W.nn, q = NAV[floor(y / NAVC) * n + floor(x / NAVC)]; if (q > 0 && q < 32) return [x, y] } } return null }

// ---------- bedny, svatyně, oltáře: otevírají se tlačítkem ----------
const price = o => { const c = OBJ[o.k].cost; if (!c || (has('klic') && c0(o.k) && (R.paid + 1) % max(2, 5 - has('klic')) === 0)) return 0; return round(c * R.cost * (o.k === 'nahoda' ? 1.4 ** (o.n || 0) : 1)) };
const c0 = k => k === 'chest0' || k === 'chest1' || k === 'chest2' || k === 'chest3';
function kotelItem(o) { const r = ITEMS[o.item].r, L1 = Object.keys(R.items).filter(k => ITEMS[k].r === r && k !== o.item && R.items[k] > 0); return L1.length ? pick(L1) : null }
const blocked = o => o.k === 'chest3' && !o.camp.done ? 1 : o.k === 'kotel' && !Object.keys(R.items).some(k => k !== o.item && ITEMS[k].r === ITEMS[o.item].r) ? 2 : price(o) > R.gold ? 3 : 0;
function stepObjs(dt) {
  G.act = null; let bd = 1e9; if (G.portT > 0) { G.portT -= dt; return } for (const o of W.objs) { if (o.done) continue; const d = hypot(o.x - P.x, o.y + (o.k === 'oltar' ? 14 : 4) - P.y); if (d < 150 || (has('kompas') && c0(o.k))) o.seen = 1; if (d < (o.k === 'oltar' ? 40 : 32) && d < bd && !P.dead && !(o.cd > G.time) && !(o.k === 'chest3' && !o.camp.done)) { bd = d; G.act = o } }
}
function doAct() { const o = G.act; if (!o || P.dead) return false; if (blocked(o)) { SND.play('empty'); G.actNo = .4; return false } R.gold -= price(o); use(o); return true }
function use(o) {
  const x = o.x, y = o.y + 8; if (c0(o.k)) {
    SND.play('door'); if (o.k !== 'chest3') R.paid++; o.done = 1; o.open = 1; puff(x, y, 14, ['#ffcb3f', '#ffffff'], 90, .6, { up: 2 }); const t = o.camp ? o.camp.tier : 0, roll = () => o.k === 'chest0' ? rollItem() : o.k === 'chest3' ? rollItem([.2, .65, 1.4][t]) : o.k === 'chest1' ? pick(pool(random() < .2 ? 2 : 1)) : pick(pool(2)); const q = roll(); let ks = has('kostka');
    if (ks) { const opts = [q]; for (let i = 0; i < 40 && opts.length < min(4, 1 + ks); i++) { const z = pick(pool(ITEMS[q].r)); if (!opts.includes(z)) opts.push(z) } grant(opts, 1) } else grant([q]);
    if (has('g_kopie') && luck(1 - .8 ** has('g_kopie'))) { num(x, y - 26, '×2', '#5fd6b8', 2); grant([q]) } if (combo('chaosgod') && luck(.08)) grant([pick(Object.keys(ITEMS).filter(k => ITEMS[k].g))])
  }
  else if (o.k === 'nahoda') { o.n = (o.n || 0) + 1; o.cd = G.time + .5; if (random() < .42) { o.w = (o.w || 0) + 1; SND.play('clear'); if (o.w >= 2) o.done = 1; grant([rollItem(.35)]) } else { SND.play('empty'); puff(x, y - 14, 10, '#8d89a2', 50); num(x, y - 34, L('NIC', 'NOPE'), '#c7b8e8', 2) } }
  else if (o.k === 'krev') { o.done = 1; P.hp = max(1, P.hp * .5); G.flash = .2; const g = 60 * R.cost; R.gold += g; num(x, y - 30, '+' + round(g), '#ffcb3f', 2); SND.play('coin'); SND.play('hurt'); puff(x, y - 8, 20, ['#c92f3f', '#ffcb3f'], 110) }
  else if (o.k === 'totem') { o.done = 1; SND.play('god'); shake(4); const F = BIOMES[W.biome].foes; o.n = 0; for (let i = 0; i < 7 + min(8, R.stage); i++) { const a = i / 7 * TAU, rr = 50 + 14 * floor(i / 7), ex = o.x + cos(a) * rr, ey = o.y + sin(a) * rr; if (W.F(ex, ey) > 4) { addFoe(i % 7 === 3 ? F[3] : F[i % 2], ex, ey, { totem: o, spawn: .8, el: i === 0 ? 3 : 0 }); o.n++ } } if (!o.n) grant([rollItem(.6)]) }
  else if (o.k === 'kotel') { const k = kotelItem(o); if (!k) return; if (!--R.items[k]) delete R.items[k]; calc(); if (k === 'g_havrani') ravens(); o.cd = G.time + .5; SND.play('freeze'); puff(x, y - 12, 14, ['#ff7af0', '#ffffff'], 80, .6, { up: 2 }); grant([o.item]) }
  else if (o.k === 'oltar') { const ot = W.objs.find(q => q.k === 'oltar' && q !== o); UI.wipe(() => enterArena(o.god, ot && ot.god)); o.done = 1 }
  else if (o.k === 'portal') { o.done = 1; UI.wipe(() => { R.stage++; startMap() }) } else if (o.k === 'trun') { o.done = 1; endRun(true) }
}
function stepDrops(dt) {
  if (G.loot && (G.loot.t -= dt) <= 0) { const l = G.loot.L; G.loot = null; grant(l); if (R.stage % 3 === 2) UI.hint(L('Portál vede do smyčky. Trůn run ukončí výhrou.', 'The portal leads to the loop. The throne ends the run as a win.')) }
  DR = DR.filter(q => { q.t += dt; if (q.z > 0 || q.vz > 0) { q.vz -= 330 * dt; q.z = max(0, q.z + q.vz * dt); q.x += q.vx * dt; q.y += q.vy * dt; if (W.F(q.x, q.y) < 8) W.keep(q, 8); if (q.z === 0) { q.vz = q.vz < -60 ? -q.vz * .35 : 0; q.vx *= .4; q.vy *= .4 } } if (q.t > .55 && !P.dead) { const d = hypot(q.x - P.x, q.y - P.y); if (d < 15) { grant([q.k]); return false } if (d < 46) { q.x += (P.x - q.x) * dt * 6; q.y += (P.y - q.y) * dt * 6 } } return true });
  CO = CO.filter(c => { c.t += dt; if (c.t < .25) return true; const d = hypot(P.x - c.x, P.y - c.y) || 1, v = 120 + c.t * 420; c.x += (P.x - c.x) / d * v * dt; c.y += (P.y - c.y) / d * v * dt; if (d < 9 || c.t > 3) { SND.play('coin'); return false } return true });
}

// ---------- konec a výzvy ----------
function endRun(win) { S.run = null; S.bm[R.mode] = max(S.bm[R.mode], R.stage + 1); if (!win) S.fall = { m: R.stage + 1, k: R.last || '', o: R.mode, h: R.hero }; if (win) { S.wins++; S.wm[R.mode]++; feat('win'); S.bestT = S.bestT ? min(S.bestT, R.t) : R.t } S.best = max(S.best, R.stage + 1); save(); UI.end(win); if (!G.fast) Net.push() }
function feat(k) { if (G.demo || G.fast || S.un[k]) return; S.un[k] = 1; save(); const it = Object.keys(ITEMS).find(i => ITEMS[i].un === k), h = Object.keys(HEROES).find(i => HEROES[i].un === k); UI.toast(FEATS[k].n + (it ? L('. Odemčeno: ', '. Unlocked: ') + ITEMS[it].n : h ? L('. Odemčeno: ', '. Unlocked: ') + HEROES[h].n : ''), it || 'd_boss') }

// ---------- krok ----------
function step(dt) {
  G.time += dt; if (!P.dead) R.t += dt; regrid(); stepP(dt); stepE(dt); regrid(); stepShots(dt); stepAllies(dt); stepZones(dt); stepDirector(dt); stepObjs(dt); stepDrops(dt); SH.length > 320 && SH.splice(0, SH.length - 320);
  if (P.dead && G.deadT > 0 && (G.deadT -= dt) <= 0) { if (G.demo) startDemo(); else endRun(false) }
}
function fxStep(dt) {
  PT = PT.filter(p => { p.t -= dt; p.x += p.vx * dt; p.y += p.vy * dt; p.vz -= 190 * dt; p.z += p.vz * dt; if (p.z < 0) { p.z = 0; p.vz *= -.4; p.vx *= .6; p.vy *= .6 } return p.t > 0 });
  RG = RG.filter(r => (r.t -= dt) > 0); SL = SL.filter(s => (s.t -= dt) > 0); BO = BO.filter(b => (b.t -= dt) > 0); NM = NM.filter(n => { n.t -= dt; n.y -= 24 * dt; return n.t > 0 }); G.shake = max(0, G.shake - dt * 22); G.flash = max(0, G.flash - dt); G.flash2 = max(0, G.flash2 - dt);
}
