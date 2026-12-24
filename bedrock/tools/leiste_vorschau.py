#!/usr/bin/env python3
"""Zeichnet die Heldenleiste, wie sie am PC neben Schnellleiste, Hunger, Erfahrung und Atemblasen steht: leiste_vorschau.py ALT NEU BILD.png

ALT und NEU sind gebaute Pakete (ALT darf „-“ sein). Je Lage ein Bildpaar, heute links, neu rechts, in Bildpunkten der Oberfläche (dreifach vergrößert).
Was das Spiel selbst zeichnet, steht hier nur angedeutet, aber an seinem Platz: gerechnet aus ui/hud_screen.json (Schnellleiste 23,5 bis 1,5 über dem
Rand, Erfahrung 31 bis 26, Herzen ab 41, links bei −91, rechts bis +91). Zum Schluss prüft es, dass sich nichts überlappt."""
import json
import re
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import anzeige_schau as schau  # noqa: E402

S = schau.S
WIDE, HIGH = 480, 92
PIECES, SHADE = [1, 2, 4, 8, 16, 32, 15], [1, 2, 4, 8, 1]


def bar(share, sizes=PIECES, first=0):
    """Wie `bar` in scripts/hero/hud.js."""
    whole, last, out = sum(sizes), len(sizes) - 1, ""
    left = round(max(0, min(1, share)) * whole)
    if left > whole - sizes[last]:
        left, out = left - sizes[last], f"§0§{first + last + 1:x}"
    return out + "".join(f"§0§{first + i + 1:x}" for i in range(last) if left >> i & 1)


