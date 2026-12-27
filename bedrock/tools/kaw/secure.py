"""Sicher: Nichts, was der Client rechnet, darf ins Leere greifen – das schriebe auf dem Gerät eine Zeile ins Inhaltsprotokoll, unter Umständen in jedem Bild
(tools/pruefe_geraet.py zählt nach). Läuft am Ende des Baus (common.finish).

1. Teilchen bekommen vieles vom Script (Farbe, Größe, Zahl). Damit auch dann alles gesetzt ist, wenn eines fehlt, beginnt jedes mit einem Grundwert dafür:
   `variable.size = variable.size ?? 1;`.
2. Bewegungen drehen an Knochen, die keines der Wesen hat, die sie benutzen (Kleider und Beiwerk anderer Gestalten): Diese Kanäle fallen weg.
3. Speer und Dreizack von Minecraft fragen in jedem Bild ihren Träger, wie er sie hält. Zombies, Ertrunkene, Piglins und alle eigenen Wesen mit Händen
   antworten darauf: Die Werte sind gesetzt und für andere lesbar („public“), wie bei Mojangs eigenen Wesen.
4. Ein Block darf in seinen Zuständen nicht zwischen deckendem und durchsichtigem Stoff wechseln (der Server meldet es als Fehler, am Gerät drohen
   Darstellungsfehler). Türen, Statuen und Altäre, die das taten, bekommen überall den durchsichtigen – mit einem Bild ohne Löcher sieht er gleich aus.
5. Flügel, Häute und Blätter sind Quader ohne Dicke: Ihre zwei Seiten liegen genau aufeinander. Zeichnet der Stoff beide und tragen sie verschiedene Bilder,
   gewinnt je Bildpunkt mal die eine, mal die andere – es flimmert, sobald sich etwas bewegt. Solche bekommen einen Hauch Dicke (THIN).
6. Dasselbe geschieht, wo sich zwei Quader eines Modells in einer Ebene überdecken: gekreuzte Balken, Platten, Flughäute. layers.py staffelt sie.
7. Leuchtende Teilchen (`particles_add`) addieren ihr Bild zu dem, was dahinter ist; Schwarz ändert also nichts – solange kein Nebel dazwischen ist. Der mischt seine Farbe auch in den
   schwarzen Grund, und dann leuchtet die ganze Fläche: So standen über der Schattenwelt statt der Sterne riesige helle Vielecke (Film des Nutzers vom 26.12.2026). Darum steht die
   Helligkeit eines solchen Bilds immer in seiner Deckkraft."""
import json
import math
from collections import defaultdict

import numpy as np
from PIL import Image

from formeln import particle_needs

from . import layers

#: was ohne Angabe 1 ist (alles andere 0): Maße, Zahl und Dauer
ONE = {"alpha", "size", "n", "count", "life", "radius", "height", "width", "range", "len", "span", "turns", "s0", "s1", "r1"}

#: danach fragen Speer (animation.spear.held_third_person) und Dreizack (controller.animation.trident.wield) ihren Träger
ASKED = ("is_brandishing_spear", "tp_melee_spear_attack_attachable_position_z", "tp_melee_spear_use_attachable_rotation_z")


def start(name: str, parts: set) -> str:
    """Der Grundwert einer Variable; eine mit Teilen (Farbe, Richtung) wie bei Mojangs Trankspritzern."""
    if not parts:
        return f"variable.{name} = variable.{name} ?? {1 if name in ONE else 0};"
    value = "1.0" if parts & set("rgb") else "0.0"
    return f"variable.{name} ?? {{ {' '.join(f'variable.{name}.{p} = {value};' for p in sorted(parts, key='rgbaxyz'.find))} }};"


def particles(ctx) -> int:
    changed = 0
    for file in sorted((ctx.rp / "particles").rglob("*.json")) if (ctx.rp / "particles").is_dir() else ():
        data = json.loads(file.read_text(encoding="utf-8"))
        needs = particle_needs(data["particle_effect"])
        if needs:
            first = data["particle_effect"]["components"].setdefault("minecraft:emitter_initialization", {})
            first["creation_expression"] = " ".join([*(start(name, needs[name]) for name in sorted(needs)), first.get("creation_expression", "")]).strip()
            ctx.write("rp", file.relative_to(ctx.rp).as_posix(), data)
            changed += 1
    return changed


