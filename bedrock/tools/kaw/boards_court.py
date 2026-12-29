"""Hof, Turnier und Kerker, mit den Bildern und Maßen der Java-Mod: der Gesandte (client/army/EnvoyScreen), die Turniertafel (TourneyScreen), die Steckbrieftafel und der Steckbrief in der Hand
(client/bounty/WantedBoardScreen, WantedPosterScreen) und das Kerkerbuch (JailLedgerScreen). Die Scripts dazu: war/realm/envoyview.js, war/tourney/view.js, war/bounty/view.js."""
from PIL import Image, ImageDraw

from . import boards, boards_war
from .board_ui import BAD, CARD_LIT, FILLED, HOME, INK, MUTED, STILL, WOOD, Board, flat, parchment, when
from .boards_fish import rolling, tip
from .boards_start import doll
from .common import MOD

ENVOY, TOURNEY, WANTED, JAIL = "gui.kingdomsatwar.envoy", "gui.kingdomsatwar.tourney", "gui.kingdomsatwar.wanted", "gui.kingdomsatwar.jail"
#: Reihenfolge der Farben wie LIVERY in war/realm/warriors.js: die vier Großreiche, dann die Tücher der kleineren
LIVERY = ["eisenmark", "rabenstein", "dornfels", "silberau", *(f"lesser/{color}" for color in ("black", "blue", "green", "purple", "red", "white", "yellow"))]
OFFERS, RIDERS = 6, 36
#: Farben der Steckbriefe (WantedArt)
PAPER_INK, RED, GREEN, BROWN, FADED, PALE = (58, 36, 20), (138, 28, 18), (46, 107, 46), (92, 62, 34), (122, 98, 72), (244, 230, 196)
# die grauen Knöpfe des Spiels auf dem Holz der Tafel und im Buch
WOOD.update(stein=((0, 0, 0), (111, 111, 111), (170, 170, 170), (86, 86, 86)), stein_an=((255, 255, 255), (126, 136, 191), (188, 194, 229), (92, 98, 140)), stein_zu=((0, 0, 0), (44, 44, 44), (56, 56, 56), (36, 36, 36)))


def envoy(ctx) -> Board:
    """Links der Gesandte im Bilderrahmen und das Wappen, rechts das Reich und darunter seine Angebote, je mit einem Knopf."""
    b = Board("gesandter", "§w§n", parchment(ctx))
    for i, name in enumerate(LIVERY):
        Board.made[f"figur/gesandter_{i}"] = doll(ctx, f"realm/{name}/envoy")
    b.head(picture=True, right="lage")
    b.pasted(boards_war.canvas(ctx, 84, 118), 12, 33)
    b.put(b.cell("figur", 12, 33, 84, 118, b.art(48, 96, 18, 17, 2)))
    b.picture("wappen", 38, 160, 32, 32)
    x, w = 106, 283
    for name, y, style in (("reich", 34, {}), ("herr", 45, {"color": MUTED}), ("art", 56, {}), ("stand", 67, {})):
        b.words(name, x, y, w, lines=1, **style)
    b.line(x, 80, w)
    for i in range(OFFERS):
        y = 84 + 20 * i
        b.put(b.cell(f"angebot{i}", x, y, 188, 19, b.art(16, 16, 0, 1, 1), b.label(168, x=20, y=1, layer=2, lines=1), rule=FILLED))
        b.words(f"notiz{i}", x + 20, y + 11, 168, color=MUTED, scale=.8, lines=1, layer=3)
        boards.sign(b, f"tun{i}", x + w - 92, y + 1, 92, 17, wide=180)
    b.words("nichts", x, 88, w, color=MUTED, lines=5)
    b.line(12, 206, 376)
    b.said("gui.kingdomsatwar.town.purse", 14, 217, 70, color=MUTED, lines=1)
    b.words("boerse", 86, 217, 120, lines=1)
    b.words("haft", 200, 217, 186, color=MUTED, align="right", lines=1)
    b.notice(8, 30, 326)
    return b


