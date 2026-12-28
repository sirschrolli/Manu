"""Zeichnet, was ein Spieler in einer Landschaft sieht – aus dem Protokoll von tests/lang/landbild.js (Block für Block aufgenommen) und den Bildern des Pakets.

    landbild.py PROTOKOLL PAKET ORDNER [Gegend …] [--breite 800] [--spalten 2]        -> ORDNER/<gegend>.jpg und ORDNER/_tafel.jpg

Gerechnet wird Strahl für Strahl: Würfel mit ihren Bildern, Laub mit Löchern, Wasser durchsichtig, gekreuzte Pflanzen, alles andere als Kasten seines Umrisses. Dunst und Himmel
kommen aus dem Nebel der Gegend. Bilder von Minecraft liest es aus Mojangs Vorlagen (KAW_BILDER, sonst /home/claude/mojang/bedrock-samples/resource_pack), sie kommen nie ins Paket."""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import schau  # noqa: E402

SIGNS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!#$%&()*+,./:;<=>?@^_`{|}~"
NUMBER = {c: i for i, c in enumerate(SIGNS)}
SAMPLES = Path(os.environ.get("KAW_BILDER", "/home/claude/mojang/bedrock-samples/resource_pack"))
FOV = 70
AIR, CUBE, CROSS, BOX, WATER = 0, 1, 2, 3, 4
#: Seiten in der Reihenfolge von Mojangs blocks.json
SIDES = ("west", "east", "down", "up", "north", "south")
CROSSED = re.compile(r"(short_grass|tall_grass|^fern|large_fern|dandelion|poppy|tulip|bluet|orchid|allium|daisy|cornflower|lily_of|sunflower|lilac|rose_bush|peony|(brown|red)_mushroom$|deadbush|bush$|"
                     r"sapling|seagrass|kelp|_coral$|coral_fan|reeds|roots$|sprouts|fungus|web$|torchflower|dry_grass|vines|wheat|carrots|potatoes|beetroot|sweet_berry|cactus_flower|wildflowers|petals|"
                     r"fire$|small_dripleaf|spore_blossom|hanging_roots|amethyst_cluster|_bud$|pointed_dripstone|bamboo$|firefly)")
FLAT = re.compile(r"(carpet|leaf_litter|petals|wildflowers|waterlily|snow_layer|glow_lichen|rail|moss_carpet)$")


def shots(text: str):
    now, row = None, None
    for line in text.splitlines():
        at = line.find("] LAND ")
        if at < 0:
            continue
        kind, _, rest = line[at + 7:].partition(" ") if line[at + 7] not in "=+" else (line[at + 7], "", line[at + 8:])
        if kind == "AN":
            now = {**json.loads(rest), "words": {0: "-"}, "rows": []}
        elif now is None:
            continue
        elif kind == "W":
            now["words"][NUMBER[rest[0]] * len(SIGNS) + NUMBER[rest[1]]] = rest[3:]
        elif kind == "=":
            now["rows"].append(rest)
        elif kind == "+":
            now["rows"][-1] += rest
        elif kind == "AUS":
            yield now
            now = None


def grid(shot) -> np.ndarray:
    """[x, y, z] -> Nummer des Blocks"""
    out = np.zeros((shot["wide"], shot["high"], shot["long"]), np.int32)
    for z, row in enumerate(shot["rows"]):
        for x, column in enumerate(row.split(" ")[:shot["wide"]]):
            y = shot["high"]
            for i in range(0, len(column) - 2, 3):
                n = NUMBER[column[i + 2]] + 1
                out[x, max(0, y - n):y, z] = NUMBER[column[i]] * len(SIGNS) + NUMBER[column[i + 1]]
                y -= n
    return out


