"""Bilder und Teilchen für die Künste der Bosse: Warnkreise, Wellen, Strahlen, Wirbel, Säulen, Splitter (bp/scripts/boss/core/fx.js spielt sie ab).

Sieben Teilchen (kingdomsatwar:boss_…), jedes auch leuchtend (…_glow), drei Zeichen, die auf jedem Boden zu sehen sind (boss_sign, boss_path,
boss_beam), dazu Siegel und Pfeil der Himmelswacht (wacht_…). Alles, was sie zeigen sollen, bekommen sie als Molang-Werte vom Script: Farbe, Bild,
Anzahl, Größe, Dauer, Form. Ein Aufruf zeichnet so eine ganze Welle oder einen ganzen Wirbel – das hält ein Handy aus. Vier Bilder: boss_small
(16 Punkte, je Reihe acht Schritte eines Funkens), boss_shapes (128 Punkte, 4 × 4: Kreise am Boden und Stehendes), boss_signs (128 Punkte, 4 × 2:
Ansagen) und boss_watch (Himmelswacht)."""
import numpy as np
from PIL import Image

from .common import MOD

#: Reihen von boss_small (in dieser Reihenfolge auch in boss/core/fx.js: SPRITES)
SPRITES = ["flame", "frost", "spark", "spore", "dust", "water", "shadow", "smoke", "fire", "glow", "cloud", "leaf", "snow", "star", "drop", "pixel", "lick", "crumb", "soul", "splash", "bubble", "gust", "ember"]
#: Felder von boss_shapes (in boss/core/fx.js: SHAPES)
SHAPES = ["ring", "fill", "glow", "swirl", "wave", "cracks", "circle", "disk", "pillar", "bolt", "bolt2", "spike", "crystal", "vine", "fist", "coral"]
JAVA = {"flame": "boss_flame", "frost": "boss_frost", "spark": "boss_spark", "spore": "boss_spore", "dust": "boss_dust", "water": "boss_water", "shadow": "boss_shadow", "smoke": "vent_smoke"}


def _grid(n):
    c = (np.arange(n) + 0.5) / n * 2 - 1
    return np.meshgrid(c, c)


