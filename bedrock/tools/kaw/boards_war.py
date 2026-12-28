"""Der Feldherrentisch und die Söldnertafel (client/army/WarTableScreen, MercenaryScreen): links die Leute als Karten mit Gesicht, Stufe und Gesundheit, in der Mitte der gewählte im Bilderrahmen,
rechts Rang, Werte (jetzt und danach) und was Befördern, Ausbilden oder Anheuern kostet, unten die Leiste für alle. Das Script dazu: war/army/board.js."""
from PIL import Image, ImageDraw

from . import boards
from .board_ui import CHOSEN, FILLED, HOME, MUTED, SPACE, Board, flat, parchment
from .boards_hero import nine
from .boards_start import doll
from .common import MOD

RECRUIT, MERCENARIES = "gui.kingdomsatwar.recruitment", "gui.kingdomsatwar.mercenaries"
TYPES = ["swordsman", "archer", "knight", "captain", "spearman", "crossbowman", "shieldbearer", "man_at_arms", "lancer", "engineer", "field_surgeon"]
#: Liste: linke Kante, Breite, oben, Höhe und Abstand der Karten, wie viele; Bilderrahmen; Werte
LIST, LIST_W, TOP, CARD, STEP, SHOWN = 11, 150, 33, 37, 39, 4
FRAME, INFO, INFO_W = (171, 33, 84, 118), 262, 127
STAR = (184, 134, 42)


def soldiers(ctx) -> None:
    """Jede Art mit jedem Gesicht als Figur von vorn."""
    for kind in TYPES:
        for file in sorted(ctx.source(f"assets/{MOD}/textures/entity/soldier/{kind}_1.png").parent.glob(f"{kind}_[0-9].png")):
            Board.made[f"figur/{file.stem}"] = doll(ctx, f"soldier/{file.stem}")


def desk() -> str:
    """Der Tisch fürs Tuch (sein Modell trägt Bretter aus dem Spiel, darum ein eigenes Bild): eine Karte darauf, ein Fähnchen, ein Dolch."""
    Board.made["feldtisch"] = boards.drawing("................ .......rr....... .......rrr...... .......s........ ....wwwswwww.... ...wwbbwwwgwwk.. ..wwbbbbwwwwkww. .pwwwbbwwgwkwwwp dpppwwwwwwwwpppd dddppppppppppddd "
                                             "dd.dddddddddd.dd dd...o....o...dd dd...o....o...dd dd...o....o...dd do............od ................",
                                             {"w": (232, 214, 172), "b": (62, 88, 168), "g": (110, 140, 70), "r": (186, 52, 44), "s": (214, 206, 190), "k": (150, 158, 170), "p": (150, 104, 60), "d": (104, 68, 38), "o": (74, 46, 24)})
    return f"{HOME}/feldtisch"


def canvas(ctx, w: int, h: int) -> Image.Image:
    """Der Bilderrahmen aus der Java-Mod in dieser Größe."""
    face = Image.open(ctx.source(f"assets/{MOD}/textures/gui/recruitment_table.png")).convert("RGBA").crop((322, 0, 390, 96))
    rim = nine(face, (w, h), 5)
    rim.paste(face.crop((5, 5, 63, 91)).resize((w - 10, h - 10), Image.BICUBIC), (5, 5))
    return rim


def entry(b: Board, i: int, x: int, y: int) -> None:
    """Eine Karte der Liste: Gesicht mit Stufe, Name, Rangsterne, Art; die dritte Zeile füllt jedes Fenster selbst."""
    n = f"mann{i}"
    b.put(b.cell(n, x, y, LIST_W, CARD, b.still(f"{HOME}/mannkarte", LIST_W, CARD, layer=1, name="karte"), b.still(f"{HOME}/mannkarte_an", LIST_W, CARD, layer=2, name="gewaehlt", rule=CHOSEN), b.art(24, 24, 5, 6, 3),
                 b.label(LIST_W - 38, x=34, y=4, layer=3, lines=1), rule=FILLED))
    b.words(f"{n}_stufe", x + 5, y + 21, 25, color=(255, 214, 110), scale=.8, align="right", shadow=True, night=True, layer=5, lines=1)
    b.words(f"{n}_sterne", x + LIST_W - 38, y + 3, 35, align="right", layer=5, lines=1)
    b.words(f"{n}_art", x + 34, y + 15, LIST_W - 38, color=MUTED, scale=.8, layer=5, lines=1)
    b.zone(f"{n}_tipp", x, y, LIST_W, CARD)


def bar(b: Board, name: str, x: int, y: int, w: int, h: int) -> None:
    rim = b.drawn("rinne", w, h, lambda: flat(w, h, (140, 118, 80), (201, 180, 138)))
    b.put(b.cell(name, x, y, w, h, b.still(rim, w, h, layer=1, name="rinne"), {"feld": {"type": "panel", "size": [w - 2, h - 2], "layer": 2, "controls": [{f"balken@{SPACE}.balken": {}}]}}, rule=FILLED, layer=6))


