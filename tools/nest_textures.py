#!/usr/bin/env python3
"""
Das Spinnennest (3.3.4), selbst gezeichnet:

* block/silk_block – gepresste Spinnenseide: elfenbeingraue Lagen, über die feine Fäden in vielen Richtungen laufen; dazwischen
  dunklere Spalten, wo eine Lage über der anderen liegt. Kachelbar über die Kanten (Wände und Decken der Seidengrotte).
* block/nest/spider_egg – die Eier: ein Bild mit drei Eiergrößen (3, 4 und 5 Pixel), jedes rund schattiert, oben links ein Glanz,
  darin ein dunkler Keim; dazu die offene Schale (für das geschlüpfte Gelege) und die Schalenwand mit gezacktem Rand.
* block/nest/egg_silk – das Gespinst unter dem Gelege: Fäden auf leerem Grund, vom Gelege nach außen gespannt.
* block/nest/egg_silk_torn – dasselbe zerrissen (geschlüpft).
* block/nest/cocoon – der Kokon: Seide in schrägen Wicklungen, jede Wicklung gewölbt (oben hell, unten im Schatten).
* block/nest/cocoon_lying – dasselbe um 90 Grad gedreht (für den liegenden Kokon laufen die Wicklungen quer).

Aufruf (aus dem Projektordner):  python3 tools/write_textures.py nest_textures
Vorschau:                        python3 tools/nest_textures.py VORSCHAU.png
"""
from __future__ import annotations

import math
import random
import sys

import numpy as np
from PIL import Image

N = 16

SILK_RAMP = [(0.0, (92, 88, 82)), (0.22, (138, 134, 124)), (0.45, (186, 182, 170)), (0.65, (212, 208, 196)), (0.82, (230, 227, 216)),
             (1.0, (247, 245, 236))]
COCOON_RAMP = [(0.0, (70, 62, 50)), (0.22, (128, 118, 96)), (0.45, (190, 182, 156)), (0.65, (222, 216, 192)), (0.82, (238, 234, 216)),
               (1.0, (252, 250, 240))]
EGG_RAMP = [(0.0, (96, 90, 62)), (0.3, (156, 150, 112)), (0.55, (204, 198, 154)), (0.75, (226, 222, 184)), (0.9, (242, 239, 210)),
            (1.0, (255, 253, 236))]
GERM = (66, 58, 46)
GERM_HALO = (150, 142, 104)
SHELL_INSIDE = [(0.0, (40, 36, 28)), (0.5, (78, 70, 50)), (1.0, (120, 110, 80))]


def _ramp(heat: np.ndarray, ramp) -> np.ndarray:
    xs = [p[0] for p in ramp]
    return np.stack([np.interp(heat, xs, [c[1][j] for c in ramp]) for j in range(3)], -1)


def _image(rgb: np.ndarray, alpha: np.ndarray | None = None) -> Image.Image:
    h, w = rgb.shape[:2]
    a = np.full((h, w, 1), 255.0) if alpha is None else alpha[..., None] * 255.0
    return Image.fromarray(np.clip(np.concatenate([rgb, a], -1), 0, 255).astype(np.uint8), "RGBA")


def _torus_line(xx: np.ndarray, yy: np.ndarray, a: int, b: int, c: float, wobble: float = 0.0, freq: int = 1,
                phase: float = 0.0) -> np.ndarray:
    """Abstand (Pixel) jedes Punkts zur nächsten Linie der Schar mit Richtung (a, b) – auf dem Torus, also kachelbar."""
    length = math.hypot(a, b)
    along = (a * xx + b * yy) / N
    value = (-b * xx + a * yy) - c + wobble * np.sin(2 * math.pi * freq * along + phase)
    period = N  # (-b*x + a*y) wiederholt sich nach N in beide Richtungen
    d = (value + period / 2) % period - period / 2
    return np.abs(d) / length


# =============================================================================
# Seidenblock
# =============================================================================

