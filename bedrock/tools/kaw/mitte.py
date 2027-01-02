"""Die Freunde am linken Rand und alles, was unter dem Fadenkreuz steht – wie in Java (GroupHud, SoldierHud, ComboHud, DownedOverlay). Baut rp/ui/kaw_mitte.json; jede Anzeige hat
ihr eigenes Fach (anzeigen.py `BOXES`), und jede Nachricht sagt vorn mit einer Ziffer, ob es die große Fassung sein soll (`large` in core/screen.js):

    kaw:gruppe  g1 [ 1 1 0350 1000 c b ] × 7   groß? · je Freund: 0 keiner, 1 da, 2 am Boden, 3 fort, 4 in einer anderen Welt · Anführer? · was seinem Leben fehlt (am Boden:
                der Zeit) · was den goldenen Herzen fehlt · Pfeil (a–p im Uhrzeigersinn, x: keiner) · Gesicht; dahinter je Freund zwei Zeilen: Stufe und Name, dann wo er ist
    kaw:soldat  s1 1 0400                      groß? · der eigene? · was bis zur nächsten Stufe fehlt; dahinter drei Zeilen: Name, Stufe, Erfahrung
    kaw:kombo   k1 2 0                         groß? · der wievielte Hieb (1 und 2 im Wechsel) · entlädt sie sich? Dahinter der Text
    kaw:hilfe   h1 1 0400                      groß? · hilft er gerade? · was daran noch fehlt; dahinter der Text
    kaw:warn    w1                             groß? Dahinter der Text (die Sonne, die einen Vampir verbrennt)
    kaw:leiste  l1 [ 1 c 2 0350 ] × 2          groß? · je Leiste: da? · Farbe (TINTS) · Kerben (NOTCHES) · was ihr fehlt; dahinter je Leiste eine Zeile (hero/plain_bars.js). Schlicht wie
                                               Minecrafts eigene: Heerhaufen, Turnier, Angelwettbewerb. Sie hängen oben im Stapel der Bossleisten (bossbars.py)
    kaw:marken  m1 a00000000 100000000         ist etwas verflucht? · je Fach der Schnellleiste seine Rune (RUNES, 0: keine) · je Fach der Fluch (craft/slot_marks.js; hängt in leiste.py
                                               an der Schnellleiste). In Truhen und im Gepäck geht das nicht: Dort setzte das Spiel dafür jede Beschreibung in jedem Bild neu zusammen

Ein Gesicht kennt Bedrock von niemandem: Jeder Freund bekommt eines von acht gemalten, immer dasselbe (story/group.js)."""
from PIL import Image, ImageChops

from .anzeigen import at, awake, cut, label, own, picture, read, rest, shown, some
from .common import MOD

STEP = 72          # vor dem Vorrat (anzeigen.py), der die Bilder kennen muss
HUD, LIGHT = "textures/kaw/gui/hero/hud", "textures/kaw/gui/szene"
SIZES = {"klein": (1, 0), "gross": (1.5, 1)}
#: So viele Freunde (acht sind eine Gruppe), Stellen je Freund, Stellen vor den Zeilen
MATES, ROOM = 7, 12
GROUP = 2 + MATES * ROOM
#: Höhe einer Zeile in Java, und wo die erste beginnt
ROW = 24
LETTERS = "abcdefghijklmnop"
#: Je Gesicht: Haut, Haare, Augen, Bart oder nicht
FACES = {"a": ((224, 172, 134), (92, 58, 34), (64, 92, 150), False), "b": ((238, 192, 158), (214, 168, 78), (70, 124, 86), False), "c": ((150, 98, 66), (34, 26, 24), (58, 38, 28), True),
         "d": ((232, 182, 146), (152, 62, 36), (74, 116, 74), True), "e": ((104, 68, 48), (28, 22, 22), (52, 34, 26), False), "f": ((242, 204, 176), (58, 42, 40), (86, 74, 128), False),
         "g": ((206, 154, 116), (172, 170, 172), (88, 104, 128), True), "h": ((186, 132, 94), (60, 38, 30), (54, 90, 82), False)}
