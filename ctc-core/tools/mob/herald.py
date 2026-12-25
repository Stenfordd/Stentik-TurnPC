"""3.5: the Void Herald, Awakened: the duellist, the giant in the ring gate and his two hands, with their animations."""
import sys, os; sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from planet import *
def ramp(**k):
    for n, v in k.items(): kit.RAMP[n] = [tuple(int(c[i:i+2], 16) for i in (0, 2, 4)) for c in v.split()]
ramp(night='07050f 0e0a1e 171131 231a48 342866 4e3d92', pale='5e5670 8d849c b8b0c0 d8d2dc eeeaf0 ffffff', rift='3a0c5e 6e1cae a83cf0 d078ff ecb4ff ffffff', robe='140a24 21113a 321a56 472777 5f389a 7d52bc', dusk='4a2a10 7a4a1c b0762e d8a24a f0c878 fff0c0')
NI, PA, RI, RO, GO = 'night', 'pale', 'rift', 'robe', 'dusk'
def halo(b, c, R, n, gap, w=2.2, d=2, stud=3, mat=PA):
    """the broken ring behind the head, the same break as in the gate of the arena"""
    seg = 2 * math.pi * R / n * 1.1
    for i in range(n):
        a = 360 / n * i
        if gap[0] < a < gap[1]: continue
        g = i % stud == 0
        b.cube([c[0] - seg / 2, c[1] + R - w / 2, c[2] - d / 2], [seg, w, d], mat, 'b', rot=[0, 0, a], pivot=c)
        if g: b.cube([c[0] - w * .4, c[1] + R + w / 2, c[2] - d * .4], [w * .8, w * 1.7, d * .8], RI, '*b', rot=[0, 0, a], pivot=c)
