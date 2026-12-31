// AŽ NA DNO – data hry. Texty jsou [česky, anglicky].
const COLS = 11, TL = 16;
// světy: s = od kolika metrů, tnt/bou/kry/lav/ore/hard = jak časté jsou zvláštní kostky, cav = jeskyně
const WORLDS = [
  { s: 0, n: ['Louka', 'The Meadow'], boss: ['Krtčí král', 'Mole King'], ore: .06, hard: .10, tnt: .008, bou: 0, kry: 0, lav: 0, cav: .10 },
  { s: 50, n: ['Houbová jeskyně', 'Mushroom Cave'], boss: ['Kamenný golem', 'Stone Golem'], ore: .06, hard: .14, tnt: .010, bou: .022, kry: 0, lav: 0, cav: .24 },
  { s: 120, n: ['Ztracené město', 'Lost City'], boss: ['Zlatá maska', 'Golden Mask'], ore: .11, hard: .16, tnt: .022, bou: .006, kry: 0, lav: 0, cav: .18 },
  { s: 200, n: ['Krystalová síň', 'Crystal Hall'], boss: ['Krystalový pavouk', 'Crystal Spider'], ore: .05, hard: .12, tnt: .008, bou: .012, kry: .17, lav: 0, cav: .16 },
  { s: 300, n: ['Magma', 'Magma'], boss: ['Lávový drak', 'Lava Dragon'], ore: .06, hard: .20, tnt: .010, bou: 0, kry: 0, lav: .12, cav: .18 },
  { s: 400, n: ['Strojovna planety', 'Planet Engine'], boss: ['Srdce planety', 'Heart of the Planet'], ore: .07, hard: .20, tnt: .030, bou: .030, kry: 0, lav: 0, cav: .14 },
  { s: 500, n: ['Nebe pod zemí', 'Sky Below'], boss: ['Bouřkový král', 'Storm King'], ore: .07, hard: .06, tnt: .006, bou: .040, kry: 0, lav: 0, cav: .32 },
  { s: 640, n: ['Zamrzlé moře', 'Frozen Sea'], boss: ['Ledová velryba', 'Ice Whale'], ore: .06, hard: .18, tnt: .010, bou: .010, kry: .10, lav: 0, cav: .16 },
  { s: 800, n: ['Cukrárna', 'Candy Land'], boss: ['Dortová královna', 'Cake Queen'], ore: .10, hard: .10, tnt: .016, bou: .040, kry: .05, lav: .03, cav: .16 },
  { s: 1000, n: ['Kybersvět', 'Cyberworld'], boss: ['Virus', 'The Virus'], ore: .08, hard: .18, tnt: .020, bou: .020, kry: .12, lav: 0, cav: .18 },
  { s: 1200, n: ['Prázdnota', 'The Void'], boss: ['Oko prázdnoty', 'Void Eye'], ore: .09, hard: .22, tnt: .016, bou: .016, kry: .06, lav: .06, cav: .26 },
];
const WN = WORLDS.length, WLEN = 200, WEND = 1400, BH = 4; // po Prázdnotě se světy opakují, každý má 200 m; strážce zabírá poslední 4 metry světa
const wStart = i => i < WN ? WORLDS[i].s : WEND + (i - WN) * WLEN, wEnd = i => wStart(i + 1);
function worldAt(r) { if (r >= WEND) return WN + Math.floor((r - WEND) / WLEN); let i = WN - 1; while (i > 0 && r < WORLDS[i].s) i--; return i }
const ROM = ['', ' II', ' III', ' IV', ' V', ' VI', ' VII', ' VIII', ' IX', ' X'];
const wName = i => T(WORLDS[i % WN].n) + (i >= WN ? ROM[Math.floor(i / WN)] || ' ' + (1 + Math.floor(i / WN)) : ''), bName = i => T(WORLDS[i % WN].boss);

