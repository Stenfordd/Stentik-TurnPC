# 3.6.1: the thin look of our screens (1 px lines, dark iron), the same colours as client/BrassSkin.java gives other mods' screens.
import json, random, sys
from PIL import Image
OUT = 'src/main/resources/assets/ctccore/textures/gui/sprites/ui/'
R = random.Random(3)
def hx(h, a=255): return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)
INK, LIGHT, LINE, DARK, PLATE, FLOOR, DEEP = map(hx, ['0D0B0F', 'B07C30', '8A5E26', '5E3C16', '2B2830', '1C191F', '120F14'])
def rect(m, x0, y0, x1, y1, c):
    for y in range(y0, y1):
        for x in range(x0, x1): m.putpixel((x, y), c)
def save(m, name, border):
    m.save(OUT + name + '.png')
    json.dump({"gui": {"scaling": {"type": "nine_slice", "width": m.width, "height": m.height, "border": border}}}, open(OUT + name + '.png.mcmeta', 'w'))
def edge(m, x0, y0, x1, y1, tl, br):
    rect(m, x0, y0, x1 - 1, y0 + 1, tl); rect(m, x0, y0, x0 + 1, y1 - 1, tl); rect(m, x0 + 1, y1 - 1, x1, y1, br); rect(m, x1 - 1, y0 + 1, x1, y1, br)
    m.putpixel((x1 - 1, y0), DARK); m.putpixel((x0, y1 - 1), DARK)
m = Image.new('RGBA', (32, 32), PLATE)   # panel: outline, one light and one dark line
edge(m, 0, 0, 32, 32, INK, INK); m.putpixel((31, 0), INK); m.putpixel((0, 31), INK)
edge(m, 1, 1, 31, 31, LIGHT, DARK); edge(m, 2, 2, 30, 30, hx('3A2F2A'), hx('1F1C22')); m.putpixel((29, 2), PLATE); m.putpixel((2, 29), PLATE)
for p in ((0, 0), (31, 0), (0, 31), (31, 31)): m.putpixel(p, (0, 0, 0, 0))
save(m, 'panel', 5)
m = Image.new('RGBA', (18, 18), FLOOR); edge(m, 0, 0, 18, 18, DEEP, LINE); m.putpixel((17, 0), DARK); m.putpixel((0, 17), DARK); save(m, 'socket', 3)
m = Image.new('RGBA', (16, 16), hx('211E25')); edge(m, 0, 0, 16, 16, DEEP, hx('3E3022')); m.putpixel((15, 0), hx('211E25')); m.putpixel((0, 15), hx('211E25')); save(m, 'inset', 3)
m = Image.new('RGBA', (24, 12), FLOOR); edge(m, 0, 0, 24, 12, LINE, LINE); m.putpixel((23, 0), LINE); m.putpixel((0, 11), LINE); save(m, 'header', 3)
m = Image.new('RGBA', (24, 16), hx('25222A')); edge(m, 0, 0, 24, 16, DARK, DARK); save(m, 'row', 3)
m = Image.new('RGBA', (24, 15), PLATE); edge(m, 0, 0, 24, 15, DARK, DARK); save(m, 'tab_off', 3)
m = Image.new('RGBA', (24, 15), hx('C4903C')); edge(m, 0, 0, 24, 15, hx('E2B55E'), LINE); m.putpixel((23, 0), hx('C4903C')); m.putpixel((0, 14), hx('C4903C')); save(m, 'tab_on', 3)
m = Image.new('RGBA', (16, 16), hx('25222A')); edge(m, 0, 0, 16, 16, INK, INK); m.putpixel((15, 0), INK); m.putpixel((0, 15), INK); edge(m, 1, 1, 15, 15, LIGHT, DARK); save(m, 'button', 4)
m = Image.new('RGBA', (32, 8), (0, 0, 0, 0)); rect(m, 2, 0, 30, 8, hx('0C0A0E')); edge(m, 2, 0, 30, 8, LINE, LINE); m.putpixel((29, 0), LINE); m.putpixel((2, 7), LINE)
rect(m, 2, 0, 4, 8, LIGHT); rect(m, 28, 0, 30, 8, LIGHT); rect(m, 2, 7, 4, 8, DARK); rect(m, 28, 7, 30, 8, DARK); save(m, 'bar', {"left": 5, "top": 2, "right": 5, "bottom": 2})
