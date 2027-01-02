"""Das verschlossene Fass (scripts/craft/barrel_lock.js): Minecrafts Fass kann in Bedrock niemand vor Trichtern und Kolben schützen, darum wird beim Verschließen dieser Block daraus. Er sieht genauso
aus – seine Bilder kommen aus dem Spiel selbst –, dazu hängt vorn das kleine Vorhängeschloss der Java-Mod (client/lock/BarrelLockRenderer, textures/entity/barrel_lock.png). In seinem Blockwesen
liegen siebenundzwanzig Plätze und die Eigenschaften „lock“ (Besitzer und PIN). Weder Explosion noch Feuer noch Kolben kommen ihm bei; wer ihn abbauen darf, entscheidet das Script."""
from . import blockmasse
from .blockmodels import CORNERS, Element, Face, cube, fit_uv
from .common import MOD

STEP = 73
NAME = "locked_barrel"
#: facing_direction von Minecrafts Fass (unten, oben, Norden, Süden, Westen, Osten) -> so gedreht (erst um x, dann um y); gebaut ist es stehend, der Deckel oben
TURNS = {0: (180, 0), 1: (0, 0), 2: (270, 0), 3: (270, 180), 4: (270, 90), 5: (270, 270)}
#: Gehäuse und Bügel wie in Java: Ecke im Bild, kleinste Ecke, Größe – um die Mitte des Deckels, y nach unten, −z vom Fass weg
LOCK = [((0, 0), (-2, -1, -2), (4, 4, 2)), ((0, 6), (-1.5, -3, -1.5), (1, 2, 1)), ((4, 6), (.5, -3, -1.5), (1, 2, 1)), ((8, 6), (-1.5, -4, -1.5), (3, 1, 1))]


def plain() -> Element:
    whole = lambda name: Face((name,), (0, 0, 16, 16))  # noqa: E731
    return Element((0, 0, 0), (16, 16, 16), {"up": whole("deckel"), "down": whole("boden"), **{side: whole("seite") for side in ("north", "south", "west", "east")}})


def hung(corner: tuple, low: tuple, size: tuple) -> Element:
    """Ein Kasten des Schlosses auf dem Deckel des stehenden Fasses. Welcher Bildpunkt an welche Ecke gehört, rechnet Java so (ModelPart.Cube)."""
    (u, v), (w, h, d) = corner, size
    points = [(low[0] + w * x, low[1] + h * y, low[2] + d * z) for z in (0, 1) for x, y in ((0, 0), (1, 0), (1, 1), (0, 1))]
    placed = [(8 - x, 16 - z, 8 - y) for x, y, z in points]          # so legt der Zeichner der Java-Mod es auf ein Fass, das nach oben schaut
    faces = {}
    for four, (u0, v0, u1, v1) in (((5, 4, 0, 1), (u + d, v, u + d + w, v + d)), ((2, 3, 7, 6), (u + d + w, v + d, u + d + 2 * w, v)), ((0, 4, 7, 3), (u, v + d, u + d, v + d + h)),
                                   ((1, 0, 3, 2), (u + d, v + d, u + d + w, v + d + h)), ((5, 1, 2, 6), (u + d + w, v + d, u + 2 * d + w, v + d + h)),
                                   ((4, 5, 6, 7), (u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h))):
        seen = {placed[k]: uv for k, uv in zip(four, ((u1, v0), (u0, v0), (u0, v1), (u1, v1)))}
        lo, hi = (tuple(f(p[i] for p in placed) for i in range(3)) for f in (min, max))
        side = next(s for s, corners in CORNERS.items() if {tuple((lo, hi)[c[i]][i] for i in range(3)) for c in corners} == set(seen))
        if side == "down" and lo[1] == 16:
            continue                                                 # liegt auf dem Deckel: Die sieht niemand
        uv, turn = fit_uv([seen[tuple((lo, hi)[c[i]][i] for i in range(3))] for c in CORNERS[side]])
        faces[side] = Face(("schloss",), uv, turn)
    return Element(lo, hi, faces)


