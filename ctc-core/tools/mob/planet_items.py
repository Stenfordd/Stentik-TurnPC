"""3.4: the relics of the planets, the eggs of the new mobs, their names, the loot of the four sites, the Relic slot and the Orrery's recipe."""
import json, os
from PIL import Image
R='/home/claude/stentik-turnpc/ctc-core/src/main/resources/'; A=R+'assets/ctccore/'; T=A+'textures/item/'
H=lambda c:tuple(int(c[i:i+2],16) for i in(0,2,4))+(255,)
P=dict(K='17151d',k='34303e',s='5f6c80',S='9aa6b8',w='dfe6ee',W='ffffff',n='162450',N='30529c',i='38a0c8',I='a4ecfc',J='e4fcff',
 r='5a201a',R='ac4a32',o='cc6c48',O='ff8038',Y='ffd890',d='6e4426',D='a87c54',E='e2c49c',
 g='3c5a08',G='6a9410',a='9cc81c',A='e6ff70',b='4e3218',B='a6742a',C='d6a53f',L='fbe9a4',
 q='b04008',Q='ffa01c',Z='ffe880',v='1c1a30',V='4c4470',u='8880c0')
def art(n,rows,folder=T,model=True):
    im=Image.new('RGBA',(16,16)); assert len(rows)==16,(n,len(rows))
    for y,r in enumerate(rows):
        assert len(r)==16,(n,y,len(r))
        for x,ch in enumerate(r):
            if ch!='.': im.putpixel((x,y),H(P[ch]))
    os.makedirs(folder,exist_ok=True); im.save(folder+n+'.png')
    if model: json.dump({'parent':'minecraft:item/generated','textures':{'layer0':'ctccore:item/'+n}},open(A+f'models/item/{n}.json','w'),indent=1)
    return im
O={}
O['lunar_anklet']=art('lunar_anklet',['................','.....KKKKKK.....','...KKSwwwwSKK...','..KSwSsssswSwK..','..KwsKKKKKKswK..','.KSsK......KsSK.','.KwsK......KswK.','.KwsK......KswK.','.KSsK......KsSK.','..KwsKK..KKswK..','..KSwSsKKsSwSK..','...KKSwIIwSKK...','.....KIJJIK.....','....KNIWJINK....','.....KNIINK.....','......KKKK......'])
O['dune_clasp']=art('dune_clasp',['................','..KKK......KKK..','.KDEDKK..KKDEDK.','.KdDEDDKKDDEDdK.','..KdDDEDDEDDdK..','...KKRRooRRKK...','...KRoooooORK...','..KRooOYYOooRK..','..KRoOYWWYOoRK..','..KRooOYYOooRK..','...KRoooooORK...','...KKRRooRRKK...','..KdDDDDDDDDdK..','.KdDEDKKKKDEDdK.','.KDEDK....KDEDK.','..KKK......KKK..'])
O['caustic_heart']=art('caustic_heart',['................','.......KK.......','......KCLK......','..KKKKKBCKKKKK..','.KBCCKaAaaKCLBK.','.KBKGaAAAAaGKCK.','.KKGaAWWAAaaGKK.','.KGaaAWAAAaaaGK.','.KGaaaAAAaAaaGK.','..KGaaaaaaaaGK..','..KbGaaAaaaGbK..','...KBGGaaGGBK...','...KKBGGGGBKK...','.....KBCCBK.....','......KBBK......','.......KK.......'])
O['solar_cell']=art('solar_cell',['.......KK.......','...K..KZZK..K...','..KQK.KQQK.KQK..','...KQKKKKKKQK...','....KBCLLCBK....','.KKKBKQQQQKBKKK.','KZQKCQZZZZQCKQZK','KZQKLQZWWZQLKQZK','KZQKLQZWWZQLKQZK','KZQKCQZZZZQCKQZK','.KKKBKQQQQKBKKK.','....KBCLLCBK....','...KQKKKKKKQK...','..KQK.KQQK.KQK..','...K..KZZK..K...','.......KK.......'])
O['orrery_of_worlds']=art('orrery_of_worlds',['......KKKK......','....KKCLLCKK....','...KCBKKKKBCKK..','..KCKvvvvvvKIIK.','.KCKvvVuVvvKIJK.','.KBKvVKKKKVvKKK.','KCKvVKQZZQKVvKCK','KLKvuKZWWZKuvKLK','KLKvuKZWWZKuvKLK','KCKvVKQZZQKVvKCK','.KKKvVKKKKVvKBK.','.KRRKvvVuVvvKCK.','.KRoKvvvvvvKCK..','..KKBKKKKKAaK...','....KKCLLKaGK...','......KKKKKK....'])
im=O['lunar_anklet']; slot=Image.new('RGBA',(16,16))
for y in range(16):
    for x in range(16):
        if im.getpixel((x,y))[3]: slot.putpixel((x,y),(120,120,128,140))
