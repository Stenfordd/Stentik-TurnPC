// kreslení pater: statické pozadí se připraví jednou, stroje, hřídele a pás se kreslí živě
let VW = 195; const FH = 66, PXS = 2;
const FR = [['#5b6365', '#808a88', '#3b4043'], ['#93631e', '#c9942f', '#5e3a14'], ['#54718c', '#84a5bd', '#33465c'], ['#2c1454', '#8250d0', '#160a2c']]; // rám podle obalu strojů
const mk = (w, h, f) => { const c = document.createElement('canvas'); c.width = w; c.height = h; const o = X; X = c.getContext('2d'); X.imageSmoothingEnabled = false; f(); X = o; return c };
const bgC = {};
function dith(x, y, w, h, c1, c2) { for (let j = 0; j < h; j++) { const t = j / h; for (let i = 0; i < w; i++) { const b = [[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]][j & 3][i & 3] / 16; if (t > b) { X.fillStyle = c2; X.fillRect(x + i, y + j, 1, 1) } } } }
function stars(w, h, n, r) { for (let i = 0; i < n; i++) px(floor(r() * w), floor(r() * h), 1, 1, ['#fff', '#9fb4ff', '#ffe9b0', '#6d7bb0'][floor(r() * 4)]) }
function hills(y0, amp, c, r, w, ho, dots) { const p = r() * 9, q = r() * 9; for (let x = 0; x < w; x++) { const y = round(y0 + sin(x / 23 + p) * amp + sin(x / 9 + q) * amp * .35); px(x, y, 1, ho - y, c); if (dots && r() < .3) px(x, y + 2 + floor(r() * (ho - y)), 1, 1, dots) } }
function interior(w, r, wall, line, win) {
  px(0, 0, w, FH, wall); for (let y = 0; y < FH; y += 8) for (let x = (y / 8 % 2) * -8; x < w; x += 16) { if (r() < .22) px(x + 1, y + 1, 14, 6, line[1]); px(x, y, 16, 1, line[0]); px(x, y, 1, 8, line[0]) }
  for (let x = 40; x < w - 30; x += 58) { px(x - 2, 14, 26, 22, line[2]); win(x, 16, 22, 18); px(x + 10, 16, 2, 18, line[2]); px(x, 24, 22, 1, line[2]) }
}
function bg(t, w) { // t: 0 cihly, 1 plech, 2 divočina, 3 měsíc, 4 mars, 5 venuše, 6 merkur, 7 prázdnota, 'p' strojovna, 's' střecha
  const k = t + '_' + w; if (bgC[k]) return bgC[k]; const r = seeded(77 + (typeof t === 'number' ? t * 13 : 5));
  return bgC[k] = mk(w, FH, () => {
    if (t === 0) interior(w, r, '#5a4138', ['#49322c', '#664a3e', '#2e1f1c'], (x, y, a, b) => { px(x, y, a, b, '#8fd0ea'); px(x, y + 11, a, 7, '#7fb86a'); px(x + 3, y + 3, 7, 2, '#e8f8ff'); px(x, y + 10, a, 1, '#a8d68a') });
    else if (t === 1) interior(w, r, '#3e4a57', ['#323c48', '#485766', '#20272f'], (x, y, a, b) => { px(x, y, a, b, '#5fa9d8'); px(x + 5, y + 5, 11, 3, '#dff2ff'); px(x + 2, y + 13, 14, 3, '#c4e2f4') });
    else if (t === 2) { px(0, 0, w, FH, '#8fcbe0'); dith(0, 0, w, 44, '', '#d9efd8'); hills(30, 5, '#6d9aa0', r, w, FH); hills(39, 4, '#3f7a56', r, w, FH, '#54956a'); for (let i = 0; i < w / 13; i++) { const x = r() * w, y = 40 + r() * 6; px(x, y - 12, 2, 14, '#3a2a22'); pdisc(x + 1, y - 13, 5, 7, r() < .5 ? '#245a43' : '#2f6b48'); pdisc(x, y - 15, 3, 3, '#4b8f5a') } hills(55, 1.5, '#4d8a45', r, w, FH, '#68a855') }
    else if (t === 3) { px(0, 0, w, FH, '#0b0d1f'); stars(w, 44, w / 3, r); pdisc(w * .72, 18, 13, 13, '#2f6fc0'); pdisc(w * .72 - 3, 15, 7, 5, '#4fa35c'); pdisc(w * .72 + 5, 23, 5, 3, '#5bb167'); pdisc(w * .72 - 5, 12, 4, 2, '#e8f6ff'); hills(46, 4, '#6f7390', r, w, FH, '#83879f'); hills(56, 1.5, '#a9adc0', r, w, FH, '#8f93aa'); for (let i = 0; i < 7; i++)pdisc(r() * w, 58 + r() * 5, 5 + r() * 5, 1.6, '#83879f') }
    else if (t === 4) { px(0, 0, w, FH, '#c87a55'); dith(0, 0, w, 46, '', '#f0b98a'); pdisc(w * .3, 14, 4, 4, '#fff0d0'); hills(34, 6, '#a5523c', r, w, FH); hills(44, 4, '#8a3b2d', r, w, FH, '#9c4a36'); hills(56, 1.6, '#b45a3a', r, w, FH, '#cc7148') }
    else if (t === 5) { px(0, 0, w, FH, '#a8862a'); dith(0, 0, w, 50, '', '#e8cf6a'); for (let i = 0; i < 9; i++)pdisc(r() * w, 6 + r() * 26, 16 + r() * 16, 3 + r() * 2, i % 2 ? '#c9a840' : '#efdd8c'); hills(44, 5, '#7c5a1e', r, w, FH); hills(56, 1.6, '#9a7426', r, w, FH, '#b48c34'); for (let i = 0; i < 5; i++)pdisc(r() * w, 60, 8, 2, '#d7e04a') }
    else if (t === 6) { px(0, 0, w, FH, '#1a0f1c'); stars(w, 40, w / 5, r); pdisc(w * .6, 26, 26, 26, '#ff8a2a'); pdisc(w * .6, 26, 22, 22, '#ffc04a'); pdisc(w * .6, 26, 16, 16, '#fff0b0'); hills(44, 4, '#4a3436', r, w, FH, '#5d4344'); hills(56, 1.6, '#6e5250', r, w, FH, '#836462') }
    else if (t === 7) { px(0, 0, w, FH, '#07040f'); for (let i = 0; i < 12; i++)pdisc(r() * w, r() * 46, 14 + r() * 20, 4 + r() * 5, ['#120a26', '#1a0d38', '#0d1530'][i % 3]); stars(w, 50, w / 2, r); hills(54, 2.4, '#d8d3a0', r, w, FH, '#b9b27e'); hills(59, 1, '#e9e6bd', r, w, FH) }
    else if (t === 'p') { px(0, 0, w, FH, '#3a2a24'); for (let i = 0; i < w * 1.6; i++)px(r() * w, r() * FH, 2, 1, ['#443129', '#32231e', '#4f3a30'][floor(r() * 3)]); for (let i = 0; i < 9; i++)pdisc(r() * w, r() * FH, 4, 3, '#554338'); for (let x = 24; x < w; x += 52) { px(x, 0, 5, FH, '#6b4a30'); px(x, 0, 1, FH, '#8a6340'); px(x + 4, 0, 1, FH, '#4a3020') } px(0, 0, w, 4, '#6b4a30'); px(0, 4, w, 1, '#4a3020') }
    if (typeof t === 'number') { px(0, FH - 4, w, 4, '#2c2622') }
  });
}
function sky(w, h, n) { // obloha za střechou podle toho, jak vysoko věž sahá
  const s = n < 4 ? 0 : n < 7 ? 1 : 2, k = 'sky' + s + w + '_' + h; if (bgC[k]) return bgC[k]; const r = seeded(9);
  return bgC[k] = mk(w, h, () => { if (s < 2) { px(0, 0, w, h, s ? '#3f6fb0' : '#6db7e0'); dith(0, 0, w, h, '', s ? '#8fc4e8' : '#c9ecf4'); for (let i = 0; i < 6; i++) { const x = r() * w, y = 8 + r() * (h - 30); pdisc(x, y, 14, 3, '#fff'); pdisc(x + 5, y - 3, 8, 4, '#fff'); pdisc(x - 6, y - 2, 6, 3, '#eef8ff') } } else { px(0, 0, w, h, '#0c1028'); dith(0, 0, w, h, '', '#2a3f78'); stars(w, h, w / 2, r); pdisc(w * .78, 22, 11, 11, '#c9cede'); pdisc(w * .78 - 3, 19, 3, 2, '#a9afc4'); pdisc(w * .78 + 4, 26, 2, 2, '#a9afc4') } });
}
let phase = 0, shaft = 0; const pops = arr(LN, () => []), flash = arr(LN, 0);
const machines = l => l >= 100 ? 4 : l >= 50 ? 3 : l >= 10 ? 2 : 1;
function hShaft(y, w) { px(0, y - 2, w, 4, '#4a4f55'); px(0, y - 1, w, 1, '#a7b0b4'); const o = floor(shaft) % 8; for (let x = -8 + o; x < w; x += 8) px(x, y, 3, 1, '#2c3035') }
function vShaft(x, h) { px(x - 2, 0, 4, h, '#4a4f55'); px(x - 1, 0, 1, h, '#a7b0b4'); const o = floor(shaft) % 8; for (let y = -8 + o; y < h; y += 8) px(x, y, 1, 3, '#2c3035') }
function cogAt(x, y, r, a, c = '#c9942f', d = '#5e3a14') { for (let i = 0; i < 8; i++) { const t = a + i * TAU / 8; px(x + cos(t) * r - 1, y + sin(t) * r - 1, 3, 3, c) } pdisc(x + .5, y + .5, r - .5, r - .5, c); pdisc(x + .5, y + .5, r * .45, r * .45, d); px(x, y, 1, 1, '#fff0a8') }
function drawFloor(cx, i, now) {
  X = cx; const Li = LINES[i], w = VW, fr = FR[S.cs[i]], n = min(machines(S.lv[i]), floor((w - 22) / 42)), sp = C.r * (1 + C.fly);
  X.drawImage(bg(Li.bg, w), 0, 0);
  if (Li.bg > 1) { px(0, 0, w, 3, fr[0]) } else px(0, 0, w, 3, fr[0]); px(0, 0, w, 1, fr[1]); px(0, 3, w, 1, fr[2]);
  hShaft(8, w); vShaft(9, FH); cogAt(9, 8, 5, shaft * .13);
  const by = FH - 7; px(18, by, w - 18, 4, '#2b2b33'); px(18, by, w - 18, 1, '#5a5a68'); const o = phase * 26 % 6; for (let x = 18 + o; x < w; x += 6) px(x, by + 1, 1, 2, '#4a4a57');
  const step = (w - 22) / n, name = 'm_' + Li.m;
  for (let k = 0; k < n; k++) { const x = 21 + step * (k + .5), f = floor((phase + k * .31) * 8) % 8; px(x - 1, 9, 2, 5, '#4a4f55'); spr(name, f, x, by + 1); if (flash[i] > now) { const q = 1 - min(1, (flash[i] - now) / 1.2); for (let z = 0; z < 14; z++) { const t = z * 2.4 + k, r = 10 + q * 26 + z % 3 * 4; px(x + cos(t) * r, 34 + sin(t) * r * .8, 2, 2, z % 2 ? '#fff0a8' : '#ecc458') } } }
  for (let k = 0; k < n * 2; k++) { const x = 22 + ((phase * 26 + k * (w - 22) / (n * 2)) % (w - 22)); if (i < 12) { const s = ATLAS['i_it' + i], q = s[0] > 20 ? .5 : .62; spr('i_it' + i, 0, x, by + 1, q) } }
  px(0, FH - 3, w, 3, fr[0]); px(0, FH - 3, w, 1, fr[1]); px(0, FH - 1, w, 1, fr[2]); px(0, 0, 2, FH, fr[0]); px(w - 2, 0, 2, FH, fr[0]); px(1, 0, 1, FH, fr[1]);
  if (C.r < 1) { const a = floor(now * 3) % 2; if (a) ptext('SU!', w - 16, 14, '#ff6a5a') }
  for (let k = pops[i].length - 1; k >= 0; k--) { const p = pops[i][k], t = (now - p.t) / (p.v ? 1.8 : 1.1); if (t >= 1) { pops[i].splice(k, 1); continue } ptext(p.s, p.x, 34 - t * 20, p.v ? '#7dfff0' : '#ffe07a', p.v ? 2 : 1) }
}
function drawPower(cx, now) {
  X = cx; const w = VW; X.drawImage(bg('p', w), 0, 0); vShaft(9, 40); const l = []; for (let i = POWERS.length - 1; i >= 0; i--) if (S.pw[i]) l.push(i);
  hShaft(37, w); cogAt(9, 37, 7, shaft * .1); const m = l.slice(0, max(1, floor((w - 24) / 58))); const st = (w - 60) / max(1, m.length); px(0, FH - 6, w, 6, '#554338'); px(0, FH - 6, w, 1, '#7a6350');
  m.forEach((q, k) => spr('p_' + POWERS[q].m, floor(phase * 8 + k * 3) % 8, 24 + st * (k + .5), FH - 3));
  const t = floor(now * 5) % 3, tx = w - 20; if (!m.length) { px(26, 24, w - 80, 1, '#6b4a30') } spr('panda', (S.fw > .5 ? 0 : 0) * 3 + (S.fw > .05 ? t : 0), tx, FH - 4);
  if (S.fw > .5) ptext(pct(C.fly).replace(' ', ''), tx, 22, '#ffe07a');
}
function drawRoof(cx, now, h) {
  X = cx; const w = VW, n = C.n; X.drawImage(sky(w, h, n), 0, 0); const b = sin(now * 1.4) * 1.5, o = S.ship.engine > 0;
  px(0, h - 6, w, 6, '#6b4a30'); px(0, h - 6, w, 1, '#a87a4c'); for (let x = 4; x < w; x += 12) px(x, h - 5, 1, 5, '#4a3020'); vShaft(9, 0);
  px(w - 26, h - 34, 3, 28, '#5b6365'); px(w - 26, h - 34, 1, 28, '#a9b2ab'); px(w - 40, h - 34, 16, 2, '#808a88');
  if (o) { px(w - 60, h - 33, 22, 1, '#cdb890'); if (S.cd <= Date.now() || !S.st.fly) spr('ship' + shipLook(), floor(now * 8) % 4, w * .46, h - 9 + b); else spr('ship' + shipLook(), floor(now * 2) % 4, w * .46, h - 6) } else if (shipOpen()) { for (let x = w * .3; x < w * .62; x += 6) { px(x, h - 14, 1, 8, '#8a5a30') } px(w * .3, h - 14, w * .32, 1, '#b5834a') }
  if (S.crates) for (let k = 0; k < min(4, S.crates); k++)spr('bedna', 0, 22 + (k % 2) * 15 + (k > 1 ? 7 : 0), h - 4 - (k > 1 ? 11 : 0));
}
// klika: velké ozubené kolo, 16 natočení
function drawCrank(cx, a, fw, hot, now) {
  X = cx; X.clearRect(0, 0, 76, 76); const N = 40; for (let i = 0; i < N; i++) { const t = -PI / 2 + i / N * TAU, on = i / N < fw; X.fillStyle = on ? (hot ? '#ff7a4a' : fw > .66 ? '#ffe07a' : '#e89a25') : '#2a211d'; X.fillRect(round(38 + cos(t) * 36 - 1), round(38 + sin(t) * 36 - 1), 3, 3) }
  const f = ((round(a / TAU * 16) % 16) + 16) % 16; spr('klika', f, 38, 38);
}
