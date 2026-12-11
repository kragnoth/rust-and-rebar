"""Builds the paint layers for paintable blocks. Run from the repo root, after make_textures.py:
    python3 dev/make_paint_layers.py

A paintable block's model draws its steel texture, then this layer over it, tinted with the block's paint colour
(see Paint.java). The layer is the same size as the texture it covers (a 128 px sheet stays a sheet, so TiledModel
spreads it over the world exactly like the steel under it). Where the steel has rusted, the paint has flaked away and
the layer is clear, so a painted wall still shows the rust coming through in the same patches. Where there's paint it
is a light grey that carries the steel's own shading (darker in the plate seams, bright on rivet heads), so the tint
comes out as an even coat with the seams and rivets still showing, never a flat colour.

Over the paint goes a second, untinted layer, the wear: red-oxide primer where the top coat chipped round the bare
patches, and rust run down over the paint below them. It's drawn the same way in every colour, so it costs one
texture per surface, not one per dye.

    <texture>.png  ->  <texture>_paint.png (tinted)  +  <texture>_wear.png (as is)
                   ->  <texture>_fresh.png (tinted: the paint roller's fresh, full coat, no wear)
"""
import numpy as np
from PIL import Image

TEX = 'src/main/resources/assets/rustandrebar/textures/block/'
# texture: (seed, how much of it keeps its paint, in %; None = wherever the steel isn't rusty)
LAYERS = {
    'rusted_plating': (7101, None),
    'riveted_rusted_plating': (7102, None),
    'corrugated_rusted_metal': (7103, 66),
    'corrugated_sheet': (7104, 66),
    'tread_plate': (7105, 80),
    'rusted_grate': (7106, 74),
    'rusted_catwalk': (7107, 74),
    'rusted_girder': (7108, None),     # girders, beams, purlins, bracing, pipes, valves, the base plate's steel
    'rusted_flange': (7109, None),
    'rusted_rivet': (7110, 80),
}
# tread plate: the tops of the raised lentils are worn back to bright steel by boots (no paint, no chipped rim)
WORN_TOPS = {'tread_plate'}


def smooth_mask(m, passes=2):
    """Majority vote over each pixel's 3x3 (wrapping, the sheet tiles): no lone specks of paint or rust."""
    for _ in range(passes):
        n = sum(np.roll(np.roll(m.astype(int), dy, 0), dx, 1) for dy in (-1, 0, 1) for dx in (-1, 0, 1))
        m = n >= 5
    return m


def fade(size, rng, cells):
    """Soft, tiling low-frequency variation (sun fade, thicker and thinner coats)."""
    g = rng.random((cells, cells))
    img = Image.fromarray((g * 255).astype(np.uint8)).resize((size, size), Image.BICUBIC)
    a = np.asarray(img).astype(float) / 255.0
    return (a - a.mean())


PRIMER = [(74, 36, 28), (92, 45, 34), (108, 54, 40)]   # red-oxide primer, where the top coat chipped off
STAIN = [(70, 40, 26), (88, 50, 30), (104, 62, 36)]    # rust run down over the paint


def ring(m):
    """The pixels next to m (8 ways, wrapping) that aren't in it."""
    near = np.zeros_like(m)
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            near |= np.roll(np.roll(m, dy, 0), dx, 1)
    return near & ~m


