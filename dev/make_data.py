"""Writes every blockstate, model, loot table, recipe, tag and the lang file for Rust & Rebar.
Run from the repo root:  python3 dev/make_data.py
Stairs/slab/wall/bars blockstates follow vanilla's own layouts (oak_stairs, cobblestone_wall, iron_bars).

Big textures: plating, corrugated metal, grates and concrete use 128 px sheets (see make_textures.py); the mod's
TiledModel maps them onto faces by world position, so the models here just reference them like any texture.
(The variant helpers still handle name, name_1.. textures if a texture ever gets separate looks again.)"""
import copy
import json
import math
import os

NS = 'rustandrebar'
R = 'src/main/resources/'
A = R + f'assets/{NS}/'
D = R + f'data/{NS}/'
# vanilla layouts to copy: the unpacked Minecraft client jar (set MC_ASSETS to its assets/minecraft)
MC = os.environ.get('MC_ASSETS', '/home/claude/src_mc/minecraft_decompiled/assets/minecraft').rstrip('/') + '/blockstates/'
VARIANTS = 4


def default_uv(d, a, b):
    """The game's own UV for a face without one (BlockElement.uvsByFace)."""
    return {'down': [a[0], 16 - b[2], b[0], 16 - a[2]], 'up': [a[0], a[2], b[0], b[2]],
            'north': [16 - b[0], 16 - b[1], 16 - a[0], 16 - a[1]], 'south': [a[0], 16 - b[1], b[0], 16 - a[1]],
            'west': [a[2], 16 - b[1], b[2], 16 - a[1]], 'east': [16 - b[2], 16 - b[1], 16 - a[2], 16 - a[1]]}[d]


def on_sprite(uv):
    """UVs moved by whole blocks to lie on the texture, and cut off at its edge if they are longer than it."""
    out = list(uv)
    for i in (0, 1):
        shift = 16 * math.floor((uv[i] + uv[i + 2]) / 32)
        out[i], out[i + 2] = (round(min(16, max(0, uv[j] - shift)), 4) for j in (i, i + 2))
    return out


def fit_uvs(model):
    """A face whose UVs leave its texture, as they do by default on parts reaching out of their block (beam ends, proud
    rivets), draws whatever lies next to it in the atlas. For the big sheets it's all the same: TiledModel works theirs
    out from the world."""
    model = copy.deepcopy(model)
    for e in model.get('elements', []):
        for d, f in e['faces'].items():
            uv = f.get('uv') or default_uv(d, e['from'], e['to'])
            if min(uv) < 0 or max(uv) > 16:
                f['uv'] = on_sprite(uv)
    return model


def w(path, obj):
    if '/models/' in path:
        obj = fit_uvs(obj)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w') as f:
        f.write(json.dumps(obj, indent=2) + '\n')


def tex(name):
    return f'{NS}:block/{name}'


def vname(base, v):
    return base if v == 0 else f'{base}_{v}'


def has_variants(texture):
    return os.path.exists(A + f'textures/block/{texture}_1.png')


def is_sheet(texture):
    from PIL import Image
    return Image.open(A + f'textures/block/{texture}.png').width > 16


def model(name, obj):
    w(A + f'models/block/{name}.json', obj)


def ref(name):
    return f'{NS}:block/{name}'


def item_model(name, parent=None, layer=None):
    if layer:
        w(A + f'models/item/{name}.json', {'parent': 'minecraft:item/generated', 'textures': {'layer0': layer}})
    else:
        w(A + f'models/item/{name}.json', {'parent': parent or ref(name)})


def loot(name, slab=False):
    entry = {'type': 'minecraft:item', 'name': f'{NS}:{name}'}
    if slab:
        entry['functions'] = [{'function': 'minecraft:set_count', 'count': 2.0, 'add': False,
                               'conditions': [{'condition': 'minecraft:block_state_property', 'block': f'{NS}:{name}',
                                               'properties': {'type': 'double'}}]},
                              {'function': 'minecraft:explosion_decay'}]
    w(D + f'loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [entry],
        'conditions': [] if slab else [{'condition': 'minecraft:survives_explosion'}]}], 'random_sequence': f'{NS}:blocks/{name}'})


def create_loot(name, drop):
    """A loot table for a block that exists only with Create (so it loads cleanly without Create)."""
    w(D + f'loot_table/blocks/{name}.json', {'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': 'create'}],
        'type': 'minecraft:block', 'pools': [{'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': drop}],
        'conditions': [{'condition': 'minecraft:survives_explosion'}]}], 'random_sequence': f'{NS}:blocks/{name}'})


def variants_of(entry, model_base, n):
    """One blockstate entry (model + rotations) as a list over the model's n looks."""
    out = []
    for v in range(n):
        e = dict(entry)
        e['model'] = ref(vname(model_base, v))
        out.append(e)
    return out if n > 1 else out[0]


def vary_state(state, old_prefix, new_base, n):
    """A vanilla blockstate retargeted to our models, every model turned into a list over n looks."""
    def fix(entry):
        m = entry['model']
        assert m.startswith(old_prefix), m
        return variants_of(entry, new_base + m[len(old_prefix):], n)
    if 'variants' in state:
        return {'variants': {k: fix(v) for k, v in state['variants'].items()}}
    return {'multipart': [dict(p, apply=fix(p['apply'])) for p in state['multipart']]}


ALL, STAIRS, SLABS, WALLS = [], [], [], []
lang = {'itemGroup.rustandrebar': 'Rust & Rebar', f'item.{NS}.rusted_rebar': 'Rusted Rebar'}


def name_of(block):
    return ' '.join(p.capitalize() for p in block.split('_'))


def register(name, slab=False):
    ALL.append(name)
    loot(name, slab)
    lang.setdefault(f'block.{NS}.{name}', name_of(name))


# ------------------------------------------------------------------ see-through blocks, drawn from both sides
OPP = {'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east', 'up': 'down', 'down': 'up'}


def auto_uv(d, fr, to):
    """The UVs vanilla gives a face when the model doesn't say."""
    x1, y1, z1 = fr
    x2, y2, z2 = to
    return {'north': [16 - x2, 16 - y2, 16 - x1, 16 - y1], 'south': [x1, 16 - y2, x2, 16 - y1],
            'west': [z1, 16 - y2, z2, 16 - y1], 'east': [16 - z2, 16 - y2, 16 - z1, 16 - y1],
            'up': [x1, z1, x2, z2], 'down': [x1, 16 - z2, x2, 16 - z1]}[d]


def two_sided_box(fr, to, t='#t', side_uv=None):
    """
    A box whose faces are drawn from inside as well: each face gets a twin on the same plane facing the other
    way, with its UVs mirrored so the same pixel lands on the same spot. Looking through a grate you then see
    the far side's bars instead of nothing. Faces on the block's edge keep their cullface (both twins).
    """
    out_faces = {}
    planes = []
    for d in ('north', 'south', 'east', 'west', 'up', 'down'):
        uv = auto_uv(d, fr, to)
        if side_uv and d not in ('up', 'down'):
            uv = list(side_uv)
        cull = None
        axis, at = {'north': (2, fr[2]), 'south': (2, to[2]), 'west': (0, fr[0]), 'east': (0, to[0]),
                    'down': (1, fr[1]), 'up': (1, to[1])}[d]
        if at in (0, 16) and (at == 0) == (d in ('north', 'west', 'down')):
            cull = d
        face = {'texture': t, 'uv': uv}
        if cull:
            face['cullface'] = cull
        out_faces[d] = face
        # the twin: a flat element on this face's plane, facing inward, UVs mirrored
        a, b = list(fr), list(to)
        a[axis] = b[axis] = at
        if d in ('up', 'down'):
            muv = [uv[0], uv[3], uv[2], uv[1]]
        else:
            muv = [uv[2], uv[1], uv[0], uv[3]]
        twin = {'texture': t, 'uv': muv}
        if cull:
            twin['cullface'] = cull
        planes.append({'from': a, 'to': b, 'shade': True, 'faces': {OPP[d]: twin}})
    return [{'from': list(fr), 'to': list(to), 'faces': out_faces}] + planes


def two_sided(name, texture, boxes, side_uv=None, display=None):
    elements = []
    for fr, to in boxes:
        elements += two_sided_box(fr, to, side_uv=side_uv)
    m = {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout',
         'textures': {'particle': texture, 't': texture}, 'elements': elements}
    if display:
        m['display'] = display
    model(name, m)


# vanilla stairs' item poses (block/stairs.json), so two-sided stairs hold and show the same way
STAIRS_DISPLAY = {'gui': {'rotation': [30, 135, 0], 'translation': [0, 0, 0], 'scale': [0.625, 0.625, 0.625]},
                  'head': {'rotation': [0, -90, 0], 'translation': [0, 0, 0], 'scale': [1, 1, 1]},
                  'thirdperson_lefthand': {'rotation': [75, -135, 0], 'translation': [0, 2.5, 0], 'scale': [0.375, 0.375, 0.375]}}


SLAB_BOXES = {'': [([0, 0, 0], [16, 8, 16])], '_top': [([0, 8, 0], [16, 16, 16])]}
# vanilla's stair shapes (facing east, as oak_stairs' models are built)
STAIR_BOXES = {'': [([0, 0, 0], [16, 8, 16]), ([8, 8, 0], [16, 16, 16])],
               '_inner': [([0, 0, 0], [16, 8, 16]), ([8, 8, 0], [16, 16, 16]), ([0, 8, 8], [8, 16, 16])],
               '_outer': [([0, 0, 0], [16, 8, 16]), ([8, 8, 8], [16, 16, 16])]}


def full(name, texture=None, cutout=False, turn=True):
    texture = texture or name
    n = VARIANTS if has_variants(texture) else 1
    turn = turn and not is_sheet(texture)
    for v in range(n):
        if cutout:
            two_sided(vname(name, v), tex(vname(texture, v)), [([0, 0, 0], [16, 16, 16])])
            continue
        model(vname(name, v), {'parent': 'minecraft:block/cube_all', 'textures': {'all': tex(vname(texture, v))}})
    entries = []
    for v in range(n):
        for y in ((0, 90, 180, 270) if turn else (0,)):
            e = {'model': ref(vname(name, v))}
            if y:
                e['y'] = y
            entries.append(e)
    w(A + f'blockstates/{name}.json', {'variants': {'': entries if len(entries) > 1 else entries[0]}})
    item_model(name)
    register(name)


def textures_for(texture, v):
    t = tex(vname(texture, v))
    return {'bottom': t, 'top': t, 'side': t}


def stairs(base, texture=None, cutout=False):
    texture = texture or base
    n = VARIANTS if has_variants(texture) else 1
    name = f'{base}_stairs'
    for v in range(n):
        for suffix, parent in [('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')]:
            if cutout:
                two_sided(vname(name + suffix, v), tex(vname(texture, v)), STAIR_BOXES[suffix], display=STAIRS_DISPLAY)
                continue
            model(vname(name + suffix, v), {'parent': f'minecraft:block/{parent}', 'textures': textures_for(texture, v)})
    # vanilla's oak_stairs layout; our variant models are named name[_inner|_outer][_v]
    state = json.load(open(MC + 'oak_stairs.json'))
    out = {'variants': {}}
    for key, entry in state['variants'].items():
        m = entry['model'].replace('minecraft:block/oak_stairs', '')
        out['variants'][key] = variants_of(entry, name + m, n)
    w(A + f'blockstates/{name}.json', out)
    item_model(name)
    register(name)
    STAIRS.append(name)


def slab(base, texture=None, cutout=False):
    texture = texture or base
    n = VARIANTS if has_variants(texture) else 1
    name = f'{base}_slab'
    for v in range(n):
        for suffix, parent in [('', 'slab'), ('_top', 'slab_top')]:
            if cutout:
                two_sided(vname(name + suffix, v), tex(vname(texture, v)), SLAB_BOXES[suffix])
                continue
            model(vname(name + suffix, v), {'parent': f'minecraft:block/{parent}', 'textures': textures_for(texture, v)})
    w(A + f'blockstates/{name}.json', {'variants': {
        'type=bottom': variants_of({}, name, n),
        'type=top': variants_of({}, name + '_top', n),
        'type=double': variants_of({}, base, n)}})
    item_model(name)
    register(name, slab=True)
    SLABS.append(name)


def wall(base, texture=None):
    texture = texture or base
    n = VARIANTS if has_variants(texture) else 1
    name = f'{base}_wall'
    for v in range(n):
        for suffix, parent in [('_post', 'template_wall_post'), ('_side', 'template_wall_side'), ('_side_tall', 'template_wall_side_tall')]:
            model(vname(name + suffix, v), {'parent': f'minecraft:block/{parent}', 'textures': {'wall': tex(vname(texture, v))}})
    model(name + '_inventory', {'parent': 'minecraft:block/wall_inventory', 'textures': {'wall': tex(texture)}})
    state = json.load(open(MC + 'cobblestone_wall.json'))
    w(A + f'blockstates/{name}.json', vary_state(state, 'minecraft:block/cobblestone_wall', name, n))
    item_model(name, parent=ref(name + '_inventory'))
    register(name)
    WALLS.append(name)


def bars(name):
    for part in ['post_ends', 'post', 'cap', 'cap_alt', 'side', 'side_alt']:
        model(f'{name}_{part}', {'parent': f'minecraft:block/iron_bars_{part}', 'render_type': 'minecraft:cutout_mipped',
                                 'textures': {'particle': tex(name), 'bars': tex(name), 'edge': tex(name)}})
    state = json.load(open(MC + 'iron_bars.json'))
    w(A + f'blockstates/{name}.json', vary_state(state, 'minecraft:block/iron_bars', name, 1))
    item_model(name, layer=tex(name))
    register(name)


def thin_floor(name):
    two_sided(name, tex(name), [([0, 0, 0], [16, 2, 16])], side_uv=[0, 0, 16, 2])
    w(A + f'blockstates/{name}.json', {'variants': {'': [{'model': ref(name), 'y': y} if y else {'model': ref(name)} for y in (0, 180)]}})
    item_model(name)
    register(name)


def pillar(name, side, end, model_obj=None):
    if model_obj is None:
        model(name, {'parent': 'minecraft:block/cube_column', 'textures': {'side': tex(side), 'end': tex(end)}})
        model(name + '_horizontal', {'parent': 'minecraft:block/cube_column_horizontal', 'textures': {'side': tex(side), 'end': tex(end)}})
        h = ref(name + '_horizontal')
    else:
        model(name, model_obj)
        h = ref(name)
    w(A + f'blockstates/{name}.json', {'variants': {
        'axis=y': {'model': ref(name)},
        'axis=z': {'model': h, 'x': 90},
        'axis=x': {'model': h, 'x': 90, 'y': 90}}})
    item_model(name)
    register(name)


# rotations that turn a model built facing north to face each way (as vanilla's observer does)
FACE_ROT = {'north': {}, 'east': {'y': 90}, 'south': {'y': 180}, 'west': {'y': 270}, 'up': {'x': 270}, 'down': {'x': 90}}
# and a model built facing up (a floor plate) to face each way
UP_ROT = {'up': {}, 'down': {'x': 180}, 'north': {'x': 90}, 'south': {'x': 90, 'y': 180}, 'east': {'x': 90, 'y': 90}, 'west': {'x': 90, 'y': 270}}


def sheet(name, texture):
    """
    A corrugated sheet lying on a face: a wavy plate half a pixel thick, two ridges per block, built from
    one-pixel strips at stepped heights (a blocky sine wave, 2 px from trough to crest). Ridges run along z
    as modelled, so they stand upright when the sheet is turned onto a wall. Faces between strips of the
    same height are left out; the step walls between strips close the wave up.
    """
    n = 1
    profile = [0.5, 0.5, 1.0, 1.5, 2.0, 2.0, 1.5, 1.0]  # top of the plate per pixel column, repeating every 8
    t = tex(texture)
    elements = []
    for x in range(16):
        top = profile[x % 8]
        left, right = profile[(x - 1) % 8], profile[(x + 1) % 8]
        bottom = top - 0.5
        faces = {'up': {'texture': '#t'}, 'down': {'texture': '#t'},
                 'north': {'texture': '#t', 'cullface': 'north'}, 'south': {'texture': '#t', 'cullface': 'south'}}
        if left != top or x == 0:
            faces['west'] = {'texture': '#t'}
        if right != top or x == 15:
            faces['east'] = {'texture': '#t'}
        elements.append({'from': [x, bottom, 0], 'to': [x + 1, top, 16], 'faces': faces})
    model(name, {'parent': 'minecraft:block/block', 'textures': {'particle': t, 't': t}, 'elements': elements})
    w(A + f'blockstates/{name}.json', {'variants': {f'facing={f}': variants_of(rot, name, n) for f, rot in UP_ROT.items()}})
    item_model(name)
    register(name)


def railing(name, texture):
    """Posts and two rails along the north edge, turned to the other edges by the blockstate."""
    t = '#t'

    def box(fr, to):
        faces = {}
        for d in ('north', 'south', 'east', 'west', 'up', 'down'):
            if d in ('north', 'south'):
                uv = [fr[0], 16 - to[1], to[0], 16 - fr[1]]
            elif d in ('east', 'west'):
                uv = [fr[2], 16 - to[1], to[2], 16 - fr[1]]
            else:
                uv = [fr[0], fr[2], to[0], to[2]]
            faces[d] = {'texture': t, 'uv': uv}
        return {'from': fr, 'to': to, 'faces': faces}
    n = VARIANTS if has_variants(texture) else 1
    for v in range(n):
        model(vname(name, v), {'parent': 'minecraft:block/block', 'textures': {'particle': tex(vname(texture, v)), 't': tex(vname(texture, v))},
            'elements': [box([0, 0, 0], [2, 16, 2]), box([14, 0, 0], [16, 16, 2]),
                         box([2, 13, 0], [14, 15, 2]), box([2, 7, 0.5], [14, 8.5, 1.5]),
                         box([5, 0, 0.5], [6, 13, 1.5]), box([10, 0, 0.5], [11, 13, 1.5])]})
    w(A + f'blockstates/{name}.json', {'variants': {f'facing={f}': variants_of(FACE_ROT[f], name, n)
                                                     for f in ('north', 'east', 'south', 'west')}})
    item_model(name)
    register(name)


def guardrail(name, texture, mid_post=True):
    """
    The deck railing off the water towers, as a block: hair-thin posts every half block (a post is shared with the
    next block along, so each edge holds 0.5 px of it), two 1 px rails set into the posts. Same turning as railing().
    The towers' own railing is half a block tall; this one is a full block so it stops a player, with the rails
    moved up to match (top rail flush with the posts, middle rail halfway) and the same pixel sizes everywhere.
    """
    t = '#t'

    def box(fr, to):
        faces = {}
        for d in ('north', 'south', 'east', 'west', 'up', 'down'):
            if d in ('north', 'south'):
                uv = [fr[0], 16 - to[1], to[0], 16 - fr[1]]
            elif d in ('east', 'west'):
                uv = [fr[2], 16 - to[1], to[2], 16 - fr[1]]
            else:
                uv = [fr[0], fr[2], to[0], to[2]]
            faces[d] = {'texture': t, 'uv': uv}
        return {'from': fr, 'to': to, 'faces': faces}
    n = VARIANTS if has_variants(texture) else 1
    for v in range(n):
        model(vname(name, v), {'parent': 'minecraft:block/block', 'textures': {'particle': tex(vname(texture, v)), 't': tex(vname(texture, v))},
            'elements': [box([0, 0, 0], [0.5, 16, 1])] + ([box([7.5, 0, 0], [8.5, 16, 1])] if mid_post else []) +
                        [box([15.5, 0, 0], [16, 16, 1]), box([0, 15, 0.25], [16, 16, 0.75]), box([0, 7.5, 0.25], [16, 8.5, 0.75])]})
    w(A + f'blockstates/{name}.json', {'variants': {f'facing={f}': variants_of(FACE_ROT[f], name, n)
                                                     for f in ('north', 'east', 'south', 'west')}})
    item_model(name)
    register(name)


def rebar_concrete(name):
    """
    Concrete with rebar showing through on a random few faces. Each face is its own multipart piece: either
    plain, or broken in (a hole 3 pixels deep with rusty rods across it). Multipart pieces all draw from the
    same random number, so every piece gets an 8-entry list and SLOTS decides, per entry, which faces are broken:
    a block shows 0 to 3 broken faces, a different set from block to block.
    """
    slots = [set(), {'north'}, {'east', 'up'}, {'south'}, {'west', 'down'}, {'north', 'south', 'east'}, set(), {'up', 'west'}]
    conc = lambda v: tex('rebar_concrete')  # one big sheet now
    broken, rod = tex('rebar_concrete_broken'), tex('rebar_rod')

    def plane(fr, to, face, texture, uv, cull=None):
        f = {'texture': texture, 'uv': uv}
        if cull:
            f['cullface'] = cull
        return {'from': fr, 'to': to, 'faces': {face: f}}

    for v in range(2):  # two broken looks: rods crossed, or two parallel
        c = '#c'
        model(f'{name}_face_{v}', {'parent': 'minecraft:block/block', 'textures': {'particle': conc(v), 'c': conc(v)},
                                   'elements': [plane([0, 0, 0], [16, 16, 0], 'north', c, [0, 0, 16, 16], 'north')]})
        # broken: frame around a hole (x 3-13, y 4-12), 3 deep, rods across
        rods = [{'from': [3, 7.5, 1], 'to': [13, 9, 2.5], 'faces': {
                    'north': {'texture': '#r', 'uv': [0, 0, 10, 1.5]}, 'up': {'texture': '#r', 'uv': [0, 1, 10, 2.5]},
                    'down': {'texture': '#r', 'uv': [0, 2, 10, 3.5]}}}]
        if v % 2 == 0:
            rods.append({'from': [7.5, 4, 1.4], 'to': [9, 12, 2.9], 'faces': {
                'north': {'texture': '#r', 'uv': [0, 0, 1.5, 8], 'rotation': 90}, 'east': {'texture': '#r', 'uv': [0, 0, 1.5, 8]},
                'west': {'texture': '#r', 'uv': [0, 4, 1.5, 12]}}})
        else:
            rods.append({'from': [3, 5, 1.6], 'to': [13, 6.5, 2.8], 'faces': {
                'north': {'texture': '#r', 'uv': [2, 4, 12, 5.5]}, 'up': {'texture': '#r', 'uv': [2, 5, 12, 6.5]}}})
        model(f'{name}_face_broken_{v}', {'parent': 'minecraft:block/block',
            'textures': {'particle': conc(v), 'c': conc(v), 'b': broken, 'r': rod},
            'elements': [
                plane([0, 0, 0], [16, 4, 0], 'north', c, [0, 12, 16, 16], 'north'),
                plane([0, 12, 0], [16, 16, 0], 'north', c, [0, 0, 16, 4], 'north'),
                plane([0, 4, 0], [3, 12, 0], 'north', c, [13, 4, 16, 12], 'north'),
                plane([13, 4, 0], [16, 12, 0], 'north', c, [0, 4, 3, 12], 'north'),
                plane([3, 12, 0], [13, 12, 3], 'down', '#b', [3, 0, 13, 3]),
                plane([3, 4, 0], [13, 4, 3], 'up', '#b', [3, 13, 13, 16]),
                plane([3, 4, 0], [3, 12, 3], 'east', '#b', [0, 4, 3, 12]),
                plane([13, 4, 0], [13, 12, 3], 'west', '#b', [13, 4, 16, 12]),
                plane([3, 4, 3], [13, 12, 3], 'north', '#b', [3, 4, 13, 12]),
            ] + rods})
    parts = []
    for face, rot in FACE_ROT.items():
        entries = []
        for k, broken_faces in enumerate(slots):
            m = f'{name}_face_broken_{k % 2}' if face in broken_faces else f'{name}_face_0'
            entries.append(dict(rot, model=ref(m)))
        parts.append({'apply': entries})
    w(A + f'blockstates/{name}.json', {'multipart': parts})
    model(name, {'parent': 'minecraft:block/cube_all', 'textures': {'all': conc(0)}})  # item and double-slab look
    item_model(name)
    register(name)



# ------------------------------------------------------------------ broken concrete for stairs, slabs and walls
# Every face is written straight in block space (no rotating a north-facing model), so any face of any shape
# can break open. A face is described by its direction d and plane position p; a and b are the two axes across
# the face and t is depth into the block (negative t sticks out of it).
FACE_DEF = {  # normal axis, outward sign, across axis, second axis
    'north': (2, -1, 0, 1), 'south': (2, 1, 0, 1), 'west': (0, -1, 2, 1), 'east': (0, 1, 2, 1),
    'up': (1, 1, 0, 2), 'down': (1, -1, 0, 2)}
DIR_OF = {(0, 1): 'east', (0, -1): 'west', (1, 1): 'up', (1, -1): 'down', (2, 1): 'south', (2, -1): 'north'}
FACE_UV_AXES = {'north': (0, 1), 'south': (0, 1), 'east': (2, 1), 'west': (2, 1), 'up': (0, 2), 'down': (0, 2)}
ROD = 1.5  # rod thickness


