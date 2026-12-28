"""Die Fenster mit eigenem Aufbau (Werkzeug: board_ui.py): wo in jedem was sitzt. Vorlage ist immer das Java-Fenster, das im Kopf jeder Funktion steht; umgerechnet von dessen Maßen auf
unsere 400 x 246. Die Namen der Plätze benutzt das Script (town/board.js, …)."""
import json

from PIL import Image, ImageDraw

from . import boards_court, boards_craft, boards_fish, boards_hero, boards_kitchen, boards_misc, boards_quest, boards_start, boards_war, boards_worn, paper_ui
from .board_ui import (BAD, CHOSEN, CORNER, CREAM, FILLED, GOLD, HOME, ICONS, INK, LINE, MUTED, RIBBON, SPACE, UNCHOSEN, WARN, Board, blend, flat, parchment, share, when)
from .common import MOD

ITEMS, BLOCKS, TOWN = "textures/items", "textures/blocks", "gui.kingdomsatwar.town"
#: Links beginnt der Inhalt, so breit ist er, hier fängt er unter den Reitern an
LEFT, WIDE, TOP = 10, 380, 54


# ------------------------------------------------------------------------------------------------------------ Bilder
def faces(ctx) -> None:
    """Die Gesichter der Bürger, Dorfleute, Reisenden und Soldaten: Kopf und zweite Hautschicht aus ihrer Haut, acht mal acht Punkte, dreifach."""
    for folder, short in (("citizen", ""), ("villager", "dorf_"), ("traveler", "reise_"), ("soldier", "soldat_")):
        home = ctx.source(f"assets/{MOD}/textures/entity/{folder}/{ {'citizen': 'builder', 'villager': 'baker', 'traveler': 'merchant', 'soldier': 'knight'}[folder]}_1.png").parent
        for file in sorted(home.glob("*.png")):
            skin = Image.open(file).convert("RGBA")
            if skin.width != 128 or skin.height != 64:
                continue
            face = skin.crop((8, 8, 16, 16))
            face.alpha_composite(skin.crop((40, 8, 48, 16)))
            Board.made[f"gesicht/{short}{file.stem}"] = face.resize((24, 24), Image.NEAREST)
    # (wer eine eigene Haut hat: Ausschnitte aus den Zeilen „TradeFace FACE = …“ der Java-Mod)
    colors = ("abyss", "coral", "gold", "kelp", "lagoon", "pearl")
    for name, path, (u, v, size) in (("goblin", "goblin_trader/goblin_trader", (67, 12, 12)), ("vampir", "vampire/vampire", (8, 8, 8)), *((f"meer_{c}", f"mermaid/{c}", (24, 14, 14)) for c in colors)):
        skin = Image.open(ctx.source(f"assets/{MOD}/textures/entity/{path}.png")).convert("RGBA")
        Board.made[f"gesicht/{name}"] = skin.crop((u, v, u + size, v + size)).resize((24, 24), Image.NEAREST)


def umbrers(ctx) -> None:
    """Die bleichen Gesichter der Umbrer mit ihren leuchtenden Augen (sieben mal acht Punkte vorn am Kopf)."""
    home = ctx.source(f"assets/{MOD}/textures/entity/umbrer/seer.png").parent
    for file in sorted(home.glob("*_glow.png")):
        name = file.stem.removesuffix("_glow")
        face = Image.new("RGBA", (8, 8), (24, 18, 34, 255))
        for part in (home / f"{name}.png", file):
            face.alpha_composite(Image.open(part).convert("RGBA").crop((7, 39, 14, 47)), (0, 0))
        Board.made[f"gesicht/umbrer_{name}"] = face.resize((24, 24), Image.NEAREST)


def moods() -> None:
    """Ein kleines Gesicht in der Farbe der Stimmung (TownScreen.moodFace): lacht, schaut gleichmütig oder zieht den Mund nach unten."""
    dark = (59, 38, 17, 255)
    for name, color, smile in (("jubilant", (94, 140, 58), 1), ("content", (94, 140, 58), 1), ("calm", (176, 144, 42), 0), ("grumbling", (200, 112, 42), -1), ("angry", (168, 50, 36), -1)):
        image = Image.new("RGBA", (9, 9))
        pen = ImageDraw.Draw(image)
        for row in range(9):
            inset = {0: 2, 8: 2, 1: 1, 7: 1}.get(row, 0)
            pen.line((inset, row, 8 - inset, row), fill=(*(min(255, c + 50) for c in color), 255) if not row else (*color, 255))
        for box in ((2, 2, 2, 3), (6, 2, 6, 3), (3, 6, 5, 6)):
            pen.rectangle(box, fill=dark)
        if smile:
            for x in (2, 6):
                pen.point((x, 5 if smile > 0 else 7), fill=dark)
        Board.made[f"stimmung_{name}"] = image


def drawing(rows: str, colors: dict) -> Image.Image:
    lines = rows.split()
    image = Image.new("RGBA", (len(lines[0]), len(lines)))
    for y, line in enumerate(lines):
        for x, letter in enumerate(line):
            if letter in colors:
                image.putpixel((x, y), (*colors[letter], 255))
    return image