#: Schlichte Leisten: die sieben Farben von BossBarColor (rosa, blau, rot, grün, gelb, lila, weiß) und in wie viele Teile Kerben sie teilen; Stellen je Leiste
TINTS = {"a": (228, 84, 178), "b": (58, 160, 226), "c": (212, 58, 44), "d": (86, 188, 62), "e": (226, 192, 58), "f": (142, 82, 214), "g": (226, 226, 230)}
NOTCHES = {1: 6, 2: 10, 3: 12, 4: 20}
PLAIN, PLAIN_ROOM = 2, 7
#: Die Marken im Fach: je Rune ein Buchstabe, in der Reihenfolge von rune/Rune.java (so liegen sie auch im Bild der Runenschmiede); so viele Fächer
RUNES, CELLS = "abcdefgh", 9


# ------------------------------------------------------------------------------------------------------------ Bilder
def face(skin, hair, eyes, beard) -> Image.Image:
    """Ein Gesicht von vorn, acht mal acht Bildpunkte: Haare, Stirn, Augen, Mund – jedes ein wenig anders gescheitelt."""
    tone = lambda color, f: tuple(max(0, min(255, round(c * f))) for c in color)  # noqa: E731
    image = Image.new("RGBA", (8, 8), (*skin, 255))
    for x in range(8):
        for y in range(2):
            image.putpixel((x, y), (*tone(hair, 1.12 if (x + 2 * y) % 3 == 0 else 1.0 if y == 0 else 0.9), 255))
    parting = sum(hair) % 3
    for x in ((0, 7) if parting == 0 else (0, 1, 7) if parting == 1 else (0, 6, 7)):
        image.putpixel((x, 2), (*tone(hair, 0.86), 255))
    if not beard and parting:                                         # längeres Haar an den Schläfen
        for y in (3, 4, 5):
            for x in (0, 7):
                image.putpixel((x, y), (*tone(hair, 0.8), 255))
    for x, white in ((1, True), (2, False), (5, False), (6, True)):
        image.putpixel((x, 4), (244, 244, 246, 255) if white else (*eyes, 255))
    for x in (3, 4):
        image.putpixel((x, 5), (*tone(skin, 0.86), 255))
    for x in range(8):
        image.putpixel((x, 7), (*tone(skin, 0.9), 255))
    if beard:
        for x in range(1, 7):
            image.putpixel((x, 6), (*tone(hair, 0.95), 255))
            image.putpixel((x, 7), (*tone(hair, 0.82), 255))
        for x in (0, 7):
            image.putpixel((x, 6), (*tone(hair, 0.82), 255))
    for x in (3, 4):
        image.putpixel((x, 6), (*tone(skin, 0.62), 255))
    return image


def plain_pictures() -> dict:
    """Je Farbe die volle und die leere Leiste, 182 mal 5 Bildpunkte, dazu die Kerben."""
    out = {}
    for letter, color in TINTS.items():
        for name, much, clear in (("voll", 1.0, 255), ("leer", 0.3, 225)):
            image = Image.new("RGBA", (182, 5))
            for y, light in enumerate((1.12, 1.24, 1.0, 0.84, 0.62)):
                for x in range(182):
                    k = light * much * (0.7 if x in (0, 181) else 1.0)
                    image.putpixel((x, y), (*(min(255, round(c * k)) for c in color), clear))
            out[f"schlicht_{name}_{letter}"] = image
    for digit_, parts in NOTCHES.items():
        image = Image.new("RGBA", (182, 5))
        for i in range(1, parts):
            for y in range(5):
                image.putpixel((round(182 * i / parts), y), (12, 10, 14, 190))
        out[f"kerben_{digit_}"] = image
    return out


