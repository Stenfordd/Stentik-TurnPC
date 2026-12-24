"""3.3: three new mobs and three minibosses of the drill's defence, each in the colours of six places, with their animations."""
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from drill import *
import json, kit
kit.TURN=-1
def tube(b,p,q,r,mat,st='l'):
    """a straight box between two points"""
    x0,y0,z0=p; x1,y1,z1=q; L=math.dist(p,q); m=[(p[i]+q[i])/2 for i in range(3)]
    yaw=math.degrees(math.atan2(x1-x0,z1-z0)); pit=-math.degrees(math.asin((y1-y0)/L))
    b.cube([m[0]-r,m[1]-r,m[2]-L/2],[2*r,2*r,L],mat,st,rot=[pit,yaw,0],pivot=m)
def skitter(place):
    pl,tr,fr,cl,gl,tl=P[place]; m=Model('rift_skitter_'+place,128); m.bone('root'); b=m.bone('body','root',(0,7,0))
    b.cube([-4,5,-5],[8,4,9],fr,'l'); b.cube([-4.8,7,-4.6],[9.6,4,8.6],pl,'r'); b.cube([-4,10.6,-3.6],[8,1.6,6.6],tr,'r'); b.cube([-3,5.4,3.4],[6,5,3],pl,'r'); b.cube([-1.8,6.4,6],[3.6,3,1.2],gl,'*')
    crystals(b,[0,12,0],gl,1.5,3); crystals(b,[2.4,11.6,2.4],gl,1,9)
    h=m.bone('head','body',(0,7.6,-5)); h.cube([-3.2,5.2,-8],[6.4,5,3.6],fr,'r'); h.cube([-3.6,8.6,-8.4],[7.2,2,4.2],tr,'r')
    for q in(-1,1): h.cube([mir(q)(1.4,1.6),7.2,-8.6],[1.6,1.4,.8],gl,'*')
    d=m.bone('drill_bit','head',(0,6.4,-8)); cone(d,0,6.2,-7.6,[2.4,1.8,1.1,.6],[2.4,2.4,2.4,2],fr if fr!='black' else 'scorch',tl)
    for n,q,z in(('leg_rf',-1,-3),('leg_rb',-1,2.6),('leg_lf',1,-3),('leg_lb',1,2.6)):
        l=m.bone(n,'body',(q*4,8,z)); o=1.6 if z>0 else -1.6
        tube(l,(q*3.6,8,z),(q*9,12,z+o),1,fr); tube(l,(q*9,12.2,z+o),(q*12,.6,z+o*2),.8,tl); l.cube([q*9-1.3,11,z+o-1.3],[2.6,2.6,2.6],tr,'r')
    m.build(); return m