class Looks:
    """Block -> Art und Bilder"""
    def __init__(self, pack: Path):
        self.pack = schau.Pack(pack)
        os.environ["KAW_BILDER"] = str(SAMPLES)
        self.vanilla = json.loads((SAMPLES / "blocks.json").read_text(encoding="utf-8"))
        text = re.sub(r"^\s*//.*$", "", (SAMPLES / "textures/terrain_texture.json").read_text(encoding="utf-8"), flags=re.M)
        self.terrain = json.loads(text)["texture_data"]
        self._images = {}

    def picture(self, path: str, tint=None) -> np.ndarray:
        key = path, tint
        if key not in self._images:
            file = next((SAMPLES / f"{path}{end}" for end in (".png", ".tga") if (SAMPLES / f"{path}{end}").is_file()), None)
            a = np.array(Image.open(file).convert("RGBA")) if file else np.full((16, 16, 4), (200, 0, 200, 255), np.uint8)
            a = a[:a.shape[1]]
            a = np.array(Image.fromarray(a).resize((16, 16), Image.NEAREST)).astype(float)
            if tint is not None:
                a[..., :3] *= np.array(tint) / 255
            self._images[key] = a
        return self._images[key]

    def own(self, name: str, states: dict, tint: dict):
        """Ein Block der Mod: gezeichnet mit dem, was in seinem Zustand gilt."""
        block = self.pack.block(name)
        full = {k: v[0] for k, v in self.pack.states(block).items()} | states
        c = self.pack.components(block, full)
        geometry = c.get("minecraft:geometry", "minecraft:geometry.full_block")
        geometry = geometry if isinstance(geometry, str) else geometry["identifier"]
        materials = c.get("minecraft:material_instances", {})

        def of(side):
            m = materials.get(side) or materials.get("*") or next(iter(materials.values()), None)
            m = materials.get(m) if isinstance(m, str) else m
            a = self.pack.image(m["texture"]) if m else np.zeros((16, 16, 4))
            a = np.array(Image.fromarray(a.astype(np.uint8)).resize((16, 16), Image.NEAREST)).astype(float)
            if m and m.get("tint_method"):
                a[..., :3] *= np.array(tint["leaves"] if "foliage" in m["tint_method"] else tint["grass"]) / 255
            if m and m.get("render_method") == "opaque":
                a[..., 3] = 255
            return a
        light = c.get("minecraft:light_emission", 0)
        if geometry == "minecraft:geometry.full_block":
            return CUBE, [of(s) for s in SIDES], (0, 0, 0, 16, 16, 16), light
        if geometry == "minecraft:geometry.cross":
            return CROSS, [of("*")] * 6, (0, 0, 0, 16, 16, 16), light
        if not materials or geometry.endswith(".leer"):
            return AIR, None, None, 0
        # alles andere: der Kasten seines Umrisses, mit dem Bild, das darauf zu sehen ist
        quads = self.pack.quads(block, full)
        points = np.concatenate([q.points for q in quads]) if quads else np.zeros((1, 3))
        lo, hi = np.clip(points.min(0), 0, 16), np.clip(points.max(0), 0, 16)
        thin = np.sort(hi - lo)
        if thin[0] > 6 and any(q.both or (np.asarray(q.image)[..., 3] < 128).mean() > 0.3 for q in quads):
            return CROSS, [of("*")] * 6, (0, 0, 0, 16, 16, 16), light
        return BOX, [of(s) for s in SIDES], (*lo, *np.maximum(hi, lo + 0.4)), light

    def of(self, word: str, tint: dict):
        soaked = word.endswith("~")
        name, _, rest = word.rstrip("~").partition("{")
        states = json.loads("{" + rest) if rest else {}
        space, _, name = name.partition(":")
        if space == "kingdomsatwar":
            return (*self.own(name, states, tint), soaked)
        if name in ("water", "flowing_water"):
            return WATER, None, None, 0, False
        if name in ("light_block_0", "light_block", "barrier", "structure_void") or name.startswith("light_block"):
            return AIR, None, None, 0, soaked
        entry = self.vanilla.get(name) or {}
        textures = entry.get("textures") or name
        if isinstance(textures, str):
            textures = dict.fromkeys(SIDES, textures)
        pictures = []
        for side in SIDES:
            key = textures.get(side) or textures.get("side") or next(iter(textures.values()))
            found = self.terrain.get(key, {}).get("textures", f"textures/blocks/{name}")
            found = found[0] if isinstance(found, list) else found
            color = None
            if isinstance(found, dict):
                color, found = found.get("tint_color") or found.get("overlay_color"), found["path"]
            path = found
            if color:
                c = tint["grass"]
            elif re.search(r"(leaves|vine|fern|tallgrass|double_plant_(grass|fern)|grass_top|waterlily|short_grass|bush$)", path) and not re.search(r"(cherry|azalea|pale_oak|leaves_flowers)", path):
                c = tint["leaves"] if "leaves" in path or "vine" in path else tint["grass"]
            else:
                c = None
            a = self.picture(path, tuple(c) if c else None)
            if name == "grass_block" and side in ("north", "south", "west", "east"):
                base, over = self.picture("textures/blocks/dirt"), self.picture("textures/blocks/grass_side_carried") if (SAMPLES / "textures/blocks/grass_side_carried.png").is_file() else a
                a = base.copy()
                a[:4, :, :3] = self.picture("textures/blocks/grass_top", tuple(tint["grass"]))[:4, :, :3]
            pictures.append(a)
        if CROSSED.search(name) and not FLAT.search(name):
            return CROSS, pictures, (0, 0, 0, 16, 16, 16), 0, soaked
        if FLAT.search(name):
            return BOX, pictures, (0, 0, 0, 16, 2 if name == "snow_layer" else 0.5, 16), 0, soaked
        light = 15 if name in ("lava", "flowing_lava", "glowstone", "sea_lantern", "shroomlight", "fire", "soul_fire", "ochre_froglight", "pearlescent_froglight", "verdant_froglight") else 3 if name == "magma" else 0
        if re.search(r"(fence|wall)$", name):
            return BOX, pictures, (4, 0, 4, 12, 16, 12), light, soaked
        if re.search(r"slab$", name) and "double" not in name:
            up = states.get("minecraft:vertical_half") == "top"
            return BOX, pictures, (0, 8 if up else 0, 0, 16, 16 if up else 8, 16), light, soaked
        if re.search(r"(chain|lantern|torch|candle|button|lever|sign|head|skull|pane|bars|ladder)", name):
            return BOX, pictures, (5, 0, 5, 11, 14, 11), 12 if "lantern" in name or "torch" in name else light, soaked
        return CUBE, pictures, (0, 0, 0, 16, 16, 16), light, soaked


