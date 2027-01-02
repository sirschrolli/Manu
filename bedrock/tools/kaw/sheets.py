"""Schneidet leere Fläche von den Bildern der Wesen und des Anlegbaren ab (letzter Schritt des Baus, aus common.finish).

Der Umwandler legt die Flächen eines Modells auf ein Blatt, dessen Höhe auf die nächste Zweierpotenz aufgeht – oft steht mehr als die Hälfte leer. Für die
Größe des Pakets ist das gleich, für das Gerät nicht: Beim ersten Anblick packt es jedes Blatt ganz aus (eine Spinne: viermal 1024 × 512). Hier wird unten
abgeschnitten, was weder bemalt ist noch von einem Modell benutzt wird, und das Modell nennt dieselbe neue Höhe. Weil Modelle ihre Ausschnitte in Bildpunkten
angeben, bleibt jeder Bildpunkt genau dort, wo er war.

Zusammen behandelt wird, was zusammengehört: alle Modelle und Bilder, die ein Wesen miteinander benutzen kann (auch über mehrere Wesen hinweg). Unangetastet
bleibt, was sich in Bildern bewegt (uv_anim), was auch anderswo gebraucht wird (Teilchen, Oberfläche, Blöcke) und was dem Spiel gehört."""
import json
import math
import re
from collections import defaultdict

from PIL import Image

#: Auf so viele Bildpunkte geht die neue Höhe auf; kleinere Blätter lohnen nicht
GRID, SMALL = 16, 64


def lowest(geometry: dict) -> float:
    """Der unterste Bildpunkt, den ein Modell benutzt."""
    low = 0
    for bone in geometry.get("bones", []):
        for cube in bone.get("cubes", []):
            uv = cube.get("uv")
            if isinstance(uv, dict):
                for face in uv.values():
                    v, h = face["uv"][1], face.get("uv_size", [0, 0])[1]
                    low = max(low, v, v + h)
            elif uv:
                low = max(low, uv[1] + math.ceil(cube["size"][2]) + math.ceil(cube["size"][1]))
    return low


def run(ctx) -> None:
    rp = ctx.rp
    if not (rp / "entity").is_dir():
        return
    models, files = {}, {}
    for file in sorted((rp / "models").rglob("*.json")):
        data = json.loads(file.read_text(encoding="utf-8"))
        for geometry in data.get("minecraft:geometry", []):
            models[geometry["description"]["identifier"]] = geometry
            files[geometry["description"]["identifier"]] = (file, data)
    moving = set()
    for file in (rp / "render_controllers").rglob("*.json"):
        moving |= {name for name, own in json.loads(file.read_text(encoding="utf-8")).get("render_controllers", {}).items() if "uv_anim" in own}
    # Was auch anderswo als Bild dient
    elsewhere = set()
    for folder in ("particles", "ui", "textures", "render_controllers", "fogs"):
        for file in (rp / folder).rglob("*.json") if (rp / folder).is_dir() else ():
            if file.name != "textures_list.json":
                elsewhere |= set(re.findall(r'"(textures/kaw/[\w/.-]+)"', file.read_text(encoding="utf-8")))
    parent = {}

    def root(x):
        while parent.setdefault(x, x) != x:
            x = parent[x]
        return x

    fixed, sizes = set(), {}
    for folder, key in (("entity", "minecraft:client_entity"), ("attachables", "minecraft:attachable")):
        for file in sorted((rp / folder).glob("*.json")) if (rp / folder).is_dir() else ():
            d = json.loads(file.read_text(encoding="utf-8"))[key]["description"]
            shapes, pictures = set(d.get("geometry", {}).values()), {p for p in d.get("textures", {}).values() if p.startswith("textures/kaw/")}
            # ein Bild des Spiels auf einem eigenen Modell: Dessen Höhe steht fest (der Glanz verzauberter Dinge läuft ohnehin über alles hinweg)
            foreign = any(not p.startswith(("textures/kaw/", "textures/misc/")) for p in d.get("textures", {}).values())
            renders = {next(iter(r)) if isinstance(r, dict) else r for r in d.get("render_controllers", [])}
            for path in pictures:
                if path not in sizes and (rp / f"{path}.png").is_file():
                    with Image.open(rp / f"{path}.png") as image:
                        sizes[path] = image.size
            for shape in shapes:
                if shape not in models:
                    fixed |= {("bild", p) for p in pictures}                 # ein Modell des Spiels: Dessen Maße gelten
                    continue
                if foreign:
                    parent.setdefault(("modell", shape), ("modell", shape))
                    fixed.add(("modell", shape))
                about = models[shape]["description"]
                wide, high = about.get("texture_width", 0), about.get("texture_height", 0)
                # Ein Bild in genau diesen Maßen ist seines; nur wenn es keines gibt, kommt ein feineres mit denselben Verhältnissen in Frage
                exact = any(sizes.get(path) == (wide, high) for path in pictures)
                for path in pictures:
                    size = sizes.get(path)
                    if size and wide and high and (size == (wide, high) if exact else size[0] * high == size[1] * wide):
                        parent[root(("bild", path))] = root(("modell", shape))
                        if renders & moving or path in elsewhere:
                            fixed.add(("modell", shape))
    groups = defaultdict(list)
    for x in list(parent):
        groups[root(x)].append(x)
    held = {root(x) for x in fixed if x in parent}
    before = after = count = 0
    changed = {}
    for top, members in groups.items():
        shapes, pictures = [n for kind, n in members if kind == "modell"], [n for kind, n in members if kind == "bild"]
        old = sum(sizes[p][0] * sizes[p][1] * 4 for p in pictures)
        before, after = before + old, after + old
        heights = {models[s]["description"]["texture_height"] for s in shapes}
        if top in held or len(heights) != 1 or not pictures or (high := heights.pop()) < SMALL:
            continue
        need = max(lowest(models[s]) for s in shapes)
        for path in pictures:
            with Image.open(rp / f"{path}.png") as image:
                box = image.convert("RGBA").getchannel("A").getbbox()
                need = max(need, (box[3] if box else 0) * high / sizes[path][1])
        new = math.ceil(need / GRID) * GRID
        if new >= high or any(sizes[p][1] * new % high for p in pictures):
            continue
        for path in pictures:
            target = rp / f"{path}.png"
            with Image.open(target) as image:
                cut = image.crop((0, 0, image.width, sizes[path][1] * new // high))
                cut.load()
            ctx._make_room(target)
            cut.save(target, optimize=True)
            after -= sizes[path][0] * (sizes[path][1] - cut.height) * 4
            count += 1
        for shape in shapes:
            models[shape]["description"]["texture_height"] = new
            file, data = files[shape]
            changed[file] = data
    for file, data in changed.items():
        ctx.write("rp", file.relative_to(rp).as_posix(), data)
    if count:
        ctx.report(f"{count} Bilder von Wesen und Anlegbarem ohne leere Fläche: ausgepackt {before / 1e6:.0f} -> {after / 1e6:.0f} MB")
