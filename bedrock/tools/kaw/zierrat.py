"""Was die Java-Mod mit eigenen Zeichnern über Blöcke malt und beim Umwandeln der Blockmodelle darum fehlte.

  Rabenbanner        über dem Pfahl (RavenBannerRenderer): Querholz, Knauf und das Tuch, das im Wind weht; zerrissen, wenn Kuno fiel. Zu groß für einen Block
                     (30 Bildpunkte), darum das Wesen `raven_flag`; boss/hueter/shrines.js stellt es auf, solange der Block geladen ist
  Kronensplitter     der schwebende Kristall über jeder Druse am Schlund der Welten (SealShardRenderer): zwölf gemalte Bilder, boss/welten/lairs.js setzt sie
  Windsiegel         über dem Arenasiegel (ArenaSealRenderer): je Käfig eine kupferne Scheibe, boss/hueter/arena.js setzt sie
  Trophäen           der Besiegte im Kleinen auf seinem Sockel: die acht Endgegner der Dungeons (DungeonTrophyRenderer), der Kopf des Weltenfressers
                     (WorldEaterTrophyRenderer), fest im Blockmodell

Was das Script zweimal in der Sekunde neu setzt, rechnet mit der Weltzeit `variable.t` (Sekunden, sechs Minuten lang): Ganze Grad je Sekunde gehen darin auf."""
import json

import numpy as np
from PIL import Image

from .common import MOD
from .entity_looks import euler
from .golems import put
from .heads import STILL, about, join, spin
from .hueter import faces
from .rig import rnd, vec
from .welten import ENGINE, puppet

STEP = 51
NOW = "(variable.t + variable.particle_age)"


def change(ctx, pack, path, fn):
    file = (ctx.bp if pack == "bp" else ctx.rp) / path
    if not file.is_file():
        return ctx.warn(f"Zierrat: {path} fehlt")
    value = json.loads(file.read_text(encoding="utf-8"))
    fn(value)
    ctx.write(pack, path, value)


def once(identifier, texture, material="particles_alpha", life=0.62) -> tuple:
    """Ein einzelnes Bild, das gut eine halbe Sekunde steht (das nächste löst es ohne Lücke ab)."""
    parts = {"minecraft:emitter_rate_instant": {"num_particles": 1}, "minecraft:emitter_lifetime_once": {"active_time": 0.05}, "minecraft:emitter_shape_point": {},
             "minecraft:particle_lifetime_expression": {"max_lifetime": life}}
    return parts, {"format_version": "1.10.0", "particle_effect": {
        "description": {"identifier": f"{MOD}:{identifier}", "basic_render_parameters": {"material": material, "texture": texture}}, "components": parts}}


# ---------------------------------------------------------------------------------------------------------------- Rabenbanner
ROWS, WIDE, HIGH, TOP, FRONT = 12, 24, 3, 44, -2.7        # Streifen des Tuchs, ihre Größe, Oberkante und Abstand vor dem Pfahl (Bildpunkte)
LEAN, SWAY = 3, 1.4                                       # so weit hängt es nach vorn und so weit schwingt jeder Streifen (Grad): Es weht nie durch den Pfahl


def bar(x0, y0, z0, x1, y1, z1, u, v, w, h) -> dict:
    side = {"uv": [u, v], "uv_size": [w, h]}
    return {"origin": vec(x0, y0, z0), "size": vec(x1 - x0, y1 - y0, z1 - z0), "uv": {name: side for name in ("north", "south", "east", "west", "up", "down")}}


