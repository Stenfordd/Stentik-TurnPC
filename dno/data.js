// AŽ NA DNO – data hry. Texty jsou [česky, anglicky].
const COLS = 11, TL = 16;
// světy: s = od kolika metrů, h = barva, ostatní = jak časté jsou zvláštní kostky, cav = dutiny
const WORLDS = [
  { s: 0, h: '#4fe08a', n: ['Louka', 'The Meadow'], boss: ['Kořen', 'The Root'], ore: .05, hard: .06, tnt: 0, bou: 0, kry: 0, cav: .05 },
  { s: 60, h: '#4aa8ff', n: ['Jeskyně', 'The Cave'], boss: ['Ozvěna', 'The Echo'], ore: .05, hard: .10, tnt: .008, bou: .012, kry: 0, cav: .20 },
  { s: 160, h: '#ffc24a', n: ['Ztracené město', 'Lost City'], boss: ['Faraon', 'The Pharaoh'], ore: .09, hard: .13, tnt: .014, bou: 0, kry: 0, cav: .14 },
  { s: 300, h: '#a87bff', n: ['Krystaly', 'Crystals'], boss: ['Prizma', 'The Prism'], ore: .05, hard: .10, tnt: .006, bou: .010, kry: .17, cav: .14 },
  { s: 480, h: '#ff5f45', n: ['Magma', 'Magma'], boss: ['Žár', 'The Ember'], ore: .06, hard: .18, tnt: .030, bou: 0, kry: 0, cav: .16 },
  { s: 700, h: '#8fb4c8', n: ['Strojovna', 'Engine Room'], boss: ['Stroj', 'The Machine'], ore: .06, hard: .22, tnt: .016, bou: .024, kry: 0, cav: .12 },
  { s: 950, h: '#5fdcff', n: ['Nebe pod zemí', 'Sky Below'], boss: ['Bouře', 'The Storm'], ore: .07, hard: .05, tnt: .006, bou: .030, kry: 0, cav: .30 },
  { s: 1250, h: '#2f7dff', n: ['Zamrzlé moře', 'Frozen Sea'], boss: ['Hlubina', 'The Deep'], ore: .06, hard: .16, tnt: .010, bou: 0, kry: .12, cav: .14 },
  { s: 1600, h: '#ff6fb5', n: ['Cukrárna', 'Candy Land'], boss: ['Sladký sen', 'Sweet Dream'], ore: .09, hard: .10, tnt: .014, bou: .030, kry: .06, cav: .14 },
  { s: 2000, h: '#29f0d0', n: ['Kybersvět', 'Cyberworld'], boss: ['Virus', 'The Virus'], ore: .07, hard: .18, tnt: .018, bou: .014, kry: .12, cav: .16 },
  { s: 2450, h: '#e6e0ff', n: ['Prázdnota', 'The Void'], boss: ['Nic', 'Nothing'], ore: .08, hard: .20, tnt: .014, bou: .014, kry: .08, cav: .24 },
];
const WN = WORLDS.length, WLEN = 500, WEND = 2950, BH = 3;
const wStart = i => i < WN ? WORLDS[i].s : WEND + (i - WN) * WLEN, wEnd = i => wStart(i + 1);
function worldAt(r) { if (r >= WEND) return WN + Math.floor((r - WEND) / WLEN); let i = WN - 1; while (i > 0 && r < WORLDS[i].s) i--; return i }
const ROM = ['', ' II', ' III', ' IV', ' V', ' VI', ' VII', ' VIII', ' IX', ' X'];
const wName = i => T(WORLDS[i % WN].n) + (i >= WN ? ROM[Math.floor(i / WN)] || ' ' + (1 + Math.floor(i / WN)) : ''), bName = i => T(WORLDS[i % WN].boss);

