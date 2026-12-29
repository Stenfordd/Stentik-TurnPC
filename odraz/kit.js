// ODRAZ – nářadí: náhoda, zvuk, kreslení do malého pixelového plátna
const TAU = Math.PI * 2, { sin, cos, hypot, atan2, abs, min, max, floor, round, random, sqrt, exp, ceil, PI } = Math;
const clamp = (v, a, b) => v < a ? a : v > b ? b : v;
const rnd = (a, b) => a + random() * (b - a), pick = (a, r = random) => a[floor(r() * a.length)];
function seeded(a) { return () => { a |= 0; a = a + 0x6D2B79F5 | 0; let t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296 } }
const dirIdx = (x, y) => ((round(atan2(x, y) / (PI / 4)) % 8) + 8) % 8;

// ---------- zvuk ----------
const SND = {
  ctx: null, on: true, mus: true, t: {}, step: 0, next: 0, heat: 0, world: 0,
  unlock() {
    if (!this.ctx) {
      const A = window.AudioContext || window.webkitAudioContext; if (!A) return;
      try { this.ctx = new A() } catch (e) { return }
      const c = this.ctx; this.out = c.createDynamicsCompressor(); this.out.connect(c.destination);
      this.fx = c.createGain(); this.fx.gain.value = .5; this.fx.connect(this.out);
      this.mg = c.createGain(); this.mg.gain.value = .16; this.mg.connect(this.out);
      const b = c.createBuffer(1, c.sampleRate, c.sampleRate), d = b.getChannelData(0); for (let i = 0; i < d.length; i++)d[i] = random() * 2 - 1; this.nb = b;
    }
    if (this.ctx.state !== 'running') this.ctx.resume().catch(() => { });
  },
  ok(k, gap) { if (!this.on || !this.ctx || this.ctx.state !== 'running' || G.fast) return false; const n = this.ctx.currentTime; if (n - (this.t[k] || 0) < gap) return false; this.t[k] = n; return true },
  tone(f, d, type = 'square', v = .2, to, at = 0, bus) {
    const c = this.ctx, t = c.currentTime + at, o = c.createOscillator(), g = c.createGain(); o.type = type; o.frequency.setValueAtTime(f, t); if (to) o.frequency.exponentialRampToValueAtTime(max(20, to), t + d);
    g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(v, t + .005); g.gain.exponentialRampToValueAtTime(.001, t + d); o.connect(g); g.connect(bus || this.fx); o.start(t); o.stop(t + d + .02);
  },
  noise(d, f, v = .2, to, at = 0, bus, q = 1) {
    const c = this.ctx, t = c.currentTime + at, s = c.createBufferSource(), b = c.createBiquadFilter(), g = c.createGain(); s.buffer = this.nb; b.type = 'bandpass'; b.Q.value = q; b.frequency.setValueAtTime(f, t); if (to) b.frequency.exponentialRampToValueAtTime(to, t + d);
    g.gain.setValueAtTime(v, t); g.gain.exponentialRampToValueAtTime(.001, t + d); s.connect(b); b.connect(g); g.connect(bus || this.fx); s.start(t, random() * .5); s.stop(t + d + .02);
  },
  play(k, a = 0) {
    if (G.demo && k !== 'ui') return;
    const P = [0, 2, 4, 7, 9];
    if (!this.ok(k, k === 'nail' || k === 'spark' ? .07 : .03)) return;
    switch (k) {
      case 'launch': this.noise(.22, 500, .5, 2600); this.tone(150, .16, 'triangle', .5, 420); break;
      case 'bounce': { const f = 294 * 2 ** ((P[a % 5] + 12 * floor(min(a, 14) / 5)) / 12); this.tone(f, .16, 'triangle', .5); this.tone(f * 2, .08, 'square', .1); break }
      case 'bump': this.tone(330, .2, 'sine', .6, 880); this.tone(660, .1, 'square', .12); break;
      case 'hit': this.noise(.12, 900 + a * 60, .7, 200); this.tone(170 + a * 14, .13, 'square', .35, 60); break;
      case 'block': this.tone(1400, .09, 'square', .2); this.tone(2100, .16, 'triangle', .25); this.noise(.05, 4000, .3); break;
      case 'kill': this.noise(.2, 1600, .5, 150); this.tone(520, .16, 'square', .22, 110); break;
      case 'boom': this.noise(.5, 420, 1.1, 60, 0, null, .6); this.tone(110, .4, 'sine', .9, 30); break;
      case 'hurt': this.tone(240, .28, 'sawtooth', .5, 55); this.noise(.16, 700, .5, 200); break;
      case 'shoot': this.tone(620, .09, 'square', .12, 300); break;
      case 'arrow': this.noise(.12, 3000, .25, 900); break;
      case 'nail': this.tone(1500, .05, 'square', .09, 700); break;
      case 'spark': this.noise(.12, 5200, .35, 1800, 0, null, 3); this.tone(1900, .07, 'sawtooth', .1, 500); break;
      case 'heal': this.tone(523, .1, 'triangle', .3); this.tone(784, .16, 'triangle', .3, 0, .07); break;
      case 'pick': [523, 659, 784, 1047].forEach((f, i) => this.tone(f, .16, 'square', .16, 0, i * .06)); break;
      case 'rare': [392, 523, 659, 784, 1047, 1319].forEach((f, i) => { this.tone(f, .3, 'square', .14, 0, i * .07); this.tone(f / 2, .3, 'triangle', .2, 0, i * .07) }); break;
      case 'door': this.noise(.5, 180, .7, 420); this.tone(98, .4, 'triangle', .5, 147); break;
      case 'clear': [392, 494, 587, 784].forEach((f, i) => this.tone(f, .22, 'triangle', .35, 0, i * .08)); break;
      case 'warn': this.tone(880, .07, 'square', .1); break;
      case 'ui': this.tone(660, .05, 'square', .12, 880); break;
      case 'over': [330, 294, 247, 165].forEach((f, i) => this.tone(f, .5, 'triangle', .4, 0, i * .2)); break;
      case 'freeze': this.tone(1760, .25, 'sine', .25, 2600); this.noise(.2, 6000, .2); break;
      case 'empty': this.tone(130, .08, 'square', .14); break;
    }
  },
  // krátký sekvencer; heat 0 klid, 1 souboj, 2 boss
  music() {
    const c = this.ctx; if (!c || c.state !== 'running' || !this.mus || G.fast || document.hidden) return;
    const n = c.currentTime; if (this.next < n - .3) this.next = n + .05;
    const S = [
      { r: 55, ch: [[0, 3, 7, 10], [-4, 0, 3, 7], [-2, 2, 5, 9], [-5, -2, 2, 7]], w: 'triangle' },
      { r: 49, ch: [[0, 3, 7, 11], [1, 5, 8, 12], [0, 3, 6, 9], [-4, 0, 3, 8]], w: 'sine' },
      { r: 58.27, ch: [[0, 3, 7, 12], [-2, 2, 5, 10], [-4, 0, 3, 8], [-5, -1, 2, 7]], w: 'sawtooth' }][this.world % 3];
    const bpm = this.heat === 2 ? 148 : this.heat ? 124 : 104, st = 60 / bpm / 4;
    while (this.next < n + .12) {
      const i = this.step % 64, ch = S.ch[floor(i / 16)], s = i % 16, at = this.next - n, b = this.mg, f = k => S.r * 2 ** (k / 12);
      if (this.heat ? [0, 3, 6, 8, 11, 14].includes(s) : s === 0 || s === 10) this.tone(f(ch[0]), .22, 'square', .55, 0, at, b);
      if (s % 2 === 0 || this.heat === 2) { const k = [0, 2, 1, 3, 2, 1, 3, 0][(s >> 1) % 8]; this.tone(f(ch[k]) * 4 * (s > 11 && i > 47 ? 2 : 1), .13, S.w, S.w === 'sawtooth' ? .16 : .42, 0, at, b) }
      if (this.heat) { if (s % 8 === 0) { this.tone(120, .14, 'sine', 1.2, 38, at, b) } if (s % 8 === 4) this.noise(.11, 1800, .7, 900, at, b); if (s % 2) this.noise(.03, 8000, .28, 0, at, b, 2) }
      if (s === 0 && i % 32 === 0) this.tone(f(ch[2]) * 2, st * 14, 'triangle', .3, 0, at, b);
      this.next += st; this.step++;
    }
  },
};

