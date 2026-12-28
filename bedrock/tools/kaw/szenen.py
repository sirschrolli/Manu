"""Szenen auf dem Bildschirm: der Aufstieg des Helden (HeroLevelUpOverlay in Java) und das Licht der Unsterblichkeit (ImmortalOverlay). Es blitzt, Ringe laufen
nach außen, Strahlen schimmern, das Abzeichen mit der neuen Stufe springt herein, Funken stieben davon; darunter erscheint Zeile um Zeile, was es bringt. Und wenn
im Kampf gegen den Schöpfer der Hof wechselt (`stage`, CreatorClient in Java): gleißendes Licht über allem, darin der Name der neuen Bühne. Hält ein Totem den Tod
auf, fliegt es groß ins Bild und dreht sich wie das von Minecraft (`relic`, RelicClient).

Die Worte stehen im Fach „kaw:stufe“ (Zeile für Zeile: Stufe, Titel, Unterzeile, Ziel), was sich im Talentbaum öffnet, in „kaw:offen“ (drei Bildpfade auf festen
Stellen, dahinter die Namen), der Name des Totems in „kaw:relikt“ – hero/level.js, hero/strikes.js, core/screen.js.

Ganz unten (`depth`) liegt, was zwischen Auge und Welt kommt: der Schimmer dessen, der in einem Tor steht (FaePortalOverlay, TideGateOverlay; Schattentor und Risse
haben hier auch einen), und der Stein, der unter dem Blick des Basilisken vom Rand her wächst (BasiliskClient).

Alles bewegt das Gerät selbst; der Server sagt nur an, dass es losgeht (`scene` in scripts/core/screen.js, Feld „kaw:szene“: a1b0). Eine Bewegung beginnt nur dann
von vorn, wenn ihr Steuerelement neu entsteht (gemessen, ANI-37) – darum liegt jede Szene in einer Fabrik, und es gibt jede zweimal (a und b): Folgen zwei Aufstiege
dicht aufeinander, löst die eine die andere ab."""
import math

from PIL import Image

from .anzeigen import ICON, at, awake, cut, filled, label, own, picture, read, rest, some, space
from .common import MOD

GUI = "textures/kaw/gui/szene"
#: Ein Punkt der Oberfläche von Java in Punkten von hier. Am Fernseher einer Konsole hat sie 960 × 540 (in Java 480 × 270), sonst ist sie kaum größer als dort: Darum gibt es, was
#: aus vielen Zeilen besteht, zweimal, und core/screen.js (`large`) nimmt die Fassung, die passt
UNITS, SMALL = {False: 1.7, True: 1.0}, "_klein"
#: Schriftgrößen: groß -> klein (die kleinen wie in Java)
FONTS = {3.4: 2.0, 3.1: 1.8, 2.9: 1.7, 2.4: 1.4, 1.6: 1.0, 1.4: 0.85}
WHITE, GOLD, PALE, INK, DIM = (255, 255, 255), (242, 193, 78), (255, 231, 160), (237, 227, 200), (201, 192, 220)
#: Der Held steigt auf oder steht wieder auf: Sekunden · davon verblassend (dieselben Zeiten in hero/level.js und hero/strikes.js) · Maßstab des Abzeichens · seine Lage
#: (Anteil der Höhe, von der Bühne aus; klein rückt höher, was viele Zeilen hat: Sie liefen sonst in die Herzen) · Ringe (von, bis, Größe, Farbe) · Funken · öffnen sich Talente? · volles
#: Hundert?
RISES = {
    "aufstieg": (3.4, 0.7, 1.4, ("5%", "3%"), ((0.06, 0.95, 300, GOLD),), 22, False, False),
    "aufstieg_offen": (4.6, 0.7, 1.4, ("5%", "-5%"), ((0.06, 0.95, 300, GOLD),), 22, True, False),
    "aufstieg_gross": (4.6, 0.7, 1.6, ("5%", "-7%"), ((0.06, 0.95, 300, GOLD), (0.4, 1.45, 420, WHITE), (0.75, 1.9, 360, GOLD)), 34, True, True),
    "unsterblich": (4.4, 0.9, 1.5, ("1%", "1%"), ((0.04, 1.0, 540, WHITE), (0.3, 1.4, 460, (255, 226, 122)), (0.6, 1.85, 400, (168, 228, 255))), 30, False, False)}