// vylepšení za mince, do dalšího pádu; d = od jaké (rekordní) hloubky se ukážou
const UPS = [
  { id: 'pow', at: 0, n: ['Síla', 'Power'], c: 10, g: 1.18, d: ['Každých 10 úrovní navíc zdvojnásobí poškození.', 'Every 10 levels also double the damage.'] },
  { id: 'spd', at: 0, n: ['Rychlost', 'Speed'], c: 30, g: 1.8, d: ['Kulička skáče rychleji.', 'The ball bounces faster.'] },
  { id: 'val', at: 12, n: ['Hodnota', 'Value'], c: 60, g: 1.6, d: ['Kostky dají víc mincí. Každých 10 úrovní dvakrát tolik.', 'Blocks give more coins. Every 10 levels double it.'] },
  { id: 'das', at: 25, n: ['Výpad', 'Dash'], c: 150, g: 2, d: ['Ťukni do šachty a kulička tam vletí. Každých 10 úrovní dvojnásobná rána.', 'Tap the shaft and the ball darts there. Every 10 levels double the hit.'] },
  { id: 'crt', at: 40, n: ['Kritik', 'Crit'], c: 300, g: 2.2, d: ['Šance na zásah za trojnásobek.', 'Chance for a hit worth three times more.'] },
  { id: 'bal', at: 60, n: ['Kuličky', 'Balls'], c: 4000, g: 600, d: ['Další parťák. Umí všechny tvoje itemy, ale za třetinu, dokud je nevycvičíš.', 'One more buddy. It uses all your items at a third of the power until you train them.'] },
  { id: 'dbl', at: 90, n: ['Dvojskok', 'Double Jump'], c: 2e4, g: 2, d: ['Šance, že kulička po zásahu hned spadne znovu. Nad 100 % i víckrát po sobě.', 'Chance that the ball drops again right after a hit. Above 100% several times in a row.'] },
  { id: 'cdm', at: 120, n: ['Síla kritiku', 'Crit Damage'], c: 5e4, g: 2, d: ['Kritik dá o čtvrtinu základu víc. Každých 10 úrovní navíc 1,5×.', 'Crits deal another quarter of the base more. Every 10 levels another 1.5×.'] },
  { id: 'tra', at: 160, n: ['Výcvik', 'Training'], c: 1e6, g: 2.2, d: ['Parťáci dávají o 3 % víc z tvé síly, klidně i přes 100 %. Každých 10 úrovní navíc 1,5×.', 'Buddies deal 3% more of your power, even past 100%. Every 10 levels another 1.5×.'] },
  { id: 'chg', at: 230, n: ['Nabíječka', 'Charger'], c: 1e7, g: 2, d: ['Itemy s odpočtem se spouštějí o 5 % rychleji. Každých 10 úrovní navíc 1,5×.', 'Items on a timer trigger 5% faster. Every 10 levels another 1.5×.'] },
];
const UPI = Object.fromEntries(UPS.map(u => [u.id, u]));

