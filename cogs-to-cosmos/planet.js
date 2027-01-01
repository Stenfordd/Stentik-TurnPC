// PO MĚSÍCI – pravidla planet bez zobrazení (běží i v Node): žíly, odlitky, páry čipů, sluneční roj, slučování pater, metro a strážci
const PLNEW = () => ({ v: 1, u: {}, key: [0, 0, 0, 0, 0, 0], ch: { scan: [3, 0], cast: [3, 0], bath: [5, 0], sat: [5, 0], hrt: [0, 0] }, vn: {}, sc: 0, dr: 0, dv: arr(LN, 0), fo: 0, cast: {}, cn: 0, auto: null, pair: {}, tried: {}, hint: {}, up: {}, sw: [[0, 0], [0, 0], [0, 0]], hrt: 0, fz: [], rel: {}, ac2: 0, vo2: 0, met: { s: 0, x: 0, t: 0, q: {}, b: 0, st: 0 }, thr: 0, gal: 0, keep: {} });
function plFix(o) { const n = PLNEW(); if (!o) return n; for (const k in n) if (o[k] === undefined || o[k] === null) o[k] = n[k]; for (const k of ['ch', 'met']) o[k] = { ...n[k], ...o[k] }; while (o.dv.length < LN) o.dv.push(0); o.v = n.v; return o }
const PLE = []; // co se stalo mezitím (stanice, kusy z metra), rozhraní si to vyzvedne
const plu = i => !!S.pl.u[i], plUp = id => !!S.pl.up[id], rel = k => S.pl.rel[k] || 0, galR = k => S.pl.gal === k;
// ---- zásoby pokusů: dobíjejí se i bez hráče ----
const CHG = { scan: { m: 3, s: 7200, u: 7 }, cast: { m: 4, s: 5400, u: 8 }, bath: { m: 5, s: 6600, u: 9 }, sat: { m: 6, s: 3600, u: 10 }, hrt: { m: 1e9, s: 21600, u: 11 } };
const chMax = k => CHG[k].m + (k === 'scan' && rel('r0') ? 1 : 0), stn = k => S.pl.met.st >= k; // stn(k) = metro už dojelo do stanice k
const chSec = k => CHG[k].s / ((k === 'scan' && stn(2)) || (k === 'cast' && stn(3)) || (k === 'sat' && stn(5)) ? 2 : 1), chN = k => S.pl.ch[k][0], chOpen = k => plu(CHG[k].u), chLeft = k => max(0, chSec(k) - S.pl.ch[k][1]);
// ---- Měsíc ----
const VEINS = {
  rift: { c: '#ffb13d', n: ['Puklina', 'Rift'], d: ['hodina výroby všech surovin', 'an hour of all items'] },
  geode: { c: '#7dfff0', n: ['Krystalová geoda', 'Crystal Geode'], d: ['čip', 'a chip'] },
  works: { c: '#c98a5a', n: ['Stará štola', 'Old Works'], d: ['úlomky čipů', 'chip scrap'] },
  storm: { c: '#8f9fff', n: ['Oko bouře', 'Storm Eye'], d: ['přetlak: 5 minut všechno ×3', 'overdrive: everything ×3 for 5 minutes'] },
  nest: { c: '#a8ff5c', n: ['Skitteří hnízdo', 'Skitter Nest'], d: ['půl hodiny výdělku', 'half an hour of income'] },
};
const VK = Object.keys(VEINS), DVX = .3, DVQ = 1.5;
// ---- Mars ----
const MOLDS = [
  { n: ['Deska', 'Plate'], d: q => [`Do skladu se vejde ×${num(1 + q)} téhle suroviny a vyrábí se jí o ${pct(.8 * q)} víc.`, `The vault holds ×${num(1 + q)} of this item and the floor makes ${pct(.8 * q)} more of it.`] },
  { n: ['Čepel', 'Blade'], d: q => [`Občas vyrobí dávku dvakrát: výdělek i suroviny +${pct(.3 * q)}.`, `Sometimes makes a batch twice: income and items +${pct(.3 * q)}.`] },
  { n: ['Kladivo', 'Hammer'], d: q => [`Občas udeří tak, že naráz vydělá půl minuty práce, síla ×${num(1.3 * q)}.`, `Sometimes lands a blow worth half a minute of work, power ×${num(1.3 * q)}.`] },
  { n: ['Přilba', 'Helmet'], d: q => [`Patro bere o ${pct(1 - 1 / (1 + .25 * q))} méně energie, a když chybí, skoro nezpomalí.`, `The floor uses ${pct(1 - 1 / (1 + .25 * q))} less power and hardly slows down when it runs short.`] },
];
const FOUND = [ // tři patra slévárny: titan, wolfram, voidsteel
  { need: 8, c: .5, it: [[6, 6e3], [8, 2500]], n: ['Zasypaná slévárna', 'Buried Foundry'], d: ['Oprav ji a můžeš odlévat z titanu.', 'Repair it to cast titanium.'] },
  { need: 10, c: .5, it: [[9, 4e4], [10, 1e4]], n: ['Druhé patro: wolfram', 'Second tier: tungsten'], d: ['Odlitky budou o 60 % silnější.', 'Castings get 60% stronger.'] },
  { need: 11, c: .5, it: [[10, 1.5e5], [11, 3e4]], n: ['Třetí patro: voidsteel', 'Third tier: voidsteel'], d: ['Odlitky budou 2,5× silnější.', 'Castings get 2.5× stronger.'] },
];
const FOX = [0, 1, 1.6, 2.5], CGRADE = [[.93, 1.5, ['Mistrovský kus', 'Masterpiece']], [.75, 1, ['Přesný odlitek', 'Precise casting']], [.45, .6, ['Dobrý odlitek', 'Good casting']], [0, .3, ['Slabý odlitek', 'Rough casting']]], cgr = a => CGRADE.find(g => a >= g[0]);
// ---- Venuše: 24 párů z modpacku. f(c, i, k, nb, n): co pár udělá; k = síla slabšího čipu ----
const nei = (i, n) => [i - 1, i + 1].filter(j => j >= 0 && j < n);
const P1 = (a, b, n, d, f) => ({ id: a + '+' + b, a, b, n, d, f });
const PAIRC = [
  P1('copper', 'kinetic', ['Jiskra', 'Spark'], k => [`Kinetický čip už nebere energii navíc. Výdělek +${pct(.4 * k)}.`, `The Kinetic Chip uses no extra power. Income +${pct(.4 * k)}.`], (c, i, k) => { c.s[i] /= 1.8; c.px[i] *= 1 + .4 * k }),
  P1('copper', 'gravity', ['Magnet', 'Magnet'], k => [`Všechna patra dávají o ${pct(.2 * k)} víc surovin.`, `All floors make ${pct(.2 * k)} more items.`], (c, i, k) => { c.pi += .2 * k }),
  P1('iron', 'kinetic', ['Buchar', 'Steam Hammer'], k => [`Výdělek patra +${pct(.6 * k)}.`, `Floor income +${pct(.6 * k)}.`], (c, i, k) => { c.px[i] *= 1 + .6 * k }),
  P1('iron', 'gravity', ['Těžké jádro', 'Heavy Core'], k => [`Výdělek +${pct(.1 * k)} za každých 100 úrovní patra.`, `Income +${pct(.1 * k)} per 100 levels of the floor.`], (c, i, k) => { c.px[i] *= 1 + .001 * k * S.lv[i] }),
  P1('ember', 'terra', ['Magma', 'Magma'], k => [`Sousední patra vydělávají o ${pct(.35 * k)} víc.`, `Neighbouring floors earn ${pct(.35 * k)} more.`], (c, i, k, nb, n) => nei(i, n).forEach(j => c.px[j] *= 1 + .35 * k)),
  P1('ember', 'kinetic', ['Výheň', 'Forge Fire'], k => [`Klika tu působí o ${pct(2 * k)} víc.`, `The crank works ${pct(2 * k)} better here.`], (c, i, k) => { c.em[i] += 2 * k }),
  P1('ember', 'martian', ['Písečná pec', 'Sand Furnace'], k => [`Sousední patra vydělávají o ${pct(.5 * k)} víc.`, `Neighbouring floors earn ${pct(.5 * k)} more.`], (c, i, k, nb, n) => nei(i, n).forEach(j => c.px[j] *= 1 + .5 * k)),
  P1('ember', 'acid', ['Louh', 'Burning Acid'], k => [`Stroje tady i u sousedů jsou o ${pct(1 - 1 / (1 + .5 * k))} levnější.`, `Machines here and next door cost ${pct(1 - 1 / (1 + .5 * k))} less.`], (c, i, k, nb, n) => [i, ...nei(i, n)].forEach(j => c.ch[j] /= 1 + .5 * k)),
  P1('ember', 'void', ['Studený oheň', 'Cold Fire'], k => [`Voidový čip už sousedy neoslabuje. Výdělek +${pct(.8 * k)}.`, `The Void Chip no longer weakens neighbours. Income +${pct(.8 * k)}.`], (c, i, k, nb, n) => { nei(i, n).forEach(j => nb[j] /= .75); c.px[i] *= 1 + .8 * k }),
  P1('terra', 'kinetic', ['Otřes', 'Quake'], k => [`Patro častěji naráží na žíly, síla ×${num(1.5 * k)}.`, `The floor hits veins more often, power ×${num(1.5 * k)}.`], (c, i, k) => { c.vein[i] += 1.5 * k }),
  P1('terra', 'gravity', ['Hlubina', 'Deep Pull'], k => [`Hlubinné vrty na tomhle patře mají o ${pct(k)} větší sílu.`, `Deep Drills on this floor are ${pct(k)} stronger.`], (c, i, k) => { c.dx[i] += k }),
  P1('terra', 'acid', ['Hnojivo', 'Fertiliser'], k => [`Stroje jsou o ${pct(1 - 1 / (1 + .6 * k))} levnější a surovin je ×${num(1 + k)}.`, `Machines cost ${pct(1 - 1 / (1 + .6 * k))} less and items ×${num(1 + k)}.`], (c, i, k) => { c.ch[i] /= 1 + .6 * k; c.pq[i] *= 1 + k }),
  P1('kinetic', 'lunar', ['Odliv', 'Ebb'], k => [`Všechna patra nad ním: výdělek +${pct(.25 * k)}.`, `All floors above it: income +${pct(.25 * k)}.`], (c, i, k, nb, n) => { for (let j = i + 1; j < n; j++) c.px[j] *= 1 + .25 * k }),
  P1('kinetic', 'gravity', ['Setrvačník', 'Flywheel'], k => [`Klika zrychlí celou továrnu ještě o ${pct(.25 * k)} víc.`, `The crank speeds up the whole factory by another ${pct(.25 * k)}.`], (c, i, k) => { c.cf += .25 * k }),
  P1('kinetic', 'martian', ['Písečná bouře', 'Sandstorm'], k => [`Patro i sousedé vydělávají o ${pct(.4 * k)} víc.`, `This floor and its neighbours earn ${pct(.4 * k)} more.`], (c, i, k, nb, n) => [i, ...nei(i, n)].forEach(j => c.px[j] *= 1 + .4 * k)),
  P1('kinetic', 'acid', ['Baterie', 'Battery'], k => [`Celá továrna má o ${pct(.15 * k)} víc energie.`, `The whole factory gets ${pct(.15 * k)} more power.`], (c, i, k) => { c.pe *= 1 + .15 * k }),
  P1('kinetic', 'mercury', ['Rtuťový běh', 'Quicksilver'], k => [`Výdělek patra +${pct(k)}.`, `Floor income +${pct(k)}.`], (c, i, k) => { c.px[i] *= 1 + k }),
  P1('kinetic', 'void', ['Kolaps', 'Collapse'], k => [`Výdělek patra +${pct(1.2 * k)}, ale bere o polovinu víc energie.`, `Floor income +${pct(1.2 * k)}, but it uses half as much power again.`], (c, i, k) => { c.px[i] *= 1 + 1.2 * k; c.s[i] *= 1.5 }),
  P1('lunar', 'gravity', ['Příliv', 'High Tide'], k => [`Když nehraješ, patra nad ním jedou bez omezení na ${pct(.3 * k)}.`, `While you are away, floors above it run without limits at ${pct(.3 * k)}.`], (c, i, k, nb, n) => { for (let j = i + 1; j < n; j++) c.afk[j] += .3 * k }),
  P1('gravity', 'martian', ['Oběžná dráha', 'Orbit'], k => [`Celá továrna vydělává o ${pct(.15 * k)} víc.`, `The whole factory earns ${pct(.15 * k)} more.`], (c, i, k) => { c.pg *= 1 + .15 * k }),
  P1('gravity', 'flare', ['Sluneční vítr', 'Solar Wind'], k => [`Družice kolem Slunce mají o ${pct(.3 * k)} větší sílu.`, `Satellites around the Sun are ${pct(.3 * k)} stronger.`], (c, i, k) => { c.sx += .3 * k }),
  P1('dust', 'flare', ['Třpyt', 'Glitter'], k => [`Sousední patra berou o ${pct(1 - 1 / (1 + .6 * k))} méně energie.`, `Neighbouring floors use ${pct(1 - 1 / (1 + .6 * k))} less power.`], (c, i, k, nb, n) => nei(i, n).forEach(j => c.s[j] /= 1 + .6 * k)),
  P1('acid', 'mercury', ['Amalgám', 'Amalgam'], k => [`Merkurský čip už nebrání surovinám a patro jich dá ×${num(1 + k)}.`, `The Mercury Chip no longer stops items, and the floor makes ×${num(1 + k)}.`], (c, i, k) => { if (c.noit) delete c.noit[i]; c.pq[i] *= 1 + k }),
  P1('flare', 'void', ['Zatmění', 'Eclipse'], k => [`Patro dostane navíc ${pct(.12 * k)} výdělku nejlepšího patra.`, `The floor also gets ${pct(.12 * k)} of your best floor's income.`], (c, i, k) => { c.ec[i] += .12 * k }),
];
const PAIRM = {}; PAIRC.forEach(p => { PAIRM[p.a + '+' + p.b] = PAIRM[p.b + '+' + p.a] = p });
const pairN = () => Object.keys(S.pl.pair).length, pairLeft = t => PAIRC.filter(p => (p.a === t || p.b === t) && !S.pl.pair[p.id]).length, pairT = (a, b) => [a, b].sort().join('+');
const bathT = () => CK.filter(k => Object.keys(S.inv).some(q => q.split(':')[0] === k) || S.sl.some(a => a.some(s => s && s[0] === k))), bathC = () => [[9, 1500 * (pairN() + 1)]];
const bathNew = l => { for (let i = 0; i < l.length; i++) for (let j = i + 1; j < l.length; j++) if (l[i] !== l[j] && !S.pl.tried[pairT(l[i], l[j])]) return true; return false };
// ---- Merkur ----
const RINGS = [
  { n: ['Vnitřní dráha', 'Inner orbit'], w: ['energie', 'power'], c: '#ffe07a', x: .15 }, { n: ['Střední dráha', 'Middle orbit'], w: ['výdělek', 'income'], c: '#7dfff0', x: .1 }, { n: ['Vnější dráha', 'Outer orbit'], w: ['suroviny', 'items'], c: '#ff9a6a', x: .2 }];
