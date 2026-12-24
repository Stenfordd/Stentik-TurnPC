import ror2model as m
from calib import INV2,S
INV4={"Lens-Maker's Glasses":10,"Soldier's Syringe":33,"Mocha":10,"Predatory Instincts":12,"AtG Missile Mk. 1":11,"Pocket I.C.B.M.":5,"Ukulele":10,
"Brilliant Behemoth":4,"Runald's Band":20,"Kjaro's Band":20,"Shatterspleen":19,"Will-o'-the-wisp":10,"Gasoline":30,"Ceremonial Dagger":5,"Tri-Tip Dagger":10,"Delicate Watch":5,"Crowbar":9,"Armor-Piercing Rounds":9}
def show(inv,tag,sc="crowd"):
    a=m.dps_acc(inv,sc,S); t=sum(a.values())
    return tag+" "+sc+": "+", ".join("%s %.1f"%(k.split()[0],100*v/t) for k,v in sorted(a.items(),key=lambda kv:-kv[1])[:8])
for P in (0.0,0.02,0.03,0.05,0.10):
    m.ATG_P=P
    print("P=%.2f"%P); print(" ",show(INV2,"run2")); print(" ",show(INV4,"run4"))
print("meas run2 mobs: AtG 80.6, Hook 6.8, Ukulele 4.9, Behemoth 3.0, Runald 0.8, Shatter 0.4, Charged 0.3")
print("meas run4 mobs: AtG 58.1, Shatter 25.0, Ukulele 3.0, Kjaro 2.2, Wisp 2.0, Dagger 1.7, Behemoth 1.5, Gasoline 1.1, Runald 0.4")
