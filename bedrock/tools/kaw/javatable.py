"""Liest Tabellen aus dem Java-Quelltext der Mod, statt sie abzutippen: ein kleiner Leser für Ausdrücke (Aufrufe, Texte, Zahlen, `new`, Listen,
Lambdas) – genug für die Verzeichnisse der Fortschritte, Aufträge und Relikte. Er führt nichts aus.

    source = Java(ctx.java("quest/QuestTemplate.java"))
    for entry in source.enum("QuestTemplate"):          # Name und Argumente jeder Konstante
        entry.name, entry.args
    for call in source.calls("adventure"):              # alle Aufrufe adventure(…) im Text, Argumente als Ausdrücke

Ausdrücke sind Python-Werte: str, int/float, bool, None, list (List.of, {…}) oder Name, Call, New, Lambda."""
from __future__ import annotations

import re
from dataclasses import dataclass, field

TOKEN = re.compile(r'''
    (?P<space>\s+|//[^\n]*|/\*.*?\*/)
  | (?P<string>"(?:[^"\\]|\\.)*")
  | (?P<char>'(?:[^'\\]|\\.)*')
  | (?P<number>0[xX][0-9a-fA-F_]+[lL]?|\d[\d_]*(?:\.\d+)?(?:[eE][-+]?\d+)?[fFdDlL]?|\.\d+[fFdD]?)
  | (?P<word>[A-Za-z_$@][\w$]*)
  | (?P<sign>->|::|\+\+|--|&&|\|\||==|!=|<=|>=|\+=|-=|\*=|/=|\.\.\.|[-+*/%<>=!?:;,.(){}\[\]&|^~])
''', re.X | re.S)
ESCAPES = {"n": "\n", "t": "\t", '"': '"', "'": "'", "\\": "\\", "r": "\r"}
STRONG = {"||": 1, "&&": 2, "==": 3, "!=": 3, "<": 4, ">": 4, "<=": 4, ">=": 4, "+": 5, "-": 5, "*": 6, "/": 6, "%": 6}


@dataclass(frozen=True)
class Name:
    """Ein Name mit Punkten: `Where.FARM`."""
    path: str

    @property
    def last(self) -> str:
        return self.path.rsplit(".", 1)[-1]


@dataclass
class Call:
    """`ziel.name(args)`; `target` ist None, ein Name oder ein Ausdruck."""
    target: object
    name: str
    args: list = field(default_factory=list)


@dataclass
class New:
    type: str
    args: list = field(default_factory=list)


@dataclass
class Lambda:
    params: list
    body: object


@dataclass
class Entry:
    name: str
    args: list


def unquote(text: str) -> str:
    return re.sub(r"\\(u[0-9a-fA-F]{4}|.)", lambda m: chr(int(m[1][1:], 16)) if m[1][0] == "u" else ESCAPES.get(m[1], m[1]), text[1:-1])


