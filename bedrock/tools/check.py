"""Prüft ein gebautes Paket, ohne dass ein Spiel läuft: check.py ZIEL [--kurz]

1. Wesen, Gegenstände, Blöcke … gegen die Schemata von Mojang (wie streng der Server ist: unbekannte Felder sind Fehler)
2. Verweise: Modelle, Bewegungen, Steuerungen, Bilder, Beutetabellen, Kennungen; alle Texte (pruefe_texte.py)
3. Molang: nur Abfragen und Rechenarten, die es gibt; Klammern schließen
4. Scripts: bekannte Fallen (README, „Falle“)
5. Stille Fehler: was erst auf dem Gerät eine Zeile ins Inhaltsprotokoll schriebe (pruefe_geraet.py)
6. Gestalt: Köpfe, Junge und Haltungen am Boden (pruefe_gestalt.py)
7. Größe: was ein Handy laden muss

Die Schemata und Listen liest es aus einer Kopie von Mojangs „bedrock-samples“ (Umgebungsvariable BEDROCK_SAMPLES); ohne sie entfällt Teil 1."""
import ids as identifiers
import json
import os
import re
import shutil
import subprocess
import sys
from collections import Counter
from functools import lru_cache
from pathlib import Path
from urllib.parse import unquote

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import klangnamen  # noqa: E402
import pruefe_geraet  # noqa: E402
import pruefe_gestalt  # noqa: E402
import pruefe_texte  # noqa: E402
import pruefe_zustand  # noqa: E402
from kaw import anzeigen, blockmasse, jsonui, schichten  # noqa: E402
from kaw import audio  # noqa: E402

SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples"))
SCHEMAS = SAMPLES / "metadata/json_schemas"
problems, notes = [], []


def version(text):
    return tuple(int(x) for x in re.findall(r"\d+", str(text))[:3])


# ---------------------------------------------------------------------------------------------- Schemata


@lru_cache(maxsize=None)
def schema(path):
    return json.loads((SCHEMAS / path).read_text(encoding="utf-8"))


@lru_cache(maxsize=None)
def catalog(area):
    """Name -> [(Version, Datei)] für alle Schemata eines Bereichs (etwa server/entity)."""
    found = {}
    for file in (SCHEMAS / area).rglob("*.json"):
        v = file.parent.name
        if re.match(r"\d", v):
            found.setdefault(file.stem, []).append((version(v), file.relative_to(SCHEMAS).as_posix()))
    return {k: sorted(v) for k, v in found.items()}


def newest(area, name, limit):
    fitting = [f for v, f in catalog(area).get(name, []) if v <= limit]
    return fitting[-1] if fitting else None


def resolve(ref, base):
    target, _, pointer = ref.partition("#")
    file = base if not target else unquote(target)
    if target and not target.startswith("/"):
        file = (Path(base).parent / unquote(target)).as_posix()
        parts = []
        for p in file.split("/"):
            if p == "..":
                parts.pop()
            elif p != ".":
                parts.append(p)
        file = "/".join(parts)
    file = file.lstrip("/")
    node = schema(file)
    for step in [s for s in pointer.split("/") if s]:
        node = node[unquote(step)]
    return node, file


TYPES = {"object": dict, "array": list, "string": str, "boolean": bool, "null": type(None)}


