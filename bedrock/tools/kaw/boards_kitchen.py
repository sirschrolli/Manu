"""Das Kochbuch einer Kochstelle (client/kitchen/KitchenScreen): links alle Gerichte, rechts das gewählte mit Zutaten, Wirkung, Menge und dem roten Knopf – ein einziges Fenster, aus
denselben Bildern wie in Java (textures/gui/kitchen/book.png), nur größer, weil Schrift hier nicht schmaler werden kann. Das Script dazu: craft/cookbook.js.

In Java rollt die Liste und bleibt beim Klicken stehen. Hier bringt jeder Klick das Fenster neu, und ein gerolltes finge oben an: Darum beginnt die Liste dort, wo das Script es sagt (kurz vor
dem gewählten Gericht), reicht ein paar Seiten weit, die man mit dem Mausrad rollt, und in der Spalte daneben stecken Lesezeichen für jede Welt."""
from PIL import Image, ImageDraw

from . import boards
from .board_ui import FILLED, HOME, Board, flat, share, when
from .common import MOD
from .hero_ui import WINDOW

ROWS, STEP, SHOWN, GROUPS, NEEDS, TIGHT = 33, 17, 12, 9, 5, 8
#: Liste (links, oben, breit), Spalte der Lesezeichen, rechte Seite, Oberkante der Zutaten, der Menge und des Knopfs
LEFT, TOP, LIST = 9, 22, 187
MARKS, RIGHT, WIDE = 201, 229, 159
FOOD, AMOUNT, FOOT = 81, 190, 207
WORLDS = ("overworld", "nether", "end", "shadow", "fae", "sea", "abyss", "legend")
TITLE, NAME, GOLDEN, LABEL = (244, 232, 208), (255, 240, 208), (232, 200, 120), (232, 216, 184)


def looks(*signs: str) -> str:
    """Trägt der Knopf eines dieser Zeichen?"""
    one, *more = (f"(('%.6s' * #form_button_text) = '{sign}')" for sign in reversed(signs))
    for other in more:                                                 # (von hinten geschachtelt: Nach „))“ darf nichts mehr folgen, EXP-59)
        one = f"({other} or {one})"
    return one


#: Aussehen einer Zeile: 5 eine Überschrift; 0 ein Gericht, 2 es lässt sich gerade kochen, 4 das Rezept fehlt; 3, 6 und 7 dasselbe für das gewählte
HEAD, PICKED, READY, LOCKED = looks("§c§5"), looks("§c§3", "§c§6", "§c§7"), looks("§a§2", "§c§6"), looks("§a§4", "§c§7")


def sway(i: int, first: int, last: int) -> int:
    """Hin und zurück durch dieselben Spalten: Holz und Leder werden länger, ohne dass man eine Naht sieht."""
    span = last - first
    i %= 2 * span
    return first + (i if i <= span else 2 * span - i)


def ground(book: Image.Image) -> Image.Image:
    """Das aufgeschlagene Buch aus Java (316 × 222), auf 400 × 246 gezogen: Rahmen, Ecken und Kanten bleiben, wie sie sind."""
    wide, high = WINDOW
    across = [*range(9), *(sway(i, 9, 134) for i in range(LIST + 1)), *range(135, 139), *(sway(i, 139, 143) for i in range(18)), *range(144, 152)]
    across += [sway(i, 152, 296) for i in range(wide - len(across) - 19)] + [*range(297, 316)]                  # (der Nagel unten rechts nur einmal)
    down = [*range(22), *(sway(i, 22, 200) for i in range(high - 22 - 21)), *range(201, 222)]
    source, out = book.crop((0, 0, 316, 222)).convert("RGB").load(), Image.new("RGB", WINDOW)
    target = out.load()
    for y, from_y in enumerate(down):
        for x, from_x in enumerate(across):
            target[x, y] = source[from_x, from_y]
    return out