// ---------- plátno ----------
const cv = document.getElementById('cv'), X = cv.getContext('2d');
let VW = 195, VH = 375, OX = 0, OY = 0, PXC = 2; // PXC = kolik CSS px má jeden herní pixel
const IMG = new Image(); let WHITE = null, GOLD = null;
function tinted(c) { const k = document.createElement('canvas'); k.width = IMG.width; k.height = IMG.height; const x = k.getContext('2d'); x.drawImage(IMG, 0, 0); x.globalCompositeOperation = 'source-in'; x.fillStyle = c; x.fillRect(0, 0, k.width, k.height); return k }
// nakreslí snímek sprajtu nohama na (x,y)
function spr(n, f, x, y, src = IMG, sx = 1, sy = 1) {
  const a = ATLAS[n], w = a[0], h = a[1], i = f * 2;
  if (sx === 1 && sy === 1) X.drawImage(src, a[2][i], a[2][i + 1], w, h, round(x - w / 2), round(y - a[3]), w, h);
  else { const dw = round(w * sx), dh = round(h * sy); X.drawImage(src, a[2][i], a[2][i + 1], w, h, round(x - dw / 2), round(y - a[3] * sy), dw, dh) }
}
const px = (x, y, w, h, c) => { X.fillStyle = c; X.fillRect(round(x), round(y), w, h) };
function pline(x0, y0, x1, y1, c, w = 1, dash = 0, off = 0) { X.fillStyle = c; const n = max(1, ceil(max(abs(x1 - x0), abs(y1 - y0)))); for (let i = 0; i <= n; i++) { if (dash && ((i + off) % (dash * 2)) >= dash) continue; X.fillRect(round(x0 + (x1 - x0) * i / n - (w - 1) / 2), round(y0 + (y1 - y0) * i / n - (w - 1) / 2), w, w) } }
function pring(x, y, r, c, w = 1, dash = 0) { X.fillStyle = c; const n = max(8, round(r * TAU / 1.1)); for (let i = 0; i < n; i++) { if (dash && i % (dash * 2) >= dash) continue; const a = i / n * TAU; X.fillRect(round(x + cos(a) * r), round(y + sin(a) * r), w, w) } }
function pdisc(x, y, rx, ry, c) { X.fillStyle = c; x = round(x); y = round(y); for (let j = -ceil(ry); j <= ry; j++) { const q = 1 - (j / ry) ** 2; if (q <= 0) continue; const w = round(rx * sqrt(q)); X.fillRect(x - w, y + j, w * 2, 1) } }
const glowC = {}; // záře bez filtru: pár soustředných disků, předkreslené
function glow(x, y, r, c, a = .5) { r = round(r); const k = c + r; let g = glowC[k]; if (!g) { g = glowC[k] = document.createElement('canvas'); g.width = g.height = r * 2 + 2; const x0 = X, z = g.getContext('2d'); z.fillStyle = c; for (const [f, o] of [[1, .1], [.84, .1], [.68, .12], [.52, .14], [.36, .18]]) { z.globalAlpha = o; const q = r * f; for (let j = -floor(q); j <= q; j++) { const w = round(sqrt(max(0, q * q - j * j))); z.fillRect(r + 1 - w, r + 1 + j, w * 2, 1) } } } X.globalAlpha = a; X.globalCompositeOperation = 'lighter'; X.drawImage(g, round(x - r - 1), round(y - r - 1)); X.globalCompositeOperation = 'source-over'; X.globalAlpha = 1 }

