// Zvuk: měkké tóny naladěné do stupnice světa, žádné pípání
const SC = [[0, 2, 4, 7, 9], [0, 3, 5, 7, 10], [0, 1, 5, 7, 8], [0, 2, 5, 7, 11], [0, 3, 5, 6, 10], [0, 2, 5, 7, 10], [0, 4, 7, 9, 11], [0, 2, 3, 7, 9], [0, 4, 5, 7, 11], [0, 3, 6, 7, 10], [0, 1, 6, 7, 11]], ROOT = [0, -3, 2, 5, -5, 0, 7, -2, 4, -4, -7];
const SND = {
  ctx: null, t: {}, next: 0, bar: 0, deg: 0,
  unlock() {
    if (!this.ctx) {
      const A = window.AudioContext || window.webkitAudioContext; if (!A) return; try { this.ctx = new A() } catch (e) { return } const c = this.ctx; this.out = c.createDynamicsCompressor(); this.out.connect(c.destination); this.fx = c.createGain(); this.fx.gain.value = .5; this.fx.connect(this.out); this.mg = c.createGain(); this.mg.gain.value = .16; this.mg.connect(this.out);
      const d = c.createDelay(1), g = c.createGain(), f = c.createBiquadFilter(); d.delayTime.value = .27; g.gain.value = .32; f.type = 'lowpass'; f.frequency.value = 1800; this.echo = c.createGain(); this.echo.gain.value = .4; this.echo.connect(d); d.connect(f); f.connect(g); g.connect(d); g.connect(this.out);
      const b = c.createBuffer(1, c.sampleRate, c.sampleRate), q = b.getChannelData(0); for (let i = 0; i < q.length; i++) q[i] = random() * 2 - 1; this.nb = b;
    } if (this.ctx.state !== 'running') this.ctx.resume().catch(() => { });
  },
  tone(f, d, type = 'sine', v = .2, to, at = 0, bus, a = .005) { const c = this.ctx, t = c.currentTime + at, o = c.createOscillator(), g = c.createGain(); o.type = type; o.frequency.setValueAtTime(f, t); if (to) o.frequency.exponentialRampToValueAtTime(max(20, to), t + d); g.gain.setValueAtTime(0, t); g.gain.linearRampToValueAtTime(v, t + a); g.gain.exponentialRampToValueAtTime(.0008, t + d); o.connect(g); g.connect(bus || this.fx); if (!bus) g.connect(this.echo); o.start(t); o.stop(t + d + .03) },
  noise(d, f, v = .2, to, at = 0, bus, q = .8, type = 'bandpass') { const c = this.ctx, t = c.currentTime + at, s = c.createBufferSource(), b = c.createBiquadFilter(), g = c.createGain(); s.buffer = this.nb; b.type = type; b.Q.value = q; b.frequency.setValueAtTime(f, t); if (to) b.frequency.exponentialRampToValueAtTime(to, t + d); g.gain.setValueAtTime(v, t); g.gain.exponentialRampToValueAtTime(.001, t + d); s.connect(b); b.connect(g); g.connect(bus || this.fx); s.start(t, random() * .5); s.stop(t + d + .02) },
  f(i, o = 0) { const w = worldAt(max(0, S.d)) % WN, s = SC[w]; return 130.8 * 2 ** ((ROOT[w] + s[((i % 5) + 5) % 5] + 12 * (floor(i / 5) + o)) / 12) },
  play(k, a = 0) {
    if (!S.set.snd || !this.ctx || this.ctx.state !== 'running') return; const n = this.ctx.currentTime, gap = { kill: .07, bump: .05, boom: .09, zap: .1 }[k] || .04; if (n - (this.t[k] || 0) < gap) return; this.t[k] = n; const seq = (l, v = .12, s = .07, d = .5) => l.forEach((i, j) => this.tone(this.f(i, 1), d, 'triangle', v, 0, j * s));
    switch (k) {
      case 'kill': this.deg = n - (this.tk || 0) < .6 ? (this.deg + 1) % 10 : floor(random() * 3); this.tk = n; this.tone(this.f(this.deg, 1), .32, 'sine', .11); this.tone(this.f(this.deg, 2), .1, 'triangle', .035); this.noise(.04, 2600, .05); break;
      case 'bump': this.tone(95, .1, 'sine', .22, 52); break;
      case 'crit': this.tone(this.f(7, 1), .18, 'triangle', .08); break;
      case 'gold': seq([4, 7], .09, .06, .4); break;
      case 'boom': this.noise(.45, 380, .5, 60, 0, null, .7, 'lowpass'); this.tone(88, .4, 'sine', .4, 32); break;
      case 'zap': this.noise(.12, 5200, .16, 1500); this.tone(this.f(9, 1), .1, 'sawtooth', .025, this.f(4, 1)); break;
      case 'beam': this.tone(this.f(5, 2), .35, 'sawtooth', .04, this.f(0, 1)); this.noise(.3, 3000, .08, 800); break;
      case 'dash': this.noise(.16, 700, .2, 3000); this.tone(this.f(0, 1), .16, 'triangle', .1, this.f(5, 1)); break;
      case 'bounce': this.tone(150, .3, 'sine', .28, 480); break;
      case 'frost': seq([9, 7, 5], .05, .05, .6); break;
      case 'hole': this.tone(52, 1.8, 'sine', .3, 34, 0, null, .2); break;
      case 'chest': seq([0, 2, 4, 7, 9], .11, .07, .7); break;
      case 'take': seq([2, 5, 9], .11, .06, .6); break;
      case 'mile': seq([0, 4, 5, 9, 12], .12, .08, .9); break;
      case 'combo': seq([0, 2, 5, 7, 10, 14], .12, .09, 1.1); this.tone(this.f(0, 0), 1.4, 'triangle', .16); break;
      case 'boss': this.tone(this.f(0, -1), 1.6, 'sawtooth', .06, 0, 0, null, .1); this.tone(this.f(3, -1), 1.6, 'sawtooth', .04, 0, .15, null, .1); break;
      case 'win': [0, 2, 4, 5, 7, 9, 10, 14].forEach((i, j) => this.tone(this.f(i, 0), 1.8, 'triangle', .13, 0, j * .1)); this.noise(1.4, 300, .3, 60, 0, null, .6, 'lowpass'); break;
      case 'heat': this.noise(.8, 300, .25, 2400); this.tone(this.f(0, 0), .8, 'sawtooth', .05, this.f(5, 0)); break;
      case 'buy': this.tone(this.f(5 + floor(random() * 3), 1), .12, 'triangle', .09); break;
      case 'ui': this.tone(this.f(7, 1), .06, 'sine', .07); break;
      case 'no': this.tone(110, .12, 'triangle', .12, 88); break;
    }
  },
  music() { // pomalé plochy ve stupnici světa, občas zvonek; u strážce tlumený tep
    const c = this.ctx; if (!c || c.state !== 'running' || !S.set.mus || document.hidden) return; const n = c.currentTime; if (this.next < n - 1) this.next = n + .05; const st = 60 / 84 / 2;
    while (this.next < n + .3) { const i = this.bar % 32, at = this.next - n, b = this.mg, r = [0, 3, 1, 4][floor(i / 8)]; if (i % 8 === 0) for (const k of [0, 2, 4]) this.tone(this.f(r + k, -1 + (k > 0 ? 1 : 0)), 3.6, 'triangle', .22, 0, at, b, 1.1); if (bossNear() && i % 2 === 0) this.tone(58, .2, 'sine', .9, 40, at, b); if (S.heatT > 0) this.noise(.05, 7000, .15, 0, at, b); if ([3, 6, 13, 18, 22, 27][floor(random() * 6)] === i) this.tone(this.f(r + pick([5, 7, 9]), 1), 1.6, 'sine', .3, 0, at, b); this.next += st; this.bar++ }
  },
};
