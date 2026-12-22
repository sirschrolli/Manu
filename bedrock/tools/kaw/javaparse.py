"""Liest Java-Quelltext als Baum (Klassen, Methoden, Anweisungen, Ausdrücke) – so viel von der Sprache, wie die Java-Mod benutzt.

    unit = parse(text)          # N("unit", imports=[…], types=[N("class", …)])

Jeder Knoten ist ein N mit `k` (Art) und seinen Feldern. `javajs.py` macht daraus JavaScript."""
from __future__ import annotations

import re

PRIMITIVES = {"int", "long", "float", "double", "boolean", "byte", "short", "char", "void"}
MODIFIERS = {"public", "private", "protected", "static", "final", "abstract", "default", "synchronized", "volatile", "transient", "native", "strictfp", "sealed"}
TOKEN = re.compile(r"""
    (?P<space>\s+|//[^\n]*|/\*.*?\*/)
  | (?P<text>\"\"\".*?\"\"\")
  | (?P<str>"(?:\\.|[^"\\])*")
  | (?P<char>'(?:\\.[0-7a-fA-F]*|[^'\\])')
  | (?P<num>0[xX][0-9a-fA-F_]*\.?[0-9a-fA-F_]*[pP][+-]?\d+[fFdD]?|0[xX][0-9a-fA-F_]+[lL]?|0[bB][01_]+[lL]?|(?:\d[\d_]*\.?[\d_]*|\.\d[\d_]*)(?:[eE][+-]?\d+)?[fFdDlL]?)
  | (?P<id>[A-Za-z_$][\w$]*)
  | (?P<op>->|::|\.\.\.|<<=|\+\+|--|&&|\|\||==|!=|<=|>=|\+=|-=|\*=|/=|%=|&=|\|=|\^=|<<|[-+*/%&|^!~<>=?:;,.(){}\[\]@])
""", re.X | re.S)
BINARY = [("||",), ("&&",), ("|",), ("^",), ("&",), ("==", "!="), ("<", ">", "<=", ">=", "instanceof"), ("<<", ">>", ">>>"), ("+", "-"), ("*", "/", "%")]
ASSIGN = {"=", "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=", "<<=", ">>=", ">>>="}


class N:
    """Ein Knoten des Baums."""

    def __init__(self, k, **fields):
        self.k = k
        self.__dict__.update(fields)

    def __repr__(self):
        return f"{self.k}({', '.join(f'{a}={b!r}' for a, b in self.__dict__.items() if a not in ('k', 'line'))})"


class T:
    """Ein Typ: Name (kurz), Typargumente, Zahl der Feldklammern."""
    __slots__ = ("name", "args", "dims")

    def __init__(self, name, args=(), dims=0):
        self.name, self.args, self.dims = name, tuple(args), dims

    def __eq__(self, other):
        return isinstance(other, T) and (self.name, self.dims) == (other.name, other.dims)

    def __hash__(self):
        return hash((self.name, self.dims))

    def __repr__(self):
        return self.name + (f"<{', '.join(map(repr, self.args))}>" if self.args else "") + "[]" * self.dims

    def element(self):
        return T(self.name, self.args, self.dims - 1)

    def array(self, more=1):
        return T(self.name, self.args, self.dims + more)


class JavaError(Exception):
    pass


def tokens(text: str) -> list:
    out, at, line = [], 0, 1
    while at < len(text):
        m = TOKEN.match(text, at)
        if not m:
            raise JavaError(f"Zeile {line}: unlesbar: {text[at:at + 40]!r}")
        if m.lastgroup != "space":
            out.append((m.lastgroup, m[0], line, at))
        line += m[0].count("\n")
        at = m.end()
    out.append(("end", "", line, at))
    return out


