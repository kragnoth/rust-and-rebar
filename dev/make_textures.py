"""Draws every Rust & Rebar texture from scratch (seeded, so reruns give the same images).
Run from the repo root:  python3 dev/make_textures.py   (needs Pillow and numpy)

Colours are muted and dark, in the spirit of medieval-leaning packs like Excalibur: weathered grey steel with
brown (not orange) rust, fine low-contrast grain, no hard outlines.

Plating, riveted plating, corrugated metal, grates and rebar concrete are SHEETS: 128x128 seamless images that
cover 8x8 blocks. The mod's TiledModel picks each face's piece of the sheet from its place in the world, so a big
wall reads as one surface. Everything a sheet draws wraps around its edges (noise, seams, streaks, cracks).
"""
import os
import random
import numpy as np
from PIL import Image

OUT = 'src/main/resources/assets/rustandrebar/textures'
os.makedirs(OUT + '/block', exist_ok=True)
os.makedirs(OUT + '/item', exist_ok=True)
SHEET = 128

CLEAR = (0, 0, 0, 0)
# rust ramp (dark to light): brown, not orange
RUST = [(52, 38, 32), (65, 47, 37), (78, 56, 43), (91, 65, 49), (104, 75, 56), (117, 85, 63)]
# weathered steel, slightly warm
IRON = [(50, 50, 51), (62, 61, 61), (75, 73, 71), (88, 85, 82)]
# concrete, a little brown like the pack's stone
CONC = [(98, 96, 91), (108, 105, 99), (117, 114, 107), (126, 122, 115)]
DARK = (30, 27, 25)
LIGHT = (140, 132, 122)


def clamp(c):
    return tuple(max(0, min(255, int(v))) for v in c)


def mix(a, b, t):
    return clamp(tuple(a[i] * (1 - t) + b[i] * t for i in range(3)))


# ---------------------------------------------------------------- seamless noise
def periodic_noise(size, cells, rng):
    """Smooth value noise that wraps: a cells x cells random grid, smoothly interpolated over size pixels."""
    g = rng.random((cells, cells))
    t = (np.arange(size) * cells / size)
    i0 = np.floor(t).astype(int)
    f = t - i0
    f = f * f * (3 - 2 * f)
    i1 = (i0 + 1) % cells
    i0 = i0 % cells
    a = g[np.ix_(i0, i0)]
    b = g[np.ix_(i0, i1)]
    c = g[np.ix_(i1, i0)]
    d = g[np.ix_(i1, i1)]
    fy = f[:, None]
    fx = f[None, :]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def fbm(size, rng, octaves):
    """octaves: (cells, weight) pairs. Normalised to 0..1."""
    n = sum(periodic_noise(size, c, rng) * w for c, w in octaves)
    n -= n.min()
    return n / max(1e-6, n.max())


def ramp(palette, t):
    """Colour for every t in 0..1 along a palette, as an (h, w, 3) float array."""
    p = np.array(palette, dtype=float)
    x = np.clip(t, 0, 1) * (len(p) - 1)
    i = np.clip(np.floor(x).astype(int), 0, len(p) - 2)
    f = (x - i)[..., None]
    return p[i] * (1 - f) + p[i + 1] * f


def blend(img, colour, alpha):
    """Mix a colour (or array of colours) into img by alpha (array or float)."""
    a = np.asarray(alpha, dtype=float)
    if a.ndim == 2:
        a = a[..., None]
    return img * (1 - a) + np.asarray(colour, dtype=float) * a


def weathered_steel(size, rng, rust_amount=0.5, grain=13.0):
    """Grey steel with rust spreading over it in soft, ragged patches, plus fine grain."""
    low = fbm(size, rng, [(4, 0.5), (8, 0.3), (16, 0.2)])
    tone = fbm(size, rng, [(8, 0.5), (32, 0.5)])
    fine = rng.random((size, size))
    steel = ramp(IRON, 0.25 + tone * 0.6)
    rust_tone = fbm(size, rng, [(16, 0.6), (64, 0.4)])
    rust = ramp(RUST, 0.1 + rust_tone * 0.75)
    # ragged edge: threshold the low noise, roughened per pixel
    cover = np.clip((low + (fine - 0.5) * 0.3 - (1 - rust_amount)) * 4.0, 0, 1)
    img = blend(steel, rust, cover)
    # pitting in the rust, scratches of bare metal in the steel
    pits = (rng.random((size, size)) < 0.06) * cover
    img = blend(img, RUST[0], pits * 0.7)
    flecks = (rng.random((size, size)) < 0.03) * (1 - cover)
    img = blend(img, IRON[3], flecks * 0.5)
    img += (rng.random((size, size, 1)) - 0.5) * grain
    return img


def drip(img, x, y, length, colour, strength, rng):
    """A rust run going down from (x, y), fading, wrapping round the sheet."""
    h, w = img.shape[:2]
    for k in range(length):
        a = strength * (1 - k / length)
        yy = (y + k) % h
        img[yy, x % w] = img[yy, x % w] * (1 - a) + np.array(colour) * a
        if rng.random() < 0.15:  # runs wander a little
            x += rng.choice((-1, 1))


def save(img, name, folder='block', alpha=None):
    a = np.clip(img, 0, 255).astype(np.uint8)
    if alpha is None:
        Image.fromarray(a, 'RGB').save(f'{OUT}/{folder}/{name}.png')
    else:
        rgba = np.dstack([a, (alpha * 255).astype(np.uint8)])
        Image.fromarray(rgba, 'RGBA').save(f'{OUT}/{folder}/{name}.png')


def remove_old_variants(base):
    for v in (1, 2, 3):
        p = f'{OUT}/block/{base}_{v}.png'
        if os.path.exists(p):
            os.remove(p)


# ---------------------------------------------------------------- sheets
def panels(img, rng, pw=32, ph=32, ox=8, oy=5, stagger=16, rivets=False):
    """Seams between plates (pw x ph pixels, offset off the block grid so blocks don't show), each plate a touch
    lighter or darker, rust bleeding from the seams."""
    h, w = img.shape[:2]
    rows = h // ph
    cols = w // pw
    for r in range(rows):
        shift = (r * stagger) % w
        for c in range(cols):
            x0 = (ox + c * pw + shift) % w
            y0 = (oy + r * ph) % h
            ys = (np.arange(ph) + y0) % h
            xs = (np.arange(pw) + x0) % w
            img[np.ix_(ys, xs)] += rng.uniform(-5, 5)
            # seams: a dark line top and left, a faint light line just inside
            img[y0, xs] = blend(img[y0, xs], DARK, 0.55)
            img[ys, x0] = blend(img[ys, x0], DARK, 0.5)
            img[(y0 + 1) % h, xs] = blend(img[(y0 + 1) % h, xs], LIGHT, 0.12)
            img[ys, (x0 + 1) % w] = blend(img[ys, (x0 + 1) % w], LIGHT, 0.08)
            if rivets:
                for k in range(3, pw - 1, 6):
                    rivet(img, (x0 + k) % w, (y0 + 2) % h)
                for k in range(8, ph - 1, 6):
                    rivet(img, (x0 + 2) % w, (y0 + k) % h)
            # rust runs from the seam along the top of the plate
            for _ in range(rng.randint(1, 3)):
                drip(img, x0 + rng.randint(2, pw - 2), y0 + 1, rng.randint(5, 16), RUST[2], 0.35, rng)


def rivet(img, x, y):
    h, w = img.shape[:2]
    img[y % h, x % w] = blend(img[y % h, x % w], LIGHT, 0.4)
    img[y % h, (x + 1) % w] = blend(img[y % h, (x + 1) % w], RUST[3], 0.5)
    img[(y + 1) % h, x % w] = blend(img[(y + 1) % h, x % w], RUST[2], 0.5)
    img[(y + 1) % h, (x + 1) % w] = blend(img[(y + 1) % h, (x + 1) % w], DARK, 0.6)


rng = np.random.default_rng(11); r = random.Random(11)
img = weathered_steel(SHEET, rng, rust_amount=0.55)
panels(img, r)
save(img, 'rusted_plating'); remove_old_variants('rusted_plating')

rng = np.random.default_rng(12); r = random.Random(12)
img = weathered_steel(SHEET, rng, rust_amount=0.5)
panels(img, r, pw=32, ph=32, ox=3, oy=11, stagger=0, rivets=True)
save(img, 'riveted_rusted_plating'); remove_old_variants('riveted_rusted_plating')

# corrugated: ribs every 4 px (lit, face, shadow, face), sheets overlapping every 64 px
rng = np.random.default_rng(13); r = random.Random(13)
img = weathered_steel(SHEET, rng, rust_amount=0.6)
rib = np.array([0.0, 0.16, 0.0, -0.22])
shade = rib[np.arange(SHEET) % 4][None, :, None]
img = img * (1 + shade)
for y0 in (9, 73):
    img[y0] = blend(img[y0], DARK, 0.6)
    img[(y0 + 1) % SHEET] = blend(img[(y0 + 1) % SHEET], LIGHT, 0.1)
    for _ in range(10):
        drip(img, r.randint(0, SHEET - 1), y0 + 1, r.randint(6, 22), RUST[2], 0.35, r)
save(img, 'corrugated_rusted_metal'); remove_old_variants('corrugated_rusted_metal')

# the 3D corrugated sheet: same weathering and overlap seams, no painted ribs (its shape makes them)
rng = np.random.default_rng(16); r = random.Random(16)
img = weathered_steel(SHEET, rng, rust_amount=0.6)
for y0 in (9, 73):
    img[y0] = blend(img[y0], DARK, 0.6)
    img[(y0 + 1) % SHEET] = blend(img[(y0 + 1) % SHEET], LIGHT, 0.1)
    for _ in range(10):
        drip(img, r.randint(0, SHEET - 1), y0 + 1, r.randint(6, 22), RUST[2], 0.35, r)
save(img, 'corrugated_sheet')

# grate: a framed panel of bars per block (that is what a grate is), weathering flowing across
rng = np.random.default_rng(14)
img = weathered_steel(SHEET, rng, rust_amount=0.6, grain=7)
yy, xx = np.mgrid[0:SHEET, 0:SHEET]
lx, ly = xx % 16, yy % 16
frame = (lx == 0) | (lx == 15) | (ly == 0) | (ly == 15)
bar = (lx % 3 == 0) | (ly % 3 == 0)
alpha = (frame | bar).astype(float)
img = blend(img, DARK, frame * 0.25)
img = blend(img, DARK, ((ly % 3 == 0) & ~frame) * 0.15)  # the cross bars sit lower
save(img, 'rusted_grate', alpha=alpha); remove_old_variants('rusted_grate')

# concrete: pour lines, form-tie holes weeping rust, long cracks running across blocks
rng = np.random.default_rng(15); r = random.Random(15)
tone = fbm(SHEET, rng, [(4, 0.35), (16, 0.35), (64, 0.3)])
img = ramp(CONC, 0.15 + tone * 0.7)
img += (rng.random((SHEET, SHEET, 1)) - 0.5) * 13
pits = rng.random((SHEET, SHEET)) < 0.02
img = blend(img, (82, 80, 76), pits * 0.6)
for y0 in (21, 85):  # pour lines, faint
    img[y0] = blend(img[y0], (90, 88, 83), 0.35)
