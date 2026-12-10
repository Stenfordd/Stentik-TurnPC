
#!/usr/bin/env python3
"""
CREATE: Cogs to Cosmos (CtC 2.8 - Phase 3) - Master Standalone Asset & Structure Generator
Namespace: ctccore | Minecraft 1.21.1 (DataVersion 3955) | GeckoLib 4.9.3
Generates EVERY Phase 3 asset in one command into a Minecraft `src/main/resources` directory:
  1. THE WALL (8 Modular .nbt structures, T=11 thick, X=length, -Z=Scarred Wilds, +Z=Create Base):
     wall_foundation, wall_body, wall_crown, tower_body, tower_crown, wall_gate, corner_body, corner_crown
  2. Scarred 48-Block Belt Decorations (6 small .nbt structures):
     scar_crystal_cluster, scar_glass_vein, scar_fissure, scorch_dead_tree_a, scorch_dead_tree_b, scorch_ash_vent
  3. Upgraded Larger Boss Arenas (5 .nbt structures, 41-43 blocks, ALL chests = lootr:lootr_chest, ZERO precious blocks):
     void_herald_sanctum, sun_observatory, venusian_temple, lunar_research_outpost, mars_crashed_rocket
  4. New 3D GeckoLib 4.9.3 Models & Animations:
     - Block Entities: seismic_drill (3x3x4, 4 anims), rift_trophy (6 dim textures + glowmasks)
     - Weapons: voidsteel_battle_axe (Leviathan throw/spin/return/catch + models/item display JSON)
     - Entities: wither_ctc (Ember/Acid + Phase-2 Kinetic), ender_dragon_ctc (Void/Lunar + Phase-2 Gravity)
     - Extra Chip Implants: chip_quadruped_large (Ravager/Hoglin back), chip_cube_core (Slime/Magma Cube)
  5. Upgraded Boss Extra Animations (`attack_special_2`, `attack_special_3`, `phase_change`) for all 6 Phase 2 bosses
  6. Optional Auto-Recolor: If Phase 2 textures (`drill_breaker.png`, `rift_disruptor.png`, `siege_warden.png`) exist
     in `assets/ctccore/textures/entity/`, automatically generates all 6 dimensional variants (36 PNGs)!
  7. 26 Custom 32x32 Pixel-Art Textures (7 new 2.8 items, relic_chip_frame, 8 Spawn Eggs, 7 block textures + 3 glowmasks)
Requirements: Python 3.9+ and Pillow (`pip install pillow`). Zero external files.
Usage:
    python3 generate_ctc_phase3_assets.py [resources_dir]
    (default resources_dir: ./src/main/resources)
"""
import gzip
import json
import math
import os
import random
import struct
import sys
from PIL import Image
RES_ROOT = sys.argv[1] if len(sys.argv) > 1 else os.path.join("src", "main", "resources")
ASSETS_ROOT = os.path.join(RES_ROOT, "assets", "ctccore")
DATA_STRUCT = os.path.join(RES_ROOT, "data", "ctccore", "structure")
DATA_VERSION = 3955
def ensure_dirs():
    for sub in (
        "geo/entity", "geo/block", "geo/item",
        "animations/entity", "animations/block", "animations/item",
        "textures/entity", "textures/block", "textures/item",
        "models/item",
    ):
        os.makedirs(os.path.join(ASSETS_ROOT, sub), exist_ok=True)
    os.makedirs(DATA_STRUCT, exist_ok=True)
ALL_PREVIEW = "artifacts/file_generation/ttl=63d/output/ctc_phase2_hd_showcase.png"
def _hash2(x, y):
    n = (x * 374761393 + y * 668265263) ^ 0x5BF03635
    n = (n ^ (n >> 13)) * 1274126177
    return (n ^ (n >> 16)) & 255
class HDModelBuilder:
    """256x256 GeckoLib 1.12.0 model builder with Create-style riveted/weathered pixel-art textures & glowmask."""
    def __init__(self, palette, tex_w=256, tex_h=256):
        self.pal = palette
        self.tex_w = tex_w
        self.tex_h = tex_h
        self.img = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
        self.glow = Image.new("RGBA", (tex_w, tex_h), (0, 0, 0, 0))
        self.px = self.img.load()
        self.gpx = self.glow.load()
        self.cur_x = 0
        self.cur_y = 0
        self.row_h = 0
    def alloc(self, w, h):
        w = max(1, int(math.ceil(w)))
        h = max(1, int(math.ceil(h)))
        if self.cur_x + w > self.tex_w:
            self.cur_x = 0
            self.cur_y += self.row_h
            self.row_h = 0
        assert self.cur_y + h <= self.tex_h, f"Atlas overflow: {self.cur_y + h}/{self.tex_h}"
        u, v = self.cur_x, self.cur_y
        self.cur_x += w
        self.row_h = max(self.row_h, h)
        return u, v
    def _put(self, x, y, ch, glow_chars=""):
        col = self.pal[ch]
        self.px[x, y] = col
        if ch in glow_chars and col[3] > 0:
            self.gpx[x, y] = col
    def paint_grid(self, u, v, w, h, grid, glow_chars=""):
        gh = len(grid)
        gw = len(grid[0])
        for dy in range(h):
            gy = min(gh - 1, int(dy * gh / max(1, h)))
            row = grid[gy]
            for dx in range(w):
                gx = min(gw - 1, int(dx * gw / max(1, w)))
                ch = row[gx]
                if ch != '.':
                    self._put(u + dx, v + dy, ch, glow_chars)
    def paint_plate(self, u, v, w, h, mid, hi, sh, rim, rivets=None, noise=None,
                    trim_top=None, trim_bot=None, stripes=None, glow_chars=""):
        """Create-style beveled armor plate with optional corner rivets, weathered mottling, and trim."""
        for dy in range(h):
            for dx in range(w):
                ch = mid
                if dx == 0 or dy == 0:
                    ch = hi
                if dx == w - 1 or dy == h - 1:
                    ch = sh
                if (dx == 0 and dy == 0) or (dx == w - 1 and dy == h - 1):
                    ch = rim
                if trim_top and dy == 0:
                    ch = trim_top
                if trim_bot and dy == h - 1:
                    ch = trim_bot
                if stripes and ((dy % 2) == 0):
                    ch = stripes
                # Subtle organic pixel-art texture/weathering
                if noise and 0 < dx < w - 1 and 0 < dy < h - 1:
                    hv = _hash2(u + dx, v + dy)
                    if hv < 42:
                        ch = noise[0]
                    elif hv > 218 and len(noise) > 1:
                        ch = noise[1]
                # Corner rivets on larger plates
                if rivets and w >= 5 and h >= 5:
                    if (dx in (1, w - 2)) and (dy in (1, h - 2)):
                        ch = rivets
                self._put(u + dx, v + dy, ch, glow_chars)
    def cube(self, origin, size, inflate=0.0, rot=None, pivot=None, grids=None, painters=None, glow_chars=""):
        w = max(1, int(round(size[0])))
        h = max(1, int(round(size[1])))
        d = max(1, int(round(size[2])))
        faces_spec = [
            ("north", w, h),
            ("south", w, h),
            ("east",  d, h),
            ("west",  d, h),
            ("up",    w, d),
            ("down",  w, d),
        ]
        uv = {}
        grids = grids or {}
        painters = painters or {}
        for face, fw, fh in faces_spec:
            u, v = self.alloc(fw, fh)
            uv[face] = {"uv": [u, v], "uv_size": [fw, fh]}
            if face in grids:
                self.paint_grid(u, v, fw, fh, grids[face], glow_chars)
            elif face in painters:
                painters[face](u, v, fw, fh)
            elif "all" in painters:
                painters["all"](u, v, fw, fh)
        c = {"origin": [round(x, 3) for x in origin], "size": [round(x, 3) for x in size], "uv": uv}
        if inflate:
            c["inflate"] = inflate
        if rot:
            c["rotation"] = rot
            c["pivot"] = pivot if pivot else [
                round(origin[0] + size[0] * 0.5, 3),
                round(origin[1] + size[1] * 0.5, 3),
                round(origin[2] + size[2] * 0.5, 3),
            ]
        return c
# =====================================================================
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
    """
    blocks_dict: {(x,y,z): "namespace:block_id"}
    loot_tables: {(x,y,z): "ctccore:chests/table_name"} -> attaches Lootr BlockEntity NBT!
    """
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    loot_tables = loot_tables or {}
    palette_map, palette_list, block_entries = {}, [], []
    sx, sy, sz = size
    # Safety check: forbid precious blocks as decoration!
    FORBIDDEN = {"minecraft:emerald_block", "minecraft:gold_block", "minecraft:diamond_block", "minecraft:netherite_block"}
    for (x, y, z), name in sorted(blocks_dict.items()):
        if not (0 <= x < sx and 0 <= y < sy and 0 <= z < sz):
            continue
        assert name not in FORBIDDEN, f"Forbidden precious block {name} in {path}!"
        if name not in palette_map:
            palette_map[name] = len(palette_list)
            palette_list.append(nbt_comp([nbt_tag(8, "Name", nbt_str(name))]))
        entries = [
            nbt_tag(9, "pos", nbt_list(3, [nbt_int(x), nbt_int(y), nbt_int(z)])),
            nbt_tag(3, "state", nbt_int(palette_map[name])),
        ]
        if (x, y, z) in loot_tables:
            be_nbt = nbt_comp([
                nbt_tag(8, "id", nbt_str("lootr:lootr_chest")),
                nbt_tag(8, "LootTable", nbt_str(loot_tables[(x, y, z)])),
            ])
            entries.append(nbt_tag(10, "nbt", be_nbt))
        block_entries.append(nbt_comp(entries))
    root = nbt_comp([
        nbt_tag(3, "DataVersion", nbt_int(DATA_VERSION)),
        nbt_tag(9, "size", nbt_list(3, [nbt_int(sx), nbt_int(sy), nbt_int(sz)])),
        nbt_tag(9, "palette", nbt_list(10, palette_list)),
        nbt_tag(9, "blocks", nbt_list(10, block_entries)),
        nbt_tag(9, "entities", nbt_list(10, [])),
    ])
    with gzip.open(path, "wb") as f:
        f.write(struct.pack(">BH", 10, 0) + root)
    print(f"[NBT OK] {os.path.basename(path):30s} | {sx:2d}x{sy:2d}x{sz:2d} | blocks={len(block_entries):5d} | lootr={len(loot_tables)}")
# =====================================================================
# 1. THE WALL — Dual-Faced "WOW" Modular Megastructure (T = 11)
#    Orientation: Length along X, Outer (Scarred Wilds) = z=0 (-Z), Inner (Create Base) = z=10 (+Z)
# =====================================================================
WALL_T = 11  # z=0..4 outer scarred face, z=5 core, z=6..10 inner Create industrial face
def build_wall_foundation():
    """16 x 16 x 11: Deep underground bedrock-to-surface foundation."""
    SX, SY, SZ = 16, 16, WALL_T
    blocks = {}
    for x in range(SX):
        for y in range(SY):
            for z in range(SZ):
                if z == 0:
                    blocks[(x, y, z)] = "minecraft:blackstone" if (x + y) % 3 else "minecraft:basalt"
                elif z == SZ - 1:
                    blocks[(x, y, z)] = "minecraft:deepslate_bricks" if y % 4 != 0 else "minecraft:polished_deepslate"
                else:
                    blocks[(x, y, z)] = "minecraft:deepslate"
    return (SX, SY, SZ), blocks
def build_wall_body():
    """16 x 16 x 11: Seamlessly tileable vertically & horizontally.
    -Z (z=0..3): Scarred/scorched blackstone/basalt fortress with diagonal glowing cyan/purple rift cracks & amethyst!
    +Z (z=7..10): Create industrial wall with andesite/brass/copper casings, vertical buttresses, pipes, & warm lanterns!
    """
    SX, SY, SZ = 16, 16, WALL_T
    rng = random.Random(2801)
    blocks = {}
    for x in range(SX):
        for y in range(SY):
            # Solid structural core (z=2..8)
            for z in range(2, 9):
                blocks[(x, y, z)] = "minecraft:deepslate_bricks" if z in (2, 8) else "minecraft:deepslate"
            # --- OUTER FACE (-Z: z=0,1) — Scarred & Scorched Fortress ---
            is_outer_pillar = (x in (0, 1, 14, 15))
            # Diagonal rift scar running across the outer facade (tileable!)
            scar_val = abs(((x + y) % 16) - 8)
            is_scar = (scar_val == 0 and not is_outer_pillar and 2 <= y <= 13)
            if is_outer_pillar:
                # Heavy protruding scorched basalt/blackstone buttress ribs
                blocks[(x, y, 0)] = "minecraft:polished_blackstone" if y % 4 == 0 else "minecraft:blackstone"
                blocks[(x, y, 1)] = "minecraft:polished_blackstone_bricks"
                if y in (7, 8) and x in (1, 14):
                    blocks[(x, y, 0)] = "minecraft:crying_obsidian"
            else:
                # Recessed battle-scarred outer curtain wall
                if is_scar:
                    blocks[(x, y, 1)] = "minecraft:cyan_stained_glass" if y % 2 == 0 else "minecraft:purple_stained_glass"
                    blocks[(x, y, 2)] = "minecraft:sea_lantern"  # inner glow behind crack!
                elif scar_val == 1 and rng.random() < 0.25 and not is_outer_pillar:
                    blocks[(x, y, 1)] = "minecraft:amethyst_block"
                else:
                    blocks[(x, y, 1)] = rng.choice([
                        "minecraft:blackstone", "minecraft:polished_blackstone_bricks",
                        "minecraft:basalt", "minecraft:deepslate_tiles"
                    ])
                # Horizontal armored scar band every 8 blocks (reads from Distant Horizons!)
                if y in (0, 15):
                    blocks[(x, y, 0)] = "minecraft:polished_blackstone"
                    blocks[(x, y, 1)] = "minecraft:polished_blackstone"
            # --- INNER FACE (+Z: z=9,10) — Create Industrial Base Side ---
            is_inner_pillar = (x in (0, 1, 14, 15) or x in (7, 8))
            if is_inner_pillar:
                # Protruding Create industrial steel/brass/copper frame pillars
                if x in (0, 15):
                    blocks[(x, y, 10)] = "create:brass_casing" if y % 4 == 0 else "create:andesite_casing"
                elif x in (7, 8):
                    blocks[(x, y, 10)] = "minecraft:cut_copper" if y % 2 == 0 else "minecraft:exposed_cut_copper"
                else:
                    blocks[(x, y, 10)] = "minecraft:polished_deepslate"
                blocks[(x, y, 9)] = "minecraft:tuff_bricks"
            else:
                # Recessed tuff/deepslate industrial wall + horizontal brass girder & glowing lamps
                if y in (0, 15):
                    blocks[(x, y, 10)] = "create:andesite_casing"
                    blocks[(x, y, 9)] = "create:brass_casing"
                elif y == 8:
                    blocks[(x, y, 10)] = "create:copper_casing"
                    blocks[(x, y, 9)] = "minecraft:ochre_froglight" if x in (4, 11) else "create:brass_casing"
                else:
                    blocks[(x, y, 9)] = "minecraft:tuff_bricks" if (x + y) % 3 else "minecraft:polished_tuff"
                    if y in (4, 12) and x in (4, 11):
                        blocks[(x, y, 9)] = "minecraft:ochre_froglight"
    return (SX, SY, SZ), blocks
