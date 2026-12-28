"""Die Anzeigen des Helden, an denselben Stellen wie in Java: baut rp/ui/kaw_held.json und die Bilder dazu. Was darin steht, schickt scripts/hero/hud.js (der Vampir:
events/vampire/hud.js, der Zauber: magic/staff.js) als Teil der einen Zustandsnachricht (scripts/core/screen.js, Bausteine und Rechenregeln in anzeigen.py):

    oben links              Abzeichen, Stufe, Erfahrung, „+40“ (HeroHud) – drei Sekunden lang, sobald etwas dazukommt, dann verblasst es. Beim Vampir (VampireHud) immer:
                            zwanzig Tropfen, Tag oder Nacht, was das Blut gerade bringt, der Blutpfad
    neben der Schnellleiste links die Fähigkeit (AbilityHud), rechts der gewählte Zauber (SpellHud), jeweils in goldener Fassung; was ruht, liegt im Schatten
    über dem Hunger         das Mana (ManaHud), der Teil, den der Zauber kostet, leuchtet; reicht es nicht, glüht die Leiste rot
    über der Schnellleiste  Herzen, goldene Herzen und Rüstung in Schichten (HeroHearts, HeroArmor), wenn es sonst zu viele Reihen wären

    kaw:held    l2070 a1 x0654 t0700     Stufe (wie viele Ziffern, dann drei; 4 heißt tausend) · was oben links steht (0 nichts, 1 der Held, 3 er verblasst, 5 der Vampir,
                7 der Held dauerhaft; je eins mehr: anderthalbmal so groß) · was der Leiste fehlt (Tausendstel) · was ihr vor dem letzten Gewinn fehlte
    kaw:neu     n1 0 2 0 1               der wievielte Gewinn (1 und 2 im Wechsel; beim Vampir 1: ein Tropfen flackert) · ein Ziel ist nah · Tag, Nacht, zeitlos · er steht in
                der Sonne · Fledermaus
    kaw:blut    b 03 10 02 10            leere Tropfen der oberen und unteren Reihe – ohne und mit dem Tropfen, der als Nächster verfliegt (er flackert)
    kaw:leben   r1 a b 0350 §d23½        Reihe zu sehen? · volle Schicht darunter · ihre Farbe · was ihr fehlt · die Zahl – ebenso kaw:gold und kaw:panzer
    kaw:weh     w1 0350                  der wievielte Treffer (1 und 2 im Wechsel) · was der Reihe davor fehlte: Das verlorene Leben leuchtet nach
    kaw:magie   a1 x0383 s0400 whirlwind....... m1 c0500 e1 n0037 r012 h1     Fähigkeit zu sehen? · was dem Mana fehlt · was dem Schatten fehlt · Fähigkeit (16) · Mana zu
                sehen? · was ihm nach dem Zauber fehlte · reicht es? · die Zahl · Sekunden, die die Fähigkeit noch ruht · Reihen über der Erfahrung (Hunger, Luft, Reittier)
    kaw:zauber  z1 s0400 fire....... 3   Zauber des Stabs: zu sehen? · was dem Schatten fehlt · sein Bild · seine Stufe
    kaw:ritt    m10 x0340 n0240          großes Reittier: zu sehen (10: über dem Hunger, 01: über der Luft)? · was ihm fehlt · Lebenspunkte
    kaw:wirk    w200000000000010         oben rechts unsere eigenen Wirkungen (wirkzeichen.py)
    kaw:satz    die übersetzten Zeilen oben links, eine je Zeile (HERO, VAMPIRE)

KEIN BILDWECHSEL IM SPIEL. Ein Bild, das die PS5 noch nicht geladen hat, fehlt 183 ms lang ganz (Film vom 24.12., Bild für Bild) – früher gab es je Punktzahl ein
eigenes, und die Herzen blitzten bei jedem Treffer. Jetzt sind es rund hundert kleine Bilder; was sich ändert, wird abgeschnitten, eingeblendet oder steht als Schrift da.
Geladen werden sie alle beim Aufbau (`stock` in anzeigen.py).

OBEN LINKS steht in Bedrock der Chat. Die Anzeige hängt darum an seinem unteren Rand (`chat_panel` in hud_screen.held.part.json): Ohne Nachrichten steht sie ganz oben wie in
Java, sonst gleich darunter – so liegt nie Schrift auf Schrift, und der Chat springt nicht bei jedem Sieg. Am Handy rückt das Spiel ihn unter die Herzen, und sie mit ihm.

Die Herzen des Spiels treten nur ab, solange in dieser Nachricht wirklich Herzen stehen (hud_screen.held.part.json).

ETAGEN über der Schnellleiste (Punkte über dem unteren Rand), damit nie etwas aufeinander liegt: bis 31 Schnellleiste und Erfahrung, 31–61 die Reihen (Herzen,
goldene, Rüstung; rechts Hunger, Luft, Reittier, Mana), 63–75 der Name des Gegenstands (nur seine erste Zeile), 77–94 zwei Zeilen anderer Themen (`hud_line`), ab 96
aufwärts der Text der Aktionsleiste (Erzähler, Meldungen).

DER NAME DES GEGENSTANDS steht zwei Sekunden (hud_screen.held.part.json, `kaw_name_da`). Das Spiel ließe ihn 0,04 Sekunden je Zeichen stehen und zählt dabei die ganze
Beschreibung mit: fünfzehn Sekunden beim Speer des Schöpfers. Solange er stand, kostete er – im Film vom 24.12., dreimal verglichen bei gleicher Waffe im selben Kampf –
sechs bis zwölf Millisekunden je Bild (tools/film_takt.py). Mit leerer Hand kostete derselbe Text nichts: Teuer ist wohl, dass das Spiel die Beschreibung des Gehaltenen
für die Bindung in jedem Bild neu zusammensetzt. Darum fragt der Name nur noch einmal (`once`). Bliebe er auf einem Gerät damit leer, stünde er wenigstens ein Drittel einer
Sekunde lang da: So lange liegt der gewöhnlich gebundene darüber (`kaw_kurz`)."""
from PIL import Image, ImageDraw

