
#!/usr/bin/env python3

"""

CtC 2.8 — Phase 3B Incremental Delta Generator (for Claude)

===========================================================

Usage:

    python3 update_ctc_phase3b_assets.py src/main/resources



Writes/updates ONLY the Phase 3B delta assets (does NOT touch The Wall,

Seismic Drill, Leviathan Axe, Rift Trophies, or Phase 2 boss models):

  1. 16 authentic 16x16 Minecraft/Create item & spawn-egg PNGs

  2. 7 authentic 16x16 Minecraft/Create block PNGs + 3 glowmasks

  3. 2 translucent 32x64 Anomaly Beam PNGs (core + rotating aura)

  4. 10 reworked 47x47 Boss Arena .nbt files (Variant A + NEW Variant B)

  5. 2 detailed 3D Boss Chip Overlays (Ender Dragon + Wither) snapped onto

     vanilla models (.geo.json, .animation.json, .png, _glowmask.png)

"""

import os, sys, math, json, gzip, struct

from PIL import Image



RES_ROOT    = sys.argv[1] if len(sys.argv) > 1 else os.path.join("src", "main", "resources")

ASSETS_ROOT = os.path.join(RES_ROOT, "assets", "ctccore")

DATA_STRUCT = os.path.join(RES_ROOT, "data", "ctccore", "structure")



def clamp(v, lo=0, hi=255):

    return max(lo, min(hi, int(round(v))))



def lerp(a, b, t):

    return a + (b - a) * t



def mix(c1, c2, t):

    return (

        clamp(lerp(c1[0], c2[0], t)),

        clamp(lerp(c1[1], c2[1], t)),

        clamp(lerp(c1[2], c2[2], t)),

        clamp(lerp(c1[3] if len(c1) > 3 else 255, c2[3] if len(c2) > 3 else 255, t)),

    )




FORBIDDEN_PRECIOUS = {

    "minecraft:emerald_block", "minecraft:gold_block", "minecraft:diamond_block",

    "minecraft:netherite_block", "minecraft:raw_gold_block",

}



def nbt_tag(t, name, payload):

    nb = name.encode("utf-8")

    return struct.pack(">BH", t, len(nb)) + nb + payload



def nbt_int(v): return struct.pack(">i", int(v))

def nbt_str(s):

    b = s.encode("utf-8")

    return struct.pack(">H", len(b)) + b

def nbt_list(elem_t, items):

    return struct.pack(">Bi", elem_t, len(items)) + b"".join(items)

def nbt_comp(entries):

    return b"".join(entries) + b"\x00"



def write_structure_nbt(path, size, blocks_dict, loot_tables=None):

    sx, sy, sz = size

    assert sx <= 48 and sy <= 48 and sz <= 48, f"Oversized {path}: {size}"

    palette = []

    p_idx = {}

    block_entries = []

    loot_tables = loot_tables or {}

    lootr_count = 0

    for (x, y, z), bspec in sorted(blocks_dict.items()):

        if not (0 <= x < sx and 0 <= y < sy and 0 <= z < sz):

            continue

        if isinstance(bspec, tuple):

            bname, props = bspec

        else:

            bname, props = bspec, None

        assert bname not in FORBIDDEN_PRECIOUS, f"Forbidden precious block {bname} in {path}"

        key = (bname, tuple(sorted(props.items())) if props else ())

        if key not in p_idx:

            p_idx[key] = len(palette)

            pent = [nbt_tag(8, "Name", nbt_str(bname))]

            if props:

                pent.append(nbt_tag(10, "Properties", nbt_comp([nbt_tag(8, k, nbt_str(v)) for k, v in sorted(props.items())])))

            palette.append(nbt_comp(pent))

        bent = [

            nbt_tag(9, "pos", nbt_list(3, [nbt_int(x), nbt_int(y), nbt_int(z)])),

            nbt_tag(3, "state", nbt_int(p_idx[key])),

        ]

        if (x, y, z) in loot_tables:

            lootr_count += 1

            lt = loot_tables[(x, y, z)]

            bent.append(nbt_tag(10, "nbt", nbt_comp([

                nbt_tag(8, "id", nbt_str("lootr:lootr_chest")),

                nbt_tag(8, "LootTable", nbt_str(lt)),

            ])))

        block_entries.append(nbt_comp(bent))

    root = nbt_tag(10, "", nbt_comp([

        nbt_tag(3, "DataVersion", nbt_int(3955)),

        nbt_tag(9, "size", nbt_list(3, [nbt_int(sx), nbt_int(sy), nbt_int(sz)])),

        nbt_tag(9, "palette", nbt_list(10, palette)),

        nbt_tag(9, "blocks", nbt_list(10, block_entries)),

        nbt_tag(9, "entities", nbt_list(10, [])),

    ]))

    with gzip.open(path, "wb") as f:

        f.write(root)

    return len(block_entries), lootr_count



def set_b(b, x, y, z, name):

    b[(int(x), int(y), int(z))] = name



# =====================================================================

# 1A. VOID HERALD SANCTUM (47x30x47) — Grand Octagonal Rift Cathedral

# =====================================================================

def build_void_herald_sanctum():

    S = (47, 30, 47)

    cx, cz = 23, 23

    b, lt = {}, {}

    for x in range(47):

        for z in range(47):

            dx, dz = x - cx, z - cz

            r = math.hypot(dx, dz)

            oct_r = max(abs(dx), abs(dz), (abs(dx) + abs(dz)) * 0.707)

            if oct_r <= 22.2:

                # Base foundation slab

                set_b(b, x, 0, z, "minecraft:obsidian")

                if oct_r > 20.4:

                    set_b(b, x, 1, z, "minecraft:crying_obsidian" if (x + z) % 3 == 0 else "minecraft:polished_blackstone_bricks")

                    set_b(b, x, 2, z, "minecraft:polished_blackstone_bricks")

                    if (x + z) % 2 == 0:

                        set_b(b, x, 3, z, "minecraft:polished_blackstone_wall")

                elif abs(dx) <= 1 or abs(dz) <= 1:

                    # Sunken glowing rift channels along cardinal axes

                    set_b(b, x, 1, z, "minecraft:purple_stained_glass")

                    if (abs(dx) + abs(dz)) % 4 == 0:

                        set_b(b, x, 0, z, "minecraft:shroomlight")

                elif 12.0 <= r <= 14.2:

                    set_b(b, x, 1, z, "minecraft:purpur_block")

                elif r <= 5.5:

                    set_b(b, x, 1, z, "minecraft:crying_obsidian")

                    set_b(b, x, 2, z, "minecraft:amethyst_block" if r <= 3.2 else "minecraft:end_stone_bricks")

                else:

                    set_b(b, x, 1, z, "minecraft:end_stone_bricks" if (x + z) % 2 == 0 else "minecraft:polished_deepslate")

    # 8 Towering Gothic Rift Rib-Arches converging toward open crown

    for k in range(8):

        ang = k * math.pi / 4.0

        for step in range(26):

            rad = 20.5 - (step / 25.0) * 10.5

            y = 2 + step

            px, pz = int(round(cx + math.cos(ang) * rad)), int(round(cz + math.sin(ang) * rad))

            for ox in (-1, 0, 1):

                for oz in (-1, 0, 1):

                    if abs(ox) + abs(oz) <= (1 if step < 18 else 0):

                        mat = "minecraft:crying_obsidian" if (step % 4 == 0) else "minecraft:obsidian"

                        set_b(b, px + ox, y, pz + oz, mat)

            if step in (8, 16, 23):

                set_b(b, px, y, pz, "minecraft:magenta_stained_glass")

        # Raised combat balcony on 4 diagonal piers

        if k % 2 == 1:

            bx, bz = int(round(cx + math.cos(ang) * 16.0)), int(round(cz + math.sin(ang) * 16.0))

            for ox in range(-2, 3):

                for oz in range(-2, 3):

                    set_b(b, bx + ox, 8, bz + oz, "minecraft:purpur_block")

                    if max(abs(ox), abs(oz)) == 2:

                        set_b(b, bx + ox, 9, bz + oz, "minecraft:end_stone_brick_wall")

    # Floating upper crown ring at Y=26..28

    for deg in range(0, 360, 4):

        rad = math.radians(deg)

        rx, rz = int(round(cx + math.cos(rad) * 10.0)), int(round(cz + math.sin(rad) * 10.0))

        set_b(b, rx, 27, rz, "minecraft:crying_obsidian")

        set_b(b, rx, 28, rz, "minecraft:purple_stained_glass")

    # Central floating amethyst resonance crystal (Y=10..15)

    for dy in range(-2, 3):

        w = 2 - abs(dy)

        for ox in range(-w, w + 1):

            for oz in range(-w, w + 1):

                if abs(ox) + abs(oz) <= w:

                    set_b(b, cx + ox, 13 + dy, cz + oz, "minecraft:amethyst_block" if abs(dy) < 2 else "minecraft:magenta_stained_glass")

    # 2 Lootr chests on cardinal shrines

    for px, pz, face in ((cx, cz - 18, "south"), (cx, cz + 18, "north")):

        set_b(b, px, 2, pz, ("lootr:lootr_chest", {"facing": face}))

        lt[(px, 2, pz)] = "ctccore:chests/void_herald_sanctum"

    return S, b, lt



# =====================================================================

# 1B. VOID HERALD SANCTUM — SPIRE VARIANT (47x34x47)

# =====================================================================

def build_void_herald_sanctum_spire():

    S = (47, 34, 47)

    cx, cz = 23, 23

    b, lt = {}, {}

    # Outer suspended ring platform (r 13..22) + inner dais (r <= 7.5) connected by 4 glowing rift bridges

    for x in range(47):

        for z in range(47):

            dx, dz = x - cx, z - cz

            r = math.hypot(dx, dz)

            on_ring = (13.0 <= r <= 21.5)

            on_dais = (r <= 7.5)

            on_bridge = ((abs(dx) <= 2 or abs(dz) <= 2) and r <= 21.0)

            if on_ring or on_dais or on_bridge:

                set_b(b, x, 3, z, "minecraft:obsidian")

                if on_dais:

                    set_b(b, x, 4, z, "minecraft:crying_obsidian" if r > 5.5 else "minecraft:end_stone_bricks")

                    if r <= 2.5:

                        set_b(b, x, 5, z, "minecraft:amethyst_block")

                elif on_bridge and not on_ring:

                    set_b(b, x, 4, z, "minecraft:purple_stained_glass" if (abs(dx) == 0 or abs(dz) == 0) else "minecraft:purpur_block")

                else:

                    set_b(b, x, 4, z, "minecraft:end_stone_bricks" if (x + z) % 2 == 0 else "minecraft:polished_blackstone_bricks")

                # Underside jagged hanging stalactites

                if (x * 7 + z * 13) % 5 == 0 and r > 4:

                    for dy in range(1, 3):

                        set_b(b, x, 3 - dy, z, "minecraft:blackstone")

            elif r <= 22.5:

                # Abyss floor at y=0 with glowing void cracks

                set_b(b, x, 0, z, "minecraft:blackstone")

                if (x + z) % 7 == 0:

                    set_b(b, x, 0, z, "minecraft:purple_stained_glass")

    # 4 Massive leaning shattered Obsidian Monolith Spires at diagonals (up to Y=32!)

    for sx_d, sz_d in ((-1,-1),(-1,1),(1,-1),(1,1)):

        for h in range(29):

            dist = 18.5 - h * 0.22

            px = int(round(cx + sx_d * dist * 0.707))

            pz = int(round(cz + sz_d * dist * 0.707))

            rad = 2 if h < 14 else (1 if h < 24 else 0)

            for ox in range(-rad, rad + 1):

                for oz in range(-rad, rad + 1):

                    if abs(ox) + abs(oz) <= rad + 1:

                        mat = "minecraft:crying_obsidian" if (h % 5 == 0) else ("minecraft:amethyst_block" if h > 25 else "minecraft:obsidian")

                        set_b(b, px + ox, 4 + h, pz + oz, mat)

            if h in (10, 18, 25):

                set_b(b, px, 4 + h, pz, "minecraft:shroomlight")

    # 2 Lootr chests on opposing bridge landings

    for px, pz, face in ((cx - 19, cz, "east"), (cx + 19, cz, "west")):

        set_b(b, px, 5, pz, ("lootr:lootr_chest", {"facing": face}))

        lt[(px, 5, pz)] = "ctccore:chests/void_herald_sanctum"

    return S, b, lt



# =====================================================================

# 2A. SUN OBSERVATORY (47x30x47) — Grand Brass & Quartz Solar Observatory

# =====================================================================

