"""3.4: what waits at the four sealed sites: a champion and a small mob for every planet, with their animations."""
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from deep import *
ARGS=sys.argv[1:]
def strider():
    """Null Strider: a machine on four stilts that carries a piece of the night in its middle"""
    pl,tr,fr,cl,gl,tl=P['moon']; m=Model('null_strider',512); m.bone('root'); b=m.bone('body','root',(0,34,0))
    b.cube([-8,34,-9],[16,6,18],fr,'l'); b.cube([-10,38,-11],[20,5,22],pl,'r'); b.cube([-10.8,42,-11.8],[21.6,2.4,23.6],tr,'r'); b.cube([-7,44,-7],[14,4,15],pl,'r'); b.cube([-4.4,47.6,-3],[8.8,3,9],tr,'r')
    for q in(-1,1):
        x=mir(q); b.cube([x(9.6,2),36,-6],[2,5,12],tr,'l'); b.cube([x(10.8,1),37,-4],[1,2.4,8],gl,'*')
        for i in range(4): b.cube([x(5,7.4),50+i*2.6,2+i*3.4],[7.4-i*1.2,1.2,8],gl if i%2 else tr,'*b' if i%2 else 'b',rot=[-24-i*9,q*12,q*(18+i*10)],pivot=[q*5,49,4])
    h=m.bone('head','body',(0,40,-11)); h.cube([-5,37.6,-19],[10,8,8.6],fr,'r'); h.cube([-5.6,41.4,-19.8],[11.2,5,9],pl,'r'); h.cube([-6.2,45.6,-20.4],[12.4,1.8,10],tr,'r'); h.cube([-4,37.8,-19.9],[8,4,1.2],pl,'',{'north':visor(gl,fr,'moon',8)})
    for q in(-1,1): h.cube([mir(q)(4,1.4),46.6,-13],[1.4,9,1.4],'steel','b',rot=[-18,0,-q*16]); h.cube([mir(q)(5.6,2),54.6,-10.4],[2,2,2],gl,'*')
    o=m.bone('core','body',(0,26,0))                                      # the orb that hangs under it
    for k in(0,45): o.cube([-5.6,20.4,-5.6],[11.2,11.2,11.2],gl,'*',rot=[k,k,0],pivot=[0,26,0])
    o.cube([-1,31,-1],[2,5,2],'steel','l')
    r=m.bone('ring','core',(0,26,0))
    for i in range(16): a=i*22.5; r.cube([-2.4,25,-11.4],[4.8,2,1.8],tr if i%4 else gl,'b' if i%4 else '*b',rot=[0,a,0],pivot=[0,26,0])
    for n,q,z in(('leg_rf',-1,-8),('leg_rb',-1,8),('leg_lf',1,-8),('leg_lb',1,8)):
        s=-1 if z<0 else 1; l=m.bone(n,'body',(q*9,39,z)); tube(l,(q*8,39,z),(q*17,47,z+s*6),2,fr); l.cube([q*17-3,44,z+s*6-3],[6,6,6],pl,'r'); l.cube([q*17-3.4,48.6,z+s*6-3.4],[6.8,1.8,6.8],tr,'r')
        k=m.bone(n+'2',n,(q*17,47,z+s*6)); tube(k,(q*17,46,z+s*6),(q*21,22,z+s*9),1.7,pl); tube(k,(q*21,24,z+s*9),(q*22,1.6,z+s*10),1.3,tl); k.cube([q*21-2.4,21,z+s*9-2.4],[4.8,4.8,4.8],tr,'r'); k.cube([q*22-2.6,0,z+s*10-2.6],[5.2,2,5.2],fr,'r'); k.cube([q*21-1,22.4,z+s*9-2.9],[2,2,.8],gl,'*')
    m.build(); return m
