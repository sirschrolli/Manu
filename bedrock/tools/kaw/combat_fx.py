"""Bilder der Warnzeichen und Einschläge (Ringe, Risse, Hiebbögen, Felsspitzen, Blitze, Splitter): hier gezeichnet, nichts aus Minecraft.

Alle sind weiß oder grau und werden vom Teilchen gefärbt (variable.color). Die Teilchen dazu stehen von Hand geschrieben in rp/particles/combat/*,
benutzt werden sie über scripts/mobs/fx.js."""
import numpy as np
from PIL import Image

FOLDER = "textures/kaw/particle/combat"


def picture(alpha, light=None):
    """Aus Deckkraft (0..1) und Helligkeit (0..1) ein weißes Bild."""
    light = np.ones_like(alpha) if light is None else light
    v = np.clip(light, 0, 1) * 255
    return Image.fromarray(np.dstack([v, v, v, np.clip(alpha, 0, 1) * 255]).astype(np.uint8), "RGBA")


def polar(n):
    y, x = np.mgrid[0:n, 0:n] + 0.5
    x, y = x / n * 2 - 1, y / n * 2 - 1
    return np.hypot(x, y), np.arctan2(y, x)


def soft(value, at, width):
    """1 bei `at`, weich auf 0 im Abstand `width`."""
    return np.clip(1 - np.abs(value - at) / width, 0, 1)


def ring(n=128):
    """Warnkreis: fester Rand, innen ein schwacher Schein, dazwischen 24 kurze Striche wie eine Skala."""
    r, a = polar(n)
    edge = soft(r, 0.93, 0.055) ** 0.7
    inner = np.where(r < 0.93, 0.2 * np.clip((r - 0.35) / 0.58, 0, 1) ** 2, 0)
    marks = ((np.abs(((a / (2 * np.pi) * 24) % 1) - 0.5) < 0.09) & (r > 0.80) & (r < 0.90)) * 0.75
    return picture(np.maximum.reduce([edge, inner, marks]))


def shock(n=128):
    """Druckwelle: außen scharf, nach innen auslaufend, mit unruhigem Rand."""
    r, a = polar(n)
    wave = 0.90 + 0.015 * np.sin(a * 9) + 0.012 * np.sin(a * 17 + 1.3)
    outside = np.clip(1 - (r - wave) / 0.03, 0, 1) * (r >= wave)
    inside = np.clip(1 - (wave - r) / 0.38, 0, 1) ** 2.2 * (r < wave)
    return picture(np.maximum(outside, inside))


def disc(n=64):
    """Gefüllter Kreis, zum Rand hin kräftiger (füllt den Warnkreis, bis es einschlägt)."""
    r, _ = polar(n)
    return picture(np.where(r < 0.97, 0.18 + 0.42 * r ** 3, 0))


def slash(n=64):
    """Hiebbogen: eine Sichel über einen Dreiviertelkreis, die zum Ende hin ausläuft."""
    r, a = polar(n)
    way = (a + np.pi) / (2 * np.pi)
    body = way ** 1.4 * (way < 0.97)
    middle, width = 0.80, 0.05 + 0.13 * way
    return picture(np.clip(1 - np.abs(r - middle) / width, 0, 1) ** 0.8 * body)


def crack(seed, n=64):
    """Aufgebrochener Boden: sechs gezackte Risse aus der Mitte, mit Seitenarmen; ohne Richtung, damit eine Reihe davon in jede Richtung läuft."""
    rng = np.random.default_rng(seed)
    alpha = np.zeros((n, n))
    y, x = np.mgrid[0:n, 0:n] + 0.5

    def draw(px, py, way, length, width):
        angle = way
        for i in range(length):
            angle += (way - angle) * 0.35 + rng.normal(0, 0.38)
            px, py = px + np.cos(angle), py + np.sin(angle)
            alpha[:] = np.maximum(alpha, np.clip(1.3 - np.hypot(x - px, y - py) / width, 0, 1))
            width = max(0.55, width * 0.965)
            if length > 14 and i > 5 and rng.random() < 0.12:
                draw(px, py, way + rng.choice([-0.8, 0.8]), 7, width * 0.8)
    for arm in range(6):
        draw(n / 2, n / 2, arm * np.pi / 3 + rng.uniform(-0.2, 0.2), int(rng.integers(21, 29)), 1.7)
    r, _ = polar(n)
    return picture(np.maximum(alpha, np.clip(1 - r / 0.75, 0, 1) ** 2 * 0.45))


