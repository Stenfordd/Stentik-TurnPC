// ODRAZ – data: hrdinové, předměty, nepřátelé, výzvy, koruny
const pc = v => Math.round(v * 100) + ' %';

const HEROES = {
  panda: { n: 'Panda král', hp: 100, dmg: 15, spd: 400, ch: 3, p: 'Každý třetí odraz v jednom letu ti vrátí skok.' },
  porc: { n: 'Dikobraz', hp: 80, dmg: 14, spd: 410, ch: 3, p: 'Při každém odrazu od zdi vystřelí tři bodliny.', un: 'queen' },
  arma: { n: 'Pásovec', hp: 120, dmg: 17, spd: 370, ch: 2, p: 'Nepřátele proráží skrz, neodráží se od nich.', un: 'lich' },
};

// r: 0 běžný, 1 vzácný, 2 legendární. d(n) popisuje účinek při n kusech.
const ITEMS = {
  naraz: { n: 'Ostnatý obojek', r: 0, d: n => `Náraz dává o ${pc(.25 * n)} větší poškození.` },
  hopik: { n: 'Hopík', r: 0, d: n => `Každý odraz přidá k násobiči navíc +${(.08 * n).toFixed(2).replace('.', ',')}.` },
  bambus: { n: 'Bambus', r: 0, d: n => `Maximum života +${20 * n}. Hned tě vyléčí o 20.` },
  boty: { n: 'Namazané boty', r: 0, d: n => `Letíš o ${pc(.08 * n)} rychleji a dál.` },
  jiskra: { n: 'Jiskra', r: 0, d: n => `Náraz má 35% šanci pustit blesk do ${2 + n} nepřátel za 90 % poškození.` },
  hrebik: { n: 'Hřebíky ve zdi', r: 0, d: n => `Odraz od zdi vystřelí hřebíky (${1 + n}×) po nejbližších nepřátelích za 35 % poškození.` },
  svacina: { n: 'Svačinka', r: 0, d: n => `Za každého poraženého se vyléčíš o ${2 * n}.` },
  zub: { n: 'Ostrý tesák', r: 0, d: n => `Šance na kritický zásah +${12 * n} %. Kritický zásah dává dvojnásobek.` },
  olej: { n: 'Věčný plamen', r: 0, d: n => `Náraz zapálí nepřítele: ${pc(2.1 * n)} poškození během 3 sekund.` },
  hlava: { n: 'Klidná hlava', r: 0, d: n => `Při míření máš o ${(.5 * n).toFixed(1).replace('.', ',')} s zpomaleného času víc a vidíš o ${n} odraz dál.` },
  polstar: { n: 'Polštář', r: 0, d: n => `Dostáváš o ${pc(1 - 100 / (100 + 14 * n))} menší poškození.` },
  hodiny: { n: 'Kapesní hodinky', r: 0, d: n => `Skoky se dobíjejí o ${pc(1 - Math.pow(.85, n))} rychleji.` },
  paka: { n: 'Páčidlo', r: 0, d: n => `Nezraněným nepřátelům dáš o ${pc(.75 * n)} větší poškození.` },
  petarda: { n: 'Petarda', r: 1, d: n => `Náraz má 25% šanci odpálit naváděnou raketu za ${pc(3 * n)} poškození.` },
  led: { n: 'Ledový krystal', r: 1, d: n => `První náraz po skoku zmrazí nepřítele na ${(1 + .4 * n).toFixed(1).replace('.', ',')} s. Zmrazený dostává o 30 % víc.` },
  dvojnik: { n: 'Dvojník', r: 1, un: 'multi', d: n => `Tvůj stín zopakuje každý skok a dává ${pc(.8 * n)} poškození.` },
  zrcadlo: { n: 'Zrcátko', r: 1, un: 'knights', d: n => `${(.35 + .15 * n).toFixed(1).replace('.', ',')} s po skoku vracíš střely zpátky za ${pc(1.5 * n)} poškození.` },
  prach: { n: 'Soudek prachu', r: 1, d: n => `Poražení nepřátelé vybuchnou za ${pc(.8 + .8 * n)} poškození.` },
  upir: { n: 'Upíří zuby', r: 1, un: 'flawless', d: n => `Kritický zásah tě vyléčí o ${2 * n}. Šance na něj +${8 * n} %.` },
  pruzina: { n: 'Pružina', r: 1, d: n => `Máš o ${n} skok víc.` },
  vlna: { n: 'Rázová vlna', r: 1, d: n => `Náraz po dvou a více odrazech zasáhne i okolí za ${pc(.7 * n)} síly nárazu.` },
  kladivo: { n: 'Kladivo', r: 1, d: n => `Nepřátele odhazuješ dál. Kdo narazí do zdi, dostane ${pc(2 * n)} poškození.` },
  bublina: { n: 'Bublina', r: 1, d: n => `V každé místnosti tě ochrání před ${n === 1 ? 'prvním zásahem' : 'prvními ' + n + ' zásahy'}.` },
  orbit: { n: 'Oběžnice', r: 1, d: n => `Krouží kolem tebe ${1 + n} koule. Dávají 60 % poškození a ničí střely.` },
  dira: { n: 'Černá díra', r: 2, un: 'big', d: n => `Každý šestý odraz otevře díru, která nepřátele vtáhne a dává ${pc(.8 * n)} poškození za sekundu.` },
  boure: { n: 'Koruna bouře', r: 2, un: 'bounce', d: n => `Pátý odraz v letu udeří bleskem do všech nepřátel za ${pc(1.8 * n)} poškození.` },
  ctyrlist: { n: 'Čtyřlístek', r: 2, un: 'hoard', d: n => `Všechny šance se hází ${n + 1}× a platí lepší výsledek.` },
  fenix: { n: 'Fénixovo pero', r: 2, un: 'crown', d: n => `Po smrti tě oživí s polovinou života. Pak shoří. Máš ${n}×.` },
  mini: { n: 'Malý následník', r: 2, d: n => `Se skokem vyletí i mláďata (${n}×). Skáčou 4 s a dávají 70 % poškození.` },
  sklo: { n: 'Skleněná koruna', r: 2, un: 'win', d: n => `Poškození ×${2 ** n}, maximum života ÷${2 ** n}.` },
  perpetuum: { n: 'Perpetuum mobile', r: 2, d: n => `Letíš mnohem dál a násobič má strop o ${4 * n} odrazy výš.` },
  titan: { n: 'Titán', r: 2, d: n => `Jsi větší a náraz dává o ${pc(.6 * n)} větší poškození.` },
};
const RAR = ['běžný', 'vzácný', 'legendární'];

