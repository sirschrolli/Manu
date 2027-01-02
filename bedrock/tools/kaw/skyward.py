"""Die Warnanzeige der Himmelswacht (SkyWardHud in Java): vier Winkel ziehen sich um das Fadenkreuz zusammen, darunter das Zeichen des Flugbanns und „IM VISIER – Jetzt
landen!“; dann zeigt ein Pfeil, woher der Bannpfeil kommt, darunter die Entfernung, und vom Bildrand glimmt die Farbe des Bosses. Alles liegt hell auf EINEM Bogen, das
Gerät tönt es in der Farbe des Bosses und zeigt davon, was gemeint ist – nie ein neues Bild: Eines, das es erst laden müsste, fehlte elf Bilder lang. Was zu sehen ist, steht auf festen Stellen (FIELDS) hinter denen der Bossleisten (bossbars.py), geschrieben von
boss/core/sight.js: So kommt es mit derselben Nachricht an, alles auf einmal."""
from PIL import Image, ImageDraw

from . import lettering
from .anzeigen import awake

FOLDER = "textures/kaw/gui/boss"
#: Farben der Meldungen (CODES in boss/core/fx.js)
CODES = {"0": 0x000000, "1": 0x0000aa, "2": 0x00aa00, "3": 0x00aaaa, "4": 0xaa0000, "5": 0xaa00aa, "6": 0xffaa00, "7": 0xaaaaaa, "8": 0x555555, "9": 0x5555ff, "a": 0x55ff55, "b": 0x55ffff, "c": 0xff5555,
         "d": 0xff55ff, "e": 0xffff55, "f": 0xffffff, "g": 0xddd605, "p": 0xdeb12d, "q": 0x47a036, "s": 0x2cbaa8, "u": 0x9a5cc6, "v": 0xeb7114}
#: Stellen (Name, Breite, was ohne Visier dort steht)
FIELDS = (("farbe", 2, "fo"), ("winkel", 1, "o"), ("pfeil", 1, "o"), ("weite", 4, "m000"))
NONE = "".join(none for *_, none in FIELDS)
#: So viele Schritte, bis die Winkel zu sind, und so viele Richtungen; je ein Buchstabe (die ersten sechzehn aus LETTERS in bossbars.py)
STEPS = 16
#: Kantenlänge der Bilder um das Fadenkreuz; auf dem Bildschirm füllen sie so viel seiner Höhe (ein Bildpunkt wie in Java bei 360 Punkten Höhe)
RING, HIGH = 100, 100 / 3.6
WORDS = {"zielt": {"d": ("IM VISIER", "Jetzt landen!"), "e": ("IN ITS SIGHTS", "Land now!")}, "jagt": {"d": ("BANNPFEIL",), "e": ("BAN BOLT",)}}
#: Der Pfeil aus Java, nachgezeichnet: heller Kern, dunkler Saum
ARROW = ("................ .......++....... ......+##+...... ......+##+...... .....+####+..... .....+####+..... ....+######+.... ....+######+.... "
         "...+########+... ...+########+... ..+####++####+.. ..+###++++###+.. .+###++..++###+. .+##++....++##+. .+++........+++. ................").split()
DARK = (16, 18, 28, 175)


def corners(k: float) -> Image.Image:
    """Vier Winkel um die Mitte; `k`: 0 weit offen, 1 zu. Zwei Balken je Winkel (7 lang, 2 dick) mit dunklem Saum."""
    image, reach = Image.new("RGBA", (RING, RING)), round(40 + (13 - 40) * k * k)
    pen, middle = ImageDraw.Draw(image), RING // 2
    for grow, color in ((1, DARK), (0, (255, 255, 255, 255))):
        for sx in (-1, 1):
            for sy in (-1, 1):
                x, y = middle + sx * reach, middle + sy * reach
                flat = sorted((x, x - sx * 6)), sorted((y, y - sy))
                tall = sorted((x, x - sx)), sorted((y, y - sy * 6))
                for (x0, x1), (y0, y1) in (flat, tall):
                    pen.rectangle((x0 - grow, y0 - grow, x1 + grow, y1 + grow), color)
    return image


