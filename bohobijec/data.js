// BOHOBIJEC – data: hrdinové, itemy, božské síly, kombinace, nepřátelé, biomy
let EN = false; // jazyk přepíná lang.js
const L = (cs, en) => EN ? en : cs;
const pc = v => Math.round(v * 100) + (EN ? '%' : ' %'), dec = (v, k = 1) => EN ? v.toFixed(k) : v.toFixed(k).replace('.', ',');
const less = (a, n) => 1 - 100 / (100 + a * n); // klesající výnos

const HEROES = {
  panda: { n: 'Panda král', hp: 140, dmg: 13, spd: 110, as: 2.1, rng: 34, lc: 2, p: 'Kombo tří seků, třetí je otočka dokola. Vyvážený, sedí mu všechno.' },
  porc: { n: 'Dikobraz', hp: 130, dmg: 13, spd: 114, as: 2.35, rng: 31, lc: 2, p: 'Rychlé bodnutí a z každého vyletí tři bodliny. Spouští efekty nejčastěji.', un: 'god' },
  arma: { n: 'Pásovec', hp: 180, dmg: 18, spd: 104, as: 1.25, rng: 40, lc: 2, p: 'Pomalé drtivé otočky kolem dokola. Vydrží nejvíc a snadno omráčí i velké.', un: 'gods3' },
  red: { n: 'Uzurpátor', hp: 115, dmg: 13, spd: 118, as: 1.95, rng: 40, lc: 3, p: 'Široké seky korunou a tři výpady. Nejrychlejší, ale křehký.', un: 'loop' },
};

