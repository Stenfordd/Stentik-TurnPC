import json,re
D=json.load(open('/tmp/data2.json'))
icons=json.load(open('/mnt/user-data/uploads/75ad33cf-ror2-icons.json'))
TIERS={"W":["Common","#d8dcef"],"G":["Uncommon","#6fd68a"],"R":["Legendary","#ef6b6b"],"B":["Boss","#f0c45c"],"L":["Lunar","#6fb7ff"],"V":["Void","#c18bff"],"M":["Meal","#e8a46a"],"H":["Hallowed","#ff9fd0"]}
SURV={
"commando":dict(n="Commando",role="All-rounder, reliable in every situation",unlock="Available from the start",
  model="Double Tap (100%, proc 1.0, ~6 shots/s), Phase Round, Frag Grenade",
  skills={"Primary":[["Double Tap","100% per shot, proc 1.0, ~6 shots/s","","High proc potential thanks to fire rate"]],
   "Secondary":[["Phase Round","300% piercing shot, 3 s cooldown, +40% damage per enemy hit","",""],["Phase Blast","2 blasts, 8x200% pellets, proc 0.5 each, 3 s","Commando: Rolling Thunder","Close range"]],
   "Utility":[["Tactical Dive","Short roll, 4 s, usable while sprinting","",""],["Tactical Slide","Slide, 4 s, you can shoot during it","Commando: Godspeed",""]],
   "Special":[["Suppressive Fire","Stun, 6x attack-speed shots of 100%, 9 s","","More shots with attack speed"],["Frag Grenade","Bouncing grenade, 5 s, 2 charges","Commando: Incorruptible","Wiki: table damage differs from changelog"],["Sabotage","3 explosives, 400% on detonation, 7 s","Commando: Retribution","Wiki: easiest way to trigger Runald's/Kjaro's/Singularity"]]},
  rec={"Secondary":"Phase Round","Special":"Sabotage"},
  dflt={"Primary":"Double Tap","Special":"Frag Grenade"}),
"huntress":dict(n="Huntress",role="Mobile, fragile, high damage",unlock="Available from the start",
  model="Primary and Ballista are modelled; Laser Glaive as a secondary",
  skills={"Primary":[["Strafe","150%, proc 1.0, one homing arrow every 0.5 s","",""],["Flurry","3x100%, proc 0.7 each (x6 on crit), 1.3 s","Huntress: Finishing Touch","A crit fires 6 arrows; the proc coefficient does not scale with the crit"]],
   "Secondary":[["Laser Glaive","250%, +10% per bounce, up to 6 bounces, 7 s","",""],["Laser Cyclone","600%/s, +600% per juggle, 3 s, 3 charges","Huntress: Tomb Raider","Unlock: artifact within 25 minutes"]],
   "Utility":[["Blink","Teleport along camera axis, 7 s","",""],["Phase Blink","Short horizontal teleport, 3 charges of 2 s","Huntress: One Shot, One Kill / Piercing Wind","The wiki contradicts itself on which unlock belongs to which skill"]],
   "Special":[["Arrow Rain","12 s, 7.5 m, slows; about 2090% total","","Better against crowds"],["Ballista","Teleport backwards, up to 3 arrows of 900%, 12 s","Piercing Wind / One Shot, One Kill","Wiki: strongly recommended for single targets"]]},
  rec={"Primary":"Strafe","Secondary":"Laser Glaive","Utility":"Blink","Special":"Ballista"},
  dflt={"Primary":"Strafe","Special":"Ballista"}),
"engineer":dict(n="Engineer",role="Deployable turrets that inherit all your items",unlock="Complete the Engineering Perfection challenge",
  model="Laser Cutter (9 hits/s, proc 0.7, assumed average 58% per hit while held) plus two Gauss turrets (2 x 200%/s, proc 1.0, inherit your items, assumed always up). Mines, Harpoons and Bouncing Grenades are not modelled because the wiki lists no damage for them",
  skills={"Primary":[["Bouncing Grenades","Up to 8 grenades per charge (2 s to full), proc 1.0 each, small 3.5 m blast","","Not modelled: the lists use the Laser Cutter numbers"],["Laser Cutter","9 hits/s, proc 0.7, damage per hit grows 30% -> 50% -> 70% the longer you hold","see wiki","Slows you down at stage 2 and 3"]],
   "Secondary":[["Pressure Mines","8 s cooldown, proc 1.0, take a few seconds to arm","",""],["Spider Mines","8 s cooldown, proc 1.0, seek enemies, no arming","see wiki",""]],
   "Utility":[["Bubble Shield","25 s cooldown, 15 s, 10 m radius, blocks projectiles coming in","",""],["Thermal Harpoons","2.5 s cooldown, up to 4 harpoons on 1-4 targets, proc 1.0 each","see wiki","Painting mode; harpoons need a target"]],
   "Special":[["TR12 Gauss Auto-Turret","30 s cooldown, up to 2 turrets, about 3 shots/s for 200%/s, proc 1.0, inherits your items","","Modelled as always up"],["TR58 Carbonizer Turret","30 s cooldown, laser 5 ticks/s for 200%/s, proc 0.6, slows, stays close to you","see wiki","Proc 0.6 lowers its item procs"]]},
  rec={},
  dflt={"Primary":"Laser Cutter","Special":"TR12 Gauss Auto-Turret"}),
"bandit":dict(n="Bandit",role="Combo character: backstab, stealth, high crits",unlock="Complete the Warrior challenge",
  model="Primary (Blast or Burst), Lights Out, Serrated Dagger",
  skills={"Primary":[["Burst","5x100% pellets, proc 0.5 each, 4 ammo, has falloff","",""],["Blast","330% rifle shot, proc 1.0, no falloff","Bandit: Classic Man",""]],
   "Secondary":[["Serrated Dagger","360% lunge, 4 s, a crit causes Hemorrhage","",""],["Serrated Shiv","240% thrown blade, 4 s","Bandit: Sadist",""]],
   "Utility":[["Smoke Bomb","Stun and 200%, invisibility, then 200% again, 6 s","","Effectively 3 s with full invisibility"]],
   "Special":[["Lights Out","600% (up to x3 on wounded), 4 s; a kill resets cooldowns","",""],["Desperado","Same 600%; a kill grants a Skull (+10% damage per stack)","Bandit: B&E","No cooldown reset"]]},
  rec={"Special":"Lights Out"},
  dflt={"Primary":"Burst","Special":"Lights Out"})}
