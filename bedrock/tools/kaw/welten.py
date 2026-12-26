"""Requisiten der Bosse der Welten (bp/scripts/boss/welten/props.js führt sie): Zylinder, Schwerter, Riesenkarten, Lichtkegel, Glieder …

- PUPPETS: umgewandelte Wesen der Java-Mod, die nur ein Script bewegt – ohne Verstand, Schwere und Stoß, nie gespeichert. Dazu, wie sie sich im Client
  regen (dort zeichnete die Java-Mod sie von Hand).
- THINGS: eigene Requisiten, hier gebaut und gemalt.
Was sie gerade tun, sagt die Eigenschaft kingdomsatwar:stage (0, 1, 2 …)."""
import json
import math

import numpy as np
from PIL import Image

from . import schrolli

STAGE = "query.property('kingdomsatwar:stage')"
LOOK = "query.property('kingdomsatwar:look')"
#: Neigung und Richtung: Die Spitze (−z) folgt dem Blick des Wesens
PITCH = ["query.target_x_rotation", 0, 0]
GROW = "math.min(1, query.life_time * 5)"
ENGINE = "1.26.0"

#: Name -> Abschnitte (stages), Maßstab (scale), Bewegungen {Name: (Bedingung, Knochen)}, Größe des Trefferkastens (size). `of`: ein Zwilling dieses
#: Wesens – das Vorbild bleibt, wie es ist (etwa weil Spieler es als Geschoss werfen). `bounds`: Breite, Höhe und Mitte dessen, was zu sehen sein kann. `tint`: Farben, je Gestalt (kingdomsatwar:look) eine.
#: `ghost`: ein durchscheinendes Abbild – mit diesem Bild der Java-Mod statt dem, das die Umwandlung in der ersten Farbe eingefärbt hat, und mit Licht und Schatten.
#: (Im Film vom 24.12. sind Annis Klone flache Farbflächen, an denen man kein Gesicht erkennt.)
#: `fly`: Drehung, mit der die Spitze des Modells nach vorn (−z) zeigt; es neigt sich dann um seine Mitte und rollt mit `roll` Grad je Sekunde
PUPPETS = {
    # MissMystik
    "magic_hat": {"stages": 2, "scale": "1.3", "moves": {
        "flug": (f"{STAGE} == 0", {"root": {"rotation": ["query.life_time * -640", 0, 0]}}),
        "sog": (f"{STAGE} == 1", {"root": {"rotation": [180, "query.anim_time * query.anim_time * 420", 0], "scale": "1 + math.min(0.9, query.anim_time * 0.36) + (query.anim_time > 2.3 ? 0.35 : 0)"}})}},
    "magic_sword": {"stages": 1, "scale": f"1.6 * {GROW}", "moves": {
        "ziel": ("1", {"root": {"rotation": ["query.target_x_rotation + math.sin(query.life_time * 1500) * 2", 0, "query.life_time < 1.2 ? math.sin(query.life_time * 900) * 6 : 0"]}})}},
    "light_dove": {"stages": 1, "scale": f"1.25 * {GROW}", "size": [0.5, 0.5], "moves": {
        "flug": ("1", {"root": {"rotation": PITCH, "position": [0, "math.sin(query.life_time * 1300) * -0.8", 0]}, "left_wing": {"rotation": [0, 0, "math.sin(query.life_time * 1300) * 42"]},
                       "right_wing": {"rotation": [0, 0, "math.sin(query.life_time * 1300) * -42"]}, "tail": {"rotation": ["math.sin(query.life_time * 650) * 8", 0, 0]}})}},
    "mystik_image": {"stages": 1},
    "mystik_card": {"of": "magic_card", "moves": {"flug": ("1", {"root": {"rotation": [0, "query.life_time * 1100", 0]}})}},
    # Geschosse, die das Script führt (dart): Die Spitze zeigt in Flugrichtung
    "kronensplitter": {"of": "warden_shard", "fly": [0, 0, -180], "roll": 500},
    "sternenlanze": {"of": "comet_lance", "fly": [-90, 0, 0], "root": [0, 0, 0], "roll": 700},
    "weltenbrocken": {"of": "world_chunk", "fly": [0, 0, 0], "roll": 160},
    # Anni: Fehler-Klone in fünf Farben; Nachbilder, die zusammenfallen
    "glitch_clone": {"tint": [0xFF3040, 0x40FF70, 0x4080FF, 0xF040C8, 0x30E0F0], "ghost": "assets/kingdomsatwar/textures/entity/anni_troll/anni_troll.png"},
    "anni_nachbild": {"of": "glitch_clone", "look": 5, "scale": "1.15", "moves": {
        "weg": ("1", {"root": {"scale": ["math.max(0.02, 1 - query.life_time * 1.7)", "1 + query.life_time * 0.35", "math.max(0.02, 1 - query.life_time * 1.7)"],
                               "position": ["math.sin(query.life_time * 2400) * 1.5", 0, 0]}})}},
}


def _swell(x, rise, hold, end) -> str:
    """Hüllkurve wie Anim.bump: weich hinauf bis `rise`, halten bis `hold`, weich hinab bis `end`."""
    return f"({x} < 0 || {x} >= {end} ? 0 : ({x} < {rise} ? math.sin({x} * {round(90 / rise, 3)}) : ({x} < {hold} ? 1 : math.cos(({x} - {hold}) * {round(90 / (end - hold), 3)}))))"


def _arm() -> dict:
    """Ein Arm aus dem Tentakelkäfig des Kraken (KrakenTentacleModel): Er bricht aus dem Wasser, wiegt sich wie eine Schlange, krümmt sich zur Mitte, je enger
    der Käfig wird, holt aus, schlägt nieder und versinkt. Abgeschlagen (Abschnitt 1) zuckt er zurück und sinkt rasch."""
    deg, bones = math.degrees, {}
    for k in range(6):
        turn = [f"math.sin(variable.age * 9.74 + variable.seed - {round(deg(0.6) * k, 1)}) * {round(deg(0.04 + 0.025 * k), 2)} + variable.close * {round(deg(0.02 + 0.035 * k + (0.12 if not k else 0)), 2)}"
                f" - variable.windup * {round(deg(0.14 + (0.1 if not k else 0)), 2)} + variable.strike * {round(deg(0.36 + (0.18 if not k else 0)), 2)} - variable.whip * {round(deg(0.32), 2)}", 0,
                f"math.sin(variable.age * 6.88 + variable.seed * 1.3 - {round(deg(0.5) * k, 1)}) * {round(deg(0.04 + 0.03 * k), 2)}" + (" + math.sin(variable.age * 5.16 + variable.seed) * 3.44" if not k else "")]
        bones[f"seg{k}"] = {"rotation": turn, **({} if k else {"position": [0, "variable.down * -64", 0]})}
    return {"stages": 2, "bounds": [10, 10, 4], "moves": {"arm": ("1", bones)}, "first": ["variable.seed = math.random(0, 360);", "variable.cut = 0;"], "before": [
        "variable.age = query.life_time * 20;", f"variable.cut = {STAGE} == 1 ? variable.cut + query.delta_time * 20 : 0;",
        "variable.rise = math.clamp(variable.age / 14, 0, 1);", "variable.close = math.clamp((variable.age - 14) / 40, 0, 1);",
        "variable.close = variable.close * variable.close * (3 - 2 * variable.close);",
        "variable.sink = math.max(math.clamp((variable.age - 70) / 16, 0, 1), math.clamp((variable.cut - 2) / 11, 0, 1));",
        "variable.down = math.clamp(1 - variable.rise * variable.rise * (3 - 2 * variable.rise) + variable.sink * variable.sink, 0, 1);",
        f"variable.windup = {_swell('(variable.age - 48)', 7, 9, 11)};", f"variable.strike = {_swell('(variable.age - 58)', 4, 7, 14)};", f"variable.whip = {_swell('variable.cut', 2, 3, 8)};"]}