from .common import MOD
from .anzeigen import HEAD, at, awake, cut, filled, label, own, picture, read, rest, some
from .wirkzeichen import signs

POST = "textures/kaw/gui/hero"
HUD, LIGHT = f"{POST}/hud", "textures/kaw/gui/szene"
#: Vergrößerungen der Anzeige oben links: Name -> (Faktor, ihre Nummer im Feld kaw:held kommt dazu)
SIZES = {"klein": (1, 0), "gross": (1.5, 1)}
#: Was oben links stehen kann -> seine Nummer in der kleinen Fassung
HERE = {"held": 1, "geht": 3, "vampir": 5, "immer": 7}
#: Die Zeilen in „kaw:satz“
HERO = ("stufe", "punkte", "plus", "rest", "ziel")
VAMPIRE = ("titel", "zeit", "bringt", "verfliegt", "vier", "fuenf")
#: Farben aus HeroGui und VampireHud
GOLD, MUTED, PLUS = [0.95, 0.757, 0.306], [0.79, 0.75, 0.64], [1, 0.906, 0.627]
#: So groß steht das Abzeichen da (Punkte bei einfacher Größe); die Ziffern sind doppelt so fein gemalt
BADGE = 20
#: Ziffern des Abzeichens: große für ein und zwei Stellen, mittlere für drei, schmale für vier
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


# ------------------------------------------------------------------------------------------------------------ Bilder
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


def line_of(image: Image.Image, count: int, step: int) -> Image.Image:
    """So oft nebeneinander, alle `step` Bildpunkte eins: Wie viele davon zu sehen sind, schneidet der Bildschirm ab."""
    out = Image.new("RGBA", (count * step, image.height))
    for i in range(count):
        out.alpha_composite(image, (i * step, 0))
    return out


def toned(image: Image.Image, color, strength: float) -> Image.Image:
    """Dasselbe Bild, zu einer Farbe hin verschoben (seine Deckkraft bleibt)."""
    veil = Image.new("RGBA", image.size, (*color, 255))
    out = Image.blend(image, veil, strength)
    out.putalpha(image.getchannel("A"))
    return out


def shadow_disc(side=24) -> Image.Image:
    """Der Schatten über dem, was ruht: so rund wie die Fassung."""
    image, fine = Image.new("L", (side * 4, side * 4)), side * 4
    ImageDraw.Draw(image).ellipse((0, 0, fine - 1, fine - 1), 255)
    mask = image.resize((side, side), Image.LANCZOS).point(lambda a: round(a * 0.62))
    out = Image.new("RGBA", (side, side), (8, 6, 14, 255))
    out.putalpha(mask)
    return out


def pictures(ctx) -> dict:
    """Name -> Bild, alles nach textures/kaw/gui/hero/hud."""
    of = lambda name: Image.open(ctx.source(f"assets/{MOD}/textures/gui/{name}.png")).convert("RGBA")  # noqa: E731
    sprite = lambda name: of(f"sprites/{name}")  # noqa: E731
    parts, fill = of("spell_wheel/parts"), sprite("mana/bar_fill").crop((12, 0, 80, 9))
    ember = Image.new("RGBA", fill.size)
    ember.paste((255, 50, 70, 255), (0, 2, 68, 7))
    out = {"abzeichen": sprite("hero/badge/knight"), "medaille": sprite("hero/badge/knight"), "dunkel": sprite("hero/shade"), "schloss": sprite("hero/tree/lock"), "tausend": digit(THOUSAND), "blank": Image.new("RGBA", (1, 1), (255, 252, 230, 255)),
           "fassung": parts.crop((0, 72, 28, 100)), "fassung_licht": parts.crop((80, 0, 132, 52)), "fassung_schatten": shadow_disc(),
           "mana_leiste": sprite("mana/bar_background"), "mana_voll": fill, "mana_hell": toned(fill, (220, 245, 255), 0.45), "mana_rot": ember,
           "tropfen_voll": line_of(sprite("vampire/drop_full"), 10, 8), "tropfen_leer": line_of(sprite("vampire/drop_empty"), 10, 8), "fledermaus": sprite("vampire/emblem"), "sonne": sprite("vampire/sun"), "mond": sprite("vampire/moon")}
    for size, shapes in (("gross", BIG), ("mittel", MIDDLE)):
        out |= {f"{size}{name}": digit(rows.split()) for name, rows in shapes.items()}
    return out


