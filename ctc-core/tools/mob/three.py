import sys; sys.path.insert(0,'/home/claude/work/mob')
from kit import *
Fi=lambda l,g=True:('fire',l,g); Cy=lambda l,g=True:('cyan',l,g)
K={'1':Fi(1),'2':Fi(2),'3':Fi(3),'4':Fi(4),'5':Fi(5),'a':Cy(1),'c':Cy(3),'C':Cy(4),'W':Cy(5),'#':('iron',0,False),'=':('iron',3,False),'-':('iron',4,False),'o':('brass',4,False),'O':('brass',2,False),'w':('canvas',5,False),'r':('cloth',3,False),'k':('black',0,False)}
art=lambda *r:{'key':K,'rows':list(r)}
# ---------------------------------------------------------------- Sail Skirmisher
m=Model('sky_sail_skirmisher'); root=m.bone('root')
for side,sx in (('right',-1),('left',1)):
    l=m.bone(side+'_leg','root',(sx*2.2,13,0)); x=lambda a,w: a if sx>0 else -a-w
    l.cube([x(1.2,2),6,-1],[2,7,2],'steel','l'); l.cube([x(.9,2.6),5.4,-1.6],[2.6,2.4,3],'brass'); l.cube([x(1.2,2),1.5,-.6],[2,4.5,2],'iron')
    l.cube([x(.8,2.8),0,-4],[2.8,1.8,5.6],'wood','v'); l.cube([x(.8,2.8),1.2,-1.4],[2.8,1.6,3],'brass')
b=m.bone('body','root',(0,13,0))
b.cube([-3,12.4,-2],[6,2.4,4],'brass','r'); b.cube([-1.5,14.5,-1.5],[3,3,3],'iron','l')                # hips, spine
b.cube([-4.5,16.5,-2.8],[9,7.5,5.6],'wood','v'); b.cube([-4.8,17,-3.1],[9.6,1.2,6.2],'brass'); b.cube([-4.8,22.3,-3.1],[9.6,1.2,6.2],'brass')
b.cube([-2,18.4,-3.7],[4,3.6,1],'brass','',{'north':art('OooO','oCWo','ocCo','OooO')})                 # porthole
b.cube([-3.4,24,-2.2],[6.8,1,4.4],'cloth'); b.cube([2.2,20.6,-3.6],[1.6,4,.8],'cloth')                    # neckerchief
b.cube([-1,14,2.6],[2,17,1.6],'wood','v')                                                                 # mast
for side,sx in (('right',-1),('left',1)):
    s=m.bone(side+'_sail','body',(sx*1,28,3.6),[0,sx*22,sx*-10]); x=lambda a,w: a if sx>0 else -a-w
    s.cube([x(0,11),29,3],[11,1,1],'wood','b'); s.cube([x(0,9),17,3],[9,1,1],'wood','b')
    s.cube([x(1,9.5),24,3.3],[9.5,5,.5],'canvas','v'); s.cube([x(1,8.5),18,3.3],[8.5,6,.5],'canvas','v'); s.cube([x(4,3),21,3.2],[3,3,.7],'cloth'); s.cube([x(10.4,1.2),28.4,2.8],[1.2,2,1.4],'brass')
