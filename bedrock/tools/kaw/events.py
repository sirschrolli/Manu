"""Himmel, Wetter und Ereignisse: der Bilderbogen der Himmelsteilchen (roter Mond, Korona, Sternschnuppe, die achtzehn Sternbilder aus Constellation.java),
die Schleier über dem ganzen Bild (Blutmond, Sandsturm, Schneesturm …), Karten der Wahrsagerin, Zeichen der Sternkarte und des Kalenders. Alles gezeichnet
oder aus den Bildern der Java-Mod; Tabellen für die Scripts stehen danach in `scripts/data/events.js`."""
import json
import re

import numpy as np
from PIL import Image, ImageFilter

from . import festival
from .common import MOD, ROOT

STEP = 78
JAVA = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar"
CELL = 128
COLUMNS, ROWS = 8, 6
#: Bildausschnitt eines Sternbilds: so viele Grad von der Mitte bis zum Rand (auch in events/stars.js)
REACH = 13.0


def rgb(value):
    return value >> 16 & 255, value >> 8 & 255, value & 255


def save(ctx, path, image):
    target = ctx.rp / f"textures/kaw/{path}.png"
    ctx._make_room(target)
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target, optimize=True)


def picture(color, alpha):
    """Aus Farbe (h, b, 3 oder ein Ton) und Deckkraft (h, b), beides 0 bis 1, wird ein Bild."""
    color = np.broadcast_to(np.asarray(color, float), (*alpha.shape, 3))
    return Image.fromarray(np.dstack([np.clip(color * 255, 0, 255), np.clip(alpha * 255, 0, 255)]).round().astype(np.uint8), "RGBA")


def grid(width, height=None):
    height = height or width
    y, x = np.mgrid[0:height, 0:width]
    return (x + 0.5) / width * 2 - 1, (y + 0.5) / height * 2 - 1


def noise(width, height, cells, seed):
    """Weiches Rauschen von 0 bis 1."""
    small = np.random.default_rng(seed).random((max(2, round(cells * height / width)), cells))
    image = Image.fromarray((small * 255).astype(np.uint8)).resize((width, height), Image.BICUBIC)
    return np.asarray(image, float) / 255


# ------------------------------------------------------------------------------------------------ Himmelsteilchen
def constellations():
    text = (JAVA / "sky/Constellation.java").read_text(encoding="utf-8")
    head = r"^    ([A-Z]+)\((-?[\d.]+)f, (-?[\d.]+)f, 0xFF([0-9A-F]{6}), MobEffects\.(\w+), (\d+),"
    found = []
    for m in re.finditer(head + r"\s*new float\[\]\[\] \{(\{.*?\})\},\s*new int\[\]\[\] \{(\{.*?\})\}\)", text, re.M | re.S):
        points, ties = ([[float(v) for v in p.split(",")] for p in re.findall(r"\{([^{}]+)\}", part)] for part in (m[7], m[8]))
        found.append({"id": m[1].lower(), "hour": float(m[2]), "tilt": float(m[3]), "color": int(m[4], 16), "blessing": m[5].lower(), "amplifier": int(m[6]),
                      "stars": points, "lines": [[int(a), int(b)] for a, b in ties]})
    assert len(found) == 18, f"{len(found)} Sternbilder gelesen statt 18"
    return found


