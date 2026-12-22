"""Schritt „craft“: Handwerk und Angeln. Zeichnet die Zeichenseite E2 (Balken der Minispiele, Symbole) aus den Bildern der Java-Mod und schreibt
dazu scripts/data/craft_glyphs.js – dort steht, welches Zeichen was ist, damit Bild und Script nie auseinanderlaufen."""
import json

from PIL import Image, ImageDraw

from .common import MOD

PAGE = 0xE200
GUI = "textures/gui"

#: Die Felder eines Balkens: Farbe oben, Farbe unten, Rand. Jedes gibt es ohne Zeiger und mit dem Zeiger an vier Stellen (0 bis 4).
CELLS = {
    "empty": ((58, 60, 72), (36, 37, 46), (20, 20, 26)),
    "fair": ((214, 160, 70), (160, 108, 38), (74, 46, 14)),
    "good": ((112, 208, 92), (62, 148, 56), (22, 66, 24)),
    "best": ((255, 232, 128), (244, 178, 44), (122, 76, 8)),
    "fill": ((124, 206, 255), (52, 132, 214), (16, 48, 96)),
    "bad": ((232, 92, 74), (164, 42, 36), (74, 14, 14)),
    "mark": ((250, 250, 252), (198, 202, 214), (84, 88, 102)),
    "done": ((116, 142, 110), (80, 104, 78), (34, 48, 34)),
}
POINTS = (None, 1, 5, 8, 12)

#: Symbole: Name -> (Bild unter textures/, Ausschnitt x, y, Breite, Höhe) – alles aus der Java-Mod
ICONS = {
    "stir": (f"{GUI}/kitchen/book", 400, 48, 16, 16), "heat": (f"{GUI}/kitchen/book", 416, 48, 16, 16),
    "flip": (f"{GUI}/kitchen/book", 432, 48, 16, 16), "chop": (f"{GUI}/kitchen/book", 448, 48, 16, 16),
    "yes": (f"{GUI}/kitchen/book", 400, 64, 9, 9), "no": (f"{GUI}/kitchen/book", 409, 64, 9, 9),
    "star": (f"{GUI}/kitchen/book", 432, 64, 9, 9), "star_empty": (f"{GUI}/kitchen/book", 441, 64, 9, 9),
    "hammer_iron": (f"{GUI}/smithing/forge", 16, 204, 10, 11), "hammer_steel": (f"{GUI}/smithing/forge", 30, 204, 10, 11),
    "hammer_gold": (f"{GUI}/smithing/forge", 44, 204, 10, 11),
    "chest": (f"{GUI}/fishing/minigame", 310, 116, 14, 12), "chest_open": (f"{GUI}/fishing/minigame", 326, 116, 14, 12),
    "bite": (f"{GUI}/fishing/minigame", 360, 116, 10, 16), "spark": (f"{GUI}/fishing/minigame", 372, 116, 9, 9),
    "coin_bronze": ("item/bronze_coin", 0, 0, 16, 16), "coin_silver": ("item/silver_coin", 0, 0, 16, 16), "coin_gold": ("item/gold_coin", 0, 0, 16, 16),
}
#: Der Fisch im Drill, je Seltenheit einer
FISH = ("river_perch", "goldfish", "swordfish", "anglerfish", "dragon_koi")


def mix(a, b, f):
    return tuple(round(x + (y - x) * f) for x, y in zip(a, b))


def cell(colors, point) -> Image.Image:
    """Ein Feld des Balkens (15 breit), wahlweise mit dem hellen Zeiger davor."""
    top, bottom, edge = colors
    out = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(out)
    for y in range(3, 13):
        d.line((1, y, 13, y), fill=mix(top, bottom, (y - 3) / 9) + (255,))
    d.line((2, 4, 12, 4), fill=mix(top, (255, 255, 255), 0.45) + (255,))
    d.rectangle((0, 2, 14, 13), outline=edge + (255,))
    for x, y in ((0, 2), (14, 2), (0, 13), (14, 13)):
        out.putpixel((x, y), (0, 0, 0, 0))
        out.putpixel((min(max(x, 1), 13), min(max(y, 3), 12)), edge + (255,))
    if point is not None:
        d.rectangle((max(0, point - 1), 0, min(14, point + 3), 15), fill=(18, 16, 22, 255))
        d.rectangle((point, 1, min(14, point + 2), 14), fill=(255, 255, 255, 255))
        d.line((min(14, point + 2), 1, min(14, point + 2), 14), fill=(206, 214, 230, 255))
    return out


