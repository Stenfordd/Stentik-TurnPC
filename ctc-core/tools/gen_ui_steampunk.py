# CtC 2.8 steampunk UI textures (brass + dark iron), drawn pixel by pixel.
import random, json, os, sys
from PIL import Image
OUT = sys.argv[1]
R = random.Random(7)
def hx(h, a=255): h = h.lstrip('#'); return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)
OUTL, BHI, BR, BMID, BSH, BDK = map(hx, ['#140E08', '#F2D58A', '#C9973F', '#A87A2E', '#6E4B1A', '#3E2A10'])
IR, IRHI, IRSH, IRDK = map(hx, ['#2A2B33', '#383A45', '#1E1F26', '#141419'])
def noise(c, k=6):
    d = R.randint(-k, k); return tuple(max(0, min(255, v + d)) for v in c[:3]) + (c[3],)
def rect(im, x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1): im.putpixel((x, y), c)
def iron(im, x0, y0, x1, y1, base=IR, k=5):
    for y in range(y0, y1):
        for x in range(x0, x1): im.putpixel((x, y), noise(base, k))
def brass_frame(im, x0, y0, x1, y1, t=3):
    """Bevelled brass border t px wide around [x0,x1)x[y0,y1) with a dark outline."""
    rect(im, x0, y0, x1, y0 + 1, OUTL); rect(im, x0, y1 - 1, x1, y1, OUTL)
    rect(im, x0, y0, x0 + 1, y1, OUTL); rect(im, x1 - 1, y0, x1, y1, OUTL)
    for i in range(1, t + 1):
        top = BHI if i == 1 else BR if i < t else BMID
        bot = BSH if i == 1 else BMID if i < t else BR
        rect(im, x0 + i, y0 + i, x1 - i, y0 + i + 1, top); rect(im, x0 + i, y0 + i, x0 + i + 1, y1 - i, top)
        rect(im, x0 + i, y1 - i - 1, x1 - i, y1 - i, bot); rect(im, x1 - i - 1, y0 + i, x1 - i, y1 - i, bot)
    rect(im, x0 + t + 1, y0 + t + 1, x1 - t - 1, y0 + t + 2, BDK); rect(im, x0 + t + 1, y0 + t + 1, x0 + t + 2, y1 - t - 1, BDK)
def rivet(im, x, y):
    im.putpixel((x, y), BHI); im.putpixel((x + 1, y), BR); im.putpixel((x, y + 1), BR); im.putpixel((x + 1, y + 1), BSH)
def recess(im, x0, y0, x1, y1, fill=IRDK):
    iron(im, x0, y0, x1, y1, fill, 3)
    rect(im, x0, y0, x1, y0 + 1, (8, 8, 10, 255)); rect(im, x0, y0, x0 + 1, y1, (8, 8, 10, 255))
    rect(im, x0, y1 - 1, x1, y1, IRHI); rect(im, x1 - 1, y0, x1, y1, IRHI)
def save(im, name, border=None):
    p = os.path.join(OUT, name + '.png'); os.makedirs(os.path.dirname(p), exist_ok=True); im.save(p)
    if border is not None:
        json.dump({"gui": {"scaling": {"type": "nine_slice", "width": im.width, "height": im.height, "border": border}}}, open(p + ".mcmeta", "w"))