// písmo 3×5 pro čísla ve hře
const GL = { '0': '111101101101111', '1': '010110010010111', '2': '111001111100111', '3': '111001011001111', '4': '101101111001001', '5': '111100111001111', '6': '111100111101111', '7': '111001010010010', '8': '111101111101111', '9': '111101111001111', '×': '000101010101000', ',': '000000000010100', '+': '000010111010000', '!': '010010010000010', 'B': '110101110101110', 'L': '100100100100111', 'O': '111101101101111', 'K': '101101110101101', '-': '000000111000000' };
const txC = {};
function ptext(s, x, y, c, sc = 1) {
  const k = s + c; let g = txC[k];
  if (!g) { g = document.createElement('canvas'); g.width = s.length * 4 + 1; g.height = 7; const z = g.getContext('2d'); const draw = (ox, oy, col) => { z.fillStyle = col; [...s].forEach((ch, i) => { const b = GL[ch]; if (b) for (let j = 0; j < 15; j++)if (b[j] === '1') z.fillRect(1 + i * 4 + j % 3 + ox, 1 + floor(j / 3) + oy, 1, 1) }) }; for (const [a, b] of [[-1, 0], [1, 0], [0, -1], [0, 1], [1, 1], [-1, 1]]) draw(a, b, '#160d28'); draw(0, 0, c); const ks = Object.keys(txC); if (ks.length > 400) for (const q of ks) delete txC[q]; txC[k] = g }
  X.drawImage(g, round(x - g.width * sc / 2), round(y - 3.5 * sc), g.width * sc, 7 * sc);
}