def banner(ctx, name="raven_flag"):
    skin = ctx.copy_texture("entity/raven_banner/raven_banner", f"entity/{name}")
    bones = [{"name": "pfahl", "pivot": [0, 0, 0], "cubes": [
        bar(-1, 28, -1, 1, 47, 1, 96, 0, 4, 38), bar(-1.25, 31, -1.25, 1.25, 33, 1.25, 112, 18, 5, 4), bar(-1.6, 47, -1.6, 1.6, 49.4, 1.6, 113, 1, 6, 5), bar(-0.8, 49.4, -0.8, 0.8, 50.6, 0.8, 114, 2, 3, 2),
        bar(-13, 44, -3.4, 13, 45.6, -1.8, 97, 4, 14, 2), bar(-1.6, 43.6, -3.7, 1.6, 46, 1.2, 113, 17, 10, 5), bar(-14.2, 43.7, -3.7, -13, 45.9, -1.5, 113, 1, 4, 4), bar(13, 43.7, -3.7, 14.2, 45.9, -1.5, 113, 1, 4, 4)]}]
    waves = {}
    for j in range(ROWS):
        y, tuch = TOP - HIGH * j, f"tuch{j}"
        bones.append({"name": tuch, "pivot": vec(0, y, FRONT), **({"parent": f"tuch{j - 1}"} if j else {})})
        for kind, u in (("stoff", 0), ("fetzen", 48)):     # (von vorn gesehen steht der Rabe andersherum als im Bild, wie in Java)
            bones.append({"name": f"{kind}{j}", "parent": tuch, "pivot": vec(0, y, FRONT), "cubes": [{"origin": vec(-WIDE / 2, y - HIGH, FRONT - 0.05), "size": [WIDE, HIGH, 0.1], "uv": {
                "north": {"uv": [u + 48, j * 6], "uv_size": [-48, 6]}, "south": {"uv": [u, j * 6], "uv_size": [48, 6]}}}]})
        waves[tuch] = {"rotation": [f"{-LEAN if j == 0 else 0} - {rnd(SWAY * min(1, (j + 1) / 4), 2)} * math.sin(query.life_time * 97 - {rnd(16.2 * j, 1)})", 0,
                                    "0.5 * math.sin(query.life_time * 42 + 40)" if j == 0 else 0]}
    ctx.write("rp", f"models/entity/{name}.geo.json", {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": f"geometry.kaw.{name}", "texture_width": 128, "texture_height": 128, "visible_bounds_width": 4, "visible_bounds_height": 5, "visible_bounds_offset": [0, 1.7, 0]}, "bones": bones}]})
    ctx.write("rp", f"animations/{name}.animation.json", {"format_version": "1.8.0", "animations": {f"animation.kaw.{name}.wave": {"loop": True, "bones": waves}}})
    ctx.write("rp", f"render_controllers/{name}.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {f"controller.render.kaw.{name}": {
        "geometry": "Geometry.default", "materials": [{"*": "Material.default"}], "textures": ["Texture.default"],
        "part_visibility": [{"*": True}, {"stoff*": "query.property('kingdomsatwar:stage') == 0"}, {"fetzen*": "query.property('kingdomsatwar:stage') == 1"}]}}})
    ctx.write("rp", f"entity/{name}.entity.json", {"format_version": "1.10.0", "minecraft:client_entity": {"description": {
        "identifier": f"{MOD}:{name}", "min_engine_version": ENGINE, "materials": {"default": "entity_alphatest"}, "textures": {"default": skin}, "geometry": {"default": f"geometry.kaw.{name}"},
        "animations": {"wave": f"animation.kaw.{name}.wave"}, "scripts": {"animate": ["wave"]}, "render_controllers": [f"controller.render.kaw.{name}"]}}})
    body = puppet(name, (0.1, 0.1), stages=2)
    body["minecraft:entity"]["components"]["minecraft:damage_sensor"] = {"triggers": [{"cause": "all", "deals_damage": "no"}]}
    ctx.write("bp", f"entities/{name}.json", body)


# ---------------------------------------------------------------------------------------------------------------- Kronensplitter
FRAME, FRAMES, RADIUS, TIP, FOOT = (28, 52), 12, 0.42, 1.15, 0.6      # Bild, Bilder einer Sechsteldrehung; Halbmesser, Spitze oben und unten (Blöcke)