def signs() -> None:
    """Kleine Zeichen auf den Knöpfen: Stift, Kreuz, Pfeile, Ausrufezeichen, Lupe."""
    pale, shade = {"#": (243, 230, 196), "o": (60, 40, 24)}, {"#": (243, 230, 196), "o": (60, 40, 24), "g": (224, 176, 74)}
    art = {
        "stift": ".......##. ......#oo# .....#o#o# ....#o###. ...#o###.. ..#o###... .#o###.... .#####..... #oo#...... ##........",
        "weg": "##....## ###..### .######. ..####.. ..####.. .######. ###..### ##....##",
        "hoch": "...##... ..####.. .######. ######## ...##... ...##... ...##... ...##...",
        "links": "....# ...## ..### .#### ##### .#### ..### ...## ....#", "rechts": "#.... ##... ###.. ####. ##### ####. ###.. ##... #....",
        "lupe": "..####... .#oooo#.. #oooooo#. #oooooo#. #oooooo#. #oooooo#. .#oooo##. ..####### ......###",
        "mehr": "...##... ...##... ...##... ######## ######## ...##... ...##... ...##...",
        "neu": "..####... .#....#.# #......## #.....### #........ #.......# .#.....#. ..#####.."}
    for name, rows in art.items():
        Board.made[f"zeichen_{name}"] = drawing(rows, pale if name != "lupe" else {**shade, "o": (150, 190, 214)})
    # (als Block sähe man vom Amboss nur eine graue Platte; in Java liegt er als Gegenstand da)
    metal = {"k": (26, 24, 30), "d": (58, 57, 64), "m": (84, 83, 92), "l": (118, 117, 128), "h": (160, 159, 172)}
    Board.made["amboss"] = drawing("................ ................ ..kkkkkkkkkkkk.. .khhhhhhhhhhhlk. khlllllllllllmdk kmmmmmmmmmmmmddk .kkdmmmmmmmddkk. ...kkmmmmmdkk... .....klmmdk..... "
                                   ".....klmmdk..... ....khlmmmdk.... ...khlllmmmdk... ..khllllllmmdk.. ..kmmmmmmmmddk.. ..kkkkkkkkkkkk.. ................", metal)
    # (auch den Schild gibt es in Bedrock nur als Haut eines Modells)
    Board.made["schild"] = drawing("................ ..kkkkkkkkkkkk.. ..kllllllllldk.. ..klwwwwwwwwdk.. ..klwwwddwwwdk.. ..klwwdmmdwwdk.. ..klwwdmmdwwdk.. ..klwwwddwwwdk.. ..klwwwwwwwwdk.. "
                                   "..klwwwwwwwwdk.. ..kklwwwwwwdkk.. ...klwwwwwwdk... ...kklwwwwdkk... ....kklwwdkk.... .....kkddkk..... ......kkkk......",
                                   {"k": (38, 30, 22), "l": (160, 160, 168), "d": (96, 96, 104), "w": (140, 104, 62), "m": (196, 196, 204)})
    Board.made["achtung"] = drawing("rrrrrrr rrr#rrr rrr#rrr rrr#rrr rrr#rrr rrrrrrr rrr#rrr rrrrrrr", {"r": (176, 69, 58), "#": (243, 230, 196)})


# ------------------------------------------------------------------------------------------------------------ Die Siedlung (client/town/TownScreen.java)
TABS = [("siedlung", f"{ICONS}/town_banner", f"{TOWN}.tab.overview"), ("heuern", f"{ICONS}/gold_coin", f"{TOWN}.tab.hire"), ("leute", f"{ITEMS}/bed_red", f"{TOWN}.tab.residents"),
        ("bauen", f"{ICONS}/blueprint", f"{TOWN}.tab.build"), ("herrschaft", f"{ITEMS}/book_writable", f"{TOWN}.tab.reign"), ("reiche", f"{ICONS}/charter", f"{TOWN}.tab.realms"),
        ("rat", f"{ITEMS}/villagebell", f"{TOWN}.tab.council"), ("krone", f"{ICONS}/gemstone_crown", f"{TOWN}.tab.crown")]
#: Die Berufe in der Reihenfolge von town/types.js, ihr Werkzeug
JOBS = [("builder", f"{ITEMS}/iron_shovel"), ("farmer", f"{ITEMS}/iron_hoe"), ("lumberjack", f"{ITEMS}/iron_axe"), ("miner", f"{ITEMS}/iron_pickaxe"), ("smith", f"{HOME}/amboss"),
        ("merchant", f"{ICONS}/gold_coin"), ("innkeeper", f"{ITEMS}/bread"), ("cartographer", f"{ITEMS}/map_empty"), ("glassblower", f"{ICONS}/glass_pipe")]
MATERIALS = [f"{BLOCKS}/planks_oak", f"{BLOCKS}/cobblestone", f"{ITEMS}/iron_ingot"]


def town(ctx, name: str, mark: str) -> Board:
    """Der Rahmen aller Reiter: Tuch mit Wappenbanner, Name, Krone, Stift und Stufe, darunter die Reiter."""
    b = Board(name, mark, parchment(ctx))
    b.head(f"{ICONS}/town_banner", right="rang", extra=[
        ("gekroent", 17, [b.still(f"{ICONS}/gemstone_crown", 13, 13, 3, 1, 1, "krone")]),
        ("umbenennen", 22, [{"knopf": {"type": "panel", "size": [16, 16], **CORNER, "offset": [5, 0], "controls": b.knob_parts(110, 8, 16, 16, icon=(f"{HOME}/zeichen_stift", 10), wide=130)}}])])
    b.tabs(LEFT, 31, WIDE, 19, TABS)
    b.line(LEFT, 50, WIDE)
    b.notice(223)
    return b


