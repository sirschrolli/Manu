"""Die Fenster der Werkbänke: Glasbläsertisch, Runenschmiede und Schneidertisch (client/glass/GlassBenchScreen, client/rune/RuneForgeScreen, client/tailoring/TailorTableScreen). Grund, Fächer und
Zeichen sind die aus Java, anderthalbmal so groß; sie sitzen, wo sie dort sitzen (`K` rechnet um).

In Java zieht man seine Sachen aus dem Inventar in die Fächer. Ein Formular kennt keine Fächer: Unten liegt darum, was von seinen Sachen hierher passt, ein Klick legt es ein, ein Klick auf das
Fach nimmt es wieder heraus, und ein Klick auf das fertige Stück nimmt es. Die Scripts dazu: craft/glass_board.js, craft/rune_board.js, craft/tailor_board.js und, für das Gepäck, craft/satchel.js."""
import re

import numpy as np
from PIL import Image, ImageDraw

from . import crests
from .armor import UNDYED
from .blockitems import WINDOWS
from .blockrules import DYES
from .blockspecials import tinted
from .board_ui import CHOSEN, HOME, Board
from .common import MOD, ROOT

#: So viel größer als in Java; so groß ist die Seite (neben dem Fenster ist Platz für Hinweise); hier beginnt das Fenster, wenn es allein steht
K, SIZE, MIDDLE = 1.5, (400, 249), 68
#: Der Grund wird doppelt so fein gemalt, wie er dasteht: So bleibt jeder Bildpunkt aus Java ein Quadrat
FINE = 2
WINDOW = (176, 166)
#: Schrift wie an Minecrafts Behältern; in der Runenschmiede die Farben aus RuneForgeScreen
LABEL, WHITE, GOLD, TEXT, MUTED = (64, 64, 64), (255, 255, 255), (233, 200, 120), (237, 230, 214), (158, 151, 138)
EMPTY = "(#form_button_text = '')"
#: Die Zeichen fürs Wappen stehen in fünf Spalten
CRESTS = (*crests.EMBLEMS, *crests.PLAIN)
#: Wer kein Banner mit einem Wappen hat, kann höchstens so viele ganze Wappen nehmen (die Reiche ringsum)
COATS = 10


def sheet(ctx, texture: str) -> Image.Image:
    return Image.open(ctx.source(f"assets/{MOD}/textures/gui/{texture}.png")).convert("RGBA")


def big(image: Image.Image) -> Image.Image:
    """Ein Bild aus Java in der Größe, in der es auf dem Grund steht."""
    return image.resize((round(image.width * K * FINE), round(image.height * K * FINE)), Image.NEAREST)