def star_field(entry, size, reach, spread=1.0):
    """Die Sterne eines Sternbilds (Kern und Schein) und seine Linien als zwei Helligkeitsfelder."""
    y, x = np.mgrid[0:size, 0:size] + 0.5
    at = [((sx / reach + 1) * size / 2, (1 - sy / reach) * size / 2) for sx, sy in entry["stars"]]
    unit = size / 128 * spread
    glow, line = np.zeros((size, size)), np.zeros((size, size))
    for i, (cx, cy) in enumerate(at):
        big = 1.25 if i % 3 == 0 else 1.0
        d = np.hypot(x - cx, y - cy) / unit
        # Kern, weicher Schein und vier zarte Strahlen
        core = np.clip(2.1 * big - d, 0, 1)
        rays = np.exp(-np.abs(x - cx) / unit / 0.7) * np.exp(-np.abs(y - cy) / unit / (3.2 * big)) + np.exp(-np.abs(y - cy) / unit / 0.7) * np.exp(-np.abs(x - cx) / unit / (3.2 * big))
        glow = np.maximum(glow, np.clip(core + 0.5 * np.exp(-(d / (4.6 * big)) ** 2) + 0.55 * rays, 0, 1))
    for a, b in entry["lines"]:
        (ax, ay), (bx, by) = at[a], at[b]
        length = np.hypot(bx - ax, by - ay)
        if length < 6 * unit:
            continue
        ux, uy = (bx - ax) / length, (by - ay) / length
        along, across = (x - ax) * ux + (y - ay) * uy, np.abs((x - ax) * uy - (y - ay) * ux)
        inside = np.clip((along - 3.4 * unit) / unit, 0, 1) * np.clip((length - 3.4 * unit - along) / unit, 0, 1)
        line = np.maximum(line, inside * np.clip(1.15 - across / unit / 0.9, 0, 1))
    return glow, line


#: Der Vollmond, 16 mal 16 Punkte: + hell, . gewöhnlich, o x # die dunklen Meere
MOON = """
..+..ooo...+....
.+..oxxxo.....+.
....oxx#xo..oo..
..ooxxxxxo.oxxo.
.oxxoooxo..oxo..
.ox#xo.oo...o..+
.oxxo.....+.....
..oo..+.....oo..
......oo...oxxo.
.+...oxxo.ox##xo
....ox##xooxxxo.
...ooxxxxo.oooo.
..oxoooxo....+..
...oo..oo.......
.+......+..oo...
......+...oxo...
""".split()


