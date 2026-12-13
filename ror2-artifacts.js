/* RoR2 Artifacty: efekty a interakce z riskofrain2.wiki.gg/wiki/Artifacts a /Artifact_of_Command (stav 12/2026).
   Formát: [název, DLC, efekt, jak to jde s Commandem, zdroj ("w" = wiki, "u" = můj úsudek)] */
var ARTIFACTS = [
  ["Command","base","Itemy a equipment se místo dropu mění na Command Essence: vybereš si konkrétní předmět stejné rarity.","—","w"],
  ["Chaos","base","Friendly fire pro survivory i monstra; výbuchy itemů můžou zranit tebe.","Brilliant Behemoth, Runald's a Kjaro's mohou ublížit tobě i spojencům.","u"],
  ["Death","base","Když zemře jeden hráč, zemřou všichni.","Dio's Best Friend nebo Pluripotent Larva oživí mrtvého hráče a zachrání tým.","w"],
  ["Delusion","base","Po teleporter eventu se truhly znovu otevřou zdarma a chtějí, abys „zapamatoval“ správný item.","Při Commandu je správná volba item, na který se essence změnila. Sacrifice ho vypíná.","w"],
  ["Devotion","base","Rozbité drony a turrety se změní na Lemurian Eggs; nabídnutím itemu se vylíhne následovník. Lemurians se vyvíjejí po boss eventech.","Lunar, Void a Meal itemy nabídnout nejde.","w"],
  ["Dissonance","base","Monstra se můžou objevit i mimo své prostředí.","Žádná zjištěná interakce.","w"],
  ["Enigma","base","Začínáš s náhodným equipmentem, který se při každém použití změní.","Žádná zjištěná interakce.","w"],
  ["Evolution","base","Monstra získávají itemy mezi stagemi.","S Commandem si stavíš silný build, monstra rostou náhodně: obtížnost vyrovnává.","u"],
  ["Frailty","base","Dmg z pádu je zdvojený a smrtelný.","Pozor na H3AD-5T v2 a vysoké pády; Mycelium Cap (Boss item) ruší dmg z pádu.","u"],
  ["Glass","base","Spojenci dávají 500 % dmg, ale mají 10 % zdraví.","S Commandem pak lze postavit extrémní burst build.","u"],
  ["Honor","base","Nepřátelé se objevují jen jako elity.","Wake of Vultures, Brainstalks a Old Guillotine mají na elitách víc práce.","u"],
  ["Kin","base","Na stage je jen jeden typ monster.","Žádná zjištěná interakce.","w"],
  ["Metamorphosis","base","Hráči se vždy objeví jako náhodný survivor.","S Commandem rychle dostaneš build na jakéhokoli survivora.","u"],
  ["Prestige","ac","Na každém stage se objeví aspoň jeden Shrine of the Mountain a jeho efekty jsou trvalé.","Silnější nepřátelé: Command ti dává přesné itemy na jejich vyrovnání.","u"],
  ["Rebirth","sots","Sestoupíš do Petrichor V s darem z minulého života.","Žádná zjištěná interakce.","w"],
  ["Sacrifice","base","Monstra dropují itemy po smrti, truhly se nespawnují.","Každý drop se mění na Command Essence, takže si vybíráš z drobných dropů (z logiky wiki textu).","u"],
  ["Soul","base","Z poražených monster vylétají wisps.","Žádná zjištěná interakce.","w"],
  ["Spite","base","Nepřátelé po smrti pouští několik explodujících bomb.","Žádná zjištěná interakce.","w"],
  ["Swarms","base","Počet monster se zdvojnásobí, jejich max HP se sníží na polovinu.","Víc kusů = víc procův; plošné itemy (Ukulele, Behemoth) těží.","u"],
  ["Vengeance","base","Tvůj doppelganger tě napadne každých 10 minut.","Žádná zjištěná interakce.","w"]
];
/* Kódy z wiki (3 řádky symbolů ■ ● ▲ ♦, zadávají se v Compound Generator); Rebirth kód nemá. */
var ART_CODES = {"Chaos": ["● ▲ ●", "● ▲ ●", "● ▲ ●"], "Command": ["■ ■ ■", "■ ■ ■", "▲ ▲ ▲"], "Death": ["● ● ●", "■ ▲ ■", "● ▲ ●"], "Delusion": ["■ ● ■", "● ● ●", "■ ▲ ■"], "Devotion": ["▲ ♦ ▲", "■ ♦ ■", "♦ ▲ ♦"], "Dissonance": ["● ■ ■", "■ ■ ■", "■ ■ ●"], "Enigma": ["♦ ■ ■", "▲ ■ ▲", "● ♦ ♦"], "Evolution": ["♦ ♦ ♦", "■ ■ ■", "● ● ●"], "Frailty": ["● ● ●", "▲ ● ▲", "▲ ▲ ▲"], "Glass": ["♦ ♦ ♦", "♦ ♦ ♦", "♦ ♦ ♦"], "Honor": ["■ ■ ■", "■ ▲ ■", "■ ■ ■"], "Kin": ["● ▲ ▲", "♦ ● ▲", "♦ ♦ ●"], "Metamorphosis": ["♦ ■ ●", "♦ ■ ●", "♦ ■ ●"], "Prestige": ["▲ ● ●", "■ ● ▲", "● ● ■"], "Rebirth": [], "Sacrifice": ["▲ ▲ ▲", "▲ ▲ ▲", "▲ ♦ ▲"], "Soul": ["● ■ ●", "● ♦ ●", "■ ♦ ■"], "Spite": ["▲ ● ▲", "● ● ●", "▲ ● ▲"], "Swarms": ["● ● ▲", "▲ ♦ ▲", "▲ ● ●"], "Vengeance": ["♦ ■ ■", "♦ ● ■", "♦ ■ ■"]};
/* Artifact of Command, shrnutí z wiki */
var COMMAND_FACTS = [
  "Každý drop se změní na Command Essence stejné rarity: vybereš libovolný odemčený item té rarity. Světově unikátní itemy: jen ten původní.",
  "Multishop, 3D Printers, Scrappers a Cleansing Pools se nespawnují (Drone Scrappers ano). Computational Exchange s Commandem nemá printery.",
  "Halcyon Shrine dá 1–3 essence podle nabití. Hallowed Shrine s Commandem místo Potentialu dropne jeden item za výběr z jedné skupiny (wiki říká, že náhodně; ve hře ověř).",
  "Červená essence nenabízí Defensive Microbots, žlutá z Teleporteru nenabízí Halcyon Seed, oranžová nenabízí Elite equipment.",
  "Encrusted Key vždy dá Void Common Command Cube. Simulacrum má některé itemy zablokované."
];
