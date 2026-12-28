"""Das Fenster des Helden (client/hero/CharacterScreen.java): links er selbst mit seinen Werten und dem nächsten Ziel, rechts Abzeichen, Stufe und Erfahrung, darunter die acht Wege des
Talentbaums oder seine acht Fähigkeiten. Die Lesezeichen am rechten Rand sind die beiden Reiter aus Java; darunter stehen die Fenster, die dort auf eigenen Tasten liegen (Zubehör, Rucksack …) –
auf der Konsole gibt es diese Tasten nicht. Gemalt aus denselben Bildern wie in Java (sprites/hero/*.png), das Script dazu: hero/board.js."""
import math

from PIL import Image, ImageChops, ImageDraw

from . import spell_ui
from .board_ui import CHOSEN, CORNER, CREAM, FILLED, HOME, PLAIN, UNCHOSEN, Board, share, when
from .common import MOD
from .hero_ui import mix, press

CHARACTER = "gui.kingdomsatwar.character"
#: Farben aus HeroGui.java
TEXT, MUTED, GOLD, DARK_GOLD, GOOD, PALE = (237, 227, 200), (143, 134, 163), (242, 193, 78), (181, 131, 44), (143, 224, 122), (255, 231, 160)
#: So breit ist das Fenster ohne die Lesezeichen; die linke Spalte (Anfang, Breite) und die rechte
WIDE, HIGH, LEFT, LEFT_W, RIGHT, RIGHT_W = 372, 246, 12, 104, 134, 226
#: Höhe des Bilds mit dem Helden; hier fangen die Karten an
STAGE, CARDS = 92, 80
#: Die acht Wege (hero/HeroSkill.Arm) mit ihrer Farbe
ARMS = [("combat", 0xE0584A), ("spellblade", 0x9F8CFF), ("mystic", 0x7FA6FF), ("alchemy", 0xB46ADF), ("craft", 0xD89A5C), ("settler", 0xE6B070), ("nature", 0x8FD06A), ("hunt", 0xA8B868)]
#: Lesezeichen: wie viele, das oberste, Abstand, Größe
MARKS, MARK_Y, MARK_STEP, MARK = 8, 20, 27, 26
ABILITIES = 8


def rgb(value: int) -> tuple:
    return value >> 16 & 255, value >> 8 & 255, value & 255


def sprite(ctx, name: str) -> Image.Image:
    return Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/hero/{name}.png")).convert("RGBA")


def nine(image: Image.Image, size: tuple, border: int) -> Image.Image:
    """In neun Teilen vergrößert: Die Ecken bleiben, Rand und Mitte wiederholen sich (wie „nine_slice“ in Java)."""
    spots = lambda old, new: [i if i < border else old - (new - i) if i >= new - border else border + (i - border) % (old - 2 * border) for i in range(new)]
    xs, ys, source, out = spots(image.width, size[0]), spots(image.height, size[1]), image.load(), Image.new("RGBA", size)
    target = out.load()
    for y, from_y in enumerate(ys):
        for x, from_x in enumerate(xs):
            target[x, y] = source[from_x, from_y]
    return out


def light(ground: Image.Image, glow: Image.Image, cx: float, cy: float, w: float, h: float, color: tuple, strength: float, clip=None) -> None:
    """Licht, das nur aufhellt (HeroGui.light): ein Leuchtbild in einer Farbe, mittig bei (cx, cy)."""
    w, h = round(w), round(h)
    shape = glow.resize((w, h), Image.BILINEAR)
    part = Image.merge("RGB", [shape.getchannel(i).point(lambda v, c=c: round(v * c / 255 * strength)) for i, c in enumerate(color)])
    part = ImageChops.multiply(part, Image.merge("RGB", [shape.getchannel("A")] * 3))
    layer = Image.new("RGB", ground.size)
    layer.paste(part, (round(cx - w / 2), round(cy - h / 2)))
    if clip:
        x, y, cw, ch = clip
        mask = Image.new("L", ground.size)
        mask.paste(255, (x, y, x + cw, y + ch))
        layer = Image.composite(layer, Image.new("RGB", ground.size), mask)
    lit = ImageChops.add(ground.convert("RGB"), layer)
    lit.putalpha(ground.getchannel("A"))
    ground.paste(lit)