def rgb(text: str):
    text = text.lstrip("#")[-6:]
    return np.array([int(text[i:i + 2], 16) for i in (0, 2, 4)], float)


def climate(pack: Path, shot):
    """Himmel, Dunst, Gras, Laub, Wasser an dieser Stelle"""
    own = {"shadow": "shadow_world", "fae": "fae_realm", "void": "the_void", "abyss": "the_abyss"}.get(shot["world"], shot["world"])
    name = shot.get("biome", "").split(":")[-1] or own
    tint = {"grass": np.array([121, 192, 90.0]), "leaves": np.array([89, 174, 48.0]), "water": np.array([68, 175, 245.0]), "sky": np.array([120, 167, 255.0]), "fog": np.array([171, 210, 255.0]), "from": 90, "to": 170}
    for folder in (pack / "rp/biomes", SAMPLES / "biomes"):
        file = next((f for f in folder.glob("*.json") if f.name.split(".")[0] in (name, "mc_" + name)), None)
        if not file:
            continue
        parts = json.loads(re.sub(r"^\s*//.*$", "", file.read_text(encoding="utf-8"), flags=re.M)).get("minecraft:client_biome", {}).get("components", {})
        for key, what in (("minecraft:grass_appearance", "grass"), ("minecraft:foliage_appearance", "leaves")):
            color = parts.get(key, {}).get("color")
            if isinstance(color, str):
                tint[what] = rgb(color)
        if "minecraft:sky_color" in parts:
            tint["sky"] = rgb(parts["minecraft:sky_color"]["sky_color"])
        water = parts.get("minecraft:water_appearance", {}).get("surface_color")
        if water:
            tint["water"] = rgb(water)
        fog = parts.get("minecraft:fog_appearance", {}).get("fog_identifier", "").split(":")[-1]
        if fog and not shot.get("fog"):
            shot["fog"] = fog
        break
    if shot.get("fog"):
        file = pack / f"rp/fogs/{shot['fog']}.json"
        if file.is_file():
            air = json.loads(file.read_text(encoding="utf-8"))["minecraft:fog_settings"]["distance"].get("air", {})
            if "fog_color" in air:
                tint["fog"] = rgb(air["fog_color"])
            if air.get("render_distance_type") == "fixed":
                tint["from"], tint["to"] = air["fog_start"], air["fog_end"]
    return tint


