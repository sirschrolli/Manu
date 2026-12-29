"""Übersetzt reine Rechen- und Baumeisterklassen der Java-Mod in JavaScript für die Scripts des Pakets.

    out = Translator(sources, skip={"DungeonFurnisher": {"mobs"}}, only={"DungeonTraps": {"layout"}})
    text = out.module(["DungeonPlan"], header="import …")

Gedacht für Klassen, die nur rechnen und Blöcke setzen (Grundrisse, Räume, Einrichtung). Was sie von Minecraft brauchen (Direction, BlockPos,
Blockzustände, der Bauhelfer …), stellt von Hand geschriebenes JavaScript bereit; hier steht nur, welche Typen dessen Methoden liefern.

Worauf es ankommt: Java teilt ganze Zahlen ohne Rest, „long“ läuft über, Methoden dürfen gleich heißen (überladen) und wie Felder heißen. Darum
kennt der Übersetzer zu jedem Ausdruck den Typ. Was er nicht kennt, ist ein Fehler beim Bauen, nie ein stiller Unterschied im Spiel.
  long        rechnet mit 32 Bit: Gleicher Zufall wie in Java ist nicht verlangt, nur dieselben Regeln
  List, Deque sind Felder von JavaScript, Map und Set die von JavaScript
  Blöcke      „Blocks.STONE“ -> B.stone, „ModBlocks.RIME_STONE.stairs().get()“ -> M.rime_stone_stairs (die Tabelle dazu baut dungeon.py)"""
from __future__ import annotations

import json
import re

from . import javaparse
from .javaparse import N, T

INT, LONG, FLOAT, DOUBLE, BOOL, CHAR, STRING, VOID, NULL, OBJECT = (T(n) for n in ("int", "long", "float", "double", "boolean", "char", "String", "void", "null", "Object"))
WHOLE = {"int", "long", "byte", "short", "char"}
NUMBERS = WHOLE | {"float", "double"}
BOXES = {"Integer": "int", "Long": "long", "Float": "float", "Double": "double", "Boolean": "boolean", "Byte": "byte", "Short": "short", "Character": "char"}
RESERVED = {"in", "function", "var", "let", "arguments", "delete", "typeof", "with", "await", "export", "eval", "of", "debugger", "async", "undefined", "B", "M", "J"}
LISTS = {"List", "ArrayList", "ArrayDeque", "Deque", "Queue", "Collection", "Iterable", "Stream", "LinkedList", "SequencedCollection"}
MAPS = {"Map", "EnumMap", "HashMap", "LinkedHashMap", "TreeMap", "ConcurrentHashMap", "ConcurrentMap"}
SETS = {"Set", "HashSet", "LinkedHashSet", "EnumSet"}
#: Schnittstellen mit einer Methode: ihr Name und was sie liefert (-1: das letzte Typargument)
FUNCTIONS = {"Predicate": ("test", BOOL), "BiPredicate": ("test", BOOL), "IntPredicate": ("test", BOOL), "Supplier": ("get", -1), "Function": ("apply", -1),
             "BiFunction": ("apply", -1), "Consumer": ("accept", VOID), "BiConsumer": ("accept", VOID), "Runnable": ("run", VOID), "IntFunction": ("apply", -1),
             "UnaryOperator": ("apply", -1), "IntUnaryOperator": ("applyAsInt", INT), "BooleanSupplier": ("getAsBoolean", BOOL), "ToIntFunction": ("applyAsInt", INT),
             "IntSupplier": ("getAsInt", INT), "ToDoubleFunction": ("applyAsDouble", DOUBLE)}
#: Aufzählungen von Minecraft, die im JavaScript nur Wörter sind
WORDS = {"Half", "SlabType", "DoubleBlockHalf", "StairsShape", "BedPart", "DyeColor", "AttachFace", "DoorHingeSide", "WallSide", "ChestType", "Axis", "BellAttachType", "Pose",
         "EquipmentSlot", "Operation", "Attributes", "DataComponents", "EntitySpawnReason", "Rotation"}
#: Klassen von Minecraft, deren Großgeschriebenes Blockeigenschaften sind: „StairBlock.FACING“ -> "facing"
PROPERTY_HOLDER = re.compile(r"(Block|BlockStateProperties)$")
#: Verzeichnisse der Mod mit Blöcken; der Name des Feldes ist die Kennung (Ausnahmen in `names`)
REGISTRIES = {"ModBlocks", "Secrets", "Dungeons", "ClockTower", "Mirrors", "NestGear", "FungalGear", "ClockworkGear", "ShadowBlocks", "TempleGear"}
COPPER = {"unaffected": "", "exposed": "exposed_", "weathered": "weathered_", "oxidized": "oxidized_"}

#: Was die Methoden der Helfer liefern: Typ -> {Methode: Typ}
SHIMS = {
    "RandomSource": {"nextInt": INT, "nextFloat": FLOAT, "nextDouble": DOUBLE, "nextBoolean": BOOL, "nextLong": LONG, "nextGaussian": DOUBLE, "fork": T("RandomSource")},
    "BlockPos": {"getX": INT, "getY": INT, "getZ": INT, "above": T("BlockPos"), "below": T("BlockPos"), "offset": T("BlockPos"), "relative": T("BlockPos"), "immutable": T("BlockPos"),
                 "north": T("BlockPos"), "south": T("BlockPos"), "east": T("BlockPos"), "west": T("BlockPos"), "equals": BOOL, "distSqr": DOUBLE, "distManhattan": INT, "asLong": LONG},
    "Direction": {"getStepX": INT, "getStepY": INT, "getStepZ": INT, "getOpposite": T("Direction"), "getClockWise": T("Direction"), "getCounterClockWise": T("Direction"), "getAxis": T("Axis"),
                  "toYRot": FLOAT, "get2DDataValue": INT, "ordinal": INT, "getSerializedName": STRING, "getName": STRING, "getAxisDirection": OBJECT},
    "BlockState": {"isAir": BOOL, "is": BOOL, "setValue": T("BlockState"), "getValue": OBJECT, "hasProperty": BOOL, "liquid": BOOL, "getBlock": T("Block"), "isSolid": BOOL,
                   "isCollisionShapeFullBlock": BOOL, "isFaceSturdy": BOOL, "getFluidState": OBJECT, "isSolidRender": BOOL},
    "Block": {"defaultBlockState": T("BlockState")},
    "VillageBuilder": {"set": VOID, "setWorld": VOID, "get": T("BlockState"), "fill": VOID, "air": VOID, "ring": VOID, "chance": BOOL, "noise": FLOAT, "door": VOID, "bed": VOID, "ladder": VOID,
                       "hangingLantern": VOID, "hang": VOID, "chest": VOID, "world": T("BlockPos"), "finish": VOID, "spawn": VOID, "here": BOOL, "inside": BOOL, "join": VOID, "stairs": T("BlockState"),
                       "slab": T("BlockState")},
    "BitSet": {"get": BOOL, "set": VOID, "clear": VOID, "cardinality": INT},
    "BoundingBox": {"minX": INT, "minY": INT, "minZ": INT, "maxX": INT, "maxY": INT, "maxZ": INT, "isInside": BOOL},
    "Vec3": {"x": DOUBLE, "y": DOUBLE, "z": DOUBLE},
    # ein Wesen, das erst mit dem fertigen Raum erscheint: hier nur seine Beschreibung
    "Mob": {"addTag": VOID, "getAttribute": T("Attribute"), "setHealth": VOID, "getMaxHealth": FLOAT, "setItemSlot": VOID, "setDropChance": VOID, "setCustomName": VOID},
    "Attribute": {"addPermanentModifier": VOID, "setBaseValue": VOID},
    "ItemStack": {"set": VOID, "isEmpty": BOOL},
}
SHIM_FIELDS = {"VillageBuilder": {"random": T("RandomSource"), "origin": T("BlockPos"), "level": T("Level")}}
STATIC = {
    "Direction": {"from2DDataValue": T("Direction"), "getApproximateNearest": T("Direction"), "getNearest": T("Direction"), "values": T("Direction", dims=1), "fromYRot": T("Direction")},
    "RandomSource": {"create": T("RandomSource")},
    "VillageBuilder": {"stairs": T("BlockState"), "slab": T("BlockState"), "ringStair": T("BlockState")},
}
MATH = {"acos": DOUBLE, "asin": DOUBLE, "sqrt": DOUBLE, "sin": DOUBLE, "cos": DOUBLE, "atan2": DOUBLE, "hypot": DOUBLE, "pow": DOUBLE, "ceil": DOUBLE, "floor": DOUBLE, "exp": DOUBLE, "log": DOUBLE, "tan": DOUBLE, "random": DOUBLE,
        "signum": DOUBLE, "toRadians": DOUBLE, "toDegrees": DOUBLE}


