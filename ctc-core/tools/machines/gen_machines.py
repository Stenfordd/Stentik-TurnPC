#!/usr/bin/env python3
"""3.7 Research Station 5 x 5 and Assembly Bay: block textures, models, loot, tags, texts, recipes, Ponder schematics. After textures.py and skins.py."""
import json,os,re
H=os.path.dirname(os.path.abspath(__file__)); F=os.path.join(H,'gen_foundry.py'); src=open(F).read().replace('__file__',repr(F))
exec(src[:src.index("T={}\n")])   # put, m, cut, wall, glass
exec('\n'.join(l for l in src.split('\n') if l.startswith(('def loot','I=lambda','def rec','def shaped','def mech'))))
S,PM,BC='createnuclear:steel_ingot','create:precision_mechanism','create:brass_casing'
T={}
T['research_glass']=glass('navy_s','brass')
T['research_station_side']=wall('navy_s','brass'); f=T['research_station_side'].copy(); f.paste(m('screen').resize((12,8),0),(2,4))
for x in range(1,15):
    for y in(3,12): f.putpixel((x,y),(29,26,40,255))
T['research_station_front']=f
T['bay_plate']=m('tread'); T['bay_plate_side']=m('dark'); T['bay_girder']=wall('steel_s','brass'); T['bay_crane']=wall('steel_s','hazard')
T['assembly_arm']=m('brass'); T['assembly_arm_dark']=m('dark'); T['assembly_arm_beam']=m('copper')
T['assembly_bay_side']=wall('dark','hazard'); f=T['assembly_bay_side'].copy(); f.paste(m('screen').resize((12,8),0),(2,4)); T['assembly_bay_front']=f
for n,t in T.items(): t.save(A+f'textures/block/{n}.png')
b=lambda n:'ctccore:block/'+n
put(A+'models/block/research_glass.json',{'parent':'minecraft:block/cube_all','textures':{'all':b('research_glass')},'render_type':'minecraft:translucent'})
for n in('bay_girder','bay_crane'): put(A+f'models/block/{n}.json',{'parent':'minecraft:block/block','textures':{'all':b(n),'particle':b(n)},'elements':[{'from':[1,0,1],'to':[15,16,15],'faces':{f:{'texture':'#all'} for f in('north','south','east','west','up','down')}}]})
put(A+'models/block/bay_plate.json',{'parent':'minecraft:block/block','textures':{'top':b('bay_plate'),'side':b('bay_plate_side'),'particle':b('bay_plate')},'elements':[{'from':[0,0,0],'to':[16,6.5,16],'faces':{f:{'texture':'#top' if f=='up' else '#side'} for f in('north','south','east','west','up','down')}}]})
def el(a,c,t,rot=None):
    e={'from':a,'to':c,'faces':{f:{'texture':'#'+t} for f in('north','south','east','west','up','down')}}
    if rot: e['rotation']=rot
    return e
put(A+'models/block/assembly_arm.json',{'parent':'minecraft:block/block','textures':{'a':b('assembly_arm'),'d':b('assembly_arm_dark'),'c':b('assembly_arm_beam'),'particle':b('assembly_arm')},'elements':[
    el([2,0,2],[14,3,14],'d'),el([4,3,4],[12,5,12],'a'),el([6.5,4,6.5],[9.5,13,9.5],'c',{'angle':22.5,'axis':'z','origin':[8,4,8]}),el([3,10.5,6],[7,14,10],'d'),el([5,11.5,7],[14,13.5,9],'a')]})
for n in('research_station','assembly_bay'):
    put(A+f'models/block/{n}.json',{'parent':'minecraft:block/orientable','textures':{'top':b(n+'_side'),'side':b(n+'_side'),'front':b(n+'_front')}}); put(A+f'models/item/{n}.json',{'parent':b(n)})
    put(A+f'blockstates/{n}.json',{'variants':{f'facing={d}':{'model':b(n),'y':y} for d,y in(('north',0),('east',90),('south',180),('west',270))}})
