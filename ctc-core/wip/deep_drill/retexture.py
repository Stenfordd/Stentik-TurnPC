#!/usr/bin/env python3
"""Deep Drill: takes Gemini's 4 stage models, adds a real ore outlet and fuel inlet to stage 4 and paints all
of them again in calmer colours (1 texel = 1 pixel, like vanilla blocks). usage: retexture.py <gemini assets/ctccore> <out assets/ctccore>"""
import json, os, random, sys
from PIL import Image
import numpy as np
SRC, OUT = sys.argv[1], sys.argv[2]
# light, mid, shade, dark
PAL = {
 'steel': [(118,121,126),(92,95,100),(72,74,79),(48,50,54)],
 'dark': [(84,80,79),(63,60,60),(49,46,47),(33,31,32)],
 'plate': [(92,92,94),(74,74,77),(62,62,65),(44,44,47)],      # floor: like deepslate tiles
 'brass': [(199,165,104),(168,133,78),(136,104,58),(92,68,38)],
 'copper': [(190,121,94),(160,95,72),(127,72,54),(84,46,35)],
 'heat': [(236,176,98),(206,126,58),(160,84,40),(92,46,26)],
 'rubble': [(134,134,134),(112,112,113),(92,92,94),(66,66,69)],
 'glass': [(196,214,220),(150,176,186),(110,136,148),(70,90,100)],
 'fuel': [(214,166,84),(186,134,54),(156,106,40),(110,72,28)],
 'warn': [(222,120,104),(178,58,46),(136,38,32),(80,24,22)],
 'leather': [(128,92,62),(104,72,48),(82,56,38),(56,38,26)],
 'hole': [(22,21,22),(17,16,17),(13,12,13),(8,8,9)],
}
REF = {'steel':['747A88','4A505C','2E323A','16181C'],'dark':['4E443E','362C26','221A14','140E0A'],'brass':['F6CC82','DEA454','B07430','70481C'],
 'copper':['E89C6A','CC744A','964E2E','62301A'],'heat':['FFE89A','FF9A36','FF761C','9C3610'],'rubble':['8A8E96','666A72','4A4E56','32363E'],
 'glass':['DEF8FF','A8DCF0','649CB8','3A627A'],'fuel':['FFD258','D89224','A46014','6A3A0C'],'warn':['FFB4A8','FF4638','C4201C','6E1212']}
WHO = {tuple(int(h[i:i+2],16) for i in (0,2,4)):m for m,l in REF.items() for h in l}

