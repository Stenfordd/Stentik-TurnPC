"""3.3: bosses and mobs of the upper Sky (Tier 2 and 3)."""
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from drill import *          # kit + the extra colour ramps
ramp(night='0a0f28 131b42 1f2c66 2f4490 4a66bc 7f9ce4', star='6a86c8 9cb8ee c4d8fc e4eeff ffffff ffffff', prism='12302c 1f4c46 33716a 4f988e 78bfb2 aee6d8', reef='0c1f22 153236 1f484c 2d6266 418085 64a6a8', coral='5a1c2c 8a2e40 c04a58 e07478 f4a4a0 ffd4cc',
 sunny='8a4a08 c07810 eca824 ffcf4c ffe88c fff8d0', moony='1c1430 2e2050 48327c 6a4cae 9474d8 c8b0fa', marble='5e584e 8a8274 b4ac9c d6d0c2 eeeae0 ffffff', volt='0c5a80 1890c0 38c8f0 7ce8ff c0f8ff ffffff', slate='14161c 20242c 2e343e 404854 58626f 7c8896', chron='3c1c6c 6430a8 9450e0 bc84ff deb8ff f6e8ff', ivory='6a5c40 948460 bcaa80 dccca0 f2e6c4 fffaea', velvet='1c0c24 301440 482060 643084 8848ac b478d4')
W=lambda n,l,g=True:(n,l,g)
def faceart(rows,**k): return {'rows':rows,'key':k}
def legs(m,hip,dx,f):
    for side,q in(('right',-1),('left',1)):
        l=m.bone(side+'_leg','root',(q*dx,hip,0)); f(l,mir(q),q)
def arms(m,x,y,f):
    for side,q in(('right',-1),('left',1)): a=m.bone(side+'_arm','body',(q*x,y,0)); f(a,mir(q),q)
def halo(b,c,r,mat,glow,teeth=12): gear(b,c,r,.9,mat,teeth=teeth,tw=1.2,hub=None,body=r*.72); [b.cube([c[0]-r*.5,c[1]-r*.5,c[2]-.7-.05*i],[r,r,.5],glow,'*b',rot=[0,0,45*i],pivot=list(c)) for i in(0,1)]
def ring(b,c,r,n,mat,st='b',w=1.2,axis='z'):
    s=2*r*math.tan(math.pi/n)
    for i in range(n):
        a=360/n*i
        if axis=='z': b.cube([c[0]-s/2,c[1]+r-w,c[2]-w/2],[s,w,w],mat,st,rot=[0,0,a],pivot=list(c))
        else: b.cube([c[0]-s/2,c[1]-w/2,c[2]+r-w],[s,w,w],mat,st,rot=[0,a,0],pivot=list(c))

def cartographer():
    m=Model('sky_star_cartographer',256); m.bone('root')
    def lg(l,x,q): l.cube([x(1,3.2),1,-1.6],[3.2,11,3.2],'night','v'); l.cube([x(.8,3.6),0,-3.4],[3.6,2.2,5.6],'gold','r')
    legs(m,13,2.6,lg)
    b=m.bone('body','root',(0,13,0))
    b.cube([-4.4,12.6,-2.8],[8.8,3,5.6],'gold','r'); b.cube([-5,15.4,-3.2],[10,10,6.4],'night','',{'north':faceart(['....*.....','.*....*...','..........','...*......','.......*..','.*........','.....*....','..*.....*.','..........','....*.....'],**{'*':W('star',4)})})
    b.cube([-3,16.8,-4],[6,6,1],'gold','r',{'north':faceart(['=====..','=3443=','=4554=','=4554=','=3443=','======'],**{'=':W('gold',4,False),'3':W('ice',2),'4':W('ice',4),'5':W('ice',5)})})
    b.cube([-5.8,24.4,-3.8],[11.6,2.4,7.6],'gold','r'); b.cube([-4.8,26.4,.6],[9.6,5,3.4],'night')
    for q in(-1,1):
        x=mir(q); c=m.bone(('right' if q<0 else 'left')+'_coat','body',(q*3,14.4,0),[-7,0,q*6]); c.cube([x(.2,5.4),1.6,-3.6],[5.4,13,7.4],'night','v',{'north':faceart(['.*...','.....','...*.','.....','*....','.....','..*..','.....','....*','.....','.*...','.....','.....'],**{'*':W('star',3)})}); c.cube([x(.1,5.7),1,-3.8],[5.7,1.4,7.8],'gold')
    k=m.bone('cape','body',(0,25,3.6),[-9,0,0]); k.cube([-6.4,4,3.6],[12.8,21,.8],'night','v',{'south':faceart([''.join('*' if (i*7+j*5)%23==0 else '.' for i in range(13)) for j in range(21)],**{'*':W('star',4)})}); k.cube([-6.6,3.4,3.5],[13.2,1.4,1],'gold')
    h=m.bone('head','body',(0,26.4,0))
    h.cube([-3.6,26.4,-3.6],[7.2,7.4,7.2],'black'); h.cube([-4.4,26.6,-3.4],[8.8,8.4,8],'night'); h.cube([-4.6,33.6,-4.4],[9.2,1.6,9],'night'); h.cube([-3.2,35,-3],[6.4,2.4,7],'night'); h.cube([-1.8,37,-1],[3.6,2.6,5.4],'night',rot=[-24,0,0])
    h.cube([-3,28,-4.1],[6,4,.8],'black','',{'north':faceart(['......','45..54','34..43','......'],**{'4':W('ice',4),'5':W('ice',5),'3':W('ice',2),'.':W('black',0,False)})}); h.cube([-4.7,32.6,-4.6],[9.4,1.2,1.2],'gold')
    s=m.bone('spin_z','body',(0,30.5,6)); ring(s,(0,30.5,6),12,16,'gold'); ring(s,(0,30.5,6.2),8.6,12,'ice','*b',.7)
    for i in range(8): a=math.radians(i*45); s.cube([math.cos(a)*12-1,30.5+math.sin(a)*12-1,5],[2,2,2],'star' if i%2 else 'gold','*' if i%2 else '',rot=[0,0,45])
    s2=m.bone('spin_z2','body',(0,30.5,7)); ring(s2,(0,30.5,7),6,10,'copper','b',1)
    for a,r_,mt in((30,6,'heat'),(150,6,'acid'),(260,6,'violet')): a=math.radians(a); s2.cube([math.cos(a)*r_-1.4,30.5+math.sin(a)*r_-1.4,5.8],[2.8,2.8,2.8],mt,'*')
    def ar(a,x,q):
        a.cube([x(4.8,4.6),21.4,-2.8],[4.6,4.2,5.6],'night'); a.cube([x(4.4,5.6),24.8,-3.4],[5.6,1.8,6.8],'gold','r'); a.cube([x(5.2,3.4),15.4,-1.8],[3.4,6.6,3.6],'night'); a.cube([x(4.4,5),12.4,-3],[5,4,6.4],'night','v'); a.cube([x(4.3,5.2),11.8,-3.1],[5.2,1.2,6.6],'gold'); a.cube([x(5.6,2.6),10,-1.3],[2.6,2.6,2.6],'gold')
        if q<0:
            a.cube([-7.6,10.2,-14],[1.4,1.4,28],'wood','l'); a.cube([-8.4,9.4,-18],[3,3,5],'gold','r'); a.cube([-8.8,9,-25],[3.8,3.8,8],'copper','r'); a.cube([-9.1,8.7,-26],[4.4,4.4,1.4],'gold','',{'north':faceart(['====','=45=','=54=','===='],**{'=':W('gold',4,False),'4':W('ice',3),'5':W('ice',5)})}); a.cube([-8,9.8,13],[2.2,2.2,3],'gold')
        else:
            a.cube([4.6,5.4,-2.4],[4.6,4.6,4.6],'ice','*',rot=[0,45,0]); a.cube([5.4,6.2,-1.6],[3,3,3],'star','*',rot=[45,0,45])
    arms(m,6.6,24,ar); m.build(); return m

