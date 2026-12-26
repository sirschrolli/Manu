"""Die Heldenleiste am Bildschirm: baut rp/ui/kaw_held.json und malt die Ziffern der Stufe. Was darin steht, schickt scripts/hero/hud.js als Teil der einen
Zustandsnachricht (scripts/core/screen.js, Bausteine und Rechenregeln in anzeigen.py):

    kaw:held    l2070 a1 x0654 t0003     Stufe (wie viele Ziffern, dann drei; 4 heißt tausend) · Tafel zu sehen (2: die des Vampirs)? · was der Leiste fehlt
                (Tausendstel) · Tode (beim Vampir: Blut)
    kaw:leben   r1 a b 0350 §l23½        Reihe zu sehen? · volle Schicht darunter · ihre Farbe · was ihr fehlt · die Zahl – ebenso kaw:gold und kaw:panzer
    kaw:magie   a1 x0383 s0400 whirlwind....... …     Tafel zu sehen? · was dem Mana fehlt · was dem Schatten fehlt · Fähigkeit (16) · Text (28, mit Leerzeichen aufgefüllt)
    kaw:zauber  z1 s0400 fire            Zauber des Stabs: zu sehen? · was dem Schatten fehlt · sein Bild
    kaw:ritt    m10 x0340 n0240    großes Reittier: zu sehen (10: über dem Hunger, 01: über der Luft)? · was ihm fehlt · Lebenspunkte
    kaw:wirk    w200000000000010   oben rechts unsere eigenen Wirkungen (wirkzeichen.py)
    kaw:satz    der eine übersetzte Text ganz hinten: der Hinweis über der Erfahrung

KEIN BILDWECHSEL IM SPIEL. Ein Bild, das die PS5 noch nicht geladen hat, fehlt 183 ms lang ganz (Film vom 24.12., Bild für Bild) – früher gab es je Punktzahl ein
eigenes, und die Herzen blitzten bei jedem Treffer. Jetzt sind es rund siebzig kleine Bilder; was sich ändert, wird abgeschnitten, eingeblendet oder steht als Schrift da.
Geladen werden sie alle beim Aufbau (`stock` in anzeigen.py).

Die Herzen des Spiels treten nur ab, solange in dieser Nachricht wirklich Herzen stehen (hud_screen.held.part.json).

ETAGEN über der Schnellleiste (Punkte über dem unteren Rand), damit nie etwas aufeinander liegt: bis 31 Schnellleiste und Erfahrung, 31–61 die Reihen (Herzen,
goldene, Rüstung; rechts Hunger, Luft, Reittier), 63–75 der Name des Gegenstands (nur seine erste Zeile), 77–94 zwei Zeilen anderer Themen (`hud_line`), ab 96
aufwärts der Text der Aktionsleiste (Erzähler, Meldungen).

DER NAME DES GEGENSTANDS steht zwei Sekunden (hud_screen.held.part.json, `kaw_name_da`). Das Spiel ließe ihn 0,04 Sekunden je Zeichen stehen und zählt dabei die ganze
Beschreibung mit: fünfzehn Sekunden beim Speer des Schöpfers. Solange er stand, kostete er – im Film vom 24.12., dreimal verglichen bei gleicher Waffe im selben Kampf –
sechs bis zwölf Millisekunden je Bild (tools/film_takt.py). Mit leerer Hand kostete derselbe Text nichts: Teuer ist wohl, dass das Spiel die Beschreibung des Gehaltenen
für die Bindung in jedem Bild neu zusammensetzt. Darum fragt der Name nur noch einmal (`once`). Bliebe er auf einem Gerät damit leer, stünde er wenigstens ein Drittel einer
Sekunde lang da: So lange liegt der gewöhnlich gebundene darüber (`kaw_kurz`)."""
from PIL import Image, ImageDraw

from .common import MOD
from .anzeigen import HEAD, at, cut, label, own, picture, read, rest, some
from .wirkzeichen import signs

POST = "textures/kaw/gui/hero"
#: Breite der beiden Tafeln, Höhe wie die Schnellleiste
WIDE, HIGH = 126, 22
#: So groß steht die Medaille da; gemalt sind Ring und Ziffern doppelt so fein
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
#: „1000“ in schmalen Ziffern
ONE, ZERO = ".## ### .## .## .## .## .##".split(), ".##. #### #..# #..# #..# #### .##.".split()
THOUSAND = [".".join((one, zero, zero, zero)) for one, zero in zip(ONE, ZERO)]