def pictures(ctx) -> dict:
    sprite =lambda name: Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/group/{name}.png")).convert("RGBA")  # noqa: E731
    out = {f"gesicht_{letter}": face(*look) for letter, look in FACES.items()}
    out |= {"freund": sprite("frame"), "anfuehrer": sprite("frame_leader"), "freund_leiste": sprite("bar"), "freund_leben": sprite("bar_health"), "freund_gold": sprite("bar_gold").crop((0, 0, 64, 2)),
            "freund_zeit": sprite("bar_down"), "herz_bricht": sprite("broken_heart"), "helfer_leiste": sprite("help_bar"), "helfer_voll": sprite("help_fill")}
    out |= plain_pictures()
    fine, out["pfeil_x"] = sprite("arrow").resize((88, 88), Image.NEAREST), Image.new("RGBA", (22, 22))
    for i, letter in enumerate(LETTERS):
        out[f"pfeil_{letter}"] = fine.rotate(-22.5 * i, Image.BICUBIC).resize((22, 22), Image.LANCZOS)
    # die Strahlen des Kombo-Schlags: Java rechnet sie als Licht dazu, hier wird ihre Helligkeit zur Deckkraft
    rays = Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/hero/rays.png")).convert("RGBA")
    out["strahlen"] = Image.new("RGBA", rays.size, (255, 255, 255, 0))
    out["strahlen"].putalpha(ImageChops.multiply(rays.convert("L"), rays.getchannel("A")))
    # die Marken im Fach (RuneClient, CurseClient)
    signs = Image.open(ctx.source(f"assets/{MOD}/textures/gui/rune_forge.png")).convert("RGBA")
    out |= {"marke_0": Image.new("RGBA", (7, 9)), "marke_fluch": Image.open(ctx.source(f"assets/{MOD}/textures/gui/sprites/curse/mark.png")).convert("RGBA")}
    out |= {f"marke_{letter}": signs.crop((128 + 8 * i, 166, 135 + 8 * i, 175)) for i, letter in enumerate(RUNES)}
    return out


# ------------------------------------------------------------------------------------------------------------ Bausteine
def spot(z: float, x: float, y: float, wide: float, high: float) -> dict:
    return {"size": [round(wide * z, 3), round(high * z, 3)], **at("top_left", round(x * z, 3), round(y * z, 3))}


def told(box: str, start: int, number: int, scale: float, wide, side="left", color=(1, 1, 1), **more) -> dict:
    """Die Zeile `number` aus dem Text hinter den festen Stellen; `wide` in Punkten. `more`: wo ihr Feld hängt."""
    high = 10 * scale
    return {"type": "panel", "clips_children": True, "size": [wide, high], "layer": 4, "controls": [{"text": label(box, rest(start), scale, layer=1, size=["default", "default"],
            text_alignment="center" if side == "middle" else side, color=list(color), **at(f"top_{side}", 0, -number * high - (0.75 * scale if number else 0)))}], **more}


def digit(box: str, place: int, value: int, control: dict, test="=") -> dict:
    """Nur zu sehen, wenn an dieser Stelle diese Zahl steht."""
    return {**control, "visible": False, "bindings": [*control.get("bindings", []), read(box, cut(place, place + 1), "#n"), own(f"(#n {test} {value})", "#visible")]}


def strip(name: str, layer: int, box: str, first: int, size=("100%", "100%"), **more) -> dict:
    return picture(f"{HUD}/{name}", list(size), layer, clip_direction="left", clip_pixelperfect=False, bindings=[read(box, f"(.001 * {cut(first, first + 4)})", "#clip_ratio")], **more)


def moves(kind: str, start, end, seconds: float, easing="out_quad") -> dict:
    return {"anim_type": kind, "easing": easing, "from": start, "to": end, "duration": seconds}


def built(control: str, box: str, place: int, value: int, size, **place_at) -> dict:
    """Eine Fabrik: Steht dort diese Zahl, entsteht `control`, und seine Bewegung beginnt von vorn."""
    return {"type": "collection_panel", "size": size, **place_at, "property_bag": {"#collection_length": 0}, "factory": {"name": f"kaw_{control}_{value}", "control_name": f"kaw_mitte.{control}"}, "bindings": [
        read(box, cut(place, place + 1), "#n"), {**own(f"(1 * (#n = {value}))", "#collection_length"), "binding_condition": "always"}]}