def fits(value, node, base, path, depth=0):
    """Fehler als Liste von Texten; leer, wenn der Wert passt."""
    if node is True or node == {} or depth > 40:
        return []
    if "$ref" in node:
        try:
            target, file = resolve(node["$ref"], base)
        except (FileNotFoundError, KeyError):
            return []
        return fits(value, target, file, path, depth + 1)
    for key in ("oneOf", "anyOf"):
        if key in node:
            tries = [fits(value, option, base, path, depth + 1) for option in node[key]]
            if any(not t for t in tries):
                break
            return min(tries, key=len)
    if "allOf" in node:
        errors = [e for option in node["allOf"] for e in fits(value, option, base, path, depth + 1)]
        if errors:
            return errors
    kind = node.get("type")
    if kind:
        kinds = kind if isinstance(kind, list) else [kind]
        ok = False
        for k in kinds:
            if k in ("number", "integer"):
                ok |= isinstance(value, (int, float)) and not isinstance(value, bool) and (k == "number" or float(value) == int(value))
            else:
                ok |= isinstance(value, TYPES[k])
        if not ok:
            return [f"{path}: {json.dumps(value, ensure_ascii=False)[:60]} ist kein(e) {kind}"]
    if "enum" in node and value not in node["enum"]:
        return [f"{path}: {value!r} gibt es nicht ({', '.join(map(str, node['enum'][:12]))})"]
    errors = []
    if isinstance(value, (int, float)) and not isinstance(value, bool):
        if "minimum" in node and value < node["minimum"] or "exclusiveMinimum" in node and value <= node["exclusiveMinimum"]:
            errors.append(f"{path}: {value} ist zu klein")
        if "maximum" in node and value > node["maximum"]:
            errors.append(f"{path}: {value} ist zu groß")
    if isinstance(value, dict):
        known = node.get("properties", {})
        for name in node.get("required", []):
            if name not in value:
                errors.append(f"{path}: {name} fehlt")
        for name, inner in value.items():
            if name in known:
                errors += fits(inner, known[name], base, f"{path}.{name}", depth + 1)
            elif "patternProperties" in node:
                pattern = next((p for p in node["patternProperties"] if re.search(p, name)), None)
                if pattern is not None:
                    errors += fits(inner, node["patternProperties"][pattern], base, f"{path}.{name}", depth + 1)
            elif isinstance(node.get("additionalProperties"), dict):
                errors += fits(inner, node["additionalProperties"], base, f"{path}.{name}", depth + 1)
            elif kind == "object" and "oneOf" not in node and "anyOf" not in node and known is not None and node.get("additionalProperties") is not True:
                errors.append(f"{path}: Feld {name} gibt es nicht" + (f" (nur {', '.join(sorted(known)[:14])})" if known else ""))
    if isinstance(value, list) and isinstance(node.get("items"), dict):
        for i, inner in enumerate(value):
            errors += fits(inner, node["items"], base, f"{path}[{i}]", depth + 1)
    return errors


def names_known(area, prefix="minecraft_"):
    return {k for k in catalog(area) if k.startswith(prefix)}


def components(where, parts, area, limit, gone):
    for name, value in parts.items():
        if not name.startswith("minecraft:"):
            continue
        key = name.replace(":", "_")
        if name in gone and gone[name] <= limit:
            problems.append(f"{where}: {name} gibt es ab {'.'.join(map(str, gone[name]))} nicht mehr")
            continue
        file = newest(area, key, limit)
        if file is None:
            if key not in catalog(area):
                notes.append(f"{name} hat kein Schema")
            continue
        for e in fits(value, schema(file), file, name):
            problems.append(f"{where}: {e}")


# ---------------------------------------------------------------------------------------------- Molang


@lru_cache(maxsize=None)
def molang_words():
    file = SAMPLES / "metadata/molang_modules/mojang-molang-queries.json"
    if not file.exists():
        return None, None
    data = json.loads(file.read_text(encoding="utf-8"))
    queries, functions = set(), set()

    def collect(node):
        if isinstance(node, dict):
            n = node.get("name")
            if isinstance(n, str):
                n = n.lower()
                if n.startswith(("query.", "q.")):
                    queries.add(n.split(".", 1)[1])
                elif n.startswith("math."):
                    functions.add(n[5:])
            for v in node.values():
                collect(v)
        elif isinstance(node, list):
            for v in node:
                collect(v)
    collect(data)
    return queries, functions