def _soft(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def _white(alpha, shade=None):
    out = np.zeros((*alpha.shape, 4), np.float32)
    out[..., :3] = 1.0 if shade is None else shade[..., None]
    out[..., 3] = np.clip(alpha, 0, 1)
    return out


def _image(array) -> Image.Image:
    return Image.fromarray((np.clip(array, 0, 1) * 255 + 0.5).astype(np.uint8), "RGBA")


# ---------------------------------------------------------------------------------------------------------------- kleine Funken
def small(ctx) -> Image.Image:
    sheet = Image.new("RGBA", (128, 16 * len(SPRITES)))
    rng = np.random.default_rng(7)
    x, y = _grid(16)
    r = np.hypot(x, y)
    for row, name in enumerate(SPRITES):
        for i in range(8):
            t = i / 7
            if name in JAVA:
                source = ctx.source(f"assets/{MOD}/textures/particle/{JAVA[name]}_{i}.png")
                tile = Image.open(source).convert("RGBA")
            elif name == "glow":                       # weicher Lichtpunkt (färbbar)
                tile = _image(_white(np.clip(1 - r / (0.95 - 0.35 * t), 0, 1) ** 1.4))
            elif name == "fire":                       # züngelnde Flamme (färbbar: Seelenfeuer, Feenfeuer)
                h = (1 - y) / 2                        # 0 unten, 1 oben
                width = (0.62 * (1 - h) ** 0.7 + 0.06) * (1 - 0.45 * t)
                flame = np.clip(1 - np.abs(x + 0.18 * np.sin(h * 5 + i)) / np.maximum(width, 0.01), 0, 1) * (h < 0.98 - 0.4 * t)
                tile = _image(_white((flame > 0.12) * (0.55 + 0.45 * flame) * (1 - 0.5 * t), np.where(flame > 0.55, 1.0, 0.72)))
            elif name == "lick":                       # kleine Flamme, wie sie in Java überall züngelt (FLAME), in eigenen Farben: innen gleißend, am Rand rot; sie schrumpft
                fine = (np.arange(64) + 0.5) / 32 - 1
                u, v = np.meshgrid(fine / 0.74, fine / 0.74)
                h, tall = (0.92 - v) / 1.84, 1 - 0.5 * t
                g = np.clip(h / tall, 0, 1)
                wide = 0.62 * np.sqrt(np.clip(np.sin(np.pi * g ** 0.55), 0, 1)) * (1 - 0.3 * t) * (h >= 0) * (h <= tall)
                away = np.abs(u - 0.16 * np.sin(g * 3.4 + i * 1.7) * g) / np.maximum(wide, 1e-3)
                heat = np.clip(1 - away, 0, 1) * (1.15 - 0.75 * g)
                flame = np.dstack([np.interp(heat, [0, 0.3, 0.6], k) for k in ((0.93, 1.0, 1.0), (0.38, 0.72, 0.97), (0.05, 0.18, 0.72))] + [(away < 1) * 1.0])
                small_one = flame.reshape(16, 4, 16, 4, 4)
                cover = small_one[..., 3:].mean((1, 3))
                tile = _image(np.concatenate([(small_one[..., :3] * small_one[..., 3:]).sum((1, 3)) / np.maximum(small_one[..., 3:].sum((1, 3)), 1e-3), (cover > 0.34) * 1.0], -1))
            elif name == "crumb":                      # Brocken eines Blocks (BLOCK, färbbar): vier mal vier Punkte, jeder in seiner Helligkeit
                grain = np.random.default_rng(11).choice([0.66, 0.78, 0.88, 0.96], (4, 4)).repeat(2, 0).repeat(2, 1)
                tile = _image(_white(np.pad(np.ones((8, 8)), 4), np.pad(grain, 4)))
            elif name == "soul":                       # entweichende Seele (SOUL, SCULK_SOUL, färbbar): ein Kopf mit Augen und offenem Mund, sein Schweif windet sich und vergeht
                v, s = y + 0.36, np.clip((y + 0.05) / 0.95, 0, 1)
                head = np.hypot(x, v) < 0.54 - 0.16 * t
                tail = (y > -0.05) & (np.abs(x - 0.3 * np.sin(s * 4 + i * 0.9) * s) < 0.46 * (1 - s) ** 0.8) & (s < 1 - 0.45 * t)
                face = (np.hypot((np.abs(x) - 0.21) / 0.12, (v + 0.08) / 0.15) < 1) | (np.hypot(x / 0.13, (v - 0.25) / 0.14) < 1)
                tile = _image(_white(((head | tail) & ~face) * (0.95 - 0.5 * t * t), np.where(np.hypot(x, v) < 0.36 - 0.1 * t, 1.0, 0.74)))
            elif name == "splash":                     # Spritzer (SPLASH): vier helle Tropfen, die auseinanderfliegen und einer nach dem anderen vergehen
                drops = np.zeros((16, 16, 4), np.float32)
                for dx, dy in ((-5, 2), (1, -6), (6, 1), (-1, 5))[:4 - i // 3]:
                    cx, cy = (min(max(round(at + d * (0.55 + 0.6 * t)), 0), 13) for at, d in ((7, dx), (6, dy)))
                    drops[cy:cy + 3, cx:cx + 2] = (0.55, 0.8, 1.0, 1.0)
                    drops[cy, cx] = drops[cy + 1, cx] = (0.93, 0.98, 1.0, 1.0)
                tile = _image(drops)
            elif name == "bubble":                     # Luftblase (BUBBLE): ein heller Rand mit Glanzpunkt; im letzten Bild zerplatzt sie
                far, dots = np.abs(r - (0.42 + 0.3 * t)), np.abs((np.arctan2(y, x) / (np.pi / 3) + 0.25) % 1 - 0.5) > 0.3
                glint = np.hypot(x + 0.24 + 0.08 * t, y + 0.24 + 0.08 * t) < 0.15
                tile = _image(_white((far < 0.09) * dots * 0.9 if i == 7 else np.maximum((far < 0.075) * 0.95, glint * 1.0)) * np.array([0.78, 0.93, 1.0, 1.0]))
            elif name == "ember":                      # Glutspritzer (LAVA): ein Klümpchen, innen gelb, am Rand dunkle Schlacke; es wird im Flug kleiner
                far = np.maximum(np.maximum(np.abs(x), np.abs(y)), (np.abs(x) + np.abs(y)) * 0.72) / (0.72 * (1 - 0.72 * t * t))
                glut = np.dstack([np.interp(far, [0.2, 0.6, 1], k) for k in ((1.0, 1.0, 0.45), (0.93, 0.5, 0.1), (0.5, 0.08, 0.03))] + [(far < 1) * 1.0])
                tile = _image(glut)
            elif name == "gust":                       # Windstoß (SMALL_GUST): zwei Bögen, die sich umeinander drehen, weiter werden und vergehen
                fine = (np.arange(64) + 0.5) / 32 - 1
                u, v = np.meshgrid(fine, fine)
                far, a = np.hypot(u, v), np.arctan2(v, u)
                off = (a / np.pi - far * 1.1 + 0.24 * i) % 1                 # (zwei Arme: der halbe Kreis wiederholt sich)
                near = np.clip((far - 0.12 - 0.3 * t) / 0.12, 0, 1) * np.clip((0.55 + 0.4 * t - far) / 0.12, 0, 1)
                arc = (off < 0.42 - 0.2 * t) * near
                tile = _image(_white((arc.reshape(16, 4, 16, 4).mean((1, 3)) > 0.4) * (1 - 0.6 * t * t)))
            elif name == "cloud":                      # Staubwolke (färbbar)
                bumps = np.zeros_like(r)
                for _ in range(5):
                    cx, cy = rng.uniform(-0.35, 0.35, 2)
                    bumps = np.maximum(bumps, 1 - np.hypot(x - cx, y - cy) / (0.42 + 0.2 * t))
                tile = _image(_white((bumps > 0.05) * (0.8 - 0.55 * t), 0.72 + 0.28 * np.clip(bumps * 1.6, 0, 1)))
            elif name == "leaf":                       # Blatt, das sich dreht
                a = i / 8 * np.pi * 2
                u, v = x * np.cos(a) + y * np.sin(a), -x * np.sin(a) + y * np.cos(a)
                body = (np.abs(v) < 0.34 * np.sqrt(np.clip(1 - (u / 0.75) ** 2, 0, 1)) * (0.45 + 0.55 * abs(np.cos(a))))
                tile = _image(_white(body * 1.0, np.where(np.abs(v) < 0.07, 0.75, 1.0)))
            elif name == "snow":                       # Flocke mit sechs Ästen
                a = np.arctan2(y, x)
                k = np.abs((a / (np.pi / 3) + 0.5) % 1 - 0.5) * (np.pi / 3) * r
                tile = _image(_white(((k < 0.11) & (r < 0.85 - 0.45 * t)) | (r < 0.2)))
            elif name == "star":                       # Funkeln: schmale Raute, die auf- und abschwillt
                s = np.sin(np.pi * (i + 0.6) / 8.2)
                away = np.abs(x) / (0.62 * s + 0.06) + np.abs(y) / (0.95 * s + 0.06)
                tile = _image(_white(np.clip((1.05 - away) * 3, 0, 1) * np.where(away < 0.55, 1.0, 0.6)))
            elif name == "drop":
                h = (1 - y) / 2
                tile = _image(_white((np.abs(x) < 0.34 * np.sqrt(np.clip(np.sin(np.pi * np.clip(h, 0, 1) ** 1.6), 0, 1)) * (1 - 0.4 * t)) * 0.9, 0.8 + 0.2 * (x < 0)))
            else:                                      # pixel
                tile = _image(_white((np.maximum(np.abs(x), np.abs(y)) < 0.8 - 0.6 * t) * 1.0))
            sheet.paste(tile.resize((16, 16), Image.NEAREST), (i * 16, row * 16))
    return sheet


# ---------------------------------------------------------------------------------------------------------------- große Formen
def _ring(n):
    x, y = _grid(n)
    r, a = np.hypot(x, y), np.arctan2(y, x)
    line = lambda at, w: np.clip(1 - np.abs(r - at) / w, 0, 1)
    ticks = (np.abs((a / (2 * np.pi) * 32) % 1 - 0.5) > 0.42) & (r > 0.86) & (r < 0.93)
    gems = np.zeros_like(r)
    for k in range(8):
        cx, cy = 0.80 * np.cos(k * np.pi / 4 + np.pi / 8), 0.80 * np.sin(k * np.pi / 4 + np.pi / 8)
        gems = np.maximum(gems, (np.abs(x - cx) + np.abs(y - cy) < 0.055) * 1.0)
    return _white(np.maximum.reduce([line(0.95, 0.045), 0.7 * line(0.84, 0.02), ticks * 0.9, gems, 0.22 * _soft(r, 0.55, 0.95) * (r < 0.95)]))


def _spell(n, more=0.0):
    """Die Linien des Zauberkreises: drei Ringe, dazwischen eine Blüte und kleine Bögen – keine Schriftzeichen, kein Stern. `more`: so viel breiter (für den Saum)."""
    x, y = _grid(n)
    r, a = np.hypot(x, y), np.arctan2(y, x)
    line = lambda at, w: np.clip((1 - np.abs(r - at) / (w + more)) * (1 + 30 * more), 0, 1)  # noqa: E731
    return np.maximum.reduce([line(0.95, 0.04), line(0.87, 0.018), line(0.5 + 0.16 * np.cos(8 * a), 0.028), line(0.76 + 0.045 * np.cos(24 * a), 0.02), line(0.26, 0.025)]), r


def _circle(n):
    lines, r = _spell(n)
    return _white(np.maximum.reduce([lines, 0.35 * np.clip(1 - r / 0.22, 0, 1), 0.12 * (r < 0.95)]))


def _cracks(n, rng):
    """Risse, die von der Mitte nach außen laufen."""
    grid = np.zeros((n, n), np.float32)
    for k in range(13):
        a = k / 13 * np.pi * 2 + rng.uniform(-0.16, 0.16)
        way, px, py, reach = a, n / 2, n / 2, n * rng.uniform(0.28, 0.47)
        for step in range(int(reach)):
            a += rng.uniform(-0.3, 0.3) + (way - a) * 0.16          # zackig, aber immer nach außen
            px, py = px + np.cos(a), py + np.sin(a)
            w = 1.5 * (1 - step / reach) + 0.4
            x0, x1, y0, y1 = int(px - w), int(px + w) + 1, int(py - w), int(py + w) + 1
            if 0 <= x0 and x1 < n and 0 <= y0 and y1 < n:
                grid[y0:y1, x0:x1] = np.maximum(grid[y0:y1, x0:x1], 1 - 0.5 * step / reach)
    blur = grid.copy()
    for _ in range(6):
        blur = (blur + np.roll(blur, 1, 0) + np.roll(blur, -1, 0) + np.roll(blur, 1, 1) + np.roll(blur, -1, 1)) / 5
    return _white(np.clip(grid + blur * 0.9, 0, 1))


def _bolt(n, rng):
    grid = np.zeros((n, n), np.float32)

    def run(px, py, end, amp, width, light):
        while py < end:
            step = rng.integers(5, 12)
            nx = np.clip(px + rng.uniform(-amp, amp), n * 0.12, n * 0.88)
            for s in range(step):
                if py + s >= n:
                    break
                cx = px + (nx - px) * s / step
                a, b = int(cx - width), int(cx + width) + 1
                grid[int(py + s), max(0, a):min(n, b)] = np.maximum(grid[int(py + s), max(0, a):min(n, b)], light)
            if light > 0.9 and rng.random() < 0.35:
                run(nx, py + step, min(end, py + step + n * rng.uniform(0.12, 0.3)), amp * 1.3, 0.8, 0.6)
            px, py = nx, py + step
    run(n / 2, 0, n, n * 0.1, 1.8, 1.0)
    glow = grid.copy()
    for _ in range(9):
        glow = (glow + np.roll(glow, 1, 1) + np.roll(glow, -1, 1) + np.roll(glow, 1, 0) + np.roll(glow, -1, 0)) / 5
    return _white(np.clip(grid + glow * 1.1, 0, 1))


def _painted(size, draw) -> Image.Image:
    """Ein kleines Pixelbild (32 × 32), groß gezogen."""
    tile = Image.new("RGBA", (32, 32))
    pixels = tile.load()
    for y in range(32):
        for x in range(32):
            c = draw(x - 15.5, 31 - y)                 # Mitte unten ist (0, 0)
            if c:
                pixels[x, y] = c
    return tile.resize((size, size), Image.NEAREST)


def _shade(colors, light, x, y, seed):
    noise = ((x * 7 + y * 13 + seed) * 2654435761 % 4294967296) / 4294967296
    k = int(np.clip(light * len(colors) + (noise - 0.5) * 0.9, 0, len(colors) - 0.01))
    return (*colors[k], 255)


STONE = [(58, 54, 52), (84, 78, 74), (112, 104, 98), (140, 131, 122), (170, 160, 148)]
ICE = [(84, 140, 196), (120, 178, 224), (160, 210, 244), (200, 232, 252), (240, 250, 255)]
THORN = [(38, 56, 26), (56, 84, 34), (78, 112, 44), (104, 140, 58), (138, 170, 80)]
CORAL = [(150, 44, 74), (190, 64, 92), (222, 92, 112), (240, 128, 138), (255, 176, 176)]


def _spikes(colors, peaks, seed):
    def draw(x, y):
        for cx, w, h, lean in peaks:
            mid = cx + lean * y
            half = w * (1 - y / h) ** 0.85 if y < h else -1
            if half > 0 and abs(x - mid) <= half:
                return _shade(colors, 0.75 - 0.45 * (x - mid) / max(half, 0.6) * 0.8 + 0.15 * y / h, int(x + 20), y, seed)
        return None
    return draw


def _vine(x, y):
    mid = 5.2 * np.sin(y / 6.5) * (0.35 + y / 40)
    half = 3.2 * (1 - y / 36)
    if abs(x - mid) <= half:
        return _shade(THORN, 0.7 - 0.4 * (x - mid) / max(half, 0.6), int(x + 20), y, 3)
    if y % 6 in (2, 3) and half < abs(x - mid) <= half + (2.4 if y % 6 == 2 else 1.2) and (int(y) // 6 % 2 == 0) == (x > mid):
        return (214, 206, 160, 255)
    return None


def _fist(x, y):
    if y < 15:                                         # Unterarm
        half = 6.2 + 0.12 * (15 - y)
        return _shade(STONE, 0.6 - 0.35 * x / half, int(x + 20), y, 9) if abs(x) <= half else None
    if y < 29 and abs(x) <= 10.5 and not (y > 26 and abs(x) > 9):      # geballte Hand mit vier Fingern
        if y in (22, 23) and abs(x) < 10 or (x + 10.5) % 5.25 < 0.9 and y > 22:
            return (44, 40, 38, 255)
        return _shade(STONE, 0.72 - 0.25 * x / 10.5 + (0.12 if y > 23 else 0), int(x + 20), y, 5)
    return None


def shapes(ctx) -> Image.Image:
    n = 128
    x, y = _grid(n)
    r = np.hypot(x, y)
    rng = np.random.default_rng(11)

    def spell(name):
        """Ein graues Bild der Java-Mod: Seine Helligkeit wird zur Deckkraft, damit man es färben kann."""
        image = np.asarray(Image.open(ctx.source(f"assets/{MOD}/textures/entity/spell/{name}.png")).convert("RGBA").resize((n, n), Image.BILINEAR), np.float32) / 255
        return _white(image[..., :3].max(axis=2) * image[..., 3])

    made = {
        "ring": _image(_ring(n)), "circle": _image(_circle(n)), "cracks": _image(_cracks(n, rng)),
        "fill": _image(_white(np.where(r < 0.97, 0.5 + 0.35 * _soft(r, 0.2, 0.97), 0) * _soft(0.985 - r, 0, 0.03))),
        "glow": _image(_white(np.clip(1 - r, 0, 1) ** 1.6)), "swirl": _image(spell("swirl")), "disk": _image(spell("disk")),
        "wave": _image(_white(np.clip(1 - np.abs(r - 0.9) / 0.09, 0, 1) + 0.35 * _soft(r, 0.45, 0.88) * (r < 0.9))),
        "pillar": _image(spell("pillar") * np.concatenate([np.ones(3), [1]]).astype(np.float32) * np.dstack([np.ones((n, n, 3)), np.clip(1.15 - np.abs(x) ** 2.2, 0, 1) * _soft(y, -1.0, -0.55)])),
        "bolt": _image(_bolt(n, rng)), "bolt2": _image(_bolt(n, rng)),
        "spike": _painted(n, _spikes(STONE, [(0, 5.5, 31, 0.03), (-7, 4, 19, -0.12), (7, 4, 21, 0.14), (-12, 2.5, 9, -0.2), (12, 2.5, 10, 0.2)], 1)),
        "crystal": _painted(n, _spikes(ICE, [(0, 4.2, 31, 0.0), (-6, 3.4, 23, -0.18), (6, 3.4, 25, 0.16), (-11, 2.4, 12, -0.3), (11, 2.4, 13, 0.3)], 2)),
        "coral": _painted(n, _spikes(CORAL, [(0, 3.4, 30, 0.05), (-5, 2.8, 24, -0.25), (6, 2.8, 22, 0.28), (-11, 2.2, 14, -0.35), (12, 2.2, 13, 0.3)], 4)),
        "vine": _painted(n, _vine), "fist": _painted(n, _fist),
    }
    sheet = Image.new("RGBA", (4 * n, 4 * n))
    for i, name in enumerate(SHAPES):
        sheet.paste(made[name], (i % 4 * n, i // 4 * n))
    return sheet


# ---------------------------------------------------------------------------------------------------------------- Ansagen am Boden
def signs() -> Image.Image:
    """Leuchtendes geht auf Schnee, Sand und Quarz unter. Diese Bilder sind darum gemalt, helle Linie mit dunklem Saum: Rand und Füllung des Warnkreises,
    zwei schmale Streifen (Strahl, Linie mit Saum), ein Punkt, die Front einer Welle und der Zauberkreis."""
    n = 128
    x, y = _grid(n)
    r = np.hypot(x, y)
    band = lambda at, w: np.clip(1.5 - np.abs(r - at) / w * 1.5, 0, 1)  # noqa: E731
    gems = lambda size: np.maximum.reduce([(np.abs(x - 0.865 * np.cos(a)) + np.abs(y - 0.865 * np.sin(a)) < size) * 1.0 for a in (np.arange(8) + 0.5) * np.pi / 4])  # noqa: E731

    def seamed(light, seam, wash):
        """Helle Linien, darum ihr dunkler Saum, darunter ein Hauch Farbe."""
        alpha = np.maximum(light, 0.78 * seam)
        return _image(_white(np.maximum(alpha, wash), np.where(alpha >= wash, np.clip(light / np.maximum(alpha, 1e-3), 0, 1), 1.0)))

    rim = seamed(np.maximum.reduce([band(0.93, 0.034), 0.8 * band(0.80, 0.016), gems(0.05)]), np.maximum.reduce([band(0.93, 0.068), 0.8 * band(0.80, 0.042), 0.9 * gems(0.085)]), 0.2 * _soft(r, 0.45, 0.9) * (r < 0.93))
    edge = np.clip(1.6 - np.abs(r - 0.945) / 0.035 * 1.6, 0, 1)
    fill = np.maximum.reduce([edge, np.where(r < 0.95, 0.26 + 0.4 * _soft(r, 0.25, 0.95), 0), 0.7 * band(0.97, 0.045) * (r < 1)])
    inner = _image(_white(fill, np.where(edge > 0.35, 1.0, np.where(r < 0.95, 0.92, 0.05))))
    dot = seamed(np.maximum(band(0.72, 0.1), 0.55 * (r < 0.72)), np.clip((0.94 - r) / 0.06, 0, 1) * (r > 0.74), 0 * r)
    u = np.abs((np.arange(32) + 0.5) / 16 - 1)
    strips = np.zeros((n, n, 4), np.float32)
    strips[:, 0:32] = _white(np.clip((1 - u) / 0.7, 0, 1) ** 1.3)[None]
    v = (np.arange(n) + 0.5) / n
    strips[:, 64:96] = strips[:, 0:32]                                                         # derselbe Strahl, zu beiden Enden hin verblassend
    strips[:, 64:96, 3] *= (np.clip(np.minimum(v, 1 - v) / 0.32, 0, 1) ** 1.3)[:, None]
    strips[:, 32:64] = _white(np.where(u < 0.5, 1.0, 0.78 * np.clip((1 - u) / 0.12, 0, 1)), np.where(u < 0.5, 1.0, 0.0))[None]
    crest = np.clip(1.4 - np.abs(r - 0.9) / 0.06 * 1.4, 0, 1)
    front = seamed(np.maximum(crest, 0.5 * _soft(r, 0.35, 0.86) * (r < 0.88)), np.maximum(band(0.955, 0.05), 0.75 * band(0.83, 0.03)), 0 * r)
    spell = seamed(np.clip(1.7 * _spell(n)[0], 0, 1), _spell(n, 0.022)[0], 0.12 * (r < 0.95))
    sheet = Image.new("RGBA", (4 * n, 2 * n))
    for i, tile in enumerate((rim, inner, _image(strips), dot, front, spell)):
        sheet.paste(tile, (i % 4 * n, i // 4 * n))
    return sheet


# ---------------------------------------------------------------------------------------------------------------- Teilchen
V = "variable."
RND = [f"{V}particle_random_{i}" for i in range(1, 5)]
AGE, LIFE = f"{V}particle_age", f"{V}particle_lifetime"
PART = f"({AGE} / {LIFE})"
FADE = f"(1 - math.pow({PART}, 3))"
#: Winkel auf dem Kreis und Abstand von der Mitte für alles Runde (Winkel wie Math.atan2(z, x), in Grad)
TURN = f"({V}a0 + {RND[0]} * {V}span + {V}spin * {AGE})"
REACH = f"({V}r0 + ({V}r1 - {V}r0) * math.sqrt({RND[2]}) + {V}grow * {AGE})"
SIZE = f"{V}size * (0.7 + {RND[3]} * 0.6)"
#: Freie Sicht: Wer mitten im Einschlag steht, bekäme die Funken direkt vor die Augen – bildschirmfüllende Klötze (BossFx.impact in Java hält sie darum einzeln
#: von ihm fern). Hier weiß die Quelle, wie nah die Kamera ist: Bis vier Blöcke werden ihre Funken kleiner (`nah`), Stehendes wird durchsichtig (`klar`).
#: Jeder sieht es so für sich, ohne dass der Server etwas schickt. Sagt ein Gerät den Abstand nicht (0), bleibt alles, wie es ist.
FAR = "query.distance_from_camera"
SIGHT = f"{V}nah = {FAR} > 0.05 ? math.clamp({FAR} * 0.25, 0.3, 1) : 1; {V}klar = {FAR} > 0.05 ? math.clamp({FAR} * 0.625 - 0.875, 0.22, 1) : 1;"
#: Dasselbe für Strahlen, deren Quelle weit weg ist: Das Script sagt, wann sie bei jemandes Augen sind (`eyes`, Sekunden; `near`: wie schnell sie dort sind)
PASS = f"math.clamp(math.abs({AGE} * (0.75 + {RND[1]} * 0.5) - {V}eyes) * {V}near, 0.3, 1)"
CLEAR = {"minecraft:emitter_initialization": {"creation_expression": SIGHT, "per_update_expression": SIGHT}}
NEAR, HALF = f"{V}nah", f"math.max({V}nah, 0.55)"


def _small(size) -> dict:
    return {"size": [size, size], "facing_camera_mode": "lookat_xyz", "uv": {"texture_width": 128, "texture_height": 16 * len(SPRITES), "flipbook": {
        "base_UV": [0, f"{V}row * 16"], "size_UV": [16, 16], "step_UV": [16, 0], "frames_per_second": 8, "max_frame": 8, "stretch_to_lifetime": True, "loop": False}}}


def _large(size, mode) -> dict:
    return {"size": size, "facing_camera_mode": mode, "uv": {"texture_width": 512, "texture_height": 512, "uv": [f"math.mod({V}tile, 4) * 128", f"math.floor({V}tile / 4) * 128"], "uv_size": [128, 128]}}


def _tint(alpha) -> dict:
    return {"color": [f"{V}color.r", f"{V}color.g", f"{V}color.b", alpha]}


def _sign(uv, uv_size, size, mode, **more) -> dict:
    return {"size": size, "facing_camera_mode": mode, **more, "uv": {"texture_width": 512, "texture_height": 256, "uv": uv, "uv_size": uv_size}}


def _nth(name, value) -> str:
    """Ein Wert, der von Teilchen zu Teilchen weiterzählt (`{i}`: 0, 1, 2 …). Jeder braucht seinen eigenen Zähler: In welcher Reihenfolge gefragt wird, weiß keiner."""
    return f"{V}{name}_n = {V}{name}; {V}{name} = {V}{name} + 1; return " + value.replace("{i}", f"{V}{name}_n") + ";"


RISE = f"(math.clamp({AGE} / {V}rise, 0, 1) * math.clamp(({LIFE} - {AGE}) / {V}sink, 0, 1))"
EFFECTS = {
    # Wolke: n Funken aus einer Kugel (radius), die mit speed auseinanderfliegen und mit lift steigen oder fallen
    "burst": ("boss_small", {
        **CLEAR, "minecraft:emitter_shape_sphere": {"radius": f"math.max({V}radius, {V}nah < 0.6 ? 1.4 : 0)", "direction": "outwards"},
        "minecraft:particle_initial_speed": f"{V}speed * (0.35 + {RND[1]} * 0.9)",
        "minecraft:particle_motion_dynamic": {"linear_acceleration": [0, f"{V}lift", 0], "linear_drag_coefficient": f"{V}drag"},
        "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life * (0.6 + {RND[0]} * 0.7)"},
        "minecraft:particle_appearance_billboard": _small(f"{SIZE} * {NEAR}"), "minecraft:particle_appearance_tinting": _tint(FADE)}),
    # dasselbe als großes Licht (fx.burst nimmt es ab zwei Blöcken): Das Funkenbild hat nur 16 Punkte, über vierzehn Blöcke gezogen standen auf der PS5 Treppen darin
    "licht": ("boss_shapes", {
        **CLEAR, "minecraft:emitter_shape_sphere": {"radius": f"math.max({V}radius, {V}nah < 0.6 ? 1.4 : 0)", "direction": "outwards"},
        "minecraft:particle_initial_speed": f"{V}speed * (0.35 + {RND[1]} * 0.9)",
        "minecraft:particle_motion_dynamic": {"linear_acceleration": [0, f"{V}lift", 0], "linear_drag_coefficient": f"{V}drag"},
        "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life * (0.6 + {RND[0]} * 0.7)"},
        "minecraft:particle_appearance_billboard": _large([f"{SIZE} * {NEAR} * (1 - 0.35 * {PART})"] * 2, "lookat_xyz"), "minecraft:particle_appearance_tinting": _tint(FADE)}),
    # Strahl aus einem Maul: in Richtung dir (samt Tempo), gestreut um spread, wächst unterwegs
    "spray": ("boss_small", {
        **CLEAR, "minecraft:emitter_shape_point": {},
        "minecraft:particle_initial_speed": [f"({V}dir.{a} + math.random(-{V}spread, {V}spread)) * (0.75 + {RND[1]} * 0.5)" for a in "xyz"],
        "minecraft:particle_motion_dynamic": {"linear_acceleration": [0, f"{V}lift", 0], "linear_drag_coefficient": f"{V}drag"},
        "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life * (0.75 + {RND[0]} * 0.4)"},
        "minecraft:particle_appearance_billboard": _small(f"{V}size * (0.35 + 1.9 * {PART}) * (0.7 + {RND[3]} * 0.6) * {NEAR} * {PASS}"),
        "minecraft:particle_appearance_tinting": _tint(f"{FADE} * math.max({PASS}, 0.5)")}),
    # Rundes am Boden: Ring, Scheibe, Kreisausschnitt, Welle, Säule – von Winkel a0 über span, zwischen r0 und r1, wächst mit grow, steigt mit up; Brocken (fall) springen
    # verschieden hoch und fallen wieder
    "ring": ("boss_small", {
        **CLEAR, "minecraft:emitter_shape_point": {},
        "minecraft:particle_motion_parametric": {"relative_position": [
            f"math.cos({TURN}) * {REACH}",
            f"{RND[1]} * {V}height + ({V}up * (({V}fall ?? 0) > 0 ? 0.4 + {RND[3]} * 1.2 : 1) - ({V}fall ?? 0) * 0.5 * {AGE}) * {AGE}",
            f"math.sin({TURN}) * {REACH}"]},
        "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life * (0.8 + {RND[1]} * 0.25)"},
        "minecraft:particle_appearance_billboard": _small(f"{SIZE} * {HALF}"), "minecraft:particle_appearance_tinting": _tint(FADE)}),
    # Linie von hier bis hier + dir, gestreut um spread
    "line": ("boss_small", {
        **CLEAR, "minecraft:emitter_shape_point": {},
        "minecraft:particle_motion_parametric": {"relative_position": [f"{V}dir.{a} * {RND[0]} + ({r} - 0.5) * {V}spread" + (f" + {V}up * {AGE}" if a == "y" else "") for a, r in zip("xyz", (RND[1], RND[2], RND[3]))]},
        "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life * (0.75 + {RND[1]} * 0.4)"},
        "minecraft:particle_appearance_billboard": _small(f"{SIZE} * {HALF}"), "minecraft:particle_appearance_tinting": _tint(FADE)}),
    # Wirbel: drei Arme von Radius r0 (unten) nach r1 (oben, height), turns Windungen, dreht sich mit spin Grad je Sekunde
    "helix": ("boss_small", {
        **CLEAR, "minecraft:emitter_shape_point": {},
        "minecraft:particle_motion_parametric": {"relative_position": [
            f"math.cos({V}a0 + math.floor({RND[1]} * 3) * 120 + {RND[0]} * {V}turns * 360 + {V}spin * {AGE}) * math.lerp({V}r0, {V}r1, {RND[0]}) * (0.9 + {RND[2]} * 0.2)",
            f"{RND[0]} * {V}height + {V}up * {AGE}",
            f"math.sin({V}a0 + math.floor({RND[1]} * 3) * 120 + {RND[0]} * {V}turns * 360 + {V}spin * {AGE}) * math.lerp({V}r0, {V}r1, {RND[0]}) * (0.9 + {RND[2]} * 0.2)"]},
        "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life * (0.75 + {RND[2]} * 0.4)"},
        "minecraft:particle_appearance_billboard": _small(f"{SIZE} * {HALF}"), "minecraft:particle_appearance_tinting": _tint(FADE)}),
    # Liegendes Bild: Halbmesser von r0 nach r1, dreht sich mit spin, blendet ein und aus
    "flat": ("boss_shapes", {
        "minecraft:emitter_shape_point": {},
        "minecraft:particle_initial_spin": {"rotation": f"{V}a0", "rotation_rate": f"{V}spin"},
        "minecraft:particle_motion_dynamic": {},
        "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life"},
        "minecraft:particle_appearance_billboard": _large([f"math.lerp({V}r0, {V}r1, {PART})"] * 2, "emitter_transform_xz"),
        "minecraft:particle_appearance_tinting": _tint(f"{V}alpha * math.clamp({AGE} * 10, 0, 1) * math.clamp(({LIFE} - {AGE}) / {V}sink, 0, 1)")}),
    # Stehendes Bild: wächst in rise Sekunden aus dem Boden (width, height), versinkt in den letzten sink Sekunden
    "stand": ("boss_shapes", {
        **CLEAR, "minecraft:emitter_shape_point": {},
        "minecraft:particle_motion_parametric": {"relative_position": [0, f"{V}height * 0.5 * {RISE}", 0]},
        "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life"},
        "minecraft:particle_appearance_billboard": _large([f"{V}width * 0.5", f"{V}height * 0.5 * {RISE}"], "rotate_y"),
        "minecraft:particle_appearance_tinting": _tint(f"{V}alpha * {V}klar")}),
}