# ------------------------------------------------------------------------------------------------------------ Die Freunde
def mate(i: int, z: float) -> dict:
    """Ein Freund: sein Gesicht im goldenen Rahmen, Stufe und Name, seine Lebensleiste, daneben Richtung und Entfernung – oder wo er sonst ist."""
    first, box = 2 + i * ROOM, "gruppe"
    text = lambda number, x, y, wide, **more: told(box, GROUP, 2 * i + number, 0.75 * z, wide * z, **at("top_left", x * z, y * z), **more)  # noqa: E731
    when = lambda value, control, test="=": digit(box, first, value, control, test)  # noqa: E731
    look = picture("#texture", layer=3, bindings=[read(box, f"('{HUD}/gesicht_' + {cut(first + 11, first + 12)})", "#texture")], **spot(z, 7, 2, 16, 16))
    way = lambda x: picture("#texture", layer=4, bindings=[read(box, f"('{HUD}/pfeil_' + {cut(first + 10, first + 11)})", "#texture")], **spot(z, x, 8, 9, 9))  # noqa: E731
    bar = {"type": "panel", **spot(z, 28, 9, 66, 7), "layer": 3, "controls": [
        {"leer": picture(f"{HUD}/freund_leiste", ["100%", "100%"], 1)}, {"fuellung": {"type": "panel", "size": [64 * z, 5 * z], "layer": 2, "controls": [
            {"leben": when(1, strip("freund_leben", 1, box, first + 2))}, {"woanders": when(4, strip("freund_leben", 1, box, first + 2, alpha=0.75))}, {"zeit": when(2, strip("freund_zeit", 1, box, first + 2))},
            {"gold": strip("freund_gold", 2, box, first + 6, ("100%", "40%"), **at("top_left"))}]}}]}
    return digit(box, first, 0, {"type": "panel", "size": [190 * z, ROW * z], "controls": [
        {"grund": picture(f"{HUD}/dunkel", bilinear=True, alpha=0.5, layer=1, **spot(z, -9, -7, 132, 34))},
        {"gefallen": when(2, picture(f"{LIGHT}/licht", bilinear=True, alpha=0.6, color=[1, 0.16, 0.12], layer=2, **spot(z, -8, -13, 46, 46)))},
        {"gesicht": look}, {"fort": when(3, picture(f"{LIGHT}/weiss", layer=4, color=[0, 0, 0], alpha=0.55, **spot(z, 7, 2, 16, 16)))},
        {"rahmen": digit(box, first + 1, 0, picture(f"{HUD}/freund", layer=5, **spot(z, 5, 0, 20, 20)))}, {"krone": digit(box, first + 1, 1, picture(f"{HUD}/anfuehrer", layer=5, **spot(z, 5, 0, 20, 20)))},
        {"name": text(0, 29, 1, 160)}, {"leiste": bar},
        {"da": when(1, {"type": "panel", "size": ["100%", "100%"], "controls": [{"pfeil": way(98)}, {"weit": text(1, 110, 9, 78)}]})},
        {"am_boden": when(2, {"type": "panel", "size": ["100%", "100%"], "controls": [{"herz": picture(f"{HUD}/herz_bricht", layer=4, **spot(z, 98, 8, 9, 9))}, {"zeit": text(1, 110, 9, 78)}, {"pfeil": way(162)}]})},
        {"anderswo": when(2, {"type": "panel", "size": ["100%", "100%"], "controls": [{"ort": text(1, 98, 9, 92)}]}, ">")}]}, ">")


def friends(z: float) -> dict:
    """Unter dem Chat und dem Platz der Heldenanzeige (leiste.py `upper`): Die eines Vampirs steht immer da und ist höher, da rücken sie tiefer (in Java liegen sie dann übereinander)."""
    vampire = {"type": "panel", "visible": False, "size": [1, 30 * z], "bindings": [read("held", cut(6, 7), "#k"), own(f"(#k = {6 if z > 1 else 5})", "#visible")]}
    return {"type": "stack_panel", "orientation": "vertical", "size": [190 * z, "100%c"], "layer": 12, "controls": [{"platz": vampire}, *[{f"freund_{i + 1}": mate(i, z)} for i in range(MATES)]]}