// ITEMY. Hromadí se bez stropu; každý kus přidá čtvrtinu síly, na 5, 10 a 25 kusech se změní chování.
// w = od kterého světa padá, d(p) = základní popis se skutečným číslem, m = co přinese 5 / 10 / 25 kusů
const ITEMS = {
  ble: { w: 0, c: '#ffe45c', n: ['Blesk', 'Lightning'], d: p => [`12 % zásahů vyšle blesk za ${pc(.8 * p)} poškození.`, `12% of hits send a bolt for ${pc(.8 * p)} damage.`], m: [['Rozvětví se do tří kostek.', 'Forks into three blocks.'], ['Nechá kostky pod proudem.', 'Leaves blocks electrified.'], ['Každých 10 s bouře přes celou šachtu.', 'A storm across the whole shaft every 10 s.']] },
  bum: { w: 0, c: '#ff9a4a', n: ['Bumerang', 'Boomerang'], d: p => [`Každých 6 s proletí šachtou tam a zpátky za ${pc(.7 * p)}.`, `Flies across the shaft and back every 6 s for ${pc(.7 * p)}.`], m: [['Letí dva.', 'Throws two.'], ['Každý proletí dvakrát.', 'Each one flies twice.'], ['Je obrovský a bere dvě řady.', 'Huge, cuts through two rows.']] },
  baz: { w: 0, c: '#9be84a', n: ['Bažina', 'Swamp'], d: p => [`Každých 8 s kaluž, která 4 s rozleptává za ${pc(.5 * p)} za sekundu.`, `A pool every 8 s that corrodes for ${pc(.5 * p)} per second.`], m: [['Je o polovinu větší.', 'Half again as large.'], ['Kostky v ní dostanou o 40 % víc ode všeho.', 'Blocks inside take 40% more from everything.'], ['Rozlévá se, když v ní něco praskne.', 'Spreads when something breaks inside.']] },
  min: { w: 0, c: '#ff5f6d', n: ['Miny', 'Mines'], d: p => [`Každé 4 s zakope minu za ${pc(.9 * p)}.`, `Buries a mine every 4 s for ${pc(.9 * p)}.`], m: [['Zakope tři najednou.', 'Buries three at once.'], ['Výbuch je větší.', 'Bigger explosion.'], ['Každá mina odpálí další tři.', 'Each mine sets off three more.']] },
  roz: { w: 0, c: '#ff7a3a', n: ['Rozbuška', 'Detonator'], d: p => [`8 % rozbitých kostek vybuchne za ${pc(.6 * p)}.`, `8% of broken blocks explode for ${pc(.6 * p)}.`], m: [['Vybuchne 14 % kostek.', '14% of blocks explode.'], ['Větší dosah.', 'Larger radius.'], ['Výbuchy se řetězí.', 'Explosions chain.']] },
  pru: { w: 0, c: '#7dffb0', n: ['Pružina', 'Spring'], d: p => [`Kulička skáče o ${pc(hyper(.05, p))} rychleji.`, `The ball bounces ${pc(hyper(.05, p))} faster.`], m: [['Každý pátý skok dá dvojnásobek.', 'Every fifth bounce hits twice as hard.'], ['Výpad je připravený o třetinu dřív.', 'Dash recharges a third faster.'], ['Každý pátý skok dá pětinásobek.', 'Every fifth bounce hits five times as hard.']] },
  tez: { w: 0, c: '#b8c4d8', n: ['Těžítko', 'Paperweight'], d: p => [`Poškození +${pc(.1 * p)}.`, `Damage +${pc(.1 * p)}.`], m: [['Dopad zasáhne i kostky vedle za čtvrtinu.', 'Landing also hits neighbours for a quarter.'], ['Poškození ještě ×1,5.', 'Another ×1.5 damage.'], ['Poškození ještě ×2.', 'Another ×2 damage.']] },
  pra: { w: 0, c: '#ffcf5a', n: ['Prasátko', 'Piggy Bank'], d: p => [`Mincí +${pc(.1 * p)}.`, `Coins +${pc(.1 * p)}.`], m: [['Každá desátá kostka dá desetkrát víc.', 'Every tenth block gives ten times more.'], ['Mince ještě ×1,5.', 'Another ×1.5 coins.'], ['Mince ještě ×2.', 'Another ×2 coins.']] },
  pil: { w: 1, c: '#d0e4ff', n: ['Pila', 'Saw'], d: p => [`Krouží kolem kuličky a řeže za ${pc(.8 * p)} za sekundu.`, `Circles the ball and cuts for ${pc(.8 * p)} per second.`], m: [['Krouží dvě.', 'Two saws.'], ['Větší kruh.', 'A wider circle.'], ['Krouží čtyři.', 'Four saws.']] },
  ohn: { w: 1, c: '#ff8a2a', n: ['Oheň', 'Fire'], d: p => [`15 % zásahů zapálí kostku: ${pc(.8 * p)} za 3 s.`, `15% of hits ignite a block: ${pc(.8 * p)} over 3 s.`], m: [['Přeskočí na další, když kostka shoří.', 'Jumps on when a block burns up.'], ['Zapálí 30 % zásahů.', '30% of hits ignite.'], ['Hoří dvakrát rychleji.', 'Burns twice as fast.']] },
  lup: { w: 2, c: '#8fe0ff', n: ['Lupa', 'Magnifier'], d: p => [`Šance na kritik +${pc(.04 * p)}. Nad 100 % padají dvojité.`, `Crit chance +${pc(.04 * p)}. Above 100% you get double crits.`], m: [['Kritiky dají o polovinu víc.', 'Crits deal half again as much.'], ['Kritik vyhodí mince navíc.', 'Crits throw extra coins.'], ['Kritiky dají dvojnásobek.', 'Crits deal double.']] },
  las: { w: 2, c: '#ff4f7a', n: ['Laser', 'Laser'], d: p => [`Každých 7 s propálí 6 kostek pod sebou za ${pc(.6 * p)}.`, `Burns through 6 blocks below every 7 s for ${pc(.6 * p)}.`], m: [['Dosáhne na 12 kostek.', 'Reaches 12 blocks.'], ['Pálí i do stran.', 'Fires sideways too.'], ['Je třikrát širší.', 'Three times as wide.']] },
  led: { w: 3, c: '#9ff0ff', n: ['Mráz', 'Frost'], d: p => [`Každých 9 s zmrazí okolí na 4 s. Zmrzlé dostane o ${pc(.3 * p)} víc.`, `Freezes the area for 4 s every 9 s. Frozen blocks take ${pc(.3 * p)} more.`], m: [['Dosáhne o polovinu dál.', 'Reaches half again as far.'], ['Mrzne o 4 s déle.', 'Lasts 4 s longer.'], ['Zmrzlá kostka se roztříští do okolí.', 'Frozen blocks shatter into others.']] },
  duc: { w: 3, c: '#c9b0ff', n: ['Duch', 'Ghost'], d: p => [`Prochází kostkami a bere jim ${pc(.9 * p)} za sekundu.`, `Drifts through blocks and drains ${pc(.9 * p)} per second.`], m: [['Jsou dva.', 'Two ghosts.'], ['Jsou tři.', 'Three ghosts.'], ['Je jich pět.', 'Five ghosts.']] },
  zon: { w: 4, c: '#ffd84a', n: ['Zlatá zóna', 'Golden Zone'], d: p => [`Každých 12 s zóna na 5 s. Co v ní rozbiješ, dá ${num(1.5 + .5 * p, 1)}× mincí.`, `A zone for 5 s every 12 s. Blocks broken inside give ${num(1.5 + .5 * p, 1)}× coins.`], m: [['Je větší.', 'Larger zone.'], ['Sem tam v ní zezlátne kostka.', 'Blocks inside may turn to gold.'], ['Kulička ji nosí pořád s sebou.', 'The ball carries it all the time.']] },
  dom: { w: 4, c: '#f0f0f0', n: ['Domino', 'Domino'], d: p => [`Rozbitá kostka praští do té pod ní za ${pc(.3 * p)}.`, `A broken block slams the one below for ${pc(.3 * p)}.`], m: [['Praští i do kostek vedle.', 'Also hits the sides.'], ['Síla se cestou neztrácí.', 'Keeps its strength along the way.'], ['Spustí se dvakrát.', 'Triggers twice.']] },
  dro: { w: 5, c: '#5affc8', n: ['Dron', 'Drone'], d: p => [`Střílí na nejbližší kostku za ${pc(.4 * p)} každou sekundu.`, `Shoots the nearest block for ${pc(.4 * p)} every second.`], m: [['Jsou dva.', 'Two drones.'], ['Střely prorazí tři kostky.', 'Shots pierce three blocks.'], ['Jsou čtyři.', 'Four drones.']] },
  met: { w: 5, c: '#ffa040', n: ['Meteorit', 'Meteor'], d: p => [`Každých 10 s spadne za ${pc(2.5 * p)}.`, `Falls every 10 s for ${pc(2.5 * p)}.`], m: [['Spadnou dva.', 'Two at a time.'], ['Zapálí všechno kolem.', 'Ignites everything around.'], ['Spadne jich pět.', 'Five at a time.']] },
  gra: { w: 6, c: '#b070ff', n: ['Černá díra', 'Black Hole'], d: p => [`Každých 15 s vtáhne okolí: ${pc(2.4 * p)} během 2 s.`, `Pulls in everything nearby every 15 s: ${pc(2.4 * p)} over 2 s.`], m: [['Dosáhne dál.', 'Reaches further.'], ['Mince z ní jsou dvojnásobné.', 'Coins from it are doubled.'], ['Nakonec se zhroutí za desetinásobek.', 'Collapses at the end for ten times as much.']] },
  ech: { w: 6, c: '#80c0ff', n: ['Ozvěna', 'Echo'], d: p => [`Každý zásah se po chvíli zopakuje za ${pc(.2 * p)}.`, `Every hit repeats after a moment for ${pc(.2 * p)}.`], m: [['Zopakuje se dvakrát.', 'Repeats twice.'], ['Zasáhne i kostky vedle.', 'Also hits neighbours.'], ['Zopakuje se čtyřikrát.', 'Repeats four times.']] },
  kos: { w: 7, c: '#ff8adf', n: ['Hrací kostka', 'Dice'], d: p => [`Každých 10 s hodí, čím se na 5 s násobí poškození: 1× až ${num(2 + .5 * p, 1)}×.`, `Rolls a damage multiplier for 5 s every 10 s: 1× to ${num(2 + .5 * p, 1)}×.`], m: [['Hází dvakrát a bere lepší.', 'Rolls twice, keeps the better.'], ['Násobí i mince.', 'Multiplies coins too.'], ['Hod vydrží až do dalšího.', 'The roll lasts until the next.']] },
  hod: { w: 7, c: '#ffe0a0', n: ['Hodiny', 'Clock'], d: p => [`Vše, co má odpočet, běží o ${pc(.06 * p)} rychleji.`, `Everything on a timer runs ${pc(.06 * p)} faster.`], m: [['Truhly chodí o pětinu častěji.', 'Chests come a fifth more often.'], ['Odpočty ještě o 30 % rychleji.', 'Timers another 30% faster.'], ['Desetina zbraní se spustí dvakrát.', 'A tenth of weapons trigger twice.']] },
};
const IK = Object.keys(ITEMS), MILE = [5, 10, 25];
const hyper = (a, n) => a * n ** .8, pc = v => pctN(v);