def build_wall_crown():
    """16 x 11 x 11: Top of The Wall (Y=245 cap) — Inner Create catwalk & lamps, Outer obsidian/blackstone teeth."""
    SX, SY, SZ = 16, 11, WALL_T
    blocks = {}
    for x in range(SX):
        # Upper cornice & walkway deck (y=0..4)
        for y in range(0, 5):
            for z in range(0, SZ):
                if y < 3:
                    if z <= 2:
                        blocks[(x, y, z)] = "minecraft:polished_blackstone"
                    elif z >= 8:
                        blocks[(x, y, z)] = "create:brass_casing" if y == 2 else "create:andesite_casing"
                    else:
                        blocks[(x, y, z)] = "minecraft:deepslate_bricks"
                elif y == 3:
                    # Walkway deck floor (z=2..8)
                    if z == 0:
                        blocks[(x, y, z)] = "minecraft:polished_blackstone"
                    elif z == 10:
                        blocks[(x, y, z)] = "create:brass_casing"
                    else:
                        blocks[(x, y, z)] = "minecraft:smooth_stone" if 3 <= z <= 7 else "minecraft:polished_deepslate"
                elif y == 4:
                    # Low parapet walls on both sides of the catwalk
                    if z in (0, 1):
                        blocks[(x, y, z)] = "minecraft:polished_blackstone_bricks"
                    elif z in (9, 10):
                        blocks[(x, y, z)] = "create:andesite_casing"
        # Outer Crenellations / Jagged Obsidian Teeth (-Z: z=0,1, y=5..8)
        if x % 4 in (0, 1):
            for y in range(5, 8):
                blocks[(x, y, 0)] = "minecraft:obsidian" if y == 7 else "minecraft:polished_blackstone"
                blocks[(x, y, 1)] = "minecraft:blackstone"
            if x % 8 == 0:
                blocks[(x, 8, 0)] = "minecraft:crying_obsidian"
                blocks[(x, 7, 1)] = "minecraft:cyan_stained_glass"
        # Inner Create Parapet + Brass Industrial Lamp Posts (+Z: z=9,10, y=5..10)
        if x % 4 in (0, 3):
            blocks[(x, 5, 10)] = "minecraft:cut_copper"
            blocks[(x, 6, 10)] = "create:brass_casing"
        if x in (4, 12):
            for y in range(5, 9):
                blocks[(x, y, 9)] = "create:brass_casing" if y in (5, 8) else "minecraft:iron_bars"
            blocks[(x, 9, 9)] = "minecraft:ochre_froglight"
            blocks[(x, 10, 9)] = "minecraft:cut_copper"
    return (SX, SY, SZ), blocks
def build_tower_body():
    """24 x 16 x 24: Massive Bastion Watchtower overhanging The Wall on both sides (every ~250 blocks).
    Center at x=12, z=12; z=0..11 outer scarred side, z=12..23 inner Create side.
    """
    SX, SY, SZ = 24, 16, 24
    rng = random.Random(2802)
    blocks = {}
    for x in range(SX):
        for z in range(SZ):
            # Chamfered octagonal bastion footprint (looks monumental in Distant Horizons!)
            dx, dz = abs(x - 11.5), abs(z - 11.5)
            if dx + dz > 19.5:
                continue
            is_outer_shell = (dx >= 9.5 or dz >= 9.5 or dx + dz >= 18.0)
            is_wilds_side = (z < 12)
            for y in range(SY):
                if is_outer_shell:
                    if is_wilds_side:
                        if y in (0, 8, 15):
                            blocks[(x, y, z)] = "minecraft:polished_blackstone"
                        elif (x in (11, 12) and 3 <= y <= 12 and z <= 2):
                            # Vertical glowing rift slit on outer bastion face!
                            blocks[(x, y, z)] = "minecraft:cyan_stained_glass" if z == 0 else "minecraft:sea_lantern"
                        else:
                            blocks[(x, y, z)] = rng.choice(["minecraft:blackstone", "minecraft:polished_blackstone_bricks", "minecraft:basalt"])
                    else:
                        if y in (0, 8, 15):
                            blocks[(x, y, z)] = "create:brass_casing"
                        elif (x in (11, 12) and y in (4, 5, 11, 12) and z >= 21):
                            blocks[(x, y, z)] = "minecraft:ochre_froglight"
                        elif dx >= 10.5 or dz >= 10.5:
                            blocks[(x, y, z)] = "create:andesite_casing" if y % 3 else "minecraft:cut_copper"
                        else:
                            blocks[(x, y, z)] = "minecraft:tuff_bricks"
                else:
                    # Hollow interior with floor at y=0 and y=8 (so players can climb inside!)
                    if y in (0, 8):
                        blocks[(x, y, z)] = "minecraft:polished_deepslate"
                    elif x in (11, 12) and z in (11, 12):
                        blocks[(x, y, z)] = "minecraft:polished_blackstone"  # central support column
    return (SX, SY, SZ), blocks
def build_tower_crown():
    """24 x 14 x 24: Monumental Watchtower Crown with Create Beacon Brazier & Lightning Spire."""
    SX, SY, SZ = 24, 14, 24
    blocks = {}
    for x in range(SX):
        for z in range(SZ):
            dx, dz = abs(x - 11.5), abs(z - 11.5)
            if dx + dz > 20.5:
                continue
            is_wilds = (z < 12)
            # Overhanging machicolation deck (y=0..3)
            for y in range(0, 4):
                if y == 3:
                    blocks[(x, y, z)] = "minecraft:smooth_stone" if max(dx, dz) < 9.5 else (
                        "minecraft:polished_blackstone" if is_wilds else "create:brass_casing"
                    )
                elif dx >= 9.0 or dz >= 9.0 or dx + dz >= 17.5:
                    blocks[(x, y, z)] = "minecraft:obsidian" if is_wilds else "create:andesite_casing"
            # Heavy Battlements (y=4..7)
            if dx >= 9.5 or dz >= 9.5 or dx + dz >= 18.5:
                if (x + z) % 3 != 0:
                    for y in range(4, 7):
                        blocks[(x, y, z)] = "minecraft:polished_blackstone" if is_wilds else "minecraft:cut_copper"
                else:
                    blocks[(x, 4, z)] = "minecraft:polished_deepslate"
            # Central Signal Lantern / Beacon Tower Roof (y=4..13)
            if max(dx, dz) <= 3.5:
                for y in range(4, 10):
                    if max(dx, dz) >= 2.5:
                        if y in (6, 7):
                            blocks[(x, y, z)] = "minecraft:cyan_stained_glass" if is_wilds else "minecraft:orange_stained_glass"
                        else:
                            blocks[(x, y, z)] = "create:brass_casing" if y in (4, 9) else "minecraft:polished_deepslate"
                    elif y in (6, 7) and max(dx, dz) <= 1.5:
                        blocks[(x, y, z)] = "minecraft:shroomlight"  # blazing beacon core visible from afar!
            if max(dx, dz) <= 1.5:
                for y in range(10, 14):
                    blocks[(x, y, z)] = "minecraft:cut_copper" if y < 12 else "minecraft:lightning_rod"
    return (SX, SY, SZ), blocks
def build_wall_gate():
    """32 x 28 x 11: Grand Fortress Gate!
    - y=0..18: Underground section with 3x3 secret maintenance/smuggling tunnel at y=2..4 (16 blocks below gate floor y=20)
    - y=20..27: Surface Gatehouse with 9x7 opening (x=11..19, y=20..26) filled with `minecraft:iron_bars` (Claude replaces with moving gate!)
    - Gate Winch markers (`minecraft:lodestone`) on BOTH sides of the gatehouse!
    """
    SX, SY, SZ = 32, 28, WALL_T
    GATE_FLOOR = 18  # Underground tunnel is at y=1..3 (~17 blocks below gate floor!)
    blocks = {}
    for x in range(SX):
        for y in range(SY):
            for z in range(SZ):
                # 1. Underground section (y < GATE_FLOOR)
                if y < GATE_FLOOR:
                    # Secret 3x3 smuggling tunnel running straight through z=0..10 at x=15..17, y=1..3!
                    if 15 <= x <= 17 and 1 <= y <= 3:
                        continue  # hollow 3x3 tunnel
                    if 14 <= x <= 18 and y in (0, 4):
                        blocks[(x, y, z)] = "minecraft:polished_deepslate"
                    elif x in (14, 18) and 1 <= y <= 3:
                        blocks[(x, y, z)] = "minecraft:tuff_bricks" if z % 3 else "minecraft:ochre_froglight"
                    else:
                        blocks[(x, y, z)] = "minecraft:deepslate"
                    continue
                # 2. Surface Gatehouse (y >= GATE_FLOOR)
                ly = y - GATE_FLOOR  # 0..9
                in_arch = (11 <= x <= 20 and 0 <= ly <= 7)
                # Rounded arch corners at top
                if in_arch and ly == 7 and x in (11, 20):
                    in_arch = False
                if in_arch:
                    # Gate portcullis marker at center planes z=4,5,6 -> minecraft:iron_bars!
                    if z == 5:
                        blocks[(x, y, z)] = "minecraft:iron_bars"
                    elif ly == 0:
                        blocks[(x, y, z)] = "minecraft:polished_deepslate"  # road floor inside gate
                    continue
                # Solid fortified gatehouse flanks
                if z <= 2:
                    blocks[(x, y, z)] = "minecraft:polished_blackstone" if (x in (9, 10, 21, 22) or ly in (0, 8, 9)) else "minecraft:blackstone"
                elif z >= 8:
                    blocks[(x, y, z)] = "create:brass_casing" if (x in (9, 10, 21, 22) or ly == 8) else (
                        "create:andesite_casing" if ly in (0, 9) else "minecraft:tuff_bricks"
                    )
                else:
                    blocks[(x, y, z)] = "minecraft:deepslate_bricks"
    # Gate Winch markers (minecraft:lodestone) on BOTH sides of the gate (inner + outer flank alcoves)
    blocks[(8, GATE_FLOOR + 1, 9)] = "minecraft:lodestone"   # Inner side left winch
    blocks[(23, GATE_FLOOR + 1, 1)] = "minecraft:lodestone"  # Outer side right winch
    # Overhead gatehouse signal lamps
    for lx in (10, 21):
        blocks[(lx, GATE_FLOOR + 6, 10)] = "minecraft:ochre_froglight"
        blocks[(lx, GATE_FLOOR + 6, 0)] = "minecraft:cyan_stained_glass"
    return (SX, SY, SZ), blocks
def build_corner_body():
    """11 x 16 x 11: 90-degree Corner Bastion matching outer (-Z & -X) scarred faces and inner (+Z & +X) Create faces."""
    SX, SY, SZ = WALL_T, 16, WALL_T
    blocks = {}
    for x in range(SX):
        for y in range(SY):
            for z in range(SZ):
                is_outer = (x <= 1 or z <= 1)
                is_inner = (x >= SX - 2 or z >= SZ - 2)
                if is_outer:
                    blocks[(x, y, z)] = "minecraft:polished_blackstone" if y % 4 == 0 else "minecraft:blackstone"
                    if x == 0 and z == 0 and y % 4 == 2:
                        blocks[(x, y, z)] = "minecraft:crying_obsidian"
                elif is_inner:
                    blocks[(x, y, z)] = "create:brass_casing" if y % 4 == 0 else "create:andesite_casing"
                else:
                    blocks[(x, y, z)] = "minecraft:deepslate_bricks"
    return (SX, SY, SZ), blocks
def build_corner_crown():
    """11 x 11 x 11: 90-degree Corner Crown with turret lamp & obsidian teeth."""
    SX, SY, SZ = WALL_T, 11, WALL_T
    blocks = {}
    for x in range(SX):
        for z in range(SZ):
            is_outer = (x <= 1 or z <= 1)
            is_inner = (x >= SX - 2 or z >= SZ - 2)
            for y in range(0, 4):
                blocks[(x, y, z)] = "minecraft:polished_blackstone" if is_outer else (
                    "create:brass_casing" if (is_inner and y >= 2) else "minecraft:smooth_stone"
                )
            if is_outer and (x + z) % 2 == 0:
                for y in range(4, 8):
                    blocks[(x, y, z)] = "minecraft:obsidian" if y == 7 else "minecraft:polished_blackstone"
            if is_inner and (x == SX - 1 or z == SZ - 1):
                blocks[(x, 4, z)] = "create:andesite_casing"
                if x == SX - 1 and z == SZ - 1:
                    for y in range(5, 9):
                        blocks[(x, y, z)] = "create:brass_casing" if y == 5 else "minecraft:iron_bars"
                    blocks[(x, 9, z)] = "minecraft:ochre_froglight"
                    blocks[(x, 10, z)] = "minecraft:cut_copper"
    return (SX, SY, SZ), blocks
