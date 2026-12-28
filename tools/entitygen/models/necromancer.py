"""
Malachor, der Nekromant (3.5.0, Totenacker): ein hagerer, großer Totenbeschwörer (im Spiel 1,15-fach), halb schon selbst ein Toter.
Eine bodenlange Robe aus schwarzviolettem Tuch, vorn geschlitzt, an den Säumen grün glimmende Runen; darüber ein Brustpanzer aus
Rippen (zwischen ihnen glimmt links sein Seelenlicht), ein Gürtel mit Schädelschnalle und an der Hüfte ein Seelengefäß. Ein hoher
Kragen steht hinter dem Kopf, ein zerschlissener Umhang hängt bis zum Boden (innen grün gefüttert). Auf den Schultern sitzen zwei
Schädel. Das Gesicht im Schatten der Kapuze ist aschfahl und eingefallen, die Augen glühen grün, ein dünner, langer Bart; auf der
Kapuze eine Krone aus fünf Knochenzacken. Die rechte Hand hält den Totenstab (dunkles Holz, Knochenringe, oben ein gehörnter Schädel
mit grünem Feuer), die linke ist nur noch Knochen und glimmt – die Hand, mit der er die Toten ruft.

Knochen: body (> head > crown_0..crown_4, hood_tip > hood_tip2; cape; <seite>_arm > <seite>_forearm; right_forearm > staff >
horn_<l/r> > horn_<l/r>_tip, flame), <seite>_leg. Rechts ist -x, vorn ist -z, der Boden bei y = 24. Die Knochen werden in
NecromancerRenderer (Java) animiert.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp, rel_y

PALETTES = {
    "necromancer": {
        "robe": ramp("#060509", "#44365a", steps=8, hue_shift=0.02),
        "lining": ramp("#061a0e", "#2e7040", steps=6, hue_shift=0.0),
        "rune": ramp("#0c4a1c", "#e0ffe0", steps=7, hue_shift=0.0),
        "skin": ramp("#23261f", "#c6cdbd", steps=8, hue_shift=0.0),
        "bone": ramp("#3a3428", "#f2ead2", steps=8),
        "eye": ramp("#0a4a14", "#f4ffec", steps=7, hue_shift=0.0),
        "flame": ramp("#0a5a1c", "#f0fff0", steps=7, hue_shift=0.0),
        "wood": ramp("#0c0907", "#5e4a3a", steps=6, hue_shift=0.0),
        "horn": ramp("#100c0c", "#7a6a5a", steps=6, hue_shift=0.0),
        "leather": ramp("#0a0707", "#4a3428", steps=6, hue_shift=0.0),
        "silver": ramp("#1c1c24", "#dadfea", steps=7, hue_shift=0.0),
        "hair": ramp("#0a0a0c", "#62626a", steps=6, hue_shift=0.0),
        "void": ramp("#020203", "#151019", steps=4, hue_shift=0.0),
    },
}

_LIT = {"top": 0.1, "front": 0.04, "west": 0.0, "east": -0.03, "back": -0.06, "bottom": -0.16}

# Runen: kleine Zeichen aus 3 × 3 Texeln (1 = leuchtet). Keine Zacken wie S oder Z: zwei davon nebeneinander wären Sig-Runen
_GLYPHS = (
    ("010", "011", "010"),
    ("101", "010", "101"),
    ("110", "101", "110"),
    ("010", "101", "010"),
    ("100", "110", "101"),
    ("011", "101", "011"),
    ("111", "101", "101"),
    ("101", "111", "101"),
    ("111", "101", "111"),
)


def build() -> Model:
    m = Model("necromancer", 128, 128)
    m.tex_res = 2

    # ------------------------------------------------------------------ die Beine in der Robe, spitze Stiefel schauen hervor
    for side, sx in (("right", -1), ("left", 1)):
        leg = f"{side}_leg"
        m.bone(leg, pivot=(1.9 * sx, 12.0, 0.0))
        m.cube(leg, (-1.4, 0.0, -1.4), (2.8, 10.6, 2.8), "trousers")
        m.cube(leg, (-1.5, 10.4, -3.2), (3.0, 1.6, 4.4), "boot")

    # ------------------------------------------------------------------ der Leib: Robe, Rippenpanzer, Gürtel, Seelengefäß, Kragen
    m.bone("body", pivot=(0.0, 12.0, 0.0))
    m.cube("body", (-4.0, -12.0, -2.2), (8.0, 12.0, 4.4), "robe_torso")
    m.cube("body", (-4.6, -0.6, -2.8), (9.2, 11.8, 5.6), "robe_skirt")
    m.cube("body", (-4.4, -1.4, -2.6), (8.8, 1.5, 5.2), "belt")
    m.cube("body", (-1.2, -1.8, -3.05), (2.4, 2.2, 0.5), "buckle")
    m.cube("body", (-3.3, -11.0, -2.7), (6.6, 6.8, 0.55), "ribcage")
    m.cube("body", (-4.6, -14.6, 1.7), (9.2, 4.6, 0.8), "collar")
    m.cube("body", (2.9, -0.2, -3.4), (1.6, 2.4, 1.6), "phylactery")
    # der Umhang: von den Schultern bis zum Boden, unten zerschlissen
    m.bone("cape", "body", pivot=(0.0, -11.6, 2.5), rotation=(5.0, 0.0, 0.0))
    m.cube("cape", (-4.8, 0.0, 0.0), (9.6, 22.8, 0.6), "cape")

    # ------------------------------------------------------------------ der Kopf: Gesicht, Bart, Kapuze, die Knochenkrone
    m.bone("head", "body", pivot=(0.0, -12.0, 0.0))
    m.cube("head", (-3.0, -7.0, -3.0), (6.0, 7.0, 6.0), "face")
    m.cube("head", (-1.0, -0.8, -3.3), (2.0, 3.8, 0.9), "beard")
    m.cube("head", (-4.0, -8.4, -3.8), (8.0, 1.6, 8.0), "hood", tag="top")
    m.cube("head", (-4.0, -7.0, -3.6), (1.0, 7.6, 7.6), "hood", tag="side")
    m.cube("head", (3.0, -7.0, -3.6), (1.0, 7.6, 7.6), "hood", tag="side")
    m.cube("head", (-3.0, -7.0, 3.0), (6.0, 7.8, 1.0), "hood", tag="back")
    m.bone("hood_tip", "head", pivot=(0.0, -7.6, 3.8), rotation=(-42.0, 0.0, 0.0))
    m.cube("hood_tip", (-1.8, -0.4, -0.6), (3.6, 2.0, 4.0), "hood", tag="tip")
    m.bone("hood_tip2", "hood_tip", pivot=(0.0, 0.6, 3.2), rotation=(-26.0, 0.0, 0.0))
    m.cube("hood_tip2", (-1.1, -0.2, 0.0), (2.2, 1.4, 3.4), "hood", tag="tip")
    spikes = ((-2.9, 1.8, -24.0), (-1.5, 2.8, -11.0), (0.0, 3.7, 0.0), (1.5, 2.8, 11.0), (2.9, 1.8, 24.0))
    for i, (x, h, lean) in enumerate(spikes):
        name = f"crown_{i}"
        m.bone(name, "head", pivot=(x, -8.2, -3.0), rotation=(-12.0, 0.0, lean))
        m.cube(name, (-0.4, -h, -0.4), (0.8, h, 0.8), "crown")

    # ------------------------------------------------------------------ die Arme: Schädel auf den Schultern, weite Ärmel
    for side, sx in (("right", -1), ("left", 1)):
        arm = f"{side}_arm"
        if sx < 0:
            m.bone(arm, "body", pivot=(5.0 * sx, -10.0, 0.0), rotation=(-14.0, 0.0, 6.0))
        else:
            m.bone(arm, "body", pivot=(5.0 * sx, -10.0, 0.0), rotation=(-6.0, 0.0, -5.0))
        m.cube(arm, (-1.5, -1.8, -1.5), (3.0, 7.2, 3.0), "sleeve")
        m.cube(arm, (-1.7, -4.2, -1.8), (3.4, 3.0, 3.6), "pauldron")
        fore = f"{side}_forearm"
        m.bone(fore, arm, pivot=(0.0, 5.2, 0.0), rotation=(-26.0 if sx < 0 else -12.0, 0.0, 0.0))
        m.cube(fore, (-1.35, 0.0, -1.35), (2.7, 4.4, 2.7), "sleeve")
        m.cube(fore, (-1.95, 2.6, -1.95), (3.9, 2.8, 3.9), "cuff")
        if sx < 0:
            m.cube(fore, (-1.0, 5.2, -1.0), (2.0, 2.6, 2.0), "hand")
        else:
            m.cube(fore, (-1.0, 5.2, -1.0), (2.0, 3.0, 2.0), "bone_hand")

    # ------------------------------------------------------------------ der Totenstab in der Rechten: senkrecht, oben Schädel und Feuer
    # (Drehung gegen Arm und Unterarm: der Stab steht senkrecht)
    m.bone("staff", "right_forearm", pivot=(0.0, 6.4, 0.0), rotation=(40.0, 0.0, -6.0))
    m.cube("staff", (-0.55, -21.0, -0.55), (1.1, 31.5, 1.1), "staff")
    m.cube("staff", (-0.85, -15.5, -0.85), (1.7, 1.1, 1.7), "bone", tag="ring")
    m.cube("staff", (-0.85, -19.6, -0.85), (1.7, 1.0, 1.7), "bone", tag="ring")
    m.cube("staff", (-1.9, -24.8, -2.3), (3.8, 3.8, 4.2), "staff_skull")
    m.cube("staff", (-1.4, -21.4, -2.5), (2.8, 1.0, 2.6), "staff_skull", tag="jaw")
    for hx, lean in ((-1.9, 1), (1.9, -1)):
        horn = "horn_l" if hx > 0 else "horn_r"
        m.bone(horn, "staff", pivot=(hx, -23.6, 0.2), rotation=(18.0, 0.0, -48.0 * lean))
        m.cube(horn, (-0.65, -3.2, -0.65), (1.3, 3.4, 1.3), "horn")
        m.bone(horn + "_tip", horn, pivot=(0.0, -3.1, 0.0), rotation=(30.0, 0.0, 34.0 * lean))
        m.cube(horn + "_tip", (-0.45, -2.4, -0.45), (0.9, 2.5, 0.9), "horn", tag="tip")
    m.bone("flame", "staff", pivot=(0.0, -25.0, 0.0))
    m.cube("flame", (-1.15, -3.0, -1.15), (2.3, 3.0, 2.3), "flame")
    m.cube("flame", (-0.65, -4.8, -0.65), (1.3, 1.9, 1.3), "flame", tag="tip")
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


def _glyph(s: int, t: int, seed: int) -> bool:
    """Leuchtet die Rune an (s, t) in einem Band aus Zeichen (3 breit, 1 Lücke; t = 0..2)?"""
    if not 0 <= t < 3 or s < 0:
        return False
    cell, cs = divmod(s, 4)
    if cs == 3:
        return False
    g = _GLYPHS[int(hash01(cell, seed, 7) * len(_GLYPHS)) % len(_GLYPHS)]
    return g[t][cs] == "1"


def _rune(ctx: Ctx, lit: bool, base_key: str = "robe", base: float = 0.22):
    """Ein Runentexel: grün glimmend (mit schwachem Schein) oder der dunkle Grund des Bands."""
    if lit:
        return _glow(ctx, pick(ctx.pal["rune"], 0.46 + hash01(ctx.u, ctx.v, 3) * 0.14), 0.7)
    return pick(ctx.pal[base_key], base)


def _cloth(ctx: Ctx, key: str, base: float):
    """Tuch: weich schattiert, feine Webstruktur, Falten längs."""
    x, y, z = ctx.world
    v = base + _LIT[ctx.face] + _n(ctx, 0.7, 11) * 0.08 + math.sin(x * 1.9 + z * 1.1) * 0.035 + (hash01(ctx.u, ctx.v, 5) - 0.5) * 0.04
    return pick(ctx.pal[key], v)


def _robe_torso(ctx: Ctx):
    """Der Oberkörper: vorn ein dunkler Schlitz, gesäumt von einer grün glimmenden Naht."""
    if ctx.face == "front":
        cx = (ctx.w - 1) / 2.0
        d = abs(ctx.s - cx)
        if d < 1.0:
            return pick(ctx.pal["void"], 0.6)
        if d < 2.0:
            return _rune(ctx, ctx.t % 5 != 4, "robe", 0.2)
    return _cloth(ctx, "robe", 0.46 - rel_y(ctx) * 0.06)


def _robe_skirt(ctx: Ctx):
    """Der lange Rock: vorn geschlitzt mit Runen an beiden Kanten, unten ein Runensaum und ein zerschlissener Rand."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face == "top":
        return pick(ctx.pal["robe"], 0.2)
    if face == "bottom":
        return pick(ctx.pal["void"], 0.4)
    # der zerschlissene Saum: die letzten Texel unregelmäßig offen
    if t >= h - 3:
        rag = int(hash01(s, 0, 21 + {"front": 1, "back": 2, "west": 3, "east": 4}[face]) * 4.0)
        if t >= h - rag:
            return None
    # der Runensaum unten (drei Texel, eins darüber eine dunkle Kante)
    hem = h - 8
    if hem <= t < hem + 3:
        return _rune(ctx, _glyph(s + {"front": 0, "west": 40, "back": 80, "east": 120}[face], t - hem, 41), "robe", 0.16)
    if t in (hem - 1, hem + 3):
        return pick(ctx.pal["robe"], 0.1)
    if face == "front":
        cx = (w - 1) / 2.0
        d = abs(s - cx)
        if d < 1.2:
            return pick(ctx.pal["void"], 0.5)                                    # der Schlitz
        if d < 2.2 and t < hem - 1:
            # die Naht am Schlitz, hin und wieder eine Rune daneben
            return _rune(ctx, t % 6 != 5, "robe", 0.2)
        if 2.2 <= d < 5.2 and t < hem - 1 and t % 12 in (3, 4, 5):
            return _rune(ctx, _glyph(int(d - 2.2) + (t // 12) * 4, t % 12 - 3, 43 if s < cx else 47), "robe", 0.3)
    v = 0.44 - rel_y(ctx) * 0.1
    return _cloth(ctx, "robe", v)


def _belt(ctx: Ctx):
    """Ein Ledergurt mit Silbernieten."""
    if ctx.face in ("front", "back", "west", "east") and ctx.t == 1 and ctx.s % 4 == 1:
        return pick(ctx.pal["silver"], 0.75)
    return pick(ctx.pal["leather"], 0.42 + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 61) - 0.5) * 0.08)


def _skull_face(ctx: Ctx, glow_eyes: bool, base: float = 0.66):
    """Ein Schädel vorn: Augenhöhlen, Nasenloch, Zahnreihe (ab der Mitte gezählt)."""
    s, t, w, h = ctx.s, ctx.t, ctx.w, ctx.h
    cx = (w - 1) / 2.0
    d = abs(s - cx)
    ty = t / max(1, h - 1)
    if 0.25 <= ty <= 0.55 and 0.6 <= d <= w * 0.36:
        if glow_eyes and abs(ty - 0.42) < 0.1 and abs(d - w * 0.22) < 0.8:
            return _glow(ctx, pick(ctx.pal["eye"], 0.85))
        return pick(ctx.pal["void"], 0.3)
    if 0.58 <= ty <= 0.7 and d < 0.8:
        return pick(ctx.pal["void"], 0.5)
    if ty > 0.78 and d < w * 0.34:
        return pick(ctx.pal["bone"], 0.5 if s % 2 == 0 else 0.78)
    return pick(ctx.pal["bone"], base + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 71) - 0.5) * 0.08)