# ------------------------------------------------------------------------------------------------------------ Bausteine
def spot(z: float, x: float, y: float, wide: float, high: float) -> dict:
    """Platz und Größe im Maß der Java-Anzeige, `z`-fach vergrößert."""
    return {"size": [round(wide * z, 3), round(high * z, 3)], **at("top_left", round(x * z, 3), round(y * z, 3))}


def told(names: tuple, name: str, scale: float, z: float, x: float, y: float, wide: float, side="left", color=(1, 1, 1), box="z", start=HEAD, **more) -> dict:
    """Eine Zeile aus „kaw:satz“: Das Schriftfeld trägt alle, ein Rahmen schneidet die übrigen ab (`line` in anzeigen.py)."""
    number, scale = names.index(name), scale * z
    high = 10 * scale
    return {**spot(z, x, y, wide, 0), "type": "panel", "clips_children": True, "size": [round(wide * z, 3), high], "layer": 4, "controls": [{"text": label(
        box, rest(start), scale, layer=1, size=["default", "default"], text_alignment=side, color=list(color), **at(f"top_{side}", 0, -number * high - (0.75 * scale if number else 0)))}], **more}


def where(field: str, first: int, last: int, value, test="=") -> list:
    """Bindungen: nur zu sehen, wenn dort diese Zahl steht."""
    return [read(field, cut(first, last), "#n"), own(f"(#n {test} {value})", "#visible")]


def only(control: dict, field: str, first: int, value, test="=") -> dict:
    return {**control, "visible": False, "bindings": [*control.get("bindings", []), *where(field, first, first + 1, value, test)]}


def built(control: str, field: str, first: int, value, size, condition="always", **place) -> dict:
    """Eine Fabrik: `control` entsteht, wenn dort diese Zahl steht, und seine Bewegung beginnt dann von vorn. „none“: nur in dem Augenblick, in dem sie dorthin kommt."""
    return {"type": "collection_panel", "size": size, **place, "property_bag": {"#collection_length": 0}, "factory": {"name": f"kaw_{control}_{value}", "control_name": f"kaw_held.{control}"}, "bindings": [
        read(field, cut(first, first + 1), "#n"), {**own(f"(1 * (#n = {value}))", "#collection_length"), "binding_condition": condition}]}


def strip(name: str, layer: int, field: str, first: int, last: int, unit=".001", **more) -> dict:
    """Ein Bild, von dem rechts fehlt, was die Nachricht sagt."""
    return picture(f"{HUD}/{name}", ["100%", "100%"], layer, clip_direction="left", clip_pixelperfect=False, bindings=[read(field, f"({unit} * {cut(first, last)})", "#clip_ratio")], **more)


def gauge(field: str, frame: str, first: int, last: int, inner=("100% - 2px", 4), **more) -> dict:
    """Rahmen und Füllung: Die Nachricht sagt, wie viel davon fehlt (Tausendstel)."""
    return {"type": "panel", "size": ["100% - 25px", 6], "layer": 2, **more, "controls": [
        {"rahmen": picture(f"{HUD}/{frame}_rahmen", ["100%", "100%"], 1)}, {"fuellung": {**strip(f"{frame}_fuellung", 2, field, first, last), "size": list(inner)}}]}


def moves(kind: str, start, end, seconds: float, easing="out_quad", then="") -> dict:
    return {"anim_type": kind, "easing": easing, "from": start, "to": end, "duration": seconds, **({"next": f"@kaw_held.{then}"} if then else {})}


# ------------------------------------------------------------------------------------------------------------ Oben links: der Held
def number(z: float) -> dict:
    """Die Stufe im Abzeichen – je Stellenzahl ein eigenes Feld, damit sie immer genau in der Mitte steht."""
    side, middle = BADGE * z, (10 * z, 10.9 * z)

    def field(count: int, size: str, wide: int, high: int) -> dict:
        whole, places = (count * (wide + 1) - 1) / 2, []
        for i in range(count):
            x, y = middle[0] + (i * (wide + 1) / 2 - whole / 2 - 0.5) * z, middle[1] - (high / 4 + 0.5) * z
            places.append({f"ziffer_{i}": picture("#texture", [(wide + 2) / 2 * z, (high + 2) / 2 * z], 2, **at("top_left", round(x, 3), round(y, 3)), bindings=[
                read("held", f"('{HUD}/{size}' + {cut(5 - count + i, 6 - count + i)})", "#texture")])})
        return only({"type": "panel", "size": [side, side], "controls": places}, "held", 1, count)
    wide, high = len(THOUSAND[0]), len(THOUSAND)
    thousand = {"type": "panel", "size": [side, side], "controls": [{"tausend": picture(f"{HUD}/tausend", [(wide + 2) / 2 * z, (high + 2) / 2 * z], 2, **at(
        "top_left", round(middle[0] - (wide / 4 + 0.5) * z, 3), round(middle[1] - (high / 4 + 0.5) * z, 3)))}]}
    return {"type": "panel", **spot(z, 6, 5, BADGE, BADGE), "layer": 5, "controls": [
        {"bild": picture(f"{HUD}/abzeichen", ["100%", "100%"], 1)}, {"eine": field(1, "gross", 7, 10)}, {"zwei": field(2, "gross", 7, 10)}, {"drei": field(3, "mittel", 5, 8)}, {"vier": only(thousand, "held", 1, 4)}]}


