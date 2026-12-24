"""Rechnet JSON-UI nach, soweit unsere Fenster sie benutzen: Vererbung, Variablen, Bindungen, Größen, Anker, Ebenen. Damit lassen sich Fenster prüfen
(tools/check.py) und als Bild zeichnen (tools/fenster.py), ohne dass ein Gerät sie zeigt.

Was hier nicht vorkommt, kennt dieser Rechner nicht – und dann soll es in unseren Fenstern auch nicht stehen: `KEYS` sind die Eigenschaften, die
Mojangs eigene Dateien so benutzen."""
import json
import re
from pathlib import Path

ANCHORS = {f"{v}_{h}" if v != "center" or h != "middle" else "center": (fx, fy)
           for v, fy in (("top", 0), ("center", 0.5), ("bottom", 1)) for h, fx in (("left", 0), ("middle", 0.5), ("right", 1))}
ANCHORS.update({"left_middle": (0, 0.5), "right_middle": (1, 0.5), "top_middle": (0.5, 0), "bottom_middle": (0.5, 1), "center": (0.5, 0.5)})
KINDS = {"panel", "image", "label", "button", "stack_panel", "collection_panel", "custom"}
KEYS = {"type", "size", "offset", "layer", "anchor_from", "anchor_to", "controls", "bindings", "texture", "uv", "uv_size", "color", "alpha", "text", "shadow",
        "text_alignment", "font_scale_factor", "line_padding", "bilinear", "keep_ratio", "orientation", "collection_name", "collection_index", "default_control",
        "hover_control", "pressed_control", "locked_control", "button_mappings", "focus_enabled", "visible", "ignored", "factory", "modifications", "max_size",
        "renderer", "property_bag", "localize", "sound_name", "sound_volume", "sound_pitch", "clips_children"}
BOUND = {"#title_text", "#form_text", "#form_button_text", "#form_button_texture", "#form_button_texture_file_system"}
PICTURED = {"#texture", "#texture_file_system", "#visible", "#text"}


def read(file: Path) -> dict:
    """JSON mit Kommentaren und Schlusskommas, wie Mojang es schreibt."""
    text = file.read_text(encoding="utf-8-sig")
    text = re.sub(r'("(?:\\.|[^"\\])*")|//[^\n]*|/\*.*?\*/', lambda m: m.group(1) or "", text, flags=re.S)
    return json.loads(re.sub(r",(\s*[}\]])", r"\1", text))


# ------------------------------------------------------------------------------------------------------------ Ausdrücke
TOKEN = re.compile(r"\s*('(?:[^'])*'|[#$][\w|]+|\d+(?:\.\d+)?|and\b|or\b|not\b|<=|>=|[()=<>+\-*/])")


def evaluate(text: str, get):
    """Rechnet einen Ausdruck wie „(not ((#a - 'b') = #a))“; `get` gibt den Wert von #name oder $name."""
    tokens, at = [], 0
    while text[at:].strip():
        m = TOKEN.match(text, at)
        if not m:
            raise ValueError(f"nicht zu lesen: {text[at:]}")
        tokens.append(m[1])
        at = m.end()
    place = 0

    def peek():
        return tokens[place] if place < len(tokens) else None

    def take():
        nonlocal place
        place += 1
        return tokens[place - 1]

    def atom():
        token = take()
        if token == "(":
            value = either()
            if take() != ")":
                raise ValueError(f"Klammer fehlt: {text}")
            return value
        if token == "not":
            return not atom()
        if token[0] == "'":
            return token[1:-1]
        if token[0] in "#$":
            return get(token)
        return float(token) if "." in token else int(token)

    def times():
        value = atom()
        while peek() in ("*", "/"):
            sign, other = take(), atom()
            if sign == "*" and isinstance(value, str) and re.fullmatch(r"%\.\d+s", value):
                value = str(other)[:int(value[2:-1])]
            else:
                value = value * other if sign == "*" else value / other
        return value

    def plus():
        value = times()
        while peek() in ("+", "-"):
            sign, other = take(), times()
            if isinstance(value, str) or isinstance(other, str):
                value = f"{value}{other}" if sign == "+" else str(value).replace(str(other), "") if other != "" else value
            else:
                value = value + other if sign == "+" else value - other
        return value

    def compare():
        value = plus()
        while peek() in ("=", "<", ">", "<=", ">="):
            sign, other = take(), plus()
            value = value == other if sign == "=" else value < other if sign == "<" else value > other if sign == ">" else value <= other if sign == "<=" else value >= other
        return value

    def both():
        value = compare()
        while peek() == "and":
            take()
            other = compare()
            value = value and other
        return value

    def either():
        value = both()
        while peek() == "or":
            take()
            other = both()
            value = value or other
        return value

    value = either()
    if place != len(tokens):
        raise ValueError(f"etwas bleibt übrig: {text}")
    return value


