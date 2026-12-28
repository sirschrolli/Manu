"""Kleinere Fenster mit den Bildern der Java-Mod: der Brief der Taube (client/pigeon/PigeonScreen), der Blutpfad (client/vampire/BloodPathScreen) und Manuels Spieltisch
(client/dungeon/DungeonMasterScreen). Die Scripts dazu: companions/pigeon/view.js, events/vampire/view.js, dungeon/table.js."""
from PIL import Image, ImageChops, ImageDraw

from .board_ui import CARD_BORDER, CORNER, FILLED, HOME, LIVE, SPACE, STILL, Board, share, when
from .boards_hero import MUTED as DUSK, TEXT, light, nine, slope, sprite
from .common import MOD

PIGEON, BLOOD, TABLE = "gui.kingdomsatwar.pigeon", "gui.kingdomsatwar.blood_path", "screen.kingdomsatwar.dungeon_master"
#: So viele Empfänger stehen auf einem Blatt; Reihenfolge der Blutfähigkeiten wie SKILLS in events/vampire/state.js, mit ihrer Mitte
NAMES, SKILLS = 8, [("bloodthirst", 118, 78), ("sunskin", 222, 78), ("night_hunter", 118, 126), ("life_drain", 222, 126), ("shadow_wings", 170, 174)]
CRIMSON, BRIGHT, OFF, ON = (192, 24, 42), (255, 106, 122), (58, 26, 34), (154, 20, 36)


def gui(ctx, name: str) -> Image.Image:
    return Image.open(ctx.source(f"assets/{MOD}/textures/gui/{name}.png")).convert("RGBA")