def _box(d, p, a1, a2, b1, b2, t1, t2):
    n, s, ia, ib = FACE_DEF[d]
    lo, hi = [0, 0, 0], [0, 0, 0]
    lo[ia], hi[ia] = min(a1, a2), max(a1, a2)
    lo[ib], hi[ib] = min(b1, b2), max(b1, b2)
    w1, w2 = p - s * t1, p - s * t2
    lo[n], hi[n] = min(w1, w2), max(w1, w2)
    return lo, hi


def _rod_face(face, along, length):
    """Rod texture laid along the rod: turned when the rod runs up the face's texture."""
    f = {'texture': '#r', 'uv': [0, 0, min(16, length), ROD]}
    if FACE_UV_AXES[face][1] == along:
        f['rotation'] = 90
    return f


def cface(d, p, a_rng, b_rng, cull=False, hole=None, depth=2.5, rods=(), stubs=()):
    """
    One concrete face. hole = (a1, a2, b1, b2) breaks it open that deep, lined with broken concrete;
    rods = ('a' or 'b', position on the other axis, depth) run across the hole; stubs = (a, b, height) are
    rebar ends sticking out of the face (from the hole floor if there is one).
    """
    n, s, ia, ib = FACE_DEF[d]
    a1, a2 = a_rng
    b1, b2 = b_rng
    out = []

    def plane(lo_a, hi_a, lo_b, hi_b, t, face, texture):
        if hi_a - lo_a <= 0 or hi_b - lo_b <= 0:
            return
        fr, to = _box(d, p, lo_a, hi_a, lo_b, hi_b, t, t)
        f = {'texture': texture}
        if cull:
            f['cullface'] = d
        out.append({'from': fr, 'to': to, 'faces': {face: f}})

    def wall(fixed_axis, at, lo, hi, face):
        """A hole side: flat across depth 0..depth at a (or b) = at."""
        if fixed_axis == 'a':
            fr, to = _box(d, p, at, at, lo, hi, 0, depth)
        else:
            fr, to = _box(d, p, lo, hi, at, at, 0, depth)
        f = {'texture': '#b'}
        if cull:
            f['cullface'] = d
        out.append({'from': fr, 'to': to, 'faces': {face: f}})

    if hole is None:
        plane(a1, a2, b1, b2, 0, d, '#c')
    else:
        h1, h2, k1, k2 = hole
        plane(a1, a2, b1, k1, 0, d, '#c')
        plane(a1, a2, k2, b2, 0, d, '#c')
        plane(a1, h1, k1, k2, 0, d, '#c')
        plane(h2, a2, k1, k2, 0, d, '#c')
        wall('a', h1, k1, k2, DIR_OF[(ia, 1)])
        wall('a', h2, k1, k2, DIR_OF[(ia, -1)])
        wall('b', k1, h1, h2, DIR_OF[(ib, 1)])
        wall('b', k2, h1, h2, DIR_OF[(ib, -1)])
        plane(h1, h2, k1, k2, depth, d, '#b')
        for axis, c, tc in rods:
            if axis == 'a':
                fr, to = _box(d, p, h1, h2, c - ROD / 2, c + ROD / 2, tc - ROD / 2, tc + ROD / 2)
                length, along, sides = h2 - h1, ia, (DIR_OF[(ib, 1)], DIR_OF[(ib, -1)])
            else:
                fr, to = _box(d, p, c - ROD / 2, c + ROD / 2, k1, k2, tc - ROD / 2, tc + ROD / 2)
                length, along, sides = k2 - k1, ib, (DIR_OF[(ia, 1)], DIR_OF[(ia, -1)])
            faces = {face: _rod_face(face, along, length) for face in (d,) + sides}
            out.append({'from': fr, 'to': to, 'faces': faces})
    for sa, sb, height in stubs:
        base = depth if hole else 0
        fr, to = _box(d, p, sa - ROD / 2, sa + ROD / 2, sb - ROD / 2, sb + ROD / 2, base, -height)
        faces = {DIR_OF[(ia, 1)]: _rod_face(DIR_OF[(ia, 1)], n, height + base),
                 DIR_OF[(ia, -1)]: _rod_face(DIR_OF[(ia, -1)], n, height + base),
                 DIR_OF[(ib, 1)]: _rod_face(DIR_OF[(ib, 1)], n, height + base),
                 DIR_OF[(ib, -1)]: _rod_face(DIR_OF[(ib, -1)], n, height + base),
                 d: {'texture': '#b', 'uv': [6, 6, 7.5, 7.5]}}
        out.append({'from': fr, 'to': to, 'faces': faces})
    return out


def concrete_model(name, elements, display=None):
    m = {'parent': 'minecraft:block/block',
         'textures': {'particle': tex('rebar_concrete'), 'c': tex('rebar_concrete'),
                      'b': tex('rebar_concrete_broken'), 'r': tex('rebar_rod')},
         'elements': elements}
    if display:
        m['display'] = display
    model(name, m)


def pick(looks, part):
    """
    An 8-entry list for one multipart part. All parts of a block draw the same random number, so each part
    reads the shared index through its own stride: parts break independently-looking, never all at once.
    """
    return [looks[(k * 3 + part * 5) % len(looks)] for k in range(8)]


def half_face_breaks(d, p, a_rng, b_rng, cull):
    """Plain and broken versions of a half-height side (a slab side, a stair front)."""
    mid = (b_rng[0] + b_rng[1]) / 2
    plain = cface(d, p, a_rng, b_rng, cull)
    broken = cface(d, p, a_rng, b_rng, cull, hole=(3, 13, mid - 2, mid + 2), depth=2.5, rods=[('a', mid, 1.3)])
    return plain, broken


def rebar_slab(name):
    """Slabs break open like the full block: holes in their sides and faces, rebar ends out of the top."""
    looks_side = ['plain', 'plain', 'broken', 'plain', 'plain', 'broken', 'plain', 'plain']
    looks_flat = ['plain', 'stubs', 'plain', 'broken', 'plain', 'plain', 'stubs_broken', 'plain']
    parts = []
    for half, (y1, y2) in (('bottom', (0, 8)), ('top', (8, 16))):
        for i, d in enumerate(('north', 'east', 'south', 'west')):
            p = 0 if d in ('north', 'west') else 16
            plain, broken = half_face_breaks(d, p, (0, 16), (y1, y2), True)
            concrete_model(f'{name}_{half}_{d}', plain)
            concrete_model(f'{name}_{half}_{d}_broken', broken)
            parts.append({'when': {'type': half}, 'apply': [{'model': ref(f'{name}_{half}_{d}' + ('' if lk == 'plain' else '_broken'))}
                                                             for lk in pick(looks_side, i)]})
        # the flat faces: the open one (top of a bottom slab, bottom of a top slab) can show snapped-off rebar
        for j, (d, p) in enumerate((('up', y2), ('down', y1))):
            cull = p in (0, 16)
            open_face = (half == 'bottom' and d == 'up') or (half == 'top' and d == 'down')
            stubs = [(5, 6, 4), (10.5, 10, 2.5), (7, 11, 3.5)]
            variants = {
                'plain': cface(d, p, (0, 16), (0, 16), cull),
                'broken': cface(d, p, (0, 16), (0, 16), cull, hole=(3, 13, 4, 12), depth=2.5, rods=[('a', 8, 1.3), ('b', 6, 1.9)]),
                'stubs': cface(d, p, (0, 16), (0, 16), cull, stubs=stubs if open_face else ()),
                'stubs_broken': cface(d, p, (0, 16), (0, 16), cull, hole=(3, 13, 4, 12), depth=2.5, rods=[('a', 8, 1.3)],
                                      stubs=[(6, 6, 3), (10, 10, 4)] if open_face else ()),
            }
            for k, els in variants.items():
                concrete_model(f'{name}_{half}_{d}_{k}', els)
            parts.append({'when': {'type': half}, 'apply': [{'model': ref(f'{name}_{half}_{d}_{lk}')} for lk in pick(looks_flat, 4 + j)]})
    # a double slab is the full block
    full_state = json.load(open(A + 'blockstates/rebar_concrete.json'))
    for p in full_state['multipart']:
        parts.append({'when': {'type': 'double'}, 'apply': p['apply']})
    w(A + f'blockstates/{name}.json', {'multipart': parts})


def stair_faces(look):
    """A straight stair facing east (like vanilla's model), as faces, with one look's breaks."""
    els = []
    els += cface('down', 0, (0, 16), (0, 16), True,
                 **({'hole': (3, 13, 4, 12), 'rods': [('a', 8, 1.3)]} if look == 'bottom' else {}))
    els += cface('east', 16, (0, 16), (0, 16), True,
                 **({'hole': (3, 13, 4, 12), 'depth': 3, 'rods': [('a', 8, 1.3), ('b', 7, 2.1)]} if look in ('back', 'bottom') else {}))
    els += cface('west', 0, (0, 16), (0, 8), True,
                 **({'hole': (3, 13, 2, 6), 'rods': [('a', 4, 1.3)]} if look == 'front' else {}))
    els += cface('west', 8, (0, 16), (8, 16), False,
                 **({'hole': (3, 13, 10, 14), 'rods': [('a', 12, 1.3)]} if look == 'riser' else {}))
    els += cface('up', 8, (0, 8), (0, 16), False, stubs=[(3, 5, 3.5), (5, 11, 2.5)] if look in ('riser', 'stubs') else ())
    els += cface('up', 16, (8, 16), (0, 16), True)
    for d, p in (('north', 0), ('south', 16)):
        els += cface(d, p, (0, 16), (0, 8), True)
        els += cface(d, p, (8, 16), (8, 16), True)
    return els


def rebar_stairs(name):
    """Straight stairs get a few broken looks (back, front, riser with rebar out of the tread, underside)."""
    looks = ['plain', 'back', 'plain', 'front', 'riser', 'plain', 'stubs', 'bottom']
    for lk in set(looks) - {'plain'}:
        concrete_model(f'{name}_{lk}', stair_faces(lk), display=STAIRS_DISPLAY)
    state = json.load(open(MC + 'oak_stairs.json'))
    out = {'variants': {}}
    for key, entry in state['variants'].items():
        rot = {k: v for k, v in entry.items() if k in ('x', 'y')}
        m = entry['model'].replace('minecraft:block/oak_stairs', '')
        if m == '':
            out['variants'][key] = [dict(rot, model=ref(name if lk == 'plain' else f'{name}_{lk}')) for lk in looks]
        else:
            out['variants'][key] = dict(entry, model=ref(name + m))
    w(A + f'blockstates/{name}.json', out)


def wall_side_faces(look, top):
    """A wall side running north from the post (vanilla's template: x 5-11, z 0-8), with one look's breaks."""
    els = []
    hole = {'hole': (0.5, 7, 3, top - 3), 'depth': 2, 'rods': [('b', 3, 1.2), ('a', top / 2, 1.0)]}
    els += cface('west', 5, (0, 8), (0, top), False, **(hole if look == 'west' else {}))
    els += cface('east', 11, (0, 8), (0, top), False, **(hole if look == 'east' else {}))
    els += cface('north', 0, (5, 11), (0, top), True)
    els += cface('up', top, (5, 11), (0, 8), top == 16, stubs=[(7, 2.5, 3), (9.5, 5, 2)] if look == 'stubs' else ())
    els += cface('down', 0, (5, 11), (0, 8), True)
    return els


def wall_post_faces(look):
    els = []
    for d, p in (('north', 4), ('south', 12)):
        els += cface(d, p, (4, 12), (0, 16), False)
    for d, p in (('west', 4), ('east', 12)):
        els += cface(d, p, (4, 12), (0, 16), False)
    stubs = {'stubs': [(6, 6, 4), (10, 9, 2.5), (7, 10.5, 3)], 'stub': [(8.5, 7, 3.5)]}.get(look, ())
    els += cface('up', 16, (4, 12), (4, 12), True, stubs=stubs)
    els += cface('down', 0, (4, 12), (4, 12), True)
    return els


def rebar_wall(name):
    """Wall posts can end in snapped-off rebar; wall sides break open or show rebar out of their tops."""
    post_looks = ['plain', 'stubs', 'plain', 'stub', 'plain', 'plain', 'stubs', 'plain']
    side_looks = ['plain', 'west', 'plain', 'stubs', 'plain', 'east', 'plain', 'plain']
    for lk in set(post_looks):
        concrete_model(f'{name}_post_{lk}', wall_post_faces(lk))
    for lk in set(side_looks):
        concrete_model(f'{name}_side_{lk}', wall_side_faces(lk, 14))
        concrete_model(f'{name}_side_tall_{lk}', wall_side_faces(lk, 16))
    state = json.load(open(MC + 'cobblestone_wall.json'))
    parts = []
    for i, part in enumerate(state['multipart']):
        a = part['apply']
        rot = {k: v for k, v in a.items() if k in ('x', 'y')}
        kind = a['model'].replace('minecraft:block/cobblestone_wall_', '')
        looks = post_looks if kind == 'post' else side_looks
        parts.append({'when': part['when'], 'apply': [dict(rot, model=ref(f'{name}_{kind}_{lk}')) for lk in pick(looks, i)]})
    w(A + f'blockstates/{name}.json', {'multipart': parts})


# ------------------------------------------------------------------ blocks
full('rusted_plating'); stairs('rusted_plating'); slab('rusted_plating'); wall('rusted_plating')
full('riveted_rusted_plating'); stairs('riveted_rusted_plating'); slab('riveted_rusted_plating'); wall('riveted_rusted_plating')
full('corrugated_rusted_metal', turn=False); stairs('corrugated_rusted_metal'); slab('corrugated_rusted_metal')
sheet('corrugated_sheet', 'corrugated_sheet')
full('rusted_grate', cutout=True); stairs('rusted_grate', cutout=True); slab('rusted_grate', cutout=True)
thin_floor('rusted_catwalk')
railing('rusted_railing', 'rusted_plating')
guardrail('rusted_guardrail', 'rusted_girder', mid_post=False)  # the towers' own steel; posts at the block edges only (3.6.2.3)
guardrail('rusted_plating_guardrail', 'rusted_plating')   # the same rail in plating, to sit with the other railing
bars('rusted_bars')
bars('rebar_mesh')
full('rebar_cage', cutout=True)
thin_floor('rebar_floor')
pillar('rebar_bundle', 'rebar_bundle_side', 'rebar_bundle_top')
rebar_concrete('rebar_concrete'); stairs('rebar_concrete'); slab('rebar_concrete'); wall('rebar_concrete')
rebar_slab('rebar_concrete_slab'); rebar_stairs('rebar_concrete_stairs'); rebar_wall('rebar_concrete_wall')  # broken looks
full('rusted_truss', cutout=True)

# girder: an I-beam along Y, rotated by the blockstate. Flanges 12 wide and 2 thick on the north and south,
# a 2-thick web between, so laid flat the flanges sit top and bottom like a real load-bearing beam. Rivet heads
# (raised half a pixel) run along both flanges and down the web joints every 4 pixels, so they line up block to block.
def girder_model():
    g, rv = '#g', '#rv'

    def box(fr, to, faces, t=g):
        return {'from': fr, 'to': to, 'faces': {d: dict({'texture': t}, **({'cullface': c} if c else {})) for d, c in faces.items()}}
    els = [
        box([2, 0, 0], [14, 16, 2], {'north': None, 'south': None, 'east': None, 'west': None, 'up': 'up', 'down': 'down'}),
        box([2, 0, 14], [14, 16, 16], {'north': None, 'south': None, 'east': None, 'west': None, 'up': 'up', 'down': 'down'}),
        box([7, 0, 2], [9, 16, 14], {'east': None, 'west': None, 'up': 'up', 'down': 'down'}),
    ]
    for y in (1.5, 5.5, 9.5, 13.5):
        for x in (3.5, 11.5):  # outer faces of both flanges
            els.append(box([x, y, -0.5], [x + 1, y + 1, 0], {'north': None, 'east': None, 'west': None, 'up': None, 'down': None}, rv))
            els.append(box([x, y, 16], [x + 1, y + 1, 16.5], {'south': None, 'east': None, 'west': None, 'up': None, 'down': None}, rv))
        for z in (3, 12):  # where the web meets the flanges, both sides
            els.append(box([6.5, y, z], [7, y + 1, z + 1], {'west': None, 'north': None, 'south': None, 'up': None, 'down': None}, rv))
            els.append(box([9, y, z], [9.5, y + 1, z + 1], {'east': None, 'north': None, 'south': None, 'up': None, 'down': None}, rv))
    return {'parent': 'minecraft:block/block',
            'textures': {'particle': tex('rusted_girder'), 'g': tex('rusted_girder'), 'rv': tex('rusted_rivet')}, 'elements': els}


def girder():
    """Two models (flanges north/south, and turned: east/west) and six states: three axes, plain or turned."""
    m = girder_model()
    model('rusted_girder', m)
    swap = {'north': 'west', 'south': 'east', 'east': 'south', 'west': 'north', 'up': 'up', 'down': 'down'}
    turned = dict(m, elements=[{'from': [e['from'][2], e['from'][1], e['from'][0]], 'to': [e['to'][2], e['to'][1], e['to'][0]],
                                'faces': {swap[d]: dict(f, **({'cullface': swap[f['cullface']]} if 'cullface' in f else {}))
                                          for d, f in e['faces'].items()}} for e in m['elements']])
    model('rusted_girder_turned', turned)
    g, t = ref('rusted_girder'), ref('rusted_girder_turned')
    rots = {('y', False): {'model': g}, ('y', True): {'model': t},
            ('z', False): {'model': g, 'x': 90}, ('z', True): {'model': t, 'x': 90},
            ('x', False): {'model': g, 'x': 90, 'y': 90}, ('x', True): {'model': t, 'x': 90, 'y': 90}}
    parts = [{'when': {'axis': a, 'turned': str(tu).lower()}, 'apply': m} for (a, tu), m in rots.items()]
    # joints at the ends of a lying, web-upright girder (worked out along X, copied to Z)
    for target in ('girder', 'column', 'flange'):
        neg = girder_end(target)
        for axis, fix in (('x', lambda e: e), ('z', _swap_xz)):
            for side, els in (('neg', neg), ('pos', _mirror_x(neg))):
                name = f'rusted_girder_{axis}_{side}_{target}'
                beam_model(name, fix(els))
                parts.append({'when': {'axis': axis, 'turned': 'false', side: target}, 'apply': {'model': ref(name)}})
    w(A + 'blockstates/rusted_girder.json', {'multipart': parts})
    item_model('rusted_girder')
    register('rusted_girder')




# beam: a smaller I-beam (flanges 6 wide, 10 deep) that frames into girders and other beams. Worked out along X
# (ends at x=0 and x=16, flanges across z 5-11, web z 7-9), then copied to Z by swapping x and z.
BEAM_TARGETS = {  # what an end can meet: the other piece's flange heights, where its flange edge sits, its web heights
    'girder': {'flanges': [(0, 2), (14, 16)], 'edge': -2, 'web': (2, 14)},
    'column': {'flanges': [], 'edge': -7, 'web': (0, 16)},
    'beam_high': {'flanges': [(6, 8), (14, 16)], 'edge': -5, 'web': (8, 14)},
    'beam_low': {'flanges': [(0, 2), (8, 10)], 'edge': -5, 'web': (2, 8)},
}
WEB_FACE = -7  # the other piece's web, seen from our negative end


def beam_parts(low):
    b = 0 if low else 6
    return [('bottom', b, b + 2, 5, 11), ('web', b + 2, b + 8, 7, 9), ('top', b + 8, b + 10, 5, 11)]


def _el(fr, to, faces, t='#g'):
    return {'from': fr, 'to': to, 'faces': {d: {'texture': t} for d in faces}}


def beam_body(low):
    return [_el([0, y1, z1], [16, y2, z2], ['north', 'south', 'up', 'down', 'east', 'west']) for _, y1, y2, z1, z2 in beam_parts(low)]


def beam_end(low, target):
    """The negative end reaching into what it meets: each piece of flange or web runs to the other piece's web,
    or stops short at its flange edge where the flanges would clash (coped), or stays home where there's nothing."""
    t = BEAM_TARGETS[target]
    els = []
    for name, y1, y2, z1, z2 in beam_parts(low):
        cuts = sorted({y1, y2} | {v for r in t['flanges'] + [t['web']] for v in r if y1 < v < y2})
        for lo, hi in zip(cuts, cuts[1:]):
            mid = (lo + hi) / 2
            if any(a < mid < b for a, b in t['flanges']):
                reach = t['edge']
            elif t['web'][0] < mid < t['web'][1]:
                reach = WEB_FACE
            else:
                continue
            faces = ['north', 'south', 'up', 'down'] + (['west'] if reach != WEB_FACE else [])
            els.append(_el([reach, lo, z1], [0, hi, z2], faces))
            if name == 'web' and reach == WEB_FACE and hi - lo >= 2:
                # clip plates either side of the web, bolted through
                els.append(_el([WEB_FACE, lo + 0.5, 6], [-3, hi - 0.5, 7], ['north', 'up', 'down', 'east']))
                els.append(_el([WEB_FACE, lo + 0.5, 9], [-3, hi - 0.5, 10], ['south', 'up', 'down', 'east']))
                for by in ([lo + (hi - lo) / 2 - 0.5] if hi - lo < 4 else [lo + 1, hi - 2]):
                    els.append(_el([-5.5, by, 5.5], [-4.5, by + 1, 6], ['north', 'up', 'down', 'east', 'west'], '#rv'))
                    els.append(_el([-5.5, by, 10], [-4.5, by + 1, 10.5], ['south', 'up', 'down', 'east', 'west'], '#rv'))
    return els


def _mirror_x(els):
    sw = {'east': 'west', 'west': 'east'}
    return [{'from': [16 - e['to'][0], e['from'][1], e['from'][2]], 'to': [16 - e['from'][0], e['to'][1], e['to'][2]],
             'faces': {sw.get(d, d): f for d, f in e['faces'].items()}} for e in els]


def _swap_xz(els):
    sw = {'north': 'west', 'south': 'east', 'east': 'south', 'west': 'north', 'up': 'up', 'down': 'down'}
    return [{'from': [e['from'][2], e['from'][1], e['from'][0]], 'to': [e['to'][2], e['to'][1], e['to'][0]],
             'faces': {sw[d]: f for d, f in e['faces'].items()}} for e in els]


def beam_model(name, els):
    model(name, {'parent': 'minecraft:block/block',
                 'textures': {'particle': tex('rusted_girder'), 'g': tex('rusted_girder'), 'rv': tex('rusted_rivet')}, 'elements': els})


def beam():
    name = 'rusted_beam'
    parts = []
    for low in (False, True):
        h = 'low' if low else 'high'
        body = beam_body(low)
        for axis, els in (('x', body), ('z', _swap_xz(body))):
            beam_model(f'{name}_{h}_{axis}', els)
            parts.append({'when': {'axis': axis, 'low': str(low).lower()}, 'apply': {'model': ref(f'{name}_{h}_{axis}')}})
        for target in BEAM_TARGETS:
            neg = beam_end(low, target)
            pos = _mirror_x(neg)
            for axis, fix in (('x', lambda e: e), ('z', _swap_xz)):
                for side, els in (('neg', neg), ('pos', pos)):
                    m = f'{name}_{h}_{axis}_{side}_{target}'
                    beam_model(m, fix(els))
                    parts.append({'when': {'axis': axis, 'low': str(low).lower(), side: target}, 'apply': {'model': ref(m)}})
    # upright: a small column, flanges north and south (so a beam running east-west frames into its web)
    beam_model(f'{name}_upright', [_el([5, 0, 3], [11, 16, 5], ['north', 'south', 'east', 'west', 'up', 'down']),
                                   _el([5, 0, 11], [11, 16, 13], ['north', 'south', 'east', 'west', 'up', 'down']),
                                   _el([7, 0, 5], [9, 16, 11], ['east', 'west', 'up', 'down'])])
    parts.append({'when': {'axis': 'y'}, 'apply': {'model': ref(f'{name}_upright')}})
    w(A + f'blockstates/{name}.json', {'multipart': parts})
    item_model(name, parent=ref(f'{name}_high_x'))
    register(name)



