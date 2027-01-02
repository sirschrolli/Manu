"""Packt eine Vorbis-Datei verlustlos enger: squeeze(ogg) -> ogg, Abtastwert für Abtastwert dasselbe Ergebnis.

libvorbis legt jeder Datei dieselben fertigen Codebücher bei (rund 3,7 KB), gleich ob der Klang drei Minuten dauert oder ein Schritt im Gras ist. Bei
2.700 kurzen Geräuschen wären das zehn von 45 MB. Hier wird die Datei bis auf die einzelnen Symbole gelesen; Codebücher, Klassen und Aufteilungen, die sie nicht
benutzt, fallen weg, und die übrigen bekommen Huffman-Längen nach der wirklichen Häufigkeit. Es entsteht eine ganz gewöhnliche Vorbis-Datei (gleiche Bauart wie von
libvorbis: Lücken im Codebuch, vollständige Bäume), die jeder Dekoder liest.

Grundlage: die Beschreibung „Vorbis I“ von Xiph.org. Bekommt squeeze() etwas, das es nicht kennt, gibt es die Datei unverändert zurück."""
import heapq
import struct
import zlib
from functools import lru_cache
from itertools import chain

#: Hochzählen, wenn sich das Ergebnis ändert (geht in den Namen im Zwischenspeicher ein)
VERSION = 2


class Broken(Exception):
    """Diese Datei benutzt etwas, das wir nicht anfassen."""


# --------------------------------------------------------------------------------------------------------------------------------------------- Ogg

_REVERSED = bytes(int(f"{i:08b}"[::-1], 2) for i in range(256))


def _checksum(page: bytes) -> int:
    """CRC-32 von Ogg (Polynom 04c11db7, nicht gespiegelt), gerechnet mit dem gespiegelten von zlib."""
    crc = zlib.crc32(page.translate(_REVERSED), 0xFFFFFFFF) ^ 0xFFFFFFFF
    return int(f"{crc:032b}"[::-1], 2)


def read_pages(data: bytes):
    """[(Stelle in Abtastwerten, [fertige Pakete])] je Seite; Pakete über Seitengrenzen werden zusammengesetzt."""
    at, pages, open_part = 0, [], b""
    while at < len(data):
        if data[at:at + 4] != b"OggS":
            raise Broken("keine Ogg-Seite")
        granule, count = struct.unpack_from("<q", data, at + 6)[0], data[at + 26]
        sizes = data[at + 27:at + 27 + count]
        body, packets = at + 27 + count, []
        for size in sizes:
            open_part += data[body:body + size]
            body += size
            if size < 255:
                packets.append(open_part)
                open_part = b""
        pages.append((granule, packets))
        at = body
    return pages