PUPPETS["kraken_tentacle"] = _arm()


def _choose(values, by=LOOK) -> str:
    """Zahl je Gestalt als Molang: „look == 0 ? 1 : (look == 1 ? 0.5 : 0)“."""
    text = str(values[-1])
    for i in range(len(values) - 2, -1, -1):
        text = f"({by} == {i} ? {values[i]} : {text})"
    return text


def puppet(name, size, stages=1, look=0, properties=None) -> dict:
    """Der Körper einer Requisite: treffbar, aber ohne Schwere, Stoß und Verstand."""
    own = dict(properties or {})
    if stages > 1:
        own["kingdomsatwar:stage"] = {"type": "int", "range": [0, stages - 1], "default": 0, "client_sync": True}
    if look > 1:
        own["kingdomsatwar:look"] = {"type": "int", "range": [0, look - 1], "default": 0, "client_sync": True}
    return {"format_version": "1.26.50", "minecraft:entity": {
        "description": {"identifier": f"kingdomsatwar:{name}", "is_spawnable": False, "is_summonable": True, **({"properties": own} if own else {})},
        "components": {
            "minecraft:type_family": {"family": ["kaw", name, "inanimate", "kaw_prop"]},
            "minecraft:collision_box": {"width": size[0], "height": size[1]},
            "minecraft:health": {"value": 60, "max": 60},
            "minecraft:knockback_resistance": {"value": 1},
            "minecraft:physics": {"has_gravity": False, "has_collision": False},
            "minecraft:damage_sensor": {"triggers": [{"cause": cause, "deals_damage": "no"} for cause in ("fall", "suffocation", "drowning", "fly_into_wall", "lava", "fire", "fire_tick", "void")]},
            "minecraft:fire_immune": {},
            "minecraft:breathable": {"breathes_water": True, "breathes_lava": True, "breathes_solids": True, "total_supply": 15, "suffocate_time": 0},
            "minecraft:transient": {},
        }}}


# ---------------------------------------------------------------------------------------------------------------- eigene Requisiten
def turn_matrix(rotation):
    """Dieselbe Rechnung wie in tools/vorschau.py: Bedrock dreht um x und z andersherum."""
    x, y, z = (math.radians(float(v)) for v in rotation)
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    return np.array([[cz, sz, 0], [-sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, sx], [0, -sx, cx]])


def middle(model) -> list:
    """Die Mitte eines Modells in seiner Ruhelage."""
    bones = {b["name"]: b for b in model["bones"]}

    def place(point, bone):
        while bone is not None:
            pivot = np.array(bone["pivot"], float)
            point = turn_matrix(bone.get("rotation", (0, 0, 0))) @ (point - pivot) + pivot
            bone = bones.get(bone.get("parent"))
        return point
    found = []
    for b in model["bones"]:
        for c in b.get("cubes", []):
            for i in range(8):
                corner = np.array(c["origin"], float) + np.array(c["size"], float) * [i & 1, i >> 1 & 1, i >> 2 & 1]
                if c.get("rotation"):
                    pivot = np.array(c.get("pivot", (0, 0, 0)), float)
                    corner = turn_matrix(c["rotation"]) @ (corner - pivot) + pivot
                found.append(place(corner, b))
    found = np.array(found)
    return [round(float(v), 2) for v in (found.min(0) + found.max(0)) / 2]


def aligned(data, source, name, spec) -> list:
    """Kopie eines Modells, deren Spitze nach vorn zeigt: außen ein Knochen „richtung“ in der Mitte des Modells, der zielt, darin „rolle“, die es um seine Achse dreht (beides
    an einem Knochen drehte es um die Achse der Welt: Ein steil fallender Speer taumelte im Kreis). Gibt die Mitte zurück."""
    center, outer = None, ("richtung", "rolle")
    for model in data["minecraft:geometry"]:
        model["description"]["identifier"] = model["description"]["identifier"].replace(source, name)
        model["bones"] = [{k: v for k, v in b.items() if k != "parent" or v not in outer} for b in model["bones"] if b["name"] not in outer]          # schon einmal begradigt
        for b in model["bones"]:
            if b["name"] == "lage":
                b["rotation"] = spec["fly"]
            elif b["name"] == "root" and "root" in spec:
                b["rotation"] = spec["root"]
        if not any(b["name"] == "lage" for b in model["bones"]):
            model["bones"].insert(0, {"name": "lage", "pivot": [0, 0, 0], "rotation": spec["fly"]})
            for b in model["bones"][1:]:
                b.setdefault("parent", "lage")
        center = center or middle(model)
        for b in model["bones"]:
            b.setdefault("parent", "rolle")
        model["bones"][:0] = [{"name": "richtung", "pivot": center}, {"name": "rolle", "parent": "richtung", "pivot": center}]
        d = model["description"]
        d["visible_bounds_width"], d["visible_bounds_height"], d["visible_bounds_offset"] = max(4, d.get("visible_bounds_width", 0)), max(4, d.get("visible_bounds_height", 0)), [0, 0, 0]
    return center


def quad(origin, size, uv, faces):
    """Eine Fläche oder ein Quader; `uv`: [links, oben, breit, hoch] im Bild, für alle genannten Seiten dasselbe."""
    return {"origin": origin, "size": size, "uv": {f: {"uv": uv[:2], "uv_size": uv[2:]} for f in faces}}


ALL = ("north", "south", "east", "west", "up", "down")


def bone(name, cubes, pivot=(0, 0, 0), parent=None, rotation=None):
    return {"name": name, "pivot": list(pivot), **({"parent": parent} if parent else {}), **({"rotation": list(rotation)} if rotation else {}), "cubes": cubes}


def frame(half, height, thick, uv):
    """Die zwölf Kanten einer Kiste aus Licht (in Pixeln, Mitte am Boden)."""
    t, cubes = thick, []
    for x in (-half, half):
        for z in (-half, half):
            cubes.append(quad([x - t / 2, 0, z - t / 2], [t, height, t], uv, ALL))
    for y in (0, height):
        for s in (-half, half):
            cubes.append(quad([-half, y - t / 2, s - t / 2], [half * 2, t, t], uv, ALL))
            cubes.append(quad([s - t / 2, y - t / 2, -half], [t, t, half * 2], uv, ALL))
    return cubes


def cone(low, high, height, uv, blades=4):
    """Lichtkegel: gekreuzte Flächen, die unten breit und oben schmal gemalt sind (die Form steckt im Bild)."""
    return [bone(f"blatt{i}", [quad([-low, 0, 0], [low * 2, height, 0], uv, ("north", "south"))], (0, 0, 0), "root", (0, 180 * i / blades, 0)) for i in range(blades)]