def silk_block() -> Image.Image:
    rnd = random.Random(3304)
    yy, xx = np.mgrid[0:N, 0:N].astype(float) + 0.5
    # die Lagen: eine weiche, kachelbare Schwankung
    layer = (0.5 + 0.18 * np.sin(2 * math.pi * (xx + 0.6 * yy) / N + 0.7) + 0.12 * np.sin(2 * math.pi * (2 * yy - xx) / N + 2.1)
             + 0.08 * np.sin(2 * math.pi * (xx + 3 * yy) / N + 4.0))
    heat = 0.54 + 0.08 * (layer - 0.5)
    # Spalten zwischen den Lagen
    for (a, b, c, wob) in ((1, 1, 3.0, 1.2), (2, -1, 9.0, 1.6)):
        d = _torus_line(xx, yy, a, b, c, wobble=wob, freq=1, phase=rnd.random() * 6.28)
        heat -= 0.3 * np.clip(1.0 - d / 0.75, 0, 1)
    # die Fäden: viele Richtungen, leicht durchhängend, hell
    strands = ((1, 0, 2.5), (1, 0, 11.0), (0, 1, 6.0), (1, 2, 4.0), (2, 1, 13.0), (1, -1, 7.5), (1, -2, 1.0), (3, 1, 9.0))
    for (a, b, c) in strands:
        d = _torus_line(xx, yy, a, b, c, wobble=0.7, freq=1, phase=rnd.random() * 6.28)
        heat += 0.3 * np.clip(1.0 - d / 0.45, 0, 1)
    # Glanzpunkte, wo Fäden sich kreuzen (dort ist die Summe am größten)
    heat = np.clip(heat, 0, 1)
    grain = np.array([[rnd.random() for _ in range(N)] for _ in range(N)])
    heat += np.where(grain > 0.95, 0.05, np.where(grain < 0.04, -0.05, 0.0))
    return _image(_ramp(np.clip(heat, 0, 1), SILK_RAMP))


# =============================================================================
# Eier
# =============================================================================

def _egg_tile(size: int, germ: tuple[int, int] | None, seed: int) -> tuple[np.ndarray, np.ndarray]:
    """Eine Eierseite size × size: rund schattiert (die Ecken liegen schon auf der Rundung), oben links ein Glanz, ein dunkler Keim."""
    rnd = random.Random(seed)
    yy, xx = np.mgrid[0:size, 0:size].astype(float) + 0.5
    c = size / 2
    r = np.hypot((xx - c) / c, (yy - c) / c)              # 0 Mitte, ~1.41 Ecken
    light = 0.82 - 0.36 * np.clip(r - 0.2, 0, 1.3) - 0.08 * ((xx + yy) / size - 1.0)
    heat = np.clip(light, 0, 1)
    rgb = _ramp(heat, EGG_RAMP)
    # Glanz
    hx, hy = max(0, int(c - 0.9 - (0.3 if size > 4 else 0.6))), max(0, int(c - 0.9 - (0.3 if size > 4 else 0.6)))
    rgb[hy, hx] = EGG_RAMP[-1][1]
    if germ is not None:
        gx, gy = germ
        rgb[gy, gx] = GERM
        for (dx, dy) in ((1, 0), (0, 1), (-1, 0), (0, -1)):
            x, y = gx + dx, gy + dy
            if 0 <= x < size and 0 <= y < size and (x, y) != (hx, hy) and rnd.random() < 0.75:
                rgb[y, x] = 0.55 * rgb[y, x] + 0.45 * np.array(GERM_HALO)
    return rgb, np.ones((size, size))


def _open_shell(size: int) -> tuple[np.ndarray, np.ndarray]:
    """Die offene Schale von oben: ein heller, gezackter Rand, innen dunkel und feucht."""
    yy, xx = np.mgrid[0:size, 0:size].astype(float) + 0.5
    c = size / 2
    r = np.hypot((xx - c) / c, (yy - c) / c)
    inside = r < 0.78
    heat_in = np.clip(0.2 + 0.5 * r + 0.15 * ((xx - yy) / size), 0, 1)
    rgb = np.where(inside[..., None], _ramp(heat_in, SHELL_INSIDE), _ramp(np.clip(0.75 - 0.2 * (r - 0.78), 0, 1), EGG_RAMP))
    return rgb, np.ones((size, size))


