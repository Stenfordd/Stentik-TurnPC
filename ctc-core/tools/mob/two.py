import sys; sys.path.insert(0,'/home/claude/work/mob')
from kit import *
Fi=lambda l,g=True:('fire',l,g); Cy=lambda l,g=True:('cyan',l,g)
K={'1':Fi(1),'2':Fi(2),'3':Fi(3),'4':Fi(4),'5':Fi(5),'a':Cy(1),'c':Cy(3),'C':Cy(4),'W':Cy(5),'#':('iron',0,False),'=':('iron',3,False),'-':('iron',4,False),'o':('brass',4,False),'O':('brass',2,False),'w':('canvas',5,False),'r':('cloth',3,False),'k':('black',0,False),'v':('canvas',4,False)}
art=lambda *r:{'key':K,'rows':list(r)}
# ---------------------------------------------------------------- Gale Captain
m=Model('sky_gale_captain',192); root=m.bone('root')
for side,sx in (('right',-1),('left',1)):
    l=m.bone(side+'_leg','root',(sx*2.8,13,0)); x=lambda a,w: a if sx>0 else -a-w
    l.cube([x(1.4,2.8),7,-1.4],[2.8,6,2.8],'steel','l'); l.cube([x(.9,3.8),2,-1.9],[3.8,6,3.8],'soot'); l.cube([x(.6,4.4),7,-2.2],[4.4,1.6,4.4],'brass'); l.cube([x(.8,4),0,-3.8],[4,2.6,6.2],'soot'); l.cube([x(.8,4),0,-4.8],[4,1.8,1.2],'brass')
b=m.bone('body','root',(0,13,0))
b.cube([-4,12.4,-2.6],[8,2.6,5.2],'brass','r'); b.cube([-4.8,14.8,-3],[9.6,9.4,6],'green')
b.cube([-2.4,15.6,-3.9],[4.8,7.6,1.4],'brass','r',{'north':art('OoooO','ocCco','oCWCo','oWCWo','oCWCo','ocCco','oacao','OoooO')})    # wind glass
b.cube([-5.2,14.6,-3.6],[2.6,9.6,1.2],'green','',{'north':art('GGo','GGo')}); b.cube([2.6,14.6,-3.6],[2.6,9.6,1.2],'green')
b.cube([-5.4,23.4,-3.4],[10.8,1.6,6.8],'brass'); b.cube([-4.4,24.8,1],[8.8,3,2.6],'green'); b.cube([-3.6,24.6,-3],[7.2,1.2,5],'canvas','v')         # collar
for sx in (-1,1):
    x=lambda a,w: a if sx>0 else -a-w
    c=m.bone(('right' if sx<0 else 'left')+'_coat','body',(sx*3,14.6,1.5),[-10,0,sx*5]); c.cube([x(.3,5.4),4.4,-1.6],[5.4,10.4,5],'green','v'); c.cube([x(.2,5.6),4,-1.8],[5.6,1.2,5.4],'brass')
