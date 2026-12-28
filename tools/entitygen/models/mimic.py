"""
Mimik (3.4.1): eine Truhe, die beißt. Die Truhe selbst ist die Truhe von Minecraft (MimicRenderer zeichnet ihr Modell mit
ihrer Textur – so gleicht die schlafende Mimik jeder anderen Truhe aufs Haar); dieses Modell ist nur das, was in ihr steckt
und unter ihr hervorkommt: das rote Zahnfleisch als Boden des Mauls mit einer Reihe gelblicher Zähne am Rand, die lange
Zunge mit gespaltener Spitze, unter dem Deckel der gefurchte Gaumen mit der oberen Zahnreihe und zwei glühenden gelben
Augen mit Schlitzpupillen – und vier kurze, krumme Beine mit Krallen, auf denen sie losrennt.

Die Lage folgt der Truhe von Minecraft (in Modellkoordinaten, y nach unten, Boden bei 24): der Unterteil reicht von y 14
bis 24 (x und z -7..7), der Deckel von y 10 bis 15 mit dem Scharnier hinten oben (y 15, z 7); vorn ist -z.

Knochen (für MimicModel in Java): body (hebt sich auf den Beinen) → lid (wie der Deckel der Truhe), tongue → tongue_mid →
tongue_tip; body → <seite>_<vorn|hinten>_leg (left_front_leg …). Die Zähne sind eigene Knochen (teeth, am Deckel lid_teeth): Als Truhe
darf man sie nicht sehen, auch nicht durch den Spalt, durch den sie sich verrät (seit 1.1.4). Und nichts reicht bis an die Wände der
Truhe (x und z ±7): Lagen die Zähne genau in ihrer Vorderseite, schimmerten sie durch das Holz.
"""
from __future__ import annotations

import math

from ..geometry import Model
from ..paint import Ctx, hash01, mix, noise3, pick, ramp

PALETTES = {
    "mimic": {
        "flesh": ramp("#2a0507", "#d65a50"), "tooth": ramp("#5c4a26", "#f6efd6"), "eye": ramp("#4a2c00", "#fff07a"),
        "tongue": ramp("#3c0912", "#f0848a"), "leg": ramp("#1c0b09", "#86453a"), "claw": ramp("#120b08", "#d8c8a6"),
    },
}

# die Zähne: unten (auf dem Rand des Unterteils, nach oben) und oben (am Rand des Deckels, nach unten), versetzt
LOWER_FRONT = (-6.4, -4.5, -2.6, -0.6, 1.4, 3.3, 5.2)
UPPER_FRONT = (-5.45, -3.55, -1.6, 0.4, 2.35, 4.25)
LOWER_SIDE = (-4.6, -2.2, 0.2, 2.6)
UPPER_SIDE = (-11.3, -8.9, -6.5, -4.1)


