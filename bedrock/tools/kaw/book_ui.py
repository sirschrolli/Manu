"""Die Chronik des Siegels als aufgeschlagenes Buch, wie die Java-Mod sie zeichnet (client/story/ChronicleScreen): links das Verzeichnis der Kapitel – ein Haken: geschafft, ein Pfeil:
hier geht es weiter, ein Schloss: noch verborgen –, darunter die sechs Zeichen des Siegels; rechts das aufgeschlagene Kapitel mit Zielen und Hinweisen, einer Zierlinie und der Erzählung
(sie rollt). Alles steht dort, wo es in Java steht, nur um ein Viertel weiter auseinander: So bleibt die Schrift so groß wie in den übrigen Fenstern.

Was es nur in Bedrock gibt – Wegweiser, Orte, Bosse, nächste Schritte, Hilfe, Verlorenes –, steckt als Lesezeichen am rechten Rand, „Zurück“ links unten. Was ein Lesezeichen ist, sagt ein
Schildchen, sobald die Maus oder die Auswahl des Controllers darauf steht.

    grid(player, { page: PAGES.book, title, body, cells })        story/book.js; `body` ist die Erzählung, alles andere hat seinen Platz (BOOK in data/windows.js)"""
import json

from PIL import Image, ImageDraw

from .common import MOD
from .hero_ui import FLAT, QUIT, mix, save

