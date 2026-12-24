"""Das Zubehör als gezeichnetes Fenster (rp/ui/kaw_zubehoer.json und seine Bilder): der Held in der Mitte, um ihn seine elf Plätze, daneben das Gepäck,
rechts, was alles zusammen bringt. Welcher Knopf wo sitzt, steht hier; was er zeigt, schickt hero/worn_view.js."""
import math
import random

from PIL import Image, ImageDraw, ImageFilter

from .hero_ui import FLAT, SIDE, WINDOW, box, mix, save

HOME = "textures/kaw/gui/fenster"
MARK = "§b§a§u§g"
#: Art -> linke obere Ecken ihrer Plätze (22 breit), im Fenster; darunter steht ihr Name
SPOTS = {"hood": [(68, 8)], "necklace": [(16, 44), (120, 44)], "bracelet": [(16, 86), (120, 86)], "ring": [(16, 128), (120, 128)], "back": [(16, 170)], "cloak": [(120, 170)],
         "tabard": [(46, 188)], "belt": [(90, 188)]}
SLOT, BODY = 22, (79, 42, 124)                                                    # Mitte, Scheitel und Höhe der Figur
#: Gepäck: linke obere Ecke, Zellen je Reihe, Reihen, Abstand
BAG, ACROSS, DOWN, CELL = (158, 40), 4, 9, 20
#: Knöpfe im Formular: 0 ist hier nicht zu sehen (nur als Liste), dann je Platz das Teil, je Platz sein Rahmen, einzelne, das Gepäck
PIECES, RIMS, SINGLE, FIRST_BAG = 1, 12, 23, 29


def figure(pen, unit: float) -> None:
    """Eine Gestalt aus Stein, gebaut wie die Helden in Minecraft: Gesicht, Haar, Rumpf mit Gürtel, Arme und Beine mit Fugen dazwischen. Zeichnet das Spiel
    den Helden selbst, steht er genau davor."""
    middle, top = BODY[0] * FLAT, BODY[1] * FLAT
    unit *= FLAT

    def part(x, y, w, h, tone, light=0.16):
        x0, y0, x1, y1 = middle + x * unit, top + y * unit, middle + (x + w) * unit - 1, top + (y + h) * unit - 1
        color = mix((44, 37, 64), (104, 92, 138), tone)
        pen.rectangle((x0, y0, x1, y1), fill=color)
        pen.rectangle((x0, y0, x0 + unit * 0.55, y1), fill=mix(color, (255, 240, 210), light))
        pen.rectangle((x0, y0, x1, y0 + unit * 0.45), fill=mix(color, (255, 240, 210), light))
        pen.rectangle((x1 - unit * 0.55, y0, x1, y1), fill=mix(color, (8, 6, 14), 0.35))

    part(-4, 0, 8, 8, 0.72)                                                       # Kopf, Haar, Augen, Mund
    part(-4, 0, 8, 2.2, 0.28)
    part(-4, 2, 1, 2, 0.28)
    part(3, 2, 1, 2, 0.28)
    for x in (-3, 1):
        pen.rectangle((middle + x * unit, top + 4 * unit, middle + (x + 2) * unit - 1, top + 5 * unit - 1), fill=(214, 206, 236))
        pen.rectangle((middle + (x + (1 if x < 0 else 0)) * unit, top + 4 * unit, middle + (x + (2 if x < 0 else 1)) * unit - 1, top + 5 * unit - 1), fill=(60, 48, 92))
    pen.rectangle((middle - unit, top + 6.4 * unit, middle + unit - 1, top + 6.9 * unit), fill=(52, 42, 74))
    part(-3.7, 8.3, 7.4, 11.5, 0.42)                                               # Rumpf mit Kragen, Gürtel und Schnalle
    part(-2, 8.3, 4, 1, 0.72)
    part(-3.7, 17.4, 7.4, 1.5, 0.12)
    pen.rectangle((middle - unit * 0.8, top + 17.4 * unit, middle + unit * 0.8, top + 18.9 * unit), fill=(206, 160, 70))
    for x in (-8, 4.3):                                                           # Arme: Ärmel und Hand
        part(x, 8.3, 3.7, 8.6, 0.5)
        part(x, 17, 3.7, 2.8, 0.74)
    for x in (-3.8, 0.3):                                                         # Beine: Hose und Stiefel
        part(x, 20.2, 3.5, 7.6, 0.24)
        part(x - 0.15, 28, 3.8, 4, 0.06)


