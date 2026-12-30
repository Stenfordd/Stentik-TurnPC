#!/usr/bin/env python3
"""3.6.1 the bar in place of the XP bar while a chip charges: frame.png 256x16 (slot 182x5 at (24,9), icon holder at (3,0) 15x15),
patterns.png 256x32: four grey fillings (chevrons, wind, fire, pulse), 5 high every 8 px, coloured by the game."""
import math,os
from PIL import Image
from geo import R
O=R+'textures/gui/charge/'; os.makedirs(O,exist_ok=True)
K=(13,13,17); D,M,L,H=(70,46,24),(150,102,40),(222,176,80),(255,232,160)
f=Image.new('RGBA',(256,16)); p=f.load()
def r(x0,y0,x1,y1,c):
    for x in range(x0,x1+1):
        for y in range(y0,y1+1): p[x,y]=c+(255,) if len(c)==3 else c
X,Y=24,9
r(X-1,Y-1,X+182,Y+5,K)
for x in range(X,X+182): p[x,Y-1]=(M if (x-X)%26 else H)+(255,); p[x,Y+5]=D+(255,)
# holder of the chip, with cut corners
r(3,0,17,14,K); r(4,1,16,13,M); r(4,1,16,1,L); r(4,1,4,13,L); r(4,13,16,13,D); r(16,1,16,13,D); r(5,2,15,12,(26,24,30)); r(5,2,15,2,K)
for x,y in((3,0),(17,0),(3,14),(17,14)): p[x,y]=(0,0,0,0)
for x,y in((4,1),(16,1),(4,13),(16,13)): p[x,y]=H+(255,)
r(18,Y-2,22,Y+5,K); r(18,Y-1,22,Y+4,M); r(18,Y-1,22,Y-1,L); r(18,Y+4,22,Y+4,D); r(20,Y,20,Y+3,D)
# right end: a brass cap with a point
r(X+182,Y-2,X+186,Y+5,K); r(X+183,Y-1,X+185,Y+4,M); r(X+183,Y-1,X+185,Y-1,L); r(X+183,Y+4,X+185,Y+4,D); r(X+187,Y,X+189,Y+3,K); r(X+187,Y+1,X+188,Y+2,L)
r(X,Y,X+181,Y+4,(0,0,0,0)); f.save(O+'frame.png')
g=Image.new('RGBA',(256,32)); q=g.load()
def px(row,x,y,v): v=int(max(0,min(255,v))); q[x,row*8+y]=(v,v,v,255)
for x in range(256):
    for y in range(5):
        shade=[235,215,190,160,125][y]
        d=(x-(2-abs(2-y))*1)%8; px(0,x,y,shade*(1.18 if d in(0,1) else .72 if d in(4,5,6) else .9))
        w=(x*1+[0,37,11,52,23][y])%64; px(1,x,y,shade*(1.2 if w<[18,30,12,26,16][y] else .78))
        t=x%16; fl=[5,4,3,2,1,2,3,4,3,2,1,1,2,3,4,5][t]; px(2,x,y,250 if y>=fl else 150-y*8 if y<fl-1 else 205)
        b=x%32; hb={13:(0,1),14:(0,0),15:(1,3),16:(4,4),17:(2,4),18:(1,2)}.get(b); px(3,x,y,255 if (hb and hb[0]<=y<=hb[1]) or (not hb and y==2) else shade*.72)
g.save(O+'patterns.png')
