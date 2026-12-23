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
                more = change["value"] if isinstance(change["value"], list) else [change["value"]]
                controls = more + controls if change.get("operation") == "insert_front" else controls + more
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
        # quer durch den Baum (so liest „new_messages_button“ in Mojangs chat_screen.json bei „messages_scroll_view“ mit): Der Name muss dann einmalig sein
        top = self
        while top.parent:
            top = top.parent
        found = [c for c in top.walk() if c.name == name]
        if len(found) != 1:
            problems.append(f"{self.name}: {name} gibt es {len(found)}-mal")
        return found[0] if found else None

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


FONT = ImageFont.load_default_imagefont()
NARROW = {**dict.fromkeys("il.,:;!|'", 2), **dict.fromkeys("I[]t() ", 4), **dict.fromkeys("fk\"", 5), "l": 3, "½": 7}


def wide(letter):
    """So breit setzt das Spiel ein Zeichen (samt Abstand)."""
    return 9 if "\ue000" <= letter <= "\uf8ff" else NARROW.get(letter, 6)


def text_size(font, text, scale):
    lines = re.sub("§.", "", text).split("\n")
    return max(sum(map(wide, line)) for line in lines) * scale, 9 * scale * len(lines)


def measure(c, w, h):
    """Größe eines Steuerelements in einem Feld von w × h. „100%c“: so groß wie das, was darin zu sehen ist."""
    spec = c.props.get("size", ["100%", "100%"])
    if c.props.get("type") == "label" and not (isinstance(spec, list) and isinstance(spec[0], (int, float))):
        text = c.bag.get("#text", c.props.get("text", ""))
        return text_size(FONT, str(text), c.props.get("font_scale_factor") or 1) if text else (0, 0)
    if spec == "default":
        spec = ["100%", "100%"]
    inner = (0, 0)
    if any("%c" in str(s) for s in spec):
        kids = [measure(k, w, h) for k in c.children if k.visible]
        flat = c.props.get("orientation") == "horizontal"
        if c.props.get("type") == "stack_panel":
            inner = (sum(k[0] for k in kids), max((k[1] for k in kids), default=0)) if flat else (max((k[0] for k in kids), default=0), sum(k[1] for k in kids))
        else:
            inner = (max((k[0] for k in kids), default=0), max((k[1] for k in kids), default=0))
    size = [length(s, p, i) for s, p, i in zip(spec, (w, h), inner)]
    for i, limit in enumerate(c.props.get("max_size", [])):
        size[i] = min(size[i], length(limit, (w, h)[i], inner[i]))
    return tuple(size)


def collect(c, box, layer, out, clip=None):
    """Sammelt, was zu zeichnen ist: Ebenen zählen von den Eltern her zusammen, erst danach wird sortiert. In einem Stapel rückt nach, was zu sehen ist."""
    if not c.visible:
        return
    x, y, w, h = box
    layer += c.props.get("layer", 0) or 0
    out.append((layer, len(out), c, box, clip))
    if c.props.get("clips_children"):
        clip = box if clip is None else (max(x, clip[0]), max(y, clip[1]), min(x + w, clip[0] + clip[2]) - max(x, clip[0]), min(y + h, clip[1] + clip[3]) - max(y, clip[1]))
    stacked, flat = c.props.get("type") == "stack_panel", c.props.get("orientation") == "horizontal"
    along = 0
    for child in c.children:
        if stacked and not child.visible:
            continue
        cw, ch = measure(child, w, h)
        fx, fy = ANCHOR(child.props.get("anchor_from", "center"))
        tx, ty = ANCHOR(child.props.get("anchor_to", "center"))
        ox, oy = (length(v, s) for v, s in zip(child.props.get("offset", [0, 0]), (w, h)))
        cx, cy = x + fx * w - tx * cw + ox, y + fy * h - ty * ch + oy
        if stacked:
            cx, cy = (x + along, cy) if flat else (cx, y + along)
            along += cw if flat else ch
        collect(child, (cx, cy, cw, ch), layer, out, clip)


