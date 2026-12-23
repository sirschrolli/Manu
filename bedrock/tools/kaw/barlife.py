"""Das Leben der Bossleisten (BossBarRenderer in Java): Glut, Flocken, Blätter, Blasen … schweben um die Leiste, je Phase mehr; ein zersprungener
Edelstein wirft Splitter. Bedrock kann an der Oberfläche nichts rechnen, darum zieht dort ein kleines Bild voller Punkte immer wieder durch ein Fenster
(auf, ab oder quer), andere funkeln an Ort und Stelle. Welche Leiste was umschwebt, steht im Quelltext der Java-Mod und wird dort gelesen."""
import math
import random
import re

from PIL import Image

from .common import ROOT

BAR_X, BAR_Y, BAR_W, BAR_H, FRAME_W, FRAME_H = 48, 18, 182, 9, 240, 44
#: Der Rahmen erscheint in drei Vierteln seiner Größe; ein Bildpunkt eines Punktebilds ist einer der Anzeige
SCALE, WIDE, HIGH = 0.75, 180, 48
#: So viel Mal die Menge, die Java in der ersten Phase nennt: Grundstock, ab der zweiten Phase dazu, in der letzten noch dazu
SHARES = (1.2, 1.0, 1.8)
#: Art -> (oben und unten des Fensters in Pixeln des Rahmens, wohin es zieht, Bildpunkte je Sekunde, wie lange ein Teilchen in Java lebt, schaukelt es?)
WAYS = {
    "EMBER": (-13, 27, "auf", 9, 1.25, True), "SHARD": (-13, 27, "auf", 6, 1.25, True), "SMOKE": (-11, 29, "auf", 4, 2.2, True), "BUBBLE": (-6, 42, "auf", 7, 2.0, True), "GLITTER": (-2, 46, "auf", 2, 0.9, False),
    "SNOW": (-2, 46, "ab", 5, 2.8, True), "LEAF": (-2, 46, "ab", 5, 2.8, True), "CONFETTI": (-2, 46, "ab", 9, 2.8, True), "ARC": (-9, 31, "ab", 11, 0.9, True), "DUST": (28, 52, "ab", 6, 1.1, False), "DRIP": (28, 52, "ab", 10, 1.2, False),
    "GUST": (0, 44, "quer", 30, 0.7, False), "TWINKLE": (0, 44, "funkelt", 0, 0.9, False), "SPARK": (2, 42, "zuckt", 0, 0.5, False), "GLITCH": (2, 42, "zuckt", 0, 0.5, False),
}
BURST, BURST_FRAMES, BURST_FPS = 48, 8, 10
SOURCE = "src/main/java/io/github/sirschrolli/kingdomsatwar/client/boss/BossBarRenderer.java"


def styles() -> dict:
    """Leiste -> [(Art, Anzahl je Sekunde, Farben), …], aus dem Quelltext der Java-Mod."""
    text = (ROOT / SOURCE).read_text(encoding="utf-8")
    motes = lambda part: [(kind, float(rate), [int(c, 16) for c in re.findall(r"0x([0-9A-Fa-f]{6})", colors)])  # noqa: E731
                          for kind, rate, colors in re.findall(r"new Motes\(Drift\.(\w+), ([\d.]+)f,([^)]*)\)", part)]
    out = {name: motes(rest) for name, rest in re.findall(r'STYLES\.put\("(\w+)", style\((.*?)\)\);', text, re.S)}
    for element, rest in re.findall(r"case (\w+) -> new Motes\[\] \{(.*?)\};", text):
        out[element.lower()] = out[f"mage_{element.lower()}"] = motes(rest)
    return out


def flicker(t: float) -> float:
    return 0.5 + 0.25 * math.sin(t) + 0.25 * math.sin(t * 2.7 + 1.3)


