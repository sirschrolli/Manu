"""Bilder für den Helden: Zeichen der Fenster, die Heldenleiste am Bildschirm (Erfahrung, Mana, Herzen in Schichten) – gezeichnet aus den Bildern
der Java-Mod. Die Leisten liegen als fertige Bilder je Füllstand vor (`xp_00` … `xp_80`): JSON-UI wählt nur noch das Bild mit der passenden Zahl.
"""
from PIL import Image, ImageDraw

from .common import MOD

GUI = "textures/kaw/gui/hero"
#: Farben der Herzen-Schichten, wie in client/hero/HeroHearts (die erste ist das gewohnte Rot)
TIERS = [0xFF5A5A, 0xFFA040, 0xFF5CAA, 0xB46CFF, 0x5A90FF, 0x3FE0F0, 0x46E07E, 0xF4F4FF]
#: Vergiftet und verdorrt färbt sich die ganze Reihe (wie bei Minecraft)
SICK = {"gift": 0xA9B52E, "dorr": 0x746B66}
#: … und die der Rüstung (client/hero/HeroArmor): silbern, golden, diamantblau, violett
ARMOR = [0xD8DCE6, 0xFFC43A, 0x66E8F5, 0xB46CFF]
GOLD = 0xF2C14E
#: So viele Stufen haben die Leisten (so breit sind sie auch, in Bildpunkten)
STEPS = 80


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


def bar(fill: int, color: int) -> Image.Image:
    """Eine Leiste wie HeroHud.drawBar: dunkles Feld, Füllung mit hellem oberen Rand, eine helle Kante am Ende."""
    image = Image.new("RGBA", (STEPS + 2, 6))
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, STEPS + 1, 5), (11, 9, 16, 215))
    draw.rectangle((1, 1, STEPS, 4), (36, 31, 52, 225))
    base = rgb(color)
    top = mix(base, (255, 255, 255), 0.45)
    if fill:
        for row in range(4):
            draw.line((1, 1 + row, fill, 1 + row), (*mix(top, base, row / 3), 255))
        draw.line((fill, 1, fill, 4), (*mix(base, (255, 255, 240), 0.75), 255))
    return image


def hearts(full: Image.Image, half: Image.Image, shine: Image.Image, count: int, color: int, below: int | None = None) -> Image.Image:
    """Zehn Herzen, davon `count` halbe in dieser Farbe; darunter liegt die volle Schicht davor (`below`) oder leere Fassungen."""
    image = Image.new("RGBA", (81, 9))
    shape = full.getchannel("A")
    for i in range(10):
        x = i * 8
        # die Fassung: der Umriss des Herzens einen Punkt breiter, dunkel
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            edge = Image.new("RGBA", full.size, (18, 8, 14, 235))
            edge.putalpha(shape.point(lambda a: 235 if a else 0))
            image.alpha_composite(edge, (max(0, x + dx), max(0, dy))) if x + dx >= 0 and dy >= 0 else None
        inner = Image.new("RGBA", full.size, (58, 34, 44, 255))
        inner.putalpha(shape.point(lambda a: 255 if a else 0))
        image.alpha_composite(inner, (x, 0))
        if below is not None:
            image.alpha_composite(tint(full, below), (x, 0))
        left = count - 2 * i
        if left >= 1:
            image.alpha_composite(tint(full if left >= 2 else half, color), (x, 0))
        if left >= 1 or below is not None:
            image.alpha_composite(shine, (x, 0))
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


def plate(width: int, height: int) -> Image.Image:
    """Der weiche dunkle Grund hinter einer Anzeige, mit einer feinen goldenen Linie oben und gestutzten Ecken."""
    image = Image.new("RGBA", (width, height), (13, 10, 20, 150))
    draw = ImageDraw.Draw(image)
    draw.line((1, 0, width - 2, 0), (150, 116, 52, 190))
    draw.line((1, height - 1, width - 2, height - 1), (74, 58, 34, 170))
    for x in (0, width - 1):
        draw.line((x, 1, x, height - 2), (104, 82, 44, 150))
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
    empty, fill = sprite(ctx, "mana/bar_background"), sprite(ctx, "mana/bar_fill")
    for step in range(STEPS + 1):
        save(ctx, f"hud/xp_{step:02d}", bar(step, GOLD))
        mana = empty.copy()
        width = round(fill.width * step / STEPS)
        if width:
            mana.alpha_composite(fill.crop((0, 0, width, fill.height)))
        save(ctx, f"hud/mana_{step:02d}", mana)
    full, half, shine = (sprite(ctx, f"hero/heart/{n}") for n in ("full", "half", "shine"))
    for tier in range(len(TIERS)):
        for count in range(0 if tier == 0 else 1, 21):
            save(ctx, f"hud/hearts_{tier}_{count:02d}", hearts(full, half, shine, count, TIERS[tier], TIERS[tier - 1] if tier else None))
    for name, color in SICK.items():
        for count in range(1, 21):
            save(ctx, f"hud/hearts_{name}_{count:02d}", hearts(full, half, shine, count, color))
    full, half, shine = (sprite(ctx, f"hero/armor/{n}") for n in ("full", "half", "shine"))
    for tier in range(len(ARMOR)):
        for count in range(0 if tier == 0 else 1, 21):
            save(ctx, f"hud/armor_{tier}_{count:02d}", armor(full, half, shine, count, tier))
    for name in ("hud/hearts_aus", "hud/armor_aus", "ability/none"):          # „nichts zu zeigen“
        save(ctx, name, Image.new("RGBA", (4, 4)))
    save(ctx, "hud/plate", plate(104, 22))
    ability_frame = Image.new("RGBA", (18, 18))
    pen = ImageDraw.Draw(ability_frame)
    pen.rectangle((0, 0, 17, 17), (13, 10, 20, 210), (176, 136, 62, 255))
    save(ctx, "hud/frame", ability_frame)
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
    ctx.report("Bilder der Heldenleiste")
