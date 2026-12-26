"""Liest Formeln (Molang), ohne sie auszurechnen: Was wird gelesen, was gesetzt, was aufgerufen – in der Reihenfolge, in der das Spiel es täte.

`trace(text)` gibt eine Liste von `Step` zurück; Fehler im Aufbau werfen `Broken`. Für das Ausrechnen selbst: `haltung.molang`."""
import re
from functools import lru_cache
from typing import NamedTuple

TOKEN = re.compile(r"\s*(?:(\d+\.?\d*(?:e[-+]?\d+)?f?|\.\d+f?)|('[^']*')|([A-Za-z_]\w*(?:\.\w+)*)|(->|\?\?|&&|\|\||[<>=!]=|[-+*/<>!?:;,=(){}\[\]]))", re.I)
SHORT = {"v": "variable", "q": "query", "c": "context", "t": "temp"}
SPACES = {"variable", "query", "context", "temp", "math", "array", "texture", "geometry", "material"}


class Broken(ValueError):
    pass


class Step(NamedTuple):
    """`act`: read, write, call. `safe`: fehlt der Wert, springt „??“ ein. `sure`: läuft immer (nicht nur in einem Zweig). `owner`: über „->“ von einem
    anderen Wesen gelesen. `args`: Angaben eines Aufrufs (Text bei festen Werten, sonst nichts). `when`: was davor in derselben Bedingung steht."""
    act: str
    space: str
    name: str
    safe: bool
    sure: bool
    owner: str | None = None
    args: tuple | None = None
    when: tuple = ()


def split(name: str) -> tuple:
    space, _, rest = name.lower().partition(".")
    return SHORT.get(space, space), rest


class Reader:
    def __init__(self, text: str):
        self.text, self.tokens, self.at, self.steps = text, [], 0, []
        self.safe, self.sure, self.when = False, True, ()
        spot = 0
        text = text.rstrip()
        while spot < len(text):
            found = TOKEN.match(text, spot)
            if not found:
                raise Broken(f"unbekanntes Zeichen bei „{text[spot:spot + 12]}“")
            spot = found.end()
            kind = found.lastindex
            self.tokens.append((("number", "text", "name", "sign")[kind - 1], found[kind]))

    # ---------------------------------------------------------------- Helfer
    def peek(self, *signs) -> bool:
        return self.at < len(self.tokens) and self.tokens[self.at][0] == "sign" and self.tokens[self.at][1] in signs

    def take(self, *signs):
        if self.peek(*signs):
            self.at += 1
            return self.tokens[self.at - 1][1]
        return None

    def need(self, sign: str) -> None:
        if not self.take(sign):
            now = self.tokens[self.at][1] if self.at < len(self.tokens) else "Ende"
            raise Broken(f"„{sign}“ erwartet, „{now}“ gefunden")

    def maybe(self, rule):
        """Etwas, das vielleicht gar nicht ausgerechnet wird."""
        before, self.sure = self.sure, False
        value = rule()
        self.sure = before
        return value

    # ---------------------------------------------------------------- Aufbau
    def program(self):
        while self.at < len(self.tokens):
            self.statement()
            if self.at < len(self.tokens):
                self.need(";")

    def block(self):
        while not self.take("}"):
            if self.at >= len(self.tokens):
                raise Broken("„}“ fehlt")
            self.statement()
            if not self.peek("}"):
                self.need(";")

    def statement(self):
        if self.at >= len(self.tokens) or self.peek(";", "}"):
            return
        kind, word = self.tokens[self.at]
        if kind == "name" and word.lower() in ("return", "break", "continue"):
            self.at += 1
            if word.lower() == "return":
                self.value()
            return
        if kind == "name" and self.at + 1 < len(self.tokens) and self.tokens[self.at + 1] == ("sign", "="):
            self.at += 2
            self.value()
            space, name = split(word)
            if space not in ("variable", "temp"):
                raise Broken(f"{word} lässt sich nicht setzen")
            self.steps.append(Step("write", space, name, False, self.sure))
            return
        self.value()

    def value(self):
        if self.take("{"):
            self.block()
            return None
        return self.choice()

    def choice(self):
        start = len(self.steps)
        first = self.fallback()
        if self.take("?"):
            before, self.when = self.when, (*self.when, *self.steps[start:])
            self.maybe(self.value)
            if self.take(":"):
                self.maybe(self.value)
            self.when = before
            return None
        return first

    def fallback(self):
        """a ?? b bindet schwächer als alles außer der Auswahl. Links darf nur eine eigene Variable stehen, ohne Klammer, ohne „->“ und ohne zweiten Punkt
        (nachgemessen auf Mojangs Server: „left-hand-side of ?? expression that isn't a direct-variable reference“)."""
        start, spot = len(self.steps), self.at
        first = self.binary(0)
        while self.take("??"):
            left = self.tokens[spot:self.at - 1]
            if first is not None or len(left) != 1 or left[0][0] != "name" or split(left[0][1])[0] not in ("variable", "temp") or left[0][1].count(".") > 1:
                raise Broken("links von „??“ steht keine eigene Variable")
            self.steps[start:] = [s._replace(safe=True) for s in self.steps[start:]]
            self.maybe(lambda: self.value() if self.peek("{") else self.binary(0))
            first = None
        return first

    LEVELS = (("||",), ("&&",), ("==", "!="), ("<", ">", "<=", ">="), ("+", "-"), ("*", "/"))

    def binary(self, level: int):
        if level == len(self.LEVELS):
            return self.unary()
        start = len(self.steps)
        value = self.binary(level + 1)
        while self.take(*self.LEVELS[level]):
            if level < 2:
                before, self.when = self.when, (*self.when, *self.steps[start:])
                self.maybe(lambda: self.binary(level + 1))
                self.when = before
            else:
                self.binary(level + 1)
            value = None
        return value

    def unary(self):
        if self.take("-", "!", "+"):
            self.unary()
            return None
        return self.atom()

    def atom(self):
        if self.take("("):
            setting = self.at + 1 < len(self.tokens) and self.tokens[self.at][0] == "name" and self.tokens[self.at + 1] == ("sign", "=")
            value = self.statement() if setting else self.choice()          # in Klammern darf auch gesetzt werden
            while self.take(";"):
                if not self.peek(")"):
                    self.statement()
            self.need(")")
            return value
        if self.at >= len(self.tokens):
            raise Broken("hier fehlt ein Wert")
        kind, word = self.tokens[self.at]
        if kind == "sign":
            raise Broken(f"„{word}“ an falscher Stelle")
        self.at += 1
        if kind == "number":
            return word
        if kind == "text":
            return word[1:-1]
        if word.lower() in ("this", "true", "false"):
            return None
        if word.lower() in ("loop", "for_each"):
            return self.repeat(word.lower())
        return self.name(word, None)

    def repeat(self, word: str):
        self.need("(")
        if word == "loop":
            self.choice()
        else:
            space, name = split(self.tokens[self.at][1])
            self.at += 1
            self.steps.append(Step("write", space, name, False, self.sure))
            self.need(",")
            self.choice()
        self.need(",")
        self.maybe(self.value)
        self.need(")")

    def name(self, word: str, owner):
        space, name = split(word)
        if space not in SPACES or not name:
            raise Broken(f"„{word}“ ist kein Name")
        args = None
        if self.take("("):
            args = []
            while not self.take(")"):
                args.append(self.choice())
                if not self.peek(")"):
                    self.need(",")
        if self.take("["):
            self.choice()
            self.need("]")
        if self.take("->"):
            if self.at >= len(self.tokens) or self.tokens[self.at][0] != "name":
                raise Broken("nach „->“ fehlt ein Name")
            self.steps.append(Step("read", space, name, self.safe, self.sure, owner, tuple(args) if args is not None else None, self.when))
            self.at += 1
            return self.name(self.tokens[self.at - 1][1], f"{space}.{name}")
        act = "call" if space in ("query", "math") else "read"
        self.steps.append(Step(act, space, name, self.safe, self.sure, owner, tuple(args) if args is not None else (() if act == "call" else None), self.when))
        return None