def marshal():
    m=Model('sky_tide_marshal',256); m.bone('root')
    def lg(l,x,q): l.cube([x(1.4,4),5,-2],[4,8,4],'reef','l'); l.cube([x(.9,5),3,-2.8],[5,6,5.8],'prism','r'); l.cube([x(.7,5.6),0,-4.8],[5.6,3.6,8.4],'copper','r'); l.cube([x(.6,5.8),6.6,-3.4],[5.8,2.4,1.4],'gold')
    legs(m,13,3.2,lg)
    b=m.bone('body','root',(0,13,0))
    b.cube([-5.4,12.4,-3.4],[10.8,3,6.8],'gold','r'); b.cube([-7,15,-4.4],[14,10.6,8.8],'prism','r'); b.cube([-5.4,16,-5.4],[10.8,7.8,1.4],'copper','r',{'north':faceart(['----------','-==3443==-','-=345543=-','-=455554=-','-=455554=-','-=345543=-','-==3443==-','----------'],**{'-':W('copper',4,False),'=':W('copper',1,False),'3':W('cyan',2),'4':W('cyan',4),'5':W('cyan',5)})}); b.cube([-7.6,24,-5],[15.2,3,10],'copper','r')
    for q in(-1,1):
        x=mir(q); b.cube([x(1,5),14,4.2],[5,12,4.6],'cyan','*l'); b.cube([x(.7,5.6),25.4,4],[5.6,1.6,5],'copper','r'); b.cube([x(.7,5.6),13,4],[5.6,1.6,5],'copper','r'); b.cube([x(2.4,2),26.8,5.4],[2,2.6,2],'gold')
        c=m.bone(('right' if q<0 else 'left')+'_coat','body',(q*3.4,14,0),[-5,0,q*7]); [c.cube([x(.4+i*.1,5.8-i*.2),9.6-i*3.2,-4.6+i*.2],[5.8-i*.2,4,9.2-i*.4],'reef' if i%2 else 'prism','') for i in range(3)]
    h=m.bone('head','body',(0,26.4,0))                                             # diver's bell
    h.cube([-5,26.6,-5],[10,2,10],'gold','r'); h.cube([-4.6,28.4,-4.6],[9.2,8,9.2],'copper','r'); h.cube([-3.8,36.2,-3.8],[7.6,2,7.6],'copper'); h.cube([-1.4,38,-1.4],[2.8,1.6,2.8],'gold')
    port=faceart(['.====.','=3443=','=5445=','=4554=','=3443=','.====.'],**{'=':W('gold',4,False),'.':W('gold',2,False),'3':W('volt',2),'4':W('volt',3),'5':W('volt',5)})
    h.cube([-3,29.4,-6],[6,6,1.8],'gold','',{'north':port}); h.cube([-6,30.4,-2],[1.6,4,4],'gold','',{'west':port}); h.cube([4.4,30.4,-2],[1.6,4,4],'gold','',{'east':port})
    for i in range(3): h.cube([-.6,38+i*.4,-4+i*3],[1.2,4.4-i*.6,2.6],'coral','b',rot=[-16-i*10,0,0],pivot=[0,38,-3+i*3])
    def ar(a,x,q):
        for i in range(3): a.cube([x(6.4-i*.3,7.6-i*.8),21.6+i*2,-4.4+i*.5],[7.6-i*.8,2.6,8.8-i],'prism' if i%2==0 else 'reef','r' if i==0 else '')   # shell
        a.cube([x(9.6,3.4),27,-1],[3.4,2.6,2],'coral','b',rot=[0,0,q*-30]); a.cube([x(7.4,4.4),14.6,-2.2],[4.4,7.4,4.4],'reef','l'); a.cube([x(6.9,5.4),10.6,-2.8],[5.4,5,5.6],'copper','r'); a.cube([x(7.6,4),8.4,-2],[4,2.6,4],'slate')
        if q<0:                                                                     # trident
            a.cube([-10.4,8.8,-20],[1.6,1.6,36],'gold','l'); a.cube([-14,8.4,-22],[8.8,2.4,2.4],'gold','r')
            for t in(-13.8,-10.6,-7.4): a.cube([t,8.6,-30],[1.8,1.8,8.4],'prism','b'); a.cube([t+.3,8.9,-33],[1.2,1.2,3.4],'volt','*')
            a.cube([-10.8,8.4,15],[2.4,2.4,3],'coral')
        else:
            s=m.bone('shield','left_arm',(9.6,11,-3)); s.cube([4.6,3.6,-6.4],[10,14,1.6],'copper','r',{'north':faceart(['==========','=...44...=','=...44...=','=.444444.=','=...44...=','=...44...=','=...44...=','=4..44..4=','=44.44.44=','=.444444.=','=..4444..=','=...44...=','=........=','=========='],**{'=':W('gold',4,False),'4':W('volt',3),'.':W('reef',2,False)})}); s.cube([5.6,2,-6.2],[8,1.8,1.2],'copper'); s.cube([5.6,17.4,-6.2],[8,1.4,1.2],'gold')
    arms(m,9.4,24,ar); m.build(); return m