# ---------------------------------------------------------------------------------------------------------------- Himmelswacht
def watch(ctx) -> Image.Image:
    """Siegel der Himmelswacht (Ring mit durchgestrichener Schwinge, 128 × 128) und daneben der Bannpfeil: eine Lanze aus Licht, zu beiden Enden spitz."""
    n = 128
    x, y = _grid(n)
    r, a = np.hypot(x, y), np.arctan2(y, x)
    java = np.asarray(Image.open(ctx.source(f"assets/{MOD}/textures/entity/sky_ward/sigil.png")).convert("RGBA").resize((n, n), Image.BILINEAR), np.float32) / 255
    light = java[..., :3].max(axis=2) * java[..., 3] * ((r < 0.68) | (r > 0.86))              # ohne die Schriftzeichen im Ring …
    k = (a / (np.pi / 8)) % 1 - 0.5
    light = np.maximum(light, np.clip(1.6 - (np.abs(r - 0.765) / 0.028 + np.abs(k * np.pi / 8 * r) / 0.028), 0, 1))       # … dafür sechzehn Rauten
    seal = _image(_white(np.maximum(light, 0.1 * (r < 0.95))))
    u, v = np.meshgrid((np.arange(n) + 0.5) / n * 2 - 1, (np.arange(32) + 0.5) / 32 * 2 - 1)
    slim = np.clip(1 - np.abs(v) / np.maximum(0.62 * (1 - np.abs(u) ** 1.5), 0.001), 0, 1)
    lance = _image(_white(slim ** 0.8))
    sheet = Image.new("RGBA", (2 * n, n))
    sheet.paste(seal, (0, 0))
    sheet.paste(lance, (n, 0))
    return sheet


