"""Die Auftragstafel des Gildenherolds (client/quest/QuestScreen.java): links die Angebote des Tages, rechts die eigenen Aufträge mit Balken; im zweiten Reiter die Questreihen, rechts die
gewählte mit Geschichte, Kapiteln, Ziel und Lohn. Dieselben Seiten sind das Auftragsbuch aus dem Hauptmenü (dort ohne Angebote und ohne Annehmen). Das Script dazu: story/boardview.js."""
from PIL import Image, ImageDraw

from .board_ui import CHOSEN, CREAM, FILLED, HOME, INK, MUTED, RIBBON, SPACE, UNCHOSEN, WARN, Board, flat, parchment, when

QUESTS, CHAINS = "gui.kingdomsatwar.quests", "gui.kingdomsatwar.chains"
#: Spalten (linke Kanten, Breite), die oberste Karte, ihre Höhe, Abstand
LEFT, RIGHT, COLUMN, TOP, HIGH, GAP = 11, 206, 183, 49, 58, 4
SLOTS, CHAPTERS = 3, 5
CARD_BORDER = (194, 164, 114)


def ribbon(b: Board, name: str, x: int, w: int, key: str) -> None:
    """Ein Reiter im blauen Tuch: der gewählte hell wie das Pergament, die anderen blau."""
    h, look = 14, {"band": ((11, 18, 48), (30, 47, 102)), "band_an": ((224, 176, 74), (44, 67, 136)), "band_offen": ((200, 160, 80), (241, 228, 194))}
    pic = lambda one: b.drawn(one, w, h, lambda: flat(w, h, *look[one]))
    word = lambda own, color, rule, **more: {own: {**next(iter(b.label("100%", y=0, key=key, color=color, align="center", middle=True, layer=6, lines=1, **more).values())), "bindings": when(rule)}}
    b.put(b.cell(name, x, 10, w, h, b.key(b.fixed("hell", pic("band_an"), "100%", "100%", 0, 0, 1), default=b.fixed("", pic("band"), "100%", "100%", 0, 0, 1)[""]),
                 b.still(pic("band_offen"), "100%", "100%", layer=1, name="offen", rule=CHOSEN), word("wort", RIBBON, UNCHOSEN, shadow=True), word("wahl", INK, CHOSEN), rule=FILLED, night=True, layer=8))


def card(chosen=False) -> Image.Image:
    """Eine Karte mit dem kleinen Rahmen fürs Bild; die gewählte ist golden umrandet."""
    image = Image.new("RGBA", (COLUMN, HIGH), (255, 240, 200, 90) if chosen else (255, 246, 220, 60))
    pen = ImageDraw.Draw(image)
    pen.rectangle((0, 0, COLUMN - 1, HIGH - 1), outline=(200, 144, 42, 255) if chosen else (*CARD_BORDER, 255))
    if chosen:
        pen.rectangle((1, 1, COLUMN - 2, HIGH - 2), outline=(224, 176, 74, 150))
    pen.rectangle((3, 3, 20, 20), fill=(118, 90, 52, 60), outline=(164, 134, 84, 160))
    return image


def frame(ctx, name: str, mark: str) -> Board:
    b = Board(name, mark, parchment(ctx))
    Board.made.update({"auftrag": card(), "auftrag_gewaehlt": card(True)})
    b.head(picture=True, right=None)
    b.words("erfuellt", 130, 12, 84, color=RIBBON, align="right", shadow=True, night=True, lines=1)
    ribbon(b, "reiter_auftraege", 219, 58, f"{QUESTS}.tab.quests")
    ribbon(b, "reiter_reihen", 280, 74, f"{QUESTS}.tab.chains")
    b.line(200, 34, 1, 202)
    b.words("links", LEFT, 34, 110, lines=1)
    b.line(LEFT, 45, COLUMN)
    b.words("rechts", RIGHT, 34, COLUMN, lines=1)
    b.line(RIGHT, 45, COLUMN)
    b.notice(222)
    return b


