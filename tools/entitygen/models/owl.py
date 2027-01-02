"""
Eule (2.5.4): der Uhu – rund und gedrungen, ein großer Kopf mit hellem Gesichtsschleier, riesigen orangen Augen und zwei
Federohren, ein kleiner, schwarzer Hakenschnabel; das Gefieder braun und ocker mit dunklen Längsstrichen, die Flügel breit und
gebändert, die Läufe befiedert, die Krallen schwarz. Dazu die Schneeeule: weiß mit schwarzbraunen Tupfen, gelbe Augen, keine
Federohren (das Modell blendet sie aus).

Knochen (für OwlModel in Java): body (mit head → tufts, eyes, lids; wing_l → wing_l_tip, wing_r → wing_r_tip; tail), die Beine
left_leg, right_leg. Ruhehaltung: Flügel ausgebreitet, der Leib waagrecht (Gleitflug); zum Sitzen richtet das Modell sie auf.
"""
from __future__ import annotations

from ..geometry import Model
from ..paint import Ctx, hash01, hexc, pick, rel_y

PALETTES = {
    "eagle_owl": {
        "plume": [hexc(c) for c in ("#3a2614", "#563a1e", "#74512a", "#93693a", "#b0864e", "#c9a46a")],
        "light": [hexc(c) for c in ("#8a6a42", "#a8865a", "#c2a274", "#d6b98e", "#e6cea8", "#f2e2c4")],
        "streak": [hexc(c) for c in ("#140c06", "#22160c", "#332214", "#45301c")],
        "disc": [hexc(c) for c in ("#6a4c2c", "#8c6a44", "#ac8a60", "#c6a67c", "#dcc29c")],
        "iris": [hexc(c) for c in ("#5a1a02", "#a2400a", "#d86a14", "#f4902a", "#ffb850")],
        "beak": [hexc(c) for c in ("#0a0a0c", "#18181c", "#2a2a30", "#40404a")],
        "claw": [hexc(c) for c in ("#0c0c0e", "#1c1c20", "#2e2e34")],
    },
    "snowy_owl": {
        "plume": [hexc(c) for c in ("#b8bcc0", "#cfd2d6", "#e2e4e7", "#eff0f2", "#f8f9fa", "#ffffff")],
        "light": [hexc(c) for c in ("#c8cbd0", "#dcdee2", "#eceef0", "#f6f7f8", "#fbfbfc", "#ffffff")],
        "streak": [hexc(c) for c in ("#1c1814", "#2c2620", "#3e3630", "#544a42")],
        "disc": [hexc(c) for c in ("#d4d6d9", "#e4e6e8", "#f0f1f2", "#f8f8f9", "#ffffff")],
        "iris": [hexc(c) for c in ("#6a5000", "#b08a06", "#e0b814", "#f8d430", "#fff070")],
        "beak": [hexc(c) for c in ("#0a0a0c", "#18181c", "#2a2a30", "#40404a")],
        "claw": [hexc(c) for c in ("#0c0c0e", "#1c1c20", "#2e2e34")],
    },
}

_LIT = {"top": 0.08, "front": 0.03, "west": 0.0, "east": -0.02, "back": -0.04, "bottom": -0.1}