def tourney(ctx) -> Board:
    """Links die Schranken, die Regeln, Startgeld und Preis und der eigene Rang, rechts die Rangliste."""
    b, x, w = Board("turnier", "§w§o", parchment(ctx)), 12, 148
    b.head("textures/kaw/item/knight_lance", right="lage")
    b.words("stand", x, 33, w, lines=3)
    b.line(x, 65, w)
    b.words("regeln", x, 69, w, lines=1)
    for i in range(4):
        b.said(f"{TOURNEY}.rule.{i}", x + 2, 80 + 10 * i, w - 2, color=MUTED, scale=.85, lines=1)
    b.line(x, 121, w)
    b.said(f"{TOURNEY}.fee", x, 125, 70, lines=1)
    b.words("startgeld", x + 70, 125, w - 70, align="right", lines=1)
    b.said(f"{TOURNEY}.prize", x, 137, 70, lines=1)
    b.words("preisgeld", x + 70, 137, w - 70, align="right", lines=1)
    b.said(f"{TOURNEY}.runner_up", x, 149, w, color=MUTED, scale=.85, lines=1)
    b.words("rang", x, 162, w, lines=2)
    boards.sign(b, "tun", x, 185, w, 18, wide=200, picture=12)
    b.line(166, 33, 1, 170)
    x, w = 172, 217
    b.words("liste", x, 34, 120, lines=1)
    b.said(f"{TOURNEY}.fame", x + w - 78, 34, 70, color=MUTED, align="right", lines=1)
    names, fame, tips = [], [], []
    high, room = 13, w - 9
    own = b.drawn("eigener", room, high, lambda: card(room, high))
    for i in range(RIDERS):
        names.append({f"ritter{i}": {"type": "panel", "size": [room, high], "collection_index": b.slot(f"ritter{i}"), "bindings": when(FILLED), "controls": [
            b.still(own, room, high, layer=0, name="eigen", rule="(('%.6s' * #form_button_text) = '§c§3')"), {"platz": {"type": "label", "text": f"{i + 1}.", "localize": False, "size": [15, 10], "offset": [0, 3], "layer": 2, "text_alignment": "right",
                "color": [.78, .56, .16] if not i else [.48, .39, .28], "anchor_from": "top_left", "anchor_to": "top_left"}}, b.art(11, 11, 18, 1, 2), b.label(120, x=32, y=3, layer=2, lines=1)]}})
        fame.append({f"ruhm{i}": {"type": "panel", "size": [60, high], "collection_index": b.slot(f"ruhm{i}"), "bindings": when(FILLED), "controls": [b.label(60, y=3, color=MUTED, align="right", layer=3, lines=1)]}})
        tips.append({f"tipp{i}": {"type": "panel", "size": [room, high], "collection_index": b.slot(f"ritter{i}_tipp", True), "bindings": when(FILLED), "controls": [
            b.look(b.fixed("glanz", b.drawn("zeile_hin", room, high, lambda: Image.new("RGBA", (room, high), (255, 246, 220, 60))), room, high, 0, 0, 0), tip(b, x, 100, room, high, 150))]}})
    rolling(b, "rangliste", x - 2, 46, w + 3, 158, [(0, room, names), (room - 61, 60, fame), (0, room, tips)])
    b.line(12, 206, 376)
    b.said("gui.kingdomsatwar.town.purse", 14, 217, 70, color=MUTED, lines=1)
    b.words("boerse", 86, 217, 120, lines=1)
    b.said(f"{TOURNEY}.daily", 230, 217, 156, color=MUTED, align="right", lines=1)
    b.notice(8, 30, 326)
    return b


def card(w: int, h: int) -> Image.Image:
    image = Image.new("RGBA", (w, h), (255, 232, 170, 130))
    ImageDraw.Draw(image).rectangle((0, 0, w - 1, h - 1), outline=(*CARD_LIT, 255))
    return image


# ------------------------------------------------------------------------------------------------ Steckbriefe
def wanted(ctx, *box) -> Image.Image:
    x, y, w, h = box
    return Image.open(ctx.source(f"assets/{MOD}/textures/gui/wanted_board.png")).convert("RGBA").crop((x, y, x + w, y + h))


def crooks(ctx) -> None:
    """Die Gesichter der Räuber wie WantedArt.portrait: Kopf und zweite Hautschicht mit einem Hauch Pergament darüber."""
    for kind, size in (("bandit", 24), ("bandit_archer", 24), ("bandit_captain", 24), ("bandit_captain", 64)):
        for i in range(3):
            skin = Image.open(ctx.source(f"assets/{MOD}/textures/entity/bandit/{kind}_{i + 1}.png")).convert("RGBA")
            face = skin.crop((8, 8, 16, 16))
            face.alpha_composite(skin.crop((40, 8, 48, 16)))
            face = face.resize((size, size), Image.NEAREST)
            face.alpha_composite(Image.new("RGBA", face.size, (176, 136, 80, 0x2E)))
            Board.made[f"gesicht/{kind}_{i}{'_gross' if size > 24 else ''}"] = face


def framed(size: int) -> Image.Image:
    """Der Rahmen um ein Bild: Tinte, darin ein heller Strich."""
    image = Image.new("RGBA", (size + 4, size + 4), (*PAPER_INK, 255))
    image.paste((226, 207, 160, 255), (1, 1, size + 3, size + 3))
    return image


