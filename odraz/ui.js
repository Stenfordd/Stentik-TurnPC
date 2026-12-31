// ODRAZ – obrazovky, ovládání, smyčka
const $ = s => document.querySelector(s), uiEl = $('#ui'), hudEl = $('#hud');
const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
const sprEl = (n, f, k, cls = '') => { const a = ATLAS[n], w = a[0], h = a[1]; return `<i class="spr ${cls}" style="width:${w * k}px;height:${h * k}px;background-position:${-a[2][f * 2] * k}px ${-a[2][f * 2 + 1] * k}px;background-size:${1024 * k}px auto"></i>` };
const ico = (k, s = 2, c = '') => sprEl('i_' + k, 0, s, c);
const btn = (a, t, c = '') => `<button data-a="${a}" class="${c}">${t}</button>`;
const fmtT = t => floor(t / 60) + ':' + String(floor(t % 60)).padStart(2, '0');
const dayKey = () => { const d = new Date(); return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0') };
const SRC = { ram: ['Náraz', null], bomb: ['Bombíci', null], spine: ['Bodliny', null] };
let selH = S.hero, selC = min(S.crown, S.maxCrown), tab = 'items', back = 'title', giveUp = 0;
const UI = {
  show(h, cls = '') { if (h) $('#hint').className = ''; uiEl.className = cls; uiEl.innerHTML = h; uiEl.hidden = !h; uiEl.scrollTop = 0; this.at = performance.now(); hudEl.hidden = G.st !== 'play' && G.st !== 'reward' && G.st !== 'pause'; $('#items').hidden = hudEl.hidden; if (G.st !== 'play') $('#doors').innerHTML = '' },
  play() { this.show('') },
  title() {
    G.st = 'title'; if (!G.demo || !R) demo(); const dk = S.daily[dayKey()];
    this.show(`<div class="t"><h1 aria-label="Odraz">${sprEl('panda_r', 0, 3.4)}<span>DRAZ</span></h1><nav>${S.run ? btn('cont', `Pokračovat<small>${WORLDS[floor(S.run.room / 5) % 3].n}, místnost ${S.run.room + 1}</small>`, 'big') + btn('hero', 'Nová hra') : btn('hero', 'Hrát', 'big')}<div class="row">${btn('daily', `Denní výzva${dk ? `<small>dnes ${dk.r}. místnost</small>` : ''}`)}${btn('coll', 'Sbírka')}</div>${btn('set', 'Nastavení', 'q')}</nav>${S.best ? `<p class="rec">Nejdál: ${S.best}. místnost${S.wins ? `, výhry: ${S.wins}` : ''}</p>` : ''}</div>`, 'title');
  },
  hero() {
    G.st = 'menu'; const c = Object.entries(HEROES).map(([k, h]) => { const u = !h.un || S.un[h.un]; return `<button class="card hero ${selH === k ? 'on' : ''}" data-a="${u ? 'pick:' + k : 'no'}" ${u ? '' : 'disabled'}>${sprEl(k + '_s', 0, 2.4, u ? '' : 'dark')}<span><b>${u ? h.n : 'Zamčeno'}</b><em>${u ? `${h.hp} života, náraz ${h.dmg}, skoky ${h.ch}` : ''}</em>${u ? h.p : esc(FEATS[h.un].d)}</span></button>` }).join('');
    this.show(`<h2>Kdo půjde na trůn?</h2><div class="col">${c}</div>${S.maxCrown ? `<div class="crown">${btn('c-', '−', 'sq')}<div>${ico('d_boss', 1.4)}<b>${selC ? selC + '. koruna' : 'Bez koruny'}</b><p>${CROWNS[selC]}${selC > 1 ? ' Platí i všechny předchozí.' : ''}</p></div>${btn('c+', '+', 'sq')}</div>` : ''}${btn('start', 'Do boje', 'big')}${btn('title', 'Zpět', 'q')}`, 'panel');
  },
  reward(kind, L) {
    G.st = 'reward'; G.off = L; G.kind = kind; const t = { item: 'Vyber si jeden', elite: 'Kořist z elity', boss: 'Kořist z bosse', dupl: 'Který chceš dvakrát?' }[kind];
    this.show(`<h2>${t}</h2><div class="col">${L.map(k => { const i = ITEMS[k], n = has(k); return `<button class="card it r${i.r}" data-a="take:${k}">${ico(k, 2.3)}<span><b>${i.n}</b><em>${RAR[i.r]}${n ? `, máš ${n}×` : ''}</em>${i.d(n + 1)}</span></button>` }).join('')}</div>${kind !== 'dupl' && R.re > 0 ? btn('re', `Zamíchat znovu (${R.re})`, 'q') : ''}`, 'panel mid');
  },
  pause() {
    if (G.st !== 'play' && G.st !== 'reward') return; this.prev = G.st; G.st = 'pause'; giveUp = 0; const it = Object.keys(R.items);
    this.show(`<h2>Pauza</h2>${btn('resume', 'Pokračovat', 'big')}<p class="rec">${WORLDS[wi()].n}, místnost ${R.room + 1}${R.crown ? `, ${R.crown}. koruna` : ''}, čas ${fmtT(R.t)}</p>${this.sets()}${it.length ? `<div class="list">${it.map(k => `<div>${ico(k, 1.5)}<span><b>${ITEMS[k].n}${R.items[k] > 1 ? ` ${R.items[k]}×` : ''}</b>${ITEMS[k].d(R.items[k])}</span></div>`).join('')}</div>` : ''}<div class="row">${btn('tomenu', 'Do menu', 'q')}${btn('quit', 'Vzdát to', 'q')}</div>`, 'panel');
  },
  sets() { const s = S.set, g = (k, t) => `<button class="tog ${s[k] ? 'on' : ''}" data-a="s:${k}" aria-pressed="${!!s[k]}">${t}<i></i></button>`; return `<div class="sets">${g('mus', 'Hudba')}${g('snd', 'Zvuky')}${g('shake', 'Otřesy obrazu')}<button class="tog ${s.inv ? 'on' : ''}" data-a="s:inv" aria-pressed="${!!s.inv}">Letět ve směru tahu<i></i></button></div>` },
  settings() { G.st = 'menu'; this.show(`<h2>Nastavení</h2>${this.sets()}<p class="rec">Normálně táhneš dozadu jako u praku. Poslední přepínač to otočí.</p>${btn('title', 'Zpět', 'big')}${typeof otherGames === 'function' ? otherGames('odraz', false) : ''}`, 'panel') },
  coll() {
    G.st = 'menu'; const IT = Object.entries(ITEMS), f = IT.filter(([k]) => S.found[k]).length, fd = Object.keys(FEATS).filter(k => S.un[k]).length;
    const a = IT.map(([k, i]) => { const u = !i.un || S.un[i.un], fo = S.found[k]; return `<div class="r${i.r}">${ico(k, 1.7, fo ? '' : 'dark')}<span><b>${fo ? i.n : u ? 'Ještě nenalezeno' : 'Zamčeno'}</b>${fo ? i.d(1) : u ? 'Objeví se v nabídce během hry.' : esc(FEATS[i.un].d)}</span></div>` }).join('');
    const b = Object.entries(FEATS).map(([k, q]) => { const it = IT.find(([, i]) => i.un === k), h = Object.values(HEROES).find(x => x.un === k); return `<div class="${S.un[k] ? 'done' : ''}">${ico(S.un[k] && it ? it[0] : 'd_boss', 1.7, S.un[k] ? '' : 'dark')}<span><b>${q.n}</b>${q.d}${q.max && !S.un[k] ? ` (${S.knights}/${q.max})` : ''} ${it ? 'Odemyká: ' + it[1].n + '.' : h ? 'Odemyká: ' + h.n + '.' : ''}</span></div>` }).join('');
    this.show(`<h2>Sbírka</h2><div class="row tabs"><button data-a="tab:items" class="${tab === 'items' ? 'on' : ''}">Předměty ${f}/${IT.length}</button><button data-a="tab:feats" class="${tab === 'feats' ? 'on' : ''}">Výzvy ${fd}/${Object.keys(FEATS).length}</button></div><div class="list">${tab === 'items' ? a : b}</div>${btn('title', 'Zpět', 'big')}`, 'panel');
  },
  daily() {
    G.st = 'menu'; const d = dailyRun(), b = S.daily[d.key], n = new Date(); this.show(`<h2>Denní výzva</h2>${sprEl(d.hero + '_s', 0, 4)}<p>${n.getDate()}. ${n.getMonth() + 1}. hraješ za hrdinu <b>${HEROES[d.hero].n}</b>${d.crown ? ` s ${d.crown}. korunou` : ''}. Místnosti i nabídky předmětů mají dnes všichni stejné, takže se dá závodit s kámošema.</p>${b ? `<p class="rec">Dnešní nejlepší: ${b.r}. místnost za ${fmtT(b.t)}</p>` : ''}${btn('dstart', b ? 'Zkusit znovu' : 'Začít', 'big')}${btn('title', 'Zpět', 'q')}`, 'panel mid');
  },
  end(win) {
    G.st = 'over'; const tot = Object.values(R.by).reduce((a, b) => a + b, 0) || 1, by = Object.entries(R.by).sort((a, b) => b[1] - a[1]).slice(0, 6), it = Object.keys(R.items);
    this.show(`<h2>${win ? 'Trůn je zpátky tvůj' : 'Konec hry'}</h2><p>${win ? (G.newCrown ? `Odemkl jsi ${G.newCrown}. korunu: ${CROWNS[G.newCrown].toLowerCase()}` : 'Uzurpátor letí z trůnu.') : `${WORLDS[wi()].n}, místnost ${R.room + 1}.${FOES[R.last] ? ` Dorazil tě: ${FOES[R.last].n}.` : ''}`}</p>
<dl><div><dt>Čas</dt><dd>${fmtT(R.t)}</dd></div><div><dt>Poraženo</dt><dd>${R.kills}</dd></div><div><dt>Odrazů</dt><dd>${R.bnc}</dd></div><div><dt>Nejtěžší rána</dt><dd>${round(R.mx)}</dd></div></dl>
<h3>Co dávalo poškození</h3><div class="bars">${by.map(([k, v]) => { const s = SRC[k] || [ITEMS[k] ? ITEMS[k].n : k, k]; return `<div>${ITEMS[k] ? ico(k, 1) : k === 'bomb' ? sprEl('bomb', 0, .9) : k === 'spine' ? sprEl('porc_r', 0, .85) : sprEl('mini', 0, 1.4)}<span>${s[0]}</span><u><i style="width:${max(2, v / tot * 100)}%"></i></u><b>${round(v / tot * 100)} %</b></div>` }).join('')}</div>
${it.length ? `<div class="strip">${it.map(k => `<span>${ico(k, 1.3)}${R.items[k] > 1 ? `<b>${R.items[k]}</b>` : ''}</span>`).join('')}</div>` : ''}
${win ? btn('loop', 'Pokračovat do smyčky', 'big') + btn('fin', 'Skončit jako vítěz', 'q') : btn(R.daily ? 'dstart' : 'again', 'Ještě jednou', 'big') + (R.daily ? btn('copy', 'Zkopírovat výsledek') : '') + btn('title', 'Menu', 'q')}`, 'panel');
    SND.heat = 0;
  },
  hud(full) { if (!R || !P || G.demo) return; const h = max(0, ceil(P.hp)), k = h + '/' + ST.maxhp + '|' + R.room; if (k === this.hk && !full) return; this.hk = k; $('#hp i').style.width = h / ST.maxhp * 100 + '%'; $('#hp b').textContent = h + ' / ' + ST.maxhp; $('#hp').classList.toggle('low', h < ST.maxhp * .3); if (full) { this.items(); $('#where').textContent = `${WORLDS[wi()].n} ${R.room % 5 + 1}/5${loopN() ? ', smyčka ' + loopN() : ''}`; if (!isBoss()) this.boss(null) } },
  items() { if (G.demo || !R) return; $('#items').innerHTML = Object.keys(R.items).map(k => `<span>${ico(k, 1)}${R.items[k] > 1 ? `<b>${R.items[k]}</b>` : ''}</span>`).join('') },
  boss(e) { if (G.demo) return; $('#boss').hidden = !e; $('#where').hidden = !!e; if (e) $('#boss b').textContent = FOES[e.t].n },
  doors() { $('#doors').innerHTML = G.demo ? '' : DOORSX.map(d => `<span style="left:${(OX + d.x) * PXC}px;top:${(OY + 4) * PXC}px;color:${DCOL[d.k]}">${DOORS[d.k].n}</span>`).join('') },
  banner(t, s) { const b = $('#banner'); b.innerHTML = `<small>${s}</small>${t}`; b.className = ''; void b.offsetWidth; b.className = 'go' },
  tq: [], toast(t, i) { this.tq.push([t, i]); if (this.tq.length === 1) this.nextT() },
  nextT() { const q = this.tq[0], el = $('#toast'); if (!q) return; el.innerHTML = ico(q[1], 1.3) + '<span>' + esc(q[0]) + '</span>'; el.className = 'go'; setTimeout(() => { el.className = ''; setTimeout(() => { this.tq.shift(); this.nextT() }, 250) }, 3200) },
  hint(t, mid) { const h = $('#hint'); h.textContent = t; h.className = mid ? 'go mid' : 'go'; clearTimeout(this.ht); if (G.st === 'play' && !G.first) return; this.ht = setTimeout(() => h.classList.remove('go'), 5200) },
  wipe(f) { const w = $('#wipe'); w.className = 'on'; setTimeout(() => { f(); w.className = '' }, 210) },
};
function dailyRun() { const k = dayKey(), n = +k.replace(/-/g, ''), r = seeded(n * 7 + 3); return { key: k, seed: floor(r() * 1e9), hero: pick(Object.keys(HEROES), r), crown: floor(r() * 4) } }
function demo() { R = { seed: floor(random() * 1e6), room: 1, door: 'item', items: { hopik: 1, jiskra: 2, orbit: 1 }, hp: 1e9, hero: 'panda', crown: 0, t: 0, kills: 0, bnc: 0, hits: 0, by: {}, mx: 0, re: 0 }; G.demo = true; R0 = null; P = null; startRoom(); SND.heat = 0 }
function resumeRun() { const r = JSON.parse(JSON.stringify(S.run)); R = r; R0 = R; G.demo = false; P = null; G.first = true; startRoom() }
const ACT = {
  no() { }, title() { save(); UI.title() }, hero() { UI.hero() }, coll() { UI.coll() }, set() { UI.settings() }, daily() { UI.daily() },
  cont() { UI.wipe(resumeRun) }, start() { S.hero = selH; S.crown = selC; UI.wipe(() => newRun(selH, selC)) }, again() { UI.wipe(() => newRun(R.hero, R.crown)) }, dstart() { const d = dailyRun(); UI.wipe(() => newRun(d.hero, d.crown, d)) },
  'c-'() { selC = max(0, selC - 1); UI.hero() }, 'c+'() { selC = min(S.maxCrown, selC + 1); UI.hero() },
  resume() { if (UI.prev === 'reward') UI.reward(G.kind, G.off); else { G.st = 'play'; UI.play(); if (G.phase === 'doors') UI.doors() } },
  re() { if (R.re > 0) { R.re--; UI.reward(G.kind, offer(G.kind)) } }, tomenu() { G.demo = false; R = null; UI.title() },
  quit(b) { if (!giveUp) { giveUp = 1; b.textContent = 'Opravdu vzdát?'; b.classList.add('red'); return } endRun(false) },
  loop() { UI.play(); G.st = 'play'; G.phase = 'reward'; UI.reward('boss', offer('boss')) }, fin() { S.run = null; save(); R = null; G.demo = false; UI.title() },
  copy(b) { const n = new Date(), t = `ODRAZ, denní výzva ${n.getDate()}. ${n.getMonth() + 1}.: ${HEROES[R.hero].n}, ${R.room + 1}. místnost za ${fmtT(R.t)}, ${R.bnc} odrazů, nejtěžší rána ${round(R.mx)}`; const ok = () => b.textContent = 'Zkopírováno', no = () => { b.outerHTML = `<p class="rec sel">${esc(t)}</p>` }; try { navigator.clipboard.writeText(t).then(ok, no) } catch (e) { no() } },
};
uiEl.addEventListener('click', ev => {
  const b = ev.target.closest('[data-a]'); if (!b || b.disabled) return; const [a, v] = b.dataset.a.split(':'); if (performance.now() - UI.at < (a === 'take' || a === 'loop' || a === 'again' ? 380 : 60)) return; SND.unlock(); SND.play('ui');
  if (a === 'take') { if (G.phase === 'reward') take(v) } else if (a === 'pick') { selH = v; UI.hero() } else if (a === 'tab') { tab = v; UI.coll() } else if (a === 's') { S.set[v] = S.set[v] ? 0 : 1; applySet(); save(); b.classList.toggle('on', !!S.set[v]); b.setAttribute('aria-pressed', !!S.set[v]) } else ACT[a] && ACT[a](b);
});
function applySet() { SND.on = !!S.set.snd; SND.mus = !!S.set.mus }
$('#pause').addEventListener('click', () => { SND.unlock(); UI.pause() });

// ---------- dotyk: tah kdekoli na obrazovce ----------
const DEAD = 14;
cv.addEventListener('pointerdown', e => { e.preventDefault(); if (G.st !== 'play' || AIM.on) return; AIM.on = true; AIM.live = false; AIM.id = e.pointerId; AIM.x = e.clientX; AIM.y = e.clientY; AIM.len = AIM.rx = AIM.ry = 0; try { cv.setPointerCapture(e.pointerId) } catch (_) { } });
cv.addEventListener('pointermove', e => { if (!AIM.on || e.pointerId !== AIM.id) return; const dx = e.clientX - AIM.x, dy = e.clientY - AIM.y, d = hypot(dx, dy); AIM.len = d; AIM.rx = d ? dx / d : 0; AIM.ry = d ? dy / d : 0; AIM.live = d > DEAD; if (AIM.live) { const k = S.set.inv ? 1 : -1; AIM.dx = AIM.rx * k; AIM.dy = AIM.ry * k } });
const up = e => { if (!AIM.on || e.pointerId !== AIM.id) return; const l = AIM.live; AIM.on = AIM.live = false; SND.unlock(); if (l && e.type === 'pointerup' && G.st === 'play') { const f = !G.first; launch(AIM.dx, AIM.dy); if (f && !S.seen.aim) { S.seen.aim = 1; UI.hint('Čím víc odrazů před nárazem, tím větší rána. Od třetího odrazu rozbíjíš i střely.') } } };
cv.addEventListener('pointerup', up); cv.addEventListener('pointercancel', up);
for (const t of ['touchend', 'click', 'keydown']) addEventListener(t, () => SND.unlock(), { passive: true });
document.addEventListener('gesturestart', e => e.preventDefault()); cv.addEventListener('touchstart', e => e.preventDefault(), { passive: false }); cv.addEventListener('contextmenu', e => e.preventDefault());
addEventListener('keydown', e => { if (e.key === 'Escape' || e.key === 'p') G.st === 'pause' ? ACT.resume() : UI.pause() });
document.addEventListener('visibilitychange', () => { if (document.hidden) { AIM.on = AIM.live = false; if (G.st === 'play' && R0) UI.pause(); if (SND.ctx) SND.ctx.suspend().catch(() => { }) } else if (SND.ctx) SND.ctx.resume().catch(() => { }) });
let rsT; addEventListener('resize', () => { clearTimeout(rsT); rsT = setTimeout(layout, 80) });

// ---------- smyčka ----------
let last = 0, acc = 0; const H = 1 / 120;
function frame(t) {
  requestAnimationFrame(frame); const rdt = min(.05, (t - last) / 1000 || 0); last = t; const run = G.st === 'play' || ((G.st === 'title' || G.st === 'menu') && G.demo);
  if (run && P) {
    const slowAim = AIM.live && G.phase === 'fight' && P.ch >= 1; let ts = 1; if (slowAim && G.focus > 0) { ts = .09; G.focus = max(0, G.focus - rdt) } else if (!AIM.live) G.focus = min(ST.focus, G.focus + rdt * 1.1);
    G.slow = min(1, G.slow + rdt * 1.4); ts *= G.slow; if (G.st === 'play' && !G.first) ts *= .12; if (G.stop > 0) { G.stop -= rdt; ts = 0 }
    if (G.st === 'play' && G.phase === 'fight') R.t += rdt; if (G.demo) bot(rdt * ts);
    acc += rdt * ts; let n = 0; while (acc >= H && n++ < 10) { step(H); acc -= H; if (G.st !== 'play' && !G.demo) break } fxStep(rdt * max(ts, G.stop > 0 ? .15 : .3)); UI.hud();
    const b = G.bossE; if (b && !b.dead && !G.demo) $('#boss i').style.width = max(0, b.hp / b.mhp * 100) + '%';
  }
  SND.music(); draw(rdt);
}
IMG.onload = () => { WHITE = tinted('#ffffff'); GOLD = tinted('#ffcb3f'); ICE = tinted('#9fd8ff'); DARK = tinted('#47308a'); applySet(); layout(); UI.title(); document.body.classList.add('ready'); requestAnimationFrame(frame) };
IMG.src = 'atlas.png';