def crystals(ctx):
    """Der sechskantige Kristall, von der Seite gemalt: Nach einer Sechsteldrehung sieht er wieder aus wie am Anfang."""
    skin = np.asarray(Image.open(ctx.source(f"assets/{MOD}/textures/entity/seal_crystal.png")).convert("RGBA"), dtype=np.float32)
    (width, height), fine = FRAME, 3
    unit = (height - 2) * fine / (TIP + FOOT)
    middle, belt = width * fine / 2, fine + TIP * unit
    ys, xs = np.mgrid[0:height * fine, 0:width * fine] + 0.5
    sheet = Image.new("RGBA", (width * FRAMES, height))
    for frame in range(FRAMES):
        image = np.zeros((height * fine, width * fine, 4), dtype=np.float32)
        turn = np.pi / 3 * frame / FRAMES
        ring = [(np.cos(turn + k * np.pi / 3), np.sin(turn + k * np.pi / 3)) for k in range(6)]
        for k in range(6):
            (ax, az), (bx, bz) = ring[k], ring[(k + 1) % 6]
            if az + bz <= 1e-6:                                         # abgewandt
                continue
            light = 0.86 + 0.3 * ((ax + bx) * -0.35 + (az + bz) * 0.5) / 1.7
            px, qx = middle + ax * RADIUS * unit, middle + bx * RADIUS * unit
            for tip, v_tip in ((belt - TIP * unit, 0.0), (belt + FOOT * unit, 1.0)):
                down = (ys - belt) / (tip - belt)                       # 0 am Gürtel, 1 an der Spitze
                inside = (down >= 0) & (down <= 1)
                left, right = px + (middle - px) * down, qx + (middle - qx) * down
                low, high = np.minimum(left, right), np.maximum(left, right)
                inside &= (xs >= low) & (xs <= high)
                across = np.where(np.abs(right - left) > 1e-3, (xs - left) / np.where(np.abs(right - left) > 1e-3, right - left, 1), 0.5)
                u = ((k + 0.5 + (across - 0.5) * (1 - down)) / 6 * skin.shape[1]).clip(0, skin.shape[1] - 1).astype(int)
                v = ((0.62 + (v_tip - 0.62) * down) * skin.shape[0]).clip(0, skin.shape[0] - 1).astype(int)
                color = skin[v, u] * [light, light, light, 1]
                image[inside] = np.clip(color, 0, 255)[inside]
        sheet.paste(Image.fromarray(image.astype(np.uint8), "RGBA").resize((width, height), Image.BOX), (width * frame, 0))
    parts, effect = once("seal_crystal", put(ctx, "textures/kaw/particle/seal_crystal", sheet), material="particles_blend")
    parts["minecraft:particle_motion_parametric"] = {"relative_position": [0, f"0.14 * math.sin({NOW} * 57 + variable.i * 51)", 0]}
    parts["minecraft:particle_appearance_billboard"] = {
        "size": [rnd(width / (height - 2) * (TIP + FOOT) / 2, 3), rnd(height / (height - 2) * (TIP + FOOT) / 2, 3)], "facing_camera_mode": "rotate_y",
        # (28 Grad je Sekunde, also 5,6 Bilder; mit 5,6 ginge die Zeit nicht auf)
        "uv": {"texture_width": width * FRAMES, "texture_height": height, "uv": [f"math.mod(math.floor({NOW} * 5.5 + variable.i * 5), {FRAMES}) * {width}", 0], "uv_size": [width, height]}}
    ctx.write("rp", "particles/seal_crystal.particle.json", effect)


# ---------------------------------------------------------------------------------------------------------------- Windsiegel
def wind_seals(ctx):
    """`a`: Winkel zu seinem Käfig, `i`: Nummer, `lit`: bezwungen, `ready`: Alle sind es, sie kreisen."""
    parts, effect = once("wind_seal", ctx.copy_texture("entity/ventor/sigil", "particle/wind_seal"))
    angle, shade = f"(variable.a + variable.ready * 69 * {NOW})", "variable.lit ? 1 : 0.55"
    size = f"0.36 + variable.ready * 0.03 * math.sin({NOW} * 286 + variable.i * 57)"
    parts["minecraft:particle_motion_parametric"] = {
        "relative_position": [f"math.cos({angle}) * 1.2", f"math.sin({NOW} * 92 + variable.i * 97) * 0.06", f"math.sin({angle}) * 1.2"],
        "rotation": f"{NOW} * (variable.lit ? 46 : 11) + variable.i * 57"}
    parts["minecraft:particle_appearance_billboard"] = {
        "size": [size, size], "facing_camera_mode": "direction_z", "direction": {"mode": "custom_direction", "custom_direction": [f"math.cos({angle})", 0.365, f"math.sin({angle})"]},
        "uv": {"texture_width": 32, "texture_height": 16, "uv": ["variable.lit ? 16 : 0", 0], "uv_size": [16, 16]}}
    parts["minecraft:particle_appearance_tinting"] = {"color": [shade, shade, shade, 1]}
    ctx.write("rp", "particles/wind_seal.particle.json", effect)


# ---------------------------------------------------------------------------------------------------------------- Trophäen
#: Trophäe -> (Wesen, so viel gröber wird sein Bild, Maßstab; None: so hoch wie in Java, Drehpunkt im Modell, sein Platz auf dem Sockel) – Längen in Bildpunkten
FIGURES = {**{f"{name}_trophy": (name, coarse, None, 0, (0, 5, 0)) for name, coarse in {
    "crypt_king": 1, "rune_warden": 1, "troll_father": 1, "ghost_captain": 1, "sand_pharaoh": 2, "spider_queen": 4, "mycelium_mother": 2, "clockmaker": 2}.items()},
    "world_eater_trophy": ("world_eater", 2, 0.25, 24, (0, 0.68 * 16, 0.12 * 16))}
