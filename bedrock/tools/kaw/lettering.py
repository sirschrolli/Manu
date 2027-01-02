"""Unsere eigene Zierschrift, von Hand gesetzt: kräftige Stämme, feine Querstriche, kleine Füße. Damit stehen die Namen der Bosse als Bild auf ihrem Band und groß auf
ihrer Karte – auf jedem Gerät gleich groß (die Schrift des Spiels wächst mit der Größe der Oberfläche, ein Bild mit dem Bildschirm) und in der Farbe des Bosses.

Ein Zeichen ist zwölf Reihen hoch: 0–1 Punkte über Großbuchstaben, 2–9 Großbuchstaben und Oberlängen, 4–9 Kleinbuchstaben, 10–11 Unterlängen."""
from PIL import Image, ImageChops, ImageFilter

HIGH, BASE = 12, 10
#: Zeichen -> (erste Reihe, Reihen)
_SHAPES = {
    "A": (2, "...##... ...###.. ..#.##.. ..#.##.. .#..###. .######. .#...##. ###.####"), "B": (2, "######. .##..## .##..## .#####. .##..## .##..## .##..## ######."),
    "C": (2, "..####. .##..## ##....# ##..... ##..... ##....# .##..## ..####."), "D": (2, "######.. .##..##. .##...## .##...## .##...## .##...## .##..##. ######.."),
    "E": (2, "####### .##...# .##.#.. .####.. .##.#.. .##.... .##...# #######"), "F": (2, "####### .##...# .##.#.. .####.. .##.#.. .##.... .##.... ####..."),
    "G": (2, "..####.. .##..##. ##....#. ##...... ##..#### ##...##. .##..##. ..#####."), "H": (2, "###..### .##..##. .##..##. .######. .##..##. .##..##. .##..##. ###..###"),
    "I": (2, "#### .##. .##. .##. .##. .##. .##. ####"), "J": (2, "..#### ...##. ...##. ...##. ...##. ##.##. ##.##. .###.."),
    "K": (2, "####.### .##..#.. .##.#... .####... .#####.. .##.##.. .##..##. ####.###"), "L": (2, "####... .##.... .##.... .##.... .##.... .##.... .##...# #######"),
    "M": (2, "###....### .###..###. .###..###. .#.##.###. .#.##.###. .#....###. .#....##.. ###..#####"), "N": (2, "###...### .###...#. .####..#. .#.##..#. .#..##.#. .#..####. .#...###. ###...##."),
    "O": (2, "..####.. .##..##. ##....## ##....## ##....## ##....## .##..##. ..####.."), "P": (2, "######. .##..## .##..## .##..## .#####. .##.... .##.... ####..."),
    "Q": (2, "..####.. .##..##. ##....## ##....## ##....## ##.##.## .##.###. ..####.. .....###"), "R": (2, "######.. .##..##. .##..##. .##..##. .#####.. .##.##.. .##..##. ####.###"),
    "S": (2, ".#####. ##...#. ##..... .####.. ..####. ....### #...##. .#####."), "T": (2, "######## #..##..# ...##... ...##... ...##... ...##... ...##... ..####.."),
    "U": (2, "####.### .##...#. .##...#. .##...#. .##...#. .##...#. .##..##. ..####.."), "V": (2, "####.### .##...#. .##...#. ..##.#.. ..##.#.. ...###.. ...##... ...##..."),
    "W": (2, "####.###.### .##..##...#. .##..##...#. ..##.###.#.. ..##.###.#.. ...###.##... ...##..##... ...##..##..."), "X": (2, "####.### .##..#.. ..###... ...##... ...###.. ..#.##.. .#...##. ###.####"),
    "Y": (2, "####.### .##...#. ..##.#.. ...###.. ...##... ...##... ...##... ..####.."), "Z": (2, "####### #...##. ...##.. ..###.. ..##... .##.... .##...# #######"),
    "Ä": (0, "..#..#.. ........ ...##... ...###.. ..#.##.. ..#.##.. .#..###. .######. .#...##. ###.####"), "Ö": (0, "..#..#.. ........ ..####.. .##..##. ##....## ##....## ##....## ##....## .##..##. ..####.."),
    "Ü": (0, "..#..#.. ........ ####.### .##...#. .##...#. .##...#. .##...#. .##...#. .##..##. ..####.."),
    "a": (4, ".####. ##..## ..#### .##.## ##..## .####.#"), "b": (2, "###... .##... .####. .##.## .##.## .##.## .##.## .####."), "c": (4, ".####. ##..## ##.... ##.... ##..## .####."),
    "d": (2, "..###. ...##. .####. ##.##. ##.##. ##.##. ##.##. .#####"), "e": (4, ".####. ##..## ###### ##.... ##...# .####."), "f": (2, "..### .##.# .##.. ####. .##.. .##.. .##.. ####."),
    "g": (4, ".##### ##.##. ##.##. ##.##. .####. ...##. #..##. .###.."), "h": (2, "###.... .##.... .#####. .##..## .##..## .##..## .##..## ###.###"), "i": (2, ".##. .... ###. .##. .##. .##. .##. ####"),
    "j": (2, "..## .... .### ..## ..## ..## ..## ..## #.## .##."), "k": (2, "###.... .##.... .##.##. .##.#.. .####.. .##.##. .##.##. ###.###"), "l": (2, "###. .##. .##. .##. .##. .##. .##. ####"),
    "m": (4, "#####.##.. .##.###.## .##..##.## .##..##.## .##..##.## ###.##.###"), "n": (4, "#####.. .##.##. .##.##. .##.##. .##.##. ###.###"), "o": (4, ".####. ##..## ##..## ##..## ##..## .####."),
    "p": (4, "#####. .##.## .##.## .##.## .##.## .####. .##... ####.."), "q": (4, ".##### ##.##. ##.##. ##.##. ##.##. .####. ...##. ..####"), "r": (4, "###.## .##### .##..# .##... .##... ####.."),
    "s": (4, ".##### ##...# .###.. ..###. #...## #####."), "t": (3, ".##.. ##### .##.. .##.. .##.. .##.# ..##."), "u": (4, "##.##.. ##.##.. ##.##.. ##.##.. ##.##.. .#####."),
    "v": (4, "##..## ##..#. .##.#. .##.#. ..##.. ..##.."), "w": (4, "##..##..## ##..##..#. .##.###.#. .##.###.#. ..##..##.. ..##..##.."), "x": (4, "##..## .##.#. ..##.. ..##.. .#.##. ##..##"),
    "y": (4, "##..## ##..## ##..#. .##.#. .####. ..##.. #.##.. ###..."), "z": (4, "###### #..##. ..##.. .##... ##...# ######"),
    "ä": (2, ".#..#. ...... .####. ##..## ..#### .##.## ##..## .####.#"), "ö": (2, ".#..#. ...... .####. ##..## ##..## ##..## ##..## .####."), "ü": (2, "#..#... ....... ##.##.. ##.##.. ##.##.. ##.##.. ##.##.. .#####."),
    "ß": (2, ".####.. ##..##. ##..##. ##.##.. ##..##. ##..##. ##..##. ##.##.."), "0": (2, ".####. ##..## ##..## ##..## ##..## ##..## ##..## .####."), "1": (2, "..## .### #.## ..## ..## ..## ..## .####"),
    "2": (2, ".####. ##..## ....## ...##. ..##.. .##... ##...# ######"), "3": (2, ".####. ##..## ....## ..###. ....## ....## ##..## .####."), "4": (2, "...##. ..###. .#.##. #..##. ###### ...##. ...##. ..####"),
    "5": (2, "###### ##.... #####. ....## ....## ....## ##..## .####."), "6": (2, "..###. .##... ##.... #####. ##..## ##..## ##..## .####."), "7": (2, "###### #...## ....#. ...##. ...#.. ..##.. ..##.. ..##.."),
    "8": (2, ".####. ##..## ##..## .####. ##..## ##..## ##..## .####."), "9": (2, ".####. ##..## ##..## ##..## .##### ....## ...##. .###.."),
    ".": (8, "## ##"), ",": (8, ".## .## ##."), "!": (2, "## ## ## ## #. .. ## ##"), "?": (2, ".####. ##..## ....## ...##. ..##.. ...... ..##.. ..##.."), "-": (6, "####"), "–": (6, "#######"),
    ":": (5, "## ## .. ## ##"), "'": (2, ".## .## ##."), "’": (2, ".## .## ##."), "„": (8, ".##.## .##.## ##.##."), "“": (2, ".##.## ##.##. ##.##."), "”": (2, ".##.## .##.## ##.##."), "…": (8, "##.##.## ##.##.##"), "&": (2, ".###... ##.##.. ##.##.. .###... ##.##.# ##..##. ##..##. .###.##"),
}
SPACE, GAP = 4, 1
#: So viele Reihen ist eine schattierte Zeile ringsum größer als ihre Maske
EDGE = 2
_masks: dict = {}


