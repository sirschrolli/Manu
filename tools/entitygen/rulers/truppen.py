"""
Die Truppen der Reiche (seit 2.0): ein gemeinsamer Kleiderschrank auf dem Gerüst der Herrscher – Leiber, Ärmel, Beinkleider, Helme,
Rucksäcke. Was ein Krieger trägt, sagt seine Rolle (:data:`ROLES`); aus mehreren Möglichkeiten wählt das Spiel nach seiner Kennung.

Zwei Modelle: ``troop`` (alles, was zum Reich gehört, eine Textur je Reich) und ``folk`` (Köpfe, Haar, Bärte, bloße Haut, eine Textur je
Hautton und Haarfarbe). So trägt ein ganzes Heer dieselbe Textur, und trotzdem hat jeder sein eigenes Gesicht.

Kleine Teile (Nieten, Schnallen, Pfeile im Köcher …) hängen an eigenen Knochen (:attr:`Kit.fine`) und verschwinden in der Ferne.
"""
from __future__ import annotations

from ..geometry import Model
from . import lords, truppen_waffen
from .parts import box, mirror, sbox
from .rig import skeleton
from .waffen import octa, plume

FACES = ("m1", "m2", "m3", "m6", "m7", "m8", "f1", "f2")
HAIR = ("short", "tail", "long", "curls", "bald", "wild")
BEARD = ("full", "goat", "stache", "long")


class Kit:
    """Baut ein Modell und merkt sich, welche Knochen zu welchem Stück gehören."""

    def __init__(self, m: Model):
        self.m = m
        self.pieces: dict[str, list[str]] = {}
        self.fine: list[str] = []
        self.name = ""

    def piece(self, name: str) -> "Kit":
        assert name not in self.pieces, name
        self.name = name
        self.pieces[name] = []
        return self

    def on(self, parent: str, tag: str = "", pivot=(0.0, 0.0, 0.0), rotation=(0.0, 0.0, 0.0)) -> str:
        """Ein Knochen dieses Stücks an einem Knochen des Gerüsts."""
        n = f"{self.name}_{parent}{tag}"
        self.m.bone(n, parent, pivot, rotation)
        self.pieces[self.name].append(n)
        return n

    def small(self, parent: str, tag: str = "f", pivot=(0.0, 0.0, 0.0), rotation=(0.0, 0.0, 0.0)) -> str:
        """Ein Knochen mit kleinen Teilen an einem Knochen dieses Stücks: in der Ferne nicht zu sehen."""
        n = f"{parent}_{tag}"
        self.m.bone(n, parent, pivot, rotation)
        self.fine.append(n)
        return n

    def sub(self, parent: str, tag: str, pivot=(0.0, 0.0, 0.0), rotation=(0.0, 0.0, 0.0)) -> str:
        n = f"{parent}_{tag}"
        self.m.bone(n, parent, pivot, rotation)
        return n


# =============================================================================================
# Leib
# =============================================================================================

def torsos(k: Kit) -> None:
    m = k.m

    # ---- Fußvolk: gesteppter Rock, darüber der Wappenrock
    k.piece("t_gamb")
    b = k.on("chest")
    box(m, b, -4.05, 4.05, -7.0, 0.1, -2.35, 2.35, "quilt")
    box(m, b, -2.5, 2.5, -7.9, -6.9, -2.0, 2.0, "quilt_collar")
    box(m, b, -3.5, 3.5, -7.2, 0.2, -2.74, -2.2, "surcoat")
    box(m, b, -3.5, 3.5, -7.2, 0.2, 2.2, 2.74, "surcoat")
    mirror(lambda s, sx: sbox(m, b, sx, 1.7, 3.5, -7.5, -6.9, -2.6, 2.6, "surcoat"))
    m.cube(b, (-5, -8.3, -4.26), (10, 10, 3.0), "crest_chest", inflate=-1.44)
    b = k.on("belly")
    box(m, b, -3.75, 3.75, -4.9, 0.5, -2.2, 2.2, "quilt")
    box(m, b, -3.3, 3.3, -4.9, 0.7, -2.55, 2.55, "surcoat_low")

    # ---- Schützen: Lederwams über dem Hemd, vorn geschnürt
    k.piece("t_jerkin")
    b = k.on("chest")
    box(m, b, -3.95, 3.95, -7.0, 0.0, -2.2, 2.2, "shirt")
    box(m, b, -4.15, 4.15, -6.7, 0.3, -2.5, 2.5, "jerkin")
    box(m, b, -2.5, 2.5, -7.8, -6.6, -2.2, 2.1, "jerkin_collar")
    box(m, b, -0.8, 0.8, -6.4, 0.2, -2.72, -2.3, "shirt")
    f = k.small(b)
    for i in range(4):
        q = k.sub(f, f"l{i}", (0, -5.4 + 1.5 * i, -2.78), (0, 0, 24 if i % 2 else -24))
        box(m, q, -0.95, 0.95, -0.17, 0.17, -0.12, 0.12, "lace")
    q = k.sub(b, "strap", (0, -3.4, 0), (0, 0, 42))
    box(m, q, -5.0, 5.0, -0.6, 0.6, -2.95, 2.9, "strap")
    box(m, k.small(q), -0.7, 0.7, -0.85, 0.85, -3.2, -2.8, "buckle")
    b = k.on("belly")
    box(m, b, -3.75, 3.75, -4.9, 0.6, -2.3, 2.3, "jerkin")

    # ---- Armbrust und Hellebarde: Brigantine mit Stahlreifen, Kettenkragen
    k.piece("t_brig")
    b = k.on("chest")
    box(m, b, -4.25, 4.25, -6.8, 0.3, -2.7, 2.7, "brig")
    box(m, b, -3.5, 3.5, -6.0, -0.2, -3.25, -2.6, "brig")
    box(m, b, -3.0, 3.0, -8.0, -6.6, -2.5, 2.4, "mail")
    f = k.small(b)
    for y in (-5.4, -3.5, -1.6):
        box(m, f, -3.62, 3.62, y, y + 0.5, -3.42, -3.1, "brig_band")
        box(m, f, -0.55, 0.55, y - 0.18, y + 0.68, -3.62, -3.3, "buckle")
    b = k.on("belly")
    box(m, b, -3.95, 3.95, -4.9, 0.7, -2.5, 2.5, "brig")

    # ---- Ritter, Hauptleute, Reiter, Leibgarde: Brustplatte mit Grat, Halsberge, Bauchreifen
    k.piece("t_plate")
    b = k.on("chest")
    box(m, b, -4.35, 4.35, -6.8, 0.2, -2.75, 2.7, "cuirass")
    box(m, b, -3.6, 3.6, -6.1, -0.4, -3.6, -2.65, "breast")
    box(m, b, -2.5, 2.5, -5.4, -1.1, -4.0, -3.3, "breast")
    box(m, b, -3.05, 3.05, -8.2, -6.7, -2.65, 2.55, "gorget")
    f = k.small(b)
    box(m, f, -3.2, 3.2, -8.42, -8.1, -2.8, 2.7, "trim")
    box(m, f, -2.3, 2.3, -7.1, -6.4, -3.0, -2.3, "trim")
    mirror(lambda s, sx: sbox(m, f, sx, 2.2, 3.2, -6.7, -5.6, -3.85, -3.2, "buckle"))
    b = k.on("belly")
    for i, (w, y) in enumerate(((4.15, -3.9), (4.05, -2.5), (4.25, -1.1))):
        box(m, b, -w, w, y, y + 1.6, -2.55 - 0.1 * i, 2.55 + 0.1 * i, "lame")

    # ---- Doppelsöldner: geschlitztes Wams, kurze Kugelbrust
    k.piece("t_slash")
    b = k.on("chest")
    box(m, b, -4.15, 4.15, -6.9, 0.2, -2.55, 2.55, "slash_v")
    box(m, b, -3.4, 3.4, -6.0, -0.9, -3.3, -2.5, "breast")
    box(m, b, -2.5, 2.5, -5.0, -1.4, -3.8, -3.1, "breast")
    box(m, b, -2.7, 2.7, -7.9, -6.7, -2.3, 2.2, "ruffle")
    q = k.sub(b, "x1", (0, -3.2, 2.62), (0, 0, 45))
    box(m, q, -4.6, 4.6, -0.5, 0.5, -0.12, 0.2, "strap")
    q = k.sub(b, "x2", (0, -3.2, 2.62), (0, 0, -45))
    box(m, q, -4.6, 4.6, -0.5, 0.5, -0.1, 0.24, "strap")
    b = k.on("belly")
    box(m, b, -3.85, 3.85, -4.9, 0.6, -2.35, 2.35, "slash_v")

    # ---- Berserker: Pelz über den Schultern, gekreuzte Riemen (die nackte Brust liegt im Modell der Leute)
    k.piece("t_pelt")
    b = k.on("chest")
    box(m, b, -5.4, 5.4, -8.4, -5.9, -1.4, 3.6, "fur")
    box(m, b, -4.6, 4.6, -6.2, -3.4, 2.3, 3.8, "fur")
    box(m, b, -3.2, 3.2, -3.7, -1.4, 2.4, 3.5, "fur")
    mirror(lambda s, sx: (
        sbox(m, b, sx, 1.9, 5.6, -8.1, -5.4, -3.2, -1.2, "fur"),
        m.bone(f"{b}_t{s}", b, pivot=(5.0 * sx, -6.8, 0.6), rotation=(0, 0, -20 * sx)),
        sbox(m, f"{b}_t{s}", sx, -0.8, 1.5, -1.2, 2.0, -2.4, 2.6, "fur"),
        m.bone(f"{b}_p{s}", b, pivot=(3.3 * sx, -5.6, -3.0), rotation=(-4, 0, 9 * sx)),
        box(m, f"{b}_p{s}", -0.95, 0.95, 0, 2.6, -0.6, 0.45, "fur"),
        box(m, f"{b}_p{s}", -1.15, 1.15, 2.2, 3.5, -0.9, 0.5, "fur_dark"),
    ))
    for sx in (-1, 1):
        q = k.sub(b, "s" + ("r" if sx < 0 else "l"), (0, -3.0, 0), (0, 0, 40 * sx))
        box(m, q, -4.9, 4.9, -0.5, 0.5, -2.62 - 0.07 * (sx > 0), 2.62 + 0.07 * (sx > 0), "strap")
    q = k.sub(b, "disc", (0, -3.0, -2.7), (90, 0, 0))
    octa(m, q, 0.0, 0.5, 1.45, "trim_plate")
    octa(m, q, 0.4, 0.8, 0.8, "gem", False)

    # ---- Kampfmagier und Heiler: Robe, darüber ein Schulterkragen
    k.piece("t_robe")
    b = k.on("chest")
    box(m, b, -4.05, 4.05, -7.0, 0.2, -2.4, 2.4, "robe")
    box(m, b, -1.1, 1.1, -5.4, 0.2, -2.72, -2.3, "robe_front")
    box(m, b, -5.0, 5.0, -7.7, -5.0, -3.0, 3.0, "mantle")
    box(m, b, -2.8, 2.8, -8.4, -7.3, -2.5, 2.5, "mantle_neck")
    q = k.sub(b, "clasp", (0, -5.9, -3.05), (90, 0, 0))
    octa(m, q, 0.0, 0.4, 1.0, "trim_plate")
    octa(m, q, 0.35, 0.7, 0.55, "gem", False)
    b = k.on("belly")
    box(m, b, -3.8, 3.8, -4.9, 0.6, -2.3, 2.3, "robe")
    box(m, b, -1.05, 1.05, -4.9, 0.7, -2.6, -2.2, "robe_front")

    # ---- Gesandter: Samtwams mit Goldknöpfen und Halskrause, darüber der offene Überrock mit Pelzbesatz, auf der Brust die Amtskette
    k.piece("t_court")
    b = k.on("chest")
    box(m, b, -3.95, 3.95, -7.0, 0.15, -2.3, 2.3, "velvet")
    box(m, b, -2.7, 2.7, -8.2, -6.9, -2.5, 2.4, "ruffle")
    box(m, b, -4.55, 4.55, -7.3, 0.3, 2.1, 2.85, "coat")
    box(m, b, -4.3, 4.3, -8.0, -6.3, 1.5, 3.3, "fur")
    mirror(lambda s, sx: (sbox(m, b, sx, 2.2, 4.6, -7.4, 0.3, -2.8, 2.6, "coat"), sbox(m, b, sx, 1.55, 2.75, -7.6, 0.35, -3.25, -2.3, "fur"),
                          sbox(m, b, sx, 1.8, 4.75, -8.05, -6.9, -2.9, 2.9, "fur")))
    q = k.small(b, "knoepfe")
    for i in range(5):
        box(m, q, -0.26, 0.26, -5.9 + 1.25 * i, -5.36 + 1.25 * i, -2.6, -2.2, "trim_plate")
    q = k.sub(b, "kette", (0, -6.6, -3.0), (4, 0, 0))                                          # die Amtskette, unten das Zeichen seines Amts
    mirror(lambda s, sx: (m.bone(f"{q}_{s}", q, pivot=(2.3 * sx, 0, -0.15), rotation=(0, 0, 27 * sx)), box(m, f"{q}_{s}", -0.32, 0.32, 0, 4.9, -0.2, 0.2, "links")))
    p = k.sub(q, "zeichen", (0, 4.9, -0.2), (0, 0, 45))
    box(m, p, -0.85, 0.85, -0.85, 0.85, -0.25, 0.25, "trim_plate")
    box(m, p, -0.42, 0.42, -0.42, 0.42, -0.5, -0.1, "gem")
    b = k.on("belly")
    box(m, b, -3.75, 3.75, -4.9, 0.6, -2.2, 2.2, "velvet")
    box(m, b, -4.25, 4.25, -4.9, 0.6, 2.0, 2.7, "coat")
    mirror(lambda s, sx: (sbox(m, b, sx, 2.2, 4.3, -4.9, 0.6, -2.65, 2.5, "coat"), sbox(m, b, sx, 1.65, 2.75, -4.9, 0.6, -3.05, -2.2, "fur")))

    # ---- Feuertopfwerfer: dicke Schürze (über dem Wams)
    k.piece("t_apron")
    b = k.on("chest")
    box(m, b, -3.3, 3.3, -5.4, 0.5, -3.05, -2.4, "apron")
    mirror(lambda s, sx: (sbox(m, b, sx, 2.0, 2.9, -7.3, -5.2, -2.95, -2.35, "strap"), sbox(m, b, sx, 2.0, 2.9, -7.45, -6.9, -2.9, 2.7, "strap")))
    b = k.on("belly")
    box(m, b, -3.5, 3.5, -4.9, 0.7, -2.85, -2.2, "apron")

    # ---- Meuchler: enges schwarzes Leder, überlappende Lagen, zerfranster Kragen
    k.piece("t_dark")
    b = k.on("chest")
    box(m, b, -3.85, 3.85, -7.0, 0.1, -2.15, 2.15, "dark")
    q = k.sub(b, "a", (0, -3.6, 0), (0, 0, 30))
    box(m, q, -4.3, 4.3, -1.5, 0.3, -2.42, 2.42, "dark_wrap")
    q = k.sub(b, "b", (0, -1.6, 0), (0, 0, -26))
    box(m, q, -4.1, 4.1, -1.1, 0.5, -2.36, 2.36, "dark_wrap")
    box(m, b, -4.7, 4.7, -7.9, -5.6, -2.8, 2.9, "cowl")
    box(m, b, -3.6, 3.6, -5.8, -4.3, 2.0, 3.0, "cowl")
    b = k.on("belly")
    box(m, b, -3.4, 3.4, -4.9, 0.5, -2.0, 2.0, "dark")

    # ---- Drachenjäger: Panzer aus Drachenschuppen, Krallenkette
    k.piece("t_scale")
    b = k.on("chest")
    box(m, b, -4.3, 4.3, -6.9, 0.3, -2.7, 2.7, "scales")
    box(m, b, -3.6, 3.6, -6.2, -0.6, -3.3, -2.6, "scales")
    box(m, b, -2.8, 2.8, -7.9, -6.6, -2.4, 2.3, "jerkin_collar")
    f = k.small(b)
    for i in range(7):
        x = -2.7 + 0.9 * i
        q = k.sub(f, f"c{i}", (x, -5.9 + 1.6 * (1 - (x / 2.7) ** 2), -3.5), (0, 0, -x * 6))
        box(m, q, -0.28, 0.28, 0, 1.0, -0.26, 0.26, "tooth")
        box(m, q, -0.15, 0.15, 0.9, 1.7, -0.14, 0.14, "tooth")
    q = k.sub(b, "strap", (0, -3.4, 0), (0, 0, -40))
    box(m, q, -5.1, 5.1, -0.65, 0.65, -3.1, 3.0, "strap")
    b = k.on("belly")
    box(m, b, -4.0, 4.0, -4.9, 0.7, -2.5, 2.5, "scales")


