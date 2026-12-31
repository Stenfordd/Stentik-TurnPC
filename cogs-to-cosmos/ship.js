// LET: 40 sekund nahoru. Tažením uhýbáš, chytáš bedny a palivo. Výška = nejvyšší možná výška × jak daleko doletíš.
let F = null; const flyCv = document.querySelector('#fly canvas'), flyBox = document.getElementById('fly');
const BIGCOG = 10; // velké kolo padá místo beden, když je náklad plný; má cenu deseti malých
const bagMax = () => 2 + floor(S.ship.cargo * .7) + perk('crate');
const shipReady = () => S.ship.engine > 0 && S.cd <= Date.now();
function takeoff() {
  if (!shipReady() || F) return false; S.cd = Date.now() + FLYCD() * 1000; S.st.fly++; flyBox.hidden = false; const w = flyBox.clientWidth, h = flyBox.clientHeight, W = max(150, round(w / PXS)), H = round(h / PXS); flyCv.width = W; flyCv.height = H;
  F = { t: 0, p: 0, W, H, x: W / 2, tx: W / 2, hp: 3 + S.ship.hull, mhp: 3 + S.ship.hull, max: altMax(), o: [], n: 1, inv: 0, boost: 0, slow: 0, crates: 0, coins: 0, look: shipLook(), sh: 0, end: 0, next: .8, st: arr(70, () => [random() * W, random() * H, .3 + random()]), cl: arr(9, () => [random() * W, random() * H, .5 + random()]), seen: ALTS.filter(a => S.alt >= a[0]).length };
  SND.fly = 1; SND.play('launch'); return true;
}
const SKY = [[0, [109, 183, 224], [201, 236, 244]], [10, [62, 130, 196], [160, 208, 236]], [60, [24, 52, 120], [84, 140, 206]], [120, [9, 14, 40], [30, 54, 110]], [500, [7, 8, 24], [16, 20, 52]], [3e3, [34, 12, 20], [92, 36, 30]], [1e4, [40, 32, 10], [110, 88, 30]], [4e4, [44, 18, 6], [150, 70, 20]], [2e5, [8, 4, 20], [36, 14, 66]]];
function skyAt(a) { let i = 0; while (i < SKY.length - 1 && SKY[i + 1][0] <= a) i++; const A0 = SKY[i], B0 = SKY[min(SKY.length - 1, i + 1)], t = B0[0] > A0[0] ? clamp((a - A0[0]) / (B0[0] - A0[0]), 0, 1) : 0; return [1, 2].map(k => 'rgb(' + A0[k].map((v, j) => round(v + (B0[k][j] - v) * t)).join() + ')') }
function flyStep(dt) {
  const f = F; if (!f) return; f.t += dt; if (f.end) { f.end -= dt; if (f.end <= 0) landed(); return }
  const sp = (f.boost > 0 ? 2.3 : 1) * (f.slow > 0 ? .35 : 1); f.boost -= dt; f.slow -= dt; f.inv -= dt; f.sh = max(0, f.sh - dt * 3); f.p = min(1, f.p + dt / 40 * sp);
  const kx = (KEY.ArrowRight || KEY.d ? 1 : 0) - (KEY.ArrowLeft || KEY.a ? 1 : 0); f.tx = clamp(f.tx + kx * dt * 150, 16, f.W - 16); f.x += (f.tx - f.x) * min(1, dt * 12);
  const a = f.max * f.p, space = a > 90, vy = (62 + 46 * f.p) * sp; f.v = vy;
  f.next -= dt * sp; if (f.next <= 0) {
    f.n++; f.next = .62 - .2 * f.p; const x = 14 + random() * (f.W - 28), r = random();
    if (f.n % 9 === 4 && f.crates + f.o.filter(o => o.k === 'bedna').length < bagMax()) f.o.push({ k: 'bedna', x, y: -14, r: 12, vx: 0 }); else if (f.n % 9 === 4 && f.crates >= bagMax()) f.o.push({ k: 'velkolo', x: clamp(x, 22, f.W - 22), y: -22, r: 17, vx: 0 }); else if (f.n % 15 === 9) f.o.push({ k: 'palivo', x, y: -14, r: 12, vx: 0 }); else if (r < .3) { for (let i = 0; i < 4; i++) f.o.push({ k: 'mince', x: clamp(x + sin(i * .9) * 14, 12, f.W - 12), y: -12 - i * 17, r: 11, vx: 0 }) }
    else { const k = space ? (random() < .72 ? 'meteor' : 'satelit') : (random() < .55 ? 'ptak' : 'mrak'), s = random() < .5 ? -1 : 1; f.o.push({ k, x: k === 'ptak' || k === 'satelit' ? (s > 0 ? -12 : f.W + 12) : x, y: k === 'ptak' || k === 'satelit' ? 10 + random() * f.H * .3 : -18, r: k === 'mrak' ? 13 : 10, vx: k === 'ptak' ? s * (34 + random() * 26) : k === 'satelit' ? s * 26 : k === 'meteor' ? (random() - .5) * 34 : 0, vy: k === 'meteor' ? 1.35 : k === 'ptak' ? .7 : 1, s }) }
  }
  const sy = f.H * .72; for (const o of f.o) {
    o.y += vy * (o.vy || 1) * dt; o.x += o.vx * dt; const bad = !['bedna', 'palivo', 'mince', 'velkolo'].includes(o.k); if (o.got) continue;
    const dx = abs(o.x - f.x), d1 = hypot(dx * .72, o.y - (sy - 21)), hit = d1 < o.r + (bad ? 8 : 16) || hypot(dx, o.y - sy) < o.r + (bad ? 6 : 14); if (!hit) continue;
    if (!bad) { o.got = 1; if (o.k === 'bedna') { f.crates++; SND.play('box'); f.msg = f.crates >= bagMax() ? [L('Plný náklad!', 'Hold is full!'), 1.8] : [L('Bedna!', 'Crate!'), 1.1] } else if (o.k === 'velkolo') { f.coins += BIGCOG; SND.play('coin'); SND.play('box'); f.msg = ['+' + num(C.inc * 9 * BIGCOG), 1.1] } else if (o.k === 'mince') { f.coins++; SND.play('coin') } else { f.boost = 2.6; f.inv = max(f.inv, 3); SND.play('fuel'); f.msg = [L('Palivo!', 'Fuel!'), 1.1] } }
    else if (f.inv <= 0) { f.hp--; S.st.hits++; f.inv = 1.6; f.slow = 1; f.sh = 1; SND.play('hit'); navigator.vibrate && navigator.vibrate(40); if (f.hp <= 0) { f.end = 1.6; f.msg = [L('Trup to nevydržel', 'The hull gave out'), 3] } } }
  f.o = f.o.filter(o => !o.got && o.y < f.H + 30 && o.x > -40 && o.x < f.W + 40);
  const s2 = ALTS.filter(q => a >= q[0]).length; if (s2 > f.seen) { f.seen = s2; f.msg = [T(ALTS[s2 - 1][1]) + '!', 2.4]; SND.play('floor') }
  if (f.p >= 1 && !f.end) { f.end = 1.4; f.msg = [L('Nejvyšší výška!', 'Top altitude!'), 3]; SND.play('mile') } if (f.msg) f.msg[1] -= dt;
}
const KEY = {}; addEventListener('keydown', e => KEY[e.key] = 1); addEventListener('keyup', e => KEY[e.key] = 0);
function flyDraw() {
  const f = F; if (!f) return; X = flyCv.getContext('2d'); X.imageSmoothingEnabled = false; const { W, H } = f, a = f.max * f.p, [c1, c2] = skyAt(a), g = 12, sy = H * .72;
  const pa = s => s.match(/\d+/g).map(Number), A1 = pa(c1), A2 = pa(c2); for (let i = 0; i < g; i++) { X.fillStyle = 'rgb(' + A1.map((v, j) => round(v + (A2[j] - v) * i / (g - 1))).join() + ')'; X.fillRect(0, floor(H * i / g), W, ceil(H / g) + 1); if (i) { const y = floor(H * i / g); for (let x = 0; x < W; x += 4) { X.fillRect(x, y - 1, 2, 1); X.fillRect(x + 2, y - 3, 1, 1); if (x % 8) X.fillRect(x, y - 5, 1, 1) } } }
  X.save(); if (f.sh > 0) X.translate(round((random() - .5) * 6 * f.sh), round((random() - .5) * 6 * f.sh));
  const v = f.end ? 14 : f.v || 60; if (a > 40) { X.globalAlpha = min(1, (a - 40) / 80); for (const s of f.st) { s[1] += v * s[2] * .016 * .5; if (s[1] > H) { s[1] = -2; s[0] = random() * W } px(s[0], s[1], 1, f.boost > 0 ? 5 : 1, s[2] > .9 ? '#fff' : '#8f9fd0') } X.globalAlpha = 1 }
  for (const [h, r, cs] of [[384, 26, ['#c9cede', '#a9afc4']], [2e3, 30, ['#c96a44', '#a34a30']], [8e3, 34, ['#e8cf6a', '#c9a840']], [3.2e4, 40, ['#ffb950', '#ff8a2a']], [1.5e5, 36, ['#120a26', '#8250d0']]]) { const q = Math.log(a / h) / Math.log(1.9); if (q > -1 && q < 1 && f.max > h * .6) { const y = H * (.32 + q * .55), x = W * .74; glow(x, y, r + 16, cs[0], .5); X.drawImage(planetImg(h, r), round(x - r - 8), round(y - r - 2)) } }
  if (a < 70) { X.globalAlpha = clamp((70 - a) / 40, 0, .85); for (const s of f.cl) { s[1] += v * s[2] * .016 * .8; if (s[1] > H + 20) { s[1] = -20; s[0] = random() * W } X.drawImage(cloudImg(floor(s[2] * 7) % 4, TOD), round(s[0] - 26), round(s[1] - 12)) } X.globalAlpha = 1 }
  for (const q of f.fr || (f.fr = Net.friends('ctc').filter(q => +q.alt > 1 && +q.alt < f.max))) { const y = sy - 20 - (+q.alt / f.max - f.p) * 40 * 62; if (y > 20 && y < H) { for (let x = 0; x < W; x += 8) px(x, y, 4, 1, '#ffffff88'); ptext(asc(q.name) + ' ' + num(+q.alt) + ' KM', W * .5, y - 6, '#ffe07a') } }
  if (f.p < .06) { const y = sy + 14 + f.p * 2600; X.drawImage(groundImg(W), 0, round(y - 44)); px(0, y, W, H, ['#22405a', '#6f8f5c', '#5b8a45', '#4a5a4c'][TOD]); px(0, y, W, 2, '#8fc06a'); px(W / 2 - 34, y - 4, 68, 5, '#8a5a30') }
  for (const o of f.o) { if (o.k === 'ptak') { X.save(); if (o.vx < 0) { X.translate(round(o.x), 0); X.scale(-1, 1); spr('ptak', floor(f.t * 9) % 2, 0, o.y + 9) } else spr('ptak', floor(f.t * 9) % 2, o.x, o.y + 9); X.restore() } else if (o.k === 'mrak') spr('mrak', 0, o.x, o.y + 11); else if (o.k === 'meteor') spr('meteor', 0, o.x, o.y + 6); else if (o.k === 'mince') { const s = ATLAS.mince, q = max(.2, abs(cos(f.t * 5 + o.y * .05))); X.drawImage(IMG, s[2][0], s[2][1], s[0], s[1], round(o.x - s[0] * q / 2), round(o.y - 10), max(2, round(s[0] * q)), s[1]) } else if (o.k === 'velkolo') { X.globalAlpha = .4 + .2 * sin(f.t * 8); pdisc(o.x, o.y, 23, 23, '#ffe07a'); X.globalAlpha = 1; spr('velkolo', 0, o.x, o.y + 17 + sin(f.t * 5) * 1.5) } else { if (o.k === 'bedna') { X.globalAlpha = .35 + .15 * sin(f.t * 8); pdisc(o.x, o.y, 14, 14, '#ffe07a'); X.globalAlpha = 1 } spr(o.k, 0, o.x, o.y + 9) } }
  if (!(f.inv > 0 && f.boost <= 0 && floor(f.t * 14) % 2) || f.end) { if (f.boost > 0) for (let i = 0; i < 6; i++)pdisc(f.x - 12 + (random() - .5) * 14, sy + 10 + i * 7, 5 - i * .6, 5, ['#fff0a0', '#ffb13d', '#ff7a2a'][i % 3]); const fall = f.hp <= 0 ? (1.6 - f.end) * 60 : 0; if (!f.end) for (let i = 0; i < 4; i++) { const t = (f.t * 2 + i / 4) % 1; puff(f.x - 15 + sin(i * 9) * 3, sy + 8 + t * 22, 1.5 + t * 3, '#ffffff', .35 * (1 - t)) } spr('ship' + f.look, floor(f.t * 12) % 4, f.x, sy + 12 + sin(f.t * 3) * 1.5 + fall) }
  X.restore(); const top = 12 + (parseInt(getComputedStyle(document.documentElement).getPropertyValue('--st')) || 0) / PXS;
  ptext(num(a) + ' KM', W / 2, top + 4, '#ffffff', 3); px(10, H - 14, W - 20, 5, '#120c0a'); px(11, H - 13, (W - 22) * f.p, 3, '#ffe07a'); for (const q of ALTS) if (q[0] < f.max) px(11 + (W - 22) * q[0] / f.max, H - 16, 1, 9, '#7dfff0');
  for (let i = 0; i < f.mhp; i++) px(8 + i * 8, top - 2, 6, 6, '#120c0a'), px(9 + i * 8, top - 1, 4, 4, i < f.hp ? '#ff6a5a' : '#4a362c');
  for (let i = 0; i < bagMax(); i++) { X.globalAlpha = i < f.crates ? 1 : .3; spr('bedna', 0, 14 + i * 13, H - 18, .6); X.globalAlpha = 1 }
  if (f.msg && f.msg[1] > 0) flyMsg(f.msg[0], W, H);
}
function flyMsg(s, W, H) { X.font = '20px Jersey'; X.textAlign = 'center'; X.fillStyle = '#120c0a'; for (const [a, b] of [[-1, 0], [1, 0], [0, -1], [0, 2], [1, 1], [-1, 1]]) X.fillText(s, round(W / 2) + a, round(H * .3) + b); X.fillStyle = '#fdf0d8'; X.fillText(s, round(W / 2), round(H * .3)) }
{ let id = null, lx = 0; flyCv.addEventListener('pointerdown', e => { e.preventDefault(); if (id !== null || !F) return; id = e.pointerId; lx = e.clientX; try { flyCv.setPointerCapture(id) } catch (_) { } }); flyCv.addEventListener('pointermove', e => { if (e.pointerId !== id || !F) return; F.tx = clamp(F.tx + (e.clientX - lx) / PXS * 1.35, 16, F.W - 16); lx = e.clientX }); const u = e => { if (e.pointerId === id) id = null }; flyCv.addEventListener('pointerup', u); flyCv.addEventListener('pointercancel', u) }
function settle(alt, crates, coins) { // zapíše výsledek letu
  const old = S.alt, places = ALTS.filter(q => alt >= q[0] && old < q[0]); S.alt = max(old, alt); const cogs = C.inc * 9 * coins; earn(cogs); S.crates += crates; calc(); return { alt, rec: alt > old, places, crates, cogs };
}
function landed() { const f = F; if (!f) return; F = null; SND.fly = 0; flyBox.hidden = true; const r = settle(f.max * f.p, f.crates + (f.p >= 1 ? 1 : 0), f.coins); UI.flight(r, f.p >= 1); save() }
function sendAlone() { if (!shipReady()) return; S.cd = Date.now() + FLYCD() * 1000; S.st.fly++; UI.flight(settle(altMax() * .7, 1, 6), false); save() }