@lru_cache(maxsize=None)
def trace(text: str) -> tuple:
    reader = Reader(text)
    reader.program()
    return tuple(reader.steps)


#: das setzt das Spiel in jedem Teilchen selbst
IN_PARTICLES = {"emitter_age", "emitter_lifetime", "particle_age", "particle_lifetime", "entity_scale", *(f"{who}_random_{i}" for who in ("emitter", "particle") for i in range(1, 5))}
LOOKS_LIKE = re.compile(r"(?i)(?<![\w/.:])(?:query|variable|math|temp|context|q|v|t|c)\.[a-z_]")


def formulas(node):
    """Alle Formeln in einem Baum."""
    if isinstance(node, str):
        if LOOKS_LIKE.search(node):
            yield node
    elif isinstance(node, (dict, list)):
        for value in node.values() if isinstance(node, dict) else node:
            yield from formulas(value)


def particle_needs(effect: dict) -> dict:
    """Variablen, die ein Teilchen liest, ohne sie selbst gesetzt oder mit „??“ abgesichert zu haben: Name -> gelesene Teile (color -> r, g, b)."""
    parts, needs = effect.get("components", {}), {}
    known = set(IN_PARTICLES)

    def walk(text, own):
        for s in trace(text) if text else ():
            root, _, part = s.name.partition(".")
            if s.space != "variable" or s.owner:
                continue
            if s.act == "write":
                own.add(root)
            elif root not in own and not s.safe:
                needs.setdefault(root, set()).update({part} - {""})
    first, own = parts.get("minecraft:emitter_initialization", {}), parts.get("minecraft:particle_initialization", {})
    curves = {k.lower().removeprefix("variable.") for k in effect.get("curves", {})}
    walk(first.get("creation_expression", ""), known)
    known |= curves
    walk(first.get("per_update_expression", ""), known)
    for key in ("per_update_expression", "per_render_expression"):
        walk(own.get(key, ""), known)
    for text in formulas({"curves": effect.get("curves", {}), "parts": {k: v for k, v in parts.items() if k not in ("minecraft:emitter_initialization", "minecraft:particle_initialization")}}):
        walk(text, set(known))
    return needs
