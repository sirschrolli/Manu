"""Rechnet und zeichnet JSON-UI wie das Gerät – EIN Modell für alle: die Prüfung (tools/check.py) und jede Vorschau (tools/fenster.py: gezeichnete Fenster,
tools/anzeige_schau.py: Anzeigen am Bildschirm, tools/spiel_schau.py: Minispiele). `python3 tools/kaw/jsonui.py` prüft es an gemessenen Fällen.

Woher die Regeln sind: öffentliche Messungen an einem Windows-Client 1.26.70.3 (github.com/mcbe-dev/wiki, docs/json-ui; die Nummern stehen dabei) und das erste Foto
vom Gerät des Nutzers (24.12.2026). Fast nichts davon ist so, wie man es erwarten würde. Wer etwas ändert, braucht wieder eine Messung:

- Ausdrücke (`calc`): „)“ schließt nur direkt hinter einem Wert, und von mehreren hintereinander schließen die erste, dritte, fünfte (EXP-59). Was nach „))“ noch
  kommt, landet in der falschen Klammer. „0.7“ ist 0, Kommazahlen beginnen mit dem Punkt: „.7“ (EXP-27). Ergebnisse werden neu gelesen: Aus „047“ wird die Zahl 47,
  aus „12 Münzen“ 12, aus „Infernal“ unendlich (EXP-30, EXP-48) – und ein Schriftfeld, dessen Text eine Zahl ist, bleibt leer (TXT-06). Abhilfe: Inhalte mit §r oder
  einer Farbe beginnen lassen. Kommt „#name“ heraus, gilt der Wert, der so heißt (EXP-35): So wird aus einem `property_bag` ein Verzeichnis.
- Die Texte des Spiels ($actionbar_text, $container_title) sind keine Zeichenketten: Rechnen lässt sich nur mit einer Kopie (`Engine`, FILE-28).
- Variablen (`Scope`): „$x“ irgendwo weiter außen schlägt „$x|default“ weiter innen (FILE-33). `ignored` sieht nur, was außerhalb des Elements steht (FILE-34).
- Bilder (`drawn`): Das Seitenverhältnis bleibt von Haus aus, das Bild steht dann klein in der Mitte (NB-568). `fill` streckt nicht, es schneidet zu.
- Bindungen (`bind`): `"binding_condition": "visible"` rechnet erst, wenn das Element und alles darüber zu sehen ist – eine Fabrik darin baut vorher nichts (BND-32).
- Fremde Bausteine ändern: „eltern/kind“ als Schlüssel trifft ein Kind, das im Baustein selbst steht (MOD-22).
- Schichten (`overlaps`): Auf derselben Schicht fasst das Gerät gleiche Bilder und alle Texte zusammen; die Reihenfolge der Liste gilt nicht (LAY-19, LAY-58).
- Bilderfolgen (`flip_frame`): Ein Rahmen ist das ganze Bild geteilt durch `frame_count` breit; `initial_uv` wählt keinen Startrahmen (ANI-09, NB-610).
- Fabriken (`make`): `#collection_length` als Zahl erzeugt so viele Kinder aus `control_name`, als Liste von Rollen je eines aus `control_ids` (COL-22, COL-27); die
  aus `control_ids` sehen nur ihre eigenen Variablen und die in `factory_variables` (COL-29). `destroy_at_end` meint bei ihnen den Schlüssel in `control_ids` (ANI-14).
  Eine Länge gilt in dem Augenblick, in dem ihre Bindung rechnet; ist die Fabrik da noch nicht wirklich zu sehen, zählt sie als null (COL-27). Verborgen sind auch
  Fabriken unter etwas, das erst in diesem Bild erscheint, und alles, was eine andere Fabrik eben erst erzeugt hat. Ohne `"binding_condition": "always"` rechnet die
  Bindung danach nie wieder (COL-48): So fehlte auf der PlayStation des Nutzers bis zum 26.12.2026 jede Bossleiste. Und was eine Fabrik erzeugt hat, bekommt seine
  Werte ohne „always“ erst mit der nächsten Nachricht (COL-47, BND-07; im selben Film elf Bilder lang magentafarbene Kästen statt der Titelkarte). `sleepers` sucht beides.
- Schrift (`width`, LINE, TOP): feste Breiten (TXT-32), Zeilen zehn Punkte hoch, Breiten aufgerundet; ein einziges fremdes Zeichen kippt den ganzen Text in eine
  andere Schrift (TXT-30). `localize` ist von Haus aus an.

Was hier nicht vorkommt, kennt dieses Modell nicht – und dann soll es in unseren Dateien auch nicht stehen (`KEYS`)."""
import json
import math
import re
import sys
from pathlib import Path

ANCHORS = {"top_left": (0, 0), "top_middle": (0.5, 0), "top_right": (1, 0), "left_middle": (0, 0.5), "center": (0.5, 0.5), "right_middle": (1, 0.5),
           "bottom_left": (0, 1), "bottom_middle": (0.5, 1), "bottom_right": (1, 1)}
KINDS = {"panel", "image", "label", "button", "stack_panel", "collection_panel", "custom", "input_panel"}
#: Was das Spiel jedem Fenster an Variablen mitgibt (Rechner mit Tastatur; für eine Konsole: ENGINE | {"$game_pad": True, …})
ENGINE = {f"${name}": name in ("desktop_screen", "mouse", "win10_edition", "is_desktop", "microsoft_os") for name in (
    "desktop_screen pocket_screen pocket_edition win10_edition osx_edition console_edition education_edition is_console is_desktop is_ios is_ps4 xbox_one is_xbox touch game_pad mouse is_pregame "
    "is_publish pre_release trial store_disabled is_holographic apple_os google_os microsoft_os nx_os is_editor_mode_enabled ignore_add_servers fire_tv gear_vr").split()}
KEYS = {"type", "size", "offset", "layer", "anchor_from", "anchor_to", "controls", "bindings", "texture", "uv", "uv_size", "color", "alpha", "text", "shadow",
        "text_alignment", "font_scale_factor", "line_padding", "bilinear", "keep_ratio", "orientation", "collection_name", "collection_index", "default_control",
        "hover_control", "pressed_control", "locked_control", "button_mappings", "focus_enabled", "visible", "ignored", "factory", "modifications", "max_size",
        "renderer", "property_bag", "localize", "sound_name", "sound_volume", "sound_pitch", "clips_children", "default_focus_precedence", "anims", "min_size",
        "clip_direction", "clip_pixelperfect",                                         # (die Balken der Fenster; in den Anzeigen am Bildschirm laufen sie auf seiner PS5)
        "allow_clipping"}                                                              # (false: Ein Hinweis wird am Rand seines Rollfelds nicht abgeschnitten, wie Mojangs „hover_text“)
BOUND = {"#title_text", "#form_text", "#form_button_contents", "#form_button_text", "#form_button_texture", "#form_button_texture_file_system"}
PICTURED = {"#texture", "#texture_file_system", "#visible", "#text", "#collection_length", "#default_focus_precedence", "#default_focus_precedence_gamepad", "#enabled", "#alpha", "#clip_ratio"}


def read(file: Path) -> dict:
    """JSON mit Kommentaren und Schlusskommas, wie Mojang es schreibt."""
    text = file.read_text(encoding="utf-8-sig")
    text = re.sub(r'("(?:\\.|[^"\\])*")|//[^\n]*|/\*.*?\*/', lambda m: m.group(1) or "", text, flags=re.S)
    return json.loads(re.sub(r",(\s*[}\]])", r"\1", text))


# ------------------------------------------------------------------------------------------------------------ Ausdrücke
NULL = object()


class Engine(str):
    """Ein Text, den das Spiel als Objekt übergibt: Als ganzer Wert wird er zum Text, in einem Ausdruck ist er keiner."""


class Op(str):
    pass


class Quoted(str):
    """Ein Text in Anführungszeichen: Auch mit „#“ am Anfang ist er kein Name, den das Gerät nachschlägt (NB-724)."""


RANK = {"*": 4, "/": 4, "+": 3, "-": 3, "<": 2, ">": 2, "=": 2, "and": 1, "or": 1, "not": 0}
SIGNS = "*+-/<=>"
trouble = []


def sense(text: str, quoted: bool = True):
    """Was ein Wort in einem Ausdruck ist – und was aus dem Ergebnis einer Rechnung wird (NB-724)."""
    if text in ("or", "and", "not"):
        return Op(text)
    if quoted and len(text) >= 2 and text[0] in "'\"" and text[-1] == text[0]:
        return text[1:-1]
    if text.startswith("#"):
        return text
    if m := re.match(r"[ \t\n]*[+-]?\d+", text):
        n = int(m[0])
        if -2 ** 31 <= n < 2 ** 31:
            return n
    if m := re.match(r"[ \t\n]*[+-]?(\d*\.?\d+(?:[eE][+-]?\d+)?|inf(?:inity)?|nan)", text, re.I):
        return float(m[0])
    if text.lower() in ("0", "no", "false"):
        return False
    if text.lower() in ("1", "yes", "true"):
        return True
    if text and text[0] in SIGNS:
        return Op(text[0])
    return text


def split(text: str, look):
    """Zerlegt einen Ausdruck in geschachtelte Klammern (NB-721, NB-722). Ergebnis ist die innerste Klammer, die am Ende noch offen ist."""
    stack, i, n, loose = [[]], 0, len(text), False                    # loose: Eben kam eine Klammer, die nichts geschlossen hat
    def put(word):
        if word.startswith("$"):
            v = look(word)
            stack[-1].append(NULL if v is None or isinstance(v, Engine) else v)
        elif not word.startswith(")"):
            stack[-1].append(sense(word))
    def close():
        if len(stack) > 1:
            inner = stack.pop()
            stack[-1].append(inner)
    while i < n:
        c = text[i]
        if c.isspace():
            i, loose = i + 1, False
        elif c == "(":
            stack.append([])
            i, loose = i + 1, False
        elif c == ")":
            if loose:
                close()
            i, loose = i + 1, not loose
        else:
            loose = False
            if c in SIGNS:
                stack[-1].append(Op(c))
                i += 1
            elif c in "'\"":
                end = text.find(c, i + 1)
                if end < 0:
                    trouble.append(f"offene Zeichenkette: {text}")
                    return stack[-1]
                stack[-1].append(Quoted(text[i + 1:end]))
                i = end + 1
            else:
                m = re.compile(r"\$?[^\s$()*+\-/<=>]*").match(text, i)
                put(m[0])
                i = m.end()
            if i < n and text[i] == ")":                              # direkt hinter einem Wert oder Zeichen: Diese schließt
                close()
                i += 1
    return stack[-1]


def truth(v) -> bool:
    return False if v is NULL else bool(v)


def number(v):
    return 0 if v is NULL or isinstance(v, str) else v


def letters(v) -> str:
    return v if isinstance(v, str) else str(v).lower() if isinstance(v, bool) else str(v) if isinstance(v, int) else ""


