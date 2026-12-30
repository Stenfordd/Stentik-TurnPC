#!/usr/bin/env python3
"""3.6.1 boss bars: a portrait taken from the boss's own model, a frame and a filling for each of our bosses.
base = empty row + filled row (182x5), overlay = 256x32 with the slot at (37,11), portrait = 48x48 shown at 24x24."""
import math
from PIL import Image, ImageDraw
from geo import render, quads, R, np
B=R+'textures/gui/boss_bar/'; P=R+'textures/gui/boss_portraits/'
import os; os.makedirs(P,exist_ok=True)
SX,SY,W,H=37,11,182,5
def h(s): return tuple(int(s[i:i+2],16) for i in (0,2,4))
def mix(a,b,t): return tuple(int(a[i]+(b[i]-a[i])*t) for i in range(3))
K=(14,14,18)
STEEL=('23262f','4b5362','939fb4'); BRASS=('4e3218','b07a2c','efca66'); COPPER=('4a2220','a8543a','e59a6c'); STONE=('2b2d38','6a7086','b9c2d6')
RUST=('3a1712','8e3f28','d9794c'); OLIVE=('23260f','5d6b2c','a9b84e'); GOLD=('5a3508','c98a1e','ffe07a'); VIOLET=('231433','5f3a8a','b48ae6'); TEAL=('12302f','2f7a72','7fd8c4'); NAVY=('121a38','2f4790','86a8f0'); GREEN=('16281c','3d6b4a','8fd17a')
# id: model, portrait box (None = the head), metal, accent, filling dark / light, ornament
BOSS={
 'steam_foreman':('sky_steam_foreman',None,BRASS,'ff9a3a',('8a3410','ffb54a'),'gear'),
 'gale_captain':('sky_gale_captain',None,BRASS,'ff5a4a',('7a1a20','f0645a'),'sail'),
 'gear_warden':('sky_gear_warden',None,BRASS,'6fd8ff',('1c4a7a','6fc4f5'),'gear'),
 'star_cartographer':('sky_star_cartographer',None,NAVY,'ffe08a',('24408f','8fb8ff'),'stars'),
 'tide_marshal':('sky_tide_marshal',None,TEAL,'8ff5ff',('0f5a66','5fe0d0'),'waves'),
 'eclipse_regent':('sky_eclipse_regent',None,GOLD,'b46bff',('a8620c','ffd45a'),'eclipse'),
 'tempest_engine':('sky_tempest_engine',None,COPPER,'8fe8ff',('186a9a','a8f0ff'),'bolts'),
 'grand_horologist':('sky_grand_horologist',None,VIOLET,'ffd45a',('5a2a9a','c58cff'),'clock'),
 'siege_warden':('siege_warden',None,GREEN,'7dff3a',('2c7a1e','8df05a'),'spikes'),
 'lunar_sentinel':('lunar_sentinel',None,STONE,'6fd0ff',('2a5a9a','9fd4ff'),'crystals'),
 'martian_warden':('martian_warden',None,RUST,'ff8a4a',('8a2c14','ff8a52'),'teeth'),
 'venusian_oracle':('venusian_oracle',None,OLIVE,'e8ff5a',('6a7a10','dcf05a'),'drips'),
 'solar_herald':('solar_herald',None,GOLD,'fff0b0',('b0500c','ffc84a'),'rays'),
 'null_strider':('null_strider',(0,34,34),STONE,'9ff4ff',('2f6f9a','c4f6ff'),'crystals'),
 'dune_devourer':('dune_devourer',(0,40,26),RUST,'ffb05a',('8a3418','f0905a'),'teeth'),
 'caustic_brewer':('caustic_brewer',None,OLIVE,'c8ff3a',('4a7a0c','c4f03a'),'drips'),
 'helios_engine':('helios_engine',(0,28,34),GOLD,'fff4c0',('c05a08','ffd84a'),'rays'),
 'trial':(None,None,BRASS,'ffd27a',('7a5418','f0c050'),'seals'),
 'endless':(None,None,VIOLET,'ff9af0',('6a1e9a','e07aff'),'crown'),
}
def base(n,f):
    d,l=map(h,f); im=Image.new('RGBA',(256,16)); p=im.load(); bg=mix(K,d,.28)
    for x in range(W):
        for y in range(H):
            p[x,y]=mix(bg,(0,0,0),.45 if y==0 else 0)+(255,)
            c=[mix(l,(255,255,255),.45),l,mix(l,d,.3),mix(l,d,.55),d][y]
            if y in(1,2,3) and (x+y*2)%14<2: c=mix(c,(255,255,255),.22)     # a slow slant in the filling
            p[x,5+y]=c+(255,)
    im.save(B+n+'_base.png')
