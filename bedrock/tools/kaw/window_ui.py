"""Die übrigen gezeichneten Fenster – Hauptmenü mit Kacheln, Listen, Lesefenster, die Frage nach der Größe – und die Wurzel, an der alle hängen
(rp/ui/kaw_fenster.json): Zu jedem Formular entsteht nur die eine Seite, deren Kennzeichen am Anfang seines Titels steht. An allen anderen Formularen hängen
vier leere Bausteine, sonst nichts.

Jede Seite gibt es in drei Größen (`SIZES`): einmal, anderthalbmal und doppelt so groß. Kein Bildschirm verrät einem Paket, wie groß seine Oberfläche ist;
darum fragt hero/look.js einmal danach."""
import json
import math
import re

from PIL import Image, ImageDraw, ImageOps

from .common import BEDROCK, MOD
from . import board_ui, cards_ui, compass_ui, cook_ui, drawings, lock_ui, paper_ui, sheet_ui, sky_ui, spell_ui, wheel_ui
from .hero_ui import FLAT, QUIT, SHOULDER, SIDE, WINDOW, corners, golden, mix, save, shortcut, side_column
from .town import RETIRED
from .worn_ui import WIDE, slot
from . import book_ui, feats_ui, riddle_ui, tarot_ui

HOME, TREE = "textures/kaw/gui/fenster", "textures/kaw/gui/baum"
VEIL = "§b§a§u"
#: Name -> (Endung der Namensräume, Zeichen im Kennzeichen, Vergrößerung)
SIZES = {"normal": ("", "§1", 1), "big": ("_gross", "§2", 1.5), "huge": ("_riesig", "§3", 2)}
#: Kacheln des Hauptmenüs: Spalten, Reihen, linke obere Ecke, Abstand, Größe
COLUMNS, ROWS, START, STEP, TILE = 4, 4, (5, 5), (59, 59), (57, 48)
ROW_NAMES = ["hero", "story", "realm", "more"]
FIRST_TILE = 1
#: Die Leiste unten in Listen, Texten, Briefen und Rastern: wo sie anfängt, Höhe und Breite ihres Knopfs. Links steht immer „Zurück“ (oder „Schließen“), daneben
#: wird geblättert. Das sind die ersten vier Knöpfe jedes solchen Formulars; ihr Text beginnt mit §0 und dem Zeichen ihres Platzes.
BAR, BAR_KNOB = 217, (108, 22)
BAR_SIGNS = {"back": "§0§a", "before": "§0§b", "after": "§0§c", "where": "§0§d"}
#: Raster für Bilder: Spalten, Reihen, linke obere Ecke, Abstand; davor die Leiste und eine Aktion
ICONS, CORNER, PITCH, FIRST_ICON = (9, 8), (5, 5), 26, 5
#: Eine Landkarte steht im Knopf nach der Leiste (ihr Text beginnt mit §0§m, damit sie keine Reihe wird)
CHART = 4
#: Ebenso eine Bauzeichnung (drawings.py): so hoch ist ihr Bogen – etwas niedriger, damit darunter mehr Text steht
BOARD, SHEET = (228, 146), (228, 134)
#: Eigene Baupläne: zwei Blätter aus Bildzeichen (planart.js: je 26 mal 34 Felder, ein Feld vier Punkte groß) – ihre linken oberen Ecken auf dem Bogen und ihre Größe
PANELS, PANEL, BLUEPRINT = ((6, 5), (118, 5)), (104, 136), "§n§9"
#: Knöpfe unter einem Brief, rechts neben „Zurück“: Größe, Zahl
FOOT, FEET = (134, 22), 2
#: Rahmen für das Bild eines Briefs
PICTURE = 66


def grid_spot(i: int) -> tuple:
    return CORNER[0] + i % ICONS[0] * PITCH + 1, CORNER[1] + i // ICONS[0] * PITCH + 1




