"""Zeichnet schräge Ansichten aus dem Protokoll von tests/lang/weltkarte.js: je Säule der oberste Block in der mittleren Farbe seines Bilds, Seiten dunkler.

    weltkarte.py PROTOKOLL PAKET BILD.png [Name …]"""
import json
import re
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
from gelaende import color as plain  # noqa: E402


class Colors:
    """Mittlere Farbe eines Blocks von oben, aus dem Paket; Blöcke von Minecraft nach der Tafel in gelaende.py."""
    def __init__(self, pack: Path):
        self.pack, self.known = pack, {}
        self.terrain = json.loads((pack / "rp/textures/terrain_texture.json").read_text(encoding="utf-8"))["texture_data"]
        self.blocks = {f.stem: f for f in (pack / "bp/blocks").rglob("*.json")}

    def of(self, name):
        if name not in self.known:
            self.known[name] = self.find(name)
        return self.known[name]

    def find(self, name):
        if not name.startswith("kaw:") or name[4:] not in self.blocks:
            return plain(name)
        faces = json.loads(self.blocks[name[4:]].read_text(encoding="utf-8"))["minecraft:block"]["components"].get("minecraft:material_instances", {})
        face = faces.get("up") or faces.get("*") or next(iter(faces.values()), {})
        if isinstance(face, str):
            face = faces.get(face, {})
        path = self.terrain.get(face.get("texture"), {}).get("textures")
        path = path[0] if isinstance(path, list) else path
        path = path.get("path") if isinstance(path, dict) else path
        file = self.pack / f"rp/{path}.png"
        if not path or not file.is_file():
            return plain(name)
        a = np.asarray(Image.open(file).convert("RGBA"), float)[:16, :16].reshape(-1, 4)
        solid = a[a[:, 3] > 60]
        if not len(solid):
            return plain(name)
        rgb = solid[:, :3].mean(0)
        if face.get("tint_method"):                                        # (färbt sich nach dem Biom)
            rgb = rgb * np.array((0.56, 0.86, 0.62))
        return tuple(int(v) for v in rgb)


def maps(text):
    now = None
    for line in text.splitlines():
        if "KARTE AN " in line:
            now = {**json.loads(line.split("KARTE AN ", 1)[1]), "rows": []}
        elif "KARTE AUS" in line and now:
            yield now
            now = None
        elif now and (found := re.search(r"\] KARTE (.*)$", line)):
            now["rows"].append(found[1].split())


def draw(shot, colors, sky=(60, 50, 84), step=5):
    rows, n = shot["rows"], len(shot["rows"])
    cells = [[None if c == "--" else (shot["signs"].get(c[0], "stone"), int(c[1:], 36)) for c in row] for row in rows]
    heights = [c[1] for row in cells for c in row if c]
    low, high = (min(heights), max(heights)) if heights else (0, 1)
    wide, tall = step * n * 2 // 2 * 2, step * n + (high - low) * step + 40
    image = Image.new("RGB", (wide + 20, tall), sky)
    pen = ImageDraw.Draw(image)
    for z in range(n):
        for x in range(len(cells[z])):
            c = cells[z][x]
            if not c:
                continue
            name, y = c
            r, g, b = colors.of(name)
            px, py = (x - z) * step // 1 + wide // 2 + 10, (x + z) * step // 2 + 20 + (high - y) * step - step
            front = max(1, min(14, y - min(cells[z + 1][x][1] if z + 1 < n and cells[z + 1][x] else y - 9, cells[z][x + 1][1] if x + 1 < len(cells[z]) and cells[z][x + 1] else y - 9)))
            for side, dark in ((-1, 0.62), (1, 0.78)):
                pen.polygon([(px, py + step), (px + side * step, py + step // 2), (px + side * step, py + step // 2 + front * step), (px, py + step + front * step)], fill=tuple(int(v * dark) for v in (r, g, b)))
            pen.polygon([(px, py), (px + step, py + step // 2), (px, py + step), (px - step, py + step // 2)], fill=(r, g, b))
    pen.text((10, 8), f"{shot['name']}   Höhe {low}–{high}", fill=(255, 255, 255))
    return image


def main():
    log, pack, target, *names = sys.argv[1:]
    colors, shots = Colors(Path(pack)), [s for s in maps(Path(log).read_text(encoding="utf-8", errors="replace")) if not names or s["name"] in names]
    images = [draw(s, colors) for s in shots]
    for s in shots:
        kinds = {}
        for row in s["rows"]:
            for c in row:
                if c != "--":
                    kinds[s["signs"].get(c[0], "?")] = kinds.get(s["signs"].get(c[0], "?"), 0) + 1
        total = sum(kinds.values()) or 1
        print(s["name"], f"{total} Säulen,", ", ".join(f"{k} {100 * v / total:.1f}" for k, v in sorted(kinds.items(), key=lambda p: -p[1])[:14]))
    for i in images:
        i.thumbnail((740, 620))
    if images:
        sheet = Image.new("RGB", (1490, 625 * ((len(images) + 1) // 2)), (20, 20, 24))
        for k, i in enumerate(images):
            sheet.paste(i, (k % 2 * 745, k // 2 * 625))
        sheet.save(target)


if __name__ == "__main__":
    main()