class D:
    def __init__(s,im,met,acc): s.im=im; s.p=im.load(); s.d=ImageDraw.Draw(im); s.D,s.M,s.L=map(h,met); s.A=h(acc)
    def r(s,x0,y0,x1,y1,c): s.d.rectangle([x0,y0,x1,y1],fill=c+(255,))
    def poly(s,pts,c,o=None): s.d.polygon(pts,fill=c+(255,),outline=(o or K)+(255,))
    def gem(s,x,y,r,c=None):
        c=c or s.A
        s.poly([(x-r-1,y),(x,y-r-1),(x+r+1,y),(x,y+r+1)],mix(c,(0,0,0),.35)); s.poly([(x-r+1,y),(x,y-r+1),(x+r-1,y),(x,y+r-1)],c,c); s.p[x-1 if r>1 else x,y-1 if r>1 else y]=(255,255,255,255)
    def gear(s,x,y,r,hub=None):
        for a in range(8):
            t=a*math.pi/4; cx,cy=x+math.cos(t)*(r+1),y+math.sin(t)*(r+1); s.r(round(cx)-1,round(cy)-1,round(cx)+1,round(cy)+1,K); 
        for a in range(8):
            t=a*math.pi/4; cx,cy=x+math.cos(t)*(r+.4),y+math.sin(t)*(r+.4); s.r(round(cx)-(a%4!=0),round(cy)-(a%4!=2),round(cx),round(cy),s.M)
        s.d.ellipse([x-r,y-r,x+r,y+r],fill=s.M+(255,),outline=K+(255,)); s.d.arc([x-r+1,y-r+1,x+r-1,y+r-1],150,320,fill=s.L+(255,)); s.d.ellipse([x-r+3,y-r+3,x+r-3,y+r-3],fill=(hub or s.A)+(255,),outline=s.D+(255,))
