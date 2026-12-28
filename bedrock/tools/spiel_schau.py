"""Zeichnet die Minispiele, wie das Gerät sie zeigt – auch, was dabei schiefginge: setzt die Nachricht des Servers in rp/ui ein und rechnet und malt mit dem
gemeinsamen Modell (tools/kaw/jsonui.py: gemessene Regeln, am ersten Foto geeicht).

    spiel_schau.py PAKET BILD.png 'Fh0_s2_x1_z4_Z0_w17_g05_a2_b1_@0.4' …     je Nachricht ein Feld; hinter @ die Sekunden seit ihrer Ankunft
    spiel_schau.py PAKET BILD.png --liste DATEI                               dasselbe aus einer Datei (eine Nachricht je Zeile, „Text | Nachricht“)
Was der Server als Text schickt (Felder kaw:spielN und kaw:spielZ), steht, wo nötig, hinter weiteren Strichen: „Text | Nachricht | KKüchenherd – Gulasch | P§6Rühren: 87 Punkte“.

Meldet alles, was auf dem Gerät anders aussähe als gedacht: fehlende Bilder, Texte und Variablen, gestauchte Bilder, verzerrte Bilderfolgen, Texte, die in die
Ersatzschrift kippen, und was auf derselben Schicht übereinanderliegt."""
import argparse
import math
import os
import re
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw import jsonui  # noqa: E402

SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples")) / "resource_pack"
MARK, FACTORY = "kaw:spiel", ("hud_actionbar_text_factory", "hud_actionbar_text")
#: Ein gewöhnlicher Bildschirm: Tastatur, keine Bedienelemente zum Tippen
WORLD = {"#hud_title_text_string": "", "#hud_visible_centered": True, "#hud_visible_centered_touch": False, "#hud_visible_not_centered": False}
problems = set()


class Screen:
    def __init__(self, package: Path, language="de_DE", playstation=False):
        self.rp = package / "rp"
        self.ui = jsonui.Screens(self.rp / "ui")
        self.ui.globals["$is_ps4"] = playstation
        self.texts = {k: v.split("\t")[0].replace("\\n", "\n") for k, _, v in (line.partition("=") for line in (self.rp / f"texts/{language}.lang").read_text(encoding="utf-8").splitlines()
                                                                                if "=" in line and not line.startswith("#"))}

    def speak(self, root):
        """Feste Texte sind Schlüssel; das Gerät setzt sie ein."""
        for node in root.walk():
            text = node.own.get("text")
            if isinstance(text, str) and node.get("localize", True) is not False and not text.startswith("#"):
                key = node.get("text")
                if key not in self.texts and re.fullmatch(r"[\w.]+\.[\w.]+", str(key)):
                    problems.add(f"Text {key} fehlt")
                node.own = {**node.own, "text": self.texts.get(key, key)}

    def build(self, message: str, name="", size=(480, 270)):
        """Der ganze Bildschirm, nachdem der Server erst seine Texte (`name`: einer oder zwei, dazwischen ein Strich) und dann die Nachricht geschickt hat. (Wurzel, das Spiel)"""
        root, world = jsonui.grow(self.ui, "bild@hud.root_panel", {"size": ["100%", "100%"]}, {}, "hud"), dict(WORLD)
        name, _, line = name.partition("|")
        for title in ("", f"{MARK}N{name}", f"{MARK}Z{line}".replace("\\n", "\n")):
            world["#hud_title_text_string"] = title
            jsonui.settle(root, world)
        made = jsonui.announce(root, *FACTORY, {"$actionbar_text": jsonui.Engine(message), "$actionbar_text_background_alpha": 0.6})
        self.speak(root)
        return root, made

    def draw(self, message: str, t: float, name="", size=(480, 270), s=2, ground=(92, 116, 84)) -> Image.Image:
        image = Image.new("RGBA", (size[0] * s, size[1] * s), (*ground, 255))
        pen = ImageDraw.Draw(image)
        for y in range(0, size[1] * s, 24):                              # ein ruhiger Hintergrund, der eine Welt andeutet
            pen.rectangle((0, y, size[0] * s, y + 24), fill=tuple(int(c * (0.72 + 0.5 * y / (size[1] * s))) for c in ground))
        middle = size[0] / 2
        pen.rectangle([v * s for v in (middle - 91, size[1] - 23.5, middle + 91, size[1] - 1.5)], (59, 59, 59))
        root, made = self.build(message, name, size)
        for one in made:
            for node in one.walk():
                node.clock = t
        jsonui.measure(root, (0, 0, *size))
        brush = jsonui.Painter(self.rp, s, [SAMPLES])                        # (Brot, Steak, Kabeljau … malt das Gerät aus Minecrafts eigenen Bildern)
        brush.paint(image, root)
        problems.update(brush.problems, jsonui.trouble)
        jsonui.trouble.clear()
        self.count = brush.count
        return image


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("paket")
    p.add_argument("bild")
    p.add_argument("nachrichten", nargs="*")
    p.add_argument("--liste")
    p.add_argument("--groesse", default="480x270", help="Bildschirm in Punkten der Oberfläche (1080p: 480x270; 4K auf Stufe 4: 960x540; kleinster am PC: 376x250)")
    p.add_argument("--ausschnitt", default="", help="nur dieser Teil der Bildmitte, etwa 260x214")
    p.add_argument("--spalten", type=int, default=4)
    p.add_argument("--sprache", default="de_DE")
    p.add_argument("--stufe", type=int, default=2, help="so viele Bildpunkte je Punkt der Oberfläche")
    p.add_argument("--playstation", action="store_true", help="was nur dort anders ist: die Namen der Knöpfe (mit k2_ in der Nachricht)")
    a = p.parse_args()
    screen, tiles, s = Screen(Path(a.paket), a.sprache, a.playstation), [], a.stufe
    size = tuple(int(v) for v in a.groesse.split("x"))
    wanted = [(None, m) for m in a.nachrichten] or [tuple(x.strip() for x in line.split("|", 1)) for line in Path(a.liste).read_text(encoding="utf-8").splitlines() if "|" in line]
    for label, message in wanted:
        message, _, name = message.partition("|")
        text, _, t = message.strip().partition("@")
        tile = screen.draw(MARK + text, float(t or 0), name.strip(), size, s)
        if a.ausschnitt:
            w, h = (int(v) * s for v in a.ausschnitt.split("x"))
            tile = tile.crop(((tile.width - w) // 2, (tile.height - h) // 2, (tile.width + w) // 2, (tile.height + h) // 2))
        tiles.append((label or message, tile, screen.count))
    w, h = tiles[0][1].size
    columns = min(a.spalten, len(tiles))
    sheet = Image.new("RGB", (columns * (w + 8) + 8, math.ceil(len(tiles) / columns) * (h + 24) + 8), (24, 26, 34))
    d = ImageDraw.Draw(sheet)
    for i, (label, tile, count) in enumerate(tiles):
        x, y = 8 + i % columns * (w + 8), 8 + i // columns * (h + 24)
        sheet.paste(tile.convert("RGB"), (x, y))
        d.text((x + 2, y + h + 4), f"{label}   ({count} Teile)", fill=(220, 222, 230), font=ImageFont.truetype(jsonui.FONT, 11))
    sheet.save(a.bild)
    for problem in sorted(problems):
        print("!!", problem)
    print(f"{len(tiles)} Bilder, {len(problems)} Fehler")
    return len(problems)


if __name__ == "__main__":
    sys.exit(main())
