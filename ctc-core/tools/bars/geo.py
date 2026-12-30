import json,math,numpy as np
from PIL import Image
import os
R=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../src/main/resources/assets/ctccore/')
def rot(r):
    x,y,z=[math.radians(v) for v in r]; x=-x; y=-y
    cx,sx,cy,sy,cz,sz=math.cos(x),math.sin(x),math.cos(y),math.sin(y),math.cos(z),math.sin(z)
    X=np.array([[1,0,0],[0,cx,-sx],[0,sx,cx]]);Y=np.array([[cy,0,sy],[0,1,0],[-sy,0,cy]]);Z=np.array([[cz,-sz,0],[sz,cz,0],[0,0,1]])
    return Z@Y@X
def around(m,p,r):
    M=np.eye(4);M[:3,:3]=rot(r);T=np.eye(4);T[:3,3]=p;U=np.eye(4);U[:3,3]=[-v for v in p]
    return m@T@M@U
def quads(id):
    g=json.load(open(R+f'geo/entity/{id}.geo.json'))['minecraft:geometry'][0]; mats={}
    for b in g['bones']:
        m=mats.get(b.get('parent'),np.eye(4)); 
        if b.get('rotation'): m=around(m,b.get('pivot',[0,0,0]),b['rotation'])
        mats[b['name']]=m
        for c in b.get('cubes',[]):
            q=m
            if c.get('rotation'): q=around(m,c.get('pivot',[0,0,0]),c['rotation'])
            i=c.get('inflate',0); o=np.array(c['origin'],float)-i; s=np.array(c['size'],float)+2*i; x0,y0,z0=o; x1,y1,z1=o+s
            F={'north':([x1,y1,z0],[x0,y1,z0],[x0,y0,z0],[x1,y0,z0],.95),'south':([x0,y1,z1],[x1,y1,z1],[x1,y0,z1],[x0,y0,z1],.8),
               'east':([x1,y1,z1],[x1,y1,z0],[x1,y0,z0],[x1,y0,z1],.72),'west':([x0,y1,z0],[x0,y1,z1],[x0,y0,z1],[x0,y0,z0],.72),
               'up':([x0,y1,z1],[x1,y1,z1],[x1,y1,z0],[x0,y1,z0],1.0),'down':([x0,y0,z0],[x1,y0,z0],[x1,y0,z1],[x0,y0,z1],.5)}
            uv=c['uv']
            if not isinstance(uv,dict): continue
            for f,(a,b2,c2,d,sh) in F.items():
                if f not in uv: continue
                pts=[(q@np.array(v+[1.]))[:3] for v in (a,b2,c2,d)]
                yield b['name'],pts,uv[f]['uv'],uv[f]['uv_size'],sh
def render(id,box,size,yaw=0,pitch=0,skip=()):
    """box: x centre, y centre, width (model units); looks at the face (north)."""
    t=np.asarray(Image.open(R+f'textures/entity/{id}.png').convert('RGBA')).astype(float)
    try: gl=np.asarray(Image.open(R+f'textures/entity/{id}_glowmask.png').convert('RGBA')).astype(float)
    except Exception: gl=np.zeros_like(t)
    g=json.load(open(R+f'geo/entity/{id}.geo.json'))['minecraft:geometry'][0]['description']; k=t.shape[1]/g['texture_width']; kg=gl.shape[1]/g['texture_width']
    V=rot([pitch,0,0])@rot([0,yaw,0]); cx,cy,w=box; S=size/w
    img=np.zeros((size,size,4)); zb=np.full((size,size),1e9)
    for bn,p,uv,us,sh in quads(id):
        if bn in skip: continue
        p=[V@np.array(v) for v in p]; P=[((-(v[0])+cx)*S+size/2,(cy-v[1])*S+size/2,v[2]) for v in p]   # north face seen from the front: +x left
        a,b,d=np.array(P[0]),np.array(P[1])-np.array(P[0]),np.array(P[3])-np.array(P[0])
        det=b[0]*d[1]-b[1]*d[0]
        if abs(det)<1e-6: continue
        xs=[q[0] for q in P];ys=[q[1] for q in P]
        for y in range(max(0,int(min(ys))),min(size,int(max(ys))+2)):
            for x in range(max(0,int(min(xs))),min(size,int(max(xs))+2)):
                dx,dy=x+.5-a[0],y+.5-a[1]; u=(dx*d[1]-dy*d[0])/det; v=(b[0]*dy-b[1]*dx)/det
                if not(0<=u<1 and 0<=v<1): continue
                z=a[2]+u*b[2]+v*d[2]
                if z>=zb[y,x]: continue
                tx=uv[0]+u*us[0]; ty=uv[1]+v*us[1]
                c=t[min(t.shape[0]-1,int(ty*k)),min(t.shape[1]-1,int(tx*k))]
                if c[3]<30: continue
                e=gl[min(gl.shape[0]-1,int(ty*kg)),min(gl.shape[1]-1,int(tx*kg))]; s=1 if e[3]>30 else sh
                zb[y,x]=z; img[y,x]=[*(c[:3]*s),255]
    return Image.fromarray(img.clip(0,255).astype('uint8'),'RGBA')