def molang(where, text):
    queries, functions = molang_words()
    if text.count("(") != text.count(")") or text.count("{") != text.count("}") or text.count("[") != text.count("]"):
        problems.append(f"{where}: Klammern schließen nicht: {text[:100]}")
    if text.count("'") % 2:
        problems.append(f"{where}: Anführung schließt nicht: {text[:100]}")
    if queries:
        for word in re.findall(r"\b(?:query|q)\.([A-Za-z_0-9]+)", text):
            if word.lower() not in queries:
                problems.append(f"{where}: query.{word} gibt es nicht")
        for word in re.findall(r"\bmath\.([A-Za-z_]+)", text, re.I):
            if word.lower() not in functions:
                problems.append(f"{where}: math.{word} gibt es nicht")


def formulas(where, node):
    if isinstance(node, str):
        if re.search(r"query\.|variable\.|math\.|\bq\.|\bv\.", node):
            molang(where, node)
    elif isinstance(node, dict):
        for k, v in node.items():
            formulas(where, v)
    elif isinstance(node, list):
        for v in node:
            formulas(where, v)


# ---------------------------------------------------------------------------------------------- Verweise


def load_all(base, pattern):
    for file in sorted(base.glob(pattern)):
        try:
            yield file, json.loads(file.read_text(encoding="utf-8"))
        except ValueError as e:
            problems.append(f"{file.relative_to(base)}: kein gültiges JSON ({e})")


def check_entities(bp, rp):
    gone = {"minecraft:pushable": (1, 26, 40)}
    ids = set()
    for file, data in load_all(bp, "entities/**/*.json"):
        limit = version(data["format_version"])
        entity = data["minecraft:entity"]
        name = entity["description"]["identifier"]
        ids.add(name)
        groups = entity.get("component_groups", {})
        for where, parts in [("Wesen", entity.get("components", {})), *groups.items()]:
            components(f"{name} [{where}]", parts, "server/entity", limit, gone)
        text = json.dumps(entity.get("events", {}))
        for group in re.findall(r'"component_groups": \[([^\]]*)\]', text):
            for g in re.findall(r'"([^"]+)"', group):
                if g not in groups:
                    problems.append(f"{name}: Gruppe {g} fehlt")
        for table in re.findall(r'"table": "([^"]+)"', json.dumps(entity)):
            if not (bp / table).exists():
                notes.append(f"{name}: Tabelle {table} fehlt")
        if len(entity["description"].get("properties", {})) > 32:
            problems.append(f"{name}: mehr als 32 Eigenschaften")
    return ids


