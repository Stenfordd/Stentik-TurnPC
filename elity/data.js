// CtC: ELITY – data. Texty jsou [česky, anglicky].
// ---- čipy: barva, síla (t), co dělá elita v partě a co dělá čip v rukavici ----
// pas(p) = stálý účinek podle síly elity p, act = schopnost na ťuknutí, cd = za kolik sekund se nabije, gl(l) = účinek v rukavici na úrovni l
const pc = v => (v >= 10 ? num(v * 100) : +(v * 100).toFixed(v < .1 ? 1 : 0) + '').replace('.', EN() ? '.' : ',') + (EN() ? '%' : ' %');
const CHIPS = {
  copper: { c: '#e07b4a', t: 1, w: 0, n: ['Měděný', 'Copper'], pas: p => [`Parta útočí o ${pc(.08 * p)} rychleji.`, `The party attacks ${pc(.08 * p)} faster.`], cd: 25, a: ['Výboj', 'Discharge'], ad: p => [`Blesk za ${num(8 * p, 1)} s útoků celé party.`, `Lightning worth ${num(8 * p, 1)} s of party damage.`], gl: l => [`Každé 8. ťuknutí je blesk za ${num(6 * l)}×.`, `Every 8th tap is lightning for ${num(6 * l)}×.`] },
  iron: { c: '#d8dce4', t: 1, w: 0, n: ['Železný', 'Iron'], pas: p => [`Ťukání +${pc(.2 * p)}.`, `Taps +${pc(.2 * p)}.`], cd: 45, a: ['Štít', 'Shield'], ad: p => [`Na ${num(6 + 2 * p, 1)} s zruší útoky bosse: žádné omráčení, léčení ani ztráta času.`, `Cancels boss attacks for ${num(6 + 2 * p, 1)} s: no stun, no healing, no lost time.`], gl: l => [`Ťukání +${pc(.4 * l)}.`, `Taps +${pc(.4 * l)}.`] },
  ember: { c: '#ff6a2b', t: 1, w: 0, n: ['Uhlíkový', 'Ember'], pas: p => [`Nepřítel hoří: všechno poškození +${pc(.08 * p)}.`, `Enemies burn: all damage +${pc(.08 * p)}.`], cd: 30, a: ['Zapálit', 'Ignite'], ad: p => [`8 s bere nepřítel o ${pc(.5 + .25 * p)} víc.`, `The enemy takes ${pc(.5 + .25 * p)} more for 8 s.`], gl: l => [`Ťuknutí zapálí: ještě ${pc(.35 * l)} poškození během 3 s.`, `Taps set fire: ${pc(.35 * l)} extra damage over 3 s.`] },
  terra: { c: '#7fd36b', t: 1, w: 0, n: ['Zemský', 'Terra'], pas: p => [`Poškození bossům +${pc(.15 * p)}.`, `Damage to bosses +${pc(.15 * p)}.`], cd: 50, a: ['Přibít', 'Pin down'], ad: p => [`Čas na bosse se na ${num(3 + 2 * p, 1)} s zastaví.`, `The boss timer stops for ${num(3 + 2 * p, 1)} s.`], gl: l => [`Ťukání do bossů a elit +${pc(.7 * l)}.`, `Taps on bosses and elites +${pc(.7 * l)}.`] },
  kinetic: { c: '#6fe3c9', t: 1, w: 0, n: ['Kinetický', 'Kinetic'], pas: p => [`Každý další nepřítel přijde o ${pc(1 - 1 / (1 + .15 * p))} dřív.`, `Every next enemy arrives ${pc(1 - 1 / (1 + .15 * p))} sooner.`], cd: 40, a: ['Rozjezd', 'Overdrive'], ad: p => [`8 s ťuká sám ${num(6 + 3 * p)}× za sekundu.`, `Taps by itself ${num(6 + 3 * p)}× per second for 8 s.`], gl: l => [`Když držíš prst, ťuká ${num(3 + 1.5 * l, 1)}× za sekundu.`, `Hold your finger to tap ${num(3 + 1.5 * l, 1)}× per second.`] },
  lunar: { c: '#9fc4ff', t: 1.5, w: 3, n: ['Měsíční', 'Lunar'], pas: p => [`Na bosse máš o ${num(1.5 * p, 1)} s víc.`, `You get ${num(1.5 * p, 1)} s more for bosses.`], cd: 45, a: ['Beztíže', 'Weightless'], ad: p => [`8 s dává každý zásah party ${num(1.5 + .5 * p, 1)}×.`, `Every party hit deals ${num(1.5 + .5 * p, 1)}× for 8 s.`], gl: l => [`Ťuknutí do bosse přidá ${num(.04 * l, 2)} s, nejvýš 8 s.`, `Tapping a boss adds ${num(.04 * l, 2)} s, up to 8 s.`] },
  gravity: { c: '#b8c8f0', t: 1.5, w: 3, n: ['Gravitační', 'Gravity'], pas: p => [`Kola +${pc(.2 * p)}.`, `Cogs +${pc(.2 * p)}.`], cd: 50, a: ['Přitáhnout', 'Pull in'], ad: p => [`Další ${2 + floor(p)} nepřátelé přijdou naráz a zásah dostanou všichni.`, `The next ${2 + floor(p)} enemies arrive at once and share every hit.`], gl: l => [`Každé ťuknutí vyklepe ${pc(.02 * l)} odměny za nepřítele.`, `Every tap shakes out ${pc(.02 * l)} of the enemy's reward.`] },
  martian: { c: '#e8683c', t: 2, w: 4, n: ['Marsovský', 'Martian'], pas: p => [`Parta +${pc(.2 * p)}.`, `Party +${pc(.2 * p)}.`], cd: 45, a: ['Zuřivost', 'Rage'], ad: p => [`6 s dává parta ${num(2 + .7 * p, 1)}×.`, `The party deals ${num(2 + .7 * p, 1)}× for 6 s.`], gl: l => [`Rychlé ťukání sílí o 1 % za každý zásah, nejvýš o ${pc(.3 * l)}.`, `Fast tapping gains 1% per hit, up to ${pc(.3 * l)}.`] },
  dust: { c: '#d2693c', t: 2, w: 4, n: ['Prachový', 'Dust'], pas: p => [`Elity chodí o ${pc(.12 * p)} častěji.`, `Elites appear ${pc(.12 * p)} more often.`], cd: 90, a: ['Písečná bouře', 'Sandstorm'], ad: p => [`Další nepřítel je určitě elita${p >= 3 ? ' se dvěma čipy' : ''}.`, `The next enemy is surely an elite${p >= 3 ? ' with two chips' : ''}.`], gl: l => [`Čip z elity padá o ${pc(.12 * l)} častěji.`, `Elites drop chips ${pc(.12 * l)} more often.`] },
  acid: { c: '#9be04a', t: 2.6, w: 5, n: ['Kyselinový', 'Acid'], pas: p => [`Bossové měknou: +${pc(.02 * p)} poškození za každou sekundu boje.`, `Bosses weaken: +${pc(.02 * p)} damage for each second of the fight.`], cd: 60, a: ['Rozleptat', 'Dissolve'], ad: p => [`Sebere nepříteli ${pc(min(.3, .06 + .03 * p))} života.`, `Takes ${pc(min(.3, .06 + .03 * p))} of the enemy's health.`], gl: l => [`Ťuknutí nechá louži: 5 s ještě ${pc(.6 * l)} poškození.`, `Taps leave a puddle: ${pc(.6 * l)} extra damage over 5 s.`] },
  mercury: { c: '#8fa3c0', t: 3.3, w: 6, n: ['Merkurský', 'Mercury'], pas: p => [`Kritický zásah: ${pc(min(.6, .06 * p))} šance na 4×.`, `Critical hit: ${pc(min(.6, .06 * p))} chance for 4×.`], cd: 35, a: ['Drtivá rána', 'Crush'], ad: p => [`Dalších 10 ťuknutí dá ${num(4 + 3 * p)}×.`, `The next 10 taps deal ${num(4 + 3 * p)}×.`], gl: l => [`Ťukání ${num(1 + .8 * l, 1)}×.`, `Taps ${num(1 + .8 * l, 1)}×.`] },
  flare: { c: '#ffb23a', t: 3.3, w: 6, n: ['Sluneční', 'Flare'], pas: p => [`Schopnosti se nabíjejí o ${pc(.1 * p)} rychleji.`, `Abilities recharge ${pc(.1 * p)} faster.`], cd: 60, a: ['Erupce', 'Eruption'], ad: p => [`Ostatním schopnostem zkrátí čekání o ${num(10 + 5 * p)} s.`, `Cuts the wait of the other abilities by ${num(10 + 5 * p)} s.`], gl: l => [`Každé ťuknutí nabije schopnosti o ${num(.04 * l, 2)} s.`, `Every tap recharges abilities by ${num(.04 * l, 2)} s.`] },
  void: { c: '#9a5cff', t: 5, w: 7, n: ['Voidový', 'Void'], pas: p => [`Všechno poškození +${pc(.25 * p)}.`, `All damage +${pc(.25 * p)}.`], cd: 60, a: ['Trhlina', 'Rift'], ad: p => [`Rána za ${num(25 * p)} s útoků celé party.`, `A blow worth ${num(25 * p)} s of party damage.`], gl: l => [`Každé 25. ťuknutí dá ${num(40 * l)}×.`, `Every 25th tap deals ${num(40 * l)}×.`] },
};
const CK = Object.keys(CHIPS);
// ---- mobové ----
const MOBS = {
  hnil: { n: ['Hnilák', 'Rotter'] }, kost: { n: ['Kostík', 'Bonebow'] }, bombr: { n: ['Bombrouk', 'Fusebug'] }, sliz: { n: ['Slizoun', 'Globber'] }, pav: { n: ['Osmonožka', 'Creepspin'] },
  stin: { n: ['Dlouhán', 'Lanker'] }, zhav: { n: ['Žhavík', 'Cinderwisp'] }, kanec: { n: ['Kančák', 'Tuskbrute'] }, hexer: { n: ['Lektvárník', 'Vialist'] },
  skit: { n: ['Rift Skitter', 'Rift Skitter'], tr: 'roj' }, brk: { n: ['Drill Breaker', 'Drill Breaker'] }, dis: { n: ['Rift Disruptor', 'Rift Disruptor'] }, bul: { n: ['Rift Bulwark', 'Rift Bulwark'], tr: 'stit' }, men: { n: ['Rift Mender', 'Rift Mender'], tr: 'leci' },
};
const TRAIT = { stit: ['Štít bere polovinu ran party. Rozbij ho ťukáním.', 'Its shield halves party damage. Break it with taps.'], leci: ['Léčí se, ťukej do něj.', 'It heals itself, keep tapping.'], roj: ['Chodí ve velkém počtu.', 'Comes in swarms.'] };
// ---- světy po 25 zónách; elita má 1 až max čipů z chips ----
const WORLDS = [
  { n: ['Overworld', 'Overworld'], mobs: ['hnil', 'kost', 'bombr', 'sliz', 'pav'], chips: ['copper', 'iron', 'ember', 'terra', 'kinetic'], max: 1, h: '#7fd36b' },
  { n: ['Divočina', 'The Wilds'], mobs: ['skit', 'brk', 'dis', 'bul', 'men'], chips: ['copper', 'iron', 'ember', 'terra', 'kinetic'], max: 1, h: '#6fd84a' },
  { n: ['Hlubina', 'The Depths'], mobs: ['zhav', 'kanec', 'sliz', 'hexer', 'kost'], chips: ['ember', 'iron', 'kinetic', 'copper', 'terra'], max: 2, h: '#ff6a2b' },
  { n: ['Měsíc', 'The Moon'], mobs: ['stin', 'dis', 'hnil', 'skit', 'sliz'], chips: ['lunar', 'gravity', 'iron', 'copper'], max: 2, h: '#9fc4ff' },
  { n: ['Mars', 'Mars'], mobs: ['pav', 'brk', 'bul', 'bombr', 'hnil'], chips: ['martian', 'dust', 'ember', 'terra'], max: 2, h: '#e8683c' },
  { n: ['Venuše', 'Venus'], mobs: ['hexer', 'sliz', 'men', 'pav', 'kanec'], chips: ['acid', 'ember', 'kinetic', 'gravity'], max: 2, h: '#9be04a' },
  { n: ['Merkur', 'Mercury'], mobs: ['zhav', 'brk', 'kost', 'bul', 'stin'], chips: ['mercury', 'flare', 'martian', 'lunar'], max: 2, h: '#ffb23a' },
  { n: ['Prázdnota', 'The Void'], mobs: ['stin', 'dis', 'hexer', 'skit', 'men'], chips: ['void', 'mercury', 'flare', 'acid', 'martian', 'gravity'], max: 3, h: '#9a5cff' },
];
// ---- bossové: zóna ve světě, útoky (viz core.js: ATK), každý útok jinak ----
const BOSS = {
  twin: { w: 0, z: 25, n: ['Twin Borer', 'Twin Borer'], a: ['rush', 'rush', 'charge'], every: 5.2, tr: ['+20 % poškození', '+20% damage'], f: 'all', v: .2 },
  caller: { w: 1, z: 15, n: ['Rift Caller', 'Rift Caller'], a: ['rings', 'adds'], every: 5.2, f: 'elite', v: .15 },
  siege: { w: 1, z: 25, n: ['Siege Warden', 'Siege Warden'], a: ['shield', 'quake', 'rush', 'charge'], every: 4.8, f: 'boss', v: .3 },
  colossus: { w: 2, z: 25, n: ['Core Colossus', 'Core Colossus'], a: ['quake', 'core', 'charge', 'core'], every: 4.6, f: 'tap', v: .4 },
  lunar: { w: 3, z: 15, n: ['Lunar Sentinel', 'Lunar Sentinel'], a: ['spears', 'grav', 'spears'], every: 4.6, chip: 'lunar', f: 'time', v: 2 },
  strider: { w: 3, z: 25, n: ['Null Strider', 'Null Strider'], a: ['quake', 'hop', 'rings'], every: 4.4, f: 'party', v: .4 },
  martian: { w: 4, z: 15, n: ['Martian Warden', 'Martian Warden'], a: ['rush', 'sand', 'quake'], every: 4.4, chip: 'martian', f: 'gold', v: .4 },
  dune: { w: 4, z: 25, n: ['Dune Devourer', 'Dune Devourer'], a: ['bury', 'rush', 'bury', 'sand'], every: 4.4, f: 'all', v: .3 },
  oracle: { w: 5, z: 15, n: ['Venusian Oracle', 'Venusian Oracle'], a: ['totems', 'orbs', 'rain'], every: 4.4, chip: 'acid', f: 'cd', v: .15 },
  brewer: { w: 5, z: 25, n: ['Caustic Brewer', 'Caustic Brewer'], a: ['orbs', 'drink', 'rain', 'drink'], every: 4.2, f: 'drop', v: .25 },
  herald: { w: 6, z: 15, n: ['Solar Herald', 'Solar Herald'], a: ['clones', 'rings', 'spears'], every: 4.2, chip: 'flare', f: 'party', v: .5 },
  helios: { w: 6, z: 25, n: ['Helios Engine', 'Helios Engine'], a: ['sun', 'spears', 'core', 'sun'], every: 4.2, f: 'tap', v: .5 },
  void: { w: 7, z: 15, n: ['Void Herald', 'Void Herald'], a: ['hop', 'orbs', 'clones'], every: 4, chip: 'void', f: 'boss', v: .5 },
  awake: { w: 7, z: 25, n: ['Void Herald, Awakened', 'Void Herald, Awakened'], ph: [['hop', 'orbs'], ['floor', 'spears'], ['mirror', 'clones'], ['hands', 'core']], every: 3.6, f: 'all', v: 1 },
};
const BK = Object.keys(BOSS);
const FX = { all: ['všechno poškození', 'all damage'], elite: ['výskyt elit', 'elite chance'], boss: ['poškození bossům', 'boss damage'], tap: ['ťukání', 'taps'], time: ['s na bosse', 's for bosses'], party: ['parta', 'party'], gold: ['kola', 'cogs'], cd: ['rychlost nabíjení', 'recharge speed'], drop: ['šance na čip', 'chip chance'] };
// ---- místa v partě: každé má vlastní cenu a sílu, elity mezi nimi můžeš přehazovat ----
const SLOTS = [{ c: 12, d: 2, z: 1 }, { c: 400, d: 14, z: 6 }, { c: 3e4, d: 160, z: 14 }, { c: 6e6, d: 3.2e3, z: 26 }, { c: 6e9, d: 1.6e5, z: 41 }, { c: 5e13, d: 2.4e7, z: 61 }, { c: 4e18, d: 1e10, z: 86 }, { c: 2e24, d: 1.4e13, z: 116 }];
// ---- vylepšení za jádra; zůstávají ----
const PERKS = [
  { id: 'all', ic: 'sila', max: 60, c: l => ceil(2 * 1.32 ** l), n: ['Lepší slitina', 'Better Alloy'], d: l => [`Všechno poškození ${num(1.3 ** l, 1)}×.`, `All damage ${num(1.3 ** l, 1)}×.`] },
  { id: 'tap', ic: 'ruka', b: 'ruka', max: 40, c: l => ceil(2 * 1.4 ** l), n: ['Těžký klíč', 'Heavy Wrench'], d: l => [`Ťukání ${num(1.5 ** l, 1)}×.`, `Taps ${num(1.5 ** l, 1)}×.`] },
  { id: 'par', ic: 'parta', b: 'parta', max: 40, c: l => ceil(2 * 1.4 ** l), n: ['Výcvik party', 'Party Drills'], d: l => [`Parta ${num(1.4 ** l, 1)}×.`, `Party ${num(1.4 ** l, 1)}×.`] },
  { id: 'gold', ic: 'kolo', max: 40, c: l => ceil(2 * 1.4 ** l), n: ['Sběrač kol', 'Cog Collector'], d: l => [`Kola ${num(1.5 ** l, 1)}×.`, `Cogs ${num(1.5 ** l, 1)}×.`] },
  { id: 'crit', ic: 'terc', b: 'ruka', max: 10, c: l => ceil(4 * 1.9 ** l), n: ['Přesná rána', 'Precise Hit'], d: l => [`Ťuknutí má ${4 * l} % šanci na 5×.`, `Taps have a ${4 * l}% chance for 5×.`] },
  { id: 'auto', ic: 'robot', b: 'parta', max: 4, c: l => [6, 30, 150, 800][l], n: ['Autopilot', 'Autopilot'], d: l => [['Nic.', 'Parta sama používá schopnosti.', 'Navíc sama odrazí pětinu útoků bossů.', 'Odrazí třetinu útoků a kupuje úrovně v partě.', 'Odrazí polovinu útoků a kupuje i ťukání.'][l], ['Nothing.', 'The party uses abilities by itself.', 'Also deflects a fifth of boss attacks.', 'Deflects a third and buys party levels.', 'Deflects half and buys tap levels too.'][l]] },
  { id: 'start', ic: 'skok', max: 30, c: l => ceil(3 * 1.55 ** l), n: ['Náskok', 'Head Start'], d: l => [`Začneš v zóně ${1 + 5 * l}, nejvýš v 60 % rekordu.`, `You start in zone ${1 + 5 * l}, at most 60% of your record.`] },
  { id: 'less', ic: 'roj', max: 5, c: l => ceil(5 * 3 ** l), n: ['Rychlá cesta', 'Shortcut'], d: l => [`Zóna má ${10 - l} nepřátel.`, `A zone has ${10 - l} enemies.`] },
  { id: 'time', ic: 'cas', max: 10, c: l => ceil(4 * 1.9 ** l), n: ['Přesné hodiny', 'Fine Clockwork'], d: l => [`Na bosse máš o ${2 * l} s víc.`, `You get ${2 * l} s more for bosses.`] },
  { id: 'elite', ic: 'cip', max: 10, c: l => ceil(5 * 1.9 ** l), n: ['Radar na elity', 'Elite Radar'], d: l => [`Elitou je ${pc(.08 + .012 * l)} nepřátel.`, `${pc(.08 + .012 * l)} of enemies are elites.`] },
  { id: 'cd', ic: 'blesk', max: 10, c: l => ceil(4 * 1.8 ** l), n: ['Rychlonabíječka', 'Fast Charger'], d: l => [`Schopnosti se nabíjejí o ${8 * l} % rychleji.`, `Abilities recharge ${8 * l}% faster.`] },
  { id: 'off', ic: 'mesic', b: 'parta', max: 4, c: l => [4, 15, 60, 250][l], n: ['Noční hlídka', 'Night Watch'], d: l => [`Bez tebe parta sbírá kola na ${25 + 15 * l} % až ${4 + 4 * l} h.`, `While you are away the party collects ${25 + 15 * l}% of cogs for up to ${4 + 4 * l} h.`] },
];
const DOCS = {
  ruka: { ic: 'ruka', c: '#ffb23a', n: ['Ruka', 'Hand'], d: ['Ťukání 5×, parta 0,6×. Když držíš prst, ťuká 5× za sekundu.', 'Taps 5×, party 0.6×. Hold your finger to tap 5× per second.'] },
  parta: { ic: 'parta', c: '#6fe3c9', n: ['Parta', 'Party'], d: ['Parta 2,5×, ťukání 0,4×. Schopnosti používá sama a odrazí čtvrtinu útoků.', 'Party 2.5×, taps 0.4×. It uses abilities by itself and deflects a quarter of the attacks.'] },
};

