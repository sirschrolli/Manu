"""Das Leben der Bossleisten (BossBarRenderer in Java): Glut, Flocken, Blätter, Blasen … schweben um die Leiste, je Phase mehr; ein zersprungener
Edelstein wirft Splitter. Bedrock kann an der Oberfläche nichts rechnen, darum sind es Bilderstreifen (flip_book): zwei Sekunden, die nahtlos von
vorn beginnen. Welche Leiste was umschwebt, steht im Quelltext der Java-Mod und wird dort gelesen."""
import math
import os
import random
import re
from pathlib import Path

from PIL import Image, ImageDraw

BAR_X, BAR_Y, BAR_W, BAR_H, FRAME_W, FRAME_H = 48, 18, 182, 9, 240, 44
#: Der Rahmen erscheint in drei Vierteln seiner Größe; ein Bildpunkt des Streifens ist einer der Anzeige. Oben ragt das Feld über den Rahmen hinaus.
SCALE, TOP, CELL = 0.75, 12, (180, 48)
FRAMES, FPS = 16, 8
#: So viel Mal die Menge, die Java in der ersten Phase nennt: Grundstock, ab der zweiten Phase dazu, in der letzten noch dazu
SHARES = (1.2, 0.8, 1.4)
BURST, BURST_FRAMES, BURST_FPS = 48, 8, 10
SOURCE = "src/main/java/io/github/sirschrolli/kingdomsatwar/client/boss/BossBarRenderer.java"


def styles() -> dict:
    """Leiste -> [(Art, Anzahl je Sekunde, Farben), …], aus dem Quelltext der Java-Mod."""
    text = (Path(os.environ["KAW_JAVA"]) / SOURCE).read_text(encoding="utf-8")
    motes = lambda part: [(kind, float(rate), [int(c, 16) for c in re.findall(r"0x([0-9A-Fa-f]{6})", colors)])  # noqa: E731
                          for kind, rate, colors in re.findall(r"new Motes\(Drift\.(\w+), ([\d.]+)f,([^)]*)\)", part)]
    out = {name: motes(rest) for name, rest in re.findall(r'STYLES\.put\("(\w+)", style\((.*?)\)\);', text, re.S)}
    for element, rest in re.findall(r"case (\w+) -> new Motes\[\] \{(.*?)\};", text):
        out[element.lower()] = out[f"mage_{element.lower()}"] = motes(rest)
    return out


def flicker(t: float) -> float:
    return 0.5 + 0.25 * math.sin(t) + 0.25 * math.sin(t * 2.7 + 1.3)


def birth(kind: str, r: random.Random) -> list:
    """[x, y, vx, vy, Lebensdauer, Breite] in Bildpunkten des Rahmens und Sekunden."""
    u, along = r.random, BAR_X + r.random() * BAR_W
    if kind in ("EMBER", "SHARD"):
        return [along, BAR_Y - 2 + u() * (BAR_H + 4), (u() - 0.5) * 5, -(7 + u() * 10) * (0.6 if kind == "SHARD" else 1), 0.8 + u() * 0.9, 1]
    if kind in ("SNOW", "LEAF", "CONFETTI"):
        return [along, 1 + u() * 8, (u() - 0.5) * 3, 9 + u() * 6 if kind == "CONFETTI" else 4.5 + u() * 4, 2.2 + u() * 1.2, 1]
    if kind == "SPARK":
        a, v = u() * math.tau, 22 + u() * 26
        return [along, BAR_Y + u() * BAR_H, math.cos(a) * v, math.sin(a) * v * 0.6, 0.25 + u() * 0.2, 1]
    if kind == "ARC":
        return [along, BAR_Y - 1, (u() - 0.5) * 28, -(16 + u() * 18), 0.5 + u() * 0.4, 1]
    if kind == "DUST":
        return [along, BAR_Y + BAR_H + 3, (u() - 0.5) * 3, 5 + u() * 6, 0.8 + u() * 0.5, 1]
    if kind == "DRIP":
        return [along, BAR_Y + BAR_H + 3, 0, 0.5, 1 + u() * 0.4, 1]
    if kind == "BUBBLE":
        return [along, BAR_Y + BAR_H + 2 + u() * 10, 0, -(6 + u() * 7), 1.4 + u() * 1.2, 1]
    if kind == "GUST":
        return [30 + u() * (FRAME_W - 50), 1 + u() * (FRAME_H - 2), 26 + u() * 22, (u() - 0.5) * 2, 0.45 + u() * 0.45, r.randint(2, 5)]
    if kind == "SMOKE":
        return [along, BAR_Y + u() * BAR_H, (u() - 0.5) * 3, -(3.5 + u() * 4), 1.6 + u() * 1.2, 1]
    if kind == "GLITCH":
        return [40 + u() * (FRAME_W - 44), 4 + u() * (FRAME_H - 8), 0, 0, 0.13 + u() * 0.2, r.randint(1, 5)]
    drift = [(u() - 0.5) * 4, -(1 + u() * 3)] if kind == "GLITTER" else [0, 0]
    return [34 + u() * (FRAME_W - 36), 1 + u() * (FRAME_H - 2), *drift, 0.6 + u() * 0.6, 1]


