"""Small kit: bones of painted cubes -> GeckoLib geo.json + texture + glowmask, with an offline preview."""
import json,math,random
import numpy as np
from PIL import Image
OUT='/home/claude/stentik-turnpc/ctc-core/src/main/resources/assets/ctccore/'
RAMP={ # dark -> light
 'copper':['4a2220','7a3a2c','a8543a','c97350','e59a6c','f6c49a'],
 'brass': ['4e3218','80521f','b07a2c','d6a53f','efca66','fbe9a4'],
 'iron':  ['16181f','242833','353b48','4b5362','69738a','939fb4'],
 'steel': ['2c3240','465064','65738a','8a99ae','b2c0d0','dfe8f0'],
 'soot':  ['121014','1c191e','28242a','37323a','4a444e','625c66'],
 'wood':  ['2a1812','40261a','5a3724','764b30','95653f','b48454'],
 'cloth': ['3a1518','5c1f22','86302c','ad4738','cc6a4c','e39a72'],
 'canvas':['5c5040','83735a','ab9a78','cdbd98','e6dab8','f7f0d8'],
 'green': ['15302c','20483f','2f6656','43866e','63a98a','97cfae'],
 'fire':  ['7a1c10','c23a12','f06a18','ffa02c','ffd15a','fff3b0'],
 'cyan':  ['0f3a4a','14607a','1f93ac','3fc6d6','86ecec','dcffff'],
 'black': ['08080a','0c0c10','121218','1a1a22','24242e','30303c']}
RAMP={k:[tuple(int(c[i:i+2],16) for i in (0,2,4)) for c in v] for k,v in RAMP.items()}
TURN=1   # -1: yaw as in the preview (the game turns Y the other way too; models from before 3.3's deep.py were drawn without it)
FACES=('north','south','east','west','up','down')
def paint(mat,w,h,face,seed,style=''):
    """style letters: r rivets, b no bevel, l horizontal lines, v vertical planks, g grate, * emissive"""
    R=RAMP[mat]; rnd=random.Random(seed); im=np.zeros((h,w,4),np.uint8); im[...,3]=255
    base={'up':3.6,'down':1.2,'north':3,'south':2.6,'east':2.6,'west':2.8}[face]
    for y in range(h):
        for x in range(w):
            t=base+(0.45-0.9*y/max(1,h-1) if face not in('up','down') else 0)
            if rnd.random()<.10: t+=rnd.choice((-.8,.6))
            if 'l' in style and y%3==2: t-=1.1
            if 'v' in style and x%3==2: t-=1.1
            if 'b' not in style and min(w,h)>2:
                if y==0 or x==0: t+=.9
                if y==h-1 or x==w-1: t-=1.2
            if 'r' in style and w>4 and h>4 and x in(1,w-2) and y in(1,h-2) and w*h>40: t=4.6
            im[y,x,:3]=R[max(0,min(5,int(round(t))))]
    return im
class Model:
    def __init__(s,id,size=128): s.id=id; s.size=size; s.bones=[]; s.n=0
    def bone(s,name,parent=None,pivot=(0,0,0),rot=None):
        b=dict(name=name,parent=parent,pivot=list(pivot),rot=rot,cubes=[]); s.bones.append(b); return Bone(s,b)
    def build(s):
        N=s.size; T=np.zeros((N,N,4),np.uint8); G=np.zeros((N,N,4),np.uint8); x=y=rowh=0; faces=[]
        for b in s.bones:
            for c in b['cubes']:
                for f in FACES:
                    im,gl=c['img'][f]; faces.append((im.shape[0],im.shape[1],c,f,im,gl))
        for h,w,c,f,im,gl in sorted(faces,key=lambda q:(-q[0],-q[1])):
            if x+w>N: x=0; y+=rowh; rowh=0
            assert y+h<=N,'texture full'
            T[y:y+h,x:x+w]=im
            if gl is not None: G[y:y+h,x:x+w]=np.where(gl[...,None],im,0)
            c['uv'][f]={'uv':[x,y],'uv_size':[w,h]}; x+=w; rowh=max(rowh,h)
        s.T,s.G=T,G; bones=[]
        for b in s.bones:
            e={'name':b['name'],'pivot':b['pivot']}
            if b['parent']: e['parent']=b['parent']
            if b['rot']: e['rotation']=[b['rot'][0],TURN*b['rot'][1],-b['rot'][2]]   # the game turns Z the other way
            if b['cubes']:
                e['cubes']=[{'origin':c['o'],'size':c['s'],'uv':c['uv'],**({'pivot':c['pivot'],'rotation':[c['rot'][0],TURN*c['rot'][1],-c['rot'][2]]} if c.get('rot') else {})} for c in b['cubes']]
            bones.append(e)
        geo={'format_version':'1.12.0','minecraft:geometry':[{'description':{'identifier':'geometry.'+s.id,'texture_width':N,'texture_height':N,'visible_bounds_width':5,'visible_bounds_height':5,'visible_bounds_offset':[0,1.5,0]},'bones':bones}]}
        json.dump(geo,open(OUT+f'geo/entity/{s.id}.geo.json','w'))
        Image.fromarray(T).save(OUT+f'textures/entity/{s.id}.png'); Image.fromarray(G).save(OUT+f'textures/entity/{s.id}_glowmask.png')
        print(s.id,'cubes',sum(len(b['cubes']) for b in s.bones),'texture used to',y+rowh)
    def preview(s,yaw=-28,pitch=12,scale=14,W=480,H=620,pose=None):
        pose=pose or {}; img=np.zeros((H,W,3)); img[:]=(96,98,92); zb=np.full((H,W),1e9); B={b['name']:b for b in s.bones}
        def rot(r):
            x,y,z=[math.radians(a) for a in r]
            X=np.array([[1,0,0],[0,math.cos(x),-math.sin(x)],[0,math.sin(x),math.cos(x)]]); Y=np.array([[math.cos(y),0,math.sin(y)],[0,1,0],[-math.sin(y),0,math.cos(y)]]); Z=np.array([[math.cos(z),-math.sin(z),0],[math.sin(z),math.cos(z),0],[0,0,1]])
            return Z@Y@X
        def chain(p,b):
            while b:
                r=[(b['rot'] or [0,0,0])[i]+pose.get(b['name'],[0,0,0])[i] for i in range(3)]
                if any(r): p=(p-b['pivot'])@rot([-r[0],-r[1],r[2]]).T+b['pivot']
                b=B.get(b['parent'])
            return p
        V=rot([pitch,yaw,0]) ; sh=dict(up=1.0,north=.88,south=.7,east=.66,west=.78,down=.5)
        for b in s.bones:
            for c in b['cubes']:
                o,z=np.array(c['o'],float),np.array(c['s'],float)
                for f in FACES:
                    im,gl=c['img'][f]; h,w=im.shape[:2]; k=max(2,int(scale*1.3)); u,v=np.meshgrid((np.arange(w*k)+.5)/(w*k),(np.arange(h*k)+.5)/(h*k)); u,v=u.ravel(),v.ravel()
                    P={'north':(1-u,1-v,0*u),'south':(u,1-v,0*u+1),'east':(0*u+1,1-v,1-u),'west':(0*u,1-v,u),'up':(1-u,0*u+1,1-v),'down':(1-u,0*u,v)}[f]
                    # view from the front: north faces the camera, its left is +x
                    p=o+np.stack(P,1)*z
                    if c.get('rot'): r=c['rot']; p=(p-c['pivot'])@rot([-r[0],-r[1],r[2]]).T+c['pivot']
                    p=chain(p,b); q=p@V.T
                    X=(W/2-q[:,0]*scale).astype(int); Y=(H-50-q[:,1]*scale).astype(int); Z=q[:,2]
                    ok=(X>=0)&(X<W)&(Y>=0)&(Y<H); tx=(u*w).astype(int); ty=(v*h).astype(int); col=im[ty,tx,:3]*sh[f]
                    if gl is not None: col=np.where(gl[ty,tx][:,None],im[ty,tx,:3],col)
                    X,Y,Z,col=X[ok],Y[ok],Z[ok],col[ok]; od=np.argsort(-Z,kind='stable'); X,Y,Z,col=X[od],Y[od],Z[od],col[od]
                    m=Z<zb[Y,X]; zb[Y[m],X[m]]=Z[m]; img[Y[m],X[m]]=col[m]
        return Image.fromarray(img.clip(0,255).astype(np.uint8))