def hero(z: float, name: str) -> dict:
    """Abzeichen, Stufe und freie Punkte; darunter die Erfahrung, das eben Gewonnene und was bis zur nächsten Stufe fehlt; ist ein Ziel nah, steht es ganz unten."""
    say = lambda what, scale, x, y, wide, **more: told(HERO, what, scale, z, x, y, wide, **more)  # noqa: E731
    points = [{f"punkte_{n}": only(say("punkte", 0.75, 28 + 41 + 6 * (n - 1), 7.4, 110, color=MUTED), "held", 1, n)} for n in (1, 2, 3, 4)]      # rechts neben „Stufe 12“
    bar = {**gauge("held", "erfahrung", 8, 12, ("100% - 2px", "100% - 2px")), **spot(z, 28, 17, 88, 6), "layer": 3}
    return {"type": "panel", "size": [150 * z, 45 * z], "controls": [
        {"grund": picture(f"{HUD}/dunkel", bilinear=True, alpha=0.62, layer=1, **spot(z, -10, -3, 152, 46))},
        {"schein": picture(f"{LIGHT}/licht", bilinear=True, alpha=0.3, color=GOLD, layer=2, **spot(z, 0, -1, 32, 32))},
        {"abzeichen": number(z)}, {"stufe": say("stufe", 1, 28, 6, 90, color=GOLD)}, *points, {"erfahrung": bar},
        *[{f"neu_{turn}": built(f"neu_{name}", "neu", 1, turn, bar["size"], **{k: bar[k] for k in ("offset", "anchor_from", "anchor_to")}, layer=4)} for turn in (1, 2)],
        {"plus": say("plus", 1, 28, 24, 88, side="right", color=PLUS)}, {"rest": say("rest", 0.75, 28, 25, 60, color=MUTED)},
        {"ziel": only({"type": "panel", **spot(z, 28, 33, 122, 10), "layer": 6, "controls": [
            {"schloss": picture(f"{HUD}/schloss", layer=1, **spot(z, 0, 0, 7, 9))}, {"text": say("ziel", 0.75, 10, 1.3, 112, color=GOLD)}]}, "neu", 2, 1)}]}


def gained(z: float) -> dict:
    """Neue Erfahrung: Das Stück, das dazukam, leuchtet kurz weiß – über der vollen Leiste, unter der von vorhin."""
    inner = ["100% - 2px", "100% - 2px"]
    glow = picture(f"{LIGHT}/licht", [70 * z, 34 * z], 0, bilinear=True, color=[1, 0.82, 0.4], alpha="@kaw_held.glueht", **at("bottom_right", 14 * z, 22 * z))
    return awake({"type": "panel", "size": [88 * z, 6 * z], "controls": [
        {"schein": glow}, {"hell": {**strip("blank", 1, "held", 8, 12, alpha="@kaw_held.blitzt"), "size": inner}}, {"vorher": {**strip("erfahrung_fuellung", 2, "held", 13, 17), "size": inner}}]})


# ------------------------------------------------------------------------------------------------------------ Oben links: der Vampir
def drops(layer: int, first: int, **more) -> dict:
    """Eine Reihe von zehn vollen Tropfen, rechts abgeschnitten."""
    return strip("tropfen_voll", layer, "blut", first, first + 2, ".1", **more)