def check_looks(rp, ids):
    geometries, animations, controllers, renderers = set(), {}, set(), {}
    for file, data in load_all(rp, "models/**/*.json"):
        for g in data.get("minecraft:geometry", []):
            i = g["description"]["identifier"]
            if i in geometries:
                problems.append(f"Modell {i} gibt es zweimal")
            geometries.add(i)
            names = {b["name"] for b in g.get("bones", [])}
            lower = Counter(n.lower() for n in names)
            for n, c in lower.items():
                if c > 1:
                    problems.append(f"{i}: Knochen {n} unterscheidet sich nur in Groß- und Kleinschreibung")
            for b in g.get("bones", []):
                if "parent" in b and b["parent"] not in names:
                    problems.append(f"{i}: Knochen {b['name']} hängt an {b['parent']}, den es nicht gibt")
    for file, data in load_all(rp, "animations/**/*.json"):
        for k, v in data.get("animations", {}).items():
            if k in animations:
                problems.append(f"Bewegung {k} gibt es zweimal")
            animations[k] = v
            formulas(k, v)
    for file, data in load_all(rp, "animation_controllers/**/*.json"):
        for k, v in data.get("animation_controllers", {}).items():
            controllers.add(k)
            formulas(k, v)
            for state in v.get("states", {}).values():
                for t in state.get("transitions", []):
                    for target in t:
                        if target not in v["states"]:
                            problems.append(f"{k}: Zustand {target} fehlt")
    for file, data in load_all(rp, "render_controllers/**/*.json"):
        for k, v in data.get("render_controllers", {}).items():
            renderers[k] = v
            formulas(k, v)
    seen = set()
    for file, data in load_all(rp, "entity/**/*.json"):
        d = data["minecraft:client_entity"]["description"]
        i = d["identifier"]
        seen.add(i)
        formulas(i, d.get("scripts", {}))
        for t in d.get("textures", {}).values():
            if t.startswith("textures/kaw/") and not (rp / (t + ".png")).exists() and not (rp / (t + ".tga")).exists():
                problems.append(f"{i}: Bild {t} fehlt")
        for g in d.get("geometry", {}).values():
            if g.startswith("geometry.kaw") and g not in geometries:
                problems.append(f"{i}: Modell {g} fehlt")
        for short, a in d.get("animations", {}).items():
            if a.startswith("animation.kaw") and a not in animations or a.startswith("controller.animation.kaw") and a not in controllers:
                problems.append(f"{i}: Bewegung {a} fehlt")
        for entry in d.get("scripts", {}).get("animate", []):
            short = entry if isinstance(entry, str) else next(iter(entry))
            if short not in d.get("animations", {}):
                problems.append(f"{i}: animate nennt {short}, das nicht angemeldet ist")
        for entry in d.get("render_controllers", []):
            key = entry if isinstance(entry, str) else next(iter(entry))
            if key.startswith("controller.render.kaw"):
                if key not in renderers:
                    problems.append(f"{i}: Zeichner {key} fehlt")
                else:
                    text = json.dumps(renderers[key])
                    for kind, box in (("Texture", "textures"), ("Geometry", "geometry"), ("Material", "materials")):
                        for word in re.findall(kind + r"\.([A-Za-z0-9_]+)", text):
                            if word not in d.get(box, {}):
                                problems.append(f"{i}: {kind}.{word} ist nicht angemeldet")
    for i in sorted(ids):
        if i.startswith("kingdomsatwar:") and i not in seen:
            notes.append(f"{i}: hat Verhalten, aber kein Aussehen")


def check_proportions(rp):
    """Ein Modell gibt seine Ausschnitte in Bildpunkten an und nennt dazu, wie groß das Bild ist. Hat das Bild andere Verhältnisse, sitzt jeder Ausschnitt falsch: Das Wesen
    trägt Fetzen seines Bildes am ganzen Leib. (So geschehen mit Bildern aus einem fertigen Paket, denen unten schon die leere Fläche fehlte: kaw/sheets.py.)"""
    shapes, empty = {}, set()
    for _, data in load_all(rp, "models/**/*.json"):
        for g in data.get("minecraft:geometry", []):
            if not any(b.get("cubes") or b.get("poly_mesh") for b in g.get("bones", [])):
                empty.add(g["description"]["identifier"])
            shapes[g["description"]["identifier"]] = g["description"].get("texture_width", 0), g["description"].get("texture_height", 0)
    for folder, key in (("entity", "minecraft:client_entity"), ("attachables", "minecraft:attachable")):
        for _, data in load_all(rp, f"{folder}/**/*.json"):
            d = data[key]["description"]
            models = set(d.get("geometry", {}).values()) - empty
            if not models or not models <= set(shapes):                    # (ein Modell des Spiels: Dessen Maße kennen wir hier nicht)
                continue
            for path in sorted({t for t in d.get("textures", {}).values() if t.startswith("textures/kaw/")}):
                if (rp / f"{path}.png").is_file():
                    with Image.open(rp / f"{path}.png") as image:
                        wide, high = image.size
                    if not any(wide * h == high * w for w, h in map(shapes.get, models)):
                        problems.append(f"{d['identifier']}: {path} hat {wide} × {high} Punkte, das Modell rechnet mit {' oder '.join(f'{w} × {h}' for w, h in sorted(set(map(shapes.get, models))))}")


