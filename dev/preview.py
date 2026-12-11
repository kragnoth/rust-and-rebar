"""Renders rough isometric cubes of the full-block textures to preview.png (for a quick look, not exact)."""
import sys
from PIL import Image
T = 'src/main/resources/assets/rustandrebar/textures/block/'
S = 8
W = 16 * S


def face(img, kind, shade):
    if img.width > 16:  # a big sheet: show its first block
        img = img.crop((0, 0, 16, 16))
    img = img.convert('RGBA').resize((W, W), Image.NEAREST)
    if shade != 1.0:
        px = img.load()
        for x in range(W):
            for y in range(W):
                r, g, b, a = px[x, y]
                px[x, y] = (int(r * shade), int(g * shade), int(b * shade), a)
    if kind == 'top':
        return img.transform((2 * W, W), Image.AFFINE, (0.5, 1.0, -W / 2, -0.5, 1.0, W / 2), Image.NEAREST)
    if kind == 'left':
        return img.transform((W, int(1.5 * W)), Image.AFFINE, (1.0, 0, 0, -0.5, 1.0, 0), Image.NEAREST)
    return img.transform((W, int(1.5 * W)), Image.AFFINE, (1.0, 0, 0, 0.5, 1.0, -W / 2), Image.NEAREST)


def cube(top, side):
    c = Image.new('RGBA', (2 * W, 2 * W), (0, 0, 0, 0))
    c.alpha_composite(face(Image.open(T + side + '.png'), 'left', 0.75), (0, W // 2))
    c.alpha_composite(face(Image.open(T + side + '.png'), 'right', 0.9), (W, W // 2))
    c.alpha_composite(face(Image.open(T + top + '.png'), 'top', 1.0), (0, 0))
    return c


blocks = [('rusted_plating', 'rusted_plating'), ('riveted_rusted_plating', 'riveted_rusted_plating'),
          ('corrugated_rusted_metal', 'corrugated_rusted_metal'), ('rebar_concrete', 'rebar_concrete'),
          ('rusted_grate', 'rusted_grate'), ('rebar_cage', 'rebar_cage'), ('rusted_truss', 'rusted_truss'),
          ('rebar_bundle_top', 'rebar_bundle_side')]
sheet = Image.new('RGBA', (4 * (2 * W + 20), 2 * (2 * W + 20)), (140, 160, 180, 255))
for i, (t, s) in enumerate(blocks):
    sheet.alpha_composite(cube(t, s), ((i % 4) * (2 * W + 20) + 10, (i // 4) * (2 * W + 20) + 10))
sheet.resize((sheet.width // 2, sheet.height // 2), Image.NEAREST).save(sys.argv[1] if len(sys.argv) > 1 else 'preview.png')