def build() -> Model:
    m = Model("owl", 64, 48)
    m.tex_res = 2
    # Leib: rund und gedrungen (in der Ruhehaltung waagrecht wie im Flug)
    m.bone("body", pivot=(0, 18.0, 0))
    m.cube("body", (-2.6, -2.4, -3.6), (5.2, 4.8, 7.0), "body")
    m.cube("body", (-2.2, -1.9, -4.4), (4.4, 4.0, 0.9), "breast")               # die Brust
    m.bone("head", "body", pivot=(0, -1.2, -3.5))
    m.cube("head", (-2.4, -4.4, -3.3), (4.8, 4.6, 3.7), "head")                   # der große, runde Kopf
    m.cube("head", (-2.25, -4.15, -3.55), (4.5, 4.1, 0.3), "disc")                # der Gesichtsschleier
    m.bone("eyes", "head", pivot=(0, 0, 0))
    m.cube("eyes", (-1.85, -3.35, -3.72), (1.4, 1.4, 0.2), "eye")                 # die Augen
    m.cube("eyes", (0.45, -3.35, -3.72), (1.4, 1.4, 0.2), "eye")
    m.bone("lids", "head", pivot=(0, 0, 0))
    m.cube("lids", (-1.85, -3.35, -3.74), (1.4, 1.4, 0.2), "lid")                 # geschlossen (beim Dösen)
    m.cube("lids", (0.45, -3.35, -3.74), (1.4, 1.4, 0.2), "lid")
    m.cube("head", (-0.38, -2.25, -3.95), (0.76, 1.05, 0.7), "beak")              # der kleine Hakenschnabel
    m.bone("tufts", "head", pivot=(0, -4.4, -1.6))
    m.cube("tufts", (1.0, -1.9, -0.6), (0.9, 2.0, 0.8), "tuft")                   # die Federohren
    m.cube("tufts", (-1.9, -1.9, -0.6), (0.9, 2.0, 0.8), "tuft")
    # Flügel: breit und gerundet
    m.bone("wing_l", "body", pivot=(2.5, -1.9, -2.2))
    m.cube("wing_l", (0, -0.3, -0.6), (5.4, 0.6, 5.2), "wing")
    m.bone("wing_l_tip", "wing_l", pivot=(5.4, 0, 0))
    m.cube("wing_l_tip", (0, -0.25, -0.4), (5.6, 0.5, 4.6), "wing_tip")
    m.bone("wing_r", "body", pivot=(-2.5, -1.9, -2.2))
    m.cube("wing_r", (-5.4, -0.3, -0.6), (5.4, 0.6, 5.2), "wing")
    m.bone("wing_r_tip", "wing_r", pivot=(-5.4, 0, 0))
    m.cube("wing_r_tip", (-5.6, -0.25, -0.4), (5.6, 0.5, 4.6), "wing_tip")
    # kurzer, gebänderter Schwanz
    m.bone("tail", "body", pivot=(0, -1.3, 3.2))
    m.cube("tail", (-2.0, -0.3, -0.4), (4.0, 0.6, 3.0), "tail")
    # befiederte Läufe mit schwarzen Krallen
    for side, sx in (("left", 1), ("right", -1)):
        m.bone(f"{side}_leg", pivot=(1.15 * sx, 20.2, -0.6))
        m.cube(f"{side}_leg", (-0.65, 0, -0.65), (1.3, 3.2, 1.3), "leg")
        m.cube(f"{side}_leg", (-0.9, 3.4, -1.4), (1.8, 0.4, 1.7), "talon")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _snowy(ctx: Ctx) -> bool:
    return ctx.params.get("variant") == "snowy_owl"


