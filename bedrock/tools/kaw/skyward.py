"""Die Warnanzeige der Himmelswacht (SkyWardHud in Java): vier Winkel ziehen sich um das Fadenkreuz zusammen, dann zeigt ein Pfeil, woher der Bannpfeil
kommt, darunter Worte, und vom Bildrand glimmt die Farbe des Bosses. Winkel und Pfeile sind eigene Zeichen (font/glyph_E4.png), damit sie die Farbe des
Textes annehmen. boss/core/sight.js schickt, was zu sehen ist, über core/screen.js; bossbars.py nimmt die Steuerelemente in ui/kaw_bosse.json auf."""
from PIL import Image, ImageDraw

FOLDER = "textures/kaw/gui/boss"
#: Farben der Meldungen (CODES in boss/core/fx.js)
CODES = {"0": 0x000000, "1": 0x0000aa, "2": 0x00aa00, "3": 0x00aaaa, "4": 0xaa0000, "5": 0xaa00aa, "6": 0xffaa00, "7": 0xaaaaaa, "8": 0x555555, "9": 0x5555ff, "a": 0x55ff55, "b": 0x55ffff, "c": 0xff5555,
         "d": 0xff55ff, "e": 0xffff55, "f": 0xffffff, "g": 0xddd605, "p": 0xdeb12d, "q": 0x47a036, "s": 0x2cbaa8, "u": 0x9a5cc6, "v": 0xeb7114}
CELL, FINE = 16, 8


def corner() -> Image.Image:
    """Winkel oben links: zwei Balken mit dunklem Saum."""
    image = Image.new("RGBA", (CELL, CELL))
    pen = ImageDraw.Draw(image)
    pen.rectangle((0, 0, 15, 5), (10, 12, 18, 170))
    pen.rectangle((0, 0, 5, 15), (10, 12, 18, 170))
    pen.rectangle((1, 1, 14, 4), (255, 255, 255, 255))
    pen.rectangle((1, 1, 4, 14), (255, 255, 255, 255))
    return image


def arrow(turn: int) -> Image.Image:
    """Pfeil nach oben, um `turn` Achtel im Uhrzeigersinn gedreht."""
    big = Image.new("RGBA", (CELL * FINE, CELL * FINE))
    pen = ImageDraw.Draw(big)
    head, core = [(64, 6), (112, 92), (64, 70), (16, 92)], [(64, 24), (96, 78), (64, 58), (32, 78)]
    pen.polygon(head, (10, 12, 18, 190))
    pen.polygon(core, (255, 255, 255, 255))
    return big.rotate(-45 * turn, Image.Resampling.BICUBIC).resize((CELL, CELL), Image.Resampling.LANCZOS)


def glyphs() -> Image.Image:
    sheet = Image.new("RGBA", (CELL * 16, CELL * 16))
    place = lambda code, image: sheet.paste(image, (code % 16 * CELL, code // 16 * CELL))  # noqa: E731
    first = corner()
    for i, image in enumerate((first, first.transpose(Image.Transpose.FLIP_LEFT_RIGHT), first.transpose(Image.Transpose.FLIP_TOP_BOTTOM), first.transpose(Image.Transpose.ROTATE_180))):
        place(i, image)
    blank = Image.new("RGBA", (CELL, CELL))                  # gleich breit wie die Pfeile, aber nicht zu sehen
    for x in (0, CELL - 1):
        blank.putpixel((x, 0), (255, 255, 255, 1))
    for turn in range(8):
        image = arrow(turn)
        for x in (0, CELL - 1):                              # Zeichen werden so breit, wie sie bemalt sind
            if image.getpixel((x, 0))[3] == 0:
                image.putpixel((x, 0), (255, 255, 255, 1))
        place(0x10 + turn, image)
    place(0xFF, blank)
    return sheet


def edge(color: int) -> Image.Image:
    """Glimmen vom Bildrand: oben und unten breit, an den Seiten schmal."""
    w, h = 64, 36
    image = Image.new("RGBA", (w, h))
    rgb = tuple(color >> s & 255 for s in (16, 8, 0))
    for y in range(h):
        for x in range(w):
            up, side = max(0.0, 1 - min(y, h - 1 - y) / 8), max(0.0, 1 - min(x, w - 1 - x) / 7)
            image.putpixel((x, y), (*rgb, round(125 * min(1.0, up ** 1.4 + 0.7 * side ** 1.6))))
    return image


# ------------------------------------------------------------------------------------------------------------------ Oberfläche
def field(mark: str, view: dict) -> dict:
    """Ein Feld, das sich merkt, was zuletzt unter seinem Kennzeichen kam (wie in kaw_held.json), und was es damit zeigt."""
    kept = {
        "type": "panel", "size": [0, 0], "property_bag": {"#kept": ""},
        "bindings": [
            {"binding_name": "#hud_title_text_string", "binding_type": "global"},
            {"binding_name": "#hud_title_text_string", "binding_name_override": "#kept", "binding_type": "global", "binding_condition": "visibility_changed"},
            {"binding_type": "view", "source_property_name": f"(not (#hud_title_text_string = #kept) and not ((#hud_title_text_string - '{mark}') = #hud_title_text_string))", "target_property_name": "#visible"},
        ]}
    return {"type": "panel", "size": ["100%", "100%"], "controls": [{"wert": kept}, {"bild": view}]}


def view(expression: str, target: str) -> dict:
    return {"binding_type": "view", "source_control_name": "wert", "resolve_sibling_scope": True, "source_property_name": expression, "target_property_name": target}


def words(mark: str, scale: float, offset=(0, 0)) -> dict:
    return field(mark, {"type": "label", "text": "#text", "localize": False, "shadow": False, "color": [1, 1, 1], "layer": 40, "font_scale_factor": scale, "text_alignment": "center", "anchor_from": "center", "anchor_to": "center",
                        "offset": list(offset), "bindings": [view(f"(#kept - '{mark}')", "#text"), view(f"(not ((#kept - '{mark}') = #kept))", "#visible")]})


def controls() -> dict:
    """Die Steuerelemente für ui/kaw_bosse.json; `visier` hängt am Bildschirm (hud_screen.bosse.part.json)."""
    mark = "kaw:bossE"
    glow = {"type": "image", "size": ["100%", "100%"], "texture": "#texture", "layer": -10,
            "bindings": [view(f"('{FOLDER}/rand_' + (#kept - '{mark}'))", "#texture"), view(f"(not ((#kept - '{mark}') = #kept) and not ((#kept - '{mark}') = 'aus'))", "#visible")]}
    return {
        "visier_rand": field(mark, glow),
        "visier_winkel": words("kaw:bossV", 1.0),
        "visier_pfeil": words("kaw:bossP", 2.5),
        "visier_worte": words("kaw:bossW", 1.0, (0, 60)),
        "visier": {"type": "panel", "size": ["100%", "100%"], "controls": [{f"{part}@kaw_bosse.visier_{part}": {}} for part in ("rand", "winkel", "pfeil", "worte")]},
    }


def run(ctx) -> dict:
    for code, color in CODES.items():
        file = ctx.rp / FOLDER / f"rand_{code}.png"
        ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        edge(color).save(file)
    font = ctx.rp / "font/glyph_E4.png"
    ctx._make_room(font)
    font.parent.mkdir(parents=True, exist_ok=True)
    glyphs().save(font)
    return controls()
