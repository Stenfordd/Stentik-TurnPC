// kreslení pater: statické pozadí se připraví jednou, stroje, hřídele a pás se kreslí živě
let VW = 195; const FH = 66, PXS = 2, LOW = 80, GAL = 44; // LOW = základní výška patra, GAL = ochoz od 25. úrovně
const floorH = i => LOW + (S.lv[i] >= 25 ? GAL : 0);
const FR = [['#5b6365', '#808a88', '#3b4043'], ['#93631e', '#c9942f', '#5e3a14'], ['#54718c', '#84a5bd', '#33465c'], ['#2c1454', '#8250d0', '#160a2c']]; // rám podle obalu strojů
const mk = (w, h, f) => { const c = document.createElement('canvas'); c.width = w; c.height = h; const o = X; X = c.getContext('2d'); X.imageSmoothingEnabled = false; f(); X = o; return c };
const bgC = {};
function dith(x, y, w, h, c1, c2) { for (let j = 0; j < h; j++) { const t = j / h; for (let i = 0; i < w; i++) { const b = [[0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]][j & 3][i & 3] / 16; if (t > b) { X.fillStyle = c2; X.fillRect(x + i, y + j, 1, 1) } } } }
function stars(w, h, n, r) { for (let i = 0; i < n; i++) px(floor(r() * w), floor(r() * h), 1, 1, ['#fff', '#9fb4ff', '#ffe9b0', '#6d7bb0'][floor(r() * 4)]) }
function hills(y0, amp, c, r, w, ho, dots) { const p = r() * 9, q = r() * 9; for (let x = 0; x < w; x++) { const y = round(y0 + sin(x / 23 + p) * amp + sin(x / 9 + q) * amp * .35); px(x, y, 1, ho - y, c); if (dots && r() < .3) px(x, y + 2 + floor(r() * (ho - y)), 1, 1, dots) } }
function interior(w, H, r, wall, line, win) {
  px(0, 0, w, H, wall); for (let y = 0; y < H; y += 8) for (let x = (y / 8 % 2) * -8; x < w; x += 16) { if (r() < .22) px(x + 1, y + 1, 14, 6, line[1]); px(x, y, 16, 1, line[0]); px(x, y, 1, 8, line[0]) }
  const o = H - 66; for (let x = 40; x < w - 30; x += 58) { px(x - 2, o + 14, 26, 22, line[2]); win(x, o + 16, 22, 18); px(x + 10, o + 16, 2, 18, line[2]); px(x, o + 24, 22, 1, line[2]) }
}
const TERR = { 2: ['#4d8a45', '#68a855', '#2f5c3c'], 3: ['#a9adc0', '#c6cad8', '#6f7390'], 4: ['#b45a3a', '#d07a50', '#7c3426'], 5: ['#9a7426', '#c29a40', '#6b4c18'], 6: ['#6e5250', '#8d6f6c', '#4a3436'], 7: ['#d8d3a0', '#f2eecb', '#9a946a'] };
function bg(t, w, H = 66) { // t: 0 cihly, 1 plech, 2 divočina, 3 měsíc, 4 mars, 5 venuše, 6 merkur, 7 prázdnota, 'p' strojovna, 'l' laboratoř, 'k' sklad
  const k = t + '_' + w + '_' + H; if (bgC[k]) return bgC[k]; const r = seeded(77 + (typeof t === 'number' ? t * 13 : 5)), o = H - 66;
  return bgC[k] = mk(w, H, () => {
    if (t === 0) interior(w, H, r, '#5a4138', ['#49322c', '#664a3e', '#2e1f1c'], (x, y, a, b) => { px(x, y, a, b, '#8fd0ea'); px(x, y + 11, a, 7, '#7fb86a'); px(x + 3, y + 3, 7, 2, '#e8f8ff'); px(x, y + 10, a, 1, '#a8d68a') });
    else if (t === 1) interior(w, H, r, '#3e4a57', ['#323c48', '#485766', '#20272f'], (x, y, a, b) => { px(x, y, a, b, '#5fa9d8'); px(x + 5, y + 5, 11, 3, '#dff2ff'); px(x + 2, y + 13, 14, 3, '#c4e2f4') });
    else if (t === 2) { px(0, 0, w, H, '#8fcbe0'); dith(0, 0, w, 44 + o, '', '#d9efd8'); for (let i = 0; i < 4; i++) { const x = r() * w, y = 6 + r() * 14; pdisc(x, y, 11, 2, '#fff'); pdisc(x + 4, y - 2, 6, 3, '#fff') } hills(30 + o, 5, '#6d9aa0', r, w, H); hills(39 + o, 4, '#3f7a56', r, w, H, '#54956a'); for (let i = 0; i < w / 13; i++) { const x = r() * w, y = o + 40 + r() * 6; px(x, y - 12, 2, 14, '#3a2a22'); pdisc(x + 1, y - 13, 5, 7, r() < .5 ? '#245a43' : '#2f6b48'); pdisc(x, y - 15, 3, 3, '#4b8f5a') } hills(55 + o, 1.5, '#4d8a45', r, w, H, '#68a855') }
    else if (t === 3) { px(0, 0, w, H, '#0b0d1f'); stars(w, 44 + o, w / 3, r); pdisc(w * .72, 18, 13, 13, '#2f6fc0'); pdisc(w * .72 - 3, 15, 7, 5, '#4fa35c'); pdisc(w * .72 + 5, 23, 5, 3, '#5bb167'); pdisc(w * .72 - 5, 12, 4, 2, '#e8f6ff'); hills(46 + o, 4, '#6f7390', r, w, H, '#83879f'); hills(56 + o, 1.5, '#a9adc0', r, w, H, '#8f93aa'); for (let i = 0; i < 7; i++)pdisc(r() * w, o + 58 + r() * 5, 5 + r() * 5, 1.6, '#83879f') }
    else if (t === 4) { px(0, 0, w, H, '#c87a55'); dith(0, 0, w, 46 + o, '', '#f0b98a'); pdisc(w * .3, 14, 4, 4, '#fff0d0'); hills(34 + o, 6, '#a5523c', r, w, H); hills(44 + o, 4, '#8a3b2d', r, w, H, '#9c4a36'); hills(56 + o, 1.6, '#b45a3a', r, w, H, '#cc7148') }
    else if (t === 5) { px(0, 0, w, H, '#a8862a'); dith(0, 0, w, 50 + o, '', '#e8cf6a'); for (let i = 0; i < 9; i++)pdisc(r() * w, 6 + r() * 26, 16 + r() * 16, 3 + r() * 2, i % 2 ? '#c9a840' : '#efdd8c'); hills(44 + o, 5, '#7c5a1e', r, w, H); hills(56 + o, 1.6, '#9a7426', r, w, H, '#b48c34'); for (let i = 0; i < 5; i++)pdisc(r() * w, 60 + o, 8, 2, '#d7e04a') }
    else if (t === 6) { px(0, 0, w, H, '#1a0f1c'); stars(w, 40 + o, w / 5, r); pdisc(w * .6, 26, 26, 26, '#ff8a2a'); pdisc(w * .6, 26, 22, 22, '#ffc04a'); pdisc(w * .6, 26, 16, 16, '#fff0b0'); hills(44 + o, 4, '#4a3436', r, w, H, '#5d4344'); hills(56 + o, 1.6, '#6e5250', r, w, H, '#836462') }
    else if (t === 7) { px(0, 0, w, H, '#07040f'); for (let i = 0; i < 12; i++)pdisc(r() * w, r() * (46 + o), 14 + r() * 20, 4 + r() * 5, ['#120a26', '#1a0d38', '#0d1530'][i % 3]); stars(w, 50 + o, w / 2, r); hills(54 + o, 2.4, '#d8d3a0', r, w, H, '#b9b27e'); hills(59 + o, 1, '#e9e6bd', r, w, H) }
    else if (t === 'p') { px(0, 0, w, H, '#3a2a24'); for (let i = 0; i < w * H / 41; i++)px(r() * w, r() * H, 2, 1, ['#443129', '#32231e', '#4f3a30'][floor(r() * 3)]); for (let i = 0; i < H / 7; i++)pdisc(r() * w, r() * H, 4, 3, '#554338'); for (let x = 24; x < w; x += 52) { px(x, 0, 5, H, '#6b4a30'); px(x, 0, 1, H, '#8a6340'); px(x + 4, 0, 1, H, '#4a3020') } px(0, 0, w, 4, '#6b4a30'); px(0, 4, w, 1, '#4a3020') }
    else if (t === 'l') { px(0, 0, w, H, '#2b3a44'); for (let y = 0; y < H; y += 10) for (let x = 0; x < w; x += 10) { px(x, y, 9, 9, r() < .16 ? '#334754' : '#2f404c') } }
    else if (t === 'k') { px(0, 0, w, H, '#33291f'); for (let y = 0; y < H; y += 6) { px(0, y, w, 1, '#291f17'); if (r() < .7) px(r() * w, y + 2, 14, 1, '#3f3327') } }
    if (typeof t === 'number') { px(0, H - 4, w, 4, '#2c2622'); if (H > 100) { if (t < 2) { px(0, GAL, w, 4, '#5b6365'); px(0, GAL, w, 1, '#a9b2ab'); px(0, GAL + 3, w, 1, '#2c3035'); for (let x = 14; x < w; x += 24) { px(x, GAL + 4, 2, 3, '#3b4043'); px(x - 2, GAL + 4, 6, 1, '#3b4043') } } else { const c = TERR[t], p = r() * 9; for (let x = 0; x < w; x++) { const e = round(sin(x / 19 + p) * 1.3), l = round(9 + sin(x / 11 + p) * 2 + sin(x / 5) * 1.5); px(x, GAL + e, 1, l, c[0]); px(x, GAL + e, 1, 1, c[1]); px(x, GAL + e + l - 2, 1, 2, c[2]); if (r() < .2) px(x, GAL + e + 3 + r() * 3, 1, 1, c[1]) } } } }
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
// ---- STAVBA: co na které úrovni přibude [úroveň, co, vodorovně 0–1, kde: d dole, n nahoře u stropu, o ochoz, w ochoz zeď] ----
const BN = { M: ['Další stroj', 'Another machine'], O: ['Horní ochoz', 'Upper gallery'], T: ['Horní terasa', 'Upper terrace'], lampa: ['Lampa', 'Lamp'], bedny: ['Bedny', 'Crates'], potrubi: ['Potrubí', 'Pipes'], budik: ['Tlakoměr', 'Gauge'], sud: ['Sud', 'Barrel'], panel: ['Ovládací panel', 'Control panel'], bot: ['Robot', 'Robot'], naradi: ['Nářadí', 'Tools'], police: ['Regál', 'Shelf'], vetrak: ['Větrák', 'Fan'], tabule: ['Plány', 'Blueprint board'], jerab: ['Jeřáb', 'Crane'], nadrz: ['Nádrž', 'Tank'], kolo: ['Velké kolo', 'Great cog'], stozar: ['Světlo', 'Light'], vlajka: ['Vlajka', 'Flag'], antena: ['Anténa', 'Dish'], solar: ['Solární panel', 'Solar panel'], kopule: ['Kopule', 'Dome'], teleskop: ['Teleskop', 'Telescope'], modul: ['Přistávací modul', 'Lander'], rover: ['Vozítko', 'Rover'], vysilac: ['Vysílač', 'Radio tower'], cisterna: ['Cisterna', 'Fuel tank'], vez: ['Řídicí věž', 'Control tower'], hangar: ['Hangár', 'Hangar'], S: ['Vzducholoď', 'Airship'] };
const PIN = [[1, 'M', 0], [2, 'lampa', .27, 'n'], [3, 'bedny', .95, 'd'], [4, 'potrubi', .84, 'n'], [5, 'budik', .5, 'n'], [6, 'sud', .02, 'd'], [7, 'lampa', .68, 'n'], [8, 'panel', .74, 'd'], [9, 'potrubi', .1, 'n'], [10, 'M', 1], [12, 'bot', 0, 'd'], [15, 'naradi', .26, 'd'], [20, 'sud', .1, 'd'], [25, 'O'], [28, 'police', .17, 'w'], [32, 'vetrak', .4, 'w'], [36, 'tabule', .84, 'w'], [40, 'bot', 1, 'o'], [45, 'jerab', .6, 'c'], [50, 'M', 2], [60, 'nadrz', .97, 'o'], [75, 'kolo', .6, 'w'], [90, 'bedny', .3, 'o'], [100, 'M', 3], [125, 'nadrz', .03, 'o'], [150, 'lampa', .48, 'w'], [175, 'panel', .45, 'o'], [200, 'bot', 2, 'd']];
const POUT = [[1, 'M', 0], [2, 'stozar', .27, 'd'], [3, 'bedny', .95, 'd'], [4, 'vlajka', .04, 'd'], [5, 'antena', .74, 'b'], [6, 'sud', .13, 'd'], [7, 'solar', .5, 'b'], [8, 'panel', .77, 'd'], [9, 'stozar', .99, 'b'], [10, 'M', 1], [12, 'bot', 0, 'd'], [15, 'naradi', .26, 'd'], [20, 'solar', .06, 'b'], [25, 'T'], [28, 'teleskop', .12, 'o'], [32, 'solar', .3, 'o'], [36, 'kopule', .78, 'o'], [40, 'bot', 1, 'o'], [45, 'antena', .46, 'o'], [50, 'M', 2], [60, 'modul', .6, 'o'], [75, 'vysilac', .97, 'o'], [90, 'rover', 0, 'r'], [100, 'M', 3], [125, 'nadrz', .22, 'o'], [150, 'stozar', .4, 'o'], [175, 'vlajka', .68, 'o'], [200, 'bot', 2, 'd']];
const planOf = i => LINES[i].bg > 1 ? POUT : PIN, nextB = i => planOf(i).find(p => p[0] > S.lv[i]);
const MX = [.38, .62, .14, .86], born = {}, shown = arr(LN, 0), newF = {}, tints = {}; let shownP = {}, shownD = 0, shownR = 0;
function tint(n, f) { const k = n + f; if (tints[k]) return tints[k]; const a = ATLAS[n]; return tints[k] = mk(a[0], a[1], () => { X.drawImage(IMG, a[2][f * 2], a[2][f * 2 + 1], a[0], a[1], 0, 0, a[0], a[1]); X.globalCompositeOperation = 'source-in'; X.fillStyle = '#8fd4ff'; X.fillRect(0, 0, a[0], a[1]); X.globalCompositeOperation = 'source-atop'; X.fillStyle = '#3f8fd0'; for (let y = 0; y < a[1]; y += 3) X.fillRect(0, y, a[0], 1) }) }
function ghost(n, x, y, now, f = 0) { const a = ATLAS[n]; X.globalAlpha = .34 + .14 * sin(now * 3); X.drawImage(tint(n, f), round(x - a[0] / 2), round(y - a[3])); X.globalAlpha = 1 }
// kus, který se právě staví: plánek → lešení odspodu → dosednutí s prachem
function piece(key, n, f, x, y, now, flip) {
  const b = born[key], t = b === undefined ? 9 : now - b, a = ATLAS[n]; if (t < 0) { ghost(n, x, y, now, f); return false }
  if (t < .6) { const q = t / .6, h = round(a[1] * q), X0 = round(x - a[0] / 2), Y0 = round(y - a[3]); ghost(n, x, y, now, f); X.save(); X.beginPath(); X.rect(X0, Y0 + a[1] - h, a[0], h); X.clip(); spr(n, f, x, y); X.restore(); for (let k = 0; k <= a[0]; k += max(8, a[0] - 2)) px(X0 + k, Y0, 1, a[1], '#c98a3d'); for (let k = a[1]; k > 0; k -= 9) px(X0, Y0 + k, a[0], 1, '#8a5a30'); px(X0, Y0 + a[1] - h, a[0], 1, '#fff0a8'); if (!born[key + 's'] && t > .05) { born[key + 's'] = 1; if (sheet.hidden) SND.play('build') } return true }
  if (t < 1) { const q = (t - .6) / .4; for (let k = 0; k < 9; k++) { const u = k * .7 + n.length, d = 5 + q * (a[0] * .5 + 5); px(x + cos(u) * d, y - 2 + sin(u) * d * .3 - q * 5, 2, 2, k % 2 ? '#fff0a8' : '#d9c7a8') } y -= round(sin(q * PI) * 3) }
  if (flip) { X.save(); X.translate(round(x), 0); X.scale(-1, 1); spr(n, f, 0, y); X.restore() } else spr(n, f, x, y); return true;
}
function track(i) { // zapíše, které kusy právě přibyly
  const l = S.lv[i]; if (l === shown[i]) return; if (l > shown[i]) { let k = 0; planOf(i).forEach((p, q) => { if (p[0] > shown[i] && p[0] <= l) { born[i + '_' + q] = clock + (newF[i] ? .5 : 0) + k++ * .16; delete born[i + '_' + q + 's'] } }) } else for (const q in born) if (q.startsWith(i + '_')) delete born[q]; shown[i] = l;
}
const lvTxt = l => (EN() ? 'LV ' : 'UR ') + l;
function drawFloor(cx, i, now) {
  X = cx; const Li = LINES[i], w = VW, H = floorH(i), fr = FR[S.cs[i]], sp = C.r * (1 + C.fly), out = Li.bg > 1, pl = planOf(i), l = S.lv[i], up = H > 100, top = up ? GAL + (out ? 6 : 4) : 0, by = H - 7, fx = f => 26 + f * (w - 44); track(i);
  X.drawImage(bg(Li.bg, w, H), 0, 0); const nb = nextB(i), Y = { d: by + 5, b: by - 5, n: top + 24, o: GAL + 1, w: 34, c: 32, r: by + 5 };
  const put = (p, q, g) => { const n = p[1], y = Y[p[3]], k = i + '_' + q; if (n === 'bot') { if (g) return ghost('x_bot0', fx(.5), y, now); const o = p[3] === 'o', per = 9 + p[2] * 2.3, u = (now / per + p[2] * .37) % 1, back = u > .5, x = fx(.05 + .9 * (back ? 2 - u * 2 : u * 2)); return piece(k, 'x_bot' + (p[2] % 2), floor(now * 7) % 4, x, o ? GAL + 1 : y, now, back) } if (n === 'rover') { if (g) return ghost('x_rover', fx(.5), y, now); const u = (now / 16) % 1, back = u > .5; return piece(k, 'x_rover', 0, fx(.1 + .8 * (back ? 2 - u * 2 : u * 2)), y, now, !back) } let x = fx(p[2]); if (n === 'jerab') { x += sin(now * .5) * 26; px(8, 5, w - 16, 1, '#a9b2ab') } g ? ghost('x_' + n, x, y, now) : piece(k, 'x_' + n, 0, x, y, now) };
  const lay = z => pl.forEach((p, q) => { if (p[0] <= l && p[3] && z.includes(p[3])) put(p, q) });
  if (up) { lay('wc'); lay('o') } lay('nb');
  px(0, 0, w, 3, fr[0]); px(0, 0, w, 1, fr[1]); px(0, 3, w, 1, fr[2]); const sy = top + 8; hShaft(sy, w); vShaft(9, H); cogAt(9, sy, 5, shaft * .13);
  px(18, by, w - 18, 4, '#2b2b33'); px(18, by, w - 18, 1, '#5a5a68'); const o = phase * 26 % 6; for (let x = 18 + o; x < w; x += 6) px(x, by + 1, 1, 2, '#4a4a57');
  const name = 'm_' + Li.m; pl.forEach((p, q) => { if (p[1] !== 'M' || p[0] > l) return; const x = fx(MX[p[2]]), k = p[2]; px(x - 1, sy + 1, 2, by - 56 - sy, '#4a4f55'); const done = piece(i + '_' + q, name, floor((phase + k * .31) * 8) % 8, x, by + 1, now); if (done && flash[i] > now) { const z0 = 1 - min(1, (flash[i] - now) / 1.2); for (let z = 0; z < 14; z++) { const t = z * 2.4 + k, r = 10 + z0 * 26 + z % 3 * 4; px(x + cos(t) * r, by - 25 + sin(t) * r * .8, 2, 2, z % 2 ? '#fff0a8' : '#ecc458') } } });
  const n = machines(l); for (let k = 0; k < n * 2; k++) { const x = 22 + ((phase * 26 + k * (w - 22) / (n * 2)) % (w - 22)), s = ATLAS['i_it' + i]; spr('i_it' + i, 0, x, by + 1, s[0] > 20 ? .5 : .62) }
  lay('dr');
  if (nb && nb[0] <= l + 60) { let x, y = Y[nb[3]] || by, h = 20; if (nb[1] === 'M') { x = fx(MX[nb[2]]); ghost(name, x, by + 1, now); y = by; h = 34 } else if (nb[1] === 'O' || nb[1] === 'T') { x = w / 2; y = 20; h = 0; if (floor(now * 2) % 2) for (let q = 12; q < w - 12; q += 8) px(q, 5, 4, 1, '#8fd4ff') } else { put(nb, 0, 1); x = ['bot', 'rover'].includes(nb[1]) ? fx(.5) : fx(nb[2]); h = ATLAS['x_' + (nb[1] === 'bot' ? 'bot0' : nb[1])][1] / 2 } ptext(lvTxt(nb[0]), clamp(x, 16, w - 16), y - h, '#bfe6ff') }
  px(0, H - 3, w, 3, fr[0]); px(0, H - 3, w, 1, fr[1]); px(0, H - 1, w, 1, fr[2]); px(0, 0, 2, H, fr[0]); px(w - 2, 0, 2, H, fr[0]); px(1, 0, 1, H, fr[1]);
  if (C.r < 1 && floor(now * 3) % 2) ptext('SU!', w - 16, sy + 7, '#ff6a5a');
  if (newF[i]) { const q = (now - newF[i]) / .8; if (q >= 1) delete newF[i]; else { const h = round(H * (1 - q)); px(0, 0, w, h, '#1c4a78'); for (let x = 0; x < w; x += 10) px(x, 0, 1, h, '#3f7fb8'); for (let y = 0; y < h; y += 10) px(0, y, w, 1, '#3f7fb8'); px(0, h - 2, w, 2, '#fff0a8') } }
  for (let k = pops[i].length - 1; k >= 0; k--) { const p = pops[i][k], t = (now - p.t) / (p.v ? 1.8 : 1.1); if (t >= 1) { pops[i].splice(k, 1); continue } ptext(p.s, p.x, by - 26 - t * 20, p.v ? '#7dfff0' : '#ffe07a', p.v ? 2 : 1) }
}
// strojovna: každý druh zdroje má vlastní řadu, 1 / 15 / 40 úrovní = 1 / 2 / 3 kusy
const PCOP = [1, 15, 40], PRH = 66, pwRows = () => { const a = []; for (let i = POWERS.length - 1; i >= 0; i--) if (S.pw[i]) a.push(i); if (!a.length) a.push(0); return a };
function drawPower(cx, now) {
  X = cx; const w = VW, rows = pwRows(), H = rows.length * PRH; X.drawImage(bg('p', w, H), 0, 0); vShaft(9, H - 26); const st = (w - 58) / 3;
  rows.forEach((q, r) => { const y0 = r * PRH, l = S.pw[q], old = shownP[q] || 0; if (l > old) PCOP.forEach((c, k) => { if (c > old && c <= l) { born['p' + q + '_' + k] = now + k * .16; delete born['p' + q + '_' + k + 's'] } }); shownP[q] = l; hShaft(y0 + 37, w); cogAt(9, y0 + 37, 7, shaft * .1); px(0, y0 + PRH - 6, w, 6, '#554338'); px(0, y0 + PRH - 6, w, 1, '#7a6350');
    let g = 0; PCOP.forEach((c, k) => { const x = 22 + st * (k + .5); if (l >= c) piece('p' + q + '_' + k, 'p_' + POWERS[q].m, floor(phase * 8 + k * 3) % 8, x, y0 + PRH - 3, now); else if (!g++) { ghost('p_' + POWERS[q].m, x, y0 + PRH - 3, now); ptext(lvTxt(c), x, y0 + 22, '#bfe6ff') } }) });
  const t = floor(now * 5) % 3, tx = w - 18; spr('panda', S.fw > .05 ? t : 0, tx, H - 4); if (S.fw > .5) ptext(pct(C.fly).replace(' ', ''), tx, H - 44, '#ffe07a');
}
// sklad: regály rostou s úrovní, bedny ukazují, kolik čeho máš
const ITC = ['#808a88', '#cc6a3c', '#e39bb0', '#c9942f', '#8f9aa8', '#ecc458', '#84a5bd', '#c0d4ee', '#d23246', '#e4cb32', '#f58a1c', '#8250d0'], vRows = () => min(9, 3 + S.vault), vaultH = () => 26 + vRows() * 7;
function drawVault(cx, now) {
  X = cx; const w = VW, R0 = vRows(), H = vaultH(), n = max(1, C.n), st = (w - 10) / 12, cap = vaultCap(), by = H - 5; X.drawImage(bg('k', w, H), 0, 0); px(0, 0, w, 3, '#5b6365'); px(0, 0, w, 1, '#a9b2ab');
  for (let c = 0; c < 12; c++) { const x = 5 + st * c, y0 = by - R0 * 7 - 2; px(x, y0, 1, R0 * 7 + 2, c < n ? '#93631e' : '#463a2c'); if (c === 11) px(x + st - 1, y0, 1, R0 * 7 + 2, c < n ? '#93631e' : '#463a2c'); if (c >= n) continue; const f = S.it[c] / cap, k = S.it[c] >= 1 ? max(1, round(f * R0)) : 0, bw = round(st) - 3; for (let r = 0; r < R0; r++) { px(x, by - r * 7, st, 1, '#5e3a14'); if (r < k) { const X0 = round(x + 2), Y0 = by - r * 7 - 6; px(X0, Y0, bw, 6, ITC[c]); px(X0, Y0, bw, 1, '#ffffff66'); px(X0, Y0 + 5, bw, 1, '#0006'); px(X0 + floor(bw / 2) - 1, Y0 + 1, 2, 4, '#0003') } } spr('i_it' + c, 0, x + st / 2, y0 - 1, ATLAS['i_it' + c][0] > 20 ? .5 : .7) }
  px(0, by, w, 5, '#554338'); px(0, by, w, 1, '#7a6350');
}
// laboratoř: exponát za každý výzkum, modrý plánek je ten, který jde koupit
const labList = () => RES.filter(r => has(r.id) || own(r.need)), labRows = () => max(1, ceil(labList().length / 7)), labH = () => 10 + labRows() * 27;
function drawLab(cx, now) {
  X = cx; const w = VW, H = labH(), st = (w - 12) / 7; X.drawImage(bg('l', w, H), 0, 0); px(0, 0, w, 3, '#54718c'); px(0, 0, w, 1, '#84a5bd'); const l = labList();
  for (let r = 0; r < labRows(); r++) { const y = 31 + r * 27; px(3, y, w - 6, 3, '#84a5bd'); px(3, y, w - 6, 1, '#d5ecf8'); px(3, y + 3, w - 6, 1, '#1c262d') }
  l.forEach((r, k) => { const x = 6 + st * (k % 7 + .5), y = 31 + floor(k / 7) * 27, d = has(r.id); if (d) { X.globalAlpha = .16 + .06 * sin(now * 2 + k); pdisc(x, y - 9, 11, 10, '#dff4ff'); X.globalAlpha = 1; piece('r_' + r.id, 'e_' + r.id, 0, x, y + 1, now) } else ghost('e_' + r.id, x, y + 1, now) }); px(0, H - 3, w, 3, '#33465c');
}
// přístaviště: roste s loděmi, nad ním létají kámoši
const DOCK = [[1, 'S'], [2, 'stozar', .97], [4, 'cisterna', .8], [6, 'vlajka', .04], [9, 'vez', .13], [13, 'hangar', .74], [18, 'antena', .3], [24, 'solar', .9], [30, 'stozar', .02], [38, 'vysilac', .22]], shipSum = () => S.ship.engine + S.ship.hull + S.ship.cargo;
const asc = s => s.normalize('NFD').replace(/[^\x20-\x7e]/g, '').slice(0, 11);
function drawRoof(cx, now, h) {
  X = cx; const w = VW, l = shipSum(), gy = h - 6; X.drawImage(sky(w, h, C.n), 0, 0); if (l > shownD) DOCK.forEach((p, k) => { if (p[0] > shownD && p[0] <= l) { born['d' + k] = now + .1; delete born['d' + k + 's'] } }); shownD = l;
  (Net.friends('ctc') || []).slice(0, 4).forEach((f, k) => { const x = w * ((.17 + k * .27 + now * .006 * (k % 2 ? 1 : -1)) % 1 + 1) % w, y = 34 + (k % 2) * 17 + sin(now + k * 2) * 2; if (y > h - 44) return; const s = clamp(floor(+f.look || 0), 0, 4); X.globalAlpha = .95; spr('ship' + s, floor(now * 8 + k) % 4, x, y, .5); X.globalAlpha = 1; ptext(asc(f.name), clamp(x, 20, w - 20), y - 29, '#ffffff'); ptext(num(+f.alt || 0) + ' KM', clamp(x, 20, w - 20), y + 4, '#ffe07a') });
  const o = S.ship.engine > 0, X0 = p => 12 + p[2] * (w - 24), nx = DOCK.find(p => p[0] > l); DOCK.forEach((p, k) => { if (p[0] <= l && p[2] !== undefined && ['hangar', 'vez', 'vysilac', 'antena'].includes(p[1])) piece('d' + k, 'x_' + p[1], 0, X0(p), gy + 2, now) });
  px(0, gy, w, 6, '#6b4a30'); px(0, gy, w, 1, '#a87a4c'); for (let x = 4; x < w; x += 12) px(x, gy + 1, 1, 5, '#4a3020');
  if (o) { const fl = S.cd <= Date.now() || !S.st.fly; piece('d0', 'ship' + shipLook(), floor(now * (fl ? 8 : 2)) % 4, w * .48, fl ? gy - 3 + sin(now * 1.4) * 1.5 : gy + 2, now) } else if (shipOpen()) { ghost('ship0', w * .48, gy, now) }
  DOCK.forEach((p, k) => { if (p[0] <= l && p[2] !== undefined && !['hangar', 'vez', 'vysilac', 'antena'].includes(p[1])) piece('d' + k, 'x_' + p[1], 0, X0(p), gy + 3, now) });
  if (o && nx) { ghost('x_' + nx[1], X0(nx), gy + 2, now); ptext((EN() ? 'SHIP ' : 'LOD ') + nx[0], clamp(X0(nx), 18, w - 18), gy - ATLAS['x_' + nx[1]][1] - 2, '#bfe6ff') }
  for (let k = 0; k < min(12, S.worlds); k++) { const x = 6 + k * 7; px(x, gy - 9, 1, 9, '#5b6365'); px(x + 1, gy - 9 + (floor(now * 3 + k) % 2 ? 0 : 1), 4, 3, ['#d23246', '#ecc458', '#5aa7e0', '#a5e07a'][k % 4]) }
  if (S.crates) for (let k = 0; k < min(4, S.crates); k++)spr('bedna', 0, w * .3 + (k % 2) * 15 + (k > 1 ? 7 : 0), gy + 3 - (k > 1 ? 11 : 0), .85);
}
// klika: velké ozubené kolo, 16 natočení
function drawCrank(cx, a, fw, hot, now) {
  X = cx; X.clearRect(0, 0, 76, 76); const N = 40; for (let i = 0; i < N; i++) { const t = -PI / 2 + i / N * TAU, on = i / N < fw; X.fillStyle = on ? (hot ? '#ff7a4a' : fw > .66 ? '#ffe07a' : '#e89a25') : '#2a211d'; X.fillRect(round(38 + cos(t) * 36 - 1), round(38 + sin(t) * 36 - 1), 3, 3) }
  const f = ((round(a / TAU * 16) % 16) + 16) % 16; spr('klika', f, 38, 38);
}