slot.save(A+'textures/slot/relic.png')
eggs=dict(null_strider=('30529c','6e7686','b8c0cc','a4ecfc','38a0c8'),dune_devourer=('4a1e16','863226','cc6c48','ff8038','a82810'),caustic_brewer=('383e26','545c36','969f64','c8ee34','6a9410'),helios_engine=('8c5c14','bc8420','f8d45c','fffbd8','ffa01c'),
 moon_hopper=('4a505e','949cac','d8dee6','6cd0ee','213874'),dust_burrower=('341412','5a201a','ac4a32','c8a076','f4501c'),acid_spitter=('442e1a','727c48','b07a2c','e6ff70','9cc81c'),glare_drone=('2e2422','5a4840','e0ae34','ffe880','ec7010'))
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
names.update({
 'item.ctccore.lunar_anklet':'Lunar Anklet','item.ctccore.lunar_anklet.desc1':'You jump almost two blocks high and fall 6 blocks further without harm.','item.ctccore.lunar_anklet.desc2':'Sneak in the air: you float down.',
 'item.ctccore.dune_clasp':'Dune Clasp','item.ctccore.dune_clasp.desc1':'You walk 12% faster and step up full blocks.','item.ctccore.dune_clasp.desc2':'No sandstorm can blind you.',
 'item.ctccore.caustic_heart':'Caustic Heart','item.ctccore.caustic_heart.desc1':'Your hits eat 12% of the armor for 4 seconds. Mobs that hit you are poisoned.','item.ctccore.caustic_heart.desc2':'Poison does nothing to you.',
 'item.ctccore.solar_cell':'Solar Cell','item.ctccore.solar_cell.desc1':'In the sun it charges everything you wear and carry with 2 000 FE a second.','item.ctccore.solar_cell.desc2':'Fire hurts you half as much.',
 'item.ctccore.orrery_of_worlds':'Orrery of Worlds','item.ctccore.orrery_of_worlds.desc1':'All four relics of the planets in one.',
 'ctccore.relic.slot':'Wear it in the Relic slot (Curios)','curios.identifier.relic':'Relic',
 'ctccore.site.moon':'Fallen Array','ctccore.site.mars':'Buried Foundry','ctccore.site.venus':'Acid Works','ctccore.site.mercury':'Sun Collector',
 'ctccore.site.signal':'Your suit picks up a signal: %s, %s blocks to the %s (x %s, z %s)','ctccore.site.wave':'Wave %s of 2',
 'ctccore.site.start':'The machines wake up. Two waves, then the %s comes.','ctccore.site.start_oc':'OVERCLOCK: the machines wake up. Two waves, then the %s comes.',
 'ctccore.site.first':'The first win here! The %s is yours, wear it in the Relic slot.',
 'ctccore.site.hint.moon':'The Null Strider jumps at you. After the landing it stands open for 4 seconds: hit it then.',
 'ctccore.site.hint.mars':'The Dune Devourer dives and follows you under the sand. Where it comes up it stands open for 4 seconds.',
 'ctccore.site.hint.venus':'The Caustic Brewer drinks to heal itself. Hit it hard while it drinks and it chokes.',
 'ctccore.site.hint.mercury':'At High Noon the Helios Engine burns everybody it can see. Hide behind one of the four walls.'})
p=A+'lang/en_us.json'; L=json.load(open(p)); L.update(names); json.dump(L,open(p,'w'),indent=2,ensure_ascii=False); open(p,'a').write('\n')
def w(path,o): os.makedirs(os.path.dirname(path),exist_ok=True); json.dump(o,open(path,'w'),indent=2)
D=R+'data/'
w(D+'curios/tags/item/relic.json',{'values':['ctccore:lunar_anklet','ctccore:dune_clasp','ctccore:caustic_heart','ctccore:solar_cell','ctccore:orrery_of_worlds']})
w(D+'ctccore/curios/slots/relic.json',{'size':1,'icon':'ctccore:slot/relic','order':46}); w(D+'ctccore/curios/entities/relic.json',{'entities':['minecraft:player'],'slots':['relic']})
w(D+'ctccore/recipe/orrery_of_worlds.json',{'type':'create:mechanical_crafting','accept_mirrored':False,'category':'misc','pattern':[' BMB ','BPSPB','VSCSR','BPSPB',' BHB '],
 'key':{k:({'tag':v[1:]} if v[0]=='#' else {'item':v}) for k,v in dict(B='#c:plates/brass',M='ctccore:lunar_anklet',R='ctccore:dune_clasp',V='ctccore:caustic_heart',H='ctccore:solar_cell',P='create:precision_mechanism',S='create:sturdy_sheet',C='ctccore:seismic_core').items()},'result':{'id':'ctccore:orrery_of_worlds','count':1},'show_notification':True})
ORE=dict(moon='ctccore:selenite',mars='ctccore:raw_rubrium',venus='ctccore:sulfurite',mercury='ctccore:solarite'); CH=dict(moon='gravity',mars='dust',venus='acid',mercury='flare'); IN=dict(moon='northstar:titanium_ingot',mars='northstar:martian_steel_ingot',venus='northstar:titanium_ingot',mercury='northstar:tungsten_ingot')
def it(n,wt,a=1,b=1): return {'type':'minecraft:item','name':n,'weight':wt,**({'functions':[{'function':'minecraft:set_count','count':{'type':'minecraft:uniform','min':a,'max':b}}]} if b>1 else {})}
for pl in ORE:
    w(D+f'ctccore/loot_table/chests/site_{pl}.json',{'type':'minecraft:chest','pools':[
     {'rolls':{'type':'minecraft:uniform','min':4,'max':6},'entries':[it(ORE[pl],20,3,8),it(IN[pl],14,2,6),it('create:precision_mechanism',10,1,3),it('create:sturdy_sheet',8,2,5),it('ctccore:blank_chip',10,1,3),it('minecraft:golden_apple',8,1,2),it('minecraft:diamond',7,1,4),it('minecraft:experience_bottle',8,4,10),it('ctccore:mastery_shard_cache',5)]},
     {'rolls':1,'entries':[it('ctccore:chip_socket',1),{'type':'minecraft:empty','weight':4}]},{'rolls':1,'entries':[it(f'ctccore:{CH[pl]}_chip',1),{'type':'minecraft:empty','weight':7}]}]})
W=Image.new('RGB',(14*130,140),(60,60,66))
for i,im in enumerate(O.values()): q=im.resize((128,128),0); W.paste(q,(i*130,6),q)
W.save('/tmp/pi.png')
