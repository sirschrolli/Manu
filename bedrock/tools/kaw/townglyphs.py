"""Die Zeichenseite der Siedlung (rp/font/glyph_E6.png): kleine Bilder, die im Text und über den Köpfen stehen – was einem Bürger fehlt (Essen, Bett, Arbeit,
ein Baum, Platz im Lager) und was der Baumeister braucht (Holz, Stein, Metall), dazu die drei Münzen aus ihren Bildern in Java. Die anderen sind selbst gezeichnet; welches Zeichen was ist, steht in
scripts/data/town_glyphs.js."""
from __future__ import annotations

import json

from PIL import Image

from .common import MOD

STEP = 54
PAGE = 0xE600
#: Farben der Zeichnungen: ein Buchstabe je Farbe
INK = {".": None, "k": "#2b1b12", "K": "#1f2126", "b": "#c98a3f", "B": "#e2ad5c", "h": "#f3cf8a", "d": "#8a5a28", "r": "#b5332f", "R": "#d9544a", "D": "#7c1f20", "w": "#f4f1ea", "W": "#cfc9bd", "o": "#7a5230",
       "O": "#9c6d41", "p": "#5a3a20", "g": "#8b9097", "G": "#b9bfc7", "l": "#e6eaef", "s": "#64686f", "e": "#3f7a35", "E": "#5fa34a", "f": "#83c867", "y": "#e5b93c", "Y": "#fbe38a", "i": "#d9dde2", "I": "#f7f9fb",
       "j": "#a4aab2"}
ART = {
    "bread": """
................
................
.....kkkkkk.....
...kkhBBhBBkk...
..khBdBBdBBdBk..
.khBdBBdBBdBBBk.
.kBBBBBBBBBBBbk.
kBBBBBBBBBBBBbbk
kbBBBBBBBBBBbbbk
kbbbbbbbbbbbbbdk
.kbbbbbbbbbbbdk.
..kddddddddddk..
...kkkkkkkkkk...
................
................
................""",
    "bed": """
................
................
................
kk..............
kOk.............
kOkkkkk.........
kOkwwwWkkkkkkk..
kOkwwwWrRRRRRRk.
kOkwWWWrRRRRRRrk
kOkkkkkrrrrrrrrk
kOOOOOkDDDDDDDDk
kOooooooooooooOk
kokkkkkkkkkkkkok
kok..........kok
kkk..........kkk
................""",
    "work": """
................
....kkkkkkk.....
...kGlllllGk....
..kGllllllGgk...
..kgGGGGGGggk...
..kggsssssgsk...
...kkkkokkkk....
......kOok......
......kOok......
......kOok......
......kOok......
......kOok......
......kOok......
......kOpk......
......kkkk......
................""",
    "tree": """
......kkkk......
....kkEfffkk....
...kEffEEffEk...
..kEfEEEEEfEek..
..kEEEfEEEEEek..
.kEEEEEEfEEeeek.
.kEefEEEEEEeeek.
.keEEEEEEEeeeek.
..keeeEEeeeeek..
...kkeeeeeekk...
.....kkkokkk....
......kOok......
......kOok......
......kOok......
.....kOOook.....
.....kkkkkk.....""",
    "full": """
................
................
..kkkkkkkkkkkk..
.kOOOOOOOOOOOOk.
.kOooooooooooOk.
.kOooooooooooOk.
.kkkkkkyYkkkkkk.
.kOoookYykoooOk.
.kOooookkooooOk.
.kOooooooooooOk.
.kOooooooooooOk.
.kOooooooooooOk.
.kppppppppppppk.
..kkkkkkkkkkkk..
................
................""",
    "wood": """
................
................
.........kkkk...
.......kkOOOOk..
.....kkOooOOBBk.
...kkOooooOBhhBk
..kOooooOOkBhBBk
.kOooOOoookBBBBk
.kooOOoooopkBBk.
kOooooooppkkkk..
kooooOOpkk......
kooooppk........
.kppppk.........
..kkkk..........
................
................""",
    "stone": """
................
................
.kkkkkkkkkkkkkk.
kGllGkGllllkGlGk
kGGgsKGGGGgKGGgk
kggssKggggsKggsk
kKKKKKKKKKKKKKKk
kGllllkGlGkGlllk
kGGGGgKGGgKGGGgk
kgggssKggsKgggsk
kKKKKKKKKKKKKKKk
kGlGkGlllllkGlGk
kgggKggggggKggsk
.kkkkkkkkkkkkkk.
................
................""",
    "metal": """
................
................
................
................
.....kkkkkkkk...
....kIIIIIIIIk..
...kIIiiiiiijk..
..kIiiiiiiijjk..
.kIiiiiiiijjgk..
.kkkkkkkkkkjgk..
.kjjjjjjjjkggk..
.kjggggggskgk...
.kggssssssskk...
.kkkkkkkkkkk....
................
................""",
}


