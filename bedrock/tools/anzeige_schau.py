#!/usr/bin/env python3
"""Zeichnet unsere JSON-UI ohne Spiel: anzeige_schau.py PAKET BILD.png [--teil mitte|mitte_tippen|handy|…] [--breite 427 --hoehe 240] TITEL…

Baut aus rp/ui/kaw_*.json und hud_screen.json den Baum der Steuerelemente (Vererbung mit @, Variablen, |default), schickt die TITEL einen nach
dem anderen durch (so, wie core/screen.js es im Spiel tut), rechnet dabei die Bindungen Bild für Bild aus – auch „visibility_changed“ – und malt,
was am Ende zu sehen wäre. Schrift und Zeilenbreiten sind nur ungefähr; geprüft werden Logik, Bildpfade und Anordnung. Unbekannte Bilder,
Variablen oder Steuerelemente meldet er."""
import argparse
import json
import re
import sys
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFont

sys.dont_write_bytecode = True
COLORS = dict(zip("0123456789abcdefgpsuvw", ["#000000", "#0000aa", "#00aa00", "#00aaaa", "#aa0000", "#aa00aa", "#ffaa00", "#c6c6c6", "#555555", "#5555ff", "#55ff55", "#55ffff", "#ff5555",
                                           "#ff55ff", "#ffff55", "#ffffff", "#ddd605", "#deb12d", "#2cbaa8", "#9a5cc6", "#eb7114", "#78a5ff"]))
problems = []


def value(text, scope):
    """Ein Wert mit eingesetzten Variablen."""
    if isinstance(text, str) and text.startswith("$"):
        if text not in scope:
            problems.append(f"Variable {text} fehlt")
        return scope.get(text)
    if isinstance(text, list):
        return [value(v, scope) for v in text]
    return text


class Control:
    def __init__(self, name, props, scope, parent, book):
        self.name, self.parent, self.book = name, parent, book
        merged, ref, trail = dict(props), None, set()
        base = name.split("@", 1)[1] if "@" in name else None
        self.name = name.split("@")[0]
        scope = dict(scope)
        scope.update({k: v for k, v in props.items() if k.startswith("$") and "|" not in k})
        while base:
            base = value(base, scope)
            if base in trail:
                break
            trail.add(base)
            space, _, key = str(base).rpartition(".")
            found = book.get(space or "hud", {})
            hit = next((k for k in found if k.split("@")[0] == key), None)
            if hit is None:
                if space.startswith("kaw_"):
                    problems.append(f"Steuerelement {base} fehlt")
                break
            inherited = found[hit]
            for k, v in inherited.items():
                if k == "bindings" and "bindings" in merged:
                    merged[k] = v + merged[k]
                else:
                    merged.setdefault(k, v)
            base = hit.split("@", 1)[1] if "@" in hit else None
        for k, v in merged.items():
            if k.startswith("$") and "|" not in k:
                scope.setdefault(k, value(v, scope))
        for k, v in merged.items():
            if k.startswith("$") and k.endswith("|default"):
                scope.setdefault(k[:-8], value(v, scope))
        self.scope = scope
        self.props = {k: value(v, scope) for k, v in merged.items() if not k.startswith("$") and k not in ("controls", "bindings", "modifications")}
        self.bag = dict(merged.get("property_bag", {}))
        self.bindings = [self.fill(b) for b in merged.get("bindings", [])]
        controls = list(merged.get("controls", []))
        for change in merged.get("modifications", []):
            if change["array_name"] == "controls":
                controls += change["value"] if isinstance(change["value"], list) else [change["value"]]
        self.children = [Control(k, v, scope, self, book) for c in controls for k, v in c.items()]
        self.visible = self.props.get("visible", True) is not False

    def fill(self, binding):
        out = {}
        for k, v in binding.items():
            if isinstance(v, str):
                v = re.sub(r"\$[A-Za-z_]\w*", lambda m: (lambda x: f"'{x}'" if isinstance(x, str) else str(x))(self.scope.get(m[0], m[0])) if "(" in v else str(self.scope.get(m[0], m[0])), v)
            out[k] = v
        return out

    def find(self, name, siblings):
        if siblings and self.parent:
            for c in self.parent.children:
                if c.name == name:
                    return c
        node = self.parent
        while node:
            if node.name == name:
                return node
            node = node.parent
        for c in self.children:
            if c.name == name:
                return c
        problems.append(f"{self.name}: {name} ist weder Geschwister noch Vorfahr")
        return None

    def walk(self):
        yield self
        for c in self.children:
            yield from c.walk()


