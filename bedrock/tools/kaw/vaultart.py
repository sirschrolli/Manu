"""Gemalter Himmel über Feenreich, Schattenwelt und Leere (gezeigt von bp/scripts/ambience/vault.js).

In Java steht in diesen Welten die Zeit still: Im Feenreich hängt die Sonne für immer knapp über dem Horizont, gegenüber der volle Mond; über der Schattenwelt
stehen Mond und Sterne, über der Leere nur Sterne (dimension_type: sun_angle, moon_angle, star_brightness). Auf Bedrock läuft dort die Tageszeit der Oberwelt mit.
Darum hängen Sonne, Mond, Sterne – und über der Leere eine Milchstraße – als Leuchtbilder am Himmel, zu jeder Stunde an derselben Stelle wie in Java."""
import json

import numpy as np
from PIL import Image

from .common import BEDROCK

CELL, COLUMNS = 512, 4
SUN, GLOW, MOON, STARS, FEW, BAND, MIST = 0, 1, 2, (3, 4, 5), 6, (8, 9), (10, 11)


def _grid():
    y, x = np.mgrid[0:CELL, 0:CELL]
    return (x + 0.5) / CELL * 2 - 1, (y + 0.5) / CELL * 2 - 1


def _cell(rgb, light) -> np.ndarray:
    light = np.clip(light, 0, 1)
    return np.dstack([np.broadcast_to(np.asarray(c, float), light.shape) * light for c in rgb])


