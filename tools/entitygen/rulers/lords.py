"""
Die kleineren Herrscher (seit 2.0): vier Kampfarten – der Ritter (knight), der Haudegen (brute), der Fechter (fencer), der Fuchs (fox) –,
jede mit eigenem Leib, eigener Waffe und eigenen Bewegungen auf dem gemeinsamen Gerüst. Was jeden einzelnen unterscheidet, würfelt das
Spiel aus der Kennung seines Reichs: Gesicht, Haar und Bart, Alter und Haut, die Krone nach dem Rang, die Rüstung in drei Klassen, die
Farben und das Wappen auf Umhang, Wappenrock und Schild.

Die Teile, unter denen gewählt wird, sind Knochen mit eigenem Namen (siehe :data:`GROUPS_`). Die Farben stehen nicht in der Textur:
Ein *kodiertes* Bilderpaar sagt je Bildpunkt, welche Tonleiter an welcher Stelle dort liegt (:class:`Code`), das Spiel setzt die
Tonleitern des Reichs ein (LordTextures.java) – so hat jedes Reich echte, handverlesene Farbverläufe statt einer Tönung.
"""
from __future__ import annotations

import math
from dataclasses import dataclass, field, replace

import numpy as np
from PIL import Image

from ..geometry import Model, face_rects
from ..paint import Ctx, hash01, hexc, mix, paint_model, shade
from ..stage import occlusion
from . import paint as P
from .paint import tone
from .parts import box, mirror, sbox

# =============================================================================================
# Farben
# =============================================================================================


def _r(*c: str) -> tuple:
    assert len(c) == 7, c
    return c


#: Farben der Wappen (Name wie bei DyeColor)
DYES = {
    "red": _r("#1d0609", "#3c0a10", "#64121a", "#901d25", "#b62e33", "#d2544f", "#ea8f80"),
    "blue": _r("#070c22", "#101b44", "#1b2e6c", "#2a4898", "#4166ba", "#6b91d8", "#a5c0ee"),
    "green": _r("#071409", "#0e2912", "#184320", "#265f2d", "#3a7f42", "#61a264", "#9ccb9a"),
    "black": _r("#060608", "#0f0f14", "#1b1b22", "#292932", "#3b3b47", "#565663", "#80808e"),
    "purple": _r("#12071f", "#240e3d", "#3d1b5b", "#5a2d87", "#784aaa", "#9d73c8", "#c8a9e2"),
    "yellow": _r("#3c2406", "#6c440c", "#9e6b16", "#cd9623", "#eabb3d", "#f7d971", "#fff1b8"),
    "white": _r("#5b5f68", "#848992", "#abb0b8", "#ccd0d6", "#e5e8eb", "#f5f6f8", "#ffffff"),
    "orange": _r("#2e1204", "#5a260a", "#8a3f12", "#bb5f1f", "#dd8438", "#f1ad6b", "#fcdcb8"),   # (nur die Erben von Dornfels)
}
#: Zierrat: Krone, Kanten, Schnallen
TRIMS = {
    "gold": _r("#3a2406", "#6b450d", "#9c6c18", "#c99a2c", "#e8c355", "#f8e294", "#fff6d0"),
    "silver": _r("#2f333a", "#525862", "#7a818c", "#a4abb5", "#cad0d7", "#e7eaee", "#ffffff"),
    "bronze": _r("#26150a", "#4a2a12", "#73471e", "#9c6731", "#c08d50", "#ddb784", "#f3deb8"),
    "copper": _r("#2c1009", "#541f11", "#833620", "#ae5331", "#ce7b52", "#e6a983", "#f6d7bf"),
    "iron": _r("#131519", "#25292f", "#3c4149", "#575d67", "#79808a", "#a1a7b0", "#cfd3d8"),
}
STEELS = {
    "bright": _r("#1d2127", "#353b44", "#545c67", "#79828e", "#a2aab5", "#cbd1d8", "#f2f4f7"),
    "blue": _r("#111927", "#212f48", "#374b6b", "#556e91", "#7b95b5", "#adc2d9", "#e6eff8"),
    "dark": _r("#0b0c0f", "#181a1f", "#282b31", "#3c4048", "#555a64", "#7b818c", "#afb4bd"),
    "warm": _r("#1c1813", "#332c23", "#524839", "#766a56", "#9d907a", "#c6baa6", "#eee7da"),
}
LEATHERS = {
    "brown": _r("#150c07", "#2a180d", "#442915", "#613d21", "#815634", "#a37750", "#c9a27b"),
    "black": _r("#08080a", "#121216", "#1f1f25", "#303038", "#46464f", "#64646d", "#8c8c95"),
    "red": _r("#1a0906", "#33120c", "#521f14", "#73301f", "#95482f", "#b56b4c", "#d79c7c"),
    "tan": _r("#2a1c0f", "#48321b", "#6b4c2b", "#8f6a40", "#b18b5c", "#cfae82", "#ead3af"),
    "green": _r("#0a110a", "#152216", "#233825", "#355139", "#4d6e51", "#6e8e70", "#9ab59a"),
}
FURS = {
    "wolf": _r("#1c1e22", "#33363c", "#50545b", "#737880", "#999ea5", "#c0c4c9", "#e6e8ea"),
    "bear": _r("#120a06", "#24150c", "#3a2415", "#543721", "#725034", "#957152", "#bd9b7c"),
    "fox": _r("#2c1006", "#54200b", "#863713", "#b85420", "#dc7a38", "#f1a767", "#fbd8ae"),
    "black": _r("#070709", "#101014", "#1c1c22", "#2b2b33", "#3f3f49", "#5b5b66", "#83838f"),
    "white": _r("#6a6d74", "#91949b", "#b5b8be", "#d2d4d9", "#e8eaec", "#f6f7f8", "#ffffff"),
}
SKINS = {
    "pale": _r("#5b3c34", "#8b6558", "#b68f80", "#d6b3a3", "#eacfc1", "#f6e4d9", "#fdf3ec"),
    "fair": _r("#4e2f26", "#7c5142", "#a87762", "#cb9b84", "#e2bba5", "#f1d6c5", "#faece1"),
    "ruddy": _r("#4a231c", "#783c30", "#a55c4a", "#c98068", "#e0a38a", "#efc5b0", "#f9e2d5"),
    "tan": _r("#38200f", "#5d391f", "#855733", "#ab784d", "#c99a6e", "#e0bb93", "#f3dabb"),
    "dark": _r("#1a0e08", "#301b10", "#4b2d1b", "#69432a", "#885d3e", "#a97d5b", "#cba583"),
}
HAIRS = {
    "blond": _r("#3f2a0e", "#68491d", "#927032", "#b8944c", "#d6b76f", "#ebd59b", "#faefcf"),
    "brown": _r("#150c07", "#291a10", "#42291a", "#5d3d27", "#7b5539", "#9d7655", "#c4a07f"),
    "chestnut": _r("#1c0a05", "#371509", "#582411", "#7a381d", "#9c5230", "#bd7852", "#dfa988"),
    "black": _r("#060507", "#0e0d11", "#19181e", "#27262e", "#3a3943", "#56555f", "#7f7e88"),
    "red": _r("#2f0d04", "#5a1b08", "#8a300e", "#b54a1a", "#d66c30", "#ec985a", "#f9c998"),
    "grey": _r("#202226", "#3a3d43", "#5b5f66", "#80858c", "#a6abb1", "#cacdd2", "#eceef0"),
    "white": _r("#5a5d62", "#85898f", "#adb1b6", "#cdd0d4", "#e4e6e9", "#f4f5f6", "#ffffff"),
}
EYES = {
    "blue": _r("#05080f", "#12233f", "#24487a", "#4a82bd", "#8fbfe6", "#dcebf6", "#ffffff"),
    "green": _r("#050c08", "#122d1e", "#27593a", "#4d9465", "#96cfa6", "#e0f3e4", "#ffffff"),
    "brown": _r("#080503", "#22140a", "#472c16", "#7a5230", "#b98d62", "#f0e2d2", "#ffffff"),
    "grey": _r("#07080a", "#1d2127", "#3d444d", "#6d7681", "#aab2bc", "#e6e9ec", "#ffffff"),
    "amber": _r("#0a0602", "#331d05", "#70440b", "#b97a18", "#edb84a", "#fbeccb", "#ffffff"),
}
GEMS = {
    "ruby": _r("#2a0208", "#5c0612", "#9a1024", "#d42a3c", "#f2656a", "#fcb0ac", "#fff2f0"),
    "sapphire": _r("#040a2c", "#0a1c5e", "#15389c", "#2f63d4", "#6a9bf2", "#b2d0fc", "#f2f8ff"),
    "emerald": _r("#02190e", "#063a20", "#0e6638", "#1f9a58", "#52cc87", "#a8f0c6", "#f0fff6"),
    "amethyst": _r("#15042c", "#300c58", "#551e8c", "#8040bf", "#ac74e2", "#d8b4f8", "#faf2ff"),
    "topaz": _r("#331602", "#6b3405", "#aa5e0b", "#e0911f", "#f8c257", "#fde6a8", "#fffbec"),
}
#: Farben, die bei allen gleich sind
FIXED = {
    "under": _r("#0c0c10", "#17181d", "#26272e", "#383a43", "#4f525c", "#6c707b", "#949aa5"),
    "linen": _r("#5e5848", "#857d69", "#aaa28d", "#c9c2af", "#e1dccd", "#f2efe5", "#fdfcf8"),
    "ermine": _r("#74777d", "#9da0a6", "#c1c4c9", "#dcdee1", "#eff0f2", "#fafafb", "#ffffff"),
    "tail": _r("#050507", "#0c0c10", "#16161b", "#222229", "#32323b", "#474752", "#666673"),
    "blade": _r("#3d4650", "#66717d", "#919ca8", "#b9c2cb", "#dbe1e6", "#f2f5f7", "#ffffff"),
    "wood": _r("#120a05", "#25160b", "#3d2614", "#583a20", "#775232", "#99714c", "#c09a73"),
    "blood": _r("#260405", "#450809", "#660f0f", "#891917", "#aa2b26", "#c64a42", "#e07f75"),
    "mail": _r("#101216", "#20242a", "#363b43", "#525861", "#747b85", "#9da4ad", "#ced3d8"),
    "bone": _r("#3d3121", "#655439", "#8f7c59", "#b6a47f", "#d5c6a4", "#ebe1c8", "#faf5e8"),
    "glass": _r("#0a1a14", "#153a2c", "#256a4c", "#46a274", "#7fd0a4", "#c0f0d4", "#f4fff9"),
    "pearl": _r("#6e6a72", "#9a969f", "#c0bdc6", "#dcdae1", "#eeedf2", "#fafafc", "#ffffff"),
}

