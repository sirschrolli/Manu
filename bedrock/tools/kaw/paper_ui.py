"""Das Pergament: dieselben vier Seiten wie in window_ui.py – Liste, Text, Brief, Raster –, aber in der Haut, die in Java die Fenster der Siedlung, der Aufträge,
des Handels und des Heers haben: helles Pergament in dunklem Holz mit goldenen Ecken, der Titel auf blauem Tuch, Knöpfe aus Holz, die Reihen wie aufgeklebte
Karten. Welche Fenster so aussehen, entscheidet core/menu.js am Schlüssel ihres Titels; Held, Zauberei, Sterne, Dungeon und Einstellungen bleiben dunkel.

Gemalt ist nichts Neues: Rahmen, Tuch und Pergament kommen aus dem Bild des Java-Fensters (textures/gui/quests.png), nur anders zugeschnitten. Die Bausteine sind
die der dunklen Seiten, mit anderen Bildern und dunkler Schrift – gebaut werden sie hier als eigene (Namensraum kaw_papier), damit nichts über Variablen läuft."""
import json

from PIL import Image, ImageDraw

from .cards_ui import CARD, WORDS
from .common import MOD
from .hero_ui import FLAT, SIDE, WINDOW, save

HOME = "textures/kaw/gui/fenster"
#: Schrift auf Pergament, Überschriften darauf, Schrift auf Holz
INK, HEAD, CREAM = [0.18, 0.11, 0.05], [0.5, 0.24, 0.04], [1, 0.96, 0.84]
#: So dick ist der Rahmen, so hoch das Tuch
EDGE, CLOTH = 5, 22
WOOD = {"dark": (28, 18, 10), "deep": (46, 29, 16), "plain": (116, 73, 42), "light": (164, 116, 74), "hover": (142, 96, 56), "shine": (192, 144, 96), "gold": (224, 176, 74)}
#: dunkles Bild -> das auf Pergament
PICTURES = {"liste": "papier_liste", "brief": "papier_text", "raster": "papier_raster", "tafel": "papier_tafel", "reihe": "papier_reihe", "reihe_an": "papier_reihe_an", "strich": "papier_strich",
            "leiste": "holz_leiste", "leiste_an": "holz_leiste_an", "fuss": "holz_fuss", "fuss_an": "holz_fuss_an", "knopf_breit": "holz_breit", "knopf_breit_an": "holz_breit_an", "reiter_drauf": "papier_drauf", "karte": "holz_karte", "bildrahmen": "papier_rahmen"}
#: Was es noch einmal in dieser Haut gibt; alles andere (Tasten, Kreuz, Knopfbilder) teilen sich beide
OWN = {"kaw_gitter": ["liste", "lesen", "reihen", "reihe", "reihentext", "reihenkopf", "strich", "textundreihen", "langtext", "auskunft", "knopftext", "tafel", "drauf", "rasterfach", "druckknopf"],
       "kaw_menue": ["brief", "bildbrief", "fussknopf", "raster", "leiste", "karten", "karte", "landkarte", "bauplan", "blaupause", "kompass"]}


def stretched(image: Image.Image, size: tuple, margin: int) -> Image.Image:
    """Größer oder kleiner, ohne einen Punkt zu verzerren: Der Rand bleibt, die Mitte wird gespiegelt fortgesetzt."""
    def spots(old: int, new: int) -> list:
        middle = old - 2 * margin
        return [i if i < margin else old - (new - i) if i >= new - margin else margin + (k if (k := (i - margin) % (2 * middle)) < middle else 2 * middle - 1 - k) for i in range(new)]
    xs, ys, source = spots(image.width, size[0]), spots(image.height, size[1]), image.load()
    out = Image.new("RGB", size)
    target = out.load()
    for y, from_y in enumerate(ys):
        for x, from_x in enumerate(xs):
            target[x, y] = source[from_x, from_y]
    return out


def sheet(ctx) -> dict:
    """Die Teile des Java-Fensters: Holzrahmen, Tuch (samt goldener Borte), Pergament."""
    whole = Image.open(ctx.source(f"assets/{MOD}/textures/gui/quests.png")).convert("RGB")
    wide, high = whole.size
    # Der Rahmen ist dort sieben Punkte dick; zwei der mittleren fallen weg
    keep = lambda n: [i for i in range(n) if i not in (3, 4, n - 4, n - 5)]
    frame, source = Image.new("RGB", (wide - 4, high - 4)), whole.load()
    pen = frame.load()
    for y, from_y in enumerate(keep(high)):
        for x, from_x in enumerate(keep(wide)):
            pen[x, y] = source[from_x, from_y]
    return {"frame": frame, "cloth": whole.crop((7, 7, wide - 7, 29)), "paper": whole.crop((22, 42, wide - 22, high - 20))}