# =====================================================================
# 2. SCARRED 48-BLOCK BELT DECORATIONS (6 small .nbt pieces)
# =====================================================================
def build_scar_crystal_cluster():
    """7 x 8 x 7: Amethyst & basalt crystal spire erupting from scarred earth."""
    blocks = {}
    for x in range(7):
        for z in range(7):
            if math.hypot(x - 3, z - 3) <= 2.6:
                blocks[(x, 0, z)] = "minecraft:basalt"
    for y in range(1, 7):
        blocks[(3, y, 3)] = "minecraft:amethyst_block"
    for ox, oz, h in ((1, 0, 4), (-1, 1, 5), (0, -1, 3), (-1, -1, 2)):
        for y in range(1, h + 1):
            blocks[(3 + ox, y, 3 + oz)] = "minecraft:amethyst_block" if y > 1 else "minecraft:blackstone"
    return (7, 8, 7), blocks
def build_scar_glass_vein():
    """9 x 4 x 5: Glowing cyan/purple stained-glass energy vein seeping through basalt."""
    blocks = {}
    for x in range(9):
        zc = 2 + int(round(math.sin(x * 0.7)))
        for dz in (-1, 0, 1):
            if dz == 0:
                blocks[(x, 0, zc)] = "minecraft:sea_lantern"
                blocks[(x, 1, zc)] = "minecraft:cyan_stained_glass" if x % 2 == 0 else "minecraft:light_blue_stained_glass"
            else:
                blocks[(x, 0, zc + dz)] = "minecraft:basalt"
                blocks[(x, 1, zc + dz)] = "minecraft:tuff"
    return (9, 4, 5), blocks
def build_scar_fissure():
    """11 x 6 x 7: Small jagged basalt & crying-obsidian ground crack with cyan glow."""
    blocks = {}
    for x in range(11):
        zc = 3 + (1 if x in (3, 4, 5) else 0)
        blocks[(x, 0, zc)] = "minecraft:sea_lantern"
        blocks[(x, 1, zc)] = "minecraft:cyan_stained_glass"
        blocks[(x, 2, zc)] = "minecraft:cyan_stained_glass"
        for s in (-1, 1):
            blocks[(x, 1, zc + s)] = "minecraft:blackstone"
            blocks[(x, 2, zc + s)] = "minecraft:basalt"
            if x in (2, 5, 8):
                blocks[(x, 3, zc + s)] = "minecraft:crying_obsidian"
                blocks[(x, 4, zc + s)] = "minecraft:basalt"
    return (11, 6, 7), blocks
def build_scorch_dead_tree(variant=0):
    """9 x 11 x 9: Charred basalt/blackstone dead tree with sparse sculk/ash branches."""
    blocks = {}
    h = 7 if variant == 0 else 9
    for y in range(0, h):
        blocks[(4, y, 4)] = "minecraft:basalt" if y % 2 == 0 else "minecraft:blackstone"
    # Roots
    for ox, oz in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        blocks[(4 + ox, 0, 4 + oz)] = "minecraft:blackstone"
        if (ox + variant) % 2 == 0:
            blocks[(4 + ox, 1, 4 + oz)] = "minecraft:basalt"
    # Dead twisted branches
    branches = [
        [(1, 0, 0), (2, 1, 0), (3, 2, 0)],
        [(-1, 0, 1), (-2, 1, 1), (-2, 2, 2)],
        [(0, 0, -1), (0, 1, -2), (1, 2, -2)],
    ]
    for bi, br in enumerate(branches):
        by = h - 3 + (bi % 2)
        for ox, oy, oz in br:
            blocks[(4 + ox, min(10, by + oy), 4 + oz)] = "minecraft:basalt"
    return (9, 11, 9), blocks
def build_scorch_ash_vent():
    """7 x 6 x 7: Scorched blackstone & sculk fumarole vent with magma core."""
    blocks = {}
    for x in range(7):
        for z in range(7):
            r = math.hypot(x - 3, z - 3)
            if r <= 2.8:
                blocks[(x, 0, z)] = "minecraft:sculk" if r > 1.8 else "minecraft:blackstone"
            if 1.0 <= r <= 2.2:
                blocks[(x, 1, z)] = "minecraft:blackstone"
                if r <= 1.6:
                    blocks[(x, 2, z)] = "minecraft:basalt"
                    blocks[(x, 3, z)] = "minecraft:polished_blackstone"
    blocks[(3, 0, 3)] = "minecraft:magma_block"
    blocks[(3, 1, 3)] = "minecraft:campfire"
    return (7, 6, 7), blocks
# =====================================================================
# 3. UPGRADED LARGER ARENAS (43x43, Lootr Chests, ZERO Precious Blocks!)
# =====================================================================
def build_void_herald_sanctum_v2():
    """43 x 24 x 43: Expanded End Boss Arena — Lootr chests, ZERO precious blocks."""
    SX, SY, SZ = 43, 24, 43
    cx, cz = SX // 2, SZ // 2
    rng = random.Random(2899)
    blocks, loot = {}, {}
    for x in range(SX):
        for z in range(SZ):
            dx, dz = x - cx, z - cz
            r = math.hypot(dx, dz)
            if r > 20.2:
                continue
            depth = max(1, int((20.5 - r) * 0.42))
            for y in range(max(0, 5 - depth), 5):
                blocks[(x, y, z)] = "minecraft:end_stone" if y < 4 else "minecraft:obsidian"
            is_crack = (abs(abs(dx) - abs(dz)) <= 0.9 and 4.0 <= r <= 17.5)
            if is_crack:
                blocks[(x, 4, z)] = "minecraft:sea_lantern"
                blocks[(x, 5, z)] = "minecraft:purple_stained_glass" if int(r) % 2 == 0 else "minecraft:magenta_stained_glass"
            elif 18.2 <= r <= 20.0:
                blocks[(x, 5, z)] = "minecraft:purpur_block"
            elif r <= 4.2:
                blocks[(x, 5, z)] = "minecraft:crying_obsidian"
            else:
                blocks[(x, 5, z)] = rng.choice(["minecraft:end_stone_bricks", "minecraft:end_stone_bricks", "minecraft:obsidian"])
    # 4 Towering Floating Void Monolith Pylons
    for sx in (-12, 12):
        for sz in (-12, 12):
            for ox in (-1, 0, 1):
                for oz in (-1, 0, 1):
                    blocks[(cx + sx + ox, 6, cz + sz + oz)] = "minecraft:crying_obsidian"
            for y in range(9, 22):
                for ox in (-1, 0, 1):
                    for oz in (-1, 0, 1):
                        if abs(ox) + abs(oz) <= 1:
                            if ox == 0 and oz == 0 and 12 <= y <= 17:
                                blocks[(cx + sx, y, cz + sz)] = "minecraft:magenta_stained_glass"
                            else:
                                blocks[(cx + sx + ox, y, cz + sz + oz)] = "minecraft:crying_obsidian" if y in (9, 21) else "minecraft:obsidian"
            blocks[(cx + sx, 14, cz + sz)] = "minecraft:amethyst_block"
    # Broken Perimeter Cover Walls
    for dx_s, dz_s in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        for w in range(-4, 5):
            bx = cx + dx_s * 17 + (w if dx_s == 0 else 0)
            bz = cz + dz_s * 17 + (w if dz_s == 0 else 0)
            h = 5 if abs(w) <= 1 else 3
            for y in range(6, 6 + h):
                blocks[(bx, y, bz)] = "minecraft:purpur_pillar" if abs(w) == 1 else "minecraft:end_stone_bricks"
    blocks[(cx, 6, cz)] = "minecraft:lodestone"
    for lx, lz in ((cx - 15, cz), (cx + 15, cz)):
        blocks[(lx, 6, lz)] = "lootr:lootr_chest"
        loot[(lx, 6, lz)] = "ctccore:chests/void_herald_sanctum"
    return (SX, SY, SZ), blocks, loot
def build_sun_observatory_v2():
    """43 x 24 x 43: Expanded Mercury Solar Arena — copper/terracotta/shroomlight (ZERO gold blocks!), Lootr chests."""
    SX, SY, SZ = 43, 24, 43
    cx, cz = SX // 2, SZ // 2
    blocks, loot = {}, {}
    for x in range(SX):
        for z in range(SZ):
            dx, dz = x - cx, z - cz
            r = math.hypot(dx, dz)
            if r <= 20.2:
                blocks[(x, 0, z)] = "minecraft:blackstone"
                if r <= 4.2:
                    blocks[(x, 1, z)] = "minecraft:magma_block"
                    blocks[(x, 2, z)] = "minecraft:orange_stained_glass"
                elif 10.0 <= r <= 11.2 or 18.2 <= r <= 19.8:
                    blocks[(x, 1, z)] = "minecraft:cut_copper"
                elif abs(dx) <= 1 or abs(dz) <= 1:
                    blocks[(x, 1, z)] = "minecraft:smooth_quartz"
                else:
                    blocks[(x, 1, z)] = "minecraft:polished_blackstone"
    # 8 Tactical Cover Pillars (for dodging Solar Herald's Helios Flare Beam!)
    for i in range(8):
        ang = i * (math.pi / 4.0)
        px, pz = int(round(cx + math.cos(ang) * 13.5)), int(round(cz + math.sin(ang) * 13.5))
        for y in range(2, 9):
            blocks[(px, y, pz)] = "minecraft:cut_copper" if y in (2, 8) else "minecraft:polished_blackstone_bricks"
    # 4 Towering Sweeping Copper/Blackstone Solar-Collector Arcs
    for dx_s, dz_s in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        for step in range(0, 16):
            r = 19.0 - step * 0.85
            y = 2 + int(step * 1.3)
            bx, bz = int(round(cx + dx_s * r)), int(round(cz + dz_s * r))
            for w in (-1, 0, 1):
                ox = w if dx_s == 0 else 0
                oz = w if dz_s == 0 else 0
                blk = "minecraft:shroomlight" if (w == 0 and step >= 12) else (
                    "minecraft:cut_copper" if w == 0 else "minecraft:polished_blackstone"
                )
                blocks[(bx + ox, y, bz + oz)] = blk
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            blocks[(cx + dx, 21, cz + dz)] = "minecraft:yellow_stained_glass"
    blocks[(cx, 21, cz)] = "minecraft:shroomlight"
    blocks[(cx, 2, cz)] = "minecraft:lodestone"
    for lx, lz in ((cx - 16, cz), (cx + 16, cz)):
        blocks[(lx, 2, lz)] = "lootr:lootr_chest"
        loot[(lx, 2, lz)] = "ctccore:chests/sun_observatory"
    return (SX, SY, SZ), blocks, loot
def build_venusian_temple_v2():
    """41 x 22 x 41: Expanded Venusian Temple — gilded_blackstone/cut_copper/ochre_froglight (ZERO gold blocks!), Lootr chests."""
    SX, SY, SZ = 41, 22, 41
    cx, cz = SX // 2, SZ // 2
    blocks, loot = {}, {}
    for x in range(SX):
        for z in range(SZ):
            dx, dz = abs(x - cx), abs(z - cz)
            m = max(dx, dz)
            if m <= 19:
                blocks[(x, 0, z)] = "minecraft:obsidian"
                blocks[(x, 1, z)] = "minecraft:blackstone"
            if m <= 17:
                in_acid = (8 <= m <= 10) and not (dx <= 2 or dz <= 2)
                if in_acid:
                    blocks[(x, 1, z)] = "minecraft:ochre_froglight"
                    blocks[(x, 2, z)] = "minecraft:lime_stained_glass"
                else:
                    blocks[(x, 2, z)] = "minecraft:yellow_terracotta" if (dx == dz or m == 17) else "minecraft:polished_blackstone"
            if m <= 7:
                blocks[(x, 3, z)] = "minecraft:cut_copper" if m == 7 else "minecraft:polished_blackstone_bricks"
    for sx in (-14, 14):
        for sz in (-14, 14):
            for y in range(3, 16):
                for ox in (-1, 0, 1):
                    for oz in (-1, 0, 1):
                        if abs(ox) + abs(oz) <= 1 or y <= 6:
                            blk = "minecraft:cut_copper" if y in (7, 13) else "minecraft:polished_blackstone_bricks"
                            blocks[(cx + sx + ox, y, cz + sz + oz)] = blk
            blocks[(cx + sx, 16, cz + sz)] = "minecraft:verdant_froglight"
            for y in (17, 18):
                blocks[(cx + sx, y, cz + sz)] = "minecraft:lime_stained_glass"
    for px, pz in ((-6, -6), (6, -6), (-6, 6), (6, 6)):
        for y in range(4, 14):
            blocks[(cx + px, y, cz + pz)] = "minecraft:cut_copper" if y in (4, 13) else "minecraft:obsidian"
    for x in range(cx - 7, cx + 8):
        for z in range(cz - 7, cz + 8):
            if max(abs(x - cx), abs(z - cz)) == 7:
                blocks[(x, 14, z)] = "minecraft:yellow_terracotta"
    blocks[(cx, 3, cz)] = "minecraft:lodestone"
    for lx, lz in ((cx - 12, cz), (cx + 12, cz)):
        blocks[(lx, 3, lz)] = "lootr:lootr_chest"
        loot[(lx, 3, lz)] = "ctccore:chests/venusian_temple"
    return (SX, SY, SZ), blocks, loot
