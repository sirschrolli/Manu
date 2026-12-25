"""Die Heldenleiste am Bildschirm: baut rp/ui/kaw_held.json und malt die Medaillen mit der Stufe. Was darin steht, schickt scripts/hero/hud.js als Teil der einen
Zustandsnachricht (scripts/core/screen.js, Bausteine und Rechenregeln in anzeigen.py):

    kaw:held    l0070 a1 x0654 h047 k04 r27 t0003     Stufe (Bild) · Tafel zu sehen? · was der Leiste fehlt (Tausendstel) · Herzen · goldene · Rüstung · Tode
    kaw:magie   a1 x0383 s0400 whirlwind....... …     Tafel zu sehen? · was dem Mana fehlt · was dem Schatten fehlt · Fähigkeit (16) · Text (28, mit Leerzeichen aufgefüllt)
    kaw:satz    der eine übersetzte Text ganz hinten: der Hinweis über der Erfahrung

Die Herzen des Spiels treten nur ab, solange in dieser Nachricht wirklich Herzen stehen (hud_screen.held.part.json).

ETAGEN über der Schnellleiste (Punkte über dem unteren Rand), damit nie etwas aufeinander liegt: bis 31 Schnellleiste und Erfahrung, 31–61 die Reihen (Herzen,
goldene, Rüstung; rechts Hunger, Luft, Reittier), 63–75 der Name des Gegenstands (nur seine erste Zeile), 77–94 zwei Zeilen anderer Themen (`hud_line`), ab 96
aufwärts der Text der Aktionsleiste (Erzähler, Meldungen)."""
from PIL import Image, ImageDraw

from .anzeigen import HEAD, at, cut, label, none, own, picture, read, rest, some

POST = "textures/kaw/gui/hero"
#: Breite der beiden Tafeln, Höhe wie die Schnellleiste
WIDE, HIGH = 126, 22
#: So groß steht die Medaille da; gemalt ist sie doppelt so fein
MEDAL = 18
#: Ziffern der Medaille: große für ein und zwei Stellen, mittlere für drei, schmale für vier
BIG = {"0": ".#####. ####### ##...## ##...## ##...## ##...## ##...## ##...## ####### .#####.", "1": "...##.. ..###.. .####.. ...##.. ...##.. ...##.. ...##.. ...##.. .###### .######",
       "2": ".#####. ####### ##...## .....## ....##. ...##.. ..##... .##.... ####### #######", "3": ".#####. ####### ##...## .....## ..####. ..####. .....## ##...## ####### .#####.",
       "4": "....##. ...###. ..####. .##.##. ##..##. ####### ####### ....##. ....##. ....##.", "5": "####### ####### ##..... ######. ####### .....## .....## ##...## ####### .#####.",
       "6": "..####. .#####. ##..... ##..... ######. ####### ##...## ##...## ####### .#####.", "7": "####### ####### .....## ....##. ....##. ...##.. ...##.. ..##... ..##... ..##...",
       "8": ".#####. ####### ##...## ##...## .#####. ####### ##...## ##...## ####### .#####.", "9": ".#####. ####### ##...## ##...## ####### .###### .....## .....## .#####. .####.."}
MIDDLE = {"0": ".###. ##.## ##.## ##.## ##.## ##.## ##.## .###.", "1": "..##. .###. ..##. ..##. ..##. ..##. ..##. .####", "2": ".###. ##.## ...## ..##. .##.. ##... ##... #####",
          "3": ".###. ##.## ...## ..##. ..##. ...## ##.## .###.", "4": "...## ..### .#.## ##.## ##### ...## ...## ...##", "5": "##### ##... ####. ...## ...## ...## ##.## .###.",
          "6": ".###. ##... ##... ####. ##.## ##.## ##.## .###.", "7": "##### ...## ...## ..##. ..##. .##.. .##.. .##..", "8": ".###. ##.## ##.## .###. ##.## ##.## ##.## .###.",
          "9": ".###. ##.## ##.## ##.## .#### ...## ...## .###."}
