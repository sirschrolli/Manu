#!/usr/bin/env python3
"""Zeichnet unsere gemalten Fenster (Hauptmenü, Talentbaum, Zubehör, Listen …) ohne Spiel.

fenster.py PAKET PROTOKOLL ZIEL [--sprache de_DE] [--nur TEIL] [--nr 3,7] [--maus X,Y] [--bilder fernseher,pc] [--groesse normal|big|huge] [--pruefen] [--zaehlen]

Nimmt echte Formulardaten aus dem Protokoll einer Probe (Zeilen „[KAW] AUGE …“ von tests/lib/augen.js), rechnet die Oberfläche aus rp/ui nach
(tools/kaw/jsonui.py) und schreibt je Fenster und Bildschirm ein Bild ZIEL_<Nummer>_<Bildschirm>.png. `--maus`: Dort (in Oberflächenpunkten des Fensters) steht
der Mauszeiger, `--groesse`: in dieser Größe statt der im Protokoll (hero/look.js), `--zaehlen`: nur, aus wie vielen Bausteinen jedes Fenster besteht. Gerechnet und
gemalt wird mit dem gemeinsamen Modell – auch, was auf dem Gerät schiefginge. Mojangs Bausteine und Bilder werden nur gelesen (BEDROCK_SAMPLES)."""
import argparse
import os
import re
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).parent))
import augen                                                                              # noqa: E402
from kaw import jsonui                                                                     # noqa: E402

SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples")) / "resource_pack"
ART = Path(os.environ["SPIELBILDER"]) if os.environ.get("SPIELBILDER") else None
#: Bildschirm in echten Punkten und Vergrößerung der Oberfläche: So groß stellt das Spiel sie von sich aus ein (Fernseher und Full HD 960 x 540, WQHD 853 x 480)
SCREENS = {"fernseher": (1920, 1080, 2), "pc": (2560, 1440, 3), "klein": (1366, 768, 3), "eng": (1680, 1050, 4), "handy": (2340, 1080, 4.5)}
SIZES = {"normal": "§1", "big": "§2", "huge": "§3"}
#: So lang ist das Kennzeichen vor der Größe; so lang mit Größe und Fensterart
LEAD = len(jsonui.VEIL)
KIND = LEAD + 6
#: So deutlich muss sich das Kreuz zum Schließen abheben (Mojangs dunkles auf unserem Nachtblau: 1,7 : 1; über der Welt beim Zauberkreis steht es ohne eigenen Grund)
CLEAR = 2.5