def arrow(turn: int) -> Image.Image:
    """Der Pfeil auf seinem Ring um das Fadenkreuz, um `turn` Sechzehntel im Uhrzeigersinn."""
    fine, sign = 4, Image.new("RGBA", (16, 16))
    for y, row in enumerate(ARROW):
        for x, c in enumerate(row):
            if c != ".":
                sign.putpixel((x, y), (255, 255, 255, 255) if c == "#" else (DARK[0], DARK[1], DARK[2], 220))
    big = Image.new("RGBA", (RING * fine, RING * fine))
    side = 24 * fine
    big.paste(sign.resize((side, side), Image.Resampling.NEAREST), ((RING * fine - side) // 2, (RING // 2 - 34) * fine - side // 2))
    return big.rotate(-22.5 * turn, Image.Resampling.BICUBIC).resize((RING, RING), Image.Resampling.LANCZOS)


def words(lines: tuple, icon=None) -> Image.Image:
    """Die Warnung in Zierschrift: die erste Zeile groß, die zweite kleiner; `icon`: das Zeichen links davon."""
    white = (255, 255, 255)
    rows = [lettering.shaded(lettering.line(text), white, light=0, dark=0.2) for text in lines]
    left = icon.width + 4 if icon else 0
    image = Image.new("RGBA", (left + max(r.width for r in rows), sum(r.height - 2 for r in rows)))
    y = 0
    for row in rows:
        image.alpha_composite(row, (left if icon else (image.width - row.width) // 2, y))
        y += row.height - 2
    if icon:
        image.alpha_composite(icon, (0, (image.height - icon.height) // 2))
    return image


def glow() -> Image.Image:
    """Glimmen vom Bildrand, als Maske: oben und unten breit, an den Seiten schmal, in den Ecken weich verbunden. Groß genug, dass man keine Stufen sieht."""
    w, h = 256, 144
    mask = Image.new("L", (w, h))
    for y in range(h // 2):
        for x in range(w // 2):
            up, side = max(0.0, 1 - (y + 0.5) / 40), max(0.0, 1 - (x + 0.5) / 34)
            v = round(135 * (1 - (1 - up ** 2.2) * (1 - 0.8 * side ** 2.4)))
            for at in ((x, y), (w - 1 - x, y), (x, h - 1 - y), (w - 1 - x, h - 1 - y)):
                mask.putpixel(at, v)
    return mask


def _ban() -> Image.Image:
    """Das Zeichen des Flugbanns: eine Schwinge, durchgestrichen – hell, damit es die Farbe des Bosses annimmt."""
    rows = ("......#####. ....#######. ...#######.. ..#######.#. .######.##.. .####.###.#. ###.###.##.. ##.###.##.#. #.###.##.... ..##.###.... .##.##...... .#..........").split()
    big = Image.new("RGBA", (18, 18))
    wing = Image.new("RGBA", (18, 18))
    for y, row in enumerate(rows):
        for x, c in enumerate(row):
            if c == "#":
                wing.putpixel((x + 3, y + 3), (255, 255, 255, 255))
    pen = ImageDraw.Draw(big)
    pen.ellipse((0, 0, 17, 17), fill=DARK, outline=(255, 255, 255, 255), width=2)
    big.alpha_composite(wing)
    pen.line((4, 4, 13, 13), fill=DARK[:3] + (255,), width=4)
    pen.line((4, 4, 13, 13), fill=(255, 255, 255, 255), width=2)
    return big


#: Der Bogen: je acht Winkel und acht Pfeile in einer Reihe, darunter die Worte (Ecke, Größe)
SPOTS = {(name, lang): (200 * i, 4 * RING) for i, (name, lang) in enumerate((name, lang) for name in WORDS for lang in "de")}


def spot(kind: int, step: int) -> tuple:
    """Wo Winkel (0) oder Pfeil (1) `step` auf dem Bogen liegt."""
    return step % 8 * RING, (2 * kind + step // 8) * RING


def sheet() -> tuple:
    """(Bogen, Größen der Worte)"""
    out, sizes = Image.new("RGBA", (8 * RING, 4 * RING + 48)), {}
    for i in range(STEPS):
        out.paste(corners(i / (STEPS - 1)), spot(0, i))
        out.paste(arrow(i), spot(1, i))
    for (name, lang), at in SPOTS.items():
        image = words(WORDS[name][lang], _ban() if name == "zielt" else None)
        sizes[name, lang] = image.size
        out.paste(image, at)
    return out, sizes


# ------------------------------------------------------------------------------------------------------------------ Oberfläche
def view(expression: str, target: str, source="kaw_bosse_visier") -> dict:
    return {"binding_type": "view", **({"source_control_name": source} if source else {}), "source_property_name": expression, "target_property_name": target}


def reader(cut, first: int) -> dict:
    """Das Lesepult: schneidet seine Stellen aus der Nachricht (`cut` und `first` wie in bossbars.py)."""
    at, out = first, []
    for name, wide, _ in FIELDS:
        out.append(view(cut(at + 1 if name == "weite" else at, at + wide, "#p"), f"#{name}", None))
        at += wide
    return {"type": "panel", "size": [1, 1], "property_bag": {"#farbe": "fo", "#winkel": "o", "#pfeil": "o"}, "bindings": [
        view("#p", "#p", "kaw_bosse_fach"), *out, view("(not (#farbe = 'fo'))", "#da", None), view("(not (#pfeil = 'o'))", "#jagt", None), view("(#pfeil = 'o')", "#zielt", None)]}


def controls(sizes: dict, letters: str, built) -> dict:
    """Die Steuerelemente für ui/kaw_bosse.json; `visier` hängt am Bildschirm (hud_screen.bosse.part.json). `built` (bossbars.py): erst da, wenn es gebraucht wird."""
    tones = {f"#f{code}": [round((color >> s & 255) / 255, 3) for s in (16, 8, 0)] for code, color in CODES.items()}
    tint = {"color": "#color", "property_bag": {**tones, "#fo": [1, 1, 1], "#farbe": "fo"}}
    tone = [view("#farbe", "#farbe"), view("('#' + #farbe)", "#color", None)]
    image = lambda size, layer, uv, *bindings, **more: {"type": "image", "texture": f"{FOLDER}/visier", "keep_ratio": False, "uv": list(uv[:2]), "uv_size": list(uv[2:]), "size": size, "layer": layer,  # noqa: E731
                                                        **tint, "bindings": [*tone, *bindings], **more}
    breath = lambda a, b, t, then: {"anim_type": "alpha", "easing": "in_out_sine", "duration": t, "from": a, "to": b, "next": f"@kaw_bosse.{then}"}  # noqa: E731
    ring, unit = ["100%y", f"{HIGH:.6f}%"], HIGH / RING                  # `unit`: ein Bildpunkt in Prozent der Bildschirmhöhe
    around = lambda kind, name, layer, **more: [{f"{name}_{letters[i]}": image(ring, layer, (*spot(kind, i), RING, RING), view(f"(#{name} = '{letters[i]}')", "#visible"), visible=False, **more)} for i in range(STEPS)]  # noqa: E731

    def sign(name, lang, below):
        w, h = sizes[name, lang]
        return {f"{name}_{lang}": {"type": "panel", "visible": False, "size": ["100%", "100%"], "bindings": [view("#deutsch" if lang == "d" else "#englisch", "#visible", "kaw_bosse_pult_1")], "controls": [
            {"bild": image([f"{100 * w / h:.6f}%y", f"{h * unit:.6f}%"], 2, (*SPOTS[name, lang], w, h), offset=[0, f"{(below + h / 2) * unit:.6f}%"])}]}}

    full = {"type": "panel", "size": ["100%", "100%"]}
    veil = {"type": "image", "texture": f"{FOLDER}/schleier", "keep_ratio": False, "bilinear": True, "size": ["100%", "100%"], "layer": -40, "alpha": "@kaw_bosse.glimmt", **tint, "bindings": tone}
    return {
        "glimmt": breath(0.65, 1.0, 0.6, "glimmt_ab"), "glimmt_ab": breath(1.0, 0.65, 0.6, "glimmt"), "warnt": breath(0.45, 1.0, 0.22, "warnt_ab"), "warnt_ab": breath(1.0, 0.45, 0.22, "warnt"),
        "visier": {**full, "controls": [{"bau": built("visier_bild", "kaw_bosse_visier")}]},
        "visier_bild": awake({**full, "controls": [
            {"rand": veil}, {"winkel": {**full, "layer": 34, "controls": around(0, "winkel", 1)}},
            {"zielt": {**full, "visible": False, "layer": 36, "bindings": [view("#zielt", "#visible")], "controls": [sign("zielt", lang, 50) for lang in "de"]}},
            {"jagt": {**full, "layer": 36, "controls": [{"bau": built("visier_jagt", "kaw_bosse_visier", "#jagt")}]}}]}),
        "visier_jagt": awake({**full, "controls": [
            *around(1, "pfeil", 1, alpha="@kaw_bosse.warnt"), *[sign("jagt", lang, 50) for lang in "de"],
            {"weite": {"type": "label", "text": "#text", "localize": False, "shadow": True, "color": [1, 1, 1], "layer": 3, "size": ["default", "default"], "offset": [0, f"{72 * unit:.6f}%"],
                       "bindings": [view("#weite", "#weite"), view("('§f' + #weite + ' m')", "#text", None)]}}]}),
    }


def run(ctx, cut, first: int, letters: str, built) -> tuple:
    """Schreibt die Bilder; gibt (Steuerelemente, Lesepult) zurück."""
    folder = ctx.rp / FOLDER
    folder.mkdir(parents=True, exist_ok=True)

    def save(name, image):
        ctx._make_room(folder / f"{name}.png")
        image.save(folder / f"{name}.png", optimize=True)

    mask = glow()
    veil = Image.new("RGBA", mask.size, (255, 255, 255))
    veil.putalpha(mask)
    save("schleier", veil)
    picture, sizes = sheet()
    save("visier", picture)
    return controls(sizes, letters, built), reader(cut, first)
