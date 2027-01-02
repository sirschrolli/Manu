"""Die Sternkarte als Nachthimmel, wie sie die Java-Mod zeichnet (StarChartScreen): von abends links bis morgens rechts, oben Norden, unten Süden; jedes Sternbild
steht dort, wo es am höchsten steht. Unbekannte sind blasse Punkte (die malt schon der Himmel) mit einem Fragezeichen, gefundene leuchten darüber in ihrer Farbe mit
Linien und Namen; vor denen dieser Nacht steht ein goldener Stern, dahinter ein Schein. Was man über eines weiß, zeigt sich unten, sobald die Maus darauf steht.

    list(player, { …, page: "sky", middle })        events/stars.js: alle achtzehn in der Reihenfolge der Java-Mod; `icon`: gefunden, `focus`: steht heute Nacht am Himmel;
                                                    die erste Zeile des Texts ist der Name darunter (mit STAR davor, wenn es heute Nacht zu sehen ist), `middle` steht
                                                    links über „Zurück“"""
import numpy as np
from PIL import Image, ImageDraw

from . import events
from .hero_ui import FLAT, WINDOW, corners, golden, save

HOME, SIGNS = "textures/kaw/gui/fenster", "textures/kaw/gui/himmel"
#: Das Himmelsfeld (links, oben, breit, hoch); welcher Sternenwinkel und welche Neigung an seinen Rändern liegen (wie in Java); darunter der Platz für den Text
SKY, HOURS, TILTS, WORDS = (8, 27, 384, 156), (104, 256), (-56, 66), (124, 194, 268, 47)
#: So groß ist das Bild eines Sternbilds (Punkte der Oberfläche); so viele Grad reicht es von der Mitte bis zum Rand
BOX, REACH = 36, 15.0
corner = {"anchor_from": "top_left", "anchor_to": "top_left"}
word = {"binding_name": "#form_button_text", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"}
#: Ziffern der Stunden und das Fragezeichen, Punkt für Punkt
DOTS = {"0": "01110 10001 10011 10101 11001 10001 01110", "2": "01110 10001 00001 00110 01000 10001 11111", "4": "00011 00101 01001 10001 11111 00001 00001",
        "?": "01110 10001 00001 00010 00100 00000 00100"}


def middle(entry: dict) -> tuple:
    x, y, wide, high = SKY
    return x + (entry["hour"] - HOURS[0]) / (HOURS[1] - HOURS[0]) * wide, y + (entry["tilt"] - TILTS[0]) / (TILTS[1] - TILTS[0]) * high


def extent(entry: dict) -> tuple:
    """Wo seine Sterne liegen, von der Mitte aus: links, oben, rechts, unten."""
    f = BOX / 2 / REACH
    return min(p[0] for p in entry["stars"]) * f, -max(p[1] for p in entry["stars"]) * f, max(p[0] for p in entry["stars"]) * f, -min(p[1] for p in entry["stars"]) * f


def light(entry: dict, strength: float, tint, ties: float) -> Image.Image:
    """Nur die Sterne und Linien, der Rest ist durchsichtig."""
    glow, line = events.star_field(entry, BOX * FLAT, REACH, 1.7)
    color = np.asarray(tint, float) / 255
    alpha = np.clip(glow * strength + line * ties, 0, 1)
    return events.picture(np.clip(color * 0.62 + 0.38 * glow[..., None] ** 2 + 0.12, 0, 1), alpha)


def write(pen, text: str, x: float, y: float, color) -> None:
    """Klein, aber scharf: ein Punkt der Schrift ist ein Punkt der Oberfläche. `x`: Mitte."""
    left = round(x * FLAT) - (len(text) * 6 - 1) * FLAT // 2
    for n, letter in enumerate(text):
        for row, line in enumerate(DOTS[letter].split()):
            for column, on in enumerate(line):
                if on == "1":
                    px, py = left + (n * 6 + column) * FLAT, round(y * FLAT) + row * FLAT
                    pen.rectangle((px, py, px + FLAT - 1, py + FLAT - 1), fill=color)


def art(ctx) -> list:
    stars = events.constellations()
    base, pen = golden()
    wide, high = base.size
    pen.rectangle((6, 6, wide - 7, high - 7), fill=(22, 17, 35))
    pen.rectangle((6, 6, wide - 7, 24 * FLAT), fill=(34, 26, 50))
    pen.line((6, 24 * FLAT, wide - 7, 24 * FLAT), fill=(120, 88, 38))
    x, y, w, h = (v * FLAT for v in SKY)
    rows = np.linspace(0, 1, h)[:, None, None]
    night = np.broadcast_to(np.array([14, 20, 48]) * (1 - rows) + np.array([8, 10, 24]) * rows, (h, w, 3)).copy()
    # die Milchstraße: ein zarter Schimmer quer über den Himmel
    ys, xs = np.mgrid[0:h, 0:w]
    across = (ys - (h * 0.8 - (h * 0.55) * xs / w)) / (h * 0.2)
    haze = np.exp(-across ** 2) * (0.6 + 0.4 * events.noise(w, h, 22, 5))
    night += haze[..., None] * np.array([26, 27, 40])
    sky = Image.fromarray(np.clip(night, 0, 255).astype(np.uint8))
    dots, random = ImageDraw.Draw(sky), np.random.default_rng(11)
    for i in range(260):
        px, py, bright = int(random.integers(1, w - 1)), int(random.integers(1, h - 1)), random.uniform(0.2, 0.62)
        tone = (255, 232, 208) if i % 7 == 0 else (200, 216, 255) if i % 5 == 0 else (216, 208, 240)
        dots.point((px, py), fill=tuple(int(c * bright) for c in tone))
    pale = Image.new("RGBA", sky.size)
    for entry in stars:
        cx, cy = middle(entry)
        pale.alpha_composite(light(entry, 0.5, (184, 192, 232), 0), (max(0, round((cx - BOX / 2 - SKY[0]) * FLAT)), max(0, round((cy - BOX / 2 - SKY[1]) * FLAT))))
    sky.paste(pale, (0, 0), pale)
    base.paste(sky, (x, y))
    pen = ImageDraw.Draw(base)
    pen.rectangle((x - 1, y - 1, x + w, y + h), outline=(7, 6, 11))
    for hour in (20, 22, 0, 2, 4):
        at = SKY[0] + ((hour - 12) % 24 * 15 - HOURS[0]) / (HOURS[1] - HOURS[0]) * SKY[2]
        pen.rectangle((round(at * FLAT), y + h - 5, round(at * FLAT) + 1, y + h - 1), fill=(120, 126, 176))
        write(pen, str(hour), at, SKY[1] + SKY[3] + 2, (138, 132, 166))
    corners(pen)
    save(ctx, "himmel", base, HOME)
    for entry in stars:
        save(ctx, entry["id"], light(entry, 1, events.rgb(entry["color"]), 0.72), SIGNS)
    ask = Image.new("RGBA", (5 * FLAT, 7 * FLAT))
    write(ImageDraw.Draw(ask), "?", 2.5, 0, (150, 144, 178, 255))
    save(ctx, "himmel_frage", ask, HOME)
    side = 64
    ys, xs = np.mgrid[0:side, 0:side]
    save(ctx, "himmel_schein", events.picture(np.array([1.0, 0.91, 0.69]), 0.42 * np.clip(1 - np.hypot(xs - side / 2 + 0.5, ys - side / 2 + 0.5) / (side / 2), 0, 1) ** 1.6), HOME)
    gold = Image.new("RGBA", (36, 36))
    ImageDraw.Draw(gold).polygon([(18, 1), (22, 14), (35, 18), (22, 22), (18, 35), (14, 22), (1, 18), (14, 14)], fill=(242, 193, 78, 255), outline=(92, 62, 18, 255))
    save(ctx, "himmel_stern", gold.resize((18, 18), Image.LANCZOS), HOME)
    info = Image.new("RGB", (WORDS[2] * FLAT, WORDS[3] * FLAT), (28, 22, 44))
    ImageDraw.Draw(info).rectangle((0, 0, info.width - 1, info.height - 1), outline=(120, 88, 38))
    save(ctx, "himmel_tafel", info, HOME)
    return stars


def shown(rule: str) -> list:
    return [word, {"binding_type": "view", "binding_condition": "always", "source_property_name": rule, "target_property_name": "#visible"}]


def cell(i: int, entry: dict) -> dict:
    cx, cy = middle(entry)
    left, top, right, low = extent(entry)
    # das Feld für die Maus: seine Sterne mit etwas Rand und der Name darunter
    x, y, wide, high = round(cx + left - 5), round(cy + top - 5), round(right - left + 10), round(low - top + 18)
    centre, tonight = round(cx + (left + right) / 2) - x, "(('%.6s' * #form_button_text) = '§c§1')"
    image = lambda name, size, at, **more: {"type": "image", "keep_ratio": False, "texture": f"{HOME}/{name}", "size": [size, size], **corner, "offset": at, **more}
    known = lambda rule: [{"binding_name": "#form_button_texture", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"},
                          {"binding_type": "view", "binding_condition": "always", "source_property_name": rule, "target_property_name": "#visible"}]
    room = 84
    return {f"bild{i}": {"type": "panel", "size": [wide, high], **corner, "offset": [x, y], "collection_index": 1 + i, "controls": [
        {"schein": image("himmel_schein", 58, [centre - 29, round((low - top) / 2 + 5) - 29], layer=1, bindings=shown(tonight))},
        {"sterne@kaw_gitter.knopfbild": {"size": [BOX, BOX], "offset": [round(cx - BOX / 2, 1) - x, round(cy - BOX / 2, 1) - y], "layer": 2}},
        {"unbekannt": {"type": "panel", "size": ["100%", "100%"], "layer": 3, "bindings": known("((#form_button_texture = '') or (#form_button_texture = 'loading'))"), "controls": [
            {"frage": {**image("himmel_frage", 5, [centre - 3, high - 9]), "size": [5, 7]}},
            {"stern": image("himmel_stern", 9, [centre - 14, high - 10], bindings=shown(tonight))}]}},
        {"name": {"type": "panel", "size": [room, 10], "clips_children": True, **corner, "offset": [centre - room // 2, high - 10], "layer": 3, "bindings": known("(not ((#form_button_texture = '') or (#form_button_texture = 'loading')))"), "controls": [
            {"wort@kaw_gitter.knopftext": {"size": [room, "default"], "text_alignment": "center", "shadow": True, "anchor_from": "top_left", "anchor_to": "top_left"}}]}},
        {"aus@kaw_gitter.schautaste": {"layer": 4, "controls": [{"hover": {
            "type": "image", "keep_ratio": False, "texture": f"{HOME}/reiter_drauf", "size": ["100%", "100%"], "layer": 1, "controls": [
                {"tafel": {"type": "image", "keep_ratio": False, "texture": f"{HOME}/himmel_tafel", "size": [WORDS[2], WORDS[3]], "layer": 40, **corner, "offset": [WORDS[0] - x, WORDS[1] - y], "controls": [
                    {"text@kaw_gitter.knopftext": {"size": [WORDS[2] - 10, "default"], "offset": [5, 3], **corner}}]}}]}}]}}]}}


def page(title: dict, stars: list) -> dict:
    edge = lambda key, y: {key: {"type": "label", "text": f"gui.kingdomsatwar.star_chart.{key}", "color": [0.45, 0.5, 0.72], "font_scale_factor": 0.8, "layer": 2, **corner, "offset": [304, y]}}
    return {"himmel": {"type": "panel", "size": list(WINDOW), "controls": [
        {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/himmel", "layer": 0}},
        title, {"schliessen@kaw_gitter.schliessen": {"layer": 6}}, {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
        edge("north", SKY[1] + 4), edge("south", SKY[1] + SKY[3] - 12),
        {"text@kaw_gitter.auskunft": {"size": [WORDS[2] - 10, "default"], "max_size": [WORDS[2] - 10, WORDS[3]], "offset": [WORDS[0] + 5, WORDS[1] + 3], "layer": 2}},
        {"leiste@kaw_menue.leiste": {"layer": 3}},
        {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 3, "controls": [
            *(cell(i, entry) for i, entry in enumerate(stars)),
            {"zahl": {"type": "panel", "size": [108, 14], **corner, "offset": [6, 200], "collection_index": 1 + len(stars), "controls": [
                {"wort@kaw_gitter.knopftext": {"size": ["100%", "default"], "text_alignment": "center"}}]}}]}}]}}
