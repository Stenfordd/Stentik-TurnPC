"""3.3: item textures of the drill parts, eggs of the new mobs, their models, names and recipes."""
import json
from PIL import Image
R='/home/claude/stentik-turnpc/ctc-core/src/main/resources/'; A=R+'assets/ctccore/'; T=A+'textures/item/'
H=lambda c:tuple(int(c[i:i+2],16) for i in(0,2,4))+(255,)
P=dict(K='17151d',k='2c2a36',s='4b5362',S='7a8698',w='b2c0d0',W='e8f0f8',D='4a2220',c='8c4430',C='c97350',L='f0b088',d='4e3218',b='8c6424',B='cc9a3a',Y='f6d878',
 v='3c1470',V='7a34c8',p='b070ff',P='e2c8ff',u='14607a',U='2fb8d8',i='90f0ff',I='e8ffff',o='c04a10',O='ff9030',g='2c6a34',G='58b050',e='a8f088',q='ffffff')
def art(n,rows):
    im=Image.new('RGBA',(16,16)); assert len(rows)==16,n
    for y,r in enumerate(rows):
        assert len(r)==16,(n,y,len(r))
        for x,ch in enumerate(r):
            if ch!='.': im.putpixel((x,y),H(P[ch]))
    im.save(T+n+'.png'); json.dump({'parent':'minecraft:item/generated','textures':{'layer0':'ctccore:item/'+n}},open(A+f'models/item/{n}.json','w'),indent=1); return im
O={}
O['seismic_core']=art('seismic_core',['......KKKK......','....KKbBBbKK....','...KbBYYYYBbK...','..KbBKvVVvKBbK..','..KBKvVppVvKBK..','.KbKvVpPPpVvKbK.','.KBvVpPqqPpVvBK.','.KBVpPqqqqPpVBK.','.KBVpPqqqPpVvBK.','.KBvVpPqPpVvvBK.','.KbKvVpPpVVvKbK.','..KBKvVpVvvKBK..','..KbBKvVvvKBbK..','...KbBYBBBBbK...','....KKbBBbKK....','......KKKK......'])
O['drill_plating']=art('drill_plating',['................','.KKKKKKKKKKKKKK.','.KwWWwwwwwwwWSK.','.KWKSSSSSSSSKsK.','.KwSSSSssSSSSsK.','.KwSSKBBBBKSSsK.','.KwSKBYYBBBKSsK.','.KwSsBYBBBbsSsK.','.KwSsBBBBbbsSsK.','.KwSKBBBbbbKSsK.','.KwSSKbbbbKSSsK.','.KwSSSSssSSSssK.','.KWKSSSSSSSsKsK.','.KSssssssssssSK.','.KKKKKKKKKKKKKK.','................'])
O['shock_coil']=art('shock_coil',['......KKKK......','.....KUiiUK.....','....KUiIIiUK....','....KUiIqiUK..i.','.i..KuUiiUuK.i..','..i..KuUUuK.ii..','..ii.KKSSKK..i..','.i..KDcCCLcK....','....KKcccDKK....','...KDcCCCLLcK...','...KKcccccDKK...','..KDcCCCCCLLcK..','..KKKcccccDKKK..','..KbBBBBBBBYBK..','..KdbbbbbbbbbK..','...KKKKKKKKKK...'])
O['repair_arm']=art('repair_arm',['.........KK.KK..','........KWwKwSK.','........KwSKSsK.','........KwSwSsK.','........KKSSsKK.','.......KBYBsKK..','......KBYBbK....','.....KSwbbK.....','....KSwSKK......','...KSwSK........','..KKwSKK........','..KBBBbK........','.KBYeeGbK.......','.KBBeGgbK.......','.KKKBbbKKKK.....','.KwWwSSSSsK.....'])
O['core_splitter']=art('core_splitter',['...KK......KK...','..KwSK....KwSK..','..KwSsK..KwSsK..','...KwSsKKwSsK...','...KKwSssSsKK...','..KBBKwssKKBBK..','..KBYBKKKKBYBK..','...KBBKppKBBK...','....KKVpPVKK....','....KVpPqPVK....','...KvVpPPpVvK...','...KvVVppVVvK...','....KvVVVVvK....','.....KvVVvK.....','......KvvK......','.......KK.......'])
eggs=dict(rift_skitter=('4a3428','7a5a40','a88460','ff9a30','c25e10'),rift_bulwark=('34404e','56687c','8496aa','f2c84c','a6742a'),rift_mender=('1f5a4a','38907a','74ccb0','a8f088','48a03c'),
 twin_borer=('54241c','8c3c2c','c06a4c','dfe6ee','8a98a8'),rift_caller=('2c1850','503088','8458c8','e0a8ff','a03ce8'),core_colossus=('242028','443e4c','70687c','ffb63c','f0601c'))