HOME = "textures/kaw/gui/fenster"
#: Kennzeichen: für die Wurzel (window_ui.pages) und für das Script (data/windows.js, PAGES)
MARKS = {"book": "§i§0"}
PAGES = {MARKS["book"]: "kaw_chronik.chronik"}
#: Das Buch; um so viel ist es größer als in Java (320 × 200)
SIZE, GROWN = (400, 250), 1.25
#: Wie viele Kapitel, Zeichen des Siegels und Lesezeichen es gibt und auf welchem Platz sie anfangen
CHAPTERS, SIGNS, TABS = 11, 6, 7
PLACES = {"back": 0, "chapters": 1, "signs": 12, "seal": 18, "label": 19, "title": 20, "goals": 21, "tabs": 22, "count": 29}
NUMERALS = [f"chapter.{MOD}.label.prolog", "I", "II", "III–VIII", "IX", "X", "XI", "XII", "XIII", "XIV", f"chapter.{MOD}.label.epilog"]
#: Tinten wie in Java
INK, MUTED, RED, GOLD = ([round(c / 255, 3) for c in tint] for tint in ((58, 36, 20), (122, 98, 72), (122, 30, 18), (148, 96, 14)))
#: Linke Seite: linker Rand, Breite, erste Zeile, Zeilenhöhe; rechte Seite: linker Rand, Oberkante und Unterkante des Texts
LEFT, WIDE, FIRST, HIGH, RIGHT, TOP, LOW = 25, 160, 47, 14, 215, 61, 233
#: Lesezeichen: Größe, erste Oberkante, Abstand; das Schildchen
TAB, TAB_TOP, TAB_STEP, SIGN = (32, 23), 31, 27, (166, 40)
CLOTH = [(122, 30, 18), (32, 70, 112), (46, 98, 58), (138, 92, 22), (86, 44, 118), (28, 98, 104), (104, 62, 34)]
#: Reihenfolge der Zeichen im Bild (DragonType) und im Siegelkreis (SealCircleLayout.RING)
ELEMENTS = ["fire", "ice", "lightning", "nature", "earth", "water"]
corner = {"anchor_from": "top_left", "anchor_to": "top_left"}
word = {"binding_name": "#form_button_text", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"}


# ------------------------------------------------------------------------------------------------------------ Bilder
def larger(image: Image.Image, wide=None, high=None) -> Image.Image:
    """Punkt für Punkt vergrößert: erst fünfmal so groß, dann die Hälfte – so sind auch bei zweieinhalb Bildpunkten je Punkt alle Kanten scharf."""
    big = image.resize((image.width * 5, image.height * 5), Image.NEAREST)
    return big.resize((wide or big.width // 2, high or big.height // 2), Image.BOX)


def ribbon(tint: tuple, lit: bool) -> Image.Image:
    """Ein Lesezeichen aus Stoff: Naht oben und unten, am Ende eingeschnitten."""
    wide, high = TAB[0] * FLAT, TAB[1] * FLAT
    out, face = Image.new("RGBA", (wide, high)), mix(tint, (255, 236, 196), 0.22) if lit else tint
    shape = [(0, 0), (wide - 1, 0), (wide - 9, high // 2), (wide - 1, high - 1), (0, high - 1)]
    pen = ImageDraw.Draw(out)
    pen.polygon(shape, fill=face)
    for y in range(0, high, FLAT):                                                 # Gewebe
        for x in range(y // FLAT % 2 * FLAT, wide, 2 * FLAT):
            if out.getpixel((x, y))[3]:
                pen.rectangle((x, y, x + FLAT - 1, min(high, y + FLAT) - 1), fill=mix(face, (0, 0, 0), 0.07))
    solid = out.getchannel("A").point(lambda a: 255 if a else 0)
    for y in (2 * FLAT, high - 3 * FLAT):
        for x in range(FLAT, wide - 6 * FLAT, 3 * FLAT):
            pen.rectangle((x, y, x + 2 * FLAT - 1, y + 1), fill=mix(face, (255, 214, 130), 0.55))
    shade = Image.new("RGBA", (wide, high))                                        # am Buch liegt es im Schatten
    for x in range(7 * FLAT):
        ImageDraw.Draw(shade).line((x, 0, x, high), fill=(0, 0, 0, 120 - x * 120 // (7 * FLAT)))
    out.alpha_composite(shade)
    pen.line([*shape, shape[0]], fill=mix(tint, (0, 0, 0), 0.6) if not lit else (242, 205, 120), width=2)
    out.putalpha(solid)
    return out


def art(ctx) -> None:
    whole = Image.open(ctx.source(f"assets/{MOD}/textures/gui/chronicle.png")).convert("RGBA")
    base, line = larger(whole.crop((0, 0, 320, 200))), larger(whole.crop((320, 94, 430, 101)))
    for x, y in ((LEFT + WIDE / 2, 28 * GROWN), (RIGHT + WIDE / 2, 38 * GROWN)):    # unter beiden Überschriften
        base.alpha_composite(line, (round(x * FLAT - line.width / 2), round(y * FLAT)))
    save(ctx, "chronik", base, HOME)
    save(ctx, "chronik_zier", line, HOME)
    for name, y in (("chronik_zeile", 200), ("chronik_zeile_an", 220)):
        save(ctx, name, whole.crop((0, y, 136, y + 18)).resize(((WIDE + 10) * FLAT, HIGH * FLAT), Image.BILINEAR), HOME)
    for i, name in enumerate(("haken", "pfeil", "schloss")):
        save(ctx, f"chronik_{name}", larger(whole.crop((320 + 10 * i, 0, 329 + 10 * i, 9)), 22, 22), HOME)
    for i, name in enumerate(ELEMENTS):
        for tail, y in (("", 12), ("_aus", 25)):
            save(ctx, f"chronik_{name}{tail}", larger(whole.crop((320 + 13 * i, y, 332 + 13 * i, y + 12))), HOME)
    for i, tint in enumerate(CLOTH):
        save(ctx, f"chronik_band{i}", ribbon(tint, False), HOME)
        save(ctx, f"chronik_band{i}_an", ribbon(tint, True), HOME)
    save(ctx, "chronik_zurueck", ribbon((74, 48, 30), False).transpose(Image.FLIP_LEFT_RIGHT), HOME)
    save(ctx, "chronik_zurueck_an", ribbon((74, 48, 30), True).transpose(Image.FLIP_LEFT_RIGHT), HOME)
    save(ctx, "chronik_zu", ribbon((74, 48, 30), False), HOME)                     # unter dem Kreuz: Vor hellem Himmel sähe man es sonst kaum
    paper = larger(whole.crop((18, 40, 18 + 133, 40 + 32)), SIGN[0] * FLAT, SIGN[1] * FLAT)
    pen = ImageDraw.Draw(paper)
    for inset, tint in ((0, (44, 24, 12)), (1, (44, 24, 12)), (2, (176, 128, 56)), (3, (176, 128, 56))):
        pen.rectangle((inset, inset, paper.width - 1 - inset, paper.height - 1 - inset), outline=tint)
    save(ctx, "chronik_schild", paper, HOME)


# ------------------------------------------------------------------------------------------------------------ Oberfläche
def shown(rule: str) -> list:
    return [word, {"binding_type": "view", "binding_condition": "always", "source_property_name": rule, "target_property_name": "#visible"}]


def picture(name: str, **more) -> dict:
    return {"type": "image", "keep_ratio": False, "texture": f"{HOME}/{name}", "size": ["100%", "100%"], **more}


def written(size: list, at: list, color=INK, **more) -> dict:
    """Der Text eines Platzes."""
    return {"wort@kaw_gitter.knopftext": {"size": size, "offset": at, "color": color, "layer": 5, **corner, **more}}


def place(name: str, number: int, at: tuple, size: tuple, *controls) -> dict:
    return {name: {"type": "panel", "size": list(size), **corner, "offset": list(at), "collection_index": number, "controls": list(controls)}}


def row(i: int) -> dict:
    """Eine Zeile des Verzeichnisses: §a – man kann sie aufschlagen, §c§1 – sie ist aufgeschlagen, §c§2 – noch verborgen."""
    number = lambda color, rule: {"type": "label", "text": NUMERALS[i], "color": color, "font_scale_factor": 0.75, "text_alignment": "right", "size": [38, "default"], "layer": 5,  # noqa: E731
                                  "anchor_from": "left_middle", "anchor_to": "left_middle", "offset": [0, 0.5], "bindings": shown(rule)}
    return place(f"zeile{i}", PLACES["chapters"] + i, (LEFT - 5, FIRST + i * HIGH), (WIDE + 10, HIGH),
                 {"hier": picture("chronik_zeile", layer=1, bindings=shown("(('%.6s' * #form_button_text) = '§c§1')"))},
                 {"taste@kaw_gitter.taste": {"layer": 2, "controls": [{"hover": picture("chronik_zeile_an", layer=1)}]}},
                 {"ziffer": number(GOLD, "(not (('%.6s' * #form_button_text) = '§c§2'))")}, {"ziffer_zu": number(MUTED, "(('%.6s' * #form_button_text) = '§c§2')")},
                 written([112, 10], [43, 2]),
                 {"stand@kaw_gitter.knopfbild": {"size": [11, 11], "offset": [152, 1.5], "layer": 4}})


def tab(name: str, number: int, at: tuple, looks: str, sign_at: list, **keys) -> dict:
    """Ein Lesezeichen und sein Schildchen."""
    icon = {"bild@kaw_gitter.knopfbild": {"size": [16, 16], "offset": [6 if sign_at[0] < 0 else 10, 3.5], "layer": 3}}
    plate = {"schild": {**picture("chronik_schild", layer=40, controls=[{"text@kaw_gitter.knopftext": {
        "size": [SIGN[0] - 16, "default"], "max_size": [SIGN[0] - 16, SIGN[1] - 6], "color": INK, "layer": 1, "anchor_from": "left_middle", "anchor_to": "left_middle", "offset": [8, 0]}}]),
        "size": list(SIGN), **corner, "offset": sign_at}}
    base = "leistentaste" if number == PLACES["back"] else "taste"                  # (den Platz für „Zurück“ füllt core/menu.js mit eigenem Zeichen)
    return place(name, number, at, TAB, {f"taste@kaw_gitter.{base}": {"layer": 2, "default_control": "default", **keys, "controls": [
        {"default": picture(looks, layer=1)}, {"hover": picture(f"{looks}_an", layer=1, controls=[plate])}, icon]}})


def scroll(inside: str, rule: str, settings: dict) -> dict:
    """Die rechte Seite; es gibt sie zweimal, denn Prolog und Epilog haben keine Ziele."""
    return {"type": "panel", "size": [WIDE + 14, LOW - TOP], **corner, "offset": [RIGHT - 4, TOP], "layer": 2, "collection_index": PLACES["goals"], "bindings": shown(rule), "controls": [
        {"rolle@common.scrolling_panel": {**settings, **corner, "size": ["100%", "100%"], "$scrolling_content": f"kaw_chronik.{inside}"}}]}


def screen(settings: dict) -> dict:
    """`settings`: das Rollfeld aller Fenster (window_ui.SCROLL)."""
    tale = {"sage": {"type": "panel", "size": ["100%", "100%c"], "controls": [{"text@kaw_gitter.auskunft": {"size": ["100% - 6px", "default"], "offset": [2, 0], "color": INK}}]}}
    column = {"type": "stack_panel", "orientation": "vertical", "size": ["100% - 4px", "100%c + 6px"], **corner, "collection_name": "form_buttons"}
    center = {"text_alignment": "center"}
    return {"namespace": "kaw_chronik",
            "mit_zielen": {**column, "controls": [
                {"ziele": {"type": "panel", "size": ["100%", "100%c"], "collection_index": PLACES["goals"], "controls": [
                    {"wort@kaw_gitter.knopftext": {"size": ["100% - 6px", "default"], "offset": [2, 0], "color": INK, "layer": 1, **corner}}]}},
                {"zier": {"type": "panel", "size": ["100%", 19], "controls": [{"linie": {**picture("chronik_zier"), "size": [138, 9]}}]}}, tale]},
            "nur_sage": {**column, "controls": [tale]},
            # die Seite ist um die Lesezeichen links und rechts breiter als das Buch
            "chronik": {"type": "panel", "size": [SIZE[0] + 2 * TAB[0], SIZE[1]], "controls": [{"buch": {"type": "panel", "size": list(SIZE), "controls": [
                {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/chronik", "layer": 1}},
                {"titel": {"type": "label", "text": "#title_text", "localize": False, "color": RED, **center, "layer": 3, "size": [WIDE, "default"], **corner, "offset": [LEFT, 21],
                           "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}},
                {"kreuz": {"type": "panel", "size": [27, 24], **corner, "offset": [SIZE[0] - 2, 5], "layer": 5, "controls": [
                    {"band": {**picture("chronik_zu"), "size": list(TAB), **corner, "offset": [-2, 1.5]}}, {"schliessen@kaw_gitter.schliessen": {"layer": 1}}]}},
                {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
                {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 2, "controls": [
                    *map(row, range(CHAPTERS)),
                    *(place(f"zeichen{i}", PLACES["signs"] + i, (LEFT + WIDE // 2 - 50 + 17 * i, 204), (15, 15), {"bild@kaw_gitter.knopfbild": {"size": ["100%", "100%"], "layer": 2}}) for i in range(SIGNS)),
                    place("siegel", PLACES["seal"], (LEFT - 5, 221), (WIDE + 10, 10), written(["100%", "default"], [0, 0], MUTED, **center)),
                    place("marke", PLACES["label"], (RIGHT, 20), (WIDE, 10), written(["100%", "default"], [0, 0], MUTED, **center)),
                    place("name", PLACES["title"], (RIGHT - 6, 33), (WIDE + 12, 12), written(["100%", "default"], [0, 0], RED, **center)),
                    {"seite": scroll("mit_zielen", "(not (#form_button_text = ''))", settings)}, {"seite_ohne": scroll("nur_sage", "(#form_button_text = '')", settings)}]}},
                # Lesezeichen und Schildchen liegen über allem anderen
                {"baender": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 6, "controls": [
                    tab("zurueck", PLACES["back"], (4 - TAB[0], 205), "chronik_zurueck", [TAB[0] + 3, (TAB[1] - SIGN[1]) // 2], **QUIT),
                    *(tab(f"band{i}", PLACES["tabs"] + i, (SIZE[0] - 4, TAB_TOP + i * TAB_STEP), f"chronik_band{i}", [-SIGN[0] - 3, (TAB[1] - SIGN[1]) // 2]) for i in range(TABS))]}}]}}]}}


def table() -> str:
    return ("/** Das Buch der Chronik (tools/kaw/book_ui.py): auf welchem Platz was steht. */\n"
            f"export const BOOK = {json.dumps({**PLACES, 'most': TABS})};\n")