class TranslateError(Exception):
    pass


class Info:
    """Was über eine Klasse der Mod bekannt ist."""

    def __init__(self, node, outer, file):
        self.node, self.outer, self.file = node, outer, file
        self.name = node.name
        self.js = f"{outer.js}_{node.name}" if outer else node.name
        self.inner = {}
        self.fields = {f.name: f for f in node.fields}
        self.constants = [c.name for c in node.constants]
        self.components = [p.name for p in node.components]
        self.methods = {}
        for m in node.methods:
            if m.k == "method":
                self.methods.setdefault(m.name, []).append(m)
        for p in node.components:
            self.fields.setdefault(p.name, N("field", name=p.name, mods={"final"}, type=p.type, value=None, line=node.line))
        self.functional = None
        if node.k == "interface":
            open_ = [m for m in node.methods if m.body is None]
            if len(open_) == 1:
                self.functional = open_[0]
        self.names()

    def names(self):
        """Eindeutige Namen für überladene Methoden: Die erste mit den wenigsten Angaben behält ihren, die anderen bekommen „$Zahl der Angaben“."""
        for name, group in self.methods.items():
            for m in group:
                m.owner = self
                m.js = name
            if len(group) > 1:
                order = sorted(group, key=lambda m: len(m.params))
                taken = {name}
                for m in order[1:]:
                    m.js = f"{name}${len(m.params)}"
                    if m.js in taken:
                        m.js += "$" + "_".join(re.sub(r"\W", "", repr(p.type)) for p in m.params)
                    taken.add(m.js)
        for name, f in self.fields.items():        # „rooms“ als Feld und „rooms()“ als Methode: Das Feld heißt dann rooms$
            f.owner = self
            clash = name in self.methods and not (self.node.k == "record" and name in self.components and not self.methods[name][0].params)
            f.js = name + "$" if clash else name


class Scope:
    def __init__(self, outer=None):
        self.outer, self.names = outer, {}

    def find(self, name):
        s = self
        while s:
            if name in s.names:
                return s.names[name]
            s = s.outer
        return None