def pictures(book: Image.Image) -> None:
    """Zeilen, Zeichen und Knöpfe."""
    cut = lambda x, y, w, h: book.crop((x, y, x + w, y + h))  # noqa: E731
    made = Board.made
    for name, y in (("kueche_zeile_an", 0), ("kueche_zeile_wahl", 16), ("kueche_zeile_kopf", 32)):
        made[name] = cut(320, y, 124, 16).resize((LIST - 1, 16), Image.BICUBIC)
    for name, y in (("koch", 48), ("koch_an", 68), ("koch_zu", 88)):
        made[f"{name}_80x20"] = cut(320, y, 80, 20).convert("RGB")
    made["kueche_haken"], made["kueche_kreuz"] = cut(400, 64, 9, 9), cut(409, 64, 9, 9)
    left, right = cut(418, 64, 7, 9), cut(425, 64, 7, 9)
    made.update({"kueche_links": left, "kueche_rechts": right, "kueche_hoch": right.rotate(90, expand=True), "kueche_runter": left.rotate(90, expand=True)})
    signs = {world: cut(400 + 9 * i, 80, 9, 9) for i, world in enumerate(WORLDS)} | {"home": LOAF()}
    for world, sign in signs.items():                                               # auf dem Lesezeichen, und in der Liste vor dem Namen der Welt
        head = Image.new("RGBA", (16, 16))
        head.paste(sign, (4, 3))
        made[f"kueche_{world}"], made[f"kueche_{world}_kopf"] = sign, head
    # Knöpfe aus demselben Holz wie der Rahmen: gewöhnlich, unter der Maus
    for w in (13, 18, 46):
        made[f"herd_{w}x14"] = flat(w, 14, (10, 6, 4), (84, 57, 29), (136, 95, 46), (54, 36, 18))
        made[f"herd_an_{w}x14"] = flat(w, 14, (242, 193, 78), (112, 77, 39), (170, 122, 62), (70, 47, 23))
        made[f"herd_zu_{w}x14"] = flat(w, 14, (28, 19, 13), (42, 30, 21), (54, 39, 27), (32, 23, 16))
    dot, lock = Image.new("RGBA", (9, 9)), Image.new("RGBA", (9, 9))
    pen = ImageDraw.Draw(dot)
    pen.rectangle((2, 3, 5, 6), fill=(108, 208, 96))
    pen.line((2, 3, 4, 3), fill=(176, 240, 160))
    pen = ImageDraw.Draw(lock)                                                      # (KitchenScreen.lock)
    for box, color in (((2, 0, 6, 0), (58, 46, 34)), ((2, 1, 2, 2), (58, 46, 34)), ((6, 1, 6, 2), (58, 46, 34)), ((3, 1, 5, 1), (184, 168, 144)), ((1, 3, 7, 7), (58, 46, 34)), ((2, 4, 6, 6), (216, 168, 64)),
                       ((2, 4, 6, 4), (244, 208, 112)), ((4, 5, 4, 6), (90, 64, 32))):
        pen.rectangle(box, fill=color)
    made["kueche_da"], made["kueche_schloss"] = dot, lock
    tab = lambda fill, edge: Image.composite(Image.new("RGB", (18, 17), edge), Image.new("RGB", (18, 17), fill), ring(18, 17))  # noqa: E731
    made["kueche_marke"], made["kueche_marke_an"], made["kueche_marke_wahl"] = tab((44, 31, 21), (99, 68, 39)), tab((74, 52, 32), (242, 193, 78)), tab((92, 62, 30), (200, 150, 60))


def LOAF() -> Image.Image:  # noqa: N802
    """Ein kleines Brot für die einfache Küche (Java verkleinert dafür das von Minecraft)."""
    return boards.drawing("......... ...ddd... ..dlhhdd. .dlhhbbhd .dhbhhbbd dlhhbbhbd dhbbhbbdd .dddddddd .........", {"d": (92, 56, 24), "l": (244, 206, 132), "h": (222, 168, 86), "b": (182, 122, 54)})


def ring(w: int, h: int) -> Image.Image:
    mask = Image.new("L", (w, h))
    ImageDraw.Draw(mask).rectangle((0, 0, w - 1, h - 1), outline=255)
    return mask