def art(ctx) -> None:
    wide, high = WINDOW
    base, rng = Image.new("RGB", (wide * FLAT, high * FLAT), (9, 7, 14)), random.Random("spiegel")
    pen = ImageDraw.Draw(base)
    for i, color in enumerate(((58, 40, 16), (224, 176, 74), (150, 104, 36), (30, 22, 14))):
        pen.rectangle((2 + i, 2 + i, wide * FLAT - 3 - i, high * FLAT - 3 - i), outline=color)
    # links: ein Alkoven, in dem der Held steht, mit Licht von oben
    edge, side = 154 * FLAT, SIDE[0] * FLAT - 3
    back = Image.new("RGB", (1, high * FLAT - 12))
    for y in range(back.height):
        back.putpixel((0, y), mix((40, 31, 62), (17, 13, 28), (y / back.height) ** 0.8))
    base.paste(back.resize((edge - 6, back.height)), (6, 6))
    glow = Image.new("L", (edge // 4, high * FLAT // 4))
    cx = BODY[0] * FLAT / 4
    ImageDraw.Draw(glow).polygon([(cx - 6, 0), (cx + 6, 0), (cx + 27, glow.height - 14), (cx - 27, glow.height - 14)], fill=90)
    ImageDraw.Draw(glow).ellipse((cx - 28, glow.height - 32, cx + 28, glow.height - 20), fill=120)
    glow = glow.filter(ImageFilter.GaussianBlur(4)).resize((edge, high * FLAT), Image.BICUBIC)
    base.paste(Image.new("RGB", glow.size, (250, 214, 140)), (0, 0), glow.point(lambda v: v // 3))
    pen = ImageDraw.Draw(base)
    for _ in range(60):
        x, y = rng.randrange(10, edge - 8), rng.randrange(10, high * FLAT - 30)
        pen.point((x, y), fill=mix((70, 58, 100), (190, 176, 220), rng.random() ** 2))
    foot = (BODY[1] + BODY[2]) * FLAT                                              # ein Podest unter den Füßen
    for i, (r, h, color) in enumerate(((84, 16, (52, 41, 74)), (76, 13, (84, 66, 112)), (70, 10, (62, 49, 88)))):
        pen.ellipse((BODY[0] * FLAT - r, foot - h + 2 - i * 3, BODY[0] * FLAT + r, foot + h + 2 - i * 3), fill=color)
    figure(pen, BODY[2] / 32)
    # feine Ketten vom Platz zur Stelle am Körper
    unit = BODY[2] / 32
    neck, arm, hand = (3, 8.6), (7.4, 15.4), (7.4, 19)
    for kind, (dx, dy) in (("necklace", neck), ("bracelet", arm), ("ring", hand)):
        for i, (x, y) in enumerate(SPOTS[kind]):
            sign = -1 if i == 0 else 1
            x0, y0 = (x + (SLOT if i == 0 else 0)) * FLAT, (y + SLOT / 2) * FLAT
            x1, y1 = (BODY[0] + sign * dx * unit) * FLAT, (BODY[1] + dy * unit) * FLAT
            for n in range(0, 41):
                t = n / 40
                px, py = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t + math.sin(t * math.pi) * 9
                if n % 2 == 0:
                    pen.rectangle((px - 1, py - 1, px, py), fill=(206, 160, 70) if n % 4 else (120, 88, 40))
            pen.ellipse((x1 - 3, y1 - 3, x1 + 3, y1 + 3), fill=(242, 193, 78), outline=(70, 46, 16))
    for places in SPOTS.values():
        for x, y in places:
            slot(pen, x, y, SLOT)
    # Mitte: das Gepäck
    pen.rectangle((edge, 6, side - 2, high * FLAT - 7), fill=(27, 21, 42))
    pen.line((edge, 6, edge, high * FLAT - 7), fill=(120, 88, 38))
    for row in range(DOWN):
        for column in range(ACROSS):
            slot(pen, BAG[0] + column * CELL, BAG[1] + row * CELL, CELL - 1, dark=True)
    # rechts wie beim Talentbaum
    pen.rectangle((side, 6, wide * FLAT - 7, high * FLAT - 7), fill=(24, 19, 38))
    pen.rectangle((side, 6, wide * FLAT - 7, 52 * FLAT), fill=(34, 26, 50))
    pen.line((side - 1, 6, side - 1, high * FLAT - 7), fill=(120, 88, 38))
    pen.line((side, 52 * FLAT, wide * FLAT - 7, 52 * FLAT), fill=(120, 88, 38))
    pen.line((side + 8, 212 * FLAT, wide * FLAT - 15, 212 * FLAT), fill=(70, 56, 92))
    box(pen, (6, 220, 26, 240), (32, 26, 50), (62, 52, 90), 1)
    for x in (4, wide * FLAT - 14):
        for y in (4, high * FLAT - 14):
            pen.rectangle((x - 2, y - 2, x + 11, y + 11), fill=(224, 176, 74), outline=(70, 46, 16))
            pen.rectangle((x + 2, y + 2, x + 7, y + 7), fill=(176, 34, 40), outline=(92, 14, 22))
            pen.point((x + 3, y + 3), fill=(255, 170, 160))
    save(ctx, "zubehoer", base, HOME)
    size = SLOT * FLAT + 8                                                        # Rahmen: belegt (golden), gewählt (hell)
    for name, line, shine in (("platz_voll", (242, 193, 78), 90), ("platz_wahl", (255, 255, 255), 230)):
        halo = Image.new("L", (size, size))
        ImageDraw.Draw(halo).rounded_rectangle((4, 4, size - 5, size - 5), radius=6, fill=shine)
        halo = halo.filter(ImageFilter.GaussianBlur(2.6))
        image = Image.merge("RGBA", (*(Image.new("L", (size, size), c) for c in line), halo))
        ink = ImageDraw.Draw(image)
        ink.rounded_rectangle((6, 6, size - 7, size - 7), radius=4, fill=(0, 0, 0, 0))
        ink.rounded_rectangle((4, 4, size - 5, size - 5), radius=5, outline=(*line, 255), width=2)
        save(ctx, name, image, HOME)


def slot(pen, x: float, y: float, size: float, dark=False) -> None:
    x0, y0, x1, y1 = x * FLAT, y * FLAT, (x + size) * FLAT - 1, (y + size) * FLAT - 1
    pen.rounded_rectangle((x0, y0, x1, y1), radius=4, fill=(18, 14, 30) if dark else (24, 19, 40), outline=(50, 41, 74) if dark else (92, 76, 126), width=1 if dark else 2)
    pen.line((x0 + 4, y0 + 2, x1 - 4, y0 + 2), fill=(12, 9, 20))


def screen(ctx, slots: dict) -> list[str]:
    """Die Seite; zurück kommt die Art jedes Platzes (0 bis 10)."""
    kinds = [kind for kind, (first, count) in sorted(slots.items(), key=lambda s: s[1][0]) for _ in range(count)]
    seen, cells, names, rims = {}, [], [], []
    for place, kind in enumerate(kinds):
        x, y = SPOTS[kind][seen.get(kind, 0)]
        seen[kind] = seen.get(kind, 0) + 1
        cells.append({f"platz{place}@kaw_gitter.platz": {"collection_index": PIECES + place, "offset": [x, y], "$weg": [SIDE[0] - x, SIDE[1] - y]}})
        rims.append({f"rahmen{place}@kaw_gitter.knopfbild": {"collection_index": RIMS + place, "offset": [x - 2, y - 2], "size": [SLOT + 4, SLOT + 4]}})
        names.append({f"name{place}@kaw_gitter.astname": {"text": f"kaw.hero.worn.slot.{kind}", "color": [0.72, 0.68, 0.84], "font_scale_factor": 0.7, "size": [50, 8], "offset": [x - 14, y + SLOT + 1]}})
    for i in range(ACROSS * DOWN):
        x, y = BAG[0] + i % ACROSS * CELL, BAG[1] + i // ACROSS * CELL
        cells.append({f"tasche{i}@kaw_gitter.tasche": {"collection_index": FIRST_BAG + i, "offset": [x, y], "$weg": [SIDE[0] - x, SIDE[1] - y]}})
    single = [
        {"zurueck@kaw_gitter.zeichenknopf": {"collection_index": SINGLE + 5, "offset": [6, 220], "$zeichen": f"{HOME}/zurueck", "$weg": [SIDE[0] - 6, SIDE[1] - 220]}},
        {"stand@kaw_gitter.zeile": {"collection_index": SINGLE, "offset": [247, 29], "size": [145, 22]}},
        {"wofuer@kaw_gitter.zeile": {"collection_index": SINGLE + 1, "offset": [158, 9], "size": [82, 30]}},
        {"alle@kaw_gitter.lernknopf": {"collection_index": SINGLE + 2, "offset": [175, 222]}},
        {"rucksack@kaw_gitter.zeichenknopf": {"collection_index": SINGLE + 3, "offset": [38, 178], "$zeichen": "textures/kaw/item/backpack", "$weg": [SIDE[0] - 38, SIDE[1] - 178]}},
        {"hinweis@kaw_gitter.zeile": {"collection_index": SINGLE + 4, "offset": [247, 214], "size": [145, 28]}},
    ]
    panel = {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons"}
    ctx.write("rp", "ui/kaw_zubehoer.json", {
        "namespace": "kaw_zubehoer",
        "fenster": {
            "type": "panel", "size": ["100%", "100%"], "$kennung": MARK,
            "bindings": [
                {"binding_name": "#title_text", "binding_type": "global"},
                {"binding_type": "view", "source_property_name": "(not ((#title_text - $kennung) = #title_text))", "target_property_name": "#visible"},
            ],
            "controls": [
                {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/zubehoer", "layer": 0}},
                {"held": {"type": "panel", "size": [64, 64], "layer": 1, "anchor_from": "top_left", "anchor_to": "top_left", "offset": [BODY[0] - 32, BODY[1]],
                          "controls": [{"figur": {"type": "custom", "renderer": "live_player_renderer", "property_bag": {"#look_at_cursor": True}, "layer": 8}}]}},
                {"kopf@kaw_gitter.kopf": {"layer": 24}},
                {"auskunft@kaw_gitter.auskunft": {"layer": 23}},
                {"namen": {"type": "panel", "size": ["100%", "100%"], "layer": 22, "controls": names}},
                {"rahmen": {**panel, "layer": 21, "controls": rims}},
                {"plaetze": {**panel, "layer": 22, "controls": [*cells, *single]}},
            ],
        },
    })
    return kinds


def build(ctx, slots: dict) -> str:
    art(ctx)
    kinds = screen(ctx, slots)
    ctx.report(f"Zubehörfenster mit {len(kinds)} Plätzen")
    return ("// Welcher Knopf des Zubehörfensters wo sitzt (rp/ui/kaw_zubehoer.json) – erzeugt von tools/kaw/worn_ui.py, nicht von Hand ändern.\n"
            f'export const MARK = "{MARK}";\n'
            f"/** Die Teile auf ihren Plätzen, deren Rahmen, einzelne (Kopfzeile, „wofür“, „alle zeigen“, Rucksack, Hinweis, Zurück), das Gepäck. */\n"
            f"export const PIECES = {PIECES}, RIMS = {RIMS}, SINGLE = {SINGLE}, FIRST_BAG = {FIRST_BAG}, BAG_CELLS = {ACROSS * DOWN};\n")