def build_lunar_research_outpost_v2():
    """41 x 19 x 41: Expanded Moon Research Dome — smooth_quartz/tuff/cyan glass (ZERO precious blocks!), Lootr chests."""
    SX, SY, SZ = 41, 19, 41
    cx, cz = SX // 2, SZ // 2
    blocks, loot = {}, {}
    for x in range(SX):
        for z in range(SZ):
            dx, dz = x - cx, z - cz
            r = math.hypot(dx, dz)
            if r <= 19.5:
                blocks[(x, 0, z)] = "minecraft:polished_deepslate"
                if r <= 18.2:
                    if 6.8 <= r <= 7.8 or 14.2 <= r <= 15.2:
                        blocks[(x, 1, z)] = "minecraft:light_blue_stained_glass"
                        blocks[(x, 0, z)] = "minecraft:sea_lantern"
                    elif (x + z) % 2 == 0:
                        blocks[(x, 1, z)] = "minecraft:smooth_quartz"
                    else:
                        blocks[(x, 1, z)] = "minecraft:polished_tuff"
                else:
                    blocks[(x, 1, z)] = "minecraft:polished_deepslate"
            if 16.8 <= r <= 18.4:
                is_gate = (abs(dx) <= 3 or abs(dz) <= 3)
                for y in range(2, 11):
                    if is_gate and y <= 6:
                        continue
                    if y in (4, 5, 6) and not is_gate:
                        blocks[(x, y, z)] = "minecraft:cyan_stained_glass"
                    elif y == 10:
                        blocks[(x, y, z)] = "minecraft:polished_deepslate"
                    else:
                        blocks[(x, y, z)] = "minecraft:smooth_quartz" if (x + z) % 3 else "minecraft:tuff_bricks"
            if 11.5 <= r <= 17.0:
                dome_y = int(10 + math.sqrt(max(0.0, 18.8**2 - r**2)) * 0.45)
                if 11 <= dome_y <= 16:
                    blocks[(x, dome_y, z)] = "minecraft:cyan_stained_glass" if int(r) % 2 == 0 else "minecraft:smooth_quartz"
    for px, pz in ((-8, -8), (8, -8), (-8, 8), (8, 8)):
        for y in range(2, 10):
            blocks[(cx + px, y, cz + pz)] = "minecraft:sea_lantern" if y in (4, 8) else "minecraft:polished_deepslate"
    for rx in (-14, 14):
        for y in range(11, 17):
            blocks[(cx + rx, y, cz)] = "minecraft:iron_bars"
        blocks[(cx + rx, 17, cz)] = "minecraft:sea_lantern"
    for dx in range(-1, 2):
        for dz in range(-1, 2):
            blocks[(cx + dx, 2, cz + dz)] = "minecraft:blue_terracotta"
    blocks[(cx, 2, cz)] = "minecraft:lodestone"
    for lx, lz in ((cx - 13, cz), (cx + 13, cz)):
        blocks[(lx, 2, lz)] = "lootr:lootr_chest"
        loot[(lx, 2, lz)] = "ctccore:chests/lunar_research_outpost"
    return (SX, SY, SZ), blocks, loot
def build_mars_crashed_rocket_v2():
    """43 x 20 x 35: Expanded Mars Crashed Rocket Crater — Lootr chests, ZERO precious blocks."""
    SX, SY, SZ = 43, 20, 35
    cx, cz = SX // 2, SZ // 2
    rng = random.Random(2877)
    blocks, loot = {}, {}
    for x in range(SX):
        for z in range(SZ):
            dx, dz = x - cx, z - cz
            r = math.hypot(dx * 0.85, dz)
            if r > 17.2:
                continue
            rim = max(0, int((r - 12.2) * 0.9))
            for y in range(0, 3 + rim):
                if y == 2 + rim:
                    if r < 7.5 and rng.random() < 0.2:
                        blocks[(x, y, z)] = "minecraft:magma_block"
                    elif rng.random() < 0.35:
                        blocks[(x, y, z)] = "minecraft:terracotta"
                    else:
                        blocks[(x, y, z)] = "minecraft:red_sandstone"
                else:
                    blocks[(x, y, z)] = "minecraft:red_sandstone"
    # Larger Crashed Rocket Fuselage (smooth_quartz + copper + orange_terracotta)
    for t in range(-13, 14):
        fx = cx + t
        fy = int(7.5 + t * 0.42)
        fz = cz - 3
        rad = 3.8 if t < 7 else max(1.4, 3.8 - (t - 7) * 0.45)
        for dy in range(-5, 6):
            for dz in range(-5, 6):
                d = math.hypot(dy, dz)
                if rad - 1.1 <= d <= rad:
                    if t in (-13, -12):
                        blk = "minecraft:copper_block"
                    elif t % 4 == 0:
                        blk = "minecraft:orange_terracotta"
                    elif dz == 0 and dy > 0 and t % 3 == 0:
                        blk = "minecraft:orange_stained_glass"
                    else:
                        blk = "minecraft:smooth_quartz"
                    blocks[(fx, fy + dy, fz + dz)] = blk
                elif d < rad - 1.1 and t == -13:
                    blocks[(fx, fy + dy, fz + dz)] = "minecraft:shroomlight"
    for px, pz in ((-9, 8), (8, 9), (12, -7)):
        for y in range(3, 7):
            blocks[(cx + px, y, cz + pz)] = "minecraft:cut_copper" if y == 6 else "minecraft:polished_blackstone"
    blocks[(cx, 2, cz + 6)] = "minecraft:lodestone"
    for lx, lz in ((cx - 7, cz + 9), (cx + 8, cz + 8)):
        blocks[(lx, 3, lz)] = "lootr:lootr_chest"
        loot[(lx, 3, lz)] = "ctccore:chests/mars_crashed_rocket"
    return (SX, SY, SZ), blocks, loot
# =====================================================================
# Isometric Renderer for Assembled Dual-Side Wall Hero Preview!
# =====================================================================
def save_geo(name, mb, bones, anims, bounds=(4.5, 4.5, 1.8), geo_sub="entity"):
    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": f"geometry.{name}",
                "texture_width": mb.tex_w,
                "texture_height": mb.tex_h,
                "visible_bounds_width": bounds[0],
                "visible_bounds_height": bounds[1],
                "visible_bounds_offset": [0, bounds[2], 0],
            },
            "bones": bones,
        }],
    }
    with open(os.path.join(ASSETS_ROOT, "geo", geo_sub, f"{name}.geo.json"), "w") as f:
        json.dump(geo, f, indent=2)
    with open(os.path.join(ASSETS_ROOT, "animations", geo_sub, f"{name}.animation.json"), "w") as f:
        json.dump(anims, f, indent=2)
    mb.img.save(os.path.join(ASSETS_ROOT, "textures", geo_sub, f"{name}.png"))
    mb.glow.save(os.path.join(ASSETS_ROOT, "textures", geo_sub, f"{name}_glowmask.png"))
    y_used = mb.cur_y + mb.row_h
    cubes = sum(len(b["cubes"]) for b in bones)
    print(f"[GEO OK] {name:22s} | cubes={cubes:2d} | bones={len(bones):2d} | atlas={y_used:3d}/{mb.tex_h}")
    return bones, mb.img, mb.glow
# =====================================================================
# 1. SEISMIC DRILL (3x3x4 Visual Block Entity = 48x64x48 px, 128x128 UV)
#    Required bones: base, drill_head, pistons, shaft_left, shaft_right, exhaust
#    Required anims: idle, running, overheat, success
# =====================================================================
def build_seismic_drill():
    pal = {
        '.': (0, 0, 0, 0),
        'U': (22, 24, 28, 255),
        'D': (46, 50, 58, 255),
        'S': (74, 80, 92, 255),
        'M': (116, 122, 136, 255),
        'b': (112, 82, 32, 255),
        'B': (182, 140, 56, 255),
        'Y': (230, 192, 92, 255),
        'c': (122, 66, 40, 255),
        'C': (192, 108, 68, 255),
        'G': (72, 242, 198, 255),    # Seismic cyan-emerald energy glow
        'W': (220, 255, 246, 255),   # White-cyan core
        'O': (255, 118, 28, 255),    # Overheat amber accent
    }
    mb = HDModelBuilder(pal, 256, 256)
    GL = "GWO"
    p_st = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'D','S','U','U',rivets='M',noise=('U','S'))
    p_mt = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'S','M','D','U',rivets='Y',noise=('D','M'))
    p_br = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'B','Y','b','U',rivets='Y',noise=('b','Y'))
    p_cu = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'C','Y','c','U',stripes='c')
    p_gl = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'G','W','D','G',noise=('W','G'),glow_chars=GL)
    p_ov = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'O','W','c','O',glow_chars=GL)
    bones = [
        {"name": "root", "pivot": [0, 0, 0], "cubes": []},
        # Heavy 3x3 Create Brass & Iron Anchor Frame (48x64x48 px -> -22..+22, y=0..62)
        {"name": "base", "parent": "root", "pivot": [0, 0, 0], "cubes": [
            # 4 Corner heavy outrigger feet spanning 3x3 blocks!
            mb.cube([-22, 0, -22], [10, 6, 10], painters={"all": p_st}),
            mb.cube([ 12, 0, -22], [10, 6, 10], painters={"all": p_st}),
            mb.cube([-22, 0,  12], [10, 6, 10], painters={"all": p_st}),
            mb.cube([ 12, 0,  12], [10, 6, 10], painters={"all": p_st}),
            # 4 Towering Steel/Brass Derrick Legs converging upward
            mb.cube([-19, 6, -19], [5, 42, 5], painters={"all": p_br}),
            mb.cube([ 14, 6, -19], [5, 42, 5], painters={"all": p_br}),
            mb.cube([-19, 6,  14], [5, 42, 5], painters={"all": p_br}),
            mb.cube([ 14, 6,  14], [5, 42, 5], painters={"all": p_br}),
            # Upper Gearbox Collar & Power Ring (y=44..56)
            mb.cube([-18, 44, -18], [36, 10, 36], painters={"all": p_st}),
            mb.cube([-14, 54, -14], [28, 6, 28], painters={"all": p_br}),
            # Glowing Seismic Telemetry Core Panels on front/back
            mb.cube([-6, 46, -18.6], [12, 6, 1], painters={"all": p_gl}, glow_chars=GL),
            mb.cube([-6, 46,  17.6], [12, 6, 1], painters={"all": p_gl}, glow_chars=GL),
            # Mid-height Cross Braces
            mb.cube([-16, 22, -18], [32, 4, 3], painters={"all": p_mt}),
            mb.cube([-16, 22,  15], [32, 4, 3], painters={"all": p_mt}),
        ]},
        # Rotating Multi-Stage Industrial Drill Head plunging into the Anomaly Core (y=0..42)
        {"name": "drill_head", "parent": "root", "pivot": [0, 22, 0], "cubes": [
            mb.cube([-5, 22, -5], [10, 22, 10], painters={"all": p_mt}),
            mb.cube([-8, 14, -8], [16, 10, 16], painters={"all": p_br}),
            mb.cube([-6,  7, -6], [12,  7, 12], painters={"all": p_mt}),
            mb.cube([-4,  2, -4], [ 8,  5,  8], painters={"all": p_br}),
            mb.cube([-2,  0, -2], [ 4,  3,  4], painters={"all": p_gl}, glow_chars=GL),
        ]},
        # Vertical Reciprocating Copper Hydraulic Pistons (pump up/down during running!)
        {"name": "pistons", "parent": "root", "pivot": [0, 32, 0], "cubes": [
            mb.cube([-12, 24, -12], [4, 18, 4], painters={"all": p_cu}),
            mb.cube([  8, 24, -12], [4, 18, 4], painters={"all": p_cu}),
            mb.cube([-12, 24,   8], [4, 18, 4], painters={"all": p_cu}),
            mb.cube([  8, 24,   8], [4, 18, 4], painters={"all": p_cu}),
        ]},
        # Create Rotation Output Shafts (left/right along X axis at y=49, spin by RPM!)
        {"name": "shaft_left", "parent": "root", "pivot": [21, 49, 0], "cubes": [
            mb.cube([18, 46, -3], [6, 6, 6], painters={"all": p_mt}),
            mb.cube([22, 47, -2], [4, 4, 4], painters={"all": p_br}),
        ]},
        {"name": "shaft_right", "parent": "root", "pivot": [-21, 49, 0], "cubes": [
            mb.cube([-24, 46, -3], [6, 6, 6], painters={"all": p_mt}),
            mb.cube([-26, 47, -2], [4, 4, 4], painters={"all": p_br}),
        ]},
        # Top Exhaust Smokestack (Claude spawns smoke/spark particles from this bone's world pos!)
        {"name": "exhaust", "parent": "root", "pivot": [0, 62, 0], "cubes": [
            mb.cube([-4, 58, -4], [8, 6, 8], painters={"all": p_st}),
            mb.cube([-3, 62, -3], [6, 2, 6], painters={"all": p_ov}, glow_chars=GL),
        ]},
    ]
    anims = {
        "format_version": "1.8.0",
        "animations": {
            "animation.seismic_drill.idle": {
                "loop": True, "animation_length": 2.4,
                "bones": {
                    "drill_head": {"rotation": {"0.0": [0, 0, 0], "2.4": [0, 180, 0]}},
                    "pistons": {"position": {"0.0": [0, 0, 0], "1.2": [0, 1.5, 0], "2.4": [0, 0, 0]}},
                },
            },
            "animation.seismic_drill.running": {
                "loop": True, "animation_length": 0.6,
                "bones": {
                    "drill_head": {"rotation": {"0.0": [0, 0, 0], "0.6": [0, 360, 0]},
                                   "position": {"0.0": [0, 0, 0], "0.3": [0, -2.5, 0], "0.6": [0, 0, 0]}},
                    "pistons": {"position": {"0.0": [0, 0, 0], "0.3": [0, -6.0, 0], "0.6": [0, 0, 0]}},
                    "shaft_left": {"rotation": {"0.0": [0, 0, 0], "0.6": [360, 0, 0]}},
                    "shaft_right": {"rotation": {"0.0": [0, 0, 0], "0.6": [-360, 0, 0]}},
                },
            },
            "animation.seismic_drill.overheat": {
                "loop": True, "animation_length": 0.4,
                "bones": {
                    "root": {"rotation": {"0.0": [0, 0, 0], "0.1": [1.5, 0, -1.5], "0.2": [-1.5, 0, 1.5], "0.4": [0, 0, 0]}},
                    "drill_head": {"rotation": {"0.0": [0, 0, 0], "0.2": [0, 45, 0], "0.4": [0, 10, 0]}},
                    "exhaust": {"scale": {"0.0": [1, 1, 1], "0.2": [1.15, 1.25, 1.15], "0.4": [1, 1, 1]}},
                },
            },
            "animation.seismic_drill.success": {
                "loop": False, "animation_length": 1.6,
                "bones": {
                    "drill_head": {"position": {"0.0": [0, 0, 0], "0.8": [0, 8, 0], "1.6": [0, 6, 0]},
                                   "rotation": {"0.0": [0, 0, 0], "1.6": [0, 720, 0]}},
                    "pistons": {"position": {"0.0": [0, 0, 0], "0.8": [0, 4, 0], "1.6": [0, 0, 0]}},
                },
            },
        },
    }
    return save_geo("seismic_drill", mb, bones, anims, bounds=(4.0, 4.5, 2.0), geo_sub="block")