def mask(rows, g=RI): return {'north': {'rows': rows, 'key': {'#': (NI, 0, False), '=': (PA, 3, False), '-': (PA, 1, False), '+': (PA, 5, False), **{str(i): (g, i, True) for i in range(1, 6)}}}}
def skull(m, h, parent, at, k):
    """his face, really carved: sockets with light deep in them, brows, cheekbones, a ridge of a nose, teeth and a jaw that opens.
    Units as on the giant (about 24 wide, 34 high, y 0 = the edge of the upper jaw), k = how big, at = where that point is"""
    def C(b, o, s, mt, st='', rot=None, pv=None, faces=None):
        f = lambda p: [p[i] * k + at[i] for i in range(3)]
        b.cube(f(o), [max(.12, v * k) for v in s], mt, st, rot=rot, pivot=f(pv) if pv else None, faces=faces)
    # the head behind the face
    C(h, [-9, 0, -8], [18, 24, 19], NI, 'l'); C(h, [-7.6, 22, -5], [15.2, 4, 14], NI, ''); C(h, [-7, 3, 10], [14, 18, 3], NI, 'v')
    for i in range(4): C(h, [-1.6, 4 + i * 5, 12 - abs(i - 1.4)], [3.2, 3.6, 3], PA, 'b', rot=[-18, 0, 0])                     # vertebrae down the back
    C(h, [-5, -3, -7.4], [10, 5, 2], RI, '*')                                                                                    # light in the throat
    for q in (-1, 1):
        x = mir(q); r = lambda a, b, c: [a, q * b, q * c]
        # forehead: two plates that meet in an edge, a second layer above them
        C(h, [x(0, 10.6), 14.6, -13], [10.6, 9, 5], PA, '', rot=r(-7, -16, 0), pv=[0, 14.6, -12]); C(h, [x(0, 8), 20.6, -12.2], [8, 5.6, 4.6], PA, '', rot=r(-20, -18, 6), pv=[0, 20.6, -11])
        C(h, [x(4.6, 1), 15.8, -14.2], [1, 9.6, 1.4], GO, 'b', rot=r(-7, -16, -9), pv=[0, 14.6, -12])
        # brows, heavy and angry
        C(h, [x(.6, 11.8), 11.8, -16.4], [11.8, 3.4, 6], PA, '', rot=r(8, -17, 21), pv=[q * 1, 12.6, -13]); C(h, [x(8.6, 4.4), 14.2, -14.4], [4.4, 2.6, 5], PA, 'b', rot=r(0, -30, 38), pv=[q * 9, 14, -12])
        # the eye: far back in its socket
        C(h, [x(2, 7.6), 7.2, -10], [7.6, 5.2, 2.2], 'black', '', rot=r(0, -10, 21), pv=[q * 5.6, 10, -9]); C(h, [x(2.8, 6.2), 8.3, -11.6], [6.2, 3.1, 2.4], RI, '*', rot=r(0, -10, 21), pv=[q * 5.6, 10, -9]); C(h, [x(4.6, 2.2), 8.2, -12], [2.2, 3.3, 1.6], RI, '*b', rot=r(0, -10, 21), pv=[q * 5.6, 10, -9])
        # cheekbones, and what hangs from them
        C(h, [x(2.8, 9.4), 3, -14], [9.4, 3.4, 5], PA, '', rot=r(-6, -30, 17), pv=[q * 3, 5, -12]); C(h, [x(7.4, 3.6), -4.4, -10.6], [3.6, 10.4, 5.6], PA, '', rot=r(5, -14, -8), pv=[q * 9, 5, -8]); C(h, [x(8.6, 1), -3, -11.6], [1, 7, 1.4], RI, '*b', rot=r(5, -14, -8), pv=[q * 9, 5, -8])
        # temples and the sides of the skull
        C(h, [x(9, 2.6), 4, -7.6], [2.6, 18, 11], PA, 'r', rot=r(0, 5, -3)); C(h, [x(10, 2.4), 8, 2], [2.4, 12, 8], NI, ''); C(h, [x(11.2, 1.2), 9.6, -4.6], [1.2, 8, 5], GO, 'r', rot=r(0, 5, -3))
        # nostrils beside the ridge
        C(h, [x(1.1, 1.7), 2.6, -14.4], [1.7, 2.8, 2], 'black', '', rot=r(0, -20, 14))
        # upper teeth in a bow, the third one long
        for i, L in enumerate((3.4, 3, 5.6, 2.8)): a = 1.1 + i * 2.1; C(h, [x(a - .75, 1.5), -L + .8, -13.4 + i * i * .42], [1.5, L, 1.6], 'bone', 'b', rot=r(-4, -i * 9, -i * 2))
    C(h, [-7.4, .2, -12.6], [14.8, 3.6, 4.6], PA, '')                                                                              # the gum over them
    # the ridge of the nose, and the third eye in its frame
    C(h, [-1.5, 6, -17], [3, 8.6, 5], PA, '', rot=[10, 0, 0], pv=[0, 12, -13]); C(h, [-2.1, 3.4, -17.4], [4.2, 3.4, 4.4], PA, '', rot=[-14, 0, 0])
    for a in (0, 90, 180, 270): C(h, [-2.9, 21, -15.8], [5.8, 1.5, 2.6], GO, 'b', rot=[-7, 0, a + 45], pv=[0, 18.6, -14.6])
    C(h, [-1.9, 16.7, -16.4], [3.8, 3.8, 3], RI, '*', rot=[-7, 0, 45], pv=[0, 18.6, -14.6])
    # the jaw: two arms, a chin that runs out in a spike, teeth that stand up
    j = m.bone('jaw', parent, [0 * k + at[0], 2.4 * k + at[1], -1 * k + at[2]])
    for q in (-1, 1):
        x = mir(q); r = lambda a, b, c: [a, q * b, q * c]
        C(j, [x(6.2, 3), -7.4, -10.4], [3, 4.4, 12.4], PA, 'r', rot=r(8, 9, 0)); C(j, [x(7, 3), -4.4, -2.6], [3, 7.6, 4.6], PA, '', rot=r(-8, 0, 0)); C(j, [x(.2, 7.4), -9.6, -14], [7.4, 4.6, 4.4], PA, '', rot=r(6, -20, 9), pv=[0, -8, -12])
        for i, L in enumerate((2.6, 4.6, 2.4)): a = 1.9 + i * 2.1; C(j, [x(a - .7, 1.4), -5.6, -12.6 + i * i * .5], [1.4, L, 1.4], 'bone', 'b', rot=r(5, -i * 9, i * 3))
    C(j, [-2.2, -13.6, -15.4], [4.4, 6.4, 4], PA, '', rot=[10, 0, 0], pv=[0, -9, -13]); C(j, [-1.2, -18, -14.6], [2.4, 5.4, 2.6], PA, 'b', rot=[14, 0, 0], pv=[0, -13, -13]); C(j, [-.7, -12.4, -16.3], [1.4, 6, 1.2], RI, '*b', rot=[10, 0, 0], pv=[0, -9, -13]); C(j, [-6, -7.6, -10.6], [12, 1.4, 9], 'black', '')
    # horns in three pieces that bend back, small ones beside them, and the flame between
    for q in (-1, 1):
        x = mir(q); r = lambda a, b, c: [a, q * b, q * c]
        def horn(p, segs, w, mt):
            y, z, t, pt, px = p[1], p[2], 0, 0, q * p[0]
            for i, (L, tilt, pitch) in enumerate(segs):
                t += tilt; pt += pitch; ww = w * (1 - i * .27); C(h, [px - ww / 2, y - .5, z - ww / 2], [ww, L + .9, ww], mt, 'b' if i else 'r', rot=[-pt, 0, -q * t], pv=[px, y, z])
                if i == 0 and mt == PA: C(h, [px - ww / 2 - .5, y + L * .4, z - ww / 2 - .5], [ww + 1, 1.6, ww + 1], GO, 'b', rot=[-pt, 0, -q * t], pv=[px, y, z])
                # the end of this piece (turned like the game does it: x first, then z)
                a, c = math.radians(pt), math.radians(t); vy, vz = L * math.cos(a), L * math.sin(a); px += q * vy * math.sin(c); y += vy * math.cos(c); z += vz
        horn((8.4, 22, -5), ((10, 24, 14), (9, -6, 8), (9, -12, 6)), 5, PA); horn((3.8, 24.6, -7), ((8, 9, 6), (8, 3, 8)), 3.4, GO); horn((11, 14, -2), ((8, 58, 10), (7, -20, 6)), 3.8, PA)
    C(h, [-2, 24, -8.6], [4, 13, 4], RI, "*b", rot=[-8, 0, 0]); C(h, [-1.2, 35, -6.6], [2.4, 7, 2.4], RI, "*b", rot=[-12, 0, 0])