# ------------------------------------------------------------------------------------------------------------ Aufbau
class Screens:
    """Alle Dateien der Oberfläche: erst Mojangs (nur gelesen), darüber unsere."""

    def __init__(self, *folders):
        self.spaces, self.problems = {}, []
        for folder in folders:
            for file in sorted(Path(folder).rglob("*.json")):
                if file.name.startswith("_"):
                    continue
                try:
                    content = read(file)
                except ValueError as error:
                    if folder == folders[-1]:
                        self.problems.append(f"{file.name}: {error}")
                    continue
                space = self.spaces.setdefault(content.get("namespace", file.stem), {})
                for key, own in content.items():
                    if isinstance(own, dict):
                        name, _, base = key.partition("@")
                        old = space.get(name, ({}, ""))
                        space[name] = ({**old[0], **own}, base or old[1])

    def find(self, ref: str, space: str) -> tuple[dict, str]:
        """Eigenschaften eines Bausteins samt allem, was er erbt – und sein Namensraum."""
        if "." in ref:
            space, ref = ref.split(".", 1)
        if ref not in self.spaces.get(space, {}):
            raise KeyError(f"{space}.{ref}")
        own, base = self.spaces[space][ref]
        if not base or base in (ref, f"{space}.{ref}"):                            # nichts geerbt – oder nur Mojangs gleichnamiger Baustein, den wir ergänzen
            return own, space
        parent, _ = self.find(base, space)
        return {**parent, **own}, space


class Node:
    __slots__ = ("name", "own", "env", "space", "children", "parent", "box", "z", "bag", "index", "path")

    def get(self, key, fallback=None):
        return value(self.own.get(key, fallback), self.env)


def value(raw, env):
    """Setzt Variablen ein, auch in Listen; rechnet Ausdrücke aus Variablen aus."""
    if isinstance(raw, list):
        return [value(v, env) for v in raw]
    if isinstance(raw, str):
        if re.fullmatch(r"\$[\w]+", raw):
            if raw not in env:
                raise KeyError(f"Variable {raw} fehlt")
            return value(env[raw], env)
        if raw.startswith("(") and "$" in raw and "#" not in raw:
            return evaluate(raw, lambda name: value(name, env))
    return raw


def grow(screens: Screens, key: str, own: dict, env: dict, space: str, parent=None, depth=0) -> Node:
    """Baut den Baum eines Fensters auf: jedes Kind mit seinen Variablen."""
    if depth > 40:
        raise ValueError(f"zu tief: {key}")
    name, _, ref = key.partition("@")
    ref = value(ref, env)
    base = {}
    if ref:
        base, space = screens.find(ref, space)
    merged = {**base, **own}
    node = Node()
    node.name, node.own, node.space, node.parent, node.children, node.bag, node.index = name, merged, space, parent, [], {}, None
    node.path = f"{parent.path}/{name}" if parent else name
    node.env = dict(env)
    for k, v in merged.items():
        if k.startswith("$") and not k.endswith("|default"):
            node.env[k] = value(v, env) if isinstance(v, str) and v.startswith("$") and v != k else v
    for k, v in merged.items():
        if k.startswith("$") and k.endswith("|default"):
            node.env.setdefault(k[:-8], v)
    controls = merged.get("controls") or []
    if isinstance(controls, str):
        controls = value(controls, node.env)
    for row in controls:
        for k, v in row.items():
            child = grow(screens, k, v or {}, node.env, space, node, depth + 1)
            if child.own.get("ignored") is True:
                continue
            node.children.append(child)
    return node


