// COGS TO COSMOS – data hry. Texty jsou [česky, anglicky].
const LINES = [ // c cena prvního stroje, v výdělek/s, su odběr energie (s každým milníkem ×2, viz lineUse), m stroj, bg pozadí, build suroviny na stavbu patra [surovina, kusů]
  { n: ['Andezitová slitina', 'Andesite Alloy'], k: ['Míchačka', 'Mixer'], m: 'mixer', c: 10, g: 1.120, su: 1, bg: 0, build: [] },
  { n: ['Měděný plech', 'Copper Sheet'], k: ['Lis', 'Press'], m: 'press', c: 2500, g: 1.123, su: 4, bg: 0, build: [[0, 40]] },
  { n: ['Drcené železo', 'Crushed Iron'], k: ['Drticí kola', 'Crushing Wheels'], m: 'crush', c: 2.4e5, g: 1.125, su: 18, bg: 0, build: [[0, 120], [1, 60]] },
  { n: ['Mosaz', 'Brass'], k: ['Slévárna', 'Foundry'], m: 'burner', c: 7.1e8, g: 1.128, su: 120, bg: 1, build: [[1, 140], [2, 100]] },
  { n: ['Ocel', 'Steel'], k: ['Vysoká pec', 'Blast Furnace'], m: 'furnace', c: 1.9e13, g: 1.130, su: 900, bg: 1, build: [[2, 400], [3, 250]] },
  { n: ['Přesný mechanismus', 'Precision Mechanism'], k: ['Montážní rameno', 'Deployer Line'], m: 'deploy', c: 6.3e13, g: 1.133, su: 14e3, bg: 1, build: [[3, 900], [4, 600]] },
  { n: ['Titan', 'Titanium'], k: ['Vrt v Divočině', 'Wilds Drill'], m: 'drill', c: 3e23, g: 1.135, su: 1.2e6, bg: 2, alt: 10, first: 1 / 6, build: [[4, 2e3], [5, 1e3]] },
  { n: ['Selenit', 'Selenite'], k: ['Měsíční vrt', 'Moon Drill'], m: 'moon', c: 4.9e33, g: 1.138, su: 1.5e8, bg: 3, alt: 384, build: [[5, 4e3], [6, 3e3]] },
  { n: ['Rubrium', 'Rubrium'], k: ['Marsovské vozítko', 'Mars Rover'], m: 'mars', c: 3.2e47, g: 1.140, su: 1.2e11, bg: 4, alt: 2e3, build: [[6, 9e3], [7, 7e3]] },
  { n: ['Sulfurit', 'Sulfurite'], k: ['Destilace na Venuši', 'Venus Still'], m: 'venus', c: 5e63, g: 1.143, su: 1e13, bg: 5, alt: 8e3, first: 2.5, build: [[7, 2.2e4], [8, 1.6e4]] },
  { n: ['Solarit', 'Solarite'], k: ['Sluneční sběrač', 'Solar Collector'], m: 'merc', c: 3e86, g: 1.145, su: 3e15, bg: 6, alt: 3.2e4, first: 3.5, build: [[8, 5e4], [9, 4e4]] },
  { n: ['Voidsteel', 'Voidsteel'], k: ['Voidforge', 'Voidforge'], m: 'void', c: 1e114, g: 1.148, su: 1e18, bg: 7, alt: 1.5e5, first: 4, build: [[9, 1.2e5], [10, 1e5]] },
];
const LN = LINES.length;
const PAY = [20, 60, 200, 700, 2500, 9e3, 3e4, 1e5, 3.5e5, 1.2e6, 4e6, 1.4e7]; // za kolik sekund se zaplatí první stroj bez násobičů
LINES.forEach((l, i) => l.v = l.c / PAY[i]);
const POWERS = [
  { n: ['Vodní kolo', 'Water Wheel'], m: 'wheel', c: 2, su: 8, g: 1.120, need: 0 },
  { n: ['Větrník', 'Windmill'], m: 'mill', c: 2.5, su: 60, g: 1.125, need: 2 },
  { n: ['Parní stroj', 'Steam Engine'], m: 'steam', c: .6, su: 1100, g: 1.130, need: 4 },
  { n: ['Reaktor', 'Reactor'], m: 'reaktor', c: .8, su: 26e3, g: 1.135, need: 6 },
  { n: ['Hvězdný motor', 'Star Engine'], m: 'star', c: 1.5, su: 2.6e6, g: 1.140, need: 9 },
];
// obaly strojů: násobek výroby, potřebná úroveň, suroviny a cena v násobcích prvního stroje
const CASES = [
  { n: ['Andezitový obal', 'Andesite Casing'], x: 1 },
  { n: ['Mosazný obal', 'Brass Casing'], x: 3, lvl: 25, need: 3, it: [[3, 200]], c: 60 },
  { n: ['Titanový obal', 'Titanium Casing'], x: 4, lvl: 60, need: 6, it: [[6, 2500], [5, 1500]], c: 2e4 },
  { n: ['Voidsteel obal', 'Voidsteel Casing'], x: 6, lvl: 110, need: 11, it: [[11, 4e4], [10, 3e4]], c: 5e8 },
];
// čipy: e(k) = účinek na úrovni; k = 1, 1.5, 2 … (roste o půl za úroveň)
const CHIPS = {
  copper: { r: 0, n: ['Měděný čip', 'Copper Chip'], d: k => [`Patro bere o ${pct(1 - 1 / (1 + .5 * k))} méně energie.`, `Floor uses ${pct(1 - 1 / (1 + .5 * k))} less power.`] },
  iron: { r: 0, n: ['Železný čip', 'Iron Chip'], d: k => [`Výdělek +${pct(.5 * k)}.`, `Income +${pct(.5 * k)}.`] },
  quarry: { r: 0, n: ['Lomový čip', 'Quarry Chip'], d: k => [`Surovin +${pct(1.5 * k)}.`, `Items +${pct(1.5 * k)}.`] },
  lumber: { r: 0, n: ['Dřevařský čip', 'Lumber Chip'], d: k => [`Celá továrna má +${pct(.06 * k)} energie.`, `The whole factory gets +${pct(.06 * k)} power.`] },
  ember: { r: 0, n: ['Uhlíkový čip', 'Ember Chip'], d: k => [`Roztočená klika tu působí o ${pct(1.2 * k)} víc.`, `The spinning crank boosts this floor ${pct(1.2 * k)} more.`] },
  kinetic: { r: 1, n: ['Kinetický čip', 'Kinetic Chip'], d: k => [`Výdělek +${pct(1.4 * k)}, ale bere o 80 % víc energie.`, `Income +${pct(1.4 * k)}, but uses 80% more power.`] },
  vein: { r: 1, n: ['Žilný čip', 'Vein Chip'], d: k => [`Občas narazí na žílu: 30 s výdělku najednou, síla ×${num(k)}.`, `Sometimes hits a vein: 30 s of income at once, power ×${num(k)}.`] },
  terra: { r: 1, n: ['Zemský čip', 'Terra Chip'], d: k => [`Výdělek +${pct(.005 * k)} za každou úroveň patra.`, `Income +${pct(.005 * k)} per level of the floor.`] },
  harvest: { r: 1, n: ['Sklizňový čip', 'Harvest Chip'], d: k => [`Výdělek +${pct(.14 * k)} za každé postavené patro.`, `Income +${pct(.14 * k)} per floor you own.`] },
  night: { r: 1, n: ['Noční čip', 'Night Chip'], d: k => [`Když nehraješ, patro jede bez omezení na ${pct(k)}.`, `While you are away, this floor runs without limits at ${pct(k)}.`] },
  acid: { r: 1, n: ['Kyselinový čip', 'Acid Chip'], d: k => [`Stroje v patře jsou o ${pct(1 - 1 / (1 + .35 * k))} levnější.`, `Machines on this floor cost ${pct(1 - 1 / (1 + .35 * k))} less.`] },
  lunar: { r: 2, alt: 384, n: ['Měsíční čip', 'Lunar Chip'], d: k => [`Všechna patra NAD ním: výdělek +${pct(.35 * k)}.`, `All floors ABOVE it: income +${pct(.35 * k)}.`] },
  martian: { r: 2, alt: 2e3, n: ['Marsovský čip', 'Martian Chip'], d: k => [`Sousední patra: výdělek +${pct(1.1 * k)}.`, `Neighbouring floors: income +${pct(1.1 * k)}.`] },
  gravity: { r: 2, alt: 384, n: ['Gravitační čip', 'Gravity Chip'], d: k => [`Když má patro nebo soused plný sklad, přebytek promění v kola: výdělek +${pct(.5 * k)}.`, `When this floor or a neighbour has a full vault, the excess turns into cogs: income +${pct(.5 * k)}.`] },
  dust: { r: 2, alt: 2e3, n: ['Prachový čip', 'Dust Chip'], d: k => [`Výdělek +${pct(.6 * k)}. Když chybí energie, patro žádnou nebere a jede naplno.`, `Income +${pct(.6 * k)}. When power runs short, this floor needs none and keeps full speed.`] },
  flare: { r: 2, alt: 3.2e4, n: ['Erupční čip', 'Flare Chip'], d: k => [`Označí patro: dostane navíc ${pct(.06 * k)} z výdělku všech ostatních pater.`, `Marks the floor: it also gets ${pct(.06 * k)} of the income of every other floor.`] },
  mercury: { r: 2, alt: 3.2e4, n: ['Merkurský čip', 'Mercury Chip'], d: k => [`Výdělek +${pct(3.5 * k)}, ale patro nedává suroviny.`, `Income +${pct(3.5 * k)}, but the floor makes no items.`] },
  void: { r: 3, alt: 1.5e5, n: ['Voidový čip', 'Void Chip'], d: k => [`Výdělek +${pct(7 * k)}, sousední patra −25 %.`, `Income +${pct(7 * k)}, neighbouring floors −25%.`] },
};
const CK = Object.keys(CHIPS), RAR = [['běžný', 'common'], ['vzácný', 'rare'], ['planetární', 'planetary'], ['božský', 'cosmic']];
const chipK = l => 1 + .5 * (l - 1);
const RES = [ // need = postavené patro, c cena v násobcích prvního stroje toho patra, it suroviny; výzkum zůstává i v novém světě
  { id: 'maz', n: ['Mazivo', 'Grease'], d: ['Klika dává dvakrát tolik.', 'The crank gives twice as much.'], need: 0, c: 15, it: [[0, 20]] },
  { id: 'rem', n: ['Řemeny', 'Belts'], d: ['Všechno vydělává ×1,5.', 'Everything earns ×1.5.'], need: 1, c: 6, it: [[0, 60]] },
  { id: 'lozi', n: ['Ložiska', 'Bearings'], d: ['Klika se točí 2× déle.', 'The crank keeps spinning twice as long.'], need: 1, c: 20, it: [[1, 50]] },
  { id: 'pas', n: ['Dopravníky', 'Conveyors'], d: ['Dvakrát tolik surovin.', 'Twice as many items.'], need: 2, c: 6, it: [[0, 120], [1, 80]] },
  { id: 'prevod', n: ['Převodovka', 'Gearbox'], d: ['Energie +50 %.', 'Power +50%.'], need: 2, c: 20, it: [[2, 100]] },
  { id: 'cert', n: ['Hořáky', 'Burners'], d: ['Všechno vydělává ×2.', 'Everything earns ×2.'], need: 3, c: 12, it: [[3, 150]] },
  { id: 'kompr', n: ['Komprese', 'Compression'], d: ['Prvních šest pater vydělává ×3.', 'The first six floors earn ×3.'], need: 4, c: 10, it: [[2, 500], [3, 400]] },
  { id: 'pilot', n: ['Autopilot', 'Autopilot'], d: ['Loď létá sama: jedna bedna za 30 minut, i když nehraješ.', 'The ship flies by itself: one crate every 30 minutes, even while you are away.'], need: 4, c: 25, it: [[4, 400]] },
  { id: 'rele', n: ['Automatická klika', 'Auto Crank'], d: ['Klika se nikdy úplně nezastaví, drží aspoň třetinu.', 'The crank never stops, it keeps at least a third of its speed.'], need: 5, c: 8, it: [[5, 400]] },
  { id: 'tank', n: ['Rychlé tankování', 'Fast Refuel'], d: ['Loď je zpátky za polovinu času.', 'The ship is ready in half the time.'], need: 5, c: 25, it: [[4, 1500]] },
  { id: 'smart', n: ['Chytré řízení', 'Smart Control'], d: ['Všechno vydělává ×3.', 'Everything earns ×3.'], need: 5, c: 60, it: [[5, 1200]] },
  { id: 'supra', n: ['Supravodič', 'Superconductor'], d: ['Energie ×2.', 'Power ×2.'], need: 6, c: 10, it: [[6, 2000]] },
  { id: 'scan', n: ['Seismický skener', 'Seismic Scanner'], d: ['Čtyřikrát tolik surovin.', 'Four times as many items.'], need: 6, c: 60, it: [[6, 4000], [5, 3000]] },
  { id: 'regol', n: ['Lunární základna', 'Lunar Base'], d: ['Všechno vydělává ×4.', 'Everything earns ×4.'], need: 7, c: 10, it: [[7, 5000]] },
  { id: 'nabl', n: ['Nízká gravitace', 'Low Gravity'], d: ['Planetární patra vydělávají ×3.', 'Planet floors earn ×3.'], need: 7, c: 200, it: [[7, 12e3], [6, 12e3]] },
  { id: 'rubl', n: ['Rubriový laser', 'Rubrium Laser'], d: ['Žíly jsou dvakrát častější, všechno ×3.', 'Veins are twice as common, everything ×3.'], need: 8, c: 12, it: [[8, 12e3]] },
  { id: 'fuze', n: ['Fúze', 'Fusion'], d: ['Energie ×3.', 'Power ×3.'], need: 8, c: 60, it: [[8, 3e4]] },
  { id: 'atmo', n: ['Kyselé mraky', 'Acid Clouds'], d: ['Všechno vydělává ×5.', 'Everything earns ×5.'], need: 9, c: 15, it: [[9, 3e4]] },
  { id: 'solar', n: ['Sluneční plachta', 'Solar Sail'], d: ['Loď doletí o 50 % výš.', 'The ship flies 50% higher.'], need: 10, c: 15, it: [[10, 5e4]] },
  { id: 'dyson', n: ['Dysonův prstenec', 'Dyson Ring'], d: ['Energie ×5, všechno ×5.', 'Power ×5, everything ×5.'], need: 10, c: 200, it: [[10, 12e4], [9, 12e4]] },
  { id: 'prazd', n: ['Paměť prázdnoty', 'Void Memory'], d: ['Všechno vydělává ×10.', 'Everything earns ×10.'], need: 11, c: 15, it: [[11, 12e4]] },
];
// ---- výpravy: hráč si sám zvolí zboží, cíl, čas a riziko ----
const EXT = [5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240, 360, 480, 720]; // minuty
const EXG = { cogs: ['Kola', 'Cogs'], crates: ['Bedny', 'Crates'], scrap: ['Úlomky', 'Scrap'], item: ['Suroviny', 'Items'] };
// ---- velká laboratoř (po Vrtu v Divočině) ----
// Nová patra vydělávají o tolik víc, že by stará spadla na nulu. Proto se tu nenásobí, ale počítá se podíl z nejlepšího patra:
// 'm' modernizace: patro dostane MODP z nejlepšího patra za každých 100 svých úrovní, a to za každý koupený stupeň
// 'k' míchačka: MIXP z nejlepšího patra za každých 500 strojů v celé továrně; 'p' spojení: +PAIRP za každých 100 úrovní toho druhého
const RES0 = RES.slice(), MODT = [100, 200, 300, 400, 500, 700, 900, 1200, 1500, 2000], MODP = .0025, MIXP = .004, PAIRP = .02, LABP = .1, ROM = ['I', 'II', 'III', 'IV', 'V', 'VI', 'VII', 'VIII', 'IX', 'X'];
const LABS = [ // [patro, cena v násobcích jeho prvního stroje, surovin, kolik stupňů modernizace je otevřených]
  { need: 6, c: 4, it: [[6, 1500], [5, 1500]], t: 3, n: ['Modernizace pater a Tisíc míchadel', 'Floor modernisation and Thousand Whisks'] }, { need: 7, c: 6, it: [[7, 2500], [6, 2500]], t: 5, n: ['Spojení pater a další stupně', 'Floor links and more tiers'] }, { need: 8, c: 6, it: [[8, 6e3], [7, 6e3]], t: 6, n: ['Další stupně', 'More tiers'] },
  { need: 9, c: 6, it: [[9, 14e3], [8, 14e3]], t: 8, n: ['Další stupně', 'More tiers'] }, { need: 10, c: 6, it: [[10, 3e4], [9, 3e4]], t: 9, n: ['Další stupně', 'More tiers'] }, { need: 11, c: 6, it: [[11, 6e4], [10, 6e4]], t: 10, n: ['Další stupně', 'More tiers'] }];