def build_sun_observatory():

    S = (47, 30, 47)

    cx, cz = 23, 23

    b, lt = {}, {}

    for x in range(47):

        for z in range(47):

            dx, dz = x - cx, z - cz

            r = math.hypot(dx, dz)

            if r <= 22.0:

                set_b(b, x, 0, z, "minecraft:smooth_quartz")

                if r > 20.2:

                    set_b(b, x, 1, z, "create:brass_casing")

                    set_b(b, x, 2, z, "minecraft:quartz_pillar")

                    if (x + z) % 3 == 0:

                        set_b(b, x, 3, z, "minecraft:oxidized_cut_copper")

                elif 11.5 <= r <= 13.0 or r <= 4.5:

                    set_b(b, x, 1, z, "minecraft:cut_copper" if r <= 4.5 else "create:brass_casing")

                elif abs(dx) <= 1 or abs(dz) <= 1:

                    set_b(b, x, 1, z, "minecraft:orange_stained_glass")

                    if (abs(dx) + abs(dz)) % 4 == 0:

                        set_b(b, x, 0, z, "minecraft:glowstone")

                else:

                    set_b(b, x, 1, z, "minecraft:smooth_quartz" if (x + z) % 2 == 0 else "minecraft:quartz_bricks")

    # Twin intersecting Brass & Quartz Meridian Arches spanning the whole 44-block dome!

    for deg in range(0, 181, 3):

        rad = math.radians(deg)

        # Arch along X

        ax = int(round(cx + math.cos(rad) * 20.5))

        ay = int(round(2 + math.sin(rad) * 25.0))

        for oz in (-1, 0, 1):

            mat = "create:brass_casing" if abs(oz) == 1 else "minecraft:glowstone"

            set_b(b, ax, ay, cz + oz, mat if deg % 9 != 0 else "minecraft:cut_copper")

        # Arch along Z

        az = int(round(cz + math.cos(rad) * 20.5))

        for ox in (-1, 0, 1):

            mat = "minecraft:quartz_pillar" if abs(ox) == 1 else "minecraft:yellow_stained_glass"

            set_b(b, cx + ox, ay, az, mat)

    # 8 Perimeter Solar Columns

    for k in range(8):

        ang = k * math.pi / 4.0 + math.pi / 8.0

        px, pz = int(round(cx + math.cos(ang) * 19.0)), int(round(cz + math.sin(ang) * 19.0))

        for y in range(2, 13):

            set_b(b, px, y, pz, "minecraft:quartz_pillar")

        set_b(b, px, 13, pz, "create:brass_casing")

        set_b(b, px, 14, pz, "minecraft:shroomlight")

    # Angled Giant Copper/Brass Solar Telescope aimed skyward

    for t in range(18):

        tx = int(round(cx - 5 + t * 0.75))

        ty = int(round(4 + t * 0.85))

        for oy in (-1, 0, 1):

            for oz in (-1, 0, 1):

                if abs(oy) + abs(oz) <= 1:

                    mat = "minecraft:yellow_stained_glass" if t == 17 else ("create:brass_casing" if t % 4 == 0 else "minecraft:cut_copper")

                    set_b(b, tx, ty + oy, cz + oz, mat)

    for px, pz, face in ((cx - 17, cz, "east"), (cx + 17, cz, "west")):

        set_b(b, px, 2, pz, ("lootr:lootr_chest", {"facing": face}))

        lt[(px, 2, pz)] = "ctccore:chests/sun_observatory"

    return S, b, lt



# =====================================================================

# 2B. SUN OBSERVATORY — CELESTIAL ORRERY VARIANT (47x30x47)

# =====================================================================

def build_sun_observatory_orrery():

    S = (47, 30, 47)

    cx, cz = 23, 23

    b, lt = {}, {}

    # 3 Stepped concentric quartz & brass temple terraces

    for x in range(47):

        for z in range(47):

            dx, dz = x - cx, z - cz

            r = math.hypot(dx, dz)

            if r <= 22.0:

                tier = 1 if r > 15.5 else (2 if r > 9.0 else 3)

                for y in range(tier + 1):

                    mat = "minecraft:smooth_quartz" if y == tier else "minecraft:quartz_bricks"

                    if abs(r - 15.5) < 0.8 or abs(r - 9.0) < 0.8 or r > 21.0:

                        mat = "create:brass_casing"

                    set_b(b, x, y, z, mat)

    # 4 Tall Gilded Sun-Mirror Pylons at diagonals (Y=2..21)

    for sx_d, sz_d in ((-1,-1),(-1,1),(1,-1),(1,1)):

        px, pz = cx + sx_d * 14, cz + sz_d * 14

        for y in range(2, 20):

            for ox in (-1, 0, 1):

                for oz in (-1, 0, 1):

                    if max(abs(ox), abs(oz)) == 1 and y > 14:

                        continue

                    set_b(b, px + ox, y, pz + oz, "create:brass_casing" if y % 4 == 0 else "minecraft:quartz_pillar")

        # Glowing solar mirror dish at top

        for ox in range(-2, 3):

            for oz in range(-2, 3):

                if abs(ox) + abs(oz) <= 2:

                    set_b(b, px + ox, 20, pz + oz, "minecraft:shroomlight" if (ox == 0 and oz == 0) else "minecraft:orange_stained_glass")

    # Suspended Celestial Orrery Rings overhead (Y=18..25) + central blazing sun sphere

    for deg in range(0, 360, 4):

        rad = math.radians(deg)

        # Tilted outer brass ring

        rx = int(round(cx + math.cos(rad) * 12.0))

        rz = int(round(cz + math.sin(rad) * 12.0))

        ry = int(round(19 + math.sin(rad) * 4.5))

        set_b(b, rx, ry, rz, "create:brass_casing")

        # Counter-tilted inner copper ring

        ix = int(round(cx + math.cos(rad) * 7.5))

        iz = int(round(cz + math.sin(rad) * 7.5))

        iy = int(round(19 - math.cos(rad) * 3.5))

        set_b(b, ix, iy, iz, "minecraft:cut_copper")

    # Central suspended glowing solar core (Y=17..21)

    for ox in range(-2, 3):

        for oy in range(-2, 3):

            for oz in range(-2, 3):

                if ox*ox + oy*oy + oz*oz <= 5:

                    set_b(b, cx + ox, 19 + oy, cz + oz, "minecraft:glowstone" if abs(ox)+abs(oy)+abs(oz) <= 2 else "minecraft:yellow_stained_glass")

    for px, pz, face in ((cx, cz - 18, "south"), (cx, cz + 18, "north")):

        set_b(b, px, 2, pz, ("lootr:lootr_chest", {"facing": face}))

        lt[(px, 2, pz)] = "ctccore:chests/sun_observatory"

    return S, b, lt



# =====================================================================

# 3A. VENUSIAN TEMPLE (47x28x47) — Sulfur-Basalt Ziggurat & Acid Chimneys

# =====================================================================

def build_venusian_temple():

    S = (47, 28, 47)

    cx, cz = 23, 23

    b, lt = {}, {}

    for x in range(47):

        for z in range(47):

            dx, dz = x - cx, z - cz

            cheb = max(abs(dx), abs(dz))

            if cheb <= 22:

                set_b(b, x, 0, z, "minecraft:basalt")

                if cheb >= 20:

                    h = 5 if (x + z) % 2 == 0 else 4

                    for y in range(1, h):

                        set_b(b, x, y, z, "minecraft:polished_blackstone_bricks")

                elif 14 <= cheb <= 15 and abs(dx) > 3 and abs(dz) > 3:

                    # Glowing sulfuric acid moat channels

                    set_b(b, x, 0, z, "minecraft:shroomlight" if (x + z) % 3 == 0 else "minecraft:magma_block")

                    set_b(b, x, 1, z, "minecraft:lime_stained_glass")

                else:

                    lvl = 3 if cheb <= 6 else (2 if cheb <= 12 else 1)

                    for y in range(1, lvl + 1):

                        mat = "minecraft:end_stone_bricks" if (y == lvl and (x + z) % 3 == 0) else "minecraft:polished_basalt"

                        set_b(b, x, y, z, mat)

    # 4 Towering Corner Sulfur-Fume Chimneys (Y=2..25)

    for sx_d, sz_d in ((-1,-1),(-1,1),(1,-1),(1,1)):

        px, pz = cx + sx_d * 18, cz + sz_d * 18

        for y in range(2, 24):

            rad = 2 if y < 14 else 1

            for ox in range(-rad, rad + 1):

                for oz in range(-rad, rad + 1):

                    if max(abs(ox), abs(oz)) == rad:

                        set_b(b, px + ox, y, pz + oz, "minecraft:polished_blackstone_bricks" if y % 3 else "minecraft:basalt")

                    elif ox == 0 and oz == 0 and y >= 18:

                        set_b(b, px, y, pz, "minecraft:lime_stained_glass")

        set_b(b, px, 24, pz, "minecraft:yellow_stained_glass")

        set_b(b, px, 25, pz, "minecraft:lime_stained_glass")

    # 4 Sweeping Jagged Blackstone Ribs over central altar

    for dx_d, dz_d in ((1,0),(-1,0),(0,1),(0,-1)):

        for s in range(15):

            px = cx + dx_d * (16 - s)

            pz = cz + dz_d * (16 - s)

            py = 3 + int(math.sin((s / 14.0) * math.pi * 0.72) * 16)

            for w in (-1, 0, 1):

                wx = px + (0 if dx_d else w)

                wz = pz + (w if dx_d else 0)

                set_b(b, wx, py, wz, "minecraft:blackstone" if w else "minecraft:lime_stained_glass")

                set_b(b, wx, py - 1, wz, "minecraft:polished_blackstone_bricks")

    for px, pz, face in ((cx - 17, cz, "east"), (cx + 17, cz, "west")):

        set_b(b, px, 2, pz, ("lootr:lootr_chest", {"facing": face}))

        lt[(px, 2, pz)] = "ctccore:chests/venusian_temple"

    return S, b, lt



# =====================================================================

# 3B. VENUSIAN TEMPLE — VOLCANIC CALDERA VARIANT (47x26x47)

# =====================================================================

def build_venusian_temple_caldera():

    S = (47, 26, 47)

    cx, cz = 23, 23

    b, lt = {}, {}

    for x in range(47):

        for z in range(47):

            dx, dz = x - cx, z - cz

            r = math.hypot(dx, dz)

            if r <= 22.5:

                if r >= 16.5:

                    # Raised jagged basalt caldera rim

                    h = int(4 + (r - 16.5) * 1.1 + ((x * 5 + z * 3) % 3))

                    for y in range(h):

                        set_b(b, x, y, z, "minecraft:basalt" if y < h - 1 else "minecraft:blackstone")

                elif r <= 8.5 or abs(dx) <= 2 or abs(dz) <= 2:

                    # Central sacrificial island & 4 obsidian causeways

                    for y in range(4):

                        set_b(b, x, y, z, "minecraft:polished_blackstone_bricks" if y == 3 else "minecraft:basalt")

                    if r <= 3.5:

                        set_b(b, x, 4, z, "minecraft:lime_stained_glass")

                else:

                    # Sunken glowing acid/lava caldera floor

                    set_b(b, x, 0, z, "minecraft:magma_block" if (x + z) % 2 == 0 else "minecraft:shroomlight")

                    set_b(b, x, 1, z, "minecraft:lime_stained_glass" if (x * z) % 3 == 0 else "minecraft:orange_stained_glass")

    # 6 Jagged Volcanic Spire Obelisks ringing the caldera

    for k in range(6):

        ang = k * math.pi / 3.0 + 0.3

        px, pz = int(round(cx + math.cos(ang) * 18.0)), int(round(cz + math.sin(ang) * 18.0))

        for y in range(6, 24):

            rad = 2 if y < 14 else (1 if y < 20 else 0)

            for ox in range(-rad, rad + 1):

                for oz in range(-rad, rad + 1):

                    if abs(ox) + abs(oz) <= rad:

                        set_b(b, px + ox, y, pz + oz, "minecraft:obsidian" if y > 18 else "minecraft:blackstone")

            if y in (12, 18, 22):

                set_b(b, px, y, pz, "minecraft:lime_stained_glass")

    for px, pz, face in ((cx, cz - 14, "south"), (cx, cz + 14, "north")):

        set_b(b, px, 4, pz, ("lootr:lootr_chest", {"facing": face}))

        lt[(px, 4, pz)] = "ctccore:chests/venusian_temple"

    return S, b, lt



# =====================================================================

# 4A. LUNAR RESEARCH OUTPOST (47x24x47) — Geodesic Biodome & Solar Wings

# =====================================================================

