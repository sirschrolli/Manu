#!/usr/bin/env python3
"""Vorschaubilder der Bauwerke, ohne das Spiel zu starten – aus den fertigen Kacheln des Pakets oder unmittelbar aus dem Export.

    bauwerk_schau.py BILD.jpg --paket ZIEL castle_r0_0 …        liest ZIEL/bp/structures/kaw und bp/scripts/world/generated/sites.js
    bauwerk_schau.py BILD.jpg --muster ORDNER|ARCHIV feature/fae/ruins_0 …     liest die Muster des Exports (NAME.json + NAME.bin)
        [--blick "-34,14;146,30"]  Blickrichtungen: Drehung, Neigung        [--breite 480]  [--spalten 4]  [--boden]  eine Wiese darunter
        [--kamera "-40,1,0,0,8,0"]  aus der Sicht eines Spielers: Auge, Blickziel
        [--etage 4]  nur, was unter dieser Höhe liegt (0 = erste Schicht über dem Boden)      [--schnitt z:0.5]  den vorderen Teil weglassen (x oder z, Anteil)

Aus Namen und Zuständen von Bedrock wird über die Übersetzungstabelle wieder der Java-Zustand; gezeichnet wird mit den Modellen und Bildern der
Java-Mod und von Minecraft (tools/plan_preview.py – die Bilder von Minecraft liegen nur in der Entwicklungsumgebung)."""
import argparse
import json
import math
import re
import sys
import tempfile
from functools import lru_cache
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
sys.path.insert(0, str(HERE.parents[1] / "tools"))
import plan_preview  # noqa: E402
from kaw import mcstructure, structures, vanillastates  # noqa: E402
from kaw.common import Context  # noqa: E402

#: Was leuchtet (Minecraft; die eigenen Blöcke sagen es selbst)
LIGHTS = {"torch": 14, "lantern": 15, "glowstone": 15, "sea_lantern": 15, "shroomlight": 15, "lava": 15, "fire": 15, "campfire": 15, "froglight": 15,
          "redstone_lamp": 0, "end_rod": 14, "magma_block": 3, "candle": 6, "jack_o_lantern": 15, "beacon": 15, "crying_obsidian": 10, "amethyst_cluster": 5,
          "glow_lichen": 7, "sea_pickle": 9, "soul_fire": 10, "soul_torch": 10, "soul_lantern": 10, "respawn_anchor": 9, "enchanting_table": 7}


class Painter:
    def __init__(self, ctx):
        self.ctx, self.assets, self.lib = ctx, plan_preview.Assets(plan_preview.JAR), plan_preview.library()
        self.assets.folders.insert(0, ctx.bases[2])       # auch, was es nur in Bedrock gibt (kaw/dazu.py)

    @lru_cache(maxsize=None)
    def solid(self, state: str) -> bool:
        """Deckt dieser Zustand seine Nachbarn ganz ab? (sechs volle, undurchsichtige Seiten)"""
        q = plan_preview.quads_of(self.assets, state)
        sides = set()
        for pos, tex, cull in zip(q.pos, q.tex, q.cull):
            if cull in (None, "water"):
                continue
            size = pos.max(0) - pos.min(0)
            if sorted(size)[1] > 0.99 and (self.assets.tex_data[tex][..., 3] > 250).all():
                sides.add(cull)
        return len(sides) == 6

    def light(self, state: str) -> int:
        name, props = vanillastates.parse(state)
        space, _, path = name.partition(":")
        if props.get("lit") == "false":
            return 0
        if space == "minecraft":
            return next((v for k, v in LIGHTS.items() if path == k or path.endswith("_" + k)), 0)
        entry = self.ctx.blocks.get(name)
        return max((look["light"] for look in entry["looks"]), default=0) if entry else 0

    def scene(self, java: list, box, cells):
        """cells: Nummern in `java`, −1 = nichts."""
        used = np.unique(cells[cells >= 0])
        lines = ["BOX " + " ".join(map(str, box))]
        for i in used:
            state = java[i]
            if not state.startswith("minecraft:air") and not state.startswith("minecraft:cave_air"):
                lines.append(f"P {i} {self.light(state)} {int(self.solid(state))} {state}")
        air = {int(i) for i in used if vanillastates.parse(java[i])[0] in ("minecraft:air", "minecraft:cave_air", "minecraft:void_air")}
        lines.append("BLOCKS")
        keep = (cells >= 0) & ~np.isin(cells, list(air) or [-9])
        for x, y, z in np.argwhere(keep):
            lines.append(f"{x + box[0]} {y + box[1]} {z + box[2]} {cells[x, y, z]}")
        with tempfile.NamedTemporaryFile("w", suffix=".txt", delete=False, encoding="utf-8") as f:
            f.write("\n".join(lines))
        scene = plan_preview.Scene(Path(f.name), self.assets, self.lib)
        Path(f.name).unlink()
        return scene


def from_samples(ctx, where: str, names):
    source = structures.Source(where)
    for name in names:
        for hit in [n for n in source.names() if re.fullmatch(name.replace("*", ".*"), n)]:
            sample = source.sample(hit)
            origin, cells = sample.merged()
            yield hit, sample.data["palette"], origin, cells