h=m.bone('head','body',(0,24.6,0))
h.cube([-3.5,25,-3.5],[7,6,7],'steel','r',{'north':art('-------','-######','=#CC#CC'[:7],'=#cC#cC'[:7],'=######','-=-=-=-')})
h.cube([-3.9,29.6,-3.9],[7.8,2.2,7.8],'cloth'); h.cube([-3.3,31.6,-3.3],[6.6,.8,6.6],'cloth'); h.cube([2.6,28.6,3.4],[1.2,2.4,3],'cloth',rot=[-25,0,0]); h.cube([1.4,28.2,3.2],[1.2,2,3.6],'cloth',rot=[-40,0,0])
h.cube([-2.4,24.6,-4.3],[4.8,1.6,1],'brass','v'); h.cube([.2,27,-4.3],[3.4,3,1],'brass','',{'north':art('oOo','OWO','oOo')})   # monocle
r=m.bone('right_arm','body',(-5.6,22.4,0))
r.cube([-7.4,20.8,-1.7],[3,3.4,3.4],'brass','r'); r.cube([-6.9,15.6,-1],[2,5.4,2],'steel','l'); r.cube([-7.1,11.6,-1.2],[2.4,4.4,2.4],'wood','v'); r.cube([-7.3,10.4,-1.5],[2.8,1.6,3],'iron')
x=m.bone('crossbow','right_arm',(-6,11,0)); x.cube([-6.9,9.6,-11],[1.8,2,15],'wood','v'); x.cube([-6.6,11.4,-12.5],[1.2,1,13],'iron')
x.cube([-10.5,10,-10.5],[9,1.2,1.4],'steel','',rot=[0,0,0]); x.cube([-12.6,10,-9.6],[2.6,1.2,1.4],'steel'); x.cube([-2,10,-9.6],[2.6,1.2,1.4],'steel'); x.cube([-12,10.4,-3.4],[11.6,.4,.4],'canvas','b')
x.cube([-6.5,12.2,-15],[1,1,12],'brass','b'); x.cube([-7,11.7,-16.4],[2,2,1.6],'cyan','*'); x.cube([-5.2,9.4,-2],[2,2.6,2.6],'copper')
l=m.bone('left_arm','body',(5.6,22.4,0))
l.cube([4.4,20.8,-1.7],[3,3.4,3.4],'brass','r'); l.cube([4.9,15.6,-1],[2,5.4,2],'steel','l'); l.cube([4.7,11.6,-1.2],[2.4,4.4,2.4],'wood','v'); l.cube([4.5,10,-1.5],[2.8,2,3],'iron')
m.build(); sail=m
# ---------------------------------------------------------------- Cog Crawler
m=Model('sky_cog_crawler'); root=m.bone('root')
b=m.bone('body','root',(0,8,0))
b.cube([-5,6,-4],[10,6,9],'copper','r'); b.cube([-4,5,-3],[8,8,7],'iron'); b.cube([-5.4,8,-4.4],[10.8,1.4,9.8],'brass')
b.cube([-3.5,11.6,-3],[7,1.6,6],'brass','r'); b.cube([-2,12.8,-1.4],[4,1,3],'fire','*')
g=m.bone('spin_y','body',(0,14.2,0)); gear(g,(0,14.2,0),7.5,1.6,axis='y',teeth=12)
a=m.bone('abdomen','body',(0,9,5),[-14,0,0]); a.cube([-5,6,5],[10,8,9],'copper','r'); a.cube([-4,5,6],[8,10,7],'copper'); a.cube([-5.5,9,4.6],[11,1.5,9.8],'brass'); a.cube([-3.5,7,13.4],[7,6,1.4],'iron','g',{'south':art('=======','=2#3#2=','=3#4#3=','=3#4#3=','=2#3#2=','=======')})
k=m.bone('spin_z','body',(0,18.5,12)); k.cube([-.7,17.8,10],[1.4,1.4,6],'steel'); k.cube([-4.5,16.5,15],[3.6,4,1.2],'brass'); k.cube([.9,16.5,15],[3.6,4,1.2],'brass'); k.cube([-1.2,17.6,15],[2.4,1.8,1.2],'brass')
a.cube([-1.5,13,9],[3,5,3],'iron')
h=m.bone('head','body',(0,8.5,-4))
h.cube([-3.5,5.5,-10],[7,6,6],'iron','r',{'north':art('#######','#cW#Wc#','#aC#Ca#','##W#W##','##c#c##','#######')})
h.cube([-3.9,10.8,-10.4],[7.8,1.2,6.8],'brass'); h.cube([-3.6,2.6,-11],[1.6,3.6,2],'steel',rot=[18,0,-10]); h.cube([2,2.6,-11],[1.6,3.6,2],'steel',rot=[18,0,10]); h.cube([-1.5,4.8,-10.6],[3,1.6,1],'brass')
for i in range(8):
    sx=-1 if i%2==0 else 1; n=i//2; z=-3.2+n*2.5; yaw=(38,13,-13,-38)[n]
    L=m.bone(f'leg{i}','body',(sx*4.5,8.5,z),[0,sx*yaw,0]); q=lambda a,w: a if sx>0 else -a-w
    L.cube([q(4,3),7.2,z-1.3],[3,2.6,2.6],'brass'); L.cube([q(6,7.5),7.8,z-.8],[7.5,1.6,1.6],'copper',rot=[0,0,sx*28],pivot=[sx*6,8.5,z])
    L.cube([q(11.6,2.6),10.6,z-1.2],[2.6,2.6,2.4],'brass'); L.cube([q(12.3,1.4),3,z-.7],[1.4,9,1.4],'steel','b',rot=[0,0,sx*14],pivot=[sx*13,12,z]); L.cube([q(14,1),0,z-.5],[1,4.4,1],'iron','b',rot=[0,0,sx*14],pivot=[sx*14.5,4,z])
m.build(); cog=m
# ---------------------------------------------------------------- Steam Foreman
m=Model('sky_steam_foreman',192); root=m.bone('root')
for side,sx in (('right',-1),('left',1)):
    l=m.bone(side+'_leg','root',(sx*4.5,10,0)); x=lambda a,w: a if sx>0 else -a-w
    l.cube([x(2,5),5,-2.5],[5,5.5,5],'iron','l'); l.cube([x(1.4,6.2),5.4,-3.1],[6.2,2.6,6.2],'brass','r'); l.cube([x(1.2,6.6),0,-5],[6.6,4.6,8.6],'steel','r'); l.cube([x(1.2,6.6),0,-6],[6.6,2.6,1.2],'brass'); l.cube([x(3,3),3.8,2.6],[3,5,1.6],'copper')