def bulwark(place):
    pl,tr,fr,cl,gl,tl=P[place]; m=Model('rift_bulwark_'+place,256); m.bone('root')
    for side,q in(('right',-1),('left',1)):
        l=m.bone(side+'_leg','root',(q*5,12,0)); x=mir(q)
        l.cube([x(2.4,5),5,-2.4],[5,8,5],fr,'l'); l.cube([x(1.8,6.2),7,-3.4],[6.2,4.4,6.8],pl,'r'); l.cube([x(1.4,7),0,-4.6],[7,4.6,8.6],pl,'r'); l.cube([x(1.2,7.4),0,-5.6],[7.4,1.8,2.4],tr)
    b=m.bone('body','root',(0,12,0))
    b.cube([-7,11.6,-4],[14,4,8],fr,'l'); b.cube([-8.4,15,-5],[16.8,12,10],pl,'r'); b.cube([-9,25.4,-5.6],[18,3,11.2],tr,'r'); b.cube([-7,17,4.6],[14,8,3],fr,'g')
    for q in(-1,1): b.cube([mir(q)(3,3),16,6.6],[3,11,3],fr,'l'); b.cube([mir(q)(3.4,2.2),27,7],[2.2,1,2.2],gl,'*')
    h=m.bone('head','body',(0,28,-1)); h.cube([-3.6,27.6,-5],[7.2,5.4,7],fr,'r'); h.cube([-4,28.6,-5.8],[8,3.8,2],pl,'',{'north':visor(gl,fr,place,8)}); h.cube([-4.2,32.4,-5.8],[8.4,1.8,8.4],pl,'r'); h.cube([-1,33.8,-5],[2,1.6,7],tr)
    r=m.bone('right_arm','body',(-10.5,24,0)); r.cube([-15,20.6,-4],[6.6,7,8],pl,'r'); r.cube([-15.4,26.6,-4.4],[7.4,1.8,8.8],tr,'r'); r.cube([-14,13,-2.4],[4.4,8,4.8],fr,'l'); r.cube([-14.8,8.6,-3.6],[6,5.6,7],pl,'r')
    r.cube([-13,9.6,-17],[2.4,2.4,14],tl,'l'); r.cube([-14.2,8.4,-19.4],[4.8,4.8,3],tr,'r'); r.cube([-13.2,9.4,-20.2],[2.8,2.8,1.2],gl,'*')
    l=m.bone('left_arm','body',(10.5,24,0)); l.cube([8.4,20.6,-4],[6.6,7,8],pl,'r'); l.cube([8,26.6,-4.4],[7.4,1.8,8.8],tr,'r'); l.cube([9.6,14,-6],[4.4,7.6,7],fr,'l'); l.cube([5,15,-10],[7,4,5],fr,'l')
    g='=33=....'
    rows=[]
    for y in range(30):
        row=''
        for x_ in range(22):
            dx,dy=abs(x_-10.5),abs(y-14.5); e=dx in(10.5,) or y in(0,29)
            row+='=' if e or dx==9.5 and y%4==1 else '5' if abs(dx+dy*.8-5)<.9 else '3' if abs(dx+dy*.8-7)<.8 else '#' if dx<1 and dy<2 else '.'
        rows.append(row)
    l.cube([-7,1,-12.6],[22,30,2.4],pl,'r',{'north':{'rows':rows,'key':{'=':(tr,3,False),'#':(gl,5,True),'5':(gl,4,True),'3':(tr,4,False)}}})
    l.cube([-8,29.4,-13.2],[24,3,3.6],tr,'r'); l.cube([-8,0,-13.2],[24,2.6,3.6],tr,'r'); l.cube([-8.4,2,-12.8],[2.2,28,3],tr,'r'); l.cube([14.2,2,-12.8],[2.2,28,3],tr,'r'); l.cube([2,31.6,-12.6],[4,3,2.4],tl,'b')
    extras(place,b,h,(11,28),(21,7.6),(34,4),1.0); m.build(); return m
def mender(place):
    pl,tr,fr,cl,gl,tl=P[place]; m=Model('rift_mender_'+place,128); m.bone('root'); b=m.bone('body','root',(0,16,0))
    b.cube([-4,12,-4],[8,8,8],pl,'r',{'north':visor(gl,fr,place,8)*1 if False else art(gl,fr,['--====--','-=3443=-','=345543=','=455554=','=455554=','=345543=','-=3443=-','--====--'])})
    b.cube([-4.8,18.6,-4.8],[9.6,2.2,9.6],tr,'r'); b.cube([-4.8,11.2,-4.8],[9.6,2,9.6],tr,'r'); b.cube([-3,20.6,-3],[6,2.4,6],pl,'r'); b.cube([-1,22.8,-1],[2,5,2],fr,'l'); b.cube([-1.6,27.4,-1.6],[3.2,3.2,3.2],gl,'*')
    b.cube([-2.6,8.6,-2.6],[5.2,3,5.2],fr,'l'); b.cube([-1.6,6.6,-1.6],[3.2,2.4,3.2],gl,'*')
    r=m.bone('ring','body',(0,16,0))
    for i in range(12):
        a=i*30; r.cube([-1.9,15.2,-9.4],[3.8,1.6,1.6],tr if i%3 else gl,'b' if i%3 else '*',rot=[0,a,0],pivot=[0,16,0])
    for n,q in(('right_arm',-1),('left_arm',1)):
        l=m.bone(n,'body',(q*4.6,15,0)); tube(l,(q*4.4,15,0),(q*7.6,11,-3),.9,fr); tube(l,(q*7.6,11,-3),(q*6,9.6,-9),.7,tl); l.cube([q*6-1.4,8.4,-10.6],[2.8,2.8,3],tr,'r'); l.cube([q*6-.5,9.2,-14],[1,1,3.6],gl,'*')
    if place in('end','wilds'): crystals(b,[0,20.6,3],gl,1,4)
    m.build(); return m
