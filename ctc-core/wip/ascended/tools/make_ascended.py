"""CtC Ascended look, built on the real base textures (keeps every pixel, adds gold and light)."""
import colorsys, json, math, os, random, shutil, sys
from PIL import Image

BASE = sys.argv[1]   # extracted ctc_base_assets
OUT = sys.argv[2]
GL = (255, 236, 150, 255)    # gold light
GM = (222, 168, 58, 255)     # gold mid
GD = (138, 88, 24, 255)      # gold dark
SPARK = (255, 250, 220, 255)


def lum(c):
    return 0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]


def sat_val(c):
    h, s, v = colorsys.rgb_to_hsv(c[0] / 255, c[1] / 255, c[2] / 255)
    return h, s, v


def accent(img):
    """The item's own colour: the most saturated bright colour cluster."""
    best, score = (200, 200, 255), -1
    px = img.load()
    for y in range(img.height):
        for x in range(img.width):
            c = px[x, y]
            if c[3] < 200:
                continue
            h, s, v = sat_val(c)
            sc = s * v
            if sc > score and v > 0.45:
                best, score = c[:3], sc
    if score < 0.15:   # grey metal: a cool silver-blue core
        best = (170, 220, 255)
    return best


def lighten(c, k):
    return tuple(int(c[i] + (255 - c[i]) * k) for i in range(3)) + (255,)


def gild_frame(fr, motes=True, seed=0, t=0, acc=(255, 255, 255)):
    w, h = fr.size
    src = fr.load()
    out = fr.copy()
    o = out.load()
    glow = Image.new('RGBA', (w, h), (0, 0, 0, 0))
    g = glow.load()
    op = lambda x, y: 0 <= x < w and 0 <= y < h and src[x, y][3] > 0

    for y in range(h):
        for x in range(w):
            c = src[x, y]
            if c[3] == 0:
                continue
            edge_ul = not op(x - 1, y) or not op(x, y - 1)
            edge_dr = not op(x + 1, y) or not op(x, y + 1)
            if (edge_ul or edge_dr) and lum(c) < 95 and c[3] == 255:
                # the dark outline becomes gold filigree, lit from the top left
                o[x, y] = GL if edge_ul and not edge_dr else GD if edge_dr and not edge_ul else GM
            else:
                hh, s, v = sat_val(c)
                if c[3] == 255 and s > 0.35 and v > 0.55:
                    # the item's glowing parts (runes, energy lines, gems): a little brighter + emissive
                    lc = lighten(c, 0.18)
                    o[x, y] = lc
                    g[x, y] = lc

    if motes:
        rnd = random.Random(seed)
        tip = None
        for y in range(h):
            for x in range(w - 1, -1, -1):
                if op(x, y):
                    tip = (x, y)
                    break
            if tip:
                break
        # tip twinkle on frames 0-2
        if tip and t % 8 in (0, 1, 2):
            r = 1 if t % 8 != 1 else 2
            for dx, dy in [(r, 0), (-r, 0), (0, r), (0, -r)]:
                x, y = tip[0] + dx, tip[1] + dy
                if 0 <= x < w and 0 <= y < h and not op(x, y):
                    o[x, y] = SPARK
                    g[x, y] = SPARK
        # floating motes drifting up along the item
        opaque = [(x, y) for y in range(h) for x in range(w) if op(x, y)]
        for m in range(4):
            sx, sy = rnd.choice(opaque)
            sx += rnd.choice([-3, -2, 2, 3])
            phase = rnd.randrange(8)
            k = (t + phase) % 8
            if k >= 6:
                continue
            x, y = sx, sy - k
            if 0 <= x < w and 0 <= y < h and not op(x, y):
                col = GL if m % 2 == 0 else lighten(acc, 0.45)
                if k >= 4:
                    col = col[:3] + (255,)
                    col = tuple(int(col[i] * 0.8) for i in range(3)) + (255,)
                o[x, y] = col
                g[x, y] = col
    return out, glow


def weapon(name, motes=True):
    p = f'{BASE}/assets/ctc/textures/item/{name}.png'
    im = Image.open(p).convert('RGBA')
    w = im.width
    frames = im.height // w
    acc = accent(im.crop((0, 0, w, w)))
    out = Image.new('RGBA', im.size)
    glow = Image.new('RGBA', im.size)
    for f in range(frames):
        fr = im.crop((0, f * w, w, (f + 1) * w))
        a, gm = gild_frame(fr, motes, seed=__import__("zlib").crc32(name.encode()), t=f, acc=acc)
        out.paste(a, (0, f * w))
        glow.paste(gm, (0, f * w))
    base = name.replace('_hand', '').replace('_3d', '')
    suffix = name[len(base):]
    dst = f'{OUT}/assets/ctc/textures/item/{base}_ascended{suffix}'
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    out.save(dst + '.png')
    glow.save(dst + '_glowmask.png')
    shutil.copy(p + '.mcmeta', dst + '.png.mcmeta')