def sky_atlas(ctx, stars):
    sheet = Image.new("RGBA", (COLUMNS * CELL, ROWS * CELL))

    def put(cell, image):
        sheet.paste(image, (cell % COLUMNS * CELL, cell // COLUMNS * CELL))

    x, y = grid(CELL)
    r = np.hypot(x, y)
    angle = np.arctan2(y, x)
    edge = np.clip((1 - r) * 8, 0, 1)
    # 0: weicher Schein
    put(0, picture(1.0, edge * (0.75 * np.exp(-(r / 0.42) ** 2) + 0.25 * (1 - np.clip(r, 0, 1)) ** 2)))
    # 1: der blutrote Vollmond – eckig und in Bildpunkten wie der Mond des Spiels, den er zudeckt
    tones = {".": (0.93, 0.22, 0.13), "o": (0.80, 0.14, 0.09), "x": (0.62, 0.08, 0.06), "#": (0.47, 0.05, 0.05), "+": (1.0, 0.36, 0.22)}
    moon = np.array([[tones[c] for c in row] for row in MOON])
    moon *= (1.04 - 0.16 * np.hypot(*np.meshgrid(np.linspace(-1, 1, 16), np.linspace(-1, 1, 16))) ** 2)[..., None]
    put(1, picture(moon.repeat(8, 0).repeat(8, 1), (np.maximum(np.abs(x), np.abs(y)) < 0.98) * 1.0))
    # 2: Korona um die schwarze Sonne (auch sie ist eckig) – ein scharfer Rand und lange, ungleiche Strahlen (Scheibe bis 0,34)
    square = (np.abs(x) ** 8 + np.abs(y) ** 8) ** (1 / 8)
    rng = np.random.default_rng(5)
    rays = sum(a * np.cos(k * angle + p) for k, a, p in zip((2, 3, 5, 9, 14, 23), (0.5, 0.35, 0.3, 0.22, 0.16, 0.12), rng.random(6) * 6.28))
    far = np.clip(square * 0.55 + r * 0.45 - 0.34, 0, None)
    corona = np.where(square > 0.33, np.exp(-far / (0.085 + 0.05 * (1 + rays))) * 0.85 + np.exp(-((square - 0.345) / 0.014) ** 2), 0) * edge
    put(2, picture(np.dstack([0.86 + 0.14 * corona, 0.9 + 0.1 * corona, np.ones_like(r)]), np.clip(corona, 0, 1)))
    # 3: Diamantring – der letzte Funke der Sonne
    ring = np.exp(-((square - 0.36) / 0.02) ** 2) * 0.8
    spark = np.hypot(x - 0.25, y + 0.25)
    flash = np.exp(-(spark / 0.12) ** 2) + 0.7 * np.exp(-np.abs(x - 0.25) / 0.02) * np.exp(-np.abs(y + 0.25) / 0.25) + 0.7 * np.exp(-np.abs(y + 0.25) / 0.02) * np.exp(-np.abs(x - 0.25) / 0.25)
    put(3, picture([1.0, 0.96, 0.86], np.clip(ring + flash + 0.35 * np.exp(-(spark / 0.35) ** 2), 0, 1) * edge))
    # 4: Schweif – der Kopf rechts, nach links verlöschend
    along = (x + 1) / 2
    thin = 0.03 + 0.22 * along ** 1.5
    tail = along ** 1.8 * np.exp(-(y / thin) ** 2) * np.clip((0.84 - x) * 8, 0, 1)
    head = np.exp(-(np.hypot(x - 0.76, y) / 0.12) ** 2)
    put(4, picture(np.dstack([np.ones_like(r), 0.86 + 0.14 * along, 0.72 + 0.28 * along ** 2]), np.clip(tail + head, 0, 1)))
    # 5: die dunkle Scheibe des Neumonds, eckig wie die Sonne, die sie zudeckt
    put(5, picture(1.0, np.clip((0.94 - np.maximum(np.abs(x), np.abs(y))) * 40, 0, 1)))
    # 6: ein funkelnder Stern
    cross = np.exp(-np.abs(x) / 0.035) * np.exp(-np.abs(y) / 0.28) + np.exp(-np.abs(y) / 0.035) * np.exp(-np.abs(x) / 0.28)
    put(6, picture(1.0, np.clip(np.exp(-(r / 0.1) ** 2) + cross + 0.3 * np.exp(-(r / 0.35) ** 2), 0, 1) * edge))
    # 7: Feuerball
    boil = noise(CELL, CELL, 9, 21)
    fire = np.clip(1.25 - r * (1.0 + 0.55 * boil), 0, 1)
    put(7, picture(np.dstack([np.ones_like(r), 0.35 + 0.65 * fire ** 1.4, 0.08 + 0.8 * fire ** 3]), np.clip(fire * 1.6, 0, 1) * edge))
    # ab 8: die Sterne der Sternbilder; ab 26: ihre Linien
    for i, entry in enumerate(stars):
        color = np.array(rgb(entry["color"])) / 255
        glow, line = star_field(entry, CELL, REACH)
        put(8 + i, picture(np.clip(color * 0.55 + 0.45 + glow[..., None] ** 3 * 0.5, 0, 1), glow))
        put(26 + i, picture(1.0, line))
    # 44: Lichtstrahl (über die ganze Breite), 45: Warnkreis am Boden, 46: Wimpelstück, 47: Feuerwerksfunke
    put(44, picture(1.0, np.clip(np.exp(-(y / 0.16) ** 2) + 0.35 * np.exp(-(y / 0.5) ** 2), 0, 1) * np.clip((1 - np.abs(y)) * 8, 0, 1)))
    put(45, picture(1.0, np.clip(np.exp(-((r - 0.9) / 0.05) ** 2) + 0.35 * np.exp(-((r - 0.62) / 0.03) ** 2) + np.where(r < 0.9, 0.10 + 0.14 * r ** 3, 0), 0, 1)))
    put(46, picture(1.0, ((np.abs(x) < 0.8 * (1 - y) / 2) & (np.abs(y) < 0.96)) * 1.0))
    put(47, picture(1.0, np.clip(np.exp(-(r / 0.22) ** 2) * 1.3 + 0.25 * np.exp(-(r / 0.55) ** 2), 0, 1) * edge))
    save(ctx, "particle/sky", sheet)


def star_icons(ctx, stars):
    """Je Sternbild ein Bild für die Sternkarte: gefunden (in seiner Farbe) und noch unbekannt (blasse Punkte)."""
    size = 96
    x, y = grid(size)
    night = np.dstack([0.05 + 0.03 * (1 - y), 0.07 + 0.05 * (1 - y), 0.16 + 0.10 * (1 - y)])
    rng = np.random.default_rng(3)
    dust = np.zeros((size, size))
    for _ in range(46):
        dust[rng.integers(3, size - 3), rng.integers(3, size - 3)] = rng.uniform(0.15, 0.5)
    frame = np.maximum(np.abs(x), np.abs(y))
    border = (frame > 0.93)[..., None] * np.array([0.72, 0.56, 0.28]) * (0.9 - 0.25 * y)[..., None]
    for entry in stars:
        color = np.array(rgb(entry["color"])) / 255
        glow, line = star_field(entry, size, REACH * 1.05, 1.35)
        for name, strength, tint, ties in ((entry["id"], 1.0, color, 0.75), (entry["id"] + "_dim", 0.45, np.array([0.72, 0.75, 0.9]), 0.0)):
            bright = night + dust[..., None] + (glow * strength)[..., None] * (tint * 0.6 + 0.4) + (line * ties)[..., None] * tint
            save(ctx, f"gui/stars/{name}", picture(np.where(frame[..., None] > 0.93, border, bright), np.ones((size, size))))


# ------------------------------------------------------------------------------------------------ Schleier über dem Bild
#: Alle Schleier (scripts/events/veil.js). Sie werden kurz nach dem Betreten geladen (spiele.py): Sonst fehlte der nächste beim ersten Wechsel einen Augenblick lang
VEILS = ("rot", *(f"dunkel{i}" for i in range(1, 5)), "sand", "sandrot", "schnee", "asche", "brennen", "fleder", "durst", *(f"stein{i}" for i in range(1, 5)))


def stone_crust(ctx):
    """Der Blick des Basilisken (scripts/mobs/stone.js; Java: BasiliskClient): Je mehr Stein in einem steckt, desto weiter kriecht die Kruste vom Rand herein. Drei Stufen,
    und ganz versteinert liegt dazu ein grauer Film über allem."""
    crust = Image.open(ctx.source(f"assets/{MOD}/textures/misc/stone_gaze.png")).convert("RGBA")
    w, h = crust.size
    for step, share in enumerate((0.225, 0.45, 0.675, 1.0), 1):
        grow = 1 + (1 - share) * 0.95
        a, b = w / grow, h / grow                                                              # größer als der Bildschirm: Zu sehen ist nur die Mitte
        seen = crust.resize((320, 180), Image.BILINEAR, box=((w - a) / 2, (h - b) / 2, (w + a) / 2, (h + b) / 2))
        seen.putalpha(seen.getchannel("A").point(lambda v, f=min(1.0, 0.3 + share * 0.8): round(v * f)))
        save(ctx, f"gui/veil/stein{step}", Image.alpha_composite(Image.new("RGBA", seen.size, (128, 126, 118, 80)), seen) if share == 1 else seen)


def veils(ctx):
    w, h = 320, 180
    x, y = grid(w, h)
    corner = np.clip((np.abs(x) ** 2.4 + np.abs(y) ** 2.4) / 1.7, 0, 1)                      # 0 in der Mitte, 1 in den Ecken
    cloud = noise(w, h, 9, 31) * 0.6 + noise(w, h, 25, 32) * 0.4
    streak = np.asarray(Image.fromarray((noise(w, h, 64, 33) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(1)).resize((w // 8, h)).resize((w, h), Image.BICUBIC), float) / 255

    def put(name, color, alpha):
        assert name in VEILS, name
        save(ctx, f"gui/veil/{name}", picture(color, alpha))

    put("rot", [0.42, 0.0, 0.03], 0.13 + 0.42 * corner)
    for step, dark in enumerate((0.10, 0.20, 0.32, 0.44), 1):
        put(f"dunkel{step}", [0.02, 0.03, 0.10], dark + 0.14 * corner)
    for name, color in (("sand", np.array([0.86, 0.70, 0.45])), ("sandrot", np.array([0.76, 0.42, 0.24]))):
        put(name, color * (0.86 + 0.2 * cloud)[..., None], 0.10 + 0.14 * streak + 0.42 * corner * (0.6 + 0.6 * cloud))
    rime = np.clip(corner * 1.5 - 0.55 + (cloud - 0.5) * 0.9, 0, 1)                             # Reif wächst von den Rändern herein
    put("schnee", np.array([0.90, 0.95, 1.0]) * (0.92 + 0.08 * cloud)[..., None], np.clip(0.07 + 0.08 * streak + 0.75 * rime, 0, 0.92))
    put("asche", np.array([0.32, 0.30, 0.30]) * (0.8 + 0.4 * cloud)[..., None], 0.10 + 0.36 * corner)
    ember = np.clip(corner * 1.35 - 0.2 + (cloud - 0.5) * 0.7, 0, 1)
    put("brennen", np.dstack([np.ones((h, w)), 0.34 + 0.5 * ember * cloud, np.full((h, w), 0.05)]), 0.72 * ember ** 1.3)
    put("fleder", [0.10, 0.02, 0.10], 0.06 + 0.62 * corner ** 1.4)
    put("durst", [0.30, 0.0, 0.05], 0.55 * np.clip(corner * 1.3 - 0.25, 0, 1))
    stone_crust(ctx)
    save(ctx, "gui/veil/aus", Image.new("RGBA", (4, 4)))


# ------------------------------------------------------------------------------------------------ Karten und Zeichen
def squared(image, size):
    """Mittig auf ein durchsichtiges Quadrat (Knöpfe ziehen Bilder sonst in die Breite), in ganzen Vielfachen vergrößert."""
    out = Image.new("RGBA", (size, size))
    out.alpha_composite(image, ((size - image.width) // 2, (size - image.height) // 2))
    return out


def tarot_cards(ctx):
    text = (JAVA / "fortune/TarotCard.java").read_text(encoding="utf-8")
    cards = []
    for m in re.finditer(r"^ {4}([A-Z_]+)\((\d+), (true|false), (?:null|\(\) -> MobEffects\.(\w+)), 0x([0-9A-F]{6})\)", text, re.M):
        cards.append({"id": m[1].lower(), "number": int(m[2]), "blessing": m[3] == "true", "effect": m[4].lower() if m[4] else None, "color": int(m[5], 16)})
    assert len(cards) == 12, f"{len(cards)} Karten gelesen statt 12"
    for name in [c["id"] for c in cards] + ["back"]:
        source = Image.open(ctx.source(f"assets/{MOD}/textures/gui/tarot/{name}.png")).convert("RGBA")
        save(ctx, f"gui/tarot/{name}", source)
        save(ctx, f"gui/tarot/{name}_icon", squared(source, 108))
    return cards


def vampire_icons(ctx):
    """Zeichen des Vampirs für Knöpfe (32 Punkte): aus den Bildern der Java-Mod, der Lebensraub als Herz gezeichnet."""
    sprite = lambda name: Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/vampire/{name}.png")).convert("RGBA")
    twice = lambda image: image.resize((image.width * 2, image.height * 2), Image.NEAREST)
    heart = ["..##...##..", ".#oo#.#oo#.", "#oWooooooo#", "#ooooooooo#", "#ooooooooo#", ".#ooooooo#.", "..#ooooo#..", "...#ooo#...", "....#o#....", ".....#....."]
    tones = {"#": (58, 6, 14, 255), "o": (200, 26, 40, 255), "W": (255, 150, 150, 255), ".": (0, 0, 0, 0)}
    drawn = Image.fromarray(np.array([[tones[c] for c in row] for row in heart], np.uint8), "RGBA")
    wings = sprite("emblem")
    for name, image in {"emblem": wings, "bat": wings, "shadow_wings": wings, "bloodthirst": sprite("drop_full"), "sunskin": sprite("sun"), "night_hunter": sprite("moon"), "life_drain": drawn}.items():
        save(ctx, f"gui/vampire/{name}", squared(twice(image), 34))


def season_icons(ctx):
    """Zeichen der vier Jahreszeiten (Blüte, Sonne, Blatt, Flocke), 32 Punkte, in Pixeln gezeichnet."""
    size = 32
    x, y = grid(size)
    r, a = np.hypot(x, y), np.arctan2(y, x)

    def layer(*parts):
        color, alpha = np.zeros((size, size, 3)), np.zeros((size, size))
        for mask, tone in parts:
            color[mask], alpha[mask] = np.array(tone), 1
        return picture(color, alpha)

    petals = r < 0.55 + 0.28 * np.cos(5 * (a + np.pi / 2))
    spring = layer((r < 0.62 + 0.30 * np.cos(5 * (a + np.pi / 2)), (0.72, 0.28, 0.46)), (petals, (1.0, 0.68, 0.82)), (petals & (r < 0.36), (1.0, 0.84, 0.92)), (r < 0.2, (1.0, 0.82, 0.26)))
    rays = np.cos(8 * a) > 0.35
    summer = layer((rays & (r < 0.97) & (r > 0.6), (1.0, 0.72, 0.16)), (r < 0.58, (0.90, 0.52, 0.08)), (r < 0.5, (1.0, 0.84, 0.24)), (np.hypot(x + 0.14, y + 0.14) < 0.24, (1.0, 0.95, 0.62)))
    # ein Ahornblatt aus fünf Lappen mit Stiel
    lobes = np.max([np.clip(1 - np.abs(np.angle(np.exp(1j * (a - c)))) / w, 0, 1) * reach for c, w, reach in
                    ((-np.pi / 2, 0.5, 0.95), (-0.55, 0.42, 0.9), (-np.pi + 0.55, 0.42, 0.9), (0.45, 0.4, 0.62), (np.pi - 0.45, 0.4, 0.62))], axis=0)
    leaf = r < np.maximum(lobes, 0.32)
    autumn = layer(((np.abs(x) < 0.07) & (y > 0) & (y < 0.95), (0.50, 0.26, 0.10)), (leaf, (0.86, 0.38, 0.10)), (leaf & (x < 0) & (r > 0.1), (0.95, 0.52, 0.16)), (leaf & (np.abs(x) < 0.05), (0.62, 0.24, 0.06)))
    arms = np.zeros((size, size), bool)
    for k in range(6):
        c, s = np.cos(k * np.pi / 3 + np.pi / 6), np.sin(k * np.pi / 3 + np.pi / 6)
        along, across = x * c + y * s, x * s - y * c
        arms |= (along > 0) & (along < 0.94) & (np.abs(across) < 0.075)
        for spot in (0.42, 0.68):
            arms |= (along > spot) & (along < spot + 0.24) & (np.abs(np.abs(across) - (along - spot)) < 0.07)
    winter = layer((arms, (0.74, 0.90, 1.0)), (arms & (r < 0.3), (0.95, 0.99, 1.0)))
    for name, image in (("spring", spring), ("summer", summer), ("autumn", autumn), ("winter", winter)):
        save(ctx, f"gui/season/{name}", image)


# ------------------------------------------------------------------------------------------------ Bewohner der Vampirdörfer, Geister des Geisterdorfs
def load(ctx, path):
    file = ctx.rp / path
    if not file.is_file():
        ctx.warn(f"events: {path} fehlt (Schritt entities nicht gebaut?)")
        return None
    return json.loads(file.read_text(encoding="utf-8"))


def look(value=None):
    return "query.property('kingdomsatwar:look')" + ("" if value is None else f" == {value}")


def vampire_villagers(ctx):
    """Wer im Vampirdorf wohnt: dieselbe Gestalt, aber bleich, in dunkler Tracht und mit roten Augen, die von selbst leuchten. Die Eigenschaft
    `kingdomsatwar:vampire` (events/vampire/villages.js) wählt den zweiten Zeichner."""
    client, drawing = load(ctx, "entity/villager.entity.json"), load(ctx, "render_controllers/villager.render_controllers.json")
    if not client or not drawing:
        return
    looks = json.loads(re.search(r"export const LOOKS = (\{.*\});", (ctx.bp / "scripts/data/looks.js").read_text(encoding="utf-8"))[1])["villager"]
    body = client["minecraft:client_entity"]["description"]
    names = {}
    for i, (key, *_) in enumerate(looks):
        trade, variant = key.split("/")
        name = f"{trade}_{min(int(variant), 2) + 1}"
        source = ctx.source(f"assets/{MOD}/textures/entity/villager/vampire/{name}.png")
        eyes = ctx.source(f"assets/{MOD}/textures/entity/villager/vampire/{name}_glow.png")
        if source is None:
            name = names[0]
        elif name not in names.values():
            skin, light = (np.asarray(Image.open(f).convert("RGBA")).copy() for f in (source, eyes or source))
            if eyes:
                # „entity_emissive_alpha“: je durchsichtiger eine Bildstelle, desto heller leuchtet sie von selbst (null hieße: ein Loch)
                skin[light[..., 3] > 127] = [*light[light[..., 3] > 127][0][:3], 8]
            save(ctx, f"entity/villager/vampire/{name}", Image.fromarray(skin, "RGBA"))
        names[i] = name
        body["textures"][f"vampire{i}"] = f"textures/kaw/entity/villager/vampire/{name}"
    body["materials"]["vampire"] = "entity_emissive_alpha"
    night = "query.property('kingdomsatwar:vampire')"
    body["render_controllers"] = [{"controller.render.kaw.villager": f"!{night}"}, {"controller.render.kaw.villager_vampire": night}]
    plain = drawing["render_controllers"]["controller.render.kaw.villager"]
    ctx.write("rp", "entity/villager.entity.json", client)
    ctx.write("rp", "render_controllers/villager_vampire.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {"controller.render.kaw.villager_vampire": {
        **{k: v for k, v in plain.items() if k not in ("materials", "textures", "arrays")}, "materials": [{"*": "Material.vampire"}],
        "arrays": {"textures": {"Array.vampire": [f"Texture.vampire{i}" for i in range(len(looks))]}}, "textures": [f"Array.vampire[{look()}]"]}}})


#: Die Geister von Nebelgrund (Reihenfolge wie in VillageGhost.java) und was jeder trägt
GHOSTS = {"mayor": "cap feather pouch", "baker": "tall_hat flap_front flap_back long_hair", "smith": "flap_front", "child": "hood", "priest": "flap_front flap_back"}
PIECES = "feather cap tall_hat long_hair brim crown satchel flap_front pouch flap_back scroll hood".split()


def village_ghosts(ctx):
    """Fünf Gestalten statt einer: bleich, halb durchsichtig, von innen leuchtend; sie schweben eine Handbreit über dem Boden, das Kind ist kleiner. Bei Tag
    zeichnet sie niemand; beim Abschied verblassen sie."""
    client = load(ctx, "entity/village_ghost.entity.json")
    if not client:
        return
    body = client["minecraft:client_entity"]["description"]
    for name in GHOSTS:
        skin = np.asarray(Image.open(ctx.source(f"assets/{MOD}/textures/entity/ghost/village_ghost_{name}.png")).convert("RGBA"), float) * [230 / 255, 244 / 255, 1, 170 / 255]
        save(ctx, f"entity/ghost/village_ghost_{name}", Image.fromarray(skin.round().astype(np.uint8), "RGBA"))
    body["textures"] = {"default": "textures/kaw/entity/ghost/village_ghost_mayor", **{f"look{i}": f"textures/kaw/entity/ghost/village_ghost_{name}" for i, name in enumerate(GHOSTS)}}
    body["geometry"] = {"default": "geometry.kaw.villager"}
    body["animations"] = {"idle": body["animations"]["idle"], "look": body["animations"]["look"], "hover": "animation.kaw.village_ghost.hover"}
    body["scripts"] = {"initialize": ["variable.fade = 1.0;"],
                       "pre_animation": ["variable.fade = math.clamp(variable.fade + (query.property('kingdomsatwar:farewell') ? -query.delta_time / 3.5 : query.delta_time), 0, 1);"],
                       "animate": ["idle", "look", "hover"]}
    body["render_controllers"] = [{"controller.render.kaw.village_ghost": "query.property('kingdomsatwar:shown')"}]
    ctx.write("rp", "entity/village_ghost.entity.json", client)
    ctx.write("rp", "animations/village_ghost_hover.animation.json", {"format_version": "1.8.0", "animations": {"animation.kaw.village_ghost.hover": {"loop": True, "bones": {"root": {
        # verkleinert wird um den Hals (Höhe 24), darum rückt das Kind so weit herunter, dass seine Füße wieder unten sind
        "position": [0, f"2.9 + math.sin(query.life_time * 80.0) * 0.96 - ({look(3)} ? 9.12 : 0.0)", 0], "scale": f"{look(3)} ? 0.62 : 1.0"}}}}})
    worn = {piece: [i for i, wear in enumerate(GHOSTS.values()) if piece in wear.split()] for piece in PIECES}
    ctx.write("rp", "render_controllers/village_ghost.render_controllers.json", {"format_version": "1.8.0", "render_controllers": {"controller.render.kaw.village_ghost": {
        "arrays": {"textures": {"Array.look": [f"Texture.look{i}" for i in range(len(GHOSTS))]}}, "geometry": "Geometry.default", "materials": [{"*": "Material.default"}],
        "textures": [f"Array.look[{look()}]"], "ignore_lighting": True, "color": {"r": 1.0, "g": 1.0, "b": 1.0, "a": "variable.fade"},
        "part_visibility": [{"*": True}, *({piece: " || ".join(f"({look(i)})" for i in who) or False} for piece, who in worn.items())]}}})


#: Lichter von Minecraft, an denen der Schnee schmilzt
LIGHTS = """beacon campfire soul_campfire torch soul_torch copper_torch redstone_torch underwater_torch lantern soul_lantern copper_lantern exposed_copper_lantern weathered_copper_lantern
oxidized_copper_lantern waxed_copper_lantern waxed_exposed_copper_lantern waxed_weathered_copper_lantern waxed_oxidized_copper_lantern end_rod fire soul_fire lava flowing_lava magma glowstone
shroomlight sea_lantern lit_blast_furnace lit_furnace lit_smoker lit_pumpkin lit_redstone_lamp ochre_froglight pearlescent_froglight verdant_froglight""".split()


def lights(ctx):
    """Kennungen aller Lichter: die von Minecraft und die eigenen Blöcke, die hell genug leuchten."""
    own = []
    for file in sorted((ctx.bp / "blocks").glob("*.json")):
        block = json.loads(file.read_text(encoding="utf-8")).get("minecraft:block", {})
        values = [part.get("components", {}).get("minecraft:light_emission", 0) for part in (block, *block.get("permutations", []))]
        if max((v for v in values if isinstance(v, (int, float))), default=0) >= 12:
            own.append(f"{MOD}:{file.stem}")
    return [*(f"minecraft:{name}" for name in LIGHTS), *own]


def names(ctx):
    """Namen, die über Köpfen oder an Gegenständen stehen: Das Spiel übersetzt sie nicht, darum bekommt jedes Script beide Fassungen (deutsch, englisch)."""
    keys = [f"entity.{MOD}.village_ghost.{name}" for name in GHOSTS] + [f"item.{MOD}.map.expedition.{n}" for n in (2, 3, 4)] + [f"book.{MOD}.expedition.{n}.title" for n in (1, 2, 3, 4)]
    return {key: [ctx.name(key), ctx.name(key, "en_US")] for key in keys}


def run(ctx):
    stars = constellations()
    sky_atlas(ctx, stars)
    star_icons(ctx, stars)
    veils(ctx)
    cards = tarot_cards(ctx)
    season_icons(ctx)
    vampire_icons(ctx)
    vampire_villagers(ctx)
    village_ghosts(ctx)
    feasts = festival.build(ctx)
    ctx.write("bp", "scripts/data/events.js", "// Erzeugt von tools/kaw/events.py – nicht von Hand ändern.\n"
              f"/** Die Sternbilder in der Reihenfolge der Java-Mod: hour/tilt (Grad), Farbe, Segen. */\nexport const CONSTELLATIONS = {json.dumps([{k: v for k, v in s.items() if k not in ('stars', 'lines')} for s in stars])};\n"
              f"/** So viele Grad reicht das Bild eines Sternbilds von der Mitte bis zum Rand. */\nexport const REACH = {REACH};\n"
              f"/** Die Karten der Wahrsagerin. */\nexport const TAROT = {json.dumps(cards)};\n"
              f"/** Die vier Feste: Jahreszeit, Farben der Wimpel. */\nexport const FESTIVALS = {json.dumps([{k: v for k, v in f.items() if k != 'string'} for f in feasts])};\n"
              f"/** Blöcke, an denen der Schnee schmilzt. */\nexport const LIGHTS = {json.dumps(lights(ctx))};\n"
              f"/** Namen für Köpfe und Gegenstände, deutsch und englisch (siehe spoken in events/words.js). */\nexport const NAMES = {json.dumps(names(ctx), ensure_ascii=False)};\n")
    ctx.report(f"{len(stars)} Sternbilder, {len(cards)} Karten")