def spike(seed, crystal=False, w=16, h=32):
    """Felsspitze oder Kristall: drei Flächen (hell, mittel, dunkel), unten breit, oben spitz."""
    rng = np.random.default_rng(seed)
    alpha, light = np.zeros((h, w)), np.ones((h, w))
    lean = rng.uniform(-1.6, 1.6)
    for i in range(h):
        up = 1 - i / (h - 1)                      # 1 an der Spitze
        half = (w / 2 - 1.2) * (1 - up) ** (0.75 if crystal else 0.9) + 0.6
        middle = w / 2 + lean * up + (0 if crystal else rng.uniform(-0.35, 0.35))
        for j in range(w):
            d = j + 0.5 - middle
            if abs(d) > half:
                continue
            alpha[i, j] = 1
            share = d / half
            light[i, j] = (1.0 if share < -0.25 else 0.78 if share < 0.35 else 0.55) + (0 if crystal else rng.uniform(-0.07, 0.07))
            if crystal and abs(share + 0.25) < 0.16:
                light[i, j] = 1.0
    return picture(alpha, light)


def bolt(w=32, h=128):
    """Ein Blitz von oben bis unten mit Ästen."""
    rng = np.random.default_rng(5)
    alpha = np.zeros((h, w))
    cols = np.arange(w) + 0.5

    def trace(x, start, stop, strength, drift):
        for i in range(start, stop):
            if (i - start) % 7 == 0:
                goal = np.clip(x + rng.uniform(-5, 5) + drift, 4, w - 4)
                slope = (goal - x) / 7
            x += slope
            alpha[i] = np.maximum(alpha[i], np.clip(1.3 - np.abs(cols - x) / (1.3 * strength), 0, 1) * min(1, strength + 0.2))
            alpha[i] = np.maximum(alpha[i], np.clip(1 - np.abs(cols - x) / (6 * strength), 0, 1) ** 2 * 0.4 * strength)
        return x
    trace(w / 2, 0, h, 1.0, 0)
    trace(w / 2 + 2, 24, 62, 0.5, 2.5)
    trace(w / 2 - 2, 58, 100, 0.5, -2.5)
    return picture(alpha)


def dust(frames=8, n=8):
    """Staub: ein Klümpchen aus Bildpunkten, das über acht Bilder zerfällt."""
    rng = np.random.default_rng(11)
    r, _ = polar(n)
    order = r + rng.uniform(-0.18, 0.18, (n, n))
    alpha = np.zeros((n, n * frames))
    light = np.ones((n, n * frames))
    shade = 0.82 + 0.18 * rng.random((n, n))
    for f in range(frames):
        limit = 0.95 * (1 - f / frames) ** 0.7
        alpha[:, f * n:(f + 1) * n] = order < limit
        light[:, f * n:(f + 1) * n] = shade
    return picture(alpha, light)


def glow(n=16):
    """Leuchtpunkt: heller Kern, weicher Schein (für Funken, Glut und Eis, addiert gezeichnet)."""
    r, _ = polar(n)
    return picture(np.clip(np.where(r < 0.28, 1, np.clip(1 - r, 0, 1) ** 1.8), 0, 1))


def spear():
    """Wurfspeer: Schaft (links) und Spitze (rechts) als kleines Musterblatt, 16 × 16."""
    rng = np.random.default_rng(3)
    image = np.zeros((16, 16, 4), np.uint8)
    wood = np.array([116, 84, 52])
    steel = np.array([186, 192, 200])
    for x in range(16):
        for y in range(16):
            base = wood if y < 8 else steel
            image[y, x, :3] = np.clip(base + rng.integers(-12, 13) - (18 if (x % 4 == 3) else 0), 0, 255)
            image[y, x, 3] = 255
    return Image.fromarray(image, "RGBA")


PICTURES = {"ring": ring, "shock": shock, "disc": disc, "slash": slash, "crack": lambda: crack(4), "spike": lambda: spike(2), "crystal": lambda: spike(9, True), "bolt": bolt, "dust": dust,
            "glow": glow, "spear": spear}


def build(ctx):
    for name, draw in PICTURES.items():
        file = ctx.rp / f"{FOLDER}/{name}.png"
        ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        draw().save(file, optimize=True)
