"""Die Minispiele als Bild: baut rp/ui/kaw_handwerk.json und schneidet die Bilder dazu aus denen der Java-Mod (textures/gui/smithing, kitchen, fishing).

Wie es läuft: Der Server schreibt eine Nachricht über die Schnellleiste, die mit „kaw:spiel“ beginnt. Das Gerät legt für jede solche Nachricht ein neues
Steuerelement an (hud_actionbar_text_factory, dieselbe Fabrik wie für gewöhnliche Nachrichten; eingehängt in hud_screen.handwerk.part.json) und beginnt dabei
dessen Bewegungen von vorn. Den Zeiger bewegt also das Gerät, mit voller Bildrate; der Server sagt nur, wann es losgeht, wie schnell und wohin. Vor der ersten
Nachricht gibt es davon nichts, und an Fenstern hängt gar nichts.

Die Nachricht besteht aus Marken wie „w12_“ (das Feld ist zwölf Punkte breit). Jedes Teil sieht nach, ob seine Marke darin vorkommt, und nimmt dann den passenden
Wert – nur mit dem, was gemessen ist (kaw/jsonui.py: Klammern, Zahlen, Variablen). Orte kommen als Zehner und Einer („a14_A3_“ ist 143, `slide`): zwei Felder
ineinander, jedes mit höchstens fünfzehn Werten statt einem mit hundertfünfzig – jede Nachricht soll das Gerät so wenig kosten wie möglich.
Bilder von Gerichten, Fischen und Schwertern liegen auf Blättern zu sechzehn („y3_Y12_“: das vierte Blatt, die dreizehnte Stelle; `sheets`). Nur den Namen –
achttausend Fischarten passen in keine Liste – schickt der Server einmal je Spiel über core/screen.js (kaw:spielN); er steht in einem Feld, das bleibt (`namen`).

Gerechnet ist alles in Punkten der Java-Mod. `fluid` macht daraus zum Schluss Anteile: Auf Bildschirmen, die höher sind als REF Punkte (PS5 mit kleiner Oberfläche:
960 × 540), wächst das Spiel mit; die Schrift bleibt so groß wie überall. Welche Marke was heißt, steht bei jedem Spiel; das Gegenstück ist `picture` im jeweiligen
Script (craft/smith.js, craft/games.js, fishing/fight.js). tools/spiel_schau.py zeichnet alles nach."""
import json
import math
import random
import re
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

from . import jsonui
from .anzeigen import read, some
from .common import MOD

STEP = 74
SPACE, FOLDER, TEXT = "kaw_handwerk", "textures/kaw/gui/spiel", "$t"
MARK = "kaw:spiel"
#: Ab dieser Höhe des Bildschirms (Punkte) wachsen die Spiele mit
REF = 360
#: Schlüssel -> (deutsch, englisch): alles, was in einem Spiel steht; `run` füllt es
WORDS: dict = {}


# ------------------------------------------------------------------------------------------------ Bausteine
def has(*codes: str) -> str:
    """Kommt eine dieser Marken in der Nachricht vor? (Ein einzelner Buchstabe geht nur, wenn er nicht schon in „kaw:spiel“ steckt.) Mehrere stehen in einer Kette:
    „(A) oder (B)“ rechnet das Gerät in der falschen Klammer."""
    return f"(not {lacks(*codes)})"


def lacks(*codes: str) -> str:
    for code in codes:
        assert len(code) > 1 or code not in MARK, f"„{code}“ kommt in jeder Nachricht vor"
    return f"(({TEXT}{''.join(f' - {chr(39)}{code}{chr(39)}' for code in codes)}) = {TEXT})"


def begins(code: str, text=TEXT) -> str:
    """Fängt die Nachricht so an? Abziehen genügt hier nicht: Aus „12 Münzen“ machte das Gerät dabei die Zahl 12."""
    return f"(('%.{len(MARK + code)}s' * {text}) = '{MARK}{code}')"


def choose(*tables) -> list:
    """Werte je Marke: {„z34_“: {„$ort“: [38, 4]}}"""
    return [{"requires": has(code), **values} for table in tables for code, values in table.items()]


def part(kind, x, y, w, h, layer, **more) -> dict:
    """Ein Teil an seinem Platz. Bilder füllen ihn ganz: Von Haus aus behielten sie ihr Seitenverhältnis und stünden klein in der Mitte."""
    return {"type": kind, **({"keep_ratio": False} if kind == "image" else {}), "size": [w, h], "offset": [x, y], "anchor_from": "top_left", "anchor_to": "top_left", "layer": layer, **more}


def picture(name, x, y, w, h, layer, **more) -> dict:
    return part("image", x, y, w, h, layer, **({"texture": f"{FOLDER}/{name}"} | more))


def fit(names, scale: float, room) -> float:
    """So groß darf eine Zeile sein, damit sie in beiden Sprachen in ihr Feld passt. Bricht ab, wenn sie dafür zu klein würde oder ein Zeichen hat, das die Grundschrift
    nicht kennt: Dann stünde der ganze Text in einer anderen Schrift da."""
    for name in names:
        for text in WORDS[name]:
            assert not jsonui.foreign(text), f"{name}: „{jsonui.foreign(text)}“ gibt es in der Grundschrift nicht: {text}"
            while room and jsonui.width(text, scale) > room:
                scale = round(scale - 0.05, 2)
            assert scale >= 0.6, f"{name}: „{text}“ ist zu lang für {room} Punkte"
    return scale


def words(key, x, y, layer, color=(1, 1, 1), scale=1.0, room=None, side="middle", **more) -> dict:
    """Eine Zeile, mittig bei x (`side`: left, right – dort beginnt oder endet sie). Die Texte sind Schlüssel: Übersetzt wird auf dem Gerät. `room`: so viel Platz ist da."""
    if key in WORDS:
        scale = fit([key], scale, room)
    return {"type": "label", "text": key, "localize": True, "shadow": True, "color": list(color), "font_scale_factor": scale, "text_alignment": {"middle": "center"}.get(side, side), "layer": layer,
            "anchor_from": "top_left", "anchor_to": f"top_{side}", "offset": [x, y], **more}


def keys(name: str, x, y, layer, color, scale=1.0, room=None, side="middle", **more) -> dict:
    """Eine Zeile über Tasten – je nachdem, womit gespielt wird (k0_ Tastatur und Maus, k1_ Bildschirm, k2_ Knöpfe; auf der PlayStation heißt der Knopf, wie er aussieht)."""
    text = lambda i: {"$tasten": f"handwerk.spiel.{name}.{i}"}  # noqa: E731
    scale = fit([text(i)["$tasten"] for i in range(4)], scale, room)
    return words("$tasten", x, y, layer, color, scale, None, side, **more) | {"$tasten|default": text(0)["$tasten"], "variables": choose({"k1_": text(1), "k2_": text(2)}) + [
        {"requires": f"($is_ps4 and not {lacks('k2_')})", **text(3)}]}                        # gilt von beiden das spätere


def hints(name: str, left, right, y, layer, scale=0.9, **more) -> list:
    """Unter jedem Spiel: links, was zu tun ist, rechts (leiser), wie man aufhört."""
    half = (right - left) * 0.64
    return [{f"tasten_{name}": keys(name, left, y, layer, PALE, scale, half, "left", **more)},
            {f"stopp_{name}": words("handwerk.spiel.stopp", right, y, layer, MUTED, round(scale * 0.9, 2), right - left - half, "right", **more)}]


#: Der Druck kommt später an, als er kam; so lange lief der Zeiger auf dem Gerät weiter. Er springt dann nicht zurück, er schnappt: dorthin, wo er beim Druck stand
SNAP = {"seconds": 0.12, "move": "schnappen"}


def panel(x, y, w, h, layer, controls, **more) -> dict:
    return part("panel", x, y, w, h, layer, controls=controls, **more)


def _digits(first, then, count, unit, seconds, inner, move="gleiten") -> dict:
    """Ein Feld, das um Zehner oder Einer verschoben ist – von `first` gleitend nach `then`, oder fest."""
    if then is None:
        return {"offset": "$ort", "$ort|default": unit(0), "variables": choose({f"{first}{i}_": {"$ort": unit(i)} for i in range(count)}), "controls": inner}
    return {"offset": ref(move), "$von|default": unit(0), "$bis|default": unit(0), "$dauer": seconds,
            "variables": choose({f"{first}{i}_": {"$von": unit(i)} for i in range(count)}, {f"{then}{i}_": {"$bis": unit(i)} for i in range(count)}), "controls": inner}


