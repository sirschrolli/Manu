"""Die Angelschnur: Schwimmer mit durchhängender Schnur, die an der Spitze der Rute endet – in der Ich-Sicht und von außen.

Der Schwimmer (kingdomsatwar:bobber) zeichnet die Schnur als Kette aus dünnen Gliedern. Wo sie endet, rechnet das Gerät in jedem Bild neu:
  Ich-Sicht   Die Hand malt das Spiel in ein eigenes Bild (Sichtfeld fest 70°, HAND), die Rutenspitze steht darin immer an derselben Stelle. Diese Stelle,
              umgerechnet in das Sichtfeld der Welt (Eigenschaft fov), liegt auf einem Strahl aus dem Auge: Kamera + DEEP * (Blick + rechts + oben).
              Die Kamera kommt aus query.distance_from_camera / rotation_to_camera / camera_rotation, also ohne Verzug auch beim Umsehen und Gehen.
  von außen   (F5 und alle anderen) Auge und Spitze schickt der Server (scripts/fishing/line.js), aus Körperdrehung und Haltung.
Wer der Angler ist, sagt ihm der Server mit „mine“ (nur bei diesem Spieler gesetzt). Wohin die Spitze in beiden Sichten kommt, wird aus den fertigen
Haltungen der Ruten gerechnet (animations/kaw_hold), nicht abgeschrieben. tools/schnur_schau.py zeichnet alles mit genau diesen Formeln nach.

Dazu: die gewöhnliche Angel in 3D wie in der Java-Mod, und bei ausgeworfener Rute verschwindet der Haken, der sonst an ihr hängt."""
import json
import math

import numpy as np

from . import attach
from .common import MOD
from .equipment import SPOTS, Equipment, display
from .itemrender import move

STEP = 73
RODS = ("iron", "gold", "shadow", "glut", "kraken", "star", "dragon")
#: das Ende des obersten Rings im Modell der Rute (Datei-Maß, wie alle Ruten es haben): Hier beginnt auch die Schnur, die ohne Auswurf herabhängt
TIP = np.array([8 - 15.2, 14.45, 0, 1.0])
HAND = 70.0                       # Sichtfeld, mit dem das Spiel die Hand zeichnet (in beiden Fassungen, unabhängig von den Einstellungen)
THREAD = 0.0024                   # Dicke der Schnur je Block Entfernung: gut zwei Bildpunkte auf einem Bildschirm mit 1080 Zeilen
PARTS = 12
EYE_HEIGHT = 1.62
TURN = 128                        # Orte schickt der Server als Rest hiervon: Das bleibt auch weit draußen genau und passt immer zum Bild des Geräts
OWN = "q.cooldown_time_remaining('kaw_cast') > 0.0"         # ausgeworfen? (nur beim Angler selbst; scripts/fishing/line.js setzt diese Wartezeit)


# ------------------------------------------------------------------------------------------------ wo die Spitze ist
def tips(ctx) -> dict:
    """Die Spitze der Rute: in der Ich-Sicht als (rechts, oben) je Block voraus und Tiefe; von außen als (rechts, oben über den Füßen, voraus) in Blöcken."""
    holds = json.loads((ctx.rp / "animations/kaw_hold.animation.json").read_text(encoding="utf-8"))["animations"]
    look = json.loads((ctx.rp / f"attachables/{RODS[0]}_fishing_rod.json").read_text(encoding="utf-8"))["minecraft:attachable"]["description"]["animations"]

    def lay(spot):
        bone = holds[look[spot]]["bones"]["item"]
        return attach.bone(attach.HOLD, bone.get("position", (0, 0, 0)), bone.get("rotation", (0, 0, 0)), bone.get("scale", (1, 1, 1)))
    out = {}
    for side, first, third in (("right", "first", "third"), ("left", "first_off", "third_off")):
        x, y, z = (np.linalg.inv(attach.eye(np.eye(4))) @ attach.first_bone(side) @ lay(first) @ TIP)[:3]
        out[side] = {"first": (x / -z, y / -z, -z)}
        for pose, lean in (("stand", 0.0), ("sneak", 28.0)):
            s = 1 if side == "right" else -1
            arm = attach.bone(attach.ARM[side], rotation=(-18 - (5.7 if lean else 0), 0, 2.865 * s))        # hält etwas, atmet (animation.player.holding, .bob, .sneaking)
            root = attach.bone((0, 0, 0), (0, 1.25, 9), (lean, 0, 0)) if lean else np.eye(4)
            hand = attach.bone(attach.ITEM[side]) @ move(*(attach.ITEM[side] - attach.HOLD))
            px = (root @ arm @ hand @ lay(third) @ TIP)[:3] * 0.9375 / 16                                   # so groß zeichnet das Spiel seine Spieler
            out[side][pose] = (-px[0], px[1], -px[2])
    return out


