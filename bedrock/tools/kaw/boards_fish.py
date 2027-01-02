"""Das Fischbuch (client/fishing/FishBookScreen) und der Fischbeutel (FishBagScreen), mit den Bildern und Maßen der Java-Mod. Links stecken zehn Lesezeichen im Buch; die linke Seite zeigt die
Gewässer eines Kapitels (Seite „fischbuch“) oder die Arten eines Gewässers in Fächern („fischarten“), die rechte die gewählte Art. Das Script dazu: fishing/board.js.
Gerollt wird mit dem Mausrad wie in Java; was nebeneinander steht (Name und Zahl, fünf Fächer), sind eigene Stapel, die gleich hoch wachsen."""
from PIL import Image

from . import boards
from .board_ui import CORNER, FILLED, HOME, SPACE, WORD, Board, share, when
from .common import BEDROCK, MOD

INK, MUTED, SEA = (58, 36, 20), (122, 98, 72), (28, 78, 106)
#: linke Kante des Buchs in der Seite (davor stecken die Lesezeichen), dann wie in Java: linke und rechte Buchseite, ihre Breite, oben
BOOK, LEFT, RIGHT, WIDE, TOP = 26, 46, 198, 128, 16
CHAPTERS, WATERS, FISH, COLUMNS, BAG = 10, 50, 60, 5, 80
PICKED = "((('%.6s' * #form_button_text) = '§a§3') or (('%.6s' * #form_button_text) = '§c§3'))"
RARE = "(('%.6s' * #form_button_text) = '§a§2')"
#: Java setzt einen langen Namen schmaler, damit er in seine Zeile passt. Eine Schrift hier hat eine feste Größe: Das Script sagt mit §2, dass die kleine gemeint ist
SMALL = "((('%.6s' * #form_button_text) = '§a§2') or (('%.6s' * #form_button_text) = '§c§2'))"


def atlas(ctx, name: str):
    image = Image.open(ctx.source(f"assets/{MOD}/textures/gui/fishing/{name}.png")).convert("RGBA")
    return lambda x, y, w, h: image.crop((x, y, x + w, y + h))


def front(name: str, size: int, w, *, x=0, y=0, **style) -> dict:
    """Nur die ersten Bytes eines Knopftexts (der ganze Text ist der Hinweis): der Punkt der Seltenheit, die Zahl im Fach."""
    (_, spec), = Board("", "", Image.new("RGBA", (1, 1))).label(w, x=x, y=y, lines=1, **style).items()
    return {name: {"type": "label", "text": "#text", "localize": False, **spec, "bindings": [
        WORD, {"binding_type": "view", "binding_condition": "always", "source_property_name": f"('%.{size}s' * #form_button_text)", "target_property_name": "#text"}]}}


def either(b: Board, w, *, x=0, y=0, wider=0, **style) -> list:
    """Eine Zeile Text in gewöhnlicher oder (Zeichen §2) kleiner Schrift; `wider`: So viel mehr Platz darf die kleine haben."""
    pair = [next(iter(b.label(w + more, x=x, y=y + low, scale=scale, lines=1, **style).values())) for scale, more, low in ((1, 0, 0), (.8, wider, 1))]
    return [{f"{name}@kaw_gitter.knopftext": {**spec, "bindings": when(rule)}} for name, spec, rule in zip(("wort", "klein"), pair, (f"(not {SMALL})", SMALL))]


def long_names(ctx) -> list:
    """Welche Gewässer einen Namen haben, der in gewöhnlicher Schrift nicht neben die Zahl passt (in einer der beiden Sprachen)."""
    names = {}
    for code, lines in ctx.java_lang.items():
        own = dict(line.split("=", 1) for line in (BEDROCK / f"rp/texts/angeln.{code}.lang").read_text(encoding="utf-8").splitlines() if line.startswith("kaw.biome."))
        for key, value in [*((f"{MOD}:{key.rsplit('.', 1)[1]}", value) for key, value in lines.items() if key.startswith(f"biome.{MOD}.") and key.count(".") == 2),
                           *((f"minecraft:{key[10:]}", value) for key, value in own.items())]:
            names[key] = max(names.get(key, 0), len(value))
    return sorted(key for key, size in names.items() if size > 13)


def row(b: Board, name: str, w: int, *, gap=0, icon=None, extra=(), top=0, **style) -> dict:
    """Eine Zeile in einem Stapel: so hoch wie ihr Text (`gap`: Luft darüber), ohne Text fehlt sie."""
    left = 12 if icon else 0
    return {f"zeile_{name}": {"type": "panel", "size": [w, f"100%cm + {gap + top}px"], "collection_index": b.slot(name), "bindings": when(FILLED), "controls": [
        *([b.still(icon, 9, 9, 1, gap - 1, 1, "zeichen")] if icon else []), *extra, b.label(w - left, x=left, y=gap + top, **style)]}}


