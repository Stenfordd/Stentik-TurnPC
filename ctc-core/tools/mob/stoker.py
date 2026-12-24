import sys; sys.path.insert(0,'/home/claude/work/mob')
from kit import *
m=Model('sky_boiler_stoker')
root=m.bone('root')
F=lambda l,g=True:('fire',l,g)
K={'1':F(1),'2':F(2),'3':F(3),'4':F(4),'5':F(5),'#':('iron',0,False),'=':('iron',3,False),'-':('iron',4,False),'o':('brass',4,False),'O':('brass',2,False),'w':('canvas',5,False),'r':('cloth',3,False),'k':('black',0,False)}
for side,sx in (('right',-1),('left',1)):
    l=m.bone(side+'_leg','root',(sx*3.5,8,0)); x=lambda a,w: a if sx>0 else -a-w
    l.cube([x(2,3),3,-1.5],[3,5,3],'iron','l'); l.cube([x(1.5,4),5,-2],[4,2,4],'brass')
    l.cube([x(1,5),0,-4],[5,3,7],'soot','r'); l.cube([x(1,5),0,-5],[5,2,1],'brass')
b=m.bone('body','root',(0,8,0))
b.cube([-6,8,-5],[12,14,10],'copper','r')                      # boiler, three boxes make it round
b.cube([-7,9,-3.5],[14,12,7],'copper'); b.cube([-4.5,9,-6],[9,12,12],'copper')
b.cube([-7.3,10,-3.8],[14.6,1.6,7.6],'brass','r'); b.cube([-6.3,10,-5.3],[12.6,1.6,10.6],'brass'); b.cube([-4.8,10,-6.3],[9.6,1.6,12.6],'brass')
b.cube([-7.3,18.4,-3.8],[14.6,1.6,7.6],'brass'); b.cube([-6.3,18.4,-5.3],[12.6,1.6,10.6],'brass'); b.cube([-4.8,18.4,-6.3],[9.6,1.6,12.6],'brass')
b.cube([-4,11,-7.4],[8,7,1.5],'iron','',{'north':{'key':K,'rows':['--======','=333443#','=3#4#53#','=4#5#53#','=3#5#43#','=2#3#32#','=#######']}})
b.cube([3.5,13.5,-8],[1,2,1],'brass')                          # door latch
b.cube([-5,22,-4],[10,1.5,8],'brass','r')                      # collar
b.cube([-2,19.3,-7],[4,3,1],'brass','',{'north':{'key':K,'rows':['owwo','wwrw','OwwO']}})   # pressure gauge
b.cube([-3,10,5.5],[6,9,3],'wood','v'); b.cube([-3.4,13,5.3],[6.8,1.4,3.6],'iron')         # coal box on the back
b.cube([-2.5,18.5,6],[5,1.5,2],'soot','b')
c=m.bone('chimney','body',(4.5,21,3)); c.cube([3,20,1.5],[3,13,3],'iron','l'); c.cube([2.5,32,1],[4,2,4],'brass','r'); c.cube([3.5,33.6,2],[2,.6,2],'fire','b*'); c.cube([2.6,22.5,1.1],[3.8,1.2,3.8],'copper')
p=m.bone('pipe','body',(-5,20,3)); p.cube([-5.5,19,2],[2,6,2],'copper'); p.cube([-5.5,24,-1],[2,2,3.2],'copper'); p.cube([-6,23.4,-1.6],[3,3,1],'brass')
h=m.bone('head','body',(0,23,0))
h.cube([-4,23,-4],[8,6,8],'iron','r',{'north':{'key':K,'rows':['========','########','#455554#','#344443#','########','=#=#=#=#']}})
h.cube([-4.5,28,-4.5],[9,1.4,9],'brass','r'); h.cube([-3,29.4,-3],[6,1.6,6],'copper'); h.cube([-1,31,-1],[2,1.2,2],'brass')
v=m.bone('wheel','head',(0,32,0)); v.cube([-2.5,32.2,-.5],[5,1,1],'cloth'); v.cube([-.5,32.2,-2.5],[1,1,5],'cloth')            # valve wheel
h.cube([-4.8,24,-1.5],[.8,3,3],'brass'); h.cube([4,24,-1.5],[.8,3,3],'brass')
h.cube([-3,22.6,-4.8],[6,1.8,1],'brass','v')                                             # breather
r=m.bone('right_arm','body',(-8.5,19.5,0))
r.cube([-11.5,17,-2.5],[4.5,5,5],'brass','r'); r.cube([-10.5,11.5,-1.5],[3,6,3],'iron','l'); r.cube([-11,8,-2],[4,4,4],'copper'); r.cube([-11.5,6,-2.5],[5,3,5],'soot','r')
s=m.bone('shovel','right_arm',(-9,7.5,0)); s.cube([-9.7,6.8,-13],[1.4,1.4,19],'wood','b'); s.cube([-10.5,6.3,5.5],[3,2.4,1.4],'brass')
s.cube([-12.5,6,-20],[7,1,7.5],'steel'); s.cube([-12.5,7,-20],[1,1.5,7.5],'steel'); s.cube([-6.5,7,-20],[1,1.5,7.5],'steel'); s.cube([-12.5,7,-13],[7,1.5,1],'steel')
s.cube([-11.5,7,-19],[5,1.2,6],'fire','*'); s.cube([-10.5,7.8,-17.6],[2.4,1.3,2.4],'fire','*'); s.cube([-8.6,7.6,-16],[1.8,1.2,1.8],'soot')
l=m.bone('left_arm','body',(8.5,19.5,0))
l.cube([7,17,-2.5],[4.5,5,5],'brass','r'); l.cube([7.5,11.5,-1.5],[3,6,3],'iron','l'); l.cube([7,8,-2],[4,4,4],'copper'); l.cube([6.5,6,-2.5],[5,3,5],'soot','r')
l.cube([6.6,3.2,-2.4],[1.6,3,1.6],'steel'); l.cube([6.6,3.2,.8],[1.6,3,1.6],'steel'); l.cube([9.8,3.2,-.8],[1.6,3,1.6],'steel')
m.build()
W=Image.new('RGB',(1440,620)); 
for i,(y,p) in enumerate(((-28,{'right_arm':[-25,0,0],'left_arm':[-10,0,0]}),(30,{'right_arm':[-25,0,0],'right_leg':[25,0,0],'left_leg':[-25,0,0]}),(155,{}))): W.paste(m.preview(yaw=y,pose=p),(i*480,0))
W.save('/home/claude/work/mob/stoker.png')