def girder_end(target):
    """
    The west end of a lying girder along X (flanges y 0-2 and 14-16 across z 2-14, web z 7-9) meeting:
    girder - another girder's web: same depth, so both flanges stop at its flange edge (x -2), the web runs on
             to its web (x -7) with bolted clip plates either side;
    column - an upright girder's web: our flanges fit between its flanges, so everything runs in to x -7;
    flange - an upright girder's flange, right at our end: a bolted end plate.
    """
    els = []
    if target in ('girder', 'column'):
        reach = -2 if target == 'girder' else WEB_FACE
        flange_faces = ['north', 'south', 'up', 'down'] + (['west'] if reach != WEB_FACE else [])
        els.append(_el([reach, 0, 2], [0, 2, 14], flange_faces))
        els.append(_el([reach, 14, 2], [0, 16, 14], flange_faces))
        els.append(_el([WEB_FACE, 2, 7], [0, 14, 9], ['north', 'south']))
        els.append(_el([WEB_FACE, 3, 6], [-3, 13, 7], ['north', 'up', 'down', 'east']))
        els.append(_el([WEB_FACE, 3, 9], [-3, 13, 10], ['south', 'up', 'down', 'east']))
        for by in (4, 7.5, 11):
            els.append(_el([-5.5, by, 5.5], [-4.5, by + 1, 6], ['north', 'up', 'down', 'east', 'west'], '#rv'))
            els.append(_el([-5.5, by, 10], [-4.5, by + 1, 10.5], ['south', 'up', 'down', 'east', 'west'], '#rv'))
    else:
        # end plate a little wider than the flanges, bolted to the column flange: bolt heads between the flanges
        els.append(_el([0, 0, 1.5], [1, 16, 14.5], ['north', 'south', 'east', 'up', 'down']))
        for by in (4, 7.5, 11):
            for bz in (3.5, 11.5):
                els.append(_el([1, by, bz], [1.5, by + 1, bz + 1], ['north', 'south', 'up', 'down', 'east'], '#rv'))
    return els


beam()
girder()


# ------------------------------------------------------------------ pipes, drums, mast, ladders
def tex_model(name, textures, els, extra=None):
    m = {'parent': 'minecraft:block/block', 'textures': dict(textures), 'elements': els}
    if extra:
        m.update(extra)
    model(name, m)


ALL6 = ['north', 'south', 'east', 'west', 'up', 'down']


def els_of(boxes, t, faces=ALL6):
    return [_el(list(f), list(to), faces, t) for f, to in boxes]


def pipe(name, valve=False):
    """6 px pipe: a core, and an arm (with half a flange at the block edge) per connected side, built facing north
    and turned by the blockstate. Two pipes meeting make one whole flange."""
    T = {'particle': tex('rusted_girder'), 'g': tex('rusted_girder'), 'f': tex('rusted_flange'), 'rv': tex('rusted_rivet')}
    tex_model('rusted_pipe_core', T, els_of([([5, 5, 5], [11, 11, 11])], '#g'))
    tex_model('rusted_pipe_arm', T, [_el([5, 5, 0], [11, 11, 5], ['north', 'east', 'west', 'up', 'down'], '#g'),
                                     _el([4, 4, 0], [12, 12, 0.5], ALL6, '#f')])
    parts = [{'apply': {'model': ref('rusted_pipe_core')}}]
    for d, rot in FACE_ROT.items():
        parts.append({'when': {d: 'true'}, 'apply': dict(rot, model=ref('rusted_pipe_arm'))})
    if valve:
        # hand wheel on a stem, out of the north face of the core
        tex_model('rusted_pipe_valve_wheel', T, [
            _el([7.5, 7.5, 2], [8.5, 8.5, 5], ['east', 'west', 'up', 'down'], '#f'),
            _el([4, 4, 1], [12, 5, 2], ALL6, '#rv'), _el([4, 11, 1], [12, 12, 2], ALL6, '#rv'),
            _el([4, 5, 1], [5, 11, 2], ['north', 'south', 'east', 'west'], '#rv'), _el([11, 5, 1], [12, 11, 2], ['north', 'south', 'east', 'west'], '#rv'),
            _el([5, 7.5, 1.25], [11, 8.5, 1.75], ['north', 'south', 'up', 'down'], '#rv'),
            _el([7.5, 5, 1.25], [8.5, 11, 1.75], ['north', 'south', 'east', 'west'], '#rv')])
        for d, rot in FACE_ROT.items():
            parts.append({'when': {'facing': d}, 'apply': dict(rot, model=ref('rusted_pipe_valve_wheel'))})
    w(A + f'blockstates/{name}.json', {'multipart': parts})
    # item: a straight east-west length (with the wheel on top for the valve)
    item_els = [_el([0, 5, 5], [16, 11, 11], ALL6, '#g'), _el([0, 4, 4], [0.5, 12, 12], ALL6, '#f'), _el([15.5, 4, 4], [16, 12, 12], ALL6, '#f')]
    if valve:
        item_els += [_el([7.5, 11, 7.5], [8.5, 14, 8.5], ALL6, '#f'), _el([4, 14, 4], [12, 15, 5], ALL6, '#rv'), _el([4, 14, 11], [12, 15, 12], ALL6, '#rv'),
                     _el([4, 14, 5], [5, 15, 11], ALL6, '#rv'), _el([11, 14, 5], [12, 15, 11], ALL6, '#rv')]
    tex_model(f'{name}_item', T, item_els)
    item_model(name, parent=ref(f'{name}_item'))
    register(name)


def drum_body():
    s, t = '#s', '#t'
    els = [_el([3, 0, 2], [13, 15, 14], ALL6, s), _el([2, 0, 3], [14, 15, 13], ALL6, s)]
    for y in (4, 10):  # rolling hoops
        els += [_el([2.5, y, 1.5], [13.5, y + 1, 14.5], ['north', 'south', 'east', 'west', 'up', 'down'], s),
                _el([1.5, y, 2.5], [14.5, y + 1, 13.5], ['north', 'south', 'east', 'west', 'up', 'down'], s)]
    for e in els:  # lids use the top texture
        for d in ('up', 'down'):
            if d in e['faces'] and e['from'][1] == 0 or (d == 'up' and e['to'][1] == 15):
                e['faces'][d] = {'texture': t}
    # the lid rim reaches the top of the block (the drum's hitbox is a full block high, see DrumBlock)
    els += [_el([3, 15, 2], [13, 16, 3], ALL6, s), _el([3, 15, 13], [13, 16, 14], ALL6, s),
            _el([2, 15, 3], [3, 16, 13], ALL6, s), _el([13, 15, 3], [14, 16, 13], ALL6, s),
            _el([4, 15, 4], [6, 15.6, 6], ALL6, s), _el([9.5, 15, 9.5], [10.5, 15.4, 10.5], ALL6, s)]
    return els


def _lay_z(els):
    """An upright drum laid on its side along Z, resting on the ground: y -> z, z -> y."""
    fm = {'up': 'south', 'down': 'north', 'north': 'down', 'south': 'up', 'east': 'east', 'west': 'west'}
    out = []
    for e in els:
        fr, to = e['from'], e['to']
        out.append({'from': [fr[0], fr[2] - 2, fr[1]], 'to': [to[0], to[2] - 2, to[1]],
                    'faces': {fm[d]: f for d, f in e['faces'].items()}})
    return out


def drums():
    T = {'particle': tex('rusted_drum_sheet'), 's': tex('rusted_drum_sheet'), 't': tex('rusted_drum_top'), 'k': tex('tar_drip')}
    body = drum_body()
    tex_model('rusted_drum', T, body)
    tex_model('rusted_drum_z', T, _lay_z(body))
    tex_model('rusted_drum_x', T, _swap_xz(_lay_z(body)))
    w(A + 'blockstates/rusted_drum.json', {'variants': {'axis=y': {'model': ref('rusted_drum')}, 'axis=z': {'model': ref('rusted_drum_z')},
                                                        'axis=x': {'model': ref('rusted_drum_x')}}})
    item_model('rusted_drum')
    register('rusted_drum')
    # the drum keeps its fluid when broken
    w(D + 'loot_table/blocks/rusted_drum.json', {'type': 'minecraft:block', 'random_sequence': f'{NS}:blocks/rusted_drum', 'pools': [{
        'rolls': 1, 'conditions': [{'condition': 'minecraft:survives_explosion'}],
        'entries': [{'type': 'minecraft:item', 'name': f'{NS}:rusted_drum', 'functions': [
            {'function': 'minecraft:copy_components', 'source': 'block_entity', 'include': [f'{NS}:fluid']}]}]}]})
    # leaking tar down the north face, pooled on the lid and on the ground in front
    k = '#k'
    tar = [_el([6, 5.5, 1.2], [7.5, 15, 2], ['north', 'east', 'west', 'down'], k),
           _el([5.5, 3.5, 1.0], [8, 5.5, 2], ['north', 'east', 'west', 'up', 'down'], k),
           _el([8.5, 9, 1.2], [9.5, 15, 2], ['north', 'east', 'west', 'down'], k),
           _el([5.5, 15, 1.2], [9.5, 15.6, 3], ['north', 'east', 'west', 'up'], k),
           _el([4.5, 15, 3], [9, 15.2, 7], ['up'], k),
           _el([1, 0, 0.5], [11.5, 0.2, 2], ['up', 'north', 'east', 'west'], k),
           _el([3.5, 0, 0], [8.5, 0.15, 0.5], ['up', 'north', 'east', 'west'], k)]
    tex_model('tar_leaking_drum', T, drum_body() + tar)
    w(A + 'blockstates/tar_leaking_drum.json', {'variants': {f'facing={f}': dict(FACE_ROT[f], model=ref('tar_leaking_drum'))
                                                             for f in ('north', 'east', 'south', 'west')}})
    item_model('tar_leaking_drum')
    register('tar_leaking_drum')


def lattice_mast():
    T = {'particle': tex('rusted_girder'), 'g': tex('rusted_girder')}
    g = '#g'
    els = els_of([([0, 0, 0], [2, 16, 2]), ([14, 0, 0], [16, 16, 2]), ([0, 0, 14], [2, 16, 16]), ([14, 0, 14], [16, 16, 16])], g)
    els += els_of([([2, 0, 0.25], [14, 1.5, 1.25]), ([2, 0, 14.75], [14, 1.5, 15.75]),
                   ([0.25, 0, 2], [1.25, 1.5, 14]), ([14.75, 0, 2], [15.75, 1.5, 14])], g)
    half = 11.3
    for z in (0.25, 14.75):  # X-bracing on the north and south faces
        for ang in (45, -45):
            e = _el([8 - half, 7.4, z], [8 + half, 8.6, z + 1], ALL6, g)
            e['rotation'] = {'origin': [8, 8, z + 0.5], 'axis': 'z', 'angle': ang}
            els.append(e)
    for x in (0.25, 14.75):  # and on the east and west
        for ang in (45, -45):
            e = _el([x, 7.4, 8 - half], [x + 1, 8.6, 8 + half], ALL6, g)
            e['rotation'] = {'origin': [x + 0.5, 8, 8], 'axis': 'x', 'angle': ang}
            els.append(e)
    tex_model('rusted_lattice_mast', T, els)
    w(A + 'blockstates/rusted_lattice_mast.json', {'variants': {'': {'model': ref('rusted_lattice_mast')}}})
    item_model('rusted_lattice_mast')
    register('rusted_lattice_mast')
    # the top: a frame, a spike on an insulator, and a red lamp that glows
    T2 = {'particle': tex('rusted_girder'), 'g': g and tex('rusted_girder'), 'i': tex('mast_insulator'), 'l': tex('mast_warning_lamp')}
    lamp = els_of([([0, 0, 0], [16, 1.5, 2]), ([0, 0, 14], [16, 1.5, 16]), ([0, 0, 2], [2, 1.5, 14]), ([14, 0, 2], [16, 1.5, 14]),
                   ([2, 0.5, 7], [14, 1.5, 9]), ([7, 0.5, 2], [9, 1.5, 14]), ([7, 1.5, 7], [9, 10, 9]),
                   ([6.5, 10, 6.5], [9.5, 10.5, 9.5]), ([7, 14, 7], [9, 14.5, 9]), ([7.75, 14.5, 7.75], [8.25, 16, 8.25])], g)
    lamp += els_of([([6, 3, 6], [10, 6, 10])], '#i')
    globe = _el([6.25, 10.5, 6.25], [9.75, 14, 9.75], ALL6, '#l')
    for f in globe['faces'].values():
        f['neoforge_data'] = {'block_light': 15, 'sky_light': 15}
    lamp.append(globe)
    tex_model('mast_warning_lamp', T2, lamp)
    w(A + 'blockstates/mast_warning_lamp.json', {'variants': {'': {'model': ref('mast_warning_lamp')}}})
    item_model('mast_warning_lamp')
    register('mast_warning_lamp')


def ladders():
    """Built facing north (fixed to the block to the south), like vanilla's ladder; rungs every 4 px so they
    carry on up a stack."""
    T = {'particle': tex('rusted_girder'), 'g': tex('rusted_girder'), 'f': tex('rusted_flange')}
    rung = els_of([([1.5, 0, 13.5], [3, 16, 16]), ([13, 0, 13.5], [14.5, 16, 16])], '#g', ['north', 'south', 'east', 'west', 'up', 'down'])
    rung += els_of([([3, y, 14], [13, y + 1, 15]) for y in (2, 6, 10, 14)], '#f', ['north', 'south', 'up', 'down'])
    cage = []
    for y in (3, 11):
        cage += els_of([([1, y, 0], [15, y + 1, 1]), ([0, y, 0], [1, y + 1, 14]), ([15, y, 0], [16, y + 1, 14])], '#g')
    cage += els_of([([1, 0, 0], [2, 16, 1]), ([14, 0, 0], [15, 16, 1]), ([7.5, 0, 0], [8.5, 16, 1]),
                    ([0, 0, 6.5], [1, 16, 7.5]), ([15, 0, 6.5], [16, 16, 7.5])], '#f', ['north', 'south', 'east', 'west'])
    for name, els in (('rusted_rung_ladder', rung), ('caged_rusted_ladder', rung + cage)):
        tex_model(name, T, els)
        w(A + f'blockstates/{name}.json', {'variants': {f'facing={f},waterlogged={wl}': dict(FACE_ROT[f], model=ref(name))
                                                        for f in ('north', 'east', 'south', 'west') for wl in ('true', 'false')}})
        item_model(name)
        register(name)
    CLIMB.extend(['rusted_rung_ladder', 'caged_rusted_ladder'])



# ------------------------------------------------------------------ tanks raised by the Boilermaker's Wrench
# Each tank is designed whole, in pixels across the structure, then cut into one model per block: every block
# shows its own slice, so the tank reads as one object (and the big seamless textures run straight across it).
def _oct(lo, hi, c, y1, y2, t):
    """A rounded-off square (an octagon), lo..hi across x and z, corners cut back by c."""
    return [_el([lo + c, y1, lo], [hi - c, y2, hi], ALL6, t), _el([lo, y1, lo + c], [hi, y2, hi - c], ALL6, t),
            _el([lo + c / 2, y1, lo + c / 2], [hi - c / 2, y2, hi - c / 2], ALL6, t)]


def ground_tank():
    """2x2x2 drums: a squat riveted tank on a skirt, banded, with a stepped roof, a hatch, a vent and an outlet."""
    s, g, f = '#s', '#g', '#f'
    els = _oct(0.5, 31.5, 3, 0, 1.5, g)
    els += _oct(1, 31, 3, 1.5, 26, s)
    for y in (9, 18):
        els += _oct(0.5, 31.5, 3, y, y + 1, s)
    els += _oct(1.5, 30.5, 3.5, 26, 27.5, s) + _oct(4, 28, 3, 27.5, 29, s) + _oct(8, 24, 3, 29, 30.5, s)
    els += [_el([13, 30.5, 13], [19, 31.5, 19], ALL6, g), _el([22, 30, 10], [24, 32, 12], ALL6, g),
            _el([14, 3, 0], [18, 7, 1], ALL6, g), _el([13, 2, 0], [19, 8, 0.5], ALL6, f)]
    return els


def water_tower():
    """3x3x3 drums on a railed deck, carried by a girder frame on four legs: 4 blocks high. A climbable ladder runs
    up the middle of the north side from the ground to the roof, through a hatch in the deck and a gap in the
    railing; the frame on that side sits back far enough to climb past (the hitbox in TankKind matches)."""
    s, g, f = '#s', '#g', '#f'
    els = []
    for x, z in ((3, 3), (39, 3), (3, 39), (39, 39)):  # legs, on base plates
        els += [_el([x, 0, z], [x + 6, 13, z + 6], ALL6, g), _el([x - 1, 0, z - 1], [x + 7, 1, z + 7], ALL6, f)]
    els += [_el([9, 6, 6], [39, 7.5, 8], ALL6, g), _el([9, 6, 41], [39, 7.5, 43], ALL6, g),  # ties between the legs
            _el([5, 6, 9], [7, 7.5, 39], ALL6, g), _el([41, 6, 9], [43, 7.5, 39], ALL6, g)]
    els += [_el([0, 13, 6], [48, 16, 8], ALL6, g), _el([0, 13, 41], [48, 16, 43], ALL6, g)]  # frame under the deck
    for x in (5, 41):
        els += [_el([x, 13, 0], [x + 2, 16, 6], ALL6, g), _el([x, 13, 8], [x + 2, 16, 41], ALL6, g), _el([x, 13, 43], [x + 2, 16, 48], ALL6, g)]
    els += [_el([0, 16, 6], [48, 17, 48], ALL6, f), _el([0, 16, 0], [17, 17, 6], ALL6, f), _el([31, 16, 0], [48, 17, 6], ALL6, f)]  # deck
    for v in range(0, 49, 8):  # railing posts round the deck edge (none in the ladder gap)
        a, b = max(0, v - 0.5), min(48, v + 0.5)
        if not 17 < v < 31:
            els.append(_el([a, 17, 0], [b, 25, 1], ALL6, g))
        els.append(_el([a, 17, 47], [b, 25, 48], ALL6, g))
        if 0 < v < 48:
            els += [_el([0, 17, a], [1, 25, b], ALL6, g), _el([47, 17, a], [48, 25, b], ALL6, g)]
    for y in (20.5, 24):  # rails
        els += [_el([0, y, 0.25], [17, y + 1, 0.75], ALL6, g), _el([31, y, 0.25], [48, y + 1, 0.75], ALL6, g),
                _el([0, y, 47.25], [48, y + 1, 47.75], ALL6, g),
                _el([0.25, y, 0.75], [0.75, y + 1, 47.25], ALL6, g), _el([47.25, y, 0.75], [47.75, y + 1, 47.25], ALL6, g)]
    els += [_el([16.5, 17, 0], [17, 25, 1], ALL6, g), _el([31, 17, 0], [31.5, 25, 1], ALL6, g)]  # posts either side of the gap
    els += _oct(3, 45, 5, 17, 58, s)  # the tank
    for y in (28, 40, 52):
        els += _oct(2.5, 45.5, 5, y, y + 1, s)
    els += _oct(4, 44, 5, 58, 60, s) + _oct(9, 39, 5, 60, 62, s) + _oct(15, 33, 4, 62, 63, s)
    els += [_el([22, 63, 22], [26, 64, 26], ALL6, g)]
    els += [_el([21, 0, 1], [22, 60, 2], ALL6, g), _el([26, 0, 1], [27, 60, 2], ALL6, g)]  # the ladder, ground to roof
    els += [_el([22, y, 1.25], [26, y + 1, 1.75], ALL6, f) for y in range(2, 59, 4)]
    for y in (20, 36, 52):  # brackets holding it off the tank
        els += [_el([21, y, 2], [22, y + 1, 3], ALL6, g), _el([26, y, 2], [27, y + 1, 3], ALL6, g)]
    return els


def large_tower():
    """
    The large water tower, 80x144x80 px (5x5x9 blocks): a 3x3x6 tank on a railed walkway deck carried by four
    lattice legs. One ladder column (block x=2, z=0) runs from the ground up the deck's edge, through a notch in
    it, and on up the tank's north side to the roof. Hitbox in TankKind.LARGE_TOWER matches.
    """
    s, g, f = '#s', '#g', '#f'
    els = []
    # lattice legs: four corner posts with ring struts every 12 px, on base plates, at the corners of the 5x5
    for lx, lz in ((4, 4), (68, 4), (4, 68), (68, 68)):
        els.append(_el([lx - 1, 0, lz - 1], [lx + 9, 1, lz + 9], ALL6, f))
        for px, pz in ((0, 0), (6, 0), (0, 6), (6, 6)):
            els.append(_el([lx + px, 1, lz + pz], [lx + px + 2, 44, lz + pz + 2], ALL6, g))
        for y in range(10, 44, 12):
            els += [_el([lx + 2, y, lz], [lx + 6, y + 1, lz + 1], ALL6, g), _el([lx + 2, y, lz + 7], [lx + 6, y + 1, lz + 8], ALL6, g),
                    _el([lx, y, lz + 2], [lx + 1, y + 1, lz + 6], ALL6, g), _el([lx + 7, y, lz + 2], [lx + 8, y + 1, lz + 6], ALL6, g)]
    # ties between the legs (the north one sits back, behind the ladder)
    for y in (22,):
        els += [_el([12, y, 11], [68, y + 2, 13], ALL6, g), _el([12, y, 67], [68, y + 2, 69], ALL6, g),
                _el([7, y, 12], [9, y + 2, 68], ALL6, g), _el([71, y, 12], [73, y + 2, 68], ALL6, g)]
    # frame under the deck: round the edge (gap at the ladder notch) and across the middle
    els += [_el([0, 44, 10], [32, 47, 12], ALL6, g), _el([48, 44, 10], [80, 47, 12], ALL6, g), _el([0, 44, 72], [80, 47, 74], ALL6, g),
            _el([6, 44, 0], [8, 47, 80], ALL6, g), _el([72, 44, 0], [74, 47, 80], ALL6, g),
            _el([0, 44, 39], [80, 47, 41], ALL6, g), _el([39, 44, 12], [41, 47, 72], ALL6, g)]
    # deck (grating), notched at the north edge for the ladder
    els += [_el([0, 47, 10], [80, 49, 80], ALL6, f), _el([0, 47, 0], [32, 49, 10], ALL6, f), _el([48, 47, 0], [80, 49, 10], ALL6, f)]
    # railing round the deck edge, open at the notch
    for v in range(0, 81, 8):
        a, b = max(0, v - 0.5), min(80, v + 0.5)
        if not 32 < v < 48:
            els.append(_el([a, 49, 0], [b, 57, 1], ALL6, g))
        els.append(_el([a, 49, 79], [b, 57, 80], ALL6, g))
        if 0 < v < 80:
            els += [_el([0, 49, a], [1, 57, b], ALL6, g), _el([79, 49, a], [80, 57, b], ALL6, g)]
    for y in (52.5, 56):
        els += [_el([0, y, 0.25], [32, y + 1, 0.75], ALL6, g), _el([48, y, 0.25], [80, y + 1, 0.75], ALL6, g),
                _el([0, y, 79.25], [80, y + 1, 79.75], ALL6, g),
                _el([0.25, y, 0.75], [0.75, y + 1, 79.25], ALL6, g), _el([79.25, y, 0.75], [79.75, y + 1, 79.25], ALL6, g)]
    els += [_el([31.5, 49, 0], [32, 57, 1], ALL6, g), _el([48, 49, 0], [48.5, 57, 1], ALL6, g)]
    # the tank: 3x3 blocks across, rounded, banded, with a stepped roof and a vent
    els += _oct(16, 64, 8, 49, 136, s)
    for y in range(64, 136, 16):
        els += _oct(15.5, 64.5, 8, y, y + 1, s)
    els += _oct(17, 63, 8, 136, 139, s) + _oct(24, 56, 8, 139, 141, s) + _oct(32, 48, 6, 141, 143, s)
    els += [_el([38, 143, 38], [42, 144, 42], ALL6, g)]
    # the ladder: up the deck edge from the ground (in the notch) ...
    els += [_el([35, 0, 1], [36, 58, 2.5], ALL6, g), _el([44, 0, 1], [45, 58, 2.5], ALL6, g)]
    els += [_el([36, y, 1.25], [44, y + 1, 2.25], ALL6, f) for y in range(2, 57, 4)]
    els += [_el([35, 44, 2.5], [36, 45, 10], ALL6, g), _el([44, 44, 2.5], [45, 45, 10], ALL6, g)]  # brackets to the frame
    # ... and up the tank's side, deck to roof
    els += [_el([35, 49, 13], [36, 140, 14.5], ALL6, g), _el([44, 49, 13], [45, 140, 14.5], ALL6, g)]
    els += [_el([36, y, 13.25], [44, y + 1, 14.25], ALL6, f) for y in range(51, 139, 4)]
    for y in range(60, 140, 24):
        els += [_el([35, y, 14.5], [36, y + 1, 16], ALL6, g), _el([44, y, 14.5], [45, y + 1, 16], ALL6, g)]
    return els


def slice_block(els, cx, cy, cz):
    """The part of a whole-tank model inside block (cx, cy, cz), moved to that block's own 0-16 space. Faces cut
    open by the block edge are left out (the next block carries on from there)."""
    o = (cx * 16, cy * 16, cz * 16)
    axis = {'east': (0, 'max'), 'west': (0, 'min'), 'up': (1, 'max'), 'down': (1, 'min'), 'south': (2, 'max'), 'north': (2, 'min')}
    out = []
    for e in els:
        fr = [max(e['from'][i], o[i]) for i in range(3)]
        to = [min(e['to'][i], o[i] + 16) for i in range(3)]
        if any(to[i] - fr[i] <= 0 for i in range(3)):
            continue
        faces = {}
        for d, face in e['faces'].items():
            i, side = axis[d]
            if (side == 'max' and to[i] == e['to'][i]) or (side == 'min' and fr[i] == e['from'][i]):
                faces[d] = face
        if faces:
            out.append({'from': [fr[i] - o[i] for i in range(3)], 'to': [to[i] - o[i] for i in range(3)], 'faces': faces})
    return out


