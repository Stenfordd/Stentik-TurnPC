// BOHOBIJEC – generování a kreslení map
const CELL = 8, CH = 96, NAVC = 16;
const noise2 = seed => { const h = (x, y) => { let n = Math.imul(x, 374761393) + Math.imul(y, 668265263) + seed | 0; n = Math.imul(n ^ n >>> 13, 1274126177); return ((n ^ n >>> 16) >>> 0) / 4294967296 }; const f = t => t * t * (3 - 2 * t); const s = (x, y) => { const a = floor(x), b = floor(y), u = f(x - a), v = f(y - b); return (h(a, b) * (1 - u) + h(a + 1, b) * u) * (1 - v) + (h(a, b + 1) * (1 - u) + h(a + 1, b + 1) * u) * v }; s.h = h; return s };

class World {
  constructor(size, biome, seed) { this.S = size; this.biome = biome; this.seed = seed; this.n = ceil(size / CELL) + 1; this.f = new Float32Array(this.n * this.n); this.props = []; this.objs = []; this.chunks = {}; this.N = noise2(seed) }
  F(x, y) { const n = this.n, a = x / CELL, b = y / CELL, i = floor(a), j = floor(b); if (i < 0 || j < 0 || i >= n - 1 || j >= n - 1) return -40; const u = a - i, v = b - j, f = this.f, k = j * n + i; return (f[k] * (1 - u) + f[k + 1] * u) * (1 - v) + (f[k + n] * (1 - u) + f[k + n + 1] * u) * v }
  // vrátí bod zpátky na zem; true, když narazil na okraj
  keep(o, m = 3) { const f = this.F(o.x, o.y); if (f >= m) return false; const e = 4, gx = this.F(o.x + e, o.y) - this.F(o.x - e, o.y), gy = this.F(o.x, o.y + e) - this.F(o.x, o.y - e), g = hypot(gx, gy) || 1; const k = min(m - f, 6); o.x += gx / g * k; o.y += gy / g * k; return true }
  push(o) { let h = false; for (const p of this.nearProps(o.x, o.y)) { const dx = o.x - p.x, dy = o.y - p.y, d = hypot(dx, dy) || .1, s = p.r + o.r * .7; if (d < s) { o.x = p.x + dx / d * s; o.y = p.y + dy / d * s; h = true } } return h }
  nearProps(x, y) { if (!this.pg) { this.pg = {}; for (const p of this.props) if (p.r) for (let i = -1; i <= 1; i++)for (let j = -1; j <= 1; j++) { const k = (floor(p.x / 32) + i) + ',' + (floor(p.y / 32) + j); (this.pg[k] = this.pg[k] || []).push(p) } } return this.pg[floor(x / 32) + ',' + floor(y / 32)] || [] }
  // navigace: šíření do šířky od cíle
  nav(tx, ty, out) { const n = ceil(this.S / NAVC); if (!this.ng) { this.ng = new Uint8Array(n * n); for (let j = 0; j < n; j++)for (let i = 0; i < n; i++) { const x = i * NAVC + 8, y = j * NAVC + 8; this.ng[j * n + i] = this.F(x, y) > 3 && !this.props.some(p => p.r > 5 && hypot(p.x - x, p.y - y) < p.r + 3) ? 1 : 0 } this.nn = n } const g = this.ng, D = out || new Int16Array(n * n); D.fill(-1); const q = this.q || (this.q = new Int32Array(n * n)); let a = 0, b = 0; const si = clamp(floor(tx / NAVC), 0, n - 1), sj = clamp(floor(ty / NAVC), 0, n - 1); const sd = k => { if (D[k] < 0) { D[k] = 0; q[b++] = k } }; sd(sj * n + si); if (!g[sj * n + si]) for (let r = 1; r < 5 && b < 2; r++)for (let v = -r; v <= r; v++)for (let u = -r; u <= r; u++) { const i = si + u, j = sj + v; if (i >= 0 && j >= 0 && i < n && j < n && g[j * n + i]) sd(j * n + i) } while (a < b) { const c = q[a++], i = c % n, d = D[c] + 1; for (const o of [1, -1, n, -n]) { const k = c + o; if (k < 0 || k >= n * n || (o === 1 && i === n - 1) || (o === -1 && i === 0) || D[k] >= 0 || !g[k]) continue; D[k] = d; q[b++] = k } for (const [u, v] of [[1, 1], [1, -1], [-1, 1], [-1, -1]]) { const x = i + u, k = c + u + v * n; if (x < 0 || x >= n || k < 0 || k >= n * n || D[k] >= 0 || !g[k] || !(g[c + u] || g[c + v * n])) continue; D[k] = d; q[b++] = k } } return D }
  dirTo(D, x, y) { const n = this.nn, i = floor(x / NAVC), j = floor(y / NAVC); let best = 1e9, bx = 0, by = 0; for (let v = -1; v <= 1; v++)for (let u = -1; u <= 1; u++) { const a = i + u, b = j + v; if (a < 0 || b < 0 || a >= n || b >= n) continue; const d = D[b * n + a]; if (d < 0) continue; let ta = a, tb = b; if (u && v) { const h = D[j * n + a] >= 0, k = D[b * n + i] >= 0; if (!h && !k) continue; if (!h) ta = i; else if (!k) tb = j } const c = d + (u && v ? .4 : 0); if (c < best) { best = c; bx = ta * NAVC + 8 - x; by = tb * NAVC + 8 - y } } if (best === 1e9) for (let r = 2; r < 5 && best === 1e9; r++)for (let v = -r; v <= r; v++)for (let u = -r; u <= r; u++) { const a = i + u, b = j + v; if (a < 0 || b < 0 || a >= n || b >= n) continue; const d = D[b * n + a]; if (d >= 0 && d < best) { best = d; bx = a * NAVC + 8 - x; by = b * NAVC + 8 - y } } const h = hypot(bx, by) || 1; return [bx / h, by / h] }
  los(x0, y0, x1, y1) { const d = hypot(x1 - x0, y1 - y0), n = ceil(d / 12); for (let i = 1; i < n; i++)if (this.F(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n) < 3) return false; return true }
}
// Mapa projde jen tehdy, když se ze startu dá dojít k oběma oltářům. Nedosažitelné bedny se odstraní.
function makeMap(seed, biome) {
  for (let t = 0; t < 8; t++) { const w = genMap(seed + t * 104729, biome), D = w.nav(w.start.x, w.start.y), n = w.nn, ok = o => { const y = o.y + (o.k === 'oltar' ? 28 : 10), i = floor(o.x / NAVC), j = floor(y / NAVC); for (let u = -1; u <= 1; u++)for (let v = -1; v <= 1; v++)if (D[(j + v) * n + i + u] >= 0) return true; return false }; if (t < 7 && w.objs.some(o => o.k === 'oltar' && !ok(o))) continue; w.objs = w.objs.filter(ok); return w }
}
function genMap(seed, biome) {
  const S = 1900, w = new World(S, biome, seed), R = seeded(seed * 7 + 1), N = w.N, nodes = [];
  for (let t = 0; t < 1600 && nodes.length < 23; t++) { const r = 66 + R() * 50, x = 150 + R() * (S - 300), y = 150 + R() * (S - 300); if (nodes.every(q => hypot(q.x - x, q.y - y) > q.r + r + 26)) nodes.push({ x, y, r, e: [] }) }
  const edges = [], inT = [0], out = nodes.map((_, i) => i).slice(1), D = (a, b) => hypot(nodes[a].x - nodes[b].x, nodes[a].y - nodes[b].y);
  while (out.length) { let b = null; for (const i of inT) for (const j of out) { const d = D(i, j); if (!b || d < b.d) b = { i, j, d } } edges.push([b.i, b.j]); inT.push(b.j); out.splice(out.indexOf(b.j), 1) }
  const all = []; for (let i = 0; i < nodes.length; i++)for (let j = i + 1; j < nodes.length; j++)if (!edges.some(e => (e[0] === i && e[1] === j) || (e[0] === j && e[1] === i))) all.push([i, j]); all.sort((a, b) => D(...a) - D(...b)); edges.push(...all.slice(0, 9));
  for (const [a, b] of edges) { nodes[a].e.push(b); nodes[b].e.push(a) }
  const segs = edges.map(([a, b]) => { const A = nodes[a], B = nodes[b], mx = (A.x + B.x) / 2 + (R() - .5) * 60, my = (A.y + B.y) / 2 + (R() - .5) * 60, h = 28 + R() * 10; return [[A.x, A.y, mx, my, h], [mx, my, B.x, B.y, h]] }).flat();
  for (let j = 0; j < w.n; j++)for (let i = 0; i < w.n; i++) { const x = i * CELL, y = j * CELL; let v = -60; let v0 = -999; for (const q of nodes) v0 = max(v0, q.r - hypot(x - q.x, (y - q.y) * 1.1)); if (v0 > -60) v = max(v, v0 + (N(x / 34, y / 34) - .5) * 44); let c1 = -999; for (const [x0, y0, x1, y1, h] of segs) { const dx = x1 - x0, dy = y1 - y0, t = clamp(((x - x0) * dx + (y - y0) * dy) / (dx * dx + dy * dy || 1), 0, 1); const c = h - hypot(x - x0 - dx * t, y - y0 - dy * t); if (c > c1) c1 = c } if (c1 > -30) v = max(v, c1 + (N(x / 20 + 50, y / 20) - .5) * 12); const ed = min(x, y, S - x, S - y); w.f[j * w.n + i] = min(v, ed - 40) }
  // start a nejvzdálenější uzly pro oltáře
  const far = s => { const d = nodes.map(() => 1e9); d[s] = 0; for (let k = 0; k < 40; k++) for (const [a, b] of edges) { const c = D(a, b); d[a] = min(d[a], d[b] + c); d[b] = min(d[b], d[a] + c) } return d };
  const s0 = floor(R() * nodes.length), d0 = far(s0), ord = nodes.map((_, i) => i).filter(i => i !== s0).sort((a, b) => d0[b] - d0[a]); const a1 = ord[0], d1 = far(a1), a2 = ord.slice(1).sort((a, b) => (d1[b] + d0[b]) - (d1[a] + d0[a]))[0];
  w.start = { x: nodes[s0].x, y: nodes[s0].y }; w.nodes = nodes; const pts = []; const free = (x, y, m, g) => w.F(x, y) > m && pts.every(p => hypot(p[0] - x, p[1] - y) > g + p[2]);
  pts.push([w.start.x, w.start.y, 30]);
  const gods = [...BIOMES[biome].gods], g1 = gods.splice(floor(R() * 3), 1)[0], g2 = gods.splice(floor(R() * 2), 1)[0];
  [[a1, g1], [a2, g2]].forEach(([i, g]) => { const q = nodes[i]; w.objs.push({ k: 'oltar', x: q.x, y: q.y, god: g, t: 0 }); w.props.push({ k: 'oltar', x: q.x, y: q.y - 4, r: 15, god: g }); pts.push([q.x, q.y, 34]) });
  const put = (k, m = 14, g = 26, o = {}) => { for (let t = 0; t < 260; t++) { const x = 60 + R() * (S - 120), y = 60 + R() * (S - 120); if (free(x, y, m, g)) { w.objs.push({ k, x, y, t: 0, ...o }); pts.push([x, y, 14]); return true } } };
  // tábory: čím dál od startu, tím silnější. Každý hlídá bednu, která je po vyčištění zadarmo
  w.camps = []; const cn = nodes.map((_, i) => i).filter(i => i !== s0 && i !== a1 && i !== a2).sort((a, b) => d0[a] - d0[b]).filter((_, k) => k < 1 || k % 2 === 0); cn.forEach((i, k) => { const q = nodes[i], c = { x: q.x, y: q.y, tier: k < cn.length * .4 ? 0 : k < cn.length * .8 ? 1 : 2, on: 0, done: 0, al: 0, n: 0 }; w.camps.push(c); w.objs.push({ k: 'chest3', x: q.x, y: q.y, t: 0, camp: c }); w.props.push({ k: 'ohen', x: q.x - 24, y: q.y + 14, r: 4 }, { k: 'vlajka', x: q.x + 25, y: q.y - 6, r: 4 }); pts.push([q.x, q.y, 34]) });
  for (let i = 0; i < 11; i++)put('chest0'); for (let i = 0; i < 3; i++)put('chest1', 18); if (R() < .6) put('chest2', 20);
  for (let i = 0; i < 3; i++)put('nahoda'); put('krev'); put('totem', 30); put('totem', 30); put('kotel', 18, 26, { seed: floor(R() * 1e6) }); if (R() < .6) put('kotel', 18, 26, { seed: floor(R() * 1e6) });
  const pk = BIOMES[biome].props; for (let i = 0; i < 215; i++)for (let t = 0; t < 30; t++) { const x = 50 + R() * (S - 100), y = 50 + R() * (S - 100), k = pick(pk, R); if (free(x, y, 20, 16)) { w.props.push({ k, x, y, r: PROPR[k] }); if (k === 'brana') { w.props.push({ k: '', x: x - 11, y, r: 4 }, { k: '', x: x + 11, y, r: 4 }) } pts.push([x, y, 6]); break } }
  return w;
}
function makeArena(god, seed, biome) {
  const S = 520, w = new World(S, biome, seed), c = S / 2, Rr = god === 'drak' ? 152 : 142; w.arena = god; w.c = c; w.R = Rr; w.camps = [];
  for (let j = 0; j < w.n; j++)for (let i = 0; i < w.n; i++) { const x = i * CELL - c, y = j * CELL - c, a = atan2(y, x); w.f[j * w.n + i] = Rr + sin(a * 8) * 1.5 - hypot(x, y) }
  w.start = { x: c, y: c + Rr - 34 }; const ringP = (k, n, r, o = 0) => { for (let i = 0; i < n; i++) { const a = o + i / n * TAU; w.props.push({ k, x: c + cos(a) * r, y: c + sin(a) * r, r: PROPR[k] || 7 }) } };
  if (god === 'ra') ringP('obelisk', 4, 78, PI / 4); if (god === 'anubis') ringP('sarko', 4, 100, PI / 4); if (god === 'odin') ringP('runa', 6, 126, .5); if (god === 'loki') ringP('krystal', 5, 118, .3); if (god === 'nezha') ringP('lucerna', 6, 128, 0);
  return w;
}
const BP = [
  { g: ['#b9773f', '#cd8f50', '#dca564', '#e8ba7b'], hi: '#f6d9a0', p: ['#a86a45', '#b97c52', '#c98f63'], pg: '#8a5238', c: ['#5a2c26', '#7a3f2c', '#9c5836', '#b87444'], v: ['#2a1420', '#351a26', '#43222c'], s: '#7a4a2c' },
  { g: ['#a9c3d6', '#bdd3e2', '#d0e2ed', '#e2eff5'], hi: '#ffffff', p: ['#6f9cbc', '#82aecb', '#98c1d9'], pg: '#5a86a8', c: ['#243349', '#33475f', '#465f7a', '#5f7d97'], v: ['#0e2436', '#123048', '#1a4058'], s: '#7f9fb8' },
  { g: ['#4b8a63', '#589a6b', '#68aa73', '#7cba7d'], hi: '#b5dc97', p: ['#9a927f', '#ada590', '#bfb8a3'], pg: '#7b7568', c: ['#3a3a4c', '#505165', '#6a6b7e', '#868797'], v: ['#c98fa0', '#dba9ae', '#ebc4bd'], s: '#3f7458' },
];
function paintChunk(w, cx, cy) {
  const c = document.createElement('canvas'); c.width = c.height = CH; const z = c.getContext('2d'), im = z.createImageData(CH, CH), D = im.data, P = BP[BIOMES[w.biome].sc], N = w.N, sc = BIOMES[w.biome].sc, X0 = cx * CH, Y0 = cy * CH, gc = w.arena && hx(GODS[w.arena].col);
  const mem = {}, col = h => mem[h] || (mem[h] = hx(h)), DH = 26;
  for (let i = 0; i < CH; i++) {
    const x = X0 + i; let last = -999; for (let j = -DH; j < 0; j++) if (w.F(x, Y0 + j) > 0) last = Y0 + j;
    for (let j = 0; j < CH; j++) {
      const y = Y0 + j, f = w.F(x, y), r = N.h(x, y); let q, k = 1;
      if (f > 0) {
        last = y; const big = N(x / 46, y / 46), m = N(x / 13 + 9, y / 13); let s = (big > .6 ? 2 : big < .36 ? 0 : 1) + (m > .7 ? 1 : 0); if (r > .97) s++; else if (r < .025) s--;
        q = P.g[clamp(s, 0, 3)];
        if (sc === 0) { const rp = sin((x * .16 + y * .55) + N(x / 22, y / 22) * 9); if (rp > .93) q = P.g[clamp(s + 1, 0, 3)] } if (sc === 1 && m < .24) q = P.p[r > .5 ? 1 : 2]; if (sc === 2) { if (r > .93 && m > .4) q = P.hi; if (r < .004) q = pick(['#ffc6cf', '#fff3a0', '#ffffff'], () => N.h(y, x)) }
        const pv = N(x / 60 + 30, y / 60 + 7); if (w.arena || pv > .64) { const bw = sc === 2 ? 16 : 20, row = floor(y / 12), tx = x + (row & 1) * bw / 2, lx = ((tx % bw) + bw) % bw, ly = ((y % 12) + 12) % 12, t = N.h(floor(tx / bw), row); if (w.arena || pv > .665 + t * .05) q = lx < 1 || ly < 1 ? P.pg : P.p[t > .66 ? 2 : t > .3 ? 1 : 0] }
        if (w.arena) { const dx = x - w.c, dy = y - w.c, d = hypot(dx, dy), a = atan2(dy, dx), R0 = w.R; let e = 0; if (abs(d - (R0 - 14)) < 1.2 || abs(d - 60) < 1.2 || abs(d - 54) < .7) e = .75; else if (d > R0 - 26 && d < R0 - 17 && (floor((a + PI) * 14) % 3 === 0) && (floor(d) % 5 < 3)) e = .6; else if (d < 54 && abs(((a * 3 / PI + 6) % 1) - .5) < 2.2 / max(8, d) && d > 14) e = .5; else if (d < 11) e = .55; if (e) { const b = col(q); D[(j * CH + i) * 4] = b[0] * (1 - e) + gc[0] * e; D[(j * CH + i) * 4 + 1] = b[1] * (1 - e) + gc[1] * e; D[(j * CH + i) * 4 + 2] = b[2] * (1 - e) + gc[2] * e; D[(j * CH + i) * 4 + 3] = 255; continue } }
        if (f < 1.6) q = P.hi; else if (f < 3.2) k = .9; if (w.F(x, y - 3) <= 0) k = 1.06;
      } else {
        const d = y - last; if (d <= DH) { let s = N(x / 5, y / 9) > .55 ? 2 : 1; if (sc === 0) s = (floor((y - last + N(x / 9, 3) * 4) / 5) % 2) + 1; if (N(x / 3, 40) > .72) s--; if (d < 3) s = 3; if (d > DH - 9) s = max(0, s - 1); if (d > DH - 4 && r > .5) s = 0; q = P.c[clamp(s, 0, 3)]; k = 1 - d / DH * .45 }
        else { const v = N(x / 50, y / (sc === 2 ? 20 : 34)) * .7 + N(x / 16, y / (sc === 2 ? 7 : 11)) * .3; q = P.v[v > .6 ? 2 : v > .42 ? 1 : 0]; if (sc === 1 && v > .74) q = '#bfd4e4'; if (sc === 2 && v > .66) q = '#fbe6d8'; if (sc !== 2 && r > .992) q = P.v[2] }
      }
      const b = col(q), o = (j * CH + i) * 4; D[o] = b[0] * k; D[o + 1] = b[1] * k; D[o + 2] = b[2] * k; D[o + 3] = 255;
    }
  }
  z.putImageData(im, 0, 0); return c;
}
function chunk(w, cx, cy) { const k = cx + ',' + cy; return w.chunks[k] || (w.chunks[k] = paintChunk(w, cx, cy)) }