def build_lunar_research_outpost():

    S = (47, 24, 47)

    cx, cz = 23, 23

    b, lt = {}, {}

    # Reinforced lunar landing apron + central biodome foundation

    for x in range(47):

        for z in range(47):

            dx, dz = x - cx, z - cz

            r = math.hypot(dx, dz)

            if r <= 21.5:

                set_b(b, x, 0, z, "minecraft:deepslate_tiles")

                if r <= 14.5:

                    set_b(b, x, 1, z, "minecraft:smooth_stone" if (x + z) % 2 == 0 else "minecraft:polished_andesite")

                    if abs(r - 14.0) < 0.9:

                        set_b(b, x, 2, z, "create:andesite_casing")

                else:

                    set_b(b, x, 1, z, "minecraft:polished_tuff")

    # Giant Geodesic Light-Blue Glass Biodome (radius 13.5, Y=2..16) with 4 open entry airlocks

    for x in range(cx - 14, cx + 15):

        for z in range(cz - 14, cz + 15):

            for y in range(2, 17):

                dx, dy, dz = x - cx, y - 2, z - cz

                d = math.hypot(dx, dy, dz)

                if 12.7 <= d <= 13.8:

                    # Leave 4 tall airlock entrances open!

                    if (abs(dx) <= 2 or abs(dz) <= 2) and y <= 6:

                        continue

                    is_rib = (abs(dx) <= 1 or abs(dz) <= 1 or abs(abs(dx) - abs(dz)) <= 1 or y in (2, 8, 13))

                    set_b(b, x, y, z, "create:andesite_casing" if is_rib else "minecraft:light_blue_stained_glass")

    # 2 Solar Panel Wings extending East & West

    for sx_d in (-1, 1):

        for k in range(15, 22):

            px = cx + sx_d * k

            for oz in range(-5, 6):

                if oz == 0:

                    set_b(b, px, 4, cz, "minecraft:iron_block")

                else:

                    set_b(b, px, 4, cz + oz, "minecraft:blue_stained_glass" if (k + oz) % 2 == 0 else "minecraft:polished_deepslate")

    # 2 Tall Comms Towers at North & South

    for sz_d in (-1, 1):

        pz = cz + sz_d * 18

        for y in range(2, 22):

            set_b(b, cx, y, pz, "minecraft:iron_bars" if y > 10 else "create:andesite_casing")

        set_b(b, cx, 22, pz, "minecraft:sea_lantern")

        for ox in (-2, -1, 1, 2):

            set_b(b, cx + ox, 18, pz, "minecraft:iron_bars")

    # Central glowing gravity core pedestal

    for ox in (-1, 0, 1):

        for oz in (-1, 0, 1):

            set_b(b, cx + ox, 2, cz + oz, "minecraft:sea_lantern" if (ox == 0 and oz == 0) else "create:andesite_casing")

    for px, pz, face in ((cx - 11, cz - 11, "south"), (cx + 11, cz + 11, "north")):

        set_b(b, px, 2, pz, ("lootr:lootr_chest", {"facing": face}))

        lt[(px, 2, pz)] = "ctccore:chests/lunar_research_outpost"

    return S, b, lt



# =====================================================================

# 4B. LUNAR RESEARCH OUTPOST — CRATER ARRAY VARIANT (47x24x47)

# =====================================================================

def build_lunar_research_outpost_crater():

    S = (47, 24, 47)

    cx, cz = 23, 23

    b, lt = {}, {}

    # Impact crater bowl with fortified rim + illuminated cyan landing pad cross

    for x in range(47):

        for z in range(47):

            dx, dz = x - cx, z - cz

            r = math.hypot(dx, dz)

            if r <= 22.5:

                if r >= 16.5:

                    h = int(3 + (r - 16.5) * 0.9)

                    for y in range(h):

                        set_b(b, x, y, z, "minecraft:tuff_bricks" if y < h - 1 else "minecraft:polished_andesite")

                else:

                    set_b(b, x, 0, z, "minecraft:deepslate_tiles")

                    if (abs(dx) <= 1 or abs(dz) <= 1) and r <= 12.0:

                        set_b(b, x, 1, z, "minecraft:light_blue_stained_glass")

                        if (abs(dx) + abs(dz)) % 3 == 0:

                            set_b(b, x, 0, z, "minecraft:sea_lantern")

                    else:

                        set_b(b, x, 1, z, "minecraft:polished_tuff" if (x + z) % 2 == 0 else "minecraft:smooth_stone")

    # 3 Massive Parabolic Radar Dishes on tripod pylons around crater rim

    for k in range(3):

        ang = k * (math.tau / 3.0) + 0.4

        px, pz = int(round(cx + math.cos(ang) * 16.0)), int(round(cz + math.sin(ang) * 16.0))

        for y in range(4, 14):

            set_b(b, px, y, pz, "create:andesite_casing")

            if y < 9:

                set_b(b, px + 1, y, pz, "minecraft:iron_bars")

                set_b(b, px - 1, y, pz, "minecraft:iron_bars")

        # Concave parabolic dish (radius 4)

        for ox in range(-4, 5):

            for oz in range(-4, 5):

                d = math.hypot(ox, oz)

                if d <= 4.2:

                    dy = int(d * d * 0.18)

                    set_b(b, px + ox, 14 + dy, pz + oz, "minecraft:smooth_quartz" if d > 1.5 else "minecraft:sea_lantern")

        set_b(b, px, 17, pz, "minecraft:iron_bars")

        set_b(b, px, 18, pz, "minecraft:sea_lantern")

    # Recessed armored command bunker on south rim

    for ox in range(-4, 5):

        for oz in range(-2, 3):

            for y in range(2, 7):

                if abs(ox) == 4 or abs(oz) == 2 or y == 6:

                    mat = "minecraft:light_blue_stained_glass" if (oz == -2 and 3 <= y <= 4 and abs(ox) <= 2) else "create:andesite_casing"

                    set_b(b, cx + ox, y, cz + 14 + oz, mat)

    for px, pz, face in ((cx - 2, cz + 14, "north"), (cx + 2, cz + 14, "north")):

        set_b(b, px, 2, pz, ("lootr:lootr_chest", {"facing": face}))

        lt[(px, 2, pz)] = "ctccore:chests/lunar_research_outpost"

    return S, b, lt



# =====================================================================

# 5A. MARS CRASHED ROCKET (47x24x41) — Massive 38-Block Wreckage in Trench

# =====================================================================

def build_mars_crashed_rocket():

    S = (47, 24, 41)

    cx, cz = 23, 20

    b, lt = {}, {}

    # Martian red-sandstone & terracotta impact trench

    for x in range(47):

        for z in range(41):

            dx, dz = x - cx, z - cz

            if (dx / 22.5) ** 2 + (dz / 19.0) ** 2 <= 1.0:

                edge_dist = math.hypot(dx / 22.5, dz / 19.0)

                h = 1 if edge_dist < 0.72 else int(1 + (edge_dist - 0.72) * 14)

                for y in range(h):

                    mat = "minecraft:red_sandstone" if (x + z + y) % 3 else "minecraft:terracotta"

                    set_b(b, x, y, z, mat)

    # 38-block-long Crashed Colony Rocket fuselage tilted along X (x=5..42, rising slightly to nose)

    for step in range(38):

        rx = 5 + step

        ry_c = 5 + int(step * 0.24)

        rad = 4.6 if step < 8 else (3.8 if step < 28 else max(1.2, 3.8 - (step - 28) * 0.3))

        for oy in range(-5, 6):

            for oz in range(-5, 6):

                d = math.hypot(oy, oz)

                if rad - 1.1 <= d <= rad:

                    # Cracked hull breach around step 16..22 exposing glowing orange reactor!

                    if 16 <= step <= 22 and oy > 1 and oz > 0:

                        continue

                    if step < 6:

                        mat = "minecraft:polished_blackstone"  # burnt thruster nozzle

                    elif step % 6 == 0:

                        mat = "create:copper_casing"

                    else:

                        mat = "minecraft:iron_block" if oy > 0 else "minecraft:oxidized_cut_copper"

                    set_b(b, rx, ry_c + oy, cz + oz, mat)

                elif d < rad - 1.1 and 15 <= step <= 23 and d <= 1.6:

                    # Exposed glowing orange reactor core inside hull breach

                    set_b(b, rx, ry_c + oy, cz + oz, "minecraft:shroomlight" if step % 2 == 0 else "minecraft:orange_stained_glass")

    # 3 Rocket Stabilizer Tail Fins at x=6..12

    for f_ang in (0.6, 2.5, 4.7):

        for s in range(6):

            for r_off in range(4, 9):

                fy = 6 + int(math.sin(f_ang) * r_off)

                fz = cz + int(math.cos(f_ang) * r_off)

                set_b(b, 6 + s, fy, fz, "minecraft:cut_copper" if r_off < 7 else "create:brass_casing")

    # Scattered burning wreckage cover chunks

    for wx, wz in ((14, 9), (30, 8), (16, 31), (32, 30)):

        for ox in (-1, 0, 1):

            for oz in (-1, 0, 1):

                set_b(b, wx + ox, 2, wz + oz, "minecraft:polished_deepslate")

        set_b(b, wx, 3, wz, "minecraft:magma_block")

    for px, pz, face in ((18, cz + 6, "south"), (30, cz - 6, "north")):

        set_b(b, px, 2, pz, ("lootr:lootr_chest", {"facing": face}))

        lt[(px, 2, pz)] = "ctccore:chests/mars_crashed_rocket"

    return S, b, lt



# =====================================================================

# 5B. MARS CRASHED ROCKET — CANYON LAUNCHPAD BUNKER VARIANT (47x26x47)

# =====================================================================

def build_mars_crashed_rocket_bunker():

    S = (47, 26, 47)

    cx, cz = 23, 23

    b, lt = {}, {}

    # Octagonal Martian Launchpad concrete deck + sunken blast-deflector trenches

    for x in range(47):

        for z in range(47):

            dx, dz = x - cx, z - cz

            oct_r = max(abs(dx), abs(dz), (abs(dx) + abs(dz)) * 0.707)

            if oct_r <= 22.0:

                set_b(b, x, 0, z, "minecraft:red_sandstone")

                if oct_r >= 19.5:

                    for y in range(1, 5):

                        set_b(b, x, y, z, "minecraft:terracotta" if y < 4 else "minecraft:cut_red_sandstone")

                elif (abs(dx) <= 2 or abs(dz) <= 2) and oct_r <= 16.0:

                    # Blast deflector trench with magma & orange glass grate

                    set_b(b, x, 0, z, "minecraft:magma_block" if (x + z) % 2 == 0 else "minecraft:blackstone")

                    set_b(b, x, 1, z, "minecraft:iron_bars" if (x + z) % 2 == 0 else "minecraft:orange_stained_glass")

                else:

                    set_b(b, x, 1, z, "minecraft:polished_deepslate" if (x + z) % 2 == 0 else "minecraft:deepslate_bricks")

    # Towering Broken Red-Iron Launch Gantry Tower on North side (Y=2..24)

    for y in range(2, 24):

        for ox in (-3, 3):

            for oz in (-3, 3):

                set_b(b, cx + ox, y, cz - 12 + oz, "create:copper_casing" if y % 4 == 0 else "minecraft:polished_blackstone_bricks")

        if y % 4 == 0:

            for k in range(-3, 4):

                set_b(b, cx + k, y, cz - 15, "minecraft:iron_bars")

                set_b(b, cx + k, y, cz - 9, "minecraft:iron_bars")

    # Umbilical Fuel Swing-Arm reaching over launchpad at Y=16

    for kz in range(-9, 3):

        set_b(b, cx - 1, 16, cz + kz, "create:brass_casing")

        set_b(b, cx, 16, cz + kz, "minecraft:cut_copper")

        set_b(b, cx + 1, 16, cz + kz, "create:brass_casing")

    # 4 Corner Floodlight Pylons

    for sx_d, sz_d in ((-1,-1),(-1,1),(1,-1),(1,1)):

        px, pz = cx + sx_d * 16, cz + sz_d * 16

        for y in range(2, 15):

            set_b(b, px, y, pz, "minecraft:polished_deepslate")

        set_b(b, px, 15, pz, "minecraft:shroomlight")

        set_b(b, px, 16, pz, "minecraft:orange_stained_glass")

    # Armored Fuel Bunker on South side with 2 Lootr chests

    for ox in range(-5, 6):

        for oz in range(-3, 4):

            for y in range(2, 7):

                if abs(ox) == 5 or abs(oz) == 3 or y == 6:

                    if oz == -3 and abs(ox) <= 1 and y <= 4:

                        continue

                    set_b(b, cx + ox, y, cz + 14 + oz, "create:copper_casing" if y == 6 else "minecraft:cut_red_sandstone")

    for px, pz, face in ((cx - 3, cz + 14, "north"), (cx + 3, cz + 14, "north")):

        set_b(b, px, 2, pz, ("lootr:lootr_chest", {"facing": face}))

        lt[(px, 2, pz)] = "ctccore:chests/mars_crashed_rocket"

    return S, b, lt