class Java:
    def __init__(self, text: str):
        self.text = text
        self.tokens, at = [], 0
        while at < len(text):
            m = TOKEN.match(text, at)
            if not m:
                raise ValueError(f"unbekanntes Zeichen {text[at]!r} in Zeile {text.count(chr(10), 0, at) + 1}")
            if m.lastgroup != "space":
                self.tokens.append((m.lastgroup, m.group(), at))
            at = m.end()

    # ---------------------------------------------------------------- Suchen
    def _match(self, start: int) -> int:
        """Die Stelle hinter der schließenden Klammer zu der öffnenden an `start`."""
        pairs = {"(": ")", "{": "}", "[": "]"}
        depth = 0
        for i in range(start, len(self.tokens)):
            sign = self.tokens[i][1] if self.tokens[i][0] == "sign" else ""
            depth += (sign in pairs) - (sign in pairs.values())
            if depth == 0:
                return i + 1
        raise ValueError("Klammer nicht geschlossen")

    def enum(self, name: str) -> list[Entry]:
        """Die Konstanten einer Aufzählung mit ihren Argumenten."""
        words = [t[1] for t in self.tokens]
        at = next(i for i in range(len(words)) if words[i] == "enum" and words[i + 1] == name)
        at = words.index("{", at) + 1
        found = []
        while self.tokens[at][0] == "word":
            label, args = words[at], []
            at += 1
            if words[at] == "(":
                args, at = Reader(self, at).arguments()
            if words[at] == "{":
                at = self._match(at)
            found.append(Entry(label, args))
            if words[at] != ",":
                break
            at += 1
        return found

    def body(self, method: str, signature: str = "") -> tuple[int, int] | None:
        """Anfang und Ende (Nummern der Zeichen) des Rumpfs einer Methode; `signature` muss in der Klammer der Parameter vorkommen."""
        for i in range(1, len(self.tokens) - 1):
            if self.tokens[i][1] == method and self.tokens[i + 1][1] == "(" and self.tokens[i - 1][0] in ("word", "sign") and self.tokens[i - 1][1] not in (".", "return", "new", "="):
                end = self._match(i + 1)
                if signature and signature not in " ".join(t[1] for t in self.tokens[i + 1:end]):
                    continue
                while end < len(self.tokens) and self.tokens[end][1] not in ("{", ";"):
                    end += 1
                if self.tokens[end][1] == "{" and self.tokens[i - 1][1] != "::":
                    return end + 1, self._match(end) - 1
        return None

    def statements(self, method: str, signature: str = "") -> list:
        """Alle Anweisungen im Rumpf der Methode als Paare (Name der Variablen oder None, Ausdruck); Verzweigungen und Schleifen werden als
        Ganzes übergangen (`("for", …)` gibt es also nicht) – ihr Inhalt folgt trotzdem, eine Ebene tiefer gelesen."""
        span = self.body(method, signature)
        if span is None:
            raise ValueError(f"keine Methode {method}")
        return self._statements(*span)

    def _statements(self, at: int, end: int) -> list:
        found = []
        words = self.tokens
        while at < end:
            word = words[at][1]
            if word in (";", "}", "{"):
                at += 1
                continue
            if word in ("for", "if", "while"):
                at = self._match(at + 1)
                continue
            if word in ("else", "return"):
                at += 1
                continue
            # „Typ name = …“ oder nur ein Ausdruck
            var, begin = None, at
            depth = 0
            for i in range(at, end):
                w = words[i][1]
                if words[i][0] == "sign":
                    depth += (w in "([{") - (w in ")]}")
                    if depth == 0 and w == "=" or w == ";" and depth == 0:
                        if w == "=":
                            var, begin = words[i - 1][1], i + 1
                        break
            reader = Reader(self, begin)
            found.append((var, reader.expression()))
            at = reader.at
            while at < end and words[at][1] != ";":
                at += 1
            at += 1
        return found

    def calls(self, name: str, start=0, end=None) -> list[Call]:
        """Alle Aufrufe `name(…)` (auch `x.name(…)`), in der Reihenfolge des Textes; Vereinbarungen von Methoden zählen nicht."""
        found = []
        for i in range(start, end or len(self.tokens) - 1):
            if self.tokens[i][1] == name and self.tokens[i][0] == "word" and self.tokens[i + 1][1] == "(":
                before = self.tokens[i - 1] if i else ("", "", 0)
                if before[0] == "word" and before[1] not in ("return", "else") or before[1] in (">", "]"):
                    continue
                args, _ = Reader(self, i + 1).arguments()
                found.append(Call(None, name, args))
        return found