b=m.bone('body','root',(0,10,0))
b.cube([-6,9.6,-4],[12,3,8],'iron','r'); b.cube([-8,12,-5.5],[16,12.5,11],'steel','r'); b.cube([-7,13,-6.6],[14,10,2],'iron','r')
b.cube([-8.4,12.4,-5.9],[16.8,1.6,11.8],'brass'); b.cube([-9,22,-6],[18,3,12],'brass','r')
b.cube([-3.5,14,-7.8],[7,7,1.6],'brass','r',{'north':art('OoooooO','o34543o','o45554o','o55#55o','o45554o','o34543o','OoooooO')})      # furnace heart
b.cube([-6.6,15,-7.3],[2.2,5,1],'copper','l'); b.cube([4.4,15,-7.3],[2.2,5,1],'copper','l'); b.cube([-5,11,-5.2],[10,2,1],'wood','v')
b.cube([-5,13,5],[10,9,4],'copper','r'); b.cube([-5.4,15,4.8],[10.8,1.4,4.6],'brass'); b.cube([-5.4,19,4.8],[10.8,1.4,4.6],'brass')
for sx in (-1,1):
    x=lambda a,w: a if sx>0 else -a-w
    b.cube([x(4.5,4),24,2.5],[4,9.5,4],'iron','l'); b.cube([x(4,5),32.6,2],[5,2,5],'brass','r'); b.cube([x(5.2,2.6),34.4,3.2],[2.6,.5,2.6],'fire','b*'); b.cube([x(4.2,4.6),27,2.2],[4.6,1.4,4.6],'copper')
h=m.bone('head','body',(0,24.5,-1.5))
h.cube([-4,24.5,-6],[8,6.5,8],'steel','r',{'north':art('--------','########','#445##44','#455##54','########','=o=oo=o=','=O=OO=O=')})
h.cube([-4.8,30,-6.8],[9.6,1.2,9.6],'brass'); h.cube([-4.2,31,-6.2],[8.4,2.6,8.4],'brass'); h.cube([-3,33.4,-5],[6,1.2,6],'brass'); h.cube([-1,31.2,-6.9],[2,2.6,9.2],'copper')          # hard hat
h.cube([-1.5,31.4,-8],[3,2.4,1.4],'steel','',{'north':art('-55','555','-5-')}); h.cube([-4.6,24,-5],[1,4,4],'brass'); h.cube([3.6,24,-5],[1,4,4],'brass')
r=m.bone('right_arm','body',(-11,22,0))
r.cube([-16,18.5,-4],[7,7,8],'brass','r'); r.cube([-15,24.6,-3],[5,1.6,6],'steel'); r.cube([-14.5,12,-2],[4,7,4],'iron','l'); r.cube([-15.4,7.5,-3],[6,5.5,6],'steel','r'); r.cube([-15.8,10.6,-3.4],[6.8,1.4,6.8],'copper'); r.cube([-15,5,-2.6],[5.2,3,5.2],'soot','r')
q=m.bone('hammer','right_arm',(-12.4,6.4,0)); q.cube([-13.3,5.5,-15],[1.8,1.8,20],'wood','v'); q.cube([-13.7,5.1,4],[2.6,2.6,1.6],'brass')
q.cube([-15.4,1.6,-20],[6,10,6.4],'iron','r'); q.cube([-15.9,10.4,-20.5],[7,2.4,7.4],'brass','r'); q.cube([-15.9,.4,-20.5],[7,2.4,7.4],'brass','r'); q.cube([-14.4,4,-20.7],[4,5,1],'fire','*'); q.cube([-14.4,4,-14],[4,5,1],'fire','*')
l=m.bone('left_arm','body',(11,22,0))
l.cube([9,18.5,-4],[7,7,8],'brass','r'); l.cube([10,24.6,-3],[5,1.6,6],'steel'); l.cube([10.5,12,-2],[4,7,4],'iron','l'); l.cube([9.4,6.5,-3.4],[6.8,6.5,6.8],'steel','r'); l.cube([9,10.6,-3.8],[7.6,1.4,7.6],'copper'); l.cube([10,3,-3.4],[5.6,3.8,6.8],'soot','r'); l.cube([9.6,3.6,-4.6],[6.4,2.8,1.4],'brass','r')
m.build(); fore=m
if __name__=='__main__': sheet([(cog,{}),(sail,{'right_arm':[-55,0,0],'crossbow':[55,0,0],'left_arm':[-20,0,0]})],'/home/claude/work/mob/three.png')
