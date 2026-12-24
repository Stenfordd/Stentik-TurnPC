"""3.3: the five parts of the Tunnel Bore, its frame, the steps of the assembly (textures, models, names, recipes)."""
import json,math
from PIL import Image
R='/home/claude/stentik-turnpc/ctc-core/src/main/resources/'; A=R+'assets/ctccore/'; T=A+'textures/item/'
H=lambda c:tuple(int(c[i:i+2],16) for i in(0,2,4))+(255,)
P=dict(K='17151d',k='2c2a36',s='4b5362',S='7a8698',w='b2c0d0',W='e8f0f8',D='4a2220',c='8c4430',C='c97350',L='f0b088',d='4e3218',b='8c6424',B='cc9a3a',Y='f6d878',
 u='14607a',U='2fb8d8',i='90f0ff',o='c04a10',O='ff9030',y='ffd860',a='1f4f8c',A='3c7cc8',I='e8f4ff',g='2c6a34',G='58b050',R='c03028')
def model(n,extra=None): json.dump({'parent':'minecraft:item/generated','textures':{'layer0':'ctccore:item/'+n},**(extra or {})},open(A+f'models/item/{n}.json','w'),indent=1)
def art(n,rows):
    im=Image.new('RGBA',(16,16)); assert len(rows)==16,n
    for y,r in enumerate(rows):
        assert len(r)==16,(n,y,len(r))
        for x,ch in enumerate(r):
            if ch!='.': im.putpixel((x,y),H(P[ch]))
    im.save(T+n+'.png'); model(n); return im
def cutter():
    im=Image.new('RGBA',(16,16)); px=lambda x,y,c: im.putpixel((x,y),H(P[c]))
    for y in range(16):
        for x in range(16):
            dx,dy=x-7.5,y-7.5; d=math.hypot(dx,dy); a=(math.degrees(math.atan2(dy,dx))+360)%360; t=(a%45)<20; l=dx+dy<0
            if d<2: px(x,y,'Y' if l else 'B')
            elif d<3: px(x,y,'K')
            elif d<5.2: px(x,y,('w' if l else 'S') if (a%90)<34 else 'k')
            elif d<6.6: px(x,y,'C' if l else 'c')
            elif d<7.4: px(x,y,'W' if t and l else 'S' if t else 'K')
            elif d<8.3 and t: px(x,y,'K')
    im.save(T+'cutter_head.png'); model('cutter_head'); return im
O={}
O['cutter_head']=cutter()
O['void_chamber']=art('void_chamber',['.KKKKKKKKKKKKK..','.KBYBBBBBBBBbK..','.KKbBbbbbbBbKK..','...KKbbbbbKK....','.....KKKKK......','..KKKKKKKKKKKK..','.KwSSSSSSSSSSsK.','.KSKKKKKKKKKKsK.','.KSKoOOyyOOoKsK.','.KSKOyyOOyyOKsK.','.KSKOOOooOOoKsK.','.KSKooOOoooDKsK.','.KSKKKKKKKKKKsK.','.KsBssssssssBkK.','..KKKKKKKKKKKK..','................'])
O['placer_array']=art('placer_array',['..KK...KK...KK..','.KLCK.KLCK.KLCK.','.KCcK.KCcK.KCcK.','..KK...KK...KK..','..KSK..KSK..KSK.','..KwK..KwK..KwK.','..KSK..KSK..KSK.','.KKKKKKKKKKKKKK.','.KYBBBBBBBBBBbK.','.KBKKBBKKBBKKbK.','.KBKiBBKiBBKibK.','.KBbbbbbbbbbbbK.','.KKKKKKKKKKKKKK.','...KsK....KsK...','...KSK....KSK...','...KKK....KKK...'])
O['plan_reader']=art('plan_reader',['.........KKKK...','........KwwSSK..','.......KwSSsKK..','......KSSsKK....','.KKKKKKKKKKKKKK.','.KYBBBBBBBBBBbK.','.KBaaaaaaaaaabK.','.KBaAIIIIIIAabK.','.KBaAIaaaaIAabK.','.KBaAIaOOaIAabK.','.KBaAIIIIIIAabK.','.KBaaaaaaaaaabK.','.KBbbbbbbbbbbbK.','.KKKKKKKKKKKKKK.','..KG.K.KO.K.KR..','..KKKK.KKKK.KK..'])
O['drive_unit']=art('drive_unit',['................','....KKKKKKKK....','..KKSwwwwwSsKK..','.KSwSKKKKKKSssK.','.KwSKLCCCCcKSsK.','.KSKLCKKKKccKsK.','KKSKCKYBBbKcKsKK','wSSKCKBKKbKcKsSs','SsSKCKBKKbKcKssk','KKSKCKbbbbKcKsKK','.KSKCcKKKKcDKsK.','.KsSKcccccDKssK.','.KSssKKKKKKsskK.','..KKsssssssskK..','....KKKKKKKK....','................'])
FR=['KKKKKKKKKKKKKKKK','KwSSSSSSSSSSSSsK','KSKKKKKKKKKKKKsK','KSKkkkkkkkkkkKsK','KSKkKKKkkKKKkKsK','KSKkKkKkkKkKkKsK','KSKkKKKkkKKKkKsK','KSKkkkKKKKkkkKsK','KSKkkkKkkKkkkKsK','KSKkKKKKKKKKkKsK','KSKkKkKkkKkKkKsK','KSKkKKKkkKKKkKsK','KSKkkkkkkkkkkKsK','KSKKKKKKKKKKKKsK','KsBssssssssssBkK','KKKKKKKKKKKKKKKK']
O['bore_frame']=art('bore_frame',FR)
# the frame fills up while Deployers set the parts: small pictures of them in its five holes
SPOT=[('cutter_head',(3,3)),('void_chamber',(9,3)),('placer_array',(3,9)),('plan_reader',(9,9)),('drive_unit',(6,6))]
MINI=[['kCCk','CYBc','CBbc','kcck'],['BYYB','KBBK','KOyK','KooK'],['CkCk','wkwk','BYBB','bbbb'],['aAAa','AIIA','AIOA','aAAa'],['KSSK','SYBs','SBbs','KssK']]
f=O['bore_frame'].copy(); f.save(T+'incomplete_tunnel_bore_0.png'); steps=[f]
for i,(n,at) in enumerate(SPOT):
    f=f.copy()
    for y,r in enumerate(MINI[i]):
        for x,ch in enumerate(r): f.putpixel((at[0]+x,at[1]+y),H(P[ch]))
    f.save(T+f'incomplete_tunnel_bore_{i+1}.png'); steps.append(f)