def _shell_wall(size: int, seed: int) -> tuple[np.ndarray, np.ndarray]:
    """Die Schalenwand des geschlüpften Eis: wie die Eierseite, doch der obere Rand gezackt (dort durchsichtig)."""
    rnd = random.Random(seed)
    rgb, alpha = _egg_tile(size, None, seed)
    for x in range(size):
        if rnd.random() < 0.5:
            alpha[0, x] = 0.0
        else:
            rgb[0, x] = 0.8 * rgb[0, x] + 0.2 * np.array(EGG_RAMP[-1][1])
    return rgb, alpha


# Die Lage der Kacheln im Eierbild (x, y, Größe) – die Modelle (NestModels) greifen genau diese Ausschnitte.
EGG_TILES = {
    "egg3": (0, 0, 3), "egg3b": (3, 0, 3), "egg4": (6, 0, 4), "egg4b": (10, 0, 4),
    "egg5": (0, 4, 5), "egg5b": (5, 4, 5), "wall5": (10, 4, 5),
    "open5": (0, 9, 5), "open4": (5, 9, 4), "wall4": (9, 9, 4), "open3": (13, 9, 3), "wall3": (13, 12, 3),
}


def spider_egg() -> Image.Image:
    rgb = np.zeros((N, N, 3))
    alpha = np.zeros((N, N))

    def paste(key: str, tile: tuple[np.ndarray, np.ndarray]) -> None:
        x, y, size = EGG_TILES[key]
        t_rgb, t_alpha = tile
        rgb[y:y + size, x:x + size] = t_rgb
        alpha[y:y + size, x:x + size] = t_alpha

    paste("egg3", _egg_tile(3, (2, 2), 1))
    paste("egg3b", _egg_tile(3, (1, 2), 2))
    paste("egg4", _egg_tile(4, (2, 2), 3))
    paste("egg4b", _egg_tile(4, (1, 3), 4))
    paste("egg5", _egg_tile(5, (3, 3), 5))
    paste("egg5b", _egg_tile(5, (2, 3), 6))
    paste("open3", _open_shell(3))
    paste("open4", _open_shell(4))
    paste("open5", _open_shell(5))
    paste("wall3", _shell_wall(3, 7))
    paste("wall4", _shell_wall(4, 8))
    paste("wall5", _shell_wall(5, 9))
    # der Rest bleibt eine ruhige Eierfläche (für das Partikelbild und kleine Splitter)
    rest = alpha < 0.5
    fill = _ramp(np.full((N, N), 0.62), EGG_RAMP)
    rgb = np.where(rest[..., None], fill, rgb)
    alpha = np.where(rest, 1.0, alpha)
    return _image(rgb, alpha)