def paint(c, box, image, rp, clip=None):
    if clip is not None:                                     # auf ein eigenes Blatt, dann beschnitten
        sheet = Image.new("RGBA", image.size)
        paint(c, box, sheet, rp)
        cut = Image.new("L", image.size)
        ImageDraw.Draw(cut).rectangle((round(clip[0] * S), round(clip[1] * S), round((clip[0] + clip[2]) * S) - 1, round((clip[1] + clip[3]) * S) - 1), 255)
        image.alpha_composite(Image.composite(sheet, Image.new("RGBA", image.size), cut))
        return
    x, y, w, h = box
    kind = c.props.get("type")
    if kind == "image":
        path = c.bag.get("#texture", c.props.get("texture"))
        if isinstance(path, str) and path.startswith("#"):
            path = c.bag.get(path, "")
        file = rp / f"{path}.png"
        if file.is_file():
            picture = Image.open(file).convert("RGBA").resize((max(1, round((x + w) * S) - round(x * S)), max(1, round((y + h) * S) - round(y * S))), Image.NEAREST)
            left, top = round(x * S), round(y * S)
            if left <= -picture.width or top <= -picture.height:
                return
            if left < 0 or top < 0:
                picture = picture.crop((max(0, -left), max(0, -top), picture.width, picture.height))
            image.alpha_composite(picture, (max(0, left), max(0, top)))
        elif not str(path).startswith("textures/ui"):
            problems.append(f"Bild fehlt: {path}")
    elif kind == "label":
        text = c.bag.get(c.props.get("text"), "") if str(c.props.get("text", "")).startswith("#") else c.props.get("text", "")
        write(image, str(text), x, y, w, c.props.get("font_scale_factor") or 1, c.props.get("text_alignment", "left"), rp)


def write(image, text, x, y, w=0, scale=1, align="left", rp=None, outline=False):
    """Schreibt mit Schatten, in den Farben des Texts; eigene Zeichen (font/glyph_E?.png) als Bild."""
    glyphs = {}
    for sheet in (rp / "font").glob("glyph_E?.png") if rp else ():
        page = Image.open(sheet).convert("RGBA")
        side = page.width // 16
        for part in {c for c in text if ord(c) >> 8 == int(sheet.stem[-2:], 16)}:
            i = ord(part) & 255
            glyphs[part] = page.crop((i % 16 * side, i // 16 * side, i % 16 * side + side, i // 16 * side + side))
    side = lambda v: max(1, round(v * scale * S))  # noqa: E731
    for n, line in enumerate(text.split("\n")):
        width = sum(map(wide, re.sub("§.", "", line))) * scale
        px, color = x + (0 if align == "left" else (w - width) / (1 if align == "right" else 2)), "#ffffff"
        for part in re.findall(r"§.|[^§]", line):
            if part.startswith("§"):
                color = "#ffffff" if part[1] == "r" else COLORS.get(part[1], color)
                continue
            top = y + n * 9 * scale
            if part in glyphs:
                image.alpha_composite(ImageChops.multiply(glyphs[part], Image.new("RGBA", glyphs[part].size, color)).resize((side(8), side(8)), Image.NEAREST), (max(0, round(px * S)), max(0, round(top * S))))
            elif part != " ":
                cell = Image.new("L", (8, 11))
                ImageDraw.Draw(cell).text((0, 0), part, 255, FONT)
                cell = cell.crop((cell.getbbox() or (0, 0, 1, 1))[0:1] + (2,) + (8, 11)).resize((side(8 - (cell.getbbox() or (0,))[0]), side(9)), Image.NEAREST)
                dark = tuple(int(color[i:i + 2], 16) // 4 for i in (1, 3, 5))
                spots = [(1, 0), (-1, 0), (0, 1), (0, -1)] if outline else [(1, 1)]
                for dx, dy in spots:
                    image.paste((0, 0, 0) if outline else dark, (max(0, round((px + dx * scale) * S)), max(0, round((top + dy * scale) * S))), cell)
                image.paste(tuple(int(color[i:i + 2], 16) for i in (1, 3, 5)), (max(0, round(px * S)), max(0, round(top * S))), cell)
            px += wide(part) * scale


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
    for _, _, control, box, clip in sorted(drawing, key=lambda d: d[:2]):
        paint(control, box, image, rp, clip)
    image.save(a.bild)
    for problem in sorted(set(problems)):
        print("!!", problem)
    print(f"{len(list(root.walk()))} Steuerelemente, {len(set(problems))} Fehler")


if __name__ == "__main__":
    main()