def write_pages(pages, serial=1) -> bytes:
    """Gegenstück: [(Stelle, [Pakete])] -> Datei. Eine Seite fasst höchstens 255 Abschnitte zu 255 Byte."""
    out, number = [], 0
    for index, (granule, packets) in enumerate(pages):
        table = b"".join(b"\xff" * (len(p) // 255) + bytes([len(p) % 255]) for p in packets)
        if len(table) > 255:
            raise Broken("Seite zu groß")
        flags = (2 if index == 0 else 0) | (4 if index == len(pages) - 1 else 0)
        head = b"OggS\0" + bytes([flags]) + struct.pack("<qII", granule, serial, number)
        body = bytes([len(table)]) + table + b"".join(packets)
        out.append(head + struct.pack("<I", _checksum(head + b"\0\0\0\0" + body)) + body)
        number += 1
    return b"".join(out)


def merge(pages, most=255):
    """Fasst Tonseiten zusammen, solange die Abschnitte reichen – jede Seite kostet 27 Byte und mehr. Die letzte bleibt für sich: Aus ihrer Stelle liest der
    Dekoder, wo der Klang endet, und manche (ffmpeg) deuten das falsch, wenn sie zugleich die erste ist."""
    out = []
    for index, (granule, packets) in enumerate(pages):
        need = sum(len(p) // 255 + 1 for p in packets)
        if out and index < len(pages) - 1 and out[-1][2] + need <= most:
            last = out[-1]
            out[-1] = (granule, last[1] + packets, last[2] + need)
        else:
            out.append((granule, list(packets), need))
    return [(g, p) for g, p, _ in out]


def split(pages, sizes):
    """Liegt aller Ton auf einer Seite, kommt ihr Ende auf eine zweite (`sizes`: Blocklänge je Paket). So steht nach der ersten fest, wo der Klang ist, und die
    zweite sagt nur noch, wo er aufhört – das deutet jeder Dekoder gleich."""
    if len(pages) != 1 or len(pages[0][1]) < 3:
        return pages
    (end, packets), at, cut = pages[0], 0, None
    for i in range(1, len(packets) - 1):
        at += (sizes[i - 1] + sizes[i]) // 4                           # jedes Paket ergibt mit dem davor je ein Viertel beider Blöcke
        if at <= end:
            cut = (i + 1, at)
    return [(cut[1], packets[:cut[0]]), (end, packets[cut[0]:])] if cut else pages


# -------------------------------------------------------------------------------------------------------------------------------------------- Bits


class Reader:
    """Liest Bits, das niedrigste zuerst."""

    def __init__(self, data: bytes, skip=0):
        self.value, self.at, self.size = int.from_bytes(data, "little"), skip * 8, len(data) * 8

    def __call__(self, n: int) -> int:
        if self.at + n > self.size:
            raise Broken("Kopf zu kurz")
        value = self.value >> self.at & (1 << n) - 1
        self.at += n
        return value


def bits(value: int, n: int) -> str:
    """Zahl als Bitfolge in Schreibrichtung (niedrigstes zuerst)."""
    return format(value, f"0{n}b")[::-1] if n else ""


def pack(text: str) -> bytes:
    return int(text[::-1], 2).to_bytes((len(text) + 7) // 8, "little") if text else b"\0"


def ilog(x: int) -> int:
    return x.bit_length()


# -------------------------------------------------------------------------------------------------------------------------------------- Codebücher


class Book:
    def __init__(self, read: Reader):
        if read(24) != 0x564342:
            raise Broken("kein Codebuch")
        self.dims, self.entries = read(16), read(24)
        if read(1):                                                    # aufsteigend geordnet
            self.lengths, length = [], read(5) + 1
            while len(self.lengths) < self.entries:
                self.lengths += [length] * read(ilog(self.entries - len(self.lengths)))
                length += 1
        elif read(1):                                                  # mit Lücken
            self.lengths = [read(5) + 1 if read(1) else 0 for _ in range(self.entries)]
        else:
            self.lengths = [read(5) + 1 for _ in range(self.entries)]
        start = read.at
        self.kind = read(4)
        if self.kind:
            read(32), read(32)
            width = read(4) + 1
            read(1)
            values = self._lattice() if self.kind == 1 else self.entries * self.dims
            read(width * values)
        self.values = bits(read.value >> start & (1 << read.at - start) - 1, read.at - start)      # die Werte bleiben, wie sie sind

    def _lattice(self) -> int:
        n = int(self.entries ** (1 / self.dims)) + 1
        while n ** self.dims > self.entries:
            n -= 1
        return n

    def written(self, lengths) -> str:
        """Dasselbe Buch mit anderen Längen (0: Eintrag ungenutzt)."""
        out = [bits(0x564342, 24), bits(self.dims, 16), bits(self.entries, 24), "0"]
        out += ["0"] + [bits(n - 1, 5) for n in lengths] if all(lengths) else ["1"] + ["1" + bits(n - 1, 5) if n else "0" for n in lengths]
        return "".join(out) + self.values


def codewords(lengths):
    """Die Wörter zu den Längen, nach der Regel von Vorbis: der Reihe nach bekommt jeder Eintrag das kleinste freie Wort seiner Länge."""
    free, out = [0] * 34, []
    for length in lengths:
        if not length:
            out.append(None)
            continue
        word = free[length]
        if word >> length:
            raise Broken("Codebuch übervoll")
        out.append(format(word, f"0{length}b"))                        # das oberste Bit steht im Strom zuerst
        for j in range(length, 0, -1):
            if free[j] & 1:
                free[j] = free[1] + 1 if j == 1 else free[j - 1] << 1
                break
            free[j] += 1
        for j in range(length + 1, 33):
            if free[j] >> 1 != word:
                break
            word, free[j] = free[j], free[j - 1] << 1
    return out


def huffman(counts) -> dict:
    """Eintrag -> Länge für die gegebenen Häufigkeiten (mindestens zwei Einträge)."""
    heap = [(n, i, (entry,)) for i, (entry, n) in enumerate(sorted(counts.items()))]
    heapq.heapify(heap)
    lengths, fresh = dict.fromkeys(counts, 0), len(heap)
    while len(heap) > 1:
        a, _, left = heapq.heappop(heap)
        b, _, right = heapq.heappop(heap)
        for entry in left + right:
            lengths[entry] += 1
        heapq.heappush(heap, (a + b, fresh, left + right))
        fresh += 1
    if max(lengths.values()) > 24:
        raise Broken("Baum zu tief")
    return lengths


# --------------------------------------------------------------------------------------------------------------------------------------------- Kopf

#: Feste Felder bekommen Symbole wie die Codebücher: Breite w, Wert v -> (1 << w) + v (1 bis 8 Bit breit). Codebücher beginnen dahinter.
FIRST = 512
WIDTH = 11


class Floor:
    def __init__(self, read: Reader):
        if read(16) != 1:
            raise Broken("Hüllkurve nach alter Art")
        self.parts = [read(4) for _ in range(read(5))]
        self.classes = []
        for _ in range(max(self.parts, default=-1) + 1):
            dims, sub = read(3) + 1, read(2)
            master = read(8) if sub else -1
            self.classes.append((dims, sub, master, [read(8) - 1 for _ in range(1 << sub)]))
        self.multiplier, self.range_bits = read(2), read(4)
        self.places = [read(self.range_bits) for c in self.parts for _ in range(self.classes[c][0])]
        self.width = ilog((256, 128, 86, 64)[self.multiplier] - 1)

    def written(self, number) -> str:
        out = [bits(1, 16), bits(len(self.parts), 5), *(bits(c, 4) for c in self.parts)]
        for dims, sub, master, books in self.classes:
            out += [bits(dims - 1, 3), bits(sub, 2), bits(number[master], 8) if sub else "", *(bits(number.get(b, -1) + 1, 8) for b in books)]
        return "".join(out + [bits(self.multiplier, 2), bits(self.range_bits, 4), *(bits(x, self.range_bits) for x in self.places)])


class Residue:
    def __init__(self, read: Reader):
        self.kind = read(16)
        self.begin, self.end, self.size = read(24), read(24), read(24) + 1
        self.classes, self.classbook = read(6) + 1, read(8)
        if self.kind > 2:
            raise Broken("Rest unbekannter Art")
        cascades = []
        for _ in range(self.classes):
            low = read(3)
            cascades.append(low | (read(5) << 3 if read(1) else 0))
        self.books = [[read(8) if c >> j & 1 else -1 for j in range(8)] for c in cascades]

    def written(self, number) -> str:
        out = [bits(self.kind, 16), bits(self.begin, 24), bits(self.end, 24), bits(self.size - 1, 24), bits(self.classes - 1, 6), bits(number[self.classbook], 8)]
        kept = [[number.get(b, -1) for b in books] for books in self.books]
        for books in kept:
            cascade = sum(1 << j for j, b in enumerate(books) if b >= 0)
            out += [bits(cascade & 7, 3), "1" + bits(cascade >> 3, 5) if cascade >> 3 else "0"]
        return "".join(out + [bits(b, 8) for books in kept for b in books if b >= 0])


class Mapping:
    def __init__(self, read: Reader, channels: int):
        if read(16):
            raise Broken("Zuordnung unbekannter Art")
        submaps = read(4) + 1 if read(1) else 1
        wide = ilog(channels - 1)
        self.steps = [(read(wide), read(wide)) for _ in range(read(8) + 1)] if read(1) else []
        if read(2):
            raise Broken("Zuordnung mit unbekanntem Feld")
        self.mux = [read(4) for _ in range(channels)] if submaps > 1 else [0] * channels
        self.submaps, self.wide = [], wide
        for _ in range(submaps):
            read(8)
            self.submaps.append((read(8), read(8)))

    def written(self, floors, residues) -> str:
        out = [bits(0, 16), "1" + bits(len(self.submaps) - 1, 4) if len(self.submaps) > 1 else "0"]
        out.append("1" + bits(len(self.steps) - 1, 8) + "".join(bits(a, self.wide) + bits(b, self.wide) for a, b in self.steps) if self.steps else "0")
        out.append("00" + ("".join(bits(m, 4) for m in self.mux) if len(self.submaps) > 1 else ""))
        return "".join(out + [bits(0, 8) + bits(floors.index(f), 8) + bits(residues.index(r), 8) for f, r in self.submaps])


class Setup:
    """Kopf einer Datei, dazu Tabellen zum schnellen Lesen der Pakete."""

    def __init__(self, ident: bytes, setup: bytes):
        self.channels = ident[11]
        self.blocks = (1 << (ident[28] & 15), 1 << (ident[28] >> 4))
        read = Reader(setup, 7)
        self.books = [Book(read) for _ in range(read(8) + 1)]
        for _ in range(read(6) + 1):
            read(16)
        self.floors = [Floor(read) for _ in range(read(6) + 1)]
        self.residues = [Residue(read) for _ in range(read(6) + 1)]
        self.mappings = [Mapping(read, self.channels) for _ in range(read(6) + 1)]
        self.modes = []
        for _ in range(read(6) + 1):
            flag = read(1)
            if read(32):
                raise Broken("Fenster unbekannter Art")
            self.modes.append((flag, read(8)))
        if not read(1):
            raise Broken("Kopf ohne Schlussbit")
        self.mode_bits = ilog(len(self.modes) - 1)
        self.first, at = [], FIRST
        for book in self.books:
            self.first.append(at)
            at += book.entries
        self.symbols = at
        self.tables = [self._table(i) for i in range(len(self.books))]
        self.plans = [self._plan(r) for r in self.residues]

    def _table(self, index):
        """(Feld, Maske, lange Wörter): Feld[nächste Bits] = Symbol << 5 | Länge; -1, wenn das Wort länger ist als WIDTH."""
        book, first = self.books[index], self.first[index]
        used = [n for n in book.lengths if n]
        if not used:
            return [-1], 0, {}
        if len(used) == 1:                                             # ein einziger Eintrag: ein Bit, gleich welches
            only = next(i for i, n in enumerate(book.lengths) if n)
            return [first + only << 5 | 1] * 2, 1, {}
        width = min(max(used), WIDTH)
        table, far = [-1] * (1 << width), {}
        for entry, word in enumerate(codewords(book.lengths)):
            if word is None:
                continue
            value, n = int(word[::-1], 2), len(word)
            packed = first + entry << 5 | n
            if n > 31:
                raise Broken("Wort zu lang")
            if n <= width:
                for i in range(value, 1 << width, 1 << n):
                    table[i] = packed
            else:
                far[n, value] = packed
        return table, (1 << width) - 1, far

    def _plan(self, residue):
        """Je Klassenwort die Klassen seiner Abschnitte; je Klasse und Durchgang (Codebuch, Wörter je Abschnitt)."""
        book = self.books[residue.classbook]
        words = []
        for word in range(book.entries):
            parts = []
            for _ in range(book.dims):
                parts.append(word % residue.classes)
                word //= residue.classes
            words.append(parts[::-1])
        passes = []
        for j in range(8):
            row = []
            for books in residue.books:
                if books[j] < 0:
                    row.append(None)
                    continue
                if residue.size % self.books[books[j]].dims:
                    raise Broken("Abschnitt geht nicht auf")
                row.append((*self.tables[books[j]], range(residue.size // self.books[books[j]].dims)))
            passes.append(row if any(row) else None)
        while passes and passes[-1] is None:
            passes.pop()
        return book.dims, words, passes

    # ------------------------------------------------------------------------------------------------------------------------------- Pakete lesen

    @staticmethod
    def _far(far, stream, at):
        """Ein Wort, das länger ist als das Feld."""
        for n in range(WIDTH + 1, 32):
            packed = far.get((n, stream >> at & (1 << n) - 1))
            if packed is not None:
                return packed
        raise Broken("unbekanntes Wort")

    def symbols_of(self, packet: bytes):
        """Zerlegt ein Tonpaket in seine Symbole."""
        stream, tables, first = int.from_bytes(packet, "little"), self.tables, self.first
        if stream & 1:
            raise Broken("kein Tonpaket")
        out, at = [2], 1
        push = out.append
        mode = 0
        if self.mode_bits:
            mode = stream >> 1 & (1 << self.mode_bits) - 1
            push((1 << self.mode_bits) + mode)
            at += self.mode_bits
        flag, number = self.modes[mode]
        mapping = self.mappings[number]
        if flag:
            push(2 + (stream >> at & 1))
            push(2 + (stream >> at + 1 & 1))
            at += 2
        loud = []
        for channel in range(self.channels):
            floor = self.floors[mapping.submaps[mapping.mux[channel]][0]]
            on = stream >> at & 1
            at += 1
            push(2 + on)
            loud.append(on)
            if not on:
                continue
            wide = floor.width
            for _ in (0, 1):
                push((1 << wide) + (stream >> at & (1 << wide) - 1))
                at += wide
            for part in floor.parts:
                dims, sub, master, books = floor.classes[part]
                choice = 0
                if sub:
                    table, mask, far = tables[master]
                    found = table[stream >> at & mask]
                    if found < 0:
                        found = self._far(far, stream, at)
                    at += found & 31
                    push(found >> 5)
                    choice = (found >> 5) - first[master]
                for _ in range(dims):
                    book = books[choice & (1 << sub) - 1]
                    choice >>= sub
                    if book < 0:
                        continue
                    table, mask, far = tables[book]
                    found = table[stream >> at & mask]
                    if found < 0:
                        found = self._far(far, stream, at)
                    at += found & 31
                    push(found >> 5)
        for a, b in mapping.steps:
            if loud[a] or loud[b]:
                loud[a] = loud[b] = 1
        half = self.blocks[flag] >> 1
        for sub, (_, number) in enumerate(mapping.submaps):
            vectors = [loud[c] for c in range(self.channels) if mapping.mux[c] == sub]
            residue = self.residues[number]
            if residue.kind == 2:
                size, vectors = half * len(vectors), [1] if any(vectors) else []
            else:
                size, vectors = half, [1] * sum(vectors)
            count = (min(residue.end, size) - min(residue.begin, size)) // residue.size
            if not vectors or count <= 0:
                continue
            per_word, words, passes = self.plans[number]
            table, mask, far = tables[residue.classbook]
            base = first[residue.classbook]
            chosen = [[] for _ in vectors]
            for step in range(max(1, len(passes))):
                row = passes[step] if step < len(passes) else None
                for start in range(0, count, per_word):
                    if step == 0:
                        for classes in chosen:
                            found = table[stream >> at & mask]
                            if found < 0:
                                found = self._far(far, stream, at)
                            at += found & 31
                            push(found >> 5)
                            classes += words[(found >> 5) - base]
                    if row is None:
                        continue
                    for index in range(start, min(start + per_word, count)):
                        for classes in chosen:
                            work = row[classes[index]]
                            if work is None:
                                continue
                            field, narrow, long, times = work
                            for _ in times:
                                found = field[stream >> at & narrow]
                                if found < 0:
                                    found = self._far(long, stream, at)
                                at += found & 31
                                push(found >> 5)
        if at > len(packet) * 8:
            raise Broken("Paket zu kurz")
        return out

    def block(self, symbols) -> int:
        """Blocklänge eines zerlegten Pakets."""
        return self.blocks[self.modes[symbols[1] - (1 << self.mode_bits) if self.mode_bits else 0][0]]

    # -------------------------------------------------------------------------------------------------------------------------------- neu schreiben

    def rebuilt(self, packets):
        """(neuer Kopf, neue Pakete) für die Symbole aller Pakete."""
        import numpy as np
        counts = np.bincount(np.fromiter(chain.from_iterable(packets), dtype=np.int64), minlength=self.symbols)
        modes = {p[1] - (1 << self.mode_bits) if self.mode_bits else 0 for p in packets}
        some = min(modes)
        # Eine Betriebsart, die kein Paket benutzt, teilt sich die Zuordnung mit einer benutzten: So fallen ihre Bücher weg, ohne dass sich ein Paket ändert.
        targets = [self.modes[m if m in modes else some][1] for m in range(len(self.modes))]
        mappings = sorted(set(targets))
        floors = sorted({f for m in mappings for f, _ in self.mappings[m].submaps})
        residues = sorted({r for m in mappings for _, r in self.mappings[m].submaps})
        code = [bits(i - (1 << ilog(i) - 1), ilog(i) - 1) if i > 1 else "" for i in range(FIRST)] + [""] * (self.symbols - FIRST)
        must = {self.residues[r].classbook for r in residues} | {c[2] for f in floors for c in self.floors[f].classes if c[1]}
        number, written = {}, []
        for index, book in enumerate(self.books):
            first = self.first[index]
            used = np.nonzero(counts[first:first + book.entries])[0]
            if not len(used) and index not in must:
                continue
            if book.entries < 2:
                raise Broken("Codebuch mit einem Eintrag")
            tally = {int(e): int(counts[first + e]) for e in used}
            for spare in (0, 1):                                       # ein Baum braucht zwei Blätter
                if len(tally) < 2:
                    tally.setdefault(spare, 0)
            lengths = [0] * book.entries
            for entry, n in huffman(tally).items():
                lengths[entry] = n
            for entry, word in enumerate(codewords(lengths)):
                if word:
                    code[first + entry] = word
            number[index] = len(written)
            written.append(book.written(lengths))
        text = [bits(len(written) - 1, 8), *written, bits(0, 6), bits(0, 16),
                bits(len(floors) - 1, 6), *(self.floors[f].written(number) for f in floors),
                bits(len(residues) - 1, 6), *(self.residues[r].written(number) for r in residues),
                bits(len(mappings) - 1, 6), *(self.mappings[m].written(floors, residues) for m in mappings),
                bits(len(self.modes) - 1, 6), *(bits(flag, 1) + bits(0, 32) + bits(mappings.index(t), 8) for (flag, _), t in zip(self.modes, targets)), "1"]
        look = code.__getitem__
        return b"\x05vorbis" + pack("".join(text)), [pack("".join(map(look, p))) for p in packets]


@lru_cache(maxsize=12)
def _setup(ident: bytes, setup: bytes) -> Setup:
    return Setup(ident, setup)


def squeeze(data: bytes) -> bytes:
    """Dieselbe Klangdatei, kleiner. Was unbekannt aussieht, bleibt unverändert."""
    try:
        pages = read_pages(data)
        heads, audio = [], []
        for granule, packets in pages:
            if len(heads) < 3:
                heads += packets
                if len(heads) > 3:
                    raise Broken("Ton auf der Kopfseite")
            elif packets:
                audio.append((granule, packets))
        ident, _, setup = heads
        if ident[:7] != b"\x01vorbis" or setup[:7] != b"\x05vorbis" or not audio:
            raise Broken("nicht Vorbis")
        reader = _setup(ident[:11] + ident[11:12] + bytes(16) + ident[28:29], setup)
        symbols = [reader.symbols_of(p) for _, packets in audio for p in packets]
        new_setup, new_packets = reader.rebuilt(symbols)
        rest = iter(new_packets)
        audio = split(merge([(granule, [next(rest) for _ in packets]) for granule, packets in audio]), [reader.block(p) for p in symbols])
        comment = b"\x03vorbis" + struct.pack("<II", 0, 0) + b"\x01"
        smaller = write_pages([(0, [ident]), (0, [comment, new_setup]), *audio])
    except Broken:
        return data
    return smaller if len(smaller) < len(data) else data