def view(shot, looks: Looks, pack: Path, wide=800, turn=0.0, down=12.0, eye=None) -> Image.Image:
    tint, cells = climate(pack, shot), grid(shot)
    n = max(shot["words"]) + 1
    kind, light, soaked = np.zeros(n, np.int8), np.zeros(n), np.zeros(n, bool)
    boxes, bank, slot = np.zeros((n, 6)), [np.zeros((16, 16, 4))], np.zeros((n, 6), np.int32)
    colors = {k: tuple(v) if isinstance(v, np.ndarray) else v for k, v in tint.items()}
    known = {}
    for i, word in shot["words"].items():
        if word == "-":
            continue
        try:
            k, pictures, box, glow, wet = looks.of(word, colors)
        except (KeyError, FileNotFoundError, ValueError, StopIteration) as error:
            print("  unbekannt:", word[:80], type(error).__name__, error)
            continue
        kind[i], light[i], soaked[i] = k, glow, wet
        if box:
            boxes[i] = np.array(box) / 16
        for s, a in enumerate(pictures or ()):
            key = a.tobytes()
            if key not in known:
                known[key] = len(bank)
                bank.append(a)
            slot[i, s] = known[key]
    bank = np.stack(bank)
    size = np.array(cells.shape)
    high = wide * 9 // 16
    eye = np.array(eye or [shot["eye"][0] + 0.5, shot["eye"][1] + 1.6, shot["eye"][2] + 0.5], float)
    t = np.tan(np.radians(FOV / 2))
    px, py = np.meshgrid((np.arange(wide) + 0.5) / high * 2 - wide / high, 1 - (np.arange(high) + 0.5) / high * 2)
    d = np.stack([px * t, py * t, -np.ones_like(px)], -1).reshape(-1, 3)
    a, b = np.radians(-down), np.radians(turn)
    pitch = np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])
    yaw = np.array([[np.cos(b), 0, np.sin(b)], [0, 1, 0], [-np.sin(b), 0, np.cos(b)]])
    d = d @ pitch.T @ yaw.T
    d /= np.linalg.norm(d, axis=1, keepdims=True)
    d[np.abs(d) < 1e-9] = 1e-9
    color, alpha, reach = np.zeros((len(d), 3)), np.zeros(len(d)), np.full(len(d), np.inf)
    cell = np.floor(np.broadcast_to(eye, d.shape)).astype(int).copy()
    step = np.sign(d).astype(int)
    delta = 1 / np.abs(d)
    side_t = ((step > 0) + cell - eye) / d
    entry, face = np.zeros(len(d)), np.full(len(d), 3)
    alive = np.arange(len(d))
    inwater = np.zeros(len(d), bool)
    shade = np.array([0.6, 0.6, 0.5, 1.0, 0.8, 0.8])

    def put(who, rgba, distance, shaded, glow):
        """Legt eine Farbe hinter das, was schon da ist"""
        f = np.clip((distance - tint["from"]) / max(1, tint["to"] - tint["from"]), 0, 1)[:, None]
        lit = rgba[:, :3] * np.maximum(shaded, np.minimum(1, glow / 12))[:, None]
        mixed = lit * (1 - f) + tint["fog"] * f
        k = (1 - alpha[who]) * rgba[:, 3] / 255
        color[who] += mixed * k[:, None]
        alpha[who] += k

    for _ in range(420):
        if not len(alive):
            break
        c = cell[alive]
        inside = ((c >= 0) & (c < size)).all(1)
        # verlässt der Strahl das Feld (und kommt nicht mehr hinein), ist er fertig
        gone = (((c < 0) & (step[alive] < 0)) | ((c >= size) & (step[alive] > 0))).any(1)
        here = np.zeros(len(alive), np.int32)
        here[inside] = cells[c[inside, 0], c[inside, 1], c[inside, 2]]
        k = kind[here]
        leaving = side_t[alive].min(1)
        # Wasser: einmal die Oberfläche, darunter blaut es
        wet = (k == WATER) | soaked[here]
        first = wet & ~inwater[alive]
        if first.any():
            who = alive[first]
            put(who, np.concatenate([np.tile(tint["water"], (len(who), 1)), np.full((len(who), 1), 150.0)], 1), entry[who], shade[face[who]], np.zeros(len(who)))
        inwater[alive] = wet
        solid = (k == CUBE)
        if solid.any():
            who, w = alive[solid], here[solid]
            f = face[who]
            p = eye + d[who] * entry[who][:, None]
            q = p - cell[who]
            u = np.where(f < 2, np.where(f == 0, q[:, 2], 1 - q[:, 2]), np.where(f == 4, 1 - q[:, 0], q[:, 0]))
            v = np.where((f == 2) | (f == 3), q[:, 2], 1 - q[:, 1])
            pixel = bank[slot[w, f], (np.clip(v, 0, 0.999) * 16).astype(int), (np.clip(u, 0, 0.999) * 16).astype(int)]
            use = pixel[:, 3] > 100
            put(who[use], np.concatenate([pixel[use, :3], np.full((use.sum(), 1), 255.0)], 1), entry[who][use], shade[f[use]], light[w[use]])
        cross = (k == CROSS)
        if cross.any():
            who, w = alive[cross], here[cross]
            o = eye - cell[who]
            best = np.full(len(who), np.inf)
            paint = np.zeros((len(who), 4))
            for sign in (1, -1):
                # Ebene x - 0,5 = ±(z - 0,5)
                bottom = d[who, 0] - sign * d[who, 2]
                bottom[np.abs(bottom) < 1e-9] = 1e-9
                s = -((o[:, 0] - 0.5) - sign * (o[:, 2] - 0.5)) / bottom
                q = o + d[who] * s[:, None]
                ok = (s > 0) & (s < best) & (q >= 0.05).all(1) & (q <= 0.95).all(1) | (s > 0) & (s < best) & (q[:, 1] >= 0) & (q[:, 1] <= 1) & (np.abs(q[:, 0] - 0.5) < 0.45)
                u, v = np.clip(q[:, 0], 0, 0.999), np.clip(1 - q[:, 1], 0, 0.999)
                pixel = bank[slot[w, 4], (v * 16).astype(int), (u * 16).astype(int)]
                ok &= pixel[:, 3] > 100
                best = np.where(ok, s, best)
                paint[ok] = pixel[ok]
            use = np.isfinite(best)
            paint[:, 3] = 255
            put(who[use], paint[use], best[use], np.ones(use.sum()), light[w[use]])
        some = (k == BOX)
        if some.any():
            who, w = alive[some], here[some]
            o = eye - cell[who]
            t0, t1 = (boxes[w, :3] - o) / d[who], (boxes[w, 3:] - o) / d[who]
            near, far = np.minimum(t0, t1), np.maximum(t0, t1)
            axis = near.argmax(1)
            s = near.max(1)
            ok = (s < far.min(1)) & (s > 0)
            f = np.where(axis == 0, np.where(d[who, 0] > 0, 0, 1), np.where(axis == 1, np.where(d[who, 1] > 0, 2, 3), np.where(d[who, 2] > 0, 4, 5)))
            q = np.clip(o + d[who] * s[:, None], 0, 0.999)
            u = np.where(f < 2, q[:, 2], q[:, 0])
            v = np.where((f == 2) | (f == 3), q[:, 2], 0.999 - q[:, 1])
            pixel = bank[slot[w, f], (np.clip(v, 0, 0.999) * 16).astype(int), (u * 16).astype(int)]
            ok &= pixel[:, 3] > 100
            put(who[ok], np.concatenate([pixel[ok, :3], np.full((ok.sum(), 1), 255.0)], 1), s[ok], shade[f[ok]], light[w[ok]])
        keep = ~gone & (alpha[alive] < 0.995) & (leaving < tint["to"] + 4)
        alive = alive[keep]
        axis = side_t[alive].argmin(1)
        entry[alive] = side_t[alive, axis]
        up = step[alive, axis] > 0
        face[alive] = np.where(axis == 0, np.where(up, 0, 1), np.where(axis == 1, np.where(up, 2, 3), np.where(up, 4, 5)))
        cell[alive, axis] += step[alive, axis]
        side_t[alive, axis] += delta[alive, axis]
    # Himmel: am Horizont der Dunst, oben seine eigene Farbe
    rise = np.clip(d[:, 1] / 0.45, 0, 1)[:, None]
    sky = tint["fog"] * (1 - rise) + tint["sky"] * rise
    color += sky * (1 - alpha)[:, None]
    return Image.fromarray(np.clip(color, 0, 255).astype(np.uint8).reshape(high, wide, 3))