def slope(ground: Image.Image, box: tuple, color: tuple, top: float, low: float, across=False) -> None:
    """Ein Verlauf (links, oben, breit, hoch) von `top` nach `low` Deckkraft."""
    x, y, w, h = box
    long = w if across else h
    line = Image.new("L", (long, 1) if across else (1, long))
    for i in range(long):
        line.putpixel((i, 0) if across else (0, i), round(255 * (top + (low - top) * i / max(1, long - 1))))
    ground.paste(Image.new("RGBA", (w, h), (*color, 255)), (x, y), line.resize((w, h)))


def rule(ground: Image.Image, x: int, y: int, w: int) -> None:
    """Eine goldene Linie, die nach außen verläuft."""
    slope(ground, (x, y, w // 2, 1), DARK_GOLD, 0, 1, True)
    slope(ground, (x + w // 2, y, w - w // 2, 1), DARK_GOLD, 1, 0, True)


def frame(ctx, name: str, mark: str) -> Board:
    """Was beide Reiter gemeinsam haben."""
    glow, rays, inset = sprite(ctx, "glow"), sprite(ctx, "rays"), sprite(ctx, "inset")
    ground = Image.new("RGBA", (400, HIGH))
    ground.paste(nine(sprite(ctx, "panel"), (WIDE, HIGH), 10), (0, 0))
    slope(ground, (10, 10, WIDE - 20, 60), GOLD, .10, 0)
    slope(ground, (10, HIGH - 80, WIDE - 20, 70), (0, 0, 0), 0, .22)
    # der Held in seinem Rahmen: hinter ihm goldenes Licht, zu seinen Füßen ein Lichtkreis
    ground.paste(nine(inset, (LEFT_W, STAGE), 3), (LEFT, 12))
    middle, inside = LEFT + LEFT_W / 2, (LEFT + 1, 13, LEFT_W - 2, STAGE - 2)
    light(ground, glow, middle, 12 + STAGE * .42, 130, 130, GOLD, .5, inside)
    light(ground, glow, middle, 12 + STAGE - 8, 74, 14, GOLD, .9, inside)
    light(ground, glow, middle, 12 + STAGE - 8, 40, 6, (255, 244, 208), .6, inside)
    # die Trennlinie mit Ziernagel
    pen, x = ImageDraw.Draw(ground), RIGHT - 9
    slope(ground, (x, 16, 1, HIGH - 32), DARK_GOLD, .1, 1)
    pen.rectangle((x, HIGH // 2 - 40, x, HIGH // 2 + 40), fill=(226, 178, 74))
    pen.rectangle((x - 1, HIGH // 2 - 1, x + 1, HIGH // 2 + 1), fill=PALE)
    # Strahlen und Abzeichen
    for size, turn, color, strength in ((92, 14, GOLD, .42), (74, -9, (255, 255, 255), .16)):
        light(ground, rays.rotate(turn, Image.BILINEAR), RIGHT + 25, 37, size, size, color, strength)
    light(ground, glow, RIGHT + 25, 37, 70, 70, GOLD, .5)
    emblem = sprite(ctx, "emblem/knight")
    ground.alpha_composite(emblem, (RIGHT + 1, 13))
    b = Board(name, mark, ground, dark=True)
    b.shut = [WIDE - 400, 0]
    left(ctx, b)
    # rechts oben
    b.words("stufe_zahl", RIGHT + 10, 33, 30, color=GOLD, align="center", shadow=True, lines=1)
    x, w = RIGHT + 56, RIGHT_W - 56
    b.words("titel", x, 14, w, color=PALE, scale=1.25, shadow=True, high=14, lines=1)
    b.words("name", x, 29, w - 40, color=(245, 212, 128), shadow=True, lines=1)
    b.words("von", x + w - 60, 31, 58, color=MUTED, scale=.75, align="right", lines=1)
    b.pasted(nine(inset, (w, 9), 3), x, 41)
    b.put(b.cell("erfahrung", x + 1, 42, w - 2, 7, {"balken@kaw_brett.balken": {}}))
    b.words("noch", x, 53, 70, color=(238, 208, 120), scale=.75, lines=1)
    b.words("zahlen", x + 60, 53, w - 60, color=MUTED, scale=.75, align="right", lines=1)
    b.zone("stufe_tipp", RIGHT, 12, RIGHT_W, 28, look=None, press=False, layer=3)
    b.zone("erfahrung_tipp", x, 40, w, 20, look=None, press=False, layer=3)
    # die Lesezeichen: Bild vom Script, das offene ist hell und schließt ans Fenster an
    card, lit = sprite(ctx, "card"), sprite(ctx, "card_hover")
    dull = nine(card, (MARK, MARK), 3)
    dull.alpha_composite(Image.new("RGBA", dull.size, (16, 12, 24, 85)))
    open_one = nine(lit, (MARK + 2, MARK), 3)
    pen = ImageDraw.Draw(open_one)
    pen.rectangle((1, 2, 3, MARK - 3), fill=(26, 22, 38, 255))
    pen.rectangle((MARK, 3, MARK, MARK - 4), fill=(226, 178, 74, 255))
    hot = nine(lit, (MARK, MARK), 3)
    for closed in (dull, hot):                                                     # die geschlossenen stecken hinter dem Fenster
        closed.paste((0, 0, 0, 0), (0, 0, 6, MARK))
    Board.made.update({"lesezeichen": dull, "lesezeichen_an": hot, "lesezeichen_offen": open_one})
    for i in range(MARKS):
        y = MARK_Y + MARK_STEP * i
        tip = b.hint(WIDE - 6, y, MARK, MARK, 150)
        b.put(b.cell(f"zeichen{i}", WIDE - 6, y, MARK + 2, MARK, b.key(b.still(f"{HOME}/lesezeichen_an", MARK, MARK, layer=1, name="hell"), tip, default=b.fixed("", f"{HOME}/lesezeichen", MARK, MARK, 0, 0, 1)[""], **press(i + 1)),
                     b.still(f"{HOME}/lesezeichen_offen", MARK + 2, MARK, layer=4, name="offen", rule=CHOSEN), b.look(tip), b.art(18, 18, 5, 4, 7), rule=FILLED, night=True, layer=8))
    b.notice(HIGH - 26)
    return b


def left(ctx, b: Board) -> None:
    """Der Held selbst, seine vier Werte, was er gefunden hat, das nächste Ziel und die danach."""
    x, w = LEFT, LEFT_W
    b.loose.append({"buehne": {"type": "panel", "size": [w - 2, STAGE - 2], "layer": 2, "clips_children": True, **CORNER, "offset": [x + 1, 13], "controls": [
        {"held": {"type": "panel", "size": [41, 41], "anchor_from": "top_middle", "anchor_to": "top_middle", "offset": [0, 7], "controls": [
            {"figur": {"type": "custom", "renderer": "live_player_renderer", "property_bag": {"#look_at_cursor": True}, "layer": 8}}]}}]}})
    y = 12 + STAGE + 5
    for i, (key, icon, size) in enumerate((("health", "textures/ui/heart", 9), ("mana", "textures/kaw/item/mana_crystal", 11), ("armor", "textures/ui/armor_full", 9), ("damage", "textures/items/iron_sword", 11))):
        if i % 2 == 0:
            b.strip(x, y - 1 + 10 * i, w, 10, .12)
        b.put(b.fixed(f"wertbild{i}", icon, size, size, x + (2 if size == 9 else 1), y + 10 * i - (0 if size == 9 else 1)))
        b.said(f"{CHARACTER}.stat.{key}", x + 14, y + 1 + 10 * i, 50, color=MUTED, lines=1)
        b.words(f"wert{i}", x + w - 46, y + 1 + 10 * i, 44, color=TEXT, align="right", shadow=True, lines=1)
    b.zone("werte_tipp", x, y - 1, w, 41)
    y += 44
    rule(b.image, x + 4, y - 2, w - 8)
    for i, icon in enumerate(("textures/kaw/item/heart_crystal", "textures/kaw/item/mana_crystal", "textures/items/map_filled")):
        b.put(b.fixed(f"fundbild{i}", icon, 11, 11, x + 2 + 35 * i, y))
        b.words(f"fund{i}", x + 15 + 35 * i, y + 2, 21, color=TEXT, lines=1)
    b.zone("funde_tipp", x, y - 1, w, 13, look=None, press=False)
    y += 15
    rule(b.image, x, y + 3, 16)
    rule(b.image, x + w - 16, y + 3, 16)
    b.words("ziel_titel", x + 14, y - 1, w - 28, color=(206, 152, 60), scale=.8, align="center", lines=1)
    y += 9
    # (ein langer Name bricht um: Die zweite Zeile stünde sonst halb im Balken darunter. In Java wird er kleiner und dann gekürzt)
    b.put(b.cell("ziel", x, y, w, 11, b.art(9, 9, 2, 1, 1), {"name": {"type": "panel", "size": [w - 45, 9], **CORNER, "offset": [14, 1], "layer": 1, "clips_children": True, "controls": [
        b.label(w - 45, color=(244, 212, 130), scale=.75, layer=1, shadow=True, lines=1)]}}))
    b.words("ziel_rest", x + w - 41, y + 1, 40, color=MUTED, scale=.75, align="right", lines=1)
    b.pasted(nine(sprite(ctx, "inset"), (w - 2, 5), 2), x + 1, y + 12)
    b.put(b.cell("ziel_balken", x + 2, y + 13, w - 4, 3, {"balken@kaw_brett.balken": {}}))
    for i, fade in enumerate((.85, .72, .6)):
        ly, tone = y + 21 + 11 * i, lambda color, k=fade: tuple(round(c * k) for c in color)
        b.words(f"spaeter{i}_stufe", x + 1, ly + 1, 20, color=tone((206, 152, 60)), scale=.8, lines=1)
        b.put(b.cell(f"spaeter{i}", x + 18, ly, w - 18, 10, b.art(8, 8, 1, 1, 1), b.label(w - 30, x=12, y=1, color=tone((214, 196, 176)), scale=.8, layer=1, lines=1)))
    b.zone("ziel_tipp", x, y - 10, w, 60, look=None, press=False)


def character(ctx) -> Board:
    """Der Reiter des Talentbaums: freie Punkte, die acht Wege als Karten, der Knopf zum Baum."""
    b = frame(ctx, "held", "§w§a")
    x, w = RIGHT, RIGHT_W
    b.words("punkte", x + 2, CARDS - 13, 130, color=GOOD, shadow=True, lines=1)
    b.words("verteilt", x + 120, CARDS - 11, w - 122, color=MUTED, scale=.75, align="right", lines=1)
    b.zone("punkte_tipp", x, CARDS - 14, w, 11, look=None, press=False)
    cw, ch = (w - 3) // 2, 24
    card, crown, glow = sprite(ctx, "card"), sprite(ctx, "tree/crown"), sprite(ctx, "glow")
    Board.made["krone_an"] = crown
    grey = Image.merge("RGBA", [*(crown.getchannel(i).point(lambda v, c=c: v * c // 255) for i, c in enumerate((110, 104, 128))), crown.getchannel("A")])
    Board.made["krone_aus"] = grey
    Board.made[f"weg_an_{cw}x{ch}"] = nine(sprite(ctx, "card_hover"), (cw, ch), 3)
    star = Image.new("RGBA", (18, 18))
    shine = glow.resize((18, 18), Image.BILINEAR)
    star.paste(Image.new("RGBA", star.size, (*GOLD, 255)), (0, 0), ImageChops.multiply(shine.convert("L"), shine.getchannel("A")).point(lambda v: v * 130 // 255))
    for y, row in enumerate("...#... ...#... ####### .#####. ..###.. .##.##. .#...#.".split()):
        for x_, spot in enumerate(row):
            if spot == "#":
                star.putpixel((6 + x_, 5 + y), (*PALE, 255))
    Board.made["stern"] = star
    for i, (arm, value) in enumerate(ARMS):
        ax, ay, color = x + i % 2 * (cw + 3), CARDS + i // 2 * (ch + 3), rgb(value)
        b.pasted(nine(card, (cw, ch), 3), ax, ay)
        ImageDraw.Draw(b.image).rectangle((ax + 1, ay + 2, ax + 2, ay + ch - 3), fill=tuple(c * 110 // 255 + 14 for c in color))
        Board.made[f"streif_{arm}"] = Image.new("RGB", (2, 4), color)
        b.put(b.cell(f"weg{i}_bild", ax, ay, cw, ch, b.still(f"{HOME}/streif_{arm}", 2, ch - 4, 1, 2, 1, "streif", CHOSEN), b.art(16, 16, 5, 4, 2),
                     *({f"{word}": {**next(iter(b.label(cw - 36, x=23, y=4, key=f"hero.kingdomsatwar.arm.{arm}", color=tone, scale=.9, shadow=True, lines=1).values())), "bindings": when(look)}}
                       for word, tone, look in (("matt", MUTED, UNCHOSEN), ("bunt", tuple(round(c + (p - c) * .2) for c, p in zip(color, (255, 240, 208))), CHOSEN)))))
        b.words(f"weg{i}_punkte", ax + 23, ay + 14, 46, color=MUTED, scale=.8, lines=1)
        b.put(b.cell(f"weg{i}_kronen", ax + 69, ay + 13, 40, 9, b.still(f"{HOME}/krone_aus", 11, 7, 0, 1, 1, "aus", PLAIN), b.still(f"{HOME}/krone_an", 11, 7, 0, 1, 1, "an", CHOSEN), b.label(26, x=13, y=1, color=MUTED, scale=.8, layer=1, lines=1)))
        b.put(b.cell(f"weg{i}_stern", ax + cw - 16, ay - 2, 18, 18, b.still(f"{HOME}/stern", 18, 18, layer=1, name="stern"), rule=FILLED))
        b.zone(f"weg{i}", ax, ay, cw, ch, look="weg_an", layer=1)
    y, tall = CARDS + 4 * (ch + 3) + 1, 18
    b.knob("baum", x, y, w, tall, key=f"{CHARACTER}.tree.open", wide=190)
    b.knob("baum_kurz", x, y, w - 26, tall, key=f"{CHARACTER}.tree.open", wide=190)
    b.put(b.cell("aura", x + w - 22, y, 22, tall, *b.knob_parts(x + w - 22, y, 22, tall, icon=(f"{HOME}/leer", 1), wide=170), b.still(f"{HOME}/krone_an", 15, 10, 3, 4, 6, "an", "(('%.6s' * #form_button_text) = '§a§3')"),
                 b.still(f"{HOME}/krone_aus", 15, 10, 3, 4, 6, "aus", "(('%.6s' * #form_button_text) = '§a§0')"), rule=FILLED, night=True, layer=6))
    Board.made["leer"] = Image.new("RGBA", (2, 2))
    b.said(f"{CHARACTER}.tree.only", x + 2, y + tall + 2, w - 2, color=MUTED, scale=.8, lines=3)
    return b


def abilities(ctx) -> Board:
    """Der Reiter der Fähigkeiten: acht Karten mit Bild, Name und Zustand; ein Klick legt eine auf die Taste."""
    b = frame(ctx, "koennen", "§w§b")
    x, w = RIGHT, RIGHT_W
    b.words("anzahl", x + 2, CARDS - 13, 120, color=TEXT, shadow=True, lines=1)
    b.words("taste", x + 100, CARDS - 11, w - 120, color=MUTED, scale=.75, align="right", lines=1)
    b.knob("rad", x + w - 16, CARDS - 16, 16, 14, icon=("textures/kaw/gui/hero/ability/whirlwind", 10), wide=110)
    cw, ch, card = (w - 4) // 2, 36, sprite(ctx, "card")
    Board.made[f"weg_an_{cw}x{ch}"] = nine(sprite(ctx, "card_hover"), (cw, ch), 3)
    chosen = Image.new("RGBA", (cw, ch), (242, 193, 78, 40))
    pen = ImageDraw.Draw(chosen)
    pen.rectangle((0, 0, cw - 1, ch - 1), outline=(181, 131, 44, 255))
    pen.line((0, ch - 1, 0, 0, cw - 1, 0), fill=(226, 178, 74, 255))
    Board.made["koennen_gewaehlt"], Board.made["koennen_schloss"] = chosen, sprite(ctx, "tree/lock")
    for i in range(ABILITIES):
        ax, ay = x + i % 2 * (cw + 4), CARDS + i // 2 * (ch + 2)
        b.pasted(nine(card, (cw, ch), 3), ax, ay)
        pen = ImageDraw.Draw(b.image)
        pen.rectangle((ax + 4, ay + 5, ax + 29, ay + 30), fill=(11, 9, 16))
        pen.rectangle((ax + 5, ay + 6, ax + 28, ay + 29), fill=(26, 21, 38))
        b.put(b.cell(f"kann{i}_bild", ax, ay, cw, ch, b.still(f"{HOME}/koennen_gewaehlt", cw, ch, 0, 0, 1, "gewaehlt", CHOSEN), b.art(24, 24, 5, 6, 2),
                     b.still(f"{HOME}/koennen_schloss", 7, 9, 21, 21, 3, "schloss", "(('%.6s' * #form_button_text) = '§c§4')"), b.label(cw - 37, x=34, y=5, color=CREAM, scale=.8, layer=2, lines=2)))
        b.words(f"kann{i}_stand", ax + 34, ay + 23, cw - 37, color=MUTED, scale=.75, lines=1)
        b.zone(f"kann{i}", ax, ay, cw, ch, look="weg_an", layer=1)
    return b


#: Die acht Fähigkeiten im Kreis (hero/HeroAbility), oben beginnend, mit ihrer Farbe
ORDER = [("sprint", 0x7AE5BF), ("war_cry", 0xFFB84A), ("iron_skin", 0xB8CCFF), ("second_wind", 0xFF6A86), ("whirlwind", 0x9AE0FF), ("eagle_eye", 0xFFD24A), ("skyfall", 0x8AC4FF), ("last_stand", 0xFF4A30)]


def wheel(ctx) -> Board:
    """Das Fähigkeitenrad (AbilityWheelScreen.java): Die Scheibe schwebt frei vor der Welt, acht Fassungen im Kreis, in der Mitte steht, was die Fähigkeit unter der Maus kann – es genügt,
    ungefähr in ihre Richtung zu zielen. Ein Klick legt sie auf die Taste. (Bausteine und Lichter teilt es sich mit dem Zauberkreis: spell_ui.py.)"""
    wide, high = spell_ui.WHEEL
    left, top, disc, area, grain = (wide - spell_ui.DISC) // 2, (high - spell_ui.DISC) // 2, spell_ui.DISC, spell_ui.AREA, 2
    parts, base = (Image.open(ctx.source(f"assets/{MOD}/textures/gui/{path}.png")).convert("RGBA") for path in ("spell_wheel/parts", "hero_wheel/base"))
    twice = lambda image: image.resize((image.width * grain, image.height * grain), Image.NEAREST)
    cut = lambda x, y, w, h: twice(parts.crop((x, y, x + w, y + h)))
    ground, size = Image.new("RGBA", (wide * grain, high * grain)), area * grain
    ground.paste(twice(base.crop((0, 0, disc, disc))), (left * grain, top * grain))
    b = Board("rad", "§w§c", ground, dark=True, size=(wide, high))
    # die Zustände einer Fassung: verschlossen, gewählt, und wie lange sie noch ruht (in vier Schritten von unten her verdunkelt)
    def round_mask(radius: float, value: int) -> Image.Image:
        big = Image.new("L", (size * 4, size * 4))
        ImageDraw.Draw(big).ellipse([4 * (size / 2 - radius * grain), 4 * (size / 2 - radius * grain), 4 * (size / 2 + radius * grain) - 1, 4 * (size / 2 + radius * grain) - 1], fill=value)
        return big.resize((size, size), Image.LANCZOS)
    dark = lambda mask: Image.merge("RGBA", (*(Image.new("L", (size, size), c) for c in (14, 11, 23)), mask))
    middle = lambda piece: ((size - piece.width) // 2, (size - piece.height) // 2)
    silver, lock, ring, glow = Image.new("RGBA", (size, size)), cut(192, 0, 10, 12), cut(136, 0, 40, 40), cut(80, 0, 52, 52)
    silver.alpha_composite(cut(40, 0, 36, 36), middle(cut(40, 0, 36, 36)))
    silver.putalpha(ImageChops.multiply(silver.getchannel("A"), ImageChops.invert(round_mask(14.2, 255))))
    shut = dark(round_mask(14.6, 190))
    shut.alpha_composite(silver)
    shut.alpha_composite(lock, middle(lock))
    Board.made["rad_zu"] = shut
    tinted = lambda image, color, strength: Image.merge("RGBA", (*(Image.new("L", image.size, c) for c in color), image.getchannel("A").point(lambda v: round(v * strength))))
    gold = Image.new("RGBA", (size, size))
    gold.alpha_composite(tinted(glow, (246, 220, 150), .5), middle(glow))
    hole = ImageChops.multiply(gold.getchannel("A"), ImageChops.invert(round_mask(15, 255)))
    gold.putalpha(hole)
    gold.alpha_composite(tinted(ring, (246, 220, 150), .95), middle(ring))
    for chosen in (False, True):
        for rest in range(5):
            image = Image.new("RGBA", (size, size))
            if rest:
                mask = round_mask(13.6, 175)
                mask.paste(0, (0, 0, size, round(size / 2 + (12 - 6 * rest) * grain)))
                image.alpha_composite(dark(mask))
            if chosen:
                image.alpha_composite(gold)
            if rest or chosen:
                Board.made[f"rad_{'gewaehlt' if chosen else 'ruht'}{rest or ''}"] = image
    around = lambda angle, r, w: (disc / 2 + math.sin(angle) * r - w / 2, disc / 2 - math.cos(angle) * r - w / 2)

    def field(i: int, box: tuple, kind: str, name: str) -> dict:
        x, y, w, h = box
        color, (sx, sy) = rgb(ORDER[i][1]), spell_ui.spot(i, ABILITIES)
        at = lambda point: [round(point[0] - x, 1), round(point[1] - y, 1)]
        return {f"{name}@kaw_zauber.{kind}": {"collection_index": b.slot(f"kann{i}"), "offset": [left + x, top + y], "layer": 4, "$t": [w, h], "$ring": at((sx - area / 2, sy - area / 2)),
                                              "$punkt": at(around(i * 2 * math.pi / ABILITIES, 52, 14)), "$mitte": at((disc / 2 - 49, disc / 2 - 49)), "$farbe": share(mix(color, (255, 255, 255), .35)), "$rein": share(color), **(press(i + 1) if kind == "feld" else {})}}

    for i, areas in enumerate(spell_ui.zones(ABILITIES)):
        b.put(*(field(i, box, "weite", f"weite{i}_{k}") for k, box in enumerate(areas)))
    for i, (name, _) in enumerate(ORDER):
        x, y = (round(v) for v in spell_ui.spot(i, ABILITIES))
        socket, icon = cut(0, 0, 36, 36), twice(sprite(ctx, f"ability/{name}"))
        for piece in (socket, icon):
            ground.alpha_composite(piece, ((left + x) * grain - piece.width // 2, (top + y) * grain - piece.height // 2))
        b.put(field(i, (x - area // 2, y - area // 2, area, area), "feld", f"feld{i}"))
        b.words(f"ab{i}", left + x - 16, top + y + 12, 32, color=(200, 184, 160), scale=.75, align="center", shadow=True, layer=7, lines=1)
    b.put(b.cell("mitte", left + disc // 2 - 49, top + disc // 2 - 49, 98, 98, b.label(84, x=7, align="center", scale=.8, middle=True, layer=1), layer=3))
    b.words("fuss", 0, top + disc + 2, wide, high=22, color=(224, 208, 176), scale=.8, align="center", shadow=True, lines=2)
    # die Lichter am Rand laufen in Wellen um (in Java Runen), dahinter wird die Welt dunkler
    row = spell_ui.LIGHTS // spell_ui.WAVES
    for i in range(spell_ui.LIGHTS):
        x, y = around((i + .5) * 2 * math.pi / spell_ui.LIGHTS, 91.5, 11)
        b.loose.append({f"licht_{i}@kaw_gitter.bild": {"size": [11, 11], "offset": [round(left + x, 1), round(top + y, 1)], "texture": f"{spell_ui.HOME}/licht", "color": share((255, 200, 96)), "alpha": f"@kaw_zauber.wartet_{i % row}", "layer": 2}})
    b.under.append({"nacht@kaw_gitter.bild": {"size": [3000, 2000], "anchor_from": "center", "anchor_to": "center", "texture": f"{spell_ui.HOME}/nacht", "alpha": "@kaw_zauber.daemmert", "layer": 0}})
    return b


__all__ = ["character", "abilities", "wheel", "ARMS", "share"]