def _web(torn: bool) -> Image.Image:
    """Ein wirres Deckennetz unter dem Gelege: Haltefäden von der Mitte schräg nach außen, dazwischen Querfäden, die sie
    verbinden – unregelmäßig wie bei einer echten Spinne. Zerrissen fehlen Haltefäden, und die Querfäden hängen in Stücken."""
    rnd = random.Random(3313)                     # dasselbe Netz – zerrissen nur mit Lücken
    tear = random.Random(3314)
    rgb = np.zeros((N, N, 3))
    alpha = np.zeros((N, N))
    color_hi = np.array((238, 236, 226))
    color_lo = np.array((182, 178, 166))
    c = 7.5
    count = 7
    angles = [2 * math.pi * k / count + 0.4 * (rnd.random() - 0.5) for k in range(count)]
    lines: list[tuple[float, float, float, float, bool]] = []
    for k, ang in enumerate(angles):
        r0, r1 = rnd.uniform(1.0, 2.0), rnd.uniform(9.5, 11.5)
        lines.append((c + math.cos(ang) * r0, c + math.sin(ang) * r0, c + math.cos(ang) * r1, c + math.sin(ang) * r1, True))
    for k, ang in enumerate(angles):
        nxt = angles[(k + 1) % count]
        ra, rb = rnd.uniform(4.0, 6.4), rnd.uniform(4.0, 6.4)
        lines.append((c + math.cos(ang) * ra, c + math.sin(ang) * ra, c + math.cos(nxt) * rb, c + math.sin(nxt) * rb, False))
    for (x0, y0, x1, y1, anchor) in lines:
        if torn and tear.random() < (0.3 if anchor else 0.45):
            continue
        # eine dünne Linie: ein Pixel je Schritt längs der Hauptachse
        steps = max(1, int(round(max(abs(x1 - x0), abs(y1 - y0)))))
        cut_from, cut_to = (tear.uniform(0.2, 0.5), tear.uniform(0.6, 0.9)) if torn else (2.0, 2.0)
        for i in range(steps + 1):
            t = i / steps
            if cut_from < t < cut_to:
                continue
            x, y = int(math.floor(x0 + (x1 - x0) * t)), int(math.floor(y0 + (y1 - y0) * t))
            if 0 <= x < N and 0 <= y < N:
                rgb[y, x] = color_hi if anchor else color_lo
                alpha[y, x] = 1.0
    return _image(rgb, alpha)


# =============================================================================
# Kokon
# =============================================================================

def cocoon() -> Image.Image:
    """Wicklungen: schräge Bänder (alle 4 Pixel eins, leicht wellig), jedes oben hell und unten im Schatten; dazwischen dunkle Fugen
    und ein paar lose Fäden quer darüber. Kachelbar."""
    rnd = random.Random(3324)
    yy, xx = np.mgrid[0:N, 0:N].astype(float) + 0.5
    # Lage im Band: 0 oben, 1 unten (Bänder mit Steigung 1/4: über 16 Pixel 4 Pixel – kachelbar)
    v = (yy + xx / 4 + 0.6 * np.sin(2 * math.pi * xx / N * 2 + 1.0)) % 4 / 4
    bulge = np.sin(math.pi * v)                       # gewölbt
    heat = 0.42 + 0.52 * bulge - 0.16 * v             # oben heller
    heat -= 0.42 * np.clip(1 - bulge / 0.35, 0, 1)   # die Fugen (tief im Schatten)
    # lose Fäden
    for (a, b, cc) in ((1, -2, 5.0), (2, -1, 12.0)):
        d = _torus_line(xx, yy, a, b, cc, wobble=0.5, freq=1, phase=rnd.random() * 6.28)
        heat += 0.16 * np.clip(1 - d / 0.5, 0, 1)
    grain = np.array([[rnd.random() for _ in range(N)] for _ in range(N)])
    heat += np.where(grain > 0.92, 0.06, np.where(grain < 0.07, -0.06, 0.0))
    return _image(_ramp(np.clip(heat, 0, 1), COCOON_RAMP))


def build(put) -> None:
    put("block/silk_block", silk_block())
    put("block/nest/spider_egg", spider_egg())
    put("block/nest/egg_silk", _web(False))
    put("block/nest/egg_silk_torn", _web(True))
    standing = cocoon()
    put("block/nest/cocoon", standing)
    put("block/nest/cocoon_lying", standing.transpose(Image.Transpose.ROTATE_90))


if __name__ == "__main__":
    images = [silk_block(), spider_egg(), _web(False), _web(True), cocoon()]
    out = sys.argv[1] if len(sys.argv) > 1 else "nest.png"
    scale = 10
    sheet = Image.new("RGBA", (len(images) * (N * 2 * scale + 10), N * 2 * scale), (60, 60, 70, 255))
    for i, img in enumerate(images):
        tile = Image.new("RGBA", (N * 2, N * 2), (90, 90, 96, 255))
        for ty in range(2):
            for tx in range(2):
                tile.alpha_composite(img, (tx * N, ty * N))
        sheet.paste(tile.resize((N * 2 * scale, N * 2 * scale), Image.NEAREST), (i * (N * 2 * scale + 10), 0))
    sheet.save(out)
