"""Szenen auf dem Bildschirm: der Aufstieg des Helden (HeroLevelUpOverlay in Java) und das Licht der Unsterblichkeit (ImmortalOverlay). Hinter dem großen Titel
blitzt es, ein Ring läuft nach außen, Strahlen schimmern, das Abzeichen mit der neuen Stufe springt herein, Funken stieben davon.

Alles bewegt das Gerät selbst; der Server sagt nur an, dass es losgeht (`scene` in scripts/core/screen.js, Feld „kaw:szene“: a1b0). Eine Bewegung beginnt nur dann
von vorn, wenn ihr Steuerelement neu entsteht (gemessen, ANI-37) – darum liegt jede Szene in einer Fabrik, und es gibt jede zweimal (a und b): Folgen zwei Aufstiege
dicht aufeinander, löst die eine die andere ab. Käme die Fabrik auf einem Gerät nicht in Gang, fehlte nur der Schmuck: Der Titel steht für sich."""
import math

from PIL import Image

from .anzeigen import at, cut, label, own, picture, read

GUI = "textures/kaw/gui/szene"
#: Name -> (Farbe des Lichts, Farbe der Strahlen, steigen die Funken auf?)
SCENES = {"aufstieg": ((255, 224, 150), (255, 206, 104), False), "unsterblich": ((255, 250, 226), (255, 236, 176), True)}
SPARKS = 14


# ------------------------------------------------------------------------------------------------------------ Bilder
def painted(side: int, light) -> Image.Image:
    """Ein weißes Bild, dessen Deckkraft `light(Abstand 0–1, Winkel)` bestimmt; die Farbe gibt das Steuerelement."""
    image, middle = Image.new("RGBA", (side, side)), side / 2
    for y in range(side):
        for x in range(side):
            dx, dy = x + 0.5 - middle, y + 0.5 - middle
            image.putpixel((x, y), (255, 255, 255, round(255 * max(0.0, min(1.0, light(math.hypot(dx, dy) / middle, math.atan2(dy, dx)))))))
    return image


def pictures() -> dict:
    fade = lambda r: max(0.0, 1 - r) ** 1.5  # noqa: E731
    rays = lambda turn, n: lambda r, a: fade(r) * max(0.0, math.cos((a + turn) * n / 2)) ** 9 * (0.55 + 0.45 * math.cos((a + turn) * n)) * min(1.0, r * 5) * 1.9  # noqa: E731
    return {"licht": painted(64, lambda r, a: max(0.0, 1 - r) ** 2), "ring": painted(128, lambda r, a: math.exp(-(((r - 0.88) / 0.035) ** 2)) + 0.35 * math.exp(-(((r - 0.8) / 0.1) ** 2))),
            "strahlen_a": painted(128, rays(0, 12)), "strahlen_b": painted(128, rays(math.pi / 12, 12)), "funke": painted(12, lambda r, a: max(0.0, 1 - r) ** 1.2 + max(0.0, 1 - 6 * abs(math.sin(a) * math.cos(a)) - 0.2 * r))}


# ------------------------------------------------------------------------------------------------------------ Bewegungen
def move(kind: str, start, end, seconds: float, easing="linear", then=None) -> dict:
    return {"anim_type": kind, "from": start, "to": end, "duration": seconds, "easing": easing, **({"next": f"@kaw_szenen.{then}"} if then else {})}


def scene(name: str, moves: dict) -> dict:
    """Baut eine Szene; ihre Bewegungen kommen in `moves`."""
    light, warm, rising = SCENES[name]
    tone = lambda color: [round(c / 255, 3) for c in color]  # noqa: E731

    def anim(what: str, *steps) -> str:
        """Eine Kette von Bewegungen; jede ruft die nächste."""
        for i, step in enumerate(steps):
            moves[f"{name}_{what}_{i}"] = move(*step, then=f"{name}_{what}_{i + 1}" if i + 1 < len(steps) else None)
        return f"@kaw_szenen.{name}_{what}_0"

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
        {"zahl": label("z", f"('§l§6' + {cut(2, 5)})", 1.5, layer=1, size=[48, 15], **at("center", 0.75, 1.5)) if name == "aufstieg" else
         picture("textures/kaw/gui/hero/hud/reihe_herz", [21, 21], 1, **at("center", 0, 1))}]}})
    return {"type": "panel", "size": ["100%", "100%"], "controls": parts}


def screen() -> dict:
    moves, scenes = {}, {}
    for name in SCENES:
        scenes[name] = scene(name, moves)
    factories = []
    for turn, first in (("a", 1), ("b", 3)):
        for n, name in enumerate(SCENES, 1):
            factories.append({f"{name}_{turn}": {
                "type": "collection_panel", "size": ["100%", "100%"], "factory": {"name": f"kaw_{name}_{turn}", "control_name": f"kaw_szenen.{name}"},
                "property_bag": {"#collection_length": 0}, "bindings": [read("szene", cut(first, first + 1), "#n"), own(f"(1 * (#n = {n}))", "#collection_length")]}})
    return {"namespace": "kaw_szenen", **moves, **scenes, "buehne": {"type": "panel", "size": ["100%", "100%"], "layer": 20, "offset": [0, "-25%"], "controls": factories}}


def run(ctx) -> None:
    for name, image in pictures().items():
        file = ctx.rp / f"{GUI}/{name}.png"
        ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        image.save(file)
    ctx.write("rp", "ui/kaw_szenen.json", screen())
