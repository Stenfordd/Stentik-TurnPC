"""3.3: the cutting head of the Tunnel Bore, made for a 13 x 8 tunnel (other sizes stretch it), and the block of the machine."""
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from kit import *
import json
def rotor(m,name,parent,x,y,z,R,n,lamp='fire'):
    b=m.bone(name,parent,(x,y,z)); piv=[x,y,z]
    for k in range(n):
        a=k*360/n; c,s=math.cos(math.radians(a)),math.sin(math.radians(a))
        b.cube([x+6,y-4.5,z-5-.03*k],[R-10,9,8],'steel' if k%2 else 'iron','l',rot=[0,0,a],pivot=piv)
        b.cube([x+8,y-2,z-6.6-.03*k],[R-15,4,3],'brass','b',rot=[0,0,a],pivot=piv)
        for i,d in enumerate(range(13,int(R)-8,9)):                       # teeth along the spokes, every second spoke shifted
            q=d+(4 if k%2 else 0); b.cube([x+q,y-2.4,z-10.6],[4.6,4.8,4.4],'soot','',rot=[0,0,a],pivot=piv); b.cube([x+q+1,y-1.3,z-13.4],[2.6,2.6,3],'steel','b',rot=[0,0,a],pivot=piv)
    seg=2*n; L=2*math.pi*(R-3)/seg+2.4
    for k in range(seg):                                                     # the rim
        a=k*360/seg; b.cube([x-L/2,y+R-8,z-4-.05*(k%2)],[L,7.4,8],'copper' if k%2 else 'iron','r',rot=[0,0,a],pivot=piv)
        b.cube([x-2.2,y+R-6.4,z-8.4],[4.4,4.4,4.6],'steel','b',rot=[0,0,a+45/seg],pivot=piv)
    for k in(0,45): b.cube([x-10,y-10,z-9-.1*k/45],[20,20,14],'iron','r',rot=[0,0,k],pivot=piv)
    for k in(0,45): b.cube([x-6,y-6,z-13-.1*k/45],[12,12,5],'brass','r',rot=[0,0,k],pivot=piv)
    b.cube([x-3,y-3,z-14.4],[6,6,2],lamp,'*')
def head():
    m=Model('bore_head',1024); m.bone('root'); f=m.bone('frame','root',(0,0,0))
    for y,h in((1,8),(119,8),(60,8)): f.cube([-103,y,6],[206,h,8],'iron','r')
    for x in(-103,-4,95): f.cube([x,2,7],[8,124,8],'soot','l')
    for q in(-1,1):
        for i in range(3): f.cube([q*60-22,18+i*36,14],[44,22,16],'copper' if i%2 else 'steel','r'); f.cube([q*60-14,24+i*36,30],[28,10,3],'soot','g')
        f.cube([q*30-5,8,14],[10,112,6],'brass','l'); f.cube([q*97-3,30,15],[6,10,3],'fire','*'); f.cube([q*97-3,88,15],[6,10,3],'fire','*')
    f.cube([-14,40,14],[28,48,22],'green','r'); f.cube([-9,70,36],[18,12,2],'cyan','*b'); f.cube([-10,46,36],[20,18,2],'brass','r')
    for x in(-9,-3,3,9): f.cube([x-1.4,50,38],[2.8,2.8,1.4],'fire' if x%2 else 'cyan','*b')
    rotor(m,'rotor_a','root',-40,64,3,62,8); rotor(m,'rotor_b','root',40,64,-9,62,8)
    for i,(x,y) in enumerate(((0,13),(0,115),(-90,14),(-90,114),(90,14),(90,114))): 
        b=m.bone(f'small_{i}','root',(x,y,0)); gear(b,(x,y,0),13,7,'brass' if i<2 else 'steel',teeth=12,tw=4)
        for k in range(4): b.cube([x-1.5+6*math.cos(k*math.pi/2),y-1.5+6*math.sin(k*math.pi/2),-7],[3,3,4],'steel','b')
    m.build(); return m