def borer(place):
    pl,tr,fr,cl,gl,tl=P[place]; m=Model('twin_borer_'+place,512); m.bone('root')
    for side,q in(('right',-1),('left',1)):   # a pair of tracks instead of feet
        l=m.bone(side+'_leg','root',(q*9,9,0)); x=mir(q)
        l.cube([x(5,8),1.4,-10],[8,7,20],'soot' if fr!='soot' else 'black','l'); l.cube([x(4.6,8.8),0,-8],[8.8,9.6,16],'black','l'); l.cube([x(4.4,9.2),7.6,-9.4],[9.2,2.4,18.8],pl,'r')
        for z in(-6.5,0,6.5): gear(l,(q*13.3,4.8,z),3,1,tr,axis='x',teeth=8)
    b=m.bone('body','root',(0,10,0))
    b.cube([-7,8,-7],[14,5,14],fr,'l'); b.cube([-10,12.4,-7.6],[20,13,15.6],pl,'r'); b.cube([-10.8,24,-8.4],[21.6,3,17],tr,'r'); b.cube([-8,26.6,-4],[16,5,11],pl,'r'); b.cube([-10.6,12,-8],[21.2,2,16.4],tr,'r')
    b.cube([-5,14.6,-9.2],[10,9,2],fr,'',{'north':art(gl,fr,['---====---','--=3443=--','-=345543=-','=34555543=','=45555554=','=34555543=','-=345543=-','--=3443=--','---====---'])})
    for q in(-1,1): x=mir(q); b.cube([x(4,3.6),30,4],[3.6,12,3.6],fr,'l'); b.cube([x(3.6,4.4),41.6,3.6],[4.4,2.2,4.4],tr,'r'); b.cube([x(4.6,2.4),43.4,4.6],[2.4,.8,2.4],gl,'*'); b.cube([x(6.6,1.8),14,-9],[1.8,10,1.8],tr,'l')
    b.cube([-7,15,7.6],[14,9,3.4],fr,'g')
    h=m.bone('head','body',(0,27,-5)); h.cube([-5,26.4,-10],[10,7,8],fr,'r'); h.cube([-5.4,28,-10.8],[10.8,4,2],pl,'r',{'north':visor(gl,fr,place,11)}); h.cube([-5.6,32.4,-10.8],[11.2,2.2,9.4],pl,'r'); h.cube([-6.8,28.6,-8],[2,3,3],gl,'*'); h.cube([4.8,28.6,-8],[2,3,3],gl,'*')
    for n,q in(('right_arm',-1),('left_arm',1)):
        x=mir(q); a=m.bone(n,'body',(q*14,22,0)); c=q*17
        a.cube([x(10,11),17.6,-6.4],[11,9.6,12.8],pl,'r'); a.cube([x(9.6,12),26.4,-7],[12,2.6,14],tr,'r'); a.cube([c-3.4,14.6,-10],[6.8,7,8],fr,'l'); a.cube([c-5,13,-13.6],[10,10,4.4],tr,'r'); a.cube([c-5.4,16.4,-6],[10.8,2.2,5],gl,'*')
        d=m.bone(n.split('_')[0]+'_bit',n,(c,18,-13)); cone(d,c,18,-13.6,[5.6,4.8,4,3.1,2.2,1.2],[4.4,4.2,4.2,4.2,4,3.8],fr if fr!='black' else 'obsid' if place=='end' else 'scorch',tl)
    extras(place,b,h,(14,28.6),(20,11),(34.4,5.4),1.35); m.build(); return m
