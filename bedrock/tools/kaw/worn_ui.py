"""Das Zubehör als gezeichnetes Fenster (rp/ui/kaw_zubehoer.json und seine Bilder): oben links steht der Held auf einem eigenen Feld, breit genug für große
Schwingen; darunter seine elf Plätze, daneben das Gepäck nach Arten geordnet, rechts, was alles zusammen bringt. Nichts schaltet um: Was wohin gehört, zeigt sich
unter der Maus – steht sie auf einem leeren Platz, leuchtet die passende Reihe im Gepäck, steht sie auf einem Teil, leuchten seine Plätze. Welcher Knopf wo
sitzt, steht hier; was er zeigt, schickt hero/worn_view.js."""
import json
import random

from PIL import Image, ImageDraw, ImageFilter

from .hero_ui import FLAT, QUIT, SIDE, WINDOW, box, buttons, corners, golden, mix, save, side_column

HOME = "textures/kaw/gui/fenster"
#: Das Feld des Helden (x, y, Breite, Höhe) und die Kante der Fläche, in die das Spiel ihn zeichnet. Am Gerät gemessen (PS5, Schwingen aus dem Ankleideraum, Stab in
#: der Hand): Er ist 1,93-mal so hoch wie diese Kante und beginnt an ihrem oberen Rand, die Schwingen reichen 3,2-mal so weit, der Stab ein Drittel unter die Füße
STAGE, FIGURE = (5, 5, 149, 118), 42
SLOT, COLUMN, LEVELS = 22, 36, (126, 163, 200)
HEAD, TALL = STAGE[1] + 10, FIGURE * 1.93                                          # Scheitel und Höhe des Helden
MIDDLE = STAGE[0] + STAGE[2] / 2


def _spot(column: int, level: int) -> tuple:
    return round(MIDDLE + (column - 1.5) * COLUMN - SLOT / 2), LEVELS[level]


#: Art -> linke obere Ecken ihrer Plätze (22 breit) unter dem Helden; darunter steht ihr Name. Die Ecke unten links gehört „Zurück“, wie beim Talentbaum
SPOTS = {"hood": [_spot(0, 0)], "necklace": [_spot(1, 0), _spot(2, 0)], "back": [_spot(3, 0)], "bracelet": [_spot(0, 1), _spot(1, 1)], "ring": [_spot(2, 1), _spot(3, 1)],
         "tabard": [_spot(1, 2)], "belt": [_spot(2, 2)], "cloak": [_spot(3, 2)]}
#: Gepäck: Spalte, je Art eine Überschrift und ihre Reihen zu vier Zellen; Kleidung und Rucksack teilen sich die letzten: je Art eine Spalte
BAG_X, BAG_Y, CELL, ROW, HEADING, ACROSS = 158, 20, 20, 19, 9, 4
GROUPS = {"necklace": 2, "ring": 2, "bracelet": 2, "belt": 1, "wear": 2}
WEAR = ["back", "hood", "tabard", "cloak"]
#: Knöpfe im Formular: 0 ist hier nicht zu sehen (nur als Liste), dann je Platz das Teil, einzelne (Kopfzeile, Gepäck, Knopf, Rucksack, Hinweis, Zurück), je Art
#: „noch mehr“, dann das Gepäck
PIECES, SINGLE, MORE, FIRST_BAG = 1, 12, 18, 23


def groups() -> dict:
    """Art -> (obere Kante der Überschrift, obere Kante der Zellen, Reihen, Nummer der ersten Zelle)"""
    out, y, first = {}, BAG_Y, 0
    for name, rows in GROUPS.items():
        out[name] = (y, y + HEADING, rows, first)
        y, first = y + HEADING + rows * ROW, first + rows * ACROSS
    return out