def button(kind: str) -> Image.Image:
    """Tasten: hoch (Springen), runter (Ducken), Finger (Antippen)."""
    out = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(out)
    d.rounded_rectangle((0, 0, 14, 15), 3, fill=(64, 68, 84, 255), outline=(14, 14, 20, 255))
    d.line((3, 1, 11, 1), fill=(126, 132, 156, 255))
    light = (255, 255, 255, 255)
    if kind == "tap":
        d.rectangle((6, 3, 7, 10), fill=light)
        d.rectangle((4, 7, 10, 12), fill=light)
        d.rectangle((8, 6, 9, 8), fill=light)
        d.point((3, 8), fill=light)
        return out
    for i in range(2):
        for dx in range(5):
            y = 7 + 4 * i - (4 - dx) if kind == "jump" else 4 + 4 * i + (4 - dx)
            for w in (0, 1):
                out.putpixel((7 - dx, y + w), light)
                out.putpixel((7 + dx, y + w), light)
    return out


#: Der Topf von oben beim Rühren: acht Felder im Kreis (oben beginnend, im Uhrzeigersinn), je Zustand eine Farbe
DIAL = {"off": ((66, 60, 62), (40, 36, 40), (20, 18, 22)), "soft": ((150, 118, 62), (106, 78, 34), (46, 32, 12)), "target": ((255, 226, 118), (242, 170, 40), (116, 70, 6)),
        "spoon": ((140, 206, 255), (60, 132, 214), (18, 46, 92)), "hit": ((166, 246, 132), (72, 186, 66), (18, 78, 24))}


def dial(colors, direction: int) -> Image.Image:
    """Ein Feld des Rührkreises mit einem Pfeil in seine Richtung."""
    top, bottom, edge = colors
    out = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(out)
    d.rounded_rectangle((0, 0, 14, 15), 3, fill=bottom + (255,), outline=edge + (255,))
    for y in range(1, 9):
        d.line((2 if y == 1 else 1, y, 12 if y == 1 else 13, y), fill=mix(top, bottom, (y - 1) / 8) + (255,))
    big = Image.new("L", (120, 120))
    ImageDraw.Draw(big).polygon([(60, 14), (100, 62), (74, 62), (74, 104), (46, 104), (46, 62), (20, 62)], fill=255)
    arrow = big.rotate(-45 * direction, resample=Image.BICUBIC).resize((11, 11), Image.LANCZOS)
    dark = Image.new("RGBA", (11, 11), edge + (0,))
    dark.putalpha(arrow.point(lambda a: 255 if a > 100 else 0))
    out.alpha_composite(dark, (2, 3))
    return out


def pot(frame: int) -> Image.Image:
    """Die Mitte des Rührkreises: Suppe mit einem Strudel, der sich dreht."""
    big = Image.new("RGBA", (120, 120))
    d = ImageDraw.Draw(big)
    d.ellipse((2, 2, 117, 117), fill=(52, 56, 68, 255))
    d.ellipse((14, 14, 105, 105), fill=(222, 140, 58, 255))
    for k in range(2):
        start = frame * 45 + k * 180
        d.arc((26, 26, 93, 93), start, start + 110, fill=(255, 206, 128, 255), width=9)
        d.arc((44, 44, 75, 75), start + 60, start + 170, fill=(255, 226, 164, 255), width=8)
    small = big.resize((15, 15), Image.LANCZOS)
    out = Image.new("RGBA", (16, 16))
    out.alpha_composite(small, (0, 0))
    return out


def bobber() -> Image.Image:
    out = Image.new("RGBA", (16, 16))
    d = ImageDraw.Draw(out)
    d.line((7, 0, 7, 3), fill=(30, 26, 30, 255))
    d.ellipse((2, 3, 12, 13), fill=(236, 236, 240, 255), outline=(40, 24, 26, 255))
    d.chord((2, 3, 12, 13), 180, 360, fill=(214, 58, 48, 255), outline=(40, 24, 26, 255))
    d.line((4, 5, 6, 5), fill=(255, 168, 150, 255))
    d.line((7, 13, 7, 15), fill=(120, 124, 136, 255))
    return out