for i in range(1,5): model(f'incomplete_tunnel_bore_{i}')
model('incomplete_tunnel_bore',{'textures':{'layer0':'ctccore:item/incomplete_tunnel_bore_0'},'overrides':[{'predicate':{'ctccore:parts':i/10},'model':f'ctccore:item/incomplete_tunnel_bore_{i}'} for i in range(1,5)]})
names={'cutter_head':'Cutter Head','void_chamber':'Void Chamber','placer_array':'Placer Array','plan_reader':'Plan Reader','drive_unit':'Drive Unit','bore_frame':'Bore Frame','incomplete_tunnel_bore':'Unfinished Tunnel Bore'}
desc={'cutter_head':'Tunnel Bore part: grinds the rock away','void_chamber':'Tunnel Bore part: lava that swallows what you do not want to keep','placer_array':'Tunnel Bore part: three hands that build the walls','plan_reader':'Tunnel Bore part: reads the Tunnel Plan','drive_unit':'Tunnel Bore part: moves the head forward','bore_frame':'Deployers set the five parts into it: Cutter Head, Void Chamber, Placer Array, Plan Reader, Drive Unit'}
p=A+'lang/en_us.json'; L=json.load(open(p)); L.update({'item.ctccore.'+k:v for k,v in names.items()}); L.update({f'item.ctccore.{k}.desc':v for k,v in desc.items()}); json.dump(L,open(p,'w'),indent=2,ensure_ascii=False); open(p,'a').write('\n')
def out(n,j): json.dump(j,open(R+f'data/ctccore/recipe/{n}.json','w'),indent=2)
def rec(n,pat,**key): out(n,{'type':'create:mechanical_crafting','accept_mirrored':True,'category':'misc','pattern':pat,'key':{k:({'tag':v[1:]} if v[0]=='#' else {'item':v}) for k,v in key.items()},'result':{'id':'ctccore:'+n,'count':1},'show_notification':True})
ST='createnuclear:steel_ingot'; PM='create:precision_mechanism'
rec('cutter_head',[' DDD ','DWSWD','DSPSD','DWSWD',' DDD '],D='create:mechanical_drill',W='create:crushing_wheel',S=ST,P=PM)
rec('void_chamber',['BFBFB','OLLLO','OLHLO','OLLLO','SCCCS'],B='create:brass_funnel',F='create:andesite_funnel',O='minecraft:obsidian',L='minecraft:lava_bucket',H='create:smart_chute',S=ST,C='create:copper_casing')
rec('placer_array',['H H H','D D D','ABABA','SPVPS'],H='create:brass_hand',D='create:deployer',A='create:mechanical_arm',B='create:brass_casing',S=ST,P=PM,V='create:item_vault')
rec('plan_reader',[' SNS ','SECES','STPTS','BDBDB'],S=ST,N='create:schematicannon',E='create:electron_tube',C='create:schematic_table',T='create:nixie_tube',P=PM,B='create:brass_casing',D='create:display_link')
rec('drive_unit',['SGGGS','GCRCG','XRPRX','GCRCG','SGGGS'],S=ST,G='create:large_cogwheel',C='create:brass_casing',R='create:rotation_speed_controller',P=PM,X='create:steam_engine')
rec('bore_frame',['SSSSS','SRMRS','SMBMS','SRMRS','SSSSS'],S=ST,R='create:railway_casing',M='create:metal_girder',B='create:mechanical_bearing')
I=lambda s:{'item':'ctccore:'+s}
out('tunnel_bore',{'type':'create:sequenced_assembly','ingredient':I('bore_frame'),'loops':1,'results':[{'id':'ctccore:tunnel_bore'}],
 'sequence':[{'type':'create:deploying','ingredients':[I('incomplete_tunnel_bore'),I(n)],'results':[{'id':'ctccore:incomplete_tunnel_bore'}]} for n,_ in SPOT],'transitional_item':{'id':'ctccore:incomplete_tunnel_bore'}})
W=Image.new('RGB',(1300,280),(60,60,66))
for i,im in enumerate(list(O.values())+steps): q=im.resize((128,128),0); W.paste(q,(i%10*130 if i<6 else (i-6)*130,6 if i<6 else 140),q)
W.save('/tmp/bp.png')