P = {

    ".": (0, 0, 0, 0),

    # Create Brass

    "B0": (66, 40, 18, 255),    # dark outline

    "B1": (122, 78, 30, 255),   # shadow

    "B2": (178, 126, 46, 255),  # mid

    "B3": (224, 178, 76, 255),  # highlight

    "B4": (252, 230, 138, 255), # glint

    # Create Copper

    "C0": (68, 30, 20, 255),

    "C1": (128, 58, 34, 255),

    "C2": (184, 96, 56, 255),

    "C3": (224, 138, 88, 255),

    "C4": (246, 188, 136, 255),

    # Create Andesite / Industrial Iron

    "I0": (26, 28, 34, 255),

    "I1": (54, 58, 66, 255),

    "I2": (88, 94, 104, 255),

    "I3": (132, 140, 152, 255),

    "I4": (184, 192, 204, 255),

    # Create Oak / Spruce Planks

    "W0": (54, 34, 18, 255),

    "W1": (94, 62, 34, 255),

    "W2": (132, 92, 52, 255),

    "W3": (166, 122, 74, 255),

    # Dark Obsidian / Void Slate

    "O0": (18, 12, 28, 255),

    "O1": (40, 28, 62, 255),

    "O2": (68, 48, 102, 255),

    "O3": (104, 74, 148, 255),

    # Cyan / Rift Energy (Diamond/Beacon palette)

    "T0": (18, 72, 88, 255),

    "T1": (36, 142, 166, 255),

    "T2": (78, 212, 224, 255),

    "T3": (166, 248, 252, 255),

    "T4": (240, 255, 255, 255),

    # Uranium / Acid Lime

    "G0": (22, 68, 18, 255),

    "G1": (54, 142, 34, 255),

    "G2": (118, 216, 48, 255),

    "G3": (188, 248, 104, 255),

    "G4": (238, 255, 194, 255),

    # Amethyst / Void Purple

    "V0": (56, 22, 96, 255),

    "V1": (116, 48, 182, 255),

    "V2": (176, 98, 236, 255),

    "V3": (226, 174, 255, 255),

    # Mars Red / Ember Orange

    "R0": (86, 26, 18, 255),

    "R1": (154, 52, 28, 255),

    "R2": (214, 96, 42, 255),

    "R3": (246, 162, 68, 255),

    "R4": (255, 226, 134, 255),

    # Sapphire / Sky Blue

    "S0": (24, 48, 112, 255),

    "S1": (48, 96, 198, 255),

    "S2": (98, 166, 246, 255),

    "S3": (186, 226, 255, 255),

    # White / Screen dark

    "K0": (14, 28, 32, 255),

    "K1": (24, 54, 58, 255),

    "Y2": (242, 198, 44, 255),

}



def sprite_from_grid(rows, pal=None):

    """Converts a 16x16 space-separated token grid into a crisp 16x16 RGBA image."""

    lut = P if pal is None else {**P, **pal}

    assert len(rows) == 16, f"Expected 16 rows, got {len(rows)}"

    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))

    for y, row in enumerate(rows):

        tokens = row.split()

        assert len(tokens) == 16, f"Row {y} has {len(tokens)} tokens, expected 16: {row}"

        for x, tok in enumerate(tokens):

            im.putpixel((x, y), lut[tok])

    return im



# =====================================================================

# 1. 8 HAND-CRAFTED 16×16 MINECRAFT/CREATE ITEM SPRITES

# =====================================================================



# 1) Seismic Scanner — Create brass & andesite handheld seismograph w/ copper antenna

TEX_SEISMIC_SCANNER = sprite_from_grid([

    ".  .  .  .  .  .  .  .  .  .  .  T3 T2 .  .  .",

    ".  .  .  .  .  .  .  .  .  .  .  C0 C2 .  .  .",

    ".  .  .  .  .  .  .  .  .  .  .  C0 C3 .  .  .",

    ".  .  .  .  B0 B0 B0 .  .  .  .  C0 C2 .  .  .",

    ".  .  B0 B0 B3 B4 B2 B0 B0 B0 B0 B0 B0 .  .  .",

    ".  .  B0 B4 B3 B3 B2 B2 B2 B2 B2 B1 B0 .  .  .",

    ".  .  I0 I2 I0 K0 K0 K0 K0 K0 K0 I0 I1 .  .  .",

    ".  .  I0 I3 I0 K0 K1 K1 T2 K1 K0 I0 I1 .  .  .",

    ".  .  I0 I2 I0 K0 K1 T2 T3 K1 T2 I0 I1 .  .  .",

    ".  .  I0 I3 I0 K0 T2 K1 K1 T2 K0 I0 I1 .  .  .",

    ".  .  I0 I2 I0 K0 K0 K0 K0 K0 K0 I0 I1 .  .  .",

    ".  .  I0 I3 I2 I2 I2 I2 I2 I2 I2 I1 I0 .  .  .",

    ".  .  I0 I2 R2 I2 Y2 I2 G2 I2 B3 B1 I0 .  .  .",

    ".  .  B0 B3 B2 B2 B2 B2 B2 B2 B2 B1 B0 .  .  .",

    ".  .  .  B0 B0 B0 B0 B0 B0 B0 B0 B0 .  .  .  .",

    ".  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .",

])



# 2) Mastery Shard Cache — Minecraft-style ornate open gilded crystal pouch/chest

TEX_MASTERY_SHARD_CACHE = sprite_from_grid([

    ".  .  .  .  .  .  .  V0 .  .  .  .  .  .  .  .",

    ".  .  .  .  .  .  V0 V3 V0 .  .  .  .  .  .  .",

    ".  .  .  .  B0 .  V0 V2 V1 .  T0 .  .  .  .  .",

    ".  .  .  B0 B4 B0 V0 V3 V1 T0 T3 T0 .  .  .  .",

    ".  .  .  B0 B3 B2 V0 V2 V1 T0 T2 T1 .  .  .  .",

    ".  B0 B0 B0 B0 B0 B0 B0 B0 B0 B0 B0 B0 B0 .  .",

    ".  B0 B4 B3 B3 B3 B3 B3 B3 B3 B3 B3 B2 B0 .  .",

    ".  B0 B3 O0 O2 O2 B0 B4 B3 B0 O2 O1 B2 B0 .  .",

    ".  B0 B3 O0 O1 O2 B0 V3 V2 B0 O1 O1 B2 B0 .  .",

    ".  B0 B2 O0 O2 O1 B0 B3 B2 B0 O2 O1 B1 B0 .  .",

    ".  B0 B2 O0 O1 O1 O1 B0 B0 O1 O1 O0 B1 B0 .  .",

    ".  B0 B2 O0 O2 O2 O1 O2 O1 O2 O1 O0 B1 B0 .  .",

    ".  B0 B3 B2 B2 B2 B2 B2 B2 B2 B2 B2 B1 B0 .  .",

    ".  .  B0 B0 B0 B0 B0 B0 B0 B0 B0 B0 B0 .  .  .",

    ".  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .",

    ".  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .",

])



# 3) Resonant Core — Minecraft Heart-of-the-Sea / Nether Star meets Create Brass Gyro

TEX_RESONANT_CORE = sprite_from_grid([

    ".  .  .  .  .  .  B0 B0 B0 B0 .  .  .  .  .  .",

    ".  .  .  .  .  B0 B3 B4 B2 B1 B0 .  .  .  .  .",

    ".  .  .  I0 I0 I0 B0 B2 B1 B0 I0 I0 I0 .  .  .",

    ".  .  I0 I3 I2 V0 V1 V2 V2 V1 V0 I2 I1 I0 .  .",

    ".  .  I0 I2 V0 V2 T1 T2 T2 T1 V2 V0 I1 I0 .  .",

    ".  B0 I0 V0 V2 T2 T3 T4 T3 T2 T1 V1 V0 I0 B0 .",

    "B0 B3 B0 V1 T1 T3 T4 T4 T4 T3 T2 T1 V1 B0 B2 B0",

    "B0 B4 B2 V2 T2 T4 T4 T4 T4 T3 T2 T1 V2 B2 B1 B0",

    "B0 B3 B1 V2 T2 T3 T4 T4 T3 T3 T2 T1 V1 B1 B1 B0",

    "B0 B2 B0 V1 T1 T2 T3 T3 T3 T2 T1 T0 V0 B0 B1 B0",

    ".  B0 I0 V0 V1 T1 T2 T2 T2 T1 T0 V0 I0 I0 B0 .",

    ".  .  I0 I2 V0 V1 V2 T1 T1 V1 V0 I1 I1 I0 .  .",

    ".  .  I0 I2 I1 V0 V0 V1 V1 V0 V0 I1 I0 I0 .  .",

    ".  .  .  I0 I0 I0 B0 B3 B2 B0 I0 I0 I0 .  .  .",

    ".  .  .  .  .  B0 B3 B2 B1 B1 B0 .  .  .  .  .",

    ".  .  .  .  .  .  B0 B0 B0 B0 .  .  .  .  .  .",

])



# 4) Irradiated Core — Create-style Uranium Fuel Cell (like Electron Tube / Blaze Cake feel)

TEX_IRRADIATED_CORE = sprite_from_grid([

    ".  .  .  .  B0 B0 B0 B0 B0 B0 B0 B0 .  .  .  .",

    ".  .  .  B0 B4 B3 B3 B2 B2 B2 B1 B1 B0 .  .  .",

    ".  .  .  I0 Y2 Y2 I1 Y2 Y2 I1 Y2 Y2 I0 .  .  .",

    ".  .  .  I0 I2 G0 G1 G2 G3 G2 G1 I2 I0 .  .  .",

    ".  .  .  I0 I3 G0 G2 G3 G4 G3 G1 I1 I0 .  .  .",

    ".  .  .  I0 I2 G0 G3 G2 G4 G2 G1 I1 I0 .  .  .",

    ".  .  B0 B0 B0 B0 G2 G3 G4 G2 B0 B0 B0 B0 .  .",

    ".  .  B0 B4 B3 B2 G1 G3 G3 G1 B2 B2 B1 B0 .  .",

    ".  .  B0 B3 B2 B1 G1 G2 G3 G1 B2 B1 B1 B0 .  .",

    ".  .  B0 B0 B0 B0 G2 G3 G4 G2 B0 B0 B0 B0 .  .",

    ".  .  .  I0 I3 G0 G2 G3 G4 G2 G1 I1 I0 .  .  .",

    ".  .  .  I0 I2 G0 G2 G4 G3 G2 G1 I1 I0 .  .  .",

    ".  .  .  I0 I2 G0 G1 G2 G3 G2 G1 I1 I0 .  .  .",

    ".  .  .  I0 Y2 Y2 I1 Y2 Y2 I1 Y2 Y2 I0 .  .  .",

    ".  .  .  B0 B3 B2 B2 B2 B1 B1 B1 B0 B0 .  .  .",

    ".  .  .  .  B0 B0 B0 B0 B0 B0 B0 B0 .  .  .  .",

])



# 5) Nav Data Mars — Minecraft Blueprint / Data Disk with Mars emblem

TEX_NAV_DATA_MARS = sprite_from_grid([

    ".  .  I0 I0 I0 I0 I0 I0 I0 I0 I0 I0 .  .  .  .",

    ".  I0 B3 B3 B2 B2 B2 B2 B2 B2 B1 I0 I0 .  .  .",

    ".  I0 B3 I2 I2 I2 I2 I2 I2 I2 I1 B1 I0 I0 .  .",

    ".  I0 B2 I2 K0 K0 K0 K0 K0 K0 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 K0 K0 R0 R3 R2 K0 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 K0 R0 R3 R2 R2 R1 K0 I1 B1 I0 .  .",

    ".  I0 B2 I2 K0 R0 R2 R2 R1 R1 K0 I1 B1 I0 .  .",

    ".  I0 B2 I2 K0 K0 R1 R1 R0 K0 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 K0 K0 K0 K0 K0 K0 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 I1 I1 I1 I1 I1 I1 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 R2 R3 I0 R2 R3 I0 I2 I1 B1 I0 .  .",

    ".  I0 B1 I1 I1 I1 I1 I1 I1 I1 I1 I1 B1 I0 .  .",

    ".  I0 B1 I0 B3 I0 B3 I0 B3 I0 B3 I0 B1 I0 .  .",

    ".  I0 B1 I0 B2 I0 B2 I0 B2 I0 B2 I0 B1 I0 .  .",

    ".  .  I0 I0 I0 I0 I0 I0 I0 I0 I0 I0 I0 .  .  .",

    ".  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .",

])



# 6) Nav Data Inner (Venus + Mercury) — Matching cartridge w/ gold + silver twin planets

