"""Draws the textures and writes the models and the font of the resource pack.

Usage: python tools/textures.py [preview folder]      (needs Pillow)

The numbers must match pack/Icon.java, pack/Background.java and pack/ResourcePack.java; ResourcePackTest checks that.
"""
import json
import math
import random
import sys
from pathlib import Path

from PIL import Image

PACK = Path(__file__).resolve().parent.parent / "resourcepack"
ASSETS = PACK / "assets/burenchant"
FRAMES = 24
TAU = 2 * math.pi

RARITIES = ["common", "rare", "epic", "saint", "supreme"]
FIRST_BOOK, FIRST_ICON, FIRST_BACKGROUND = 861001, 861101, 0xE100


def ramp(colors):
    return [tuple(int(c[i:i + 2], 16) for i in (0, 2, 4)) for c in colors.split()]


# Darkest first.
COVER = {
    "common": ramp("2b2420 453a32 62544a 7f7064 9d8f82 bfb3a6"),
    "rare": ramp("0a1838 12295c 1b3f8c 2a5fc4 4a8cf0 8cc0ff"),
    "epic": ramp("1e0a38 35125f 531e90 7a30c8 a856f0 d79cff"),
    "saint": ramp("8a6a3e b89a63 dcc798 f2e6c8 fff8e6 ffffff"),
    "supreme": ramp("070308 14080f 230d17 381320 521a2a 7a2334"),
}
TRIM = {
    "common": ramp("4a4640 77716a a39c93 cfc9c0 f4f1ec"),
    "rare": ramp("4a5a72 7388a6 a3b8d4 d3e2f4 ffffff"),
    "epic": ramp("5a2a86 9040c8 c878f4 eab8ff ffffff"),
    "saint": ramp("8a4c10 c47c1c efae34 ffd96a fff6c4"),
    "supreme": ramp("5a0610 960c18 d8202a ff5a34 ffc060"),
}
GLOW = {
    "common": (236, 232, 224), "rare": (120, 200, 255), "epic": (226, 140, 255),
    "saint": (255, 224, 120), "supreme": (255, 70, 40),
}
PAGES = ramp("8f7f63 b9a988 ded0ae f5ebcf")
OUTLINE = (10, 7, 16)


def mix(a, b, t):
    t = max(0, min(1, t))
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def shade(colors, value):
    return colors[max(0, min(len(colors) - 1, int(value * len(colors))))]


class Canvas:
    def __init__(self, width, height):
        self.image = Image.new("RGBA", (width, height))
        self.pixels = self.image.load()
        self.width, self.height = width, height

    def put(self, x, y, color, alpha=1.0):
        """Draws over what is there."""
        x, y = round(x), round(y)
        if not (0 <= x < self.width and 0 <= y < self.height) or alpha <= 0:
            return
        r, g, b, a = self.pixels[x, y]
        a /= 255
        total = alpha + a * (1 - alpha)
        self.pixels[x, y] = tuple(round((c * alpha + o * a * (1 - alpha)) / total)
                                  for c, o in zip(color, (r, g, b))) + (round(total * 255),)

    def rect(self, x0, y0, x1, y1, color, alpha=1.0):
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.put(x, y, color, alpha)

    def frame(self, x0, y0, x1, y1, color, alpha=1.0):
        for x in range(x0, x1 + 1):
            self.put(x, y0, color, alpha)
            self.put(x, y1, color, alpha)
        for y in range(y0 + 1, y1):
            self.put(x0, y, color, alpha)
            self.put(x1, y, color, alpha)

    def solid(self, x, y):
        return 0 <= x < self.width and 0 <= y < self.height and self.pixels[x, y][3] > 200


