#!/usr/bin/env python3
"""Zeichnet unsere Anzeigen am Bildschirm, so wie sie im Spiel stehen: leiste_vorschau.py PAKET BILD.png [--groesse 960x540] [--art tastatur|tippen|handy] [--mal 1]
[--nur Name,Name] [--unten]

Gerechnet wird mit Mojangs eigener Anordnung (bedrock-samples) und den gemessenen Regeln des Geräts (kaw/schirm.py, kaw/jsonui.py). 960 × 540 ist ein Fernseher an
der PS5 oder am Rechner, 480 × 270 ein kleines Fenster oder ein geteilter Bildschirm. Was das Spiel selbst zeichnet (Schnellleiste, Hunger, seine Herzen), ist nur
angedeutet, aber an seinem Platz. `--unten` zeigt nur die untere Mitte, vergrößert. Zum Schluss steht da, was sich überlappt oder fehlt."""
import argparse
import os
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw import anzeigen, jsonui, schirm  # noqa: E402

VANILLA = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples")) / "resource_pack"
ICON = "textures/kaw/item/chronicle".ljust(anzeigen.ICON, ".")
MANA = schirm.magic(37 / 60, 0.4, "whirlwind", "§b37§7/60  §e12 s")
HEALTHY, PLATES = "abcdefgh", "abcd"


def rows(points: int, gold=0, plates=0, colors=HEALTHY) -> dict:
    """Herzen, goldene, Rüstung in Schichten."""
    return {"leben": schirm.hearts(points, colors), "gold": schirm.hearts(gold, "k") if gold else "", "panzer": schirm.layers(plates, PLATES, str(plates)) if plates else ""}


HERO = schirm.hero(70, 654)
TALE, ITEM = "Ein Banner im Wind. Von jetzt an\nist dies keine Wildnis mehr.", "§eStadtbanner\n§7Aufstellen gründet deine Siedlung.\nNur du kannst dein Banner abbauen."