#: Tonleitern, die das Reich bestimmt: Name → woraus gewählt wird
CHOICES = {"field": DYES, "charge": DYES, "border": DYES, "trim": TRIMS, "steel": STEELS, "leather": LEATHERS, "hide": LEATHERS, "fur": FURS, "skin": SKINS,
           "hair": HAIRS, "eye": EYES, "gem": GEMS}
#: alle Tonleitern in fester Reihenfolge – ihre Nummer steht in der kodierten Textur
KEYS = tuple(CHOICES) + tuple(FIXED)
#: Nummer der Bildpunkte, auf denen das Wappen liegt
CREST = 63


# =============================================================================================
# Kodierte Farben
# =============================================================================================

class Code:
    """Eine Farbe, die noch keine ist: Anteile von Tonleitern (Nummer → Gewicht, Gewicht · Stelle) oder ein Punkt des Wappens.
    Die Summe der Gewichte ist die Helligkeit."""
    __slots__ = ("parts", "crest")

    def __init__(self, parts: dict, crest: tuple | None = None):
        self.parts, self.crest = parts, crest

    def blend(self, other: "Code", t: float) -> "Code":
        t = max(0.0, min(1.0, t))
        if self.crest or other.crest:
            return self if t < 0.5 else other
        out = {k: (w * (1 - t), wp * (1 - t)) for k, (w, wp) in self.parts.items()}
        for k, (w, wp) in other.parts.items():
            a, b = out.get(k, (0.0, 0.0))
            out[k] = (a + w * t, b + wp * t)
        return Code(out)

    def lit(self, f: float) -> "Code":
        if self.crest:
            u, v, w, wp = self.crest
            return Code({}, (u, v, w * f, wp * f))
        return Code({k: (w * f, wp * f) for k, (w, wp) in self.parts.items()})


class CodeRamp:
    """Eine Tonleiter beim kodierten Malen: Ihre Stufen sind Codes."""

    def __init__(self, key: int, n: int = 7):
        self.n = n
        self.steps = [Code({key: (1.0, i / (n - 1))}) for i in range(n)]

    def __len__(self):
        return self.n

    def __getitem__(self, i):
        return self.steps[i]


CODED = {k: CodeRamp(i) for i, k in enumerate(KEYS)}


def crest(x0: float, x1: float, y0: float, y1: float, v0: float = 0.0, v1: float = 1.0, base: float = 0.5, fold: float = 0.13, width: float = 2.6,
          under=None, faces=("front", "back"), torn: float = 0.0, metal: bool = False, local: bool = False, seed: int = 41):
    """Das Wappen des Reichs auf einer Fläche: sein Rechteck im Raum des Modells (x0 … x1, y0 … y1) zeigt den Ausschnitt v0 … v1 des Banners.
    ``metal``: auf Metall gemalt statt auf Stoff; ``local``: das Rechteck zählt vom Knochen aus."""
    def paint(ctx: Ctx):
        x, y, z = ctx.local if local else ctx.world
        if ctx.face not in faces:
            return under(ctx) if under is not None else tone(ctx.pal["field"], 0.4 + P.grain(ctx, seed) * 0.05)
        u = (x - x0) / (x1 - x0)
        if ctx.face == "back":
            u = 1 - u
        v = v0 + (y - y0) / (y1 - y0) * (v1 - v0)
        if not (0 <= u < 1 and 0 <= v < 1):
            return under(ctx) if under is not None else tone(ctx.pal["field"], 0.4)
        p = P.Pos(ctx)
        if torn and ctx.params.get("broken"):
            wx, wy, wz = ctx.world
            bite = torn * (0.25 + 0.9 * abs(P.noise3(wx * 0.55, 1.7, 2.2, seed + 50) - 0.2) + 0.5 * hash01(int(math.floor(wx)), seed + 51))
            if p.b < bite:
                return None
        if metal:
            t = base + P.curve(p, ctx.face, 0.10) + P.n3(ctx, 0.5, 0.5, 0.5, seed) * 0.10 + P.grain(ctx, seed + 1) * 0.03
        else:
            t = base + P.folds(ctx, width, seed) * fold + ((ctx.s + ctx.t) % 2 - 0.5) * 0.03 + P.n3(ctx, 0.4, 0.25, 0.4, seed + 1) * 0.08
        return Code({}, (u, v, 1.0, max(0.0, min(1.0, t))))
    return paint


def coded(m: Model, materials: dict, params: dict, ao: np.ndarray) -> tuple[Image.Image, Image.Image]:
    """Das kodierte Bilderpaar. A: Tonleiter 1, Stelle darin, Licht (128 = 1), deckend? – B: Tonleiter 2, Stelle darin, Anteil, 255.
    Beim Wappen (Tonleiter 1 = :data:`CREST`): A.g = u, B.r = v, B.g = Ton."""
    res = m.tex_res
    h, w = m.tex_h * res, m.tex_w * res
    a, b = np.zeros((h, w, 4), np.uint8), np.zeros((h, w, 4), np.uint8)
    b[..., 3] = 255

    def sink(x: int, y: int, c):
        k = min(0.85, float(ao[y, x]) * 0.75)
        light = (1 - k) * (1 - 0.10 * k)
        if c.crest:
            u, v, lw, wp = c.crest
            a[y, x] = (CREST, min(255, int(u * 256)), min(255, round(lw * light * 128)), 255)
            b[y, x] = (min(255, int(v * 256)), min(255, max(0, round(wp / max(lw, 1e-6) * 255))), 0, 255)
            return
        parts = sorted(((lw, wp, key) for key, (lw, wp) in c.parts.items() if lw > 1e-6), reverse=True)[:2]
        total = sum(q[0] for q in c.parts.values())
        k1 = parts[0]
        k2 = parts[1] if len(parts) > 1 else (0.0, 0.0, k1[2])
        a[y, x] = (k1[2], round(255 * min(1.0, k1[1] / k1[0])), min(255, round(total * light * 128)), 255)
        b[y, x] = (k2[2], round(255 * min(1.0, k2[1] / k2[0])) if k2[0] else 0, round(255 * k2[0] / (k1[0] + k2[0])), 255)

    paint_model(m, materials, CODED, seed=100, params=params, sink=sink)
    return Image.fromarray(a, "RGBA"), Image.fromarray(b, "RGBA")


