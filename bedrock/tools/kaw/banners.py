"""Die Banner mit den Wappen der Reiche: Turm, Rabe, Sonne, Schwan, Löwe, Adler, Wolf, Schwert und Krone.

Auf einem Banner von Minecraft kann Bedrock nur die Muster von Minecraft zeigen, darum hing an den Burgen lange eine Raute. Jedes Wappen ist deshalb ein eigener
Block (`kingdomsatwar:eisenmark_banner` …, dazu `army_banner` für den Spieler und `robber_banner` für die Raubritter), gebaut wie das Banner von Minecraft: ein Tuch
von 20 × 40 Bildpunkten an einer Querstange, frei an einem Mast oder flach an der Wand. Das Tuch wird aus den Bannerbildern der Java-Mod gemalt.

  rp/textures/kaw/block/banner, kaw/item/banner     Tuch und Bild im Gepäck
  bp/blocks, bp/items                               der Block (kaw:wall: an der Wand, kaw:turn: Achteldrehungen des Masts) und sein Gegenstand
  bp/scripts/data/banners.js                        welches Wappen es als Banner gibt und seine Grundfarbe

An den Burgen und Türmen hängen sie statt der Banner von Minecraft (`block`, gerufen von structures.py) – auch wo ein Wappen nur Streifen oder eine Kugel zeigt: Wer ein
Banner mitnimmt, soll am Schneidertisch genau dieses Reich nachahmen können, und was ein Banner von Minecraft zeigt, sieht ihm ein Script nicht an."""
import json

import numpy as np
from PIL import Image

from . import blockmasse, heraldry
from .common import MOD
from .mcstructure import Structure

STEP = 54
#: Womit Minecraft seine Banner färbt
DYES = {"white": 0xF9FFFE, "orange": 0xF9801D, "magenta": 0xC74EBD, "light_blue": 0x3AB3DA, "yellow": 0xFED83D, "lime": 0x80C71F, "pink": 0xF38BAA, "gray": 0x474F52, "light_gray": 0x9D9D97,
        "cyan": 0x169C9C, "purple": 0x8932B8, "blue": 0x3C44AA, "brown": 0x835432, "green": 0x5E7C16, "red": 0xB02E26, "black": 0x1D1D21}
NAMES = {"white": ("Weißes", "White"), "orange": ("Oranges", "Orange"), "yellow": ("Gelbes", "Yellow"), "purple": ("Violettes", "Purple"), "blue": ("Blaues", "Blue"), "green": ("Grünes", "Green"),
         "red": ("Rotes", "Red"), "black": ("Schwarzes", "Black")}
#: Die Muster von Minecraft, die auf den Wappen vorkommen, und der Rand: Endungen der Farbwörter („Weißer Pfahl“) und die Namen auf Englisch
WORDS = {"border": ("er Bord", "Bordure"), "stripe_downleft": ("er Schräglinksbalken", "Bend Sinister"), "stripe_downright": ("er Schrägbalken", "Bend"), "stripe_center": ("er Pfahl", "Pale"),
         "stripe_top": ("es Bannerhaupt", "Chief"), "circle": ("e Kugel", "Roundel"), "half_horizontal": ("e obere Hälfte", "Per Fess")}
STEMS = {"white": "Weiß", "orange": "Orange", "yellow": "Gelb", "purple": "Violett", "blue": "Blau", "green": "Grün", "red": "Rot", "black": "Schwarz", "brown": "Braun", "light_gray": "Hellgrau"}
W, H, HEM = 20, 40, 3
SIZE = 2 / 3                                                              # so viel kleiner als sein Modell zeichnet Minecraft ein Banner
LEAN = 2.25                                                               # Grad, um die das Tuch unten nach vorn hängt


def coats(ctx) -> dict:
    """Name -> Wappen: die der Reiche, das des eigenen Heers (goldene Krone auf Blau) und das der Raubritter (roter Rabe auf Schwarz)."""
    known = getattr(ctx, "_banner_coats", None)
    if known is None:
        known = ctx._banner_coats = heraldry.coats(ctx) | {
            "army": {"field": "blue", "border": "yellow", "layers": [(f"{MOD}:crown", "yellow")]}, "robber": {"field": "black", "border": "red", "layers": [(f"{MOD}:raven", "red")]}}
    return known


