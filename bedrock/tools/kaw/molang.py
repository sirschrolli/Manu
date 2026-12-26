"""Ein kleiner Rechner für Molang – gerade genug, um Formeln aus Teilchen und Abfragen ohne Spiel zu prüfen und auszuprobieren.

    run("(0.1 + variable.particle_random_3 * 0.1) * variable.size", {"size": 2, "particle_random_3": 0.5})   -> 0.3
Unbekannte Variablen, Funktionen und Schreibfehler werden zu einem Fehler (MolangError)."""
import math
import random
import re
from functools import lru_cache

TOKEN = re.compile(r"\s*(?:(\d+\.?\d*|\.\d+)f?|([A-Za-z_][\w.]*)|('[^']*')|(\?\?|&&|\|\||==|!=|<=|>=|[-+*/()?:<>!,;={}]))")


class MolangError(ValueError):
    pass


FUNCTIONS = {
    "math.random": lambda a, b: random.uniform(a, b), "math.random_integer": lambda a, b: random.randint(int(a), int(b)), "math.floor": math.floor, "math.ceil": math.ceil, "math.round": round,
    "math.abs": abs, "math.min": min, "math.max": max, "math.clamp": lambda v, a, b: max(a, min(b, v)), "math.sin": lambda d: math.sin(math.radians(d)), "math.cos": lambda d: math.cos(math.radians(d)),
    "math.mod": lambda a, b: math.fmod(a, b), "math.pow": lambda a, b: a ** b, "math.sqrt": math.sqrt, "math.exp": math.exp, "math.ln": math.log, "math.lerp": lambda a, b, f: a + (b - a) * f,
    "math.atan2": lambda a, b: math.degrees(math.atan2(a, b)), "math.min_angle": lambda a: (a + 180) % 360 - 180,
}


@lru_cache(maxsize=None)
def tokens(text):
    out, i = [], 0
    text = text.strip()
    while i < len(text):
        m = TOKEN.match(text, i)
        if not m:
            raise MolangError(f"unlesbar bei „{text[i:i + 20]}“ in {text}")
        out.append((float(m.group(1)), "zahl") if m.group(1) else (m.group(2).lower(), "name") if m.group(2) else (m.group(3)[1:-1], "text") if m.group(3) else (m.group(4), "zeichen"))
        i = m.end()
    return tuple(out)


class Parser:
    """Baut aus einem Ausdruck eine Funktion (werte, abfragen) -> Zahl."""

    LEVELS = (("??",), ("||",), ("&&",), ("==", "!="), ("<", ">", "<=", ">="), ("+", "-"), ("*", "/"))

    def __init__(self, text):
        self.text, self.t, self.i = text, tokens(text), 0

    def peek(self):
        return self.t[self.i][0] if self.i < len(self.t) and self.t[self.i][1] == "zeichen" else None

    def take(self, sign):
        if self.peek() != sign:
            raise MolangError(f"„{sign}“ fehlt in {self.text}")
        self.i += 1

    def whole(self):
        tree = self.choice()
        if self.i != len(self.t):
            raise MolangError(f"Rest „{self.t[self.i][0]}“ in {self.text}")
        return tree

    def choice(self):
        condition = self.level(0)
        if self.peek() != "?":
            return condition
        self.i += 1
        yes = self.choice()
        self.take(":")
        no = self.choice()
        return lambda v, q: yes(v, q) if condition(v, q) else no(v, q)

    def level(self, n):
        if n == len(self.LEVELS):
            return self.unary()
        left = self.level(n + 1)
        while self.peek() in self.LEVELS[n]:
            sign = self.peek()
            self.i += 1
            left = self.join(sign, left, self.level(n + 1))
        return left

    @staticmethod
    def join(sign, a, b):
        def or_else(v, q):
            try:
                return a(v, q)
            except MolangError:
                return b(v, q)
        return {"??": or_else, "||": lambda v, q: float(bool(a(v, q)) or bool(b(v, q))), "&&": lambda v, q: float(bool(a(v, q)) and bool(b(v, q))), "==": lambda v, q: float(a(v, q) == b(v, q)),
                "!=": lambda v, q: float(a(v, q) != b(v, q)), "<": lambda v, q: float(a(v, q) < b(v, q)), ">": lambda v, q: float(a(v, q) > b(v, q)), "<=": lambda v, q: float(a(v, q) <= b(v, q)),
                ">=": lambda v, q: float(a(v, q) >= b(v, q)), "+": lambda v, q: a(v, q) + b(v, q), "-": lambda v, q: a(v, q) - b(v, q), "*": lambda v, q: a(v, q) * b(v, q),
                "/": lambda v, q: a(v, q) / b(v, q)}[sign]

    def unary(self):
        sign = self.peek()
        if sign in ("-", "!"):
            self.i += 1
            inner = self.unary()
            return (lambda v, q: -inner(v, q)) if sign == "-" else (lambda v, q: float(not inner(v, q)))
        if sign == "(":
            self.i += 1
            inner = self.choice()
            self.take(")")
            return inner
        if self.i >= len(self.t):
            raise MolangError(f"hört zu früh auf: {self.text}")
        value, kind = self.t[self.i]
        self.i += 1
        if kind in ("zahl", "text"):
            return lambda v, q: value
        if kind != "name":
            raise MolangError(f"unerwartet „{value}“ in {self.text}")
        inputs = None
        if self.peek() == "(":
            self.i += 1
            inputs = []
            while self.peek() != ")":
                inputs.append(self.choice())
                if self.peek() == ",":
                    self.i += 1
            self.take(")")
        if value.startswith("math."):
            if value == "math.pi":
                return lambda v, q: math.pi
            if value not in FUNCTIONS:
                raise MolangError(f"{value} gibt es nicht ({self.text})")
            return lambda v, q: FUNCTIONS[value](*(i(v, q) for i in inputs or ()))
        head, _, name = value.partition(".")
        if head in ("query", "q"):
            def ask(v, q):
                if name not in (q or {}):
                    raise MolangError(f"query.{name} ist nicht bekannt ({self.text})")
                found = q[name]
                return found(*(i(v, q) for i in inputs or ())) if callable(found) else found
            return ask
        if head in ("variable", "v", "temp", "t"):
            def read(v, q):
                if name not in v:
                    raise MolangError(f"variable.{name} ist nicht gesetzt ({self.text})")
                return v[name]
            return read
        raise MolangError(f"„{value}“ gibt es nicht ({self.text})")


@lru_cache(maxsize=None)
def compiled(text):
    return Parser(text).whole()


def run(expression, variables, queries=None):
    """Wert eines Ausdrucks (Zahl oder Molang-Text)."""
    if isinstance(expression, (int, float)):
        return expression
    try:
        return compiled(expression)(variables, queries)
    except (TypeError, ZeroDivisionError, OverflowError) as e:
        raise MolangError(f"{e} in {expression}") from e


def runs(script, variables, queries=None):
    """Führt eine Folge von Zuweisungen aus (Vorarbeit eines Wesens: „variable.a = …; temp.b = …;“); alles landet in `variables`."""
    for statement in (part.strip() for line in script for part in line.split(";")):
        if not statement:
            continue
        name = re.match(r"(?:variable|v|temp|t)\.(\w+)\s*=(?!=)\s*", statement)
        if not name:
            raise MolangError(f"keine Zuweisung: {statement}")
        variables[name[1].lower()] = run(statement[name.end():], variables, queries)