def regent():
    m=Model('sky_eclipse_regent',256); m.bone('root')
    side=lambda q:('sunny','marble','gold','sun') if q>0 else ('moony','scorch','obsid','violet')
    def lg(l,x,q):
        g,p,t,e=side(q); l.cube([x(1.2,3.4),6,-1.7],[3.4,8,3.4],'black','l'); l.cube([x(.8,4.2),2,-2.4],[4.2,7,4.8],p,'r'); l.cube([x(.7,4.4),0,-4.4],[4.4,2.8,7],p,'r'); l.cube([x(.6,4.6),8,-3],[4.6,2.6,1.6],t); l.cube([x(1.8,2.2),3,-2.8],[2.2,4,.6],e,'*')
    legs(m,14,2.8,lg)
    b=m.bone('body','root',(0,14,0)); b.cube([-4.6,13.4,-2.8],[9.2,3.2,5.6],'gold','r')
    for q in(-1,1):
        g,p,t,e=side(q); x=mir(q); b.cube([x(0,5.8),16.4,-3.6],[5.8,10,7.2],p,'r'); b.cube([x(0,6.4),25.4,-4.2],[6.4,2.4,8.4],t,'r'); b.cube([x(3.8,1.2),17.4,-4],[1.2,7.4,.8],e,'*')
        c=m.bone(('right' if q<0 else 'left')+'_coat','body',(q*3,15,0),[-6,0,q*6]); c.cube([x(.2,5.4),2.6,-3.8],[5.4,12.6,7.6],p,'v'); c.cube([x(.1,5.6),2,-4],[5.6,1.4,8],t)
        k=m.bone('cape_'+('r' if q<0 else 'l'),'body',(q*1,26.4,4),[-10,0,q*4]); k.cube([x(0,7),4,4],[7,22,.8],'sunny' if q>0 else 'velvet','v'); k.cube([x(0,7.2),3.4,3.9],[7.2,1.4,1],t)
        h2=q
    b.cube([-2.6,18.6,-4.8],[5.2,5.2,1.6],'gold','',{'north':faceart(['.===.','=655=','=6..=','=655=','.===.'],**{'=':W('gold',4,False),'5':W('sun',4),'6':W('sun',3),'.':W('black',0,False)})})
    h=m.bone('head','body',(0,27.4,0)); h.cube([-3.4,27.4,-3.4],[6.8,7,6.8],'black')
    for q in(-1,1):
        g,p,t,e=side(q); x=mir(q); h.cube([x(0,4),28,-4.2],[4,7,8.2],p); h.cube([x(1.2,2),30.6,-4.6],[2,1.2,.8],e,'*'); h.cube([x(0,4.4),34.4,-4.4],[4.4,1.6,8.8],t,'r')
        for i in range(3): h.cube([x(.4+i*1.4,1.1),35.6,-4+i*2.4],[1.1,5.4-i*1.1,1.4],g,'*b' if i==0 else 'b',rot=[0,0,-q*(5+i*9)],pivot=[q*(1+i*1.4),35.6,-3+i*2.4])
    s=m.bone('spin_z','body',(0,31,5.6)); ring(s,(0,31,5.6),9.4,16,'gold','b',1.4)
    for i in range(16):
        a=math.radians(i*22.5); g='sun' if math.cos(a)>=-.01 else 'violet'; s.cube([-.9,31+9,5],[1.8,3.4+i%2*2,1.2],g,'*b',rot=[0,0,i*22.5-90],pivot=[0,31,5.6])
    s.cube([-5,26,5.4],[10,10,.7],'black','b'); s.cube([-5,26,5.45],[10,10,.6],'black','b',rot=[0,0,45]); s.cube([0,26.6,5.2],[5.8,8.8,.6],'sun','*b')
    def ar(a,x,q):
        g,p,t,e=side(q); a.cube([x(5.6,5.6),22.4,-3.4],[5.6,5.4,6.8],p,'r'); a.cube([x(5.2,6.6),27,-4],[6.6,1.8,8],t,'r'); a.cube([x(9,2),28,-1],[2,6,2],g,'*b',rot=[0,0,-q*34],pivot=[q*10,28,0]); a.cube([x(6.4,3.6),15,-1.8],[3.6,7.6,3.6],'black','l'); a.cube([x(6,4.6),11.4,-2.4],[4.6,5.4,4.8],p,'r'); a.cube([x(6.6,3.2),9.4,-1.7],[3.2,2.4,3.4],t)
        if q<0:
            a.cube([-9.2,9.6,-5],[1.6,1.8,9],'black','l'); a.cube([-11.6,9,-6.6],[6.4,3,1.8],'gold','r'); a.cube([-9.1,7.6,-31],[1.4,5.6,24.4],'obsid','b'); a.cube([-9.3,8.4,-29.6],[1.8,1.6,22.6],'violet','*'); a.cube([-9.3,10.8,-29.6],[1.8,1.6,22.6],'sun','*'); a.cube([-9,8.6,-34.6],[1.2,3.4,4],'obsid','b'); a.cube([-9.4,9.4,4],[2,2.2,2],'gold')
        else:
            a.cube([6.2,4.6,-2.2],[4.4,4.4,4.4],'sun','*',rot=[0,45,0]); a.cube([7,5.4,-1.4],[2.8,2.8,2.8],'sunny','*',rot=[45,20,45])
    arms(m,8,25,ar); m.build(); return m

