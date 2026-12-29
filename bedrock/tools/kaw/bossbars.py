"""Die Bossleisten: aus den Bildern der Java-Mod (textures/gui/boss_bar/<name>.png) wird je Boss ein Bogen (textures/kaw/gui/boss/b07.png) mit allem, was seine Leiste
braucht – samt dem Namen, auf Deutsch und Englisch in unserer Zierschrift (lettering.py) auf seinem Band –, dazu die Oberfläche selbst (rp/ui/kaw_bosse.json) und die
Tabelle für das Script (scripts/data/bars.js). Welche Leisten es gibt: bossbars.json.

WIE ES ANKOMMT. Der Balken des Spiels taugt nicht: Am Gerät steht dort statt des Namens „Unbekannt“, und mehr als einen Anteil überträgt er nicht. Darum reist der Zustand
aller Leisten eines Spielers als UNTERTITEL mit jeder Nachricht von core/screen.js mit (`carry`), in festen Stellen (FIELDS; das Script liest dieselbe Tabelle aus
data/bars.js). Ein Fach merkt sich ihn, je Platz liest ihn ein Lesepult (`pult_1` …) und verteilt ihn an die Bilder.

WAS SICH BEWEGT. Drei Wege, jeder mit Rückhalt:
- Was dauernd da ist (Rahmen, Bildnis, Name, Edelsteine), hängt an Bindungen. Die Füllung ist ein durchgehend strömendes Band; was fehlt, deckt von rechts her die leere Leiste zu.
- Damit die Füllung gleitet, schickt das Script „jetzt“ und „gleich“ (eine Viertelsekunde weiter). Bei jeder Nachricht baut das Spiel über seine Titel-Fabrik neu auf, was gleitet
  (`gleiten_…`), und schiebt die Deckbilder von einem Wert zum anderen. Käme davon nichts an, stehen darunter dieselben Deckbilder ohne Bewegung.
- Einmaliges (Treffer, Heilung, neue Phase, Auftritt, Abgang) wird von Fabriken neu erzeugt, sobald sein Zeichen wechselt; seine Bewegung läuft dann von selbst ab.

Woran man sich beim Rechnen halten muss, steht in jsonui.py: Kommazahlen beginnen mit dem Punkt, Zahlen vorn, Klammern hinten."""
import json
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter

from . import barlife, bosscard, lettering, lordbars, skyward
from .anzeigen import awake, read, some
from .common import MOD

BARS = {k: v for k, v in json.loads((Path(__file__).parent / "bossbars.json").read_text(encoding="utf-8")).items() if not k.startswith("_")} | lordbars.entries()
#: Rahmen, darin der Balken (links, oben, breit, hoch); der Rahmen steht so weit unter dem oberen Rand des Namensbands
W, H, BAR = 240, 44, (48, 18, 182, 9)
TOP = 15
HIGH = TOP + H
FOLDER = "textures/kaw/gui/boss"
#: Der Bogen: Bild -> (links, oben, breit, hoch). Das Band der Füllung ist um eine Musterlänge (256) länger als der Balken, damit es strömen kann
SHEET = (512, 372)
STRIP, SHINE, ICY = (0, 0, 438, 9), (0, 10, 438, 9), (0, 360, 438, 9)
EMPTY, TRAIL, EDGE = (0, 20, 182, 9), (190, 20, 182, 9), (380, 20, 9, 9)
FRAME, LIGHT, AURA, FACE = (0, 30, 240, 44), (250, 30, 240, 44), (0, 76, 240, 44), (250, 76, 96, 96)
GEMS, GLOWS = [(0, 122 + 10 * k, 190, 9) for k in range(3)], [(0, 152 + 10 * k, 190, 9) for k in range(3)]
NAMES = {"de": (0, 184, 256, 21), "en": (0, 206, 256, 21)}
#: Mitte des Namensbands auf dem Rahmen
MIDDLE = BAR[0] + BAR[2] // 2
#: Gemeinsame Zeichen am Medaillon
ICON_SHIELD, ICON_RAGE = (0, 0, 13, 14), (16, 0, 13, 14)

# ------------------------------------------------------------------------------------------------------------------ Die Nachricht
HEAD = "kaw:b"
#: Je Platz diese Stellen (Name, Breite, was ohne Boss dort steht); geschrieben von scripts/boss/core/gauge.js
FIELDS = (("id", 4, "b000"), ("mehr", 4, "c000"), ("sturm", 4, "d000"), ("deckt", 5, "l1000"), ("jetzt", 5, "n1000"), ("gleich", 5, "s1000"), ("spur", 5, "q1000"), ("spurjetzt", 5, "t1000"),
          ("spurgleich", 5, "u1000"), ("stein1", 1, "o"), ("stein2", 1, "o"), ("stein3", 1, "o"), ("nah", 1, "o"), ("schild", 1, "o"), ("zorn", 1, "o"), ("treffer", 1, "o"),
          ("heilt", 1, "o"), ("phase", 1, "o"), ("bricht", 1, "o"), ("haltung", 3, "p99"), ("krone", 1, "o"), ("taumelt", 1, "o"), ("steht", 1, "o"))
SIZE = sum(wide for _, wide, _ in FIELDS)
PLACES = 3
AT = {}
for _name, _wide, _ in FIELDS:
    AT[_name] = (sum(w for _, w, _ in FIELDS[:len(AT)]), sum(w for _, w, _ in FIELDS[:len(AT)]) + _wide)
#: Hinter dem Kennzeichen ein Zeichen für die Sprache (d oder e), dann die Plätze
START = len(HEAD) + 1
#: So lange (Sekunden) gleitet ein Deckbild von „jetzt“ nach „gleich“: fünf Ticks; die nächste Nachricht kommt nach vier und setzt dort wieder an
GLIDE = 0.25
#: Welcher Edelstein zerspringt (das „o“ heißt: keiner)
LETTERS = "abcdefghijklmnpqrstuvwxyz"
#: Hinter den Plätzen steht, was die Himmelswacht zeigt (skyward.py), dahinter die große Karte (bosscard.py)
SIGHT = START + SIZE * PLACES
CARD = SIGHT + len(skyward.NONE)
BLANK = f"{HEAD}d" + "".join(none for *_, none in FIELDS) * PLACES + skyward.NONE + bosscard.NONE
#: Und dahinter, so lang er eben ist, der Name eines Herrschers, dessen Reich es nur in dieser Welt gibt („frei“): Auf seinem Bogen ist das Band leer
FREE = [i + 1 for i, entry in enumerate(BARS.values()) if entry.get("frei")]
#: So breit (auf dem Rahmen) ist dieses leere Band; so groß steht die Schrift des Spiels darauf: auf der großen Leiste, auf den kleinen
FREE_WIDE, FREE_TEXT = 184, (1.25, 0.85)


def names(ctx, bar) -> list:
    """Der Name auf Deutsch und Englisch; Mini-Bosse haben in der Java-Mod nur den ihres Wesens. „kurz“ steht in bossbars.json, wo er nicht auf sein Band passt."""
    return ["", ""] if BARS[bar].get("frei") else BARS[bar].get("kurz") or full_names(ctx, bar)