def paint_layer(name, seed, keep=None):
    rng = np.random.default_rng(seed)
    rgba = np.asarray(Image.open(TEX + name + '.png').convert('RGBA')).astype(float)
    src = rgba[..., :3]
    solid = rgba[..., 3] > 0                  # see-through textures (grates): paint only on the metal
    h, w, _ = src.shape
    rust = src[..., 0] - src[..., 2]          # rust is red-brown; bare steel is near grey (make_textures uses the same test)
    lum = src.mean(-1)
    # paint holds where the steel was sound; rust patches (and their ragged edges) have lifted it. Surfaces that are
    # rusty all over keep a set share of paint, on their least rusty parts.
    limit = 16 if keep is None else np.percentile(rust[solid], keep)
    paint = smooth_mask(rust < limit + fade(w, rng, 12) * 10) & solid
    hole = ~paint & solid
    if name in WORN_TOPS:
        tops = lum > np.percentile(lum[solid], 93)
        paint &= ~tops
    # shading: the steel's own light and dark, squeezed into a mid grey so the coat stays as dark and weathered as
    # the rest of the mod's paint (the red-oxide plating, the containers), not fresh from the tin
    lo, hi = np.percentile(lum, 3), np.percentile(lum, 97)
    t = np.clip((lum - lo) / max(1.0, hi - lo), 0, 1)
    grey = 0.50 + 0.30 * t + fade(w, rng, 6) * 0.08
    # sun fade: soft patches where the coat has bleached lighter
    bleach = np.clip(fade(w, rng, 7) * 1.3 + 0.12, 0, 0.35)
    grey += bleach * 0.30
    # the brush: faint strokes, in short horizontal runs
    grey += np.repeat(np.repeat(rng.normal(0, 0.012, (h // 2, w // 16)), 2, axis=0), 16, axis=1)

    # The wear layer (untinted, drawn over the paint): the top coat chipped back to red-oxide primer round every
    # bare patch, and rust run down over the paint below them, in rust's own brown.
    wear = np.zeros((h, w, 4), np.uint8)
    r1 = ring(hole) & paint            # paint pixels touching a bare patch
    r2 = ring(hole | r1) & paint       # and the next ones in: lifted, dirty paint
    chip = r1 & (rng.random((h, w)) < 0.7)
    for y, x in zip(*np.nonzero(chip)):
        wear[y, x] = (*PRIMER[min(2, int(t[y, x] * 3))], 255)
    grey = np.where(r1 & ~chip, grey * 0.72, grey)
    grey = np.where(r2, grey * 0.84, grey)
    for _ in range(w):
        x = rng.integers(0, w)
        ys = np.nonzero(hole[:, x])[0]
        if len(ys) == 0:
            continue
        y0 = ys[rng.integers(0, len(ys))]
        length = int(rng.integers(3, 16))
        for k in range(1, length):
            y = (y0 + k) % h
            if not paint[y, x]:
                break
            # strongest by the patch, thinning out (dithered) toward the end of the run
            if rng.random() > (1 - k / length) ** 0.6:
                continue
            tone = 0 if k < length / 3 else 1 if k < 2 * length / 3 else 2
            wear[y, x] = (*STAIN[tone], 255)
    grey = np.clip(grey, 0.30, 0.95)
    v = (grey * 255).astype(np.uint8)
    out = np.zeros((h, w, 4), np.uint8)
    out[..., 0] = out[..., 1] = out[..., 2] = v
    out[..., 3] = np.where(paint, 255, 0)
    Image.fromarray(out, 'RGBA').save(TEX + name + '_paint.png')
    Image.fromarray(wear, 'RGBA').save(TEX + name + '_wear.png')

    # A fresh coat (the paint roller): every bit of metal covered, nothing rusting through. Still the steel's own
    # light and dark under it (seams, rivets, ribs), a touch lighter and more even than old paint, with a faint
    # roller sheen in broad bands.
    sheen = np.kron(rng.normal(0, 0.015, (-(-h // 4), -(-w // 32))), np.ones((4, 32)))[:h, :w]
    fresh = np.clip(0.60 + 0.30 * t + fade(w, rng, 4) * 0.04 + sheen, 0.35, 0.95)
    fv = (fresh * 255).astype(np.uint8)
    out = np.zeros((h, w, 4), np.uint8)
    out[..., 0] = out[..., 1] = out[..., 2] = fv
    out[..., 3] = np.where(solid, 255, 0)
    Image.fromarray(out, 'RGBA').save(TEX + name + '_fresh.png')
    print(f'{name}: paint over {paint.mean() * 100:.0f}% of the sheet, wear on {(wear[..., 3] > 0).mean() * 100:.0f}%')


for n, (s, keep) in LAYERS.items():
    paint_layer(n, s, keep)


# ---------------------------------------------------------------- the paintbrush icon (two layers)
ITEM = 'src/main/resources/assets/rustandrebar/textures/item/'
WOOD = [(70, 46, 28), (104, 70, 42), (138, 98, 60)]
IRON = [(70, 70, 74), (112, 112, 116), (170, 170, 172)]
BRISTLE = [(150, 150, 150), (200, 200, 200), (245, 245, 245)]   # grey: the item colour tints it
handle = np.zeros((16, 16, 4), np.uint8)
bristles = np.zeros((16, 16, 4), np.uint8)


def put(img, x, y, c):
    if 0 <= x < 16 and 0 <= y < 16:
        img[y, x] = (*c, 255)


# the long handle, bottom-left up to the ferrule: two pixels wide, lit along its top edge
for x in range(0, 10):
    put(handle, x, 15 - x, WOOD[2] if x % 4 else WOOD[1])
    put(handle, x + 1, 15 - x, WOOD[1])
    put(handle, x, 16 - x, WOOD[0])
# the ferrule: a crimped iron band three pixels across the handle's end
for x, y in ((9, 6), (10, 5), (11, 4), (10, 6), (11, 5), (12, 4), (9, 7), (10, 7), (11, 6), (12, 5)):
    c = 2 if x + y == 15 else 1 if x + y == 16 else 0
    put(handle, x, y, IRON[c])
put(handle, 10, 6, IRON[1])
# the bristles: a fat tip splaying out from the ferrule, lit on the top-left side
for y in range(0, 5):
    for x in range(11, 16):
        d = x + y
        if 13 <= d <= 18 and not (x == 11 and y > 2) and not (y == 4 and x > 13):
            c = 2 if x - y <= 9 else 1 if x - y <= 12 else 0
            put(bristles, x, y, BRISTLE[c])
Image.fromarray(handle, 'RGBA').save(ITEM + 'paintbrush.png')
Image.fromarray(bristles, 'RGBA').save(ITEM + 'paintbrush_bristles.png')
print('paintbrush.png, paintbrush_bristles.png')


# ---------------------------------------------------------------- the paint roller icon (two layers)
SLEEVE = [(150, 150, 150), (200, 200, 200), (240, 240, 240)]   # grey: the item colour tints it
frame = np.zeros((16, 16, 4), np.uint8)
sleeve = np.zeros((16, 16, 4), np.uint8)
# the sleeve: a fat cylinder across the top right, lit along its top
for x in range(6, 16):
    for y in range(1, 6):
        c = 2 if y == 1 else 0 if y == 5 else 1
        if (x == 6 or x == 15) and y in (1, 5):
            continue
        put(sleeve, x, y, SLEEVE[c])
# the frame: a bent wire from the sleeve's end down to the handle
for (x, y, c) in ((5, 3, 1), (4, 3, 2), (4, 4, 1), (4, 5, 1), (4, 6, 1), (5, 7, 1), (6, 7, 2), (7, 7, 1), (7, 8, 0)):
    put(frame, x, y, IRON[c])
# the handle: wood, going down to the bottom left
for x in range(0, 7):
    put(frame, 7 - x, 9 + x, WOOD[2] if x % 3 else WOOD[1])
    put(frame, 6 - x, 9 + x, WOOD[1])
    put(frame, 7 - x, 10 + x, WOOD[0])
Image.fromarray(frame, 'RGBA').save(ITEM + 'paint_roller.png')
Image.fromarray(sleeve, 'RGBA').save(ITEM + 'paint_roller_sleeve.png')
print('paint_roller.png, paint_roller_sleeve.png')