def title(b: Board, x, y, w, color, scale=1.0, shadow=True) -> None:
    """Der Titel des Fensters an einer eigenen Stelle, mittig."""
    b.put({"fenstertitel": {"type": "label", "layer": 5, "text": "#title_text", "localize": False, "color": share(color), "shadow": shadow, "size": [w, round(10 * scale + .49)], "text_alignment": "center",
                            **({"font_scale_factor": scale} if scale != 1 else {}), **CORNER, "offset": [x, y], "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}})


# ------------------------------------------------------------------------------------------------ Brieftaube
def pigeon(ctx) -> Board:
    """Das Blatt mit Marke und Siegel: oben die Fracht und die Frage, darunter die Empfänger in zwei Spalten; ein Klick schickt die Taube los."""
    ground = gui(ctx, "pigeon_letter").crop((0, 0, 232, 196))
    b, ink, faded = Board("taube", "§w§s", ground, size=ground.size), (59, 38, 17), (122, 100, 72)
    b.ink = ink
    title(b, 36, 12, 160, (142, 27, 18), 1.5, shadow=False)
    b.pen.rectangle((62, 29, 169, 29), fill=(190, 172, 140))
    b.put(b.cell("fracht", 20, 34, 190, 20, b.art(16, 16, 0, 2, 1), b.label(164, x=22, y=11, color=faded, layer=1, lines=1), rule=FILLED))
    b.said(f"{PIGEON}.question", 42, 34, 168, lines=1)
    paper, lit = (Image.new("RGBA", (94, 28), color) for color in ((255, 246, 220, 90), (255, 236, 176, 170)))
    for image, edge in ((paper, CARD_BORDER), (lit, (138, 95, 40))):
        ImageDraw.Draw(image).rectangle((0, 0, 93, 27), outline=(*edge, 255))
        ImageDraw.Draw(image).rectangle((3, 4, 22, 23), fill=(92, 69, 39, 255))
    Board.made.update({"briefkarte": paper, "briefkarte_hin": lit})
    for i in range(NAMES):
        x, y = 18 + 102 * (i % 2), 58 + 30 * (i // 2)
        b.put(b.cell(f"wer{i}", x, y, 94, 28, b.key(b.fixed("hin", f"{HOME}/briefkarte_hin", 94, 28, 0, 0, 1), default=b.fixed("", f"{HOME}/briefkarte", 94, 28, 0, 0, 1)[""]), b.art(18, 18, 4, 5, 5),
                     b.label(67, x=26, y=2, layer=5, lines=1), rule=FILLED, layer=3))
        b.words(f"wer{i}_weg", x + 26, y + 11, 67, high=17, color=faded, scale=.8, lines=2, layer=9)
    b.shut = [-36, 2]                                                                # (oben rechts klebt das Siegel)
    b.backed()
    b.said(f"{PIGEON}.hint", 34, 178, 164, color=faded, align="center", scale=.8, lines=2)
    b.knob("davor", 18, 178, 14, 12, icon=(f"{HOME}/zeichen_links", 6))
    b.knob("danach", 200, 178, 14, 12, icon=(f"{HOME}/zeichen_rechts", 6))
    return b


# ------------------------------------------------------------------------------------------------ Blutpfad
def blood(ctx) -> Board:
    """Wappen, Blutstufe und Tropfen, darunter drei Reihen: fünf Karten mit drei Rängen, daneben das Plus, dazwischen die roten Linien."""
    w, h = 300, 228
    ground, glow = nine(sprite(ctx, "panel"), (w, h), 10), sprite(ctx, "glow")
    vampire = lambda name: Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/vampire/{name}.png")).convert("RGBA")
    slope(ground, (10, 10, w - 20, 50), (176, 20, 42), .19, 0)
    slope(ground, (10, h - 70, w - 20, 60), (0, 0, 0), 0, .25)
    slope(ground, (16, 52, w // 2 - 16, 1), CRIMSON, 0, 1, True)
    slope(ground, (w // 2, 52, w // 2 - 16, 1), CRIMSON, 1, 0, True)
    light(ground, glow, 28, 27, 52, 52, CRIMSON, .5)
    crest = vampire("emblem")
    ground.alpha_composite(crest.resize((32, 26), Image.NEAREST), (12, 14))
    b = Board("blutpfad", "§w§t", ground, dark=True, size=(w, h))
    b.put({"fenstertitel": {"type": "label", "layer": 5, "text": "#title_text", "localize": False, "color": share((255, 138, 150)), "shadow": True, "size": [150, 14], "font_scale_factor": 1.4, **CORNER, "offset": [50, 10],
                            "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}})
    b.words("stufe", 50, 26, 140, color=TEXT, shadow=True, lines=1)
    b.gutter(50, 37, 140, 6)
    fill = Image.new("RGB", (8, 4), CRIMSON)
    ImageDraw.Draw(fill).line((0, 0, 7, 0), fill=(238, 92, 106))
    Board.made["balken_blut"] = fill
    b.put(b.cell("tropfen_balken", 51, 38, 138, 4, {f"balken@{SPACE}.balken": {}}))
    b.words("tropfen", 196, 36, 92, color=DUSK, scale=.8, shadow=True, lines=1)
    b.words("punkte", 160, 12, 114, color=DUSK, align="right", shadow=True, lines=1)
    # die Linien: dunkel gemalt, rot, sobald die Reihe darunter offen ist
    below = 27
    first = [(117, 78 + below, 2, 126 - 14 - 78 - below), (221, 78 + below, 2, 126 - 14 - 78 - below)]
    middle = (126 + below + 174 - 14) // 2
    second = [(117, 126 + below, 2, middle + 1 - 126 - below), (221, 126 + below, 2, middle + 1 - 126 - below), (117, middle - 1, 106, 2), (169, middle, 2, 174 - 14 - middle)]
    red = b.drawn("blutlinie", 2, 2, lambda: Image.new("RGB", (2, 2), ON))
    for name, parts in (("linie1", first), ("linie2", second)):
        for x, y, lw, lh in parts:
            b.pen.rectangle((x, y, x + lw - 1, y + lh - 1), fill=(*OFF, 255))
        b.put(b.cell(name, 0, 0, w, h, *(b.still(red, lw, lh, x, y, 1, f"strich{i}") for i, (x, y, lw, lh) in enumerate(parts)), rule=FILLED, layer=1))
    for i, y in enumerate((78, 126, 174)):
        b.words(f"reihe{i}", 10, y - 12, 48, high=16, align="center", scale=1.5, shadow=True, lines=1)
        b.words(f"reihe{i}_ab", 4, y + 4, 60, color=DUSK, align="center", scale=.8, shadow=True, lines=1)
    halo, soft = Image.new("RGBA", (52, 52), (*CRIMSON, 255)), glow.resize((52, 52), Image.BILINEAR)
    halo.putalpha(ImageChops.multiply(soft.convert("L"), soft.getchannel("A")).point(lambda v: round(v * .6)))
    card, hover = nine(sprite(ctx, "card"), (28, 28), 3), nine(sprite(ctx, "card_hover"), (28, 28), 3)
    heart = Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/vampire/drop_full.png")).convert("RGBA")
    Board.made.update({"blutglanz": halo, "blutkarte": card, "blutkarte_hin": hover, "blutkarte_zu": dim(card), "blutplus": sprite(ctx, "plus"), "blutplus_hin": sprite(ctx, "plus_highlighted"), "blutplus_zu": sprite(ctx, "plus_disabled")})
    for rank in range(4):
        pips = Image.new("RGBA", (16, 3))
        for k in range(3):
            pips.paste((*(BRIGHT if k < rank else (58, 42, 64)), 255), (k * 6, 0, k * 6 + 4, 3))
        Board.made[f"blutrang_{rank}"] = pips
    for i, (skill, x, y) in enumerate(SKILLS):
        icon, size = {"bloodthirst": (heart, (12, 17)), "sunskin": (vampire("sun"), (14, 14)), "night_hunter": (vampire("moon"), (14, 14)), "shadow_wings": (crest, (16, 13))}.get(skill, (None, (14, 14)))
        spot = {"anchor_from": "center", "anchor_to": "center"}
        if icon:
            Board.made.update({f"blut_{skill}": icon, f"blut_{skill}_zu": dim(icon)})
        path = f"{HOME}/blut_{skill}" if icon else "textures/ui/heart"
        tip = b.hint(x - 14, y - 14, 28, 28, 190)
        b.put(b.cell(f"name{i}", x - 40, y - 26, 80, 60, *(b.still(f"{HOME}/blutglanz", 40 + 6 * r, 40 + 6 * r, 0, -4, 1, f"glanz{r}", rule=f"(('%.6s' * #form_button_text) = '§c§{r}')", **spot) for r in (1, 2, 3)),
                     *(b.still(f"{HOME}/blutrang_{r}", 16, 3, 32, 50, 3, f"rang{r}", rule=f"(('%.6s' * #form_button_text) = '§c§{r}')") for r in range(4)), b.label(80, y=40, color=TEXT, align="center", scale=.8, shadow=True, layer=3, lines=1), rule=FILLED, layer=1))
        b.put(b.cell(f"kraft{i}", x - 14, y - 14, 28, 28, b.still(f"{HOME}/blutkarte", 28, 28, layer=1, name="karte", rule="(not (('%.6s' * #form_button_text) = '§c§4'))"),
                     b.still(f"{HOME}/blutkarte_zu", 28, 28, layer=1, name="karte_zu", rule="(('%.6s' * #form_button_text) = '§c§4')"), b.key(b.fixed("hin", f"{HOME}/blutkarte_hin", 28, 28, 0, 0, 0), tip), b.look(tip),
                     b.still(path, *size, 0, 0, 5, "bild", rule="(not (('%.6s' * #form_button_text) = '§c§4'))", **spot), b.still(f"{HOME}/blut_{skill}_zu" if icon else "textures/ui/heart_background", *size, 0, 0, 5, "bild_zu", rule="(('%.6s' * #form_button_text) = '§c§4')", **spot),
                     rule=FILLED, night=True, layer=3))
        b.put(b.cell(f"plus{i}", x + 18, y - 7, 14, 14, b.key(b.fixed("hin", f"{HOME}/blutplus_hin", 14, 14, 0, 0, 1), default=b.fixed("", f"{HOME}/blutplus", 14, 14, 0, 0, 1)[""]), b.still(f"{HOME}/blutplus_zu", 14, 14, layer=1, name="zu", rule=STILL), rule=FILLED, layer=4))
    b.knob("baum", 12, h - 27, 96, 18, key=f"{BLOOD}.hero_path")
    b.knob("fertig", w - 88, h - 27, 76, 18, key="gui.done")
    return b


def dim(image: Image.Image) -> Image.Image:
    """Was noch verschlossen ist, steht im Dunkeln."""
    return Image.merge("RGBA", (*(image.getchannel(i).point(lambda v, k=k: v * k // 255) for i, k in enumerate((96, 88, 104))), image.getchannel("A")))


# ------------------------------------------------------------------------------------------------ Manuels Spieltisch
def dungeon_master(ctx) -> Board:
    """Vier Karten auf dem violetten Tuch, je mit Würfeln, was sie schwerer macht und was sie bringt; die gewählte trägt ein goldenes Band."""
    art, (w, h) = gui(ctx, "dungeon_master"), (396, 246)
    cut = lambda x, y, cw, ch: art.crop((x, y, x + cw, y + ch))
    plain = cut(0, 0, 316, 212)
    plain.paste(cut(20, 0, 48, 26), (68, 0))
    for x in range(116, 252, 48):
        plain.paste(cut(20, 0, min(48, 296 - x), 26), (x, 0))
    ground = Image.new("RGBA", (w, h))
    ground.paste(nine(plain.crop((0, 0, 316, 172)), (w, h - 36), 24), (0, 0))
    ground.paste(nine(plain.crop((0, 176, 316, 212)), (w, 36), 12), (0, h - 36))
    ground.alpha_composite(cut(70, 0, 178, 24), ((w - 178) // 2, 0))
    b = Board("spieltisch", "§w§u", ground, dark=True, size=(w, h))
    title(b, (w - 174) // 2, 7, 174, (255, 216, 106), 1.1)
    b.said(f"{TABLE}.greeting", 14, 27, w - 28, color=(228, 214, 255), align="center", scale=.9, shadow=True, lines=1)
    b.words("dahinter", 14, 37, w - 28, color=(168, 152, 200), align="center", scale=.8, lines=1)
    cw, ch, top = 90, 156, 48
    pale, dark = nine(cut(320, 0, 72, 128), (cw, ch), 30), nine(cut(396, 0, 72, 128), (cw, ch), 26)
    ring = Image.new("RGBA", (cw, ch))
    ImageDraw.Draw(ring).rectangle((1, 1, cw - 2, ch - 2), outline=(255, 216, 106, 255))
    Board.made.update({"tischband": cut(320, 148, 56, 11), "tischrahmen": ring})
    for i in range(4):
        x, night = 10 + (cw + 5) * i, i == 3
        ground.alpha_composite(dark if night else pale, (x, top))
        if not i:
            ground.alpha_composite(cut(352, 132, 13, 13), (x + cw // 2 - 6, top + 40))
        for k in range(i):
            ground.alpha_composite(cut(336 if night else 320, 132, 13, 13), (x + cw // 2 - (i * 15 - 2) // 2 + 15 * k, top + 40))
        ink, soft = ((237, 224, 255), (216, 176, 255)) if night else ((59, 38, 17), (122, 100, 72))
        b.words(f"stufe{i}", x + 2, top + 5, cw - 4, night=night, color=soft, align="center", scale=.8, lines=1)
        b.put(b.cell(f"karte{i}", x, top, cw, ch, b.label(cw - 6, x=3, y=15, color=ink, align="center", scale=.85, layer=2, lines=2), b.still(f"{HOME}/tischrahmen", cw, ch, layer=1, name="rahmen", rule="(('%.6s' * #form_button_text) = '§c§3')"),
                     b.still(f"{HOME}/tischband", 72, 13, (cw - 72) // 2, ch - 17, 2, "band", rule="(('%.6s' * #form_button_text) = '§c§3')"), rule=FILLED, night=night))
        b.words(f"wirkung{i}", x + 5, top + 58, cw - 9, high=80, night=night, color=soft, scale=.8, lines=9)
        b.words(f"gewaehlt{i}", x + 4, top + ch - 15, cw - 8, night=False, color=(74, 46, 8), align="center", scale=.8, lines=1, layer=5)
        b.zone(f"karte{i}_tipp", x, top, cw, ch, look="glanz", wide=0)
    b.words("hinweis", 20, h - 29, w - 40, high=20, color=(168, 152, 200), align="center", scale=.8, lines=2)
    return b


def every(ctx) -> list:
    return [pigeon(ctx), blood(ctx), dungeon_master(ctx)]


__all__ = ["every", "LIVE"]