def draw(art: str) -> Image.Image:
    rows = art.strip("\n").split("\n")
    if len(rows) != 16 or any(len(row) != 16 for row in rows):
        raise ValueError(f"Zeichnung ist nicht 16 × 16: {[len(row) for row in rows]}")
    image = Image.new("RGBA", (16, 16))
    for y, row in enumerate(rows):
        for x, letter in enumerate(row):
            if INK[letter]:
                image.putpixel((x, y), (*bytes.fromhex(INK[letter][1:]), 255))
    return image


#: Preise stehen in den Fenstern wie in Java: die Münze als kleines Bild, dahinter die Zahl
COINS = ("gold", "silver", "bronze")


def coin_sign(ctx, name: str) -> Image.Image:
    """Eine Münze der Java-Mod, elf Punkte groß (ein Bildpunkt ist in der Schrift ein Punkt)."""
    coin = Image.open(ctx.source(f"assets/{MOD}/textures/item/{name}_coin.png")).convert("RGBA")
    coin = coin.crop(coin.crop((0, 0, coin.width, coin.width)).getbbox()).resize((11, 11), Image.LANCZOS)
    coin.putalpha(coin.getchannel("A").point(lambda a: 255 if a > 110 else 0))
    image = Image.new("RGBA", (16, 16))
    image.paste(coin, (0, 2))
    return image


#: Kleines in den Zeilen der Fenster: das Fläschchen für Heldenerfahrung, ein Stern (erreicht und nicht), die Kapitel einer Questreihe als Punkte (geschafft, jetzt, noch nicht)
FLASK = "...kkk... ...kGk... ..kkGkk.. ..kGGGk.. .kGffGGk. kfYffffGk kYfffEffk kffffEEfk kfffEEEfk .kfEEEfk. ..kkkkk.."
STAR = "...#... ...#... ####### .#####. ..###.. .##.##. .#...#."
SMALL = {"xp": None, "star": (200, 144, 42), "star_off": (196, 172, 130), "dot_done": (78, 154, 58), "dot_now": (216, 168, 72), "dot_open": (190, 168, 126),
         "rare": (255, 255, 255), "crown": None}
#: die kleine Krone der Turniersiege, Punkt für Punkt wie in Java (client/army/TourneyScreen)
CROWN = "g..l..g gg.l.gg gggjggg ggggggg bbbbbbb bbbbbbb"


def small_sign(name: str) -> Image.Image:
    image = Image.new("RGBA", (16, 16))
    if name == "xp":
        for y, row in enumerate(FLASK.split()):
            for x, letter in enumerate(row):
                if INK[letter]:
                    image.putpixel((x, y + 2), (*bytes.fromhex(INK[letter][1:]), 255))
    elif name.startswith("star"):
        for y, row in enumerate(STAR.split()):
            for x, letter in enumerate(row):
                if letter == "#":
                    image.putpixel((x, y + 4), (*SMALL[name], 255))
    elif name == "crown":
        for y, row in enumerate(CROWN.split()):
            for x, letter in enumerate(row):
                if letter != ".":
                    image.putpixel((x, y + 5), (*{"g": (231, 180, 55), "l": (255, 224, 138), "b": (154, 102, 20), "j": (192, 57, 43)}[letter], 255))
    elif name == "rare":                                                          # der Punkt im Fach des Fischbuchs: Die Farbe davor sagt, wie selten die Art ist
        image.paste((58, 36, 20, 255), (0, 6, 3, 9))
        for spot in ((1, 6), (0, 7), (1, 7), (2, 7), (1, 8)):
            image.putpixel(spot, (*SMALL[name], 255))
    else:
        image.paste((140, 118, 80, 255), (0, 5, 7, 12))
        image.paste((*SMALL[name], 255), (1, 6, 6, 11))
    return image


def run(ctx) -> None:
    sheet, names = Image.new("RGBA", (256, 256)), {}
    for i, (name, art) in enumerate([*ART.items(), *((coin, None) for coin in COINS), *((sign, False) for sign in SMALL)]):
        sheet.paste(draw(art) if art else small_sign(name) if art is False else coin_sign(ctx, name), (i % 16 * 16, i // 16 * 16))
        names[name] = chr(PAGE + i)
    target = ctx.rp / "font/glyph_E6.png"
    ctx._make_room(target)
    target.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(target, optimize=True)
    ctx.write("bp", "scripts/data/town_glyphs.js", "// Erzeugt von tools/kaw/townglyphs.py: die Zeichen der Siedlung (rp/font/glyph_E6.png) – nicht von Hand ändern.\n"
              f"export const G = {json.dumps(names)};\n")
    ctx.report(f"{len(names)} Zeichen")