def beam_image(low, high):
    """Weiches Licht, das von oben (schmal) nach unten (breit) fällt: 64 × 128 Pixel."""
    w, h = 64, 128
    y, x = np.mgrid[0:h, 0:w]
    f = (y + 0.5) / h                                       # 0 oben … 1 unten
    half = high + (low - high) * f
    off = np.abs(x + 0.5 - w / 2) / (w / 2) * low / half
    a = np.clip(1 - off, 0, 1) ** 1.3 * (0.30 + 0.35 * f) * np.clip((1 - f) * 30, 0, 1) * np.clip(f * 6, 0, 1)
    out = np.zeros((h, w, 4), np.uint8)
    out[..., 0], out[..., 1], out[..., 2] = 255, 244, 208
    out[..., 3] = np.clip(a * 255, 0, 255)
    return Image.fromarray(out)


def plain(*colors, size=16):
    """Ein Bild aus einfarbigen Streifen (je 4 Pixel hoch)."""
    image = Image.new("RGBA", (size, size), colors[0])
    for i, color in enumerate(colors):
        image.paste(color, (0, i * 4, size, i * 4 + 4))
    return image


def checker(cells, armed):
    """Fehlende Textur: Magenta und Schwarz im Wechsel, acht Pixel je Feld; vor dem Festhalten leuchtet nur der Rand."""
    n = cells * 8
    y, x = np.mgrid[0:n, 0:n] // 8
    out = np.zeros((n, n, 4), np.uint8)
    pink = (x + y) % 2 == 0
    out[pink], out[~pink] = (248, 0, 248, 205), (20, 0, 20, 205)
    if not armed:
        out[(x > 0) & (x < cells - 1) & (y > 0) & (y < cells - 1)] = (0, 0, 0, 0)
    return Image.fromarray(out)


def pixel(color):
    """Eine Seite eines leuchtenden Würfels: heller Kern, dunkler Rand."""
    out = np.zeros((8, 8, 4), np.uint8)
    out[...] = (*[int(c * 0.72) for c in color], 255)
    out[1:7, 1:7] = (*color, 255)
    out[1:4, 1:4] = (*[min(255, c + 90) for c in color], 255)
    return Image.fromarray(out)


def fading(color, steps=12, low=30):
    """Felder von 4 × 4 Pixeln nebeneinander, immer blasser."""
    image = Image.new("RGBA", (steps * 4, 4))
    for i in range(steps):
        image.paste((*color, int(255 - (255 - low) * i / (steps - 1))), (i * 4, 0, i * 4 + 4, 4))
    return image


def flicker():
    """Ein flimmerndes Abbild: Zeilen in Cyan und Magenta, oben schmaler (ein Kopf), unten breit."""
    out = np.zeros((32, 16, 4), np.uint8)
    for y in range(32):
        wide = 4 if y < 8 else 8 if y < 20 else 5
        color = (32, 232, 255) if y % 4 < 2 else (248, 0, 248)
        out[y, 8 - wide:8 + wide] = (*color, 150 if y % 2 == 0 else 90)
    return Image.fromarray(out)


def ring(radius, count, size, cell=4):
    """Würfel im Kreis, jeder mit dem nächsten Feld des Bildes."""
    cubes = []
    for i in range(count):
        a = 2 * np.pi * i / count
        cubes.append({**quad([-size / 2, -size / 2, -radius - size / 2], [size, size, size], [i * cell + 1, 1, 2, 2], ALL), "pivot": [0, 0, 0], "rotation": [0, 360 * i / count, 0]})
    return cubes


def rgb(color):
    return (color >> 16 & 255, color >> 8 & 255, color & 255)


def bar(start, end, thick, uv, name="strahl", rotation=None):
    """Ein Balken nach vorn (−z) von `start` bis `end` Blöcken, dazu ein flacher Schein."""
    s, e = start * 16, end * 16
    return bone(name, [quad([-thick / 2, -thick / 2, -e], [thick, thick, e - s], uv, ALL), quad([-thick * 1.8, 0, -e], [thick * 3.6, 0, e - s], [uv[0], uv[1] + 4, uv[2], uv[3]], ("up", "down"))], (0, 0, 0), "root", rotation)


def rows(*colors):
    """Je Farbe eine Zeile von 4 Pixeln (16 breit)."""
    image = Image.new("RGBA", (16, 4 * max(4, len(colors))))
    for i, color in enumerate(colors):
        image.paste(color, (0, i * 4, 16, i * 4 + 4))
    return image