def tempest():
    m=Model('sky_tempest_engine',512); m.bone('root')
    def lg(l,x,q): l.cube([x(2.6,5),7,-2.6],[5,8,5.2],'slate','l'); l.cube([x(2,6.4),3,-3.6],[6.4,6.6,7.2],'copper','r'); l.cube([x(1.6,7.2),0,-5.6],[7.2,3.6,10.4],'slate','r'); l.cube([x(1.4,7.6),0,-6.6],[7.6,2,2.4],'copper','r'); l.cube([x(3.4,3.4),4.4,-4],[3.4,3,.6],'volt','*')
    legs(m,15,5,lg)
    b=m.bone('body','root',(0,15,0)); b.cube([-6,14,-4],[12,4,8],'slate','l'); b.cube([-8,17.6,-5],[16,3,10],'copper','r'); b.cube([-9.4,20.4,-6],[18.8,12,12],'slate','r'); b.cube([-10,31,-6.6],[20,3,13.2],'copper','r')
    b.cube([-5.4,21.4,-7.4],[10.8,9.4,1.8],'copper','r',{'north':faceart(['==--------==','=-344444443-','-34454445443','-34445444543','-44544554444','-34455444543','-34444454443','=-344544443-','==--------=='],**{'=':W('copper',4,False),'-':W('slate',1,False),'3':W('volt',1),'4':W('volt',3),'5':W('volt',5)})})
    for q in(-1,1):                                                                 # coils on the back
        x=mir(q); b.cube([x(4.4,3),30,5],[3,15,3],'slate','l')
        for i in range(5): b.cube([x(3.4+i*.1,5-i*.2),33+i*2.2,4+i*.1],[5-i*.2,1.1,5-i*.2],'copper')
        b.cube([x(2.8,6.2),44.4,3.4],[6.2,1.6,6.2],'gold','r'); b.cube([x(3.8,4.2),46,4.4],[4.2,4.2,4.2],'volt','*')
    b.cube([-7,20,5.6],[14,10,3.4],'copper','g l')
    h=m.bone('head','body',(0,33.6,0)); h.cube([-5,33.6,-5],[10,2,10],'copper','r'); h.cube([-4.4,35.4,-4.4],[8.8,5,8.8],'volt','*'); h.cube([-1.6,35.6,-1.6],[3.2,5.4,3.2],'star','*')
    for x0 in(-4.8,3.6): 
        for z0 in(-4.8,3.6): h.cube([x0,35.4,z0],[1.2,5.4,1.2],'slate')
    h.cube([-5,40.4,-5],[10,1.8,10],'copper','r'); h.cube([-3,42,-3],[6,1.6,6],'slate'); h.cube([-.7,43.4,-.7],[1.4,7,1.4],'gold'); h.cube([-1.3,49.6,-1.3],[2.6,2.6,2.6],'volt','*'); h.cube([-3.4,36.6,-5],[2.4,1.8,.8],'black'); h.cube([1,36.6,-5],[2.4,1.8,.8],'black')
    s=m.bone('spin_y','body',(0,24,0)); ring(s,(0,24,0),17,16,'volt','*b',.7,'y')
    for i in range(4): a=math.radians(i*90); s.cube([math.cos(a)*17-1.2,21,math.sin(a)*17-1.2],[2.4,6,2.4],'copper','r'); s.cube([math.cos(a)*17-.7,27,math.sin(a)*17-.7],[1.4,2.4,1.4],'volt','*')
    def ar(a,x,q):
        a.cube([x(9.8,8),27,-5],[8,7.4,10],'slate','r'); a.cube([x(9.4,9),33.4,-5.6],[9,2.2,11.2],'copper','r'); a.cube([x(12,3),35.4,-1.5],[3,5,3],'copper'); a.cube([x(11.6,3.8),40,-1.9],[3.8,3.6,3.8],'volt','*'); a.cube([x(11,5),19,-2.6],[5,8.6,5.2],'slate','l'); a.cube([x(9.8,7.4),10.4,-4],[7.4,9.4,8],'copper','r'); a.cube([x(10.2,6.6),14,-4.4],[6.6,1.6,8.8],'volt','*'); a.cube([x(9.4,8.2),9,-4.6],[8.2,2.4,9.2],'slate','r')
        for i in range(3): a.cube([x(9.8+i*2.6,1.9),4.6,-3.4],[1.9,5,2.4],'slate','b'); 
        a.cube([x(10.4,2.4),4.8,1.4],[2.4,4.8,2.4],'slate','b')
    arms(m,13,31,ar); m.build(); return m