def overview(ctx) -> Board:
    """Links Stufe, Betten, Zuzug, Stimmung, Essen und Ansehen, rechts Baustellen, Rat und Lager."""
    b, x, w = town(ctx, "siedlung", "§w§0"), 15, 178
    b.said(f"{TOWN}.tier", x, 58, 54, color=MUTED)
    b.words("stufe", x + 54, 58, w - 54, lines=1)
    b.bar("stufe_balken", x, 70, 172, 7)
    b.words("stufe_text", x, 80, w, color=MUTED, lines=2)
    b.zone("stufe_tipp", x - 2, 56, w, 40, look=None, press=False)
    for i, (name, icon) in enumerate((("betten", f"{ITEMS}/bed_red"), ("zuzug", f"{ITEMS}/leather_boots"), ("stimmung", None), ("essen", f"{ITEMS}/bread"))):
        y = 104 + i * 15
        if icon:
            b.put(b.fixed(f"bild_{name}", icon, 13, 13, x, y - 2))
        b.put(b.cell(name, x, y - 2, w, 14, *([] if icon else [b.art(11, 11, 1, 1, 1)]), b.label(w - 17, x=17, y=2, lines=1)))
        b.zone(f"{name}_tipp", x - 2, y - 4, w, 15)
    b.said(f"{TOWN}.reputation", x, 168, 54, color=MUTED)
    b.words("ansehen", x + 54, 168, w - 54, lines=1)
    b.bar("ansehen_balken", x, 180, 172, 7)
    b.words("ansehen_text", x, 190, w, color=MUTED, lines=2)
    b.words("rabatt", x, 212, w, lines=1)
    b.words("fremd", x, 225, w, color=MUTED, lines=1)
    # rechts
    b.line(200, 57, 1, 182)
    x, w = 208, 182
    b.words("bau_titel", x, 58, 110, lines=1)
    b.words("baumeister", x + 80, 58, w - 82, color=MUTED, align="right", lines=1)
    rows = [{"leer": {"type": "panel", "size": ["100%", "100%c + 5px"], "collection_index": b.slot("bau_leer"), "bindings": when(FILLED), "controls": [b.label("100%", color=MUTED)]}}]
    rows += [site(b, i, x, 71 + 36 * i) for i in range(3)]
    line = {"type": "image", "keep_ratio": False, "texture": b.drawn("strich", 4, 1, lambda: Image.new("RGB", (4, 1), LINE)), "size": ["100%", 1], "layer": 1}
    rows.append({"mehr": {"type": "panel", "size": ["100%", 12], "collection_index": b.slot("bau_mehr"), "bindings": when(FILLED), "controls": [b.label("100%", color=MUTED)]}})
    rows.append({"rat": {"type": "stack_panel", "orientation": "vertical", "size": ["100%", "100%c"], "collection_index": b.slot("rat"), "bindings": when(FILLED), "controls": [
        {"luft": {"type": "panel", "size": ["100%", 3]}}, {"strich": line}, {"luft2": {"type": "panel", "size": ["100%", 4]}},
        {"kopf": {"type": "panel", "size": ["100%", 12], "controls": [
            {"titel": {"type": "panel", "size": ["100%", 10], "collection_index": b.slot("rat_titel"), "controls": [b.label("100%", lines=1)]}},
            {"rest": {"type": "panel", "size": ["100%", 10], "collection_index": b.slot("rat_mehr"), "controls": [b.label("100%", color=WARN, align="right", lines=1)]}}]}},
        {"text": {"type": "panel", "size": ["100%", "100%c"], "controls": [b.label("100%")]}}]}})
    b.stack("rechts", x, 71, [w, "100%c"], rows)
    b.put(b.cell("bau_achtung", x + 78, 57, 9, 10, b.still(f"{HOME}/achtung", 7, 8, 1, 1, 1, "achtung"), b.look(b.hint(x + 78, 57, 9, 10)), rule=FILLED, night=True, layer=5))
    b.zone("rat_tipp", x - 2, 176, w, 26, look=None, press=False, layer=3)
    b.line(x - 2, 206, w)
    b.words("lager_leer", x, 210, w, color=BAD, lines=3)
    b.words("lager", x, 219, 46, color=MUTED, lines=1)
    for i, icon in enumerate(MATERIALS):
        b.put(b.cell(f"lager{i}", x + 44 + 46 * i, 216, 45, 14, b.still(icon, 13, 13, 0, 0, 1, "stoff"), b.label(31, x=16, y=3, lines=1), rule=FILLED))
    b.zone("lager_tipp", x - 2, 208, w, 30, look=None, press=False)
    return b