def evaluate(text, props):
    """Rechnet einen Ausdruck der JSON-UI aus."""
    tokens = re.findall(r"'[^']*'|\(|\)|#[\w.]+|-?\d+(?:\.\d+)?|not\b|and\b|or\b|[-+*/=<>]|\w+", text)
    at = 0

    def atom():
        nonlocal at
        t = tokens[at]
        at += 1
        if t == "(":
            v = low()
            at += 1
            return v
        if t == "not":
            return not atom()
        if t.startswith("'"):
            return t[1:-1]
        if t.startswith("#"):
            return props.get(t, "")
        if re.fullmatch(r"-?\d+(\.\d+)?", t):
            return float(t)
        return {"true": True, "false": False}.get(t, t)

    def low():
        nonlocal at
        left = atom()
        while at < len(tokens) and tokens[at] != ")":
            op = tokens[at]
            at += 1
            right = atom()
            if op == "+":
                left = left + right if not isinstance(left, str) else left + str(right)
            elif op == "-":
                left = left.replace(right, "") if isinstance(left, str) else left - right
            elif op == "=":
                left = left == right
            elif op == "and":
                left = left and right
            elif op == "or":
                left = left or right
            elif op == "*":
                left = left[:int(re.search(r"\d+", right)[0])] if isinstance(right, str) else left * right
            elif op in "<>":
                left = left < right if op == "<" else left > right
        return left

    return low()


def frame(root, world):
    """Ein Bild: alle Bindungen einmal, von oben nach unten."""
    changed = False
    for c in root.walk():
        was = c.visible
        for b in c.bindings:
            if b.get("binding_type", "global") == "view":
                source = c.find(b["source_control_name"], b.get("resolve_sibling_scope")) if "source_control_name" in b else c
                if source is None:
                    continue
                result = evaluate(b["source_property_name"], source.bag)
                target = b["target_property_name"]
                if target == "#visible":
                    c.visible = bool(result)
                elif c.bag.get(target) != result:
                    c.bag[target], changed = result, True
            elif b.get("binding_condition") != "visibility_changed" and b["binding_name"] in world:
                target = b.get("binding_name_override", b["binding_name"])
                if target == "#visible":
                    c.visible = world[b["binding_name"]]
                elif c.bag.get(target) != world[b["binding_name"]]:
                    c.bag[target], changed = world[b["binding_name"]], True
        if c.visible != was:
            changed = True
            for b in c.bindings:
                if b.get("binding_condition") == "visibility_changed":
                    c.bag[b.get("binding_name_override", b["binding_name"])] = world.get(b["binding_name"], "")
    return changed


def length(spec, parent, own=0):
    if isinstance(spec, (int, float)):
        return spec
    total = 0
    for part in re.findall(r"[-+]?\s*[\d.]+(?:%cm|%sm|%c|%|px)?", str(spec)):
        number, unit = re.match(r"([-+]?\s*[\d.]+)(.*)", part).groups()
        number = float(number.replace(" ", ""))
        total += number * parent / 100 if unit == "%" else number * own / 100 if unit in ("%c", "%cm", "%sm") else number
    return total


ANCHOR = lambda a: (0 if "left" in a else 1 if "right" in a else 0.5, 0 if "top" in a else 1 if "bottom" in a else 0.5)


def text_size(font, text, scale):
    lines = re.sub("§.", "", text).split("\n")
    return max(sum(9 if "\ue000" <= c <= "\uf8ff" else font.getlength(c) for c in line) for line in lines) * scale, 10 * scale * len(lines)