def horologist():
    m=Model('sky_grand_horologist',512); m.bone('root')
    def lg(l,x,q): l.cube([x(1.2,3),2,-1.5],[3,15,3],'slate','v'); l.cube([x(.9,3.6),8,-2.2],[3.6,2.4,3.8],'gold','r'); l.cube([x(1,3.4),0,-4.6],[3.4,2.4,6.8],'black'); l.cube([x(.9,3.6),0,-5.4],[3.6,1.4,1.4],'gold')
    legs(m,17,2.8,lg)
    b=m.bone('body','root',(0,17,0)); b.cube([-4,16.4,-2.6],[8,3,5.2],'gold','r'); b.cube([-5.2,19,-3.4],[10.4,12,6.8],'velvet'); b.cube([-2.4,19.4,-4],[4.8,11.4,1],'ivory','v'); b.cube([-.6,20,-4.4],[1.2,10,.6],'gold','r'); b.cube([-6,30,-4],[12,2.2,8],'velvet','r')
    for q in(-1,1):
        x=mir(q); b.cube([x(2.2,3),20,-4.4],[3,11.4,1],'velvet',''); b.cube([x(2,.8),20,-4.6],[.8,11,.6],'gold'); b.cube([x(3.6,2.6),30.6,-2.6],[2.6,4.6,6.4],'velvet',rot=[0,0,-q*14])
        c=m.bone(('right' if q<0 else 'left')+'_coat','body',(q*2.6,18.4,.6),[-7,0,q*6]); c.cube([x(.1,5.4),3,-2.6],[5.4,15.6,6.4],'velvet','v'); c.cube([x(0,5.6),2.4,-2.8],[5.6,1.4,6.8],'gold')
    p=m.bone('pendulum','body',(2.6,21,-4.6),[0,0,8]); p.cube([2.4,14,-5],[.5,7,.5],'gold'); p.cube([1.2,11.4,-5.4],[2.8,2.8,1.2],'gold','',{'north':faceart(['.4.','454','.4.'],**{'4':W('chron',3),'5':W('chron',5)})})
    s=m.bone('spin_z','body',(0,27,6)); gear(s,(0,27,6),12.5,1.4,'gold',teeth=16,tw=2.4,hub=None,body=9.6); ring(s,(0,27,5.4),8.4,12,'chron','*b',.9)
    s=m.bone('spin_z2','body',(9.4,36,6.4)); gear(s,(9.4,36,6.4),5,1.2,'copper',teeth=10,hub='gold')
    h=m.bone('head','body',(0,32,0)); h.cube([-1.6,31.6,-1.6],[3.2,3,3.2],'gold','l'); h.cube([-5.6,34,-2.6],[11.2,11.2,5.2],'gold','r'); h.cube([-6.2,35.4,-2.2],[12.4,8.4,4.4],'gold'); h.cube([-4.2,32.8,-2.2],[8.4,13.6,4.4],'gold')
    face=[list('..=======..'),list('.=vvv#vvv=.'),list('=v.......v='),list('=v...#...v='),list('=v...#...v='),list('=#...ccc.#='),list('=v...c...v='),list('=v.......v='),list('=v.......v='),list('.=vvv#vvv=.'),list('..=======..')]
    h.cube([-5.5,34.1,-3.5],[11,11,1.2],'ivory','',{'north':faceart([''.join(r).replace('.','v') for r in face],**{'=':W('gold',4,False),'v':W('ivory',5),'#':W('black',0,False),'c':W('chron',2)})}); h.cube([-2.9,39.9,-4],[1.7,1.7,.7],'chron','*'); h.cube([1.2,39.9,-4],[1.7,1.7,.7],'chron','*')
    h.cube([-6.4,45,-4.4],[12.8,1.4,8.8],'velvet','r'); h.cube([-4,46.2,-3],[8,7,6],'velvet','v'); h.cube([-4.3,46.2,-3.3],[8.6,1.8,6.6],'gold'); h.cube([2.4,48,-4.2],[3,3,1],'gold','',{'north':faceart(['.4.','454','.4.'],**{'4':W('chron',3),'5':W('chron',5)})})
    def ar(a,x,q):
        a.cube([x(5.2,4.6),27,-2.6],[4.6,5,5.2],'velvet'); a.cube([x(4.8,5.8),31.2,-3.4],[5.8,1.8,6.8],'gold','r'); a.cube([x(6,3),18.4,-1.5],[3,9,3],'velvet'); a.cube([x(5.5,4),15.4,-2],[4,3.6,4],'ivory','v'); a.cube([x(5.4,4.2),18.4,-2.1],[4.2,1.2,4.2],'gold'); a.cube([x(6,3),12.8,-1.5],[3,3,3],'ivory')
        if q<0:                                                                     # the hour hand
            a.cube([-8.2,13.4,-24],[1.4,1.4,42],'black','l'); a.cube([-8.5,13.1,-8],[2,2,2],'gold'); a.cube([-8.1,11,-31],[1.2,6.2,8],'gold','r'); a.cube([-8,12.2,-36],[1,3.8,5.4],'gold'); a.cube([-7.9,13.2,-39.6],[.8,1.8,4],'chron','*'); a.cube([-8.4,12.4,-29],[1.8,3.4,4],'chron','*'); a.cube([-8.6,12.6,17],[2.2,3,3],'gold')
        else:
            s=m.bone('shield','left_arm',(7.6,14,-2)); gear(s,(7.6,13.6,-4),6.6,1.2,'gold',teeth=12,tw=1.4,hub=None,body=5.6); s.cube([3.6,9.6,-5.2],[8,8,.8],'ivory','',{'north':faceart(['.==#==.','=vv#vv=','vvv#vvv','#vv###v','vvvvvvv','=vvvvv=','.==#==.'],**{'=':W('gold',4,False),'.':W('gold',3,False),'v':W('ivory',4),'#':W('black',0,False)})})
    arms(m,7.4,30,ar); m.build(); return m

# ------------------------------------------------------------------ the small ones
def biped(id,hip,leg,body,arm,head,w=2.6,ax=5.6,ay=21.5,size=128):
    m=Model(id,size); m.bone('root'); legs(m,hip,w,leg); b=m.bone('body','root',(0,hip,0)); body(m,b); h=m.bone('head','body',(0,ay+1.5,0)); head(m,h); arms(m,ax,ay,lambda a,x,q:arm(m,a,x,q)); m.build(); return m
def gazer():
    def body(m,b):
        b.cube([-4,12,-2.4],[8,9.6,4.8],'night'); b.cube([-4.4,20.6,-3],[8.8,2,6],'gold','r'); b.cube([-4.3,11.4,-2.7],[8.6,1.8,5.4],'gold'); b.cube([-1.6,14.6,-3],[3.2,3.2,.8],'ice','*')
        for q in(-1,1): x=mir(q); c=m.bone(('right' if q<0 else 'left')+'_coat','body',(q*2.4,12.4,0),[-5,0,q*5]); c.cube([x(.1,4.4),2,-2.8],[4.4,10.6,5.8],'night','v'); c.cube([x(0,4.6),1.4,-3],[4.6,1.2,6.2],'gold')
    def head(m,h): h.cube([-3.2,23,-3.2],[6.4,6.2,6.4],'black'); h.cube([-3.8,23.2,-3],[7.6,7,7],'night'); h.cube([-2.4,30,-1.6],[4.8,2.4,5],'night',rot=[-18,0,0]); h.cube([-2,25,-5.4],[4,4,2.6],'gold','',{'north':faceart(['=44=','4554','4554','=44='],**{'=':W('gold',4,False),'4':W('ice',3),'5':W('ice',5)})})
    def arm(m,a,x,q):
        a.cube([x(4.2,3.4),12.6,-1.7],[3.4,9.6,3.4],'night'); a.cube([x(4,3.8),12,-1.9],[3.8,1.6,3.8],'gold'); a.cube([x(4.6,2.6),10,-1.3],[2.6,2.4,2.6],'gold')
        if q<0: c=m.bone('crossbow','right_arm',(-6,10.6,0)); c.cube([-7.4,9.4,-12],[2.8,2.8,16],'copper','r'); c.cube([-7.8,9,-14],[3.6,3.6,2.4],'gold','',{'north':faceart(['=44=','4554','4554','=44='],**{'=':W('gold',4,False),'4':W('ice',3),'5':W('ice',5)})}); c.cube([-7.7,9.1,-5],[3.4,3.4,1.4],'gold')
    return biped('sky_star_gazer',12,lambda l,x,q:(l.cube([x(1,3),1.6,-1.5],[3,10.4,3],'night','v'),l.cube([x(.8,3.4),0,-3],[3.4,2,5],'gold')),body,arm,head,2.2)