class Reader:
    """Liest einen Ausdruck ab einer Stelle."""

    def __init__(self, source: Java, at: int):
        self.tokens, self.at, self.source = source.tokens, at, source

    def peek(self, ahead=0) -> str:
        return self.tokens[self.at + ahead][1]

    def take(self, wanted=None) -> str:
        word = self.tokens[self.at][1]
        if wanted is not None and word != wanted:
            line = self.source.text.count("\n", 0, self.tokens[self.at][2]) + 1
            raise ValueError(f"Zeile {line}: „{wanted}“ erwartet, nicht „{word}“")
        self.at += 1
        return word

    def arguments(self) -> tuple[list, int]:
        self.take("(")
        args = []
        while self.peek() != ")":
            args.append(self.expression())
            if self.peek() == ",":
                self.take()
        self.take(")")
        return args, self.at

    def expression(self, strength=0):
        left = self.unary()
        while True:
            sign = self.peek()
            if sign == "?" and strength == 0:
                self.take()
                yes = self.expression()
                self.take(":")
                left = Call(None, "?", [left, yes, self.expression()])
                continue
            if self.tokens[self.at][0] != "sign" or STRONG.get(sign, 0) <= strength:
                return left
            self.take()
            right = self.expression(STRONG[sign])
            if sign == "+" and isinstance(left, (str, int, float)) and isinstance(right, (str, int, float)):
                left = left + right if type(left) is type(right) or not isinstance(left, str) and not isinstance(right, str) else str(left) + str(right)
            elif sign in "-*/" and isinstance(left, (int, float)) and isinstance(right, (int, float)):
                left = left - right if sign == "-" else left * right if sign == "*" else (left // right if isinstance(left, int) and isinstance(right, int) else left / right)
            else:
                left = Call(None, sign, [left, right])

    def unary(self):
        kind, word, _ = self.tokens[self.at]
        if kind == "sign" and word in "-!+~":
            self.take()
            value = self.unary()
            return -value if word == "-" and isinstance(value, (int, float)) else Call(None, word, [value])
        return self.postfix(self.primary())

    def primary(self):
        kind, word, _ = self.tokens[self.at]
        if kind == "string":
            self.take()
            return unquote(word)
        if kind == "char":
            self.take()
            return unquote(word)
        if kind == "number":
            self.take()
            clean = word.replace("_", "")
            if clean[:2].lower() == "0x":
                return int(clean.rstrip("lL"), 16)
            clean = clean.rstrip("fFdDlL")
            return float(clean) if "." in clean or "e" in clean.lower() else int(clean)
        if word == "(":
            end = self.source._match(self.at)
            if self.tokens[end][1] == "->":                      # (a, b) -> …
                names = [t[1] for t in self.tokens[self.at + 1:end - 1] if t[0] == "word"]
                self.at = end
                return self.lambda_(names)
            inner = self.tokens[self.at + 1:end - 1]
            follows = self.tokens[end]
            if inner and all(t[0] == "word" or t[1] in ".<>,?[]&" for t in inner) and inner[0][1][:1].isalpha() and (follows[0] in ("word", "string", "number") or follows[1] == "("):
                self.at = end                                    # (Typ) ausdruck
                return self.unary()
            self.take()
            value = self.expression()
            self.take(")")
            return value
        if word == "{":
            return self.braces()
        if word == "new":
            self.take()
            path = [self.take()]
            while self.peek() == ".":
                self.take()
                path.append(self.take())
            if self.peek() == "<":
                while self.take() != ">":
                    pass
            if self.peek() == "[":
                while self.peek() in ("[", "]"):
                    self.take()
                    if self.tokens[self.at][0] in ("number", "word"):
                        self.take()
                return self.braces() if self.peek() == "{" else New(".".join(path) + "[]")
            args, _ = self.arguments()
            if self.peek() == "{":
                self.at = self.source._match(self.at)
            return New(".".join(path), args)
        if kind != "word":
            line = self.source.text.count("\n", 0, self.tokens[self.at][2]) + 1
            raise ValueError(f"Zeile {line}: unerwartet „{word}“")
        self.take()
        if self.peek() == "->":
            return self.lambda_([word])
        if word in ("true", "false", "null"):
            return {"true": True, "false": False, "null": None}[word]
        return Name(word)

    def lambda_(self, params):
        self.take("->")
        if self.peek() == "{":
            self.at = self.source._match(self.at)
            return Lambda(params, None)
        return Lambda(params, self.expression())

    def braces(self) -> list:
        self.take("{")
        values = []
        while self.peek() != "}":
            values.append(self.expression())
            if self.peek() == ",":
                self.take()
        self.take("}")
        return values

    def postfix(self, value):
        while True:
            word = self.peek()
            if word == ".":
                self.take()
                if self.peek() == "<":                           # .<Typ>name()
                    while self.take() != ">":
                        pass
                name = self.take()
                if self.peek() == "(":
                    args, _ = self.arguments()
                    if name == "of" and isinstance(value, Name) and value.last in ("List", "Set"):
                        value = args
                    else:
                        value = Call(value, name, args)
                else:
                    value = Name(f"{value.path}.{name}") if isinstance(value, Name) else Call(value, name)
            elif word == "(" and isinstance(value, Name) and "." not in value.path:
                args, _ = self.arguments()
                value = Call(None, value.path, args)
            elif word == "[":
                self.take()
                if self.peek() == "]":                           # Typ[]::new
                    self.take()
                    continue
                index = self.expression()
                self.take("]")
                value = Call(value, "[]", [index])
            elif word == "::":
                self.take()
                value = Call(value, "::" + self.take())
            else:
                return value