def glyph(letter: str, fine: int = 0) -> Image.Image:
    """Die Maske eines Zeichens, volle Höhe; `fine`: so oft verdoppelt und geglättet."""
    if fine:
        if (letter, fine) not in _masks:
            _masks[letter, fine] = finer(glyph(letter, fine - 1))
        return _masks[letter, fine]
    if letter not in _masks:
        first, rows = _SHAPES[letter]
        rows = rows.split()
        mask = Image.new("L", (max(len(r) for r in rows), HIGH))
        for y, row in enumerate(rows):
            for x, c in enumerate(row):
                if c == "#":
                    mask.putpixel((x, first + y), 255)
        _masks[letter] = mask
    return _masks[letter]


def missing(text: str) -> set:
    return {c for c in text if c != " " and c not in _SHAPES}


def width(text: str, gap=GAP) -> int:
    return sum(SPACE if c == " " else glyph(c).width + gap for c in text) - gap


def finer(mask: Image.Image) -> Image.Image:
    """Doppelt so groß, die Treppen an Schrägen und Rundungen geglättet (Scale2x)."""
    w, h = mask.size
    p, out = mask.load(), Image.new("L", (w * 2, h * 2))
    q = out.load()
    at = lambda x, y: p[x, y] if 0 <= x < w and 0 <= y < h else 0  # noqa: E731
    for y in range(h):
        for x in range(w):
            e, up, left, right, down = p[x, y], at(x, y - 1), at(x - 1, y), at(x + 1, y), at(x, y + 1)
            a = b = c = d = e
            if up != down and left != right:
                a, b, c, d = left if left == up else e, right if up == right else e, left if left == down else e, right if down == right else e
            q[2 * x, 2 * y], q[2 * x + 1, 2 * y], q[2 * x, 2 * y + 1], q[2 * x + 1, 2 * y + 1] = a, b, c, d
    return out


