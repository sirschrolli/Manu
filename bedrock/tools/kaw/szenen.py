"""Szenen auf dem Bildschirm: der Aufstieg des Helden (HeroLevelUpOverlay in Java) und das Licht der Unsterblichkeit (ImmortalOverlay). Hinter dem großen Titel
blitzt es, ein Ring läuft nach außen, Strahlen schimmern, das Abzeichen mit der neuen Stufe springt herein, Funken stieben davon. Und wenn im Kampf gegen den
Schöpfer der Hof wechselt (`stage`, CreatorClient in Java): gleißendes Licht über allem, darin der Name der neuen Bühne.

Ganz unten (`depth`) liegt, was zwischen Auge und Welt kommt: der Schimmer dessen, der in einem Tor steht (FaePortalOverlay, TideGateOverlay; Schattentor und Risse
haben hier auch einen), und der Stein, der unter dem Blick des Basilisken vom Rand her wächst (BasiliskClient).

Alles bewegt das Gerät selbst; der Server sagt nur an, dass es losgeht (`scene` in scripts/core/screen.js, Feld „kaw:szene“: a1b0). Eine Bewegung beginnt nur dann
von vorn, wenn ihr Steuerelement neu entsteht (gemessen, ANI-37) – darum liegt jede Szene in einer Fabrik, und es gibt jede zweimal (a und b): Folgen zwei Aufstiege
dicht aufeinander, löst die eine die andere ab. Käme die Fabrik auf einem Gerät nicht in Gang, fehlte nur der Schmuck: Der Titel steht für sich."""
import math

from PIL import Image

from .anzeigen import at, awake, cut, label, own, picture, read, some
from .common import MOD

GUI = "textures/kaw/gui/szene"
#: Name -> (Farbe des Lichts, Farbe der Strahlen, steigen die Funken auf?)
SCENES = {"aufstieg": ((255, 224, 150), (255, 206, 104), False), "unsterblich": ((255, 250, 226), (255, 236, 176), True)}
SPARKS = 14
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


def pictures() -> dict:
    fade = lambda r: max(0.0, 1 - r) ** 1.5  # noqa: E731
    rays = lambda turn, n: lambda r, a: fade(r) * max(0.0, math.cos((a + turn) * n / 2)) ** 9 * (0.55 + 0.45 * math.cos((a + turn) * n)) * min(1.0, r * 5) * 1.9  # noqa: E731
    return {"licht": painted(64, lambda r, a: max(0.0, 1 - r) ** 2), "ring": painted(128, lambda r, a: math.exp(-(((r - 0.88) / 0.035) ** 2)) + 0.35 * math.exp(-(((r - 0.8) / 0.1) ** 2))),
            "wolken_a": clouds(1), "wolken_b": clouds(4), "rand": border(), "strahlen_a": painted(128, rays(0, 12)), "strahlen_b": painted(128, rays(math.pi / 12, 12)), "funke": painted(12, lambda r, a: max(0.0, 1 - r) ** 1.2 + max(0.0, 1 - 6 * abs(math.sin(a) * math.cos(a)) - 0.2 * r))}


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