def check_block_shapes(bp, rp):
    """Ein einziges Modell, das zu groß ist oder nicht im Grundwürfel sitzt, macht auf dem Gerät den ganzen Block zum Erdwürfel (kaw/blockmasse.py) – der Server sagt nichts."""
    shapes = {g["description"]["identifier"]: g for _, data in load_all(rp, "models/**/*.json") for g in data.get("minecraft:geometry", [])}
    used = {}

    def collect(node, block):
        if isinstance(node, dict):
            for key, value in node.items():
                if key in ("minecraft:geometry", "geometry"):
                    used.setdefault(value if isinstance(value, str) else value.get("identifier"), set()).add(block)
                collect(value, block)
        elif isinstance(node, list):
            for value in node:
                collect(value, block)

    for _, data in load_all(bp, "blocks/**/*.json"):
        collect(data["minecraft:block"], data["minecraft:block"]["description"]["identifier"])
    for name, blocks in used.items():
        if name in shapes:                                     # (was fehlt, meldet pruefe_geraet.py; eingebaute Formen stimmen)
            problems.extend(f"Blockmodell: {name} {fault} – Erdwürfel statt {', '.join(sorted(blocks)[:4])}" for fault in blockmasse.faults(shapes[name].get("bones", [])))


def check_materials(bp):
    """Ein Block hat nur eine Darstellungsart: Mischt er deckend und durchbrochen, meldet der Server es bei jedem Start."""
    def sets(node):
        for key, value in node.items() if isinstance(node, dict) else enumerate(node) if isinstance(node, list) else ():
            if key == "minecraft:material_instances" and isinstance(value, dict):
                yield value
            else:
                yield from sets(value)

    for file, data in load_all(bp / "blocks", "*.json"):
        for looks in sets(data):
            used = {look.get("render_method", "opaque") for look in looks.values() if isinstance(look, dict)}
            if len(used) > 1:
                problems.append(f"Block {file.stem}: mehrere Darstellungsarten in einem Block ({', '.join(sorted(used))})")


def check_textures(rp):
    file = rp / "textures/item_texture.json"
    if file.exists():
        for key, entry in json.loads(file.read_text(encoding="utf-8"))["texture_data"].items():
            paths = entry["textures"] if isinstance(entry["textures"], list) else [entry["textures"]]
            for p in paths:
                p = p["path"] if isinstance(p, dict) else p
                if p.startswith("textures/kaw") and not (rp / (p + ".png")).exists():
                    problems.append(f"Gegenstandsbild {key}: {p} fehlt")


def check_languages(bp, rp):
    """Alle Texte (tools/pruefe_texte.py): beide Sprachen, Platzhalter, Tasten, Geräte, Namen, Rohes, Schreibweisen."""
    problems.extend(pruefe_texte.check(bp, rp))


def check_pictures(bp, rp):
    """Bilder, die Scripts für ihre Fenster nennen: Gibt es eines nicht, sieht der Spieler dort ein rosa Karo."""
    theirs, pack = set(), SAMPLES / "resource_pack"
    for file in [*pack.glob("textures/*.json"), *pack.glob("ui/**/*.json")]:
        theirs |= {re.sub(r"\.(png|tga)$", "", p) for p in re.findall(r"textures/[\w/.-]+", file.read_text(encoding="utf-8-sig", errors="replace"))}
    for file in sorted((bp / "scripts").rglob("*.js")):
        where = file.relative_to(bp / "scripts").as_posix()
        if where.startswith(("tests/", "schau/")):
            continue
        for path in sorted(set(re.findall(r'"(textures/[\w/.-]*\w)"', klangnamen.plain_script(file)))):
            if path.startswith("textures/kaw/"):
                if not (rp / f"{path}.png").exists() and not (rp / path).is_dir():
                    problems.append(f"{where}: Bild {path} fehlt")
            elif theirs and path not in theirs:
                notes.append(f"{where}: {path} nennt auch Mojang nirgends")