// r: 0 bílý, 1 zelený, 2 červený, 3 božský
const ITEMS = {
  naraz: { n: 'Ostnatý obojek', r: 0, d: n => `O ${pc(.1 * n)} větší poškození.` },
  energ: { n: 'Energeťák', r: 0, d: n => `Útočíš o ${pc(.15 * n)} rychleji.` },
  zub: { n: 'Ostrý tesák', r: 0, d: n => `Šance na kritický zásah +${10 * n} %. Kritický dává dvojnásobek.` },
  boty: { n: 'Namazané boty', r: 0, d: n => `Běháš o ${pc(.1 * n)} rychleji.` },
  bambus: { n: 'Bambus', r: 0, d: n => `Maximum života +${25 * n}.` },
  svacina: { n: 'Svačinka', r: 0, d: n => `Zabití tě vyléčí o ${2 * n}.` },
  paka: { n: 'Páčidlo', r: 0, d: n => `Skoro nezraněným nepřátelům dáš o ${pc(.75 * n)} víc.` },
  olej: { n: 'Věčný plamen', r: 0, d: n => `10% šance zapálit cíl za ${pc(2 * n)} poškození během 3 s.` },
  trisky: { n: 'Třísky', r: 0, d: n => `${10 * n}% šance na krvácení za 240 % poškození. Krvácení se sčítá.` },
  polstar: { n: 'Polštář', r: 0, d: n => `Dostáváš o ${pc(less(14, n))} menší poškození.` },
  hodiny: { n: 'Kapesní hodinky', r: 0, d: n => `Výpad se dobíjí o ${pc(1 - .88 ** n)} rychleji.` },
  mesec: { n: 'Měšec', r: 0, d: n => `O ${pc(.12 * n)} víc zlata.` },
  naplast: { n: 'Náplast', r: 0, d: n => `Dvě sekundy po zásahu tě vyléčí o ${12 * n}.` },
  lotos: { n: 'Lotos', r: 0, d: n => `Vyčištěný tábor tě vyléčí o ${15 * n} % života.` },
  stit: { n: 'Štít', r: 0, d: n => `Štít za ${pc(.1 * n)} života. Obnoví se po 5 s bez zásahu.` },
  hopik: { n: 'Hopík', r: 0, d: n => `Sek se odrazí na ${n} ${n === 1 ? 'dalšího nepřítele' : 'další nepřátele'} za 50 %.` },
  terc: { n: 'Terč', r: 0, d: n => `Bohům, šampionům a elitám dáš o ${pc(.2 * n)} víc.` },
  dalek: { n: 'Dalekohled', r: 0, d: n => `Dosah seku +${pc(.25 * n)}.` },
  brousek: { n: 'Brousek', r: 0, d: n => `Výpad dává o ${pc(.25 * n)} větší poškození.` },
  boxer: { n: 'Boxerská rukavice', r: 0, d: n => `Třetí sek v kombu dává o ${pc(.4 * n)} víc.` },
  chilli: { n: 'Chilli', r: 0, d: n => `Zuřivost roste o ${pc(.2 * n)} rychleji.` },
  caj: { n: 'Zelený čaj', r: 0, d: n => `Mimo boj se léčíš o ${2 * n} % života za sekundu navíc.` },
  kompas: { n: 'Kompas', r: 0, d: n => `Ukáže všechny bedny na mapě a mimo boj běháš o ${pc(.2 * n)} rychleji.` },
  harpuna: { n: 'Harpuna', r: 1, d: n => `Výpad letí o ${pc(.15 * n)} dál a dává o ${pc(.2 * n)} víc.` },
  srp: { n: 'Srp', r: 1, d: n => `Zabití výpadem přidá na 6 s ${pc(.08 * n)} poškození seků. Sčítá se až 6×.` },
  zelva: { n: 'Želví krunýř', r: 1, d: n => `Paráda ti dá štít za ${pc(.15 * n)} života.` },
  pohar: { n: 'Krvavý pohár', r: 1, d: n => `Seky a výpady tě vyléčí o ${3 * n} % poškození.` },
  retez: { n: 'Řetěz', r: 1, d: n => `Výpad švihne ${2 * n} další nepřátele v okolí za 60 %.` },
  klic: { n: 'Zlatý klíč', r: 1, d: n => `Každá ${max(2, 5 - n)}. placená bedna je zadarmo.` },
  maska: { n: 'Maska berserka', r: 2, d: n => `Božská forma trvá o ${3 * n} s déle.` },
  ostri: { n: 'Měsíční ostří', r: 2, d: n => `Každý sek vyšle vlnu, která proletí nepřáteli za ${pc(.7 * n)}.` },
  kostka: { n: 'Kostka osudu', r: 2, d: n => `Z bedny si vybereš jeden ze ${min(4, 1 + n)} itemů.` },
  presyp: { n: 'Přesýpací hodiny', r: 2, d: n => `Paráda zmrazí všechny kolem na ${dec(1 + .5 * n)} s.` },
  petarda: { n: 'Petarda', r: 1, d: n => `10% šance odpálit raketu za ${pc(3 * n)} síly zásahu.` },
  jiskra: { n: 'Jiskra', r: 1, d: n => `25% šance na blesk do ${2 + n} nepřátel za 80 % síly zásahu.` },
  prach: { n: 'Soudek prachu', r: 1, d: n => `Zabití vybuchnou za ${pc(1.5 * n)} poškození.` },
  led: { n: 'Ledový krystal', r: 1, d: n => `${Math.round(less(6, n) * 100)}% šance zmrazit. Zmrazený dostává o 30 % víc.` },
  upir: { n: 'Upíří zuby', r: 1, d: n => `Kritický zásah léčí o ${3 * n}. Šance na něj +5 %.` },
  pijav: { n: 'Pijavice', r: 1, d: n => `Každý zásah tě vyléčí o ${n}.` },
  pruzina: { n: 'Pružina', r: 1, d: n => `Máš o ${n} výpad víc.` },
  orbit: { n: 'Oběžnice', r: 1, d: n => `Krouží kolem tebe ${1 + n} koule za 80 % a ničí střely.` },
  kladivo: { n: 'Kladivo', r: 1, d: n => `${Math.round(less(8, n) * 100)}% šance omráčit na 1,5 s.` },
  zrcadlo: { n: 'Zrcátko', r: 1, d: n => `Paráda smete střely kolem a dá ${pc(3 * n)} všem okolo.` },
  bublina: { n: 'Bublina', r: 1, d: n => `Jednou za ${dec(14 * .8 ** (n - 1), 0)} s zablokuje zásah.` },
  d_heal: { n: 'Hladové srdce', r: 1, d: n => `Zabití přidá natrvalo 1 život, nejvýš ${80 * n}.` },
  metron: { n: 'Metronom', r: 1, d: n => `Kritický zásah zrychlí útok o 12 %. Sčítá se až ${2 + n}×. Šance na něj +5 %.` },
  titan: { n: 'Titán', r: 2, d: n => `Každý zásah vybuchne za ${pc(.4 + .2 * n)} síly do okolí.` },
  ctyrlist: { n: 'Čtyřlístek', r: 2, d: n => `Všechny šance se hází ${n + 1}× a platí lepší výsledek.` },
  fenix: { n: 'Fénixovo pero', r: 2, d: n => `Po smrti tě oživí a shoří. Máš ${n}×.` },
  sklo: { n: 'Skleněná koruna', r: 2, un: 'win', d: n => `Poškození ×${2 ** n}, maximum života ÷${2 ** n}.` },
  dira: { n: 'Černá díra', r: 2, d: n => `Každých ${dec(9 * .8 ** (n - 1), 0)} s vtáhne nepřátele do díry za 100 % čtyřikrát za sekundu.` },
  boure: { n: 'Koruna bouře', r: 2, un: 'swarm', d: n => `Každé desáté zabití udeří bleskem do všech v okolí za ${pc(5 * n)}.` },
  dvojnik: { n: 'Dvojník', r: 2, d: n => `Tvůj stín zopakuje každý sek za ${pc(.5 * n)}.` },
  perpetuum: { n: 'Perpetuum mobile', r: 2, un: 'fast', d: n => `Zabití zkrátí dobíjení výpadu o ${dec(.5 * n)} s a na chvíli tě zrychlí.` },
  mini: { n: 'Malý následník', r: 2, un: 'gods9', d: n => `Doprovází tě ${n}× mládě, které skáče po nepřátelích za 200 %.` },
  gilot: { n: 'Gilotina', r: 2, un: 'big', d: n => `Kritický zásah dává místo dvojnásobku ×${2 + n}.` },

  g_vojsko: { n: 'Vojsko mrtvých', g: 'anubis', d: n => `Zabitý nepřítel má ${Math.round(100 * (1 - .72 ** n))}% šanci vstát a bojovat za tebe 12 s.` },
  g_vahy: { n: 'Váhy srdce', g: 'anubis', d: n => `Obyčejní nepřátelé pod ${pc(less(13, n))} života rovnou zemřou.` },
  g_znacka: { n: 'Znamení smrti', g: 'anubis', d: n => `Výpad označí zasažené. Pět sekund dostávají o ${pc(.4 * n)} víc.` },
  g_stopa: { n: 'Sluneční stopa', g: 'ra', d: n => `Výpad za sebou nechá oheň, který pálí za ${pc(2 * n)} za sekundu.` },
  g_paprsek: { n: 'Paprsek Ra', g: 'ra', d: n => `Každých 6 s pálí paprsek nejsilnějšího nepřítele. Sílí až na ${pc(4 * n)} za sekundu.` },
  g_zar: { n: 'Polední žár', g: 'ra', d: n => `Všechno do ${38 + 8 * n} px kolem tebe se peče za ${pc(.7 * n)} za sekundu.` },
  g_tornado: { n: 'Písečná bouře', g: 'set', d: n => `Každé 4 s vyšle ${n}× tornádo, které vtahuje a drtí za 150 % za sekundu.` },
  g_chaos: { n: 'Úder chaosu', g: 'set', d: n => `Každý desátý zásah dá navíc ${pc(5 * n)} poškození.` },
  g_zavoj: { n: 'Pouštní závoj', g: 'set', d: n => `Po výpadu útočíš 2 s o ${pc(.6 * n)} rychleji.` },
  g_dopad: { n: 'Dopad Mjölniru', g: 'thor', d: n => `Výpad skončí ránou do země za ${pc(3 * n)} a omráčí.` },
  g_navrat: { n: 'Vracející se kladivo', g: 'thor', d: n => `Každé 3 s hodíš kladivo, které proletí vším a vrátí se. ${pc(2.5 * n)} za zásah.` },
  g_hrom: { n: 'Hromobití', g: 'thor', d: n => `12% šance svolat blesk za ${pc(3 * n)} síly zásahu do okolí.` },
  g_klam: { n: 'Falešný bůh', g: 'loki', d: n => `Výpad nechá dvojníka. Láká nepřátele a po 3 s vybuchne za ${pc(4 * n)}.` },
  g_kopie: { n: 'Lstivá kopie', g: 'loki', d: n => `Bedna má ${Math.round(100 * (1 - .8 ** n))}% šanci dát item dvakrát.` },
  g_dyky: { n: 'Jedové dýky', g: 'loki', d: n => `Kritický zásah vyhodí ${1 + n} dýky, které otráví za 200 %.` },
  g_havrani: { n: 'Huginn a Munin', g: 'odin', d: n => `${2 * n} havrani létají s tebou a klovou za 150 %.` },
  g_gungnir: { n: 'Gungnir', g: 'odin', d: n => `Každý osmý sek vyšle oštěp skrz všechno za ${pc(5 * n)}.` },
  g_oko: { n: 'Obětované oko', g: 'odin', d: n => `Šance na kritický zásah +${15 * n} % a kritický dává o ${pc(.3 * n)} víc.` },
  g_tyc: { n: 'Zlatá tyč', g: 'wukong', d: n => `Každý pátý sek zasáhne všechno do ${46 + 10 * n} px za 250 %.` },
  g_chlup: { n: 'Opičí chlupy', g: 'wukong', d: n => `Výpad nechá klona, který 5 s útočí za ${pc(.5 * n)}.` },
  g_broskev: { n: 'Nesmrtelná broskev', g: 'wukong', d: n => `Na každé mapě tě ${n}× oživí s plným životem.` },
  g_kola: { n: 'Ohnivá kola', g: 'nezha', d: n => `Běháš o ${pc(.12 * n)} rychleji a každých pár kroků kolem tebe šlehne oheň za ${pc(1.2 * n)}.` },
  g_obruce: { n: 'Obruče vesmíru', g: 'nezha', d: n => `Každé 3 s vyletí obruč a odrazí se mezi ${3 + 2 * n} nepřáteli za 200 %.` },
  g_hlavy: { n: 'Tři hlavy', g: 'nezha', d: n => `Každý sek vyšle ${n} ${n === 1 ? 'ohnivou kouli' : 'ohnivé koule'} po vzdálených nepřátelích za 70 %.` },
  g_vlna: { n: 'Dračí vlna', g: 'drak', d: n => `Každých 5 s vyjede vlna, odhodí nepřátele a dá ${pc(3 * n)}.` },
  g_perla: { n: 'Dračí perla', g: 'drak', d: n => `Štít za ${25 + 15 * n} % života. Obnoví se po 5 s bez zásahu.` },
  g_dest: { n: 'Dračí déšť', g: 'drak', d: n => `Kolem tebe padá ${2 * n} vodních střel za sekundu za 120 %.` },
};
for (const k in ITEMS) if (ITEMS[k].g) ITEMS[k].r = 3;
// božská forma podle posledního poraženého boha
const FORMS = {
  kral: ['Královský hněv', 'Silnější, rychlejší a skoro nezastavitelný.'], anubis: ['Forma Anubise', 'Z podsvětí ti vstávají duše.'], ra: ['Forma Ra', 'Spaluješ všechno kolem.'], set: ['Forma Seta', 'Rozpoutáš tornáda.'], thor: ['Forma Thora', 'Každý sek svolá blesk.'], loki: ['Forma Lokiho', 'Bojuje za tebe armáda klonů.'], odin: ['Forma Odina', 'Z nebe prší oštěpy.'], wukong: ['Forma Wukonga', 'Obří tyč zasáhne všechno kolem.'], nezha: ['Forma Nezhy', 'Výpady bez omezení, za tebou hoří zem.'], drak: ['Forma Ao Guanga', 'Vlny smetou každého.'],
};
const RAR = ['obyčejný', 'vzácný', 'legendární', 'božský'];
const POWERS = g => Object.keys(ITEMS).filter(k => ITEMS[k].g === g);

