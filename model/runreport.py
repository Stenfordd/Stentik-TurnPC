#!/usr/bin/env python3
"""Summarise a Risk of Rain 2 RunReport XML (Risk of Rain 2_Data/RunReports) for runs.md.
Usage: python3 runreport.py report.xml
Prints survivor, difficulty, artifacts, stats, exact final item stacks and the biggest damage targets.
Item names: only internal names I am sure of are translated, the rest stay raw (add them to NAMES)."""
import sys, xml.etree.ElementTree as ET

NAMES = {
 "CritGlasses": "Lens-Maker's Glasses", "Syringe": "Soldier's Syringe", "Behemoth": "Brilliant Behemoth",
 "Missile": "AtG Missile Mk. 1", "MoreMissile": "Pocket I.C.B.M.", "ChainLightning": "Ukulele",
 "ChainLightningVoid": "Polylute", "BleedOnHitAndExplode": "Shatterspleen", "BleedOnHit": "Tri-Tip Dagger",
 "NovaOnHeal": "N'kuhana's Opinion", "FireRing": "Kjaro's Band", "IceRing": "Runald's Band",
 "HealOnCrit": "Harvester's Scythe", "Mushroom": "Bustling Fungus", "ExplodeOnDeath": "Will-o'-the-wisp",
 "Bear": "Tougher Times", "Hoof": "Paul's Goat Hoof", "Feather": "Hopoo Feather",
 "AttackSpeedOnCrit": "Predatory Instincts", "Crowbar": "Crowbar", "BossDamageBonus": "Armor-Piercing Rounds",
 "Dagger": "Ceremonial Dagger", "PrimarySkillShuriken": "Shuriken", "FragileDamageBonus": "Delicate Watch",
 "Clover": "57 Leaf Clover", "IgniteOnKill": "Gasoline", "StrengthenBurn": "Ignition Tank",
 "Seed": "Leeching Seed", "AttackSpeedAndMoveSpeed": "Mocha", "WarCryOnMultiKill": "Berzerker's Pauldron",
 "FocusConvergence": "Focused Convergence", "SlowOnHitVoid": "Tentabauble", "DronesDropDynamite": "Box of Dynamite",
 "DroneWeapons": "Spare Drone Parts", "KillEliteFrenzy": "Brainstalks", "IncreaseHealing": "Rejuvenation Rack",
 "AttackSpeedPerNearbyAllyOrEnemy": "Bolstering Lantern", "BarrierOnKill": "Topaz Brooch",
 "BarrierOnOverHeal": "Aegis", "ArmorPlate": "Repulsion Armor Plate", "CritDamage": "Lens-Maker's? no: Harvester's? see wiki",
}
NAMES.pop("CritDamage")  # not sure which item this is
DIFF = {"Easy": "Drizzle", "Normal": "Rainstorm", "Hard": "Monsoon"}
HELPERS = {"MonsoonPlayerHelper", "DrizzlePlayerHelper", "HealingPotionConsumed", "LowerPricedChestsConsumed",
           "PageSummonFeralToddlersConsumed", "ExtraLifeConsumed", "TeleportOnLowHealthConsumed"}

def main(path):
    r = ET.parse(path).getroot()
    rb = (r.findtext("ruleBook") or "").split()
    diff = next((t.split(".", 1)[1] for t in rb if t.startswith("Difficulty.")), "?")
    arts = [t.split(".")[1] for t in rb if t.startswith("Artifacts.") and t.endswith(".On")]
    print("ending:", r.findtext("gameEnding"), "| difficulty:", DIFF.get(diff, diff), "| artifacts on:", ", ".join(arts) or "none")
    print("run time (s):", r.findtext("runStopwatchValue"))
    for p in r.iter("PlayerInfo"):
        print("survivor:", p.findtext("bodyName"), "| dead:", p.findtext("isDead"), "| killed by:", p.findtext("killerBodyName"))
        f = {e.tag: e.text for e in p.find("statSheet/fields")}
        for k in ("totalStagesCompleted", "totalKills", "totalDamageDealt", "totalMinionDamageDealt", "totalDamageTaken",
                  "totalHealthHealed", "highestDamageDealt", "highestLevel", "totalItemsCollected"):
            print(f"  {k}: {f.get(k)}")
        stacks = {e.tag: int(e.text) for e in p.find("itemStacks")}
        print("final item stacks:")
        for k, v in sorted(stacks.items(), key=lambda kv: -kv[1]):
            if k in HELPERS: continue
            lost = int(f.get("totalCollected." + k, v)) - v
            print(f"  {v:>3}  {NAMES.get(k, k)}" + (f"   (collected {v+lost}, lost {lost})" if lost > 0 else ""))
        print("equipment:", p.findtext("equipment"))
        tgt = sorted(((int(v), k.split(".", 1)[1]) for k, v in f.items() if k.startswith("damageDealtTo.")), reverse=True)[:8]
        print("top damage targets:", ", ".join(f"{n} {v:,}" for v, n in tgt))

if __name__ == "__main__":
    main(sys.argv[1])
