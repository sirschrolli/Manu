"""Zeichnet die Minispiele, wie das Gerät sie zeigt: liest rp/ui/kaw_handwerk.json aus dem gebauten Paket, setzt die Nachricht des Servers ein und rechnet
Bedingungen, `variables` und Bewegungen aus.

    spiel_schau.py PAKET BILD.png 'Fh0_d2_z40_w18_g05_a2_b1_@0.4' …      je Nachricht ein Feld; hinter @ die Sekunden seit ihrer Ankunft
    spiel_schau.py PAKET --liste DATEI BILD.png                            dasselbe aus einer Datei (eine Nachricht je Zeile, „Text | Nachricht“)
Der Name des Stücks (Feld kaw:spielN) steht, wo nötig, hinter einem weiteren Strich: „Text | Nachricht | KGulasch“.

Meldet fehlende Bilder, Texte, Variablen und Bewegungen. Schrift und Zeilenbreiten sind nur ungefähr."""
import argparse
import json
import math
import re
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from anzeige_schau import ANCHOR, evaluate, length  # noqa: E402

SPACE, FONT = "kaw_handwerk", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"
EASE = {"linear": lambda t: t, "in_quad": lambda t: t * t, "out_quad": lambda t: 1 - (1 - t) ** 2, "in_out_quad": lambda t: 2 * t * t if t < .5 else 1 - (2 - 2 * t) ** 2 / 2, "in_cubic": lambda t: t ** 3,
        "out_cubic": lambda t: 1 - (1 - t) ** 3, "in_out_sine": lambda t: (1 - math.cos(math.pi * t)) / 2, "in_sine": lambda t: 1 - math.cos(math.pi * t / 2), "out_sine": lambda t: math.sin(math.pi * t / 2),
        "in_quart": lambda t: t ** 4, "in_expo": lambda t: 2 ** (10 * t - 10) if t else 0, "out_expo": lambda t: 1 - 2 ** (-10 * t) if t < 1 else 1, "out_back": lambda t: 1 + 2.70158 * (t - 1) ** 3 + 1.70158 * (t - 1) ** 2}
problems = set()


