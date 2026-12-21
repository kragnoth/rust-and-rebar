"""The 26.1.2 shape of our data files. make_data.py describes everything the way 1.21.1 had it; its writer passes each file
through convert() here, so one generator serves both and what changed between the versions is in one place.

Run on its own (python3 dev/format_26.py, from the repo root) it converts the files already in src/main/resources."""
import copy
import glob
import json
import math
import os

NS = 'rustandrebar'
R = 'src/main/resources/'
RENAMED = {
    'minecraft:chain': 'minecraft:iron_chain',
    # Create's blocks come from Slagworks on 26.1.2, and so does Tarbound's tar
    'create:shaft': 'slagworks:shaft', 'create:cogwheel': 'slagworks:cogwheel', 'create:large_cogwheel': 'slagworks:large_cogwheel',
    'tarbound:tar_bucket': 'slagworks:tar_bucket',
}
MODS = {'create': 'slagworks', 'tarbound': 'slagworks'}
# paintbrush and roller: layer 1 (bristles, sleeve) takes the colour they're loaded with, or this one when clean
BRUSHES = {'paintbrush': 0xCDBB96, 'paint_roller': 0xE4E0D4}


def renamed(o):
    if isinstance(o, dict):
        return {k: MODS.get(v, v) if k == 'modid' else renamed(v) for k, v in o.items()}
    if isinstance(o, list):
        return [renamed(v) for v in o]
    return RENAMED.get(o, o) if isinstance(o, str) else o


def ingredient(i):
    """{"item": x} is now "x", {"tag": x} is "#x"."""
    if isinstance(i, list):
        return [ingredient(v) for v in i]
    if isinstance(i, dict):
        return i['item'] if 'item' in i else '#' + i['tag']
    return i


def default_uv(d, a, b):
    """The game's own UV for a face without one (FaceBakery.defaultFaceUV)."""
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
    """26.1 won't bake a face whose UVs leave the texture, as they do by default on parts reaching out of their block
    (beam ends, proud rivets). For the big sheets it's all the same: TiledModel works theirs out from the world."""
    for e in model.get('elements', []):
        for d, f in e['faces'].items():
            uv = f.get('uv') or default_uv(d, e['from'], e['to'])
            if min(uv) < 0 or max(uv) > 16:
                f['uv'] = on_sprite(uv)


def convert(path, obj):
    """What to write for the file the generator calls ``path``: a list of (path, object)."""
    if '/recipe/' in path:
        obj = renamed(obj)
        for k in ('ingredient', 'ingredients'):
            if k in obj:
                obj[k] = ingredient(obj[k])
        if 'key' in obj:
            obj['key'] = {k: ingredient(v) for k, v in obj['key'].items()}
    elif '/loot_table/' in path:
        obj = renamed(obj)
    elif '/data/create/' in path:
        if path.endswith('water_wheel_planks.json'):
            return []  # Slagworks' water wheels don't take other planks
        path = path.replace('/data/create/', '/data/slagworks/')
    elif '/models/' in path:
        obj = {k: v for k, v in obj.items() if k != 'render_type'}  # the game goes by the texture's own transparency now
        obj = copy.deepcopy(obj)
        fit_uvs(obj)
        if '/models/item/' in path:
            name = os.path.basename(path)[:-5]
            return [(path, obj), (path.replace('/models/item/', '/items/'), {'model': item(name, obj)})]
    return [(path, obj)]


def item(name, model):
    """The item definition (assets/<ns>/items): flat icons draw as they are, blocks through our big-texture model."""
    if not model['parent'].startswith('minecraft:item/'):
        return {'type': f'{NS}:tiled', 'model': f'{NS}:item/{name}'}
    out = {'type': 'minecraft:model', 'model': f'{NS}:item/{name}'}
    if name in BRUSHES:
        out['tints'] = [{'type': 'minecraft:constant', 'value': 0xFFFFFF}, {'type': f'{NS}:brush_paint', 'clean': BRUSHES[name]}]
    return out


def write(path, obj):
    for p, o in convert(path, obj):
        os.makedirs(os.path.dirname(p), exist_ok=True)
        with open(p, 'w') as f:
            f.write(json.dumps(o, indent=2) + '\n')


if __name__ == '__main__':
    for f in sorted(glob.glob(R + '**/*.json', recursive=True)):
        with open(f) as fh:
            o = json.load(fh)
        out = convert(f, o)
        if f not in [p for p, _ in out]:
            os.remove(f)
        if out != [(f, o)]:
            write(f, o)