def check_windows(rp):
    """Die gezeichneten Fenster (Talentbaum, Zubehör): nachgerechnet statt angesehen, siehe tools/kaw/jsonui.py und tools/fenster.py."""
    if not (rp / "ui/kaw_gitter.json").exists():
        return
    theirs, pack = set(), SAMPLES / "resource_pack"
    for file in [*pack.glob("textures/*.json"), *pack.glob("ui/**/*.json")]:
        theirs |= {re.sub(r"\.(png|tga)$", "", p) for p in re.findall(r"textures/[\w/.-]+", file.read_text(encoding="utf-8-sig", errors="replace"))}
    vanilla = pack / "ui"
    for line in jsonui.check(rp, vanilla if vanilla.exists() else None, theirs):
        problems.append(f"Fenster: {line}")
def check_layers(rp):
    """Was am Gerät durchfiele oder im Nebel aufleuchtete: zwei durchscheinende Schichten auf einem Leib (tools/kaw/schichten.py), leuchtende Bilder mit schwarzem Grund (secure.py)."""
    problems.extend(schichten.check(rp))
    for file in sorted((rp / "particles").rglob("*.json")):
        look = json.loads(file.read_text(encoding="utf-8"))["particle_effect"]["description"]["basic_render_parameters"]
        picture = rp / f"{look['texture']}.png"
        if look["material"] == "particles_add" and picture.is_file() and dark_ground(picture):
            problems.append(f"particles/{file.name}: {look['texture']} ist innen schwarz und deckend – im Nebel leuchtet dann die ganze Fläche")


@lru_cache(maxsize=None)
def dark_ground(picture) -> bool:
    data = Image.open(picture).convert("RGBA").resize((64, 64), Image.NEAREST).tobytes()
    return sum(max(data[i:i + 3]) < 24 and data[i + 3] > 200 for i in range(0, len(data), 4)) > 40


def check_displays(bp, rp):
    """Anzeigen am Bildschirm (tools/kaw/anzeigen.py): Fächer, Felder, zusammengesetzte Bildnamen, Seitenverhältnisse – und der ganze Weg einer Nachricht."""
    if not (rp / "ui/kaw_post.json").is_file():
        return
    vanilla = SAMPLES / "resource_pack/ui"
    problems.extend(anzeigen.check(bp, rp, vanilla if vanilla.exists() else None))
    problems.extend(f"ui/{line}" for line in [*jsonui.regions(rp), *jsonui.sleepers(rp)])
    for ui in (rp / "ui").glob("*.json"):
        text = ui.read_text(encoding="utf-8")
        if re.search(r'"\([^"]*\$actionbar_text\b', text):
            problems.append(f"ui/{ui.name}: rechnet mit $actionbar_text – das geht nur mit einer Kopie („$meine“: „$actionbar_text“)")
        if '"visibility_changed"' in text:
            problems.append(f"ui/{ui.name}: merkt sich mit „visibility_changed“ – dabei übernimmt es beim Verschwinden die nächste, fremde Nachricht („always_when_visible“ nicht)")

    def hidden(one, path):
        """Was erst eine Nachricht zeigt, beginnt unsichtbar: Fände ein Gerät das Fach nicht, stünde sonst ein leeres Bild im Weg (Schleier decken alles zu)."""
        reads = [b for b in one.get("bindings", []) if str(b.get("source_control_name", "")).startswith(("kaw_post_", "$fach")) and b.get("target_property_name") == "#visible"]
        if reads and one.get("visible") is not False:
            problems.append(f"{path}: beginnt sichtbar, braucht „visible: false“")
        for entry in one.get("controls", []):
            for key, own in entry.items():
                hidden(own, f"{path}/{key.split('@')[0]}")

    for ui in (rp / "ui").glob("kaw_*.json"):
        for key, own in json.loads(ui.read_text(encoding="utf-8")).items():
            if isinstance(own, dict):
                hidden(own, f"ui/{ui.name}: {key.split('@')[0]}")