TEX_NAV_DATA_INNER = sprite_from_grid([

    ".  .  I0 I0 I0 I0 I0 I0 I0 I0 I0 I0 .  .  .  .",

    ".  I0 B3 B3 B2 B2 B2 B2 B2 B2 B1 I0 I0 .  .  .",

    ".  I0 B3 I2 I2 I2 I2 I2 I2 I2 I1 B1 I0 I0 .  .",

    ".  I0 B2 I2 K0 K0 K0 K0 K0 K0 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 K0 B3 B4 K0 K0 K0 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 K0 B3 B2 K0 I4 I3 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 K0 B2 B1 K0 I3 I2 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 K0 K0 K0 K0 K0 K0 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 K0 T2 K0 T2 K0 T2 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 I1 I1 I1 I1 I1 I1 I1 I1 B1 I0 .  .",

    ".  I0 B2 I2 Y2 B3 I0 T2 T3 I0 I2 I1 B1 I0 .  .",

    ".  I0 B1 I1 I1 I1 I1 I1 I1 I1 I1 I1 B1 I0 .  .",

    ".  I0 B1 I0 B3 I0 B3 I0 B3 I0 B3 I0 B1 I0 .  .",

    ".  I0 B1 I0 B2 I0 B2 I0 B2 I0 B2 I0 B1 I0 .  .",

    ".  .  I0 I0 I0 I0 I0 I0 I0 I0 I0 I0 I0 .  .  .",

    ".  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .",

])



# 7) Sky Beacon Part — Create Electron Tube / Brass Beacon Emitter feel

TEX_SKY_BEACON_PART = sprite_from_grid([

    ".  .  .  .  .  .  .  B0 B0 .  .  .  .  .  .  .",

    ".  .  .  .  .  .  S0 S3 S2 S0 .  .  .  .  .  .",

    ".  .  .  .  .  S0 S3 T4 S2 S1 S0 .  .  .  .  .",

    ".  .  .  .  .  S0 S2 S3 S2 S1 S0 .  .  .  .  .",

    ".  .  .  .  B0 S0 S1 S2 S1 S0 B0 .  .  .  .  .",

    ".  .  .  .  B0 B3 S0 S1 S0 B2 B0 .  .  .  .  .",

    ".  .  .  .  B0 B4 B3 B2 B2 B1 B0 .  .  .  .  .",

    ".  .  .  .  .  C0 C3 C2 C2 C1 C0 .  .  .  .  .",

    ".  .  .  .  .  C0 C2 C3 C2 C1 C0 .  .  .  .  .",

    ".  .  .  .  .  C0 C3 C2 C1 C1 C0 .  .  .  .  .",

    ".  .  .  .  B0 B4 B3 B2 B2 B1 B0 .  .  .  .  .",

    ".  .  .  I0 I3 I2 I2 I2 I2 I1 I1 I0 .  .  .  .",

    ".  .  I0 I4 I3 I2 I2 I2 I2 I2 I1 I1 I0 .  .  .",

    ".  .  I0 I2 I2 I1 I1 I1 I1 I1 I1 I0 I0 .  .  .",

    ".  .  .  I0 I0 I0 I0 I0 I0 I0 I0 I0 .  .  .  .",

    ".  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .",

])



# 8) Relic Chip Frame — Crisp 16x16 Gold Minecraft Relic Border (transparent center)

TEX_RELIC_CHIP_FRAME = sprite_from_grid([

    "B0 B0 B0 .  .  .  .  .  .  .  .  .  .  B0 B0 B0",

    "B0 T3 B4 B0 B0 B0 B0 B0 B0 B0 B0 B0 B0 B4 T3 B0",

    "B0 B4 B3 B3 B2 B2 B2 B4 B3 B2 B2 B2 B2 B3 B2 B0",

    ".  B0 B3 B0 .  .  .  .  .  .  .  .  B0 B2 B0 . ",

    ".  B0 B2 .  .  .  .  .  .  .  .  .  .  B2 B0 . ",

    ".  B0 B2 .  .  .  .  .  .  .  .  .  .  B1 B0 . ",

    ".  B0 B2 .  .  .  .  .  .  .  .  .  .  B1 B0 . ",

    ".  B0 B4 .  .  .  .  .  .  .  .  .  .  B3 B0 . ",

    ".  B0 B3 .  .  .  .  .  .  .  .  .  .  B2 B0 . ",

    ".  B0 B2 .  .  .  .  .  .  .  .  .  .  B1 B0 . ",

    ".  B0 B2 .  .  .  .  .  .  .  .  .  .  B1 B0 . ",

    ".  B0 B2 .  .  .  .  .  .  .  .  .  .  B1 B0 . ",

    ".  B0 B2 B0 .  .  .  .  .  .  .  .  B0 B1 B0 . ",

    "B0 B3 B2 B2 B2 B2 B2 B3 B2 B2 B2 B1 B1 B2 B1 B0",

    "B0 T3 B3 B0 B0 B0 B0 B0 B0 B0 B0 B0 B0 B2 T3 B0",

    "B0 B0 B0 .  .  .  .  .  .  .  .  .  .  B0 B0 B0",

])



# =====================================================================

# 2. 8 AUTHENTIC VANILLA-STYLE 16×16 SPAWN EGGS (Classic MC Egg Silhouette!)

# =====================================================================

EGG_TEMPLATE = [

    ".  .  .  .  .  .  E0 E0 E0 E0 .  .  .  .  .  .",

    ".  .  .  .  .  E0 E3 E3 E2 E1 E0 .  .  .  .  .",

    ".  .  .  .  E0 E3 E4 E3 E2 E2 E1 E0 .  .  .  .",

    ".  .  .  E0 E3 E4 S2 E2 E2 S1 E1 E1 E0 .  .  .",

    ".  .  .  E0 E3 E3 S2 E2 E2 E2 E1 E1 E0 .  .  .",

    ".  .  E0 E3 E3 E2 E2 E2 S2 S1 E2 E1 E1 E0 .  .",

    ".  .  E0 E2 S2 S1 E2 E2 E2 E2 E1 S1 E1 E0 .  .",

    ".  .  E0 E2 E2 E2 E2 C1 C2 E2 E2 E1 E1 E0 .  .",

    ".  .  E0 E2 E2 S2 E2 C2 C3 E1 E2 E1 E1 E0 .  .",

    ".  .  E0 E2 E1 E2 E2 E1 E1 S2 E1 E1 E0 E0 .  .",

    ".  .  E0 E1 E1 E1 S1 E1 E1 S1 E1 E1 E0 E0 .  .",

    ".  .  .  E0 E1 S2 E1 E1 E1 E1 E0 E0 E0 .  .  .",

    ".  .  .  E0 E1 E1 E1 E1 E0 E0 E0 E0 E0 .  .  .",

    ".  .  .  .  E0 E1 E0 E0 E0 E0 E0 E0 .  .  .  .",

    ".  .  .  .  .  E0 E0 E0 E0 E0 E0 .  .  .  .  .",

    ".  .  .  .  .  .  .  .  .  .  .  .  .  .  .  .",

]



def make_mc_egg(e_ramp, s_ramp, c_ramp):

    pal = {

        ".": (0,0,0,0),

        "E0": e_ramp[0], "E1": e_ramp[1], "E2": e_ramp[2], "E3": e_ramp[3], "E4": e_ramp[4],

        "S1": s_ramp[0], "S2": s_ramp[1],

        "C1": c_ramp[0], "C2": c_ramp[1], "C3": c_ramp[2],

    }

    return sprite_from_grid(EGG_TEMPLATE, pal)



EGGS = [

    # Siege Warden: oxidized copper shell + brass spots + glowing uranium center

    ("spawn_egg_siege_warden", make_mc_egg(

        [(26,44,40,255),(48,84,74,255),(72,126,108,255),(104,166,142,255),(146,204,178,255)],

        [(166,116,42,255),(224,174,72,255)],

        [(54,158,34,255),(126,232,56,255),(210,255,148,255)],

    )),

    # Drill Breaker: industrial iron + copper sparks + molten core

    ("spawn_egg_drill_breaker", make_mc_egg(

        [(24,26,32,255),(46,50,58,255),(74,80,92,255),(108,116,128,255),(148,156,168,255)],

        [(166,82,36,255),(228,136,56,255)],

        [(188,68,24,255),(246,138,44,255),(255,222,122,255)],

    )),

    # Rift Disruptor: deep void slate + cyan rift flecks + magenta core

    ("spawn_egg_rift_disruptor", make_mc_egg(

        [(20,14,34,255),(42,28,72,255),(68,46,112,255),(98,68,154,255),(136,104,194,255)],

        [(46,166,188,255),(104,234,246,255)],

        [(154,36,196,255),(224,84,248,255),(255,186,255,255)],

    )),

    # Lunar Sentinel: titanium steel + cobalt bands + ice-cyan core

    ("spawn_egg_lunar_sentinel", make_mc_egg(

        [(44,54,74,255),(84,100,128,255),(130,148,178,255),(174,192,218,255),(218,230,246,255)],

        [(46,84,166,255),(84,142,226,255)],

        [(56,148,224,255),(124,218,255,255),(224,252,255,255)],

    )),

    # Martian Warden: rusty terracotta + dark iron spots + ember core

    ("spawn_egg_martian_warden", make_mc_egg(

        [(62,24,18,255),(112,44,28,255),(164,72,42,255),(202,106,64,255),(232,148,104,255)],

        [(68,64,72,255),(114,110,120,255)],

        [(196,74,26,255),(248,148,48,255),(255,228,136,255)],

    )),

    # Venusian Oracle: sulfur olive + basalt spots + toxic lime core

    ("spawn_egg_venusian_oracle", make_mc_egg(

        [(46,44,20,255),(88,82,36,255),(134,124,54,255),(176,166,82,255),(214,206,124,255)],

        [(52,58,38,255),(84,96,56,255)],

        [(74,168,32,255),(146,238,62,255),(222,255,152,255)],

    )),

    # Solar Herald: alabaster quartz + gilded brass spots + blazing sun core

    ("spawn_egg_solar_herald", make_mc_egg(

        [(78,82,94,255),(136,142,154,255),(188,194,206,255),(226,230,238,255),(248,250,255,255)],

        [(176,122,38,255),(234,184,68,255)],

        [(214,124,24,255),(252,196,48,255),(255,246,168,255)],

    )),

    # Void Herald: obsidian purple + pale amethyst flecks + rift core

    ("spawn_egg_void_herald", make_mc_egg(

        [(18,12,30,255),(38,24,64,255),(64,40,104,255),(94,62,146,255),(132,96,188,255)],

        [(142,92,204,255),(202,156,248,255)],

        [(128,46,214,255),(192,108,255,255),(242,208,255,255)],

    )),

]



# =====================================================================

# 3. 7 AUTHENTIC CREATE / JAPPA 16×16 BLOCK TEXTURES (+ 3 GLOWMASKS)

# =====================================================================



TEX_ANOMALY_CORE_ACTIVE = sprite_from_grid([

    "B0 B3 B2 B0 I0 I2 I2 I1 I1 I2 I2 I0 B0 B3 B2 B0",

    "B3 B4 B2 B1 I1 I3 I2 I2 I2 I2 I3 I1 B2 B3 B2 B1",

    "B2 B2 B1 B0 I1 I1 I0 I0 I0 I0 I1 I1 B0 B1 B1 B0",

    "B0 B1 B0 T2 I0 I0 V0 V1 V1 V0 I0 I0 T2 B0 B1 B0",

    "I0 I2 I1 I0 V0 V1 T1 T2 T2 T1 V1 V0 I0 I1 I2 I0",

    "I2 I3 I1 V0 V1 T2 T3 T3 T3 T3 T2 V1 V0 I1 I3 I1",

    "I2 I2 I0 V1 T1 T3 T4 T4 T4 T4 T3 T1 V1 I0 I2 I1",

    "I1 I2 I0 V1 T2 T3 T4 T4 T4 T4 T3 T2 V1 I0 I2 I1",

    "I1 I2 I0 V1 T2 T3 T4 T4 T4 T4 T3 T2 V1 I0 I2 I1",

    "I2 I2 I0 V1 T1 T3 T4 T4 T4 T4 T3 T1 V1 I0 I2 I1",

    "I2 I3 I1 V0 V1 T2 T3 T3 T3 T3 T2 V1 V0 I1 I3 I1",

    "I0 I2 I1 I0 V0 V1 T1 T2 T2 T1 V1 V0 I0 I1 I2 I0",

    "B0 B2 B0 T2 I0 I0 V0 V1 V1 V0 I0 I0 T2 B0 B1 B0",

    "B2 B3 B1 B0 I1 I1 I0 I0 I0 I0 I1 I1 B0 B1 B1 B0",

    "B2 B2 B1 B1 I1 I2 I2 I1 I1 I2 I2 I1 B1 B2 B1 B0",

    "B0 B1 B1 B0 I0 I1 I1 I0 I0 I1 I1 I0 B0 B1 B0 B0",

])



