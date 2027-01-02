"""Zauberkreis und Magietisch als gezeichnete Fenster (rp/ui/kaw_zauber.json und ihre Bilder), nach SpellWheelScreen und MagicTableScreen der Java-Mod und aus ihren
Bildern: eine Scheibe, auf der die sieben Zauber im Kreis liegen. Der Zauberkreis schwebt frei auf dem Bildschirm; in seiner Mitte steht, was der gewählte Zauber
kann, und unter der Maus der, auf den sie zeigt – wie in Java genügt es, ungefähr in seine Richtung zu zielen (`zones`). Beim Magietisch liegt in der Mitte der
Stab, rechts steht, was das Einschreiben bringt und kostet. Was die Felder zeigen, schicken magic/staff.js und magic/table.js (Liste: SPOTS)."""
import json
import math

from PIL import Image, ImageChops, ImageDraw, ImageFilter

from .common import MOD
from .hero_ui import FLAT, SIDE, WINDOW, box, buttons, corners, golden, mix, press, save, side_column

HOME = "textures/kaw/gui/zauber"
SPELLS = ["aether_bolt", "fire", "ice", "lightning", "nature", "earth", "water"]
#: Farbe jedes Zaubers (Spell.color): für den Ring und den Zeiger, wenn die Maus auf ihm steht
COLORS = [0xC79BFF, 0xFF6A1A, 0x9FE8FF, 0xFFE94A, 0x7FE05A, 0xC8A070, 0x4FD0F0]
#: Scheibe, Abstand der Fassungen von der Mitte, Breite der Fassungen (Punkte der Oberfläche, wie in Java)
DISC, RADIUS, SOCKET, AREA = 200, 74, 36, 52
#: So nah an der Mitte zählt die Richtung der Maus noch nicht; so viele Lichter laufen um den Rand (in so vielen Wellen), so lange braucht eines
DEAD, LIGHTS, WAVES, BREATH = 22, 21, 3, 3.2
#: In so vielen Schritten zeigt eine Fassung, wie lange ihr Zauber noch ruht
RESTS = 4
#: Knöpfe im Formular: 0 ist hier nicht zu sehen (nur als Liste), dann die sieben Zauber, dahinter einzelne: Kopfzeile, Mitte, Knopf, Fußzeile, Zurück
FIRST, SINGLE = 1, 8
#: Größe des Zauberkreises: die Scheibe in der Mitte, darunter drei Zeilen; Ort der Scheibe auf dem Fenster des Tisches
WHEEL, TABLE = (212, 250), (20, 23)
#: Kennzeichen der beiden Fenster: für die Wurzel (window_ui.pages) und für das Script (data/windows.js, PAGES)
MARKS = {"spells": "§t§0", "inscribe": "§t§1"}
PAGES = {MARKS["spells"]: "kaw_zauber.rad", MARKS["inscribe"]: "kaw_zauber.tisch"}
corner = {"anchor_from": "top_left", "anchor_to": "top_left"}


def spot(i: int, count=len(SPELLS)) -> tuple:
    a = i * 2 * math.pi / count
    return DISC / 2 + math.sin(a) * RADIUS, DISC / 2 - math.cos(a) * RADIUS


