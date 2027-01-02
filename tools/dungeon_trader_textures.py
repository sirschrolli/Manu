#!/usr/bin/env python3
"""
Texturen des Dungeonhändlers (3.2.9), die nicht aus den großen Generatoren kommen: das Kartenzeichen eines Dungeoneingangs (8 x 8, im
Stil der Kartenzeichen von Minecraft – dunkler Umriss, wenige Töne): ein steinerner Torbogen, oben links hell, rechts im Schatten, darin
der violette Schlund mit hellen Schlieren.

(Die Häute des Händlers macht tools/generate_villagers.py, sein Spawn-Ei tools/items_eggs.py.)

Aufruf (aus dem Projektordner):  python3 tools/dungeon_trader_textures.py [--preview]
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
TEXTURES = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures"
SCRATCH = Path("/tmp/claude-0/-home-claude/50786bb5-6cc3-5907-a25e-13bee43305bb/scratchpad")

GATE = [
    "..KKKK..",
    ".KSSSSK.",
    "KSSppSsK",
    "KSPpppsK",
    "KSpPpPsK",
    "KSppPpsK",
    "KspppPsK",
    "KKKKKKKK",
]
COLORS = {
    "K": (26, 20, 32, 255),        # Umriss
    "S": (184, 180, 172, 255),     # Stein im Licht
    "s": (118, 114, 108, 255),     # Stein im Schatten
    "p": (74, 30, 122, 255),       # Schlund, tief
    "P": (184, 132, 255, 255),     # Schlund, Schlieren
}


def gate() -> Image.Image:
    img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    for y, row in enumerate(GATE):
        for x, c in enumerate(row):
            if c in COLORS:
                img.putpixel((x, y), COLORS[c])
    return img


def main() -> None:
    target = TEXTURES / "map" / "decorations" / "dungeon_gate.png"
    target.parent.mkdir(parents=True, exist_ok=True)
    icon = gate()
    icon.save(target)
    print("geschrieben:", target)
    if "--preview" in sys.argv:
        sheet = Image.new("RGBA", (8 * 16 + 32, 8 * 16 + 32), (200, 180, 140, 255))
        sheet.alpha_composite(icon.resize((128, 128), Image.NEAREST), (16, 16))
        sheet.save(SCRATCH / "dungeon_gate_icon.png")
        print("Vorschau:", SCRATCH / "dungeon_gate_icon.png")


if __name__ == "__main__":
    main()