def caller(place):
    pl,tr,fr,cl,gl,tl=P[place]; m=Model('rift_caller_'+place,512); m.bone('root'); b=m.bone('body','root',(0,20,0))
    for i,(w,y,h_) in enumerate(((13,10,8),(16,4,7),(19,-1,6))): b.cube([-w/2,y,-w*.36],[w,h_,w*.72],cl,'v'); b.cube([-w/2-.4,y,-w*.36-.4],[w+.8,1.2,w*.72+.8],tr,'b')
    b.cube([-5.4,17,-3.8],[10.8,6,7.6],fr,'l'); b.cube([-7,22,-4.6],[14,11,9.2],pl,'r'); b.cube([-7.8,31.6,-5.2],[15.6,2.6,10.4],tr,'r'); b.cube([-3,4,-7.2],[6,17,1],cl,'v'); b.cube([-3.4,20.6,-5.6],[6.8,1.8,1.4],tr,'r')
    b.cube([-3.5,24,-5.8],[7,7,1.6],fr,'',{'north':art(gl,fr,['--===--','-34443-','=45554=','=45554=','=45554=','-34443-','--===--'])})
    h=m.bone('head','body',(0,34,0)); h.cube([-3.8,34,-4],[7.6,8,8],'black',''); h.cube([-4.6,34.6,-4.6],[9.2,8.6,2.4],cl,'v',{'north':art(gl,'black',['.........','..#####..','.#######.','.#44#44#.','.#55#55#.','.#######.','..##5##..','...###...'])}); h.cube([-5,35,-3],[10,9,8.6],cl,'v'); h.cube([-4,43.6,-1.6],[8,2,6.6],cl); h.cube([-5.4,41.6,-5],[10.8,1.6,10],tr,'b')
    r=m.bone('right_arm','body',(-9,31,0)); r.cube([-13,27.6,-3.6],[6,6,7.2],pl,'r'); r.cube([-13.4,32.6,-4],[7,1.8,8],tr,'r'); r.cube([-12.4,19,-2.6],[4.4,9,5.2],cl,'v'); r.cube([-12.8,18,-3],[5.2,1.6,6],tr); r.cube([-11.6,15.6,-1.6],[3,3,3.2],fr)
    r.cube([-11,2,-1],[1.8,44,1.8],tl if tl!='gold' else 'gold','b')          # the staff with its ring and crystal
    for i in range(10): r.cube([-10.1-1.1,51.4,-.9],[2.2,1.4,1.8],tr,'b',rot=[0,0,i*36],pivot=[-10.1,47.4,0])
    for k in(0,45): r.cube([-11.7,45.8,-1.6],[3.2,3.2,3.2],gl,'*',rot=[45,k,0],pivot=[-10.1,47.4,0])
    l=m.bone('left_arm','body',(9,31,0)); l.cube([7,27.6,-3.6],[6,6,7.2],pl,'r'); l.cube([6.4,32.6,-4],[7,1.8,8],tr,'r'); l.cube([8,19,-2.6],[4.4,9,5.2],cl,'v'); l.cube([7.6,18,-3],[5.2,1.6,6],tr); l.cube([8.6,15.6,-1.6],[3,3,3.2],fr); l.cube([8.2,11.6,-1.8],[3.8,3.8,3.8],gl,'*',rot=[45,45,0])
    g=m.bone('ring','body',(0,26,0))
    for i in range(5):
        a=math.radians(i*72); x_,z_=math.cos(a)*17,math.sin(a)*17; g.cube([x_-1.4,22,z_-1.4],[2.8,6.6,2.8],gl,'*',rot=[12,45,0]); g.cube([x_-1.9,24.4,z_-1.9],[3.8,1.5,3.8],tr,'b',rot=[12,45,0],pivot=[x_,25.3,z_])
    extras(place,b,h,(10,34),(27,5.2),(45,4.6),1.15); m.build(); return m