def zones(count=len(SPELLS)) -> list:
    """Je Zauber (oder Fähigkeit: boards_hero.py) die Rechtecke, die seinen Ausschnitt der Scheibe rings um die Fassung füllen: [[(links, oben, breit, hoch), …], …]."""
    step, n, turn = 4, DISC // 4, 2 * math.pi / count
    beside = lambda x, y, i: all(abs(x - a) >= AREA / 2 or abs(y - b) >= AREA / 2 for k, (a, b) in enumerate(spot(j, count) for j in range(count)) if k != i)
    own = [set() for _ in range(count)]
    for row in range(n):
        for col in range(n):
            x, y = (col + 0.5) * step, (row + 0.5) * step
            i = round(math.atan2(x - DISC / 2, DISC / 2 - y) % (2 * math.pi) / turn) % count
            if DEAD <= math.hypot(x - DISC / 2, y - DISC / 2) <= DISC / 2 and beside(x, y, i):
                own[i].add((row, col))
    out = []
    for i, cells in enumerate(own):
        a, b = spot(i, count)
        bare, found = {(row, col) for row, col in cells if abs((col + 0.5) * step - a) >= AREA / 2 or abs((row + 0.5) * step - b) >= AREA / 2}, []
        while len(found) < 6:
            best = (0, ())
            for row, col in cells:                                                    # was die Fassung oder ein früheres Rechteck schon deckt, zählt nicht mehr mit
                wide, high, gain = 99, 0, [0] * 99
                while (row + high, col) in cells:
                    run, new = 0, 0
                    while run < wide and (row + high, col + run) in cells:
                        new += (row + high, col + run) in bare
                        gain[run] += new
                        run += 1
                    wide, high = run, high + 1
                    best = max(best, *((gain[k], (row, col, k + 1, high)) for k in range(wide)))
            if best[0] < 6:
                break
            row, col, wide, high = best[1]
            bare -= {(row + j, col + k) for j in range(high) for k in range(wide)}
            found.append((col * step, row * step, wide * step, high * step))
        out.append(found)
    return out