def duel():
    m = Model('awakened_herald', 256); m.bone('root'); b = m.bone('body', 'root', (0, 30, 0))
    # the robe: a narrow bell of layers, open in front
    for i, (y, w, d) in enumerate(((24, 11, 8), (18, 13, 10), (12, 14, 11), (7, 12, 10))): b.cube([-w / 2, y, -d / 2 + 1], [w, 7, d], RO if i % 2 == 0 else NI, 'v')
    b.cube([-6.4, 28.6, -4.6], [12.8, 3, 10], PA, 'r'); b.cube([-1.6, 27, -5.6], [3.2, 5, 1.4], RI, '*')
    for i in range(10):
        a = math.radians(i * 36 + 18); x, z = math.sin(a) * 6.6, math.cos(a) * 5.4 + 1
        r = m.bone(f'tail{i}', 'body', (x, 29, z)); o = [math.cos(a) * 9, 0, -math.sin(a) * 9 * 0]
        L = 24 + (i * 7) % 9
        r.cube([x - 2.2, 29 - L, z - .5], [4.4, L, 1], NI if i % 2 else RO, 'v', rot=[-math.cos(a) * 9, 0, math.sin(a) * 9], pivot=[x, 29, z])
        r.cube([x - 1.6, 27 - L, z - .4], [3.2, 2.4, .8], RI, '*b', rot=[-math.cos(a) * 9, 0, math.sin(a) * 9], pivot=[x, 29, z])
    # the chest: ribs of porcelain around a tear
    t = m.bone('chest', 'body', (0, 32, 0)); t.cube([-7, 31, -4], [14, 14, 9], NI, 'l'); t.cube([-2, 33, -4.6], [4, 10, 1], RI, '*')
    for q in (-1, 1):
        x = mir(q)
        for i in range(4): t.cube([x(1.6 + i * .3, 6.4 - i * .5), 41.4 - i * 3, -5.6 + i * .2], [6.4 - i * .5, 2, 3], PA, 'b', rot=[0, 0, q * (14 + i * 3)], pivot=[q * 2, 42 - i * 3, -4])
        t.cube([x(4, 5), 42, -3.6], [5, 8, 1.6], NI, '', rot=[14, q * -24, q * -12]); t.cube([x(4.4, 1), 42, -4.2], [1, 8.4, .8], PA, 'b', rot=[14, q * -24, q * -12])          # collar
    t.cube([-6, 44, -3], [12, 2.4, 7.4], PA, 'r'); t.cube([-5, 36, 4.6], [10, 8, 1.6], PA, 'g')
    h = m.bone('head', 'chest', (0, 47, 0)); h.cube([-2.4, 44, -2], [4.8, 6, 5], NI, 'l'); skull(m, h, 'head', (0, 51.8, -.6), .36)
    r = m.bone('halo', 'chest', (0, 52, 7)); halo(r, (0, 52, 7), 16, 24, (28, 74), 2.2, 1.8, 3); halo(r, (0, 52, 7.6), 11.6, 20, (200, 236), 1, 1, 99, GO)
    for i in range(3):   # shards that stand like wings
        for q in (-1, 1):
            w = m.bone(f'wing_{"r" if q < 0 else "l"}{i}', 'chest', (q * 9, 42 - i * 5, 7)); x = mir(q); g = q * (-62 - i * 26)
            w.cube([q * 9 - 2.4 + i * .3, 45 - i * 5, 7], [4.8 - i * .6, 21 - i * 3, 1.4], NI, 'b', rot=[-12, 0, g], pivot=[q * 9, 42 - i * 5, 7]); w.cube([q * 9 - .7, 47 - i * 5, 6.4], [1.4, 17 - i * 3, 2.6], RI, '*b', rot=[-12, 0, g], pivot=[q * 9, 42 - i * 5, 7]); w.cube([q * 9 - 1.6, 65 - i * 8, 7], [3.2, 5, 1.2], PA, 'b', rot=[-12, 0, g], pivot=[q * 9, 42 - i * 5, 7])
    for side, q in (('right', -1), ('left', 1)):
        a = m.bone(side + '_arm', 'chest', (q * 9, 42.5, 0)); x = mir(q)
        a.cube([x(6.4, 7.6), 40, -4.4], [7.6, 5.6, 9], PA, 'r', rot=[0, 0, q * -14]); a.cube([x(6, 9.6), 44.6, -5], [9.6, 1.8, 10], GO, 'b', rot=[0, 0, q * -14]); a.cube([x(12.6, 2), 45, -1], [2, 7, 2], PA, 'b', rot=[0, 0, q * -34]); a.cube([x(8, 4), 31, -2], [4, 10, 4], NI, 'l')
        f = m.bone(side + '_fore', side + '_arm', (q * 10, 31, 0)); f.cube([x(7.6, 4.8), 21, -2.6], [4.8, 10, 5], PA, 'r'); f.cube([x(7, 6), 28.6, -3.2], [6, 2, 6.2], GO, 'b'); f.cube([x(8, 4), 17.4, -2], [4, 4, 4], NI, 'r')
        for i in range(3): f.cube([x(8 + i * 1.4, 1), 14, -2.6 + (i % 2)], [1, 4, 1.2], PA, 'b', rot=[-16, 0, 0])
        if q < 0:   # the blade: a long glaive that points forward
            s = m.bone('blade', 'right_fore', (-10, 18.6, 0)); s.cube([-10.9, 17.6, -12], [1.8, 1.8, 30], NI, 'l'); s.cube([-12, 16.4, -14], [4, 4.4, 3], GO, 'r'); s.cube([-11.2, 17.2, 17], [2.4, 2.4, 4], RI, '*')
            for i, (h0, h1, L) in enumerate(((7, .9, 9), (6.2, .8, 9), (4.8, .7, 8), (2.8, .6, 7))): z = -14 - sum((9, 9, 8, 7)[:i + 1]); s.cube([-10.5 - .1, 18.5 - h0 * .62, z], [1.2, h0, L + .3], PA, 'b'); s.cube([-10.7, 18.5 - h0 * .62 - .8, z], [1.6, 1.6, L + .3], RI, '*b')
            s.cube([-10.6, 19.4, -20], [1.2, 5, 2], PA, 'b', rot=[-38, 0, 0], pivot=[-10, 20, -19])
        else:
            o = m.bone('orb', 'left_fore', (10, 11, -2))
            for k in (0, 45): o.cube([7.6, 8.6, -4.4], [4.8, 4.8, 4.8], RI, '*', rot=[k, k, 0], pivot=[10, 11, -2])
    m.build(); return m