class Painter:
    def __init__(self, pack: Path, code="de_DE"):
        self.rp, self.book = pack / "rp", augen.texts(pack, code)
        self.screens = jsonui.Screens(SAMPLES / "ui", self.rp / "ui")
        self.pictures = {}
        jsonui.load_signs(self.rp)                                                # schon zum Messen, nicht erst zum Malen

    words = staticmethod(jsonui.spoken)

    # ------------------------------------------------------------------------------------------------ Bilder
    def picture(self, path: str):
        """Bilder unserer Pakete, dann Mojangs, dann die des Spiels (nur zum Ansehen: Ordner mit item/ und block/)."""
        if path not in self.pictures:
            name = path.replace("textures/items/", "item/").replace("textures/blocks/", "block/")
            places = [self.rp / f"{path}.png", self.rp / f"{path}.tga", SAMPLES / f"{path}.png", SAMPLES / f"{path}.tga"]
            if ART:
                places += [ART / f"{name}.png", ART / f"{re.sub('_(standby|uncast|item)$', '', name)}.png"]
            found = next((f for f in places if f.exists()), None)
            image = Image.open(found).convert("RGBA") if found else None
            if image and found.is_relative_to(ART or "/-") and image.height > image.width:
                image = image.crop((0, 0, image.width, image.width))
            if image is None and not path.startswith("textures/kaw/"):               # ein Bild des Spiels, das hier niemand hat: ein graues Feld
                image = Image.new("RGBA", (16, 16), (150, 150, 170, 255))
            self.pictures[path] = image
        return self.pictures[path]

    # ------------------------------------------------------------------------------------------------ Fenster
    def build(self, form: dict, root=jsonui.ROOT):
        node = jsonui.grow(self.screens, f"fenster@{root}", {}, {}, root.split(".")[0])
        jsonui.bind(node, form)
        self.speak(node)
        return node

    def speak(self, node):
        """Feste Texte sind Schlüssel; das Spiel setzt sie ein."""
        text = node.get("text", "")
        if text and not text.startswith("#"):
            node.own = {**node.own, "text": self.book.get(text, text)}
        for child in node.children:
            self.speak(child)

    def paint(self, form: dict, screen: str, mouse=None) -> tuple:
        wide, high, zoom = SCREENS[screen]
        root = self.build(form)
        jsonui.measure(root, (0, 0, wide / zoom, high / zoom), self.words)
        page = next((n for n in root.walk() if n.fresh), root)                    # das Fenster selbst: die Seite, die der Verteiler erzeugt hat
        x, y, w, h = page.box
        canvas = Image.new("RGBA", (wide, high), (96, 122, 92, 255))
        ImageDraw.Draw(canvas).rectangle((0, 0, wide, high * 0.45), fill=(126, 160, 206, 255))
        if x < 0 or y < 0:
            print(f"!! {screen}: Das Fenster ragt über den Bildschirm ({w} x {h} auf {wide / zoom:.0f} x {high / zoom:.0f})")
        shown = list(jsonui.walk(root))
        hovered = None
        if mouse:
            mx, my = x + mouse[0], y + mouse[1]
            hits = [(z, i, n) for i, (n, z) in enumerate(shown) if n.get("type") == "button" and n.box[0] <= mx < n.box[0] + n.box[2] and n.box[1] <= my < n.box[1] + n.box[3]]
            hovered = max(hits, key=lambda t: t[:2])[2] if hits else None
        for node, _ in shown:                                                     # ein Knopf zeigt nur das Kind seines Zustands
            if node.get("type") == "button":
                states = {k: node.get(f"{k}_control", "") for k in ("default", "hover", "pressed", "locked")}
                now = states["hover"] if node is hovered else states["default"]
                for child in node.children:
                    if child.name in {v for v in states.values() if v} and child.name != now:
                        child.visible = False
        brush = jsonui.Painter(self.rp, zoom, [SAMPLES])                          # (wie Mojangs Rollbalken geteilt sind, steht neben ihren Bildern)
        brush.picture = self.picture
        brush.paint(canvas, root)
        for line in sorted(brush.problems | set(jsonui.trouble)):
            print("!!", line)
        jsonui.trouble.clear()
        return canvas.convert("RGB"), root, [n for n, _ in jsonui.walk(root)]

    def tight(self, form: dict) -> list:
        """Texte, die länger sind als ihre Fläche – in jedem Zustand, auch wenn die Maus auf irgendeinem Knopf steht. Was sich rollen lässt, darf länger sein. Dazu Wörter,
        die breiter sind als ihre Zeile: Das Spiel bricht sie mitten durch („Advancement/s“ auf einer Kachel, ein langer Spielername im Knopf)."""
        root, out = self.build(form), []
        jsonui.measure(root, (0, 0, 960, 540), self.words)
        for node, _ in jsonui.walk(root):
            if node.get("type") == "label" and jsonui.said(node) and node.parent and not node.name.startswith("name_"):
                x, y, w, h = node.box
                px, py, pw, ph = node.parent.box
                text, scale = jsonui.said(node), node.get("font_scale_factor", 1) or 1
                for word in re.split(r"[ \n]", str(text)) if w > 0 else ():
                    if len(jsonui.plain(word)) > 1 and not jsonui.OWN.search(word) and (wide := jsonui.width(word, scale)) > w + 1:
                        out.append((wide - w, f"bricht im Wort {node.path.rsplit('/', 2)[-2]}", jsonui.plain(word)))
                if node.get("max_size"):                                          # mehr Zeilen, als hier stehen dürfen: Das Spiel kürzt mit „…“
                    _, tall = self.words(text, w, node.get("font_scale_factor", 1) or 1)
                    if tall > h + 1:
                        out.append((tall - h, f"gekürzt {node.path.rsplit('/', 2)[-2]}", re.sub("§.", "", text).replace("\n", " / ")))
                if node.parent.get("clips_children"):                             # nur die erste Zeile soll zu sehen sein
                    continue
                if y + h > py + ph + 1 or x + w > px + pw + 1 or y < py - 1 or x < px - 1:
                    out.append((y + h - py - ph, node.path.split("/", 2)[-1], re.sub("§.", "", text).replace("\n", " / ")))
        return sorted(out, reverse=True)

    def cross(self, form: dict):
        """Wie deutlich hebt sich das Kreuz zum Schließen von seinem Grund ab (1 = gar nicht, 21 = weiß auf schwarz)? Am Handy führt oft nur das Kreuz sichtbar hinaus.
        Gelesen wird aus dem fertigen Bild: die Mitte des Knopfs gegen die Stellen links und rechts daneben. None: Das Fenster hat kein Kreuz."""
        image, _, nodes = self.paint(form, "fernseher")
        button = next((n for n in nodes if n.name == "kreuz"), None)
        if button is None:
            return None
        zoom, (x, y, w, h) = SCREENS["fernseher"][2], button.box
        look = lambda part: light(image.getpixel((round((x + w * part) * zoom), round((y + h / 2) * zoom))))
        mark, ground = look(0.5), (look(0.29) + look(0.71)) / 2
        return (max(mark, ground) + 0.05) / (min(mark, ground) + 0.05)