def colossus(place):
    pl,tr,fr,cl,gl,tl=P[place]; m=Model('core_colossus_'+place,512); m.bone('root')
    for side,q in(('right',-1),('left',1)):
        l=m.bone(side+'_leg','root',(q*7,18,0)); x=mir(q)
        l.cube([x(3.4,7.4),8,-3.8],[7.4,11,7.6],fr,'l'); l.cube([x(2.6,9),10.6,-5],[9,7,10],pl,'r'); l.cube([x(1.8,10.6),0,-6.6],[10.6,8.6,13],pl,'r'); l.cube([x(1.4,11.4),0,-8],[11.4,3,4],tr,'r'); l.cube([x(4.4,5.4),6,-7],[5.4,1.4,1],gl,'*')
    b=m.bone('body','root',(0,18,0))
    b.cube([-8,17,-5],[16,7,10],fr,'l'); b.cube([-12,23,6],[24,17,4],pl,'r')                       # an open rib cage around a burning core
    for q in(-1,1):
        x=mir(q); b.cube([x(8.6,5.4),23,-7.6],[5.4,17,14],pl,'r'); b.cube([x(4.4,4.6),23,-8.4],[4.6,3,3],tr,'r'); b.cube([x(4.4,4.6),28.6,-8.8],[4.6,2.6,3],tr,'r'); b.cube([x(4.4,4.6),34.2,-8.4],[4.6,3,3],tr,'r'); b.cube([x(2,3.2),39.6,5],[3.2,9,3.2],fr,'l'); b.cube([x(2.4,2.4),48.4,5.4],[2.4,.8,2.4],gl,'*')
    b.cube([-14.6,38.6,-8.4],[29.2,5,16.8],tr,'r'); b.cube([-9,21.6,-7],[18,2.6,13],tr,'r')
    c=m.bone('core','body',(0,31,-1))
    for k in(0,45): c.cube([-5,26,-6],[10,10,10],gl,'*',rot=[k,k,0],pivot=[0,31,-1])
    c.cube([-6,30,-7],[12,2,12],fr,'l',rot=[0,0,24],pivot=[0,31,-1])
    h=m.bone('head','body',(0,42,-3)); h.cube([-5,41.6,-9.6],[10,7,8],fr,'r'); h.cube([-5.6,43,-10.4],[11.2,4,2.4],pl,'r',{'north':visor(gl,fr,place,12)}); h.cube([-5.8,47.4,-10.4],[11.6,2.4,9.6],pl,'r'); h.cube([-4.6,40.6,-10.2],[9.2,2.4,2],tr,'v')
    for n,q in(('right_arm',-1),('left_arm',1)):
        x=mir(q); a=m.bone(n,'body',(q*18,38,0)); a.cube([x(14,12),31.6,-7],[12,11,14],pl,'r'); a.cube([x(13.4,13.2),41.6,-7.6],[13.2,3,15.2],tr,'r'); a.cube([x(16,7.6),20.6,-4],[7.6,11.6,8],fr,'l'); a.cube([x(14.4,11),14,-6],[11,8,12],pl,'r'); a.cube([x(14,12),20.6,-6.6],[12,2.2,13.2],tr,'r')
        a.cube([x(14,12),4,-7.4],[12,10.6,14],pl,'r'); a.cube([x(13.6,12.8),6.4,-8.4],[12.8,5.6,2.4],tr,'r'); a.cube([x(18,3.8),15.6,-6.8],[3.8,3.8,1],gl,'*'); a.cube([x(25.6,1),6,-4],[1,6,8],gl,'*')
    extras(place,b,h,(20,44.6),(31,10),(49.8,5.6),1.6); m.build(); return m