// Výzvy odemykají nový obsah. Žádné body, žádné čekání.
const FEATS = {
  queen: { n: 'Královna je mrtvá', d: 'Poraz Královnu slizů.' },
  lich: { n: 'Zpátky do hrobu', d: 'Poraz Lorda kostí.' },
  win: { n: 'Trůn je tvůj', d: 'Poraz Uzurpátora.' },
  crown: { n: 'Dvojitá korunovace', d: 'Vyhraj s 1. korunou nebo vyšší.' },
  bounce: { n: 'Kulečník', d: 'Udělej 12 odrazů v jednom letu.' },
  multi: { n: 'Jedním tahem', d: 'Poraz 4 nepřátele jedním letem.' },
  big: { n: 'Těžká váha', d: 'Dej jeden zásah za 250 a víc.' },
  knights: { n: 'Dýka do zad', d: 'Poraz celkem 15 štítonošů.', max: 15 },
  hoard: { n: 'Plné kapsy', d: 'Měj v jednom runu 12 předmětů.' },
  flawless: { n: 'Ani škrábnutí', d: 'Poraz bosse bez jediného zásahu.' },
};

const CROWNS = [
  'Základní hra.',
  'Nepřátelé mají o 20 % víc života.',
  'Střely létají o 20 % rychleji.',
  'Léčení je o 40 % slabší.',
  'Elitní nepřátelé se objevují i v běžných místnostech.',
  'Skoky se dobíjejí o 25 % pomaleji.',
  'Bossové mají o 35 % víc života a útočí rychleji.',
  'Začínáš se 70 % maximálního života.',
  'Nepřátelé dávají o 40 % větší poškození.',
];