class Parser:
    def __init__(self, text: str):
        self.t, self.i = tokens(text), 0

    # ------------------------------------------------------------------------------------------------------------------ Hilfen
    @property
    def kind(self):
        return self.t[self.i][0]

    @property
    def v(self):
        return self.t[self.i][1]

    @property
    def line(self):
        return self.t[self.i][2]

    def ahead(self, n=1):
        return self.t[min(self.i + n, len(self.t) - 1)]

    def next(self):
        self.i += 1
        return self.t[self.i - 1][1]

    def at(self, *values) -> bool:
        return self.kind not in ("str", "char", "text") and self.v in values

    def take(self, value) -> bool:
        if self.at(value):
            self.i += 1
            return True
        return False

    def need(self, value):
        if not self.take(value):
            self.fail(f"„{value}“ erwartet")

    def fail(self, what):
        raise JavaError(f"Zeile {self.line}: {what}, da steht „{self.v}“")

    def name(self):
        if self.kind != "id":
            self.fail("Name erwartet")
        return self.next()

    def attempt(self, fn):
        start = self.i
        try:
            return fn()
        except JavaError:
            self.i = start
            return None

    # ------------------------------------------------------------------------------------------------------------------ Typen
    def annotations(self):
        while self.at("@") and self.ahead()[1] != "interface":
            self.next()
            self.qualified()
            if self.at("("):
                self.skip("(", ")")

    def skip(self, a, b):
        depth = 0
        while True:
            if self.at(a):
                depth += 1
            elif self.at(b):
                depth -= 1
            self.next()
            if not depth:
                return

    def qualified(self):
        name = self.name()
        while self.at(".") and self.ahead()[0] == "id":
            self.next()
            name += "." + self.name()
        return name

    def type(self) -> T:
        self.annotations()
        if self.take("?"):
            if self.take("extends") or self.take("super"):
                return self.type()
            return T("Object")
        if self.kind != "id":
            self.fail("Typ erwartet")
        name, args = self.name(), ()
        if name not in PRIMITIVES:
            while True:
                if self.at("<"):
                    args = self.type_args()
                if self.at(".") and (self.ahead()[0] == "id" or self.ahead()[1] == "@"):
                    self.next()
                    self.annotations()
                    name += "." + self.name()
                    args = ()
                    continue
                break
        dims = self.dims()
        return T(name, args, dims)

    def dims(self):
        n = 0
        while True:
            start = self.i
            self.annotations()
            if self.at("[") and self.ahead()[1] == "]":
                self.i += 2
                n += 1
            else:
                self.i = start
                return n

    def type_args(self):
        self.need("<")
        out = []
        if self.take(">"):
            return ()
        while True:
            t = self.type()
            while self.take("&"):
                self.type()
            out.append(t)
            if self.take(">"):
                return tuple(out)
            self.need(",")

    def type_params(self):
        """„<T extends Foo>“ – hier zählt nur die Grenze."""
        out = {}
        if self.take("<"):
            while True:
                self.annotations()
                name = self.name()
                out[name] = self.type() if self.take("extends") else T("Object")
                while self.take("&"):
                    self.type()
                if self.take(">"):
                    break
                self.need(",")
        return out

    # ------------------------------------------------------------------------------------------------------------------ Klassen
    def unit(self):
        imports = []
        self.annotations()
        if self.take("package"):
            self.qualified()
            self.need(";")
        while self.take("import"):
            static = self.take("static")
            name = self.qualified()
            if self.take("."):
                self.need("*")
                name += ".*"
            self.need(";")
            imports.append((name, static))
        types = []
        while self.kind != "end":
            if self.take(";"):
                continue
            types.append(self.declaration(self.modifiers()))
        return N("unit", imports=imports, types=types)

    def modifiers(self):
        out = set()
        while True:
            self.annotations()
            if self.at("non") and self.ahead()[1] == "-":
                self.i += 3
            elif self.kind == "id" and self.v in MODIFIERS and not (self.v == "default" and self.ahead()[1] in (":", "->")):
                out.add(self.next())
            else:
                return out

    def is_type_declaration(self):
        if self.at("class", "interface", "enum"):
            return True
        if self.at("@") and self.ahead()[1] == "interface":
            return True
        return self.at("record") and self.ahead()[0] == "id" and self.ahead(2)[1] in ("(", "<")

    def declaration(self, mods):
        line = self.line
        if self.take("@"):
            pass
        what = self.next()
        name = self.name()
        params = self.type_params()
        node = N(what, name=name, mods=mods, params=params, components=[], extends=None, implements=[], constants=[], fields=[], methods=[], inits=[], types=[], line=line)
        if what == "record":
            node.components = self.parameters()
        if self.take("extends"):
            node.extends = self.type()
            while self.take(","):
                node.implements.append(self.type())
        if self.take("implements"):
            node.implements.append(self.type())
            while self.take(","):
                node.implements.append(self.type())
        if self.take("permits"):
            self.type()
            while self.take(","):
                self.type()
        self.body(node)
        return node

    def body(self, node):
        self.need("{")
        if node.k == "enum":
            while not self.at(";", "}"):
                self.annotations()
                line, name = self.line, self.name()
                args = self.arguments() if self.at("(") else []
                inner = None
                if self.at("{"):
                    inner = N("class", name="", mods=set(), params={}, components=[], extends=None, implements=[], constants=[], fields=[], methods=[], inits=[], types=[], line=line)
                    self.body(inner)
                node.constants.append(N("constant", name=name, args=args, body=inner, line=line))
                if not self.take(","):
                    break
            self.take(";")
        while not self.take("}"):
            if self.take(";"):
                continue
            self.member(node)

    def member(self, node):
        line = self.line
        if self.at("static") and self.ahead()[1] == "{":
            self.next()
            node.inits.append(N("init", static=True, body=self.block(), line=line))
            return
        if self.at("{"):
            node.inits.append(N("init", static=False, body=self.block(), line=line))
            return
        mods = self.modifiers()
        if self.is_type_declaration():
            node.types.append(self.declaration(mods))
            return
        generics = self.type_params()
        if self.kind == "id" and self.v == node.name and self.ahead()[1] in ("(", "{"):
            self.next()
            compact = self.at("{")
            params = node.components if compact else self.parameters()
            self.throws()
            node.methods.append(N("constructor", name=node.name, mods=mods, params=params, body=self.block(), compact=compact, generics=generics, line=line))
            return
        t = self.type()
        name = self.name()
        if self.at("("):
            params = self.parameters()
            t = t.array(self.dims()) if self.at("[") else t
            self.throws()
            body = None if self.take(";") else self.block()
            node.methods.append(N("method", name=name, mods=mods, type=t, params=params, body=body, generics=generics, line=line))
            return
        while True:
            more = self.dims()
            value = self.initializer() if self.take("=") else None
            node.fields.append(N("field", name=name, mods=mods, type=t.array(more) if more else t, value=value, line=line))
            if not self.take(","):
                break
            name = self.name()
        self.need(";")

    def throws(self):
        if self.take("throws"):
            self.type()
            while self.take(","):
                self.type()

    def parameters(self):
        self.need("(")
        out = []
        while not self.take(")"):
            self.modifiers()
            t = self.type()
            self.annotations()
            many = self.take("...")
            name = self.name()
            more = self.dims()
            out.append(N("param", name=name, type=t.array(more + (1 if many else 0)) if more or many else t, many=many))
            if not self.at(")"):
                self.need(",")
        return out

    # ------------------------------------------------------------------------------------------------------------------ Anweisungen
    def block(self):
        line = self.line
        self.need("{")
        out = []
        while not self.take("}"):
            out.append(self.statement())
        return N("block", body=out, line=line)

    def local(self):
        """Eine Erklärung („int a = 1, b[]“), ohne Semikolon."""
        self.modifiers()
        t = self.type()
        if self.kind != "id":
            self.fail("Name erwartet")
        names = []
        while True:
            name = self.name()
            more = self.dims()
            if not self.at("=", ";", ",", ":", ")"):
                self.fail("keine Erklärung")
            value = self.initializer() if self.take("=") else None
            names.append((name, t.array(more) if more else t, value))
            if not self.take(","):
                return names

    def looks_local(self):
        if self.at("final", "@"):
            return True
        if self.kind != "id":
            return False
        start = self.i
        try:
            self.type()
            return self.kind == "id" and self.v != "instanceof" and self.ahead()[1] in ("=", ";", ":", ",", "[")
        except JavaError:
            return False
        finally:
            self.i = start

    def statement(self):
        line = self.line
        s = self._statement()
        s.line = line
        return s

    def _statement(self):
        if self.at("{"):
            return self.block()
        if self.take(";"):
            return N("empty")
        if self.kind == "id":
            v = self.v
            if v == "if":
                self.next()
                test = self.parens()
                yes = self.statement()
                no = self.statement() if self.take("else") else None
                return N("if", test=test, yes=yes, no=no)
            if v == "while":
                self.next()
                return N("while", test=self.parens(), body=self.statement())
            if v == "do":
                self.next()
                body = self.statement()
                self.need("while")
                test = self.parens()
                self.need(";")
                return N("do", body=body, test=test)
            if v == "for":
                return self.for_()
            if v == "switch":
                node = self.switch()
                if self.at("."):
                    self.fail("Schalter als Ausdruck am Zeilenanfang")
                self.take(";")
                return N("switch", on=node.on, arms=node.arms)
            if v == "return":
                self.next()
                value = None if self.at(";") else self.expression()
                self.need(";")
                return N("return", value=value)
            if v in ("break", "continue"):
                self.next()
                label = None if self.at(";") else self.name()
                self.need(";")
                return N(v, label=label)
            if v == "throw":
                self.next()
                value = self.expression()
                self.need(";")
                return N("throw", value=value)
            if v == "yield" and self.ahead()[1] not in ("=", ".", "("):
                self.next()
                value = self.expression()
                self.need(";")
                return N("yield", value=value)
            if v == "try":
                return self.try_()
            if v == "synchronized" and self.ahead()[1] == "(":
                self.next()
                self.parens()
                return self.block()
            if v == "assert":
                self.next()
                self.expression()
                if self.take(":"):
                    self.expression()
                self.need(";")
                return N("empty")
            if self.ahead()[1] == ":" and self.ahead(2)[1] != ":":
                label = self.next()
                self.next()
                return N("label", name=label, body=self.statement())
            start = self.i
            mods = self.modifiers()
            if self.is_type_declaration():
                return N("localtype", type=self.declaration(mods))
            self.i = start
        if self.looks_local():
            names = self.local()
            self.need(";")
            return N("local", names=names)
        value = self.expression()
        self.need(";")
        return N("expr", value=value)

    def parens(self):
        self.need("(")
        e = self.expression()
        self.need(")")
        return e

    def for_(self):
        self.next()
        self.need("(")
        start = self.i
        if self.looks_local():
            self.modifiers()
            t, name = self.type(), self.name()
            if self.take(":"):
                source = self.expression()
                self.need(")")
                return N("foreach", type=t, name=name, source=source, body=self.statement())
            self.i = start
            init = [N("local", names=self.local())]
        else:
            init = [] if self.at(";") else self.expressions()
        self.need(";")
        test = None if self.at(";") else self.expression()
        self.need(";")
        step = [] if self.at(")") else self.expressions()
        self.need(")")
        return N("for", init=init, test=test, step=step, body=self.statement())

    def expressions(self):
        out = [self.expression()]
        while self.take(","):
            out.append(self.expression())
        return out

    def try_(self):
        self.next()
        resources = []
        if self.take("("):
            while not self.take(")"):
                if self.looks_local():
                    resources += self.local()
                else:
                    resources.append(("", T("var"), self.expression()))
                self.take(";")
        body, catches, last = self.block(), [], None
        while self.take("catch"):
            self.need("(")
            self.modifiers()
            types = [self.type()]
            while self.take("|"):
                types.append(self.type())
            name = self.name()
            self.need(")")
            catches.append((types, name, self.block()))
        if self.take("finally"):
            last = self.block()
        return N("try", resources=resources, body=body, catches=catches, last=last)

    def switch(self):
        line = self.line
        self.need("switch")
        on = self.parens()
        self.need("{")
        arms = []
        while not self.take("}"):
            labels, guard, default = [], None, False
            arrow = False
            while self.at("case", "default"):          # mehrere „case A: case B:“ hintereinander gelten zusammen
                if self.next() == "default":
                    default = True
                else:
                    while True:
                        if self.at("default"):
                            self.next()
                            default = True
                        else:
                            labels.append(self.label())
                        if not self.take(","):
                            break
                    if self.take("when"):
                        guard = self.expression()
                if self.take("->"):
                    arrow = True
                    break
                self.need(":")
            if arrow:
                if self.at("{"):
                    body = self.block()
                elif self.at("throw"):
                    body = self.statement()
                else:
                    body = N("expr", value=self.expression(), line=self.line)
                    self.need(";")
                arms.append(N("arm", labels=labels, default=default, guard=guard, arrow=True, body=body))
            else:
                body = []
                while not self.at("case", "default", "}"):
                    body.append(self.statement())
                arms.append(N("arm", labels=labels, default=default, guard=guard, arrow=False, body=N("block", body=body, line=self.line)))
        return N("switch", on=on, arms=arms, line=line)

    def label(self):
        """Eine Marke: ein Wert, der Name einer Aufzählung – oder „Typ name“."""
        def pattern():
            start = self.i
            t = self.type()
            if self.kind == "id" and self.v != "when":
                return N("pattern", type=t, name=self.name())
            self.i = start
            raise JavaError("kein Muster")
        found = self.attempt(pattern)
        return found or self.ternary()

    # ------------------------------------------------------------------------------------------------------------------ Ausdrücke
    def initializer(self):
        return self.array_values() if self.at("{") else self.expression()

    def array_values(self):
        line = self.line
        self.need("{")
        out = []
        while not self.take("}"):
            out.append(self.initializer())
            if not self.at("}"):
                self.need(",")
        return N("array", values=out, type=None, line=line)

    def is_lambda(self):
        if self.kind == "id" and self.ahead()[1] == "->":
            return True
        if not self.at("("):
            return False
        depth, j = 0, self.i
        while j < len(self.t):
            v = self.t[j][1] if self.t[j][0] == "op" else ""
            if v == "(":
                depth += 1
            elif v == ")":
                depth -= 1
                if not depth:
                    return self.t[j + 1][1] == "->"
            elif v in (";", "{"):
                return False
            j += 1
        return False

    def expression(self):
        line = self.line
        if self.is_lambda():
            return self.lambda_()
        left = self.ternary()
        op = self.operator()
        if op in ASSIGN:
            self.i += self.width(op)
            value = self.initializer() if op == "=" and self.at("{") else self.expression()
            return N("assign", op=op, target=left, value=value, line=line)
        return left

    def lambda_(self):
        line, params = self.line, []
        if self.kind == "id":
            params = [(self.name(), None)]
        else:
            self.need("(")
            while not self.take(")"):
                self.modifiers()
                if self.ahead()[1] in (",", ")"):
                    params.append((self.name(), None))
                else:
                    t = self.type()
                    params.append((self.name(), t))
                self.take(",")
        self.need("->")
        body = self.block() if self.at("{") else self.expression()
        return N("lambda", params=params, body=body, line=line)

    def operator(self):
        """Der Operator an dieser Stelle; „>>“ und „>>>“ stehen als einzelne „>“ da (wegen „List<List<…>>“)."""
        if self.kind == "id":
            return "instanceof" if self.v == "instanceof" else ""
        if self.kind != "op":
            return ""
        v = self.v
        if v == ">":
            n, i = 1, self.i
            while self.t[i + 1][1] == ">" and self.t[i + 1][3] == self.t[i][3] + 1:
                n, i = n + 1, i + 1
            if n > 1:
                tail = ">=" if self.t[i + 1][1] == ">=" and self.t[i + 1][3] == self.t[i][3] + 1 else ""
                return ">" * n + ("" if not tail else ">=")
            if self.t[i + 1][1] == ">=" and self.t[i + 1][3] == self.t[i][3] + 1:
                return ">>="
        return v

    @staticmethod
    def width(op):
        if op in (">>", ">>>"):
            return len(op)
        if op in (">>=", ">>>="):
            return len(op) - 1
        return 1

    def ternary(self):
        line = self.line
        test = self.binary(0)
        if self.take("?"):
            yes = self.lambda_() if self.is_lambda() else self.ternary_branch()
            self.need(":")
            no = self.lambda_() if self.is_lambda() else self.ternary()
            return N("ternary", test=test, yes=yes, no=no, line=line)
        return test

    def ternary_branch(self):
        return self.expression()

    def binary(self, level):
        if level == len(BINARY):
            return self.unary()
        line = self.line
        left = self.binary(level + 1)
        while True:
            op = self.operator()
            if op not in BINARY[level] or op == "":
                return left
            self.i += self.width(op)
            if op == "instanceof":
                self.modifiers()
                t = self.type()
                name = self.name() if self.kind == "id" and self.v not in ("instanceof",) else None
                left = N("instanceof", value=left, type=t, name=name, line=line)
            else:
                left = N("binary", op=op, left=left, right=self.binary(level + 1), line=line)

    def unary(self):
        line = self.line
        if self.kind == "op":
            if self.v in ("!", "~", "-", "+", "++", "--"):
                op = self.next()
                return N("unary", op=op, value=self.unary(), line=line)
            if self.v == "(":
                cast = self.attempt(self.cast)
                if cast:
                    cast.line = line
                    return cast
        return self.postfix(self.primary())

    def cast(self):
        self.need("(")
        t = self.type()
        while self.take("&"):
            self.type()
        self.need(")")
        if t.name in PRIMITIVES and not t.dims:
            return N("cast", type=t, value=self.unary())
        if self.is_lambda():
            return N("cast", type=t, value=self.lambda_())
        if self.kind in ("str", "char", "text", "num") or self.kind == "id" and self.v != "instanceof" or self.at("(", "!", "~"):
            return N("cast", type=t, value=self.unary())
        raise JavaError("keine Umwandlung")

    def arguments(self):
        self.need("(")
        out = []
        while not self.take(")"):
            out.append(self.expression())
            if not self.at(")"):
                self.need(",")
        return out

    def primary(self):
        line, kind, v = self.line, self.kind, self.v
        if kind == "num":
            self.next()
            return number(v, line)
        if kind == "str":
            self.next()
            return N("literal", type=T("String"), value=v, line=line)
        if kind == "text":
            self.next()
            lines = v[3:-3].lstrip(" \t").lstrip("\n").split("\n")
            margin = min((len(x) - len(x.lstrip()) for x in lines if x.strip()), default=0)
            body = "\n".join(x[margin:].rstrip() for x in lines)
            return N("literal", type=T("String"), value='"' + body.replace('"', '\\"').replace("\n", "\\n") + '"', line=line)
        if kind == "char":
            self.next()
            return N("literal", type=T("char"), value=v, line=line)
        if v == "(":
            self.next()
            e = self.expression()
            self.need(")")
            return N("paren", value=e, line=line)
        if kind != "id":
            self.fail("Ausdruck erwartet")
        if v in ("true", "false"):
            self.next()
            return N("literal", type=T("boolean"), value=v, line=line)
        if v == "null":
            self.next()
            return N("literal", type=T("null"), value=v, line=line)
        if v == "switch":
            node = self.switch()
            return N("choose", on=node.on, arms=node.arms, line=line)
        if v == "new":
            return self.new()
        if v == "this":
            self.next()
            if self.at("("):
                return N("thiscall", args=self.arguments(), line=line)
            return N("this", line=line)
        if v == "super":
            self.next()
            if self.at("("):
                return N("supercall", args=self.arguments(), line=line)
            return N("super", line=line)
        if v in PRIMITIVES:
            t = self.type()
            if self.take("."):
                self.need("class")
                return N("classref", type=t, line=line)
            if self.take("::"):
                return N("ref", target=N("typename", type=t, line=line), name=self.next(), line=line)
            self.fail("Ausdruck erwartet")
        # „Foo[]::new“, „List<Foo>::of“
        start = self.i
        if self.ahead()[1] in ("[", "<", "."):
            def reference():
                t = self.type()
                if not (t.dims or t.args) or not self.take("::"):
                    raise JavaError("kein Verweis")
                return N("ref", target=N("typename", type=t, line=line), name=self.next(), line=line)
            found = self.attempt(reference)
            if found:
                return found
            self.i = start
        self.next()
        if self.at("("):
            return N("call", target=None, name=v, args=self.arguments(), line=line)
        return N("name", name=v, line=line)

    def postfix(self, e):
        while True:
            line = self.line
            if self.take("."):
                if self.at("<"):
                    self.type_args()
                if self.at("new"):
                    self.fail("inneres new")
                if self.take("class"):
                    e = N("classref", type=T(dotted(e)), line=line)
                    continue
                if self.take("this"):
                    e = N("outerthis", type=T(dotted(e)), line=line)
                    continue
                if self.take("super"):
                    e = N("super", line=line)
                    continue
                name = self.name()
                e = N("call", target=e, name=name, args=self.arguments(), line=line) if self.at("(") else N("member", target=e, name=name, line=line)
            elif self.at("["):
                self.next()
                index = self.expression()
                self.need("]")
                e = N("index", target=e, index=index, line=line)
            elif self.at("++", "--"):
                e = N("post", op=self.next(), value=e, line=line)
            elif self.take("::"):
                e = N("ref", target=e, name=self.next(), line=line)
            else:
                return e

    def new(self):
        line = self.line
        self.need("new")
        self.annotations()
        name = self.qualified()
        args = self.type_args() if self.at("<") else ()
        if self.at("["):
            sizes, more = [], 0
            while self.at("["):
                self.next()
                if self.take("]"):
                    more += 1
                else:
                    sizes.append(self.expression())
                    self.need("]")
            t = T(name, args, len(sizes) + more)
            if self.at("{"):
                values = self.array_values()
                values.type = t
                return values
            return N("newarray", type=t, sizes=sizes, line=line)
        values = self.arguments()
        body = None
        if self.at("{"):
            body = N("class", name="", mods=set(), params={}, components=[], extends=T(name, args), implements=[], constants=[], fields=[], methods=[], inits=[], types=[], line=line)
            self.body(body)
        return N("new", type=T(name, args), args=values, body=body, line=line)


def dotted(e) -> str:
    return e.name if e.k == "name" else dotted(e.target) + "." + e.name


def number(text: str, line: int) -> N:
    raw = text.replace("_", "")
    if raw[:2].lower() == "0x" and "p" in raw.lower():
        return N("literal", type=T("float" if raw[-1] in "fF" else "double"), value=float.fromhex(raw.rstrip("fFdD")), line=line)
    if raw[:2].lower() in ("0x", "0b"):
        kind = "long" if raw[-1] in "lL" else "int"
        return N("literal", type=T(kind), value=int(raw.rstrip("lL"), 0), line=line)
    last = raw[-1]
    if last in "lL":
        return N("literal", type=T("long"), value=int(raw[:-1]), line=line)
    if last in "fF":
        return N("literal", type=T("float"), value=float(raw[:-1]), line=line)
    if last in "dD" or "." in raw or "e" in raw.lower():
        return N("literal", type=T("double"), value=float(raw.rstrip("dD")), line=line)
    return N("literal", type=T("int"), value=int(raw), line=line)


def parse(text: str) -> N:
    return Parser(text).unit()
