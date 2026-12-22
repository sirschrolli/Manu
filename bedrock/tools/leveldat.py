"""Schaltet Experimente in einer level.dat ein. Aufruf: leveldat.py level.dat gametest [weiteres …]"""
import struct
import sys

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTES, STRING, LIST, COMPOUND, INTS, LONGS = range(13)


class Reader:
    def __init__(self, data):
        self.d, self.i = data, 0

    def take(self, f):
        v = struct.unpack_from("<" + f, self.d, self.i)
        self.i += struct.calcsize("<" + f)
        return v[0]

    def text(self):
        n = self.take("H")
        self.i += n
        return self.d[self.i - n:self.i]

    def value(self, t):
        if t in (BYTE, SHORT, INT, LONG, FLOAT, DOUBLE):
            return self.take("bhiqfd"[t - 1])
        if t == BYTES:
            return [self.take("b") for _ in range(self.take("i"))]
        if t == STRING:
            return self.text()
        if t == LIST:
            kind, n = self.take("b"), self.take("i")
            return kind, [self.value(kind) for _ in range(n)]
        if t == COMPOUND:
            out = {}
            while (k := self.take("b")) != END:
                name = self.text()
                out[name] = (k, self.value(k))
            return out
        return [self.take("i" if t == INTS else "q") for _ in range(self.take("i"))]


def write(t, v):
    if t in (BYTE, SHORT, INT, LONG, FLOAT, DOUBLE):
        return struct.pack("<" + "bhiqfd"[t - 1], v)
    if t == STRING:
        return struct.pack("<H", len(v)) + v
    if t == LIST:
        return struct.pack("<bi", v[0], len(v[1])) + b"".join(write(v[0], x) for x in v[1])
    if t == COMPOUND:
        return b"".join(struct.pack("<b", k) + struct.pack("<H", len(n)) + n + write(k, x) for n, (k, x) in v.items()) + b"\0"
    f = {BYTES: "b", INTS: "i", LONGS: "q"}[t]
    return struct.pack("<i", len(v)) + b"".join(struct.pack("<" + f, x) for x in v)


def main():
    path, names = sys.argv[1], sys.argv[2:]
    raw = open(path, "rb").read()
    version = struct.unpack_from("<i", raw)[0]
    r = Reader(raw[8:])
    kind, name = r.take("b"), r.text()
    root = r.value(kind)
    experiments = root.setdefault(b"experiments", (COMPOUND, {}))[1]
    for n in list(names) + ["experiments_ever_used", "saved_with_toggled_experiments"]:
        experiments[n.encode()] = (BYTE, 1)
    root[b"cheatsEnabled"] = (BYTE, 1)
    body = struct.pack("<b", kind) + struct.pack("<H", len(name)) + name + write(COMPOUND, root)
    open(path, "wb").write(struct.pack("<ii", version, len(body)) + body)
    print("Experimente:", ", ".join(names))


if __name__ == "__main__":
    main()