def path(kind: str, mote: list, seed: float, step=1 / 40) -> list:
    """Der Weg eines Teilchens: alle 1/40 Sekunde sein Ort."""
    x, y, vx, vy, life, _ = mote
    out, age = [], 0.0
    while age < life:
        out.append((x, y))
        age += step
        sway = math.sin(age * 3.2 + seed)
        if kind in ("EMBER", "SHARD"):
            vx += sway * 6 * step
        elif kind in ("SNOW", "LEAF"):
            vx = sway * 5
        elif kind == "CONFETTI":
            vx = sway * 7
        elif kind == "BUBBLE":
            vx = math.sin(age * 6 + seed) * 3.5
        elif kind == "GUST":
            vy = math.sin(age * 7 + seed) * 3
        elif kind in ("ARC", "BREAK", "DRIP"):
            vy += {"ARC": 70, "BREAK": 120, "DRIP": 26}[kind] * step
        elif kind == "SPARK":
            vx, vy = vx * (1 - 4 * step), vy * (1 - 4 * step)
        x, y = x + vx * step, y + vy * step
    return out


def mix(a: int, b: int, k: float) -> int:
    return sum(round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * k) << s for s in (16, 8, 0))


def shape(kind: str, k: float, age: float, seed: float, color: int, last: int, width: int) -> list:
    """Was zu malen ist: [(dx, dy, Breite, Höhe, Farbe, Deckkraft), …] in Bildpunkten der Anzeige."""
    fade = max(0.0, min(1.0, k * 6 + 0.25, (1 - k) * 3))
    if kind in ("EMBER", "ARC"):
        return [(0, 0, 1, 1, mix(color, last, k), 255 * fade * (0.7 + 0.3 * flicker(age * 9 + seed)))]
    if kind == "SHARD":
        return [(0, 0, 1, 1, color if k < 0.5 else last, 235 * fade)]
    if kind in ("LEAF", "CONFETTI"):
        wide = math.sin(age * 4 + seed) > 0 if kind == "LEAF" else int(age * 7 + seed) % 2 == 0
        return [(0, 0, 2 if wide else 1, 1 if wide else 2, color, 240 * fade)]
    if kind == "DRIP":
        return [(0, 0, 1, 1 if k < 0.3 else 2, color, 235 * fade)]
    if kind == "BUBBLE" and seed > 70:                       # eine große Blase: ein Ring mit Lichtpunkt
        return [(dx, dy, 1, 1, last, 210 * fade) for dx, dy in ((0, -1), (-1, 0), (1, 0), (0, 1))] + [(-1, -1, 1, 1, color, 210 * fade)]
    if kind == "SMOKE":
        size = 1 if k < 0.4 else 2
        return [(0, 0, size, size, color, 170 * fade * (1 - 0.6 * k))]
    if kind == "TWINKLE":                                     # ein funkelnder Stern (rund, kein Kreuz)
        glow = math.sin(k * math.pi)
        arms = [(dx, dy, 1, 1, color, 255 * glow * (0.55 if 0 in (dx, dy) else 0.3)) for dx in (-1, 0, 1) for dy in (-1, 0, 1) if dx or dy] if glow > 0.6 else []
        return [(0, 0, 1, 1, color, 255 * glow), *arms]
    if kind == "GLITTER":
        return [(0, 0, 1, 1, color, 255 * fade * (0.45 + 0.55 * flicker(age * 14 + seed)))]
    if kind == "GLITCH":
        return [(0, 0, width, 1, color, 235)]
    if kind == "GUST":
        return [(0, 0, width, 1, color, 200 * fade), (width, 0, 2, 1, color, 90 * fade)]
    return [(0, 0, 1, 1, color, (255 if kind == "SPARK" else 230) * fade)]


#: Was leuchtet, bekommt einen schwachen Hof: So klein die Punkte sind, man sieht sie glühen.
GLOWING = {"EMBER", "ARC", "SPARK", "GLITTER"}


def halo(parts: list) -> list:
    color, alpha = parts[0][4:]
    return [(dx, dy, 1, 1, color, alpha * (0.3 if 0 in (dx, dy) else 0.14)) for dx in (-1, 0, 1) for dy in (-1, 0, 1) if dx or dy] + parts


