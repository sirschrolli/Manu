"""
tischtuch.py – die Tischdecke in sechzehn Farben (Vorschau 10): Leinen mit Webmuster, Falten und einer gestickten Borte. Oben liegt sie hauchdünn auf der Platte, an den
freien Kanten hängt sie in Falten herab, an den Ecken fällt sie über.

    tischtuch.py setzen          schreibt Texturen und Modelle (models/block/kitchen/table_cloth_*.json)
    tischtuch.py schau AUS.png
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
from form import rauschen  # noqa: E402

MOD = Path(__file__).resolve().parent.parent.parent / "src/main/resources/assets/kingdomsatwar"
FARBEN = {"white": "#eee6d6", "orange": "#c8702c", "magenta": "#a8468c", "light_blue": "#7fb0c8", "yellow": "#dcb648", "lime": "#8cb04a", "pink": "#d898a4", "gray": "#5c5a5c",
          "light_gray": "#b0aaa0", "cyan": "#3a8a8c", "purple": "#6c4490", "blue": "#3a5596", "brown": "#7a5234", "green": "#4c7040", "red": "#a83430", "black": "#2e2a30"}
KANTE = 11.0          # so tief hängt sie (Bildpunkte über dem Boden)
DICK = 0.12
D = 4                 # Texturpunkte je Bildpunkt: 64 breit


def _rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], np.float32)


def _farbe(basis, hell):
    """Hell und dunkel mit wanderndem Farbton: Schatten kühler, Lichter wärmer."""
    b = _rgb(basis)
    h = np.clip(hell, 0, 1.6)[..., None]
    schatten = b * np.array([0.60, 0.58, 0.70], np.float32)
    licht = b + (255 - b) * np.array([0.42, 0.40, 0.32], np.float32)
    return np.where(h < 1, schatten + (b - schatten) * h, b + (licht - b) * np.clip(h - 1, 0, 1) / 0.6)


def bild(name: str) -> Image.Image:
    """64 × 128: oben die Fläche (64 × 64), darunter der Behang (64 × 24) und ein Streifen für Kanten."""
    basis = FARBEN[name]
    dunkel_ = name in ("black", "gray", "blue", "purple", "brown", "green", "red", "cyan", "magenta")
    borte = _rgb("#e8c46a") if dunkel_ else _rgb("#a83c34")
    aus = np.zeros((128, 64, 4), np.float32)
    y, x = np.mgrid[0:64, 0:64].astype(np.float32)
    p = np.stack([x / D, y / D, np.zeros_like(x)], -1)
    weben = ((x.astype(int) + y.astype(int)) % 2) * 0.05 - 0.025
    # (die Falten laufen von Block zu Block ohne Naht weiter)
    falten = 0.05 * np.sin(x / 64 * 2 * np.pi * 2) + 0.04 * np.sin(y / 64 * 2 * np.pi * 3 + 1.0)
    fein = (rauschen(p, 0.9, 3) - 0.5) * 0.10
    aus[:64, :, :3] = _farbe(basis, 1.06 + weben + falten + fein)
    aus[:64, :, 3] = 255
    h = int((16 - KANTE) * D) + 1
    y, x = np.mgrid[0:h, 0:64].astype(np.float32)
    welle = np.sin(x / 64 * 2 * np.pi * 4)
    hell = 0.98 + welle * 0.30 - (y / h) * 0.10 + (((x + y).astype(int) % 2) * 0.04 - 0.02)
    c = _farbe(basis, hell)
    b = np.abs(y - (h - 5)) < 1.1
    zick = np.abs(((x + 2) % 8) - 4) + 3.2
    punkt = np.abs(y - (h - 9 - 0) + (zick - 4.4) * 0.55) < 0.75
    maske = (b | punkt)[..., None]
    c = np.where(maske, borte * np.clip(0.72 + hell * 0.30, 0.6, 1.12)[..., None], c)
    aus[64:64 + h, :, :3] = c
    aus[64:64 + h, :, 3] = 255
    # Saum: unten eine dunklere Zeile
    aus[64 + h - 1, :, :3] *= 0.78
    aus[96:104, :, :3] = _farbe(basis, np.full((8, 64), 0.8, np.float32))
    aus[96:104, :, 3] = 255
    return Image.fromarray(np.clip(aus, 0, 255).astype(np.uint8), "RGBA")


def uv(x0, y0, x1, y1):
    """Texturpunkte in die Sechzehntel des Modells (die Textur ist 64 × 128)."""
    return [round(x0 / 4, 3), round(y0 / 8, 3), round(x1 / 4, 3), round(y1 / 8, 3)]


def modelle() -> dict[str, dict]:
    """Oberseite, hängende Kante (Norden) und Ecke (Nordwest) mit der Texturvariablen #cloth."""
    o = 16 + DICK
    oben = {"elements": [{"from": [0, 16, 0], "to": [16, o, 16], "faces": {"up": {"uv": uv(0, 0, 64, 64), "texture": "#cloth"}}}]}
    h = int((16 - KANTE) * D) + 1
    el = [{"from": [0, 16, -0.9], "to": [16, o, 0], "faces": {"up": {"uv": uv(0, 0, 64, 4), "texture": "#cloth"}}}]
    # acht Falten: abwechselnd vorn und hinten
    for i in range(16):
        w = np.sin((i + 0.5) / 16 * 2 * np.pi * 4)
        z = round(-0.78 - 0.28 * w, 3)
        unten = round(KANTE + (0.18 if w < 0 else -0.05), 3)
        a, b = i, i + 1
        # (Norden: von außen gesehen läuft x von rechts nach links)
        el.append({"from": [a, unten, z], "to": [b, o, -0.5], "faces": {
            "north": {"uv": uv((16 - b) * D, 64, (16 - a) * D, 64 + h), "texture": "#cloth"},
            "south": {"uv": uv(a * D, 64, b * D, 64 + h), "texture": "#cloth"},
            "west": {"uv": uv(0, 96, 2, 104), "texture": "#cloth"}, "east": {"uv": uv(0, 96, 2, 104), "texture": "#cloth"},
            "down": {"uv": uv(0, 96, 4, 98), "texture": "#cloth"}}})
    ecke = [{"from": [-0.9, 16, -0.9], "to": [0, o, 0], "faces": {"up": {"uv": uv(0, 0, 4, 4), "texture": "#cloth"}}}]
    # die Ecke fällt in einem spitzen Zipfel etwas tiefer
    for lo, breit in ((KANTE - 1.6, 0.42), (KANTE - 0.7, 0.72), (KANTE + 0.2, 0.96)):
        ecke.append({"from": [round(-0.05 - breit, 3), lo, round(-0.05 - breit, 3)], "to": [0.0, o - 0.01 * breit, 0.0], "faces": {
            s: {"uv": uv(8, 64, 12, 64 + h), "texture": "#cloth"} for s in ("north", "west")} | {"down": {"uv": uv(0, 96, 4, 98), "texture": "#cloth"},
            "south": {"uv": uv(8, 64, 12, 64 + h), "texture": "#cloth"}, "east": {"uv": uv(8, 64, 12, 64 + h), "texture": "#cloth"}}})
    return {"top": oben, "side": {"elements": el}, "corner": {"elements": ecke}}


