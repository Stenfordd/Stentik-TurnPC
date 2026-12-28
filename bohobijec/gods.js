// BOHOBIJEC – souboje s bohy. Každý bůh je generátor: yield = počkej do dalšího kroku.
const toP = e => { const dx = P.x - e.x, dy = P.y - e.y, d = hypot(dx, dy) || 1; return [dx / d, dy / d, d] }, angP = e => atan2(P.y - e.y, P.x - e.x);
const mad = e => e.hp < e.mhp * .5;
function face(e) { const [x, y] = toP(e); e.fx = x; e.fy = y }
function* wt(e, t, look) { while (t > 0) { if (look) face(e); t -= yield } }
function* walk(e, x, y, v, T = 3, near0 = 6) { while (T > 0) { const dx = x - e.x, dy = y - e.y, d = hypot(dx, dy); if (d < near0) break; e.vx = dx / d * v; e.vy = dy / d * v; e.fx = dx / d; e.fy = dy / d; e.f = floor(G.time * 6) % 2; T -= yield } e.vx = e.vy = 0; e.f = 0 }
function* chase(e, v, T, stop = 46) { while (T > 0) { const [x, y, d] = toP(e); if (d < stop) break; e.vx = x * v; e.vy = y * v; e.fx = x; e.fy = y; e.f = floor(G.time * 6) % 2; T -= yield } e.vx = e.vy = 0; e.f = 0 }
function touch(e, m = 1) { if (e.z < 8 && !P.dead && hypot(P.x - e.x, P.y - e.y) < e.r + P.r) hurtP(e.dmg * m, e.t0 || e.t) }
const hint0 = (x, y, a, len, w, t, col = '#ff4b3a') => Z.push({ k: 'l', x, y, a, len, w, t, T: t, d: 0, col, hitf: () => false, quiet: 1 });
const line = (x, y, a, len, w, t, d, o = {}) => Z.push({ k: 'l', x, y, a, len, w, t, T: t, d, col: '#ff4b3a', ...o });
const cone = (e, a, r, arc, t, d, col) => Z.push({ k: 'k', x: e.x, y: e.y, a, r, arc, t, T: t, d, col: col || '#ff4b3a', own: e });
const fan = (e, a, n, sp, v, k, m = .7, o) => { for (let i = 0; i < n; i++)shoot(e, e.x, e.y, a + (i - (n - 1) / 2) * sp, v, e.dmg * m, k, o); SND.play('shoot') };
const ringB = (e, n, v, k, m = .7, o0 = random() * TAU, o) => { for (let i = 0; i < n; i++)shoot(e, e.x, e.y, o0 + i / n * TAU, v, e.dmg * m, k, o); SND.play('shoot') };
const shock = (e, x, y, v, R, m = .9, col = '#fffbe8') => Z.push({ k: 's', x, y, r: 6, v, R, t: 9, T: 9, d: e.dmg * m, col, w0: e.t0 || e.t });
function* dash(e, a, v, T, each) { e.f = 2; while (T > 0) { e.vx = cos(a) * v; e.vy = sin(a) * v; e.fx = cos(a); e.fy = sin(a); touch(e); if (each) each(); T -= yield } e.vx = e.vy = 0; e.f = 0 }
function* leap(e, r, T, fin) { const x0 = e.x, y0 = e.y; e.f = 2; SND.play('launch'); const z = { k: 'c', x: P.x, y: P.y, r, t: T, T, d: e.dmg * 1.2, col: '#ff4b3a', own: e, boom: 1 }; Z.push(z); let t = 0; e.free = 1; while (t < T) { t += yield; const k = min(1, t / T); if (k < .55) { z.x = P.x; z.y = P.y; const o = { x: z.x, y: z.y }; W.keep(o, 8); z.x = o.x; z.y = o.y } e.x = x0 + (z.x - x0) * k; e.y = y0 + (z.y - y0) * k; e.z = sin(k * PI) * 90 } e.z = 0; e.free = 0; e.f = 0; if (fin) fin() }
function fake(e, x, y, gen) { const q = { t: e.t0 || e.t, skin: e.skin, fake: 1, nocount: 1, x, y, vx: 0, vy: 0, kx: 0, ky: 0, r: e.r, hp: 1, mhp: 1, dmg: e.dmg, s: e.s, fx: 0, fy: 1, f: 0, z: 0, al: 1, id: ++UID, spawn: .35, dots: [], own: e }; q.gen = gen(q); E.push(q); puff(x, y, 10, [GODS[q.t].col, '#ffffff'], 70); return q }
function fakePop(e) { if (e.dead) return; e.dead = true; puff(e.x, e.y, 18, [GODS[e.t].col, '#ffffff'], 90); SND.play('block'); num(e.x, e.y - 34, 'HA HA', '#5fd6b8', 1); for (let i = -1; i <= 1; i++)shoot(e, e.x, e.y, angP(e) + i * .3, 95, e.dmg * .5, 'dyka') }
const clearF = e => { for (const q of E) if (q.fake && q.own === e && !q.dead) { q.dead = true; puff(q.x, q.y, 10, '#ffffff', 60) } };
const arenaPt = (r, a = random() * TAU) => [W.c + cos(a) * r, W.c + sin(a) * r];
function behindPillar(e) { for (const p of W.props) { if (p.k !== 'obelisk') continue; const dx = P.x - e.x, dy = P.y - e.y, d = hypot(dx, dy) || 1, u = ((p.x - e.x) * dx + (p.y - e.y) * dy) / d, v = abs((p.x - e.x) * dy - (p.y - e.y) * dx) / d; if (u > 0 && u < d && v < 12) return true } return false }

