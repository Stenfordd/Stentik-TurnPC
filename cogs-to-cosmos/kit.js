// zvuk a kreslení po pixelech
const rnd = (a, b) => a + random() * (b - a);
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
      case 'tick': this.tone(190 + a * 260, .05, 'square', .09, 90); this.noise(.03, 2200 + a * 2000, .22); break;
      case 'buy': this.tone(330 + random() * 30, .07, 'square', .14, 520); this.noise(.05, 1800, .2); break;
      case 'no': this.tone(150, .1, 'square', .12, 110); break;
      case 'ui': this.tone(620, .045, 'square', .1, 820); break;
      case 'build': this.noise(.05, 1500, .55, 700); this.tone(190, .06, 'square', .13, 120); this.noise(.05, 1700, .55, 800, .17); this.tone(215, .06, 'square', .13, 130, .17); this.noise(.12, 500, .7, 160, .5); break;
      case 'mile': up([523, 659, 784, 1047]); this.tone(262, .3, 'triangle', .25); break;
      case 'floor': up([262, 330, 392, 523, 659, 784], 'triangle', .3, .08); this.noise(.5, 200, .7, 500); break;
      case 'res': up([392, 587, 784, 1175], 'triangle', .28, .07); break;
      case 'vein': this.tone(1319, .08, 'square', .09); this.tone(1976, .16, 'square', .08, 0, .06); this.noise(.12, 5200, .2, 2000, 0, null, 3); break;
      case 'box': this.noise(.18, 500, .7, 1800); up([523, 784, 1047, 1319], 'square', .13, .07); break;
      case 'chip': up([880, 1175], 'square', .1, .05); break;
      case 'coin': this.tone(1319, .06, 'square', .07); this.tone(1760, .1, 'square', .07, 0, .05); break;
      case 'world': [98, 131, 165, 196, 262, 330, 392, 523].forEach((f, i) => this.tone(f, 1.1, 'triangle', .3, 0, i * .11)); this.noise(1.4, 200, .7, 3000); break;
      case 'hit': this.noise(.3, 500, .9, 90); this.tone(160, .25, 'sawtooth', .3, 45); break;
      case 'fuel': this.tone(330, .25, 'triangle', .35, 990); this.noise(.3, 800, .35, 4000); break;
      case 'zap': this.noise(.35, 5200, .9, 300); this.tone(90, .3, 'sawtooth', .35, 40); break;
      case 'boom': this.noise(.35, 420, .9, 70); this.tone(120, .3, 'triangle', .5, 34); break;
      case 'shot': this.noise(.1, 1400, .5, 400); this.tone(300, .12, 'square', .14, 90); break;
      case 'beam': this.tone(1400, .9, 'sawtooth', .12, 200); this.noise(.9, 2600, .3, 900); break;
      case 'roar': this.tone(98, .7, 'sawtooth', .28, 48); this.tone(147, .6, 'sawtooth', .16, 62, .05); this.noise(.6, 300, .5, 120); break;
      case 'wind': this.noise(1.1, 500, .5, 1800); break;
      case 'ring': this.tone(523 * 2 ** (a * 2 / 12), .22, 'triangle', .3); this.tone(1046 * 2 ** (a * 2 / 12), .16, 'square', .07, 0, .05); break;
      case 'launch': this.noise(1.2, 180, .8, 900); this.tone(82, 1, 'triangle', .4, 220); break;
      case 'quest': up([659, 784, 988, 1319], 'triangle', .26, .07); break;
    }
  },
  music() { // klidný stroj: basa jako převod, zvonky nad ním; čím výš jsi, tím víc vesmíru
    const c = this.ctx; if (!c || c.state !== 'running' || !S.set.mus || document.hidden) return; const n = c.currentTime; if (this.next < n - .3) this.next = n + .05;
    const sp = this.fly || (S.alt >= 384 && C.n > 7), CH = sp ? [[0, 7, 11, 14], [-3, 4, 9, 12], [-7, 0, 5, 9], [-5, 2, 7, 11]] : [[0, 4, 7, 12], [-3, 0, 4, 9], [5, 9, 12, 17], [-5, 2, 7, 11]], st = 60 / (this.fly ? 126 : 92) / 4, f = k => 65.4 * 2 ** (k / 12);
    while (this.next < n + .14) {
      const i = this.step % 128, ch = CH[floor(i / 16) % 4], s = i % 16, at = this.next - n, b = this.mg;
      if (s % 8 === 0) this.tone(f(ch[0]), .5, 'triangle', .9, 0, at, b); if (s % 4 === 2) this.noise(.03, 3400, .3, 0, at, b, 3); if (s % 8 === 4) this.noise(.05, 900, .5, 300, at, b);
      const mel = [0, -1, 2, -1, 1, 3, -1, 2, -1, 1, -1, 3, 2, -1, 1, -1][(s + (i > 63 ? 5 : 0)) % 16]; if (mel >= 0 && (i < 112 || s % 4 === 0)) this.tone(f(ch[mel]) * (sp ? 8 : 4), sp ? .5 : .22, sp ? 'sine' : 'square', sp ? .5 : .16, 0, at, b);
      if (this.fly && s % 4 === 0) this.tone(110, .1, 'sine', .9, 40, at, b); this.next += st; this.step++;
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