def full_names(ctx, bar) -> list:
    out = []
    for code in ("de_DE", "en_US"):
        text = ctx.name(f"boss.kingdomsatwar.{bar}", code) or ctx.name(f"entity.kingdomsatwar.{bar}", code) or ctx.name(f"realm.kingdomsatwar.{bar}.ruler", code)
        if not text:
            ctx.warn(f"Leiste {bar}: kein Name")
            text = bar
        out.append(text)
    return out


# ------------------------------------------------------------------------------------------------------------------ Bilder
def soften(image, inside=False) -> None:
    """Funkelnde Sterne und Ziersteine sind in Java kleine Pluszeichen – Kreuze gibt es in der Mod nicht, also werden Rauten daraus.
    `inside`: auch auf gefülltem Grund (die Enden des Namensbands): Dort zählt, was heller ist als seine Ecken."""
    p = image.load()
    solid = lambda x, y: 0 <= x < image.width and 0 <= y < image.height and p[x, y][3] > 60  # noqa: E731
    new = []
    if inside:
        light = lambda x, y: sum(p[x, y][:3])  # noqa: E731
        for x in range(1, image.width - 1):
            for y in range(1, image.height - 1):
                arms, corners = [(x + 1, y), (x - 1, y), (x, y + 1), (x, y - 1)], [(x + i, y + j) for i in (-1, 1) for j in (-1, 1)]
                if light(x, y) > 300 and min(light(*a) for a in arms) > max(light(*c) for c in corners) + 40 and min(light(*a) for a in arms) > 220:
                    new += [(c, tuple((u * 3 + v) // 4 for u, v in zip(p[arms[0]], p[c]))) for c in corners]
        for at, color in new:
            p[at] = color
        return
    for x in range(1, W - 1):
        for y in range(1, H - 1):
            if BAR[1] - 3 <= y <= BAR[1] + BAR[3] + 2 and x < 230:
                continue
            if solid(x, y) and all(solid(x + a, y + b) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))) and not any(solid(x + a, y + b) for a in (-1, 1) for b in (-1, 1)):
                r, g, b, a = p[x + 1, y]
                new += [((x + i, y + j), (r, g, b, int(a * 0.75))) for i in (-1, 1) for j in (-1, 1)]
    for at, color in new:
        p[at] = color


def icons() -> Image.Image:
    """Schild (nichts dringt durch) und Flamme (Zorn) – kleine Zeichen am Medaillon."""
    sheet = Image.new("RGBA", (32, 16))
    d = ImageDraw.Draw(sheet)
    x, y = ICON_SHIELD[:2]
    d.polygon([(x + 1, y + 1), (x + 6, y), (x + 11, y + 1), (x + 11, y + 7), (x + 6, y + 13), (x + 1, y + 7)], fill=(70, 150, 215, 255), outline=(16, 30, 52, 255))
    d.polygon([(x + 3, y + 3), (x + 6, y + 2), (x + 6, y + 10), (x + 3, y + 6)], fill=(196, 240, 255, 255))
    x, y = ICON_RAGE[:2]
    d.polygon([(x + 6, y), (x + 10, y + 5), (x + 11, y + 9), (x + 8, y + 13), (x + 4, y + 13), (x + 1, y + 9), (x + 3, y + 5)], fill=(226, 60, 18, 255), outline=(70, 10, 4, 255))
    d.polygon([(x + 6, y + 4), (x + 8, y + 8), (x + 7, y + 11), (x + 5, y + 11), (x + 4, y + 8)], fill=(255, 220, 96, 255))
    return sheet


def plate(java, text: str, color: int) -> Image.Image:
    """Das Namensband: links und rechts die Zipfel aus Java, dazwischen das Tuch, so breit wie der Name, zwei Reihen höher als dort; darauf der Name in Zierschrift.
    Ohne Namen bleibt es leer: Dann schreibt das Gerät darauf."""
    _, _, room, high = NAMES["de"]
    name = lettering.shaded(lettering.line(text), lettering.rgb(color)) if text else Image.new("RGBA", (FREE_WIDE, 1))
    taller = lambda part: _stretched(part, 7, 2)  # noqa: E731
    left, cloth, right = (taller(java.crop(box)) for box in ((80, 128, 96, 146), (64, 128, 80, 143), (96, 128, 112, 146)))
    for end in (left, right):
        soften(end, inside=True)
    wide = max(16, min(room - 32, name.width))
    if name.width > room - 28:
        raise ValueError(f"Leiste: „{text}“ ist für das Namensband zu lang; bossbars.json braucht dort „kurz“")
    out = Image.new("RGBA", (room, high))
    x = (room - wide) // 2 - 16
    out.paste(left, (x, 0))
    for i in range(0, wide, 16):
        out.paste(cloth.crop((0, 0, min(16, wide - i), cloth.height)), (x + 16 + i, 0))
    out.paste(right, (x + 16 + wide, 0))
    out.alpha_composite(name, ((room - name.width) // 2, 0))              # Großbuchstaben stehen damit mitten im Tuch, Unterlängen gerade noch darin
    return out


def _stretched(part, row: int, more: int) -> Image.Image:
    """Ein Bild um `more` Reihen höher: Die Reihe `row` steht mehrmals da."""
    out = Image.new("RGBA", (part.width, part.height + more))
    out.paste(part.crop((0, 0, part.width, row)), (0, 0))
    for i in range(more + 1):
        out.paste(part.crop((0, row, part.width, row + 1)), (0, row + i))
    out.paste(part.crop((0, row + 1, part.width, part.height)), (0, row + 1 + more))
    return out


def sheet(ctx, bar, entry, motes) -> Image.Image:
    lord = "herrscher" in entry
    java = lordbars.template(ctx, entry) if lord else Image.open(ctx.source(f"assets/{MOD}/textures/gui/boss_bar/{bar}.png")).convert("RGBA")
    cut = lambda x, y, w, h: java.crop((x, y, x + w, y + h))  # noqa: E731
    out = Image.new("RGBA", (SHEET[0], lordbars.HIGH) if lord else SHEET)
    x, y, w, h = BAR
    phases = entry["phases"]
    # die Füllung strömt: ein Muster von 256 Punkten, das an sich selbst anschließt; oben ein Lichtstreif
    strip, tile = Image.new("RGBA", STRIP[2:]), cut(0, 48, 256, h)
    shine = Image.new("RGBA", (256, h))
    ImageDraw.Draw(shine).rectangle([0, 1, 255, 2], fill=(255, 255, 255, 46))
    tile.alpha_composite(shine)
    for i in range(0, STRIP[2], 256):
        strip.paste(tile, (i, 0))
    out.paste(strip, STRIP[:2])
    out.paste(barlife.bright(strip), SHINE[:2])
    # unter dem Schild ist sie wie vereist (fertig gemalt: Das Gerät tönt erst und macht dann grau, nicht umgekehrt)
    ice = strip.convert("L").point(lambda v: min(255, 70 + v))
    out.paste(Image.merge("RGBA", (ice.point(lambda v: round(v * 0.62)), ice.point(lambda v: round(v * 0.9)), ice, strip.getchannel("A"))), ICY[:2])
    empty = cut(0, 58, w, h)
    out.paste(empty, EMPTY[:2])
    # die Spur eines Treffers: hell, in der Mitte am hellsten; und die glimmende Kante der Füllung
    trail, light = empty.copy(), lettering.mix(java.getpixel((40, 72))[:3], (255, 255, 255), 0.18)
    glow = Image.new("RGBA", (w, h))
    for row in range(h):
        ImageDraw.Draw(glow).line([0, row, w, row], fill=(*light, (150, 205, 235, 250, 255, 250, 235, 205, 150)[row]))
    trail.alpha_composite(glow)
    out.paste(trail, TRAIL[:2])
    ImageDraw.Draw(out).rectangle([EDGE[0], EDGE[1] + 1, EDGE[0] + 8, EDGE[1] + h - 2], fill=(*lettering.mix(light, (255, 255, 255), 0.72), 255))
    frame, aura = cut(0, 0, W, H), cut(0, 80, W, H)
    soften(frame)
    # Kerben, wo die nächste Phase beginnt, darüber der erloschene Edelstein; die leuchtenden liegen jeder für sich auf einem eigenen Streifen
    marks = Image.new("RGBA", (W, H))
    d = ImageDraw.Draw(marks)
    for f in phases:
        m = x + round(w * f)
        d.line([m, y + 1, m, y + h - 2], fill=(0, 0, 0, 150))
        d.line([m + 1, y + 1, m + 1, y + h - 2], fill=(255, 255, 255, 45))
    marks.alpha_composite(frame)
    for f in phases:
        marks.alpha_composite(cut(214, 58, 9, 9), (x + round(w * f) - 4, y - 10))
    out.paste(marks, FRAME[:2])
    # der Rahmen im Licht: Was hell ist, strahlt; dunkle Umrisse und der Hauch von Schatten bleiben, wie sie sind
    lit = barlife.bright(frame)
    lit.putalpha(Image.merge("L", [ImageChops.multiply(frame.getchannel("A").point(lambda a: a if a > 150 else 0), frame.convert("L").point(lambda v: min(255, max(0, 5 * (v - 26)))))]))
    out.paste(lit, LIGHT[:2])
    out.paste(aura, AURA[:2])
    gem = cut(204, 58, 9, 9)
    for f, own, glowing in zip(phases, GEMS, GLOWS):
        out.paste(gem, (own[0] + round(w * f), own[1]))
        out.paste(barlife.bright(gem), (glowing[0] + round(w * f), glowing[1]))
    # das Bildnis ist in Java 64 Punkte breit und steht auf 32: hier so fein, wie es ein Fernseher zeigt (drei Bildpunkte je Punkt)
    fine = lambda face: face.resize((192, 192), Image.Resampling.NEAREST).resize(FACE[2:], Image.Resampling.BOX)  # noqa: E731
    face = fine(cut(0, 128, 64, 64))
    out.paste(lordbars.portrait(face, cut(0, 0, W, H)) if lord else face, FACE[:2])
    for lang, text in zip(NAMES, names(ctx, bar)):
        out.paste(plate(java, text, int(entry["color"], 16)), NAMES[lang][:2])
    out.paste(bosscard.ornament(int(entry["color"], 16)), bosscard.ORNAMENT[:2])
    out.paste(barlife.sheet(motes, bar), barlife.AT)
    if lord:
        lordbars.furnish(out, java, entry, fine)
    return out


def shadow() -> Image.Image:
    """Ein weicher Schatten hinter der ganzen Leiste: Auch vor hellem Himmel hebt sie sich ab."""
    mask = Image.new("L", (96, 32))
    ImageDraw.Draw(mask).rounded_rectangle([13, 10, 82, 21], 5, fill=210)
    mask = mask.filter(ImageFilter.GaussianBlur(4))
    rim = max(mask.crop((0, 0, 96, 1)).getextrema()[1], mask.crop((0, 0, 1, 32)).getextrema()[1])      # am Bildrand muss er ganz verschwunden sein
    image = Image.new("RGBA", mask.size)
    image.putalpha(mask.point(lambda v: max(0, v - rim)))
    return image


# ------------------------------------------------------------------------------------------------------------------ Oberfläche
CORNER, FULL = {"anchor_from": "top_left", "anchor_to": "top_left"}, ["100%", "100%"]
share, chain = barlife.share, barlife.chain


def cut(first: int, last: int, of="#s") -> str:
    """Die Zeichen `first` bis `last`. Nur als letztes in einem Ausdruck verwenden: Dahinter darf nichts mehr stehen."""
    return f"(('%.{last}s' * {of}) - ('%.{first}s' * {of}))" if first else f"('%.{last}s' * {of})"


def field(name: str, of="#s") -> str:
    return cut(*AT[name], of)


def number(name: str, of="#s") -> str:
    """Der Zahlenteil eines Felds (hinter seinem Buchstaben), in Tausendsteln."""
    first, last = AT[name]
    return cut(first + 1, last, of)


def desk(name: str, target: str) -> dict:
    """Bindung an das Lesepult der Leiste ($pult)."""
    return {"binding_type": "view", "source_control_name": "$pult", "source_property_name": name, "target_property_name": target}


def shown(name: str) -> dict:
    return desk(name, "#visible")


def place(x, y, w, h) -> dict:
    """Lage und Größe auf der Leiste, in Anteilen."""
    return {"size": [share(w, W), share(h, HIGH)], "offset": [share(x, W), share(y, HIGH)], **CORNER}


def picture(region: tuple, layer: int, box: tuple, *bindings, **more) -> dict:
    """Ein Ausschnitt des Bogens; `box`: wo er auf der Leiste steht (links, oben, breit, hoch)."""
    return {"type": "image", "texture": "#texture", "keep_ratio": False, "uv": list(region[:2]), "uv_size": list(region[2:]), **place(*box), "layer": layer,
            "bindings": [desk("#bogen", "#texture"), *bindings], **more}


def common(name: str, size: tuple, layer: int, box: tuple, *bindings, uv=(0, 0), **more) -> dict:
    """Ein Bild, das alle Leisten teilen."""
    return {"type": "image", "texture": f"{FOLDER}/{name}", "keep_ratio": False, "uv": uv if isinstance(uv, str) else list(uv), "uv_size": list(size), **place(*box), "layer": layer, **({"bindings": list(bindings)} if bindings else {}), **more}


def cover(region: tuple, layer: int, name: str) -> dict:
    """Deckt von rechts her zu, was fehlt: `name` ist der Anteil, der frei bleibt."""
    return picture(region, layer, INNER, desk(name, "#clip_ratio"), clip_direction="right", clip_pixelperfect=False)


#: Balken, Rahmen und Bildnis auf der Leiste
INNER, BODY, HEAD_AT = (BAR[0], BAR[1] + TOP, BAR[2], BAR[3]), (0, TOP, W, H), (5, 6 + TOP, 32, 32)
#: Schichten von unten nach oben
SHADE, FILL, FLOW, RUSH, GLASS, GLOWING, RIM, TRACE, FLASH, HOLLOW, HALO, BEHIND, BODY_Z, GLEAM, FACE_Z, CROWN_Z, SIGNS, STONES, NAME_Z, MOTES, SHARDS = 0, 1, 2, 4, 5, 6, 7, 9, 11, 12, 14, 17, 22, 23, 27, 31, 32, 33, 35, 36, 44
#: Ein leeres Bild, so groß wie jeder Bogen
BLANK_SHEET = f"{FOLDER}/b000"


#: Bilder, die sich alle teilen: Beim Laden zeigt sie der gemeinsame Vorrat ein paar Sekunden lang als Punkte (`stock` in anzeigen.py), dann behält das Gerät sie
SHARED = ("schatten", "zeichen", "splitter", "funken", "schleier", "visier", "karte_grund")


def preloaded(texture: str, x: int, **more) -> dict:
    """Ein Punkt, fast durchsichtig: Damit hat das Gerät das Bild schon geladen, wenn es gebraucht wird. Eines, das es erst holen muss, fehlte sonst elf Bilder lang (gemessen)."""
    return {"type": "image", "texture": texture, "keep_ratio": False, "size": [1, 1], "alpha": 0.01, "offset": [x, 0], "layer": 1, **CORNER, **more}


def reader(k: int) -> dict:
    """Das Lesepult eines Platzes: schneidet seine Stellen aus der Nachricht und legt sie bereit. Nur hier wird gerechnet."""
    own = lambda expression, target: {"binding_type": "view", "source_property_name": expression, "target_property_name": target}  # noqa: E731
    is_ = lambda name, sign, target: own(f"('{sign}' = {field(name)})", target)  # noqa: E731
    from_here = lambda name, target: {"binding_type": "view", "source_control_name": f"kaw_bosse_pult_{k + 1}", "source_property_name": name, "target_property_name": target}  # noqa: E731
    return {"type": "panel", "size": [1, 1], "controls": [{"vorab": preloaded("#texture", 0, visible=False, bindings=[from_here("#bogen", "#texture"), from_here("#da", "#visible")])}],
            "property_bag": {"#p": BLANK, "#s": BLANK[START + SIZE * k:START + SIZE * (k + 1)]}, "bindings": [
        {"binding_type": "view", "source_control_name": "kaw_bosse_fach", "source_property_name": "#p", "target_property_name": "#p"},
        own(cut(START + SIZE * k, START + SIZE * (k + 1), "#p"), "#s"),
        own(f"(not ('b000' = {field('id')}))", "#da"),
        own(f"('{FOLDER}/' + {field('id')})", "#bogen"),
        own(f"({FREE[0] - 1} < {number('id')})", "#ab"), own(f"({FREE[-1] + 1} > {number('id')})", "#bis"), own("(#ab and #bis)", "#frei"),
        own(field("id"), "#id"), own(field("mehr"), "#mehr"), own(field("sturm"), "#sturm"),
        own("('d' = %s)" % cut(START - 1, START, "#p"), "#deutsch"), own("('e' = %s)" % cut(START - 1, START, "#p"), "#englisch"),
        own(number("deckt"), "#leben"), own("(#leben * .001)", "#deckt"), own("((#leben - 11) * .001)", "#kante"), own("(#leben < 1000)", "#offen"), own(f"(.001 * {number('spur')})", "#spur"),
        own("(not (#mehr = 'c000'))", "#erwacht"), own("(not (#sturm = 'd000'))", "#letzte"), own("(#sturm = 'd000')", "#ruhig"),
        # ein Herrscher: seine Krone, die Standfestigkeit (Hundertstel) und das zweite Bildnis
        own(field("krone"), "#zeichen"), own("(not (#zeichen = 'o'))", "#herr"), own(f"('{FOLDER}/krone_' + {field('krone')})", "#krone"), own(number("haltung"), "#fest"), own("(#fest * .0101011)", "#haltung"),
        own("(#fest < 30)", "#wankt"), own("(#herr and #letzte)", "#entblaettert"), *[is_("taumelt", sign, f"#taumelt_{sign}") for sign in "ab"],
        *[is_(f"stein{i + 1}", "x", f"#stein{i + 1}") for i in range(3)], *[is_("nah", "abc"[i], f"#nah{i + 1}") for i in range(3)],
        is_("schild", "x", "#schild"), is_("zorn", "x", "#zorn"), own(field("bricht"), "#bricht"),
        *[is_(name, sign, f"#{name}_{sign}") for name in ("treffer", "heilt", "phase") for sign in "ab"],
        is_("steht", "i", "#kommt"), is_("steht", "o", "#steht"), is_("steht", "x", "#geht")]}


#: Das Band auf dem Bogen ist um eine Musterlänge (256) breiter als der Balken. Zu sehen ist immer nur ein Fenster so breit wie der Balken; es wandert genau eine
#: Musterlänge weit und beginnt dann unmerklich von vorn. Zeigte es das ganze Band, schöbe es sich hinaus ins Leere, und die volle Leiste liefe scheinbar leer.
seen = lambda strip: (*strip[:2], BAR[2], BAR[3])  # noqa: E731
GEMS_AT = [(BAR[0] - 4, BAR[1] - 10 + TOP, 190, 9)] * 3


def body() -> dict:
    """Eine Leiste, wie sie dasteht – ohne eine einzige Bewegung, denn sie ist immer da, auch wenn niemand kämpft: Was erst entsteht, wenn es gebraucht wird, kann am Gerät
    ausbleiben (so fehlte bis zum 26.12.2026 jede Leiste). Der Auftritt und der Abgang zeigen dieselbe noch einmal, in Bewegung; was an ihr lebt, liegt darüber (`lively`)."""
    return {"type": "panel", "size": FULL, "controls": [
        {"schatten": common("schatten", (96, 32), SHADE, (-14, 2, 268, HIGH + 6), bilinear=True, alpha=0.62)},
        {"fuellung": picture(seen(STRIP), FILL, INNER)},
        {"glas": picture(seen(ICY), GLASS, INNER, shown("#schild"), visible=False, alpha=0.68)},
        {"kante": {"type": "panel", "size": FULL, "bindings": [shown("#offen")], "controls": [{"licht": cover(EDGE, RIM, "#kante")}]}},
        {"spur": cover(TRAIL, TRACE, "#deckt")},
        {"leer": cover(EMPTY, HOLLOW, "#spur")},
        {"hof": picture(AURA, HALO, BODY, shown("#erwacht"), visible=False, alpha=0.22)},
        {"rahmen": picture(FRAME, BODY_Z, BODY)},
        {"bildnis": picture(FACE, FACE_Z, HEAD_AT, bilinear=True)},
        {"herrscher": lord()},
        {"schildzeichen": common("zeichen", ICON_SHIELD[2:], SIGNS, (33, 28 + TOP, 13, 14), shown("#schild"), uv=ICON_SHIELD[:2], visible=False)},
        {"zornzeichen": common("zeichen", ICON_RAGE[2:], SIGNS, (-3, 28 + TOP, 13, 14), shown("#zorn"), uv=ICON_RAGE[:2], visible=False)},
        *[{f"stein_{i + 1}": picture(GEMS[i], STONES, GEMS_AT[i], shown(f"#stein{i + 1}"), visible=False)} for i in range(3)],
        *[{f"name_{lang}": picture(NAMES[lang], NAME_Z, (MIDDLE - NAMES[lang][2] // 2, 0, *NAMES[lang][2:]), shown(name), visible=False)} for lang, name in (("de", "#deutsch"), ("en", "#englisch"))],
        {"name_frei": {"type": "panel", "visible": False, **place(MIDDLE - FREE_WIDE // 2, 1, FREE_WIDE, 15), "layer": NAME_Z, "bindings": [shown("#frei")], "controls": [{"text": {
            "type": "label", "text": "#text", "property_bag": {"#text": ""}, "localize": False, "shadow": True, "color": [1.0, 0.87, 0.55], "font_scale_factor": "$schrift", "layer": 1, "size": ["default", "default"],
            "bindings": [{"binding_type": "view", "source_control_name": "kaw_bosse_fach", "source_property_name": f"(#p - ('%.{len(BLANK)}s' * #p))", "target_property_name": "#text"}]}}]}},
    ]}


def onframe(at: tuple) -> tuple:
    """Eine Stelle auf dem Rahmen, von der oberen Kante der Leiste aus gezählt."""
    return (at[0], at[1] + TOP, *at[2:])


def lord() -> dict:
    """Was nur die Leisten der Herrscher haben (lordbars.py): Waffen hinter dem Medaillon, Standfestigkeit, Wappenschild, Krone, das Bildnis ohne Rüstung."""
    halves = [(region[0] + 46 * i, region[1], 46, 3) for region in (lordbars.POISE, lordbars.WEAK) for i in range(2)]
    drain = lambda side: {"clip_direction": side, "clip_pixelperfect": False}  # noqa: E731
    return {"type": "panel", "size": FULL, "visible": False, "bindings": [shown("#herr")], "controls": [
        {"hinten": picture(lordbars.BACK, BEHIND, onframe(lordbars.BACK_AT))},
        *[{f"fest_{i}": picture(halves[i], BEHIND + 1, onframe(lordbars.POISE_AT[i]))} for i in range(2)],
        *[{f"wankt_{i}": picture(halves[2 + i], BEHIND + 2, onframe(lordbars.POISE_AT[i]), shown("#wankt"), visible=False)} for i in range(2)],
        *[{f"fehlt_{i}": picture(lordbars.DARK, BEHIND + 3, onframe(lordbars.POISE_AT[i]), desk("#haltung", "#clip_ratio"), **drain(side))} for i, side in enumerate(("left", "right"))],
        {"schild": picture(lordbars.SHIELD, BODY_Z, onframe(lordbars.SHIELD_AT), bilinear=True)},
        {"bildnis_zwei": picture(lordbars.FACE, FACE_Z + 1, HEAD_AT, shown("#letzte"), visible=False, bilinear=True)},
        {"krone": {"type": "image", "texture": "#texture", "keep_ratio": False, **place(*onframe(lordbars.CROWN_AT)), "layer": CROWN_Z, "bindings": [desk("#krone", "#texture")]}}]}


def lively(ui: dict) -> list:
    """Was an der stehenden Leiste lebt: das Strömen der Füllung, Glanz, Glimmen. Endlose Bewegungen, darum entsteht es erst mit dem Boss (`built`)."""
    flow = lambda name, y, t: {"uv": chain(ui, name, "uv", ([0, y], [128, y], t), ([128, y], [256, y], t))}  # noqa: E731
    pulse, soft, wave = (chain(ui, name, "alpha", (a, b, t), (b, a, t), easing="in_out_sine") for name, a, b, t in (("puls", 0.25, 1.0, 0.55), ("schimmer", 0.5, 0.85, 0.9), ("woge", 0.1, 0.34, 0.55)))
    # Glanz: Schmale Fenster ziehen alle paar Sekunden über die Leiste; darin sieht man den hellen Rahmen, der dabei an seinem Platz bleibt.
    # Drei ineinander, immer schmaler und heller: So wirkt der Streif weich
    glints = []
    for i, (wide, bright) in enumerate(((22, 0.2), (12, 0.28), (4, 0.6))):
        begin, end = -12 - wide / 2, W + 12 - wide / 2
        window = chain(ui, f"glanz_{i}", "offset", ([share(begin, W), 0], [share(end, W), 0], 1.4), ([share(begin, W), 0], [share(begin, W), 0], 3.8))
        behind = chain(ui, f"glanz_{i}_steht", "offset", ([share(-begin, wide), 0], [share(-end, wide), 0], 1.4), ([share(-begin, wide), 0], [share(-begin, wide), 0], 3.8))
        glints.append({f"glanz_{i}": {"type": "panel", "size": [share(wide, W), share(H, HIGH)], "offset": window, "layer": GLEAM + 1 + i, "clips_children": True, "anchor_from": "bottom_left", "anchor_to": "bottom_left", "controls": [
            {"hell": {**picture(LIGHT, 0, BODY), "size": [share(W, wide), "100%"], "offset": behind, "alpha": bright}}]}})
    return [
        {"stroemt": picture(seen(STRIP), FLOW, INNER, shown("#ruhig"), visible=False, **flow("stroemt", STRIP[1], 5.76))},
        {"rauscht": picture(seen(STRIP), FLOW + 1, INNER, shown("#letzte"), visible=False, **flow("rauscht", STRIP[1], 2.56))},
        {"glueht": picture(seen(SHINE), RUSH, INNER, shown("#letzte"), visible=False, alpha=wave, **flow("glueht", SHINE[1], 2.56))},
        {"glanzeis": picture(seen(ICY), GLASS, INNER, shown("#schild"), visible=False, alpha=soft)},
        {"aura": picture(AURA, HALO + 1, BODY, shown("#letzte"), visible=False, alpha=pulse)},
        *glints,
        *[{f"nah_{i + 1}": picture(GLOWS[i], STONES + 1, GEMS_AT[i], shown(f"#nah{i + 1}"), visible=False, alpha=pulse)} for i in range(3)]]


#: Wann eine Fabrik nach ihrer Länge sieht. Ein ZUSTAND (Auftritt, Teilchen, Glanz) gilt auch, wenn sie erst danach zu sehen ist: Sie sieht in jedem Bild nach. Ein EREIGNIS
#: (Treffer, Heilung, Phase) zählt nur in dem Augenblick, in dem es geschieht: Wer die Leiste erst danach sieht, soll keinen alten Blitz sehen.
STATE, EVENT = {"binding_condition": "always"}, {"binding_condition": "none"}


def once(control: str, flag: str, when: dict) -> dict:
    """Eine Fabrik, die `control` neu erzeugt, sobald `flag` wahr wird: Seine Bewegung beginnt dann von vorn."""
    return {"type": "stack_panel", "size": FULL, "collection_name": "kaw_bosse_einmal", "factory": {"name": "kaw_bosse_einmal", "control_name": f"kaw_bosse.{control}"},
            "bindings": [{**desk(f"({flag} * 1)", "#collection_length"), **when}]}


def built(control: str, pult: str, flag: str = "#da") -> dict:
    """Erst wenn `flag` wahr wird, entsteht `control`, und danach vergeht es wieder. Denn endlose Bewegungen (Strömen, Glanz, Glimmen) laufen am Gerät auch auf
    unsichtbaren Teilen weiter, und jede, die etwas verschiebt, lässt es jedes Bild alle Plätze neu ausrechnen: Ohne Boss soll keine einzige da sein."""
    name = f"kaw_bosse_bau_{control}"
    return {"type": "stack_panel", "size": FULL, "collection_name": name, "factory": {"name": name, "control_name": f"kaw_bosse.{control}"},
            "bindings": [{"binding_type": "view", "source_control_name": pult, "source_property_name": f"({flag} * 1)", "target_property_name": "#collection_length", **STATE}]}


def chosen(key: str, none: str, roles: dict, when: dict, **given) -> dict:
    """Eine Fabrik, die nachschlägt, was sie erzeugt: `roles` sagt zu jedem Schlüssel, welche Bausteine; bei `none` keine."""
    known = sorted({role for names in roles.values() for role in names})
    return {"type": "stack_panel", "size": FULL, "collection_name": "kaw_bosse_wahl", **given,
            "factory": {"name": "kaw_bosse_wahl", "control_ids": {role: f"@kaw_bosse.{role}" for role in known}, "factory_variables": ["$pult", *given]},
            "property_bag": {"#wahl": none, f"#{none}": [], **{f"#{k}": names for k, names in roles.items()}},
            "bindings": [{**desk(key, "#wahl"), **STATE}, {"binding_type": "view", "source_property_name": "('#' + #wahl)", "target_property_name": "#collection_length", **when}]}


def effects(ui: dict, motes: dict) -> list:
    """Einmaliges und Schwebendes."""
    fade = lambda name, a, b, t, easing="linear": ui.__setitem__(name, {"anim_type": "alpha", "easing": easing, "duration": t, "from": a, "to": b}) or f"@kaw_bosse.{name}"  # noqa: E731
    hold = lambda *controls: {"type": "panel", "size": FULL, "controls": list(controls)}  # noqa: E731
    # Treffer: das verlorene Stück blitzt weiß auf (die leere Leiste deckt den Rest zu), das Bildnis zuckt und wird rot
    ui["zuckt_bildnis"] = {"anim_type": "offset", "easing": "out_elastic", "duration": 0.34, "from": [share(HEAD_AT[0] - 3, W), share(HEAD_AT[1] + 2, HIGH)], "to": [share(HEAD_AT[0], W), share(HEAD_AT[1], HIGH)]}
    ui["treffer"] = hold({"blitz": {**cover(EDGE, FLASH, "#deckt"), "alpha": fade("blitzt", 0.95, 0.0, 0.26)}},
                         *[{name: {**picture(region, FACE_Z + layer, HEAD_AT, *more, bilinear=True, color=[1.0, 0.34, 0.27]), "offset": "@kaw_bosse.zuckt_bildnis", "alpha": fade(f"{name}t", 0.85, 0.0, 0.34, "in_quad")}}
                           for name, region, layer, more in (("schmerz", FACE, 2, ()), ("schmerz_zwei", lordbars.FACE, 3, (shown("#entblaettert"),)))])
    # Ein Herrscher taumelt: Beide Fenster der Standfestigkeit blitzen auf und verglimmen flackernd
    glow = (1.0, 0.1, 0.78, 0.06, 0.5, 0.03, 0.24, 0.0)
    for i, (a, b) in enumerate(zip(glow, glow[1:])):
        ui[f"flackert_{i}"] = {"anim_type": "alpha", "easing": "linear", "duration": 0.13, "from": a, "to": b, **({"next": f"@kaw_bosse.flackert_{i + 1}"} if i < len(glow) - 2 else {})}
    ui["taumelt"] = hold(*[{f"fenster_{i}": picture(lordbars.WHITE, BEHIND + 4, onframe(lordbars.POISE_AT[i]), alpha="@kaw_bosse.flackert_0")} for i in range(2)])
    ui["heilt"] = hold({"schein": picture((*SHINE[:2], BAR[2], BAR[3]), GLOWING, INNER, color=[0.72, 1.0, 0.76], alpha=fade("heilend", 0.8, 0.0, 0.7, "in_quad"))})
    ui["phase"] = hold({"rahmen_hell": picture(LIGHT, GLEAM, BODY, alpha=fade("erhellt", 1.0, 0.0, 0.8, "in_quad"))}, {"hof_hell": picture(AURA, HALO + 2, BODY, alpha=fade("erhellt_lang", 1.0, 0.0, 1.4, "in_quad"))})
    # Der Edelstein über einer Kerbe zerspringt: Welche es ist, sagt ein Buchstabe – jede hat zwei, damit auch dieselbe zweimal nacheinander zerspringen kann
    for i, name in enumerate(("splitter", "funken")):
        ui[f"fliegt_{i}"] = {"anim_type": "flip_book", "frame_count": barlife.BURST_FRAMES, "fps": barlife.BURST_FPS, "looping": False}
    size, burst = barlife.BURST, {}
    for i, f in enumerate(marks()):
        middle = (BAR[0] + round(BAR[2] * f) + 0.5, BAR[1] - 5.5 + TOP)
        box = (middle[0] - size / 2, middle[1] - size / 2, size, size)
        for sign in (LETTERS[i], LETTERS[i + len(marks())]):
            burst[sign] = [f"bricht_{sign}"]
            ui[f"bricht_{sign}"] = hold(*[{name: common(name, (size, size), SHARDS + k, box, uv=f"@kaw_bosse.fliegt_{k}")} for k, name in enumerate(("splitter", "funken"))])
    # Auftritt: Die Leiste senkt sich herab und wird sichtbar. Abgang: Sie leuchtet auf und vergeht
    ui["senkt_sich"] = {"anim_type": "offset", "easing": "out_cubic", "duration": 0.45, "from": [0, "-24%"], "to": [0, 0]}
    ui["steigt"] = {"anim_type": "offset", "easing": "in_quad", "duration": 1.1, "from": [0, 0], "to": [0, "-10%"]}
    ui["auftritt"] = {"type": "panel", "size": FULL, "controls": [{"ganz@kaw_bosse.leiste_neu": {"offset": "@kaw_bosse.senkt_sich", "alpha": fade("erscheint", 0.0, 1.0, 0.35), "propagate_alpha": True}}]}
    ui["abgang"] = {"type": "panel", "size": FULL, "controls": [
        {"ganz@kaw_bosse.leiste_neu": {"offset": "@kaw_bosse.steigt", "alpha": fade("vergeht", 1.0, 0.0, 1.1, "in_quad"), "propagate_alpha": True}},
        {"licht": picture(LIGHT, GLEAM, BODY, alpha=fade("verglueht", 1.0, 0.0, 0.7))}]}
    swarm = lambda which, name, start: {f"schwebt_{name}": {"type": "panel", "size": FULL, "layer": MOTES + 2 * list(barlife.FIELDS).index(name), "controls": [{"fabrik": chosen(  # noqa: E731
        which, f"{start}000", {f"{start}{n:03}": ([f"schwebt_{kinds[k][0].lower()}"] if (k := 1 if name == "auch" else 0) < len(kinds) else []) for n, kinds in numbered(motes)},
        STATE, **{"$feld": [barlife.AT[0] + barlife.FIELDS[name][0], barlife.AT[1] + barlife.FIELDS[name][1]]})}]}}
    return [
        *[{f"{name}_{sign}": once(name, f"#{name}_{sign}", EVENT)} for name in ("treffer", "heilt", "phase", "taumelt") for sign in "ab"],
        {"bricht": chosen("#bricht", "o", burst, EVENT)}, {"kommt": once("auftritt", "#kommt", STATE)}, {"geht": once("abgang", "#geht", STATE)},
        swarm("#id", "grund", "b"), swarm("#id", "auch", "b"), swarm("#mehr", "mehr", "c"), swarm("#sturm", "sturm", "d")]


def numbered(motes: dict) -> list:
    return [(i + 1, motes[bar]) for i, bar in enumerate(BARS)]


def marks() -> list:
    """Alle Anteile, bei denen irgendeine Leiste einen Edelstein hat."""
    return sorted({f for bar in BARS.values() for f in bar["phases"]})


def gliding(ui: dict, k: int) -> str:
    """Was die Titel-Fabrik bei jeder Nachricht neu baut: die Deckbilder, die von „jetzt“ nach „gleich“ gleiten. Steht alles still, nichts."""
    s, first = "$s", START + SIZE * k
    # Eine Rechnung sieht nur, was weiter außen steht: Nachricht -> Stellen dieses Platzes -> Zahlen -> Anteile -> Bilder
    ui[f"gleiten_{k + 1}"] = {"type": "panel", "size": FULL, "$da": f"(not (($subtitle_text - '{HEAD}') = $subtitle_text))", "$s": cut(first, first + SIZE, "$subtitle_text"),
                              "controls": [{"zahlen@kaw_bosse.gleiten_zahlen": {"ignored": "(not $da)"}}]}
    ui["gleiten_zahlen"] = {"type": "panel", "size": FULL, "$bogen": f"('{FOLDER}/' + {field('id', s)})", "$a": number("jetzt", s), "$b": number("gleich", s), "$c": number("spurjetzt", s), "$d": number("spurgleich", s),
                            "controls": [{"werte@kaw_bosse.gleiten_werte": {}}]}
    ui["gleiten_werte"] = {"type": "panel", "size": FULL, "$ruht": "(($a = $b) and ($c = $d))", "$jetzt": "($a * .001)", "$gleich": "($b * .001)", "$kante": "(($a - 11) * .001)", "$kante_gleich": "(($b - 11) * .001)",
                           "$spur": "($c * .001)", "$spur_gleich": "($d * .001)", "controls": [{"bilder@kaw_bosse.gleiten_bilder": {"ignored": "$ruht"}}]}
    ui["gleitet"] = {"anim_type": "clip", "easing": "linear", "duration": GLIDE, "from": "$von", "to": "$nach"}
    glide = lambda region, layer, a, b: {"type": "image", "texture": "$bogen", "keep_ratio": False, "uv": list(region[:2]), "uv_size": list(region[2:]), **place(*INNER), "layer": layer,  # noqa: E731
                                         "clip_direction": "right", "clip_pixelperfect": False, "clip_ratio": a, "$von": a, "$nach": b, "anims": ["@kaw_bosse.gleitet"]}
    ui["gleiten_bilder"] = {"type": "panel", "size": FULL, "controls": [{"kante": glide(EDGE, RIM + 1, "$kante", "$kante_gleich")}, {"spur": glide(TRAIL, TRACE + 1, "$jetzt", "$gleich")},
                                                                        {"leer": glide(EMPTY, HOLLOW + 1, "$spur", "$spur_gleich")}]}
    return f"kaw_bosse.gleiten_{k + 1}"


def screen(motes: dict, sight: dict) -> dict:
    ui = {"namespace": "kaw_bosse"}
    text = "#hud_subtitle_text_string"
    # Das Fach merkt sich den letzten Untertitel mit unserem Kennzeichen (wie die Fächer in anzeigen.py: nur `always_when_visible` übernimmt nie einen fremden)
    ui["fach"] = {"type": "panel", "size": [1, 1], "property_bag": {"#x": "", "#p": BLANK}, "bindings": [
        {"binding_name": text, "binding_name_override": "#x", "binding_type": "global"},
        {"binding_name": text, "binding_name_override": "#p", "binding_type": "global", "binding_condition": "always_when_visible"},
        {"binding_type": "view", "source_property_name": f"(not ((#x - '{HEAD}') = #x))", "target_property_name": "#visible"}]}
    ui.update(barlife.controls(TOP, HIGH))
    ui["leiste"], ui["leiste_neu"] = body(), body()
    ui["leben"] = {"type": "panel", "size": FULL, "bindings": [shown("#steht")], "visible": False, "controls": lively(ui)}
    ui["wirkungen"] = {"type": "panel", "size": FULL, "controls": effects(ui, motes)}
    # Alles, was erst im Spiel entsteht, rechnet seine Bindungen in jedem Bild
    for name in ["leiste_neu", "leben", "wirkungen", "treffer", "heilt", "phase", "taumelt", "auftritt", "abgang", *(key for key in ui if key.startswith(("schwebt_", "bricht_")))]:
        ui[name] = awake(ui[name], BLANK_SHEET)
    for k in range(PLACES):
        pult = {"$pult": f"kaw_bosse_pult_{k + 1}", "$schrift": FREE_TEXT[min(k, 1)]}
        ui[f"inhalt_{k + 1}"] = {"type": "panel", "size": FULL, **pult, "controls": [{"leben@kaw_bosse.leben": {}}, {"wirkung@kaw_bosse.wirkungen": {}}]}
        ui[f"platz_{k + 1}"] = {"type": "panel", "size": FULL, **pult, "controls": [
            {"da": {"type": "panel", "size": FULL, "visible": False, "bindings": [shown("#steht")], "controls": [{"ganz@kaw_bosse.leiste": {}}]}},
            {"bau": built(f"inhalt_{k + 1}", pult["$pult"])},
            {"gleitet": {"type": "panel", "size": FULL, "bindings": [shown("#steht")], "factory": {"name": "hud_title_text_factory", "control_ids": {"hud_title_text": f"gleiten@{gliding(ui, k)}"}}}}]}
    # Ein Boss: groß in der Mitte. Kommen weitere dazu, stehen sie kleiner nebeneinander darunter. Die Höhe folgt immer der Breite
    big, small, ratio = 37.5, 25, HIGH / W
    here = lambda k: [{"binding_type": "view", "source_control_name": f"kaw_bosse_pult_{k}", "source_property_name": "#da", "target_property_name": "#visible"}]  # noqa: E731
    # Wie viel Platz die Knöpfe der Oberfläche oben brauchen, fragt das Gerät jedes Bild – aber nur, solange ein Boss da ist
    asked = lambda name, target: {"binding_name": name, "binding_name_override": target, "binding_type": "global", "binding_condition": "always_when_visible"}  # noqa: E731
    # (solange noch nie ein Boss da war, ist nichts frei zu halten: Die schlichten Leisten stehen dann ganz oben)
    ui["rand"] = {"type": "panel", "visible": False, "size": [1, 1], "property_bag": {"#knoepfe": False, "#finger": False}, "bindings": [*here(1), asked("#boss_hud_padding", "#knoepfe"), asked("#boss_hud_touch_padding", "#finger")]}
    room = lambda name, high: {"type": "panel", "visible": False, "size": ["100%", high], "bindings": [  # noqa: E731
        {"binding_type": "view", "source_control_name": "kaw_bosse_rand", "source_property_name": name, "target_property_name": "#visible"}]}
    hidden, slim = {"visible": False}, {"size": [f"{100 / ratio:.7f}%y", "100%"]}
    ui["post"] = {"type": "panel", "size": [1, 1], "controls": [{"kaw_bosse_fach@kaw_bosse.fach": {}}, *[{f"kaw_bosse_pult_{k + 1}": reader(k)} for k in range(PLACES)], {"kaw_bosse_visier": sight}, {"kaw_bosse_kartenpult": bosscard.reader(cut, CARD)},
        {"kaw_bosse_rand@kaw_bosse.rand": {}},
        {"vorrat": {"type": "panel", "visible": False, "size": [1, 1], "bindings": [read("vorrat", some(1, 2), "#visible")],
                    "controls": [{f"vorab_{name}": preloaded(f"{FOLDER}/{name}", i)} for i, name in enumerate(SHARED)]}}]}
    ui["leisten"] = {"type": "stack_panel", "orientation": "vertical", "size": FULL, "layer": 14, "controls": [
        {"platz_fuer_knoepfe": room("#knoepfe", 20)}, {"platz_fuer_finger": room("#finger", "15%")}, {"rand": {"type": "panel", "size": ["100%", "0.9%"]}},
        {"oben": {"type": "panel", **hidden, "size": ["100%", f"{big * ratio:.7f}%x"], "bindings": here(1), "controls": [{"platz_1@kaw_bosse.platz_1": {"size": [f"{big}%", "100%"]}}]}},
        {"luft": {"type": "panel", "size": ["100%", "0.8%"]}},
        {"unten": {"type": "panel", **hidden, "size": ["100%", f"{small * ratio:.7f}%x"], "bindings": here(2), "controls": [
            {"reihe": {"type": "stack_panel", "orientation": "horizontal", "size": ["100%c", "100%"], "controls": [
                {"platz_2@kaw_bosse.platz_2": slim}, {"platz_3@kaw_bosse.platz_3": {**slim, **hidden, "bindings": here(3)}}]}}]}},
        {"schlicht@kaw_mitte.leisten": {}},                             # Heerhaufen, Turnier, Wettbewerb (mitte.py)
        {"luft_zur_karte": {"type": "panel", "size": ["100%", "3.4%"]}}, {"bosskarte@kaw_bosse.karte": {}}]}
    return ui


def run(ctx):
    lordbars.tinted(ctx, BARS, barlife.styles())
    motes, rows, folder = barlife.kinds(ctx, BARS), [], ctx.rp / FOLDER
    folder.mkdir(parents=True, exist_ok=True)

    def save(name, image):
        ctx._make_room(folder / f"{name}.png")
        image.save(folder / f"{name}.png", optimize=True)

    for i, (bar, entry) in enumerate(BARS.items()):
        rows.append(f"  {bar}: " + json.dumps({"id": i + 1, "color": int(entry["color"], 16), "phases": entry["phases"], **({"free": True} if entry.get("frei") else {"names": names(ctx, bar)})}, ensure_ascii=False, separators=(", ", ": ")) + ",\n")
        save(f"b{i + 1:03}", sheet(ctx, bar, entry, motes[bar]))
    save("b000", Image.new("RGBA", (SHEET[0], lordbars.HIGH)))                              # (so hoch wie die der Herrscher)
    for letter, image in lordbars.crowns(ctx).items():
        save(f"krone_{letter}", image)
    save("schatten", shadow())
    save("zeichen", icons())
    for name, strip in zip(("splitter", "funken"), barlife.bursts()):
        save(name, strip)
    table = ", ".join(json.dumps([name, wide, none]) for name, wide, none in FIELDS)
    ctx.write("bp", "scripts/data/bars.js", "// Erzeugt von tools/kaw/bossbars.py: die Bossleisten – Nummer, Farbe, Phasen, Namen – und die Stellen der Nachricht an den Bildschirm.\n"
              f"export const BARS = {{\n{''.join(rows)}}};\n"
              f"/** Je Platz diese Felder: Name, Breite, was dort ohne Boss steht. */\nexport const FIELDS = [{table}];\nexport const HEAD = {json.dumps(HEAD)}, PLACES = {PLACES};\n"
              f"/** Anteile, bei denen ein Edelstein zerspringen kann: Der wievielte es ist, sagt der Buchstabe. */\nexport const MARKS = {json.dumps(marks())}, LETTERS = {json.dumps(LETTERS)};\n"
              f"/** Dahinter die Stellen der Himmelswacht (boss/core/sight.js): So steht dort nichts. */\nexport const NO_SIGHT = {json.dumps(skyward.NONE)};\n"
              f"/** Und ganz hinten die der großen Karte (boss/core/card.js): Nummer und Schritt. */\nexport const NO_CARD = {json.dumps(bosscard.NONE)};\n"
              f"/** Die Kronen der Herrscher (tools/kaw/lordbars.py): Kampfart und Rang zählen ihren Buchstaben ab; „z“ trägt sie schon im Rahmen, „o“ ist kein Herrscher. */\nexport const CROWNS = {{ styles: {json.dumps(list(lordbars.STYLES))}, ranks: {json.dumps(list(lordbars.RANKS))} }};\n")
    ctx.write("bp", "scripts/data/rulers.js", "// Erzeugt von tools/kaw/lordbars.py: Titel und Beinamen der Herrscher je Sprache (d, e) und Geschlecht; ihre Leiste schreibt den ganzen Namen auf ihr Band.\n"
              f"export const RULERS = {json.dumps(lordbars.words(ctx), ensure_ascii=False)};\n")
    ward, sight = skyward.run(ctx, cut, SIGHT, LETTERS, built)
    ctx.write("rp", "ui/kaw_bosse.json", {**screen(motes, sight), **ward, **bosscard.controls()})
    bosscard.run(ctx, BARS, full_names)
    ctx.report(f"{len(rows)} Bossleisten")