for n in ['steel_saber', 'titanium_blade', 'witherite_cleaver', 'martian_glaive', 'tungsten_hammer', 'voidsteel_sword', 'voidsteel_battle_axe']:
    weapon(n, True)
for n in ['martian_glaive_hand', 'voidsteel_sword_hand', 'voidsteel_battle_axe_hand', 'tungsten_hammer_3d']:
    weapon(n, False)

# ---------------------------------------------------------------- armor
CORE = {'steel': (150, 215, 255), 'titanium': (110, 230, 255), 'tungsten': (255, 170, 70), 'voidsteel': (200, 110, 255)}


def armor(m):
    geo = json.load(open(f'{BASE}/assets/ctccore/geo/armor/{m}_armor.geo.json'))['minecraft:geometry'][0]
    im = Image.open(f'{BASE}/assets/ctccore/textures/armor/{m}_armor.png').convert('RGBA')
    gpath = f'{BASE}/assets/ctccore/textures/armor/{m}_armor_glowmask.png'
    glow = Image.open(gpath).convert('RGBA') if os.path.exists(gpath) else Image.new('RGBA', im.size)
    px, gp = im.load(), glow.load()
    core = CORE[m]
    for bone in geo['bones']:
        for c in bone.get('cubes', []):
            uv = c.get('uv')
            if not isinstance(uv, dict):
                continue
            for face, d in uv.items():
                (u, v), (fw, fh) = d['uv'], d['uv_size']
                u, v, fw, fh = int(u), int(v), int(round(abs(fw))), int(round(abs(fh)))
                side = face in ('north', 'south', 'east', 'west')
                full = fw >= 6 and fh >= 6
                cuff = not full and fw >= 3 and fh >= 4 and side
                band = bone['name'] == 'armorHead' and side and fw >= 8   # gold band round the helmet
                pauldron = 'Arm' in bone['name'] and side and fh >= 3 and fw >= 4
                if band or pauldron:
                    for x in range(u, u + fw):
                        if 0 <= x < im.width and px[x, v][3] == 255:
                            px[x, v] = GL
                if not full and not cuff:
                    continue
                # gold frame on every plate face, lit from the top
                for x in range(u, u + fw):
                    for y in range(v, v + fh):
                        if not (0 <= x < im.width and 0 <= y < im.height):
                            continue
                        c0 = px[x, y]
                        if c0[3] < 255:
                            continue   # keep the see-through visor
                        top, bot = y == v, y == v + fh - 1
                        left, right = x == u, x == u + fw - 1
                        if cuff:
                            if bot:
                                px[x, y] = GM
                            continue
                        if top:
                            px[x, y] = GL
                        elif bot:
                            px[x, y] = GD
                        elif left or right:
                            px[x, y] = GM
                # glowing core in the middle of the big front/back plates (chest, helmet crest)
                if face in ('north', 'south') and fw >= 6 and fh >= 6:
                    cx, cy = u + fw // 2 - 1, v + fh // 2 - 1
                    own = sum(1 for x in range(cx - 1, cx + 3) for y in range(cy - 1, cy + 3) if sat_val(px[x, y])[1] > 0.45 and sat_val(px[x, y])[2] > 0.5)
                    if own >= 3:
                        # the plate already has its own gem / light: keep it, just make it glow
                        for x in range(cx - 1, cx + 3):
                            for y in range(cy - 1, cy + 3):
                                c1 = px[x, y]
                                if sat_val(c1)[1] > 0.45 and sat_val(c1)[2] > 0.5:
                                    gp[x, y] = lighten(c1, 0.2)
                        continue
                    for x, y in [(cx, cy), (cx + 1, cy), (cx, cy + 1), (cx + 1, cy + 1)]:
                        if px[x, y][3] == 255:
                            px[x, y] = core + (255,)
                            gp[x, y] = core + (255,)
                    for x, y in [(cx - 1, cy), (cx + 2, cy + 1), (cx, cy - 1), (cx + 1, cy + 2)]:
                        if px[x, y][3] == 255:
                            px[x, y] = GL
    dst = f'{OUT}/assets/ctccore/textures/armor/{m}_armor_ascended'
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    im.save(dst + '.png')
    glow.save(dst + '_glowmask.png')


for m in CORE:
    armor(m)
print('ok')