def tanks():
    T = {'particle': tex('rusted_drum_sheet'), 's': tex('rusted_drum_sheet'), 'g': tex('rusted_girder'), 'f': tex('rusted_flange')}
    model('rusted_tank_empty', {'parent': 'minecraft:block/block', 'textures': {'particle': tex('rusted_drum_sheet')}})
    designs = {'ground': (2, 2, ground_tank()), 'tower': (3, 4, water_tower()), 'large_tower': (5, 9, large_tower())}
    variants = {}
    for kind, (wd, ht, els) in designs.items():
        for x in range(5):
            for y in range(9):
                for z in range(5):
                    key = f'kind={kind},x={x},y={y},z={z}'
                    if x < wd and y < ht and z < wd:
                        name = f'rusted_tank_{kind}_{x}_{y}_{z}'
                        tex_model(name, T, slice_block(els, x, y, z))
                        variants[key] = {'model': ref(name)}
                    else:
                        variants[key] = {'model': ref('rusted_tank_empty')}
    w(A + 'blockstates/rusted_tank.json', {'variants': variants})
    lang[f'block.{NS}.rusted_tank'] = 'Rusted Tank'


tanks()


# ------------------------------------------------------------------ weathered concrete, bund wall, hazard plating, fences, lamps
def bund_wall(name):
    """A thick, low concrete kerb with a coping on top; joins like a wall (vanilla's cobblestone wall layout)."""
    T = {'particle': tex('bund_concrete'), 'c': tex('bund_concrete')}
    c = '#c'
    tex_model(f'{name}_post', T, [_el([2, 0, 2], [14, 14.5, 14], ALL6, c), _el([1.5, 14.5, 1.5], [14.5, 16, 14.5], ALL6, c)])
    tex_model(f'{name}_side', T, [_el([2, 0, 0], [14, 13, 8], ['north', 'east', 'west', 'down'], c),
                                  _el([1, 13, 0], [15, 14.5, 8], ['north', 'east', 'west', 'up', 'down'], c)])
    tex_model(f'{name}_side_tall', T, [_el([2, 0, 0], [14, 16, 8], ['north', 'east', 'west', 'up', 'down'], c)])
    tex_model(f'{name}_inventory', T, [_el([2, 0, 2], [14, 14.5, 14], ALL6, c), _el([1.5, 14.5, 1.5], [14.5, 16, 14.5], ALL6, c),
                                       _el([2, 0, 0], [14, 13, 2], ALL6, c), _el([2, 0, 14], [14, 13, 16], ALL6, c)])
    state = json.load(open(MC + 'cobblestone_wall.json'))
    parts = []
    for p in state['multipart']:
        a = dict(p['apply'])
        a.pop('uvlock', None)
        a['model'] = a['model'].replace('minecraft:block/cobblestone_wall', ref(name))
        parts.append({'when': p['when'], 'apply': a})
    w(A + f'blockstates/{name}.json', {'multipart': parts})
    item_model(name, parent=ref(f'{name}_inventory'))
    register(name)
    WALLS.append(name)


def plate(name, texture):
    """A one-pixel plate stuck flat on any face (a SheetBlock), built lying on the floor and turned."""
    T = {'particle': tex(texture), 't': tex(texture)}
    tex_model(name, T, [_el([0, 0, 0], [16, 1, 16], ALL6, '#t')])
    w(A + f'blockstates/{name}.json', {'variants': {f'facing={f}': dict(rot, model=ref(name)) for f, rot in UP_ROT.items()}})
    item_model(name)
    register(name)


def chain_link(name):
    """
    A chain-link run like a real one: the mesh as a two-sided plane down the middle, a steel top rail and a bottom
    tension wire along each side that joins, and a round post wherever the run ends, turns or branches (straight
    runs stay clean). Uses iron bars' properties, so it joins like a pane. Cutout without mipmaps, so the mesh stays
    solid at a distance.
    """
    T = {'particle': tex('chain_link'), 'm': tex('chain_link'), 'g': tex('rusted_girder')}
    g, m = '#g', '#m'
    side = [_el([8, 1, 0], [8, 14, 8], ['east', 'west'], m),
            _el([7.25, 14, 0], [8.75, 15.5, 8], ['east', 'west', 'up', 'down', 'north'], g),
            _el([7.75, 0.5, 0], [8.25, 1, 8], ['east', 'west', 'up', 'down', 'north'], g)]
    post = [_el([7, 0, 7], [9, 15.5, 9], ALL6, g), _el([6.5, 15.5, 6.5], [9.5, 16, 9.5], ALL6, g)]
    for part, els in (('side', side), ('post', post)):
        model(f'{name}_{part}', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': T, 'elements': els})
    parts = []
    for d in ('north', 'east', 'south', 'west'):
        parts.append({'when': {d: 'true'}, 'apply': dict(FACE_ROT[d], model=ref(f'{name}_side'))})
    for n in ('true', 'false'):
        for e in ('true', 'false'):
            for s_ in ('true', 'false'):
                for w_ in ('true', 'false'):
                    straight = (n == s_ == 'true' and e == w_ == 'false') or (e == w_ == 'true' and n == s_ == 'false')
                    if not straight:
                        parts.append({'when': {'north': n, 'east': e, 'south': s_, 'west': w_}, 'apply': {'model': ref(f'{name}_post')}})
    w(A + f'blockstates/{name}.json', {'multipart': parts})
    item_model(name, layer=f'{NS}:item/{name}')
    register(name)


def barbed_topper(name):
    """
    The prison-style fence top, built leaning north: a stepped arm rising out at 45 degrees from the middle of the
    block, and three barbed strands running the full width (so they carry on into the next block), each a crossed
    pair of planes so it shows from the side and from above.
    """
    T = {'particle': tex('barbed_strand'), 'w': tex('barbed_strand'), 'g': tex('rusted_girder')}
    arm = [_el([7.25, i, 8 - i], [8.75, i + 1.5, 9.5 - i], ALL6, '#g') for i in range(12)]
    arm.append(_el([6.5, 0, 7], [9.5, 1, 10.5], ALL6, '#g'))
    strands = []
    for i in (3, 7, 11):
        y, z = i + 0.75, 8.75 - i
        strands += [_el([0, y - 1.5, z], [16, y + 1.5, z], ['north', 'south'], '#w'),
                    _el([0, y, z - 1.5], [16, y, z + 1.5], ['up', 'down'], '#w')]
    for e in strands:
        for f in e['faces'].values():
            f['uv'] = [0, 6.5, 16, 9.5]
    for has_arm in (True, False):
        model(f'{name}{"" if has_arm else "_strands"}', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout',
                                                         'textures': T, 'elements': (arm if has_arm else []) + strands})
    w(A + f'blockstates/{name}.json', {'variants': {f'arm={str(a).lower()},facing={f}': dict(FACE_ROT[f], model=ref(name if a else f'{name}_strands'))
                                                    for a in (True, False) for f in ('north', 'east', 'south', 'west')}})
    item_model(name)
    register(name)


def barbed_wire(name):
    model(name, {'parent': 'minecraft:block/cross', 'render_type': 'minecraft:cutout', 'textures': {'cross': tex(name)}})
    w(A + f'blockstates/{name}.json', {'variants': {'': {'model': ref(name)}}})
    item_model(name, layer=tex(name))
    register(name)


def _glow(els):
    for e in els:
        for f in e['faces'].values():
            f['neoforge_data'] = {'block_light': 15, 'sky_light': 15}
    return els


def lamps():
    for lit in (True, False):
        T = {'particle': tex('rusted_flange'), 'f': tex('rusted_flange'), 'b': tex('lamp_bulb_on' if lit else 'lamp_bulb_off')}
        f = '#f'
        bulb = [_el([6.5, 1, 6.5], [9.5, 6, 9.5], ALL6, '#b')]
        cage = [_el([5, 0, 5], [11, 1, 11], ALL6, f)]
        for x, z in ((5.5, 5.5), (10, 5.5), (5.5, 10), (10, 10)):
            cage.append(_el([x, 1, z], [x + 0.5, 7.5, z + 0.5], ALL6, f))
        for y in (3.5, 7):
            cage += [_el([5.5, y, 5.5], [10.5, y + 0.5, 6], ALL6, f), _el([5.5, y, 10], [10.5, y + 0.5, 10.5], ALL6, f),
                     _el([5.5, y, 6], [6, y + 0.5, 10], ALL6, f), _el([10, y, 6], [10.5, y + 0.5, 10], ALL6, f)]
        cage += [_el([7.75, 7, 6], [8.25, 7.5, 10], ALL6, f), _el([6, 7, 7.75], [10, 7.5, 8.25], ALL6, f)]
        tex_model(f'caged_lamp{"" if lit else "_off"}', T, cage + (_glow(bulb) if lit else bulb))
        # the hanging bulb: canopy, cord, socket, bulb, small cage
        hang = [_el([7, 15.5, 7], [9, 16, 9], ALL6, f), _el([7.75, 10.5, 7.75], [8.25, 15.5, 8.25], ALL6, f),
                _el([7, 9, 7], [9, 10.5, 9], ALL6, f)]
        for x, z in ((6, 6), (9.5, 6), (6, 9.5), (9.5, 9.5)):
            hang.append(_el([x, 3.5, z], [x + 0.5, 9, z + 0.5], ALL6, f))
        hang += [_el([6, 3.5, 6], [10, 4, 6.5], ALL6, f), _el([6, 3.5, 9.5], [10, 4, 10], ALL6, f),
                 _el([6, 3.5, 6.5], [6.5, 4, 9.5], ALL6, f), _el([9.5, 3.5, 6.5], [10, 4, 9.5], ALL6, f)]
        hb = [_el([6.75, 4.5, 6.75], [9.25, 9, 9.25], ALL6, '#b')]
        tex_model(f'hanging_bulb{"" if lit else "_off"}', T, hang + (_glow(hb) if lit else hb))
    w(A + 'blockstates/caged_lamp.json', {'variants': {f'facing={fc},lit={str(lit).lower()}': dict(rot, model=ref('caged_lamp' if lit else 'caged_lamp_off'))
                                                       for fc, rot in UP_ROT.items() for lit in (True, False)}})
    item_model('caged_lamp')
    register('caged_lamp')
    w(A + 'blockstates/hanging_bulb.json', {'variants': {f'lit={str(lit).lower()}': {'model': ref('hanging_bulb' if lit else 'hanging_bulb_off')}
                                                         for lit in (True, False)}})
    item_model('hanging_bulb')
    register('hanging_bulb')


full('weathered_concrete', turn=False); stairs('weathered_concrete'); slab('weathered_concrete'); wall('weathered_concrete')
bund_wall('bund_wall')
full('hazard_plating', turn=False); stairs('hazard_plating'); slab('hazard_plating')
plate('hazard_plate', 'hazard_plating')
chain_link('chain_link_fence')
barbed_wire('barbed_wire')
barbed_topper('barbed_wire_topper')
lamps()


def chain_link_gate(name):
    """
    Two chain-link leaves on steel frames between posts, built like vanilla's gate models (facing south, so the
    gate runs across x) and turned by vanilla's gate blockstate layout. Open, the leaves swing out to the south
    side. The mesh is a two-sided cutout plane; in a wall the gate stays full height.
    """
    T = {'particle': tex('chain_link'), 'm': tex('chain_link'), 'g': tex('rusted_girder')}
    g, m = '#g', '#m'
    posts = [_el([0, 0, 7], [2, 16, 9], ALL6, g), _el([14, 0, 7], [16, 16, 9], ALL6, g)]

    def leaf_closed(x1, x2):
        return [_el([x1, 1, 7.5], [x1 + 1, 15, 8.5], ALL6, g), _el([x2 - 1, 1, 7.5], [x2, 15, 8.5], ALL6, g),
                _el([x1 + 1, 14, 7.5], [x2 - 1, 15, 8.5], ALL6, g), _el([x1 + 1, 1, 7.5], [x2 - 1, 2, 8.5], ALL6, g),
                _el([x1 + 1, 2, 8], [x2 - 1, 14, 8], ['north', 'south'], m)]

    def leaf_open(x):
        return [_el([x, 1, 8.5], [x + 1, 15, 9.5], ALL6, g), _el([x, 1, 13.5], [x + 1, 15, 14.5], ALL6, g),
                _el([x, 14, 9.5], [x + 1, 15, 13.5], ALL6, g), _el([x, 1, 9.5], [x + 1, 2, 13.5], ALL6, g),
                _el([x + 0.5, 2, 9.5], [x + 0.5, 14, 13.5], ['east', 'west'], m)]

    for suffix in ('', '_wall'):
        model(f'{name}{suffix}', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': T,
                                  'elements': posts + leaf_closed(2, 8) + leaf_closed(8, 14)})
        model(f'{name}{suffix}_open', {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': T,
                                       'elements': posts + leaf_open(1.5) + leaf_open(13.5)})
    state = json.load(open(MC + 'oak_fence_gate.json'))
    out = {'variants': {}}
    for key, entry in state['variants'].items():
        e = {k: v for k, v in entry.items() if k != 'uvlock'}
        e['model'] = e['model'].replace('minecraft:block/oak_fence_gate', ref(name))
        out['variants'][key] = e
    w(A + f'blockstates/{name}.json', out)
    item_model(name)
    register(name)
    GATES.append(name)


GATES = []
chain_link_gate('chain_link_gate')
lang[f'block.{NS}.chain_link_gate'] = 'Chain-Link Gate'
lang.update({
    f'block.{NS}.chain_link_fence': 'Chain-Link Fence',
    f'block.{NS}.caged_lamp': 'Caged Work Lamp',
    f'block.{NS}.barbed_wire': 'Coiled Barbed Wire',
})
item_model('boilermaker_wrench', layer=f'{NS}:item/boilermaker_wrench')

CLIMB = ['rusted_lattice_mast']
pipe('rusted_pipe')
pipe('rusted_pipe_valve', valve=True)
drums()
lattice_mast()
ladders()

# ------------------------------------------------------------------ Create pipes and pump (registered only with Create)
CREATE = []  # kept out of ALL: tags list them as optional entries, since they don't exist without Create


def rot_box(fr, to, d):
    """A box built facing north (its end at z 0) turned to face d, corners recomputed, so standalone pieces that
    no blockstate turns can still face each way. Faces keep vanilla's automatic UVs."""
    def p(x, y, z):
        return {'north': (x, y, z), 'south': (16 - x, y, 16 - z), 'east': (16 - z, y, x), 'west': (z, y, 16 - x),
                'up': (x, 16 - z, y), 'down': (x, z, 16 - y)}[d]
    a, b = p(*fr), p(*to)
    return [min(a[i], b[i]) for i in range(3)], [max(a[i], b[i]) for i in range(3)]


def create_pipes():
    T = {'particle': tex('rusted_fluid_pipe'), 'p': tex('rusted_fluid_pipe'), 'f': tex('rusted_flange'), 'rv': tex('rusted_rivet')}
    pref = 'create/'
    # the pipe: an 8 px core and an arm per connected side, with half a joint collar at the block edge
    tex_model(pref + 'pipe_core', T, els_of([([4, 4, 4], [12, 12, 12])], '#p'))
    tex_model(pref + 'pipe_arm', T, [_el([4, 4, 0], [12, 12, 4], ['east', 'west', 'up', 'down'], '#p'),
                                     _el([3, 3, 0], [13, 13, 1], ALL6, '#f')])
    parts = [{'apply': {'model': ref(pref + 'pipe_core')}}]
    for d, rot in FACE_ROT.items():
        parts.append({'when': {d: 'true'}, 'apply': dict(rot, model=ref(pref + 'pipe_arm'))})
    w(A + 'blockstates/rusted_fluid_pipe.json', {'multipart': parts})
    tex_model(pref + 'pipe_item', T, [_el([0, 4, 4], [16, 12, 12], ALL6, '#p'), _el([0, 3, 3], [1, 13, 13], ALL6, '#f'),
                                      _el([15, 3, 3], [16, 13, 13], ALL6, '#f'), _el([7, 3, 3], [9, 13, 13], ALL6, '#f')])
    item_model('rusted_fluid_pipe', parent=ref(pref + 'pipe_item'))
    # pieces the model wrapper adds where Create says: a bolted flange (rim), a drain collar, a junction box
    for d in FACE_ROT:
        rim = [([2, 2, 0], [14, 14, 2], '#f')] + [([x, y, 2], [x + 1, y + 1, 2.5], '#rv') for x in (3, 12) for y in (3, 12)]
        drain = [([1, 1, 0], [15, 15, 1], '#f'), ([3, 3, 1], [13, 13, 3], '#f')] + [([x, y, 1], [x + 1, y + 1, 1.5], '#rv') for x in (1.5, 13.5) for y in (1.5, 13.5)]
        for name, boxes in (('pipe_rim_', rim), ('pipe_drain_', drain)):
            tex_model(pref + name + d, T, [_el(*rot_box(fr, to, d), ALL6, t) for fr, to, t in boxes])
    tex_model(pref + 'pipe_junction', T, els_of([([3, 3, 3], [13, 13, 13])], '#f')
              + [_el([x, y, z], [x + 1, y + 1, z + 1], ALL6, '#rv') for x in (2.5, 12.5) for y in (2.5, 12.5) for z in (2.5, 12.5)])

    # sight glass: a straight length (built along z) with a worn glass window between two frame rings
    TG = dict(T, g=tex('rusted_pipe_glass'))
    glass = two_sided_box([4.25, 4.25, 4], [11.75, 11.75, 12], '#g')
    for e in glass:
        for f in e['faces'].values():
            f.pop('cullface', None)
    els = [_el([4, 4, 0], [12, 12, 3], ['east', 'west', 'up', 'down'], '#p'), _el([4, 4, 13], [12, 12, 16], ['east', 'west', 'up', 'down'], '#p'),
           _el([3, 3, 0], [13, 13, 1], ALL6, '#f'), _el([3, 3, 15], [13, 13, 16], ALL6, '#f'),
           _el([3, 3, 3], [13, 13, 4], ALL6, '#f'), _el([3, 3, 12], [13, 13, 13], ALL6, '#f')]
    els += [_el([x, y, 4], [x + 1, y + 1, 12], ALL6, '#rv') for x in (3, 12) for y in (3, 12)]  # frame bars
    tex_model(pref + 'glass_pipe', TG, els + glass, {'render_type': 'minecraft:translucent'})
    axis_rot = {'z': {}, 'x': {'y': 90}, 'y': {'x': 90}}
    w(A + 'blockstates/rusted_glass_fluid_pipe.json', {'variants': {
        f'alt={alt},axis={a}': dict(r, model=ref(pref + 'glass_pipe')) for a, r in axis_rot.items() for alt in ('false', 'true')}})

    # concrete-encased: a block of weathered concrete with a flanged pipe mouth on each side the pipe leaves by
    TC = dict(T, particle=tex('weathered_concrete'), c=tex('weathered_concrete'))
    tex_model(pref + 'encased_pipe', TC, [{'from': [0, 0, 0], 'to': [16, 16, 16],
                                           'faces': {d: {'texture': '#c', 'cullface': d} for d in ALL6}}])
    tex_model(pref + 'encased_mouth', TC, [_el([3, 3, -0.5], [13, 13, 0], ALL6, '#f'), _el([4.5, 4.5, -0.75], [11.5, 11.5, -0.5], ALL6, '#p')]
              + [_el([x, y, -0.75], [x + 1, y + 1, -0.5], ALL6, '#rv') for x in (3.5, 11.5) for y in (3.5, 11.5)])
    parts = [{'apply': {'model': ref(pref + 'encased_pipe')}}]
    for d, rot in FACE_ROT.items():
        parts.append({'when': {d: 'true'}, 'apply': dict(rot, model=ref(pref + 'encased_mouth'))})
    w(A + 'blockstates/concrete_encased_fluid_pipe.json', {'multipart': parts})

    # pump (built facing up): two bolted end plates; Create draws its turning cog between them
    TP = dict(T, particle=tex('rusted_flange'), c=tex('rusted_pump_cog'))
    pump = [_el([2, 0, 2], [14, 3, 14], ALL6, '#f'), _el([2, 13, 2], [14, 16, 14], ALL6, '#f'),
            _el([5, 3, 5], [11, 13, 11], ALL6, '#p')]
    pump += [_el([x, y, z], [x + 1, y + 0.5, z + 1], ALL6, '#rv') for x in (2.5, 12.5) for z in (2.5, 12.5) for y in (3, 12.5)]
    tex_model(pref + 'pump', TP, pump)
    w(A + 'blockstates/rusted_mechanical_pump.json', {'variants': {
        f'facing={d}': dict(r, model=ref(pref + 'pump')) for d, r in UP_ROT.items()}})
    # the item shows a cog of our own between the plates (pump lying along x)
    item = [_el([0, 2, 2], [3, 14, 14], ALL6, '#f'), _el([13, 2, 2], [16, 14, 14], ALL6, '#f'),
            _el([4, 2, 4], [12, 14, 12], ALL6, '#c'), _el([4, 4, 2], [12, 12, 14], ALL6, '#c'),
            _el([5, 0, 7], [11, 16, 9], ALL6, '#c'), _el([5, 7, 0], [11, 9, 16], ALL6, '#c')]
    tex_model(pref + 'pump_item', TP, item)
    item_model('rusted_mechanical_pump', parent=ref(pref + 'pump_item'))

    for name in ('rusted_fluid_pipe', 'rusted_mechanical_pump'):
        create_loot(name, f'{NS}:{name}')
    for name in ('rusted_glass_fluid_pipe', 'concrete_encased_fluid_pipe'):  # these give back the pipe
        create_loot(name, f'{NS}:rusted_fluid_pipe')
    CREATE.extend(['rusted_fluid_pipe', 'rusted_glass_fluid_pipe', 'concrete_encased_fluid_pipe', 'rusted_mechanical_pump'])
    lang.update({
        f'block.{NS}.rusted_fluid_pipe': 'Rusted Fluid Pipe',
        f'block.{NS}.rusted_glass_fluid_pipe': 'Rusted Sight-Glass Pipe',
        f'block.{NS}.concrete_encased_fluid_pipe': 'Concrete-Encased Fluid Pipe',
        f'block.{NS}.rusted_mechanical_pump': 'Rusted Mechanical Pump',
    })


create_pipes()


