"""Die Kette, an der man einen gefesselten Räuber führt (Java: client/renderer/ChainLeash) – statt des braunen Stricks, den Minecraft zeichnet.

Der Räuber zeichnet sie selbst: eine zweite Gestalt aus Kettengliedern, vom Halseisen zur Hand dessen, der ihn führt. Wo die Hand ist, schickt der Server
(Eigenschaften chain_x/y/z, scripts/war/bounty/captive.js) als Rest von 128 Blöcken; das Gerät gleitet dorthin und rechnet in jedem Bild, wie die Kette durchhängt.
Jedes Glied ist gleich lang, es werden nur so viele gezeigt, wie die Kette lang ist. (Dieselbe Rechnung wie bei der Angelschnur, line.py; gerufen von bounty.py.)"""
import json

import numpy as np

#: So viele Glieder hat die Kette höchstens; eines ist acht Bildpunkte ihres Bilds lang, das Band darin drei breit (0,11 Block, wie in Java)
LINKS, BAND = 22, 0.11
LINK = BAND * 8 / 3
TURN = 128
NECK, AHEAD = 1.43, 0.13                                                  # wo das Halseisen sitzt (Blöcke über den Füßen, davor)
ON = "q.property('kingdomsatwar:chain') > 0"


def picture() -> np.ndarray:
    """Ein Glied von vorn, darin das nächste von der Kante (und umgekehrt für das andere Band), stehend und liegend."""
    dark, steel, light = (38, 41, 54, 255), (74, 82, 100, 255), (112, 121, 142, 255)
    ring = ["LSD", "S.D", "S.D", "S.D", "LSD", ".S.", ".L.", ".S."]
    colors = {"L": light, "S": steel, "D": dark, ".": (0, 0, 0, 0)}
    front = np.array([[colors[c] for c in row] for row in ring], np.uint8)
    side = np.roll(front, 4, axis=0)
    out = np.zeros((16, 16, 4), np.uint8)
    out[0:8, 0:3], out[0:8, 4:7] = front, side
    out[8:11, 0:8], out[12:15, 0:8] = front.transpose(1, 0, 2), side.transpose(1, 0, 2)
    return out