def prices(b: Board, name: str, x: int, y: int, count: int) -> None:
    """Was es kostet, als Fächer: erst die Münzen, dann die Ausrüstung; was fehlt, ist rot hinterlegt."""
    for i in range(count):
        sx = x + 20 * i
        b.put(b.cell(f"{name}{i}", sx, y, 18, 18, b.still(f"{HOME}/preisfach", 18, 18, layer=1, name="fach"), b.still(f"{HOME}/preisfach_fehlt", 14, 14, 2, 2, 2, "fehlt", "(('%.6s' * #form_button_text) = '§c§4')"),
                     b.art(16, 16, 1, 1, 3), b.label(18, x=0, y=10, color=(255, 255, 255), scale=.8, align="right", shadow=True, layer=4, lines=1), rule=FILLED, night=True, layer=4))
        b.zone(f"{name}{i}_tipp", sx, y, 18, 18, press=False, look=None, wide=130, layer=6)


def frame(ctx, name: str, mark: str, icon: str) -> Board:
    b = Board(name, mark, parchment(ctx))
    atlas = Image.open(ctx.source(f"assets/{MOD}/textures/gui/recruitment_table.png")).convert("RGBA")
    x, y, w, h = FRAME
    b.pasted(canvas(ctx, w, h), x, y)
    slot, lack = atlas.crop((392, 0, 410, 18)), Image.new("RGBA", (4, 4), (208, 58, 40, 110))
    card, lit = Image.new("RGBA", (LIST_W, CARD), (255, 246, 220, 70)), Image.new("RGBA", (LIST_W, CARD), (255, 232, 170, 110))
    ImageDraw.Draw(card).rectangle((0, 0, LIST_W - 1, CARD - 1), outline=(194, 164, 114, 255))
    ImageDraw.Draw(card).rectangle((4, 5, 29, 30), fill=(90, 65, 38, 255))
    ImageDraw.Draw(lit).rectangle((0, 0, LIST_W - 1, CARD - 1), outline=(200, 144, 42, 255))
    ImageDraw.Draw(lit).rectangle((1, 1, LIST_W - 2, CARD - 2), outline=(224, 176, 74, 150))
    ImageDraw.Draw(lit).rectangle((4, 5, 29, 30), fill=(90, 65, 38, 255))
    Board.made.update({"preisfach": slot, "preisfach_fehlt": lack, "mannkarte": card, "mannkarte_an": lit})
    b.head(icon, right="armee")
    b.line(166, TOP, 1, 172)
    for i in range(SHOWN):
        entry(b, i, LIST, TOP + STEP * i)
    b.put(b.cell("figur", x, y, w, h, b.art(48, 96, (w - 48) // 2, h - 101, 2)))
    b.words("wer", x - 3, y + h + 3, w + 6, align="center", lines=1)
    # die Werte
    b.words("art", INFO, 34, INFO_W, lines=1)
    b.words("rang", INFO, 45, INFO_W, color=STAR, lines=1)
    b.words("stufe", INFO, 57, 48, lines=1)
    bar(b, "stufe_balken", INFO + 50, 58, INFO_W - 51, 6)
    b.zone("stufe_tipp", INFO, 55, INFO_W, 12, look=None, press=False)
    for i, icon in enumerate(("textures/ui/heart", "textures/ui/armor_full", None)):
        b.put(b.cell(f"wert{i}", INFO, 69 + 12 * i, INFO_W, 11, *([b.still(icon, 9, 9, 0, 1, 1, "bild")] if icon else [b.art(11, 11, -1, 0, 1)]), b.label(INFO_W - 14, x=13, y=1, layer=1, lines=1), rule=FILLED))
    b.notice(8, 172, 192)                                                             # wie in Java im Tuch, wo sonst „Armee“ steht: So bleiben alle Knöpfe frei
    return b


def table(ctx) -> Board:
    """Der Feldherrentisch."""
    b = frame(ctx, "heer", "§w§i", desk())
    boards.leaves(b, 191, LIST + LIST_W)
    for i in range(SHOWN):
        x, y, n = LIST, TOP + STEP * i, f"mann{i}"
        bar(b, f"{n}_leben", x + 34, y + 27, 72, 5)
        b.put(b.cell(f"{n}_zug", x + LIST_W - 40, y + 25, 9, 9, b.still("textures/items/iron_sword", 9, 9, layer=1, name="schwert"), rule=FILLED, layer=6))
        b.put(b.cell(f"{n}_brot", x + LIST_W - 28, y + 25, 26, 10, b.still("textures/items/bread", 9, 9, 0, 0, 1, "brot"), b.label(15, x=11, y=1, scale=.8, layer=1, lines=1), rule=FILLED, layer=6))
    # im Tuch, links neben der Armee, das Lager: Zelte, Eintopf, Feldschere
    for i, icon in enumerate(("tent", "field_kitchen", "bandage")):
        b.put(b.cell(f"lager{i}", 176 + 30 * i, 8, 28, 14, b.still(f"textures/kaw/item/{icon}{'' if icon == 'bandage' else '_icon'}", 12, 12, 0, 1, 1, "bild"), b.label(16, x=13, y=4, color=(233, 221, 191), scale=.8, shadow=True, layer=1, lines=1), rule=FILLED, night=True, layer=5))
        b.zone(f"lager{i}_tipp", 176 + 30 * i, 8, 28, 14, look=None, press=False, layer=6)
    b.knob("mehr", FRAME[0] + FRAME[2] - 19, FRAME[1] + 5, 14, 14, icon=("textures/kaw/item/command_baton", 11), wide=130)
    b.words("rang_titel", INFO, 107, INFO_W, lines=1)
    prices(b, "rangpreis", INFO, 117, 5)
    b.words("hoechster", INFO, 120, INFO_W, color=MUTED, lines=1)
    b.knob("davor_art", INFO, 138, 13, 12, icon=(f"{HOME}/zeichen_links", 6))
    b.words("neue_art", INFO + 14, 140, INFO_W - 28, color=(138, 90, 16), align="center", lines=1)
    b.zone("neue_art_tipp", INFO + 14, 138, INFO_W - 28, 12, look=None, press=False)
    b.knob("danach_art", INFO + INFO_W - 13, 138, 13, 12, icon=(f"{HOME}/zeichen_rechts", 6))
    prices(b, "artpreis", INFO, 152, 5)
    b.words("keine_art", INFO, 140, INFO_W, color=MUTED, scale=.8, lines=3)
    b.knob("befoerdern", 171, 184, 106, 17, key=f"{RECRUIT}.rank_up", wide=180)
    b.knob("ausbilden", 281, 184, 108, 17, key=f"{RECRUIT}.promote", wide=180)
    b.line(LIST, 206, 378)
    for i, name in enumerate(("heilen", "proviant", "zug")):
        boards.sign(b, name, LIST + 127 * i, 211, 123, 20, wide=190, picture=13)
    # niemand im Lager: links steht es, rechts, wie das Heer wächst
    b.words("niemand", LIST + 2, TOP + 3, LIST_W - 4, color=MUTED, lines=8)
    box = b.drawn("heerkasten", 218, 168, lambda: about(218, 168))
    b.put(b.cell("wachsen", 171, TOP, 218, 168, b.still(box, 218, 168, layer=1, name="kasten"), b.still("textures/items/iron_helmet", 16, 16, 7, 7, 2, "helm"), b.label(188, x=28, y=11, layer=2, lines=1), rule=FILLED, layer=14))
    b.words("wachsen_text", 179, TOP + 30, 202, color=MUTED, layer=15, lines=12)
    return b


def about(w: int, h: int) -> Image.Image:
    image = Image.new("RGBA", (w, h), (232, 214, 172, 255))
    ImageDraw.Draw(image).rectangle((0, 0, w - 1, h - 1), outline=(194, 164, 114, 255))
    return image


def mercenaries(ctx) -> Board:
    """Die Söldnertafel."""
    b = frame(ctx, "soeldner", "§w§j", "textures/kaw/item/gold_coin")
    for i in range(SHOWN):
        b.words(f"mann{i}_sold", LIST + 34, TOP + STEP * i + 25, LIST_W - 38, layer=5, lines=1)
        b.words(f"hinweis{i}", LIST + 2, TOP + STEP * i + 2, LIST_W - 4, color=MUTED, scale=.85, lines=8)       # (steht unter dem letzten, der wartet)
    b.words("sold_titel", INFO, 107, INFO_W, lines=1)
    prices(b, "sold", INFO, 118, 3)
    b.line(171, 166, 218)
    b.words("text", 171, 170, 218, lines=3)
    b.put(b.cell("schild", *FRAME, b.still("textures/items/sign", 32, 32, 26, 40, 1, "tafel"), rule=FILLED))
    b.words("tafel_titel", INFO, 34, INFO_W, lines=1)
    b.words("tafel_text", INFO, 48, INFO_W, color=MUTED, lines=10)
    b.line(LIST, 206, 378)
    b.said("gui.kingdomsatwar.town.purse", LIST + 2, 216, 70, color=MUTED, lines=1)
    b.words("boerse", LIST + 74, 216, 140, lines=1)
    b.knob("anheuern", 266, 211, 123, 20, key=f"{MERCENARIES}.hire", wide=190)
    return b


__all__ = ["table", "mercenaries", "soldiers"]