def paint(m, w, h, r, face, tint):
    """One face as RGBA; for tint faces also the grey tint layer."""
    p = PAL[m]; a = np.zeros((h,w,4),np.uint8); a[...,3] = 255
    for y in range(h):
        for x in range(w):
            k = 1
            n = r.random()
            if m == 'drill': pass
            if n < .035: k = 0
            elif n < .13: k = 2
            if m == 'rubble': k = r.choice((0,1,1,2,2,3))
            if m == 'plate' and w >= 16 and h >= 16:                      # floor tiles with thin joints
                if x % 16 == 0 or y % 16 == 0: k = 3
                elif x % 16 == 1 or y % 16 == 1: k = 0 if n < .5 else 1
            if m in ('steel','dark','brass','copper') and (h > 20 and w <= 8) and y % 16 == 0: k = 3   # joints on long posts
            if m == 'fuel': k = 1 if n > .12 else 2
            if m == 'glass': k = 1
            a[y,x,:3] = p[k]
    if m not in ('rubble','fuel','hole') and w >= 3 and h >= 3:           # soft bevel
        for x in range(w): a[0,x,:3] = p[0]; a[h-1,x,:3] = p[3]
        for y in range(1,h-1): a[y,0,:3] = p[0] if face != 'up' else p[1]; a[y,w-1,:3] = p[2]
    if m in ('brass','dark','steel') and w >= 12 and h >= 8:              # rivets
        for x in (2,w-3):
            for y in (2,h-3): a[y,x,:3] = p[0]; a[min(h-1,y+1),x,:3] = p[3]
    if m in ('brass',) and w >= 24 and h >= 24:                            # big covers: a frame and a calm field
        a[4:h-4,4:w-4,:3] = PAL['dark'][1]
        for y in range(4,h-4):
            for x in range(4,w-4):
                if r.random() < .12: a[y,x,:3] = PAL['dark'][2]
        a[4,4:w-4,:3] = p[3]; a[4:h-4,4,:3] = p[3]
    if m == 'glass': a[...,3] = 70; a[0,:,3] = a[-1,:,3] = 150; a[:,0,3] = 120
    if m == 'glass' and w > 4:
        for y in range(2,h-2):
            if (y//2) % 9 < 4: a[y,2,:3] = p[0]; a[y,2,3] = 150
    return a

def lamp(w, h, r):
    """Tinted lamp: a metal cage (normal texture) and the light between its bars (grey, tinted by the game)."""
    base = np.zeros((h,w,4),np.uint8); base[...,3] = 255; t = np.zeros((h,w,4),np.uint8); p = PAL['dark']
    for y in range(h):
        for x in range(w):
            edge = x in (0,w-1) or y in (0,h-1)
            bar = w > 6 and h > 6 and (y % 6 == 5) or h > 12 and w > 6 and x == w//2 and False
            if edge or bar: base[y,x,:3] = p[0] if y == 0 or x == 0 else p[2]
            else:
                d = min(x,w-1-x)/max(1,(w-1)/2); v = int(150+75*d); base[y,x,:3] = (v,v,v); t[y,x] = (v,v,v,255)
    return base, t

def drillface(w, h, r):
    p = PAL['steel']; a = np.zeros((h,w,4),np.uint8); a[...,3] = 255
    for y in range(h):
        for x in range(w):
            k = [0,1,1,2,3,3,2,2][(y*2+x) % 16 // 2]; a[y,x,:3] = p[k]
    return a

def cube(o, s, mat, **k): return dict(origin=o, size=s, mat=mat, **k)

def stage4(g):
    b = {x['name']: x for x in g['bones']}
    base, tank, chute = b['base'], b['tank'], b['chute']
    del base['cubes'][16:18]                       # old fuel box
    del tank['cubes'][7:9]                         # old pipe
    # fuel inlet (north, -Z): a pipe flange where a Create pipe on the ground fits, then a thick pipe into the tank
    tank['cubes'] += [
        cube([-7,1,-40],[14,14,2],'copper'), cube([-4,4,-40.3],[8,8,1],'hole'),
        cube([-5,3,-38],[10,10,3],'brass'), cube([-4,4,-35],[8,8,3],'copper'),
        cube([-5,3,-32],[10,10,10],'copper'), cube([5,4,-31],[14,8,8],'copper'),
        cube([9,3,-32],[3,10,10],'brass'), cube([19,3,-32],[10,10,10],'copper')]
    # ore outlet (south, +Z): a boxed duct out of the drill and an open mouth above belt height, with flaps
    chute['cubes'] = [
        cube([-7,20,14],[14,12,12],'steel'), cube([-8,18,17],[16,16,2],'brass'),
        cube([-9,12,26],[18,2,14],'dark'), cube([-9,30,26],[18,2,14],'dark'),
        cube([-9,14,26],[2,16,14],'dark'), cube([7,14,26],[2,16,14],'dark'),
        cube([-9,12,24],[18,20,2],'dark'), cube([-7,14,26],[14,16,1],'hole'),
        cube([-10,11,38],[20,3,2.4],'brass'), cube([-10,30,38],[20,3,2.4],'brass'),
        cube([-10,14,38],[3,16,2.4],'brass'), cube([7,14,38],[3,16,2.4],'brass'),
        cube([-7,21,37],[3.5,9,.8],'leather'), cube([-3.5,20,37.2],[3.5,10,.8],'leather'),
        cube([0,21,37],[3.5,9,.8],'leather'), cube([3.5,20,37.2],[3.5,10,.8],'leather'),
        cube([-5,14,31],[4,3,4],'lamp'), cube([0,14,33],[5,4,4],'lamp'), cube([-2,14,28],[4,5,4],'lamp'),
        cube([-7,8,30],[2,4,2],'steel'), cube([5,8,30],[2,4,2],'steel')]

def run(n):
    r = random.Random(n*977)
    f = f'{SRC}/geo/block/seismic_drill_stage{n}.geo.json'; doc = json.load(open(f)); g = doc['minecraft:geometry'][0]
    img = np.array(Image.open(f'{SRC}/textures/block/seismic_drill_stage{n}.png').convert('RGBA'))
    tim = np.array(Image.open(f'{SRC}/textures/block/seismic_drill_stage{n}_tint.png').convert('RGBA'))
    if n == 4: stage4(g)
    faces = []
    k = 0
    for bone in g['bones']:
        for c in bone.get('cubes', []):
            k += 1
            c['inflate'] = round(.012*(k % 11), 3)            # no two faces in the same plane: no flicker
            w,h,d = c['size']; dim = {'north':(w,h),'south':(w,h),'east':(d,h),'west':(d,h),'up':(w,d),'down':(w,d)}
            own = c.pop('mat', None); old = c.get('uv') or {}; new = {}
            def cls(v):
                x0,y0 = map(int, v['uv']); ww,hh = v['uv_size']; x1,y1 = x0+max(1,int(abs(ww))), y0+max(1,int(abs(hh)))
                if tim[y0:y1,x0:x1,3].any(): return 'lamp'
                cnt = {}
                for px in img[y0:y1,x0:x1].reshape(-1,4):
                    m = WHO.get(tuple(int(q) for q in px[:3]))
                    if m and px[3]: cnt[m] = cnt.get(m,0)+1
                return max(cnt, key=cnt.get) if cnt else 'steel'
            side = own or cls(old['north'])
            if not own:
                if side == 'dark' and min(w,d) >= 60 or side == 'steel' and w >= 60 and h <= 4: side = 'plate'
            for name,(a,b) in dim.items():
                m = side
                if not own and name in ('up','down') and side not in ('lamp','glass','fuel'): m = cls(old[name])
                if min(w,d) >= 60: m = 'plate' if name == 'up' else side
                fw, fh = max(1,round(a)), max(1,round(b)); new[name] = {}
                faces.append((fh, fw, new[name], m if not (bone['name']=='drill_head' and name not in('up','down') and m!='heat') else 'drill', name))
            c['uv'] = new
    size = 256 if n < 4 else 512
    tex, glow, tint = (np.zeros((size,size,4),np.uint8) for _ in range(3)); x = y = sh = 0
    cache = {}
    for fh, fw, uv, m, name in sorted(faces, key=lambda q: (-q[0], -q[1])):
        key = (fh,fw,m,name if m not in('lamp',) else '')
        if key not in cache:
            if x+fw > size: x = 0; y += sh; sh = 0
            sh = max(sh, fh); assert y+fh <= size, (n, 'atlas full')
            if m == 'lamp':
                a, t = lamp(fw, fh, r); tint[y:y+fh,x:x+fw] = t
                glow[y:y+fh,x:x+fw][t[...,3] > 0] = a[t[...,3] > 0]
            elif m == 'drill': a = drillface(fw, fh, r)
            else:
                a = paint(m, fw, fh, r, name, False)
                if m in ('warn','heat'): glow[y:y+fh,x:x+fw] = a
            tex[y:y+fh,x:x+fw] = a; cache[key] = (x,y); x += fw
        uv['uv'] = list(cache[key]); uv['uv_size'] = [fw, fh]
    g['description']['texture_width'] = g['description']['texture_height'] = size
    for sub in ('geo/block','textures/block','animations/block','textures/item'): os.makedirs(f'{OUT}/{sub}', exist_ok=True)
    json.dump(doc, open(f'{OUT}/geo/block/seismic_drill_stage{n}.geo.json','w'))
    for suf, a in (('',tex),('_glowmask',glow),('_tint',tint)): Image.fromarray(a).save(f'{OUT}/textures/block/seismic_drill_stage{n}{suf}.png')
    open(f'{OUT}/animations/block/seismic_drill_stage{n}.animation.json','w').write(open(f'{SRC}/animations/block/seismic_drill_stage{n}.animation.json').read())
    print('stage', n, 'cubes', k, 'atlas rows', y+sh, '/', size)
for n in range(1,5): run(n)