PIXELS = [0xFF3040, 0x40FF70, 0x4080FF, 0xF040C8, 0x30E0F0, 0xFFD400]
CARDS = ["textures/kaw/entity/magic_card", "textures/kaw/entity/magic_card_s2", "textures/kaw/entity/magic_card_s3", "textures/kaw/entity/magic_card_s4"]
#: Name -> size (Trefferkasten), stages, look (Gestalten), parts [(Name, Knochen, Bilder, Auswahl des Bildes[, nur wenn])], images {Name: Bild}, moves, scale, material
THINGS = {
    # MissMystik: „Zieh eine Karte!“ – erst der Rücken, dann dreht sie sich um (stage 1)
    "schaukarte": {
        "size": [1.6, 2.4], "stages": 2, "look": 4, "material": "entity_alphatest", "sheet": [32, 48],
        "parts": [("vorn", [bone("root", []), bone("dreh", [quad([-14, 0, -0.2], [28, 42, 0], [0, 0, 32, 48], ("north",))], (0, 21, 0), "root")], CARDS, LOOK),
                  ("hinten", [bone("root", []), bone("dreh", [quad([-14, 0, 0.2], [28, 42, 0], [0, 0, 32, 48], ("south",))], (0, 21, 0), "root")], ["textures/kaw/entity/magic_card_s1"], None)],
        "scale": GROW, "before": [f"variable.wende = math.clamp(variable.wende + ({STAGE} > 0 ? query.delta_time * 3.4 : 0), 0, 1);"], "first": ["variable.wende = 0;"],
        "moves": {"schweben": ("1", {"dreh": {"rotation": ["math.sin(query.life_time * 90) * 3", "180 - 180 * variable.wende", 0], "position": [0, "math.sin(query.life_time * 140) * 1.4", 0]}})}},
    # MissMystik: Schwerterkiste – violett, kurz vor dem Stoß golden (stage 1)
    "lichtkiste": {
        "size": [0.2, 0.2], "stages": 2, "material": "entity_alphablend", "sheet": [16, 16], "wide": [6, 5],
        "parts": [("kiste", [bone("root", frame(26, 48, 1.4, [1, 1, 2, 2]))], ["@violett", "@gold"], STAGE)],
        "images": {"violett": lambda: plain((206, 140, 255, 225)), "gold": lambda: plain((255, 220, 110, 240))}, "scale": GROW,
        "moves": {"atmen": ("1", {"root": {"scale": "1 + math.sin(query.life_time * 500) * 0.012"}})}},
    # MissMystik: Rampenlicht
    "lichtkegel": {
        "size": [0.2, 0.2], "stages": 2, "material": "entity_alphablend", "sheet": [64, 128], "wide": [6, 28],
        "parts": [("kegel", [bone("root", []), *cone(32, 6, 220, [0, 0, 64, 128])], ["@licht"], None)],
        "images": {"licht": lambda: beam_image(1.0, 0.18)}, "scale": "1",
        "moves": {"drehen": ("1", {"root": {"rotation": [0, "query.life_time * 40", 0], "scale": ["math.min(1, query.life_time * 3)", 1, "math.min(1, query.life_time * 3)"]}})}},
    # Anni: der Ladekreis über seinem Kopf springt Feld für Feld weiter
    "ladekreis": {
        "size": [0.2, 0.2], "material": "entity_alphablend", "sheet": [48, 4], "wide": [3, 2],
        "parts": [("kreis", [bone("root", []), bone("rad", ring(13, 12, 3.4), (0, 0, 0), "root")], ["@verlauf"], None)], "images": {"verlauf": lambda: fading((235, 250, 255))}, "scale": GROW,
        "moves": {"springen": ("1", {"rad": {"rotation": [0, "math.floor(query.life_time * 14) * 30", 0]}})}},
    # Anni: ein Feld fehlender Textur (3, 9 oder 11 Blöcke breit), scharf ab stage 1
    "fehlfeld": {
        "size": [0.2, 0.2], "stages": 2, "look": 3, "material": "entity_alphablend", "sheet": [16, 16], "wide": [12, 2],
        "parts": [(f"feld{n}", [bone("root", [quad([-n * 8, 0.3, -n * 8], [n * 16, 0, n * 16], [0, 0, 16, 16], ("up",))])], [f"@rand{n}", f"@voll{n}"], STAGE, f"{LOOK} == {i}") for i, n in enumerate((3, 9, 11))],
        "images": {f"{name}{n}": (lambda n=n, armed=armed: checker(n, armed)) for n in (3, 9, 11) for name, armed in (("rand", False), ("voll", True))},
        "scale": f"{STAGE} == 0 && math.mod(query.life_time, 0.2) > 0.12 ? 0 : 1"},
    # Anni: Zeilenfehler – rot (tief) oder blau (hoch), hinter sich eine blasser werdende Spur
    "zeile": {
        "size": [0.2, 0.2], "stages": 3, "look": 2, "material": "entity_alphablend", "sheet": [16, 40], "wide": [30, 3],
        "parts": [("strahl", [bone("root", []), bar(0.6, 14, 1.8, [1, 1, 2, 2])], ["@rot", "@blau"], LOOK)]
        + [(f"spur{s}", [bone("root", []), *[bar(1.2, 14, 1.2, [1, 9 + k * 8, 2, 2], f"spur{k}", (0, (-1 if s == 1 else 1) * (k + 1) * 3.2, 0)) for k in range(4)]], ["@rot", "@blau"], LOOK, f"{STAGE} == {s}") for s in (1, 2)],
        "images": {name: (lambda c=c: rows(*[(*rgb(c), a) for a in (255, 90, 120, 50, 85, 36, 55, 24, 32, 14)])) for name, c in (("rot", 0xFF3040), ("blau", 0x40A0FF))},
        "scale": [f"{STAGE} == 0 ? 0.35 : 1", f"{STAGE} == 0 ? 0.35 : 1", "math.min(1, query.life_time * 4)"]},
    # Anni: Pixelregen
    "pixelwurf": {
        "size": [0.6, 0.6], "look": 6, "material": "entity_alphatest", "sheet": [8, 8],
        "parts": [("wurf", [bone("root", []), bone("dreh", [quad([-6, 2, -6], [12, 12, 12], [0, 0, 8, 8], ALL)], (0, 8, 0), "root")], [f"@farbe{i}" for i in range(6)], LOOK)],
        "images": {f"farbe{i}": (lambda c=c: pixel(rgb(c))) for i, c in enumerate(PIXELS)}, "moves": {"taumeln": ("1", {"dreh": {"rotation": ["query.life_time * 260", "query.life_time * 340", 0]}})}},
    # Anni: Rückruck – dorthin reißt es dich gleich zurück
    "rueckbild": {
        "size": [0.2, 0.2], "material": "entity_alphablend", "sheet": [16, 32], "wide": [2, 3],
        "parts": [("bild", [bone("root", []), *[bone(f"blatt{i}", [quad([-8, 0, 0], [16, 32, 0], [0, 0, 16, 32], ("north", "south"))], (0, 0, 0), "root", (0, 90 * i, 0)) for i in range(2)]], ["@zeilen"], None)],
        "images": {"zeilen": flicker}, "moves": {"flimmern": ("1", {"root": {"scale": ["math.sin(query.life_time * 2900) > 0.6 ? 1.3 : 1", 1, "math.sin(query.life_time * 2300) > 0.7 ? 0.7 : 1"]}})}},
}


# ---------------------------------------------------------------------------------------------------------------- Leiber aus Gliedern
MAW = "query.property('kingdomsatwar:maw')"
#: Die umgewandelten Schlangen tragen alle Glieder übereinander im Kopf. Hier bekommt der Kopf seinen Drehpunkt (`center`) und einen Rachen, der auf- und
#: zugeht (Eigenschaft kingdomsatwar:maw), und aus den Schichten s1, s2 … werden eigene Wesen: je Glied eines. `show`: Knochen, die nur bei dieser
#: Gestalt (kingdomsatwar:look) zu sehen sind.
SERPENTS = {
    "world_eater": {
        "center": [0, 17.984, 0], "wide": 16,
        "maw": {**{f"lip{k}": {"rotation": [f"24 - 68 * variable.maw + math.sin(query.life_time * (variable.maw > 0.5 ? 1950 : 140) + {k * 75}) * (variable.maw > 0.5 ? 3 * variable.maw : 1.2)", 0, 0]} for k in range(8)},
                "tusk_left": {"rotation": [0, "(variable.maw - 0.35) * 16", 0]}, "tusk_right": {"rotation": [0, "(0.35 - variable.maw) * 16", 0]}},
        "limbs": {
            "weltenglied": {"layers": [("s1", "entity_alphatest"), ("s2", "entity_alphablend")], "size": [4.4, 4.4], "scale": 2, "show": {"world_overworld": 0, "world_nether": 1, "world_end": 2, "world_frost": 3}},
            "weltenschwanz": {"layers": [("s25", "entity_alphatest"), ("s26", "entity_alphablend")], "size": [3.4, 3.4], "scale": 2,
                              "moves": {"tail2": {"rotation": [0, "math.sin(query.life_time * 90) * 7", 0]}, "tail3": {"rotation": [0, "math.sin(query.life_time * 90 - 60) * 11", 0]}, "fin": {"rotation": [0, "math.sin(query.life_time * 90 - 120) * 14", 0]}}},
        }},
}


def sheet(ctx, model, picture):
    """Ein Bild der Java-Mod, so hoch, wie das Modell sein Blatt kennt: Beim Bau auf ein fertiges Paket ist dessen leeres Ende schon abgeschnitten (sheets.py)."""
    shape = json.loads((ctx.rp / f"models/entity/{model}.geo.json").read_text(encoding="utf-8"))["minecraft:geometry"][0]["description"]
    return picture[:round(picture.shape[1] * shape["texture_height"] / shape["texture_width"])]