S = os.path.join  # sprites live in textures/gui/sprites/ui/
SP = 'textures/gui/sprites/ui/'
# panel: brass frame, rivets, iron plate
im = Image.new('RGBA', (48, 48)); iron(im, 0, 0, 48, 48); brass_frame(im, 0, 0, 48, 48, 4)
for (x, y) in [(6, 6), (40, 6), (6, 40), (40, 40)]: rivet(im, x, y)
save(im, SP + 'panel', 9)
# inset: recessed dark plate
im = Image.new('RGBA', (16, 16)); recess(im, 0, 0, 16, 16, hx('#1A1B21')); save(im, SP + 'inset', 3)
# row: a slim brass-trimmed iron strip (section rows)
im = Image.new('RGBA', (24, 16)); iron(im, 0, 0, 24, 16, hx('#25262E'), 4)
rect(im, 0, 0, 24, 1, OUTL); rect(im, 0, 15, 24, 16, OUTL); rect(im, 0, 0, 1, 16, OUTL); rect(im, 23, 0, 24, 16, OUTL)
rect(im, 1, 1, 23, 2, BMID); rect(im, 1, 14, 23, 15, BSH); rect(im, 1, 1, 2, 15, BMID); rect(im, 22, 1, 23, 15, BSH)
save(im, SP + 'row', 3)
# tabs
for name, face, hi, sh in [('tab_on', BR, BHI, BSH), ('tab_off', hx('#4A4D58'), hx('#6A6E7C'), hx('#2A2C34'))]:
    im = Image.new('RGBA', (32, 16)); rect(im, 0, 0, 32, 16, OUTL)
    rect(im, 1, 1, 31, 15, face); rect(im, 1, 1, 31, 2, hi); rect(im, 1, 1, 2, 15, hi); rect(im, 1, 14, 31, 15, sh); rect(im, 30, 1, 31, 15, sh)
    recess(im, 3, 3, 29, 13, hx('#2A2418') if name == 'tab_on' else hx('#1E1F26'))
    rivet(im, 1, 1) if False else None
    save(im, SP + name, 4)
# button: brass rim, dark face (the colour LED is drawn by the code)
im = Image.new('RGBA', (16, 16)); rect(im, 0, 0, 16, 16, OUTL)
rect(im, 1, 1, 15, 15, BMID); rect(im, 1, 1, 15, 2, BHI); rect(im, 1, 1, 2, 15, BHI); rect(im, 1, 14, 15, 15, BSH); rect(im, 14, 1, 15, 15, BSH)
iron(im, 3, 3, 13, 13, hx('#202128'), 3); save(im, SP + 'button', 4)
# socket: round-ish brass socket with screws, dark well
im = Image.new('RGBA', (22, 22)); rect(im, 0, 0, 22, 22, OUTL)
rect(im, 1, 1, 21, 21, BR); rect(im, 1, 1, 21, 2, BHI); rect(im, 1, 1, 2, 21, BHI); rect(im, 1, 20, 21, 21, BSH); rect(im, 20, 1, 21, 21, BSH)
recess(im, 3, 3, 19, 19, hx('#121218'))
for (x, y) in [(1, 1), (19, 1), (1, 19), (19, 19)]: im.putpixel((x, y), BDK)
save(im, SP + 'socket', 5)
# bar: glass tube with brass caps (the fill is drawn by the code inside)
im = Image.new('RGBA', (32, 8)); rect(im, 0, 0, 32, 8, OUTL)
rect(im, 1, 1, 31, 7, hx('#0C0D12')); rect(im, 4, 1, 28, 2, hx('#4A4E60', 200))
for cx in (0, 28):
    rect(im, cx, 0, cx + 4, 8, OUTL); rect(im, cx + 1, 1, cx + 3, 7, BR); rect(im, cx + 1, 1, cx + 3, 2, BHI); rect(im, cx + 1, 6, cx + 3, 7, BSH)
save(im, SP + 'bar', {'left': 4, 'top': 2, 'right': 4, 'bottom': 2})
# header plate for section titles
im = Image.new('RGBA', (32, 12)); rect(im, 0, 0, 32, 12, OUTL); iron(im, 1, 1, 31, 11, hx('#30323C'), 3)
rect(im, 1, 1, 31, 2, BMID); rect(im, 1, 10, 31, 11, BSH); rivet(im, 2, 4); rivet(im, 28, 4)
save(im, SP + 'header', 5)

