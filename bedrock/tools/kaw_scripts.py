"""Liest die Scripts eines gebauten Pakets so weit, dass andere Prüfer fragen können: Was wird überhaupt benutzt, und was nennt es?

Jedes Modul zerfällt in seine Anweisungen auf oberster Ebene (Funktion, Konstante, Aufruf). Ausgeführt wird beim Laden jeder Aufruf; alles, was von dort
aus über Namen und Importe zu erreichen ist, lebt. Eine Funktion, die niemand nennt, ist tot – was sie verteilt, bekommt nie jemand."""
from __future__ import annotations

import re
from functools import cached_property
from pathlib import Path

TOKEN = re.compile(r"""//[^\n]*|/\*.*?\*/|"(?:\\.|[^"\\\n])*"|'(?:\\.|[^'\\\n])*'|`(?:\\.|[^`\\])*`""", re.S)
IMPORT = re.compile(r"""^(?:import|export)\s+(?:(\*(?:\s+as\s+\w+)?|\w+|(?:\w+\s*,\s*)?\{[^}]*\})\s+from\s+)?["']([^"']+)["']""", re.S)
WORD = re.compile(r"(?<![\w$.])[A-Za-z_$][\w$]*")
OPEN, CLOSE = "([{", ")]}"


class Statement:
    """Ein Stück Programm auf oberster Ebene. `root`: läuft beim Laden; `constant`: ein Wert, keine Funktion."""

    def __init__(self, module, line, text, name=None, root=False, constant=False):
        self.module, self.line, self.text, self.name, self.root, self.constant = module, line, text, name, root, constant

    @cached_property
    def refs(self) -> set:
        """Namen, die darin vorkommen (auch in Vorlagen), ohne Eigenschaften hinter einem Punkt."""
        bare = TOKEN.sub(lambda m: " ".join(re.findall(r"\$\{([^`]*?)\}", m[0])) if m[0][0] == "`" else '""', self.text)
        return set(WORD.findall(bare)) | {w for w in re.findall(r"\.\.\.([A-Za-z_$][\w$]*)", bare)}

    @cached_property
    def words(self) -> list:
        """Alle Zeichenketten und Vorlagen: (Zeile, Inhalt)."""
        return [(self.line + self.text.count("\n", 0, m.start()), m[0][1:-1]) for m in TOKEN.finditer(self.text) if m[0][0] in "\"'`"]

    def __repr__(self):
        return f"{self.module.name}:{self.line}" + (f" {self.name}" if self.name else "")


def parts(text: str) -> list:
    """Zerlegt „A = 1, B = [2, 3]“ an den Kommas der obersten Ebene; gibt (Versatz, Stück)."""
    bare = TOKEN.sub(lambda m: "x" * len(m[0]), text)
    out, depth, start = [], 0, 0
    for i, c in enumerate(bare):
        if c in OPEN:
            depth += 1
        elif c in CLOSE:
            depth -= 1
        elif c == "," and depth == 0:
            out.append((start, text[start:i]))
            start = i + 1
    return [*out, (start, text[start:])]


