"""Build the original Operación Ceniza game atlas. Run from project root with Pillow and NumPy."""
from PIL import Image, ImageDraw, ImageColor
import numpy as np
from random import Random
from math import sin, pi
from pathlib import Path

assets = Path('app/src/main/assets')
rng = Random(17)
noise = np.random.default_rng(17)
atlas = Image.new('RGBA', (1024, 2048))
dark = '#151917'
steel = '#666e68'
light = '#c9c6a9'
red = '#9a3827'
amber = '#ffcb62'
olive = '#778058'
bone = '#c4b38b'


def tone(color, delta):
    return tuple(max(0, min(255, c + delta)) for c in ImageColor.getrgb(color))


def begin():
    global sprite, draw
    sprite = Image.new('RGBA', (128, 128))
    draw = ImageDraw.Draw(sprite)


def finish(row, col):
    values = np.array(sprite)
    values[:, :, :3] = np.clip(values[:, :, :3] + noise.normal(0, 7, (128, 128, 1)), 0, 255)
    atlas.paste(Image.fromarray(values), (col * 128, row * 128))


def pad(x, y, w, h, color, radius=4):
    for offset, fill in [(3, '#090d0d'), (1, tone(color, -38)), (0, color)]:
        draw.rounded_rectangle((x, y + offset, x + w, y + h + offset), radius, fill)
    draw.line((x + radius, y + 1, x + w - radius, y + 1), tone(color, 44), 2)


def ball(x, y, w, h, color):
    for r, k, shift in [(2, -88, 2), (0, -38, 0), (-2, 0, -1), (-5, 23, -3)]:
        if min(w, h) + r > 0:
            draw.ellipse((x - w - r + shift, y - h - r + shift, x + w + r + shift, y + h + r + shift), tone(color, k))