def site(b: Board, i: int, x: int, y: int) -> dict:
    """Die Karte einer Baustelle: Bild, Name, Prozent, Balken, warum sie ruht; Knöpfe zum Vorziehen, für die Bauweise und zum Aufgeben; darunter, was fehlt."""
    n, cell = f"bau{i}", lambda name, cx, cy, w, h, *controls, **more: b.cell(name, cx, cy, w, h, *controls, **more)
    gutter = b.drawn("rinne", 90, 6, lambda: flat(90, 6, (140, 118, 80), (201, 180, 138)))
    back = b.drawn("baukarte", 60, 30, lambda: card_image(60, 30))
    Board.sliced["baukarte_60x30"] = 2
    main = {"type": "panel", "size": ["100%", 32], "layer": 2, "controls": [
        cell(n, 0, 0, 182, 32, b.art(16, 16, 4, 4, 1), b.label(118, x=24, y=4, lines=1)),
        cell(f"{n}_zeichen", 13, 13, 11, 11, b.art(11, 11, layer=1), layer=4),
        cell(f"{n}_zahl", 24, 4, 154, 10, b.label("100%", color=MUTED, align="right", lines=1)),
        cell(f"{n}_balken", 24, 16, 90, 6, b.still(gutter, 90, 6, layer=1, name="rinne"), {"feld": {"type": "panel", "size": [88, 4], "layer": 2, "controls": [{f"balken@{SPACE}.balken": {}}]}}),
        cell(f"{n}_ruht", 24, 23, 94, 8, b.label("100%", color=MUTED, scale=.75, lines=1)),
        cell(f"{n}_tipp", 0, 0, 114, 32, *b.zone_parts(x, y, 114, 32), night=True, layer=5),
        *(cell(f"{n}_{name}", at, 14, 18, 15, *b.knob_parts(x + at, y + 14, 18, 15, **style, wide=150), rule=FILLED, night=True, layer=6) for name, at, style in (
            ("vor", 118, {"icon": (f"{HOME}/zeichen_hoch", 8)}), ("art", 139, {"picture": 10}), ("ende", 160, {"icon": (f"{HOME}/zeichen_weg", 8)})))]}
    short = {"type": "panel", "size": ["100%", 13], "collection_index": b.slot(f"{n}_fehlt"), "bindings": when(FILLED), "layer": 2, "controls": [b.label(174, x=5, y=0, lines=1)]}
    return {n: {"type": "panel", "size": ["100%", "100%cm + 3px"], "collection_index": b.slot(n), "bindings": when(FILLED), "controls": [
        {"zeilen": {"type": "stack_panel", "orientation": "vertical", "size": ["100%", "100%c"], **CORNER, "layer": 2, "controls": [{"oben": main}, {"fehlt": short}]}},
        {"karte": {"type": "image", "keep_ratio": False, "texture": back, "size": ["100%", "100%sm"], "layer": 1, **CORNER}}]}}


def card_image(w: int, h: int, fill=(255, 246, 220, 78), edge=(194, 164, 114, 255)) -> Image.Image:
    image = Image.new("RGBA", (w, h), fill)
    ImageDraw.Draw(image).rectangle((0, 0, w - 1, h - 1), outline=edge)
    return image


def hire(ctx) -> Board:
    """Die neun Berufe: Gesicht, Werkzeug, Lohn, wie viele es schon sind und der Knopf; unter der Maus, was einer tut und was noch fehlt."""
    b = town(ctx, "heuern", "§w§1")
    b.words("geld", 15, 57, 190, color=MUTED, lines=1)
    b.words("satt", 170, 57, 110, align="center", lines=1)
    b.words("plaetze", 250, 57, 135, color=MUTED, align="right", lines=1)
    b.zone("plaetze_tipp", 290, 55, 98, 13, look=None, press=False)
    for i, (job, tool) in enumerate(JOBS):
        x, y = LEFT + 1 + i % 2 * 190, 70 + i // 2 * 34
        w, h = 188, 32
        b.card(x, y, w, h)
        b.pen.rectangle((x + 4, y + 3, x + 29, y + 28), fill=(90, 65, 38))
        b.pasted(Board.made[f"gesicht/{job}_1"], x + 5, y + 4)
        b.put(b.fixed(f"werkzeug{i}", tool, 11, 11, x + 20, y + 19, 3))
        b.words(f"name{i}", x + 35, y + 5, 98, lines=1)
        b.words(f"preis{i}", x + 35, y + 18, 76, lines=1)
        b.words(f"zahl{i}", x + 90, y + 18, 32, color=MUTED, align="right", lines=1)
        b.zone(f"tipp{i}", x, y, w, h, press=False)
        b.knob(f"heuern{i}", x + w - 63, y + 8, 59, 16, key=f"{TOWN}.hire")
    return b


def residents(ctx) -> Board:
    """Wer hier wohnt: Gesicht, Name, Beruf, was er gerade tut, Bett und Arbeitsplatz, dahinter der Knopf zum Entlassen."""
    b = town(ctx, "leute", "§w§2")
    for key, x, w in (("name", 36, 90), ("profession", 134, 80), ("state", 224, 80)):
        b.said(f"{TOWN}.residents.{key}", x, 57, w, color=MUTED, lines=1)
    b.put(b.cell("werkzeug", 366, 54, 26, 14, b.still(f"{HOME}/amboss", 12, 12, 0, 1, 1, "amboss"), b.label(12, x=14, y=3, lines=1)))
    b.zone("werkzeug_tipp", 362, 54, 28, 14, press=False, look=None)
    b.line(14, 68, 374)
    b.words("leer", 18, 78, 350, color=MUTED, lines=4)
    for i in range(8):
        y = 71 + i * 19
        if i % 2 == 0:
            b.strip(14, y, 374, 18)
        b.put(b.cell(f"wer{i}", 16, y + 1, 118, 16, b.art(16, 16, layer=1), b.label(96, x=20, y=4, lines=1)))
        b.put(b.cell(f"was{i}", 134, y + 1, 88, 16, b.art(11, 11, 0, 3, 1), b.label(74, x=14, y=4, lines=1)))
        b.words(f"tut{i}", 224, y + 5, 82, lines=1)
        b.put(b.cell(f"bett{i}", 308, y + 1, 22, 16, b.still(f"{ITEMS}/bed_red", 11, 11, 0, 3, 1, "bett"), b.label(10, x=12, y=4, lines=1), rule=FILLED))
        b.put(b.cell(f"werk{i}", 334, y + 1, 22, 16, b.still(f"{BLOCKS}/crafting_table_top", 10, 10, 0, 3, 1, "bank"), b.label(10, x=12, y=4, lines=1), rule=FILLED))
        b.zone(f"tipp{i}", 14, y, 350, 18)
        b.knob(f"weg{i}", 368, y + 1, 18, 16, icon=(f"{HOME}/zeichen_weg", 8), wide=140)
    leaves(b, 226)
    return b


