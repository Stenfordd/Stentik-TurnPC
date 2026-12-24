import sys,json,math,re
sys.path.insert(0,'/home/claude/model')
import ror2model as m
from rules import RULES,SV,CATS
R=json.load(open('/tmp/items_en.json'))
REF={"Lens-Maker's Glasses":10,"Soldier's Syringe":5,"Predatory Instincts":2,"AtG Missile Mk. 1":8,"Pocket I.C.B.M.":2,"Ukulele":2,"Sentient Meat Hook":2,"Brilliant Behemoth":1,"Laser Scope":2}
MODELLED=["Lens-Maker's Glasses","Soldier's Syringe","Crowbar","Focus Crystal","Mocha","Sticky Bomb","Tri-Tip Dagger","Armor-Piercing Rounds","Delicate Watch","Chronic Expansion","Gasoline","Bolstering Lantern",
"AtG Missile Mk. 1","Ukulele","Predatory Instincts","Runald's Band","Kjaro's Band","Will-o'-the-wisp","Harvester's Scythe",
"Pocket I.C.B.M.","Laser Scope","Sentient Meat Hook","Brilliant Behemoth","Alien Head","Unstable Tesla Coil","Ceremonial Dagger","Frost Relic","Resonance Disc","Electric Boomerang",
"Charged Perforator","Molten Perforator","Irradiant Pearl","Shatterspleen","Polylute","Plasma Shrimp","Shaped Glass"]
PILE={"W":"Soldier's Syringe","G":"AtG Missile Mk. 1","R":"Pocket I.C.B.M.","B":"Irradiant Pearl"}
VARIANTS={"commando":{"Double Tap":"commando"},"huntress":{"Strafe":"huntress_strafe","Flurry":"huntress"},"bandit":{"Blast":"bandit","Burst":"bandit_burst"},"engineer":{"Laser Cutter":"engineer_laser"}}
NOCMD=["Defensive Microbots","Pearl","Halcyon Seed"]
CORR={"Lost Seer's Lenses":["Lens-Maker's Glasses"],"Lysate Cell":["Fuel Cell"],"Needletick":["Tri-Tip Dagger"],"Plasma Shrimp":["AtG Missile Mk. 1"],"Pluripotent Larva":["Dio's Best Friend"],"Polylute":["Ukulele"],"Safer Spaces":["Tougher Times"],"Singularity Band":["Runald's Band","Kjaro's Band"],"Tentabauble":["Chronobauble"],"Voidsent Flame":["Will-o'-the-wisp"],"Weeping Fungus":["Bustling Fungus"],"Benthic Bloom":["57 Leaf Clover"],"Encrusted Key":["Rusted Key"],"Newly Hatched Zoea":["Queen's Gland"]}
def curve(S,it):
    g=[];prev=None
    for k in range(0,31):
        inv=dict(REF); inv[it]=k
        if k==0: inv.pop(it,None)
        v=m.blended(inv,S)
        if prev is not None: g.append(100*(v/prev-1) if prev>0 else 0.0)
        prev=v
    return g
def clean_eff(s):
    s=re.sub(r"statusEffectName=","",s)
    s=re.sub(r"\b[A-Z][a-z]+(?:[A-Z][a-z0-9]+){2,}\b","buff",s)
    s=re.sub(r"(buff )+","buff ",s); s=re.sub(r"\s+"," ",s); s=re.sub(r"\s+([.,;])",r"\1",s)
    s=s.replace("== Notes ==","").replace("==Notes==","")
    return s.strip()
HP=737
out={"builds":{}}
for sv,vs in VARIANTS.items():
    out["builds"][sv]={}
    for pname,key in vs.items():
        S=m.SURV[key]; p=S["prim"]["p"]
        A,C,mm=m.stats(REF,S)
        hits=S["prim"]["h0"]*A*((1+C) if S["prim"]["crit_arrows"] else 1.0)
        fm=dict(HITS="%.0f"%hits, LS1="%.0f HP/s"%(hits*p), LS1P="%.0f"%(100*hits*p/HP), SC3="%.0f"%((8+4*2)*p*hits*C), SC3P="%.0f"%(100*(8+4*2)*p*hits*C/HP))
        curves={it:curve(S,it) for it in MODELLED}
        items=[]
        for n,v in R.items():
            rule=SV.get(sv,{}).get(n) or RULES[n]
            cat,mx,why,src=rule
            for k_,v_ in fm.items(): why=why.replace("{"+k_+"}",v_)
            c=curves.get(n); e=dict(n=n,t=v["t"],cat=cat,why=why,src=src)
            if c: e["c"]=[round(c[0],1),round(c[2],1),round(c[9],1),round(c[19],1)]
            if n=="Shatterspleen": e.pop("c",None)
            if mx is None and c is None:
                mx=int(20-1/0.15) if n=='Tougher Times' else 0
            if mx is None:
                last=0
                for i,g in enumerate(c): 
                    if g>=3.0: last=i+1
                mx=last
                if n=="Sentient Meat Hook": mx=int(round(1/(0.2*p)-0.01))
                if n=="Lens-Maker's Glasses": mx=10
                e["open"]= bool(c[29]>=3.0)
            elif n=="Sentient Meat Hook": mx=int(round(1/(0.2*p)-0.01))
            e["max"]=mx
            if PILE.get(e["t"])==n: e["inf"]=True
            if n in NOCMD: e["nocmd"]=True
            items.append(e)
        out["builds"][sv][pname]=items
        # sanity print
        if sv=="commando" or pname in("Strafe","Burst"):
            top=[(e["n"],e["max"],e.get("c")) for e in items if e["cat"] in "CB"]
            print(sv,pname,"hits/s %.1f"%hits)
            for t in top: print("  ",t)
cat={n:dict(t=v["t"],eff=clean_eff(v["eff"])) for n,v in R.items()}
out["items"]=cat; out["corrupt"]=CORR; out["cats"]=CATS
json.dump(out,open('/tmp/data2.json','w'),ensure_ascii=False)
print(len(json.dumps(out)))