def bench(ctx, name: str, mark: str, texture: str, left: int, title, color=LABEL, over=()) -> tuple:
    """Ein Fenster aus Java als Seite: Grund, Titel, Gepäck, Kreuz; `title`: der Schlüssel des Titels, `over`: was in den Fächern des Gepäcks noch über dem Bild liegt."""
    source, ground = sheet(ctx, texture), Image.new("RGBA", (SIZE[0] * FINE, SIZE[1] * FINE))
    ground.paste(big(source.crop((0, 0, *WINDOW))), (left * FINE, 0))
    right = left + round(WINDOW[0] * K)
    pen = ImageDraw.Draw(ground)                                                    # hinter dem hellen Kreuz zum Schließen
    pen.rectangle([v * FINE for v in (right - 23, 5)] + [v * FINE - 1 for v in (right - 6, 22)], fill=(52, 48, 56), outline=(20, 18, 24), width=FINE)
    b = Board(name, mark, ground, size=SIZE)
    b.shut = [right - SIZE[0], 0]
    if "fachglanz_24x24" not in Board.made:
        Board.made["fachglanz_24x24"] = Image.new("RGBA", (24, 24), (255, 255, 255, 110))
    b.said(title, left + 12, 8, 190, color=color, scale=1.2, lines=1, name="titel")
    b.said("kaw.hero.worn.bag", left + 12, 111, 90, color=color, lines=1, name="gepaeck")
    for i in range(36):
        place(b, left, f"tasche{i}", 8 + i % 9 * 18, 84 + i // 9 * 18 + (4 if i > 26 else 0), over=over)
    b.notice(107, left + 66, 188)
    return b, source


def place(b: Board, left: int, name: str, x: int, y: int, *, ghost=None, wide=150, over=()) -> None:
    """Ein Fach: Bild und Anzahl, darüber die Fläche mit Glanz, Hinweis und Klick (`<name>_tipp`). `ghost`: ein Schattenbild, solange es leer ist; `over`: was noch über dem Bild liegt."""
    px, py = left + K * x, K * y
    shadow = [b.still(f"{HOME}/{ghost}", 24, 24, layer=1, name="schatten", rule=EMPTY)] if ghost else []
    b.put(b.cell(name, px, py, 24, 24, *shadow, b.art(24, 24, 0, 0, 2), b.label(26, x=0, y=12, color=WHITE, scale=1.2, align="right", shadow=True, layer=9, lines=1), night=True, layer=3))
    for part in over:
        b.picture(f"{name}_{part}", px, py, 24, 24, layer=8)
    b.zone(f"{name}_tipp", px, py, 24, 24, look="fachglanz", wide=wide, layer=16)


# ------------------------------------------------------------------------------------------------------------ Glasbläsertisch
def panes(ctx) -> None:
    """Jedes Muster in zwei Schichten, jede in sechzehn Farben: So zeigen zwei Bilder übereinander jedes der 3072 Fenster."""
    for pattern in WINDOWS:
        ground, figure, lead = (np.asarray(Image.open(ctx.source(f"assets/{MOD}/textures/block/window/{pattern}_{part}.png")).convert("RGBA").crop((0, 0, 16, 16))) for part in ("ground", "figure", "lead"))
        for color, value in DYES.items():
            Board.made[f"glas/{pattern}_grund_{color}"] = Image.fromarray(np.where(lead[..., 3:] > 0, lead, tinted(ground, value)), "RGBA")
            Board.made[f"glas/{pattern}_motiv_{color}"] = Image.fromarray(tinted(figure, value), "RGBA")


def glass(ctx) -> Board:
    """Links Scheiben und Farbstoffe, in der Mitte die zwölf Muster in den Farben, die bereitliegen, rechts die fertigen Fenster."""
    b, source = bench(ctx, "glasbank", "§d§0", "glass_bench", MIDDLE, "container.kingdomsatwar.glass_bench")
    panes(ctx)
    for name, u in (("scheibe", 176), ("grundton", 192), ("motivton", 208)):
        Board.made[f"glas/leer_{name}"] = source.crop((u, 0, u + 16, 16))
    for name, u in (("knopf", 0), ("knopf_an", 18), ("knopf_gewaehlt", 36)):
        Board.made[f"glas/{name}"] = big(source.crop((u, 166, u + 18, 184)))
    place(b, MIDDLE, "scheibe", 17, 19, ghost="glas/leer_scheibe")
    place(b, MIDDLE, "grund", 8, 45, ghost="glas/leer_grundton")
    place(b, MIDDLE, "motiv", 26, 45, ghost="glas/leer_motivton")
    button = lambda look: b.fixed("", f"{HOME}/glas/{look}", 27, 27, 0, 0, 1)[""]
    for i, pattern in enumerate(WINDOWS):
        x, y = MIDDLE + K * (49 + 18 * (i % 4)), K * (15 + 18 * (i // 4))
        tip = b.hint(x, y, 27, 27, 150)
        b.put(b.cell(f"muster_{pattern}", x, y, 27, 27, b.key({"hell": button("knopf_an")}, tip, default=button("knopf")), b.look(tip),
                     b.still(f"{HOME}/glas/knopf_gewaehlt", 27, 27, layer=1, name="gewaehlt", rule=CHOSEN), b.art(24, 24, 1.5, 1.5, 6), night=True, layer=3))
        b.picture(f"muster_{pattern}_motiv", x + 1.5, y + 1.5, 24, 24, layer=11)
    place(b, MIDDLE, "ergebnis", 144, 35, over=("motiv",))
    return b


# ------------------------------------------------------------------------------------------------------------ Runenschmiede
RUNE = "gui.kingdomsatwar.rune_forge"


def dyed(image: Image.Image, color: int, light=0.0, alpha=1.0) -> Image.Image:
    """Ein weißes Bild in dieser Farbe, auf Wunsch zu Weiß hin aufgehellt oder durchscheinend."""
    own = [round(c + (255 - c) * light) for c in (color >> 16 & 255, color >> 8 & 255, color & 255)]
    parts = image.split()
    return Image.merge("RGBA", (*(part.point(lambda v, c=c: v * c // 255) for part, c in zip(parts[:3], own)), parts[3].point(lambda v: round(v * alpha))))


def runes(ctx) -> Board:
    """Tiefenschiefer mit Goldrand: oben die Tafel mit der Rune im Stein – groß in ihrer Farbe, mit Schein –, daneben Name, Bedeutung und Wirkung; darunter Stück, Stein, Ergebnis und was es kostet."""
    # (wie in Java zeigt jedes Stück mit einer Rune sie klein oben links im Fach)
    b, source = bench(ctx, "runen", "§d§1", "rune_forge", MIDDLE, "container.kingdomsatwar.rune_forge", GOLD, over=("rune",))
    java = (ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/rune/Rune.java").read_text(encoding="utf-8")
    found = re.findall(r'^\s{4}([A-Z]+)\("[^"]+", 0x(\w+), Kind\.', java, re.M)
    assert len(found) == 8, found
    halo, arrow = source.crop((200, 0, 232, 32)), source.crop((176, 0, 200, 17))
    for i, (name, value) in enumerate(found):
        color, picture = int(value, 16), dyed(halo, int(value, 16), alpha=.53)
        picture.alpha_composite(dyed(source.crop((i * 16, 166, i * 16 + 16, 186)), color, .12), (8, 6))
        Board.made[f"runen/{name.lower()}"] = big(picture)
        Board.made[f"runen/pfeil_{name.lower()}"] = big(dyed(arrow, color, .35))
        small = Image.new("RGBA", (16, 16))
        small.paste(source.crop((128 + 8 * i, 166, 135 + 8 * i, 175)), (0, 0))
        Board.made[f"runen/zeichen_{name.lower()}"] = big(small)
    Board.made["runen/kreuz"] = big(source.crop((176, 17, 192, 33)))
    # die Tafel: Rune (mit ihrem Schein doppelt so breit wie das Zeichen), daneben die Worte
    b.picture("rune", MIDDLE + K * (8 + 5 + 8 - 16), K * (15 + 3 + 10 - 16), 48, 48, layer=2)
    at, wide = MIDDLE + K * 36, 194
    b.words("name", at, 27, wide, color=TEXT, scale=1.1, lines=1, night=True)
    b.words("wirkung", at, 41, wide, color=TEXT, lines=2, night=True, high=21)
    b.words("hinweis", at, 27, wide, color=MUTED, scale=.95, lines=4, night=True, high=39)
    place(b, MIDDLE, "stueck", 27, 44, over=("rune",))
    place(b, MIDDLE, "stein", 76, 44)
    b.picture("pfeil", MIDDLE + K * 101, K * 44, 36, 25.5, layer=2)
    b.picture("kreuz", MIDDLE + K * 105, K * 44, 24, 24, layer=2)
    place(b, MIDDLE, "ergebnis", 134, 44, over=("rune",))
    b.words("ersetzt", MIDDLE + 12, 97, 118, color=MUTED, scale=.95, lines=1, night=True)
    b.words("kosten", MIDDLE + 80, 97, 172, color=TEXT, align="right", lines=1, night=True)
    return b


# ------------------------------------------------------------------------------------------------------------ Schneidertisch
SIDE = 129


def slate(source: Image.Image, w: int, h: int) -> Image.Image:
    """Noch ein Fenster in der Art des Grunds (Maße wie in Java), so wie dort das Rezeptbuch neben der Werkbank steht."""
    body, c = source.crop((0, 0, *WINDOW)), 5
    out = Image.new("RGBA", (w, h), body.getpixel((c + 1, c + 1)))
    for x, u in ((0, 0), (w - c, WINDOW[0] - c)):
        out.paste(body.crop((u, c, u + c, c + 1)).resize((c, h - 2 * c)), (x, c))
        for y, v in ((0, 0), (h - c, WINDOW[1] - c)):
            out.paste(body.crop((u, v, u + c, v + c)), (x, y))
    for y, v in ((0, 0), (h - c, WINDOW[1] - c)):
        out.paste(body.crop((c, v, c + 1, v + c)).resize((w - 2 * c, c)), (c, y))
    return out


def cloths(ctx) -> None:
    """Das Tuch in der Mitte: in jeder Farbe, dazu jedes Wappen und jeder Bord einzeln – und die Banner fürs Gepäck."""
    y, x = np.mgrid[0:40, 0:20]
    linen = 236 + np.cos((x - 3) / 20 * 2 * np.pi * 2) * (3 + y / 8) + (x + y) % 2 * 3
    linen = np.repeat(linen[..., None], 4, 2)
    whole = np.full((crests.SHEET, crests.SHEET, 4), 236.0)
    whole[1:41, 1:21] = linen
    shown = lambda layers: Image.fromarray(crests.sheet(layers, whole)[1:41, 1:21], "RGBA")
    full = (np.ones((crests.H, crests.W)), np.ones((crests.H, crests.W), bool))
    pole = Image.new("RGBA", (16, 16))
    ImageDraw.Draw(pole).rectangle((3, 0, 12, 0), fill=(120, 84, 48))
    ImageDraw.Draw(pole).line((7, 13, 7, 15), fill=(96, 66, 38), width=2)
    for color, value in DYES.items():
        Board.made[f"tuch/{color}"] = cloth = shown([(*full, value)])
        banner = pole.copy()
        banner.paste(cloth.resize((8, 13), Image.BOX), (4, 1))
        Board.made[f"tuch/banner_{color}"] = banner
    for name in CRESTS:
        for tint, value in crests.TINTS.items():
            Board.made[f"tuch/{name}_{tint}"] = shown([(*crests.mark(ctx, name), value)])
    known = crests.coats(ctx)
    for name in crests.COATS:
        coat = known[name]
        layers = [(*crests.mark(ctx, pattern.split(":")[1]), color) for pattern, color in coat["layers"]]
        if coat["border"]:
            layers.append((full[0], crests.frame(), coat["border"]))
        Board.made[f"tuch/ganz_{name}"] = shown(layers)
    for kind, value in UNDYED.items():
        Board.made[f"tuch/roh_{kind}"] = shown([(*full, value)])
    # kleine Felder: die drei Farben eines Zeichens, ein Tuch mit und eines ohne Bord
    plain = lambda value: Image.new("RGBA", (16, 16), (value >> 16 & 255, value >> 8 & 255, value & 255, 255))
    for tint, value in crests.TINTS.items():
        Board.made[f"tuch/farbe_{tint}"] = plain(value)
    for name, edge in (("nein", None), ("ja", (254, 216, 61, 255))):
        Board.made[f"tuch/bord_{name}"] = image = plain(DYES["blue"])
        if edge:
            ImageDraw.Draw(image).rectangle((0, 0, 15, 15), outline=edge, width=2)


def tailor(ctx) -> Board:
    """Links Kleidungsstück und Banner, in der Mitte das Tuch mit dem Wappen, rechts das fertige Stück. Was auf einem Banner von Minecraft ist, verrät Bedrock keinem Script: Daneben steht darum
    eine Tafel, auf der man sich das Zeichen aussucht."""
    left, side = 1, 268
    b, source = bench(ctx, "schneider", "§d§2", "tailor_table", left, "container.kingdomsatwar.tailor_table")
    b.image.paste(big(slate(source, SIDE * 2 // 3, WINDOW[1])), (side * FINE, 0))
    cloths(ctx)
    Board.made["tuch/leer_kleid"] = Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/container/slot/accessory_cloak.png")).convert("RGBA")
    ghost = Board.made["tuch/banner_white"].copy()                                # Minecrafts Schattenbild gehört ihm: hier das eigene Banner als Schatten
    Board.made["tuch/leer_banner"] = Image.merge("RGBA", (*(ghost.getchannel(i).point(lambda v: 55) for i in range(3)), ghost.getchannel("A").point(lambda v: v * 110 // 255)))
    place(b, left, "kleid", 26, 22, ghost="tuch/leer_kleid")
    place(b, left, "banner", 26, 48, ghost="tuch/leer_banner")
    for name, layer in (("tuch", 2), ("zeichen", 3), ("bord", 4)):
        b.picture(name, left + K * 78, K * 14, 30, 60, layer=layer)
    place(b, left, "ergebnis", 134, 35)
    # die Tafel mit den Wappen
    x0, step = side + 8, 23
    b.said("kaw.wappen.title", side + 9, 9, SIDE - 18, color=LABEL, scale=1.2, lines=1, name="wappentitel")
    b.words("wappenhinweis", side + 9, 26, SIDE - 18, color=LABEL, lines=14, night=False, high=140)
    for i, name in enumerate(CRESTS):
        sign(b, f"wappen_{name}", x0 + step * (i % 5), 25 + step * (i // 5))
    for i, name in enumerate((*(f"farbe_{tint}" for tint in crests.TINTS), "mitbord", "ohne")):
        sign(b, name, x0 + step * i, 147)
    b.words("reichewort", side + 9, 173, SIDE - 18, color=LABEL, lines=1, night=False)
    for i in range(COATS):
        sign(b, f"reich{i}", x0 + step * (i % 5), 185 + step * (i // 5))
    return b


def sign(b: Board, name: str, x: float, y: float) -> None:
    """Ein kleines Feld zum Auswählen: ein Bild, unter der Maus und gewählt mit goldenem Rand; sein Text ist der Hinweis."""
    for look, edge, body in (("feld", (85, 85, 85), (139, 139, 139)), ("feld_an", (255, 255, 255), (172, 172, 184)), ("feld_gewaehlt", (224, 176, 74), (92, 84, 70))):
        if f"tuch/{look}" not in Board.made:
            image = Image.new("RGBA", (44, 44), (*body, 255))
            ImageDraw.Draw(image).rectangle((0, 0, 43, 43), outline=(*edge, 255), width=3 if look == "feld_gewaehlt" else 2)
            Board.made[f"tuch/{look}"] = image
    field = lambda look: b.fixed("", f"{HOME}/tuch/{look}", 22, 22, 0, 0, 1)[""]
    tip = b.hint(x, y, 22, 22, 130)
    b.put(b.cell(name, x, y, 22, 22, b.key({"hell": field("feld_an")}, tip, default=field("feld")), b.look(tip), b.still(f"{HOME}/tuch/feld_gewaehlt", 22, 22, layer=1, name="gewaehlt", rule=CHOSEN),
                 b.art(18, 18, 2, 2, 6), night=True, layer=3))


def every(ctx) -> list:
    return [glass(ctx), runes(ctx), tailor(ctx)]


__all__ = ["every"]