#: Name -> (Nachrichten, Aktionsleiste, Name des Gegenstands, Lage: „luft“ unter Wasser, „reiten“ (Herzen des Reittiers), „kreativ“, „zuschauer“)
SCENES = {
    "Erster Abend": ([schirm.state("§7noch 85", held=schirm.hero(3, 650, 0))], "", ""),
    "Kampf": ([schirm.state("§a1065 Punkte frei", zauber="z1s0500earth", held=HERO, **rows(20, 18, 23), magie=MANA), "kaw:hudT§r§6Erdstoß III§r §b31"], TALE, ITEM),
    "Alles voll": ([schirm.state("§6in 3 Stufen: Wirbelwind", held=schirm.hero(1000, 0, 27), **rows(100, 40, 80, "w"), magie=schirm.magic(1, 0, "second_wind", "§b1000§7/1000")),
                    "kaw:hudT§r§6Turnier §f2 : 1\n§r§6Erdstoß III§r §b31", "kaw:kombo§e5er-Kombo"], TALE, ITEM),
    "Zwanzig Herzen und Rüstung": ([schirm.state("§e+40", held=schirm.hero(9, 154, 1))], TALE, ITEM),
    "Vampir": ([schirm.state("§9Nacht – gestärkt §6+2", held="l1000a2x0350t0013", magie=MANA, **rows(47, 0, 23))], "", ""),
    "Eigene Wirkungen": ([schirm.state("§a1 Punkt frei", held=HERO, **rows(20), magie=MANA, wirk="w200000120000002")], "", ""),
    "Alle Wirkungen und eine Meldung": ([f"kaw:toast{ICON}§6Bestiarium\n§fAuge in Auge: Kuno von Rabenfels, der Raubritter", schirm.state("§e+40", held=HERO, dunU="sand5", dunZ="§e4:50", wirk="w" + "2" * 15)], "", ""),
    "Vergiftet": ([schirm.state("§a1 Punkt frei", held=schirm.hero(70, 654, 3), **rows(47, 12, 23, "v"), magie=MANA)], "", ITEM),
    "Verdorrt": ([schirm.state("§a1 Punkt frei", held=schirm.hero(112, 654, 11), **rows(61, 0, 34, "w"), magie=MANA)], "", ""),
    "Durchgefroren": ([schirm.state("§a1 Punkt frei", held=schirm.hero(70, 654, 3), **rows(47, 0, 23, "y"), evS="schnee")], "", ""),
    "Unter Wasser": ([schirm.state("§a1 Punkt frei", held=schirm.hero(70, 654, 3), **rows(47, 8, 23), magie=MANA)], TALE, ITEM, "luft"),
    "Auf dem Pferd": ([schirm.state("§a1 Punkt frei", held=schirm.hero(70, 654, 3), **rows(47, 0, 23))], "", ITEM, "reiten"),
    "Auf dem Drachen": ([schirm.state("§a1 Punkt frei", held=schirm.hero(70, 654, 3), **rows(47, 8, 23), magie=MANA, ritt="m10x0340n0152")], TALE, ITEM, "reiten"),
    "Auf dem Drachen unter Wasser": ([schirm.state("§a1 Punkt frei", held=schirm.hero(70, 654, 3), **rows(47, 8, 23), magie=MANA, ritt="m01x0340n0152"), "kaw:hudT§r§6Erdstoß III§r §b31"], TALE, ITEM, "reiten,luft"),
    "Kreativ": ([schirm.state("§a1065 Punkte frei", held=schirm.hero(70, 654, 3), magie=MANA), "kaw:hudT§r§6Erdstoß III§r §b31"], TALE, ITEM, "kreativ"),
    "Zuschauer": ([schirm.state(evS="rot")], TALE, "", "zuschauer"),
    "Kapitel": (["kaw:karte§rKapitel III\n§rDas Banner im Wind\n§rZiel: Gründe eine Siedlung und lass drei Bürger bei dir wohnen", schirm.state("§e+40", held=HERO)], "", ""),
    "Titel und Gruppe": (["kaw:titel§r§cAnni der Troll 2.0\n§r§7Jetzt mit noch mehr Fehlern!", "kaw:gruppe§r§eBert §7Stufe 12\n§r§eCora §7Stufe 9", schirm.state("§e+40", held=HERO, **rows(47, 0, 27, "v"))], "", ""),
    "Meldung und Sanduhr": ([f"kaw:toast{ICON}§6Bestiarium\n§fAuge in Auge: Kuno von Rabenfels, der Raubritter", schirm.state("§e+40", held=HERO, **rows(47, 0, 27), dunV="halb", dunU="sand5", dunZ="§e4:50")], "", ""),
    "Am Boden": (["kaw:bodenh0x1000§rDu bist gefallen\n§r27\n§rWarte auf Hilfe\n§r§7Ducken: aufgeben", schirm.state("§e+40", held=HERO, **rows(1, 0, 27))], "", ""),
    "Hilfe naht": (["kaw:bodenh1x0350§rDu bist gefallen\n§r27\n§r§aJemand hilft dir auf", schirm.state("§e+40", held=HERO, **rows(1, 0, 27))], "", ""),
    "Helfer": (["kaw:hilfe§cBert liegt am Boden (12 s)", schirm.state("§e+40", held=HERO, **rows(47, 0, 27, "y"), evS="schnee")], "", ""),
    "Fernrohr": (["kaw:blickk20x0350§bDer Drache\n§7Segen: Sprungkraft\n§7Schon auf deiner Sternkarte", schirm.state("§e+40", held=HERO, **rows(47, 0, 27))], "", ""),
    "Leerer Himmel": (["kaw:blickk10x1000§9Heute Nacht zeigt sich kein Sternbild\n§7Vielleicht morgen – in mondlosen Nächten oft sogar zwei\n§r", schirm.state("§e+40", held=HERO, **rows(47, 0, 27))], "", ""),
    "Zusehen": (["kaw:blickk01x0352§rDu siehst Bert zu\n§r\n§7Ducken: der Nächste – Springen: heim", schirm.state(dunU="sand5", dunZ="§e4:50")], "", "", "zuschauer"),
    "Tarot": ([schirm.state("§e+40", held=schirm.hero(12, 154, 0), evS="rot", evT="hanged_man")], "", ""),
    "Intro": (["kaw:introt0§r§8Ducken oder springen: überspringen\n§rVor langer Zeit, als die Drachen noch über den Reichen kreisten,\nschworen fünf Könige einen Eid."], "", ""),
    "Titelbild": (["kaw:introt1§r\n§r"], "", ""),
}


