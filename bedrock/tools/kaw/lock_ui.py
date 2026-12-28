"""Zwei kleine Fenster aus Java 1.1:

„pin“ – das Zahlenschloss am Fass (client/lock/BarrelPinScreen): ein Stück Fass mit zwei Eisenbändern, vier Ziffernfelder, eine Zeile, zwölf Tasten. Die Zahlentasten 0 bis 9 der Tastatur drücken
mit. Stimmt die PIN, stehen an der Stelle der Tasten „Öffnen“ und „Schloss abnehmen“ (scripts/craft/barrel_lock.js).
    grid(player, { page: PAGES.pin, title, cells })     zwölf Tasten (1 bis 9, zurück, 0, Haken), zwei breite Knöpfe, vier Ziffernfelder, die Zeile
    Ein Ziffernfeld nennt vorn sein Aussehen: §c§0 schlicht, §c§1 hier geht es weiter (goldener Rand), §c§2 ein grüner Punkt (die PIN stimmt), §c§3 ein heller (eine verdeckte Ziffer).

„copy“ – Reparatur abschreiben: die neun Felder der Werkbank, wie Java sie dafür verlangt, ein Pfeil und was herauskommt (scripts/craft/copying.js).
    grid(player, { page: PAGES.copy, title, cells })    neun Felder, das Ergebnis, der Knopf, die Zeile. Ein Feld mit §c§2 vorn fehlt noch (roter Rand); was es ist, zeigt sich unter der Maus.

Jeder Druck schließt das Formular und bringt ein neues; über einen Realm dauert das eine Viertelsekunde."""
import random

from PIL import Image, ImageDraw

from .hero_ui import FLAT, corners, golden, mix, save, shortcut

HOME = "textures/kaw/gui/fenster"
#: Kennzeichen der beiden Fenster: für die Wurzel (window_ui.pages) und für das Script (data/windows.js, PAGES)
MARKS = {"pin": "§v§0", "copy": "§v§1"}
PAGES = {MARKS["pin"]: "kaw_menue.pin", MARKS["copy"]: "kaw_menue.abschrift"}
#: Das Zahlenschloss: Größe; Tasten (Größe, Abstand, linke obere Ecke); Ziffernfelder ebenso; Oberkante der Zeile; die breiten Knöpfe; die dunkle Platte unter dem Kreuz (Ecke, Kante)
SIZE, KEY, GAP, KEYS = (172, 230), (42, 26), 4, (19, 95)
CELL, CELLS, LINE = (28, 32), (24, 38), 78
WIDE = ((134, 26), ((19, 108), (19, 142)))
SHUT, BAND = ((145, 18), 14), 11
#: Farben wie in Java
RIM, WOOD, GRAIN, IRON, DARK, HOLE, GOLD = (28, 18, 10), (106, 74, 42), (92, 63, 35), (138, 141, 147), (85, 88, 94), (20, 16, 12), (242, 194, 58)
PALE = [0.95, 0.9, 0.77]
#: Das Abschreiben: Größe; Felder (Größe, Abstand, Ecke); das Ergebnis; Knopf; Zeile (Ecke, Größe)
SHEET, SLOT, PITCH, FIELD, MADE = (200, 178), 28, 30, (16, 28), (150, 58)
BUTTON, WORDS = (27, 153), ((12, 122), (176, 28))
corner = {"anchor_from": "top_left", "anchor_to": "top_left"}
word = {"binding_name": "#form_button_text", "binding_type": "collection", "binding_collection_name": "form_buttons", "binding_condition": "always"}


def key_image(size: tuple, face: tuple, edge: tuple) -> Image.Image:
    """Eine steinerne Taste mit heller Kante oben und dunkler unten."""
    wide, high = size[0] * FLAT, size[1] * FLAT
    image, chance = Image.new("RGB", (wide, high), edge), random.Random(f"{size}{face}")
    pen = ImageDraw.Draw(image)
    for y in range(FLAT, high - FLAT, FLAT):
        for x in range(FLAT, wide - FLAT, FLAT):
            shade = chance.randint(-5, 5)
            pen.rectangle((x, y, x + FLAT - 1, y + FLAT - 1), fill=tuple(c + shade for c in face))
    lit, dim = mix(face, (255, 255, 255), .38), mix(face, (0, 0, 0), .32)
    pen.rectangle((FLAT, FLAT, wide - FLAT - 1, 2 * FLAT - 1), fill=lit)
    pen.rectangle((FLAT, FLAT, 2 * FLAT - 1, high - FLAT - 1), fill=lit)
    pen.rectangle((FLAT, high - 3 * FLAT, wide - FLAT - 1, high - FLAT - 1), fill=dim)
    pen.rectangle((wide - 2 * FLAT, 2 * FLAT, wide - FLAT - 1, high - FLAT - 1), fill=dim)
    return image