TEX_ANOMALY_CORE_DEPLETED = sprite_from_grid([

    "B0 B2 B1 B0 I0 I2 I2 I1 I1 I2 I2 I0 B0 B2 B1 B0",

    "B2 B3 B1 B1 I1 I2 I2 I1 I1 I2 I2 I1 B1 B2 B1 B0",

    "B1 B1 B1 B0 I1 I1 I0 I0 I0 I0 I1 I1 B0 B1 B0 B0",

    "B0 B1 B0 I1 I0 I0 I0 I1 I1 I0 I0 I0 I1 B0 B0 B0",

    "I0 I2 I1 I0 I0 I1 I1 I2 I2 I1 I1 I0 I0 I1 I1 I0",

    "I2 I2 I1 I0 I1 I2 I2 I3 I3 I2 I2 I1 I0 I1 I2 I1",

    "I2 I2 I0 I1 I1 I2 I3 I3 I3 I3 I2 I1 I1 I0 I2 I1",

    "I1 I2 I0 I1 I2 I3 I3 I2 I2 I3 I3 I2 I1 I0 I1 I1",

    "I1 I2 I0 I1 I2 I3 I3 I2 I2 I3 I3 I2 I1 I0 I1 I1",

    "I2 I2 I0 I1 I1 I2 I3 I3 I3 I3 I2 I1 I1 I0 I2 I1",

    "I2 I2 I1 I0 I1 I2 I2 I3 I3 I2 I2 I1 I0 I1 I2 I1",

    "I0 I2 I1 I0 I0 I1 I1 I2 I2 I1 I1 I0 I0 I1 I1 I0",

    "B0 B1 B0 I1 I0 I0 I0 I1 I1 I0 I0 I0 I1 B0 B0 B0",

    "B1 B2 B1 B0 I1 I1 I0 I0 I0 I0 I1 I1 B0 B1 B0 B0",

    "B1 B1 B1 B0 I1 I2 I1 I1 I1 I1 I2 I1 B0 B1 B0 B0",

    "B0 B0 B0 B0 I0 I1 I1 I0 I0 I1 I1 I0 B0 B0 B0 B0",

])



TEX_SUPPLY_CRATE_SIDE = sprite_from_grid([

    "B0 B3 B3 B2 B2 B2 B2 B2 B2 B2 B2 B2 B2 B3 B2 B0",

    "B3 B4 B2 B1 B1 B1 B1 B1 B1 B1 B1 B1 B1 B2 B3 B1",

    "B3 B2 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 B2 B1",

    "B2 B1 W0 W3 W2 W2 W3 W2 W2 W2 W3 W2 W2 W0 B1 B0",

    "B2 B1 W0 W2 W2 W1 W2 W2 W2 W1 W2 W2 W1 W0 B1 B0",

    "B2 B1 W0 W1 W1 W1 B0 B0 B0 B0 W1 W1 W1 W0 B1 B0",

    "B2 B1 W0 W3 W2 W2 B0 B4 B3 B0 W3 W2 W2 W0 B1 B0",

    "B2 B1 W0 W2 W2 W2 B0 B3 I0 B0 W2 W2 W1 W0 B1 B0",

    "B2 B1 W0 W2 W1 W2 B0 B2 B4 B0 W2 W1 W2 W0 B1 B0",

    "B2 B1 W0 W1 W1 W1 B0 B2 B1 B0 W1 W1 W1 W0 B1 B0",

    "B2 B1 W0 W3 W2 W2 B0 B0 B0 B0 W3 W2 W2 W0 B1 B0",

    "B2 B1 W0 W2 W2 W1 W2 W3 W2 W2 W2 W1 W2 W0 B1 B0",

    "B2 B1 W0 W2 W1 W2 W2 W2 W1 W2 W2 W2 W1 W0 B1 B0",

    "B2 B1 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 B1 B0",

    "B2 B3 B2 B1 B1 B1 B1 B1 B1 B1 B1 B1 B1 B1 B2 B0",

    "B0 B1 B1 B0 B0 B0 B0 B0 B0 B0 B0 B0 B0 B1 B0 B0",

])



TEX_SUPPLY_CRATE_TOP = sprite_from_grid([

    "B0 B3 B3 B2 B2 B2 B2 B2 B2 B2 B2 B2 B2 B3 B2 B0",

    "B3 B4 B2 B1 B1 B1 B1 B1 B1 B1 B1 B1 B1 B2 B3 B1",

    "B3 B2 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 B2 B1",

    "B2 B1 W0 W3 W2 W2 W2 W2 W2 W2 W2 W2 W2 W0 B1 B0",

    "B2 B1 W0 W2 W2 W1 W2 W2 W2 W1 W2 W2 W1 W0 B1 B0",

    "B2 B1 W0 W2 W2 I0 I0 I0 I0 I0 I0 W2 W2 W0 B1 B0",

    "B2 B1 W0 W1 W1 I0 I3 R2 R2 I2 I0 W1 W1 W0 B1 B0",

    "B2 B1 W0 W3 W2 I0 R2 R3 R4 R2 I0 W3 W2 W0 B1 B0",

    "B2 B1 W0 W2 W2 I0 R2 R4 R3 R2 I0 W2 W1 W0 B1 B0",

    "B2 B1 W0 W2 W1 I0 I2 R2 R1 I1 I0 W2 W2 W0 B1 B0",

    "B2 B1 W0 W1 W1 I0 I0 I0 I0 I0 I0 W1 W1 W0 B1 B0",

    "B2 B1 W0 W3 W2 W2 W3 W2 W2 W2 W3 W2 W2 W0 B1 B0",

    "B2 B1 W0 W2 W2 W1 W2 W2 W1 W2 W2 W1 W2 W0 B1 B0",

    "B2 B1 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 W0 B1 B0",

    "B2 B3 B2 B1 B1 B1 B1 B1 B1 B1 B1 B1 B1 B1 B2 B0",

    "B0 B1 B1 B0 B0 B0 B0 B0 B0 B0 B0 B0 B0 B1 B0 B0",

])



TEX_IRRADIATION_SIDE = sprite_from_grid([

    "I0 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I1 I0",

    "I2 Y2 Y2 I0 I0 Y2 Y2 I0 I0 Y2 Y2 I0 I0 Y2 Y2 I1",

    "I2 I0 Y2 Y2 I0 I0 Y2 Y2 I0 I0 Y2 Y2 I0 I0 Y2 I1",

    "I0 I1 I1 I1 I0 I0 I0 I0 I0 I0 I0 I0 I1 I1 I1 I0",

    "I2 I3 I2 I1 I0 G0 G2 G3 G4 G2 G0 I0 I1 I2 I2 I1",

    "I2 I2 I2 I1 I0 G0 G2 G4 G3 G2 G0 I0 I1 I2 I2 I1",

    "I2 I2 I2 I1 I0 G0 G1 G3 G3 G1 G0 I0 I1 I2 I1 I1",

    "I1 I2 I2 I1 I0 I3 I3 I2 I2 I2 I1 I0 I1 I2 I1 I1",

    "I1 I2 I2 I1 I0 I1 I1 I1 I1 I1 I0 I0 I1 I2 I1 I1",

    "I2 I3 I2 I1 I0 G0 G2 G3 G4 G2 G0 I0 I1 I2 I2 I1",

    "I2 I2 I2 I1 I0 G0 G2 G4 G3 G2 G0 I0 I1 I2 I2 I1",

    "I2 I2 I2 I1 I0 G0 G1 G3 G3 G1 G0 I0 I1 I2 I1 I1",

    "I0 I1 I1 I1 I0 I0 I0 I0 I0 I0 I0 I0 I1 I1 I1 I0",

    "I2 Y2 Y2 I0 I0 Y2 Y2 I0 I0 Y2 Y2 I0 I0 Y2 Y2 I1",

    "I2 I0 Y2 Y2 I0 I0 Y2 Y2 I0 I0 Y2 Y2 I0 I0 Y2 I1",

    "I0 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I0 I0",

])



TEX_IRRADIATION_TOP = sprite_from_grid([

    "I0 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I1 I0",

    "I2 B3 B2 I1 I1 I2 I2 I2 I2 I2 I2 I1 I1 B3 B2 I1",

    "I2 B2 I1 I0 I0 B0 B0 B0 B0 B0 B0 I0 I0 I1 B1 I1",

    "I2 I1 I0 B0 B3 B3 B2 B2 B2 B2 B2 B1 B0 I0 I1 I1",

    "I2 I1 I0 B3 G0 G1 G2 G2 G2 G2 G1 G0 B1 I0 I1 I1",

    "I2 I2 B0 B3 G1 G2 G3 G3 G3 G3 G2 G1 B2 B0 I2 I1",

    "I2 I2 B0 B2 G2 G3 G4 G4 G4 G3 G3 G2 B2 B0 I2 I1",

    "I2 I2 B0 B2 G2 G3 G4 G4 G4 G3 G3 G2 B1 B0 I2 I1",

    "I2 I2 B0 B2 G2 G3 G4 G4 G3 G3 G2 G2 B1 B0 I2 I1",

    "I2 I2 B0 B2 G2 G3 G3 G3 G3 G2 G2 G1 B1 B0 I2 I1",

    "I2 I2 B0 B1 G1 G2 G2 G3 G2 G2 G1 G1 B1 B0 I2 I1",

    "I2 I1 I0 B1 G0 G1 G2 G2 G2 G1 G0 G0 B1 I0 I1 I1",

    "I2 I1 I0 B0 B2 B1 B1 B1 B1 B1 B1 B0 B0 I0 I1 I1",

    "I2 B2 I1 I0 I0 B0 B0 B0 B0 B0 B0 I0 I0 I1 B1 I1",

    "I2 B2 B1 I1 I1 I2 I2 I2 I2 I2 I2 I1 I1 B2 B1 I1",

    "I0 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I0 I0",

])



TEX_GATE_WINCH = sprite_from_grid([

    "I0 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I2 I1 I0",

    "I2 B3 B2 I1 I1 I1 I0 B0 B0 I0 I1 I1 I1 B3 B2 I1",

    "I2 B2 I1 I0 I0 B0 B0 B3 B2 B0 B0 I0 I0 I1 B1 I1",

    "I2 I1 I0 B0 B3 B2 B3 B4 B3 B2 B1 B0 B0 I0 I1 I1",

    "I2 I1 I0 B3 B4 B3 B2 B2 B2 B2 B2 B2 B1 I0 I1 I1",

    "I2 I1 B0 B2 B3 B2 I0 I0 I0 I0 B2 B2 B1 B0 I1 I1",

    "I2 I0 B0 B3 B2 I0 I3 I2 I2 I1 I0 B2 B2 B0 I0 I1",

    "I2 B0 B3 B4 B2 I0 I2 I0 I0 I1 I0 B2 B2 B1 B0 I1",

    "I2 B0 B2 B3 B2 I0 I2 I0 I0 I1 I0 B1 B2 B1 B0 I1",

    "I2 I0 B0 B2 B2 I0 I2 I1 I1 I0 I0 B1 B1 B0 I0 I1",

    "I2 I1 B0 B2 B2 B1 I0 I0 I0 I0 B1 B1 B1 B0 I1 I1",

    "I2 I1 I0 B2 B2 B2 B2 B1 B1 B1 B1 B1 B0 I0 I1 I1",

    "I2 I1 I0 B0 B1 B1 B2 B2 B1 B1 B1 B0 B0 I0 I1 I1",

    "I2 B2 I1 I0 I0 B0 B0 B2 B1 B0 B0 I0 I0 I1 B1 I1",

    "I2 B2 B1 I1 I1 I1 I0 B0 B0 I0 I1 I1 I1 B2 B1 I1",

    "I0 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I1 I0 I0",

])



def extract_glowmask(im, keep_tokens):

    keep_rgb = {P[t][:3] for t in keep_tokens}

    g = Image.new("RGBA", im.size, (0, 0, 0, 0))

    for y in range(im.height):

        for x in range(im.width):

            p = im.getpixel((x, y))

            if p[:3] in keep_rgb:

                g.putpixel((x, y), p)

    return g



def tex_anomaly_beam_core():

    """Soft-edged glowing inner core cylinder (32x64, seamless vertical scroll)."""

    im = Image.new("RGBA", (32, 64), (0, 0, 0, 0))

    for y in range(64):

        for x in range(32):

            nx = (x - 15.5) / 15.5

            # Smooth Gaussian horizontal falloff — zero hard edge!

            fall = math.exp(-(nx * nx) * 5.2)

            # Subtle seamless upward energy ripple

            wisp = 0.86 + 0.14 * math.sin((y / 64.0) * math.tau * 2 + nx * 3.0)

            a = clamp(fall * wisp * 230)

            # White-cyan center fading into bright sky-cyan

            c = mix((110, 232, 255, a), (248, 255, 255, a), min(1.0, fall * 1.15))

            im.putpixel((x, y), (c[0], c[1], c[2], a))

    return im