def path(mote: list, pull: float, drag: float, step=1 / 40) -> list:
    """Der Weg eines Splitters: alle 1/40 Sekunde sein Ort. `mote`: Ort, Bewegung, Lebensdauer; `pull` zieht hinab, `drag` bremst."""
    x, y, vx, vy, life = mote
    out, age = [], 0.0
    while age < life:
        out.append((x, y))
        age += step
        vx, vy = vx * (1 - drag * step), vy * (1 - drag * step) + pull * step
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


def dots(kind: str, rate: float, colors: list, share: float, r: random.Random) -> Image.Image:
    """Ein Bild voller Teilchen dieser Art; oben und unten (beim Wind: links und rechts) schließt es an sich selbst an."""
    top, bottom, way, _, life, _ = WAYS[kind]
    high, image = round((bottom - top) * SCALE), Image.new("RGBA", (WIDE, HIGH))
    left = 34 if way in ("funkelt", "zuckt", "quer") or kind == "GLITTER" else BAR_X
    right = 234 if left == 34 else BAR_X + BAR_W
    count = max(2, round(rate * share * life))
    for i in range(count):
        # gleichmäßig verteilt, aber nicht in Reih und Glied
        x, y = (left + (i + r.random()) / count * (right - left)) * SCALE, r.random() * high
        k, age, number = 0.12 + r.random() * 0.7, r.random() * 3, r.random() * 100
        if way == "funkelt":
            k = 0.5
        color, width = colors[0] if kind in ("EMBER", "SHARD", "ARC") else r.choice(colors), r.randint(2, 5) if kind == "GUST" else r.randint(1, 5)
        parts = shape(kind, k, age, number, color, colors[-1], width)
        for dx, dy, w, h, rgb, alpha in halo(parts) if kind in GLOWING else parts:
            for a in range(w):
                for b in range(h):
                    px, py = math.floor(x) + dx + a, math.floor(y) + dy + b
                    if way in ("auf", "ab"):
                        py %= high
                    if way == "quer":
                        px %= WIDE
                    if 0 <= px < WIDE and 0 <= py < high and alpha >= 6:
                        image.alpha_composite(Image.new("RGBA", (1, 1), (*(rgb >> s & 255 for s in (16, 8, 0)), min(255, round(alpha)))), (px, py))
    return image


def sheet(motes: list, seed: str) -> Image.Image:
    """Vier Felder: oben die erste Art (Grundstock, ab der zweiten Phase dazu), unten links die zweite Art, unten rechts die erste für die letzte Phase."""
    out, r = Image.new("RGBA", (WIDE * 2, HIGH * 2)), random.Random(seed)
    fields = [(motes[0], SHARES[0], (0, 0)), (motes[0], SHARES[1], (WIDE, 0)), (motes[0], SHARES[2], (WIDE, HIGH))] + ([(motes[1], SHARES[0], (0, HIGH))] if len(motes) > 1 else [])
    for (kind, rate, colors), share, at in fields:
        out.paste(dots(kind, rate, colors, share, r), at)
    return out


def burst() -> Image.Image:
    """Ein Edelstein zerspringt: links weiße Splitter, rechts ein Ring aus Funken (die Oberfläche färbt ihn)."""
    strip, r = Image.new("RGBA", (BURST * 2, BURST * BURST_FRAMES)), random.Random("splitter")
    for column, (kind, speed) in enumerate((("BREAK", 40), ("SPARK", 58))):
        for i in range(18):
            a, v, number = (i + r.random() * 0.6) / 18 * math.tau, speed * (0.6 + r.random() * 0.6), r.random() * 100
            falls = kind == "BREAK"
            mote = [0, 0, math.cos(a) * v, math.sin(a) * v - (22 if falls else 0), 0.75 if falls else 0.45 + r.random() * 0.2]
            way = path(mote, 120 if falls else 0, 0 if falls else 4)
            for frame in range(BURST_FRAMES):
                age = (frame + 0.3) / BURST_FPS
                if age >= mote[4]:
                    continue
                x, y = way[min(len(way) - 1, int(age * 40))]
                big = 2 if number > 55 or frame < 2 else 1
                dot(strip, (BURST * column, BURST * frame, BURST * (column + 1), BURST * (frame + 1)), x * SCALE + BURST / 2, y * SCALE + BURST / 2, (0, 0, big, big, 0xFFFFFF, 255 * min(1, (1 - age / mote[4]) * 2.4)))
    return strip