def parchment(source: Image.Image, size: tuple) -> Image.Image:
    """Ein Blatt in beliebiger Größe: die Mitte des Java-Pergaments, gespiegelt fortgesetzt, der Rand nachgedunkelt wie dort. Etwas heller ist es, weil Bedrock
    nur sechzehn Schriftfarben hat – Kupfer und Grün sind blasser als die Tinten in Java."""
    out = Image.blend(stretched(source, size, 0), Image.new("RGB", size, (252, 243, 218)), 0.34)
    pen = out.load()
    for y in range(size[1]):
        for x in range(size[0]):
            near = min(x, y, size[0] - 1 - x, size[1] - 1 - y)
            if near < 9:
                shade = 1 - 0.2 * (1 - near / 9) ** 1.6
                pen[x, y] = tuple(int(c * shade) for c in pen[x, y])
    return out


def art(ctx, spots: list, pitch: int, bar: int, knob: tuple, foot: tuple, row: tuple, wide_knob: tuple) -> None:
    """`spots`: linke obere Ecken der Fächer; `bar`: wo die Leiste anfängt; dann die Größen der Knöpfe."""
    parts = sheet(ctx)
    wide, high = WINDOW

    def page() -> Image.Image:
        image = stretched(parts["frame"], WINDOW, 12)
        image.paste(parchment(parts["paper"], (wide - 2 * EDGE, high - 2 * EDGE)), (EDGE, EDGE))
        return image

    def cloth(image, x: int, across: int) -> None:
        image.paste(stretched(parts["cloth"], (across, CLOTH), 6), (x, EDGE))
        ImageDraw.Draw(image).line((x, EDGE + CLOTH, x + across - 1, EDGE + CLOTH), fill=(150, 122, 78))

    def plank(image, x: int, across: int) -> None:
        """Die Leiste unten: ein Brett mit goldener Borte."""
        pen, top = ImageDraw.Draw(image), bar - 3
        pen.rectangle((x, top, x + across - 1, high - EDGE - 1), fill=(74, 47, 26))
        for y in range(top + 2, high - EDGE, 6):
            pen.line((x, y, x + across - 1, y), fill=(66, 41, 22))
        pen.line((x, top, x + across - 1, top), fill=(200, 147, 44))
        pen.line((x, top + 1, x + across - 1, top + 1), fill=(46, 29, 16))
        for i in range(x, x + across, 4):
            pen.point((i, top), fill=(138, 94, 22))

    side = SIDE[0] - 1
    post = lambda image: ImageDraw.Draw(image).rectangle((side - 2, EDGE, side - 1, high - EDGE - 1), fill=(118, 90, 52))      # zwischen Reihen und Text
    listed = page()
    plank(listed, EDGE, side - 2 - EDGE)
    post(listed)
    cloth(listed, side, wide - EDGE - side)
    save(ctx, PICTURES["liste"], listed, HOME)
    text = page()
    plank(text, EDGE, wide - 2 * EDGE)
    cloth(text, EDGE, wide - 2 * EDGE)
    save(ctx, PICTURES["brief"], text, HOME)
    grid = listed.copy()
    pen = ImageDraw.Draw(grid)
    for x, y in spots:
        pen.rectangle((x, y, x + pitch - 3, y + pitch - 3), fill=(205, 183, 140), outline=(166, 138, 92))
        pen.line((x + 1, y + 1, x + pitch - 4, y + 1), fill=(178, 152, 106))
        pen.line((x + 1, y + 1, x + 1, y + pitch - 4), fill=(178, 152, 106))
    save(ctx, PICTURES["raster"], grid, HOME)
    note = parchment(parts["paper"], (153, 192))                                # was etwas ist, wenn die Maus darauf steht
    ImageDraw.Draw(note).rectangle((0, 0, 152, 191), outline=(118, 90, 52))
    save(ctx, PICTURES["tafel"], note, HOME)

    for name, fill, line in ((PICTURES["reihe"], (240, 226, 190), (182, 152, 104)), (PICTURES["reihe_an"], (255, 244, 212), (200, 138, 42))):
        image = Image.new("RGB", row, fill)
        pen = ImageDraw.Draw(image)
        pen.rectangle((0, 0, row[0] - 1, row[1] - 1), outline=line)
        pen.line((1, row[1] - 2, row[0] - 2, row[1] - 2), fill=(212, 190, 146) if name == PICTURES["reihe"] else line)
        if name == PICTURES["reihe_an"]:
            pen.rectangle((1, 1, row[0] - 2, row[1] - 2), outline=line)
        save(ctx, name, image, HOME)
    for name, size in (("holz_leiste", knob), ("holz_fuss", foot), ("holz_breit", wide_knob)):
        for tail, edge, body, top in (("", WOOD["dark"], WOOD["plain"], WOOD["light"]), ("_an", WOOD["gold"], WOOD["hover"], WOOD["shine"])):
            image = Image.new("RGB", size, body)
            pen = ImageDraw.Draw(image)
            for y in range(4, size[1] - 3, 5):
                pen.line((2, y, size[0] - 3, y), fill=tuple(c - 8 for c in body))
            pen.rectangle((0, 0, size[0] - 1, size[1] - 1), outline=edge)
            pen.line((1, 1, size[0] - 2, 1), fill=top)
            pen.line((1, size[1] - 2, size[0] - 2, size[1] - 2), fill=(74, 46, 24))
            save(ctx, f"{name}{tail}", image, HOME)
    save(ctx, PICTURES["strich"], Image.new("RGB", (8, 2), (182, 152, 104)), HOME)
    # Karten hängen hier an Brettern: Holz mit goldenem Rand, das Feld für die Schrift dunkel
    across, tall, top = CARD[0] * FLAT, CARD[1] * FLAT, WORDS * FLAT - 12
    board = Image.new("RGBA", (across, tall))
    pen = ImageDraw.Draw(board)
    pen.rounded_rectangle((0, 0, across - 1, tall - 1), radius=8, fill=(*WOOD["dark"], 255))
    pen.rounded_rectangle((2, 2, across - 3, tall - 3), radius=7, fill=(*WOOD["plain"], 255), outline=(150, 104, 36, 255), width=3)
    for y in range(12, tall - 8, 9):
        pen.line((7, y, across - 8, y), fill=(*(c - 9 for c in WOOD["plain"]), 255))
        pen.line((7 + y * 37 % 90, y + 4, 40 + y * 37 % 110, y + 4), fill=(*(c + 8 for c in WOOD["plain"]), 255))
    pen.rectangle((8, top, across - 9, tall - 9), fill=(34, 21, 12, 255), outline=(*WOOD["dark"], 255))
    save(ctx, PICTURES["karte"], board, HOME)
    frame = Image.new("RGB", (66, 66), (226, 206, 160))                         # ein Bild im Holzrahmen
    pen = ImageDraw.Draw(frame)
    for i, color in enumerate((WOOD["dark"], WOOD["light"], WOOD["plain"], WOOD["plain"], WOOD["deep"], (190, 164, 118))):
        pen.rectangle((i, i, 65 - i, 65 - i), outline=color)
    for x, y in ((1, 1), (62, 1), (1, 62), (62, 62)):
        pen.rectangle((x, y, x + 2, y + 2), fill=WOOD["gold"])
    save(ctx, PICTURES["bildrahmen"], frame, HOME)
    ring = Image.new("RGBA", (24, 24))
    ImageDraw.Draw(ring).rectangle((0, 0, 23, 23), fill=(255, 240, 200, 70), outline=(200, 138, 42, 255), width=2)
    save(ctx, PICTURES["reiter_drauf"], ring, HOME)