def titan():
    """units are quarter blocks: his waist hangs under the floor, the gate is his halo"""
    m = Model('herald_titan', 512); m.bone('root'); b = m.bone('body', 'root', (0, 14, 0))
    for i, (y, w, d) in enumerate(((10, 36, 20), (-2, 42, 22), (-14, 36, 20), (-26, 26, 16))): b.cube([-w / 2, y, -d / 2 + 2], [w, 13, d], RO if i % 2 else NI, 'v')
    for i in range(11):
        q = i - 5; r = m.bone(f'tail{i}', 'body', (q * 4.4, 20, -9)); L = 44 + (i * 11) % 17; r.cube([q * 4.4 - 3, 20 - L, -10.4], [6, L, 1.6], NI if i % 2 else RO, 'v', rot=[5, 0, q * 1.6], pivot=[q * 4.4, 20, -9]); r.cube([q * 4.4 - 2, 16 - L, -10.2], [4, 5, 1.2], RI, '*b', rot=[5, 0, q * 1.6], pivot=[q * 4.4, 20, -9])
    b.cube([-20, 20, -11], [40, 5, 24], PA, 'r'); b.cube([-4, 17, -13], [8, 11, 3], GO, 'r'); b.cube([-2, 19, -14], [4, 7, 2], RI, '*')
    t = m.bone('chest', 'body', (0, 24, 0)); t.cube([-15, 24, -7], [30, 14, 16], NI, 'l'); t.cube([-24, 37, -9], [48, 26, 22], NI, 'l'); t.cube([-26, 60, -10], [52, 6, 24], PA, 'r'); t.cube([-14, 30, 9], [28, 30, 5], PA, 'g')
    c = m.bone('core', 'chest', (0, 47, -8))                            # the open heart
    for k in (0, 45): c.cube([-6.5, 40.5, -14.5], [13, 13, 13], RI, '*', rot=[k, k, 0], pivot=[0, 47, -8])
    for q in (-1, 1):
        n = m.bone('rib_r' if q < 0 else 'rib_l', 'chest', (q * 20, 48, -10)); x = mir(q)
        for i in range(5): n.cube([x(1 + abs(i - 2) * .8, 20), 57 - i * 5.4, -15.6 + abs(i - 2) * .8], [20 - abs(i - 2) * .8, 3.6, 5], PA, 'b', rot=[0, q * -8, q * (10 - i * 5)], pivot=[q * 20, 58 - i * 5.4, -11])
        n.cube([x(18, 5), 34, -13], [5, 28, 6], PA, 'r'); n.cube([x(19.4, 2), 36, -13.8], [2, 24, 1.2], RI, '*')
        t.cube([x(7, 14), 63, -9], [14, 17, 3], NI, '', rot=[12, q * -26, q * -14]); t.cube([x(8, 2.4), 63, -10.4], [2.4, 19, 2], PA, 'b', rot=[12, q * -26, q * -14])       # collar
        a = m.bone('right_arm' if q < 0 else 'left_arm', 'chest', (q * 28, 58, 0))
        a.cube([x(22, 22), 54, -12], [22, 14, 24], PA, 'r', rot=[0, 0, q * -12]); a.cube([x(21, 27), 66, -13], [27, 4, 26], GO, 'b', rot=[0, 0, q * -12]); a.cube([x(38, 5), 66, -3], [5, 20, 5], PA, 'b', rot=[0, 0, q * -30]); a.cube([x(30, 4), 68, -3], [4, 14, 4], PA, 'b', rot=[0, 0, q * -16])
        a.cube([x(28, 13), 38, -6], [13, 18, 12], NI, 'l')
        for i, (dx, y, s) in enumerate(((36, 30, 8), (31, 25, 5), (40, 20, 6), (35, 13, 4), (42, 9, 3))): a.cube([x(dx - s / 2, s), y, -s / 2], [s, s, s], (NI, PA, RI, NI, PA)[i], '*' if i == 2 else 'b', rot=[20 + i * 30, i * 40, 15])          # where the arms end in splinters
    h = m.bone('head', 'chest', (0, 66, -2)); h.cube([-7, 60, -6], [14, 17, 12], NI, 'l'); skull(m, h, 'head', (0, 76, -3), 1.12)
    m.build(); return m
def hand(q):
    """lies on its palm, the fingers point forward; q = -1 the right one (seen from him)"""
    m = Model('herald_hand_' + ('right' if q < 0 else 'left'), 256); m.bone('root'); b = m.bone('palm', 'root', (0, 5, 4)); x = mir(q)
    b.cube([-11, 2, -8], [22, 7, 20], NI, 'l'); b.cube([-11.6, 7.4, -8.4], [23.2, 3.4, 18], PA, 'r'); b.cube([-5, 10, -4], [10, 2, 10], GO, 'r'); b.cube([-3, 11, -2], [6, 2, 6], RI, '*'); b.cube([-4, .6, -2], [8, 2, 8], RI, '*')
    b.cube([-9, 1.6, 11], [18, 9, 7], NI, 'v'); b.cube([-11, .6, 16], [22, 11, 5], PA, 'r'); b.cube([-11.8, 3, 17.4], [23.6, 6, 2.2], RI, '*')
    for i, (dx, y, z, s) in enumerate(((-6, 4, 26, 6), (4, 7, 29, 5), (-1, 1, 33, 4), (6, 3, 37, 3), (-5, 8, 40, 2.6))): b.cube([dx - s / 2, y - s / 2 + 2, z - s / 2], [s, s, s], (NI, PA, RI, NI, PA)[i], '*' if i == 2 else 'b', rot=[20 + i * 30, i * 40, 15])
    for i in range(4):
        fx = q * (8.4 - i * 5.6); L = (9, 11, 11.6, 9.4)[i]; f = m.bone(f'finger{i}', 'palm', (fx, 6, -7)); f.cube([fx - 2.3, 3.4, -7.6 - L], [4.6, 5, L + 1], NI, 'l'); f.cube([fx - 2.7, 7, -7 - L * .92], [5.4, 2.4, L * .84], PA, 'b')
        g = m.bone(f'tip{i}', f'finger{i}', (fx, 5.6, -7.4 - L)); g.cube([fx - 2, 3.2, -7.4 - L - L * .8], [4, 4.4, L * .8 + .6], NI, 'l'); g.cube([fx - 2.3, 6.4, -7 - L - L * .8], [4.6, 2, L * .6], PA, 'b'); g.cube([fx - 1.4, 2.6, -11.4 - L - L * .8], [2.8, 3.4, 5], PA, 'b', rot=[-18, 0, 0]); g.cube([fx - 2.2, 4.6, -7 - L], [4.4, 1.2, 1.2], RI, '*b')
    t = m.bone('thumb', 'palm', (q * 11, 5, 4), [0, 0, 0]); t.cube([q * 11 - 2.4 + q * 2, 2.6, -8], [5, 5, 13], NI, 'l', rot=[0, q * -34, 0], pivot=[q * 11, 5, 4]); t.cube([q * 11 - 2.8 + q * 2, 6.4, -6], [5.8, 2.2, 9], PA, 'b', rot=[0, q * -34, 0], pivot=[q * 11, 5, 4]); t.cube([q * 11 - 1.4 + q * 2, 2.4, -12.6], [3, 3.4, 5], PA, 'b', rot=[0, q * -34, 0], pivot=[q * 11, 5, 4])
    m.build(); return m