def diver():
    def body(m,b): b.cube([-4.8,11,-3],[9.6,10.4,6],'reef','r'); b.cube([-5.2,19.6,-3.6],[10.4,2.4,7.2],'copper','r'); b.cube([-3,13.4,-4],[6,5,1.2],'copper','r',{'north':faceart(['.44444','=45544','=44444','=45544','.4444.'],**{'4':W('cyan',3),'5':W('cyan',5)})}); b.cube([-3.6,12,3],[7.2,9.6,3.4],'cyan','*l'); b.cube([-3.9,20.8,2.8],[7.8,1.4,3.8],'copper'); b.cube([-3.9,11.4,2.8],[7.8,1.4,3.8],'copper')
    def head(m,h): h.cube([-4,22.4,-4],[8,1.6,8],'gold','r'); h.cube([-3.8,23.8,-3.8],[7.6,6.6,7.6],'copper','r'); h.cube([-3,30.2,-3],[6,1.4,6],'copper'); h.cube([-2.4,24.6,-5],[4.8,4.8,1.6],'gold','',{'north':faceart(['=444=','45444','44444','44454','=444='],**{'=':W('gold',4,False),'4':W('volt',2),'5':W('volt',5)})}); h.cube([-.6,31.4,-.6],[1.2,2,1.2],'gold')
    def arm(m,a,x,q):
        a.cube([x(4.8,4.4),17.6,-2.6],[4.4,4.6,5.2],'prism','r'); a.cube([x(5.2,3.4),11,-1.7],[3.4,7,3.4],'reef','l'); a.cube([x(4.8,4.4),7,-2.4],[4.4,4.6,4.8],'copper','r')
        if q<0: a.cube([-9,6.6,-6],[4,4.4,4],'slate','r'); [a.cube([-9+i*2.8,6+j*2.8,-9.4],[1.3,1.3,4],'steel','b') for i in(0,1) for j in(0,1)]
    return biped('sky_pressure_diver',11,lambda l,x,q:(l.cube([x(1,3.6),4,-1.9],[3.6,7,3.8],'reef','l'),l.cube([x(.7,4.4),0,-3.8],[4.4,4.4,6.4],'copper','r')),body,arm,head,2.6,6.4,20.5)
def harpooner():
    def body(m,b): b.cube([-3.8,12,-2.2],[7.6,9.6,4.4],'prism','r'); b.cube([-4.2,20.4,-2.8],[8.4,1.8,5.6],'coral'); b.cube([-4,11.6,-2.5],[8,1.6,5],'wood','r'); b.cube([-1.4,16,2.2],[2.8,9.6,2.4],'wood','v'); [b.cube([-1.1+i*1.3,24,2.8],[.8,4,.8],'steel') for i in range(2)]
    def head(m,h): h.cube([-3.4,22.6,-3.4],[6.8,6.8,6.8],'reef'); h.cube([-3.8,27.6,-3.8],[7.6,2.6,7.6],'coral','r'); h.cube([-.6,29.8,-3],[1.2,3.6,6.4],'coral','v'); h.cube([-3,24.6,-4],[6,2,1],'black','',{'north':faceart(['45..54','34..43'],**{'4':W('volt',3),'5':W('volt',5),'3':W('volt',1)})}); h.cube([-2.4,22.4,-4],[4.8,2,1.2],'prism','v')
    def arm(m,a,x,q):
        a.cube([x(3.9,3.8),18.6,-2.2],[3.8,3.6,4.4],'prism','r'); a.cube([x(4.2,3),12,-1.5],[3,7,3],'reef','l'); a.cube([x(4,3.4),9.8,-1.7],[3.4,3,3.4],'wood')
        if q<0: c=m.bone('crossbow','right_arm',(-5.8,10.4,0)); c.cube([-6.9,9.6,-9],[2.2,2.4,13],'wood','l'); c.cube([-11,10,-9],[10.4,1.2,1.6],'copper','b'); c.cube([-6.4,11.8,-15],[1.2,1.2,17],'steel'); c.cube([-7,11.2,-17.6],[2.4,2.4,3],'volt','*')
    return biped('sky_harpooner',12,lambda l,x,q:(l.cube([x(1,3),3,-1.5],[3,9,3],'reef','l'),l.cube([x(.8,3.5),0,-3.2],[3.5,3.6,5.2],'prism','r')),body,arm,head,2.2,5.4)
def acolyte():
    def body(m,b): 
        b.cube([-3.6,12,-2.2],[7.2,9.6,4.4],'velvet'); b.cube([-4.4,20,-3],[8.8,2.6,6],'obsid','r'); b.cube([-3.8,11.6,-2.5],[7.6,1.4,5],'gold'); b.cube([-1.4,15,-2.8],[2.8,2.8,.8],'violet','*')
        for q in(-1,1): x=mir(q); c=m.bone(('right' if q<0 else 'left')+'_coat','body',(q*2.4,12.4,0),[-4,0,q*6]); c.cube([x(.1,4.2),1,-2.6],[4.2,11.4,5.4],'velvet','v')
    def head(m,h): h.cube([-3,22.8,-3],[6,6,6],'black'); h.cube([-3.7,22.6,-3.4],[7.4,7.2,7.2],'velvet'); h.cube([-2.8,29.4,-3],[5.6,1.8,7.4],'velvet'); h.cube([-2.6,24,-3.8],[5.2,4,.8],'black','',{'north':faceart(['.....','54.45','.....','.4.4.'],**{'4':W('violet',3),'5':W('violet',5),'.':W('black',0,False)})}); [h.cube([mir(q)(1.2,1.2),30.6,-2],[1.2,4,1.4],'bone','b',rot=[-20,0,-q*24]) for q in(-1,1)]
    def arm(m,a,x,q): a.cube([x(3.7,3.2),12.6,-1.6],[3.2,9.4,3.2],'velvet'); a.cube([x(3.5,3.6),19.6,-2],[3.6,2.6,4],'obsid','r'); a.cube([x(4.1,2.4),10.4,-1.2],[2.4,2.4,2.4],'bone'); a.cube([x(4.7,1.2),10.8,-4],[1.2,1.2,6],'black'); a.cube([x(4.8,1),10.2,-11.6],[1,2.4,7.8],'obsid'); a.cube([x(4.7,1.2),10,-11],[1.2,.8,7],'violet','*')
    return biped('sky_umbral_acolyte',12,lambda l,x,q:(l.cube([x(1,2.8),1.6,-1.4],[2.8,10.4,2.8],'black','v'),l.cube([x(.8,3.2),0,-2.8],[3.2,2,4.6],'obsid')),body,arm,head,2,5.2)