def art(ctx) -> None:
    wide, high = (v * FLAT for v in SIZE)
    base, chance = Image.new("RGB", (wide, high), RIM), random.Random("Fass")
    pen, edge = ImageDraw.Draw(base), 2 * FLAT
    pen.rectangle((edge, edge, wide - edge - 1, high - edge - 1), fill=WOOD)
    for x in range(edge, wide - edge, FLAT):                                       # die Maserung läuft in jeder Daube von oben nach unten
        y = edge
        while y < high - edge:
            long, tone = chance.randint(8, 40), chance.choice((-6, -3, 0, 0, 3, 5))
            pen.rectangle((x, y, x + FLAT - 1, min(high - edge, y + long) - 1), fill=tuple(c + tone for c in WOOD))
            y += long
    for i in range(1, 8):                                                          # acht Dauben
        x = round(wide * i / 8 / FLAT) * FLAT
        pen.rectangle((x, edge, x + FLAT - 1, high - edge - 1), fill=GRAIN)
    for y in (edge, high - edge - BAND * FLAT):                                    # oben und unten ein Eisenband mit Nieten
        pen.rectangle((edge, y, wide - edge - 1, y + BAND * FLAT - 1), fill=IRON)
        pen.rectangle((edge, y, wide - edge - 1, y + FLAT - 1), fill=mix(IRON, (255, 255, 255), .25))
        pen.rectangle((edge, y + (BAND - 1) * FLAT, wide - edge - 1, y + BAND * FLAT - 1), fill=DARK)
        for i in range(6):
            x = round((12 + i * 29) * FLAT)
            pen.rectangle((x, y + 4 * FLAT, x + 3 * FLAT - 1, y + 7 * FLAT - 1), fill=DARK)
            pen.rectangle((x, y + 4 * FLAT, x + 2 * FLAT - 1, y + 5 * FLAT - 1), fill=mix(IRON, (255, 255, 255), .4))
    (x, y), side = SHUT                                                            # auf Holz sähe man das Kreuz zum Schließen kaum
    pen.rectangle((x * FLAT, y * FLAT, (x + side) * FLAT - 1, (y + side) * FLAT - 1), fill=DARK)
    pen.rectangle((x * FLAT + 1, y * FLAT + 1, (x + side) * FLAT - 2, (y + side) * FLAT - 2), fill=HOLE)
    save(ctx, "pin", base, HOME)
    for name, tint in (("pin_punkt", (243, 230, 196)), ("pin_punkt_gut", (155, 224, 122))):      # eine verdeckte Ziffer
        dot = Image.new("RGBA", (8 * FLAT, 8 * FLAT))
        for row, (start, wide) in enumerate(((2, 4), (1, 6), (0, 8), (0, 8), (0, 8), (0, 8), (1, 6), (2, 4))):
            ImageDraw.Draw(dot).rectangle((start * FLAT, row * FLAT, (start + wide) * FLAT - 1, (row + 1) * FLAT - 1), fill=mix(tint, (0, 0, 0), .28) if row > 5 else tint)
        save(ctx, name, dot, HOME)
    for name, line in (("pin_feld", DARK), ("pin_feld_an", GOLD)):
        image = Image.new("RGB", (CELL[0] * FLAT, CELL[1] * FLAT), line)
        ImageDraw.Draw(image).rectangle((FLAT + 1, FLAT + 1, image.width - FLAT - 2, image.height - FLAT - 2), fill=HOLE)
        save(ctx, name, image, HOME)
    for tail, size in (("", KEY), ("_breit", WIDE[0])):
        save(ctx, f"pin_taste{tail}", key_image(size, (112, 112, 114), (8, 7, 6)), HOME)
        save(ctx, f"pin_taste{tail}_an", key_image(size, (128, 130, 138), (250, 250, 250)), HOME)
    save(ctx, "pin_taste_zu", key_image(KEY, (46, 44, 43), (8, 7, 6)), HOME)

    base, pen = golden(*SHEET)
    pen.rectangle((6, 6, SHEET[0] * FLAT - 7, SHEET[1] * FLAT - 7), fill=(22, 17, 35))
    pen.rectangle((6, 6, SHEET[0] * FLAT - 7, 24 * FLAT), fill=(34, 26, 50))
    pen.line((6, 24 * FLAT, SHEET[0] * FLAT - 7, 24 * FLAT), fill=(120, 88, 38))
    corners(pen, *SHEET)
    for x, y, size in [*((*spot(i), SLOT) for i in range(9)), (*MADE, 34)]:
        pen.rounded_rectangle((x * FLAT, y * FLAT, (x + size) * FLAT - 1, (y + size) * FLAT - 1), radius=4, fill=(18, 14, 30), outline=(92, 76, 126), width=2)
    x, y = 113 * FLAT, (MADE[1] + 17) * FLAT                                       # der Pfeil zum Ergebnis
    pen.rectangle((x, y - 4, x + 15 * FLAT, y + 3), fill=(224, 176, 74))
    pen.polygon([(x + 14 * FLAT, y - 9 * FLAT), (x + 27 * FLAT, y - 1), (x + 14 * FLAT, y + 9 * FLAT - 1)], fill=(224, 176, 74))
    save(ctx, "abschrift", base, HOME)
    lack = Image.new("RGBA", (SLOT * FLAT, SLOT * FLAT))
    ImageDraw.Draw(lack).rounded_rectangle((0, 0, lack.width - 1, lack.height - 1), radius=4, fill=(120, 20, 20, 70), outline=(226, 76, 62, 255), width=2)
    save(ctx, "abschrift_fehlt", lack, HOME)
    board = Image.new("RGB", (WORDS[1][0] * FLAT, WORDS[1][1] * FLAT), (28, 22, 44))
    ImageDraw.Draw(board).rectangle((0, 0, board.width - 1, board.height - 1), outline=(120, 88, 38))
    save(ctx, "abschrift_tafel", board, HOME)