def leaves(b: Board, y: int, right=388) -> None:
    """Blättern: ein Pfeil zurück, wo man ist, ein Pfeil weiter."""
    b.knob("davor", right - 92, y, 16, 13, icon=(f"{HOME}/zeichen_links", 7))
    b.words("blatt", right - 76, y + 2, 60, color=MUTED, align="center", lines=1)
    b.knob("danach", right - 16, y, 16, 13, icon=(f"{HOME}/zeichen_rechts", 7))


#: Bauten je Seite: fünf nebeneinander
SPOTS = 20


def build_tab(ctx, name: str, mark: str) -> Board:
    b = town(ctx, name, mark)
    for i, (key, x, w) in enumerate((("settlement", 12, 70), ("castle", 84, 108), ("buildings", 194, 66))):
        b.knob(f"seite{i}", x, 54, w, 15, key=f"{TOWN}.build.page.{key}", gold=True)
    b.put(b.cell("schaden", 256, 51, 7, 8, b.still(f"{HOME}/achtung", 7, 8, layer=1, name="achtung"), rule=FILLED, layer=9))
    return b


def build(ctx) -> Board:
    """Die Baupläne: je Bau ein Feld mit Bild, Name und Preis; ein Klick nimmt den Plan, die Lupe zeigt die Entwürfe."""
    b, w, h = build_tab(ctx, "bauen", "§w§3"), 74, 40
    b.words("hinweis", 266, 58, 122, color=MUTED, align="right", scale=.8, lines=1)
    Board.made["bauplatz"], Board.made["bauplatz_zu"], Board.made["bauplatz_plan"] = card_image(w, h), card_image(w, h, (184, 162, 122, 90)), blueprint_image(w, h)
    for i in range(SPOTS):
        x, y = 11 + i % 5 * 76, 72 + i // 5 * 42
        b.picture(f"grund{i}", x, y, w, h, layer=1)
        b.put(b.cell(f"bau{i}", x, y, w, h, b.art(16, 16, 29, 3, 1), b.label(w - 4, x=2, y=20, align="center", scale=.8, lines=1)))
        b.words(f"preis{i}", x + 2, y + 29, w - 4, align="center", lines=1)
        b.words(f"erst{i}", x + 1, y + 29, w - 2, color=BAD, scale=.8, align="center", lines=1)
        b.words(f"zahl{i}", x + 44, y + 3, 27, color=MUTED, align="right", lines=1)
        b.zone(f"nimm{i}", x, y, w, h, wide=200)
        b.knob(f"lupe{i}", x + 2, y + 2, 13, 13, icon=(f"{HOME}/zeichen_lupe", 9), wide=120)
    return b


def blueprint_image(w: int, h: int) -> Image.Image:
    """Die Karte „Eigene Pläne“: Blaupausenpapier."""
    image = Image.new("RGBA", (w, h), (32, 63, 108, 255))
    pen = ImageDraw.Draw(image)
    for x in range(6, w, 6):
        pen.line((x, 1, x, h - 2), fill=(50, 82, 126, 255))
    for y in range(6, h, 6):
        pen.line((1, y, w - 2, y), fill=(50, 82, 126, 255))
    pen.rectangle((0, 0, w - 1, h - 1), outline=(157, 187, 228, 255))
    return image


def buildings(ctx) -> Board:
    """Die fertigen Gebäude: wo sie stehen, wer sie nutzt, was fehlt; ausbessern und abreißen."""
    b = build_tab(ctx, "gebaeude", "§w§4")
    for key, x, w in (("residents.name", 34, 90), ("buildings.place", 150, 50), ("buildings.used", 204, 50), ("buildings.state", 254, 80)):
        b.said(f"{TOWN}.{key}", x, 74, w, color=MUTED, lines=1)
    b.line(14, 85, 374)
    b.words("leer", 18, 94, 350, color=MUTED, lines=4)
    for i in range(7):
        y = 88 + i * 19
        if i % 2 == 0:
            b.strip(14, y, 374, 18)
        b.put(b.cell(f"was{i}", 17, y + 1, 132, 16, b.art(14, 14, 0, 1, 1), b.label(112, x=18, y=4, lines=1)))
        b.words(f"wo{i}", 150, y + 5, 52, color=MUTED, lines=1)
        b.put(b.cell(f"wer{i}", 204, y + 1, 48, 16, b.art(11, 11, 0, 3, 1), b.label(35, x=13, y=4, lines=1)))
        b.words(f"wie{i}", 254, y + 5, 88, lines=1)
        b.zone(f"tipp{i}", 14, y, 326, 18)
        b.knob(f"flicken{i}", 346, y + 1, 18, 16, icon=(f"{ITEMS}/iron_shovel", 11), wide=150)
        b.knob(f"abriss{i}", 368, y + 1, 18, 16, icon=(f"{HOME}/zeichen_weg", 8), wide=150)
    leaves(b, 225)
    return b


