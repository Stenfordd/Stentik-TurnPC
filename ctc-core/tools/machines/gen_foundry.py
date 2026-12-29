#!/usr/bin/env python3
"""3.6 Foundry: block textures, molds, models, loot, tags, texts and all its recipes. Run from anywhere; textures.py has to have run."""
import json,os
from PIL import Image
R=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../src/main/resources/')
A,D=R+'assets/ctccore/',R+'data/ctccore/'
def put(p,o):
    os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(o,open(p,'w'),indent=2,ensure_ascii=False)
def m(n): return Image.open(A+f'textures/machine/{n}.png').convert('RGBA')
def cut(n,x,y,w,h): 
    i=m(n); return i.crop((x,y,x+w,y+h))
# ---------------------------------------------------------------- blocks
def wall(base,trim):
    t=m(base).crop((0,0,16,16)); b=cut(trim,0,0,16,8).resize((16,3),0)
    t.paste(b,(0,0)); t.paste(b,(0,13)); return t
def glass(base,trim):
    t=Image.new('RGBA',(16,16),(200,220,240,36))
    for i in range(4,12): t.putpixel((i,14-i),(240,248,255,120)); t.putpixel((i,15-i),(240,248,255,70))
    f=wall(base,trim)
    for x in range(16):
        for y in range(16):
            if x in(0,15) or y in(0,1,14,15): t.putpixel((x,y),f.getpixel((x,y)))
    return t
T={}
T['foundry_casing']=wall('steel_s','copper'); T['foundry_glass']=glass('dark','brass'); T['titanium_casing']=wall('tungsten_s','tung_trim'); T['void_casing']=wall('void_s','brass')
def front(base,ink,hot):
    t=base.copy()
    for x in range(3,13):
        for y in range(4,12): t.putpixel((x,y),ink if x in(3,12) or y in(4,11) else hot[(x*7+y*5)%len(hot)])
    return t
core=wall('brick','brass'); T['foundry_core_side']=core
f=front(core,(38,32,30,255),[(38,30,27,255),(46,36,31,255),(33,27,25,255)])
for x in (5,7,8,10):
    for y in range(5,11): f.putpixel((x,y),(74,80,90,255))
T['foundry_core_front']=f
T['arc_core']=front(T['titanium_casing'],(20,26,36,255),[(120,214,255,255),(196,240,255,255),(80,160,230,255)])
T['rift_core']=front(T['void_casing'],(13,10,20,255),[(117,43,214,255),(184,107,255,255),(240,204,255,255),(61,18,117,255)])
T['void_claw']=m('void_s').crop((0,0,16,16)); 
for y in range(16):
    for x in(7,8): T['void_claw'].putpixel((x,y),(204,107,255,255) if y%5 else (240,204,255,255))
T['casting_table_top']=m('sand'); T['casting_table_side']=m('dark')
for n,t in T.items(): t.save(A+f'textures/block/{n}.png')
def cube(n,**k): put(A+f'models/block/{n}.json',dict(parent='minecraft:block/cube_all',textures={'all':f'ctccore:block/{n}'},**k))
for n in ('foundry_casing','titanium_casing','void_casing','arc_core','rift_core'): cube(n)
cube('foundry_glass',render_type='minecraft:translucent')
put(A+'models/block/foundry_core.json',{'parent':'minecraft:block/orientable','textures':{'top':'ctccore:block/foundry_core_side','side':'ctccore:block/foundry_core_side','front':'ctccore:block/foundry_core_front'}})
put(A+'models/block/void_claw.json',{'parent':'minecraft:block/block','textures':{'all':'ctccore:block/void_claw','particle':'ctccore:block/void_claw'},'elements':[
    {'from':a,'to':b,'faces':{f:{'texture':'#all'} for f in('north','south','east','west','up','down')}} for a,b in(([3,0,3],[13,5,13]),([4,5,4],[12,10,12]),([5.5,10,5.5],[10.5,14,10.5]),([7,14,7],[9,16,9]))]})