// ---------- podlaha a zdi ----------
const PAL = [
  { f: ['#2b4f4c', '#325a53', '#3a655a', '#447262'], gr: '#223f40', ac: ['#4f8a52', '#69a355', '#3c7450'], w: ['#3d3350', '#544768', '#6b5b80', '#8a789c'], t: ['#39603f', '#4b8a4a', '#6aa552'], out: '#162a2c' },
  { f: ['#2c274e', '#342e5c', '#3d366a', '#474079'], gr: '#221d3f', ac: ['#c7b8a8', '#938290', '#5a4d5e'], w: ['#233a52', '#305068', '#416a7f', '#5c8b9a'], t: ['#3a3466', '#4c4480', '#625a9c'], out: '#131025' },
  { f: ['#3b2038', '#472843', '#54304e', '#613a59'], gr: '#2d172c', ac: ['#ffcb3f', '#e89a25', '#b8641b'], w: ['#5a2436', '#772f3f', '#964048', '#b85a54'], t: ['#7a3b12', '#b8641b', '#e89a25'], out: '#1d0c1c' },
];
const hx = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
const WALLH = 24;
function paintRoom(world, seed, AW, AH) {
  const c = document.createElement('canvas'); c.width = VW; c.height = VH; const z = c.getContext('2d'), im = z.createImageData(VW, VH), D = im.data, P = PAL[world], R = seeded(seed);
  const col = {}; const put = (x, y, h) => { if (x < 0 || y < 0 || x >= VW || y >= VH) return; const q = col[h] || (col[h] = hx(h)), i = (y * VW + x) * 4; D[i] = q[0]; D[i + 1] = q[1]; D[i + 2] = q[2]; D[i + 3] = 255 };
  const nz = (x, y) => { const s = sin(x * 127.1 + y * 311.7 + seed % 997) * 43758.5453; return s - floor(s) };
  const sm = (x, y) => { const a = floor(x), b = floor(y), u = x - a, v = y - b, f = t => t * t * (3 - 2 * t); return (nz(a, b) * (1 - f(u)) + nz(a + 1, b) * f(u)) * (1 - f(v)) + (nz(a, b + 1) * (1 - f(u)) + nz(a + 1, b + 1) * f(u)) * f(v) };
  for (let y = 0; y < VH; y++)for (let x = 0; x < VW; x++) {
    const ax = x - OX, ay = y - OY;
    if (ax >= 0 && ax < AW && ay >= 0 && ay < AH) { // podlaha
      const row = floor(ay / 18), tw = 24, tx = ax + (row % 2 ? 12 : 0), ix = floor(tx / tw), lx = tx - ix * tw, ly = ay - row * 18, t = nz(ix * 3.1, row * 7.7);
      let s = 1 + (t > .72 ? 1 : t < .2 ? -1 : 0) + (sm(ax / 26, ay / 26) > .62 ? 1 : 0); if (nz(ax, ay) > .955) s += nz(ay, ax) > .5 ? 1 : -1;
      let h = P.f[clamp(s, 0, 3)];
      if (lx < 1 || ly < 1) h = P.gr; else if (ly < 2 || lx < 2) h = P.f[clamp(s + 1, 0, 3)];
      if (world === 0) { const g = sm(ax / 15 + 9, ay / 15), e = min(ax, AW - ax, ay, AH - ay); if (g > .87 - max(0, 24 - e) * .017) h = P.ac[(nz(ax >> 1, ay) > .66) ? 1 : nz(ax, ay) > .5 ? 0 : 2] }
      if (world === 2) { const m = abs(ax - AW / 2); if (m < 27) h = m > 24 ? (m > 25 ? '#7a3b12' : '#e89a25') : ((ax + ay) % 12 === 0 || (ax - ay + 600) % 12 === 0) ? '#a82a3c' : (nz(ax, ay) > .8 ? '#861f35' : '#8f2338') }
      put(x, y, h);
    } else if (ay < 0 && ay >= -WALLH && ax >= -1 && ax <= AW) { // čelo horní zdi
      const yy = ay + WALLH, r = floor(yy / 6), bx = ax + (r % 2 ? 7 : 0), k = nz(floor(bx / 14), r); let s = 1 + (k > .6 ? 1 : 0); if (yy % 6 === 5 || bx % 14 === 0) s = 0; else if (yy % 6 === 0) s++; if (yy > WALLH - 3) s = 0; put(x, y, P.w[clamp(s, 0, 3)]);
      if (world === 0 && yy < 3 + sm(ax / 4, 3) * 13 && sm(ax / 9, 1) > .4) put(x, y, P.ac[nz(ax, yy) > .6 ? 1 : 2]);
    } else { // koruna zdi a okolí
      const d = max(-ax, ax - AW + 1, ay < 0 ? -WALLH - ay : -99, ay - AH + 1);
      if (d <= 7) { let s = nz(floor(x / 5), floor(y / 5)) > .55 ? 1 : 0; if (d === 1 && ay > -WALLH) s = 2; if (d === 7) s = 0; put(x, y, P.t[s]) } else {
        const g = sm(x / 9, y / 9) + (d < 14 ? .1 : 0); put(x, y, g > .72 && d < 60 ? (world === 2 ? '#3b1a26' : P.t[0]) : g > .5 ? P.gr : P.out);
      }
    }
  }
  z.putImageData(im, 0, 0);
  // stín pod horní zdí a po stranách
  z.fillStyle = 'rgba(10,5,25,.35)'; z.fillRect(OX, OY, AW, 4); z.fillRect(OX, OY, 3, AH); z.fillStyle = 'rgba(10,5,25,.18)'; z.fillRect(OX, OY + 4, AW, 3);
  // výzdoba světa
  const dot = (x, y, w, h, q) => { z.fillStyle = q; z.fillRect(OX + x, OY + y, w, h) };
  if (world === 0) for (let i = 0; i < 16; i++) { const x = floor(4 + R() * (AW - 8)), y = floor(8 + R() * (AH - 14)), q = pick(['#ffcb3f', '#ff85a9', '#fffdf5'], R); dot(x, y, 1, 3, '#2d5f3f'); dot(x - 1, y - 1, 3, 1, q); dot(x, y - 2, 1, 3, q); dot(x, y - 1, 1, 1, '#b8641b') }
  if (world === 1) for (let i = 0; i < 7; i++) { const x = floor(10 + R() * (AW - 24)), y = floor(14 + R() * (AH - 26)); if (R() > .5) { dot(x, y, 9, 2, '#938290'); dot(x - 1, y - 1, 2, 4, '#c7b8a8'); dot(x + 8, y - 1, 2, 4, '#c7b8a8'); dot(x, y, 8, 1, '#c7b8a8') } else { dot(x, y, 7, 5, '#c7b8a8'); dot(x + 1, y + 5, 5, 2, '#938290'); dot(x + 1, y + 2, 2, 2, '#171230'); dot(x + 4, y + 2, 2, 2, '#171230') } }
  if (world === 2) for (const x of [.16, .84]) { const u = round(AW * x) - 8; dot(u, -22, 16, 17, '#4f0f2b'); dot(u + 1, -22, 14, 15, '#c92f3f'); dot(u + 1, -7, 5, 3, '#c92f3f'); dot(u + 10, -7, 5, 3, '#c92f3f'); dot(u + 5, -18, 6, 6, '#ffcb3f'); dot(u + 5, -20, 1, 2, '#ffcb3f'); dot(u + 8, -20, 1, 2, '#ffcb3f'); dot(u + 10, -20, 1, 2, '#ffcb3f') }
  return c;
}