def vampire(z: float) -> dict:
    """Er steigt nicht auf, er lebt vom Blut: die Fledermaus, „VAMPIR“ mit Sonne oder Mond, zwanzig Tropfen, was sie ihm bringen, wann der nächste verfliegt, der Blutpfad."""
    say = lambda what, scale, x, y, wide, **more: told(VAMPIRE, what, scale, z, x, y, wide, **more)  # noqa: E731
    rows = [{f"reihe_{i + 1}": {"type": "panel", **spot(z, 26, 17 + 10 * i, 80, 10), "layer": 3, "controls": [
        {"leer": picture(f"{HUD}/tropfen_leer", ["100%", "100%"], 1, alpha=0.8)}, {"letzter": built(f"tropfen_{i + 1}", "neu", 1, 1, ["100%", "100%"], layer=2)}, {"voll": drops(3, 1 + 2 * i)}]}} for i in (0, 1)]
    way = lambda y: {"type": "panel", **spot(z, 26, y, 75, 0.75), "layer": 6, "controls": [  # noqa: E731
        {"grund": picture(f"{LIGHT}/weiss", ["100%", "100%"], 1, color=[0, 0, 0], alpha=0.5)}, {"stand": strip("blut_weg", 2, "held", 8, 12)}]}
    # Die Farben von VampireHud sind die Grundfarbe ihrer Zeile (Minecrafts Farbzeichen sind hier zu grell oder zu dunkel); nur was sich abhebt – die Sonne, der letzte Tropfen, freie Punkte –, färbt das Script
    tone = lambda rgb: [round(int(rgb[i:i + 2], 16) / 255, 3) for i in (0, 2, 4)]  # noqa: E731
    path, below = tone("D06070"), lambda name, y, color: say(name, 0.75, 26, y, 220, color=color)
    times = [{f"zeit_{n}": only(say("zeit", 0.75, 69 if n == 3 else 80, 7.4, 90, color=tone(rgb)), "neu", 3, n)} for n, rgb in ((1, "E8B070"), (2, "B8C4E8"), (3, "B0A8B8"))]
    words = [{"bringt": below("bringt", 38, tone("E8A0A6"))}, {"verfliegt": below("verfliegt", 46, tone("9A90A4"))}, {"stufe": only(below("vier", 54, path), "neu", 5, 0)},
             {"fliegt": only(below("vier", 54, tone("C8A2FF")), "neu", 5, 1)}, {"stufe_tiefer": only(below("fuenf", 62, path), "neu", 5, 1)}]
    return {"type": "panel", "size": [170 * z, 75 * z], "controls": [
        {"grund": picture(f"{HUD}/dunkel", bilinear=True, alpha=0.6, layer=1, **spot(z, -10, -4, 168, 74))},
        {"schein": picture(f"{LIGHT}/licht", bilinear=True, alpha=0.35, color=[0.75, 0.1, 0.17], layer=2, **spot(z, -2, -3, 32, 32))},
        {"brennt": only(picture(f"{LIGHT}/licht", bilinear=True, alpha=0.6, color=[1, 0.2, 0.12], layer=2, **spot(z, -9, -9, 46, 46)), "neu", 4, 1)},
        {"fledermaus": picture(f"{HUD}/fledermaus", layer=4, **spot(z, 6, 6, 16, 13))},
        {"titel": say("titel", 1, 26, 6, 44, color=tone("E0303E"))}, {"sonne": only(picture(f"{HUD}/sonne", layer=4, **spot(z, 68, 6, 9, 9)), "neu", 3, 1)}, {"mond": only(picture(f"{HUD}/mond", layer=4, **spot(z, 68, 6, 9, 9)), "neu", 3, 2)},
        *times, *rows, *words,
        {"pfad": only(way(62.2), "neu", 5, 0)}, {"pfad_tiefer": only(way(70.2), "neu", 5, 1)}]}


def upper() -> dict:
    """Was unter dem Chat hängt: von jeder Sorte die kleine und die große Fassung; wer nicht dran ist, nimmt keinen Platz ein."""
    parts = []
    for name in HERE:
        for size, (z, more) in SIZES.items():
            made, kind = f"{name}_{size}", HERE[name] + more
            if name == "geht":
                part = {"type": "panel", "size": [150 * z, 45 * z], "controls": [{"bau": built(f"geht_{size}", "held", 6, kind, ["100%", "100%"])}]}
                parts.append({made: only(part, "held", 6, kind)})
            else:
                parts.append({f"{made}@kaw_held.{made}": {"visible": False, "bindings": where("held", 6, 7, kind)}})
    return {"type": "stack_panel", "orientation": "vertical", "size": [300, "100%c"], "layer": 6, **at("top_left"), "controls": parts}


# ------------------------------------------------------------------------------------------------------------ Neben der Schnellleiste
def ready() -> dict:
    """Es ist wieder so weit: Die Fassung blitzt auf (AbilityHud in Java). Entsteht, wenn der Schatten abgelaufen ist, und verglüht von selbst."""
    return {"blitz_licht": moves("alpha", 1.0, 0.0, 1.1), "blitz_ring": moves("alpha", 0.9, 0.0, 0.7), "blitz_weit": moves("size", [18, 18], [64, 64], 0.7), "bereit": {"type": "panel", "size": [28, 28], "controls": [
        {"licht": picture(f"{LIGHT}/licht", [60, 60], 0, bilinear=True, color=[1, 0.86, 0.47], alpha="@kaw_held.blitz_licht")},
        {"ring": picture(f"{LIGHT}/ring", [18, 18], 1, bilinear=True, color=[1, 0.93, 0.7], alpha="@kaw_held.blitz_ring", anims=["@kaw_held.blitz_weit"])}]}}


