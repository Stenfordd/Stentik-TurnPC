// Kostky, pozadí a barvy světů. Všechno se kreslí po pixelech za běhu a ukládá do paměti.
const PAL = [ // k = kostka od tmavé po světlou, l = okraj nahoře, s = obloha/pozadí za šachtou, g = záře
  { k: ['#3b2218', '#5a3524', '#7a4a30', '#9a633e', '#bd8656'], l: ['#24602c', '#4c9a3f', '#8fd65a'], s: ['#2a1812', '#38211a'], g: '#ffd9a0', d: '#fff' },
  { k: ['#1f2636', '#334058', '#4a5a76', '#667a98', '#93a8c2'], l: ['#17685a', '#2fae8a', '#8cf0c4'], s: ['#0e1422', '#18233a'], g: '#7dfff0' },
  { k: ['#5a3f22', '#8a6534', '#b58a4a', '#d8b06c', '#f5dda2'], l: ['#a9772c', '#e9bd62', '#fff0b8'], s: ['#2a1c10', '#3e2b18'], g: '#ffe08a' },
  { k: ['#251a40', '#3a2a62', '#553f88', '#7459ad', '#a48cda'], l: ['#2f8fae', '#5fdcec', '#d8ffff'], s: ['#120c26', '#1f1540'], g: '#c9a0ff' },
  { k: ['#1d1416', '#35262a', '#503639', '#6e4c4a', '#94706a'], l: ['#b52d0c', '#ff7a1c', '#ffdf6a'], s: ['#1c0a08', '#36120c'], g: '#ff9a4a' },
  { k: ['#23272e', '#3c434b', '#5b656f', '#828d96', '#b9c4ca'], l: ['#7a5218', '#cf9a34', '#ffe08a'], s: ['#14120f', '#2a231a'], g: '#ffd27a' },
  { k: ['#6f93c6', '#9dbce0', '#c6dcf2', '#e8f3fc', '#ffffff'], l: ['#c6dcf2', '#f4faff', '#ffffff'], s: ['#3f78c4', '#7fb4ea'], g: '#ffffff' },
  { k: ['#1f4f92', '#3a80c4', '#66b0e4', '#a2dcf8', '#eafcff'], l: ['#a9cfe8', '#e6f6ff', '#ffffff'], s: ['#0a2040', '#123a6a'], g: '#bfefff' },
  { k: ['#5a2440', '#93375e', '#d0608e', '#f394b6', '#ffd0de'], l: ['#e0b8d8', '#fff0f8', '#ffffff'], s: ['#3a1836', '#5c2850'], g: '#ffc0e0' },
  { k: ['#0a0f24', '#131d44', '#1e2f68', '#2c4b9c', '#4f82e0'], l: ['#0b8f9c', '#2ff0f0', '#d0ffff'], s: ['#04060f', '#0a1024'], g: '#4ff0ff' },
  { k: ['#0a0714', '#171030', '#271a48', '#3c2870', '#6a48b4'], l: ['#5a2aa8', '#a45cff', '#f0d0ff'], s: ['#030208', '#0c0620'], g: '#b070ff' },
];
const h2r = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16)), r2h = a => '#' + a.map(v => clamp(round(v), 0, 255).toString(16).padStart(2, '0')).join('');
function shift(hex, a) { const [r, g, b] = h2r(hex), c = cos(a), s = sin(a), k = 1 / 3, q = sqrt(1 / 3); const m = (i, j) => i === j ? c + (1 - c) * k : (1 - c) * k + ((j - i + 3) % 3 === 1 ? -1 : 1) * q * s; return r2h([0, 1, 2].map(i => m(i, 0) * r + m(i, 1) * g + m(i, 2) * b)) }
const palC = {}; function pal(w) { if (w < WN) return PAL[w]; if (palC[w]) return palC[w]; const p = PAL[w % WN], a = floor(w / WN) * 1.9 + .8, f = c => shift(c, a); return palC[w] = { k: p.k.map(f), l: p.l.map(f), s: p.s.map(f), g: f(p.g) } }
function mk(w, h, f) { const c = document.createElement('canvas'); c.width = w; c.height = h; const o = X; X = c.getContext('2d'); X.imageSmoothingEnabled = false; f(); X = o; return c }
const BAY = [0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5].map(v => (v + .5) / 16);
function dith(x, y, w, h, a, b, t) { px(x, y, w, h, a); X.fillStyle = b; for (let j = 0; j < h; j++) for (let i = 0; i < w; i++) if ((typeof t === 'function' ? t(i, j) : t) > BAY[((j + y) & 3) * 4 + (i & 3)]) X.fillRect(x + i, y + j, 1, 1) }
// základní povrch kostky podle světa, 16 × 16
const BASE = [
  (k, r, v) => { dith(0, 0, 16, 16, k[2], k[1], (i, j) => .12 + .2 * r()); for (let n = 0; n < 5; n++) { const x = floor(r() * 13) + 1, y = floor(r() * 13) + 1, w = 1 + floor(r() * 3); px(x, y, w, 2, k[3]); px(x, y, w, 1, k[4]); px(x, y + 2, w, 1, k[1]) } if (v === 1) { px(3, 9, 5, 1, k[0]); px(7, 10, 5, 1, k[0]); px(11, 11, 1, 3, k[0]) } if (v === 2) { px(9, 4, 4, 1, '#e88a8a'); px(12, 5, 1, 2, '#e88a8a'); px(8, 5, 1, 1, '#ffb8b0') } },
  (k, r, v) => { px(0, 0, 16, 16, k[1]); const B = [[[0, 0, 9, 7], [10, 0, 6, 5], [0, 8, 5, 8], [6, 8, 10, 8], [10, 6, 6, 1]], [[0, 0, 6, 9], [7, 0, 9, 9], [0, 10, 10, 6], [11, 10, 5, 6]]][v & 1]; for (const [x, y, w, h] of B) { if (h < 2) continue; px(x, y, w, h, k[2]); px(x, y, w, 1, k[3]); px(x, y, 1, h, k[3]); px(x + w - 1, y + 1, 1, h - 1, k[1]); if (r() < .5) px(x + 2 + floor(r() * 2), y + 2, 2, 1, k[4]) } if (v === 3) { px(4, 11, 2, 2, '#7dfff0'); px(12, 3, 1, 1, '#7dfff0') } },
  (k, r, v) => { px(0, 0, 16, 16, k[1]); for (const [x, y, w] of [[0, 0, 10], [11, 0, 5], [0, 8, 4], [5, 8, 11]]) { px(x, y, w, 7, k[2]); px(x, y, w, 1, k[4]); px(x, y + 1, 1, 6, k[3]); px(x + w - 1, y + 1, 1, 6, k[1]); if (r() < .6) px(x + 1 + floor(r() * (w - 3)), y + 3 + floor(r() * 3), 2, 1, k[1]) } if (v === 1) { px(7, 10, 6, 1, k[0]); px(9, 9, 2, 5, k[0]); px(8, 12, 4, 1, k[0]) } if (v === 2) { px(3, 2, 4, 1, k[0]); px(3, 4, 4, 1, k[0]); px(3, 2, 1, 3, k[0]); px(6, 2, 1, 3, k[0]) } },
  (k, r, v) => { px(0, 0, 16, 16, k[2]); const m = v & 1; for (let j = 0; j < 16; j++) for (let i = 0; i < 16; i++) { const a = (m ? i : 15 - i) + j, q = (i * 3 + j * 5 + v * 7) % 23; if (a < 10) px(i, j, 1, 1, k[3]); else if (a > 22) px(i, j, 1, 1, k[1]); if (a === 10 || a === 22) px(i, j, 1, 1, q % 2 ? k[4] : k[1]) } px(m ? 3 : 11, 3, 2, 1, k[4]); if (v > 1) { px(9, 10, 1, 1, '#ffffff'); px(8, 11, 3, 1, k[4]); px(9, 12, 1, 1, '#ffffff') } },
  (k, r, v) => { dith(0, 0, 16, 16, k[1], k[2], (i, j) => .25 + .3 * sin(i * .8 + j * .5 + v)); let x = floor(r() * 16), y = 0; if (v < 3) for (let n = 0; n < 16; n++) { px(x & 15, y, 1, 1, n % 5 === 2 ? '#ffdf6a' : '#e8521a'); if (r() < .45) px((x + 1) & 15, y, 1, 1, '#8a1a0c'); if (r() < .6) x += r() < .5 ? 1 : 15; y++ } px(2 + v * 2, 3, 3, 1, k[3]); px(9, 12, 4, 1, k[3]); px(10, 11, 2, 1, k[4]) },
  (k, r, v) => { px(0, 0, 16, 16, k[2]); px(0, 0, 16, 1, k[4]); px(0, 1, 1, 15, k[3]); px(15, 0, 1, 16, k[1]); px(0, 15, 16, 1, k[1]); for (const [a, b] of [[2, 2], [12, 2], [2, 12], [12, 12]]) { px(a, b, 2, 2, k[1]); px(a, b, 1, 1, k[4]) } if (v === 1) for (let i = 0; i < 4; i++) { px(5, 4 + i * 2, 6, 1, k[0]); px(5, 5 + i * 2, 6, 1, k[3]) } else if (v === 2) { pdisc(8, 8, 4, 4, '#93631e'); pdisc(8, 8, 3, 3, '#ecc458'); px(7, 7, 2, 2, k[0]) } else if (v === 3) { px(0, 7, 16, 3, '#944127'); px(0, 7, 16, 1, '#ee9a62') } },
  (k, r, v) => { dith(0, 0, 16, 16, k[3], k[2], (i, j) => j / 34 + .05); for (let n = 0; n < 3; n++) { const x = 2 + r() * 12, y = 3 + r() * 10; pdisc(x, y + 1, 4, 2, k[2]); pdisc(x, y, 4, 2, k[4]) } if (v === 3) { px(4, 9, 1, 1, '#ffe45c'); px(11, 5, 1, 1, '#ffe45c') } },
  (k, r, v) => { dith(0, 0, 16, 16, k[2], k[1], (i, j) => j / 26); for (let n = 0; n < 16; n++) { px((n + 3 + v * 4) & 15, 15 - n, 2, 1, k[3]); if (n % 3) px((n + 9 + v * 3) & 15, 15 - n, 1, 1, k[4]) } if (v === 2) { px(5, 6, 5, 3, '#ffb060'); px(10, 5, 2, 5, '#ff8a3a'); px(6, 7, 1, 1, '#101828') } },
  (k, r, v) => { if (v & 1) { px(0, 0, 16, 16, k[2]); for (let i = 0; i < 16; i += 5) { px(i, 0, 1, 16, k[1]); px(0, i, 16, 1, k[1]); px(i + 1, 0, 1, 16, k[3]) } } else { dith(0, 0, 16, 16, k[3], k[2], (i, j) => j / 30); const C = ['#7dd0ff', '#fff0a0', '#ff6a8a', '#a8f0a0', '#ffffff']; for (let n = 0; n < 6; n++) { const x = floor(r() * 13) + 1, y = floor(r() * 13) + 1; r() < .5 ? px(x, y, 3, 1, C[n % 5]) : px(x, y, 1, 3, C[n % 5]) } } },
  (k, r, v) => { px(0, 0, 16, 16, k[1]); px(0, 0, 16, 1, k[3]); px(0, 0, 1, 16, k[2]); px(2, 2, 12, 12, k[2]); px(3, 3, 10, 10, k[1]); const c = v & 1 ? '#ff5ad0' : '#2ff0f0'; if (v < 2) { px(5, 0, 1, 6, c); px(5, 6, 5, 1, c); px(10, 6, 1, 10, c); px(9, 9, 3, 3, c); px(10, 10, 1, 1, '#fff') } else { for (let n = 0; n < 5; n++) px(4 + n * 2, 5 + floor(r() * 3) * 2, 1, 2, n % 2 ? c : k[4]) } },
  (k, r, v) => { dith(0, 0, 16, 16, k[1], k[2], (i, j) => .3 + .3 * sin(i * .5 + v) * cos(j * .6)); for (let n = 0; n < 4; n++) px(floor(r() * 16), floor(r() * 16), 1, 1, n % 2 ? '#ffffff' : k[4]); if (v === 1) { pdisc(8, 8, 5, 3, k[0]); pdisc(8, 8, 3, 2, '#e8d8ff'); px(7, 7, 2, 2, '#5a10a0') } if (v === 2) { px(3, 4, 6, 1, k[3]); px(8, 5, 1, 5, k[3]); px(8, 10, 5, 1, k[3]) } },
];
const tC = {};
const baseT = (w, v) => tC['b' + w + '_' + v] || (tC['b' + w + '_' + v] = mk(16, 16, () => BASE[w % WN](pal(w).k, seeded(w * 97 + v * 13 + 5), v)));
// celá kostka: povrch, obsah a okraje tam, kde je vedle prázdno (1 nahoře, 2 vpravo, 4 dole, 8 vlevo)
function tile(w, t, v, m) {
  const key = w + t + v + '_' + m; if (tC[key]) return tC[key]; const P = pal(w), k = P.k, l = P.l, r = seeded(v * 31 + m * 7 + w);
  return tC[key] = mk(16, 16, () => {
    if (t === 't') { px(0, 0, 16, 16, '#5a1010'); spr('tnt', 0, 8, 8) } else {
      X.drawImage(baseT(w, v), 0, 0);
      if (t === 'h') { px(1, 1, 14, 14, k[0]); px(2, 2, 12, 12, k[3]); px(2, 2, 12, 2, k[4]); px(2, 2, 1, 12, k[4]); px(3, 12, 11, 2, k[2]); px(12, 4, 2, 10, k[2]); for (const [a, b] of [[4, 5], [9, 5], [4, 9], [9, 9]]) { px(a, b, 3, 2, k[2]); px(a, b, 3, 1, k[1]) } }
      if (t === 'g') for (const [x, y, s] of [[[3, 4, 2], [9, 3, 3], [5, 10, 3], [11, 10, 2]], [[2, 9, 3], [8, 5, 3], [11, 11, 2], [4, 3, 2]]][v & 1]) { px(x - 1, y, s + 2, s, '#7a3b12'); px(x, y - 1, s, s + 2, '#7a3b12'); px(x, y, s, s, '#ffcb3f'); px(x, y, s, 1, '#fff3a0'); px(x, y + s - 1, s, 1, '#e89a25') }
      if (t === 'k') { px(0, 0, 16, 16, '#2a1458aa'); const c = w % WN === 7 ? ['#2f70cf', '#8adcff', '#f4ffff'] : w % WN === 9 ? ['#8a1a9a', '#ff5ad0', '#ffd0f4'] : w % WN === 8 ? ['#c92f5a', '#ff8ab0', '#fff0f6'] : ['#1f8fae', '#6af0f4', '#f0ffff']; for (const [x, h, s] of [[2, 11, 4], [6, 15, 4], [10, 12, 4]]) for (let j = 0; j < h; j++) { const q = j < 3 ? (3 - j) / 1.5 : 0; px(x + q, 16 - h + j, s - q * 2, 1, c[1]); px(x + q, 16 - h + j, 1, 1, c[2]); px(x + s - 1 - q, 16 - h + j, 1, 1, c[0]) } }
      if (t === 'l') { px(1, 1, 14, 14, '#8a1a0c'); dith(2, 2, 12, 12, '#ff6a18', '#ffb02e', (i, j) => .5 + .5 * sin(i * .7 + v) * cos(j * .6 + v)); px(4, 4, 3, 2, '#ffe680'); px(9, 9, 4, 2, '#ffe680'); px(10, 4, 1, 1, '#fff'); px(5, 11, 1, 1, '#fff') }
      if (t === 's') { pdisc(8, 8, 7, 6, k[0]); pdisc(8, 8, 6, 5, k[4]); pdisc(8, 8, 5, 4, '#3a1408'); for (const [x, y, c] of [[5, 7, '#ff8a1f'], [8, 5, '#ffd24a'], [10, 8, '#ff8a1f'], [7, 9, '#fff6a8']]) { px(x, y, 2, 3, c); px(x, y, 1, 1, '#fff') } }
      if (t === 'c') { px(0, 0, 16, 16, k[0]); px(1, 1, 14, 14, '#1a0f0a'); px(1, 14, 14, 1, k[2]) }
      if (t === 'b') { px(0, 0, 16, 16, '#0000'); X.clearRect(0, 0, 16, 16) }
    }
    if (t === 'b') return; const cut = (x, y, w, h) => X.clearRect(x, y, w, h), T1 = m & 1, R1 = m & 2, B1 = m & 4, L1 = m & 8, plain = t !== 't' && t !== 'k';
    if (R1) px(15, 0, 1, 16, k[0]); if (L1) { px(0, 0, 1, 16, k[0]); if (plain) px(1, 1, 1, 14, k[3]) } if (B1) { px(0, 15, 16, 1, k[0]); if (plain) px(1, 14, 14, 1, k[1]) }
    if (T1 && plain) { px(0, 0, 16, 3, l[1]); px(0, 0, 16, 1, l[2]); for (let x = 0; x < 16; x++) { const h = floor(r() * 3); px(x, 3, 1, h, l[1]); px(x, 3 + h, 1, 1, l[0]) } } else if (T1) px(0, 0, 16, 1, t === 't' ? '#ffb0a0' : '#ffffff88');
    if (T1 && L1) { cut(0, 0, 2, 1); cut(0, 1, 1, 1) } if (T1 && R1) { cut(14, 0, 2, 1); cut(15, 1, 1, 1) } if (B1 && L1) { cut(0, 15, 2, 1); cut(0, 14, 1, 1) } if (B1 && R1) { cut(14, 15, 2, 1); cut(15, 14, 1, 1) }
  });
}
const CRK = arr(3, s => null); function crack(s) { return CRK[s] || (CRK[s] = mk(16, 16, () => { const c = '#0c0810', P = [[[8, 2], [7, 5], [9, 8]], [[9, 8], [5, 10], [3, 13]], [[9, 8], [12, 10], [13, 13]], [[7, 5], [3, 4], [1, 6]], [[9, 8], [13, 6], [15, 7]], [[5, 10], [7, 14], [6, 15]]]; P.slice(0, [2, 4, 6][s]).forEach(q => { for (let i = 1; i < q.length; i++) { const [a, b] = q[i - 1], [d, e] = q[i], n = max(abs(d - a), abs(e - b)); for (let j = 0; j <= n; j++) { px(a + (d - a) * j / n, b + (e - b) * j / n, 1, 1, c); if (s) px(a + (d - a) * j / n + 1, b + (e - b) * j / n, 1, 1, '#ffffff44') } } }) })) }
// zadní stěna šachty: dlaždice 128 × 128 s ozdobami, posouvá se pomaleji než kostky
const bgC = {};
function backT(w) {
  if (bgC[w]) return bgC[w]; const P = pal(w), s = P.s, i = w % WN, r = seeded(w * 53 + 11);
  return bgC[w] = mk(192, 128, () => {
    if (i === 6) { for (let j = 0; j < 128; j++) dith(0, j, 192, 1, s[0], s[1], .5 + .45 * sin(j / 128 * TAU)); for (let n = 0; n < 9; n++) { const x = r() * 192, y = 12 + r() * 104, q = 10 + r() * 16; for (const [a, b, c] of [[0, 0, 1], [-.6, .25, .6], [.65, .2, .55]]) { pdisc(x + a * q, y + b * q * .5, q * c, q * c * .45, '#9cc8f0') } pdisc(x - 2, y - 2, q * .7, q * .25, '#c8e4fa') } return }
    X.fillStyle = s[0]; X.fillRect(0, 0, 192, 128); const b = arr(4, v => baseT(w, v)); X.globalAlpha = .16; for (let y = 0; y < 8; y++) for (let x = 0; x < 12; x++) X.drawImage(b[floor(r() * 4)], x * 16, y * 16); X.globalAlpha = 1;
    const sh = s[1], li = P.k[1];
    if (i === 0) for (let n = 0; n < 9; n++) { let x = r() * 192, y = r() * 128; for (let j = 0; j < 26; j++) { px(x, (y + j) % 128, 2, 1, '#4a2c1e'); x += rnd(-1, 1) } }
    if (i === 1) for (let n = 0; n < 8; n++) { const x = 8 + r() * 176, h = 16 + r() * 26, y = n % 2 ? 0 : 128; for (let j = 0; j < h; j++) px(x - (1 - j / h) * 6, n % 2 ? j : 127 - j, (1 - j / h) * 12 + 1, 1, sh); if (n > 4) { const my = 40 + r() * 60; px(x, my, 2, 7, '#5fae9a'); pdisc(x + 1, my, 5, 3, '#2fae8a'); px(x - 2, my - 1, 2, 1, '#c8fff0') } }
    if (i === 2) for (let n = 0; n < 4; n++) { const x = 10 + n * 48; px(x, 0, 18, 128, sh); px(x, 0, 2, 128, li); px(x + 5, 0, 1, 128, s[0]); px(x + 11, 0, 1, 128, s[0]); px(x - 4, 20 + n * 13, 26, 7, li); px(x - 4, 20 + n * 13, 26, 1, P.k[2]); if (n % 2) { px(x + 24, 60, 14, 22, s[0]); px(x + 24, 60, 14, 1, li); pdisc(x + 31, 70, 3, 4, li) } }
    if (i === 3) for (let n = 0; n < 12; n++) { const x = r() * 192, y = 20 + r() * 100, h = 14 + r() * 24, d = n % 2 ? 1 : -1; for (let j = 0; j < h; j++) { const q = 5 * min(1, (h - j) / 7); px(x - q + j * .3 * d, y - j, q * 2, 1, n % 3 ? '#2c2060' : '#1c4a6a'); px(x - q + j * .3 * d, y - j, 1, 1, '#4a3a90') } }
    if (i === 4) { for (let n = 0; n < 4; n++) { const x = 20 + n * 46 + r() * 12; for (let j = 0; j < 128; j++) { const q = 3 + 2 * sin(j * .12 + n); px(x - q - 1 + sin(j * .05) * 3, j, q * 2 + 2, 1, '#6a1a0a'); px(x - q + sin(j * .05) * 3, j, q * 2, 1, j % 7 < 3 ? '#b03a10' : '#d85a18') } } }
    if (i === 5) for (const [x, y, R, n] of [[34, 34, 26, 10], [92, 84, 34, 14], [158, 40, 28, 12], [16, 108, 18, 8], [150, 112, 20, 8]]) { for (let a = 0; a < n; a++) { const t = a / n * TAU; X.save(); X.translate(round(x), round(y)); X.rotate(t); px(R - 3, -3, 6, 6, '#33291a'); X.restore() } pdisc(x, y, R - 1, R - 1, '#33291a'); pdisc(x, y, R - 5, R - 5, '#443622'); pdisc(x, y, R * .4, R * .4, '#1c1710') }
    if (i === 7) for (let n = 0; n < 14; n++) { const x = r() * 192, y = r() * 128; px(x, y, 14 + r() * 20, 1, '#1d5a94'); if (n < 5) { pdisc(x, y + 10, 7, 3, '#1d5a94'); px(x + 6, y + 7, 4, 7, '#1d5a94') } }
    if (i === 8) for (let n = 0; n < 6; n++) { const x = 16 + n * 32, y = 30 + r() * 70; px(x - 1, y, 3, 40, '#7a3a68'); for (let q = 11; q > 0; q -= 3) pdisc(x, y, q, q, q % 2 ? '#7a3a68' : '#94487c') }
    if (i === 9) { for (let x = 0; x < 192; x += 16) px(x, 0, 1, 128, '#0c2040'); for (let y = 0; y < 128; y += 16) px(0, y, 192, 1, '#0c2040'); for (let n = 0; n < 40; n++) px(floor(r() * 12) * 16 + 3 + r() * 9, r() * 124, 1, 4, n % 3 ? '#0f6a7a' : '#7a1f70') }
    if (i === 10) { for (let n = 0; n < 90; n++) px(r() * 192, r() * 128, 1, 1, n % 4 ? '#6a4aa8' : '#e8d8ff'); for (const [x, y, R] of [[50, 50, 22], [140, 90, 30]]) for (let q = R; q > 3; q -= 5) pdisc(x, y, q, q * .4, q % 2 ? '#1a0c38' : '#26124e') }
  });
}
// louka nad šachtou
let skyC = null; function sky(w, h) {
  if (skyC && skyC.width === w && skyC.height === h) return skyC; const r = seeded(4);
  return skyC = mk(w, h, () => { for (let j = 0; j < h; j++) { const t = j / h * 3, c = ['#3f7fd0', '#6fb0ec', '#b4dcf6', '#fbe6c0'], i = min(2, floor(t)); dith(0, j, w, 1, c[i], c[i + 1], t - i) } pdisc(w * .8, h * .3, 15, 15, '#fff0b0'); pdisc(w * .8, h * .3, 12, 12, '#fffbe0'); for (let n = 0; n < 6; n++) { const x = r() * w, y = h * .12 + r() * h * .45, q = 12 + r() * 14; pdisc(x, y, q, q * .3, '#ffffff'); pdisc(x + q * .5, y - q * .16, q * .55, q * .3, '#ffffff'); pdisc(x - 2, y + q * .22, q * .8, 2, '#d8ecfa') } for (let x = 0; x < w; x++) { px(x, h - 46 - 10 * sin(x * .03) - 5 * sin(x * .07 + 2), 1, 60, '#7fb8a0'); px(x, h - 28 - 8 * sin(x * .045 + 1), 1, 60, '#5fa35a') } });
}
