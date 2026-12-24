"""Bilder für den Helden: Zeichen der Fenster, die Heldenleiste am Bildschirm (Erfahrung, Mana, Herzen in Schichten) – gezeichnet aus den Bildern
der Java-Mod. Herzen und Rüstung liegen je Punktzahl als fertige Reihe vor, die Zahl links davon gleich mit darin (`h047` Herzen, `g…` vergiftet, `d…` verdorrt,
`f…` durchgefroren, `k04` goldene, `r27` Rüstung): Die Nachricht wählt das Bild, und alles sitzt auf den Bildpunkt genau. Jeder Name beginnt mit einem
Buchstaben – aus reinen Ziffern machte das Gerät eine Zahl und fände das Bild nicht. Wie daraus die Leiste wird: leiste.py.
"""
from PIL import Image, ImageChops, ImageDraw

from . import leiste
from .common import MOD

GUI = "textures/kaw/gui/hero"
#: Farben der Herzen-Schichten, wie in client/hero/HeroHearts (die erste ist das gewohnte Rot)
TIERS = [0xFF5A5A, 0xFFA040, 0xFF5CAA, 0xB46CFF, 0x5A90FF, 0x3FE0F0, 0x46E07E, 0xF4F4FF]
#: Vergiftet und verdorrt färbt sich die ganze Reihe (wie bei Minecraft)
SICK = {"g": 0xA9B52E, "d": 0x746B66, "f": 0x9FDDF6}
#: … und die der Rüstung (client/hero/HeroArmor): silbern, golden, diamantblau, violett
ARMOR = [0xD8DCE6, 0xFFC43A, 0x66E8F5, 0xB46CFF]
GOLD = 0xF2C14E
#: Bis so viele Punkte gibt es Reihen (scripts/hero/hud.js: MOST, ILL, GOLDEN, PLATES)
MOST, ILL, GOLDEN, PLATES = 200, 100, 40, 80
#: So breit ist das Feld für die Zahl links einer Reihe, samt Abstand
NUMBER = 27
#: Kräftige Ziffern, so hoch wie die Schrift des Spiels, selbst gesetzt (zwei Bildpunkte dick: So liest man sie auch im Kampf aus dem Augenwinkel)
DIGITS = {
    "0": (".####.", "##..##", "##..##", "##..##", "##..##", "##..##", ".####."), "1": ("..##..", ".###..", "..##..", "..##..", "..##..", "..##..", "######"),
    "2": (".####.", "##..##", "....##", "..###.", ".##...", "##....", "######"), "3": (".####.", "##..##", "....##", "..###.", "....##", "##..##", ".####."),
    "4": ("...###", "..####", ".##.##", "##..##", "######", "....##", "....##"), "5": ("######", "##....", "#####.", "....##", "....##", "##..##", ".####."),
    "6": ("..###.", ".##...", "##....", "#####.", "##..##", "##..##", ".####."), "7": ("######", "##..##", "....##", "...##.", "..##..", "..##..", "..##.."),
    "8": (".####.", "##..##", "##..##", ".####.", "##..##", "##..##", ".####."), "9": (".####.", "##..##", "##..##", ".#####", "....##", "...##.", ".###.."),
    ".": ("..", "..", "..", "..", "..", "##", "##"),
}


def rgb(value: int) -> tuple[int, int, int]:
    return value >> 16 & 255, value >> 8 & 255, value & 255


def mix(a, b, f: float):
    return tuple(round(x + (y - x) * f) for x, y in zip(a, b))


def sprite(ctx, name: str) -> Image.Image:
    return Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/{name}.png")).convert("RGBA")


def save(ctx, name: str, image: Image.Image) -> str:
    target = ctx.rp / f"{GUI}/{name}.png"
    ctx._make_room(target)
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target, optimize=True)
    return f"{GUI}/{name}"