# ------------------------------------------------------------------------------------------------------------ Unter dem Fadenkreuz
def soldier(z: float) -> dict:
    """Wer ist das? Name mit Rangsternen, Stufe und der Weg zur nächsten; die eigenen unter einer goldenen Kante."""
    box, start = "soldat", 7
    edge = lambda color, alpha: picture(f"{LIGHT}/weiss", ["100%", z], 2, color=color, alpha=alpha, **at("top_left"))  # noqa: E731
    way = {"type": "panel", "size": [66 * z, 5 * z], "layer": 3, **at("top_left", 66 * z, 17 * z), "controls": [
        {"rahmen": picture(f"{LIGHT}/weiss", ["100%", "100%"], 1, color=[0.12, 0.1, 0.08])}, {"leer": picture(f"{LIGHT}/weiss", [64 * z, 3 * z], 2, color=[0.23, 0.19, 0.13])},
        {"stand": {**strip("soldat_weg", 3, box, 3), "size": [64 * z, 3 * z]}}]}
    return {"type": "panel", "size": [140 * z, 36 * z], "layer": 12, "controls": [
        {"grund": picture(f"{LIGHT}/weiss", ["100%", 26 * z], 1, color=[0, 0, 0], alpha=0.59, **at("top_left"))}, {"eigener": digit(box, 2, 1, edge([0.95, 0.76, 0.31], 0.8))}, {"fremder": digit(box, 2, 0, edge([1, 1, 1], 0.5))},
        {"name": told(box, start, 0, z, 136 * z, "middle", **at("top_middle", 0, 3.5 * z))}, {"stufe": told(box, start, 1, z, 60 * z, "right", (0.91, 0.88, 0.82), **at("top_left", 0, 14 * z))}, {"weg": way},
        {"stand": told(box, start, 2, z, 90 * z, "middle", (0.72, 0.68, 0.6), **at("top_left", 54 * z, 26.5 * z))}]}


def combo(z: float) -> dict:
    """Die Kombo: Mit jedem Wechsel springt sie hervor, darunter läuft die Zeit ab, in der der andere zuschlagen muss; beim achten Hieb entlädt sie sich mit Strahlen."""
    name = next(size for size, (one, _) in SIZES.items() if one == z)
    text = {**label("kombo", rest(4), 1.25 * z, layer=4, size=["default", "default"], color=[1, 0.88, 0.56], **at("top_middle"))}          # (Gold ist die Grundfarbe; Orange und Rot sagt das Script)
    return {"type": "panel", "size": [200 * z, 14 * z], "layer": 13, "controls": [{"text": text}, *[{f"hieb_{turn}": built(f"hieb_{name}", "kombo", 2, turn, ["100%", "100%"])} for turn in (1, 2)]]}


def blow(z: float) -> dict:
    """Ein Hieb der Kombo, von Anfang an bewegt."""
    middle = at("top_middle", 0, 0)
    part = lambda texture, size, layer, y, **more: picture(f"{LIGHT}/{texture}", size, layer, bilinear=True, **{**middle, "offset": [0, y * z]}, **more)  # noqa: E731
    normal = {"type": "panel", "size": ["100%", "100%"], "controls": [
        {"schein": part("licht", [62 * z, 62 * z], 0, -25, color=[1, 0.6, 0.2], alpha="@kaw_mitte.verglueht")},
        {"zeit": part("weiss", [44 * z, z], 3, 14, color=[1, 0.72, 0.3], alpha=0.85, anims=[f"@kaw_mitte.laeuft_ab_{'gross' if z > 1 else 'klein'}"])}]}
    size = "gross" if z > 1 else "klein"                                  # Strahlen und Ring wachsen um die Mitte der Schrift
    burst = {"type": "panel", "size": [0, 0], **at("top_middle", 0, 5 * z), "controls": [
        {"strahlen": picture(f"{HUD}/strahlen", [60 * z, 60 * z], 0, bilinear=True, color=[1, 0.69, 0.25], alpha="@kaw_mitte.vergeht", anims=[f"@kaw_mitte.strahlt_{size}"])},
        {"ring": picture(f"{LIGHT}/ring", [20 * z, 20 * z], 1, bilinear=True, color=[1, 0.82, 0.44], alpha="@kaw_mitte.verglueht", anims=[f"@kaw_mitte.weitet_{size}"])}]}
    return awake({"type": "panel", "size": ["100%", "100%"], "controls": [{"hieb": digit("kombo", 3, 0, normal)}, {"schlag": digit("kombo", 3, 1, burst)}]})


