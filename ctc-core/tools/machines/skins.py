#!/usr/bin/env python3
"""3.7 the skins of the big machines: the textures of textures.py once more in nine other materials (textures/machine/skin/<name>/)."""
import os
H=os.path.dirname(os.path.abspath(__file__))
exec(open(os.path.join(H,'textures.py')).read().replace('__file__',repr(os.path.join(H,'textures.py'))))
ROOT=O+'skin/'
BASE=dict(BRASS=BRASS,COP=COP,TUNG=TUNG,VOID=VOID,DECK=DECK)
R=lambda s: ramp(*s.split())
IRON=R('33353a 4c4f56 686c74 868b94 a6abb3 c8ccd2'); GOLD=R('5a3a05 8a5c0c bd8614 e3ac26 f9cf4a ffec94')
mix=lambda a,b,k:[tuple(int(round(p*(1-k)+q*k)) for p,q in zip(x,y)) for x,y in zip(a,b)]
# wall = the big panels, frame = posts and beams, trim / trim2 = the brass and the copper on it, how = the pattern in the panels
SKINS=dict(
 calcite=dict(how='smooth',wall=R('b4b1ad cbc9c5 e2e0dd efeeec f7f7f5 ffffff'),frame=R('a19e99 bab7b3 d2d0cc e1dfdc eeedea fafaf8'),trim=BRASS,trim2=COP,
   tung=R('7d8a9c 9aa7b9 b8c4d4 ccd7e4 dfe7f0 f2f7fb'),void=R('756992 9487b0 b3a7cb cabfde ded6ec f2edfa'),dark=R('3c3b3e 4d4c50 605f64 737278 88878d 9f9ea4'),glass=(1.05,1.05,1.05)),
 deepslate=dict(how='tiles',wall=R('151518 202024 2c2c31 39393f 47474e 5b5b64'),frame=R('1d1d21 29292e 37373d 47474e 5a5a62 72727c'),trim=IRON,trim2=R('3f1d18 5c2b22 7c3d2c 9b5036 b96a47 d28b66'),glass=(.9,.92,.96)),
 verdigris=dict(how='plate',wall=R('1c3a36 285049 35695f 438275 57a08e 7cc2ae'),frame=R('1f3331 2b4643 395b57 48716c 5b8a84 7aa9a2'),trim=COP,trim2=R('2c6a5c 3b8573 4aa38c 5dbfa5 7dd6bd a8ecd7'),glass=(.82,1.05,.98)),
 royal=dict(how='plate',wall=R('0b0a0d 131216 1c1a20 26242b 33303a 47434f'),frame=R('100f13 1a181e 25232a 322f38 413e49 575361'),trim=GOLD,trim2=mix(GOLD,BRASS,.55),glass=(1.05,1,.86)),
 amethyst=dict(how='crystal',wall=R('2c1a45 41275f 58377d 714a9b 8e64b8 b28ad6'),frame=R('2a2236 3a2f4a 4d3f61 62517a 7a6794 9a87b3'),trim=R('5b4a6b 7d6a90 a18cb5 c3aed6 e0cff0 f7ecff'),trim2=R('5a1f52 7f2f72 a74594 cc60b4 e685d0 f7b3e6'),glass=(1,.86,1.08)),
 ocean=dict(how='prism',wall=R('17403f 22595a 2f7474 3f8f8a 58aca1 84cdbd'),frame=R('15302c 1f4540 2a5b54 377269 498b80 66a89b'),trim=R('5f7f80 84a5a3 a8c8c2 c8e2da e2f3ec fafffb'),trim2=R('6b2c24 93402f bd583f de7553 f29a76 ffc0a3'),glass=(.82,1.02,1.08)),
 brickworks=dict(how='bricks',wall=R('4a1d15 662a1e 83392a 9c4a37 b36049 c97f66'),frame=R('2b2523 3c3431 4f4541 635752 786a64 91827b'),trim=IRON,trim2=R('6f5f4c 8e7b63 ac977c c5b195 dac9b0 ece0cc'),glass=(1.05,.97,.9)),
 dark_oak=dict(how='planks',wall=R('1e1209 2c1b0e 3b2614 4b321b 5d4024 745434'),frame=R('33200f 4a3018 634322 7c572f 946b3d b0854f'),trim=IRON,trim2=BRASS,glass=(1.05,1,.9)),
 crimson=dict(how='bricks',wall=R('1e0508 30090d 451015 5c181e 76232a 95363c'),frame=R('1b1013 291a1e 39252a 4a3137 5e4048 78565f'),trim=GOLD,trim2=R('5e0b10 861319 b11f24 d53532 f15a4b ff8f78'),glass=(1.08,.86,.84)))