def anims_duel():
    id = 'awakened_herald'; A = {}
    def put(n, L, bones, loop=False): A[f'animation.{id}.{n}'] = {'loop': loop, 'animation_length': L, 'bones': bones}
    def tails(L, amp, lean=0, n=1): return {f'tail{i}': {'rotation': K(*[(L * t / 4, [lean + amp * math.sin(i * 1.3 + t * math.pi / 2 * n), 0, amp * .6 * math.cos(i * 1.7 + t * math.pi / 2 * n)]) for t in range(5)])} for i in range(10)}
    def wings(L, *kv): return {f'wing_{"r" if q < 0 else "l"}{i}': r_(*[(t, [0, 0, q * a * (1 + .25 * i)]) for t, a in kv]) for q in (-1, 1) for i in range(3)}
    ring = lambda L, a: {'halo': r_((0, Z), (L, [0, 0, a]))}; orb = lambda L, n: {'orb': r_((0, Z), (L, [180 * n, 360 * n, 0]))}
    put('idle', 4, {'jaw': r_((0, [3, 0, 0]), (2, [7, 0, 0]), (4, [3, 0, 0])), 'body': pos((0, Z), (2, [0, 2.4, 0]), (4, Z)), 'chest': r_((0, Z), (2, [2, 0, 0]), (4, Z)), 'head': r_((0, [0, -5, 0]), (2, [3, 5, 0]), (4, [0, -5, 0])), 'right_arm': r_((0, [-8, 0, 6]), (2, [-12, 0, 9]), (4, [-8, 0, 6])), 'right_fore': r_((0, [-24, 0, 0]), (4, [-24, 0, 0])), 'left_arm': r_((0, [-14, 0, -8]), (2, [-20, 0, -11]), (4, [-14, 0, -8])), 'left_fore': r_((0, [-40, 0, 0]), (2, [-46, 0, 0]), (4, [-40, 0, 0])), 'halo': r_((0, [0, 0, -4]), (2, [0, 0, 4]), (4, [0, 0, -4])), **orb(4, 1), **tails(4, 6), **wings(4, (0, 0), (2, 6), (4, 0))}, True)
    put('glide', 1.6, {'jaw': r_((0, [8, 0, 0]), (1.6, [8, 0, 0])), 'body': both(((0, [20, 0, 0]), (1.6, [20, 0, 0])), ((0, Z), (.8, [0, 1.4, 0]), (1.6, Z))), 'head': r_((0, [-14, 0, 0]), (1.6, [-14, 0, 0])), 'right_arm': r_((0, [26, 0, 14]), (.8, [30, 0, 16]), (1.6, [26, 0, 14])), 'right_fore': r_((0, [-30, 0, 0]), (1.6, [-30, 0, 0])), 'left_arm': r_((0, [24, 0, -14]), (1.6, [24, 0, -14])), **orb(1.6, 1), **tails(1.6, 7, 16), **wings(1.6, (0, -14), (.8, -18), (1.6, -14))}, True)
    put('kneel', 3, {'jaw': r_((0, [14, 0, 0]), (1.5, [18, 0, 0]), (3, [14, 0, 0])), 'body': both(((0, [14, 0, 0]), (3, [14, 0, 0])), ((0, [0, -9, 0]), (1.5, [0, -8.2, 0]), (3, [0, -9, 0]))), 'head': r_((0, [24, 0, 0]), (3, [24, 0, 0])), 'right_arm': r_((0, [-58, 34, 0]), (3, [-58, 34, 0])), 'right_fore': r_((0, [-30, 0, 0]), (3, [-30, 0, 0])), 'left_arm': r_((0, [-58, -34, 0]), (3, [-58, -34, 0])), 'left_fore': r_((0, [-30, 0, 0]), (3, [-30, 0, 0])), 'blade': r_((0, [66, 0, 0]), (3, [66, 0, 0])), **ring(3, 360), **orb(3, 2), **tails(3, 4), **wings(3, (0, 40), (1.5, 46), (3, 40))}, True)
    # the blow lands after 1.1 s
    for n, q in (('slash1', 1), ('slash2', -1)):
        put(n, 1.7, {'body': r_((0, Z), (.9, [-6, q * 38, 0]), (1.02, [8, q * 20, 0]), (1.16, [14, -q * 46, 0]), (1.7, Z)), 'chest': r_((0, Z), (.9, [0, q * 24, 0]), (1.16, [6, -q * 24, 0]), (1.7, Z)), 'right_arm': r_((0, [-8, 0, 6]), (.9, [-84, q * 60, 0]), (1.0, [-86, q * 64, 0]), (1.18, [-80, -q * 58, 0]), (1.7, [-8, 0, 6])), 'right_fore': r_((0, [-24, 0, 0]), (.9, [-26, 0, 0]), (1.16, [-4, 0, 0]), (1.7, [-24, 0, 0])), 'blade': r_((0, Z), (.9, [84, 0, 0]), (1.18, [84, 0, 0]), (1.7, Z)), 'left_arm': r_((0, Z), (.9, [-30, 0, -40]), (1.18, [30, 0, -60]), (1.7, Z)), **wings(1.7, (0, 0), (.9, 26), (1.16, -20), (1.7, 0))})
    put('cast', 2, {'jaw': r_((0, [0, 0, 0]), (1, [26, 0, 0]), (1.25, [6, 0, 0]), (2, [0, 0, 0])), 'body': both(((0, Z), (1, [-10, 0, 0]), (1.25, [14, 0, 0]), (2, Z)), ((0, Z), (1, [0, 7, 0]), (1.25, [0, 0, 0]), (2, Z))), 'head': r_((0, Z), (1, [-16, 0, 0]), (1.25, [10, 0, 0]), (2, Z)), 'left_arm': r_((0, Z), (1, [-170, 0, 20]), (1.15, [-172, 0, 20]), (1.3, [-60, 0, 0]), (2, Z)), 'left_fore': r_((0, [-40, 0, 0]), (1, [-10, 0, 0]), (1.3, [0, 0, 0]), (2, [-40, 0, 0])), 'orb': {'scale': K((0, [1, 1, 1]), (1.1, [2.4, 2.4, 2.4]), (1.3, [.4, .4, .4]), (2, [1, 1, 1])), 'rotation': K((0, Z), (2, [360, 1080, 0]))}, 'right_arm': r_((0, Z), (1, [10, 0, 40]), (2, Z)), **wings(2, (0, 0), (1, 34), (1.25, -14), (2, 0)), **tails(2, 12)})
    put('fall', 1.6, {'jaw': r_((0, [30, 0, 0]), (0.95, [4, 0, 0]), (1.6, [0, 0, 0])), 'body': both(((0, [30, 0, 0]), (.8, [36, 0, 0]), (1.0, [44, 0, 0]), (1.6, Z)), ((0, Z), (1, [0, -5, 0]), (1.3, [0, -5, 0]), (1.6, Z))), 'right_arm': r_((0, [-150, 0, 0]), (.7, [-168, 0, 0]), (.95, [-40, 0, 0]), (1.6, [-8, 0, 6])), 'blade': r_((0, [60, 0, 0]), (.95, [40, 0, 0]), (1.6, Z)), 'left_arm': r_((0, [-150, 0, 0]), (.7, [-168, 0, 0]), (.95, [-50, 0, 0]), (1.6, Z)), **tails(1.6, 5, -34), **wings(1.6, (0, 50), (.8, 54), (1, -20), (1.6, 0))})
    put('spin', 1.9, {'jaw': r_((0, [0, 0, 0]), (0.9, [20, 0, 0]), (1.9, [0, 0, 0])), 'body': {'rotation': K((0, Z), (.9, [0, -60, 0]), (1.0, [0, 0, 0]), (1.45, [0, 1080, 0]), (1.9, [0, 1080, 0]))}, 'right_arm': r_((0, Z), (.8, [-86, 0, 90]), (1.5, [-86, 0, 90]), (1.9, Z)), 'blade': r_((0, Z), (.8, [80, 0, 0]), (1.5, [80, 0, 0]), (1.9, Z)), 'left_arm': r_((0, Z), (.8, [0, 0, -84]), (1.5, [0, 0, -84]), (1.9, Z)), **tails(1.9, 26), **wings(1.9, (0, 0), (.9, -20), (1.2, 30), (1.9, 0))})
    put('roar', 3, {'jaw': r_((0, [0, 0, 0]), (0.6, [0, 0, 0]), (1, [38, 0, 0]), (2.4, [36, 0, 0]), (3, [0, 0, 0])), 'body': both(((0, Z), (.6, [20, 0, 0]), (1, [-24, 0, 0]), (2.4, [-22, 0, 0]), (3, Z)), ((0, Z), (.6, [0, -4, 0]), (1, [0, 9, 0]), (2.4, [0, 9, 0]), (3, Z))), 'head': r_((0, Z), (1, [-26, -8, 0]), (1.4, [-26, 8, 0]), (1.8, [-26, -8, 0]), (2.2, [-26, 8, 0]), (3, Z)), 'right_arm': r_((0, Z), (.6, [-30, 0, 0]), (1, [10, 0, 76]), (2.4, [10, 0, 76]), (3, Z)), 'left_arm': r_((0, Z), (.6, [-30, 0, 0]), (1, [10, 0, -76]), (2.4, [10, 0, -76]), (3, Z)), 'halo': {'rotation': K((0, Z), (3, [0, 0, 720])), 'scale': K((0, [1, 1, 1]), (1, [1.35, 1.35, 1.35]), (2.4, [1.35, 1.35, 1.35]), (3, [1, 1, 1]))}, **wings(3, (0, 0), (.6, -26), (1, 40), (2.4, 44), (3, 0)), **tails(3, 18, 0, 3)})
    put('stagger', 2.4, {'jaw': r_((0, [0, 0, 0]), (0.2, [30, 0, 0]), (2, [20, 0, 0]), (2.4, [0, 0, 0])), 'body': both(((0, Z), (.2, [-26, 10, 0]), (.7, [22, 0, 0]), (2, [24, 0, 0]), (2.4, Z)), ((0, Z), (.7, [0, -7, 0]), (2, [0, -7, 0]), (2.4, Z))), 'head': r_((0, Z), (.2, [-20, 0, 0]), (.7, [26, 0, 10]), (2, [26, 0, 6]), (2.4, Z)), 'right_arm': r_((0, Z), (.7, [-20, 0, 6]), (2, [-20, 0, 6]), (2.4, Z)), **wings(2.4, (0, 0), (.7, 46), (2, 50), (2.4, 0))})
    put('vanish', .5, {'body': {'scale': K((0, [1, 1, 1]), (.35, [.1, 1.6, .1]), (.5, [0, 0, 0]))}})
    put('appear', .5, {'body': {'scale': K((0, [0, 0, 0]), (.15, [.1, 1.6, .1]), (.5, [1, 1, 1]))}})
    json.dump({'format_version': '1.8.0', 'animations': A}, open(OUT + f'animations/entity/{id}.animation.json', 'w'))
