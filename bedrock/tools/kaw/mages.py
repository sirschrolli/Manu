"""Spiegelbilder der Erzmagier (Teil des Schritts „bosses“): In der Java-Mod sieht jedes aus wie sein Meister, durchscheinend und flackernd. Der Export
kennt nur eines – hier bekommt es die Gestalten aller sechs (Eigenschaft kingdomsatwar:look, 0 bis 5) und keinen eigenen Verstand: Was es tut, sagt ihm
bp/scripts/boss/mages/images.js."""
import json

#: Reihenfolge der Elemente (auch in bp/scripts/boss/mages/common.js)
ELEMENTS = ["fire", "ice", "lightning", "nature", "earth", "water"]
NAME = "mage_image"
LOOK = "query.property('kingdomsatwar:look')"


def change(ctx, pack, path, fn) -> bool:
    file = (ctx.bp if pack == "bp" else ctx.rp) / path
    if not file.is_file():
        return False
    value = json.loads(file.read_text(encoding="utf-8"))
    fn(value)
    ctx.from_base.discard(file)
    file.unlink()
    file.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    return True


def body(data):
    entity = data["minecraft:entity"]
    entity["description"].setdefault("properties", {})["kingdomsatwar:look"] = {"type": "int", "range": [0, len(ELEMENTS) - 1], "default": 0, "client_sync": True}
    c = entity["components"]
    for key in list(c):
        if key.startswith(("minecraft:behavior.", "minecraft:navigation.", "minecraft:movement.", "minecraft:jump.")) or key in ("minecraft:loot", "minecraft:experience_reward", "minecraft:ambient_sound_interval"):
            del c[key]
    c["minecraft:physics"] = {"has_gravity": False}
    c["minecraft:knockback_resistance"] = {"value": 1}
    c.pop("minecraft:pushable_by_entity", None)
    c["minecraft:fire_immune"] = {}


def face(data):
    d = data["minecraft:client_entity"]["description"]
    d["materials"] = {"default": "entity_alphablend"}
    d["textures"] = {e: f"textures/kaw/entity/{e}_mage" for e in ELEMENTS}
    d["geometry"] = {e: f"geometry.kaw.{e}_mage" for e in ELEMENTS}
    d["render_controllers"] = [f"controller.render.kaw.{NAME}"]


def run(ctx) -> None:
    mantle(ctx)
    if not change(ctx, "bp", f"entities/{NAME}.json", body) or not change(ctx, "rp", f"entity/{NAME}.entity.json", face):
        ctx.warn("Spiegelbild der Magier: kein umgewandeltes Wesen")
        return
    ctx.write("rp", f"render_controllers/{NAME}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {f"controller.render.kaw.{NAME}": {
        "arrays": {"textures": {"Array.look": [f"Texture.{e}" for e in ELEMENTS]}, "geometries": {"Array.form": [f"Geometry.{e}" for e in ELEMENTS]}},
        "geometry": f"Array.form[{LOOK}]", "materials": [{"*": "Material.default"}], "textures": [f"Array.look[{LOOK}]"],
        "color": {"r": 1.0, "g": 1.0, "b": 1.0, "a": "math.clamp(query.life_time * 2, 0, 1) * (0.55 + 0.12 * math.sin(query.life_time * 458))"}}}})


# ------------------------------------------------------------------------------------------------------------------ Was einen Erzmagier umhüllt
#: MageRenderer in Java: das Siegel aus Licht unter ihm, die zwei Runenringe und der Schleier seines Schilds, Isoldes Eisklingen (so viele, wie ihr Frostpanzer noch hält).
#: Das Script (mages/common.js, `mantle`) sagt es in einer Zahl: kingdomsatwar:huelle = Klingen (0 bis 6), +8 Schild, +16 er meditiert, +32 er stirbt; kingdomsatwar:boden: So
#: hoch schwebt er über dem Grund. Das Durchscheinende (Siegel, Schleier) steht in EINEM Modell und nie hintereinander: Der Schleier hat nur Außenseiten.
COLORS = {"fire": 0xFF6A1A, "ice": 0x9FE8FF, "lightning": 0xFFE94A, "nature": 0x7FE05A, "earth": 0xC8A070, "water": 0x4FD0F0}
#: Bildpunkte je Block: Die Magier sind um 1,3 vergrößert, ihre Hülle ist es in Java nicht
B, BLADES = 16 / 1.3, 6
WORN = "query.property('kingdomsatwar:huelle')"
bit = lambda n: f"math.mod(math.floor({WORN} / {n}.0), 2.0)"  # noqa: E731