ART=[["Chaos","Friendly fire is enabled for both survivors and monsters alike.",""],
["Command","Choose your items (all item and equipment drops turn into a Command Essence).",""],
["Death","When one player dies, everyone dies.","Wiki: Dio's Best Friend / Pluripotent Larva revive the dead player and save the team."],
["Delusion","After the teleporter event, risk your items in a memory test to gain more.",""],
["Devotion","Broken drones become Lemurian Eggs; give an item to hatch a follower. Followers receive item effects.","Wiki: Lunar, Void and Meal items cannot be offered."],
["Dissonance","Monsters can appear outside their usual environments.",""],
["Enigma","Spawn with a random equipment that changes every time it is activated.",""],
["Evolution","Monsters gain items between stages.",""],
["Frailty","Fall damage is doubled and lethal.",""],
["Glass","Allies deal 500% damage, but have 10% health.",""],
["Honor","Enemies can only spawn as elites.",""],
["Kin","Monsters will be of only one type per stage.",""],
["Metamorphosis","Players always spawn as a random survivor.",""],
["Prestige","At least one Shrine of the Mountain spawns every stage; its effects are permanent.",""],
["Rebirth","Descend to Petrichor V with a gift from a previous life.",""],
["Sacrifice","Monsters drop items on death, but chests no longer spawn.",""],
["Soul","Wisps emerge from defeated monsters.",""],
["Spite","Enemies drop multiple exploding bombs on death.",""],
["Swarms","Monster spawns are doubled, but monster maximum health is halved.",""],
["Vengeance","Your relentless doppelganger will invade every 10 minutes.",""]]
DLC={"Rebirth":"Seekers of the Storm","Prestige":"Alloyed Collective"}
CODES=json.load(open('/tmp/artifacts.json'))
codes={}
for a in CODES:
    nm=a[0].replace('Artifact of ','')
    codes[nm]=[r.strip() for r in a[2].split('/')] if re.search('[■●▲♦]',a[2]) else []