#: Die Lichtfunken der Unsterblichkeit
MOTES = ((255, 233, 166), WHITE, (168, 228, 255), (255, 184, 232), (255, 210, 122))
#: Ein Totem hält den Tod auf: Sekunde -> wie breit man es sieht (0: von der Kante); dieselbe Drehung wie beim Totem von Minecraft, nur die allerersten Runden fehlen
TURNS = ((0, 1), (0.04, 0), (0.08, 1), (0.11, 0), (0.14, 1), (0.18, 0), (0.23, 1), (0.31, 0), (0.4, 0.85), (0.5, 0.98), (0.7, 1), (1.4, 1), (1.6, 0.95), (1.74, 0), (1.81, 1), (1.85, 0), (1.89, 1),
         (1.93, 0), (1.97, 1), (2, 1))
#: Bühnen des Schöpfers: Name -> (Licht, Tinte, Sekunden: hell werden, hell bleiben, klären; wann der Name fort ist). Dieselben Zeiten wie in boss/welten/schrolli.js
STAGES = {"firmament": ((255, 253, 244), (58, 42, 106), (0.6, 1.2, 0.9), 1.8), "sun_heart": ((255, 241, 210), (138, 48, 8), (0.8, 1.4, 1.2), 3.0)}
#: Tor -> (dunkle Wolken, helle Wolken, Rand, Sekunden bis zur vollen Stärke); dieselbe Reihenfolge wie GATES in scripts/core/screen.js
GATES = {"fae": ((168, 74, 178), (255, 186, 150), (255, 190, 220), 2.0), "tide": ((12, 66, 112), (64, 190, 178), (10, 60, 110), 1.5), "shadow": ((44, 18, 84), (150, 92, 226), (22, 8, 48), 1.5),
         "void": ((26, 14, 74), (126, 104, 255), (10, 4, 36), 1.0), "abyss": ((92, 14, 10), (255, 112, 44), (44, 4, 4), 1.0)}


# ------------------------------------------------------------------------------------------------------------ Bilder
def painted(side: int, light) -> Image.Image:
    """Ein weißes Bild, dessen Deckkraft `light(Abstand 0–1, Winkel)` bestimmt; die Farbe gibt das Steuerelement."""
    image, middle = Image.new("RGBA", (side, side)), side / 2
    for y in range(side):
        for x in range(side):
            dx, dy = x + 0.5 - middle, y + 0.5 - middle
            image.putpixel((x, y), (255, 255, 255, round(255 * max(0.0, min(1.0, light(math.hypot(dx, dy) / middle, math.atan2(dy, dx)))))))
    return image


def clouds(seed: int) -> Image.Image:
    """Weiche Schwaden, weiß mit wechselnder Deckkraft (gestreckt über den ganzen Bildschirm)."""
    image, waves = Image.new("RGBA", (96, 54)), [(1.3 + (i * 7 + seed * 5) % 4 * 0.8, 0.9 + (i * 5 + seed * 3) % 5 * 0.6, 1.7 * i + 2.3 * seed) for i in range(5)]
    for x in range(96):
        for y in range(54):
            u, v = x / 96 * 2 * math.pi, y / 54 * 2 * math.pi
            bend = u + 0.7 * math.sin(1.5 * v + seed), v + 0.7 * math.sin(1.2 * u + 2 * seed)
            deep = sum(math.sin(a * bend[0] * (1 if i % 2 else -1) + b * bend[1] + c) for i, (a, b, c) in enumerate(waves)) / len(waves)
            image.putpixel((x, y), (255, 255, 255, round(255 * max(0.0, min(1.0, 0.5 + 1.1 * deep)) ** 1.3)))
    return image


def border() -> Image.Image:
    image = Image.new("RGBA", (64, 36))
    for x in range(64):
        for y in range(36):
            far = math.hypot((x - 31.5) / 34, (y - 17.5) / 19)
            image.putpixel((x, y), (255, 255, 255, round(255 * max(0.0, min(1.0, (far - 0.35) / 0.8)) ** 1.6)))
    return image


