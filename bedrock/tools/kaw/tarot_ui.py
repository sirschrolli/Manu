"""Das Tuch der Wahrsagerin, wie die Java-Mod es zeichnet (client/fortune/TarotScreen): Samt mit Goldborte, darauf drei verdeckte Karten. Unter der Maus hebt sich eine und schimmert;
wer sie anklickt, dem liegt sie offen da: ihr Bild, ein Schein in ihrer Farbe, darunter Name, Prophezeiung und was sie bis zum Morgen bewirkt. Die beiden anderen dunkeln ab, ein Klick
irgendwohin schließt das Tuch. (Umdrehen kann sich ein Bild hier nicht; der Rücken löst sich dafür in ihr Bild auf.)

    grid(player, { page: PAGES.tarot, title, cells })        events/fortune.js; die Plätze stehen in CLOTH (data/windows.js)
    Eine Karte nennt vorn, wie sie liegt: §a verdeckt und zu wählen, §c§1 aufgedeckt (`icon`: ihr Bild; ihr Schein auf dem Platz drei weiter), §c§2 verdeckt und dunkel."""
import json
import re

from PIL import Image, ImageEnhance, ImageOps

from .common import MOD
from .hero_ui import FLAT, save
from .lock_ui import corner, shown

HOME, FACES = "textures/kaw/gui/fenster", "textures/kaw/gui/tarot"
#: Kennzeichen: für die Wurzel (window_ui.pages) und für das Script (data/windows.js, PAGES)
MARKS = {"tarot": "§i§1"}
PAGES = {MARKS["tarot"]: "kaw_tarot.tarot"}
#: Maße wie in Java: das Tuch, eine Karte, ihr Schein, Abstand der Karten, ihre Oberkante, so hoch liegt die aufgedeckte
SIZE, CARD, GLOW, GAP, TOP, LIFT = (248, 228), (64, 104), (96, 136), 14, 45, 8
PLACES = {"glows": 3, "price": 6, "choose": 7, "name": 8, "prophecy": 9, "effect": 10, "close": 11, "count": 12}
GOLD, PALE, MUTED = [0.918, 0.796, 0.447], [0.949, 0.918, 1], [0.725, 0.655, 0.839]
middle = {"text_alignment": "center"}


def deck(ctx) -> list:
    """(Name, Farbe) aller Karten."""
    text = (ctx.main.parents[2] / "src/main/java/io/github/sirschrolli/kingdomsatwar/fortune/TarotCard.java").read_text(encoding="utf-8")
    return [(m[1].lower(), int(m[2], 16)) for m in re.finditer(r"^ {4}([A-Z_]+)\(\d+, (?:true|false), (?:null|\(\) -> MobEffects\.\w+), 0x([0-9A-F]{6})\)", text, re.M)]