def titles(s, old):
    """Die Nachrichten einer Lage, wie hero/hud.js sie schickt (bis 23.12. und danach)."""
    life, most, armor = s["life"], s.get("max", 20), s.get("armor", 0)
    compact, gold, ill = most > 40 or armor > 20, s.get("gold", 0), s.get("ill", "")
    layer = lambda n: ((n - 1) // 20, (n - 1) % 20 + 1) if n else (0, 0)  # noqa: E731
    mana, rest = s.get("mana"), s.get("rest", 0)
    if old:
        out = [f"hudS{int('level' in s)}", f"hudL§e{s.get('level', '')}", f"hudX{round(s.get('xp', 0) * 80):02d}", f"hudP{s.get('hint', '')}", f"hudD{s.get('deaths', '')}", f"hudW{int(mana is not None)}"]
        if mana:
            out += [f"hudM{round(mana[0] / mana[1] * 80):02d}", f"hudN§b{mana[0]}§7/{mana[1]}", f"hudA{s.get('ability', 'none')}{'_rest' if rest else ''}", f"hudR{f'§e{rest}' if rest else ''}"]
        if compact:
            (a, b), (c, d) = layer(life), layer(armor)
            hearts = str(life / 2).removesuffix(".0")
            sick = {"g": "gift", "d": "dorr", "f": ""}.get(ill, "")
            out += [f"hudH{f'{sick}_20' if sick else f'{a}_{b:02d}'}", f"hudC§c{hearts}" + (f"§6+{(gold + 1) // 2}" if gold else ""), f"hudG{f'{c}_{d:02d}' if armor else 'aus'}", f"hudQ§7{armor or ''}"]
        return ["kaw:" + t for t in out], compact
    out = [f"hudL§e{s['level']}", f"hudP{bar(s['xp'])}§r{s['hint']}{'  ' + s['deaths'] if s.get('deaths') else ''}"] if "level" in s else []
    if mana:
        shade = bar(rest / s.get("rests", rest or 1), SHADE, len(PIECES)) if rest else ""
        out += [f"hudA{s.get('ability', 'mana')}", f"hudW{bar(mana[0] / mana[1])}{shade}§r§b{mana[0]}§7/{mana[1]}{f'  §e{rest} s' if rest else ''}"]
    if compact:
        out += [f"hudH{ill}{life:03d}"] + ([f"hudK{gold:02d}"] if gold else []) + ([f"hudG{armor:02d}"] if armor else [])
    return ["kaw:" + t for t in out], compact


def icon(pen, x, y, color, part=1.0, shape="heart"):
    """Angedeutet, was das Spiel selbst zeichnet."""
    rows = {"heart": (".##.##.", "#######", "#######", "#######", ".#####.", "..###..", "...#..."), "food": ("...###.", "..#####", "..#####", "..####.", ".####..", "##.....", "#......"),
            "air": ("..###..", ".#...#.", "#..#..#", "#.....#", "#.....#", ".#...#.", "..###.."), "plate": ("##...##", "#######", "#######", ".#####.", ".#####.", ".#####.", ".#####.")}[shape]
    for j, row in enumerate(rows):
        for i, c in enumerate(row):
            if c == "#":
                px, py = x + 1 + i, y + 1 + j
                pen.rectangle((round((px - 1) * S), round((py - 1) * S), round((px + 2) * S) - 1, round((py + 2) * S) - 1), (12, 10, 12))
    for j, row in enumerate(rows):
        for i, c in enumerate(row):
            if c == "#":
                px, py = x + 1 + i, y + 1 + j
                pen.rectangle((round(px * S), round(py * S), round((px + 1) * S) - 1, round((py + 1) * S) - 1), color if (i + 1) / 7 <= part or part >= 1 else (58, 40, 44))


def scene(rp, s, old, width=WIDE):
    """Eine Lage: Bild und die Rechtecke, die sich nicht überdecken dürfen."""
    book = {}
    for file in (rp / "ui").glob("*.json"):
        if not file.name.startswith("_"):
            content = json.loads(file.read_text(encoding="utf-8"))
            book.setdefault(content.pop("namespace"), {}).update(content)
    sent, compact = titles(s, old)
    kind = s.get("art", "tastatur")
    world = {"#hud_title_text_string": "", "#hud_visible_centered": kind == "tastatur", "#hud_visible_centered_touch": kind == "tippen", "#hud_visible_not_centered": kind == "handy"}
    root = schau.Control("bild@hud.root_panel", {"size": ["100%", "100%"]}, {}, None, book)
    parts = [(root, (0, 0, width, HIGH))]
    if old:
        parts.append((schau.Control("mitte@kaw_held.mitte" + ("_tippen" if kind == "tippen" else ""), {}, {}, None, book), (width / 2 - (100 if kind == "tippen" else 90), HIGH - 50, 200 if kind == "tippen" else 180, 50)))
    for title in ["", *sent]:
        for _ in range(6):
            if not any([schau.frame(part, {**world, "#hud_title_text_string": title}) for part, _ in parts]):
                break
    image = Image.new("RGBA", (width * S, HIGH * S), (0, 0, 0, 255))
    pen, middle = ImageDraw.Draw(image), width / 2
    for y in range(HIGH * S):                                              # Himmel, Schnee, Wiese: Lesbar muss es vor allem sein
        k = y / (HIGH * S)
        pen.line((0, y, width * S, y), tuple(round(a + (b - a) * k) for a, b in zip(s.get("sky", (150, 190, 235)), s.get("ground", (92, 128, 70)))))
    boxes, up, half = [], lambda v: HIGH - v, 101 if kind == "tippen" else 91  # noqa: E731
    # Schnellleiste, Erfahrung und Stufe
    pen.rectangle([round(v * S) for v in (middle - half, up(23.5), middle + half, up(1.5))], (24, 22, 26), (6, 6, 8), S)
    for i in range(9):
        pen.rectangle([round(v * S) for v in (middle - 88 + 20 * i, up(20.5), middle - 72 + 20 * i, up(4.5))], (70, 68, 72), (112, 110, 116), 1)
    pen.rectangle([round(v * S) for v in (middle - half, up(31), middle + half, up(26))], (20, 32, 14), (6, 10, 6), S)
    pen.rectangle([round(v * S) for v in (middle - half + 1, up(30), middle - half + 1 + 2 * half * 0.4, up(27))], (126, 214, 60))
    number = str(s.get("vanilla_level", 12))
    schau.write(image, "§a" + number, middle - 3 * len(number), up(40), outline=True)
    boxes += [("Schnellleiste", (middle - half, up(23.5), 2 * half, 22)), ("Erfahrung", (middle - half, up(31), 2 * half, 5)), ("Stufe des Spiels", (middle - 3 * len(number), up(40), 6 * len(number), 9))]
    for i in range(10):
        icon(pen, middle + half - 9 - 8 * i, up(41), (196, 118, 52), 1 if i < 7 else 0, "food")
        if s.get("air"):
            icon(pen, middle + half - 9 - 8 * i, up(51), (120, 190, 240), 1 if i < 6 else 0, "air")
    boxes.append(("Hunger", (middle + half - 81, up(41), 81, 9)))
    for k in range(s.get("mount", 0)):                                     # Reittier: Herzen darüber
        for i in range(10):
            icon(pen, middle + half - 9 - 8 * i, up(51 + 10 * k), (214, 96, 40))
        boxes.append(("Reittier", (middle + half - 81, up(51 + 10 * k), 81, 9)))
    if s.get("air"):
        boxes.append(("Atem", (middle + half - 81, up(51), 81, 9)))
    if not compact:
        for k in range((s.get("max", 20) + 19) // 20):
            for i in range(10):
                icon(pen, middle - half + 8 * i, up(41 + 10 * k), (220, 40, 44), max(0, min(1, (s["life"] - 20 * k - 2 * i) / 2)))
        for i in range(10 if s.get("armor") else 0):
            icon(pen, middle - half + 8 * i, up(51 + 10 * ((s.get("max", 20) - 1) // 20)), (200, 204, 212), max(0, min(1, (s["armor"] - 2 * i) / 2)), "plate")
    if s.get("item"):
        schau.write(image, s["item"], middle - len(s["item"]) * 2.8, up(74))
    drawing = []
    for part, box in parts:
        schau.collect(part, box, 0, drawing)
    for _, _, control, box, clip in sorted(drawing, key=lambda d: d[:2]):
        schau.paint(control, box, image, rp, clip)
        if control.props.get("type") == "label" and control.bag.get("#text") and clip is None or control.props.get("type") == "image" and re.search(r"hud/(plate|leben|gold|ruestung|hearts|armor)", str(control.bag.get("#texture", control.props.get("texture")))):
            boxes.append((control.name, box))
    return image, boxes


SCENES = [
    ("Erster Abend: gewohnte Herzen", {"life": 17, "armor": 11, "level": 3, "xp": 0.35, "hint": "§7noch 85"}),
    ("30 Herzen, viel Rüstung, Fähigkeit ruht", {"life": 47, "max": 60, "armor": 27, "level": 48, "xp": 0.62, "hint": "§a3 Punkte frei", "deaths": "§7\ue300 4", "mana": (37, 60), "ability": "whirlwind", "rest": 12, "rests": 30}),
    ("Goldene Herzen, vergiftet, unter Wasser", {"life": 33, "max": 50, "armor": 34, "gold": 9, "ill": "g", "air": True, "level": 120, "xp": 0.9, "hint": "§e+40", "mana": (12, 80), "ability": "mana", "sky": (40, 84, 130), "ground": (24, 52, 84)}),
    ("Auf dem Drachen im Schnee, 55 Herzen, fast tot", {"life": 5, "max": 110, "armor": 62, "mount": 3, "level": 1000, "xp": 1, "hint": "§6in 3 Stufen: Wirbelwind", "mana": (100, 100), "ability": "war_cry", "sky": (236, 242, 250), "ground": (214, 224, 236)}),
    ("Verdorrt, keine Rüstung", {"life": 78, "max": 200, "armor": 0, "ill": "d", "level": 700, "xp": 0.05, "hint": "§7noch 128.450", "sky": (60, 24, 24), "ground": (36, 14, 14)}),
    ("Hundert Herzen, gewohnte Leisten des Handys", {"life": 200, "max": 200, "armor": 45, "gold": 8, "level": 48, "xp": 0.62, "hint": "§a3 Punkte frei", "mana": (37, 60), "ability": "whirlwind", "art": "tippen"}),
    ("Durchgefroren, Bildschirm geteilt (schmal)", {"life": 38, "max": 60, "armor": 22, "ill": "f", "level": 48, "xp": 0.62, "hint": "§a3 Punkte frei", "mana": (37, 60), "ability": "whirlwind", "narrow": 320}),
]


def overlaps(boxes):
    found = []
    for i, (a, (x, y, w, h)) in enumerate(boxes):
        for b, (u, v, m, n) in boxes[i + 1:]:
            if min(x + w, u + m) - max(x, u) > 0.6 and min(y + h, v + n) - max(y, v) > 0.6 and not (a in ("grund", "zahl", "satz") and b in ("grund", "zahl", "satz")):
                found.append(f"{a} über {b}")
    return found


def main():
    packs = [None if a == "-" else Path(a) / "rp" for a in sys.argv[1:3]]
    pad, head = 8, 15
    sheet = Image.new("RGBA", ((WIDE * S + pad) * sum(p is not None for p in packs) + pad, (HIGH * S + head * 2 + pad) * len(SCENES) + pad + 24), (30, 30, 34, 255))
    x, faults = pad, 0
    for k, rp in enumerate(packs):
        if rp is None:
            continue
        for i, (name, s) in enumerate(SCENES):
            schau.problems.clear()
            image, boxes = scene(rp, s, k == 0, s.get("narrow", WIDE))
            y = pad + 24 + i * (HIGH * S + head * 2 + pad)
            ImageDraw.Draw(sheet).text((x + 4, y), f"{'HEUTE' if k == 0 else 'NEU'} – {name}", (236, 232, 220), schau.ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 18))
            sheet.alpha_composite(image, (x, y + head * 2 - 4))
            wrong = overlaps(boxes)
            print(f"{'heute' if k == 0 else 'neu  '} {name}: " + (", ".join(wrong) if wrong else "nichts überlappt") + (f" !! {sorted(set(schau.problems))[:3]}" if schau.problems else ""))
            faults += k == 1 and len(wrong) + len(schau.problems)
        x += WIDE * S + pad
    sheet.convert("RGB").save(sys.argv[3])
    sys.exit(1 if faults else 0)


if __name__ == "__main__":
    main()