# ------------------------------------------------------------------------------------------------------------ Medaillen
def digit(rows: list) -> Image.Image:
    """Eine Ziffer (oder „1000“): oben hell, unten golden, dunkel umrandet."""
    image = Image.new("RGBA", (len(rows[0]) + 2, len(rows) + 2))
    inked = {(x, y) for y, row in enumerate(rows) for x, c in enumerate(row) if c == "#"}
    for x, y in inked:
        for u in (-1, 0, 1):
            for v in (-1, 0, 1):
                image.putpixel((x + 1 + u, y + 1 + v), (13, 10, 16, 255))
    for x, y in inked:
        f = y / max(1, len(rows) - 1)
        image.putpixel((x + 1, y + 1), (255, round(246 - 40 * f), round(200 - 120 * f), 255))
    return image


def drops(count: int, color: tuple, shine: tuple) -> Image.Image:
    """So viele Blutstropfen nebeneinander, je vier Bildpunkte breit, dunkel gesäumt."""
    shape = (".#..", ".##.", "####", "#*##", "####", ".##.")[-6:]
    image = Image.new("RGBA", (5 * count + 1, 8))
    for turn in ("rim", "fill"):
        for i in range(count):
            for y, row in enumerate(shape):
                for x, c in enumerate(row):
                    if c == ".":
                        continue
                    if turn == "rim":
                        for u in (-1, 0, 1):
                            for v in (-1, 0, 1):
                                if 0 <= 5 * i + 1 + x + u < image.width:
                                    image.putpixel((5 * i + 1 + x + u, y + 1 + v), (13, 8, 12, 255))
                    else:
                        image.putpixel((5 * i + 1 + x, y + 1), (*(shine if c == "*" else color), 255))
    return image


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


# ------------------------------------------------------------------------------------------------------------ Oberfläche
def words(field: str, expression: str, layer: int, size: list, bindings=(), **more) -> dict:
    """Eine Zeile Text; was nicht in ihr Feld passt, kürzt das Spiel mit „…“."""
    one = label(field, expression, 0.75, **{"size": size, "layer": layer, "text_alignment": "left", **more})
    return {**one, "bindings": [*one["bindings"], *bindings]}


def gauge(field: str, frame: str, first: int, last: int, inner=("100% - 2px", 4), **more) -> dict:
    """Rahmen und Füllung: Die Nachricht sagt, wie viel davon fehlt (Tausendstel)."""
    return {"type": "panel", "size": ["100% - 25px", 6], "layer": 2, **more, "controls": [
        {"rahmen": picture(f"{POST}/hud/{frame}_rahmen", ["100%", "100%"], 1)},
        {"fuellung": picture(f"{POST}/hud/{frame}_fuellung", list(inner), 2, clip_direction="left", clip_pixelperfect=False,
                             bindings=[read(field, f"(.001 * {cut(first, last)})", "#clip_ratio")])}]}


def row(box: str, picturesque: str, tint: list) -> dict:
    """Eine Reihe Herzen oder Rüstung: unten die volle Schicht davor (oder leere Fassungen), darüber ihre eigene, rechts abgeschnitten, links die Zahl. Steht in der
    Nachricht null, ist sie nicht da und nimmt auch keinen Platz ein."""
    icons = lambda layer, **more: picture("#texture", [81, 9], layer, **at("top_left", 27, 0), **more)  # noqa: E731
    name = lambda letter: read(box, f"('{POST}/hud/{picturesque}_' + {cut(letter, letter + 1)})", "#texture")  # noqa: E731
    return {box: {"type": "panel", "visible": False, "size": [108, 10], "layer": 2, "bindings": [read(box, some(1, 2), "#visible")], "controls": [
        {"unten": icons(1, bindings=[name(2)])},
        {"oben": icons(2, clip_direction="left", clip_pixelperfect=False, bindings=[name(3), read(box, f"(.001 * {cut(4, 8)})", "#clip_ratio")])},
        {"zahl": {**label(box, layer=1, size=[26, 10], text_alignment="right", color=tint, **at("top_left")), "bindings": [read(box, cut(8, 17), "#roh"), own("(#roh - '.')", "#text")]}}]}}


ROWS = (("panzer", "panzer", [0.92, 0.94, 1]), ("gold", "reihe", [1, 0.9, 0.6]), ("leben", "reihe", [1, 0.84, 0.84]))