p=m.bone('pack','body',(0,19,3)); p.cube([-3,15.5,3],[6,7,3.4],'copper','r'); p.cube([-3.3,18.4,2.9],[6.6,1.3,3.8],'brass'); p.cube([-.8,18.2,6.4],[1.6,1.6,2],'steel')
s=m.bone('spin_z','pack',(0,19,8))
for i in range(4): s.cube([-1.3,20,7.8],[2.6,7.4,.7],'canvas','v',rot=[0,0,90*i] if i else None,pivot=[0,19,8]); s.cube([-1.3,26.4,7.6],[2.6,1.2,1.1],'brass','',rot=[0,0,90*i] if i else None,pivot=[0,19,8])
s.cube([-1.6,17.4,7.4],[3.2,3.2,1.8],'brass')
h=m.bone('head','body',(0,25,0))
h.cube([-3.6,25.4,-3.6],[7.2,6.6,7.2],'steel','r',{'north':art('--------','-######-','-#CW#WC#','-#cC#Cc#','-######-','--####--','--------')})
h.cube([-3,25,-4.6],[6,2.6,1.2],'canvas','v'); h.cube([-2.4,23.4,-4.5],[4.8,2,1],'canvas','v')                # beard of ropes
h.cube([-5.6,31.4,-5],[11.2,1.4,10],'soot','r'); h.cube([-5.8,32,-5.6],[11.6,3.4,1.6],'soot','',{'north':art('OOOOoooooOOO','####oWCo####','####oooo####','OOOOOOOOOOOO')}); h.cube([-6.2,32,3.6],[12.4,4,1.6],'soot'); h.cube([-6.2,32,-4.4],[1.6,3,8.4],'soot'); h.cube([4.6,32,-4.4],[1.6,3,8.4],'soot'); h.cube([-4,32.6,-3.6],[8,3,7],'soot')
h.cube([-6.6,35.6,3.4],[13.2,.9,2],'brass'); h.cube([4.4,33,-2],[1,5.6,2.4],'cloth',rot=[-20,0,-14]); h.cube([4.8,33,0],[1,4.6,2.2],'cloth',rot=[-45,0,-18])
r=m.bone('right_arm','body',(-6.2,22.6,0))
r.cube([-9.2,20.4,-2.4],[4.4,4,4.8],'green'); r.cube([-9.8,24,-2.8],[5.4,1.2,5.6],'brass','r'); r.cube([-9.7,22.8,-2.9],[.8,1.6,5.8],'brass','v'); r.cube([-8.4,14.6,-1.6],[3.2,6.4,3.2],'green'); r.cube([-8.9,13.4,-2.1],[4.2,2,4.2],'brass'); r.cube([-8.3,10.8,-1.6],[3,3,3.2],'iron')
q=m.bone('blade','right_arm',(-6.8,12,0)); q.cube([-7.6,11.4,-3.4],[1.6,1.6,6],'wood'); q.cube([-9,10.4,-4.4],[4.4,3.6,1.2],'brass','r'); q.cube([-7.2,10.8,-17],[.8,3,12.8],'steel'); q.cube([-7.2,12,-20.6],[.8,2.6,4],'steel'); q.cube([-7.3,10.6,-16.6],[1,.8,11],'cyan','*')
l=m.bone('left_arm','body',(6.2,22.6,0))
l.cube([4.8,20.4,-2.4],[4.4,4,4.8],'green'); l.cube([4.4,24,-2.8],[5.4,1.2,5.6],'brass','r'); l.cube([8.9,22.8,-2.9],[.8,1.6,5.8],'brass','v'); l.cube([5.2,14.6,-1.6],[3.2,6.4,3.2],'green'); l.cube([4.7,13.4,-2.1],[4.2,2,4.2],'brass'); l.cube([5.3,11.2,-1.6],[3,2.6,3.2],'iron')
l.cube([6,8.6,-.6],[1.4,2.8,1.4],'steel','b'); l.cube([6,8,-3],[1.4,1.2,3.4],'steel','b'); l.cube([6,8,-3.4],[1.4,2.6,1.2],'steel','b')                                       # hook
m.build(); gale=m
# ---------------------------------------------------------------- Gear Warden
m=Model('sky_gear_warden',192); root=m.bone('root')
for side,sx in (('right',-1),('left',1)):
    l=m.bone(side+'_leg','root',(sx*4,11.5,0)); x=lambda a,w: a if sx>0 else -a-w
    l.cube([x(2,4),6,-2],[4,6,4],'iron','l'); l.cube([x(1.6,5),3,-2.8],[5,5,5.4],'steel','r'); l.cube([x(1.4,5.4),0,-4],[5.4,3.4,7.2],'iron','r'); l.cube([x(1.4,5.4),0,-4.8],[5.4,2,1],'brass'); gear(l,(sx*4.1,8.4,-3),2.4,1,teeth=8,hub='copper')