def sentry():
    def body(m,b): b.cube([-4.4,12,-2.6],[8.8,9.6,5.2],'marble','r'); b.cube([-4.9,20,-3.2],[9.8,2.4,6.4],'gold','r'); b.cube([-4.6,11.4,-2.9],[9.2,1.8,5.8],'gold'); b.cube([-2,14.4,-3.4],[4,4,1],'sun','*'); s=m.bone('spin_z','body',(0,19,4)); ring(s,(0,19,4),6,12,'gold','b',1); [s.cube([-.6,24.6,3.6],[1.2,3,.9],'sun','*b',rot=[0,0,i*45],pivot=[0,19,4]) for i in range(8)]
    def head(m,h): h.cube([-3.6,22.4,-3.6],[7.2,7.4,7.2],'marble','r'); h.cube([-4,28.4,-4],[8,1.8,8],'gold','r'); h.cube([-3.7,24.6,-4],[7.4,2,1],'black','',{'north':faceart(['4444444','3555553'],**{'4':W('sun',2),'5':W('sun',5),'3':W('sun',2)})}); h.cube([-.7,30,-4],[1.4,4,7.6],'sunny','*v')
    def arm(m,a,x,q):
        a.cube([x(4.6,4.2),18,-2.6],[4.2,4.4,5.2],'gold','r'); a.cube([x(5,3.2),11.4,-1.6],[3.2,7,3.2],'marble','l'); a.cube([x(4.7,3.8),9,-1.9],[3.8,3.2,3.8],'gold')
        if q<0: c=m.bone('crossbow','right_arm',(-6.6,9.8,0)); c.cube([-7.3,8.8,-7],[1.4,2,8],'gold','l'); [c.cube([-7.1,9.8 if k>0 else 1.4,-6.8],[1,8.4,1.6],'gold','b',rot=[-k*20,0,0],pivot=[-6.6,9.8,-6]) for k in(-1,1)]; c.cube([-6.8,9.4,-14],[.8,.8,14],'sun','*')
    return biped('sky_solar_sentry',12,lambda l,x,q:(l.cube([x(1,3.2),4,-1.6],[3.2,8,3.2],'marble','l'),l.cube([x(.7,3.9),0,-3.4],[3.9,4.6,5.6],'gold','r')),body,arm,head,2.4,6)
def trooper():
    def body(m,b): b.cube([-5,11,-3],[10,10.6,6],'slate','r'); b.cube([-5.4,20,-3.6],[10.8,2.4,7.2],'copper','r'); b.cube([-2.6,13.6,-3.8],[5.2,5.2,1],'volt','*'); b.cube([-3,13,-3.7],[6,1,1],'copper'); b.cube([-3,18.6,-3.7],[6,1,1],'copper'); [b.cube([mir(q)(1.4,2),20,3],[2,9,2],'slate','l') for q in(-1,1)]; [b.cube([mir(q)(.9,3),22+i*2.2,2.5],[3,1,3],'copper') for q in(-1,1) for i in range(3)]; [b.cube([mir(q)(1.2,2.4),29,2.8],[2.4,2.4,2.4],'volt','*') for q in(-1,1)]
    def head(m,h): h.cube([-3.4,22.4,-3.4],[6.8,6,6.8],'slate','r'); h.cube([-3.8,27.8,-3.8],[7.6,1.8,7.6],'copper','r'); h.cube([-3.6,24.2,-3.9],[7.2,1.8,1],'volt','*'); h.cube([-.5,29.4,-.5],[1,4,1],'gold'); h.cube([-1,33,-1],[2,2,2],'volt','*')
    def arm(m,a,x,q): a.cube([x(5,4.4),17.6,-2.8],[4.4,4.8,5.6],'copper','r'); a.cube([x(5.5,3.4),11,-1.7],[3.4,7,3.4],'slate','l'); a.cube([x(4.9,4.6),6.4,-2.6],[4.6,5.2,5.2],'slate','r'); a.cube([x(5.2,4),8.4,-3],[4,1.4,6],'volt','*'); [a.cube([x(5.2+i*2.2,1),6.8,-9.6],[1,1.2,7.4],'steel','b') for i in(0,1)]
    return biped('sky_coil_trooper',11,lambda l,x,q:(l.cube([x(1.2,3.6),4,-1.8],[3.6,7,3.6],'slate','l'),l.cube([x(.8,4.6),0,-3.8],[4.6,4.6,6.4],'copper','r')),body,arm,head,2.8,6.8,20.5)
def hourhand():
    def body(m,b): b.cube([-4.2,12.6,-2.6],[8.4,10,5.2],'marble','r'); b.cube([-4.6,21.4,-3.2],[9.2,2,6.4],'gold','r'); b.cube([-4.4,12,-2.9],[8.8,1.6,5.8],'gold'); b.cube([-2.4,15,-3.4],[4.8,4.8,1],'ivory','',{'north':faceart(['=v#v=','vv#vv','vv##v','vvvvv','=vvv='],**{'=':W('gold',4,False),'v':W('ivory',5),'#':W('black',0,False)})}); s=m.bone('spin_z','body',(0,18,3.6)); gear(s,(0,18,3.6),5,1,'gold',teeth=10,hub='chron')
    def head(m,h): h.cube([-3.4,23.4,-3.4],[6.8,6.6,6.8],'marble','r'); h.cube([-3.7,28.8,-3.7],[7.4,1.8,7.4],'gold','r'); h.cube([-.8,24.4,-4],[1.6,5,1],'chron','*'); h.cube([-2.8,26.4,-3.9],[5.6,1.2,.8],'chron','*'); [h.cube([mir(q)(3.2,1.4),27,-.6],[1.4,6,2.4],'ivory','v',rot=[-14,0,-q*20]) for q in(-1,1)]
    def arm(m,a,x,q):
        a.cube([x(4.4,4),19,-2.5],[4,4.4,5],'gold','r'); a.cube([x(4.8,3),12,-1.5],[3,7.4,3],'marble','l'); a.cube([x(4.5,3.6),9.6,-1.8],[3.6,3,3.6],'gold')
        if q<0: a.cube([-6.8,10.2,-16],[1.2,1.2,26],'black','l'); a.cube([-7,8.2,-22],[1.6,5.2,6.4],'gold'); a.cube([-6.6,9.6,-26.4],[.8,2.4,4.6],'chron','*')
    return biped('sky_hour_hand',12.6,lambda l,x,q:(l.cube([x(1,3.2),4,-1.6],[3.2,8.6,3.2],'marble','l'),l.cube([x(.7,3.9),0,-3.4],[3.9,4.6,5.6],'gold','r')),body,arm,head,2.4,5.8,22.5)
