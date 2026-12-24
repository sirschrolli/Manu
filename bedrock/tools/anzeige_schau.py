#!/usr/bin/env python3
"""Zeichnet unsere Anzeigen am Bildschirm ohne Spiel: anzeige_schau.py PAKET BILD.png [--teil mitte|mitte_tippen|handy|…] [--breite 480 --hoehe 270] TITEL…

Baut aus rp/ui/kaw_*.json und hud_screen.json den Baum der Steuerelemente, schickt die TITEL einen nach dem anderen durch (so, wie core/screen.js es im Spiel tut),
rechnet dabei die Bindungen Bild für Bild aus – auch „visibility_changed“ – und malt, was am Ende zu sehen wäre. Gerechnet und gemalt wird mit dem gemeinsamen
Modell (tools/kaw/jsonui.py: gemessene Regeln, am ersten Foto geeicht); hier stehen nur noch die Namen, unter denen andere Werkzeuge es benutzen."""
import argparse
import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont  # noqa: F401  (ImageFont benutzt leiste_vorschau.py)

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw import jsonui  # noqa: E402

#: so viele Bildpunkte je Punkt der Oberfläche
S = 3
COLORS = {k: f"#{v}" for k, v in jsonui.COLORS.items()}
#: Was auf dem Gerät anders aussähe, als es gemeint ist (Texte; leeren mit .clear())
problems = jsonui.trouble
load_signs, wide = jsonui.load_signs, jsonui.wide
_brushes = {}


def Control(name, props, scope, parent, book):  # noqa: N802
    """Baut ein Steuerelement samt Kindern. `book`: Namensraum -> Bausteine, wie sie in den Dateien stehen."""
    screens = jsonui.Screens()
    for space, content in book.items():
        for key, own in content.items():
            if isinstance(own, dict):
                screens.add(space, key, own)
    return jsonui.grow(screens, name, props, dict(scope), "hud", parent)


def frame(root, world):
    """Ein Bild: alle Bindungen einmal, von oben nach unten."""
    return jsonui.frame(root, world)


def text_size(_, text, scale):
    return jsonui.spoken(str(text), None, scale)


def measure(c, w, h):
    """Größe eines Steuerelements in einem Feld von w × h."""
    return jsonui.size_of(c, w, h)


def collect(c, box, layer, out, clip=None):
    """Sammelt, was zu zeichnen ist, als (Schicht, Reihenfolge, Element, Feld, Ausschnitt). `box`: wo das Element selbst steht."""
    jsonui.measure(c, box, size=box[2:])
    for z, node, _, cut in jsonui.items(c, layer, clip=clip):
        out.append((z, len(out), node, node.box, cut))


def paint(c, box, image, rp, clip=None):
    """Malt ein einzelnes Element (nicht seine Kinder)."""
    brush = _brushes.setdefault((str(rp), S), jsonui.Painter(rp, S))
    brush.one(image, c, c.shade, clip or (-1e6, -1e6, 1e6, 1e6))
    problems.extend(sorted(brush.problems - set(problems)))
    brush.problems.clear()


def write(image, text, x, y, w=0, scale=1, align="left", rp=None, outline=False):
    """Schreibt mit Schatten, in den Farben des Texts; eigene Zeichen (font/glyph_E?.png) als Bild."""
    jsonui.write(image, text, x, y, w, scale, align, rp, outline, S)


def main():
    p = argparse.ArgumentParser()
    p.add_argument("paket")
    p.add_argument("bild")
    p.add_argument("titel", nargs="*")
    p.add_argument("--teil", default="kaw_held.mitte")
    p.add_argument("--groesse", default="180x50", help="Größe des Feldes, in dem es hängt (unten Mitte)")
    p.add_argument("--breite", type=int, default=480)
    p.add_argument("--hoehe", type=int, default=270)
    a = p.parse_args()
    rp = Path(a.paket) / "rp"
    load_signs(rp)
    book = {}
    for file in (rp / "ui").glob("*.json"):
        if file.name.startswith("_"):
            continue
        content = json.loads(file.read_text(encoding="utf-8"))
        book.setdefault(content.pop("namespace"), {}).update(content)
    root = Control(f"wurzel@{a.teil}", {}, {}, None, book)
    for title in ["", *a.titel]:               # am Anfang steht kein Titel da
        for _ in range(6):                     # so viele Bilder zeichnet das Spiel mindestens, bis der nächste kommt
            if not frame(root, {"#hud_title_text_string": title.replace("\\n", "\n")}):
                break
    image = Image.new("RGBA", (a.breite * S, a.hoehe * S), (104, 142, 96, 255))
    pen = ImageDraw.Draw(image)
    w, h = (int(v) for v in a.groesse.split("x"))
    x = (a.breite - w) / 2 if w < a.breite else 0
    y = a.hoehe - h if h < a.hoehe else 0
    # Schnellleiste, Erfahrungsleiste und die gewohnten Reihen als graue Felder
    middle = a.breite / 2
    for box, color in (((middle - 91, a.hoehe - 22, middle + 91, a.hoehe), "#3b3b3bcc"), ((middle - 91, a.hoehe - 29, middle + 91, a.hoehe - 24), "#5c8a2fcc"),
                       ((middle + 10, a.hoehe - 39, middle + 91, a.hoehe - 30), "#7a5a3acc")):
        pen.rectangle([v * S for v in box], color)
    drawing = []
    collect(root, (x, y, w, h), 0, drawing)
    for _, _, control, box, clip in sorted(drawing, key=lambda d: d[:2]):
        paint(control, box, image, rp, clip)
    image.save(a.bild)
    for problem in sorted(set(problems)):
        print("!!", problem)
    print(f"{len(list(root.walk()))} Steuerelemente, {len(set(problems))} Fehler")


if __name__ == "__main__":
    main()