def inline_pump():
    """Drill-style inline pump. Built with the flow up (FACING=up) and the drive shaft along z; the blockstate
    turns it to every facing and shaft pair (the shaft is always square to the flow)."""
    T = {'particle': tex('rusted_pump_housing'), 'h': tex('rusted_pump_housing'), 'f': tex('rusted_flange'), 'p': tex('rusted_fluid_pipe'),
         'rv': tex('rusted_rivet'), 'a': tex('rusted_pump_arrow'), 'c': tex('rusted_pump_cog')}
    els = [_el([3, 2, 4], [13, 14, 12], ALL6, '#h'), _el([2, 3, 4], [14, 13, 12], ALL6, '#h'),  # round-cornered housing
           _el([4, 4, 3], [12, 12, 13], ALL6, '#f'),  # cover bosses, front and back
           _el([5.5, 5.5, 2], [10.5, 10.5, 14], ALL6, '#f')]  # bearing hubs; Create's shaft shows past them
    for x in (1.5, 12):
        for y in (1.5, 12):
            els.append(_el([x, y, 5], [x + 2.5, y + 2.5, 11], ALL6, '#h'))  # bolt lugs
            for z1, z2 in ((4.5, 5), (11, 11.5)):
                els.append(_el([x + 0.75, y + 0.75, z1], [x + 1.75, y + 1.75, z2], ALL6, '#rv'))
    for y1, y2, r1, r2 in ((0, 2, 0, 1), (14, 16, 15, 16)):  # hose barbs out of the top and bottom, ribbed, with joint collars
        els += [_el([5, y1, 5], [11, y2, 11], ['north', 'south', 'east', 'west'], '#p'), _el([3, r1, 3], [13, r2, 13], ALL6, '#f')]
    els += [_el([4.5, 1.5, 4.5], [11.5, 2, 11.5], ALL6, '#f'), _el([4.5, 14, 4.5], [11.5, 14.5, 11.5], ALL6, '#f')]
    els += [_el([14, 4, 5], [14.25, 12, 11], ALL6, '#a'), _el([1.75, 4, 5], [2, 12, 11], ALL6, '#a')]  # flow arrows
    # two builds, shaft along z and shaft along x: turning about x then y can't reach every pair from just one
    def swap(e):
        return dict(e, **{'from': [e['from'][2], e['from'][1], e['from'][0]], 'to': [e['to'][2], e['to'][1], e['to'][0]]})
    builds = {'create/inline_pump': ((0, 0, 1), els), 'create/inline_pump_x': ((1, 0, 0), [swap(e) for e in els])}
    for name, (_, e) in builds.items():
        tex_model(name, T, e)
    tex_model('create/inline_pump_item', T, els + [_el([7, 7, 0], [9, 9, 16], ALL6, '#c')])
    item_model('rusted_inline_pump', parent=ref('create/inline_pump_item'))

    # vanilla turns a model about x, then about y; find the build and turn that put the flow and the shaft where they go
    def rx(v):
        return (v[0], v[2], -v[1])

    def ry(v):
        return (-v[2], v[1], v[0])

    def turned(v, x, y):
        for _ in range(x // 90):
            v = rx(v)
        for _ in range(y // 90):
            v = ry(v)
        return v
    dirs = {'up': (0, 1, 0), 'down': (0, -1, 0), 'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0), 'east': (1, 0, 0)}
    variants = {}
    for face, fv in dirs.items():
        for axis, i in (('x', 0), ('y', 1), ('z', 2)):
            if fv[i] != 0:
                continue
            found = [(name, x, y) for name, (sv, _) in builds.items() for x in (0, 90, 180, 270) for y in (0, 90, 180, 270)
                     if turned((0, 1, 0), x, y) == fv and turned(sv, x, y)[i] != 0]
            name, x, y = found[0]
            e = {'model': ref(name)}
            if x:
                e['x'] = x
            if y:
                e['y'] = y
            variants[f'facing={face},shaft={axis}'] = e
    assert len(variants) == 12, variants
    # The other six facing x shaft pairs (shaft along the flow) are never placed, but a wrench that cycles block state
    # properties (or /setblock) can still produce them. Draw them as RustedInlinePumpBlock.shaftFor folds them, so they
    # never fall through to the missing-model cube.
    for face, fv in dirs.items():
        flow = 'xyz'[[i for i in range(3) if fv[i]][0]]
        folded = 'z' if flow in 'xy' else 'x'
        variants[f'facing={face},shaft={flow}'] = dict(variants[f'facing={face},shaft={folded}'])
    assert len(variants) == 18, variants
    w(A + 'blockstates/rusted_inline_pump.json', {'variants': variants})
    create_loot('rusted_inline_pump', f'{NS}:rusted_inline_pump')
    CREATE.append('rusted_inline_pump')
    lang[f'block.{NS}.rusted_inline_pump'] = 'Rusted Inline Pump'


inline_pump()


# ------------------------------------------------------------------ rusted casing (a block of its own; with Create it also encases)
def ct_layer(els):
    """The connected-texture frame layer for a casing model: each outer face (one with a cullface) again, flush, in
    rusted_casing_ct. The mod's CasingModel picks the frame tile per face from the neighbours."""
    out = []
    for e in els:
        faces = {d: {'texture': '#ct', 'cullface': f['cullface']} for d, f in e['faces'].items() if 'cullface' in f}
        if faces:
            out.append({'from': e['from'], 'to': e['to'], 'faces': faces})
    return out


CASING_TEX = {'particle': tex('riveted_rusted_plating'), 'c': tex('riveted_rusted_plating'), 'ct': tex('rusted_casing_ct')}
CASING_CUBE = {'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': {d: {'texture': '#c', 'cullface': d} for d in ALL6}}


def casing():
    """Riveted plating (the seamless sheet) with a connected angle-iron frame over it, as Create's casings connect."""
    tex_model('rusted_casing', CASING_TEX, [CASING_CUBE] + ct_layer([CASING_CUBE]), {'render_type': 'minecraft:cutout'})
    w(A + 'blockstates/rusted_casing.json', {'variants': {'': {'model': ref('rusted_casing')}}})
    item_model('rusted_casing')
    register('rusted_casing')

casing()
# salvaged steel: also a water wheel material with Create (create:water_wheel_planks; Create finds the spokes'
# texture from the "_planks" name: salvaged_steel_planks -> salvaged_steel_block)
full('salvaged_steel_planks', turn=False)
pillar('salvaged_steel_block', 'salvaged_steel_block', 'salvaged_steel_block_top')


# ------------------------------------------------------------------ 2.8: factory windows and tread plate
def window_pane(name):
    """A steel factory window that joins like a glass pane (vanilla's pane templates and layout). The glass is a big
    sheet, so a long run of windows reads as one glazed wall; translucent so the grime shows as grime."""
    for part in ('post', 'side', 'side_alt', 'noside', 'noside_alt'):
        model(f'{name}_{part}', {'parent': f'minecraft:block/template_glass_pane_{part}', 'render_type': 'minecraft:translucent',
                                 'textures': {'particle': tex(f'{name}_edge'), 'pane': tex(name), 'edge': tex(f'{name}_edge')}})
    state = json.load(open(MC + 'glass_pane.json'))
    w(A + f'blockstates/{name}.json', vary_state(state, 'minecraft:block/glass_pane', name, 1))
    item_model(name, layer=f'{NS}:item/{name}')
    register(name)


window_pane('steel_factory_window')
window_pane('broken_factory_window')
full('tread_plate', turn=False); stairs('tread_plate'); slab('tread_plate')


# ------------------------------------------------------------------ 2.9: steel door, hatches, manhole cover
def face_point(d, fr, to, s, t):
    """The point at (s, t) across a face (0..1 each, as its texture runs: s across, t down)."""
    x1, y1, z1 = fr
    x2, y2, z2 = to
    L = lambda a, b, f: a + (b - a) * f
    return {'north': (L(x2, x1, s), L(y2, y1, t), z1), 'south': (L(x1, x2, s), L(y2, y1, t), z2),
            'west': (x1, L(y2, y1, t), L(z1, z2, s)), 'east': (x2, L(y2, y1, t), L(z2, z1, s)),
            'up': (L(x1, x2, s), y2, L(z1, z2, t)), 'down': (L(x1, x2, s), y1, L(z2, z1, t))}[d]


NORMAL = {'north': (0, 0, -1), 'south': (0, 0, 1), 'west': (-1, 0, 0), 'east': (1, 0, 0), 'up': (0, 1, 0), 'down': (0, -1, 0)}


def on_face(e, d, u1, v1, u2, v2, out1, out2, t):
    """A box standing out of face d of element e over the texture rectangle u1..u2, v1..v2 (in the face's own
    texture pixels, whatever its UVs, flips and rotation), from out1 to out2 pixels proud of the face. Lets a 3D
    handle sit exactly where the texture draws it, on every door and hatch model vanilla turns and mirrors."""
    f = e['faces'][d]
    uv = f.get('uv') or auto_uv(d, e['from'], e['to'])
    rot = f.get('rotation', 0)
    pts = []
    for u, v in ((u1, v1), (u2, v2)):
        s_, t_ = (u - uv[0]) / (uv[2] - uv[0]), (v - uv[1]) / (uv[3] - uv[1])
        for _ in range(rot // 90):  # the texture turned clockwise on the face: undo it
            s_, t_ = t_, 1 - s_
        pts.append(face_point(d, e['from'], e['to'], s_, t_))
    n = NORMAL[d]
    lo = [min(pts[0][i], pts[1][i]) + n[i] * (out1 if n[i] > 0 else out2) for i in range(3)]
    hi = [max(pts[0][i], pts[1][i]) + n[i] * (out2 if n[i] > 0 else out1) for i in range(3)]
    return _el([round(v, 3) for v in lo], [round(v, 3) for v in hi], ALL6, t)


def big_faces(e):
    """The two faces of a door or hatch slab that carry the full 16x16 texture."""
    fr, to = e['from'], e['to']
    thin = min(range(3), key=lambda i: to[i] - fr[i])
    return [{0: 'west', 1: 'down', 2: 'north'}[thin], {0: 'east', 1: 'up', 2: 'south'}[thin]]


def steel_door(name):
    """A riveted steel door with a wired vision panel; vanilla's door models and layout, with a 3D lever handle on
    both faces of the bottom half, where the texture draws the escutcheon."""
    for part in ('bottom_left', 'bottom_left_open', 'bottom_right', 'bottom_right_open',
                 'top_left', 'top_left_open', 'top_right', 'top_right_open'):
        van = json.load(open(MC.replace('blockstates', 'models/block') + f'door_{part}.json'))
        els = [dict(e) for e in van['elements']]
        if part.startswith('bottom'):
            slab_el = els[0]
            for d in big_faces(slab_el):
                els.append(on_face(slab_el, d, 12, 1.5, 14, 3.5, 0, 0.75, '#h'))     # boss on the escutcheon
                els.append(on_face(slab_el, d, 8.5, 2, 13, 3, 0.75, 1.75, '#h'))     # the lever, toward the middle
        model(f'{name}_{part}', {'parent': 'minecraft:block/block', 'ambientocclusion': False, 'render_type': 'minecraft:cutout',
                                 'textures': {'particle': tex(f'{name}_bottom'), 'bottom': tex(f'{name}_bottom'), 'top': tex(f'{name}_top'),
                                              'h': tex('rusted_rivet')},
                                 'elements': els})
    state = json.load(open(MC + 'iron_door.json'))
    w(A + f'blockstates/{name}.json', vary_state(state, 'minecraft:block/iron_door', name, 1))
    item_model(name, layer=f'{NS}:item/{name}')
    register(name)
    # only the lower half drops the door
    w(D + f'loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'random_sequence': f'{NS}:blocks/{name}', 'pools': [{
        'rolls': 1, 'conditions': [{'condition': 'minecraft:survives_explosion'}],
        'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{name}', 'conditions': [
            {'condition': 'minecraft:block_state_property', 'block': f'{NS}:{name}', 'properties': {'half': 'lower'}}]}]}]})
    DOORS.append(name)


def hatch(name, texture, handle=False, cutout=False):
    """A trapdoor on vanilla's orientable layout (the texture turns with it, so hinge straps stay at the hinge: the
    texture's top edge is the hinge).
    A lifting handle stands out of both faces near the free edge when asked for."""
    for part in ('bottom', 'top', 'open'):
        van = json.load(open(MC.replace('blockstates', 'models/block') + f'template_orientable_trapdoor_{part}.json'))
        els = [dict(e) for e in van['elements']]
        if handle:
            e = els[0]
            for d in big_faces(e):
                els.append(on_face(e, d, 5.5, 12.5, 10.5, 13.5, 1, 2, '#h'))         # the bar, by the free edge
                for u in (5.5, 9.5):
                    els.append(on_face(e, d, u, 12.5, u + 1, 13.5, 0, 1, '#h'))      # its two feet
        m = {'parent': 'minecraft:block/thin_block', 'textures': {'particle': tex(texture), 'texture': tex(texture), 'h': tex('rusted_rivet')},
             'elements': els}
        if cutout:
            m['render_type'] = 'minecraft:cutout'
        model(f'{name}_{part}', m)
    state = json.load(open(MC + 'acacia_trapdoor.json'))
    w(A + f'blockstates/{name}.json', vary_state(state, 'minecraft:block/acacia_trapdoor', name, 1))
    item_model(name, parent=ref(f'{name}_bottom'))
    register(name)
    TRAPDOORS.append(name)


DOORS, TRAPDOORS = [], []
steel_door('rusted_steel_door')
hatch('rusted_hatch', 'rusted_hatch', handle=True)
hatch('rusted_grate_hatch', 'rusted_grate', cutout=True)
hatch('manhole_cover', 'manhole_cover')


# ------------------------------------------------------------------ 2.10: steel framing (base plate, bracing, purlin)
def clip_y(els, y1, y2):
    """Elements cut to y1..y2 (faces on the cut are left open; the block the piece continues into draws on)."""
    out = []
    for e in els:
        fr, to = list(e['from']), list(e['to'])
        lo, hi = max(fr[1], y1), min(to[1], y2)
        if hi <= lo:
            continue
        faces = {d: f for d, f in e['faces'].items() if not (d == 'down' and lo > fr[1]) and not (d == 'up' and hi < to[1])}
        fr[1], to[1] = lo, hi
        out.append({'from': fr, 'to': to, 'faces': faces})
    return out


def base_plate(name):
    """A concrete plinth with a chamfered top, a steel base plate on it held by four anchor bolts (nut, washer and a
    thread end), and the girder rising from the plate (a slice of the girder's own model, so it runs on seamlessly)."""
    T = {'particle': tex('weathered_concrete'), 'c': tex('weathered_concrete'), 'g': tex('rusted_girder'), 'rv': tex('rusted_rivet'),
         'f': tex('rusted_flange')}
    els = [{'from': [1, 0, 1], 'to': [15, 8, 15], 'faces': {d: dict({'texture': '#c'}, **({'cullface': 'down'} if d == 'down' else {})) for d in ALL6}},
           _el([1.5, 8, 1.5], [14.5, 9, 14.5], ALL6, '#c'),               # chamfer
           _el([0.5, 9, 0.5], [15.5, 10, 15.5], ALL6, '#f')]              # base plate
    for x, z in ((2, 2), (12.5, 2), (2, 12.5), (12.5, 12.5)):            # anchor bolts
        els += [_el([x - 0.25, 10, z - 0.25], [x + 1.75, 10.25, z + 1.75], ALL6, '#f'),  # washer
                _el([x, 10.25, z], [x + 1.5, 11.25, z + 1.5], ALL6, '#rv'),             # nut
                _el([x + 0.5, 11.25, z + 0.5], [x + 1, 12, z + 1], ALL6, '#rv')]        # thread end
    girder_els = clip_y(girder_model()['elements'], 10, 16)
    turned_els = _swap_xz(girder_els)
    for suffix, g in (('', girder_els), ('_turned', turned_els)):
        tex_model(name + suffix, T, els + g)
    w(A + f'blockstates/{name}.json', {'variants': {'turned=false': {'model': ref(name)}, 'turned=true': {'model': ref(name + '_turned')}}})
    item_model(name)
    register(name)


def bracing(name):
    """Angle-iron bracing, built facing north (plane z 6.5-9.5): each diagonal is an angle, one leg in the plane and
    one standing out of it, the two angles of an X back to back either side of a bolted centre gusset; gusset
    plates fill the corners, where the next bay's bracing carries on."""
    T = {'particle': tex('rusted_girder'), 'g': tex('rusted_girder'), 'f': tex('rusted_flange'), 'rv': tex('rusted_rivet')}
    half = 11.3

    def angle(sign, z_flat, z_leg):
        flat = _el([8 - half, 7, z_flat[0]], [8 + half, 9, z_flat[1]], ALL6, '#g')
        leg = _el([8 - half, 7, z_leg[0]], [8 + half, 7.75, z_leg[1]], ALL6, '#g')
        for e in (flat, leg):
            e['rotation'] = {'origin': [8, 8, 8], 'axis': 'z', 'angle': 45 * sign}
        return [flat, leg]
    plates = [_el([x, y, 7.25], [x + 4, y + 4, 8.75], ALL6, '#f') for x, y in ((0, 0), (12, 0), (0, 12), (12, 12))]
    gusset = [_el([5.5, 5.5, 7.25], [10.5, 10.5, 8.75], ALL6, '#f')]
    bolts = []
    for x, y in ((6.5, 7.5), (8.5, 7.5), (7.5, 6.5), (7.5, 8.5)):
        bolts += [_el([x, y, 6.25], [x + 1, y + 1, 6.5], ALL6, '#rv'), _el([x, y, 9.5], [x + 1, y + 1, 9.75], ALL6, '#rv')]
    corner_bolts = []
    for x, y in ((1, 1), (14, 1), (1, 14), (14, 14)):
        corner_bolts += [_el([x, y, 7], [x + 1, y + 1, 7.25], ALL6, '#rv'), _el([x, y, 8.75], [x + 1, y + 1, 9], ALL6, '#rv')]
    rising = angle(1, (6.5, 7.25), (5, 7.25))       # bottom-left to top-right, on the north side of the plates
    falling = angle(-1, (8.75, 9.5), (8.75, 11))    # the other way, on the south side
    looks = {'cross': rising + falling + gusset + bolts, 'rising': rising, 'falling': falling}
    for look, els in looks.items():
        tex_model(f'{name}_{look}', T, els + plates + corner_bolts)
    rots = {'z': {}, 'x': {'y': 90}, 'y': {'x': 90}}
    w(A + f'blockstates/{name}.json', {'variants': {f'axis={a},brace={b}': dict(r, model=ref(f'{name}_{b}')) for a, r in rots.items() for b in looks}})
    item_model(name, parent=ref(f'{name}_cross'))
    register(name)


def purlin(name):
    """A C-channel along X, opening toward +z (web z 5.5-7, flanges to z 10.5), top-flush or bottom-flush, bolt
    heads along the web; flipped turns the opening to -z. PurlinBlock's hitbox matches."""
    T = {'particle': tex('rusted_girder'), 'g': tex('rusted_girder'), 'rv': tex('rusted_rivet')}
    for low in (False, True):
        b = 0 if low else 10
        els = [_el([0, b, 5.5], [16, b + 6, 7], ALL6, '#g'), _el([0, b, 7], [16, b + 1, 10.5], ALL6, '#g'),
               _el([0, b + 5, 7], [16, b + 6, 10.5], ALL6, '#g'), _el([0, b + 1, 10], [16, b + 1.5, 10.5], ALL6, '#g'),  # lips
               _el([0, b + 4.5, 10], [16, b + 5, 10.5], ALL6, '#g')]
        for x in (3.5, 11.5):
            els += [_el([x, b + 2.5, 5.25], [x + 1, b + 3.5, 5.5], ALL6, '#rv'), _el([x, b + 2.5, 7], [x + 1, b + 3.5, 7.25], ALL6, '#rv')]
        flipped = [{'from': [e['from'][0], e['from'][1], 16 - e['to'][2]], 'to': [e['to'][0], e['to'][1], 16 - e['from'][2]],
                    'faces': {({'north': 'south', 'south': 'north'}).get(d, d): f for d, f in e['faces'].items()}} for e in els]
        h = 'low' if low else 'high'
        tex_model(f'{name}_{h}', T, els)
        tex_model(f'{name}_{h}_flipped', T, flipped)
    variants = {}
    for axis, rot in (('x', {}), ('z', {'y': 90})):
        for low in ('false', 'true'):
            for fl in ('false', 'true'):
                m = f'{name}_{"low" if low == "true" else "high"}' + ('_flipped' if fl == 'true' else '')
                variants[f'axis={axis},flipped={fl},low={low}'] = dict(rot, model=ref(m))
    w(A + f'blockstates/{name}.json', {'variants': variants})
    item_model(name, parent=ref(f'{name}_high'))
    register(name)


base_plate('girder_base_plate')
bracing('rusted_bracing')
purlin('rusted_purlin')


# ------------------------------------------------------------------ 2.11: burning barrel
def burning_barrel(name):
    """The drum's body with the lid cut away: the rim round the top, charred walls inside down to a bed of embers
    5 px below the rim, and vanilla's animated fire rising out of it on two crossed planes (lit only), glowing."""
    for lit in (True, False):
        side = tex('burning_barrel_side' if lit else 'burning_barrel_side_off')
        T = {'particle': side, 's': side, 'i': tex('burning_barrel_inside'),
             'b': tex('burning_barrel_embers' if lit else 'burning_barrel_ash'), 'fire': 'minecraft:block/fire_0'}
        sides = ['north', 'south', 'east', 'west', 'down']
        els = [_el([3, 0, 2], [13, 15, 14], sides, '#s'), _el([2, 0, 3], [14, 15, 13], sides, '#s')]
        for y in (4, 10):  # rolling hoops, textured from a band of the side clear of the air holes
            # (side faces only: the hoops are solid boxes, and their tops would lid the barrel over)
            for e in (_el([2.5, y, 1.5], [13.5, y + 1, 14.5], ['north', 'south', 'east', 'west'], '#s'),
                      _el([1.5, y, 2.5], [14.5, y + 1, 13.5], ['north', 'south', 'east', 'west'], '#s')):
                for f in e['faces'].values():
                    f['uv'] = [0, 6, 16, 7]
                els.append(e)
        # the rim, a full block high like the drum's lid rim (the hitbox is a full block)
        rim = [_el([3, 15, 2], [13, 16, 3], ALL6, '#s'), _el([3, 15, 13], [13, 16, 14], ALL6, '#s'),
               _el([2, 15, 3], [3, 16, 13], ALL6, '#s'), _el([13, 15, 3], [14, 16, 13], ALL6, '#s')]
        for e in rim:
            for f in e['faces'].values():
                f['uv'] = [0, 1, 16, 2]  # sooty band near the top, no air holes
        els += rim
        # inside walls, facing in, from the bed up to the rim
        els += [_el([3, 10, 3], [13, 15, 3], ['south'], '#i'), _el([3, 10, 13], [13, 15, 13], ['north'], '#i'),
                _el([3, 10, 3], [3, 15, 13], ['east'], '#i'), _el([13, 10, 3], [13, 15, 13], ['west'], '#i')]
        bed = _el([3, 10, 3], [13, 10.5, 13], ['up'], '#b')
        els.append(_glow([bed])[0] if lit else bed)
        if lit:
            fire = []
            for ang in (45, -45):
                e = {'from': [1.5, 10, 8], 'to': [14.5, 24, 8], 'shade': False,
                     'rotation': {'origin': [8, 8, 8], 'axis': 'y', 'angle': ang, 'rescale': False},
                     'faces': {'north': {'texture': '#fire', 'uv': [0, 0, 16, 16]}, 'south': {'texture': '#fire', 'uv': [0, 0, 16, 16]}}}
                fire.append(e)
            els += _glow(fire)
        tex_model(name + ('' if lit else '_off'), T, els, {'render_type': 'minecraft:cutout'})
    w(A + f'blockstates/{name}.json', {'variants': {'lit=true': {'model': ref(name)}, 'lit=false': {'model': ref(name + '_off')}}})
    item_model(name)
    register(name)


burning_barrel('burning_barrel')


# ------------------------------------------------------------------ 2.12: crates and shipping containers
# Like the rebar concrete, every face of a crate or a container wall is its own multipart piece drawn from an
# 8-entry list, so each block shows its own mix of damage, a different one from block to block. Faces are built
# straight in block space (FACE_DEF: a across the face, b up it or along z, t depth into the block).
def fel(d, a1, a2, b1, b2, t1, t2, faces, t, uvrot=0, rot=None, cull=True):
    """A box on face d, a1..a2 across, b1..b2 up, t1..t2 deep (negative t stands proud). faces: 'out', 'in',
    'a-', 'a+', 'b-', 'b+'. uvrot turns the texture on the out/in faces (90 runs wood grain up the face)."""
    p = 0 if d in ('north', 'west', 'down') else 16
    lo, hi = _box(d, p, a1, a2, b1, b2, t1, t2)
    n, s_, ia, ib = FACE_DEF[d]
    names = {'out': d, 'in': OPP[d], 'a-': DIR_OF[(ia, -1)], 'a+': DIR_OF[(ia, 1)], 'b-': DIR_OF[(ib, -1)], 'b+': DIR_OF[(ib, 1)]}
    out = {}
    for f in faces:
        face = {'texture': t}
        if cull:
            face['cullface'] = d
        if uvrot and f in ('out', 'in'):
            face['rotation'] = uvrot
        out[names[f]] = face
    e = {'from': [round(v, 3) for v in lo], 'to': [round(v, 3) for v in hi], 'faces': out}
    if rot:
        e['rotation'] = rot
    return e


def face_xyz(d, a, b, t):
    p = 0 if d in ('north', 'west', 'down') else 16
    lo, _ = _box(d, p, a, a, b, b, t, t)
    return lo


AXIS_NAME = 'xyz'


def tilt(d, axis_i, origin_abt, probe_abt, want_i, want_sign, deg=22.5):
    """An element rotation (22.5 or 45 degrees) about world axis axis_i through the face point origin_abt, signed so
    the face point probe_abt moves the way asked along world axis want_i (MC turns elements right-handed, like the
    preview renderer). Outward from face d is FACE_DEF's sign along its normal axis."""
    o = face_xyz(d, *origin_abt)
    q = face_xyz(d, *probe_abt)
    for ang in (deg, -deg):
        a = math.radians(ang)
        c, s_ = math.cos(a), math.sin(a)
        v = [q[i] - o[i] for i in range(3)]
        x, y, z = v
        if axis_i == 0:
            v = [x, y * c - z * s_, y * s_ + z * c]
        elif axis_i == 1:
            v = [x * c + z * s_, y, -x * s_ + z * c]
        else:
            v = [x * c - y * s_, x * s_ + y * c, z]
        moved = o[want_i] + v[want_i] - q[want_i]
        if moved * want_sign > 0:
            return {'origin': [round(v_, 3) for v_ in o], 'axis': AXIS_NAME[axis_i], 'angle': ang, 'rescale': False}
    raise AssertionError('no tilt')


SLATS = [(2.5, 5.5), (6.5, 9.5), (10.5, 13.5)]


