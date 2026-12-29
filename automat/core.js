// PROKLETÝ AUTOMAT – pravidla bez zobrazení (běží i v Node kvůli simulaci)
const { min, max, floor, ceil, round, random, sqrt, abs, sin, cos, PI, exp } = Math, TAU = PI * 2;
const pick = (a, r = random) => a[floor(r() * a.length)], arr = (n, f) => Array.from({ length: n }, (_, i) => typeof f === 'function' ? f(i) : f);
let S = { set: { en: 0 } }, R = null;
const EN = () => S.set.en, L = (cs, en) => EN() ? en : cs, T = a => a[EN() ? 1 : 0];
const dec = v => { const s = String(round(v * 100) / 100); return EN() ? s : s.replace('.', ',') };
const UN = ['', 'K', 'M', 'B', 'T'];
function num(v) { if (!isFinite(v)) return '∞'; v = floor(v + 1e-6); if (v < 1e4) return String(v); let e = floor(Math.log10(v) / 3 + 1e-9), m = v / 1000 ** e; if (m >= 999.5) { e++; m /= 1000 } const u = e < 5 ? UN[e] : String.fromCharCode(97 + floor((e - 5) / 26), 97 + (e - 5) % 26), s = (m >= 100 ? m.toFixed(0) : m >= 10 ? m.toFixed(1) : m.toFixed(2)).replace(/(\.\d*?)0+$/, '$1').replace(/\.$/, ''); return (EN() ? s : s.replace('.', ',')) + u }
const ROUNDS = 12, SPINS = 6, ZAS = 4;
const NBR = arr(N20, i => { const x = i % W5, y = floor(i / W5), a = []; for (let v = y - 1; v <= y + 1; v++) for (let u = x - 1; u <= x + 1; u++) if ((u !== x || v !== y) && u >= 0 && v >= 0 && u < W5 && v < H4) a.push(v * W5 + u); return a });
const isCorner = i => i === 0 || i === 4 || i === 15 || i === 19, isMid = i => { const x = i % 5, y = floor(i / 5); return x > 0 && x < 4 && y > 0 && y < 3 };
const rel = id => R.rel[id] || 0, tag = (id, t) => id && SYM[id].t.includes(t);
const card = (id, p = 0) => ({ u: ++R.uid, id, p, t: 0 });
const TARGETS = [40, 75, 130, 210, 340, 560, 900, 1500, 2500, 4200, 7200, 13000];
const baseTarget = r => r <= ROUNDS ? TARGETS[r - 1] : TARGETS[ROUNDS - 1] * 2.1 ** (r - ROUNDS) * 1.06 ** ((r - ROUNDS) * (r - ROUNDS - 1) / 2);
const target = () => ceil(baseTarget(R.round) * (1 + .15 * rel('rohy')) * 1.18 ** R.heat * (PACT.find(p => p.id === R.pact).k || 1) * R.grow);
function newRun(pact = 'zaklad', heat = 0) {
  const p = PACT.find(q => q.id === pact); R = { v: 1, pact, heat, uid: 0, deck: [], rel: {}, round: 0, spin: 0, spins: SPINS, score: 0, zas: ZAS, tok: 4 + (p.tok || 0), grid: arr(N20, null), lock: [], phase: 'spin', demon: null, dem: [], offer: null, shop: null, grow: 1, bet: 0, betUsed: 0, last: 0, best: 0, total: 0, spun: 0, killed: 0, endless: 0 };
  if (p.deck) for (const id of p.deck) R.deck.push(card(id)); else { for (let i = 0; i < 12; i++) R.deck.push(card(rollSym(i < 8 ? 0 : i < 11 ? 1 : 2))); for (let i = 0; i < 3; i++) addRel(rollRel([0, 1][i % 2])) }
  for (const k in p.rel) addRel(k, p.rel[k]); const d = Object.keys(DEMON).filter(k => k !== 'pandemon'); d.sort(() => random() - .5); R.dem = d; startRound(); return R;
}
const addRel = (id, n = 1) => { R.rel[id] = (R.rel[id] || 0) + n };
const rollSym = r => pick(SK.filter(k => SYM[k].r === r)), rollRel = r => pick(RK.filter(k => REL[k].r === r && !(REL[k].max && rel(k) >= REL[k].max)));
const demonFor = r => r % 3 ? null : r === ROUNDS || (r > ROUNDS && r % 6 === 0) ? 'pandemon' : R.dem[(r / 3 - 1) % R.dem.length];
function startRound() { R.round++; R.demon = demonFor(R.round); R.spin = 0; R.spins = SPINS + rel('zebrik'); R.score = 0; R.grow = 1; R.bet = 0; R.betUsed = 0; R.last = 0; R.zas = R.demon === 'lakomec' ? 1 : ZAS + rel('paka'); R.lock = []; R.grid = arr(N20, null); R.phase = 'spin'; R.offer = null; R.shop = null }
const banned = () => { if (R.demon !== 'soudce') return null; const c = {}; let b = null; for (const k of R.deck) { c[k.id] = (c[k.id] || 0) + 1; if (!b || c[k.id] > c[b]) b = k.id } return b };
const shuffle = a => { for (let i = a.length - 1; i > 0; i--) { const j = floor(random() * (i + 1));[a[i], a[j]] = [a[j], a[i]] } return a };
const roll = c => { if (c && c.id === 'kostka') c.x = 1 + floor(random() * 6); return c };
function spinGrid() { // zamčené zůstanou, zbytek balíčku se rozhází
  const keep = {}; for (const i of R.lock) if (R.grid[i]) keep[i] = R.grid[i]; const used = new Set(Object.values(keep)), rest = shuffle(R.deck.filter(c => !used.has(c))), free = arr(N20, i => i).filter(i => !keep[i]), cells = shuffle(free.slice()), g = arr(N20, i => keep[i] || null);
  rest.slice(0, free.length).forEach((c, k) => g[cells[k]] = roll(c)); return g;
}
const G = {
  spin() { if (R.phase !== 'spin') return false; R.grid = spinGrid(); R.kept = R.lock.filter(i => R.grid[i]); R.lock = []; R.spin++; R.spun++; R.phase = 'act'; return true },
  lock(i) { if (R.phase !== 'act' || !R.grid[i]) return false; if (R.lock.includes(i)) { R.lock = R.lock.filter(q => q !== i); R.zas++; return true } if (R.zas < 1) return false; R.zas--; R.lock.push(i); return true },
  shift(y, d = 1) { if (R.phase !== 'act' || R.zas < 1) return false; R.zas--; const r = R.grid.slice(y * W5, y * W5 + W5), n = arr(W5, x => r[(x - d + W5) % W5]); for (let x = 0; x < W5; x++) R.grid[y * W5 + x] = n[x]; const mv = i => floor(i / W5) === y ? y * W5 + (i % W5 + d + W5) % W5 : i; R.lock = R.lock.map(mv); R.kept = (R.kept || []).map(mv); return true },
  respin(x) { if (R.phase !== 'act' || R.zas < 1) return false; const cells = arr(H4, y => y * W5 + x).filter(i => !R.lock.includes(i)); if (!cells.length) return false; R.zas--; const on = new Set(R.grid.filter((c, i) => c && !cells.includes(i))), pool = shuffle(R.deck.filter(c => !on.has(c))); shuffle(cells).forEach((i, k) => R.grid[i] = pool[k] ? roll(pool[k]) : null); return true },
  bet() { if (R.phase !== 'spin' || R.betUsed || R.last <= 0) return false; R.bet = R.bet ? 0 : 1; return true },
  score() { if (R.phase !== 'act') return null; const e = evalGrid(); commit(e); return e },
  pick(k) { if (R.phase !== 'pick') return false; if (k >= 0) { const id = R.offer[k]; if (!id) return false; R.deck.push(card(id)); see('sym', id) } else R.tok++; R.offer = null; after(); return true },
  payout() { if (R.score < target() || !['spin'].includes(R.phase)) return false; endRound(); return true }, // zaplatit dřív: 2 žetony za každé ušetřené zatočení
  buy(k) { const o = R.shop && R.shop.rel[k]; if (!o || R.tok < o.c) return false; R.tok -= o.c; addRel(o.id); see('rel', o.id); R.shop.rel[k] = null; return true },
  reroll() { if (!R.shop || R.tok < R.shop.rr) return false; R.tok -= R.shop.rr; R.shop.rr++; R.shop.rel = shopRel(); return true },
  remove(u) { if (!R.shop) return false; const c = rmCost(); if (R.tok < c || R.deck.length <= 5) return false; R.tok -= c; if (R.shop.free > 0) R.shop.free--; else R.shop.rm++; R.deck = R.deck.filter(q => q.u !== u); return true },
  next() { if (R.phase !== 'shop') return false; startRound(); return true },
};
const see = (k, id) => { if (S[k]) S[k][id] = (S[k][id] || 0) + 1 };
const rmCost = () => R.shop.free > 0 ? 0 : R.shop.rm;
const shopRel = () => arr(3, () => { const q = random() - .012 * R.round, r = q < .02 ? 3 : q < .14 ? 2 : q < .5 ? 1 : 0, id = rollRel(r) || rollRel(0); return { id, c: PRICE[REL[id].r] } });
function luck() { return R.deck.filter(c => c.id === 'ctyrlistek').length * .3 + rel('koule') * .4 }
function rollOffer() { const n = 3 + rel('kniha'), a = [], l = 1 + luck(), t = min(R.round, 14), w = [1, (.2 + .035 * t) * l, (.012 + .012 * t) * l * l ** .5, (.001 + .0028 * t) * l * l]; for (let g = 0; a.length < n && g < 80; g++) { let q = random() * (w[0] + w[1] + w[2] + w[3]), r = 0; while (r < 3 && (q -= w[r]) > 0) r++; const id = rollSym(r); if (!a.includes(id)) a.push(id) } return a }
const rowOf = i => floor(i / W5);
// ---- vyhodnocení: čistá funkce, vrací vše potřebné pro animaci ----
function evalGrid(g = R.grid) {
  const id = arr(N20, null), base = arr(N20, 0), mir = {}; for (let i = 0; i < N20; i++) { const c = g[i]; if (!c) continue; if (c.id === 'zrcadlo') { if (i % W5 && id[i - 1] && id[i - 1] !== 'zrcadlo') { id[i] = id[i - 1]; base[i] = base[i - 1]; mir[i] = 1 } else id[i] = 'zrcadlo' } else { id[i] = c.id; base[i] = SYM[c.id].v + c.p + (c.id === 'kostka' ? c.x || 1 : 0) } }
  const has = q => id.includes(q), clocks = has('hodiny') ? 2 : 1, dead = {}, ate = arr(N20, 0), grow = arr(N20, 0), pay = arr(N20, 0), ev = [], adds = [], ph = {};
  const gr = (i, k) => { grow[i] += (k + rel('pero')) * clocks }, V = i => base[i] + grow[i], kill = (j, by, why) => { dead[j] = by + 1; ev.push([why, by, j]); if (id[j] === 'fenix' && !mir[j]) ph[j] = V(j) };
  for (let i = 0; i < N20; i++) {
    if (!id[i] || dead[i]) continue; const nb = NBR[i].filter(j => id[j] && !dead[j]);
    switch (id[i]) {
      case 'kocka': for (const j of nb) if (id[j] === 'ryba') { kill(j, i, 'eat'); ate[i]++; gr(i, 4) } break;
      case 'mys': for (const j of nb) if (id[j] === 'syr') { kill(j, i, 'eat'); ate[i]++; gr(i, 3) } break;
      case 'kralik': for (const j of nb) if (id[j] === 'mrkev') { kill(j, i, 'eat'); ate[i]++; gr(i, 3); adds.push('kralik') } break;
      case 'orel': for (const j of nb) if (id[j] === 'had' || id[j] === 'mys') { pay[i] += 8 * V(j); kill(j, i, 'eat'); ate[i]++ } break;
      case 'drak': for (const j of nb) if (tag(id[j], 'poklad')) { const v = V(j); kill(j, i, 'eat'); ate[i]++; gr(i, v) } break;
      case 'dira': for (const j of nb) if (id[j] !== 'dira') { const v = V(j); kill(j, i, 'eat'); ate[i]++; gr(i, v) } break;
      case 'mec': for (const j of nb) if (tag(id[j], 'mrtvi')) { kill(j, i, 'cut'); pay[i] += 15 } break;
      case 'klic': { const j = nb.find(j => id[j] === 'truhla'); if (j !== undefined) { kill(j, i, 'open'); pay[i] += 30; dead[i] = i + 1 } break }
      case 'bomba': if (nb.length) { let s = 0; for (const j of nb) { s += V(j); kill(j, i, 'boom') } pay[i] += 3 * s; dead[i] = i + 1 } break;
      case 'had': gr(i, 1); break;
      case 'houba': if (nb.some(j => tag(id[j], 'rostlina'))) gr(i, 1); break;
    }
  }
  const live = i => id[i] && !dead[i], add = arr(N20, 0), mul = arr(N20, 1), cnt = f => { let n = 0; for (let i = 0; i < N20; i++) if (live(i) && f(i)) n++; return n }, blanks = g.filter(c => !c).length, deadN = Object.keys(dead).length, D = R.demon, ban = banned();
  const moon = cnt(i => id[i] === 'mesic'), sevens = cnt(i => id[i] === 'sedmicka'), und = cnt(i => tag(id[i], 'mrtvi')), tre = cnt(i => tag(id[i], 'poklad')), mag = cnt(i => id[i] === 'magnet'), eyes = cnt(i => id[i] === 'oko');
  for (let i = 0; i < N20; i++) {
    if (!live(i)) continue; const nb = NBR[i].filter(live), q = id[i], y = rowOf(i);
    switch (q) {
      case 'tresen': add[i] += nb.filter(j => id[j] === 'tresen').length; break; case 'hrozny': add[i] += cnt(j => j !== i && rowOf(j) === y && tag(id[j], 'ovoce')); break; case 'svicka': for (const j of nb) add[j] += 1; break; case 'zvonek': for (let x = 0; x < W5; x++) if (live(y * W5 + x)) add[y * W5 + x] += 2; break;
      case 'duch': add[i] += blanks; break; case 'lebka': add[i] += 3 * (und - 1); break; case 'perla': add[i] += 5 * nb.filter(j => id[j] === 'ryba').length; break; case 'diamant': add[i] += 4 * (tre - 1); break;
      case 'pes': mul[i] *= 1 + nb.filter(j => id[j] === 'kost').length; break; case 'vcela': for (const j of nb) if (tag(id[j], 'rostlina')) mul[j] *= 2; break; case 'vlk': if (moon) mul[i] *= 3; break; case 'dyne': if (y === H4 - 1) mul[i] *= 2; break;
      case 'lupa': if (y < H4 - 1 && live(i + W5)) mul[i + W5] *= 3; break; case 'hvezda': if (isCorner(i)) mul[i] *= 4; break; case 'koruna': for (const j of nb) if (tag(id[j], 'zvire')) mul[j] *= 2; break; case 'sedmicka': if (sevens > 2) mul[i] *= 7; break; case 'panda': if (!nb.some(j => tag(id[j], 'zvire'))) mul[i] *= 5; break;
    }
    if (moon && tag(q, 'zvire')) add[i] += moon; if (mag && tag(q, 'poklad')) mul[i] *= 1 + .5 * mag;
    if (isCorner(i)) add[i] += 4 * rel('roh'); if (isMid(i)) add[i] += 2 * rel('stred'); if (tag(q, 'zvire')) add[i] += 2 * rel('drapy'); if (tag(q, 'ovoce')) add[i] += 2 * rel('kos'); if (tag(q, 'rostlina')) add[i] += 2 * rel('voda'); if (tag(q, 'poklad')) add[i] += 3 * rel('sperky'); add[i] += 3 * rel('zlato');
    if (i % W5 === 0) mul[i] *= 1 + rel('sloup'); if (y === 0) mul[i] *= 1 + .75 * rel('radek'); if (ate[i]) mul[i] *= 1 + rel('bic'); if (SYM[q].r > 1) mul[i] *= 1 + rel('hvezdna'); if (R.kept && R.kept.includes(i)) mul[i] *= 1 + rel('kotva');
  }
  const lines = []; if (D !== 'cenzor') for (let y = 0; y < H4; y++) for (let s = 0; s < W5;) { const c = y * W5; if (!live(c + s)) { s++; continue } let e = s, t = null, jk = 0; while (e < W5 && live(c + e) && (id[c + e] === 'zolik' || t === null || id[c + e] === t)) { if (id[c + e] === 'zolik') jk++; else t = id[c + e]; e++ } const n = e - s; if (n >= 3) { const m = ([0, 0, 0, 2, 3, 5][n] + rel('cara')) * (jk && t ? 2 : 1); for (let x = s; x < e; x++) mul[c + x] *= m; lines.push([c + s, n, m]) } s = max(s + 1, n >= 3 ? e : s + 1) }
  let sum = 0; const out = arr(N20, 0); for (let i = 0; i < N20; i++) { if (!id[i]) continue; let v = live(i) ? (V(i) + add[i]) * mul[i] : 0; if (pay[i]) v += pay[i] * (ate[i] ? 1 + rel('bic') : 1); if ((D === 'zrout' && isCorner(i)) || (D === 'mraz' && i % W5 === W5 - 1) || (ban && id[i] === ban)) v = 0; out[i] = floor(v); sum += out[i] }
  const extra = blanks * 2 * rel('prazdno') + deadN * 8 * rel('prach'); sum += extra;
  const gm = []; const M = (k, v) => { if (v !== 1) gm.push([k, v]) }; M('krystal', 1.25 ** rel('krystal')); M('rohy', 1.6 ** rel('rohy')); M('smlouva', 1 + .02 * rel('smlouva') * R.tok); if (R.deck.length <= 16) M('miska', 1 + .5 * rel('miska')); if (R.spin === 1) M('sklenice', 1 + rel('sklenice')); if (R.spin === R.spins) M('ohen', 1 + 1.5 * rel('ohen')); M('okoR', 1 + .12 * rel('okoR') * R.zas); if (eyes) M('oko', (4 / 3) ** eyes);
  let tot = sum; for (const [, v] of gm) tot *= v; tot = floor(tot + 1e-6); let bet = 0; if (R.bet) { bet = tot >= R.last ? 2 : -1; tot = bet > 0 ? tot * 2 : 0 }
  return { id, base, grow, add, mul, out, dead, ate, pay, ev, adds, ph, mir, lines, extra, gm, sum, total: tot, bet, ban };
}
function commit(e) {
  const g = R.grid, gone = new Set(), plus = [], mult = e.id.includes('hodiny') ? 2 : 1; e.turn = []; for (let i = 0; i < N20; i++) { const c = g[i]; if (!c) continue; if (!e.mir[i]) c.p += e.grow[i]; if (e.dead[i]) { if (c.id === 'fenix') c.p += e.ph[i] || 0; else gone.add(c); R.killed++; continue } c.t++; if (c.id === 'seminko' && c.t >= 3) { e.turn.push([i, 'kvet']); c.id = 'kvet'; c.t = 0 } else if (c.id === 'vejce' && c.t >= 5) { e.turn.push([i, 'drak']); c.id = 'drak'; c.t = 0 } else if (c.id === 'svicka' && c.t >= 8) { gone.add(c); e.turn.push([i, null]) } }
  R.deck = R.deck.filter(c => !gone.has(c)); for (const id of e.adds) R.deck.push(card(id)); R.lock = R.lock.filter(i => g[i] && !gone.has(g[i])); R.grid = g.map(c => c && gone.has(c) ? null : c);
  R.score += e.total; R.total += e.total; if (e.total > R.best) R.best = e.total; if (R.bet) { R.betUsed = 1; R.bet = 0 } R.last = e.total;
  if (R.demon === 'zlodej' && R.deck.length > 5) { const c = pick(R.deck); e.stolen = c.id; R.deck = R.deck.filter(q => q !== c); R.lock = R.lock.filter(i => R.grid[i] !== c); R.grid = R.grid.map(q => q === c ? null : q) } if (R.demon === 'pandemon') R.grow *= 1.08;
  R.phase = 'pick'; R.offer = rollOffer(); return e;
}
function after() { if (R.spin >= R.spins) { if (R.score >= target()) endRound(); else if (rel('srdce') > 0) { R.rel.srdce--; if (!R.rel.srdce) delete R.rel.srdce; R.saved = R.round; endRound(true) } else R.phase = 'dead' } else R.phase = 'spin' }
function endRound(saved) {
  const left = R.spins - R.spin, g = { base: 3, left: left * 2, demon: R.demon ? 4 : 0, rel: rel('zeton') * 2 }; if (saved) g.left = 0; R.tok += g.base + g.left + g.demon + g.rel; R.gain = g;
  if (R.round === ROUNDS && !R.endless) { R.phase = 'win'; return } openShop();
}
function openShop() { R.phase = 'shop'; R.shop = { rel: shopRel(), rr: 1, rm: 2, free: rel('metla') } }
function goEndless() { R.endless = 1; openShop() }
