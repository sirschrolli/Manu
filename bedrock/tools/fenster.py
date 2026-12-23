#!/usr/bin/env python3
"""Zeichnet unsere gemalten Fenster (Talentbaum, Zubehör) ohne Spiel.

fenster.py PAKET PROTOKOLL ZIEL [--sprache de_DE] [--nur TEIL] [--maus X,Y] [--groessen gross,mittel,klein]

Nimmt echte Formulardaten aus dem Protokoll einer Probe (Zeilen „[KAW] AUGE …“ von tests/lib/augen.js), rechnet die Oberfläche aus rp/ui nach
(tools/kaw/jsonui.py) und schreibt je Fenster und Größe ein Bild ZIEL_<Nummer>_<Größe>.png. `--maus`: Dort (in Oberflächenpunkten des Fensters) steht der
Mauszeiger. Die Schrift ist nur ungefähr; geprüft werden Lage, Größe, Bilder und ob ein Text in seine Fläche passt. Mojangs Bausteine und Bilder werden
nur gelesen (BEDROCK_SAMPLES)."""
import argparse
import os
import re
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, str(Path(__file__).parent))
import augen                                                                              # noqa: E402
from kaw import jsonui                                                                     # noqa: E402

SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples")) / "resource_pack"
ART = Path(os.environ["SPIELBILDER"]) if os.environ.get("SPIELBILDER") else None
#: Bildschirm in echten Punkten und Vergrößerung der Oberfläche
SCREENS = {"gross": (1920, 1080, 4), "mittel": (1920, 1080, 3), "klein": (1366, 768, 3), "wqhd": (2560, 1440, 5), "eng": (1680, 1050, 4)}
COLORS = {"0": "000000", "1": "0000AA", "2": "00AA00", "3": "00AAAA", "4": "AA0000", "5": "AA00AA", "6": "FFAA00", "7": "C6C6C6", "8": "555555", "9": "5555FF", "a": "55FF55",
          "b": "55FFFF", "c": "FF5555", "d": "FF55FF", "e": "FFFF55", "f": "FFFFFF", "g": "DDD605", "h": "E3D4D1", "i": "CECACA", "j": "443A3B", "m": "971607", "n": "B4684D",
          "p": "DEB12D", "q": "47A036", "s": "2CBAA8", "t": "21497B", "u": "9A5CC6", "v": "EB7114"}


