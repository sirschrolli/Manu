"""
Grabwächter (3.2.11, Gruft): ein untoter Ritter der alten Totenwache, gut zwei Blöcke groß. Er steckt in einer rostigen,
bemoosten Plattenrüstung mit breiten Schulterstücken; über dem Topfhelm sitzt ein angelaufener Goldreif, im Sehschlitz glimmen
zwei fahlgrüne Augen. Der Waffenrock ist moosgrün und zerschlissen, darauf verblasst das Zeichen der Totenwache (ein Kreuz
unter einem Reif); hinten hängt ein zerfetzter Umhang. Die Brustplatte ist rechts aufgebrochen – darunter sieht man Rippen.
In der Linken trägt er einen Grabstein als Schild (gerundet, ein eingemeißeltes Kreuz, unten Moos), in der Rechten einen
schweren Streitkolben mit Flanschen.

Knochen-Namen werden in GraveWardenModel (Java) animiert.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "grave_warden": {
        "plate": ramp("#16191c", "#b4bcc0", steps=8),
        "rust": ramp("#230e05", "#c46a30", steps=7, hue_shift=-0.02),
        "moss": ramp("#122010", "#86ae52", steps=6),
        "cloth": ramp("#0c140c", "#5a7a4a", steps=7),
        "gold": ramp("#2e1c06", "#e2bc5c", steps=7, hue_shift=-0.03),
        "bone": ramp("#4a4232", "#f2ead4", steps=7),
        "stone": ramp("#202226", "#b2b2b8", steps=8),
        "wood": ramp("#180e06", "#74502e", steps=6),
        "leather": ramp("#160c06", "#6e4a2c", steps=6),
        "chain": ramp("#14161a", "#8c9298", steps=6),
        "eye": ramp("#0e3a24", "#e2fff0", steps=7),
        "void": ramp("#040504", "#1a201a", steps=4),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}


def build() -> Model:
    m = Model("grave_warden", 128, 128)
    m.tex_res = 2

    # ---------------------------------------------------------------- Hüfte, Brust, Kopf
    m.bone("body", pivot=(0, 11.0, 0))
    m.cube("body", (-4.5, -3.0, -2.6), (9.0, 3.5, 5.2), "chain")                 # Kettenschurz über der Hüfte
    m.cube("body", (-4.75, -3.4, -2.85), (9.5, 1.5, 5.7), "belt")
    m.bone("chest", "body", pivot=(0, -3.0, 0))
    m.cube("chest", (-5.0, -11.0, -3.0), (10.0, 11.0, 6.0), "breast")
    m.cube("chest", (-1.5, -12.0, -1.5), (3.0, 1.25, 3.0), "chain")             # Halsberge
    m.bone("head", "chest", pivot=(0, -11.5, 0))
    m.cube("head", (-4.0, -9.0, -4.0), (8.0, 9.0, 8.0), "helm")
    m.cube("head", (-0.6, -9.2, -4.45), (1.2, 8.0, 0.6), "helm_rib")              # Grat über der Stirn bis zum Kinn
    m.cube("head", (-4.3, -9.6, -4.3), (8.6, 1.4, 8.6), "circlet")               # der alte Goldreif
    for x in (-3.6, -0.5, 2.6):
        m.cube("head", (x, -10.8, -4.3), (1.0, 1.3, 0.6), "circlet")             # Zacken vorn
    # ---------------------------------------------------------------- Arme mit Schulterstücken
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        m.bone(arm, "chest", pivot=(6.5 * sx, -9.0, 0), rotation=(0, 0, -4 * sx))
        m.cube(arm, (-2.0, -1.5, -2.0), (4.0, 7.0, 4.0), "plate")
        m.cube(arm, (-3.0 if sx < 0 else -3.0, -3.0, -3.0), (6.0, 4.5, 6.0), "pauldron")
        m.cube(arm, (-2.6, -3.9, -2.6), (5.2, 1.2, 5.2), "pauldron")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0, 5.5, 0), rotation=(-12, 0, 0))
        m.cube(fore, (-1.75, 0, -1.75), (3.5, 5.0, 3.5), "plate")
        m.cube(fore, (-2.1, 0.4, -2.1), (4.2, 2.0, 4.2), "plate")                # Stulpe
        m.cube(fore, (-1.3, 5.0, -1.4), (2.6, 2.4, 2.8), "bone")                  # die knochige Hand
    # der Grabstein als Schild (links): gerundet, das Kreuz nach vorn
    m.bone("shield", "left_forearm", pivot=(1.2, 3.5, -2.2), rotation=(0, -8, 0))
    m.cube("shield", (-6.0, -7.0, -1.6), (10.0, 13.0, 1.6), "tomb", tag="slab")
    m.cube("shield", (-5.0, -8.0, -1.6), (8.0, 1.0, 1.6), "tomb", tag="cap")
    m.cube("shield", (-3.5, -8.8, -1.6), (5.0, 0.8, 1.6), "tomb", tag="cap")
    m.cube("shield", (-0.5, -2.0, 0.0), (2.0, 4.0, 1.6), "leather")              # Riemen innen
    # der Streitkolben (rechts): nach vorn gehalten
    m.bone("mace", "right_forearm", pivot=(0, 6.2, -0.4))
    m.cube("mace", (-0.6, -0.6, -11.0), (1.2, 1.2, 13.0), "haft")
    m.cube("mace", (-0.9, -0.9, 1.0), (1.8, 1.8, 1.4), "iron")                   # Knauf
    m.cube("mace", (-1.9, -1.9, -14.4), (3.8, 3.8, 3.6), "mace_head")
    for dx, dy, w, h in ((-0.4, -3.0, 0.8, 1.2), (-0.4, 1.8, 0.8, 1.2), (-3.0, -0.4, 1.2, 0.8), (1.8, -0.4, 1.2, 0.8)):
        m.cube("mace", (dx, dy, -14.0), (w, h, 2.8), "flange")
    m.cube("mace", (-0.5, -0.5, -15.6), (1.0, 1.0, 1.4), "flange")              # Dorn vorn
    # ---------------------------------------------------------------- Waffenrock, Umhang, Beine
    m.bone("tabard", "body", pivot=(0, -0.5, -2.9))
    m.cube("tabard", (-3.0, 0, -0.5), (6.0, 9.5, 0.5), "tabard", tag="front")
    m.bone("tabard_back", "body", pivot=(0, -0.5, 2.9))
    m.cube("tabard_back", (-3.0, 0, 0), (6.0, 8.5, 0.5), "tabard", tag="back")
    m.bone("cape", "chest", pivot=(0, -10.6, 3.1), rotation=(5, 0, 0))
    m.cube("cape", (-5.0, 0, 0), (10.0, 20.0, 0.6), "cape")
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, "body", pivot=(2.3 * sx, 0.5, 0))
        m.cube(leg, (-2.0, 0, -2.0), (4.0, 12.5, 4.0), "greave")
        m.cube(leg, (-2.3, 4.5, -2.45), (4.6, 2.2, 1.2), "pauldron")              # Kniekachel
        m.cube(leg, (-2.2, 10.2, -3.2), (4.4, 2.3, 5.4), "greave")               # Eisenschuh
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _n(ctx: Ctx, scale: float = 1.0, seed: int = 0) -> float:
    x, y, z = ctx.world
    return noise3(x * scale, y * scale, z * scale, seed) - 0.5


def _glow(ctx: Ctx, col, k: float = 1.0):
    ctx.glow = col if k >= 1.0 else mix((0, 0, 0, 255), col, k)
    return col


def _metal(ctx: Ctx, base: float, rust_amount: float = 0.45, moss_amount: float = 0.0):
    """Stahl, fleckig angelaufen: Rost in Flecken und Laufspuren, unten etwas Moos."""
    v = base + _LIT[ctx.face] + _n(ctx, 0.45, 11) * 0.12
    col = pick(ctx.pal["plate"], v)
    # Rost: kleine Flecken, und unter manchen davon eine Laufspur nach unten
    r = _n(ctx, 0.55, 12) + _n(ctx, 1.4, 13) * 0.3
    x, y, z = ctx.world
    streak = ctx.face in ("front", "back", "west", "east") and hash01(int(x * 2 + z * 2), "streak") > 0.86 \
        and _n(ctx, 0.2, 14) > 0.0
    if r > 0.4 - rust_amount * 0.22:
        col = mix(col, pick(ctx.pal["rust"], 0.42 + _n(ctx, 0.9, 15) * 0.3), 0.8)
    elif streak:
        col = mix(col, pick(ctx.pal["rust"], 0.4), 0.45)
    if moss_amount and ctx.face != "bottom" and _n(ctx, 0.5, 16) > 0.32 - moss_amount * 0.3 and rel_y(ctx) > 0.45:
        col = mix(col, pick(ctx.pal["moss"], 0.45 + _n(ctx, 1.4, 17) * 0.4), 0.8)
    return col


def _plate(ctx: Ctx):
    col = _metal(ctx, 0.5)
    # Kanten heller (gehämmerte Ränder), Nieten an den Ecken
    if ctx.face not in ("top", "bottom") and (ctx.t == 0 or ctx.t == ctx.h - 1):
        col = mix(col, pick(ctx.pal["plate"], 0.82), 0.4)
    return col


def _pauldron(ctx: Ctx):
    col = _metal(ctx, 0.56, 0.55)
    if ctx.face == "top":
        lx, _, lz = ctx.local
        if abs(lx) < 0.5 or hash01(ctx.u, ctx.v, "dent") > 0.97:
            col = mix(col, pick(ctx.pal["plate"], 0.85), 0.5)
    if ctx.face in ("front", "back", "west", "east") and ctx.t == ctx.h - 1:
        return pick(ctx.pal["gold"], 0.45 + _n(ctx, 0.8, 18) * 0.2)          # angelaufene Goldkante
    if ctx.face in ("front", "west", "east", "back") and ctx.t == ctx.h // 2 and ctx.s % 4 == 1:
        return pick(ctx.pal["plate"], 0.92)                                  # Niete
    return col


def _greave(ctx: Ctx):
    return _metal(ctx, 0.46, 0.5, moss_amount=0.6)


def _breast(ctx: Ctx):
    """
    Die Brustplatte: ein Mittelgrat, rostige Laufspuren; rechts (Bildseite links) ist sie aufgebrochen – im Loch Rippen vor
    dunkler Leere. Hinten Riemen über Kreuz.
    """
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        # das Loch: ein schmaler, gezackter Riss rechts oben (Bildseite links), darin zwei Rippen
        cx, cy = s - w * 0.27, t - h * 0.33
        jag = hash01(s, t // 2, "jag")
        if (cx / (w * 0.1)) ** 2 + (cy / (h * 0.15)) ** 2 < 0.8 + jag * 0.5:
            if t % 3 == 1 and abs(cx) < w * 0.09:
                return pick(ctx.pal["bone"], 0.7 - abs(cx) / w)
            return pick(ctx.pal["void"], 0.3 + hash01(ctx.u, ctx.v) * 0.4)
        if (cx / (w * 0.13)) ** 2 + (cy / (h * 0.18)) ** 2 < 0.9 + jag * 0.5:
            return pick(ctx.pal["plate"], 0.78)                                # aufgebogene, blanke Rissränder
        if abs(s - w / 2 + 0.5) < 1:
            return mix(_metal(ctx, 0.62), pick(ctx.pal["plate"], 0.86), 0.35)  # Mittelgrat
        if t in (h - 3, h - 2) and s % 3 != 0:
            return _metal(ctx, 0.36)                                          # Rippung über dem Gürtel
    if face == "back":
        d1, d2 = abs((s / w) - (t / h)), abs((s / w) - (1 - t / h))
        if d1 < 0.06 or d2 < 0.06:
            return pick(ctx.pal["leather"], 0.4 + _n(ctx, 1.0, 19) * 0.2)
    return _metal(ctx, 0.52, 0.5)


def _helm(ctx: Ctx):
    """
    Der Topfhelm: ein waagrechter Sehschlitz, darin zwei fahlgrüne Augen; darunter rechts Atemlöcher; vorn läuft der Rost in
    Streifen aus dem Schlitz.
    """
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "front":
        slit = int(h * 0.36)
        if t in (slit, slit + 1) and 1 <= s <= w - 2:
            if t == slit + 1 and s in (w // 2 - 4, w // 2 - 3, w // 2 + 2, w // 2 + 3):
                return _glow(ctx, pick(ctx.pal["eye"], 0.95 if s in (w // 2 - 3, w // 2 + 2) else 0.75))
            if t == slit and s in (w // 2 - 4, w // 2 - 3, w // 2 + 2, w // 2 + 3):
                return _glow(ctx, pick(ctx.pal["eye"], 0.55), 0.6)
            return pick(ctx.pal["void"], 0.2)
        if t == slit + 2 and 1 <= s <= w - 2:
            return pick(ctx.pal["plate"], 0.2)                                 # Schatten unter dem Schlitz
        if t > slit + 3 and s > w // 2 + 1 and (s - w // 2) % 2 == 0 and t % 2 == 0 and t < h - 2:
            return pick(ctx.pal["void"], 0.25)                                 # Atemlöcher
        if t > slit + 2 and s in (w // 2 - 3, w // 2 + 2) and hash01(s, t, "tear") > 0.35:
            return mix(_metal(ctx, 0.5), pick(ctx.pal["rust"], 0.5), 0.8)        # Rosttränen
    if face == "top":
        return _metal(ctx, 0.58, 0.6, moss_amount=0.0)
    if face in ("west", "east") and t == int(h * 0.36):
        return pick(ctx.pal["plate"], 0.3)
    return _metal(ctx, 0.52, 0.45)


def _helm_rib(ctx: Ctx):
    return mix(_metal(ctx, 0.6, 0.3), pick(ctx.pal["plate"], 0.85), 0.25)


def _circlet(ctx: Ctx):
    v = 0.5 + _LIT[ctx.face] + _n(ctx, 0.9, 21) * 0.24
    col = pick(ctx.pal["gold"], v)
    if _n(ctx, 0.6, 22) > 0.22:
        col = mix(col, pick(ctx.pal["moss"], 0.3), 0.55)                        # Grünspan
    return col


def _chain(ctx: Ctx):
    k = (ctx.s + (ctx.t % 2)) % 2
    v = 0.36 + _LIT[ctx.face] + (0.18 if k == 0 else 0.0) + _n(ctx, 0.8, 23) * 0.1
    col = pick(ctx.pal["chain"], v)
    if _n(ctx, 0.4, 24) > 0.2:
        col = mix(col, pick(ctx.pal["rust"], 0.35), 0.5)
    return col


def _belt(ctx: Ctx):
    if ctx.face == "front" and abs(ctx.s - ctx.w / 2 + 0.5) < 2:
        return pick(ctx.pal["gold"], 0.5 + (0.15 if ctx.t == 1 else 0.0))        # Schnalle
    return pick(ctx.pal["leather"], 0.35 + _LIT[ctx.face] + (0.1 if ctx.t == 0 else 0.0))


def _bone(ctx: Ctx):
    v = 0.6 + _LIT[ctx.face] - rel_y(ctx) * 0.1 + _n(ctx, 1.2, 25) * 0.12
    if ctx.face in ("front", "back") and ctx.s % 2 == 1 and rel_y(ctx) > 0.4:
        v -= 0.25                                                               # Finger
    return pick(ctx.pal["bone"], v)


def _tomb(ctx: Ctx):
    """Der Grabstein: graue Platte mit Rissen, vorn eine eingemeißelte, unten verwitterte Inschrift, unten Moos."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    v = 0.52 + _LIT[face] + _n(ctx, 0.6, 26) * 0.16 + (hash01(ctx.u, ctx.v) - 0.5) * 0.05
    col = pick(ctx.pal["stone"], v)
    if face == "front" and ctx.cube.tag == "slab":
        cx = s - (w - 1) / 2
        # die Inschrift: vier Zeilen, nach unten kürzer (Name, Stand und Jahr – lesen kann sie keiner mehr)
        if t in (4, 7, 10, 13) and abs(cx) <= (4, 5.5, 4.5, 3)[(t - 4) // 3] and hash01(s, t, "schrift") > 0.2:
            return pick(ctx.pal["stone"], 0.22 + (0.08 if (s + t) % 3 == 0 else 0.0))
        # darunter zwei verwitterte Zeilen
        if t in (int(h * 0.72), int(h * 0.8)) and 3 <= s <= w - 4 and hash01(s, t, "rune") > 0.35:
            return pick(ctx.pal["stone"], 0.3)
    # Risse
    if hash01(int(ctx.world[0] * 1.5), int(ctx.world[1] * 1.5), "crack") > 0.93 and face in ("front", "back"):
        return pick(ctx.pal["stone"], 0.25)
    # Moos von unten und an den Kanten
    if (rel_y(ctx) > 0.72 or face == "top") and _n(ctx, 0.7, 27) > -0.05 - rel_y(ctx) * 0.2 and ctx.cube.tag != "cap" or \
            (ctx.cube.tag == "cap" and face == "top" and _n(ctx, 0.9, 28) > 0.05):
        return mix(col, pick(ctx.pal["moss"], 0.4 + _n(ctx, 1.3, 29) * 0.5), 0.85)
    return col


def _leather(ctx: Ctx):
    return pick(ctx.pal["leather"], 0.4 + _LIT[ctx.face] + _n(ctx, 1.0, 30) * 0.1)


def _haft(ctx: Ctx):
    v = 0.42 + _LIT[ctx.face] + (0.08 if int(ctx.world[2] * 1.5) % 3 == 0 else 0.0)
    lz = ctx.local[2]
    if -3.0 < lz < 1.0:
        return pick(ctx.pal["leather"], 0.3 + ((int(lz * 2) % 2) * 0.12))      # Griffwicklung
    return pick(ctx.pal["wood"], v)


def _iron(ctx: Ctx):
    return _metal(ctx, 0.55, 0.3)


def _mace_head(ctx: Ctx):
    return _metal(ctx, 0.44, 0.55)


def _flange(ctx: Ctx):
    return mix(_metal(ctx, 0.6, 0.35), pick(ctx.pal["plate"], 0.8), 0.2)


def _tabard(ctx: Ctx):
    """Moosgrüner Waffenrock, unten zerschlissen; vorn verblasst das Zeichen der Totenwache: ein Stundenglas."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face in ("front", "back") and t >= h - 4:
        if hash01(s, ctx.cube.tag, "fray") * 4 < (t - (h - 4)) + 0.6:
            return None
    v = 0.42 + _LIT[face] + _n(ctx, 0.7, 31) * 0.12 - rel_y(ctx) * 0.1 + (0.04 if s % 2 else 0.0)
    col = pick(ctx.pal["cloth"], v)
    if face == "front" and ctx.cube.tag == "front":
        cx = s - (w - 1) / 2
        # das Stundenglas: oben und unten ein Brett, dazwischen das Glas, unten liegt der Sand
        board = t in (3, 11) and abs(cx) <= 3
        glass = 3 < t < 11 and abs(abs(cx) - max(0.5, abs(t - 7) * 0.8)) < 0.6
        sand = t == 10 and abs(cx) <= 2 or t == 9 and abs(cx) <= 1
        if board or glass or sand:
            return mix(col, pick(ctx.pal["gold"], 0.55), 0.6)
        if s in (0, w - 1):
            return pick(ctx.pal["gold"], 0.35)                                   # Borte
    return col


def _cape(ctx: Ctx):
    """Der Umhang: dunkelgrün, zerfetzt – Löcher und ein ausgefranster Saum."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    r = rel_y(ctx)
    if face in ("front", "back"):
        if r > 0.8 and hash01(s // 2, "rag") * 0.2 + 0.8 < r + 0.03:
            return None
        if _n(ctx, 0.5, 32) > 0.36 and r > 0.3:
            return None                                                          # Löcher
    v = 0.3 + _n(ctx, 0.5, 33) * 0.12 - r * 0.1 + (0.05 if (s // 3) % 2 else 0.0)
    if face == "front":
        v -= 0.08
    return pick(ctx.pal["cloth"], v)


def materials(variant: str) -> dict:
    return {
        "plate": _plate, "pauldron": _pauldron, "greave": _greave, "breast": _breast, "helm": _helm, "helm_rib": _helm_rib,
        "circlet": _circlet, "chain": _chain, "belt": _belt, "bone": _bone, "tomb": _tomb, "leather": _leather, "haft": _haft,
        "iron": _iron, "mace_head": _mace_head, "flange": _flange, "tabard": _tabard, "cape": _cape,
    }
