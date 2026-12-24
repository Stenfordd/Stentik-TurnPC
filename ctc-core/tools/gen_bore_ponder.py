#!/usr/bin/env python3
"""3.3 Ponder of the Tunnel Bore: schematics and lang lines from BoreScenes.java."""
import os,re,json
src=open(os.path.join(os.path.dirname(os.path.abspath(__file__)),'gen_ponders.py')).read()
exec(src[:src.index('def mixer(')])
schematic('tunnel_bore_parts',(9,7,9),[(x,y,6,'create:mechanical_crafter',{'facing':'north','pointing':'up' if x==6 else 'right'}) for x in range(2,7) for y in range(1,6)]
 +[(4,1,2,'create:depot',None),(4,3,2,'create:deployer',{'facing':'down','axis_along_first':'true'})])
rock=lambda x,y,z:'minecraft:tuff' if (x*31+y*17+z*7)%9==0 else 'minecraft:stone' if (x+y*3+z*5)%4 else 'minecraft:andesite'
schematic('tunnel_bore_use',(13,6,13),[(x,y,z,rock(x,y,z),None) for x in range(5,12) for y in range(1,5) for z in range(3,8)]
 +[(2,1,1,'ctccore:tunnel_bore',{'facing':'east'}),(1,1,1,'create:shaft',{'axis':'x'}),(0,1,1,'create:creative_motor',{'facing':'east'}),(2,2,1,'minecraft:barrel',{'facing':'up'})])
s=open(R+'java/dev/stentik/ctccore/ponder/BoreScenes.java').read(); lp=A+'lang/en_us.json'; lang=json.load(open(lp))
for body in re.split(r'public static void \w+\(',s)[1:]:
    t=re.search(r'scene\.title\("(\w+)", "([^"]+)"\)',body)
    lang[f'ctccore.ponder.{t.group(1)}.header']=t.group(2)
    for i,l in enumerate(re.findall(r'\.text\("((?:[^"\\]|\\.)*)"\)',body),1): lang[f'ctccore.ponder.{t.group(1)}.text_{i}']=l; print(i,l[:50])
json.dump(lang,open(lp,'w'),indent=2,ensure_ascii=False); open(lp,'a').write('\n')
