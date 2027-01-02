#!/usr/bin/env python3
"""
Erzeugt die Texturen des Priesters (3.6.3; 128x64, Schema der Dorfbewohner, Modell client/model/CitizenModel.java mit Kutte): eine lange
schwarze Soutane bis zu den Füßen mit einer Reihe kleiner Knöpfe, ein weißer Kragen, eine violette Stola mit goldenen Fransen (ohne
Zeichen darauf), ein Kordelgürtel aus hellem Hanf. Drei Gesichter: ein alter Priester mit grauem Vollbart, ein junger Priester und eine
Priesterin (lange Haare, dazu eine schwarze Gugel mit weißem Saum).

Schreibt nur die eigenen Dateien: textures/entity/priest/priest_<n>.png.

Aufruf (aus dem Projektordner):
    python3 tools/priest_textures.py            # schreibt die drei Texturen
    python3 tools/priest_textures.py --preview  # zusätzlich eine Vorschau (Vorder- und Rückansicht)
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import generate_soldiers as gs  # noqa: E402
import generate_villagers as gv  # noqa: E402
from generate_citizens import WHITE, arms, belt, dress_legs, skirt_flaps, torso  # noqa: E402
from generate_soldiers import cloth, pal  # noqa: E402
from pixelart import hexc  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent
TEX = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "textures" / "entity" / "priest"
SCRATCH = Path("/tmp/claude-0/-home-claude/50786bb5-6cc3-5907-a25e-13bee43305bb/scratchpad")

CASSOCK = pal("#0b0a0e", "#141219", "#1d1a23", "#28242f", "#37323f")
STOLE = pal("#2a0f3a", "#3e1856", "#552472", "#6e348e", "#8c4cac")
HEMP = pal("#6a5a3c", "#8c7a54", "#ad9a6e", "#c9b88a", "#e0d2a6")
FRINGE = hexc("#d8b04a")

# Gesichter: (Hautton, Haare, Augen, Gesicht)
LOOKS = [("light", "gray", "gray", "fullbeard"), ("medium", "brown", "brown", "plain"), ("light", "chestnut", "green", "woman")]


def priest(look, feminine: bool) -> gs.Skin:
    s, skin, hair = gv.base(look, feminine)
    if feminine:
        # die Priesterin: eine schwarze Gugel mit weißem Saum über den Schultern
        gv.hood(s, CASSOCK, lining=WHITE[4], seed="phood")
    robe = cloth(CASSOCK, 3, "probe", folds=(1, 6))

    def front(x, y, w, h):
        # der weiße Kragen, darunter eine Reihe kleiner Knöpfe
        if y == 0 and 2 <= x <= 5:
            return WHITE[4]
        if y == 1 and 3 <= x <= 4:
            return WHITE[3]
        if x == 4 and 2 <= y <= 11 and y % 2 == 0:
            return CASSOCK[4]
        return robe(x, y, w, h)
    torso(s, front, cloth(CASSOCK, 3, "probeb", folds=(3,)), cloth(CASSOCK, 3, "probes"), top=CASSOCK[3])
    # der Kordelgürtel (nur auf der Soutane – die Stola liegt darüber)
    belt(s, 8, ramp=HEMP, buckle=HEMP, parts=("body",))
    # die Stola: zwei Bahnen vom Nacken bis über den Gürtel, unten goldene Fransen; hinten um den Nacken
    x0, y0, w, h = gs.face_rect("jacket", "front")
    for y in range(h):
        for x in (1, 2, 5, 6):
            if y == h - 1:
                s.set(x0 + x, y0 + y, FRINGE if x in (1, 6) or y % 2 == 0 else None)
                continue
            edge = x in (1, 6)
            s.set(x0 + x, y0 + y, STOLE[2] if edge else STOLE[3] if (x + y) % 4 else STOLE[4])
    x0, y0, w, h = gs.face_rect("jacket", "back")
    for x in range(1, w - 1):
        s.set(x0 + x, y0, STOLE[2])
        s.set(x0 + x, y0 + 1, STOLE[1] if x in (1, w - 2) else STOLE[2])
    # das Ende der Kordel hängt vorn herab
    x0, y0, w, h = gs.face_rect("body", "front")
    for dy, c in ((9, HEMP[3]), (10, HEMP[2]), (11, HEMP[4])):
        s.set(x0 + 5, y0 + dy, c)
    arms(s, cloth(CASSOCK, 3, "psleeve", folds=(1,)), 11, skin, cuff=CASSOCK[1])
    skirt_flaps(s, CASSOCK, "pskirt" + look[0], hem=CASSOCK[1])
    dress_legs(s, CASSOCK, gv.BLACK_BOOTS, "pdress")
    return s


def all_skins() -> dict[str, Image.Image]:
    return {f"priest_{i + 1}": priest(look, i == len(LOOKS) - 1).img for i, look in enumerate(LOOKS)}


def main():
    skins = all_skins()
    TEX.mkdir(parents=True, exist_ok=True)
    for key, img in skins.items():
        img.save(TEX / f"{key}.png")
    print(f"{len(skins)} Priester-Texturen geschrieben")
    if "--preview" in sys.argv:
        scale = 8
        keys = list(skins)
        sheet = Image.new("RGBA", (len(keys) * 36 * scale, 34 * scale), (90, 110, 130, 255))
        for i, key in enumerate(keys):
            for j, back in enumerate((False, True)):
                v = gs.front_view(skins[key], back).resize((16 * scale, 32 * scale), Image.NEAREST)
                sheet.alpha_composite(v, (i * 36 * scale + j * 17 * scale, 4))
        out = SCRATCH / "priest_preview.png"
        sheet.save(out)
        print("Vorschau:", out)


if __name__ == "__main__":
    main()
