"""Malt, was eine Probe mit tests/lib/gelaende.js aufgenommen hat: Karten von oben (Farbe = oberster Block, Schatten = Höhe) und Schnitte durch die Mitte.

  gelaende.py PROTOKOLL ORDNER [Teil des Namens]

Aufnahmen „X vorher“ und „X nachher“ kommen nebeneinander auf ein Bild."""
import json
import re
import sys
from pathlib import Path

from PIL import Image, ImageDraw

SIZE = 7
#: Farben von Hand, grob wie auf der Karte des Spiels
COLORS = {
    "grass_block": (112, 160, 72), "dirt": (134, 96, 67), "coarse_dirt": (119, 85, 59), "dirt_with_roots": (140, 104, 80), "podzol": (104, 74, 40), "mycelium": (120, 100, 116), "stone": (125, 125, 125),
    "andesite": (136, 136, 137), "diorite": (188, 188, 188), "granite": (149, 103, 85), "gravel": (131, 127, 126), "sand": (219, 207, 163), "red_sand": (190, 102, 33), "sandstone": (216, 203, 155),
    "red_sandstone": (181, 97, 31), "snow": (249, 254, 254), "powder_snow": (240, 248, 252), "snow_layer": (246, 252, 253), "ice": (145, 183, 253), "packed_ice": (141, 180, 250), "blue_ice": (116, 167, 253),
    "water": (52, 95, 190), "flowing_water": (70, 115, 205), "lava": (232, 100, 20), "flowing_lava": (240, 120, 30), "obsidian": (18, 8, 32), "crying_obsidian": (60, 10, 110), "netherrack": (120, 30, 32),
    "magma": (190, 80, 20), "gold_block": (250, 215, 40), "clay": (160, 166, 179), "mud": (60, 57, 61), "deepslate": (70, 70, 74), "tuff": (108, 109, 102), "calcite": (223, 224, 220), "bedrock": (40, 40, 40),
    "cobblestone": (110, 110, 110), "mossy_cobblestone": (100, 115, 90), "grass_path": (150, 122, 65), "farmland": (90, 58, 35), "hay_block": (190, 160, 25), "bell": (255, 220, 60), "chest": (200, 140, 30),
    "seagrass": (50, 120, 110), "kelp": (45, 110, 90), "vine": (60, 110, 40), "waterlily": (35, 115, 45), "torch": (255, 230, 90), "hardened_clay": (152, 94, 67), "moss_block": (90, 110, 45),
    "short_grass": (92, 142, 58), "tall_grass": (84, 134, 52), "fern": (88, 134, 70), "large_fern": (78, 124, 60), "leaf_litter": (150, 100, 50), "bush": (90, 130, 60), "pumpkin": (200, 118, 25), "melon_block": (110, 145, 30),
    "glass_pane": (190, 220, 230), "glass": (190, 220, 230), "web": (230, 230, 230), "prismarine": (99, 156, 151), "dark_prismarine": (52, 92, 76), "prismarine_bricks": (99, 172, 158), "sea_lantern": (190, 220, 210),
}
WOODS = {"oak": (162, 131, 79), "spruce": (114, 85, 49), "birch": (193, 176, 122), "jungle": (160, 115, 81), "acacia": (168, 90, 50), "dark_oak": (67, 43, 20), "mangrove": (118, 54, 49), "cherry": (226, 178, 172),
         "pale_oak": (228, 217, 216)}
DYES = {"white": (233, 236, 236), "orange": (240, 118, 19), "magenta": (189, 68, 179), "light_blue": (58, 175, 217), "yellow": (248, 198, 40), "lime": (112, 185, 25), "pink": (237, 141, 172), "gray": (62, 68, 71),
        "light_gray": (142, 142, 134), "cyan": (21, 137, 145), "purple": (121, 42, 172), "blue": (53, 57, 157), "brown": (114, 71, 40), "green": (84, 109, 27), "red": (160, 39, 34), "black": (20, 21, 25)}
PLANTS = re.compile(r"(short_grass|tall_grass|fern|dandelion|poppy|tulip|bluet|orchid|allium|daisy|cornflower|lily_of|sunflower|lilac|rose_bush|peony|_mushroom$|deadbush|bush$|leaf_litter|wildflowers|petals|reeds|sapling|"
                    r"sweet_berry|kaw:.*(?:flower|bloom|rose|lavender|fern|grass_tuft|shroom|bush|reed)|dry_grass|torchflower|crimson_roots|warped_roots|snow_layer|vine|torch$|seagrass|kelp)")


