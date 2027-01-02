"""Der Einstieg und die Gruppe (client/group/StartChoiceScreen, LobbyScreen, GroupScreen): die Frage „Wie möchtest du spielen?“ mit zwei großen Bildkarten vor der verdunkelten Welt, der Warteraum
mit allen am Lagerfeuer, das Gruppenfenster mit Mitgliedern links und Mitspielern rechts. Bilder und Aufbau aus Java; die Scripts dazu: story/startview.js, story/groupview.js.
(Wie andere Spieler aussehen, erfährt ein Fenster in Bedrock nicht: Nur man selbst steht in der eigenen Haut da, für die anderen stehen Leute aus der Mod am Feuer.)"""
from PIL import Image, ImageChops, ImageDraw

from .board_ui import CHOSEN, CORNER, CREAM, FILLED, HOME, SPACE, Board, share
from .boards_hero import DARK_GOLD, GOLD, GOOD, MUTED, PALE, TEXT, light, nine, rule, slope, sprite
from .common import MOD

START, LOBBY, GROUP = "gui.kingdomsatwar.start", "gui.kingdomsatwar.lobby", "gui.kingdomsatwar.group"
#: Wer am Feuer für die anderen steht (Haut aus textures/entity)
FOLK = ["citizen/builder_1", "villager/baker_3", "traveler/mercenary_1", "citizen/lumberjack_2", "villager/fisher_1", "traveler/merchant_3", "citizen/miner_2", "villager/shepherd_2"]
FIGURE = (16, 32)


