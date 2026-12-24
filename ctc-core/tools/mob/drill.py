import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from kit import *
import kit
def ramp(**k):
    for n,v in k.items(): kit.RAMP[n]=[tuple(int(c[i:i+2],16) for i in(0,2,4)) for c in v.split()]
ramp(rust='2c1a14 4a2c20 6e4430 8f6044 ad8262 cfab8a', moss='1a2412 2c3c1c 435a28 5f7c38 82a050 b0c882', amber='7a3208 c25e10 f08c1c ffb63c ffdc7c fff4cc',
 lunar='4a505e 6e7686 949cac b8c0cc d8dee6 f4f8fc', navy='0e1630 162450 213874 30529c 4c78c8 88b0f0', ice='1e6a8c 38a0c8 6cd0ee a4ecfc d4f8ff ffffff',
 mars='341412 5a201a 863226 ac4a32 cc6c48 e89a70', sand='5a3c26 80583a a87c54 c8a076 e2c49c f6e6c8', heat='7c1408 c42a10 f4501c ff8038 ffb470 ffe6c0',
 olive='22261a 383e26 545c36 727c48 969f64 c0c692', acid='3c5a08 6a9410 9cc81c c8ee34 e6ff70 f8ffc8', brown='2a1c10 442e1a 644628 86623a a88456 ccaa80',
 scorch='100c0c 1e1716 2e2422 42342f 5a4840 7a6458', gold='5c3a0c 8c5c14 bc8420 e0ae34 f8d45c fff2ac', sun='b04008 ec7010 ffa01c ffc83c ffe880 fffbd8',
 obsid='0a0814 141024 201a38 30284e 463c6c 68609a', bone='56523e 7e785a a69f78 c8c298 e2deb8 f6f4dc', violet='4a1484 7424bc a03ce8 c46cff e0a8ff f8e4ff')
#        plate   trim    frame   cloth   glow    tool
P=dict(wilds=('rust','moss','iron','wood','amber','steel'), moon=('lunar','navy','steel','canvas','ice','lunar'), mars=('mars','iron','soot','sand','heat','steel'),
 venus=('olive','brass','brown','brown','acid','iron'), mercury=('scorch','gold','black','cloth','sun','gold'), end=('obsid','bone','black','obsid','violet','bone'))
def art(gl,fr,rows): return {'rows':rows,'key':{**{str(i):(gl,i,True) for i in range(1,6)},'#':(fr,0,False),'=':(fr,3,False),'-':(fr,4,False)}}
def mir(sx): return lambda a,w: a if sx>0 else -a-w
def cone(b,x,y,z0,rs,ls,mat,tip='steel'):
    """a drill pointing to the north: turned boxes that get thinner, every step a bit further around"""
    z=z0
    for i,(r,l) in enumerate(zip(rs,ls)):
        z-=l
        for k in(0,45): b.cube([x-r*.92+.01*k,y-r*.92,z],[r*1.84,r*1.84,l-.02*k],mat if i%2==0 else tip,'l',rot=[0,0,k+i*15],pivot=[x,y,z])
        b.cube([x-r*1.18,y-.7,z+.3],[r*2.36,1.4,min(1.4,l*.6)],tip,'b',rot=[0,0,i*50],pivot=[x,y,z]); b.cube([x-.7,y-r*1.18,z+.35],[1.4,r*2.36,min(1.3,l*.6)],tip,'b',rot=[0,0,i*50],pivot=[x,y,z])
def crystals(b,c,mat,s,seed):
    r=random.Random(seed)
    for i in range(4):
        h=s*(2+r.random()*2.6); b.cube([c[0]-s*.45,c[1]-.5,c[2]-s*.45],[s*.9,h,s*.9],mat,'*b' if i%2==0 else '*',rot=[r.uniform(-38,38),r.uniform(0,45),r.uniform(-38,38)],pivot=c)
