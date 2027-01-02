"""Das Glühen der sieben Drachen pulsiert mit ihrer Wut (DragonBossRenderer.glowLevel in Java): je weniger Leben, desto heller und schneller. Holt einer zum Odem aus,
flammt es auf; beim Erwachen schwillt es an, im Tod erlischt es.

In der Haut ist das Leuchten fest eingebacken (entity_looks.py: je durchsichtiger eine Bildstelle, desto mehr leuchtet sie). Darüber liegt hier eine zweite Schicht nur aus
den Flächen, auf denen etwas leuchtet – 28 bis 683 von rund 2000 –, mit eigenem kleinem Blatt. Eine Überlagerung färbt sie dunkler oder glühend hell; in der Mitte sieht man
sie nicht. Was er gerade tut, sagt die Eigenschaft kingdomsatwar:glut (boss/dragons/common.js): 1 er holt aus, 2 in voller Kraft, 3 er stirbt, 4 er erwacht."""
import json
import math

import numpy as np
from PIL import Image

PROPERTY = "query.property('kingdomsatwar:glut')"
#: Ab dieser Leuchtkraft zählt eine Bildstelle; so hell ist das eingebackene Leuchten (glowLevel ohne Wut, im Mittel)
FAINT, CALM = 0.12, 0.82
#: So weit weg lohnt die Schicht noch (Blöcke)
NEAR = 64

V = "variable.glut"
#: Je Bild am Gerät. `_z`: was er tut, `_s`: seit wann, `_w`: seine Wut, `_t`: der Pulsschlag (in Java springt er bei jedem Treffer, weil er aus dem Alter rechnet),
#: `variable.glut`: wie hell, 1 = wie eingebacken, `_a`: wie stark die Überlagerung deckt
LINES = [
    f"{V}_s = {PROPERTY} == {V}_z ? {V}_s + query.delta_time : 0;",
    f"{V}_z = {PROPERTY};",
    f"{V}_w = {V}_z > 2 ? 0 : math.clamp(1 - query.health / math.max(1, query.max_health), 0, 1);",
    f"{V}_t = math.mod({V}_t + query.delta_time * (138 + 344 * {V}_w), 360);",
    f"{V} = 0.82 + 0.18 * math.sin({V}_t) + 0.25 * {V}_w + ({V}_w > 0.7 ? 0.12 + 0.12 * math.sin(query.life_time * 516) : 0);",
    f"{V} = {V} + ({V}_z == 1 ? 0.9 * ({V}_s < 1 ? {V}_s : math.max(0, 5 - 4 * {V}_s)) : 0) + ({V}_z == 2 ? 0.55 + 0.15 * math.sin(query.life_time * 573) : 0);",
    f"{V} = {V} / {CALM} * ({V}_z == 4 ? math.clamp({V}_s / 6, 0.15, 1) : 1) * ({V}_z == 3 ? math.clamp(1.5 - {V}_s / 4, 0, 1) + math.clamp({V}_s * 2 - 14, 0, 1.2) : 1);",
    f"{V}_a = {V} < 1 ? math.min(1 - {V}, 0.9) : math.min(0.9 * {V} - 0.9, 0.85);"]


def layer(main, skin):
    """Die leuchtenden Flächen eines Modells auf einem eigenen Blatt: (Knochen, Blatt)."""
    d = main["description"]
    sx, sy = skin.shape[1] / d["texture_width"], skin.shape[0] / d["texture_height"]
    shine = np.where(skin[..., :3].any(-1), 1 - skin[..., 3] / 255, 0)
    places, kept = {}, {}
    for bone in main["bones"]:
        for cube in bone.get("cubes", []):
            faces = {}
            for side, face in cube["uv"].items() if isinstance(cube.get("uv"), dict) else ():
                (u, v), (w, h) = face["uv"], face["uv_size"]
                x0, x1, y0, y1 = *sorted((u * sx, (u + w) * sx)), *sorted((v * sy, (v + h) * sy))
                if not (shine[round(y0):round(y1), round(x0):round(x1)] > FAINT).any():
                    continue
                box = math.floor(x0 + 1e-6), math.floor(y0 + 1e-6), math.ceil(x1 - 1e-6), math.ceil(y1 - 1e-6)
                places[box] = None
                faces[side] = (box, u * sx, v * sy, w * sx, h * sy)
            if faces:
                kept.setdefault(bone["name"], []).append((cube, faces))
    # Regale: die höchsten zuerst
    wide = max(256 if sum((b[2] - b[0]) * (b[3] - b[1]) for b in places) < 56_000 else 512, *(b[2] - b[0] for b in places))
    x = y = row = 0
    for box in sorted(places, key=lambda b: (b[1] - b[3], b[0] - b[2], b)):
        w, h = box[2] - box[0], box[3] - box[1]
        if x + w > wide:
            x, y, row = 0, y + row, 0
        places[box] = x, y
        x, row = x + w, max(row, h)
    sheet = np.zeros((math.ceil((y + row) / 16) * 16, wide, 4), np.uint8)
    strongest = shine.max()
    for (x0, y0, x1, y1), (x, y) in places.items():
        part, glow = skin[y0:y1, x0:x1], shine[y0:y1, x0:x1]
        sheet[y:y + part.shape[0], x:x + part.shape[1]] = np.dstack([part[..., :3], np.clip(glow / strongest, 0, 1) * 255]).astype(np.uint8) * (glow[..., None] > 0)
    parents = {b["name"]: b.get("parent") for b in main["bones"]}
    needed = set()
    for name in kept:
        while name and name not in needed:
            needed.add(name)
            name = parents[name]
    bones = []
    for bone in main["bones"]:
        if bone["name"] not in needed:
            continue
        cubes = [{**{k: value for k, value in cube.items() if k != "uv"}, "inflate": round(cube.get("inflate", 0) + 0.03, 3),
                  "uv": {side: {"uv": [round(places[box][0] + u - box[0], 3), round(places[box][1] + v - box[1], 3)], "uv_size": [round(w, 3), round(h, 3)]}
                         for side, (box, u, v, w, h) in faces.items()}} for cube, faces in kept.get(bone["name"], [])]
        bones.append({**{k: value for k, value in bone.items() if k in ("name", "parent", "pivot", "rotation")}, **({"cubes": cubes} if cubes else {})})
    return bones, sheet


