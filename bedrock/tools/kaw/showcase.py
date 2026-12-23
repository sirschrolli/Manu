"""Schritt „showcase“ – nur für die Probefassung zum Anschauen (build.py --schau): die drei Knöpfe des Rundgangs (bp/scripts/schau/tour.js) als
Gegenstände für die Schnellleiste. Im fertigen Addon gibt es sie nicht."""
from PIL import Image, ImageDraw

from .common import MOD
from .itemmodel import save

STEP = 92
SIZE = 32
#: Name -> (Text, Aufschrift des Knopfs am Handy, Farbe)
BUTTONS = {"next": ("Weiter", "Weiter", (70, 190, 90)), "wrong": ("Hier stimmt etwas nicht", "Merken", (214, 74, 60)), "parts": ("Übersicht", "Übersicht", (226, 176, 66))}


def picture(name: str, color: tuple) -> Image.Image:
    """Ein rundes Schild mit Zeichen: Pfeil, Ausrufezeichen oder drei Zeilen (vierfach gezeichnet, damit die Ränder glatt sind)."""
    k = 4
    image = Image.new("RGBA", (SIZE * k, SIZE * k))
    pen = ImageDraw.Draw(image)
    dark = tuple(c * 5 // 10 for c in color)
    box = lambda *a: [v * k for v in a]
    pen.ellipse(box(1, 1, 30, 30), fill=(*dark, 255))
    pen.ellipse(box(3, 3, 28, 28), fill=(*color, 255))
    white = (255, 255, 255, 255)
    if name == "next":
        pen.polygon(box(12, 8, 12, 24, 24, 16), fill=white)
    elif name == "wrong":
        pen.rounded_rectangle(box(14, 7, 18, 19), 2 * k, fill=white)
        pen.ellipse(box(14, 21, 18, 25), fill=white)
    else:
        for y in (9, 15, 21):
            pen.rounded_rectangle(box(8, y, 24, y + 2.6), k, fill=white)
    return image.resize((SIZE, SIZE), Image.LANCZOS)


def run(ctx) -> None:
    if not ctx.show:
        return
    for name, (text, button, color) in BUTTONS.items():
        path = f"textures/kaw/item/schau_{name}"
        save(picture(name, color), ctx.rp / (path + ".png"))
        key = f"item.{MOD}:schau_{name}"
        ctx.text(key, text, text)
        ctx.write("bp", f"items/schau_{name}.json", {"format_version": "1.26.70", "minecraft:item": {
            "description": {"identifier": f"{MOD}:schau_{name}", "menu_category": {"category": "none", "is_hidden_in_commands": True}},
            "components": {"minecraft:display_name": {"value": key}, "minecraft:icon": {"textures": {"default": ctx.item_texture(f"schau_{name}", path)}},
                           "minecraft:max_stack_size": 1, "minecraft:interact_button": button}}})
    ctx.report(f"{len(BUTTONS)} Knöpfe für den Rundgang")