def art(ctx) -> None:
    load = lambda path: Image.open(ctx.source(f"assets/{MOD}/textures/{path}.png")).convert("RGBA")
    parts = load("gui/spell_wheel/parts")
    twice = lambda image: image.resize((image.width * FLAT, image.height * FLAT), Image.NEAREST)
    cut = lambda x, y, w, h: twice(parts.crop((x, y, x + w, y + h)))

    def tinted(image, color, strength=1.0):
        solid = Image.new("RGBA", image.size, (*color, 0))
        solid.putalpha(image.getchannel("A").point(lambda v: round(v * strength)))
        return solid

    disc = twice(load("gui/spell_wheel/base").crop((0, 0, DISC, DISC)))
    for i, name in enumerate(SPELLS):
        x, y = (round(v * FLAT) for v in spot(i))
        socket, icon = cut(0, 0, SOCKET, SOCKET), twice(load(f"gui/sprites/spell/{name}"))
        disc.alpha_composite(socket, (x - socket.width // 2, y - socket.height // 2))
        disc.alpha_composite(icon, (x - icon.width // 2, y - icon.height // 2))
    save(ctx, "rad", disc, HOME)
    # die dunkle Mitte noch einmal für sich: Sie deckt den Text des gewählten Zaubers zu, solange die Maus auf einem anderen steht
    half, inner = DISC * FLAT // 2, 49 * FLAT
    middle = twice(load("gui/spell_wheel/base").crop((0, 0, DISC, DISC))).crop((half - inner, half - inner, half + inner, half + inner))
    mask = Image.new("L", (middle.width * 4, middle.height * 4))
    ImageDraw.Draw(mask).ellipse((4, 4, mask.width - 5, mask.height - 5), fill=255)
    solid = Image.new("RGBA", middle.size, (13, 10, 22, 255))                          # die Scheibe ist durchscheinend, diese Mitte nicht: Sonst schimmerte der Text darunter durch
    solid.alpha_composite(middle)
    solid.putalpha(mask.resize(middle.size, Image.LANCZOS))
    middle = solid
    save(ctx, "mitte", middle, HOME)

    size = AREA * FLAT
    ring = cut(136, 0, 40, 40)
    pip = [cut(210, 0, 5, 5), cut(204, 0, 5, 5)]
    # ein Schein rings um die Fassung, der das Bild in ihr frei lässt und vor dem Rand seines Feldes ausläuft
    inside, outside = 17 * FLAT, 25.5 * FLAT
    around = Image.new("L", (size, size))
    around.putdata([round(255 * max(0.0, 1 - (r - inside) / (outside - inside)) ** 1.5) if r >= inside else 0
                    for r in (math.hypot(x + 0.5 - size / 2, y + 0.5 - size / 2) for y in range(size) for x in range(size))])

    def round_mask(radius: float, value=255) -> Image.Image:
        """Eine Scheibe um die Mitte des Feldes, mit weichem Rand."""
        big = Image.new("L", (size * 4, size * 4))
        ImageDraw.Draw(big).ellipse([4 * (size / 2 - radius * FLAT), 4 * (size / 2 - radius * FLAT), 4 * (size / 2 + radius * FLAT) - 1, 4 * (size / 2 + radius * FLAT) - 1], fill=value)
        return big.resize((size, size), Image.LANCZOS)

    dark = lambda mask: Image.merge("RGBA", (*(Image.new("L", (size, size), c) for c in (14, 11, 23)), mask))
    # die silberne Fassung aus Java für alles, was der Stab noch nicht kann: nur ihr Ring, das Bild darin bleibt zu sehen
    silver = Image.new("RGBA", (size, size))
    silver.alpha_composite(cut(40, 0, SOCKET, SOCKET), ((size - SOCKET * FLAT) // 2,) * 2)
    silver.putalpha(ImageChops.multiply(silver.getchannel("A"), ImageChops.invert(round_mask(14.2))))

    def plus(image, x: int, y: int, arm: int, wide: int) -> None:
        pen = ImageDraw.Draw(image)
        for grow, fill in ((2 if arm > 6 else 1, (16, 44, 20, 255)), (0, (186, 255, 166, 255))):
            for a, b in ((arm, wide), (wide, arm)):
                pen.rectangle((x - a - grow, y - b - grow, x + a - 1 + grow, y + b - 1 + grow), fill=fill)

    def state(color=None, level=0, more=False, locked=False, rest=0) -> Image.Image:
        """Eine Fassung: Schein in dieser Farbe, Stufe, `more` = hier geht noch eine Stufe, `locked` = kann der Stab nicht, `rest` = wie viel Ruhezeit noch bleibt."""
        image = Image.new("RGBA", (size, size))
        put = lambda piece, x, y: image.alpha_composite(piece, (round(size / 2 + x * FLAT), round(size / 2 + y * FLAT)))
        if locked:
            image.alpha_composite(dark(round_mask(14.6, 120 if more else 200)))
            image.alpha_composite(silver)
            if more:
                plus(image, size // 2, size // 2, 6 * FLAT, FLAT + 1)
            else:
                put(cut(192, 0, 10, 12), -5, -6)
        if rest:                                                                     # wie in Java von unten her verdunkelt
            mask, high = round_mask(13.6, 175), round(size / 2 + (12 - 24 * rest / RESTS) * FLAT)
            mask.paste(0, (0, 0, size, high))
            image.alpha_composite(dark(mask))
        if color:
            glow = Image.new("RGBA", (size, size), (*color, 0))
            glow.putalpha(around.point(lambda v: v * 4 // 5))
            image.alpha_composite(glow)
            put(tinted(ring, mix(color, (255, 255, 255), 0.35)), -20, -20)
        if not locked:
            for k in range(3):
                put(pip[k < level], -8 + k * 6, 13)
            if more:                                                                 # der nächste Punkt: ein Plus
                plus(image, round(size / 2 + (-8 + level * 6 + 2.5) * FLAT), round(size / 2 + 15.5 * FLAT), 3 * FLAT, FLAT // 2)
        return image

    gold, green = (246, 220, 150), (120, 232, 120)
    save(ctx, "z", state(locked=True), HOME)                                         # noch nicht gelernt
    for level in (1, 2, 3):
        for rest in range(RESTS + 1):
            tail = f"{level}_{rest}" if rest else level
            save(ctx, f"s{tail}", state(level=level, rest=rest), HOME)                # gelernt
            save(ctx, f"w{tail}", state(gold, level, rest=rest), HOME)                # gewählt
    for level in (0, 1, 2):
        save(ctx, f"n{level}", state(None, level, more=True, locked=not level), HOME)          # lässt sich einschreiben
        save(ctx, f"a{level}", state(green, level, more=True), HOME)                   # und ist gerade ausgesucht
    # weiß, damit das Fenster beides in der Farbe des Zaubers färben kann: der Ring unter der Maus, der Zeiger am Rand der Mitte, die Lichter am Rand
    hover = Image.new("RGBA", (size, size), (255, 255, 255, 0))
    hover.putalpha(around.point(lambda v: v * 3 // 4))
    piece = tinted(ring, (255, 255, 255))
    hover.alpha_composite(piece, ((size - piece.width) // 2, (size - piece.height) // 2))
    save(ctx, "drauf", hover, HOME)
    point = Image.new("RGBA", (14 * FLAT, 14 * FLAT), (255, 255, 255, 0))
    middle_of = point.width / 2
    point.putalpha(Image.frombytes("L", point.size, bytes(min(255, round(255 * (max(0.0, 1 - r / (2.2 * FLAT)) ** 0.5 + 0.55 * max(0.0, 1 - r / middle_of) ** 2)))
                                                          for r in (math.hypot(x + 0.5 - middle_of, y + 0.5 - middle_of) for y in range(point.height) for x in range(point.width)))))
    save(ctx, "licht", point, HOME)
    save(ctx, "nacht", Image.new("RGBA", (4, 4), (10, 4, 22, 104)), HOME)

    # der Tisch: links die Scheibe auf dunklem Tuch, rechts die Spalte wie beim Talentbaum
    base, pen = golden()
    side = SIDE[0] * FLAT - 3
    pen.rectangle((6, 6, side - 2, WINDOW[1] * FLAT - 7), fill=(25, 19, 40))
    cx, cy = (TABLE[0] + DISC / 2) * FLAT, (TABLE[1] + DISC / 2) * FLAT
    light = Image.new("L", (side // 4, WINDOW[1] * FLAT // 4))
    ImageDraw.Draw(light).ellipse((cx / 4 - 56, cy / 4 - 56, cx / 4 + 56, cy / 4 + 56), fill=120)
    light = light.filter(ImageFilter.GaussianBlur(10)).resize((side, WINDOW[1] * FLAT), Image.BICUBIC)
    base.paste(Image.new("RGB", light.size, (104, 72, 168)), (0, 0), light.point(lambda v: v // 2))
    pen = ImageDraw.Draw(base)
    side_column(pen)
    corners(pen)
    full = base.convert("RGBA")
    full.alpha_composite(disc, (TABLE[0] * FLAT, TABLE[1] * FLAT))
    save(ctx, "tisch", full.convert("RGB"), HOME)
    for name, image in buttons(145, 18).items():
        save(ctx, f"{name.replace('knopf', 'knopf_breit')}", image, "textures/kaw/gui/fenster")


def screen() -> dict:
    text = lambda wide, **more: {"text@kaw_gitter.knopftext": {"size": [wide, "default"], "text_alignment": "center", **more}}
    panel = {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons"}
    share = lambda color: [round(c / 255, 3) for c in color]
    round_the_middle = lambda i, r, wide: (DISC / 2 + math.sin(i) * r - wide / 2, DISC / 2 - math.cos(i) * r - wide / 2)
    wheel_x, wheel_y = (WHEEL[0] - DISC) // 2, (WHEEL[1] - DISC) // 2

    def field(i: int, left: int, top: int, area, cell: str, **more) -> dict:
        """Ein Feld für den Zauber i an dieser Stelle der Scheibe; was unter der Maus erscheint, liegt relativ zu seiner Ecke."""
        x, y, wide, high = area
        color, (sx, sy) = [COLORS[i] >> shift & 255 for shift in (16, 8, 0)], spot(i)
        at = lambda point: [round(point[0] - x, 1), round(point[1] - y, 1)]
        return {cell: {"collection_index": FIRST + i, "offset": [left + x, top + y], "$t": [wide, high], "$ring": at((sx - AREA / 2, sy - AREA / 2)),
                            "$punkt": at(round_the_middle(i * 2 * math.pi / len(SPELLS), 52, 14)), "$mitte": at((DISC / 2 - 49, DISC / 2 - 49)),
                            "$farbe": share(mix(color, (255, 255, 255), 0.35)), "$rein": share(color), **more}}

    def gems(left: int, top: int, cell: str) -> list:
        out = []
        for i, name in enumerate(SPELLS):
            x, y = (round(v) - AREA // 2 for v in spot(i))
            out.append(field(i, left, top, (x, y, AREA, AREA), f"zauber_{name}@kaw_zauber.{cell}", **{"$weg": [SIDE[0] - x - left, SIDE[1] - y - top]}, **(press(i + 1) if cell == "feld" else {})))
        return out

    # die Lichter am Rand der Scheibe: Drei Wellen laufen reihum
    lights, moves = [], {
        "heller": {"anim_type": "alpha", "easing": "in_out_sine", "duration": BREATH / 2, "from": 0.18, "to": 0.95, "next": "@kaw_zauber.dunkler"},
        "dunkler": {"anim_type": "alpha", "easing": "in_out_sine", "duration": BREATH / 2, "from": 0.95, "to": 0.18, "next": "@kaw_zauber.heller"},
        "daemmert": {"anim_type": "alpha", "easing": "out_quad", "duration": 0.16, "from": 0.0, "to": 1.0}}
    row = LIGHTS // WAVES
    for k in range(row):
        moves[f"wartet_{k}"] = {"anim_type": "alpha", "easing": "linear", "duration": round(0.01 + BREATH * k / row, 3), "from": 0.18, "to": 0.18, "next": "@kaw_zauber.heller"}
    for i in range(LIGHTS):
        x, y = round_the_middle((i + 0.5) * 2 * math.pi / LIGHTS, 91.5, 11)
        lights.append({f"licht_{i}@kaw_gitter.bild": {"size": [11, 11], "offset": [round(wheel_x + x, 1), round(wheel_y + y, 1)], "texture": f"{HOME}/licht", "color": share((196, 154, 255)),
                                                     "alpha": f"@kaw_zauber.wartet_{i % row}", "layer": 2}})

    state = {"stand@kaw_gitter.knopfbild": {"size": ["100%", "100%"], "layer": 1}}

    def under(ring, *more) -> dict:
        """Was unter der Maus erscheint: der Ring um die Fassung in der Farbe des Zaubers und die Auskunft dazu."""
        return {"hover": {"type": "panel", "size": ["100%", "100%"], "controls": [
            {"ring@kaw_gitter.bild": {"size": [AREA, AREA], "offset": "$ring", "texture": f"{HOME}/drauf", "color": ring, "layer": 5}}, *more]}}
    # im Zauberkreis: in der Mitte, und an ihrem Rand ein Licht, das dorthin zeigt
    inside = lambda color: ({"mitte@kaw_zauber.mitte": {}}, {"punkt@kaw_gitter.bild": {"size": [14, 14], "offset": "$punkt", "texture": f"{HOME}/licht", "color": color, "layer": 44}})
    pale = share((176, 164, 200))
    keys = lambda known, locked, **more: [{"an@kaw_gitter.taste": {"layer": 2, **more, "controls": [under("$farbe", *known)]}}, {"zu@kaw_gitter.schautaste": {"layer": 2, **more, "controls": [under(pale, *locked)]}}]
    beside = [{"tafel@kaw_gitter.tafel": {}}]                                               # am Tisch: in der Spalte rechts
    return {
        "namespace": "kaw_zauber", **moves,
        # die Auskunft in der Mitte der Scheibe
        "mitte": {"type": "image", "keep_ratio": False, "texture": f"{HOME}/mitte", "size": [98, 98], "layer": 40, **corner, "offset": "$mitte",
                  "controls": [text(84, font_scale_factor=0.8)]},
        "feld": {"type": "panel", "size": "$t", **corner, "controls": [state, *keys(inside("$rein"), inside(pale))]},
        # sein Ausschnitt der Scheibe; mit Pfeiltasten und Controller springt man von Fassung zu Fassung, nicht hierher
        "weite": {"type": "panel", "size": "$t", **corner, "controls": keys(inside("$rein"), inside(pale), focus_enabled=False)},
        "stein": {"type": "panel", "size": "$t", **corner, "controls": [state, *keys(beside, beside)]},
        # die Mitte der Scheibe liegt in der Mitte des Bildschirms: Dort steht die Maus, wenn das Fenster aufgeht
        "rad": {"type": "panel", "size": list(WHEEL), "controls": [
            {"nacht@kaw_gitter.bild": {"size": [3000, 2000], "anchor_from": "center", "anchor_to": "center", "texture": f"{HOME}/nacht", "alpha": "@kaw_zauber.daemmert", "layer": 0}},
            {"grund@kaw_gitter.bild": {"size": [DISC, DISC], "offset": [wheel_x, wheel_y], "texture": f"{HOME}/rad", "layer": 1}},
            *lights,
            {"ecke": {"type": "panel", "size": [WHEEL[0], DISC], "layer": 24, "controls": [{"schliessen@kaw_gitter.schliessen": {}}]}},
            {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
            {"text@kaw_gitter.auskunft": {"size": [84, "default"], "text_alignment": "center", "font_scale_factor": 0.8, "anchor_from": "center", "anchor_to": "center", "layer": 3}},
            {"zauber": {**panel, "layer": 4, "controls": [
                *(field(i, wheel_x, wheel_y, area, f"weite_{name}_{k}@kaw_zauber.weite") for (i, name), areas in zip(enumerate(SPELLS), zones()) for k, area in enumerate(areas)),
                *gems(wheel_x, wheel_y, "feld"),
                {"fuss@kaw_gitter.zeile": {"collection_index": SINGLE, "offset": [0, wheel_y + DISC + 1], "size": [WHEEL[0], 24],
                                           "controls": [text("100%", shadow=True, font_scale_factor=0.8, **corner)]}}]}}]},
        "tisch": {"type": "panel", "size": list(WINDOW), "controls": [
            {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/tisch", "layer": 0}},
            {"kopf@kaw_gitter.kopf": {"layer": 24}},
            {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
            {"text@kaw_gitter.auskunft": {"offset": [247, 57], "layer": 3}},
            {"zauber": {**panel, "layer": 4, "controls": [
                *gems(*TABLE, "stein"),
                {"stand@kaw_gitter.zeile": {"collection_index": SINGLE, "offset": [247, 29], "size": [145, 22]}},
                {"stab@kaw_gitter.knopfbild": {"collection_index": SINGLE + 1, "size": [64, 64], "offset": [TABLE[0] + DISC // 2 - 32, TABLE[1] + DISC // 2 - 32], "layer": 1}},
                {"tun@kaw_gitter.druckknopf": {"collection_index": SINGLE + 2, "offset": [247, 218], "size": [145, 18], "$knopf": "textures/kaw/gui/fenster/knopf_breit",
                                               "$knopf_an": "textures/kaw/gui/fenster/knopf_breit_an"}},
                {"hinweis@kaw_gitter.zeile": {"collection_index": SINGLE + 3, "offset": [247, 217], "size": [145, 24]}}]}}]},
    }


def build(ctx) -> None:
    art(ctx)
    ctx.write("rp", "ui/kaw_zauber.json", screen())


#: Für das Script: welcher Knopf wo sitzt, und die Bilder der Zustände
SPOTS = (f"/** Zauberkreis und Magietisch (tools/kaw/spell_ui.py): Knopf des ersten Zaubers; einzelne: Kopf- oder Fußzeile, Stab, „Einschreiben“, Hinweis. */\n"
         f"export const FIRST_SPELL = {FIRST}, SPELL_LINES = {SINGLE};\n")