def light_model(ctx) -> tuple:
    """Siegel (128 × 128, ohne Stern: drei Ringe mit einer Blüte, wie jeder Zauberkreis hier) und Schleier."""
    import numpy as np
    from PIL import Image

    from . import bossart, rig
    from .spells import bone, load
    picture = np.zeros((128, 192, 4), np.float32)
    picture[:, :128] = bossart._circle(128)
    picture[:, :128, 3] = np.clip(picture[:, :128, 3] * 1.15, 0, 1)
    veil = load(ctx, "block/magic_table_beam")
    picture[:64, 128:160] = np.dstack([np.ones((64, 32, 3)), veil[..., 3] * 0.5])
    half, wide, r = 1.4 * B, 0.66 * B, 1.2 * B
    seal = {"origin": rig.vec(-half, 0, -half), "size": rig.vec(2 * half, 0, 2 * half), "uv": {"up": {"uv": [0, 0], "uv_size": [128, 128]}}}
    sheets = [{"origin": rig.vec(-wide / 2, -0.2 * B, -r), "size": rig.vec(wide, 3.2 * B, 0), "pivot": [0, 0, 0], "rotation": rig.vec(0, i * 30, 0), "uv": {"north": {"uv": [128, 0], "uv_size": [32, 64]}}} for i in range(12)]
    return [bone("siegel", cubes=[seal]), bone("schleier", cubes=sheets)], (192, 128), Image.fromarray((picture * 255 + 0.5).astype(np.uint8), "RGBA")


def faces(cube) -> dict:
    """Die Bilder der sechs Seiten einzeln, auch wenn der Quader nur sagt, wo sein Schnittbogen liegt (er wird hier kleiner, der Bogen bleibt)."""
    if isinstance(cube["uv"], dict):
        return cube["uv"]
    (u, v), (w, h, d) = cube["uv"], cube["size"]
    side = {"east": ([u, v + d], [d, h]), "north": ([u + d, v + d], [w, h]), "west": ([u + d + w, v + d], [d, h]), "south": ([u + 2 * d + w, v + d], [w, h]), "up": ([u + d, v], [w, d]), "down": ([u + d + w, v + d], [w, -d])}
    if cube.get("mirror"):
        side["east"], side["west"] = side["west"], side["east"]
        side = {f: ([at[0] + size[0], at[1]], [-size[0], size[1]]) for f, (at, size) in side.items()}
    return {f: {"uv": at, "uv_size": size} for f, (at, size) in side.items() if size[0] and size[1]}