def run(ctx) -> None:
    slot = lambda face: face.layers[0]  # noqa: E731
    bones = [{"name": "fass", "pivot": [0, 0, 0], "cubes": [cube(plain(), slot)]}, {"name": "schloss", "pivot": [0, 0, 0], "cubes": [cube(hung(*part), slot) for part in LOCK]}]
    if wrong := blockmasse.faults(bones):
        raise ValueError(f"Fassschloss: {'; '.join(wrong)}")
    ctx.write("rp", f"models/blocks/{NAME}.geo.json", {"format_version": "1.21.0", "minecraft:geometry": [{"description": {
        "identifier": f"geometry.kaw.block.{NAME}", "texture_width": 16, "texture_height": 16, "visible_bounds_width": 2, "visible_bounds_height": 2, "visible_bounds_offset": [0, .5, 0]}, "bones": bones}]})
    vanilla = {key: ctx.terrain_texture(f"mc_{name}", f"textures/blocks/{name}") for key, name in
               (("deckel", "barrel_top"), ("offen", "barrel_top_open"), ("boden", "barrel_bottom"), ("seite", "barrel_side"))}
    look = lambda texture: {"texture": texture, "render_method": "alpha_test_single_sided"}  # noqa: E731
    materials = {"*": look(vanilla["seite"]), **{key: look(vanilla[key]) for key in ("deckel", "boden", "seite")},
                 "schloss": look(ctx.terrain_texture("barrel_lock", ctx.copy_texture("entity/barrel_lock", "block/barrel_lock")))}
    ctx.write("bp", f"blocks/{NAME}.json", {"format_version": "1.26.70", "minecraft:block": {
        "description": {"identifier": f"{MOD}:{NAME}", "menu_category": {"category": "none"}, "states": {"kaw:facing": list(TURNS), "kaw:open": [False, True]}},
        "components": {
            f"{MOD}:{NAME}": {},
            "minecraft:block_entity": {"dynamic_properties": True, "container": {"slot_count": 27, "title": "container.barrel"}},
            "minecraft:geometry": f"geometry.kaw.block.{NAME}", "minecraft:material_instances": materials,
            "minecraft:collision_box": True, "minecraft:selection_box": True,
            # (Mit voller Dämpfung bekäme das Schloss das Licht aus dem Inneren des Fasses: Es wäre schwarz)
            "minecraft:light_dampening": 0,
            "minecraft:destructible_by_mining": {"base_time_to_destroy": 2.5}, "minecraft:tags": ["minecraft:is_axe_item_destructible"],
            "minecraft:destructible_by_explosion": False, "minecraft:movable": {"movement_type": "immovable"},
            "minecraft:map_color": "#8f7748", "minecraft:instrument_sound": {"up": "note.bassattack"}, "minecraft:destruction_particles": {"texture": vanilla["seite"]},
            "minecraft:loot": f"loot_tables/blocks/{NAME}.json"},
        "permutations": [
            *({"condition": f"q.block_state('kaw:facing') == {facing}", "components": {"minecraft:transformation": {"rotation": [x, y, 0]}}} for facing, (x, y) in TURNS.items() if x or y),
            {"condition": "q.block_state('kaw:open')", "components": {"minecraft:material_instances": {**materials, "deckel": look(vanilla["offen"])}}}]}})
    ctx.write("bp", f"loot_tables/blocks/{NAME}.json", {"pools": [{"rolls": 1, "entries": [{"type": "item", "name": name, "weight": 1}]} for name in ("minecraft:barrel", f"{MOD}:barrel_lock")]})
    ctx.blocks_json[f"{MOD}:{NAME}"] = {"sound": "wood"}
    ctx.text(f"tile.{MOD}:{NAME}.name", "Verschlossenes Fass", "Locked Barrel")
    ctx.report("das verschlossene Fass")
