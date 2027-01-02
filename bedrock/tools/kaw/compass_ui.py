"""Der Wegkompass, wie ihn die Java-Mod zeichnet (WaystoneCompassScreen): links und rechts die acht Plätze für Wegsteine, jeder mit einem Edelstein in seiner Farbe, in
der Mitte das große Zifferblatt. Oben ist vorne, dorthin sieht der Spieler gerade; die Nadel zeigt zum Ziel (ohne Ziel rot nach Norden), die Himmelsrichtungen,
die Edelsteine in der Lünette und der helle Punkt des Weltspawns stehen, wo sie liegen. Ein Fenster steht still, solange es offen ist, und der Spieler auch: Darum genügt ein Bild.

    list(player, { …, page: "compass", middle })        story/waystones.js: acht Plätze, dann bis zu FEET Knöpfe unten

`middle` malt das Zifferblatt, eine Reihe kurzer Texte: ein Zeichen für die Nadel (FACE.needles: sechzehn Richtungen zum Ziel, sechzehn nach Norden), dann sechzehn
Felder für die Himmelsrichtungen und sechzehn für die Edelsteine, immer von vorne rechtsherum, zuletzt eins der ersten sechzehn Zeichen für den Weltspawn. Jedes steht in seinem eigenen Knopf des Formulars, genau wie die Zahlen
im Fenster des Zubehörs. Fehlte das Zifferblatt doch einmal, steht alles Nötige noch da: Entfernung und Himmelsrichtung auf jedem Platz und unter dem Blatt."""
import json
import math

from PIL import Image, ImageDraw

from .common import MOD
from .hero_ui import WINDOW, save, shortcut