def belts(k: Kit) -> None:
    m = k.m
    k.piece("b_belt")
    b = k.on("hips")
    box(m, b, -4.0, 4.0, -1.3, 1.7, -2.45, 2.45, "under")
    box(m, b, -4.15, 4.15, -1.6, -0.4, -2.8, 2.8, "belt")
    box(m, b, -0.95, 0.95, -1.9, -0.1, -3.2, -2.7, "buckle")
    f = k.small(b)
    box(m, f, 2.0, 3.8, -0.8, 1.5, -3.5, -2.6, "pouch")
    box(m, f, 1.9, 3.9, -1.0, 0.0, -3.65, -2.6, "pouch_flap")
    box(m, f, -3.9, -2.6, -0.7, 1.1, 2.6, 3.5, "pouch")
    # ---- der breite Gurt des Berserkers
    k.piece("b_wide")
    b = k.on("hips")
    box(m, b, -4.05, 4.05, -1.3, 1.7, -2.5, 2.5, "under")
    box(m, b, -4.3, 4.3, -2.6, -0.1, -2.9, 2.9, "belt")
    q = k.sub(b, "disc", (0, -1.3, -2.95), (90, 0, 0))
    octa(m, q, 0.0, 0.4, 1.4, "trim_plate")
    octa(m, q, 0.3, 0.75, 0.8, "steel_part")
    # ---- die Schärpe des Doppelsöldners
    k.piece("b_sash")
    b = k.on("hips")
    box(m, b, -4.0, 4.0, -1.3, 1.7, -2.45, 2.45, "under")
    box(m, b, -4.2, 4.2, -2.0, -0.2, -2.85, 2.85, "sash")
    q = k.sub(b, "knot", (3.6, -0.9, -2.6), (0, 0, -12))
    box(m, q, -0.9, 0.9, -0.9, 0.9, -0.7, 0.5, "sash")
    f = k.small(q)
    box(m, f, -0.85, 0.55, 0.6, 4.4, -0.35, 0.25, "sash_end")
    box(m, f, 0.1, 1.2, 0.6, 3.4, -0.15, 0.4, "sash_end")
    # ---- das Seil der Magier und Heiler
    k.piece("b_rope")
    b = k.on("hips")
    box(m, b, -3.95, 3.95, -1.3, 1.7, -2.4, 2.4, "robe_low")
    box(m, b, -4.1, 4.1, -1.5, -0.7, -2.7, 2.7, "rope")
    f = k.small(b)
    box(m, f, -1.7, -1.1, -1.0, 4.6, -3.05, -2.65, "rope")
    box(m, f, -1.85, -0.95, 4.4, 5.6, -3.15, -2.6, "rope")


def skirts(k: Kit) -> None:
    m = k.m
    k.piece("s_coat")                                                                        # der Wappenrock, geteilt in den Farben
    for part in ("skirt_f", "skirt_b"):
        box(m, k.on(part), -3.0, 3.0, 0, 5.3, -0.32, 0.32, "tabard")
        box(m, k.on(part + "2"), -3.05, 3.05, 0, 3.9, -0.33, 0.33, "tabard_low")
    mirror(lambda s, sx: box(m, k.on(f"tasset_{s}"), -0.38, 0.38, -0.5, 4.4, -2.6, 2.6, "quilt"))
    k.piece("s_mail")
    for part in ("skirt_f", "skirt_b"):
        box(m, k.on(part), -3.4, 3.4, -0.3, 4.3, -0.34, 0.34, "mail_low")
    mirror(lambda s, sx: box(m, k.on(f"tasset_{s}"), -0.4, 0.4, -0.6, 4.0, -2.8, 2.8, "mail_low"))
    k.piece("s_strips")                                                                      # Lederstreifen
    for part in ("skirt_f", "skirt_b"):
        b = k.on(part)
        for i, (x, y) in enumerate(((-3.5, 3.8), (-1.15, 4.4), (1.2, 3.8))):
            box(m, b, x, x + 2.25, -0.3, y, -0.3 - 0.03 * (i % 2), 0.3 + 0.03 * (i % 2), "strip")
    for s, sx in (("r", -1), ("l", 1)):
        b = k.on(f"tasset_{s}")
        for i, z in enumerate((-2.9, -0.95, 1.0)):
            box(m, b, -0.36 - 0.03 * (i % 2), 0.36 + 0.03 * (i % 2), -0.5, 3.9, z, z + 1.85, "strip")
    k.piece("s_robe")
    for part in ("skirt_f", "skirt_b"):
        box(m, k.on(part), -3.4, 3.4, -0.3, 5.3, -0.36, 0.36, "robe_low")
        box(m, k.on(part + "2"), -3.6, 3.6, 0, 6.4, -0.37, 0.37, "robe_hem")
    for s, sx in (("r", -1), ("l", 1)):
        b = k.on(f"tasset_{s}")
        box(m, b, -0.36, 0.36, -0.5, 5.9, -2.9, 2.9, "robe_low")
        q = k.sub(b, "2", (0, 5.7, 0), (0, 0, 2 * sx))
        box(m, q, -0.35, 0.35, 0, 5.2, -3.0, 3.0, "robe_hem")
    k.piece("s_court")                                                                       # vorn offen: der Schoß des Wamses, darüber der lange Rock mit Pelzkanten
    box(m, k.on("skirt_f"), -2.9, 2.9, -0.4, 2.7, -0.3, 0.3, "velvet_low")
    box(m, k.on("skirt_b"), -3.5, 3.5, -0.4, 5.3, -0.36, 0.36, "coat")
    b = k.on("skirt_b2")
    box(m, b, -3.65, 3.65, 0, 4.6, -0.38, 0.38, "coat_low")
    box(m, b, -3.75, 3.75, 4.2, 5.4, -0.5, 0.5, "fur")
    for s, sx in (("r", -1), ("l", 1)):
        b = k.on(f"tasset_{s}")
        box(m, b, -0.4, 0.4, -0.6, 5.9, -2.8, 2.9, "coat")
        box(m, b, -0.55, 0.55, -0.6, 5.9, -3.4, -2.4, "fur")
        q = k.sub(b, "2", (0, 5.7, 0), (0, 0, 2 * sx))
        box(m, q, -0.38, 0.38, 0, 4.2, -2.8, 3.0, "coat_low")
        box(m, q, -0.52, 0.52, 0, 4.4, -3.4, -2.4, "fur")
        box(m, q, -0.52, 0.52, 3.8, 5.0, -3.4, 3.1, "fur")

    k.piece("s_dark")
    for part in ("skirt_f", "skirt_b"):
        b = k.on(part)
        w = 1.7 if part == "skirt_f" else 3.2
        box(m, b, -w, w, 0, 5.3, -0.28, 0.28, "dark")
        box(m, k.on(part + "2"), -w + 0.1, w - 0.1, 0, 5.0, -0.29, 0.29, "dark_hem")
    mirror(lambda s, sx: box(m, k.on(f"tasset_{s}"), -0.33, 0.33, -0.4, 4.6, -1.9, 2.4, "dark_hem"))
    k.piece("s_apron")
    box(m, k.on("skirt_f"), -3.4, 3.4, -0.4, 5.3, -0.42, 0.2, "apron")
    box(m, k.on("skirt_f2"), -3.3, 3.3, 0, 2.9, -0.4, 0.18, "apron_low")
    k.piece("s_fur")
    for part in ("skirt_f", "skirt_b"):
        box(m, k.on(part), -3.4, 3.4, -0.5, 4.0, -0.5, 0.5, "fur")
    mirror(lambda s, sx: box(m, k.on(f"tasset_{s}"), -0.6, 0.6, -0.6, 3.7, -2.7, 2.7, "fur"))
    k.piece("s_plate")                                                                       # Beintaschen über kurzem Kettenschurz, vorn ein Streifen Stoff
    for part in ("skirt_f", "skirt_b"):
        box(m, k.on(part), -2.2, 2.2, 0, 5.3, -0.36, 0.36, "tabard")
        box(m, k.on(part + "2"), -2.25, 2.25, 0, 3.6, -0.37, 0.37, "tabard_low")
    for s, sx in (("r", -1), ("l", 1)):
        b = k.on(f"tasset_{s}")
        box(m, b, -0.4, 0.4, -0.5, 4.2, -2.7, 2.7, "mail_low")
        box(m, b, -0.75, 0.6, -0.6, 1.7, -2.5, 2.5, "tasset")
        box(m, b, -0.65, 0.5, 1.4, 3.3, -2.2, 2.2, "tasset")