def _layers(coat: dict) -> list:
    return [*coat["layers"], *([("minecraft:border", coat["border"])] if coat["border"] else [])]


def name_of(ctx, java: str, nbt: dict | None) -> str | None:
    """Welches dieser Wappen hängt hier? None: ein gewöhnliches Banner. `java`: „minecraft:purple_wall_banner[facing=north]“."""
    patterns = (nbt or {}).get("patterns")
    if not patterns or not java.partition("[")[0].endswith("_banner"):    # (manche Fahne haben in Java danach Dachziegel oder Mauer überbaut: Das Muster steht noch da, das Banner nicht)
        return None
    known = getattr(ctx, "_banner_keys", None)
    if known is None:                                                     # (das Heer trägt dasselbe Wappen wie der Entwurf r3; dieser kommt später und gilt)
        known = ctx._banner_keys = {(coat["field"], *_layers(coat)): name for name, coat in coats(ctx).items()}
    field = java.partition("[")[0].removeprefix("minecraft:").removesuffix("_banner").removesuffix("_wall")
    name = known.get((field, *((str(layer["pattern"]), layer["color"]) for layer in patterns)))
    if name is None and any(str(layer["pattern"]).startswith(MOD) for layer in patterns):
        ctx.warn(f"Kein eigenes Banner für {field} mit {patterns}")
    return name


