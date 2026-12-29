#!/usr/bin/env python3
"""3.6 Ponder of the Foundry: schematic and lang lines from FoundryScenes.java and VoidsteelScenes.java."""
import os,re,json
T=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..'); src=open(os.path.join(T,'gen_ponders.py')).read().replace('__file__',repr(os.path.join(T,'gen_ponders.py')))
exec(src[:src.index('def mixer(')])
f={'formed':'false'}; B=[]
for y in range(1,6):
    for x in range(2,7):
        for z in range(3,8):
            ring=x in(2,6) or z in(3,7); corner=x in(2,6) and z in(3,7)
            if (x,y,z)==(4,1,3): B.append((x,y,z,'ctccore:foundry_core',{'facing':'north','formed':'false','lit':'false'})); continue
            if ring or y==1: B.append((x,y,z,'ctccore:foundry_glass' if y in(3,4) and not corner else 'ctccore:foundry_casing',f))
for i in range(10): B.append((4-(i%5-2),1,2-i//5,'ctccore:casting_table',{'facing':'north','formed':'false','part':str(i)}))
B+=[(1,2,5,'create:shaft',{'axis':'x'}),(0,2,5,'create:creative_motor',{'facing':'east'}),(0,1,5,'create:andesite_casing',None)]
schematic('foundry',(9,6,9),B)
lp=A+'lang/en_us.json'; lang=json.load(open(lp))
for k in [k for k in lang if k.startswith(('ctccore.ponder.voidsteel_','ctccore.ponder.foundry_'))]: del lang[k]
for n in('FoundryScenes','VoidsteelScenes'):
    s=open(R+f'java/dev/stentik/ctccore/ponder/{n}.java').read()
    for body in re.split(r'public static void \w+\(',s)[1:]:
        t=re.search(r'(?:scene\.title\(|start\(scene, )"(\w+)", "([^"]+)"\)',body)
        lang[f'ctccore.ponder.{t.group(1)}.header']=t.group(2)
        for i,l in enumerate(re.findall(r'\.text\("((?:[^"\\]|\\.)*)"\)',body),1): lang[f'ctccore.ponder.{t.group(1)}.text_{i}']=l; print(t.group(1),i,l[:50])
json.dump(lang,open(lp,'w'),indent=2,ensure_ascii=False)