def _plume(ctx: Ctx, key: str, v: float) -> tuple:
    return pick(ctx.pal[key], v + _LIT[ctx.face] + (hash01(ctx.u, ctx.v // 2, 727) - 0.5) * 0.1)


def _streaked(ctx: Ctx, key: str, v: float, density: float = 0.22) -> tuple:
    """Gefieder mit dunklen Längsstrichen (Uhu) bzw. Tupfen (Schneeeule)."""
    if _snowy(ctx):
        if hash01(ctx.u // 2, ctx.v // 2, 331) < density * 0.6 and (ctx.u + ctx.v) % 2 == 0:
            return pick(ctx.pal["streak"], 0.4)
        return _plume(ctx, key, v)
    if hash01(ctx.u // 2, ctx.v // 3, 331) < density and ctx.u % 3 != 0:
        return pick(ctx.pal["streak"], 0.35 + hash01(ctx.u, ctx.v, 12) * 0.3)
    return _plume(ctx, key, v)


def _body(ctx: Ctx):
    if ctx.face == "bottom":
        return _streaked(ctx, "light", 0.6, 0.18)                              # der helle Bauch
    if ctx.face == "top":
        return _streaked(ctx, "plume", 0.5, 0.3)
    return _streaked(ctx, "plume" if rel_y(ctx) < 0.5 else "light", 0.55)


def _breast(ctx: Ctx):
    return _streaked(ctx, "light", 0.62, 0.26)


def _head(ctx: Ctx):
    if ctx.face == "bottom":
        return _streaked(ctx, "light", 0.62)
    return _streaked(ctx, "plume", 0.58, 0.26)


def _disc(ctx: Ctx):
    """Der Gesichtsschleier: hell, mit einem dunklen Rand außen."""
    if ctx.face != "front":
        return _plume(ctx, "plume", 0.5)
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if rs < 0.06 or rs > 0.94 or rt > 0.94:
        return pick(ctx.pal["streak"], 0.5)
    # über dem Schnabel eine helle Stirnzeichnung
    if 0.42 < rs < 0.58 and rt < 0.45:
        return pick(ctx.pal["light"], 0.9)
    return pick(ctx.pal["disc"], 0.55 + (hash01(ctx.u, ctx.v, 41) - 0.5) * 0.12)


def _eye(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    if ctx.face != "front":
        return pick(ctx.pal["streak"], 0.4)
    d = ((rs - 0.5) ** 2 + (rt - 0.5) ** 2) ** 0.5
    if d < 0.2:
        if rs < 0.42 and rt < 0.42:
            return (240, 240, 240, 255)                                        # das Glanzlicht
        return pick(ctx.pal["streak"], 0.0)                                    # die Pupille
    if d < 0.46:
        return pick(ctx.pal["iris"], 0.55 + (0.5 - d) * 0.6)
    return pick(ctx.pal["streak"], 0.2)                                        # der dunkle Lidrand


def _lid(ctx: Ctx):
    """Das geschlossene Auge: Federn des Schleiers, darin ein dunkler, leicht gebogener Lidspalt."""
    if ctx.face != "front":
        return pick(ctx.pal["disc"], 0.5)
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    slit = 0.55 + (rs - 0.5) ** 2 * 0.6
    if abs(rt - slit) < 0.09 and 0.12 < rs < 0.88:
        return pick(ctx.pal["streak"], 0.1)
    return pick(ctx.pal["disc"], 0.62 + (hash01(ctx.u, ctx.v, 43) - 0.5) * 0.1)


def _beak(ctx: Ctx):
    v = 0.45 + _LIT[ctx.face]
    if ctx.face == "front":
        v += 0.12
    return pick(ctx.pal["beak"], v)


def _tuft(ctx: Ctx):
    if ctx.face in ("front", "back") and ctx.s % 2 == 0:
        return pick(ctx.pal["streak"], 0.4)
    return _plume(ctx, "plume", 0.42)


def _bands(ctx: Ctx, base: str, v: float, period: float, axis: int) -> tuple:
    """Gebänderte Schwungfedern (dunkle Querbinden)."""
    k = (ctx.local[axis] / period) % 1.0
    if k < 0.28:
        return pick(ctx.pal["streak"], 0.42) if not _snowy(ctx) else _streaked(ctx, base, v, 0.35)
    return _plume(ctx, base, v)


def _wing(ctx: Ctx):
    if ctx.face == "bottom":
        return _streaked(ctx, "light", 0.62, 0.12)
    if ctx.face == "top":
        return _streaked(ctx, "plume", 0.52, 0.32)
    return _plume(ctx, "plume", 0.4)


def _wing_tip(ctx: Ctx):
    if ctx.face == "bottom":
        return _bands(ctx, "light", 0.6, 1.4, 0)
    if ctx.face == "top":
        return _bands(ctx, "plume", 0.5, 1.4, 0)
    return _plume(ctx, "plume", 0.38)


def _tail(ctx: Ctx):
    if ctx.face in ("top", "bottom"):
        return _bands(ctx, "plume" if ctx.face == "top" else "light", 0.5, 1.0, 2)
    return _plume(ctx, "plume", 0.4)


def _leg(ctx: Ctx):
    """Befiedert bis auf die Zehen."""
    return _plume(ctx, "light", 0.58 + (0.06 if ctx.t % 2 == 0 else 0.0))


def _talon(ctx: Ctx):
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    if ctx.face in ("top", "front") and any(abs(rs - f) < 0.12 for f in (0.18, 0.5, 0.82)):
        return pick(ctx.pal["claw"], 0.5)
    return _plume(ctx, "light", 0.5)


def materials(variant: str) -> dict:
    return {"body": _body, "breast": _breast, "head": _head, "disc": _disc, "eye": _eye, "lid": _lid, "beak": _beak, "tuft": _tuft, "wing": _wing,
            "wing_tip": _wing_tip, "tail": _tail, "leg": _leg, "talon": _talon}
