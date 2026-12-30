#!/usr/bin/env python3
"""3.7 the parts the Assembly Bay puts together (assets/ctccore/machine/<id>.txt): one part a line, name@texture and its quads (4 corners of x y z u v).
drill.txt and bore.txt are our own models as quads; the Sky Beacon comes from its geo file."""
import json,os,sys
R=os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../src/main/resources/assets/ctccore/'); SRC=sys.argv[1] if len(sys.argv)>1 else None
def mid(v,k): c=v[k::5]; return (min(c)+max(c))/2
def fmt(v): return ' '.join(('%.3f'%x if i%5<3 else '%.4f'%x).rstrip('0').rstrip('.') for i,x in enumerate(v)).replace('-0 ','0 ')
def write(n,parts): open(R+'machine/'+n+'.txt','w').write('\n'.join(a+' '+fmt(v) for a,v in parts)+'\n'); print(n,len(parts),'parts',sum(len(v) for _,v in parts)//20,'quads')
if SRC:
    P=[(l.split()[0],[float(x) for x in l.split()[1:]]) for l in open(SRC+'/drill.txt') if l.strip()]
    order=['base','pistons','drill_head','shaft_left','shaft_right','exhaust','lamps']
    write('seismic_drill',[(a+'@block/seismic_drill_stage1',v) for a,v in sorted((p for p in P if p[0] in order),key=lambda p:(order.index(p[0]),mid(p[1],1)))])
    P=[(l.split()[0].replace('@concept/','@'),[float(x) for x in l.split()[1:]]) for l in open(SRC+'/bore.txt') if l.strip()]
    write('tunnel_bore',P)
g=json.load(open(R+'geo/sky_beacon/sky_beacon_t1.geo.json'))['minecraft:geometry'][0]; S=2.4/16; out=[]
for b in g['bones']:
    for c in b.get('cubes',[]):
        (x0,y0,z0),(w,h,d)=c['origin'],c['size']; i=c.get('inflate',0); x0-=i;y0-=i;z0-=i;w+=2*i;h+=2*i;d+=2*i; x1,y1,z1=x0+w,y0+h,z0+d; v=[]
        F=dict(up=((x0,y1,z0),(w,0,0),(0,0,d)),down=((x0,y0,z1),(w,0,0),(0,0,-d)),north=((x1,y1,z0),(-w,0,0),(0,-h,0)),south=((x0,y1,z1),(w,0,0),(0,-h,0)),west=((x0,y1,z0),(0,0,d),(0,-h,0)),east=((x1,y1,z1),(0,0,-d),(0,-h,0)))
        for f,(o,a,q) in F.items():
            if f not in c['uv']: continue
            u,vv=c['uv'][f]['uv']; du,dv=c['uv'][f].get('uv_size',(1,1))
            for s,t in((0,0),(1,0),(1,1),(0,1)): v+=[*( (o[k]+a[k]*s+q[k]*t)*S for k in range(3)),(u+du*s)/64,(vv+dv*t)/64]
        out.append((b['name']+'@block/sky_beacon_t1',v))
write('sky_beacon',out)