# ------------------------------------------------------------------------------------------------ der Schwimmer
def num(v, digits=5) -> str:
    text = f"{v:.{digits}f}".rstrip("0").rstrip(".")
    return "0" if text in ("-0", "") else text


def script(spot: dict) -> list:
    """Was das Gerät in jedem Bild rechnet, bevor es den Schwimmer zeichnet. Blöcke, vom Schwimmer aus; am Ende (v.sx …) Bildpunkte des Modells.
    Achsen des Modells: x wie in der Welt, z andersherum (der Schwimmer schaut immer nach Süden)."""
    p = "q.property('kingdomsatwar:%s')"
    a, b, deep = spot["right"]["first"]
    follow = lambda name, to, speed: f"v.{name} = v.{name} + ({to} - v.{name}) * math.min(1.0, v.dt * {speed});"
    out = ["v.dt = math.min(q.delta_time, 0.1);", "v.clock = v.clock + v.dt;", f"v.state = {p % 'state'};", f"v.mine = {p % 'mine'};",
           # Der Server setzt den Schwimmer nur zwanzigmal je Sekunde weiter: zweimal geglättet gleitet er
           "t.leap = math.abs(q.position(0) - v.hx) + math.abs(q.position(1) - v.hy) + math.abs(q.position(2) - v.hz);",
           "t.q = t.leap > 14.0 ? 1.0 : math.min(1.0, v.dt * 22.0);"]
    for i, k in enumerate("xyz"):
        out += [f"v.h{k} = v.h{k} + (q.position({i}) - v.h{k}) * t.q;", f"v.g{k} = t.q >= 1.0 ? v.h{k} : v.g{k} + (v.h{k} - v.g{k}) * t.q;", f"v.o{k} = v.g{k} - q.position({i});"]
    # das Auge des Anglers, wie der Server es kennt. Sagt das Spiel nicht, wo der Schwimmer steht, gilt die Richtung, die der Server von diesem aus misst
    out += ["t.n = v.fresh;", "v.fresh = 0.0;", "t.lost = math.abs(q.position(0)) + math.abs(q.position(1)) + math.abs(q.position(2)) < 0.001;",
            f"t.p = {p % 'line_pitch'};", f"t.y = {p % 'line_yaw'};", f"t.far = {p % 'line_len'};",
            f"t.ax = -t.far * math.sin(t.y) * math.cos(t.p) - {p % 'tip_x'};", f"t.ay = 0.22 - t.far * math.sin(t.p) - {p % 'tip_y'};", f"t.az = t.far * math.cos(t.y) * math.cos(t.p) - {p % 'tip_z'};"]
    for i, k in enumerate("xyz"):
        out += [f"v.w{k} = t.n > 0.0 ? q.position({i}) : v.w{k};", f"t.d{k} = {p % ('eye_' + k)} - v.w{k};", f"t.d{k} = t.d{k} - {TURN}.0 * math.round(t.d{k} / {TURN}.0);",
                f"v.w{k} = v.w{k} + t.d{k} * (t.n > 0.0 ? 1.0 : math.min(1.0, v.dt * 14.0));", f"v.e{k} = t.lost ? (v.e{k} + (t.a{k} - v.e{k}) * math.min(1.0, v.dt * 14.0)) : (v.w{k} - q.position({i}));"]
    for k in "xyz":
        out.append(f"v.t{k} = t.n > 0.0 ? {p % ('tip_' + k)} : v.t{k} + ({p % ('tip_' + k)} - v.t{k}) * math.min(1.0, v.dt * 12.0);")
    # die Kamera, vom Schwimmer aus. Wie das Spiel „zur Kamera“ zählt (Vorzeichen, halbe Drehung), zeigt beim Angler der Vergleich mit seinem Auge
    out += ["t.y = q.rotation_to_camera(1);", "t.p = q.rotation_to_camera(0);", "t.far = q.distance_from_camera;",
            "t.a = math.atan2(-v.ex, v.ez);", "t.b = -math.atan2(v.ey, math.sqrt(v.ex * v.ex + v.ez * v.ez));", "t.k = v.mine != 0.0 ? math.min(1.0, v.dt * 4.0) : 0.0;"]
    turns = ("t.y", "t.y + 180.0", "-t.y", "180.0 - t.y")
    out += [f"v.u{i} = v.u{i} + (math.abs(math.min_angle({turn} - t.a)) - v.u{i}) * t.k;" for i, turn in enumerate(turns, 1)]
    out += ["v.u5 = v.u5 + (math.abs(t.p - t.b) - v.u5) * t.k;", "v.u6 = v.u6 + (math.abs(-t.p - t.b) - v.u6) * t.k;",
            f"t.y = v.u1 <= math.min(v.u2, math.min(v.u3, v.u4)) ? (t.y) : (v.u2 <= math.min(v.u3, v.u4) ? ({turns[1]}) : (v.u3 <= v.u4 ? ({turns[2]}) : ({turns[3]})));",
            "t.p = v.u5 <= v.u6 ? (t.p) : (-t.p);",
            "t.cx = v.bx - t.far * math.sin(t.y) * math.cos(t.p);", "t.cy = v.by - t.far * math.sin(t.p);", "t.cz = v.bz + t.far * math.cos(t.y) * math.cos(t.p);",
            # ihr Blick, und was rechts und oben ist
            "t.sy = math.sin(q.camera_rotation(1));", "t.oy = math.cos(q.camera_rotation(1));", "t.sp = math.sin(q.camera_rotation(0));", "t.op = math.cos(q.camera_rotation(0));",
            "t.lx = -t.sy * t.op;", "t.ly = -t.sp;", "t.lz = t.oy * t.op;",
            # Ist sie im Auge des Anglers? (v.out: von außen.) Wer geht, dessen Auge kennt der Server etwas zu spät
            "t.vx = v.ex - t.cx;", "t.vy = v.ey - t.cy;", "t.vz = v.ez - t.cz;", "t.gap = math.sqrt(t.vx * t.vx + t.vy * t.vy + t.vz * t.vz);",
            "t.ahead = t.vx * t.lx + t.vy * t.ly + t.vz * t.lz;",
            "t.good = t.far > 0.05 && t.gap < 6.0;",          # sagt es, wo die Kamera ist? Sonst gilt: im Auge
            "v.out = v.mine != 0.0 ? (t.good && t.ahead > (v.out > 0.0 ? 0.9 : 1.4)) : (t.gap > 0.35);",
            "t.cx = t.good || v.mine == 0.0 ? (t.cx) : v.ex;", "t.cy = t.good || v.mine == 0.0 ? (t.cy) : v.ey;", "t.cz = t.good || v.mine == 0.0 ? (t.cz) : v.ez;"]
    # Steht er still (sein Auge und die Kamera), zeigt der Vergleich mit dem Server jeden festen Rest (misst das Spiel etwa bis zur Mitte des Schwimmers) – der
    # wird nach und nach abgezogen
    out += ["t.far = math.abs(t.cx - v.px) + math.abs(t.cy - v.py) + math.abs(t.cz - v.pz);", *(f"v.p{k} = v.p{k} + (t.c{k} - v.p{k}) * math.min(1.0, v.dt * 10.0);" for k in "xyz"),
            "v.still = (math.abs(t.dx) + math.abs(t.dy) + math.abs(t.dz) + t.far) < 0.04 ? math.min(1.0, v.still + v.dt) : 0.0;",
            "t.k = v.mine != 0.0 && v.out == 0.0 && t.gap < 0.9 && v.still > 0.4 && v.state > 0.0 ? math.min(1.0, v.dt * 2.5) : 0.0;"]
    out += [f"v.b{k} = math.clamp(v.b{k} + t.v{k} * t.k, -0.6, 0.6);" for k in "xyz"]
    # die Spitze: an ihrer Stelle im Bild, oder am Körper
    k = f"math.sin(0.5 * {p % 'fov'}) / math.cos(0.5 * {p % 'fov'}) * {num(deep / math.tan(math.radians(HAND / 2)))}"
    out += [f"t.m = {k};", f"t.r = t.m * {num(a)} * (v.mine < 0.0 ? -1.0 : 1.0);", f"t.u = t.m * {num(b)};",
            f"t.x = v.out > 0.0 ? ((v.mine != 0.0 ? t.cx + t.lx * t.ahead : v.ex) + v.tx) : (t.cx + t.lx * {num(deep)} - t.oy * t.r - t.sy * t.sp * t.u);",
            f"t.y = v.out > 0.0 ? ((v.mine != 0.0 ? t.cy + t.ly * t.ahead : v.ey) + v.ty) : (t.cy + t.ly * {num(deep)} + t.op * t.u);",
            f"t.z = v.out > 0.0 ? ((v.mine != 0.0 ? t.cz + t.lz * t.ahead : v.ez) + v.tz) : (t.cz + t.lz * {num(deep)} - t.sy * t.r + t.oy * t.sp * t.u);",
            # der Schwimmer: dümpelt, taucht beim Biss, zuckt im Kampf
            follow("dip", "(v.state == 2.0 ? 1.0 : (v.state == 3.0 ? 0.55 : 0.0))", "10.0"),
            "v.bob = (v.state == 0.0 || v.state == 4.0) ? 0.0 : math.sin(v.clock * 130.0) * 0.35 - v.dip * (4.0 + math.sin(v.clock * 1100.0) * 1.6);",
            # die Schnur: von der Öse zur Spitze, dazwischen hängt sie durch wie die von Minecraft (y = (t² + t) / 2); im Kampf ist sie straff und zittert
            "v.sx = v.ox * 16.0;", "v.sy = v.oy * 16.0 + v.bob + 3.6;", "v.sz = -v.oz * 16.0;",
            "v.dx = t.x * 16.0 - v.sx;", "v.dy = t.y * 16.0 - v.sy;", "v.dz = -t.z * 16.0 - v.sz;",
            "v.flat = math.sqrt(v.dx * v.dx + v.dz * v.dz) + 0.01;", "v.turn = math.atan2(-v.dx, -v.dz);",
            follow("slack", "(v.state == 3.0 ? 0.0 : (v.state == 2.0 ? 0.35 : (v.state == 1.0 ? 1.0 : 0.6)))", "6.0"),
            "v.sag = (v.dy > 0.0 ? math.clamp(v.flat * 0.1, v.dy, v.dy * 1.9) : (v.flat * 0.1 - v.dy * 0.5)) * v.slack * (1.0 + 0.05 * math.sin(v.clock * 70.0)) + (v.state == 3.0 ? math.sin(v.clock * 2600.0) * 5.0 : 0.0);",
            "v.cx = t.cx * 16.0;", "v.cy = t.cy * 16.0;", "v.cz = -t.cz * 16.0;"]
    return out