def anims_titan():
    id = 'herald_titan'; A = {}
    def put(n, L, bones, loop=False): A[f'animation.{id}.{n}'] = {'loop': loop, 'animation_length': L, 'bones': bones}
    def tails(L, amp): return {f'tail{i}': {'rotation': K(*[(L * t / 4, [amp * math.sin(i * 1.3 + t * math.pi / 2), 0, amp * .5 * math.cos(i * 1.7 + t * math.pi / 2)]) for t in range(5)])} for i in range(11)}
    def ribs(*kv): return {'rib_r': r_(*[(t, [0, a, 0]) for t, a in kv]), 'rib_l': r_(*[(t, [0, -a, 0]) for t, a in kv])}
    beat = lambda L, s: {'core': {'scale': K((0, [1, 1, 1]), (L * .12, [s, s, s]), (L * .3, [1, 1, 1]), (L * .42, [s, s, s]), (L * .6, [1, 1, 1]), (L, [1, 1, 1])), 'rotation': K((0, Z), (L, [0, 180, 0]))}}
    put('idle', 5, {'jaw': r_((0, [4, 0, 0]), (2.5, [9, 0, 0]), (5, [4, 0, 0])), 'body': pos((0, Z), (2.5, [0, 2.4, 0]), (5, Z)), 'chest': r_((0, [0, -2, 0]), (2.5, [3, 2, 0]), (5, [0, -2, 0])), 'head': r_((0, [17, 4, 0]), (2.5, [21, -4, 0]), (5, [17, 4, 0])), 'right_arm': r_((0, Z), (2.5, [0, 0, 5]), (5, Z)), 'left_arm': r_((0, Z), (2.5, [0, 0, -5]), (5, Z)), **ribs((0, 0), (2.5, 4), (5, 0)), **beat(5, 1.12), **tails(5, 4)}, True)
    bow = {'jaw': r_((0, [20, 0, 0]), (1.5, [28, 0, 0]), (3, [20, 0, 0])), 'body': both(((0, [20, 0, 0]), (1.5, [22, 0, 0]), (3, [20, 0, 0])), ((0, [0, -2, 0]), (3, [0, -2, 0]))), 'chest': r_((0, [-4, 0, 0]), (1.5, [-1, 0, 0]), (3, [-4, 0, 0])), 'head': r_((0, [-40, 0, 9]), (1.5, [-34, 0, 5]), (3, [-40, 0, 9])), 'right_arm': r_((0, [-24, 0, 0]), (3, [-24, 0, 0])), 'left_arm': r_((0, [-24, 0, 0]), (3, [-24, 0, 0])), **ribs((0, 62), (1.5, 66), (3, 62)), **beat(3, 1.3), **tails(3, 6)}
    put('bow', 3, bow, True)
    put('gaze', 3.2, {'jaw': r_((0, [0, 0, 0]), (0.8, [10, 0, 0]), (1.2, [28, 0, 0]), (2.8, [28, 0, 0]), (3.2, [0, 0, 0])), 'chest': r_((0, Z), (.8, [-10, 0, 0]), (1.2, [12, 0, 0]), (2.8, [12, 0, 0]), (3.2, Z)), 'head': r_((0, [6, 0, 0]), (.8, [-24, 0, 0]), (1.2, [26, 34, 0]), (2.8, [26, -34, 0]), (3.2, [6, 0, 0]))})
    put('roar', 3.4, {'jaw': r_((0, [0, 0, 0]), (0.8, [0, 0, 0]), (1.2, [40, 0, 0]), (2.8, [38, 0, 0]), (3.4, [0, 0, 0])), 'body': pos((0, Z), (.8, [0, -8, 0]), (1.2, [0, 8, 0]), (2.8, [0, 8, 0]), (3.4, Z)), 'chest': r_((0, Z), (.8, [16, 0, 0]), (1.2, [-16, 0, 0]), (2.8, [-14, 0, 0]), (3.4, Z)), 'head': r_((0, Z), (1.2, [-24, -7, 0]), (1.6, [-24, 7, 0]), (2, [-24, -7, 0]), (2.4, [-24, 7, 0]), (3.4, Z)), 'right_arm': r_((0, Z), (.8, [0, 0, -10]), (1.2, [0, 0, 50]), (2.8, [0, 0, 50]), (3.4, Z)), 'left_arm': r_((0, Z), (.8, [0, 0, 10]), (1.2, [0, 0, -50]), (2.8, [0, 0, -50]), (3.4, Z)), **ribs((0, 0), (1.2, 40), (2.8, 40), (3.4, 0)), **beat(3.4, 1.5)})
    put('right', 1.8, {'right_arm': r_((0, Z), (.9, [-40, 0, 60]), (1.1, [-60, 0, 0]), (1.8, Z)), 'chest': r_((0, Z), (.9, [-6, -16, 0]), (1.1, [10, 12, 0]), (1.8, Z))})
    put('left', 1.8, {'left_arm': r_((0, Z), (.9, [-40, 0, -60]), (1.1, [-60, 0, 0]), (1.8, Z)), 'chest': r_((0, Z), (.9, [-6, 16, 0]), (1.1, [10, -12, 0]), (1.8, Z))})
    put('death', 8, {'jaw': r_((0, [0, 0, 0]), (0.6, [40, 0, 0]), (8, [46, 0, 0])), 'chest': r_((0, Z), (.6, [-24, 0, 0]), (6, [-30, 0, 0]), (8, [-34, 0, 0])), 'head': {'rotation': K((0, Z), (.6, [-36, 0, 0]), (2, [-36, -12, 0]), (3, [-38, 12, 0]), (4, [-38, -12, 0]), (8, [-44, 0, 0])), 'scale': K((0, [1, 1, 1]), (6.6, [1, 1, 1]), (7.4, [0, 0, 0]))}, **{k: {**v, 'scale': K((0, [1, 1, 1]), (5.6, [1, 1, 1]), (6.8, [0, 0, 0]))} for k, v in ribs((0, 0), (.6, 70), (6, 90), (8, 90)).items()}, 'core': {'scale': K((0, [1, 1, 1]), (1, [1.6, 1.6, 1.6]), (3, [2.2, 2.2, 2.2]), (5, [3, 3, 3]), (6.2, [4.4, 4.4, 4.4]), (7, [6, 6, 6]), (7.4, [0, 0, 0])), 'rotation': K((0, Z), (7.4, [720, 1440, 0]))}, **{n: {'rotation': K((0, Z), (.6, [0, 0, q * -70]), (8, [0, 0, q * -90])), 'scale': K((0, [1, 1, 1]), (3.4, [1, 1, 1]), (4.6, [0, 0, 0])), 'position': K((0, Z), (3, Z), (4.6, [q * 30, 20, 0]))} for n, q in (('right_arm', -1), ('left_arm', 1))}, 'body': {'scale': K((0, [1, 1, 1]), (6.9, [1, 1, 1]), (7.4, [0, 0, 0]))}, **{f'tail{i}': {'scale': K((0, [1, 1, 1]), (1.5 + i * .3, [1, 1, 1]), (2.5 + i * .3, [0, 0, 0]))} for i in range(11)}})
    json.dump({'format_version': '1.8.0', 'animations': A}, open(OUT + f'animations/entity/{id}.animation.json', 'w'))