def icon(ctx, name: str, box=None) -> Image.Image:
    """Ein Ausschnitt, zugeschnitten auf das, was zu sehen ist, links bündig und mittig in der Höhe (sonst klaffen im Text Lücken)."""
    source = ctx.source(f"assets/{MOD}/{'textures/' if not name.startswith('textures/') else ''}{name}.png")
    if source is None:
        ctx.warn(f"craft: Bild fehlt: {name}")
        return Image.new("RGBA", (16, 16))
    image = Image.open(source).convert("RGBA")
    if box:
        image = image.crop((box[0], box[1], box[0] + box[2], box[1] + box[3]))
    seen = image.getbbox()
    out = Image.new("RGBA", (16, 16))
    if seen:
        image = image.crop(seen)
        if max(image.size) > 16:
            image.thumbnail((16, 16), Image.LANCZOS)
        out.alpha_composite(image, (0, (16 - image.height) // 2))
    return out


def glyphs(ctx) -> None:
    sheet = Image.new("RGBA", (256, 256))
    names, cells = {}, {}
    place = 0

    def put(image: Image.Image) -> str:
        nonlocal place
        sheet.paste(image, (place % 16 * 16, place // 16 * 16))
        place += 1
        return chr(PAGE + place - 1)

    for name, colors in CELLS.items():
        cells[name] = "".join(put(cell(colors, point)) for point in POINTS)
    place = 48
    for name in ("jump", "sneak", "tap"):
        names[name] = put(button(name))
    names["bobber"] = put(bobber())
    for name, (path, *box) in ICONS.items():
        names[name] = put(icon(ctx, path, box))
    fish = "".join(put(icon(ctx, f"item/fish/{name}")) for name in FISH)
    place = 128
    runes = {name: put(icon(ctx, f"item/{name}_rune_stone")) for name in ("thurisaz", "kenaz", "isa", "ansuz", "berkano", "uruz", "ehwaz", "laguz")}
    place = 144
    compass = {name: "".join(put(dial(colors, i)) for i in range(8)) for name, colors in DIAL.items()}
    swirl = "".join(put(pot(i)) for i in range(4))
    target = ctx.rp / "font/glyph_E2.png"
    ctx._make_room(target)
    target.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(target, optimize=True)
    ctx.write("bp", "scripts/data/craft_glyphs.js",
              "// Zeichen des Handwerks (rp/font/glyph_E2.png) – erzeugt von tools/kaw/craft.py, nicht von Hand ändern.\n"
              "// CELLS: je Feldart fünf Zeichen (ohne Zeiger, Zeiger an Stelle 1 bis 4); FISH: je Seltenheit eines.\n"
              f"export const G = {json.dumps(names)};\nexport const CELLS = {json.dumps(cells)};\nexport const FISH = {json.dumps(fish)};\n"
              f"export const RUNES = {json.dumps(runes)};\n"
              "// DIAL: der Rührkreis, je Zustand acht Zeichen (oben beginnend, im Uhrzeigersinn); SWIRL: seine Mitte, vier Bilder\n"
              f"export const DIAL = {json.dumps(compass)};\nexport const SWIRL = {json.dumps(swirl)};\n")
    ctx.report(f"{len(names) + len(fish) + len(runes)} Symbole, {len(cells) * len(POINTS)} Balkenfelder")


#: Der Sud: in Java ein Gegenstand, dessen Farbe und Name an der Flasche hängen – in Bedrock je Sorte einer
MUST = {"ale": 0xD9A23A, "wheat_beer": 0xEFD27A, "dark_beer": 0x5A3218, "mead": 0xF0B640, "wine": 0x8E1530, "cider": 0xE0A040, "berry_wine": 0xC0204A, "cane_wine": 0xC8D07A,
        "spoiled": 0x5E5A2C}


def musts(ctx) -> None:
    bottle, liquid = (Image.open(ctx.source(f"assets/{MOD}/textures/item/{n}.png")).convert("RGBA") for n in ("brew_must", "brew_must_overlay"))
    for name, color in MUST.items():
        tinted = Image.new("RGBA", liquid.size)
        for y in range(liquid.height):
            for x in range(liquid.width):
                *rgb, a = liquid.getpixel((x, y))
                tinted.putpixel((x, y), tuple(v * (color >> shift & 255) // 255 for v, shift in zip(rgb, (16, 8, 0))) + (a,))
        image = bottle.copy()
        image.alpha_composite(tinted)
        path = f"textures/kaw/item/brew_must_{name}"
        target = ctx.rp / f"{path}.png"
        ctx._make_room(target)
        target.parent.mkdir(parents=True, exist_ok=True)
        image.save(target, optimize=True)
        ctx.write("bp", f"items/brew_must_{name}.json", {"format_version": "1.26.70", "minecraft:item": {
            "description": {"identifier": f"{MOD}:brew_must_{name}", "menu_category": {"category": "none"}},
            "components": {"minecraft:display_name": {"value": f"item.{MOD}:brew_must_{name}"}, "minecraft:icon": {"textures": {"default": ctx.item_texture(f"brew_must_{name}", path)}},
                           "minecraft:max_stack_size": 16}}})
        ctx.text_from(f"item.{MOD}:brew_must_{name}", f"item.{MOD}.brew_must.{name}")
    ctx.report(f"{len(MUST)} Sude")


def run(ctx) -> None:
    glyphs(ctx)
    musts(ctx)