def _ramp(stops) -> np.ndarray:
    """256 Stufen einer Tonleiter."""
    c = np.array([hexc(s)[:3] for s in stops], dtype=np.float32)
    x = np.linspace(0, len(c) - 1, 256)
    i = np.minimum(x.astype(int), len(c) - 2)
    f = (x - i)[:, None]
    return c[i] * (1 - f) + c[i + 1] * f


def compose(pair, colors: dict, arms: np.ndarray) -> Image.Image:
    """Setzt die Farben eines Reichs ein (genau so rechnet LordTextures.java). ``arms``: das Wappen, 40 × 20 Felder mit der Nummer der
    Tonleiter (field/charge/border)."""
    a, b = (np.asarray(i) for i in pair)
    table = np.stack([_ramp(colors[k] if k in CHOICES else FIXED[k]) for k in KEYS])
    k1, p1, light = a[..., 0].astype(int), a[..., 1].astype(int), a[..., 2].astype(np.float32) / 128
    k2, p2, w2 = b[..., 0].astype(int), b[..., 1].astype(int), b[..., 2].astype(np.float32)[..., None] / 255
    is_crest = k1 == CREST
    k1s, k2s = np.where(is_crest, 0, k1), np.where(is_crest, 0, k2)
    rgb = table[k1s, p1] * (1 - w2) + table[k2s, p2] * w2
    au, av = np.minimum(19, p1 * 20 // 256), np.minimum(39, k2 * 40 // 256)
    rgb = np.where(is_crest[..., None], table[arms[av, au], p2], rgb)
    cool = 1 - (1 - np.minimum(light, 1.0))[..., None] * np.array([0.05, 0.08, 0.0], dtype=np.float32)
    out = np.zeros(a.shape, np.uint8)
    out[..., :3] = np.clip(rgb * light[..., None] * cool, 0, 255)
    out[..., 3] = a[..., 3]
    return Image.fromarray(out, "RGBA")


# =============================================================================================
# Kopf: Gesichter
# =============================================================================================

EYE_KINDS = {
    #          (Lid oben, Auge oben, Auge unten, Lid unten) für das vom Betrachter linke Auge, je 5 Zeichen (Spalten 2–6)
    "wide": ("SdddS", "dwiww", "dwpww", "SdddS"),
    "calm": ("SSSSS", "SdddS", "dwpid", "SdddS"),
    "sharp": ("SSSSS", "ddddS", "SwpiD", "SSddS"),
    "tired": ("SSSSS", "SdddS", "dwpid", "Srrrr"),
    "slit": ("SSSSS", "SSSSS", "ddddd", "SwpwS"),
    "fair": ("SkkkS", "kwiiS", "SwpiS", "SSdSS"),
}
BROW_KINDS = {"flat": ("SSSSS", "BBBBB"), "angry": ("BBSSS", "SBBBB"), "arch": ("SBBBS", "BSSSB"), "bushy": ("BBBBB", "BBBBB"), "thin": ("SSBBS", "BBSSS"), "none": ("SSSSS", "SSSSS")}
MOUTHS = {
    "firm": ("SSssssssSS", "SSllllllSS", "SSSddddSSS"), "smirk": ("SSssssslSS", "SSlllllSSS", "SSSddddSSS"), "grim": ("SSssssssSS", "SslllllldS", "SlSddddSlS"),
    "full": ("SSSSLLSSSS", "SSSLllLSSS", "SSSSLLSSSS"), "old": ("SsssssssSS", "SdllllllsS", "SrSddddSrS"), "open": ("SSssssssSS", "SSlDDDDlSS", "SSSllllSSS"),
}


def face_art(eyes="calm", brow="flat", mouth="firm", age=0, scar=0, stubble=0.0, patch=False, paint=False, cheeks=0) -> list[str]:
    """Setzt ein Gesicht (16 × 16) aus Augen, Brauen, Mund und Spuren des Lebens zusammen."""
    g = [["S"] * 16 for _ in range(16)]
    for y in range(16):                                                              # Rundung: Schläfen und Kiefer dunkler
        g[y][0] = g[y][15] = "s"
        if y >= 11:
            g[y][1] = g[y][14] = "s"
        if y >= 13:
            g[y][2] = g[y][13] = "s"
        if y == 15:
            for x in range(3, 13):
                g[y][x] = "d" if x in (3, 4, 11, 12) else "s"
    b0, b1 = BROW_KINDS[brow]
    e = EYE_KINDS[eyes]
    for i in range(5):
        for y, row in ((5, b0), (6, b1), (6, None), (7, e[0]), (8, e[1]), (9, e[2]), (10, e[3])):
            if row is None:
                continue
            c = row[i]
            if c != "S":
                g[y][2 + i] = c
                g[y][13 - i] = c
    for y, x in ((7, 7), (8, 7), (9, 7), (10, 6), (10, 9)):                          # Nase: Schatten daneben
        if g[y][x] == "S":
            g[y][x] = "s"
        if x == 7 and g[y][8] == "S":
            g[y][8] = "s"
    for i, row in enumerate(MOUTHS[mouth]):
        for x, c in enumerate(row):
            if c != "S":
                g[12 + i][3 + x] = c
    if cheeks:
        for x in (3, 4, 11, 12):
            g[11][x] = "s" if cheeks < 2 else "d"
            g[12][x] = "s" if g[12][x] == "S" else g[12][x]
    if age >= 1:
        for x in (4, 5, 6, 9, 10, 11):
            g[3][x] = "r"
        for y, x in ((9, 1), (10, 1), (9, 14), (10, 14), (11, 4), (12, 3), (11, 11), (12, 12)):
            g[y][x] = "r"
    if age >= 2:
        for x in range(3, 13):
            if x not in (7, 8):
                g[1][x] = "r"
        for y, x in ((5, 7), (5, 8), (6, 7), (6, 8), (13, 3), (13, 12), (11, 2), (11, 13), (14, 5), (14, 10)):
            g[y][x] = "r"
    if scar == 1:                                                                    # quer über das rechte Auge
        for y, x in ((3, 6), (4, 5), (5, 5), (6, 5), (7, 4), (10, 4), (11, 3), (12, 3)):
            g[y][x] = "c"
        for x in (3, 4, 5, 6):
            for y in (8, 9):
                if g[y][x] in "ip":
                    g[y][x] = "m"
    elif scar == 2:                                                                  # über die Wange
        for y, x in ((9, 13), (10, 12), (11, 12), (12, 11), (13, 10)):
            g[y][x] = "c"
    elif scar == 3:                                                                  # über Nase und beide Wangen
        for x in range(3, 13):
            g[10 if 5 < x < 10 else 11][x] = "c"
    if stubble:
        for y in range(10, 16):
            for x in range(16):
                if g[y][x] in "Ssd" and (y > 11 or x < 3 or x > 12) and hash01(x, y, 23) < stubble:
                    g[y][x] = "u"
    if patch:
        for x in range(9, 15):
            for y in range(7, 11):
                if not (y in (7, 10) and x in (9, 14)):
                    g[y][x] = "e"
        for x in range(16):
            y = 7 - (x + 1) // 4 if x < 9 else None
            if y is not None and 0 <= y < 16:
                g[y][x] = "e"
    if paint:
        for x in (3, 4, 11, 12):
            for y in (11, 12, 13):
                g[y][x] = "t"
        for x in range(6, 10):
            g[11][x] = "t" if x in (7, 8) else g[11][x]
    return ["".join(r) for r in g]


@dataclass(frozen=True)
class Face:
    art: dict
    nose: str = "straight"                    # straight, broad, hook, small
    brow: tuple = (0.45, 0.30, -4.0)          # Höhe, Tiefe, Neigung der Brauen (als Körper; 0: nur gemalt)
    female: bool = False
    old: int = 0


#: die Gesichter, aus denen gewählt wird
FACES = {
    "m1": Face(dict(eyes="calm", brow="flat", mouth="firm", stubble=0.0)),
    "m2": Face(dict(eyes="sharp", brow="angry", mouth="grim", stubble=0.45), "broad", (0.6, 0.45, -12.0)),
    "m3": Face(dict(eyes="calm", brow="angry", mouth="grim", scar=1, stubble=0.35), "broad", (0.6, 0.40, -9.0)),
    "m4": Face(dict(eyes="slit", brow="thin", mouth="smirk", cheeks=1), "hook", (0.4, 0.28, -10.0)),
    "m5": Face(dict(eyes="tired", brow="bushy", mouth="old", age=2), "hook", (0.75, 0.55, -4.0), old=2),
    "m6": Face(dict(eyes="tired", brow="bushy", mouth="firm", age=1, cheeks=2), "straight", (0.6, 0.45, -3.0), old=1),
    "m7": Face(dict(eyes="sharp", brow="flat", mouth="smirk", patch=True, stubble=0.4, age=1), "straight", (0.5, 0.35, -5.0), old=1),
    "m8": Face(dict(eyes="wide", brow="arch", mouth="firm"), "small", (0.42, 0.25, 4.0)),
    "m9": Face(dict(eyes="sharp", brow="angry", mouth="open", scar=3, paint=True, stubble=0.3), "broad", (0.7, 0.5, -14.0)),
    "f1": Face(dict(eyes="fair", brow="thin", mouth="full"), "small", (0.0, 0.0, 0.0), True),
    "f2": Face(dict(eyes="fair", brow="angry", mouth="full", cheeks=1), "straight", (0.32, 0.2, -9.0), True),
    "f3": Face(dict(eyes="tired", brow="thin", mouth="old", age=1), "straight", (0.32, 0.2, -3.0), True, 1),
    "f4": Face(dict(eyes="sharp", brow="angry", mouth="grim", scar=2, paint=True), "straight", (0.36, 0.25, -11.0), True),
    "f5": Face(dict(eyes="calm", brow="arch", mouth="full", scar=0), "small", (0.0, 0.0, 0.0), True),
}


def _face_paint(name: str):
    art = face_art(**FACES[name].art)

    def paint(ctx: Ctx):
        p = P.Pos(ctx)
        c = art[min(15, int(p.v * 16))][min(15, int(p.u * 16))]
        pal = ctx.pal
        j = P.grain(ctx, 3) * 0.03
        base = {"s": 0.60, "S": 0.69, "d": 0.49, "r": 0.53}
        if ctx.params.get("broken") and c in "Ssd":
            if (ctx.s, ctx.t) in ((12, 9), (12, 10), (12, 11), (13, 11), (13, 12), (5, 3), (5, 4), (4, 5)):
                return tone(pal["blood"], 0.62)
        if c in base:
            return tone(pal["skin"], base[c] + P.curve(p, "front", 0.06) + j)
        return {
            "B": lambda: tone(pal["hair"], 0.36 + j), "w": lambda: tone(pal["eye"], 0.90), "i": lambda: tone(pal["eye"], 0.52), "p": lambda: tone(pal["eye"], 0.06),
            "m": lambda: tone(pal["pearl"], 0.55), "k": lambda: tone(pal["hair"], 0.12), "D": lambda: tone(pal["skin"], 0.16),
            "l": lambda: mix(tone(pal["skin"], 0.40), tone(pal["blood"], 0.62), 0.30), "L": lambda: mix(tone(pal["skin"], 0.56), tone(pal["blood"], 0.80), 0.55),
            "c": lambda: mix(tone(pal["skin"], 0.84), tone(pal["blood"], 0.80), 0.35), "u": lambda: mix(tone(pal["skin"], 0.58), tone(pal["hair"], 0.40), 0.42),
            "e": lambda: tone(pal["leather"], 0.22 + j), "t": lambda: mix(tone(pal["skin"], 0.5), tone(pal["field"], 0.52 + j), 0.8),
        }[c]()
    return paint


def faces(m: Model, names) -> None:
    """Je Gesicht ein ganzer Kopf (nur einer ist zu sehen): Haut, gemalte Züge, dazu Nase, Brauen und Ohren als Körper."""
    for n in names:
        f = FACES[n]
        b = f"face_{n}"
        m.bone(b, "head")
        m.cube(b, (-4, -8, -4), (8, 8, 8), {"front": b, "*": "skin"}, inflate=-0.6)
        if f.nose == "broad":
            box(m, b, -0.75, 0.75, -4.2, -2.6, -4.15, -3.3, "nose_skin")
        elif f.nose == "hook":
            box(m, b, -0.42, 0.42, -4.6, -3.2, -4.35, -3.3, "nose_skin")
            box(m, b, -0.40, 0.40, -3.5, -2.5, -4.15, -3.3, "nose_skin")
        elif f.nose == "small":
            box(m, b, -0.38, 0.38, -3.9, -2.8, -3.95, -3.3, "nose_skin")
        else:
            box(m, b, -0.5, 0.5, -4.3, -2.6, -4.1, -3.3, "nose_skin")
        h, d, tilt = f.brow
        for s, sx in (("r", -1), ("l", 1)):
            sbox(m, b, sx, 3.3, 3.9, -4.6, -2.8, -0.8, 0.5, "skin")
            if h:
                q = f"{b}_{s}"
                m.bone(q, b, pivot=(1.9 * sx, -4.9, -3.4), rotation=(0, 0, tilt * sx))
                box(m, q, -1.25, 1.25, -h * 0.6, h * 0.5, -d, 0.2, "brow")


# =============================================================================================
# Haar und Bart
# =============================================================================================

def _tuft(m: Model, name: str, parent: str, pivot, rot, w: float, ln: float, d: float, mat: str = "hair"):
    """Eine Strähne, die nach unten schmaler wird."""
    m.bone(name, parent, pivot=pivot, rotation=rot)
    box(m, name, -w / 2, w / 2, -0.2, ln * 0.6, -d / 2, d / 2, mat)
    box(m, name, -w * 0.32, w * 0.32, ln * 0.55, ln, -d * 0.36, d * 0.36, mat)


def _cap(m: Model, b: str, fringe=((-3.3, 1.7), (-1.6, 1.3), (-0.3, 1.5), (1.2, 1.2), (2.4, 0.9))):
    """Das Haar oben auf dem Kopf und in der Stirn; unter Helm oder Kapuze ist es nicht zu sehen."""
    t = b + "_top"
    m.bone(t, b)
    box(m, t, -3.55, 3.55, -7.95, -7.1, -3.3, 3.4, "hair")
    box(m, t, -2.7, 2.7, -8.2, -7.8, -2.4, 2.6, "hair")
    for i, (x, h) in enumerate(fringe):
        box(m, t, x, x + (1.7 if i % 2 else 1.5), -7.7, -7.4 + h, -3.8 - 0.08 * (i % 2), -3.1, "hair")


def hair_short(m: Model):
    b = "hair_short"
    m.bone(b, "head")
    _cap(m, b)
    box(m, b, -3.5, 3.5, -7.4, -2.0, 2.7, 3.75, "hair")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.0, 3.75, -7.4, -4.6, -2.6, 3.2, "hair"), sbox(m, b, sx, 3.05, 3.7, -4.8, -3.0, 0.4, 3.2, "hair")))