def devourer():
    """Dune Devourer: a boring worm, the front part of it stands out of the sand"""
    pl,tr,fr,cl,gl,tl=P['mars']; m=Model('dune_devourer',512); m.bone('root'); b=m.bone('body','root',(0,4,4))
    def seg(bn,y,z,w,d,h=7):
        bn.cube([-w/2,y,z-d/2],[w,h,d],pl,'r'); bn.cube([-w/2-.8,y+h-2,z-d/2-.8],[w+1.6,2,d+1.6],tr,'r'); bn.cube([-w/2+1,y-1.6,z-d/2+1],[w-2,2,d-2],fr,'l')
        for q in(-1,1): bn.cube([mir(q)(w/2-1,5),y+1,z-2],[5,3,4],tl,'b',rot=[0,0,q*-26],pivot=[q*w/2,y+2,z]); bn.cube([mir(q)(w/2+.2,.8),y+1.4,z-3],[.8,1.8,6],gl,'*')
    seg(b,0,4,22,20,9); b.cube([-14,-1,-9],[28,3,27],cl,'v'); 
    s1=m.bone('neck1','body',(0,8,4)); seg(s1,10,2,20,18,8)
    s2=m.bone('neck2','neck1',(0,18,2)); seg(s2,20,-1,18,16,8); s2.cube([-3,22,7],[6,14,3],cl,'v')
    h=m.bone('head','neck2',(0,29,-3)); h.cube([-8,28.6,-9],[16,13,15],pl,'r'); h.cube([-8.8,39.6,-9.8],[17.6,3,16.6],tr,'r'); h.cube([-7,31,-10.6],[14,8,2],fr,'',{'north':visor(gl,fr,'mars',14)}); h.cube([-9.4,32,-5],[18.8,5,8],fr,'l')
    for q in(-1,1): h.cube([mir(q)(7,2.4),42,-2],[2.4,8,2.4],fr,'l',rot=[-20,0,-q*20]); h.cube([mir(q)(9.6,2.8),48.4,1],[2.8,2.4,2.8],gl,'*')
    for i,(q,p) in enumerate(((-1,0),(1,0),(0,1))):                       # three jaws around the drill
        j=m.bone(('jaw_r','jaw_l','jaw_t')[i],'head',(q*6,34+p*6,-10)); 
        if q: j.cube([q*7-2,30,-20],[4,8,11],tr,'r'); j.cube([q*5.4-1.4,31.4,-24],[2.8,5,5],tl,'b')
        else: j.cube([-4,40,-20],[8,3.4,11],tr,'r'); j.cube([-2.6,38,-24],[5.2,3,5],tl,'b')
    d=m.bone('drill_bit','head',(0,34,-11)); cone(d,0,34,-11,[5.4,4.6,3.7,2.8,1.8,1],[3.4,3.4,3.4,3.4,3.2,3],fr,tl)
    crystals(s2,[0,30,6],gl,1.6,4); crystals(s1,[4,19,9],gl,1.4,7); m.build(); return m
def brewer():
    """Caustic Brewer: a walking distillery"""
    pl,tr,fr,cl,gl,tl=P['venus']; m=Model('caustic_brewer',512); m.bone('root')
    for side,q in(('right',-1),('left',1)):
        l=m.bone(side+'_leg','root',(q*6,13,0)); x=mir(q); l.cube([x(3,6.4),5,-3],[6.4,9,6],fr,'l'); l.cube([x(2.4,7.6),7,-4],[7.6,5,8],pl,'r'); l.cube([x(1.8,8.8),0,-6],[8.8,5.4,11],pl,'r'); l.cube([x(1.4,9.6),0,-7.2],[9.6,2,3],tr,'r')
    b=m.bone('body','root',(0,13,0)); b.cube([-8,12,-5],[16,5,10],fr,'l'); b.cube([-11,16,-7],[22,14,14],pl,'r'); b.cube([-11.8,28.6,-7.8],[23.6,3,15.6],tr,'r'); b.cube([-11.6,16,-7.6],[23.2,2,15.2],tr,'r')
    b.cube([-5,18.6,-8.4],[10,9,2],fr,'',{'north':art(gl,fr,['---====---','--=3443=--','-=345543=-','=34555543=','=45555554=','=34555543=','-=345543=-','--=3443=--','---====---'])})
    b.cube([-9,19,7],[18,24,13],gl,'*l')                                                          # the tank on its back
    for y in(17.6,29.4,42): b.cube([-10,y,6.4],[20,2.6,14.4],tr,'r')
    for q in(-1,1): b.cube([mir(q)(8.6,1.8),18,6],[1.8,26,1.8],tr,'l'); b.cube([mir(q)(3,3),44,11],[3,9-q*2,3],fr,'l'); b.cube([mir(q)(2.6,3.8),52-q*2,10.6],[3.8,1.8,3.8],tr,'r')
    for q in(-1,1): tube(b,(q*8,40,8),(q*14,34,2),1.4,tr); tube(b,(q*14,34,2),(q*15,27,-2),1.4,tr)
    h=m.bone('head','body',(0,31,-2)); h.cube([-5,30.6,-9],[10,8.6,9],fr,'r'); h.cube([-5.6,31.6,-9.8],[11.2,5,2.4],pl,'r',{'north':visor(gl,fr,'venus',12)}); h.cube([-6.4,38.4,-10],[12.8,2.4,11],tr,'r'); h.cube([-3.6,40.6,-7],[7.2,3,6],tr,'l'); h.cube([-2.4,43.4,-6],[4.8,4,4],gl,'*')
    h.cube([-2.4,29.6,-12],[4.8,4,4],tr,'l'); h.cube([-1.6,30.4,-12.8],[3.2,2.4,1],gl,'*')
    r=m.bone('right_arm','body',(-14,27,0)); r.cube([-20,23,-5],[9,8,10],pl,'r'); r.cube([-20.6,30,-5.6],[10,2,11.2],tr,'r'); r.cube([-18.4,13,-3],[6,11,6],fr,'l'); r.cube([-19.6,8,-5],[8.4,6.6,9],pl,'r')
    r.cube([-18,8.6,-18],[5.4,5.4,14],tr,'l'); r.cube([-19,7.6,-21],[7.4,7.4,4],fr,'r'); r.cube([-17,9.6,-22],[3.4,3.4,1.6],gl,'*')          # the sprayer
    l=m.bone('left_arm','body',(14,27,0)); l.cube([11,23,-5],[9,8,10],pl,'r'); l.cube([10.6,30,-5.6],[10,2,11.2],tr,'r'); l.cube([12.4,13,-3],[6,11,6],fr,'l'); l.cube([11.2,8,-5],[8.4,6.6,9],pl,'r')
    l.cube([12.4,1.6,-7],[6,6.6,6],gl,'*'); l.cube([13.8,7.6,-5.6],[3.2,3,3.2],'bone','b'); l.cube([11.8,3.4,-7.6],[7.2,1.2,7.2],tr,'b')                      # a flask
    m.build(); return m