put(A+'blockstates/research_casing.json',{'variants':{'':{'model':b('research_casing')}}})
for n in('research_glass','bay_plate','bay_girder','assembly_arm','bay_crane'): put(A+f'blockstates/{n}.json',{'variants':{'':{'model':b(n)}}}); put(A+f'models/item/{n}.json',{'parent':b(n)})
for n in('models/block/research_station_on','models/block/research_casing_on'):
    if os.path.exists(A+n+'.json'): os.remove(A+n+'.json')
BL=['research_glass','assembly_bay','bay_plate','bay_girder','assembly_arm','bay_crane']
for n in BL: loot(n,n)
p=R+'data/minecraft/tags/block/mineable/pickaxe.json'; t=json.load(open(p)); t['values']+=['ctccore:'+n for n in BL if 'ctccore:'+n not in t['values']]; put(p,t)
p=R+'data/carryon/tags/block/block_blacklist.json'; t=json.load(open(p)); t['values']=['ctccore:'+n for n in BL+['research_station','research_casing'] if 'ctccore:'+n not in t['values']]+t['values']; put(p,t)
# ---------------------------------------------------------------- recipes
shaped('research_glass',['GGG','GBG','GGG'],{'G':'minecraft:glass','B':'#c:nuggets/brass'},8)
mech('assembly_bay',['SES','PCP','SMS'],{'S':S,'E':'create:electron_tube','P':PM,'C':BC,'M':'create:mechanical_crafter'})
shaped('bay_plate',['III','ISI','III'],{'I':'#c:plates/iron','S':S},8)
shaped('bay_girder',['SIS','IBI','SIS'],{'I':'#c:plates/iron','S':S,'B':BC},8)
shaped('assembly_arm',[' S ','SMS',' S '],{'S':S,'M':'create:mechanical_arm'},1)
shaped('bay_crane',['SSS','GPG'],{'S':S,'G':'ctccore:bay_girder','P':'create:rope_pulley'},1)
def bay(n,order,energy,time,*parts):
    need=sorted({i for i,_ in parts if i[0]!='#' and i.split(':')[0] not in('minecraft','ctccore')})
    rec('bay/'+n,{**({'neoforge:conditions':[{'type':'neoforge:item_exists','item':i} for i in need]} if need else {}),'type':'ctccore:bay_assembly','order':order,'blueprint':n,'parts':[{'ingredient':I(i),'count':c} for i,c in parts],'result':{'id':'ctccore:'+n,'count':1},'energy':energy,'time':time})
bay('sky_beacon',0,120000,400,('minecraft:ender_eye',1),(PM,2),('create:electron_tube',1),(BC,1),('#c:plates/brass',4),('minecraft:glass',4))
bay('seismic_drill',1,400000,600,(S,10),(BC,3),(PM,2),('create:electron_tube',1),('minecraft:blast_furnace',1),('create:mechanical_drill',2))
bay('tunnel_bore',2,1000000,900,*[('ctccore:'+x,1) for x in('bore_frame','cutter_head','void_chamber','placer_array','plan_reader','drive_unit','seismic_core')])
for n in('sky_beacon','seismic_drill','tunnel_bore'):
    if os.path.exists(D+f'recipe/{n}.json'): os.remove(D+f'recipe/{n}.json')
# ---------------------------------------------------------------- texts
L=json.load(open(A+'lang/en_us.json'))
L={k:v for k,v in L.items() if not k.startswith(('ctccore.station.build.','ctccore.ponder.research_station'))}
N={'research_glass':('Research Glass',None),'assembly_bay':('Assembly Bay','Builds the big machines: Sky Beacon, Seismic Drill, Tunnel Bore. Place it with a free floor of 9x9 behind it and right-click it: it builds the rest out of your inventory'),
 'bay_plate':('Bay Plate','Floor of the Assembly Bay (80)'),'bay_girder':('Bay Girder','Posts and frame of the Assembly Bay (59)'),'assembly_arm':('Assembly Arm','One in each corner of the Assembly Bay (4)'),'bay_crane':('Bay Crane','On top of the Assembly Bay (1)')}