def anims_hand(q):
    id = 'herald_hand_' + ('right' if q < 0 else 'left'); A = {}
    def put(n, L, bones, loop=False): A[f'animation.{id}.{n}'] = {'loop': loop, 'animation_length': L, 'bones': bones}
    def fingers(L, *kv, wave=0):
        out = {}
        for i in range(4):
            out[f'finger{i}'] = r_(*[(t, [a + wave * math.sin(i * .9 + t / L * 2 * math.pi), 0, 0]) for t, a in kv]); out[f'tip{i}'] = r_(*[(t, [a * 1.3 + wave * math.sin(i * .9 + t / L * 2 * math.pi - .7), 0, 0]) for t, a in kv])
        return out
    put('idle', 4, {'palm': both(((0, [-16, 0, q * 6]), (2, [-20, 0, q * 9]), (4, [-16, 0, q * 6])), ((0, Z), (2, [0, 3, 0]), (4, Z))), **fingers(4, (0, 18), (1, 18), (2, 18), (3, 18), (4, 18), wave=9), 'thumb': r_((0, [0, q * 10, 0]), (2, [0, q * 16, 0]), (4, [0, q * 10, 0]))}, True)
    put('raise', 1, {'palm': r_((0, [-34, 0, 0]), (1, [-34, 0, 0])), **fingers(1, (0, -16), (1, -16)), 'thumb': r_((0, [0, q * -20, 0]), (1, [0, q * -20, 0]))}, True)
    put('rest', 2, {'palm': r_((0, Z), (1, [0, 0, q * 1.4]), (2, Z)), **fingers(2, (0, 2), (.5, 2), (1, 2), (1.5, 2), (2, 2), wave=3), 'thumb': r_((0, [0, q * -14, 0]), (2, [0, q * -14, 0]))}, True)
    put('wall', 1, {'palm': both(((0, [0, 0, q * -84]), (1, [0, 0, q * -84])), ((0, [0, 9, 0]), (1, [0, 9, 0]))), **fingers(1, (0, 8), (1, 8)), 'thumb': r_((0, [0, q * -10, 0]), (1, [0, q * -10, 0]))}, True)
    put('hurt', .5, {'palm': {'position': K((0, Z), (.1, [2, 1, 0]), (.2, [-2, 0, 0]), (.3, [1.4, 1, 0]), (.5, Z))}})
    put('death', 3, {'palm': {'rotation': K((0, Z), (1, [-70, 0, q * 30]), (3, [-90, 0, q * 40])), 'scale': K((0, [1, 1, 1]), (2.2, [1, 1, 1]), (3, [0, 0, 0]))}, **fingers(3, (0, 0), (1, 60), (3, 80))})
    json.dump({'format_version': '1.8.0', 'animations': A}, open(OUT + f'animations/entity/{id}.animation.json', 'w'))