def dot(image: Image.Image, area: tuple, x: float, y: float, what: tuple) -> None:
    dx, dy, w, h, color, alpha = what
    left, top, right, bottom = area
    rgba = (*(color >> s & 255 for s in (16, 8, 0)), max(0, min(255, round(alpha))))
    if rgba[3] < 6:
        return
    for i in range(w):
        for j in range(h):
            at = (left + math.floor(x) + dx + i, top + math.floor(y) + dy + j)
            if left <= at[0] < right and top <= at[1] < bottom:
                image.alpha_composite(Image.new("RGBA", (1, 1), rgba), at)


def strip(motes: list, seed: str) -> Image.Image:
    """Drei Spalten (Grundstock, ab der zweiten Phase, in der letzten), darunter die Bilder eines nach dem anderen."""
    sheet, r, length = Image.new("RGBA", (CELL[0] * 3, CELL[1] * FRAMES)), random.Random(seed), FRAMES / FPS
    for column, share in enumerate(SHARES):
        for kind, rate, colors in motes:
            count = max(1, round(rate * share * length))
            for i in range(count):
                start, number = (i + r.random()) / count * length, r.random() * 100
                mote, color = birth(kind, r), colors[0] if kind in ("EMBER", "SHARD") else r.choice(colors)
                way, life = path(kind, mote, number), mote[4]
                for frame in range(FRAMES):
                    age = (frame / FPS - start) % length
                    while age < life:                        # wer länger lebt als der Streifen, ist mehrmals zu sehen
                        x, y = way[min(len(way) - 1, int(age * 40))]
                        area = (CELL[0] * column, CELL[1] * frame, CELL[0] * (column + 1), CELL[1] * (frame + 1))
                        parts = shape(kind, age / life, age, number, color, colors[-1], mote[5])
                        for what in halo(parts) if kind in GLOWING else parts:
                            dot(sheet, area, x * SCALE, (y + TOP) * SCALE, what)
                        age += length
    return sheet


def burst() -> Image.Image:
    """Ein Edelstein zerspringt: links weiße Splitter, rechts ein Ring aus Funken (die Oberfläche färbt ihn)."""
    sheet, r = Image.new("RGBA", (BURST * 2, BURST * BURST_FRAMES)), random.Random("splitter")
    for column, (kind, speed) in enumerate((("BREAK", 40), ("SPARK", 58))):
        for i in range(18):
            a, v, number = (i + r.random() * 0.6) / 18 * math.tau, speed * (0.6 + r.random() * 0.6), r.random() * 100
            mote = [0, 0, math.cos(a) * v, math.sin(a) * v - (22 if kind == "BREAK" else 0), 0.75 if kind == "BREAK" else 0.45 + r.random() * 0.2, 1]
            way = path(kind, mote, number)
            for frame in range(BURST_FRAMES):
                age = (frame + 0.3) / BURST_FPS
                if age >= mote[4]:
                    continue
                x, y = way[min(len(way) - 1, int(age * 40))]
                big = 2 if number > 55 or frame < 2 else 1
                dot(sheet, (BURST * column, BURST * frame, BURST * (column + 1), BURST * (frame + 1)), x * SCALE + BURST / 2, y * SCALE + BURST / 2, (0, 0, big, big, 0xFFFFFF, 255 * min(1, (1 - age / mote[4]) * 2.4)))
    return sheet


def bright(image: Image.Image) -> Image.Image:
    """Dasselbe Bild, ins Weiße gehoben – für den Glanz, der darüberzieht."""
    white = Image.blend(image.convert("RGB"), Image.new("RGB", image.size, "white"), 0.55)
    out = white.convert("RGBA")
    out.putalpha(image.getchannel("A").point(lambda a: round(a * 0.85)))
    return out


def run(ctx, folder: str, bars) -> dict:
    """Schreibt die Streifen; gibt zurück, welchen eine Leiste nimmt."""
    known, out, all_styles = {}, {}, styles()
    (ctx.rp / folder).mkdir(parents=True, exist_ok=True)

    def save(name, image):
        file = ctx.rp / folder / f"{name}.png"
        ctx._make_room(file)
        image.save(file, optimize=True)
        return f"{folder}/{name}"

    for bar in bars:
        motes = all_styles.get(bar)
        if not motes:
            ctx.warn(f"Leiste {bar}: in Java schwebt nichts um sie")
            motes = [("GLITTER", 2.0, [0xFFFFFF])]
        key = repr(motes)
        if key not in known:
            known[key] = save(f"schweben_{bar}", strip(motes, bar))
        out[bar] = known[key]
    save("splitter", burst())
    return out