box={'textures':{'top':'ctccore:block/casting_table_top','side':'ctccore:block/casting_table_side','particle':'ctccore:block/casting_table_side'}}
faces=lambda t:{f:{'texture':'#top' if f=='up' else '#'+t} for f in('north','south','east','west','up','down')}
put(A+'models/block/casting_table.json',{'parent':'minecraft:block/block',**box,'elements':[{'from':[0,0,0],'to':[16,9,16],'faces':faces('side')}]})
put(A+'models/item/casting_table.json',{'parent':'minecraft:block/block',**box,'display':{'gui':{'rotation':[30,225,0],'scale':[.42,.42,.42]}},'elements':[{'from':[-8,2,2],'to':[24,8,14],'faces':faces('side')}]+[{'from':[x,8,4],'to':[x+8,10,12],'faces':faces('top')} for x in(-6,4,14)]})
for n in ('foundry_casing','titanium_casing','void_casing','arc_core','rift_core','foundry_glass','void_claw','casting_table'):
    put(A+f'blockstates/{n}.json',{'variants':{'':{'model':f'ctccore:block/{n}'}}})
    if n!='casting_table': put(A+f'models/item/{n}.json',{'parent':f'ctccore:block/{n}'})
put(A+'models/item/foundry_core.json',{'parent':'ctccore:block/foundry_core'})
put(A+'blockstates/foundry_core.json',{'variants':{f'facing={d}':{'model':'ctccore:block/foundry_core','y':y} for d,y in(('north',0),('east',90),('south',180),('west',270))}})
put(A+'blockstates/foundry_drive.json',{'variants':{'':{'model':'ctccore:block/foundry_casing'}}})
BL=['foundry_core','foundry_casing','foundry_glass','casting_table','titanium_casing','arc_core','void_casing','void_claw','rift_core']
def loot(n,item,cond=[]): put(D+f'loot_table/blocks/{n}.json',{'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'ctccore:'+item}],'conditions':[{'condition':'minecraft:survives_explosion'}]+cond}]})
for n in BL: loot(n,n)
loot('foundry_drive','foundry_casing')
p=R+'data/minecraft/tags/block/mineable/pickaxe.json'; t=json.load(open(p))
for n in BL:
    if 'ctccore:'+n not in t['values']: t['values'].append('ctccore:'+n)
if not any(isinstance(v,dict) and v['id']=='ctccore:foundry_drive' for v in t['values']): t['values'].append({'id':'ctccore:foundry_drive','required':False})
put(p,t)
# ---------------------------------------------------------------- molds
def shape(n):
    i=Image.open(A+f'textures/item/{n}.png').convert('RGBA'); w=i.width; i=i.crop((0,0,w,w)); k=w//16
    return [''.join('#' if sum(i.getpixel((x*k+a,y*k+b))[3]>127 for a in range(k) for b in range(k))*2>=k*k else '.' for x in range(16)) for y in range(16)]
E='.'*16
SH={'ingot':[E]*5+['.....#########..','....#########...','...#########....','..#########.....','..#########.....','..#########.....']+[E]*5,
 'plate':[E]*3+['...##########...']*10+[E]*3,
 'blade':[E,'............##..','...........###..','..........###...','.........###....','........###.....','.......###......','......###.......','.....###........','..#.###.........','..####..........','...##...........','..#.##..........','.##.............',E,E],
 'hammer':[E,E,'......######....','.....#######....','.....########...','.....#########..','......########..','.......#######..','......##.####...','.....##...##....','....##..........','...##...........','..##............','.##.............',E,E]}
for k in('helmet','chestplate','leggings','boots','pickaxe','axe','shovel','hoe'): SH[k]=shape('titanium_'+k)
SH['battle_axe']=[E,'....###...##....','...#####.###....','...#########....','....#######.....','.....#######....','....#########...','...##########...','..###..######...','.###....#####...','.##......###....']+[E]*5
SH['bow']=shape('titanium_bow')
MOLDS=['ingot','plate','helmet','chestplate','leggings','boots','pickaxe','axe','shovel','hoe','blade','hammer','battle_axe','bow']
def tile(sh):
    t=m('sand').copy()
    for x in range(16):
        for y in range(16):
            c=t.getpixel((x,y)); t.putpixel((x,y),tuple(min(255,int(v*1.35)) for v in c[:3])+(255,))
            if x in(0,15) and y in(0,15): t.putpixel((x,y),(0,0,0,0))
    if sh:
        for y in range(1,15):
            for x in range(1,15):
                if sh[y][x]=='#':
                    up=sh[y-1][x]!='#' or y==1; lo=sh[y+1][x]!='#' or y==14
                    t.putpixel((x,y),(26,20,18,255) if up else (176,92,38,255) if lo else (58,40,32,255))
    return t
tile(None).save(A+'textures/item/blank_mold.png'); put(A+'models/item/blank_mold.json',{'parent':'minecraft:item/generated','textures':{'layer0':'ctccore:item/blank_mold'}})
for n in MOLDS: tile(SH[n]).save(A+f'textures/item/{n}_mold.png'); put(A+f'models/item/{n}_mold.json',{'parent':'minecraft:item/generated','textures':{'layer0':f'ctccore:item/{n}_mold'}})
# ---------------------------------------------------------------- recipes
I=lambda i:{'tag':i[1:]} if i[0]=='#' else {'item':i}
def rec(n,o): put(D+f'recipe/{n}.json',o)
def shaped(n,pat,key,count): rec(n,{'type':'minecraft:crafting_shaped','category':'misc','pattern':pat,'key':{k:I(v) for k,v in key.items()},'result':{'id':'ctccore:'+n,'count':count}})
def mech(n,pat,key,count=1): rec(n,{'type':'create:mechanical_crafting','accept_mirrored':True,'category':'misc','pattern':pat,'key':{k:I(v) for k,v in key.items()},'result':{'id':'ctccore:'+n,'count':count},'show_notification':True})
S,PM='createnuclear:steel_ingot','create:precision_mechanism'
shaped('foundry_casing',['SB','BS'],{'S':S,'B':'minecraft:bricks'},4)
shaped('foundry_glass',[' G ','GBG',' G '],{'G':'minecraft:glass','B':'create:brass_ingot'},4)
mech('foundry_core',['SPS','CFC','SPS'],{'S':S,'P':PM,'C':'create:copper_casing','F':'minecraft:blast_furnace'})
mech('casting_table',['NNN','SBS','SBS'],{'N':'create:basin','S':S,'B':'create:brass_casing'})
shaped('titanium_casing',['TS','ST'],{'T':'#c:ingots/titanium','S':S},4)
mech('arc_core',['TQPQT','LRORL',' ULU ','TQPQT'],{'T':'#c:ingots/titanium','Q':'createaddition:capacitor','P':PM,'L':'ctccore:selenite','R':'ctccore:rubrium_ingot','O':'ctccore:solarite','U':'ctccore:sulfurite'})
shaped('void_casing',['TO','OT'],{'T':'northstar:tungsten_ingot','O':'minecraft:crying_obsidian'},4)
mech('void_claw',['WRRW','WSUW','WBOW','WRRW'],{'W':'northstar:tungsten_ingot','R':'ctc:raw_voidsteel','S':'ctccore:selenite','U':'ctccore:sulfurite','B':'ctccore:rubrium_ingot','O':'ctccore:solarite'},4)
mech('rift_core',[' RER ','EPVPE',' RER '],{'R':'ctc:raw_voidsteel','E':'minecraft:ender_eye','P':PM,'V':'cataclysm:void_core'})
shaped('blank_mold',[' B ','BIB',' B '],{'B':'minecraft:brick','I':'create:iron_sheet'},2)
for n in MOLDS: rec(f'foundry/mold_{n}',{'type':'minecraft:stonecutting','ingredient':I('ctccore:blank_mold'),'result':{'id':f'ctccore:{n}_mold','count':1}})
def when(o,*items):
    need=[i for i in items if i.split(':')[0] not in('minecraft','ctccore')]
    return {'neoforge:conditions':[{'type':'neoforge:item_exists','item':i} for i in need],**o} if need else o
def melt(n,ing,metal,mb): rec('foundry/melt_'+n,when({'type':'ctccore:foundry_melting','ingredient':I(ing),'metal':metal,'amount':mb},*([ing] if ing[0]!='#' else [])))
N='northstar:'
melt('raw_titanium',N+'raw_titanium_ore','titanium',200); melt('titanium_ingot','#c:ingots/titanium','titanium',100); melt('titanium_sheet','#c:plates/titanium','titanium',100); melt('titanium_block',N+'titanium_block','titanium',900)
for p in('moon','mars','venus','mercury'):
    for d in('','deep_'): melt(f'{p}_{d}titanium_ore',N+f'{p}_{d}titanium_ore','titanium',200)
melt('raw_tungsten',N+'raw_tungsten_ore','tungsten',200); melt('crushed_tungsten',N+'crushed_raw_tungsten','tungsten',200); melt('tungsten_ingot',N+'tungsten_ingot','tungsten',100); melt('tungsten_sheet',N+'tungsten_sheet','tungsten',100); melt('tungsten_block',N+'tungsten_block','tungsten',900)
for d in('','deep_'): melt(f'mercury_{d}tungsten_ore',N+f'mercury_{d}tungsten_ore','tungsten',200)
melt('raw_voidsteel','ctc:raw_voidsteel','voidsteel',200); melt('crushed_voidsteel','ctc:crushed_voidsteel','voidsteel',100); melt('voidsteel_ingot','ctc:voidsteel_ingot','voidsteel',100); melt('voidsteel_block','ctc:voidsteel_block','voidsteel',900); melt('voidsteel_ore','ctc:voidsteel_ore','voidsteel',200)
melt('witherite_ingot','cataclysm:witherite_ingot','witherite',100); melt('witherite_block','cataclysm:witherite_block','witherite',900)
melt('martian_steel_ingot',N+'martian_steel_ingot','martian_steel',100); melt('martian_steel_sheet',N+'martian_steel_sheet','martian_steel',100); melt('martian_steel_block',N+'martian_steel_block','martian_steel',900)
def cast(metal,mold,ingots,result,*parts):
    rec(f'foundry/{metal}_{mold}',when({'type':'ctccore:foundry_casting','mold':mold,'metal':metal,'amount':int(ingots*100),'parts':[{'ingredient':I(i),'count':c} for i,c in parts],'result':{'id':result,'count':1}},result,*[i for i,_ in parts if i[0]!='#']))
for t,ing,pl in(('titanium',N+'titanium_ingot',N+'titanium_sheet'),('tungsten',N+'tungsten_ingot',N+'tungsten_sheet'),('martian_steel',N+'martian_steel_ingot',N+'martian_steel_sheet'),('witherite','cataclysm:witherite_ingot',None),('voidsteel','ctc:voidsteel_ingot',None)):
    cast(t,'ingot',1,ing)
    if pl: cast(t,'plate',1,pl)
for t,block,rod in(('titanium','create:brass_block','createaddition:brass_rod'),('tungsten','minecraft:gold_block','createaddition:electrum_rod')):
    for k,n in(('helmet',7),('chestplate',13),('leggings',11),('boots',6)): cast(t,k,n,f'ctccore:{t}_{k}',(PM,1))
    for k,n in(('pickaxe',4),('axe',2),('shovel',1),('hoe',1)): cast(t,k,n,f'ctccore:{t}_{k}',(block,1),(PM,1),(rod,2))
SH2='create:shaft'
cast('titanium','blade',2,'ctc:titanium_blade',(PM,1),(SH2,1)); cast('titanium','bow',2,'ctccore:titanium_bow',(PM,1),('minecraft:string',3))
cast('tungsten','hammer',5,'ctc:tungsten_hammer',(SH2,2)); cast('witherite','blade',3,'ctc:witherite_cleaver',(SH2,2)); cast('martian_steel','blade',3,'ctc:martian_glaive',(SH2,2))
cast('voidsteel','blade',5,'ctc:voidsteel_sword',('minecraft:netherite_ingot',1)); cast('voidsteel','battle_axe',5,'ctc:voidsteel_battle_axe',('cataclysm:void_core',1),('minecraft:breeze_rod',1))
for k,n in(('helmet',7),('chestplate',10),('leggings',9)): cast('voidsteel',k,n,f'ctccore:cracked_voidsteel_{k}')
cast('voidsteel','boots',6,'ctccore:cracked_voidsteel_boots',('ctccore:infernal_rivet',1))
# what was made elsewhere until now
old=[f'{t}_{k}' for t in('titanium','tungsten') for k in('helmet','chestplate','leggings','boots','pickaxe','axe','shovel','hoe')]+['titanium_bow']+[f'cracked_voidsteel_{k}' for k in('helmet','chestplate','leggings','boots')]
for n in old:
    if os.path.exists(D+f'recipe/{n}.json'): os.remove(D+f'recipe/{n}.json')
# ---------------------------------------------------------------- texts
L=json.load(open(A+'lang/en_us.json'))
W=lambda n:' '.join(x.capitalize() for x in n.split('_'))
TIP={'foundry_core':'Heart of the Foundry. Place it and right-click it: it builds the rest out of your inventory','foundry_casing':'Walls of the Foundry\'s first floor (64). Right-click the Foundry Core to build','foundry_glass':'Windows of the Foundry\'s first and second floor (24 each)',
 'casting_table':'Goes in front of the Foundry: three places for casting','titanium_casing':'Second floor of the Foundry (39): melts Tungsten. Right-click the Foundry with it','arc_core':'Second floor of the Foundry: the electric arc. Needs FE to melt',
 'void_casing':'Third floor of the Foundry (16): melts VoidSteel. Right-click the Foundry with it','void_claw':'Third floor of the Foundry (4)','rift_core':'Third floor of the Foundry: burns with metals from every world'}
for n in BL: L['block.ctccore.'+n]=W(n); L[f'block.ctccore.{n}.desc']=TIP[n]
L['block.ctccore.foundry_drive']='Foundry Casing'; L['item.ctccore.blank_mold']='Blank Mold'
for n in MOLDS: L[f'item.ctccore.{n}_mold']=W(n)+' Mold'
L['ctccore.metal.titanium'],L['ctccore.metal.tungsten'],L['ctccore.metal.voidsteel'],L['ctccore.metal.witherite'],L['ctccore.metal.martian_steel']='Molten Titanium','Molten Tungsten','Molten VoidSteel','Molten Witherite','Molten Martian Steel'
G={'':'Foundry','.mold':'For the mold rack of the Foundry. One is enough for all three places','.missing':'Foundry, still missing:','.in_the_way':'%s blocks inside have to go','.first_floor2':'Build the second floor (Titanium) first',
 '.metal':'Metal','.parts':'Parts','.molds':'Molds','.choose':'Choose what to cast','.pick':'What should this place cast?','.no_molds':'No molds yet: put some in the rack','.takes':'%s ingots of %s','.ingots':'%s of %s ingots','.change':'Click: choose, right-click: clear',
 '.cast':'Cast one','.auto.on':'Auto is on: casts again and again','.auto.off':'Auto is off: casts only when you press Cast','.slot.fuel':'Fuel: anything a furnace burns','.slot.melt':'Raw metal and ingots to melt','.slot.parts':'What goes into the molds: mechanisms, rods ...',
 '.status.0':'Nothing to melt','.status.1':'Melting','.status.2':'Needs rotation from the side','.status.3':'Needs fuel','.status.4':'Needs FE','.status.5':'Needs a higher floor','.status.6':'Tank is full',
 '.no.recipe':'Choose what to cast first','.no.mold':'The mold is missing','.no.floor2':'Needs the second floor (Titanium)','.no.floor3':'Needs the third floor (Void)','.no.busy':'Still casting','.no.room':'Take the finished piece out first','.no.parts':'Parts are missing','.no.metal':'Not enough metal'}
for k,v in G.items(): L['ctccore.foundry'+k]=v
json.dump(L,open(A+'lang/en_us.json','w'),indent=2,ensure_ascii=False)