b=m.bone('body','root',(0,11.5,0))
b.cube([-5,11,-3],[10,3,6],'brass','r'); b.cube([-6.5,13.6,-4.2],[13,11,8.4],'steel','r'); b.cube([-7,22,-4.8],[14,3,9.6],'brass','r'); b.cube([-5.5,12.6,-4.6],[11,2.4,9.2],'copper')
b.cube([-4,14.8,-5],[8,7,1],'iron','r'); g=m.bone('spin_z','body',(0,18.3,-5.4)); gear(g,(0,18.3,-5.4),3.4,1,teeth=8,hub='fire')
g=m.bone('spin_z2','body',(0,19,5.6)); gear(g,(0,19,5.6),6.4,1.6,teeth=12,mat='copper',hub='brass'); b.cube([-1.4,17.6,4],[2.8,2.8,2],'iron')
h=m.bone('head','body',(0,24.6,0))
h.cube([-3.4,24.6,-3.4],[6.8,2,6.8],'iron'); h.cube([-4.5,26,-3.8],[9,8,7.6],'brass','r'); h.cube([-3.6,25.4,-4],[7.2,9.2,8],'brass'); 
h.cube([-3.5,26.5,-4.8],[7,7,1],'brass','',{'north':art('OovvvoO','ovv#vvo','vvv#vvv','v3v##3v','vvvvvvv','ovvvvvo','OovvvoO')})                          # clock face
h.cube([-2,34.4,-2],[4,1.6,4],'copper'); h.cube([-.7,35.8,-.7],[1.4,2,1.4],'brass'); h.cube([-6,29,-1.6],[1.6,3.2,3.2],'copper'); h.cube([4.4,29,-1.6],[1.6,3.2,3.2],'copper')
r=m.bone('right_arm','body',(-8.6,22.4,0))
r.cube([-13,19.6,-3.4],[6.4,6,6.8],'steel','r'); r.cube([-13.4,24.4,-3.8],[7.2,1.6,7.6],'brass','r'); r.cube([-11.6,13.6,-1.8],[3.6,6.4,3.6],'iron','l'); r.cube([-12.2,9.4,-2.4],[4.8,5,4.8],'brass','r'); r.cube([-11.8,7,-2],[4,2.8,4],'soot')
q=m.bone('wrench','right_arm',(-9.8,8.4,0)); q.cube([-10.7,7.5,-15],[1.8,1.8,19],'steel','l'); q.cube([-11.1,7.1,3.6],[2.6,2.6,1.6],'brass'); q.cube([-11,4.8,-18.6],[2.4,7.2,4],'steel','r'); q.cube([-11,10.4,-22.6],[2.4,2.4,4.4],'steel'); q.cube([-11,4,-22.6],[2.4,2.4,4.4],'steel'); q.cube([-11.2,7.2,-17.6],[2.8,2.4,2.4],'fire','*')
l=m.bone('left_arm','body',(8.6,22.4,0))
l.cube([6.6,19.6,-3.4],[6.4,6,6.8],'steel','r'); l.cube([6.2,24.4,-3.8],[7.2,1.6,7.6],'brass','r'); l.cube([8,13.6,-1.8],[3.6,6.4,3.6],'iron','l'); l.cube([7.4,9.4,-2.4],[4.8,5,4.8],'brass','r'); l.cube([7.8,7,-2],[4,2.8,4],'soot')
s=m.bone('shield','left_arm',(9.8,12,-3)); gear(s,(9.8,12.5,-4),9.2,1.6,teeth=12,mat='brass',hub=None); gear(s,(9.8,12.5,-4.9),5.6,1,teeth=8,mat='iron',hub=None); s.cube([8,10.7,-6.3],[3.6,3.6,1.4],'fire','',{'north':art('3443','4554','4554','3443')}); s.cube([9,11.7,-3.2],[1.6,1.6,2],'steel')
m.build(); gearw=m
if __name__=='__main__': sheet([(gale,{'right_arm':[-20,0,0]}),(gearw,{'right_arm':[-20,0,0],'left_arm':[-30,0,0]})],'/home/claude/work/mob/two.png')