def medal() -> dict:
    """Die Stufe in ihrer Medaille: ein Ring, darin eine, zwei oder drei Ziffern – je Stellenzahl ein eigenes Feld, damit sie immer genau in der Mitte stehen."""
    def field(count: int, size: str, wide: int, high: int) -> dict:
        whole, middle, places = count * (wide + 1) - 1, MEDAL, []                  # in Bildpunkten der Ziffern (halbe Punkte)
        for i in range(count):
            x, y = middle - whole / 2 + i * (wide + 1) - 1, middle + 1 - high / 2 - 1
            places.append({f"ziffer_{i}": picture("#texture", [(wide + 2) / 2, (high + 2) / 2], 2, **at("top_left", x / 2, y / 2), bindings=[
                read("held", f"('{POST}/hud/{size}' + {cut(5 - count + i, 6 - count + i)})", "#texture")])})
        return {"type": "panel", "visible": False, "size": [MEDAL, MEDAL], "controls": places, "bindings": [read("held", cut(1, 2), "#n"), own(f"(#n = {count})", "#visible")]}
    wide, high = len(THOUSAND[0]), len(THOUSAND)
    thousand = {"type": "panel", "visible": False, "size": [MEDAL, MEDAL], "bindings": [read("held", cut(1, 2), "#n"), own("(#n = 4)", "#visible")], "controls": [
        {"tausend": picture(f"{POST}/hud/tausend", [(wide + 2) / 2, (high + 2) / 2], 2, **at("top_left", (MEDAL - wide / 2 - 1) / 2, (MEDAL - high / 2) / 2))}]}
    return {"type": "panel", "size": [MEDAL, MEDAL], "layer": 3, "controls": [
        {"ring": picture(f"{POST}/hud/medaille", ["100%", "100%"], 1)},
        {"eine": field(1, "gross", 7, 10)}, {"zwei": field(2, "gross", 7, 10)}, {"drei": field(3, "mittel", 5, 8)}, {"vier": thousand}]}


def left() -> dict:
    """Medaille, Hinweis, darunter die Erfahrung – und wer schon einmal starb, sieht daneben den Schädel mit der Zahl; die Leiste macht ihm Platz. Ein Vampir steigt
    nicht auf, er lebt vom Blut: statt der Medaille die Fledermaus, statt der Erfahrung zwanzig Tropfen (events/vampire/hud.js)."""
    flat = lambda wide, *all, **more: {"type": "panel", "size": [wide, 8], "controls": list(all), **more}  # noqa: E731
    kind = lambda n, one: {**one, "visible": False, "bindings": [*one.get("bindings", []), read("held", cut(6, 7), "#n"), own(f"(#n = {n})", "#visible")]}  # noqa: E731
    dead = {"type": "stack_panel", "orientation": "horizontal", "visible": False, "size": ["100%c", 8], "bindings": [read("held", some(13, 17), "#visible")], "controls": [
        {"kopf": flat(11, {"bild": kind(1, picture(f"{POST}/hud/kopf", [7, 7], 1, **at("left_middle", 3, 0)))}, {"tropfen": kind(2, picture(f"{POST}/hud/tropfen", [5, 7], 1, **at("left_middle", 4, 0)))})},
        {"zahl": flat("100%cm", {"wert": {**words("held", f"('§7' + {cut(13, 17)})", 1, ["default", "default"]), **at("top_left", 0, 0.4)}})}]}
    return {"type": "panel", "visible": False, "size": ["100%", HIGH], "max_size": [WIDE, HIGH], "bindings": [read("held", some(6, 7), "#visible")], "controls": [
        {"grund": picture(f"{POST}/hud/plate", ["100%", "100%"], 1)},
        {"medaille": kind(1, {**medal(), **at("top_left", 2, 2)})},
        {"wappen": kind(2, picture(f"{POST}/hud/vampir", [MEDAL, MEDAL], 3, **at("top_left", 2, 2)))},
        {"satz": words("z", rest(HEAD), 3, ["100% - 26px", 8], **at("top_left", 23, 3.4))},
        {"fuss": {"type": "stack_panel", "orientation": "horizontal", "size": ["100% - 26px", 8], "layer": 2, **at("top_left", 22, 12), "controls": [
            {"feld": flat("fill", {"leiste": kind(1, gauge("held", "erfahrung", 8, 12, size=["100%", 6], layer=0, **at("center")))},
                          {"blut": kind(2, gauge("held", "blut", 8, 12, ("100%", "100%"), size=["100%", 7], layer=0, **at("center")))})}, {"tode": dead}]}}]}