def from_pack(ctx, target: Path, names):
    """Setzt die Kacheln wieder zusammen (aus Bedrock-Zuständen werden Java-Zustände)."""
    back = {}
    source = structures.Source()
    for n in source.names():
        for java in source.sample(n).data["palette"]:
            block = vanillastates.translate(ctx, java)
            back.setdefault((block.key, block.water), java)
            back.setdefault((block.key, not block.water), java)
    text = (target / "bp/scripts/world/generated/sites.js").read_text(encoding="utf-8")
    sites = json.loads(text[text.index("{"):text.rindex("}") + 1])
    for name in names:
        for kind, site in sites.items():
            for variant in site["variants"]:
                if not re.fullmatch(name.replace("*", ".*"), variant["name"]):
                    continue
                pieces = []
                for i, part in enumerate(variant.get("parts", [variant])):
                    prefix = f"{variant['name']}/{part.get('n', i)}" if "parts" in variant else variant["name"]
                    pieces += [(corner[:3], target / "bp/structures/kaw" / f"{prefix}_{k}.mcstructure") for k, corner in enumerate(part["tiles"])]
                java, number, loaded = [], {}, []
                for corner, file in pieces:
                    s = mcstructure.read(file)
                    table = np.full((len(s.palette) + 1, 2), -1, np.int32)
                    for k, key in enumerate(s.palette):
                        for wet in (0, 1):
                            state = back.get((key, bool(wet))) or ("minecraft:water[level=0]" if key[0] == "minecraft:water" else f"minecraft:magenta_wool")
                            table[k, wet] = number.setdefault(state, len(number))
                            if len(java) < len(number):
                                java.append(state)
                    wet = np.zeros(s.size, np.int32) if s.water is None else s.water.astype(np.int32)
                    loaded.append((corner, table[s.blocks, wet]))
                low = np.min([c for c, _ in loaded], axis=0)
                high = np.max([np.add(c, a.shape) for c, a in loaded], axis=0)
                cells = np.full(high - low, -1, np.int32)
                for c, a in loaded:
                    x, y, z = np.subtract(c, low)
                    view = cells[x:x + a.shape[0], y:y + a.shape[1], z:z + a.shape[2]]
                    np.copyto(view, a, where=a >= 0)
                yield variant["name"], java, tuple(int(v) for v in low), cells


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("bild", type=Path)
    ap.add_argument("namen", nargs="+")
    ap.add_argument("--paket", type=Path)
    ap.add_argument("--muster")
    ap.add_argument("--blick", default="-34,20")
    ap.add_argument("--breite", type=int, default=420)
    ap.add_argument("--spalten", type=int, default=4)
    ap.add_argument("--boden", action="store_true")
    ap.add_argument("--etage", type=int)
    ap.add_argument("--kamera", help="statt der Rundblicke: Auge und Blickziel x,y,z,x,y,z, mehrere mit ; getrennt (wie ein Spieler, der dort steht)")
    ap.add_argument("--schnitt", help="x oder z, dahinter der Anteil: z:0.5")
    args = ap.parse_args()
    ctx = Context(Path(tempfile.mkdtemp(prefix="kaw_schau_")))
    painter = Painter(ctx)
    found = from_pack(ctx, args.paket, args.namen) if args.paket else from_samples(ctx, args.muster, args.namen)
    w, h, pictures = args.breite, args.breite * 3 // 4, []
    for name, java, origin, cells in found:
        if args.boden:
            java = [*java, "minecraft:grass_block[snowy=false]"]
            wide = np.full((cells.shape[0] + 6, max(cells.shape[1], -origin[1]), cells.shape[2] + 6), -1, np.int32)
            wide[3:-3, :cells.shape[1], 3:-3] = cells
            origin, cells = (origin[0] - 3, origin[1], origin[2] - 3), wide
            if origin[1] <= -1:
                layer = cells[:, -1 - origin[1], :]
                layer[layer < 0] = len(java) - 1
        if args.etage is not None:
            cells = cells[:, :max(1, args.etage - origin[1])]
        if args.schnitt:
            axis, _, part = args.schnitt.partition(":")
            axis, cells = "xyz".index(axis), cells.copy()
            cells[tuple(slice(0, int(cells.shape[axis] * float(part or 0.5))) if i == axis else slice(None) for i in range(3))] = -1
        box = [*origin, *(o + s - 1 for o, s in zip(origin, cells.shape))]
        scene = painter.scene(java, box, cells)
        for view in (args.kamera or args.blick).split(";"):
            numbers = [float(v) for v in view.split(",")]
            image = scene.inside(numbers, w, h) if args.kamera else scene.around(*numbers, w, h)
            draw = ImageDraw.Draw(image)
            draw.rectangle((0, 0, 7 * len(name) + 6, 13), fill=(0, 0, 0))
            draw.text((3, 1), name, fill=(255, 230, 90))
            pictures.append(image)
    if not pictures:
        sys.exit("nichts gefunden")
    columns = min(args.spalten, len(pictures))
    sheet = Image.new("RGB", (w * columns, h * math.ceil(len(pictures) / columns)), (20, 20, 24))
    for i, image in enumerate(pictures):
        sheet.paste(image, (i % columns * w, i // columns * h))
    sheet.save(args.bild, quality=88)
    print(args.bild, sheet.size, len(pictures), "Bilder")


if __name__ == "__main__":
    main()