def bind(node: Node, form: dict, index=None) -> None:
    """Trägt ein, was das Formular liefert, und entscheidet, was zu sehen ist."""
    index = node.get("collection_index", index)
    node.index = index
    bag, buttons = dict(node.own.get("property_bag") or {}), form.get("buttons", [])
    text = node.own.get("text")
    if isinstance(text, str) and text.startswith("#"):
        bag[text] = form.get(text, "")
    for one in node.get("bindings", []) or []:
        kind = value(one.get("binding_type", "global"), node.env)
        name, into = value(one.get("binding_name"), node.env), value(one.get("binding_name_override"), node.env)
        if kind == "global":
            bag[into or name] = form.get(name, "")
        elif kind == "collection":
            entry = buttons[index] if index is not None and index < len(buttons) else {}
            bag[into or name] = {"#form_button_text": entry.get("text", ""), "#form_button_texture": entry.get("icon") or "", "#form_button_texture_file_system": "InUserPackage"}.get(name, "")
        elif kind == "view":
            source = bag
            if one.get("source_control_name"):
                raise ValueError(f"{node.path}: fremde Quelle, das rechnet dieses Programm nicht")
            bag[one["target_property_name"]] = evaluate(one["source_property_name"], lambda n, s=source: s.get(n, "") if n[0] == "#" else value(n, node.env))
    node.bag = bag
    for child in node.children:
        bind(child, form, index)


def measure(node: Node, parent, words) -> None:
    """Größe und Lage; `words(text, breit, faktor)` gibt (Breite, Höhe) eines Texts zurück. `parent`: (x, y, breit, hoch)."""
    px, py, pw, ph = parent
    kind = node.get("type")
    size = node.get("size", ["default", "default"] if kind == "label" else ["100%", "100%"])
    if not isinstance(size, list):
        size = [size, size]
    out = [None, None]
    whole = (pw, ph)
    for axis in (0, 1):
        out[axis] = length(size[axis], whole[axis])
    if kind == "label":
        factor = node.get("font_scale_factor", 1) or 1
        text = said(node)
        wide, high = words(text, out[0], factor)
        out[0] = wide if out[0] is None else out[0]
        out[1] = high if out[1] is None else out[1]
    if None in out:                                                               # richtet sich nach dem Inhalt
        guess = [pw if v is None else v for v in out]
        biggest = [0, 0]
        for child in node.children:
            measure(child, (0, 0, *guess), words)
            biggest = [max(b, c) for b, c in zip(biggest, child.box[2:])]
        for axis in (0, 1):
            if out[axis] is None:
                extra = re.search(r"([+-])\s*(\d+)\s*px", str(size[axis]))
                out[axis] = biggest[axis] + (int(extra[1] + extra[2]) if extra else 0)
    a, b = ANCHORS[node.get("anchor_from", "center")], ANCHORS[node.get("anchor_to", "center")]
    dx, dy = [float(str(v).replace("px", "")) for v in node.get("offset", [0, 0])]
    x, y = px + a[0] * pw - b[0] * out[0] + dx, py + a[1] * ph - b[1] * out[1] + dy
    node.box = (x, y, out[0], out[1])
    if kind == "stack_panel":
        flow, across = 0, node.get("orientation", "vertical") == "horizontal"
        for child in node.children:
            measure(child, (x + flow if across else x, y if across else y + flow, *out), words)
            cw, ch = child.box[2:]
            child.own = {**child.own, "anchor_from": "top_left", "anchor_to": "top_left"}
            measure(child, (x + flow if across else x, y if across else y + flow, *out), words)
            if child.bag.get("#visible", True) is not False:
                flow += cw if across else ch
    else:
        for child in node.children:
            measure(child, node.box, words)