def bright(image: Image.Image) -> Image.Image:
    """Dasselbe Bild, ins Weiße gehoben – für den Glanz, der darüberzieht."""
    white = Image.blend(image.convert("RGB"), Image.new("RGB", image.size, "white"), 0.55)
    out = white.convert("RGBA")
    out.putalpha(image.getchannel("A").point(lambda a: round(a * 0.85)))
    return out


def controls(corner: dict) -> dict:
    """Die Steuerelemente: je Art eines, `$schweben` ist das Bild der Leiste, `$feld` das Feld darauf."""
    ui = {}

    def chain(name, kind, *steps, **more):
        """Bewegungen, die der Reihe nach immer wieder ablaufen: (von, bis, Sekunden)."""
        for i, (start, end, seconds) in enumerate(steps):
            ui[f"{name}_{i}"] = {"anim_type": kind, "easing": "linear", "duration": round(seconds, 2), "from": start, "to": end, "next": f"@kaw_bosse.{name}_{(i + 1) % len(steps)}", **more}

    chain("schaukelt", "offset", ([-1.5, 0], [1.5, 0], 1.3), ([1.5, 0], [-1.5, 0], 1.3), easing="in_out_sine")
    chain("funkelt", "alpha", (0.0, 1.0, 0.7), (1.0, 0.0, 0.7), easing="in_out_sine")
    chain("zuckt", "alpha", (1.0, 1.0, 0.1), (0.0, 0.0, 0.24), (0.8, 0.8, 0.07), (0.0, 0.0, 0.33))
    for kind, (top, bottom, way, speed, _, sways) in WAYS.items():
        high, move = round((bottom - top) * SCALE), f"zug_{kind.lower()}"
        image = lambda at, **more: {"type": "image", "texture": "$schweben", "uv": "$feld", "uv_size": [WIDE, high], "size": [WIDE, high], "offset": at, **corner, **more}  # noqa: B023, E731
        if way in ("auf", "ab", "quer"):
            size, length = ([WIDE * 2, high], WIDE) if way == "quer" else ([WIDE, high * 2], high)
            put = lambda far: [far, 0] if way == "quer" else [0, far]  # noqa: B023, E731
            begin, half, end = (0, -length / 2, -length) if way == "auf" else (-length, -length / 2, 0)
            chain(move, "offset", (put(begin), put(half), length / 2 / speed), (put(half), put(end), length / 2 / speed))
            more = {"alpha": "@kaw_bosse.funkelt_0"} if kind == "GLITTER" else {}
            inner = {"type": "panel", "size": size, "offset": f"@kaw_bosse.{move}_0", **corner, "controls": [{"eins": image([0, 0], **more)}, {"zwei": image(put(length), **more)}]}
            inside = [{"zug": inner}]
            if sways:
                inside = [{"schaukel": {"type": "panel", "size": size, "offset": "@kaw_bosse.schaukelt_0", **corner, "controls": inside}}]
        else:                                                # zwei Bilder, ein Stück versetzt, die sich abwechseln
            inside = [{"eins": image([0, 0], alpha=f"@kaw_bosse.{way}_0")}, {"zwei": image([11, 6], alpha=f"@kaw_bosse.{way}_{1 if way == 'funkelt' else 3}")}]
        ui[f"schwebt_{kind.lower()}"] = {"type": "panel", "size": [WIDE, high], "offset": [0, round(top * SCALE, 2)], "clips_children": True, "layer": 10, **corner, "controls": inside}
    return ui


def run(ctx, folder: str, bars) -> dict:
    """Schreibt die Bilder; gibt für jede Leiste zurück, welches sie nimmt und welche Arten darauf sind."""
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
            known[key] = save(f"schweben_{bar}", sheet(motes, bar))
        out[bar] = known[key], [kind for kind, _, _ in motes[:2]]
    save("splitter", burst())
    return out