def collect(c, box, layer, out):
    """Sammelt, was zu zeichnen ist: Ebenen zählen von den Eltern her zusammen, erst danach wird sortiert."""
    if not c.visible:
        return
    x, y, w, h = box
    layer += c.props.get("layer", 0) or 0
    out.append((layer, len(out), c, box))
    for child in c.children:
        spec = child.props.get("size", ["100%", "100%"])
        if child.props.get("type") == "label":
            f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 8)
            text = child.bag.get("#text", child.props.get("text", ""))
            cw, ch = text_size(f, str(text), child.props.get("font_scale_factor") or 1)
        else:
            cw, ch = length(spec[0], w), length(spec[1], h)
        fx, fy = ANCHOR(child.props.get("anchor_from", "center"))
        tx, ty = ANCHOR(child.props.get("anchor_to", "center"))
        ox, oy = (length(v, s) for v, s in zip(child.props.get("offset", [0, 0]), (w, h)))
        collect(child, (x + fx * w - tx * cw + ox, y + fy * h - ty * ch + oy, cw, ch), layer, out)


def paint(c, box, image, rp):
    x, y, w, h = box
    kind = c.props.get("type")
    if kind == "image":
        path = c.bag.get("#texture", c.props.get("texture"))
        if isinstance(path, str) and path.startswith("#"):
            path = c.bag.get(path, "")
        file = rp / f"{path}.png"
        if file.is_file():
            picture = Image.open(file).convert("RGBA").resize((max(1, round(w * S)), max(1, round(h * S))), Image.NEAREST)
            image.alpha_composite(picture, (max(0, round(x * S)), max(0, round(y * S))))
        elif not str(path).startswith("textures/ui"):
            problems.append(f"Bild fehlt: {path}")
    elif kind == "label":
        text = c.bag.get(c.props.get("text"), c.props.get("text")) if str(c.props.get("text", "")).startswith("#") else c.props.get("text", "")
        scale = (c.props.get("font_scale_factor") or 1)
        pen = ImageDraw.Draw(image)
        f = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", max(5, round(8 * scale * S)))
        glyphs = {}                                          # eigene Zeichen (font/glyph_E?.png), in der Farbe des Textes
        for sheet in (rp / "font").glob("glyph_E?.png"):
            page = Image.open(sheet).convert("RGBA")
            side = page.width // 16
            for part in {c for c in str(text) if ord(c) >> 8 == int(sheet.stem[-2:], 16)}:
                i = ord(part) & 255
                glyphs[part] = page.crop((i % 16 * side, i // 16 * side, i % 16 * side + side, i // 16 * side + side))
        for n, line in enumerate(str(text).split("\n")):
            width = sum(9 * scale * S if c in glyphs else f.getlength(c) for c in re.sub("§.", "", line))
            align = c.props.get("text_alignment", "left")
            px = x * S + (0 if align == "left" else (w * S - width) / (1 if align == "right" else 2))
            color = "#ffffff"
            for part in re.findall(r"§.|[^§]", line):
                if part.startswith("§"):
                    color = COLORS.get(part[1], "#ffffff")
                elif part in glyphs:
                    side = round(9 * scale * S)
                    image.alpha_composite(ImageChops.multiply(glyphs[part], Image.new("RGBA", glyphs[part].size, color)).resize((side, side), Image.NEAREST), (round(px), round((y + n * 10 * scale) * S)))
                    px += side
                else:
                    pen.text((px + S * scale, (y + n * 10 * scale) * S + S * scale), part, "#202020", f)
                    pen.text((px, (y + n * 10 * scale) * S), part, color, f)
                    px += f.getlength(part)


S = 3


def main():
    p = argparse.ArgumentParser()
    p.add_argument("paket")
    p.add_argument("bild")
    p.add_argument("titel", nargs="*")
    p.add_argument("--teil", default="kaw_held.mitte")
    p.add_argument("--groesse", default="180x50", help="Größe des Feldes, in dem es hängt (unten Mitte)")
    p.add_argument("--breite", type=int, default=427)
    p.add_argument("--hoehe", type=int, default=240)
    a = p.parse_args()
    rp = Path(a.paket) / "rp"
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
    for _, _, control, box in sorted(drawing, key=lambda d: d[:2]):
        paint(control, box, image, rp)
    image.save(a.bild)
    for problem in sorted(set(problems)):
        print("!!", problem)
    print(f"{len(list(root.walk()))} Steuerelemente, {len(set(problems))} Fehler")


if __name__ == "__main__":
    main()