const ringX = (k, c = C) => 1 + RINGS[k].x * S.pl.sw[k][1] * 1.25 ** floor(S.pl.sw[k][0] / 8) * (1 + (c.sx || 0)) * (galR(3) ? 3 : 1), satN = () => S.pl.sw.reduce((a, b) => a + b[0], 0);
// ---- Prázdnota: slučování pater, l = úroveň ----
const FUSE = {
  echo: { n: ['Ozvěna', 'Echo'], d: l => [`Čipy jednoho patra působí i na druhém, na ${pct(.4 + .1 * l)}.`, `Chips of one floor also work on the other at ${pct(.4 + .1 * l)}.`] },
  twin: { n: ['Dvojčata', 'Twins'], d: l => [`Slabší patro dostane navíc ${pct(.2 * l)} výdělku silnějšího.`, `The weaker floor also gets ${pct(.2 * l)} of the stronger one's income.`] },
  save: { n: ['Tichý chod', 'Quiet Run'], d: l => [`Obě patra berou ${num(1 + l)}× méně energie.`, `Both floors use ${num(1 + l)}× less power.`] },
  mine: { n: ['Společná žíla', 'Shared Vein'], d: l => [`Obě patra dávají ×${num(1 + 2 * l)} surovin.`, `Both floors make ×${num(1 + 2 * l)} items.`] },
  cheap: { n: ['Jeden plán', 'One Blueprint'], d: l => [`Stroje v obou patrech jsou o ${pct(1 - 1 / (1 + .5 * l))} levnější.`, `Machines on both floors cost ${pct(1 - 1 / (1 + .5 * l))} less.`] },
  hit: { n: ['Dvojitý úder', 'Double Strike'], d: l => [`Obě patra narážejí na žíly, síla ×${num(2 * l)}.`, `Both floors hit veins, power ×${num(2 * l)}.`] },
  night: { n: ['Bezesná směna', 'Sleepless Shift'], d: l => [`Když nehraješ, obě patra jedou bez omezení na ${pct(.4 * l)}.`, `While you are away, both floors run without limits at ${pct(.4 * l)}.`] },
  span: { n: ['Most', 'Bridge'], d: l => [`Všechna patra mezi nimi vydělávají o ${pct(.4 * l)} víc.`, `Every floor between them earns ${pct(.4 * l)} more.`] },
  glob: { n: ['Rezonance', 'Resonance'], d: l => [`Celá továrna vydělává o ${pct(.15 * l)} víc.`, `The whole factory earns ${pct(.15 * l)} more.`] },
  keep: { n: ['Kotva', 'Anchor'], d: l => [`V novém světě obě patra začnou na ${pct(min(.9, .2 + .1 * l))} svých úrovní.`, `In a new world both floors start at ${pct(min(.9, .2 + .1 * l))} of their levels.`] },
  crank: { n: ['Roztočená věž', 'Spinning Tower'], d: l => [`Klika na obou patrech působí o ${pct(1.5 * l)} víc.`, `The crank works ${pct(1.5 * l)} better on both floors.`] },
  high: { n: ['Jeden stroj', 'One Machine'], d: l => [`Obě patra vydělávají ×${num(1.5 + .5 * l)}.`, `Both floors earn ×${num(1.5 + .5 * l)}.`] },
};
const FK = Object.keys(FUSE), fzOf = i => S.pl.fz.find(z => z.a === i || z.b === i);
function fuseOpts(a, b) { let s = (min(a, b) * 131 + max(a, b) * 17 + S.stars * 977 + 7) >>> 0; const rn = () => (s = (s * 1664525 + 1013904223) >>> 0) / 4294967296, p = FK.filter(k => k !== 'span' || abs(a - b) > 1), o = []; rn(); while (o.length < (plUp('opt4') ? 4 : 3)) o.push(p.splice(floor(rn() * p.length), 1)[0]); return o }
const fuseC = () => 1 + S.pl.fz.length, fuseUC = z => ceil(1.5 ** z.l);
// ---- vylepšení planet ----
const PUP = {
  sonar: { g: 'scan', need: 7, c: 2, it: [[7, 4e3]], n: ['Trojitý sonar', 'Triple Sonar'], d: ['Sonar ukáže barvu žíly, takže si vybíráš, co hledáš.', 'The sonar shows the colour of a vein, so you can choose what to hunt.'] },
  over: { g: 'scan', need: 7, c: 60, it: [[7, 15e3], [4, 4e4]], n: ['Přetížený běh', 'Overcharged Run'], d: ['Nálezy jsou dvakrát větší.', 'Finds are twice as big.'] },
  redep: { g: 'scan', need: 8, c: 2, it: [[7, 3e4]], n: ['Přestavba vrtu', 'Redeploy'], d: ['Hlubinné vrty můžeš kdykoliv přesunout na jiné patro.', 'You can move Deep Drills to another floor any time.'] },
  recast: { g: 'cast', need: 8, c: 4, it: [[8, 1e4]], n: ['Přelití', 'Recast'], d: ['Když změníš formu, patro si nechá sílu starého odlitku.', 'When you change the mold, the floor keeps the strength of its old casting.'] },
  twin: { g: 'cast', need: 8, c: 80, it: [[8, 4e4]], n: ['Dvojitá forma', 'Twin Mold'], d: ['Poloviční kopie odlitku dostane i patro pod ním.', 'The floor below also gets a copy at half strength.'] },
  arm: { g: 'cast', need: 9, c: 2, it: [[8, 6e4], [5, 6e4]], n: ['Licí rameno', 'Casting Arm'], d: ['Když je tavenina plná, rameno samo odlije dobrý kus tam, kam jsi lil naposledy.', 'When the melt is full, the arm pours a good casting where you last did.'] },
  codex: { g: 'bath', need: 9, c: 3, it: [[9, 2e4]], n: ['Kniha párů', 'Combo Codex'], d: ['U každého čipu uvidíš, kolik párů ještě skrývá.', 'Shows how many undiscovered combos each chip still has.'] },
  third: { g: 'bath', need: 9, c: 90, it: [[9, 8e4]], n: ['Třetí komora', 'Third Chamber'], d: ['Do lázně se vejdou tři čipy a vyzkouší se všechny dvojice naráz.', 'The bath takes three chips and tests every pair at once.'] },
  aim: { g: 'sat', need: 10, c: 3, it: [[10, 3e4]], n: ['Navigace', 'Navigation'], d: ['Při míření vidíš celou dráhu dopředu.', 'You see the whole path while aiming.'] },
  duo: { g: 'sat', need: 10, c: 90, it: [[10, 15e4]], n: ['Dvojitý start', 'Double Launch'], d: ['Každý start vynese dvě družice.', 'Every launch carries two satellites.'] },
  cells: { g: 'sat', need: 10, c: 200, it: [[10, 25e4], [9, 25e4]], n: ['Noční články', 'Night Cells'], d: ['Díky roji jede celá továrna i bez tebe, pořád aspoň na 20 %.', 'The swarm keeps the whole factory running at 20% or more while you are away.'] },
  opt4: { g: 'forge', need: 11, c: 5, it: [[11, 2e5]], n: ['Čtvrtá kovadlina', 'Fourth Anvil'], d: ['Při slučování vybíráš ze čtyř schopností.', 'Choose from four abilities when fusing.'] },
  hot: { g: 'forge', need: 11, c: 60, it: [[11, 6e5], [10, 6e5]], n: ['Věčný žár', 'Eternal Heat'], d: ['Voidforge vykřeše nové srdce dvakrát rychleji.', 'The Voidforge makes a new heart twice as fast.'] },
};
const pupC = id => LINES[PUP[id].need].c * PUP[id].c;
const KEYIT = [[5, 1e5], [6, 1e5], [7, 15e4], [8, 2e5], [9, 3e5], [10, 4e5]], keyN = () => S.pl.key.reduce((a, b) => a + b, 0);
// ---- relikvie ----
const REL = {
  r0: { n: ['Měsíční náramek', 'Lunar Anklet'], d: ['Loď doletí o 25 % výš a skener má o pokus víc.', 'The ship flies 25% higher and the scanner holds one more charge.'] },
  r1: { n: ['Dunová spona', 'Dune Clasp'], d: ['Energie +50 %.', 'Power +50%.'] },
  r2: { n: ['Žíravé srdce', 'Caustic Heart'], d: ['Všechny stroje jsou o 20 % levnější.', 'All machines cost 20% less.'] },
  r3: { n: ['Sluneční článek', 'Solar Cell'], d: ['Všechno vydělává ×3.', 'Everything earns ×3.'] },
  orrery: { n: ['Orrery světů', 'Orrery of Worlds'], d: ['Čtyři relikvie v jedné: všechno ×5.', 'Four relics in one: everything ×5.'] },
  mask: { n: ['Maska Void Heralda', 'Mask of the Void Herald'], d: ['Všechno vydělává ×10.', 'Everything earns ×10.'] },
};
// ---- strážci: 0–2 původní, 3–11 planety, 12–15 hlídají stavbu metra, 16 Poslední trůn ----
const GU = [
  { n: ['Bouřlivák', 'Stormwing'], alt: 11, hp: 22 }, { n: ['Hvězdný kraken', 'Star Kraken'], alt: 105, hp: 30 }, { n: ['Oko prázdnoty', 'Void Eye'], alt: 11e4, hp: 46 },
  { n: ['Lunar Sentinel', 'Lunar Sentinel'], s: 'lunar', alt: 400, hp: 32, chip: 'gravity', w: ['Měsíc', 'The Moon'] }, { n: ['Null Strider', 'Null Strider'], s: 'strider', alt: 900, hp: 36, rel: 'r0', w: ['Měsíc', 'The Moon'] },
  { n: ['Martian Warden', 'Martian Warden'], s: 'martian', alt: 2100, hp: 36, chip: 'dust', w: ['Mars', 'Mars'] }, { n: ['Dune Devourer', 'Dune Devourer'], s: 'dune', alt: 4500, hp: 40, rel: 'r1', w: ['Mars', 'Mars'] },
  { n: ['Venusian Oracle', 'Venusian Oracle'], s: 'oracle', alt: 8200, hp: 40, ac: 1, w: ['Venuše', 'Venus'] }, { n: ['Caustic Brewer', 'Caustic Brewer'], s: 'brewer', alt: 17e3, hp: 42, rel: 'r2', w: ['Venuše', 'Venus'] },
  { n: ['Solar Herald', 'Solar Herald'], s: 'herald', alt: 33e3, hp: 44, chip: 'flare', w: ['Merkur', 'Mercury'] }, { n: ['Helios Engine', 'Helios Engine'], s: 'helios', alt: 7e4, hp: 46, rel: 'r3', w: ['Merkur', 'Mercury'] },
  { n: ['Void Herald', 'Void Herald'], s: 'void', alt: 155e3, hp: 40, vo: 1, w: ['Prázdnota', 'The Void'] },
  { n: ['Siege Warden', 'Siege Warden'], s: 'siege', hp: 38 }, { n: ['Twin Borer', 'Twin Borer'], s: 'twin', hp: 42 }, { n: ['Rift Caller', 'Rift Caller'], s: 'caller', hp: 44 }, { n: ['Core Colossus', 'Core Colossus'], s: 'colossus', hp: 50 },
  { n: ['Void Herald, Awakened', 'Void Herald, Awakened'], s: 'awake', hp: 30 },
];
const GORD = GU.map((g, k) => k).filter(k => GU[k].alt).sort((a, b) => GU[a].alt - GU[b].alt), gk = k => (S.st.gk || [])[k] || 0;
// který strážce na tomhle letu čeká: zvolený a nejnižší neporažený, jinak náhoda z poražených
function guardPick(mx) { const a = GORD.filter(k => mx >= GU[k].alt), o = []; if (!a.length) return o; const t = S.set.gt; if (t !== undefined && a.includes(t)) o.push(t); const n = a.find(k => !gk(k) && !o.includes(k)); if (n !== undefined) o.push(n); while (o.length < min(2, a.length)) { const q = pick(a); if (!o.includes(q)) o.push(q) } return o.sort((x, y) => GU[x].alt - GU[y].alt) }
function plWin(k) { // odměny, které dává jen tenhle strážce; vrací řádky k zobrazení
  const P = S.pl, g = GU[k], o = [], first = gk(k) === 1; if (g.chip && first) { add(g.chip + ':2', 1); o.push({ chip: g.chip + ':2' }) } if (g.rel && !P.rel[g.rel]) { P.rel[g.rel] = 1; o.push({ rel: g.rel }); if (['r0', 'r1', 'r2', 'r3'].every(r => P.rel[r]) && !P.rel.orrery) { P.rel.orrery = 1; o.push({ rel: 'orrery' }) } }
  if (g.ac && !P.ac2) { P.ac2 = 1; o.push({ t: ['Kyselinový čip II: zlevňuje i sousední patra, napůl.', 'Acid Chip II: it also makes neighbouring floors cheaper, at half strength.'], i: 'i_c_acid' }) }
  if (g.vo) { const n = stn(6) ? 2 : 1; P.hrt += n; o.push({ t: [`Srdce prázdnoty ×${n}`, `Void Heart ×${n}`], i: 'i_srdce' }); if (!P.vo2) { P.vo2 = 1; o.push({ t: ['Voidový čip II: patro s ním si do nového světa odnese třetinu úrovní.', 'Void Chip II: its floor carries a third of its levels into a new world.'], i: 'i_c_void' }) } } return o;
}
// ---- hvězdné metro ----
const MST = [['Země', 'Earth'], ['Divočina', 'The Wilds'], ['Měsíc', 'The Moon'], ['Mars', 'Mars'], ['Venuše', 'Venus'], ['Merkur', 'Mercury'], ['Prázdnota', 'The Void'], ['Poslední trůn', 'The Last Throne']], MLEN = 18, MVIEW = 8;
const MGIFT = [null, ['Výpravy vozí dvakrát tolik.', 'Expeditions bring twice as much.'], ['Skener se nabíjí dvakrát rychleji.', 'The scanner recharges twice as fast.'], ['Kov se taví dvakrát rychleji.', 'Metal melts twice as fast.'], ['Páry čipů fungují i mezi sousedními patry, na polovinu.', 'Chip combos also work between neighbouring floors, at half strength.'], ['Družice se staví dvakrát rychleji.', 'Satellites are built twice as fast.'], ['Void Herald nosí dvě srdce.', 'The Void Herald carries two hearts.'], ['Cesta k poslednímu boji je volná.', 'The way to the last fight is open.']];
const MBOSS = { 1: 12, 3: 13, 5: 14, 6: 15 }, MMIN = [30, 45, 70, 100, 140, 190, 240], MQ = [2e4, 4e4, 8e4, 15e4, 3e5, 6e5, 12e5];
const TER = [{ n: ['Hlína', 'Soil'], p: 0 }, { n: ['Propast', 'Chasm'], p: 1 }, { n: ['Láva', 'Lava'], p: 2 }, { n: ['Krystaly', 'Crystals'], p: 3 }];
const PART = [{ n: ['Koleje', 'Rails'], it: s => [[0, MQ[s]], [4, MQ[s]]] }, { n: ['Most', 'Bridge'], it: s => [[1, MQ[s]], [3, MQ[s]]] }, { n: ['Štít', 'Shield'], it: s => [[2, MQ[s]], [6, MQ[s]]] }, { n: ['Sběrač', 'Collector'], it: s => [[5, MQ[s]], [min(11, 6 + s), MQ[s] / 2]] }];
function terr(s, x) { const q = (s * 7919 + x * 104729 + 31) >>> 0, r = (Math.imul(q ^ q >>> 13, 1274126177) >>> 0) / 4294967296; return x === 0 ? 0 : r < .4 ? 0 : r < .62 ? 1 : r < .84 ? 2 : 3 }
const metView = () => MVIEW + S.pl.met.st, metSec = (s, x) => MMIN[s] * 60 * (S.pl.met.q[x] === TER[terr(s, x)].p ? 1 : 3), metOn = () => plu(11) && S.pl.met.s < 7 && !S.pl.met.b;
function metTick(dt) {
  const m = S.pl.met; for (let g = 0; g < 400 && dt > 0 && metOn(); g++) { const need = metSec(m.s, m.x), sp = 1 + .5 * S.fw, left = (1 - m.t) * need / sp; if (dt < left) { m.t += dt * sp / need; return } dt -= left; m.t = 0; if (terr(m.s, m.x) === 3 && m.q[m.x] === 3) { const r = random() < .5 ? { crates: 2 } : { scrap: 25 }; give(r); PLE.push({ k: 'loot', r }) } delete m.q[m.x]; m.x++; if (m.x >= MLEN) { m.x = 0; m.q = {}; m.s++; m.st = m.s; if (MBOSS[m.st]) m.b = MBOSS[m.st]; PLE.push({ k: 'st', s: m.st }) } }
}
function plTick(dt) {
  const P = S.pl; for (const k in CHG) { if (!chOpen(k)) continue; const c = P.ch[k], M = chMax(k); if (k === 'hrt') { c[1] += dt * (plUp('hot') ? 2 : 1); while (c[1] >= CHG.hrt.s) { c[1] -= CHG.hrt.s; P.hrt++ } continue } if (c[0] >= M) { c[1] = 0; continue } c[1] += dt; while (c[1] >= chSec(k) && c[0] < M) { c[1] -= chSec(k); c[0]++ } }
  if (plUp('arm') && P.auto && P.fo && own(P.auto[0]) && P.ch.cast[0] >= chMax('cast')) { A.cast(P.auto[0], P.auto[1], .5); PLE.push({ k: 'arm', i: P.auto[0] }) } metTick(dt);
}
// ---- vliv na továrnu: voláno z calc() ----
const capOf = i => { const k = S.pl && S.pl.cast[i]; return vaultCap() * (k && k[0] === 0 ? 1 + k[1] : 1) };
const plSl = i => { const z = S.pl.fz.length ? fzOf(i) : null; if (!z || z.f !== 'echo') return S.sl[i]; const o = z.a === i ? z.b : z.a; return S.sl[i].concat(S.sl[o].filter(Boolean).map(s => [s[0], s[1], .4 + .1 * z.l])) };
function plPairs(i) { // objevené páry na patře (a od stanice Venuše i napůl se sousedem): [pár, síla]
  const P = S.pl; if (!P.hasP) { P.hasP = pairN() ? 1 : 0; if (!P.hasP) return [] } const at = S.sl[i].filter(Boolean), o = {}, tr = (x, y, w) => { const p = PAIRM[x[0] + '+' + y[0]]; if (p && P.pair[p.id]) { const k = chipK(min(x[1], y[1])) * w; if (!o[p.id] || o[p.id][1] < k) o[p.id] = [p, k] } };
  for (let a = 0; a < at.length; a++) for (let b = a + 1; b < at.length; b++) tr(at[a], at[b], 1); if (stn(4)) for (const j of [i - 1, i + 1]) if (S.sl[j]) for (const y of S.sl[j]) if (y) for (const x of at) tr(x, y, .5); return Object.values(o);
}
function plMid(c, n, nb) {
  const P = S.pl; c.px = arr(LN, 1); c.pq = arr(LN, 1); c.dx = arr(LN, 0); c.ec = arr(LN, 0); c.helm = arr(LN, 0); c.dust = {}; c.fl = arr(LN, 0); c.pg = 1; c.pe = 1; c.pi = 1; c.cf = 0; c.sx = 0; c.prs = {};
  for (let i = 7; i < LN; i++) if (S.lv[i]) P.u[i] = 1;
  for (let i = 0; i < n; i++) for (const s of plSl(i)) { if (!s) continue; const k = chipK(s[1]) * (s[2] || 1); if (s[0] === 'gravity') { for (const j of [i - 1, i, i + 1]) if (j >= 0 && j < n && S.it[j] >= capOf(j) * .999) nb[j] += .5 * k } else if (s[0] === 'dust') { c.x[i] += .6 * k; c.dust[i] = 1 } else if (s[0] === 'flare') c.fl[i] += .06 * k; else if (s[0] === 'acid' && P.ac2) for (const j of nei(i, n)) c.ch[j] /= 1 + .175 * k }
  const pw = galR(2) ? 2 : 1; for (let i = 0; i < n; i++) for (const [p, k] of plPairs(i)) { p.f(c, i, k * pw, nb, n); (c.prs[i] = c.prs[i] || []).push([p, k * pw]) }
  for (const i in P.cast) { const [m, q] = P.cast[i]; if (m === 0) c.pq[i] *= 1 + .8 * q; else if (m === 1) { c.px[i] *= 1 + .3 * q; c.pq[i] *= 1 + .3 * q } else if (m === 2) c.vein[i] += 1.3 * q; else { c.helm[i] = q; c.s[i] /= 1 + .25 * q } }
  for (let i = 0; i < n; i++) if (P.dv[i]) { c.px[i] *= 1 + DVX * P.dv[i] * (1 + c.dx[i]); c.pq[i] *= 1 + DVQ * P.dv[i] * (1 + c.dx[i]) }
  for (const z of P.fz) { const l = z.l, e = [z.a, z.b]; if (z.f === 'save') e.forEach(i => c.s[i] /= 1 + l); else if (z.f === 'mine') e.forEach(i => c.pq[i] *= 1 + 2 * l); else if (z.f === 'cheap') e.forEach(i => c.ch[i] /= 1 + .5 * l); else if (z.f === 'hit') e.forEach(i => c.vein[i] += 2 * l); else if (z.f === 'night') e.forEach(i => c.afk[i] += .4 * l); else if (z.f === 'span') { for (let j = min(z.a, z.b) + 1; j < max(z.a, z.b); j++) c.px[j] *= 1 + .4 * l } else if (z.f === 'glob') c.pg *= 1 + .15 * l; else if (z.f === 'crank') e.forEach(i => c.em[i] += 1.5 * l); else if (z.f === 'high') e.forEach(i => c.px[i] *= 1.5 + .5 * l) }
  if (satN()) { c.pe *= ringX(0, c); c.pg *= ringX(1, c); c.pi *= ringX(2, c); if (plUp('cells')) for (let i = 0; i < n; i++) c.afk[i] = max(c.afk[i], .2) }
  c.pg *= (1 + .25 * keyN()) * (rel('r3') ? 3 : 1) * (rel('orrery') ? 5 : 1) * (rel('mask') ? 10 : 1) * [1, 3, 2, 4][P.gal]; c.pe *= (rel('r1') ? 1.5 : 1) * (galR(3) ? .125 : 1);
}
function plShare(c, n, best) { // přídavky, které se počítají z výdělku jiných pater
  if (!best) return; const all = c.own.reduce((a, b) => a + b, 0); for (let i = 0; i < n; i++) { if (c.fl[i]) c.sh[i] += c.fl[i] * (all - c.own[i]) / best; if (c.ec[i]) c.sh[i] += c.ec[i] } for (const z of S.pl.fz) if (z.f === 'twin' && z.a < n && z.b < n) { const w = c.own[z.a] < c.own[z.b] ? z.a : z.b, s = w === z.a ? z.b : z.a; c.sh[w] += .2 * z.l * c.own[s] / best }
}
const GALR = { 1: { n: ['Tichá galaxie', 'Silent Galaxy'], d: ['Klika tu nic nezrychlí. Všechno ale vydělává ×3 a továrna bez tebe vydrží čtyřikrát déle.', 'The crank does not speed anything up. But everything earns ×3 and the factory lasts four times longer without you.'] }, 2: { n: ['Galaxie dvojčat', 'Twin Galaxy'], d: ['Každý pár čipů platí dvakrát a všechno vydělává ×2. Patra mají o slot na čip méně.', 'Every chip combo counts twice and everything earns ×2. Floors have one chip slot less.'] }, 3: { n: ['Temná galaxie', 'Dark Galaxy'], d: ['Energie je osmkrát méně. Družice mají trojnásobnou sílu a všechno vydělává ×4.', 'There is eight times less power. Satellites are three times stronger and everything earns ×4.'] } };
// ---- akce ----
Object.assign(A, {
  scan(kind, acc) { const P = S.pl; if (P.ch.scan[0] < 1 || !VEINS[kind]) return false; P.ch.scan[0]--; P.sc++; const x = (.6 + .7 * clamp(acc, 0, 1)) * (plUp('over') ? 2 : 1), r = { kind, n: P.vn[kind] = (P.vn[kind] || 0) + 1 }; calc();
    if (kind === 'rift') { for (let i = 0; i < C.n; i++) S.it[i] = max(S.it[i], min(capOf(i), S.it[i] + C.item[i] * 3600 * x)); r.items = x } else if (kind === 'geode') { r.chips = []; for (let k = 0; k < (plUp('over') ? 2 : 1) + (acc > .8 ? 1 : 0); k++) r.chips.push(rollChip(S.alt, .12 * acc)) } else if (kind === 'works') { r.scrap = round(14 * x); S.scrap += r.scrap } else if (kind === 'storm') { r.hot = round(300 * x); S.hot += r.hot; S.fw = 1 } else { r.cogs = C.inc * 1800 * x; earn(r.cogs) }
    if (P.vn[kind] % 3 === 0) { P.dr++; r.drill = 1 } calc(); return r },
  drill(i) { const P = S.pl; if (P.dr < 1 || !own(i)) return false; P.dr--; P.dv[i]++; calc(); return 'mile' }, undrill(i) { const P = S.pl; if (!plUp('redep') || !P.dv[i]) return false; P.dv[i]--; P.dr++; calc(); return true },
  found() { const P = S.pl, f = FOUND[P.fo]; if (!f || !own(f.need) || !pay(LINES[f.need].c * f.c, f.it)) return false; P.fo++; calc(); return 'floor' },
  cast(i, m, acc) { const P = S.pl; if (P.ch.cast[0] < 1 || !P.fo || !own(i) || !MOLDS[m]) return false; P.ch.cast[0]--; P.cn++; P.auto = [i, m]; const g = cgr(acc)[1] * FOX[P.fo], put = (i, g) => { const o = P.cast[i]; P.cast[i] = o && (o[0] === m || plUp('recast')) ? [m, o[1] + g] : [m, g] }; put(i, g); let j = -1; if (plUp('twin') && i > 0 && (!P.cast[i - 1] || P.cast[i - 1][0] === m)) put(j = i - 1, g / 2); calc(); return { g, j, q: P.cast[i][1] } },
  bath(l) { const P = S.pl; if (P.ch.bath[0] < 1 || l.length < 2 || !bathNew(l) || !pay(0, bathC())) return false; P.ch.bath[0]--; const r = { found: [], hint: [] }; for (let i = 0; i < l.length; i++) for (let j = i + 1; j < l.length; j++) { const p = PAIRM[l[i] + '+' + l[j]]; P.tried[pairT(l[i], l[j])] = 1; if (p && !P.pair[p.id]) { P.pair[p.id] = 1; P.hasP = 1; r.found.push(p) } } for (const t of l) { P.hint[t] = 1; r.hint.push([t, pairLeft(t)]) } calc(); return r },
  sat(k, q) { const P = S.pl; if (P.ch.sat[0] < 1 || !RINGS[k]) return false; P.ch.sat[0]--; const n = plUp('duo') ? 2 : 1, was = floor(P.sw[k][0] / 8); P.sw[k][0] += n; P.sw[k][1] += q * n; calc(); return { n, ring: floor(P.sw[k][0] / 8) > was } },
  fuse(a, b, f) { const P = S.pl, c = fuseC(); if (a === b || !own(a) || !own(b) || fzOf(a) || fzOf(b) || P.hrt < c || !fuseOpts(a, b).includes(f)) return false; P.hrt -= c; P.fz.push({ a, b, f, l: 1, h: c }); calc(); return 'mile' },
  fuseup(k) { const P = S.pl, z = P.fz[k]; if (!z || P.hrt < fuseUC(z)) return false; const c = fuseUC(z); P.hrt -= c; z.h += c; z.l++; calc(); return 'mile' },
  unfuse(k) { const P = S.pl, z = P.fz[k]; if (!z) return false; P.hrt += z.h; P.fz.splice(k, 1); calc(); return true },
  pup(id) { const p = PUP[id]; if (!p || plUp(id) || !own(p.need) || !pay(pupC(id), p.it)) return false; S.pl.up[id] = 1; calc(); return 'res' },
  key(k) { const P = S.pl; if (P.key[k] || !pay(0, [KEYIT[k]])) return false; P.key[k] = 1; calc(); return keyN() === 6 ? 'floor' : 'mile' },
  part(x, p) { const m = S.pl.met; if (!metOn() || x < m.x || x >= min(MLEN, m.x + metView()) || m.q[x] !== undefined || !pay(0, PART[p].it(m.s))) return false; m.q[x] = p; return true },
  partall() { const m = S.pl.met; let n = 0; if (metOn()) for (let x = m.x; x < min(MLEN, m.x + metView()); x++) if (m.q[x] === undefined && A.part(x, TER[terr(m.s, x)].p)) n++; return n },
});
function plWorld(P) { P.keep = {}; for (const z of P.fz) if (z.f === 'keep') for (const i of [z.a, z.b]) P.keep[i] = floor(S.lv[i] * min(.9, .2 + .1 * z.l)); if (P.vo2) { let b = -1; S.sl.forEach((a, i) => { if (S.lv[i] && a.some(s => s && s[0] === 'void') && (b < 0 || S.lv[i] * i > S.lv[b] * b)) b = i }); if (b >= 0) P.keep[b] = max(P.keep[b] || 0, floor(S.lv[b] / 3)) } return P }
function plGalaxy(P, r) { P.hrt += P.fz.reduce((a, z) => a + z.h, 0); P.fz = []; P.keep = {}; P.gal = r || 0; return P }
// ---- trofeje a úkoly ----
tr('dv', 'scan', [1, 5, 15, 40], () => S.pl.dv.reduce((a, b) => a + b, 0) + S.pl.dr, v => [`Hlubinné vrty: ${v}`, `Deep Drills: ${v}`]);
tr('cst', 'slev', [1, 12, 50, 200], () => S.pl.cn, v => [`Odlitky: ${v}`, `Castings: ${v}`]);
tr('par', 'lazen', [1, 6, 12, 18, 24], pairN, v => [`Objevené páry čipů: ${v}`, `Chip combos found: ${v}`]);
tr('sat', 'roj', [1, 24, 100, 400], satN, v => [`Družice kolem Slunce: ${v}`, `Satellites around the Sun: ${v}`]);
tr('fuz', 'vforge', [1, 3, 6], () => S.pl.fz.length, v => [`Sloučené dvojice pater: ${v}`, `Fused floor pairs: ${v}`]);
tr('met', 'metro', [1, 3, 5, 7], () => S.pl.met.st, v => [`Metro: stanice ${MST[v][0]}`, `Metro: station ${MST[v][1]}`]);
TROPHY.push({ id: 'key', ic: 'klic', v: 6, f: keyN, n: () => ['Složený Astral Key', 'Astral Key completed'] });
GU.forEach((g, k) => { if (k > 2) TROPHY.push({ id: 'gk' + k, ic: 'truhla', v: 1, f: () => gk(k), n: () => [`Poražený ${g.n[0]}`, `${g.n[1]} beaten`] }) });
const QNEW = [ // [za který úkol ze starého seznamu, co]
  ['BQ7', [Q('Najdi na Měsíci žílu', 'Find a vein on the Moon', () => [S.pl.sc, 1], { crates: 2 }, 'scan'), Q('Najdi stejnou žílu třikrát', 'Find the same vein three times', () => [max(0, ...Object.values(S.pl.vn)), 3], { crates: 3 }, 'scan'), Q('Poraz Lunar Sentinela', 'Beat the Lunar Sentinel', () => [gk(3), 1], { crates: 4 }, 'lod')]],
  ['BQ8', [Q('Oprav zasypanou slévárnu', 'Repair the Buried Foundry', () => [S.pl.fo, 1], { crates: 3 }, 'cast'), Q('Odlij díl pro tři patra', 'Cast parts for three floors', () => [Object.keys(S.pl.cast).length, 3], { crates: 4 }, 'cast'), Q('Poraz Martian Wardena', 'Beat the Martian Warden', () => [gk(5), 1], { crates: 4 }, 'lod')]],
  ['BQ9', [Q('Objev pár čipů', 'Discover a chip combo', () => [pairN(), 1], { crates: 4 }, 'bath'), Q('Objev 5 párů', 'Discover 5 combos', () => [pairN(), 5], { crates: 6 }, 'bath'), Q('Poraz Venusian Oracle', 'Beat the Venusian Oracle', () => [gk(7), 1], { crates: 5 }, 'lod')]],
  ['BQ10', [Q('Vyšli družici kolem Slunce', 'Send a satellite around the Sun', () => [satN(), 1], { crates: 4 }, 'sat'), Q('Měj 12 družic', 'Own 12 satellites', () => [satN(), 12], { crates: 6 }, 'sat'), Q('Slož Astral Key', 'Complete the Astral Key', () => [keyN(), 6], { crates: 8 }, 'klic')]],
  ['BQ11', [Q('Sluč dvě patra', 'Fuse two floors', () => [S.pl.fz.length, 1], { crates: 8 }, 'forge'), Q('Dojeď metrem do Divočiny', 'Take the metro to the Wilds', () => [S.pl.met.st, 1], { crates: 8 }, 'metro')]],
  ['WH', [Q('Dojeď metrem k Poslednímu trůnu', 'Take the metro to the Last Throne', () => [S.pl.met.st, 7], { crates: 15 }, 'metro'), Q('Poraz probuzeného Void Heralda', 'Beat the Awakened Void Herald', () => [rel('mask'), 1], { crates: 25 }, 'metro')]],
];
const QOLD = QUESTS.length, QSH = []; // QSH: kolik nových úkolů přibylo před kterým starým
{ const find = { BQ7: LINES[7].k[0], BQ8: LINES[8].k[0], BQ9: LINES[9].k[0], BQ10: LINES[10].k[0], BQ11: LINES[11].k[0], WH: 'Kosmické kolo' }, o = []; let n = 0; QUESTS.forEach((q, i) => { QSH[i] = n; o.push(q); const h = QNEW.find(z => q.n[0].endsWith(': ' + find[z[0]]) && q.n[0].startsWith('Postav patro') || z[0] === 'WH' && q.n[0].includes(find.WH)); if (h) { o.push(...h[1]); n += h[1].length } }); QSH[QOLD] = n; QUESTS.length = 0; QUESTS.push(...o) }
function plUpgrade() { // starší uložené hry: posunout úkoly a klíč dát tomu, kdo už v Prázdnotě byl
  S.pl = plFix(S.pl); if (!S.set.q2) { S.set.q2 = 1; S.q += QSH[min(S.q, QOLD)] || 0; if (S.alt >= 1.5e5 || S.wheel || S.stars || S.lv[11]) S.pl.key = [1, 1, 1, 1, 1, 1]; if (S.wheel || S.stars) for (let i = 7; i < LN; i++) S.pl.u[i] = 1 } calc();
}