def from_dark(image: Image.Image, spread: int = 1, turn: float = 0) -> Image.Image:
    """Java legt seine Lichter auf das, was dahinter ist (schwarz gemalt heißt unsichtbar); hier wird aus der Helligkeit die Deckkraft. `turn`: um so viele Grad gedreht."""
    image = image.convert("RGBA").resize((image.width * spread, image.height * spread), Image.BILINEAR if spread > 1 else Image.NEAREST).rotate(turn, Image.BILINEAR)
    out = Image.new("RGBA", image.size, (255, 255, 255, 0))
    out.putalpha(Image.merge("RGB", image.split()[:3]).convert("L"))
    return out


def pictures() -> dict:
    return {"licht": painted(64, lambda r, a: max(0.0, 1 - r) ** 2), "ring": painted(128, lambda r, a: math.exp(-(((r - 0.88) / 0.035) ** 2)) + 0.35 * math.exp(-(((r - 0.8) / 0.1) ** 2))),
            "wolken_a": clouds(1), "wolken_b": clouds(4), "rand": border(), "funke": painted(12, lambda r, a: max(0.0, 1 - r) ** 1.2 + max(0.0, 1 - 6 * abs(math.sin(a) * math.cos(a)) - 0.2 * r))}


# ------------------------------------------------------------------------------------------------------------ Bewegungen
def ornaments() -> dict:
    """Neben dem Namen einer Bühne: eine Linie, die nach außen verblasst, und eine kleine Raute."""
    line, lozenge = Image.new("RGBA", (64, 1)), Image.new("RGBA", (5, 5))
    for x in range(64):
        line.putpixel((x, 0), (255, 255, 255, round(255 * (1 - x / 64))))
    for x in range(5):
        for y in range(5):
            if abs(x - 2) + abs(y - 2) < 4:
                lozenge.putpixel((x, y), (255, 255, 255, 255))
    return {"strich_rechts": line, "strich_links": line.transpose(Image.Transpose.FLIP_LEFT_RIGHT), "raute": lozenge}


def move(kind: str, start, end, seconds: float, easing="linear", then=None) -> dict:
    return {"anim_type": kind, "from": start, "to": end, "duration": seconds, "easing": easing, **({"next": f"@kaw_szenen.{then}"} if then else {})}


def tone(color) -> list:
    return [round(c / 255, 3) for c in color]


def chain(name: str, moves: dict):
    """`anim(was, *schritte)`: eine Kette von Bewegungen, jede ruft die nächste; `around`: Schritt, zu dem die letzte zurückkehrt."""
    def anim(what: str, *steps, around=None) -> str:
        for i, step in enumerate(steps):
            after = i + 1 if i + 1 < len(steps) else around
            moves[f"{name}_{what}_{i}"] = move(*step, then=None if after is None else f"{name}_{what}_{after}")
        return f"@kaw_szenen.{name}_{what}_0"
    return anim