def _cut(x, w, h) -> dict:
    return {"texture_width": 256, "texture_height": 128, "uv": [x, 0], "uv_size": [w, h]}


#: Beide gemalt (vor dem hellen Himmel) und leuchtend (…_glow, bei Nacht)
WATCH = {
    "flat": {**EFFECTS["flat"][1], "minecraft:particle_appearance_billboard": {**EFFECTS["flat"][1]["minecraft:particle_appearance_billboard"], "uv": _cut(0, 128, 128)}},
    # Der Bannpfeil fliegt in Richtung dir (samt Tempo), längs ausgerichtet
    "lance": {"minecraft:emitter_shape_point": {}, "minecraft:particle_initial_speed": [f"{V}dir.{k}" for k in "xyz"], "minecraft:particle_motion_dynamic": {},
              "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life"},
              "minecraft:particle_appearance_billboard": {"size": [f"{V}size", f"{V}size * 0.25"], "facing_camera_mode": "direction_x", "direction": {"mode": "derive_from_velocity", "min_speed_threshold": 0.01},
                                                          "uv": _cut(128, 128, 32)},
              "minecraft:particle_appearance_tinting": _tint("1")},
}
#: Teilchen aus einer Reihe: Das wievielte es ist, steckt in seiner Lebensdauer (so liest es auch, wer später fragt)
STEP = 0.004
#: Auf jedem Boden zu sehen (nur gemalt, nie leuchtend)
SIGNS = {
    # Liegendes Bild: Halbmesser von r0 nach r1, nach grow Sekunden ganz da
    "sign": {
        "minecraft:emitter_shape_point": {},
        "minecraft:particle_initial_spin": {"rotation": f"{V}a0", "rotation_rate": f"{V}spin"},
        "minecraft:particle_motion_dynamic": {},
        "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life"},
        "minecraft:particle_appearance_billboard": _sign([f"math.mod({V}tile, 4) * 128", f"math.floor({V}tile / 4) * 128"], [128, 128], [f"math.lerp({V}r0, {V}r1, math.min(1, {AGE} / {V}grow))"] * 2, "emitter_transform_xz"),
        "minecraft:particle_appearance_tinting": _tint(f"{V}alpha * math.clamp({AGE} * 12, 0, 1) * math.clamp(({LIFE} - {AGE}) * 10, 0, 1)")},
    # n Punkte von hier bis hier + dir: Ein Licht läuft in diese Richtung über sie hin
    "path": {
        "minecraft:emitter_initialization": {"creation_expression": " ".join(f"{V}{k} = 0;" for k in ("px", "py", "pz", "pl"))},
        "minecraft:emitter_shape_point": {"offset": [_nth(f"p{a}", f"{V}dir.{a} * ({{i}} + 0.5) / {V}n") for a in "xyz"]},
        "minecraft:particle_motion_dynamic": {},
        "minecraft:particle_lifetime_expression": {"max_lifetime": _nth("pl", f"{V}life + {{i}} * {STEP}")},
        "minecraft:particle_appearance_billboard": _sign([384, 0], [128, 128], [f"{V}size * math.clamp({AGE} * 8, 0.4, 1)"] * 2, "emitter_transform_xz"),
        "minecraft:particle_appearance_tinting": _tint(f"math.clamp(({V}life - {AGE}) * 10, 0, 1) * (0.35 + 0.65 * math.pow(1 - math.mod({AGE} * 2.2 - ({LIFE} - {V}life) / {STEP} / {V}n + 2, 1), 2))")},
    # Strahl, Faden oder Rand von hier bis hier + dir (far Blöcke lang) aus n Stücken: Seine lange Seite liegt in der Richtung, die schmale dreht sich zur Kamera
    "beam": {
        "minecraft:emitter_initialization": {"creation_expression": " ".join(f"{V}{k} = 0;" for k in ("bx", "by", "bz"))},
        "minecraft:emitter_shape_point": {"offset": [_nth(f"b{a}", f"{V}dir.{a} * ({{i}} + 0.5) / {V}n") for a in "xyz"], "direction": [f"{V}dir.{a}" for a in "xyz"]},
        "minecraft:particle_initial_speed": 0.001,
        "minecraft:particle_motion_dynamic": {},
        "minecraft:particle_lifetime_expression": {"max_lifetime": f"{V}life"},
        "minecraft:particle_appearance_billboard": _sign([f"256 + {V}tile * 32", 0], [32, 128], [f"{V}size", f"{V}far * 0.5 / {V}n"], "lookat_direction", direction={"mode": "derive_from_velocity", "min_speed_threshold": 0.0001}),
        "minecraft:particle_appearance_tinting": _tint(f"{V}alpha * math.clamp(({LIFE} - {AGE}) * 12, 0, 1)")},
}