# =====================================================================
# 2. RIFT TROPHY (Display Block < 1 block, 6 Dimensional Textures!)
# =====================================================================
DIM_THEMES = {
    "wilds":   ((46, 184, 72, 255),  (112, 246, 134, 255), (220, 255, 224, 255)),
    "moon":    ((68, 128, 226, 255), (159, 196, 255, 255), (235, 246, 255, 255)),
    "mars":    ((192, 68, 34, 255),  (232, 104, 60, 255),  (255, 212, 168, 255)),
    "venus":   ((108, 184, 34, 255), (155, 224, 74, 255),  (236, 255, 192, 255)),
    "mercury": ((224, 128, 24, 255), (255, 178, 58, 255),  (255, 244, 196, 255)),
    "end":     ((112, 42, 206, 255), (154, 92, 255, 255),  (236, 212, 255, 255)),
}
def build_rift_trophies():
    """Shared GeckoLib model `rift_trophy.geo.json` (<1 block tall) + 6 dimensional textures + glowmasks."""
    first_res = None
    for dim, (c_dk, c_md, c_hi) in DIM_THEMES.items():
        pal = {
            '.': (0, 0, 0, 0),
            'U': (22, 24, 30, 255),
            'D': (48, 52, 62, 255),
            'S': (86, 92, 104, 255),
            'b': (122, 92, 38, 255),
            'B': (196, 154, 66, 255),
            'Y': (236, 204, 108, 255),
            '1': c_dk, '2': c_md, '3': c_hi,
        }
        mb = HDModelBuilder(pal, 64, 64)
        GL = "23"
        p_st = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'D','S','U','U',rivets='S')
        p_br = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'B','Y','b','U')
        p_cr = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'2','3','1','2',noise=('3','1'),glow_chars=GL)
        bones = [
            {"name": "root", "pivot": [0, 0, 0], "cubes": []},
            {"name": "pedestal", "parent": "root", "pivot": [0, 0, 0], "cubes": [
                mb.cube([-5, 0, -5], [10, 2, 10], painters={"all": p_st}),
                mb.cube([-4, 2, -4], [8, 1.5, 8], painters={"all": p_br}),
                mb.cube([-2.5, 3.5, -2.5], [5, 1.5, 5], painters={"all": p_st}),
            ]},
            {"name": "crystal", "parent": "root", "pivot": [0, 9.5, 0], "cubes": [
                mb.cube([-2.2, 6.5, -2.2], [4.4, 6.0, 4.4], rot=[0, 45, 0], painters={"all": p_cr}, glow_chars=GL),
                mb.cube([-1.2, 12.2, -1.2], [2.4, 2.2, 2.4], rot=[0, 45, 0], painters={"all": p_cr}, glow_chars=GL),
                mb.cube([-1.2, 5.0, -1.2], [2.4, 1.8, 2.4], rot=[0, 45, 0], painters={"all": p_cr}, glow_chars=GL),
            ]},
            {"name": "ring", "parent": "root", "pivot": [0, 9.5, 0], "cubes": [
                mb.cube([-4.2, 9.0, -0.8], [1.2, 1.2, 1.6], painters={"all": p_br}),
                mb.cube([ 3.0, 9.0, -0.8], [1.2, 1.2, 1.6], painters={"all": p_br}),
                mb.cube([-0.8, 9.0, -4.2], [1.6, 1.2, 1.2], painters={"all": p_br}),
                mb.cube([-0.8, 9.0,  3.0], [1.6, 1.2, 1.2], painters={"all": p_br}),
            ]},
        ]
        anims = {
            "format_version": "1.8.0",
            "animations": {
                "animation.rift_trophy.idle": {
                    "loop": True, "animation_length": 4.0,
                    "bones": {
                        "crystal": {
                            "rotation": {"0.0": [0, 0, 0], "4.0": [0, 360, 0]},
                            "position": {"0.0": [0, 0, 0], "2.0": [0, 1.2, 0], "4.0": [0, 0, 0]},
                        },
                        "ring": {"rotation": {"0.0": [0, 0, 0], "4.0": [0, -360, 0]}},
                    },
                }
            },
        }
        if dim == "wilds":
            first_res = save_geo("rift_trophy", mb, bones, anims, bounds=(1.0, 1.2, 0.5), geo_sub="block")
        mb.img.save(os.path.join(ASSETS_ROOT, "textures", "block", f"rift_trophy_{dim}.png"))
        mb.glow.save(os.path.join(ASSETS_ROOT, "textures", "block", f"rift_trophy_{dim}_glowmask.png"))
    print("[GEO OK] rift_trophy x6 variants saved (wilds/moon/mars/venus/mercury/end)")
    return first_res
# =====================================================================
# 3. LEVIATHAN VOIDSTEEL BATTLE AXE (throw, spin, return, catch + display JSON)
# =====================================================================
def build_leviathan_voidsteel_axe():
    pal = {
        '.': (0, 0, 0, 0),
        'U': (14, 10, 24, 255),
        'D': (30, 22, 50, 255),
        'S': (52, 40, 84, 255),
        'M': (84, 66, 132, 255),
        'L': (136, 112, 192, 255),
        'p': (126, 38, 198, 255),
        'P': (176, 86, 255, 255),
        'W': (242, 210, 255, 255),
    }
    mb = HDModelBuilder(pal, 128, 128)
    GL = "PW"
    p_vs = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'M','L','D','U',rivets='L',noise=('S','L'))
    p_dk = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'D','S','U','U')
    p_gl = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'P','W','p','P',glow_chars=GL)
    bones = [
        {"name": "root", "pivot": [0, 12, 0], "cubes": []},
        {"name": "axe", "parent": "root", "pivot": [0, 14, 0], "cubes": [
            # Dark pommel + wrapped haft
            mb.cube([-1.4, 0, -1.4], [2.8, 3.0, 2.8], painters={"all": p_dk}),
            mb.cube([-1.0, 3, -1.0], [2.0, 24.0, 2.0], painters={"all": p_dk}),
            mb.cube([-1.3, 18, -1.3], [2.6, 2.2, 2.6], painters={"all": p_vs}),
            # Heavy Bearded Leviathan Axe Head + Glowing Void Rune Core
            mb.cube([-1.8, 20, -3.5], [3.6, 7.0, 7.0], painters={"all": p_vs}),
            mb.cube([-1.1, 21.5, -2.0], [2.2, 4.0, 4.0], painters={"all": p_gl}, glow_chars=GL),
            # Front sweeping broad blade (-Z)
            mb.cube([-0.9, 18.5, -9.5], [1.8, 10.5, 6.2], painters={"all": p_vs}),
            mb.cube([-0.6, 17.5, -11.2], [1.2, 12.2, 2.0], painters={"all": p_gl}, glow_chars=GL),
            # Rear counter-spike (+Z)
            mb.cube([-0.9, 21.5, 3.5], [1.8, 4.0, 5.2], painters={"all": p_vs}),
            mb.cube([-0.6, 22.5, 8.5], [1.2, 2.2, 2.4], painters={"all": p_gl}, glow_chars=GL),
            # Top crown finial
            mb.cube([-1.0, 27.0, -1.2], [2.0, 3.2, 2.4], painters={"all": p_vs}),
        ]},
    ]
    anims = {
        "format_version": "1.8.0",
        "animations": {
            "animation.voidsteel_battle_axe.idle": {
                "loop": True, "animation_length": 2.0,
                "bones": {"axe": {"position": {"0.0": [0, 0, 0], "1.0": [0, 0.3, 0], "2.0": [0, 0, 0]}}},
            },
            "animation.voidsteel_battle_axe.throw": {
                "loop": False, "animation_length": 0.35,
                "bones": {"axe": {"rotation": {"0.0": [0, 0, 0], "0.15": [-55, 0, 0], "0.35": [75, 0, 0]}}},
            },
            "animation.voidsteel_battle_axe.spin": {
                "loop": True, "animation_length": 0.32,
                "bones": {"axe": {"rotation": {"0.0": [0, 0, 0], "0.32": [360, 0, 0]}}},
            },
            "animation.voidsteel_battle_axe.return": {
                "loop": True, "animation_length": 0.28,
                "bones": {"axe": {"rotation": {"0.0": [0, 0, 0], "0.28": [-360, 0, 0]}}},
            },
            "animation.voidsteel_battle_axe.catch": {
                "loop": False, "animation_length": 0.3,
                "bones": {"axe": {
                    "rotation": {"0.0": [-35, 0, 12], "0.14": [14, 0, -4], "0.3": [0, 0, 0]},
                    "position": {"0.0": [0, 2.5, -3.0], "0.3": [0, 0, 0]},
                }},
            },
        },
    }
    # Also write display transform JSON for first-person & third-person!
    display_json = {
        "parent": "builtin/entity",
        "display": {
            "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, -2.5, 1.0], "scale": [1.05, 1.05, 1.05]},
            "thirdperson_lefthand":  {"rotation": [0, 0, 0], "translation": [0, -2.5, 1.0], "scale": [1.05, 1.05, 1.05]},
            "firstperson_righthand": {"rotation": [-12, 8, -4], "translation": [2.0, -1.0, -1.5], "scale": [0.85, 0.85, 0.85]},
            "firstperson_lefthand":  {"rotation": [-12, 8, -4], "translation": [2.0, -1.0, -1.5], "scale": [0.85, 0.85, 0.85]},
            "gui": {"rotation": [30, 45, 0], "translation": [0, -1.5, 0], "scale": [0.72, 0.72, 0.72]},
            "ground": {"rotation": [0, 0, 45], "translation": [0, 2.5, 0], "scale": [0.65, 0.65, 0.65]},
        },
    }
    with open(os.path.join(ASSETS_ROOT, "models", "item", "voidsteel_battle_axe.json"), "w") as f:
        json.dump(display_json, f, indent=2)
    return save_geo("voidsteel_battle_axe", mb, bones, anims, bounds=(2.0, 2.5, 1.0), geo_sub="item")
# =====================================================================
# 4. NEW CHIP IMPLANTS: chip_quadruped_large (Ravager/Hoglin) + chip_cube_core (Slime/Magma Cube)
# =====================================================================
def build_extra_chip_implants():
    pal = {
        '.': (0, 0, 0, 0),
        'U': (18, 20, 26, 255),
        'D': (42, 46, 56, 255),
        'S': (78, 84, 98, 255),
        'T': (255, 255, 255, 255),   # Tint1 white mask!
    }
    # A. Large Quadruped Back Saddle Implant (Ravager / Hoglin: sits HIGH at y=28..34 on Ravager's back!)
    mb1 = HDModelBuilder(pal, 64, 64)
    p_mt = lambda u,v,w,h: mb1.paint_plate(u,v,w,h,'D','S','U','U',rivets='S')
    p_t1 = lambda u,v,w,h: mb1.paint_plate(u,v,w,h,'T','T','T','T',glow_chars='T')
    bones_q = [
        {"name": "root", "pivot": [0, 0, 0], "cubes": []},
        {"name": "body", "parent": "root", "pivot": [0, 24, 0], "cubes": [
            # Heavy saddle-mount chip chassis sitting ON TOP of Ravager/Hoglin back (y=+10 above body pivot!)
            mb.cube([-7, 30, -5], [14, 3.5, 12], painters={"all": p_mt}) if False else
            mb1.cube([-7, 30, -5], [14, 3.5, 12], painters={"all": p_mt}),
            mb1.cube([-4.5, 33.2, -3], [9, 2.0, 7], painters={"all": p_t1}, glow_chars="T"),
            mb1.cube([-8.5, 29, -2], [2.0, 5.5, 5], painters={"all": p_mt}),
            mb1.cube([ 6.5, 29, -2], [2.0, 5.5, 5], painters={"all": p_mt}),
            mb1.cube([-1.0, 35, 3.0], [2.0, 6.0, 2.0], painters={"all": p_mt}),
            mb1.cube([-1.5, 40.5, 2.5], [3.0, 2.2, 3.0], painters={"all": p_t1}, glow_chars="T"),
        ]},
    ]
    anims_q = {"format_version": "1.8.0", "animations": {
        "animation.chip_quadruped_large.idle": {"loop": True, "animation_length": 2.0, "bones": {}}
    }}
    save_geo("chip_quadruped_large", mb1, bones_q, anims_q, bounds=(2.5, 3.0, 1.5))
    mb1.glow.save(os.path.join(ASSETS_ROOT, "textures", "entity", "chip_quadruped_large_tint1.png"))
    # B. Slime / Magma Cube Embedded Floating Core (`chip_cube_core`)
    mb2 = HDModelBuilder(pal, 64, 64)
    p_m2 = lambda u,v,w,h: mb2.paint_plate(u,v,w,h,'D','S','U','U')
    p_t2 = lambda u,v,w,h: mb2.paint_plate(u,v,w,h,'T','T','T','T',glow_chars='T')
    bones_c = [
        {"name": "root", "pivot": [0, 8, 0], "cubes": []},
        {"name": "core", "parent": "root", "pivot": [0, 8, 0], "cubes": [
            mb2.cube([-3.5, 4.5, -3.5], [7, 7, 7], painters={"all": p_m2}),
            mb2.cube([-2.5, 5.5, -4.0], [5, 5, 8], painters={"all": p_t2}, glow_chars="T"),
            mb2.cube([-4.0, 5.5, -2.5], [8, 5, 5], painters={"all": p_t2}, glow_chars="T"),
        ]},
    ]
    anims_c = {"format_version": "1.8.0", "animations": {
        "animation.chip_cube_core.idle": {
            "loop": True, "animation_length": 3.0,
            "bones": {"core": {"rotation": {"0.0": [0, 0, 0], "3.0": [360, 360, 0]}}},
        }
    }}
    save_geo("chip_cube_core", mb2, bones_c, anims_c, bounds=(1.5, 1.5, 0.8))
    mb2.glow.save(os.path.join(ASSETS_ROOT, "textures", "entity", "chip_cube_core_tint1.png"))
