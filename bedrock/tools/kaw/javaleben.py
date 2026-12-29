"""Übersetzt auch die Klassen der Java-Mod, in denen etwas lebt – die Herrscher, die Truppen, ihre Attacken –, in JavaScript für die Scripts des Pakets.

    leben = Leben(sources, API, parents={"RealmLordEntity": …}, skip=…, replace=…)
    text = leben.module([...])

Der Übersetzer für die Baumeister (javajs.py) kennt nur, was rechnet und Blöcke setzt. Diese Klassen reden mit dem Spiel: mit Wesen, Welt, Klängen, Teilchen. Dafür
gibt es in bp/scripts/war/reich/ von Hand geschriebene Gegenstücke mit denselben Namen (`Vec3`, `LivingEntity`, `ServerLevel` …). Welche Methoden sie haben und was die
liefern, steht in einer Tabelle (`API` in reichskampf.py) – mehr braucht der Übersetzer nicht. Was dort fehlt, ist ein Fehler beim Bauen, nie einer im Spiel.

Zeilen der Tabelle:
    class ServerPlayer < Player          eine Klasse der Gegenstücke und die, von der sie erbt
      getX getY getZ : double            Methoden und was sie liefern; „num“: der gemeinsame Typ der Angaben, „T“: der Typ aus der Klammer der Klasse
      forEach(Consumer<T>) : void        mit Angaben, wo ein Lambda hineingeht
      .random : RandomSource             ein Feld
    static Mth                           nur feste Methoden und Werte
    const SoundEvents : SoundEvent       jeder großgeschriebene Name gibt so etwas; welche vorkommen, steht danach in `used`"""
import json
import re
from collections import Counter, defaultdict

from .javajs import BOOL, DOUBLE, FUNCTIONS, INT, LISTS, MAPS, NULL, NUMBERS, OBJECT, SETS, STRING, VOID, WHOLE, Info, Scope, TranslateError, Translator, dotted_type, path_of
from .javaparse import N, T, Parser

FUNCTIONS.setdefault("BinaryOperator", ("apply", -1))
FUNCTIONS.setdefault("ToIntBiFunction", ("applyAsInt", INT))


def type_of(text: str) -> T:
    return Parser(text.strip()).type()


class Api:
    """Eine Klasse der Tabelle."""

    def __init__(self, name, parent, kind, generics):
        self.name, self.parent, self.kind, self.generics, self.js = name, parent, kind, generics, name.replace(".", "_")
        self.methods, self.fields, self.takes = {}, {}, {}


def table(text: str) -> dict:
    out, now = {}, None
    for raw in text.splitlines():
        line = raw.split("#")[0].rstrip()
        if not line.strip():
            continue
        if not line.startswith(" "):
            m = re.match(r"(class|static|const) ([\w.]+)(?:<([\w, ]+)>)?(?: < (\w+))?(?: : (.+))?$", line)
            if not m:
                raise ValueError(f"Tabelle: {line}")
            now = out[m[2]] = Api(m[2], m[4], m[1], [g.strip() for g in (m[3] or "").split(",") if g.strip()])
            if m[1] == "const":
                now.value = type_of(m[5])
            continue
        names, _, result = line.strip().rpartition(" : ")
        value = result.strip()
        if names.startswith("."):
            for name in names.split():
                now.fields[name.strip(".")] = type_of(value)
            continue
        m = re.match(r"(\w+)\((.*)\)$", names)
        if m:
            now.methods[m[1]] = value
            now.takes[m[1]] = [type_of(x) if x.strip() != "_" else None for x in split(m[2])]
        else:
            for name in names.split():
                now.methods[name] = value
    return out


def split(text) -> list:
    """Teilt an Kommas, aber nicht in spitzen Klammern."""
    out, depth, start = [], 0, 0
    for i, c in enumerate(text + ","):
        depth += (c == "<") - (c == ">")
        if c == "," and not depth:
            out.append(text[start:i].strip())
            start = i + 1
    return [x for x in out if x]