SLIM = {"0": ".##. #### #..# #..# #..# #### .##.", "1": ".## ### .## .## .## .## .##"}


# ------------------------------------------------------------------------------------------------------------ Medaillen
def digits(text: str) -> Image.Image:
    """Die Stufe als Maske, so groß es in die Medaille passt."""
    letters = [(BIG if len(text) < 3 else MIDDLE if len(text) == 3 else SLIM)[c].split() for c in text]
    mask = Image.new("L", (sum(len(rows[0]) + 1 for rows in letters) - 1, len(letters[0])))
    x = 0
    for rows in letters:
        for y, row in enumerate(rows):
            for i, c in enumerate(row):
                if c == "#":
                    mask.putpixel((x + i, y), 255)
        x += len(rows[0]) + 1
    return mask


def ring() -> Image.Image:
    """Die leere Medaille: Goldrand mit Licht von links oben, dunkler Grund, oben ein roter Stein."""
    side = 2 * MEDAL
    image, middle = Image.new("RGBA", (side, side)), (side / 2, side / 2 + 1)
    mix = lambda a, b, f: tuple(round(u + (v - u) * f) for u, v in zip(a, b))  # noqa: E731
    for y in range(side):
        for x in range(side):
            dx, dy = x + 0.5 - middle[0], y + 0.5 - middle[1]
            r = (dx * dx + dy * dy) ** 0.5
            light = max(0.0, min(1.0, 0.5 - (dx + dy) / 34))
            if r < 10.6:
                color = mix((40, 35, 56), (18, 15, 26), min(1, r / 10.6))
            elif r < 11.6:
                color = mix((92, 62, 16), (60, 38, 8), light)                 # innen liegt der Rand im Schatten
            elif r < 15.4:
                color = mix(mix((160, 116, 34), (246, 214, 124), light), (255, 244, 196) if light > 0.5 else (120, 82, 20), 0.55 if r > 14.4 else 0)
            elif r < 16.9:
                color = (13, 10, 16)
            else:
                continue
            image.putpixel((x, y), (*color, 255))
    pen, gem = ImageDraw.Draw(image), MEDAL
    pen.polygon([(gem - 4, 3), (gem - 1, 0), (gem, 0), (gem + 3, 3), (gem, 7), (gem - 1, 7)], (13, 10, 16, 255))
    for y, row in enumerate(("..WW..", ".RRRr.", "RRRRrr", ".RRrr.", "..dd..")):
        for i, c in enumerate(row):
            if c != ".":
                image.putpixel((gem - 3 + i, 1 + y), {"W": (255, 168, 158, 255), "R": (228, 66, 74, 255), "r": (178, 36, 48, 255), "d": (120, 18, 32, 255)}[c])
    return image


def medal(level: int, empty: Image.Image) -> Image.Image:
    image, mask = empty.copy(), digits(str(level))
    left, top = round(MEDAL - mask.width / 2), round(MEDAL + 1 - mask.height / 2)
    for y in range(-1, mask.height + 1):
        for x in range(-1, mask.width + 1):
            near = [(x + a, y + b) for a in (-1, 0, 1) for b in (-1, 0, 1)]
            if any(0 <= u < mask.width and 0 <= v < mask.height and mask.getpixel((u, v)) for u, v in near):
                image.putpixel((left + x, top + y), (13, 10, 16, 255))
    for y in range(mask.height):
        f = y / max(1, mask.height - 1)
        for x in range(mask.width):
            if mask.getpixel((x, y)):
                image.putpixel((left + x, top + y), (255, round(246 - 40 * f), round(200 - 120 * f), 255))
    return image


# ------------------------------------------------------------------------------------------------------------ Oberfläche
def words(field: str, expression: str, layer: int, size: list, bindings=(), **more) -> dict:
    """Eine Zeile Text; was nicht in ihr Feld passt, kürzt das Spiel mit „…“."""
    one = label(field, expression, 0.75, size=size, layer=layer, text_alignment="left", **more)
    return {**one, "bindings": [*one["bindings"], *bindings]}