def extras(place,body,head,sh,bk,hd,s):
    """sh: (x,y) top of the shoulder, bk: (y,z) middle of the back, hd: (y,half width) top of the head"""
    pl,tr,fr,cl,gl,tl=P[place]; (sx,sy),(by,bz),(hy,hw)=sh,bk,hd
    for q in(-1,1):
        x=mir(q)
        if place=='wilds':
            head.cube([x(hw-.6,1.2*s),hy-2*s,-.6*s],[1.2*s,5.5*s,1.2*s],'bone','b',rot=[0,0,-q*38],pivot=[q*hw,hy-2*s,0])
            head.cube([x(hw+2.6*s,1*s),hy+1.4*s,-.5*s],[1*s,4.6*s,1*s],'bone','b',rot=[0,0,q*12],pivot=[q*(hw+3*s),hy+1.4*s,0])
            head.cube([x(hw+1.2*s,.9*s),hy+.6*s,-2.8*s],[.9*s,.9*s,3*s],'bone','b',rot=[25,0,0],pivot=[q*(hw+1.6*s),hy+1*s,0])
            for i in range(3): body.cube([x(sx-2*s+i*1.5*s,1.1*s),sy-(3.4+i%2*2)*s,-2.9*s-.02*i],[1.1*s,(3.6+i%2*2)*s,.7],'moss','v')
        elif place=='moon':
            body.cube([x(1.5*s,6.5*s),by-3*s,bz+.8*s],[6.5*s,9*s,.7],'navy','',rot=[0,q*24,-q*14],pivot=[q*1.5*s,by,bz],faces={f:{'rows':[('=' if y%3==0 else '')+''.join('=' if x%3==0 else '4' if (x+y)%7==1 else '3' for x in range(14)) if y%3 else '='*14 for y in range(18)],'key':{'=':('steel',4,False),'3':('navy',3,False),'4':('navy',5,False)}} for f in('north','south')})
            body.cube([x(1.2*s,7.1*s),by+6*s,bz+.6*s],[7.1*s,.8*s,1.1],'steel','b',rot=[0,q*24,-q*14],pivot=[q*1.5*s,by,bz])
        elif place=='mars':
            head.cube([x(hw-.2,1.8*s),hy-6.2*s,-3.4*s],[1.8*s,2.6*s,2.6*s],'iron','l'); head.cube([x(hw+1.4*s,.5*s),hy-5.8*s,-3*s],[.5*s,1.8*s,1.8*s],gl,'*')
            body.cube([x(.2*s,5*s),by-8.5*s,bz+.4*s+.1*q],[5*s,(12.5-1.5*q)*s,.8],'sand','v',rot=[9,0,q*3],pivot=[0,by+4*s,bz])
        elif place=='venus':
            body.cube([x(1*s,3.6*s),by-3.4*s,bz+.2*s],[3.6*s,7*s,3.6*s],gl,'*l'); body.cube([x(.7*s,4.2*s),by+3.2*s,bz-.1*s],[4.2*s,1.4*s,4.2*s],'brass','r'); body.cube([x(.7*s,4.2*s),by-4.2*s,bz-.1*s],[4.2*s,1.4*s,4.2*s],'brass','r')
            body.cube([x(2.2*s,1.2*s),by+4.4*s,bz+1*s],[1.2*s,2.4*s,1.2*s],'iron','b'); body.cube([x(2.2*s,sx-2.6*s),by+6*s,bz+1*s],[max(1,sx-2.6*s),1.1*s,1.1*s],'iron','b')
            head.cube([x(1.2*s,1.7*s),hy-7*s,-hw-2.4*s],[1.7*s,2.2*s,2.6*s],'brass','l',rot=[0,q*22,0]); head.cube([x(1.3*s,1.5*s),hy-6.9*s,-hw-2.8*s],[1.5*s,2*s,.5],gl,'*',rot=[0,q*22,0],pivot=[q*2*s,hy-6*s,-hw-1.1*s])
        elif place=='mercury':
            for i in range(4): body.cube([x(1*s,(6.6-i*1.1)*s),by+(3.2-i*2.6)*s,bz+.2*s],[(6.6-i*1.1)*s,1*s,3*s],'gold' if i%2==0 else gl,'b' if i%2==0 else '*b',rot=[0,q*18,q*10],pivot=[q*s,by,bz])
        elif place=='end':
            for i,(L,a) in enumerate(((9,42),(8,70),(6.4,98))): body.cube([x(1*s,1*s),by+1*s,bz+.6*s+i*.1],[1*s,L*s,1*s],'bone','b',rot=[-12,0,-q*a],pivot=[q*1.5*s,by+1*s,bz+s])
            body.cube([x(2*s,5.4*s),by+.6*s,bz+1*s],[5.4*s,5.6*s,.5],'violet','',rot=[-12,0,-q*16],pivot=[q*1.5*s,by+1*s,bz+s])
            head.cube([x(hw-.5*s,1.1*s),hy-2*s,-1*s],[1.1*s,5.6*s,1.3*s],'bone','b',rot=[-25,0,-q*22],pivot=[q*hw,hy-2*s,0])
    if place=='wilds': body.cube([-4*s,by-3*s,bz+.1],[8*s,7*s,2.6*s],'wood','v'); body.cube([-4.4*s,by+2.4*s,bz],[8.8*s,2*s,3*s],'moss','v'); crystals(body,[2.4*s,by+4*s,bz+1.5*s],gl,.8*s,5)
    if place=='moon': crystals(body,[-sx+.6*s,sy-.3,0],gl,1.1*s,3); head.cube([-.4*s,hy,1.5*s],[.8*s,4*s,.8*s],'steel','b'); head.cube([-.8*s,hy+3.8*s,1.1*s],[1.6*s,1.6*s,1.6*s],gl,'*')
    if place=='mars': body.cube([-hw-1.6*s,hy-10.2*s if s<1.2 else hy-11*s,-hw-1*s],[2*hw+3.2*s,2.4*s,2*hw+2*s],'sand','v'); crystals(body,[sx-.6*s,sy-.3,0],gl,1.1*s,8)
    if place=='mercury':
        r=hw+3.4*s; gear(head,(0,hy-3*s,hw+1.2*s),r,1*s,'gold',teeth=12,tw=1.5*s,hub=None,body=r*.74)
        for k in(0,45): head.cube([-r*.52,hy-3*s-r*.52,hw+1.8*s+.05*k/45],[r*1.04,r*1.04,.6],gl,'*b',rot=[0,0,k],pivot=[0,hy-3*s,hw+1.8*s])
    if place=='end':
        for i in range(5):
            a=math.radians(i*72+18); head.cube([math.cos(a)*(hw+2.6*s)-.8*s,hy+(1.5+i%2)*s,math.sin(a)*(hw+2.6*s)-.8*s],[1.6*s,3.2*s,1.6*s],gl,'*',rot=[12,45,i*9-18])