CMD=["All item and equipment drops turn into a Command Essence: you choose any unlocked item of the same rarity. World-unique items only allow the original item.",
"Pearl, Halcyon Seed and Defensive Microbots cannot be chosen (they are unique items). Elite aspects cannot be chosen either.",
"Void Potentials turn into an essence of their rarity. Encrusted Key always drops a Void Common Command Cube.",
"Multishop Terminals, 3D Printers, Scrappers and Cleansing Pools no longer spawn. Drone Scrappers still do.",
"Halcyon Shrines drop 1-3 essences depending on charge. Hallowed Shrines drop 1-3 essences depending on Hexes given (the Hallowed Shrine page describes it as a random pick from one group; verify in game which applies).",
"Unavailable in Simulacrum with Command: Bundle of Fireworks, Squid Polyp, Spare Drone Parts, Focused Convergence."]
HEX=[
["Hex of Acceleration","Acceleration is divided by 1.4 (+0.3 per stack): -28.6% at 1 stack, -50% at 3.",3],
["Hex of Blindness","Vision is limited to 100 m and halves per stack (100 / 50 / 25 / 12.5 m).",2],
["Hex of Famine","All healing, including regen, is divided by 1 + 0.4 per stack: -28.6% at 1, -44.4% at 2.",3],
["Hex of Greed","Every 15 s up to 3 nearby enemies (65 m) receive copies of 1 (+1 per stack) of your random items.",5],
["Hex of Haunting","Every 60 s (-25% per stack) an interactable awakens and a Poltergeist can appear when you are close.",2],
["Hex of Leaping","Each jump weakens the next; after 4 jumps jumping is half as strong. The penalty fades after landing.",2],
["Hex of Loss","Every 30 s, 10% (+10% per stack) of your item types are turned off (at least one, all copies).",5],
["Hex of Mimicry","Chests periodically turn into Mimics (interval 30 s / (1 + 0.1 per stack)) with +10% stats per stack.",3],
["Hex of Misfortune","Using an interactable can give debuffs (one attempt per stack, 50% each).",3],
["Hex of Ossification","After each kill, enemies in 30 m (+15 m per stack) gain a barrier based on the dead enemy's max HP.",3],
["Hex of Pain","Curse +30% per stack: lowers max health and shield.",4],
["Hex of Patience","While the teleporter charges, anyone outside the circle loses 1% max HP per second (ignores armor and Tougher Times); after 10 s outside it grows +12.5% per team stack, compounding. Resets when you re-enter the circle.",1],
["Hex of Rain","Difficulty runs as if 25% (+25% per stack) more time had passed.",4],
["Hex of Strife","The teleporter gets +100% (+100% per stack) boss credits, like a Shrine of the Mountain without the item.",3]]
SHRINE=[[1,"3 Low","1","Low: 97% Common, 3% Hallowed"],[2,"3 Low + 1 Medium","2","Medium: 94% Uncommon, 6% Hallowed"],[3,"3 Low + 2 Medium","2",""],[4,"3 Low + 3 Medium","2",""],[5,"+ 1 High","3","High: 99.2% Hallowed, 0.8% Page"],[6,"+ 2 High","3",""],[7,"+ 1 Max","3","Max: 92% Legendary, 8% Boss"]]
out=dict(TIERS=TIERS,CATS=D["cats"],ITEMS=D["items"],CORRUPT=D["corrupt"],BUILDS=D["builds"],SURV=SURV,ART=ART,ART_CODES=codes,ART_DLC=DLC,CMD=CMD,HEX=HEX,SHRINE=SHRINE)
js="/* Generated data for ror2.html. Items: effect text from riskofrain2.wiki.gg dump; builds: model + rules (see 'Method' tab). */\nvar RD = "+json.dumps(out,ensure_ascii=False,separators=(',',':'))+";\n"
open('/home/claude/stentik-turnpc/ror2-data.js','w',encoding='utf-8').write(js)
# icons: keep only names used
used=set(D["items"])|{h[0] for h in HEX}
ic={k:v for k,v in icons.items() if v and (k in used or k in ("Artifact Key",))}
open('/home/claude/stentik-turnpc/ror2-icons.js','w').write('/* 64 px icons from riskofrain2.wiki.gg; title -> data URI */\nvar ICONS = '+json.dumps(ic,separators=(',',':'))+';\n')
print(len(js),len(ic))