def square(image: Image.Image, size: int = 0) -> Image.Image:
    """Mittig auf ein Quadrat gesetzt (Knöpfe ziehen Bilder sonst in die Breite)."""
    side = max(size, *image.size)
    out = Image.new("RGBA", (side, side))
    out.alpha_composite(image, ((side - image.width) // 2, (side - image.height) // 2))
    return out


def plain_shield(shield: Image.Image) -> Image.Image:
    """Die Eiserne Haut ohne das Kreuzmuster auf dem Schild: Die hellen Leisten werden aus ihren Nachbarn übermalt."""
    out = shield.copy()
    for y in range(4, 20):                                           # die senkrechte Leiste
        left, right = shield.getpixel((9, y)), shield.getpixel((12, y))
        out.putpixel((10, y), mix(left, right, 1 / 3))
        out.putpixel((11, y), mix(left, right, 2 / 3))
    above, below = 8, 11                                             # die waagrechte
    for x in range(4, 19):
        a, b = out.getpixel((x, above)), out.getpixel((x, below))
        for i, y in enumerate((9, 10), 1):
            out.putpixel((x, y), mix(a, b, i / 3))
    return out


def tint(image: Image.Image, color: int, strength: float = 1.0) -> Image.Image:
    """Färbt ein graues Bild (wie Minecraft es mit einer Farbe multipliziert)."""
    r, g, b = rgb(color)
    out = image.copy()
    for y in range(out.height):
        for x in range(out.width):
            p = out.getpixel((x, y))
            if p[3]:
                out.putpixel((x, y), (*(round(v * (1 - strength + strength * c / 255)) for v, c in zip(p, (r, g, b))), p[3]))
    return out


def frame(color, wide=101, high=6) -> Image.Image:
    """Eine leere Leiste: dunkles Feld mit schwarzem Rand, oben ein Hauch Schatten."""
    image = Image.new("RGBA", (wide, high), (*color, 235))
    pen = ImageDraw.Draw(image)
    pen.line((1, 1, wide - 2, 1), (*mix(color, (0, 0, 0), 0.35), 235))
    pen.rectangle((0, 0, wide - 1, high - 1), None, (9, 8, 14, 255))
    return image


def filling(color: int) -> Image.Image:
    """Ein Bildpunkt breit: Der Bildschirm zieht es auf die Länge der Leiste und schneidet rechts ab, was fehlt. Oben hell, unten satt."""
    base, image = rgb(color), Image.new("RGBA", (1, 4))
    for row, tone in enumerate((mix(base, (255, 255, 255), 0.55), mix(base, (255, 255, 255), 0.15), base, mix(base, (0, 0, 0), 0.28))):
        image.putpixel((0, row), (*tone, 255))
    return image


def grown(shape: Image.Image, corners=False) -> Image.Image:
    """Ein Umriss, ringsum einen Bildpunkt breiter."""
    out = shape.copy()
    for dx in (-1, 0, 1):
        for dy in (-1, 0, 1):
            if (dx, dy) != (0, 0) and (corners or not dx or not dy):
                out = ImageChops.lighter(out, ImageChops.offset(shape, dx, dy))
    return out


def outlined(image: Image.Image, color=(18, 10, 16)) -> Image.Image:
    """Mit dunklem Rand, damit es auch vor Schnee und hellem Himmel steht."""
    edge = Image.new("RGBA", image.size, (*color, 0))
    edge.putalpha(grown(image.getchannel("A").point(lambda a: 255 if a else 0)))
    edge.alpha_composite(image)
    return edge


def count(text: str, color: int) -> Image.Image:
    """Die Zahl neben einer Reihe, rechtsbündig in ihrem Feld: fast weiß, nach unten in der Farbe der Reihe, dunkel umrandet wie die Stufe über der
    Erfahrungsleiste."""
    image, base, x = Image.new("RGBA", (NUMBER, 9)), rgb(color), NUMBER - 3
    for letter in reversed(text):
        rows = DIGITS[letter]
        x -= len(rows[0])
        for y, row in enumerate(rows):
            for i, c in enumerate(row):
                if c == "#":
                    image.putpixel((x + i, y + 1), (*mix(mix(base, (255, 255, 255), 0.85), mix(base, (255, 255, 255), 0.2), y / 6), 255))
        x -= 1
    return outlined(image)


def halves(points: int) -> str:
    """Punkte als Herzen: 47 -> „23.5“ (der Punkt ist so klein, dass er auch als Komma durchgeht)."""
    return f"{points // 2}{'.5' if points % 2 else ''}"


def row(text: str, color: int, icons: Image.Image) -> Image.Image:
    """Zahl und Reihe, darunter ein leerer Bildpunkt: So stehen mehrere Reihen im gewohnten Abstand übereinander."""
    image = Image.new("RGBA", (NUMBER + 81, 10))
    image.alpha_composite(count(text, color))
    image.alpha_composite(icons, (NUMBER, 0))
    return image


def hearts(full: Image.Image, half: Image.Image, shine: Image.Image, count: int, color: int, below: int | None = None) -> Image.Image:
    """Zehn Herzen, davon `count` halbe in dieser Farbe; darunter liegt die volle Schicht davor (`below`) oder leere Fassungen."""
    image, empty = Image.new("RGBA", (81, 9)), Image.new("RGBA", full.size, (52, 30, 40, 0))
    empty.putalpha(full.getchannel("A").point(lambda a: 235 if a else 0))
    for i in range(10):
        left, heart = count - 2 * i, empty.copy()
        if below is not None:
            heart.alpha_composite(tint(full, below))
        if left >= 1:
            heart.alpha_composite(tint(full if left >= 2 else half, color))
        if left >= 2 or below is not None:
            heart.alpha_composite(shine)
        elif left == 1:                                                    # ein halbes Herz glänzt nur auf seiner Hälfte
            heart.alpha_composite(shine.crop((0, 0, 5, 9)))
        image.alpha_composite(outlined(heart), (i * 8, 0))
    return image


def armor(full: Image.Image, half: Image.Image, shine: Image.Image, count: int, tier: int) -> Image.Image:
    """Zehn Panzer, davon `count` halbe in der Farbe der Schicht, darunter die Schicht davor (oder dunkle Umrisse)."""
    image = Image.new("RGBA", (81, 9))
    for i in range(10):
        x = i * 8
        left = count - 2 * i
        if left < 2:
            image.alpha_composite(tint(full, ARMOR[tier - 1] if tier else 0x3A3644), (x, 0))
        if left >= 1:
            image.alpha_composite(tint(full if left >= 2 else half, ARMOR[tier]), (x, 0))
        if left >= 2 or tier:
            image.alpha_composite(shine, (x, 0))
    return image


def rows(ctx) -> None:
    """Alle Reihen: Herzen je Punktzahl (gesund, vergiftet, verdorrt, durchgefroren), goldene Herzen, Rüstung."""
    layered = lambda points: ((points - 1) // 20, (points - 1) % 20 + 1) if points else (0, 0)
    full, half, shine = (sprite(ctx, f"hero/heart/{n}") for n in ("full", "half", "shine"))
    for points in range(MOST + 1):
        tier, n = layered(points)
        color = TIERS[tier % len(TIERS)]
        save(ctx, f"hud/h{points:03d}", row(halves(points), color, hearts(full, half, shine, n, color, TIERS[(tier - 1) % len(TIERS)] if tier else None)))
        if 0 < points <= ILL:
            for name, sick in SICK.items():
                save(ctx, f"hud/{name}{points:03d}", row(halves(points), sick, hearts(full, half, shine, 20 if tier else n, sick)))
    for points in range(1, GOLDEN + 1):
        save(ctx, f"hud/k{points:02d}", row(halves(points), GOLD, hearts(full, half, shine, min(20, points), GOLD)))
    full, half, shine = (sprite(ctx, f"hero/armor/{n}") for n in ("full", "half", "shine"))
    for points in range(1, PLATES + 1):
        tier, n = layered(points)
        save(ctx, f"hud/r{points:02d}", row(str(points), ARMOR[tier], armor(full, half, shine, n, tier)))


#: Die Zeichenseite des Helden (glyph_E3.png, 16 × 16 Felder): core/hero-Zeichen in Texten, siehe scripts/hero/glyphs.js
GLYPHS = ["skull", "crown", "jewel", "badge", "mana", "heart", "lock", "dot_full", "dot_open", "dot_locked", "sword", "armor", "star", "gold_full", "gold_half", "gold_empty",
          "blue_full", "blue_half", "blue_empty", "arrow", "plus", "pack"]


def glyphs(ctx) -> Image.Image:
    """Zeichnet die Zeichenseite: kleine Bilder mitten im Text (Totenkopf, Krone, Kleinod, Schloss, Stücke einer Leiste …)."""
    cell = 16
    sheet = Image.new("RGBA", (16 * cell, 16 * cell))
    heart, shield = sprite(ctx, "hero/heart/full"), sprite(ctx, "hero/armor/full")
    heart_shine, shield_shine = sprite(ctx, "hero/heart/shine"), sprite(ctx, "hero/armor/shine")

    def doubled(image: Image.Image, f=0) -> Image.Image:
        k = f or max(1, min(cell // image.width, cell // image.height))
        return image.resize((image.width * k, image.height * k), Image.NEAREST)

    def node(kind: str, color: int, state: str) -> Image.Image:
        image = Image.new("RGBA", (cell, cell))
        pen = ImageDraw.Draw(image)
        pen.ellipse((2, 2, 13, 13), (*rgb(0x15111E), 255))
        pen.ellipse((3, 3, 12, 12), (*rgb(color), 255))
        if state != "full":
            pen.ellipse((5, 5, 10, 10), (*rgb(0x15111E), 255))
        return image

    def piece(color: int, fill: float) -> Image.Image:
        """Ein Stück einer Leiste im Text: aneinandergereiht ergeben sie einen Balken."""
        image = Image.new("RGBA", (cell, cell))
        pen = ImageDraw.Draw(image)
        pen.rectangle((0, 4, 15, 11), (11, 9, 16, 255))
        pen.rectangle((0, 5, 15, 10), (44, 38, 62, 255))
        for row in range(6):
            if fill:
                pen.line((0, 5 + row, round(15 * fill), 5 + row), (*mix(mix(rgb(color), (255, 255, 255), 0.45), rgb(color), row / 5), 255))
        return image

    def star() -> Image.Image:
        image = Image.new("RGBA", (cell, cell))
        pen = ImageDraw.Draw(image)
        points = [(8, 1), (10, 6), (15, 6), (11, 9), (13, 14), (8, 11), (3, 14), (5, 9), (1, 6), (6, 6)]
        pen.polygon(points, (*rgb(GOLD), 255), (90, 60, 20, 255))
        return image

    def arrow() -> Image.Image:
        image = Image.new("RGBA", (cell, cell))
        pen = ImageDraw.Draw(image)
        pen.polygon([(3, 6), (8, 6), (8, 2), (14, 8), (8, 13), (8, 10), (3, 10)], (*rgb(GOLD), 255), (90, 60, 20, 255))
        return image

    with_shine = lambda image, shine, color: Image.alpha_composite(tint(image, color), shine)
    sword = Image.open(ctx.source(f"assets/{MOD}/textures/item/steel_sword.png")).convert("RGBA") if ctx.source(f"assets/{MOD}/textures/item/steel_sword.png") else star()
    pack = Image.open(ctx.source(f"assets/{MOD}/textures/item/backpack.png")).convert("RGBA") if ctx.source(f"assets/{MOD}/textures/item/backpack.png") else star()
    crystal = Image.open(ctx.source(f"assets/{MOD}/textures/item/mana_crystal.png")).convert("RGBA")
    pictures = {
        "skull": doubled(skull().crop((1, 1, 8, 8)), 2), "crown": square(sprite(ctx, "hero/tree/crown"), cell), "jewel": square(sprite(ctx, "hero/tree/jewel"), cell),
        "badge": square(sprite(ctx, "hero/badge/knight"), cell), "mana": crystal, "heart": doubled(with_shine(heart, heart_shine, TIERS[0]).crop((0, 0, 8, 8)), 2),
        "lock": square(sprite(ctx, "hero/tree/lock"), cell), "dot_full": node("round", GOLD, "full"), "dot_open": node("round", 0xB8B0C8, "open"),
        "dot_locked": node("round", 0x4A4458, "locked"), "sword": sword, "armor": doubled(with_shine(shield, shield_shine, ARMOR[0]).crop((0, 0, 8, 8)), 2), "star": star(),
        "gold_full": piece(GOLD, 1), "gold_half": piece(GOLD, 0.5), "gold_empty": piece(GOLD, 0), "blue_full": piece(0x4AA8FF, 1), "blue_half": piece(0x4AA8FF, 0.5),
        "blue_empty": piece(0x4AA8FF, 0), "arrow": arrow(), "plus": Image.new("RGBA", (cell, cell)), "pack": pack,
    }
    for i, name in enumerate(GLYPHS):
        image = pictures[name]
        if image.size != (cell, cell):
            image = image.crop((0, 0, min(cell, image.width), min(cell, image.height)))
        sheet.alpha_composite(image, (i % 16 * cell + (cell - image.width) // 2, i // 16 * cell + (cell - image.height) // 2))
    return sheet


def skull() -> Image.Image:
    """Ein kleiner Totenkopf für den Todeszähler."""
    rows = [".#####.", "#######", "#o.#.o#", "#..#..#", "#######", ".##.##.", ".#.#.#."]
    image = Image.new("RGBA", (9, 9))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c == "#":
                image.putpixel((x + 1, y + 1), (216, 184, 176, 255) if y < 4 else (184, 150, 142, 255))
            elif c in "o" or c == "." and y in (2, 3) and 0 < x < 6:
                image.putpixel((x + 1, y + 1), (40, 22, 26, 255))
    return image


def plate(width: int, height: int, alpha: int = 150) -> Image.Image:
    """Der ruhige Grund hinter einer Anzeige, passend zur Schnellleiste: dunkles Glas, außen ein schwarzer Rand mit gestutzten Ecken, innen eine helle Kante oben
    und links, eine dunkle unten und rechts."""
    image = Image.new("RGBA", (width, height), (20, 18, 26, alpha))
    pen = ImageDraw.Draw(image)
    pen.rectangle((0, 0, width - 1, height - 1), None, (6, 5, 10, 210))
    pen.line((1, 1, width - 2, 1), (150, 144, 160, 120))
    pen.line((1, 1, 1, height - 2), (150, 144, 160, 90))
    pen.line((1, height - 2, width - 2, height - 2), (58, 54, 66, 150))
    pen.line((width - 2, 2, width - 2, height - 2), (58, 54, 66, 150))
    for x in (0, width - 1):
        for y in (0, height - 1):
            image.putpixel((x, y), (0, 0, 0, 0))
    return image


def patting() -> Image.Image:
    """Die streichelnde Hand (selbst gemalt), fünf Bilder untereinander: Sie senkt sich, drückt sanft und hebt sich wieder."""
    skin, shade, edge, sleeve, gold = (242, 196, 156, 255), (214, 158, 118, 255), (92, 58, 42, 255), (138, 43, 43, 255), (222, 178, 76, 255)
    hand = Image.new("RGBA", (16, 12))
    pen = ImageDraw.Draw(hand)
    pen.rectangle((6, 3, 11, 7), skin)                               # Handrücken
    pen.rectangle((2, 5, 7, 7), skin)                                # Finger
    pen.rectangle((2, 8, 10, 8), shade)
    pen.rectangle((8, 9, 9, 9), shade)                               # Daumen
    for x in (3, 5):
        hand.putpixel((x, 7), shade)
    pen.rectangle((12, 2, 14, 8), sleeve)
    pen.line((12, 2, 12, 8), gold)
    strip = Image.new("RGBA", (16, 80))
    for i, (drop, height) in enumerate(((0, 12), (2, 12), (5, 10), (4, 11), (1, 12))):
        frame = Image.new("RGBA", (16, 16))
        frame.alpha_composite(hand.resize((16, height), Image.NEAREST), (0, min(drop, 16 - height)))
        out = frame.copy()                                           # erst drücken, dann umranden: So bleibt der Rand überall gleich dick
        for y in range(16):
            for x in range(16):
                near = ((x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                if not frame.getpixel((x, y))[3] and any(0 <= u < 16 and 0 <= v < 16 and frame.getpixel((u, v))[3] for u, v in near):
                    out.putpixel((x, y), edge)
        strip.alpha_composite(out, (0, i * 16))
    return strip


def draw(ctx) -> None:
    for name in ("eagle_eye", "iron_skin", "last_stand", "second_wind", "skyfall", "sprint", "war_cry", "whirlwind"):
        picture = sprite(ctx, f"hero/ability/{name}")
        save(ctx, f"ability/{name}", plain_shield(picture) if name == "iron_skin" else picture)
        # ruht sie, steht dasselbe Bild dunkel in der Anzeige
        save(ctx, f"ability/{name}_rest", tint(plain_shield(picture) if name == "iron_skin" else picture, 0x4A4458))
    for name, size in (("crown", 16), ("jewel", 12), ("lock", 12), ("hub", 0), ("rose", 0)):
        save(ctx, name, square(sprite(ctx, f"hero/tree/{name}"), size))
    save(ctx, "emblem", sprite(ctx, "hero/emblem/knight"))
    heart = sprite(ctx, "hero/heart/full")
    save(ctx, "heart", outlined(Image.alpha_composite(tint(heart, TIERS[0]), sprite(ctx, "hero/heart/shine"))).resize((18, 18), Image.NEAREST))      # Zeichen der Welt „Hardcore“
    save(ctx, "badge", square(sprite(ctx, "hero/badge/knight"), 16))
    for name in ("back", "belt", "bracelet", "cloak", "hood", "necklace", "ring", "tabard"):
        # im Zubehörfenster der Java-Mod liegt der Umriss auf hellem Grund, hier auf dunklem: heller
        outline = sprite(ctx, f"container/slot/accessory_{name}")
        for y in range(outline.height):
            for x in range(outline.width):
                p = outline.getpixel((x, y))
                if p[3]:
                    outline.putpixel((x, y), (186, 178, 200, p[3]))
        save(ctx, f"slot/{name}", outline)
    # die Heldenleiste
    rows(ctx)
    for name, back, color in (("erfahrung", (38, 32, 30), GOLD), ("mana", (22, 26, 48), 0x4A9CFF)):
        save(ctx, f"hud/{name}_rahmen", frame(back))
        save(ctx, f"hud/{name}_fuellung", filling(color))
    save(ctx, "hud/hilfe_rahmen", frame((18, 34, 20), 124, 10))               # so weit ist der Helfer (kaw_geschichte.boden)
    save(ctx, "hud/hilfe_fuellung", filling(0x5CD04E))
    save(ctx, "hud/schatten", Image.new("RGBA", (1, 1), (8, 6, 14, 165)))
    save(ctx, "hud/plate", plate(leiste.WIDE, leiste.HIGH))
    save(ctx, "hud/kopf", skull().crop((1, 1, 8, 8)))
    save(ctx, "hud/frame", plate(18, 18, 215))
    save(ctx, "ability/mana", square(Image.open(ctx.source(f"assets/{MOD}/textures/item/mana_crystal.png")).convert("RGBA"), 16))
    font = ctx.rp / "font/glyph_E3.png"
    ctx._make_room(font)
    font.parent.mkdir(parents=True, exist_ok=True)
    glyphs(ctx).save(font, optimize=True)
    # die Teilchen des Helden (Ring, Spirale, Funken) nehmen dieselben Lichtbilder wie die Fenster der Java-Mod
    for name in ("ring", "glow", "sparkle"):
        light = sprite(ctx, f"hero/{name}")
        target = ctx.rp / f"textures/kaw/particle/hero_{name}.png"
        ctx._make_room(target)
        target.parent.mkdir(parents=True, exist_ok=True)
        light.save(target, optimize=True)
    target = ctx.rp / "textures/kaw/particle/hero_pat.png"
    ctx._make_room(target)
    patting().save(target, optimize=True)
    leiste.run(ctx)
    ctx.report("Bilder der Heldenleiste")