class Bone:
    def __init__(s,m,b): s.m,s.b=m,b
    def cube(s,o,size,mat,style='',faces=None,rot=None,pivot=None):
        """faces: {face: (material, style) or list of text rows with a palette}"""
        c=dict(o=list(o),s=list(size),uv={},img={}); w,h,d=[max(1,int(math.ceil(v-1e-6))) for v in size]
        if rot: c['rot']=list(rot); c['pivot']=list(pivot or [o[i]+size[i]/2 for i in range(3)])
        for f in FACES:
            fw,fh={'north':(w,h),'south':(w,h),'east':(d,h),'west':(d,h),'up':(w,d),'down':(w,d)}[f]; s.m.n+=1
            mt,st=(faces or {}).get(f,(mat,style)) if not isinstance((faces or {}).get(f),dict) else (mat,style)
            im=paint(mt,fw,fh,f,s.m.n,st); gl=np.ones((fh,fw),bool) if '*' in st else None
            art=(faces or {}).get(f)
            if isinstance(art,dict):
                gl=np.zeros((fh,fw),bool)
                for y,row in enumerate(art['rows'][:fh]):
                    for x,ch in enumerate(row[:fw]):
                        if ch in art['key']:
                            m2,lv,g=art['key'][ch]; im[y,x,:3]=RAMP[m2][lv]; gl[y,x]=g
            c['img'][f]=(im,gl)
        s.b['cubes'].append(c); return s
def gear(b,c,r,t,mat='brass',axis='z',teeth=8,tw=None,hub='iron',body=None):
    """a cog around the point c: body boxes and teeth turned around the axis"""
    x,y,z=c; tw=tw or r*.32; body=body or r*.82
    def box(L,W,T,ang,m,st=''):
        if axis=='z': o,s,rr=[x-L,y-W/2,z-T/2],[2*L,W,T],[0,0,ang]
        elif axis=='x': o,s,rr=[x-T/2,y-W/2,z-L],[T,W,2*L],[ang,0,0]
        else: o,s,rr=[x-L,y-T/2,z-W/2],[2*L,T,W],[0,ang,0]
        b.cube(o,s,m,st,rot=rr if ang else None,pivot=[x,y,z])
    for i in range(teeth//2): box(r,tw,t*.8-.1*i/max(1,teeth//2-1)*2,360/teeth*i,mat,'b')
    for i in range(4): box(body*.924,body*.77,t-.12*i,45*i,mat)
    if hub: box(r*.3,r*.6,t+.8,0,hub); box(r*.3,r*.6,t+.4,45,hub)
def sheet(models,path,views=((-28,{}),(30,{}),(155,{})),scale=13):
    W=Image.new('RGB',(480*len(views),620*len(models)))
    for j,(m,pose) in enumerate(models):
        for i,(y,p) in enumerate(views): W.paste(m.preview(yaw=y,pose={**pose,**p},scale=scale),(i*480,j*620))
    W.save(path)