def ready() -> dict:
    """Es ist wieder so weit: Die Fassung blitzt auf (AbilityHud in Java). Entsteht, wenn der Schatten abgelaufen ist, und verglüht von selbst."""
    move = lambda kind, start, end, seconds: {"anim_type": kind, "easing": "out_quad", "from": start, "to": end, "duration": seconds}  # noqa: E731
    return {"blitz_licht": move("alpha", 1.0, 0.0, 1.1), "blitz_ring": move("alpha", 0.9, 0.0, 0.7), "blitz_weit": move("size", [12, 12], [46, 46], 0.7), "bereit": {"type": "panel", "size": [18, 18], "controls": [
        {"licht": picture("textures/kaw/gui/szene/licht", [40, 40], 0, bilinear=True, color=[1, 0.86, 0.47], alpha="@kaw_held.blitz_licht")},
        {"ring": picture("textures/kaw/gui/szene/ring", [12, 12], 1, bilinear=True, color=[1, 0.93, 0.7], alpha="@kaw_held.blitz_ring", anims=["@kaw_held.blitz_weit"])}]}}


def right() -> dict:
    """Mana, daneben in goldener Fassung der gewählte Zauber (solange er einen Stab hält) und die Fähigkeit; was ruht, liegt im Schatten, der nach unten abläuft."""
    def framed(box: str, name: tuple, path: str, first: int, last: int) -> dict:
        parts = [
            {"rahmen": picture(f"{POST}/hud/frame", [18, 18], 0, **at("top_left", 2, 0))},
            {"bild": picture("#texture", [16, 16], 1, **at("top_left", 3, 1), bindings=[read(box, cut(*name), "#name"), own(f"('{path}/' + (#name - '.'))", "#texture")])},
            {"schatten": picture(f"{POST}/hud/schatten", [16, 16], 2, **at("top_left", 3, 1), clip_direction="down", clip_pixelperfect=False, bindings=[
                read(box, f"(.001 * {cut(first, last)})", "#clip_ratio")])}]
        if box == "magie":                                          # (beim Zauber wäre das nach jedem Wurf)
            # („none“: Es blitzt nur, wenn sie bereit WIRD, während er hinsieht – nicht jedes Mal, wenn die Anzeige wiederkommt)
            parts.append({"blitz": {"type": "collection_panel", "size": [18, 18], "layer": 3, **at("top_left", 2, 0), "property_bag": {"#collection_length": 0}, "factory": {
                "name": "kaw_kunst_bereit", "control_name": "kaw_held.bereit"}, "bindings": [read(box, f"(999 < {cut(first, last)})", "#da"), {**own("(1 * #da)", "#collection_length"), "binding_condition": "none"}]}})
        return {"type": "panel", "size": [20, 18], "controls": parts}
    spells = "textures/kaw/gui/magic"
    spell = framed("zauber", (7, 18), spells, 3, 7)
    return {"type": "panel", "visible": False, "size": ["100%", HIGH], "max_size": [WIDE, HIGH], "bindings": [read("magie", some(1, 2), "#visible")], "controls": [
        {"grund": picture(f"{POST}/hud/plate", ["100%", "100%"], 1)},
        {"zeile": {"type": "stack_panel", "orientation": "horizontal", "size": ["100% - 5px", 18], "layer": 2, **at("top_left", 3, 2), "controls": [
            {"feld": {"type": "panel", "size": ["fill", 18], "controls": [
                {"satz": words("magie", cut(28, 56), 1, ["100% - 2px", 8], **at("top_left", 1, 1.4))}, {"leiste": gauge("magie", "mana", 3, 7, size=["100% - 1px", 6], layer=0, **at("top_left", 0, 11))}]}},
            {"zauber": {**spell, "visible": False, "bindings": [read("zauber", some(1, 2), "#visible")]}},
            {"kunst": framed("magie", (12, 28), f"{POST}/ability", 8, 12)}]}}]}


def mount(low: float, high: float, **place) -> dict:
    """Das Leben eines großen Reittiers in einer Zeile – das Spiel malte bei einem Drachen ein Dutzend Reihen Herzen. Unter Wasser steht dort die Luft: eine Etage höher."""
    line = lambda y: {"type": "panel", "visible": False, "size": [100, 10], "layer": 2, **place, "offset": [place["offset"][0], y], "bindings": [  # noqa: E731
        read("ritt", some(1, 2) if y == low else some(2, 3), "#visible")], "controls": [
        {"zahl": words("ritt", f"('§r' + {cut(9, 13)})", 1, [18, 8], text_alignment="right", **at("left_middle"))},
        {"herz": picture(f"{POST}/hud/ritt", [9, 9], 1, **at("left_middle", 19, 0))},
        {"leiste": gauge("ritt", "ritt", 4, 8, size=[71, 6], layer=0, **at("right_middle"))}]}
    return {"type": "panel", "size": ["100%", "100%"], "controls": [{"tief": line(low)}, {"hoch": line(high)}]}