TALL, REACH = 0.66, 14.5                                              # so hoch ragt ein Endgegner auf (Blöcke), so weit reicht er höchstens zur Seite (ein Block fasst 30 Bildpunkte)


def figure(model, scale, foot, at) -> list:
    """Alle Quader eines Wesens für einen einzigen Knochen: Jeder trägt die Drehung seiner Knochen selbst, um die eigene Mitte (so liegt er auch ungedreht noch im Block)."""
    bones, places, out = {b["name"]: b for b in model["bones"]}, {}, []

    def place(name):
        if name not in places:
            b = bones[name]
            own = about(b.get("pivot", (0, 0, 0)), b["rotation"]) if b.get("rotation") else STILL
            places[name] = join(place(b["parent"]), own) if b.get("parent") in bones else own
        return places[name]
    for b in model["bones"]:
        for c in b.get("cubes", ()):
            turn, move = join(place(b["name"]), about(c.get("pivot", (0, 0, 0)), c["rotation"])) if c.get("rotation") else place(b["name"])
            size = np.array(c["size"], float)
            middle = (turn @ (np.array(c["origin"], float) + size / 2) + move - [0, foot, 0]) * scale + at
            out.append({"origin": vec(*(middle - size * scale / 2)), "size": vec(*(size * scale)), **({} if np.abs(turn - np.eye(3)).max() < 1e-4 else {"pivot": vec(*middle), "rotation": vec(*euler(turn))}),
                        **({"inflate": rnd(c["inflate"] * scale, 3)} if c.get("inflate") else {}), "uv": faces(c)})
    return out


def span(cubes) -> np.ndarray:
    """Alle Ecken, wie sie gedreht wirklich stehen."""
    out = []
    for c in cubes:
        corners = np.array(c["origin"], float) + np.array([[k & 1, k >> 1 & 1, k >> 2 & 1] for k in range(8)]) * np.array(c["size"], float)
        out.append((corners - c["pivot"]) @ spin(c["rotation"]).T + c["pivot"] if "rotation" in c else corners)
    return np.concatenate(out)


class Leaf:
    """Ein quadratisches Sammelbild (längliche mag Bedrocks Atlas nicht) nur aus den Flächen, die man an den Figuren sieht."""

    def __init__(self, side=256):
        self.side, self.pieces, self.uses = side, {}, []

    def take(self, owner, cubes, picture, fine, shrink):
        """`fine`: Bildpunkte je Einheit der Abwicklung, `shrink`: so viel gröber wird das Bild. Was ganz durchsichtig ist, fällt weg."""
        for cube in cubes:
            for name, face in list(cube["uv"].items()):
                (u, v), (w, h) = face["uv"], face["uv_size"]
                x0, x1, y0, y1 = (round(n * fine) for n in (min(u, u + w), max(u, u + w), min(v, v + h), max(v, v + h)))
                key = owner, x0, y0, max(x1, x0 + 1), max(y1, y0 + 1)
                if key not in self.pieces:
                    part = picture.crop(key[1:])
                    part = np.array(part.resize((max(1, round(part.width / shrink)), max(1, round(part.height / shrink))), Image.BOX))
                    part[..., 3] = np.where(part[..., 3] > 127, 255, 0)
                    self.pieces[key] = [Image.fromarray(part, "RGBA"), None] if w and h and part[..., 3].any() else None
                if self.pieces[key]:
                    self.uses.append((cube["uv"], name, key, w < 0, h < 0))
                else:
                    del cube["uv"][name]

    def lay(self) -> Image.Image:
        """Reihe um Reihe, die hohen zuerst; der Rest bleibt deckend, damit das verkleinerte Bild in der Ferne keine Löcher bekommt."""
        x = y = row = 0
        for piece in sorted(filter(None, self.pieces.values()), key=lambda p: (-p[0].height, -p[0].width)):
            if x + piece[0].width > self.side:
                x, y, row = 0, y + row, 0
            piece[1], x, row = (x, y), x + piece[0].width, max(row, piece[0].height)
        if y + row > self.side:
            self.side *= 2
            return self.lay()
        sheet = Image.new("RGBA", (self.side, self.side), (44, 40, 46, 255))
        for piece in filter(None, self.pieces.values()):
            sheet.paste(*piece)
        for uv, name, key, left, up in self.uses:
            (w, h), (px, py), n = self.pieces[key][0].size, self.pieces[key][1], 16 / self.side
            uv[name] = {"uv": vec((px + w * left) * n, (py + h * up) * n, n=4), "uv_size": vec(-w * n if left else w * n, -h * n if up else h * n, n=4), "material_instance": "figur"}
        return sheet