def crate_face(d, look, kind):
    """One face of a crate: a frame of boards (or angle iron) flush with the block, recessed slats (or a sheet
    panel, or mesh) behind it, and the dark, straw-packed inside showing through any gap."""
    n, sgn, ia, ib = FACE_DEF[d]
    els = []
    steel = kind in ('steel', 'mesh')
    # the frame: boards along a at the b edges, boards up b at the a edges (grain turned to run along them)
    els += [fel(d, 0, 16, 0, 2.5, 0, 1.5, ['out', 'b+'], '#f'), fel(d, 0, 16, 13.5, 16, 0, 1.5, ['out', 'b-'], '#f'),
            fel(d, 0, 2.5, 2.5, 13.5, 0, 1.5, ['out', 'a+'], '#f', uvrot=0 if steel else 90),
            fel(d, 13.5, 16, 2.5, 13.5, 0, 1.5, ['out', 'a-'], '#f', uvrot=0 if steel else 90)]
    if kind == 'mesh':
        if look != 'missing':
            mesh = '#m' if look == 'intact' else '#mt'
            els.append(fel(d, 2.5, 13.5, 2.5, 13.5, 0.75, 0.75, ['out', 'in'], mesh, cull=False))
        return els
    # the cavity behind: side walls and the back, dark and packed with straw
    els += [fel(d, 2.5, 13.5, 2.5, 2.5, 1.5, 3.5, ['b+'], '#k'), fel(d, 2.5, 13.5, 13.5, 13.5, 1.5, 3.5, ['b-'], '#k'),
            fel(d, 2.5, 2.5, 2.5, 13.5, 1.5, 3.5, ['a+'], '#k'), fel(d, 13.5, 13.5, 2.5, 13.5, 1.5, 3.5, ['a-'], '#k'),
            fel(d, 2.5, 13.5, 2.5, 13.5, 3.5, 3.5, ['out'], '#k')]
    if kind == 'steel':
        A1, A2, B1, B2 = 2.5, 13.5, 2.5, 13.5
        if look in ('intact', 'patched'):
            els.append(fel(d, A1, A2, B1, B2, 1, 1.5, ['out'], '#p'))
        elif look == 'dent':  # pushed in: a ring at the panel's depth, the middle 1.5 px further in, with its slopes
            els += [fel(d, A1, A2, B1, 5, 1, 1.5, ['out'], '#p'), fel(d, A1, A2, 11, B2, 1, 1.5, ['out'], '#p'),
                    fel(d, A1, 5, 5, 11, 1, 1.5, ['out'], '#p'), fel(d, 11, A2, 5, 11, 1, 1.5, ['out'], '#p'),
                    fel(d, 5, 11, 5, 11, 2.5, 3, ['out'], '#p'),
                    fel(d, 5, 11, 5, 5, 1, 2.5, ['b+'], '#p'), fel(d, 5, 11, 11, 11, 1, 2.5, ['b-'], '#p'),
                    fel(d, 5, 5, 5, 11, 1, 2.5, ['a+'], '#p'), fel(d, 11, 11, 5, 11, 1, 2.5, ['a-'], '#p')]
        elif look == 'hole':  # rusted through: ragged edges of rust round a hole, a flap of it peeled out
            els += [fel(d, A1, A2, B1, 4.5, 1, 1.5, ['out', 'b+'], '#p'), fel(d, A1, A2, 10.5, B2, 1, 1.5, ['out', 'b-'], '#p'),
                    fel(d, A1, 5, 4.5, 10.5, 1, 1.5, ['out', 'a+'], '#p'), fel(d, 11.5, A2, 4.5, 10.5, 1, 1.5, ['out', 'a-'], '#p'),
                    fel(d, 5, 7, 4.5, 6, 1, 1.5, ['out', 'b+', 'a+'], '#r'), fel(d, 9.5, 11.5, 9, 10.5, 1, 1.5, ['out', 'b-', 'a-'], '#r')]
            els.append(fel(d, 6, 10, 4.5, 8, 1, 1.5, ['out', 'in', 'a-', 'a+', 'b+'], '#r',
                           rot=tilt(d, ia, (8, 4.5, 1), (8, 8, 1), n, sgn, 45)))  # hinged at the hole's bottom edge
        if look == 'patched':  # a riveted patch plate over an old hole
            els.append(fel(d, 4, 10.5, 5.5, 11, 0.5, 1, ['out', 'a-', 'a+', 'b-', 'b+'], '#f'))
            els += [fel(d, a, a + 0.75, b, b + 0.75, 0.25, 0.5, ['out', 'a-', 'a+', 'b-', 'b+'], '#rv') for a in (4.5, 9.25) for b in (6, 9.75)]
        return els
    # wooden slats
    gone = {'gap0': {0}, 'gap1': {1}, 'gap2': {2}, 'gap01': {0, 1}}.get(look, set())
    for i, (b1, b2) in enumerate(SLATS):
        if i in gone:
            continue
        if look == 'broken1' and i == 1:
            # snapped: the left half stays nailed, the right half hangs from its last nail
            els.append(fel(d, 2.5, 7.5, b1, b2, 1, 2, ['out', 'b-', 'b+', 'a+'], '#s'))
            els.append(fel(d, 7.5, 8.5, b1 + 1, b2, 1, 2, ['out', 'b-', 'b+', 'a+'], '#s'))  # splintered end
            els.append(fel(d, 9.5, 13.5, b1, b2, 1, 2, ['out', 'b-', 'b+', 'a-'], '#s',
                           rot=tilt(d, n, (13.5, b2, 1.5), (9.5, b2, 1.5), ib, -1)))
            continue
        if look == 'sprung2' and i == 2:
            # one nail pulled: the slat's left end has sprung out of the face
            els.append(fel(d, 2.5, 13.5, b1, b2, 1, 2, ['out', 'in', 'b-', 'b+', 'a-'], '#s',
                           rot=tilt(d, ib, (13, b1, 1.5), (2.5, b1, 1.5), n, sgn)))
            continue
        els.append(fel(d, 2.5, 13.5, b1, b2, 1, 2, ['out', 'b-', 'b+'], '#s'))
    return els


CRATES = {  # name: (kind, frame, slats or panel, looks)
    'weathered_wooden_crate': ('wood', 'crate_wood_frame', 'crate_wood',
                               ['intact', 'intact', 'gap1', 'intact', 'sprung2', 'intact', 'broken1', 'intact']),
    'rotting_wooden_crate': ('wood', 'crate_wood_rotten_frame', 'crate_wood_rotten',
                             ['gap0', 'broken1', 'gap01', 'intact', 'sprung2', 'gap2', 'broken1', 'gap1']),
    'rusted_steel_crate': ('steel', 'steel_crate_frame', 'steel_crate_panel',
                           ['intact', 'dent', 'intact', 'hole', 'patched', 'intact', 'dent', 'hole']),
    'wire_mesh_crate': ('mesh', 'steel_crate_frame', 'crate_mesh',
                        ['intact', 'intact', 'torn', 'intact', 'missing', 'torn', 'intact', 'intact']),
}


def crate(name):
    kind, frame, panel, looks = CRATES[name]
    T = {'particle': tex(panel), 'f': tex(frame), 's': tex(panel), 'p': tex(panel), 'k': tex('crate_straw'),
         'r': tex('steel_crate_rust'), 'rv': tex('rusted_rivet'), 'm': tex('crate_mesh'), 'mt': tex('crate_mesh_torn'),
         'w': tex('crate_wood')}
    extra = {'render_type': 'minecraft:cutout'}
    parts = []
    for i, d in enumerate(ALL6):
        if kind == 'mesh' and d == 'down':
            # a cage crate stands on a wooden pallet deck
            deck = [fel('down', 0, 16, 0, 16, 0, 1.5, ['out'], '#w')] + [fel('down', 0, 16, z, z + 3, 1.5, 2.5, ['in'], '#w', cull=False)
                                                                        for z in (1, 6.5, 12)]
            tex_model(f'{name}_down_intact', T, deck, extra)
            parts.append({'apply': {'model': ref(f'{name}_down_intact')}})
            continue
        for look in set(looks):
            tex_model(f'{name}_{d}_{look}', T, crate_face(d, look, kind), extra)
        entries = []
        for k, look in enumerate(pick(looks, i)):
            e = {'model': ref(f'{name}_{d}_{look}')}
            if d in ('up', 'down') and k % 2:
                e['y'] = 90  # turn the lid's slats the other way on some crates
            entries.append(e)
        parts.append({'apply': entries})
    w(A + f'blockstates/{name}.json', {'multipart': parts})
    inv = []
    for d in ALL6:
        if kind == 'mesh' and d == 'down':
            inv += [fel('down', 0, 16, 0, 16, 0, 1.5, ['out'], '#w')]
        else:
            inv += crate_face(d, 'intact', kind)
    tex_model(f'{name}_inventory', T, inv, extra)
    item_model(name, parent=ref(f'{name}_inventory'))
    register(name)
    if kind == 'wood':
        AXE.append(name)


AXE = []
for c in CRATES:
    crate(c)


def container_face(d, look):
    """A container wall face: the corrugated sheet flush with the block and the connected frame layer over it; a
    rust hole through to the dark inside with a flap peeled out, or a riveted patch plate."""
    n, sgn, ia, ib = FACE_DEF[d]
    els = []
    if look == 'hole':
        els += [fel(d, 0, 16, 0, 4, 0, 0, ['out'], '#w'), fel(d, 0, 16, 10, 16, 0, 0, ['out'], '#w'),
                fel(d, 0, 5, 4, 10, 0, 0, ['out'], '#w'), fel(d, 11, 16, 4, 10, 0, 0, ['out'], '#w'),
                fel(d, 5, 11, 4, 4, 0, 2, ['b+'], '#r'), fel(d, 5, 11, 10, 10, 0, 2, ['b-'], '#r'),
                fel(d, 5, 5, 4, 10, 0, 2, ['a+'], '#r'), fel(d, 11, 11, 4, 10, 0, 2, ['a-'], '#r'),
                fel(d, 5, 11, 4, 10, 2, 2, ['out'], '#i'),
                fel(d, 5, 7, 8.5, 10, 0, 0.5, ['out', 'b-', 'a+'], '#r'), fel(d, 9, 11, 4, 5, 0, 0.5, ['out', 'b+', 'a-'], '#r')]
        els.append(fel(d, 6, 10.5, 4, 7.5, 0, 0.5, ['out', 'in', 'a-', 'a+', 'b+'], '#r', rot=tilt(d, ia, (8, 4, 0), (8, 7.5, 0), n, sgn, 45)))
    else:
        els.append(fel(d, 0, 16, 0, 16, 0, 0, ['out'], '#w'))
    if look == 'patch':
        els.append(fel(d, 4, 11, 5, 11, -0.5, 0, ['out', 'a-', 'a+', 'b-', 'b+'], '#pt'))
        els += [fel(d, a, a + 0.75, b, b + 0.75, -0.75, -0.5, ['out', 'a-', 'a+', 'b-', 'b+'], '#rv') for a in (4.5, 9.75) for b in (5.5, 9.75)]
    els.append(fel(d, 0, 16, 0, 16, 0, 0, ['out'], '#ct'))  # the frame layer (ContainerModel picks its tile)
    return els


def container_textures(finish):
    return {'particle': tex(f'{finish}_container'), 'w': tex(f'{finish}_container'), 'ct': tex(f'{finish}_container_ct'),
            'd': tex(f'{finish}_container_door'), 'r': tex('steel_crate_rust'), 'i': tex('container_interior'),
            'pt': tex('rusted_flange'), 'rv': tex('rusted_rivet'), 'g': tex('rusted_flange'), 'h': tex('rusted_rivet')}


CONTAINER_LOOKS = ['plain', 'plain', 'hole', 'plain', 'patch', 'plain', 'plain', 'plain']


def container_wall(finish):
    name = f'{finish}_container_wall'
    T = container_textures(finish)
    CUT = {'render_type': 'minecraft:cutout'}
    parts = []
    for i, d in enumerate(ALL6):
        for look in set(CONTAINER_LOOKS):
            tex_model(f'{name}_{d}_{look}', T, container_face(d, look), CUT)
        parts.append({'apply': [{'model': ref(f'{name}_{d}_{lk}')} for lk in pick(CONTAINER_LOOKS, i)]})
    w(A + f'blockstates/{name}.json', {'multipart': parts})
    tex_model(f'{name}_inventory', T, [e for d in ALL6 for e in container_face(d, 'plain')], CUT)
    item_model(name, parent=ref(f'{name}_inventory'))
    register(name)
    CONTAINERS.append(name)


def container_doors(finish):
    """A container door leaf, built facing north: the leaf on the front, two locking rods standing proud of it with
    guide brackets, wall on the other faces. At the bottom of a stack of door blocks the rods get their handles and
    cam keepers, at the top their upper keepers (ContainerDoorsBlock works out TOP and BOTTOM)."""
    name = f'{finish}_container_doors'
    T = container_textures(finish)
    CUT = {'render_type': 'minecraft:cutout'}
    front = [fel('north', 0, 16, 0, 16, 0, 0, ['out'], '#d'), fel('north', 0, 16, 0, 16, 0, 0, ['out'], '#ct')]
    rods = []
    for x in (4, 10):  # rod centres, in the face's own a (across) coordinate
        rods.append(fel('north', x, x + 1.25, 0, 16, -1.25, 0, ['out', 'a-', 'a+'], '#g', cull=False))
        for y in (4, 12):
            rods.append(fel('north', x - 0.5, x + 1.75, y, y + 1, -1.5, 0, ['out', 'a-', 'a+', 'b-', 'b+'], '#g', cull=False))
    others = [e for d in ALL6 if d != 'north' for e in container_face(d, 'plain')]
    tex_model(name, T, front + rods + others, CUT)
    bottom = []
    for x in (4, 10):
        bottom.append(fel('north', x - 0.75, x + 2, 0.5, 2.5, -2, 0, ['out', 'a-', 'a+', 'b-', 'b+'], '#g', cull=False))   # cam keeper
        bottom.append(fel('north', x + 1.25, x + 4.5, 6.5, 7.5, -2.25, -1.25, ['out', 'a-', 'a+', 'b-', 'b+'], '#h', cull=False))  # handle
        bottom.append(fel('north', x + 3.5, x + 4.75, 5.5, 8.5, -1.25, 0, ['out', 'a-', 'a+', 'b-', 'b+'], '#g', cull=False))  # its catch
    top = [fel('north', x - 0.75, x + 2, 13.5, 15.5, -2, 0, ['out', 'a-', 'a+', 'b-', 'b+'], '#g', cull=False) for x in (4, 10)]
    tex_model(f'{name}_bottom', T, bottom)
    tex_model(f'{name}_top', T, top)
    parts = []
    for f in ('north', 'east', 'south', 'west'):
        rot = FACE_ROT[f]
        parts.append({'when': {'facing': f}, 'apply': dict(rot, model=ref(name))})
        parts.append({'when': {'facing': f, 'bottom': 'true'}, 'apply': dict(rot, model=ref(f'{name}_bottom'))})
        parts.append({'when': {'facing': f, 'top': 'true'}, 'apply': dict(rot, model=ref(f'{name}_top'))})
    w(A + f'blockstates/{name}.json', {'multipart': parts})
    tex_model(f'{name}_inventory', T, front + rods + others + bottom + top, CUT)
    item_model(name, parent=ref(f'{name}_inventory'))
    register(name)
    CONTAINERS.append(name)


CONTAINERS = []
for finish in ('red', 'blue', 'green', 'bare'):
    container_wall(finish)
    container_doors(finish)

# ------------------------------------------------------------------ 2.13: painted plating, rust-through, brick, firebrick, breeze block
PAINTED = ['red_oxide_plating', 'olive_drab_plating', 'industrial_blue_plating']
for b in PAINTED + ['sooty_brick', 'firebrick', 'breeze_block']:
    full(b, turn=False); stairs(b); slab(b); wall(b)
full('rust_through_plating', cutout=True)


def screen_mask():
    """Which pixels of the 16x16 face are concrete: four cast cells, each with a quatrefoil opening (a diamond
    and a circle together) through the whole block."""
    solid = [[True] * 16 for _ in range(16)]
    for y in range(16):
        for x in range(16):
            lx, ly = x % 8 - 3.5, y % 8 - 3.5
            if abs(lx) + abs(ly) < 3.2 or lx * lx + ly * ly < 6.2:
                solid[y][x] = False
    return solid


def screen_block(name):
    """The breeze screen block, built with its openings along z: the solid pixels of the face, merged into
    rectangles, each run straight through the block. The front and back carry the face texture, the walls of
    the openings the inner one; faces on the block's edges cull against neighbours. Turned for openings along x."""
    solid = screen_mask()
    rects, used = [], [[False] * 16 for _ in range(16)]
    for y in range(16):
        x = 0
        while x < 16:
            if solid[y][x] and not used[y][x]:
                x2 = x
                while x2 < 16 and solid[y][x2] and not used[y][x2]:
                    x2 += 1
                y2 = y + 1
                while y2 < 16 and all(solid[y2][k] and not used[y2][k] for k in range(x, x2)):
                    y2 += 1
                for yy in range(y, y2):
                    for xx in range(x, x2):
                        used[yy][xx] = True
                rects.append((x, y, x2, y2))
                x = x2
            else:
                x += 1
    els = []
    for x1, y1, x2, y2 in rects:
        # texture rows run down from the top: pixel row y is model height 16 - y
        fr, to = [x1, 16 - y2, 0], [x2, 16 - y1, 16]
        faces = {'north': {'texture': '#t', 'cullface': 'north'}, 'south': {'texture': '#t', 'cullface': 'south'}}
        for d, inside, at_edge in (('west', x1 > 0 and not solid[y1][x1 - 1], x1 == 0), ('east', x2 < 16 and not solid[y1][x2], x2 == 16),
                                   ('up', y1 > 0 and not solid[y1 - 1][x1], y1 == 0), ('down', y2 < 16 and not solid[y2][x1], y2 == 16)):
            if at_edge:
                faces[d] = {'texture': '#t', 'cullface': d}
            else:
                faces[d] = {'texture': '#i'}  # an opening's wall (hidden ones are cheap; most face one)
        els.append({'from': fr, 'to': to, 'faces': faces})
    tex_model(name, {'particle': tex(name), 't': tex(name), 'i': tex('breeze_screen_inner')}, els)
    w(A + f'blockstates/{name}.json', {'variants': {'axis=z': {'model': ref(name)}, 'axis=x': {'model': ref(name), 'y': 90}}})
    item_model(name)
    register(name)


screen_block('breeze_screen_block')
lang[f'block.{NS}.rust_through_plating'] = 'Rust-Through Plating'


# ------------------------------------------------------------------ 2.14: floodlight, fluorescent batten, amber beacon
def floodlight(name):
    """Built facing north (fixed to the block to the south): a wall plate, an arm out to a yoke, and the finned
    housing hung in the yoke on two trunnions, tipped 22.5 degrees down; the lens glows when lit."""
    tipped = {'origin': [8, 7.5, 7], 'axis': 'x', 'angle': -22.5, 'rescale': False}
    for lit in (True, False):
        T = {'particle': tex('floodlight_housing'), 'h': tex('floodlight_housing'), 'f': tex('rusted_flange'), 'rv': tex('rusted_rivet'),
             'l': tex('floodlight_lens' if lit else 'floodlight_lens_off')}
        els = [_el([6, 4, 15], [10, 12, 16], ALL6, '#f'), _el([7, 7, 11], [9, 9, 15], ALL6, '#f'),
               _el([3.5, 7, 10], [12.5, 9, 11], ALL6, '#f'),
               _el([3.5, 7, 5], [4.5, 9, 10], ALL6, '#f'), _el([11.5, 7, 5], [12.5, 9, 10], ALL6, '#f'),
               _el([3, 7.25, 6.75], [3.5, 8.75, 8.25], ALL6, '#rv'), _el([12.5, 7.25, 6.75], [13, 8.75, 8.25], ALL6, '#rv'),
               _el([6.5, 5, 15.5], [7.5, 6, 16], ALL6, '#rv'), _el([8.5, 10, 15.5], [9.5, 11, 16], ALL6, '#rv')]
        housing = _el([4.5, 4, 3], [11.5, 11, 10], ALL6, '#h')
        housing['rotation'] = dict(tipped)
        lens = _el([5, 4.5, 2.75], [11, 10.5, 3], ['north'], '#l')
        lens['rotation'] = dict(tipped)
        els += [housing, _glow([lens])[0] if lit else lens]
        tex_model(name + ('' if lit else '_off'), T, els)
    w(A + f'blockstates/{name}.json', {'variants': {f'facing={f},lit={str(l).lower()}': dict(r, model=ref(name if l else name + '_off'))
                                                    for f, r in FACE_ROT.items() for l in (True, False)}})
    item_model(name)
    register(name)


def fluorescent_batten(name):
    """Built under a ceiling running along x: the enamelled channel the full block long (so a row reads as one
    strip), the tube under it between two holders. Lit, flickering-dark and off use the tube's two looks."""
    for look in ('lit', 'off'):
        T = {'particle': tex('fluorescent_housing'), 'h': tex('fluorescent_housing'), 't': tex('fluorescent_tube' + ('' if look == 'lit' else '_off'))}
        tube = _el([1.5, 12.5, 7.25], [14.5, 14, 8.75], ALL6, '#t')
        els = [_el([0, 14, 6], [16, 16, 10], ALL6, '#h'), _el([0.5, 12, 6.5], [1.5, 14, 9.5], ALL6, '#h'),
               _el([14.5, 12, 6.5], [15.5, 14, 9.5], ALL6, '#h'), _glow([tube])[0] if look == 'lit' else tube]
        tex_model(f'{name}_{look}', T, els)
    rots = {'down': {}, 'up': {'x': 180}, 'north': {'x': 270}, 'south': {'x': 270, 'y': 180}, 'east': {'x': 270, 'y': 90}, 'west': {'x': 270, 'y': 270}}
    variants = {}
    for f, r in rots.items():
        for axis in ('x', 'z'):
            rr = dict(r)
            if f in ('up', 'down') and axis == 'z':
                rr['y'] = 90
            for lit in ('true', 'false'):
                for dark in ('true', 'false'):
                    for fl in ('true', 'false'):
                        look = 'lit' if lit == 'true' and dark == 'false' else 'off'
                        variants[f'axis={axis},dark={dark},facing={f},flickering={fl},lit={lit}'] = dict(rr, model=ref(f'{name}_{look}'))
    w(A + f'blockstates/{name}.json', {'variants': variants})
    item_model(name, parent=ref(f'{name}_lit'))
    register(name)


def amber_beacon(name):
    """A ribbed amber dome on a dark base under a wire guard. Lit, each side of the dome carries its own animated
    texture, a quarter turn out of step with the next, so the beam goes round."""
    for lit in (True, False):
        T = {'particle': tex('amber_beacon_off'), 'h': tex('floodlight_housing'), 'f': tex('rusted_flange'),
             'b0': tex('amber_beacon_0' if lit else 'amber_beacon_off'), 'b1': tex('amber_beacon_1' if lit else 'amber_beacon_off'),
             'b2': tex('amber_beacon_2' if lit else 'amber_beacon_off'), 'b3': tex('amber_beacon_3' if lit else 'amber_beacon_off')}
        dome = {'from': [6, 2, 6], 'to': [10, 7.5, 10], 'faces': {'north': {'texture': '#b0'}, 'east': {'texture': '#b1'},
                                                              'south': {'texture': '#b2'}, 'west': {'texture': '#b3'}, 'up': {'texture': '#b0'}}}
        els = [_el([5, 0, 5], [11, 2, 11], ALL6, '#h'), _el([6.5, 7.5, 6.5], [9.5, 8.5, 9.5], ALL6, '#h'),
               _glow([dome])[0] if lit else dome]
        for x, z in ((5.5, 5.5), (10, 5.5), (5.5, 10), (10, 10)):
            els.append(_el([x, 2, z], [x + 0.5, 8.5, z + 0.5], ALL6, '#f'))
        els += [_el([5.5, 8.5, 7.75], [10.5, 9, 8.25], ALL6, '#f'), _el([7.75, 8.5, 5.5], [8.25, 9, 10.5], ALL6, '#f')]
        tex_model(name + ('' if lit else '_off'), T, els)
    w(A + f'blockstates/{name}.json', {'variants': {f'hanging={str(h).lower()},lit={str(l).lower()}': dict({'x': 180} if h else {}, model=ref(name if l else name + '_off'))
                                                    for h in (True, False) for l in (True, False)}})
    item_model(name)
    register(name)


floodlight('sodium_floodlight')
fluorescent_batten('fluorescent_batten')
amber_beacon('amber_beacon')


# ------------------------------------------------------------------ 2.15: props
def stack_loot(name, max_count):
    """A pile drops everything in it: one item per COUNT, as sea pickles do."""
    funcs = [{'function': 'minecraft:set_count', 'count': float(n), 'add': False, 'conditions': [
        {'condition': 'minecraft:block_state_property', 'block': f'{NS}:{name}', 'properties': {'count': str(n)}}]} for n in range(2, max_count + 1)]
    w(D + f'loot_table/blocks/{name}.json', {'type': 'minecraft:block', 'random_sequence': f'{NS}:blocks/{name}', 'pools': [{
        'rolls': 1, 'entries': [{'type': 'minecraft:item', 'name': f'{NS}:{name}', 'functions': funcs + [{'function': 'minecraft:explosion_decay'}]}]}]})