def build() -> Model:
    m = Model("mimic", 128, 64)
    m.tex_res = 2
    m.world_faces = True
    m.bone("body")
    # der Boden des Mauls: Zahnfleisch knapp über dem Unterteil der Truhe (dessen Oberseite bei y 14 liegt)
    m.cube("body", (-6.7, 13.7, -6.7), (13.4, 0.2, 13.4), "gums")
    m.bone("teeth", "body")
    for i, x in enumerate(LOWER_FRONT):
        h = 1.6 + 0.35 * hash01(i, 901)
        m.cube("teeth", (x, 13.9 - h, -6.8), (1.2, h, 0.9), "tooth")
    for sx in (-1, 1):
        for i, z in enumerate(LOWER_SIDE):
            h = 1.3 + 0.35 * hash01(i, sx, 902)
            m.cube("teeth", (5.8 if sx > 0 else -6.8, 13.9 - h, z), (1.0, h, 1.1), "tooth")

    # die Zunge: liegt hinten im Maul und hängt vorn heraus (drei Glieder, die Spitze gespalten)
    m.bone("tongue", "body", pivot=(0, 13.35, 4.5))
    m.cube("tongue", (-2.2, -0.55, -6.0), (4.4, 1.1, 6.0), "tongue")
    m.bone("tongue_mid", "tongue", pivot=(0, 0, -6.0))
    m.cube("tongue_mid", (-1.95, -0.5, -5.0), (3.9, 1.0, 5.0), "tongue")
    m.bone("tongue_tip", "tongue_mid", pivot=(0, 0, -5.0))
    m.cube("tongue_tip", (-1.7, -0.45, -4.0), (3.4, 0.9, 4.0), "tongue_tip")

    # der Deckel (Scharnier hinten oben wie bei der Truhe): darunter der Gaumen, die obere Zahnreihe und zwei Augen
    m.bone("lid", "body", pivot=(0, 15, 7))
    m.cube("lid", (-6.8, 0.1, -13.8), (13.6, 0.2, 13.6), "palate")
    m.bone("lid_teeth", "lid")
    for i, x in enumerate(UPPER_FRONT):
        h = 1.7 + 0.35 * hash01(i, 903)
        m.cube("lid_teeth", (x, 0.3, -13.8), (1.15, h, 0.9), "tooth")
    for sx in (-1, 1):
        for i, z in enumerate(UPPER_SIDE):
            h = 1.35 + 0.3 * hash01(i, sx, 904)
            m.cube("lid_teeth", (5.8 if sx > 0 else -6.8, 0.3, z), (1.0, h, 1.1), "tooth")
    for x in (-4.6, 1.8):
        m.cube("lid", (x, 0.3, -10.6), (2.8, 0.55, 2.8), "eye")

    # vier kurze, krumme Beine unter den Ecken (in Java nach der Höhe gestreckt: eingezogen unsichtbar)
    for side, sx in (("left", 1), ("right", -1)):
        for part, sz in (("front", -1), ("hind", 1)):
            name = f"{side}_{part}_leg"
            m.bone(name, "body", pivot=(5.0 * sx, 24, 5.0 * sz), rotation=(0, 0, -14 * sx))
            m.cube(name, (-1.3, 0.0, -1.3), (2.6, 4.2, 2.6), "leg")
            m.cube(name, (-1.6, 4.0, -2.3), (3.2, 1.0, 3.6), "foot")
    return m


# =============================================================================================
# Bemalung
# =============================================================================================

def _gums(ctx: Ctx):
    """Der Boden des Mauls: feuchtes, dunkelrotes Fleisch, hinten (zum Schlund) fast schwarz, mit hellen, nassen Glanzflecken."""
    if ctx.face != "top":
        return pick(ctx.pal["flesh"], 0.2)
    x, _, z = ctx.world
    v = 0.36 + (noise3(x * 0.5, 0.0, z * 0.5, 911) - 0.5) * 0.25 - max(0.0, z - 1.0) * 0.05
    if math.hypot(x, z - 4.6) < 2.6:
        v -= 0.25                                                   # der Schlund
    if noise3(x * 1.3, 1.0, z * 1.3, 912) > 0.8:
        v += 0.22                                                   # nasse Glanzflecken
    return pick(ctx.pal["flesh"], v)


def _palate(ctx: Ctx):
    """Der Gaumen unter dem Deckel: dunkelrot, quer gefurcht, in der Mitte eine Längsrinne."""
    if ctx.lface != "bottom":
        return pick(ctx.pal["flesh"], 0.2)
    lx, _, lz = ctx.local
    v = 0.48 + (noise3(lx * 0.6, 3.0, lz * 0.6, 913) - 0.5) * 0.2
    if (lz % 1.6) < 0.45:
        v -= 0.16                                                   # die Querfurchen
    if abs(lx) < 0.45:
        v -= 0.2                                                    # die Rinne
    return pick(ctx.pal["flesh"], v + 0.1)