def art(ctx) -> None:
    cards = deck(ctx)
    gui =lambda name: Image.open(ctx.source(f"assets/{MOD}/textures/gui/tarot/{name}.png")).convert("RGBA")  # noqa: E731
    cloth = gui("table").crop((0, 0, *SIZE))
    save(ctx, "tarot_tuch", cloth.resize((SIZE[0] * FLAT, SIZE[1] * FLAT), Image.NEAREST), HOME)
    back = gui("back")
    dark = ImageEnhance.Brightness(back.convert("RGB")).enhance(130 / 255).convert("RGBA")
    dark.putalpha(back.getchannel("A"))
    save(ctx, "tarot_dunkel", dark, HOME)
    glow = gui("glow")
    for name, color in [("", 0xEACB72), *((f"_{name}", color) for name, color in cards)]:
        tint = tuple(c + (255 - c) // 4 if name else c for c in (color >> 16 & 255, color >> 8 & 255, color & 255))
        image = ImageOps.colorize(ImageOps.grayscale(glow.convert("RGB")), (0, 0, 0), tint).convert("RGBA")
        image.putalpha(glow.getchannel("A").point(lambda a: round(a * 0.8)))
        save(ctx, f"tarot_schein{name}", image, HOME)


def picture(path: str, size=("100%", "100%"), **more) -> dict:
    return {"type": "image", "keep_ratio": False, "texture": path, "size": list(size), **more}


def place(name: str, number: int, at: tuple, size: tuple, *controls) -> dict:
    return {name: {"type": "panel", "size": list(size), **corner, "offset": list(at), "collection_index": number, "controls": list(controls)}}


def card(i: int) -> dict:
    back = f"{FACES}/back"
    return place(f"karte{i}", i, (left(i), TOP), CARD,
                 {"zu": {"type": "panel", "size": ["100%", "100%"], "controls": [{"taste@kaw_gitter.taste": {"layer": 1, "default_control": "default", "controls": [
                     {"default": picture(back, layer=1, alpha=f"@kaw_tarot.ausgeteilt{i}")},
                     {"hover": {"type": "panel", "size": ["100%", "100%"], "layer": 1, "controls": [
                         {"schein": picture(f"{HOME}/tarot_schein", GLOW, offset=[0, -5], layer=1)}, {"karte": picture(back, offset=[0, -5], layer=2)}]}}]}}]}},
                 {"dunkel": picture(f"{HOME}/tarot_dunkel", layer=1, bindings=shown("(('%.6s' * #form_button_text) = '§c§2')"))},
                 {"offen": {"type": "panel", "size": ["100%", "100%"], "layer": 5, "bindings": shown("(('%.6s' * #form_button_text) = '§c§1')"), "controls": [
                     {"bild@kaw_gitter.knopfbild": {"size": ["100%", "100%"], "offset": [0, -LIFT], "layer": 1}},
                     {"ruecken": picture(back, offset=[0, -LIFT], layer=2, alpha="@kaw_tarot.gewendet")}]}})


def left(i: int) -> int:
    return SIZE[0] // 2 + (i - 1) * (CARD[0] + GAP) - CARD[0] // 2


def text(number: str, at: float, scale: float, color: list, **more) -> dict:
    """Eine Zeile in der Mitte des Tuchs."""
    return place(f"wort_{number}", PLACES[number], (10, at), (SIZE[0] - 20, 10), {"wort@kaw_gitter.knopftext": {
        "size": ["100%", "default"], "font_scale_factor": scale, "color": color, "layer": 3, **middle, **more}})


def screen() -> dict:
    fade = lambda a, b, seconds, **more: {"anim_type": "alpha", "easing": "linear", "from": a, "to": b, "duration": seconds, **more}  # noqa: E731
    line = lambda number, scale, color: place(f"wort_{number}", PLACES[number], (0, 0), ("100%", "100%c"), {"wort@kaw_gitter.knopftext": {  # noqa: E731
        "size": ["100%", "default"], "font_scale_factor": scale, "color": color, "layer": 1, **middle, "anchor_from": "top_middle", "anchor_to": "top_middle", "alpha": "@kaw_tarot.gesagt"}})
    return {"namespace": "kaw_tarot",
            # ausgeteilt wird eine nach der anderen; die gezogene löst sich aus ihrem Rücken, danach erscheint, was sie sagt
            **{f"ausgeteilt{i}": fade(0, 0, 0.02 + 0.11 * i, next="@kaw_tarot.ausgeteilt") for i in range(3)}, "ausgeteilt": fade(0, 1, 0.3),
            "gewendet": fade(1, 0, 0.46), "gesagt": fade(0, 0, 0.46, next="@kaw_tarot.gesagt2"), "gesagt2": fade(0, 1, 0.38),
            "puls_an": fade(0.4, 1, 1, next="@kaw_tarot.puls_ab", easing="in_out_sine"), "puls_ab": fade(1, 0.4, 1, next="@kaw_tarot.puls_an", easing="in_out_sine"),
            # die Seite ist um das Band mit dem Kreuz breiter als das Tuch
            "tarot": {"type": "panel", "size": [SIZE[0] + 60, SIZE[1]], "controls": [{"tuch": {"type": "panel", "size": list(SIZE), "controls": [
                {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/tarot_tuch", "layer": 1}},
                {"titel": {"type": "label", "text": "#title_text", "localize": False, "color": GOLD, "font_scale_factor": 1.25, **middle, "layer": 3, "size": [SIZE[0] - 20, "default"], **corner,
                           "offset": [10, 11], "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}},
                {"kreuz": {"type": "panel", "size": [27, 24], **corner, "offset": [SIZE[0] - 5, 5], "layer": 5, "controls": [
                    {"band": picture(f"{HOME}/chronik_zu", (32, 23), **corner, offset=[-2, 1.5])}, {"schliessen@kaw_gitter.schliessen": {"layer": 1}}]}},
                {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
                {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 2, "controls": [
                    *(place(f"schein{i}", PLACES["glows"] + i, (left(i) + (CARD[0] - GLOW[0]) // 2, TOP - LIFT + (CARD[1] - GLOW[1]) // 2), GLOW,
                            {"bild@kaw_gitter.knopfbild": {"size": ["100%", "100%"], "layer": 4, "alpha": "@kaw_tarot.gesagt"}}) for i in range(3)),
                    *map(card, range(3)),
                    text("price", 30, 0.75, MUTED, layer=5), text("choose", TOP + CARD[1] + 19, 1, PALE, alpha="@kaw_tarot.puls_an"),
                    {"gesagt": {"type": "stack_panel", "orientation": "vertical", "size": [SIZE[0] - 40, "100%c"], **corner, "offset": [20, TOP + CARD[1] + 10], "layer": 3, "collection_name": "form_buttons", "controls": [
                        line("name", 1.2, PALE), {"luft": {"type": "panel", "size": ["100%", 2]}}, line("prophecy", 1, PALE), {"luft2": {"type": "panel", "size": ["100%", 2]}}, line("effect", 0.85, PALE)]}},
                    text("close", SIZE[1] - 19, 0.7, MUTED, alpha="@kaw_tarot.gesagt"),
                    place("alles", PLACES["close"], (0, 0), SIZE, {"taste@kaw_gitter.taste": {"layer": 12, "controls": [{"hover": {"type": "panel", "size": [0, 0]}}]}})]}}]}}]}}


def table() -> str:
    return ("/** Das Tuch der Wahrsagerin (tools/kaw/tarot_ui.py): vorn die drei Karten, dann auf welchem Platz was steht. */\n"
            f"export const CLOTH = {json.dumps(PLACES)};\n")