# =============================================================================================
# Arme, Schultern, Hände
# =============================================================================================

def arms(k: Kit) -> None:
    m = k.m

    def both(name, fn):
        k.piece(name)
        mirror(fn)

    def sleeve(s, up: str, low: str, g: float = 0.0):
        m.cube(k.on(f"arm_{s}"), (-2, -1.6, -2), (4, 7, 4), up, inflate=-0.12 + g)
        m.cube(k.on(f"forearm_{s}"), (-2, -0.6, -2), (4, 6, 4), low, inflate=-0.26 + g)
        return f"{k.name}_arm_{s}", f"{k.name}_forearm_{s}"

    def quilted(s, sx):
        a, f = sleeve(s, "quilt", "quilt")
        box(m, f, -1.98, 1.98, 1.6, 4.9, -1.98, 1.98, "bracer")
        q = k.small(f)
        box(m, q, -2.08, 2.08, 2.0, 2.5, -2.08, 2.08, "strap")
        box(m, q, -2.08, 2.08, 3.9, 4.4, -2.08, 2.08, "strap")
    both("a_quilt", quilted)

    def mailed(s, sx):
        a, f = sleeve(s, "mail", "mail")
        box(m, f, -1.98, 1.98, 0.9, 4.8, -1.98, 1.98, "plain")
        box(m, f, -2.0, 2.0, -1.1, 0.7, -1.9, 2.3, "plain")
    both("a_mail", mailed)

    def shirted(s, sx):
        a, f = sleeve(s, "shirt_sleeve", "shirt_sleeve", 0.08)
        box(m, a, -2.12, 2.12, 2.8, 5.0, -2.12, 2.12, "shirt_sleeve")
        box(m, f, -1.96, 1.96, 1.2, 5.0, -1.96, 1.96, "bracer")
        q = k.small(f)
        for i in range(3):
            box(m, q, -2.06, 2.06, 1.6 + 1.2 * i, 1.9 + 1.2 * i, -2.06, 2.06, "lace")
    both("a_shirt", shirted)

    def plated(s, sx):
        a, f = sleeve(s, "mail", "mail")
        box(m, a, -2.02, 2.02, 2.4, 5.2, -2.02, 2.02, "vambrace")
        box(m, f, -2.05, 2.05, 0.9, 4.9, -2.05, 2.05, "vambrace")
        box(m, f, -2.15, 2.15, -1.1, 0.9, -2.0, 2.5, "couter")
        sbox(m, k.small(f), sx, 1.9, 2.6, -1.0, 1.0, -1.0, 1.4, "couter")
    both("a_plate", plated)

    def puffed(s, sx):
        a, f = sleeve(s, "slash_v", "slash_h", -0.05)
        box(m, a, -2.65, 2.65, -1.7, 1.5, -2.65, 2.65, "puff")
        box(m, a, -2.45, 2.45, 1.9, 4.9, -2.45, 2.45, "puff")
        box(m, a, -2.1, 2.1, 1.3, 2.1, -2.1, 2.1, "puff_band")
        box(m, f, -2.1, 2.1, -0.4, 0.4, -2.1, 2.1, "puff_band")
        box(m, f, -2.0, 2.0, 3.6, 5.1, -2.0, 2.0, "ruffle")
    both("a_puff", puffed)

    def robed(s, sx):
        m.cube(k.on(f"arm_{s}"), (-2, -1.6, -2), (4, 7, 4), "robe", inflate=0.04)
        f = k.on(f"forearm_{s}")
        box(m, f, -2.15, 2.15, -0.8, 2.4, -2.15, 2.3, "robe")
        box(m, f, -2.5, 2.5, 2.1, 4.9, -2.4, 3.1, "robe_cuff")
    both("a_robe", robed)

    def courtly(s, sx):                                                                      # der Gesandte: bauschige Ärmel, Pelz am Ellenbogen, weiße Manschetten
        a, f = sleeve(s, "velvet", "velvet", -0.04)
        box(m, a, -2.65, 2.65, -1.8, 1.9, -2.65, 2.65, "coat")
        box(m, a, -2.5, 2.5, 1.7, 3.4, -2.5, 2.5, "coat_low")
        box(m, a, -2.75, 2.75, 3.1, 4.3, -2.75, 2.75, "fur")
        box(m, f, -2.1, 2.1, 3.0, 3.8, -2.1, 2.1, "puff_band")
        box(m, f, -2.05, 2.05, 3.7, 5.2, -2.05, 2.05, "ruffle")
    both("a_court", courtly)

    def darkened(s, sx):
        a, f = sleeve(s, "dark", "dark", -0.1)
        q = k.small(f)
        for i in range(4):
            box(m, q, -1.92, 1.92, 0.6 + 1.15 * i, 1.35 + 1.15 * i, -1.92 - 0.03 * (i % 2), 1.92 + 0.03 * (i % 2), "dark_wrap")
    both("a_dark", darkened)

    def scaled(s, sx):
        a, f = sleeve(s, "jerkin", "jerkin")
        box(m, a, -2.1, 2.1, -1.2, 3.4, -2.1, 2.1, "scales")
        box(m, f, -2.1, 2.1, 0.8, 5.0, -2.1, 2.1, "bracer")
        q = k.small(f)
        for i in range(3):
            box(m, q, -0.45, 0.45, 1.2 + 1.2 * i, 1.9 + 1.2 * i, 2.0, 2.9 - 0.2 * i, "tooth")
    both("a_scale", scaled)

    def wraps(s, sx):                                                                        # der Berserker: Armreif und Wickel über bloßer Haut
        a = k.on(f"arm_{s}")
        box(m, a, -2.3, 2.3, 1.5, 2.3, -2.3, 2.3, "trim_plate")
        f = k.on(f"forearm_{s}")
        box(m, f, -2.12, 2.12, 1.9, 4.9, -2.12, 2.12, "bracer")
        box(m, f, -2.25, 2.25, 1.5, 2.2, -2.25, 2.25, "fur")
    both("a_wraps", wraps)

    # ---- Schultern
    def caps(s, sx):
        b = k.on(f"shoulder_{s}")
        sbox(m, b, sx, -1.7, 2.35, -2.25, -0.1, -2.45, 2.45, "plain")
        sbox(m, b, sx, -0.6, 2.55, -0.3, 1.5, -2.25, 2.25, "plain")
    both("p_cap", caps)

    def cloth_caps(s, sx):
        b = k.on(f"shoulder_{s}")
        sbox(m, b, sx, -1.6, 2.4, -2.1, 1.4, -2.4, 2.4, "surcoat_cap")
    both("p_cloth", cloth_caps)

    def plates(s, sx):
        b = k.on(f"shoulder_{s}")
        sbox(m, b, sx, -2.1, 2.7, -2.7, -0.4, -2.8, 2.8, "pauldron")
        sbox(m, b, sx, -1.0, 2.95, -0.6, 1.2, -2.6, 2.6, "pauldron")
        sbox(m, b, sx, -0.2, 2.7, 1.0, 2.7, -2.4, 2.4, "pauldron")
    both("p_plate", plates)

    def golden(s, sx):                                                                       # vergoldete Kanten und Rosetten auf den Schulterplatten (ab Feldhauptmann)
        b = k.on(f"shoulder_{s}")
        sbox(m, b, sx, -2.2, 2.85, -0.95, -0.35, -2.95, 2.95, "helm_gold")
        sbox(m, b, sx, -0.35, 2.85, 2.35, 2.95, -2.55, 2.55, "helm_gold")
        sbox(m, b, sx, -2.3, -1.5, -4.4, -2.5, -2.3, 2.3, "helm_gold")
        q = k.sub(b, "r", (3.0 * sx, 0.3, 0), (0, 0, 90 * sx))
        octa(m, q, -0.55, 0.05, 1.15, "helm_gold")
        octa(m, q, -0.95, -0.4, 0.55, "gem", False)
    both("p_gold", golden)

    k.piece("e_chain")                                                                       # Amtskette über dem Brustharnisch, in der Mitte ein Medaillon
    b = k.on("chest")
    for i, (x, y, r) in enumerate(((3.7, -6.6, 28), (3.0, -5.2, 38), (2.0, -4.0, 52), (0.9, -3.3, 72))):
        for sx in (-1, 1):
            q = k.sub(b, f"g{i}{'l' if sx > 0 else 'r'}", (x * sx, y, -3.35 - 0.05 * i), (0, 0, r * sx))
            box(m, q, -0.42, 0.42, -0.85, 0.85, -0.32, 0.32, "helm_gold")
    q = k.sub(b, "medaillon", (0, -2.5, -3.6), (90, 0, 0))
    octa(m, q, -0.2, 0.42, 1.35, "helm_gold")
    octa(m, q, 0.35, 0.75, 0.75, "gem", False)

    k.piece("p_left")                                                                        # nur links, dafür groß
    b = k.on("shoulder_l")
    box(m, b, -2.3, 3.0, -2.9, -0.5, -3.0, 3.0, "pauldron")
    box(m, b, -1.0, 3.3, -0.7, 1.3, -2.8, 2.8, "pauldron")
    box(m, b, -0.2, 3.0, 1.1, 3.0, -2.5, 2.5, "pauldron")
    box(m, k.small(b), -2.5, -1.7, -4.6, -2.6, -2.4, 2.4, "pauldron")

    k.piece("p_scale")                                                                       # Drachenhaut über der linken Schulter, mit Stacheln
    b = k.on("shoulder_l")
    box(m, b, -2.4, 3.0, -2.8, 0.2, -3.0, 3.0, "scales")
    box(m, b, -0.8, 3.3, 0.0, 2.8, -2.7, 2.7, "scales")
    f = k.small(b)
    for i, z in enumerate((-1.7, 0.1, 1.9)):
        q = k.sub(f, f"h{i}", (1.4, -2.6, z), (0, 0, 28))
        box(m, q, -0.5, 0.5, -1.4, 0.3, -0.5, 0.5, "tooth")
        box(m, q, -0.28, 0.28, -2.4, -1.3, -0.28, 0.28, "tooth")
    b = k.on("shoulder_r")
    box(m, b, -2.4, 1.6, -2.2, 1.2, -2.4, 2.4, "jerkin")

    k.piece("p_fur")                                                                         # Pelzkragen (Hauptleute im Norden, Leibgarde von Eisenmark)
    b = k.on("chest")
    box(m, b, -5.2, 5.2, -8.5, -6.2, -1.6, 3.5, "fur")
    box(m, b, -4.4, 4.4, -6.4, -4.6, 2.4, 3.7, "fur")
    mirror(lambda s, sx: (sbox(m, b, sx, 1.9, 5.2, -8.2, -5.9, -3.3, -1.4, "fur"), m.bone(f"{b}_t{s}", b, pivot=(4.8 * sx, -7.0, 0.6), rotation=(0, 0, -18 * sx)),
                          sbox(m, f"{b}_t{s}", sx, -0.8, 1.2, -1.1, 1.6, -2.1, 2.4, "fur")))

    k.piece("p_feather")                                                                     # Federkragen (Leibgarde von Rabenstein)
    b = k.on("chest")
    box(m, b, -5.0, 5.0, -8.6, -5.6, -3.1, 3.6, "feather")
    for s, sx in (("r", -1), ("l", 1)):
        for i, (z, r, ln) in enumerate(((-2.6, -12, 4.8), (-0.9, -4, 5.6), (0.9, 5, 5.8), (2.7, 14, 5.0))):
            q = k.sub(b, f"q{s}{i}", (4.2 * sx, -8.2, z), (r, 0, -58 * sx))
            box(m, q, -0.45, 0.45, 0, ln * 0.7, -0.95, 0.95, "feather_long")
            q = k.sub(q, "e", (0, ln * 0.66, 0), (0, 0, 24 * sx))
            box(m, q, -0.4, 0.4, 0, ln * 0.5, -0.8, 0.8, "feather_long")

    # ---- Hände
    def gloves(s, sx):
        m.cube(k.on(f"hand_{s}"), (-2, 0, -2), (4, 3, 4), "glove", inflate=-0.26)
    both("g_glove", gloves)

    def steel(s, sx):
        b = k.on(f"hand_{s}")
        m.cube(b, (-2, 0, -2), (4, 3, 4), "glove", inflate=-0.30)
        box(m, b, -1.85, 1.85, 0.1, 1.7, -1.85, 1.85, "gauntlet")
        box(m, b, -1.95, 1.95, -0.7, 0.3, -1.95, 1.95, "gauntlet_cuff")
    both("g_steel", steel)