def hot(sheet) -> list:
    """Glühend: die Farbe seines Leuchtens, zur Hälfte weiß."""
    weight = sheet[..., 3:].astype(float)
    color = (sheet[..., :3] * weight).sum((0, 1)) / max(1, weight.sum())
    return [round(0.52 * c / max(1, color.max()) + 0.48, 3) for c in color]


def run(ctx, names) -> None:
    count = 0
    for name in names:
        files = [ctx.rp / f"{folder}/{name}.{kind}.json" for folder, kind in (("models/entity", "geo"), ("entity", "entity"), ("render_controllers", "render_controllers"))]
        if not name.endswith("_dragon_boss") or not all(file.is_file() for file in files):
            continue
        shapes, client, ways = (json.loads(file.read_text(encoding="utf-8")) for file in files)
        whole, way = f"geometry.kaw.{name}", f"controller.render.kaw.{name}"
        main = next(g for g in shapes["minecraft:geometry"] if g["description"]["identifier"] == whole)
        with Image.open(ctx.rp / f"textures/kaw/entity/{name}.png") as image:
            bones, sheet = layer(main, np.asarray(image.convert("RGBA")))
        target = ctx.rp / f"textures/kaw/entity/{name}_glut.png"
        ctx._make_room(target)
        Image.fromarray(sheet, "RGBA").save(target, optimize=True)
        shapes["minecraft:geometry"] = [g for g in shapes["minecraft:geometry"] if g["description"]["identifier"] != f"{whole}.glut"] + [
            {"description": {**main["description"], "identifier": f"{whole}.glut", "texture_width": sheet.shape[1], "texture_height": sheet.shape[0]}, "bones": bones}]
        ways["render_controllers"][f"{way}.glut"] = {
            "geometry": "Geometry.glut", "materials": [{"*": "Material.glut"}], "textures": ["Texture.glut"], "ignore_lighting": True, "is_hurt_color": {"r": 1.0, "g": 1.0, "b": 1.0, "a": 0.0},
            "overlay_color": {**{c: f"{V} < 1 ? 0 : {value}" for c, value in zip("rgb", hot(sheet))}, "a": f"{V}_a"}}
        d = client["minecraft:client_entity"]["description"]
        d["materials"]["glut"], d["textures"]["glut"], d["geometry"]["glut"] = "entity_alphablend", f"textures/kaw/entity/{name}_glut", f"{whole}.glut"
        seen = next((r[way] for r in d["render_controllers"] if isinstance(r, dict) and way in r), "1")     # (versteckt ihn das Script, geht auch das Glühen mit)
        d["render_controllers"] = [r for r in d["render_controllers"] if f"{way}.glut" not in (r if isinstance(r, dict) else [r])] + [{f"{way}.glut": f"({seen}) && query.distance_from_camera < {NEAR}"}]
        scripts = d.setdefault("scripts", {})
        mine = tuple(f"{V}{end} = " for end in ("", "_s", "_z", "_w", "_t", "_a"))
        scripts["pre_animation"] = [line for line in scripts.get("pre_animation", []) if not line.startswith(mine)] + LINES
        scripts["initialize"] = [line for line in scripts.get("initialize", []) if not line.startswith(mine)] + [f"{V}{end} = {start};" for end, start in (("", 1), ("_s", 9), ("_z", 0), ("_w", 0), ("_t", 0), ("_a", 0))]
        for file, data in zip(files, (shapes, client, ways)):
            ctx.rewrite("rp", file.relative_to(ctx.rp).as_posix(), data)
        count += 1
    ctx.report(f"{count} Drachen glühen mit ihrer Wut")