def stamp(b: Board, name: str, x, y, w, h, scale=1.0) -> None:
    """Ein Stempel über dem Bild: rote (§0) oder grüne (§2) Schrift im Rahmen."""
    looks = []
    for look, digit, color in (("stempel_rot", 0, RED), ("stempel_gruen", 2, GREEN)):
        rule = f"(('%.6s' * #form_button_text) = '§c§{digit}')"
        looks.append(b.still(b.drawn(look, w, h, lambda color=color: ring(w, h, color)), "100%", "100%", layer=1, name=look, rule=rule))
        (_, spec), = b.label("100%", color=color, scale=scale, align="center", layer=2, middle=True, lines=1).items()
        looks.append({f"{look}_wort@kaw_gitter.knopftext": {**spec, "bindings": when(rule)}})
    b.put(b.cell(name, x, y, w, h, *looks, rule=FILLED, layer=8))


def ring(w: int, h: int, color: tuple) -> Image.Image:
    image = Image.new("RGBA", (w, h), (236, 216, 170, 215))
    pen = ImageDraw.Draw(image)
    pen.rectangle((0, 0, w - 1, h - 1), outline=(*color, 255))
    pen.rectangle((2, 2, w - 3, h - 3), outline=(*color, 255))
    return image


def wanted_board(ctx) -> Board:
    """Drei Steckbriefe auf der Holztafel, darunter je ein Knopf „Nehmen“ – oder ein Stempel und warum nicht."""
    ground = wanted(ctx, 0, 0, 344, 200)
    b = Board("steckbriefe", "§w§p", ground, size=ground.size)
    b.ink = PAPER_INK
    b.shut = [-5, 6]
    paper = wanted(ctx, 352, 0, 102, 142)
    paper.alpha_composite(framed(40), (28, 22))
    Board.made["steckbrief_blatt"] = paper
    b.put({"tafeltitel": {"type": "label", "layer": 3, "text": "#title_text", "localize": False, "color": [.23, .14, .08], "size": [116, 10], "text_alignment": "center", "anchor_from": "top_left", "anchor_to": "top_left", "offset": [114, 5],
                          "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}})
    for i, x in enumerate((13, 122, 231)):
        fixed = lambda key, y, **style: next(iter(b.label(90, x=5, y=y, key=key, align="center", layer=3, lines=1, **style).values()))
        b.put(b.cell(f"brief{i}", x, 24, 102, 142, b.still(f"{HOME}/steckbrief_blatt", 102, 142, layer=1, name="blatt"), {"gesucht": fixed(f"{WANTED}.title", 8, color=RED, scale=1.25)}, b.art(40, 40, 30, 24, 3),
                     b.label(94, x=3, y=69, align="center", scale=.85, layer=3, lines=1), {"kopfgeld": fixed(f"{WANTED}.reward", 80, color=FADED, scale=.8)}, {"tot": fixed(f"{WANTED}.alive", 126, color=FADED, scale=.8)}, rule=FILLED))
        b.words(f"geld{i}", x + 5, 24 + 90, 90, align="center", lines=1, layer=4)
        b.words(f"weg{i}", x + 6, 24 + 104, 88, color=BROWN, align="center", scale=.8, lines=2, layer=4)
        stamp(b, f"stempel{i}", x + 13, 24 + 42, 76, 17)
        b.knob(f"nehmen{i}", x + 15, 170, 70, 20, key="gui.kingdomsatwar.wanted_board.take", wood="stein")
        b.words(f"hinweis{i}", x - 1, 173, 102, color=PALE, align="center", scale=.8, lines=2, shadow=True, layer=4)
    b.words("keiner", 40, 92, 264, color=PALE, align="center", shadow=True, lines=3)
    return b


def poster(ctx) -> Board:
    """Der Steckbrief in der Hand, groß."""
    ground = wanted(ctx, 0, 208, 178, 234)
    ground.alpha_composite(framed(64), (54, 36))
    b = Board("steckbrief", "§w§q", ground, size=ground.size)
    b.ink = PAPER_INK
    b.shut = [-4, 5]
    b.backed()
    b.said(f"{WANTED}.title", 4, 11, 168, color=RED, align="center", scale=2.2, lines=1)
    b.picture("bild", 56, 38, 64, 64)
    b.words("name", 8, 107, 160, high=12, align="center", scale=1.15, lines=1)
    b.said(f"{WANTED}.alive", 8, 121, 160, color=FADED, align="center", scale=.8, lines=1)
    b.said(f"{WANTED}.reward", 8, 134, 160, color=BROWN, align="center", scale=.85, lines=1)
    b.words("geld", 8, 144, 160, align="center", lines=1)
    b.words("beute", 8, 158, 160, high=20, color=BROWN, align="center", scale=.8, lines=2)
    b.words("lager", 8, 180, 160, high=18, color=BROWN, align="center", scale=.8, lines=2)
    b.words("ort", 8, 197, 160, color=FADED, align="center", scale=.8, lines=1)
    b.words("stand", 8, 209, 160, high=18, color=RED, align="center", scale=.8, lines=2)
    stamp(b, "stempel", 33, 60, 110, 22, scale=1.6)
    b.words("leer", 14, 110, 148, high=40, align="center", lines=4)
    return b


def jail(ctx) -> Board:
    """Das Kerkerbuch: links die ersten drei Gefangenen, rechts die nächsten – oder die Kerkerordnung."""
    ground = Image.open(ctx.source(f"assets/{MOD}/textures/gui/jail_ledger.png")).convert("RGBA").crop((0, 0, 320, 200))
    whole = Image.new("RGBA", (336, 200))
    whole.alpha_composite(ground)
    b = Board("kerker", "§w§r", whole, size=whole.size)
    b.ink = PAPER_INK
    Board.made["kerker_rahmen"] = framed(24)
    left, right, w = 18, 166, 136
    b.words("titel", left, 12, w, align="center", lines=1)
    b.said(f"{JAIL}.subtitle", left, 22, w, color=FADED, align="center", scale=.8, lines=1)
    for i in range(6):
        x, y = (left, right)[i // 3], 34 + 52 * (i % 3)
        b.put(b.cell(f"mann{i}", x, y - 1, w, 28, b.still(f"{HOME}/kerker_rahmen", 28, 28, 1, 0, 1, "rahmen"), b.art(24, 24, 3, 2, 2), b.label(w - 32, x=32, y=4, scale=.85, layer=2, lines=1), rule=FILLED))
        b.words(f"tage{i}", x + 32, y + 14, 60, color=FADED, scale=.8, lines=1)
        for name, dx, key, more in (("frei", 2, "ransom", 5), ("gericht", 70, "hand_over", 0)):
            b.words(f"{name}{i}_geld", x + dx - more, y + 27, 64 + 2 * more, align="center", scale=.8, lines=1)
            b.knob(f"{name}{i}", x + dx, y + 36, 64, 14, key=f"{JAIL}.{key}", wood="stein", wide=150)
        stamp(b, f"stempel{i}", x + w - 50, y + 13, 50, 12, scale=.8)
    b.words("ordnung", right, 12, w, align="center", lines=1)
    b.scroll("regeln", right, 32, w + 6, 150, [{"text": {"type": "panel", "size": [w - 8, "100%cm"], "collection_index": b.slot("regeln"), "bindings": when(FILLED), "controls": [b.label(w - 14, x=3, color=BROWN, scale=.8)]}}])
    b.words("leer", left, 66, w, color=BROWN, align="center", lines=2)
    b.words("leer_text", left + 6, 90, w - 12, high=60, color=BROWN, scale=.8, lines=9)
    return b


def verdict(ctx) -> Board:
    """Das Urteil über einen besiegten Herrscher (VerdictScreen): links kniet er im Bilderrahmen, darunter sein Wappen; rechts drei Karten, ein Klick ist das Urteil."""
    b, x, w = Board("urteil", "§e§1", parchment(ctx)), 106, 283
    b.head("textures/kaw/item/shackles", right=None)
    b.pasted(boards_war.canvas(ctx, 84, 118), 12, 33)
    b.put(b.cell("figur", 12, 33, 84, 118, b.art(74, 108, 5, 5, 2)))
    b.picture("wappen", 38, 160, 32, 32)
    b.words("wer", x, 34, w, lines=1)
    b.words("reich", x, 45, w, color=MUTED, lines=1)
    b.line(x, 57, w)
    for i, (name, picture) in enumerate((("pardon", "textures/items/book_writable"), ("depose", "textures/items/gold_helmet"), ("capture", "textures/kaw/item/shackles"))):
        y = 62 + 50 * i
        b.card(x, y, w, 46)
        b.put(b.fixed(f"zeichen_{name}", picture, 16, 16, x + 6, y + 6, 3))
        b.words(f"name_{name}", x + 28, y + 5, w - 34, lines=1)
        b.words(f"text_{name}", x + 28, y + 16, w - 34, color=MUTED, lines=3, high=30)
        b.zone(f"tun_{name}", x, y, w, 46, wide=0)
    return b


def every(ctx) -> list:
    crooks(ctx)
    return [envoy(ctx), tourney(ctx), wanted_board(ctx), poster(ctx), jail(ctx), verdict(ctx)]


__all__ = ["every", "BAD", "INK", "STILL", "flat"]