def screen(screens: dict) -> dict:
    """Die Bausteine in dieser Haut. `screens`: die dunklen, Name des Namensraums -> Inhalt."""
    names = {f"{space}.{name}" for space, own in OWN.items() for name in own}

    def dressed(value, wood: bool):
        if isinstance(value, dict):
            return {dressed(key, wood): dressed(part, wood) for key, part in value.items()}
        if isinstance(value, list):
            return CREAM if value == [1, 1, 1] and wood else [dressed(part, wood) for part in value]
        if not isinstance(value, str):
            return value
        if value.startswith(f"{HOME}/") and value[len(HOME) + 1:] in PICTURES:
            return f"{HOME}/{PICTURES[value[len(HOME) + 1:]]}"
        lead, at, ref = value.rpartition("@")
        return f"{lead}{at}kaw_papier.{ref.split('.')[1]}" if ref in names else value

    out = {"namespace": "kaw_papier"}
    for space, own in OWN.items():
        for name in own:
            key, spec = next((k, v) for k, v in screens[space].items() if k.partition("@")[0] == name)
            out[dressed(key, False)] = dressed(json.loads(json.dumps(spec)), name in ("leiste", "fussknopf", "druckknopf", "karte"))
    for name in ("knopftext", "auskunft"):
        out[name]["color"] = INK
    head = out["reihenkopf"]["controls"][0]
    next(iter(head.values())).update(color=HEAD, shadow=False)
    return out