def visor(gl,fr,place,w):
    c={'wilds':['#'*8,'#54##45#','#33##33#','#'*8],'moon':['========','=344443=','=455554=','=344443='],'mars':['#'*8,'##4554##','##3443##','#'*8],
       'venus':['#'*8,'#4#44#4#','#5#55#5#','#'*8],'mercury':['#'*8,'#=#44#=#','4#=55=#4','##3443##'],'end':['#'*8,'44#####4'[::-1],'554##455','#33##33#']}[place]
    if w>8: c=['='*w]+['='*((w-8)//2)+r+'='*(w-8-(w-8)//2) for r in c]
    return art(gl,fr,c)
def breaker(place):
    pl,tr,fr,cl,gl,tl=P[place]; m=Model('drill_breaker_'+place,256); m.bone('root')
    for side,q in(('right',-1),('left',1)):
        l=m.bone(side+'_leg','root',(q*4,10,0)); x=mir(q)
        l.cube([x(2,4),4,-2],[4,6.5,4],fr,'l'); l.cube([x(1.4,5.2),6.6,-3.2],[5.2,3.6,6],pl,'r'); l.cube([x(1.8,4.4),3.4,-3.4],[4.4,2.4,1.4],tr,'r')
        l.cube([x(1,6.2),0,-4.6],[6.2,3.4,8.4],pl,'r'); l.cube([x(.8,6.6),0,-5.4],[6.6,1.6,2],tr); l.cube([x(6.2,1.1),2,-1],[1.1,5,2],tr,'l')
    b=m.bone('body','root',(0,10,0))
    b.cube([-6,10,-4],[12,4,8],fr,'l'); b.cube([-7.5,13,-4.8],[15,9.6,9.6],pl,'r'); b.cube([-8,20.4,-5.3],[16,3,10.6],tr,'r'); b.cube([-6.6,10.6,-4.7],[13.2,1.6,9.4],tr,'r')
    b.cube([-4,13.4,-6],[8,7,1.6],fr,'',{'north':art(gl,fr,['--====--','-=3443=-','=345543=','=455554=','=345543=','-=3443=-','--====--'])})
    for q in(-1,1): x=mir(q); b.cube([x(5,1.4),13.4,-5.6],[1.4,7,1.2],tr,'l'); b.cube([x(4.2,2.2),19,4.2],[2.2,8,2.2],fr,'l'); b.cube([x(3.9,2.8),26.2,3.9],[2.8,1.6,2.8],tr); b.cube([x(4.6,1.4),27.4,4.6],[1.4,.7,1.4],gl,'*')
    b.cube([-5,12.4,4.6],[10,8.6,2.4],fr,'g l')
    h=m.bone('head','body',(0,23.5,-1))
    h.cube([-4,23.4,-5],[8,6,8],fr,'r'); h.cube([-4.4,24.6,-5.8],[8.8,4,2],pl,'r',{'north':visor(gl,fr,place,9)}); h.cube([-4.6,28.4,-5.8],[9.2,1.8,9.4],pl,'r'); h.cube([-3.2,30,-4],[6.4,1.4,6.4],tr); h.cube([-1,31.2,-3.8],[2,1.1,6],pl); h.cube([-2.6,23,-5.6],[5.2,1.6,1],tr,'v')
    r=m.bone('right_arm','body',(-9.5,20,0))
    r.cube([-14.2,17.4,-4],[6.6,6.2,8],pl,'r'); r.cube([-14.6,22.2,-4.4],[7.4,1.8,8.8],tr,'r'); r.cube([-12.6,14.4,-3.4],[4.2,5,6],fr,'l'); r.cube([-13.6,14.4,-5],[6.2,6.2,3.4],tr,'r'); r.cube([-14.6,16.6,-2.6],[1,1.6,6],gl,'*')
    d=m.bone('drill_bit','right_arm',(-10.5,17.5,-4.5)); cone(d,-10.5,17.5,-5,[3.5,2.9,2.3,1.6,.9],[4,3.8,3.8,3.8,3.8],fr if fr!='black' else 'obsid' if place=='end' else 'scorch',tl)
    l=m.bone('left_arm','body',(9.5,20,0))
    l.cube([7.6,17.4,-4],[6.6,6.2,8],pl,'r'); l.cube([7.2,22.2,-4.4],[7.4,1.8,8.8],tr,'r'); l.cube([8.8,11.6,-2.2],[4,6.4,4.4],fr,'l'); l.cube([8,7.6,-3],[5.6,5,6],pl,'r'); l.cube([7.8,7,-3.2],[6,1.4,6.4],tr)
    for z in(-3,-.7,1.6): l.cube([11.6,3.2,z],[1.6,4,1.4],tl,'b',rot=[0,0,12]); 
    l.cube([8,3.6,-1],[1.6,3.8,2],tl,'b',rot=[0,0,-12])
    extras(place,b,h,(10.5,24),(17,7),(30.2,4.4),1.0); m.build(); return m
def disruptor(place):
    pl,tr,fr,cl,gl,tl=P[place]; m=Model('rift_disruptor_'+place,256); m.bone('root')
    for side,q in(('right',-1),('left',1)):
        l=m.bone(side+'_leg','root',(q*3,16,0)); x=mir(q)
        l.cube([x(1.6,2.6),8.6,-1.3],[2.6,8,2.6],fr,'l'); l.cube([x(1.1,3.6),11,-2],[3.6,4,4],pl,'r'); l.cube([x(1.2,3.4),6.8,-2.2],[3.4,2.8,4.2],tr,'r'); l.cube([x(1.8,2.2),1,-1],[2.2,6,2.2],fr,'l'); l.cube([x(1.4,3),0,-3],[3,1.8,5.4],pl); l.cube([x(1.5,2.8),2.4,-1.8],[2.8,3.6,1.2],pl,'r')
    b=m.bone('body','root',(0,16,0))
    b.cube([-3.4,16,-2.2],[6.8,5,4.4],fr,'l'); b.cube([-5,20.4,-2.8],[10,7.6,5.6],pl,'r'); b.cube([-5.4,26.4,-3.2],[10.8,1.8,6.4],tr,'r'); b.cube([-4,16,-2.8],[8,1.6,5.6],tr,'r')
    b.cube([-2.5,21,-3.8],[5,5,1.4],fr,'',{'north':art(gl,fr,['=343=','34543','45554','34543','=343='])})
    b.cube([-3.6,9,-2.7],[7.2,7.4,.7],cl,'v'); b.cube([-4.2,7.4,2.2],[8.4,9.6,.7],cl,'v')
    b.cube([-3,20.6,2.6],[6,7,2.6],fr,'r'); b.cube([-.8,27,3],[1.6,9,1.6],fr,'l'); 
    for i in range(3): b.cube([-2+.4*i,29+i*2.4,2.6+.2*i],[4-.8*i,.9,2.4-.4*i],gl if i%2==0 else tr,'*b' if i%2==0 else 'b')
    h=m.bone('head','body',(0,28.5,0))
    h.cube([-3.6,28.4,-3.6],[7.2,6.4,7.2],fr); h.cube([-4,29.2,-3],[8,6.4,7.2],pl,'r'); h.cube([-4.2,34.6,-4],[8.4,1.4,8.4],pl); h.cube([-3,35.8,-2.6],[6,1.2,5.6],tr)
    lens=art(gl,fr,['=344=','34554','45554','=344=']); h.cube([-2.5,29.8,-5.6],[5,4,2.4],tr,'',{'north':lens}); h.cube([2.2,31,-4.6],[2,2,1.4],tr,'',{'north':art(gl,fr,['45','54'])})
    r=m.bone('right_arm','body',(-7,26.5,0))
    r.cube([-9.6,23,-2.6],[4.4,5,5.2],pl,'r'); r.cube([-9.9,26.8,-2.9],[5,1.6,5.8],tr,'r'); r.cube([-9,18.6,-1.8],[3.2,5,3.6],fr,'l')
    r.cube([-9.8,18.6,-7],[4.6,4.6,9],pl,'r'); r.cube([-9.5,19,2],[4,3.8,3],tr,'l')                              # rail cannon
    r.cube([-9.6,22,-22],[4.2,1.2,15],tl,'l'); r.cube([-9.6,18.6,-22],[4.2,1.2,15],tl,'l'); r.cube([-8.1,20.1,-21.6],[1.2,1.4,15],gl,'*')
    for z in(-20.6,-16,-11.4): r.cube([-10,18.2,z],[5,5.4,1.4],tr,'r')
    r.cube([-8.4,23.2,-5],[1.8,1.8,5],fr,'l',{'north':art(gl,fr,['45','54'])}); r.cube([-8.6,15.6,-3],[1.8,3.4,2.4],fr)
    l=m.bone('left_arm','body',(7,26.5,0))
    l.cube([5.2,23,-2.6],[4.4,5,5.2],pl,'r'); l.cube([4.9,26.8,-2.9],[5,1.6,5.8],tr,'r'); l.cube([5.8,16.6,-1.5],[3,6.8,3],fr,'l'); l.cube([5.4,13.8,-2],[3.8,4,4],pl,'r'); l.cube([5.6,18.6,-2],[3.4,1.2,4],gl,'*')
    extras(place,b,h,(7.6,28.4),(24,5.2),(36.2,4),.82); m.build(); return m
def warden(place):
    pl,tr,fr,cl,gl,tl=P[place]; m=Model('siege_warden_'+place,512); m.bone('root')
    for side,q in(('right',-1),('left',1)):
        l=m.bone(side+'_leg','root',(q*6,17,0)); x=mir(q)
        l.cube([x(3.4,5.2),9,-2.8],[5.2,9,5.6],fr,'l'); l.cube([x(2.6,7),11.4,-4],[7,6,8],pl,'r'); l.cube([x(2.8,6.6),8,-4.8],[6.6,4,3],tr,'r'); l.cube([x(3.6,5),3,-2.6],[5,6,5.4],fr,'l'); l.cube([x(2.8,6.8),2.8,-4],[6.8,4.6,7.6],pl,'r'); l.cube([x(2.2,8),0,-5.6],[8,3.2,10.4],pl,'r'); l.cube([x(2,8.4),0,-6.8],[8.4,1.8,3],tr,'r'); l.cube([x(9.2,1.4),4,-.9],[1.4,9,1.8],tr,'l')
    b=m.bone('body','root',(0,17,0))
    b.cube([-6.6,15.6,-4],[13.2,6,8],fr,'l'); b.cube([-8.6,19.6,-5],[17.2,3.4,10],tr,'r'); b.cube([-10,22.6,-5.8],[20,12.4,11.6],pl,'r'); b.cube([-8.6,24,-6.6],[17.2,10,13.2],pl); b.cube([-10.6,33.6,-6.4],[21.2,3.2,12.8],tr,'r'); b.cube([-6,36,-5],[12,1.8,10],fr,'l')
    b.cube([-6,23.6,-8],[12,10,2],fr,'',{'north':art(gl,fr,['---======---','-===3443===-','==34455443==','=3455555543=','=4555--5554=','=4555--5554=','=3455555543=','==34455443==','-===3443===-','---======---'])})
    for q in(-1,1):
        x=mir(q); b.cube([x(6.4,1.8),23,-7.6],[1.8,11,1.6],tr,'l'); b.cube([x(4.6,3.2),30,5.6],[3.2,14,3.2],fr,'l'); b.cube([x(4.2,4),42.6,5.2],[4,2.4,4],tr,'r'); b.cube([x(5,2.4),44.6,6],[2.4,.7,2.4],gl,'*'); b.cube([x(2,3),13,-5.4],[3,6.6,.9],cl,'v')
    b.cube([-2,12,-5.6],[4,7.6,1],tr,'v'); b.cube([-7,23,5.6],[14,10,3],fr,'l')
    h=m.bone('head','body',(0,37,0))
    h.cube([-4.4,37,-4.6],[8.8,7.6,9],fr,'r'); h.cube([-5,38.6,-5.6],[10,5.2,3],pl,'r',{'north':visor(gl,fr,place,10)}); h.cube([-5.2,43.4,-5.6],[10.4,2,10.4],pl,'r'); h.cube([-1.2,45,-5],[2.4,1.8,9],tr); h.cube([-3.4,36.6,-5.8],[6.8,2.2,1.6],tr,'v'); h.cube([-5.6,38.6,-2],[1,4,4],tr,'l'); h.cube([4.6,38.6,-2],[1,4,4],tr,'l')
    r=m.bone('right_arm','body',(-13,34,0))
    r.cube([-19,30,-5.8],[9.4,6.6,11.6],pl,'r'); r.cube([-19.6,35.6,-6.4],[10.6,2.4,12.8],tr,'r'); r.cube([-18,37.6,-4.4],[7.4,1.8,8.8],pl,'r'); r.cube([-17,22,-3],[5.6,8.4,6],fr,'l'); r.cube([-18,21.4,-4],[7.6,5.6,8],pl,'r'); r.cube([-17.4,17.2,-3.6],[6.4,4.6,7.2],fr,'r'); r.cube([-18.4,23,-1.4],[.8,2.8,2.8],gl,'*')
    r.cube([-15.2,18.4,-15],[2.2,2.2,22],cl if cl in('wood','brown') else fr,'l'); r.cube([-19,13.6,-22],[9.8,11.8,8],pl,'r'); r.cube([-19.8,12.8,-23.6],[11.4,13.4,2.4],tr,'r'); r.cube([-19.8,12.8,-14.6],[11.4,13.4,2.2],tr,'r')   # siege hammer
    r.cube([-16.6,17,-24.4],[5,5,1],fr,'',{'north':art(gl,fr,['=343=','34543','45554','34543','=343='])}); r.cube([-19.3,18,-20.4],[10.4,2.6,4.6],gl,'*l')
    l=m.bone('left_arm','body',(13,34,0))
    l.cube([9.6,30,-5.8],[9.4,6.6,11.6],pl,'r'); l.cube([9,35.6,-6.4],[10.6,2.4,12.8],tr,'r'); l.cube([10.6,37.6,-4.4],[7.4,1.8,8.8],pl,'r'); l.cube([11.4,22,-3],[5.6,8.4,6],fr,'l'); l.cube([10.6,19.4,-3.8],[7.2,6,7.6],pl,'r')
    l.cube([8.4,7,-8.6],[14,26,2],pl,'r',{'north':{'rows':[('='*14 if y in(0,1,24,25) else '=='+''.join('#' if abs(i-4.5)+abs(y-12.5)<2 else '5' if abs(i-4.5)+abs(y-12.5)<4.4 else '3' if abs(i-4.5)+abs(y-12.5)<5.6 else '.' for i in range(10))+'==') for y in range(26)],'key':{'=':(tr,3,False),'#':(fr,1,False),'5':(gl,4,True),'3':(tr,4,False)}}})   # tower shield
    l.cube([7.8,30.6,-9.2],[15.2,2.8,3.2],tr,'r'); l.cube([7.8,6.4,-9.2],[15.2,2.6,3.2],tr,'r'); l.cube([14.2,9,-9.4],[2.4,6,1],tr,'r'); l.cube([14.2,25,-9.4],[2.4,5.6,1],tr,'r'); l.cube([13,20,-7],[4,4,4],fr)
    extras(place,b,h,(15,39.4),(29,8.4),(45.4,5),1.45); m.build(); return m
if __name__=='__main__':
    for fn,n,sc in((breaker,'breaker',14),(disruptor,'disruptor',13),(warden,'warden',9.6)):
        W=Image.new('RGB',(480*6,620*2))
        for i,p in enumerate(P):
            m=fn(p); W.paste(m.preview(yaw=-28,scale=sc,pose={'right_arm':[-18,0,0]}),(i*480,0)); W.paste(m.preview(yaw=150,scale=sc),(i*480,620))
        W.resize((1920,827)).save(f'/home/claude/work/mob/d_{n}.png')