def _buckle(ctx: Ctx):
    if ctx.face == "front":
        return _skull_face(ctx, False, 0.62)
    return pick(ctx.pal["bone"], 0.5 + _LIT[ctx.face])


def _ribcage(ctx: Ctx):
    """Der Rippenpanzer: Brustbein, Rippenbögen, dazwischen Dunkel – links glimmt das Seelenlicht."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face != "front":
        return pick(ctx.pal["bone"], 0.5 + _LIT[face])
    cx = (w - 1) / 2.0
    d = abs(s - cx)
    if d < 1.0:
        return pick(ctx.pal["bone"], 0.78 - t / h * 0.2)                         # das Brustbein
    # die Rippen: Bögen, die zur Seite hin abfallen
    arc = t - d * 0.32
    rib = arc % 3.0 < 2.0 and t < h - 1
    if rib:
        v = 0.7 - (arc % 3.0) * 0.14 + (hash01(s, t, 77) - 0.5) * 0.06
        return pick(ctx.pal["bone"], v)
    # zwischen den Rippen: dunkel, links (vom Betrachter rechts) das grüne Seelenlicht
    heart = math.hypot(s - (cx + 3.0), t - h * 0.42)
    if heart < 2.6:
        return _glow(ctx, pick(ctx.pal["eye"], 0.75 - heart * 0.12), 1.0 - heart * 0.25)
    return pick(ctx.pal["void"], 0.5)


def _collar(ctx: Ctx):
    """Der hohe Kragen: dunkel, oben eine Kante aus Runen."""
    if ctx.face in ("front", "back") and ctx.t < 3:
        return _rune(ctx, _glyph(ctx.s, ctx.t, 51), "robe", 0.14)
    if ctx.face == "top":
        return pick(ctx.pal["robe"], 0.3)
    return _cloth(ctx, "robe", 0.3 if ctx.face == "front" else 0.36)


def _phylactery(ctx: Ctx):
    """Das Seelengefäß: ein Fläschchen mit Silberkappe, darin grünes Licht."""
    if rel_y(ctx) < 0.28 or ctx.face == "top":
        return pick(ctx.pal["silver"], 0.6 + _LIT[ctx.face])
    if ctx.face == "bottom":
        return pick(ctx.pal["silver"], 0.4)
    edge = ctx.s in (0, ctx.w - 1)
    col = pick(ctx.pal["eye"], 0.55 + (0.25 if ctx.s == 1 else 0.0) - (0.15 if edge else 0.0))
    return _glow(ctx, col, 0.85)


def _cape(ctx: Ctx):
    """Der Umhang: außen schwarzviolett mit Falten, innen grün gefüttert, unten zerschlissen."""
    face, s, t, h = ctx.face, ctx.s, ctx.t, ctx.h
    if face in ("front", "back", "west", "east") and t >= h - 7:
        rag = int(hash01(s, 0, 91) * 5.0 + hash01(s // 2, 0, 93) * 3.0)
        if t >= h - rag:
            return None
    if face == "front":
        return _cloth(ctx, "lining", 0.38 - rel_y(ctx) * 0.12)
    if face == "back":
        fold = math.sin(s * 0.9) * 0.06
        return pick(ctx.pal["robe"], 0.32 + fold - rel_y(ctx) * 0.08 + (hash01(ctx.u, ctx.v, 95) - 0.5) * 0.05)
    return pick(ctx.pal["robe"], 0.25)


def _face(ctx: Ctx):
    """Aschfahl und eingefallen: tiefe Augenhöhlen mit grün glühenden Augen, hohle Wangen, ein schmaler Mund."""
    face, s, t, w, h = ctx.face, ctx.s, ctx.t, ctx.w, ctx.h
    if face != "front":
        if face == "top":
            return pick(ctx.pal["hair"], 0.2)
        return pick(ctx.pal["skin"], 0.42 + _LIT[face] - rel_y(ctx) * 0.06)
    cx = (w - 1) / 2.0
    d = abs(s - cx)
    if t <= 2:
        return pick(ctx.pal["skin"], 0.22 + t * 0.06)                           # die Stirn im Schatten der Kapuze
    if t == 3:
        return pick(ctx.pal["skin"], 0.52 if 1.0 <= d <= 4.2 else 0.4)          # der Brauenwulst
    if 4 <= t <= 6 and 1.0 <= d <= 4.2:
        # tiefe Augenhöhlen, darin glühen die Augen
        if t == 5 and 2.0 <= d <= 3.0:
            return _glow(ctx, pick(ctx.pal["eye"], 0.98))
        if t in (4, 6) and 2.0 <= d <= 3.0:
            return _glow(ctx, pick(ctx.pal["eye"], 0.45), 0.6)
        return pick(ctx.pal["void"], 0.55)
    if 4 <= t <= 9 and d < 1.0:
        return pick(ctx.pal["skin"], 0.66 - (0.2 if t == 9 else 0.0))           # die lange, schmale Nase
    if t == 9 and d < 2.0:
        return pick(ctx.pal["skin"], 0.3)                                       # die Nasenflügel
    if t == 7 and 2.6 <= d <= 4.8:
        return pick(ctx.pal["skin"], 0.64)                                      # die Wangenknochen
    if 8 <= t <= 10 and 2.8 <= d <= 4.8:
        return pick(ctx.pal["skin"], 0.28)                                      # hohle Wangen
    if t == 11 and d < 1.8:
        return pick(ctx.pal["skin"], 0.2)                                       # ein schmaler, harter Mund
    v = 0.54 + (hash01(ctx.u, ctx.v, 81) - 0.5) * 0.08 - rel_y(ctx) * 0.08 - (0.06 if d > 4.6 else 0.0)
    return pick(ctx.pal["skin"], v)


def _beard(ctx: Ctx):
    """Ein dünner, langer Bart in dunklen Strähnen."""
    if ctx.face in ("top", "bottom"):
        return pick(ctx.pal["hair"], 0.3)
    v = 0.36 + (0.14 if ctx.s % 2 == 0 else 0.0) - rel_y(ctx) * 0.16 + _LIT[ctx.face]
    if rel_y(ctx) > 0.85 and ctx.s % 2 == 1:
        return None
    return pick(ctx.pal["hair"], v)


def _hood(ctx: Ctx):
    """Die Kapuze: schwarzviolett, die Kante ums Gesicht heller mit Silberstichen."""
    face = ctx.face
    if face == "bottom":
        return pick(ctx.pal["void"], 0.4)
    if face == "front" and ctx.cube.tag in ("side", "top"):
        return pick(ctx.pal["robe"], 0.56 + (hash01(ctx.u, ctx.v, 87) - 0.5) * 0.06)
    return _cloth(ctx, "robe", 0.4 + (0.04 if face == "top" else 0.0))


def _crown(ctx: Ctx):
    """Die Knochenzacken: elfenbein, zur Spitze dunkler."""
    v = 0.76 - (1.0 - rel_y(ctx)) * 0.42 + _LIT[ctx.face]
    return pick(ctx.pal["bone"], v)


def _sleeve(ctx: Ctx):
    return _cloth(ctx, "robe", 0.38)


def _pauldron(ctx: Ctx):
    """Ein Schädel auf der Schulter, der nach vorn blickt."""
    if ctx.face == "front":
        return _skull_face(ctx, True, 0.66)
    if ctx.face == "top":
        suture = abs(ctx.s - (ctx.w - 1) / 2.0) < 0.6 and ctx.t % 2 == 0
        return pick(ctx.pal["bone"], 0.5 if suture else 0.76)
    if ctx.face == "bottom":
        return pick(ctx.pal["bone"], 0.4)
    return pick(ctx.pal["bone"], 0.62 + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 101) - 0.5) * 0.08)


def _cuff(ctx: Ctx):
    """Der weite Ärmelsaum: eine Runenreihe, darunter zerschlissen; innen offen."""
    face, s, t, h = ctx.face, ctx.s, ctx.t, ctx.h
    if face == "bottom":
        return None
    if face == "top":
        return pick(ctx.pal["robe"], 0.2)
    if t >= h - 2 and hash01(s, t, 111 + len(face)) < 0.45:
        return None
    if 1 <= t <= 3:
        return _rune(ctx, _glyph(s + {"front": 0, "west": 20, "back": 40, "east": 60}[face], t - 1, 113), "robe", 0.16)
    return _cloth(ctx, "robe", 0.34)


def _hand(ctx: Ctx):
    """Die rechte Hand: aschfahl, lange Finger mit dunklen Fugen."""
    if ctx.face in ("front", "back", "west", "east") and rel_y(ctx) > 0.45 and ctx.s % 2 == 1:
        return pick(ctx.pal["skin"], 0.34)
    return pick(ctx.pal["skin"], 0.58 + _LIT[ctx.face] - rel_y(ctx) * 0.08)


def _bone_hand(ctx: Ctx):
    """Die linke Hand: nur noch Knochen, grün durchglüht."""
    s, t = ctx.s, ctx.t
    if ctx.face in ("front", "back", "west", "east"):
        if rel_y(ctx) > 0.4 and s % 2 == 1:
            return _glow(ctx, pick(ctx.pal["eye"], 0.5), 0.7)                   # zwischen den Fingern
        if t % 3 == 2:
            return pick(ctx.pal["bone"], 0.45)                                  # die Gelenke
    col = pick(ctx.pal["bone"], 0.72 + _LIT[ctx.face] - rel_y(ctx) * 0.1)
    return _glow(ctx, mix(col, pick(ctx.pal["eye"], 0.6), 0.25), 0.35)


def _staff(ctx: Ctx):
    """Der Stab: dunkles, knorriges Holz, die Maserung gewunden."""
    x, y, z = ctx.world
    grain = math.sin(y * 1.3 + (x + z) * 2.2) * 0.08
    v = 0.4 + grain + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 121) - 0.5) * 0.08
    if hash01(int(y * 2), 0, 123) < 0.08:
        v -= 0.18                                                               # ein Astloch
    return pick(ctx.pal["wood"], v)


def _bone(ctx: Ctx):
    return pick(ctx.pal["bone"], 0.64 + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 131) - 0.5) * 0.1)


def _staff_skull(ctx: Ctx):
    """Der gehörnte Schädel oben auf dem Stab: glühende Augenhöhlen; der Kiefer mit Zähnen."""
    if ctx.cube.tag == "jaw":
        if ctx.face == "front" and ctx.t == 0:
            return pick(ctx.pal["bone"], 0.82 if ctx.s % 2 == 0 else 0.4)
        return pick(ctx.pal["bone"], 0.55 + _LIT[ctx.face])
    if ctx.face == "front":
        return _skull_face(ctx, True, 0.7)
    if ctx.face == "bottom":
        return pick(ctx.pal["void"], 0.5)
    return pick(ctx.pal["bone"], 0.64 + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 141) - 0.5) * 0.08)


def _horn(ctx: Ctx):
    """Die Hörner: dunkel, mit Rillen, zur Spitze heller."""
    ridge = 0.1 if ctx.t % 2 == 0 else 0.0
    up = 1.0 - rel_y(ctx)
    v = 0.3 + ridge + _LIT[ctx.face] + (up * 0.25 if ctx.cube.tag == "tip" else 0.0)
    return pick(ctx.pal["horn"], v)


def _flame(ctx: Ctx):
    """Das grüne Feuer: innen fast weiß, außen grün, oben dunkler – alles leuchtet."""
    if ctx.face == "bottom":
        return None
    cx = (ctx.w - 1) / 2.0
    d = abs(ctx.s - cx) / max(1.0, ctx.w / 2.0)
    up = rel_y(ctx)
    v = 0.9 - d * 0.45 - (1.0 - up) * (0.3 if ctx.cube.tag == "tip" else 0.15) + (hash01(ctx.u, ctx.v, 151) - 0.5) * 0.1
    return _glow(ctx, pick(ctx.pal["flame"], v))


def _trousers(ctx: Ctx):
    return pick(ctx.pal["robe"], 0.18 + _LIT[ctx.face] + (hash01(ctx.u, ctx.v, 161) - 0.5) * 0.05)


def _boot(ctx: Ctx):
    v = 0.3 + _LIT[ctx.face] + (0.22 if ctx.face == "top" and ctx.s == 1 else 0.0)
    return pick(ctx.pal["leather"], v)


def materials(variant: str) -> dict:
    return {"trousers": _trousers, "boot": _boot, "robe_torso": _robe_torso, "robe_skirt": _robe_skirt, "belt": _belt,
            "buckle": _buckle, "ribcage": _ribcage, "collar": _collar, "phylactery": _phylactery, "cape": _cape, "face": _face,
            "beard": _beard, "hood": _hood, "crown": _crown, "sleeve": _sleeve, "pauldron": _pauldron, "cuff": _cuff,
            "hand": _hand, "bone_hand": _bone_hand, "staff": _staff, "bone": _bone, "staff_skull": _staff_skull, "horn": _horn,
            "flame": _flame}