def geometry() -> dict:
    """Jedes Glied ein Balken von einem Block nach vorn (−z), aus zwei gekreuzten Bändern."""
    wide = round(BAND * 16, 3)
    flat = {side: {"uv": [0, 0], "uv_size": [3, 8]} for side in ("up", "down")}
    tall = {side: {"uv": [0, 12], "uv_size": [8, 3]} for side in ("east", "west")}
    bones = [{"name": "chain_world", "pivot": [0, 0, 0]}]
    bones += [{"name": f"chain_{i}", "parent": "chain_world", "pivot": [0, 0, 0], "cubes": [
        {"origin": [-wide / 2, 0, -16], "size": [wide, 0, 16], "uv": flat}, {"origin": [0, -wide / 2, -16], "size": [0, wide, 16], "uv": tall}]} for i in range(LINKS)]
    return {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry.kaw.captive_chain", "texture_width": 16, "texture_height": 16, "visible_bounds_width": 16, "visible_bounds_height": 8, "visible_bounds_offset": [0, 1, 0]}, "bones": bones}]}


def script(size="1.0") -> list:
    """Was das Gerät in jedem Bild rechnet. Blöcke der Welt, vom Räuber aus; am Ende Bildpunkte des Modells: x wie in der Welt, z andersherum. `size`: so groß ist er gegenüber seinem Modell
    (ein Ausdruck) – die Kette wüchse sonst mit."""
    p, unit = "q.property('kingdomsatwar:chain_%s')", "16.0" if size == "1.0" else "v.gross"
    out = [*([f"v.gross = 16.0 / ({size});"] if size != "1.0" else []), "t.k = v.chained > 0.0 ? math.min(1.0, q.delta_time * 14.0) : 1.0;", "v.chained = 1.0;"]
    for i, k in enumerate("xyz"):
        # die Hand in der Welt: der Rest, der ihm am nächsten liegt
        out += [f"t.d = {p % k} - q.position({i});", f"t.d = t.d - {TURN}.0 * math.round(t.d / {TURN}.0) + q.position({i});", f"v.hand_{k} = v.hand_{k} + (t.d - v.hand_{k}) * t.k;"]
    out += ["v.csx = -math.sin(q.body_y_rotation) * %s;" % round(AHEAD * 16, 3), "v.csz = -math.cos(q.body_y_rotation) * %s;" % round(AHEAD * 16, 3),
            f"v.cdx = (v.hand_x - q.position(0)) * {unit} - v.csx;", f"v.cdy = (v.hand_y - q.position(1)) * {unit} - {round(NECK * 16, 3)};", f"v.cdz = -(v.hand_z - q.position(2)) * {unit} - v.csz;",
            "v.cflat = math.sqrt(v.cdx * v.cdx + v.cdz * v.cdz) + 0.01;", "v.cturn = math.atan2(-v.cdx, -v.cdz);",
            # lose hängt sie durch, umso mehr, je weiter die Hand ist; straff ist sie fast gerade
            "v.csag = v.cflat > 88.0 ? 0.32 : math.clamp(v.cflat * 0.12, 0.96, 8.0);",
            f"v.clink = math.max({round(LINK * 16, 3)} / math.sqrt(v.cflat * v.cflat + v.cdy * v.cdy), {round(1 / LINKS, 5)});"]
    return out


def animation() -> dict:
    """Jedes Glied an seinen Ort gesetzt, gedreht und gestreckt; wo die Kette zu Ende ist, bleibt vom Glied nichts übrig."""
    moves = {"chain_world": {"rotation": [0, "-q.body_y_rotation", 0]}}
    for i in range(LINKS):
        # von s bis e (0 am Hals, 1 an der Hand); durchhängen wie in Java: 4 · sag · t · (1 − t), auf diesem Stück also mit der Neigung `lean` je Länge der Kette
        s, e = (f"math.min(1.0, v.clink * {n}.0)" if n else "0.0" for n in (i, i + 1))
        lean = f"(v.cdy - v.csag * 4.0 * (1.0 - {s} - {e}))"
        moves[f"chain_{i}"] = {"position": [f"v.csx + v.cdx * {s}", f"{round(NECK * 16, 3)} + (v.cdy - v.csag * 4.0 * (1.0 - {s})) * {s}", f"v.csz + v.cdz * {s}"],
                               "rotation": [f"-math.atan2({lean}, v.cflat)", "v.cturn", 0],
                               "scale": [f"{s} < 1.0 ? 1.0 : 0.0", f"{s} < 1.0 ? 1.0 : 0.0", f"({e} - {s}) * math.sqrt(math.pow({lean}, 2.0) + v.cflat * v.cflat) / 16.0"]}
    return {"format_version": "1.8.0", "animations": {"animation.kaw.captive_chain": {"loop": True, "bones": moves}}}


def run(ctx, names, size="1.0") -> None:
    from .war import save
    texture = save(ctx, "textures/kaw/entity/captive_chain", picture())
    ctx.rewrite("rp", "models/entity/captive_chain.geo.json", geometry())
    ctx.rewrite("rp", "animations/krieg_kette.animation.json", animation())
    ctx.rewrite("rp", "render_controllers/krieg_kette.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {
        "controller.render.kaw.captive_chain": {"geometry": "Geometry.chain", "materials": [{"*": "Material.default"}], "textures": ["Texture.chain"]}}})
    for name in names:
        path = f"entities/{name}.json"
        data = json.loads((ctx.bp / path).read_text(encoding="utf-8"))
        properties = data["minecraft:entity"]["description"].setdefault("properties", {})
        properties["kingdomsatwar:chain"] = {"type": "int", "range": [0, 1], "default": 0, "client_sync": True}
        for k in "xyz":
            properties[f"kingdomsatwar:chain_{k}"] = {"type": "float", "range": [0.0, float(TURN)], "default": 0.0, "client_sync": True}
        ctx.rewrite("bp", path, data)
        path = f"entity/{name}.entity.json"
        client = json.loads((ctx.rp / path).read_text(encoding="utf-8"))
        d = client["minecraft:client_entity"]["description"]
        d["geometry"]["chain"], d["textures"]["chain"] = "geometry.kaw.captive_chain", texture
        d["animations"]["chain"] = "animation.kaw.captive_chain"
        scripts = d["scripts"]
        scripts["initialize"] = [*(line for line in scripts.get("initialize", []) if "chain" not in line and "hand_" not in line),
                                 "v.chain = 0; v.csx = 0; v.csz = 0; v.cdx = 0; v.cdy = 0; v.cdz = 0; v.cflat = 1; v.cturn = 0; v.csag = 0; v.clink = 1;", "v.chained = 0;", *(f"v.hand_{k} = 0;" for k in "xyz")]
        # (nur wer an der Kette geht, rechnet sie auch)
        scripts["pre_animation"] = [*(line for line in scripts.get("pre_animation", []) if "chain" not in line), "v.chain = q.property('kingdomsatwar:chain');", f"v.chain > 0 ? {{ {' '.join(script(size))} }};",
                                    "v.chain < 1 ? { v.chained = 0.0; };"]
        scripts["animate"] = [*(a for a in scripts["animate"] if not (isinstance(a, dict) and "chain" in a)), {"chain": ON}]
        d["render_controllers"] = [*(c for c in d["render_controllers"] if not (isinstance(c, dict) and "controller.render.kaw.captive_chain" in c)), {"controller.render.kaw.captive_chain": ON}]
        ctx.rewrite("rp", path, client)
