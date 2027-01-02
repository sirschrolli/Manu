"""Das Zubehör (client/accessory/AccessoryScreen, Maße aus accessory/AccessoryMenu): der Held in seinem Rahmen, links Amulette und Ringe, rechts Rücken, Armreife und Gürtel, darunter die Kleidung,
unten das Gepäck, daneben die Karte mit den Wirkungen. Das Script dazu: hero/worn_board.js. (Mit dem Finger bleibt die ältere Seite aus worn_ui.py: Dort wählt der erste Tipp nur aus.)"""
from PIL import Image, ImageDraw

from .board_ui import FILLED, Board, when
from .boards_hero import GOLD, MUTED, TEXT, light, nine, slope, sprite
from .boards_misc import title
from .boards_start import myself

WIDE, HIGH = 338, 226
#: Platz -> (x, y) wie in AccessoryMenu.POSITIONS: Rücken, zwei Amulette, zwei Ringe, zwei Armreife, Gürtel, Kapuze, Wappenrock, Umhang
PLACES = [(153, 23), (9, 23), (9, 43), (9, 63), (9, 83), (153, 43), (153, 63), (153, 83), (59, 106), (80, 106), (101, 106)]
BAG = [(9 + 18 * (i % 9), 143 + 18 * (i // 9) + (4 if i > 26 else 0)) for i in range(36)]
PANEL = (180, 20, 150, 198)


def slot(pen, x: int, y: int, gold: bool) -> None:
    """Ein Platz, dunkel eingelassen; die für Zubehör haben einen goldenen Saum."""
    x, y = x - 1, y - 1
    if gold:
        pen.rectangle((x - 1, y - 1, x + 18, y + 18), fill=(84, 62, 34))
    pen.rectangle((x, y, x + 17, y + 17), fill=(110, 85, 48) if gold else (59, 52, 80))
    pen.rectangle((x, y, x + 16, y + 16), fill=(11, 9, 16))
    pen.rectangle((x + 1, y + 1, x + 16, y + 16), fill=(34, 26, 46) if gold else (26, 22, 35))


def worn(ctx) -> Board:
    ground, glow = nine(sprite(ctx, "panel"), (WIDE, HIGH), 10), sprite(ctx, "glow")
    slope(ground, (10, 10, WIDE - 20, 50), GOLD, .08, 0)
    ground.paste(nine(sprite(ctx, "inset"), (118, 82), 3), (30, 20))
    light(ground, glow, 89, 58, 104, 104, (255, 217, 160), .24, (31, 21, 116, 80))
    light(ground, glow, 89, 92, 70, 12, GOLD, .6, (31, 21, 116, 80))
    ground.paste(nine(sprite(ctx, "card"), PANEL[2:], 3), PANEL[:2])
    pen = ImageDraw.Draw(ground)
    for x, y in PLACES:
        slot(pen, x, y, True)
    for x, y in BAG:
        slot(pen, x, y, False)
    x, y, w, h = PANEL
    pen.rectangle((x + 9, y + 19, x + w - 10, y + 19), fill=(108, 84, 50))
    pen.rectangle((x + 9, y + h - 32, x + w - 10, y + h - 32), fill=(108, 84, 50))
    b = Board("zubehoer", "§w§v", ground, dark=True, size=(WIDE, HIGH))
    title(b, 24, 7, 130, GOLD)
    b.loose.append(myself(89, 97, 72))
    lit = b.drawn("platz_hin", 18, 18, lambda: rim())
    for i, (px, py) in enumerate(PLACES):
        tip = b.hint(px - 1, py - 1, 18, 18, 170)
        b.put(b.cell(f"platz{i}", px - 1, py - 1, 18, 18, b.key(b.fixed("hin", lit, 18, 18, 0, 0, 1), tip), b.look(tip), b.art(16, 16, 1, 1, 5), rule=FILLED, layer=4))
    b.words("gepaeck", 9, 131, 120, color=MUTED, lines=1)
    for i, (px, py) in enumerate(BAG):
        tip = b.hint(px - 1, py - 1, 18, 18, 170)
        b.put(b.cell(f"teil{i}", px - 1, py - 1, 18, 18, b.key(b.fixed("hin", lit, 18, 18, 0, 0, 1), tip), b.look(tip), b.art(16, 16, 1, 1, 5), rule=FILLED, layer=4))
        b.words(f"teil{i}_zahl", px, py + 8, 17, color=(255, 255, 255), align="right", scale=.8, shadow=True, layer=6, lines=1)
    b.said("gui.kingdomsatwar.accessories.effects", x + 9, y + 8, w - 30, color=GOLD, lines=1)
    b.scroll("wirkungen", x + 7, y + 24, w - 10, h - 60, [{"text": {"type": "panel", "size": [w - 20, "100%cm"], "collection_index": b.slot("wirkungen"), "bindings": when(FILLED), "controls": [b.label(w - 22, x=2, color=TEXT)]}}])
    b.words("hinweis", x + 9, y + h - 28, w - 18, color=MUTED, lines=2)
    b.knob("rucksack", x + 8, y + h - 27, w - 16, 18, key="kaw.hero.backpack.open")
    b.way(WIDE - 46, 6)
    return b


def rim() -> Image.Image:
    image = Image.new("RGBA", (18, 18), (242, 193, 78, 255))
    image.paste((92, 74, 60, 120), (1, 1, 17, 17))
    return image


__all__ = ["worn"]