def _disc(kind: str) -> np.ndarray:
    """Sonne und Mond: ein Quadrat aus groben Bildpunkten wie im Spiel, darum ein weicher Hof."""
    x, y = _grid()
    r, box = np.hypot(x, y), np.maximum(np.abs(x), np.abs(y))
    if kind == "sun":
        face = _cell((1, 0.93, 0.72), (box < 0.25) * 1.0) + _cell((1, 0.66, 0.3), ((box >= 0.25) & (box < 0.29)) * 0.75)
        return face + _cell((1, 0.52, 0.24), np.exp(-(r / 0.36) ** 2) * 0.42 * (box >= 0.25)) + _cell((1, 0.4, 0.3), np.clip(1 - r, 0, 1) ** 2 * 0.3)
    dice = np.random.default_rng(5)
    rough = np.kron(dice.uniform(0.78, 1, (8, 8)), np.ones((CELL // 8 // 4 * 1, CELL // 8 // 4 * 1)))
    face = np.zeros((CELL, CELL))
    size = rough.shape[0]
    start = (CELL - size) // 2
    for cx, cy, w in ((1, 1, 2), (4, 2, 1), (5, 5, 2), (2, 5, 1), (6, 1, 1)):
        step = size // 8
        rough[cy * step:(cy + w) * step, cx * step:(cx + w) * step] *= 0.7
    face[start:start + size, start:start + size] = rough
    return _cell((0.95, 0.94, 1), face) + _cell((0.62, 0.6, 1), np.exp(-(r / 0.42) ** 2) * 0.24 * (face == 0)) + _cell((0.55, 0.5, 1), np.clip(1 - r, 0, 1) ** 2 * 0.14)


def _stars(seed: int, many: int, band: bool = False) -> np.ndarray:
    """Sterne: kleine Quadrate, wenige große; bei einem Band dicht um die Mittellinie. Am Rand des Bilds hören sie auf."""
    dice, out = np.random.default_rng(seed), np.zeros((CELL, CELL, 3))
    tones = np.array([(1, 1, 1), (0.8, 0.86, 1), (1, 0.9, 0.78), (0.86, 0.76, 1)])
    for _ in range(many):
        x, y = dice.uniform(8, CELL - 8), (dice.normal(CELL / 2, CELL * 0.11) if band else dice.uniform(8, CELL - 8))
        if not 8 <= y < CELL - 8:
            continue
        size, light = dice.choice([1, 2, 2, 3], p=[0.45, 0.3, 0.19, 0.06]), dice.uniform(0.35, 1) ** 1.5
        a, b = int(x), int(y)
        out[b:b + size, a:a + size] = np.maximum(out[b:b + size, a:a + size], tones[dice.integers(4)] * light)
    return out


def _noise(seed: int, octaves: int = 5) -> np.ndarray:
    dice, out = np.random.default_rng(seed), np.zeros((CELL, CELL))
    for k in range(octaves):
        n = 3 * 2 ** k + 1
        raw = Image.fromarray(dice.uniform(0, 255, (n, n)).astype(np.uint8)).resize((CELL, CELL), Image.BICUBIC)
        out += np.asarray(raw, float) / 255 * 0.5 ** k
    out -= out.min()
    return out / out.max()


def _sheet() -> Image.Image:
    x, y = _grid()
    sheet = np.zeros((CELL * 3, CELL * COLUMNS, 3))

    def put(cell, picture):
        a, b = cell // COLUMNS * CELL, cell % COLUMNS * CELL
        sheet[a:a + CELL, b:b + CELL] = picture
    put(SUN, _disc("sun"))
    put(GLOW, _cell((1, 0.5, 0.3), np.exp(-(x / 0.5) ** 2 - (y / 0.36) ** 2) * 0.62))
    put(MOON, _disc("moon"))
    for i, cell in enumerate(STARS):
        put(cell, _stars(20 + i, 160))
    put(FEW, _stars(31, 58))
    edge = np.clip(1.25 - np.abs(x) * 1.25, 0, 1)
    for i, cell in enumerate(BAND):
        haze = np.exp(-(y / 0.26) ** 2) * _noise(40 + i) ** 1.6 * edge
        dust = 1 - 0.75 * np.exp(-((y - 0.05 + 0.07 * np.sin(x * 5 + i)) / 0.07) ** 2) * _noise(50 + i)
        put(cell, _cell((0.62, 0.5, 1), haze * dust * 0.72) + _stars(60 + i, 620, band=True) * edge[..., None])
    for i, cell in enumerate(MIST):
        soft = np.clip(1 - np.hypot(x, y), 0, 1) ** 1.4 * _noise(70 + i) ** 1.3
        put(cell, _cell((0.55, 0.32, 0.95) if i else (0.2, 0.5, 0.9), soft * 0.5))
    return Image.fromarray((np.clip(sheet, 0, 1) * 255).astype(np.uint8), "RGB")


def _strewn(seed: int, many: int, size, light, cells, tone=(1, 1, 1), low: int = 82) -> list:
    """Sternfelder gleichmäßig über den Himmel (wenige große statt vieler kleiner: Jedes ist viermal je Sekunde eine Nachricht an das Gerät): [Gier, Winkel vom Zenit, Drehung, halbe Breite, halbe Höhe, Feld, Helligkeit, Funkeln, Takt, Phase, r, g, b]"""
    dice, rows = np.random.default_rng(seed), []
    for i in range(many):
        zenith = np.degrees(np.arccos(1 - (i + 0.5) / many * (1 - np.cos(np.radians(low)))))
        rows.append([round((i * 137.5 + dice.uniform(-12, 12)) % 360, 1), round(float(zenith), 1), round(float(dice.uniform(0, 360)), 1), size, size, int(cells[i % len(cells)]),
                     round(float(light * dice.uniform(0.8, 1)), 2), 0.35, round(float(dice.uniform(0.5, 1.4)), 2), round(float(dice.uniform(0, 6)), 2), *tone])
    return rows


def _still(yaw, zenith, roll, wide, high, cell, light, tone=(1, 1, 1), breath=0.06) -> list:
    return [yaw, zenith, roll, wide, high, cell, light, breath, 0.35, 0.0, *tone]


#: Welt -> Bilder am Himmel (Westen ist Gier 90, Osten 270)
SKIES = {
    "fae": [_still(90, 88, 0, 120, 44, GLOW, 0.9), _still(48, 89, 0, 80, 26, GLOW, 0.5, (1, 0.8, 0.95)), _still(132, 89, 0, 80, 26, GLOW, 0.5, (1, 0.8, 0.95)), _still(90, 83, 0, 34, 34, SUN, 1.0),
            _still(270, 55, 0, 26, 26, MOON, 0.8, (1, 0.92, 0.95)), *_strewn(1, 4, 62, 0.45, (FEW,), (1, 0.92, 0.96), 52)],
    "shadow": [_still(270, 60, 0, 34, 34, MOON, 1.0, (0.86, 0.84, 1)), *_strewn(2, 6, 62, 0.95, STARS, (0.9, 0.88, 1), 70), _still(20, 58, 24, 90, 46, MIST[1], 0.6)],
    "void": [*_strewn(3, 7, 64, 1.0, STARS, low=74), *[_still(yaw, zenith, roll, 78, 46, BAND[i % 2], 1.0, breath=0.1) for i, (yaw, zenith, roll) in
                                                       enumerate(((300, 74, -34), (322, 40, -44), (90, 14, -60), (112, 52, 40), (130, 80, 32)))],
             _still(200, 50, 0, 60, 60, MIST[0], 0.7, breath=0.2), _still(20, 62, 0, 70, 60, MIST[1], 0.7, breath=0.2)],
}


def run(ctx) -> dict:
    """Malt das Blatt, schreibt das Teilchen und gibt die Tafeln für scripts/data/vaults.js zurück."""
    target = ctx.rp / "textures/kaw/particle/vault_lands.png"
    target.parent.mkdir(parents=True, exist_ok=True)
    ctx._make_room(target)
    target.unlink(missing_ok=True)
    _sheet().save(target, optimize=True)
    like = json.loads((BEDROCK / "rp/particles/vault_abyss.particle.json").read_text(encoding="utf-8"))      # (von Hand geschrieben: Ins Paket kommt es erst ganz zuletzt)
    effect = like["particle_effect"]
    effect["description"]["identifier"] = "kingdomsatwar:vault_lands"
    effect["description"]["basic_render_parameters"]["texture"] = "textures/kaw/particle/vault_lands"
    effect["components"]["minecraft:particle_appearance_billboard"]["uv"].update(texture_width=COLUMNS, texture_height=3)
    ctx.write("rp", "particles/vault_lands.particle.json", like)
    return {name: {"columns": COLUMNS, "sheet": "lands", "pictures": rows} for name, rows in SKIES.items()}