for k,(n,d) in N.items():
    L['block.ctccore.'+k]=n
    if d: L[f'block.ctccore.{k}.desc']=d
for i,l in enumerate(['Implants chips into your gear. A closed room of 5x5x5','Place it on the ground and right-click it: it builds the rest out of your inventory','52 Research Casing, 45 Research Glass','Cables, hoppers and pipes connect anywhere on it. A redstone signal makes it automatic'],1): L[f'ctccore.station.build.{i}']=l
L['ctccore.station.build.short']='52 Research Casing, 45 Research Glass'; L['ctccore.station.status.8']='The station is not complete'
for k,v in {'brass':'Brass','calcite':'Calcite','deepslate':'Deepslate','verdigris':'Verdigris','royal':'Royal','amethyst':'Amethyst','ocean':'Ocean','brickworks':'Brickworks','dark_oak':'Dark Oak','crimson':'Crimson','unlocked':'%s opened the %s skin. Everybody can use it on the Foundry, the Assembly Bay and the Research Station'}.items(): L['ctccore.skin.'+k]=v
for k,v in {'':'Skins','.title':'Skins','.worn':'worn','.owned':'open','.is_worn':'This machine wears it','.is_open':'Open for every machine','.price':'given %s / %s, you have %s','.wear':'Use this skin','.pay':'Give blocks'}.items(): L['ctccore.skins'+k]=v
for k,v in {'build':'Build','slots':'Parts','ready':'Ready','choose':'Choose what to build','choose.short':'Choose','parts':'Parts are missing','parts.short':'Parts missing','power':'Needs FE on any of its blocks','power.short':'Needs FE','take':'Take the finished machine first','take.short':'Finished','working':'Building','working.short':'Building','hungry':'Waits for FE','hungry.short':'Needs FE'}.items(): L['ctccore.bay.'+k]=v
# ---------------------------------------------------------------- Ponder
P=os.path.join(H,'..','gen_ponders.py'); g=open(P).read().replace('__file__',repr(P)); keep=(A,R); exec(g[:g.index('def mixer(')])
f={'formed':'false'}; B=[]
for y in range(1,6):
    for x in range(2,7):
        for z in range(2,7):
            ring=x in(2,6) or z in(2,6); corner=x in(2,6) and z in(2,6)
            if (x,y,z)==(4,1,2): B.append((x,y,z,'ctccore:research_station',{'facing':'north','formed':'false'})); continue
            if not ring and 1<y<5: continue
            B.append((x,y,z,'ctccore:research_glass' if (y==5 and not ring) or (1<y<5 and not corner) else 'ctccore:research_casing',f))
schematic('research_station',(9,6,9),B)
B=[]
for x in range(1,10):
    for z in range(1,10):
        B.append((x,1,z,'ctccore:assembly_bay',{'facing':'north','formed':'false'}) if (x,z)==(5,1) else (x,1,z,'ctccore:bay_plate',f))
        if x in(1,9) or z in(1,9): B.append((x,9,z,'ctccore:bay_crane' if (x,z)==(5,9) else 'ctccore:bay_girder',f))
for x in(1,9):
    for z in(1,9):
        for y in range(2,9): B.append((x,y,z,'ctccore:bay_girder',f))
for x in(2,8):
    for z in(2,8): B.append((x,2,z,'ctccore:assembly_arm',f))
schematic('assembly_bay',(11,10,11),B)
for n in('ResearchStationScenes','BayScenes'):
    s=open(R+f'java/dev/stentik/ctccore/ponder/{n}.java').read()
    for body in re.split(r'public static void \w+\(',s)[1:]:
        t=re.search(r'start\(scene, "(\w+)", "([^"]+)"',body)
        L[f'ctccore.ponder.{t.group(1)}.header']=t.group(2)
        for i,l in enumerate(re.findall(r'\.text\("((?:[^"\\]|\\.)*)"\)',body),1): L[f'ctccore.ponder.{t.group(1)}.text_{i}']=l
json.dump(L,open(keep[0]+'lang/en_us.json','w'),indent=2,ensure_ascii=False)
print('machines ok')