class Leben(Translator):
    def __init__(self, sources, api: str, skip=None, only=None, replace=None, survey=False):
        super().__init__(sources, skip=skip, only=only, replace=replace)
        self.api, self.used, self.survey, self.wrong, self.asked = table(api), defaultdict(set), survey, [], defaultdict(set)

    # ------------------------------------------------------------------------------------------------------------------ Typen
    def resolve(self, t):
        if t is None:
            return None
        parts = t.name.split(".")
        name = parts[-1]
        if not self.find_class(t.name if parts[0] not in ("net", "java", "io", "org") else name):
            for known in (t.name, ".".join(parts[-2:]), name, *(k for k in self.api if k.endswith("." + name))):
                if known in self.api:
                    return T(known, [self.resolve(a) for a in t.args], t.dims)
        return super().resolve(t)

    def line(self, name):
        """Eine Klasse der Tabelle und alle über ihr."""
        while name in self.api:
            yield self.api[name]
            name = self.api[name].parent

    def outer_parent(self, info):
        """Die erste Klasse über einer übersetzten, die in der Tabelle steht."""
        while info and info.node.extends:
            up = self.find_class(info.node.extends.name)
            if not up:
                return info.node.extends.name.split(".")[-1]
            info = up
        return None

    def is_a(self, name, wanted) -> bool:
        info = self.classes.get(name)
        while info:
            if info.js == wanted:
                return True
            if not info.node.extends:
                return False
            up = self.find_class(info.node.extends.name)
            name, info = info.node.extends.name.split(".")[-1], up
        return any(a.name == wanted for a in self.line(name))

    def pick(self, n, group):
        fitting = [m for m in group if len(m.params) == len(n.args) or m.params and m.params[-1].many and len(n.args) >= len(m.params) - 1]
        exact = [m for m in fitting if not (m.params and m.params[-1].many)]
        fitting = exact or fitting
        if not fitting:
            self.fail(n, f"keine passende Methode {n.name}/{len(n.args)}")
        if len(fitting) == 1:
            return fitting[0]
        given = [None if a.k in ("lambda", "ref") else self.typed(a, None)[1] for a in n.args]
        order = ["byte", "short", "char", "int", "long", "float", "double"]

        def score(m):
            points = 0
            for p, g in zip(m.params, given):
                t = self.resolve_in(m.owner, p.type)
                if g is None or g == NULL:
                    continue
                if t == g:
                    points += 5
                elif t.name in NUMBERS and g.name in NUMBERS:
                    points += 2 if order.index(t.name) >= order.index(g.name) else -9
                elif self.is_a(g.name, t.name):
                    points += 4
                elif t.name in LISTS and g.name in LISTS or t.name == "Object":
                    points += 1
                else:
                    points -= 9
            return points
        return max(fitting, key=score)

    # ------------------------------------------------------------------------------------------------------------------ Klassen
    def class_(self, info):
        if info.outer and info.name in self.skip.get(info.outer.js, ()):
            return ""
        return super().class_(info)

    def class_body(self, info):
        """Wie im Übersetzer für Baumeister, nur darf eine Klasse von einem Gegenstück erben, und mit `survey` bricht nichts ab: Dann steht in `wrong`, was fehlt."""
        node, lines, up = info.node, [], info.node.extends
        parent = self.find_class(up.name).js if up and self.find_class(up.name) else up.name.split(".")[-1] if up else None
        head = f"export class {info.js}" + (f" extends {parent}" if parent else "") + " {"
        makers = [m for m in node.methods if m.k == "constructor" and self.wanted(info, "<init>")]
        own = [f for f in node.fields if "static" not in f.mods and node.k != "interface" and f.name not in self.skip.get(info.js, ())]
        if node.k == "record":
            self.scope, self.hoisted = Scope(), []
            args = [self.declare(p.name, self.resolve(p.type)) for p in node.components]
            body = []
            for m in makers:
                if m.compact:
                    body += self.statements(m.body.body)
            lines += [f"constructor({', '.join(args)}) {{", *body, *(f"this.{info.fields[p.name].js} = {a};" for p, a in zip(node.components, args)), "}"]
        elif node.k != "interface":
            whole = [m for m in makers if not self.delegates(m)]
            if len(whole) > 1:
                whole = [max(whole, key=lambda m: len(m.params))]
            maker = whole[0] if whole else None
            self.scope, self.hoisted = Scope(), []
            args = [self.declare(p.name, self.resolve(p.type)) for p in maker.params] if maker else ["...given$"] if parent else []
            body, stmts, start = [], maker.body.body if maker else [], []
            if stmts and stmts[0].k == "expr" and stmts[0].value.k == "supercall":
                start = [f"super({', '.join(self.expr(a)[0] for a in stmts[0].value.args)});"]
                stmts = stmts[1:]
            elif parent:
                start = ["super(...given$);" if not maker else "super();"]
            if node.k == "enum":
                args = ["name$", "ordinal$", *args]
                start += ["this.name$ = name$;", "this.ordinal$ = ordinal$;"]

            def fields():
                for f in own:
                    t = self.resolve(f.type)
                    if f.value is not None or not (maker and "final" in f.mods):
                        body.append(f"this.{f.js} = {self.convert(*self.typed(f.value, t), t) if f.value is not None else self.default(t)};")
            self.trying(info, "Felder", fields)
            rest = self.trying(info, "Bau", lambda: self.statements(stmts)) or []
            hoist = [f"let {', '.join(dict.fromkeys(self.hoisted))};"] if self.hoisted else []
            if args or start or body or rest:
                lines += [f"constructor({', '.join(args)}) {{", *start, *hoist, *body, *rest, "}"]
        for m in node.methods:
            if m.k == "method" and m.body is not None and self.wanted(info, m.name) and self.wanted(info, m.js):
                lines += self.trying(info, m.js, lambda m=m: self.method(info, m)) or [f"{m.js}() {{ throw new Error('nicht übersetzt: {m.js}'); }}"]
        if node.k == "enum":
            lines += ["name() { return this.name$; }", "ordinal() { return this.ordinal$; }", "toString() { return this.name$; }",
                      f"static values() {{ return {info.js}.VALUES$; }}", f"static valueOf(name) {{ return {info.js}[name]; }}"]
        lines.append("}")
        self.scope, self.hoisted, after = Scope(), [], []
        for i, c in enumerate(node.constants):
            made = self.trying(info, c.name, lambda c=c: self.maker_arguments(c, info, c.args))
            after.append(f"{info.js}.{c.name} = new {info.js}({', '.join([json.dumps(c.name), str(i), *(made or ())])});")
        if node.k == "enum":
            after.append(f"{info.js}.VALUES$ = [{', '.join(f'{info.js}.{c.name}' for c in node.constants)}];")
        statics = [("field", f) for f in node.fields if "static" in f.mods or node.k == "interface"] + [("init", i) for i in node.inits if i.static]
        for what, f in sorted(statics, key=lambda x: x[1].line):
            if what == "init":
                after += self.trying(info, "static", lambda f=f: ["{", *self.statements(f.body.body), "}"]) or []
            elif f.name not in self.skip.get(info.js, ()):
                def one(f=f):
                    t = self.resolve(f.type)
                    return [f"{info.js}.{f.js} = {self.convert(*self.typed(f.value, t), t) if f.value is not None else self.default(t)};"]
                after += self.trying(info, f.name, one) or []
        if self.hoisted:
            after.insert(0, f"let {', '.join(dict.fromkeys(self.hoisted))};")
        return "\n".join([head, *("  " + x for x in lines[:-1]), "}", *after])

    def trying(self, info, what, run):
        if not self.survey:
            return run()
        try:
            return run()
        except (TranslateError, AttributeError, TypeError, KeyError, IndexError, ValueError) as error:
            self.wrong.append(f"{info.js}.{what}: {type(error).__name__ if not isinstance(error, TranslateError) else ''} {error}")
            return None

    def method(self, info, m):
        lines = super().method(info, m)
        # (überdeckt eine Methode eine des Gegenstücks, heißt sie wie dort, auch wenn es sie hier mehrfach gibt)
        return lines

    # ------------------------------------------------------------------------------------------------------------------ Ausdrücke
    def block_of(self, n):
        return None

    def is_type(self, n):
        if n.k == "name":                                                  # „ANSGAR“ in der Aufzählung selbst ist ein Wert, keine Klasse
            c = self.cls
            while c:
                if n.name in c.constants:
                    return None
                c = c.outer
        if n.k == "typename":
            return n.type.name
        found = super().is_type(n)
        text = path_of(n) if not found and n.k == "member" else None
        return text if text in self.api else found

    def label(self, node, t):
        if node.k == "name" and t and t.name in self.api and not self.info(t):
            return f"{self.api[t.name].js}.{node.name}"
        return super().label(node, t)

    def x_outerthis(self, n):
        return "this", T(self.cls.js), 20

    def x_classref(self, n):
        name = self.resolve(n.type).name
        return (self.api[name].js if name in self.api else name), T("Class", [T(name)]), 20

    def x_literal(self, n):
        if n.type.name == "long" and abs(n.value) > 2 ** 31:
            return str(n.value % 2 ** 53), n.type, 20
        return super().x_literal(n)

    def x_name(self, n):
        found = self.scope.find(n.name) or self.field_of(n.name)
        if not found:
            c = self.cls
            while c:
                for api in self.line(self.outer_parent(c) or ""):
                    if n.name in api.fields:
                        return f"this.{n.name}", api.fields[n.name], 20
                c = c.outer
        return super().x_name(n)

    def x_member(self, n):
        holder = self.is_type(n.target)
        if holder and not self.find_class(holder):
            short = holder.split(".")[-1]
            api = self.api.get(holder) or self.api.get(self.resolve(T(holder)).name)
            if api:
                if api.kind == "const":
                    self.used[api.name].add(n.name)
                    return f"{api.js}.{n.name}", api.value, 20
                for up in self.line(api.name):
                    if n.name in up.fields:
                        return f"{api.js}.{n.name}", up.fields[n.name], 20
                self.fail(n, f"{api.name}.{n.name} fehlt in der Tabelle")
            if short == "Long":
                return {"MIN_VALUE": "-4e15", "MAX_VALUE": "4e15"}[n.name], T("long"), 16
            if short == "Double":
                return {"MAX_VALUE": "1e300"}[n.name], DOUBLE, 20
            if short == "Float":
                return {"MAX_VALUE": "1e30"}[n.name], T("float"), 20
        if not holder:
            code, t, prec = self.expr(n.target)
            if t and not t.dims:
                name = t.name
                if self.classes.get(name):
                    info = self.classes[name]
                    while info:
                        if n.name in info.fields:
                            f = info.fields[n.name]
                            return f"{self.wrap(code, prec, 18)}.{f.js}", self.resolve_in(info, f.type), 20
                        up = info.node.extends and self.find_class(info.node.extends.name)
                        name = info.node.extends.name.split(".")[-1] if info.node.extends else ""
                        info = up
                for api in self.line(name):
                    if n.name in api.fields:
                        return f"{self.wrap(code, prec, 18)}.{n.name}", self.bound(api.fields[n.name], api, t), 20
                if not self.classes.get(t.name):
                    self.fail(n, f"{t.name}.{n.name} fehlt in der Tabelle (Feld)")
        return super().x_member(n)

    def bound(self, t, api, holder):
        """„T“ in der Tabelle ist, was am Typ in spitzen Klammern steht."""
        if t is None or not api.generics:
            return t
        if t.name in api.generics:
            i = api.generics.index(t.name)
            return holder.args[i] if i < len(holder.args) else OBJECT
        return T(t.name, [self.bound(a, api, holder) for a in t.args], t.dims)

    def x_instanceof(self, n):
        name = self.resolve(n.type).name
        if self.find_class(n.type.name):
            return super().x_instanceof(n)
        if name not in self.api:
            self.fail(n, f"instanceof {name} fehlt in der Tabelle")
        code, t, prec = self.expr(n.value)
        if n.name:
            self.hoisted.append(n.name)
            scope = self.scope
            while scope.outer:
                scope = scope.outer
            scope.names[n.name] = (n.name, T(name, n.type.args))
            return f"({n.name} = {code}) instanceof {self.api[name].js}", BOOL, 12
        return f"{self.wrap(code, prec, 13)} instanceof {self.api[name].js}", BOOL, 12

    def x_new(self, n):
        t = self.resolve(n.type)
        if not self.info(t) and t.name in self.api:
            if n.body:
                self.fail(n, "Klasse an Ort und Stelle")
            args = [self.wrap(*pick2(self.typed(a, None)), 3) for a in n.args]
            self.asked[t.name].add(f"new/{len(args)}")
            return f"new {self.api[t.name].js}({', '.join(args)})", t, 20
        if t.name == "WeakHashMap":
            return "new WeakMap()", T("Map", t.args), 20
        if t.name in ("LinkedHashSet", "HashSet") and n.args and self.expr(n.args[0])[1].name in LISTS | SETS:
            return f"new Set({self.expr(n.args[0])[0]})", t, 20
        if t.name.endswith("Exception"):
            return f"new Error({', '.join(self.expr(a)[0] for a in n.args[:1])})", t, 20
        return super().x_new(n)

    def x_ref(self, n):
        holder = self.is_type(n.target)
        if holder and not self.find_class(holder) and self.resolve(T(holder)).name in self.api:
            return f"(x$, ...a$) => x$.{n.name}(...a$)", OBJECT, 3
        if n.target.k == "typename":
            n = N("ref", target=N("name", name=n.target.type.name, line=n.line), name=n.name, line=n.line)
        return super().x_ref(n)

    def x_assign(self, n, plain=False):
        if n.op == "=" or self.expr(n.target)[1].name != "long":
            return super().x_assign(n, plain)
        target, t, _ = self.expr(n.target)
        return f"{target} {n.op} {self.wrap(*pick2(self.expr(n.value)), 3)}", t, 3

    def x_binary(self, n):
        """Spielzeiten sind hier gewöhnliche Zahlen, kein „long“, das überläuft."""
        if n.op in ("+", "-", "*"):
            (a, ta, pa), (b, tb, pb) = self.expr(n.left), self.expr(n.right)
            if ta and tb and "long" in (ta.name, tb.name) and ta.name in NUMBERS and tb.name in NUMBERS:
                level = 15 if n.op == "*" else 14
                return f"{self.wrap(a, pa, level)} {n.op} {self.wrap(b, pb, level + 1)}", self.promote(ta, tb), level
        return super().x_binary(n)

    # ------------------------------------------------------------------------------------------------------------------ Aufrufe
    def result(self, api, name, holder, given):
        value = api.methods[name]
        if value == "num":
            return self.common([t for _, t, _ in given]) or DOUBLE
        if value == "this":
            return holder
        if value == "A":                                                   # was in den spitzen Klammern der ersten Angabe steht
            return given[0][1].args[0]
        t = self.bound(type_of(value), api, holder)
        if t.name == "C":                                                  # das Wesen, dessen Klasse in der ersten Angabe steht
            t = given[0][1].args[0]
        if t.args and t.args[0].name == "C":
            t = T(t.name, [given[0][1].args[0]])
        return t

    def foreign(self, n, code, t):
        """Ein Aufruf an einem Gegenstück; nichts, wenn die Tabelle die Methode nicht kennt."""
        name = t.name
        for api in self.line(name):
            if n.name in api.methods:
                self.asked[api.name].add(f"{n.name}/{len(n.args)}")
                takes, given = api.takes.get(n.name, ()), []
                for i, a in enumerate(n.args):
                    wanted = takes[i] if i < len(takes) else None
                    if wanted is not None:
                        wanted = self.bound(wanted, api, t)
                        if i and wanted.args and wanted.args[0].name == "C":
                            wanted = T(wanted.name, [given[0][1].args[0], *wanted.args[1:]])
                    given.append(self.typed(a, wanted))
                kind = self.result(api, n.name, t, given)
                return f"{code}.{n.name}({', '.join(self.wrap(c, p, 3) for c, _, p in given)})", None if kind.name == "Object" else kind, 20
        return None

    def x_call(self, n, plain=False):
        if n.target is None:
            c = self.cls
            while c:
                if self.own_method(c, n.name):
                    return self.own_call(n, c, "this")
                up = self.outer_parent(c)
                found = self.foreign(n, "this", T(up)) if up else None
                if found:
                    return found
                c = c.outer
            return super().x_call(n, plain)
        if n.target.k == "super":
            up = self.outer_parent(self.cls)
            found = self.foreign(n, "super", T(up)) if up else None
            if found:
                return found
            self.fail(n, f"{up}.{n.name} fehlt in der Tabelle (super)")
        holder = self.is_type(n.target)
        if holder and not self.find_class(holder):
            api = self.api.get(self.resolve(T(holder)).name)
            if api:
                found = self.foreign(n, api.js, T(api.name))
                if found:
                    return found
                if api.kind != "const" or n.name != "values":
                    self.fail(n, f"{api.name}.{n.name} fehlt in der Tabelle")
        if not holder:
            code, t, prec = self.expr(n.target)
            if t is None:
                self.fail(n, f".{n.name}() an Unbekanntem ({code})")
            if not t.dims and not (t.name in FUNCTIONS and n.name == FUNCTIONS[t.name][0]):
                info = self.classes.get(t.name)
                if n.name == "equals" and info and not self.own_method(info, "equals"):      # (Aufzählungen und Klassen ohne eigenes: dasselbe Ding)
                    return f"{self.wrap(code, prec, 11)} === {self.wrap(*pick2(self.expr(n.args[0])), 11)}", BOOL, 10
                if info and not self.own_method(info, n.name) and self.outer_parent(info):
                    found = self.foreign(n, self.wrap(code, prec, 18), T(self.outer_parent(info)))
                    if found:
                        return found
                if t.name in self.api:
                    found = self.foreign(n, self.wrap(code, prec, 18), t)
                    if found:
                        return found
                    if n.name == "equals":
                        return f"J.same({code}, {self.expr(n.args[0])[0]})", BOOL, 20
                    self.fail(n, f"{t.name}.{n.name} fehlt in der Tabelle")
        return super().x_call(n, plain)

    def static_call(self, n, holder):
        short = holder.split(".")[-1]
        if short == "Math" and n.name in ("max", "min", "abs", "round", "clamp", "copySign", "toDegrees", "floorMod", "ceil"):
            given = [self.typed(a, None) for a in n.args]
            codes = [self.wrap(c, p, 3) for c, _, p in given]
            if n.name == "copySign":
                return f"J.copySign({', '.join(codes)})", DOUBLE, 20
            if n.name in ("max", "min", "abs", "clamp"):
                return (f"J.clamp({', '.join(codes)})" if n.name == "clamp" else f"Math.{n.name}({', '.join(codes)})"), self.common([t for _, t, _ in given]), 20
        if short in ("Integer", "Long", "Double", "Float") and n.name in ("compare", "signum", "max", "min"):
            codes = [self.wrap(*pick2(self.typed(a, None)), 15) for a in n.args]
            if n.name == "compare":
                return f"{codes[0]} - {codes[1]}", INT, 14
            return f"Math.{'sign' if n.name == 'signum' else n.name}({', '.join(codes)})", INT, 20
        if short == "Comparator" and n.name in ("comparingDouble", "comparingInt", "comparing"):
            element = getattr(self, "sorting", None)
            code, _, prec = self.typed(n.args[0], T("ToDoubleFunction", [element or OBJECT]))
            return f"J.by({code})", OBJECT, 20
        if short in ("Map",) and n.name in ("copyOf", "of"):
            if n.name == "copyOf":
                return f"new Map({self.expr(n.args[0])[0]})", self.expr(n.args[0])[1], 20
            pairs = [self.typed(a, None) for a in n.args]
            t = T("Map", [pairs[0][1], self.common([p[1] for p in pairs[1::2]])]) if pairs else T("Map")
            return f"new Map([{', '.join(f'[{pairs[i][0]}, {pairs[i + 1][0]}]' for i in range(0, len(pairs), 2))}])", t, 20
        return super().static_call(n, holder)

    def collection(self, n, code, t, plain):
        name, args, element = n.name, n.args, t.args[0] if t.args else None
        self.sorting = element

        def fn(kind):
            return self.wrap(*pick2(self.typed(args[0], T(kind, [element, OBJECT]))), 3)
        if t.name in MAPS:
            value = t.args[1] if len(t.args) > 1 else None
            if name == "getOrDefault":
                return f"J.getOrDefault({code}, {', '.join(self.wrap(*pick2(self.typed(a, None)), 3) for a in args)})", value, 20
            if name == "entrySet":
                return f"[...{code}.entries()].map(J.entry)", T("List", [T("Entry", [element, value])]), 20
            if name in ("isEmpty", "size"):
                return (f"{code}.size === 0", BOOL, 11) if name == "isEmpty" else (f"{code}.size", INT, 20)
            if name == "merge":
                return f"J.merge({code}, {', '.join(self.wrap(*pick2(self.typed(a, T('BinaryOperator', [value, value, value]) if a.k == 'lambda' else None)), 3) for a in args)})", value, 20
            if name == "putIfAbsent":
                return f"J.putIfAbsent({code}, {', '.join(self.wrap(*pick2(self.typed(a, None)), 3) for a in args)})", value, 20
        if name == "removeIf" and t.name in SETS:
            return f"J.removeIfSet({code}, {fn('Predicate')})", BOOL, 20
        if name == "iterator":
            return f"J.iterator({code})", T("Iterator", [element]), 20
        if name in ("mapToDouble", "mapToInt"):
            return f"[...{code}].map({fn('ToDoubleFunction')})", T("List", [DOUBLE if name == "mapToDouble" else INT]), 20
        if name in ("sum",):
            return f"{code}.reduce((a$, b$) => a$ + b$, 0)", element or DOUBLE, 20
        if name in ("min", "max") and not args:
            return f"J.{name}Of({code})", T("Optional", [element]), 20
        if name in ("min", "max"):
            return f"J.{name}By({code}, {fn('Comparator')})", T("Optional", [element]), 20
        if name == "findFirst":
            return f"J.optional({code}[0])", T("Optional", [element]), 20
        if name == "count":
            return f"{code}.length", INT, 20
        if name == "sorted":
            return f"[...{code}].sort({fn('Comparator') if args else ''})", t, 20
        if name == "limit":
            return f"{code}.slice(0, {self.expr(args[0])[0]})", t, 20
        if name in ("anyMatch", "allMatch", "noneMatch", "forEach", "removeIf", "filter") and t.name not in MAPS and args[0].k == "ref":
            js = {"anyMatch": "some", "allMatch": "every", "noneMatch": "some"}.get(name, name)
            if name == "removeIf":
                return f"J.removeIf({code}, {fn('Predicate')})", BOOL, 20
            text = f"{code}.{js}({fn('Predicate')})"
            return (f"!{text}", BOOL, 16) if name == "noneMatch" else (text, t if name == "filter" else VOID if name == "forEach" else BOOL, 20)
        if name == "addAll" and t.name in LISTS:
            return f"{code}.push(...{self.wrap(*pick2(self.expr(args[0])), 3)})", BOOL, 20
        if name == "sort" and t.name in LISTS:
            return f"{code}.sort({fn('Comparator')})", VOID, 20
        return super().collection(n, code, t, plain)

    def string(self, n, code):
        if n.name in ("hashCode",):
            return f"J.hash({code})", INT, 20
        if n.name == "indexOf":
            return f"{code}.indexOf({self.expr(n.args[0])[0]})", INT, 20
        return super().string(n, code)

    def statement(self, s):
        if s.k == "foreach":                                               # auch über Map.entrySet() und Iterable
            code, t, _ = self.expr(s.source)
            if t is not None and t.name == "Iterable":
                self.inner()
                try:
                    name = self.declare(s.name, self.resolve(s.type) if s.type.name != "var" else t.args[0])
                    return [f"for (let {name} of {code}) {{", *self.indented(s.body), "}"]
                finally:
                    self.leave()
        if s.k == "try" and s.last and not s.resources:
            return ["try {", *self.indented(s.body), "} finally {", *self.indented(s.last), "}"]
        return super().statement(s)


def pick2(value) -> tuple:
    """Code und Bindung aus (Code, Typ, Bindung)."""
    return value[0], value[2]


def counted(wrong) -> Counter:
    return Counter(re.sub(r"^.*?: +", "", w.split(" Zeile ")[-1]) for w in wrong)