def socket(field: str, name: tuple, path: str, first: int, last: int, extra: list) -> dict:
    """Eine goldene Fassung mit ihrem Bild; was ruht, liegt im Schatten, der nach unten abläuft. Ist es bereit, glimmt sie."""
    full = lambda layer, **more: {"size": [24, 24], "layer": layer, **at("top_left", 2, 2), **more}  # noqa: E731
    return {"type": "panel", "size": [28, 28], "layer": 2, "controls": [
        {"glimmt": picture(f"{HUD}/fassung_licht", [40, 40], 0, alpha=0.32, color=[1, 0.84, 0.5], **at("center"), visible=False, bindings=[read(field, f"(999 < {cut(first, last)})", "#visible")])},
        {"rahmen": picture(f"{HUD}/fassung", ["100%", "100%"], 1)},
        {"bild": {**picture("#texture", [24, 24], 2, bindings=[read(field, cut(*name), "#name"), own(f"('{path}/' + (#name - '.'))", "#texture")]), **full(2)}},
        {"schatten": {**picture(f"{HUD}/fassung_schatten", [24, 24], 3, clip_direction="down", clip_pixelperfect=False, bindings=[read(field, f"(.001 * {cut(first, last)})", "#clip_ratio")]), **full(3)}}, *extra]}


def ability() -> dict:
    """Die gewählte Fähigkeit; darin die Sekunden, die sie noch ruht."""
    seconds = {**label("magie", f"('§e' + {cut(43, 46)})", 1, layer=5, size=["default", "default"], **at("center", 0.5, 0.5)), "visible": False}
    seconds["bindings"] = [*seconds["bindings"], read("magie", some(43, 46), "#visible")]
    # („none“: Es blitzt nur, wenn sie bereit WIRD, während er hinsieht – nicht jedes Mal, wenn die Anzeige wiederkommt)
    flash = {"type": "collection_panel", "size": ["100%", "100%"], "layer": 6, "property_bag": {"#collection_length": 0}, "factory": {"name": "kaw_kunst_bereit", "control_name": "kaw_held.bereit"}, "bindings": [
        read("magie", f"(999 < {cut(8, 12)})", "#da"), {**own("(1 * #da)", "#collection_length"), "binding_condition": "none"}]}
    return {**socket("magie", (12, 28), f"{POST}/ability", 8, 12, [{"sekunden": seconds}, {"blitz": flash}]), "visible": False, "bindings": [read("magie", some(1, 2), "#visible")]}


def spell() -> dict:
    """Der Zauber des Stabs in seiner Hand, unten rechts seine Stufe."""
    level = label("zauber", cut(18, 19), 1, layer=5, size=["default", "default"], property_bag={"#stufe": "0", "#0": "§r", "#1": "§pI", "#2": "§pII", "#3": "§pIII", "#4": "§pIV", "#5": "§pV"}, **at("bottom_right", 0, 1))
    level["bindings"] = [read("zauber", cut(18, 19), "#stufe"), own("('#' + #stufe)", "#text")]
    return {**socket("zauber", (7, 18), "textures/kaw/gui/magic", 3, 7, [{"stufe": level}]), "visible": False, "bindings": [read("zauber", some(1, 2), "#visible")]}


def mana(downward=False) -> dict:
    """Das Mana, eine Reihe über allem, was rechts über der Erfahrung steht (wie viele das sind, sagt die Nachricht): Kristall und Füllung, davor die Zahl."""
    inner = lambda part: {**part, "size": [68, 9], **at("top_left", 12, 0)}  # noqa: E731
    cost = strip("mana_hell", 2, "magie", 3, 7)
    bar = {"type": "panel", "size": [82, 10], "layer": 2, "controls": [
        {"grund": picture(f"{HUD}/mana_leiste", [82, 9], 1, **at("top_left"))},
        {"kostet": inner({**cost, "visible": False, "bindings": [*cost["bindings"], read("magie", cut(36, 37), "#e"), own("(#e = 1)", "#visible")]})}, {"voll": inner(strip("mana_voll", 3, "magie", 31, 35))},
        {"zu_wenig": built("mana_reicht_nicht", "magie", 36, 0, [68, 9], layer=4, **at("top_left", 12, 0))},
        # (links davon enden die Herzen: Für vier Ziffern ist nur kleiner Platz)
        *[{name: {"type": "panel", "visible": False, "size": [20, 10], "layer": 5, "bindings": [read("magie", cut(38, 42), "#n"), own(f"(#n {test})", "#visible")], **at("top_left", -22, y), "controls": [
            {"zahl": label("magie", f"('§b' + {cut(38, 42)})", scale, layer=1, size=["100%", 10], text_alignment="right")}]}} for name, test, scale, y in (("menge", "< 1000", 1, 0), ("viel", "> 999", 0.75, 1))]]}
    free = [{f"reihe_{n}": {**only({"type": "panel", "size": [82, 10]}, "magie", 47, n, ">")}} for n in (0, 1, 2)]
    rows = [*free, {"mana": bar}] if downward else [{"mana": bar}, *free]
    return {"type": "stack_panel", "orientation": "vertical", "size": [82, "100%c"], "visible": False, "layer": 2, "bindings": [read("magie", some(29, 30), "#visible")], "controls": rows}