E0,E1,TOP,BOT,CX=SX-3,SX+W+2,SY-3,SY+H+2,SX+W//2
def orn(g,k):
    """The rim's own decoration, the middle piece and the right end."""
    x=E1+1
    def cap(w=8):
        g.r(x,SY-5,x+w,SY+H+4,K); g.r(x+1,SY-4,x+w-1,SY+H+3,g.M); g.r(x+1,SY-4,x+w-1,SY-4,g.L); g.r(x+1,SY+H+3,x+w-1,SY+H+3,g.D)
    if k=='gear':
        cap(6); g.gear(x+11,SY+2,7); g.gear(CX,SY-5,5)
        for i in range(SX+14,SX+W-10,22):
            if abs(i-CX)>12: g.r(i-1,TOP-2,i+2,TOP-1,K); g.r(i,TOP-1,i+1,TOP-1,g.L)
    elif k=='sail':
        cap(5)
        for i,(l,yy) in enumerate(((18,SY-6),(14,SY+1),(10,SY+8))): g.poly([(x+5,yy-3),(x+5+l,yy),(x+5,yy+3)],g.A if i!=1 else mix(g.A,(255,255,255),.6))
        g.gem(CX,SY-5,4)
        for i in range(SX+12,SX+W-8,18):
            if abs(i-CX)>12: g.poly([(i-4,TOP-1),(i,TOP-4),(i+4,TOP-1)],g.M)
    elif k=='stars':
        cap(5)
        def star(cx,cy,r,c):
            g.d.line([(cx-r,cy),(cx+r,cy)],fill=c+(255,)); g.d.line([(cx,cy-r),(cx,cy+r)],fill=c+(255,)); g.r(cx-1,cy-1,cx+1,cy+1,(255,255,255))
        g.d.arc([x+2,SY-7,x+20,SY+11],0,360,fill=g.A+(255,)); star(x+11,SY+2,6,g.A)
        for i,(a,b) in enumerate(((18,3),(40,5),(62,3),(120,3),(142,5),(164,3))): star(SX+a,TOP-b,1 if i%2 else 2,g.A)
        g.d.line([(SX+18,TOP-3),(SX+40,TOP-5),(SX+62,TOP-3)],fill=g.L+(120,)); g.d.line([(SX+120,TOP-3),(SX+142,TOP-5),(SX+164,TOP-3)],fill=g.L+(120,)); g.gem(CX,SY-5,5)
    elif k=='waves':
        cap(5)
        for i in range(SX+4,SX+W-6,12):
            if abs(i+5-CX)<14: continue
            g.d.arc([i,TOP-4,i+8,TOP+4],180,340,fill=g.L+(255,)); g.p[i+8,TOP-2]=g.A+(255,)
        ax=x+13; g.r(ax-1,SY-7,ax+1,SY+9,g.L); g.r(ax-4,SY-5,ax+4,SY-4,g.L); g.d.arc([ax-8,SY-4,ax+8,SY+11],20,160,fill=g.L+(255,),width=2); g.gem(CX,SY-5,5)
    elif k=='eclipse':
        cap(5); cx=x+13
        for a in range(12):
            t=a*math.pi/6; c=g.L if a<=3 or a>=9 else g.A; g.d.line([(cx-math.cos(t)*7,SY+2+math.sin(t)*7),(cx-math.cos(t)*10,SY+2+math.sin(t)*10)],fill=c+(255,),width=1)
        g.d.pieslice([cx-6,SY-4,cx+6,SY+8],90,270,fill=g.L+(255,),outline=K+(255,)); g.d.pieslice([cx-6,SY-4,cx+6,SY+8],-90,90,fill=h('3a1e5c')+(255,),outline=g.A+(255,))
        g.d.pieslice([CX-6,SY-11,CX+6,SY+1],90,270,fill=g.L+(255,),outline=K+(255,)); g.d.pieslice([CX-6,SY-11,CX+6,SY+1],-90,90,fill=h('3a1e5c')+(255,),outline=g.A+(255,))
        for i in range(10,W-6,16):
            if abs(SX+i-CX)>12: c=g.L if SX+i<CX else g.A; g.poly([(SX+i-2,TOP-1),(SX+i,TOP-5),(SX+i+2,TOP-1)],c)
        for i in range(CX,E1): 
            if g.p[i,TOP+1][3]: g.p[i,TOP+1]=g.A+(255,)
    elif k=='bolts':
        cap(5)
        for i in range(3): g.r(x+6+i*4,SY-5+i,x+8+i*4,SY+9-i,K); g.r(x+7+i*4,SY-4+i,x+7+i*4,SY+8-i,g.L)
        g.gem(x+21,SY+2,3)
        for i in range(SX+10,SX+W-10,20):
            if abs(i+3-CX)>13: g.d.line([(i,TOP-1),(i+3,TOP-4),(i+4,TOP-2),(i+8,TOP-5)],fill=g.A+(255,))
        for dx in(-9,9): g.r(CX+dx-2,SY-8,CX+dx+2,SY-4,K); g.r(CX+dx-1,SY-7,CX+dx+1,SY-5,g.A)
        g.poly([(CX+2,SY-11),(CX-4,SY-4),(CX,SY-4),(CX-2,SY+1),(CX+5,SY-6),(CX+1,SY-6)],g.A)
    elif k=='clock':
        cap(5)
        for i in range(0,61):
            xx=SX+1+i*3
            if abs(xx-CX)>9: g.r(xx,TOP-(3 if i%5==0 else 1),xx,TOP-1,g.A if i%5==0 else g.L)
        for cx,cy,r in((x+13,SY+2,8),(CX,SY-5,6)):
            g.d.ellipse([cx-r,cy-r,cx+r,cy+r],fill=h('f6eeda')+(255,),outline=g.A+(255,)); g.d.ellipse([cx-r-1,cy-r-1,cx+r+1,cy+r+1],outline=K+(255,))
            g.d.line([(cx,cy),(cx,cy-r+2)],fill=h('2a1840')+(255,)); g.d.line([(cx,cy),(cx+r-3,cy)],fill=h('8a4ae0')+(255,))
    elif k=='spikes':
        cap(6)
        g.poly([(x+7,SY-6),(x+25,SY+2),(x+7,SY+10)],STEELc[1]); 
        for i in range(3): g.d.line([(x+9+i*5,SY-4+i*2),(x+11+i*5,SY+8-i*2)],fill=g.A+(255,))
        for i in range(SX+8,SX+W-6,14):
            if abs(i-CX)>11: g.poly([(i-3,TOP-1),(i,TOP-6),(i+3,TOP-1)],g.M)
        g.gem(CX,SY-5,5)
    elif k=='crystals':
        cap(5)
        for dx,hh in((8,7),(13,11),(18,6),(22,3)): g.poly([(x+dx-2,SY+4),(x+dx,SY+2-hh),(x+dx+2,SY+4),(x+dx,SY+8)],g.A if dx!=13 else mix(g.A,(255,255,255),.45))
        for i,hh in((-16,4),(-9,6),(0,9),(9,6),(16,4)): g.poly([(CX+i-3,TOP),(CX+i,TOP-hh),(CX+i+3,TOP)],mix(g.A,(255,255,255),.35 if i==0 else 0))
        for i in (22,46,136,160): g.d.arc([SX+i-3,TOP-2,SX+i+3,TOP+2],0,360,fill=g.L+(255,))
    elif k=='teeth':
        cap(6)
        for i,r in enumerate((8,6,4,2)): g.r(x+7+i*4,SY+2-r,x+10+i*4,SY+2+r,K); g.r(x+7+i*4,SY+3-r,x+9+i*4,SY+1+r,STEELc[1] if i%2 else STEELc[2])
        for i in range(SX+6,SX+W-4,9):
            if abs(i-CX)>10: g.poly([(i-3,TOP-1),(i-1,TOP-5),(i+3,TOP-1)],g.L)
        g.gem(CX,SY-5,5)
    elif k=='drips':
        cap(5)
        for i,l in zip(range(SX+8,SX+W-4,13),(4,7,3,6,8,4,5,7,3,6,4,8,5,3)):
            g.r(i,BOT+1,i+2,BOT+l-1,mix(g.A,(0,0,0),.25)); g.p[i,BOT+1]=g.A+(255,); g.r(i,BOT+l-2,i+2,BOT+l,g.A)
        fx=x+13; g.r(fx-2,SY-8,fx+2,SY-3,K); g.r(fx-1,SY-7,fx+1,SY-3,g.L); g.d.ellipse([fx-8,SY-4,fx+8,SY+10],fill=mix(g.A,(0,0,0),.55)+(255,),outline=K+(255,)); g.d.chord([fx-7,SY-3,fx+7,SY+9],-10,190,fill=g.A+(255,)); g.p[fx-3,SY]=(255,255,255,255); g.gem(CX,SY-5,5)
    elif k=='rays':
        cap(5)
        for i in range(-60,61,10):
            if i: hh=9-abs(i)//10; hh>1 and g.poly([(CX+i-2,TOP),(CX+i+(1 if i>0 else -1),TOP-hh),(CX+i+2,TOP)],g.L)
        for cx,cy,r in((x+14,SY+2,6),(CX,SY-4,5)):
            for a in range(8):
                t=a*math.pi/4; g.d.line([(cx+math.cos(t)*r,cy+math.sin(t)*r),(cx+math.cos(t)*(r+4),cy+math.sin(t)*(r+4))],fill=g.L+(255,),width=1)
            g.d.ellipse([cx-r,cy-r,cx+r,cy+r],fill=g.M+(255,),outline=K+(255,)); g.d.ellipse([cx-r+2,cy-r+2,cx+r-2,cy+r-2],fill=g.A+(255,))
    elif k=='seals':
        cap(6)
        for i in range(SX+W//8,SX+W,W//4): g.gem(i,TOP-1,2)
        g.gear(x+12,SY+2,7); g.gem(CX,SY-5,4)
    elif k=='crown':
        cap(5); 
        for i,hh in((-14,6),(-7,8),(0,11),(7,8),(14,6)): g.poly([(CX+i-4,TOP+1),(CX+i,TOP-hh+3),(CX+i+4,TOP+1)],h('ffd45a')); 
        for i,hh in((-14,6),(0,11),(14,6)): g.p[CX+i,TOP-hh+5]=g.A+(255,)
        for i in range(14,W-6,18):
            if abs(SX+i-CX)>24: g.gem(SX+i,TOP-1,1)
        g.gem(x+14,SY+2,7)
STEELc=[h(s) for s in STEEL]
def frame(n,met,acc,k):
    im=Image.new('RGBA',(256,32)); g=D(im,met,acc)
    g.r(E0-1,TOP-0,E1+1,BOT,K); g.r(E0,TOP+1,E1,BOT-1,g.M); g.r(E0,TOP+1,E1,TOP+1,g.L); g.r(E0,BOT-1,E1,BOT-1,g.D); g.r(SX-1,SY-1,SX+W,SY+H,K)
    for q in (1,2,3): xx=SX+W*q//4; g.r(xx-1,BOT-1,xx+1,BOT+1,K); g.r(xx,BOT-1,xx,BOT,g.A)     # the quarters
    # holder of the portrait: 24x24 at (9,1)
    if n!='x':
        g.r(6,-2,35,27,K); g.r(7,-1,34,26,g.M); g.r(7,0,34,0,g.L); g.r(7,0,7,26,g.L); g.r(7,26,34,26,g.D); g.r(34,0,34,26,g.D); g.r(8,0,33,25,K)
        for a,b in((7,0),(34,0),(7,26),(34,26)): g.r(a-1 if a>9 else a-1,b-1 if b else 0,a+1,b+1,K); g.p[a,max(0,b)]=g.A+(255,)
        g.r(34,TOP,36,BOT,K); g.r(34,TOP+1,36,BOT-1,g.M); g.r(34,TOP+1,36,TOP+1,g.L)
    orn(g,k)
    p=im.load()
    for x in range(SX,SX+W):
        for y in range(SY,SY+H): p[x,y]=(0,0,0,0)
    im.save(B+n+'_overlay.png')
def head(id):
    import json
    b=json.load(open(R+f'geo/entity/{id}.geo.json'))['minecraft:geometry'][0]['bones']; own={'head'}
    pts=np.array([v for n,p,*_ in quads(id) if n in own for v in p]); lo,hi=pts.min(0),pts.max(0); w=max(hi[0]-lo[0],hi[1]-lo[1])
    return ((lo[0]+hi[0])/2,(lo[1]+hi[1])/2-w*.08,w*1.35)
def portrait(n,id,box,met,acc,f):
    im=Image.new('RGBA',(48,48)); p=im.load(); A=h(acc); d=h(f[0])
    for y in range(48):
        for x in range(48):
            t=min(1,math.hypot(x-23.5,y-22)/32); c=mix(mix(d,A,.25),(12,12,18),t**.8)
            if (x//2+y//2)%6==0: c=mix(c,A,.05)
            p[x,y]=c+(255,)
    if id:
        a=render(id,box or head(id),48,yaw=0); m=a.split()[3]; from PIL import ImageFilter
        e=Image.new('RGBA',(48,48),(8,8,12,255)); im.paste(e,(0,0),m.filter(ImageFilter.MaxFilter(3))); im.alpha_composite(a)
    else:
        g=D(im,met,acc)
        if n=='trial':
            for x,y in((14,14),(34,14),(14,34),(34,34)): g.gem(x,y,6)
            g.gear(24,24,7)
        else:
            Y=h('ffd45a'); g.poly([(8,36),(6,14),(16,24),(24,8),(32,24),(42,14),(40,36)],Y); g.r(9,33,39,38,K); g.r(10,34,38,37,h('c98a1e')); g.gem(24,27,4); g.gem(14,35,1); g.gem(34,35,1)
    # a thin bevel
    q=ImageDraw.Draw(im); q.rectangle([0,0,47,47],outline=mix(h(met[1]),K,.4)+(255,)); q.line([(1,1),(46,1)],fill=(0,0,0,110))
    im.save(P+n+'.png')
if __name__=='__main__':
    for n,(id,box,met,acc,f,k) in BOSS.items(): base(n,f); frame(n,met,acc,k); portrait(n,id,box,met,acc,f)
    N=list(BOSS)+['ender_dragon','wither','void_herald']; Z=3; pv=Image.new('RGBA',(256*Z*2,((len(N)+1)//2)*34*Z),(96,120,150,255))
    for i,n in enumerate(N):
        b=Image.open(B+n+'_base.png').convert('RGBA'); o=Image.open(B+n+'_overlay.png').convert('RGBA'); t=Image.new('RGBA',(256,32))
        t.alpha_composite(b.crop((0,0,W,5)),(SX,SY)); t.alpha_composite(b.crop((0,5,118,10)),(SX,SY)); t.alpha_composite(o); t=t.resize((256*Z,32*Z),0)
        if n in BOSS: t.paste(Image.open(P+n+'.png').resize((24*Z,24*Z),0),(9*Z,1*Z))
        pv.alpha_composite(t,((i%2)*256*Z,(i//2)*34*Z))
    pv.convert('RGB').save('/tmp/bars.png')