for ty in (5, 37, 69, 101):  # form-tie holes
    for tx in range(12 + (ty // 32) % 2 * 16, SHEET, 32):
        img[ty, tx] = blend(img[ty, tx], (58, 56, 53), 0.8)
        img[ty, (tx + 1) % SHEET] = blend(img[ty, (tx + 1) % SHEET], (70, 68, 64), 0.6)
        if r.random() < 0.6:
            drip(img, tx, ty + 1, r.randint(4, 14), RUST[3], 0.3, r)
for _ in range(7):  # cracks: random walks, wrapping
    x, y = r.randint(0, SHEET - 1), r.randint(0, SHEET - 1)
    dx = r.choice((-1, 1))
    for _ in range(r.randint(14, 40)):
        img[y % SHEET, x % SHEET] = blend(img[y % SHEET, x % SHEET], (72, 70, 66), 0.6)
        if r.random() < 0.55:
            y += 1
        else:
            x += dx
        if r.random() < 0.1:
            dx = -dx
save(img, 'rebar_concrete'); remove_old_variants('rebar_concrete')


# ---------------------------------------------------------------- single 16 px textures
class Tex:
    def __init__(self, name, seed=None):
        self.name = name
        self.im = Image.new('RGBA', (16, 16), CLEAR)
        self.r = random.Random(seed if seed is not None else sum(ord(ch) * (i + 1) for i, ch in enumerate(name)))

    def set(self, x, y, c, a=255):
        if 0 <= x < 16 and 0 <= y < 16:
            self.im.putpixel((x, y), clamp(c) + (a,))

    def get(self, x, y):
        return self.im.getpixel((x, y))[:3]

    def save(self, folder='block'):
        self.im.save(f'{OUT}/{folder}/{self.name}.png')


def steel16(t, rustiness=0.55):
    """A 16 px patch of the same weathered steel (wrapping, so it tiles with itself)."""
    a = weathered_steel(16, np.random.default_rng(t.r.randint(0, 9999)), rust_amount=rustiness)
    for y in range(16):
        for x in range(16):
            t.set(x, y, tuple(a[y, x]))


def rod(t, x, y, horizontal, length, ribbed=True):
    """A 2px rebar rod with a ribbed, rusty face."""
    for k in range(length):
        light = RUST[4] if (ribbed and k % 3 == 0) else RUST[3]
        dark = RUST[1] if (ribbed and k % 3 == 0) else RUST[0]
        if t.r.random() < 0.15:
            light = IRON[2]
        if horizontal:
            t.set(x + k, y, light)
            t.set(x + k, y + 1, dark)
        else:
            t.set(x, y + k, light)
            t.set(x + 1, y + k, dark)


def rivet16(t, x, y):
    t.set(x, y, mix(t.get(x, y), LIGHT, 0.45))
    t.set(x + 1, y, mix(t.get(x + 1, y), RUST[3], 0.5))
    t.set(x, y + 1, mix(t.get(x, y + 1), RUST[2], 0.5))
    t.set(x + 1, y + 1, mix(t.get(x + 1, y + 1), DARK, 0.6))


t = Tex('rusted_catwalk')
for y in range(16):
    for x in range(16):
        frame = x in (0, 1, 14, 15)
        slat = y % 4 in (0, 1)
        if frame or slat:
            c = RUST[t.r.randint(1, 4)] if t.r.random() < 0.7 else IRON[t.r.randint(1, 2)]
            if frame:
                c = mix(c, DARK, 0.25)
            if slat and not frame and y % 4 == 1:
                c = mix(c, DARK, 0.3)
            t.set(x, y, c)
t.save()

t = Tex('rusted_bars')  # vertical bars; one sits at x 7-8 for the post
for x0 in (1, 7, 13):
    for y in range(16):
        t.set(x0, y, RUST[3] if t.r.random() < 0.75 else IRON[2])
        t.set(x0 + 1, y, RUST[1] if t.r.random() < 0.75 else IRON[1])
for y in (0, 15):
    for x in range(16):
        t.set(x, y, mix(RUST[2], DARK, 0.25))
t.save()

t = Tex('rebar_mesh')
for x0 in (1, 7, 13):
    rod(t, x0, 0, False, 16)
for y0 in (2, 8, 14):
    rod(t, 0, y0, True, 16)
t.save()

t = Tex('rebar_cage')
for x0 in (0, 7, 14):
    rod(t, x0, 0, False, 16)
for y0 in (0, 7, 14):
    rod(t, 0, y0, True, 16)
t.save()

t = Tex('rebar_floor')
for x0 in (1, 5, 9, 13):
    rod(t, x0, 0, False, 16)
for y0 in (3, 11):
    rod(t, 0, y0, True, 16)
t.save()

t = Tex('rebar_bundle_side')
for x in range(16):
    for y in range(16):
        k = x % 3
        c = [RUST[3], RUST[2], DARK][k]
        if y % 3 == 0 and k < 2:
            c = mix(c, LIGHT, 0.2)
        if t.r.random() < 0.1:
            c = IRON[2]
        t.set(x, y, c)
for x in range(16):  # binding wire
    for y in (4, 11):
        t.set(x, y, IRON[1] if x % 2 else IRON[3])
t.save()

t = Tex('rebar_bundle_top')
for x in range(16):
    for y in range(16):
        t.set(x, y, (32, 26, 23))
for cy in range(1, 16, 3):
    for cx in range(1, 16, 3):
        t.set(cx, cy, RUST[4])
        t.set(cx + 1, cy, RUST[3])
        t.set(cx, cy + 1, RUST[2])
        t.set(cx + 1, cy + 1, RUST[1])
t.save()

t = Tex('rebar_concrete_broken', seed=450)  # rough broken-away concrete inside the hole
for y in range(16):
    for x in range(16):
        c = mix(CONC[t.r.randint(0, 2)], (40, 37, 34), t.r.uniform(0.2, 0.45))
        if t.r.random() < 0.12:
            c = mix(c, RUST[2], 0.45)
        t.set(x, y, c)
t.save()

t = Tex('rebar_rod', seed=460)  # ribbed rod, laid along x
for x in range(16):
    for y in range(16):
        t.set(x, y, [RUST[4], RUST[3], RUST[1], RUST[0]][y % 4] if x % 3 else mix(RUST[3], LIGHT, 0.25))
t.save()

# girder: rolled steel as one big sheet, so a run of girders reads as one long beam; rust runs down it
rng = np.random.default_rng(17); r = random.Random(17)
img = weathered_steel(SHEET, rng, rust_amount=0.5)
mill = fbm(SHEET, rng, [(4, 0.5), (64, 0.5)])  # faint mill-scale mottling
img *= (0.94 + 0.08 * mill[..., None])
for _ in range(14):
    drip(img, r.randint(0, SHEET - 1), r.randint(0, SHEET - 1), r.randint(8, 30), RUST[2], 0.3, r)
save(img, 'rusted_girder')
if os.path.exists(f'{OUT}/block/rusted_girder_end.png'):
    os.remove(f'{OUT}/block/rusted_girder_end.png')

t = Tex('rusted_rivet', seed=470)  # rivet heads: a little lighter and rustier than the beam
for y in range(16):
    for x in range(16):
        t.set(x, y, mix(RUST[t.r.randint(3, 5)], IRON[3], t.r.uniform(0, 0.35)))
t.save()

t = Tex('rusted_truss')
for y in range(16):
    for x in range(16):
        edge = x in (0, 1, 14, 15) or y in (0, 1, 14, 15)
        diag = abs(x - y) <= 1 or abs(x + y - 15) <= 1
        if edge or diag:
            c = RUST[t.r.randint(1, 4)] if t.r.random() < 0.65 else IRON[t.r.randint(1, 3)]
            if x in (0, 15) or y in (0, 15):
                c = mix(c, DARK, 0.3)
            t.set(x, y, c)
for (x, y) in [(0, 0), (14, 0), (0, 14), (14, 14)]:
    rivet16(t, x, y)
t.save()

# ---------------------------------------------------------------- drums, pipe flanges, mast lamp
PAINT = [(52, 56, 46), (60, 64, 52), (68, 71, 58), (76, 78, 64)]  # faded olive drum paint


def drum_paint(t, rust=0.3):
    a = weathered_steel(16, np.random.default_rng(t.r.randint(0, 9999)), rust_amount=rust)
    for y in range(16):
        for x in range(16):
            c = PAINT[t.r.randint(0, 3)]
            steel = tuple(a[y, x])
            rusty = steel[0] - steel[2] > 14  # where the weathering came out as rust, the paint has flaked off
            t.set(x, y, mix(c, steel, 0.85 if rusty else 0.15))


# drum sides: a big painted sheet (8x8 blocks) so stacked drums and merged tanks read as one painted surface
rng = np.random.default_rng(18); r = random.Random(18)
steel = weathered_steel(SHEET, rng, rust_amount=0.5)
paint = ramp(PAINT, 0.15 + fbm(SHEET, rng, [(8, 0.5), (32, 0.5)]) * 0.75)
paint += (rng.random((SHEET, SHEET, 1)) - 0.5) * 9
flake = fbm(SHEET, rng, [(8, 0.45), (16, 0.35), (64, 0.2)])
cover = np.clip((flake + (rng.random((SHEET, SHEET)) - 0.5) * 0.3 - 0.6) * 5, 0, 1)  # where the paint has flaked off
img = blend(paint, steel, cover)
for _ in range(22):  # rust weeping down through the paint
    drip(img, r.randint(0, SHEET - 1), r.randint(0, SHEET - 1), r.randint(6, 26), RUST[2], 0.35, r)
save(img, 'rusted_drum_sheet')
if os.path.exists(f'{OUT}/block/rusted_drum_side.png'):
    os.remove(f'{OUT}/block/rusted_drum_side.png')

t = Tex('rusted_drum_top', seed=481); drum_paint(t, 0.25)
for i in range(2, 14):  # the rim (the lid is 12 px across: 2-13)
    for (x, y) in ((i, 2), (i, 13), (2, i), (13, i)):
        t.set(x, y, mix(t.get(x, y), DARK, 0.4))
    for (x, y) in ((i, 3), (3, i)):
        t.set(x, y, mix(t.get(x, y), LIGHT, 0.12))
for bx, by, big in ((5, 5, True), (10, 10, False)):  # bungs
    for dx in range(-1, 2 if big else 1):
        for dy in range(-1, 2 if big else 1):
            t.set(bx + dx, by + dy, mix(IRON[2], DARK, 0.3 if (dx, dy) == (0, 0) else 0.0))
t.save()

t = Tex('tar_drip', seed=482)  # glossy black tar
for y in range(16):
    for x in range(16):
        c = (16, 14, 14) if t.r.random() < 0.7 else (24, 21, 20)
        if t.r.random() < 0.08:
            c = (58, 56, 62)  # sheen
        t.set(x, y, c)
t.save()

t = Tex('rusted_flange', seed=483)
steel16(t, 0.4)
for y in range(16):
    for x in range(16):
        t.set(x, y, mix(t.get(x, y), DARK, 0.25))
t.save()

t = Tex('mast_insulator', seed=484)  # glazed ceramic, ribbed
for y in range(16):
    for x in range(16):
        c = (150, 140, 124) if y % 3 else (112, 104, 92)
        t.set(x, y, mix(c, (90, 80, 70), t.r.uniform(0, 0.2)))
t.save()

t = Tex('mast_warning_lamp', seed=485)
for y in range(16):
    for x in range(16):
        d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
        t.set(x, y, mix((235, 96, 64), (150, 26, 20), min(1, d / 8)))
t.save()

# ---------------------------------------------------------------- weathered concrete, bund wall, hazard, chain-link, wire, bulbs
def concrete_sheet(seed, base_shift=0.0, grime=0.35, tide=False):
    """Plain weathered concrete: board-formed pour lines, tie holes, grime run down from them, a few hairline cracks."""
    rng = np.random.default_rng(seed); r = random.Random(seed)
    tone = fbm(SHEET, rng, [(4, 0.35), (16, 0.35), (64, 0.3)])
    img = ramp(CONC, np.clip(0.1 + tone * 0.7 + base_shift, 0, 1))
    img += (rng.random((SHEET, SHEET, 1)) - 0.5) * 13
    pits = rng.random((SHEET, SHEET)) < 0.025
    img = blend(img, (80, 78, 74), pits * 0.6)
    for y0 in (13, 45, 77, 109):  # pour lines every two blocks... staggered by one
        img[y0] = blend(img[y0], (92, 90, 85), 0.3)
    for ty in (29, 93):  # tie holes, grime weeping from them
        for tx in range(6 + (ty // 64) * 16, SHEET, 32):
            img[ty, tx] = blend(img[ty, tx], (60, 58, 55), 0.75)
            if r.random() < 0.7:
                drip(img, tx, ty + 1, r.randint(5, 16), (74, 72, 68), grime, r)
    streaks = fbm(SHEET, rng, [(64, 0.6), (128, 0.4)])  # broad grime runs
    cols = (fbm(SHEET, rng, [(32, 1.0)])[0] > 0.6).astype(float)
    img = blend(img, (70, 68, 64), (cols[None, :] * streaks * 0.25))
    for _ in range(5):
        x, y = r.randint(0, SHEET - 1), r.randint(0, SHEET - 1)
        dx = r.choice((-1, 1))
        for _ in range(r.randint(10, 30)):
            img[y % SHEET, x % SHEET] = blend(img[y % SHEET, x % SHEET], (74, 72, 68), 0.55)
            if r.random() < 0.55:
                y += 1
            else:
                x += dx
    if tide:  # oil tide marks: dark wavering bands where spills sat against the wall
        band = fbm(SHEET, rng, [(8, 0.5), (32, 0.5)])
        for y0 in (20, 60, 100):
            for x in range(SHEET):
                yy = y0 + int((band[0, x] - 0.5) * 6)
                for k in range(3):
                    img[(yy + k) % SHEET, x] = blend(img[(yy + k) % SHEET, x], (52, 46, 40), 0.35 - k * 0.1)
        oil = (fbm(SHEET, rng, [(8, 0.6), (32, 0.4)]) > 0.68).astype(float)
        img = blend(img, (48, 42, 36), oil * 0.25)
    return img


save(concrete_sheet(21), 'weathered_concrete')
save(concrete_sheet(22, base_shift=-0.08, grime=0.4, tide=True), 'bund_concrete')

# hazard plating: faded yellow and black diagonal stripes painted on steel, flaking to rust
rng = np.random.default_rng(23); r = random.Random(23)
steel = weathered_steel(SHEET, rng, rust_amount=0.5)
yy, xx = np.mgrid[0:SHEET, 0:SHEET]
stripe = ((xx + yy) % 32) < 16
yellow = ramp([(118, 98, 42), (138, 116, 52), (156, 132, 62)], fbm(SHEET, rng, [(16, 0.5), (64, 0.5)]))
black = ramp([(30, 28, 27), (38, 36, 34), (46, 43, 40)], fbm(SHEET, rng, [(16, 0.5), (64, 0.5)]))
paint = np.where(stripe[..., None], yellow, black) + (rng.random((SHEET, SHEET, 1)) - 0.5) * 10
flake = fbm(SHEET, rng, [(8, 0.45), (16, 0.35), (64, 0.2)])
cover = np.clip((flake + (rng.random((SHEET, SHEET)) - 0.5) * 0.3 - 0.62) * 5, 0, 1)
img = blend(paint, steel, cover)
for _ in range(16):
    drip(img, r.randint(0, SHEET - 1), r.randint(0, SHEET - 1), r.randint(6, 20), RUST[2], 0.3, r)
save(img, 'hazard_plating')

# chain-link: galvanised steel wire (gone dull, with rust spots) woven in an 8 px diamond mesh. The wires are drawn
# two pixels thick in steps, lit on one edge and shaded on the other, so they read as solid wire at any distance
# (one-pixel diagonals only touch at their corners and break up into dots once mipmapped).
rng = np.random.default_rng(24)
wire = ramp([(96, 98, 98), (118, 120, 118), (138, 138, 134)], fbm(SHEET, rng, [(16, 0.5), (64, 0.5)]))
rust = ramp(RUST, 0.25 + fbm(SHEET, rng, [(16, 1.0)]) * 0.6)
rc = np.clip((fbm(SHEET, rng, [(8, 0.5), (32, 0.5)]) - 0.6) * 4, 0, 1)
img = blend(wire, rust, rc * 0.8)
d1 = (xx + yy) % 8
d2 = (xx - yy) % 8
mesh = (d1 <= 1) | (d2 <= 1)
img = blend(img, LIGHT, ((d1 == 0) | (d2 == 0)) * 0.18)
img = blend(img, DARK, ((d1 == 1) & ~(d2 <= 1)) * 0.25 + ((d2 == 1) & ~(d1 <= 1)) * 0.25)
save(img, 'chain_link', alpha=mesh.astype(float))

# coiled (concertina) barbed wire: two clean loops of wire seen from the side, a few barbs on them (cross model)
t = Tex('barbed_wire', seed=491)
import math
seen = set()
for cx in (4.5, 11.5):
    for k in range(120):
        a = k / 120 * math.tau
        x, y = int(round(cx + math.cos(a) * 4)), int(round(8 + math.sin(a) * 6.5))
        if (x, y) not in seen and 0 <= x < 16:
            seen.add((x, y))
            t.set(x, y, IRON[3] if math.sin(a) < 0 else mix(IRON[2], RUST[3], 0.45))
for cx, a in ((4.5, 0.6), (4.5, 2.6), (4.5, 4.3), (11.5, 1.2), (11.5, 3.6), (11.5, 5.4)):
    x, y = int(round(cx + math.cos(a) * 4)), int(round(8 + math.sin(a) * 6.5))
    ox, oy = (1 if math.cos(a) >= 0 else -1), (1 if math.sin(a) >= 0 else -1)
    t.set(x + ox, y + oy, IRON[2])
    t.set(x + ox, y - oy, RUST[3])
t.save()

# a single barbed strand, laid along x on row 8: two twisted wires with a barb every 4 px
t = Tex('barbed_strand', seed=494)
for x in range(16):
    t.set(x, 7 + (x // 2) % 2, IRON[3])
    t.set(x, 8 - (x // 2) % 2, mix(IRON[1], RUST[3], 0.3))
for x in (1, 5, 9, 13):
    for dx, dy in ((-1, -2), (0, -1), (1, 2), (0, 1), (1, -2), (-1, 2)):
        t.set(x + dx, 7 + dy + (1 if dy > 0 else 0), IRON[2] if dy < 0 else RUST[3])
t.save()

t = Tex('lamp_bulb_on', seed=492)
for y in range(16):
    for x in range(16):
        d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
        t.set(x, y, mix((255, 236, 170), (226, 170, 80), min(1, d / 9)))
t.save()
t = Tex('lamp_bulb_off', seed=493)
for y in range(16):
    for x in range(16):
        d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
        t.set(x, y, mix((120, 116, 104), (70, 68, 62), min(1, d / 9)))
t.save()

t = Tex('rusted_rebar')
for k in range(12):
    x, y = 2 + k, 13 - k
    t.set(x, y, RUST[5] if k % 3 == 0 else RUST[4])
    t.set(x + 1, y, RUST[2])
    t.set(x, y + 1, RUST[1])
t.save('item')

# the Boilermaker's Wrench: a heavy open-ended spanner, rusty iron with a worn grip
t = Tex('boilermaker_wrench', seed=490)
for k in range(10):  # handle, bottom-left to the jaw
    x, y = 2 + k, 13 - k
    t.set(x, y, IRON[3] if k % 2 else IRON[2])
    t.set(x + 1, y, IRON[1])
    t.set(x, y + 1, mix(IRON[0], DARK, 0.3))
    if k < 4:  # wrapped grip
        t.set(x, y, mix(RUST[1], DARK, 0.2))
        t.set(x + 1, y, RUST[0])
for (x, y) in [(10, 3), (11, 2), (12, 2), (13, 2), (14, 3), (14, 4), (14, 5), (13, 6), (12, 6),  # jaw ring
               (10, 4), (11, 5), (9, 4)]:
    t.set(x, y, mix(IRON[2], RUST[3], t.r.uniform(0, 0.4)))
for (x, y) in [(12, 3), (13, 3), (13, 4), (12, 4), (13, 5)]:  # the opening
    t.im.putpixel((x, y), CLEAR)
t.set(11, 3, RUST[4])
t.set(14, 6, DARK)
t.save('item')
# chain-link fence item: a square of the mesh with a rail along the top and posts down the sides
sheet_im = Image.open(f'{OUT}/block/chain_link.png').convert('RGBA')
icon = sheet_im.crop((0, 0, 16, 16))
for x in range(16):
    icon.putpixel((x, 1), clamp(IRON[3]) + (255,))
    icon.putpixel((x, 2), clamp(IRON[1]) + (255,))
for y in range(1, 16):
    for x in (0, 15):
        icon.putpixel((x, y), clamp(RUST[3] if y % 4 else IRON[2]) + (255,))
icon.save(f'{OUT}/item/chain_link_fence.png')

# ---------------------------------------------------------------- Create pipes and pump (used only with Create)
t = Tex('rusted_fluid_pipe', seed=491)  # rolled steel pipe wall with a weld seam
steel16(t, 0.6)
for x in range(16):
    t.set(x, 7, mix(t.get(x, 7), DARK, 0.35))
    t.set(x, 8, mix(t.get(x, 8), LIGHT, 0.12))
t.save()

# worn sight glass: faded, scratched and grimed over, clearer in the middle, rust-stained along the bottom
t = Tex('rusted_pipe_glass', seed=492)
g = fbm(16, np.random.default_rng(492), [(2, 0.5), (4, 0.3), (8, 0.2)])
for y in range(16):
    for x in range(16):
        edge = min(x, y, 15 - x, 15 - y)
        grime = g[y, x] * 0.55 + (0.35 if edge == 0 else 0.18 if edge == 1 else 0.0)
        c = mix((150, 158, 146), (82, 74, 62), grime)
        a = 72 + int(grime * 120)
        if y >= 13 and t.r.random() < 0.5:  # rust stain where the water sat
            c = mix(c, RUST[3], 0.6); a += 40
        t.set(x, y, c, min(a, 220))
for _ in range(3):  # scratches catching the light
    x, y = t.r.randint(2, 12), t.r.randint(2, 12)
    for k in range(t.r.randint(2, 4)):
        if x + k < 15 and y + k < 15:
            t.set(x + k, y + k, (190, 196, 186), 140)
t.save()

t = Tex('rusted_pump_cog', seed=493)  # dark worn iron
for y in range(16):
    for x in range(16):
        t.set(x, y, mix(IRON[t.r.randint(0, 2)], RUST[2], t.r.uniform(0, 0.4)))
t.save()

t = Tex('rusted_pump_housing', seed=494)  # cast iron, mottled, rust in the pores
a = weathered_steel(16, np.random.default_rng(494), rust_amount=0.45)
for y in range(16):
    for x in range(16):
        c = mix(tuple(a[y, x]), IRON[1], 0.35)
        if t.r.random() < 0.18:
            c = mix(c, DARK, 0.35)  # casting pits
        t.set(x, y, c)
t.save()

t = Tex('rusted_pump_arrow', seed=495)  # flow arrow in worn yellow paint on the housing's side
for y in range(16):
    for x in range(16):
        t.set(x, y, mix(IRON[1], RUST[2], t.r.uniform(0.1, 0.5)))
YEL = (168, 138, 52)
for y in range(4, 12):
    half = {4: 0, 5: 1, 6: 2}.get(y, 0 if y > 6 else None)
    if y <= 6:
        xs = range(8 - half - 1, 8 + half + 1)
    else:
        xs = range(7, 9)
    for x in xs:
        if t.r.random() < 0.85:  # paint worn through here and there
            t.set(x, y, mix(YEL, RUST[3], t.r.uniform(0, 0.35)))
t.save()

# rusted casing connected-texture sheet (as Create does its casings): 4x4 tiles of 16 px, one per combination of
# frame edges (bit 1 top, 2 right, 4 bottom, 8 left); transparent where there's no frame, laid over the plating
if os.path.exists(f'{OUT}/block/rusted_casing_frame.png'):
    os.remove(f'{OUT}/block/rusted_casing_frame.png')
ct = Image.new('RGBA', (64, 64), CLEAR)
steel = weathered_steel(16, np.random.default_rng(496), rust_amount=0.4)
rr = random.Random(496)
for mask in range(16):
    ox, oy = (mask % 4) * 16, (mask // 4) * 16
    top, right, bottom, left = mask & 1, mask & 2, mask & 4, mask & 8

    def on(x, y):
        return (top and y <= 1) or (bottom and y >= 14) or (left and x <= 1) or (right and x >= 14)

    def lip(x, y):  # a 1 px shadow inside the frame
        return not on(x, y) and ((top and y == 2) or (bottom and y == 13) or (left and x == 2) or (right and x == 13))
    for y in range(16):
        for x in range(16):
            if on(x, y):
                c = mix(tuple(steel[y, x]), IRON[0], 0.3)
                outer = (top and y == 0) or (bottom and y == 15) or (left and x == 0) or (right and x == 15)
                c = mix(c, LIGHT, 0.12) if outer else mix(c, DARK, 0.15)
                ct.putpixel((ox + x, oy + y), clamp(c) + (255,))
            elif lip(x, y):
                ct.putpixel((ox + x, oy + y), clamp(mix(DARK, RUST[0], 0.3)) + (255,))
    # rivets along each frame, and a bolted gusset where two frames meet
    for k in (5, 10):
        for on_edge, (x, y) in ((top, (k, 0)), (bottom, (k, 14)), (left, (0, k)), (right, (14, k))):
            if on_edge:
                ct.putpixel((ox + x, oy + y), clamp(mix(RUST[4], LIGHT, 0.25)) + (255,))
                ct.putpixel((ox + x + (1 if y in (0, 14) else 0), oy + y + (1 if x in (0, 14) else 0)), clamp(mix(RUST[1], DARK, 0.3)) + (255,))
    for cx, cy, a1, a2 in ((0, 0, top, left), (13, 0, top, right), (0, 13, bottom, left), (13, 13, bottom, right)):
        if a1 and a2:
            for y in range(3):
                for x in range(3):
                    ct.putpixel((ox + cx + x, oy + cy + y), clamp(mix(IRON[2], RUST[3], rr.uniform(0.1, 0.4))) + (255,))
            ct.putpixel((ox + cx + 1, oy + cy + 1), clamp(mix(RUST[4], LIGHT, 0.3)) + (255,))
ct.save(f'{OUT}/block/rusted_casing_ct.png')

t = Tex('rusted_casing_interior', seed=497)
for y in range(16):
    for x in range(16):
        t.set(x, y, mix(DARK, RUST[0], t.r.uniform(0, 0.4)))
t.save()

# salvaged steel planks: four 4 px strips of mismatched scrap plate riveted together (Create water wheels show them
# as paddles): rusted steel, faded olive drum paint, a scrap of hazard stripe, galvanised grey
t = Tex('salvaged_steel_planks', seed=498)
a = weathered_steel(16, np.random.default_rng(498), rust_amount=0.6)
GALV = [(96, 98, 96), (108, 110, 106), (84, 86, 84)]
for y in range(16):
    band = y // 4
    for x in range(16):
        steel = tuple(a[y, x])
        if band == 0:
            c = steel
        elif band == 1:
            c = mix(PAINT[t.r.randint(0, 3)], steel, 0.75 if steel[0] - steel[2] > 14 else 0.2)
        elif band == 2:
            stripe = ((x + y) // 3) % 2 == 0
            c = mix((150, 122, 44) if stripe else (34, 32, 30), steel, 0.45)
        else:
            c = mix(GALV[t.r.randint(0, 2)], steel, 0.3)
        if y % 4 == 3:
            c = mix(c, DARK, 0.45)  # the seam under each strip
        if y % 4 == 0:
            c = mix(c, LIGHT, 0.1)
        t.set(x, y, c)
for band in range(4):
    for x in ((1, 14) if band % 2 == 0 else (3, 12)):  # rivets, staggered strip to strip
        y = band * 4 + 1
        t.set(x, y, mix(RUST[4], LIGHT, 0.2))
        t.set(x, y + 1, mix(RUST[1], DARK, 0.3))
t.save()

# salvaged steel block: a welded box-section post, dark iron with a weld run up one side and rust streaks
t = Tex('salvaged_steel_block', seed=499)
a = weathered_steel(16, np.random.default_rng(499), rust_amount=0.35)
for y in range(16):
    for x in range(16):
        c = mix(tuple(a[y, x]), IRON[0], 0.4)
        if x in (0, 15):
            c = mix(c, DARK, 0.35)
        if x == 7:
            c = mix(RUST[3], LIGHT, 0.15) if y % 2 else mix(RUST[2], DARK, 0.2)  # weld bead
        t.set(x, y, c)
for _ in range(4):
    x = t.r.randint(1, 14)
    for y in range(t.r.randint(0, 6), 16):
        if t.r.random() < 0.7:
            t.set(x, y, mix(t.get(x, y), RUST[2], 0.45))
t.save()

t = Tex('salvaged_steel_block_top', seed=500)  # the open end of the box section
for y in range(16):
    for x in range(16):
        edge = min(x, y, 15 - x, 15 - y)
        if edge < 2:
            c = mix(IRON[2] if edge == 0 else IRON[1], RUST[3], t.r.uniform(0, 0.4))
        else:
            c = mix((22, 19, 18), RUST[0], t.r.uniform(0, 0.3))  # dark hollow inside
        t.set(x, y, c)
t.save()

# ---------------------------------------------------------------- 2.8: factory windows, tread plate
def factory_window(seed, broken):
    """
    A steel factory window as one big sheet: a 2 px sash bar at every block edge (two blocks side by side make a
    heavier 4 px mullion where window units meet), a 2 px glazing bar down and across the middle, so each block holds
    four 6x6 panes. The bars are dark-painted steel flaking to rust. The glass is grimy (worst at the bottom of each
    pane, where dirt settles), a few panes are cracked, painted over or patched with plate; the broken window has
    lost many panes, jagged shards left in the corners.
    """
    rng = np.random.default_rng(seed); r = random.Random(seed)
    size = SHEET
    yy, xx = np.mgrid[0:size, 0:size]
    lx, ly = xx % 16, yy % 16
    bar = np.isin(lx, (0, 1, 7, 8, 14, 15)) | np.isin(ly, (0, 1, 7, 8, 14, 15))
    steel = weathered_steel(size, rng, rust_amount=0.5, grain=9)
    paint = ramp([(34, 38, 34), (42, 46, 40), (50, 54, 47)], fbm(size, rng, [(16, 0.5), (64, 0.5)]))
    flake = np.clip((fbm(size, rng, [(8, 0.5), (32, 0.5)]) + (rng.random((size, size)) - 0.5) * 0.3 - 0.55) * 5, 0, 1)
    frame = blend(paint, steel, flake)
    # bars are lit on their top/left pixel and shaded on the bottom/right, so they read as rolled sections
    edge_lit = np.isin(lx, (0, 7, 14)) | np.isin(ly, (0, 7, 14))
    frame = blend(frame, LIGHT, edge_lit * 0.1)
    frame = blend(frame, DARK, (~edge_lit) * 0.18)
    grime = fbm(size, rng, [(4, 0.4), (16, 0.35), (64, 0.25)])
    glass = ramp([(118, 128, 120), (100, 108, 100), (84, 84, 74), (70, 63, 52)], np.clip(grime * 0.8, 0, 1))
    alpha = np.where(bar, 1.0, 0.0)
    img = np.where(bar[..., None], frame, glass)
    galpha = 0.3 + grime * 0.3
    for by in range(0, size, 16):
        for bx in range(0, size, 16):
            for py, px in ((2, 2), (2, 9), (9, 2), (9, 9)):
                x0, y0 = bx + px, by + py
                ys, xs = slice(y0, y0 + 6), slice(x0, x0 + 6)
                local = np.arange(6)
                dirt = r.uniform(-0.08, 0.22)  # some panes far dirtier than others
                a = galpha[ys, xs] + dirt + (local[:, None] / 5.0) ** 2 * 0.25  # dirt settles at the bottom of the pane
                img[ys, xs] = blend(img[ys, xs], (70, 63, 52), max(0.0, dirt) * 1.5)
                kind = r.random()
                missing = 0.42 if broken else 0.0
                if kind < missing:
                    # lost pane: transparent, a jagged shard left in one corner (or none)
                    a = np.zeros((6, 6))
                    if r.random() < 0.7:
                        cx, cy = r.choice((0, 5)), r.choice((0, 5))
                        reach = r.randint(2, 4)
                        for j in range(6):
                            for i in range(6):
                                if abs(i - cx) + abs(j - cy) + r.random() * 1.2 < reach:
                                    a[j, i] = 0.7
                elif kind < missing + 0.06:
                    # painted over (blackout paint, worn)
                    img[ys, xs] = blend(img[ys, xs], (40, 42, 38), 0.85)
                    a = np.full((6, 6), 0.97)
                elif kind < missing + 0.11:
                    # patched with a scrap of rusted plate, riveted at two corners
                    img[ys, xs] = steel[ys, xs] * 0.9
                    a = np.ones((6, 6))
                    for (i, j) in ((0, 0), (5, 5)):
                        img[y0 + j, x0 + i] = blend(img[y0 + j, x0 + i], LIGHT, 0.35)
                elif kind < missing + 0.24:
                    # cracked: a bright hairline across the pane
                    i, j = r.randint(0, 5), 0
                    di = r.choice((-1, 1))
                    while j < 6 and 0 <= i < 6:
                        img[y0 + j, x0 + i] = blend(img[y0 + j, x0 + i], (196, 200, 190), 0.6)
                        a[j, i] = min(1.0, a[j, i] + 0.25)
                        j += 1
                        if r.random() < 0.5:
                            i += di
                alpha[ys, xs] = np.clip(a, 0, 1)
    # rust run down from under the glazing bars onto the glass
    for _ in range(26):
        x, y = r.randint(0, size - 1), r.choice((2, 9)) + 16 * r.randint(0, 7)
        for k in range(r.randint(2, 5)):
            yy2 = (y + k) % size
            if not bar[yy2, x] and alpha[yy2, x] > 0:
                img[yy2, x] = blend(img[yy2, x], RUST[2], 0.45 * (1 - k / 5))
                alpha[yy2, x] = min(1.0, alpha[yy2, x] + 0.2)
    return img, alpha


for name, seed, broken in (('steel_factory_window', 31, False), ('broken_factory_window', 32, True)):
    img, alpha = factory_window(seed, broken)
    save(img, name, alpha=alpha)
    rgba = Image.open(f'{OUT}/block/{name}.png').convert('RGBA')
    rgba.crop((0, 0, 16, 16)).save(f'{OUT}/item/{name}.png')  # inventory icon: one block of the sheet
    # the sash seen edge-on (the pane's top, bottom and ends): dark painted steel
    t = Tex(f'{name}_edge', seed=seed + 100)
    a = weathered_steel(16, np.random.default_rng(seed + 100), rust_amount=0.4)
    for y in range(16):
        for x in range(16):
            c = mix((40, 44, 38), tuple(a[y, x]), 0.45 if (a[y, x][0] - a[y, x][2]) > 14 else 0.15)
            t.set(x, y, c)
    t.save()

# tread plate (diamond plate): raised lentil bars in alternating diagonals every 4 px, steel worn bright along
# walking paths, rust and grime sitting in the recesses. One sheet, so a floor reads as one plate.
rng = np.random.default_rng(33); r = random.Random(33)
base = weathered_steel(SHEET, rng, rust_amount=0.45, grain=8)
base = blend(base, (46, 45, 44), 0.45)
yy, xx = np.mgrid[0:SHEET, 0:SHEET]
cx, cy = xx % 4, yy % 4
cell = ((xx // 4) + (yy // 4)) % 2 == 0
# a lentil is two pixels on a short diagonal: / in one 4 px cell, \ in the next. The upper pixel catches the light,
# the plate just below-right of it is in shadow.
lit = np.where(cell, (cx == 2) & (cy == 1), (cx == 1) & (cy == 1))
low = np.where(cell, (cx == 1) & (cy == 2), (cx == 2) & (cy == 2))
lent = lit | low
shade = np.where(cell, (cx == 2) & (cy == 2), (cx == 2) & (cy == 3)) & ~lent
wear = fbm(SHEET, rng, [(4, 0.55), (8, 0.3), (32, 0.15)])  # where boots have polished it
worn = np.clip((wear - 0.45) * 3, 0, 1)
bump = blend(base, IRON[3], 0.35 + worn * 0.35)
bump = blend(bump, (150, 146, 138), worn * 0.25)
img = np.where(lent[..., None], bump, base)
img = blend(img, LIGHT, lit * (0.3 + worn * 0.25))
img = blend(img, DARK, low * 0.08)
img = blend(img, DARK, shade * 0.45)  # rust in the recesses, away from the worn paths
rust = ramp(RUST, 0.15 + fbm(SHEET, rng, [(16, 0.6), (64, 0.4)]) * 0.6)
rc = np.clip((fbm(SHEET, rng, [(4, 0.5), (16, 0.5)]) - 0.5) * 3, 0, 1) * (1 - worn) * (~lent)
img = blend(img, rust, rc * 0.6)
for y0 in (5, 69):  # plate seams, with a weld bead
    img[y0] = blend(img[y0], DARK, 0.6)
    img[(y0 + 1) % SHEET] = blend(img[(y0 + 1) % SHEET], RUST[3], 0.25)
for x0 in (37, 101):
    img[:, x0] = blend(img[:, x0], DARK, 0.5)
save(img, 'tread_plate')

# ---------------------------------------------------------------- 2.9: steel door, hatches, manhole cover
DOORPAINT = [(56, 62, 66), (64, 70, 74), (72, 78, 81), (80, 85, 87)]  # faded blue-grey machinery paint


def painted_steel(t, seed, flake_bias=0.0, rust_low=False):
    """16 px of painted steel flaking to rust (heavier near the bottom when rust_low: splash and standing water)."""
    rng = np.random.default_rng(seed)
    steel = weathered_steel(16, rng, rust_amount=0.6)
    paint = ramp(DOORPAINT, 0.2 + fbm(16, rng, [(2, 0.5), (4, 0.5)]) * 0.6) + (rng.random((16, 16, 1)) - 0.5) * 8
    flake = fbm(16, rng, [(2, 0.4), (4, 0.4), (8, 0.2)]) + (rng.random((16, 16)) - 0.5) * 0.35
    if rust_low:
        flake = flake + np.linspace(0, 0.35, 16)[:, None]
    cover = np.clip((flake - 0.62 + flake_bias) * 5, 0, 1)
    img = blend(paint, steel, cover)
    for y in range(16):
        for x in range(16):
            t.set(x, y, tuple(img[y, x]))


def outline_edge(t, strength=0.35):
    for i in range(16):
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            t.set(x, y, mix(t.get(x, y), DARK, strength))


def strap(t, y, length=5):
    """A hinge strap: a dark iron bar out from the hinge edge, a rivet at its end."""
    for x in range(length):
        for dy in (0, 1):
            t.set(x, y + dy, mix(IRON[1], RUST[2], t.r.uniform(0.1, 0.5)) if dy == 0 else mix(IRON[0], DARK, 0.4))
    rivet16(t, length - 2, y)


# the door, top half: a wired-glass vision panel (cutout: the wire stays, the glass is gone) in a riveted frame
t = Tex('rusted_steel_door_top', seed=601)
painted_steel(t, 601)
outline_edge(t)
for y in range(2, 11):
    for x in range(3, 13):
        if x in (3, 12) or y in (2, 10):
            t.set(x, y, mix(IRON[1], DARK, 0.35))
        elif (x - 4) % 3 == 2 or (y - 3) % 3 == 2:
            t.set(x, y, mix(IRON[2], RUST[3], t.r.uniform(0.0, 0.5)))  # wire
        else:
            t.im.putpixel((x, y), CLEAR)
for x in range(3, 13):
    t.set(x, 11, mix(t.get(x, 11), DARK, 0.3))  # shadow under the panel
strap(t, 4, 3)  # short, under the vision panel
strap(t, 13)
for y in (3, 7, 11):
    rivet16(t, 13, y)
for _ in range(4):
    drip_x = t.r.randint(4, 11)
    for y in range(11, 16):
        if t.r.random() < 0.7:
            t.set(drip_x, y, mix(t.get(drip_x, y), RUST[2], 0.45))
t.save()

# bottom half: two stiffening ribs, a scuffed kick plate, the lever's escutcheon at the top on the latch side
t = Tex('rusted_steel_door_bottom', seed=602)
painted_steel(t, 602, rust_low=True)
outline_edge(t)
for y0 in (5, 9):
    for x in range(1, 15):
        t.set(x, y0, mix(t.get(x, y0), LIGHT, 0.12))
        t.set(x, y0 + 1, mix(t.get(x, y0 + 1), DARK, 0.35))
for y in range(12, 15):
    for x in range(1, 15):
        c = mix(IRON[1], RUST[t.r.randint(1, 4)], t.r.uniform(0.2, 0.8))  # kick plate, scuffed to bare rusty steel
        t.set(x, y, mix(c, LIGHT, 0.12) if y == 12 else c)
for x in (2, 13):
    rivet16(t, x, 12)
for y in range(0, 5):
    for x in (12, 13):
        t.set(x, y, mix(IRON[0], DARK, 0.25))  # escutcheon
t.set(12, 3, (18, 16, 15)); t.set(13, 3, (18, 16, 15))  # keyhole
for y in (2, 13):
    strap(t, y)
t.save()

# inventory icon: the door, both halves squeezed side by side like vanilla's door items
top = Image.open(f'{OUT}/block/rusted_steel_door_top.png').convert('RGBA')
bottom = Image.open(f'{OUT}/block/rusted_steel_door_bottom.png').convert('RGBA')
icon = Image.new('RGBA', (16, 16), CLEAR)
icon.alpha_composite(top.resize((8, 8), Image.NEAREST), (4, 0))
icon.alpha_composite(bottom.resize((8, 8), Image.NEAREST), (4, 8))
icon.save(f'{OUT}/item/rusted_steel_door.png')

# hatch: painted plate in an angle frame, a pressed stiffener cross, hinge straps along the hinge edge
t = Tex('rusted_hatch', seed=603)
painted_steel(t, 603, flake_bias=0.08)
outline_edge(t, 0.45)
for i in range(1, 15):
    for (x, y) in ((i, 1), (1, i)):
        t.set(x, y, mix(t.get(x, y), LIGHT, 0.12))
    for (x, y) in ((i, 14), (14, i)):
        t.set(x, y, mix(t.get(x, y), DARK, 0.25))
for k in range(3, 13):  # the stiffener cross pressed into the plate
    for (x, y) in ((k, k), (k, 15 - k)):
        t.set(x, y, mix(t.get(x, y), DARK, 0.22))
for x in (3, 11):  # hinge straps at the hinge edge (the texture's top, as vanilla's orientable trapdoors lay it)
    for y in range(0, 5):
        t.set(x, y, mix(IRON[1], RUST[2], t.r.uniform(0.1, 0.5)))
        t.set(x + 1, y, mix(IRON[0], DARK, 0.4))
    rivet16(t, x, 3)
for x in range(5, 11):  # shadow where the lifting handle sits
    t.set(x, 14, mix(t.get(x, 14), DARK, 0.3))
for (x, y) in ((2, 2), (12, 2), (2, 12), (12, 12)):
    rivet16(t, x, y)
t.save()

# manhole cover: a round cast-iron lid with a raised grid, in a square frame; two lifting holes
t = Tex('manhole_cover', seed=604)
rng = np.random.default_rng(604)
iron = weathered_steel(16, rng, rust_amount=0.35)
for y in range(16):
    for x in range(16):
        d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
        base = mix(tuple(iron[y, x]), IRON[0], 0.45)
        if d > 7.6:      # the frame corners
            c = mix(tuple(iron[y, x]), RUST[1], 0.35)
        elif d > 6.6:    # the gap round the lid, packed with grime
            c = mix(DARK, RUST[0], 0.4)
        elif d > 5.7:    # the lid's rim
            c = mix(base, LIGHT, 0.12 if y < 8 else 0.0)
        else:            # the raised grid, worn bright on top, dark between
            c = mix(base, IRON[3], 0.3) if (x % 3 == 1 or y % 3 == 1) else mix(base, DARK, 0.25)
        t.set(x, y, c)
for (x, y) in ((5, 7), (10, 8)):
    t.set(x, y, (16, 14, 13))  # lifting holes
t.save()

# ---------------------------------------------------------------- 2.11: burning barrel
# a drum burnt down to bare steel: the paint scorched off, heavy rust and soot, a row of punched air holes low
# down that glow when it's lit; inside, charred steel and a bed of embers (animated) or cold ash
def barrel_side(lit):
    t = Tex('burning_barrel_side' + ('' if lit else '_off'), seed=701)
    a = weathered_steel(16, np.random.default_rng(701), rust_amount=0.8)
    soot = fbm(16, np.random.default_rng(702), [(2, 0.5), (4, 0.5)])
    for y in range(16):
        for x in range(16):
            c = tuple(a[y, x])
            c = mix(c, (24, 21, 19), 0.25 + (1 - y / 15) * 0.35 * soot[y, x] + (0.15 if y < 3 else 0))  # soot up top
            if t.r.random() < 0.05:
                c = mix(c, PAINT[1], 0.6)  # a fleck of the old olive paint
            t.set(x, y, c)
    for x in (2, 6, 10, 14):  # air holes, two pixels, near the bottom
        for y in (12, 13):
            if lit:
                t.set(x, y, (255, 178, 70) if y == 13 else (226, 120, 42))
                t.set(x, y - 1, mix(t.get(x, y - 1), (150, 70, 30), 0.45))  # glow on the steel above
            else:
                t.set(x, y, (18, 16, 15))
    t.save()


barrel_side(True)
barrel_side(False)
t = Tex('burning_barrel_inside', seed=703)
for y in range(16):
    for x in range(16):
        t.set(x, y, mix((26, 23, 21), RUST[0], t.r.uniform(0, 0.35)))
t.save()
# embers: four frames of coals glowing and dimming, animated like vanilla's lit campfire log
frames = Image.new('RGBA', (16, 64), CLEAR)
er = random.Random(704)
heat = [[er.random() for _ in range(16)] for _ in range(16)]
for f in range(4):
    for y in range(16):
        for x in range(16):
            h = (heat[y][x] + 0.25 * math.sin(f * math.pi / 2 + (x * 1.7 + y * 2.3))) % 1.0
            if h > 0.72:
                c = mix((236, 140, 50), (255, 214, 120), (h - 0.72) / 0.28)
            elif h > 0.45:
                c = mix((92, 30, 16), (200, 80, 30), (h - 0.45) / 0.27)
            else:
                c = mix((22, 18, 17), (54, 44, 40), h / 0.45)
            frames.putpixel((x, y + 16 * f), clamp(c) + (255,))
frames.save(f'{OUT}/block/burning_barrel_embers.png')
with open(f'{OUT}/block/burning_barrel_embers.png.mcmeta', 'w') as fh:
    fh.write('{\n  "animation": {\n    "frametime": 6,\n    "interpolate": true\n  }\n}\n')
t = Tex('burning_barrel_ash', seed=705)
for y in range(16):
    for x in range(16):
        c = mix((70, 68, 66), (34, 31, 29), t.r.random())
        if t.r.random() < 0.08:
            c = (20, 18, 17)  # a charred lump
        t.set(x, y, c)
t.save()

# ---------------------------------------------------------------- 2.12: crates and shipping containers
WOOD = [(66, 60, 52), (80, 72, 61), (94, 85, 71), (108, 98, 82)]        # weathered pine gone silver-brown
ROT = [(36, 33, 28), (46, 42, 35), (56, 51, 41), (66, 60, 48)]         # wet, rotting
MOSS = (60, 70, 44)


def boards(name, palette, seed, rot=False, nails=False):
    """Planking with the grain running along u: tone per row, darker grain streaks, a knot or two, splits;
    rot adds black-green rot and moss creeping along the grain."""
    t = Tex(name, seed=seed)
    rows = [t.r.uniform(0.2, 0.8) for _ in range(16)]
    for y in range(16):
        for x in range(16):
            v = rows[y] + t.r.uniform(-0.12, 0.12)
            t.set(x, y, tuple(ramp(palette, np.array(v))))
    for _ in range(9):  # grain streaks
        y, x = t.r.randint(0, 15), t.r.randint(0, 15)
        for k in range(t.r.randint(3, 9)):
            t.set((x + k) % 16, y, mix(t.get((x + k) % 16, y), DARK, 0.35))
    for _ in range(t.r.randint(1, 2)):  # knots
        kx, ky = t.r.randint(2, 13), t.r.randint(2, 13)
        for dx, dy in ((0, 0), (1, 0), (-1, 0)):
            t.set(kx + dx, ky + dy, mix(t.get(kx + dx, ky + dy), (40, 32, 26), 0.6 if dx == 0 else 0.35))
    if rot:
        rng = np.random.default_rng(seed)
        blot = fbm(16, rng, [(2, 0.5), (4, 0.5)])
        for y in range(16):
            for x in range(16):
                if blot[y, x] > 0.55:
                    t.set(x, y, mix(t.get(x, y), (24, 26, 20), (blot[y, x] - 0.55) * 1.8))
                if blot[y, x] > 0.75 and t.r.random() < 0.5:
                    t.set(x, y, mix(MOSS, t.get(x, y), 0.3))
    if nails:  # nail heads near both ends, as on a frame board
        for x in (1, 14):
            for y in (4, 11):
                t.set(x, y, mix(IRON[2], RUST[3], 0.5))
    t.save()


boards('crate_wood', WOOD, 801)
boards('crate_wood_frame', [mix(c, DARK, 0.12) for c in WOOD], 802, nails=True)
boards('crate_wood_rotten', ROT, 803, rot=True)
boards('crate_wood_rotten_frame', [mix(c, DARK, 0.1) for c in ROT], 804, rot=True, nails=True)

t = Tex('crate_straw', seed=805)  # what shows through the gaps: dark, with packing straw
for y in range(16):
    for x in range(16):
        t.set(x, y, mix((22, 19, 16), (34, 29, 23), t.r.random()))
for _ in range(22):
    x, y = t.r.randint(0, 15), t.r.randint(0, 15)
    dx = t.r.choice((-1, 1))
    for k in range(t.r.randint(2, 6)):
        t.set(x, y, mix((98, 84, 54), (70, 60, 40), t.r.random()))
        x = (x + dx) % 16
        if t.r.random() < 0.4:
            y = (y + 1) % 16
t.save()

# steel crate: faded olive military paint on sheet steel flaking to rust; an angle-iron frame; heavy rust for torn edges
t = Tex('steel_crate_panel', seed=806)
painted = weathered_steel(16, np.random.default_rng(806), rust_amount=0.55)
for y in range(16):
    for x in range(16):
        st = tuple(painted[y, x])
        c = mix(PAINT[t.r.randint(0, 3)], st, 0.85 if st[0] - st[2] > 14 else 0.12)
        if y in (5, 10):
            c = mix(c, DARK, 0.25)  # pressed stiffening ribs
        if y in (6, 11):
            c = mix(c, LIGHT, 0.08)
        t.set(x, y, c)
for x in range(4, 12):  # the remains of a stencilled panel, worn
    if t.r.random() < 0.6:
        t.set(x, 2, mix(t.get(x, 2), (150, 146, 128), 0.35))
t.save()
t = Tex('steel_crate_frame', seed=807)
steel16(t, 0.6)
for y in range(16):
    for x in range(16):
        t.set(x, y, mix(t.get(x, y), IRON[0], 0.3))
for x in (2, 7, 12):
    rivet16(t, x, 1)
t.save()
t = Tex('steel_crate_rust', seed=808)
for y in range(16):
    for x in range(16):
        t.set(x, y, mix(RUST[t.r.randint(0, 3)], DARK, t.r.uniform(0, 0.4)))
t.save()

# wire mesh crate: galvanised square mesh on a 3 px pitch (cutout), and the same torn open
for name, torn in (('crate_mesh', False), ('crate_mesh_torn', True)):
    t = Tex(name, seed=809)
    for y in range(16):
        for x in range(16):
            if x % 3 == 1 or y % 3 == 1:
                d = ((x - 8) ** 2 + (y - 7.5) ** 2) ** 0.5
                if torn and d < 4.6 + t.r.uniform(-1, 1):
                    continue
                c = mix((112, 114, 112), RUST[3], t.r.uniform(0, 0.45))
                if x % 3 == 1 and y % 3 == 1:
                    c = mix(c, LIGHT, 0.2)  # weld spots at the crossings
                t.set(x, y, c)
    if torn:  # snapped wire ends curling out round the hole
        for (x, y) in ((4, 5), (11, 4), (12, 9), (5, 11), (9, 12)):
            t.set(x, y, (150, 150, 144))
    t.save()

# ---- shipping containers: trapezoid-corrugated walls as one big sheet per finish, a connected frame sheet
# (rails, corner posts, corner castings) and a door leaf
CONTAINER_PAINT = {
    'red': [(80, 38, 30), (94, 45, 36), (108, 53, 42), (120, 61, 48)],
    'blue': [(46, 57, 68), (54, 66, 79), (63, 76, 89), (72, 85, 97)],
    'green': [(52, 61, 47), (60, 70, 54), (69, 79, 61), (78, 88, 68)],
}
GLYPHS = {  # a 3x5 stencil font for the box number
    'R': ['XX.', 'X.X', 'XX.', 'X.X', 'X.X'], 'B': ['XX.', 'X.X', 'XX.', 'X.X', 'XX.'], 'U': ['X.X', 'X.X', 'X.X', 'X.X', 'XXX'],
    '0': ['XXX', 'X.X', 'X.X', 'X.X', 'XXX'], '1': ['.X.', 'XX.', '.X.', '.X.', 'XXX'], '2': ['XX.', '..X', '.X.', 'X..', 'XXX'],
    '5': ['XXX', 'X..', 'XX.', '..X', 'XX.'], '7': ['XXX', '..X', '.X.', '.X.', '.X.'], '8': ['XXX', 'X.X', 'XXX', 'X.X', 'XXX'],
    '3': ['XX.', '..X', '.X.', '..X', 'XX.'], ' ': ['...'] * 5}
RIB = [1.06, 1.06, 1.06, 0.78, 0.9, 0.9, 0.9, 1.14]  # outer face, falling slope, inner face, rising slope (8 px)


def container_sheet(finish, seed):
    rng = np.random.default_rng(seed); r = random.Random(seed)
    steel = weathered_steel(SHEET, rng, rust_amount=0.75)
    if finish == 'bare':
        img = steel * 0.95
        cover = np.ones((SHEET, SHEET))
    else:
        paint = ramp(CONTAINER_PAINT[finish], 0.15 + fbm(SHEET, rng, [(4, 0.4), (16, 0.35), (64, 0.25)]) * 0.75)
        paint += (rng.random((SHEET, SHEET, 1)) - 0.5) * 8
        fade = fbm(SHEET, rng, [(2, 0.6), (8, 0.4)])  # sun-faded in broad patches
        paint = blend(paint, (128, 122, 112), fade[..., None] * 0.18)
        flake = fbm(SHEET, rng, [(8, 0.45), (16, 0.35), (64, 0.2)]) + (rng.random((SHEET, SHEET)) - 0.5) * 0.3
        cover = np.clip((flake - 0.62) * 5, 0, 1)
        img = blend(paint, steel, cover)
    xx = np.arange(SHEET) % 8
    img = img * np.array(RIB)[xx][None, :, None]
    # rust streaks run down the ribs' inner faces from the top rail, some from scrapes
    for _ in range(46):
        x = r.choice((4, 5, 6)) + 8 * r.randint(0, 15)
        drip(img, x, r.randint(0, SHEET - 1), r.randint(10, 40), RUST[2], 0.4, r)
    for _ in range(10):  # forklift scrapes: short bright horizontal scratches to bare steel
        x, y = r.randint(0, SHEET - 1), r.randint(0, SHEET - 1)
        for k in range(r.randint(4, 12)):
            img[y, (x + k) % SHEET] = blend(img[y, (x + k) % SHEET], IRON[3], 0.5)
    if finish != 'bare':  # the box number, stencilled and worn, once on the sheet
        text, x0, y0 = 'RRBU 275180 3', 6, 22
        for ch in text:
            g = GLYPHS[ch]
            for gy, row in enumerate(g):
                for gx, on in enumerate(row):
                    if on == 'X' and r.random() < 0.82:
                        img[y0 + gy, x0 + gx] = blend(img[y0 + gy, x0 + gx], (168, 162, 148), 0.6)
            x0 += 4
    return img


def container_frame(finish, seed):
    """4x4 tiles of 16 px, one per combination of frame edges (bit 1 top, 2 right, 4 bottom, 8 left), transparent
    where there's no frame: 3 px rails and posts, a corner casting with its oval hole where two meet."""
    ct = Image.new('RGBA', (64, 64), CLEAR)
    steel = weathered_steel(16, np.random.default_rng(seed), rust_amount=0.6)
    pal = CONTAINER_PAINT.get(finish)
    rr = random.Random(seed)
    for mask in range(16):
        ox, oy = (mask % 4) * 16, (mask // 4) * 16
        top, right, bottom, left = mask & 1, mask & 2, mask & 4, mask & 8

        def on(x, y):
            return (top and y <= 2) or (bottom and y >= 13) or (left and x <= 2) or (right and x >= 13)
        for y in range(16):
            for x in range(16):
                if on(x, y):
                    st = tuple(steel[y, x])
                    c = st if pal is None else mix(mix(pal[rr.randint(0, 3)], DARK, 0.15), st, 0.75 if st[0] - st[2] > 16 else 0.2)
                    outer = (top and y == 0) or (bottom and y == 15) or (left and x == 0) or (right and x == 15)
                    inner = (top and y == 2) or (bottom and y == 13) or (left and x == 2) or (right and x == 13)
                    c = mix(c, LIGHT, 0.12) if outer else mix(c, DARK, 0.3) if inner else c
                    ct.putpixel((ox + x, oy + y), clamp(c) + (255,))
        for cx, cy, a1, a2 in ((0, 0, top, left), (12, 0, top, right), (0, 12, bottom, left), (12, 12, bottom, right)):
            if a1 and a2:  # corner casting: a heavy block with an oval twistlock hole
                for y in range(4):
                    for x in range(4):
                        ct.putpixel((ox + cx + x, oy + cy + y), clamp(mix(IRON[1], RUST[3], rr.uniform(0.2, 0.6))) + (255,))
                ct.putpixel((ox + cx + 1, oy + cy + 1), (16, 14, 13, 255))
                ct.putpixel((ox + cx + 2, oy + cy + 1), (16, 14, 13, 255))
                ct.putpixel((ox + cx + 1, oy + cy + 2), (30, 26, 24, 255))
                ct.putpixel((ox + cx + 2, oy + cy + 2), (30, 26, 24, 255))
    return ct


def container_door(finish, seed):
    """One door leaf a block wide: finer vertical ribbing, dark seams at the leaf edges, shadows beside the two
    locking rods (the rods themselves are 3D)."""
    t = Tex(f'{finish}_container_door', seed=seed)
    a = weathered_steel(16, np.random.default_rng(seed), rust_amount=0.75)
    pal = CONTAINER_PAINT.get(finish)
    for y in range(16):
        for x in range(16):
            st = tuple(a[y, x])
            c = st if pal is None else mix(pal[t.r.randint(0, 3)], st, 0.85 if st[0] - st[2] > 16 else 0.15)
            c = mix(c, LIGHT, 0.08) if x % 4 == 0 else mix(c, DARK, 0.18) if x % 4 == 2 else c
            if x in (0, 15):
                c = mix(c, DARK, 0.5)  # where the leaves meet
            if x in (6, 12):
                c = mix(c, DARK, 0.3)  # shadow of each rod
            t.set(x, y, c)
    for _ in range(5):
        x = t.r.randint(1, 14)
        for y in range(t.r.randint(0, 8), 16):
            if t.r.random() < 0.7:
                t.set(x, y, mix(t.get(x, y), RUST[2], 0.45))
    t.save()


for i, finish in enumerate(('red', 'blue', 'green', 'bare')):
    save(container_sheet(finish, 820 + i), f'{finish}_container')
    container_frame(finish, 830 + i).save(f'{OUT}/block/{finish}_container_ct.png')
    container_door(finish, 840 + i)
t = Tex('container_interior', seed=850)  # what a rust hole looks into: a dark box, plywood floor faintly lit
for y in range(16):
    for x in range(16):
        t.set(x, y, mix((20, 18, 17), RUST[0], t.r.uniform(0, 0.3)))
t.save()

# ---------------------------------------------------------------- 2.13: painted plating, rust-through, brick, firebrick, breeze block
PLATE_PAINT = {
    'red_oxide': [(70, 34, 28), (82, 40, 32), (94, 47, 37), (104, 54, 42)],   # red-oxide primer
    'olive_drab': [(50, 54, 40), (58, 62, 46), (66, 70, 52), (74, 77, 58)],
    'industrial_blue': [(42, 54, 66), (50, 63, 76), (58, 72, 85), (66, 80, 92)],
}
for i, (name, pal) in enumerate(PLATE_PAINT.items()):
    rng = np.random.default_rng(900 + i); r = random.Random(900 + i)
    steel = weathered_steel(SHEET, rng, rust_amount=0.6)
    paint = ramp(pal, 0.15 + fbm(SHEET, rng, [(4, 0.4), (16, 0.35), (64, 0.25)]) * 0.75) + (rng.random((SHEET, SHEET, 1)) - 0.5) * 8
    flake = fbm(SHEET, rng, [(8, 0.45), (16, 0.35), (64, 0.2)]) + (rng.random((SHEET, SHEET)) - 0.5) * 0.3
    img = blend(paint, steel, np.clip((flake - 0.6) * 5, 0, 1))
    panels(img, r)  # the same plate seams, rust bleeding from them
    save(img, f'{name}_plating')

# rust-through plating: the plating, eaten into ragged holes (transparent) with crumbling rust round their rims
rng = np.random.default_rng(910); r = random.Random(910)
img = weathered_steel(SHEET, rng, rust_amount=0.8)
panels(img, r)
eat = fbm(SHEET, rng, [(8, 0.45), (16, 0.35), (32, 0.2)]) + (rng.random((SHEET, SHEET)) - 0.5) * 0.12
hole = eat > 0.64
rim = (eat > 0.56) & ~hole
img = blend(img, RUST[1], rim * 0.75)
img = blend(img, DARK, (np.roll(hole, -1, 0) & ~hole) * 0.4)  # shadow at the hole's lower lip
save(img, 'rust_through_plating', alpha=(~hole).astype(float))


def brick_sheet(seed, base, mortar, soot_amount, scorch=False):
    """Bricks 8 x 4 px in stretcher bond, each brick its own tone, mortar raked back, soot streaked down from
    above (and on firebrick, heat-scorched patches glazed dark)."""
    rng = np.random.default_rng(seed); r = random.Random(seed)
    img = np.zeros((SHEET, SHEET, 3))
    for row in range(SHEET // 4):
        off = 4 if row % 2 else 0
        for col in range(SHEET // 8 + 1):
            x0 = (col * 8 + off) % SHEET
            tone = r.uniform(0, 1)
            for y in range(row * 4, row * 4 + 4):
                for x in range(x0, x0 + 8):
                    xx = x % SHEET
                    c = ramp(base, np.array(np.clip(tone + rng.uniform(-0.12, 0.12), 0, 1)))
                    if y == row * 4 + 3 or xx == (x0 + 7) % SHEET:
                        c = np.array(mortar, dtype=float) * rng.uniform(0.9, 1.05)
                    elif y == row * 4:
                        c = c * 1.06  # the brick's top arris catches light
                    img[y, xx] = c
    soot = fbm(SHEET, rng, [(4, 0.4), (16, 0.4), (64, 0.2)])
    streak = (fbm(SHEET, rng, [(32, 1.0)])[0] > 0.5).astype(float)[None, :] * 0.25
    img = blend(img, (22, 19, 17), np.clip((soot - (1 - soot_amount)) * 2.2 + streak * soot, 0, 0.85))
    if scorch:
        burn = np.clip((fbm(SHEET, rng, [(4, 0.6), (8, 0.4)]) - 0.6) * 3, 0, 1)
        img = blend(img, (58, 40, 30), burn * 0.6)
    for _ in range(30):  # efflorescence: pale salt run under a few joints
        drip(img, r.randint(0, SHEET - 1), 4 * r.randint(0, 31) + 3, r.randint(2, 6), (150, 146, 136), 0.25, r)
    img += (rng.random((SHEET, SHEET, 1)) - 0.5) * 8
    return img


save(brick_sheet(911, [(70, 40, 32), (84, 48, 38), (98, 56, 44), (110, 64, 50)], (88, 84, 78), 0.55), 'sooty_brick')
save(brick_sheet(912, [(124, 108, 82), (136, 119, 91), (147, 130, 100), (156, 140, 109)], (104, 98, 88), 0.4, scorch=True), 'firebrick')

# breeze block: grey concrete masonry units 16 x 8 px, coursed and staggered, open cores showing as faint
# shadows, grime run from the bed joints
rng = np.random.default_rng(913); r = random.Random(913)
img = ramp(CONC, 0.25 + fbm(SHEET, rng, [(8, 0.5), (32, 0.5)]) * 0.55) + (rng.random((SHEET, SHEET, 1)) - 0.5) * 16
pits = rng.random((SHEET, SHEET)) < 0.08  # the open, coarse texture of breeze block
img = blend(img, (74, 72, 68), pits * 0.5)
yy, xx = np.mgrid[0:SHEET, 0:SHEET]
course = yy // 8
lx = (xx + (course % 2) * 8) % 16
joint = (yy % 8 == 7) | (lx == 15)
img = blend(img, (70, 68, 64), joint * 0.6)
img = blend(img, LIGHT, ((yy % 8 == 0) & ~joint) * 0.08)
for _ in range(40):
    drip(img, r.randint(0, SHEET - 1), 8 * r.randint(0, 15) + 8, r.randint(3, 10), (78, 76, 72), 0.3, r)
save(img, 'breeze_block')

# decorative screen block: cast concrete; the openings are cut right through it in the model (make_data.py), so
# the face texture is solid: weathered concrete with a faint joint where four cast cells meet, and a darker,
# grimier texture for the walls of the openings
t = Tex('breeze_screen_block', seed=914)
a = ramp(CONC, 0.3 + fbm(16, np.random.default_rng(914), [(2, 0.5), (4, 0.5)]) * 0.5)
for y in range(16):
    for x in range(16):
        c = tuple(a[y, x])
        if t.r.random() < 0.08:
            c = mix(c, (74, 72, 68), 0.5)
        if x in (0, 15) or y in (0, 15):
            c = mix(c, (88, 86, 80), 0.3)
        t.set(x, y, c)
t.save()
t = Tex('breeze_screen_inner', seed=915)
for y in range(16):
    for x in range(16):
        c = mix(CONC[0], (70, 68, 64), t.r.uniform(0.2, 0.6))
        if y > 11 and t.r.random() < 0.4:
            c = mix(c, (60, 56, 50), 0.4)  # dirt washed into the bottom of each opening
        t.set(x, y, c)
t.save()

# ---------------------------------------------------------------- 2.14: floodlight, fluorescent strip, amber beacon
t = Tex('floodlight_housing', seed=950)  # cast aluminium painted grey-green, chalked and weathered
a = weathered_steel(16, np.random.default_rng(950), rust_amount=0.3)
for y in range(16):
    for x in range(16):
        c = mix((70, 76, 72), tuple(a[y, x]), 0.35 if t.r.random() < 0.8 else 0.7)
        if y % 3 == 0:
            c = mix(c, DARK, 0.2)  # cooling fins
        t.set(x, y, c)
t.save()
for lit in (True, False):
    t = Tex('floodlight_lens' + ('' if lit else '_off'), seed=951)
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if lit:  # low-pressure sodium: deep orange-amber, hottest at the tube, reflector facets round it
                c = mix((255, 196, 104), (214, 112, 34), min(1, d / 9))
                if abs(y - 7.5) < 1.2:
                    c = mix(c, (255, 230, 170), 0.6)
            else:
                c = mix((92, 96, 92), (60, 62, 60), min(1, d / 9))
            if (x + y) % 5 == 0:
                c = mix(c, (255, 255, 255) if lit else LIGHT, 0.12)  # facets of the reflector behind the glass
            if x in (0, 15) or y in (0, 15):
                c = mix(c, DARK, 0.6)  # the bezel
            t.set(x, y, c)
    t.save()
t = Tex('fluorescent_housing', seed=952)  # enamelled steel batten, yellowed and flyblown
for y in range(16):
    for x in range(16):
        c = mix((150, 146, 132), (118, 112, 98), t.r.random() * 0.7)
        if t.r.random() < 0.06:
            c = mix(c, DARK, 0.5)  # dead flies and grime specks
        if t.r.random() < 0.04:
            c = mix(c, RUST[3], 0.6)
        t.set(x, y, c)
t.save()
for lit in (True, False):
    t = Tex('fluorescent_tube' + ('' if lit else '_off'), seed=953)
    for y in range(16):
        for x in range(16):
            if lit:
                c = mix((236, 244, 236), (200, 214, 206), abs(y - 7.5) / 8)
            else:
                c = mix((150, 156, 152), (112, 116, 112), abs(y - 7.5) / 8)
            if x in (0, 1, 14, 15):
                c = mix(c, (60, 56, 52), 0.55 if lit else 0.65)  # the darkened ends of an old tube
            t.set(x, y, c)
    t.save()

# amber beacon: four sides of the dome, each animated so a bright beam sweeps round them in turn
BEACON_FRAMES = 8
for side in range(4):
    strip = Image.new('RGBA', (16, 16 * BEACON_FRAMES), CLEAR)
    for f in range(BEACON_FRAMES):
        # the beam is on this side for two frames of the eight, fading in and out on the frames either side
        phase = (f - side * 2) % BEACON_FRAMES
        level = {0: 1.0, 1: 0.75, 7: 0.4, 2: 0.25}.get(phase, 0.0)
        for y in range(16):
            for x in range(16):
                base = mix((126, 70, 18), (176, 104, 30), 1 - abs(x - 7.5) / 8)
                c = mix(base, (255, 214, 120), level * (1 - abs(x - 7.5) / 10))
                if y % 4 == 0:
                    c = mix(c, DARK, 0.15)  # the lens's ribs
                strip.putpixel((x, y + 16 * f), clamp(c) + (255,))
    strip.save(f'{OUT}/block/amber_beacon_{side}.png')
    with open(f'{OUT}/block/amber_beacon_{side}.png.mcmeta', 'w') as fh:
        fh.write('{\n  "animation": {\n    "frametime": 2\n  }\n}\n')
t = Tex('amber_beacon_off', seed=954)
for y in range(16):
    for x in range(16):
        c = mix((92, 58, 22), (120, 80, 32), 1 - abs(x - 7.5) / 8)
        t.set(x, y, mix(c, DARK, 0.15) if y % 4 == 0 else c)
t.save()

# ---------------------------------------------------------------- 2.15: props
for name, pal in (('gas_cylinder_maroon', [(64, 30, 30), (74, 36, 35), (84, 42, 40)]),
                  ('gas_cylinder_black', [(30, 30, 30), (38, 38, 38), (46, 46, 45)]),
                  ('gas_cylinder_grey', [(86, 88, 86), (98, 100, 97), (110, 112, 108)])):
    t = Tex(name, seed=sum(map(ord, name)))
    a = weathered_steel(16, np.random.default_rng(len(name) * 7), rust_amount=0.55)
    for y in range(16):
        for x in range(16):
            st = tuple(a[y, x])
            c = mix(pal[t.r.randint(0, 2)], st, 0.8 if st[0] - st[2] > 16 else 0.12)
            if y in (3, 4):
                c = mix(c, (150, 146, 132), 0.55)  # a pale identification band
            t.set(x, y, c)
    t.save()

t = Tex('crane_hook', seed=962)  # forged hook in faded safety yellow, chipped to rust
a = weathered_steel(16, np.random.default_rng(962), rust_amount=0.6)
for y in range(16):
    for x in range(16):
        st = tuple(a[y, x])
        t.set(x, y, mix(mix((150, 124, 48), (124, 102, 40), t.r.random()), st, 0.85 if st[0] - st[2] > 16 else 0.15))
t.save()

# oil slick: a ragged black puddle with a rainbow sheen, soaked-in edges (alpha)
t = Tex('oil_puddle', seed=965)
blob = fbm(16, np.random.default_rng(965), [(2, 0.6), (4, 0.4)])
for y in range(16):
    for x in range(16):
        d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5 / 8
        v = blob[y, x] - d * 0.9
        if v < -0.05:
            continue
        sheen = math.sin((x * 0.9 + y * 0.6) + blob[y, x] * 6)
        c = (14, 13, 13) if t.r.random() < 0.8 else (24, 22, 22)
        if sheen > 0.75:
            c = mix(c, (64, 46, 78), 0.5)
        elif sheen < -0.85:
            c = mix(c, (40, 64, 58), 0.45)
        a = 230 if v > 0.08 else 150
        t.set(x, y, c, a)
t.save()

# warning signs: enamelled steel plates gone chalky, chipped to rust at the edges and round the two fixing holes
def sign(name, draw, ground=(176, 170, 152)):
    t = Tex(name, seed=sum(map(ord, name)))
    for y in range(16):
        for x in range(16):
            t.set(x, y, mix(ground, (150, 144, 128), t.r.random() * 0.5))
    draw(t)
    for i in range(16):  # rolled edge and chipping
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            t.set(x, y, mix((60, 58, 54), RUST[2], t.r.random()))
    for _ in range(10):
        x, y = t.r.choice((t.r.randint(1, 14), t.r.choice((1, 14)))), t.r.randint(1, 14)
        t.set(x, y, mix(RUST[2], t.get(x, y), 0.3))
    for (x, y) in ((2, 2), (13, 13)):
        t.set(x, y, (24, 22, 20))
        t.set(x + 1, y, mix(RUST[1], t.get(x + 1, y), 0.4))
    t.save()


YEL, BLK, RED, WHT = (172, 142, 50), (30, 28, 27), (132, 40, 32), (176, 170, 152)


def high_voltage(t):
    for y in range(3, 14):
        half = (y - 3) * 0.62
        for x in range(16):
            if abs(x - 7.5) <= half + 0.5:
                edge = abs(x - 7.5) > half - 0.6 or y == 13
                t.set(x, y, BLK if edge else YEL)
    for (x, y) in ((8, 5), (8, 6), (7, 7), (7, 8), (8, 8), (9, 8), (8, 9), (8, 10), (7, 11)):
        t.set(x, y, BLK)  # the bolt


def flammable(t):
    for y in range(16):
        for x in range(16):
            if abs(x - 7.5) + abs(y - 7.5) <= 7:
                t.set(x, y, BLK if abs(x - 7.5) + abs(y - 7.5) > 6.2 else RED)
    for (x, y) in ((7, 4), (8, 5), (7, 6), (8, 6), (6, 7), (7, 7), (8, 7), (9, 7), (6, 8), (7, 8), (8, 8), (9, 8), (7, 9), (8, 9), (7, 10), (8, 10)):
        t.set(x, y, WHT)  # flame
    for x in range(5, 11):
        t.set(x, 11, WHT)


def no_entry(t):
    for y in range(16):
        for x in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d < 6.5:
                t.set(x, y, RED)
    for y in (7, 8):
        for x in range(4, 12):
            t.set(x, y, WHT)


def danger(t):
    for y in range(2, 7):
        for x in range(1, 15):
            t.set(x, y, BLK)
    for y in range(3, 6):
        for x in range(3, 13):
            if ((x - 7.5) / 5) ** 2 + ((y - 4) / 1.6) ** 2 <= 1:
                t.set(x, y, RED)
    for y in (9, 11, 13):  # the warning's words, worn past reading
        for x in range(3, 13):
            if t.r.random() < 0.7:
                t.set(x, y, mix(BLK, WHT, 0.25))


sign('sign_high_voltage', high_voltage)
sign('sign_flammable', flammable)
sign('sign_no_entry', no_entry)
sign('sign_danger', danger)

# ---------------------------------------------------------------- 3.1: pallet boards
# One texture per wood, laid out in strips: five 3 px boards (rows 0-14), each its own tone, so every board of a
# pallet maps onto one strip and reads as one plank; flat and low-contrast like the rest of the mod, a couple of
# grain lines, nail heads where it crosses what's under it. Row 15 is end grain for the blocks.
PALLET_WOODS = {
    'pine': [(112, 98, 74), (120, 105, 80), (104, 91, 69), (116, 101, 77), (98, 86, 66)],
    'grey': [(92, 88, 80), (100, 95, 86), (86, 82, 75), (96, 92, 84), (82, 78, 71)],
    'stained': [(74, 58, 44), (80, 63, 48), (68, 54, 41), (77, 61, 46), (64, 51, 39)],
}
for wood, tones in PALLET_WOODS.items():
    t = Tex(f'pallet_{wood}', seed=sum(map(ord, wood)) + 970)
    for b, base in enumerate(tones):
        for row in range(3):
            y = b * 3 + row
            for x in range(16):
                c = mix(base, (base[0] + 8, base[1] + 7, base[2] + 5), 0.6) if row == 0 else base
                if row == 2:
                    c = mix(c, DARK, 0.18)
                c = tuple(v + t.r.randint(-3, 3) for v in c)
                t.set(x, y, c)
        for _ in range(2):  # grain
            gy, gx = b * 3 + t.r.randint(0, 2), t.r.randint(0, 10)
            for k in range(t.r.randint(3, 6)):
                t.set(gx + k, gy, mix(t.get(gx + k, gy), DARK, 0.08))
        for nx in (1, 8, 14):  # nail heads
            t.set(nx, b * 3 + 1, mix(IRON[1], RUST[2], 0.4))
    for x in range(16):
        t.set(x, 15, mix(tones[0], DARK, 0.3 if x % 3 else 0.45))  # end grain
    t.save()
print('textures written')