def helios():
    """Helios Engine: a sun in three golden rings"""
    pl,tr,fr,cl,gl,tl=P['mercury']; m=Model('helios_engine',512); m.bone('root'); b=m.bone('body','root',(0,28,0))
    c=m.bone('core','body',(0,28,0))
    for k in((0,0),(45,45),(45,0)): c.cube([-7,21,-7],[14,14,14],gl,'*',rot=[k[0],k[1],0],pivot=[0,28,0])
    for q in(-1,1): b.cube([-4,q*10+28-1.6,-4],[8,3.2,8],tr,'r'); b.cube([-2.4,q*14+28-3,-2.4],[4.8,6,4.8],pl,'l'); b.cube([-1.2,q*19+28-3,-1.2],[2.4,6,2.4],tr,'b')
    def ring(n,R,w,axis,every,mat):
        r=m.bone(n,'body',(0,28,0)); N=int(R*1.7); seg=2*math.pi*R/N*1.12
        for i in range(N):
            a=360/N*i; mt,st=(gl,'*b') if i%every==0 else (mat,'b')
            if axis=='y': r.cube([-seg/2,28-w/2,-R-1],[seg,w,2],mt,st,rot=[0,a,0],pivot=[0,28,0])
            elif axis=='x': r.cube([-w/2,28-seg/2,-R-1],[w,seg,2],mt,st,rot=[a,0,0],pivot=[0,28,0])
            else: r.cube([-seg/2,28+R-1,-w/2],[seg,2,w],mt,st,rot=[0,0,a],pivot=[0,28,0])
        return r
    ring('ring1',12,3,'x',5,tr); ring('ring2',15.4,3.4,'z',7,pl); r=ring('ring3',19.6,4,'y',6,tr)
    for i in range(8): r.cube([-1.4,27.2,-28],[2.8,1.6,8],gl if i%2 else tr,'*b' if i%2 else 'b',rot=[0,i*45+22,0],pivot=[0,28,0])   # rays
    h=m.bone('head','body',(0,28,-10)); h.cube([-5,24,-15],[10,8,5],fr,'r',{'north':visor(gl,fr,'mercury',10)}); h.cube([-5.6,31.4,-15.6],[11.2,2,6],tr,'r'); h.cube([-5.6,22.8,-15.6],[11.2,2,6],tr,'r')
    for q in(-1,1):
        a=m.bone('right_arm' if q<0 else 'left_arm','body',(q*20,30,0)); x=mir(q); tube(a,(q*13,30,2),(q*24,32,0),1.6,tr); a.cube([x(23,3),18,-5],[3,24,10],pl,'r'); a.cube([x(25.8,.8),19.4,-4],[.8,21,8],'ice','*b'); a.cube([x(22.6,4),41,-5.6],[4,2,11.2],tr,'r'); a.cube([x(22.6,4),17,-5.6],[4,2,11.2],tr,'r')   # mirrors
    m.build(); return m
def hopper():
    pl,tr,fr,cl,gl,tl=P['moon']; m=Model('moon_hopper',128); m.bone('root'); b=m.bone('body','root',(0,9,0))
    b.cube([-4,8,-6],[8,5,11],pl,'r'); b.cube([-4.6,12,-5.6],[9.2,1.6,10],tr,'r'); b.cube([-3,7,-5],[6,1.6,9],fr,'l'); b.cube([-2,13.4,-3],[4,1.6,6],gl,'*'); 
    h=m.bone('head','body',(0,11,-6)); h.cube([-3.4,8.6,-10.4],[6.8,5,4.6],fr,'r',{'north':visor(gl,fr,'moon',7)}); h.cube([-3.8,13,-10.8],[7.6,1.4,5],tr,'r')
    for q in(-1,1): h.cube([mir(q)(2,.8),14,-8],[.8,5,.8],'steel','b',rot=[14,0,-q*18]); h.cube([mir(q)(3.1,1.4),18.4,-7.4],[1.4,1.4,1.4],gl,'*')
    for n,q,z in(('leg_rf',-1,-4),('leg_lf',1,-4)): l=m.bone(n,'body',(q*4,9,z)); tube(l,(q*4,9,z),(q*7,5,z-1),.9,fr); tube(l,(q*7,5.4,z-1),(q*7.6,.6,z-2),.8,tl)
    for n,q in(('leg_rb',-1),('leg_lb',1)):
        l=m.bone(n,'body',(q*4.4,10,3)); tube(l,(q*4.6,10,3),(q*7.4,16,9),1.5,pl); l.cube([q*7.4-1.7,14.6,7.4],[3.4,3.4,3.4],tr,'r'); tube(l,(q*7.4,15.6,9),(q*8,1,4),1.1,tl); l.cube([q*8-1.4,0,-.4],[2.8,1.4,6],fr,'b')
    m.build(); return m