def rune_model(ctx) -> tuple:
    """Zwei Ringe aus je zehn Runen (die Zeichen des Magietischs: Stern, Flamme, Eis, Blatt, Berg, Welle, Kreis – ohne den gezackten Blitz, der in einem Runenring wie eine
    verbotene Rune aussähe) und sechs Eislanzen."""
    import numpy as np
    from PIL import Image

    from . import rig
    from .spells import SPELL, bone, bright, load, model_at
    lance, (wide, high) = model_at(ctx, "IceLance", 0)
    base, signs = SPELL.format("ice_lance"), load(ctx, "block/magic_table_glyphs")
    ice = bright(load(ctx, base), load(ctx, base + "_glow"))
    sheet = np.zeros((16 + high, max(128, wide), 4), np.float32)
    sheet[:16, :128] = np.dstack([np.ones((16, 128, 3)), (signs[..., 3] > 0.55) * 1.0])
    fine = ice.shape[0] // high                                   # (die Lanze ist feiner gemalt als ihr Maß)
    sheet[16:, :wide] = ice[::fine, ::fine] if fine > 1 else ice
    size, r, bones = 0.42 * B, 1.15 * B, []
    for ring, up in ((0, 0.7), (1, 2.0)):
        cubes = []
        for i in range(10):
            sign = (0, 1, 2, 4, 5, 6, 7)[(i + ring * 3) % 7] * 16
            cubes.append({"origin": rig.vec(-size / 2, up * B - size / 2, -r), "size": rig.vec(size, size, 0), "pivot": [0, 0, 0], "rotation": rig.vec(0, i * 36, 0),
                          "uv": {"north": {"uv": [sign, 0], "uv_size": [16, 16]}, "south": {"uv": [sign + 16, 0], "uv_size": [-16, 16]}}})
        bones.append(bone(f"ring{ring}", cubes=cubes))
    # die Klingen kreisen schräg um sie, längs ihrer Bahn
    s, y, z = 0.7 / 1.3, 1.5 * B, -1.25 * B
    bones.append(bone("kreis"))
    place = lambda p: (p[0] * s, p[1] * s + y, p[2] * s + z)  # noqa: E731
    for i in range(BLADES):
        bones += [bone(f"arm{i}", "kreis", rotation=(0, i * 360 / BLADES, 0)), bone(f"k{i}_wiegt", f"arm{i}", (0, y, z), (25, 90, 0))]
        for part in lance:
            cubes = []
            for cube in part.get("cubes", []):
                made = {"origin": rig.vec(*place(cube["origin"])), "size": rig.vec(*(v * s for v in cube["size"])), "uv": {f: {"uv": [u["uv"][0], u["uv"][1] + 16], "uv_size": u["uv_size"]} for f, u in faces(cube).items()}}
                if "rotation" in cube:
                    made.update(rotation=cube["rotation"], pivot=rig.vec(*place(cube.get("pivot", part["pivot"]))))
                cubes.append(made)
            above = part.get("parent")
            bones.append(bone(f"k{i}_{part['name']}", f"k{i}_{above}" if above else f"k{i}_wiegt", place(part["pivot"]), part.get("rotation"), cubes))
    return bones, (sheet.shape[1], sheet.shape[0]), Image.fromarray((np.clip(sheet, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA")


def mantle(ctx) -> None:
    from .entity_looks import CUTOUT, GLASSY
    from .spells import geometry
    shapes, pictures = [], {}
    for name, (bones, size, picture) in (("licht", light_model(ctx)), ("runen", rune_model(ctx))):
        shapes.append(geometry(f"mage_huelle.{name}", bones, size, 5, 5))
        pictures[name] = f"textures/kaw/entity/mage_huelle_{name}"
        (ctx.rp / "textures/kaw/entity").mkdir(parents=True, exist_ok=True)
        ctx.from_base.discard(ctx.rp / f"{pictures[name]}.png")
        (ctx.rp / f"{pictures[name]}.png").unlink(missing_ok=True)
        picture.save(ctx.rp / f"{pictures[name]}.png")
    ctx.write("rp", "models/entity/mage_huelle.geo.json", {"format_version": "1.12.0", "minecraft:geometry": shapes})
    bob = lambda i: f"math.sin(query.life_time * 137.5 + {round(i * 74.5, 1)}) * {round(0.25 * B, 2)}"  # noqa: E731
    ctx.write("rp", "animations/mage_huelle.animation.json", {"format_version": "1.8.0", "animations": {"animation.kaw.mage_huelle": {"loop": True, "bones": {
        "siegel": {"position": [0, f"(0.12 - query.property('kingdomsatwar:boden')) * {round(B, 2)}", 0], "rotation": [0, "variable.siegel", 0]},
        "ring0": {"rotation": [0, "query.life_time * 60.0", 0], "scale": "variable.schild"}, "ring1": {"rotation": [0, "query.life_time * -44.0", 0], "scale": "variable.schild"},
        "schleier": {"rotation": [0, "query.life_time * 16.0", 0], "scale": ["variable.schild", 1, "variable.schild"]}, "kreis": {"rotation": [0, "query.life_time * 52.0", 0]},
        **{f"arm{i}": {"position": [0, bob(i), 0]} for i in range(BLADES)}}}}})
    alive = f"{WORN} < 32"
    look = lambda name, color, parts: {"geometry": f"Geometry.{name}", "materials": [{"*": f"Material.{name}"}], "textures": [f"Texture.{name}"], "ignore_lighting": True, "color": color, "part_visibility": [{"*": True}, *parts]}  # noqa: E731
    for element, value in COLORS.items():
        tone = [(value >> shift & 255) / 255 for shift in (16, 8, 0)]
        pale = [round(v * 0.6 + 0.4, 3) for v in tone]
        ctx.write("rp", f"render_controllers/{element}_mage_huelle.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {
            f"controller.render.kaw.{element}_mage_licht": look("licht", {**dict(zip("rgb", (round(v, 3) for v in tone))), "a": f"{bit(16)} ? 0.85 : 0.5"}, [{"schleier": "variable.schild > 0.02"}]),
            f"controller.render.kaw.{element}_mage_runen": look("runen", {**dict(zip("rgb", pale)), "a": 1.0}, [{"ring*": "variable.schild > 0.02"}, *({f"k{i}_*": f"math.mod({WORN}, 8.0) > {i}.5"} for i in range(BLADES))])}})

        def body_of(data):
            data["minecraft:entity"]["description"].setdefault("properties", {}).update({
                "kingdomsatwar:huelle": {"type": "int", "range": [0, 63], "default": 0, "client_sync": True}, "kingdomsatwar:boden": {"type": "float", "range": [0.0, 4.0], "default": 0.55, "client_sync": True}})

        def face_of(data, element=element):
            d = data["minecraft:client_entity"]["description"]
            d["materials"].update(licht=GLASSY, runen=CUTOUT)
            d["textures"].update(pictures)
            d["geometry"].update({name: f"geometry.kaw.mage_huelle.{name}" for name in pictures})
            d.setdefault("animations", {})["huelle"] = "animation.kaw.mage_huelle"
            s = d.setdefault("scripts", {})
            s.setdefault("initialize", []).extend(["variable.schild = 0.0;", "variable.siegel = 0.0;"])
            s.setdefault("pre_animation", []).extend([f"variable.schild = math.clamp(variable.schild + ({bit(8)} ? query.delta_time : -query.delta_time) * 4.0, 0.0, 1.0);",
                                                      f"variable.siegel = math.mod(variable.siegel + query.delta_time * ({bit(16)} ? 12.0 : 40.0), 360.0);"])
            s.setdefault("animate", []).append("huelle")
            d["render_controllers"] += [{f"controller.render.kaw.{element}_mage_licht": alive}, {f"controller.render.kaw.{element}_mage_runen": f"{alive} && (variable.schild > 0.02 || math.mod({WORN}, 8.0) > 0)"}]
        if not change(ctx, "bp", f"entities/{element}_mage.json", body_of) or not change(ctx, "rp", f"entity/{element}_mage.entity.json", face_of):
            ctx.warn(f"Hülle des Magiers: {element}_mage fehlt")