// vylepšení za mince, platí do dalšího pádu
const UPS = [
  { id: 'pow', n: ['Síla', 'Power'], c: 10, g: 1.25, d: ['Každých 10 úrovní navíc zdvojnásobí poškození.', 'Every 10 levels also double the damage.'] },
  { id: 'spd', n: ['Rychlost', 'Speed'], c: 25, g: 1.9, max: 30, d: ['Kulička skáče rychleji.', 'The ball bounces faster.'] },
  { id: 'val', n: ['Hodnota', 'Value'], c: 40, g: 1.7, d: ['Kostky dají víc mincí. Každých 10 úrovní dvakrát tolik.', 'Blocks give more coins. Every 10 levels double it.'] },
  { id: 'crt', n: ['Kritik', 'Crit'], c: 120, g: 2.4, max: 25, d: ['Šance na zásah za trojnásobek.', 'Chance for a hit worth three times more.'] },
  { id: 'bal', n: ['Kuličky', 'Balls'], c: 1500, g: 1500, max: 5, d: ['Další malá kulička. Dává 35 % poškození.', 'One more small ball. Deals 35% damage.'] },
  { id: 'das', n: ['Výpad', 'Dash'], c: 80, g: 2.2, max: 25, d: ['Ťukni na kostku a kulička do ní vletí.', 'Tap a block and the ball darts into it.'] },
];
const UPI = Object.fromEntries(UPS.map(u => [u.id, u]));