def rolling(b: Board, name: str, x, y, w, h, stacks: list) -> None:
    """Ein Rollfeld aus Stapeln nebeneinander: `stacks` = [(linke Kante, Breite, Bausteine)], jeder Baustein liest seinen eigenen Knopf."""
    b.parts[f"{b.name}_{name}"] = {"type": "panel", "size": ["100%", "100%cm"], **CORNER, "controls": [
        {f"spalte{i}": {"type": "stack_panel", "orientation": "vertical", "size": [wide, "100%c"], **CORNER, "offset": [left, 0], "collection_name": "form_buttons", "controls": cells}}
        for i, (left, wide, cells) in enumerate(stacks)]}
    b.loose.append({f"rolle_{name}@common.scrolling_panel": {
        "$show_background": False, "$scroll_size": [5, "100% - 4px"], "$scrolling_pane_size": ["100% - 4px", "100% - 2px"], "$scrolling_pane_offset": [2, 0], "$scroll_bar_right_padding_size": [0, 0],
        **CORNER, "size": [w, h], "offset": [x, y], "layer": 4, "$scrolling_content": f"{SPACE}.{b.name}_{name}"}})


def tip(b: Board, x, y, w, h, wide) -> dict:
    """Ein Hinweis aus einem Rollfeld heraus: Das Feld schneidet ihn nicht ab."""
    (name, spec), = b.hint(x, y, w, h, wide).items()
    return {name: {**spec, "allow_clipping": False}}