def hair_bald(m: Model):
    b = "hair_bald"
    m.bone(b, "head")
    box(m, b, -3.5, 3.5, -4.6, -0.8, 2.7, 3.8, "hair")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.0, 3.85, -4.9, -1.2, 0.3, 3.2, "hair"), sbox(m, b, sx, 3.0, 3.7, -5.2, -4.0, -1.4, 1.2, "hair")))
    _tuft(m, "bald_l", b, (1.6, -1.2, 3.3), (10, 0, -6), 2.6, 3.0, 0.9)
    _tuft(m, "bald_r", b, (-1.6, -1.2, 3.3), (10, 0, 6), 2.6, 3.4, 0.9)


def hair_long(m: Model):
    b = "hair_long"
    m.bone(b, "head")
    _cap(m, b, ((-3.4, 1.2), (-2.0, 0.6), (0.6, 0.6), (1.9, 1.3)))
    box(m, b, -3.6, 3.6, -7.6, -0.6, 2.5, 3.9, "hair")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.0, 3.95, -7.5, -0.4, -1.2, 3.2, "hair"), sbox(m, b, sx, 2.9, 3.8, -7.5, -2.6, -3.0, -1.0, "hair")))
    _tuft(m, "long_lock_r", b, (-3.4, -2.8, -2.4), (0, 0, 4), 0.9, 5.2, 0.9)
    _tuft(m, "long_lock_l", b, (3.4, -2.8, -2.4), (0, 0, -4), 0.9, 4.8, 0.9)
    m.bone("long1", b, pivot=(0, -0.9, 3.1), rotation=(6, 0, 0))
    for i, (x, w) in enumerate(((-3.7, 2.0), (-1.8, 1.9), (0.0, 1.9), (1.8, 1.9))):
        box(m, "long1", x, x + w, -0.4, 4.2, -0.6 + 0.16 * (i % 2), 0.9 + 0.16 * (i % 2), "hair")
    m.bone("long2", "long1", pivot=(0, 4.0, 0.1), rotation=(2, 0, 0))
    for i, (x, w, h) in enumerate(((-3.4, 1.6, 3.2), (-1.7, 1.7, 4.4), (0.1, 1.6, 3.8), (1.7, 1.5, 2.8))):
        box(m, "long2", x, x + w, -0.2, h, -0.5 + 0.16 * (i % 2), 0.7 + 0.16 * (i % 2), "hair_low")


