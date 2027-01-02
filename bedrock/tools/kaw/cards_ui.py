"""Karten: bis zu vier große Bilder nebeneinander, jedes ein Knopf – die drei verdeckten Karten der Wahrsagerin, allein oder gemeinsam, die Art der Welt, die
Stufen am Spieltisch des Dungeonmeisters. In Java haben diese Fenster eigene Bilder (textures/gui/tarot, start, dungeon_master); hier werden sie auf dasselbe Maß
gebracht, damit eine Seite für alle reicht.

    list(player, { …, cards: true })        core/menu.js; ein Eintrag mit `card` zeigt dieses Bild über die ganze Karte, sonst liegt sein `icon` groß darauf"""
from PIL import Image, ImageDraw, ImageEnhance, ImageOps

from .common import MOD
from .hero_ui import FLAT, WINDOW, mix, save

HOME = "textures/kaw/gui/karten"
FRAME = "textures/kaw/gui/fenster"
#: Größe einer Karte, höchstens so viele, wo sie anfangen, wo auf ihr die Schrift anfängt
CARD, MOST, TOP, WORDS = (94, 146), 4, 65, 62
NIGHT, GOLD, DIM = (24, 18, 38), (224, 176, 74), (104, 84, 150)


def fitted(image: Image.Image, size: tuple) -> Image.Image:
    """Auf ein beliebiges Maß, ohne dass die Punkte verschwimmen oder verschieden breit wirken: erst ein Vielfaches, dann das Mittel."""
    times = max(4, -(-4 * size[0] // image.width))
    return image.resize((image.width * times, image.height * times), Image.NEAREST).resize(size, Image.BOX)


def art(ctx) -> None:
    def gui(name: str) -> Image.Image:
        return Image.open(ctx.source(f"assets/{MOD}/textures/gui/{name}.png")).convert("RGBA")

    wide, high = CARD[0] * FLAT, CARD[1] * FLAT
    edge = lambda image, line: ImageDraw.Draw(image).rounded_rectangle((1, 1, wide - 2, high - 2), radius=7, outline=line, width=3)
    corner = Image.new("L", (wide, high))
    ImageDraw.Draw(corner).rounded_rectangle((0, 0, wide - 1, high - 1), radius=8, fill=255)

    def base(top=(46, 35, 74), bottom=NIGHT, line=DIM) -> Image.Image:
        image = Image.new("RGBA", (wide, high))
        pen = ImageDraw.Draw(image)
        for y in range(high):
            pen.line((0, y, wide, y), fill=(*mix(top, bottom, y / high), 255))
        pen.rectangle((8, WORDS * FLAT - 12, wide - 9, high - 9), fill=(*mix(bottom, (0, 0, 0), 0.35), 255))
        edge(image, line)
        return image

    def done(image: Image.Image, name: str, home: str = HOME) -> None:
        out = Image.new("RGBA", (wide, high))
        out.paste(image, (0, 0), corner)
        save(ctx, name, out, home)

    def scene(picture: Image.Image, name: str, line=DIM, over=None) -> None:
        """Ein Ausschnitt aus einem Bild der Java-Mod über dem Feld für die Schrift; `over`: (Zeichen, Größe) mitten darauf."""
        image, room = base(line=line), (wide - 16, WORDS * FLAT - 22)
        width = round(picture.height * room[0] / room[1])
        left = (picture.width - width) // 2
        image.paste(fitted(picture.crop((left, 0, left + width, picture.height)), room), (8, 8))
        if over:
            sign, size = over
            sign = fitted(sign, (size, round(size * sign.height / sign.width)))
            image.alpha_composite(sign, ((wide - sign.width) // 2, 8 + (room[1] - sign.height) // 2))
        ImageDraw.Draw(image).rectangle((8, 8, wide - 9, 7 + room[1]), outline=mix(line, (0, 0, 0), 0.35))
        done(image, name)

    done(base(), "karte", FRAME)
    ring = Image.new("RGBA", (wide, high))
    ImageDraw.Draw(ring).rounded_rectangle((1, 1, wide - 2, high - 2), radius=7, fill=(255, 226, 150, 34), outline=(255, 226, 140, 255), width=4)
    save(ctx, "karte_an", ring, FRAME)

    back = Image.new("RGBA", (wide, high), (12, 6, 20, 255))
    card = gui("tarot/back")
    inner = (round((high - 8) * card.width / card.height), high - 8)
    back.paste(fitted(card, inner), ((wide - inner[0]) // 2, 4))
    done(back, "tarot")

    alone, together, camp = gui("start/alone"), gui("start/together"), gui("start/lobby")
    scene(alone.crop((34, 0, 168, 78)), "allein", GOLD)
    scene(together.crop((0, 0, 134, 78)), "gemeinsam", GOLD)
    scene(alone.crop((0, 0, 134, 78)), "art_standard", (110, 170, 96))
    hard = ImageOps.colorize(ImageOps.grayscale(alone.convert("RGB")), (14, 4, 6), (232, 120, 84), mid=(110, 26, 22)).convert("RGBA")
    scene(hard.crop((34, 0, 168, 78)), "art_hardcore", (190, 60, 50), (gui("sprites/group/broken_heart"), 64))
    dark = ImageEnhance.Brightness(ImageOps.colorize(ImageOps.grayscale(camp.convert("RGB")), (6, 2, 14), (226, 150, 190), mid=(74, 22, 62))).enhance(0.9).convert("RGBA")
    scene(dark.crop((70, 0, 250, 102)), "art_vampire", (150, 40, 90), (gui("sprites/vampire/emblem"), 96))

    # Der Spieltisch: je höher die Stufe, desto mehr Würfel; die letzte gehört Manuel selbst
    die = Image.open(ctx.source(f"assets/{MOD}/textures/item/master_die.png")).convert("RGBA")
    pale = Image.merge("RGBA", (*ImageOps.colorize(ImageOps.grayscale(die.convert("RGB")), (40, 38, 52), (190, 188, 206)).split(), die.getchannel("A")))
    for stage in range(4):
        line = (DIM, (150, 104, 214), (196, 120, 226), (236, 92, 150))[stage]
        image = base((58, 34, 96) if stage else (44, 42, 58), (20, 10, 36), line)
        size = 88 if stage < 2 else 64 if stage == 2 else 56
        spots = {0: [(0, 0)], 1: [(0, 0)], 2: [(-34, 8), (34, -8)], 3: [(-44, 14), (44, 14), (0, -18)]}[stage]
        for x, y in spots:
            image.alpha_composite(fitted(die if stage else pale, (size, size)), (wide // 2 + x - size // 2, (WORDS * FLAT - 12) // 2 + y - size // 2))
        done(image, f"stufe_{stage}")


def page(title: dict, filled: list) -> dict:
    spot = {"anchor_from": "top_middle", "anchor_to": "top_middle"}
    return {
        "karten": {"type": "panel", "size": list(WINDOW), "controls": [
            {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{FRAME}/brief", "layer": 0}},
            title, {"schliessen@kaw_gitter.schliessen": {"layer": 4}}, {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
            {"text@kaw_gitter.auskunft": {"offset": [10, 30], "size": [380, "default"], "max_size": [380, TOP - 33], "layer": 2}},
            {"leiste@kaw_menue.leiste": {"layer": 3}},
            {"auslage": {"type": "stack_panel", "orientation": "horizontal", "size": ["100%c", CARD[1]], "layer": 3, "collection_name": "form_buttons", **spot, "offset": [0, TOP],
                         "controls": [{f"karte{i}@kaw_menue.karte": {"collection_index": 1 + i}} for i in range(MOST)]}}]},
        "karte": {"type": "panel", "size": [CARD[0] + 3, CARD[1]], "bindings": filled, "controls": [
            {"grund": {"type": "image", "keep_ratio": False, "texture": f"{FRAME}/karte", "size": list(CARD), "layer": 1, **spot}},
            {"klein@kaw_gitter.knopfbild": {"size": [48, 48], "layer": 2, **spot, "offset": [0, 5]}},
            # ein Bild für die ganze Karte deckt das kleine zu
            {"voll": {"type": "image", "keep_ratio": False, "size": list(CARD), "layer": 3, **spot, "bindings": [
                {"binding_name": "#form_button_texture", "binding_name_override": "#texture", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"},
                {"binding_name": "#form_button_texture_file_system", "binding_name_override": "#texture_file_system", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"},
                {"binding_type": "view", "binding_condition": "always", "source_property_name": "(not ((#texture - '/karten/') = #texture))", "target_property_name": "#visible"}]}},
            {"wort@kaw_gitter.knopftext": {"color": [1, 1, 1], "size": [CARD[0] - 10, "default"], "max_size": [CARD[0] - 10, CARD[1] - WORDS - 4], "font_scale_factor": 0.8, "text_alignment": "center", "shadow": True, "layer": 4,
                                           **spot, "offset": [0, WORDS]}},
            {"taste@kaw_gitter.taste": {"size": list(CARD), "layer": 5, "anchor_from": "top_middle", "anchor_to": "top_middle", "controls": [
                {"hover": {"type": "image", "keep_ratio": False, "texture": f"{FRAME}/karte_an", "size": ["100%", "100%"], "layer": 1}}]}}]}}