def lights(ctx) -> int:
    """Gibt den Bildern leuchtender Teilchen ihre Helligkeit als Deckkraft: Ohne Nebel sieht es gleich aus, mit Nebel bleibt der Grund durchsichtig."""
    use = defaultdict(set)
    for file in (ctx.rp / "particles").rglob("*.json"):
        look = json.loads(file.read_text(encoding="utf-8"))["particle_effect"]["description"]["basic_render_parameters"]
        use[look["texture"]].add(look["material"])
    changed = 0
    for name, stuff in sorted(use.items()):
        file = ctx.rp / f"{name}.png"
        if stuff != {"particles_add"} or not file.is_file():
            continue
        picture = np.asarray(Image.open(file).convert("RGBA")).astype(float)
        bright = picture[..., :3].max(-1)
        if not ((picture[..., 3] > 0) & (bright < 250)).any():
            continue
        color = np.where(bright[..., None] > 0, picture[..., :3] * 255 / np.maximum(bright, 1)[..., None], 0)
        done = np.dstack([color, picture[..., 3] * bright / 255])
        ctx._make_room(file)
        Image.fromarray(np.rint(done).astype(np.uint8), "RGBA").save(file)
        changed += 1
    return changed


def bones(ctx) -> int:
    """Kanäle an Knochen, die es bei niemandem gibt, der die Bewegung angemeldet hat. Nur die eigenen Bewegungen eines Wesens (`animation.kaw.<wesen>.…`):
    Gemeinsame (krieg, leute …) spielen Scripts auch auf Spielern, und die haben andere Knochen. Was ein Attachable bewegt, bleibt unberührt: Dort meinen
    Kanäle auch Knochen des Trägers."""
    shapes, users, worn_moves = {}, defaultdict(list), set()
    for file in (ctx.rp / "models").rglob("*.json"):
        for g in json.loads(file.read_text(encoding="utf-8")).get("minecraft:geometry", []):
            shapes[g["description"]["identifier"]] = {b["name"].lower() for b in g.get("bones", [])}
    for folder, key in (("entity", "minecraft:client_entity"), ("attachables", "minecraft:attachable")):
        for file in (ctx.rp / folder).glob("*.json") if (ctx.rp / folder).is_dir() else ():
            d = json.loads(file.read_text(encoding="utf-8"))[key]["description"]
            for move in set(d.get("animations", {}).values()):
                if folder == "attachables":
                    worn_moves.add(move)
                users[move].append((d["identifier"].split(":")[-1], list(d.get("geometry", {}).values())))
    dropped = 0
    for file in sorted((ctx.rp / "animations").rglob("*.json")):
        data, before = json.loads(file.read_text(encoding="utf-8")), dropped
        for name, move in data.get("animations", {}).items():
            worn = [g for _, own in users[name] for g in own]
            if name in worn_moves or name.split(".")[2] not in {who for who, _ in users[name]} or not move.get("bones") or any(g not in shapes for g in worn):          # (oder ein Modell von Minecraft)
                continue
            have = set().union(*(shapes[g] for g in worn))
            gone = [b for b in move["bones"] if b.lower() not in have]
            for b in gone:
                del move["bones"][b]
            dropped += len(gone)
            if not move["bones"]:          # eine leere Liste liest das Spiel nicht – und verwirft dann die ganze Datei (tools/formelprobe.py)
                del move["bones"]
        if dropped > before:
            ctx.write("rp", file.relative_to(ctx.rp).as_posix(), data)
    return dropped


def bearers(ctx) -> int:
    """Alle, die etwas in die Hand nehmen können, sagen, wie sie einen Speer halten: gar nicht besonders."""
    changed = 0
    for file in sorted((ctx.rp / "entity").glob("*.json")) if (ctx.rp / "entity").is_dir() else ():
        data = json.loads(file.read_text(encoding="utf-8"))
        d = data["minecraft:client_entity"]["description"]
        scripts = d.setdefault("scripts", {})
        if not d.get("enable_attachables") or set(ASKED) <= {k.removeprefix("variable.") for k in scripts.get("variables", {})}:
            continue
        scripts["variables"] = {**scripts.get("variables", {}), **{f"variable.{v}": "public" for v in ASKED}}
        scripts["initialize"] = [*(f"variable.{v} = 0;" for v in ASKED), *scripts.get("initialize", [])]
        ctx.write("rp", file.relative_to(ctx.rp).as_posix(), data)
        changed += 1
    return changed


