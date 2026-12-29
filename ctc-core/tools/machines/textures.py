import numpy as np, random
from PIL import Image
import os
O=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../src/main/resources/assets/ctccore/textures/machine/')
# 3.6: the textures of the big machines (Foundry; the Assembly Bay and the new Research Station use them later)
def ramp(*h): return [tuple(int(x[i:i+2],16) for i in (0,2,4)) for x in h]
STEEL=ramp('23262d','2f333c','3d424d','4d5460','616977','7b8493')
BRASS=ramp('4a2c12','6f4519','976423','bd8631','ddb04c','f2d47c')
COP=ramp('4a211a','6e3324','94492f','b8633f','d5835a','eca87e')
TUNG=ramp('161b24','202835','2d3848','3d4c60','52667d','7090a6')
VOID=ramp('0d0a14','16111f','211a2e','2f2541','443459','5f4a7a')
NAVY=ramp('171a2b','20243a','2b304c','383f60','4a5278','626c96')
BRICK=ramp('1c1716','292120','382c29','4a3935','5e4841','745a50')
DECK=ramp('1b1d22','25282e','30343b','3d4249','4d535b','636a73')
def base(w,h,R,seed,lo=2,var=.22):
    r=np.random.default_rng(seed); a=np.zeros((h,w,4),np.uint8); a[...,3]=255
    n=r.random((h,w)); 
    for y in range(h):
        for x in range(w):
            i=lo+(1 if n[y,x]>1-var/2 else -1 if n[y,x]<var/2 else 0)
            a[y,x,:3]=R[max(0,min(5,i))]
    return a
def rect(a,x0,y0,x1,y1,c): a[y0:y1,x0:x1,:3]=c; a[y0:y1,x0:x1,3]=255
def bevel(a,x0,y0,x1,y1,R,hi=4,lo=1):
    a[y0,x0:x1,:3]=R[hi]; a[y0:y1,x0,:3]=R[hi]; a[y1-1,x0:x1,:3]=R[lo]; a[y0:y1,x1-1,:3]=R[lo]
    a[y0,x1-1,:3]=R[hi-1]; a[y1-1,x0,:3]=R[hi-1]
def rivet(a,x,y,R): a[y,x,:3]=R[5]; a[y+1,x,:3]=R[0]; a[y,x+1,:3]=R[4]; a[y+1,x+1,:3]=R[0]
def save(a,n): Image.fromarray(a,'RGBA').save(O+n+'.png')
def plate(R,n,seed,groove=True):
    a=base(32,32,R,seed)
    rect(a,0,0,32,1,R[0]); rect(a,0,0,1,32,R[0]); bevel(a,1,1,32,32,R)
    if groove: 
        rect(a,5,5,27,6,R[1]); rect(a,5,26,27,27,R[4]); rect(a,5,5,6,27,R[1]); rect(a,26,5,27,27,R[4])
        rect(a,8,15,24,16,R[1]); rect(a,8,16,24,17,R[3])
    for x,y in ((2,2),(28,2),(2,28),(28,28)): rivet(a,x,y,R)
    r=random.Random(seed)
    for _ in range(9):
        x,y=r.randrange(7,24),r.randrange(8,24); l=r.randrange(1,4); a[y,x:min(25,x+l),:3]=R[r.choice((1,3))]
    save(a,n)
plate(STEEL,'steel',1); plate(TUNG,'tungsten',2); plate(VOID,'void',3); plate(NAVY,'navy',4)
def small(R,n,seed):
    a=base(16,16,R,seed); bevel(a,0,0,16,16,R)
    for x,y in ((2,2),(12,2),(2,12),(12,12)): rivet(a,x,y,R)
    save(a,n)
small(STEEL,'steel_s',5); small(TUNG,'tungsten_s',6); small(VOID,'void_s',7); small(NAVY,'navy_s',8); small(DECK,'dark',9)
def trim(R,n,seed):
    a=base(16,16,R,seed,3,.16)
    for y in (0,8): rect(a,0,y,16,y+1,R[5]); rect(a,0,y+1,16,y+2,R[4]); rect(a,0,y+6,16,y+7,R[2]); rect(a,0,y+7,16,y+8,R[1])
    for x in (3,11):
        for y in (3,11): a[y,x,:3]=R[5]; a[y+1,x,:3]=R[1]
    save(a,n)
trim(BRASS,'brass',10); trim(COP,'copper',11); trim(TUNG,'tung_trim',12)
a=base(16,16,BRICK,13,3,.5)   # firebrick
for y in (0,4,8,12):
    rect(a,0,y,16,y+1,BRICK[0]); o=0 if y%8 else 4
    for x in (o,o+8): rect(a,x%16,y,x%16+1,y+4,BRICK[0]); a[y+1,(x+1)%16:min(16,(x+1)%16+6),:3]=BRICK[4]