def reign(ctx) -> Board:
    """Vier Felder: Steuern und Stimmung, Stadtkasse mit Lehen und Heerbann, der königliche Erlass, die Spione."""
    b, w, h = town(ctx, "herrschaft", "§w§5"), 188, 91
    spots = [(10, 54), (202, 54), (10, 148), (202, 148)]
    for x, y in spots:
        b.card(x, y, w, h)
    # Steuern
    x, y = spots[0][0] + 6, spots[0][1] + 6
    b.words("steuern", x, y, 90, lines=1)
    b.words("steuer_tag", x + 60, y, w - 72, color=MUTED, align="right", lines=1)
    for i in range(5):
        sign(b, f"steuer{i}", x + i * 35, y + 13, 33, 15)
    b.words("steuer_text", x, y + 32, w - 12, color=MUTED, lines=1)
    b.said("gui.kingdomsatwar.town.reign.mood", x, y + 47, 60, color=MUTED)
    b.bar("stimmung_balken", x + 60, y + 47, w - 72, 8)
    b.pen.line((x + 61 + round((w - 74) * .25), y + 46, x + 61 + round((w - 74) * .25), y + 55), fill=BAD)
    b.words("stimmung", x, y + 60, w - 12, lines=2)
    b.zone("stimmung_tipp", x - 2, y + 44, w - 8, 38, look=None, press=False)
    # Stadtkasse
    x, y = spots[1][0] + 6, spots[1][1] + 6
    b.words("kasse", x, y, 90, lines=1)
    b.words("kasse_geld", x + 60, y, w - 72, align="right", lines=1)
    b.bar("kasse_balken", x, y + 12, w - 12, 5)
    b.knob("einnehmen", x, y + 21, 70, 15, key=f"{TOWN}.reign.collect", wide=170)
    b.words("einkommen", x + 72, y + 24, w - 84, color=MUTED, align="right", lines=1)
    b.zone("einkommen_tipp", x + 74, y + 21, w - 86, 15, look=None, press=False)
    b.line(x, y + 41, w - 12)
    b.put(b.fixed("heu", f"{BLOCKS}/hay_block_side", 12, 12, x, y + 46))
    b.words("lehen", x + 17, y + 48, w - 30, lines=1)
    b.zone("lehen_tipp", x - 2, y + 44, w - 8, 15, look=None, press=False)
    b.knob("heerbann", x, y + 64, 84, 16, key=f"{TOWN}.reign.levy", icon=(f"{ITEMS}/goat_horn", 11), wide=170)
    b.words("heerbann_text", x + 88, y + 68, w - 100, color=MUTED, lines=1)
    # Erlass
    x, y = spots[2][0] + 6, spots[2][1] + 6
    b.words("erlass", x, y, 150, lines=1)
    b.put(b.cell("erlass_krone", x + w - 25, y - 3, 13, 13, b.still(f"{ICONS}/gemstone_crown", 13, 13, layer=1, name="krone"), rule=FILLED))
    for i, icon in enumerate((f"{ITEMS}/emerald", f"{BLOCKS}/scaffolding_side", f"{ITEMS}/spear/iron_spear", f"{ITEMS}/chain", f"{ITEMS}/cake")):
        b.knob(f"erlass{i}", x + i * 36, y + 13, 30, 22, icon=(icon, 16), gold=True, wide=170)
    b.words("erlass_name", x, y + 40, w - 12, lines=1)
    b.words("erlass_gut", x, y + 51, w - 12, color=(46, 107, 46), lines=1)
    b.words("erlass_schlecht", x, y + 62, w - 12, color=BAD, lines=1)
    b.words("erlass_text", x, y + 43, w - 12, color=MUTED, lines=3)
    # Spione
    x, y = spots[3][0] + 6, spots[3][1] + 6
    b.words("spione", x, y, 110, lines=1)
    b.words("spione_preis", x + 100, y, w - 112, color=MUTED, align="right", lines=1)
    b.words("spione_leer", x, y + 16, w - 12, color=MUTED, lines=5)
    b.knob("ziel_davor", x, y + 13, 15, 15, icon=(f"{HOME}/zeichen_links", 7))
    b.put(b.cell("ziel", x + 18, y + 13, w - 48, 15, b.still(b.drawn("feld", w - 48, 15, lambda: Image.new("RGB", (w - 48, 15), (214, 192, 146))), w - 48, 15, layer=1, name="feld"),
                 b.art(11, 11, 2, 2, 2), b.label(w - 90, x=16, y=3, lines=1), rule=FILLED))
    b.words("ziel_zahl", x + 18, y + 16, w - 51, color=MUTED, align="right", lines=1, layer=4)
    b.zone("ziel_tipp", x + 18, y + 13, w - 48, 15, press=False, look=None)
    b.knob("ziel_danach", x + w - 27, y + 13, 15, 15, icon=(f"{HOME}/zeichen_rechts", 7))
    for i in range(3):
        sign(b, f"mission{i}", x + i * 59, y + 33, 58, 16, wide=170)
    b.words("spione_text", x, y + 55, w - 12, color=MUTED, lines=3)
    return b