def drone():
    m=Model('sky_orbit_drone',128); m.bone('root'); b=m.bone('body','root',(0,7,0)); b.cube([-3,4,-3],[6,6,6],'night','r',{'north':faceart(['.====.','=3443=','=4554=','=4554=','=3443=','.====.'],**{'=':W('gold',4,False),'3':W('ice',2),'4':W('ice',3),'5':W('ice',5)})}); b.cube([-2,3.2,-2],[4,7.6,4],'gold'); b.cube([-.6,10.4,-.6],[1.2,2.6,1.2],'gold')
    s=m.bone('spin_y','body',(0,7,0)); ring(s,(0,7,0),6.6,12,'gold','b',.9,'y'); [s.cube([math.cos(a)*6.6-1,6,math.sin(a)*6.6-1],[2,2,2],'star','*') for a in(0,2.1,4.2)]
    s=m.bone('spin_z','body',(0,7,0)); ring(s,(0,7,0),5,10,'ice','*b',.5); m.build(); return m
def minute():
    m=Model('sky_broken_minute',128); m.bone('root'); b=m.bone('body','root',(0,8,0)); gear(b,(0,8,0),5.4,1.4,'gold',teeth=12,tw=1.2,hub=None,body=4.6); b.cube([-3.6,4.4,-1.4],[7.2,7.2,.8],'ivory','',{'north':faceart(['=vv#v==','vvv#vv.','vvv#v..','v###vv.','vvvv#v.','=vvvv..','==vv=..'],**{'=':W('gold',4,False),'v':W('ivory',5),'#':W('chron',1),'.':W('black',0,False)})})
    s=m.bone('spin_y','body',(0,8,0)); [s.cube([math.cos(i*1.26)*7-1,5+(i*37%5),math.sin(i*1.26)*7-1],[2,2.6-i%2,1.4],'marble' if i%2 else 'gold','b',rot=[i*30,i*50,i*20]) for i in range(5)]
    s=m.bone('spin_z','body',(0,8,-2)); s.cube([-.5,7.5,-2.4],[1,6.4,.6],'chron','*'); s.cube([-.5,3.6,-2.5],[1,4.4,.6],'black'); m.build(); return m
def hound():
    m=Model('sky_volt_hound',128); m.bone('root')
    b=m.bone('body','root',(0,9,0)); b.cube([-3.6,7.4,-7],[7.2,6.4,8],'slate','r'); b.cube([-3,8,1],[6,5,7],'slate','l'); b.cube([-3.9,8.6,-4],[7.8,2,3],'copper','r'); b.cube([-3.3,9,4],[6.6,1.8,2.4],'copper','r')
    for i in range(4): b.cube([-.7,13.4-i*.3,-5.4+i*3],[1.4,4-i*.5,1.4],'copper'); b.cube([-1.1,17-i*.8,-5.8+i*3],[2.2,1.8,2.2],'volt','*')
    t=m.bone('tail','body',(0,12,8),[30,0,0]); t.cube([-.7,11.4,8],[1.4,1.4,7],'copper','l'); t.cube([-1.2,10.9,14.6],[2.4,2.4,2.4],'volt','*')
    h=m.bone('head','body',(0,12.4,-7)); h.cube([-3,10,-13],[6,5.4,6.4],'slate','r'); h.cube([-2.2,10.4,-17],[4.4,2.8,4.4],'copper','r'); h.cube([-2,9,-16.4],[4,1.4,5],'slate','v'); h.cube([-3.1,12.4,-13.4],[6.2,1.4,.8],'volt','*'); [h.cube([mir(q)(1.6,1.4),15,-10],[1.4,3.6,2],'copper','b',rot=[-20,0,-q*14]) for q in(-1,1)]
    for i in range(4):
        q=-1 if i%2==0 else 1; z=-5 if i<2 else 5; x=mir(q); l=m.bone('paw'+str(i),'root',(q*3,9,z)); l.cube([x(2,2.8),4.6,z-1.6],[2.8,5.4,3.2],'slate','l'); l.cube([x(2.2,2.4),1,z-1.2],[2.4,4.2,2.4],'copper'); l.cube([x(1.9,3),0,z-2.4],[3,1.6,4],'slate','r')
    m.build(); return m
BOSS=(cartographer,marshal,regent,tempest,horologist); SMALL=(gazer,diver,harpooner,acolyte,sentry,trooper,hourhand,drone,minute,hound)
if __name__=='__main__':
    Wd=Image.new('RGB',(360*5,560*2)); 
    for i,f in enumerate(BOSS):
        m=f(); sc=(9.4,9.4,8.6,7.4,7.6)[i]
        for r,(y,p) in enumerate(((-28,{'right_arm':[-22,0,0]}),(152,{}))): Wd.paste(m.preview(yaw=y,scale=sc,W=360,H=560,pose=p),(i*360,r*560))
    Wd.save('/tmp/boss.png'); Wd=Image.new('RGB',(300*5,420*2))
    for i,f in enumerate(SMALL): Wd.paste(f().preview(yaw=-30,scale=9.4,W=300,H=420,pose={'right_arm':[-22,0,0]}),(i%5*300,i//5*420))
    Wd.save('/tmp/small.png')
