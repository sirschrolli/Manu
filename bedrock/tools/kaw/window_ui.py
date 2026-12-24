"""Die übrigen gezeichneten Fenster – Hauptmenü mit Kacheln, Listen, Lesefenster, die Frage nach der Größe – und die Wurzel, an der alle hängen
(rp/ui/kaw_fenster.json): Zu jedem Formular entsteht nur die eine Seite, deren Kennzeichen am Anfang seines Titels steht. An allen anderen Formularen hängen
vier leere Bausteine, sonst nichts.

Jede Seite gibt es in drei Größen (`SIZES`): einmal, anderthalbmal und doppelt so groß. Kein Bildschirm verrät einem Paket, wie groß seine Oberfläche ist;
darum fragt hero/look.js einmal danach."""
import json
import math
import re

from PIL import Image, ImageDraw

from .common import BEDROCK
from .hero_ui import FLAT, SIDE, WINDOW, corners, golden, mix, save, side_column

HOME = "textures/kaw/gui/fenster"
VEIL = "§b§a§u"
#: Name -> (Endung der Namensräume, Zeichen im Kennzeichen, Vergrößerung)
SIZES = {"normal": ("", "§1", 1), "big": ("_gross", "§2", 1.5), "huge": ("_riesig", "§3", 2)}
#: Kacheln des Hauptmenüs: Spalten, Reihen, linke obere Ecke, Abstand, Größe
COLUMNS, ROWS, START, STEP, TILE = 4, 4, (5, 5), (59, 59), (57, 48)
ROW_NAMES = ["hero", "story", "realm", "more"]
FIRST_TILE = 1


def art(ctx) -> None:
    wide, high = WINDOW
    base, pen = golden()
    pen.rectangle((6, 6, SIDE[0] * FLAT - 5, high * FLAT - 7), fill=(20, 16, 32))
    side = SIDE[0] * FLAT - 3
    pen.rectangle((side, 6, wide * FLAT - 7, high * FLAT - 7), fill=(24, 19, 38))
    pen.rectangle((side, 6, wide * FLAT - 7, 28 * FLAT), fill=(34, 26, 50))
    pen.line((side - 1, 6, side - 1, high * FLAT - 7), fill=(120, 88, 38))
    pen.line((side, 28 * FLAT, wide * FLAT - 7, 28 * FLAT), fill=(120, 88, 38))
    corners(pen)
    save(ctx, "liste", base, HOME)
    base, pen = golden()
    pen.rectangle((6, 6, wide * FLAT - 7, high * FLAT - 7), fill=(22, 17, 35))
    pen.rectangle((6, 6, wide * FLAT - 7, 24 * FLAT), fill=(34, 26, 50))
    pen.line((6, 24 * FLAT, wide * FLAT - 7, 24 * FLAT), fill=(120, 88, 38))
    corners(pen)
    save(ctx, "lesen", base, HOME)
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
    save(ctx, "strich", Image.new("RGB", (8, 2), (104, 82, 52)), HOME)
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
    """Zeichen für die Einstellungen: Schalter an und aus, weiter, gewählt, ein Zahnrad, die Steuerung. Vierfach gemalt, dann verkleinert."""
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

    for name, paint in {"schalter_an": switch(True), "schalter_aus": switch(False), "weiter": onward, "gewaehlt": chosen, "zahnrad": wheel, "steuerung": pad}.items():
        save(ctx, name, drawing(paint), HOME)


#: Farbe der Vergleichsrahmen
LINES = {"big": (242, 193, 78), "huge": (232, 84, 70)}