def chain() -> tuple:
    """Knochen und Bewegung der Glieder: jedes ein Balken von einem Block nach vorn, an seinen Ort gesetzt, gedreht, gestreckt. Zur Rute hin dichter."""
    at = [1 - (1 - i / PARTS) ** 1.6 for i in range(PARTS + 1)]
    bones, moves = [], {}
    for i, (s, e) in enumerate(zip(at, at[1:])):
        mid, d = (s + e) / 2, e - s
        hang = lambda t: (t - t * t) / 2
        rise = f"(v.dy * {num(d)} - v.sag * {num(hang(e) - hang(s))})"
        away = [f"math.pow(v.s{k} + v.d{k} * {num(mid)}{f' - v.sag * {num(hang(mid))}' if k == 'y' else ''} - v.c{k}, 2.0)" for k in "xyz"]
        thick = f"math.clamp({num(THREAD)} * math.sqrt({' + '.join(away)}), 0.02, 1.2)"
        name = f"line_{i}"
        bones.append({"name": name, "parent": "world", "pivot": [0, 0, 0], "cubes": [{"origin": [-0.5, -0.5, -16.2], "size": [1, 1, 16.2], "uv": {
            side: {"uv": [1, 9], "uv_size": [2, 1]} for side in ("north", "south", "east", "west", "up", "down")}}]})
        moves[name] = {"position": [f"v.sx + v.dx * {num(s)}", f"v.sy + v.dy * {num(s)} - v.sag * {num(hang(s))}", f"v.sz + v.dz * {num(s)}"],
                       "rotation": [f"-math.atan2({rise}, v.flat * {num(d)})", "v.turn", 0],
                       "scale": [thick, thick, f"math.sqrt(math.pow({rise}, 2.0) + math.pow(v.flat * {num(d)}, 2.0)) / 16.0"]}
    return bones, moves