def setzen() -> None:
    m = MOD / "models/block/kitchen"
    t = MOD / "textures/block/kitchen"
    for teil, j in modelle().items():
        (m / f"table_cloth_{teil}.json").write_text(json.dumps({"parent": "minecraft:block/block", "ambientocclusion": False, "textures": {"particle": "#cloth"}} | j, separators=(",", ":")), encoding="utf8")
    for farbe in FARBEN:
        bild(farbe).save(t / f"table_cloth_{farbe}.png", optimize=True)
        for teil in ("top", "side", "corner"):
            (m / f"table_cloth_{teil}_{farbe}.json").write_text(json.dumps({"parent": f"kingdomsatwar:block/kitchen/table_cloth_{teil}",
                                                                            "textures": {"cloth": f"kingdomsatwar:block/kitchen/table_cloth_{farbe}"}}) + "\n", encoding="utf8")
    print("Decken:", len(FARBEN))


def schau_(aus) -> None:
    """Ein Tisch mit Decke in vier Farben."""
    import schau
    import teile
    tisch = teile.bauen("oak_table")
    g = Image.new("RGB", (4 * 304, 300), (30, 26, 22))
    for i, farbe in enumerate(("white", "red", "blue", "green")):
        b = bild(farbe)
        g.paste(schau.zeige(tisch.elemente + _gedreht(), _zusammen(tisch.textur, b), groesse=(300, 296), drehung=208, neigung=28, mass=12.0, mitte=(8, 9, 8), ), (i * 304, 2))
    g.save(aus)


if __name__ == "__main__":
    if sys.argv[1] == "setzen":
        setzen()