def body(b: Board, n: str, x: int, y: int, scale=1.0) -> None:
    """Was auf jeder Karte steht: Bild, Titel, Schwierigkeit als drei Sterne."""
    b.put(b.cell(n, x, y, COLUMN, HIGH, b.still(f"{HOME}/auftrag", COLUMN, HIGH, layer=1, name="karte", rule=UNCHOSEN), b.still(f"{HOME}/auftrag_gewaehlt", COLUMN, HIGH, layer=1, name="gewaehlt", rule=CHOSEN), b.art(16, 16, 4, 4, 2),
                 b.label(COLUMN - 54, x=25, y=5, scale=scale, layer=2, lines=1), rule=FILLED))
    b.words(f"{n}_sterne", x + COLUMN - 30, y + 3, 27, align="right", lines=1)


def gauge(b: Board, name: str, x: int, y: int, w: int) -> None:
    """Ein Balken, dessen Rinne nur da ist, wenn er etwas zeigt."""
    rim = b.drawn("rinne", w, 7, lambda: flat(w, 7, (140, 118, 80), (201, 180, 138)))
    b.put(b.cell(name, x, y, w, 7, b.still(rim, w, 7, layer=1, name="rinne"), {"feld": {"type": "panel", "size": [w - 2, 5], "layer": 2, "controls": [{f"balken@{SPACE}.balken": {}}]}}, rule=FILLED))


def gift(b: Board, name: str, x: int, y: int) -> None:
    """Das Schmuckstück, das manchmal dazukommt, in einem kleinen goldenen Rahmen."""
    def small() -> Image.Image:
        image = Image.new("RGBA", (14, 14), (255, 233, 168, 70))
        ImageDraw.Draw(image).rectangle((0, 0, 13, 13), outline=(200, 144, 42, 160))
        return image
    b.put(b.cell(name, x, y, 14, 14, b.still(b.drawn("dazu", 14, 14, small), 14, 14, layer=1, name="rahmen"), b.art(12, 12, 1, 1, 2), b.label("100%", y=2, color=(176, 122, 16), align="center", layer=2, lines=1), rule=FILLED))


def drop(b: Board, i, x: int, y: int) -> None:
    """Aufgeben: erst das Kreuz, nach dem ersten Klick ein Ausrufezeichen (noch einmal klicken)."""
    b.knob(f"aufgeben{i}", x, y, 16, 15, icon=(f"{HOME}/zeichen_weg", 8), wide=130)
    b.knob(f"wirklich{i}", x, y, 16, 15, icon=(f"{HOME}/zeichen_achtung", 9), wide=130)


def quests(ctx) -> Board:
    b = frame(ctx, "auftraege", "§w§d")
    Board.made["zeichen_achtung"] = Image.new("RGBA", (9, 9))
    pen = ImageDraw.Draw(Board.made["zeichen_achtung"])
    pen.rectangle((3, 0, 5, 5), fill=(255, 226, 140, 255))
    pen.rectangle((3, 7, 5, 8), fill=(255, 226, 140, 255))
    b.words("neue", LEFT + 64, 34, COLUMN - 64, color=MUTED, align="right", lines=1)
    b.words("keine_angebote", LEFT + 4, TOP + 6, COLUMN - 8, color=MUTED, lines=8)
    b.knob("weg_dorf", LEFT + 4, TOP + 92, COLUMN - 8, 16, key="kaw.quest.way", icon=("textures/kaw/item/map_village", 12))
    b.words("keine", RIGHT + 4, TOP + 6, COLUMN - 8, color=MUTED, lines=6)
    for i in range(SLOTS):
        y = TOP + i * (HIGH + GAP)
        low = y + HIGH - 18
        n = f"angebot{i}"
        body(b, n, LEFT, y)
        b.words(f"{n}_ziel", LEFT + 25, y + 16, COLUMN - 29, color=MUTED, lines=2)
        b.words(f"{n}_lohn", LEFT + 5, low + 3, 96, lines=1)
        gift(b, f"{n}_dazu", LEFT + 100, low)
        b.zone(f"{n}_tipp", LEFT, y, COLUMN, HIGH - 20, look=None, press=False)
        b.zone(f"{n}_lohn_tipp", LEFT, low - 1, 116, 17, look=None, press=False)
        b.knob(f"annehmen{i}", LEFT + COLUMN - 65, low, 62, 15, key=f"{QUESTS}.accept", wide=140)
        n = f"meiner{i}"
        body(b, n, RIGHT, y)
        b.words(f"{n}_ziel", RIGHT + 25, y + 16, COLUMN - 29, color=MUTED, lines=2)
        b.words(f"{n}_zahl", RIGHT + 5, low + 3, 44, lines=1)
        gauge(b, f"{n}_balken", RIGHT + 50, low + 4, 48)
        b.zone(f"{n}_tipp", RIGHT, y, COLUMN, HIGH - 20, look=None, press=False)
        b.knob(f"abgeben{i}", RIGHT + COLUMN - 80, low, 58, 15, key=f"{QUESTS}.turn_in", wide=140)
        drop(b, i, RIGHT + COLUMN - 19, low)
    return b