# ------------------------------------------------------------------------------------------------------------ Über der Schnellleiste
def row(box: str, picturesque: str) -> dict:
    """Eine Reihe Herzen oder Rüstung: unten die volle Schicht davor (oder leere Fassungen), darüber ihre eigene, rechts abgeschnitten, links die Zahl in ihrer Farbe. Steht in
    der Nachricht null, ist sie nicht da und nimmt auch keinen Platz ein. Ein Treffer lässt das verlorene Leben kurz nachleuchten."""
    icons = lambda layer, **more: picture("#texture", [81, 9], layer, **at("top_left", 27, 0), **more)  # noqa: E731
    name = lambda letter: read(box, f"('{HUD}/{picturesque}_' + {cut(letter, letter + 1)})", "#texture")  # noqa: E731
    lost = [{f"weh_{turn}": built("weh", "weh", 1, turn, [81, 9], "none", layer=2, **at("top_left", 27, 0))} for turn in (1, 2)] if box == "leben" else []
    return {box: {"type": "panel", "visible": False, "size": [108, 10], "layer": 2, "bindings": [read(box, some(1, 2), "#visible")], "controls": [
        {"unten": icons(1, bindings=[name(2)])}, *lost,
        {"oben": icons(4, clip_direction="left", clip_pixelperfect=False, bindings=[name(3), read(box, f"(.001 * {cut(4, 8)})", "#clip_ratio")])},
        {"zahl": {**label(box, layer=1, size=[36, 10], text_alignment="right", **at("top_left", -12, 0)), "bindings": [read(box, cut(8, 17), "#roh"), own("(#roh - '.')", "#text")]}}]}}


ROWS = (("panzer", "panzer"), ("gold", "reihe"), ("leben", "reihe"))


def mount(low: float, high: float, **place) -> dict:
    """Das Leben eines großen Reittiers in einer Zeile – das Spiel malte bei einem Drachen ein Dutzend Reihen Herzen. Unter Wasser steht dort die Luft: eine Etage höher."""
    line = lambda y: {"type": "panel", "visible": False, "size": [100, 10], "layer": 2, **place, "offset": [place["offset"][0], y], "bindings": [  # noqa: E731
        read("ritt", some(1, 2) if y == low else some(2, 3), "#visible")], "controls": [
        {"zahl": label("ritt", f"('§r' + {cut(9, 13)})", 0.75, layer=1, size=[18, 8], text_alignment="right", **at("left_middle"))},
        {"herz": picture(f"{HUD}/ritt", [9, 9], 1, **at("left_middle", 19, 0))},
        {"leiste": gauge("ritt", "ritt", 4, 8, size=[71, 6], layer=0, **at("right_middle"))}]}
    return {"type": "panel", "size": ["100%", "100%"], "controls": [{"tief": line(low)}, {"hoch": line(high)}]}


def lines() -> dict:
    """Zwei Zeilen anderer Themen über der Schnellleiste (der eben gewählte Zauber, Turnier, Überfall): die dritte Etage, auf einem dunklen Schild wie in Java."""
    return {"type": "panel", "visible": False, "size": [320, "100%c"], "layer": 2, "bindings": [filled("hudT")], "controls": [
        {"text": label("hudT", layer=2, size=["default", "default"], max_size=[320, "default"], **at("bottom_middle"), controls=[
            {"grund": picture(f"{LIGHT}/weiss", ["100% + 8px", "100% + 2px"], -1, color=[0, 0, 0], alpha=0.33)}])}]}