def apply(op: str, a, b):
    text = isinstance(a, str), isinstance(b, str)
    if op == "and":
        return truth(a) and truth(b)
    if op == "or":
        return truth(a) or truth(b)
    if op == "=":
        return a == b if all(text) else (not truth(a) and not truth(b)) if any(text) else truth(a) == truth(b) if isinstance(a, bool) or isinstance(b, bool) else number(a) == number(b)
    if op in "<>":
        if all(text):
            return a > b if op == ">" else a < b
        if any(text):
            return truth(a) and not truth(b) if op == ">" else truth(b) and not truth(a)
        return number(a) > number(b) if op == ">" else number(a) < number(b)
    if op == "+":
        return sense(letters(a) + letters(b)) if any(text) else number(a) + number(b)
    if op == "-":
        if text[0]:
            cut = b if text[1] else letters(b) if isinstance(b, bool) else ""
            return sense(a.replace(cut, "") if cut else a)
        return a if text[1] else number(a) - number(b)
    if op == "*":
        if text[0]:
            m, right = re.match(r"%\.(\d+)s$", a), b if text[1] else letters(b) if isinstance(b, bool) else ""
            return sense(right.encode()[:int(m[1])].decode(errors="ignore") if m else right)
        return a if text[1] else number(a) * number(b)
    if text[0]:
        if not letters(b):
            trouble.append("Text durch eine Zahl geteilt: Hier bleibt das Spiel hängen")
            return 0
        return a.count(letters(b))
    if text[1] or not number(b):
        return 0 if text[1] else a
    return a / b if isinstance(a, float) or isinstance(b, float) else int(number(a) / number(b))


def solve(tokens: list, bound):
    """Rechnet eine Klammer aus (NB-727, NB-728)."""
    stack = []
    for i, token in enumerate(tokens):
        if isinstance(token, list):
            token = solve(token, bound)
        if isinstance(token, str) and not isinstance(token, (Op, Quoted)) and token.startswith("#"):
            token = bound(token) if bound else token
            token = NULL if token is None else token
        stack.append(token)
        if isinstance(token, Op):
            continue
        while len(stack) > 1 and stack[-2] in ("+", "-", "not") and isinstance(stack[-2], Op) and (len(stack) == 2 or isinstance(stack[-3], Op)):
            v, sign = stack.pop(), stack.pop()
            stack.append(not truth(v) if sign == "not" else number(v) if sign == "+" else -number(v))
        after = tokens[i + 1] if i + 1 < len(tokens) else None
        rank = RANK[after] if isinstance(after, Op) else 0
        while len(stack) > 2 and isinstance(stack[-2], Op) and RANK[stack[-2]] >= max(rank, 1) and not isinstance(stack[-3], Op):
            b, op, a = stack.pop(), stack.pop(), stack.pop()
            stack.append(apply(op, a, b))
    if len(stack) != 1:
        trouble.append("ungültiger Ausdruck")
        return NULL
    return 0 if isinstance(stack[0], Op) else stack[0]


def calc(text: str, look=lambda name: None, bound=None):
    """Rechnet einen Ausdruck („(…)“) aus: `look` gibt Variablen ($name), `bound` Werte einer Bindung (#name). NULL, wenn nichts herauskommt."""
    got = solve(split(text, look), bound)
    if bound and isinstance(got, str) and not isinstance(got, (Op, Quoted)) and got.startswith("#"):          # EXP-35: Das Ergebnis wird noch einmal nachgeschlagen
        got = bound(got)
        got = NULL if got is None else got
    return got


# ------------------------------------------------------------------------------------------------------------ Bilder
def drawn(w: float, h: float, uv: tuple, keep_ratio=True, fill=False, nineslice=False, clipped=False) -> tuple:
    """Wohin ein Bild gemalt wird und welcher Teil davon: (x, y, Breite, Höhe im Feld, u, v, Breite, Höhe im Bild). `uv`: der gewählte Teil (u, v, Breite, Höhe)."""
    u, v, uw, vh = uv
    if nineslice or clipped:
        return 0, 0, w, h, u, v, uw, vh
    if fill:                                                          # füllt das Feld und schneidet ab, was übersteht
        if uw / vh <= w / h:
            cut = uw * h / w
            return 0, 0, w, h, u, v + (vh - cut) / 2, uw, cut
        cut = vh * w / h
        return 0, 0, w, h, u + (uw - cut) / 2, v, cut, vh
    if keep_ratio:
        s = min(w / uw, h / vh)
        return (w - s * uw) / 2, (h - s * vh) / 2, s * uw, s * vh, u, v, uw, vh
    return 0, 0, w, h, u, v, uw, vh


def flip_frame(sheet: int, frames: int, n: int) -> tuple:
    """Ein Rahmen einer Bilderfolge (flip_book): Anfang und Breite. Es zählt die ganze Breite des Bilds geteilt durch `frame_count`, nicht `uv_size` (NB-610)."""
    return n * sheet / frames, sheet / frames


def _nested(text: str) -> list:
    """Ein Ausdruck, wie ihn jeder lesen würde: jede Klammer schließt."""
    stack = [[]]
    for word in re.findall(r"'[^']*'|\"[^\"]*\"|[()*+\-/<=>]|[^\s()*+\-/<=>]+", text):
        if word == "(":
            stack.append([])
        elif word == ")":
            if len(stack) > 1:
                inner = stack.pop()
                stack[-1].append(inner)
        else:
            stack[-1].append(word)
    return stack[0]


def misread(text: str) -> str:
    """Was das Gerät in einem Ausdruck anders liest, als es dasteht – leer, wenn alles stimmt."""
    if odd := re.search(r"(?<![\w.'])\d+\.\d+(?![\w.'])", re.sub(r"'[^']*'", "''", text)):
        return f"{odd[0]} liest das Gerät als ganze Zahl {int(float(odd[0]))}; Kommazahlen beginnen mit dem Punkt (.7)"        # EXP-27

    def bare(tree):
        while isinstance(tree, list) and len(tree) == 1:
            tree = tree[0]
        return [bare(t) for t in tree] if isinstance(tree, list) else tree
    clean = lambda tree: [clean(t) for t in tree] if isinstance(tree, list) else str(tree).lstrip("\0").strip("'\"")  # noqa: E731
    same = lambda tree: [same(t) for t in tree] if isinstance(tree, list) else str(sense(tree)) if tree[:1] not in "#$'\"" and tree not in RANK and tree not in SIGNS else tree.strip("'\"")  # noqa: E731
    # EXP-59: Nach „))“ darf nichts mehr folgen – es gehört für das Gerät noch in die innere Klammer
    return "" if bare(clean(split(text, lambda word: f"\0{word}"))) == bare(same(_nested(text))) else "nach „))“ rechnet das Gerät in der falschen Klammer weiter"


def expressions(tree):
    """Alle Ausdrücke in einer Datei der Oberfläche: (Weg, Text)."""
    stack = [("", tree)]
    while stack:
        path, node = stack.pop()
        if isinstance(node, dict):
            stack += [(f"{path}/{k}", v) for k, v in node.items() if k not in ("text",) or not isinstance(v, str)]
        elif isinstance(node, list):
            stack += [(path, v) for v in node]
        elif isinstance(node, str) and node.startswith("(") and re.search(r"[#$]\w", node):
            yield path, node


def evaluate(text: str, get):
    """Rechnet einen Ausdruck wie „(not ((#a - 'b') = #a))“; `get` gibt den Wert von #name oder $name. ValueError, wenn das Gerät damit nichts anfangen kann."""
    before = len(trouble)
    got = calc(text, get, get)
    if len(trouble) > before:
        raise ValueError(f"{trouble.pop()}: {text}")
    return "" if got is NULL else got


# ------------------------------------------------------------------------------------------------------------ Schrift
#: Zeilenhöhe; so weit unter dem oberen Rand der Zeile beginnen Großbuchstaben, so hoch sind sie (am Foto gemessen: Ihre Mitte ist die der Zeile, auf 0,2 Punkte)
LINE, TOP, CAPS = 10, 1.5, 7
WIDTHS = {**dict.fromkeys("!',.:;i|", 2), **dict.fromkeys("`l", 3), **dict.fromkeys(' "()*I[]t{}', 4), **dict.fromkeys("<>fk", 5), **dict.fromkeys("@~", 7), **dict.fromkeys("—■", 9)}
#: Zeichen, die die Grundschrift hat. Alles andere (etwa „•“, „★“, „✦“, „→“) zeichnet das Spiel mit der Ersatzschrift – und zwar den ganzen Text; was wir davon brauchen,
#: tauscht core/text.js (LETTERS) gegen eigene Bildzeichen. „·“, „…“, „—“, „■“, „×“, „–“, „█“ und „░“ standen in den Filmen auf der PS5 in der Grundschrift (24.12.: 12, 44 und
#: 62 s), „•“ kippte dort ein ganzes Fenster. Die Anführungszeichen sind nur erschlossen: Mojangs eigene deutsche Texte sind voll davon; „«»▌“ stehen in den ersten 224 Zeichen (NB-526)
SAFE = {chr(i) for i in range(32, 127)} | set("ÄÖÜäöüßéèêëàâçîïôùûÉ½–—·…■×█░▌«»„“”‘’\u00a0") | {"\n"}
OWN = re.compile("[\ue000-\uf8ff]")
#: Unsere eigenen Zeichen (font/glyph_E?.png): Zeichen -> (Bild, erste sichtbare Spalte, Zahl der sichtbaren Spalten). Ein Bildpunkt ist ein Punkt (NB-541, Foto)
signs: dict = {}