def pivoted(model, center, bone="richtung") -> None:
    """Setzt einen Knochen um alles: Um ihn neigt sich das Modell."""
    for b in model["bones"]:
        b.setdefault("parent", bone)
    model["bones"].insert(0, {"name": bone, "pivot": center})


def serpents(ctx) -> int:
    count = 0
    read = lambda path: json.loads((ctx.rp / path).read_text(encoding="utf-8"))

    def put(pack, path, value):
        file = (ctx.bp if pack == "bp" else ctx.rp) / path
        ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    for name, spec in SERPENTS.items():
        if not (ctx.rp / f"entity/{name}.entity.json").is_file():
            ctx.warn(f"welten: {name} fehlt")
            continue
        client, models = read(f"entity/{name}.entity.json"), read(f"models/entity/{name}.geo.json")
        d = client["minecraft:client_entity"]["description"]
        shapes = {g["description"]["identifier"]: g for g in models["minecraft:geometry"]}
        wide = spec["wide"]
        if any(layer not in d["geometry"] for own in spec["limbs"].values() for layer, _ in own["layers"]):
            count += len(spec["limbs"])
            continue                                                # (schon geschehen: Der Bau setzt auf ein fertiges Paket auf)
        for limb, own in spec["limbs"].items():
            made, controllers_ = [], {}
            for i, (layer, material) in enumerate(own["layers"]):
                model = json.loads(json.dumps(shapes[d["geometry"][layer]]))
                model["description"].update({"identifier": f"geometry.kaw.{limb}.{layer}", "visible_bounds_width": 8, "visible_bounds_height": 8, "visible_bounds_offset": [0, 2, 0]})
                pivoted(model, spec["center"])
                made.append(model)
                controllers_[f"controller.render.kaw.{limb}.{layer}"] = {
                    "geometry": f"Geometry.{layer}", "materials": [{"*": f"Material.{layer}"}], "textures": [f"Texture.{layer}"], **({"ignore_lighting": True} if i else {}),
                    **({"part_visibility": [{"*": True}, *[{bone_name: f"{LOOK} == {look}"} for bone_name, look in own["show"].items()]]} if own.get("show") else {})}
            scale = own["scale"]
            lift = own["size"][1] * 8 / scale - spec["center"][1]       # die Mitte des Modells in die Mitte des Trefferkastens
            put("rp", f"models/entity/{limb}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": made})
            put("rp", f"render_controllers/{limb}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": controllers_})
            put("rp", f"animations/{limb}.animation.json", movements(limb, {"leib": ("1", {"richtung": {"rotation": PITCH, "position": [0, lift, 0]}, **own.get("moves", {})})}))
            put("rp", f"entity/{limb}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
                "identifier": f"kingdomsatwar:{limb}", "min_engine_version": ENGINE, "materials": {layer: material for layer, material in own["layers"]},
                "textures": {layer: d["textures"][layer] for layer, _ in own["layers"]}, "geometry": {layer: f"geometry.kaw.{limb}.{layer}" for layer, _ in own["layers"]},
                "animations": {"leib": f"animation.kaw.{limb}.leib"}, "scripts": {"scale": f"{scale} * query.property('kingdomsatwar:size')", "animate": ["leib"]}, "render_controllers": list(controllers_)}}})
            put("bp", f"entities/{limb}.json", puppet(limb, own["size"], 1, len(own.get("show", ())), {"kingdomsatwar:size": {"type": "float", "range": [0.0, 2.0], "default": 1.0, "client_sync": True}}))
            count += 1
        # der Kopf allein
        head = shapes[d["geometry"]["default"]]
        head["description"].update({"visible_bounds_width": wide, "visible_bounds_height": wide, "visible_bounds_offset": [0, 2, 0]})
        pivoted(head, spec["center"])
        put("rp", f"models/entity/{name}.geo.json", {"format_version": models["format_version"], "minecraft:geometry": [head]})
        for part in ("materials", "textures", "geometry"):
            d[part] = {"default": d[part]["default"]}
        d["render_controllers"] = d["render_controllers"][:1]
        moves = {"neigung": ("1", {"richtung": {"rotation": PITCH}}), "rachen": ("1", spec["maw"])}
        d.setdefault("animations", {}).update({f"w_{move}": f"animation.kaw.{name}.w_{move}" for move in moves})
        scripts = d.setdefault("scripts", {})
        scripts.setdefault("animate", []).extend(f"w_{move}" for move in moves)
        scripts.setdefault("initialize", []).append("variable.maw = 0.12;")
        scripts.setdefault("pre_animation", []).append(f"variable.maw = variable.maw + ({MAW} - variable.maw) * math.min(1, query.delta_time * 7);")
        put("rp", f"entity/{name}.entity.json", client)
        put("rp", f"animations/{name}.welten.animation.json", movements(name, {f"w_{move}": value for move, value in moves.items()}))
        body = json.loads((ctx.bp / f"entities/{name}.json").read_text(encoding="utf-8"))
        body["minecraft:entity"]["description"].setdefault("properties", {})["kingdomsatwar:maw"] = {"type": "float", "range": [0.0, 1.0], "default": 0.12, "client_sync": True}
        put("bp", f"entities/{name}.json", body)
    return count


def geometry(name, spec) -> dict:
    wide = spec.get("wide", [spec["size"][0] + 1.5, spec["size"][1] + 1.5])
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": f"geometry.kaw.{name}.{part}", "texture_width": spec["sheet"][0], "texture_height": spec["sheet"][1],
        "visible_bounds_width": wide[0], "visible_bounds_height": wide[1], "visible_bounds_offset": [0, wide[1] / 2, 0]}, "bones": bones} for part, bones, *_ in spec["parts"]]}


def client(name, spec) -> dict:
    textures, controllers = {}, []
    for part, _, images, _, *when in spec["parts"]:
        for i, image in enumerate(images):
            textures[f"{part}{i}"] = f"textures/kaw/entity/{name}_{image[1:]}" if image.startswith("@") else image
        controllers.append({f"controller.render.kaw.{name}.{part}": when[0]} if when else f"controller.render.kaw.{name}.{part}")
    scale = spec.get("scale", "1")
    scripts = {**(dict(zip(("scaleX", "scaleY", "scaleZ"), scale)) if isinstance(scale, list) else {"scale": scale}), "animate": [{move: when} if when != "1" else move for move, (when, _) in spec.get("moves", {}).items()]}
    if spec.get("first"):
        scripts["initialize"] = spec["first"]
    if spec.get("before"):
        scripts["pre_animation"] = spec["before"]
    return {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": f"kingdomsatwar:{name}", "min_engine_version": ENGINE, "materials": {"default": spec["material"]}, "textures": textures,
        "geometry": {part: f"geometry.kaw.{name}.{part}" for part, *_ in spec["parts"]}, "animations": {move: f"animation.kaw.{name}.{move}" for move in spec.get("moves", {})},
        "scripts": scripts, "render_controllers": controllers}}}


def controllers(name, spec) -> dict:
    found = {}
    for part, _, images, choose, *_ in spec["parts"]:
        many = len(images) > 1
        found[f"controller.render.kaw.{name}.{part}"] = {
            **({"arrays": {"textures": {"Array.bild": [f"Texture.{part}{i}" for i in range(len(images))]}}} if many else {}),
            "geometry": f"Geometry.{part}", "materials": [{"*": "Material.default"}], "textures": [f"Array.bild[{choose}]" if many else f"Texture.{part}0"], "ignore_lighting": True}
    return {"format_version": "1.8.0", "render_controllers": found}