def helping(z: float) -> dict:
    """Neben einem Gefallenen: was zu tun ist – und wie weit es schon ist."""
    bar = {"type": "panel", "size": [104 * z, 11 * z], "layer": 3, **at("top_middle", 0, 12 * z), "controls": [
        {"rahmen": picture(f"{HUD}/helfer_leiste", ["100%", "100%"], 1)}, {"voll": {**strip("helfer_voll", 2, "hilfe", 3), "size": [100 * z, 7 * z]}}]}
    return {"type": "panel", "size": [320 * z, 26 * z], "layer": 13, "controls": [
        {"text": label("hilfe", rest(7), z, layer=2, size=["default", "default"], **at("top_middle"), controls=[{"grund": picture(f"{LIGHT}/weiss", ["100% + 10px", "100% + 4px"], -1, color=[0, 0, 0], alpha=0.45)}])}, {"leiste": digit("hilfe", 2, 1, bar)}]}


def warning(z: float) -> dict:
    return {"type": "panel", "size": [320 * z, 12 * z], "layer": 13, "controls": [
        {"text": label("warn", rest(2), z, layer=2, size=["default", "default"], **at("top_middle"), controls=[{"grund": picture(f"{LIGHT}/weiss", ["100% + 10px", "100% + 4px"], -1, color=[0, 0, 0], alpha=0.4)}])}]}


# ------------------------------------------------------------------------------------------------------------ Schlichte Leisten
def bars() -> dict:
    """Bis zu zwei Leisten übereinander, jede mit ihrem Text darüber."""
    box, parts = "leiste", []
    for size, (z, n) in SIZES.items():
        for i in range(PLAIN):
            first = 2 + PLAIN_ROOM * i
            way = {"type": "panel", "size": [182 * z, 5 * z], "layer": 2, **at("top_middle", 0, 10 * z), "controls": [
                {"leer": picture("#texture", ["100%", "100%"], 1, bindings=[read(box, f"('{HUD}/schlicht_leer_' + {cut(first + 1, first + 2)})", "#texture")])},
                {"voll": picture("#texture", ["100%", "100%"], 2, clip_direction="left", clip_pixelperfect=False, bindings=[
                    read(box, f"('{HUD}/schlicht_voll_' + {cut(first + 1, first + 2)})", "#texture"), read(box, f"(.001 * {cut(first + 3, first + 7)})", "#clip_ratio")])},
                *[{f"kerben_{key}": digit(box, first + 2, key, picture(f"{HUD}/kerben_{key}", ["100%", "100%"], 3))} for key in NOTCHES]]}
            parts.append({f"schlicht_{size}_{i + 1}": {"type": "panel", "visible": False, "size": ["100%", 19 * z], "bindings": [
                read(box, cut(1, 2), "#gross"), read(box, cut(first, first + 1), "#da"), own(f"((#gross = {n}) and (#da = 1))", "#visible")],
                "controls": [{"text": told(box, 2 + PLAIN * PLAIN_ROOM, i, z, 420 * z, "middle", **at("top_middle"))}, {"weg": way}]}})
    return {"type": "stack_panel", "orientation": "vertical", "size": ["100%", "100%c"], "controls": parts}