def check_streams(rp):
    """Ein Klang ohne „stream“ wird beim ersten Abspielen ganz ausgepackt und bleibt im Speicher: Lange und solche in Stereo wären jedes Mal ein Ruck. (Nur in
    Paketen mit Klangdateien; die Länge steht in jeder Datei.)"""
    file, whole = rp / "sounds/sound_definitions.json", {}
    if not file.is_file():
        return
    for event, sound in json.loads(file.read_text(encoding="utf-8")).get("sound_definitions", {}).items():
        for entry in sound.get("sounds", []):
            entry = {"name": entry} if isinstance(entry, str) else entry
            ogg = rp / f"{entry['name']}.ogg"
            if entry.get("stream") or not ogg.is_file():
                continue
            seconds, channels = whole.setdefault(ogg, audio.length(ogg.read_bytes()))
            if seconds > 4 or channels > 1:
                problems.append(f"Klang {event}: {ogg.name} ({seconds:.1f} s, {'stereo' if channels > 1 else 'mono'}) ohne „stream“ – packt das Gerät beim ersten Mal ganz aus")
    if whole:
        lengths = [seconds for seconds, _ in whole.values()]
        print(f"Klänge ohne „stream“: {len(lengths)} Dateien, zusammen {sum(lengths):.0f} s, der längste {max(lengths):.2f} s")


def check_paths(*packs):
    """Konsolen laden lange Pfade womöglich nicht (Mojangs Prüfer warnt ab 80 Zeichen), und zwei Namen, die sich nur in Groß- und Kleinschreibung
    unterscheiden, sind auf Windows derselbe."""
    for pack in packs:
        seen = {}
        for file in pack.rglob("*"):
            path = str(file.relative_to(pack))
            if len(path) > 80:
                problems.append(f"{pack.name}: Pfad über 80 Zeichen ({len(path)}): {path}")
            if seen.setdefault(path.lower(), path) != path:
                problems.append(f"{pack.name}: {path} und {seen[path.lower()]} sind auf Windows dieselbe Datei")


TRAPS = [       # was in Scripts nicht stehen darf: (Muster, warum, wo es sein darf)
    (r"\bgetBlockFromViewDirection\(", "zählt Blöcke statt Länge: lookedAt() aus core/ray.js", ("core/ray.js",)),
    (r"\bgetBlockFromRay\((?!.*(?:\{ x: 0, y: -?1, z: 0 \}|, UP,|, DOWN,))", "zählt Blöcke statt Länge: struck(), wallAt() oder clear() aus core/ray.js", ("core/ray.js",)),
    (r"\.isSolid\b(?!\()", "gibt es nur in Versuchsfassungen, sonst immer undefined: isFirm() aus world/ground.js", ()),
    (r"\.entityRidingOn\b", "wirft, wenn das Reittier eben verschwand: mountBelow() aus core/riding.js", ("core/riding.js",)),
    (r"\bconsole\.\w+\(", "Ausgabe im fertigen Paket: report() aus core/time.js", ("core/time.js", "core/store.js", "main.js")),
    (r"\bfor \(const [^)]* of [^)]*\bevent\.items\b", "Ereignislisten lassen sich nicht durchlaufen: several() aus core/several.js", ()),
    (r"\basUintN\(64\b", "behält im Spiel das Vorzeichen (gemessen auf 1.26.71): `& 0xFFFFFFFFFFFFFFFFn`", ("world/random.js",)),      # (random.js schneidet danach auf 48 Bit)
]