class Module:
    def __init__(self, name: str, text: str):
        self.name = name
        self.own, self.imports, self.stars, self.statements, self.loads = {}, {}, [], [], []
        text = TOKEN.sub(lambda m: re.sub(r"[^\n]", " ", m[0]) if m[0][:2] in ("//", "/*") else m[0], text)
        block, first = [], 1
        for number, line in enumerate(text.split("\n"), 1):
            if line[:1].strip() and line[0] not in "})]`" and not (block and self.open("\n".join(block))):
                self.add("\n".join(block), first)
                block, first = [], number
            block.append(line)
        self.add("\n".join(block), first)

    @staticmethod
    def open(text: str) -> bool:
        """Läuft hier noch eine Vorlage über mehrere Zeilen?"""
        return text.count("`") % 2 == 1

    def add(self, text: str, line: int):
        if not text.strip():
            return
        head = IMPORT.match(text)
        if head:
            names, target = head[1], head[2]
            self.loads.append(target)
            if not names:
                return
            out = text.startswith("export")
            if names.startswith("*"):
                alias = names.split()[-1] if " as " in names else None
                if out and not alias:
                    self.stars.append(target)
                else:
                    self.imports[alias] = (target, "*")
                return
            default = re.match(r"\w+", names)
            if default:
                self.imports[default[0]] = (target, "default")
            for entry in re.findall(r"[\w$]+(?:\s+as\s+[\w$]+)?", names[names.index("{") + 1:] if "{" in names else ""):
                there, _, here = entry.partition(" as ")
                self.imports[(here or there).strip()] = (target, there.strip())
            return
        body = re.sub(r"^export\s+(?:default\s+)?", "", text)
        shift = line + text[:len(text) - len(body)].count("\n")
        named = re.match(r"(?:async\s+)?function\s*\*?\s*([\w$]+)|class\s+([\w$]+)", body)
        if named:
            self.keep(Statement(self, line, body, named[1] or named[2]))
        elif re.match(r"(?:const|let|var)\s", body):
            rest = body[body.index(" ") + 1:].rstrip().rstrip(";")
            begin = len(body) - len(body[body.index(" ") + 1:])
            for offset, piece in parts(rest):
                at = shift + body.count("\n", 0, begin + offset + len(piece) - len(piece.lstrip()))
                left, _, value = piece.partition("=")
                value = value.strip()
                function = re.match(r"(?:async\s*)?(?:function|\([^=]*?\)\s*=>|[\w$]+\s*=>)|class\b", value) or re.match(r"(?:async\s*)?\(", value) and re.match(r"(?:async\s*)?\((?:[^()]|\([^()]*\))*\)\s*=>", value)
                runs = re.match(r"(?:await\s+|new\s+)?[\w$.]+\(", value) is not None
                for name in re.findall(r"[\w$]+(?=\s*(?:[,}\]]|$))", left) if left.strip()[:1] in "{[" else [left.strip()]:
                    self.keep(Statement(self, at, piece.strip(), name, root=runs, constant=not function))
        elif re.match(r"\{[^}]*\}\s*;?\s*$", body):                        # export { a, b as c }
            for entry in re.findall(r"[\w$]+(?:\s+as\s+[\w$]+)?", body):
                here, _, there = entry.partition(" as ")
                self.imports.setdefault((there or here).strip(), ("", here.strip()))
        else:
            self.statements.append(Statement(self, line, body, root=True))

    def keep(self, statement: Statement):
        self.statements.append(statement)
        self.own[statement.name] = statement


class Scripts:
    """Alle Module, die main.js lädt – ohne Proben."""

    def __init__(self, folder: Path, start="main.js"):
        self.folder, self.modules = folder, {}
        queue = [start]
        while queue:
            name = queue.pop()
            file = folder / name
            if name in self.modules or not file.is_file():
                continue
            module = self.modules[name] = Module(name, file.read_text("utf-8"))
            queue += [n for n in (self.path(name, target) for target in module.loads) if n and not n.startswith("tests/")]
        self.live, queue = set(), [s for m in self.modules.values() for s in m.statements if s.root]
        while queue:
            statement = queue.pop()
            if statement in self.live:
                continue
            self.live.add(statement)
            queue += self.uses(statement)

    @staticmethod
    def path(base: str, target: str) -> str | None:
        if not target.startswith("."):
            return None
        parts = base.split("/")[:-1]
        for step in target.split("/"):
            if step == "..":
                parts.pop()
            elif step != ".":
                parts.append(step)
        return "/".join(parts)

    def find(self, name: str, word: str, seen=()) -> list:
        """Die Anweisungen, die `word` im Modul `name` meint."""
        module = self.modules.get(name)
        if module is None or (name, word) in seen:
            return []
        if word == "*":
            return [s for s in module.statements if s.name]
        if word in module.own:
            return [module.own[word]]
        seen = (*seen, (name, word))
        if word in module.imports:
            target, there = module.imports[word]
            return self.find(self.path(name, target) if target else name, there, seen) if target or there != word else []
        return [s for star in module.stars for s in self.find(self.path(name, star), word, seen)]

    def uses(self, statement: Statement) -> list:
        module = statement.module
        return [s for word in statement.refs if word in module.own or word in module.imports or module.stars for s in self.find(module.name, word) if s is not statement]