// předměty z truhel; hromadí se bez stropu. r: 0 běžný, 1 vzácný, 2 legendární; e(n) = co dělá při n kusech
const P1 = (v, d = 0) => pctN(v, d);
const ITEMS = {
  tez: { r: 0, ic: 'tez', n: ['Těžítko', 'Paperweight'], e: n => [`Poškození +${P1(.2 * n)}.`, `Damage +${P1(.2 * n)}.`] },
  pru: { r: 0, ic: 'pruzina', n: ['Pružina', 'Spring'], e: n => [`Kulička skáče o ${P1(hyper(.07, n))} rychleji.`, `The ball bounces ${P1(hyper(.07, n))} faster.`] },
  lup: { r: 0, ic: 'lupa', n: ['Lupa', 'Magnifier'], e: n => [`Šance na kritik +${P1(.07 * n)}. Nad 100 % padají dvojité kritiky.`, `Crit chance +${P1(.07 * n)}. Above 100% you get double crits.`] },
  pra: { r: 0, ic: 'prase', n: ['Prasátko', 'Piggy Bank'], e: n => [`Mincí +${P1(.18 * n)}.`, `Coins +${P1(.18 * n)}.`] },
  roz: { r: 0, ic: 'petarda', n: ['Rozbuška', 'Detonator'], e: n => [`12 % rozbitých kostek vybuchne za ${P1(.6 * n)} poškození.`, `12% of broken blocks explode for ${P1(.6 * n)} damage.`] },
  str: { r: 0, ic: 'strep', n: ['Střepiny', 'Shrapnel'], e: n => [`Z rozbité kostky odletí ${n}× střep za 25 % poškození.`, `A broken block throws ${n}× shard for 25% damage.`] },
  spu: { r: 0, ic: 'hopik', n: ['Hopík', 'Super Ball'], e: n => [`Každý pátý skok dá ${n + 2}× poškození.`, `Every fifth bounce deals ${n + 2}× damage.`] },
  krt: { r: 0, ic: 'krtek', n: ['Kapesní krtek', 'Pocket Mole'], e: n => [`Každé 2 s vykope kostku za ${P1(1 + n)} poškození.`, `Digs a block every 2 s for ${P1(1 + n)} damage.`] },
  min: { r: 0, ic: 'mince', n: ['Mince pro štěstí', 'Lucky Coin'], e: n => [`${P1(hyper(.03, n), 1)} kostek dá desetkrát víc mincí.`, `${P1(hyper(.03, n), 1)} of blocks give ten times more coins.`] },
  zap: { r: 0, ic: 'olej', n: ['Zápalka', 'Match'], e: n => [`Pětina zásahů zapálí kostku: ${P1(.5 * n)} poškození za 3 s. Oheň přeskočí dál.`, `A fifth of hits ignite the block: ${P1(.5 * n)} damage over 3 s. The fire spreads.`] },
  ble: { r: 1, ic: 'boure', n: ['Blesk v lahvi', 'Bottled Lightning'], e: n => [`15 % zásahů vyšle blesk do ${2 + n} kostek za 80 % poškození.`, `15% of hits send lightning into ${2 + n} blocks for 80% damage.`] },
  hro: { r: 1, ic: 'vrtak', n: ['Vrtací hrot', 'Drill Tip'], e: n => [`Když kostku rozbiješ, ${P1(1 - 1 / (1 + .18 * n))} její výdrže tě nestojí sílu a prorazíš hlouběji.`, `Breaking a block refunds ${P1(1 - 1 / (1 + .18 * n))} of its toughness, so you punch deeper.`] },
  dvo: { r: 1, ic: 'dvojnik', n: ['Dvojče', 'Twin'], e: n => [`Malých kuliček navíc: ${n}.`, `Extra small balls: ${n}.`] },
  ctl: { r: 1, ic: 'ctyrlist', n: ['Čtyřlístek', 'Clover'], e: n => [`V truhlách je o ${P1(.35 * n)} víc vzácných a legendárních věcí.`, `Chests hold ${P1(.35 * n)} more rare and legendary items.`] },
  led: { r: 1, ic: 'led', n: ['Ledový dech', 'Frost Breath'], e: n => [`Každých 7 s zmrazí okolí. Zmrzlé kostky i strážci dostanou o ${P1(.6 * n)} víc.`, `Freezes the area every 7 s. Frozen blocks and guardians take ${P1(.6 * n)} more damage.`] },
  kla: { r: 1, ic: 'kladivo', n: ['Kovářské kladivo', 'Forge Hammer'], e: n => [`Dopad zasáhne i kostky vedle za ${P1(.4 * n)} poškození.`, `Landing also hits the blocks beside it for ${P1(.4 * n)} damage.`] },
  dom: { r: 1, ic: 'domino', n: ['Domino', 'Domino'], e: n => [`Rozbitá kostka praští do té pod sebou za ${P1(.6 * n)} poškození.`, `A broken block slams the one below for ${P1(.6 * n)} damage.`] },
  coc: { r: 1, ic: 'cocka', n: ['Krystalová čočka', 'Crystal Lens'], e: n => [`Kritik dá o ${P1(.7 * n)} víc.`, `Crits deal ${P1(.7 * n)} more.`] },
  met: { r: 1, ic: 'meteor', n: ['Kapesní meteorit', 'Pocket Meteor'], e: n => [`Každých 8 s spadne za ${P1(4 + 5 * n)} poškození.`, `Falls every 8 s for ${P1(4 + 5 * n)} damage.`] },
  dir: { r: 2, ic: 'dira', n: ['Černá díra', 'Black Hole'], e: n => [`Každých 14 s pohltí okolí: ${P1(12 * n)} poškození všemu poblízku.`, `Every 14 s it swallows everything nearby: ${P1(12 * n)} damage.`] },
  zrc: { r: 2, ic: 'zrcadlo', n: ['Zrcadlo', 'Mirror'], e: n => [`Ostatní předměty se spustí ${n + 1}×.`, `Your other items trigger ${n + 1}×.`] },
  srd: { r: 2, ic: 'srdce', n: ['Srdce planety', 'Planet Heart'], e: n => [`Všechno poškození ×${num(1.6 ** n, 2)}.`, `All damage ×${num(1.6 ** n, 2)}.`] },
  zla: { r: 2, ic: 'midas', n: ['Zlatý dotek', 'Golden Touch'], e: n => [`Všechny mince ×${num(1.7 ** n, 2)}.`, `All coins ×${num(1.7 ** n, 2)}.`] },
  hod: { r: 2, ic: 'hodiny', n: ['Přesýpací hodiny', 'Hourglass'], e: n => [`Vše, co má odpočet, běží o ${P1(.4 * n)} rychleji.`, `Everything on a timer runs ${P1(.4 * n)} faster.`] },
  kor: { r: 2, ic: 'koruna', n: ['Koruna pandího krále', "Panda King's Crown"], e: n => [`Poškození +${P1(.04 * n)} za každý předmět, který máš.`, `Damage +${P1(.04 * n)} for every item you own.`] },
};
const IK = Object.keys(ITEMS), RARN = [['běžný', 'common'], ['vzácný', 'rare'], ['legendární', 'legendary']];
const hyper = (a, n) => 1 - 1 / (1 + a * n); // blíží se ke 100 %, ale nikdy je nedosáhne