const PAIRS = [[0, 6], [1, 7], [2, 8], [3, 9], [4, 10], [5, 11]];
LABS.forEach((q, k) => RES.push({ id: 'k' + k, g: 'k', lab: k + 1, i: 0, t: k, need: q.need, c: 8, it: [[0, 2500 * (k + 1)]], n: ['Tisíc míchadel ' + ROM[k], 'Thousand Whisks ' + ROM[k]] }));
PAIRS.forEach(([a, b], k) => RES.push({ id: 'p' + k, g: 'p', lab: 2, i: a, j: b, t: k, need: b, c: 15, it: [[a, 4e3], [b, 2e3]], n: [`${LINES[a].k[0]} a ${LINES[b].k[0]}`, `${LINES[a].k[1]} and ${LINES[b].k[1]}`] }));
LINES.forEach((l, i) => MODT.forEach((T0, t) => RES.push({ id: `m${i}_${t}`, g: 'm', lab: 1 + LABS.findIndex(q => q.t > t), i, t, lv: T0, need: i, c: 12 * l.g ** T0, it: [[i, T0 * 5]], n: [`${l.k[0]} ${ROM[t]}`, `${l.k[1]} ${ROM[t]}`] })));
const AFKX = [1, 2, 4, 8]; // Noční směna: kolikrát déle vydrží továrna bez hráče
const PERKIC = { out: 'i_it5', pow: 'i_su', cheap: 'i_cog', start: 'm_mixer', auto: 'x_bot0', fly: 'klika', item: 'i_it2', vault: 'i_vault', crate: 'bedna', off: 'i_c_night' };
const PERKS = [ // za schémata; zůstávají ve všech světech
  { id: 'out', max: 25, c: l => ceil(3 * 1.9 ** l), n: ['Lepší plány', 'Better Plans'], d: l => [`Všechno vydělává ×${num(1.6 ** l)}.`, `Everything earns ×${num(1.6 ** l)}.`] },
  { id: 'pow', max: 15, c: l => ceil(2 * 2 ** l), n: ['Silnější hřídel', 'Stronger Shaft'], d: l => [`Energie ×${num(1.5 ** l)}.`, `Power ×${num(1.5 ** l)}.`] },
  { id: 'cheap', max: 12, c: l => ceil(3 * 2.1 ** l), n: ['Levné díly', 'Cheap Parts'], d: l => [`Stroje a zdroje −${pct(1 - .92 ** l)} z ceny.`, `Machines and power cost −${pct(1 - .92 ** l)}.`] },
  { id: 'start', max: 6, c: l => ceil(2 * 2.4 ** l), n: ['Základní kámen', 'Head Start'], d: l => [`Svět začíná s ${l} ${l === 1 ? 'patrem' : 'patry'} na úrovni 10. Platí hned.`, `A world starts with ${l} floor${l === 1 ? '' : 's'} at level 10. Works right away.`] },
  { id: 'auto', max: 3, c: l => [4, 14, 50][l], n: ['Stavitel', 'Builder'], d: l => [['Nic.', 'Sám kupuje zdroje, když je málo energie. Obaly strojů, jakmile máš 4× víc, než stojí.', 'Kupuje zdroje i stroje. Obaly, sklad a výzkum, jakmile máš 4× víc, než stojí.', 'Kupuje úplně všechno v továrně, i nová patra.'][l], ['Nothing.', 'Buys power when you run short, and casings once you hold 4× their price.', 'Buys power and machines. Casings, the vault and research once you hold 4× their price.', 'Buys everything in the factory, new floors too.'][l]] },
  { id: 'fly', max: 8, c: l => ceil(2 * 2 ** l), n: ['Těžší klika', 'Heavier Crank'], d: l => [`Klika naplno zrychlí továrnu o ${pct(1 + .5 * l)}.`, `A crank at full speed speeds the factory up by ${pct(1 + .5 * l)}.`] },
  { id: 'item', max: 8, c: l => ceil(3 * 2 ** l), n: ['Třídírna', 'Sorting Hall'], d: l => [`Surovin ×${num(1.5 ** l)}.`, `Items ×${num(1.5 ** l)}.`] },
  { id: 'vault', max: 6, c: l => ceil(2 * 2.2 ** l), n: ['Velký sklad', 'Big Vault'], d: l => [`Sklad začíná na úrovni ${l + 1}.`, `The vault starts at level ${l + 1}.`] },
  { id: 'crate', max: 5, c: l => ceil(5 * 2.6 ** l), n: ['Pašerák', 'Smuggler'], d: l => [`Z letu je o ${l} ${l === 1 ? 'bednu' : l < 5 ? 'bedny' : 'beden'} víc.`, `Every flight brings ${l} more crate${l === 1 ? '' : 's'}.`] },
  { id: 'off', max: 3, c: l => [3, 8, 25][l], n: ['Noční směna', 'Night Shift'], d: l => [`Když nehraješ, továrna drží 90 % prvních ${3 * AFKX[l]} h a zastaví se až po ${12 * AFKX[l]} h.`, `While you are away, the factory holds 90% for ${3 * AFKX[l]} h and stops only after ${12 * AFKX[l]} h.`] },
];
// milníky výšky
const ALTS = [[10, ['Divočina', 'The Wilds']], [100, ['Hranice vesmíru', 'Edge of space']], [384, ['Měsíc', 'The Moon']], [2e3, ['Mars', 'Mars']], [8e3, ['Venuše', 'Venus']], [3.2e4, ['Merkur', 'Mercury']], [1.5e5, ['Prázdnota', 'The Void']]];
const SHIP = { // lvl -> [cogs, [surovina, kusů], [surovina, kusů]]
  engine: { n: ['Pohon a balón', 'Engine and Balloon'], max: 60 },
  hull: { n: ['Trup', 'Hull'], max: 7 },
  cargo: { n: ['Nákladový prostor', 'Cargo Hold'], max: 7 },
};
const WHEEL = [ // Kosmické kolo – závěrečný projekt
  { n: ['Osa', 'Axle'], c: 1e16, it: [[11, 1e5], [4, 1e5]] }, { n: ['Paprsky', 'Spokes'], c: 4e18, it: [[11, 2e5], [7, 2e5], [5, 2e5]] },
  { n: ['Zuby', 'Teeth'], c: 5e19, it: [[11, 4e5], [8, 4e5], [6, 4e5]] }, { n: ['Jádro', 'Core'], c: 3e20, it: [[11, 8e5], [9, 8e5], [10, 8e5]] },
  { n: ['První otočka', 'First Turn'], c: 2e21, it: [[11, 2e6], [10, 2e6], [0, 2e6]] }];