def hair_tail(m: Model):
    b = "hair_tail"
    m.bone(b, "head")
    _cap(m, b, ((-3.4, 0.5), (-1.8, 0.3), (0.0, 0.3), (1.7, 0.5)))
    box(m, b, -3.5, 3.5, -7.6, -1.6, 2.6, 3.8, "hair")
    mirror(lambda s, sx: sbox(m, b, sx, 3.0, 3.75, -7.5, -3.2, -2.8, 3.2, "hair"))
    m.bone("tail1", b, pivot=(0, -3.4, 3.7), rotation=(22, 0, 0))
    box(m, "tail1", -0.95, 0.95, -0.7, 0.6, -0.7, 1.0, "hair_ring")
    box(m, "tail1", -1.25, 1.25, 0.5, 4.8, -0.6, 1.1, "hair")
    m.bone("tail2", "tail1", pivot=(0, 4.6, 0.2), rotation=(-6, 0, 0))
    box(m, "tail2", -1.0, 1.0, -0.1, 2.6, -0.55, 0.8, "hair_low")
    box(m, "tail2", -0.6, 0.6, 2.4, 4.4, -0.4, 0.55, "hair_low")


def hair_braids(m: Model):
    b = "hair_braids"
    m.bone(b, "head")
    _cap(m, b, ((-3.4, 1.4), (-2.0, 0.7), (0.6, 0.7), (1.9, 1.4)))
    box(m, b, -3.6, 3.6, -7.6, -1.0, 2.5, 3.9, "hair")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.0, 3.95, -7.5, -1.4, -2.0, 3.2, "hair"), sbox(m, b, sx, 2.9, 3.8, -7.5, -4.4, -3.2, -1.8, "hair")))
    for s, sx in (("r", -1), ("l", 1)):
        q = f"braid_{s}"
        m.bone(q, b, pivot=(3.5 * sx, -1.8, -1.6), rotation=(-10, 0, -7 * sx))
        for i in range(4):
            r = 0.86 - 0.07 * i
            box(m, q, -r, r, i * 1.25, i * 1.25 + 1.2, -r, r, "braid")
        m.bone(q + "2", q, pivot=(0, 4.9, 0), rotation=(3, 0, 0))
        for i in range(3):
            r = 0.60 - 0.07 * i
            box(m, q + "2", -r, r, i * 1.15, i * 1.15 + 1.1, -r, r, "braid")
        box(m, q + "2", -0.62, 0.62, 3.3, 4.0, -0.62, 0.62, "hair_ring")
        box(m, q + "2", -0.42, 0.42, 3.9, 5.0, -0.42, 0.42, "hair_low")


def hair_bun(m: Model):
    b = "hair_bun"
    m.bone(b, "head")
    _cap(m, b, ((-3.4, 1.0), (-2.2, 0.4), (0.8, 0.4), (1.9, 1.0)))
    box(m, b, -3.6, 3.6, -7.6, -2.4, 2.5, 3.8, "hair")
    mirror(lambda s, sx: sbox(m, b, sx, 3.0, 3.85, -7.5, -3.4, -2.8, 3.2, "hair"))
    m.bone("bun", b, pivot=(0, -4.6, 4.2), rotation=(-14, 0, 0))
    box(m, "bun", -1.7, 1.7, -1.6, 1.6, -0.6, 1.9, "hair")
    box(m, "bun", -1.2, 1.2, -2.0, 2.0, -0.3, 1.5, "hair")
    box(m, "bun", -2.0, 2.0, -1.1, 1.1, -0.2, 1.4, "hair")
    m.bone("bun_pin", "bun", rotation=(0, 0, 38))
    box(m, "bun_pin", -3.2, 3.2, -0.18, 0.18, 0.5, 0.86, "hair_ring")
    box(m, "bun_pin", 3.0, 3.7, -0.4, 0.4, 0.3, 1.06, "gem")
    _tuft(m, "bun_lock_r", b, (-3.45, -3.6, -2.6), (-4, 0, 3), 0.7, 5.6, 0.7)
    _tuft(m, "bun_lock_l", b, (3.45, -3.6, -2.6), (-4, 0, -3), 0.7, 5.0, 0.7)


def hair_wild(m: Model):
    b = "hair_wild"
    m.bone(b, "head")
    _cap(m, b, ((-3.7, 1.9), (-2.1, 1.1), (-0.5, 1.6), (1.0, 1.0), (2.1, 1.8)))
    box(m, b, -3.9, 3.9, -7.9, -0.6, 2.2, 4.4, "hair")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.0, 4.3, -7.8, -1.4, -1.4, 3.4, "hair"), sbox(m, b, sx, 2.9, 4.0, -7.6, -4.0, -3.2, -1.2, "hair")))
    for i, (x, y, z, rx, rz, w, ln) in enumerate(((-3.9, -6.2, 1.2, 14, 26, 1.7, 3.6), (3.9, -6.4, 0.8, 12, -28, 1.7, 3.4), (-3.7, -3.4, 2.4, 20, 18, 1.8, 4.4), (3.7, -3.6, 2.4, 20, -18, 1.8, 4.2),
                                                  (-2.0, -8.0, 3.0, 62, 8, 1.8, 3.0), (1.4, -8.0, 3.2, 60, -8, 1.8, 3.2), (0.0, -7.2, 4.2, 44, 0, 2.0, 3.4))):
        _tuft(m, f"wild{i}", b, (x, y, z), (rx, 0, rz), w, ln, 1.0)
    m.bone("mane1", b, pivot=(0, -1.0, 3.4), rotation=(10, 0, 0))
    for i, (x, w) in enumerate(((-4.4, 2.4), (-2.2, 2.3), (0.0, 2.3), (2.1, 2.4))):
        box(m, "mane1", x, x + w, -0.4, 3.8, -0.8 + 0.2 * (i % 2), 1.1 + 0.2 * (i % 2), "hair")
    m.bone("mane2", "mane1", pivot=(0, 3.6, 0.1), rotation=(2, 0, 0))
    for i, (x, w, h) in enumerate(((-4.0, 1.8, 2.8), (-2.2, 1.8, 4.2), (-0.3, 1.6, 3.4), (1.4, 1.7, 4.4), (3.0, 1.2, 2.6))):
        box(m, "mane2", x, x + w, -0.2, h, -0.6 + 0.2 * (i % 2), 0.8 + 0.2 * (i % 2), "hair_low")