def movements(name, moves) -> dict:
    return {"format_version": "1.8.0", "animations": {f"animation.kaw.{name}.{move}": {"loop": True, "bones": bones} for move, (_, bones) in moves.items()}}


#: Die Hände des Königs schweben frei: In Java greifen sie bis zum Ziel, in der Aufnahme schlagen sie zu seinen Füßen auf. Zugabe auf ihre Bewegung,
#: (Zeit, [links, oben, vorn] in Blöcken) – dazwischen gleichmäßig.
REACH = {"shattered_king": (2.2, {
    **{f"slam_{side}": {f"{side}_hand": [(0, [0, 0, 0]), (0.55, [0, 1.2, 4.6]), (0.95, [0, 1.6, 5]), (1.1, [0, -2.5, 5]), (1.4, [0, -2.5, 5]), (1.75, [0, 0, 0])]} for side in ("left", "right")},
    "quake": {f"{side}_hand": [(0, [0, 0, 0]), (0.6, [0, 0, 2.6]), (0.95, [0, 0, 3.4]), (1.1, [0, -2.5, 3.5]), (2.85, [0, -2.5, 3.5]), (3.35, [0, 0, 0])] for side in ("left", "right")},
    "rift": {f"{side}_hand": [(0, [0, 0, 0]), (0.6, [0, 0, 3.2]), (0.9, [0, -2.5, 4]), (1.7, [0, -2.5, 3.2]), (1.95, [0, 0, 0])] for side in ("left", "right")},
    "sweep": {f"{side}_hand": [(0, [0, 0, 0]), (0.6, [0, -1.2, 1.5]), (0.75, [0, -1.8, 2.5]), (1.1, [0, -1.6, 2]), (1.4, [0, 0, 0])] for side in ("left", "right")},
})}


def stretch(data, name):
    """Zählt die Zugaben aus REACH zu den aufgezeichneten Bewegungen."""
    scale, clips = REACH[name]
    if data["animations"].setdefault(f"animation.kaw.{name}.gestreckt", {"loop": True, "bones": {}}).get("anim_time_update"):
        return
    data["animations"][f"animation.kaw.{name}.gestreckt"]["anim_time_update"] = "0"        # (ein Merkzeichen: Auf einem fertigen Paket ist das schon geschehen)
    for clip, bones in clips.items():
        moves = data["animations"][f"animation.kaw.{name}.{clip}"]["bones"]
        for bone, path in bones.items():
            old = moves.setdefault(bone, {}).get("position", {"0.0": [0, 0, 0]})
            old = {float(k): [float(x) for x in v] for k, v in old.items()} if isinstance(old, dict) else {0.0: [float(x) for x in old]}

            def at(keys, t):
                keys = sorted(keys.items())
                if t <= keys[0][0]:
                    return keys[0][1]
                for (a, va), (b, vb) in zip(keys, keys[1:]):
                    if t <= b:
                        f = (t - a) / (b - a)
                        return [p + (q - p) * f for p, q in zip(va, vb)]
                return keys[-1][1]
            more = {t: [x * 16 / scale, y * 16 / scale, -z * 16 / scale] for t, (x, y, z) in path}
            moves[bone]["position"] = {str(t): [round(p + q, 2) for p, q in zip(at(old, t), at(more, t))] for t in sorted({*old, *more})}


def kraken(ctx):
    """Was dem Kraken noch fehlt: der Griff mit dem rechten Fangarm (aufgezeichnet ist der linke), sein Tod (die Arme erschlaffen, der Mantel kippt nach
    hinten) – und dass er sich beim Losschwimmen und Ausgleiten Zeit lässt."""
    file, client = ctx.rp / "animations/kraken.animation.json", ctx.rp / "entity/kraken.entity.json"
    if not file.is_file():
        return
    data, face = json.loads(file.read_text(encoding="utf-8")), json.loads(client.read_text(encoding="utf-8"))
    clips, kind = data["animations"], "animation.kaw.kraken."
    clips[kind + "grab_right"] = {**clips[kind + "grab"], "bones": {bone.replace("_left", "_right"): move for bone, move in clips[kind + "grab"]["bones"].items()}}
    slack = lambda angle: {"rotation": {"0.0": [0, 0, 0], "2.0": [round(math.degrees(angle), 2), 0, 0]}}
    bones = {f"arm{i}" + (f"_{k}" if k else ""): slack(0.2 if k else 0.7) for i in range(8) for k in range(6)}
    clips[kind + "death"] = {"animation_length": 5.5, "loop": "hold_on_last_frame", "bones": {
        **bones, "tentacle_left": slack(0.9), "tentacle_right": slack(0.9), "mantle": slack(-0.5), "beak": {"position": {"0.0": [0, 0, 0], "2.0": [0, -1.5, 0]}}}}
    description = face["minecraft:client_entity"]["description"]
    description["animations"].update({name: kind + name for name in ("grab_right", "death")})
    scripts = description["scripts"]
    scripts["pre_animation"] = [line.replace("* 3.33", "* 0.7") if "p_swim" in line else line for line in scripts["pre_animation"]]
    for path, value in ((file, data), (client, face)):
        ctx._make_room(path)
        path.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    schrolli.remember(ctx, "kraken", {"grab_right": 72, "death": 110})


#: Glieder, die bei Anni für einen Augenblick in eine falsche Haltung springen
LIMBS = ("body", "head", "jaw", "rightArm", "right_forearm", "hammer", "leftArm", "left_forearm", "left_hand", "leftLeg", "rightLeg", "skirt")


