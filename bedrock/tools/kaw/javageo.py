"""Modelle, die der Export der Java-Mod nicht mitgezeichnet hat (der halb und der ganz aufgeblähte Kugelfisch, der hochrückige Rifffisch): liest die
erzeugten Klassen client/model/geom/*Geometry.java und gibt die Teile so zurück, wie der Export sie schreibt (Kästen mit Ecken und Bildstellen)."""
import re

_NUMBER = r"-?\d+(?:\.\d+)?(?:E-?\d+)?"
_PART = re.compile(r'(\w+)(?:\.getChild\("\w+"\))?\.addOrReplaceChild\("(\w+)", CubeListBuilder\.create\(\)(.*?),\s*PartPose\.(\w+)(?:\(([^)]*)\))?\)', re.S)
_STEP = re.compile(rf"\.texOffs\((\d+), (\d+)\)|\.(mirror)\((false)?\)|\.addBox\(((?:{_NUMBER}F?(?:, )?)+)(?:new CubeDeformation\(([^)]*)\))?\)")
_CORNERS = {(0, -1, 0): (5, 4, 0, 1), (0, 1, 0): (2, 3, 7, 6), (-1, 0, 0): (0, 4, 7, 3), (0, 0, -1): (1, 0, 3, 2), (1, 0, 0): (5, 1, 2, 6), (0, 0, 1): (4, 5, 6, 7)}


def _floats(text):
    return [float(x.strip().rstrip("F")) for x in text.split(",") if x.strip()]


def _box(u, v, box, grow, mirror, size):
    x, y, z, w, h, d = box
    a, b = [x - grow[0], y - grow[1], z - grow[2]], [x + w + grow[0], y + h + grow[1], z + d + grow[2]]
    if mirror:
        a[0], b[0] = b[0], a[0]
    corner = [(a[0], a[1], a[2]), (b[0], a[1], a[2]), (b[0], b[1], a[2]), (a[0], b[1], a[2]), (a[0], a[1], b[2]), (b[0], a[1], b[2]), (b[0], b[1], b[2]), (a[0], b[1], b[2])]
    us, vs = [u, u + d, u + d + w, u + d + w + w, u + d + w + d, u + d + w + d + w], [v, v + d, v + d + h]
    spans = {(0, -1, 0): (us[1], vs[0], us[2], vs[1]), (0, 1, 0): (us[2], vs[1], us[3], vs[0]), (-1, 0, 0): (us[0], vs[1], us[1], vs[2]),
             (0, 0, -1): (us[1], vs[1], us[2], vs[2]), (1, 0, 0): (us[2], vs[1], us[4], vs[2]), (0, 0, 1): (us[4], vs[1], us[5], vs[2])}
    faces = []
    for normal, order in _CORNERS.items():
        u1, v1, u2, v2 = spans[normal]
        at = [(u2, v1), (u1, v1), (u1, v2), (u2, v2)]
        points = [[*corner[i], s / size[0], t / size[1]] for i, (s, t) in zip(order, at)]
        faces.append({"n": [-normal[0] if mirror else normal[0], *normal[1:]], "v": points[::-1] if mirror else points})
    return {"min": [x, y, z], "max": [x + w, y + h, z + d], "faces": faces}


def parts(ctx, name):
    """Die Teile der Klasse `name`, wie sie auch in export/bilder stehen."""
    file = next((ctx.main.parent / "java").glob(f"**/client/model/geom/{name}.java"))
    text = file.read_text(encoding="utf-8")
    size = [int(re.search(rf"TEXTURE_{side} = (\d+)", text).group(1)) for side in ("WIDTH", "HEIGHT")]
    names = dict(re.findall(r'PartDefinition (\w+) = \w+\.addOrReplaceChild\("(\w+)"', text))
    out = [{"name": "root", "at": [0, 0, 0], "rot": [0, 0, 0], "cubes": []}]
    for parent, part, build, pose, numbers in _PART.findall(text):
        cubes, u, v, mirror = [], 0, 0, False
        for tu, tv, flip, off, box, grow in _STEP.findall(build):
            if tu:
                u, v = int(tu), int(tv)
            elif flip:
                mirror = not off
            else:
                more = _floats(grow) if grow else [0]
                cubes.append(_box(u, v, _floats(box), more * 3 if len(more) == 1 else more, mirror, size))
        values = _floats(numbers or "") if pose != "ZERO" else []
        at, rot = (values[:3], values[3:]) if pose == "offsetAndRotation" else (values, []) if pose == "offset" else ([], values)
        out.append({"name": part, "parent": names.get(parent, "root"), "at": at or [0, 0, 0], "rot": rot or [0, 0, 0], "cubes": cubes})
    return out