# =====================================================================
# 5. WITHER CTC (Ember #FF6A2B + Acid #9BE04A + Phase-2 Kinetic #6FE3C9!)
# =====================================================================
def build_wither_ctc():
    pal = {
        '.': (0, 0, 0, 0),
        'U': (14, 14, 18, 255),      # Wither charcoal
        'D': (32, 32, 40, 255),      # Wither bone dark
        'S': (58, 58, 70, 255),      # Wither bone mid
        'M': (92, 92, 108, 255),     # Wither highlight
        'E': (255, 106, 43, 255),    # Ember chip #FF6A2B
        'e': (184, 56, 16, 255),
        'A': (155, 224, 74, 255),    # Acid chip #9BE04A
        'a': (82, 148, 28, 255),
        'K': (111, 227, 201, 255),   # Phase 2 Kinetic chip #6FE3C9!
        'W': (246, 255, 248, 255),
    }
    mb = HDModelBuilder(pal, 256, 256)
    GL = "EAKW"
    p_wb = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'D','S','U','U',noise=('U','M'))
    p_em = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'E','W','e','E',glow_chars=GL)
    p_ac = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'A','W','a','A',glow_chars=GL)
    p_ki = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'K','W','S','K',glow_chars=GL)
    FACE_C = ["DDDDDDDD", "DDUUUUDD", "DUWUUWUD", "DUUUUUUD", "DDUUUUDD", "DSSSSSSD"]
    FACE_E = ["DDDDDDDD", "DDUUUUDD", "DUEUUEUD", "DUUUUUUD", "DDUUUUDD", "DSSSSSSD"]
    FACE_A = ["DDDDDDDD", "DDUUUUDD", "DUAUUAUD", "DUUUUUUD", "DDUUUUDD", "DSSSSSSD"]
    bones = [
        {"name": "root", "pivot": [0, 24, 0], "cubes": []},
        # Ribcage Spine + Dual-Chip Reactor Core
        {"name": "body", "parent": "root", "pivot": [0, 24, 0], "cubes": [
            mb.cube([-10, 28, -3], [20, 4.5, 6], painters={"all": p_wb}),  # broad shoulders
            mb.cube([-2.5, 10, -2.5], [5, 20, 5], painters={"all": p_wb}), # vertical spine
            # 3 pairs of protruding Wither ribs
            mb.cube([-7, 22, -3.2], [14, 2.2, 6.4], painters={"all": p_wb}),
            mb.cube([-6, 17, -3.0], [12, 2.2, 6.0], painters={"all": p_wb}),
            mb.cube([-5, 12, -2.8], [10, 2.2, 5.6], painters={"all": p_wb}),
            # Dual-Chip Implant Harness on chest (Ember left + Acid right)
            mb.cube([-4.2, 18.5, -4.0], [4.0, 7.5, 1.5], painters={"all": p_em}, glow_chars=GL),
            mb.cube([ 0.2, 18.5, -4.0], [4.0, 7.5, 1.5], painters={"all": p_ac}, glow_chars=GL),
            # Tail spine
            mb.cube([-2.0, 3, -1.5], [4, 8, 4], rot=[20, 0, 0], painters={"all": p_wb}),
        ]},
        # 3 Chip-Augmented Heads
        {"name": "head_center", "parent": "body", "pivot": [0, 33, 0], "cubes": [
            mb.cube([-4.5, 33, -4.5], [9, 9, 9], grids={"north": FACE_C}, painters={"all": p_wb}, glow_chars=GL),
            mb.cube([-5.0, 40.5, -5.0], [10, 2.2, 10], painters={"all": p_wb}),  # iron crown band
            mb.cube([-4.8, 41.2, -5.4], [4.2, 1.8, 1.2], painters={"all": p_em}, glow_chars=GL),
            mb.cube([ 0.6, 41.2, -5.4], [4.2, 1.8, 1.2], painters={"all": p_ac}, glow_chars=GL),
        ]},
        {"name": "head_left", "parent": "body", "pivot": [-11, 31, 0], "cubes": [
            mb.cube([-14.5, 29, -3.5], [7, 7, 7], grids={"north": FACE_E}, painters={"all": p_wb}, glow_chars=GL),
            mb.cube([-15.0, 34.5, -4.0], [8, 1.8, 8], painters={"all": p_em}, glow_chars=GL),  # Ember visor
        ]},
        {"name": "head_right", "parent": "body", "pivot": [11, 31, 0], "cubes": [
            mb.cube([7.5, 29, -3.5], [7, 7, 7], grids={"north": FACE_A}, painters={"all": p_wb}, glow_chars=GL),
            mb.cube([7.0, 34.5, -4.0], [8, 1.8, 8], painters={"all": p_ac}, glow_chars=GL),    # Acid visor
        ]},
        # Phase 2 Toggleable Bone: 3rd Chip Kinetic (#6FE3C9) Halo & Spine Stabilizers!
        {"name": "phase2_kinetic_implant", "parent": "body", "pivot": [0, 31, 6.5], "cubes": [
            mb.cube([-13, 35, 5.5], [3, 8, 1.8], painters={"all": p_ki}, glow_chars=GL),
            mb.cube([ 10, 35, 5.5], [3, 8, 1.8], painters={"all": p_ki}, glow_chars=GL),
            mb.cube([-3, 44, 5.5], [6, 2.5, 1.8], painters={"all": p_ki}, glow_chars=GL),
            mb.cube([-1.5, 20, -4.8], [3, 4.5, 1.2], painters={"all": p_ki}, glow_chars=GL),
        ]},
    ]
    anims = {
        "format_version": "1.8.0",
        "animations": {
            "animation.wither_ctc.idle": {"loop": True, "animation_length": 2.4, "bones": {
                "root": {"position": {"0.0": [0, 0, 0], "1.2": [0, 2.5, 0], "2.4": [0, 0, 0]}},
                "phase2_kinetic_implant": {"rotation": {"0.0": [0, 0, 0], "2.4": [0, 0, 360]}},
            }},
            "animation.wither_ctc.attack_skull": {"loop": False, "animation_length": 0.6, "bones": {
                "head_center": {"rotation": {"0.0": [0, 0, 0], "0.2": [-18, 0, 0], "0.6": [0, 0, 0]}},
            }},
            "animation.wither_ctc.attack_special_2": {"loop": False, "animation_length": 1.4, "bones": {
                "head_left": {"rotation": {"0.0": [0, 0, 0], "0.5": [-30, -25, 0], "1.4": [0, 0, 0]}},
                "head_right": {"rotation": {"0.0": [0, 0, 0], "0.5": [-30, 25, 0], "1.4": [0, 0, 0]}},
            }},
            "animation.wither_ctc.attack_special_3": {"loop": False, "animation_length": 1.6, "bones": {
                "body": {"rotation": {"0.0": [0, 0, 0], "0.6": [-22, 0, 0], "1.1": [28, 0, 0], "1.6": [0, 0, 0]}},
            }},
            "animation.wither_ctc.phase_change": {"loop": False, "animation_length": 2.2, "bones": {
                "root": {"position": {"0.0": [0, 0, 0], "1.0": [0, 10, 0], "2.2": [0, 2, 0]}},
                "phase2_kinetic_implant": {"scale": {"0.0": [0.1, 0.1, 0.1], "1.2": [1.3, 1.3, 1.3], "2.2": [1, 1, 1]}},
            }},
            "animation.wither_ctc.death": {"loop": False, "animation_length": 1.8, "bones": {
                "root": {"rotation": {"0.0": [0, 0, 0], "1.8": [0, 720, 0]}, "scale": {"0.0": [1, 1, 1], "1.8": [0.1, 0.1, 0.1]}},
            }},
        },
    }
    return save_geo("wither_ctc", mb, bones, anims, bounds=(4.5, 4.5, 2.0))
# =====================================================================
# 6. ENDER DRAGON CTC (Void #9A5CFF + Lunar #9FC4FF + Phase-2 Gravity #B8C8F0!)
# =====================================================================
def build_ender_dragon_ctc():
    pal = {
        '.': (0, 0, 0, 0),
        'U': (14, 12, 20, 255),      # Obsidian dragon scale
        'D': (28, 24, 38, 255),      # Dark dragon hide
        'S': (52, 46, 68, 255),      # Scale mid
        'M': (84, 78, 104, 255),     # Scale bevel
        'V': (154, 92, 255, 255),    # Void chip #9A5CFF
        'L': (159, 196, 255, 255),   # Lunar chip #9FC4FF
        'G': (184, 200, 240, 255),   # Phase 2 Gravity chip #B8C8F0
        'W': (246, 244, 255, 255),
    }
    mb = HDModelBuilder(pal, 256, 256)
    GL = "VLGW"
    p_sc = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'D','S','U','U',noise=('U','M'))
    p_vo = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'V','W','S','V',glow_chars=GL)
    p_lu = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'L','W','S','L',glow_chars=GL)
    p_gr = lambda u,v,w,h: mb.paint_plate(u,v,w,h,'G','W','S','G',glow_chars=GL)
    bones = [
        {"name": "root", "pivot": [0, 18, 0], "cubes": []},
        # Dragon Torso + Void/Lunar Spine Reactor
        {"name": "body", "parent": "root", "pivot": [0, 18, 0], "cubes": [
            mb.cube([-8, 12, -14], [16, 12, 28], painters={"all": p_sc}),
            # Dual-Chip Dorsal Reactor Spine (Void + Lunar plates alternating along back!)
            mb.cube([-2.5, 24, -10], [5, 3.5, 6], painters={"all": p_vo}, glow_chars=GL),
            mb.cube([-2.5, 24,  -2], [5, 3.5, 6], painters={"all": p_lu}, glow_chars=GL),
            mb.cube([-2.5, 24,   6], [5, 3.5, 6], painters={"all": p_vo}, glow_chars=GL),
            # Glowing chest core underneath
            mb.cube([-4.5, 11.2, -9], [9, 1.5, 14], painters={"all": p_vo}, glow_chars=GL),
        ]},
        # Armored Neck & Cyber-Chip Dragon Head
        {"name": "head", "parent": "body", "pivot": [0, 20, -14], "cubes": [
            mb.cube([-4, 16, -24], [8, 7, 10], painters={"all": p_sc}),   # neck
            mb.cube([-6, 15, -34], [12, 10, 11], painters={"all": p_sc}), # skull
            mb.cube([-4.5, 15, -42], [9, 6, 8], painters={"all": p_sc}),  # snout
            mb.cube([-6.4, 19, -31], [1.2, 2.5, 4], painters={"all": p_vo}, glow_chars=GL),  # glowing eyes
            mb.cube([ 5.2, 19, -31], [1.2, 2.5, 4], painters={"all": p_lu}, glow_chars=GL),
            # Twin cyber-horns with Lunar tips
            mb.cube([-5.5, 24, -27], [2.2, 5.5, 2.5], painters={"all": p_lu}, glow_chars=GL),
            mb.cube([ 3.3, 24, -27], [2.2, 5.5, 2.5], painters={"all": p_lu}, glow_chars=GL),
        ]},
        # Sweeping Wings with Lunar & Void Joint Capacitors!
        {"name": "wing_l", "parent": "body", "pivot": [8, 22, -6], "cubes": [
            mb.cube([8, 20, -8], [22, 3.5, 4.5], painters={"all": p_sc}),
            mb.cube([10, 20.5, -3.5], [20, 1.2, 16], painters={"all": p_sc}),
            mb.cube([14, 21.8, -8.5], [4.5, 2.5, 5.5], painters={"all": p_lu}, glow_chars=GL),
        ]},
        {"name": "wing_r", "parent": "body", "pivot": [-8, 22, -6], "cubes": [
            mb.cube([-30, 20, -8], [22, 3.5, 4.5], painters={"all": p_sc}),
            mb.cube([-30, 20.5, -3.5], [20, 1.2, 16], painters={"all": p_sc}),
            mb.cube([-18.5, 21.8, -8.5], [4.5, 2.5, 5.5], painters={"all": p_vo}, glow_chars=GL),
        ]},
        # Articulated Tail
        {"name": "tail", "parent": "body", "pivot": [0, 18, 14], "cubes": [
            mb.cube([-4, 15, 14], [8, 7, 12], painters={"all": p_sc}),
            mb.cube([-2.5, 16, 26], [5, 5, 12], painters={"all": p_sc}),
            mb.cube([-1.5, 21, 28], [3, 2.5, 8], painters={"all": p_lu}, glow_chars=GL),
        ]},
        # Phase 2 Toggleable Bone: 3rd Chip Gravity (#B8C8F0) Orbital Crown & Wing Rings!
        {"name": "phase2_gravity_implant", "parent": "body", "pivot": [0, 26, 0], "cubes": [
            mb.cube([-11, 28, -4], [3.5, 3.5, 8], painters={"all": p_gr}, glow_chars=GL),
            mb.cube([ 7.5, 28, -4], [3.5, 3.5, 8], painters={"all": p_gr}, glow_chars=GL),
            mb.cube([-5, 31, -18], [10, 2.5, 3], painters={"all": p_gr}, glow_chars=GL),
        ]},
    ]
    anims = {
        "format_version": "1.8.0",
        "animations": {
            "animation.ender_dragon_ctc.fly": {"loop": True, "animation_length": 1.6, "bones": {
                "wing_l": {"rotation": {"0.0": [0, 0, -24], "0.8": [0, 0, 28], "1.6": [0, 0, -24]}},
                "wing_r": {"rotation": {"0.0": [0, 0, 24], "0.8": [0, 0, -28], "1.6": [0, 0, 24]}},
                "phase2_gravity_implant": {"rotation": {"0.0": [0, 0, 0], "1.6": [0, 360, 0]}},
            }},
            "animation.ender_dragon_ctc.attack_fireball": {"loop": False, "animation_length": 0.8, "bones": {
                "head": {"rotation": {"0.0": [0, 0, 0], "0.35": [-22, 0, 0], "0.8": [0, 0, 0]}},
            }},
            "animation.ender_dragon_ctc.attack_special_2": {"loop": False, "animation_length": 1.8, "bones": {
                "body": {"rotation": {"0.0": [0, 0, 0], "0.7": [25, 0, 0], "1.8": [0, 0, 0]}},
            }},
            "animation.ender_dragon_ctc.attack_special_3": {"loop": False, "animation_length": 2.0, "bones": {
                "wing_l": {"rotation": {"0.0": [0, 0, 0], "0.6": [0, 0, -45], "1.2": [0, 0, 45], "2.0": [0, 0, 0]}},
                "wing_r": {"rotation": {"0.0": [0, 0, 0], "0.6": [0, 0, 45], "1.2": [0, 0, -45], "2.0": [0, 0, 0]}},
            }},
            "animation.ender_dragon_ctc.phase_change": {"loop": False, "animation_length": 2.4, "bones": {
                "phase2_gravity_implant": {"scale": {"0.0": [0.1, 0.1, 0.1], "1.4": [1.3, 1.3, 1.3], "2.4": [1, 1, 1]}},
            }},
            "animation.ender_dragon_ctc.death": {"loop": False, "animation_length": 2.5, "bones": {
                "root": {"rotation": {"0.0": [0, 0, 0], "2.5": [0, 540, 25]}},
            }},
        },
    }
    return save_geo("ender_dragon_ctc", mb, bones, anims, bounds=(8.0, 5.0, 2.0))