def chains(ctx) -> Board:
    b = frame(ctx, "reihen", "§w§e")
    for i in range(SLOTS):
        y, n = TOP + i * (HIGH + GAP), f"reihe{i}"
        body(b, n, LEFT, y, .8)
        b.words(f"{n}_stand", LEFT + 25, y + 16, COLUMN - 29, color=MUTED, lines=1)
        b.words(f"{n}_punkte", LEFT + 25, y + 26, 80, lines=1)
        b.words(f"{n}_lohn", LEFT + 5, y + HIGH - 14, 110, lines=1)
        gift(b, f"{n}_dazu", LEFT + 114, y + HIGH - 17)
        b.zone(f"{n}_tipp", LEFT, y, COLUMN, HIGH, look="glanz")
    x, w = RIGHT, COLUMN
    b.words("geschichte", x + 1, 48, w - 2, color=MUTED, scale=.9, lines=4)            # (etwas kleiner: Die der Karawane bräuchte sonst fünf Zeilen)
    for i in range(CHAPTERS):
        b.words(f"kapitel{i}", x + 1, 93 + i * 11, w - 2, lines=1)
    box = b.drawn("jetzt", w, 66, lambda: flat_box(w, 66))
    b.put(b.cell("jetzt", x, 150, w, 66, b.still(box, w, 66, layer=1, name="kasten"), b.label(w - 8, x=4, y=4, layer=2, lines=3), rule=FILLED))
    b.words("jetzt_zahl", x + 4, 186, 44, lines=1)
    gauge(b, "jetzt_balken", x + 50, 187, w - 56)
    b.words("jetzt_wo", x + 4, 200, w - 28, color=WARN, lines=1)
    b.knob("weisen", x + w - 21, 197, 18, 16, icon=("textures/kaw/item/dragon_compass_icon", 12), wide=140)
    b.words("lohn", x + 1, 224, 90, lines=1)
    gift(b, "lohn_dazu", x + 90, 221)
    b.zone("lohn_tipp", x, 220, 104, 16, look=None, press=False)
    b.words("fertig", x + 100, 224, w - 102, color=(46, 107, 46), align="right", lines=1)
    b.knob("beginnen", x + w - 62, 220, 62, 15, key=f"{CHAINS}.start", wide=150)
    b.knob("abgeben", x + w - 77, 220, 58, 15, key=f"{CHAINS}.turn_in", wide=150)
    drop(b, "", x + w - 16, 220)
    return b


def flat_box(w: int, h: int) -> Image.Image:
    image = Image.new("RGBA", (w, h), (255, 240, 200, 70))
    ImageDraw.Draw(image).rectangle((0, 0, w - 1, h - 1), outline=(200, 160, 80, 160))
    return image


__all__ = ["quests", "chains", "SLOTS", "CREAM"]