// KOMBA: oba itemy aspoň 3×. Dokud je neobjevíš, jsou v knížce jako ???
const COMBOS = [
  { id: 'ebaz', a: 'ble', b: 'baz', n: ['Bažina pod proudem', 'Live Swamp'], d: ['Blesk, který trefí bažinu, projede celou kaluží.', 'A bolt that hits a swamp runs through the whole pool.'] },
  { id: 'palivo', a: 'ohn', b: 'roz', n: ['Palivová směs', 'Fuel Mix'], d: ['Výbuchy zapalují všechno kolem.', 'Explosions ignite everything around.'] },
  { id: 'kurz', a: 'bum', b: 'min', n: ['Kurýr', 'Courier'], d: ['Bumerang cestou rozhazuje miny.', 'The boomerang drops mines along the way.'] },
  { id: 'dopad', a: 'tez', b: 'roz', n: ['Těžký dopad', 'Heavy Impact'], d: ['Každý desátý skok skončí výbuchem.', 'Every tenth bounce ends in an explosion.'] },
  { id: 'ohpil', a: 'pil', b: 'ohn', n: ['Ohnivá pila', 'Fire Saw'], d: ['Pila zapaluje, co řeže.', 'The saw ignites what it cuts.'] },
  { id: 'poklad', a: 'pra', b: 'min', n: ['Zakopaný poklad', 'Buried Treasure'], d: ['Kostky rozbité minou dají trojnásobek mincí.', 'Blocks broken by mines give triple coins.'] },
  { id: 'zaost', a: 'lup', b: 'las', n: ['Zaostření', 'Focus'], d: ['Laser dává vždycky kritik.', 'The laser always crits.'] },
  { id: 'supra', a: 'ble', b: 'led', n: ['Supravodič', 'Superconductor'], d: ['Blesk skáče po zmrzlých kostkách pořád dál.', 'Bolts keep jumping through frozen blocks.'] },
  { id: 'prizma', a: 'las', b: 'led', n: ['Lom světla', 'Refraction'], d: ['Laser se o zmrzlou kostku rozštěpí do stran.', 'The laser splits sideways on frozen blocks.'] },
  { id: 'posmrt', a: 'duc', b: 'ech', n: ['Posmrtná ozvěna', 'Afterlife'], d: ['Duchové dávají dvojnásobek.', 'Ghosts deal double.'] },
  { id: 'zlatdir', a: 'gra', b: 'zon', n: ['Zlatá díra', 'Golden Hole'], d: ['Černá díra dá pětinásobek mincí.', 'The black hole gives five times the coins.'] },
  { id: 'dest', a: 'met', b: 'gra', n: ['Hvězdný déšť', 'Starfall'], d: ['Do černé díry spadnou tři meteority.', 'Three meteors fall into the black hole.'] },
  { id: 'roj', a: 'dro', b: 'ble', n: ['Elektrický roj', 'Electric Swarm'], d: ['Pětina střel dronů spustí blesk.', 'A fifth of drone shots trigger lightning.'] },
  { id: 'retez', a: 'dom', b: 'roz', n: ['Řetězová reakce', 'Chain Reaction'], d: ['Domino dává trojnásobek kostkám, které předtím zasáhl výbuch.', 'Domino deals triple while explosions are going off.'] },
  { id: 'rezon', a: 'pru', b: 'ech', n: ['Rezonance', 'Resonance'], d: ['Ozvěny sílí s rychlostí kuličky.', 'Echoes grow stronger with the speed of the ball.'] },
  { id: 'prescas', a: 'hod', b: 'kos', n: ['Přesčas', 'Overtime'], d: ['Hod kostkou spustí všechny ostatní itemy s odpočtem.', 'Every dice roll triggers all your other timed items.'] },
  { id: 'ohyb', a: 'hod', b: 'gra', n: ['Ohyb času', 'Time Warp'], d: ['Černá díra vydrží dvakrát déle.', 'The black hole lasts twice as long.'] },
  { id: 'zubr', a: 'pil', b: 'bum', n: ['Ozubený bumerang', 'Toothed Boomerang'], d: ['Bumerang dává trojnásobek.', 'The boomerang deals triple.'] },
  { id: 'nebe', a: 'tez', b: 'met', n: ['Těžká obloha', 'Heavy Sky'], d: ['Meteority dají dvojnásobek a mají větší dosah.', 'Meteors deal double in a larger radius.'] },
  { id: 'dech', a: 'duc', b: 'led', n: ['Mrazivý dech', 'Cold Breath'], d: ['Duchové zmrazí všechno, čím projdou.', 'Ghosts freeze everything they pass through.'] },
  { id: 'bomb', a: 'dro', b: 'min', n: ['Bombardér', 'Bomber'], d: ['Čtvrtina střel dronů shodí i minu.', 'A quarter of drone shots also drop a mine.'] },
  { id: 'znalec', a: 'pra', b: 'lup', n: ['Znalec', 'Connoisseur'], d: ['Kostka rozbitá kritikem dá mincí podle síly kritiku.', 'A block broken by a crit gives coins to match the crit.'] },
  { id: 'plyn', a: 'ohn', b: 'baz', n: ['Bahenní plyn', 'Swamp Gas'], d: ['Hořící kostky v bažině vybuchují.', 'Burning blocks in a swamp explode.'] },
  { id: 'perodom', a: 'pru', b: 'dom', n: ['Domino na pérku', 'Spring Domino'], d: ['Domino praští i o kostku dál.', 'Domino also hits one block further.'] },
  { id: 'vyhra', a: 'kos', b: 'pra', n: ['Hlavní výhra', 'Jackpot'], d: ['Jedna kostka ze sta dá padesátkrát víc mincí.', 'One block in a hundred gives fifty times the coins.'] },
  { id: 'zamer', a: 'las', b: 'dro', n: ['Zaměřovač', 'Laser Sight'], d: ['Střely dronů prorazí osm kostek.', 'Drone shots pierce eight blocks.'] },
  { id: 'zlatk', a: 'zon', b: 'pil', n: ['Zlatokop', 'Gold Digger'], d: ['Kostky rozřezané pilou dají čtyřnásobek mincí.', 'Blocks cut by the saw give four times the coins.'] },
  { id: 'dozvuk', a: 'ech', b: 'roz', n: ['Dozvuk', 'Aftershock'], d: ['Každý výbuch se za chvíli zopakuje v poloviční síle.', 'Every explosion repeats a moment later at half the power.'] },
  { id: 'kyvadlo', a: 'hod', b: 'tez', n: ['Kyvadlo', 'Pendulum'], d: ['Každých 5 s dá jedna rána kuličky desetkrát víc.', 'Every 5 s one hit of the ball deals ten times more.'] },
  { id: 'stat', a: 'ble', b: 'pru', n: ['Statická elektřina', 'Static Charge'], d: ['Každý pátý skok určitě vyšle blesk.', 'Every fifth bounce always sends a bolt.'] },
  { id: 'buchar', a: 'tez', b: 'pru', n: ['Buchar', 'Steam Hammer'], d: ['Čím rychleji kulička padá, tím větší dá ránu, až dvojnásobnou.', 'The faster the ball falls, the harder it hits, up to double.'] },
  { id: 'pokl', a: 'duc', b: 'pra', n: ['Poklad duchů', 'Ghost Treasure'], d: ['Kostky rozbité duchem dají pětinásobek mincí.', 'Blocks broken by a ghost give five times the coins.'] },
  { id: 'naloz', a: 'tez', b: 'min', n: ['Hloubková nálož', 'Depth Charge'], d: ['Miny mají o kostku větší dosah.', 'Mines reach one block further.'] },
  { id: 'rozbl', a: 'ble', b: 'min', n: ['Jiskra v dole', 'Spark in the Mine'], d: ['Blesk, který trefí minu, ji odpálí za trojnásobek.', 'A bolt that hits a mine sets it off for triple.'] },
  { id: 'nabum', a: 'ble', b: 'bum', n: ['Nabitý bumerang', 'Charged Boomerang'], d: ['Šestina zásahů bumerangu vyšle blesk.', 'A sixth of boomerang hits send a bolt.'] },
  { id: 'vybum', a: 'bum', b: 'roz', n: ['Výbušný bumerang', 'Explosive Boomerang'], d: ['Šestina zásahů bumerangu vybuchne.', 'A sixth of boomerang hits explode.'] },
  { id: 'zlbaz', a: 'baz', b: 'pra', n: ['Zlaté bahno', 'Golden Mud'], d: ['Kostky rozleptané bažinou dají čtyřnásobek mincí.', 'Blocks dissolved by a swamp give four times the coins.'] },
  { id: 'propad', a: 'baz', b: 'tez', n: ['Propadliště', 'Sinkhole'], d: ['Bažina leptá dvakrát rychleji.', 'The swamp corrodes twice as fast.'] },
  { id: 'pohled', a: 'lup', b: 'zon', n: ['Zlatý pohled', 'Golden Glance'], d: ['Kritik sem tam promění kostku vedle ve zlato.', 'Crits sometimes turn a nearby block to gold.'] },
  { id: 'presdom', a: 'lup', b: 'dom', n: ['Přesné domino', 'Precise Domino'], d: ['Domino může dát kritik.', 'Domino can crit.'] },
  { id: 'zldest', a: 'zon', b: 'met', n: ['Zlatý déšť', 'Golden Rain'], d: ['Meteorit po dopadu nechá zlatou zónu.', 'A meteor leaves a golden zone where it lands.'] },
  { id: 'hvezda', a: 'met', b: 'kos', n: ['Padající hvězda', 'Shooting Star'], d: ['Každý meteorit si hodí zvlášť: dá 1× až 6×.', 'Every meteor rolls its own die: 1× to 6×.'] },
  { id: 'sestka', a: 'kos', b: 'dom', n: ['Šestka', 'Lucky Six'], d: ['Šestina úderů domina dá šestinásobek.', 'A sixth of domino slams deal six times more.'] },
  { id: 'strapil', a: 'pil', b: 'duc', n: ['Strašidelná pila', 'Haunted Saw'], d: ['Duchové řežou i kostky kolem sebe.', 'Ghosts also cut the blocks around them.'] },
  { id: 'jadrohv', a: 'ohn', b: 'gra', n: ['Hvězdné jádro', 'Stellar Core'], d: ['Černá díra zapálí všechno, co vtáhne.', 'The black hole ignites everything it pulls in.'] },
  { id: 'strobo', a: 'las', b: 'hod', n: ['Stroboskop', 'Strobe'], d: ['Laser vystřelí pokaždé třikrát.', 'The laser fires three times.'] },
  { id: 'ledstr', a: 'led', b: 'dro', n: ['Ledové střely', 'Ice Rounds'], d: ['Střely dronů zmrazují.', 'Drone shots freeze.'] },
  { id: 'propast', a: 'ech', b: 'gra', n: ['Ozvěna propasti', 'Echo of the Abyss'], d: ['Černá díra se po zhroucení ještě jednou otevře.', 'The black hole opens once more after it collapses.'] },
];
// SLOUČENÍ: jednou za pád ze dvou itemů jeden. Jméno = začátek prvního + konec druhého.
const PRE = { ble: ['Blesko', 'Thunder'], bum: ['Bumero', 'Boomer'], baz: ['Baheno', 'Swamp'], min: ['Mino', 'Mine'], roz: ['Výbucho', 'Blast'], pru: ['Pružino', 'Spring'], tez: ['Těžko', 'Heavy'], pra: ['Praseto', 'Piggy'], pil: ['Pilo', 'Saw'], ohn: ['Ohňo', 'Fire'], lup: ['Lupo', 'Lens'], las: ['Lasero', 'Laser'], led: ['Mrazo', 'Frost'], duc: ['Ducho', 'Ghost'], zon: ['Zlato', 'Gold'], dom: ['Domino', 'Domino'], dro: ['Drono', 'Drone'], met: ['Meteoro', 'Meteor'], gra: ['Temno', 'Void'], ech: ['Ozvěno', 'Echo'], kos: ['Kostko', 'Dice'], hod: ['Hodino', 'Clock'] };
const SUF = { zon: ['zóna', 'zone'], gra: ['díra', 'hole'], kos: ['kostka', 'dice'], pra: ['prasátko', 'pig'] };
const fName = (a, b) => [0, 1].map(i => PRE[a][i] + (SUF[b] ? SUF[b][i] : ITEMS[b].n[i].toLowerCase()));
// vlastnosti sloučeného itemu, hra nabídne tři; n = kolik kusů mají oba dohromady
const FUS = {
  slitina: { ic: 'dmg', n: ['Čistá slitina', 'Pure Alloy'], d: () => ['Oba itemy mají trojnásobnou sílu.', 'Both items have triple power.'] },
  nova: { ic: 'roz', n: ['Nova', 'Nova'], d: n => ['Každých 6 s obrovský výbuch kolem kuličky, který dá sílu obou itemů naráz.', 'A huge blast around the ball every 6 s with the power of both items at once.'] },
  obeh: { ic: 'jiskra', n: ['Dvojhvězda', 'Binary Star'], d: n => ['Kolem kuličky krouží dvě hvězdy a drtí všechno, čeho se dotknou.', 'Two stars circle the ball and grind everything they touch.'] },
  retez: { ic: 'ble', n: ['Spoušť', 'Trigger'], d: n => ['Každá osmá rozbitá kostka spustí oba itemy naráz.', 'Every eighth broken block triggers both items at once.'] },
  tize: { ic: 'tez', n: ['Těžiště', 'Centre of Mass'], d: n => [`Za každý jejich kus +6 % ke všemu poškození. Teď +${pctN(.06 * n)}.`, `+6% to all damage for each of their copies. Now +${pctN(.06 * n)}.`] },
  zlato: { ic: 'coin', n: ['Zlatá slitina', 'Golden Alloy'], d: n => [`Za každý jejich kus +10 % mincí. Teď +${pctN(.1 * n)}.`, `+10% coins for each of their copies. Now +${pctN(.1 * n)}.`] },
  ostri: { ic: 'crt', n: ['Ostří', 'Keen Edge'], d: n => [`Za každý jejich kus +6 % šance na kritik. Teď +${pctN(.06 * n)}.`, `+6% crit chance for each of their copies. Now +${pctN(.06 * n)}.`] },
  magnet: { ic: 'truhla', n: ['Přitažlivost', 'Attraction'], d: n => ['Truhly chodí dvakrát častěji a vždycky nabídnou i tenhle item.', 'Chests come twice as often and always offer this item too.'] },
  rodina: { ic: 'bal', n: ['Rodina', 'Family'], d: n => [`Za každých 5 jejich kusů parťák navíc. Teď +${1 + Math.floor(n / 5)}.`, `One more buddy for every 5 of their copies. Now +${1 + Math.floor(n / 5)}.`] },
  smycka: { ic: 'hod', n: ['Časová smyčka', 'Time Loop'], d: n => ['Všechny itemy s odpočtem se spouštějí třikrát rychleji.', 'All timed items trigger three times as fast.'] },
}, FK = Object.keys(FUS), MERGE = 3; // kolik kusů musí mít každý z nich
// RELIKVIE: každá jen jednou, zůstanou navždy. f = co zvyšuje, v = o kolik. První dvě každého světa patří jeho strážci.
const RELICS = [
  ['klic', 0, 'dmg', .05, ['Rezavý klíč', 'Rusty Key']], ['zub', 0, 'coin', .05, ['Mléčný zub', 'Baby Tooth']], ['lucer', 1, 'crit', .02, ['Lucerna bez dna', 'Bottomless Lantern']], ['musle', 1, 'spd', .03, ['Mušle s vlastním mořem', 'Shell With Its Own Sea']],
  ['skarab', 2, 'coin', .08, ['Skarab', 'Scarab']], ['maska', 2, 'boss', .1, ['Půlka masky', 'Half a Mask']], ['srdce', 3, 'item', .04, ['Skleněné srdce', 'Glass Heart']], ['oblaz', 3, 'dmg', .08, ['Oblázek z Měsíce', 'Moon Pebble']],
  ['uhlik', 4, 'heat', .15, ['Věčný uhlík', 'Everlasting Ember']], ['supina', 4, 'dmg', .1, ['Dračí šupina', 'Dragon Scale']], ['pero', 5, 'time', .05, ['Hodinové pero', 'Mainspring']], ['matka', 5, 'item', .05, ['Zlatá matka', 'Golden Nut']],
  ['mrak', 6, 'spd', .04, ['Mrak v lahvi', 'Bottled Cloud']], ['krid', 6, 'chest', .05, ['Pírko', 'Feather']], ['perla', 7, 'coin', .12, ['Černá perla', 'Black Pearl']], ['kotva', 7, 'dmg', .12, ['Kotva', 'Anchor']],
  ['lizat', 8, 'chest', .05, ['Nesnězené lízátko', 'Uneaten Lollipop']], ['perni', 8, 'spark', .08, ['Perníkový panák', 'Gingerbread Man']], ['disk', 9, 'item', .06, ['Poškozená disketa', 'Corrupted Disk']], ['pixel', 9, 'crit', .04, ['Mrtvý pixel', 'Dead Pixel']],
  ['ticho', 10, 'spark', .12, ['Kousek ticha', 'A Piece of Silence']], ['koruna', 10, 'all', .1, ['Koruna pandího krále', "Panda King's Crown"]],
].map(([id, w, f, v, n]) => ({ id, w, f, v, n }));
const RTX = { dmg: ['Poškození', 'Damage'], coin: ['Mince', 'Coins'], crit: ['Šance na kritik', 'Crit chance'], spd: ['Rychlost', 'Speed'], boss: ['Poškození strážcům', 'Damage to guardians'], item: ['Síla itemů', 'Item power'], heat: ['Délka Žáru', 'Heat duration'], time: ['Rychlost odpočtů', 'Timer speed'], chest: ['Častější truhly', 'Chest frequency'], spark: ['Jiskry', 'Sparks'], all: ['Poškození, mince i jiskry', 'Damage, coins and sparks'] };

