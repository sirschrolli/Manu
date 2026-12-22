"""Liest einzelne Angaben aus dem Quelltext der Java-Mod – Rückgabewerte, Zahlen, benutzte Klänge –, wo der Export nichts dazu sagt.

    java = JavaCode(ROOT)
    java.method(["kaw.entity.creature.CaveTrollEntity", …], "getSoundVolume")   -> "return 1.6f;"   (die erste Klasse der Kette, die sie hat)
    span("0.9f + this.random.nextFloat() * 0.2f")                               -> (0.9, 1.1)
    java.sound("ModSounds.CAVE_TROLL.step().get()")                             -> "kingdomsatwar:entity.cave_troll.step"
"""
import re
from functools import cached_property, lru_cache
from pathlib import Path

PACKAGE = "io/github/sirschrolli/kingdomsatwar"
#: Eine Zufallszahl von 0 bis 1 im Quelltext
CHANCE = re.compile(r"(?:this\.|level\.|server\.)*(?:random|getRandom\(\))\.nextFloat\(\)|\(\(this\.getUUID\(\)\.hashCode\(\) & 0xff\) / 255\.0[fF]?\)")


def block(text: str, start: int) -> str:
    """Der Inhalt der geschweiften Klammer, die bei `start` aufgeht."""
    depth = 0
    for i in range(start, len(text)):
        if text[i] == "{":
            depth += 1
        elif text[i] == "}":
            depth -= 1
            if not depth:
                return text[start + 1:i]
    return text[start + 1:]


def arguments(text: str, start: int) -> list[str]:
    """Die Angaben eines Aufrufs; `start` ist seine öffnende Klammer."""
    depth, parts, begin = 0, [], start + 1
    i = start
    while i < len(text):
        c = text[i]
        if c == '"':
            i = text.index('"', i + 1)
            while text[i - 1] == "\\":
                i = text.index('"', i + 1)
        elif c in "([{":
            depth += 1
        elif c in ")]}":
            depth -= 1
            if not depth:
                parts.append(text[begin:i].strip())
                return [p for p in parts if p]
        elif c == "," and depth == 1:
            parts.append(text[begin:i].strip())
            begin = i + 1
        i += 1
    return parts


def split_choice(text: str):
    """„a ? b : c“ -> (a, b, c); None, wenn der Ausdruck keine Wahl ist."""
    depth = 0
    for i, c in enumerate(text):
        if c in "([{":
            depth += 1
        elif c in ")]}":
            depth -= 1
        elif c == "?" and depth == 0:
            level = 0
            for j in range(i + 1, len(text)):
                d = text[j]
                if d in "([{":
                    level += 1
                elif d in ")]}":
                    level -= 1
                elif d == ":" and level == 0:
                    return text[:i].strip(), text[i + 1:j].strip(), text[j + 1:].strip()
    return None


@lru_cache(maxsize=None)
def span(text: str):
    """Kleinster und größter Wert eines Zahlenausdrucks, None, wenn er von mehr abhängt als vom Zufall. Bei einer Wahl gilt der zweite Zweig
    (im Quelltext heißt es fast immer „ist es ein Junges ? … : …“)."""
    text = re.sub(r"\s+", " ", text).strip()
    while text.startswith("(") and text.endswith(")") and len(arguments("f" + text, 1)) == 1 and arguments("f" + text, 1)[0] == text[1:-1].strip():
        text = text[1:-1].strip()
    choice = split_choice(text)
    if choice:
        return span(choice[2])

    def inner(match):                                   # eine Wahl in Klammern mitten im Ausdruck
        found = split_choice(match.group(1))
        return "(" + found[2] + ")" if found else match.group(0)
    text = re.sub(r"\(([^()]*(?:\([^()]*\)[^()]*)*\?[^()]*:[^()]*)\)", inner, text)
    values = []
    for r in ("0", "1"):
        plain = re.sub(r"(?<=[\d.])[fFdD]\b", "", CHANCE.sub(r, text))
        if not re.fullmatch(r"[\d.+\-*/() ]+", plain):
            return None
        try:
            values.append(float(eval(plain, {"__builtins__": {}})))   # nur Ziffern und Rechenzeichen, siehe oben
        except (SyntaxError, ZeroDivisionError):
            return None
    return min(values), max(values)