def buoy() -> list:
    """Der Schwimmer selbst: eine kleine Kugel aus drei Quadern, oben Rot, unten Weiß, mit Antenne und Haken."""
    def box(origin, size, uv, up, down):
        return {"origin": origin, "size": size, "uv": {**{side: {"uv": uv[:2], "uv_size": uv[2:]} for side in ("north", "south", "east", "west")},
                                                       "up": {"uv": up, "uv_size": [1, 1]}, "down": {"uv": down, "uv_size": [1, 1]}}}
    return [box([-1.5, -1.6, -1.5], [3, 3.6, 3], [0, 0, 6, 8], [0, 0], [0, 7]), box([-2, -1, -1], [4, 2.4, 2], [0, 1, 8, 6], [0, 1], [0, 6]),
            box([-1, -1, -2], [2, 2.4, 4], [0, 1, 4, 6], [0, 1], [0, 6]), box([-0.4, 2, -0.4], [0.8, 1.8, 0.8], [8, 0, 2, 6], [8, 0], [8, 5]),
            box([-0.3, -2.8, -0.3], [0.6, 1.2, 0.6], [8, 12, 2, 3], [8, 12], [8, 14])]


def bobber(ctx, spot: dict) -> None:
    links, moves = chain()
    bones = [{"name": "world", "pivot": [0, 0, 0]}, {"name": "float", "parent": "world", "pivot": [0, 0, 0], "cubes": buoy()}, *links]
    ctx.write("rp", "models/entity/bobber.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{"description": {
        "identifier": "geometry.kaw.bobber", "texture_width": 16, "texture_height": 16, "visible_bounds_width": 96, "visible_bounds_height": 64, "visible_bounds_offset": [0, 0, 0]},
        "bones": bones}]})
    ctx.write("rp", "animations/handwerk.animation.json", {"format_version": "1.8.0", "animations": {
        "animation.kaw.bobber.float": {"loop": True, "bones": {"world": {"rotation": [0, "-q.body_y_rotation", 0]}, "float": {"position": ["v.ox * 16.0", "v.oy * 16.0 + v.bob", "-v.oz * 16.0"]}}},
        "animation.kaw.bobber.line": {"loop": True, "bones": moves}}})
    start = {"clock": 0, "fresh": 1, "still": 0, "out": 0, "dip": 0, "slack": 0.6, "bob": 0} | {f"{a}{k}": 0 for a in "wtbpe" for k in "xyz"} | {f"h{k}": -99999 for k in "xyz"} | {
        f"g{k}": -99999 for k in "xyz"} | {f"u{i}": 0 if i in (1, 5) else 15 for i in range(1, 7)}
    ctx.write("rp", "entity/bobber.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": f"{MOD}:bobber", "min_engine_version": "1.26.0", "materials": {"default": "entity_alphatest"}, "textures": {"default": "textures/kaw/entity/bobber"},
        "geometry": {"default": "geometry.kaw.bobber"}, "animations": {"line": "animation.kaw.bobber.line", "float": "animation.kaw.bobber.float"},
        "scripts": {"initialize": [f"v.{k} = {v}.0;" if isinstance(v, int) else f"v.{k} = {v};" for k, v in start.items()], "pre_animation": script(spot), "animate": ["float", "line"]},
        "render_controllers": ["controller.render.kaw.bobber"]}}})