def run(ctx) -> None:
    folder = ctx.rp / "textures/kaw/particle"
    folder.mkdir(parents=True, exist_ok=True)
    for name, image in (("boss_small", small(ctx)), ("boss_shapes", shapes(ctx)), ("boss_signs", signs()), ("boss_watch", watch(ctx))):
        ctx._make_room(folder / f"{name}.png")
        image.save(folder / f"{name}.png", optimize=True)
    for name, (texture, components) in EFFECTS.items():
        one = name in ("flat", "stand")
        for suffix, material in (("", "particles_blend"), ("_glow", "particles_add")):
            ctx.write("rp", f"particles/boss_{name}{suffix}.particle.json", {"format_version": "1.10.0", "particle_effect": {
                "description": {"identifier": f"{MOD}:boss_{name}{suffix}", "basic_render_parameters": {"material": material, "texture": f"textures/kaw/particle/{texture}"}},
                "components": {"minecraft:emitter_rate_instant": {"num_particles": 1 if one else f"{V}n"}, "minecraft:emitter_lifetime_once": {"active_time": 0.05}, **components}}})
    for name, components in SIGNS.items():
        ctx.write("rp", f"particles/boss_{name}.particle.json", {"format_version": "1.10.0", "particle_effect": {
            "description": {"identifier": f"{MOD}:boss_{name}", "basic_render_parameters": {"material": "particles_blend", "texture": "textures/kaw/particle/boss_signs"}},
            "components": {"minecraft:emitter_rate_instant": {"num_particles": 1 if name == "sign" else f"{V}n"}, "minecraft:emitter_lifetime_once": {"active_time": 0.05}, **components}}})
    for name, components in WATCH.items():
        for suffix, material in (("", "particles_blend"), ("_glow", "particles_add")):
            ctx.write("rp", f"particles/wacht_{name}{suffix}.particle.json", {"format_version": "1.10.0", "particle_effect": {
                "description": {"identifier": f"{MOD}:wacht_{name}{suffix}", "basic_render_parameters": {"material": material, "texture": "textures/kaw/particle/boss_watch"}},
                "components": {"minecraft:emitter_rate_instant": {"num_particles": 1}, "minecraft:emitter_lifetime_once": {"active_time": 0.05}, **components}}})
    ctx.report(f"{len(EFFECTS) + len(SIGNS)} Teilchen der Bosse")