KINDS=dict(rift_skitter=skitter,rift_bulwark=bulwark,rift_mender=mender,twin_borer=borer,rift_caller=caller,core_colossus=colossus)
# ------------------------------------------------------------------ animations
def K(*kv): return {f'{t:g}' if '.' in f'{t:g}' else f'{t:.1f}':v for t,v in kv}
def rot(**k): return {b:{'rotation':v} for b,v in k.items()}
def swing(t,a,x=0): return K((0,[a,0,x]),(t/2,[-a,0,x]),(t,[a,0,x]))
def anim(id):
    A={}
    def put(n,L,bones,loop=False): A[f'animation.{id}.{n}']={'loop':loop,'animation_length':L,'bones':bones}
    dead={'root':{'rotation':K((0,[0,0,0]),(.45,[14,0,0]),(1.1,[86,0,8])),'position':K((0,[0,0,0]),(1.1,[0,-3,0]))}}
    if id=='rift_skitter':
        legs=('leg_rf','leg_lb','leg_lf','leg_rb')
        put('idle',1.6,{'body':{'position':K((0,[0,0,0]),(.8,[0,.6,0]),(1.6,[0,0,0]))},'drill_bit':{'rotation':K((0,[0,0,0]),(1.6,[0,0,360]))}},True)
        put('walk',.4,{**{n:{'rotation':K((0,[0,26*(1 if i<2 else -1),0]),(.1,[0,0,14 if n[4]=='l' else -14] if i<2 else [0,0,0]),(.2,[0,-26*(1 if i<2 else -1),0]),(.3,[0,0,0] if i<2 else [0,0,14 if n[4]=='l' else -14]),(.4,[0,26*(1 if i<2 else -1),0]))} for i,n in enumerate(legs)},'body':{'position':K((0,[0,0,0]),(.1,[0,.8,0]),(.2,[0,0,0]),(.3,[0,.8,0]),(.4,[0,0,0]))},'drill_bit':{'rotation':K((0,[0,0,0]),(.4,[0,0,360]))}},True)
        hit={'body':{'rotation':K((0,[0,0,0]),(.15,[-24,0,0]),(.3,[16,0,0]),(.5,[0,0,0])),'position':K((0,[0,0,0]),(.15,[0,1,3]),(.3,[0,1,-6]),(.5,[0,0,0]))},'drill_bit':{'rotation':K((0,[0,0,0]),(.5,[0,0,1080]))}}
        put('attack_melee',.5,hit); put('attack_special',.5,hit)
        put('death',.8,{'root':{'rotation':K((0,[0,0,0]),(.4,[0,0,120]),(.8,[0,0,180])),'position':K((0,[0,0,0]),(.4,[0,9,0]),(.8,[0,12,0]))},**{n:{'rotation':K((0,[0,0,0]),(.8,[0,0,-34 if n[4]=='l' else 34]))} for n in legs}})
    elif id=='rift_mender':
        put('idle',3,{'body':{'position':K((0,[0,0,0]),(1.5,[0,1.6,0]),(3,[0,0,0]))},'ring':{'rotation':K((0,[0,0,0]),(3,[0,360,0]))},'right_arm':{'rotation':swing(3,8)},'left_arm':{'rotation':swing(3,-8)}},True)
        put('walk',1.2,{'body':{'rotation':K((0,[14,0,0]),(1.2,[14,0,0])),'position':K((0,[0,0,0]),(.6,[0,1.2,0]),(1.2,[0,0,0]))},'ring':{'rotation':K((0,[0,0,0]),(1.2,[0,360,0]))}},True)
        cast={'ring':{'rotation':K((0,[0,0,0]),(1,[0,720,0])),'scale':K((0,[1,1,1]),(.4,[1.5,1.5,1.5]),(1,[1,1,1]))},'right_arm':{'rotation':K((0,[0,0,0]),(.4,[-50,0,0]),(1,[0,0,0]))},'left_arm':{'rotation':K((0,[0,0,0]),(.4,[-50,0,0]),(1,[0,0,0]))},'body':{'scale':K((0,[1,1,1]),(.4,[1.15,1.15,1.15]),(1,[1,1,1]))}}
        put('attack_melee',1,cast); put('attack_special',1,cast)
        put('death',.9,{'body':{'rotation':K((0,[0,0,0]),(.9,[60,200,40])),'position':K((0,[0,0,0]),(.9,[0,-12,0]))},'ring':{'scale':K((0,[1,1,1]),(.5,[1.8,.2,1.8]),(.9,[0,0,0]))}})
    elif id=='rift_caller':
        put('idle',4,{'body':{'position':K((0,[0,3,0]),(2,[0,5,0]),(4,[0,3,0]))},'ring':{'rotation':K((0,[0,0,0]),(4,[0,360,0]))},'right_arm':{'rotation':swing(4,4)},'left_arm':{'rotation':K((0,[-14,0,-10]),(2,[-22,0,-14]),(4,[-14,0,-10]))}},True)
        put('walk',2,{'body':{'position':K((0,[0,3,0]),(1,[0,4.4,0]),(2,[0,3,0])),'rotation':K((0,[10,0,0]),(2,[10,0,0]))},'ring':{'rotation':K((0,[0,0,0]),(2,[0,360,0]))}},True)
        put('attack_melee',.8,{'right_arm':{'rotation':K((0,[0,0,0]),(.3,[-110,0,0]),(.5,[-20,0,0]),(.8,[0,0,0]))},'body':{'position':K((0,[0,3,0]),(.8,[0,3,0]))}})
        put('attack_special',1.8,{'right_arm':{'rotation':K((0,[0,0,0]),(.4,[-24,0,14]),(1.3,[-30,0,18]),(1.8,[0,0,0])),'position':K((0,[0,0,0]),(.5,[0,6,0]),(1.2,[0,7,0]),(1.4,[0,-1,0]),(1.8,[0,0,0]))},'left_arm':{'rotation':K((0,[0,0,0]),(.4,[-150,0,-20]),(1.3,[-160,0,-24]),(1.8,[0,0,0]))},'ring':{'rotation':K((0,[0,0,0]),(1.8,[0,1080,0])),'scale':K((0,[1,1,1]),(1.2,[1.35,1,1.35]),(1.8,[1,1,1]))},'body':{'position':K((0,[0,3,0]),(1.2,[0,10,0]),(1.4,[0,3,0]),(1.8,[0,3,0]))}})
        put('death',1.6,{'body':{'position':K((0,[0,3,0]),(.6,[0,8,0]),(1.6,[0,-14,0])),'rotation':K((0,[0,0,0]),(.6,[-20,0,0]),(1.6,[74,0,0]))},'ring':{'scale':K((0,[1,1,1]),(.6,[2,1,2]),(1,[0,0,0]))}})
    else:
        big=id!='rift_bulwark'; s=1.4 if big else 1.0; bits=id=='twin_borer'; st=(7 if bits else 20)
        spin=lambda L,n:{k:{'rotation':K((0,[0,0,0]),(L,[0,0,360*n]))} for k in('right_bit','left_bit')} if bits else {'core':{'rotation':K((0,[0,0,0]),(L,[0,360*max(1,n//2),0]))}} if id=='core_colossus' else {}
        put('idle',2.8,{'body':{'position':K((0,[0,0,0]),(1.4,[0,.6,0]),(2.8,[0,0,0]))},'head':{'rotation':K((0,[0,-6,0]),(1.4,[3,6,0]),(2.8,[0,-6,0]))},'right_arm':{'rotation':swing(2.8,3,2)},'left_arm':{'rotation':swing(2.8,-3,-2) if big else K((0,[0,0,0]),(2.8,[0,0,0]))},**spin(2.8,1)},True)
        leg=lambda a:{'rotation':swing(s,a)} if not bits else {'position':K((0,[0,0,a/8]),(s/4,[0,.5,0]),(s/2,[0,0,-a/8]),(s*3/4,[0,.5,0]),(s,[0,0,a/8]))}
        put('walk',s,{'body':{'position':K((0,[0,0,0]),(s/4,[0,1,0]),(s/2,[0,0,0]),(s*3/4,[0,1,0]),(s,[0,0,0])),'rotation':K((0,[4,3,0]),(s/2,[4,-3,0]),(s,[4,3,0]))},'right_leg':leg(st),'left_leg':leg(-st),'right_arm':{'rotation':swing(s,-14)},'left_arm':{'rotation':swing(s,14 if big else 2)},**spin(s,2)},True)
        put('attack_melee',.9,{'body':{'rotation':K((0,[0,0,0]),(.3,[-8,16,0]),(.55,[14,-20,0]),(.9,[0,0,0]))},'right_arm':{'rotation':K((0,[0,0,0]),(.3,[-120,0,14]),(.55,[-10,0,-8]),(.9,[0,0,0]))},**({'left_arm':{'rotation':K((0,[0,0,0]),(.3,[-20,0,0]),(.55,[-50,0,0]),(.9,[0,0,0]))}} if big else {}),**spin(.9,4)})
        if id=='rift_bulwark': sp={'left_arm':{'rotation':K((0,[0,0,0]),(.4,[14,0,0]),(.6,[-34,0,0]),(1.2,[0,0,0])),'position':K((0,[0,0,0]),(.4,[0,0,3]),(.6,[0,0,-9]),(1.2,[0,0,0]))},'body':{'rotation':K((0,[0,0,0]),(.4,[-10,0,0]),(.6,[14,0,0]),(1.2,[0,0,0]))}}; L=1.2
        elif bits: sp={'body':{'rotation':K((0,[0,0,0]),(.9,[-12,0,0]),(1.2,[14,0,0]),(2.4,[10,0,0]),(2.8,[0,0,0])),'position':K((0,[0,0,0]),(.9,[0,0,5]),(1.2,[0,0,-4]),(2.8,[0,0,0]))},'right_arm':{'rotation':K((0,[0,0,0]),(.9,[-14,8,0]),(1.2,[6,14,0]),(2.4,[6,14,0]),(2.8,[0,0,0]))},'left_arm':{'rotation':K((0,[0,0,0]),(.9,[-14,-8,0]),(1.2,[6,-14,0]),(2.4,[6,-14,0]),(2.8,[0,0,0]))},**spin(2.8,14)}; L=2.8
        else: sp={'body':{'rotation':K((0,[0,0,0]),(.8,[-20,0,0]),(1.15,[-22,0,0]),(1.3,[26,0,0]),(1.9,[0,0,0]))},'right_arm':{'rotation':K((0,[0,0,0]),(.8,[-165,0,12]),(1.15,[-170,0,12]),(1.3,[-42,0,-6]),(1.9,[0,0,0]))},'left_arm':{'rotation':K((0,[0,0,0]),(.8,[-165,0,-12]),(1.15,[-170,0,-12]),(1.3,[-42,0,6]),(1.9,[0,0,0]))},'core':{'scale':K((0,[1,1,1]),(1.15,[1.35,1.35,1.35]),(1.3,[.9,.9,.9]),(1.9,[1,1,1])),'rotation':K((0,[0,0,0]),(1.9,[0,1080,0]))}}; L=1.9
        put('attack_special',L,sp); put('death',1.1,dead)
    json.dump({'format_version':'1.8.0','animations':A},open(OUT+f'animations/entity/{id}.animation.json','w'))
if __name__=='__main__':
    sc=dict(rift_skitter=17,rift_bulwark=12,rift_mender=17,twin_borer=9,rift_caller=9.4,core_colossus=8.4); tmp='/tmp/'
    for id,fn in KINDS.items():
        W=Image.new('RGB',(480*6,620*2))
        for i,p in enumerate(P):
            m=fn(p); W.paste(m.preview(yaw=-28,scale=sc[id]),(i*480,0)); W.paste(m.preview(yaw=150,scale=sc[id]),(i*480,620))
        W.resize((1920,827)).save(tmp+f'deep_{id}.png'); anim(id)