class Screen:
    def __init__(self, package: Path):
        self.rp = package / "rp"
        self.ui = json.loads((self.rp / f"ui/{SPACE}.json").read_text(encoding="utf-8"))
        self.texts = dict(line.split("=", 1) for line in (self.rp / "texts/de_DE.lang").read_text(encoding="utf-8").splitlines() if "=" in line and not line.startswith("#"))
        self.fonts, self.images, self.fields = {}, {}, {}

    # ---------------------------------------------------------------- Werte
    def test(self, text, scope) -> bool:
        """Ein Ausdruck mit Variablen, wie „(not (($a - 'x') = $a))“."""
        if isinstance(text, bool):
            return text
        def put(m):
            if m[0] not in scope:
                problems.add(f"Variable {m[0]} fehlt in {text}")
            return f"'{self.value(m[0], scope) if m[0] in scope else ''}'"
        return bool(evaluate(re.sub(r"\$[A-Za-z_]\w*", put, text), {}))

    def value(self, v, scope):
        if isinstance(v, str) and v.startswith("('") and "$" in v:             # ein Pfad aus Teilen: „('a_' + $b + '1')“
            return evaluate(re.sub(r"\$[A-Za-z_]\w*", lambda m: f"'{self.value(m[0], scope)}'", v), {})
        if isinstance(v, str) and v.startswith("$"):
            if v not in scope:
                problems.add(f"Variable {v} fehlt")
            return self.value(scope.get(v), scope)
        return [self.value(x, scope) for x in v] if isinstance(v, list) else v

    def moving(self, v, scope, t):
        """Der Wert einer Eigenschaft zur Zeit t: fest oder aus einer Kette von Bewegungen."""
        v = self.value(v, scope)
        if not (isinstance(v, str) and v.startswith("@")):
            return v
        for _ in range(400):
            move = self.ui.get(v[1:].split(".")[1]) if v[1:].startswith(SPACE + ".") else None
            if not move:
                problems.add(f"Bewegung {v} fehlt")
                return None
            if move["anim_type"] == "flip_book":
                n = int(t * move["fps"])
                return [move["initial_uv"][0] + (n % move["frame_count"] if move.get("looping", True) else min(n, move["frame_count"] - 1)) * move["frame_step"], 0]
            long = float(self.value(move["duration"], scope))
            if t > long and "next" in move:
                t, v = t - long, move["next"]
                continue
            f = EASE[move.get("easing", "linear")](min(1, t / long))
            a, b = self.value(move["from"], scope), self.value(move["to"], scope)
            return [x + (y - x) * f for x, y in zip(a, b)] if isinstance(a, list) else a + (b - a) * f
        return None

    # ---------------------------------------------------------------- Baum
    def build(self, name, props, scope):
        """(Eigenschaften, Kinder, Werte) eines Steuerelements – oder nichts, wenn es ausgelassen wird."""
        scope = dict(scope)
        base = name.split("@", 1)[1] if "@" in name else None
        if base:
            space, key = base.split(".")
            if space != SPACE or key not in self.ui:
                problems.add(f"Steuerelement {base} fehlt")
                return None
            props = {**self.ui[key], **props}
        for k, v in props.items():
            if k.startswith("$") and "|" not in k:
                scope[k] = v
        for k, v in props.items():
            if k.endswith("|default"):
                scope.setdefault(k[:-8], v) if not k.startswith("$") else scope.__setitem__(k[:-8], v)
        for entry in props.get("variables", []):
            if self.test(entry["requires"], scope):
                scope |= {k: v for k, v in entry.items() if k != "requires"}
        # was eine Bindung sichtbar macht, beginnt unsichtbar – darüber entscheidet erst `place`
        shown = any(b.get("target_property_name") == "#visible" for b in props.get("bindings", [])) or self.test(props.get("visible", True), scope)
        if self.test(props.get("ignored", False), scope) or not shown:
            return None
        children = [c for entry in props.get("controls", []) for k, v in entry.items() if (c := self.build(k, v, scope))]
        return name.split("@")[0], props, scope, children

    def font(self, size):
        return self.fonts.setdefault(size, ImageFont.truetype(FONT, size))

    def bound(self, props, target):
        """Was eine Bindung an ein Feld von core/screen.js ergibt."""
        for b in props.get("bindings", []):
            if b["target_property_name"] == target:
                name = b["source_control_name"].removeprefix("kaw_post_")
                if name not in self.fields:
                    problems.add(f"Feld {name} unbekannt")
                return evaluate(b["source_property_name"], {"#kept": f"kaw:{name}{self.fields.get(name, '')}"})
        return None

    def draw(self, message: str, t: float, size=(427, 240), s=3, ground=(92, 116, 84)) -> Image.Image:
        image = Image.new("RGBA", (size[0] * s, size[1] * s), (*ground, 255))
        pen = ImageDraw.Draw(image)
        for y in range(0, size[1] * s, 24):                              # ein ruhiger Hintergrund, der eine Welt andeutet
            pen.rectangle((0, y, size[0] * s, y + 24), fill=tuple(int(c * (0.72 + 0.5 * y / (size[1] * s))) for c in ground))
        middle = size[0] / 2
        pen.rectangle([v * s for v in (middle - 91, size[1] - 22, middle + 91, size[1])], (59, 59, 59))
        found = []
        for name, scope in (("kaw_spiel", {"$actionbar_text": message}), ("namen", {})):
            root = self.build(f"{name}@{SPACE}.{name}", {}, scope)
            if root:
                self.place(root, (0, 0, *size), 0, 1.0, t, s, found, (0, 0, *size))
        for _, _, paint in sorted(found, key=lambda f: f[:2]):
            paint(image)
        self.count = len(found)
        return image

    def place(self, node, box, layer, alpha, t, s, found, clip):
        name, props, scope, children = node
        x, y, w, h = box
        if self.bound(props, "#visible") is False:
            return
        if props.get("clips_children"):
            clip = (max(clip[0], x), max(clip[1], y), min(clip[2], x + w), min(clip[3], y + h))
        edge = [round(v * s) for v in clip]
        layer += props.get("layer", 0)
        own = self.moving(props.get("alpha", 1.0), scope, t)
        if props.get("propagate_alpha"):
            alpha *= own
        kind = props["type"]
        if kind == "image":
            path = self.bound(props, "#texture") if props["texture"] == "#texture" else self.value(props["texture"], scope)
            file = self.rp / f"{path}.png"
            if not file.is_file():
                if not str(path).startswith("textures/items/"):          # Bilder von Minecraft liegen nicht im Paket
                    problems.add(f"Bild {path} fehlt")
            else:
                raw = self.images.setdefault(path, Image.open(file).convert("RGBA"))
                if "uv" in props:
                    u, v = self.moving(props["uv"], scope, t)
                    uw, vh = self.value(props["uv_size"], scope)
                    raw = raw.crop((round(u), round(v), round(u + uw), round(v + vh)))
                def paint(image, raw=raw, a=max(0.0, min(1.0, alpha * own))):
                    if w <= 0 or h <= 0 or a <= 0:
                        return
                    shown = raw.resize((max(1, round(w * s)), max(1, round(h * s))), Image.NEAREST)
                    if props.get("clip_ratio") is not None or a < 1:
                        shown.putalpha(shown.getchannel("A").point(lambda q: round(q * a)))
                    if props.get("color"):
                        shown = Image.merge("RGBA", [c.point(lambda q, f=f: round(q * f)) for c, f in zip(shown.split(), (*self.value(props["color"], scope), 1))])
                    layered = Image.new("RGBA", image.size)
                    layered.paste(shown, (round(x * s), round(y * s)))
                    if edge[2] > edge[0] and edge[3] > edge[1]:
                        image.alpha_composite(layered.crop(edge), (edge[0], edge[1]))
                found.append((layer, len(found), paint))
        elif kind == "label":
            text, scale = self.label(props, scope)
            color = tuple(round(255 * c) for c in self.value(props.get("color", [1, 1, 1]), scope))
            def write(image, a=max(0.0, min(1.0, alpha * own))):
                layered = Image.new("RGBA", image.size)
                d, f = ImageDraw.Draw(layered), self.font(max(6, round(7.6 * scale * s)))
                for n, line in enumerate(text.split("\n")):
                    lx = x * s + (w * s - f.getlength(line)) / 2
                    if props.get("shadow"):
                        d.text((lx + scale * s, (y + n * 10 * scale) * s + scale * s), line, (24, 22, 26, round(255 * a)), f)
                    d.text((lx, (y + n * 10 * scale) * s), line, (*color, round(255 * a)), f)
                image.alpha_composite(layered)
            found.append((layer, len(found), write))
        for child in children:
            _, p, inner, _ = child
            if p["type"] == "label":
                text, scale = self.label(p, inner)
                f = self.font(max(6, round(7.6 * scale * s)))
                cw, ch = max(f.getlength(line) for line in text.split("\n")) / s, 10 * scale * (text.count("\n") + 1)
            else:
                spec = self.moving(p.get("size", ["100%", "100%"]), inner, t)
                cw, ch = length(spec[0], w), length(spec[1], h)
            fx, fy = ANCHOR(p.get("anchor_from", "center"))
            tx, ty = ANCHOR(p.get("anchor_to", "center"))
            ox, oy = (length(v, full) for v, full in zip(self.moving(p.get("offset", [0, 0]), inner, t), (w, h)))
            self.place(child, (x + fx * w - tx * cw + ox, y + fy * h - ty * ch + oy, cw, ch), layer, alpha, t, s, found, clip)

    def label(self, props, scope):
        text = str(self.bound(props, "#text") if props["text"] == "#text" else self.value(props["text"], scope))
        if props.get("localize") and text not in self.texts:
            problems.add(f"Text {text} fehlt")
        return re.sub("§.", "", self.texts.get(text, text)), self.value(props.get("font_scale_factor", 1), scope)


