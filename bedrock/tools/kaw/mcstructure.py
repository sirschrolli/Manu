"""Bauwerksdateien von Bedrock (.mcstructure): NBT mit kleinem Ende voran, Fassung 2 (die Blockliste ist ein IntArray). Schreiben, lesen, drehen.

Ein Bauwerk ist hier ein `Structure`: ein numpy-Feld `blocks[x, y, z]` mit Nummern der Palette (−1: das Gelände bleibt, wie es ist), die Palette
(`(Name, ((Zustand, Wert), …))`), dazu Wasser in Blöcken (`water`), Blockentitäten und Wesen."""
from __future__ import annotations

import struct
from pathlib import Path

import numpy as np

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTES, STRING, LIST, COMPOUND, INTS, LONGS = range(13)
#: Stand der Blockzustände (1.26.70): So muss das Spiel beim Laden nichts umrechnen
BLOCK_VERSION = (1 << 24) | (26 << 16) | (70 << 8)


class Tag:
    """Ein Wert mit ausdrücklicher Art, wo Python sie nicht verrät (Byte, Short, Long …)."""
    __slots__ = ("kind", "value")

    def __init__(self, kind, value):
        self.kind, self.value = kind, value


def byte(v):
    return Tag(BYTE, int(v))


def short(v):
    return Tag(SHORT, int(v))


def long(v):
    return Tag(LONG, int(v))


def double(v):
    return Tag(DOUBLE, float(v))


def ints(v):
    return Tag(LIST, (INT, [int(x) for x in v]))


def floats(v):
    return Tag(LIST, (FLOAT, [float(x) for x in v]))


def _kind(v):
    if isinstance(v, Tag):
        return v.kind
    if isinstance(v, bool):
        return BYTE
    if isinstance(v, int):
        return INT
    if isinstance(v, float):
        return FLOAT
    if isinstance(v, str):
        return STRING
    if isinstance(v, np.ndarray):
        return INTS
    if isinstance(v, dict):
        return COMPOUND
    if isinstance(v, (list, tuple)):
        return LIST
    raise TypeError(type(v))


_NUMBERS = {BYTE: struct.Struct("<b"), SHORT: struct.Struct("<h"), INT: struct.Struct("<i"), LONG: struct.Struct("<q"),
            FLOAT: struct.Struct("<f"), DOUBLE: struct.Struct("<d")}


def _payload(out: bytearray, kind, v) -> None:
    if isinstance(v, Tag):
        v = v.value
    if kind in _NUMBERS:
        out += _NUMBERS[kind].pack(v)
    elif kind == STRING:
        raw = v.encode("utf-8")
        out += struct.pack("<H", len(raw)) + raw
    elif kind == INTS:
        a = np.asarray(v, dtype="<i4")
        out += struct.pack("<i", a.size) + a.tobytes()
    elif kind == LIST:
        if isinstance(v, tuple) and len(v) == 2 and isinstance(v[1], list) and isinstance(v[0], int):
            inner, items = v
        else:
            items = list(v)
            inner = _kind(items[0]) if items else END
        out += struct.pack("<bi", inner, len(items))
        for item in items:
            _payload(out, inner, item)
    elif kind == COMPOUND:
        for name, item in v.items():
            k = _kind(item)
            raw = name.encode("utf-8")
            out += struct.pack("<bH", k, len(raw)) + raw
            _payload(out, k, item)
        out.append(END)
    else:
        raise TypeError(kind)


def dumps(root: dict) -> bytes:
    out = bytearray(struct.pack("<bH", COMPOUND, 0))
    _payload(out, COMPOUND, root)
    return bytes(out)


class _Reader:
    def __init__(self, data: bytes):
        self.d, self.i = data, 0

    def number(self, kind):
        s = _NUMBERS[kind]
        v = s.unpack_from(self.d, self.i)[0]
        self.i += s.size
        return v

    def text(self):
        n = struct.unpack_from("<H", self.d, self.i)[0]
        self.i += 2 + n
        return self.d[self.i - n:self.i].decode("utf-8")

    def value(self, kind):
        if kind in _NUMBERS:
            return self.number(kind)
        if kind == STRING:
            return self.text()
        if kind == INTS:
            n = self.number(INT)
            self.i += 4 * n
            return np.frombuffer(self.d, "<i4", n, self.i - 4 * n)
        if kind == LIST:
            inner, n = self.number(BYTE), self.number(INT)
            if inner == INT:
                self.i += 4 * n
                return np.frombuffer(self.d, "<i4", n, self.i - 4 * n)
            return [self.value(inner) for _ in range(n)]
        if kind == COMPOUND:
            out = {}
            while (k := self.number(BYTE)) != END:
                name = self.text()
                out[name] = self.value(k)
            return out
        raise TypeError(kind)


def loads(data: bytes) -> dict:
    r = _Reader(data)
    kind = r.number(BYTE)
    r.text()
    return r.value(kind)