src=Image.open(T+'spawn_egg_siege_warden.png').convert('RGBA'); names={}
for k,(d,m,l,h,hd) in eggs.items():
    mp={'30544a':d,'487e6c':m,'68a68e':l,'92ccb2':l,'e0ae48':h,'a6742a':hd,'7ee838':h,'369e22':hd,'d2ff94':'ffffff','1a2c28':'18141c'}; im=src.copy()
    for y in range(16):
        for x in range(16):
            r=im.getpixel((x,y))
            if r[3]: im.putpixel((x,y),H(mp.get('%02x%02x%02x'%r[:3],'18141c')))
    im.save(T+f'spawn_egg_{k}.png'); O[k]=im
    json.dump({'parent':'minecraft:item/generated','textures':{'layer0':f'ctccore:item/spawn_egg_{k}'}},open(A+f'models/item/{k}_spawn_egg.json','w'),indent=1)
    t=k.replace('_',' ').title(); names[f'entity.ctccore.{k}']=t; names[f'item.ctccore.{k}_spawn_egg']=t+' Spawn Egg'
names.update({'item.ctccore.seismic_core':'Seismic Core','item.ctccore.drill_plating':'Drill Plating','item.ctccore.shock_coil':'Shock Coil','item.ctccore.repair_arm':'Repair Arm','item.ctccore.core_splitter':'Core Splitter'})
p=A+'lang/en_us.json'; L=json.load(open(p)); L.update(names); json.dump(L,open(p,'w'),indent=2,ensure_ascii=False); open(p,'a').write('\n')
def rec(out,pat,key):
    json.dump({'type':'create:mechanical_crafting','accept_mirrored':True,'category':'misc','pattern':pat,'key':{k:({'tag':v[1:]} if v[0]=='#' else {'item':v}) for k,v in key.items()},'result':{'id':'ctccore:'+out,'count':1},'show_notification':True},open(R+f'data/ctccore/recipe/{out}.json','w'),indent=2)
C='ctccore:seismic_core'
rec('drill_plating',['SSS','SCS','SBS','SCS','SSS'],dict(S='createnuclear:steel_ingot',C=C,B='create:brass_casing'))
rec('shock_coil',[' E ','WCW','WPW','WCW','BBB'],dict(E='create:electron_tube',W='minecraft:copper_block',C=C,P='create:precision_mechanism',B='#c:plates/brass'))
rec('repair_arm',['  H','BPB',' C ',' C ','BMB'],dict(H='create:brass_hand',B='#c:plates/brass',P='create:precision_mechanism',C=C,M='create:brass_casing'))
rec('core_splitter',['D D','DPD','BCB','BCB',' B '],dict(D='minecraft:diamond',P='create:precision_mechanism',B='#c:plates/brass',C=C))
W=Image.new('RGB',(12*130,140),(60,60,66))
for i,im in enumerate(O.values()): W.paste(im.resize((128,128),0),(i*130,6),im.resize((128,128),0))
W.save('/tmp/di.png')