def pose(id, name, t):
    """the rotations of one moment, for the preview"""
    A = json.load(open(OUT + f'animations/entity/{id}.animation.json'))['animations'][f'animation.{id}.{name}']['bones']; out = {}
    for b, ch in A.items():
        kv = ch.get('rotation')
        if not kv: continue
        ks = sorted(((float(k), v if isinstance(v, list) else v.get('vector', v.get('post', [0, 0, 0]))) for k, v in kv.items())); lo = ks[0]; hi = ks[-1]
        for a, c in zip(ks, ks[1:]):
            if a[0] <= t <= c[0]: lo, hi = a, c; break
        f = 0 if hi[0] == lo[0] else max(0, min(1, (t - lo[0]) / (hi[0] - lo[0]))); out[b] = [lo[1][i] + (hi[1][i] - lo[1][i]) * f for i in range(3)]
    return out
if __name__ == '__main__':
    a = duel(); t = titan(); r = hand(-1); hand(1); anims_duel(); anims_titan(); anims_hand(-1); anims_hand(1)
    if 'face' in sys.argv:
        W = Image.new('RGB', (760 * 4, 760 * 2))
        for i, (mo, y, p, n, tm, sc, up) in enumerate(((t, 0, 0, 'idle', 0, 11, 66), (t, -35, 6, 'idle', 0, 11, 66), (t, -90, 0, 'idle', 0, 11, 66), (t, 150, 10, 'idle', 0, 11, 66), (t, -20, -12, 'roar', 1.6, 11, 66), (t, 30, 14, 'idle', 0, 11, 66), (a, -25, 0, 'idle', 0, 34, 43), (a, -20, 0, 'roar', 1.6, 34, 43))):
            im = mo.preview(yaw=y, pitch=p, scale=sc, W=760, H=760 + int(up * sc), pose=pose(mo.id, n, tm)); W.paste(im.crop((0, 0, 760, 760)), (i % 4 * 760, i // 4 * 760))
        W.resize((1900, 950), Image.LANCZOS).save('/tmp/face.png'); sys.exit()
    V = [(a, -28, 10, 6, 'idle', 0), (a, -28, 10, 6, 'slash1', .9), (a, -28, 10, 6, 'slash1', 1.17), (a, -28, 10, 6, 'cast', 1), (a, -28, 10, 6, 'fall', .6), (a, -28, 10, 6, 'spin', 1.45), (a, -28, 10, 6, 'roar', 1.4), (a, -28, 10, 6, 'kneel', 0),
         (t, 0, -4, 3.4, 'idle', 0), (t, -30, 8, 3.2, 'bow', 0), (t, -20, 0, 3.4, 'roar', 1.4), (r, -30, -30, 7, 'idle', 0), (r, -30, -30, 7, 'raise', 0), (r, -30, -30, 7, 'rest', 0), (r, 0, -20, 7, 'wall', 0), (a, 150, 10, 6, 'glide', 0)]
    W = Image.new('RGB', (480 * 8, 620 * 2))
    for i, (mo, y, p, s, n, tm) in enumerate(V): W.paste(mo.preview(yaw=y, pitch=p, scale=s, pose=pose(mo.id, n, tm)), ((i % 8) * 480, i // 8 * 620))
    W.resize((1920, 620)).save('/tmp/herald.png')