# ------------------------------------------------------------------------------------------------------------ Marken im Fach
def marks() -> dict:
    """An den neun Fächern der Schnellleiste: oben links die Rune, oben rechts die Flamme eines Fluchs (sie flackert). Das Feld liegt genau über den Bildern der Gegenstände."""
    runes = [{f"rune_{i + 1}": picture("#texture", [7, 9], 1, **at("top_left", 20 * i, 0), bindings=[read("marken", f"('{HUD}/marke_' + {cut(2 + i, 3 + i)})", "#texture")])} for i in range(CELLS)]
    return shown("marken", size=[20 * CELLS - 4, 16], layer=22, controls=[*runes, {"fluch": built("flammen", "marken", 1, 1, ["100%", "100%"])}])


def flames() -> dict:
    return awake({"type": "panel", "size": ["100%", "100%"], "alpha": "@kaw_mitte.flackert", "propagate_alpha": True, "controls": [
        {f"flamme_{i + 1}": digit("marken", 2 + CELLS + i, 1, picture(f"{HUD}/marke_fluch", [6, 8], 1, **at("top_left", 20 * i + 10, 0)))} for i in range(CELLS)]})


def screen() -> dict:
    flicker = lambda start, end, then: {**moves("alpha", start, end, 0.53, "in_out_sine"), "next": f"@kaw_mitte.{then}"}  # noqa: E731
    ui = {"namespace": "kaw_mitte", "marken": marks(), "flammen": flames(), "flackert": flicker(1.0, 0.56, "flammt_auf"), "flammt_auf": flicker(0.56, 1.0, "flackert"), "leisten": bars(), "verglueht": moves("alpha", 0.75, 0.0, 0.8), "vergeht": moves("alpha", 0.9, 0.0, 1.1, "in_quad")}
    parts = []
    for size, (z, n) in SIZES.items():
        ui[f"laeuft_ab_{size}"] = moves("size", [44 * z, z], [0, z], 2.5, "linear")
        ui[f"strahlt_{size}"], ui[f"weitet_{size}"] = moves("size", [60 * z] * 2, [150 * z] * 2, 0.5, "linear"), moves("size", [20 * z] * 2, [150 * z] * 2, 0.5, "out_cubic")
        ui[f"hieb_{size}"] = blow(z)
        for name, make, place in (("gruppe", friends, at("top_left", 0, 48 * z)), ("soldat", soldier, {"anchor_from": "center", "anchor_to": "top_middle", "offset": [0, 14 * z]}),
                                  ("kombo", combo, {"anchor_from": "center", "anchor_to": "top_middle", "offset": [0, 26 * z]}), ("hilfe", helping, {"anchor_from": "center", "anchor_to": "top_middle", "offset": [0, 18 * z]}),
                                  ("warn", warning, {"anchor_from": "center", "anchor_to": "top_middle", "offset": [0, 18 * z]})):
            ui[f"{name}_{size}"] = make(z)
            parts.append({f"{name}_{size}": shown(name, controls=[{"bild": digit(name, 1, n, {"type": "panel", "size": ["100%", "100%"], "controls": [{f"{name}@kaw_mitte.{name}_{size}": place}]})}])})
    # (die Freunde hängen unter dem Chat: rp/ui/hud_screen.held.part.json)
    ui["freunde"] = {"type": "panel", "size": [1, 1], **at("top_left"), "controls": [one for one in parts if next(iter(one)).startswith("gruppe_")]}
    ui["alles"] = {"type": "panel", "size": ["100%", "100%"], "controls": [one for one in parts if not next(iter(one)).startswith("gruppe_")]}
    return ui


def run(ctx) -> None:
    for name, image in {**pictures(ctx), "soldat_weg": Image.new("RGBA", (1, 1), (224, 169, 58, 255))}.items():
        file = ctx.rp / HUD / f"{name}.png"
        ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        image.save(file)
    ctx.write("rp", "ui/kaw_mitte.json", screen())
    ctx.report("Freunde, Soldat, Kombo und Hilfe unter dem Fadenkreuz, schlichte Leisten")