def gate(name: str, moves: dict) -> dict:
    """Wer in einem Tor steht: Schwaden ziehen gegeneinander, vom Rand kommt Farbe, Funken glimmen – immer dichter, bis es ihn hinüberträgt."""
    dark, light, edge, seconds = GATES[name]
    anim, parts = chain(name, moves), []
    for turn, color, much, layer in (("a", dark, 0.66, 1), ("b", light, 0.5, 2)):
        far = [["-9%", "-6%"], ["9%", "6%"]] if turn == "a" else [["8%", "-7%"], ["-8%", "7%"]]
        parts.append({f"wolken_{turn}": picture(f"{GUI}/wolken_{turn}", ["122%", "122%"], layer, bilinear=True, color=tone(color), alpha=anim(turn, ("alpha", 0.0, much, seconds, "in_quad")),
                                                anims=[anim(f"zug_{turn}", ("offset", far[0], far[1], 3.1, "in_out_sine"), ("offset", far[1], far[0], 3.1, "in_out_sine"), around=0)])})
    parts.append({"rand": picture(f"{GUI}/rand", ["100%", "100%"], 3, bilinear=True, color=tone(edge), alpha=anim("rand", ("alpha", 0.0, 0.85, 0.7 * seconds, "out_quad")))})
    for i in range(10):
        wait, size = 0.1 + 0.17 * (i * 3 % 10), 6 + 3 * (i % 3)
        glow = anim(f"glimmen_{i}", ("alpha", 0.0, 0.0, round(wait, 2)), ("alpha", 0.0, 0.9, 0.3, "out_quad"), ("alpha", 0.9, 0.0, 0.5, "in_quad"), around=1)
        parts.append({f"funke_{i}": picture(f"{GUI}/funke", [size, size], 4, color=tone([(c + 255) // 2 for c in light]), alpha=glow, **at("center", f"{(i * 37 % 90) - 45}%", f"{(i * 53 % 84) - 42}%"))})
    return {"type": "panel", "size": ["100%", "100%"], "controls": parts}


def stone() -> dict:
    """Der Stein: EIN Bild, das vom Rand her enger wird (Größe und Deckkraft hängen an der Zahl, `s0450`: so viel Stein, in Tausendsteln); ganz zu Stein liegt Grau über allem."""
    grow = picture(f"{GUI}/stein", ["100%", "100%"], 1, bilinear=True, alpha="#alpha", property_bag={"#stein": 0, "#fehlt": 1, "#weit": 0, "#blass": 1, "#alpha": 0}, bindings=[
        read("stein", f"(.001 * {cut(1, 5)})", "#stein"), own("(1 - #stein)", "#fehlt"), own("(.95 * #fehlt)", "#weit"), own("(1 + #weit)", "#size_binding_x"), own("(1 + #weit)", "#size_binding_y"),
        own("(.7 * #fehlt)", "#blass"), own("(1 - #blass)", "#alpha")])
    grey = picture(f"{GUI}/weiss", ["100%", "100%"], 2, color=tone((128, 126, 118)), alpha=0.31, visible=False, bindings=[read("stein", f"(999 < {cut(1, 5)})", "#visible")])
    return {"type": "panel", "visible": False, "size": ["100%", "100%"], "bindings": [read("stein", some(1, 5), "#visible")], "controls": [{"schicht": grow}, {"grau": grey}]}


def word(box: str, number: int, scale: float, layer: int, color, alpha, **more) -> dict:
    """Die Zeile `number` eines Fachs in eigener Größe (wie `line` in anzeigen.py), hier aber mit eigener Deckkraft. Unten fehlt ein Streifen: Ein Zeichen in der nächsten
    Zeile (das Schloss vor dem Ziel) ragt über seine Zeile hinaus."""
    high = 10 * scale
    return {"type": "panel", "clips_children": True, "size": ["100%", round(9.2 * scale, 1)], "layer": layer, "controls": [
        {"text": label(box, "#p", scale, layer=1, size=["100%", "default"], color=tone(color), alpha=alpha, **at("top_middle", 0, -number * high - (0.75 * scale if number else 0)))}], **more}


def risen(box: str, number: int, scale: float, color, anim, seen, when) -> dict:
    """Dieselbe, und sie gleitet dabei von unten an ihren Platz. `when`: (Name, ab Sekunde, Dauer, so weit)."""
    what, start, long, far = when
    return {"type": "panel", "size": ["100%", 10 * scale], "controls": [
        {"zeile": word(box, number, scale, 1, color, seen(what, 1.0, start, long), anchor_from="top_middle", anchor_to="top_middle",
                       anims=[anim(f"{what}_gleitet", ("offset", [0, far], [0, far], start), ("offset", [0, far], [0, 0], long, "out_cubic"))])}]}


def rise(name: str, moves: dict) -> dict:
    """Der Held steigt auf – oder steht wieder auf. Maße, Zeiten und Farben wie in Java; alles liegt um das Abzeichen herum."""
    small = name.endswith(SMALL)
    seconds, out, base, low, rings, sparks, talents, great = RISES[name.removesuffix(SMALL)]
    anim, end, again, unit = chain(name, moves), seconds - out, name.startswith("unsterblich"), UNITS[small]
    px, both = lambda gui: round(gui * unit), lambda gui: [round(gui * unit)] * 2                                              # noqa: E731
    font, fit = lambda big: FONTS[big] if small else big, lambda big: max(1, round(big * unit / UNITS[False]))                 # noqa: E731
    light = lambda sprite, size, layer, color, **more: picture(f"{GUI}/{sprite}", size, layer, bilinear=True, color=tone(color), **more)  # noqa: E731

    def seen(what: str, much: float, start: float, long: float, easing="out_cubic") -> str:
        """Kommt, bleibt und vergeht mit dem Ganzen."""
        return anim(what, *([("alpha", 0.0, 0.0, start)] if start else []), ("alpha", 0.0, much, long, easing), ("alpha", much, much, round(end - start - long, 2)), ("alpha", much, 0.0, out))

    parts = []
    if again:                                                        # gleißendes Licht, das in Warm übergeht; von unten und von den Seiten schimmert es weiter
        middle = "24%"
        parts += [{"weiss": picture(f"{GUI}/weiss", ["100%", "100%"], 7, color=tone((255, 246, 220)), offset=[0, middle], alpha=anim("weiss", ("alpha", 0.84, 0.0, 1.1, "out_cubic")))},
                  {"warm": light("licht", ["160%", "110%"], 1, (255, 200, 112), offset=[0, "77%"], alpha=seen("warm", 0.5, 0, 0.25))},
                  *({f"seite_{side}": light("licht", ["34%", "140%"], 1, color, offset=[x, middle], alpha=seen(f"seite_{side}", 0.3, 0, 0.25))}
                    for side, x, color in (("links", "-50%", (168, 228, 255)), ("rechts", "50%", (255, 184, 232))))]
    else:
        parts.append({"blitz": light("licht", both(120), 1, GOLD, anims=[anim("blitz", ("size", both(120), both(340), 0.4, "out_cubic"))], alpha=anim("blitz_hell", ("alpha", 0.85, 0.0, 0.4)))})
    for i, (first, last, size, color) in enumerate(rings):
        parts.append({f"welle_{i}": light("ring", both(30), 2, color, anims=[anim(f"welle_{i}", ("size", both(30), both(30), first), ("size", both(30), both(30 + size), round(last - first, 2), "out_cubic"))],
                                          alpha=anim(f"welle_hell_{i}", ("alpha", 0.0, 0.0, first), ("alpha", 0.9, 0.0, round(last - first, 2), "out_quad")))})
    # das Abzeichen: Schein und Strahlen dahinter (zwei Sterne, die einander ablösen: Es schimmert, als drehten sie sich), darin die Stufe; am Ende hebt es sich
    start, wide = 0.12 if again else 0.05, 48 * base
    crest = [{"schein": light("licht", both(70 * base), 1, (255, 236, 176) if again else GOLD, alpha=seen("schein", 0.5, start, 0.3))}]
    for turn, first in (("a", 0.6), ("b", 0.2)):
        beats = int((end - start - 0.25) / 0.32)
        steps = [("alpha", 0.0, 0.0, start), ("alpha", 0.0, first, 0.25, "out_quad")]
        for i in range(beats):
            steps.append(("alpha", steps[-1][2], round(0.8 - steps[-1][2], 2), round((end - start - 0.25) / beats, 3), "in_out_sine"))
        crest.append({f"strahlen_{turn}": light(f"strahlen_{turn}", both((190 if again else 92) * base), 2, (255, 246, 220) if again else PALE,
                                                alpha=anim(f"strahl_{turn}", *steps, ("alpha", steps[-1][2], 0.0, out)))})
    crest += [{"bild": picture(f"{GUI}/abzeichen", both(wide), 3, anims=[anim("gross", ("size", both(wide / 4), both(wide / 4), start), ("size", both(wide / 4), both(wide), 0.6, "out_back"))],
                               alpha=seen("abzeichen", 1.0, start, 0.2, "linear"))},
              {"zahl": word("stufe", 0, font(2.4 if great or again else 2.9), 4, PALE, seen("zahl", 1.0, 0.35, 0.3, "linear"), offset=[1, round(base * unit + 1)])},
              {"funkelt": light("licht", both(90 * base), 5, WHITE, alpha=anim("funkelt", ("alpha", 0.0, 0.0, 1.0), ("alpha", 0.5, 0.0, 0.45)))}]
    parts.append({"abzeichen": {"type": "panel", "size": both(wide), "layer": 3, "anims": [anim("hebt", ("offset", [0, 0], [0, 0], end), ("offset", [0, 0], [0, -px(12)], out))], "controls": crest}})
    for i in range(sparks):
        size, color = px(5 + 8 * (i * 3 % 4) / 3), WHITE if i % 3 == 0 else GOLD
        if again:                                                    # Lichtfunken steigen vom unteren Rand auf, über die ganze Breite
            life, wait, x = 1.5 + 1.5 * (i * 7 % 11) / 10, round(0.05 + 1.65 * (i * 5 % 13) / 12, 2), round(100 * (i + 0.5) / sparks - 50 + 1.5 * (i * 5 % 3 - 1), 1)
            size, color = px(5 + 8 * (i * 5 % 7) / 6), MOTES[i % 5]
            way = [f"{x}%", "78%"], [f"{x + 1.5 * (i % 3 - 1):.1f}%", f"{78 - ((45 + 115 * (i * 3 % 8) / 7) * life + 18 * life * life) / 2.7:.0f}%"]
            shine = ("alpha", 0.0, 0.9, round(life * 0.4, 2), "out_sine"), ("alpha", 0.9, 0.0, round(life * 0.6, 2), "in_sine")
        else:
            a, speed, life, wait = 2 * math.pi * (i + 0.5 * (i % 3)) / sparks, 55 + (150 if great else 110) * (i * 7 % 5) / 4, 0.8 + 1.1 * (i * 5 % 7) / 6, 0.12
            far = speed / 1.2 * (1 - math.exp(-2.4 * life))
            way = [0, 0], [px(far * math.cos(a)), px(far * math.sin(a) + 38 * life * life)]
            shine = (("alpha", 1.0, 0.0, round(life, 2)),)
        parts.append({f"funke_{i}": light("stern", [size, size], 9, color, anims=[anim(f"flug_{i}", ("offset", way[0], way[0], wait), ("offset", *way, round(life, 2), "linear" if again else "out_quad"))],
                                          alpha=anim(f"funke_{i}", ("alpha", 0.0, 0.0, wait), *shine))})
    # darunter Zeile um Zeile, auf einem weichen Schatten
    lines = [{"titel": risen("stufe", 1, font(3.1 if again else 3.4), (255, 246, 220) if again else PALE, anim, seen, ("titel", 0.5 if again else 0.45, 0.4, fit(14)))}, {"luft_1": space(4 if again else 6)}]
    points = risen("stufe", 2, font(1.6), INK, anim, seen, ("punkte", 0.95 if again else 0.8, 0.4, fit(8)))
    if great:                                                        # ein goldenes Band
        points["controls"] = [{"schein": light("licht", [fit(640), fit(44)], 0, GOLD, alpha=seen("band", 0.6, 0.8, 0.4))},
                              *({f"strich_{i}": light("licht", [fit(700), fit(5)], 0, GOLD, offset=[0, y], alpha=seen(f"strich_{i}", 0.9, 0.8, 0.4))} for i, y in enumerate((-fit(15), fit(15))))] + points["controls"]
    lines.append({"punkte": points})
    if talents:                                                      # was sich im Talentbaum öffnet: Bild und Name; was leer ist, nimmt keinen Platz weg
        cell = lambda i: read("offen", cut(ICON * i, ICON * (i + 1)), "#roh")  # noqa: E731
        side, high = (13, 16) if small else (18, 22)
        images = [{f"bild_{i}": {"type": "panel", "visible": False, "size": [side, high], "bindings": [cell(i), own("(not ((#roh - '.') = ''))", "#visible")], "controls": [
            {"bild": picture("#texture", [side, side], 1, property_bag={"#texture": f"{GUI}/leer"}, alpha=seen(f"bild_{i}", 1.0, 1.25, 0.45), bindings=[cell(i), own("(#roh - '.')", "#texture")])}]}} for i in range(3)]
        names = label("offen", rest(3 * ICON), font(1.6), layer=1, size=["default", "default"], text_alignment="left", line_padding=6, alpha=seen("namen", 1.0, 1.25, 0.45), **at("top_left", 0, 3))
        rows = {"type": "stack_panel", "orientation": "horizontal", "size": ["100%c", "100%cm"], **at("top_middle"), "controls": [
            {"bilder": {"type": "stack_panel", "orientation": "vertical", "size": [side, "100%c"], "controls": images}}, {"luft": {"type": "panel", "size": [fit(8), 1]}},
            {"namen": {"type": "panel", "size": ["100%c", "100%c"], "controls": [{"text": names}]}}]}
        lines += [{"luft_2": space(6)}, {"offen": {"type": "panel", "visible": False, "size": ["100%", "100%cm"], "bindings": [filled("offen")], "controls": [{"reihen": rows}]}}]
    if not again:
        lines += [{"luft_3": space(6)}, {"ziel": risen("stufe", 3, font(1.4), DIM, anim, seen, ("ziel", 1.9, 0.45, fit(8)))}]
    parts.append({"worte": {"type": "panel", "size": ["100%", "100%cm"], "layer": 10, "anchor_from": "center", "anchor_to": "top_middle", "offset": [0, px(24 * base + (10 if again else 12))], "controls": [
        {"schatten": picture(f"{GUI}/schatten", [px(340), f"100%sm + {px(46)}px"], 0, bilinear=True, alpha=seen("schatten", 0.3 if again else 0.62, 0.35, 0.45))},
        {"zeilen": {"type": "stack_panel", "orientation": "vertical", "size": ["100%", "100%c"], "layer": 1, "controls": lines}}]}})
    return {"type": "panel", "size": ["100%", "100%"], "offset": [0, low[small]], "controls": parts}


def relic(moves: dict) -> dict:
    """Ein Totem hält den Tod auf: Sein Bild (kaw:relikt) wirbelt ins Bild, steht groß in der Mitte und wirbelt wieder fort. Weg und Größe rechnet Minecraft genauso
    (displayItemActivation: 50 bis 225 Punkte bei 270 Punkten Höhe, zwei Sekunden), darum hier in Teilen der Bildschirmhöhe."""
    anim, wave = chain("relikt", moves), lambda f: math.pi * (10.25 * f ** 5 - 24.95 * f ** 4 + 25.5 * f ** 3 - 13.8 * f ** 2 + 4 * f)  # noqa: E731
    big = lambda t: (50 + 175 * math.sin(wave(t / 2))) / 2.7  # noqa: E731
    sizes = [(t, [f"{max(1.5, big(t) * wide):.1f}%", f"{big(t):.1f}%"]) for t, wide in TURNS]
    places = [(t, [f"{15 * abs(math.sin(2 * wave(t / 2))):.1f}%", f"{-11 * abs(math.sin(2 * wave(t / 2))):.1f}%"]) for t in (0, 0.05, 0.1, 0.2, 0.3, 0.4, 0.5, 0.7, 1, 1.3, 1.5, 1.6, 1.7, 1.8, 1.9, 2)]
    way = lambda kind, spots: [(kind, a, b, round(end - start, 3)) for (start, a), (end, b) in zip(spots, spots[1:])]  # noqa: E731
    return {"type": "panel", "size": ["100%", "100%"], "offset": [0, "25%"], "layer": 34, "controls": [{"flug": {"type": "panel", "size": ["100%y", "100%"], "anims": [anim("flug", *way("offset", places))], "controls": [
        {"bild": picture("#texture", sizes[0][1], 1, visible=False, property_bag={"#texture": f"{GUI}/leer"}, anims=[anim("dreht", *way("size", sizes))],
                         bindings=[read("relikt", "('textures/kaw/item/' + #p)", "#texture"), filled("relikt")])}]}}]}


def stage(name: str, moves: dict) -> dict:
    """Der Hof wechselt: Licht hüllt alles ein (in ihm entsteht die neue Bühne), und wenn es am hellsten ist, steht darin ihr Name; dann klärt es sich."""
    light, ink, (rise, hold, fall), gone = STAGES[name]
    anim, key = chain(name, moves), f"arena.{MOD}.creation.{name}"
    seen = lambda what, much: anim(what, ("alpha", 0.0, 0.0, round(rise - 0.2, 2)), ("alpha", 0.0, much, 0.4, "out_quad"), ("alpha", much, much, round(gone - rise - 0.6, 2)),  # noqa: E731
                                   ("alpha", much, 0.0, 0.4, "in_quad"))
    word = lambda what, text, scale, much, **more: {"type": "label", "text": text, "color": tone(ink), "shadow": False, "font_scale_factor": scale, "text_alignment": "center",  # noqa: E731
                                                    "size": ["default", "default"], "layer": 2, "alpha": seen(what, much), **more}
    beside = lambda side: {"type": "panel", "size": [120, "100%"], "controls": [{"linie": picture(f"{GUI}/strich_{side}", ["100%", 1], 2, color=tone(ink), alpha=seen(f"linie_{side}", 0.8))}]}  # noqa: E731
    lozenge = lambda side: {"type": "panel", "size": [17, "100%"], "controls": [{"bild": picture(f"{GUI}/raute", [5, 5], 2, color=tone(ink), alpha=seen(f"raute_{side}", 1.0))}]}  # noqa: E731
    title = {"type": "stack_panel", "orientation": "horizontal", "size": ["100%c", 26], **at("center", 0, "-8% + 12px"), "controls": [
        {"links": beside("links")}, {"raute_links": lozenge("links")},
        {"feld": {"type": "panel", "size": ["100%c", "100%"], "controls": [{"name": word("name", key, 2.6, 1.0)}]}},
        {"raute_rechts": lozenge("rechts")}, {"rechts": beside("rechts")}]}
    # (die Bühne liegt um ein Viertel nach oben versetzt, dieses Licht füllt den ganzen Bildschirm)
    return {"type": "panel", "size": ["100%", "100%"], "offset": [0, "25%"], "layer": 30, "controls": [
        {"licht": picture(f"{GUI}/weiss", ["100%", "100%"], 1, color=tone(light), alpha=anim("licht", ("alpha", 0.0, 1.0, rise, "in_out_sine"), ("alpha", 1.0, 1.0, hold), ("alpha", 1.0, 0.0, fall, "in_out_sine")))},
        {"titel": title}, {"beiname": word("beiname", f"{key}.subtitle", 1.1, 0.85, **at("center", 0, "-8% + 35px"))}]}


#: Das Zeichen jeder Szene ist ihr Platz hier (ab 1, nach der 9 kommt A); dieselbe Reihenfolge wie SCENES in scripts/core/screen.js, anzeigen.py vergleicht beide
ORDER = ["aufstieg", "unsterblich", "firmament", "sun_heart", "aufstieg_offen", "aufstieg_gross", "relikt", *(f"{name}{SMALL}" for name in RISES)]


def screen() -> dict:
    moves, scenes = {}, {}
    for name in ORDER:
        scenes[name] = rise(name, moves) if name.removesuffix(SMALL) in RISES else stage(name, moves) if name in STAGES else relic(moves)
    factories = []
    for turn, first in (("a", 1), ("b", 3)):
        for n, name in enumerate(ORDER, 1):
            factories.append({f"{name}_{turn}": {
                "type": "collection_panel", "size": ["100%", "100%"], "factory": {"name": f"kaw_{name}_{turn}", "control_name": f"kaw_szenen.{name}"},
                "property_bag": {"#collection_length": 0}, "bindings": [read("szene", cut(first, first + 1), "#n"),
                                                                 {**own(f"(1 * (#n = {n if n < 10 else repr(f'{n:X}')}))", "#collection_length"), "binding_condition": "none"}]}})
    below = [{"stein": stone()}]
    for n, name in enumerate(GATES, 1):
        scenes[f"tor_{name}"] = gate(name, moves)
        below.append({f"tor_{name}_da": {"type": "collection_panel", "size": ["100%", "100%"], "factory": {"name": f"kaw_tor_{name}", "control_name": f"kaw_szenen.tor_{name}"},
                                         "property_bag": {"#collection_length": 0}, "bindings": [read("tor", cut(1, 2), "#n"), {**own(f"(1 * (#n = {n}))", "#collection_length"), "binding_condition": "always"}]}})
    return {"namespace": "kaw_szenen", **moves, **{name: awake(one) for name, one in scenes.items()}, "buehne": {"type": "panel", "size": ["100%", "100%"], "layer": 20, "offset": [0, "-25%"], "controls": factories},
            "tiefe": {"type": "panel", "size": ["100%", "100%"], "layer": -22, "controls": below}}


def run(ctx) -> None:
    java = lambda path: Image.open(ctx.source(f"assets/{MOD}/textures/{path}.png")).convert("RGBA")  # noqa: E731
    rays, gui = java("gui/sprites/hero/rays"), "gui/sprites/hero"
    own_ones = {"stein": java("misc/stone_gaze"), "weiss": Image.new("RGBA", (4, 4), (255, 255, 255, 255)), "leer": Image.new("RGBA", (4, 4)), "abzeichen": java(f"{gui}/emblem/knight"),
                "schatten": java(f"{gui}/shade"), "stern": from_dark(java(f"{gui}/sparkle")), "strahlen_a": from_dark(rays, 2), "strahlen_b": from_dark(rays, 2, 9)}
    for name, image in {**pictures(), **ornaments(), **own_ones}.items():
        file = ctx.rp / f"{GUI}/{name}.png"
        ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        image.save(file)
    for name in STAGES:
        for part in ("", ".subtitle"):
            ctx.text_from(f"arena.{MOD}.creation.{name}{part}", f"arena.{MOD}.creation.{name}{part}")
    ctx.write("rp", "ui/kaw_szenen.json", screen())
