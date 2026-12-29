// zvuk a kreslení po pixelech
const rnd = (a, b) => a + random() * (b - a), hypot = Math.hypot, clamp = (v, a, b) => v < a ? a : v > b ? b : v;
function seeded(a) { return () => { a |= 0; a = a + 0x6D2B79F5 | 0; let t = Math.imul(a ^ a >>> 15, 1 | a); t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t; return ((t ^ t >>> 14) >>> 0) / 4294967296 } }
const SND = {
  ctx: null, t: {}, step: 0, next: 0, fly: 0,
  unlock() {
    if (!this.ctx) {
      const A = window.AudioContext || window.webkitAudioContext; if (!A) return; try { this.ctx = new A() } catch (e) { return }
      const c = this.ctx; this.out = c.createDynamicsCompressor(); this.out.connect(c.destination);
      this.fx = c.createGain(); this.fx.gain.value = .42; this.fx.connect(this.out); this.mg = c.createGain(); this.mg.gain.value = .13; this.mg.connect(this.out);
      const b = c.createBuffer(1, c.sampleRate, c.sampleRate), d = b.getChannelData(0); for (let i = 0; i < d.length; i++)d[i] = random() * 2 - 1; this.nb = b;
    }
    if (this.ctx.state !== 'running') this.ctx.resume().catch(() => { });
  },
  tone(f, d, type = 'square', v = .2, to, at = 0, bus) { const c = this.ctx, t = c.currentTime + at, o = c.createOscillator(), g = c.createGain(); o.type = type; o.frequency.setValueAtTime(f, t); if (to) o.frequency.exponentialRampToValueAtTime(max(20, to), t + d); g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(v, t + .006); g.gain.exponentialRampToValueAtTime(.001, t + d); o.connect(g); g.connect(bus || this.fx); o.start(t); o.stop(t + d + .02) },
  noise(d, f, v = .2, to, at = 0, bus, q = 1) { const c = this.ctx, t = c.currentTime + at, s = c.createBufferSource(), b = c.createBiquadFilter(), g = c.createGain(); s.buffer = this.nb; b.type = 'bandpass'; b.Q.value = q; b.frequency.setValueAtTime(f, t); if (to) b.frequency.exponentialRampToValueAtTime(to, t + d); g.gain.setValueAtTime(v, t); g.gain.exponentialRampToValueAtTime(.001, t + d); s.connect(b); b.connect(g); g.connect(bus || this.fx); s.start(t, random() * .5); s.stop(t + d + .02) },
  play(k, a = 0) {
    if (!S.set.snd || !this.ctx || this.ctx.state !== 'running') return; const n = this.ctx.currentTime; if (n - (this.t[k] || 0) < .035) return; this.t[k] = n;
    const up = (l, w = 'square', v = .14, s = .06) => l.forEach((f, i) => this.tone(f, .2, w, v, 0, i * s));
    switch (k) {
      case 'tick': this.tone(210 + a * 40, .04, 'square', .08, 120); break;
      case 'stop': this.tone(120 + a * 22, .09, 'square', .2, 70); this.noise(.06, 900, .5, 300); break;
      case 'pop': { const f = 262 * 2 ** (([0, 2, 4, 7, 9][a % 5] + 12 * floor(min(a, 19) / 5)) / 12); this.tone(f, .13, 'triangle', .4); this.tone(f * 2, .06, 'square', .07); break }
      case 'mul': this.tone(440 * 1.12 ** a, .16, 'square', .18, 660 * 1.12 ** a); this.noise(.08, 3000, .2); break;
      case 'total': up([392, 523, 659, 784].map(f => f * (1 + min(a, 4) * .12)), 'square', .15, .05); this.tone(98, .4, 'triangle', .5, 60); break;
      case 'big': up([523, 659, 784, 1047, 1319, 1568], 'square', .15, .06); this.noise(.6, 300, .8, 4000); this.tone(65, .8, 'sawtooth', .3, 40); break;
      case 'eat': this.tone(300, .07, 'square', .2, 140); this.noise(.07, 1400, .4, 500, .05); break;
      case 'cut': this.noise(.12, 4200, .5, 900, 0, null, .8); break;
      case 'open': up([784, 1047, 1319], 'triangle', .25, .05); break;
      case 'boom': this.noise(.5, 420, 1.1, 60, 0, null, .6); this.tone(110, .4, 'sine', .8, 30); break;
      case 'ui': this.tone(520, .045, 'square', .1, 700); break;
      case 'no': this.tone(150, .1, 'square', .13, 105); break;
      case 'tool': this.tone(330, .08, 'triangle', .3, 520); this.noise(.05, 2200, .25); break;
      case 'pick': up([440, 660], 'triangle', .3, .05); break;
      case 'buy': up([660, 880, 1175], 'square', .12, .05); break;
      case 'pay': [1319, 1568, 1760, 2093].forEach((f, i) => this.tone(f, .1, 'square', .08, 0, i * .05)); break;
      case 'demon': [98, 104, 98, 73].forEach((f, i) => this.tone(f, .7, 'sawtooth', .26, f * .97, i * .2)); this.noise(1, 160, .7, 60); break;
      case 'lose': [330, 294, 247, 165].forEach((f, i) => this.tone(f, .5, 'triangle', .4, 0, i * .2)); break;
      case 'win': [262, 330, 392, 523, 659, 784, 1047].forEach((f, i) => this.tone(f, .8, 'triangle', .3, 0, i * .1)); break;
    }
  },
  music() { // jazzový suterén v moll; u démona přitvrdí
    const c = this.ctx; if (!c || c.state !== 'running' || !S.set.mus || document.hidden) return; const n = c.currentTime; if (this.next < n - .3) this.next = n + .05;
    const D = R && R.demon && G0.scr === 'game', CH = [[0, 3, 7, 10], [5, 8, 12, 15], [-2, 2, 5, 8], [-5, -1, 2, 5]], st = 60 / (D ? 132 : 104) / 4, f = k => 73.4 * 2 ** (k / 12);
    while (this.next < n + .14) {
      const i = this.step % 64, ch = CH[floor(i / 16)], s = i % 16, sw = s % 2 ? st * .28 : 0, at = this.next - n + sw, b = this.mg, wk = [0, null, 2, null, 1, null, 3, null][s % 8];
      if (s % 4 === 0) this.tone(f([ch[0], ch[1], ch[2], ch[1]][s / 4]) * (D ? .5 : 1), .24, D ? 'sawtooth' : 'triangle', D ? .5 : 1, 0, at, b); if (s % 8 === 4) this.noise(.07, 1700, .45, 700, at, b); if (s % 2 === 0 || s % 4 === 3) this.noise(.025, 7500, .22, 0, at, b, 2);
      if (wk !== null && (s % 8 < 5 || i > 47)) this.tone(f(ch[wk]) * 4, .12, 'square', .13, 0, at, b); if (s === 0) for (const k of ch.slice(1)) this.tone(f(k) * 2, .5, 'triangle', .2, 0, at + st * 2, b);
      if (D && s % 4 === 0) this.tone(100, .1, 'sine', .8, 38, at, b); this.next += st; this.step++;
    }
  },
};
let X = null; const IMG = new Image();
function spr(n, f, x, y, sx = 1, a = 0) { const s = ATLAS[n], i = f * 2; if (a) { X.save(); X.translate(round(x), round(y)); X.rotate(a); X.drawImage(IMG, s[2][i], s[2][i + 1], s[0], s[1], -s[0] / 2 | 0, -s[1] / 2 | 0, s[0], s[1]); X.restore(); return } X.drawImage(IMG, s[2][i], s[2][i + 1], s[0], s[1], round(x - s[0] * sx / 2), round(y - s[3] * sx), round(s[0] * sx), round(s[1] * sx)) }
const px = (x, y, w, h, c) => { X.fillStyle = c; X.fillRect(round(x), round(y), round(w), round(h)) };
function pdisc(x, y, rx, ry, c) { X.fillStyle = c; x = round(x); y = round(y); for (let j = -ceil(ry); j <= ry; j++) { const q = 1 - (j / ry) ** 2; if (q <= 0) continue; const w = round(rx * sqrt(q)); X.fillRect(x - w, y + j, w * 2, 1) } }
const GL = { A: '010101111101101', B: '110101110101110', C: '011100100100011', D: '110101101101110', E: '111100110100111', F: '111100110100100', G: '011100101101011', H: '101101111101101', I: '111010010010111', J: '001001001101010', K: '101101110101101', L: '100100100100111', M: '101111111101101', N: '110101101101101', O: '111101101101111', P: '110101110100100', Q: '010101101110011', R: '110101110101101', S: '011100010001110', T: '111010010010010', U: '101101101101111', V: '101101101101010', W: '101101101111101', X: '101101010101101', Y: '101101010010010', Z: '111001010100111', '.': '000000000000010', ',': '000000000010100', '+': '000010111010000', '!': '010010010000010', '-': '000000111000000', '×': '000101010101000', '%': '101001010100101', '/': '001001010100100', '0': '111101101101111', '1': '010110010010111', '2': '111001111100111', '3': '111001011001111', '4': '101101111001001', '5': '111100111001111', '6': '111100111101111', '7': '111001010010010', '8': '111101111101111', '9': '111101111001111' };
const txC = new Map();
function ptext(s, x, y, c, sc = 1) {
  s = s.toUpperCase(); const k = s + c; let g = txC.get(k);
  if (!g) { g = document.createElement('canvas'); g.width = s.length * 4 + 1; g.height = 7; const z = g.getContext('2d'), dr = (ox, oy, col) => { z.fillStyle = col; [...s].forEach((ch, i) => { const b = GL[ch]; if (b) for (let j = 0; j < 15; j++)if (b[j] === '1') z.fillRect(1 + i * 4 + j % 3 + ox, 1 + floor(j / 3) + oy, 1, 1) }) }; for (const [a, b] of [[-1, 0], [1, 0], [0, -1], [0, 1], [1, 1], [-1, 1]]) dr(a, b, '#1a1016'); dr(0, 0, c); if (txC.size > 300) txC.clear(); txC.set(k, g) }
  X.drawImage(g, round(x - g.width * sc / 2), round(y - 3.5 * sc), g.width * sc, 7 * sc);
}