# =============================================================================================
# Beine
# =============================================================================================

def legs(k: Kit) -> None:
    m = k.m

    def both(name, fn):
        k.piece(name)
        mirror(fn)

    def base(s, thigh: str, shin: str, g: float = 0.0):
        m.cube(k.on(f"thigh_{s}"), (-2, -0.6, -2), (4, 7, 4), thigh, inflate=-0.14 + g)
        m.cube(k.on(f"shin_{s}"), (-2, -0.6, -2), (4, 6, 4), shin, inflate=-0.26 + g)
        return f"{k.name}_thigh_{s}", f"{k.name}_shin_{s}", k.on(f"foot_{s}")

    def boot(f, mat: str = "boot", toe: float = 3.8):
        box(m, f, -1.8, 1.8, -0.8, 1.5, -1.9, 1.95, mat)
        box(m, f, -1.7, 1.7, 0.0, 1.5, -toe, -1.8, mat)

    def hose(s, sx):
        t, q, f = base(s, "hose", "boot")
        box(m, q, -2.0, 2.0, -0.9, 0.7, -2.0, 2.0, "boot_cuff")
        boot(f)
        e = k.small(q)
        box(m, e, -1.95, 1.95, 2.6, 3.1, -1.95, 1.95, "strap")
    both("l_hose", hose)

    def knees(s, sx):                                                                        # Hose mit Kniebuckeln und Schienen
        t, q, f = base(s, "hose", "boot")
        box(m, q, -1.95, 1.95, -1.3, 1.1, -2.4, 0.6, "knee")
        box(m, q, -1.7, 1.7, 1.2, 5.2, -2.35, -1.5, "greave")
        box(m, k.small(q), -1.98, 1.98, 3.4, 3.9, -1.98, 1.98, "strap")
        boot(f)
    both("l_knee", knees)

    def plates(s, sx):
        t, q, f = base(s, "mail", "boot")
        box(m, t, -2.05, 2.05, 1.2, 5.6, -2.3, 1.1, "cuisse")
        box(m, q, -2.0, 2.0, -1.4, 1.1, -2.45, 0.7, "knee")
        sbox(m, k.small(q), sx, 1.9, 2.5, -1.0, 0.9, -1.3, 0.8, "knee")
        box(m, q, -1.95, 1.95, 1.2, 5.3, -2.05, 1.95, "greave")
        box(m, f, -1.85, 1.85, -0.8, 1.5, -1.95, 2.0, "sabaton")
        box(m, f, -1.75, 1.75, 0.0, 1.5, -3.6, -1.8, "sabaton")
        box(m, f, -1.3, 1.3, 0.55, 1.48, -4.5, -3.4, "sabaton")
    both("l_plate", plates)

    def puffs(s, sx):                                                                        # Pluderhose, gestreifte Strümpfe, Kuhmaulschuhe
        t, q, f = base(s, "slash_v", "hose_b" if sx > 0 else "hose_a")
        box(m, t, -2.75, 2.75, -0.2, 2.5, -2.75, 2.75, "puff")
        box(m, t, -2.55, 2.55, 2.8, 5.4, -2.55, 2.55, "puff")
        box(m, t, -2.2, 2.2, 2.3, 3.0, -2.2, 2.2, "puff_band")
        box(m, q, -2.0, 2.0, 0.6, 1.4, -2.0, 2.0, "sash")
        box(m, k.small(q), 1.6 * sx - 0.7, 1.6 * sx + 0.7, 0.7, 2.9, -2.35, -1.8, "sash")
        box(m, f, -1.75, 1.75, -0.4, 1.5, -1.8, 1.9, "boot")
        box(m, f, -2.1, 2.1, 0.4, 1.5, -3.7, -1.5, "boot")
    both("l_puff", puffs)

    def furs(s, sx):
        t, q, f = base(s, "trousers", "trousers", 0.1)
        box(m, q, -2.2, 2.2, 1.2, 5.4, -2.2, 2.2, "fur_boot")
        e = k.small(q)
        for i, r in enumerate((16, -16)):
            n = k.sub(e, f"x{i}", (0, 3.2, 0), (0, 0, r))
            box(m, n, -2.42, 2.42, -0.28, 0.28, -2.34 - 0.03 * i, 2.34 + 0.03 * i, "strap")
        boot(f, toe=3.9)
    both("l_fur", furs)

    def darks(s, sx):
        t, q, f = base(s, "dark", "dark_boot", -0.06)
        e = k.small(q)
        for y in (0.6, 2.2, 3.8):
            box(m, e, -1.86, 1.86, y, y + 0.55, -1.86, 1.86, "dark_wrap")
        box(m, f, -1.65, 1.65, -0.8, 1.5, -1.8, 1.8, "dark_boot")
        box(m, f, -1.5, 1.5, 0.2, 1.5, -3.6, -1.7, "dark_boot")
    both("l_dark", darks)

    def shoes(s, sx):                                                                        # unter der Robe
        t, q, f = base(s, "robe_low", "hose", -0.05)
        box(m, f, -1.65, 1.65, -0.6, 1.5, -1.8, 1.8, "boot")
        box(m, f, -1.5, 1.5, 0.3, 1.5, -3.7, -1.7, "boot")
    both("l_robe", shoes)


# =============================================================================================
# Helme und Kopfbedeckungen
# =============================================================================================

def _coif(m: Model, b: str, chin: bool = True):
    """Die Kettenhaube unter dem Helm: Hinterkopf, Wangen, Kinn, Kragen."""
    box(m, b, -3.65, 3.65, -6.2, 0.9, 2.2, 3.7, "mail")
    mirror(lambda s, sx: sbox(m, b, sx, 2.95, 4.02, -6.2, 0.8, -2.9, 2.8, "mail"))
    if chin:
        box(m, b, -3.3, 3.3, -0.95, 1.1, -3.65, -2.4, "mail")
    box(m, b, -4.2, 4.2, 0.4, 1.9, -3.3, 3.5, "mail")


