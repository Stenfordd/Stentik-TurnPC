#!/usr/bin/env python3
"""3.6.1: the chip of elite slimes and magma cubes sits on top of them like a clamp (the old core turned inside and cut through the skin)."""
import json,random
from PIL import Image
from geo import R
random.seed(5); T=64; im=Image.new('RGBA',(T,T)); ti=Image.new('RGBA',(T,T)); cur=[0,0,0]
S=8   # texture pixels per 4 model units = 2 px a unit
def area(w,h):
    if cur[0]+w>T: cur[0]=0; cur[1]+=cur[2]; cur[2]=0
    x,y=cur[0],cur[1]; cur[0]+=w; cur[2]=max(cur[2],h); assert y+h<=T; return x,y
def cube(o,s,kind):
    uv={}
    for f,(a,b) in {'north':(0,1),'south':(0,1),'east':(2,1),'west':(2,1),'up':(0,2),'down':(0,2)}.items():
        w,h=max(1,round(s[a]*2)),max(1,round(s[b]*2)); x,y=area(w,h); uv[f]={'uv':[x,y],'uv_size':[w,h]}
        for i in range(w):
            for j in range(h):
                edge=i in(0,w-1) or j in(0,h-1); c=(58,64,80) if edge else (38,42,54)
                if j==0: c=(96,106,130)
                if kind=='brass': c=(214,165,63) if j==0 else (176,122,44) if not edge else (120,80,32)
                if kind=='chip':
                    lit=(f in('up','down') and 1<=i<w-1 and 1<=j<h-1) or (f not in('up','down') and i%2==1)
                    c=(30,34,42) if not lit else (22,24,30)
                    if lit: v=255 if (i+j)%5 else 190; ti.putpixel((x+i,y+j),(v,v,v,255))
                if kind=='pin': c=(24,26,32); ti.putpixel((x+i,y+j),(255,255,255,255))
                k=random.uniform(.94,1.05); im.putpixel((x+i,y+j),tuple(min(255,int(q*k)) for q in c)+(255,))
    return {'origin':[round(v,2) for v in o],'size':list(s),'uv':uv}
C=[cube((-3,8,-3),(6,1,6),'steel'),cube((-2,9,-2),(4,1,4),'chip')]
C+=[cube((a,8.6,b),(1,1,1),'brass') for a in(-3.2,2.2) for b in(-3.2,2.2)]           # rivets
for sx in(-1,1):
    C.append(cube((3 if sx>0 else -4.5,8,-1),(1.5,.5,2),'steel')); C.append(cube((4 if sx>0 else -4.5,5.5,-1),(.5,3,2),'steel')); C.append(cube((4.5 if sx>0 else -5,6,-.5),(.5,1,1),'pin'))
    C.append(cube((-1,8,3 if sx>0 else -4.5),(2,.5,1.5),'steel')); C.append(cube((-1,7,4 if sx>0 else -4.5),(2,1.5,.5),'steel'))
g={'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.chip_cube_core','texture_width':T,'texture_height':T,'visible_bounds_width':1.5,'visible_bounds_height':1.5,'visible_bounds_offset':[0,.8,0]},
 'bones':[{'name':'root','pivot':[0,0,0]},{'name':'cap','parent':'root','pivot':[0,8,0],'cubes':C}]}]}
json.dump(g,open(R+'geo/entity/chip_cube_core.geo.json','w')); im.save(R+'textures/entity/chip_cube_core.png'); ti.save(R+'textures/entity/chip_cube_core_tint1.png')