def gauge(field: str, frame: str, first: int, last: int, **more) -> dict:
    """Rahmen und Füllung: Die Nachricht sagt, wie viel davon fehlt (Tausendstel)."""
    return {"type": "panel", "size": ["100% - 25px", 6], "layer": 2, **more, "controls": [
        {"rahmen": picture(f"{POST}/hud/{frame}_rahmen", ["100%", "100%"], 1)},
        {"fuellung": picture(f"{POST}/hud/{frame}_fuellung", ["100% - 2px", 4], 2, clip_direction="left", clip_pixelperfect=False,
                             bindings=[read(field, f"(.001 * {cut(first, last)})", "#clip_ratio")])}]}


def row(name: str, letter: int, first: int, last: int, **more) -> dict:
    """Eine Reihe Herzen oder Rüstung samt Zahl. Steht in der Nachricht null, ist sie nicht da und nimmt auch keinen Platz ein."""
    return {name: picture("#texture", [108, 10], 2, visible=False, **more, bindings=[
        read("z", f"('{POST}/hud/' + {cut(letter, last)})", "#texture"), read("z", some(first, last), "#visible")])}


ROWS = (("ruestung", 19, 20, 22), ("gold", 16, 17, 19), ("leben", 12, 13, 16))


def left() -> dict:
    """Medaille, Hinweis, darunter die Erfahrung – und wer schon einmal starb, sieht daneben den Schädel mit der Zahl; die Leiste macht ihm Platz."""
    flat = lambda wide, one, **more: {"type": "panel", "size": [wide, 8], "controls": [one], **more}  # noqa: E731
    dead = {"type": "stack_panel", "orientation": "horizontal", "visible": False, "size": ["100%c", 8], "bindings": [read("z", some(23, 27), "#visible")], "controls": [
        {"kopf": flat(11, {"bild": picture(f"{POST}/hud/kopf", [7, 7], 1, **at("left_middle", 3, 0))})},
        {"zahl": flat("100%cm", {"wert": {**words("z", f"('§7' + {cut(23, 27)})", 1, ["default", "default"]), **at("top_left", 0, 0.4)}})}]}
    return {"type": "panel", "visible": False, "size": ["100%", HIGH], "max_size": [WIDE, HIGH], "bindings": [read("z", some(6, 7), "#visible")], "controls": [
        {"grund": picture(f"{POST}/hud/plate", ["100%", "100%"], 1)},
        {"medaille": picture("#texture", [MEDAL, MEDAL], 3, **at("top_left", 2, 2), bindings=[read("z", f"('{POST}/stufe/' + {cut(0, 5)})", "#texture")])},
        {"satz": words("z", rest(HEAD), 3, ["100% - 26px", 8], **at("top_left", 23, 3.4))},
        {"fuss": {"type": "stack_panel", "orientation": "horizontal", "size": ["100% - 26px", 8], "layer": 2, **at("top_left", 22, 12), "controls": [
            {"feld": flat("fill", {"leiste": gauge("z", "erfahrung", 8, 12, size=["100%", 6], layer=0, **at("center"))})}, {"tode": dead}]}}]}


def right() -> dict:
    return {"type": "panel", "visible": False, "size": ["100%", HIGH], "max_size": [WIDE, HIGH], "bindings": [read("magie", some(1, 2), "#visible")], "controls": [
        {"grund": picture(f"{POST}/hud/plate", ["100%", "100%"], 1)},
        {"rahmen": picture(f"{POST}/hud/frame", [18, 18], 2, **at("top_right", -2, 2))},
        {"kunst": picture("#texture", [16, 16], 3, **at("top_right", -3, 3), bindings=[read("magie", cut(12, 28), "#name"), own(f"('{POST}/ability/' + (#name - '.'))", "#texture")])},
        {"schatten": picture(f"{POST}/hud/schatten", [16, 16], 4, **at("top_right", -3, 3), clip_direction="down", clip_pixelperfect=False, bindings=[read("magie", f"(.001 * {cut(8, 12)})", "#clip_ratio")])},
        {"satz": words("magie", cut(28, 56), 3, ["100% - 27px", 8], **at("top_left", 4, 3.4))},
        {"leiste": gauge("magie", "mana", 3, 7, **at("top_left", 3, 13))}]}