// Nápřah: posledních pár desetin bůh zlatě svítí. Když ho v tu chvíli hráč prorazí výpadem, vrátí true.
function* wind(e, t, look) { e.par = 0; e.f = 2; let w = 0; while (t > 0) { if (look && t > .3) face(e); if (t < .42 && !w) { w = 1; e.pw = t + .06; SND.play('warn') } t -= yield; if (e.par) { e.pw = 0; e.f = 0; yield* reel(e); return true } } e.pw = 0; e.f = 0; return false }
function* reel(e, t = 1.5) { e.par = 0; e.vx = e.vy = 0; e.f = 0; e.weak = t; yield* wt(e, t) }
// sek do kužele, jde odrazit
function* cut(e, r, arc, t, m = 1, col) { face(e); const a = angP(e); cone(e, a, r, arc, t, e.dmg * m, col); const p = yield* wind(e, t); if (!p) { slash(e.x, e.y - 6, a, arc, r, '#ff6a5a'); yield* wt(e, .06) } return p }
function* orb(e, r, t, m = 1, col) { zc(e.x, e.y, r, t, e.dmg * m, { own: e, col: col || '#ff4b3a', boom: 1 }); return yield* wind(e, t) }
const BOSS = {
  // Anubis: řetěz seků kosou (každý jde odrazit), duše, mumie ze sarkofágů a vážení srdce
  *anubis(e) {
    while (true) {
      yield* chase(e, e.s * 1.4, 2, 50); let p = 0; for (let i = 0; i < (mad(e) ? 4 : 3) && !p; i++) { p = i === 2 ? yield* orb(e, 58, .75, 1.2) : yield* cut(e, 72, 2.1, i ? .52 : .7); if (!p) yield* chase(e, e.s * 2.4, .28, 34) } if (!p) yield* wt(e, 1, 1);
      e.f = 2; for (let i = 0; i < (mad(e) ? 4 : 3); i++) { ringB(e, 11, 58, 'duse', .6, i * .28, { curve: i % 2 ? .45 : -.45 }); yield* wt(e, .7, 1) } e.f = 0; yield* wt(e, .8, 1);
      if (E.length < 8) { SND.play('door'); for (let i = 0; i < (mad(e) ? 4 : 3); i++) { const [x, y] = arenaPt(92, PI / 4 + i * PI / 2); addFoe('mumie', x, y, { gold: 0, xp: 2, spawn: 1 }) } } yield* chase(e, e.s, 1.2);
      yield* walk(e, W.c, W.c, e.s * 2.4, 2); e.f = 2; let a = random() * TAU; for (let i = 0; i < (mad(e) ? 5 : 3); i++) { const t = (mad(e) ? 1.1 : 1.45) - i * .04; Z.push({ k: 'h', x: W.c, y: W.c, a, t, T: t, d: e.dmg * 1.3, col: '#ffcb3f', own: e }); yield* wt(e, t + .1); a += PI + rnd(-.8, .8) } e.f = 0; yield* wt(e, 1.6, 1);
    }
  },
  // Ra: dokud kolem něj krouží slunce, je nezranitelný. Rozbij je a spadne na zem
  *ra(e) {
    const suns = n => { for (let i = 0; i < n; i++) { const q = { t: 'slunce', own: e, nocount: 1, x: e.x, y: e.y, vx: 0, vy: 0, kx: 0, ky: 0, r: 9, hp: e.mhp * .035, mhp: e.mhp * .035, dmg: 0, fx: 0, fy: 1, f: 0, z: 0, al: 1, id: ++UID, spawn: .5, dots: [], free: 1, a: i / n * TAU }; q.gen = (function* () { let r = 10; while (true) { const dt = yield; r = min(62, r + 60 * dt); q.a += dt * .9; q.x = e.x + cos(q.a) * r; q.y = e.y + sin(q.a) * r } })(); E.push(q) } };
    if (e.fell) yield* BOSS.raG(e); e.fell = 1;
    while (true) {
      yield* walk(e, W.c, W.c, 80, 2.5); e.f = 2; e.imm = 1; suns(mad(e) ? 4 : 3); SND.play('god'); if (!S.seen.ra) { S.seen.ra = 1; UI.hint(L('Ra je nezranitelný, dokud svítí jeho slunce. Rozbij je.', 'Ra is immune while his suns burn. Smash them.')) } let T = 15, k = 1.2, k2 = 0;
      const n = 2, v = (random() < .5 ? 1 : -1) * (mad(e) ? .62 : .5); for (let i = 0; i < n; i++)Z.push({ k: 'b', x: e.x, y: e.y, a: angP(e) + PI / 2 + i * PI, len: 170, w: 8, va: v, warm: 1, t: 15, T: 15, d: e.dmg, col: '#ffb42e', own: e }); while (T > 0 && E.some(q => q.t === 'slunce' && !q.dead)) { const dt = yield; T -= dt; if ((k -= dt) <= 0) { k = 1.5; fan(e, angP(e), 3, .4, 70, 'ohen', .6) } } Z = Z.filter(z => z.own !== e); e.imm = 0;
      if (T > 0) { e.f = 0; breakGod(e, 4.6); yield } else {
        for (const q of E) if (q.t === 'slunce') q.dead = true; e.f = 2; SND.play('god'); UI.hint(L('Schovej se za obelisk!', 'Hide behind an obelisk!')); Z.push({ k: 'z', x: e.x, y: e.y, t: 2.6, T: 2.6, d: e.dmg * 2.2, col: '#fff3a0', own: e, hitf: () => !behindPillar(e), fn: () => { G.flash2 = .25; shake(6); SND.play('boom') } }); yield* wt(e, 2.8); e.f = 0; yield* wt(e, 2, 1) }
    }
  },
  // po pádu Ra bojuje chvíli na zemi
  *raG(e) { for (let j = 0; j < 2; j++) { for (let i = 0; i < (mad(e) ? 7 : 5); i++) { zc(P.x + P.vx * .3, P.y + P.vy * .3, 21, .85, e.dmg, { own: e, col: '#ff9a2f', fn: z => Z.push({ k: 'p', x: z.x, y: z.y, r: 14, t: 2.4, T: 2.4, d: e.dmg * .5, col: '#ff8a1f', w0: 'ra' }) }); yield* wt(e, .34, 1) } yield* chase(e, 95, 1.6, 40); if (!(yield* orb(e, 54, .8, 1.2, '#ff9a2f'))) { fan(e, angP(e), 7, .2, 88, 'ohen', .6); yield* wt(e, 1, 1) } } },
  // Set: vítr, tornáda, trojitý výpad (každý jde odrazit) a výbuch zpod písku
  *set(e) {
    let w0 = 0; const wnd = () => { if (G.time > w0) { w0 = G.time + 4; const a = random() * TAU; G.wind = [cos(a) * 18, sin(a) * 18] } };
    while (true) {
      wnd(); let p = 0; for (let i = 0; i < 3 && !p; i++) { const a = angP(e), t = mad(e) ? .5 : .66; face(e); Z.push({ k: 'l', x: e.x, y: e.y, a, len: 165, w: 24, t, T: t, d: 0, col: '#ff4b3a', hitf: () => false, quiet: 1, own: e }); p = yield* wind(e, t); if (!p) yield* dash(e, a, 430, .36) } if (!p) yield* wt(e, 1.2, 1);
      wnd(); e.f = 2; SND.play('launch'); for (let i = 0; i < (mad(e) ? 4 : 3); i++) { const a = angP(e) + (i - 1) * 1.1; Z.push({ k: 'p', x: e.x, y: e.y, r: 13, t: 6, T: 6, d: e.dmg * .6, col: '#edc67e', tor: 1, vx: cos(a) * 60, vy: sin(a) * 60, w0: 'set', fnS(z, dt) { const b = atan2(P.y - z.y, P.x - z.x); z.vx += cos(b) * 55 * dt; z.vy += sin(b) * 55 * dt; const s = hypot(z.vx, z.vy); if (s > 60) { z.vx *= 60 / s; z.vy *= 60 / s } z.x += z.vx * dt; z.y += z.vy * dt } }) } yield* wt(e, .8, 1); e.f = 0; yield* chase(e, e.s * 1.3, 1.6, 40); p = yield* cut(e, 64, 1.9, .62); if (!p) p = yield* cut(e, 64, 1.9, .5); if (!p) yield* wt(e, 1, 1);
      for (let j = 0; j < (mad(e) ? 2 : 1); j++) { wnd(); e.inv = 1; puff(e.x, e.y, 20, ['#edc67e', '#a06a3c'], 90); let T = 1.7; while (T > 0) { const [x, y, d] = toP(e), v = min(135, d * 5); e.vx = x * v; e.vy = y * v; e.al = 0; puff(e.x, e.y, 1, ['#edc67e', '#d19a55'], 30, .4); T -= yield } e.vx = e.vy = 0; zc(e.x, e.y, 38, .6, e.dmg * 1.3, { col: '#ff4b3a', boom: 1, w: 'set' }); yield* wt(e, .6); e.inv = 0; e.al = 1; ringB(e, mad(e) ? 14 : 10, 70, 'pisek', .6); yield* wt(e, 1.5, 1) }
    }
  },
  // Thor: vrh kladiva. Prorazíš-li letící kladivo výpadem, vrátí se mu do hlavy. Bez kladiva je zranitelný
  *thor(e) {
    if (!S.seen.thor) { S.seen.thor = 1; UI.hint(L('Letící kladivo jde odpálit výpadem zpátky.', 'You can lunge into the flying hammer to send it back.')) }
    while (true) {
      for (let i = 0; i < (mad(e) ? 3 : 2); i++) { const a = angP(e); hint0(e.x, e.y, a, 175, 22, .7); e.f = 2; face(e); yield* wt(e, .7); let out = 1, bk = 0; e.noham = 1; e.f = 0; const h = { k: 'p', x: e.x, y: e.y, r: 10, t: 9, T: 9, d: e.dmg, col: '#5fd0ff', ham: 1, w0: 'thor', own: e, keep: 1, fnS(z, dt) { if (out > 0 && !bk) { out -= dt * 1.5; z.x += cos(a) * 240 * dt * min(1, out * 2.2 + .15); z.y += sin(a) * 240 * dt * min(1, out * 2.2 + .15) } else { const b = atan2(e.y - z.y, e.x - z.x), v = bk ? 520 : 210; z.x += cos(b) * v * dt; z.y += sin(b) * v * dt; if (hypot(e.x - z.x, e.y - z.y) < 14) { z.t = 0; if (bk) { poise(e, 45); hit(e, pd() * ST.ld * 1.6, { c: .5, s: 'lunge' }); e.par = 1; shake(6); SND.play('boom'); ring(e.x, e.y - 8, 40, '#5fd0ff', .4, 3) } } } }, reflect(z) { bk = 1; z.d = 0; z.cd = 1e9; fury(18); G.slow = .3; G.stop = .06; ring(z.x, z.y, 26, '#ffcb3f', .4, 3); num(z.x, z.y - 26, L('ZPĚT!', 'BACK!').replace('Ě', 'E'), '#ffcb3f', 2); SND.play('perf') } }; e.par = 0; Z.push(h); SND.play('arrow'); while (h.t > 0) { face(e); e.weak = .3; const d = hypot(P.x - e.x, P.y - e.y); e.vx = e.vy = 0; if (d > 60 && out < 0) { const [x, y] = toP(e); e.vx = x * 30; e.vy = y * 30 } yield } e.vx = e.vy = 0; e.noham = 0; if (e.par) yield* reel(e, 1.8); else yield* wt(e, .25) } yield* wt(e, .5, 1);
      yield* chase(e, e.s * 1.7, 1.6, 42); let p = yield* cut(e, 60, 2, .66); if (!p) p = yield* cut(e, 60, 2, .5); if (!p) p = yield* orb(e, 62, .85, 1.3, '#5fd0ff'); if (!p) { shock(e, e.x, e.y, 120, 190); yield* wt(e, 1.1, 1) }
      for (let i = 0; i < 2; i++) { yield* leap(e, 38, .95, () => { shock(e, e.x, e.y, 115, 190) }); yield* wt(e, .9, 1) }
      yield* walk(e, W.c, W.c, 90, 1.6); e.f = 2; for (let j = 0; j < (mad(e) ? 4 : 3); j++) { const a = random() * PI, off = random() * 50; for (let i = -3; i <= 3; i++) { const o = i * 50 + off; line(W.c - sin(a) * o - cos(a) * 160, W.c + cos(a) * o - sin(a) * 160, a, 320, 16, 1.05, e.dmg, { col: '#5fd0ff', own: e, quiet: i !== 0, fn: i ? null : () => { SND.play('thunder'); G.flash2 = .08 } }) } yield* wt(e, mad(e) ? .9 : 1.15) } e.f = 0; e.weak = 1.6; yield* wt(e, 1.6);
    }
  },
  // Loki: jen pravý má stín. Trefíš-li ho, podvod praskne. Bodnutí do zad jde odrazit
  *loki(e) {
    if (!S.seen.loki) { S.seen.loki = 1; UI.hint(L('Jen pravý Loki má stín.', 'Only the real Loki casts a shadow.')) }
    const thrower = function* (q) { let t = rnd(.6, 1.2); while (true) { face(q); t -= yield; if (t <= 0) { q.f = 2; fan(q, angP(q), 3, .24, 84, 'dyka', .6); t = rnd(1.6, 2.3); yield* wt(q, .25); q.f = 0 } } };
    while (true) {
      puff(e.x, e.y, 20, ['#5fd6b8', '#b9529a'], 100); const a0 = random() * TAU, n = mad(e) ? 6 : 5, me = floor(random() * n); for (let i = 0; i < n; i++) { const [x, y] = arenaPt(84, a0 + i / n * TAU); if (i === me) { e.x = x; e.y = y } else fake(e, x, y, thrower) } let T = 9, h0 = e.hp, g = thrower(e); while (T > 0 && e.hp > h0 - e.mhp * .008) { const dt = yield; T -= dt; g.next(dt) } clearF(e); e.f = 0; if (T > 0) { num(e.x, e.y - 44, L('MÁM TĚ!', 'GOT YOU!').replace('Á', 'A').replace('Ě', 'E'), '#ffcb3f', 2); poise(e, 22); yield* reel(e, 2.2) } else yield* wt(e, .4, 1);
      let p = 0; for (let i = 0; i < (mad(e) ? 5 : 3) && !p; i++) { puff(e.x, e.y, 12, ['#5fd6b8', '#ffffff'], 80); e.al = 0; yield* wt(e, .35); const a = atan2(P.fy, P.fx) + PI + rnd(-.5, .5), o = { x: P.x + cos(a) * 32, y: P.y + sin(a) * 32 }; W.keep(o, 12); e.x = o.x; e.y = o.y; e.al = 1; puff(e.x, e.y, 10, '#5fd6b8', 60); p = yield* cut(e, 54, 1.7, mad(e) ? .5 : .62, 1.1); if (!p) yield* wt(e, .3, 1) } if (!p) yield* wt(e, 1.2, 1);
      yield* walk(e, W.c, W.c, 90, 1.5); e.f = 2; for (let i = 0; i < (mad(e) ? 13 : 8); i++) { const a = random() * PI, x = P.x + rnd(-14, 14), y = P.y + rnd(-14, 14); line(x - cos(a) * 220, y - sin(a) * 220, a, 440, 11, .9, e.dmg, { col: '#5fd6b8', own: e, quiet: i % 2 }); yield* wt(e, mad(e) ? .24 : .34) } e.f = 0; yield* wt(e, 1.6, 1);
    }
  },
  // Odin: oštěpy zůstanou zapíchnuté v zemi a výpadem je hodíš zpátky
  *odin(e) {
    if (!S.seen.odin) { S.seen.odin = 1; UI.hint(L('Zapíchnuté oštěpy jdou výpadem hodit zpátky na Odina.', 'Lunge into the stuck spears to throw them back at Odin.')) }
    const stick = (x, y) => { const o = { x, y }; W.keep(o, 14); if (Z.filter(z => z.spo).length < 7) Z.push({ k: 'p', x: o.x, y: o.y, r: 0, t: 9, T: 9, d: 0, cd: 1e9, col: '#7dfff0', spo: 1, own: e, keep: 1, reflect(z) { z.t = 0; fury(8); const a = atan2(e.y - z.y, e.x - z.x); SH.push({ k: 'spear', x: z.x, y: z.y, vx: cos(a) * 520, vy: sin(a) * 520, r: 10, d: pd() * ST.ld * 1.5, t: .8, c: .5, s: 'lunge', m: '', po: 11, tg: e }); ring(z.x, z.y, 20, '#7dfff0', .3, 3); SND.play('arrow'); G.stop = .04 } }) };
    while (true) {
      e.f = 2; for (let i = 0; i < (mad(e) ? 7 : 5); i++) { const a = angP(e) + (i ? rnd(-.16, .16) : 0), d = clamp(hypot(P.x - e.x, P.y - e.y) + 24, 50, 170); line(e.x, e.y, a, 300, 13, .75, e.dmg * 1.1, { col: '#7dfff0', own: e, fn: z => { SND.play('arrow'); stick(z.x + cos(a) * d, z.y + sin(a) * d) } }); yield* wt(e, mad(e) ? .3 : .42, 1) } e.f = 0; yield* wt(e, 1, 1);
      yield* chase(e, e.s * 2, 1.8, 44); let p = yield* cut(e, 78, 1.2, .7, 1.1, '#7dfff0'); if (!p) p = yield* cut(e, 78, 1.2, .5, 1.1, '#7dfff0'); if (!p) p = yield* orb(e, 60, .8, 1.2, '#7dfff0'); if (!p) yield* wt(e, 1, 1);
      for (const s of mad(e) ? [-1, 0, 1] : [-1, 1]) shoot(e, e.x, e.y, angP(e) + s, 86, e.dmg * .7, 'havran', { hom: 1.4, t: 6, r: 5 }); SND.play('launch'); yield* wt(e, .8, 1);
      yield* walk(e, W.c, W.c, 90, 1.6); e.f = 2; for (let j = 0; j < (mad(e) ? 4 : 3); j++) { const l1 = [0, 1, 2, 3, 4, 5], o = random() * TAU; l1.splice(floor(random() * 6), 1); l1.splice(floor(random() * 5), mad(e) ? 0 : 1); const t = mad(e) ? 1.35 : 1.6; for (const i of l1) Z.push({ k: 'k', x: W.c, y: W.c, a: o + i * TAU / 6, r: W.R, arc: TAU / 6 - .03, t, T: t, d: e.dmg * 1.2, col: '#7dfff0', own: e, quiet: i, rune: 1 }); yield* wt(e, t + .15) } e.f = 0; e.weak = 1.8; yield* wt(e, 1.8, 1);
    }
  },
  // Wukong: komba tyčí, roztočená tyč (proleť skrz), klony, skoky a proměna v jiného boha
  *wukong(e) {
    const lung = function* (q) { yield* wt(q, rnd(.3, 1.2), 1); while (true) { const a = angP(q); hint0(q.x, q.y, a, 120, 16, .6); q.f = 2; q.fx = cos(a); q.fy = sin(a); yield* wt(q, .6); yield* dash(q, a, 350, .32); yield* wt(q, rnd(1.1, 1.8), 1) } };
    while (true) {
      if (mad(e) && (e.chg || 0) < 2) { e.chg = (e.chg || 0) + 1; const o = R.gods.filter(g => g !== 'wukong' && g !== 'drak' && g !== 'loki' && g !== 'ra'), g = o.length ? pick(o) : pick(['thor', 'anubis', 'odin', 'nezha', 'set']); clearF(e); Z = []; SND.play('god'); UI.hint(L('Wukong se proměnil: ', 'Wukong transformed: ') + GODS[g].n); puff(e.x, e.y, 40, ['#ffd84a', '#ffffff'], 130, .8); e.skin = g; const G1 = BOSS[g](e); let T = 11; while (T > 0) { const dt = yield; T -= dt; G1.next(dt) } while (e.z > 1) { G1.next(yield) } e.skin = null; e.noham = 0; e.inv = 0; e.al = 1; e.free = 0; e.f = 0; e.pw = 0; e.vx = e.vy = 0; G.wind = null; Z = Z.filter(z => z.k !== 'p'); puff(e.x, e.y, 40, ['#ffd84a', '#ffffff'], 130, .8); yield* wt(e, .8, 1) }
      yield* chase(e, e.s * 1.4, 1.4, 42); let p = yield* cut(e, 66, 1.9, .58); if (!p) p = yield* cut(e, 66, 1.9, .46); if (!p) p = yield* orb(e, 64, .72, 1.3, '#ffcb3f'); if (!p) yield* wt(e, .9, 1);
      face(e); const n = mad(e) ? 2 : 1, a0 = angP(e) + PI, dr = random() < .5 ? 1 : -1; e.f = 2; for (let i = 0; i < n; i++)Z.push({ k: 'b', x: e.x, y: e.y, a: a0 + i * PI, len: 175, w: 11, va: dr * 2.3, warm: .85, t: 3, T: 3, d: e.dmg * 1.1, col: '#ffcb3f', own: e, staff: 1 }); yield* wt(e, 3.9); e.f = 0; e.weak = 1.3; yield* wt(e, 1.3, 1);
      for (let i = 0; i < (mad(e) ? 4 : 3); i++) { const [x, y] = arenaPt(80); fake(e, x, y, lung) } const l1 = lung(e); let T = 5.5, h0 = e.hp; while (T > 0 && e.hp > h0 - e.mhp * .1) { const dt = yield; T -= dt; l1.next(dt) } e.vx = e.vy = 0; clearF(e); e.f = 0; yield* wt(e, .7, 1);
      for (let i = 0; i < 3; i++)yield* leap(e, 32, mad(e) ? .72 : .9, i === 2 ? () => shock(e, e.x, e.y, 120, 190) : null); e.weak = 1.4; yield* wt(e, 1.4, 1);
    }
  },
  // Nezha: souboj na výpady. Každý jeho průlet jde odrazit, jinak po něm hoří zem
  *nezha(e) {
    while (true) {
      let p = 0; for (let i = 0; i < (mad(e) ? 6 : 4) && !p; i++) { const a = angP(e), t = mad(e) ? .46 : .6; face(e); Z.push({ k: 'l', x: e.x, y: e.y, a, len: 180, w: 18, t, T: t, d: 0, col: '#ff8a1f', hitf: () => false, quiet: 1, own: e }); p = yield* wind(e, t); if (!p) { let l1 = 0; yield* dash(e, a, 430, .4, () => { if (++l1 % 4 === 0) Z.push({ k: 'p', x: e.x, y: e.y, r: 9, t: 2.4, T: 2.4, d: e.dmg * .5, col: '#ff8a1f', w0: 'nezha' }) }) } } if (!p) { e.weak = 1.6; yield* wt(e, 1.6, 1) }
      e.f = 2; for (let j = 0; j < 2; j++) { for (let i = 0; i < 6; i++)shoot(e, e.x, e.y, i / 6 * TAU + j * .5, 120, e.dmg * .7, 'obruc', { curve: j % 2 ? 1.35 : -1.35, r: 6, t: 4.2 }); SND.play('arrow'); yield* wt(e, .9, 1) } e.f = 0; yield* chase(e, e.s * 1.2, 1.4, 38);
      p = 0; for (let i = 0; i < 3 && !p; i++) { const a = angP(e); if (mad(e)) for (const o of [-.95, .95]) cone(e, a + o, 84, .6, .55, e.dmg, '#ff8a1f'); p = yield* cut(e, 84, .7, .55, 1, '#ff8a1f'); if (!p) yield* chase(e, e.s * 1.6, .3, 30) } if (!p) yield* wt(e, .8, 1);
      yield* walk(e, W.c, W.c, 130, 1.4); e.f = 2; let T = mad(e) ? 3.6 : 2.8, k = 0, a = random() * TAU; while (T > 0) { const dt = yield; T -= dt; k -= dt; if (k <= 0) { k = .16; a += .32; for (let i = 0; i < 3; i++)shoot(e, e.x, e.y, a + i / 3 * TAU, 68, e.dmg * .6, 'ohen'); SND.play('shoot') } } e.f = 0; e.weak = 1.5; yield* wt(e, 1.5, 1);
    }
  },
  // Ao Guang: když mine, zaryje se hlavou do země. Tělo jde sekat pořád
  *drak(e) {
    e.free = 1; let a = atan2(e.y - W.c, e.x - W.c), dr = 1, dt0 = 0; const body = () => drakMove(e), go = function* (T, f, v = .8) { while (T > 0) { a += dr * v * dt0; const gx = W.c + cos(a) * 118, gy = W.c + sin(a) * 118, dx = gx - e.x, dy = gy - e.y, d = hypot(dx, dy) || 1, s = min(d * 6, 150); e.fx = dx / d; e.fy = dy / d; e.x += dx / d * s * dt0; e.y += dy / d * s * dt0; body(); dt0 = yield; T -= dt0; if (f) f(dt0) } };
    if (!S.seen.drak) { S.seen.drak = 1; UI.hint(L('Uhni střemhlavému útoku a drak se zaryje do země. Pak do něj bušíš.', 'Avoid the dive and the dragon gets stuck in the ground. Then go to town on him.')) }
    while (true) {
      let k = .8; yield* go(3.6, dt => { if ((k -= dt) <= 0) { k = mad(e) ? .55 : .8; e.f = 2; fan(e, angP(e), 3, .28, 88, 'voda', .6) } else if (k < .3) e.f = 0 }); dr *= -1;
      for (let i = 0; i < (mad(e) ? 3 : 2); i++) { const b = angP(e), len = min(300, hypot(P.x - e.x, P.y - e.y) + 26); e.fx = cos(b); e.fy = sin(b); Z.push({ k: 'l', x: e.x, y: e.y, a: b, len, w: 32, t: .85, T: .85, d: 0, col: '#72c9a0', hitf: () => false, quiet: 1, own: e }); SND.play('warn'); let p = yield* wind(e, .85); if (p) continue; let l1 = 0; e.f = 2; SND.play('launch'); while (l1 < len) { const dt = yield, s = 330 * dt; e.x += cos(b) * s; e.y += sin(b) * s; l1 += s; touch(e, 1.2); body() } W.keep(e, 14); shake(5); SND.play('boom'); puff(e.x, e.y, 24, ['#bfb8a3', '#72c9a0'], 120); ring(e.x, e.y, 34, '#72c9a0', .4, 3); e.f = 0; e.weak = 2.3; yield* wt(e, 2.3); a = atan2(e.y - W.c, e.x - W.c); yield* go(.8) }
      const w0 = mad(e) ? 5 : 3; for (let i = 0; i < w0; i++) { const b = random() * TAU; Z.push({ k: 'w', a: b, p: -W.R - 6, v: mad(e) ? 100 : 84, gp: rnd(-70, 70), gw: 24, warm: .8, t: 9, T: 9, d: e.dmg, col: '#5fd0ff', w0: 'drak' }); SND.play('dash'); yield* go(mad(e) ? 1.2 : 1.7) } yield* go(.6);
      for (let i = 0; i < (mad(e) ? 18 : 12); i++) { const q = i % 3 === 0 ? [P.x, P.y] : arenaPt(sqrt(random()) * (W.R - 14)); zc(q[0], q[1], 17, .85, e.dmg, { col: '#5fd0ff', own: e }); yield* go(.18) } yield* go(.8);
    }
  },
};
function drakBody(e) { e.hist = []; e.segs = []; for (let i = 0; i < 9; i++) { const s = { t: 'dseg', link: e, i, x: e.x, y: e.y, r: 11 - i * .6, hp: 1, mhp: 1, z: 0, al: 1, spawn: 1.3, id: ++UID, dots: [], fx: 0, fy: 1 }; e.segs.push(s); E.push(s) } }
function drakMove(e) { const H = e.hist, l = H[0]; if (!l || hypot(l[0] - e.x, l[1] - e.y) > 2) H.unshift([e.x, e.y]); if (H.length > 130) H.pop(); e.segs.forEach((s, i) => { const q = H[min(H.length - 1, 9 + i * 7)]; if (q) { s.x = q[0]; s.y = q[1] }  }) }