def _tooth(ctx: Ctx):
    """Elfenbeingelbe Zähne, zur Spitze heller, an der Wurzel bräunlich, jeder ein wenig anders."""
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    tip = rt if ctx.cube.bone.name == "lid_teeth" else 1.0 - rt        # 1 = Spitze (oben hängen sie, unten stehen sie)
    if ctx.lface in ("top", "bottom"):
        return pick(ctx.pal["tooth"], 0.75)
    v = 0.42 + tip * 0.5 + (hash01(ctx.cube.origin[0], ctx.cube.origin[2], 914) - 0.5) * 0.12
    if (ctx.s + 0.5) / max(ctx.w, 1) > 0.7:
        v -= 0.1                                                    # eine Seite im Schatten
    return pick(ctx.pal["tooth"], v)


def _eye(ctx: Ctx):
    """Unten (bei offenem Deckel nach vorn): gelb glühende Iris mit senkrechter Schlitzpupille und dunklem Rand."""
    if ctx.lface != "bottom":
        return pick(ctx.pal["flesh"], 0.15)
    rs = (ctx.s + 0.5) / max(ctx.w, 1)
    rt = (ctx.t + 0.5) / max(ctx.h, 1)
    r = math.hypot(rs - 0.5, rt - 0.5)
    if r > 0.5:
        return pick(ctx.pal["flesh"], 0.12)
    if r > 0.42:
        return pick(ctx.pal["eye"], 0.05)                           # der dunkle Rand
    if abs(rs - 0.5) < 0.09 and r < 0.4:
        return pick(ctx.pal["leg"], 0.0)                            # die Schlitzpupille (bei offenem Deckel senkrecht)
    col = pick(ctx.pal["eye"], 0.95 - r * 0.9)
    ctx.glow = col
    return col


def _tongue(ctx: Ctx):
    """Die Zunge: rosarot mit dunkler Mittelfurche und feinen Papillen, unten dunkler."""
    lx, _, lz = ctx.local
    if ctx.lface == "bottom":
        return pick(ctx.pal["tongue"], 0.3)
    v = 0.6 + (noise3(lx * 1.1, 2.0, lz * 1.1 + ctx.cube.origin[2], 915) - 0.5) * 0.18
    if ctx.lface == "top" and abs(lx) < 0.35:
        v -= 0.25
    if hash01(ctx.u, ctx.v, 916) > 0.86:
        v += 0.12
    return pick(ctx.pal["tongue"], v)


def _tongue_tip(ctx: Ctx):
    """Die Spitze: vorn gespalten (eine Kerbe), zum Ende dunkler."""
    lx, _, lz = ctx.local
    if lz < -2.6 and abs(lx) < 0.55:
        return None
    if lz < -2.6 and ctx.lface == "front" and abs(lx) < 0.6:
        return None
    out = _tongue(ctx)
    return mix(out, pick(ctx.pal["tongue"], 0.2), max(0.0, -lz - 2.0) * 0.12)


def _leg(ctx: Ctx):
    """Krumme Beine: dunkles Fleisch mit hellen Gelenkringen."""
    lx, ly, lz = ctx.local
    v = 0.38 + (noise3(lx * 0.8, ly * 0.8, lz * 0.8, 917) - 0.5) * 0.2
    if 1.6 < ly < 2.2:
        v += 0.2                                                    # das Gelenk
    return pick(ctx.pal["leg"], v)


def _foot(ctx: Ctx):
    """Der Fuß mit drei Krallen vorn."""
    lx, _, lz = ctx.local
    if lz < -1.2 and ctx.lface in ("top", "front") and int((lx + 1.6) / 1.07) % 2 == 0:
        return pick(ctx.pal["claw"], 0.75)
    return pick(ctx.pal["leg"], 0.22 + (hash01(ctx.u, ctx.v, 918) - 0.5) * 0.08)


def materials(variant: str) -> dict:
    return {"gums": _gums, "palate": _palate, "tooth": _tooth, "eye": _eye, "tongue": _tongue, "tongue_tip": _tongue_tip,
            "leg": _leg, "foot": _foot}