def slide(x, y, layer, letters, top, controls, across=False, sign=1, scale=1, seconds=0.35, move="gleiten", **more) -> dict:
    """Was darin liegt, gleitet von der ersten Zahl zur zweiten (Marken: Zehner klein, Einer groß geschrieben): beide Ziffern zugleich und gleich lang, zusammen eine
    gerade Fahrt. Mit nur einem Buchstaben steht es still. `scale`: Bildpunkte je Eins, `sign`: −1 nach oben oder links."""
    first, then = letters[0], letters[1] if len(letters) > 1 else None
    step = lambda n: lambda i: [sign * scale * n * i, 0] if across else [0, sign * scale * n * i]
    ones = {"type": "panel", "size": [1, 1], "anchor_from": "top_left", "anchor_to": "top_left", **_digits(first.upper(), then and then.upper(), 10, step(1), seconds, controls, move)}
    tens = {"type": "panel", "size": [1, 1], "anchor_from": "top_left", "anchor_to": "top_left", **_digits(first, then, top // 10 + 1, step(10), seconds, [{"einer": ones}], move)}
    return panel(x, y, 1, 1, layer, [{"zehner": tens}], **more)


def sheets(ctx, group: str, paths: list, others=()) -> list:
    """Viele kleine Bilder zu sechzehnt auf Blättern: `$blatt` und `$stelle` je Marke y#_ und Y##_. `others`: was sich nicht auf ein Blatt legen lässt (Bilder von Minecraft), ab y100_."""
    rows = {}
    for n in range(0, len(paths), 16):
        sheet = Image.new("RGBA", (256, 16))
        for i, path in enumerate(paths[n:n + 16]):
            sheet.paste(Image.open(ctx.rp / f"{path}.png").convert("RGBA").resize((16, 16), Image.NEAREST), (i * 16, 0))
        save(ctx, f"blatt_{group}_{n // 16}", sheet)
        rows[f"y{n // 16}_"] = {"$blatt": f"{FOLDER}/blatt_{group}_{n // 16}"}
    return choose(rows, {f"y{100 + i}_": {"$blatt": path} for i, path in enumerate(others)}, {f"Y{i}_": {"$stelle": [i * 16, 0]} for i in range(16)})


def piece(x, y, size, layer, **more) -> dict:
    """Das Bild des Stücks (die Werte setzt das Feld darum herum: PIECE und `sheets`)."""
    return part("image", x, y, size, size, layer, texture="$blatt", uv="$stelle", uv_size=[16, 16], ignored=lacks("y"), **more)


PIECE = {"$blatt|default": f"{FOLDER}/dunkel", "$stelle|default": [0, 0]}


def named(letter: str, x, y, width, color, scale=1.0, centered=True) -> dict:
    """Der Name, den der Server über core/screen.js geschickt hat – nur, wenn er mit diesem Buchstaben beginnt (K Küche, A Angel). Ist er zu lang, bricht er um: dann nach
    oben und unten, denn y ist seine Mitte."""
    kept, mark = {"binding_type": "view", "source_control_name": "kaw_post_spielN"}, f"'kaw:spielN{letter}'"
    return {"type": "label", "text": "#text", "localize": False, "visible": False, "shadow": centered, "color": list(color), "font_scale_factor": scale, "layer": 46, "size": [width, "default"],
            "text_alignment": "center" if centered else "left", "anchor_from": "top_left", "anchor_to": "center" if centered else "left_middle",
            "offset": [x, y], "bindings": [{**kept, "source_property_name": f"(#kept - {mark})", "target_property_name": "#text"},
                                           {**kept, "source_property_name": f"(('%.11s' * #kept) = {mark})", "target_property_name": "#visible"}]}


def only(code: str, element: dict) -> dict:
    """Dieses Teil gibt es nur mit der Marke."""
    return element | {"ignored": lacks(code)}


def ref(name: str) -> str:
    return f"@{SPACE}.{name}"


def before(element: dict) -> dict:
    """Nur, solange die Anleitung steht."""
    return {name: only("i1_", inner) for name, inner in element.items()}


def pictures(tree) -> set:
    """Alle Bilder, die in einem Baum beim Namen genannt sind (auch die, die erst eine Marke einsetzt)."""
    if isinstance(tree, str):
        return {tree} if tree.startswith(f"{FOLDER}/") else set()
    return set().union(*map(pictures, tree.values() if isinstance(tree, dict) else tree if isinstance(tree, list) else ()))


def store(names: list, **more) -> list:
    """Jedes Bild einen Punkt groß, in Reihen zu fünfzig."""
    return [{f"bild_{i}": part("image", i % 50, i // 50, 1, 1, 0, texture=name, **more)} for i, name in enumerate(names)]


def stock_up(game: dict, without=(), extra=(), **more) -> dict:
    """Lässt das Gerät schon während der Anleitung laden, was erst später im Bild ist: Beim ersten Gebrauch fehlt ein Bild sonst elf Bilder lang (gemessen im Film von
    der PS5: 183 ms) – der Hammer verschwände gerade beim ersten Schlag. Eigentlich ist da schon alles geladen (`run`, „sammlung“); das hier ist die Reserve."""
    names = sorted(name for name in pictures(game) if not name.split("/")[-1].startswith(tuple(without) or "?")) + list(extra)
    return {"vorrat": panel(24, 40, 50, 4, 0, store(names, **more))}


#: So heißt das Bild auf dem Gerät: Was eine Fabrik erzeugt, bekommt den Schlüssel aus `control_ids` als Namen – oder den seiner Vorlage, darum heißen beide gleich
ROOT = "hud_actionbar_text"
GOLD, PALE, MUTED = (1, 0.82, 0.29), (0.94, 0.86, 0.71), (0.78, 0.74, 0.7)
#: Bewegungen, die mehrere Spiele benutzen. $dauer, $von, $bis setzt das Teil, das sie benutzt
MOVES = {
    "ende": {"anim_type": "alpha", "easing": "linear", "duration": 9.5, "from": 0, "to": 0, "destroy_at_end": ROOT},        # kommt nichts mehr nach, ist das Bild weg
    "lauf_hin": {"anim_type": "offset", "easing": "linear", "duration": "$dauer", "from": "$von", "to": "$bis", "next": ref("lauf_her")},
    "lauf_her": {"anim_type": "offset", "easing": "linear", "duration": "$dauer", "from": "$bis", "to": "$von", "next": ref("lauf_hin")},
    "strecken": {"anim_type": "size", "easing": "linear", "duration": "$dauer", "from": "$von", "to": "$bis"},
    "steigen": {"anim_type": "offset", "easing": "out_sine", "duration": 0.9, "from": "$wort_von", "to": "$wort_bis"},
    "gleiten": {"anim_type": "offset", "easing": "linear", "duration": "$dauer", "from": "$von", "to": "$bis"},
    "schnappen": {"anim_type": "offset", "easing": "out_quart", "duration": "$dauer", "from": "$von", "to": "$bis"},
    "puls_an": {"anim_type": "alpha", "easing": "out_sine", "duration": 0.5, "from": "$matt", "to": "$hell", "next": ref("puls_aus")},
    "puls_aus": {"anim_type": "alpha", "easing": "in_sine", "duration": 0.5, "from": "$hell", "to": "$matt", "next": ref("puls_an")},
    "verblassen": {"anim_type": "alpha", "easing": "in_quart", "duration": 0.9, "from": 1, "to": 0},
    "erscheinen": {"anim_type": "alpha", "easing": "out_sine", "duration": 0.35, "from": 0, "to": 1},
    "ruck_a": {"anim_type": "offset", "easing": "linear", "duration": 0.04, "from": [2, 0], "to": [-2, 0], "next": ref("ruck_b")},
    "ruck_b": {"anim_type": "offset", "easing": "linear", "duration": 0.05, "from": [-2, 0], "to": [1, 0], "next": ref("ruck_c")},
    "ruck_c": {"anim_type": "offset", "easing": "out_sine", "duration": 0.08, "from": [1, 0], "to": [0, 0]},
}


class Sheet:
    """Schneidet aus einem Bild der Java-Mod, was gebraucht wird."""

    def __init__(self, ctx, path: str):
        self.ctx, self.image = ctx, Image.open(ctx.source(f"assets/{MOD}/textures/gui/{path}.png")).convert("RGBA")

    def cut(self, name: str, x, y, w, h) -> Image.Image:
        piece = self.image.crop((x, y, x + w, y + h))
        save(self.ctx, name, piece)
        return piece


#: Alles, was in diesem Lauf geschnitten wurde (für den Vorrat)
CUT: list = []


def save(ctx, name: str, image: Image.Image) -> None:
    CUT.append(f"{FOLDER}/{name}")
    target = ctx.rp / f"{FOLDER}/{name}.png"
    target.parent.mkdir(parents=True, exist_ok=True)
    ctx._make_room(target)
    image.save(target)


def strip(frames: list) -> Image.Image:
    """Bilder nebeneinander, wie „flip_book“ sie durchblättert."""
    w, h = frames[0].size
    out = Image.new("RGBA", (w * len(frames), h))
    for i, frame in enumerate(frames):
        out.paste(frame, (i * w, 0))
    return out


def book(frames: int, w: int, fps: int, once=False) -> dict:
    """Blättert durch einen Streifen aus genau so vielen Bildern (das Gerät teilt seine Breite durch `frame_count`); `once`: nur einmal, dann bleibt das letzte stehen."""
    return {"anim_type": "flip_book", "initial_uv": [0, 0], "frame_count": frames, "frame_step": w, "fps": fps, "reversible": False, "easing": "linear"} | (
        {"looping": False, "wait_until_rendered_to_play": True} if once else {})


def steady(d):
    """Wer in den Einstellungen „Bildschirmanimationen“ ausschaltet, sähe jede Bewegung gleich am Ende: Das Spiel spult sie vor. Für ein Minispiel darf es das nicht."""
    if isinstance(d, list):
        for entry in d:
            steady(entry)
    elif isinstance(d, dict):
        if "type" in d and any(isinstance(d.get(k), str) and d[k][0] in "@$" for k in ("offset", "size", "uv", "alpha")):
            d["disable_anim_fast_forward"] = True
        for value in d.values():
            steady(value)


def looped(*widths) -> tuple:
    """Schleifen aus acht Bildern in einem Spiel, das mehrmals je Sekunde ein neues Bild bekommt: Die Marke n#_ sagt, bei welchem der Takt gerade ist, sonst fingen sie jedes
    Mal von vorn an. `flip_book` kann nicht mittendrin beginnen (`initial_uv` wirkt nicht), darum ein Ring aus acht stehenden Bildern, in den jede Marke an ihrer Stelle
    einsteigt. (Werte für das Feld darum herum – dort heißt sie $schleife_<Breite> –, Bewegungen)"""
    values = {f"$schleife_{w}|default": ref(f"schleife_{w}_0") for w in widths} | {"variables": choose({f"n{n}_": {f"$schleife_{w}": ref(f"schleife_{w}_{n}") for w in widths} for n in range(8)})}
    return values, {f"schleife_{w}_{n}": {"anim_type": "uv", "easing": "linear", "duration": 0.1, "from": [n * w, 0], "to": [n * w, 0], "next": ref(f"schleife_{w}_{(n + 1) % 8}")}
                    for w in widths for n in range(8)}


# ------------------------------------------------------------------------------------------------ Schmieden (Java: client/smithing/ForgeScreen)
CHANNEL = 176                     # so lang ist die Bahn des Zeigers
FORGE_TIMES = (1600, 1350, 1150, 1000, 900)
GRADES = ("none", "solid", "fine", "master", "legendary")


def hammer_frames(sheet: Sheet) -> list:
    """Der Hammer schlägt auf und hebt sich wieder (Drehpunkt am Stielende)."""
    raw, size, pivot, k = sheet.image.crop((60, 204, 104, 222)), (64, 64), (54, 50), 4
    out = []
    for lift in (0, 0.02, 0.18, 0.42, 0.68, 0.88, 1, 1, 1, 1, 1, 1):
        big = Image.new("RGBA", (size[0] * k, size[1] * k))
        big.paste(raw.resize((44 * k, 18 * k), Image.NEAREST), ((pivot[0] - 44) * k, (pivot[1] - 9) * k))
        turned = big.rotate(-math.degrees(0.85 * lift), Image.NEAREST, center=(pivot[0] * k, pivot[1] * k))
        out.append(turned.resize(size, Image.BOX).point(lambda v: v))
        a = np.asarray(out[-1]).copy()
        a[..., 3] = np.where(a[..., 3] > 110, 255, 0)
        out[-1] = Image.fromarray(a)
    return out


def spark_frames(count: int, big: bool, seed: int) -> list:
    """Funken wie in Java: schießen auf und fallen, erst fast weiß, dann orange, dann rot."""
    r, w, h, frames = random.Random(seed), 160, 90, 10
    sparks = []
    for _ in range(count):
        angle, speed = -math.pi * (0.1 + 0.8 * r.random()), 60 + r.random() * (150 if big else 90)
        sparks.append((w / 2 + r.random() * 10 - 5, 62.0, math.cos(angle) * speed, math.sin(angle) * speed, 0.3 + r.random() * 0.25, 2 if big and r.randrange(3) == 0 else 1))
    out = []
    for n in range(frames):
        image, t = Image.new("RGBA", (w, h)), n / 20
        d = ImageDraw.Draw(image)
        for x, y, vx, vy, life, size in sparks:
            left = 1 - t / life
            if left <= 0:
                continue
            color = (255, 240, 160) if left > 0.6 else (255, 176, 64) if left > 0.3 else (224, 80, 32)
            px, py = round(x + vx * t), round(y + vy * t + 130 * t * t)
            d.rectangle((px, py, px + size - 1, py + size - 1), fill=(*color, round(255 * min(1, left * 1.6))))
        out.append(image)
    return out


VANILLA = [f"{m}_{t}" for m in ("wooden", "stone", "copper", "iron", "golden", "diamond", "netherite") for t in ("sword", "axe", "pickaxe", "shovel", "hoe", "spear")] + [
    f"{m}_{t}" for m in ("leather", "copper", "chainmail", "iron", "golden", "diamond", "netherite") for t in ("helmet", "chestplate", "leggings", "boots")] + ["turtle_helmet", "mace", "elytra"]


def stock(ctx) -> list:
    """Alles, was sich schmieden lässt: eigene Stücke in der Reihenfolge von MATERIALS, die von Minecraft wie VANILLA (Pfade wie craft/pieces.js pictureOf)."""
    own = re.findall(r'"kingdomsatwar:(\w+)":\[', (ctx.bp / "scripts/data/recipes_forge.js").read_text(encoding="utf-8").split("MATERIALS = {")[1].split("};")[0])
    file = lambda name: name.replace("wooden_", "wood_").replace("golden_", "gold_")
    return sheets(ctx, "schmiede", [ctx.item_textures[f"kaw.{name}"]["textures"] for name in own], [f"textures/items/{'spear/' if name.endswith('_spear') else ''}{file(name)}" for name in VANILLA])


def forge(ctx) -> tuple:
    """Marken: i1_ wartet auf den ersten Druck · h0_/h1_ der Zeiger startet links/rechts · s0_…s4_ wie schnell · x#_ der wievielte Lauf · z#_Z#_ Mitte der Zone (0 bis 88, je zwei Bildpunkte) ·
    w##_ halbe Breite „gut“ · g##_ halbe Breite „meisterhaft“ · a0_…e2_ was der erste … fünfte Schlag war · r#_R#_ p#_P#_ von hier schnappt der Zeiger dorthin, wo er beim
    Druck stand (0 bis 88) · v0_…v2_ das Urteil ·
    q0_…q4_ die Güte am Ende · y#_Y#_ das Stück auf dem Amboss · k0_/k1_/k2_ Tastatur, Bildschirm, Gerät mit Knöpfen"""
    sheet = Sheet(ctx, "smithing/forge")
    sheet.cut("schmiede", 0, 0, 208, 176)
    sheet.cut("leiste", 0, 180, 184, 18)
    sheet.cut("zeiger", 188, 180, 9, 24)
    sheet.cut("glut", 112, 204, 48, 48)
    for i in range(4):
        sheet.cut(f"schlag_{i}", i * 14, 204, 13, 13)
    hammer = hammer_frames(sheet)
    save(ctx, "hammer", strip(hammer))
    save(ctx, "hammer_oben", hammer[-1])
    for i, (count, big) in enumerate(((4, False), (14, False), (30, True))):
        save(ctx, f"funken_{i}", strip(spark_frames(count, big, 7 + i)))
    save(ctx, "gut", Image.new("RGBA", (4, 10), (90, 180, 96, 175)))
    best = Image.new("RGBA", (4, 10), (255, 204, 64, 245))
    ImageDraw.Draw(best).line((0, 0, 3, 0), fill=(255, 244, 192, 255))
    save(ctx, "best", best)
    save(ctx, "band", Image.new("RGBA", (4, 4), (12, 8, 6, 176)))
    runs = {"h0_": {"$von": [0, -3], "$bis": [CHANNEL, -3]}, "h1_": {"$von": [CHANNEL, -3], "$bis": [0, -3]}}
    pace = {f"s{i}_": {"$dauer": ms / 1000} for i, ms in enumerate(FORGE_TIMES)}
    zone = lambda name, letter, widths, layer: {name: picture(name, 0, 0, 8, 10, layer, size="$breite", anchor_to="top_middle", alpha=ref("puls_an")) | {
        "$breite|default": [8, 10], "$hell|default": 1.0, "$matt|default": 0.72, "variables": choose({f"{letter}{i:02d}_": {"$breite": [i * 2, 10]} for i in widths})}}
    words_ = (("miss", (0.66, 0.62, 0.58)), ("good", (0.9, 0.95, 0.9)), ("perfect", (1, 0.82, 0.29)))
    bar = {"leiste": picture("leiste", 12, 132, 184, 18, 2, controls=[
        {"zone": slide(4, 4, 1, "z", 88, [zone("gut", "w", range(6, 41), 1), zone("best", "g", range(2, 21), 2)], across=True, scale=2, ignored=lacks("z"))},
        {"zeiger": picture("zeiger", 0, -3, 9, 24, 4, offset=ref("lauf_hin"), ignored=has("i1_", "q", "v")) | {"$von|default": [0, -3], "$bis|default": [CHANNEL, -3], "$dauer|default": 1.5, "variables": choose(runs, pace)}},
        {"schlag": slide(0, -3, 4, "rp", 88, [{"zeiger": picture("zeiger", 0, 0, 9, 24, 1)}, *({f"wort_{i}": only(f"v{i}_", words(f"gui.{MOD}.forge.{key}", 4, -9, 2, color, 1.1, 90, offset=ref("steigen"), alpha=ref("verblassen"))) | {
            "$wort_von": [4, -9], "$wort_bis": [4, -19]}} for i, (key, color) in enumerate(words_))], across=True, scale=2, **SNAP, ignored=lacks("v"))}])}
    marks = [{f"schlag_{n}": picture("schlag_0", 62 + n * 18, 156, 13, 13, 3, texture="$zeichen") | {
        "$zeichen|default": f"{FOLDER}/schlag_0", "variables": choose({f"{'abcde'[n]}{r}_": {"$zeichen": f"{FOLDER}/schlag_{r + 1}"} for r in range(3)})}} for n in range(5)]
    hits = [{f"funken_{i}": only(f"v{i}_", picture(f"funken_{i}", 24, 4, 160, 90, 6, uv=ref("funkenflug"), uv_size=[160, 90]))} for i in range(3)]
    star = lambda n, total: {f"stern_{n}": picture("stern_3", 104 - 5 + (n - (total - 1) / 2) * 12, 102, 9, 9, 2, alpha=ref("erscheinen"))}  # noqa: E731
    ends = [{f"guete_{i}": only(f"q{i}_", {"type": "panel", "size": [208, 176], "layer": 8, "controls": [
        {"band": picture("band", 4, 76, 200, 38, 1, alpha=ref("erscheinen"))},
        {"name": words(f"forge_quality.{MOD}.{key}", 104, 80, 2, color, 2.0, 192, alpha=ref("erscheinen"))}, *(star(n, i) for n in range(i)),
        {"zeile": words(f"gui.{MOD}.forge.done" if i else "handwerk.spiel.schlicht", 104, 181, 2, PALE, 1.0, 240)}]})}
            for i, (key, color) in enumerate(zip(GRADES, ((0.7, 0.68, 0.66), (0.95, 0.95, 0.95), (0.45, 0.85, 1), (0.8, 0.55, 1), (1, 0.75, 0.25))))]
    whole = {"type": "panel", "size": [208, 176], "offset": "$ruck", **PIECE, "$ruck|default": [0, 0], "variables": choose({"v2_": {"$ruck": ref("ruck_a")}}) + stock(ctx), "controls": [
        {"grund": picture("schmiede", 0, 0, 208, 176, 1)},
        {"titel": words(f"gui.{MOD}.forge.title", 104, 6, 3, PALE, 1.0, 190)},
        {"glut": picture("glut", 80, 32, 48, 48, 2, alpha=ref("puls_an")) | {"$hell|default": 0.62, "$matt|default": 0.4, "variables": choose({"v2_": {"$hell": 1.0, "$matt": 0.8}, "v1_": {"$hell": 0.85, "$matt": 0.6}})}},
        {"stueck": piece(88, 40, 32, 3)},
        {"hammer_oben": picture("hammer_oben", 88, 6, 64, 64, 5, ignored=has("v"))},
        *({f"hammer_{i}": only(f"v{i}_", picture("hammer", 88, 6, 64, 64, 5, uv=ref("hammerschlag"), uv_size=[64, 64]))} for i in range(3)),
        *hits, bar, *marks, *ends,
        {"los": {"type": "panel", "size": [208, 176], "layer": 7, "ignored": lacks("i1_"), "controls": [
            {"band": picture("band", 4, 80, 200, 46, 1)}, {"wie_1": words("kaw.forge.how.1", 104, 84, 2, room=194)}, {"wie_2": words("kaw.forge.how.2", 104, 95, 2, room=194)},
            {"start": keys("los", 104, 111, 2, (0.55, 1, 0.55), 1.0, 194, alpha=ref("puls_an")) | {"$hell|default": 1.0, "$matt|default": 0.55}}]}},
        *hints("schlag", -16, 224, 181, 3, ignored=has("q"))]}
    whole["controls"].append(before(stock_up(whole, ("blatt",))))
    return whole, {"hammerschlag": book(len(hammer), 64, 20, once=True), "funkenflug": book(10, 160, 20, once=True)}


# ------------------------------------------------------------------------------------------------ Küche (Java: client/kitchen)
PANEL, STAGE = (316, 222), (16, 24, 284, 150)
#: Farbe der Suppe (KitchenArt.soup)
SOUPS = {"pancakes": 0xF2E2B6, "soul_berry_pancakes": 0xF2E2B6, "farmhouse_bread": 0xF2E2B6, "cheesecake": 0xF2E2B6, "honey_cake": 0xF2E2B6, "moon_cake": 0xE8D0F0,
         "royal_fish_feast": 0xF0C860, "truffle_risotto": 0xE6D6A6, "potato_soup": 0xE8CC80, "goulash": 0x9A3818, "venison_ragout": 0x74301A, "onion_soup": 0xB87A34,
         "deep_sea_glow_soup": 0x3CB0C8, "seafood_stew": 0xDA6C3C, "mussels_in_wine": 0xE8DCA4, "float_berry_compote": 0xC89AE8}
LANDS = {"overworld": 0xD08A40, "nether": 0xC8402A, "end": 0xB88CD8, "shadow": 0x7C6CC0, "fae": 0xF0A6CC, "sea": 0x4CBCAA, "abyss": 0xB24E9E, "legend": 0xE8C060}
QUALITIES = (("simple", (0.75, 0.75, 0.75)), ("good", (0.49, 0.9, 0.45)), ("delicious", (1, 0.72, 0.25)), ("masterful", (0.8, 0.55, 1)))


#: Dieselbe für die einfache Küche: das erste Wort, das in der Kennung steht
HOME_SOUPS = (("beetroot", 0xA82A3A), ("mushroom", 0xC49A74), ("suspicious", 0xC49A74), ("chili", 0xC8402A), ("tomato", 0xC8402A), ("jam", 0xB03A78), ("berries", 0xB03A78), ("tea", 0xB8C86C),
              ("pudding", 0xF2E2B6), ("candy", 0xF2E2B6), ("", 0xD08A40))
#: Die einfache Küche spielt eine kurze Fassung (scripts/craft/games.js, quick): Diese Marke sagt es dem Bild
QUICK = "Q1_"


def dishes(ctx, table="kitchen", name="DISHES") -> list:
    text = (ctx.bp / f"scripts/data/recipes_{table}.js").read_text(encoding="utf-8")
    return json.loads(re.search(rf"{name} = (\[.*?\n\]);", text, re.S)[1])


def homely(ctx) -> tuple:
    """Die einfachen Gerichte und die Bilder derer, die Minecraft gehören: [Pfad, Kochstellen] – in der Reihenfolge, in der sie zum ersten Mal vorkommen (THEIRS in scripts/craft/games.js)."""
    home, icons = dishes(ctx, "home", "HOME"), json.loads(re.search(r"HOME_ICONS = (\{.*?\});", (ctx.bp / "scripts/data/recipes_home.js").read_text(encoding="utf-8"))[1])
    theirs = {}
    for dish in home:
        if dish["item"].startswith("minecraft:"):
            theirs.setdefault(dish["item"], [f"textures/{icons[dish['item'][10:]]}", set()])[1].add(dish["station"])
    return home, list(theirs.values())


class Kitchen:
    """Die vier Spiele der Küche teilen sich Rahmen, Titel, Anleitung und Urteil."""

    def __init__(self, ctx):
        self.ctx, self.dishes = ctx, dishes(ctx)
        self.home, self.theirs = homely(ctx)
        self.book, self.stove, self.oven, self.board = (Sheet(ctx, f"kitchen/{n}") for n in ("book", "stove", "oven", "board"))
        self.book.cut("kueche", 0, 270, *PANEL)
        for i in range(4):
            self.book.cut(f"zeichen_{i}", 400 + i * 16, 48, 16, 16)
        full, empty = self.book.image.crop((432, 64, 441, 73)), self.book.image.crop((441, 64, 450, 73))
        save(ctx, "stern_0", tinted(empty, (255, 255, 255), 0.6))
        for i, tint in enumerate(((192, 138, 90), (216, 220, 232), (255, 255, 255)), 1):
            save(ctx, f"stern_{i}", tinted(full, tint))
        save(ctx, "nacht", Image.new("RGBA", (4, 4), (16, 10, 6, 205)))
        save(ctx, "zeit_rahmen", Image.new("RGBA", (4, 4), (32, 24, 16, 192)))
        save(ctx, "zeit", Image.new("RGBA", (4, 4), (232, 192, 112, 255)))
        ours = [d["id"] for d in self.dishes] + [d["item"].split(":")[1] for d in self.home if not d["item"].startswith("minecraft:")]
        own = sheets(ctx, "kueche", [ctx.item_textures[f"kaw.{name}"]["textures"] for name in ours])
        # (im Backofen liegt nur, was gebacken wird: Jede Marke, nach der das Gerät sehen muss, kostet)
        theirs = lambda *where: choose({f"y{100 + i}_": {"$blatt": path} for i, (path, stations) in enumerate(self.theirs) if stations & set(where)})  # noqa: E731
        self.food, self.baked = own + theirs("stove", "oven", "board"), own + theirs("oven")

    def scene(self, letter: str, number: int, game: str, parts: list, hint: str, **stage) -> dict:
        """Rahmen, Bühne und Zeilen eines Spiels der Küche. `letter`: mit diesem Buchstaben beginnt seine Nachricht."""
        x, y, w, h = STAGE
        # die kurzen Fassungen von Wenden und Schneiden haben einen eigenen zweiten Satz
        second = f"kaw.cook.how.{game}.2"
        shorter = f"kaw.cook.how.quick.{game}" if game in ("flip", "chop") else second
        told = words("$wie", w / 2, 88, 2, (0.91, 0.86, 0.78), fit([second, shorter], 1.0, 264)) | {"$wie|default": second, "variables": choose({QUICK: {"$wie": shorter}})}
        how = {"type": "panel", "size": [w, h], "layer": 12, "ignored": lacks("i1_"), "controls": [
            {"nacht": picture("nacht", 0, 0, w, h, 1)}, {"zeichen": picture(f"zeichen_{number}", w / 2 - 8, 22, 16, 16, 2)},
            {"name": words(f"kitchen.{MOD}.game.{game}", w / 2, 44, 2, (1, 0.91, 0.7), 1.8, 260)}, {"wie_1": words(f"kaw.cook.how.{game}.1", w / 2, 76, 2, (0.91, 0.86, 0.78), 1.0, 264)},
            {"wie_2": told},
            {"start": keys("lenken" if game == "stir" else "los", w / 2, 116, 2, (0.55, 1, 0.55), 1.0, 264, alpha=ref("puls_an")) | {"$hell|default": 1.0, "$matt|default": 0.55}}]}
        # was gebraucht wird, kommt auch gleich in den Vorrat – samt dem fertigen Gericht am Ende
        later = {**before(stock_up({"spiel": parts, "ende": stage}, ("blatt", "suppe", "schnittgut", "brat", "wurf"), [
            *(f"{FOLDER}/{name}" for name in ("glut", "stern_3", *(f"zeichen_{i}" for i in range(4)))), *sorted(pictures(self.food)), *(f"${kind}_{state}" for kind in ("brat", "wurf") for state in range(3) if letter == "W")]))}
        return {"type": "panel", "size": list(PANEL), "controls": [
            {"grund": picture("kueche", 0, 0, *PANEL, 1)},
            {"buehne": panel(x, y, w, h, 1, [later, *parts, {"los": how}], clips_children=True, **stage)},
            {"spiel": words(f"kitchen.{MOD}.game.{game}", PANEL[0] / 2, y + h + 6, 3, (0.91, 0.78, 0.47), 1.0, 260)},
            *hints(hint, x + 6, x + w - 6, y + h + 21, 3, 1.0, **({"ignored": has("z")} if letter == "S" else {}))]}

    def clock(self, y: int, width: int, steps: int, middle=STAGE[2] / 2) -> list:
        """Die Zeitleiste: t00_ bis t##_, jeder Schritt eine halbe Sekunde (in der kurzen Fassung eine viertel: Dort läuft sie doppelt so schnell)."""
        left = middle - width / 2
        return [{"zeit_rahmen": picture("zeit_rahmen", left - 1, y - 1, width + 2, 5, 8)},
                {"zeit": picture("zeit", left, y, width, 3, 9, size=ref("strecken")) | {"$von|default": [width, 3], "$bis|default": [width, 3], "$dauer|default": 0.35,
                                                                                       "variables": choose({f"t{i:02d}_": {"$von": [width * i / steps, 3], "$bis": [max(0, width * (i - 0.7) / steps), 3]} for i in range(steps + 1)}, {QUICK: {"$dauer": 0.18}})}}]

    def verdicts(self, letter: str, texts: list, x, y, rise=12) -> list:
        """Das Urteil steigt auf und verblasst; `letter` und die Nummer sagen, welches."""
        return [{f"wort_{letter}{i}": only(f"{letter}{i}_", words(key, x, y, 11, color, 1.1, offset=ref("steigen"), alpha=ref("verblassen"))) | {
            "$wort_von": [x, y], "$wort_bis": [x, y - rise]}} for i, (key, color) in enumerate(texts)]

    def stars(self, letters: str, x, y, step=12, size=9, layer=9, long="") -> list:
        """`long`: Diese gibt es in der kurzen Fassung nicht."""
        return [{f"stern_{c}": picture("stern_0", x + i * step, y, size, size, layer, texture="$stern", **({"ignored": has(QUICK)} if c in long else {})) | {"$stern|default": f"{FOLDER}/stern_0", "variables": choose(
            {f"{c}{r}_": {"$stern": f"{FOLDER}/stern_{r}"} for r in range(1, 4)})}} for i, c in enumerate(letters)]

    # ---------------------------------------------------------------- Rühren
    def stir(self) -> tuple:
        """a##_ b##_ der leuchtende Punkt gleitet von hier nach dort (64 Schritte im Kreis) · c##_ d##_ der Löffel ebenso (16 Schritte; 99: in der Mitte) · g1_ der Löffel trifft ·
        r0_/r1_ linksherum, rechtsherum · y#_ welche Suppe · p00_…p15_ wie gut bisher (einfach, gut, köstlich, meisterhaft) · z#_Z#_ dasselbe in Punkten · t00_…t16_ die Zeit · n0_…n7_ Takt der Schleifen (looped)"""
        ctx, cut, cx, cy = self.ctx, self.stove.cut, 142, 76
        cut("herd", 0, 0, 284, 150)
        cut("topf", 0, 152, 112, 112)
        cut("punkt_0", 304, 152, 16, 16)
        cut("punkt_1", 320, 152, 16, 16)
        cut("loeffel", 336, 152, 48, 48)
        soup, swirl = self.stove.image.crop((112, 152, 208, 248)), self.stove.image.crop((208, 152, 304, 248))
        bubbles, steam = [self.stove.image.crop((384 + i * 8, 152, 392 + i * 8, 160)) for i in range(3)], [self.stove.image.crop((408 + i * 16, 152, 424 + i * 16, 168)) for i in range(3)]
        colors = [SOUPS.get(d["id"], LANDS.get(d["world"], 0xD08A40)) for d in self.dishes] + [next(c for word, c in HOME_SOUPS if word in d["id"]) for d in self.home]
        kinds = sorted(set(colors))
        for i, c in enumerate(kinds):
            save(ctx, f"suppe_{i}", tinted(soup, (c >> 16, c >> 8 & 255, c & 255)))
        ctx.write("bp", "scripts/data/spiele.js", "// Für die Bilder der Minispiele – erzeugt von tools/kaw/spiele.py, nicht von Hand ändern.\n// SOUPS: Farbe der Suppe je Gericht (Marke y#_), erst die mit Rezept, dann die einfachen; VANILLA: Stücke von Minecraft auf dem Amboss (ab y100_)\n"
                  f"export const SOUPS = {json.dumps([kinds.index(c) for c in colors], separators=(',', ':'))};\nexport const VANILLA = {json.dumps(VANILLA, separators=(',', ':'))};\n")
        bar = 262                                                          # neben dem Kohl, nicht darauf
        r = random.Random(5)
        spots = [(20 + r.random() * 56, 20 + r.random() * 56, r.randrange(8)) for _ in range(7)]
        for name, way in (("r", 1), ("l", -1)):
            frames = []
            for n in range(8):
                frame = tinted(swirl.rotate(-15 * n * way, Image.BILINEAR), (255, 255, 255), 0.62)          # drei Arme: Nach einer Drittelumdrehung sieht es wieder so aus
                for x, y, start in spots:
                    age = (n - start) % 8
                    if age < 6:
                        frame.alpha_composite(bubbles[age // 2], (int(x), int(y)))
                frames.append(frame)
            save(ctx, f"strudel_{name}", strip(frames))
        frames = []
        for n in range(8):
            frame = Image.new("RGBA", (96, 44))
            for i in range(4):
                age = ((n + i * 2) % 8) / 8
                frame.alpha_composite(tinted(steam[min(2, int(age * 3))], (255, 255, 255), 0.7 * (1 - age)), (10 + i * 20 + round(3 * math.sin(age * 6 + i)), round(28 - age * 27)))
            frames.append(frame)
        save(ctx, "dampf", strip(frames))
        frame, lines = meter_frame()
        save(ctx, "stand_rahmen", frame)
        save(ctx, "stand_striche", lines)
        for i, c in enumerate(METER):
            save(ctx, f"stand_{i}", liquid(c))
        ring = lambda radius, dx, dy, steps: {i: [round(cx + radius * math.sin(i * math.tau / steps) - dx, 1), round(cy - radius * math.cos(i * math.tau / steps) - dy, 1)] for i in range(steps)}
        dot, tip = ring(33, 8, 8, 64), ring(27, 12, 36, 16) | {99: [cx - 12, cy - 36]}
        glide = lambda name, w, h, layer, spots, first, then, seconds, **more: picture(name, 0, 0, w, h, layer, offset=ref("gleiten"), **more) | {"$von|default": spots[0], "$bis|default": spots[0], "$dauer": seconds, "variables": choose(
            {f"{first}{i:02d}_": {"$von": p} for i, p in spots.items()}, {f"{then}{i:02d}_": {"$bis": p} for i, p in spots.items()})}
        loop, turning = looped(96)
        parts = [{"herd": picture("herd", 0, 0, 284, 150, 1)}, {"suppe": picture("suppe_0", cx - 48, cy - 48, 96, 96, 2, texture="$suppe")},
                 *({f"strudel_{n}": picture(f"strudel_{n}", cx - 48, cy - 48, 96, 96, 3, uv="$schleife_96", uv_size=[96, 96], ignored=lacks(code))} for n, code in (("r", "r1_"), ("l", "r0_"))),
                 {"punkt": glide("punkt_0", 16, 16, 4, dot, "a", "b", 0.35, texture="$punkt", ignored=has("i1_"))}, {"topf": picture("topf", cx - 56, cy - 56, 112, 112, 5)},
                 {"dampf": picture("dampf", cx - 48, 2, 96, 44, 6, uv="$schleife_96", uv_size=[96, 44])}, {"loeffel": glide("loeffel", 48, 48, 7, tip, "c", "d", 0.12)},
                 {"stand_rahmen": picture("stand_rahmen", bar, 18, 16, 94, 6)}, {"stand_striche": picture("stand_striche", bar, 18, 16, 94, 8)},
                 {"punkte": panel(bar + 8, 114, 1, 1, 8, [
                     {name: {"type": "label", "text": f"${name}", "localize": False, "shadow": True, "color": list(PALE), "layer": 1, "anchor_from": "top_left", "anchor_to": f"top_{side}", "offset": "$mitte"}}
                     for name, side in (("zehner", "right"), ("einer", "left"))], ignored=lacks("z")) | {"$zehner|default": "", "$einer|default": "", "$mitte|default": [0, 0], "variables": choose(
                         {f"z{i}_": {"$zehner": str(i) if i else ""} | ({} if 0 < i < 10 else {"$mitte": [3 if i else -3, 0]}) for i in range(11)}, {f"Z{i}_": {"$einer": str(i)} for i in range(10)})}},
                 {"stand": part("image", bar + 3, 110, 10, 90, 7, texture="$farbe", size="$stand", anchor_to="bottom_left", ignored=has("i1_")) | {"$farbe|default": f"{FOLDER}/stand_3", "$stand|default": [10, 90], "variables": choose(
                     {f"p{i:02d}_": {"$stand": [10, i * 6], "$farbe": f"{FOLDER}/stand_{3 if i >= 14 else 2 if i >= 11 else 1 if i >= 7 else 0}"} for i in range(16)})}},
                 *self.clock(141, 180, 16)]
        loop["variables"] += choose({"g1_": {"$punkt": f"{FOLDER}/punkt_1"}}, {f"y{i}_": {"$suppe": f"{FOLDER}/suppe_{i}"} for i in range(len(kinds))})
        return self.scene("R", 0, "stir", parts, "ruehren", **loop, **{"$punkt|default": f"{FOLDER}/punkt_0", "$suppe|default": f"{FOLDER}/suppe_0"}), turning

    # ---------------------------------------------------------------- Hitze halten
    def heat(self) -> tuple:
        """a#_A#_ b#_B#_ die Hitze steigt oder sinkt von hier nach dort (0 bis 104 Bildpunkte) · c#_C#_ d#_D#_ die Mitte des grünen Felds ebenso · w##_ seine halbe Höhe · e0_…e4_ wie groß die
        Flammen sind · h1_ es wird angefacht · u0_ zu kalt, u1_ richtig, u2_ zu heiß · y#_Y#_ das Gericht · t00_…t20_ die Zeit · n0_…n7_ Takt der Schleifen (looped)"""
        ctx, cut, mx, my, tx, ty, span = self.ctx, self.oven.cut, 118, 98, 214, 9, 104
        cut("ofen", 0, 0, 284, 150)
        cut("ofenglut", 368, 48, 96, 40)
        cut("balg_0", 312, 48, 56, 36)
        cut("balg_1", 312, 84, 56, 36)
        cut("thermometer", 288, 48, 22, 132)
        flames = [self.oven.image.crop((288 + i * 32, 0, 320 + i * 32, 44)) for i in range(4)]
        r, sparks = random.Random(3), []
        for n in range(3):
            save(ctx, f"flamme_{n}", strip([flames[(i + n) % 4] for i in range(8)]))
        spots = [(r.random() * 80, r.random(), r.random()) for _ in range(14)]
        for n in range(8):
            frame = Image.new("RGBA", (96, 60))
            d = ImageDraw.Draw(frame)
            for x, phase, kind in spots:
                age = (n / 8 + phase) % 1
                d.point((8 + x + 3 * math.sin(age * 7 + x), 58 - age * 56), fill=((255, 240, 160) if age < 0.4 else (255, 160, 64) if age < 0.7 else (224, 80, 32)) + (round(255 * (1 - age)),))
            sparks.append(frame)
        save(ctx, "ofenfunken", strip(sparks))
        save(ctx, "feld", Image.new("RGBA", (4, 4), (96, 200, 96, 190)))
        arrows = Image.new("RGBA", (28, 5))
        d = ImageDraw.Draw(arrows)
        for x0, x1 in ((0, 2), (27, 25)):
            d.polygon(((x0, 0), (x1, 2), (x0, 4)), fill=(124, 220, 108, 255))
        save(ctx, "feld_pfeile", arrows)
        low = ty + 112
        column_long = Image.new("RGBA", (4, 128), (216, 52, 28, 255))
        ImageDraw.Draw(column_long).line((0, 0, 0, 127), fill=(255, 122, 90, 255))
        save(ctx, "saeule", column_long)
        loop, burning = looped(32, 96)
        sizes = {f"e{e}_": {"$flamme": [round(32 * (0.7 + k * 0.3)), round(44 * k)], "$glut": 0.4 + e * 0.15} for e, k in enumerate((0.52, 0.67, 0.82, 0.97, 1.12))}
        loop["variables"] += choose(sizes) + self.baked
        fires = [{f"flamme_{n}": part("image", mx - 34 + n * 34, my + 18, 32, 44, 3, texture=f"{FOLDER}/flamme_{n}", size="$flamme", anchor_to="bottom_middle", uv="$schleife_32", uv_size=[32, 44])} for n in range(3)]
        parts = [{"ofen": picture("ofen", 0, 0, 284, 150, 1)}, {"glut": picture("ofenglut", mx - 48, my - 14, 96, 40, 2, alpha="$glut")}, *fires, {"speise": piece(mx - 16, my - 8, 32, 4)},
                 {"ofenfunken": picture("ofenfunken", mx - 48, my - 42, 96, 60, 5, uv="$schleife_96", uv_size=[96, 60], ignored=lacks("h1_"))},
                 {"balg_0": picture("balg_0", 10, 108, 56, 36, 4, ignored=has("h1_"))}, {"balg_1": picture("balg_1", 10, 108, 56, 36, 4, ignored=lacks("h1_"))},
                 {"feld": slide(tx + 11, low, 3, "cd", span, [
                     {"feld": part("image", 0, 0, 10, 22, 1, texture=f"{FOLDER}/feld", size="$hoehe", anchor_to="center") | {"$hoehe|default": [10, 22], "variables": choose({f"w{i:02d}_": {"$hoehe": [10, i * 2]} for i in range(8, 25)})}},
                     {"feld_pfeile": part("image", 0, 0, 28, 5, 7, texture=f"{FOLDER}/feld_pfeile", anchor_to="center")}], sign=-1, ignored=has("i1_"))},
                 {"roehre": panel(tx + 9, ty, 4, 118, 5, [{"steigt": slide(0, 112, 1, "ab", span, [{"saeule": picture("saeule", 0, 0, 4, 128, 1)}], sign=-1)}], clips_children=True)},
                 {"thermometer": picture("thermometer", tx, ty, 22, 132, 8)},
                 *({f"lage_{i}": only(f"u{i}_", words(f"kitchen.{MOD}.heat.{key}", mx, 13, 9, color, 1.2, 150))} for i, (key, color) in enumerate((("cold", (0.55, 0.78, 1)), ("right", (0.55, 0.91, 0.55)), ("hot", (1, 0.55, 0.42))))),
                 *self.clock(6, 150, 20, mx)]
        return self.scene("H", 1, "heat", parts, "halten", **loop, **PIECE, **{"$flamme|default": [28, 27], "$glut|default": 0.5}), burning

    # ---------------------------------------------------------------- Wenden
    def flip(self) -> tuple:
        """s0_…s4_ die Bräune läuft, so schnell · x#_ zum wievielten Mal · z#_Z#_ Mitte des goldenen Felds (0 bis 80, je zwei Bildpunkte) · w##_ seine halbe Breite · a#_ b#_ c#_ die drei Versuche als
        Sterne · r#_R#_ p#_P#_ von hier schnappt der Strich dorthin, wo er beim Druck stand · v0_…v5_ das Urteil · f0_ roh, f1_ golden, f2_ schwarz fliegt es durch die Luft · o0_ Fladen, o1_ Fisch, o2_ Schnitzel"""
        ctx, cut, bar = self.ctx, self.stove.cut, 160
        cut("kuechenwand", 0, 264, 284, 150)
        cut("pfanne", 288, 264, 160, 40)
        cut("braeune", 288, 336, 164, 14)
        fire = [self.stove.image.crop((288 + i * 20, 304, 308 + i * 20, 332)) for i in range(4)]
        frames = []
        for n in range(4):
            frame = Image.new("RGBA", (88, 28))
            for i in range(4):
                frame.alpha_composite(fire[(n + i) % 4], (i * 22, 0))
            frames.append(frame)
        save(ctx, "herdfeuer", strip(frames))
        for shape in range(3):
            for state in range(3):
                food = self.stove.image.crop((state * 48, 416 + shape * 20, state * 48 + 48, 434 + shape * 20))
                save(ctx, f"brat_{shape}{state}", food)
                turned = []
                for n in range(20):
                    frame = Image.new("RGBA", (52, 52))
                    frame.alpha_composite(food, (2, 17))
                    turned.append(frame.rotate(-360 * min(n, 12) / 12, Image.NEAREST))
                save(ctx, f"wurf_{shape}{state}", strip(turned))
        r = random.Random(11)
        drops, frames = [(6 + r.random() * 60, r.random(), (r.random() - 0.5) * 26, 34 + r.random() * 26) for _ in range(16)], []
        for n in range(12):
            frame = Image.new("RGBA", (72, 40))
            d = ImageDraw.Draw(frame)
            for x, phase, vx, vy in drops:
                age = (n / 12 + phase) % 1
                if age < 0.6:
                    t = age / 1.2
                    d.point((x + vx * t, 38 - vy * t * 1.4 + 105 * t * t), fill=(255, 236, 170, round(235 * (1 - age / 0.6))))
            frames.append(frame)
        save(ctx, "spritzer", strip(frames))
        mark = Image.new("RGBA", (4, 16))
        d = ImageDraw.Draw(mark)
        d.rectangle((1, 0, 2, 15), fill=(255, 255, 255, 255))
        d.rectangle((0, 0, 3, 1), fill=(255, 255, 255, 255))
        save(ctx, "strich", mark)
        save(ctx, "goldfeld", Image.new("RGBA", (4, 4), (255, 214, 96, 130)))
        save(ctx, "goldkern", Image.new("RGBA", (4, 4), (255, 236, 140, 215)))
        zone = lambda name, share, layer: {name: picture(name, 0, 0, 8, 8, layer, size="$breite", anchor_to="top_middle", alpha=ref("puls_an")) | {
            "$breite|default": [8, 8], "$hell|default": 1.0, "$matt|default": 0.7, "variables": choose({f"w{i:02d}_": {"$breite": [round(i * 2 * share), 8]} for i in range(4, 31)})}}
        pace = {f"s{i}_": {"$dauer": ms / 2000, "$golden": round(ms * 0.00066, 3), "$ruhe": round(ms * 0.00074, 3), "$kohle": round(ms * 0.00026, 3)} for i, ms in enumerate(BROWNING)}
        px, py, cx, bottom = 62, 96, 122, 101
        pan_food = lambda i, layer, **more: {f"brat_{i}": picture("brat_20", cx - 24, bottom - 18, 48, 18, layer, texture=f"$brat_{i}", ignored=has("v", "i1_") if i else has("v"), **more)}
        flying = [{f"wurf_{i}": only(f"f{i}_", picture(f"wurf_2{i}", cx - 26, bottom - 35, 52, 52, 7, texture=f"$wurf_{i}", offset=ref("wurf_hoch"), uv=ref("drehen"), uv_size=[52, 52])) | {
            "$unten": [cx - 26, bottom - 35], "$oben": [cx - 26, bottom - 91]}} for i in range(3)]
        texts = [(f"kitchen.{MOD}.flip.{key}", color) for key, color in (("perfect", GOLD), ("good", (0.9, 0.95, 0.9)), ("close", (0.9, 0.82, 0.6)), ("raw", (0.75, 0.88, 1)), ("dark", (1, 0.66, 0.5)), ("burnt", (1, 0.5, 0.4)))]
        parts = [{"kuechenwand": picture("kuechenwand", 0, 0, 284, 150, 1)}, {"herdfeuer": picture("herdfeuer", 88, py + 18, 88, 28, 2, uv=ref("herdlodern"), uv_size=[88, 28])},
                 pan_food(0, 3), pan_food(1, 4, alpha=ref("golden")), pan_food(2, 5, alpha=ref("schwelen")), {"pfanne": picture("pfanne", px, py - 8, 160, 40, 6)},
                 {"spritzer": picture("spritzer", cx - 36, py - 40, 72, 40, 7, uv=ref("spritzen"), uv_size=[72, 40], ignored=has("v"))}, *flying,
                 {"braeune": picture("braeune", 60, 12, 164, 14, 8, controls=[
                     {"feld": slide(2, 3, 1, "z", 80, [zone("goldfeld", 1, 1), zone("goldkern", 0.5, 2)], across=True, scale=2, ignored=lacks("z"))},
                     {"strich": picture("strich", 0, -2, 4, 16, 3, offset=ref("braeunen"), ignored=has("i1_", "v")) | {"$a": [0, -2], "$b": [round(0.458 * bar), -2], "$c": [bar, -2]}},
                     {"strich_still": slide(0, -2, 3, "rp", 80, [{"strich": picture("strich", 0, 0, 4, 16, 1)}], across=True, scale=2, **SNAP, ignored=lacks("v"))}])},
                 *self.stars("abc", 200, 124, 22, 18, long="c"),*self.verdicts("v", texts, cx, bottom - 40)]          # vor dem dunklen Herd: Oben flog das Essen darüber
        moves = {"braeunen": {"anim_type": "offset", "easing": "linear", "duration": "$dauer", "from": "$a", "to": "$b", "next": ref("braeunen_2")},
                 "braeunen_2": {"anim_type": "offset", "easing": "linear", "duration": "$dauer", "from": "$b", "to": "$c"},
                 "golden": {"anim_type": "alpha", "easing": "linear", "duration": "$golden", "from": 0, "to": 1},
                 "schwelen": {"anim_type": "alpha", "easing": "linear", "duration": "$ruhe", "from": 0, "to": 0, "next": ref("schwelen_2")},
                 "schwelen_2": {"anim_type": "alpha", "easing": "linear", "duration": "$kohle", "from": 0, "to": 1},
                 "wurf_hoch": {"anim_type": "offset", "easing": "out_sine", "duration": 0.3, "from": "$unten", "to": "$oben", "next": ref("wurf_runter")},
                 "wurf_runter": {"anim_type": "offset", "easing": "in_sine", "duration": 0.3, "from": "$oben", "to": "$unten"},
                 "drehen": book(20, 52, 20, once=True), "herdlodern": book(4, 88, 12), "spritzen": book(12, 72, 14)}
        return self.scene("W", 2, "flip", parts, "wenden", variables=choose(pace, {f"o{i}_": {k: v for state in range(3) for k, v in ((f"$brat_{state}", f"{FOLDER}/brat_{i}{state}"), (f"$wurf_{state}", f"{FOLDER}/wurf_{i}{state}"))} for i in range(3)}), **{
            f"${kind}_{state}|default": f"{FOLDER}/{kind}_2{state}" for kind in ("brat", "wurf") for state in range(3)}, **{ "$dauer|default": 1.2, "$golden|default": 1.6, "$ruhe|default": 1.8, "$kohle|default": 0.7}), moves

    # ---------------------------------------------------------------- Schneiden und Würzen
    def chop(self) -> tuple:
        """s0_…s4_ das Messer gleitet, so schnell · h0_/h1_ es beginnt links/rechts · m####_: m0022_ die erste Marke liegt bei 22 … m4121_ die fünfte bei 121 (von 144) · u#_ welche dran ist ·
        a#_…e#_ die fünf Schnitte als Sterne · r#_R#_ p#_P#_ von hier schnappt das Messer dorthin, wo es beim Druck stand, und fällt (0 bis 72, je zwei Bildpunkte) · v0_…v3_ das Urteil · o0_ würzen, o1_ es rieselt · z#_Z#_ bis hierher soll das Salz
        (0 bis 84) · w##_ halbe Höhe des Ziels · l#_L#_ so viel wurde es · q0_…q5_ das Urteil darüber · f#_ als Stern · j0_ Fisch, j1_ Wurzel, j2_ Grünes liegt auf dem Brett"""
        ctx, cut, path, left, food_y, salt = self.ctx, self.board.cut, 144, 70, 84, 84
        cut("brett", 0, 0, 284, 150)
        cut("messer", 288, 0, 24, 52)
        cut("schnittgut_0", 320, 0, 128, 40)
        cut("schnittgut_1", 320, 40, 128, 32)
        cut("schnittgut_2", 320, 72, 128, 32)
        cut("wuerzleiste", 288, 112, 14, 92)
        shaker = Image.new("RGBA", (40, 40))
        shaker.alpha_composite(self.board.image.crop((288, 80, 308, 110)), (10, 5))
        save(ctx, "streuer_0", shaker.rotate(-172, Image.NEAREST))
        save(ctx, "streuer_1", shaker.rotate(-148, Image.NEAREST))
        dashes, bright = Image.new("RGBA", (3, 48)), Image.new("RGBA", (3, 48))
        for y in range(0, 48, 4):
            ImageDraw.Draw(dashes).rectangle((1, y, 1, y + 1), fill=(255, 255, 255, 150))
            ImageDraw.Draw(bright).rectangle((0, y, 2, y + 2), fill=(255, 226, 120, 255))
        save(ctx, "marke", dashes)
        save(ctx, "marke_hell", bright)
        gap = self.board.image.crop((140, 60, 143, 108))                   # ein Streifen Brett: Hier ist es durchgeschnitten
        shade = np.asarray(gap).copy()
        shade[:, 0, :3] = shade[:, 0, :3] * 0.55
        save(ctx, "spalt", Image.fromarray(shade))
        r = random.Random(2)
        grains, frames = [(4 + r.random() * 40, r.random()) for _ in range(26)], []
        for n in range(8):
            frame = Image.new("RGBA", (48, 44))
            d = ImageDraw.Draw(frame)
            for x, phase in grains:
                age = (n / 8 + phase) % 1
                d.point((24 + (x - 24) * (0.3 + age * 0.7), age * 43), fill=(250, 250, 255, round(255 * (1 - age * 0.5))))
            frames.append(frame)
        save(ctx, "salzregen", strip(frames))
        save(ctx, "salz", Image.new("RGBA", (4, 4), (244, 244, 248, 255)))
        save(ctx, "salzziel", Image.new("RGBA", (4, 4), (255, 210, 74, 200)))
        top = food_y - 20 - 4 - 52
        runs = {"h0_": {"$von": [left - 12, top], "$bis": [left + path - 12, top]}, "h1_": {"$von": [left + path - 12, top], "$bis": [left - 12, top]}}
        pace = {f"s{i}_": {"$dauer": ms / 1000} for i, ms in enumerate(GLIDES)}
        lines = []
        for i in range(5):
            spots = {f"m{i * 1000 + p:04d}_": {"$ort": [left + p, food_y]} for p in range(round((0.15 + i * 0.174 - 0.036) * path), round((0.15 + i * 0.174 + 0.036) * path) + 1)}
            lines.append({f"marke_{i}": part("image", 0, 0, 3, 48, 4, texture="$marke", offset="$ort", anchor_to="center", alpha="$blink", ignored=has("i1_", *([QUICK] if i % 2 else []))) | {
                "$marke|default": f"{FOLDER}/marke", "$ort|default": [left, food_y], "$blink|default": 1.0, "$hell|default": 1.0, "$matt|default": 0.6,
                "variables": choose(spots, {f"u{i}_": {"$marke": f"{FOLDER}/marke_hell", "$blink": ref("puls_an")}}, {f"{'abcde'[i]}{r}_": {"$marke": f"{FOLDER}/spalt", "$blink": 1.0} for r in range(4)})}})
        sx, sy, low = 252, 28, 28 + 88
        texts = lambda group, table: [(f"kitchen.{MOD}.{group}.{key}", color) for key, color in table]
        grey, fair = (0.7, 0.66, 0.62), (0.9, 0.82, 0.6)
        parts = [{"brett": picture("brett", 0, 0, 284, 150, 1)},
                 {"schnittgut": part("image", 78 + 64, food_y, 128, 40, 2, texture="$gut", size="$masse", anchor_to="center") | {"$gut|default": f"{FOLDER}/schnittgut_1", "$masse|default": [128, 32],
                     "variables": choose({f"j{i}_": {"$gut": f"{FOLDER}/schnittgut_{i}", "$masse": [128, 32 if i else 40]} for i in range(3)})}}, *lines,
                 {"messer": picture("messer", left - 12, top, 24, 52, 7, offset=ref("lauf_hin"), ignored=has("z", "v")) | {
                     "$von|default": [left - 12, top], "$bis|default": [left + path - 12, top], "$dauer|default": 2.0, "variables": choose(runs, pace)}},
                 {"schnitt": slide(left - 12, top, 7, "rp", path // 2, [{"messer": picture("messer", 0, 0, 24, 52, 1, offset=ref("fallen"))}], across=True, scale=2, **SNAP, ignored=lacks("v"))},
                 {"wuerzen": panel(0, 0, 284, 150, 5, [
                     {"streuer_0": picture("streuer_0", 130, 4, 40, 40, 2, ignored=has("o1_"))}, {"streuer_1": picture("streuer_1", 130, 4, 40, 40, 2, ignored=lacks("o1_"))},
                     {"salzregen": picture("salzregen", 122, 36, 48, 44, 3, uv=ref("rieseln"), uv_size=[48, 44], ignored=lacks("o1_"))},
                     {"wuerzleiste": picture("wuerzleiste", sx, sy, 14, 92, 1)},
                     {"glas": panel(sx + 4, low - salt, 6, salt, 3, [
                         {"steigt": picture("salz", 0, salt, 6, salt, 1, offset=ref("gleiten"), ignored=lacks("o1_")) | {"$von": [0, salt], "$bis": [0, 0], "$dauer": POUR / 1000}},
                         {"steht": slide(0, salt, 1, "l", salt, [{"salz": picture("salz", 0, 0, 6, salt, 1)}], sign=-1, ignored=lacks("q"))}], clips_children=True)},
                     {"ziel": slide(sx + 7, low, 6, "z", salt, [{"salzziel": part("image", 0, 0, 20, 8, 1, texture=f"{FOLDER}/salzziel", size="$hoehe", anchor_to="center", alpha=ref("puls_an")) | {
                         "$hoehe|default": [20, 8], "$hell|default": 0.95, "$matt|default": 0.55, "variables": choose({f"w{i:02d}_": {"$hoehe": [20, i * 2]} for i in range(3, 12)})}}], sign=-1)}], ignored=lacks("z"))},
                 *self.stars("abcde", 104, 137, long="bd"), *self.stars("f", 170, 137, long="f"),
                 *self.verdicts("v", texts("chop", (("perfect", GOLD), ("good", (0.9, 0.95, 0.9)), ("close", fair), ("miss", grey))), 142, food_y + 30),
                 *self.verdicts("q", texts("season", (("perfect", GOLD), ("good", (0.9, 0.95, 0.9)), ("little", fair), ("much", fair), ("bland", grey), ("over", grey))), 142, food_y + 30)]
        moves = {"fallen": {"anim_type": "offset", "easing": "in_sine", "duration": 0.08, "from": [0, 0], "to": [0, 44], "next": ref("heben")},
                 "heben": {"anim_type": "offset", "easing": "out_sine", "duration": 0.14, "from": [0, 44], "to": [0, 0]}, "rieseln": book(8, 48, 16)}
        whole = self.scene("S", 3, "chop", parts, "schneiden")
        whole["controls"] += hints("wuerzen", STAGE[0] + 6, STAGE[0] + STAGE[2] - 6, STAGE[1] + STAGE[3] + 21, 3, 1.0, ignored=lacks("z"))
        return whole, moves

    # ---------------------------------------------------------------- das fertige Gericht
    def result(self) -> tuple:
        """q0_…q3_ die Güte des Gerichts · y#_Y#_ sein Bild · c000_…c120_ die Punkte · b0_…b3_ statt des Gerichts: So gut war dieses Spiel (Reihenfolge von GAMES), gleich kommt das nächste"""
        x, y, w, h = STAGE
        lines = [{f"guete_{i}": only(f"q{i}_", {"type": "panel", "size": [w, h], "layer": 3, "controls": [
            {"name": words(f"kitchen.{MOD}.quality.{key}", w / 2, 84, 1, color, 2.0, alpha=ref("erscheinen"))}, *({f"stern_{n}": picture("stern_3", w / 2 - 5 + (n - (i - 1) / 2) * 13, 106, 9, 9, 1)} for n in range(i))]})}
                 for i, (key, color) in enumerate(QUALITIES)]
        below, games = f"kitchen.{MOD}.result_line", [f"kitchen.{MOD}.game.{game}" for game in ("stir", "heat", "flip", "chop")]
        return {"type": "panel", "size": list(PANEL), **PIECE, "variables": self.food, "controls": [
            {"grund": picture("kueche", 0, 0, *PANEL, 1)},
            {"buehne": {"type": "panel", "size": [w, h], "offset": [x, y], "anchor_from": "top_left", "anchor_to": "top_left", "layer": 1, "controls": [
                {"nacht": picture("nacht", 0, 0, w, h, 1)}, {"schein": picture("glut", w / 2 - 48, 0, 96, 96, 2, alpha=ref("puls_an")) | {"$hell|default": 0.95, "$matt|default": 0.6}},
                {"speise": piece(w / 2 - 24, 22, 48, 3)}, *({f"spiel_{n}": only(f"b{n}_", picture(f"zeichen_{n}", w / 2 - 16, 32, 32, 32, 3))} for n in range(4)), *lines,
                {"zahl": words("$zahl", w / 2, 122, 3, PALE, localize=False) | {"$zahl|default": "", "variables": choose({f"c{i:03d}_": {"$zahl": f"{i} / 100"} for i in range(121)})}}]}},
            {"fertig": words("$unten", PANEL[0] / 2, y + h + 14, 3, (0.91, 0.78, 0.47), fit([below, *games], 1.0, 260)) | {
                "$unten|default": below, "variables": choose({f"b{n}_": {"$unten": key} for n, key in enumerate(games)})}}]}, {}


# ------------------------------------------------------------------------------------------------ Drill (Java: client/fishing/FishingScreen)
INKS = ((0x5A, 0x4E, 0x3C), (0x2E, 0x7A, 0x2E), (0x24, 0x56, 0xA8), (0x7A, 0x36, 0xA8), (0xB0, 0x6A, 0x00))
RARITIES = ("common", "uncommon", "rare", "epic", "legendary")


def fight(ctx) -> tuple:
    """y#_Y#_ die Gestalt (ITEMS in fishing/species.js; die vier von Minecraft ab y100_) · l0_…l4_ wie selten · s1_…s5_ wie schwer · u0_/u1_ unbekannt (nur ein Schatten), bekannt · o0_…o2_ Wasser, Lava, Leere · a#_A#_ b#_B#_ der Fisch gleitet von hier nach dort (0 bis 144) ·
    c#_C#_ d#_D#_ die Oberkante der Fangzone ebenso · w##_ ihre halbe Höhe · g0_/g1_ er wird gezogen · e#_E#_ f#_F#_ so weit ist er da (0 bis 150) · r1_ gleich reißt er sich los · h#_H#_ dort hängt eine
    Truhe · i0_…i7_ so weit ist sie gehoben · j1_ sie ist an Bord · m#_M#_ n#_N#_ so weit zieht das Wasser (0 bis 80 Bildpunkte) · x0_ noch ein Rat, x1_ bisher makellos · z1_ gefangen, z2_ makellos gefangen, z3_ entkommen"""
    sheet, usable, cx, cy = Sheet(ctx, "fishing/minigame"), 144, 10, 22
    for i in range(3):
        sheet.cut(f"saeule_{i}", i * 48, 0, 46, 182)
        sheet.cut(f"wasser_{i}", 144 + i * 28, 0, 26, 150)
        veil, tall = sheet.image.crop((144 + i * 28, 152, 170 + i * 28, 216)), Image.new("RGBA", (26, 320))
        for n in range(5):
            tall.paste(veil, (0, n * 64))
        save(ctx, f"schleier_{i}", tall)
    sheet.cut("fangkarte", 256, 0, 118, 74)
    sheet.cut("fischfeld", 376, 0, 36, 36)
    sheet.cut("banner", 256, 78, 176, 34)
    sheet.cut("truhe_zu", 310, 116, 14, 12)
    sheet.cut("truhe_auf", 326, 116, 14, 12)
    sheet.cut("schwer_1", 342, 116, 7, 7)
    sheet.cut("schwer_0", 350, 116, 7, 7)
    meter = sheet.image.crop((230, 0, 244, 160))
    meter.alpha_composite(sheet.image.crop((246, 0, 252, 150)), (4, 5))
    save(ctx, "fangstand", meter)
    save(ctx, "fangstand_leer", Image.new("RGBA", (4, 4), (20, 18, 26, 255)))
    save(ctx, "warnung", Image.new("RGBA", (4, 4), (255, 40, 30, 105)))
    save(ctx, "truhenstand", Image.new("RGBA", (4, 4), (255, 210, 74, 255)))
    fields = Image.new("RGBA", (30 * 24, 2 * 84))                          # jede Höhe eine Spalte; oben: treibt, unten: zieht
    for pulled, u in ((0, 256), (1, 282)):
        top, middle, low = sheet.image.crop((u, 116, u + 24, 121)), sheet.image.crop((u, 121, u + 24, 137)), sheet.image.crop((u, 137, u + 24, 142))
        for n, h in enumerate(range(24, 84, 2)):
            zone = Image.new("RGBA", (24, h))
            for y in range(5, h - 5, 16):
                zone.paste(middle.crop((0, 0, 24, min(16, h - 5 - y))), (0, y))
            zone.paste(top, (0, 0))
            zone.paste(low, (0, h - 5))
            fields.paste(zone, (n * 24, pulled * 84))
    save(ctx, "fangzone", fields)
    items = json.loads(re.search(r"export const ITEMS = (\[.*?\]);", (ctx.bp / "scripts/fishing/species.js").read_text(encoding="utf-8"))[1])
    vanilla = {"cod": "fish_raw", "salmon": "fish_salmon_raw", "tropical_fish": "fish_clownfish_raw", "pufferfish": "fish_pufferfish_raw"}
    own = [i for i in items if i.startswith(MOD)]
    assert items[:len(own)] == own, "die Fische von Minecraft stehen nicht am Ende"
    looks = sheets(ctx, "fische", [ctx.item_textures[f"kaw.{i.split(':')[1]}"]["textures"] for i in own], [f"textures/items/{vanilla[i.split(':')[1]]}" for i in items[len(own):]])
    ranks = {f"l{i}_": {"$rang": f"fishing.{MOD}.rarity.{key}", "$farbe": [round(c / 255, 2) for c in INKS[i]], "$fremd": f"kaw.fish.unknown.{i}"} for i, key in enumerate(RARITIES)}
    hard = {f"s{i}_": {"$schwer": f"{FOLDER}/schwer_{i}er"} for i in range(1, 6)}
    for n in range(1, 6):
        line = Image.new("RGBA", (39, 7))
        for i in range(5):
            line.alpha_composite(Image.open(ctx.rp / f"{FOLDER}/schwer_{1 if i < n else 0}.png"), (i * 8, 0))
        save(ctx, f"schwer_{n}er", line)
    themes = {f"o{i}_": {"$wasser": f"{FOLDER}/wasser_{i}", "$schleier": f"{FOLDER}/schleier_{i}", "$rahmen": f"{FOLDER}/saeule_{i}"} for i in range(3)}
    heights = {f"w{h // 2:02d}_": {"$zone_0": [n * 24, 0], "$zone_1": [n * 24, 84], "$zonenbild": [24, h], "$zonenmass": [24, h]} for n, h in enumerate(range(24, 84, 2))}
    zones = [{f"fangzone_{p}": picture("fangzone", 0, 0, 24, 40, 1, size="$zonenmass", uv=f"$zone_{p}", uv_size="$zonenbild", ignored=has("g1_") if p == 0 else lacks("g1_"))} for p in (0, 1)]
    chest = {"truhe": slide(6, 3 + usable, 4, "h", usable, [{"truhe": picture("truhe_zu", 0, -6, 14, 12, 1, controls=[
        {"truhenstand": part("image", 0, 13, 0, 2, 1, texture=f"{FOLDER}/truhenstand", size="$gehoben") | {"$gehoben|default": [0, 2], "variables": choose({f"i{i}_": {"$gehoben": [i * 2, 2]} for i in range(8)})}}])}], sign=-1, ignored=lacks("h"))}
    column = panel(126, 0, 46, 182, 1, [
        {"becken": panel(cx, cy, 26, 150, 1, [
            {"wasser": picture("wasser_0", 0, 0, 26, 150, 1, texture="$wasser")},
            {"schleier": slide(0, -64, 2, "mn", 80, [{"schleier": picture("schleier_0", 0, 0, 26, 320, 1, texture="$schleier")}], sign=-1, seconds=0.35)}, chest,
            {"zone": slide(1, 3, 3, "cd", usable, zones)}, {"fisch": slide(13, 3 + usable, 5, "ab", usable, [{"fisch": piece(0, 0, 16, 1, anchor_to="center", color="$tinte")}], sign=-1)}], clips_children=True)},
        {"rahmen": picture("saeule_0", 0, 0, 46, 182, 8, texture="$rahmen")}, {"truhe_auf": only("j1_", picture("truhe_auf", 16, 4, 14, 12, 9))}], variables=choose(themes, heights), **{f"{k}|default": v for table in (themes, heights) for k, v in next(iter(table.values())).items()})
    line = lambda name, text, y, color, scale, **more: {name: {"type": "label", "text": text, "localize": True, "shadow": False, "color": color, "font_scale_factor": scale, "layer": 2, "anchor_from": "top_left", "anchor_to": "top_left", "offset": [49, y], **more}}
    ink = [round(c / 255, 2) for c in (0x3A, 0x24, 0x14)]
    card = {"type": "panel", "size": [118, 74], "offset": [0, 60], "anchor_from": "top_left", "anchor_to": "top_left", "layer": 1, "controls": [
        {"karte": picture("fangkarte", 0, 0, 118, 74, 1)}, {"feld": picture("fischfeld", 8, 8, 36, 36, 2)}, {"bild": piece(10, 10, 32, 3, color="$tinte")}, line("fremd", "$fremd", 10, ink, fit([f"kaw.fish.unknown.{i}" for i in range(5)], 0.8, 64), ignored=lacks("u0_")),
        line("rang", "$rang", 22, "$farbe", fit([f"fishing.{MOD}.rarity.{key}" for key in RARITIES], 0.8, 64)), {"schwer": picture("schwer_1er", 49, 33, 39, 7, 2, texture="$schwer")},
        {"rat_1": only("x0_", words("handwerk.spiel.drill.a", 59, 47, 2, (0.42, 0.33, 0.24), 0.8, 106, shadow=False))}, {"rat_2": only("x0_", words("handwerk.spiel.drill.b", 59, 56, 2, (0.42, 0.33, 0.24), 0.8, 106, shadow=False))},
        {"makellos": only("x1_", words("handwerk.spiel.drill.makellos", 59, 51, 2, (0.62, 0.42, 0.05), 0.85, 106, shadow=False))}]}
    gauge = panel(176, 17, 14, 160, 1, [
        {"stand": picture("fangstand", 0, 0, 14, 160, 1)}, {"roehre": panel(4, 5, 6, 150, 2, [{"steigt": slide(0, 0, 1, "ef", 150, [{"leer": picture("fangstand_leer", 0, 0, 6, 150, 1)}], sign=-1)}], clips_children=True)},
        {"warnung": only("r1_", picture("warnung", 4, 5, 6, 150, 3))}])
    ends = [{f"ende_{i}": only(f"z{i}_", picture("banner", 7, -15, 176, 34, 12, controls=[{"wort": words(key, 88, 11, 1, color, 1.2, 140)}]))} for i, (key, color) in enumerate(((f"gui.{MOD}.fishing.caught", (1, 0.89, 0.48)), (f"gui.{MOD}.fishing.perfect", (1, 0.89, 0.48)), ("handwerk.spiel.drill.weg", (1, 0.77, 0.71))), 1)]
    empty = {f"{k}|default": v for table in (ranks, hard) for k, v in next(iter(table.values())).items()}
    whole = {"type": "panel", "size": [190, 182], **empty, **PIECE, "$tinte|default": [0.1, 0.11, 0.15], "variables": choose(ranks, hard, {"u1_": {"$tinte": [1, 1, 1]}}) + looks, "controls": [
        {"karte": card}, {"saeule": column}, {"stand": gauge}, *ends, *hints("drill", -4, 196, 187, 2)]}
    return whole, {}


BROWNING, GLIDES, POUR = (2800, 2500, 2250, 2000, 1800), (2300, 2100, 1950, 1800, 1650), 2400            # dieselben in scripts/craft/games.js


def tinted(image: Image.Image, color, alpha=1.0) -> Image.Image:
    a = np.asarray(image.convert("RGBA")).astype(np.uint16)
    return Image.fromarray(np.stack([*(a[..., i] * color[i] // 255 for i in range(3)), (a[..., 3] * alpha)], -1).astype(np.uint8), "RGBA")


#: Der Füllstand rechts vom Topf: grau, grün, golden, violett wie die Güte eines Gerichts (DishQuality in Java), nur gedämpft – ein Balken in reinem Rosa sieht nach fehlendem Bild aus
METER = ((166, 162, 154), (112, 170, 94), (222, 160, 70), (158, 116, 200))


def meter_frame() -> tuple:
    """Die Röhre und, darüber, die Striche: ab hier gut, köstlich, meisterhaft."""
    frame, lines = Image.new("RGBA", (16, 94), (32, 24, 16, 200)), Image.new("RGBA", (16, 94))
    ImageDraw.Draw(frame).rectangle((2, 1, 13, 92), outline=(84, 62, 38, 255))
    for mark in (45, 70, 90):
        ImageDraw.Draw(lines).line((1, 92 - round(90 * mark / 100), 14, 92 - round(90 * mark / 100)), fill=(255, 255, 255, 130))
    return frame, lines


def liquid(color) -> Image.Image:
    """Zehn Punkte breit, links ein Glanz, rechts im Schatten: wie Flüssigkeit in einem Glas. In der Höhe wird es gestreckt."""
    shade = (0.84, 1.08, 1.26, 1.14, 1.04, 1, 0.95, 0.88, 0.78, 0.66)
    image = Image.new("RGBA", (10, 4))
    for x, f in enumerate(shade):
        ImageDraw.Draw(image).line((x, 0, x, 3), fill=(*(min(255, round(c * f)) for c in color), 255))
    return image


# ------------------------------------------------------------------------------------------------ alles zusammen
#: Buchstabe, Bauplan und Feld jedes Spiels: (breit, hoch) samt Rand, an welcher Ecke darin es sitzt. Die Ränder rücken es aus der Mitte des Bildschirms
FIELDS = {"schmiede": ("F", 208, 192, "top_middle"), "ruehren": ("R", 316, 234, "top_middle"), "hitze": ("H", 316, 234, "top_middle"), "wenden": ("W", 316, 234, "top_middle"),
          "schneiden": ("S", 316, 234, "top_middle"), "gericht": ("E", 316, 234, "top_middle"), "drill": ("A", 414, 206, "top_left")}


def games(ctx) -> dict:
    kitchen = Kitchen(ctx)
    return {"schmiede": lambda: forge(ctx), "ruehren": kitchen.stir, "hitze": kitchen.heat, "wenden": kitchen.flip, "schneiden": kitchen.chop, "gericht": kitchen.result, "drill": lambda: fight(ctx)}


def share(v, whole) -> str | int:
    """Punkte als Anteil des Felds darum herum."""
    return v if isinstance(v, str) else f"{round(v / whole * 100, 5):.5f}".rstrip("0").rstrip(".") + "%" if v else 0


class Fluid:
    """Macht aus festen Punkten Anteile, damit ein Spiel mit dem Bildschirm wächst: jede Größe und jeder Ort, auch die in Variablen und Bewegungen."""

    def __init__(self, moves: dict):
        self.moves, self.later, self.done = moves, {}, {}

    def pair(self, v, pw, ph, trim=0.0):
        """`trim`: Bilder einen Hauch kleiner, sonst rundet das Gerät ihre Breite um einen Bildpunkt auf."""
        return [share(v[0] - trim if v[0] else 0, pw) if not isinstance(v[0], str) else v[0], share(v[1] - trim if v[1] else 0, ph) if not isinstance(v[1], str) else v[1]] if isinstance(v, list) else v

    def names(self, v, pw, ph, seen=()):
        """Variablen, die hinter einer Größe oder einem Ort stecken; feste Zahlen in Bewegungen rechnet es gleich um."""
        if not isinstance(v, str):
            return set()
        if v.startswith("$"):
            return {v}
        move = self.moves.get(v.rpartition(".")[2]) if v.startswith("@") else None
        if move is None or v in seen or move["anim_type"] not in ("offset", "size"):
            return set()
        found, name = set(), v.rpartition(".")[2]
        if name.startswith("ruck_"):                                              # ein Zittern um zwei Punkte bleibt eines
            return set()
        for end in ("from", "to"):
            if isinstance(move[end], str):
                found.add(move[end])
            elif any(isinstance(x, (int, float)) and x for x in move[end]):
                assert self.done.setdefault(name, (pw, ph)) == (pw, ph), f"{name} gilt in Feldern verschiedener Größe"
                move[end] = self.pair(move[end], pw, ph)
        return found | self.names(move.get("next"), pw, ph, (*seen, v))

    def walk(self, one: dict, pw, ph):
        own = one.get("size")
        trim = 0.004 if one.get("type") == "image" else 0.0
        for key in ("size", "offset"):
            v = one.get(key)
            if isinstance(v, list):
                one[key] = self.pair(v, pw, ph, trim if key == "size" else 0.0)
            for name in self.names(v, pw, ph):
                places = [d for d in (one, *(one.get("variables") or [])) for k in d if k.split("|")[0] == name]
                if not places:
                    assert self.later.setdefault(name, (pw, ph)) == (pw, ph), f"{name} gilt in Feldern verschiedener Größe"
                for d in places:
                    for k in d:
                        if k.split("|")[0] == name:
                            self.names(d[k], pw, ph)
                            d[k] = self.pair(d[k], pw, ph, trim if key == "size" else 0.0)
        inside = own if isinstance(own, list) and all(isinstance(x, (int, float)) for x in own) else (pw, ph) if own in (None, ["100%", "100%"]) else None
        for row in one.get("controls") or []:
            for child in row.values():
                if child:
                    assert inside, f"in einem Feld ohne feste Größe steckt noch etwas: {list(row)}"
                    self.walk(child, *inside)

    def rest(self, tree):
        """Variablen, die weiter außen gesetzt werden als sie gebraucht werden."""
        if isinstance(tree, list):
            for v in tree:
                self.rest(v)
        elif isinstance(tree, dict):
            for k, v in tree.items():
                if (size := self.later.get(k.split("|")[0])) and isinstance(v, list) and all(isinstance(x, (int, float)) for x in v):
                    tree[k] = self.pair(v, *size)
                else:
                    self.rest(v)


def fluid(game: dict, moves: dict, width, height, corner, **more) -> dict:
    """Setzt ein Spiel in sein Feld: so hoch wie sein Anteil an REF Punkten Bildschirm, mindestens so groß wie in der Java-Mod."""
    grow = Fluid(moves)
    grow.walk(game, width, height)
    grow.rest(game)
    # ein Hauch nach rechts und unten: Das Gerät rundet den linken Rand ab, aus 11,9999 würde sonst ein Bildpunkt weniger
    return {"type": "panel", "size": [f"{round(width / height * 100, 5)}%y", f"{round(height / REF * 100, 5)}%"], "min_size": [width, height], "offset": [0.02, 0.02], **more,
            "controls": [{"spiel": {**game, "anchor_from": corner, "anchor_to": corner}}]}


def run(ctx) -> None:
    texts = {}
    for n, code in enumerate(("de_DE", "en_US")):
        for source in (ctx.java_lang[code], *(dict(line.split("=", 1) for line in file.read_text(encoding="utf-8").splitlines() if "=" in line)
                                              for file in sorted((Path(__file__).resolve().parents[2] / "rp/texts").glob(f"*{code}.lang")))):
            for key, text in source.items():
                texts.setdefault(key, ["", ""])[n] = text.split("\t")[0]
    WORDS.clear()
    WORDS.update(texts)
    CUT.clear()
    save(ctx, "dunkel", Image.new("RGBA", (4, 4), (10, 6, 4, 92)))
    screen, moves, parts = {}, dict(MOVES), []
    for name, build in games(ctx).items():
        letter, width, height, corner = FIELDS[name]
        game, own = build()
        assert not (moves.keys() & own.keys()) or all(moves[k] == own[k] for k in moves.keys() & own.keys()), "zwei Bewegungen mit demselben Namen"
        moves |= own
        screen[name] = fluid(game, moves, width, height, corner, ignored=f"(not {begins(letter)})")
        parts.append({f"{name}@{SPACE}.{name}": {}})
    # Kein Bild soll beim ersten Gebrauch fehlen (die PS5 zeigt es dann 183 ms lang gar nicht). Geladen wird ein Bild, wenn es zum ersten Mal gezeichnet wird, und sein eigenes
    # Steuerelement hält es fest: Darum steht nach jedem Neuaufbau der Anzeige jedes ein paar Sekunden lang als fast durchsichtiger Punkt da, zusammen mit dem Vorrat der übrigen
    # Anzeigen (anzeigen.py, „kaw:vorrat“). Danach sind dieselben Punkte unsichtbar, kosten nichts mehr und halten die Bilder.
    every = [*dict.fromkeys(CUT), *(f"textures/items/{name}" for name in ("fish_raw", "fish_salmon_raw", "fish_clownfish_raw", "fish_pufferfish_raw")), *(path for path, _ in homely(ctx)[1])]
    keep = {"type": "panel", "size": [50, len(every) // 50 + 1], "visible": False, "bindings": [read("vorrat", some(1, 2), "#visible")], "controls": store(every, alpha=0.01)}
    # Verglichen wird nur mit einer Kopie ($t): Mit der eingebauten Variablen selbst rechnet die Oberfläche nicht
    root = {"type": "panel", "size": ["100%", "100%"], "layer": 40, TEXT: "$actionbar_text", "visible": begins(""), "controls": [
        {"ende": {"type": "image", "size": [1, 1], "texture": f"{FOLDER}/dunkel", "alpha": ref("ende"), "ignored": f"(not {begins('')})"}},
        {"dunkel": {"type": "panel", "size": ["100%", "100%"], "ignored": f"(not {begins('')})", "controls": [
            {"bild": {"type": "image", "size": ["100%", "100%"], "keep_ratio": False, "texture": f"{FOLDER}/dunkel", "ignored": f"((('%.{len(MARK) + 1}s' * {TEXT}) - '{MARK}_') = '')"}}]}}, *parts]}
    # die Namen bleiben stehen, während das Bild darunter mehrmals je Sekunde neu entsteht: gleiches Feld, gleicher Platz
    title = named("K", PANEL[0] / 2, 12, 276, PALE)
    card = named("A", 49, 60 + 14, 66, [round(c / 255, 2) for c in (0x3A, 0x24, 0x14)], 0.8, centered=False)
    names = {"type": "panel", "size": ["100%", "100%"], "controls": [{"sammlung": keep}, *(
        {name: fluid({"type": "panel", "size": size, "controls": [{"name": label}]}, moves, *FIELDS[field][1:])}
        for name, field, size, label in (("kueche", "gericht", list(PANEL), title), ("angel", "drill", [190, 182], card)))]}
    steady(root)
    for whole in screen.values():
        steady(whole)
    ctx.write("rp", f"ui/{SPACE}.json", {"namespace": SPACE, **moves, **screen, ROOT: root, "namen": names})
    asks = {name: json.dumps(game).count('"requires"') for name, game in screen.items()}
    ctx.report(f"{len(screen)} Spiele als Bild, {len(json.dumps(screen)) // 1024} KB Oberfläche; Marken je Nachricht nachgesehen: {asks}; {len(every)} Bilder im Vorrat")
