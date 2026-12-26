"""Das Rad: der Zauberkreis (sieben Fassungen) und das Rad der Fähigkeiten (acht), wie in Java – eine dunkle Scheibe mit goldenen Ringen, darauf die Zeichen, immer an
derselben Stelle, in der Mitte, was gerade gewählt ist. Ein Klick wählt, die Tasten 1 bis 8 auch; was etwas kann, steht rechts, sobald die Maus darauf steht.

    list(player, { …, wheel: true })        core/menu.js; `focus`: das Gewählte (es leuchtet); `closed`: noch nicht gelernt (silberne Fassung)

Scheiben und Fassungen kommen aus den Bildern der Java-Mod (textures/gui/spell_wheel, hero_wheel)."""
import math

from PIL import Image

from .cards_ui import fitted
from .common import MOD
from .hero_ui import FLAT, SIDE, WINDOW, save, shortcut

HOME = "textures/kaw/gui/fenster"
#: Scheibe: Mitte und Größe; wie weit die Fassungen von der Mitte weg sind (in Java 74 von 200); Größe von Fassung, Zeichen und Schein
MIDDLE, DISC, REACH, SOCKET, SIGN, RING = (122, 109), 206, 76, 36, 24, 40
#: Name -> (Fassungen, Bild der Scheibe)
WHEELS = {"rad7": (7, "spell_wheel"), "rad8": (8, "hero_wheel")}


def art(ctx) -> None:
    def gui(name: str) -> Image.Image:
        return Image.open(ctx.source(f"assets/{MOD}/textures/gui/{name}.png")).convert("RGBA")

    for name, (_, source) in WHEELS.items():
        base = gui(f"{source}/base")
        left, top, right, bottom = base.getchannel("A").point(lambda a: 255 if a > 8 else 0).getbbox()
        side = max(right - left, bottom - top)
        x, y = (left + right - side) // 2, (top + bottom - side) // 2
        save(ctx, name, fitted(base.crop((x, y, x + side, y + side)), (DISC * FLAT, DISC * FLAT)), HOME)
    parts = gui("spell_wheel/parts")
    save(ctx, "fassung", parts.crop((0, 0, 36, 36)), HOME)
    save(ctx, "fassung_zu", parts.crop((40, 0, 76, 36)), HOME)
    ring = parts.crop((136, 0, 176, 40))
    # was der Stab noch nicht kann: dasselbe Zeichen, grau
    for name in ("aether_bolt", "fire", "ice", "lightning", "nature", "earth", "water"):
        sign = gui(f"sprites/spell/{name}")
        gray = sign.convert("L").point(lambda v: int(24 + v * 0.42))
        save(ctx, f"zu_{name}", Image.merge("RGBA", (gray, gray, gray.point(lambda v: min(255, v + 12)), sign.getchannel("A"))), HOME)
    for name, tone in (("fassung_an", (246, 220, 150)), ("fassung_wahl", (255, 178, 60))):
        lit = Image.new("RGBA", ring.size, (*tone, 0))
        lit.putalpha(ring.getchannel("A"))
        save(ctx, name, lit, HOME)


def spots(count: int) -> list:
    """Oben fängt es an, dann mit der Uhr."""
    return [(MIDDLE[0] + math.sin(i * 2 * math.pi / count) * REACH, MIDDLE[1] - math.cos(i * 2 * math.pi / count) * REACH) for i in range(count)]


def pages(scroll: dict) -> dict:
    corner = {"anchor_from": "top_left", "anchor_to": "top_left"}
    word = {"binding_name": "#form_button_text", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"}
    when = lambda rule: [word, {"binding_type": "view", "binding_condition": "always", "source_property_name": rule, "target_property_name": "#visible"}]
    middle = {"anchor_from": "center", "anchor_to": "center"}
    socket = lambda name, rule: {"type": "image", "keep_ratio": False, "texture": f"{HOME}/{name}", "size": [SOCKET, SOCKET], "layer": 1, "bindings": when(rule)}
    out = {
        "fassung": {"type": "panel", "size": [RING, RING], **corner, "$drauf": f"{HOME}/fassung_an", "$drauf_mass": [RING, RING], "controls": [
            {"offen": socket("fassung", "((('%.6s' * #form_button_text) = '§a§0') or (('%.6s' * #form_button_text) = '§a§1'))")},
            {"zu": socket("fassung_zu", "((('%.3s' * #form_button_text) = '§c') or (('%.6s' * #form_button_text) = '§a§2'))")},
            {"wahl": {**socket("fassung_wahl", "(('%.6s' * #form_button_text) = '§a§1')"), "size": [RING, RING], "layer": 3}},
            {"bild@kaw_gitter.knopfbild": {"size": [SIGN, SIGN], "layer": 2, **middle}},
            # (dunkel hinterlegt: Auf dem goldenen Ring der Scheibe verschwände die Zahl)
            {"ziffer": {"type": "label", "text": "$ziffer", "localize": False, "color": [1, 1, 1], "font_scale_factor": 0.7, "layer": 5, **corner, "offset": [3, 2], "controls": [
                {"grund": {"type": "image", "texture": "textures/ui/Black", "keep_ratio": False, "size": ["100% + 3px", "100% + 1px"], "alpha": 0.7, "layer": -1, **middle}}]}},
            {"an@kaw_gitter.taste": {"layer": 5, "controls": [{"hover@kaw_gitter.drauf": {}}]}},
            {"aus@kaw_gitter.schautaste": {"layer": 5, "controls": [{"hover@kaw_gitter.drauf": {}}]}}]}}
    for name, (count, _) in WHEELS.items():
        cells = []
        for i, (x, y) in enumerate(spots(count)):
            x, y = round(x - RING / 2), round(y - RING / 2)
            cells.append({f"fassung{i}@kaw_menue.fassung": {"collection_index": 1 + i, "offset": [x, y], "$weg": [SIDE[0] - x, SIDE[1] - 18 - y], **shortcut(i + 1), "$ziffer": f"§f{i + 1}"}})      # (weiß: die Zahl liegt auf dem Ring)
        out[name] = {"type": "panel", "size": list(WINDOW), "controls": [
            {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/liste", "layer": 0}},
            {"scheibe@kaw_gitter.bild": {"size": [DISC, DISC], "texture": f"{HOME}/{name}", "bilinear": True, "layer": 1, "offset": [MIDDLE[0] - DISC // 2, MIDDLE[1] - DISC // 2]}},
            {"kopf@kaw_gitter.kopf": {"layer": 4}},
            {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
            {"text@common.scrolling_panel": {**scroll, **corner, "size": [153, 208], "offset": [243, 32], "layer": 2, "$scrolling_content": "kaw_gitter.langtext"}},
            {"leiste@kaw_menue.leiste": {"layer": 3}},
            {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 3, "controls": [
                *cells,
                {"mitte": {"type": "panel", "size": [84, 40], **corner, "offset": [MIDDLE[0] - 42, MIDDLE[1] - 20], "collection_index": 1 + count, "controls": [
                    {"wort@kaw_gitter.knopftext": {"color": [1, 1, 1], "size": ["100%", "default"], "text_alignment": "center", "shadow": True, **middle}}]}}]}}]}
    return out