def draw(rp: Path, name: str, wide: int, high: int, kind: str, zoom: float) -> tuple:
    messages, bar, item, *more = SCENES[name]
    how, survival = set(more[0].split(",")) if more else set(), not more or not {"kreativ", "zuschauer"} & set(more[0].split(","))
    one, m = schirm.Screen(rp, VANILLA, wide, high, kind, {"#show_survival_ui": survival, "#is_armor_visible": survival, "#survival_horse_hearts": "reiten" in how, "#horse_hearts_touch": "reiten" in how}), wide / 2
    jsonui.trouble.clear()
    for message in messages:
        one.send(message)
    if bar:
        one.bar(bar)
    if item:
        one.item(item)
    image = Image.new("RGBA", (round(wide * zoom), round(high * zoom)))
    pen, stage = ImageDraw.Draw(image), "kaw:intro" in messages[0]
    for y in range(image.height):
        k = y / image.height
        pen.line((0, y, image.width, y), tuple(round(a + (b - a) * k) for a, b in zip((150, 190, 235), (82, 118, 62))))
    box = lambda x0, y0, x1, y1, color: pen.rectangle([v * zoom for v in (m + x0, high - y0, m + x1, high - y1)], color)  # noqa: E731
    half = 101 if kind == "tippen" else 91
    if stage:
        pen.rectangle((0, 0, image.width, image.height * 0.1), (0, 0, 0))
        pen.rectangle((0, image.height * 0.78, image.width, image.height), (0, 0, 0))
    else:
        if "zuschauer" not in how:
            box(-half, 23.5, half, 1.5, (34, 32, 36))
            box(-half, 31, half, 26, (52, 92, 34))
        top = {"handy": lambda left, n, color: pen.rectangle([v * zoom for v in ((2, 2 + 10 * n, 83, 11 + 10 * n) if left else (wide - 83, 2 + 10 * n, wide - 2, 11 + 10 * n))], color)}.get(
            kind, lambda left, n, color: box(-half if left else half - 81, 41 + 10 * n, 81 - half if left else half, 32 + 10 * n, color))
        place = {"handy": "not_centered_gui_elements/", "tippen": "middle_touch/", "tastatur": "bottom_middle/"}[kind]
        for path, left, rows, color in (("heart_rend", True, (0,), (200, 50, 50)), ("armor_rend", True, (1,), (176, 180, 192)), ("hunger_rend", False, (0,), (150, 90, 50)),
                                        ("horse_heart_rend_1" if kind != "handy" else "horse_heart_rend", False, (1, 2), (226, 120, 40))):
            if one.seen(place + path) and (survival or path == "horse_heart_rend_1"):
                for n in rows:
                    top(left, n, color)
        if "luft" in how:
            top(False, 1, (90, 160, 230))
        pen.line([v * zoom for v in (m - 5, high / 2, m + 5, high / 2)], (255, 255, 255))
        pen.line([v * zoom for v in (m, high / 2 - 5, m, high / 2 + 5)], (255, 255, 255))
    return one.paint(image), one.problems


def main():
    p = argparse.ArgumentParser()
    p.add_argument("paket")
    p.add_argument("bild")
    p.add_argument("--groesse", default="960x540")
    p.add_argument("--art", default="tastatur", choices=("tastatur", "tippen", "handy"))
    p.add_argument("--mal", type=float, default=1)
    p.add_argument("--nur")
    p.add_argument("--unten", action="store_true")
    a = p.parse_args()
    wide, high = (int(v) for v in a.groesse.split("x"))
    tiles, faults = [], 0
    for name in a.nur.split(",") if a.nur else SCENES:
        image, problems = draw(Path(a.paket) / "rp", name, wide, high, a.art, 3 if a.unten else a.mal)
        if a.unten:
            image = image.crop((round((wide / 2 - 230) * 3), round((high - 130) * 3), round((wide / 2 + 230) * 3), high * 3))
        print(f"{name}: {'; '.join(problems) if problems else 'in Ordnung'}")
        faults += len(problems)
        ImageDraw.Draw(image).text((6, 6), name, (255, 255, 255))
        tiles.append(image)
    columns = 1 if len(tiles) == 1 else 2
    sheet = Image.new("RGB", (columns * (tiles[0].width + 6), -(-len(tiles) // columns) * (tiles[0].height + 6)), (20, 20, 20))
    for i, image in enumerate(tiles):
        sheet.paste(image.convert("RGB"), (i % columns * (image.width + 6), i // columns * (image.height + 6)))
    sheet.save(a.bild)
    sys.exit(1 if faults else 0)


if __name__ == "__main__":
    main()