def stack_state(name, max_count, models):
    """StackBlock: COUNT 1..8 (only 1..max used) and FACING; models[n] for each count, turned by facing."""
    w(A + f'blockstates/{name}.json', {'variants': {f'count={n},facing={f}': dict(FACE_ROT[f], model=ref(models[min(n, max_count)]))
                                                    for n in range(1, 9) for f in ('north', 'east', 'south', 'west')}})


def cylinder(cx, cz, t):
    body = [_el([cx - 2.5, 0, cz - 1.5], [cx + 2.5, 12, cz + 1.5], ALL6, t), _el([cx - 1.5, 0, cz - 2.5], [cx + 1.5, 12, cz + 2.5], ALL6, t),
            _el([cx - 2, 0, cz - 2], [cx + 2, 12, cz + 2], ALL6, t)]
    for e in body:  # show the band near the top of the side
        for d, f in e['faces'].items():
            if d not in ('up', 'down'):
                wdt = (e['to'][0] - e['from'][0]) if d in ('north', 'south') else (e['to'][2] - e['from'][2])
                f['uv'] = [0, 2, wdt, 14]
    return body + [_el([cx - 1.5, 12, cz - 1.5], [cx + 1.5, 13, cz + 1.5], ALL6, t), _el([cx - 0.75, 13, cz - 0.75], [cx + 0.75, 14, cz + 0.75], ALL6, '#f'),
                   _el([cx - 1.25, 14, cz - 1.25], [cx + 1.25, 15.5, cz + 1.25], ALL6, '#f')]


def gas_cylinders(name):
    T = {'particle': tex('gas_cylinder_maroon'), 'm': tex('gas_cylinder_maroon'), 'b': tex('gas_cylinder_black'), 'g': tex('gas_cylinder_grey'),
         'f': tex('rusted_flange')}
    spots = {1: [(8, 8)], 2: [(5.5, 8), (10.5, 8)], 3: [(5, 5.5), (11, 6), (8, 11)]}
    models = {}
    for n, pts in spots.items():
        els = []
        for i, (cx, cz) in enumerate(pts):
            els += cylinder(cx, cz, ('#m', '#b', '#g')[i])
        tex_model(f'{name}_{n}', T, els)
        models[n] = f'{name}_{n}'
    stack_state(name, 3, models)
    item_model(name, parent=ref(f'{name}_1'))
    register(name)


def pallet_layer(y, band0=0):
    """One pallet lying flat at height y (4 px a pallet), deck boards running along z. Every board maps onto its own
    3 px strip of the pallet texture, its length along the strip, so it reads as one plank; blocks show end grain."""
    def board(fr, to, band, along):
        """A board from fr to to, its length along x or z; band picks its strip."""
        v = (band % 5) * 3
        faces = {}
        for d in ALL6:
            if d in ('up', 'down'):
                f = {'texture': '#w', 'uv': [0, v, 16, v + 3]}
                if along == 'z':
                    f['rotation'] = 90
            elif (d in ('north', 'south')) == (along == 'x'):
                f = {'texture': '#w', 'uv': [0, v + 2, 16, v + 3]}   # a long edge
            else:
                f = {'texture': '#w', 'uv': [0, 15, 3, 16]}          # the sawn end
            faces[d] = f
        return {'from': fr, 'to': to, 'faces': faces}
    els = []
    for k, z in enumerate(((0, 3), (6.5, 9.5), (13, 16))):
        els.append(board([0, y, z[0]], [16, y + 0.75, z[1]], band0 + k, 'x'))               # bottom boards
        for x in ((0, 3), (6.5, 9.5), (13, 16)):
            els.append({'from': [x[0], y + 0.75, z[0]], 'to': [x[1], y + 2.75, z[1]],      # blocks: end grain
                        'faces': {d: {'texture': '#w', 'uv': [x[0] % 13, 15, x[0] % 13 + 3, 16]} for d in ALL6}})
    for k, x in enumerate(((0, 2.5), (3.4, 5.9), (6.75, 9.25), (10.1, 12.6), (13.5, 16))):
        els.append(board([x[0], y + 2.75, 0], [x[1], y + 3.75, 16], band0 + k + 1, 'z'))   # deck boards
    return els


PALLET_WOOD_NAMES = ('pine', 'grey', 'stained')


def pallets(name):
    """Pallets: COUNT 1-4 to a block, lying flat (stacked up) or standing on edge (UPRIGHT, leant against
    whatever is behind, stacked out from it). FACING: flat, the way the deck boards run; upright, away from what it
    leans on. TURNED stands it with its deck boards across instead of up. Each spot picks one of three woods."""
    models = {}
    for wood in PALLET_WOOD_NAMES:
        T = {'particle': tex(f'pallet_{wood}'), 'w': tex(f'pallet_{wood}')}
        for n in range(1, 5):
            els = []
            for k in range(n):
                els += pallet_layer(4 * k, band0=k)
            tex_model(f'{name}_{wood}_{n}', T, els)
            turned = _swap_xz(els)  # deck boards along x: the grain on their tops and bottoms turns with them
            for e in turned:
                for d in ('up', 'down'):
                    f = e['faces'].get(d)
                    if f and f['texture'] == '#w' and f['uv'][3] - f['uv'][1] == 3:
                        if 'rotation' in f:
                            del f['rotation']
                        else:
                            f['rotation'] = 90
            tex_model(f'{name}_{wood}_{n}_turned', T, turned)
            models[(wood, n)] = f'{name}_{wood}_{n}'
    variants = {}
    flat_rot = {'north': {}, 'south': {}, 'east': {'y': 90}, 'west': {'y': 90}}
    # standing: the layers (built up +y from the floor) turned to run out from the back: x 270 takes +y to +z
    # (back at the north side, facing south); y turns that round to the other facings
    up_rot = {'south': {'x': 270}, 'north': {'x': 270, 'y': 180}, 'east': {'x': 270, 'y': 270}, 'west': {'x': 270, 'y': 90}}
    for n in range(1, 5):
        for f in ('north', 'east', 'south', 'west'):
            for upright in (False, True):
                for turned in (False, True):
                    entries = []
                    for wood in PALLET_WOOD_NAMES:
                        m = models[(wood, n)] + ('_turned' if turned and upright else '')
                        entries.append(dict(up_rot[f] if upright else flat_rot[f], model=ref(m)))
                    variants[f'count={n},facing={f},turned={str(turned).lower()},upright={str(upright).lower()}'] = entries
    w(A + f'blockstates/{name}.json', {'variants': variants})
    item_model(name, parent=ref(f'{name}_pine_1'))
    register(name)

def oil_puddle(name):
    T = {'particle': tex(name), 'o': tex(name)}
    tex_model(name, T, [{'from': [0, 0.1, 0], 'to': [16, 0.1, 16], 'faces': {'up': {'texture': '#o', 'uv': [0, 0, 16, 16]}}}],
              {'render_type': 'minecraft:translucent'})
    w(A + f'blockstates/{name}.json', {'variants': {'': [dict({'y': y} if y else {}, model=ref(name)) for y in (0, 90, 180, 270)]}})
    item_model(name, layer=tex(name))
    register(name)


def warning_sign(name):
    """An enamel plate on any face (a SheetBlock), built lying on the floor; the picture is turned so it stands
    upright on a wall."""
    T = {'particle': tex(name), 't': tex(name), 'e': tex('rusted_flange')}
    plate = _el([1, 0, 1], [15, 0.75, 15], ALL6, '#e')
    plate['faces']['up'] = {'texture': '#t', 'uv': [0, 0, 16, 16], 'rotation': 180}
    tex_model(name, T, [plate])
    w(A + f'blockstates/{name}.json', {'variants': {f'facing={f}': dict(rot, model=ref(name)) for f, rot in UP_ROT.items()}})
    item_model(name, layer=tex(name))
    register(name)


def crane_hook(name):
    T = {'particle': tex('crane_hook'), 'y': tex('crane_hook'), 'f': tex('rusted_flange')}
    els = [_el([7.25, 13, 7.75], [8.75, 16, 8.25], ALL6, '#f'), _el([7.75, 10.5, 7.25], [8.25, 13.5, 8.75], ALL6, '#f'),  # chain links
           _el([6.5, 9, 6.5], [9.5, 10.5, 9.5], ALL6, '#y'),   # swivel
           _el([7, 6, 7], [9, 9, 9], ALL6, '#y'),              # shank
           _el([9, 2.5, 7], [10.5, 7, 9], ALL6, '#y'),         # back of the bowl, thickest
           _el([4, 1.5, 7], [10, 3.5, 9], ALL6, '#y'),         # the bowl
           _el([3.5, 3.5, 7.25], [5.5, 6.5, 8.75], ALL6, '#y'),  # the point
           _el([5.5, 5.75, 7.75], [9, 6.25, 8.25], ALL6, '#f')]  # the safety latch across the throat
    tex_model(name, T, els)
    w(A + f'blockstates/{name}.json', {'variants': {f'facing={f}': dict(FACE_ROT[f], model=ref(name)) for f in ('north', 'east', 'south', 'west')}})
    item_model(name)
    register(name)


def pulley_block(name):
    T = {'particle': tex('crane_hook'), 'y': tex('crane_hook'), 'f': tex('rusted_flange'), 'rv': tex('rusted_rivet')}
    els = [_el([5, 2, 4.5], [6, 13, 11.5], ALL6, '#y'), _el([10, 2, 4.5], [11, 13, 11.5], ALL6, '#y'),       # cheek plates
           _el([6, 4.5, 5.5], [10, 11.5, 10.5], ALL6, '#f'), _el([6, 5.5, 4.5], [10, 10.5, 11.5], ALL6, '#f'),  # the sheave
           _el([4.5, 7.5, 7.5], [11.5, 8.5, 8.5], ALL6, '#rv'),                                              # axle
           _el([5.25, 13, 7.25], [5.75, 15, 8.75], ALL6, '#f'), _el([10.25, 13, 7.25], [10.75, 15, 8.75], ALL6, '#f'),
           _el([5.25, 15, 7.25], [10.75, 16, 8.75], ALL6, '#f'),                                             # shackle
           _el([7.25, 0, 7.25], [8.75, 2, 8.75], ALL6, '#f')]                                                # becket
    tex_model(name, T, els)
    w(A + f'blockstates/{name}.json', {'variants': {f'facing={f}': dict(FACE_ROT[f], model=ref(name)) for f in ('north', 'east', 'south', 'west')}})
    item_model(name)
    register(name)


gas_cylinders('gas_cylinders')
pallets('wooden_pallet')
for _n, _m in (('gas_cylinders', 3), ('wooden_pallet', 4)):
    stack_loot(_n, _m)
oil_puddle('oil_puddle')
for sg in ('sign_high_voltage', 'sign_flammable', 'sign_no_entry', 'sign_danger'):
    warning_sign(sg)
crane_hook('crane_hook')
pulley_block('pulley_block')
AXE.append('wooden_pallet')
lang.update({f'block.{NS}.sign_high_voltage': 'High Voltage Sign', f'block.{NS}.sign_flammable': 'Flammable Sign',
             f'block.{NS}.sign_no_entry': 'No Entry Sign', f'block.{NS}.sign_danger': 'Danger Sign'})
lang.update({f'block.{NS}.{f}_container_wall': f'{c} Container Wall' for f, c in
             (('red', 'Rust-Red'), ('blue', 'Faded Blue'), ('green', 'Faded Green'), ('bare', 'Stripped'))})
lang.update({f'block.{NS}.{f}_container_doors': f'{c} Container Doors' for f, c in
             (('red', 'Rust-Red'), ('blue', 'Faded Blue'), ('green', 'Faded Green'), ('bare', 'Stripped'))})


def casing_create():
    """Create blocks encased in rusted casing (registered only with Create)."""
    TC = dict(CASING_TEX, i=tex('rusted_casing_interior'), f=tex('rusted_flange'), p=tex('rusted_fluid_pipe'), rv=tex('rusted_rivet'))
    CUT = {'render_type': 'minecraft:cutout'}
    cube = CASING_CUBE
    # pipe: the casing with the same flanged mouths as the concrete one
    tex_model('create/casing_encased_pipe', TC, [cube] + ct_layer([cube]), CUT)
    parts = [{'apply': {'model': ref('create/casing_encased_pipe')}}]
    for d, rot in FACE_ROT.items():
        parts.append({'when': {d: 'true'}, 'apply': dict(rot, model=ref('create/encased_mouth'))})
    w(A + 'blockstates/rusted_casing_encased_fluid_pipe.json', {'multipart': parts})
    # bearing bosses where a shaft leaves (built along y)
    top_boss = [_el([4, 16, 4], [12, 16.5, 12], ALL6, '#f'), _el([6.5, 16.5, 6.5], [9.5, 16.75, 9.5], ALL6, '#rv')]
    bottom_boss = [_el([4, -0.5, 4], [12, 0, 12], ALL6, '#f'), _el([6.5, -0.75, 6.5], [9.5, -0.5, 9.5], ALL6, '#rv')]
    tex_model('create/casing_top_boss', TC, top_boss)
    tex_model('create/casing_bottom_boss', TC, bottom_boss)
    axis_rot = {'y': {}, 'x': {'x': 90, 'y': 90}, 'z': {'x': 270}}  # +y is turned to the positive end of each axis
    # shaft: the casing with a bearing at each end
    tex_model('create/casing_encased_shaft', TC, [cube] + ct_layer([cube]) + top_boss + bottom_boss, CUT)
    w(A + 'blockstates/rusted_encased_shaft.json', {'variants': {f'axis={a}': dict(r, model=ref('create/casing_encased_shaft')) for a, r in axis_rot.items()}})

    # cogwheels: the casing split round a 4 px band where the cog's teeth show and mesh; corner posts on the small one
    def half(y1, y2, open_face):
        faces = {d: {'texture': '#c', 'cullface': d} for d in ALL6 if d != open_face}
        faces[open_face] = {'texture': '#i'}
        return {'from': [0, y1, 0], 'to': [16, y2, 16], 'faces': faces}
    cog = [half(0, 6, 'up'), half(10, 16, 'down')]
    posts = [{'from': [x, 6, z], 'to': [x + 2, 10, z + 2], 'faces': {d: {'texture': '#c'} for d in ('north', 'south', 'east', 'west')}}
             for x in (0, 14) for z in (0, 14)]
    for name, block, els in (('create/casing_encased_cog', 'rusted_encased_cogwheel', cog + posts),
                             ('create/casing_encased_large_cog', 'rusted_encased_large_cogwheel', cog)):
        tex_model(name, TC, els + ct_layer(els), CUT)
        parts = []
        for a, r in axis_rot.items():
            parts.append({'when': {'axis': a}, 'apply': dict(r, model=ref(name))})
            parts.append({'when': {'axis': a, 'top_shaft': 'true'}, 'apply': dict(r, model=ref('create/casing_top_boss'))})
            parts.append({'when': {'axis': a, 'bottom_shaft': 'true'}, 'apply': dict(r, model=ref('create/casing_bottom_boss'))})
        w(A + f'blockstates/{block}.json', {'multipart': parts})

    for name, drop in (('rusted_casing_encased_fluid_pipe', f'{NS}:rusted_fluid_pipe'), ('rusted_encased_shaft', 'create:shaft'),
                       ('rusted_encased_cogwheel', 'create:cogwheel'), ('rusted_encased_large_cogwheel', 'create:large_cogwheel')):
        create_loot(name, drop)
    CREATE.extend(['rusted_casing_encased_fluid_pipe', 'rusted_encased_shaft', 'rusted_encased_cogwheel', 'rusted_encased_large_cogwheel'])
    lang.update({
        f'block.{NS}.rusted_casing_encased_fluid_pipe': 'Rusted Casing-Encased Fluid Pipe',
        f'block.{NS}.rusted_encased_shaft': 'Rusted Encased Shaft',
        f'block.{NS}.rusted_encased_cogwheel': 'Rusted Encased Cogwheel',
        f'block.{NS}.rusted_encased_large_cogwheel': 'Rusted Encased Large Cogwheel',
    })


casing_create()

item_model('rusted_rebar', layer=f'{NS}:item/rusted_rebar')

lang.update({
    f'block.{NS}.rebar_concrete': 'Rebar-Cracked Concrete',
    f'block.{NS}.rebar_concrete_stairs': 'Rebar-Cracked Concrete Stairs',
    f'block.{NS}.rebar_concrete_slab': 'Rebar-Cracked Concrete Slab',
    f'block.{NS}.rebar_concrete_wall': 'Rebar-Cracked Concrete Wall',
    f'block.{NS}.rusted_grate_stairs': 'Rusted Grate Stairs',
    f'block.{NS}.corrugated_sheet': 'Corrugated Sheet',
    f'block.{NS}.rusted_drum': 'Rusted Oil Drum',
    'message.rustandrebar.drum.bucket_mode': 'Oil drum: Bucket mode (scoops up and pours out fluid)',
    'message.rustandrebar.drum.place_mode': 'Oil drum: Place mode',
    'tooltip.rustandrebar.drum.empty': 'Empty (holds 8 buckets)',
    'tooltip.rustandrebar.drum.holds': '%s / %s buckets of %s',
    'tooltip.rustandrebar.drum.place_mode': 'Place mode',
    'tooltip.rustandrebar.drum.bucket_mode': 'Bucket mode',
    'tooltip.rustandrebar.drum.toggle': 'Sneak + right-click the air to switch',
    'item.rustandrebar.boilermaker_wrench': "Boilermaker's Wrench",
    'tooltip.rustandrebar.wrench.ground': 'Drums in offhand, sneak-right-click the ground: 2x2x2 tank (8 drums, 64 buckets)',
    'tooltip.rustandrebar.wrench.tower': 'Girders in offhand: water tower (27 drums + 4 girders, 216 buckets)',
    'tooltip.rustandrebar.wrench.dismantle': 'Sneak-break a tank to take it down (its fluid is lost)',
    'message.rustandrebar.wrench.offhand': 'Hold oil drums (2x2x2 tank), girders (water tower) or lattice masts (large water tower) in your offhand',
    'message.rustandrebar.wrench.no_room': 'Not enough room to raise the tank here',
    'message.rustandrebar.wrench.stand_clear': 'Stand clear: something is in the way',
    'message.rustandrebar.wrench.need_ground': 'Needs %s oil drums, empty or of one fluid (you have %s)',
    'message.rustandrebar.wrench.need_tower': 'Needs %s oil drums and %s girders (you have %s and %s)',
    'message.rustandrebar.wrench.need_large_tower': 'Needs %s oil drums and %s lattice masts (you have %s and %s)',
    'tooltip.rustandrebar.wrench.large_tower': 'Lattice masts in offhand: large water tower (54 drums + 12 masts, 432 buckets)',
    'message.rustandrebar.tank.dismantle': 'Sneak and break to take this tank down',
    'message.rustandrebar.tank.dismantle_fluid': 'This tank holds %s buckets of %s. Sneak and break to take it down; the fluid will be lost',
    f'block.{NS}.tar_leaking_drum': 'Tar-Leaking Oil Drum',
    f'block.{NS}.rusted_pipe_valve': 'Rusted Pipe Valve',
    f'block.{NS}.caged_rusted_ladder': 'Caged Rusted Ladder',
})
# ------------------------------------------------------------------ 3.2: paint (paintbrush and paintable blocks)
# A paintable block keeps its usual models and gets a second set over them, the paint layer: the same shapes, drawn
# with <texture>_paint (make_paint_layers.py) on tint index 0, which Paint.java colours, and <texture>_wear over that
# (primer chips and rust stains, untinted). The blockstate becomes
# multipart: the usual model always, the paint model too whenever paint isn't none.
VANILLA_MODELS = MC.replace('blockstates', 'models')
PAINTS = ['white', 'orange', 'magenta', 'light_blue', 'yellow', 'lime', 'pink', 'gray', 'light_gray', 'cyan', 'purple',
          'blue', 'brown', 'green', 'red', 'black']
PAINTED_TEXTURES = {tex(t) for t in ['rusted_plating', 'riveted_rusted_plating', 'corrugated_rusted_metal', 'corrugated_sheet',
                                     'tread_plate', 'rusted_grate', 'rusted_catwalk', 'rusted_girder', 'rusted_flange',
                                     'rusted_rivet']}


def load_model(ref_):
    ns, path = ref_.split(':') if ':' in ref_ else ('minecraft', ref_)
    base = A + 'models/' if ns == NS else VANILLA_MODELS
    return json.load(open(base + path + '.json'))


def flatten_model(ref_):
    """A model's elements, textures and ambient occlusion, its parents' filled in."""
    m = load_model(ref_)
    textures, elements, ao = {}, None, None
    chain = [m]
    while 'parent' in chain[-1]:
        chain.append(load_model(chain[-1]['parent']))
    for c in reversed(chain):
        textures.update(c.get('textures', {}))
        if 'elements' in c:
            elements = c['elements']
        if 'ambientocclusion' in c:
            ao = c['ambientocclusion']

    def resolve(t):
        seen = 0
        while t.startswith('#') and seen < 10:
            t = textures.get(t[1:], t)
            seen += 1
        return t
    return elements or [], resolve, ao


def paint_model(ref_, fresh=False):
    """
    Writes <model>_paint: the model's faces that show a paintable texture, drawn with its paint layer, tinted, then
    its wear. With fresh, <model>_fresh: the same faces with the fresh, full coat (the paint roller's), no wear.
    """
    elements, resolve, ao = flatten_model(ref_)
    out_els, texmap = [], {}
    for e in elements:
        faces = {}
        for d, f in e.get('faces', {}).items():
            t = resolve(f['texture'])
            if t not in PAINTED_TEXTURES:
                continue
            key = t.split('/')[-1]
            texmap[key] = t + ('_fresh' if fresh else '_paint')
            if not fresh:
                texmap[key + '_wear'] = t + '_wear'
            faces[d] = dict(f, texture='#' + key, tintindex=0)
        if faces:
            ne = {k: v for k, v in e.items() if k != 'faces'}
            ne['faces'] = faces
            out_els.append(ne)
            if fresh:
                continue
            # the wear (primer chips, rust stains) on the same faces, untinted, drawn after the paint so it's on top
            we = dict(ne)
            we['faces'] = {d: {k: v for k, v in dict(f, texture=f['texture'] + '_wear').items() if k != 'tintindex'}
                           for d, f in faces.items()}
            out_els.append(we)
    # a connected-texture frame (the casing's angle iron) is drawn again over the paint, so it stays in front of it
    for e in elements:
        ct = {d: f for d, f in e.get('faces', {}).items() if resolve(f['texture']).endswith('_ct')}
        if ct:
            for d, f in ct.items():
                texmap[f['texture'][1:]] = resolve(f['texture'])
            ne = {k: v for k, v in e.items() if k != 'faces'}
            ne['faces'] = ct
            out_els.append(ne)
    assert out_els, f'{ref_} has nothing to paint'
    texmap['particle'] = next(v for k, v in texmap.items() if not k.endswith('_wear'))
    obj = {'parent': 'minecraft:block/block', 'render_type': 'minecraft:cutout', 'textures': texmap, 'elements': out_els}
    if ao is not None:
        obj['ambientocclusion'] = ao
    name = ref_.split('/')[-1] + ('_fresh' if fresh else '_paint')
    model(name, obj)
    return ref(name)


def make_paintable(name):
    """Turns a block's blockstate into multipart with a paint layer, and keeps the paint on the dropped item."""
    path = A + f'blockstates/{name}.json'
    state = json.load(open(path))
    parts = []
    if 'variants' in state:
        for key, entry in state['variants'].items():
            when = dict(kv.split('=') for kv in key.split(',')) if key else None
            part = {'apply': entry}
            if when:
                part['when'] = when
            parts.append(part)
    else:
        parts = state['multipart']
    painted = '|'.join(PAINTS)
    out = list(parts)
    made = {}
    for fresh in (False, True):
        for part in parts:
            entries = part['apply'] if isinstance(part['apply'], list) else [part['apply']]
            new_entries = []
            for en in entries:
                m = en['model']
                if (m, fresh) not in made:
                    made[(m, fresh)] = paint_model(m, fresh)
                new_entries.append(dict(en, model=made[(m, fresh)]))
            when = {'paint': painted, 'coat': 'fresh' if fresh else 'weathered'}
            if 'when' in part:
                when = {'AND': [part['when'], when]}
            out.append({'when': when, 'apply': new_entries if len(new_entries) > 1 else new_entries[0]})
    w(path, {'multipart': out})
    # the drop keeps its paint (only when painted, so plain drops still stack with crafted ones)
    lt = D + f'loot_table/blocks/{name}.json'
    table = json.load(open(lt))
    entry = table['pools'][0]['entries'][0]
    entry.setdefault('functions', []).insert(0, {
        'function': 'minecraft:copy_state', 'block': f'{NS}:{name}', 'properties': ['paint', 'coat'],
        'conditions': [{'condition': 'minecraft:inverted', 'term': {'condition': 'minecraft:block_state_property',
                                                                   'block': f'{NS}:{name}', 'properties': {'paint': 'none'}}}]})
    w(lt, table)


for base in ['rusted_plating', 'riveted_rusted_plating']:
    for suffix in ['', '_stairs', '_slab', '_wall']:
        make_paintable(base + suffix)