// Kombinace dvou bohů. Ve hře se nikde neprozradí předem, jen naznačí.
const COMBOS = {
  einherjar: { n: 'Einherjar', a: 'g_vojsko', b: 'g_hrom', d: 'Tvoji mrtví metají blesky.', h: 'Mrtví a hrom.' },
  firestorm: { n: 'Ohnivá smršť', a: 'g_tornado', b: 'g_kola', d: 'Tornáda hoří a dávají trojnásobek.', h: 'Písek a ohnivá kola.' },
  tricksters: { n: 'Dva šprýmaři', a: 'g_klam', b: 'g_chlup', d: 'Klony i dvojníci vydrží dvakrát déle a dvojník také útočí.', h: 'Dva největší podvodníci mytologie.' },
  stormsea: { n: 'Bouře na moři', a: 'g_hrom', b: 'g_dest', d: 'Promočení nepřátelé dostávají blesky vždycky.', h: 'Voda vede proud.' },
  omen: { n: 'Poslové smrti', a: 'g_havrani', b: 'g_vahy', d: 'Havrani popravují pod dvojnásobnou hranicí a vždy vzkřísí ducha.', h: 'Ptáci, co čekají na mrtvé.' },
  sunstaff: { n: 'Sluneční tyč', a: 'g_tyc', b: 'g_stopa', d: 'Úder tyče nechá kolem tebe hořet zem.', h: 'Zlato, které pálí.' },
  trident: { n: 'Trojitý Gungnir', a: 'g_gungnir', b: 'g_hlavy', d: 'Oštěpy letí tři najednou.', h: 'Tři ruce, tři oštěpy.' },
  chaosgod: { n: 'Čirý chaos', a: 'g_chaos', b: 'g_kopie', d: 'Každá bedna má 8% šanci vydat božskou sílu.', h: 'Chaos a lest.' },
};