# =====================================================================
# 7. 6 DIMENSIONAL TEXTURE VARIANTS FOR DRILL MOBS + UPGRADED BOSS ANIMS
# =====================================================================
def h2(x, y):
    n = (x * 374761393 + y * 668265263) ^ 0x5BF03635
    n = (n ^ (n >> 13)) * 1274126177
    return (n ^ (n >> 16)) & 255
def new_32():
    return Image.new("RGBA", (32, 32), (0, 0, 0, 0))
def rect_bevel(im, x0, y0, x1, y1, mid, hi, sh, rim, rivets=None):
    px = im.load()
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            if not (0 <= x < 32 and 0 <= y < 32):
                continue
            c = mid
            if x == x0 or y == y0:
                c = hi
            if x == x1 or y == y1:
                c = sh
            if (x in (x0, x1)) and (y in (y0, y1)):
                c = rim
            if rivets and (x in (x0 + 2, x1 - 2)) and (y in (y0 + 2, y1 - 2)):
                c = rivets
            px[x, y] = c
def circle_glow(im, cx, cy, r, c_core, c_mid, c_edge, glow_im=None):
    px = im.load()
    gpx = glow_im.load() if glow_im else None
    for y in range(32):
        for x in range(32):
            d = math.hypot(x - cx, y - cy)
            if d <= r:
                t = d / max(0.01, r)
                c = c_core if t < 0.38 else (c_mid if t < 0.76 else c_edge)
                px[x, y] = c
                if gpx:
                    gpx[x, y] = c
# --- A. 7 NEW 2.8 ITEMS (32x32) + RELIC CHIP FRAME ---
def tex_seismic_scanner():
    im = new_32()
    # Brass/iron handheld radar scanner with cyan wave screen + whip antenna
    rect_bevel(im, 8, 9, 23, 28, (70, 74, 84, 255), (108, 114, 128, 255), (36, 38, 46, 255), (20, 22, 26, 255), (196, 154, 66, 255))
    rect_bevel(im, 7, 11, 24, 13, (186, 142, 58, 255), (232, 194, 96, 255), (118, 86, 30, 255), (24, 22, 20, 255))
    # Screen
    rect_bevel(im, 10, 14, 21, 22, (14, 34, 42, 255), (24, 52, 62, 255), (8, 20, 26, 255), (8, 16, 22, 255))
    px = im.load()
    for x in range(11, 21):
        wy = 18 + int(round(math.sin((x - 11) * 0.9) * 2.5))
        px[x, wy] = (72, 246, 218, 255)
        if x in (14, 17):
            px[x, wy - 1] = (220, 255, 248, 255)
    # Antenna
    for y in range(2, 10):
        px[20, y] = (182, 140, 56, 255) if y > 4 else (140, 146, 158, 255)
    px[20, 2] = (72, 246, 218, 255)
    # Handle grip buttons
    for x in (12, 15, 18):
        px[x, 25] = (255, 142, 42, 255)
    return im
def tex_mastery_shard_cache():
    im = new_32()
    # Ornate reinforced brass & dark-steel lockbox overflowing with golden/violet mastery shards!
    rect_bevel(im, 4, 11, 27, 27, (48, 44, 62, 255), (78, 72, 98, 255), (24, 22, 34, 255), (14, 12, 20, 255))
    rect_bevel(im, 3, 10, 28, 14, (196, 154, 60, 255), (244, 212, 108, 255), (124, 92, 30, 255), (26, 20, 14, 255))
    rect_bevel(im, 13, 13, 18, 19, (226, 182, 74, 255), (255, 236, 154, 255), (138, 98, 32, 255), (26, 20, 14, 255))
    # Glowing crystal shards peeking out the top!
    px = im.load()
    for sx, h, col in ((10, 7, (255, 214, 68, 255)), (15, 9, (186, 98, 255, 255)), (20, 6, (96, 236, 255, 255))):
        for y in range(10 - h, 10):
            px[sx, y] = col
            px[sx + 1, y] = (min(255, col[0] + 40), min(255, col[1] + 40), min(255, col[2] + 40), 255)
    return im
def tex_resonant_core():
    im = new_32()
    # Octagonal Create brass/titanium containment ring around pulsing cyan-violet harmonic orb
    circle_glow(im, 15.5, 15.5, 12.5, (56, 62, 76, 255), (42, 46, 58, 255), (20, 22, 28, 255))
    circle_glow(im, 15.5, 15.5, 9.5, (196, 154, 62, 255), (154, 116, 42, 255), (96, 70, 24, 255))
    circle_glow(im, 15.5, 15.5, 6.8, (238, 252, 255, 255), (112, 236, 255, 255), (146, 82, 255, 255))
    px = im.load()
    for a in range(0, 360, 45):
        rad = math.radians(a)
        px[int(15.5 + math.cos(rad) * 11), int(15.5 + math.sin(rad) * 11)] = (232, 198, 96, 255)
    return im
def tex_irradiated_core():
    im = new_32()
    # Heavy tungsten hazard core with bright toxic uranium-green plasma & black/yellow clamps
    circle_glow(im, 15.5, 15.5, 12.8, (46, 50, 56, 255), (34, 38, 44, 255), (16, 18, 22, 255))
    circle_glow(im, 15.5, 15.5, 8.2, (234, 255, 178, 255), (124, 250, 48, 255), (48, 162, 24, 255))
    # 4 Hazard clamps
    for cx, cy in ((15, 4), (15, 27), (4, 15), (27, 15)):
        rect_bevel(im, cx - 2, cy - 2, cx + 2, cy + 2, (226, 184, 42, 255), (255, 228, 102, 255), (132, 98, 18, 255), (20, 20, 20, 255))
    return im
def tex_nav_data(accent, planet_col):
    im = new_32()
    # High-tech Star-Chart Data Drive / Cartographic Chip Cartridge
    rect_bevel(im, 5, 4, 26, 27, (44, 50, 64, 255), (76, 84, 104, 255), (24, 28, 38, 255), (14, 16, 22, 255), (196, 154, 64, 255))
    rect_bevel(im, 8, 7, 23, 19, (12, 18, 28, 255), (22, 32, 46, 255), (8, 12, 18, 255), (8, 12, 18, 255))
    # Mini planet + orbit ring on holo-screen
    circle_glow(im, 15.5, 13.0, 3.8, (255, 236, 210, 255), planet_col, accent)
    px = im.load()
    for x in range(9, 23):
        px[x, 22] = accent if x % 2 == 0 else (220, 182, 74, 255)
        px[x, 24] = (196, 154, 62, 255) if x % 2 else (44, 50, 64, 255)
    return im
def tex_sky_beacon_part():
    im = new_32()
    # Precision aerospace titanium/brass emitter coil with glowing sky-blue crystal lens
    rect_bevel(im, 10, 18, 21, 28, (76, 84, 100, 255), (122, 134, 156, 255), (40, 44, 56, 255), (18, 20, 28, 255))
    rect_bevel(im, 8, 14, 23, 18, (192, 148, 58, 255), (238, 202, 102, 255), (122, 88, 28, 255), (24, 20, 16, 255))
    circle_glow(im, 15.5, 9.5, 5.5, (236, 252, 255, 255), (108, 222, 255, 255), (48, 126, 224, 255))
    return im
def tex_relic_chip_frame():
    im = new_32()
    # Ornate Golden Relic Frame + 4 corner diamond sparkles (overlays any chip icon!)
    px = im.load()
    for i in range(2, 30):
        for t in (2, 3, 28, 29):
            c = (255, 236, 134, 255) if (i + t) % 4 == 0 else ((218, 164, 48, 255) if t in (2, 28) else (142, 96, 20, 255))
            px[i, t] = c
            px[t, i] = c
    for cx, cy in ((4, 4), (27, 4), (4, 27), (27, 27)):
        px[cx, cy] = (255, 252, 220, 255)
        for ox, oy in ((1,0),(-1,0),(0,1),(0,-1)):
            px[cx+ox, cy+oy] = (255, 224, 96, 255)
    return im
# --- B. 8 CUSTOM MONSTER SPAWN EGGS (32x32, distinct boss silhouette emblems!) ---
EGG_SPECS = [
    ("siege_warden",    (62, 126, 102, 255),  (112, 246, 46, 255),  (196, 166, 86, 255)),
    ("drill_breaker",   (56, 62, 74, 255),    (255, 118, 28, 255),  (212, 162, 62, 255)),
    ("rift_disruptor",  (38, 46, 62, 255),    (236, 56, 212, 255),  (68, 232, 255, 255)),
    ("lunar_sentinel",  (138, 154, 180, 255), (96, 220, 255, 255),  (58, 118, 224, 255)),
    ("martian_warden",  (152, 62, 36, 255),   (255, 146, 32, 255),  (88, 94, 104, 255)),
    ("venusian_oracle", (142, 128, 56, 255),  (142, 252, 62, 255),  (44, 46, 30, 255)),
    ("solar_herald",    (176, 186, 204, 255), (255, 178, 36, 255),  (44, 42, 52, 255)),
    ("void_herald",     (54, 40, 88, 255),    (184, 66, 252, 255),  (242, 206, 255, 255)),
]
def tex_spawn_egg(base_col, glow_col, trim_col):
    im = new_32()
    px = im.load()
    for y in range(3, 29):
        # Clean egg silhouette equation
        ny = (y - 16.5) / 12.5
        rx = 10.2 * math.sqrt(max(0.0, 1.0 - ny * ny)) * (0.92 + 0.14 * ny)
        for x in range(32):
            dx = abs(x - 15.5)
            if dx <= rx:
                if dx > rx - 1.3 or y in (3, 28):
                    px[x, y] = (18, 20, 26, 255)  # crisp dark outline
                else:
                    # Shaded metallic egg shell + tech seam + glowing core emblem
                    shade = 1.15 - (x - 10) * 0.025 - (y - 10) * 0.015
                    c = tuple(min(255, max(16, int(ch * shade))) for ch in base_col[:3]) + (255,)
                    if y in (15, 16):
                        c = trim_col
                    elif math.hypot(x - 15.5, y - 16.0) <= 3.6:
                        c = glow_col
                    elif h2(x, y) < 28:
                        c = trim_col
                    px[x, y] = c
    return im
