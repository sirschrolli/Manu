"""Ein Gericht der einfachen Küche: links, was es ist und was hineinkommt, rechts die Menge und der rote Knopf „Kochen!“ – die rechte Hälfte des Kochbuchs aus der
Java-Mod (client/kitchen/KitchenScreen), auf ein ganzes Fenster gezogen, damit es am Fernseher lesbar ist. Rahmen, Holz, Leder und Knopf sind aus ihrem Bild
geschnitten (textures/gui/kitchen/book.png).

    grid(player, { page: PAGES.cook, title: Kochstelle, body: Hinweis unter dem Knopf, cells, way: Zurück })        scripts/craft/home.js

Jeder Druck schließt das Formular und bringt ein neues; über einen Realm dauert das eine Viertelsekunde. Darum gibt es Zehnerschritte, „alles“ mit einem Druck, die
Zahlentasten 1 bis 6, und wer auf die Zahl selbst drückt, bekommt einen Regler."""
import json

from PIL import Image, ImageDraw

from .common import MOD
from .hero_ui import WINDOW, save, shortcut
from .paper_ui import stretched

HOME = "textures/kaw/gui/fenster"
#: Plätze im Formular (0 bis 3: die Leiste unten): das Gericht, sein Spiel, bis zu NEEDS Zutaten, zehn und eins weniger, die Zahl, eins und zehn mehr, alles, was es
#: ergibt, Kochen, und statt des Knopfs, warum es nicht geht
NEEDS = 8
ORDER = ("dish", "game", "needs", "less10", "less", "number", "more", "more10", "all", "made", "start", "shut")
SPOTS, _next = {}, 4
for _name in ORDER:
    SPOTS[_name], _next = _next, _next + (NEEDS if _name == "needs" else 1)
SPOTS["count"] = _next
#: So hoch ist das Brett oben, hier beginnt das unten (window_ui.BAR ist die Oberkante ihrer Knöpfe), und dort steht der Balken zwischen den Feldern
TOP, FOOT, POST = 22, 213, 216
#: Die rechte Hälfte: linker Rand und Breite
RIGHT, WIDE = 238, 150
#: Knöpfe: Name -> (Ort, Größe, Taste)
KEYS = {"less10": ((RIGHT, 48), (28, 20), 1), "less": ((RIGHT + 31, 48), (23, 20), 2), "more": ((RIGHT + 96, 48), (23, 20), 3), "more10": ((RIGHT + 122, 48), (28, 20), 4),
        "all": ((RIGHT, 72), (WIDE, 18), 5), "start": ((RIGHT, 110), (WIDE, 30), 6)}