def hair_curls(m: Model):
    b = "hair_curls"
    m.bone(b, "head")
    _cap(m, b, ((-3.5, 1.5), (-2.0, 1.0), (-0.4, 1.3), (1.1, 0.9), (2.2, 1.5)))
    box(m, b, -3.6, 3.6, -7.6, -1.4, 2.5, 4.0, "hair")
    mirror(lambda s, sx: sbox(m, b, sx, 3.0, 3.95, -7.5, -2.4, -2.4, 3.2, "hair"))
    k = 0
    for sx in (-1, 1):
        for j, (y, z, r) in enumerate(((-2.8, -2.0, 0.95), (-1.4, -1.0, 1.05), (-2.2, 0.8, 1.1), (-0.4, 0.4, 1.1), (-1.2, 2.4, 1.15), (0.6, 1.8, 1.0))):
            n = f"curl{k}"
            m.bone(n, b, pivot=(3.7 * sx, y, z), rotation=(20 * j, 0, 38 + 14 * j))
            box(m, n, -r, r, -r, r, -r * 0.8, r * 0.8, "hair")
            k += 1
    m.bone("curls1", b, pivot=(0, -1.4, 3.3), rotation=(6, 0, 0))
    for j, (x, y, r) in enumerate(((-2.8, 0.4, 1.2), (-1.0, 0.9, 1.25), (0.9, 0.7, 1.2), (2.7, 0.4, 1.2), (-2.0, 2.4, 1.1), (0.0, 2.9, 1.15), (1.9, 2.4, 1.1))):
        n = f"curl{k}"
        m.bone(n, "curls1", pivot=(x, y, 0.1), rotation=(0, 0, 30 + 17 * j))
        box(m, n, -r, r, -r, r, -0.8, 0.9, "hair")
        k += 1


HAIR = {"short": hair_short, "bald": hair_bald, "long": hair_long, "tail": hair_tail, "braids": hair_braids, "bun": hair_bun, "wild": hair_wild, "curls": hair_curls}


def _moustache(m: Model, b: str, droop: float, ln: float = 2.6, thick: float = 0.5):
    for s, sx in (("r", -1), ("l", 1)):
        q = f"{b}_m{s}"
        m.bone(q, b, pivot=(0.2 * sx, -2.35, -3.55), rotation=(0, 0, droop * sx))
        sbox(m, q, sx, -0.25, ln * 0.72, -thick * 0.55, thick * 0.55, -0.55, 0.3, "beard")
        sbox(m, q, sx, ln * 0.62, ln, -thick * 0.35, thick * 0.75, -0.45, 0.25, "beard")


def _jaw(m: Model, b: str, low: float):
    # (ein Haar vor der Wange: Auf derselben Ebene wie das Gesicht flimmerte der Backenbart)
    mirror(lambda s, sx: (sbox(m, b, sx, 2.5, 3.65, -3.6, low, -3.47, -1.0, "beard"), sbox(m, b, sx, 2.95, 3.6, -4.6, -3.2, -2.4, -0.9, "beard")))
    box(m, b, -2.7, 2.7, -1.35, low, -3.95, -2.4, "beard")
    box(m, b, -1.1, 1.1, -1.7, -0.9, -3.8, -3.2, "beard")


def beard_full(m: Model):
    b = "beard_full"
    m.bone(b, "head")
    _jaw(m, b, 0.5)
    _moustache(m, b, 20)
    box(m, b, -1.9, 1.9, 0.2, 1.3, -3.8, -2.2, "beard")


def beard_long(m: Model):
    b = "beard_long"
    m.bone(b, "head")
    _jaw(m, b, 0.4)
    _moustache(m, b, 24, 3.0, 0.6)
    m.bone("beard_long1", b, pivot=(0, 0.0, -3.1), rotation=(-6, 0, 0))
    box(m, "beard_long1", -2.6, 2.6, -0.2, 2.2, -0.9, 0.8, "beard")
    box(m, "beard_long1", -1.7, 1.7, 1.9, 3.6, -0.85, 0.7, "beard")
    m.bone("beard_long2", "beard_long1", pivot=(0, 3.4, 0), rotation=(3, 0, 0))
    box(m, "beard_long2", -0.95, 0.95, 0, 0.7, -0.75, 0.6, "hair_ring")
    box(m, "beard_long2", -1.05, 1.05, 0.6, 2.2, -0.7, 0.55, "beard")
    box(m, "beard_long2", -0.55, 0.55, 2.1, 3.2, -0.45, 0.35, "beard")


def beard_fork(m: Model):
    b = "beard_fork"
    m.bone(b, "head")
    _jaw(m, b, 0.4)
    _moustache(m, b, 14, 2.8, 0.5)
    m.bone("beard_fork1", b, pivot=(0, 0.1, -3.1), rotation=(-5, 0, 0))
    for s, sx in (("r", -1), ("l", 1)):
        q = f"fork_{s}"
        m.bone(q, "beard_fork1", pivot=(1.2 * sx, 0, 0), rotation=(0, 0, -9 * sx))
        box(m, q, -1.0, 1.0, -0.2, 1.8, -0.75, 0.65, "beard")
        box(m, q, -0.7, 0.7, 1.7, 2.3, -0.7, 0.6, "hair_ring")
        box(m, q, -0.6, 0.6, 2.2, 3.6, -0.5, 0.45, "beard")


def beard_goat(m: Model):
    b = "beard_goat"
    m.bone(b, "head")
    _moustache(m, b, 8, 2.1, 0.36)
    box(m, b, -0.95, 0.95, -1.3, 0.4, -3.9, -3.1, "beard")
    box(m, b, -0.6, 0.6, 0.2, 1.4, -3.95, -3.2, "beard")
    box(m, b, -0.3, 0.3, 1.2, 2.1, -3.95, -3.4, "beard")


def beard_stache(m: Model):
    b = "beard_stache"
    m.bone(b, "head")
    for s, sx in (("r", -1), ("l", 1)):
        q = f"{b}_m{s}"
        m.bone(q, b, pivot=(0.2 * sx, -2.4, -3.55), rotation=(0, 0, 12 * sx))
        sbox(m, q, sx, -0.25, 2.2, -0.45, 0.4, -0.65, 0.3, "beard")
        m.bone(q + "2", q, pivot=(2.1 * sx, 0.05, -0.15), rotation=(0, 0, -38 * sx))
        sbox(m, q + "2", sx, -0.15, 1.5, -0.32, 0.28, -0.35, 0.3, "beard")
        m.bone(q + "3", q + "2", pivot=(1.4 * sx, 0, 0), rotation=(0, 0, -52 * sx))
        sbox(m, q + "3", sx, -0.1, 0.9, -0.22, 0.2, -0.25, 0.22, "beard")
    box(m, b, -0.5, 0.5, -1.2, -0.3, -3.85, -3.2, "beard")


BEARD = {"full": beard_full, "long": beard_long, "fork": beard_fork, "goat": beard_goat, "stache": beard_stache}


# =============================================================================================
# Die Kronen nach dem Rang
# =============================================================================================

def _ring(m: Model, b: str, y0: float, y1: float, r0: float, r1: float, mat: str):
    """Ein eckiger Reif: außen r1, innen r0."""
    box(m, b, -r1, r1, y0, y1, -r1, -r0, mat)
    box(m, b, -r1, r1, y0, y1, r0, r1, mat)
    for sx in (-1, 1):
        sbox(m, b, sx, r0, r1, y0 + 0.011, y1 - 0.011, -r0, r0, mat)


def _around(r: float, front: int, sides: int, back: int):
    """Stellen rings um den Reif: (x, z, Drehung um y)."""
    out = []
    for i in range(front):
        out.append((-r + 2 * r * i / max(1, front - 1) if front > 1 else 0.0, -r, 0.0))
    for i in range(back):
        out.append((-r + 2 * r * i / max(1, back - 1) if back > 1 else 0.0, r, 180.0))
    for i in range(sides):
        z = -r + 2 * r * (i + 1) / (sides + 1)
        out += [(-r, z, 90.0), (r, z, -90.0)]
    return out