# ------------------------------------------------------------------------------------------------------------ Drei Anordnungen
def layouts() -> dict:
    seen = lambda name: [{"binding_name": name, "binding_name_override": "#visible", "binding_type": "global"}]  # noqa: E731
    stack = lambda rows, **place: {"type": "stack_panel", "orientation": "vertical", "size": [108, "100%c"], **place, "controls": rows}  # noqa: E731
    down, screen = [row(*r) for r in ROWS], {"type": "panel", "size": ["100%", "100%"]}
    beside = lambda half: [{"kunst@kaw_held.kunst": {"anchor_from": "bottom_middle", "anchor_to": "bottom_right", "offset": [-half - 4, -0.5]}},  # noqa: E731
                           {"zauber@kaw_held.zauber": {"anchor_from": "bottom_middle", "anchor_to": "bottom_left", "offset": [half + 4, -0.5]}}]
    above = lambda x, y: {"anchor_from": "bottom_middle", "anchor_to": "bottom_left", "offset": [x, y]}  # noqa: E731
    marks = {"marken@kaw_mitte.marken": at("bottom_middle", 0, -3)}                       # Rune und Fluch an den Fächern (mitte.py); am Handy sitzt die Schnellleiste anders
    # Tasten und Gamepad: die Reihen an ihrem gewohnten Platz über der Schnellleiste (die Zahl links davon)
    keys = {**screen, "bindings": seen("#hud_visible_centered"), "controls": [
        *beside(91), marks, {"mana@kaw_held.mana": above(9, -31)}, {"reihen": stack(down, **above(-118, -31))},
        {"ritt": mount(-41, -51, anchor_from="bottom_middle", anchor_to="bottom_right", offset=[91, 0])},
        {"zeilen@kaw_held.zeilen": at("bottom_middle", 0, -77)}, {"wirkungen@kaw_held.wirkungen": at("top_right", -3, 3)}]}
    # Tippen in der Mitte: Die Schnellleiste ist breiter
    touch = {**screen, "bindings": seen("#hud_visible_centered_touch"), "controls": [
        *beside(101), marks, {"mana@kaw_held.mana": above(19, -31)}, {"reihen": stack(down, **above(-128, -31))},
        {"ritt": mount(-41, -51, anchor_from="bottom_middle", anchor_to="bottom_right", offset=[101, 0])},
        {"zeilen@kaw_held.zeilen": at("bottom_middle", 0, -101)}, {"wirkungen@kaw_held.wirkungen": at("top_right", -3, 3)}]}
    # Handy: Reihen oben links, wo auch das Spiel seine Herzen zeigt, Hunger und Mana oben rechts (dort steht auch das Reittier: die Wirkungen darunter)
    phone = {**screen, "bindings": seen("#hud_visible_not_centered"), "controls": [
        *beside(101), {"mana_oben@kaw_held.mana_oben": at("top_right", -2, 2)}, {"reihen": stack([row(*r) for r in reversed(ROWS)], **at("top_left", 2, 2))}, {"ritt": mount(12, 22, **at("top_right", -2, 0))},
        {"zeilen@kaw_held.zeilen": at("bottom_middle", 0, -77)}, {"wirkungen@kaw_held.wirkungen": at("top_right", -3, 44)}]}
    return {"tastatur": keys, "tippen": touch, "handy": phone}


def screen() -> dict:
    ui = {"namespace": "kaw_held", "zeilen": lines(), "wirkungen": signs(), "kunst": ability(), "zauber": spell(), "mana": mana(), "mana_oben": mana(True), **ready(),
          "erscheint": moves("alpha", 0.0, 1.0, 0.18), "vergeht": moves("alpha", 1.0, 0.0, 0.65, "linear"), "blitzt": moves("alpha", 0.8, 0.0, 0.9, "linear"), "glueht": moves("alpha", 0.45, 0.0, 0.7),
          "pocht": moves("alpha", 0.2, 0.5, 0.5, "in_out_sine", "pocht_ab"), "pocht_ab": moves("alpha", 0.5, 0.2, 0.5, "in_out_sine", "pocht"),
          "flackert": moves("alpha", 1.0, 0.15, 0.3, "in_out_sine", "flackert_ab"), "flackert_ab": moves("alpha", 0.15, 1.0, 0.3, "in_out_sine", "flackert"),
          # (was sich endlos bewegt, entsteht erst, wenn es gebraucht wird: Auch Unsichtbares kostete sonst jedes Bild)
          "mana_reicht_nicht": awake(picture(f"{HUD}/mana_rot", [68, 9], 1, alpha="@kaw_held.pocht")),
          "tropfen_1": awake(drops(1, 5, alpha="@kaw_held.flackert")), "tropfen_2": awake(drops(1, 7, alpha="@kaw_held.flackert"))}
    # Das verlorene Leben blinkt dreimal und ist nach einer Sekunde vergessen (die Reihe selbst liegt darüber)
    for i in range(6):
        ui[f"weh_{i}"] = moves("alpha", 1.0 if i % 2 == 0 else 0.0, 1.0 if i % 2 == 0 else 0.0, 0.15, "linear", f"weh_{i + 1}" if i < 5 else "")
    ui["weh"] = awake({"type": "panel", "size": [81, 9], "controls": [{"vorher": strip("reihe_l", 1, "weh", 2, 6, alpha="@kaw_held.weh_0")}]})
    for name, (z, _) in SIZES.items():
        ui |= {f"held_{name}": hero(z, name), f"immer_{name}": hero(z, name), f"vampir_{name}": vampire(z), f"neu_{name}": gained(z)}
        still = hero(z, name)
        still["controls"] = [one for one in still["controls"] if not next(iter(one)).startswith("neu_")]
        ui[f"geht_{name}"] = awake({**still, "alpha": "@kaw_held.vergeht", "propagate_alpha": True})
    ui |= {"oben": upper(), **layouts()}
    return ui


def run(ctx) -> None:
    for name, image in {**pictures(ctx), "blut_weg": Image.new("RGBA", (1, 1), (176, 20, 42, 255))}.items():
        file = ctx.rp / HUD / f"{name}.png"
        ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        image.save(file)
    ctx.write("rp", "ui/kaw_held.json", screen())