def line(text: str, fine: int = 0, gap=GAP) -> Image.Image:
    """Eine Zeile als Maske; `fine`: so oft verdoppelt und geglättet."""
    k = 2 ** fine
    mask, x = Image.new("L", (max(1, width(text, gap)) * k, HIGH * k)), 0
    for c in text:
        if c != " ":
            mask.paste(glyph(c, fine), (x * k, 0), glyph(c, fine))
        x += SPACE if c == " " else glyph(c).width + gap
    return mask


def mix(a: tuple, b: tuple, k: float) -> tuple:
    return tuple(round(u + (v - u) * k) for u, v in zip(a, b))


def rgb(color: int) -> tuple:
    return color >> 16 & 255, color >> 8 & 255, color & 255


def shaded(mask: Image.Image, color: tuple, edge: int = 1, light=0.72, dark=0.34) -> Image.Image:
    """Die Zeile in Farbe: oben hell wie poliertes Metall, unten satt, an der Oberkante ein Lichtsaum, ringsum ein dunkler Rand mit Schlagschatten.
    Das Bild ist ringsum um 2·`edge` größer als die Maske."""
    room = 2 * edge
    big = Image.new("L", (mask.width + 2 * room, mask.height + 2 * room))
    big.paste(mask, (room, room))
    # Verlauf von der Oberkante der Großbuchstaben bis zur Grundlinie
    unit = mask.height / HIGH
    top, low = room + 2 * unit, room + BASE * unit
    fill = Image.new("RGB", (1, big.height))
    white, black = (255, 255, 255), (0, 0, 0)
    for y in range(big.height):
        k = max(0.0, min(1.0, (y + 0.5 - top) / (low - top)))
        fill.putpixel((0, y), mix(color, white, light * (1 - k / 0.5)) if k < 0.5 else mix(color, black, dark * (k - 0.5) / 0.5))
    fill = fill.resize(big.size)
    # Lichtsaum: was oben an Leeres grenzt; Schattensaum: was unten daran grenzt
    shift = lambda m, dx, dy: ImageChops.offset(m, dx, dy)  # noqa: E731
    rim = ImageChops.subtract(big, shift(big, 0, edge))
    foot = ImageChops.subtract(big, shift(big, 0, -edge))
    fill.paste(mix(color, white, 0.86), mask=rim.point(lambda v: round(v * 0.75)))
    fill.paste(mix(color, black, 0.42), mask=foot.point(lambda v: round(v * 0.55)))
    around = big.filter(ImageFilter.MaxFilter(2 * edge + 1))
    fall = ImageChops.lighter(around, shift(around, 0, edge))
    out = Image.new("RGBA", big.size, (*mix(color, black, 0.9), 0))
    out.putalpha(fall.point(lambda v: round(v * 0.86)))
    out.paste(fill, (0, 0), big)
    alpha = ImageChops.lighter(out.getchannel("A"), big)
    out.putalpha(alpha)
    return out