R=OUT+'../../'
def block():
    """The machine: a cabinet with a gauge, a shaft hole behind; textures 32 x 32 for 16 px"""
    from PIL import Image
    def px(n,fn):
        im=Image.new('RGBA',(32,32))
        for y in range(32):
            for x in range(32): im.putpixel((x,y),fn(x,y)+(255,))
        im.save(OUT+f'textures/block/{n}.png')
    base={k:paint(k,32,32,'north',i,'') for i,k in enumerate(('iron','copper','brass','soot'))}
    C=lambda k,x,y:tuple(int(v) for v in base[k][y,x,:3])
    def rim(x,y): return min(x,y,31-x,31-y)
    def side(x,y):
        r=rim(x,y)
        if r<3: return tuple(RAMP['copper'][4 if y<3 or x<3 else 1]) if r in(0,2) else C('copper',x,y)
        if (x in(5,26) and y in(5,26)): return RAMP['brass'][4]
        if 9<=x<=22 and 10<=y<=21: return RAMP['soot'][0] if (y%3==0) else RAMP['iron'][1]
        return C('iron',x,y)
    def front(x,y):
        r=rim(x,y)
        if r<3: return side(x,y)
        d=math.hypot(x-10.5,y-11)
        if d<6.6: 
            if d>5.4: return RAMP['brass'][4 if x+y<21 else 2]
            if abs((x-10.5)+(y-11))<1 and x>=10 and y<=11: return (190,40,30)
            return RAMP['canvas'][4] if d<4.6 else RAMP['canvas'][2]
        if 19<=x<=27 and 7<=y<=16: return RAMP['cyan'][5 if (x*3+y*5)%7<2 else 3] if 20<=x<=26 and 8<=y<=15 else RAMP['soot'][0]
        if 5<=x<=26 and 20<=y<=27:
            if x in(5,26) or y in(20,27): return RAMP['brass'][2]
            t=(x-6)//5; q=(x-6)%5
            return (RAMP['fire'][3] if t==0 else RAMP['cyan'][4] if t==1 else RAMP['green'][4] if t==2 else (200,60,50)) if q in(1,2) and 22<=y<=24 else RAMP['soot'][1]
        return C('iron',x,y)
    def top(x,y):
        r=rim(x,y)
        if r<3: return side(x,y)
        d=max(abs(x-15.5),abs(y-15.5))
        return RAMP['brass'][3] if 8<d<10 else RAMP['soot'][0 if (x+y)%4<2 else 2] if d<=8 else C('iron',x,y)
    def back(x,y):
        r=rim(x,y)
        if r<3: return side(x,y)
        d=math.hypot(x-15.5,y-15.5)
        return RAMP['soot'][0] if d<5 else RAMP['brass'][4 if x+y<31 else 2] if d<8 else C('iron',x,y)
    px('tunnel_bore_side',side); px('tunnel_bore_front',front); px('tunnel_bore_top',top); px('tunnel_bore_back',back)
    json.dump({'parent':'minecraft:block/block','textures':{'particle':'ctccore:block/tunnel_bore_side','side':'ctccore:block/tunnel_bore_side','front':'ctccore:block/tunnel_bore_front','top':'ctccore:block/tunnel_bore_top','back':'ctccore:block/tunnel_bore_back'},
     'elements':[{'from':[0,0,0],'to':[16,16,16],'faces':{'north':{'texture':'#front','cullface':'north'},'south':{'texture':'#back','cullface':'south'},'east':{'texture':'#side','cullface':'east'},'west':{'texture':'#side','cullface':'west'},'up':{'texture':'#top','cullface':'up'},'down':{'texture':'#side','cullface':'down'}}}]},open(OUT+'models/block/tunnel_bore.json','w'),indent=1)
    json.dump({'parent':'ctccore:block/tunnel_bore'},open(OUT+'models/item/tunnel_bore.json','w'))
    json.dump({'variants':{f'facing={d}':{'model':'ctccore:block/tunnel_bore',**({'y':a} if a else {})} for d,a in(('north',0),('east',90),('south',180),('west',270))}},open(OUT+'blockstates/tunnel_bore.json','w'),indent=1)
    rows=['................','.KKKKKKKKKKKKK..','.KiiiiiiiiiiiiK.','.KiIIUIIUIIUIiK.','.KiIUUIIUIIUUiK.','.KiIWWWWWWWWIiK.','.KiUW......WUiK.','.KiIW.WWWW.WIiK.','.KiIW.W..W.WIiK.','.KiUW.WooW.WUiK.','.KiIW.WooW.WIiK.','.KiIWWWWWWWWIiK.','.KiUIIUIIUIIUiK.','.KiiiiiiiiiiiiK.','..KKKKKKKKKKKK..','................']
    P=dict(K='101a2c',i='1f4f8c',I='2a68b4',U='3c7cc8',W='e8f4ff',o='ffb040'); P['.']='245c9e'
    im=Image.new('RGBA',(16,16))
    for y,r in enumerate(rows):
        assert len(r)==16,(y,len(r))
        for x,ch in enumerate(r):
            inside='K' in r[:x+1] and 'K' in r[x:]
            if ch!='.' or (inside and 1<y<14): c=P[ch]; im.putpixel((x,y),tuple(int(c[i:i+2],16) for i in(0,2,4))+(255,))
    im.save(OUT+'textures/item/tunnel_plan.png'); json.dump({'parent':'minecraft:item/generated','textures':{'layer0':'ctccore:item/tunnel_plan'}},open(OUT+'models/item/tunnel_plan.json','w'))
    json.dump({'type':'minecraft:block','pools':[{'rolls':1,'entries':[{'type':'minecraft:item','name':'ctccore:tunnel_bore'}],'conditions':[{'condition':'minecraft:survives_explosion'}]}]},open(R+'data/ctccore/loot_table/blocks/tunnel_bore.json','w'),indent=1)
    p=OUT+'lang/en_us.json'; L=json.load(open(p)); L.update({'block.ctccore.tunnel_bore':'Tunnel Bore','item.ctccore.tunnel_plan':'Tunnel Plan','entity.ctccore.bore_head':'Tunnel Bore'}); json.dump(L,open(p,'w'),indent=2,ensure_ascii=False); open(p,'a').write('\n')
    def rec(out,t):
        json.dump({**t,'result':{'id':'ctccore:'+out,'count':1}},open(R+f'data/ctccore/recipe/{out}.json','w'),indent=2)
    I=lambda s:{'item':s}
    rec('tunnel_bore',{'type':'create:mechanical_crafting','accept_mirrored':True,'category':'misc','pattern':['DDDDD','SPCPS','SCECS','SPCPS','SSHSS'],'key':{'D':I('create:mechanical_drill'),'S':I('createnuclear:steel_ingot'),'P':I('create:precision_mechanism'),'C':I('create:brass_casing'),'E':I('create:railway_casing'),'H':I('create:shaft')},'show_notification':True})
    rec('tunnel_plan',{'type':'minecraft:crafting_shapeless','category':'misc','ingredients':[I('create:empty_schematic'),I('minecraft:compass')]})
if __name__=='__main__':
    m=head(); W=Image.new('RGB',(1500,620))
    W.paste(m.preview(yaw=-24,pitch=8,scale=3,W=750,H=480),(0,60)); W.paste(m.preview(yaw=152,pitch=8,scale=3,W=750,H=480),(750,60)); block()
    for i,n in enumerate(('front','side','top','back')): W.paste(Image.open(OUT+f'textures/block/tunnel_bore_{n}.png').convert('RGB').resize((128,128),0),(10+i*136,2))
    im=Image.open(OUT+'textures/item/tunnel_plan.png').resize((128,128),0); W.paste(im,(560,2),im); W.save('/tmp/bore.png')