const FEATS = {
  god: { n: 'První krev', d: 'Poraz prvního boha.' },
  gods3: { n: 'Tři trůny', d: 'Poraz bohy na všech třech mapách v jednom runu.' },
  win: { n: 'Bohobijec', d: 'Vyhraj run.' },
  loop: { n: 'Ještě jedno kolo', d: 'Poraz boha ve smyčce.' },
  gods9: { n: 'Prázdná nebesa', d: 'Poraz každého z devíti bohů aspoň jednou.' },
  combo: { n: 'Svatokrádež', d: 'Objev kombinaci dvou bohů.' },
  swarm: { n: 'Řezník', d: 'Zabij 300 nepřátel v jednom runu.' },
  fast: { n: 'Spěchám', d: 'Vyzvi boha do 2,5 minuty od začátku mapy.' },
  big: { n: 'Jedna rána', d: 'Dej jeden zásah za 1 000 a víc.' },
  flawless: { n: 'Nedotknutelný', d: 'Poraz boha bez zásahu.' },
};

const GODS = {
  anubis: { n: 'Anubis', t: 'Pán mrtvých', col: '#ffcb3f', hp: 1000, r: 15, dmg: 15, spd: 46 },
  ra: { n: 'Ra', t: 'Oko slunce', col: '#ff9a2f', hp: 950, r: 15, dmg: 15, spd: 30 },
  set: { n: 'Set', t: 'Bůh bouří a chaosu', col: '#ee5a4a', hp: 1050, r: 15, dmg: 16, spd: 60 },
  thor: { n: 'Thor', t: 'Hromovládce', col: '#5fd0ff', hp: 1020, r: 16, dmg: 15, spd: 52 },
  loki: { n: 'Loki', t: 'Otec lží', col: '#5fd6b8', hp: 850, r: 13, dmg: 13, spd: 64 },
  odin: { n: 'Odin', t: 'Všeotec', col: '#7dfff0', hp: 1050, r: 15, dmg: 16, spd: 40 },
  wukong: { n: 'Sun Wukong', t: 'Opičí král', col: '#ffd84a', hp: 1050, r: 14, dmg: 15, spd: 78 },
  nezha: { n: 'Nezha', t: 'Princ ohnivých kol', col: '#ff6a5a', hp: 900, r: 12, dmg: 14, spd: 84 },
  drak: { n: 'Ao Guang', t: 'Dračí král', col: '#72c9a0', hp: 1300, r: 17, dmg: 15, spd: 90 },
};
// k chování, c cena, hp, dmg, s rychlost, r poloměr
const FOES = {
  mumie: { n: 'Mumie', k: 'melee', c: 8, hp: 42, dmg: 11, s: 54, r: 7, col: '#e4d3b4' },
  skarab: { n: 'Skarab', k: 'swarm', c: 4, hp: 16, dmg: 6, s: 105, r: 6, col: '#58a2f0' },
  stir: { n: 'Štír', k: 'shoot', c: 12, hp: 44, dmg: 11, s: 48, r: 8, col: '#bd4a24', b: 'jed', sp: 105 },
  dzin: { n: 'Džin', k: 'fly', c: 14, hp: 38, dmg: 11, s: 62, r: 8, col: '#5fd6b8', b: 'orb', sp: 78, fan: 3 },
  strazce: { n: 'Kamenná sfinga', k: 'heavy', c: 36, hp: 230, dmg: 24, s: 37, r: 14, col: '#edc67e' },
  draugr: { n: 'Draugr', k: 'melee', c: 9, hp: 50, dmg: 12, s: 57, r: 7, col: '#5594a8' },
  vlk: { n: 'Mrazivý vlk', k: 'lunge', c: 9, hp: 30, dmg: 11, s: 94, r: 7, col: '#e4f0f6' },
  vila: { n: 'Ledová víla', k: 'fly', c: 13, hp: 32, dmg: 10, s: 71, r: 7, col: '#7fc6ee', b: 'led', sp: 92, fan: 1, burst: 3 },
  runar: { n: 'Runář', k: 'shoot', c: 13, hp: 38, dmg: 13, s: 43, r: 7, col: '#2f70cf', b: 'runa', sp: 70, ring: 7 },
  trol: { n: 'Trol', k: 'heavy', c: 36, hp: 250, dmg: 26, s: 40, r: 15, col: '#8d89a2' },
  opice: { n: 'Opičí voják', k: 'lunge', c: 9, hp: 32, dmg: 10, s: 85, r: 7, col: '#cf9145' },
  papir: { n: 'Papírový démon', k: 'swarm', c: 5, hp: 17, dmg: 7, s: 99, r: 6, col: '#f6ecd2', air: 1 },
  hlina: { n: 'Hliněný voják', k: 'melee', c: 10, hp: 56, dmg: 11, s: 48, r: 7, col: '#d17f4d', rch: 9 },
  lampion: { n: 'Prokletý lampion', k: 'fly', c: 14, hp: 36, dmg: 11, s: 57, r: 8, col: '#ee5a4a', b: 'ohen', sp: 62, ring: 8 },
  lev: { n: 'Lví strážce', k: 'heavy', c: 38, hp: 240, dmg: 24, s: 45, r: 14, col: '#72c9a0', roar: 1 },
};
const BIOMES = {
  poust: { n: 'Poušť', gods: ['anubis', 'ra', 'set'], foes: ['skarab', 'mumie', 'stir', 'dzin', 'strazce'], props: ['palma', 'obelisk', 'sloup', 'dzban', 'skala', 'sloup'], sc: 0 },
  fjord: { n: 'Zamrzlý fjord', gods: ['thor', 'loki', 'odin'], foes: ['vlk', 'draugr', 'runar', 'vila', 'trol'], props: ['smrk', 'smrk', 'runa', 'krystal', 'skalaS', 'smrk'], sc: 1 },
  hory: { n: 'Nebeské hory', gods: ['wukong', 'nezha', 'drak'], foes: ['papir', 'opice', 'hlina', 'lampion', 'lev'], props: ['bambusy', 'bambusy', 'lucerna', 'borovice', 'skala', 'brana'], sc: 2 },
};
const PROPR = { ohen: 4, vlajka: 4, palma: 4, obelisk: 7, sloup: 7, dzban: 5, skala: 9, smrk: 6, runa: 6, krystal: 7, skalaS: 9, bambusy: 6, lucerna: 6, borovice: 6, brana: 0, sarko: 11, oltar: 15 };
const OBJ = {
  chest0: { n: 'Bedna', cost: 28, d: 'Obyčejný item, občas lepší.' },
  chest1: { n: 'Nefritová bedna', cost: 70, d: 'Vzácný nebo legendární item.' },
  chest2: { n: 'Zlatá bedna', cost: 240, d: 'Legendární item.' },
  chest3: { n: 'Strážená bedna', d: 'Vyčisti tábor a je zadarmo.' },
  nahoda: { n: 'Svatyně náhody', cost: 20, d: 'Zaplať a doufej. Vyhrát můžeš dvakrát.' },
  krev: { n: 'Krvavý oltář', d: 'Vezme polovinu života a dá zlato.' },
  totem: { n: 'Totem boje', d: 'Přivolá hordu. Kdo přežije, dostane item.' },
  kotel: { n: 'Kotel', d: 'Vymění náhodný item stejné vzácnosti za tenhle.' },
  oltar: { n: 'Oltář', d: 'Vyzvi boha.' },
  portal: { n: 'Portál', d: 'Další mapa.' },
  trun: { n: 'Prázdný trůn', d: 'Sedni si a vyhraj.' },
};
const MODES = [
  { n: 'Smrtelník', d: 'Na poznání hry. Obtížnost roste pomalu.', k: .6, hp: .8 },
  { n: 'Hrdina', d: 'Takhle je to myšlené. Tlačí tě čas.', k: 1, hp: 1 },
  { n: 'Bohobijec', d: 'Nepřátelé rostou o polovinu rychleji a bolí víc.', k: 1.6, hp: 1.1 },
];
// názvy obtížnosti podle času
const THREAT = [[1, 'Klid', '#73cc4e'], [1.5, 'Neklid', '#c0f79a'], [2.2, 'Hněv', '#ffcb3f'], [3.2, 'Zuřivost', '#ff9a2f'], [4.6, 'Zkáza', '#ff6a3a'], [6.5, 'Soumrak', '#ee5a4a'], [9, 'Ragnarök', '#e04c8e'], [13, 'Konec světa', '#c566dc'], [20, 'HAHAHAHA', '#ff4bff']];