def _leaf(m: Model, name: str, b: str, x: float, z: float, turn: float, y: float, h: float, w: float = 0.62, mat: str = "crown_leaf"):
    """Ein aufrechtes Blatt: unten schmal, in der Mitte breit, oben spitz (kein Kreuz)."""
    m.bone(name, b, pivot=(x, y, z), rotation=(0, turn, 0))
    box(m, name, -w * 0.45, w * 0.45, -h * 0.32, 0.1, -0.2, 0.2, mat)
    box(m, name, -w, w, -h * 0.72, -h * 0.28, -0.24, 0.24, mat)
    box(m, name, -w * 0.62, w * 0.62, -h * 0.9, -h * 0.7, -0.2, 0.2, mat)
    box(m, name, -w * 0.28, w * 0.28, -h * 1.08, -h * 0.88, -0.16, 0.16, mat)


def _pearl(m: Model, b: str, x: float, y: float, z: float, r: float = 0.42, mat: str = "pearl"):
    box(m, b, x - r, x + r, y - r * 0.72, y + r * 0.72, z - r * 0.72, z + r * 0.72, mat)
    box(m, b, x - r * 0.72, x + r * 0.72, y - r, y + r, z - r * 0.72, z + r * 0.72, mat)
    box(m, b, x - r * 0.72, x + r * 0.72, y - r * 0.72, y + r * 0.72, z - r, z + r, mat)


def crowns(m: Model, y: float = -6.35):
    """Die sechs Kronen: Baron (Reif mit Perlen), Graf (neun Zacken mit Perlen), Markgraf (Blätter und Perlen), Fürst (Blätter, Stoffhaube,
    ein Bügel), Herzog (Hermelin, Blätter, Haube), König (hohe Blätter, vier Bügel, Kugel). Passen über Haar, Helm und Kapuze."""
    r0, r1 = 3.35, 4.24                                                                      # innen liegt der Reif am Kopf an
    mid = r1 - 0.25

    pr = mid - 0.02

    def start(kind: str) -> str:
        b = f"crown_{kind}"
        m.bone(b, "head", pivot=(0, y, 0))
        return b

    def gemmed(b: str, big: bool = True):
        if big:
            box(m, b, -0.75, 0.75, -0.75, 0.55, -r1 - 0.28, -r1 + 0.1, "trim")
            box(m, b, -0.42, 0.42, -0.45, 0.25, -r1 - 0.5, -r1 - 0.2, "gem")

    b = start("barony")
    _ring(m, b, -0.35, 0.45, r0, r1, "crown_band")
    gemmed(b)
    for x, z, _ in _around(pr, 3, 1, 3):
        _pearl(m, b, x, -0.62, z, 0.40)

    b = start("county")
    _ring(m, b, -0.4, 0.5, r0, r1, "crown_band")
    gemmed(b)
    for i, (x, z, t) in enumerate(_around(mid, 5, 2, 3)):
        n = f"cc{i}"
        m.bone(n, b, pivot=(x, -0.3, z), rotation=(0, t, 0))
        box(m, n, -0.36, 0.36, -0.9, 0, -0.22, 0.22, "crown_leaf")
        box(m, n, -0.2, 0.2, -1.6, -0.85, -0.18, 0.18, "crown_leaf")
        _pearl(m, n, 0, -1.85, 0, 0.36)

    b = start("march")
    _ring(m, b, -0.5, 0.5, r0, r1, "crown_band")
    gemmed(b)
    for i, (x, z, t) in enumerate(_around(mid, 5, 2, 3)):
        if i % 2 == 0:
            _leaf(m, f"cm{i}", b, x, z, t, -0.4, 2.2, 0.62)
        else:
            _pearl(m, b, x, -0.85, z, 0.38)

    b = start("principality")
    _ring(m, b, -0.6, 0.55, r0, r1, "crown_band")
    gemmed(b)
    box(m, b, -3.7, 3.7, -2.2, -0.3, -3.7, 3.7, "cap_cloth")
    box(m, b, -2.7, 2.7, -3.0, -2.0, -2.7, 2.7, "cap_cloth")
    for i, (x, z, t) in enumerate(_around(mid, 3, 1, 3)):
        _leaf(m, f"cp{i}", b, x, z, t, -0.5, 2.6, 0.7)
    box(m, b, -0.32, 0.32, -3.5, -2.9, -3.0, 3.0, "trim")
    _pearl(m, b, 0, -4.0, 0, 0.62, "trim")

    b = start("duchy")
    _ring(m, b, -0.9, 0.7, r0 - 0.1, r1 + 0.35, "ermine")
    box(m, b, -3.7, 3.7, -2.6, -0.4, -3.7, 3.7, "cap_cloth")
    box(m, b, -2.8, 2.8, -3.5, -2.4, -2.8, 2.8, "cap_cloth")
    for i, (x, z, t) in enumerate(_around(mid, 3, 1, 3)):
        _leaf(m, f"cd{i}", b, x, z, t, -0.8, 2.9, 0.78)
        if z < 0 and abs(x) < 0.1:
            box(m, f"cd{i}", -0.34, 0.34, -1.9, -1.2, -0.45, -0.2, "gem")
    for ax in (0, 1):
        q = f"cd_arch{ax}"
        m.bone(q, b, rotation=(0, 90 * ax, 0))
        box(m, q, -0.3, 0.3, -4.0, -3.4 + 0.02 * ax, -2.9, 2.9, "trim")
    _pearl(m, b, 0, -4.4, 0, 0.6, "gem")

    b = start("kingdom")
    _ring(m, b, -1.1, 0.6, r0, r1, "crown_band")
    _ring(m, b, -1.35, -1.1, r0 - 0.05, r1 + 0.12, "trim")
    _ring(m, b, 0.5, 0.75, r0 - 0.05, r1 + 0.12, "trim")
    gemmed(b)
    for x, z, t in _around(r1, 1, 1, 1):
        if t:
            sx = -1 if x < 0 else 1
            if abs(x) > 1:
                sbox(m, b, sx, r1 - 0.1, r1 + 0.25, -0.6, 0.1, -0.35, 0.35, "gem")
    box(m, b, -3.5, 3.5, -2.8, -0.8, -3.5, 3.5, "cap_cloth")
    for i, (x, z, t) in enumerate(_around(mid, 3, 1, 3)):
        tall = abs(x) < 0.1 or abs(z) < 0.1
        _leaf(m, f"ck{i}", b, x, z, t, -1.1, 3.6 if tall else 2.5, 0.9 if tall else 0.66)
        if tall:
            box(m, f"ck{i}", -0.32, 0.32, -2.2, -1.5, -0.45, -0.2, "gem")
    for ax in (0, 1):
        for d in (-1, 1):
            q = f"ck_arch{ax}{'a' if d < 0 else 'b'}"
            m.bone(q, b, pivot=(0, -4.9, 0), rotation=(0, 90 * ax, 0))
            m.bone(q + "2", q, pivot=(0, 0, 3.9 * d), rotation=(-24 * d, 0, 0))
            box(m, q, -0.32, 0.32, -0.35 + 0.02 * ax, 0.2, *sorted((0, 2.2 * d)), "trim")
            m.bone(q + "1", q, pivot=(0, -0.08, 2.1 * d), rotation=(-34 * d, 0, 0))
            box(m, q + "1", -0.31, 0.31, -0.27, 0.27, *sorted((0, 2.4 * d)), "trim")
    _pearl(m, b, 0, -5.7, 0, 0.78, "trim")
    _pearl(m, b, 0, -6.7, 0, 0.42, "gem")


# =============================================================================================
# Umhang
# =============================================================================================

def cape(m: Model, bone: str = "cape", y: float = -6.0, z: float = 2.7, half: float = 5.0, thick: float = 0.7, lean: float = 6.0, x: float = 0.0, tilt: float = 0.0):
    """Der Umhang: genau so groß wie ein Banner (20 × 40 Bildpunkte) – darauf liegt das ganze Wappen."""
    m.bone(f"{bone}1", "chest", pivot=(x, y, z), rotation=(lean, 0, tilt))
    box(m, f"{bone}1", -half, half, 0, 7.0, 0, thick, "cape")
    m.bone(f"{bone}2", f"{bone}1", pivot=(0, 6.9, 0), rotation=(1, 0, 0))
    box(m, f"{bone}2", -half, half, 0.1, 7.1, 0.02, thick - 0.02, "cape")
    m.bone(f"{bone}3", f"{bone}2", pivot=(0, 6.9, 0), rotation=(1, 0, 0))
    box(m, f"{bone}3", -half, half, 0.2, 6.2, 0.0, thick, "cape_low")
    # am Rand der Umhang im Raum: chest 4.6 + y … + 20