class Translator:
    def __init__(self, sources: dict, skip: dict | None = None, only: dict | None = None, names: dict | None = None, replace: dict | None = None,
                 constants: dict | None = None, entity=None, steps=()):
        """`sources`: Klassenname -> Quelltext. `skip`/`only`: Klasse -> Methoden, die fehlen dürfen bzw. allein gebraucht werden. `names`: Feldname eines
        Verzeichnisses -> Kennung, wo beides auseinandergeht. `replace`: „Klasse.methode“ -> fertiges JavaScript. `constants`: „Klasse.NAME“ -> JavaScript für
        feste Werte anderer Klassen. `entity`: Kennung eines Wesens der Mod -> Kennung in Bedrock. `steps`: „Klasse.methode“, die zwischen ihren Anweisungen
        abgeben soll (sie wird zum Generator; wer sie ruft, schreibt „yield*“)."""
        self.units = {name: javaparse.parse(text) for name, text in sources.items()}
        self.skip, self.only, self.block_names, self.replace = skip or {}, only or {}, names or {}, replace or {}
        self.constants, self.entity, self.steps = constants or {}, entity or (lambda name: name), set(steps)
        self.classes, self.blocks, self.entities = {}, set(), set()
        for file, unit in self.units.items():
            for node in unit.types:
                self.add(node, None, file)
        self.cls = self.scope = None
        self.hoisted, self.counter = [], 0

    def add(self, node, outer, file):
        info = Info(node, outer, file)
        self.classes[info.js] = info
        if outer:
            outer.inner[node.name] = info
        for inner in node.types:
            self.add(inner, info, file)
        return info

    # ------------------------------------------------------------------------------------------------------------------ Typen
    def fail(self, node, text):
        raise TranslateError(f"{self.cls.js if self.cls else '?'} Zeile {getattr(node, 'line', '?')}: {text}")

    def find_class(self, name: str) -> Info | None:
        """Eine Klasse der Mod nach ihrem Namen, von hier aus gesehen („Room“, „DungeonPlan.Kind“)."""
        first, _, rest = name.partition(".")
        found, c = None, self.cls
        while c and not found:
            found = c if c.name == first else c.inner.get(first)
            c = c.outer
        if not found:
            found = next((i for i in self.classes.values() if not i.outer and i.name == first), None)
        if not found and self.cls:
            for imported, _ in self.units[self.cls.file].imports:
                if imported.endswith("." + first):
                    parts = [p for p in imported.split(".") if p[:1].isupper()]
                    found = self.classes.get("_".join(parts))
        while found and rest:
            first, _, rest = rest.partition(".")
            found = found.inner.get(first)
        return found

    def info(self, t: T | None) -> Info | None:
        return None if t is None or t.dims else self.classes.get(t.name) or self.find_class(t.name)

    def resolve(self, t: T | None) -> T | None:
        """Einen Typ aus dem Quelltext eindeutig machen (Klassen der Mod bekommen ihren vollen Namen)."""
        if t is None:
            return None
        name = t.name.split(".")[-1] if t.name.split(".")[0] in ("net", "java", "io", "org") else t.name
        found = self.find_class(name)
        if name == "MutableBlockPos" or name == "BlockPos.MutableBlockPos":
            name = "BlockPos"
        if name == "Direction.Axis":
            name = "Axis"
        name = BOXES.get(name, name) if not found else found.js
        return T(name, [self.resolve(a) for a in t.args], t.dims)

    @staticmethod
    def promote(a: T, b: T) -> T:
        names = {a.name, b.name}
        for name in ("double", "float", "long"):
            if name in names:
                return T(name)
        return INT

    # ------------------------------------------------------------------------------------------------------------------ Blöcke
    def block_of(self, n):
        """Eine feste Angabe eines Blocks („Blocks.CUT_COPPER.waxed().weathered()“) als ("block", Kennung) – oder ein Zwischenschritt dorthin."""
        if n.k == "paren":
            return self.block_of(n.value)
        if n.k == "member" and (n.target.k == "name" or n.target.k == "member" and (path_of(n.target) or "").startswith(("net.", "io."))):
            holder = dotted_type(n.target)
            if holder == "Blocks":
                return "vanilla", n.name.lower()
            if holder == "ModEntities":
                return "entity", "kingdomsatwar:" + n.name.lower()
            if holder in ("EntityTypes", "EntityType"):
                return "creature", "minecraft:" + n.name.lower()
            if holder == "Items":
                return "item", "minecraft:" + n.name.lower()
            if holder in REGISTRIES and n.name.isupper():
                return "mod", self.block_names.get(f"{holder}.{n.name}", n.name.lower())
            return None
        if n.k == "call" and n.target is not None:
            base = self.block_of(n.target)
            if not base:
                return None
            kind, name = base
            if kind == "vanilla":
                if n.name == "waxed":
                    return "waxed", name
                if n.name in COPPER:
                    return "block", "minecraft:" + self.copper(name, n.name, "")
                if n.name == "pick" and n.args[0].k == "member" and dotted_type(n.args[0].target) == "DyeColor":
                    return "block", f"minecraft:{n.args[0].name.lower()}_{name.removeprefix('dyed_')}"
            if kind == "entity" and n.name == "get":
                return "creature", self.entity(name)
            if kind == "waxed" and n.name in COPPER:
                return "block", "minecraft:" + self.copper(name, n.name, "waxed_")
            if kind == "mod":
                if n.name in ("stairs", "slab", "wall"):
                    return "modset", f"{name}_{n.name}"
                if n.name in ("base", "get"):
                    return ("modset" if n.name == "base" else "block"), name if n.name == "base" else "kingdomsatwar:" + name
            if kind == "modset" and n.name == "get":
                return "block", "kingdomsatwar:" + name
        return None

    @staticmethod
    def copper(name, stage, wax):
        if name == "copper_block":
            return wax + (COPPER[stage] + "copper" if stage != "unaffected" else "copper_block")
        return wax + COPPER[stage] + name

    def block_code(self, identity: str) -> str:
        self.blocks.add(identity)
        space, name = identity.split(":")
        return f"{'B' if space == 'minecraft' else 'M'}.{name}"

    # ------------------------------------------------------------------------------------------------------------------ Klassen
    def module(self, names: list) -> str:
        """Die Klassen dieser Dateien (samt inneren) als JavaScript, in einer Reihenfolge, in der die festen Werte entstehen können."""
        out = []
        for name in names:
            out.append(self.class_(self.classes[name]))
        return "\n".join(out)

    def class_(self, info: Info) -> str:
        """Eine Klasse; die inneren kommen davor, denn feste Felder der äußeren brauchen sie oft."""
        parts = [self.class_(i) for i in info.inner.values()]
        if info.node.k == "interface" and not any(m.body for m in info.node.methods) and not info.node.fields:
            return "\n".join(p for p in parts if p)
        before, self.cls = self.cls, info
        try:
            parts.append(self.class_body(info))
        finally:
            self.cls = before
        return "\n".join(p for p in parts if p)

    @staticmethod
    def delegates(maker):
        """Ruft dieser Baumeister nur einen anderen („this(…)“)?"""
        body = maker.body.body
        return len(body) == 1 and body[0].k == "expr" and body[0].value.k == "thiscall"

    def maker_arguments(self, n, info, args) -> list:
        """Die Angaben für den Baumeister, der wirklich baut – auch wenn der gemeinte ihn nur mit eigenen Zugaben ruft."""
        self.called = info
        if info.node.k == "record":
            out = self.pack_arguments(n, info.node.components, args)
            self.called = None
            return out
        makers = [m for m in info.node.methods if m.k == "constructor"]
        if not makers:
            self.called = None
            return []
        maker = next((m for m in makers if len(m.params) == len(args)), makers[0])
        out = self.pack_arguments(n, maker.params, args)
        self.called = None
        while self.delegates(maker):
            before, self.scope = self.scope, Scope()
            for p, code in zip(maker.params, out):
                self.scope.names[p.name] = (code, self.resolve_in(info, p.type))
            inner = maker.body.body[0].value.args
            maker = next(m for m in makers if len(m.params) == len(inner) and m is not maker)
            self.called = info
            out = self.pack_arguments(n, maker.params, inner)
            self.called, self.scope = None, before
        return out

    def wanted(self, info, name):
        if name in self.skip.get(info.js, ()):
            return False
        only = self.only.get(info.js)
        return only is None or name in only

    def class_body(self, info: Info) -> str:
        node, lines = info.node, []
        parent = self.info(node.extends) if node.extends else None
        head = f"export class {info.js}" + (f" extends {parent.js}" if parent else "") + " {"
        makers = [m for m in node.methods if m.k == "constructor" and self.wanted(info, "<init>")]
        own = [f for f in node.fields if "static" not in f.mods and node.k != "interface"]
        # ---- der Bau eines Werts: zuerst die Felder, dann der Rumpf
        if node.k == "record":
            self.scope = Scope()
            args = [self.declare(p.name, self.resolve(p.type)) for p in node.components]
            body = []
            compact = next((m for m in makers if m.compact), None)
            if compact:
                body += self.statements(compact.body.body)
            body += [f"this.{info.fields[p.name].js} = {a};" for p, a in zip(node.components, args)]
            lines += [f"constructor({', '.join(args)}) {{", *body, "}"]
            others = [m for m in makers if not m.compact]
            if others:
                self.fail(node, "weitere Baumeister eines Records")
            if "equals" not in info.methods:
                tests = " && ".join(f"J.same(this.{info.fields[c].js}, o.{info.fields[c].js})" for c in info.components) or "true"
                lines += [f"equals(o) {{ return o instanceof {info.js} && {tests}; }}"]
        elif node.k != "interface":
            groups = {}
            for m in makers:
                groups.setdefault(len(m.params), []).append(m)
            if any(len(g) > 1 for g in groups.values()):
                self.fail(node, "mehrere Baumeister mit gleich vielen Angaben")
            whole = [m for m in makers if not self.delegates(m)]
            if len(whole) > 1:
                self.fail(node, "mehrere Baumeister")
            maker = whole[0] if whole else None
            self.scope, self.hoisted = Scope(), []
            args = [self.declare(p.name, self.resolve(p.type)) for p in maker.params] if maker else []
            body, start = [], []
            stmts = maker.body.body if maker else []
            if stmts and stmts[0].k == "expr" and stmts[0].value.k == "supercall":
                start = self.statements(stmts[:1])
                stmts = stmts[1:]
            elif parent:
                start = ["super();"]
            if node.k == "enum":
                args = ["name$", "ordinal$", *args]
                start += ["this.name$ = name$;", "this.ordinal$ = ordinal$;"]
            for f in own:
                value = self.convert(*self.typed(f.value, self.resolve(f.type)), self.resolve(f.type)) if f.value is not None else self.default(self.resolve(f.type))
                if f.value is not None or not (maker and "final" in f.mods):
                    body.append(f"this.{f.js} = {value};")
            for init in node.inits:
                if not init.static:
                    body += self.statements(init.body.body)
            rest = self.statements(stmts)
            hoist = [f"let {', '.join(dict.fromkeys(self.hoisted))};"] if self.hoisted else []
            if args or start or body or rest:
                lines += [f"constructor({', '.join(args)}) {{", *start, *hoist, *body, *rest, "}"]
        # ---- Methoden
        for m in node.methods:
            if m.k == "method" and m.body is not None and self.wanted(info, m.name):
                lines += self.method(info, m)
        if node.k == "enum":
            lines += ["name() { return this.name$; }", "ordinal() { return this.ordinal$; }"]
            if "toString" not in info.methods:
                lines += ["toString() { return this.name$; }"]
            lines += [f"static values() {{ return {info.js}.VALUES$; }}", f"static valueOf(name) {{ return {info.js}[name]; }}"]
        lines.append("}")
        # ---- feste Werte, in der Reihenfolge des Quelltexts
        self.scope, self.hoisted = Scope(), []
        after = []
        for i, c in enumerate(node.constants):
            args = self.maker_arguments(c, info, c.args)
            after.append(f"{info.js}.{c.name} = new {info.js}({', '.join([json.dumps(c.name), str(i), *args])});")
            if c.body:
                self.fail(c, "Aufzählung mit eigenem Rumpf")
        if node.k == "enum":
            after.append(f"{info.js}.VALUES$ = [{', '.join(f'{info.js}.{c.name}' for c in node.constants)}];")
        statics = [("field", f) for f in node.fields if "static" in f.mods or node.k == "interface"] + [("init", i) for i in node.inits if i.static]
        for what, f in sorted(statics, key=lambda x: x[1].line):
            if what == "init":
                after += ["{", *self.statements(f.body.body), "}"]
            elif self.wanted(info, f.name) or info.js not in self.only:
                if f.name in self.skip.get(info.js, ()):
                    continue
                t = self.resolve(f.type)
                value = self.convert(*self.typed(f.value, t), t) if f.value is not None else self.default(t)
                after.append(f"{info.js}.{f.js} = {value};")
        return "\n".join([head, *("  " + x for x in lines[:-1]), "}", *after])

    def method(self, info, m):
        self.scope, self.hoisted = Scope(), []
        given = self.replace.get(f"{info.js}.{m.name}")
        static = "static " if "static" in m.mods else ""
        if given:
            return [static + given]
        self.returns = self.resolve(m.type)
        args = [("..." if p.many else "") + self.declare(p.name, self.resolve(p.type)) for p in m.params]
        stepwise = f"{info.js}.{m.js}" in self.steps
        body = self.stepwise(m.body.body) if stepwise else self.statements(m.body.body)
        if self.hoisted:
            body.insert(0, f"let {', '.join(dict.fromkeys(self.hoisted))};")
        return [f"{static}{'*' if stepwise else ''}{m.js}({', '.join(args)}) {{", *("  " + x for x in body), "}"]

    def stepwise(self, body) -> list:
        """Der Rumpf einer Methode, die abgibt: nach jedem Durchgang ihrer äußeren Schleifen und nach jedem eigenen Aufruf. Was sie an anderen Methoden in
        Schritten ruft, läuft ebenso in Schritten."""
        out, self.stepping = [], True
        for i, s in enumerate(body):
            lines = self.statement(s)
            if s.k in ("for", "foreach", "while"):
                lines.insert(-1, "  yield;")
            elif i + 1 < len(body) and s.k == "expr" and s.value.k == "call" and "yield*" not in lines[0]:
                lines.append("yield;")
            out += lines
        self.stepping = False
        return out

    def default(self, t: T) -> str:
        if t.dims or t.name not in NUMBERS | {"boolean"}:
            return "null"
        return "false" if t.name == "boolean" else "0"

    # ------------------------------------------------------------------------------------------------------------------ Anweisungen
    def declare(self, name, t) -> str:
        js = name + "_" if name in RESERVED else name
        self.scope.names[name] = (js, t)
        return js

    def inner(self):
        self.scope = Scope(self.scope)

    def leave(self):
        self.scope = self.scope.outer

    def statements(self, body) -> list:
        out = []
        for s in body:
            out += self.statement(s)
        return out

    def indented(self, s) -> list:
        """Eine Anweisung als Inhalt einer geschweiften Klammer."""
        self.inner()
        try:
            return ["  " + x for x in (self.statements(s.body) if s.k == "block" else self.statement(s))]
        finally:
            self.leave()

    def test(self, n) -> str:
        code, t, _ = self.expr(n)
        if t and t.name not in ("boolean", "Object"):
            self.fail(n, f"Bedingung vom Typ {t}")
        return code

    def statement(self, s) -> list:
        k = s.k
        if k == "empty":
            return []
        if k == "block":
            return ["{", *self.indented(s), "}"]
        if k == "local":
            out = []
            for name, t, value in s.names:
                t = self.resolve(t) if t.name != "var" else None
                if value is None:
                    out.append(f"let {self.declare(name, t)};")
                    continue
                code, vt, _ = self.typed(value, t)
                t = t or vt
                if t is None:
                    self.fail(s, f"Typ von {name} unbekannt")
                code = self.convert(code, vt, _, t)
                out.append(f"let {self.declare(name, t)} = {code};")
            return out
        if k == "localtype":
            info = self.add(s.type, self.cls, self.cls.file)
            saved = self.scope, self.hoisted, getattr(self, "returns", None)
            before, self.cls = self.cls, info
            text = self.class_body(info).replace("export class", "class")
            self.cls = before
            self.scope, self.hoisted, self.returns = saved
            return text.split("\n")
        if k == "expr":
            return [self.expr(s.value, plain=True)[0] + ";"]
        if k == "if":
            out = [f"if ({self.test(s.test)}) {{", *self.indented(s.yes), "}"]
            no = s.no
            while no is not None:
                if no.k == "if":
                    out[-1] += f" else if ({self.test(no.test)}) {{"
                    out += [*self.indented(no.yes), "}"]
                    no = no.no
                else:
                    out[-1] += " else {"
                    out += [*self.indented(no), "}"]
                    no = None
            return out
        if k == "while":
            return [f"while ({self.test(s.test)}) {{", *self.indented(s.body), "}"]
        if k == "do":
            return ["do {", *self.indented(s.body), f"}} while ({self.test(s.test)});"]
        if k == "for":
            self.inner()
            try:
                init = []
                for i in s.init:
                    if i.k == "local":
                        init += [self.statement(i)]
                    else:
                        init.append([self.expr(i, plain=True)[0]])
                first = ", ".join(x.rstrip(";").removeprefix("let ") if n else x.rstrip(";") for n, x in enumerate(y for group in init for y in group))
                test = self.test(s.test) if s.test is not None else ""
                step = ", ".join(self.expr(x, plain=True)[0] for x in s.step)
                return [f"for ({first}; {test}; {step}) {{", *self.indented(s.body), "}"]
            finally:
                self.leave()
        if k == "foreach":
            code, t, prec = self.expr(s.source)
            code = self.wrap(code, prec, 3)
            if t is None:
                self.fail(s, "Schleife über Unbekanntes")
            element = t.element() if t.dims else t.args[0] if t.args else None
            if t.name in MAPS:
                self.fail(s, "Schleife über eine Map")
            self.inner()
            try:
                declared = self.resolve(s.type) if s.type.name != "var" else element
                name = self.declare(s.name, declared)
                return [f"for (let {name} of {code}) {{", *self.indented(s.body), "}"]
            finally:
                self.leave()
        if k == "return":
            if s.value is None:
                return ["return;"]
            code, t, prec = self.typed(s.value, self.returns)
            return [f"return {self.convert(code, t, prec, self.returns)};"]
        if k == "yield":
            return [f"return {self.expr(s.value)[0]};"]
        if k in ("break", "continue"):
            return [f"{k}{' ' + s.label if s.label else ''};"]
        if k == "label":
            inner = self.statement(s.body)
            return [f"{s.name}: {inner[0]}", *inner[1:]]
        if k == "throw":
            return [f"throw new Error({json.dumps('Java: ' + str(self.cls.js))});"]
        if k == "switch":
            return self.switch(s)
        if k == "try":
            if s.resources or s.last:
                self.fail(s, "try mit Mitteln")
            out = ["try {", *self.indented(s.body)]
            for types, name, body in s.catches[:1]:
                self.inner()
                name = self.declare(name, T("Exception"))
                out += [f"}} catch ({name}) {{", *self.indented(body)]
                self.leave()
            return [*out, "}"]
        self.fail(s, f"Anweisung {k}")

    def label(self, node, t):
        """Eine Marke einer Auswahl als JavaScript."""
        info = self.info(t)
        if node.k == "name":
            if info and node.name in info.constants:
                return f"{info.js}.{node.name}"
            if t and t.name == "Direction":
                return f"J.Direction.{node.name}"
            if t and t.name in WORDS:
                return json.dumps(node.name.lower())
        return self.expr(node)[0]

    def switch(self, s) -> list:
        on, t, _ = self.expr(s.on)
        out = [f"switch ({on}) {{"]
        for arm in s.arms:
            if arm.guard or any(x.k == "pattern" for x in arm.labels):
                self.fail(s, "Auswahl mit Muster")
            for x in arm.labels:
                out.append(f"  case {self.label(x, t)}:")
            if arm.default:
                out.append("  default:")
            if arm.arrow:
                self.inner()
                body = self.statements(arm.body.body) if arm.body.k == "block" else self.statement(arm.body)
                self.leave()
                out[-1] += " {"
                out += ["    " + x for x in body]
                if not body or not re.match(r"(return|break|continue|throw)\b", body[-1]):
                    out.append("    break;")
                out.append("  }")
            else:
                self.inner()
                out += ["    " + x for x in self.statements(arm.body.body)]
                self.leave()
        return [*out, "}"]

    def choose(self, n, wanted):
        """Eine Auswahl als Ausdruck: eine Kette von „? :“, wenn jeder Zweig ein Ausdruck ist, sonst eine Funktion an Ort und Stelle."""
        on, t, prec = self.expr(n.on)
        simple = all(a.arrow and a.body.k == "expr" and not a.guard and not any(x.k == "pattern" for x in a.labels) for a in n.arms)
        types = []
        if simple:
            key = on
            if not re.fullmatch(r"[\w$.]+", on):
                self.counter += 1
                key = f"on{self.counter}$"
                self.hoisted.append(key)
            code, tail, first = "", "J.missing()", True
            for a in n.arms:
                value, vt, vp = self.typed(a.body.value, wanted)
                types.append(vt)
                value = self.wrap(value, vp, 3)
                if a.default:
                    tail = value
                    continue
                tests = []
                for x in a.labels:
                    left = f"({key} = {on})" if first and key != on else key
                    first = False
                    tests.append(f"{left} === {self.label(x, t)}")
                code += f"{' || '.join(tests)} ? {value} : "
            return code + tail, self.common(types), 4
        saved = self.returns if hasattr(self, "returns") else None
        self.returns = wanted
        body = self.switch(N("switch", on=n.on, arms=[N("arm", labels=a.labels, default=a.default, guard=a.guard, arrow=a.arrow,
                                                       body=N("yield", value=a.body.value, line=n.line) if a.body.k == "expr" else a.body) for a in n.arms], line=n.line))
        self.returns = saved
        return "(() => { " + " ".join(x.strip() for x in body) + " })()", wanted, 20

    def common(self, types):
        types = [t for t in types if t and t != NULL]
        if not types:
            return None
        if all(t.name in NUMBERS and not t.dims for t in types):
            out = types[0]
            for t in types[1:]:
                out = self.promote(out, t) if out != t else out
            return out
        return types[0]

    # ------------------------------------------------------------------------------------------------------------------ Ausdrücke
    @staticmethod
    def wrap(code, prec, need):
        return f"({code})" if prec < need else code

    def convert(self, code, t, prec, wanted):
        """Beim Zuweisen: Eine Kommazahl wird nie von selbst ganz; hier ist nur zu prüfen, ob die Typen zusammenpassen."""
        if wanted and t and wanted.name in WHOLE and not wanted.dims and t.name in ("float", "double") and not t.dims:
            raise TranslateError(f"{self.cls.js}: Kommazahl als ganze Zahl: {code}")
        return code

    def typed(self, n, wanted):
        """Ein Ausdruck, von dem man weiß, was er werden soll (Felder ohne Typ, Lambdas, leere Listen)."""
        if n.k == "array":
            t = n.type and self.resolve(n.type) or wanted
            if not t or not t.dims:
                self.fail(n, "Feld ohne Typ")
            values = [self.typed(v, t.element()) for v in n.values]
            return "[" + ", ".join(self.wrap(c, p, 3) for c, _, p in values) + "]", t, 20
        if n.k == "lambda":
            return self.lambda_(n, wanted)
        if n.k == "choose":
            code, t, prec = self.choose(n, wanted)
            return code, wanted or t, prec
        if n.k == "ternary":
            test = self.wrap(self.test(n.test), self.expr(n.test)[2], 5)
            yes, no = self.typed(n.yes, wanted), self.typed(n.no, wanted)
            t = self.common([yes[1], no[1]]) or wanted
            return f"{test} ? {self.wrap(yes[0], yes[2], 3)} : {self.wrap(no[0], no[2], 3)}", t, 4
        if n.k == "paren":
            code, t, prec = self.typed(n.value, wanted)
            return (f"({code})", t, 20) if prec < 20 else (code, t, prec)
        code, t, prec = self.expr(n)
        if wanted and t and t.name in LISTS | MAPS | SETS and not t.args:
            t = T(t.name, wanted.args, t.dims)
        return code, t, prec

    def lambda_(self, n, wanted):
        params = []
        self.inner()
        saved = getattr(self, "returns", None)
        try:
            info = self.info(wanted)
            types = [self.resolve(p.type) for p in info.functional.params] if info and info.functional else list(wanted.args) if wanted and wanted.name in FUNCTIONS else []
            if wanted and wanted.name in ("IntPredicate", "IntFunction", "IntUnaryOperator"):
                types = [INT]
            for i, (name, t) in enumerate(n.params):
                params.append(self.declare(name, self.resolve(t) if t else types[i] if i < len(types) else None))
            head = f"({', '.join(params)}) => "
            if n.body.k == "block":
                self.returns = None
                return head + "{ " + " ".join(x.strip() for x in self.statements(n.body.body)) + " }", wanted or OBJECT, 3
            code, t, prec = self.expr(n.body)
            self.result_type = t
            return head + self.wrap(code, prec, 3), wanted or OBJECT, 3
        finally:
            self.returns = saved
            self.leave()

    def is_type(self, n):
        """Ist der Knoten der Name einer Klasse? Gibt ihren Namen zurück."""
        if n.k == "name" and not self.scope.find(n.name) and not self.field_of(n.name) and n.name[:1].isupper():
            return n.name
        if n.k == "member":
            outer = self.is_type(n.target)
            if outer and n.name[:1].isupper() and not n.name.isupper():
                return f"{outer}.{n.name}"
            text = path_of(n)
            if text and re.match(r"(net|java|io|org)\.", text) and n.name[:1].isupper() and not n.name.isupper():
                return n.name
        return None

    def field_of(self, name):
        """Ein Feld dieser Klasse, einer oberen oder einer äußeren."""
        c = self.cls
        while c:
            k = c
            while k:
                if name in k.fields:
                    return k.fields[name]
                k = self.find_class(k.node.extends.name) if k.node.extends else None
            c = c.outer
        return None

    def expr(self, n, plain=False):
        """(JavaScript, Typ, Bindung). `plain`: Der Wert wird nicht gebraucht."""
        code = self.block_of(n)
        if code and code[0] == "block":
            return self.block_code(code[1]), T("Block"), 20
        if code and code[0] in ("creature", "item"):
            if code[0] == "creature":
                self.entities.add(code[1])
            return json.dumps(code[1]), T("EntityType" if code[0] == "creature" else "Item"), 20
        if code and n.k == "member" and code[0] == "vanilla":
            return self.block_code("minecraft:" + code[1]), T("Block"), 20
        return getattr(self, "x_" + n.k, self.unknown)(n) if n.k not in ("assign", "call", "post", "unary") else getattr(self, "x_" + n.k)(n, plain)

    def unknown(self, n):
        self.fail(n, f"Ausdruck {n.k}")

    def x_literal(self, n):
        t, v = n.type, n.value
        if t.name in ("int", "long"):
            v = (v + 2 ** 31) % 2 ** 32 - 2 ** 31 if t.name == "long" or v >= 2 ** 31 else v
            return str(v), t, 20 if v >= 0 else 16
        if t.name in ("float", "double"):
            text = repr(float(v))
            return text[:-2] if text.endswith(".0") else text, t, 20
        if t.name == "char":
            return '"' + v[1:-1].replace('"', '\\"').replace("\\'", "'") + '"', t, 20
        return v, t, 20

    def x_paren(self, n):
        code, t, prec = self.expr(n.value)
        return (f"({code})", t, 20) if prec < 20 else (code, t, prec)

    def x_this(self, n):
        return "this", T(self.cls.js), 20

    def x_outerthis(self, n):
        return "this", T(self.cls.js), 20

    def x_name(self, n):
        found = self.scope.find(n.name)
        if found:
            return found[0], found[1], 20
        f = self.field_of(n.name)
        if f:
            static = "static" in f.mods or f.owner.node.k == "interface"
            return f"{f.owner.js if static else 'this'}.{f.js}", self.resolve_in(f.owner, f.type), 20
        c = self.cls
        while c:
            if n.name in c.constants:
                return f"{c.js}.{n.name}", T(c.js), 20
            c = c.outer
        for imported, static in self.units[self.cls.file].imports:
            if static and imported.endswith("." + n.name):
                holder = imported.split(".")[-2]
                return self.expr(N("member", target=N("name", name=holder, line=n.line), name=n.name, line=n.line))
        self.fail(n, f"Name {n.name} unbekannt")

    def resolve_in(self, owner, t):
        before, self.cls = self.cls, owner
        try:
            return self.resolve(t)
        finally:
            self.cls = before

    def x_member(self, n):
        holder = self.is_type(n.target)
        if holder:
            info = self.find_class(holder)
            if info:
                if n.name in info.constants:
                    return f"{info.js}.{n.name}", T(info.js), 20
                f = info.fields.get(n.name)
                if f:
                    return f"{info.js}.{f.js}", self.resolve_in(info, f.type), 20
                self.fail(n, f"{holder}.{n.name} gibt es nicht")
            short = holder.split(".")[-1]
            if holder in ("Direction.Plane", "Plane"):
                return f"J.{n.name}", T("List", [T("Direction")]), 20
            if short in WORDS:
                return json.dumps(n.name.lower()), T(short), 20
            if short == "Direction":
                return f"J.Direction.{n.name}", T("Direction"), 20
            if holder == "Blocks":
                return self.block_code("minecraft:" + n.name.lower()), T("Block"), 20
            if short == "ModLootTables":
                return json.dumps(n.name.lower()), T("ResourceKey"), 20
            if short == "Rotation":
                return json.dumps(n.name.lower()), T("Rotation"), 20
            if short in ("Integer", "Long"):
                return {"MAX_VALUE": "2147483647", "MIN_VALUE": "-2147483648"}[n.name], INT, 16
            if short == "Math" and n.name == "PI":
                return "Math.PI", DOUBLE, 20
            if short == "Locale":
                return "null", OBJECT, 20
            if PROPERTY_HOLDER.search(short) and n.name.isupper():
                return json.dumps({"POSE": "copper_golem_pose"}.get(n.name, n.name.lower())), T("Property"), 20
            given = self.constants.get(f"{short}.{n.name}")
            if given:
                return given[0], given[1], 20
            self.fail(n, f"{holder}.{n.name} unbekannt")
        code, t, prec = self.expr(n.target)
        code = self.wrap(code, prec, 18)
        if t is None:
            self.fail(n, f"Feld {n.name} von Unbekanntem ({code})")
        if t.dims:
            if n.name == "length":
                return f"{code}.length", INT, 20
            self.fail(n, f"Feld {n.name} eines Feldes")
        info = self.info(t)
        while info:
            if n.name in info.fields:
                f = info.fields[n.name]
                return f"{code}.{f.js}", self.resolve_in(info, f.type), 20
            info = self.find_class(info.node.extends.name) if info.node.extends else None
        shim = SHIM_FIELDS.get(t.name, {}).get(n.name)
        if shim:
            return f"{code}.{n.name}", shim, 20
        self.fail(n, f"Feld {n.name} von {t} unbekannt")

    def x_index(self, n):
        code, t, prec = self.expr(n.target)
        if t is None or not t.dims:
            self.fail(n, f"[…] an {t}")
        return f"{self.wrap(code, prec, 18)}[{self.expr(n.index)[0]}]", t.element(), 20

    def x_cast(self, n):
        t = self.resolve(n.type)
        code, vt, prec = self.typed(n.value, t)
        if t.name in ("int", "long", "short", "byte") and not t.dims:
            if vt and vt.name in ("float", "double"):
                return f"Math.trunc({code})", t, 20
            if vt and vt.name == "char":
                return f"{self.wrap(code, prec, 18)}.charCodeAt(0)", t, 20
            if vt and vt.name == "long" and t.name == "int":
                return f"{self.wrap(code, prec, 8)} | 0", t, 8
            return code, t, prec
        return code, t, prec

    def x_unary(self, n, plain=False):
        code, t, prec = self.expr(n.value)
        if n.op == "!":
            return "!" + self.wrap(code, prec, 16), BOOL, 16
        code = self.wrap(code, prec, 17 if n.op in ("-", "+") else 16)
        if n.op == "-" and code.startswith("-"):
            code = f"({code})"
        return n.op + code, t if t and t.name in ("long", "float", "double") else INT, 16

    def x_post(self, n, plain=False):
        code, t, prec = self.expr(n.value)
        return code + n.op, t, 17

    def x_binary(self, n):
        op = n.op
        (a, ta, pa), (b, tb, pb) = self.expr(n.left), self.expr(n.right)
        if ta is None or tb is None:
            self.fail(n, f"Rechnung mit Unbekanntem: {a} {op} {b}")
        if op in ("&&", "||"):
            level = 7 if op == "&&" else 6
            return f"{self.wrap(a, pa, level)} {op} {self.wrap(b, pb, level + 1)}", BOOL, level
        if op in ("==", "!="):
            js = op if NULL in (ta, tb) else op + "="
            return f"{self.wrap(a, pa, 11)} {js} {self.wrap(b, pb, 12)}", BOOL, 11
        if op in ("<", ">", "<=", ">="):
            if ta == CHAR or tb == CHAR:
                self.fail(n, "Buchstaben verglichen")
            return f"{self.wrap(a, pa, 12)} {op} {self.wrap(b, pb, 13)}", BOOL, 12
        if op == "+" and (ta == STRING or tb == STRING):
            return f"{self.wrap(a, pa, 14)} + {self.wrap(b, pb, 15)}", STRING, 14
        if CHAR in (ta, tb):
            self.fail(n, "Rechnung mit Buchstaben")
        if op in ("&", "|", "^") and ta == BOOL:
            level = {"&": 10, "^": 9, "|": 8}[op]
            if op == "^":
                return f"{self.wrap(a, pa, 11)} !== {self.wrap(b, pb, 12)}", BOOL, 11
            return f"!!({self.wrap(a, pa, level)} {op} {self.wrap(b, pb, level + 1)})", BOOL, 16
        if ta.name not in NUMBERS or tb.name not in NUMBERS:
            self.fail(n, f"Rechnung {ta} {op} {tb}")
        t = self.promote(ta, tb)
        if op in ("<<", ">>", ">>>"):
            t = ta if ta == LONG else INT
            code = f"{self.wrap(a, pa, 13)} {op} {self.wrap(b, pb, 14)}"
            return (f"{code} | 0", t, 8) if op == ">>>" else (code, t, 13)
        if op in ("&", "|", "^"):
            level = {"&": 10, "^": 9, "|": 8}[op]
            return f"{self.wrap(a, pa, level)} {op} {self.wrap(b, pb, level + 1)}", t, level
        if t == LONG:
            if op == "*":
                return f"Math.imul({a}, {b})", t, 20
            if op in "+-":
                return f"{self.wrap(a, pa, 14)} {op} {self.wrap(b, pb, 15)} | 0", t, 8
        if op in "+-":
            return f"{self.wrap(a, pa, 14)} {op} {self.wrap(b, pb, 15)}", t, 14
        code = f"{self.wrap(a, pa, 15)} {op} {self.wrap(b, pb, 16)}"
        if op == "/" and t.name in WHOLE:
            return f"{code} | 0", t, 8
        return code, t, 15

    def x_assign(self, n, plain=False):
        target, t, _ = self.expr(n.target)
        if n.op == "=":
            code, vt, prec = self.typed(n.value, t)
            return f"{target} = {self.convert(code, vt, prec, t)}", t, 3
        op = n.op[:-1]
        whole = t.name in WHOLE
        code, vt, prec = self.expr(n.value)
        if whole and (op == "/" or vt.name in ("float", "double")) or t == LONG or op == ">>>":
            inner = self.x_binary(N("binary", op=op, left=n.target, right=N("paren", value=n.value, line=n.line), line=n.line))
            value = inner[0] if inner[1].name in WHOLE else f"Math.trunc({inner[0]})"
            return f"{target} = {value}", t, 3
        if t == BOOL:
            return f"{target} = " + {"|": f"{code} || {target}", "&": f"{self.wrap(code, prec, 8)} && {target}"}[op], t, 3
        return f"{target} {n.op} {self.wrap(code, prec, 3)}", t, 3

    def x_ternary(self, n):
        return self.typed(n, None)

    def x_lambda(self, n):
        return self.lambda_(n, None)

    def x_choose(self, n):
        return self.choose(n, None)

    def x_array(self, n):
        return self.typed(n, None)

    def x_instanceof(self, n):
        info = self.find_class(n.type.name)
        code, t, prec = self.expr(n.value)
        if t and t.name == "Block":
            return f"{self.wrap(code, prec, 18)}.isA({json.dumps(n.type.name.split('.')[-1])})", BOOL, 20
        if not info:
            self.fail(n, f"instanceof {n.type}")
        if n.name:
            self.hoisted.append(n.name)
            fn = self.scope
            while fn.outer:
                fn = fn.outer
            fn.names[n.name] = (n.name, T(info.js))
            return f"({n.name} = {code}) instanceof {info.js}", BOOL, 12
        return f"{self.wrap(code, prec, 13)} instanceof {info.js}", BOOL, 12

    def x_newarray(self, n):
        t = self.resolve(n.type)
        sizes = [self.expr(s)[0] for s in n.sizes]
        base = T(t.name, t.args, t.dims - len(sizes))
        if len(sizes) == 1:
            return f"new Array({sizes[0]}).fill({self.default(base)})", t, 20
        return f"J.grid({', '.join([self.default(base), *sizes])})", t, 20

    def x_new(self, n):
        t = self.resolve(n.type)
        if n.body:
            self.fail(n, "Klasse an Ort und Stelle")
        info = self.info(t)
        if info:
            args = self.maker_arguments(n, info, n.args)
            return f"new {info.js}({', '.join(args)})", T(info.js), 20
        if t.name in LISTS:
            if n.args:
                code, vt, _ = self.expr(n.args[0])
                return (f"[...{code}]", T(t.name, t.args or vt.args), 20) if vt and vt.name in LISTS | SETS else ("[]", t, 20)
            return "[]", t, 20
        if t.name in MAPS:
            return "new Map()", t, 20
        if t.name in SETS:
            return f"new Set({self.expr(n.args[0])[0] if n.args and self.expr(n.args[0])[1].name in LISTS | SETS else ''})", t, 20
        if t.name == "DyedItemColor":
            return self.expr(n.args[0])
        if t.name in ("BlockPos", "BitSet", "BoundingBox", "Vec3", "VillageBuilder", "ItemStack", "AttributeModifier"):
            return f"new J.{t.name}({', '.join(self.expr(a)[0] for a in n.args)})", t, 20
        self.fail(n, f"new {t}")

    def arg(self, a, wanted):
        code, t, prec = self.typed(a, wanted)
        return self.convert(code, t, prec, wanted), prec

    def x_ref(self, n):
        info = self.is_type(n.target)
        if info:
            own = self.find_class(info)
            if own and n.name == "new":
                return f"(...a) => new {own.js}(...a)", OBJECT, 3
            if own:
                m = own.methods.get(n.name, [None])[0]
                if m and "static" in m.mods:
                    return f"{own.js}.{m.js}", OBJECT, 20
                if own.node.k == "record" and n.name in own.components:
                    return f"(x) => x.{own.fields[n.name].js}", OBJECT, 3
            return f"(x) => x.{n.name}()", OBJECT, 3
        code, t, prec = self.expr(n.target)
        own = self.info(t)
        m = own.methods.get(n.name, [None])[0] if own else None
        return f"(...a) => {self.wrap(code, prec, 18)}.{m.js if m else n.name}(...a)", OBJECT, 3

    # ------------------------------------------------------------------------------------------------------------------ Aufrufe
    def pack_arguments(self, n, params, args):
        out = []
        owner = getattr(self, "called", None) or self.cls          # (gleich merken: Aufrufe in den Angaben stellen es um)
        for i, a in enumerate(args):
            p = params[min(i, len(params) - 1)] if params else None
            t = self.resolve_in(owner, p.type) if p is not None else None
            if p is not None and p.many and i >= len(params) - 1:
                code, at, prec = self.typed(a, None if a.k in ("array",) else t.element())
                if len(args) == len(params) and at and at.dims == t.dims:
                    code, prec = f"...{self.wrap(code, prec, 3)}", 20
                out.append(self.wrap(code, prec, 3))
                continue
            code, prec = self.arg(a, t)
            out.append(self.wrap(code, prec, 3))
        return out

    def pick(self, n, group):
        """Die gemeinte von mehreren gleichnamigen Methoden."""
        fitting = [m for m in group if len(m.params) == len(n.args) or m.params and m.params[-1].many and len(n.args) >= len(m.params) - 1]
        if len(fitting) > 1:
            exact = [m for m in fitting if not (m.params and m.params[-1].many)]
            fitting = exact or fitting
        if len(fitting) > 1:
            given = []
            for a in n.args:
                given.append(None if a.k == "lambda" else self.typed(a, None)[1])

            def score(m):
                points = 0
                for p, g in zip(m.params, given):
                    t = self.resolve_in(m.owner, p.type)
                    if g is None or g == NULL:
                        continue
                    if t == g:
                        points += 3
                    elif t.name in NUMBERS and g.name in NUMBERS and not t.dims and not g.dims:
                        points += 1 if NUMBER_ORDER.index(t.name) >= NUMBER_ORDER.index(g.name) else -9
                    elif t.name in ("Object",) or t.name in LISTS and g.name in LISTS:
                        points += 1
                    else:
                        points -= 9
                return points
            fitting.sort(key=score, reverse=True)
        if not fitting:
            self.fail(n, f"keine passende Methode {n.name}/{len(n.args)}")
        return fitting[0]

    def own_method(self, info, name):
        while info:
            if name in info.methods:
                return info
            info = self.find_class(info.node.extends.name) if info.node.extends else None
        return None

    def own_call(self, n, info, code, static_only=False):
        holder = self.own_method(info, n.name)
        m = self.pick(n, holder.methods[n.name])
        self.called = holder
        args = self.pack_arguments(n, m.params, n.args)
        self.called = None
        t = self.resolve_in(holder, m.type)
        if m.generics and m.type.name in m.generics:
            t = self.typed(n.args[-1], None)[1] if n.args else None
        target = holder.js if "static" in m.mods else code
        if f"{holder.js}.{m.js}" in self.steps:
            if not getattr(self, "stepping", False):
                self.fail(n, f"{holder.js}.{m.js} läuft in Schritten, dieser Aufruf nicht")
            return f"yield* {target}.{m.js}({', '.join(args)})", t, 2
        return f"{target}.{m.js}({', '.join(args)})", t, 20

    def x_call(self, n, plain=False):
        name, args = n.name, n.args
        if n.target is None:
            c = self.cls
            while c:
                if self.own_method(c, name):
                    return self.own_call(n, c, "this")
                if c.node.k == "enum" and name in ("values", "valueOf", "name", "ordinal"):
                    if name in ("name", "ordinal"):
                        return f"this.{name}()", STRING if name == "name" else INT, 20
                    return self.static_call(n, c.js.replace("_", "."))
                c = c.outer
            for imported, static in self.units[self.cls.file].imports:
                if static and imported.endswith("." + name):
                    return self.x_call(N("call", target=N("name", name=imported.split(".")[-2], line=n.line), name=name, args=args, line=n.line), plain)
            self.fail(n, f"Methode {name} unbekannt")
        holder = self.is_type(n.target)
        if holder:
            return self.static_call(n, holder)
        if n.target.k == "super":
            return f"super.{name}({', '.join(self.expr(a)[0] for a in args)})", None, 20
        code, t, prec = self.expr(n.target)
        code = self.wrap(code, prec, 18)
        if t is None:
            self.fail(n, f".{name}() an Unbekanntem ({code})")
        if t.dims:
            if name == "clone":
                return f"{code}.slice()", t, 20
            self.fail(n, f"{t}.{name}()")
        if t.name in FUNCTIONS and name == FUNCTIONS[t.name][0]:
            result = FUNCTIONS[t.name][1]
            result = t.args[-1] if result == -1 and t.args else None if result == -1 else result
            return f"{code}({', '.join(self.expr(a)[0] for a in args)})", result, 20
        info = self.info(t)
        if info:
            if info.functional and info.functional.name == name:
                return f"{code}({', '.join(self.wrap(*self.arg(a, None), 3) for a in args)})", self.resolve_in(info, info.functional.type), 20
            if self.own_method(info, name):
                return self.own_call(n, info, code)
            if info.node.k == "record" and name in info.components and not args:
                return f"{code}.{info.fields[name].js}", self.resolve_in(info, info.fields[name].type), 20
            if name in ("equals",):
                return f"{code}.equals({self.expr(args[0])[0]})", BOOL, 20
            if info.node.k == "enum" and name in ("name", "ordinal", "toString", "getSerializedName", "compareTo"):
                return f"{code}.{name}()", STRING if name != "ordinal" else INT, 20
            self.fail(n, f"{info.js}.{name}() unbekannt")
        if t.name in LISTS | SETS | MAPS:
            return self.collection(n, code, t, plain)
        if t.name == "String":
            return self.string(n, code)
        if t.name == "Identifier" and name == "withSuffix":
            return f"{code} + {self.expr(args[0])[0]}", t, 14
        given = [self.wrap(*self.arg(a, None), 3) for a in args]
        if t.name == "Block" and name == "pick":
            return self.colored(n, code)
        if t.name in SHIMS and name in SHIMS[t.name]:
            result = SHIMS[t.name][name]
            if t.name == "BlockState" and name == "getValue":
                prop = json.loads(given[0]) if given[0].startswith('"') else ""
                result = T("Direction") if prop in ("facing", "vertical_direction") else BOOL if prop in ("waterlogged", "lit", "open", "hanging", "extended", "powered") else INT if prop in (
                    "level", "layers", "candles", "pickles", "rotation", "age") else STRING
            return f"{code}.{name}({', '.join(given)})", result, 20
        if name == "equals":
            return f"J.same({code}, {given[0]})", BOOL, 20
        self.fail(n, f"{t}.{name}() unbekannt")

    def colored(self, n, code):
        """„Blocks.CARPET.pick(farbe)“ mit einer Farbe, die erst im Spiel feststeht: alle sechzehn kommen in die Tabelle."""
        base = code.split(".", 1)[1].removeprefix("dyed_")
        self.blocks.discard("minecraft:" + code.split(".", 1)[1])
        for color in self.colors_in(n.args[0]) or COLORS:
            self.blocks.add(f"minecraft:{color}_{base}")
        return f'B[{self.wrap(self.expr(n.args[0])[0], self.expr(n.args[0])[2], 15)} + "_{base}"]', T("Block"), 20

    def colors_in(self, node, depth=0) -> set:
        """Welche Farben kann dieser Ausdruck liefern? Sieht auch in die eigenen Methoden, die er aufruft."""
        out = set()
        if isinstance(node, N):
            if node.k == "member" and dotted_type(node.target) == "DyeColor":
                out.add(node.name.lower())
            if node.k == "call" and depth < 3:
                holder = self.own_method(self.cls, node.name)
                for m in holder.methods[node.name] if holder else ():
                    out |= self.colors_in(m.body, depth + 1)
            for value in list(node.__dict__.values()):
                out |= self.colors_in(value, depth)
        elif isinstance(node, (list, tuple)):
            for value in node:
                out |= self.colors_in(value, depth)
        return out

    def static_call(self, n, holder):
        name, short = n.name, holder.split(".")[-1]
        info = self.find_class(holder)
        if info:
            if self.own_method(info, name):
                return self.own_call(n, info, info.js, True)
            if info.node.k == "enum" and name in ("values", "valueOf"):
                return f"{info.js}.{name}({', '.join(self.expr(a)[0] for a in n.args)})", T(info.js, (), 1 if name == "values" else 0), 20
            self.fail(n, f"{info.js}.{name}() unbekannt")
        given = [self.typed(a, None) for a in n.args]
        codes = [self.wrap(c, p, 3) for c, _, p in given]
        if short == "Math":
            types = [t for _, t, _ in given]
            if name in ("floorMod", "floorDiv"):
                return f"J.{name}({', '.join(codes)})", INT, 20
            if name == "round":
                return f"Math.round({codes[0]})", INT, 20
            if name in ("max", "min", "abs"):
                return f"Math.{name}({', '.join(codes)})", self.common(types), 20
            if name == "clamp":
                return f"J.clamp({', '.join(codes)})", self.common(types), 20
            if name in ("toRadians", "toDegrees"):
                return f"({codes[0]} * {'Math.PI / 180' if name == 'toRadians' else '180 / Math.PI'})", DOUBLE, 20
            if name == "signum":
                return f"Math.sign({codes[0]})", DOUBLE, 20
            if name in MATH:
                return f"Math.{name}({', '.join(codes)})", MATH[name], 20
        if short == "Mth":
            if name in ("floor", "ceil"):
                return f"Math.{name}({codes[0]})", INT, 20
            if name in ("sin", "cos", "sqrt", "abs"):
                return f"Math.{name}({codes[0]})", FLOAT, 20
            if name == "clamp":
                return f"J.clamp({', '.join(codes)})", self.common([t for _, t, _ in given]), 20
            if name == "nextInt":
                return f"J.between({', '.join(codes)})", INT, 20
        if short == "Integer":
            if name == "signum":
                return f"Math.sign({codes[0]})", INT, 20
            if name == "compare":
                return f"{codes[0]} - {self.wrap(given[1][0], given[1][2], 15)}", INT, 14
        if short == "List" and name == "of":
            t = self.common([t for _, t, _ in given])
            # (ein „int[]“ ist EIN Eintrag der Liste, nur ein Feld von Dingen sind mehrere)
            if len(given) == 1 and given[0][1] and given[0][1].dims and (given[0][1].dims > 1 or given[0][1].name not in NUMBERS | {"boolean"}):
                return f"[...{codes[0]}]", T("List", [t.element()]), 20
            return f"[{', '.join(codes)}]", T("List", [t] if t else ()), 20
        if short == "List" and name == "copyOf":
            return f"[...{codes[0]}]", given[0][1], 20
        if short in ("Set", "EnumSet") and name in ("of", "copyOf", "noneOf"):
            t = self.common([t for _, t, _ in given]) if name == "of" else None
            return f"new Set({'[' + ', '.join(codes) + ']' if name == 'of' else codes[0] if name == 'copyOf' else ''})", T("Set", [t] if t else ()), 20
        if short == "Arrays" and name == "fill":
            return f"{codes[0]}.fill({codes[1]})", VOID, 20
        if short == "Collections" and name == "shuffle":
            return f"J.shuffle({', '.join(codes)})", VOID, 20
        if short == "Component" and name in ("translatable", "literal"):
            return f"J.{name}({', '.join(codes)})", T("Component"), 20
        if short == "KingdomsAtWar" and name == "id":
            return f'"kingdomsatwar:" + {codes[0]}', T("Identifier"), 14
        if short == "RandomSupport" and name == "mixStafford13":
            return f"J.mix({codes[0]})", LONG, 20
        if short == "Util" and name == "shuffle":
            return f"J.shuffle({', '.join(codes)})", VOID, 20
        if short == "System" and name in ("currentTimeMillis", "nanoTime"):
            return "0", LONG, 20
        if short == "String" and name in ("valueOf", "join"):
            return (f"String({codes[0]})" if name == "valueOf" else f"J.join({', '.join(codes)})"), STRING, 20
        if short in STATIC and name in STATIC[short]:
            return f"J.{short}.{name}({', '.join(codes)})", STATIC[short][name], 20
        self.fail(n, f"{holder}.{name}() unbekannt")

    def string(self, n, code):
        given = [self.expr(a)[0] for a in n.args]
        if n.name in ("toLowerCase", "toUpperCase"):
            return f"{code}.{n.name}()", STRING, 20
        if n.name in ("startsWith", "endsWith", "contains", "equals", "isEmpty"):
            js = {"contains": f"{code}.includes({', '.join(given)})", "equals": f"({code} === {', '.join(given)})", "isEmpty": f"({code} === \"\")"}.get(
                n.name, f"{code}.{n.name}({', '.join(given)})")
            return js, BOOL, 20
        if n.name == "length":
            return f"{code}.length", INT, 20
        if n.name == "charAt":
            return f"{code}[{given[0]}]", CHAR, 20
        if n.name in ("substring", "replace", "repeat", "trim"):
            return f"{code}.{n.name}({', '.join(given)})", STRING, 20
        if n.name == "hashCode":
            return f"J.hash({code})", INT, 20
        self.fail(n, f"String.{n.name}() unbekannt")

    def collection(self, n, code, t, plain):
        """List, Deque, Map und Set von Java auf Feldern, Map und Set von JavaScript."""
        name, args = n.name, n.args
        element = t.args[0] if t.args else None
        function = None
        if args and args[-1].k == "lambda":
            kinds = {"filter": T("Predicate", [element]), "anyMatch": T("Predicate", [element]), "allMatch": T("Predicate", [element]), "noneMatch": T("Predicate", [element]),
                     "removeIf": T("Predicate", [element]), "map": T("Function", [element, OBJECT]), "forEach": T("Consumer", [element]), "mapToInt": T("ToIntFunction", [element])}
            function = kinds.get(name)
            if t.name in MAPS:
                function = T("Function", [element, t.args[1] if len(t.args) > 1 else OBJECT])
        self.result_type = None
        given = []
        for i, a in enumerate(args):
            wanted = function if a.k == "lambda" else element if a.k != "lambda" and i == len(args) - 1 and t.name not in MAPS else None
            c, _, p = self.typed(a, wanted)
            given.append((self.wrap(c, p, 3), _))
        c = [g[0] for g in given]
        if name == "size":
            return (f"{code}.length" if t.name in LISTS else f"{code}.size"), INT, 20
        if name == "isEmpty":
            return (f"{code}.length === 0" if t.name in LISTS else f"{code}.size === 0"), BOOL, 11
        if t.name in MAPS:
            value = t.args[1] if len(t.args) > 1 else None
            if name == "get":
                return f"{code}.get({c[0]})", value, 20
            if name == "put":
                return f"{code}.set({', '.join(c)})", value, 20
            if name == "containsKey":
                return f"{code}.has({c[0]})", BOOL, 20
            if name == "remove":
                return f"{code}.delete({c[0]})", value, 20
            if name in ("computeIfAbsent", "getOrDefault"):
                return f"J.{name}({code}, {', '.join(c)})", value, 20
            if name == "clear":
                return f"{code}.clear()", VOID, 20
            if name in ("keySet", "values"):
                return f"[...{code}.{'keys' if name == 'keySet' else 'values'}()]", T("List", [element if name == "keySet" else value]), 20
            self.fail(n, f"Map.{name}()")
        if t.name in SETS:
            if name == "add":
                return (f"{code}.add({c[0]})" if plain else f"J.addNew({code}, {c[0]})"), BOOL, 20
            if name == "contains":
                return f"{code}.has({c[0]})", BOOL, 20
            if name == "remove":
                return f"{code}.delete({c[0]})", BOOL, 20
            if name == "clear":
                return f"{code}.clear()", VOID, 20
            if name == "stream":
                return f"[...{code}]", T("List", t.args), 20
            if name == "addAll":
                return f"J.addAll({code}, {c[0]})", BOOL, 20
            self.fail(n, f"Set.{name}()")
        if name == "getRandomDirection":
            return f"J.randomOf({code}, {c[0]})", element, 20
        same = {"get": f"{code}[{c[0] if c else ''}]", "getFirst": f"{code}[0]", "peek": f"{code}[0]", "peekFirst": f"{code}[0]", "getLast": f"{code}.at(-1)", "peekLast": f"{code}.at(-1)",
                "poll": f"{code}.shift()", "pollFirst": f"{code}.shift()", "removeFirst": f"{code}.shift()", "pop": f"{code}.shift()", "removeLast": f"{code}.pop()", "pollLast": f"{code}.pop()"}
        if name in same:
            return same[name], element, 20
        if name in ("add", "offer", "addLast"):
            return (f"{code}.push({c[0]})" if len(c) == 1 else f"{code}.splice({c[0]}, 0, {c[1]})"), BOOL, 20
        if name in ("push", "addFirst"):
            return f"{code}.unshift({c[0]})", VOID, 20
        if name == "set":
            return f"{code}[{c[0]}] = {c[1]}", element, 3
        if name == "addAll":
            return f"{code}.push(...{c[0]})", BOOL, 20
        if name == "contains":
            return f"{code}.includes({c[0]})", BOOL, 20
        if name == "indexOf":
            return f"{code}.indexOf({c[0]})", INT, 20
        if name == "clear":
            return f"{code}.length = 0", VOID, 3
        if name == "remove":
            if given[0][1] and given[0][1].name in ("int", "short"):
                return f"{code}.splice({c[0]}, 1)[0]", element, 20
            return f"J.remove({code}, {c[0]})", BOOL, 20
        if name == "removeIf":
            return f"J.removeIf({code}, {c[0]})", BOOL, 20
        if name in ("stream", "toList", "iterator"):
            return code, T("List", t.args), 20
        if name == "sort":
            return f"{code}.sort({c[0]})", VOID, 20
        if name == "filter":
            return f"{code}.filter({c[0]})", t, 20
        if name == "map":
            return f"{code}.map({c[0]})", T("List", [self.result_type or OBJECT]), 20
        if name in ("anyMatch", "allMatch"):
            return f"{code}.{'some' if name == 'anyMatch' else 'every'}({c[0]})", BOOL, 20
        if name == "noneMatch":
            return f"!{code}.some({c[0]})", BOOL, 16
        if name == "forEach":
            return f"{code}.forEach({c[0]})", VOID, 20
        if name == "reversed":
            return f"[...{code}].reverse()", t, 20
        self.fail(n, f"List.{name}()")


NUMBER_ORDER = ["byte", "short", "char", "int", "long", "float", "double"]
COLORS = ("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black")


def path_of(n) -> str | None:
    if n.k == "name":
        return n.name
    if n.k == "member":
        base = path_of(n.target)
        return f"{base}.{n.name}" if base else None
    return None


def dotted_type(n) -> str:
    return (path_of(n) or "").split(".")[-1]