def block(ctx, java: str, nbt: dict | None) -> tuple | None:
    """Der Eintrag für die Palette eines Bauwerks (Kennung, Zustände), wo das Banner eines Reichs hängt."""
    name = name_of(ctx, java, nbt)
    if name is None:
        return None
    states = dict(pair.split("=") for pair in java.partition("[")[2].rstrip("]").split(","))
    wall = "facing" in states
    turn = 0 if wall else int(states["rotation"])                          # Sechzehntel, 0 schaut nach Süden
    front = states["facing"] if wall else ("south", "west", "north", "east")[turn // 4]
    return f"{MOD}:{name}_banner", (("kaw:turn", turn % 4), ("kaw:wall", wall), ("minecraft:cardinal_direction", front))


# ------------------------------------------------------------------------------------------------ Das Tuch
def rgb(name: str) -> np.ndarray:
    value = DYES[name]
    return np.array([value >> 16 & 255, value >> 8 & 255, value & 255], float)


def shape(name: str) -> np.ndarray:
    """Ein Muster von Minecraft auf der Vorderseite: wie stark es deckt (40 × 20)."""
    yy, xx = np.mgrid[0:H, 0:W]
    u, v = (xx + 0.5) / W, (yy + 0.5) / H
    if name == "border":
        return (xx < HEM) | (xx >= W - HEM) | (yy < HEM) | (yy >= H - HEM)
    return {"stripe_downright": np.abs(u - v) < 0.17, "stripe_downleft": np.abs(1 - u - v) < 0.17, "stripe_center": np.abs(u - 0.5) < 0.16, "stripe_top": v < 0.325, "half_horizontal": v < 0.5,
            "circle": (xx + 0.5 - W / 2) ** 2 + (yy + 0.5 - H / 2) ** 2 < 4.6 ** 2}[name]


def weave() -> np.ndarray:
    """Wie hell das Tuch ist: ein grobes Gewebe, das in weichen Falten hängt, die Säume ein wenig dunkler."""
    yy, xx = np.mgrid[0:H, 0:W]
    seed = np.random.default_rng(20)
    out = 0.945 + 0.028 * np.cos((xx + 0.5) / W * 4 * np.pi + yy * 0.035) + seed.normal(0, 0.014, (H, W)) + 0.012 * ((xx + yy) % 2)
    out[:, [0, -1]] -= 0.045
    out[[0, -1]] -= 0.05
    return out - 0.03 * (yy / H) ** 2


def wood(h: int, w: int, seed: int) -> np.ndarray:
    grain = np.random.default_rng(seed).normal(0, 5, (h, w, 1))
    return np.array([121, 94, 57], float) * (1.06 - 0.2 * np.arange(w) / max(1, w - 1))[None, :, None] + grain


def cloth(ctx, coat: dict) -> np.ndarray:
    """Das Bild eines Banners, aufgeteilt wie bei Minecraft (64 × 64): vorn ab (1, 1), hinten ab (22, 1), Mast und Stange daneben."""
    sheet, folds = np.zeros((64, 64, 3)), weave()
    for x, dim, mirror in ((1, 1.0, False), (22, 0.93, True)):
        shade = (folds[:, ::-1] if mirror else folds)[..., None] * dim
        face = rgb(coat["field"]) * shade
        for pattern, color in _layers(coat):
            space, _, short = pattern.partition(":")
            if space == MOD:
                art = np.array(Image.open(ctx.source(f"assets/{MOD}/textures/entity/banner/{short}.png")).convert("RGBA"), float)[1:1 + H, x:x + W]
                cover, tone = art[..., 3:] / 255, art[..., :1] / 255 / dim
            else:
                cover = shape(short)[..., None].astype(float)
                cover, tone = cover[:, ::-1] if mirror else cover, 1.0
            face = face * (1 - cover) + rgb(color) * tone * (0.35 + 0.65 * shade / dim) * dim * cover
        sheet[1:1 + H, x:x + W] = face
    # die Kanten: was am Rand des Tuchs steht, ein wenig dunkler
    front = sheet[1:1 + H, 1:1 + W]
    sheet[1:1 + H, 0], sheet[1:1 + H, 21] = front[:, 0] * 0.86, front[:, -1] * 0.86
    sheet[0, 1:1 + W], sheet[1 + H, 1:1 + W] = front[0] * 0.9, front[-1] * 0.8
    sheet[1:43, 44:48] = np.concatenate([wood(42, 2, 3), wood(42, 2, 4) * 0.9], 1)
    sheet[44:48, 0:20] = np.concatenate([wood(20, 2, 5), wood(20, 2, 6) * 0.9], 1).transpose(1, 0, 2)
    alpha = np.full((64, 64, 1), 255.0)
    return np.concatenate([np.clip(sheet, 0, 255), alpha], 2).round().astype(np.uint8)


def icon(sheet: np.ndarray) -> np.ndarray:
    """Im Gepäck: das Tuch an seiner Stange, Bildpunkt für Bildpunkt."""
    out = np.zeros((48, 48, 4), np.uint8)
    out[3:48, 23:25] = np.resize(sheet[1:43, 44:46], (45, 2, 4))
    out[2:4, 13:35] = np.resize(sheet[44:46, 0:20], (2, 22, 4))
    out[2, 13:35, :3] = np.clip(out[2, 13:35, :3] * 1.15, 0, 255)
    out[4:4 + H, 14:14 + W] = sheet[1:1 + H, 1:1 + W]
    return out


# ------------------------------------------------------------------------------------------------ Form und Block
def _box(lo, size, u: float, v: float, w: float, h: float, d: float, faces: dict | None = None) -> dict:
    """Ein Kasten in den Maßen des Bannermodells von Minecraft (y von unten), hier schon auf Blockgröße gebracht. Sein Bild liegt ausgebreitet ab (u, v)."""
    uv = {"north": [u + d, v + d, w, h], "south": [u + 2 * d + w, v + d, w, h], "east": [u, v + d, d, h], "west": [u + d + w, v + d, d, h], "up": [u + d, v, w, d], "down": [u + d, v + d + h, w, d]}
    uv.update(faces or {})
    r = lambda values: [round(float(n), 4) for n in values]               # noqa: E731
    return {"origin": r(n * SIZE for n in lo), "size": r(n * SIZE for n in size), "uv": {side: {"uv": [a, b], "uv_size": [c, e]} for side, (a, b, c, e) in uv.items()}}


def _wood(lo, size, long: bool) -> dict:
    """Mast (steht) und Querstange (liegt) nehmen sich je ein Stück Holz vom Rand des Bilds."""
    if long:
        faces = {side: [44 + 2 * (side in ("south", "west")), 1, 2, 42] for side in ("north", "east", "south", "west")} | {side: [44, 1, 2, 2] for side in ("up", "down")}
    else:
        faces = {side: [0, 44 + 2 * (side in ("south", "down")), 20, 2] for side in ("north", "south", "up", "down")} | {side: [0, 44, 2, 2] for side in ("east", "west")}
    return _box(lo, size, 0, 0, 1, 1, 1, faces)


def geometry(name: str, wall: bool, turn: int = 0) -> dict:
    """Schaut nach Norden (−z). An der Wand hängt es 20,5 Punkte über der Blockmitte des Modells herab, am Mast 44. `turn`: so viele Achteldrehungen weiter im Uhrzeigersinn."""
    top, z, angle = (20.5, 8.5, 0) if wall else (44, -2, 22.5 * turn)
    wood_parts = [_wood([-10, top - 2, z + 1] if wall else [-10, top - 2, -1], [20, 2, 2], False), *([] if wall else [_wood([-1, 0, -1], [2, 42, 2], True)])]
    # Das Tuch kippt um seine Oberkante und dreht sich mit dem Mast: beides in einem, dafür rückt der Kasten dorthin, wo seine Oberkante nach der Drehung liegt
    edge = np.array([0, top, z + 1]) * SIZE
    seat = blockmasse._turn(0, angle, 0) @ edge
    sheet = _box([-10, top - 40, z], [20, 40, 1], 0, 0, W, H, 1)
    sheet["origin"] = [round(float(v), 4) for v in np.array(sheet["origin"]) - edge + seat]
    sheet |= {"pivot": [round(float(v), 4) for v in seat], "rotation": [-LEAN, angle, 0]}
    cubes = [*({**part, **({"pivot": [0, 0, 0], "rotation": [0, angle, 0]} if angle else {})} for part in wood_parts), sheet]
    return {"description": {"identifier": f"geometry.kaw.block.{name}", "texture_width": 64, "texture_height": 64, "visible_bounds_width": 2, "visible_bounds_height": 4, "visible_bounds_offset": [0, 0.5, 0]},
            "bones": [{"name": "block", "pivot": [0, 0, 0], "cubes": cubes}]}


SHAPE = "realm_banner"


def write(ctx, name: str, coat: dict) -> None:
    from .war import save
    identifier, sheet = f"{MOD}:{name}_banner", cloth(ctx, coat)
    texture = ctx.terrain_texture(f"{name}_banner", save(ctx, f"textures/kaw/block/banner/{name}", sheet))
    look = {"minecraft:geometry": f"geometry.kaw.block.{SHAPE}_0", "minecraft:selection_box": {"origin": [-4, 0, -4], "size": [8, 16, 8]}}
    turn = "q.block_state('minecraft:cardinal_direction')"
    ctx.rewrite("bp", f"blocks/{name}_banner.json", {"format_version": "1.26.70", "minecraft:block": {
        "description": {"identifier": identifier, "menu_category": {"category": "none"}, "states": {"kaw:wall": [False, True], "kaw:turn": [0, 1, 2, 3]},
                        "traits": {"minecraft:placement_direction": {"enabled_states": ["minecraft:cardinal_direction"], "y_rotation_offset": 180}}},
        "components": {
            "minecraft:destructible_by_mining": {"base_time_to_destroy": 1.5}, "minecraft:destructible_by_explosion": {"explosion_resistance": 1},
            "minecraft:tags": ["minecraft:is_axe_item_destructible"], "minecraft:map_color": "#8f7748", "minecraft:instrument_sound": {"up": "note.bassattack"},
            "minecraft:movable": {"movement_type": "popped"}, "minecraft:connection_rule": {"accepts_connections_from": "none"},
            "minecraft:destruction_particles": {"texture": ctx.terrain_texture("mc_oak_planks", "textures/blocks/planks_oak")},
            "minecraft:material_instances": {"*": {"texture": texture, "render_method": "opaque", "ambient_occlusion": 0.0, "face_dimming": True}},
            "minecraft:collision_box": False, "minecraft:light_dampening": 0,
            "minecraft:liquid_detection": {"detection_rules": [{"liquid_type": "water", "can_contain_liquid": False, "on_liquid_touches": "blocking"}]},
            **look, f"{MOD}:realm_banner": {}},
        "permutations": [
            *({"condition": f"!q.block_state('kaw:wall') && q.block_state('kaw:turn') == {n}", "components": {"minecraft:geometry": f"geometry.kaw.block.{SHAPE}_{n}"}} for n in (1, 2, 3)),
            {"condition": "q.block_state('kaw:wall')", "components": {"minecraft:geometry": f"geometry.kaw.block.{SHAPE}_wall", "minecraft:selection_box": {"origin": [-8, 0, 4.5], "size": [16, 14, 3.5]}}},
            *({"condition": f"{turn} == '{side}'", "components": {"minecraft:transformation": {"rotation": [0, angle, 0]}}} for side, angle in (("south", 180), ("west", 90), ("east", 270)))]}})
    ctx.blocks_json[identifier] = {"sound": "wood"}
    ctx.rewrite("bp", f"items/{name}_banner.json", {"format_version": "1.26.70", "minecraft:item": {
        "description": {"identifier": identifier, "menu_category": {"category": "none"}},
        "components": {"minecraft:display_name": {"value": f"tip.{identifier}"}, "minecraft:icon": {"textures": {"default": ctx.item_texture(f"{name}_banner", save(ctx, f"textures/kaw/item/banner/{name}", icon(sheet)))}},
                       "minecraft:max_stack_size": 16, "minecraft:fuel": {"duration": 15}, "minecraft:block_placer": {"block": identifier, "replace_block_item": True}}}})
    words = [caption(ctx, *layer) for layer in _layers(coat)]
    texts = [f"{NAMES[coat['field']][i]} Banner" for i in (0, 1)]
    ctx.text(f"tile.{identifier}.name", *texts)
    ctx.text(f"tip.{identifier}", *("\\n§7".join([texts[i], *(word[i] for word in words)]) for i in (0, 1)))


def old(ctx, name: str, coat: dict) -> None:
    """Wie dieses Banner bis Fassung 1.0.14 aussah (ein Banner von Minecraft mit einer Raute statt des Wappentiers), auf einem Stein: Daran erkennt war/realm/banners.js in Welten, die es schon
    gab, welche Banner es tauschen darf – und welche ein Spieler aufgehängt hat."""
    from .structures import COLORS, EMBLEM, NO_CROSS, PATTERNS
    layers = coat["layers"] if name != "army" else [("minecraft:rhombus", "yellow"), ("minecraft:circle", "blue")]
    codes = [(PATTERNS.get(pattern.partition(":")[2], EMBLEM) if pattern.startswith("minecraft:") else EMBLEM, color) for pattern, color in layers]
    codes = [(code, color) for code, color in codes if code not in NO_CROSS] + ([("bo", coat["border"])] if coat["border"] else [])
    file = ctx.bp / f"structures/kaw/war/old_{name}.mcstructure"
    file.parent.mkdir(parents=True, exist_ok=True)
    file.unlink(missing_ok=True)
    Structure(np.array([[[0], [1]]], np.int32), [("minecraft:stone", ()), ("minecraft:standing_banner", (("ground_sign_direction", 8),))], block_entities={(0, 1, 0): {
        "id": "Banner", "Base": COLORS.index(coat["field"]), "Type": 0, "Patterns": [{"Color": COLORS.index(color), "Pattern": code} for code, color in codes]}}).write(file)


def caption(ctx, pattern: str, color: str) -> tuple:
    """Was unter dem Namen steht, auf Deutsch und Englisch: „Weißer Turm“, „Hellgrauer Bord“."""
    space, _, short = pattern.partition(":")
    if space == MOD:
        key = f"block.{MOD}.banner.{short}.{color}"
        return ctx.name(key), ctx.name(key, "en_US")
    ending, english = WORDS[short]
    return STEMS[color] + ending, f"{color.replace('_', ' ').title()} {english}"


def run(ctx) -> None:
    all_coats = coats(ctx)
    for name, coat in all_coats.items():
        write(ctx, name, coat)
        old(ctx, name, coat)
    ctx.rewrite("rp", f"models/blocks/{SHAPE}.geo.json", {"format_version": "1.21.0", "minecraft:geometry": [
        *(geometry(f"{SHAPE}_{n}", False, n) for n in range(4)), geometry(f"{SHAPE}_wall", True)]})
    ctx.rewrite("bp", "scripts/data/banners.js", "// Erzeugt von tools/kaw/banners.py: die Banner mit den Wappen der Reiche (Block „kingdomsatwar:<Name>_banner“) und ihre Grundfarbe.\n"
                f"export const FIELDS = {json.dumps({name: coat['field'] for name, coat in all_coats.items()}, separators=(',', ':'))};\n")
    ctx.report(f"{len(all_coats)} Banner")