class Painter:
    def __init__(self, pack: Path, code="de_DE"):
        self.rp, self.book = pack / "rp", augen.texts(pack, code)
        self.screens = jsonui.Screens(SAMPLES / "ui", self.rp / "ui")
        self.fonts, self.pictures, self.pages = {}, {}, {}

    # ------------------------------------------------------------------------------------------------ Schrift
    def lines(self, text: str, wide, factor: float) -> list:
        """Umbruch wie im Spiel: Liste von Zeilen aus (Zeichen, Farbe, fett, x)."""
        limit = None if wide is None else wide / factor + 0.01
        out, color, bold = [], "", False
        for part in text.split("\n"):
            row, x, word, start = [], 0, [], 0

            def flush():
                nonlocal row, x, word, start
                size = sum(w for *_, w in word)
                if limit is not None and row and x + size > limit:
                    out.append(row)
                    row, x = [], 0
                for c, col, b, w in word:
                    if limit is not None and x + w > limit and row:                  # ein Wort, länger als die Zeile
                        out.append(row)
                        row, x = [], 0
                    row.append((c, col, b, x))
                    x += w
                word = []

            i = 0
            while i < len(part):
                c = part[i]
                if c == "§" and i + 1 < len(part):
                    code = part[i + 1]
                    if code == "r":
                        color, bold = "", False
                    elif code == "l":
                        bold = True
                    elif code in COLORS:
                        color = COLORS[code]
                    i += 2
                    continue
                w = augen.pixels(c) + bold
                word.append((c, color, bold, w))
                if c == " ":
                    flush()
                i += 1
            flush()
            out.append(row)
        return out

    def words(self, text: str, wide, factor: float) -> tuple[float, float]:
        rows = self.lines(text, wide, factor)
        return max((r[-1][3] + augen.pixels(r[-1][0]) for r in rows if r), default=0) * factor, len(rows) * 10 * factor

    def font(self, size: int):
        if size not in self.fonts:
            self.fonts[size] = (ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", size), ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", size))
        return self.fonts[size]

    def glyph(self, c: str):
        page = f"{ord(c) >> 8:02X}"
        if page not in self.pages:
            file = self.rp / f"font/glyph_{page}.png"
            self.pages[page] = Image.open(file).convert("RGBA") if file.exists() else None
        sheet = self.pages[page]
        if sheet is None:
            return None
        cell, n = sheet.width // 16, ord(c) & 255
        return sheet.crop((n % 16 * cell, n // 16 * cell, n % 16 * cell + cell, n // 16 * cell + cell))

    def write(self, canvas, node, zoom, origin):
        text, factor = jsonui.said(node), node.get("font_scale_factor", 1) or 1
        x0, y0, wide, _ = node.box
        size = node.get("size", ["default", "default"])
        rows = self.lines(text, None if size[0] == "default" else wide, factor)
        tint = "%02X%02X%02X" % tuple(round(v * 255) for v in node.get("color", [1, 1, 1])[:3])
        pen, font = ImageDraw.Draw(canvas), self.font(max(6, round(8.2 * zoom * factor)))
        for number, row in enumerate(rows):
            if not row:
                continue
            long = (row[-1][3] + augen.pixels(row[-1][0])) * factor
            shift = (wide - long) / 2 if node.get("text_alignment", "left") == "center" else wide - long if node.get("text_alignment", "left") == "right" else 0
            for c, color, bold, x in row:
                px, py = origin[0] + (x0 + shift + x * factor) * zoom, origin[1] + (y0 + number * 10 * factor) * zoom
                if 0xE000 <= ord(c) < 0xF900:
                    picture = self.glyph(c)
                    if picture:
                        s = max(1, round(9 * factor * zoom))
                        canvas.alpha_composite(picture.resize((s, s)), (round(px), round(py)))
                    continue
                if node.get("shadow", False):
                    pen.text((px + zoom * factor, py + zoom * factor - zoom), c, font=font[bold], fill="#1b1b22")
                pen.text((px, py - zoom), c, font=font[bold], fill=f"#{color or tint}")

    # ------------------------------------------------------------------------------------------------ Bilder
    def picture(self, path: str):
        if path not in self.pictures:
            name = path.replace("textures/items/", "item/").replace("textures/blocks/", "block/")
            places = [self.rp / f"{path}.png", self.rp / f"{path}.tga", SAMPLES / f"{path}.png", SAMPLES / f"{path}.tga"]
            if ART:                                                               # Bilder des Spiels, nur zum Ansehen: Ordner mit item/ und block/
                places += [ART / f"{name}.png", ART / f"{re.sub('_(standby|uncast|item)$', '', name)}.png"]
            found = next((f for f in places if f.exists()), None)
            image = Image.open(found).convert("RGBA") if found else None
            if image and found.is_relative_to(ART or "/-") and image.height > image.width:
                image = image.crop((0, 0, image.width, image.width))
            self.pictures[path] = image
        return self.pictures[path]

    def draw(self, canvas, node, zoom, origin):
        path = node.get("texture", "")
        if path.startswith("#") or not path:
            path = node.bag.get("#texture", "")
        if not path:
            return
        image = self.picture(path)
        x, y, w, h = node.box
        left, top = round(origin[0] + x * zoom), round(origin[1] + y * zoom)
        size = (max(1, round(w * zoom)), max(1, round(h * zoom)))
        if image is None:
            ours = path.startswith("textures/kaw/")
            image = Image.new("RGBA", (8, 8), (255, 0, 220, 255) if ours else (150, 150, 170, 255))
            if ours:
                print(f"!! Bild fehlt: {path} ({node.path})")
        uv, part = node.get("uv"), node.get("uv_size")
        if part:
            uv = uv or [0, 0]
            if uv[0] + part[0] > image.width or uv[1] + part[1] > image.height:
                print(f"!! Ausschnitt außerhalb: {path} {uv} {part} {image.size} ({node.path})")
            image = image.crop((uv[0], uv[1], uv[0] + part[0], uv[1] + part[1]))
        image = image.resize(size, Image.BILINEAR if node.get("bilinear", False) else Image.NEAREST)
        tint, alpha = node.get("color"), node.get("alpha", 1)
        if tint or alpha != 1:
            r, g, b, a = image.split()
            tint = tint or [1, 1, 1]
            image = Image.merge("RGBA", (*(c.point(lambda v, f=f: round(v * f)) for c, f in zip((r, g, b), tint)), a.point(lambda v: round(v * alpha))))
        canvas.alpha_composite(image, (left, top)) if left >= 0 and top >= 0 else canvas.paste(image, (left, top), image)

    # ------------------------------------------------------------------------------------------------ Fenster
    def build(self, form: dict, root="kaw_gitter.fenster"):
        node = jsonui.grow(self.screens, f"fenster@{root}", {}, {}, "kaw_gitter")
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
        x, y, w, h = root.box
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
        hidden = set()
        for node, _ in shown:                                                     # ein Knopf zeigt nur das Kind seines Zustands
            if node.get("type") == "button":
                states = {k: node.get(f"{k}_control", "") for k in ("default", "hover", "pressed", "locked")}
                now = states["hover"] if node is hovered else states["default"]
                hidden |= {id(c) for c in node.children if c.name in {v for v in states.values() if v} and c.name != now}

        def alive(node):
            while node is not None:
                if id(node) in hidden:
                    return False
                node = node.parent
            return True

        order = sorted(((z, i, n) for i, (n, z) in enumerate(shown) if alive(n)), key=lambda t: t[:2])
        for _, _, node in order:
            if node.get("type") == "image":
                self.draw(canvas, node, zoom, (0, 0))
            elif node.get("type") == "label":
                self.write(canvas, node, zoom, (0, 0))
        return canvas.convert("RGB"), root, [n for _, _, n in order]


    def tight(self, form: dict) -> list:
        """Texte, die länger sind als ihre Fläche – in jedem Zustand, auch wenn die Maus auf irgendeinem Knopf steht."""
        root, out = self.build(form), []
        jsonui.measure(root, (0, 0, 480, 270), self.words)
        for node, _ in jsonui.walk(root):
            if node.get("type") == "label" and jsonui.said(node) and node.parent:
                x, y, w, h = node.box
                px, py, pw, ph = node.parent.box
                text = jsonui.said(node)
                if y + h > py + ph + 1 or x + w > px + pw + 1 or y < py - 1 or x < px - 1:
                    out.append((y + h - py - ph, node.path.split("/", 2)[-1], re.sub("§.", "", text).replace("\n", " / ")))
        return sorted(out, reverse=True)


def forms(log: Path, reader) -> list:
    """Die Fenster einer Probe als {„#title_text“, „#form_text“, buttons}, mit eingesetzten Texten."""
    out = []
    for view in augen.collect([log]):
        if view.get("k") != "fenster" or not view.get("grid"):
            continue
        out.append({"#title_text": reader.read(view.get("title")), "#form_text": reader.read(view.get("body") or ""),
                    "buttons": [{"text": reader.read(e.get("text") or ""), "icon": e.get("icon")} for e in view.get("entries", [])]})
    return out


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("paket", type=Path)
    p.add_argument("protokoll", type=Path)
    p.add_argument("ziel")
    p.add_argument("--sprache", default="de_DE")
    p.add_argument("--nur", default="")
    p.add_argument("--maus", default="")
    p.add_argument("--groessen", default="gross,mittel,klein")
    p.add_argument("--pruefen", action="store_true", help="keine Bilder: nur nennen, welcher Text nicht in seine Fläche passt")
    a = p.parse_args()
    painter = Painter(a.paket, a.sprache)
    reader = augen.Reader(augen.texts(a.paket, a.sprache))
    mouse = tuple(float(v) for v in a.maus.split(",")) if a.maus else None
    for number, form in enumerate(forms(a.protokoll, reader)):
        title = re.sub("§.", "", form["#title_text"])
        if a.nur and a.nur not in title:
            continue
        if a.pruefen:
            tight = painter.tight(form)
            print(number, title.replace("\n", " – "), len(form["buttons"]), "Knöpfe,", f"{len(tight)} Texte zu lang" if tight else "alles passt")
            for more, where, text in tight[:4]:
                print(f"     {more:4.0f} Punkte zu hoch: {where}: {text[:230]}")
            continue
        for screen in a.groessen.split(","):
            image, *_ = painter.paint(form, screen, mouse)
            image.save(f"{a.ziel}_{number}_{screen}.png")
        print(number, title)


if __name__ == "__main__":
    main()