const planC = {};
function planetImg(h, r) { // Měsíc, Mars, Venuše, Merkurovo slunce a černá díra
  if (planC[h]) return planC[h]; const q = seeded(h % 97 + 3), W = r * 2 + 16, c = r + 8, y = r + 2; return planC[h] = mk(W, r * 2 + 4, () => {
    X.save(); X.beginPath(); X.arc(c, y, r, 0, TAU); X.clip(); const P = { 384: ['#cfd4e2', '#a5abc2', '#e8ebf4'], 2000: ['#c96a44', '#9c442c', '#e39a6c'], 8000: ['#e0c25a', '#b8923a', '#f6e6a0'], 32000: ['#ffc65a', '#ff962e', '#fff0b8'], 150000: ['#000000', '#1a0c38', '#000000'] }[h]; px(0, 0, W, W, P[0]);
    if (h === 384) for (let i = 0; i < 13; i++) { const a = c + (q() - .5) * r * 1.8, b = y + (q() - .5) * r * 1.8, s = 2 + q() * 5; pdisc(a, b, s, s * .9, P[1]); pdisc(a + 1, b + 1, s - 1, s * .9 - 1, '#b5bace'); px(a - s, b - s * .8, s, 1, P[2]) }
    else if (h === 2000) { for (let i = 0; i < 12; i++) pdisc(c + (q() - .5) * r * 2, y + (q() - .5) * r * 1.7, 5 + q() * 9, 1.5 + q() * 2.5, i % 3 ? P[1] : P[2]); pdisc(c, y - r + 2, r * .5, 3, '#fff4ea') } else if (h === 8000) for (let i = 0; i < r * 2; i += 3) px(0, i + sin(i) * 1.5, W, 1 + q() * 2, i % 2 ? P[1] : P[2]); else if (h === 32000) for (let i = 0; i < 22; i++) pdisc(c + (q() - .5) * r * 2, y + (q() - .5) * r * 2, 3 + q() * 6, 1.5 + q() * 3, i % 2 ? P[1] : P[2]);
    if (h < 3e4) for (let j = 0; j < W; j++) for (let i = 0; i < W; i++) { const t = (hypot(i - c + r * .35, j - y + r * .4) / r - .75) * 1.5; if (t > BAY[(j & 3) * 4 + (i & 3)]) { X.fillStyle = '#0a081855'; X.fillRect(i, j, 1, 1) } } X.restore();
    if (h === 8000) return; if (h === 150000) for (let a = 0; a < TAU; a += .02) for (const [k, col] of [[1.2, '#6a34a8'], [1.12, '#c98cff'], [1.05, '#fff0c8']]) if (sin(a) > -.15 || k > 1.1) px(c + cos(a) * r * k, y + sin(a) * r * k * .28 - cos(a) * 3, 2, 1, col) }) }
let grC = {}; const groundImg = W => { const k = W + '_' + TOD; return grC[k] || (grC[k] = mk(W, 46, () => { land(W, 46, seeded(9)); const q = TINT[TOD]; if (q) { X.globalCompositeOperation = 'source-atop'; X.globalAlpha = q[1]; px(0, 0, W, 46, q[0]); X.globalAlpha = 1; X.globalCompositeOperation = 'source-over' } })) };