def art(ctx) -> None:
    wide, high = WINDOW
    base, pen = golden()
    pen.rectangle((6, 6, SIDE[0] * FLAT - 5, high * FLAT - 7), fill=(20, 16, 32))
    side = SIDE[0] * FLAT - 3
    pen.rectangle((side, 6, wide * FLAT - 7, high * FLAT - 7), fill=(24, 19, 38))
    pen.rectangle((side, 6, wide * FLAT - 7, 28 * FLAT), fill=(34, 26, 50))
    pen.line((side - 1, 6, side - 1, high * FLAT - 7), fill=(120, 88, 38))
    pen.line((side, 28 * FLAT, wide * FLAT - 7, 28 * FLAT), fill=(120, 88, 38))
    pen.rectangle((6, (BAR - 3) * FLAT, side - 3, high * FLAT - 7), fill=(30, 23, 46))   # unten die Leiste: Zurück und Blättern
    pen.line((6, (BAR - 3) * FLAT, side - 3, (BAR - 3) * FLAT), fill=(120, 88, 38))
    corners(pen)
    save(ctx, "liste", base, HOME)
    base, pen = golden()
    pen.rectangle((6, 6, wide * FLAT - 7, high * FLAT - 7), fill=(22, 17, 35))
    pen.rectangle((6, 6, wide * FLAT - 7, 24 * FLAT), fill=(34, 26, 50))
    pen.line((6, 24 * FLAT, wide * FLAT - 7, 24 * FLAT), fill=(120, 88, 38))
    corners(pen)
    save(ctx, "lesen", base, HOME)
    pen.rectangle((6, (BAR - 3) * FLAT, wide * FLAT - 7, high * FLAT - 7), fill=(30, 23, 46))   # Text über die ganze Breite, darunter die Leiste
    pen.line((6, (BAR - 3) * FLAT, wide * FLAT - 7, (BAR - 3) * FLAT), fill=(120, 88, 38))
    corners(pen)
    save(ctx, "brief", base, HOME)
    base, pen = golden()                                                          # Raster: Fächer wie in einer Truhe
    pen.rectangle((6, 6, SIDE[0] * FLAT - 5, high * FLAT - 7), fill=(20, 16, 32))
    pen.rectangle((side, 6, wide * FLAT - 7, high * FLAT - 7), fill=(24, 19, 38))
    pen.rectangle((side, 6, wide * FLAT - 7, 28 * FLAT), fill=(34, 26, 50))
    pen.line((side - 1, 6, side - 1, high * FLAT - 7), fill=(120, 88, 38))
    pen.line((side, 28 * FLAT, wide * FLAT - 7, 28 * FLAT), fill=(120, 88, 38))
    for i in range(ICONS[0] * ICONS[1]):
        x, y = grid_spot(i)
        slot(pen, x, y, PITCH - 2, dark=True)
    pen.rectangle((6, (BAR - 3) * FLAT, side - 3, high * FLAT - 7), fill=(30, 23, 46))
    pen.line((6, (BAR - 3) * FLAT, side - 3, (BAR - 3) * FLAT), fill=(120, 88, 38))
    corners(pen)
    save(ctx, "raster", base, HOME)
    base, pen = golden()
    pen.rectangle((6, 6, SIDE[0] * FLAT - 5, high * FLAT - 7), fill=(20, 16, 32))
    side_column(pen)
    for row in range(ROWS):
        y = (START[1] + row * STEP[1]) * FLAT
        pen.rectangle((8, y + 1, SIDE[0] * FLAT - 8, y + (STEP[1] - 1) * FLAT), fill=(27, 21, 42))
    corners(pen)
    save(ctx, "menue", base, HOME)
    for name, fill, line in (("kachel", (40, 32, 60), (78, 64, 110)), ("kachel_an", (68, 54, 100), (242, 193, 78))):
        image = Image.new("RGBA", (TILE[0] * FLAT, TILE[1] * FLAT))
        pen = ImageDraw.Draw(image)
        pen.rounded_rectangle((0, 0, image.width - 1, image.height - 1), radius=5, fill=(10, 8, 16))
        pen.rounded_rectangle((1, 1, image.width - 2, image.height - 2), radius=4, fill=fill, outline=line, width=1 if name == "kachel" else 2)
        pen.line((6, 3, image.width - 7, 3), fill=mix(fill, (255, 255, 255), 0.18))
        save(ctx, name, image, HOME)
    for name, fill, line in (("reihe", (38, 31, 58), (86, 70, 118)), ("reihe_an", (66, 53, 98), (242, 193, 78))):
        image = Image.new("RGB", (228 * FLAT, 26 * FLAT), fill)
        pen = ImageDraw.Draw(image)
        pen.rectangle((0, 0, image.width - 1, 1), fill=mix(fill, (255, 255, 255), 0.14) if name == "reihe" else line)
        pen.rectangle((0, image.height - 2, image.width - 1, image.height - 1), fill=mix(fill, (0, 0, 0), 0.4) if name == "reihe" else line)
        pen.rectangle((0, 0, 3, image.height - 1), fill=line)
        save(ctx, name, image, HOME)
    for name, size, fill, line in (("fuss", FOOT, (44, 36, 66), (98, 80, 134)), ("fuss_an", FOOT, (72, 58, 106), (242, 193, 78)),
                                   ("leiste", BAR_KNOB, (44, 36, 66), (98, 80, 134)), ("leiste_an", BAR_KNOB, (72, 58, 106), (242, 193, 78))):
        image = Image.new("RGBA", (size[0] * FLAT, size[1] * FLAT))
        pen = ImageDraw.Draw(image)
        pen.rounded_rectangle((0, 0, image.width - 1, image.height - 1), radius=5, fill=(10, 8, 16))
        pen.rounded_rectangle((1, 1, image.width - 2, image.height - 2), radius=4, fill=fill, outline=line, width=2)
        pen.line((6, 4, image.width - 7, 4), fill=mix(fill, (255, 255, 255), 0.18))
        save(ctx, name, image, HOME)
    save(ctx, "strich", Image.new("RGB", (8, 2), (104, 82, 52)), HOME)
    for name, size, fill in (("landkarte", BOARD, (122, 95, 60)), ("bauplan", SHEET, (238, 225, 192))):     # der Grund einer Landkarte, der Bogen einer Bauzeichnung: gerahmt wie ein Bild
        board = Image.new("RGB", (size[0] * FLAT, size[1] * FLAT), fill)
        pen = ImageDraw.Draw(board)
        if name == "bauplan":                                                         # Zeichenpapier mit Linien im Abstand von zwölf Punkten, jede vierte kräftiger
            for step, tone in ((24, (230, 215, 179)), (96, (219, 201, 160))):
                for x in range(board.width // 2 % step, board.width, step):
                    pen.line((x, 0, x, board.height), fill=tone)
                for y in range(board.height // 2 % step, board.height, step):
                    pen.line((0, y, board.width, y), fill=tone)
        for i, color in enumerate(((20, 14, 10), (150, 108, 48), (92, 62, 26), (46, 32, 18))):
            pen.rectangle((i, i, board.width - 1 - i, board.height - 1 - i), outline=color)
        save(ctx, name, board, HOME)
    # Blaupausen-Papier für eigene Baupläne (scripts/town/planart.js): der Bogen, und was über den Bildzeichen liegt – der Rahmen und die Ränder der beiden Blätter
    blue, over = Image.new("RGB", (BOARD[0] * FLAT, BOARD[1] * FLAT), (0x1D, 0x3A, 0x66)), Image.new("RGBA", (BOARD[0] * FLAT, BOARD[1] * FLAT))
    for board in (blue, over):
        pen = ImageDraw.Draw(board)
        for i, color in enumerate(((20, 14, 10), (150, 108, 48), (92, 62, 26), (46, 32, 18))):
            pen.rectangle((i, i, board.width - 1 - i, board.height - 1 - i), outline=color)
        for left, top in PANELS:
            pen.rectangle((left * FLAT - 2, top * FLAT - 2, (left + PANEL[0]) * FLAT + 1, (top + PANEL[1]) * FLAT + 1), outline=(0x9D, 0xBB, 0xE4), width=2)
    save(ctx, "blaupause", blue, HOME)
    save(ctx, "blaupause_rand", over, HOME)
    hung = Image.new("RGB", (PICTURE * FLAT, PICTURE * FLAT), (30, 23, 46))
    pen = ImageDraw.Draw(hung)
    for i, color in enumerate(((10, 8, 16), (224, 176, 74), (150, 104, 36), (14, 11, 22))):
        pen.rectangle((i, i, hung.width - 1 - i, hung.height - 1 - i), outline=color)
    save(ctx, "bildrahmen", hung, HOME)
    # Formulare zum Ausfüllen (Namen, Regler) malt weiter Minecraft, aber auf unserem Grund: gerahmt wird es in neun Teilen, denn seine Größe wechselt
    base, pen = golden(160, 120)
    pen.rectangle((6, 6, 160 * FLAT - 7, 120 * FLAT - 7), fill=(22, 17, 35))
    pen.rectangle((6, 6, 160 * FLAT - 7, 21 * FLAT), fill=(34, 26, 50))
    pen.line((6, 21 * FLAT, 160 * FLAT - 7, 21 * FLAT), fill=(120, 88, 38))
    save(ctx, "formular", base.resize((160, 120), Image.BOX), HOME)
    ctx.write("rp", f"{HOME}/formular.json", {"nineslice_size": [4, 23, 4, 4], "base_size": [160, 120]})
    for name, (_, _, times) in SIZES.items():                                     # so groß wären die größeren Fenster: ein Rahmen zum Vergleich
        if times == 1:
            continue
        big = Image.new("RGBA", (round(wide * times), round(high * times)))
        pen, tone = ImageDraw.Draw(big), LINES[name]
        for i, color in enumerate((mix(tone, (0, 0, 0), 0.7), tone, tone, mix(tone, (0, 0, 0), 0.4))):
            pen.rectangle((i, i, big.width - 1 - i, big.height - 1 - i), outline=(*color, 255))
        for x in (0, big.width - 16):
            for y in (0, big.height - 16):
                pen.rectangle((x, y, x + 15, y + 15), fill=(*tone, 255), outline=(20, 14, 26, 255))
        save(ctx, f"rahmen_{name}", big, HOME)
    for name in (*SIZES, "plain"):                                                # die Zeichen auf den Kacheln der Frage: ein Bildschirm mit einem Fenster darin
        image = Image.new("RGBA", (40, 40))
        pen = ImageDraw.Draw(image)
        pen.rounded_rectangle((0, 3, 39, 32), radius=3, fill=(12, 10, 20), outline=(150, 140, 176))
        pen.rectangle((14, 33, 25, 36), fill=(150, 140, 176))
        if name == "plain":
            pen.rectangle((10, 6, 29, 29), fill=(198, 198, 198), outline=(90, 90, 90))
            for y in (9, 14, 19, 24):
                pen.rectangle((13, y, 26, y + 2), fill=(110, 110, 110))
        else:
            half = {"normal": 7, "big": 11, "huge": 16}[name]
            tall = round(half * 0.72)
            pen.rectangle((20 - half, 18 - tall, 19 + half, 17 + tall), fill=(74, 58, 108), outline=(242, 193, 78))
        save(ctx, f"wahl_{name}", image, HOME)


def signs(ctx) -> None:
    """Zeichen für Einstellungen, Leiste und Reihen: Schalter an und aus, weiter, gewählt, ein Zahnrad, die Steuerung, Schließen, ein Punkt vor Reihen ohne Bild.
    Vierfach gemalt, dann verkleinert."""
    night, light = (20, 14, 26, 255), (236, 226, 200, 255)

    def drawing(paint) -> Image.Image:
        image = Image.new("RGBA", (160, 160))
        paint(ImageDraw.Draw(image))
        return image.resize((40, 40), Image.LANCZOS)

    def switch(on: bool):
        def paint(pen):
            pen.rounded_rectangle((4, 36, 155, 123), radius=43, fill=night)
            pen.rounded_rectangle((14, 46, 145, 113), radius=33, fill=(58, 176, 74, 255) if on else (86, 78, 112, 255))
            x = 111 if on else 48
            pen.ellipse((x - 27, 53, x + 27, 107), fill=light)
        return paint

    def onward(pen):
        for grow, color in ((9, night), (0, (242, 193, 78, 255))):
            pen.polygon([(52 - grow, 24 - 2 * grow), (120 + 1.6 * grow, 80), (52 - grow, 136 + 2 * grow)], fill=color)

    def chosen(pen):
        for wide, color in ((38, night), (20, (58, 200, 84, 255))):
            pen.line([(30, 84), (66, 120), (132, 42)], fill=color, width=wide, joint="curve")
            for x, y in ((30, 84), (132, 42)):
                pen.ellipse((x - wide / 2, y - wide / 2, x + wide / 2, y + wide / 2), fill=color)

    def bullet(pen):
        for grow, color in ((9, night), (0, (214, 164, 72, 255))):
            pen.polygon([(80, 44 - grow * 1.4), (116 + grow * 1.4, 80), (80, 116 + grow * 1.4), (44 - grow * 1.4, 80)], fill=color)
        pen.polygon([(80, 58), (102, 80), (80, 80), (58, 80)], fill=(244, 214, 138, 255))

    def shut(pen):
        for wide, color in ((40, night), (22, (232, 104, 84, 255))):
            for line in ([(40, 40), (120, 120)], [(120, 40), (40, 120)]):
                pen.line(line, fill=color, width=wide)
                for x, y in line:
                    pen.ellipse((x - wide / 2, y - wide / 2, x + wide / 2, y + wide / 2), fill=color)

    def wheel(pen):
        for grow, color in ((8, night), (0, (206, 206, 226, 255))):
            for i in range(8):
                a = i * math.pi / 4
                x, y, side = math.cos(a), math.sin(a), 15 + grow
                pen.polygon([(80 + x * r - y * s, 80 + y * r + x * s) for r, s in ((30, -side), (70 + grow, -side * 0.72), (70 + grow, side * 0.72), (30, side))], fill=color)
            pen.ellipse((30 - grow, 30 - grow, 130 + grow, 130 + grow), fill=color)
        pen.ellipse((56, 56, 104, 104), fill=night)

    def pad(pen):
        for grow, color in ((8, night), (0, (206, 206, 226, 255))):
            pen.rounded_rectangle((14 - grow, 44 - grow, 146 + grow, 104 + grow), radius=30 + grow, fill=color)
            for x in (38, 122):
                pen.ellipse((x - 25 - grow, 62 - grow, x + 25 + grow, 126 + grow), fill=color)
        pen.rectangle((30, 68, 62, 78), fill=night)
        pen.rectangle((41, 57, 51, 89), fill=night)
        for x, y, color in ((114, 60, (58, 176, 74, 255)), (128, 74, (214, 70, 70, 255)), (100, 74, (86, 130, 230, 255)), (114, 88, (242, 193, 78, 255))):
            pen.ellipse((x - 8, y - 8, x + 8, y + 8), fill=color)

    for name, paint in {"schalter_an": switch(True), "schalter_aus": switch(False), "weiter": onward, "gewaehlt": chosen, "zahnrad": wheel, "steuerung": pad, "rechts": onward, "schluss": shut, "punkt": bullet}.items():
        save(ctx, name, drawing(paint), HOME)
    save(ctx, "links", ImageOps.mirror(drawing(onward)), HOME)
    # die Gewässer im Fischbuch: ihre kleinen Bilder von den Lesezeichen des Java-Buchs (FishBookScreen: je 12 Punkte, alle 14 eines)
    marks = Image.open(ctx.source(f"assets/{MOD}/textures/gui/fishing/book.png")).convert("RGBA")
    for i, name in enumerate(("rivers", "sea", "deep", "caves", "nether", "end", "fae", "shadow", "abyss", "legends")):
        save(ctx, f"wasser_{name}", marks.crop((320 + i * 14, 70, 332 + i * 14, 82)), HOME)


#: Farbe der Vergleichsrahmen
LINES = {"big": (242, 193, 78), "huge": (232, 84, 70)}


#: Rollfeld wie in Mojangs Formularen
SCROLL = {"$show_background": False, "$scroll_size": [5, "100% - 4px"], "$scrolling_pane_size": ["100% - 4px", "100% - 2px"], "$scrolling_pane_offset": [2, 0], "$scroll_bar_right_padding_size": [0, 0]}


def bar() -> dict:
    """Unten links in jeder Liste, jedem Text, Brief und Raster, immer an derselben Stelle: Zurück (ist es das erste Fenster: Schließen; auch mit Q). Daneben
    blättern, wenn es mehrere Seiten sind. Ein Platz zeigt sich nur, wenn der Knopf seiner Nummer auch sein Zeichen trägt – sonst ist der eine gewöhnliche Reihe."""
    word = {"binding_name": "#form_button_text", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"}

    def picture(name: str, **more) -> dict:
        return {"type": "image", "keep_ratio": False, "texture": f"{HOME}/{name}", "size": ["100%", "100%"], "layer": 1, **more}

    def place(number: int, sign: str, x: int, wide: int, *controls, **keys) -> dict:
        return {sign: {
            "type": "panel", "size": [wide, BAR_KNOB[1]], "anchor_from": "top_left", "anchor_to": "top_left", "offset": [x, BAR], "collection_index": number,
            "bindings": [word, {"binding_type": "view", "binding_condition": "always", "source_property_name": f"(('%.6s' * #form_button_text) = '{BAR_SIGNS[sign]}')", "target_property_name": "#visible"}],
            "controls": [{"taste@kaw_gitter.leistentaste": {"controls": list(controls), **keys}}]}}

    turn = {"size": [16, 16], "layer": 2}
    return {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "controls": [
        place(0, "back", 6, BAR_KNOB[0], {"default": picture("leiste")}, {"hover": picture("leiste_an")},
              {"bild@kaw_gitter.knopfbild": {"size": [16, 16], "layer": 2, "anchor_from": "left_middle", "anchor_to": "left_middle", "offset": [5, 0]}},
              {"wort@kaw_gitter.knopftext": {"color": [1, 1, 1], "size": ["100% - 26px", "default"], "max_size": ["100% - 26px", 20], "layer": 2, "shadow": True, "anchor_from": "left_middle", "anchor_to": "left_middle", "offset": [24, 0]}},
              default_control="default", **QUIT),
        place(1, "before", 120, 22, {"hover": picture("reiter_drauf")}, {"zeichen": picture("links", **turn)}, **SHOULDER["left"]),
        place(2, "after", 212, 22, {"hover": picture("reiter_drauf")}, {"zeichen": picture("rechts", **turn)}, **SHOULDER["right"]),
        place(3, "where", 144, 66, {"hover": picture("reiter_drauf")}, {"wort@kaw_gitter.knopftext": {"color": [1, 1, 1], "size": ["100%", "default"], "layer": 2, "text_alignment": "center"}})]}


def menu_screen(stars: list) -> dict:
    cells, names = [], []
    for row, name in enumerate(ROW_NAMES):
        y = START[1] + row * STEP[1]
        names.append({f"reihe_{name}": {"type": "label", "text": f"kaw.hub.row.{name}", "color": [0.86, 0.78, 0.56], "font_scale_factor": 0.8, "layer": 1, "size": [200, 8],
                                        "anchor_from": "top_left", "anchor_to": "top_left", "offset": [START[0] + 2, y + 1]}})
        for column in range(COLUMNS):
            i = row * COLUMNS + column
            cells.append({f"kachel{i}@kaw_gitter.kachel": {"collection_index": FIRST_TILE + i, "$t": list(TILE), "offset": [START[0] + column * STEP[0], y + 9], **shortcut(i + 1)}})
    corner = {"anchor_from": "top_left", "anchor_to": "top_left"}
    frames = []
    for name, (_, _, times) in SIZES.items():
        if times == 1:
            continue
        wide, high = round(WINDOW[0] * times), round(WINDOW[1] * times)
        frames += [{f"rahmen_{name}": {"type": "image", "keep_ratio": False, "texture": f"{HOME}/rahmen_{name}", "size": [wide, high], "layer": 1}},
                   {f"name_{name}": {"type": "label", "text": f"kaw.hero.windows.{name}", "color": [round(c / 255, 2) for c in LINES[name]], "shadow": True, "layer": 2, "offset": [0, 12 - high // 2]}}]
    panel = {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons"}
    title = {"titel@kaw_gitter.titel": {"size": [350, 20], "offset": [12, 4], "layer": 3}}
    filled = [{"binding_name": "#form_button_text", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"},
              {"binding_type": "view", "binding_condition": "always", "source_property_name": "(not (#form_button_text = ''))", "target_property_name": "#visible"}]
    # Raster: je Fach ein Bild; was es ist, zeigt sich rechts, sobald die Maus darauf steht
    icons = []
    for i in range(ICONS[0] * ICONS[1]):
        x, y = grid_spot(i)
        icons.append({f"fach{i}@kaw_gitter.rasterfach": {"collection_index": FIRST_ICON + i, "offset": [x, y], "$t": [PITCH - 2, PITCH - 2], "$weg": [SIDE[0] - x, SIDE[1] - 20 - y]}})
    act = {"tun@kaw_gitter.druckknopf": {"collection_index": FIRST_ICON - 1, "offset": [247, 218], "size": [145, 18], "$knopf": f"{HOME}/knopf_breit", "$knopf_an": f"{HOME}/knopf_breit_an"}}

    def letter(framed=False) -> dict:
        """Ein Brief; `framed`: rechts oben hängt ein Bild im Rahmen (es liegt auf dem Knopf nach denen unten), der Text lässt ihm Platz."""
        extra = [{"bild": {"type": "collection_panel", "size": [PICTURE, PICTURE], **corner, "offset": [WINDOW[0] - PICTURE - 13, 33], "layer": 3, "collection_name": "form_buttons", "controls": [
            {"rahmen": {"type": "panel", "size": ["100%", "100%"], "collection_index": 1 + FEET, "controls": [
                {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/bildrahmen", "layer": 1}},
                {"ding@kaw_gitter.knopfbild": {"size": [48, 48], "layer": 2, "anchor_from": "center", "anchor_to": "center"}}]}}]}}] if framed else []
        return {"type": "panel", "size": list(WINDOW), "controls": [
            {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/brief", "layer": 0}},
            title, {"schliessen@kaw_gitter.schliessen": {"layer": 4}}, {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
            {"rolle@common.scrolling_panel": {**SCROLL, **corner, "size": [386 - (PICTURE + 12 if framed else 0), BAR - 31], "offset": [7, 26], "layer": 2, "$scrolling_content": "kaw_gitter.langtext"}},
            *extra,
            {"leiste@kaw_menue.leiste": {"layer": 3}},
            {"knoepfe": {"type": "stack_panel", "orientation": "horizontal", "size": ["100%c", FOOT[1]], "layer": 3, "collection_name": "form_buttons", "anchor_from": "top_right", "anchor_to": "top_right",
                         "offset": [-6, BAR], "controls": [{f"knopf{i}@kaw_menue.fussknopf": {"collection_index": 1 + i}} for i in range(FEET)]}}]}

    def table(sheet: str, size: tuple, *inside: dict) -> dict:
        """Links ein großes Bild im Rahmen, darunter der Text, rechts die Reihen. Was im Rahmen liegt, steht im Knopf nach der Leiste (CHART)."""
        below = 7 + size[1]
        return {"type": "panel", "size": list(WINDOW), "controls": [
            {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/liste", "layer": 0}},
            {"kopf@kaw_gitter.kopf": {"layer": 4}},
            {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
            {"rand@kaw_gitter.bild": {"size": list(size), "offset": [9, 6], "texture": f"{HOME}/{sheet}", "layer": 1}},
            {"feld": {"type": "collection_panel", "size": list(size), "collection_name": "form_buttons", "layer": 3, **corner, "offset": [9, 6], "controls": [
                {"karte": {"type": "panel", "size": ["100%", "100%"], "collection_index": CHART, "controls": list(inside)}}]}},
            {"text@common.scrolling_panel": {**SCROLL, **corner, "size": [234, 212 - below], "offset": [6, below], "layer": 2, "$scrolling_content": "kaw_gitter.langtext"}},
            {"rolle@common.scrolling_panel": {**SCROLL, **corner, "size": [153, 208], "offset": [243, 32], "layer": 2, "$scrolling_content": "kaw_gitter.reihen"}},
            {"leiste@kaw_menue.leiste": {"layer": 3}}]}

    return {
        "namespace": "kaw_menue",
        "seite": {"type": "panel", "size": list(WINDOW), "controls": [
            {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/menue", "layer": 0}},
            {"kopf@kaw_gitter.kopf": {"layer": 4}},
            {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
            {"text@kaw_gitter.auskunft": {"offset": [247, 57], "layer": 3}},
            {"namen": {"type": "panel", "size": ["100%", "100%"], "layer": 2, "controls": names}},
            {"kacheln": {**panel, "layer": 3, "controls": [*cells, {"stand@kaw_gitter.zeile": {"collection_index": FIRST_TILE + COLUMNS * ROWS, "offset": [247, 29], "size": [145, 22]}},
                                                          {"fuss@kaw_gitter.zeile": {"collection_index": FIRST_TILE + COLUMNS * ROWS + 1, "offset": [247, 217], "size": [145, 24]}}]}}]},
        "brief": letter(), "bildbrief": letter(True),
        "leiste": bar(),
        "fussknopf": {"type": "panel", "size": [FOOT[0] + 4, FOOT[1]], "bindings": filled, "controls": [
            {"taste@kaw_gitter.taste": {"size": list(FOOT), "anchor_from": "right_middle", "anchor_to": "right_middle", "default_control": "default", "controls": [
                {"default": {"type": "image", "keep_ratio": False, "texture": f"{HOME}/fuss", "size": ["100%", "100%"], "layer": 1}},
                {"hover": {"type": "image", "keep_ratio": False, "texture": f"{HOME}/fuss_an", "size": ["100%", "100%"], "layer": 1}},
                {"bild@kaw_gitter.knopfbild": {"size": [16, 16], "layer": 2, "anchor_from": "left_middle", "anchor_to": "left_middle", "offset": [5, 0]}},
                {"wort@kaw_gitter.knopftext": {"color": [1, 1, 1], "size": ["100% - 46px", "default"], "max_size": ["100% - 46px", 20], "layer": 2, "text_alignment": "center", "shadow": True}}]}}]},
        # Landkarte: eine Karte aus Bildzeichen (17 mal 11 große, 59 mal 11 schmale: landmap.py). Zwischen zwei Zeichen lässt das Spiel einen Spalt; damit dort nicht der Grund
        # durchscheint, liegt dieselbe Karte noch dreimal darunter, um einen Punkt verschoben. Bauplan: die Zeichnung eines Baus
        "landkarte": table("landkarte", BOARD, *({f"{name}@kaw_gitter.knopftext": {"color": [1, 1, 1], "size": [222, "default"], "font_scale_factor": 0.75, "line_padding": 5, "text_alignment": "center",
                                                                                   "offset": list(shift), "layer": 1 + i}} for i, (name, shift) in enumerate((("ecke", (1, 1)), ("unten", (0, 1)), ("rechts", (1, 0)), ("bild", (0, 0)))))),
        "bauplan": table("bauplan", SHEET, {"bild@kaw_gitter.knopfbild": {"size": [drawings.SIZE[0] // FLAT, drawings.SIZE[1] // FLAT], "layer": 1, "anchor_from": "center", "anchor_to": "center"}}),
        # Ein eigener Bauplan: Ansicht und Grundriss aus Bildzeichen, darüber ihre Ränder und wie sie heißen
        "blaupause": table("blaupause", BOARD, *({f"{name}@kaw_gitter.knopftext": {"color": [1, 1, 1], "size": [222, "default"], "font_scale_factor": 0.5, "line_padding": 3, "text_alignment": "center",
                                                                                   "offset": list(shift), "layer": 1 + i}} for i, (name, shift) in enumerate((("rechts", (1, 0)), ("bild", (0, 0))))),
                           {"rand@kaw_gitter.bild": {"size": list(BOARD), "texture": f"{HOME}/blaupause_rand", "layer": 4}},
                           *({f"wort_{key}": {"type": "label", "text": f"gui.{MOD}.plan.{key}", "color": [0.75, 0.84, 0.95], "shadow": True, "font_scale_factor": 0.8, "layer": 5, **corner, "offset": [left + 3, top + 3]}}
                             for key, (left, top) in zip(("front", "top"), PANELS))),
        "raster": {"type": "panel", "size": list(WINDOW), "controls": [
            {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/raster", "layer": 0}},
            {"kopf@kaw_gitter.kopf": {"layer": 4}},
            {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
            {"text@common.scrolling_panel": {**SCROLL, "anchor_from": "top_left", "anchor_to": "top_left", "size": [153, 208], "offset": [243, 32], "layer": 2, "$scrolling_content": "kaw_gitter.langtext"}},
            {"leiste@kaw_menue.leiste": {"layer": 3}},
            {"zellen": {**panel, "layer": 3, "controls": [*icons, act]}}]},
        **cards_ui.page(title, filled), **wheel_ui.pages(SCROLL), **sheet_ui.page(SCROLL, TILE), **compass_ui.page(title, FOOT, BAR), **cook_ui.page(), **sky_ui.page(title, stars), **lock_ui.pages(),
        "groesse": {"type": "panel", "size": list(WINDOW), "controls": [
            *frames,
            {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/lesen", "layer": 3}},
            {"titel@kaw_gitter.titel": {**title["titel@kaw_gitter.titel"], "layer": 4}},
            {"schliessen@kaw_gitter.schliessen": {"layer": 6}},
            {"ruhe@kaw_gitter.ruhe": {"layer": 3}},
            {"text@kaw_gitter.auskunft": {"offset": [20, 36], "size": [360, "default"], "layer": 5}},
            {"wahl": {**panel, "layer": 5, "controls": [
                {f"wahl{i}@kaw_gitter.kachel": {"collection_index": 1 + i, "$t": list(TILE), "offset": [38 + 89 * i, 180]}} for i in range(4)]}}]},
    }


def stock(names) -> dict:
    """Lädt Bilder, bevor man sie braucht: Ein Bild, das ein Gerät zum ersten Mal zeigen soll, fehlt erst einmal elf Bilder lang (im Film gezählt). Jedes einen Punkt
    groß und fast durchsichtig."""
    return {"type": "panel", "size": [1, 1], "layer": 0, "anchor_from": "top_left", "anchor_to": "top_left", "offset": [12, 12], "controls": [
        {f"bild{i}": {"type": "image", "keep_ratio": False, "texture": name, "size": [1, 1], "alpha": 0.01}} for i, name in enumerate(names)]}


#: Was jedes Fenster braucht: Das lädt schon mit der Anzeige am Bildschirm (`stock` in anzeigen.py)
EVERYWHERE = ["menue", "liste", "brief", "raster", "zubehoer", "baum", "tafel", "reihe", "reihe_an", "kachel", "kachel_an", "leiste", "leiste_an", "fuss", "fuss_an", "knopf", "knopf_an", "zurueck", "schluss", "punkt", "platz_voll",
              *paper_ui.PICTURES.values()]


def joined(ours: dict, theirs: dict) -> dict:
    """Beide zusammen. Wäre ein Kennzeichen (oder der Name einer Seite) doppelt vergeben, ginge bei dem einen das Fenster des anderen auf: Dann hält der Bau an."""
    both = [key for key in theirs if key in ours] + [value for value in theirs.values() if value in ours.values()]
    if both:
        raise ValueError(f"Fenster: doppelt vergeben: {', '.join(both)}")
    return {**ours, **theirs}


def pages(ways: list) -> dict:
    """Kennzeichen (ohne Größe) -> Baustein der Seite"""
    out = {**{f"§m§{i}": f"kaw_baum.seite_{name}" for i, name in enumerate(ways)}, BLUEPRINT: "kaw_menue.blaupause", **book_ui.PAGES, **tarot_ui.PAGES, **riddle_ui.PAGES, **feats_ui.PAGES}
    out.update({"§g§0": "kaw_zubehoer.seite", "§h§0": "kaw_menue.seite", "§h§1": "kaw_menue.seite_erst", "§n§0": "kaw_gitter.liste", "§n§1": "kaw_gitter.lesen", "§n§2": "kaw_menue.brief", "§n§3": "kaw_menue.raster", "§n§4": "kaw_menue.karten", "§n§5": "kaw_menue.landkarte", "§n§6": "kaw_menue.kompass", "§n§7": "kaw_menue.bildbrief", "§n§8": "kaw_menue.bauplan", "§q§0": "kaw_menue.rad7", "§q§1": "kaw_menue.rad8", "§q§2": "kaw_menue.heldenblatt", "§q§3": "kaw_menue.himmel", "§q§4": "kaw_menue.kochen"})
    return joined({**out, **{mark.replace("§n", "§p"): f"kaw_papier.{page.split('.')[1]}" for mark, page in out.items() if mark.startswith("§n")}}, joined(board_ui.pages(), joined(spell_ui.PAGES, lock_ui.PAGES)))


def root(ways) -> dict:
    """Die Wurzel hängt an JEDEM Formular, auch an fremden, und ist darum fast nichts: ein Feld ohne Größe, das den Text liest (die Seiten holen ihn sich dort),
    und ein Verteiler. Er schlägt den Anfang des Titels in seinem Verzeichnis nach (#collection_length bekommt die Rolle, die dort steht) und erzeugt genau diese
    Seite. Steht der Titel nicht darin, entsteht nichts. Ein Farbzeichen hat drei Bytes, das ganze Kennzeichen achtzehn."""
    book, roles = {}, {}
    for name, (tail, sign, _) in SIZES.items():
        for mark, page in [*pages(ways).items(), *([("§s§0", "kaw_menue.groesse")] if name == "normal" else [])]:
            space, part = page.split(".")
            role = {"kaw_menue": part.replace("seite", "menue"), "kaw_zubehoer": "zubehoer", "kaw_papier": f"papier_{part}", board_ui.SPACE: f"brett_{part}"}.get(space, part) + tail
            if role in roles:
                raise ValueError(f"Fenster: Zwei Seiten heißen „{role}“ ({roles[role]} und @{space}{tail}.{part})")
            book[f"#{VEIL}{sign}{mark}"], roles[role] = [role], f"@{space}{tail}.{part}"
    return {"namespace": "kaw_fenster", "fenster": {"type": "panel", "size": [0, 0], "layer": 2, "controls": [
        {"quelle": {"type": "panel", "size": [0, 0], "bindings": [{"binding_name": "#form_text", "binding_condition": "always"}]}},
        {"verteiler": {
            "type": "collection_panel", "size": [0, 0], "layer": 1, "factory": {"name": "kaw_seiten", "control_ids": roles}, "property_bag": book,
            "bindings": [{"binding_name": "#title_text", "binding_condition": "always"},
                         {"binding_type": "view", "binding_condition": "always", "source_property_name": "('#' + ('%.18s' * #title_text))", "target_property_name": "#collection_length"}]}}]}}


# ------------------------------------------------------------------------------------------------------------ größer
KEEP = {"uv", "uv_size", "color", "collection_index", "layer", "duration", "from", "to", "default_focus_precedence", "alpha", "button_mappings"}


def whole(number: float):
    """Ganze Zahlen ohne Komma, sonst höchstens zwei Stellen."""
    return int(number) if number == int(number) else round(number, 2)


def grown(value, spaces, tail: str, times: float, key=""):
    """Dieselbe Oberfläche, `times`-mal so groß: alle Maße und Schriften, dazu die eigenen Bausteine aus dem Namensraum mit derselben Endung."""
    if isinstance(value, dict):
        out = {}
        for k, v in value.items():
            name, at, base = k.partition("@")
            out[f"{name}{at}{rename(base, spaces, tail)}"] = own = grown(v, spaces, tail, times, name if name.startswith("$") or not at else "")
            if base == "common.close_button":                                     # Mojangs Kreuz ist 21 groß, sein Bild 15
                own.update({"size": [whole(21 * times)] * 2, "$close_button_panel_size": [whole(15 * times)] * 2})
        if out.get("type") == "label" and "font_scale_factor" not in out:
            out["font_scale_factor"] = times
        return out
    if isinstance(value, list):
        return value if key in KEEP or key == "bindings" else [grown(v, spaces, tail, times, key) for v in value]
    if isinstance(value, bool) or key in KEEP:
        return value
    if isinstance(value, (int, float)):
        return whole(value * times)
    if isinstance(value, str) and re.fullmatch(r"[\w .+%-]*\d+px[\w .+%-]*", value):
        return re.sub(r"(\d+)px", lambda m: f"{whole(int(m[1]) * times)}px", value)
    return rename(value, spaces, tail)


def rename(ref: str, spaces, tail: str) -> str:
    lead = "@" if ref.startswith("@") else ""
    space, dot, name = ref[len(lead):].partition(".")
    return f"{lead}{space}{tail}.{name}" if dot and space in spaces else ref


def build(ctx) -> str:
    art(ctx)
    signs(ctx)
    cards_ui.art(ctx)
    wheel_ui.art(ctx)
    sheet_ui.art(ctx, BAR, TILE)
    compass_ui.art(ctx)
    book_ui.art(ctx)
    tarot_ui.art(ctx)
    riddle_ui.art(ctx)
    feats_ui.art(ctx)
    cook_ui.art(ctx)
    lock_ui.art(ctx)
    stars = sky_ui.art(ctx)
    drawn = drawings.build(ctx, BEDROCK / "export/bauplaene.tar.xz", RETIRED)
    paper_ui.art(ctx, [grid_spot(i) for i in range(ICONS[0] * ICONS[1])], PITCH, BAR, BAR_KNOB, FOOT, (228, 26), WIDE)
    ways = [key[6:] for key in json.loads((ctx.rp / "ui/kaw_baum.json").read_text(encoding="utf-8")) if key.startswith("seite_")]
    # Wer das Hauptmenü zum ersten Mal öffnet, lädt nebenbei alles, was Talentbaum, Zubehör, Räder und Karten an Bildern haben
    later = [f"{TREE}/{f.stem}" for f in sorted((ctx.rp / TREE).glob("*.png"))] + [f"{TREE}/{f.parent.name}/{f.stem}" for f in sorted((ctx.rp / TREE).glob("*/*.png"))]
    later += [f"{HOME}/{f.stem}" for f in sorted((ctx.rp / HOME).glob("*.png")) if f.stem not in EVERYWHERE and not f.stem.startswith(("rahmen_", "wahl_"))]
    later += [f"{cards_ui.HOME}/{f.stem}" for f in sorted((ctx.rp / cards_ui.HOME).glob("*.png"))]
    spell_ui.build(ctx)
    later += [f"{spell_ui.HOME}/{f.stem}" for f in sorted((ctx.rp / spell_ui.HOME).glob("*.png"))]
    later += [f"{sky_ui.SIGNS}/{entry['id']}" for entry in stars]
    board_ui.build(ctx)
    later += [f"{board_ui.HOME}/{f.stem}" for f in sorted((ctx.rp / board_ui.HOME).glob("*.png"))]
    menu = menu_screen(stars)
    menu["seite_erst"] = {"type": "panel", "size": list(WINDOW), "controls": [{"seite@kaw_menue.seite": {}}, {"vorrat": stock(later)}]}
    ctx.write("rp", "ui/kaw_menue.json", menu)
    ctx.write("rp", "ui/kaw_fenster.json", root(ways))
    screens = {"kaw_gitter": json.loads((BEDROCK / "rp/ui/kaw_gitter.json").read_text(encoding="utf-8"))}
    screens.update({name: json.loads((ctx.rp / f"ui/{name}.json").read_text(encoding="utf-8")) for name in ("kaw_baum", "kaw_zubehoer", "kaw_menue", "kaw_zauber", board_ui.SPACE)})
    screens["kaw_papier"] = paper_ui.screen(screens)
    ctx.write("rp", "ui/kaw_papier.json", screens["kaw_papier"])
    for name, screen in (("kaw_chronik", book_ui.screen(SCROLL)), ("kaw_tarot", tarot_ui.screen()), ("kaw_raetsel", riddle_ui.screen(ctx)), ("kaw_fortschritte", feats_ui.screen())):
        screens[name] = screen
        ctx.write("rp", f"ui/{name}.json", screen)
    for tail, _, times in SIZES.values():
        for name, screen in screens.items() if tail else ():
            big = {k: v for k, v in grown(screen, set(screens), tail, times).items() if k not in ("groesse", "grautitel", "formgrund")}
            big["namespace"] = f"{name}{tail}"
            ctx.write("rp", f"ui/{name}{tail}.json", big)
    ctx.report(f"{len(pages(ways))} gezeichnete Seiten in {len(SIZES)} Größen, {drawn} Bauzeichnungen")
    marks = {"tree": "§m", "worn": "§g§0", "hub": "§h§0", "hub_first": "§h§1", "list": "§n§0", "read": "§n§1", "note": "§n§2", "icons": "§n§3", "cards": "§n§4", "chart": "§n§5", "compass": "§n§6", "picture": "§n§7", "plan": "§n§8", "wheel": "§q§0", "wheel_wide": "§q§1", "sheet": "§q§2", "sky": "§q§3", "cook": "§q§4", "size": "§s§0"}
    marks = joined(joined(marks, board_ui.marks()), joined(spell_ui.MARKS, lock_ui.MARKS))
    if len(set(marks.values())) < len(marks):
        raise ValueError(f"Fenster: Kennzeichen doppelt vergeben in {marks}")
    marks["blueprint"] = BLUEPRINT
    for own in (book_ui, tarot_ui, riddle_ui, feats_ui):
        marks = joined(marks, own.MARKS)
    fixed = {"note": FEET, "picture": FEET, "cards": cards_ui.MOST, **{key: count for key, (count, _) in zip(("wheel", "wheel_wide"), wheel_ui.WHEELS.values())}, "sheet": sheet_ui.TILES, "compass": compass_ui.STONES + compass_ui.FEET, "sky": len(stars)}
    return ("// Kennzeichen und Plätze der gezeichneten Fenster (rp/ui/kaw_fenster.json) – erzeugt von tools/kaw/window_ui.py, nicht von Hand ändern.\n"
            f'export const VEIL = "{VEIL}", SIZE = {json.dumps({name: sign for name, (_, sign, _) in SIZES.items()}, ensure_ascii=False)};\n'
            f'export const PAGES = {json.dumps(marks, ensure_ascii=False)};\n'
            f"/** Listen, Texte, Briefe und Raster gibt es auch auf Pergament: dunkle Seite -> dieselbe in der anderen Haut. */\n"
            f'export const PAPER = {json.dumps({mark: mark.replace("§n", "§p") for mark in marks.values() if mark.startswith("§n")}, ensure_ascii=False)};\n'
            f"/** Kacheln des Hauptmenüs: Reihen zu je COLUMNS Plätzen, der erste Knopf; dahinter Kopf- und Fußzeile. */\n"
            f"export const COLUMNS = {COLUMNS}, ROWS = {ROWS}, FIRST_TILE = {FIRST_TILE};\n"
            f"{book_ui.table()}{tarot_ui.table()}{riddle_ui.table()}{feats_ui.table(ctx)}"
            f"/** Die ersten Knöpfe einer Liste, eines Textes, Briefs oder Rasters gehören in die Leiste unten: Zurück und, wenn geblättert wird, Seite davor, danach, welche. */\n"
            f"export const BAR = {json.dumps(BAR_SIGNS, ensure_ascii=False)};\n"
            f"/** Unter einem Brief stehen höchstens FEET Knöpfe; ein Raster hat ICONS Fächer ab Platz FIRST_ICON, davor die Leiste und eine Aktion. */\n"
            f"/** Seiten mit festen Plätzen: so viele. In Rädern und auf dem Heldenblatt kommt dahinter noch, was in der Mitte (unter der Figur) steht. */\n"
            f"export const PLACES = {json.dumps({marks[key]: count for key, count in fixed.items()}, ensure_ascii=False)};\n"
            f"export const FEET = {FEET}, ICONS = {ICONS[0] * ICONS[1]}, FIRST_ICON = {FIRST_ICON};\n" + compass_ui.table() + cook_ui.table() + spell_ui.SPOTS)