def tex_anomaly_beam_aura():

    """Translucent rotating helical aura cylinder (32x64, seamless vertical scroll, alpha 0.15-0.38)."""

    im = Image.new("RGBA", (32, 64), (0, 0, 0, 0))

    for y in range(64):

        v = y / 64.0

        for x in range(32):

            u = x / 32.0

            # Two soft diagonal energy ribbons wrapping seamlessly around cylinder

            band1 = 0.5 + 0.5 * math.sin((u * 2.0 + v * 2.0) * math.tau)

            band2 = 0.5 + 0.5 * math.sin((u * 3.0 - v * 1.0) * math.tau)

            energy = (band1 ** 2.2) * 0.65 + (band2 ** 3.0) * 0.35

            # Base translucent mist + ribbon glow (kept low alpha so terrain stays readable!)

            a = clamp((0.18 + energy * 0.55) * 145)

            c = mix((142, 86, 255, a), (112, 242, 255, a), band1)

            im.putpixel((x, y), (c[0], c[1], c[2], a))

    return im




# =====================================================================

# DETAILED 3D CHIP OVERLAYS FOR VANILLA ENDER DRAGON & VANILLA WITHER

# =====================================================================

class OverlayGeoBuilder:

    """Packs per-face UV 256x256 texture + glowmask for crisp detailed GeckoLib 4.9.3 overlays."""

    def __init__(self, tex_w=256, tex_h=256):

        self.tw, self.th = tex_w, tex_h

        self.tex = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))

        self.glow = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))

        self.cx, self.cy, self.row_h = 2, 2, 0



    def alloc(self, w, h):

        w, h = max(1, int(math.ceil(w))), max(1, int(math.ceil(h)))

        if self.cx + w + 2 > self.tw:

            self.cx = 2

            self.cy += self.row_h + 2

            self.row_h = 0

        assert self.cy + h + 2 <= self.th, f"UV atlas overflow ({self.cy + h}/{self.th})"

        u, v = self.cx, self.cy

        self.cx += w + 2

        self.row_h = max(self.row_h, h)

        return u, v



    def paint_bevel(self, u, v, w, h, base, hi, sh, rim, is_glow=False, core=None):

        for y in range(h):

            for x in range(w):

                if x == 0 or y == 0 or x == w - 1 or y == h - 1:

                    c = rim

                elif x == 1 or y == 1:

                    c = hi

                elif x == w - 2 or y == h - 2:

                    c = sh

                else:

                    c = core if (core and w >= 5 and h >= 5 and 2 <= x <= w - 3 and 2 <= y <= h - 3) else base

                self.tex.putpixel((u + x, v + y), c)

                if is_glow:

                    self.glow.putpixel((u + x, v + y), c)



    def cube(self, origin, size, style, rot=None, pivot=None):

        """Creates a GeckoLib cube with per-face painted UVs."""

        w, h, d = size

        base, hi, sh, rim, is_glow, core = style

        faces = {}

        face_dims = {

            "north": (w, h), "south": (w, h),

            "east":  (d, h), "west":  (d, h),

            "up":    (w, d), "down":  (w, d),

        }

        for fname, (fw, fh) in face_dims.items():

            pw, ph = max(2, int(round(fw))), max(2, int(round(fh)))

            u, v = self.alloc(pw, ph)

            self.paint_bevel(u, v, pw, ph, base, hi, sh, rim, is_glow=is_glow, core=core)

            faces[fname] = {"uv": [u, v], "uv_size": [pw, ph]}

        c = {"origin": [round(origin[0], 2), round(origin[1], 2), round(origin[2], 2)],

             "size":   [round(w, 2), round(h, 2), round(d, 2)],

             "uv": faces}

        if rot is not None:

            c["rotation"] = rot

            c["pivot"] = pivot if pivot is not None else [

                round(origin[0] + w / 2, 2), round(origin[1] + h / 2, 2), round(origin[2] + d / 2, 2)

            ]

        return c



# Material styles: (base, highlight, shadow, rim, is_glow, optional_bright_core)

ST_OBS   = ((34, 28, 48, 255),  (58, 48, 82, 255),   (20, 16, 30, 255),   (14, 10, 20, 255), False, None)

ST_IRON  = ((58, 62, 72, 255),  (92, 98, 112, 255),  (36, 40, 48, 255),   (22, 24, 30, 255), False, None)

ST_BRASS = ((188, 138, 52, 255),(238, 194, 88, 255), (128, 88, 30, 255),  (74, 48, 18, 255), False, None)

ST_VOID  = ((154, 92, 255, 255),(216, 172, 255, 255),(98, 42, 196, 255),  (54, 20, 112, 255), True, (242, 222, 255, 255))

ST_LUNAR = ((128, 178, 255,255),(198, 228, 255, 255),(72, 118, 212, 255), (38, 68, 146, 255), True, (238, 250, 255, 255))

ST_GRAV  = ((176, 194, 238,255),(228, 238, 255, 255),(116, 134, 184, 255),(64, 78, 124, 255), True, (250, 252, 255, 255))

ST_EMBER = ((255, 106, 43, 255),(255, 188, 96, 255), (192, 56, 18, 255),  (112, 28, 12, 255), True, (255, 238, 168, 255))

ST_ACID  = ((146, 224, 68, 255),(210, 255, 136, 255),(82, 152, 28, 255),  (38, 86, 16, 255),  True, (242, 255, 198, 255))

ST_KIN   = ((96, 224, 196, 255),(178, 252, 236, 255),(46, 156, 138, 255), (22, 92, 84, 255),  True, (238, 255, 252, 255))



def save_overlay_geo(name, ob, bones, anims, bounds=(8.0, 5.0, 2.0)):

    geo_dir  = os.path.join(ASSETS_ROOT, "geo", "entity")

    anim_dir = os.path.join(ASSETS_ROOT, "animations", "entity")

    tex_dir  = os.path.join(ASSETS_ROOT, "textures", "entity")

    os.makedirs(geo_dir, exist_ok=True)

    os.makedirs(anim_dir, exist_ok=True)

    os.makedirs(tex_dir, exist_ok=True)



    geo = {

        "format_version": "1.12.0",

        "minecraft:geometry": [{

            "description": {

                "identifier": f"geometry.{name}",

                "texture_width": ob.tw,

                "texture_height": ob.th,

                "visible_bounds_width": bounds[0],

                "visible_bounds_height": bounds[1],

                "visible_bounds_offset": [0, bounds[2], 0],

            },

            "bones": bones,

        }],

    }

    with open(os.path.join(geo_dir, f"{name}.geo.json"), "w", encoding="utf-8") as f:

        json.dump(geo, f, indent=2)

    with open(os.path.join(anim_dir, f"{name}.animation.json"), "w", encoding="utf-8") as f:

        json.dump({"format_version": "1.8.0", "animations": anims}, f, indent=2)

    ob.tex.save(os.path.join(tex_dir, f"{name}.png"))

    ob.glow.save(os.path.join(tex_dir, f"{name}_glowmask.png"))

    total_cubes = sum(len(b.get("cubes", [])) for b in bones)

    print(f"[OVERLAY OK] {name:28s} | cubes={total_cubes:2d} | bones={len(bones)} | uv_y={ob.cy}/{ob.th}")

    return geo



def build_ender_dragon_chip_overlay():

    """

    Detailed 3D Chip Overlay snapped onto Vanilla Ender Dragon:

      - body_overlay         : Obsidian & brass dorsal harness + 3 tiered Void crystal pylons + flank Lunar capacitors

      - head_overlay         : Void Neural Crown between horns + temple emitters

      - wing_l_overlay / wing_r_overlay : Lunar wing-joint stabilizer braces + glowing energy rails

      - phase2_gravity_overlay : Toggleable (<50% HP) Gravity Singularity chest ring & floating core

    """

    ob = OverlayGeoBuilder(256, 256)

    bones = [

        {"name": "root", "pivot": [0, 0, 0]},

        {

            "name": "body_overlay", "parent": "root", "pivot": [0, 26, 0],

            "cubes": [

                # Armored obsidian-brass spine rail running along vanilla dragon's back

                ob.cube((-5.5, 33.5, -19), (11, 2.5, 36), ST_OBS),

                ob.cube((-6.5, 34.0, -16), (13, 2.0, 4),  ST_BRASS),

                ob.cube((-6.5, 34.0, -3),  (13, 2.0, 4),  ST_BRASS),

                ob.cube((-6.5, 34.0, 10),  (13, 2.0, 4),  ST_BRASS),

                # Side rib-clamp straps hugging the torso

                ob.cube((-11.2, 22, -15), (1.8, 12, 3), ST_IRON),

                ob.cube((9.4,   22, -15), (1.8, 12, 3), ST_IRON),

                ob.cube((-11.2, 22, 8),   (1.8, 12, 3), ST_IRON),

                ob.cube((9.4,   22, 8),   (1.8, 12, 3), ST_IRON),

                # 3 Multi-tiered Faceted Void Crystal Pylons (#9A5CFF) along dorsal spine

                ob.cube((-3.5, 36, -16), (7, 6, 7),   ST_VOID),

                ob.cube((-2.0, 42, -14.5),(4, 4, 4),  ST_VOID),

                ob.cube((-4.0, 36, -4),  (8, 8, 8),   ST_VOID),   # tall central Void spire

                ob.cube((-2.2, 44, -2.2),(4.4, 5, 4.4),ST_VOID),

                ob.cube((-3.2, 36, 9),   (6.4, 5.5, 6.4), ST_VOID),

                ob.cube((-1.8, 41.5, 10.4),(3.6, 3.5, 3.6), ST_VOID),

                # Twin Lunar Wing-Root Energy Capacitors (#9FC4FF)

                ob.cube((-12.5, 29, -11), (3, 5, 10), ST_BRASS),

                ob.cube((-13.2, 30, -9.5),(2, 3, 7),  ST_LUNAR),

                ob.cube((9.5,   29, -11), (3, 5, 10), ST_BRASS),

                ob.cube((11.2,  30, -9.5),(2, 3, 7),  ST_LUNAR),

            ],

        },

        {

            "name": "head_overlay", "parent": "root", "pivot": [0, 34, -67],

            "cubes": [

                # Void Neural Crown spanning between the dragon's horns

                ob.cube((-6.5, 40.5, -72), (13, 2.5, 8), ST_OBS),

                ob.cube((-5.5, 41.0, -73), (11, 2.0, 2), ST_BRASS),

                ob.cube((-2.5, 43.0, -71), (5, 5.5, 5),  ST_VOID),

                ob.cube((-1.3, 48.5, -69.8),(2.6, 3, 2.6), ST_VOID),

                # Glowing Lunar temple nodes on left & right brow

                ob.cube((-8.2, 35, -71), (1.8, 3.5, 5), ST_LUNAR),

                ob.cube((6.4,  35, -71), (1.8, 3.5, 5), ST_LUNAR),

            ],

        },

        {

            "name": "wing_l_overlay", "parent": "root", "pivot": [12, 31, -10],

            "cubes": [

                # Lunar Wing-Joint Stabilizer Clamp & Conduit Rail (+X wing)

                ob.cube((14, 28.5, -13.5), (7, 5.5, 6), ST_OBS),

                ob.cube((15, 29.5, -14.2), (5, 3.5, 7.4), ST_LUNAR),

                ob.cube((21, 30.2, -12.5), (18, 2.2, 2.2), ST_BRASS),

                ob.cube((23, 30.8, -12.0), (14, 1.4, 1.2), ST_LUNAR),

                # Outer elbow Lunar thruster node

                ob.cube((40, 30.0, -12.5), (7, 5.0, 6), ST_OBS),

                ob.cube((41.2, 31.0, -13.2),(4.6, 3.0, 7.4), ST_LUNAR),

            ],

        },

        {

            "name": "wing_r_overlay", "parent": "root", "pivot": [-12, 31, -10],

            "cubes": [

                # Mirror on -X wing

                ob.cube((-21, 28.5, -13.5), (7, 5.5, 6), ST_OBS),

                ob.cube((-20, 29.5, -14.2), (5, 3.5, 7.4), ST_LUNAR),

                ob.cube((-39, 30.2, -12.5), (18, 2.2, 2.2), ST_BRASS),

                ob.cube((-37, 30.8, -12.0), (14, 1.4, 1.2), ST_LUNAR),

                ob.cube((-47, 30.0, -12.5), (7, 5.0, 6), ST_OBS),

                ob.cube((-45.8, 31.0, -13.2),(4.6, 3.0, 7.4), ST_LUNAR),

            ],

        },

        {

            "name": "phase2_gravity_overlay", "parent": "body_overlay", "pivot": [0, 15, -6],

            "cubes": [

                # Toggleable (<50% HP) Gravity Singularity Chest Reactor Ring (#B8C8F0)

                ob.cube((-11.5, 16.5, -14), (23, 2.5, 16), ST_OBS),

                ob.cube((-9.5,  14.5, -12), (19, 2.0, 12), ST_BRASS),

                # Floating glowing Gravity core + 4 angled stabilizer fins

                ob.cube((-4.5,  10.5, -9.5), (9, 5.5, 9),  ST_GRAV),

                ob.cube((-13.0, 14.0, -7.5), (4, 3.0, 5),  ST_GRAV, rot=[0, 0, -25]),

                ob.cube((9.0,   14.0, -7.5), (4, 3.0, 5),  ST_GRAV, rot=[0, 0, 25]),

                ob.cube((-2.5,  13.5, -16.5),(5, 3.0, 4),  ST_GRAV, rot=[25, 0, 0]),

                ob.cube((-2.5,  13.5, 0.5),  (5, 3.0, 4),  ST_GRAV, rot=[-25, 0, 0]),

            ],

        },

    ]

    anims = {

        "animation.ender_dragon_chip_overlay.idle": {

            "loop": True, "animation_length": 2.4,

            "bones": {

                "phase2_gravity_overlay": {

                    "position": {"0.0": [0, 0, 0], "1.2": [0, -0.8, 0], "2.4": [0, 0, 0]},

                }

            }

        },

        "animation.ender_dragon_chip_overlay.phase2_pulse": {

            "loop": True, "animation_length": 1.2,

            "bones": {

                "phase2_gravity_overlay": {

                    "rotation": {"0.0": [0, 0, 0], "1.2": [0, 360, 0]},

                }

            }

        },

    }

    return save_overlay_geo("ender_dragon_chip_overlay", ob, bones, anims, bounds=(10.0, 5.0, 2.0))