// strom za jiskry, platí navždy
const AFKX = [1, 2, 4, 8];
const PERKS = [
  { id: 'dmg', ic: 'srdce', max: 99, c: l => Math.ceil(3 * 1.75 ** l), n: ['Žhavé jádro', 'Hot Core'], d: l => [`Poškození ×${num(1.6 ** l)}.`, `Damage ×${num(1.6 ** l)}.`] },
  { id: 'coin', ic: 'mince', max: 99, c: l => Math.ceil(3 * 1.75 ** l), n: ['Zlatá žíla', 'Gold Vein'], d: l => [`Mince ×${num(1.6 ** l)}.`, `Coins ×${num(1.6 ** l)}.`] },
  { id: 'spd', ic: 'pruzina', max: 10, c: l => Math.ceil(4 * 2 ** l), n: ['Lehké nohy', 'Light Feet'], d: l => [`Kulička skáče o ${5 * l} % rychleji.`, `The ball bounces ${5 * l}% faster.`] },
  { id: 'lift', ic: 'vytah', max: 20, c: l => Math.ceil(5 * 1.9 ** l), n: ['Výtah', 'Elevator'], d: l => [`Začneš v hloubce ${liftM(l)} m, s truhlami i mincemi z cesty. Strážce cestou výtah objede.`, `You start ${liftM(l)} m deep with the chests and coins from the way. The elevator goes around the guardians.`] },
  { id: 'pick', ic: 'zrcadlo', max: 2, c: l => [12, 400][l], n: ['Velký výběr', 'Big Choice'], d: l => [`Z truhly vybíráš z ${3 + l} předmětů.`, `Chests let you choose from ${3 + l} items.`] },
  { id: 'luck', ic: 'ctyrlist', max: 12, c: l => Math.ceil(6 * 2.1 ** l), n: ['Šťastná ruka', 'Lucky Hand'], d: l => [`V truhlách je o ${25 * l} % víc vzácných věcí.`, `Chests hold ${25 * l}% more rare items.`] },
  { id: 'fire', ic: 'olej', max: 8, c: l => Math.ceil(5 * 2.2 ** l), n: ['Přetopeno', 'Overheat'], d: l => [`Žár trvá o ${2 * l} s déle.`, `Heat lasts ${2 * l} s longer.`] },
  { id: 'ball', ic: 'dvojnik', max: 4, c: l => [10, 90, 900, 9000][l], n: ['Parťák', 'Buddy'], d: l => [`Každý pád začneš s ${l} malými kuličkami.`, `Every fall starts with ${l} small balls.`] },
  { id: 'auto', ic: 'krtek', max: 3, c: l => [6, 30, 150][l], n: ['Pomocník', 'Helper'], d: l => [['Nic.', 'Sám kupuje Sílu.', 'Sám kupuje všechna vylepšení.', 'Kupuje vylepšení, pouští Žár a otevírá truhly, když jich máš přes pět.'][l], ['Nothing.', 'Buys Power by itself.', 'Buys all upgrades by itself.', 'Buys upgrades, starts Heat and opens chests when you have more than five.'][l]] },
  { id: 'boss', ic: 'koruna', max: 15, c: l => Math.ceil(5 * 2 ** l), n: ['Lovec strážců', 'Guardian Hunter'], d: l => [`Strážcům dáváš ×${num(1 + .4 * l, 1)}.`, `You deal ×${num(1 + .4 * l, 1)} to guardians.`] },
  { id: 'item', ic: 'truhla', max: 10, c: l => Math.ceil(8 * 2.2 ** l), n: ['Dědictví', 'Heirloom'], d: l => [`Každý pád začneš s ${l} truhlami navíc.`, `Every fall starts with ${l} extra chests.`] },
  { id: 'off', ic: 'hodiny', max: 3, c: l => [4, 20, 120][l], n: ['Noční směna', 'Night Shift'], d: l => [`Když nehraješ, kope se na 90 % prvních ${3 * AFKX[l]} h a přestane až po ${12 * AFKX[l]} h.`, `While you are away, digging holds 90% for ${3 * AFKX[l]} h and stops only after ${12 * AFKX[l]} h.`] },
];
const liftM = l => 25 * l;