def scene(name: str, moves: dict) -> dict:
    """Baut eine Szene; ihre Bewegungen kommen in `moves`."""
    light, warm, rising = SCENES[name]
    anim = chain(name, moves)

    big = 1.25 if rising else 1
    parts = [
        {"blitz": picture(f"{GUI}/licht", ["170%", "170%"], 1, bilinear=True, color=tone(light), alpha=anim("blitz", ("alpha", 0.75 if rising else 0.5, 0.0, 1.1 if rising else 0.6, "out_quad")))},
        {"welle": picture(f"{GUI}/ring", [20, 20], 2, bilinear=True, color=tone(light), anims=[anim("welle", ("size", [20, 20], [round(420 * big)] * 2, 0.9, "out_cubic"))],
                          alpha=anim("welle_hell", ("alpha", 0.95, 0.0, 0.9, "in_quad")))},
        {"welle_2": picture(f"{GUI}/ring", [10, 10], 2, bilinear=True, color=tone(warm), anims=[anim("nach", ("size", [10, 10], [10, 10], 0.22), ("size", [10, 10], [round(300 * big)] * 2, 0.9, "out_cubic"))],
                            alpha=anim("nach_hell", ("alpha", 0.0, 0.0, 0.22), ("alpha", 0.7, 0.0, 0.9, "in_quad")))}]
    for turn, first in (("a", 0.6), ("b", 0.1)):                    # zwei Sterne, die einander ablösen: Es schimmert, als drehten sie sich
        steps = [("alpha", 0.0, first, 0.25, "out_quad")]
        for _ in range(3):
            steps += [("alpha", first, 0.7 - first, 0.32, "in_out_sine"), ("alpha", 0.7 - first, first, 0.32, "in_out_sine")]
        steps.append(("alpha", first, 0.0, 0.45, "in_quad"))
        parts.append({f"strahlen_{turn}": picture(f"{GUI}/strahlen_{turn}", [round(230 * big)] * 2, 3, bilinear=True, color=tone(warm), alpha=anim(f"strahl_{turn}", *steps))})
    for i in range(SPARKS):
        a = 2 * math.pi * (i + 0.5 * (i % 3)) / SPARKS
        far = (70 + 37 * (i * 7 % 5) / 4) * big
        if rising:                                                   # Lichtfunken steigen vom unteren Rand auf
            x = round((i - (SPARKS - 1) / 2) * 34 + 9 * (i * 5 % 3 - 1))
            start, end = [x, 230], [x + 8 * (i % 3 - 1), 230 - 160 - 22 * (i * 3 % 5)]
        else:
            start, end = [0, 0], [round(far * math.cos(a)), round(far * math.sin(a) + 12)]
        wait, stay = round(0.03 * (i * 5 % 7), 2), round((1.7 if rising else 0.95) + 0.08 * (i % 4), 2)
        size = 8 + 3 * (i % 3)
        parts.append({f"funke_{i}": picture(f"{GUI}/funke", [size, size], 4, color=tone(light), anims=[anim(f"flug_{i}", ("offset", start, start, max(0.01, wait)), ("offset", start, end, stay, "out_cubic"))],
                                            alpha=anim(f"funke_{i}", ("alpha", 0.0, 0.0, max(0.01, wait)), ("alpha", 1.0, 0.0, stay, "in_quad")))})
    pop = anim("abzeichen", ("size", [2, 2], [58, 58], 0.28, "out_quad"), ("size", [58, 58], [44, 44], 0.16, "in_out_sine"), ("size", [44, 44], [48, 48], 0.12, "in_out_sine"))
    parts.append({"abzeichen": {"type": "panel", "size": [48, 48], "layer": 6, "anims": [pop], "controls": [
        {"ring": picture("textures/kaw/gui/hero/hud/medaille", ["100%", "100%"], 0)},
        {"zahl": label("held", f"('§l§6' + {cut(2, 5)})", 1.5, layer=1, size=[48, 15], **at("center", 0.75, 1.5)) if name == "aufstieg" else
         picture("textures/kaw/gui/hero/hud/reihe_herz", [21, 21], 1, **at("center", 0, 1))}]}})
    return {"type": "panel", "size": ["100%", "100%"], "controls": parts}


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


def screen() -> dict:
    moves, scenes = {}, {}
    for name in SCENES:
        scenes[name] = scene(name, moves)
    for name in STAGES:
        scenes[name] = stage(name, moves)
    factories = []
    for turn, first in (("a", 1), ("b", 3)):
        for n, name in enumerate([*SCENES, *STAGES], 1):
            factories.append({f"{name}_{turn}": {
                "type": "collection_panel", "size": ["100%", "100%"], "factory": {"name": f"kaw_{name}_{turn}", "control_name": f"kaw_szenen.{name}"},
                "property_bag": {"#collection_length": 0}, "bindings": [read("szene", cut(first, first + 1), "#n"), {**own(f"(1 * (#n = {n}))", "#collection_length"), "binding_condition": "none"}]}})
    below = [{"stein": stone()}]
    for n, name in enumerate(GATES, 1):
        scenes[f"tor_{name}"] = gate(name, moves)
        below.append({f"tor_{name}_da": {"type": "collection_panel", "size": ["100%", "100%"], "factory": {"name": f"kaw_tor_{name}", "control_name": f"kaw_szenen.tor_{name}"},
                                         "property_bag": {"#collection_length": 0}, "bindings": [read("tor", cut(1, 2), "#n"), {**own(f"(1 * (#n = {n}))", "#collection_length"), "binding_condition": "always"}]}})
    return {"namespace": "kaw_szenen", **moves, **{name: awake(one) for name, one in scenes.items()}, "buehne": {"type": "panel", "size": ["100%", "100%"], "layer": 20, "offset": [0, "-25%"], "controls": factories},
            "tiefe": {"type": "panel", "size": ["100%", "100%"], "layer": -22, "controls": below}}


def run(ctx) -> None:
    from_java = Image.open(ctx.source(f"assets/{MOD}/textures/misc/stone_gaze.png")).convert("RGBA")
    for name, image in {**pictures(), "stein": from_java, "weiss": Image.new("RGBA", (4, 4), (255, 255, 255, 255)), **ornaments()}.items():
        file = ctx.rp / f"{GUI}/{name}.png"
        ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        image.save(file)
    for name in STAGES:
        for part in ("", ".subtitle"):
            ctx.text_from(f"arena.{MOD}.creation.{name}{part}", f"arena.{MOD}.creation.{name}{part}")
    ctx.write("rp", "ui/kaw_szenen.json", screen())