def main() -> int:
    p = argparse.ArgumentParser()
    p.add_argument("paket")
    p.add_argument("bild")
    p.add_argument("nachrichten", nargs="*")
    p.add_argument("--liste")
    p.add_argument("--groesse", default="427x240", help="Bildschirm in Punkten der Oberfläche (1080p bei Stufe 3: 640x360, Handy etwa 427x240)")
    p.add_argument("--ausschnitt", default="", help="nur dieser Teil der Bildmitte, etwa 260x214")
    p.add_argument("--spalten", type=int, default=4)
    a = p.parse_args()
    screen, tiles, s = Screen(Path(a.paket)), [], 2
    size = tuple(int(v) for v in a.groesse.split("x"))
    wanted = [(None, m) for m in a.nachrichten] or [tuple(x.strip() for x in line.split("|", 1)) for line in Path(a.liste).read_text(encoding="utf-8").splitlines() if "|" in line]
    for label, message in wanted:
        message, _, rest = message.partition("|")
        text, _, t = message.strip().partition("@")
        screen.fields = {"spielN": rest.strip()}
        tile = screen.draw("kaw:spiel" + text, float(t or 0), size, s)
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
        d.text((x + 2, y + h + 4), f"{label}   ({count} Teile)", fill=(220, 222, 230), font=ImageFont.truetype(FONT, 11))
    sheet.save(a.bild)
    for problem in sorted(problems):
        print("!!", problem)
    print(f"{len(tiles)} Bilder, {len(problems)} Fehler")
    return len(problems)


if __name__ == "__main__":
    sys.exit(main())