def stuffs(ctx) -> int:
    changed = 0
    for file in sorted((ctx.bp / "blocks").rglob("*.json")):
        data = json.loads(file.read_text(encoding="utf-8"))
        block = data["minecraft:block"]
        faces = [face for part in (block, *block.get("permutations", [])) for face in part.get("components", {}).get("minecraft:material_instances", {}).values() if isinstance(face, dict)]
        methods = {face.get("render_method", "opaque") for face in faces}
        if len(methods) < 2 or "opaque" not in methods:
            continue
        clear = "blend" if "blend" in methods else sorted(methods - {"opaque"})[0]
        for face in faces:
            face["render_method"] = clear
        ctx.write("bp", file.relative_to(ctx.bp).as_posix(), data)
        changed += 1
    return changed


#: So weit rücken die zwei Seiten einer flachen Haut auseinander (je Seite, Bildpunkte): nicht zu sehen, aber bis in siebzig Blöcke Entfernung genug
THIN = .05


def sample(image, field, scale):
    """16 × 16 Proben aus einem Feld (u, v, Breite, Höhe) des Bildes (Maße in Einheiten des Modells, auch gespiegelt)."""
    x, y = ((np.arange(16) + .5) / 16 * d + a for a, d in zip(field[:2], field[2:]))
    return image[np.clip((y * scale).astype(int), 0, image.shape[0] - 1)][:, np.clip((x * scale).astype(int), 0, image.shape[1] - 1)]


def differs(cube: dict, image, scale, mirrored=False) -> bool:
    """Ein Quader ohne Dicke, der vorn anders aussieht als hinten? Es genügt ein Fleck: Auf der Flughaut eines Drachen sind oben und unten nur die Adern verschieden."""
    size = cube["size"]
    if min(size) + 2 * cube.get("inflate", 0) > layers.SAME or "uv" not in cube or sum(v > layers.SAME for v in size) < 2:
        return False
    axis = size.index(min(size))
    spots, names = layers.fields(cube, mirrored), (("east", "west"), ("up", "down"), ("north", "south"))[axis]
    if not all(n in spots for n in names):
        return False
    one, two = (sample(image, spots[n], scale) for n in names)
    two = two[::-1] if axis == 1 else two[:, ::-1]          # dieselbe Stelle der Haut: Von hinten läuft das Bild andersherum, von unten steht es auf dem Kopf
    apart = (one[..., 3] > 10) & (two[..., 3] > 10) & (np.abs(one[..., :3].astype(int) - two[..., :3]).max(-1) > layers.COLOR)
    return float(apart.mean()) * math.prod(v for i, v in enumerate(size) if i != axis) >= layers.SHARE


def drawn(ctx) -> tuple:
    """(Modell -> alle Bilder, mit denen es gezeichnet wird; Modelle, deren Stoff von jeder Fläche nur die Vorderseite zeigt)"""
    from pruefe_flaechen import Pack
    pack, pictures, stuffs = Pack(ctx.out), defaultdict(dict), defaultdict(set)
    fresh = {shape for shape, file in pack.files.items() if file not in ctx.from_base}          # (das Grundpaket ist schon gestaffelt)
    for folder, key in (("entity", "minecraft:client_entity"), ("attachables", "minecraft:attachable")):
        for *_, marks in pack.creatures(folder, key, fresh):
            for shape, path, _, stuff, _ in marks:
                pictures[shape][path] = pack.image(path) if path else None
                stuffs[shape].add("one_sided" in stuff)
    return {shape: [image for image in found.values() if image is not None] for shape, found in pictures.items()}, {shape for shape, one in stuffs.items() if one == {True}}


