// BOHOBIJEC – nářadí: náhoda, zvuk, kreslení do malého pixelového plátna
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
      case 'slash': this.noise(.09, 2600 + random() * 900, .3, 900, 0, null, .8); break;
      case 'zap': this.tone(520 + random() * 60, .07, 'triangle', .16, 260); break;
      case 'dash': this.noise(.2, 900, .55, 3800); this.tone(220, .14, 'triangle', .3, 520); break;
      case 'perf': this.tone(1047, .35, 'sine', .4, 2093); this.tone(1568, .4, 'triangle', .2, 0, .05); this.noise(.3, 7000, .25, 1500); break;
      case 'coin': this.tone(1319, .06, 'square', .07); this.tone(1760, .12, 'square', .07, 0, .05); break;
      case 'lvl': [523, 784, 1047].forEach((f, i) => this.tone(f, .22, 'triangle', .28, 0, i * .07)); break;
      case 'god': [98, 104, 98, 73].forEach((f, i) => this.tone(f, .9, 'sawtooth', .28, f * .97, i * .28)); this.noise(1.3, 160, .7, 60); break;
      case 'thunder': this.noise(.6, 900, .9, 70, 0, null, .5); this.tone(90, .4, 'sawtooth', .35, 35); break;
      case 'empty': this.tone(130, .08, 'square', .14); break;
    }
  },
  // krátký sekvencer; heat 0 klid, 1 souboj, 2 boss
  music() {
    const c = this.ctx; if (!c || c.state !== 'running' || !this.mus || G.fast || document.hidden) return;
    const n = c.currentTime; if (this.next < n - .3) this.next = n + .05;
    const S = [ // poušť, fjord, hory: každý svět má vlastní stupnici
      { r: 55, ch: [[0, 1, 4, 7], [0, 5, 8, 12], [1, 5, 8, 13], [0, 4, 7, 10]], w: 'triangle' },
      { r: 49, ch: [[0, 7, 10, 14], [-4, 3, 7, 12], [-2, 5, 10, 14], [0, 7, 12, 15]], w: 'sine' },
      { r: 58.27, ch: [[0, 4, 7, 9], [-3, 4, 9, 12], [2, 7, 9, 14], [-5, 2, 7, 11]], w: 'triangle' }][this.world % 3];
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
const GL = { 'A': '010101111101101', 'C': '011100100100011', 'D': '110101101101110', 'E': '111100110100111', 'Ě': '111100110100111', 'Ď': '110101101101110', 'F': '111100110100100', 'G': '011100101101011', 'H': '101101111101101', 'I': '111010010010111', 'J': '001001001101010', 'M': '101111111101101', 'N': '110101101101101', 'P': '110101110100100', 'R': '110101110101101', 'S': '011100010001110', 'T': '111010010010010', 'U': '101101101101111', 'V': '101101101101010', 'W': '101101101111101', 'X': '101101010101101', 'Y': '101101010010010', 'Z': '111001010100111', '?': '110001010000010', '%': '101001010100101', '.': '000000000000010', '0': '111101101101111', '1': '010110010010111', '2': '111001111100111', '3': '111001011001111', '4': '101101111001001', '5': '111100111001111', '6': '111100111101111', '7': '111001010010010', '8': '111101111101111', '9': '111101111001111', '×': '000101010101000', ',': '000000000010100', '+': '000010111010000', '!': '010010010000010', 'B': '110101110101110', 'L': '100100100100111', 'O': '111101101101111', 'K': '101101110101101', '-': '000000111000000' };
const txC = {};
function ptext(s, x, y, c, sc = 1) {
  const k = s + c; let g = txC[k];
  if (!g) { g = document.createElement('canvas'); g.width = s.length * 4 + 1; g.height = 7; const z = g.getContext('2d'); const draw = (ox, oy, col) => { z.fillStyle = col; [...s].forEach((ch, i) => { const b = GL[ch]; if (b) for (let j = 0; j < 15; j++)if (b[j] === '1') z.fillRect(1 + i * 4 + j % 3 + ox, 1 + floor(j / 3) + oy, 1, 1) }) }; for (const [a, b] of [[-1, 0], [1, 0], [0, -1], [0, 1], [1, 1], [-1, 1]]) draw(a, b, '#160d28'); draw(0, 0, c); const ks = Object.keys(txC); if (ks.length > 400) for (const q of ks) delete txC[q]; txC[k] = g }
  X.drawImage(g, round(x - g.width * sc / 2), round(y - 3.5 * sc), g.width * sc, 7 * sc);
}

const hx = h => [parseInt(h.slice(1, 3), 16), parseInt(h.slice(3, 5), 16), parseInt(h.slice(5, 7), 16)];