def path(name: str) -> str:
    return f"{HOME}/{name}"


def row(b: Board, i: int) -> dict:
    """Eine Zeile der Liste: ein Gericht (Bild, Name, ganz rechts ein grüner Punkt oder ein Schloss) oder die Überschrift einer Welt. Ein Klick wählt es."""
    return {f"zeile{i}": {"type": "panel", "size": ["100%", STEP], "collection_index": b.slot(f"gericht{i}", True), "bindings": when(FILLED), "controls": [
        b.still(path("kueche_zeile_kopf"), "100%", 16, name="kopf", rule=HEAD), b.still(path("kueche_zeile_wahl"), "100%", 16, name="wahl", rule=PICKED),
        b.key(b.still(path("kueche_zeile_an"), "100%", 16, name="glanz")), b.art(16, 16, 1, 0, 4), b.label(LIST - 34, x=20, y=4, layer=4, lines=1),
        b.still(path("kueche_da"), 9, 9, LIST - 12, 4, 4, "da", READY), b.still(path("kueche_schloss"), 9, 9, LIST - 12, 4, 4, "zu", LOCKED)]}}


def need(b: Board, name: str, y: int, high: int) -> None:
    """Eine Zutat: Bild, „12× Rohes Rindfleisch“, Haken oder Kreuz; unter der Maus, was alles dafür gilt und wie viel er dabeihat."""
    size = min(16, high)
    b.put(b.cell(name, RIGHT, y, WIDE, high, b.art(size, size, 0, 0, 1), b.label(WIDE - 31, x=19, y=(size - 8) // 2, layer=1, lines=1), rule=FILLED, night=True))
    b.put(b.cell(f"{name}_tipp", RIGHT, y, WIDE, high, b.art(9, 9, WIDE - 10, (size - 9) // 2 + 1, 2), b.look(b.hint(RIGHT, y, WIDE - 24, high, 150)), night=True, layer=4))


def book(ctx) -> Board:
    sheet = Image.open(ctx.source(f"assets/{MOD}/textures/gui/kitchen/book.png")).convert("RGBA")
    pictures(sheet)
    b = Board("kochbuch", "§e§0", ground(sheet))
    b.ink = LABEL
    b.loose.append({"titel": {"type": "label", "layer": 6, "text": "#title_text", "localize": False, "color": share(TITLE), "shadow": True, "size": ["default", 10], "anchor_from": "top_middle", "anchor_to": "top_middle",
                              "offset": [0, 7], "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}})
    b.way(WINDOW[0] - 41, 2)
    # links: die Liste und ihre Lesezeichen
    b.scroll("liste", LEFT - 2, TOP, LIST + 5, STEP * SHOWN, [row(b, i) for i in range(ROWS)])
    for i in range(GROUPS + 2):
        name = "hoch" if not i else "runter" if i > GROUPS else f"marke{i - 1}"
        y = TOP + 1 + 18 * i if 0 < i <= GROUPS else TOP + 1 if not i else TOP + 1 + 18 * (GROUPS + 1)
        tip = b.hint(MARKS, y, 18, 17, 130)
        b.put(b.cell(name, MARKS, y, 18, 17, b.still(path("kueche_marke"), 18, 17), b.still(path("kueche_marke_wahl"), 18, 17, layer=2, name="wahl", rule=looks("§a§3")),
                     b.key(b.still(path("kueche_marke_an"), 18, 17, name="glanz"), tip), b.art(9, 9, 0, 0, 5, anchor_from="center", anchor_to="center"), rule=FILLED, night=True, layer=5))
    # rechts: das Gericht
    b.picture("bild", RIGHT, 27, 32, 32)
    b.zone("bild_tipp", RIGHT, 27, 32, 32, press=False, look=None, wide=150)
    b.words("name", RIGHT + 37, 29, WIDE - 37, high=30, night=True, color=NAME, lines=3)
    games = [{f"spiel{i}": {"type": "stack_panel", "orientation": "horizontal", "size": ["100%c", 16], "collection_index": b.slot(f"spiel{i}", True), "bindings": when(FILLED), "controls": [
        {"zeichen": {"type": "panel", "size": [18, 16], "controls": [b.art(16, 16, 0, 0, 1)]}},
        {"name": {"type": "panel", "size": ["100%c + 8px", 16], "controls": [{"wort@kaw_gitter.knopftext": {"size": ["default", 10], "offset": [0, 0], "color": share(LABEL), "layer": 1,
                                                                                                           "anchor_from": "left_middle", "anchor_to": "left_middle"}}]}}]}} for i in range(2)]
    b.stack("spiele", RIGHT, 62, [WIDE, 16], games, flat=True)
    for i in range(NEEDS):
        need(b, f"zutat{i}", FOOD + 16 * i, 16)
    for i in range(2):                                                               # welcher Fisch hineinkommt
        for side, name in enumerate(("links", "rechts")):
            x = RIGHT + WIDE - 25 + 13 * side
            b.put(b.cell(f"fisch{i}_{name}", x, FOOD + 1 + 16 * i, 12, 14, b.key(b.still(path("kueche_marke_an"), 12, 14, name="glanz"), b.hint(x, FOOD + 16 * i, 12, 14, 130)),
                         b.still(path(f"kueche_{name}"), 7, 9, 0, 0, 5, "pfeil", anchor_from="center", anchor_to="center"), rule=FILLED, night=True, layer=6))
    for i in range(TIGHT):
        need(b, f"eng{i}", FOOD + 13 * i, 13)
    for n in range(2, NEEDS + 1):                                                    # was es bewirkt, gleich unter der letzten Zutat
        b.words(f"wirkung{n}", RIGHT, FOOD + 2 + 16 * n, WIDE, high=22, night=True, color=(140, 180, 255), lines=2)
    # die Menge
    b.words("menge", RIGHT, AMOUNT + 4, 28, night=True, scale=.8, lines=1)
    for name, x, w in (("weniger10", 28, 18), ("weniger", 47, 13), ("mehr", 80, 13), ("mehr10", 94, 18)):
        b.knob(name, RIGHT + x, AMOUNT, w, 14, wood="herd", scale=.8, pad=0)
    b.put(b.cell("zahl", RIGHT + 60, AMOUNT, 20, 14, b.key(b.still(path("kueche_marke_an"), 20, 14, name="glanz"), b.hint(RIGHT + 60, AMOUNT, 20, 14, 130)),
                 rule=FILLED, night=True, layer=5))
    b.put(b.cell("zahl_wort", RIGHT + 60, AMOUNT, 20, 14, b.label(20, y=3, color=NAME, align="center", shadow=True, layer=2, lines=1), rule=FILLED, night=True, layer=7))
    b.knob("alles", RIGHT + WIDE - 46, AMOUNT, 46, 14, wood="herd", scale=.8, pad=0, color=GOLDEN)
    # unten: was es ergibt (oder: das Rezept fehlt), und los
    b.words("ergibt", RIGHT, FOOT + 6, 76, night=True, color=(200, 184, 152), lines=1)
    b.picture("schloss", RIGHT, FOOT - 11, 9, 9)
    b.words("fehlt", RIGHT + 12, FOOT - 10, 66, high=30, night=True, color=(224, 160, 112), scale=.8, lines=4)
    b.knob("kochen", RIGHT + WIDE - 80, FOOT, 80, 20, wood="koch", key=f"kitchen.{MOD}.cook", wide=150, color=(255, 244, 220))
    b.words("wo", RIGHT + WIDE - 80, FOOT + 6, 80, night=True, align="center", color=GOLDEN, lines=1)
    return b


def table() -> str:
    """Zahlen, die das Script braucht."""
    return (f"/** Das Kochbuch: so viele Zeilen hat die Liste, so viele sind zugleich zu sehen, so viele Zutaten stehen groß da (mehr rücken zusammen). */\n"
            f"export const BOOK_ROWS = {ROWS}, BOOK_SHOWN = {SHOWN}, BOOK_NEEDS = {NEEDS};\n")


__all__ = ["book", "table"]