def length(raw, whole: float):
    if isinstance(raw, (int, float)):
        return float(raw)
    if raw == "default" or re.match(r"\s*100%c", str(raw)):
        return None
    total = 0.0
    for sign, number, unit in re.findall(r"([+-]?)\s*(\d+(?:\.\d+)?)\s*(%|px)?", str(raw)):
        part = float(number) * whole / 100 if unit == "%" else float(number)
        total += -part if sign == "-" else part
    return total


def said(node: Node) -> str:
    text = node.get("text", "")
    if isinstance(text, str) and text.startswith("#"):
        text = node.bag.get(text, "")
    return str(text)


def walk(node: Node, z=0, seen=True):
    """Alles, was zu sehen ist: (Ebene, Reihenfolge) kommt vom Aufrufer; hier (Knoten, Ebene)."""
    if not seen or node.bag.get("#visible", True) is False or node.get("visible", True) is False:
        return
    z += node.get("layer", 0) or 0
    node.z = z
    yield node, z
    for child in node.children:
        yield from walk(child, z)


# ------------------------------------------------------------------------------------------------------------ Prüfen
#: Was unsere Fenster von Mojang erben (nur Art und Zustände; für Rechner, auf denen Mojangs Dateien fehlen)
STUBS = {"common": {"button": ({"type": "button", "default_control": "default", "hover_control": "hover", "pressed_control": "pressed"}, ""),
                    "close_button": ({"type": "button", "size": [21, 21], "anchor_from": "top_right", "anchor_to": "top_right", "offset": "$close_button_offset"}, "")}}
#: Unsichtbare Zeichen am Anfang des Titels: Damit weicht das gewöhnliche Fenster dem gezeichneten
VEIL = "§b§a§u"
#: So groß darf ein Fenster sein: Bei üblichen Bildschirmen (16:9, 16:10) ist die Oberfläche nie kleiner
MOST = (400, 250)


def lint(screens: Screens, names) -> list[str]:
    """Eigenschaften, Bindungen und Ausdrücke, die Mojang selbst so nicht benutzt oder die das Formular nicht liefert."""
    out = []

    def look(one, path):
        for k in one:
            if not k.startswith("$") and k not in KEYS:
                out.append(f"{path}: Eigenschaft {k} benutzt Mojang so nicht")
        for b in one.get("bindings") or []:
            kind = b.get("binding_type", "global")
            if kind == "view":
                try:
                    evaluate(b["source_property_name"], lambda n: "")
                except (ValueError, TypeError) as error:
                    out.append(f"{path}: {error}")
                if b["target_property_name"] not in PICTURED:
                    out.append(f"{path}: Ziel {b['target_property_name']}")
            elif kind not in ("global", "collection", "collection_details"):
                out.append(f"{path}: Bindung {kind}")
            elif b.get("binding_name") and b["binding_name"] not in BOUND:
                out.append(f"{path}: {b['binding_name']} liefert das Formular nicht")
            if kind.startswith("collection") and b.get("binding_collection_name") != "form_buttons":
                out.append(f"{path}: Sammlung {b.get('binding_collection_name')}")
        for row in one.get("controls") or []:
            for k, v in row.items() if isinstance(row, dict) else ():
                look(v, f"{path}/{k.split('@')[0]}")

    for space in names:
        for key, (own, _) in screens.spaces.get(space, {}).items():
            look(own, f"{space}.{key}")
    return out