def main():
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("protokoll", type=Path)
    parser.add_argument("paket", type=Path)
    parser.add_argument("ordner", type=Path)
    parser.add_argument("gegend", nargs="*")
    parser.add_argument("--breite", type=int, default=800)
    parser.add_argument("--spalten", type=int, default=2)
    args = parser.parse_args()
    args.ordner.mkdir(parents=True, exist_ok=True)
    looks, made = Looks(args.paket), []
    for shot in shots(args.protokoll.read_text(encoding="utf-8", errors="replace")):
        if args.gegend and shot["title"] not in args.gegend:
            continue
        image = view(shot, looks, args.paket, args.breite)
        image.save(args.ordner / f"{shot['title']}.jpg", quality=90)
        counted = np.unique(grid(shot)[:, :, :], return_counts=True)
        print(shot["title"], f"(Anteil {shot.get('share', '')})", ", ".join(f"{shot['words'].get(int(i), '?')[:40]} {n}" for i, n in sorted(zip(*counted), key=lambda e: -e[1])[1:9]))
        made.append((shot["title"], image))
    if made:
        from PIL import ImageDraw
        w, h = made[0][1].size
        rows = (len(made) + args.spalten - 1) // args.spalten
        page = Image.new("RGB", (args.spalten * (w + 4), rows * (h + 16)), (20, 20, 24))
        pen = ImageDraw.Draw(page)
        for i, (title, image) in enumerate(made):
            x, y = i % args.spalten * (w + 4), i // args.spalten * (h + 16)
            pen.text((x + 2, y + 1), title, fill=(255, 255, 255))
            page.paste(image, (x, y + 13))
        page.save(args.ordner / "_tafel.jpg", quality=88)


if __name__ == "__main__":
    main()