class Structure:
    """Ein Stück Bauwerk, fertig zum Schreiben. `blocks`: Palettennummern (−1 lässt das Gelände stehen), `water`: Wasser im selben Block."""

    def __init__(self, blocks: np.ndarray, palette: list, water: np.ndarray | None = None, block_entities: dict | None = None,
                 entities: list | None = None, ticks: dict | None = None):
        self.blocks, self.palette, self.water = blocks, palette, water
        self.block_entities, self.entities, self.ticks = block_entities or {}, entities or [], ticks or {}

    @property
    def size(self):
        return self.blocks.shape

    def compact(self) -> "Structure":
        """Wirft unbenutzte Einträge der Palette hinaus."""
        used = np.unique(self.blocks)
        used = used[used >= 0]
        table = np.full(len(self.palette) + 1, -1, np.int32)
        table[used] = np.arange(len(used))
        self.blocks = table[self.blocks]          # (−1 greift auf den letzten Eintrag: ebenfalls −1)
        self.palette = [self.palette[i] for i in used]
        return self

    def cut(self, x0, y0, z0, x1, y1, z1) -> "Structure":
        """Das Teilstück von (x0, y0, z0) bis ausschließlich (x1, y1, z1)."""
        inside = lambda p: x0 <= p[0] < x1 and y0 <= p[1] < y1 and z0 <= p[2] < z1  # noqa: E731
        shift = lambda p: (p[0] - x0, p[1] - y0, p[2] - z0)  # noqa: E731
        part = Structure(self.blocks[x0:x1, y0:y1, z0:z1].copy(), self.palette, None if self.water is None else self.water[x0:x1, y0:y1, z0:z1].copy(),
                         {shift(p): v for p, v in self.block_entities.items() if inside(p)},
                         [(shift(p), v) for p, v in self.entities if inside(tuple(int(c // 1) for c in p))],
                         {shift(p): v for p, v in self.ticks.items() if inside(p)})
        return part.compact()

    def nbt(self) -> dict:
        sx, sy, sz = self.size
        palette = [{"name": name, "states": {k: (byte(v) if isinstance(v, bool) else v) for k, v in states}, "version": BLOCK_VERSION}
                   for name, states in self.palette]
        layers = [self.blocks.reshape(-1)]
        if self.water is not None and self.water.any():
            index = next((i for i, (name, states) in enumerate(self.palette) if name == "minecraft:water" and dict(states) == {"liquid_depth": 0}), None)
            if index is None:
                index = len(palette)
                palette.append({"name": "minecraft:water", "states": {"liquid_depth": 0}, "version": BLOCK_VERSION})
            layers.append(np.where(self.water.reshape(-1), index, -1))
        positions = {}
        for (x, y, z), data in self.block_entities.items():
            if "pair" in data:                              # Doppeltruhe: In der Datei steht, wo die andere Hälfte liegt (gezählt ab der Ecke der Kachel), nicht der Schritt dorthin
                right, front, lead = data["pair"]
                data = {k: v for k, v in data.items() if k != "pair"} | {"pairx": x + right, "pairz": z + front, "pairlead": byte(lead)}
            positions[str((x * sy + y) * sz + z)] = {"block_entity_data": {**data, "x": x, "y": y, "z": z}}
        for (x, y, z), queue in self.ticks.items():
            positions.setdefault(str((x * sy + y) * sz + z), {})["tick_queue_data"] = queue
        return {
            "format_version": 2,
            "size": ints((sx, sy, sz)),
            "structure": {
                "block_indices": Tag(LIST, (INTS, layers)),
                "entities": Tag(LIST, (COMPOUND, [e for _, e in self.entities])),
                "palette": {"default": {"block_palette": Tag(LIST, (COMPOUND, palette)), "block_position_data": positions}},
            },
            "structure_world_origin": ints((0, 0, 0)),
        }

    def write(self, file: Path) -> int:
        data = dumps(self.nbt())
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_bytes(data)
        return len(data)


def read(file: Path) -> Structure:
    """Liest eine Datei wieder ein (für Vorschaubilder und Prüfungen)."""
    root = loads(Path(file).read_bytes())
    size = tuple(int(v) for v in root["size"])
    inner = root["structure"]
    layers = [np.asarray(a, np.int32).reshape(size) for a in inner["block_indices"]]
    default = inner["palette"]["default"]
    palette = [(p["name"], tuple(sorted(p["states"].items()))) for p in default["block_palette"]]
    entities = {}
    sy, sz = size[1], size[2]
    for key, data in default["block_position_data"].items():
        i = int(key)
        if "block_entity_data" in data:
            entities[(i // (sy * sz), i // sz % sy, i % sz)] = data["block_entity_data"]
    water = layers[1] >= 0 if len(layers) > 1 else None
    return Structure(layers[0], palette, water, entities, [((0, 0, 0), e) for e in inner["entities"]])