def check_scripts(bp):
    for file in sorted((bp / "scripts").rglob("*.js")):
        where = file.relative_to(bp / "scripts").as_posix()
        if where.startswith(("tests/", "schau/", "data/")):
            continue
        for number, line in enumerate(file.read_text(encoding="utf-8").splitlines(), 1):
            if line.lstrip().startswith(("//", "*", "/*")):
                continue
            for pattern, why, allowed in TRAPS:
                if where not in allowed and re.search(pattern, line):
                    problems.append(f"{where}:{number}: {why}")


def check_motes(bp, rp):
    """Teilchen und Nebel gegen Mojangs Schema, jede Formel gerechnet: Ein falsches Wort („custom_direction“), und das Gerät zeigt das Teilchen falsch oder gar nicht."""
    import pruefe_klaenge                                              # erst hier: Es benutzt diese Datei selbst
    pruefe_klaenge.check_particles(bp, rp)
    pruefe_klaenge.check_fogs(bp, rp)
    problems.extend(f"Teilchen und Nebel: {line}" for line in [*pruefe_klaenge.faults, *pruefe_klaenge.check.problems])


def check_calls(bp):
    """Angaben, die eine Funktion gar nicht liest (aufrufe.mjs): Das meldet sonst niemand, sie fehlen einfach."""
    node = shutil.which("node")
    if node:
        done = subprocess.run([node, "--expose-internals", "--no-warnings", str(Path(__file__).with_name("aufrufe.mjs")), str(bp / "scripts")], capture_output=True, text=True)
        problems.extend(f"Aufruf: {line}" for line in (done.stdout if done.returncode == 0 else done.stderr[-300:]).splitlines() if line.strip())


def sizes(out):
    for pack in ("bp", "rp"):
        total = Counter()
        for f in (out / pack).rglob("*"):
            if f.is_file():
                total[f.relative_to(out / pack).parts[0]] += f.stat().st_size
        print(f"{pack}: " + ", ".join(f"{k} {v / 1e6:.1f} MB" for k, v in total.most_common(8)))


def main():
    out = Path(sys.argv[1])
    bp, rp = out / "bp", out / "rp"
    ids = check_entities(bp, rp) if SCHEMAS.exists() else set()
    check_looks(rp, ids)
    check_proportions(rp)
    check_block_shapes(bp, rp)
    problems.extend(pruefe_zustand.faults(bp, rp))
    problems.extend(pruefe_gestalt.search(out)[0])                     # plattgedrückte Köpfe, Junge und Sitzende im Boden, Kniende ohne Beine
    check_materials(bp)
    check_textures(rp)
    check_languages(bp, rp)
    check_windows(rp)
    check_paths(bp, rp)
    check_scripts(bp)
    problems.extend(identifiers.missing(bp))          # was eine frühere Fassung kannte, darf nicht verschwinden (Welten!)
    check_pictures(bp, rp)
    check_streams(rp)
    check_displays(bp, rp)
    check_layers(rp)
    problems.extend(klangnamen.faults(bp, rp))                         # jeder genannte Klang, jedes genannte Teilchen gibt es
    check_motes(bp, rp)
    check_calls(bp)
    if SCHEMAS.exists():
        problems.extend(f"Gerät: {kind}: {line}" for kind, lines in pruefe_geraet.Checker(out).run().items() for line in lines)          # was auf dem Gerät eine Fehlerzeile auslöst
    sizes(out)
    grouped = Counter(problems)
    print(f"{len(problems)} Fehler, {len(set(notes))} Hinweise")
    shown = 60 if "--kurz" not in sys.argv else 20
    kinds = Counter(re.sub(r"^[^:]*:[^:\]]*\]?: ?", "", p)[:110] for p in problems)
    for text, n in kinds.most_common(shown):
        example = next(p for p in grouped if text in p)
        print(f"{n:5d} × {example[:260]}")
    for text in sorted(set(notes))[:15]:
        print("      Hinweis:", text)
    sys.exit(1 if problems else 0)


if __name__ == "__main__":
    main()