# ------------------------------------------------------------------------------------------------ die Ruten
def plain_rod(ctx) -> dict:
    """Die gewöhnliche Angel in der Hand in 3D: Die Java-Mod gibt ihr dasselbe Modell wie ihren eigenen (assets/minecraft/items/fishing_rod.json)."""
    kit = Equipment(ctx)
    model = kit.models.model(f"{MOD}:item/fishing_rod_in_hand")
    path, plain, geometry, glows = kit.dress("fishing_rod", model)
    d = json.loads((ctx.rp / f"attachables/{RODS[0]}_fishing_rod.json").read_text(encoding="utf-8"))["minecraft:attachable"]["description"]
    mine = json.loads(json.dumps(model["display"]))
    other = kit.models.model(f"{MOD}:item/{RODS[0]}_fishing_rod_in_hand")["display"]
    assert all(display({"display": mine}, s.startswith("first"), side) == display({"display": other}, s.startswith("first"), side) for s, (_, side) in SPOTS.items()), "andere Haltung"
    d = d | {"identifier": "minecraft:fishing_rod", "materials": {"default": "entity_emissive_alpha" if glows else "entity_alphatest", "enchanted": "entity_alphatest_glint"},
             "textures": {"default": path, "enchanted": "textures/misc/enchanted_item_glint"} | ({"plain": plain} if plain != path else {}), "geometry": {"default": geometry},
             "render_controllers": ["controller.render.kaw.item" if plain != path else "controller.render.item_default"]}
    return {"format_version": "1.26.50", "minecraft:attachable": {"description": d}}