def burrower():
    pl,tr,fr,cl,gl,tl=P['mars']; m=Model('dust_burrower',128); m.bone('root'); b=m.bone('body','root',(0,6,0))
    b.cube([-5,3,-5],[10,6,12],fr,'l')
    for i in range(3): b.cube([-6+i*.7,7.4-i*.5,-5+i*4],[12-i*1.4,3.4,4.6],pl,'r'); b.cube([-6.4+i*.7,10.2-i*.5,-5.2+i*4],[12.8-i*1.4,1,2],tr,'b')
    h=m.bone('head','body',(0,6,-5)); h.cube([-4,3.6,-9],[8,5.4,4.6],fr,'r',{'north':visor(gl,fr,'mars',8)}); h.cube([-4.4,8.4,-9.4],[8.8,1.6,5],tr,'r')
    for n,q in(('right_arm',-1),('left_arm',1)):
        a=m.bone(n,'body',(q*5,5,-4)); a.cube([mir(q)(4.6,3.4),3.4,-8],[3.4,3.6,5],pl,'r')
        for i in range(3): a.cube([mir(q)(4.8+i*1.1,.8),1.4,-13+i*.8],[.8,3.4,5],tl,'b',rot=[18,0,0])
    for i,z in enumerate((-1,3,6.4)):
        for q in(-1,1): l=m.bone(f'leg_{"r" if q<0 else "l"}{i}','body',(q*5,5,z)); tube(l,(q*4.6,5,z),(q*8,5.6,z+1),.8,fr); tube(l,(q*8,5.8,z+1),(q*9,.4,z+1.6),.7,tl)
    crystals(b,[0,10,4],gl,1.1,6); m.build(); return m
def spitter():
    pl,tr,fr,cl,gl,tl=P['venus']; m=Model('acid_spitter',128); m.bone('root'); b=m.bone('body','root',(0,8,0))
    b.cube([-5,7,-5],[10,9,10],pl,'r'); b.cube([-5.6,8.6,-5.6],[11.2,1.6,11.2],tr,'r'); b.cube([-5.6,14.6,-5.6],[11.2,2,11.2],tr,'r'); b.cube([-4,16.4,-4],[8,1.2,8],gl,'*'); b.cube([-3.6,10.4,-5.6],[7.2,4,1.2],fr,'',{'north':visor(gl,fr,'venus',8)})
    for q,z in((-1,1),(1,3),(0,-2)): b.cube([q*2-.8,17.4,z-.8],[1.6,1.6,1.6],gl,'*')
    h=m.bone('head','body',(0,15,2)); tube(h,(0,14,4.6),(0,21,2),1.5,tr); tube(h,(0,21,2.6),(0,22,-7),1.7,fr); h.cube([-2.8,19.4,-10],[5.6,5.6,3.4],tr,'r'); h.cube([-1.4,20.8,-10.8],[2.8,2.8,1.2],gl,'*')
    for i in range(3):
        a=math.radians(90+i*120); l=m.bone(f'leg{i}','body',(math.cos(a)*4,8,math.sin(a)*4)); tube(l,(math.cos(a)*4,8.6,math.sin(a)*4),(math.cos(a)*9,9.6,math.sin(a)*9),1,fr); tube(l,(math.cos(a)*9,10,math.sin(a)*9),(math.cos(a)*10.4,.4,math.sin(a)*10.4),.9,tl); l.cube([math.cos(a)*9-1.3,8.6,math.sin(a)*9-1.3],[2.6,2.6,2.6],tr,'r')
    m.build(); return m
def drone():
    pl,tr,fr,cl,gl,tl=P['mercury']; m=Model('glare_drone',128); m.bone('root'); b=m.bone('body','root',(0,14,0))
    b.cube([-3.6,10.4,-3.6],[7.2,7.2,7.2],pl,'r'); b.cube([-4.2,16.6,-4.2],[8.4,1.6,8.4],tr,'r'); b.cube([-4.2,9.8,-4.2],[8.4,1.6,8.4],tr,'r'); b.cube([-2.6,11.4,-5],[5.2,5.2,1.8],tr,'r'); b.cube([-1.8,12.2,-5.6],[3.6,3.6,1.2],gl,'*'); b.cube([-1.4,7,-1.4],[2.8,3,2.8],gl,'*'); b.cube([-.6,18,-.6],[1.2,4,1.2],tr,'b')
    r=m.bone('ring','body',(0,14,0))
    for i in range(12): r.cube([-2,13.4,-8.6],[4,1.2,1.4],tr if i%3 else gl,'b' if i%3 else '*b',rot=[0,i*30,0],pivot=[0,14,0])
    for n,q in(('right_arm',-1),('left_arm',1)):
        a=m.bone(n,'body',(q*4,14,0)); x=mir(q); tube(a,(q*4,14,0),(q*8.6,15,2),.7,fr); a.cube([x(8,1),9,-3],[1,12,8],pl,'r',rot=[0,q*-16,0]); a.cube([x(7.6,.5),10,-2],[.5,10,6],gl,'*b',rot=[0,q*-16,0],pivot=[q*8.5,15,1])
    m.build(); return m