def inspect(root: Node, rp: Path, texts, pictures=frozenset()) -> list[str]:
    """Prüft ein aufgebautes Fenster: Art, Bilder samt Ausschnitt, feste Texte, Anker, doppelte Knopfnummern."""
    from PIL import Image
    out, sizes = [], {}

    def go(node, taken):
        try:
            kind = node.get("type")
            if kind not in KINDS:
                out.append(f"{node.path}: Art {kind}")
            for key in KEYS & node.own.keys():
                if key not in ("controls", "bindings", "button_mappings"):
                    node.get(key)
            for key in ("anchor_from", "anchor_to"):
                if node.get(key, "center") not in ANCHORS:
                    out.append(f"{node.path}: Anker {node.get(key)}")
            picture = node.get("texture", "") if kind == "image" else ""
            if picture.startswith("textures/kaw/"):
                if picture not in sizes:
                    file = rp / f"{picture}.png"
                    sizes[picture] = Image.open(file).size if file.exists() else None
                size, uv, part = sizes[picture], node.get("uv", [0, 0]), node.get("uv_size", [0, 0])
                if size is None:
                    out.append(f"{node.path}: Bild {picture} fehlt")
                elif uv[0] + part[0] > size[0] or uv[1] + part[1] > size[1]:
                    out.append(f"{node.path}: Ausschnitt {uv} {part} liegt nicht in {picture} {size}")
            elif picture and not picture.startswith("#") and pictures and picture not in pictures:
                out.append(f"{node.path}: Bild {picture} nennt auch Mojang nirgends")
            text = node.get("text", "") if kind == "label" else ""
            if re.fullmatch(r"[a-z_]+(\.[\w-]+)+", text) and text not in texts:
                out.append(f"{node.path}: Text {text} fehlt")
            index = node.get("collection_index")
            if index is not None:
                if index in taken and "bindings" not in node.own:                 # zwei dürfen sich einen Platz teilen, wenn sie sich ablösen
                    out.append(f"{node.path}: Platz {index} ist schon vergeben")
                taken.add(index)
        except (KeyError, ValueError, TypeError) as error:
            out.append(f"{node.path}: {error}")
        inside = set() if node.own.get("type") == "collection_panel" else taken
        for child in node.children:
            go(child, inside)

    go(root, set())
    return out


def check(rp: Path, vanilla=None, pictures=frozenset()) -> list[str]:
    """Alles, was sich an unseren gezeichneten Fenstern ohne Gerät prüfen lässt. Ein Fehler hier hieße beim Spieler: ein leeres Fenster."""
    names = sorted(json.loads(f.read_text(encoding="utf-8"))["namespace"] for f in (rp / "ui").glob("kaw_*.json") if '"form_buttons"' in f.read_text(encoding="utf-8"))
    screens = Screens(*[f for f in (vanilla, rp / "ui") if f])
    for space, own in STUBS.items():
        for name, stub in own.items():
            screens.spaces.setdefault(space, {}).setdefault(name, stub)
    texts = {line.split("=", 1)[0] for line in (rp / "texts/en_US.lang").read_text(encoding="utf-8").splitlines() if "=" in line}
    out = screens.problems + lint(screens, names)
    try:
        root = grow(screens, "fenster@kaw_gitter.fenster", {}, {}, "kaw_gitter")
    except (KeyError, ValueError) as error:
        return [*out, f"kaw_gitter.fenster lässt sich nicht aufbauen: {error}"]
    out += inspect(root, rp, texts, pictures)
    # Jede Kennung zeigt genau ihre Seite, und das gewöhnliche Fenster weicht nur ihnen
    form, _ = screens.find("server_form.long_form", "server_form")
    marks = {node.env["$kennung"] for node in everything(root) if "$kennung" in node.own}
    words = lambda text, wide, factor: (0, 0)   # noqa: E731
    for title in ["Hauptmenü", *sorted(marks)]:
        bind(root, {"#title_text": f"{title}§rTitel", "buttons": [{"text": "x", "icon": "textures/kaw/gui/baum/an/rund_v"}] * 400})
        measure(root, (0, 0, *MOST), words)
        pages = [node for node, _ in walk(root) if "$kennung" in node.own]
        plain = evaluate(form["bindings"][1]["source_property_name"], lambda n, t=title: f"{t}§rTitel")
        if [node.env["$kennung"] for node in pages] != ([title] if title in marks else []) or plain != (title not in marks):
            out.append(f"Kennung {title}: zeigt {[node.name for node in pages]}, gewöhnliches Fenster {plain}")
        for node, _ in walk(root):
            x, y, w, h = node.box
            if node.get("type") in ("button", "image") and w and (x < -0.01 or y < -0.01 or x + w > MOST[0] + 0.01 or y + h > MOST[1] + 0.01):
                out.append(f"{node.path}: ragt aus dem Bild ({x:.0f}, {y:.0f}, {w:.0f} x {h:.0f})")
    return sorted(set(out))


def everything(node: Node):
    yield node
    for child in node.children:
        yield from everything(child)