// ---- cesty: po každém bossovi tři na výběr. Riziko platí do dalšího bosse, odměna po něm až do konce výpravy ----
const RISKS = { // l = obtížnost 1–3
  klid: { l: 1, ic: 'mir', n: ['Klidná stezka', 'Quiet Trail'], d: ['Nic zvláštního tě nečeká.', 'Nothing special ahead.'] }, mlha: { l: 1, ic: 'roj', n: ['Rojiště', 'Swarm Grounds'], d: ['V každé zóně jsou o 3 nepřátelé víc.', 'Every zone has 3 more enemies.'] }, sber: { l: 1, ic: 'kolo', n: ['Chudý kraj', 'Barren Land'], d: ['Nepřátelé dávají o třetinu míň kol.', 'Enemies give a third fewer cogs.'] },
  tuhy: { l: 2, ic: 'stit', n: ['Obrněná hlídka', 'Armoured Patrol'], d: ['Nepřátelé vydrží 1,6× víc.', 'Enemies have 1.6× health.'] }, spech: { l: 2, ic: 'cas', n: ['Tikající štola', 'Ticking Tunnel'], d: ['Na bosse máš o 8 s míň.', 'You get 8 s less for the boss.'] }, stity: { l: 2, ic: 'stit', n: ['Štítová zeď', 'Shield Wall'], d: ['Všichni nepřátelé mají štít, rozbiješ ho ťukáním.', 'Every enemy has a shield you break with taps.'] }, vybity: { l: 2, ic: 'blesk', n: ['Hluché místo', 'Dead Zone'], d: ['Schopnosti se nabíjejí dvakrát pomaleji.', 'Abilities recharge half as fast.'] },
  peklo: { l: 3, ic: 'boss', n: ['Titání průsmyk', 'Titan Pass'], d: ['Nepřátelé vydrží 3× víc.', 'Enemies have 3× health.'] }, zuri: { l: 3, ic: 'zona', n: ['Bouře ran', 'Storm of Blows'], d: ['Boss útočí o polovinu častěji a rychleji.', 'The boss attacks half again as often and faster.'] }, elity: { l: 3, ic: 'cip', n: ['Doupě elit', 'Elite Den'], d: ['Elity chodí 4× častěji a vydrží 2,5× víc.', 'Elites come 4× as often with 2.5× health.'] }, tma: { l: 3, ic: 'mesic', n: ['Bez party', 'On Your Own'], d: ['Na bosse dává parta jen čtvrtinu poškození.', 'Your party deals only a quarter of its damage to the boss.'] },
};
const BOONS = { // hodnota podle obtížnosti; t: x = násobí, + = přičítá
  all: { ic: 'sila', v: [1.12, 1.3, 1.6], d: v => [`všechno poškození ${num(v, 2)}×`, `all damage ${num(v, 2)}×`] }, tap: { ic: 'ruka', v: [1.25, 1.6, 2.3], d: v => [`ťukání ${num(v, 2)}×`, `taps ${num(v, 2)}×`] }, par: { ic: 'parta', v: [1.18, 1.45, 2], d: v => [`parta ${num(v, 2)}×`, `party ${num(v, 2)}×`] }, gold: { ic: 'kolo', v: [1.3, 1.8, 2.8], d: v => [`kola ${num(v, 2)}×`, `cogs ${num(v, 2)}×`] },
  core: { ic: 'jadro', add: 1, v: [.04, .1, .2], d: v => [`o ${pc(v)} víc jader na konci výpravy`, `${pc(v)} more cores at the end of the run`] }, time: { ic: 'cas', add: 1, v: [1, 2, 4], d: v => [`o ${num(v)} s víc na každého bosse`, `${num(v)} s more for every boss`] }, cd: { ic: 'blesk', add: 1, v: [.08, .18, .35], d: v => [`schopnosti se nabíjejí o ${pc(v)} rychleji`, `abilities recharge ${pc(v)} faster`] }, chip: { ic: 'cip', add: 1, v: [1, 2, 4], d: v => [`${v}× čip z tohohle světa`, `${v}× chip from this world`] },
};