# --- C. 7 NEW 2.8 BLOCK TEXTURES (32x32) ---
def tex_anomaly_core(active=True):
    im = new_32()
    glow = new_32()
    rect_bevel(im, 0, 0, 31, 31, (38, 42, 52, 255), (68, 74, 88, 255), (20, 22, 28, 255), (12, 14, 18, 255), (196, 154, 62, 255))
    rect_bevel(im, 4, 4, 27, 27, (24, 26, 34, 255), (46, 50, 62, 255), (14, 16, 22, 255), (10, 12, 16, 255))
    if active:
        circle_glow(im, 15.5, 15.5, 9.5, (232, 255, 248, 255), (72, 244, 208, 255), (44, 132, 186, 255), glow_im=glow)
    else:
        circle_glow(im, 15.5, 15.5, 9.0, (66, 70, 78, 255), (46, 50, 58, 255), (26, 28, 34, 255))
    return im, glow
def tex_supply_crate(top=False):
    im = new_32()
    rect_bevel(im, 0, 0, 31, 31, (132, 92, 52, 255), (168, 122, 72, 255), (84, 56, 30, 255), (44, 30, 16, 255))
    # Heavy Create brass corner brackets & diagonal brace
    rect_bevel(im, 0, 0, 31, 4, (192, 148, 58, 255), (236, 198, 96, 255), (118, 86, 28, 255), (36, 26, 14, 255))
    rect_bevel(im, 0, 27, 31, 31, (192, 148, 58, 255), (236, 198, 96, 255), (118, 86, 28, 255), (36, 26, 14, 255))
    if top:
        rect_bevel(im, 10, 10, 21, 21, (54, 58, 68, 255), (88, 94, 108, 255), (28, 30, 36, 255), (16, 18, 22, 255))
        circle_glow(im, 15.5, 15.5, 3.2, (255, 242, 178, 255), (255, 186, 54, 255), (196, 124, 28, 255))
    else:
        rect_bevel(im, 12, 11, 19, 20, (196, 154, 62, 255), (242, 210, 108, 255), (124, 92, 30, 255), (28, 22, 14, 255))
    return im
def tex_irradiation_chamber(top=False):
    im = new_32()
    glow = new_32()
    rect_bevel(im, 0, 0, 31, 31, (52, 56, 66, 255), (84, 90, 104, 255), (26, 28, 34, 255), (14, 16, 20, 255), (226, 184, 48, 255))
    if top:
        circle_glow(im, 15.5, 15.5, 9.5, (232, 255, 174, 255), (118, 248, 48, 255), (48, 156, 24, 255), glow_im=glow)
    else:
        # Hazard stripe band + vertical glowing uranium glass window!
        px, gpx = im.load(), glow.load()
        for x in range(2, 30):
            for y in (2, 3, 28, 29):
                px[x, y] = (232, 186, 42, 255) if ((x + y) // 4) % 2 == 0 else (26, 28, 32, 255)
        for y in range(7, 25):
            for x in range(10, 22):
                c = (224, 255, 164, 255) if 14 <= x <= 17 else (112, 246, 46, 255)
                px[x, y] = c
                gpx[x, y] = c
    return im, glow
def tex_gate_winch():
    im = new_32()
    rect_bevel(im, 0, 0, 31, 31, (64, 68, 78, 255), (98, 104, 118, 255), (34, 36, 44, 255), (18, 20, 26, 255), (196, 154, 62, 255))
    # Create cog/gear winch drum in center
    circle_glow(im, 15.5, 15.5, 10.5, (232, 194, 96, 255), (186, 142, 54, 255), (112, 82, 26, 255))
    circle_glow(im, 15.5, 15.5, 4.5, (74, 78, 90, 255), (46, 50, 58, 255), (22, 24, 30, 255))
    return im
def write_boss_phase2_extra_anims():
    """Writes standalone Phase-2 / Special-2 / Special-3 animation overlays (or merges into existing Phase 2 animation JSONs)."""
    bosses = ("siege_warden", "lunar_sentinel", "martian_warden", "venusian_oracle", "solar_herald", "void_herald")
    anim_dir = os.path.join(ASSETS_ROOT, "animations", "entity")
    for b in bosses:
        p = os.path.join(anim_dir, f"{b}.animation.json")
        if os.path.exists(p):
            with open(p) as f:
                data = json.load(f)
        else:
            data = {"format_version": "1.8.0", "animations": {}}
        anims = data.setdefault("animations", {})
        anims[f"animation.{b}.attack_special_2"] = {
            "loop": False, "animation_length": 1.4,
            "bones": {
                "body": {"rotation": {"0.0": [0, 0, 0], "0.4": [-14, -22, 0], "0.85": [18, 28, 0], "1.4": [0, 0, 0]}},
                "right_arm": {"rotation": {"0.0": [0, 0, 0], "0.4": [-120, 15, 20], "0.85": [25, -35, 0], "1.4": [0, 0, 0]}},
            },
        }
        anims[f"animation.{b}.attack_special_3"] = {
            "loop": False, "animation_length": 1.8,
            "bones": {
                "body": {"position": {"0.0": [0, 0, 0], "0.6": [0, 6, 0], "1.1": [0, -1, 0], "1.8": [0, 0, 0]}},
                "left_arm": {"rotation": {"0.0": [0, 0, 0], "0.6": [-155, 0, -28], "1.1": [35, 0, 10], "1.8": [0, 0, 0]}},
                "right_arm": {"rotation": {"0.0": [0, 0, 0], "0.6": [-155, 0, 28], "1.1": [35, 0, -10], "1.8": [0, 0, 0]}},
            },
        }
        anims[f"animation.{b}.phase_change"] = {
            "loop": False, "animation_length": 2.2,
            "bones": {
                "body": {"position": {"0.0": [0, 0, 0], "0.9": [0, 8, 0], "1.5": [0, 8, 0], "2.2": [0, 0, 0]},
                         "rotation": {"0.0": [0, 0, 0], "0.9": [-20, 0, 0], "1.5": [12, 0, 0], "2.2": [0, 0, 0]}},
                "head": {"rotation": {"0.0": [0, 0, 0], "0.9": [-35, 0, 0], "2.2": [0, 0, 0]}},
                "left_arm": {"rotation": {"0.0": [0, 0, 0], "0.9": [-135, 0, -45], "2.2": [0, 0, 0]}},
                "right_arm": {"rotation": {"0.0": [0, 0, 0], "0.9": [-135, 0, 45], "2.2": [0, 0, 0]}},
            },
        }
        with open(p, "w") as f:
            json.dump(data, f, indent=2)
    print("[ANIM OK] Merged/wrote attack_special_2, attack_special_3, phase_change for all 6 bosses!")
def generate_drill_mob_dim_variants_if_present():
    """If Phase 2 base textures exist in textures/entity/, automatically creates all 6 dimensional variants (36 PNGs)."""
    tex_dir = os.path.join(ASSETS_ROOT, "textures", "entity")
    DIM_GLOW = {
        "wilds": (112, 246, 72), "moon": (159, 196, 255), "mars": (232, 104, 60),
        "venus": (155, 224, 74), "mercury": (255, 178, 58), "end": (154, 92, 255),
    }
    DIM_TINT = {
        "wilds": (1.00, 1.00, 1.00), "moon": (0.88, 0.96, 1.15), "mars": (1.18, 0.84, 0.76),
        "venus": (0.95, 1.08, 0.78), "mercury": (1.12, 1.02, 0.82), "end": (0.94, 0.80, 1.18),
    }
    count = 0
    for mob in ("drill_breaker", "rift_disruptor", "siege_warden"):
        bp = os.path.join(tex_dir, f"{mob}.png")
        gp = os.path.join(tex_dir, f"{mob}_glowmask.png")
        if not (os.path.exists(bp) and os.path.exists(gp)):
            continue
        base_im = Image.open(bp).convert("RGBA")
        glow_im = Image.open(gp).convert("RGBA")
        w, h = base_im.size
        bpx, gpx = base_im.load(), glow_im.load()
        for dim, grgb in DIM_GLOW.items():
            at = DIM_TINT[dim]
            out_b = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            out_g = Image.new("RGBA", (w, h), (0, 0, 0, 0))
            ob, og = out_b.load(), out_g.load()
            for y in range(h):
                for x in range(w):
                    r, g, b, a = bpx[x, y]
                    if a == 0:
                        continue
                    gr, gg, gb, ga = gpx[x, y]
                    if ga > 20:
                        lum = (0.299 * gr + 0.587 * gg + 0.114 * gb) / 255.0
                        nr = min(255, int(grgb[0] * (0.45 + 0.75 * lum)))
                        ng = min(255, int(grgb[1] * (0.45 + 0.75 * lum)))
                        nb = min(255, int(grgb[2] * (0.45 + 0.75 * lum)))
                        ob[x, y] = (nr, ng, nb, a)
                        og[x, y] = (nr, ng, nb, ga)
                    else:
                        ob[x, y] = (min(255, int(r * at[0])), min(255, int(g * at[1])), min(255, int(b * at[2])), a)
            out_b.save(os.path.join(tex_dir, f"{mob}_{dim}.png"))
            out_g.save(os.path.join(tex_dir, f"{mob}_{dim}_glowmask.png"))
            count += 2
    if count:
        print(f"[VAR OK] Auto-generated {count} dimensional drill-mob PNGs!")
    else:
        print("[INFO] Run generate_ctc_mobs_assets.py first to enable auto-generation of 36 dimensional drill-mob variants.")
def generate_all_phase3_textures():
    item_dir = os.path.join(ASSETS_ROOT, "textures", "item")
    block_dir = os.path.join(ASSETS_ROOT, "textures", "block")
    for name, im in [
        ("seismic_scanner",     tex_seismic_scanner()),
        ("mastery_shard_cache", tex_mastery_shard_cache()),
        ("resonant_core",       tex_resonant_core()),
        ("irradiated_core",     tex_irradiated_core()),
        ("nav_data_mars",       tex_nav_data((232, 104, 60, 255), (212, 86, 46, 255))),
        ("nav_data_inner",      tex_nav_data((255, 178, 58, 255), (176, 192, 212, 255))),
        ("sky_beacon_part",     tex_sky_beacon_part()),
        ("relic_chip_frame",    tex_relic_chip_frame()),
    ]:
        im.save(os.path.join(item_dir, f"{name}.png"))
    for mob, b, g, t in EGG_SPECS:
        tex_spawn_egg(b, g, t).save(os.path.join(item_dir, f"spawn_egg_{mob}.png"))
    ac_a, ac_ag = tex_anomaly_core(True)
    ac_d, _ = tex_anomaly_core(False)
    ic_s, ic_sg = tex_irradiation_chamber(False)
    ic_t, ic_tg = tex_irradiation_chamber(True)
    for name, im in [
        ("anomaly_core_active", ac_a), ("anomaly_core_active_glowmask", ac_ag),
        ("anomaly_core_depleted", ac_d), ("supply_crate_side", tex_supply_crate(False)),
        ("supply_crate_top", tex_supply_crate(True)), ("irradiation_chamber_side", ic_s),
        ("irradiation_chamber_side_glowmask", ic_sg), ("irradiation_chamber_top", ic_t),
        ("irradiation_chamber_top_glowmask", ic_tg), ("gate_winch", tex_gate_winch()),
    ]:
        im.save(os.path.join(block_dir, f"{name}.png"))
    print("[TEX OK] Generated 16 item/egg textures + 10 block/glowmask textures (32x32)!")
def main():
    ensure_dirs()
    print(f"Generating ALL CtC 2.8 Phase 3 Assets & Structures into: {RES_ROOT}")
    # 1. THE WALL (8 modules)
    for name, fn in [
        ("wall_foundation.nbt", build_wall_foundation),
        ("wall_body.nbt", build_wall_body),
        ("wall_crown.nbt", build_wall_crown),
        ("tower_body.nbt", build_tower_body),
        ("tower_crown.nbt", build_tower_crown),
        ("wall_gate.nbt", build_wall_gate),
        ("corner_body.nbt", build_corner_body),
        ("corner_crown.nbt", build_corner_crown),
    ]:
        sz, blks = fn()
        write_structure_nbt(os.path.join(DATA_STRUCT, name), sz, blks)
    # 2. Scarred Belt Decorations (6 .nbt)
    for name, fn in [
        ("scar_crystal_cluster.nbt", build_scar_crystal_cluster),
        ("scar_glass_vein.nbt", build_scar_glass_vein),
        ("scar_fissure.nbt", build_scar_fissure),
        ("scorch_dead_tree_a.nbt", lambda: build_scorch_dead_tree(0)),
        ("scorch_dead_tree_b.nbt", lambda: build_scorch_dead_tree(1)),
        ("scorch_ash_vent.nbt", build_scorch_ash_vent),
    ]:
        sz, blks = fn()
        write_structure_nbt(os.path.join(DATA_STRUCT, name), sz, blks)
    # 3. Upgraded Larger Lootr Boss Arenas (5 .nbt, ZERO precious blocks)
    for name, fn in [
        ("void_herald_sanctum.nbt", build_void_herald_sanctum_v2),
        ("sun_observatory.nbt", build_sun_observatory_v2),
        ("venusian_temple.nbt", build_venusian_temple_v2),
        ("lunar_research_outpost.nbt", build_lunar_research_outpost_v2),
        ("mars_crashed_rocket.nbt", build_mars_crashed_rocket_v2),
    ]:
        sz, blks, loot = fn()
        write_structure_nbt(os.path.join(DATA_STRUCT, name), sz, blks, loot)
    # 4. New GeckoLib 4.9.3 Models & Animations
    build_seismic_drill()
    build_rift_trophies()
    build_leviathan_voidsteel_axe()
    build_extra_chip_implants()
    build_wither_ctc()
    build_ender_dragon_ctc()
    write_boss_phase2_extra_anims()
    generate_drill_mob_dim_variants_if_present()
    # 5. All 2.8 Custom 32x32 Item, Spawn Egg & Block Textures
    generate_all_phase3_textures()
    print("\n[ALL DONE] CtC 2.8 Phase 3 Master Package successfully generated!")
if __name__ == "__main__":
    main()