def item(shape: dict) -> dict:
    """Der Knochen mit dem Gegenstand selbst (darüber kann einer liegen, der nur das Ausholen trägt)."""
    return next(b for b in shape["minecraft:geometry"][0]["bones"] if b["name"] == "item")


def cast_rods(ctx, plain: dict) -> int:
    """Ausgeworfen hängt an der Rute kein Haken mehr – der schwimmt ja draußen."""
    hidden = 0
    for name in ("fishing_rod", *(f"{r}_fishing_rod" for r in RODS)):
        file = ctx.rp / f"models/entity/item/{name}.geo.json"
        shape = json.loads(file.read_text(encoding="utf-8"))
        bone = item(shape)
        middle = lambda c: [o + s / 2 for o, s in zip(c["origin"], c["size"])]
        rest = [c for c in bone["cubes"] if not (middle(c)[0] < -6.3 and middle(c)[1] < 13.7)]
        gone = len(bone["cubes"]) - len(rest)
        assert 5 <= gone <= 8, f"{name}: {gone} Quader hängen an der Rute"
        hidden += gone
        geometry = shape["minecraft:geometry"][0]["description"]["identifier"]
        cast = json.loads(json.dumps(shape))
        cast["minecraft:geometry"][0]["description"]["identifier"] = geometry + "_cast"
        item(cast)["cubes"] = rest
        ctx.write("rp", f"models/entity/item/{name}_cast.geo.json", cast)
        look = plain if name == "fishing_rod" else json.loads((ctx.rp / f"attachables/{name}.json").read_text(encoding="utf-8"))
        d = look["minecraft:attachable"]["description"]
        d["geometry"]["cast"] = geometry + "_cast"
        d["render_controllers"] = ["controller.render.kaw.rod_glow" if "plain" in d["textures"] else "controller.render.kaw.rod"]
        ctx.write("rp", f"attachables/{name}.json", look)
    shape, skin = f"{OWN} ? Geometry.cast : Geometry.default", [{"*": "variable.is_enchanted ? Material.enchanted : Material.default"}]
    ctx.write("rp", "render_controllers/kaw_rods.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {
        "controller.render.kaw.rod": {"geometry": shape, "materials": skin, "textures": ["Texture.default", "Texture.enchanted"]},
        "controller.render.kaw.rod_glow": {"geometry": shape, "materials": skin, "textures": ["variable.is_enchanted ? Texture.plain : Texture.default", "Texture.enchanted"]}}})
    return hidden


def run(ctx) -> None:
    spot = tips(ctx)
    hidden = cast_rods(ctx, plain_rod(ctx))
    bobber(ctx, spot)
    r = lambda values: [round(float(v), 4) for v in values]
    ctx.write("bp", "scripts/data/rods.js", "// Wo die Spitze einer Rute ist – erzeugt von tools/kaw/line.py aus den Haltungen, nicht von Hand ändern.\n"
              "// FIRST: Ich-Sicht (rechts und oben je Block voraus bei einem Sichtfeld von HAND Grad, Tiefe); STAND, SNEAK: von außen (rechts, oben über den Füßen, voraus), rechte Hand.\n"
              f"export const HAND = {HAND:g}, TURN = {TURN}, FIRST = {r(spot['right']['first'])}, STAND = {r(spot['right']['stand'])}, SNEAK = {r(spot['right']['sneak'])};\n")
    ctx.report(f"Schnur aus {PARTS} Gliedern, {hidden} Quader hängen nur ohne Auswurf; Spitze {r(spot['right']['first'])}, von außen {r(spot['right']['stand'])}")