def light(color) -> float:
    """Leuchtdichte einer Farbe von 0 bis 1, wie sie das Auge gewichtet."""
    linear = [c / 12.92 if (c := v / 255) <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for v in color[:3]]
    return 0.2126 * linear[0] + 0.7152 * linear[1] + 0.0722 * linear[2]


def forms(log: Path, reader) -> list:
    """Die Fenster einer Probe als (wo, {„#title_text“, „#form_text“, buttons}), mit eingesetzten Texten."""
    out = []
    for view in augen.collect([log]):
        if view.get("k") != "fenster" or not view.get("grid"):
            continue
        rows, listed = [], view["grid"].startswith("§n")                           # nur in Listen gibt es Überschriften, Linien und bloßen Text
        for e in view.get("entries", []):
            kind = "header" if "header" in e else "divider" if "divider" in e else "label" if listed and not e.get("tap") else "button"
            rows.append({"text": reader.read(e.get("header") or e.get("text") or ""), "icon": e.get("icon"), "kind": kind})
        out.append((view.get("w", ""), {"#title_text": reader.read(view.get("title")), "#form_text": reader.read(view.get("body") or ""), "buttons": rows}))
    return out


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("paket", type=Path)
    p.add_argument("protokoll", type=Path)
    p.add_argument("ziel")
    p.add_argument("--sprache", default="de_DE")
    p.add_argument("--nur", default="")
    p.add_argument("--maus", default="")
    p.add_argument("--nr", default="")
    p.add_argument("--bilder", default="fernseher")
    p.add_argument("--groesse", choices=SIZES)
    p.add_argument("--pruefen", action="store_true", help="keine Bilder: nur nennen, welcher Text nicht in seine Fläche passt und wo das Kreuz zum Schließen kaum zu sehen ist")
    p.add_argument("--zaehlen", action="store_true", help="keine Bilder: nur, aus wie vielen Bausteinen jedes Fenster besteht")
    a = p.parse_args()
    painter = Painter(a.paket, a.sprache)
    reader = augen.Reader(augen.texts(a.paket, a.sprache))
    times = {"normal": 1, "big": 1.5, "huge": 2}[a.groesse or "normal"]
    mouse = tuple(float(v) * times for v in a.maus.split(",")) if a.maus else None
    crosses = {}
    for number, (where, form) in enumerate(forms(a.protokoll, reader)):
        title = f"{where}: {re.sub('§.', '', form['#title_text'])}".replace("\n", " – ")
        if a.nur and a.nur not in title or a.nr and str(number) not in a.nr.split(","):
            continue
        if a.groesse:
            mark = form["#title_text"]
            form["#title_text"] = f"{mark[:LEAD]}{SIZES[a.groesse]}{mark[LEAD + 2:]}"
        if a.zaehlen:
            print(number, title, len(form["buttons"]), "Knöpfe,", sum(1 for _ in painter.build(form).walk()), "Bausteine")
            continue
        if a.pruefen:
            tight = painter.tight(form)
            print(number, title, len(form["buttons"]), "Knöpfe,", f"{len(tight)} Texte zu lang" if tight else "alles passt")
            for more, where, text in tight[:4]:
                print(f"     {more:4.0f} Punkte zu viel: {where}: {text[:230]}")
            kind = form["#title_text"][:KIND]                                      # das Kreuz einmal je Fensterart, denn dafür wird gemalt
            if kind not in crosses:
                crosses[kind] = painter.cross(form)
                if crosses[kind] and crosses[kind] < CLEAR:
                    print(f"     Das Kreuz zum Schließen ist kaum zu sehen ({crosses[kind]:.1f} : 1, nötig {CLEAR} : 1)")
            continue
        for screen in a.bilder.split(","):
            image, *_ = painter.paint(form, screen, mouse)
            image.save(f"{a.ziel}_{number}_{screen}.png")
        print(number, title)


if __name__ == "__main__":
    main()