def color(name):
    if name in COLORS:
        return COLORS[name]
    if name.endswith("leaves") or name.endswith("leaves_flowered"):
        return {"birch": (120, 150, 80), "spruce": (70, 105, 70), "cherry": (230, 160, 190), "jungle": (60, 130, 30)}.get(name.split("_leaves")[0], (62, 110, 40))
    for wood, value in WOODS.items():
        if re.match(rf"(stripped_)?{wood}_", name):
            return tuple(int(v * 0.75) for v in value) if re.search("log|wood", name) else value
    for dye, value in sorted(DYES.items(), key=lambda p: -len(p[0])):
        if name.startswith(dye + "_"):
            return value if "terracotta" not in name else tuple((v + w) // 2 for v, w in zip(value, (152, 94, 67)))
    if "stone_brick" in name:
        return (122, 121, 122) if "mossy" not in name else (112, 128, 95)
    if "sandstone" in name:
        return (224, 212, 168)
    if "stone" in name:
        return (128, 128, 128)
    h = sum(ord(c) * (i + 7) for i, c in enumerate(name))
    return (90 + h % 130, 70 + (h // 7) % 130, 90 + (h // 31) % 140)


class Shot:
    def __init__(self, head):
        self.__dict__.update({k: head[k] for k in ("name", "x0", "y0", "z0", "x1", "y1", "z1")})
        self.signs = head["signs"]
        self.rows = {}

    def add(self, z, text):
        out = []
        for col in text.split(" "):
            cells = []
            for sign, many in re.findall(r"(\D)(\d*)", col):
                cells += [self.signs.get(sign, "?")] * int(many or 1)
            out.append(cells)                                   # von oben nach unten
        self.rows[z] = out

    def block(self, x, y, z):
        if not (self.x0 <= x <= self.x1 and self.z0 <= z <= self.z1 and self.y0 <= y <= self.y1):
            return None
        return self.rows[z][x - self.x0][self.y1 - y]

    def top(self, x, z, skip=lambda b: b == "air"):
        for i, b in enumerate(self.rows[z][x - self.x0]):
            if not skip(b):
                return self.y1 - i, b
        return self.y0 - 1, "air"


def load(path):
    shots, now = [], None
    for line in open(path, encoding="utf-8", errors="replace"):
        m = re.search(r"\[KAW\] GELAENDE (.*)$", line.rstrip("\n"))
        if not m:
            continue
        rest = m[1]
        if rest.startswith("AN "):
            now = Shot(json.loads(rest[3:].strip()))
        elif rest.startswith("AUS"):
            if now:
                shots.append(now)
            now = None
        elif now:
            z, text = rest.split(" ", 1)
            now.add(int(z), text.strip())
    return shots


def plan(shot):
    wide, long = shot.x1 - shot.x0 + 1, shot.z1 - shot.z0 + 1
    img = Image.new("RGB", (wide * SIZE, long * SIZE))
    draw = ImageDraw.Draw(img)
    solid = lambda b: b == "air" or bool(PLANTS.search(b)) and b != "snow_layer"
    ground = {(x, z): shot.top(x, z, solid) for x in range(shot.x0, shot.x1 + 1) for z in range(shot.z0, shot.z1 + 1)}
    for (x, z), (y, b) in ground.items():
        c = color(b)
        if b in ("water", "flowing_water"):
            depth = 0
            while shot.block(x, y - depth, z) and re.search("water|kelp|seagrass", shot.block(x, y - depth, z)):
                depth += 1
            c = tuple(int(v * (1.15 - min(depth, 14) * 0.045)) for v in c)
            shade = 0
        else:
            shade = (y - ground.get((x - 1, z), (y, 0))[0]) + (y - ground.get((x, z - 1), (y, 0))[0])
        k = max(0.55, min(1.4, 1 + 0.13 * shade)) * (0.82 + 0.018 * max(-10, min(20, y - 62)))
        c = tuple(max(0, min(255, int(v * k))) for v in c)
        px, pz = (x - shot.x0) * SIZE, (z - shot.z0) * SIZE
        draw.rectangle([px, pz, px + SIZE - 1, pz + SIZE - 1], fill=c)
        ty, tb = shot.top(x, z)
        if ty > y and tb != "air":
            pc = color(tb)
            draw.rectangle([px + 2, pz + 2, px + SIZE - 3, pz + SIZE - 3], fill=tuple(int(v * 0.9) for v in pc))
    return img


def cut(shot, z=None, x=None):
    """Schnitt: eine Reihe von Westen nach Osten (z fest) oder von Norden nach Süden (x fest)"""
    along = range(shot.x0, shot.x1 + 1) if z is not None else range(shot.z0, shot.z1 + 1)
    high = shot.y1 - shot.y0 + 1
    img = Image.new("RGB", (len(along) * SIZE, high * SIZE), (200, 222, 240))
    draw = ImageDraw.Draw(img)
    for i, a in enumerate(along):
        column = shot.rows[z][a - shot.x0] if z is not None else shot.rows[a][x - shot.x0]
        for j, b in enumerate(column):
            if b == "air":
                continue
            px, py = i * SIZE, j * SIZE
            inset = 2 if PLANTS.search(b) and b != "snow_layer" else 0
            draw.rectangle([px + inset, py + inset, px + SIZE - 1 - inset, py + SIZE - 1 - inset], fill=color(b))
    return img


def sheet(shots, out):
    """Alle Aufnahmen eines Ortes nebeneinander: Karte, darunter zwei Schnitte"""
    parts = []
    for s in shots:
        mx, mz = getattr(s, "mx", (s.x0 + s.x1) // 2), getattr(s, "mz", (s.z0 + s.z1) // 2)
        parts.append((s, [plan(s), cut(s, z=mz), cut(s, x=mx)]))
    width = sum(p[1][0].width for p in parts) + 10 * (len(parts) - 1)
    height = 18 + max(sum(i.height + 6 for i in p[1]) for p in parts)
    page = Image.new("RGB", (width, height), (255, 255, 255))
    draw = ImageDraw.Draw(page)
    x = 0
    for s, images in parts:
        draw.text((x + 2, 3), f"{s.name}  x {s.x0}..{s.x1}  z {s.z0}..{s.z1}  y {s.y0}..{s.y1}", fill=(0, 0, 0))
        y = 18
        for image in images:
            page.paste(image, (x, y))
            y += image.height + 6
        x += images[0].width + 10
    page.save(out)


def main():
    log, folder = sys.argv[1], Path(sys.argv[2])
    want = sys.argv[3] if len(sys.argv) > 3 else ""
    folder.mkdir(parents=True, exist_ok=True)
    groups = {}
    for shot in load(log):
        if want in shot.name:
            groups.setdefault(re.sub(r" (vorher|nachher)$", "", shot.name), []).append(shot)
    for name, shots in groups.items():
        file = folder / (re.sub(r"[^\w-]+", "_", name) + ".png")
        sheet(shots, file)
        print(file)


if __name__ == "__main__":
    main()