make_paintable('rusted_railing')
make_paintable('rusted_guardrail')
make_paintable('rusted_plating_guardrail')
for base in ['corrugated_rusted_metal', 'tread_plate', 'rusted_grate']:
    for suffix in ['', '_stairs', '_slab']:
        make_paintable(base + suffix)
for name in ['corrugated_sheet', 'rusted_catwalk', 'rusted_casing']:
    make_paintable(name)
# framing and pipes: all drawn from the girder steel, its rivets and flanges (the base plate's concrete stays bare)
for name in ['rusted_girder', 'rusted_beam', 'rusted_purlin', 'rusted_bracing', 'girder_base_plate', 'rusted_pipe',
             'rusted_pipe_valve']:
    make_paintable(name)

# the paintbrush: handle and ferrule on layer 0, bristles on layer 1 (tinted with the loaded paint)
w(A + 'models/item/paint_roller.json', {'parent': 'minecraft:item/handheld', 'textures': {
    'layer0': f'{NS}:item/paint_roller', 'layer1': f'{NS}:item/paint_roller_sleeve'}})
w(A + 'models/item/paintbrush.json', {'parent': 'minecraft:item/handheld', 'textures': {
    'layer0': f'{NS}:item/paintbrush', 'layer1': f'{NS}:item/paintbrush_bristles'}})
lang.update({
    f'item.{NS}.paintbrush': 'Paintbrush',
    f'item.{NS}.paintbrush.dyed': '%s Paintbrush',
    f'item.{NS}.paintbrush.clean': 'Clean: scrubs the paint off a painted block. Craft it with a dye to load it',
    f'item.{NS}.paintbrush.loaded': 'Right-click a paintable block to paint it. Rinse it in a water bucket to clean it',
    f'tooltip.{NS}.painted': 'Painted %s',
    f'tooltip.{NS}.painted_fresh': 'Painted %s (fresh coat)',
    f'item.{NS}.paint_roller': 'Paint Roller',
    f'item.{NS}.paint_roller.dyed': '%s Paint Roller',
    f'item.{NS}.paint_roller.clean': 'Clean: scrubs the paint off a painted block. Craft it with a dye to load it',
    f'item.{NS}.paint_roller.loaded': 'Right-click a paintable block for a fresh coat, no rust showing. Rinse it in a water bucket to clean it',
})

w(A + 'lang/en_us.json', lang)

# ------------------------------------------------------------------ tags
for kind, items in [('stairs', STAIRS), ('slabs', SLABS), ('walls', WALLS), ('fence_gates', GATES), ('doors', DOORS), ('trapdoors', TRAPDOORS)]:
    w(R + f'data/minecraft/tags/block/{kind}.json', {'replace': False, 'values': [f'{NS}:{b}' for b in items]})
    w(R + f'data/minecraft/tags/item/{kind}.json', {'replace': False, 'values': [f'{NS}:{b}' for b in items]})
# Create's wrench picks these up on sneak-right-click (harmless without Create)
# (not doors: wrenching one half off would drop nothing and take the other half with it)
w(R + 'data/create/tags/block/wrench_pickup.json', {'replace': False, 'values': [f'{NS}:{b}' for b in ALL if b not in DOORS]})
w(R + 'data/create/tags/block/water_wheel_planks.json', {'replace': False, 'values': [f'{NS}:salvaged_steel_planks']})
# Create 6.0.10 checks vanilla's planks tag for water wheel materials; WaterWheelMaterialMixin makes it take this
# tag too (later Create versions check it themselves), so the planks stay out of minecraft:planks.
w(D + 'tags/block/casings.json', {'replace': False, 'values': [f'{NS}:rusted_casing'] + [
    {'id': f'{NS}:{b}', 'required': False} for b in ('rusted_casing_encased_fluid_pipe', 'rusted_encased_shaft', 'rusted_encased_cogwheel', 'rusted_encased_large_cogwheel')]})
w(R + 'data/minecraft/tags/block/climbable.json', {'replace': False, 'values': [f'{NS}:{b}' for b in CLIMB]})
OPT = [{'id': f'{NS}:{b}', 'required': False} for b in CREATE]
w(R + 'data/minecraft/tags/block/mineable/pickaxe.json', {'replace': False, 'values': [f'{NS}:{b}' for b in ALL + ['rusted_tank'] if b not in AXE] + OPT})
w(R + 'data/minecraft/tags/block/mineable/axe.json', {'replace': False, 'values': [f'{NS}:{b}' for b in AXE]})
w(R + 'data/c/tags/item/tools/wrench.json', {'replace': False, 'values': [f'{NS}:boilermaker_wrench']})


# ------------------------------------------------------------------ recipes
def shaped(name, pattern, key, result, count=1):
    w(D + f'recipe/{name}.json', {'type': 'minecraft:crafting_shaped', 'category': 'building', 'pattern': pattern,
                                  'key': {k: ({'tag': v[1:]} if v.startswith('#') else {'item': v}) for k, v in key.items()},
                                  'result': {'id': result, 'count': count}})


def cut(src, out, count=1):
    w(D + f'recipe/{out.split(":")[1]}_from_{src.split(":")[1]}_stonecutting.json', {
        'type': 'minecraft:stonecutting', 'ingredient': {'item': src}, 'result': {'id': out, 'count': count}})


P = f'{NS}:rusted_plating'
RB = f'{NS}:rusted_rebar'
shaped('rusted_rebar', ['  N', ' N ', 'N  '], {'N': 'minecraft:iron_nugget'}, RB, 4)
shaped('rusted_plating', ['NN', 'NN'], {'N': 'minecraft:iron_nugget'}, P, 2)
for out, n in [('riveted_rusted_plating', 1), ('corrugated_rusted_metal', 1), ('corrugated_sheet', 4), ('rusted_grate', 1),
               ('rusted_catwalk', 2), ('rusted_railing', 2), ('rusted_guardrail', 2), ('rusted_plating_guardrail', 2), ('rusted_bars', 2), ('rusted_girder', 1), ('rusted_beam', 2), ('rusted_truss', 1), ('rusted_pipe', 4), ('rusted_drum', 1), ('rusted_rung_ladder', 4), ('caged_rusted_ladder', 2),
               ('rusted_plating_stairs', 1), ('rusted_plating_slab', 2), ('rusted_plating_wall', 1)]:
    cut(P, f'{NS}:{out}', n)
for base, extras in [('riveted_rusted_plating', ['wall']), ('corrugated_rusted_metal', []), ('rusted_grate', []), ('rebar_concrete', ['wall'])]:
    cut(f'{NS}:{base}', f'{NS}:{base}_stairs')
    cut(f'{NS}:{base}', f'{NS}:{base}_slab', 2)
    for x in extras:
        cut(f'{NS}:{base}', f'{NS}:{base}_{x}')
cut(f'{NS}:corrugated_rusted_metal', f'{NS}:corrugated_sheet', 4)
for base in ['rusted_plating', 'riveted_rusted_plating', 'corrugated_rusted_metal', 'rusted_grate', 'rebar_concrete']:
    shaped(f'{base}_stairs', ['X  ', 'XX ', 'XXX'], {'X': f'{NS}:{base}'}, f'{NS}:{base}_stairs', 4)
    shaped(f'{base}_slab', ['XXX'], {'X': f'{NS}:{base}'}, f'{NS}:{base}_slab', 6)
for base in ['rusted_plating', 'riveted_rusted_plating', 'rebar_concrete']:
    shaped(f'{base}_wall', ['XXX', 'XXX'], {'X': f'{NS}:{base}'}, f'{NS}:{base}_wall', 6)
shaped('rebar_mesh', ['RRR', 'RRR'], {'R': RB}, f'{NS}:rebar_mesh', 16)
shaped('rebar_cage', ['RRR', 'R R', 'RRR'], {'R': RB}, f'{NS}:rebar_cage', 4)
shaped('rebar_floor', ['R R', 'RRR', 'R R'], {'R': RB}, f'{NS}:rebar_floor', 6)
shaped('rebar_bundle', ['RRR', 'RRR', 'RRR'], {'R': RB}, f'{NS}:rebar_bundle', 1)
shaped('rebar_concrete', ['CCC', 'CRC', 'CCC'], {'C': 'minecraft:gray_concrete', 'R': RB}, f'{NS}:rebar_concrete', 8)

w(D + 'recipe/rusted_pipe_valve.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': f'{NS}:rusted_pipe'}, {'item': 'minecraft:iron_nugget'}], 'result': {'id': f'{NS}:rusted_pipe_valve', 'count': 1}})
w(D + 'recipe/tar_leaking_drum.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': f'{NS}:rusted_drum'}, {'item': 'minecraft:ink_sac'}, {'tag': 'minecraft:coals'}], 'result': {'id': f'{NS}:tar_leaking_drum', 'count': 1}})
# with Tarbound: a bucket of its tar does it (the bucket comes back)
w(D + 'recipe/tar_leaking_drum_from_tarbound_tar.json', {'neoforge:conditions': [{'type': 'neoforge:mod_loaded', 'modid': 'tarbound'}],
    'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': f'{NS}:rusted_drum'}, {'item': 'tarbound:tar_bucket'}], 'result': {'id': f'{NS}:tar_leaking_drum', 'count': 1}})
shaped('rusted_lattice_mast', ['R R', ' R ', 'R R'], {'R': RB}, f'{NS}:rusted_lattice_mast', 2)
w(D + 'recipe/mast_warning_lamp.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': f'{NS}:rusted_lattice_mast'}, {'item': 'minecraft:glowstone_dust'}, {'item': 'minecraft:red_dye'}],
    'result': {'id': f'{NS}:mast_warning_lamp', 'count': 1}})
shaped('boilermaker_wrench', ['I I', ' R ', ' R '], {'I': 'minecraft:iron_ingot', 'R': RB}, f'{NS}:boilermaker_wrench', 1)
# weathered concrete and the bund wall
WC = f'{NS}:weathered_concrete'
shaped('weathered_concrete', ['CC', 'CC'], {'C': 'minecraft:gray_concrete'}, WC, 4)
for out, n in [('weathered_concrete_stairs', 1), ('weathered_concrete_slab', 2), ('weathered_concrete_wall', 1), ('bund_wall', 1)]:
    cut(WC, f'{NS}:{out}', n)
shaped('weathered_concrete_stairs', ['X  ', 'XX ', 'XXX'], {'X': WC}, f'{NS}:weathered_concrete_stairs', 4)
shaped('weathered_concrete_slab', ['XXX'], {'X': WC}, f'{NS}:weathered_concrete_slab', 6)
shaped('weathered_concrete_wall', ['XXX', 'XXX'], {'X': WC}, f'{NS}:weathered_concrete_wall', 6)
shaped('bund_wall', ['X X', 'XXX'], {'X': WC}, f'{NS}:bund_wall', 6)
# hazard plating: plating painted in stripes
HP = f'{NS}:hazard_plating'
w(D + 'recipe/hazard_plating.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': P}] * 4 + [{'item': 'minecraft:yellow_dye'}, {'item': 'minecraft:black_dye'}], 'result': {'id': HP, 'count': 4}})
for out, n in [('hazard_plating_stairs', 1), ('hazard_plating_slab', 2), ('hazard_plate', 4)]:
    cut(HP, f'{NS}:{out}', n)
shaped('hazard_plating_stairs', ['X  ', 'XX ', 'XXX'], {'X': HP}, f'{NS}:hazard_plating_stairs', 4)
shaped('hazard_plating_slab', ['XXX'], {'X': HP}, f'{NS}:hazard_plating_slab', 6)
# 3.2: the paintbrush: a vanilla brush with an extra stick; a dye loads it, a water bucket rinses it (bucket back)
w(D + 'recipe/paintbrush.json', {'type': 'minecraft:crafting_shapeless', 'category': 'equipment',
    'ingredients': [{'item': 'minecraft:brush'}, {'item': 'minecraft:stick'}], 'result': {'id': f'{NS}:paintbrush', 'count': 1}})
for c in PAINTS:
    w(D + f'recipe/paintbrush_{c}.json', {'type': 'minecraft:crafting_shapeless', 'category': 'equipment', 'group': f'{NS}:paintbrush_dye',
        'ingredients': [{'item': f'{NS}:paintbrush'}, {'tag': f'c:dyes/{c}'}],
        'result': {'id': f'{NS}:paintbrush', 'count': 1, 'components': {f'{NS}:brush_paint': c}}})
# the paint roller: a wool sleeve on an iron-nugget frame, a stick for the handle; loaded and rinsed like the brush
w(D + 'recipe/paint_roller.json', {'type': 'minecraft:crafting_shaped', 'category': 'equipment',
    'pattern': ['WW ', 'WI ', '  S'], 'key': {'W': {'tag': 'minecraft:wool'}, 'I': {'item': 'minecraft:iron_nugget'},
                                            'S': {'item': 'minecraft:stick'}},
    'result': {'id': f'{NS}:paint_roller', 'count': 1}})
for c in PAINTS:
    w(D + f'recipe/paint_roller_{c}.json', {'type': 'minecraft:crafting_shapeless', 'category': 'equipment', 'group': f'{NS}:paint_roller_dye',
        'ingredients': [{'item': f'{NS}:paint_roller'}, {'tag': f'c:dyes/{c}'}],
        'result': {'id': f'{NS}:paint_roller', 'count': 1, 'components': {f'{NS}:brush_paint': c}}})
w(D + 'recipe/paint_roller_rinse.json', {'type': 'minecraft:crafting_shapeless', 'category': 'equipment',
    'ingredients': [{'item': f'{NS}:paint_roller'}, {'item': 'minecraft:water_bucket'}], 'result': {'id': f'{NS}:paint_roller', 'count': 1}})
w(D + 'recipe/paintbrush_rinse.json', {'type': 'minecraft:crafting_shapeless', 'category': 'equipment',
    'ingredients': [{'item': f'{NS}:paintbrush'}, {'item': 'minecraft:water_bucket'}], 'result': {'id': f'{NS}:paintbrush', 'count': 1}})

# fences and lamps
shaped('chain_link_fence', [' N ', 'N N', ' N '], {'N': 'minecraft:iron_nugget'}, f'{NS}:chain_link_fence', 8)
shaped('chain_link_gate', ['RFR', 'RFR'], {'R': RB, 'F': f'{NS}:chain_link_fence'}, f'{NS}:chain_link_gate', 1)
shaped('barbed_wire', ['N N', ' R ', 'N N'], {'N': 'minecraft:iron_nugget', 'R': RB}, f'{NS}:barbed_wire', 4)
shaped('barbed_wire_topper', ['BBB', ' R '], {'B': f'{NS}:barbed_wire', 'R': RB}, f'{NS}:barbed_wire_topper', 3)
shaped('caged_lamp', [' R ', 'RGR', ' N '], {'R': RB, 'G': 'minecraft:glowstone', 'N': 'minecraft:iron_nugget'}, f'{NS}:caged_lamp', 2)
w(D + 'recipe/hanging_bulb.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': 'minecraft:chain'}, {'item': 'minecraft:glowstone_dust'}, {'item': RB}], 'result': {'id': f'{NS}:hanging_bulb', 'count': 1}})
# with Create: pipes cut from plating like Create's are made from copper; the pump is a cogwheel on a pipe
CR = [{'type': 'neoforge:mod_loaded', 'modid': 'create'}]
w(D + 'recipe/rusted_fluid_pipe_from_rusted_plating_stonecutting.json', {'neoforge:conditions': CR, 'type': 'minecraft:stonecutting',
    'ingredient': {'item': P}, 'result': {'id': f'{NS}:rusted_fluid_pipe', 'count': 4}})
w(D + 'recipe/rusted_mechanical_pump.json', {'neoforge:conditions': CR, 'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': 'create:cogwheel'}, {'item': f'{NS}:rusted_fluid_pipe'}], 'result': {'id': f'{NS}:rusted_mechanical_pump', 'count': 1}})
w(D + 'recipe/rusted_inline_pump.json', {'neoforge:conditions': CR, 'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': 'create:shaft'}, {'item': f'{NS}:rusted_fluid_pipe'}, {'item': P}], 'result': {'id': f'{NS}:rusted_inline_pump', 'count': 1}})
shaped('rusted_casing', ['R', 'P'], {'R': RB, 'P': f'{NS}:riveted_rusted_plating'}, f'{NS}:rusted_casing', 2)
cut(f'{NS}:riveted_rusted_plating', f'{NS}:rusted_casing')
shaped('salvaged_steel_planks', ['PC', 'CP'], {'P': P, 'C': f'{NS}:corrugated_sheet'}, f'{NS}:salvaged_steel_planks', 4)
cut(P, f'{NS}:salvaged_steel_planks')
shaped('salvaged_steel_block', ['R', 'S', 'R'], {'R': RB, 'S': f'{NS}:salvaged_steel_planks'}, f'{NS}:salvaged_steel_block', 2)
# 2.8: factory windows and tread plate
shaped('steel_factory_window', ['GRG', 'GRG'], {'G': 'minecraft:glass_pane', 'R': RB}, f'{NS}:steel_factory_window', 4)
w(D + 'recipe/broken_factory_window.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': f'{NS}:steel_factory_window'}, {'item': 'minecraft:flint'}], 'result': {'id': f'{NS}:broken_factory_window', 'count': 1}})
TP = f'{NS}:tread_plate'
shaped('tread_plate', ['PN', 'NP'], {'P': P, 'N': 'minecraft:iron_nugget'}, TP, 2)
cut(P, TP)
for out, n in [('tread_plate_stairs', 1), ('tread_plate_slab', 2)]:
    cut(TP, f'{NS}:{out}', n)
shaped('tread_plate_stairs', ['X  ', 'XX ', 'XXX'], {'X': TP}, f'{NS}:tread_plate_stairs', 4)
shaped('tread_plate_slab', ['XXX'], {'X': TP}, f'{NS}:tread_plate_slab', 6)
# 2.9: door, hatches, manhole cover
shaped('rusted_steel_door', ['PP', 'GP', 'PP'], {'P': P, 'G': f'{NS}:rebar_mesh'}, f'{NS}:rusted_steel_door', 2)
shaped('rusted_hatch', ['PRP', 'PPP'], {'P': P, 'R': RB}, f'{NS}:rusted_hatch', 2)  # (six plating alone is the plating wall)
shaped('rusted_grate_hatch', ['GGG', 'GGG'], {'G': f'{NS}:rusted_grate'}, f'{NS}:rusted_grate_hatch', 2)
shaped('manhole_cover', [' I ', 'IPI', ' I '], {'I': 'minecraft:iron_ingot', 'P': P}, f'{NS}:manhole_cover', 2)
# 2.10: framing
shaped('girder_base_plate', ['NPN', 'CCC'], {'N': 'minecraft:iron_nugget', 'P': P, 'C': WC}, f'{NS}:girder_base_plate', 3)
shaped('rusted_bracing', ['P P', ' P ', 'P P'], {'P': P}, f'{NS}:rusted_bracing', 6)
cut(P, f'{NS}:rusted_bracing', 2)
shaped('rusted_purlin', ['PP', 'P ', 'PP'], {'P': P}, f'{NS}:rusted_purlin', 6)
cut(P, f'{NS}:rusted_purlin', 2)
# 2.11: burning barrel
w(D + 'recipe/burning_barrel.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': f'{NS}:rusted_drum'}, {'tag': 'minecraft:coals'}, {'tag': 'minecraft:logs_that_burn'}],
    'result': {'id': f'{NS}:burning_barrel', 'count': 1}})
# 2.12: crates and containers
shaped('weathered_wooden_crate', ['PSP', 'S S', 'PSP'], {'P': '#minecraft:planks', 'S': 'minecraft:stick'}, f'{NS}:weathered_wooden_crate', 2)
w(D + 'recipe/rotting_wooden_crate.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': f'{NS}:weathered_wooden_crate'}, {'tag': 'minecraft:dirt'}], 'result': {'id': f'{NS}:rotting_wooden_crate', 'count': 1}})
shaped('rusted_steel_crate', ['RPR', 'P P', 'RPR'], {'R': RB, 'P': P}, f'{NS}:rusted_steel_crate', 2)
shaped('wire_mesh_crate', ['RFR', 'F F', 'RFR'], {'R': RB, 'F': f'{NS}:chain_link_fence'}, f'{NS}:wire_mesh_crate', 2)
CM = f'{NS}:corrugated_rusted_metal'
for finish, dye in (('red', 'red_dye'), ('blue', 'blue_dye'), ('green', 'green_dye')):
    shaped(f'{finish}_container_wall', ['CCC', 'CDC', 'CCC'], {'C': CM, 'D': f'minecraft:{dye}'}, f'{NS}:{finish}_container_wall', 8)
cut(CM, f'{NS}:bare_container_wall')
for finish in ('red', 'blue', 'green', 'bare'):
    shaped(f'{finish}_container_doors', ['W', 'R', 'W'], {'W': f'{NS}:{finish}_container_wall', 'R': RB}, f'{NS}:{finish}_container_doors', 2)
# 2.13: surfaces
for b, dye in (('red_oxide_plating', 'red_dye'), ('olive_drab_plating', 'green_dye'), ('industrial_blue_plating', 'blue_dye')):
    shaped(b, ['PPP', 'PDP', 'PPP'], {'P': P, 'D': f'minecraft:{dye}'}, f'{NS}:{b}', 8)
cut(P, f'{NS}:rust_through_plating')
w(D + 'recipe/sooty_brick.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': 'minecraft:bricks'}] * 4 + [{'tag': 'minecraft:coals'}], 'result': {'id': f'{NS}:sooty_brick', 'count': 4}})
w(D + 'recipe/firebrick.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': 'minecraft:bricks'}] * 4 + [{'item': 'minecraft:sand'}], 'result': {'id': f'{NS}:firebrick', 'count': 4}})
shaped('breeze_block', ['GC', 'CG'], {'G': 'minecraft:gravel', 'C': 'minecraft:gray_concrete'}, f'{NS}:breeze_block', 4)
cut(f'{NS}:breeze_block', f'{NS}:breeze_screen_block')
for b in PAINTED + ['sooty_brick', 'firebrick', 'breeze_block']:
    cut(f'{NS}:{b}', f'{NS}:{b}_stairs')
    cut(f'{NS}:{b}', f'{NS}:{b}_slab', 2)
    cut(f'{NS}:{b}', f'{NS}:{b}_wall')
    shaped(f'{b}_stairs', ['X  ', 'XX ', 'XXX'], {'X': f'{NS}:{b}'}, f'{NS}:{b}_stairs', 4)
    shaped(f'{b}_slab', ['XXX'], {'X': f'{NS}:{b}'}, f'{NS}:{b}_slab', 6)
    shaped(f'{b}_wall', ['XXX', 'XXX'], {'X': f'{NS}:{b}'}, f'{NS}:{b}_wall', 6)
# 2.14: lights
shaped('sodium_floodlight', ['PGP', ' R '], {'P': P, 'G': 'minecraft:glowstone', 'R': RB}, f'{NS}:sodium_floodlight', 2)
shaped('fluorescent_batten', ['PPP', 'GGG'], {'P': P, 'G': 'minecraft:glass_pane'}, f'{NS}:fluorescent_batten', 6)
w(D + 'recipe/amber_beacon.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': 'minecraft:glowstone_dust'}, {'item': 'minecraft:orange_dye'}, {'item': 'minecraft:glass'}, {'item': RB}],
    'result': {'id': f'{NS}:amber_beacon', 'count': 1}})
# 2.15: props
shaped('gas_cylinders', ['N', 'P', 'P'], {'N': 'minecraft:iron_nugget', 'P': P}, f'{NS}:gas_cylinders', 1)
shaped('wooden_pallet', ['P P', 'SSS'], {'S': '#minecraft:wooden_slabs', 'P': '#minecraft:planks'}, f'{NS}:wooden_pallet', 2)
w(D + 'recipe/oil_puddle.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
    'ingredients': [{'item': 'minecraft:ink_sac'}, {'tag': 'minecraft:coals'}], 'result': {'id': f'{NS}:oil_puddle', 'count': 4}})
for sg, extra in (('sign_high_voltage', ['yellow_dye', 'black_dye']), ('sign_flammable', ['red_dye', 'flint']),
                  ('sign_no_entry', ['red_dye', 'white_dye']), ('sign_danger', ['red_dye', 'black_dye'])):
    w(D + f'recipe/{sg}.json', {'type': 'minecraft:crafting_shapeless', 'category': 'building',
        'ingredients': [{'item': P}] + [{'item': f'minecraft:{e}'} for e in extra], 'result': {'id': f'{NS}:{sg}', 'count': 4}})
shaped('crane_hook', ['C', 'I'], {'C': 'minecraft:chain', 'I': 'minecraft:iron_ingot'}, f'{NS}:crane_hook', 1)
shaped('pulley_block', ['C', 'P', 'N'], {'C': 'minecraft:chain', 'P': P, 'N': 'minecraft:iron_nugget'}, f'{NS}:pulley_block', 1)
print(len(ALL), 'blocks', len(CREATE), 'with Create')