def load_signs(rp: Path) -> None:
    if signs.get("rp") == str(rp):
        return
    from PIL import Image
    signs.clear()
    signs["rp"] = str(rp)
    for sheet in (Path(rp) / "font").glob("glyph_??.png"):
        if not sheet.stem[-2:].upper()[0] in "EF":
            continue
        page = Image.open(sheet).convert("RGBA")
        side = page.width // 16
        for i in range(256):
            cell = page.crop((i % 16 * side, i // 16 * side, i % 16 * side + side, i // 16 * side + side))
            if ink := cell.getbbox():
                signs[chr(int(sheet.stem[-2:], 16) << 8 | i)] = (cell, ink[0], ink[2] - ink[0])


def plain(text: str) -> str:
    return re.sub("§.", "", text)


def foreign(text: str) -> str:
    """Die Zeichen eines Texts, die ihn in die Ersatzschrift kippen."""
    return "".join(sorted({c for c in plain(text) if c not in SAFE and not OWN.match(c)}))


def wide(letter: str) -> float:
    """So weit rückt das Spiel nach einem Zeichen vor (samt Abstand)."""
    if OWN.match(letter):
        return signs[letter][2] + 1 if letter in signs else 4
    return WIDTHS.get(letter, 6)


def width(line: str, scale: float = 1) -> int:
    """So breit misst das Spiel eine Zeile (der Abstand hinter dem letzten Zeichen zählt mit, gerundet wird auf)."""
    bold = "§l" in line
    return math.ceil(round(sum(wide(c) + bold for c in plain(line)) * scale, 4))


def wrap(text: str, scale: float = 1, room=None) -> list:
    """Zeilen, wie das Spiel sie umbricht: an Leerzeichen, sobald das Feld zu schmal ist; ein zu langes Wort mitten im Wort."""
    lines = []
    for line in text.split("\n"):
        now = ""
        for word in line.split(" "):
            longer = f"{now} {word}" if now else word
            if room is not None and now and width(longer, scale) > room + 0.01:
                lines.append(now)
                longer = word
            while room is not None and width(longer, scale) > room + 0.01 and len(longer) > 1:
                cut = next((i for i in range(len(longer) - 1, 0, -1) if width(longer[:i], scale) <= room + 0.01 and longer[i - 1] != "§"), 1)
                lines.append(longer[:cut])
                longer = longer[cut:]
            now = longer
        lines.append(now)
    return lines


def spoken(text: str, wide=None, scale: float = 1) -> tuple:
    """Größe eines Texts: (breit, hoch). `wide`: Breite des Felds, falls es eine hat."""
    lines = wrap(text, scale, wide)
    return max(width(line, scale) for line in lines), LINE * scale * len(lines)


# ------------------------------------------------------------------------------------------------------------ Aufbau
class Scope:
    """Variablen eines Elements und dessen, was darum herum steht. Feste Werte gelten vor |default, egal wo sie stehen."""
    __slots__ = ("own", "outer")

    def __init__(self, own=None, outer=None):
        self.own, self.outer = {} if own is None else own, outer

    def _find(self, name):
        for key in (name, f"{name}|default"):
            now = self
            while now is not None:
                if now.own.get(key) is not None:
                    return now.own[key]
                now = now.outer
        return None

    def __contains__(self, name):
        return self._find(name) is not None

    def __getitem__(self, name):
        if (v := self._find(name)) is None:
            raise KeyError(name)
        return v

    def get(self, name, fallback=None):
        v = self._find(name)
        return fallback if v is None else v


def modify(array: list, change: dict) -> list:
    """Eine Änderung an einer Liste eines vorhandenen Bausteins („modifications“)."""
    more = change.get("value")
    more = more if isinstance(more, list) else [] if more is None else [more]
    kind, name = change.get("operation"), change.get("control_name") or change.get("target_control")
    at = next((i for i, row in enumerate(array) if isinstance(row, dict) and any(k.split("@")[0] == name for k in row)), None)
    if kind == "insert_front":
        return more + array
    if kind == "insert_back":
        return array + more
    if at is None:
        trouble.append(f"modifications: {kind} findet {name} nicht")
        return array
    return {"insert_before": array[:at] + more + array[at:], "insert_after": array[:at + 1] + more + array[at + 1:], "remove": array[:at] + array[at + 1:],
            "replace": array[:at] + more + array[at + 1:]}.get(kind, array)


class Screens:
    """Alle Dateien der Oberfläche: erst Mojangs (nur gelesen), darüber unsere."""

    def __init__(self, *folders):
        self.spaces, self.problems, self.globals = {}, [], dict(ENGINE)
        for folder in folders:
            for file in sorted(Path(folder).rglob("*.json")):
                if file.name == "_global_variables.json":
                    self.globals |= {k: v for k, v in read(file).items() if k.startswith("$")}
                if file.name.startswith("_"):
                    continue
                try:
                    content = read(file)
                except ValueError as error:
                    if folder == folders[-1]:
                        self.problems.append(f"{file.name}: {error}")
                    continue
                self.spaces.setdefault(content.get("namespace", file.stem), {})
                for key, own in content.items():
                    if isinstance(own, dict):
                        self.add(content.get("namespace", file.stem), key, own)

    def add(self, space: str, key: str, own: dict) -> None:
        """Ein Baustein, wie er in einer Datei steht; gibt es ihn schon, ergänzt oder ändert er ihn."""
        if "/" in key:                                                             # „eltern/kind“: ein Kind, das im Baustein selbst steht (MOD-22, NB-211)
            top, *way = key.split("/")
            node = self.spaces.get(space, {}).get(top, (None, ""))[0]
            for step in way:
                rows = (node or {}).get("controls") or []
                node = next((v for row in rows for k, v in row.items() if k.partition("@")[0] == step), None)
            if node is None:
                self.problems.append(f"{space}: {key} gibt es nicht")
            else:
                node.update(own)
            return
        name, _, base = key.partition("@")
        old, was = self.spaces.setdefault(space, {}).get(name, ({}, ""))
        new = {**old, **{k: v for k, v in own.items() if k != "modifications"}}
        for change in own.get("modifications", []):
            new[change["array_name"]] = modify(list(new.get(change["array_name"]) or []), change)
        self.spaces[space][name] = (new, base or was)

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
    """Ein Steuerelement mit seinen Variablen. `bag`: was Bindungen hineinschreiben. `box`: (x, y, breit, hoch), `z`: Schicht von der Wurzel her."""

    def __init__(self, name, own, env, space, parent, screens):
        self.name, self.own, self.env, self.space, self.parent, self.screens = name, own, env, space, parent, screens
        self.children, self.bag, self.index, self.box, self.z, self.clock = [], {}, None, None, 0, 0.0
        self.path = f"{parent.path}/{name}" if parent else name
        self.visible, self.made, self.fresh, self.key, self.shade = True, None, False, name, 1.0
        self.lit, self.length = None, None                                          # wirklich zu sehen (nach dem letzten Bild); die Länge, die für seine Fabrik gilt
        self.asleep = False                                                         # eben erst von einer Fabrik erzeugt: Seine Bindungen warten auf die nächste Nachricht

    def get(self, key, fallback=None):
        return value(self.own.get(key, fallback), self.env)

    @property
    def props(self):
        """Eigenschaften mit eingesetzten Variablen (für Werkzeuge, die darin blättern)."""
        return {k: self.get(k) for k in self.own if not k.startswith("$") and k not in ("controls", "bindings", "modifications", "variables")}

    def now(self, key, fallback=None, seconds=None, sheet=None):
        """Der Wert einer Eigenschaft in diesem Augenblick, auch wenn eine Bewegung ihn führt."""
        seconds = self.clock if seconds is None else seconds
        v = self.get(key, fallback)
        kinds = {"offset": "offset", "size": "size", "alpha": "alpha", "uv": ("uv", "flip_book"), "color": "color", "clip_ratio": "clip"}.get(key, ())
        for ref in self.get("anims", []) or []:
            move, _ = moving(self, ref, seconds, sheet)
            if move and move.get("anim_type") in (kinds if isinstance(kinds, tuple) else (kinds,)):
                v = ref
        return moving(self, v, seconds, sheet)[1] if isinstance(v, str) and v.startswith("@") else v

    def walk(self):
        yield self
        for c in self.children:
            yield from c.walk()


def value(raw, env):
    """Eine Eigenschaft: fest, aus einer Variablen oder aus Variablen ausgerechnet, auch in Listen. Erst hier wird ein Text des Spiels zum Text."""
    if isinstance(raw, list):
        return [value(v, env) for v in raw]
    for _ in range(20):
        if not isinstance(raw, str) or not raw or isinstance(raw, Engine):
            return str.__str__(raw) if isinstance(raw, Engine) else raw
        if re.fullmatch(r"\$\w+", raw):
            if raw not in env:                                                     # das Spiel lässt dann den Namen stehen und schreibt es ins Protokoll (FILE-10)
                trouble.append(f"Variable {raw} fehlt")
                return raw
            raw = env[raw]
            if isinstance(raw, list):
                return value(raw, env)
        elif raw.startswith("(") and "#" not in raw:
            got = calc(raw, env.get)
            if got is NULL or got == raw:
                return raw
            raw = got
        else:
            return raw
    return raw


def applies(v) -> bool:
    """Ob ein Eintrag in `variables` gilt: true, eine Zahl außer 0, ein nicht leerer Text (FILE-51)."""
    return truth(v)


def grow(screens: Screens, key: str, own: dict, env, space: str, parent=None, depth=0):
    """Baut den Baum eines Elements auf: jedes Kind mit seinen Variablen. None, wenn es mit `ignored` wegfällt."""
    if depth > 60:
        raise ValueError(f"zu tief: {key}")
    outer = env if isinstance(env, Scope) else Scope({**screens.globals, **env})
    if key.startswith("$") and "@" not in key:
        key = value(key, outer)
    name, _, ref = key.partition("@")
    ref, base = value(ref, outer), {}
    if ref:
        base, space = screens.find(ref, space)
    merged = {**base, **{k: v for k, v in own.items() if v is not None}}
    hidden = value(merged["ignored"], outer) if "ignored" in merged else False
    if hidden is True or isinstance(hidden, int) and hidden != 0:
        return None
    mine = {}
    for k, v in merged.items():
        if k.startswith("$"):
            mine[k] = value(v, outer) if isinstance(v, str) and (v.startswith("(") or v.startswith("$") and v in outer) else v
    node = Node(name, merged, Scope(mine, outer), space, parent, screens)
    extra = merged.get("variables") or []
    for entry in extra if isinstance(extra, list) else [extra]:
        if applies(value(entry.get("requires", False), node.env)):
            mine.update({k: v for k, v in entry.items() if k != "requires"})
    node.bag = {k: value(v, node.env) for k, v in (merged.get("property_bag") or {}).items()}
    node.visible, node.key = visible(node), key
    node.index = value(merged["collection_index"], node.env) if merged.get("collection_index") is not None else parent.index if parent else None
    controls = merged.get("controls") or []
    if isinstance(controls, str):
        controls = value(controls, node.env)
    for row in controls:
        for k, v in row.items():
            if (child := grow(screens, k, v or {}, node.env, space, node, depth + 1)) is not None:
                node.children.append(child)
    return node


def visible(node: Node) -> bool:
    return node.get("visible", True) is not False


def make(node: Node, wanted) -> bool:
    """Eine Fabrik erzeugt ihre Kinder. `wanted`: eine Zahl oder eine Liste von Rollen; alles andere zählt als eine Rolle ohne Namen (COL-27). Wahr, wenn sich etwas änderte."""
    factory = node.get("factory")
    if not isinstance(factory, dict):
        return False
    roles = wanted if isinstance(wanted, list) else [""] * wanted if isinstance(wanted, int) and not isinstance(wanted, bool) and wanted >= 0 else [""]
    roles = tuple(roles)
    if node.made == roles:
        return False
    node.children = [c for c in node.children if not c.fresh]
    one, many = value(factory.get("control_name"), node.env), value(factory.get("control_ids"), node.env) or {}
    handed = {k: node.env.get(k) for k in factory.get("factory_variables") or [] if node.env.get(k) is not None}
    for i, role in enumerate(roles):
        ref = value(one or many.get(role) or "", node.env)
        if not ref:
            continue
        space, name = node.space, ref.split("@")[-1]
        child = grow(node.screens, f"{name.split('.')[-1]}@{name}", {}, node.env if one else {**node.screens.globals, **handed}, space, node, 1)
        if child is not None:
            for part in child.walk():
                part.index = i if part.own.get("collection_index") is None and part.index == node.index else part.index
                part.lit, part.asleep = False, True
            child.fresh = True
            node.children.append(child)
    node.made = roles
    return True


def announce(root: Node, factory: str, role: str, given: dict) -> list:
    """Das Spiel meldet etwas an eine seiner Fabriken (Aktionsleiste, Titel): Jede dieses Namens ersetzt ihr Kind (COL-14, COL-17). Gibt die neuen Kinder zurück."""
    out = []
    for node in list(root.walk()):
        spec = node.get("factory")
        if isinstance(spec, dict) and spec.get("name") == factory and (ref := (spec.get("control_ids") or {}).get(role)):
            node.children = [c for c in node.children if not c.fresh]
            child = grow(node.screens, f"{role}@{ref.split('@')[-1]}", {}, given, node.space, node, 1)
            if child is not None:
                for part in child.walk():
                    part.lit, part.asleep = False, True
                child.fresh = True
                node.children.append(child)
                out.append(child)
    return out


# ------------------------------------------------------------------------------------------------------------ Bindungen
def bind(root: Node, form: dict, index=None) -> None:
    """Trägt ein, was ein Formular liefert („#title_text“, „#form_text“, `buttons`: Liste aus text und icon), bis sich nichts mehr ändert."""
    buttons = form.get("buttons", [])
    world = {"#form_button_contents": [b.get("kind", "button") for b in buttons], "#form_button_length": len(buttons), **{k: v for k, v in form.items() if k.startswith("#")}}
    for node in root.walk():
        node.bag = {k: value(v, node.env) for k, v in (node.own.get("property_bag") or {}).items()}
        node.visible, node.length = visible(node), None
    root.lit = None
    settle(root, world, buttons=buttons)


def seek(node: Node, name: str, near: bool):
    """Das Element, das eine Bindung mit `source_control_name` meint: von der Wurzel (`near`: vom Elternteil) aus das erste in der Breite (BND-25)."""
    start = node.parent or node
    while not near and start.parent:
        start = start.parent
    row = [start]
    while row:
        for one in row:
            if one.name == name:
                return one
        row = [c for one in row for c in one.children]
    return None


LATER = ("visibility_changed", "visible", "always_when_visible")


def seen(node: Node) -> bool:
    """Ob ein Element und alles, worin es steckt, sichtbar ist."""
    while node:
        if not node.visible:
            return False
        node = node.parent
    return True


def show(node: Node, above=True) -> bool:
    """Das Spiel geht durch, was wirklich zu sehen ist: selbst sichtbar und alles darüber auch. Wahr, wenn sich etwas änderte."""
    now = above and node.visible
    changed, node.lit = node.lit is not now, now
    for child in node.children:
        changed |= show(child, now)
    return changed


def frame(root: Node, world: dict, buttons=()) -> bool:
    """Ein Bild: alle Bindungen einmal, von oben nach unten. `world`: was das Spiel global liefert, `buttons`: die Knöpfe eines Formulars. Wahr, solange sich noch etwas
    ändert."""
    if root.lit is None:                                                           # der Bildschirm geht eben auf
        show(root)
    changed, row = False, [root]
    while row:
        node = row.pop()
        was = node.visible
        bindings = [{k: value(v, node.env) if isinstance(v, str) and v.startswith("$") else v for k, v in b.items()} for b in node.own.get("bindings") or [] if isinstance(b, dict)]
        for b in bindings:
            kind, name = b.get("binding_type", "global"), b.get("binding_name")
            if b.get("binding_condition") == "visible" and not seen(node):          # erst, wenn man es sieht (BND-32)
                continue
            if node.asleep and b.get("binding_condition", "none") == "none":
                continue
            if kind == "view":
                source = seek(node, b["source_control_name"], b.get("resolve_sibling_scope")) if b.get("source_control_name") else node
                if source is None:
                    trouble.append(f"{node.path}: {b['source_control_name']} gibt es nicht")
                    continue
                raw = b["source_property_name"]
                got = calc(raw, node.env.get, source.bag.get) if raw[:1] == "(" else source.bag.get(raw, NULL)
                into = b["target_property_name"]
            elif name is None or kind == "global" and b.get("binding_condition") in LATER:
                continue
            elif kind == "collection":
                entry = buttons[node.index] if node.index is not None and node.index < len(buttons) else {}
                got = {"#form_button_text": entry.get("text", ""), "#form_button_texture": entry.get("icon") or "", "#form_button_texture_file_system": "InUserPackage"}.get(name, NULL)
                into = b.get("binding_name_override", name)
            elif kind == "global" and (name in world or buttons != ()):
                got, into = world.get(name, ""), b.get("binding_name_override", name)
            elif kind == "global" and name[:1] == "(":
                got, into = calc(name, node.env.get, world.get), b.get("binding_name_override", name)
            else:
                continue
            if into == "#visible":
                node.visible = got if isinstance(got, bool) else True                # was kein Ja oder Nein ist, zählt als Ja (BND-27)
                node.bag[into] = node.visible
            elif (new := into not in node.bag or type(node.bag[into]) is not type(got) or node.bag[into] != got) or into == "#collection_length":
                if into == "#collection_length" and (new or node.length is None or b.get("binding_condition") == "always"):
                    node.length = got if node.lit else 0                            # (COL-27)
                node.bag[into], changed = got, changed or new
        # „visible“ und „always_when_visible“ gelten nur, solange das Element zu sehen ist; „visibility_changed“ in dem Augenblick, in dem es erscheint UND in dem es
        # verschwindet: Dann übernimmt es schon, was ihm nicht mehr gehört (BND-18, gemessen in design/json-ui-claims.mdx 6.11)
        for b in bindings:
            when = b.get("binding_condition")
            if b.get("binding_type", "global") == "global" and when in LATER and (node.visible != was if when == "visibility_changed" else seen(node)):
                into, got = b.get("binding_name_override", b["binding_name"]), world.get(b["binding_name"], "")
                if into not in node.bag or node.bag[into] != got:
                    node.bag[into], changed = got, True
                if into == "#collection_length":
                    node.length = got if node.lit else 0
        changed |= node.visible != was
        if "factory" in node.own and node.length is not None:
            changed |= make(node, node.length)
        row.extend(reversed(node.children))
    return show(root) or changed


def settle(root: Node, world: dict, frames=8, buttons=()) -> None:
    """Eine Nachricht, und so viele Bilder zeichnet das Spiel mindestens, bis die nächste kommt."""
    for node in root.walk():
        node.asleep = False
    for _ in range(frames):
        if not frame(root, world, buttons):
            break


# ------------------------------------------------------------------------------------------------------------ Bewegungen
def _bounce(t):
    for low, shift, lift in ((1 / 2.75, 0, 0), (2 / 2.75, 1.5 / 2.75, .75), (2.5 / 2.75, 2.25 / 2.75, .9375), (9, 2.625 / 2.75, .984375)):
        if t < low:
            return 7.5625 * (t - shift) ** 2 + lift
    return 1


def _both(way):
    return lambda t: way(2 * t) / 2 if t < .5 else 1 - way(2 - 2 * t) / 2


_IN = {"quad": lambda t: t * t, "cubic": lambda t: t ** 3, "quart": lambda t: t ** 4, "quint": lambda t: t ** 5, "sine": lambda t: 1 - math.cos(math.pi * t / 2), "expo": lambda t: 2 ** (10 * t - 10),
       "circ": lambda t: 1 - math.sqrt(max(0, 1 - t * t)), "bounce": lambda t: 1 - _bounce(1 - t), "back": lambda t: 2.70158 * t ** 3 - 1.70158 * t * t}
EASE = {"linear": lambda t: t, "spring": lambda t: (math.sin(math.pi * t * (2.5 * t ** 3 + .2)) * (1 - t) ** 2.2 + t) * (1 + 1.2 * (1 - t)), **{f"in_{k}": f for k, f in _IN.items()},
        **{f"out_{k}": (lambda f: lambda t: 1 - f(1 - t))(f) for k, f in _IN.items()}, **{f"in_out_{k}": _both(f) for k, f in _IN.items()}}


def endless(node: Node) -> list:
    """Die Arten der Bewegungen, die auf diesem Teil nie zu Ende gehen. Sie laufen auch, wenn es niemand sieht, und eine von `size` oder `offset` lässt das Gerät jedes Bild
    alle Plätze neu berechnen (NB-604, NB-605): Was nur manchmal da ist, gehört in eine Fabrik."""
    out = []
    for ref in [*(node.get("anims") or []), *(node.get(key) for key in ("alpha", "offset", "size", "uv", "color", "clip_ratio"))]:
        ref, met = value(ref, node.env), []
        while isinstance(ref, str) and ref.startswith("@") and ref not in met:
            met.append(ref)
            try:
                move, _ = node.screens.find(ref[1:], node.space)
            except KeyError:
                break
            ref = value(move.get("next"), node.env)
            if move["anim_type"] == "flip_book" and value(move.get("looping", True), node.env) or ref in met:
                out.append(move["anim_type"])
                break
    return out


def moving(node: Node, ref: str, t: float, sheet=None) -> tuple:
    """(Bewegung, Wert) einer Kette von Bewegungen nach `t` Sekunden. Eine Bilderfolge gibt (Anfang, Breite) in ihrem Bild (`sheet`: dessen Breite)."""
    for _ in range(5000):
        ref = value(ref, node.env)
        try:
            move, _ = node.screens.find(ref[1:], node.space)
        except KeyError:
            trouble.append(f"{node.path}: Bewegung {ref} fehlt")
            return None, None
        kind = move["anim_type"]
        if kind == "flip_book":
            n, count = int(t * max(0.1, value(move.get("fps", 0), node.env))), value(move.get("frame_count", 1), node.env)
            if move.get("initial_uv", [0, 0]) != [0, 0]:
                trouble.append(f"{node.path}: initial_uv wählt keinen Startrahmen")
            return move, flip_frame(sheet or count, count, n % count if move.get("looping", True) else min(n, count - 1))
        long = max(0.01, float(value(move.get("duration", 1), node.env)))
        if t > long and "next" in move:
            t, ref = t - long, move["next"]
            continue
        if kind == "wait":                                                         # solange gewartet wird, gilt, was die nächste Bewegung als Anfang hat
            return move, None
        f = EASE.get(move.get("easing", "linear"), EASE["linear"])(min(1, t / long)) if t < long else 1
        a, b = value(move["from"], node.env), value(move["to"], node.env)
        if isinstance(a, list):
            return move, [x if x == y else x + (y - x) * f if isinstance(x, (int, float)) and isinstance(y, (int, float)) else (x, y, f) for x, y in zip(a, b)]
        return move, a + (b - a) * f
    return None, None


# ------------------------------------------------------------------------------------------------------------ Lage
TERM = re.compile(r"([+-]?)\s*(\d*\.?\d+)\s*(px|%cm|%sm|%c|%x|%y|%)?")


def terms(raw) -> list:
    """Eine Länge als Liste aus (Einheit, Zahl). Zahlen ohne Einheit zählen in einem Text nicht (LAY-34)."""
    if isinstance(raw, tuple):                                                    # eine Bewegung zwischen zwei Längen
        a, b, f = raw
        return [(u, n * (1 - f)) for u, n in terms(a)] + [(u, n * f) for u, n in terms(b)]
    if isinstance(raw, (int, float)):
        return [("px", float(raw))]
    out, sign = [], 1
    for s, number, unit in TERM.findall(str(raw).lower()):
        sign = {"+": 1, "-": -1}.get(s, sign)
        if unit:
            out.append((unit, sign * float(number) / (1 if unit == "px" else 100)))
        else:
            trouble.append(f"Länge „{raw}“: {number} ohne px oder %")
    return out


def length(raw, whole: float, own: float = 0):
    """Eine Länge in Punkten, None, wenn sie sich nach dem Inhalt richtet. `whole`: das Elternteil. `own`: was innen steht (für „100%c“)."""
    if raw is None or raw == "default":
        return None
    parts = terms(raw)
    if any(u in ("%c", "%cm") for u, _ in parts) and not own:
        return None
    return sum(n * whole if u == "%" else own * (n if u == "%c" else 1) if u in ("%c", "%cm") else n if u == "px" else 0 for u, n in parts)


def said(node: Node) -> str:
    """Der Text eines Schriftfelds. Eine Zahl oder nichts bleibt leer."""
    text = node.get("text", "")
    if isinstance(text, str) and text.startswith("#") and not text.startswith("##"):
        text = node.bag.get(text, "")
        if text is not NULL and not isinstance(text, str):
            trouble.append(f"{node.path}: Der Text ist eine Zahl ({text}), das Gerät zeigt ihn nicht")
    return text if isinstance(text, str) else ""


def _size(node: Node, pw: float, ph: float, words, room=(None, None)) -> tuple:
    """Größe eines Elements; `room`: was ein Stapel auf seiner Achse zuteilt („fill“)."""
    kind, spec, whole = node.get("type"), node.now("size", ["default", "default"]), (pw, ph)
    if not isinstance(spec, list):
        spec = ["default", "default"]
    tied = [node.bag.get(f"#size_binding_{axis}") for axis in "xy"]
    if any(isinstance(v, (int, float)) for v in tied):                             # gebundene Größe: ein Vielfaches des Elternteils; sonst bleibt vom Angegebenen das erste Glied (LAY-10, LAY-11)
        first = lambda raw: raw if not isinstance(raw, str) or raw in ("default", "fill") else TERM.search(raw).group().strip()  # noqa: E731
        spec = [f"{100 * v}%" if isinstance(v, (int, float)) else first(raw) for v, raw in zip(tied, spec)]
    flat = node.get("orientation", "vertical") == "horizontal"
    natural = "text" if kind == "label" else "stack" if kind == "stack_panel" else "parent"
    out, bounds = [None, None], [(node.get(k) or ["default", "default"]) for k in ("min_size", "max_size")]

    def fit(i, v):
        """min_size und max_size gelten, bevor die andere Seite daraus gerechnet wird (NB-309)."""
        for raw, pick in zip(bounds, (max, min)):
            if raw[i] != "default" and (limit := length(raw[i], whole[i], v)) is not None:
                v = pick(v, limit)
        return v

    units = [set() if raw in ("default", "fill") else {u for u, _ in terms(raw)} for raw in spec]
    for i, raw in enumerate(spec):
        if raw == "fill":
            out[i] = fit(i, room[i] or 0)
        elif raw == "default":
            out[i] = None if natural == "text" or natural == "stack" and i == (0 if flat else 1) else fit(i, whole[i])
        elif not units[i] & {"%c", "%cm", "%sm", "%x", "%y"}:
            out[i] = fit(i, length(raw, whole[i]))
    if kind == "label" and None in out:
        factor = node.get("font_scale_factor", 1) or 1
        w, h = words(said(node), out[0], factor)
        padding = (node.get("line_padding", 0) or 0) * (len(wrap(said(node), factor, out[0])) if node.get("line_padding", 0) else 0)
        out = [fit(0, w) if out[0] is None else out[0], fit(1, h + padding) if out[1] is None else out[1]]
    if None in out and any(out[i] is None and not units[i] & {"%x", "%y"} for i in (0, 1)):
        given = [0 if v is None else v for v in out]
        kids = [_size(c, *given, words) for c in node.children if c.visible]
        for i, raw in enumerate(spec):
            if out[i] is None and not units[i] & {"%x", "%y"}:
                parts = [("%c", 1)] if raw == "default" else terms(raw)
                out[i] = fit(i, sum(n * whole[i] if u == "%" else n * sum(k[i] for k in kids) if u == "%c" else max([k[i] for k in kids], default=0) if u == "%cm" else n if u == "px" else 0 for u, n in parts))
    for i in (0, 1):                                                               # Anteile der eigenen anderen Seite
        if out[i] is None:
            out[i] = fit(i, sum(n * whole[i] if u == "%" else n * (out[0] or 0) if u == "%x" else n * (out[1] or 0) if u == "%y" else n if u == "px" else 0 for u, n in terms(spec[i])))
    return tuple(out)


def size_of(node: Node, pw: float, ph: float, words=spoken) -> tuple:
    """Größe eines Elements in einem Feld von pw × ph."""
    return _size(node, pw, ph, words)


def measure(node: Node, parent, words=spoken, size=None) -> None:
    """Größe und Lage des Elements und allem darin. `parent`: (x, y, breit, hoch); `words(text, breit, faktor)` gibt die Größe eines Texts."""
    px, py, pw, ph = parent
    w, h = size or _size(node, pw, ph, words)
    if any(u == "%sm" for raw in (node.get("size", []) or []) if isinstance(raw, str) for u, _ in terms(raw)) and node.parent:
        near = [_size(c, pw, ph, words) for c in node.parent.children if c is not node and c.visible]
        w, h = (max([n[i] for n in near], default=0) + sum(n for u, n in terms(raw) if u == "px") if isinstance(raw, str) and "%sm" in raw else v for i, (raw, v) in enumerate(zip(node.get("size"), (w, h))))
    a, b = (ANCHORS.get(node.get(k, "center"), ANCHORS["center"]) for k in ("anchor_from", "anchor_to"))
    move = [sum(n * (whole if u == "%" else 1) for u, n in terms(raw)) if raw is not None else 0 for raw, whole in zip(node.now("offset", [0, 0]) or [0, 0], (pw, ph))]
    if node.parent is not None and node.parent.get("type") == "stack_panel" and size:
        x, y = px, py
    else:
        x, y = px + a[0] * pw - b[0] * w + move[0], py + a[1] * ph - b[1] * h + move[1]
    node.box = (x, y, w, h)
    if node.get("type") == "stack_panel":
        flat = node.get("orientation", "vertical") == "horizontal"
        axis, shown = 0 if flat else 1, [c for c in node.children if c.visible]
        fills = [c for c in shown if (c.get("size") or ["", ""])[axis] == "fill"]
        fixed = {id(c): _size(c, w, h, words) for c in shown if c not in fills}
        share = max(0, (w, h)[axis] - sum(s[axis] for s in fixed.values())) / len(fills) if fills else 0
        flow = 0
        for child in node.children:
            size = fixed.get(id(child)) or _size(child, w, h, words, (share, None) if flat else (None, share))
            measure(child, (x + flow if flat else x, y if flat else y + flow, w, h), words, size)
            flow += size[axis] if child.visible else 0
    else:
        for child in node.children:
            measure(child, node.box, words)


def walk(node: Node, z=0, seen=True):
    """Alles, was zu sehen ist: (Element, Schicht)."""
    if not seen or not node.visible:
        return
    z += node.get("layer", 0) or 0
    node.z = z
    yield node, z
    for child in node.children:
        yield from walk(child, z)


def everything(node: Node):
    yield from node.walk()


def items(node: Node, z=0, alpha=1.0, clip=None):
    """Was gemalt wird, in der Reihenfolge des Baums: (Schicht, Element, Deckkraft, Ausschnitt)."""
    if not node.visible:
        return
    z += node.get("layer", 0) or 0
    node.z = z
    own = node.now("alpha", 1.0)
    own = 1.0 if own is None else own
    if isinstance(own, str):
        own = node.bag.get(own, 1.0)
    x, y, w, h = node.box
    clip = clip or (-1e6, -1e6, 1e6, 1e6)
    node.shade = alpha * own
    yield z, node, alpha * own, clip
    if node.get("propagate_alpha", False):
        alpha *= own
    if node.get("clips_children", False):
        clip = (max(clip[0], x), max(clip[1], y), min(clip[2], x + w), min(clip[3], y + h))
    for child in node.children:
        yield from items(child, z, alpha, clip)


def overlaps(marks: list) -> list:
    """Was auf derselben Schicht übereinanderliegt: Dort entscheidet das Gerät, was oben ist. `marks`: (Schicht, Art, sichtbares Rechteck, Pfad, Maske). Bei zwei
    Bildern zählt nur, was in beiden deckt (ab einem Dutzend Punkten)."""
    from PIL import ImageChops
    out = []
    for i, (z, kind, a, one, solid) in enumerate(marks):
        for other, second, b, two, dense in marks[i + 1:]:
            both = (max(a[0], b[0]), max(a[1], b[1]), min(a[2], b[2]), min(a[3], b[3]))
            if z != other or kind == second or both[2] - both[0] < 1 or both[3] - both[1] < 1:
                continue
            if solid and dense and sum(ImageChops.darker(solid(both), dense(both)).histogram()[128:]) < 12:
                continue
            out.append(f"Schicht {z}: {one} und {two} liegen übereinander")
    return out


# ------------------------------------------------------------------------------------------------------------ Malen
COLORS = dict(zip("0123456789abcdefghijmnpqstuvw", ["000000", "0000aa", "00aa00", "00aaaa", "aa0000", "aa00aa", "ffaa00", "c6c6c6", "555555", "5555ff", "55ff55", "55ffff", "ff5555", "ff55ff", "ffff55", "ffffff",
                                                   "ddd605", "e3d4d1", "cecaca", "443a3b", "971607", "b4684d", "deb12d", "47a036", "2cbaa8", "21497b", "9a5cc6", "eb7114", "78a5ff"]))
FONT = "/usr/share/fonts/truetype/dejavu/DejaVuSansCondensed-Bold.ttf"
_letters: dict = {}


def _letter(c: str, across: int, high: int):
    """Ein Buchstabe, `across` Bildpunkte breit; `high`: so hoch ist ein Großbuchstabe. (Maske, Abstand nach oben). Die Form ist nicht die des Spiels, das Maß schon."""
    from PIL import Image, ImageDraw, ImageFont
    key = (c, across, high)
    if key not in _letters:
        font = ImageFont.truetype(FONT, max(6, round(high / 0.729)))
        left, top, right, low = font.getbbox(c, anchor="ls")
        mask = Image.new("L", (max(1, right - left), max(1, low - top)))
        ImageDraw.Draw(mask).text((-left, -top), c, 255, font, anchor="ls")
        _letters[key] = mask.resize((max(1, across), mask.height), Image.LANCZOS), top + high
    return _letters[key]


def write(image, text: str, x: float, y: float, w: float = 0, scale: float = 1, align: str = "left", rp=None, outline=False, zoom: float = 3, color=(255, 255, 255), shadow=True, room=None, padding: float = 0) -> None:
    """Schreibt wie das Spiel: Zeilen, Breiten, Farben, eigene Zeichen. x, y, w in Punkten; `zoom`: Bildpunkte je Punkt."""
    from PIL import Image, ImageChops
    if rp:
        load_signs(rp)
    u, ink = scale * zoom, tuple(color)
    for n, line in enumerate(wrap(text, scale, room)):
        measured = width(line, scale)
        px = math.floor((x + (0 if align == "left" else (w - measured) / (1 if align == "right" else 2))) * zoom + 1e-6) / zoom
        top = y + (n * (LINE * scale + padding)) + padding / 2
        for part in re.findall(r"§.|[^§]", line):
            if part.startswith("§"):
                ink = tuple(color) if part[1] == "r" else tuple(int(COLORS[part[1]][i:i + 2], 16) for i in (0, 2, 4)) if part[1] in COLORS else ink
                continue
            if part in signs:
                cell, first, _ = signs[part]
                side = max(1, round(cell.width * u))
                tinted = ImageChops.multiply(cell, Image.new("RGBA", cell.size, (*ink, 255))).resize((side, side), Image.NEAREST)
                image.paste(tinted, (round((px - first * scale) * zoom), round((top + (LINE - cell.height) / 2 * scale) * zoom)), tinted)
            elif part != " " and not OWN.match(part):
                mask, up = _letter(part, round((wide(part) - 1) * u), max(3, round(CAPS * u)))
                at = (round(px * zoom), round((top + TOP * scale) * zoom + up))
                dark = (0, 0, 0) if outline else tuple(c // 4 for c in ink)
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)) if outline else ((1, 1),) if shadow else ():
                    image.paste((*dark, 255), (round(at[0] + dx * u), round(at[1] + dy * u)), mask)
                image.paste((*ink, 255), at, mask)
            px += wide(part) * scale


class Painter:
    """Malt einen fertig gemessenen Baum. `problems` sammelt, was auf dem Gerät anders aussähe, als es gemeint ist."""

    def __init__(self, rp: Path, zoom: float = 2, folders=()):
        self.rp, self.zoom, self.folders, self.pictures, self.problems = Path(rp), zoom, [Path(rp), *map(Path, folders)], {}, set()
        load_signs(self.rp)

    def picture(self, path: str):
        """Das Bild zu einem Pfad – oder None."""
        if path not in self.pictures:
            from PIL import Image
            file = next((f for folder in self.folders for f in (folder / f"{path}.png", folder / f"{path}.tga") if f.is_file()), None)
            self.pictures[path] = Image.open(file).convert("RGBA") if file else None
        return self.pictures[path]

    def sliced(self, path: str, node: Node):
        """Neun Teile: feste Ecken. (links, oben, rechts, unten), base_size – aus der Eigenschaft oder der Datei neben dem Bild (NB-566)."""
        slices, base = node.get("nineslice_size"), None
        side = next((f for folder in self.folders if (f := folder / f"{path}.json").is_file()), None)
        if side:
            info = read(side)
            base, slices = info.get("base_size"), slices or info.get("nineslice_size")
        slices = [slices] * 4 if isinstance(slices, (int, float)) else slices
        return (slices, base) if slices and any(slices) else (None, None)

    def paint(self, image, root: Node) -> None:
        """Alles, nach Schichten."""
        found, marks = [], []
        for z, node, alpha, clip in items(root):
            kind = node.get("type")
            if kind == "image" and alpha > 0 and (one := self.image(node, alpha, clip)):
                found.append((z, len(found), one[0]))
                marks.append((z, one[1], one[2], node.path, one[3]))
            elif kind == "label" and alpha > 0 and plain(said(node)).strip():
                found.append((z, len(found), self.text(node, alpha, clip)))
                x, y, w, h = node.box
                marks.append((z, "text", (max(x, clip[0]), max(y, clip[1]), min(x + w, clip[2]), min(y + h, clip[3])), node.path, None))
        self.problems.update(overlaps(marks))
        for *_, draw in sorted(found, key=lambda f: f[:2]):
            draw(image)
        self.count = len(found)

    def one(self, image, node: Node, alpha: float = 1.0, clip=(-1e6, -1e6, 1e6, 1e6)) -> None:
        """Nur dieses Element, ohne seine Kinder."""
        if alpha > 0 and node.get("type") == "image" and (found := self.image(node, alpha, clip)):
            found[0](image)
        elif alpha > 0 and node.get("type") == "label" and plain(said(node)).strip():
            self.text(node, alpha, clip)(image)

    def cut(self, image, layered, clip) -> None:
        """Zuschneiden: linker Rand und Breite werden auf Bildpunkte abgerundet (LAY-73)."""
        s = self.zoom
        left, top = max(0, math.floor(clip[0] * s)), max(0, math.floor(clip[1] * s))
        right, low = min(image.width, math.floor(clip[0] * s) + math.floor((clip[2] - clip[0]) * s)), min(image.height, math.floor(clip[1] * s) + math.floor((clip[3] - clip[1]) * s))
        if right > left and low > top:
            image.alpha_composite(layered.crop((left, top, right, low)), (left, top))

    def text(self, node: Node, alpha: float, clip):
        from PIL import Image
        text, scale, (x, y, w, _) = said(node), node.get("font_scale_factor", 1) or 1, node.box
        if odd := foreign(text):
            self.problems.add(f"Ersatzschrift wegen „{odd}“: {plain(text)[:60]}")
        color = tuple(round(255 * c) for c in (node.get("color") or [1, 1, 1])[:3])

        def draw(image):
            layered = Image.new("RGBA", image.size)
            write(layered, text, x, y, w, scale, node.get("text_alignment", "left"), None, False, self.zoom, color, node.get("shadow", False) is True, w, node.get("line_padding", 0) or 0)
            if alpha < 1:
                layered.putalpha(layered.getchannel("A").point(lambda q: round(q * alpha)))
            self.cut(image, layered, clip)
        return draw

    def image(self, node: Node, alpha: float, clip):
        """(Malbefehl, Bildpfad, sichtbares Rechteck, Maske) – oder None, wenn nichts zu sehen ist."""
        from PIL import Image
        x, y, w, h = node.box
        path = node.get("texture", "")
        path = node.bag.get(path, "") if isinstance(path, str) and path.startswith("#") else node.bag.get("#texture", path)
        if w <= 0 or h <= 0 or path in ("", NULL):
            return None
        raw = self.picture(str(path))
        if raw is None:
            if not str(path).startswith(("textures/items/", "textures/ui/", "textures/blocks/", "textures/entity/")) or str(path).startswith("textures/kaw/"):
                self.problems.add(f"Bild {path} fehlt ({node.path})")
            return None
        uv, part = [0, 0], node.get("uv_size") or raw.size
        if "uv" in node.own or node.own.get("anims"):
            got = node.now("uv", [0, 0], sheet=raw.width)
            if isinstance(got, tuple):                                             # eine Bilderfolge bestimmt ihre Rahmenbreite selbst
                if abs(got[1] - part[0]) > 0.5 and "uv_size" in node.own:
                    self.problems.add(f"{node.path}: Rahmen {got[1]:g} breit statt {part[0]} – frame_count passt nicht zum Streifen")
                part, uv = (got[1], part[1]), (got[0], 0)
            elif got:
                uv = got
        if uv[0] + part[0] > raw.width + 0.01 or uv[1] + part[1] > raw.height + 0.01:
            self.problems.add(f"{node.path}: Ausschnitt {uv} {part} liegt nicht in {path} {raw.size}")
        slices, base = self.sliced(str(path), node)
        ratio, side = node.now("clip_ratio", 0) or 0, node.get("clip_direction")
        ratio = max(0.0, min(1.0, node.bag.get("#clip_ratio", ratio) if isinstance(node.bag.get("#clip_ratio", 0), (int, float)) else 0.0))
        if side and ratio >= 1:
            return None
        clipped, s = bool(side) and ratio > 0, self.zoom
        tiled = node.get("tiled", False)
        dx, dy, dw, dh, u, v, uw, vh = drawn(w, h, (*uv, *part), node.get("keep_ratio", True) is not False, node.get("fill", False) is True, bool(slices), clipped or bool(tiled))
        if clipped:
            keep = 1 - ratio
            if node.get("clip_pixelperfect", True) is not False:                   # rundet auf ganze Bildpunkte der Textur ab, was wegfällt
                full = uw if side in ("left", "right") else vh
                keep = 1 - math.floor(ratio * full) / full
            if side in ("left", "right"):
                dx, u, dw, uw = dx + (w * (1 - keep) if side == "right" else 0), u + (uw * (1 - keep) if side == "right" else 0), w * keep, uw * keep
            elif side in ("up", "down"):
                dy, v, dh, vh = dy + (h * (1 - keep) if side == "down" else 0), v + (vh * (1 - keep) if side == "down" else 0), h * keep, vh * keep
        elif not slices and not tiled and (abs(dw - w) > 0.5 or abs(dh - h) > 0.5):
            self.problems.add(f"{node.path}: {w:g} × {h:g} gewünscht, gemalt werden {dw:.3g} × {dh:.3g} (keep_ratio)")
        tint = node.now("color")
        tint = node.bag.get("#color") if tint in (None, "#color") else tint
        smooth = Image.BILINEAR if node.get("bilinear", False) is True else Image.NEAREST
        left, top, across, high = math.floor((x + dx) * s + 1e-6), math.floor((y + dy) * s + 1e-6), math.ceil(dw * s - 1e-6), math.ceil(dh * s - 1e-6)

        def piece():
            source = raw.crop((round(u), round(v), max(round(u) + 1, round(u + uw)), max(round(v) + 1, round(v + vh))))
            if tiled and not slices:
                cell = (part[0] * s if tiled in (True, "x", "xy") else across, part[1] * s if tiled in (True, "y", "xy") else high)
                cell = tuple(max(1, round(c)) for c in cell)
                one, out = source.resize(cell, Image.NEAREST), Image.new("RGBA", (across, high))
                for ty in range(0, high, cell[1]):
                    for tx in range(0, across, cell[0]):
                        out.paste(one, (tx, ty))
                return out
            if not slices:
                return source.resize((max(1, across), max(1, high)), smooth)
            out, (l, t, r, b) = Image.new("RGBA", (max(1, across), max(1, high))), slices
            fx, fy = (part[0] / base[0], part[1] / base[1]) if base and all(base) else (1, 1)
            xs, ys = (0, round(l * s), across - round(r * s), across), (0, round(t * s), high - round(b * s), high)
            us, vs = (0, l * fx, source.width - r * fx, source.width), (0, t * fy, source.height - b * fy, source.height)
            for i in range(3):
                for j in range(3):
                    if xs[i + 1] > xs[i] and ys[j + 1] > ys[j]:
                        out.paste(source.crop((round(us[i]), round(vs[j]), max(round(us[i]) + 1, round(us[i + 1])), max(round(vs[j]) + 1, round(vs[j + 1])))).resize((xs[i + 1] - xs[i], ys[j + 1] - ys[j]), Image.NEAREST), (xs[i], ys[j]))
            return out

        def draw(image):
            if across <= 0 or high <= 0:
                return
            shown = piece()
            if tint and isinstance(tint, (list, tuple)):
                shown = Image.merge("RGBA", [c.point(lambda q, f=f: round(q * f)) for c, f in zip(shown.split(), (*tint[:3], 1))])
            if node.get("grayscale", False) is True:                               # das Gerät tönt erst und macht dann grau
                gray = shown.convert("RGB").convert("L")
                shown = Image.merge("RGBA", (gray, gray, gray, shown.getchannel("A")))
            if alpha < 1:
                shown.putalpha(shown.getchannel("A").point(lambda q: round(q * max(0.0, alpha))))
            layered = Image.new("RGBA", image.size)
            layered.paste(shown, (left, top))
            self.cut(image, layered, clip)

        ink = raw.crop((round(u), round(v), max(round(u) + 1, round(u + uw)), max(round(v) + 1, round(v + vh)))).getbbox() if uw > 0 and vh > 0 else None
        if not ink:
            return None
        seen = (x + dx, y + dy, x + dx + dw, y + dy + dh) if slices or tiled else (x + dx + ink[0] * dw / max(1, uw), y + dy + ink[1] * dh / max(1, vh), x + dx + ink[2] * dw / max(1, uw), y + dy + ink[3] * dh / max(1, vh))
        seen = (max(clip[0], seen[0]), max(clip[1], seen[1]), min(clip[2], seen[2]), min(clip[3], seen[3]))

        def solid(part):
            """Wie deckend es in diesem Rechteck ist, ein Bildpunkt je Punkt."""
            mask = raw.getchannel("A").crop((round(u), round(v), max(round(u) + 1, round(u + uw)), max(round(v) + 1, round(v + vh)))).resize((max(1, round(dw)), max(1, round(dh))), Image.NEAREST)
            ox, oy = round(part[0] - x - dx), round(part[1] - y - dy)
            return mask.point(lambda q: round(q * alpha)).crop((ox, oy, ox + round(part[2] - part[0]), oy + round(part[3] - part[1])))
        return (draw, str(path), seen, None if slices or tiled else solid) if seen[2] > seen[0] and seen[3] > seen[1] else None


# ------------------------------------------------------------------------------------------------------------ Prüfen
#: Was unsere Fenster von Mojang erben (nur Art und Zustände; für Rechner, auf denen Mojangs Dateien fehlen)
STUBS = {"common": {"button": ({"type": "button", "default_control": "default", "hover_control": "hover", "pressed_control": "pressed"}, ""),
                    "close_button": ({"type": "button", "size": [21, 21], "anchor_from": "top_right", "anchor_to": "top_right", "offset": "$close_button_offset"}, "")}}
#: Unsichtbare Zeichen am Anfang des Titels: Damit weicht das gewöhnliche Fenster dem gezeichneten
VEIL = "§b§a§u"
#: Die Wurzel aller gezeichneten Fenster (tools/kaw/window_ui.py), und so viele Bausteine darf sie an ein fremdes Formular hängen
ROOT, LIGHT = "kaw_fenster.fenster", 4
#: So groß darf ein Fenster höchstens sein: Auf einem Fernseher hat die Oberfläche 960 x 540 Punkte, ringsum bleiben 16 frei. Die kleinste Fassung (400 x 246) passt
#: auf jeden Bildschirm
MOST = (928, 508)


def lint(screens: Screens, names) -> list[str]:
    """Eigenschaften, Bindungen und Ausdrücke, die Mojang selbst so nicht benutzt oder die das Formular nicht liefert."""
    out = []

    def look(one, path):
        if "anim_type" in one:
            return
        for k in one:
            if not k.startswith("$") and k not in KEYS:
                out.append(f"{path}: Eigenschaft {k} benutzt Mojang so nicht")
        for b in one.get("bindings") or []:
            kind = b.get("binding_type", "global")
            if kind == "view":
                if b["source_property_name"][:1] == "(":
                    try:
                        evaluate(b["source_property_name"], lambda n: "x")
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
    """Prüft ein aufgebautes Fenster: Art, Bilder samt Ausschnitt, feste Texte, Anker, Variablen."""
    from PIL import Image
    out, sizes = [], {}

    def go(node):
        before = len(trouble)
        try:
            kind = node.get("type")
            if kind not in KINDS and node.space.startswith("kaw_"):
                out.append(f"{node.path}: Art {kind}")
            for key in KEYS & node.own.keys():
                if key not in ("controls", "bindings", "button_mappings"):
                    node.get(key)
            for key in ("anchor_from", "anchor_to"):
                if node.get(key, "center") not in ANCHORS:
                    out.append(f"{node.path}: Anker {node.get(key)}")
            picture = str(node.get("texture", "") or "") if kind == "image" else ""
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
            text = str(node.get("text", "") or "") if kind == "label" else ""
            if re.fullmatch(r"[a-z_]+(\.[\w-]+)+", text) and text not in texts:
                out.append(f"{node.path}: Text {text} fehlt")
            if text.startswith("#") and not text.startswith("##") and text not in (node.own.get("property_bag") or {}) and not any(
                    text in (b.get("target_property_name"), b.get("binding_name_override") or b.get("binding_name")) for b in node.get("bindings", []) or []):
                out.append(f"{node.path}: Ohne Bindung an {text} bleibt das Schriftfeld leer")
        except (KeyError, ValueError, TypeError) as error:
            out.append(f"{node.path}: {error}")
        out.extend(f"{node.path}: {line}" for line in sorted(set(trouble[before:])))
        for child in node.children:
            go(child)

    go(root)
    return out


def check(rp: Path, vanilla=None, pictures=frozenset()) -> list[str]:
    """Alles, was sich an unseren gezeichneten Fenstern ohne Gerät prüfen lässt. Ein Fehler hier hieße beim Spieler: ein leeres Fenster."""
    names = sorted(json.loads(f.read_text(encoding="utf-8"))["namespace"] for f in (rp / "ui").glob("kaw_*.json") if '"form_buttons"' in f.read_text(encoding="utf-8"))
    wrong = {}
    for file in sorted((rp / "ui").glob("*.json")):
        for path, text in expressions(read(file)):
            if why := misread(text):
                wrong.setdefault((file.name, text), (path, why))
    screens = Screens(*[f for f in (vanilla, rp / "ui") if f])
    for space, own in STUBS.items():
        for name, stub in own.items():
            screens.spaces.setdefault(space, {}).setdefault(name, stub)
    texts = {line.split("=", 1)[0] for file in (rp / "texts/en_US.lang", vanilla and vanilla.parent / "texts/en_US.lang") if file and file.exists()
             for line in file.read_text(encoding="utf-8-sig").splitlines() if "=" in line}
    pictures = pictures and pictures | {"textures/ui/icon_steve", "textures/ui/armor_full"}      # (liegen in Mojangs Paket, auch wenn keines seiner Fenster sie nennt)
    out = screens.problems + lint(screens, names) + [f"{name}{path}: {why}: {text}" for (name, text), (path, why) in wrong.items()]
    try:
        root = grow(screens, f"fenster@{ROOT}", {}, {}, ROOT.split(".")[0])
        form, _ = screens.find("server_form.long_form", "server_form")
    except (KeyError, ValueError) as error:
        return [*out, f"{ROOT} lässt sich nicht aufbauen: {error}"]
    # An gewöhnlichen Formularen hängt fast nichts; zu jedem Kennzeichen entsteht genau eine Seite, sie passt in ihr Fenster, und Mojangs Formular weicht ihr
    book = next((node.own["property_bag"] for node in root.walk() if "property_bag" in node.own and "factory" in node.own), {})
    marks = {key[1:]: roles for key, roles in book.items()}
    words = lambda text, wide, factor: (0, 0)   # noqa: E731
    kinds = ["button"] * 100 + ["header", "divider", "label"]
    for title in ["Hauptmenü", "12 Münzen", "", *marks]:
        bind(root, {"#title_text": f"{title}§rTitel" if title in marks else title, "#form_text": "§rText",
                    "buttons": [{"text": "§a§0§rx", "icon": "textures/kaw/gui/baum/an/rund_v", "kind": kind} for kind in kinds]})
        pages = [node for node in root.walk() if node.fresh and node.parent.own.get("property_bag") == book]
        plain = evaluate(form["bindings"][1]["source_property_name"], lambda n, t=title: f"{t}§rTitel" if t in marks else t)
        if len(pages) != (title in marks) or plain != (title not in marks):
            out.append(f"Kennzeichen {title}: zeigt {[node.name for node in pages]}, gewöhnliches Formular {plain}")
        if title not in marks:
            if (count := sum(1 for _ in root.walk())) > LIGHT:
                out.append(f"An jedem gewöhnlichen Formular hängen {count} Bausteine, höchstens {LIGHT} sind erlaubt")
            continue
        out += inspect(root, rp, texts, pictures)
        measure(root, (0, 0, 960, 540), words)
        for page in pages:
            x0, y0, wide, high = page.box
            if wide > MOST[0] or high > MOST[1]:
                out.append(f"{page.path}: {wide:.0f} x {high:.0f} passt auf keinen Fernseher")
            for node, _ in walk(page):
                x, y, w, h = node.box
                inside = any(up.get("type") in ("scroll_view", "scroll_track") or up.name.startswith(("rahmen_", "name_")) for up in lineage(node))
                veil = x <= x0 and y <= y0 and x + w >= x0 + wide and y + h >= y0 + high                # ein Schleier über dem ganzen Bildschirm (Zauberkreis) ist nichts Verrutschtes
                glow = node.name == "hell"                                                               # der goldene Schein um eine Karte darf hinausreichen (boards_start.py)
                if node.get("type") in ("button", "image") and w and not inside and not veil and not glow and (x < x0 - .01 or y < y0 - .01 or x + w > x0 + wide + .01 or y + h > y0 + high + .01):
                    out.append(f"{node.path}: ragt aus dem Fenster ({x - x0:.0f}, {y - y0:.0f}, {w:.0f} x {h:.0f})")
    return sorted(set(out))


def sleepers(rp: Path) -> list[str]:
    """Was am Gerät zu spät oder gar nicht erscheint: eine Fabrik, bei der nicht dasteht, wann ihre Länge gilt („always“: ein Zustand, der auch gilt, wenn sie erst später
    zu sehen ist; „none“: ein Ereignis, das nur zählt, wer es sieht), und Bindungen ohne „always“ in dem, was eine Fabrik erzeugt."""
    screens, out = Screens(rp / "ui"), []

    def look(own, path, space):
        if isinstance(own, list):
            for i, one in enumerate(own):
                look(one, path, space)
            return
        if not isinstance(own, dict):
            return
        for b in own.get("bindings") or []:
            if isinstance(b, dict) and "#collection_length" in (b.get("target_property_name"), b.get("binding_name_override")) and "binding_condition" not in b:
                out.append(f"{path}: Bei der Länge steht nicht, wann sie gilt (always oder none)")
        factory = own.get("factory")
        if isinstance(factory, dict):
            made = [factory.get("control_name"), *(factory.get("control_ids") or {}).values()] if isinstance(factory.get("control_ids") or {}, dict) else [factory.get("control_name")]
            for ref in {one.split("@")[-1] for one in made if isinstance(one, str) and not one.startswith("$")}:
                try:
                    root = grow(screens, f"{ref.split('.')[-1]}@{ref}", {}, {}, space)
                except KeyError:
                    continue
                for node in root.walk() if root else ():
                    late = [b for b in node.own.get("bindings") or [] if isinstance(b, dict) and value(b.get("binding_condition", "none"), node.env) != "always"
                            and "#collection_length" not in (b.get("target_property_name"), b.get("binding_name_override"))]
                    if late:
                        out.append(f"{path} erzeugt {node.path}: {len(late)} Bindungen ohne „always“, zum Beispiel {late[0].get('target_property_name') or late[0].get('binding_name_override') or late[0].get('binding_name')}")
        for key, one in own.items():
            if key not in ("bindings", "factory", "property_bag"):
                look(one, f"{path}/{key.partition('@')[0]}" if isinstance(one, dict) else path, space)

    for file in sorted((rp / "ui").glob("kaw_*.json")):
        content = read(file)
        for key, own in content.items():
            look(own, f"{file.name}: {key.partition('@')[0]}", content.get("namespace", file.stem))
    trouble.clear()
    return sorted(set(out))


def regions(rp: Path) -> list[str]:
    """Liegt jeder Ausschnitt in seinem Bild – auch unterwegs? Wo eine Bewegung ihn hinausschiebt, malt das Gerät nichts: So lief bis zum 26.12.2026 jede volle Bossleiste
    scheinbar leer, und gesehen hat es keiner, weil am Anfang alles stimmte. Geprüft werden alle unsere Dateien, von jeder Bewegung Anfang, Mitte und Ende jedes
    Abschnitts. Steht der Name des Bilds erst im Spiel fest, muss der Ausschnitt in wenigstens eines passen, dessen Pfad so anfängt wie einer in der Datei."""
    from PIL import Image
    screens, sizes, out = Screens(rp / "ui"), {}, []

    def size(file: Path):
        if file not in sizes:
            sizes[file] = Image.open(file).size
        return sizes[file]

    def spots(ref, space, given, met=()) -> list:
        """Alle Stellen, an denen ein Ausschnitt im Lauf steht: [x, y] – oder ("rahmen", Anzahl) bei einer Bilderfolge."""
        if isinstance(ref, list):
            return [ref] if len(ref) == 2 and all(isinstance(n, (int, float)) for n in ref) else []
        if isinstance(ref, str) and ref.startswith("$") and ref not in met:
            return [spot for own in given.get(ref, []) for spot in spots(own, space, given, (*met, ref))]
        found = []
        while isinstance(ref, str) and ref.startswith("@") and ref not in met:
            met = (*met, ref)
            try:
                move, space = screens.find(ref[1:], space)
            except KeyError:
                break
            if move.get("anim_type") == "flip_book" and isinstance(move.get("frame_count"), (int, float)):
                found.append(("rahmen", move["frame_count"]))
            elif move.get("anim_type") == "uv":
                for a in spots(move.get("from"), space, given):
                    for b in spots(move.get("to"), space, given):
                        found += [a, [(p + q) / 2 for p, q in zip(a, b)], b]
            ref = move.get("next")
        return found

    def fits(spot, part, whole) -> bool:
        if spot[0] == "rahmen":                                                    # (wie breit ein Rahmen ist, sagt das Bild: seine Breite durch ihre Zahl)
            return part is None or abs(whole[0] / spot[1] - part[0]) < 0.51 and part[1] <= whole[1]
        wide, high = part or (0, 0)
        return -0.01 <= spot[0] <= whole[0] - wide + 0.01 and -0.01 <= spot[1] <= whole[1] - high + 0.01

    for file in sorted((rp / "ui").glob("*.json")):
        content = read(file)
        space, text = content.get("namespace", file.stem), file.read_text(encoding="utf-8")
        # Bilder, deren Name erst im Spiel entsteht: alles, was in der Datei nur angefangen dasteht („textures/kaw/gui/boss/“) – ohne die, die sie sonst ganz nennt
        given, named = {}, {hit for hit in re.findall(r"textures/kaw/[\w/.-]*", text)}
        whole = {rp / f"{hit}.png" for hit in named if (rp / f"{hit}.png").is_file()}
        begun = {found for hit in named if rp / f"{hit}.png" not in whole and (rp / hit).parent.is_dir() for found in
                 ((rp / hit).glob("*.png") if hit.endswith("/") else (rp / hit).parent.glob(f"{Path(hit).name}*.png"))}
        maybe = begun - whole or begun

        def collect(one):
            for key, own in one.items() if isinstance(one, dict) else enumerate(one):
                if isinstance(key, str) and key.startswith("$") and isinstance(own, (list, str)):
                    given.setdefault(key.split("|")[0], []).append(own)
                if isinstance(own, (dict, list)):
                    collect(own)

        collect(content)

        def look(own, path, name):
            if name:
                try:
                    base, _ = screens.find(name, space)
                    own = {**base, **own}
                except KeyError:
                    pass
            refs = [own[key] for key in ("uv",) if key in own] + [ref for ref in own.get("anims") or [] if isinstance(ref, str)]
            part = own.get("uv_size")
            for hit in [part] if isinstance(part, list) else given.get(part, []) if isinstance(part, str) else [None]:
                hit = hit if isinstance(hit, list) and len(hit) == 2 and all(isinstance(n, (int, float)) for n in hit) else None
                places = [spot for ref in refs for spot in spots(ref, space, given)] or ([[0, 0]] if hit else [])
                picture = own.get("texture")
                if not places or (hit is None and all(spot == [0, 0] for spot in places)):
                    continue
                if isinstance(picture, str) and picture.startswith("textures/"):
                    sheets = [rp / f"{picture}.png"] if (rp / f"{picture}.png").is_file() else []
                else:
                    sheets = sorted(maybe)
                bad = [spot for spot in places if sheets and not any(fits(spot, hit, size(sheet)) for sheet in sheets)]
                if bad:
                    where = f"nicht in {picture} {size(sheets[0])}" if len(sheets) == 1 else f"in keinem der {len(sheets)} Bilder, die „{picture}“ sein kann"
                    out.append(f"{path}: Ausschnitt {bad[0]} {hit} liegt {where}")
            for entry in own.get("controls") or []:
                for key, child in entry.items():
                    label, _, base = key.partition("@")
                    if isinstance(child, dict):
                        look(child, f"{path}/{label}", base)

        for key, own in content.items():
            if isinstance(own, dict) and "anim_type" not in own:
                label, _, base = key.partition("@")
                look(own, f"{file.name}: {label}", base)
    return sorted(set(out))


def lineage(node: Node):
    """Ein Element und alles, worin es steckt."""
    while node:
        yield node
        node = node.parent


# ------------------------------------------------------------------------------------------------------------ Selbstprüfung
def proof() -> int:
    """Gemessene Fälle aus der Dokumentation (NB-722, NB-729 bis NB-738, NB-568, TXT-26, TXT-32) und vom Foto."""
    six = {"#a": 1, "#b": 2, "#c": 3, "#v": "a", "#t": "abcdefz", "#s": "xaxbx", "#kept": "kaw:hudH047"}.get
    cases = [("('x' + (('a' + ('b')) + 'c'))", "abc"), ("('x' + ('a' + ('b') + 'c'))", "xabc"), ("('x' + (('a' + ('b'))) + 'c')", "xabc"),
             ("('R' + (((6 - 0) > 5) and ((6 - 0) < 17)))", "Rtrue"), ("('R' + ((5 < (6 - 0)) and ((6 - 0) < 7)))", True), ("('n' + ('' + ((-1 + ((1 > 0) * 2)) * 5)))", 9),
             ("('%.3s' * 'abcdef')", "abc"), ("((#a + (#b * #c)) * 10)", 61), ("(10 * (#a + (#b * #c)))", 70), ("(#a + (#b * #c))", 7), ("('E11=' + (1 AND 1) + 0)", "E11=0"),
             ("('4' * 1)", ""), ("('4' - 0)", 4), ("(0 + '4')", 4), ("('' = 0)", True), ("('2' = 2)", False), ("(true = 'true')", False), ("('a-b-a' / 'a')", 2),
             ("(#s - 'x')", "ab"), ("('Info: ' + 'a')", math.inf), ("('§rInfo: ' + 'a')", "§rInfo: a"), ("(not ((#t - 'z') = #t))", True), ("(not ((#t - 'y') = #t))", False),
             ("('n' + '' - 0)", "n"), ("(('%.3s' * '042abc') + 1)", 43), ("(1 + 2)", 3), ("(#kept - 'kaw:hudH')", 47), ("('textures/leben_' + (#kept - 'kaw:hudH'))", "textures/leben_47"),
             ("('#' + 'b')", 2), ("(('#' + 'b') = 2)", True), ("('#' + ('%.1s' * 'cd'))", 3)]
    bad = 0
    for text, want in cases:
        got = calc(text, bound=six)
        if type(got) is not type(want) or got != want:
            bad += 1
            print(f"!! {text}: {got!r} statt {want!r}")
    trouble.clear()
    texts = [("Rückruck! Die Welt hat dich zurückgerissen.", 1, 218), ("Anni der Troll nimmt dich ins Visier — lande!", 1, 218), ("AAAA", 1, 24), ("iiii", 1, 8), ("WWWW", 1, 24), ("Hello", 1, 24), ("AAAA", 1.5, 36), ("§lAAAA", 1, 28), ("70", 0.6, 8)]
    bad += sum(width(t, s) != w for t, s, w in texts)
    bad += wrap("AAAA AAAA", 1, 30) != ["AAAA", "AAAA"] or drawn(80, 5, (0, 0, 16, 16))[2:4] != (5, 5) or calc("($x = 'xyz')", lambda _: Engine("xyz")) is not False
    bad += [bool(misread(t)) for t in ("(not (($t - 'a') = $t))", "((#a + (#b * #c)) * 10)", "((not (#v = 'a')) or (#v = 'b'))", "(($t - 'a' - 'b') = $t)", "(('%.9s' * $t) = 'x')", "(#p > 0.7)",
                                       "(#p > .7)", "((#a = 1) and (#b < 2))")] != [False, True, True, False, False, True, False, False]
    outer = Scope({"$x": 1}, None)
    bad += Scope({"$x|default": 2}, outer)["$x"] != 1 or Scope({"$y|default": 2}, outer)["$y"] != 2
    own = Screens()
    own.add("x", "eltern", {"controls": [{"kind@y.z": {"size": [1, 1], "layer": 3}}]})
    own.add("x", "eltern/kind", {"size": [2, 2]})
    bad += own.spaces["x"]["eltern"][0]["controls"][0]["kind@y.z"] != {"size": [2, 2], "layer": 3}
    # das Foto: Aus den Stücken 16, 8, 2, 1 einer Leiste wurden vier Striche in ihrer Mitte
    at, seen = 0, []
    for w in (16, 8, 2, 1):
        x, _, thin, *_ = drawn(w, 4, (0, 0, 1, 4))
        seen.append(round(at + x + thin / 2, 1))
        at += w
    bad += seen != [8, 20, 25, 26.5]
    # Fabriken unter etwas, das erst mit der Nachricht erscheint, und in dem, was eine Fabrik erzeugt hat (COL-27, COL-47, COL-48; der Film des Nutzers vom 26.12.2026)
    flag = lambda target, when, source="post": {"binding_type": "view", "source_control_name": source, "source_property_name": "(#w * 1)" if target == "#collection_length" else "#w",  # noqa: E731
                                                "target_property_name": target, **({"binding_condition": when} if when else {})}
    maker = lambda what, when: {"type": "stack_panel", "factory": {"name": "f", "control_name": f"x.{what}"}, "bindings": [flag("#collection_length", when)]}  # noqa: E731
    for open_, outer_when, inner_when, want in ((True, None, None, (1, 0, False)), (False, None, "always", (0, 0, False)), (False, "always", None, (1, 0, False)), (False, "always", "always", (1, 1, True))):
        test = Screens()
        test.add("x", "innen", {"type": "panel", "size": [1, 1]})
        test.add("x", "zelle", {"type": "panel", "property_bag": {"#visible": False}, "bindings": [flag("#wert", inner_when)], "controls": [{"zweite": maker("innen", inner_when)}]})
        test.add("x", "schau", {"type": "panel", "controls": [
            {"post": {"type": "panel", "size": [1, 1], "bindings": [{"binding_name": "#w", "binding_type": "global"}]}},
            {"feld": {"type": "panel", "visible": open_, "bindings": [flag("#visible", None)] if not open_ else [], "controls": [{"erste": maker("zelle", outer_when)}]}}]})
        root = grow(test, "schau@x.schau", {}, {}, "x")
        settle(root, {"#w": False}, frames=2)
        settle(root, {"#w": True}, frames=6)
        cells = [node for node in root.walk() if node.name == "zelle"]
        got = len(cells), sum(node.name == "innen" for node in root.walk()), any(node.bag.get("#wert") is True for node in cells)
        if got != want:
            bad += 1
            print(f"!! Fabrik, sichtbar={open_}, {outer_when}/{inner_when}: {got} statt {want}")
    trouble.clear()
    print(f"{len(cases) + len(texts) + 12} gemessene Fälle, {bad} Fehler")
    return bad


if __name__ == "__main__":
    sys.exit(proof())
