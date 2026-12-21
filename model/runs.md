# Run log (calibration data from David's own runs)

Add each run he sends, including lost ones. Shares come from the in-game Run log (F11 on the end screen).

## Run 1: Commando, Artifact of Command
- AtG about 55% of damage, Brilliant Behemoth 10.6%, Runald's/Kjaro's Bands 2.6-3.5%, Ceremonial Dagger 3.0% (2 stacks)

## Run 2: Commando, Drizzle, Victory
- Artifacts: Command plus one that stacks Mountain Shrines (lots of items). 11 stages, 94:58, 0 deaths, 1,201 kills, 318 items, 117M damage.
- Enemies died too fast for most procs to land (overkill is not in the model).
- Shares, Both / all stages: AtG 77.8%, Sentient Meat Hook 6.6%, Ukulele 4.8%, Brilliant Behemoth 4.3%, Polylute 0.9%, N'kuhana's Opinion 0.9%, Runald's Band 0.8%, Shatterspleen 0.7%.
- Stacks: AtG 25, Ukulele 10 then Polylute 12 (from stage 10), Behemoth 1, Meat Hook 3, N'kuhana 1, Lens-Maker's 9, Syringe 4, Mocha 10, Predatory Instincts 17, Runald's 5, Shatterspleen 5, Perforators 5+1, Laser Scope 3, I.C.B.M. 5, Delicate Watch 18, Shuriken 14.
- Boss tab: Polylute 13.2% vs Ukulele 3.2%. Mobs tab: Ukulele 4.9% vs Polylute 0.2% (Polylute only in stages 10-11, so not a clean comparison).
- Confirmed: Polylute corrupts all Ukulele 1:1, later Ukulele pickups become Polylute.

## Run 3: Huntress, Monsoon, Defeat on stage 4
- 28:16, 1 death (killed by The Planet, last hit 5.20 damage), 47 items, 444 kills, 646k damage, 4,544 damage taken, 14,120 healing, level 17.
- Loadout: Flurry (primary), Laser Glaive (secondary), Arrow Rain (special).
- Shares, Both / all stages: Brilliant Behemoth 33.4%, Will-o'-the-wisp 27.7%, Laser Glaive 10.8%, AtG 9.2%, Flurry 7.8%, Molten Perforator 3.0%, Runald's 2.5%, Arrow Rain 2.4%, Kjaro's 1.6%, Missile Drone 1.4%.
- Boss tab: Behemoth 53.7%, Wisp 16.2%, AtG 10.6%. Mobs tab: Wisp 33.8%, Behemoth 22.7%, Laser Glaive 14.3%.
- Stack counts not yet given.

## Run 4: Engineer, Monsoon, ended "Gifted with Rebirth"
- 18 stages, run time 135:55, 0 deaths, 2,222 kills, 615 items, 1.04B own damage plus 341.7M minion damage, level 38. Same three artifact icons as run 2.
- Shares, Both / all stages: AtG 48.4%, Shatterspleen 34.4%, Ukulele 2.6%, N'kuhana's 2.5%, Brilliant Behemoth 2.4%, Kjaro's 1.8%, Will-o'-the-wisp 1.6%, Runald's 1.6%, Ceremonial Dagger 1.4%, Gasoline 1.0%, Shuriken 0.8%.
- Boss tab: Shatterspleen 64.9% (210M in 32 hits, max hit 176M), AtG 16.9%, Behemoth 5.5%, Runald's 5.3%. Mobs tab: AtG 58.1%, Shatterspleen 25.0%.
- Shatterspleen is the surprise: run 2 had 5 stacks and 0.7%. Wiki: explosion 400% (+400%/stack) plus 15% (+15%/stack) of the dying enemy's max health, so it likely scales with enemy HP (Monsoon, late stages) and stacks. The guide's "Core x1" is contradicted by this run.
- Exact data from the RunReport XML (see model/runreport.py): Monsoon (internal name Hard), artifacts Command, Delusion, Prestige (Prestige = a Mountain Shrine every stage). Final stacks: Harvester's Scythe 42, Soldier's Syringe 33, Gasoline 30, Tougher Times 20, Kjaro's 20, Runald's 20, Shuriken 20, Shatterspleen 19, Predatory Instincts 12, Topaz Brooch 11, AtG 11, Bustling Fungus 11, Mocha 10, Tri-Tip 10, Ukulele 10, Lens 10, Wisp 10, N'kuhana's 7, Pocket I.C.B.M. 5, Delicate Watch 5, Ceremonial Dagger 5, Brilliant Behemoth 4, 57 Leaf Clover 1. Traded away to the Cook during the run (David's correction; the report only shows the drop): Crowbar 16 to 9, Armor-Piercing Rounds 16 to 9, Pyramid-type item 10 to 2.
- Caveat on Shatterspleen 34.4%: biggest single hit 212.8M (= highestDamageDealt) matches the 213.85M total damage dealt to "GravekeeperTrackingFireball" in the report, so it looks like overkill on a tiny projectile. Without that hit Shatterspleen is about 22% of logged damage. Boss tab: one 176M hit is 84% of its 210M.
- The report has no damage-by-source (Run log); keep sending Run log screenshots.