def sign(b: Board, name: str, x, y, w, h, wide=150, scale=1, layer=5, picture=0) -> None:
    """Ein Knopf, dessen Wort und Hinweis vom Script kommen: Das Wort steht im Platz `name` (§c§0 Holz, §c§3 golden, §c§4 stumpf), Hinweis und Klick in `name_tipp`; `picture`: Größe eines
    Bilds vor dem Wort."""
    side = picture + 3 if picture else 0
    looks = [b.still(b.drawn(look, w, h), "100%", "100%", layer=1, name=look, rule=f"(('%.6s' * #form_button_text) = '§c§{n}')") for look, n in (("holz", 0), ("holz_gold", 3), ("holz_zu", 4))]
    word = lambda name, color, rule, **more: {f"{name}@kaw_gitter.knopftext": {**next(iter(b.label(f"100% - {4 + side}px", x=2 + side, color=color, align="center", layer=3, middle=True, scale=scale, lines=1, **more).values())), "bindings": when(rule)}}
    b.put(b.cell(name, x, y, w, h, *looks, *([b.art(picture, picture, 4, (h - picture) // 2, 4)] if picture else []), word("wort", CREAM, UNCHOSEN, shadow=True), word("wahl", INK, CHOSEN), rule=FILLED, night=True, layer=layer))
    b.zone(f"{name}_tipp", x, y, w, h, look="kante", wide=wide, layer=layer + 3)


def council(ctx) -> Board:
    """Links der Herr und seine Mitregenten, rechts, wer gerade am Banner steht – oder was ein Mitregent darf."""
    b = town(ctx, "rat", "§w§6")
    b.said(f"{TOWN}.council.rulers", 15, 57, 176, color=MUTED, lines=1)
    b.line(14, 68, 180)
    b.line(200, 57, 1, 146)
    b.words("rechts_titel", 208, 57, 180, color=MUTED, lines=1)
    b.line(206, 68, 182)
    for i in range(8):
        y = 71 + i * 17
        b.put(b.cell(f"wer{i}", 14, y, 180, 16, b.still(b.drawn("streif", 180, 16, lambda: Image.new("RGBA", (180, 16), (255, 246, 220, 60))), 180, 16, layer=1, name="streif"),
                     b.still("textures/ui/icon_steve", 12, 12, 2, 2, 2, "kopf"), b.label(100, x=18, y=4, lines=1), rule=FILLED))
        b.words(f"amt{i}", 84, y + 4, 88, color=MUTED, align="right", lines=1)
        b.knob(f"weg{i}", 176, y, 18, 16, icon=(f"{HOME}/zeichen_weg", 8), wide=150)
    for i in range(7):
        y = 71 + i * 17
        b.put(b.cell(f"gast{i}", 206, y, 182, 16, b.still("textures/ui/icon_steve", 12, 12, 2, 2, 2, "kopf"), b.label(98, x=18, y=4, lines=1), rule=FILLED))
        b.knob(f"ernennen{i}", 322, y, 66, 15, key=f"{TOWN}.council.appoint", wide=150)
    b.words("allein", 17, 92, 174, color=MUTED, lines=6)
    b.words("rechts", 208, 74, 180, color=MUTED, lines=11)
    b.knob("abtreten", 262, 186, 126, 16, key=f"{TOWN}.council.resign", wide=170)
    b.line(14, 207, 374)
    b.words("regeln", 17, 211, 368, color=MUTED, lines=3)
    return b


def realms(ctx) -> Board:
    """Die Reiche der anderen Spieler: Name, Herr und wie es steht; rechts, was man gerade tun kann."""
    b = town(ctx, "reiche", "§w§7")
    b.said(f"{TOWN}.realms.title", 15, 57, 200, color=MUTED, lines=1)
    b.words("selbst", 180, 57, 206, color=(138, 90, 16), align="right", lines=1)
    b.line(14, 68, 374)
    b.words("leer", 18, 76, 366, color=MUTED, lines=6)
    for look, fill in (("frieden", (255, 246, 220, 40)), ("krieg", (176, 58, 46, 46)), ("angebot", (242, 201, 76, 76))):
        image = Image.new("RGBA", (374, 22), fill)
        if look != "frieden":
            ImageDraw.Draw(image).rectangle((0, 0, 1, 21), fill=(224, 176, 74, 255) if look == "angebot" else (160, 40, 24, 255))
        Board.made[f"reich_{look}"] = image
    for i in range(5):
        y = 71 + i * 24
        b.picture(f"feld{i}", 14, y, 374, 22, layer=1)
        b.put(b.cell(f"reich{i}", 14, y, 200, 22, b.still("textures/ui/icon_steve", 14, 14, 4, 4, 2, "kopf"), b.label(180, x=22, y=2, lines=2), rule=FILLED))
        for k in range(3):
            sign(b, f"tat{i}_{k}", 384 - (3 - k) * 56, y + 3, 54, 16, wide=170, scale=.9)
    b.line(14, 196, 374)
    b.words("regeln", 17, 200, 368, color=MUTED, lines=4)
    return b


def crown(ctx) -> Board:
    """Die Krönung: was dafür noch fehlt, rechts groß die Krone und die Anrede."""
    b = town(ctx, "krone", "§w§8")
    b.words("titel", 17, 60, 240, lines=1)
    b.words("text", 17, 73, 244, color=MUTED, lines=4)
    for i in range(5):
        b.words(f"zeichen{i}", 17, 120 + i * 14, 12, lines=1)
        b.words(f"schritt{i}", 31, 120 + i * 14, 232, lines=1)
    b.words("bereit", 17, 196, 244, color=(46, 107, 46), lines=3)
    crown_art = Image.open(ctx.source(f"assets/{MOD}/textures/item/gemstone_crown.png")).convert("RGBA")
    b.pasted(crown_art.crop((0, 0, crown_art.width, crown_art.width)), 298, 66, (48, 48))
    b.words("fertig", 268, 120, 116, color=(140, 95, 22), align="center", lines=3)
    b.said(f"{TOWN}.crown.address", 270, 156, 116, color=MUTED, lines=2)
    b.knob("koenig", 270, 172, 54, 17, key="message.kingdomsatwar.crown.king", gold=True)
    b.knob("koenigin", 328, 172, 54, 17, key="message.kingdomsatwar.crown.queen", gold=True)
    b.words("ruf", 17, 226, 366, color=MUTED, lines=1)
    return b


# ------------------------------------------------------------------------------------------------------------ Handel (client/town/TradeScreen.java)
OFFERS = 8


def trade(ctx) -> Board:
    """Links die Angebote – was man gibt, ein Pfeil, was man bekommt –, rechts Börse, Geduld des Händlers und Ansehen. (Java rollt mit dem Mausrad; hier blättert man, denn nach jedem Handel
    kommt das Fenster neu, und ein gerolltes finge wieder oben an.)"""
    b, w, h = Board("handel", "§w§9", parchment(ctx)), 262, 21
    b.head(picture=True, right="beruf")
    back = b.drawn("angebot", w, h, lambda: card_image(w, h))
    for i in range(OFFERS):
        x, y = 10, 31 + 23 * i
        b.put(b.cell(f"gibt{i}", x, y, w, h, b.still(back, w, h, layer=1, name="karte"), b.art(16, 16, 4, 2, 2), b.label(100, x=24, lines=2, scale=.8, middle=True), b.still(b.drawn("pfeil", 9, 7, arrow), 9, 7, 126, 7, 2, "pfeil"), rule=FILLED))
        # (ein Betrag steht in voller Größe, denn die Münzen sind Schriftzeichen; ein langer Name bekommt zwei kleine Zeilen)
        b.words(f"zahlt{i}", x + 6, y + 6, 116, lines=1)
        b.put(b.cell(f"nimmt{i}", x + 140, y, 122, h, b.art(16, 16, 0, 2, 2), b.label(82, x=19, lines=2, scale=.8, middle=True), rule=FILLED))
        b.words(f"bringt{i}", x + 142, y + 6, 100, lines=1)
        b.zone(f"tausch{i}", x, y, w, h, wide=106)
        b.knob(f"viel{i}", x + w - 19, y + 3, 16, 15, icon=(f"{HOME}/zeichen_mehr", 8), wide=70)
    leaves(b, 222, 272)
    Board.made["laden_zu"] = Image.new("RGBA", (4, 4), (230, 211, 168, 205))
    b.put(b.cell("zu", 10, 31, w, 182, b.still(f"{HOME}/laden_zu", w, 182, layer=1, name="schleier"), b.label(w - 20, x=10, align="center", layer=2, middle=True, lines=4), rule=FILLED, layer=12))
    b.line(276, 34, 1, 202)
    x, w = 282, 108
    b.words("boerse", x, 34, w, lines=1)
    for i, coin in enumerate(("gold", "silver", "bronze")):
        b.put(b.fixed(f"muenze{i}", f"{ICONS}/{coin}_coin", 18, 18, x + 6 + i * 36, 46))
        b.words(f"geld{i}", x + i * 36, 66, 30, align="center", lines=1)
    b.line(x, 79, w)
    b.words("frei", x, 84, w, color=(46, 107, 46), lines=2)
    b.words("rest", x, 84, w, lines=8)
    b.put(b.cell("rest_balken", x, 116, w, 6, b.still(b.drawn("rinne", w, 6, lambda: flat(w, 6, (140, 118, 80), (201, 180, 138))), w, 6, layer=1, name="rinne"), {"feld": {"type": "panel", "size": [w - 2, 4], "layer": 2, "controls": [
        {f"balken@{SPACE}.balken": {}}]}}, rule=FILLED))
    b.words("pause", x, 126, w, color=MUTED, lines=4)
    b.said(f"{TOWN}.reputation", x, 168, w, color=MUTED, lines=1)
    b.words("ansehen", x, 179, w, lines=1)
    b.words("rabatt", x, 190, w, color=MUTED, lines=1)
    for i in range(2):
        b.knob(f"mehr{i}", x, 204 + 18 * i, w, 16, scale=.8)
    b.notice(223)
    return b


def arrow() -> Image.Image:
    return drawing("....#.... .....##.. ......##. ######### ......##. .....##.. ....#....", {"#": MUTED})


# ------------------------------------------------------------------------------------------------------------
def every(ctx) -> list:
    faces(ctx)
    umbrers(ctx)
    moods()
    signs()
    boards_war.soldiers(ctx)
    return [overview(ctx), hire(ctx), residents(ctx), build(ctx), buildings(ctx), reign(ctx), council(ctx), realms(ctx), crown(ctx), trade(ctx), boards_hero.character(ctx), boards_hero.abilities(ctx), boards_hero.wheel(ctx),
            boards_quest.quests(ctx), boards_quest.chains(ctx), boards_start.start(ctx), boards_start.lobby(ctx), boards_start.group(ctx), boards_war.table(ctx), boards_war.mercenaries(ctx),
            boards_fish.waters(ctx), boards_fish.kinds(ctx), boards_fish.bag(ctx), *boards_court.every(ctx), *boards_misc.every(ctx), boards_worn.worn(ctx),
            *boards_craft.every(ctx), boards_kitchen.book(ctx)]


def table(ctx) -> str:
    """Zahlen, die das Script braucht."""
    return (f"/** Bilder dieser Fenster; so viele Bauten passen auf eine Seite, so viele Angebote in den Handel. */\n"
            f'export const ART = "{HOME}/", BUILD_SPOTS = {SPOTS}, OFFERS = {OFFERS}, FISH_SPOTS = {boards_fish.FISH}, BAG_SPOTS = {boards_fish.BAG}, RIDERS = {boards_court.RIDERS};\n'
            f"/** Gewässer mit langem Namen: Sie stehen im Fischbuch in kleiner Schrift. */\nexport const LONG_WATERS = new Set({json.dumps(boards_fish.long_names(ctx))});\n"
            + boards_kitchen.table())


__all__ = ["every", "table", "GOLD", "RIBBON", "INK", "share", "blend", "paper_ui"]