def panel(P,n,seed,how):
    """32 x 32 = two blocks: a frame with rivets, inside it the pattern of the skin."""
    a=base(32,32,P,seed); r=random.Random(seed)
    rect(a,0,0,32,1,P[0]); rect(a,0,0,1,32,P[0]); bevel(a,1,1,32,32,P)
    if how=='plate':
        rect(a,5,5,27,6,P[1]); rect(a,5,26,27,27,P[4]); rect(a,5,5,6,27,P[1]); rect(a,26,5,27,27,P[4]); rect(a,8,15,24,16,P[1]); rect(a,8,16,24,17,P[3])
    elif how=='smooth':   # polished stone, one thin inlay
        for x0,x1 in((5,27),): rect(a,x0,5,x1,6,P[1]); rect(a,x0,6,x1,7,P[5]); rect(a,x0,26,x1,27,P[1])
        for _ in range(26): x,y=r.randrange(4,28),r.randrange(8,25); a[y,x,:3]=P[r.choice((1,3,4))]
    elif how=='tiles':
        for y in range(4,28,8):
            for x in range(4,28,8): bevel(a,x,y,x+8,y+8,P,4,0)
    elif how=='bricks':
        for k,y in enumerate(range(4,28,4)):
            for x in range(4,28): 
                e=(x-4+(4 if k%2 else 0))%8==0; a[y:y+4,x,:3]=P[r.choice((2,2,3))] if not e else P[0]
            for x in range(4,28):
                if tuple(a[y+1,x,:3])!=tuple(P[0]): a[y+1,x,:3]=P[4] if r.random()<.75 else P[3]
            a[y,4:28,:3]=P[0]
    elif how=='planks':
        for y in range(4,28,6):
            rect(a,4,y,28,y+6,P[2]); rect(a,4,y,28,y+1,P[0]); rect(a,4,y+1,28,y+2,P[4])
            for _ in range(7): x=r.randrange(5,24); a[y+r.randrange(2,6),x:x+r.randrange(2,6),:3]=P[r.choice((1,3))]
            x=r.choice((10,16,22)); rect(a,x,y,x+1,y+6,P[0]); a[y+3,5,:3]=a[y+3,26,:3]=P[5]
    elif how=='crystal':
        for y in range(4,28):
            for x in range(4,28):
                u,v=(x+y)//6,(x-y+40)//6; a[y,x,:3]=P[[2,3,1,4,2,3][(u*2+v*3)%6]]
                if (x+y)%6==0: a[y,x,:3]=P[5 if (u+v)%3==0 else 4]
                elif (x-y+40)%6==0: a[y,x,:3]=P[1]
    elif how=='prism':
        for y in range(4,28):
            for x in range(4,28):
                q=np.sin(x*.9+1.7*np.sin(y*.45))+np.sin(y*1.1+1.3*np.sin(x*.5)); a[y,x,:3]=P[int(np.clip(2.4+q*1.15,1,5))]
        for y in(11,19): rect(a,4,y,28,y+1,P[0])
    for x,y in((2,2),(28,2),(2,28),(28,28)): rivet(a,x,y,P)
    save(a,n)
def block(P,n,seed,how):
    """16 x 16 for the machine's foot: bricks as they are, or the skin's own stone."""
    a=base(16,16,P,seed,3,.5); r=random.Random(seed)
    if how in('bricks','plate','crystal'):
        for y in(0,4,8,12):
            rect(a,0,y,16,y+1,P[0]); o=0 if y%8 else 4
            for x in(o,o+8): rect(a,x%16,y,x%16+1,y+4,P[0]); a[y+1,(x+1)%16:min(16,(x+1)%16+6),:3]=P[5 if how=='crystal' else 4]
    elif how=='planks':
        for y in range(0,16,4): rect(a,0,y,16,y+4,P[2]); rect(a,0,y,16,y+1,P[0]); rect(a,0,y+1,16,y+2,P[4]); x=r.randrange(2,14); rect(a,x,y,x+1,y+4,P[0]); a[y+2,(x+5)%12:(x+5)%12+4,:3]=P[1]
    else:
        for y in(0,8):
            for x in(0,8): bevel(a,(x+(4 if y and how=='prism' else 0))%16,y,(x+(4 if y and how=='prism' else 0))%16+8 if (x+(4 if y and how=='prism' else 0))%16<=8 else 16,y+8,P,5,1)
    save(a,n)
def tinted(n,k):
    a=np.array(Image.open(O+n+'.png').convert('RGBA')).astype(float); a[...,:3]=np.clip(a[...,:3]*np.array(k),0,255); return a.astype(np.uint8)
plain=O
for i,(name,s) in enumerate(SKINS.items()):
    O=plain; panes={g:tinted(g,s['glass']) for g in('glass_warm','glass_cold','glass_violet')}
    O=ROOT+name+'/'; os.makedirs(O,exist_ok=True)
    W,F,T,C,h=s['wall'],s['frame'],s['trim'],s['trim2'],s['how']
    TU=s.get('tung') or mix(BASE['TUNG'],F,.78); VO=s.get('void') or mix(BASE['VOID'],W,.6); DK=s.get('dark') or mix(BASE['DECK'],W,.3)
    k=100+i*20
    panel(W,'navy',k,h); panel(W if h=='bricks' else F,'steel',k+1,'plate' if h=='planks' else h); panel(TU,'tungsten',k+2,'plate' if h!='tiles' else h); panel(VO,'void',k+3,'plate' if h!='crystal' else h)
    small(F,'steel_s',k+4); small(TU,'tungsten_s',k+5); small(VO,'void_s',k+6); small(W,'navy_s',k+7); small(DK,'dark',k+8)
    trim(T,'brass',k+9); trim(C,'copper',k+10); trim(mix(TU,T,.35),'tung_trim',k+11); block(W,'brick',k+12,h)
    a=np.zeros((16,16,4),np.uint8)
    for y in range(16):
        for x in range(16): a[y,x]=(*(T[4] if ((x+y)//4)%2 else DK[0]),255)
    a[0,:,:3]=a[0,:,:3]//2+60; a[15,:,:3]=a[15,:,:3]//2; save(a,'hazard')
    a=base(16,16,DK,k+13,2,.3)
    for y in range(0,16,4):
        for x in range(0,16,4):
            if (x+y)//4%2: a[y+1,x+1,:3]=DK[5]; a[y+2,x+2,:3]=DK[4]
            else: a[y+2,x+1,:3]=DK[5]; a[y+1,x+2,:3]=DK[4]
    save(a,'tread'); [save(p,g) for g,p in panes.items()]
print(len(SKINS),'skins')