class JavaCode:
    def __init__(self, root: Path):
        self.base = root / "src/main/java" / PACKAGE

    @lru_cache(maxsize=None)
    def text(self, cls: str) -> str:
        """Quelltext einer Klasse („kaw.entity.creature.CaveTrollEntity“, innere mit $), ohne Kommentare; leer, wenn sie nicht zur Mod gehört."""
        if not cls.startswith("kaw."):
            return ""
        outer, _, inner = cls[4:].partition("$")
        file = self.base / (outer.replace(".", "/") + ".java")
        if not file.is_file():
            return ""
        text = strip_comments(file.read_text(encoding="utf-8"))
        for name in inner.split("$") if inner else ():
            found = re.search(r"\b(?:class|record|enum|interface)\s+" + name + r"\b[^{]*\{", text)
            if not found:
                return ""
            text = block(text, found.end() - 1)
        return text

    def method(self, chain, name: str) -> str | None:
        """Der Rumpf einer Methode aus der ersten Klasse der Kette, die sie selbst schreibt."""
        for cls in chain:
            found = re.search(r"(?:public|protected|private)\s[^;{}()=]*\b" + name + r"\s*\([^)]*\)\s*(?:throws [\w, .]+)?\{", self.text(cls))
            if found:
                return block(self.text(cls), found.end() - 1)
        return None

    def returned(self, chain, name: str) -> str | None:
        """Was eine Methode zurückgibt, wenn sie nur aus einem `return` besteht (oder das letzte)."""
        body = self.method(chain, name)
        found = re.findall(r"return\s+(.*?);", body, re.S) if body else []
        return found[-1] if found else None

    # ------------------------------------------------------------------------------------------ Klänge
    @cached_property
    def sound_fields(self) -> dict:
        """Name in ModSounds -> Klang („TROLL_STEP“ -> „entity.cave_troll.step“) oder Stimme („MINOTAUR“ -> „@minotaur“)."""
        text = strip_comments((self.base / "registry/ModSounds.java").read_text(encoding="utf-8"))
        found = dict(re.findall(r"SoundEvent>\s+(\w+)\s*=\s*register\(\s*\"([a-z0-9_.]+)\"\s*\)", text))
        found.update((n, "@" + v) for n, v in re.findall(r"\bVoice\s+(\w+)\s*=\s*(?:voice\(|new Voice\()\s*\"(\w+)\"", text))
        return found

    def sound(self, text: str) -> str | None:
        """Der Klang, den ein Ausdruck meint, mit Namensraum; None, wenn er sich nicht ablesen lässt."""
        found = re.search(r"\bModSounds\.(\w+)((?:\.\w+\(\))*)", text)
        if found:
            name = self.sound_fields.get(found.group(1))
            if name and name.startswith("@"):
                word = next((w for w in re.findall(r"\.(\w+)\(\)", found.group(2)) if w in ("ambient", "hurt", "death", "step")), None)
                if name == "@star_spiderling" and word == "ambient":
                    return "kingdomsatwar:entity.star_weaver.spiderling"
                return f"kingdomsatwar:entity.{name[1:]}.{word}" if word else None
            return f"kingdomsatwar:{name}" if name else None
        found = re.search(r"\bSoundEvents\.([A-Z][A-Z0-9_]+)", text)
        return "minecraft:" + self.vanilla_name(found.group(1)) if found else None

    @staticmethod
    def vanilla_name(constant: str) -> str:
        """„HORSE_STEP“ -> „entity.horse.step“ (geraten nach den Kennungen, die es in vanillasounds gibt)."""
        from . import vanillasounds
        plain = constant.lower()
        if plain in vanillasounds.CONSTANTS:
            return vanillasounds.CONSTANTS[plain]
        words = plain.split("_")
        for kind in ("entity", "block", "item", "ui", "ambient", "music", "event"):
            for i in range(1, len(words)):
                for j in range(i + 1, len(words) + 1):
                    name = ".".join(filter(None, (kind, "_".join(words[:i]), "_".join(words[i:j]), "_".join(words[j:]))))
                    if name in vanillasounds.EXACT or vanillasounds.names() and vanillasounds.bedrock(name) in vanillasounds.names():
                        return name
        return plain

    def played(self, body: str, names=("playSound", "sound")) -> list:
        """Alle Klänge, die ein Stück Quelltext abspielt: (Klang, Lautstärke, Tonhöhe) – Zahlen als (kleinster, größter) oder None."""
        out = []
        for m in re.finditer(r"\b(?:" + "|".join(names) + r")\s*\(", body):
            args = arguments(body, m.end() - 1)
            at = next((i for i, a in enumerate(args) if "ModSounds." in a or "SoundEvents." in a), None)
            if at is None:
                continue
            pieces = [args[at]]
            choice = split_choice(args[at])
            if choice:
                pieces = [choice[2], choice[1]]
            rest = [a for a in args[at + 1:] if "SoundSource" not in a and "getSoundSource" not in a]
            numbers = [span(a) for a in rest[:2]] + [None, None]
            for p in pieces:
                name = self.sound(p)
                if name:
                    out.append((name, numbers[0], numbers[1]))
        return out

    @cached_property
    def loudness(self) -> dict:
        """Klang der Mod -> größte Lautstärke, mit der ihn der Quelltext irgendwo abspielt (in Java zugleich seine Reichweite: 16 Blöcke je 1.0)."""
        found = {}
        for file in self.base.rglob("*.java"):
            if "gametest" in file.parts or file.name == "ModSounds.java":
                continue
            text = file.read_text(encoding="utf-8")
            if "ModSounds." not in text:
                continue
            for m in re.finditer(r"\bModSounds\.\w+(?:\.\w+\(\))*", text):
                name = self.sound(m.group(0))
                if not name:
                    continue
                rest = arguments("(" + text[m.end():m.end() + 300].split(";", 1)[0] + ")", 0)
                numbers = [v for v in (span(a) for a in rest if a and "SoundSource" not in a) if v]
                if numbers and numbers[0][1] <= 12:
                    found[name] = max(found.get(name, 0), numbers[0][1])
        return found


@lru_cache(maxsize=None)
def strip_comments(text: str) -> str:
    def keep(match):
        return match.group(0) if match.group(0).startswith('"') else " "
    return re.sub(r'"(?:\\.|[^"\\\n])*"|//[^\n]*|/\*.*?\*/', keep, text, flags=re.S)