def doll(ctx, path: str) -> Image.Image:
    """Eine Figur von vorn, aus ihrer Haut zusammengelegt: Kopf, Rumpf, Arme, Beine, darüber die zweite Schicht."""
    skin, out = Image.open(ctx.source(f"assets/{MOD}/textures/entity/{path}.png")).convert("RGBA"), Image.new("RGBA", FIGURE)
    parts = [((4, 20, 4, 12), (4, 20)), ((20, 52, 4, 12), (8, 20)), ((20, 20, 8, 12), (4, 8)), ((44, 20, 4, 12), (0, 8)), ((36, 52, 4, 12), (12, 8)), ((8, 8, 8, 8), (4, 0)),
             ((4, 36, 4, 12), (4, 20)), ((4, 52, 4, 12), (8, 20)), ((20, 36, 8, 12), (4, 8)), ((44, 36, 4, 12), (0, 8)), ((52, 52, 4, 12), (12, 8)), ((40, 8, 8, 8), (4, 0))]
    for (x, y, w, h), at in parts:
        piece = skin.crop((x, y, x + w, y + h))
        if at[0] in (0, 12):                                                       # Arme und Beine liegen ein wenig im Schatten: So hebt sich der Rumpf ab
            piece = Image.merge("RGBA", (*(piece.getchannel(i).point(lambda v: v * 88 // 100) for i in range(3)), piece.getchannel("A")))
        out.alpha_composite(piece, at)
    return out


def shine(image: Image.Image, glow: Image.Image, cx: float, cy: float, w: int, h: int, color: tuple, strength: float) -> None:
    """Ein Schein auf durchsichtigem Grund (`light` hellt nur auf, was schon da ist)."""
    shape = glow.resize((w, h), Image.BILINEAR)
    mask = ImageChops.multiply(shape.convert("L"), shape.getchannel("A")).point(lambda v: round(v * strength))
    layer = Image.new("RGBA", image.size)
    layer.paste(Image.new("RGBA", (w, h), (*color, 255)), (round(cx - w / 2), round(cy - h / 2)), mask)
    image.alpha_composite(layer)


def shadow(image: Image.Image, cx: float, cy: float, w: int, h: int, strength: float) -> None:
    pen_on = Image.new("L", (w * 4, h * 4))
    ImageDraw.Draw(pen_on).ellipse((0, 0, w * 4 - 1, h * 4 - 1), fill=round(255 * strength))
    layer = Image.new("RGBA", image.size)
    layer.paste(Image.new("RGBA", (w, h), (8, 5, 16, 255)), (round(cx - w / 2), round(cy - h / 2)), pen_on.resize((w, h), Image.BOX))
    image.alpha_composite(layer)


def fire(ctx, image: Image.Image, cx: float, foot: float, scale=1.0) -> None:
    flame = Image.open(ctx.source(f"assets/{MOD}/textures/gui/start/fire.png")).convert("RGBA").crop((0, 0, 26, 30))
    flame = flame.resize((round(26 * scale), round(30 * scale)), Image.NEAREST)
    shine(image, sprite(ctx, "glow"), cx, foot - 12, 74, 60, (255, 170, 70), .5)
    image.alpha_composite(flame, (round(cx - flame.width / 2), round(foot - flame.height)))


def myself(x: float, foot: float, tall: float, layer=8) -> dict:
    """Der Spieler selbst, so wie er gerade aussieht; das Bild ist knapp doppelt so hoch wie sein Feld."""
    side = round(tall / 1.93)
    return {"held": {"type": "panel", "size": [side, side], **CORNER, "offset": [round(x - side / 2, 1), round(foot - tall, 1)], "layer": layer, "controls": [
        {"figur": {"type": "custom", "renderer": "live_player_renderer", "property_bag": {"#look_at_cursor": True}, "layer": 1}}]}}


def dusk(b: Board) -> None:
    """Die Welt dahinter tritt zurück: oben und unten dunkler als in der Mitte."""
    veil = Image.new("RGBA", (1, 128))
    for y in range(128):
        k = y / 127
        a = 176 + (80 - 176) * k * 2 if k < .5 else 80 + (192 - 80) * (k - .5) * 2
        veil.putpixel((0, y), (8, 5, 16, round(a)))
    Board.made["daemmerung"] = veil
    b.under.append({"dunkel@kaw_gitter.bild": {"size": [2400, 560], "anchor_from": "center", "anchor_to": "center", "texture": f"{HOME}/daemmerung", "layer": 0}})


# ------------------------------------------------------------------------------------------------------------ Allein oder gemeinsam?
CARD, SCENE, CARD_Y = (190, 134), (168, 78), 66


def start(ctx) -> Board:
    """Oben der Schriftzug in goldenem Licht, darunter die Frage und die zwei Karten; die Karte unter der Maus hebt sich und leuchtet."""
    ground, glow, rays = Image.new("RGBA", (400, 246)), sprite(ctx, "glow"), sprite(ctx, "rays")
    shine(ground, rays, 200, 24, 170, 170, GOLD, .75)
    shine(ground, glow, 200, 24, 240, 90, GOLD, .22)
    logo = Image.open(ctx.source(f"assets/{MOD}/textures/gui/intro_title.png")).convert("RGBA").resize((172, 46), Image.LANCZOS)
    ground.alpha_composite(logo, (114, 0))
    pen = ImageDraw.Draw(ground)
    for x, w, top, low in ((38, 80, 0, .9), (282, 80, .9, 0)):
        slope(ground, (x, 57, w, 1), (226, 178, 74), top, low, True)
    for x in (118, 281):
        pen.rectangle((x - 1, 56, x + 1, 58), fill=PALE)
        pen.line((x, 55, x, 59), fill=PALE)
    b = Board("start", "§w§f", ground, dark=True)
    b.crossed = False
    dusk(b)
    b.said(f"{START}.title", 100, 53, 200, color=GOLD, scale=1.2, align="center", shadow=True, lines=1)
    panel, wide = nine(sprite(ctx, "panel"), CARD, 10), CARD[0]
    folk = [doll(ctx, path) for path in (FOLK[2], FOLK[4], FOLK[0])]
    for i, (name, scene) in enumerate((("allein", "alone"), ("gemeinsam", "together"))):
        x, sx = 4 + i * 202, (wide - SCENE[0]) // 2
        for lit in (False, True):
            card = panel.copy()
            view = Image.open(ctx.source(f"assets/{MOD}/textures/gui/start/{scene}.png")).convert("RGBA")
            if i:
                for (cx, foot, tall), figure in zip(((30, 63, 40), (138, 63, 40), (112, 70, 48)), folk):
                    shadow(view, cx, foot - 1, round(tall * .7), 7, .6)
                    view.alpha_composite(figure.resize((tall // 2, tall), Image.LANCZOS if tall % 32 else Image.NEAREST), (round(cx - tall / 4), foot - tall))
                shadow(view, 56, 69, 32, 7, .6)
                fire(ctx, view, 84, 70)
            else:
                shadow(view, 112, 67, 34, 7, .7)
            if not lit:
                view.alpha_composite(Image.new("RGBA", SCENE, (8, 5, 16, 70)))
            slope(view, (0, SCENE[1] - 10, SCENE[0], 10), (21, 16, 32), 0, .88)
            card.paste(view.convert("RGB"), (sx, 10))
            if lit:                                                                # sie steht zwei Punkte höher, ringsum goldener Schein
                around = Image.new("RGBA", (wide + 60, CARD[1] + 60))
                shine(around, glow, around.width / 2, around.height / 2, around.width, around.height, GOLD, .85)
                around.alpha_composite(card, (30, 28))
                card = around
            Board.made[f"start_{name}{'_an' if lit else ''}"] = card
        size = CARD[1]
        b.put(b.cell(name, x, CARD_Y, wide, size, b.key({"hell": {"type": "image", "keep_ratio": False, "texture": f"{HOME}/start_{name}_an", "size": [wide + 60, size + 60], **CORNER, "offset": [-30, -30], "layer": 1}},
                                                       default=b.fixed("", f"{HOME}/start_{name}", wide, size, 0, 0, 1)[""]), rule=FILLED, night=True, layer=3))
        b.loose.append({f"ich_{name}": myself(x + sx + (56 if i else 112), CARD_Y + 10 + (70 if i else 68), 48, 9)["held"]})
        b.said(f"{START}.{scene}", x, CARD_Y + 91, wide, color=GOLD, scale=1.2, align="center", shadow=True, layer=12, lines=1)
        room = wide - 20 if i else 124                                              # (links stehen zwei kurze Sätze untereinander)
        b.said(f"{START}.{scene}.text", x + (wide - room) // 2, CARD_Y + 105, room, name=f"{scene}_satz", color=(200, 190, 216), scale=.75, align="center", shadow=True, layer=12, lines=2)
    b.said("kaw.start.body", 10, 208, 380, color=TEXT, scale=.8, align="center", shadow=True, lines=2)
    return b


# ------------------------------------------------------------------------------------------------------------ Der Warteraum
SEATS, SEAT_W, FIRE_GAP, STAGE = 8, 47, 4, (8, 31, 384, 102)


def seat(i: int) -> tuple:
    """Wo der Nächste am Feuer steht: abwechselnd links und rechts, die Ersten ihm am nächsten (Mitte, Füße)."""
    side, step = 1 if i % 2 else -1, i // 2
    return 200 + side * (FIRE_GAP + SEAT_W * (step + .5)), STAGE[1] + 81 - 1.8 * step


def lobby(ctx) -> Board:
    """Oben alle am Feuer, darunter links die Nachrichten, rechts, was man tun kann."""
    ground = Image.new("RGBA", (400, 246))
    ground.paste(nine(sprite(ctx, "panel"), (400, 246), 10), (0, 0))
    slope(ground, (10, 10, 380, 22), GOLD, .10, 0)
    x, y, w, h = STAGE
    ImageDraw.Draw(ground).rectangle((x - 1, y - 1, x + w, y + h), fill=(122, 82, 30))
    view = Image.open(ctx.source(f"assets/{MOD}/textures/gui/start/lobby.png")).convert("RGBA")
    fire(ctx, view, w / 2, 81, 1.15)
    ground.paste(view, (x, y))
    b = Board("warteraum", "§w§g", ground, dark=True)
    for lx, wide, top, low in ((78, 60, 0, 1), (262, 60, 1, 0)):
        slope(b.image, (lx, 18, wide, 1), (226, 178, 74), top, low, True)
    b.said(f"{LOBBY}.title", 100, 13, 200, color=PALE, scale=1.2, align="center", shadow=True, lines=1)
    b.said(f"{LOBBY}.safe", x + 40, y + 4, w - 80, name="ruhe_text", color=(207, 197, 222), scale=.7, align="center", shadow=True, layer=4, lines=1)
    for i, path in enumerate(FOLK):
        Board.made[f"figur_{i}"] = doll(ctx, path).resize((48, 96), Image.NEAREST)
    lit = Image.new("RGBA", (50, 84))
    shine(lit, sprite(ctx, "glow"), 25, 42, 50, 84, GOLD, .4)
    dark = Image.new("RGBA", (36, 8))
    shadow(dark, 18, 4, 36, 8, .7)
    Board.made.update({"warte_licht": lit, "warte_schatten": dark})
    for i in reversed(range(SEATS)):                                               # die Hinteren zuerst: Die Vorderen stehen davor
        cx, foot = seat(i)
        layer = 5 + (SEATS - 1 - i) // 2
        spot = lambda *controls: (round(cx - 25), round(foot - 66), 50, 70, *controls)
        b.put(b.cell(f"platz{i}", *spot(b.still(f"{HOME}/warte_licht", 50, 84, 0, -16, 1, "licht", CHOSEN), b.still(f"{HOME}/warte_schatten", 36, 8, 7, 61, 2, "schatten"), b.art(24, 48, 13, 18, 3)), rule=FILLED, layer=layer))
        b.put(b.cell(f"ich{i}", round(cx - 20), round(foot - 48), 40, 50, myself(20, 48, 48, 3), rule=FILLED, layer=layer + 1))
        b.words(f"name{i}", round(cx - SEAT_W / 2), y + 82, SEAT_W, color=TEXT, scale=.8, align="center", shadow=True, layer=11, lines=1)
        b.words(f"stand{i}", round(cx - SEAT_W / 2), y + 91, SEAT_W, color=MUTED, scale=.8, align="center", shadow=True, layer=11, lines=1)
    b.words("weitere", x + w - 84, y + 4, 80, color=GOLD, scale=.75, align="right", shadow=True, layer=11, lines=1)
    # unten links: was gesagt wurde, darunter schreibt man selbst
    inset = sprite(ctx, "inset")
    b.words("wie", 10, 138, 214, color=MUTED, scale=.7, lines=2)
    b.pasted(nine(inset, (216, 62), 3), 8, 156)
    b.words("gesagt", 13, 160, 206, color=TEXT, scale=.75, high=56, lines=7)
    b.pasted(nine(inset, (216, 15), 3), 8, 220)
    b.zone("schreiben", 8, 220, 216, 15, wide=0, layer=5)
    b.said(f"{LOBBY}.write", 14, 224, 200, name="schreib_hinweis", color=(126, 118, 148), scale=.85, layer=4, lines=1)
    # unten rechts: wie viele bereit sind und die Knöpfe
    x, w = 234, 156
    b.words("bereite", x, 139, w, color=TEXT, scale=.85, lines=1)
    for name, key in (("starten", "start"), ("trotzdem", "start.sure"), ("bereit", "ready"), ("doch_nicht", "unready")):
        b.knob(name, x, 150, w, 21, key=f"{LOBBY}.{key}")
    box, tick = (Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/lobby/{name}.png")).convert("RGBA") for name in ("check", "check_on"))
    Board.made.update({"haken_aus": box, "haken_an": tick})
    b.put(b.cell("intro", x, 176, w, 13, b.still(f"{HOME}/haken_aus", 11, 11, 1, 1, 2, "aus", "(('%.6s' * #form_button_text) = '§a§0')"), b.still(f"{HOME}/haken_an", 11, 11, 1, 1, 2, "an", "(('%.6s' * #form_button_text) = '§a§3')"),
                 b.still(f"{HOME}/haken_aus", 11, 11, 1, 1, 2, "aus_fest", "(('%.6s' * #form_button_text) = '§c§0')"), b.still(f"{HOME}/haken_an", 11, 11, 1, 1, 2, "an_fest", CHOSEN), *b.zone_parts(x, 176, w, 13, wide=140), rule=FILLED, night=True, layer=6))
    b.said(f"{LOBBY}.intro", x + 15, 179, w - 16, name="intro_text", color=TEXT, scale=.85, layer=5, lines=1)
    # („Freunde einladen“ öffnet in Java das Pausenmenü; das kann in Bedrock kein Fenster, darum steht links, wie es geht)
    b.knob("allein", x, 196, w, 17, key=f"{LOBBY}.alone", wide=170)
    return b


# ------------------------------------------------------------------------------------------------------------ Die Gruppe
ROWS, ROW, LIST, COLUMN = 8, 21, 36, 180


def group(ctx) -> Board:
    """Links die Mitglieder mit Stufe und Leben (oder Einladungen an mich), rechts die Mitspieler zum Einladen – oder das angeklickte Mitglied und was man mit ihm tun kann."""
    ground = Image.new("RGBA", (400, 246))
    ground.paste(nine(sprite(ctx, "panel"), (400, 246), 10), (0, 0))
    slope(ground, (10, 10, 380, 50), GOLD, .10, 0)
    slope(ground, (10, 166, 380, 70), (0, 0, 0), 0, .22)
    slope(ground, (200, 36, 1, 87), DARK_GOLD, 0, 1)
    slope(ground, (200, 123, 1, 107), DARK_GOLD, 1, 0)
    ImageDraw.Draw(ground).rectangle((199, 122, 201, 124), fill=PALE)
    b = Board("gruppe", "§w§h", ground, dark=True)
    b.said(f"{GROUP}.title", 100, 11, 200, color=GOLD, scale=1.25, align="center", shadow=True, lines=1)
    b.way(359, 7)
    left, right = 12, 208
    b.words("links", left, LIST - 10, COLUMN, color=MUTED, scale=.75, lines=1)
    b.words("rechts", right, LIST - 10, 130, color=MUTED, scale=.75, lines=1)
    b.words("allein", left, LIST + 2, COLUMN, color=MUTED, scale=.85, lines=14)
    card, lit = (nine(sprite(ctx, name), (COLUMN, ROW - 2), 3) for name in ("card", "card_hover"))
    Board.made.update({"gruppe_karte": card, "gruppe_karte_an": lit, f"gruppenglanz_{COLUMN}x{ROW - 2}": lit})
    rim = b.drawn("lebensrinne", COLUMN - 26, 4, lambda: nine(sprite(ctx, "inset"), (COLUMN - 26, 4), 1))
    for i in range(ROWS):
        y = LIST + i * ROW
        b.zone(f"wer{i}_tipp", left, y, COLUMN, ROW - 2, look="gruppenglanz", wide=170, layer=2)
        b.put(b.cell(f"wer{i}", left, y, COLUMN, ROW - 2, b.still(f"{HOME}/gruppe_karte", COLUMN, ROW - 2, layer=0, name="karte"), b.still(f"{HOME}/gruppe_karte_an", COLUMN, ROW - 2, layer=1, name="gewaehlt", rule=CHOSEN), b.art(13, 13, 3, 3, 3),
                     b.label(COLUMN - 60, x=20, y=3, color=TEXT, scale=.85, layer=3, shadow=True, lines=1), rule=FILLED, layer=3))
        b.words(f"stufe{i}", left + COLUMN - 44, y + 4, 40, color=GOLD, scale=.75, align="right", layer=6, lines=1)
        b.put(b.cell(f"leben{i}", left + 20, y + 13, COLUMN - 26, 4, b.still(rim, COLUMN - 26, 4, layer=1, name="rinne"), {"feld": {"type": "panel", "size": [COLUMN - 28, 2], "layer": 2, "controls": [{f"balken@{SPACE}.balken": {}}]}}, rule=FILLED, layer=6))
        # Einladungen an mich stehen an derselben Stelle: ein Text, dahinter Ja und Nein
        if i < 4:
            iy = LIST + i * 42
            b.put(b.cell(f"einladung{i}", left, iy, COLUMN, 39, b.still(b.drawn("einladungskarte", COLUMN, 39, lambda: nine(sprite(ctx, "card"), (COLUMN, 39), 3)), COLUMN, 39, layer=1, name="karte"), b.label(COLUMN - 12, x=6, y=6, color=TEXT, scale=.85, layer=2, lines=1), rule=FILLED, layer=4))
            b.knob(f"ja{i}", left + 4, iy + 19, 84, 16, key=f"{GROUP}.accept", layer=8)
            b.knob(f"nein{i}", left + 92, iy + 19, 84, 16, key=f"{GROUP}.decline", layer=8)
    # rechts: Mitspieler …
    b.words("niemand", right, LIST + 2, COLUMN, color=MUTED, scale=.85, lines=5)
    for i in range(ROWS):
        y = LIST + i * ROW
        b.put(b.cell(f"anderer{i}", right, y, COLUMN, ROW - 2, b.still(f"{HOME}/gruppe_karte", COLUMN, ROW - 2, layer=0, name="karte"), b.art(13, 13, 3, 3, 3), b.label(COLUMN - 86, x=20, y=6, color=TEXT, scale=.85, layer=3, shadow=True, lines=1), rule=FILLED, layer=3))
        b.words(f"anderer{i}_stufe", right + 84, y + 6, 30, color=GOLD, scale=.75, align="right", layer=6, lines=1)
        b.knob(f"holen{i}", right + COLUMN - 62, y + 2, 59, 15, key="kaw.group.invite.do", scale=.85)
        b.words(f"wartet{i}", right + COLUMN - 62, y + 6, 58, color=GOOD, scale=.75, align="right", layer=6, lines=1)
    # … oder ein Mitglied
    b.knob("zurueck_liste", right + COLUMN - 50, LIST - 15, 50, 13, key=f"{GROUP}.back", scale=.85)
    b.words("wo", right, LIST + 2, COLUMN, color=TEXT, scale=.85, lines=4)
    for i in range(5):
        b.put(b.cell(f"tun{i}", right, LIST + 44 + i * 22, COLUMN, 19, *b.knob_parts(right, LIST + 44 + i * 22, COLUMN, 19, picture=13, scale=.85), rule=FILLED, night=True, layer=6))
    # unten
    b.knob("anfuehrer", right, 212, 88, 18, key=f"{GROUP}.lead", wide=140)
    b.knob("entfernen", right + 92, 212, 88, 18, key=f"{GROUP}.kick", wide=140)
    for i in range(2):
        b.put(b.cell(f"mehr{i}", right, 193 + i * 20, COLUMN, 18, *b.knob_parts(right, 193 + i * 20, COLUMN, 18, picture=13, scale=.85), rule=FILLED, night=True, layer=7))
    b.knob("verlassen", left, 212, 76, 18, key=f"{GROUP}.leave", wide=150)
    b.knob("rede", left + 80, 212, COLUMN - 80, 18, key="kaw.group.chat.short", wide=150)
    b.notice(192)
    return b


__all__ = ["start", "lobby", "group", "CREAM", "light", "rule", "share"]