save(a,'brick')
a=np.zeros((16,16,4),np.uint8)
for y in range(16):
    for x in range(16): a[y,x]=(*(BRASS[4] if ((x+y)//4)%2 else DECK[0]),255)
a[0,:,:3]=a[0,:,:3]//2+60; a[15,:,:3]=a[15,:,:3]//2; save(a,'hazard')
a=base(16,16,DECK,14,2,.3)   # tread plate
for y in range(0,16,4):
    for x in range(0,16,4):
        if (x+y)//4%2: a[y+1,x+1,:3]=DECK[5]; a[y+2,x+2,:3]=DECK[4]
        else: a[y+2,x+1,:3]=DECK[5]; a[y+1,x+2,:3]=DECK[4]
save(a,'tread')
a=np.zeros((16,16,4),np.uint8)
for y in range(16):
    for x in range(16):
        if x%4==0 or y%4==0: a[y,x]=(*DECK[4 if y%4==0 else 2],255)
save(a,'grate')
def glass(n,c,al):   # 32 px, soft streaks
    a=np.zeros((32,32,4),np.uint8)
    for y in range(32):
        for x in range(32):
            d=(x+y)%32; k=al+(26 if d in (6,7,8,9,13) else 12 if d in (22,23) else 0); a[y,x]=(*c,k)
    save(a,n)
glass('glass_warm',(255,226,190),30); glass('glass_cold',(180,214,255),32); glass('glass_violet',(186,168,255),32)
a=np.zeros((16,16,4),np.uint8); a[...]=255; save(a,'white')
def soft(n,p,s=64):
    y,x=np.mgrid[0:s,0:s]; d=np.hypot(x-s/2+.5,y-s/2+.5)/(s/2); v=np.clip(1-d,0,1)**p
    a=np.zeros((s,s,4),np.uint8); a[...,:3]=255; a[...,3]=(v*255).astype(np.uint8); save(a,n)
    return v
soft('soft',1.8); 
v=soft('shadow',.8)
y,x=np.mgrid[0:64,0:64]; d=np.maximum(np.abs(x-31.5),np.abs(y-31.5))/32; v=np.clip((1-d)/.32,0,1)**1.4
a=np.zeros((64,64,4),np.uint8); a[...,3]=(v*200).astype(np.uint8); save(a,'shadow')
r=np.random.default_rng(5); a=np.zeros((16,16,4),np.uint8)
for y in range(16):
    for x in range(16):
        d=np.hypot(x-7.5,y-7.5)/7.5+r.random()*.25
        if d<1: g=235-int(70*y/16)-int(r.random()*22); a[y,x]=(g,g,g,255 if d<.75 else 170)
save(a,'smoke')
# molds: dark sand block with a sunken shape; and the casts (grey, tinted in the game)
SAND=ramp('2a2624','36302d','453d38','564c45','685c53','7c6e63')
a=base(16,16,SAND,31,3,.4); bevel(a,0,0,16,16,SAND); save(a,'sand')
# a screen with a small graph
a=np.zeros((16,32,4),np.uint8); a[...]=(16,20,38,255)
for x in range(2,20): h=int(4+3*np.sin(x*.7)+2*np.sin(x*1.9)); a[12-h:13,x]=(90,70,190,255); a[12-h,x]=(200,160,255,255)
for i,y in enumerate((3,6,9,12)): a[y,22:22+(7,4,6,3)[i]]=(110,235,225,255)
save(a,'screen')
# additive glow (black = nothing) and the drill as plain quads
y,x=np.mgrid[0:64,0:64]; d=np.hypot(x-31.5,y-31.5)/32; v=(np.clip(1-d,0,1)**2*255).astype(np.uint8)
save(np.dstack([v,v,v,np.full_like(v,255)]),'glow')

# molten metal: 20 pictures of 32 x 32 (4 x 4 blocks) one under another that run in a circle, and a strip that falls down
MELT=[["5c1208","bd330a","f26b12","ffa32b","ffdb73"],["b8571a","f29e3d","ffd175","fff2bd","fffff5"],["140829","3d1275","752bd6","b86bff","f0ccff"]]
def val(r,n,per): return r.random((n,per[1],per[0]))
def smooth(g,z,y,x):
    n,h,w=g.shape; i,j,k=np.floor(z).astype(int),np.floor(y).astype(int),np.floor(x).astype(int); a,b,c=z-i,y-j,x-k; a,b,c=[q*q*(3-2*q) for q in (a,b,c)]; o=0
    for p in range(8):
        d,e,f=p>>2,p>>1&1,p&1; o=o+g[(i+d)%n,(j+e)%h,(k+f)%w]*(a if d else 1-a)*(b if e else 1-b)*(c if f else 1-c)
    return o
def paint(v,pal):
    q=np.clip((v-.22)/.56*4.99,0,4).astype(int); P=np.array([[int(c[i:i+2],16) for i in (0,2,4)] for c in pal],np.uint8); return np.dstack([P[q],np.full(q.shape,255,np.uint8)])
for k,pal in enumerate(MELT):
    r=np.random.default_rng(50+k); A,B=val(r,5,(6,6)),val(r,10,(16,16)); F=20; Y,X=np.mgrid[0:32,0:32]
    save(np.vstack([paint(.62*smooth(A,np.full((32,32),f/F*5.),Y*6/32,X*6/32)+.38*smooth(B,np.full((32,32),f/F*10.),Y*16/32,X*16/32),pal) for f in range(F)]),f'melt{k}')
    C=val(r,1,(4,24)); Y,X=np.mgrid[0:64,0:8]; save(paint(.36+.5*smooth(np.concatenate([C,C]),np.zeros((64,8)),Y*24/64.,X*4/8.),pal),f'flow{k}')