NUMBER = ((RIGHT + 57, 48), (36, 20))
corner = {"anchor_from": "top_left", "anchor_to": "top_left"}
word = {"binding_name": "#form_button_text", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"}
#: Nur da, wenn der Knopf dieses Platzes etwas sagt
filled = [word, {"binding_type": "view", "binding_condition": "always", "source_property_name": "(not (#form_button_text = ''))", "target_property_name": "#visible"}]


def wider(image: Image.Image, wide: int) -> Image.Image:
    """Breiter: In der Mitte kommt ein Stück von dort noch einmal. (Die goldenen Punkte der Kopfleiste stehen drei auseinander; 84 = 28 × 3, so laufen sie durch und bleiben mittig.)"""
    more, half = wide - image.width, image.width // 2
    out = Image.new("RGB", (wide, image.height))
    out.paste(image.crop((0, 0, half, image.height)), (0, 0))
    out.paste(image.crop((half - more // 2, 0, half - more // 2 + more, image.height)), (half, 0))
    out.paste(image.crop((half, 0, image.width, image.height)), (half + more, 0))
    return out


def rows(image: Image.Image, wanted) -> Image.Image:
    """Ein Bild aus diesen Zeilen von `image`: Holz und Leder laufen waagerecht, da fällt eine eingeschobene Zeile nicht auf."""
    out = Image.new("RGB", (image.width, len(wanted)))
    for y, source in enumerate(wanted):
        out.paste(image.crop((0, source, image.width, source + 1)), (0, y))
    return out


def art(ctx) -> None:
    book = Image.open(ctx.source(f"assets/{MOD}/textures/gui/kitchen/book.png")).convert("RGB")
    two, one = book.crop((0, 0, 316, 222)), book.crop((0, 270, 316, 492))
    two.paste(two.getpixel((60, 201)), (130, 201, 156, 202))                                      # (hier stand dort der Balken auf dem Brett)
    base = Image.new("RGB", WINDOW)
    base.paste(rows(wider(one, WINDOW[0]), [*range(0, 210), 208, 207, 206]), (0, 0))
    base.paste(rows(wider(two, WINDOW[0]), [*range(201, 212), *range(8, 19), 9, *range(212, 222)]), (0, FOOT))      # unten: das Brett für „Zurück“, höher als dort
    base.paste(stretched(two.crop((135, 40, 151, 180)), (16, FOOT - TOP), 4), (POST, TOP))
    pen = ImageDraw.Draw(base)
    pen.rectangle((14, 29, 61, 76), fill=(20, 13, 9), outline=(99, 68, 39))                       # das Feld, in dem das Gericht liegt
    pen.rectangle((15, 30, 60, 75), outline=(10, 6, 4))
    pen.line((14, 102, 208, 102), fill=(78, 53, 30))                                             # darunter die Zutaten
    pen.line((14, 103, 208, 103), fill=(18, 12, 8))
    save(ctx, "kochen", base, HOME)
    # Knöpfe aus demselben Holz; der rote ist der aus Java
    red, hover, dull = (book.crop((320, 48 + 20 * i, 400, 68 + 20 * i)) for i in range(3))
    for name, image in (("koch_los", red), ("koch_los_an", hover), ("koch_zu", dull)):
        save(ctx, name, stretched(image, KEYS["start"][1], 5), HOME)
    grain = two.crop((30, 3, 290, 19))
    for name, size in {"klein": KEYS["less"][1], "mittel": KEYS["less10"][1], "breit": KEYS["all"][1]}.items():
        for tail, light, line in (("", 1.35, (150, 104, 48)), ("_an", 1.75, (242, 193, 78))):
            image = stretched(grain, size, 3).point(lambda v, f=light: min(255, int(v * f)))
            pen = ImageDraw.Draw(image)
            pen.rectangle((0, 0, size[0] - 1, size[1] - 1), outline=(10, 6, 4))
            pen.rectangle((1, 1, size[0] - 2, size[1] - 2), outline=line)
            save(ctx, f"koch_{name}{tail}", image, HOME)
    field = Image.new("RGB", NUMBER[1], (18, 12, 8))
    ImageDraw.Draw(field).rectangle((0, 0, NUMBER[1][0] - 1, NUMBER[1][1] - 1), outline=(99, 68, 39))
    save(ctx, "koch_zahl", field, HOME)
    ring = Image.new("RGBA", NUMBER[1])
    ImageDraw.Draw(ring).rectangle((0, 0, NUMBER[1][0] - 1, NUMBER[1][1] - 1), fill=(255, 226, 150, 40), outline=(242, 193, 78, 255))
    save(ctx, "koch_zahl_an", ring, HOME)


def label(x, y, w, scale=1.0, align="left", color=(1, 1, 1), **more) -> dict:
    """Der Text eines Platzes; w: so breit, dann bricht er um."""
    return {"color": list(color), "size": [w, "default"], "font_scale_factor": scale, "text_alignment": align, "layer": 2, **corner, "offset": [x, y], **more}


def place(name: str, x, y, w, h, *controls, **more) -> dict:
    return {name: {"type": "panel", "size": [w, h], **corner, "offset": [x, y], "layer": 2, "collection_index": SPOTS[name], "controls": list(controls), **more}}


def key(name: str) -> dict:
    """Ein Knopf mit seiner Taste klein in der Ecke. Es gibt ihn nur, wenn sein Platz im Formular etwas tut."""
    (x, y), (w, h), number = KEYS[name]
    look = "los" if name == "start" else "breit" if name == "all" else "mittel" if name.endswith("10") else "klein"
    picture = lambda tail: {"type": "image", "keep_ratio": False, "texture": f"{HOME}/koch_{look}{tail}", "size": ["100%", "100%"], "layer": 1}  # noqa: E731
    return {f"{name}@kaw_gitter.taste": {"collection_index": SPOTS[name], "size": [w, h], **corner, "offset": [x, y], "layer": 2, "default_control": "default",
                                         **{k: v for k, v in shortcut(number).items() if k != "$ziffer"}, "controls": [
        {"default": picture("")}, {"hover": picture("_an")},
        {"wort@kaw_gitter.knopftext": {"color": [1, 0.96, 0.84], "shadow": True, "layer": 2, "text_alignment": "center", "font_scale_factor": 1.2 if name == "start" else 1.0}},
        {"ziffer": {"type": "label", "text": f"§r§7{number}", "localize": False, "color": [1, 1, 1], "font_scale_factor": 0.6, "layer": 3, **corner, "offset": [3, 2]}}]}}


def page() -> dict:
    needs = [{f"zutat{i}": {"type": "panel", "size": ["100%", "100%cm + 1px"], "collection_index": SPOTS["needs"] + i, "bindings": filled, "controls": [
        {"mass": {"type": "panel", "size": ["100%", 12]}},
        {"bild@kaw_gitter.knopfbild": {"size": [12, 12], "layer": 1}},
        {"wort@kaw_gitter.knopftext": {**label(16, 2, 178, 0.9)}}]}} for i in range(NEEDS)]
    return {"kochen": {"type": "panel", "size": list(WINDOW), "controls": [
        {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/kochen", "layer": 0}},
        {"titel@kaw_gitter.titel": {"size": [350, 20], "offset": [14, 2], "layer": 3}},
        {"schliessen@kaw_gitter.schliessen": {"layer": 6}}, {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
        {"menge": {"type": "label", "text": f"kitchen.{MOD}.home.amount", "color": [0.91, 0.78, 0.47], "shadow": True, "layer": 2, "size": [WIDE, "default"], "text_alignment": "center", **corner, "offset": [RIGHT, 33]}},
        {"rat@kaw_gitter.auskunft": {"size": [WIDE, "default"], "max_size": [WIDE, FOOT - 150], "font_scale_factor": 0.9, "offset": [RIGHT, 148], "layer": 2}},
        {"leiste@kaw_papier.leiste": {"layer": 3}},
        {"zutaten": {"type": "stack_panel", "orientation": "vertical", "size": [194, "100%c"], **corner, "offset": [15, 107], "layer": 2, "collection_name": "form_buttons", "controls": needs}},
        {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 2, "controls": [
            place("dish", 16, 31, 194, 46, {"bild@kaw_gitter.knopfbild": {"size": [40, 40], "layer": 2, "offset": [2, 2]}}, {"wort@kaw_gitter.knopftext": label(54, 6, 138, 1.0, max_size=[138, 38], shadow=True)}),
            place("game", 16, 81, 194, 16, {"bild@kaw_gitter.knopfbild": {"size": [16, 16], "layer": 2}}, {"wort@kaw_gitter.knopftext": label(20, 4, 172)}),
            place("number", *NUMBER[0], *NUMBER[1],
                  {"feld": {"type": "image", "keep_ratio": False, "texture": f"{HOME}/koch_zahl", "size": ["100%", "100%"], "layer": 1}},
                  {"wort@kaw_gitter.knopftext": {"color": [1, 0.94, 0.72], "shadow": True, "layer": 2, "text_alignment": "center", "font_scale_factor": 1.2}},
                  {"an@kaw_gitter.taste": {"layer": 3, "controls": [{"hover": {"type": "image", "keep_ratio": False, "texture": f"{HOME}/koch_zahl_an", "size": ["100%", "100%"], "layer": 1}}]}}),
            place("made", RIGHT, 95, WIDE, 12, {"wort@kaw_gitter.knopftext": label(0, 1, WIDE, 1.0, "center")}),
            place("shut", RIGHT, 110, WIDE, 30, {"feld": {"type": "image", "keep_ratio": False, "texture": f"{HOME}/koch_zu", "size": ["100%", "100%"], "layer": 1}},
                  {"wort@kaw_gitter.knopftext": {"color": [1, 1, 1], "size": ["100% - 8px", "default"], "max_size": ["100% - 8px", 26], "layer": 2, "text_alignment": "center", "font_scale_factor": 0.9}}, bindings=filled),
            *(key(name) for name in KEYS)]}}]}}


def table() -> str:
    return ("/** Ein Gericht der einfachen Küche (tools/kaw/cook_ui.py): welcher Knopf wo steht; `needs`: der erste von acht Plätzen für Zutaten, `count`: so viele sind es alle. */\n"
            f"export const COOK = {json.dumps(SPOTS)};\n")