// ---------- autopilot: ukázka v menu a testy vyvážení ----------
const BOT = { t: 0, goal: null, nav: null, re: .12, skill: .6, altarAt: 330 };
function danger(x, y, h = .22) { for (const b of EB) { const bx = b.x + b.vx * h * .5, by = b.y + b.vy * h * .5; if (hypot(bx - x, by - y) < 11 + b.r || hypot(b.x - x, b.y - y) < 10) return 1 } const sx = P.x, sy = P.y; P.x = x; P.y = y; let r = 0; for (const z of Z) { if (z.k === 's') { if (abs(hypot(x - z.x, y - z.y) - z.r) < z.v * h) r = 1 } else if (z.k === 'w') { const u = (x - W.c) * cos(z.a) + (y - W.c) * sin(z.a), v = -(x - W.c) * sin(z.a) + (y - W.c) * cos(z.a); if (!(z.warm > 0) && u > z.p - 4 && u - z.p < z.v * h && abs(v - z.gp) > z.gw) r = 1 } else if (z.d > 0 && (z.k === 'p' || z.k === 'b' ? !(z.warm > .1) : z.t < h) && (z.hitf ? z.hitf() : zHits(z))) r = 1 } P.x = sx; P.y = sy; if (r) return r; for (const e of E) if (!e.dead && e.spawn <= 0 && !e.link && !(e.stun > 0)) { const d = hypot(e.x - x, e.y - y); if ((e.st === 'w' && e.tm < h && d < e.r + 22 && FOES[e.t]) || (e.st === 'j' && d < e.r + 16) || (e.boss && e.vx ** 2 + e.vy ** 2 > 40000 && d < 60)) return 1 } return 0 }
function bot(dt) {
  if (P.dead) return; if (G.act && BOT.goal === G.act && !blocked(G.act)) { MV.x = MV.y = 0; doAct(); BOT.goal = null; return } BOT.t -= dt; if (BOT.t > 0) return; BOT.t = BOT.re; const sk = random() < BOT.skill, aim = t => { const dx = t.x - P.x, dy = t.y - P.y, d = hypot(dx, dy) || 1; MV.x = dx / d; MV.y = dy / d }; let gx = 0, gy = 0;
  // paráda, úhyb výpadem nebo odpálení
  if (sk && P.lc > 0 && !P.dash) { const b = G.boss; if (b && b.pw > 0 && hypot(b.x - P.x, b.y - P.y) < ST.ldist) { aim(b); lunge(); return } const z = Z.find(z => (z.ham || z.spo) && !z.ref && hypot(z.x - P.x, z.y - P.y) < (z.ham ? 46 : 70)); if (z && (z.ham || !danger(P.x, P.y))) { aim(z); lunge(); return } const f = near(P.x, P.y, 70).find(e => e.st === 'w' && FOES[e.t] && e.tm < .3); if (f && (P.lc > 1 || danger(P.x, P.y))) { aim(f); lunge(); return } if (danger(P.x, P.y)) { let q = null; for (let i = 0; i < 12; i++) { const a = i / 12 * TAU, x = P.x + cos(a) * ST.ldist, y = P.y + sin(a) * ST.ldist, s = random() * .3 - danger(x, y, .4) * 2 - (W.F(x, y) < 8 ? 2 : 0); if (!q || s > q.s) q = { s, a } } MV.x = cos(q.a); MV.y = sin(q.a); lunge(); return } }
  let t = null, bd = 1e9; for (const e of near(P.x, P.y, G.inArena ? 400 : 125)) { if (e.imm) continue; const d = hypot(e.x - P.x, e.y - P.y) - (e.t === 'slunce' ? 60 : 0) + (e.boss ? 0 : G.inArena ? 0 : 0); if (d < bd) { bd = d; t = e } }
  if (t && !DR.length) {
    const d = hypot(t.x - P.x, t.y - P.y), rr = ST.rng * .7 + t.r * .6; if (P.lc > 1 && d > rr + 12 && d < ST.ldist + 8 && random() < .35) { aim(t); lunge(); return }
    let q = null; for (let i = 0; i < 17; i++) { const a = i / 16 * TAU, l1 = i < 16 ? 26 : 0, x = P.x + cos(a) * l1, y = P.y + sin(a) * l1; let s = -abs(hypot(t.x - x, t.y - y) - rr) / 40 - danger(x, y, .6) * 1.7 * BOT.skill - danger(x, y, .2) * BOT.skill - (W.F(x, y) < 6 ? 1.5 : 0); for (const z of Z) if (z.k === 'z' && G.boss) { const e = G.boss, p = W.props.filter(p => p.k === 'obelisk').map(p => [p.x + (p.x - e.x) * .28, p.y + (p.y - e.y) * .28]).sort((u, v) => hypot(u[0] - P.x, u[1] - P.y) - hypot(v[0] - P.x, v[1] - P.y))[0]; if (p) s = -hypot(x - p[0], y - p[1]) / 20 } if (!q || s > q.s) q = { s, a, l1 } } MV.x = q.l1 ? cos(q.a) : 0; MV.y = q.l1 ? sin(q.a) : 0; if (!G.inArena && !W.los(P.x, P.y, t.x, t.y) && NAV) { const D = W.nav(t.x, t.y);[MV.x, MV.y] = W.dirTo(D, P.x, P.y) } return
  }
  let g = BOT.goal; const age = R.t - R.t0, oy = o => o.y + (o.k === 'oltar' ? 28 : 12); if (DR.length) { gx = DR[0].x - P.x; gy = DR[0].y - P.y; BOT.goal = null } else {
    if (!g || g.done || (!g.tmp && !W.objs.includes(g) && !W.camps.includes(g)) || (!g.tmp && g.k && blocked(g)) || random() < .006) {
      const D = W.nav(P.x, P.y), n = W.nn, dist = o => D[floor(oy(o) / NAVC) * n + floor(o.x / NAVC)]; let c = W.objs.filter(o => !o.done && (c0(o.k) || (o.k === 'nahoda' && R.gold > R.cost * 50) || (o.k === 'totem' && P.hp > ST.maxhp * .8) || o.k === 'portal') && !blocked(o) && !(o.cd > G.time) && dist(o) >= 0); if (!G.inArena && P.hp > ST.maxhp * .55) c.push(...W.camps.filter(q => !q.done && dist(q) >= 0)); if (!G.inArena && (age > BOT.altarAt || !c.length) && P.hp > ST.maxhp * .7) c = W.objs.filter(o => o.k === 'oltar'); c.sort((a, b) => dist(a) - dist(b)); g = BOT.goal = c[0] || null; if (!g) g = BOT.goal = { x: P.x, y: P.y, tmp: 1, k: 'x' }; BOT.nav = W.nav(g.x, oy(g))
    }
    const d = hypot(g.x - P.x, oy(g) - P.y); if (g.tmp) { if (random() < .05) BOT.goal = null } else if (d > 26) [gx, gy] = W.dirTo(BOT.nav, P.x, P.y); else if (d > 8) { gx = g.x - P.x; gy = oy(g) - P.y } else if (g.tier !== undefined && g.on) BOT.goal = null
  } const m = hypot(gx, gy) || 1; gx /= m; gy /= m; const o = { x: P.x + gx * 14, y: P.y + gy * 14 }; if (W.F(o.x, o.y) < 6) { W.keep(o, 12); W.keep(o, 12); gx = o.x - P.x; gy = o.y - P.y } const h = hypot(gx, gy); if (h < .1) { MV.x = MV.y = 0 } else { MV.x = gx / h; MV.y = gy / h }
}