def cape_paint(y: float = -6.0, half: float = 5.0, torn: float = 2.6, base: float = 0.46, x: float = 0.0, inner=None):
    """Außen das Wappen, innen dunkler Stoff."""
    top = 4.6 + y
    return crest(x - half, x + half, top, top + 20.0, base=base, fold=0.15, width=2.7, faces=("back",), under=inner or P.cloth("field", 0.30, 0.14, 2.6), torn=torn)


# =============================================================================================
# Maler für Kopf und Krone (für alle gleich)
# =============================================================================================

def _braid(ctx: Ctx):
    k = (ctx.s + ctx.t) % 4 if ctx.face in ("front", "west") else (ctx.s - ctx.t) % 4
    return tone(ctx.pal["hair"], 0.58 - (0.24 if k == 0 else 0.0) + (0.12 if k == 2 else 0.0) + P.grain(ctx, 77) * 0.06)


def bandage(ctx: Ctx):
    v = 0.56 + (0.14 if ctx.t % 3 == 1 else -0.08 if ctx.t % 3 == 2 else 0.02) + P.grain(ctx, 48) * 0.06
    col = tone(ctx.pal["linen"], v)
    if P.n3(ctx, 0.8, 0.8, 0.8, 49) > 0.1:
        col = mix(col, tone(ctx.pal["blood"], 0.6), 0.75)
    return col


def common_materials() -> dict:
    mats = {f"face_{n}": _face_paint(n) for n in FACES}
    mats |= {
        "skin": P.skin(base=0.62), "nose_skin": P.skin(base=0.70), "hair": P.hair("hair", 0.50, shine=0.22, wave=0.8), "hair_low": P.hair("hair", 0.44, wave=0.8),
        "beard": P.hair("hair", 0.55, wave=0.9, seed=83), "brow": P.hair("hair", 0.34, seed=84), "braid": _braid, "hair_ring": P.band("trim", 0.6),
        "trim": P.band("trim", 0.62), "gem": P.gem("gem"), "pearl": P.gem("pearl"), "crown_leaf": P.plate("trim", None, 0.62, rnd=0.1),
        "crown_band": P.band("trim", 0.56, motif=lambda p, c: 0.9 if (c.s // 2) % 4 == 1 and 0.3 < p.v < 0.7 else 0.0, motif_key="gem"),
        "cap_cloth": P.cloth("field", 0.5, 0.16, 2.0), "ermine": P.fur("ermine", None, 0.62, length=2.0, spots="tail", seed=75), "bandage": bandage,
        "cape": cape_paint(torn=0.0), "cape_low": cape_paint(),
    }
    return mats


# =============================================================================================
# Auswahl
# =============================================================================================

RANKS = ("barony", "county", "march", "principality", "duchy", "kingdom")
ARMOR = {"barony": 1, "county": 2, "march": 2, "principality": 3, "duchy": 3, "kingdom": 3}


@dataclass(frozen=True)
class Traits:
    """Was einen einzelnen Herrscher ausmacht (im Spiel: LordTraits.java)."""
    rank: str = "county"
    face: str = "m1"
    hair: str = "short"
    beard: str = ""
    helm: bool = False
    colors: tuple = ("blue", "yellow", "yellow", "silver", "bright", "brown", "black", "wolf", "fair", "brown", "blue", "ruby")
    arms: tuple = (("lion", "charge"),)

    def palette(self) -> dict:
        return {k: CHOICES[k][c] for k, c in zip(CHOICES, self.colors)}


def hidden(mod, t: Traits, broken: bool = False) -> list[str]:
    """Alle Knochen, die dieser Herrscher nicht zeigt."""
    out = [f"face_{n}" for n in mod.FACES if n != t.face]
    out += [f"hair_{n}" for n in mod.HAIR if n != t.hair]
    out += [f"beard_{n}" for n in mod.BEARD if n != t.beard]
    out += [f"crown_{r}" for r in RANKS if r != t.rank]
    k = ARMOR[t.rank]
    for name, (lo, hi) in mod.CLASSES.items():
        if not lo <= k <= hi:
            out.append(name)
    if t.rank not in ("duchy", "kingdom"):
        out += list(mod.REGAL)
    helm = t.helm and not broken
    if not helm:
        out += list(mod.HELM)
    elif t.hair in ("wild", "curls", "bun", "braids", "short", "long", "tail"):
        out.append(f"hair_{t.hair}_top")
    out += list(mod.WHOLE if broken else mod.BROKEN)
    return out


def shade_groups(mod, m: Model, base: dict, heads: bool) -> dict:
    """Schattenrechnung: Teile, zwischen denen gewählt wird, verdunkeln einander nicht – jedes bekommt ein eigenes Bit. ``heads``: Die Bits
    reichen nicht für alles auf einmal; die Köpfe rechnet ein zweiter Durchgang, in dem alles andere keine Schatten wirft."""
    out = dict(base)
    bit = 3
    if heads:
        for n in mod.HAIR:
            out[f"hair_{n}"] = (0, 0)
        for names in ([f"beard_{n}" for n in mod.BEARD], [f"crown_{r}" for r in RANKS], mod.CLASSES, mod.HELM, mod.REGAL):
            for n in names:
                out[n] = (0, 0)
        for n in mod.FACES:
            out[f"face_{n}"] = (1 << bit, 1 | 1 << bit)
            bit += 1
        return out
    for n in mod.FACES:
        out[f"face_{n}"] = (0, 1)
    sets = [[f"hair_{n}"] for n in mod.HAIR] + [[f"beard_{n}"] for n in mod.BEARD] + [[f"crown_{r}"] for r in RANKS]
    classes: dict = {}
    for name, span in mod.CLASSES.items():
        classes.setdefault(span, []).append(name)
    sets += list(classes.values()) + [list(mod.HELM)] + [list(mod.REGAL)]
    for names in sets:
        for n in names:
            if n in m.bones:
                out[n] = (1 << bit, 1 | 1 << bit)
        bit += 1
    assert bit < 31, bit
    return out


def arms_preview(layers, border: bool = False) -> np.ndarray:
    """Ein Wappen für die Vorschau (40 × 20 Nummern von Tonleitern) aus den eigenen Bannermustern der Mod."""
    from pathlib import Path
    root = Path(__file__).resolve().parents[3] / "src/main/resources/assets/kingdomsatwar/textures/entity/banner"
    out = np.full((40, 20), KEYS.index("field"))
    for name, key in layers:
        file = root / f"{name}.png"
        if name == "border":
            out[:2], out[-2:], out[:, :2], out[:, -2:] = (KEYS.index(key),) * 4
        elif file.exists():
            a = np.asarray(Image.open(file).convert("RGBA"))[1:41, 1:21, 3]
            out[a > 127] = KEYS.index(key)
    return out


def textures(mod, m: Model, broken: bool, base_groups: dict) -> tuple:
    """Das kodierte Bilderpaar einer Gestalt für eine Phase."""
    gone = mod.WHOLE if broken else mod.BROKEN
    ao = occlusion(m, None, groups=shade_groups(mod, m, base_groups, False), reach=5.0, hidden=gone)
    second = occlusion(m, None, groups=shade_groups(mod, m, base_groups, True), reach=5.0, hidden=gone)
    heads = {f"face_{n}" for n in mod.FACES}
    for c in m.all_cubes():
        b = c.bone
        while b is not None and b.name not in heads:
            b = b.parent
        if b is not None:
            for u0, v0, fw, fh in face_rects(c).values():
                part = np.s_[v0 * m.tex_res:(v0 + fh) * m.tex_res, u0 * m.tex_res:(u0 + fw) * m.tex_res]
                ao[part] = second[part]
    return coded(m, mod.materials(broken), {"res": m.tex_res, "broken": broken}, ao)


__all__ = ["Traits", "compose", "crest", "coded", "textures", "hidden", "faces", "crowns", "cape", "cape_paint", "common_materials", "replace", "shade", "field"]