def lines() -> dict:
    """Zwei Zeilen anderer Themen über der Schnellleiste (Zauberstab, Turnier, Überfall): die dritte Etage."""
    return label("hudT", scale=0.75, layer=2, size=[320, "default"])


def layouts() -> dict:
    half = lambda name, side, wide, y: {"type": "panel", "size": [wide, HIGH], **at(f"bottom_{side}", 0, y), "controls": [  # noqa: E731
        {f"{name}@kaw_held.{name}": {"anchor_from": f"{'right' if side == 'left' else 'left'}_middle", "anchor_to": f"{'right' if side == 'left' else 'left'}_middle"}}]}
    seen = lambda name: [{"binding_name": name, "binding_name_override": "#visible", "binding_type": "global"}]  # noqa: E731
    here = [read("z", some(13, 16), "#visible")]
    stack = lambda rows, **place: {"type": "stack_panel", "orientation": "vertical", "visible": False, "size": [108, "100%c"], **place, "bindings": here, "controls": rows}  # noqa: E731
    down, screen = [row(*r) for r in ROWS], {"type": "panel", "size": ["100%", "100%"]}
    # Tasten und Gamepad: neben der Schnellleiste, die Reihen an ihrem gewohnten Platz darüber (die Zahl links davon)
    keys = {**screen, "bindings": seen("#hud_visible_centered"), "controls": [
        {"links": half("held", "left", "50% - 95px", -1.5)}, {"rechts": half("magie", "right", "50% - 95px", -1.5)},
        {"reihen": stack(down, anchor_from="bottom_middle", anchor_to="bottom_left", offset=[-118, -31])},
        {"zeilen@kaw_held.zeilen": at("bottom_middle", 0, -77)}]}
    # Tippen in der Mitte: Neben der breiteren Schnellleiste ist kein Platz, die Tafeln stehen über den Reihen – unseren oder denen des Spiels
    panels = {"tafeln": {"type": "panel", "size": ["100%", HIGH + 1], "controls": [
        {"links": {**half("held", "left", "50% - 1px", 0), **at("top_left")}}, {"rechts": {**half("magie", "right", "50% - 1px", 0), **at("top_right")}}]}}
    theirs = {"platz": {"type": "panel", "visible": False, "size": ["100%", 21], "bindings": [read("z", none(13, 16), "#visible")]}}
    touch = {**screen, "bindings": seen("#hud_visible_centered_touch"), "controls": [
        {"stapel": {"type": "stack_panel", "orientation": "vertical", "size": [256, "100%c"], **at("bottom_middle", 0, -31), "controls": [panels, {"reihen": stack(down)}, theirs]}},
        {"zeilen@kaw_held.zeilen": at("bottom_middle", 0, -101)}]}
    # Handy: Reihen oben links, wo auch das Spiel seine Herzen zeigt
    phone = {**screen, "bindings": seen("#hud_visible_not_centered"), "controls": [
        {"links": half("held", "left", "50% - 1px", -34)}, {"rechts": half("magie", "right", "50% - 1px", -34)},
        {"reihen": stack([row(*r) for r in reversed(ROWS)], **at("top_left", 2, 2))},
        {"zeilen@kaw_held.zeilen": at("bottom_middle", 0, -77)}]}
    return {"tastatur": keys, "tippen": touch, "handy": phone}


def run(ctx) -> None:
    empty = ring()
    folder = ctx.rp / POST / "stufe"
    folder.mkdir(parents=True, exist_ok=True)
    for level in range(1001):
        file = folder / f"l{level:04d}.png"
        ctx._make_room(file)
        medal(level, empty).quantize(64, method=Image.Quantize.FASTOCTREE).save(file)
    ctx.write("rp", "ui/kaw_held.json", {"namespace": "kaw_held", "held": left(), "magie": right(), "zeilen": lines(), **layouts()})
    ctx.report("Heldenleiste: 1001 Medaillen")