// strom za jiskry, platí navždy; f = od kolikátého pádu jde koupit
const IDLE = [[0, 0], [.1, 1], [.2, 2], [.35, 4], [.5, 8]], idle = l => IDLE[l] || [.5 + .1 * (l - 4), 8 + 4 * (l - 4)];
const cs = (a, g) => l => a[l] ?? Math.ceil(a[a.length - 1] * g ** (l - a.length + 1)); // ceník: nejdřív tabulka, pak roste dál
const PERKS = [
  { id: 'dmg', c: l => Math.ceil(3 * 1.75 ** l), n: ['Žhavé jádro', 'Hot Core'], d: l => [`Poškození ×${num(1.5 ** l)}.`, `Damage ×${num(1.5 ** l)}.`] },
  { id: 'coin', c: l => Math.ceil(3 * 1.75 ** l), n: ['Zlatá žíla', 'Gold Vein'], d: l => [`Mince ×${num(1.5 ** l)}.`, `Coins ×${num(1.5 ** l)}.`] },
  { id: 'spd', c: l => Math.ceil(4 * 2 ** l), n: ['Lehké nohy', 'Light Feet'], d: l => [`Kulička skáče o ${4 * l} % rychleji.`, `The ball bounces ${4 * l}% faster.`] },
  { id: 'slot', max: IK.length - 5, c: cs([8, 40, 200, 1500, 12000], 6), n: ['Větší kapsa', 'Bigger Pocket'], d: l => [`Uneseš ${5 + l} druhů itemů.`, `You can carry ${5 + l} kinds of items.`] },
  { id: 'item', c: l => Math.ceil(6 * 2.1 ** l), n: ['Dědictví', 'Heirloom'], d: l => [`Každý pád začneš s ${l} ${l === 1 ? 'truhlou' : 'truhlami'}.`, `Every fall starts with ${l} chest${l === 1 ? '' : 's'}.`] },
  { id: 'nos', c: l => Math.ceil(6 * 2.2 ** l), n: ['Čich na truhly', 'Chest Nose'], d: l => [`Truhly chodí o ${6 * l} % častěji.`, `Chests come ${6 * l}% more often.`] },
  { id: 'luck', c: l => Math.ceil(7 * 2.2 ** l), n: ['Šťastná ruka', 'Lucky Hand'], d: l => [`Častěji dostaneš víc kusů najednou: ${pctN(Math.min(1, .15 * (1 + .25 * l)))} dva, ${pctN(Math.min(1, .03 * (1 + .25 * l)), 1)} pět.`, `More often several copies at once: ${pctN(Math.min(1, .15 * (1 + .25 * l)))} two, ${pctN(Math.min(1, .03 * (1 + .25 * l)), 1)} five.`] },
  { id: 'pick', max: IK.length - 3, c: cs([150], 12), n: ['Velký výběr', 'Big Choice'], d: l => [`Z truhly vybíráš z ${3 + l} itemů.`, `Chests let you choose from ${3 + l} items.`] },
  { id: 'fire', c: l => Math.ceil(5 * 2.2 ** l), n: ['Přetopeno', 'Overheat'], d: l => [`Žár trvá o ${2 * l} s déle.`, `Heat lasts ${2 * l} s longer.`] },
  { id: 'ball', c: cs([12, 150, 2000], 9), n: ['Parťák', 'Buddy'], d: l => [`Každý pád začneš s ${l} parťáky. Umí tvoje itemy za třetinu.`, `Every fall starts with ${l} buddies. They use your items at a third of the power.`] },
  { id: 'boss', c: l => Math.ceil(5 * 2 ** l), n: ['Lovec strážců', 'Guardian Hunter'], d: l => [`Strážcům dáváš ×${num(1 + .3 * l, 1)}.`, `You deal ×${num(1 + .3 * l, 1)} to guardians.`] },
  { id: 'lift', c: l => Math.ceil(6 * 1.8 ** l), n: ['Výtah', 'Elevator'], d: l => [`Začneš v hloubce ${20 * l} m i s mincemi z cesty.`, `You start ${20 * l} m deep with the coins from the way.`] },
  { id: 'off', f: 3, c: cs([30, 150, 900, 6000], 5), n: ['Kope i beze mě', 'Digs Without Me'], d: l => [l ? `Když hru zavřeš, kope se dál na ${pctN(idle(l)[0])}, nejdéle ${idle(l)[1]} h.` : 'Když hru zavřeš, nic se neděje.', l ? `With the game closed, digging goes on at ${pctN(idle(l)[0])} for up to ${idle(l)[1]} h.` : 'Nothing happens while the game is closed.'] },
  { id: 'auto', max: 2, f: 3, c: l => [40, 400][l], n: ['Pomocník', 'Helper'], d: l => [['Nic.', 'Sám kupuje Sílu a Hodnotu.', 'Sám kupuje všechno a pouští Žár.'][l], ['Nothing.', 'Buys Power and Value by itself.', 'Buys everything and starts Heat.'][l]] },
];