def book(ctx, name: str, mark: str) -> Board:
    cut, ground = atlas(ctx, "book"), Image.new("RGBA", (BOOK + 336, 200))
    ground.alpha_composite(cut(0, 0, 320, 200), (BOOK, 0))
    b = Board(name, mark, ground, size=ground.size)
    b.ink = INK
    for i in range(CHAPTERS):
        for look, tag, x, sign in (("", 368, 4, 10), ("_hin", 368, 2, 10), ("_auf", 400, 4, 5)):
            image = Image.new("RGBA", (BOOK, 18))
            image.paste(cut(tag, 24, BOOK - x, 18), (x, 0))
            image.alpha_composite(cut(320 + 14 * i, 70, 12, 12), (x + sign, 3))
            Board.made[f"lesezeichen{i}{look}"] = image
        y, hint = 10 + 18 * i, b.hint(0, 10 + 18 * i, BOOK, 18, 200)
        b.put(b.cell(f"band{i}", 0, y, BOOK, 18, b.key(b.fixed("hin", f"{HOME}/lesezeichen{i}_hin", BOOK, 18, 0, 0, 1), hint, default=b.fixed("", f"{HOME}/lesezeichen{i}", BOOK, 18, 0, 0, 1)[""]),
                     b.look(hint), b.still(f"{HOME}/lesezeichen{i}_auf", BOOK, 18, layer=5, name="auf", rule=PICKED), rule=FILLED, night=True, layer=3))
    # linke Seite: Titel, wie voll das Buch ist, das Kapitel; ganz unten, was schon am Haken hing
    b.put({"buchtitel": {"type": "label", "layer": 3, "text": "#title_text", "localize": False, "color": share(SEA), "size": [74, 10], **CORNER, "offset": [LEFT + 2, TOP + 1],
                         "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}})
    b.words("arten", LEFT + 60, TOP + 1, WIDE - 62, color=MUTED, align="right", lines=1)
    b.pasted(cut(320, 104, 102, 8), LEFT + 13, TOP + 12)
    Board.made["balken_meer"] = cut(320, 114, 100, 6)
    b.put(b.cell("voll", LEFT + 14, TOP + 13, 100, 6, {f"balken@{SPACE}.balken": {}}))
    b.words("kapitel", LEFT + 3, TOP + 24, 78, lines=1)
    b.words("kapitel_zahl", LEFT + 70, TOP + 24, WIDE - 72, color=MUTED, align="right", lines=1)
    b.words("summe", LEFT, 178, WIDE, color=MUTED, scale=.8, align="center", lines=1)
    b.zone("summe_tipp", LEFT, 175, WIDE, 12, look=None, press=False)
    # rechte Seite: die Art
    b.pasted(cut(320, 24, 44, 44), RIGHT, TOP)
    b.pasted(cut(320, 94, 110, 7), RIGHT + 9, TOP + 48)
    b.picture("bild", RIGHT + 6, TOP + 6, 32, 32)
    w = WIDE - 40                                                                    # (bis an den Rand des Papiers; ein langer Name steht in kleiner Schrift, wie Java ihn schmaler setzt)
    b.stack("kopf", RIGHT + 49, TOP, [w, "100%c"], [row(b, "name", w, lines=1), row(b, "langer_name", w, scale=.8, lines=2), row(b, "seltenheit", w, gap=1, lines=1), row(b, "sterne", w, gap=1, lines=1),
                                                  row(b, "zahl", w, gap=1, color=MUTED, scale=.8, lines=1)])
    for i, sign in enumerate(("ort", "zeit", "wetter", "groesse", "rekord", None, "wirkung")):
        if sign:
            Board.made[f"fisch_{sign}"] = cut(320 + 11 * i, 124, 9, 9)
    Board.made["fisch_trenner"] = cut(320, 94, 110, 7)
    line = b.still(f"{HOME}/fisch_trenner", 110, 7, 9, 5, 1, "trenner")
    b.scroll("angaben", RIGHT - 2, TOP + 57, WIDE + 9, 113, [
        *(row(b, sign, WIDE, gap=3 if i else 1, icon=f"{HOME}/fisch_{sign}", **({"color": SEA} if sign == "rekord" else {})) for i, sign in enumerate(("ort", "zeit", "wetter", "groesse", "rekord", "wirkung"))),
        row(b, "notiz", WIDE, gap=15, color=MUTED, extra=[line])])
    return b


def waters(ctx) -> Board:
    """Die Gewässer eines Kapitels: je Zeile der Name und wie viele Arten man hat."""
    b = book(ctx, "fischbuch", "§w§k")
    w, high = WIDE - 7, 13
    stripe = [b.drawn(f"wasserzeile{i}", w, high - 1, lambda alpha=alpha: Image.new("RGBA", (w, high - 1), (58, 36, 20, alpha))) for i, alpha in enumerate((0x1C, 0x0C))]
    lit = b.drawn("wasserzeile_hin", w, high - 1, lambda: rim(w, high - 1))
    names, counts = [], []
    for i in range(WATERS):
        names.append({f"zeile{i}": {"type": "panel", "size": [w, high], "collection_index": b.slot(f"wasser{i}"), "bindings": when(FILLED), "controls": [
            b.still(stripe[i % 2], w, high - 1, layer=1, name="streif"), b.key(b.fixed("hin", lit, w, high - 1, 0, 0, 1)), *either(b, w - 44, x=3, y=2, wider=14, color=MUTED, layer=4)]}})
        counts.append({f"zahl{i}": {"type": "panel", "size": [44, high], "collection_index": b.slot(f"wasser{i}_zahl"), "bindings": when(FILLED), "controls": [
            b.label(44, y=2, color=MUTED, align="right", layer=5, lines=1)]}})
    rolling(b, "gewaesser", LEFT - 1, TOP + 36, WIDE + 5, 119, [(0, w, names), (w - 46, 44, counts)])
    return b


def rim(w: int, h: int) -> Image.Image:
    image = Image.new("RGBA", (w, h), (156, 134, 96, 255))
    image.paste((255, 242, 176, 90), (1, 1, w - 1, h - 1))
    return image


def kinds(ctx) -> Board:
    """Die Arten eines Gewässers in Fächern, fünf nebeneinander."""
    b, cut = book(ctx, "fischarten", "§w§l"), atlas(ctx, "book")
    w = WIDE - 2
    b.put(b.cell("gewaesser", LEFT + 1, TOP + 35, w, 12, b.still(b.drawn("wasserzeile0", w, 12, lambda: Image.new("RGBA", (w, 12), (58, 36, 20, 0x1C))), w, 12, layer=1, name="streif"), *either(b, w - 44, x=3, y=2, wider=14, layer=4), rule=FILLED))
    b.words("gewaesser_zahl", LEFT + WIDE - 40, TOP + 37, 37, color=SEA, align="right", layer=5, lines=1)
    b.put(b.cell("gewaesser_zu", LEFT + 1, TOP + 35, w, 12, b.key(b.fixed("hin", b.drawn("wasserzeile_hin", w, 12, lambda: rim(w, 12)), w, 12, 0, 0, 1)), layer=4))
    for look, x in (("", 320), ("_hin", 344), ("_an", 368), ("_selten", 392)):
        Board.made[f"fischfach{look}"] = cut(x, 0, 22, 22)
    columns = [[] for _ in range(COLUMNS)]
    for i in range(FISH):
        hint = tip(b, LEFT + 2 + 25 * (i % COLUMNS), 100, 22, 22, 150)
        columns[i % COLUMNS].append({f"fach{i}": {"type": "panel", "size": [25, 25], "collection_index": b.slot(f"fisch{i}", True), "bindings": when(FILLED), "controls": [
            b.still(f"{HOME}/fischfach", 22, 22, layer=1, name="fach"), b.still(f"{HOME}/fischfach_selten", 22, 22, layer=2, name="selten", rule=RARE), b.still(f"{HOME}/fischfach_an", 22, 22, layer=2, name="an", rule=PICKED),
            {"feld": {"type": "panel", "size": [22, 22], **CORNER, "layer": 2, "controls": [b.key(b.fixed("hin", f"{HOME}/fischfach_hin", 22, 22, 0, 0, 0), hint), b.look(hint)]}},
            b.art(16, 16, 3, 3, 6), front("punkt", 15, 9, x=16, y=0, layer=7)]}})
    rolling(b, "faecher", LEFT, TOP + 50, WIDE + 6, 101,[(25 * i, 25, cells) for i, cells in enumerate(columns)])
    # über sechzig Arten hat nur das Urmeer: Dann blättert man
    b.knob("davor", LEFT - 6, 175, 14, 12, icon=(f"{HOME}/zeichen_links", 6))
    b.knob("danach", LEFT + WIDE - 8, 175, 14, 12, icon=(f"{HOME}/zeichen_rechts", 6))
    return b


def bag(ctx) -> Board:
    """Der Fischbeutel: Stufe und Füllung, je Art ein Fach mit der Zahl, „Alles entnehmen“ und „Fischbuch“, was die nächste Stufe kostet."""
    cut = atlas(ctx, "bag")
    ground = cut(0, 0, 196, 186)
    b = Board("beutel", "§w§m", ground, size=ground.size)
    b.ink = INK
    b.backed()
    b.put({"titel": {"type": "label", "layer": 3, "text": "#title_text", "localize": False, "color": share((255, 233, 168)), "shadow": True, "size": [120, 10], "text_alignment": "center", **CORNER, "offset": [38, 10],
                     "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}})
    b.words("stufe", 13, 26, 70, color=SEA, lines=1)
    b.words("fuellung", 93, 26, 90, align="right", lines=1)
    Board.made.update({"balken_beutel": cut(0, 190, 170, 6), "balken_voll": cut(0, 198, 170, 6), "beutelfach_hin": cut(200, 0, 22, 22), "beutelfach_selten": cut(224, 0, 22, 22)})
    b.put(b.cell("fuellung_balken", 13, 38, 170, 6, {f"balken@{SPACE}.balken": {}}))
    columns = [[] for _ in range(8)]
    for i in range(BAG):
        hint = tip(b, 10 + 22 * (i % 8), 60, 22, 22, 170)
        columns[i % 8].append({f"fach{i}": {"type": "panel", "size": [22, 22], "collection_index": b.slot(f"fisch{i}", True), "bindings": when(FILLED), "controls": [
            b.still(f"{HOME}/beutelfach_selten", 22, 22, layer=2, name="selten", rule=RARE), b.key(b.fixed("hin", f"{HOME}/beutelfach_hin", 22, 22, 0, 0, 0), hint), b.look(hint), b.art(16, 16, 3, 3, 6),
            front("zahl", 13, 20, x=0, y=11, color=(255, 255, 255), align="right", shadow=True, layer=8)]}})
    rolling(b, "faecher", 8, 49, 185, 90, [(22 * i, 22, cells) for i, cells in enumerate(columns)])
    b.put(b.cell("leer", 20, 78, 156, 32, b.still(b.drawn("beutel_leer", 156, 32, lambda: label_ground(156, 32)), 156, 32, layer=1, name="feld"), b.label(148, x=4, y=6, color=MUTED, align="center", layer=2, lines=2), rule=FILLED, layer=12))
    b.words("hinweis", 13, 141, 112, color=MUTED, scale=.8, lines=1)
    for i, (x, w) in enumerate(((126, 12), (139, 16), (156, 28))):
        boards.sign(b, f"menge{i}", x, 139, w, 11, wide=130, scale=.8)
    b.knob("alles", 12, 152, 84, 16, key="gui.kingdomsatwar.fish_bag.take_all")
    b.knob("buch", 100, 152, 84, 16, key="gui.kingdomsatwar.fish_bag.book")
    b.knob("einpacken", 82, 23, 16, 13, icon=(f"{HOME}/zeichen_hoch", 8), wide=130)
    b.words("naechste", 8, 172, 180, color=MUTED, scale=.8, align="center", lines=1)
    return b


def label_ground(w: int, h: int) -> Image.Image:
    image = Image.new("RGBA", (w, h), (233, 216, 180, 255))
    image.paste((184, 162, 122, 255), (0, 0, w, 1))
    image.paste((184, 162, 122, 255), (0, h - 1, w, h))
    return image


__all__ = ["waters", "kinds", "bag"]