def planes(ctx) -> tuple:
    """Gibt zurück, wie viele Häute Dicke bekamen und wie viele Quader gestaffelt wurden."""
    (pictures, single), memory, thin, lifted = drawn(ctx), layers.Memory(), 0, 0
    for file in sorted(set((ctx.rp / "models/entity").rglob("*.json")) - ctx.from_base):
        data, changed = json.loads(file.read_text(encoding="utf-8")), False
        for g in data.get("minecraft:geometry", []):
            shape = g["description"]["identifier"]
            images = pictures.get(shape)
            if not images:
                continue
            for bone in g.get("bones", []) if shape not in single else ():
                for cube in bone.get("cubes", []):
                    if min(cube["size"]) < layers.SAME and any(differs(cube, image, image.shape[1] / g["description"]["texture_width"], bone.get("mirror", False)) for image in images):
                        cube["inflate"] = THIN
                        thin, changed = thin + 1, True
            if levels := memory.ask(g, images):
                layers.spread(g, levels)
                lifted, changed = lifted + len(levels), True
        if changed:
            ctx.write("rp", file.relative_to(ctx.rp).as_posix(), data)
    lifted += blocks(ctx, memory)
    memory.save()
    return thin, lifted


#: Mit so vielen verschiedenen Bildern wird ein Blockmodell höchstens geprüft
MANY = 30


def blocks(ctx, memory) -> int:
    """Staffelt die Quader der Blockmodelle. Blendet ein Block Knochen je Zustand aus, zählen nur Quader desselben Knochens: Die anderen sieht man nie zugleich."""
    terrain, sheets, used, lifted = ctx.terrain_textures, {}, {}, 0

    def sheet(name):
        if name not in sheets:
            path = (terrain.get(name) or {}).get("textures")
            while isinstance(path, list):
                path = path[0]
            file = ctx.rp / f"{path.get('path') if isinstance(path, dict) else path}.png"
            sheets[name] = np.asarray(Image.open(file).convert("RGBA")) if file.is_file() else None
        return sheets[name]
    fresh = sorted(set((ctx.rp / "models/blocks").rglob("*.json")) - ctx.from_base)
    for file in sorted((ctx.bp / "blocks").rglob("*.json")) if fresh else ():
        block = json.loads(file.read_text(encoding="utf-8"))["minecraft:block"]
        base = block.get("components", {})
        for part in (base, *(p.get("components", {}) for p in block.get("permutations", []))):
            shape = part.get("minecraft:geometry")
            shape = shape if isinstance(shape, dict) else {"identifier": shape}
            if shape.get("identifier"):          # viele Blöcke teilen sich ein Modell (Stufen, Statuen): Es muss mit den Bildern von jedem gut aussehen
                stuffs_, whole = used.setdefault(shape["identifier"], ({}, True))
                stuff = part.get("minecraft:material_instances") or base.get("minecraft:material_instances") or {}
                stuffs_[json.dumps(stuff, sort_keys=True)] = stuff
                used[shape["identifier"]] = stuffs_, whole and "bone_visibility" not in shape
    for file in fresh:
        data, changed = json.loads(file.read_text(encoding="utf-8")), False
        for g in data.get("minecraft:geometry", []):
            stuffs_, whole = used.get(g["description"]["identifier"], ({}, True))
            if sum(len(b.get("cubes", [])) for b in g.get("bones", [])) < 2:
                continue
            for stuff in list(stuffs_.values())[:MANY]:
                def sheet_of(name, stuff=stuff):
                    face = stuff.get(name, stuff.get("*"))
                    while isinstance(face, str):
                        face = stuff.get(face)
                    return sheet(face["texture"]) if isinstance(face, dict) and "texture" in face else None
                work, image = layers.one_sheet(g, sheet_of)
                if work and (levels := memory.ask(work, [image], whole)):
                    layers.spread(g, levels)
                    lifted, changed = lifted + len(levels), True
        if changed:
            ctx.write("rp", file.relative_to(ctx.rp).as_posix(), data)
    return lifted


def run(ctx) -> None:
    thin, lifted = planes(ctx)
    ctx.report(f"{particles(ctx)} Teilchen mit Grundwerten, {bones(ctx)} Kanäle an fehlenden Knochen entfernt, {bearers(ctx)} Wesen antworten Speer und Dreizack, "
               f"{stuffs(ctx)} Blöcke mit einheitlichem Stoff, {lights(ctx)} leuchtende Bilder mit durchsichtigem Grund, {thin} flache Häute mit einem Hauch Dicke, {lifted} Quader gestaffelt")