def menu_screen() -> dict:
    cells, names = [], []
    for row, name in enumerate(ROW_NAMES):
        y = START[1] + row * STEP[1]
        names.append({f"reihe_{name}": {"type": "label", "text": f"kaw.hub.row.{name}", "color": [0.86, 0.78, 0.56], "font_scale_factor": 0.8, "layer": 1, "size": [200, 8],
                                        "anchor_from": "top_left", "anchor_to": "top_left", "offset": [START[0] + 2, y + 1]}})
        for column in range(COLUMNS):
            cells.append({f"kachel{row}{column}@kaw_gitter.kachel": {"collection_index": FIRST_TILE + row * COLUMNS + column, "$t": list(TILE), "offset": [START[0] + column * STEP[0], y + 9]}})
    corner = {"anchor_from": "top_left", "anchor_to": "top_left"}
    frames = []
    for name, (_, _, times) in SIZES.items():
        if times == 1:
            continue
        wide, high = round(WINDOW[0] * times), round(WINDOW[1] * times)
        frames += [{f"rahmen_{name}": {"type": "image", "keep_ratio": False, "texture": f"{HOME}/rahmen_{name}", "size": [wide, high], "layer": 1}},
                   {f"name_{name}": {"type": "label", "text": f"kaw.hero.windows.{name}", "color": [round(c / 255, 2) for c in LINES[name]], "shadow": True, "layer": 2, "offset": [0, 12 - high // 2]}}]
    panel = {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons"}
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
        "groesse": {"type": "panel", "size": list(WINDOW), "controls": [
            *frames,
            {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/lesen", "layer": 3}},
            {"titel": {"type": "label", "layer": 4, "text": "#title_text", "localize": False, "color": [1, 0.87, 0.55], "shadow": True, "size": [350, "default"], **corner, "offset": [12, 8],
                       "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}},
            {"schliessen@kaw_gitter.schliessen": {"layer": 6}},
            {"ruhe@kaw_gitter.ruhe": {"layer": 3}},
            {"text@kaw_gitter.auskunft": {"offset": [20, 36], "size": [360, "default"], "layer": 5}},
            {"wahl": {**panel, "layer": 5, "controls": [
                {f"wahl{i}@kaw_gitter.kachel": {"collection_index": 1 + i, "$t": list(TILE), "offset": [38 + 89 * i, 180]}} for i in range(4)]}}]},
    }


def pages(ways: list) -> dict:
    """Kennzeichen (ohne Größe) -> Baustein der Seite"""
    out = {f"§m§{i}": f"kaw_baum.seite_{name}" for i, name in enumerate(ways)}
    return {**out, "§g§0": "kaw_zubehoer.seite", "§h§0": "kaw_menue.seite", "§n§0": "kaw_gitter.liste", "§n§1": "kaw_gitter.lesen"}


def root(ways) -> dict:
    """Die Wurzel hängt an JEDEM Formular, auch an fremden, und ist darum fast nichts: ein Feld ohne Größe, das den Text liest (die Seiten holen ihn sich dort),
    und ein Verteiler. Er schlägt den Anfang des Titels in seinem Verzeichnis nach (#collection_length bekommt die Rolle, die dort steht) und erzeugt genau diese
    Seite. Steht der Titel nicht darin, entsteht nichts. Ein Farbzeichen hat drei Bytes, das ganze Kennzeichen achtzehn."""
    book, roles = {}, {}
    for name, (tail, sign, _) in SIZES.items():
        for mark, page in [*pages(ways).items(), *([("§s§0", "kaw_menue.groesse")] if name == "normal" else [])]:
            space, part = page.split(".")
            role = f"{part}{tail}" if space != "kaw_menue" else f"menue_{part}{tail}"
            if space == "kaw_zubehoer":
                role = f"zubehoer{tail}"
            book[f"#{VEIL}{sign}{mark}"], roles[role] = [role], f"@{space}{tail}.{part}"
    return {"namespace": "kaw_fenster", "fenster": {"type": "panel", "size": [0, 0], "layer": 2, "controls": [
        {"quelle": {"type": "panel", "size": [0, 0], "bindings": [{"binding_name": "#form_text", "binding_condition": "always"}]}},
        {"verteiler": {
            "type": "collection_panel", "size": [0, 0], "layer": 1, "factory": {"name": "kaw_seiten", "control_ids": roles}, "property_bag": book,
            "bindings": [{"binding_name": "#title_text", "binding_condition": "always"},
                         {"binding_type": "view", "binding_condition": "always", "source_property_name": "('#' + ('%.18s' * #title_text))", "target_property_name": "#collection_length"}]}}]}}


# ------------------------------------------------------------------------------------------------------------ größer
KEEP = {"uv", "uv_size", "color", "collection_index", "layer", "duration", "from", "to", "default_focus_precedence", "alpha"}


def whole(number: float):
    """Ganze Zahlen ohne Komma, sonst höchstens zwei Stellen."""
    return int(number) if number == int(number) else round(number, 2)


def grown(value, spaces, tail: str, times: float, key=""):
    """Dieselbe Oberfläche, `times`-mal so groß: alle Maße und Schriften, dazu die eigenen Bausteine aus dem Namensraum mit derselben Endung."""
    if isinstance(value, dict):
        out = {}
        for k, v in value.items():
            name, at, base = k.partition("@")
            out[f"{name}{at}{rename(base, spaces, tail)}"] = grown(v, spaces, tail, times, name if name.startswith("$") or not at else "")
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
    ways = [key[6:] for key in json.loads((ctx.rp / "ui/kaw_baum.json").read_text(encoding="utf-8")) if key.startswith("seite_")]
    ctx.write("rp", "ui/kaw_menue.json", menu_screen())
    ctx.write("rp", "ui/kaw_fenster.json", root(ways))
    screens = {"kaw_gitter": json.loads((BEDROCK / "rp/ui/kaw_gitter.json").read_text(encoding="utf-8"))}
    screens.update({name: json.loads((ctx.rp / f"ui/{name}.json").read_text(encoding="utf-8")) for name in ("kaw_baum", "kaw_zubehoer", "kaw_menue")})
    for tail, _, times in SIZES.values():
        for name, screen in screens.items() if tail else ():
            big = {k: v for k, v in grown(screen, set(screens), tail, times).items() if k not in ("stehenbleiben", "groesse")}
            big["namespace"] = f"{name}{tail}"
            for key, own in big.items():
                if key.startswith("schliessen@"):                                 # Mojangs Kreuz ist 21 groß, sein Bild 15
                    own.update({"size": [whole(21 * times)] * 2, "$close_button_panel_size": [whole(15 * times)] * 2})
            ctx.write("rp", f"ui/{name}{tail}.json", big)
    ctx.report(f"{len(pages(ways))} gezeichnete Seiten in {len(SIZES)} Größen")
    marks = {"tree": "§m", "worn": "§g§0", "hub": "§h§0", "list": "§n§0", "read": "§n§1", "size": "§s§0"}
    return ("// Kennzeichen und Plätze der gezeichneten Fenster (rp/ui/kaw_fenster.json) – erzeugt von tools/kaw/window_ui.py, nicht von Hand ändern.\n"
            f'export const VEIL = "{VEIL}", SIZE = {json.dumps({name: sign for name, (_, sign, _) in SIZES.items()}, ensure_ascii=False)};\n'
            f'export const PAGES = {json.dumps(marks, ensure_ascii=False)};\n'
            f"/** Kacheln des Hauptmenüs: Reihen zu je COLUMNS Plätzen, der erste Knopf; dahinter Kopf- und Fußzeile. */\n"
            f"export const COLUMNS = {COLUMNS}, ROWS = {ROWS}, FIRST_TILE = {FIRST_TILE};\n")