def spot(i: int) -> tuple:
    return FIELD[0] + i % 3 * PITCH, FIELD[1] + i // 3 * PITCH


def shown(rule: str) -> list:
    return [word, {"binding_type": "view", "binding_condition": "always", "source_property_name": rule, "target_property_name": "#visible"}]


def picture(name: str, **more) -> dict:
    return {"type": "image", "keep_ratio": False, "texture": f"{HOME}/{name}", "size": ["100%", "100%"], **more}


def label(size, **more) -> dict:
    return {"color": PALE, "size": size, "text_alignment": "center", "shadow": True, **more}


def place(name: str, i: int, at: tuple, size: tuple, *controls) -> dict:
    return {name: {"type": "panel", "size": list(size), **corner, "offset": list(at), "collection_index": i, "controls": list(controls)}}


def digits() -> dict:
    keys = []
    for i in range(12):
        x, y = KEYS[0] + i % 3 * (KEY[0] + GAP), KEYS[1] + i // 3 * (KEY[1] + GAP)
        # die Zahlentasten drücken mit; für die Null hat das Spiel eine eigene Kennung
        own = {k: v for k, v in shortcut(i + 1).items() if k != "$ziffer"} if i < 9 else {"$kuerzel": "button.slot0", "$ohne_kuerzel": False} if i == 10 else {}
        keys.append(place(f"taste{i}", i, (x, y), KEY,
                          {"zu": picture("pin_taste_zu", layer=1, bindings=shown("(('%.3s' * #form_button_text) = '§c')"))},
                          {"an@kaw_gitter.taste": {"layer": 2, "default_control": "default", **own, "controls": [{"default": picture("pin_taste", layer=1)}, {"hover": picture("pin_taste_an", layer=1)}]}},
                          {"wort@kaw_gitter.knopftext": label([KEY[0] - 6, "default"], font_scale_factor=1.5, layer=6)}))
    wide = [place(f"breit{i}", 12 + i, at, WIDE[0],
                  {"an@kaw_gitter.taste": {"layer": 2, "default_control": "default", "controls": [{"default": picture("pin_taste_breit", layer=1)}, {"hover": picture("pin_taste_breit_an", layer=1)}]}},
                  {"wort@kaw_gitter.knopftext": label([WIDE[0][0] - 10, "default"], layer=6)}) for i, at in enumerate(WIDE[1])]
    cells = [place(f"feld{i}", 14 + i, (CELLS[0] + i * (CELL[0] + GAP), CELLS[1]), CELL,
                   {"grund": picture("pin_feld", layer=1)},
                   {"dran": picture("pin_feld_an", layer=2, bindings=shown("(('%.6s' * #form_button_text) = '§c§1')"))},
                   {"wort@kaw_gitter.knopftext": label([CELL[0] - 4, "default"], font_scale_factor=2, shadow=False, layer=3)},
                   *({name: {**picture(image, layer=3, bindings=shown(f"(('%.6s' * #form_button_text) = '{sign}')")), "size": [8, 8]}} for name, image, sign in (("verdeckt", "pin_punkt", "§c§3"), ("gut", "pin_punkt_gut", "§c§2"))))
             for i in range(4)]
    return {"type": "panel", "size": list(SIZE), "controls": [
        {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/pin", "layer": 0}},
        {"titel": {"type": "label", "text": "#title_text", "localize": False, "color": [0.95, 0.76, 0.23], "shadow": True, "layer": 2, "size": [SIZE[0] - 40, "default"], "text_alignment": "center",
                   "anchor_from": "top_middle", "anchor_to": "top_middle", "offset": [0, 19], "bindings": [{"binding_name": "#title_text", "binding_condition": "always"}]}},
        {"schliessen@kaw_gitter.schliessen": {"layer": 12, "offset": [SHUT[0][0] + SHUT[1] / 2 - 158, SHUT[0][1] + SHUT[1] / 2 - 13.5]}}, {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
        {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 2, "controls": [
            *keys, *wide, *cells, place("zeile", 18, (6, LINE), (SIZE[0] - 12, 12), {"wort@kaw_gitter.knopftext": label(["100%", "default"], max_size=["100%", 20], layer=1)})]}}]}


def copying() -> dict:
    fields = []
    for i in range(10):
        (x, y), size = (spot(i), SLOT) if i < 9 else (MADE, 34)
        fields.append(place(f"feld{i}", i, (x, y), (size, size),
                            {"bild@kaw_gitter.knopfbild": {"size": [24, 24], "layer": 1, "anchor_from": "center", "anchor_to": "center"}},
                            {"fehlt": picture("abschrift_fehlt", layer=2, bindings=shown("(('%.6s' * #form_button_text) = '§c§2')"))},
                            {"aus@kaw_gitter.schautaste": {"layer": 3, "controls": [{"hover": picture("reiter_drauf", layer=1, controls=[
                                {"tafel": {**picture("abschrift_tafel", layer=30, controls=[{"text@kaw_gitter.knopftext": label([WORDS[1][0] - 10, "default"], max_size=[WORDS[1][0] - 10, WORDS[1][1] - 4], layer=1)}]),
                                           "size": list(WORDS[1]), **corner, "offset": [WORDS[0][0] - x, WORDS[0][1] - y]}}])}]}}))
    return {"type": "panel", "size": list(SHEET), "controls": [
        {"grund@kaw_gitter.bild": {"size": ["100%", "100%"], "texture": f"{HOME}/abschrift", "layer": 0}},
        {"titel@kaw_gitter.titel": {"size": [SHEET[0] - 34, 20], "offset": [12, 4], "layer": 3}},
        {"schliessen@kaw_gitter.schliessen": {"layer": 6}}, {"ruhe@kaw_gitter.ruhe": {"layer": 1}},
        {"plaetze": {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "layer": 3, "controls": [
            *fields,
            {"tun@kaw_gitter.druckknopf": {"collection_index": 10, "offset": list(BUTTON), "size": [145, 18], "$knopf": f"{HOME}/knopf_breit", "$knopf_an": f"{HOME}/knopf_breit_an"}},
            place("zeile", 11, WORDS[0], WORDS[1], {"wort@kaw_gitter.knopftext": label(["100%", "default"], max_size=["100%", WORDS[1][1]], layer=1)})]}}]}


def pages() -> dict:
    return {"pin": digits(), "abschrift": copying()}