def trophies(ctx):
    """In Java zeichnet das Spiel den Besiegten im Kleinen auf seinen Sockel; hier steht er fest im Blockmodell, in seiner Ruhehaltung, dem zugewandt, der ihn aufstellt."""
    leaf, made = Leaf(), {}
    for trophy, (name, coarse, scale, foot, at) in FIGURES.items():
        files = ctx.rp / f"models/entity/{name}.geo.json", ctx.rp / f"entity/{name}.entity.json", ctx.bp / f"entities/{name}.json", ctx.rp / f"textures/kaw/entity/{name}.png"
        if not all(f.is_file() for f in files):
            ctx.warn(f"Zierrat: {name} fehlt für seine Trophäe")
            continue
        model, client, body = (json.loads(f.read_text(encoding="utf-8")) for f in files[:3])
        model, look = model["minecraft:geometry"][0], client["minecraft:client_entity"]["description"].get("scripts", {})
        if scale is None:
            scale = TALL / body["minecraft:entity"]["components"]["minecraft:collision_box"]["height"] * float(look.get("scale", 1))
            scale = min(scale, REACH / np.abs(span(figure(model, 1, foot, (0, 0, 0)))[:, [0, 2]]).max())
        # (was leuchtet, ist im Bild des Wesens durchscheinend gespeichert; hier ist es deckend)
        picture = np.array(Image.open(files[3]).convert("RGBA"))
        picture[..., 3] = np.where(picture[..., 3] > 0, 255, 0)
        made[trophy] = figure(model, scale, foot, at)
        if not foot:                                                           # (die Spinne steht im Modell über dem Boden: Ihre Füße gehören auf den Sockel)
            lift = at[1] - span(made[trophy])[:, 1].min()
            for c in made[trophy]:
                for corner in {"origin", "pivot"} & c.keys():
                    c[corner][1] = rnd(c[corner][1] + lift)
        leaf.take(name, made[trophy], Image.fromarray(picture, "RGBA"), picture.shape[1] / model["description"]["texture_width"], coarse)
    texture = ctx.terrain_texture("trophy_figures", put(ctx, "textures/kaw/block/trophy_figures", leaf.lay()))
    for trophy, cubes in made.items():
        own = ctx.rp / f"models/blocks/{trophy}.geo.json"
        data = json.loads((own if own.is_file() else ctx.rp / "models/blocks/dungeon_trophy.geo.json").read_text(encoding="utf-8"))
        shape = data["minecraft:geometry"][0]
        shape["description"].update(identifier=f"geometry.kaw.block.{trophy}", visible_bounds_width=2, visible_bounds_height=2, visible_bounds_offset=[0, 0.7, 0])
        shape["bones"] = [b for b in shape["bones"] if b["name"] != "figur"] + [{"name": "figur", "pivot": [0, 0, 0], "cubes": [c for c in cubes if c["uv"]]}]
        ctx.write("rp", f"models/blocks/{trophy}.geo.json", data)

        def block(data, identifier=shape["description"]["identifier"]):
            b = data["minecraft:block"]
            now = b["components"]["minecraft:geometry"]
            b["components"]["minecraft:geometry"] = {**now, "identifier": identifier} if isinstance(now, dict) else identifier
            looks = b["components"]["minecraft:material_instances"]
            looks["figur"] = {"ambient_occlusion": 0.0, "texture": texture}
            # Eine Darstellungsart für den ganzen Block: Deckend und durchbrochen mischt das Spiel nicht. Der Sockel hat keine Löcher, er sieht so aus wie zuvor
            for part in looks.values():
                part["render_method"] = "alpha_test_single_sided"
            b["permutations"] = [{"condition": f"q.block_state('minecraft:cardinal_direction') == '{way}'", "components": {"minecraft:transformation": {"rotation": [0, turn, 0]}}}
                                 for way, turn in (("south", 180), ("west", 90), ("east", 270))]
        change(ctx, "bp", f"blocks/{trophy}.json", block)


def run(ctx):
    banner(ctx)
    crystals(ctx)
    wind_seals(ctx)
    trophies(ctx)
    ctx.report("Rabenbanner, Kronensplitter, Windsiegel, neun Trophäen mit ihrem Besiegten")
