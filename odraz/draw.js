// ODRAZ – vykreslení scény
let ICE = null, T0 = 0;
function layout() {
  const dpr = window.devicePixelRatio || 1, cw = innerWidth, ch = innerHeight, sc = max(1, floor(min(cw * dpr / 188, ch * dpr / 345)));
  PXC = sc / dpr; VW = ceil(cw / PXC); VH = ceil(ch / PXC); cv.width = VW; cv.height = VH; cv.style.width = VW * PXC + 'px'; cv.style.height = VH * PXC + 'px';
  const hud = ceil(58 / PXC), foot = ceil(34 / PXC) + 8, oldW = AW, oldH = AH; AW = clamp(VW - 18, 168, 204); if (AW % 2) AW--; const free = VH - hud - WALLH - foot; AH = clamp(free, 190, 312);
  OX = floor((VW - AW) / 2); OY = hud + WALLH + max(0, floor((free - AH) / 2));
  const st = document.documentElement.style; st.setProperty('--aw', (AW + 14) * PXC + 'px'); st.setProperty('--ht', max(0, (OY - WALLH) * PXC - 58) + 'px'); st.setProperty('--fb', (OY + AH + 8) * PXC + 'px'); st.setProperty('--at', OY * PXC + 'px'); st.setProperty('--ah', AH * PXC + 'px');
  if (R && FLOOR) { FLOOR = paintRoom(wi(), R.seed + R.room * 77, AW, AH); const kx = AW / oldW, ky = AH / oldH; for (const o of OB) { o.x = o.u * AW; o.y = o.w * AH } for (const a of [E, B, PR, [P], DOORSX]) for (const o of a) { o.x *= kx; if (o.y) o.y *= ky } if (DOORSX.length) UI.doors() }
}
const DCOL = { item: '#ffcb3f', elite: '#ff4b3a', heal: '#ff85a9', dupl: '#58a2f0', boss: '#c566dc' };
const HN = { panda: 'panda', porc: 'porc', arma: 'arma' };
function shadow(x, y, r, a = .34) { X.globalAlpha = a; pdisc(x, y + 1, r, r * .5, '#0a0519'); X.globalAlpha = 1 }
function drawFoe(e) {
  if (e.spawn > 0) { const k = clamp(1 - e.spawn / .9, 0, 1); pring(e.x, e.y, e.r * (1.7 - k * .7), FOES[e.t].col, 1, 2); X.globalAlpha = .25 + k * .4; pdisc(e.x, e.y, e.r * k, e.r * k * .6, FOES[e.t].col); X.globalAlpha = 1; return }
  const n = e.t === 'red' ? (e.st === 'dash' ? 'red_r' : 'red_s') : e.t, fr = ATLAS[n][2].length / 16; let f = e.t === 'red' && e.st === 'dash' ? dirIdx(e.fx, e.fy) * 8 + floor(((e.roll || 0) / TAU * 8) % 8) : min(e.f, fr - 1) * 8 + dirIdx(e.fx, e.fy);
  const y = e.y + (e.t === 'red' && e.st === 'dash' ? e.r * .5 : e.r * .45) - e.z - (e.hop || 0), x = e.x + (e.st === 'fuse' || e.st === 'w' && e.t === 'golem' ? rnd(-1, 1) : 0) + (e.st === 'dizzy' ? sin(G.time * 9) * 1.5 : 0);
  if (e.al < 1) X.globalAlpha = e.al;
  if (e.el) for (const [a, b] of [[-1, 0], [1, 0], [0, -1], [0, 1]]) spr(n, f, x + a, y + b, GOLD);
  spr(n, f, x, y, e.hit > 0 ? WHITE : IMG); if (e.frz > 0) { X.globalAlpha = .55; spr(n, f, x, y, ICE); X.globalAlpha = 1 } X.globalAlpha = 1;
  if (e.sh > 0) { X.globalAlpha = .8; pring(e.x, e.y - 7, e.r + 6 + sin(G.time * 6), '#a6daff'); X.globalAlpha = 1 }
  const top = y - ATLAS[n][3] + 1; if (e.stun > 0 || e.st === 'dizzy') for (let i = 0; i < 3; i++) { const a = G.time * 6 + i * TAU / 3; px(x + cos(a) * e.r, top + sin(a) * 3, 2, 2, '#ffcb3f') }
  if (!e.boss && e.hp < e.mhp) { const w = 14, hx0 = round(e.x - w / 2), hy = round(top - 2); px(hx0 - 1, hy - 1, w + 2, 4, '#160d28'); px(hx0, hy, max(1, round(w * e.hp / e.mhp)), 2, e.el ? '#ffcb3f' : '#ee5a4a') }
}
function drawHero() {
  if (P.dead) return; const h = HN[R.hero], sp = speed(P), sc = P.r / 8, aim = AIM.live; if (P.bl && P.inv > 0 && floor(performance.now() / 60) % 2) return;
  const d = aim ? dirIdx(AIM.dx, AIM.dy) : P.d, ball = P.fly && sp > 60, n = h + (ball ? '_r' : '_s'), f = ball ? P.d * 8 + floor((P.roll / TAU * 8) % 8) : (aim ? 2 : floor(G.time * 1.8) % 2) * 8 + d; const q = P.sq > 0 && !ball ? .12 : 0;
  if (ball && P.b >= SMASH) { glow(P.x, P.y - 6, 14 + min(10, P.b * 1.5) + sin(G.time * 20), HEAT(P.b), .6); pring(P.x, P.y - 6, P.r + 5, HEAT(P.b), 1, 2) }
  if (has('titan')) { for (const [a, b] of [[-1, 0], [1, 0], [0, -1], [0, 1]]) spr(n, f, P.x + a, P.y + 5 * sc + b, GOLD, sc, sc) }
  spr(n, f, P.x, P.y + (ball ? 4 : 5) * sc, P.hurt > 0 ? WHITE : IMG, sc * (1 + q), sc * (1 - q));
  if (P.bub > 0) { X.globalAlpha = .85; pring(P.x, P.y - 6 * sc, 14 * sc + sin(G.time * 5), '#a6daff'); X.globalAlpha = 1 }
  if (has('zrcadlo') && P.fly && P.lt < .35 + .15 * has('zrcadlo')) pring(P.x, P.y - 5, P.r + 8, '#b9ecfb', 1, 2);
}
function drawAim() {
  const { pts, hit, b } = path(P.x, P.y, AIM.dx, AIM.dy, P.r, ST.look, 420 + 60 * has('hlava')), off = (performance.now() / 40) % 7; let c = -off;
  for (let i = 0; i < pts.length; i++) { c += 2; if (c >= 7) { c -= 7; const [x, y, k] = pts[i], s = i < pts.length * .8 ? 2 : 1; px(x - s / 2 - .5, y - 5 - s / 2 - .5, s + 1, s + 1, '#160d28'); px(x - s / 2, y - 5 - s / 2, s, s, P.ch < 1 ? '#8475a6' : HEAT(k)) } }
  const e = pts[pts.length - 1]; if (hit) { const a = performance.now() / 300, r = hit.r + 5; for (let i = 0; i < 4; i++) { const t = a + i * PI / 2; pline(hit.x + cos(t) * r, hit.y - 5 + sin(t) * r, hit.x + cos(t + .5) * r, hit.y - 5 + sin(t + .5) * r, HEAT(b), 2) } if (b > 0) ptext('×' + (1 + min(b, ST.cap) * ST.step).toFixed(1).replace('.', ','), hit.x, hit.y - hit.r * 2 - 14, HEAT(b), 2) } else pring(e[0], e[1] - 5, P.r, HEAT(e[2]), 1, 2);
}
function drawDoors() {
  for (const d of DOORSX) { const x = round(d.x), c = DCOL[d.k], t = G.time * 3; px(x - 17, -WALLH, 34, WALLH, '#160d28'); px(x - 16, -WALLH + 1, 32, WALLH - 1, c); px(x - 14, -WALLH + 3, 28, WALLH - 3, '#1b1036'); X.globalAlpha = .25 + .12 * sin(t); px(x - 14, -8, 28, 8, c); X.globalAlpha = .16 + .08 * sin(t); px(x - 14, -16, 28, 8, c); X.globalAlpha = 1; glow(x, 4, 24, c, .4 + .15 * sin(t)); for (let i = 0; i < 3; i++) { const y = 12 + ((t * 5 + i * 8) % 24); X.globalAlpha = 1 - y / 40; pline(x - 4, y + 4, x, y, c, 2); pline(x + 4, y + 4, x, y, c, 2) } X.globalAlpha = 1; spr('i_' + DOORS[d.k].i, 0, x, -3 + round(sin(t)) * .8) }
}
const BCOL = { spore: ['#ffb08a', '#d43d52'], orb: ['#ffd0ff', '#c566dc'], bone: ['#f0ffd8', '#6fc23a'], crown: ['#fff3a0', '#e67a35'], arrow: ['#fffbe8', '#b0764c'] };
function draw(rdt) {
  X.setTransform(1, 0, 0, 1, 0, 0); X.imageSmoothingEnabled = false; X.globalAlpha = 1; if (!FLOOR || !P) { X.fillStyle = '#162a2c'; X.fillRect(0, 0, VW, VH); return }
  const w = wi(), sk = S.set.shake && !RM ? min(G.shake, 7) : 0, sx = round(rnd(-1, 1) * sk * .6), sy = round(rnd(-1, 1) * sk * .6); X.fillStyle = PAL[w].out; X.fillRect(0, 0, VW, VH); X.drawImage(FLOOR, sx, sy); X.translate(OX + sx, OY + sy);
  // pochodně
  const fc = [['#ffc53d', '#ff8a1f'], ['#7dfff0', '#3591a8'], ['#ffc53d', '#dd4417']][w]; for (const k of [.05, .5, .95]) { if (DOORSX.some(d => abs(d.x - AW * k) < 26)) continue; const x = round(AW * k), n = performance.now() / 90 + k * 9; px(x - 1, -13, 3, 7, '#331b1c'); px(x - 2, -14, 5, 2, '#59302a'); const h = 5 + round(sin(n) + sin(n * 2.3)); px(x - 2, -14 - h + 2, 5, h - 1, fc[1]); px(x - 1, -14 - h, 3, h, fc[0]); px(x, -15, 1, 2, '#fffdf5'); glow(x, -12, 24 + round(sin(n)), fc[1], .42) }
  drawDoors();
  for (const z of Z) { const k = 1 - z.t / z.T, c = z.fire || '#ff4b3a'; X.globalAlpha = .16 + .1 * k; pdisc(z.x, z.y, z.r, z.r, c); X.globalAlpha = .3; pdisc(z.x, z.y, z.r * k, z.r * k, c); X.globalAlpha = 1; pring(z.x, z.y, z.r, c, 1, k > .7 ? 0 : 3) }
  for (const h of HOLES) { const r = 13 * min(1, h.t * 3, (2.4 - h.t) * 6); glow(h.x, h.y, 34, '#8a4dff', .5); for (let i = 0; i < 3; i++) { const q = r + 5 + i * 6; X.globalAlpha = .8 - i * .22; pring(h.x, h.y, q + sin(G.time * 9 + i) * 2, i ? '#8a4dff' : '#ff7af0', 1, 3 + i) } X.globalAlpha = 1; pdisc(h.x, h.y, r, r, '#05030c') }
  // stíny
  for (const o of OB) shadow(o.x, o.y + 4, o.r ? o.r + 3 : 14, .4); for (const e of E) if (e.spawn <= 0) shadow(e.x, e.y + e.r * .45, e.r * (1 - min(.5, e.z / 300)) + 1, .34 * e.al); if (!P.dead) shadow(P.x, P.y + 5, P.r + 1);
  for (const e of E) { if (e.path) { let c = -(performance.now() / 30 % 6); for (const [x, y] of e.path) { c += 2; if (c >= 6) { c -= 6; px(x - 1, y - 6, 3, 3, '#ff4b3a') } } } if (e.t === 'archer' && e.st === 'aim' && e.frz <= 0) { X.globalAlpha = .35 + .5 * (1 - e.tm / .8); pline(e.x + e.fx * 10, e.y - 5 + e.fy * 10, e.x + e.fx * 200, e.y - 5 + e.fy * 200, e.tm < .22 ? '#ffffff' : '#ff4b3a', 1, 3); X.globalAlpha = 1 } if (e.t === 'knight' && e.st === 'w') pline(e.x + e.fx * 12, e.y + e.fy * 12, e.x + e.fx * 70, e.y + e.fy * 70, '#ff4b3a', 1, 3) }
  if (AIM.live && !P.dead) drawAim();
  // sprajty podle hloubky
  const L = []; for (const o of OB) L.push([o.y, 0, o]); for (const e of E) L.push([e.y + (e.z > 20 ? 400 : 0), 1, e]); L.push([P.y, 2]); for (const q of PR) L.push([q.y, 3, q]);
  const no = has('orbit') && 1 + has('orbit'); for (let i = 0; i < no; i++) { const a = P.orb + i / no * TAU; L.push([P.y + sin(a) * 25, 4, a]) }
  L.sort((a, b) => a[0] - b[0]);
  for (const [, k, o] of L) {
    if (k === 0) o.k === 'bumper' ? spr('bumper', o.f > 0 ? 1 : 0, o.x, o.y + 6) : spr(o.k + w, 0, o.x, o.y + (o.k === 'block' ? 3 : 4)); else if (k === 1) drawFoe(o); else if (k === 2) drawHero();
    else if (k === 4) { const x = P.x + cos(o) * 25, y = P.y + sin(o) * 25; if (!P.dead) { shadow(x, y + 3, 4); spr('orb', 0, x, y - 2) } }
    else { const a = atan2(o.vy, o.vx); if (o.k === 'mini') { shadow(o.x, o.y + 2, 5); spr('mini', floor((o.roll / TAU * 8) % 8), o.x, o.y + 3) } else if (o.k === 'echo') { X.globalAlpha = .55; spr(HN[R.hero] + '_r', dirIdx(o.vx, o.vy) * 8 + floor((o.roll / TAU * 8) % 8), o.x, o.y + 4, DARK); X.globalAlpha = 1 } else if (o.k === 'rocket') { glow(o.x, o.y - 5, 8, '#ff8a1f', .6); pline(o.x - cos(a) * 5, o.y - 5 - sin(a) * 5, o.x + cos(a) * 3, o.y - 5 + sin(a) * 3, '#160d28', 5); pline(o.x - cos(a) * 4, o.y - 5 - sin(a) * 4, o.x + cos(a) * 2, o.y - 5 + sin(a) * 2, '#ee5a4a', 3); px(o.x + cos(a) * 3 - 1, o.y - 6 + sin(a) * 3, 2, 2, '#fffdf5') } else { const c = o.k === 'refl' ? '#b9ecfb' : o.k === 'spine' ? '#f3dcb6' : '#dde5ee'; pline(o.x - cos(a) * 5, o.y - 5 - sin(a) * 5, o.x + cos(a) * 3, o.y - 5 + sin(a) * 3, '#160d28', 3); pline(o.x - cos(a) * 4, o.y - 5 - sin(a) * 4, o.x + cos(a) * 2, o.y - 5 + sin(a) * 2, c, o.k === 'refl' ? 2 : 1) } }
  }
  for (const b of B) { const [c, d] = BCOL[b.k], y = b.y - 4; if (b.k === 'arrow') { const v = speed(b), ux = b.vx / v, uy = b.vy / v; pline(b.x - ux * 9, y - uy * 9, b.x + ux * 3, y + uy * 3, '#160d28', 3); pline(b.x - ux * 8, y - uy * 8, b.x, y, d); px(b.x + ux * 2 - 1, y + uy * 2 - 1, 2, 2, c) } else { glow(b.x, y, 7, d, .55); pdisc(b.x, y, 4, 4, '#160d28'); pdisc(b.x, y, 3, 3, d); pdisc(b.x, y - .5, 1.8, 1.8, c) } }
  for (const p of PT) px(p.x - p.s / 2, p.y - p.z - p.s / 2, p.s, p.s, p.c);
  for (const r of RG) { const k = 1 - r.t / r.T; X.globalAlpha = 1 - k * k; pring(r.x, r.y, r.r * (.35 + .65 * (1 - (1 - k) ** 2)), r.c, r.w) } X.globalAlpha = 1;
  for (const b of BO) for (let i = 1; i < b.p.length; i++) { pline(...b.p[i - 1], ...b.p[i], b.c, b.t > .08 ? 3 : 1); if (b.t > .08) pline(...b.p[i - 1], ...b.p[i], '#ffffff') }
  if (!P.dead && !G.demo) {
    const n = ST.ch, bx = round(P.x - n * 2.5), by = round(P.y + 9 * P.r / 8 + (P.nope > 0 ? rnd(-1, 1) : 0)); if (G.phase === 'fight') { px(bx - 1, by - 1, n * 5 + 1, 5, '#160d28'); for (let i = 0; i < n; i++) { px(bx + i * 5, by, 4, 3, P.nope > 0 ? '#8a1b36' : '#3f3b5c'); if (i < P.ch) px(bx + i * 5, by, 4, 3, '#ffcb3f'); else if (i === P.ch) px(bx + i * 5, by, round(4 * P.rt), 3, '#b8641b') } }
    if (AIM.live && G.phase === 'fight') { const k = G.focus / ST.focus; px(bx - 1, by + 5, n * 5 + 1, 3, '#160d28'); px(bx, by + 6, round((n * 5 - 1) * k), 1, k < .3 ? '#ff4b3a' : '#7dfff0') }
  }
  if (P.fly && P.b > 0 && !P.dead) ptext('×' + mult().toFixed(1).replace('.', ','), P.x, P.y - 27 * P.r / 8, HEAT(P.b), P.b > 3 ? 2 : 1);
  for (const n of NM) ptext(n.s, n.x, n.y, n.c, n.big);
  // první krok: ukázka tahu
  if (G.st === 'play' && !G.first && R.room === 0 && !AIM.on) { const t = (performance.now() / 1600) % 1, k = clamp((t - .15) / .45, 0, 1), x = AW / 2 + 30, y = AH * .62, fy = y + k * 34; X.globalAlpha = t > .85 ? (1 - t) / .15 : min(1, t * 8); pring(x, y, 5, '#ffffff'); pline(x, y, x, fy, '#ffffff', 1, 2); pdisc(x, fy, 6, 6, '#160d28'); pdisc(x, fy, 5, 5, '#ffcb3f'); X.globalAlpha = 1 }
  X.setTransform(1, 0, 0, 1, 0, 0);
  if (AIM.on && !G.demo) { const x = AIM.x / PXC, y = AIM.y / PXC, r = 16; X.globalAlpha = .5; pring(x, y, r, '#ffffff', 1, 2); const m = min(r, AIM.len / PXC); pdisc(x + AIM.rx * m, y + AIM.ry * m, 4, 4, '#ffffff'); X.globalAlpha = 1 }
  if (AIM.live && G.phase === 'fight' && G.focus > 0) { X.globalAlpha = .2; X.fillStyle = '#0a0528'; X.fillRect(0, 0, VW, OY - WALLH); X.fillRect(0, OY + AH, VW, VH); X.fillRect(0, OY - WALLH, OX, AH + WALLH); X.fillRect(OX + AW, OY - WALLH, VW, AH + WALLH); X.globalAlpha = 1 }
  if (G.flash > 0) { X.globalAlpha = G.flash * 1.4; X.fillStyle = '#c92f3f'; X.fillRect(0, 0, VW, VH); X.globalAlpha = 1 } if (G.flash2 > 0 && !RM) { X.globalAlpha = G.flash2 * 3; X.fillStyle = '#a6daff'; X.fillRect(0, 0, VW, VH); X.globalAlpha = 1 }
  if (!P.dead && R0 && P.hp < ST.maxhp * .3 && G.st === 'play') { X.globalAlpha = .16 + .1 * sin(performance.now() / 180); X.fillStyle = '#c92f3f'; X.fillRect(0, 0, VW, 4); X.fillRect(0, VH - 4, VW, 4); X.fillRect(0, 0, 4, VH); X.fillRect(VW - 4, 0, 4, VH); X.globalAlpha = 1 }
}
let DARK = null; const RM = matchMedia('(prefers-reduced-motion: reduce)').matches;
