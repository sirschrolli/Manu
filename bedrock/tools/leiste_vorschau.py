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
MANA = schirm.magic(37, 60, "whirlwind", 0.4, 12, 15)
HEALTHY, PLATES = "abcdefgh", "abcd"


def rows(points: int, gold=0, plates=0, colors=HEALTHY) -> dict:
    """Herzen, goldene, Rüstung in Schichten."""
    return {"leben": schirm.hearts(points, colors), "gold": schirm.hearts(gold, "k") if gold else "", "panzer": schirm.layers(plates, PLATES, str(plates)) if plates else ""}


def friends(*rows_, big=1) -> str:
    """„kaw:gruppe“ wie in scripts/story/group.js; je Freund: Zustand, Anführer, Leben fehlt, Gold fehlt, Pfeil, Gesicht, Name, Weg."""
    head = "".join(f"{state}{lead}{life:04d}{gold:04d}{arrow}{face}" for state, lead, life, gold, arrow, face, *_ in rows_) + "0010001000xa" * (7 - len(rows_))
    return f"kaw:gruppeg{big}{head}" + "\n".join(f"§r{text}" for one in rows_ for text in one[6:])


#: Oben links, wenn eben etwas dazukam (in Ruhe steht dort nichts)
HERO = {"held": schirm.hero(70, 654, 700), "satz": schirm.rows(70, "3 Punkte frei", "+40", "noch 12.085"), "neu": "n10000"}
VAMPIRE = {"held": "l1000a6x0700t1000", "neu": "n10200", "blut": "b03100210", "satz": "§rVAMPIR\n§rNacht – gestärkt\n§r+1,6 Schaden · +4 % Tempo · 14 % Lebensraub\n"
           "§rnächster Tropfen verfliegt in 1:55\n§rBlutstufe 1 · noch 18 Tropfen  §p1 Punkt frei\n§r"}
BAT = {"held": "l1000a6x0700t1000", "neu": "n00201", "blut": "b03100310", "satz": "§rVAMPIR\n§rNacht – gestärkt\n§r+1,6 Schaden · +4 % Tempo · 14 % Lebensraub\n"
       "§rnächster Tropfen verfliegt in 1:55\n§rFledermaus – das Blut trägt dich noch 0:45\n§rBlutstufe 1 · noch 18 Tropfen"}
GROUP = friends((1, 1, 0, 1000, "c", "a", "§6 23 §fAlina", "§734 m"), (2, 0, 450, 1000, "g", "d", "§6 42 §cBruno", "§c30 s  §712 m"), (4, 0, 0, 1000, "x", "h", "§6 61 §fCedric", "§7Der Nether"),
                (3, 0, 1000, 1000, "x", "c", "§8Dora", "§8nicht da"))
TALE, ITEM = "Ein Banner im Wind. Von jetzt an\nist dies keine Wildnis mehr.", "§eStadtbanner\n§7Aufstellen gründet deine Siedlung.\nNur du kannst dein Banner abbauen."
MATCH, TOAST = "kaw:hudT§r§6Turnier §f2 : 1", f"kaw:toasta^{ICON}§6Bestiarium  §72/3\n§fAuge in Auge: Kuno von Rabenfels, der Raubritter"
#: Was sanft kommt und geht, hat vorn sein Zeichen (core/screen.js, `raise`): a^ klein, b^ groß wie am Fernseher
CHAPTER = ("§rK A P I T E L   I\n§rEin neues Königreich\n§r§oNiemand bezwingt sechs Drachen allein. Such dir ein Stück Land, pflanze dort dein Banner – und gewinne den Ersten, der dir sein Schwert anvertraut.§r\n\n"
           "§pDein Ziel: Gründe eine Siedlung und heuere deinen ersten Getreuen an")
SPOKEN = "§r§oAnni, der Troll. Hier stimmt\netwas nicht. Hier stimmt etwas\nnicht. Hier stimmt … etwas nicht."