def helmets(k: Kit) -> None:
    m = k.m

    # ---- Eisenhut
    k.piece("h_kettle")
    b = k.on("head")
    _coif(m, b)
    box(m, b, -3.85, 3.85, -8.3, -5.5, -3.85, 3.85, "helm")
    box(m, b, -3.1, 3.1, -9.1, -8.2, -3.1, 3.1, "helm")
    box(m, b, -0.35, 0.35, -9.4, -8.2, -3.3, 3.3, "helm_ridge")
    box(m, b, -4.3, 4.3, -5.9, -5.35, -4.3, 4.3, "helm_edge")
    for n, piv, r in (("f", (0, -5.6, -4.2), (-24, 0, 0)), ("b", (0, -5.6, 4.2), (24, 0, 0))):
        q = k.sub(b, n, piv, r)
        box(m, q, -5.0, 5.0, -0.25, 0.25, *((-1.7, 0.2) if n == "f" else (-0.2, 1.7)), "helm_edge")
    for s, sx in (("r", -1), ("l", 1)):
        q = k.sub(b, s, (4.2 * sx, -5.6, 0), (0, 0, 24 * sx))
        sbox(m, q, sx, -0.2, 1.7, -0.24, 0.24, -5.0, 5.0, "helm_edge")

    # ---- Nasalhelm
    k.piece("h_nasal")
    b = k.on("head")
    _coif(m, b)
    box(m, b, -3.85, 3.85, -7.5, -5.0, -3.85, 3.85, "helm")
    box(m, b, -3.25, 3.25, -8.6, -7.4, -3.25, 3.25, "helm")
    box(m, b, -2.3, 2.3, -9.5, -8.5, -2.3, 2.3, "helm")
    box(m, b, -1.2, 1.2, -10.2, -9.4, -1.2, 1.2, "helm")
    box(m, b, -3.98, 3.98, -5.5, -4.8, -3.98, 3.98, "helm_band")
    box(m, b, -0.45, 0.45, -5.1, -2.6, -4.4, -3.6, "helm_band")
    box(m, b, -0.32, 0.32, -9.8, -5.2, -4.05, -3.0, "helm_ridge")

    # ---- Schaller mit langem Nacken und Kinnreff
    k.piece("h_sallet")
    b = k.on("head")
    box(m, b, -3.9, 3.9, -8.4, -4.4, -3.9, 3.9, "helm")
    box(m, b, -3.1, 3.1, -9.2, -8.3, -3.0, 3.2, "helm")
    box(m, b, -0.32, 0.32, -9.55, -8.3, -3.2, 3.6, "helm_ridge")
    mirror(lambda s, sx: sbox(m, b, sx, 3.1, 3.92, -4.6, -2.2, -2.4, 3.9, "helm"))
    q = k.sub(b, "neck", (0, -4.6, 3.4), (30, 0, 0))
    box(m, q, -3.8, 3.8, 0, 4.0, -0.4, 0.4, "helm")
    box(m, q, -3.5, 3.5, 3.6, 4.6, -0.3, 0.5, "helm_edge")
    q = k.sub(b, "visor", (0, -5.8, -2.4), (6, 0, 0))
    box(m, q, -4.05, 4.05, -1.6, 0.9, -1.95, 1.6, "visor")
    b = k.on("neck")                                                                         # das Kinnreff sitzt am Hals
    box(m, b, -3.1, 3.1, -3.1, 0.6, -3.9, -1.9, "bevor")
    box(m, b, -3.4, 3.4, -0.4, 1.4, -3.3, 2.6, "bevor")

    # ---- Morion mit hohem Kamm und spitz hochgezogener Krempe
    k.piece("h_morion")
    b = k.on("head")
    box(m, b, -3.8, 3.8, -8.6, -5.5, -3.8, 3.8, "helm")
    box(m, b, -3.0, 3.0, -9.6, -8.5, -3.0, 3.0, "helm")
    for i, (z, y) in enumerate(((-4.0, -9.7), (-2.6, -11.5), (-1.0, -12.4), (0.6, -12.4), (2.2, -11.5), (3.6, -9.7))):
        box(m, b, -0.30 - 0.01 * (i % 2), 0.30 + 0.01 * (i % 2), y, -8.4, z - 0.85, z + 0.9, "helm_ridge")
        box(m, b, -0.42, 0.42, y - 0.25, y + 0.35, z - 0.8, z + 0.85, "helm_band")
    box(m, b, -4.6, 4.6, -5.9, -5.3, -3.6, 3.6, "helm_edge")
    for n, d in (("f", -1), ("b", 1)):
        q = k.sub(b, n, (0, -5.6, 3.4 * d), (28 * d, 0, 0))
        box(m, q, -3.9, 3.9, -0.27, 0.27, *sorted((-0.2 * d, 2.0 * d)), "helm_edge")
        box(m, q, -2.0, 2.0, -0.26, 0.26, *sorted((1.8 * d, 3.2 * d)), "helm_edge")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.0, 3.7, -5.4, -0.9, -1.8, 0.9, "strap"),))
    box(m, b, -3.6, 3.6, -5.4, -1.8, 2.6, 3.7, "helm")

    # ---- Hundsgugel der Ritter: geschlossen, spitzes Visier
    k.piece("h_hound")
    b = k.on("head")
    box(m, b, -3.9, 3.9, -8.4, 0.2, -3.4, 3.9, "helm")
    box(m, b, -3.1, 3.1, -9.3, -8.3, -2.8, 3.2, "helm")
    box(m, b, -2.1, 2.1, -10.0, -9.2, -1.6, 2.4, "helm")
    box(m, b, -4.3, 4.3, 0.0, 1.8, -3.5, 3.9, "mail")
    q = k.sub(b, "visor", (0, -4.0, -3.2), (4, 0, 0))
    box(m, q, -3.95, 3.95, -2.9, 3.9, -0.9, 0.5, "visor_eyes")
    box(m, q, -2.9, 2.9, -0.9, 3.3, -2.3, -0.7, "visor")
    box(m, q, -1.9, 1.9, -0.2, 2.9, -3.6, -2.1, "visor_holes")
    box(m, q, -0.95, 0.95, 0.6, 2.4, -4.6, -3.4, "visor")
    mirror(lambda s, sx: (m.bone(f"{b}_p{s}", b, pivot=(3.95 * sx, -5.2, -1.6), rotation=(0, 0, 90 * sx)), octa(m, f"{b}_p{s}", -0.45, 0.1, 0.85, "helm_band")))

    # ---- offener Helm der Hauptleute, vergoldete Kante, hochgeklapptes Visier
    k.piece("h_captain")
    b = k.on("head")
    box(m, b, -3.9, 3.9, -8.4, -5.0, -3.4, 3.95, "helm")
    box(m, b, -3.1, 3.1, -9.2, -8.3, -2.6, 3.2, "helm")
    box(m, b, -3.85, 3.85, -5.2, 0.7, 2.8, 4.0, "helm")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.05, 3.95, -5.2, 0.5, -2.8, 3.4, "helm"), sbox(m, b, sx, 2.5, 3.6, -3.0, 0.5, -3.9, -2.4, "helm_gold")))
    box(m, b, -3.98, 3.98, -5.6, -4.9, -3.75, 0.0, "helm_gold")
    q = k.sub(b, "visor", (0, -5.6, 0.4), (-34, 0, 0))                                         # das Visier, über die Stirn geschoben
    mirror(lambda s, sx: sbox(m, q, sx, 3.75, 4.15, -2.0, 0.6, -4.2, 0.7, "visor"))
    box(m, q, -4.05, 4.05, -2.6, 0.2, -4.75, -4.05, "visor")
    box(m, q, -2.9, 2.9, -2.3, 0.0, -5.5, -4.6, "visor_holes")
    box(m, q, -1.4, 1.4, -1.9, -0.4, -6.3, -5.4, "visor_holes")
    box(m, q, -3.6, 3.6, -3.1, -2.5, -4.6, -4.1, "helm_gold")
    box(m, b, -4.2, 4.2, 0.4, 1.7, -3.3, 3.9, "helm_gold")

    # ---- Prunkhelm der Feldherren: goldenes Stirnband mit Stein, Kamm vom Scheitel bis in den Nacken, Wangenklappen; das Gesicht bleibt frei
    k.piece("h_marshal")
    b = k.on("head")
    box(m, b, -3.95, 3.95, -8.5, -5.0, -3.5, 3.95, "helm")
    box(m, b, -3.2, 3.2, -9.4, -8.4, -2.8, 3.3, "helm")
    box(m, b, -3.9, 3.9, -5.2, 0.9, 2.8, 4.05, "helm")
    box(m, b, -4.12, 4.12, -5.9, -4.9, -4.02, 4.16, "helm_gold")
    box(m, b, -1.7, 1.7, -6.7, -5.6, -4.10, -3.3, "helm_gold")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.05, 4.0, -5.2, 0.4, -2.4, 3.4, "helm"),
                          m.bone(f"{b}_w{s}", b, pivot=(3.55 * sx, -4.6, -2.7), rotation=(0, -8 * sx, 5 * sx)),
                          sbox(m, f"{b}_w{s}", sx, -0.75, 0.45, 0.0, 4.4, -1.1, 0.8, "helm_gold"), sbox(m, f"{b}_w{s}", sx, -0.95, 0.3, 4.2, 5.4, -1.0, 0.3, "helm_gold")))
    q = k.sub(b, "stein", (0, -5.75, -4.0), (90, 0, 0))
    octa(m, q, -0.1, 0.45, 0.95, "helm_gold")
    octa(m, q, 0.4, 0.8, 0.55, "gem", False)
    for z, y in ((-3.1, -9.1), (-1.8, -10.3), (-0.4, -10.8), (1.0, -10.8), (2.4, -10.2), (3.7, -8.6)):
        box(m, b, -0.36, 0.36, y, -8.3, z - 0.75, z + 0.8, "helm_gold")
    box(m, b, -4.2, 4.2, 0.6, 1.9, -3.2, 3.9, "helm_gold")

    # ---- Barett des Doppelsöldners
    k.piece("h_beret")
    b = k.on("head", pivot=(0, -7.2, 0), rotation=(-8, 0, 11))
    box(m, b, -3.75, 3.75, -0.5, 0.8, -3.7, 3.7, "beret_band")
    box(m, b, -4.9, 4.9, -1.7, -0.3, -5.0, 5.0, "beret")
    box(m, b, -5.6, 5.6, -1.55, -0.45, -3.7, 3.7, "beret")
    box(m, b, -4.3, 4.3, -2.6, -1.5, -4.1, 4.1, "beret")
    box(m, b, -3.0, 3.0, -3.1, -2.4, -3.0, 3.0, "beret")
    for x, z, w, d in ((-6.1, -1.6, 1.0, 1.9), (-6.2, 1.4, 1.1, 1.8), (-2.2, -5.7, 1.8, 0.9), (1.6, -5.6, 1.8, 0.9), (5.9, 0.2, 0.9, 1.9)):       # Bäusche am Rand
        box(m, b, x - w * 0.5 if abs(x) > 4 else x - w, x + w * 0.5 if abs(x) > 4 else x + w, -1.45, -0.25, z - d if abs(x) > 4 else z - d * 0.5, z + d if abs(x) > 4 else z + d * 0.5, "beret_slash")

    # ---- Sendelbinde des Gesandten: ein dicker Wulst rings um den Kopf, das Tuch fällt nach links, das Band hängt über die rechte Schulter
    k.piece("h_chaperon")
    b = k.on("head", pivot=(0, -7.3, 0), rotation=(-6, 0, 5))
    box(m, b, -3.7, 3.7, -1.9, 0.3, -3.7, 3.7, "beret")
    for i in range(8):
        a = 45.0 * i
        q = k.sub(b, f"w{i}", (0, -0.75, 0), (0, a, 0))
        box(m, q, -2.15, 2.15, -0.95 - 0.06 * (i % 2), 0.95 + 0.06 * (i % 2), -5.35 - 0.1 * (i % 2), -3.75, "roll")
    q = k.sub(b, "tuch", (2.4, -1.6, -0.3), (0, 0, -10))
    box(m, q, -3.6, 2.6, -1.3, 0.5, -3.2, 3.2, "beret")
    box(m, q, -2.4, 1.6, -2.1, -1.0, -2.5, 2.5, "beret")
    p = k.sub(q, "2", (2.3, -0.5, 0), (0, 0, 58))
    box(m, p, -0.3, 3.4, -0.7, 0.8, -2.7, 2.7, "beret")
    box(m, p, 2.9, 4.5, -0.5, 0.6, -2.2, 2.2, "beret")
    p = k.on("head", "_band1", pivot=(-4.75, -7.2, 1.5))
    box(m, p, -0.35, 0.35, -0.3, 5.0, -1.15, 1.15, "roll")
    p = k.sub(p, "2", (0, 4.8, 0))
    box(m, p, -0.32, 0.32, 0, 4.9, -1.1, 1.1, "band_end")
    q = k.sub(b, "nadel", (1.9, -0.8, -5.45), (90, 0, 0))
    octa(m, q, -0.1, 0.45, 0.95, "trim_plate")
    octa(m, q, 0.4, 0.8, 0.5, "gem", False)

    # ---- Wolfshaube des Berserkers
    k.piece("h_wolf")
    b = k.on("head", pivot=(0, -7.4, 0.2), rotation=(-6, 0, 0))
    box(m, b, -4.0, 4.0, -1.7, 1.6, -3.6, 4.2, "fur")
    box(m, b, -3.0, 3.0, -2.6, -1.4, -3.4, 3.0, "beast_head")
    box(m, b, -1.7, 1.7, -1.9, 0.2, -6.0, -3.0, "beast_snout")
    box(m, b, -0.9, 0.9, -2.2, -1.3, -6.4, -5.5, "beast_nose")
    box(m, b, -1.5, 1.5, 0.1, 0.9, -5.8, -3.4, "fangs")
    mirror(lambda s, sx: (
        m.bone(f"{b}_e{s}", b, pivot=(2.4 * sx, -2.2, 0.2), rotation=(-12, 0, 18 * sx)), box(m, f"{b}_e{s}", -1.0, 1.0, -1.7, 0.4, -0.4, 0.4, "beast_ear"),
        box(m, f"{b}_e{s}", -0.5, 0.5, -2.6, -1.5, -0.3, 0.3, "beast_ear"),
        sbox(m, b, sx, 3.1, 4.2, 1.2, 6.4, -1.6, 3.6, "fur"),
    ))
    box(m, b, -3.9, 3.9, 1.0, 7.0, 2.6, 4.4, "fur")

    # ---- Kapuzen: für Schützen (Stoff), Meuchler (mit Maske), Magier (Goldsaum und Stirnreif)
    def hood(name: str, cloth: str, edge: str, tip: float = 1.0):
        k.piece(name)
        b = k.on("head")
        box(m, b, -3.85, 3.85, -8.4, -6.9, -3.6, 4.0, cloth)
        box(m, b, -3.0, 3.0, -9.0, -8.2, -2.4, 3.6, cloth)
        mirror(lambda s, sx: (sbox(m, b, sx, 3.15, 4.05, -7.6, 0.7, -3.4, 4.0, cloth), sbox(m, b, sx, 2.7, 3.9, -7.4, -5.4, -4.3, -3.2, edge), sbox(m, b, sx, 3.0, 4.1, -5.6, 0.4, -4.1, -3.1, edge)))
        box(m, b, -3.9, 3.9, -7.6, 0.8, 3.1, 4.3, cloth)
        box(m, b, -3.4, 3.4, -8.1, -6.9, -4.5, -3.3, edge)
        q = k.sub(b, "tip", (0, -7.6, 3.8), (-28, 0, 0))
        box(m, q, -2.2, 2.2, -1.0, 2.6, -0.6, 1.4, cloth)
        box(m, q, -1.2, 1.2, 0.4, 3.6 * tip, 0.8, 2.2, cloth)
        c = k.on("chest")
        box(m, c, -4.6, 4.6, -7.9, -5.9, -2.95, 3.0, cloth)
        return b

    hood("h_hood", "hood", "hood_edge")
    b = hood("h_mask", "dark_hood", "dark_hood")
    box(m, b, -3.3, 3.3, -3.9, -0.4, -4.0, -3.1, "mask")
    box(m, b, -2.0, 2.0, -3.4, -1.0, -4.35, -3.8, "mask")
    b = hood("h_mage", "robe", "robe_front", 1.5)
    box(m, b, -3.95, 3.95, -6.5, -5.7, -4.05, -3.4, "trim_plate")
    q = k.sub(b, "stone", (0, -6.2, -4.1), (0, 0, 45))
    box(m, q, -0.72, 0.72, -0.72, 0.72, -0.5, 0.3, "gem")

    # ---- Heiler: Leinenhaube
    k.piece("h_coif")
    b = k.on("head")
    box(m, b, -3.75, 3.75, -8.1, -5.4, -3.7, 3.9, "linen_cap")
    box(m, b, -3.0, 3.0, -8.6, -8.0, -2.8, 3.1, "linen_cap")
    mirror(lambda s, sx: sbox(m, b, sx, 3.05, 3.85, -5.6, -0.4, -2.2, 3.9, "linen_cap"))
    box(m, b, -3.7, 3.7, -5.6, 0.4, 2.8, 4.0, "linen_cap")
    box(m, b, -3.85, 3.85, -6.4, -5.5, -3.95, 0.0, "cap_band")

    # ---- Trommler: zweifarbige Kappe mit Feder
    k.piece("h_drum")
    b = k.on("head", pivot=(0, -7.0, 0), rotation=(-4, 0, -7))
    box(m, b, -3.85, 3.85, -0.7, 0.9, -3.85, 3.85, "cap_band")
    box(m, b, -4.2, 4.2, -2.0, -0.5, -4.1, 4.1, "cap_half")
    box(m, b, -3.2, 3.2, -2.9, -1.8, -3.0, 3.2, "cap_half")

    # ---- Drachenjäger: Lederhaube mit Schuppen und Hörnern, Schutzbrille
    k.piece("h_dragon")
    b = k.on("head")
    box(m, b, -3.85, 3.85, -8.3, -5.4, -3.8, 3.9, "jerkin")
    box(m, b, -2.9, 2.9, -9.0, -8.2, -3.0, 3.2, "scales")
    mirror(lambda s, sx: sbox(m, b, sx, 3.05, 3.9, -5.6, -0.8, -1.9, 3.9, "jerkin"))
    box(m, b, -3.8, 3.8, -5.6, 1.0, 2.8, 4.0, "scales")
    box(m, b, -3.95, 3.95, -6.6, -5.4, -4.05, 0.0, "strap")
    mirror(lambda s, sx: (m.bone(f"{b}_g{s}", b, pivot=(1.75 * sx, -6.0, -4.0), rotation=(90, 0, 0)), octa(m, f"{b}_g{s}", 0.0, 0.7, 1.25, "buckle"), octa(m, f"{b}_g{s}", 0.5, 0.85, 0.85, "goggle", False)))
    for s, sx in (("r", -1), ("l", 1)):
        prev, ln = b, 2.7
        for i, (rx, rz, r) in enumerate(((-46, 34, 1.12), (-18, -10, 0.92), (-16, -12, 0.68), (-10, -10, 0.42), (-6, -8, 0.22))):
            q = f"{b}_h{s}{i}"
            m.bone(q, prev, pivot=(3.0 * sx, -7.7, 0.4) if i == 0 else (0, -ln + 0.15, 0), rotation=(rx, 0, rz * sx))
            octa(m, q, -ln, 0.1, r, "horn", False)
            prev = q

    # ---- Leibgarden: jede in der Art ihres Hauses
    k.piece("h_tower")                                                                       # Eisenmark: ein Helm wie ein Wehrturm
    b = k.on("head")
    box(m, b, -3.95, 3.95, -8.2, 0.3, -3.95, 3.95, "helm")
    box(m, b, -4.25, 4.25, -9.4, -7.8, -4.25, 4.25, "helm_band")
    for i, (x, z) in enumerate([(x, z) for x in (-3.5, 0.0, 3.5) for z in (-3.5, 0.0, 3.5) if x or z]):
        box(m, b, x - 0.78, x + 0.78, -10.6, -9.2, z - 0.78, z + 0.78, "helm_edge")
    box(m, b, -4.1, 4.1, -5.3, -4.2, -4.15, -3.4, "slit")
    for i in range(5):                                                                       # darunter ein Fallgitter
        box(m, b, -3.35 + 1.5 * i, -2.65 + 1.5 * i, -4.1, 0.1, -4.45, -3.8, "helm_edge")
    box(m, b, -3.6, 3.6, -2.4, -1.8, -4.35, -3.8, "helm_edge")
    box(m, b, -4.2, 4.2, 0.1, 1.5, -3.8, 3.9, "mail")
    k.piece("h_raven")                                                                       # Rabenstein: ein Rabenschnabel als Visier
    b = k.on("head")
    box(m, b, -3.85, 3.85, -8.3, 0.3, -3.3, 3.9, "helm")
    box(m, b, -3.0, 3.0, -9.1, -8.2, -2.6, 3.1, "helm")
    box(m, b, -3.9, 3.9, -6.6, -3.7, -4.1, -3.0, "visor_eyes")
    q = k.sub(b, "beak", (0, -4.0, -3.6), (16, 0, 0))
    box(m, q, -2.1, 2.1, -1.4, 1.9, -2.4, 0.4, "beak")
    box(m, q, -1.4, 1.4, -1.1, 1.7, -4.4, -2.2, "beak")
    box(m, q, -0.7, 0.7, -0.6, 1.8, -6.2, -4.2, "beak")
    box(m, q, -0.3, 0.3, 0.6, 2.4, -6.9, -5.9, "beak")
    box(m, b, -4.2, 4.2, 0.1, 1.5, -3.4, 3.8, "mail")
    for i, (r, ln) in enumerate(((-14, 5.0), (-36, 5.6), (-60, 5.8), (-84, 5.0))):
        q = k.sub(b, f"q{i}", (0, -8.6 + 0.3 * i, -0.6 + 1.1 * i), (r, 0, 0))
        box(m, q, -0.5, 0.5, -ln, 0.3, -0.9, 0.9, "feather_long")
    k.piece("h_sun")                                                                         # Dornfels: goldenes Visiergesicht, ein Strahlenkamm von vorn nach hinten
    b = k.on("head")
    box(m, b, -3.9, 3.9, -8.3, 0.3, -3.3, 3.9, "helm")
    box(m, b, -3.1, 3.1, -9.1, -8.2, -2.7, 3.2, "helm_gold")
    box(m, b, -3.95, 3.95, -7.0, 0.5, -4.25, -3.0, "sun_face")
    box(m, b, -0.55, 0.55, -4.4, -2.0, -4.8, -4.0, "helm_gold")
    box(m, b, -4.2, 4.2, 0.1, 1.5, -3.6, 3.9, "helm_gold")
    for i, (r, ln) in enumerate(((52, 3.0), (30, 4.0), (8, 4.6), (-14, 4.6), (-36, 4.2), (-58, 3.4))):
        q = k.sub(b, f"r{i}", (0, -7.4, 0.2), (r, 0, 0))
        box(m, q, -0.34, 0.34, -ln * 0.6 - 1.6, 0.0, -0.72, 0.72, "ray")
        box(m, q, -0.26, 0.26, -ln - 1.4, -ln * 0.5 - 1.6, -0.40, 0.40, "ray")
    k.piece("h_swan")                                                                        # Silberau: Schwingen an den Schläfen
    b = k.on("head")
    box(m, b, -3.85, 3.85, -8.4, -4.8, -3.5, 3.9, "helm")
    box(m, b, -3.0, 3.0, -9.2, -8.3, -2.7, 3.2, "helm")
    box(m, b, -0.35, 0.35, -9.7, -8.2, -3.4, 3.8, "helm_gold")
    box(m, b, -3.8, 3.8, -5.0, 0.6, 2.8, 4.0, "helm")
    mirror(lambda s, sx: (sbox(m, b, sx, 3.0, 3.9, -5.0, 0.4, -3.4, 3.4, "helm"), sbox(m, b, sx, 1.9, 3.5, -3.4, 0.4, -3.95, -2.9, "helm")))
    box(m, b, -3.95, 3.95, -5.7, -4.9, -4.05, 0.0, "helm_gold")
    box(m, b, -0.42, 0.42, -5.2, -2.9, -4.45, -3.5, "helm_gold")
    for s, sx in (("r", -1), ("l", 1)):
        for i, (r, ln) in enumerate(((-18, 6.4), (-34, 6.0), (-52, 5.2), (-72, 4.2))):
            q = k.sub(b, f"w{s}{i}", (4.1 * sx, -5.4 + 0.5 * i, 0.2 + 0.7 * i), (r, 0, 13 * sx))
            box(m, q, -0.32, 0.32, -ln * 0.75, 0.4, -0.85, 0.85, "swan_feather")
            box(m, q, -0.24, 0.24, -ln, -ln * 0.7, -0.5, 0.5, "swan_feather")
    k.piece("h_guard")                                                                       # die anderen Häuser: geschlossener Helm mit Stirnschild in den Farben
    b = k.on("head")
    box(m, b, -3.9, 3.9, -8.4, 0.3, -3.3, 3.9, "helm")
    box(m, b, -3.1, 3.1, -9.2, -8.3, -2.6, 3.2, "helm")
    box(m, b, -3.95, 3.95, -6.0, 0.4, -4.05, -3.0, "visor_eyes")
    box(m, b, -2.2, 2.2, -3.0, 0.5, -4.7, -3.9, "visor_holes")
    box(m, b, -4.2, 4.2, 0.1, 1.5, -3.5, 3.9, "helm_gold")
    q = k.sub(b, "plate", (0, -7.0, -3.6), (-10, 0, 0))
    box(m, q, -2.4, 2.4, -2.6, 1.0, -0.5, 0.5, "front_plate")
    box(m, q, -1.4, 1.4, -3.8, -2.4, -0.45, 0.45, "front_plate")

    # ---- Federn, die zu mehreren Helmen passen
    k.piece("x_plume")                                                                       # ein hoher Busch, nach hinten fallend
    b = k.on("head", pivot=(0, -8.9, 1.4), rotation=(-16, 0, 0))
    box(m, b, -0.5, 0.5, -1.6, 0.4, -0.7, 0.7, "trim_plate")
    for i, (r, ln, w) in enumerate(((0, 4.4, 1.6), (24, 5.6, 1.8), (50, 6.2, 1.9), (78, 6.0, 1.8), (104, 4.8, 1.5))):
        q = k.sub(b, f"p{i}", ((0.12 if i % 2 else -0.12), -1.4 + 0.16 * i, 0.1 + 0.12 * i), (-r, 0, 0))
        box(m, q, -0.6, 0.6, -ln * 0.75, 0.2, -w * 0.5, w * 0.5, "plume" if i % 2 else "plume_b")
        box(m, q, -0.42, 0.42, -ln, -ln * 0.7, -w * 0.34, w * 0.34, "plume" if i % 2 else "plume_b")
    k.piece("x_crest")                                                                       # Rosshaarkamm der Feldherren: steht hoch auf dem Helm und fällt weit in den Nacken
    b = k.on("head", pivot=(0, -9.6, 0), rotation=(0, 0, 0))
    for i, (z, y, r, ln) in enumerate(((-2.9, 0.1, 24, 3.3), (-1.9, -0.6, 15, 3.8), (-0.8, -1.0, 6, 4.1), (0.4, -1.1, -4, 4.2), (1.6, -0.8, -14, 4.1), (2.7, -0.1, -27, 3.9), (3.6, 1.1, -44, 3.7), (4.1, 2.6, -66, 3.4))):
        q = k.sub(b, f"p{i}", (0.06 if i % 2 else -0.06, y, z), (r, 0, 0))
        box(m, q, -0.72, 0.72, -ln * 0.74, 0.6, -0.95, 0.95, "plume" if i // 2 % 2 else "plume_b")
        box(m, q, -0.52, 0.52, -ln, -ln * 0.66, -0.85, 0.85, "plume" if i // 2 % 2 else "plume_b")
    q = k.sub(b, "schweif", (0, 3.4, 4.3), (12, 0, 0))
    box(m, q, -0.8, 0.8, -0.6, 4.6, -0.7, 0.8, "plume")
    box(m, q, -0.55, 0.55, 4.3, 7.0, -0.5, 0.6, "plume_b")
    k.piece("x_feathers")                                                                    # drei lange Federn am Barett
    b = k.on("head", pivot=(3.6, -8.6, -2.6), rotation=(-6, 0, 16))
    octa(m, b, -0.6, 0.5, 0.75, "trim_plate", False)
    for i, (rz, r, ln) in enumerate(((-10, 14, 9.0), (8, 34, 10.4), (24, 54, 9.6))):
        prev = b
        for j, (t, w, turn) in enumerate(((0.34, 1.05, 0), (0.34, 1.15, -30), (0.32, 0.8, -36))):
            q = f"{b}_p{i}{j}"
            m.bone(q, prev, pivot=(0, -0.3, 0) if j == 0 else (0, -ln * 0.34 + 0.15, 0), rotation=(-r, 0, rz) if j == 0 else (turn, 0, 0))
            box(m, q, -w * 0.72, w * 0.72, -ln * t, 0.15, -0.24 + 0.02 * j, 0.24 - 0.02 * j, "plume" if i % 2 else "plume_b")
            if j == 2:
                box(m, q, -0.4, 0.4, -ln * t - 0.9, -ln * t + 0.1, -0.18, 0.18, "plume" if i % 2 else "plume_b")
            prev = q
    k.piece("x_feather")                                                                     # eine einzelne Feder (Kapuze, Kappe)
    b = k.on("head", pivot=(3.5, -7.6, -0.6), rotation=(-44, 0, 12))
    box(m, b, -0.2, 0.2, -4.2, 0.3, -0.62, 0.62, "plume_b")
    box(m, b, -0.17, 0.17, -5.8, -4.0, -0.38, 0.38, "plume_b")


# =============================================================================================
# Umhang und Gepäck
# =============================================================================================

def packs(k: Kit) -> None:
    m = k.m
    k.piece("c_cape")
    lords.cape(m, "c_cape", y=-6.0, z=2.95, half=4.7, thick=0.62)
    k.pieces["c_cape"].append("c_cape1")
    k.piece("c_half")                                                                        # ein kurzer Umhang über der linken Schulter
    b = k.on("chest", pivot=(1.4, -6.6, 2.9), rotation=(7, 0, -4))
    box(m, b, -3.0, 3.4, 0, 6.4, 0, 0.6, "half_cape")
    q = k.sub(b, "2", (0, 6.2, 0), (3, 0, 0))
    box(m, q, -2.8, 3.3, 0, 5.2, 0.02, 0.58, "half_cape_low")

    k.piece("k_quiver")
    b = k.on("chest", pivot=(-1.6, -3.6, 3.5), rotation=(0, 0, 28))
    box(m, b, -1.35, 1.35, -3.6, 4.4, -0.9, 1.1, "quiver")
    box(m, b, -1.5, 1.5, -3.9, -3.0, -1.05, 1.25, "buckle")
    f = k.small(b)
    for i, (x, z, h) in enumerate(((-0.8, -0.3, 2.6), (-0.1, 0.6, 3.1), (0.7, -0.2, 2.8), (0.3, 0.2, 2.2))):
        box(m, f, x - 0.12, x + 0.12, -3.9 - h, -3.4, z - 0.12, z + 0.12, "arrow_shaft")
        box(m, f, x - 0.42, x + 0.42, -3.9 - h, -3.9 - h + 1.4, z - 0.05, z + 0.05, "fletch")
        box(m, f, x - 0.05, x + 0.05, -3.9 - h + 0.05, -3.9 - h + 1.45, z - 0.42, z + 0.42, "fletch")

    k.piece("k_bolts")                                                                       # Bolzentasche am Gürtel
    b = k.on("hips", pivot=(-3.6, 0.4, 0.6), rotation=(0, 0, 6))
    box(m, b, -1.4, 0.4, -1.0, 3.2, -1.2, 1.2, "quiver")
    f = k.small(b)
    for i, z in enumerate((-0.7, 0.0, 0.7)):
        box(m, f, -0.65, -0.35, -2.4, -0.8, z - 0.14, z + 0.14, "arrow_shaft")
        box(m, f, -0.8, -0.2, -2.6, -1.6, z - 0.06, z + 0.06, "fletch")

    k.piece("k_pack")                                                                        # Rolle und Kessel
    b = k.on("chest", pivot=(0, -4.2, 2.9))
    q = k.sub(b, "roll", (0, 0, 1.0), (0, 0, 90))
    octa(m, q, -3.6, 3.6, 1.35, "bedroll")
    f = k.small(b)
    for x in (-2.2, 1.6):
        box(m, f, x, x + 0.6, -1.45, 1.45, -0.5, 2.5, "strap")

    k.piece("k_bag")                                                                         # Tasche des Heilers, Mörser und Kräuter
    b = k.on("hips", pivot=(4.4, 0.2, 0.0), rotation=(0, 0, -6))
    box(m, b, -0.8, 1.4, -0.8, 3.0, -2.2, 2.2, "satchel")
    box(m, b, -0.9, 1.6, -1.1, 0.9, -2.35, 2.35, "satchel_flap")
    f = k.small(b)
    box(m, f, 1.4, 1.9, 0.5, 1.4, -0.45, 0.45, "buckle")
    for i, z in enumerate((-1.3, 0.2, 1.4)):
        box(m, f, 0.0, 0.7, -2.4, -0.9, z - 0.35, z + 0.35, "herb")
    b = k.on("chest", pivot=(0, -3.4, 0), rotation=(0, 0, -40))
    box(m, b, -4.9, 4.9, -0.5, 0.5, -2.95, 2.85, "strap")
    f = k.small(b)
    for i in range(4):
        q = k.sub(f, f"v{i}", (-2.6 + 1.7 * i, 0.1, -3.25), (0, 0, 40))
        box(m, q, -0.42, 0.42, -0.6, 0.85, -0.36, 0.36, "vial" if i % 2 else "vial_red")
        box(m, q, -0.24, 0.24, -1.05, -0.55, -0.24, 0.24, "cork")

    k.piece("k_pots")                                                                        # Kiepe mit Feuertöpfen
    b = k.on("chest", pivot=(0, -3.4, 2.6))
    box(m, b, -3.2, 3.2, -2.2, 3.8, 0.0, 3.6, "wicker")
    box(m, b, -3.4, 3.4, -2.6, -1.8, -0.2, 3.8, "strap")
    for i, (x, z) in enumerate(((-1.7, 1.1), (1.6, 1.0), (0.0, 2.6))):
        q = k.sub(b, f"pot{i}", (x, -2.9, z))
        octa(m, q, -0.9, 0.9, 1.25, "clay")
        octa(m, q, -1.5, -0.8, 0.7, "clay", False)

    k.piece("k_horn")                                                                        # Signalhorn (Hauptleute, Späher)
    b = k.on("hips", pivot=(-4.3, -0.4, -0.4), rotation=(20, 0, 10))
    prev = b
    for i, (r, ln, w) in enumerate(((0, 1.7, 0.95), (-22, 1.6, 0.78), (-24, 1.5, 0.58), (-24, 1.4, 0.4))):
        q = f"{b}_{i}"
        m.bone(q, prev, pivot=(0, 0 if i == 0 else ln_ - 0.1, 0), rotation=(r, 0, 0))
        octa(m, q, 0, ln, w, "horn", False)
        prev, ln_ = q, ln
    k.piece("k_sheath")                                                                      # Schwertscheide
    b = k.on("hips", pivot=(4.4, 0.2, 0.2), rotation=(36, 4, -5))
    box(m, b, -0.45, 0.45, -0.8, 11.0, -1.0, 1.0, "scabbard")
    f = k.small(b)
    box(m, f, -0.58, 0.58, -1.1, 0.6, -1.15, 1.15, "trim_plate")
    box(m, f, -0.54, 0.54, 10.0, 11.8, -0.85, 0.85, "trim_plate")
    k.piece("k_hilt")                                                                        # das Schwert steckt darin (Wagenlenker)
    b = k.on("hips", pivot=(4.4, 0.2, 0.2), rotation=(36, 4, -5))
    box(m, b, -0.4, 0.4, -4.9, -1.9, -0.5, 0.5, "grip_core")
    box(m, b, -0.46, 0.46, -1.95, -1.15, -2.7, 2.7, "steel_part")
    box(m, b, -0.64, 0.64, -6.0, -4.8, -0.8, 0.8, "trim_plate")
    k.piece("k_knives")                                                                      # Wurfmesser am Gürtel und an der Brust
    b = k.on("chest", pivot=(0, -3.3, 0), rotation=(0, 0, 38))
    box(m, b, -4.6, 4.6, -0.5, 0.5, -2.75, 2.7, "strap")
    f = k.small(b)
    for i in range(4):
        x = -2.7 + 1.6 * i
        box(m, f, x - 0.2, x + 0.2, -1.5, -0.4, -3.1, -2.7, "grip_core")
        box(m, f, x - 0.32, x + 0.32, -0.5, 1.1, -3.05, -2.75, "steel_part")
    k.piece("k_net")                                                                         # das Netz des Drachenjägers, über der rechten Hüfte
    b = k.on("hips", pivot=(-4.2, 0.6, 1.0), rotation=(0, 0, 8))
    box(m, b, -1.2, 0.8, -1.2, 3.4, -1.8, 2.0, "net")
    box(m, b, -1.4, 0.6, 0.6, 4.0, -1.4, 1.5, "net")
    f = k.small(b)
    for i, (z, y) in enumerate(((-1.4, 3.6), (0.2, 4.2), (1.5, 3.5))):
        box(m, f, -0.7, 0.1, y, y + 0.9, z - 0.4, z + 0.4, "steel_part")


# =============================================================================================
# Zusammensetzen
# =============================================================================================

def build() -> tuple[Model, Kit]:
    """Alles, was zum Reich gehört."""
    m = Model("troop", 512, 448)
    m.tex_res = 2
    skeleton(m)
    k = Kit(m)
    torsos(k)
    belts(k)
    skirts(k)
    arms(k)
    legs(k)
    helmets(k)
    packs(k)
    truppen_waffen.weapons(k)
    return m, k


def build_folk() -> tuple[Model, Kit]:
    """Köpfe, Haar, Bärte und bloße Haut."""
    m = Model("folk", 256, 96)
    m.tex_res = 2
    skeleton(m)
    k = Kit(m)
    _folk(k)
    return m, k


def build_all() -> tuple[Model, Kit]:
    """Beides in einem Modell (nur um zu prüfen, ob eine Waffe irgendwo hindurchgeht)."""
    m, k = build()
    _folk(k)
    return m, k


def _folk(k: Kit) -> None:
    m = k.m
    k.piece("n_neck")
    box(m, k.on("neck"), -1.5, 1.5, -1.8, 1.0, -1.45, 1.45, "skin")
    lords.faces(m, FACES)
    for f in FACES:
        k.pieces[f"face_{f}"] = [f"face_{f}"]
    for h in HAIR:
        lords.HAIR[h](m)
        k.pieces[f"hair_{h}"] = [f"hair_{h}"]
    for h in BEARD:
        lords.BEARD[h](m)
        k.pieces[f"beard_{h}"] = [f"beard_{h}"]
    # ---- die Lider: Alle paar Sekunden ein Lidschlag, und wer schläft oder tot ist, hat die Augen zu (sonst sind sie nicht zu sehen)
    for s, sx in (("r", -1), ("l", 1)):
        k.piece(f"lid_{s}")
        sbox(m, k.on("head"), sx, 0.40, 2.60, -4.07, -2.94, -3.48, -3.3, "lid")
    # ---- Narben der Hauptleute (wer einmal entkam, trägt sie für immer) und die Augenklappe
    k.piece("scar_cheek")                                                                    # ein Hieb schräg über die Wange
    b = k.on("head", pivot=(-1.9, -2.6, -3.42), rotation=(0, 0, 24))
    box(m, b, -0.16, 0.16, -1.9, 1.7, -0.12, 0.2, "scar")
    for y in (-1.2, -0.2, 0.8):
        box(m, b, -0.42, 0.42, y - 0.09, y + 0.09, -0.10, 0.2, "scar_low")
    k.piece("scar_brow")                                                                     # von der Stirn durch die Braue
    b = k.on("head", pivot=(1.7, -4.3, -3.42), rotation=(0, 0, -9))
    box(m, b, -0.16, 0.16, -2.4, 2.6, -0.13, 0.2, "scar")
    box(m, b, -0.3, 0.3, -0.3, 0.0, -0.12, 0.2, "scar_low")
    k.piece("scar_nose")                                                                     # quer über den Nasenrücken
    b = k.on("head", pivot=(0, -3.6, -3.5), rotation=(0, 0, 82))
    box(m, b, -0.17, 0.17, -2.3, 2.1, -0.75, 0.2, "scar")
    k.piece("scar_burn")                                                                     # eine Brandnarbe an Kinn und Wange
    b = k.on("head", pivot=(1.9, -1.4, -3.42))
    box(m, b, -0.9, 1.4, -1.3, 1.2, -0.10, 0.2, "scar_low")
    box(m, b, -0.4, 1.0, -1.8, 0.4, -0.16, 0.2, "scar")
    k.piece("scar_eye")                                                                      # Augenklappe mit Riemen
    b = k.on("head", pivot=(-1.7, -3.7, -3.45))
    box(m, b, -1.15, 1.15, -0.95, 1.05, -0.22, 0.2, "patch")
    box(m, b, -0.8, 0.8, 0.9, 1.5, -0.20, 0.2, "patch")
    q = k.sub(b, "r", (0, -0.4, 0.0), (0, 0, -30))
    box(m, q, -2.0, 4.4, -0.2, 0.2, -0.14, 0.2, "patch")
    k.piece("n_hands")
    mirror(lambda s, sx: (m.cube(k.on(f"hand_{s}"), (-2, 0, -2), (4, 3, 4), "skin", inflate=-0.34),))
    k.piece("n_arms")                                                                        # kräftige bloße Arme (Berserker)

    def bare(s, sx):
        a = k.on(f"arm_{s}")
        m.cube(a, (-2, -1.6, -2), (4, 7, 4), "muscle", inflate=0.0)
        box(m, a, -2.25, 2.25, 0.4, 3.4, -2.2, 2.2, "muscle")
        m.cube(k.on(f"forearm_{s}"), (-2, -0.6, -2), (4, 6, 4), "muscle", inflate=-0.12)
    mirror(bare)
    k.piece("n_chest")
    b = k.on("chest")
    box(m, b, -4.2, 4.2, -7.0, 0.1, -2.4, 2.4, "bare")
    mirror(lambda s, sx: sbox(m, b, sx, 0.2, 3.6, -6.2, -2.9, -2.9, -2.2, "muscle"))
    b = k.on("belly")
    box(m, b, -3.7, 3.7, -4.9, 0.5, -2.15, 2.15, "bare_belly")


# =============================================================================================
# Wer was trägt
# =============================================================================================

#: was ein Feldherr über der Rüstung trägt
MARSHAL = ("h_marshal", "x_crest", "p_gold", "e_chain", "c_cape", "p_fur")
#: Rolle → feste Stücke, Auswahl (je Zeile eines), Kampfart (Bewegungen), Helm verdeckt das Gesicht ganz?
ROLES = {
    "footman": dict(wear=("t_gamb", "b_belt", "s_coat", "a_quilt", "g_glove", "wp_sword", "wp_shield", "k_sheath"),
                    pick=(("h_nasal", "h_kettle", "h_nasal"), ("l_knee", "l_hose"), ("p_cap", "p_cloth")), moves="sword"),
    "archer": dict(wear=("t_jerkin", "b_belt", "s_strips", "a_shirt", "l_hose", "n_hands", "wp_bow", "k_quiver"), pick=(("h_hood", "h_hood", ""), ("", "x_feather")), moves="bow"),
    "crossbowman": dict(wear=("t_brig", "b_belt", "s_mail", "a_mail", "l_knee", "g_glove", "wp_crossbow", "k_bolts"), pick=(("h_kettle", "h_kettle", "h_morion"),), moves="xbow"),
    "knight": dict(wear=("t_plate", "b_belt", "s_plate", "a_plate", "l_plate", "p_plate", "g_steel", "h_hound", "wp_sword", "wp_shield", "k_sheath"), pick=(("", "x_plume"),), moves="sword"),
    "captain": dict(wear=("t_plate", "b_belt", "s_plate", "a_plate", "l_plate", "p_plate", "g_steel", "h_captain", "x_plume", "c_cape", "wp_longsword", "wp_horn", "k_horn"), pick=(("", "p_fur"),), moves="long"),
    "pikeman": dict(wear=("t_brig", "b_belt", "s_coat", "a_quilt", "l_knee", "g_glove", "wp_pike"), pick=(("h_morion", "h_morion", "h_kettle"), ("p_cap", "")), moves="pike"),
    "greatsword": dict(wear=("t_slash", "b_sash", "a_puff", "l_puff", "g_glove", "h_beret", "x_feathers", "wp_greatsword"), pick=(("p_left", ""),), moves="great"),
    "halberdier": dict(wear=("t_brig", "b_belt", "s_coat", "a_mail", "l_knee", "g_glove", "h_sallet", "wp_halberd"), pick=(("p_left", "p_cap"),), moves="halberd"),
    "berserker": dict(wear=("t_pelt", "n_chest", "n_arms", "b_wide", "s_fur", "a_wraps", "l_fur", "n_hands", "wp_axes"), pick=(("h_wolf", ""),), moves="axes"),
    "longbowman": dict(wear=("t_jerkin", "b_belt", "s_coat", "a_quilt", "l_hose", "g_glove", "wp_longbow", "k_quiver"), pick=(("h_kettle", "h_hood", "h_nasal"),), moves="bow"),
    "pavisier": dict(wear=("t_brig", "b_belt", "s_mail", "a_mail", "l_knee", "g_glove", "wp_crossbow", "k_bolts", "p_cap"), pick=(("h_sallet", "h_kettle"),), moves="xbow"),
    "firepot": dict(wear=("t_jerkin", "t_apron", "b_belt", "s_apron", "s_strips", "a_shirt", "l_hose", "g_glove", "wp_pot", "k_pots"), pick=(("h_hood", ""),), moves="pot"),
    "healer": dict(wear=("t_robe", "b_rope", "s_robe", "a_robe", "l_robe", "n_hands", "h_coif", "k_bag", "wp_remedy"), pick=(), moves="heal"),
    "drummer": dict(wear=("t_gamb", "b_belt", "s_coat", "a_quilt", "l_hose", "n_hands", "h_drum", "x_feather", "wp_drum"), pick=(), moves="drum"),
    "bannerman": dict(wear=("t_gamb", "b_belt", "s_coat", "a_mail", "l_knee", "p_plate", "g_steel", "wp_banner", "k_horn"), pick=(("h_sallet", "h_nasal"),), moves="banner"),
    "battlemage": dict(wear=("t_robe", "b_rope", "s_robe", "a_robe", "l_robe", "g_glove", "h_mage", "wp_staff"), pick=(), moves="staff"),
    "assassin": dict(wear=("t_dark", "b_belt", "s_dark", "a_dark", "l_dark", "g_glove", "h_mask", "k_knives", "wp_daggers"), pick=(), moves="knives"),
    "guard": dict(wear=("t_plate", "b_belt", "s_plate", "a_plate", "l_plate", "p_plate", "g_steel", "c_cape", "wp_halberd"), pick=(), moves="halberd"),
    "dragonhunter": dict(wear=("t_scale", "b_belt", "s_strips", "a_scale", "p_scale", "l_knee", "g_glove", "h_dragon", "wp_arbalest", "k_net", "k_bolts"), pick=(), moves="xbow"),
    "lancer": dict(wear=("t_plate", "b_belt", "s_mail", "a_plate", "l_plate", "p_plate", "g_steel", "h_sallet", "wp_lance"), pick=(("x_plume", ""), ("c_half", "")), moves="rider"),
    "horse_archer": dict(wear=("t_jerkin", "b_belt", "s_strips", "a_shirt", "l_hose", "p_cap", "g_glove", "h_nasal", "wp_bow", "k_quiver"), pick=(("c_half", ""),), moves="riderbow"),
    "dragon_rider": dict(wear=("t_scale", "b_belt", "s_mail", "a_scale", "p_scale", "l_plate", "g_steel", "h_dragon", "c_half", "wp_bow", "k_quiver"), pick=(), moves="riderbow"),
    # die Hauptleute mit Namen (Teil 10), je Waffe einer, hier in der vollen Pracht eines Feldherrn; wer weniger Siege hat, trägt weniger davon (TroopLook.captain)
    "captain_long": dict(wear=("t_plate", "b_belt", "s_plate", "a_plate", "l_plate", "p_plate", "g_steel", "wp_longsword", "wp_horn", "k_horn") + MARSHAL, pick=(), moves="long"),
    "captain_great": dict(wear=("t_plate", "b_sash", "s_plate", "a_puff", "l_puff", "p_plate", "g_steel", "wp_greatsword", "wp_horn", "k_horn") + MARSHAL, pick=(), moves="great"),
    "captain_halberd": dict(wear=("t_brig", "b_belt", "s_mail", "a_mail", "l_plate", "p_plate", "g_steel", "wp_halberd", "wp_horn", "k_horn") + MARSHAL, pick=(), moves="halberd"),
    "captain_axes": dict(wear=("t_scale", "b_wide", "s_fur", "a_plate", "l_fur", "p_plate", "g_steel", "wp_axes") + MARSHAL, pick=(), moves="axes"),
    "captain_sword": dict(wear=("t_plate", "b_belt", "s_plate", "a_plate", "l_plate", "p_plate", "g_steel", "wp_sword", "wp_shield", "k_sheath") + MARSHAL, pick=(), moves="sword"),
    # der Gesandte neben dem Thron: kein Krieger (RealmEnvoyEntity), aber aus demselben Kleiderschrank
    "envoy": dict(wear=("t_court", "b_sash", "s_court", "a_court", "l_hose", "n_hands", "h_chaperon", "wp_charter"), pick=(), moves="court"),
    "scout": dict(wear=("t_jerkin", "b_belt", "s_strips", "a_shirt", "l_hose", "g_glove", "h_hood", "wp_shortsword", "wp_horn", "k_horn", "k_pack"), pick=(("c_half", ""),), moves="scout"),
}
#: Wer auf dem Streitwagen die Zügel nimmt (Kampfart „reins“): Er trägt, was er immer trägt, nur keine Waffe in der Hand
DRIVERS = ("footman", "archer", "longbowman")
#: die Helme der Leibgarde je Haus (die kleineren Reiche: h_guard mit Federbusch)
GUARDS = {"eisenmark": ("h_tower", "p_fur"), "rabenstein": ("h_raven", "p_feather"), "dornfels": ("h_sun",), "silberau": ("h_swan",), "": ("h_guard", "x_plume")}
#: unter diesen Kopfbedeckungen ist vom Haar oben nichts zu sehen – oder gar nichts
COVERS_TOP = ("h_beret", "h_drum", "h_wolf", "h_morion", "h_chaperon")
COVERS_HAIR = ("h_hood", "h_mage", "h_kettle", "h_nasal", "h_sallet", "h_hound", "h_captain", "h_marshal", "h_mask", "h_coif", "h_dragon", "h_tower", "h_raven", "h_sun", "h_swan", "h_guard")
#: diese verdecken das ganze Gesicht (kein Bart, der herausschaut)
COVERS_FACE = ("h_hound", "h_mask", "h_tower", "h_raven", "h_sun", "h_guard", "h_sallet")
#: ganz geschlossen: vom Kopf ist nichts zu sehen
CLOSED = ("h_hound", "h_tower", "h_raven", "h_sun", "h_guard")