def build_wither_chip_overlay():

    """

    Detailed 3D Chip Overlay snapped onto Vanilla Wither:

      - body_overlay          : Create-forged iron & brass rib harness + blazing Ember Furnace Core (#FF6A2B)

                                + twin Acid Containment Vials (#9BE04A) + angled brass exhaust stacks

      - head_center_overlay   : Ember Neural Crown & brow visor on main skull

      - head_left_overlay / head_right_overlay : Acid & Ember temple nodes on side skulls

      - phase2_kinetic_overlay: Toggleable (<50% HP) Kinetic Overdrive Turbine Halo (#6FE3C9) behind shoulders

    """

    ob = OverlayGeoBuilder(256, 256)

    bones = [

        {"name": "root", "pivot": [0, 0, 0]},

        {

            "name": "body_overlay", "parent": "root", "pivot": [0, 24, 0],

            "cubes": [

                # Heavy iron-brass shoulder yoke across vanilla Wither's shoulder bar (Y~32..36)

                ob.cube((-11.5, 31.5, -2.5), (23, 3.5, 5), ST_IRON),

                ob.cube((-12.0, 32.0, -3.0), (4, 3.0, 6),  ST_BRASS),

                ob.cube((8.0,   32.0, -3.0), (4, 3.0, 6),  ST_BRASS),

                # Twin angled Create brass exhaust smokestacks on shoulders

                ob.cube((-9.5, 35.0, 0.5), (2.5, 6.0, 2.5), ST_BRASS, rot=[-15, 0, -12]),

                ob.cube((7.0,  35.0, 0.5), (2.5, 6.0, 2.5), ST_BRASS, rot=[-15, 0, 12]),

                # Central Blazing Ember Reactor Furnace (#FF6A2B) mounted inside upper ribcage

                ob.cube((-4.5, 22.0, -4.2), (9, 8.5, 8.4), ST_IRON),

                ob.cube((-3.2, 23.2, -4.8), (6.4, 6.2, 9.6), ST_EMBER),

                ob.cube((-4.8, 25.5, -5.0), (9.6, 1.4, 1.2), ST_BRASS), # horizontal furnace grate bar

                # Twin Acid Containment Vials (#9BE04A) strapped to left & right lower ribs

                ob.cube((-7.8, 14.5, -2.8), (3.6, 8.0, 5.6), ST_BRASS),

                ob.cube((-7.2, 15.5, -3.4), (2.4, 6.0, 6.8), ST_ACID),

                ob.cube((4.2,  14.5, -2.8), (3.6, 8.0, 5.6), ST_BRASS),

                ob.cube((4.8,  15.5, -3.4), (2.4, 6.0, 6.8), ST_ACID),

                # Lower spine Acid manifold stabilizer

                ob.cube((-2.5, 9.5, -2.2), (5, 4.5, 4.4), ST_IRON),

                ob.cube((-1.6, 10.2, -2.8),(3.2, 3.0, 5.6), ST_ACID),

            ],

        },

        {

            "name": "head_center_overlay", "parent": "root", "pivot": [0, 39, 0],

            "cubes": [

                # Ember Neural Crown & armored brow ridge on main skull (Y~36..44)

                ob.cube((-4.8, 42.5, -4.8), (9.6, 2.2, 9.6), ST_IRON),

                ob.cube((-3.5, 44.5, -4.2), (7.0, 1.8, 2.0), ST_BRASS),

                ob.cube((-1.8, 44.5, -5.0), (3.6, 3.8, 3.6), ST_EMBER),

                # Glowing Ember brow visor slit

                ob.cube((-4.4, 39.8, -5.0), (8.8, 1.5, 1.2), ST_EMBER),

            ],

        },

        {

            "name": "head_left_overlay", "parent": "root", "pivot": [10, 37, 0],

            "cubes": [

                # Acid neural temple clamp on left side skull

                ob.cube((7.0, 39.5, -3.5), (6.5, 1.8, 7.0), ST_BRASS),

                ob.cube((12.8, 35.8, -2.0),(1.8, 3.5, 4.0), ST_ACID),

            ],

        },

        {

            "name": "head_right_overlay", "parent": "root", "pivot": [-10, 37, 0],

            "cubes": [

                # Ember neural temple clamp on right side skull

                ob.cube((-13.5, 39.5, -3.5), (6.5, 1.8, 7.0), ST_BRASS),

                ob.cube((-14.6, 35.8, -2.0), (1.8, 3.5, 4.0), ST_EMBER),

            ],

        },

        {

            "name": "phase2_kinetic_overlay", "parent": "body_overlay", "pivot": [0, 32, 5.5],

            "cubes": [

                # Toggleable (<50% HP) Kinetic Overdrive Turbine Halo (#6FE3C9) behind Wither!

                ob.cube((-9.5, 39.5, 4.8), (19, 2.2, 2.2), ST_KIN),

                ob.cube((-9.5, 22.5, 4.8), (19, 2.2, 2.2), ST_KIN),

                ob.cube((-10.5, 23.5, 4.8),(2.2, 17, 2.2), ST_KIN),

                ob.cube((8.3,   23.5, 4.8),(2.2, 17, 2.2), ST_KIN),

                # 4 Corner brass turbine hubs + central Kinetic overdrive core

                ob.cube((-11.5, 39.0, 4.2), (3.5, 3.5, 3.5), ST_BRASS),

                ob.cube((8.0,   39.0, 4.2), (3.5, 3.5, 3.5), ST_BRASS),

                ob.cube((-11.5, 22.0, 4.2), (3.5, 3.5, 3.5), ST_BRASS),

                ob.cube((8.0,   22.0, 4.2), (3.5, 3.5, 3.5), ST_BRASS),

                ob.cube((-3.0,  29.0, 4.2), (6.0, 6.0, 3.5), ST_KIN),

            ],

        },

    ]

    anims = {

        "animation.wither_chip_overlay.idle": {

            "loop": True, "animation_length": 2.0,

            "bones": {

                "phase2_kinetic_overlay": {

                    "rotation": {"0.0": [0, 0, 0], "2.0": [0, 0, 360]},

                }

            }

        },

        "animation.wither_chip_overlay.phase2_overdrive": {

            "loop": True, "animation_length": 0.9,

            "bones": {

                "phase2_kinetic_overlay": {

                    "rotation": {"0.0": [0, 0, 0], "0.9": [0, 0, 360]},

                }

            }

        },

    }

    return save_overlay_geo("wither_chip_overlay", ob, bones, anims, bounds=(4.5, 4.5, 2.0))





def generate_phase3b_textures():

    out_item  = os.path.join(ASSETS_ROOT, "textures", "item")

    out_block = os.path.join(ASSETS_ROOT, "textures", "block")

    out_ent   = os.path.join(ASSETS_ROOT, "textures", "entity")

    os.makedirs(out_item, exist_ok=True)

    os.makedirs(out_block, exist_ok=True)

    os.makedirs(out_ent, exist_ok=True)



    items = [

        ("seismic_scanner",     TEX_SEISMIC_SCANNER),

        ("mastery_shard_cache", TEX_MASTERY_SHARD_CACHE),

        ("resonant_core",       TEX_RESONANT_CORE),

        ("irradiated_core",     TEX_IRRADIATED_CORE),

        ("nav_data_mars",       TEX_NAV_DATA_MARS),

        ("nav_data_inner",      TEX_NAV_DATA_INNER),

        ("sky_beacon_part",     TEX_SKY_BEACON_PART),

        ("relic_chip_frame",    TEX_RELIC_CHIP_FRAME),

    ]

    blocks = [

        ("anomaly_core_active",      TEX_ANOMALY_CORE_ACTIVE),

        ("anomaly_core_depleted",    TEX_ANOMALY_CORE_DEPLETED),

        ("supply_crate_side",        TEX_SUPPLY_CRATE_SIDE),

        ("supply_crate_top",         TEX_SUPPLY_CRATE_TOP),

        ("irradiation_chamber_side", TEX_IRRADIATION_SIDE),

        ("irradiation_chamber_top",  TEX_IRRADIATION_TOP),

        ("gate_winch",               TEX_GATE_WINCH),

    ]

    for name, im in items + EGGS:

        im.save(os.path.join(out_item, f"{name}.png"))

    for name, im in blocks:

        im.save(os.path.join(out_block, f"{name}.png"))



    extract_glowmask(TEX_ANOMALY_CORE_ACTIVE, ("T1","T2","T3","T4","V1")).save(os.path.join(out_block, "anomaly_core_active_glowmask.png"))

    extract_glowmask(TEX_IRRADIATION_SIDE, ("G1","G2","G3","G4")).save(os.path.join(out_block, "irradiation_chamber_side_glowmask.png"))

    extract_glowmask(TEX_IRRADIATION_TOP, ("G1","G2","G3","G4")).save(os.path.join(out_block, "irradiation_chamber_top_glowmask.png"))



    # Translucent Soft-Glow Anomaly Beam textures (32x64 tileable vertical)

    tex_anomaly_beam_core().save(os.path.join(out_ent, "anomaly_beam_core.png"))

    tex_anomaly_beam_aura().save(os.path.join(out_ent, "anomaly_beam_aura.png"))

    print("[TEX OK] Wrote 16 MC-16x16 items/eggs + 7 MC-16x16 blocks + 3 glowmasks + 2 Anomaly Beam (32x64)!")




def main():

    print(f"=== Applying CtC 2.8 Phase 3B Delta Update -> {RES_ROOT} ===")

    os.makedirs(DATA_STRUCT, exist_ok=True)



    # 1. Reworked 47x47 Boss Arenas (Variant A + NEW Variant B)

    arenas = [

        ("void_herald_sanctum.nbt",           build_void_herald_sanctum),

        ("void_herald_sanctum_spire.nbt",     build_void_herald_sanctum_spire),

        ("sun_observatory.nbt",               build_sun_observatory),

        ("sun_observatory_orrery.nbt",        build_sun_observatory_orrery),

        ("venusian_temple.nbt",               build_venusian_temple),

        ("venusian_temple_caldera.nbt",       build_venusian_temple_caldera),

        ("lunar_research_outpost.nbt",        build_lunar_research_outpost),

        ("lunar_research_outpost_crater.nbt", build_lunar_research_outpost_crater),

        ("mars_crashed_rocket.nbt",           build_mars_crashed_rocket),

        ("mars_crashed_rocket_bunker.nbt",    build_mars_crashed_rocket_bunker),

    ]

    for fn, builder in arenas:

        size, bdict, lt = builder()

        n_blk, n_lr = write_structure_nbt(os.path.join(DATA_STRUCT, fn), size, bdict, lt)

        print(f"[NBT OK] {fn:34s} | {size[0]:2d}x{size[1]:2d}x{size[2]:2d} | blocks={n_blk:5d} | lootr={n_lr}")



    # 2. Detailed 3D Boss Chip Overlays (Vanilla Dragon + Vanilla Wither)

    build_ender_dragon_chip_overlay()

    build_wither_chip_overlay()



    # 3. Authentic 16x16 MC/Create Icons & Blocks + Soft-Glow Anomaly Beam Textures

    generate_phase3b_textures()



    print("\n[ALL DONE] CtC 2.8 Phase 3B Delta Update applied cleanly!")




if __name__ == "__main__":

    main()