KINDS=dict(null_strider=strider,dune_devourer=devourer,caustic_brewer=brewer,helios_engine=helios,moon_hopper=hopper,dust_burrower=burrower,acid_spitter=spitter,glare_drone=drone)
Z=[0,0,0]
def pos(*kv): return {'position':K(*kv)}
def r_(*kv): return {'rotation':K(*kv)}
def both(r,p): return {'rotation':K(*r),'position':K(*p)}
def anims(id):
    A={}
    def put(n,L,bones,loop=False): A[f'animation.{id}.{n}']={'loop':loop,'animation_length':L,'bones':bones}
    def turn(L,**k): return {b:r_((0,Z),(L,v)) for b,v in k.items()}
    if id=='null_strider':
        legs=('leg_rf','leg_lb','leg_lf','leg_rb'); sg=lambda n:1 if n[4]=='l' else -1
        orb=lambda L,n:turn(L,core=[0,180*n,0],ring=[360*n/2 if n%2==0 else 0,360*n,0])
        put('idle',4,{'body':pos((0,Z),(2,[0,-1.4,0]),(4,Z)),'head':r_((0,[0,-8,0]),(2,[4,8,0]),(4,[0,-8,0])),**orb(4,2)},True)
        put('walk',1.2,{**{n:r_((0,[0,14 if i<2 else -14,0]),(.3,[0,0,sg(n)*(16 if i<2 else 0)]),(.6,[0,-14 if i<2 else 14,0]),(.9,[0,0,sg(n)*(0 if i<2 else 16)]),(1.2,[0,14 if i<2 else -14,0])) for i,n in enumerate(legs)},'body':pos((0,Z),(.3,[0,1.6,0]),(.6,Z),(.9,[0,1.6,0]),(1.2,Z)),**orb(1.2,2)},True)
        put('attack_melee',.9,{'leg_rf':r_((0,Z),(.35,[-60,0,-34]),(.55,[26,0,-6]),(.9,Z)),'body':r_((0,Z),(.35,[-10,8,0]),(.55,[10,-6,0]),(.9,Z))})
        put('attack_special',2,{'body':pos((0,Z),(1.2,[0,8,0]),(1.4,[0,-12,0]),(2,Z)),**{n:r_((0,Z),(1.2,[0,0,sg(n)*-10]),(1.4,[0,0,sg(n)*24]),(2,Z)) for n in legs},**orb(2,6),'core':{'rotation':K((0,Z),(2,[0,1080,0])),'scale':K((0,[1,1,1]),(1.2,[1.7,1.7,1.7]),(1.4,[.6,.6,.6]),(2,[1,1,1]))}})
        put('attack_special_2',1.8,{'body':r_((0,Z),(.8,[-22,0,0]),(1.2,[-24,0,0]),(1.8,Z)),'leg_rf':r_((0,Z),(.8,[-50,0,-30]),(1.2,[-50,0,-30]),(1.4,[10,0,0]),(1.8,Z)),'leg_lf':r_((0,Z),(.8,[-50,0,30]),(1.2,[-50,0,30]),(1.4,[10,0,0]),(1.8,Z)),**orb(1.8,4)})
        put('attack_special_3',2.4,{'body':pos((0,Z),(.6,[0,-14,0]),(.8,[0,26,0]),(1.7,[0,30,0]),(1.9,[0,-10,0]),(2.4,Z)),**{n:r_((0,Z),(.6,[0,0,sg(n)*30]),(.8,[0,0,sg(n)*-26]),(1.7,[0,0,sg(n)*-20]),(1.9,[0,0,sg(n)*26]),(2.4,Z)) for n in legs},**orb(2.4,4)})
        put('death',1.8,{'body':both(((0,Z),(.6,[0,0,10]),(1.8,[12,0,24])),((0,Z),(.6,[0,-8,0]),(1.2,[0,-24,0]),(1.8,[0,-26,0]))),**{n:r_((0,Z),(1.2,[0,0,sg(n)*46])) for n in legs},'core':{'scale':K((0,[1,1,1]),(.5,[2.2,2.2,2.2]),(.8,[0,0,0]))}})
    elif id=='dune_devourer':
        spin=lambda L,n:turn(L,drill_bit=[0,0,360*n]); jaws=lambda L,o:{'jaw_r':r_((0,Z),(L*.4,[0,-o,0]),(L,Z)),'jaw_l':r_((0,Z),(L*.4,[0,o,0]),(L,Z)),'jaw_t':r_((0,Z),(L*.4,[o,0,0]),(L,Z))}
        put('idle',3.2,{'neck1':r_((0,[-4,-6,0]),(1.6,[2,6,0]),(3.2,[-4,-6,0])),'neck2':r_((0,[4,-8,0]),(1.6,[-2,8,0]),(3.2,[4,-8,0])),'head':r_((0,[0,-6,0]),(1.6,[4,6,0]),(3.2,[0,-6,0])),**jaws(3.2,14),**spin(3.2,2)},True)
        put('walk',1.2,{'body':both(((0,[0,-6,0]),(.6,[0,6,0]),(1.2,[0,-6,0])),((0,[0,-3,0]),(.3,[0,-1,0]),(.6,[0,-3,0]),(.9,[0,-1,0]),(1.2,[0,-3,0]))),'neck1':r_((0,[14,9,0]),(.6,[14,-9,0]),(1.2,[14,9,0])),'neck2':r_((0,[6,9,0]),(.6,[6,-9,0]),(1.2,[6,9,0])),'head':r_((0,[-12,0,0]),(1.2,[-12,0,0])),**spin(1.2,3)},True)
        put('attack_melee',.9,{'neck1':r_((0,Z),(.35,[-20,0,0]),(.55,[34,0,0]),(.9,Z)),'neck2':r_((0,Z),(.35,[-18,0,0]),(.55,[26,0,0]),(.9,Z)),**jaws(.9,34),**spin(.9,6)})
        put('attack_special',2.6,{'neck1':r_((0,Z),(.5,[-30,0,0]),(.9,[50,0,0]),(1.2,[0,0,0]),(2.6,Z)),'body':pos((0,Z),(.6,Z),(1.1,[0,-52,0]),(2,[0,-56,0]),(2.2,[0,10,0]),(2.6,Z)),**jaws(2.6,40),**spin(2.6,16)})       # dives and comes up again
        put('attack_special_2',1.6,{'neck1':r_((0,Z),(.6,[-26,0,0]),(1.2,[-20,0,0]),(1.6,Z)),'neck2':r_((0,Z),(.6,[-14,0,0]),(.8,[20,-30,0]),(1.2,[20,30,0]),(1.6,Z)),**jaws(1.6,46),**spin(1.6,10)})
        put('attack_special_3',2,{'neck1':r_((0,Z),(.7,[0,-50,20]),(1.1,[0,60,-20]),(2,Z)),'neck2':r_((0,Z),(.7,[0,-40,10]),(1.1,[0,46,-10]),(2,Z)),'body':r_((0,Z),(.7,[0,-30,0]),(1.1,[0,330,0]),(2,[0,360,0])),**spin(2,10)})
        put('death',1.6,{'neck1':r_((0,Z),(.5,[-34,0,20]),(1.2,[76,0,30])),'neck2':r_((0,Z),(.5,[-20,0,0]),(1.2,[20,0,20])),'body':pos((0,Z),(1,Z),(1.6,[0,-10,0]))})
    elif id=='caustic_brewer':
        put('idle',3,{'body':pos((0,Z),(1.5,[0,.8,0]),(3,Z)),'head':r_((0,[0,-7,0]),(1.5,[3,7,0]),(3,[0,-7,0])),'right_arm':{'rotation':swing(3,4,2)},'left_arm':{'rotation':swing(3,-4,-2)}},True)
        s=1.4; put('walk',s,{'body':both(((0,[3,0,-4]),(s/2,[3,0,4]),(s,[3,0,-4])),((0,Z),(s/4,[0,1.2,0]),(s/2,Z),(s*3/4,[0,1.2,0]),(s,Z))),'right_leg':{'rotation':swing(s,22)},'left_leg':{'rotation':swing(s,-22)},'right_arm':{'rotation':swing(s,-16)},'left_arm':{'rotation':swing(s,16)}},True)
        put('attack_melee',.9,{'right_arm':r_((0,Z),(.3,[-130,0,10]),(.55,[-20,0,-10]),(.9,Z)),'body':r_((0,Z),(.3,[-8,14,0]),(.55,[12,-18,0]),(.9,Z))})
        put('attack_special',1.8,{'left_arm':r_((0,Z),(.7,[-190,0,-10]),(1,[-200,0,-10]),(1.2,[-40,0,10]),(1.8,Z)),'body':r_((0,Z),(.7,[-12,-20,0]),(1,[-14,-24,0]),(1.2,[18,20,0]),(1.8,Z))})     # throws
        put('attack_special_2',2.2,{'right_arm':r_((0,Z),(.6,[-84,30,0]),(1,[-84,40,0]),(1.8,[-84,-50,0]),(2.2,Z)),'body':r_((0,Z),(.6,[4,24,0]),(1,[4,30,0]),(1.8,[4,-34,0]),(2.2,Z))})              # sprays
        put('attack_special_3',2.4,{'body':both(((0,Z),(1.2,[-22,0,0]),(1.5,[26,0,0]),(2.4,Z)),((0,Z),(1.2,[0,4,0]),(1.5,[0,-3,0]),(2.4,Z))),'right_arm':r_((0,Z),(1.2,[-150,0,40]),(1.5,[-30,0,30]),(2.4,Z)),'left_arm':r_((0,Z),(1.2,[-150,0,-40]),(1.5,[-30,0,-30]),(2.4,Z))})
        put('death',1.3,{'root':both(((0,Z),(.5,[-12,0,0]),(1.3,[86,0,6])),((0,Z),(1.3,[0,-3,0])))})
    elif id=='helios_engine':
        rings=lambda L,n:turn(L,ring1=[360*n,0,0],ring2=[0,0,-360*n],ring3=[0,360*n,0],core=[0,-360*n,0])
        up=[0,4,0]
        put('idle',6,{'body':pos((0,up),(3,[0,8,0]),(6,up)),'right_arm':{'rotation':K((0,[0,-6,4]),(3,[0,6,-4]),(6,[0,-6,4]))},'left_arm':{'rotation':K((0,[0,6,-4]),(3,[0,-6,4]),(6,[0,6,-4]))},**rings(6,1)},True)
        put('walk',3,{'body':both(((0,[12,0,0]),(3,[12,0,0])),((0,up),(1.5,[0,7,0]),(3,up))),**rings(3,1)},True)
        put('attack_melee',.8,{**turn(.8,ring3=[0,720,0]),'body':both(((0,Z),(.3,[-14,0,0]),(.5,[20,0,0]),(.8,Z)),((0,up),(.3,[0,8,4]),(.5,[0,2,-8]),(.8,up)))})
        put('attack_special',2.4,{'right_arm':r_((0,Z),(.8,[0,-50,30]),(2,[0,-50,30]),(2.4,Z)),'left_arm':r_((0,Z),(.8,[0,50,-30]),(2,[0,50,-30]),(2.4,Z)),**rings(2.4,3),'core':{'scale':K((0,[1,1,1]),(1.2,[1.35,1.35,1.35]),(2.4,[1,1,1]))},'body':pos((0,up),(1.2,[0,12,0]),(2.4,up))})
        put('attack_special_2',2,{'body':both(((0,Z),(2,[0,360,0])),((0,up),(1,[0,2,0]),(2,up))),**turn(2,ring1=[1080,0,0],ring2=[0,0,-1080])})
        put('attack_special_3',3,{'body':pos((0,up),(1.8,[0,26,0]),(2.2,[0,-6,0]),(3,up)),**rings(3,6),'core':{'scale':K((0,[1,1,1]),(1.8,[2,2,2]),(2.2,[.7,.7,.7]),(3,[1,1,1]))}})
        put('death',1.8,{**{n:{'scale':K((0,[1,1,1]),(.8,[1.5,1.5,1.5]),(1.8,[.2,.2,.2])),'rotation':K((0,Z),(1.8,v))} for n,v in (('ring1',[900,0,0]),('ring2',[0,0,700]),('ring3',[0,800,0]))},'core':{'scale':K((0,[1,1,1]),(.8,[2.4,2.4,2.4]),(1.2,[0,0,0]))},'body':pos((0,up),(1.8,[0,-22,0]))})
    elif id=='moon_hopper':
        put('idle',2,{'body':pos((0,Z),(1,[0,-.8,0]),(2,Z)),'head':r_((0,[0,-10,0]),(1,[0,10,0]),(2,[0,-10,0]))},True)
        put('walk',.7,{'body':both(((0,Z),(.2,[-12,0,0]),(.5,[10,0,0]),(.7,Z)),((0,Z),(.35,[0,5,0]),(.7,Z))),'leg_rb':r_((0,Z),(.2,[40,0,0]),(.5,[-14,0,0]),(.7,Z)),'leg_lb':r_((0,Z),(.2,[40,0,0]),(.5,[-14,0,0]),(.7,Z)),'leg_rf':{'rotation':swing(.7,20)},'leg_lf':{'rotation':swing(.7,20)}},True)
        hit={'body':both(((0,Z),(.25,[16,0,0]),(.45,[-20,0,0]),(.8,Z)),((0,Z),(.25,[0,-3,0]),(.45,[0,5,-4]),(.8,Z))),'leg_rb':r_((0,Z),(.25,[-24,0,0]),(.45,[56,0,0]),(.8,Z)),'leg_lb':r_((0,Z),(.25,[-24,0,0]),(.45,[56,0,0]),(.8,Z))}
        put('attack_melee',.8,hit); put('attack_special',.8,hit)
        put('death',.8,{'root':both(((0,Z),(.8,[0,0,170])),((0,Z),(.4,[0,7,0]),(.8,[0,12,0])))})
    elif id=='dust_burrower':
        L=['leg_r0','leg_l1','leg_r2','leg_l0','leg_r1','leg_l2']
        put('idle',1.8,{'body':pos((0,Z),(.9,[0,.5,0]),(1.8,Z)),'right_arm':{'rotation':swing(1.8,6)},'left_arm':{'rotation':swing(1.8,-6)}},True)
        put('walk',.4,{**{n:r_((0,[0,18 if i<3 else -18,0]),(.2,[0,-18 if i<3 else 18,0]),(.4,[0,18 if i<3 else -18,0])) for i,n in enumerate(L)},'body':r_((0,[0,0,2]),(.2,[0,0,-2]),(.4,[0,0,2]))},True)
        put('attack_melee',.6,{'right_arm':r_((0,Z),(.2,[-70,20,0]),(.35,[20,-10,0]),(.6,Z)),'left_arm':r_((0,Z),(.25,[-70,-20,0]),(.4,[20,10,0]),(.6,Z)),'body':r_((0,Z),(.2,[-16,0,0]),(.4,[8,0,0]),(.6,Z))})
        put('attack_special',2,{'body':both(((0,Z),(.3,[30,0,0]),(.5,[40,0,0]),(1.5,[-50,0,0]),(1.7,[-40,0,0]),(2,Z)),((0,Z),(.5,[0,-16,0]),(1.4,[0,-16,0]),(1.6,[0,8,0]),(2,Z))),'right_arm':r_((0,Z),(.25,[-60,0,0]),(.5,[30,0,0]),(2,Z)),'left_arm':r_((0,Z),(.25,[30,0,0]),(.5,[-60,0,0]),(2,Z))})
        put('death',.8,{'root':both(((0,Z),(.8,[0,0,180])),((0,Z),(.4,[0,8,0]),(.8,[0,10,0])))})
    elif id=='acid_spitter':
        put('idle',2,{'body':pos((0,Z),(1,[0,.6,0]),(2,Z)),'head':r_((0,[0,-14,0]),(1,[4,14,0]),(2,[0,-14,0]))},True)
        put('walk',.9,{**{f'leg{i}':r_((i*.3,[0,0,0]),(min(.9,i*.3+.15),[-14,14,0]),(min(.9,i*.3+.3),Z)) for i in range(3)},'body':both(((0,[0,0,3]),(.45,[0,0,-3]),(.9,[0,0,3])),((0,Z),(.45,[0,1,0]),(.9,Z)))},True)
        spit={'head':both(((0,Z),(.4,[-34,0,0]),(.55,[16,0,0]),(.9,Z)),((0,Z),(.4,[0,1,3]),(.55,[0,0,-2]),(.9,Z))),'body':{'scale':K((0,[1,1,1]),(.4,[1.15,.9,1.15]),(.55,[.9,1.1,.9]),(.9,[1,1,1]))}}
        put('attack_melee',.9,spit); put('attack_special',.9,spit)
        put('death',.8,{'body':{'scale':K((0,[1,1,1]),(.5,[1.5,1.3,1.5]),(.8,[1.2,.1,1.2])),'position':K((0,Z),(.8,[0,-6,0]))}})
    else:
        put('idle',3,{'body':pos((0,Z),(1.5,[0,1.8,0]),(3,Z)),'ring':r_((0,Z),(3,[0,360,0])),'right_arm':{'rotation':swing(3,0,6)},'left_arm':{'rotation':swing(3,0,-6)}},True)
        put('walk',1.4,{'body':both(((0,[14,0,0]),(1.4,[14,0,0])),((0,Z),(.7,[0,1.2,0]),(1.4,Z))),'ring':r_((0,Z),(1.4,[0,360,0]))},True)
        shot={'right_arm':r_((0,Z),(.5,[0,-44,0]),(1,[0,-44,0]),(1.3,Z)),'left_arm':r_((0,Z),(.5,[0,44,0]),(1,[0,44,0]),(1.3,Z)),'body':pos((0,Z),(1,[0,0,2]),(1.1,[0,0,5]),(1.3,Z)),'ring':r_((0,Z),(1.3,[0,1080,0]))}
        put('attack_melee',1.3,shot); put('attack_special',1.3,shot)
        put('death',.9,{'body':both(((0,Z),(.9,[120,80,60])),((0,Z),(.9,[0,-12,0])))})
    json.dump({'format_version':'1.8.0','animations':A},open(OUT+f'animations/entity/{id}.animation.json','w'))
if __name__=='__main__':
    sc=dict(null_strider=8.4,dune_devourer=9.4,caustic_brewer=9.6,helios_engine=9,moon_hopper=17,dust_burrower=18,acid_spitter=17,glare_drone=17)
    W=Image.new('RGB',(480*8,620*2))
    for i,(id,fn) in enumerate(KINDS.items()):
        m=fn(); anims(id)
        for j,y in enumerate((-28,150)): W.paste(m.preview(yaw=y,scale=sc[id]),(i*480,j*620))
    W.resize((1920,620)).save('/tmp/planet.png')