def shadow(size: tuple) -> Image.Image:
    """Der Schatten eines Helden an der Wand: weich, etwas schmaler als er selbst. Zeichnet das Spiel ihn, steht er genau davor; sonst ahnt man, wer hier stehen soll."""
    zoom, image = 4, Image.new("L", (size[0] // 2, size[1] // 2))
    big = Image.new("L", (image.width * zoom, image.height * zoom))
    pen, unit = ImageDraw.Draw(big), TALL / 32 * FLAT / 2 * zoom * 0.93
    middle, top = MIDDLE * FLAT / 2 * zoom, (HEAD + TALL * 0.05) * FLAT / 2 * zoom
    for x, y, w, h in ((-3.7, 0, 7.4, 7.8), (-3.7, 7.6, 7.4, 12.4), (-7.4, 8, 3.4, 11.4), (4, 8, 3.4, 11.4), (-3.6, 20, 3.3, 11.6), (0.3, 20, 3.3, 11.6)):
        pen.rounded_rectangle((middle + x * unit, top + y * unit, middle + (x + w) * unit, top + (y + h) * unit), radius=unit * 0.9, fill=255)
    return big.resize(image.size, Image.BOX).filter(ImageFilter.GaussianBlur(1.6)).resize(size, Image.BICUBIC)


def art(ctx) -> None:
    wide, high = WINDOW
    base, pen = golden()
    rng = random.Random("spiegel")
    edge, side = 154 * FLAT, SIDE[0] * FLAT - 3
    # links oben: ein Alkoven, in dem der Held steht, mit Licht von oben
    x0, y0, w, h = (v * FLAT for v in STAGE)
    back = Image.new("RGB", (1, h))
    for y in range(h):
        back.putpixel((0, y), mix((58, 45, 86), (24, 18, 40), (y / h) ** 0.8))
    base.paste(back.resize((w, h)), (x0, y0))
    glow = Image.new("L", (edge // 4, high * FLAT // 4))
    cx, floor = MIDDLE * FLAT / 4, (HEAD + TALL) * FLAT / 4
    ImageDraw.Draw(glow).polygon([(cx - 7, 0), (cx + 7, 0), (cx + 30, floor), (cx - 30, floor)], fill=90)
    ImageDraw.Draw(glow).ellipse((cx - 30, floor - 5, cx + 30, floor + 7), fill=130)
    glow = glow.filter(ImageFilter.GaussianBlur(4)).resize((edge, high * FLAT), Image.BICUBIC)
    glow.paste(0, (0, y0 + h, edge, glow.height))
    base.paste(Image.new("RGB", glow.size, (250, 214, 140)), (0, 0), glow.point(lambda v: v // 3))
    pen = ImageDraw.Draw(base)
    for _ in range(46):
        x, y = rng.randrange(x0 + 6, x0 + w - 6), rng.randrange(y0 + 6, y0 + h - 24)
        pen.point((x, y), fill=mix((70, 58, 100), (190, 176, 220), rng.random() ** 2))
    foot = round((HEAD + TALL) * FLAT)                                             # ein Podest unter den Füßen
    for i, (r, deep, color) in enumerate(((74, 13, (52, 41, 74)), (66, 10, (84, 66, 112)), (60, 7, (62, 49, 88)))):
        pen.ellipse((MIDDLE * FLAT - r, foot - deep + 2 - i * 3, MIDDLE * FLAT + r, foot + deep + 2 - i * 3), fill=color)
    dark = shadow((edge, high * FLAT))
    base.paste(Image.new("RGB", dark.size, (15, 11, 26)), (0, 0), dark.point(lambda v: v * 5 // 8))
    pen = ImageDraw.Draw(base)
    pen.rectangle((6, y0 + h, edge - 1, high * FLAT - 7), fill=(27, 21, 42))         # darunter die Plätze
    pen.line((6, y0 + h, edge - 1, y0 + h), fill=(120, 88, 38))
    for places in SPOTS.values():
        for x, y in places:
            slot(pen, x, y, SLOT)
    # Mitte: das Gepäck, je Art ein Fach
    pen.rectangle((edge, 6, side - 2, high * FLAT - 7), fill=(27, 21, 42))
    pen.line((edge, 6, edge, high * FLAT - 7), fill=(120, 88, 38))
    for top, cells, rows, _ in groups().values():
        pen.rectangle((edge + 4, top * FLAT + 1, side - 7, (cells + rows * ROW) * FLAT - 2), fill=(33, 26, 51))
        for row in range(rows):
            for column in range(ACROSS):
                slot(pen, BAG_X + column * CELL, cells + row * ROW, CELL - 2, dark=True)
    # rechts wie beim Talentbaum
    side_column(pen)
    box(pen, (6, 220, 26, 240), (32, 26, 50), (62, 52, 90), 1)
    corners(pen)
    save(ctx, "zubehoer", base, HOME)
    for name, image in buttons(*WIDE).items():
        save(ctx, f"{name.replace('knopf', 'knopf_breit')}", image, HOME)
    size = SLOT * FLAT + 8                                                        # ein belegter Platz ist golden gefasst
    halo = Image.new("L", (size, size))
    ImageDraw.Draw(halo).rounded_rectangle((4, 4, size - 5, size - 5), radius=6, fill=90)
    halo = halo.filter(ImageFilter.GaussianBlur(2.6))
    image = Image.merge("RGBA", (*(Image.new("L", (size, size), c) for c in (242, 193, 78)), halo))
    ink = ImageDraw.Draw(image)
    ink.rounded_rectangle((6, 6, size - 7, size - 7), radius=4, fill=(0, 0, 0, 0))
    ink.rounded_rectangle((4, 4, size - 5, size - 5), radius=5, outline=(242, 193, 78, 255), width=2)
    save(ctx, "platz_voll", image, HOME)
    # was unter der Maus zusammengehört, leuchtet: die Plätze einer Art neben der Figur …
    for kind, places in SPOTS.items():
        image = Image.new("RGBA", (AREA[2] * FLAT, AREA[3] * FLAT))
        for x, y in places:
            shine(image, x - AREA[0], y - AREA[1], SLOT, SLOT)
        save(ctx, f"ziel_{kind}", image, HOME)
    # … und ihr Fach im Gepäck
    for name, (wide_, high_) in RINGED.items():
        image = Image.new("RGBA", (wide_ * FLAT, high_ * FLAT))
        shine(image, 3, 3, wide_ - 6, high_ - 6)
        save(ctx, name, image, HOME)


#: Fläche der Plätze im Fenster; Rahmen um ein Fach mit zwei Reihen, mit einer, um eine Spalte (samt drei Punkten Schein ringsum)
AREA = (5, 122, 148, 119)
RINGED = {"fach_gross": (4 * CELL + 4, 2 * ROW + 5), "fach_reihe": (4 * CELL + 4, ROW + 5), "fach_spalte": (CELL + 4, 2 * ROW + 5)}


def shine(image: Image.Image, x: float, y: float, wide: float, high: float) -> None:
    """Ein leuchtender Rahmen um diese Fläche."""
    area = (x * FLAT - 2, y * FLAT - 2, (x + wide) * FLAT + 1, (y + high) * FLAT + 1)
    glow = Image.new("L", image.size)
    ImageDraw.Draw(glow).rounded_rectangle(area, radius=6, outline=255, width=6)
    glow = glow.filter(ImageFilter.GaussianBlur(3))
    ImageDraw.Draw(glow).rounded_rectangle((area[0] + 3, area[1] + 3, area[2] - 3, area[3] - 3), radius=4, fill=0)
    image.alpha_composite(Image.merge("RGBA", (*(Image.new("L", image.size, c) for c in (255, 226, 130)), glow)))
    ImageDraw.Draw(image).rounded_rectangle(area, radius=5, outline=(255, 244, 200, 255), width=2)


def slot(pen, x: float, y: float, size: float, dark=False) -> None:
    x0, y0, x1, y1 = x * FLAT, y * FLAT, (x + size) * FLAT - 1, (y + size) * FLAT - 1
    pen.rounded_rectangle((x0, y0, x1, y1), radius=4, fill=(18, 14, 30) if dark else (24, 19, 40), outline=(50, 41, 74) if dark else (92, 76, 126), width=1 if dark else 2)
    pen.line((x0 + 4, y0 + 2, x1 - 4, y0 + 2), fill=(12, 9, 20))


#: Der breite Knopf unten rechts
WIDE = (145, 18)
ICON = {"$t": [20, 20], "$drauf": f"{HOME}/reiter_drauf", "$drauf_mass": ["100%", "100%"]}


def screen(ctx, slots: dict) -> list[str]:
    """Die Seite; zurück kommt die Art jedes Platzes (0 bis 10)."""
    kinds = [kind for kind, (first, count) in sorted(slots.items(), key=lambda s: s[1][0]) for _ in range(count)]
    seen, cells, names = {}, [], []
    for place, kind in enumerate(kinds):
        x, y = SPOTS[kind][seen.get(kind, 0)]
        seen[kind] = seen.get(kind, 0) + 1
        _, top, rows, _ = groups()["wear" if kind in WEAR else kind]
        left, ring = (BAG_X + WEAR.index(kind) * CELL, "fach_spalte") if kind in WEAR else (BAG_X, "fach_gross" if rows == 2 else "fach_reihe")
        cells.append({f"platz{place}@kaw_gitter.platz": {
            "collection_index": PIECES + place, "offset": [x, y], "$t": [SLOT, SLOT], "$drauf": f"{HOME}/reiter_drauf", "$drauf_mass": ["100%", "100%"], "$weg": [SIDE[0] - x, SIDE[1] - y],
            "$bereich": f"{HOME}/{ring}", "$bereich_mass": list(RINGED[ring]), "$bereich_ort": [left - 3 - x, top - 3 - y]}})
        names.append({f"name{place}@kaw_gitter.astname": {"text": f"kaw.hero.worn.slot.{kind}", "color": [0.72, 0.68, 0.84], "font_scale_factor": 0.7, "size": [50, 8], "offset": [x - 14, y + SLOT + 1]}})
    more = []
    for number, (kind, (heading, top, rows, first)) in enumerate(groups().items()):
        names.append({f"fach_{kind}": {"type": "label", "text": f"kaw.hero.worn.group.{kind}", "color": [0.86, 0.78, 0.56], "font_scale_factor": 0.8, "layer": 1, "size": [72, 8],
                                       "anchor_from": "top_left", "anchor_to": "top_left", "offset": [BAG_X, heading + 1]}})
        more.append({f"mehr_{kind}@kaw_gitter.zeile": {"collection_index": MORE + number, "offset": [BAG_X + 64, heading], "size": [18, 9]}})
        for i in range(rows * ACROSS):
            x, y = BAG_X + i % ACROSS * CELL, top + i // ACROSS * ROW
            goal = WEAR[i % ACROSS] if kind == "wear" else kind
            cells.append({f"tasche{first + i}@kaw_gitter.tasche": {"collection_index": FIRST_BAG + first + i, "offset": [x, y], "$t": [CELL - 2, CELL - 2], "$weg": [SIDE[0] - x, SIDE[1] - y],
                                                                  "$drauf": f"{HOME}/reiter_drauf", "$drauf_mass": ["100%", "100%"],
                                                                  "$ziel": f"{HOME}/ziel_{goal}", "$ziel_mass": list(AREA[2:]), "$ziel_ort": [AREA[0] - x, AREA[1] - y]}})
    single = [
        {"zurueck@kaw_gitter.zeichenknopf": {"collection_index": SINGLE + 5, "offset": [6, 220], **ICON, **QUIT, "$zeichen": f"{HOME}/zurueck", "$weg": [SIDE[0] - 6, SIDE[1] - 220]}},
        {"stand@kaw_gitter.zeile": {"collection_index": SINGLE, "offset": [247, 29], "size": [145, 22]}},
        {"gepaeck@kaw_gitter.zeile": {"collection_index": SINGLE + 1, "offset": [158, 8], "size": [82, 12]}},
        {"tun@kaw_gitter.druckknopf": {"collection_index": SINGLE + 2, "offset": [296, 218]}},
        {"rucksack@kaw_gitter.druckknopf": {"collection_index": SINGLE + 3, "offset": [247, 218], "size": list(WIDE), "$knopf": f"{HOME}/knopf_breit", "$knopf_an": f"{HOME}/knopf_breit_an"}},
        {"hinweis@kaw_gitter.zeile": {"collection_index": SINGLE + 4, "offset": [247, 217], "size": [145, 24]}},
        *more,
    ]
    panel = {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons"}
    ctx.write("rp", "ui/kaw_zubehoer.json", {
        "namespace": "kaw_zubehoer",
        "seite": {"type": "panel", "size": list(WINDOW), "controls": [
            {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/zubehoer", "layer": 0}},
            {"buehne": {"type": "panel", "size": list(STAGE[2:]), "layer": 1, "clips_children": True, "anchor_from": "top_left", "anchor_to": "top_left", "offset": list(STAGE[:2]), "controls": [
                {"held": {"type": "panel", "size": [FIGURE, FIGURE], "anchor_from": "top_middle", "anchor_to": "top_middle", "offset": [0, HEAD - STAGE[1]],
                          "controls": [{"figur": {"type": "custom", "renderer": "live_player_renderer", "property_bag": {"#look_at_cursor": True}, "layer": 8}}]}}]}},
            {"kopf@kaw_gitter.kopf": {"layer": 24}},
            {"text@kaw_gitter.auskunft": {"offset": [247, 57], "layer": 23}},
            {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
            {"namen": {"type": "panel", "size": ["100%", "100%"], "layer": 22, "controls": names}},
            {"plaetze": {**panel, "layer": 22, "controls": [*cells, *single]}},
        ]},
    })
    return kinds


def build(ctx, slots: dict) -> str:
    art(ctx)
    kinds = screen(ctx, slots)
    ctx.report(f"Zubehörfenster mit {len(kinds)} Plätzen")
    return ("// Welcher Knopf des Zubehörfensters wo sitzt (rp/ui/kaw_zubehoer.json) – erzeugt von tools/kaw/worn_ui.py, nicht von Hand ändern.\n"
            f"/** Die Teile auf ihren Plätzen; einzelne: Kopfzeile, Gepäck, Knopf, Rucksack, Hinweis, Zurück; je Fach „noch mehr“; die Zellen des Gepäcks. */\n"
            f"export const PIECES = {PIECES}, SINGLE = {SINGLE}, MORE = {MORE}, FIRST_BAG = {FIRST_BAG}, BAG_CELLS = {sum(GROUPS.values()) * ACROSS};\n"
            f"/** Art -> ihre Zellen im Gepäck (Kleidung und Rucksack: je Art eine Spalte). */\n"
            f"export const ROOM = {json.dumps(room())};\n")


def room() -> dict:
    out = {}
    for kind, (_, _, rows, first) in groups().items():
        if kind == "wear":
            out.update({name: [first + column + row * ACROSS for row in range(rows)] for column, name in enumerate(WEAR)})
        else:
            out[kind] = list(range(first, first + rows * ACROSS))
    return out