#: Name -> (Nachrichten, Aktionsleiste, Name des Gegenstands, Lage: „luft“ unter Wasser, „reiten“ (Herzen des Reittiers), „kreativ“, „zuschauer“, Sekunde einer Szene)
SCENES = {
    "Erster Abend": ([schirm.state(held=schirm.hero(3, 650, 700), satz=schirm.rows(3, "", "+40", "noch 85"), neu="n10000")], "", ""),
    "Kampf": ([schirm.state(zauber="z1s0500earth......3", **HERO, **rows(20, 18, 23), magie=MANA), MATCH], TALE, ITEM),
    "Alles voll": ([schirm.state(held=schirm.hero(1000, 0, 100, 8), satz=schirm.rows(1000, "165 Punkte frei"), **rows(100, 40, 80, "w"), magie=schirm.magic(1000, 1000, "second_wind"),
                                 zauber="z1s1000frost......5"), f"{MATCH}\n§r§7noch zwei Hiebe", "kaw:kombok120§65er-Kombo"], TALE, ITEM),
    "Ein Ziel ist nah": ([schirm.state(held=schirm.hero(127, 254, 400), satz=schirm.rows(127, "98 Punkte frei", "+140", "noch 1.235", "Noch 2 Stufen: Wirbelwind"), neu="n11000")], TALE, ITEM),
    "Kleine Fassung": ([schirm.state(held=schirm.hero(7, 154, 300, 1), satz=schirm.rows(7, "1 Punkt frei", "+40", "noch 85"), neu="n10000"), GROUP.replace("gruppeg1", "gruppeg0")], TALE, ITEM),
    "Schlichte Leisten": (["kaw:leistel11c203000a01000§rHeerhaufen von Rabenfels: 7 von 10", schirm.state(**HERO, **rows(47))], "", ""),
    "Marken im Fach": (["kaw:markenm1a0b00000h100001000", schirm.state(**HERO, **rows(47, 0, 23), magie=MANA)], "", ""),
    "Vampir": ([schirm.state(magie=MANA, **VAMPIRE, **rows(47, 0, 23))], "", ""),
    "Fledermaus": ([schirm.state(**BAT, **rows(47, 0, 23))], "", ""),
    "Eigene Wirkungen": ([schirm.state(**HERO, **rows(20), magie=MANA, wirk="w200000120000002")], "", ""),
    "Alle Wirkungen und eine Meldung": ([TOAST, schirm.state(**HERO, dunU="sand5", dunZ="§e4:50", wirk="w" + "2" * 15)], "", ""),
    "Vergiftet": ([schirm.state(**HERO, **rows(47, 12, 23, "v"), magie=MANA)], "", ITEM),
    "Verdorrt": ([schirm.state(**HERO, **rows(61, 0, 34, "w"), magie=MANA)], "", ""),
    "Durchgefroren": ([schirm.state(**HERO, **rows(47, 0, 23, "y"), evS="schnee")], "", ""),
    "Ein Treffer, zu wenig Mana": ([schirm.state(**HERO, **rows(47, 0, 23), weh="w10300", magie=schirm.magic(6, 60, "sprint", cost=15))], "", ""),
    "Unter Wasser": ([schirm.state(**HERO, **rows(47, 8, 23), magie=schirm.magic(37, 60, "whirlwind", 0.4, 12, above=2))], TALE, ITEM, "luft"),
    "Auf dem Pferd": ([schirm.state(**HERO, **rows(47, 0, 23), magie=schirm.magic(37, 60, above=3))], "", ITEM, "reiten"),
    "Auf dem Drachen": ([schirm.state(**HERO, **rows(47, 8, 23), magie=schirm.magic(37, 60, above=2), ritt="m10x0340n0152")], TALE, ITEM, "reiten"),
    "Auf dem Drachen unter Wasser": ([schirm.state(**HERO, **rows(47, 8, 23), magie=schirm.magic(37, 60, above=3), ritt="m01x0340n0152"), MATCH], TALE, ITEM, "reiten,luft"),
    "Kreativ": ([schirm.state(**HERO, magie=schirm.magic(37, 60, "whirlwind", above=0)), MATCH], TALE, ITEM, "kreativ"),
    "Zuschauer": ([schirm.state(evS="rot")], TALE, "", "zuschauer"),
    "Kapitel": ([f"kaw:kartea^{CHAPTER}", schirm.state(**HERO)], "", ""),
    "Kapitel groß": ([f"kaw:karteb^{CHAPTER}", schirm.state(**HERO)], "", ""),
    "Warteraum": (["kaw:karteb^§rAllein oder gemeinsam?\n§r2 von 3 sind bereit\n§rHier geschieht euch nichts."], "", ""),
    "Erzähler": ([f"kaw:worta^{SPOKEN}", schirm.state(**HERO, **rows(47, 8, 23), magie=MANA)], "", ""),
    "Erzähler groß": ([f"kaw:wortb^{SPOKEN}", schirm.state(**HERO, **rows(47, 8, 23), magie=MANA)], "", ""),
    "Titel groß": (["kaw:titelb^§r§cAnni der Troll 2.0\n§r§7Jetzt mit noch mehr Fehlern!", schirm.state(**HERO, **rows(47, 0, 27, "v"))], "", ""),
    "Titel und Gruppe": (["kaw:titela^§r§cAnni der Troll 2.0\n§r§7Jetzt mit noch mehr Fehlern!", GROUP, schirm.state(**HERO, **rows(47, 0, 27, "v"))], "", ""),
    "Meldung groß": ([f"kaw:toastb^{ICON}§eFortschritt erzielt!\n§fDie Wilde Jagd", schirm.state(**HERO, **rows(47, 0, 27), dunV="halb", dunU="sand5", dunZ="§e4:50")], "", ""),
    "Meldung und Sanduhr": ([TOAST, schirm.state(**HERO, **rows(47, 0, 27), dunV="halb", dunU="sand5", dunZ="§e4:50")], "", ""),
    "Am Boden": (["kaw:bodenh0x1000§rDu bist gefallen\n§r27\n§rWarte auf Hilfe\n§r§7Ducken: aufgeben", schirm.state(**rows(1, 0, 27))], "", ""),
    "Hilfe naht": (["kaw:bodenh1x0350§rDu bist gefallen\n§r27\n§r§aJemand hilft dir auf", schirm.state(**rows(1, 0, 27))], "", ""),
    "Helfer": (["kaw:hilfeh110450§aDu hilfst Bert auf …", schirm.state(**rows(47, 0, 27, "y"), evS="schnee")], "", ""),
    "Soldat im Blick": (["kaw:soldats110400§r§6★★ Hauptmann Friedrich\n§rStufe 12\n§r120 / 300", schirm.state(**rows(47))], "", ""),
    "Kombo-Schlag": (["kaw:kombok111§eKombo-Schlag!", schirm.state(**rows(47))], "", ""),
    "Fernrohr": (["kaw:blickk20x0350§bDer Drache\n§7Segen: Sprungkraft\n§7Schon auf deiner Sternkarte", schirm.state(**rows(47, 0, 27))], "", ""),
    "Fernrohr groß": (["kaw:blickg20x0350§bDer Drache\n§7Segen: Sprungkraft\n§7Schon auf deiner Sternkarte", schirm.state(**rows(47, 0, 27))], "", ""),
    "Leerer Himmel": (["kaw:blickk10x1000§9Heute Nacht zeigt sich kein Sternbild\n§7Vielleicht morgen – in mondlosen Nächten oft sogar zwei\n§r", schirm.state(**rows(47, 0, 27))], "", ""),
    "Zusehen": (["kaw:blickk01x0352§rDu siehst Bert zu\n§r\n§7Ducken: der Nächste – Springen: heim", schirm.state(dunU="sand5", dunZ="§e4:50")], "", "", "zuschauer"),
    "Tarot": ([schirm.state(**HERO, evS="rot", evT="hanged_man")], "", ""),
    "Zusehen groß": (["kaw:blickg01x0352§rDu siehst Bert zu\n§r\n§7Ducken: der Nächste – Springen: heim", schirm.state(dunU="sand5", dunZ="§e4:50")], "", "", "zuschauer"),
    "Intro": (["kaw:introk0§r§8Ducken oder springen: überspringen\n§rVor langer Zeit, als die Drachen noch über den Reichen kreisten,\nschworen fünf Könige einen Eid."], "", ""),
    "Intro groß": (["kaw:introg0§r§8Ducken oder springen: überspringen\n§rVor langer Zeit, als die Drachen noch über den Reichen kreisten,\nschworen fünf Könige einen Eid."], "", ""),
    "Titelbild": (["kaw:introk1§r\n§r"], "", ""),
}


def draw(rp: Path, name: str, wide: int, high: int, kind: str, zoom: float) -> tuple:
    messages, bar, item, *more = SCENES[name]
    # (was sanft kommt, steht erst nach einer Weile ganz da)
    how, seconds = set(more[0].split(",")) if more else set(), more[1] if len(more) > 1 else 3 if any("^" in message[:12] for message in messages) else 0.5
    survival = not {"kreativ", "zuschauer"} & how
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
    return one.paint(image, seconds), one.problems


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