def anni(ctx):
    """Annis Bildfehler (AnniTrollRenderer): Ein rotes und ein cyanfarbenes Abbild laufen quer zur Blickrichtung neben ihm her, je weiter, je kaputter er
    gerade ist. Für einzelne Augenblicke (ein Zwanzigstel einer Sekunde) steht er daneben, springt ein Glied in eine falsche Haltung, oder von ihm ist nur
    fehlende Textur zu sehen. Anni 2.0 trägt sein eigenes Bild: rotes Auge, roter Bildschirm."""
    shape, face, way = ctx.rp / "models/entity/anni_troll.geo.json", ctx.rp / "entity/anni_troll.entity.json", ctx.rp / "render_controllers/anni_troll.render_controllers.json"
    if not shape.is_file():
        return
    folder, picture = "assets/kingdomsatwar/textures/entity/anni_troll/anni_troll", "textures/kaw/entity/anni_troll"
    load = lambda name: sheet(ctx, "anni_troll", np.asarray(Image.open(ctx.source(f"{folder}{name}.png")).convert("RGBA"), float))
    image = lambda values: Image.fromarray(np.clip(values, 0, 255).round().astype(np.uint8), "RGBA")
    # je heller es leuchtet, desto durchsichtiger die Bildstelle (Stoff „entity_emissive_alpha“, wie in entity_looks.py)
    base, glow = load("_v2"), load("_v2_glow")
    light = glow[..., :3] * glow[..., 3:] / 255
    strength = light.max(-1, keepdims=True) / 255
    strength[strength < 0.05] = 0
    solid = (base[..., 3:] > 127) | (strength > 0)
    color = base[..., :3] * (1 - strength) + np.minimum(base[..., :3] * 0.35 + light, 255) * strength
    schrolli.save(ctx, f"{picture}_v2.png", image(np.concatenate([np.where(solid, color, 0), np.where(solid, np.maximum(255 * (1 - strength * 0.97), 3), 0)], -1)))
    schrolli.save(ctx, f"{picture}_fehlt.png", image(load("_missing")))
    ghost = load("")
    for name, tint in (("rot", (255, 40, 80)), ("cyan", (40, 230, 255))):
        schrolli.save(ctx, f"{picture}_{name}.png", image(np.concatenate([ghost[..., :3] * np.array(tint) / 255, np.where(ghost[..., 3:] > 127, 74, 0)], -1)))

    for name in ("s1", "s2"):                                       # (die deckenden Bilder aus der allgemeinen Umwandlung)
        (ctx.rp / f"{picture}_{name}.png").unlink(missing_ok=True)

    def put(file, value):
        ctx._make_room(file)
        file.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    # die Abbilder hängen an einem eigenen Knochen, der sie versetzt
    data = json.loads(shape.read_text(encoding="utf-8"))
    model = data["minecraft:geometry"][0]
    data["minecraft:geometry"] = [model]
    for name in ("rot", "cyan"):
        twin = json.loads(json.dumps(model))
        twin["description"]["identifier"] = f"geometry.kaw.anni_troll.{name}"
        for b in twin["bones"]:
            b.setdefault("parent", f"bild_{name}")
        twin["bones"].insert(0, {"name": f"bild_{name}", "pivot": [0, 0, 0]})
        data["minecraft:geometry"].append(twin)
    put(shape, data)
    side = "query.camera_rotation(1) - query.body_y_rotation"
    across = [f"math.cos({side}) * -variable.weit", 0, f"math.sin({side}) * variable.weit"]
    bones = {"bild_rot": {"position": across}, "bild_cyan": {"position": [f"math.cos({side}) * variable.weit", 0, f"math.sin({side}) * -variable.weit"]}, "root": {"position": ["variable.ruck_x", "variable.ruck_y", "variable.ruck_z"]}}
    for i, bone in enumerate(LIMBS):
        bones[bone] = {"rotation": [f"variable.glied == {i} ? variable.glied_{axis} : 0" for axis in "xyz"]}
    ctx.write("rp", "animations/anni_troll.welten.animation.json", movements("anni_troll", {"fehler": ("1", bones)}))
    client = json.loads(face.read_text(encoding="utf-8"))
    d = client["minecraft:client_entity"]["description"]
    d["textures"] = {"default": picture, "v2": f"{picture}_v2", "fehlt": f"{picture}_fehlt", "s1": f"{picture}_rot", "s2": f"{picture}_cyan"}
    d["geometry"].update({"s1": "geometry.kaw.anni_troll.rot", "s2": "geometry.kaw.anni_troll.cyan"})
    d["animations"]["fehler"] = "animation.kaw.anni_troll.fehler"
    scripts, once = d["scripts"], lambda value, name: f"variable.{name} = variable.neu ? ({value}) : variable.{name};"
    if "fehler" not in scripts["animate"]:
        scripts["animate"].append("fehler")
        scripts["initialize"] += [f"variable.{name} = {start};" for name, start in (("takt", 0), ("neu", 0), ("wirr", 0.2), ("weit", 0.8), ("fehlt", 0), ("daneben", 0), ("glied", -1), *((f"{kind}_{axis}", 0) for kind in ("ruck", "glied") for axis in "xyz"))]
        scripts["pre_animation"] += [
            "variable.wirr = math.max(variable.p_lagging > 0.5 ? 0.7 : 0, variable.p_version2 > 0.5 ? 0.55 : (variable.p_glitch_mode > 0.5 ? 0.45 : 0.2));",
            "variable.neu = query.life_time >= variable.takt;", "variable.takt = variable.neu ? query.life_time + 0.05 : variable.takt;",
            once("0.48 + variable.wirr * 1.44 + (math.random(0, 1) < 0.15 ? variable.wirr * 1.92 : 0)", "weit"),
            once("math.random(0, 1) < (variable.wirr >= 0.7 ? 0.1 : variable.wirr * 0.06)", "fehlt"),
            once("math.random(0, 1) < variable.wirr * 0.35", "daneben"),
            *(once(f"variable.daneben ? math.random(-1, 1) * (1.28 + variable.wirr * 4) * {part} : 0", f"ruck_{axis}") for axis, part in (("x", 1), ("y", 0.5), ("z", 1))),
            once(f"math.random(0, 1) < (variable.wirr >= 0.5 ? 0.16 : (variable.wirr >= 0.4 ? 0.12 : 0.05)) ? math.floor(math.random(0, {len(LIMBS)})) : -1", "glied"),
            *(once(f"math.random({-most}, {most})", f"glied_{axis}") for axis, most in (("x", 45), ("y", 45), ("z", 34)))]
    put(face, client)
    control = json.loads(way.read_text(encoding="utf-8"))
    control["render_controllers"]["controller.render.kaw.anni_troll"].update({
        "arrays": {"textures": {"Array.bild": ["Texture.default", "Texture.v2", "Texture.fehlt"]}}, "textures": ["Array.bild[variable.fehlt ? 2 : (variable.p_version2 > 0.5 ? 1 : 0)]"]})
    put(way, control)


#: Weißglühend (Malleus), strahlend (Asteria), in der Zugabe (MissMystik): Farbe, Stärke, Schwankung, Grad je Sekunde. Das Script schaltet es (shine)
SHIMMER = {"glutschmied": (0xFFE6B0, 0.13, 0.05, 344), "asteria": (0xC8E6FF, 0.13, 0.05, 286), "miss_mystik": (0xFFB0E8, 0.14, 0.06, 344)}


def shimmer(ctx):
    for name, (color, strong, sway, speed) in SHIMMER.items():
        file = ctx.rp / f"render_controllers/{name}.render_controllers.json"
        if not file.is_file():
            continue
        data = json.loads(file.read_text(encoding="utf-8"))
        data["render_controllers"][f"controller.render.kaw.{name}"]["overlay_color"] = {
            **{part: round((color >> shift & 255) / 255, 3) for part, shift in (("r", 16), ("g", 8), ("b", 0))},
            "a": f"query.property('kingdomsatwar:glanz') ? {strong} + {sway} * math.sin(query.life_time * {speed}) : 0"}
        ctx._make_room(file)
        file.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")


#: Breite, Höhe und Mitte dessen, was von ihnen zu sehen sein kann – im Maßstab des Spiels: Schwingen, Fangarme und freie Hände dürfen am Bildrand nicht
#: verschwinden, und die Umwandlung rechnet ohne den Maßstab des Wesens
SEEN = {"reef_colossus": (20, 12, 4), "moth_queen": (16, 10, 2), "glutschmied": (7, 9, 2.5), "asteria": (16, 9, 1.5), "miss_mystik": (6, 6, 2), "anni_troll": (8, 11, 3), "shattered_king": (18, 14, 4), "kraken": (60, 45, 10)}