HOME = "textures/kaw/gui/fenster"
STONES, FEET, FIELDS = 8, 2, 16
#: Platz eines Steins, die beiden Spalten, erste Zeile und Abstand; Zifferblatt, seine linke obere Ecke; so groß ist das Feld der Nadel
CARD, SIDES, TOP, STEP, DIAL, SPOT, NEEDLE = (122, 42), (9, 269), 30, 45, 97, (151, 31), 69
#: So weit sind Edelsteine, Buchstaben und der Weltspawn von der Mitte weg (wie in Java)
MARKS, LETTERS, SPAWN = 43, 30, 37
COLORS = (0x4FD2E0, 0xF2C14E, 0xF07C9A, 0x7BD86B, 0xB48CF0, 0xF59A4A, 0x6FA8FF, 0xE8EEF2)
NEEDLES = "0123456789abcdefABCDEFGHIJKLMNOP"
#: Der Knopf mit der Nadel; dahinter die Buchstaben, dann die Edelsteine
FIRST = 1 + STONES + FEET
FACE = {"needles": NEEDLES, "jewel": "\ue302", "tones": ["§b", "§g", "§d", "§a", "§u", "§6", "§9", "§f"]}
#: Die Nadel in der Hand (needle.py): So sagt ihr das Skript, welches der `count` Bilder gilt – als Wartezeit `sign` von base + Nummer * step Ticks und etwas
HAND = {"sign": "kaw_nadel", "base": 2400, "step": 240, "count": 32}
corner = {"anchor_from": "top_left", "anchor_to": "top_left"}
word = {"binding_name": "#form_button_text", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"}


def rgb(value: int) -> tuple:
    return value >> 16 & 255, value >> 8 & 255, value & 255


def needle(angle: float, goal: bool) -> Image.Image:
    """Punkt für Punkt wie in Java: eine Raute, die Spitze türkis (ohne Ziel rot), das Ende aus Bronze, dazu ein Schatten und um die Spitze ein Schein."""
    image, middle, tip, tail, half = Image.new("RGBA", (NEEDLE, NEEDLE)), NEEDLE / 2, 27.0, 17.0, 2.8
    left, right = ((0x4FD2E0, 0x9AF0F5, 0xE2FDFF), (0x22A3B8, 0x4FD2E0, 0x9AF0F5)) if goal else ((0xE05A4A, 0xFF8A7A, 0xFFC8BC), (0xA8322A, 0xE05A4A, 0xFF8A7A))
    sin, cos = math.sin(angle), math.cos(angle)
    for step in ("glow", "shade", "needle"):
        layer = Image.new("RGBA", image.size)
        for y in range(NEEDLE):
            for x in range(NEEDLE):
                vx, vy = x + 0.5 - middle - (step == "shade"), y + 0.5 - middle - (step == "shade")
                along, across = vx * sin - vy * cos, vx * cos + vy * sin
                if step == "glow":
                    inner = half * (1 - along / tip)
                    if goal and 4 <= along <= tip + 1 and inner < abs(across) <= inner + 1.6:
                        layer.putpixel((x, y), (0x6E, 0xE3, 0xF0, 0x3A))
                    continue
                room = half * (1 - along / tip) if along >= 0 else half * (1 + along / tail)
                if along > tip or along < -tail or room <= 0 or abs(across) > room:
                    continue
                if step == "shade":
                    layer.putpixel((x, y), (0, 0, 0, 0x55))
                    continue
                k = along / tip if along >= 0 else -along / tail
                if along >= 0:
                    tone = (left if across < 0 else right)[0 if k < 0.45 else 1 if k < 0.8 else 2]
                else:
                    tone = (0xECB862 if k < 0.55 else 0xCF9140) if across < 0 else (0xAD6F2B if k < 0.55 else 0x86521F)
                layer.putpixel((x, y), (*rgb(tone), 255))
        image.alpha_composite(layer)
    return image


def art(ctx) -> None:
    whole = Image.open(ctx.source(f"assets/{MOD}/textures/gui/waystone_compass.png")).convert("RGBA")
    dial, hub = whole.crop((308, 0, 308 + DIAL, DIAL)), whole.crop((408, 12, 415, 19))
    dial.alpha_composite(hub, (45, 45))
    save(ctx, "kompass_blatt", dial, HOME)
    save(ctx, "kompass_stein", whole.crop((408, 0, 417, 9)), HOME)
    save(ctx, "kompass_schein", whole.crop((420, 0, 439, 19)), HOME)
    point = Image.new("RGBA", (5, 5), (*rgb(0x182629), 255))
    point.paste((*rgb(0xF4ECD8), 255), (1, 1, 4, 4))
    save(ctx, "kompass_spawn", point, HOME)
    strip = Image.new("RGBA", (NEEDLE * FIELDS, NEEDLE * 2))
    for i in range(2 * FIELDS):
        frame = needle(i % FIELDS * 2 * math.pi / FIELDS, i < FIELDS)
        frame.alpha_composite(hub, ((NEEDLE - 7) // 2, (NEEDLE - 7) // 2))
        strip.paste(frame, (i % FIELDS * NEEDLE, i // FIELDS * NEEDLE))
    save(ctx, "kompass_nadel", strip, HOME)
    wide, high = CARD
    for name, fill, line, inner in (("kompass_karte", (240, 226, 190), (182, 152, 104), None), ("kompass_wahl", (255, 244, 212), (200, 138, 42), (238, 196, 104)),
                                    ("kompass_drauf", None, (200, 138, 42), (255, 226, 150))):
        image = Image.new("RGBA", CARD, (*fill, 255) if fill else (255, 240, 200, 60))
        pen = ImageDraw.Draw(image)
        pen.rectangle((0, 0, wide - 1, high - 1), outline=(*line, 255))
        if inner:
            pen.rectangle((1, 1, wide - 2, high - 2), outline=(*inner, 255))
        else:
            pen.line((1, high - 2, wide - 2, high - 2), fill=(212, 190, 146, 255))
        save(ctx, name, image, HOME)
    free = Image.new("RGBA", CARD, (120, 96, 62, 18))                            # ein freier Platz: gestrichelter Rand
    pen = ImageDraw.Draw(free)
    for k in range(0, wide, 4):
        pen.line((k, 0, min(wide - 1, k + 1), 0), fill=(150, 120, 74, 190))
        pen.line((k, high - 1, min(wide - 1, k + 1), high - 1), fill=(150, 120, 74, 190))
    for k in range(0, high, 4):
        pen.line((0, k, 0, min(high - 1, k + 1)), fill=(150, 120, 74, 190))
        pen.line((wide - 1, k, wide - 1, min(high - 1, k + 1)), fill=(150, 120, 74, 190))
    save(ctx, "kompass_frei", free, HOME)


def shown(rule: str) -> list:
    return [word, {"binding_type": "view", "binding_condition": "always", "source_property_name": rule, "target_property_name": "#visible"}]


def picture(name: str, size, rule: str = "", **more) -> dict:
    return {"type": "image", "keep_ratio": False, "texture": f"{HOME}/{name}", "size": size, **({"bindings": shown(rule)} if rule else {}), **more}


def card(i: int) -> dict:
    tone, state = [round(c / 255, 2) for c in rgb(COLORS[i])], "('%.6s' * #form_button_text)"
    known, free = "(('%.3s' * #form_button_text) = '§a')", f"({state} = '§c§2')"
    hover = picture("kompass_drauf", ["100%", "100%"], layer=1)
    return {f"stein{i}": {"type": "panel", "size": list(CARD), **corner, "offset": [SIDES[i // 4], TOP + i % 4 * STEP], "collection_index": 1 + i, "controls": [
        {"karte": picture("kompass_karte", ["100%", "100%"], f"({state} = '§a§0')", layer=1)},
        {"wahl": picture("kompass_wahl", ["100%", "100%"], f"({state} = '§a§1')", layer=1)},
        {"frei": picture("kompass_frei", ["100%", "100%"], free, layer=1)},
        {"schein": picture("kompass_schein", [19, 19], f"({state} = '§a§1')", layer=2, color=tone, **corner, offset=[2, 11])},
        {"stein": picture("kompass_stein", [9, 9], known, layer=3, color=tone, **corner, offset=[7, 16])},
        {"blass": picture("kompass_stein", [9, 9], free, layer=3, color=[0.63, 0.53, 0.41], alpha=0.4, **corner, offset=[7, 16])},
        {"ziffer": {"type": "label", "text": f"§r{i + 1}", "localize": False, "color": [0.48, 0.39, 0.28], "font_scale_factor": 0.7, "layer": 3, **corner, "offset": [3, 2]}},
        {"wort@kaw_gitter.knopftext": {"size": [CARD[0] - 26, "default"], "max_size": [CARD[0] - 26, 40], "layer": 3, "anchor_from": "left_middle", "anchor_to": "left_middle", "offset": [21, 0]}},
        {"an@kaw_gitter.taste": {"layer": 4, **{k: v for k, v in shortcut(i + 1).items() if k != "$ziffer"}, "controls": [{"hover": hover}]}},
        {"aus@kaw_gitter.schautaste": {"layer": 4, "controls": [{"hover": hover}]}}]}}


def fields() -> list:
    """Nadel, Buchstaben, Edelsteine und der Weltspawn auf dem Zifferblatt."""
    middle = {"anchor_from": "center", "anchor_to": "center"}
    out = [{"nadel": {"type": "panel", "size": [NEEDLE, NEEDLE], **middle, "collection_index": FIRST, "layer": 4, "controls": [
        {f"richtung{i}": picture("kompass_nadel", [NEEDLE, NEEDLE], f"(('%.10s' * #form_button_text) = '§c§0§r{sign}')", uv=[i % FIELDS * NEEDLE, i // FIELDS * NEEDLE], uv_size=[NEEDLE, NEEDLE])}
        for i, sign in enumerate(NEEDLES)]}}]
    for name, first, far, layer, more in (("ort", FIRST + 1, LETTERS, 2, {}), ("lage", FIRST + 1 + FIELDS, MARKS, 5, {"font_scale_factor": 0.8})):
        for i in range(FIELDS):
            a = i * 2 * math.pi / FIELDS
            # (abgeschnitten: Ein falscher Text liefe sonst quer übers Fenster)
            out.append({f"{name}{i}": {"type": "panel", "size": [14, 12], "clips_children": True, **middle, "layer": layer, "collection_index": first + i, "offset": [round(math.sin(a) * far, 1), round(-math.cos(a) * far, 1)], "controls": [
                {"wort@kaw_gitter.knopftext": {"color": [1, 1, 1], "size": ["100%", "default"], "text_alignment": "center", **more, **middle}}]}})
    turns = [i * 2 * math.pi / FIELDS for i in range(FIELDS)]
    out.append({"weltspawn": {"type": "panel", "size": ["100%", "100%"], **middle, "collection_index": FIRST + 1 + 2 * FIELDS, "layer": 6, "controls": [
        {f"spawn{i}": picture("kompass_spawn", [5, 5], f"(('%.10s' * #form_button_text) = '§c§0§r{sign}')", **middle, offset=[round(math.sin(a) * SPAWN), round(-math.cos(a) * SPAWN)])}
        for i, (sign, a) in enumerate(zip(NEEDLES, turns))]}})
    return out


def page(title: dict, foot: tuple, bar: int) -> dict:
    return {"kompass": {"type": "panel", "size": list(WINDOW), "controls": [
        {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/brief", "layer": 0}},
        title, {"schliessen@kaw_gitter.schliessen": {"layer": 6}}, {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
        {"blatt@kaw_gitter.bild": {"size": [DIAL, DIAL], "offset": list(SPOT), "texture": f"{HOME}/kompass_blatt", "layer": 1}},
        {"ziel@kaw_gitter.auskunft": {"size": [132, "default"], "max_size": [132, bar - SPOT[1] - DIAL - 10], "offset": [134, SPOT[1] + DIAL + 5], "text_alignment": "center", "layer": 2}},
        {"leiste@kaw_menue.leiste": {"layer": 3}},
        {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 2, "controls": [
            *(card(i) for i in range(STONES)),
            {"zeiger": {"type": "panel", "size": [DIAL, DIAL], **corner, "offset": list(SPOT), "controls": fields()}}]}},
        {"knoepfe": {"type": "stack_panel", "orientation": "horizontal", "size": ["100%c", foot[1]], "layer": 3, "collection_name": "form_buttons", "anchor_from": "top_right", "anchor_to": "top_right",
                     "offset": [-6, bar], "controls": [{f"knopf{i}@kaw_menue.fussknopf": {"collection_index": 1 + STONES + i}} for i in range(FEET)]}}]}}


def table() -> str:
    return ("/** Der Wegkompass (tools/kaw/compass_ui.py): so viele Plätze für Steine; womit sein Zifferblatt gemalt wird – Zeichen für die Nadel, ein Edelstein, die Farben der Plätze. */\n"
            f"export const STONES = {STONES}, FACE = {json.dumps(FACE, ensure_ascii=True)};\n"
            "/** Die Nadel des Wegkompasses in der Hand (tools/kaw/needle.py): Wartezeit `sign` von base + Nummer * step Ticks; Nummer 0: geradeaus, dann rechtsherum. */\n"
            f"export const NEEDLE = {json.dumps(HAND)};\n"
            "/** Der goldene Stern mitten im Text (Zeichenseite des Helden). */\n"
            'export const STAR = "\\ue30c";\n')
