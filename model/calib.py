import ror2model as m
INV2={"Lens-Maker's Glasses":9,"Soldier's Syringe":4,"Mocha":10,"Predatory Instincts":17,"AtG Missile Mk. 1":25,"Pocket I.C.B.M.":5,
"Ukulele":10,"Brilliant Behemoth":1,"Sentient Meat Hook":3,"Runald's Band":5,"Shatterspleen":5,"Charged Perforator":5,"Molten Perforator":1,
"Laser Scope":3,"Delicate Watch":18}
MEAS2={"mobs":{"AtG Missile Mk. 1":80.6,"Sentient Meat Hook":6.8,"Ukulele":4.9,"Brilliant Behemoth":3.0,"Runald's Band":0.8,"Shatterspleen":0.4,"Charged Perforator":0.3},
"boss":{"AtG Missile Mk. 1":33.6,"Brilliant Behemoth":25.6,"Polylute":13.2,"Molten Perforator":6.1,"Charged Perforator":5.1,"Shatterspleen":5.0,"Ukulele":3.2,"Sentient Meat Hook":2.9,"Primary":1.0},
"both":{"AtG Missile Mk. 1":77.8,"Sentient Meat Hook":6.6,"Ukulele":4.8,"Brilliant Behemoth":4.3,"Runald's Band":0.8,"Shatterspleen":0.7,"Charged Perforator":0.6,"Molten Perforator":0.4}}
S=m.SURV["commando"]
for sc in ("boss","crowd"):
    a=m.dps_acc(INV2,sc,S); t=sum(a.values())
    print(sc,"total DPS (D units) %.0f"%t)
    for k,v in sorted(a.items(),key=lambda kv:-kv[1])[:9]: print("   %-24s %5.1f%%"%(k,100*v/t))

def shares(inv,S,w_boss):
    tot={}
    for sc,w in (("boss",w_boss),("crowd",1-w_boss)):
        a=m.dps_acc(inv,sc,S)
        # normuj na stejný čas: sloučit podle absolutního DPS (vážené)
        for k,v in a.items(): tot[k]=tot.get(k,0)+w*v
    T=sum(tot.values()); return {k:100*v/T for k,v in tot.items()}
print()
for P in (1.0,0.2,0.0):
    m.ATG_P=P
    for sc in ("crowd",):
        a=m.dps_acc(INV2,sc,S); t=sum(a.values())
        print("ATG_P=%.1f %s: "%(P,sc)+", ".join("%s %.1f"%(k.split()[0],100*v/t) for k,v in sorted(a.items(),key=lambda kv:-kv[1])[:8]))
print("measured mobs: AtG 80.6, Hook 6.8, Ukulele 4.9, Behemoth 3.0, Runald 0.8, Shatter 0.4, Charged 0.3")