def seen(ctx):
    for name, (wide, high, center) in SEEN.items():
        file = ctx.rp / f"models/entity/{name}.geo.json"
        if not file.is_file():
            continue
        data = json.loads(file.read_text(encoding="utf-8"))
        for model in data["minecraft:geometry"]:
            model["description"].update({"visible_bounds_width": wide, "visible_bounds_height": high, "visible_bounds_offset": [0, center, 0]})
        ctx._make_room(file)
        file.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")


#: So nah an der Kamera (Blöcke bis zu den Füßen) verschwindet, was sonst das ganze Bild füllte: Annis farbige Abbilder (gemessen im Film vom 24.12.: vier
#: Zehntel des Bilds rosa, wenn man vor seinem Bauch steht), seine Kopien, sein Nachbild und das Abbild an der Stelle, an die der Rückruck einen zurückholt
DISCREET = {"anni_troll": (("s1", "s2"), 6), "glitch_clone": (None, 2.2), "rueckbild": (None, 2.4)}


def discreet(ctx):
    for name, (parts, far) in DISCREET.items():
        file = ctx.rp / f"render_controllers/{name}.render_controllers.json"
        if not file.is_file():
            continue
        data = json.loads(file.read_text(encoding="utf-8"))
        for id_, control in data["render_controllers"].items():
            if parts is None or id_.rsplit(".", 1)[-1] in parts:
                control["part_visibility"] = [{"*": f"query.distance_from_camera > {far}"}]
        ctx._make_room(file)
        file.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")


def run(ctx):
    kraken(ctx)
    anni(ctx)
    shimmer(ctx)
    seen(ctx)
    discreet(ctx)
    for name in REACH:
        file = ctx.rp / f"animations/{name}.animation.json"
        if file.is_file():
            data = json.loads(file.read_text(encoding="utf-8"))
            stretch(data, name)
            ctx._make_room(file)
            file.write_text(json.dumps(data, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")

    def change(pack, source, path, fn):
        """Liest eine umgewandelte Datei und schreibt sie geändert zurück (oder unter neuem Namen)."""
        folder = ctx.bp if pack == "bp" else ctx.rp
        if not (folder / source).is_file():
            ctx.warn(f"welten: {source} fehlt")
            return
        value = json.loads((folder / source).read_text(encoding="utf-8"))
        value = fn(value) or value
        if source == path and folder / path not in ctx.from_base:
            (folder / path).unlink()
        ctx.write(pack, path, value)

    for name, spec in PUPPETS.items():
        source, moves = spec.get("of", name), dict(spec.get("moves", {}))
        if "fly" in spec:
            def shape(data, spec=spec, name=name, source=source, moves=moves):
                x, y, z = aligned(data, source, name, spec)
                moves["richtung"] = ("1", {"richtung": {"rotation": ["query.target_x_rotation", 0, 0], "position": [0, -y, -z]}, **({"rolle": {"rotation": [0, 0, f"query.life_time * {spec['roll']}"]}} if spec.get("roll") else {})})
            change("rp", f"models/entity/{source}.geo.json", f"models/entity/{name}.geo.json", shape)

        if "bounds" in spec:
            def bounds(data, spec=spec):
                for model in data["minecraft:geometry"]:
                    wide, high, middle_ = spec["bounds"]
                    model["description"].update({"visible_bounds_width": wide, "visible_bounds_height": high, "visible_bounds_offset": [0, middle_, 0]})
            change("rp", *[f"models/entity/{name}.geo.json"] * 2, bounds)

        def body(data, spec=spec, name=name):
            old = data["minecraft:entity"]
            box = old["components"]["minecraft:collision_box"]
            keep = {k: v for k, v in old["description"].get("properties", {}).items() if k in ("kingdomsatwar:look", "kingdomsatwar:poses")}
            return puppet(name, spec.get("size", [box["width"], box["height"]]), spec.get("stages", 1), len(spec.get("tint", ())) or spec.get("look", 0), keep)

        def face(data, spec=spec, name=name, moves=moves):
            description = data["minecraft:client_entity"]["description"]
            description["identifier"] = f"kingdomsatwar:{name}"
            description.pop("spawn_egg", None)
            if "fly" in spec:
                description["geometry"] = {k: v.replace(spec["of"], name) for k, v in description["geometry"].items()}
            scripts = description.setdefault("scripts", {})
            if "scale" in spec:
                scripts["scale"] = spec["scale"]
            if "ghost" in spec:
                description["materials"] = {key: "entity_alphablend" for key in description["materials"]}
            for key, field in (("first", "initialize"), ("before", "pre_animation")):
                if key in spec:
                    scripts[field] = spec[key]
            if moves:
                description.setdefault("animations", {}).update({f"w_{move}": f"animation.kaw.{name}.w_{move}" for move in moves})
                playing = scripts.setdefault("animate", [])
                playing.extend(x for move, (when, _) in moves.items() if (x := {f"w_{move}": when} if when != "1" else f"w_{move}") not in playing)
        change("bp", f"entities/{source}.json", f"entities/{name}.json", body)
        change("rp", f"entity/{source}.entity.json", f"entity/{name}.entity.json", face)
        if moves:
            ctx.write("rp", f"animations/{name}.welten.animation.json", movements(name, {f"w_{move}": value for move, value in moves.items()}))
        if "tint" in spec:
            def color(data, colors=spec["tint"]):
                part = lambda shift: _choose([round((c >> shift & 255) / 255, 3) for c in colors])
                for controller in data["render_controllers"].values():
                    controller["overlay_color"] = {"r": part(16), "g": part(8), "b": part(0), "a": "0.5" if "ghost" in spec else "0.6"}
                    if "ghost" in spec:
                        controller.pop("ignore_lighting", None)
            change("rp", *[f"render_controllers/{name}.render_controllers.json"] * 2, color)
        if "ghost" in spec:
            picture = sheet(ctx, name, np.array(Image.open(ctx.source(spec["ghost"])).convert("RGBA")))
            picture[..., 3] = np.where(picture[..., 3] > 0, 217, 0)
            schrolli.save(ctx, f"textures/kaw/entity/{name}.png", Image.fromarray(picture, "RGBA"))
    things = {**THINGS, **schrolli.THINGS}
    schrolli.shots(ctx)
    for name, spec in things.items():
        ctx.write("bp", f"entities/{name}.json", puppet(name, spec["size"], spec.get("stages", 1), spec.get("look", 0), spec.get("properties")))
        ctx.write("rp", f"models/entity/{name}.geo.json", geometry(name, spec))
        ctx.write("rp", f"entity/{name}.entity.json", client(name, spec))
        ctx.write("rp", f"render_controllers/{name}.render_controllers.json", controllers(name, spec))
        if spec.get("moves"):
            ctx.write("rp", f"animations/{name}.animation.json", movements(name, spec["moves"]))
        for image, draw in spec.get("images", {}).items():
            file = ctx.rp / f"textures/kaw/entity/{name}_{image}.png"
            ctx._make_room(file)
            file.parent.mkdir(parents=True, exist_ok=True)
            draw().save(file, optimize=True)
    limbs = serpents(ctx)
    ctx.report(f"{len(PUPPETS) + len(things) + 1 + limbs} Requisiten der Weltenbosse")