def limb(points, color, width):
    draw.line(points, dark, width + 5, joint='curve')
    draw.line(points, color, width, joint='curve')
    draw.line([(x, y - width // 4) for x, y in points], tone(color, 30), width // 4)


# Independent boots, torso, eight civilian/armoured bodies, hound, parasite and three bosses.
for row, cloth in enumerate(['#555939', olive, '#875348', '#b99443', '#9c4c49', '#644336',
                             '#435564', '#78623c', '#71443b', '#a8a06a', '#655a47', '#94a144',
                             '#414f46', '#605846']):
    for frame in range(8):
        begin()
        phase = sin(frame * pi / 4)
        skin = '#a69a73' if row != 9 else '#bebbbb'
        if row == 0:
            for side in (-1, 1):
                y = 64 + side * 13
                x = 56 + int(29 * phase * side)
                pad(x - 9, y - 9, 26, 15, '#322f29')
                limb([(63, y), (x, y)], cloth, 16)
                pad(x, y - 7, 11, 12, '#525648')
        elif row in (5, 13):
            for side in (-1, 1):
                for i in (-1, 1):
                    limb([(61 + 17 * i, 64 + side * 9), (57 + i * 22 + int(14 * phase * side * i), 64 + side * 22)], cloth, 8)
            limb([(42, 64), (21, 64), (8, 64 + int(phase * 11))], cloth, 6)
            ball(53, 64, 28, 14, cloth)
            ball(75, 64, 21, 19, cloth)
            ball(96, 64, 14, 14, cloth)
            pad(102, 57, 14, 13, red)
            for y in [52, 72]:
                draw.polygon([(93, y), (80, y - 5), (83, y + 9)], dark)
                draw.ellipse((99, y, 104, y + 4), amber)
            for x in range(44, 80, 7):
                draw.line((x, 56, x + 3, 73), bone if row == 13 else red, 3)
        else:
            heavy = row in (8, 10, 11, 12)
            w = 29 if heavy else 21
            for side in (-1, 1):
                y = 64 + side * w
                t = int(phase * side * 10)
                if row != 1:
                    pad(41 + t, 55 + side * 12, 26, 15, '#3c3830')
                end = (95, 65 + side * 4) if row == 1 else (99 + t, y + side * 4)
                limb([(62, y), (74 + t, y + side * 10), end], cloth, 17 if heavy else 12)
                ball(*end, 7, 6, '#393f32' if row == 1 else skin)
                if row != 1:
                    for n in range(3):
                        draw.line((end[0], end[1] - 4 + n * 4, end[0] + 10, end[1] - 7 + n * 6), bone, 2)
                ball(59, y, 16 if heavy else 12, 13, cloth)
            ball(58, 64, w, w + 3, cloth)
            if row in (1, 6, 7, 8, 10, 12):
                pad(31, 45, 28, 37, '#414634')
                for i in range(3):
                    pad(32, 46 + 12 * i, 13, 8, red if row == 7 else cloth, 2)
                for y in [46, 79]:
                    draw.line((44, y, 71, y), dark, 6)
                    draw.line((45, y - 1, 67, y - 1), light, 2)
            else:
                for i in range(7):
                    x, y = 45 + i * 3, 50 + (i * 13) % 29
                    ball(x, y, 5, 5, '#abbd43' if row in (4, 11) else red)
            helmet = row in (1, 6, 8, 10, 12)
            ball(70, 64, 16, 16, cloth if helmet else skin)
            if helmet:
                pad(79, 51, 8, 26, dark)
                draw.line((62, 50, 62, 77), light if row == 1 else red, 4)
                pad(65, 60, 11, 7, '#545444')
                if row == 1:
                    draw.line((50, 37, 65, 37), '#fffaea', 6)
            else:
                draw.arc((57, 50, 82, 78), 120, 280, red, 6)
                draw.line((84, 58, 84, 70), '#6e3327', 5)
            if row != 1:
                for y in [56, 70]:
                    draw.ellipse((82, y, 87, y + 4), '#ff5c25')
            if row in (6, 10):
                pad(94, 24, 15, 80, '#46535b', 5)
                pad(99, 44, 6, 38, '#0f171b', 1)
            if row == 12:
                pad(69, 84, 53, 9, steel)
                ball(89, 87, 11, 11, dark)
            if row == 9:
                draw.polygon([(17, 43), (48, 37), (53, 91), (9, 78), (35, 67)], '#c1c6b5')
        finish(row, frame)

for i, accent in enumerate([steel, olive, '#996347', '#b5aba1', '#cb9239', '#56cdef', '#b0dd64']):
    begin()
    length = [52, 77, 95, 112, 90, 91, 83][i]
    pad(8, 56, length, 11, '#272c29', 1)
    pad(6, 54, length // 2, 15, steel, 2)
    pad(13, 56, length // 3, 9, accent, 1)
    pad(length, 55, 10, 13, steel, 1)
    for x in range(14, length - 10, 6):
        draw.line((x, 57, x, 66), dark, 2)
    if i == 3:
        pad(22, 56, 36, 11, '#232d2f')
    if i >= 4:
        for x in range(45, 70, 7):
            pad(x, 51, 4, 21, accent, 1)
    finish(14, i)

# Generator, cargo case, workbench, dispenser, rifle rack, relay, lift, sealed hatch.
for i, c in enumerate([olive, '#806346', '#776753', red, '#605d51', '#445666', steel, '#46433f']):
    begin()
    pad(8, 18, 110, 93, '#232725')
    pad(12, 21, 102, 84, c)
    if i in (0, 3, 5, 7):
        pad(19, 29, 86, 39, dark)
        for x in range(24, 106, 8):
            pad(x, 32, 4, 30, steel, 1)
        pad(19, 77, 47, 21, dark)
        for x in range(24, 62, 9):
            draw.rectangle((x, 81, x + 4, 92), amber if i != 5 else '#77ccff')
        ball(92, 85, 10, 10, red)
    elif i == 6:
        ball(64, 64, 41, 41, dark)
        for radius in (37, 30, 20):
            draw.ellipse((64-radius, 64-radius, 64+radius, 64+radius), outline='#85b6bf', width=3)
    else:
        for y in range(25, 99, 13):
            pad(14, y, 98, 9, c, 1)
        for x in (23, 94):
            pad(x, 18, 8, 87, dark, 1)
        if i == 1:
            draw.line((46, 65, 81, 65), light, 8)
            draw.line((64, 48, 64, 82), light, 8)
        else:
            for y in (40, 74):
                pad(18, y, 86, 7, dark, 1)
                pad(37, y, 32, 12, steel, 1)
                draw.line((49, y, 38, y + 22), dark, 7)
    finish(15, i)

atlas.save(assets / 'operators.png')
for i, color in enumerate(['#4d5049', '#697575', '#50463b']):
    ground = Image.new('RGB', (512, 512), color)
    d = ImageDraw.Draw(ground)
    for y in range(0, 512, 64 if i == 2 else 128):
        for x in range(-128 if i == 2 and y % 128 else 0, 512, 128):
            d.rectangle((x, y, x + 127, y + (63 if i == 2 else 127)), tone(color, rng.randrange(-8, 9)), tone(color, -18), 2)
            d.line((x + 2, y + 2, x + 124, y + 2), tone(color, 12), 1)
            if i != 2:
                for dx in (8, 119):
                    d.ellipse((x + dx, y + 6, x + dx + 3, y + 9), tone(color, -28))
    for _ in range(52):
        x, y = rng.randrange(512), rng.randrange(512)
        for j in range(9):
            u, v = x + rng.randrange(-4, 7), y + rng.randrange(1, 7)
            d.line((x, y, u, v), tone(color, -16))
            x, y = u, v
    grain = noise.normal(0, 7, (512, 512))
    for size in (8, 32, 128):
        grain += np.asarray(Image.fromarray(noise.normal(0, 5, (size, size)).astype('float32')).resize((512, 512)))
    Image.fromarray(np.clip(np.array(ground) + grain[:, :, None], 0, 255).astype('uint8')).save(assets / f'floor{i}.jpg', quality=92)