// hp, r poloměr, dmg, m hmotnost, c cena ve vlně, w svět od, col barva šplíchanců
const FOES = {
  slime: { n: 'Sliz', hp: 18, r: 8, dmg: 10, m: 1, c: 1, col: '#66d683' },
  mush: { n: 'Muchomůrka', hp: 24, r: 8, dmg: 8, m: 3, c: 2, col: '#f36f60' },
  bomb: { n: 'Bombík', hp: 14, r: 7, dmg: 20, m: .8, c: 1.6, col: '#ff8a1f' },
  archer: { n: 'Lučištník', hp: 20, r: 7, dmg: 12, m: 1, c: 2, col: '#e9ddc4' },
  knight: { n: 'Štítonoš', hp: 34, r: 8, dmg: 14, m: 2.2, c: 3, col: '#9ea9bf' },
  slime2: { n: 'Dělivý sliz', hp: 32, r: 8, dmg: 11, m: 1.2, c: 2.4, col: '#c566dc' },
  ghost: { n: 'Přízrak', hp: 24, r: 8, dmg: 11, m: 1, c: 2.6, col: '#a6eee0' },
  shaman: { n: 'Šaman', hp: 28, r: 7, dmg: 11, m: 1, c: 3, col: '#c583e8' },
  golem: { n: 'Golem', hp: 85, r: 13, dmg: 18, m: 6, c: 5, col: '#8d89a2' },
  queen: { n: 'Královna slizů', hp: 340, r: 24, dmg: 13, m: 30, boss: 1, col: '#c566dc' },
  lich: { n: 'Lord kostí', hp: 780, r: 15, dmg: 12, m: 20, boss: 1, col: '#a8ff5c' },
  red: { n: 'Uzurpátor', hp: 2100, r: 15, dmg: 18, m: 20, boss: 1, col: '#ffb466' },
};
const WORLDS = [
  { n: 'Zarostlé nádvoří', pool: ['slime', 'slime', 'mush', 'bomb', 'archer', 'knight'], from: [0, 0, 1, 2, 1, 3], boss: 'queen' },
  { n: 'Krypta', pool: ['archer', 'slime2', 'knight', 'ghost', 'bomb', 'shaman', 'mush'], from: [0, 0, 0, 0, 1, 2, 0], boss: 'lich' },
  { n: 'Trůnní sál', pool: ['knight', 'golem', 'ghost', 'shaman', 'archer', 'bomb', 'slime2'], from: [0, 0, 0, 1, 0, 0, 0], boss: 'red' },
];
const DOORS = {
  item: { n: 'Předmět', i: 'd_item' }, elite: { n: 'Elita', i: 'd_elite' }, heal: { n: 'Léčení', i: 'd_heal' },
  dupl: { n: 'Kopie', i: 'd_dupl' }, boss: { n: 'Boss', i: 'd_boss' },
};
// překážky: [druh, x 0–1, y 0–1]
const LAYOUTS = [
  [['pillar', .5, .42]],
  [['pillar', .27, .32], ['pillar', .73, .32]],
  [['block', .5, .3], ['block', .5, .58]],
  [['bumper', .5, .4]],
  [['bumper', .2, .5], ['bumper', .8, .5], ['pillar', .5, .26]],
  [['block', .24, .4], ['block', .76, .4]],
  [['pillar', .25, .24], ['pillar', .75, .24], ['pillar', .25, .62], ['pillar', .75, .62]],
  [['bumper', .5, .22], ['block', .28, .52], ['block', .72, .52]],
  [['block', .36, .36], ['block', .5, .36], ['block', .64, .36]],
  [['bumper', .26, .27], ['bumper', .74, .6]],
  [['pillar', .5, .28], ['bumper', .22, .56], ['bumper', .78, .56]],
];