def lines() -> dict:
    """Zwei Zeilen anderer Themen über der Schnellleiste (Zauberstab, Turnier, Überfall): die dritte Etage."""
    return label("hudT", scale=0.75, layer=2, size=[320, "default"])


def layouts() -> dict:
    half = lambda name, side, wide, y: {"type": "panel", "size": [wide, HIGH], **at(f"bottom_{side}", 0, y), "controls": [  # noqa: E731
        {f"{name}@kaw_held.{name}": {"anchor_from": f"{'right' if side == 'left' else 'left'}_middle", "anchor_to": f"{'right' if side == 'left' else 'left'}_middle"}}]}
    seen = lambda name: [{"binding_name": name, "binding_name_override": "#visible", "binding_type": "global"}]  # noqa: E731
    stack = lambda rows, **place: {"type": "stack_panel", "orientation": "vertical", "size": [108, "100%c"], **place, "controls": rows}  # noqa: E731
    down, screen = [row(*r) for r in ROWS], {"type": "panel", "size": ["100%", "100%"]}
    # Tasten und Gamepad: neben der Schnellleiste, die Reihen an ihrem gewohnten Platz darüber (die Zahl links davon)
    keys = {**screen, "bindings": seen("#hud_visible_centered"), "controls": [
        {"links": half("held", "left", "50% - 95px", -1.5)}, {"rechts": half("magie", "right", "50% - 95px", -1.5)},
        {"reihen": stack(down, anchor_from="bottom_middle", anchor_to="bottom_left", offset=[-118, -31])},
        {"ritt": mount(-41, -51, anchor_from="bottom_middle", anchor_to="bottom_right", offset=[91, 0])},
        {"zeilen@kaw_held.zeilen": at("bottom_middle", 0, -77)}, {"wirkungen@kaw_held.wirkungen": at("top_right", -3, 3)}]}
    # Tippen in der Mitte: Neben der breiteren Schnellleiste ist kein Platz, die Tafeln stehen über den Reihen – unseren oder denen des Spiels
    touch = {**screen, "bindings": seen("#hud_visible_centered_touch"), "controls": [
        {"links": half("held", "left", "50% - 1px", -62)}, {"rechts": half("magie", "right", "50% - 1px", -62)},
        {"reihen": stack(down, anchor_from="bottom_middle", anchor_to="bottom_left", offset=[-128, -31])},
        {"ritt": mount(-41, -51, anchor_from="bottom_middle", anchor_to="bottom_right", offset=[101, 0])},
        {"zeilen@kaw_held.zeilen": at("bottom_middle", 0, -101)}, {"wirkungen@kaw_held.wirkungen": at("top_right", -3, 3)}]}
    # Handy: Reihen oben links, wo auch das Spiel seine Herzen zeigt (rechts steht dort das Reittier: die Wirkungen darunter)
    phone = {**screen, "bindings": seen("#hud_visible_not_centered"), "controls": [
        {"links": half("held", "left", "50% - 1px", -34)}, {"rechts": half("magie", "right", "50% - 1px", -34)},
        {"reihen": stack([row(*r) for r in reversed(ROWS)], **at("top_left", 2, 2))}, {"ritt": mount(12, 22, **at("top_right", -2, 0))},
        {"zeilen@kaw_held.zeilen": at("bottom_middle", 0, -77)}, {"wirkungen@kaw_held.wirkungen": at("top_right", -3, 34)}]}
    return {"tastatur": keys, "tippen": touch, "handy": phone}


def run(ctx) -> None:
    def save(name: str, image: Image.Image) -> None:
        file = ctx.rp / POST / f"hud/{name}.png"
        ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        image.save(file)

    save("medaille", ring())
    bat = Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/vampire/emblem.png")).convert("RGBA")
    shield = ring()
    shield.alpha_composite(bat.resize((bat.width * 3 // 2, bat.height * 3 // 2), Image.NEAREST), (MEDAL - bat.width * 3 // 4, MEDAL + 1 - bat.height * 3 // 4))
    save("vampir", shield)
    save("tropfen", drops(1, (222, 34, 46), (255, 150, 150)))
    save("blut_rahmen", drops(20, (58, 26, 34), (84, 44, 54)))
    save("blut_fuellung", drops(20, (222, 34, 46), (255, 150, 150)))
    save("tausend", digit(THOUSAND))
    for size, shapes in (("gross", BIG), ("mittel", MIDDLE)):
        for name, rows in shapes.items():
            save(f"{size}{name}", digit(rows.split()))
    ctx.write("rp", "ui/kaw_held.json", {"namespace": "kaw_held", "held": left(), "magie": right(), "zeilen": lines(), "wirkungen": signs(), **ready(), **layouts()})