# ---------------- Research Station (176 x 206 inside a 256 x 256 texture), the same slot layout
W, H = 176, 206
im = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
iron(im, 0, 0, W, H); brass_frame(im, 0, 0, W, H, 3)
for (x, y) in [(5, 5), (169, 5), (5, 199), (169, 199), (5, 108), (169, 108)]: rivet(im, x, y)
# title plate
rect(im, 4, 3, 172, 15, IRSH)
# brass divider above the inventory
rect(im, 4, 110, 172, 111, BSH); rect(im, 4, 111, 172, 112, BHI)
def slot(x, y, glow=None, ghost=None):
    """Standard 18x18 slot at item position (x, y): dark well with a brass rim and an optional coloured glow."""
    rect(im, x - 2, y - 2, x + 18, y + 18, OUTL)
    rect(im, x - 1, y - 1, x + 17, y + 17, BMID); rect(im, x - 1, y - 1, x + 17, y, BSH); rect(im, x - 1, y - 1, x, y + 17, BSH)
    rect(im, x, y, x + 16, y + 16, hx('#101016'))
    if glow:
        g = hx(glow)
        for i in range(16):
            for (px, py) in [(x + i, y), (x + i, y + 15), (x, y + i), (x + 15, y + i)]: im.putpixel((px, py), g[:3] + (170,))
    if ghost:
        for (dx, dy) in ghost: im.putpixel((x + dx, y + dy), (255, 255, 255, 34))
def pipe(x0, y0, x1, y1):
    if y0 == y1:
        rect(im, x0, y0 - 1, x1, y0 + 2, BMID); rect(im, x0, y0 - 1, x1, y0, BHI); rect(im, x0, y0 + 1, x1, y0 + 2, BSH)
    else:
        rect(im, x0 - 1, y0, x0 + 2, y1, BMID); rect(im, x0 - 1, y0, x0, y1, BHI); rect(im, x0 + 1, y0, x0 + 2, y1, BSH)
# ghost icons (16x16 pixel lists): sword+pick, chip, dust
sword = [(3 + i, 12 - i) for i in range(10)] + [(4 + i, 12 - i) for i in range(9)] + [(2, 11), (3, 13), (1, 14), (2, 14)]
pick = [(i, 2 + abs(i - 7) // 3) for i in range(2, 14)] + [(8 + i // 2, 4 + i) for i in range(0, 10)]
chip = [(x, y) for x in range(4, 12) for y in range(4, 12) if x in (4, 11) or y in (4, 11)] + [(x, y) for x in (5, 7, 9) for y in (2, 3, 12, 13)] + [(x, y) for x in range(6, 10) for y in range(6, 10)]
dust = [(4, 10), (5, 9), (6, 10), (7, 8), (8, 9), (9, 7), (10, 9), (11, 10), (6, 12), (8, 11), (10, 12), (5, 11), (9, 11), (7, 10)]
slot(26, 20, '#B07CFF', sword + pick); slot(26, 44, '#4FD6E8', chip); slot(26, 68, '#E8483C', dust)
slot(150, 20, '#6FE39B'); slot(150, 68, '#F0C060')
# energy tank x 8..18, y 19..93 (the code fills 9..17 x 20..92)
rect(im, 7, 17, 19, 95, OUTL); rect(im, 8, 19, 18, 93, hx('#0A0B10')); rect(im, 8, 19, 9, 93, hx('#5A6070', 140))
for yy in (17, 92): rect(im, 6, yy, 20, yy + 3, BMID); rect(im, 6, yy, 20, yy + 1, BHI)
for yy in range(28, 92, 8): rect(im, 16, yy, 18, yy + 1, hx('#C9973F', 160))
# screen 48..144 x 18..78 with a brass bezel and a faint grid
rect(im, 45, 15, 147, 81, OUTL); brass_frame(im, 45, 15, 147, 81, 2)
rect(im, 48, 18, 144, 78, hx('#0D1418'))
for gx in range(48, 144, 8):
    for gy in range(18, 78): im.putpixel((gx, gy), hx('#14242A'))
for gy in range(18, 78, 8):
    for gx in range(48, 144): im.putpixel((gx, gy), hx('#14242A'))
# progress groove under the screen (the code fills 48..144 x 80..84)
rect(im, 47, 79, 145, 85, OUTL); rect(im, 48, 80, 144, 84, hx('#0A0B10'))
# pipes from the slots to the screen
pipe(44, 28, 45, 28); pipe(44, 52, 45, 52); pipe(44, 76, 45, 76)
pipe(147, 28, 148, 28); pipe(147, 76, 148, 76)
pipe(20, 56, 24, 56)
# player inventory
for row in range(3):
    for col in range(9): slot(8 + col * 18, 124 + row * 18)
for col in range(9): slot(8 + col * 18, 182)
save(im, 'textures/gui/research_station')
print('ok')