def outlined(canvas):
    """The same picture with a dark line around it."""
    result = Canvas(canvas.width, canvas.height)
    for y in range(canvas.height):
        for x in range(canvas.width):
            if not canvas.solid(x, y) and any(canvas.solid(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                result.put(x, y, OUTLINE)
    result.image.alpha_composite(canvas.image)
    return result


# ---------------------------------------------------------------- books, 32 x 32

LEFT, TOP, RIGHT, BOTTOM = 8, 5, 22, 26


def noise(x, y, t):
    """Smooth and the same again after t grew by 1."""
    return (math.sin(x * 1.7 + TAU * t) + math.sin(y * .9 + x * .6 + TAU * 2 * t)
            + math.sin(x * .5 - y * 1.3 + TAU * t + 2)) / 6 + .5


def flame(canvas, t):
    """Fire that rises around the book."""
    colors = ramp("5a0610 a01018 e0301c ff7a28 ffc850 fff0b0")
    for x in range(1, 31):
        out = min(abs(x - LEFT + 1), abs(x - RIGHT - 3)) if not LEFT <= x <= RIGHT + 2 else 0
        beside = out > 0
        height = (22 - 2.6 * out if beside else 5) + 4 * math.sin(x * 1.9 + TAU * t) + 3 * math.sin(x * 3.1 - TAU * 2 * t)
        base = 30 if beside else TOP
        for up in range(max(0, round(height))):
            heat = 1 - up / height
            wobble = math.sin(up * .7 + x + TAU * 2 * t)
            if heat > .18 or wobble > 0:
                canvas.put(x, base - up, shade(colors, heat * .9 + .08 * wobble), min(1, .45 + heat))


def rays(canvas, t):
    """Light that turns behind the book."""
    for y in range(32):
        for x in range(32):
            dx, dy = x - 15.5, y - 15.5
            far = math.hypot(dx, dy)
            beam = math.cos(8 * math.atan2(dy, dx) - TAU * t)
            if far < 16 and beam > .35:
                canvas.put(x, y, mix((255, 246, 200), (255, 196, 70), far / 16), (1 - far / 16) * 1.25 * beam)


def wing(canvas, t):
    lift = math.sin(TAU * t) * 1.2
    for i, (length, y) in enumerate(((6, 10), (7, 12), (6, 14), (5, 16), (3, 18))):
        for step in range(length):
            rise = y - step * .75 + lift * step / 6
            color = (255, 255, 255) if step > length - 3 else (246, 232, 196) if i % 2 else (255, 246, 220)
            for x in (LEFT - 2 - step, RIGHT + 4 + step):
                canvas.put(x, rise, color)
                canvas.put(x, rise + 1, (214, 184, 120))
                canvas.put(x, rise + 2, (190, 150, 84))


def orbit(canvas, t, front):
    for i in range(3):
        angle = TAU * (t + i / 3)
        for tail in range(5):
            a = angle - tail * .16
            if (math.sin(a) > 0) == front:
                color = mix((255, 236, 255), (168, 70, 240), tail / 4)
                x, y = 15.5 + 14 * math.cos(a), 16 + 6 * math.sin(a) - 5 * math.cos(a)
                canvas.put(x, y, color, 1 - tail * .2)
                if tail == 0:
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        canvas.put(x + dx, y + dy, color, .45)


def cover(rarity, t):
    colors, trim = COVER[rarity], TRIM[rarity]
    canvas = Canvas(32, 32)
    # Pages at the right and at the bottom, seen from the upper left.
    for y in range(TOP + 1, BOTTOM + 3):
        for x in (RIGHT + 1, RIGHT + 2):
            canvas.put(x, y, PAGES[3 - (y % 3 == 0) - (x == RIGHT + 2)])
    for x in range(LEFT + 1, RIGHT + 3):
        for y in (BOTTOM + 1, BOTTOM + 2):
            canvas.put(x, y, PAGES[2 - (y == BOTTOM + 2)])
    canvas.rect(RIGHT + 3, TOP + 2, RIGHT + 3, BOTTOM + 3, colors[1])
    canvas.rect(LEFT + 1, BOTTOM + 3, RIGHT + 3, BOTTOM + 3, colors[0])
    for y in range(TOP, BOTTOM + 1):
        for x in range(LEFT, RIGHT + 1):
            light = .78 - .3 * (y - TOP) / 21 - .22 * (x - LEFT) / 14 + .05 * ((x * 7 + y * 13) % 5 == 0)
            canvas.put(x, y, shade(colors, light))
    # Spine.
    for y in range(TOP, BOTTOM + 1):
        canvas.put(LEFT, y, colors[1])
        canvas.put(LEFT + 1, y, colors[3 if y % 7 else 1])
        canvas.put(LEFT + 2, y, colors[0])
    for x in range(LEFT, RIGHT + 1):
        canvas.put(x, TOP, colors[4])
    for y in (TOP + 4, BOTTOM - 4):
        canvas.rect(LEFT, y, LEFT + 2, y, trim[3])
        canvas.rect(LEFT, y + 1, LEFT + 2, y + 1, trim[1])
    if rarity != "common":
        x0 = LEFT + 3
        canvas.frame(x0 + 1, TOP + 1, RIGHT - 1, BOTTOM - 1, trim[1])
        size = 2 if rarity == "rare" else 3
        for a in range(size + 1):
            for b in range(size + 1 - a):
                tone = trim[4 if a + b == 0 else 3 if a + b < size else 2]
                canvas.put(x0 + a, TOP + b, tone)
                canvas.put(RIGHT - a, TOP + b, tone)
                canvas.put(x0 + a, BOTTOM - b, tone)
                canvas.put(RIGHT - a, BOTTOM - b, tone)
    return canvas


def emblem(canvas, rarity, t):
    """The sign on the cover, 9 x 9 around its middle."""
    glow, trim = GLOW[rarity], TRIM[rarity]
    cx, cy = 17, 16
    pulse = .5 + .5 * math.sin(TAU * t)
    for y in range(TOP + 2, BOTTOM - 1):
        for x in range(LEFT + 4, RIGHT):
            dx, dy = x - cx, y - cy
            far = math.hypot(dx, dy)
            if far < 7:
                canvas.put(x, y, glow, (.16 + .22 * pulse) * (1 - far / 7))
    points = []
    if rarity == "common":
        points = [(0, -4), (0, -3), (0, -2), (0, -1), (0, 0), (0, 1), (0, 2), (0, 3), (1, -3), (2, -2), (1, -1),
                  (-1, 0), (-2, 1), (-1, 2)]
    elif rarity == "rare":
        for dy in range(-5, 6):
            for dx in range(-3, 4):
                if abs(dx) / 3.4 + abs(dy) / 5.4 <= 1:
                    facet = .85 if dx < 0 and dy < 0 else .6 if dx < 0 else .45 if dy < 0 else .25
                    canvas.put(cx + dx, cy + dy, shade(ramp("1c4c9c 2f86dc 6cc4ff c4ecff ffffff"), facet + .15 * pulse))
        return
    elif rarity == "epic":
        for dy in range(-3, 4):
            for dx in range(-4, 5):
                edge = abs(dx) / 4.6 + (dy / 3.4) ** 2
                if edge <= 1:
                    pupil = abs(dx - round(1.6 * math.sin(TAU * t))) <= .5 and abs(dy) < 3
                    canvas.put(cx + dx, cy + dy, (40, 6, 70) if pupil else trim[3] if edge < .55 else trim[2])
        for dx in (-3, 0, 3):
            canvas.put(cx + dx, cy - 6 + abs(dx) // 3, trim[3], .5 + .5 * pulse)
            canvas.put(cx + dx, cy + 6 - abs(dx) // 3, trim[3], 1 - .5 * pulse)
        return
    elif rarity == "saint":
        for i in range(-5, 6):
            canvas.put(cx, cy + i, trim[1])
            canvas.put(cx + 1, cy + i, trim[2])
        for i in range(-3, 5):
            canvas.put(cx + i, cy - 1, trim[2])
            canvas.put(cx + i, cy, trim[1])
        for dx, dy in ((0, -1), (1, -1), (0, 0), (1, 0)):
            canvas.put(cx + dx, cy + dy, mix(trim[4], (255, 255, 255), pulse))
        for dx, dy in ((-2, -3), (3, -3), (-2, 2), (3, 2)):
            canvas.put(cx + dx, cy + dy, trim[2], .4 + .6 * pulse)
        return
    elif rarity == "supreme":
        # An eye that closes for a moment.
        opening = 1 if t < .8 else abs(math.cos((t - .8) / .2 * math.pi))
        for dy in range(-4, 5):
            for dx in range(-4, 5):
                height = 3.6 * opening * (1 - (dx / 4.8) ** 2)
                if abs(dy) <= height:
                    slit = abs(dx) <= .5 * (1 - abs(dy) / 5) + .1
                    canvas.put(cx + dx, cy + dy, (20, 0, 4) if slit
                               else trim[4] if abs(dx) + abs(dy) < 3 else trim[3] if abs(dx) < 3 else trim[2])
                elif abs(dy) <= height + 1:
                    canvas.put(cx + dx, cy + dy, trim[1])
        # Cracks with glowing magma.
        for i, (dx, dy) in enumerate(((-4, -8), (-3, -7), (-3, -6), (-2, -5), (3, -7), (3, -6), (4, -5), (-4, 5), (-3, 6),
                                      (-3, 7), (-2, 8), (2, 5), (3, 6), (3, 7), (4, 8))):
            canvas.put(cx + dx, cy + dy, shade(trim, .35 + .6 * (.5 + .5 * math.sin(TAU * (t + i / 15)))))
        return
    for dx, dy in points:
        canvas.put(cx + dx, cy + dy, mix(trim[2], glow, .35 + .65 * pulse))


def shimmer(canvas, t, strength):
    """A band of light that runs over the cover."""
    way = -12 + 58 * t
    for y in range(TOP, BOTTOM + 1):
        for x in range(LEFT, RIGHT + 1):
            near = abs(x + y * .6 - way)
            if near < 3:
                canvas.put(x, y, (255, 255, 255), strength * (1 - near / 3))


def book(rarity, frame):
    t = frame / FRAMES
    back = Canvas(32, 32)
    if rarity == "supreme":
        flame(back, t)
    elif rarity == "saint":
        rays(back, t)
    elif rarity == "epic":
        orbit(back, t, False)
    front = cover(rarity, t)
    emblem(front, rarity, t)
    if rarity in ("rare", "saint"):
        shimmer(front, t, .55 if rarity == "rare" else .4)
    if rarity == "supreme":
        # Horns.
        for side in (1, -1):
            for x, y in ((0, 0), (1, 0), (2, 0), (1, -1), (2, -1), (3, -1), (2, -2), (3, -2), (3, -3)):
                canvas_x = (LEFT + 4 - x) if side == 1 else (RIGHT - 3 + x)
                front.put(canvas_x, TOP - 1 + y, TRIM["supreme"][min(4, 1 + abs(y))])
    front = outlined(front)
    if rarity == "saint":
        wings = Canvas(32, 32)
        wing(wings, t)
        back.image.alpha_composite(outlined(wings).image)
    back.image.alpha_composite(front.image)
    if rarity == "epic":
        orbit(back, t, True)
    elif rarity == "saint":
        halo = [(x, 0) for x in range(12, 20)] + [(20, 1), (21, 2), (20, 3)] + [(x, 4) for x in range(19, 11, -1)] \
            + [(11, 3), (10, 2), (11, 1)]
        for i, (x, y) in enumerate(halo):
            light = .5 + .5 * math.cos(TAU * (i / len(halo) - t))
            back.put(x, y, mix((240, 170, 40), (255, 255, 230), light))
    elif rarity == "supreme":
        for i in range(5):
            age = (t * 2 + i / 5) % 1
            back.put(5 + (i * 11) % 24 + math.sin(age * 6 + i), 28 - 26 * age, (255, 170 - 90 * age, 60), 1 - age)
    elif rarity == "common":
        for i in range(2):
            age = (t + i / 2) % 1
            back.put(5 + 21 * i, 22 - 12 * age, GLOW["common"], .8 * math.sin(math.pi * age))
    return back.image


# ---------------------------------------------------------------- gems, 16 x 16

def gem(rarity, frame):
    t = frame / FRAMES
    colors = {"common": ramp("6c665e 948d84 bab3a9 dcd7cf ffffff"), "rare": ramp("123a8c 1f64cc 459cf4 90ccff ffffff"),
              "epic": ramp("4a1488 7a2ccc aa58f0 d8a0ff ffffff"), "saint": ramp("a8620c dc961c ffc844 ffe88c ffffff"),
              "supreme": ramp("3c040c 8a0c18 d8242a ff6a3c ffd890")}[rarity]
    inside = {
        "common": lambda x, y: math.hypot(x, y) / 5.2,
        "rare": lambda x, y: abs(x) / 5 + abs(y) / 7,
        "epic": lambda x, y: max(abs(x) / 5.4, abs(y) / 6.4, (abs(x) + abs(y)) / 8.6),
        "saint": lambda x, y: min(1.2, (abs(x) / 7) ** .62 + (abs(y) / 7) ** .62),
        "supreme": lambda x, y: min(1.3, math.hypot(x, y) / (5.4 + 1.6 * math.cos(6 * math.atan2(y, x)))),
    }[rarity]
    canvas = Canvas(16, 16)
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            depth = inside(dx, dy)
            if depth <= 1:
                facet = .5 + (.25 if dx < 0 else -.1) + (.2 if dy < 0 else -.15)
                if depth < .45:
                    facet += .12
                gleam = abs(dx + dy * .6 - (-14 + 28 * t))
                canvas.put(x, y, mix(shade(colors, min(.95, facet)), (255, 255, 255), .7 * (1 - gleam / 2.5)))
    canvas = outlined(canvas)
    if rarity == "supreme":
        for y in range(16):
            for x in range(16):
                dx, dy = x - 7.5, y - 7.5
                if math.hypot(dx, dy) < 2.4:
                    canvas.put(x, y, (255, 236, 170), .5 + .5 * math.sin(TAU * t))
    return canvas.image


# ---------------------------------------------------------------- buttons, 16 x 16

GOLD = "7a4410 b87420 e8a838 ffd46c fff2b8"
ICONS = {
    "back": (GOLD, """
......##
.....###
....####
...#####
..############
.#############
##############
.#############
..############
...#####
....####
.....###
......##"""),
    "close": ("5a0c14 9c1a22 d83a38 ff7060 ffc0a8", """
.##........##
####......####
#####....#####
.#####..#####
..##########
...########
....######
....######
...########
..##########
.#####..#####
#####....#####
####......####
.##........##"""),
    "previous": (GOLD, """
.......###
......####
.....####
....####
...####
..####
.####
..####
...####
....####
.....####
......####
.......###"""),
    "next": (GOLD, """
...###
...####
....####
.....####
......####
.......####
........####
.......####
......####
.....####
....####
...####
...###"""),
    "page": ("8f7f63 b9a988 ded0ae f5ebcf ffffff", """
.############
##.#########.#
##.##########
...#o##oo#o#
...#########
...#oo#o##o#
...#########
...#o#ooo#o#
...#########
...#oo##o#o#
...#########
.##########.##
##########.###
.############"""),
    "browse": ("35125f 5a2a9c 8848d8 b888ff f0e0ff", """

.####....####
######..######
#oooo#..#oooo#
#o##oo##oo##o#
#oooo####oooo#
#o#oo####o##o#
#oooo####oooo#
#o##o####oo#o#
#oooo####oooo#
######..######
.############
......##"""),
    "help": ("123a6c 1f66b0 409ce8 88ccff e0f6ff", """
...#######
..#########
.####...####
.###.....###
.........###
........####
......#####
.....####
.....###
.....###

.....###
.....###"""),
    "admin": ("5a1a10 9a3420 d8603c ff9c70 ffdcc0", """
.....####
..#..####..#
.############
.############
..####..####
####......####
###........###
###........###
####......####
..####..####
.############
.############
..#..####..#
.....####"""),
    "category": ("1c5a3a 2f8a58 54c080 98e8b4 e4ffee", """
######..######
######..######
##oo##..##oo##
##oo##..##oo##
######..######
######..######


######..######
######..######
##oo##..##oo##
##oo##..##oo##
######..######
######..######"""),
    "rarity": ("3a3a5c 6c70a4 a4acd8 d8e0ff ffffff", """
...########
..#o##oo##o#
.#oo##oo##oo#
##############
.#oo#oooo#oo#
.##oo#oo#oo##
..#oo#oo#oo#
...#oo##oo#
...##o##o##
....#o##o#
....######
.....####
......##"""),
    "search": ("4a5468 76849c a8b8d0 d8e4f4 ffffff", """
...#####
..#######
.##ooooo##
##ooooooo##
##ooooooo##
##ooooooo##
##ooooooo##
.##ooooo##
..#########
...#########
........####
.........####
..........###
...........#"""),
    "held": ("2c3c54 56708c 8cacc4 c4e0f0 ffffff", """
...........###
..........####
.........####
........####
.......####
......####
.##..####
.#######
..#####
..####
.######
###..##
###
.#"""),
    "new": ("8a5a0c c8901c ffc83c ffec90 ffffff", """
......##
......##
......##
.....####
.....####
...########
##############
##############
...########
.....####
.....####
......##
......##
......##"""),
    "source": ("5a3818 8a5c2c bc8848 e4bc7c fff0c8", """
....######
..##########
.###oooooo###
.##ooooooor##
##ooooooorro##
##oooooorroo##
##ooooorrooo##
##ooowwroooo##
##oowwoooooo##
##owwooooooo##
.##wooooooo##
.###oooooo###
..##########
....######"""),
}
ICON_NAMES = list(ICONS) + ["gem_" + rarity for rarity in RARITIES]


def button(name):
    colors, rows = ICONS[name]
    colors = ramp(colors)
    rows = rows.split("\n")[1:]
    canvas = Canvas(16, 16)
    top = (16 - len(rows)) // 2
    left = (16 - max(map(len, rows))) // 2
    filled = {(x, y) for y, row in enumerate(rows) for x, sign in enumerate(row) if sign != "."}
    for y, row in enumerate(rows):
        for x, sign in enumerate(row):
            if sign == "#":
                light = .72 - .45 * y / len(rows)
                if (x, y - 1) not in filled or (x - 1, y) not in filled:
                    light += .22
                if (x, y + 1) not in filled:
                    light -= .2
                canvas.put(left + x, top + y, shade(colors, light))
            elif sign == "o":
                canvas.put(left + x, top + y, {"page": colors[0], "browse": (246, 236, 212), "search": (120, 190, 232),
                                               "category": (24, 60, 44), "rarity": mix((120, 210, 255), (240, 130, 255), x / 13),
                                               "source": (244, 234, 208)}[name])
            elif sign == "r":
                canvas.put(left + x, top + y, (216, 40, 40))
            elif sign == "w":
                canvas.put(left + x, top + y, (70, 80, 110))
    return outlined(canvas).image


# ---------------------------------------------------------------- menus, one pixel of the texture is one of the menu

GUI = {
    # base dark, base light, frame, light for the pattern
    "arcane": (ramp("0e0a1c 1c1436"), ramp("3c220c 7a4c18 c48a30 f4c860 fff0b4"), (150, 110, 230)),
    "common": (ramp("15120f 2a2521"), ramp("2c2825 5c564f 928a80 c8c0b4 f4f0e8"), (190, 180, 165)),
    "rare": (ramp("070f22 10244c"), ramp("0c2450 1f50a0 3f8ae0 84c4ff e4f6ff"), (90, 170, 255)),
    "epic": (ramp("120620 2a1048"), ramp("30105c 6826ac a04ce8 d494ff f8e4ff"), (210, 120, 255)),
    "saint": (ramp("2a1e0e 4c3a1c"), ramp("6a3c0c b07820 e8b03c ffdf84 fffbe0"), (255, 226, 140)),
    "supreme": (ramp("0c0306 2a080e"), ramp("38060c 80101a d02a28 ff7038 ffd070"), (255, 80, 40)),
}


class Panel(Canvas):
    def __init__(self, rows, theme):
        super().__init__(176, 114 + 18 * rows)
        self.rows, self.theme = rows, theme
        (self.dark, self.light), self.gold, self.glow = GUI[theme]
        self.random = random.Random(theme + str(rows))
        self.base()

    def base(self):
        w, h = self.width, self.height
        for y in range(h):
            for x in range(w):
                middle = 1 - math.hypot((x - w / 2) / (w / 2), (y - 40) / h)
                grain = .07 * ((x * 31 + y * 17 + x * y) % 7 == 0)
                self.put(x, y, mix(self.dark, self.light, middle * .95 + grain))
        self.pattern()
        # Frame: dark, three tones of metal, dark.
        for depth, color in enumerate((OUTLINE, self.gold[2], self.gold[3], self.gold[1], OUTLINE)):
            self.frame(depth, depth, w - 1 - depth, h - 1 - depth, color)
        for cx, cy in ((4, 4), (w - 5, 4), (4, h - 5), (w - 5, h - 5)):
            for dy in range(-5, 6):
                for dx in range(-5, 6):
                    far = abs(dx) + abs(dy)
                    if far <= 5:
                        self.put(cx + dx, cy + dy, OUTLINE if far == 5 else self.gold[4 if far == 0 else 3 if dy < 0 else 1]
                                 if far > 2 else mix(self.glow, (255, 255, 255), .5 if far == 0 else .1))
        # Rounded like the menu of the game, which must stay hidden behind this one.
        for x, y in ((0, 0), (1, 0), (0, 1), (w - 1, 0), (w - 2, 0), (w - 1, 1), (0, h - 1), (1, h - 1), (0, h - 2),
                     (w - 1, h - 1), (w - 2, h - 1), (w - 1, h - 2)):
            self.pixels[x, y] = OUTLINE + (255,)
        # The game writes "Inventory" here in dark gray.
        top = h - 97
        self.rect(5, top, w - 6, top + 12, self.gold[3])
        self.rect(5, top + 1, w - 6, top + 11, mix(self.gold[3], (244, 232, 204), .62))
        self.rect(5, top, w - 6, top, self.gold[4])
        self.rect(5, top + 12, w - 6, top + 12, self.gold[0])
        for column in range(9):
            for row in range(3):
                self.slot(column, h - 83 + 18 * row)
            self.slot(column, h - 25)

    def pattern(self):
        """Signs in the background, different for each rarity."""
        w, h = self.width, self.height
        if self.theme == "rare":
            for y in range(6, h - 97):
                for x in range(6, w - 6):
                    wave = math.sin(x / 9 + 2.4 * math.sin(y / 13)) + math.sin(y / 5 + x / 21)
                    if .92 < wave < 1.12:
                        self.put(x, y, self.glow, .16)
        elif self.theme == "saint":
            for y in range(5, h - 97):
                for x in range(5, w - 5):
                    beam = math.cos(18 * math.atan2(y - 26, x - 87.5))
                    if beam > .1:
                        self.put(x, y, self.glow, .2 * beam * max(0, 1 - math.hypot(x - 87.5, y - 26) / 105))
        elif self.theme == "supreme":
            for x in range(5, w - 5):
                height = 12 + 9 * math.sin(x / 7) + 6 * math.sin(x / 2.9 + 1) + 4 * math.sin(x * 1.3)
                for up in range(max(0, int(height))):
                    self.put(x, h - 98 - up, shade(self.gold, .75 * (1 - up / 32)), .75 * (1 - up / max(1, height)) + .1)
            for _ in range(36):
                self.put(self.random.randrange(8, w - 8), self.random.randrange(18, h - 105), self.gold[3], .5)
        elif self.theme in ("epic", "arcane"):
            stars = [(self.random.randrange(9, w - 9), self.random.randrange(18, h - 101)) for _ in range(26 + 5 * self.rows)]
            for index, (x, y) in enumerate(stars):
                self.put(x, y, mix(self.glow, (255, 255, 255), .5), .75)
                if index % 4 == 0:
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                        self.put(x + dx, y + dy, self.glow, .35)
                near = min((s for s in stars[index + 1:]), key=lambda s: math.dist(s, (x, y)), default=None)
                if near and math.dist(near, (x, y)) < 26:
                    self.line(x, y, *near, self.glow, .16)
        else:
            for y in range(6, h - 97):
                for x in range(6, w - 6):
                    if (x + y) % 16 == 0 or (x - y) % 16 == 0:
                        self.put(x, y, self.glow, .07)

    def line(self, x0, y0, x1, y1, color, alpha):
        steps = max(1, round(max(abs(x1 - x0), abs(y1 - y0))))
        for i in range(steps + 1):
            self.put(x0 + (x1 - x0) * i / steps, y0 + (y1 - y0) * i / steps, color, alpha)

    def slot(self, column, top):
        """An 18 x 18 frame around the place of an item."""
        x, y = 7 + 18 * column, top
        self.rect(x + 1, y + 1, x + 16, y + 16, mix(self.dark, (0, 0, 0), .35))
        for i in range(17):
            self.put(x + i, y, mix(self.dark, (0, 0, 0), .7))
            self.put(x, y + i, mix(self.dark, (0, 0, 0), .7))
            self.put(x + 1 + i, y + 17, mix(self.light, self.gold[2], .45))
            self.put(x + 17, y + 1 + i, mix(self.light, self.gold[2], .45))

    def slots(self, *numbers):
        for number in numbers:
            self.slot(number % 9, 17 + 18 * (number // 9))

    def title(self):
        self.rect(6, 5, self.width - 7, 14, mix(self.dark, (0, 0, 0), .45), .85)
        for x in range(8, self.width - 8):
            self.put(x, 15, self.gold[2], .9 * (1 - abs(x - 87.5) / 84))

    def medallion(self, number, radius):
        """Rings with runes around an item."""
        cx, cy = 16 + 18 * (number % 9) - .5, 26 + 18 * (number // 9) - .5
        for y in range(round(cy) - radius - 2, round(cy) + radius + 3):
            for x in range(round(cx) - radius - 2, round(cx) + radius + 3):
                far = math.hypot(x - cx, y - cy)
                turn = math.atan2(y - cy, x - cx)
                if far <= radius - 4.5:
                    self.put(x, y, mix(self.dark, (0, 0, 0), .4))
                    self.put(x, y, self.glow, .3 * (1 - far / radius))
                elif far <= radius - 3.5:
                    self.put(x, y, self.gold[2])
                elif far <= radius - .5:
                    self.put(x, y, self.gold[0])
                    if math.cos(turn * 12) > .55:
                        self.put(x, y, self.glow, .8)
                elif far <= radius + .5:
                    self.put(x, y, self.gold[3 if y < cy else 1])
        for angle in range(0, 360, 90):
            x, y = cx + radius * math.cos(math.radians(angle)), cy + radius * math.sin(math.radians(angle))
            for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                self.put(x + dx, y + dy, self.gold[4 if (dx, dy) == (0, 0) else 3])


def plain(rows):
    panel = Panel(rows, "arcane")
    panel.title()
    panel.slots(*range(rows * 9))
    return panel


def main_menu(*places):
    panel = Panel(3, "arcane")
    panel.title()
    for a, b in zip(places, places[1:]):
        x0, x1, y = 16 + 18 * (a % 9), 16 + 18 * (b % 9), 43
        for x in range(x0, x1):
            panel.put(x, y, panel.gold[3])
            panel.put(x, y + 1, panel.gold[1])
    for place in places:
        panel.medallion(place, 16)
    panel.slots(26)
    return panel


def browser():
    panel = Panel(6, "arcane")
    panel.title()
    panel.slots(*range(36))
    panel.rect(6, 90, 169, 124, mix(panel.dark, (0, 0, 0), .3), .75)
    for x in range(6, 170):
        panel.put(x, 89, panel.gold[2], .9)
        panel.put(x, 107, panel.gold[1], .35)
    panel.slots(37, 38, 39, 41, 42, 43, 45, 48, 49, 50, 53)
    return panel


def detail(rarity):
    panel = Panel(3, rarity)
    panel.title()
    panel.medallion(4, 13)
    panel.slots(18, 26)
    return panel


BACKGROUNDS = {
    "rows_2": lambda: plain(2), "rows_3": lambda: plain(3), "rows_4": lambda: plain(4), "rows_5": lambda: plain(5),
    "rows_6": lambda: plain(6), "main": lambda: main_menu(11, 13), "main_admin": lambda: main_menu(11, 13, 15),
    "browser": browser, **{"detail_" + rarity: (lambda r=rarity: detail(r)) for rarity in RARITIES},
}


# ---------------------------------------------------------------- files

def write(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(content, indent=2) + "\n", encoding="utf-8", newline="\n")


def save(image, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path, optimize=True)


def item(name, frames):
    """Saves a texture, animated if it has several frames, and its model."""
    size = frames[0].width
    sheet = Image.new("RGBA", (size, size * len(frames)))
    for index, frame in enumerate(frames):
        sheet.paste(frame, (0, size * index))
    path = ASSETS / f"textures/item/{name}.png"
    save(sheet, path)
    if len(frames) > 1:
        write(path.with_name(name + ".png.mcmeta"), {"animation": {"frametime": 2}})
    write(ASSETS / f"models/item/{name}.json",
          {"parent": "minecraft:item/generated", "textures": {"layer0": f"burenchant:item/{name}"}})


def main():
    books = {rarity: [book(rarity, frame) for frame in range(FRAMES)] for rarity in RARITIES}
    icons = {name: [button(name)] for name in ICONS}
    icons.update({"gem_" + rarity: [gem(rarity, frame) for frame in range(FRAMES)] for rarity in RARITIES})
    panels = {name: draw() for name, draw in BACKGROUNDS.items()}

    models = [(FIRST_BOOK + i, "book_" + rarity) for i, rarity in enumerate(RARITIES)]
    models.append((FIRST_BOOK + len(RARITIES), None))
    models += [(FIRST_ICON + i, "icon_" + name) for i, name in enumerate(ICON_NAMES)]
    models.append((FIRST_ICON + len(ICON_NAMES), None))
    for rarity, frames in books.items():
        item("book_" + rarity, frames)
    for name, frames in icons.items():
        item("icon_" + name, frames)
    # Up to 1.21.3 the model of the enchanted book decides, since 1.21.4 the item definition does. Numbers of other
    # plugins keep the book of the game.
    write(ASSETS / "models/item/plain_book.json",
          {"parent": "minecraft:item/generated", "textures": {"layer0": "minecraft:item/enchanted_book"}})
    write(PACK / "assets/minecraft/models/item/enchanted_book.json", {
        "parent": "minecraft:item/generated", "textures": {"layer0": "minecraft:item/enchanted_book"},
        "overrides": [{"predicate": {"custom_model_data": number}, "model": f"burenchant:item/{name or 'plain_book'}"}
                      for number, name in models]})
    vanilla = {"type": "minecraft:model", "model": "minecraft:item/enchanted_book"}
    write(PACK / "assets/minecraft/items/enchanted_book.json", {"model": {
        "type": "minecraft:range_dispatch", "property": "minecraft:custom_model_data", "index": 0, "fallback": vanilla,
        "entries": [{"threshold": number, "model": {"type": "minecraft:model", "model": f"burenchant:item/{name}"}
                     if name else vanilla} for number, name in models]}})

    providers = [{"type": "space", "advances": {"\ue000": -8, "\ue001": -169}}]
    for index, (name, panel) in enumerate(panels.items()):
        save(panel.image, ASSETS / f"textures/gui/{name}.png")
        providers.append({"type": "bitmap", "file": f"burenchant:gui/{name}.png", "ascent": 13, "height": panel.height,
                          "chars": [chr(FIRST_BACKGROUND + index)]})
    write(ASSETS / "font/menu.json", {"providers": providers})
    # 34 is 1.21. Newer games read the range at the end, older ones the one in the middle.
    write(PACK / "pack.mcmeta", {"pack": {"description": "BurEnchant books and menus", "pack_format": 34,
                                          "supported_formats": [34, 999], "min_format": 34, "max_format": 999}})
    save(books["supreme"][0].resize((128, 128), Image.NEAREST), PACK / "pack.png")

    if len(sys.argv) > 1:
        preview(Path(sys.argv[1]), books, icons, panels)


def preview(folder, books, icons, panels):
    """Shows the menus the way the game draws them, without texts and items of the game."""
    folder.mkdir(parents=True, exist_ok=True)
    layouts = {
        "main_admin": {11: "browse", 13: "help", 15: "admin", 26: "close"},
        "browser": {**{i: RARITIES[i * 7 % 5] for i in range(36)}, 37: "category", 38: "gem_supreme", 39: "source",
                    41: "new", 42: "held", 43: "search", 45: "back", 48: "previous", 49: "page", 50: "next", 53: "close"},
        **{"detail_" + rarity: {4: rarity, 18: "back", 26: "close"} for rarity in RARITIES},
        "rows_4": {0: "gem_common", 1: "gem_rare", 2: "gem_epic", 3: "gem_saint", 4: "gem_supreme", 5: "rarity", 27: "back"},
    }
    names = list(layouts)
    scale, columns = 2, 4
    animation = []
    for frame in range(FRAMES):
        sheet = Image.new("RGBA", (columns * 186 * scale, 2 * 232 * scale), (70, 74, 84, 255))
        for index, name in enumerate(names):
            picture = panels[name].image.copy().resize((176 * scale, panels[name].height * scale), Image.NEAREST)
            for slot, content in layouts[name].items():
                frames = books.get(content) or icons[content]
                icon = frames[frame % len(frames)].resize((16 * scale, 16 * scale), Image.NEAREST)
                picture.alpha_composite(icon, ((8 + 18 * (slot % 9)) * scale, (18 + 18 * (slot // 9)) * scale))
            sheet.alpha_composite(picture, ((index % columns * 186 + 5) * scale, (index // columns * 232 + 5) * scale))
        animation.append(sheet.convert("RGB"))
    animation[0].save(folder / "menus.png")
    animation[0].save(folder / "menus.gif", save_all=True, append_images=animation[1:], duration=100, loop=0)

    zoom = 8
    strip = []
    for frame in range(FRAMES):
        sheet = Image.new("RGBA", (5 * 34 * zoom, 52 * zoom), (34, 30, 46, 255))
        for index, rarity in enumerate(RARITIES):
            sheet.alpha_composite(books[rarity][frame].resize((32 * zoom, 32 * zoom), Image.NEAREST),
                                  ((index * 34 + 1) * zoom, zoom))
            sheet.alpha_composite(icons["gem_" + rarity][frame].resize((16 * zoom, 16 * zoom), Image.NEAREST),
                                  ((index * 34 + 9) * zoom, 35 * zoom))
        strip.append(sheet.convert("RGB"))
    strip[0].save(folder / "books.png")
    strip[0].save(folder / "books.gif", save_all=True, append_images=strip[1:], duration=100, loop=0)

    sheet = Image.new("RGBA", (7 * 18 * 6, 2 * 18 * 6), (34, 30, 46, 255))
    for index, name in enumerate(ICONS):
        sheet.alpha_composite(icons[name][0].resize((96, 96), Image.NEAREST),
                              (index % 7 * 108 + 6, index // 7 * 108 + 6))
    sheet.convert("RGB").save(folder / "icons.png")


if __name__ == "__main__":
    main()
