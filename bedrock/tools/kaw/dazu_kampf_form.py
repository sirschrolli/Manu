"""Die Waffen und Werkzeuge aus dazu_kampf in 3D: Formen und ihre Bilder (64 × 64, dazu eine Ebene Licht).

Gebaut wie die Speere der Java-Mod (tools/boss_spears.py): senkrecht um x = z = 8, der Griff unten, aus Quadern, gebogenen Strängen und Klingen aus Stufen, deren
Bild dem Umriss folgt. `model(name)` gibt das Modell für die Hand, wie es die Java-Mod in ihren Dateien stehen hätte – gehalten wie die vorhandenen
Schwerter, Werkzeuge und Speere –, und die beiden Bilder."""
from __future__ import annotations

import math

from .dazu_art import ANODE, BRONZE, RUBY, SAPPHIRE, TITANIUM
from .dazu_kampf_art import ASH, GOLD, NAVY, NIGHT_LEATHER, OAK, PATINA, SILVER, WINE

from boss_spears import Atlas, Blade, bevel, facets, grain, leather, lid, lv, ring  # noqa: E402  (tools der Java-Mod, siehe dazu_art)
from armory_textures import h01  # noqa: E402
from monster_gear_models import Shape  # noqa: E402

RUBY_LIGHT = [(90, 6, 20, 255), (150, 14, 34, 255), (214, 34, 52, 255), (255, 74, 72, 255), (255, 134, 108, 255), (255, 204, 164, 255), (255, 246, 226, 255)]
SAPPHIRE_LIGHT = [(10, 40, 130, 255), (22, 74, 196, 255), (44, 120, 242, 255), (92, 170, 255, 255), (150, 212, 255, 255), (206, 238, 255, 255), (250, 254, 255, 255)]


# ------------------------------------------------------------------------------------------------ Muster
def edged(scale, left=4.9, right=3.4, spot=None):
    """Eine geschliffene Klinge: die Schneiden hell, davor eine feine Kante, links im Licht, rechts im Schatten, dazwischen lange Schliffspuren;
    `spot(seite, höhe, x, y)` malt darüber."""
    def rule(d, side, t, x, y):
        if spot and d and (color := spot(side, t, x, y)) is not None:
            return color
        if d <= 1:
            return lv(scale, 2 if d == 0 else 6 if side < 0 or t > .9 else 5)
        if d == 2:
            return lv(scale, 5.2 if side < 0 else 2.6)
        mark = h01(x, (y + int(h01(x, 1, 17) * 7)) // 7, 17)
        return lv(scale, (left if side < 0 else right) + (-.8 if mark < .18 else .8 if mark > .82 else 0))
    return rule


def verdigris(side, t, x, y):
    """Grünspan, wo man nicht hinkommt: am Fuß der Klinge."""
    if t < .3 and abs(side) < .75 and h01(x, y, 5) < .55 - t * 1.6:
        return lv(PATINA, 3 + 2 * h01(x, y, 6))


def strip(scale, base=4.0):
    """Die schmale Seite einer Klinge."""
    return lambda x, y, w, h: lv(scale, base - x * 1.4 - (y % 6 == 0))


def tinted(x, y, w, h):
    """Angelaufenes Titan: quer von Violett nach Rosé, oben der Glanz."""
    return lv(ANODE, 1.6 + 3.2 * (1 - x / max(1, w - 1)) + (1.2 if y == 0 else -1.2 if y == h - 1 else 0))


def forged(scale, seed=3):
    """Ein geschmiedeter Kopf: oben Licht, unten Schatten, dazwischen Hammerspuren."""
    def rule(x, y, w, h):
        if y == 0 or x == 0:
            return lv(scale, 5.6)
        if y == h - 1 or x == w - 1:
            return lv(scale, 1.8)
        dent = h01((x + y // 2 % 2) // 2, y // 2, seed)
        return lv(scale, 4 - 1.2 * y / h + (-1 if dent < .25 else 1 if dent > .82 else 0))
    return rule


def arm(scale, tip=None):
    """Der Arm einer Spitzhacke (oben die Spitze): blank gestoßen, dahinter ein Schmiedegrat."""
    def rule(x, y, w, h):
        t = y / max(1, h - 1)
        if tip and t < .3:
            return lv(tip, 5.6 - t * 9 - (1 if x == w - 1 else 0))
        if t < .14:
            return lv(scale, 6)
        level = 4.6 - 1.4 * t + (1 if x == 0 else -1.3 if x == w - 1 else 0)
        return lv(scale, level + (-1 if h01(x // 2, y // 2, 31) < .22 else 0) - (1.6 if t < .2 else 0))
    return rule


# ------------------------------------------------------------------------------------------------ Bausteine
def hilt(s, y0, y1, top="metal_top", half=.62) -> None:
    s.box(8 - half, y0, 8 - half, 8 + half, y1, 8 + half, "grip", cap=top)


def handle(s, top, foot=-3.4) -> None:
    """Der Stiel eines Werkzeugs: Kappe am Fuß, Wicklung, Holz."""
    ring(s, foot, .8, .72, "metal", "metal_top")
    s.box(7.48, foot + .8, 7.48, 8.52, top, 8.52, "handle", side="handle_side", cap="metal_top")
    s.box(7.34, foot + 1.1, 7.34, 8.66, foot + 5.5, 8.66, "grip", cap="metal_top")


TOOL = {"handle": (0, 0, 4, 40), "handle_side": (4, 0, 8, 40), "grip": (8, 0, 13, 17), "metal": (13, 0, 21, 5), "metal_top": (21, 0, 27, 6),
        "band": (13, 5, 21, 9), "socket": (8, 17, 16, 27), "head": (28, 0, 52, 26), "head_edge": (52, 0, 54, 26), "edge": (54, 0, 57, 26), "edge_side": (57, 0, 59, 26),
        "arm": (28, 26, 36, 50), "arm_edge": (36, 26, 39, 50), "back": (16, 17, 26, 27)}


def tool_atlas(wood, wrap, metal, tip=None) -> Atlas:
    a = Atlas(TOOL)
    a.paint("handle", grain(wood, 11, 2))
    a.paint("handle_side", grain(wood, 13, 1))
    a.paint("grip", leather(wrap, metal))
    a.paint("metal", bevel(metal))
    a.paint("metal_top", lid(metal))
    a.paint("band", tinted if tip else bevel(PATINA, 3.6))
    a.paint("socket", forged(metal, 7))
    a.paint("back", forged(metal, 9))
    a.paint("head_edge", strip(metal, 4.4))
    a.paint("edge", lambda x, y, w, h: lv(tip or metal, 6 - x * (1.1 if tip else .8) - (0 if y % 7 else 1)))
    a.paint("edge_side", strip(tip or metal, 5))
    a.paint("arm", arm(metal, tip))
    a.paint("arm_edge", lambda x, y, w, h: lv(metal, 4.2 - x - 1.6 * y / h + (1 if y < 3 else 0)))
    return a


def crescent(scale, seed):
    """Das Blatt einer Axt (links die Schneide): Schliff, dunkle Kante, Hammerspuren, eine Zierrille entlang der Schneide."""
    def rule(x, y, w, h):
        u, v = x / (w - 1), 2 * y / (h - 1) - 1
        u -= .06 * v * v
        if u < .16:
            return lv(scale, 6 if u < .06 else 5.2)
        if u < .22:
            return lv(scale, 1.8)
        groove = u - .52 - .12 * v * v
        if abs(groove) < .035:
            return lv(scale, 1.4)
        if 0 < groove < .09:
            return lv(scale, 5.8)
        dent = h01((x + y // 2 % 2) // 2, y // 2, seed)
        return lv(scale, (4.4 if u < .5 else 3.6) - v * .5 + (-1 if dent < .22 else 1 if dent > .84 else 0))
    return rule


def slab(s, x0, y0, x1, y1, z0, z1, frame, region="head", side="head_edge") -> None:
    """Ein Quader aus dem Blatt: Er zeigt den Ausschnitt, der zu seiner Lage im Rahmen gehört."""
    u0, v0, u1, v1 = s.r(region)
    fx, fy, fw, fh = frame[0], frame[3], frame[2] - frame[0], frame[3] - frame[1]
    s.box(x0, y0, z0, x1, y1, z1, (u0 + (u1 - u0) * (x0 - fx) / fw, v0 + (v1 - v0) * (fy - y1) / fh, u0 + (u1 - u0) * (x1 - fx) / fw, v0 + (v1 - v0) * (fy - y0) / fh),
          side=side, cap=side)


# ------------------------------------------------------------------------------------------------ Bronze
def bronze_sword():
    """Ein Vollgriffschwert: Der Griff geht in bronzene Schultern über, die die Klinge umfassen; darauf Nieten. Die Klinge schwingt wie ein Weidenblatt."""
    a = Atlas({"grip": (0, 0, 5, 17), "metal": (5, 0, 13, 5), "metal_top": (13, 0, 19, 6), "shoulder": (5, 6, 23, 16), "rivet": (0, 17, 3, 20), "rib": (0, 20, 3, 60),
               "blade": (24, 0, 42, 60), "blade_edge": (42, 0, 45, 60)})
    s = Shape(a.uv())
    ring(s, -3.9, .5, .8, "metal", "metal_top")
    ring(s, -3.4, .9, 1.15, "metal", "metal_top")
    hilt(s, -2.5, 1.9)
    ring(s, -.6, .4, .74, "metal", "metal_top")
    frame = (5.7, 1.7, 10.3, 4.6)
    for x, y0, y1, half in ((8, 1.7, 2.4, .95), (8, 2.4, 3.1, 1.55), (8, 3.1, 3.8, 2.1)):
        slab(s, x - half, y0, x + half, y1, 7.25, 8.75, frame, "shoulder", "metal")
    for x0, x1 in ((5.7, 6.9), (9.1, 10.3)):
        slab(s, x0, 3.6, x1, 4.6, 7.3, 8.7, frame, "shoulder", "metal")
    for x in (6.75, 7.75, 8.75):
        s.box(x, 3.05 if x != 7.75 else 2.55, 7.05, x + .5, 3.55 if x != 7.75 else 3.05, 8.95, "rivet")
    leaf = Blade([(3.8, 4.9, 1.45, 0), (4.9, 6.2, 1.2, 0), (6.2, 7.8, 1.12, 0), (7.8, 9.3, 1.22, 0), (9.3, 10.7, 1.4, 0), (10.7, 12.1, 1.58, 0), (12.1, 13.6, 1.66, 0),
                  (13.6, 14.8, 1.52, 0), (14.8, 15.9, 1.28, 0), (15.9, 16.8, 1.0, 0), (16.8, 17.6, .7, 0), (17.6, 18.3, .42, 0), (18.3, 18.8, .18, 0)])
    leaf.plates(s, "blade", 7.7, 8.3, "blade_edge")
    s.box(7.8, 4.2, 7.56, 8.2, 16.4, 8.44, "rib")
    a.paint("grip", leather(WINE, BRONZE))
    a.paint("metal", bevel(BRONZE))
    a.paint("metal_top", lid(BRONZE))
    a.paint("shoulder", lambda x, y, w, h: lv(BRONZE, 5.6 if y == 0 else 1.8 if y == h - 1 else 4.4 - abs(x - w * .4) / w * 3 - (1 if (x + y) % 5 == 0 else 0)))
    a.paint("rivet", lambda x, y, w, h: lv(PATINA, 6 if x + y == 0 else 4 - (x + y) * .6))
    a.paint("rib", lambda x, y, w, h: lv(BRONZE, (6, 4.4, 2)[x] - (y % 9 == 0)) if y < 34 or h01(x, y, 8) > .4 else lv(PATINA, 4))
    a.paint("blade", leaf.painter(edged(BRONZE, spot=verdigris), 18, 60))
    a.paint("blade_edge", strip(BRONZE, 4.6))
    return s, a


def bronze_spear():
    """Ein Eschenschaft mit weinrotem Leder in der Mitte, eine lange Tülle, zwei Bänder und ein Blatt mit kräftigem Mittelgrat."""
    a = Atlas({"shaft": (0, 0, 4, 50), "shaft_side": (4, 0, 8, 50), "grip": (8, 0, 13, 20), "metal": (13, 0, 21, 5), "metal_top": (21, 0, 27, 6), "band": (13, 5, 21, 9),
               "ribbon": (8, 20, 12, 34), "ribbon_edge": (12, 20, 14, 34), "spike": (14, 20, 18, 30), "spike_edge": (18, 20, 20, 30), "rib": (20, 10, 23, 38),
               "blade": (28, 0, 46, 40), "blade_edge": (46, 0, 49, 40)})
    s = Shape(a.uv())
    s.chain(8, -4.0, 180, 0, [.8, .8, .6], (-.5, -.1), (.5, .1), (1, .24), "spike", "spike_edge")
    ring(s, -4.1, .9, .78, "metal", "metal_top")
    s.box(7.45, -3.2, 7.45, 8.55, 14.4, 8.55, "shaft", side="shaft_side", cap="metal_top")
    s.box(7.32, 6.2, 7.32, 8.68, 10.8, 8.68, "grip", cap="metal_top")
    for y in (5.8, 10.8):
        ring(s, y, .5, .76, "band", "metal_top")
    ring(s, 13.7, .6, .95, "band", "metal_top")
    ring(s, 14.3, 1.2, .82, "metal", "metal_top")
    ring(s, 15.5, 1.0, .68, "metal", "metal_top")
    for x, a0, bend in ((7.2, 168, 8), (8.8, -166, -10)):
        s.chain(x, 13.9, a0, bend, [1.1, 1.0, .9], (-.42, -.3), (.42, .3), (.24, .24), "ribbon", "ribbon_edge")
    leaf = Blade([(16.0, 16.8, .85, 0), (16.8, 17.6, 1.3, 0), (17.6, 18.5, 1.62, 0), (18.5, 19.4, 1.7, 0), (19.4, 20.3, 1.5, 0), (20.3, 21.1, 1.2, 0), (21.1, 21.9, .86, 0),
                  (21.9, 22.6, .54, 0), (22.6, 23.2, .24, 0)])
    leaf.plates(s, "blade", 7.68, 8.32, "blade_edge")
    s.box(7.76, 16.2, 7.5, 8.24, 21.6, 8.5, "rib")
    a.paint("shaft", grain(ASH, 21, 4))
    a.paint("shaft_side", grain(ASH, 27, 3))
    a.paint("grip", leather(WINE, BRONZE))
    a.paint("metal", bevel(BRONZE))
    a.paint("metal_top", lid(BRONZE))
    a.paint("band", bevel(PATINA, 3.6))
    a.paint("ribbon", lambda x, y, w, h: lv(WINE, 5 - x * .8 - (y % 5 == 0)) if y > 1 or x % 2 else None)
    a.paint("ribbon_edge", strip(WINE, 3.4))
    a.paint("spike", arm(BRONZE))
    a.paint("spike_edge", strip(BRONZE, 4))
    a.paint("rib", lambda x, y, w, h: lv(BRONZE, (6, 4.4, 2)[x] - (y % 7 == 0)))
    a.paint("blade", leaf.painter(edged(BRONZE, spot=verdigris), 18, 40))
    a.paint("blade_edge", strip(BRONZE, 4.6))
    return s, a


def bronze_axe():
    """Eine Tüllenaxt: die Schneide weit geschweift, hinten ein runder Nacken, darunter ein Band aus Grünspan."""
    a = tool_atlas(OAK, WINE, BRONZE)
    s, top = Shape(a.uv()), 16.1
    handle(s, top + .6)
    ring(s, top - 4.6, .5, .74, "band", "metal_top")
    s.box(7.1, top - 4.1, 7.1, 8.9, top + .1, 8.9, "socket", cap="metal_top")
    frame = (2.4, top - 6.6, 7.1, top + 1.9)
    for x0, x1, y0, y1, d in ((6.2, 7.1, -3.7, -.3, .44), (5.4, 6.2, -4.0, 0, .4), (4.7, 5.4, -4.4, .4, .36), (4.0, 4.7, -4.95, .9, .32), (3.4, 4.0, -5.5, 1.35, .28)):
        slab(s, x0, top + y0, x1, top + y1, 8 - d, 8 + d, frame)
    for x0, x1, y0, y1 in ((2.75, 3.4, -5.8, 1.6), (2.95, 3.6, 1.6, 2.05), (2.95, 3.6, -6.25, -5.8)):
        s.box(x0, top + y0, 7.8, x1, top + y1, 8.2, "edge", side="edge_side", cap="edge_side")
    s.box(8.9, top - 3.2, 7.4, 9.9, top - .8, 8.6, "back", cap="metal_top")
    s.box(9.9, top - 2.9, 7.6, 10.4, top - 1.1, 8.4, "back", cap="metal_top")
    a.paint("head", crescent(BRONZE, 5))
    return s, a


def bronze_pickaxe():
    a = tool_atlas(OAK, WINE, BRONZE)
    s, top = Shape(a.uv()), 16.1
    handle(s, top + .4)
    ring(s, top - 3.3, .5, .74, "band", "metal_top")
    y = top - 1.3
    s.box(7.05, y - 1.4, 7.05, 8.95, y + 1.3, 8.95, "socket", cap="metal_top")
    for sign in (1, -1):
        s.chain(8, y, sign * 88, sign * 14, [2.4, 2.1, 1.9, 1.5], (-1.05, -.3), (1.05, .3), (1.4, .6), "arm", "arm_edge")
    return s, a


def bronze_shovel():
    """Ein breites, unten geschultertes Blatt mit rundem Ende und einem Grat, der in die Tülle übergeht."""
    a = tool_atlas(OAK, WINE, BRONZE)
    s, top = Shape(a.uv()), 15.4
    handle(s, top)
    ring(s, top - 2.6, .5, .74, "band", "metal_top")
    ring(s, top - 2.1, 2.1, .8, "metal", "metal_top")
    leaf = Blade([(top - .3, top + .5, 1.7, 0), (top + .5, top + 1.4, 2.4, 0), (top + 1.4, top + 4.2, 2.7, 0), (top + 4.2, top + 5.3, 2.45, 0), (top + 5.3, top + 6.1, 1.9, 0),
                  (top + 6.1, top + 6.7, 1.1, 0)])
    leaf.plates(s, "head", 7.7, 8.3, "head_edge")
    s.box(7.6, top - .2, 7.45, 8.4, top + 3.6, 8.55, "metal", cap="metal_top")
    a.paint("head", leaf.painter(edged(BRONZE, 4.7, 3.6, verdigris), 24, 26))
    return s, a


def bronze_hoe():
    a = tool_atlas(OAK, WINE, BRONZE)
    s, top = Shape(a.uv()), 16.1
    handle(s, top + .3)
    ring(s, top - 3.0, .5, .74, "band", "metal_top")
    s.box(7.1, top - 2.5, 7.1, 8.9, top + .1, 8.9, "socket", cap="metal_top")
    s.chain(7.4, top - 1.1, 84, 16, [1.9, 1.7], (-.62, -.7), (.62, .7), (1.1, .8), "arm", "arm_edge")
    frame = (2.2, top - 6.2, 5.0, top - .9)
    for x0, x1, y0, y1 in ((3.0, 4.4, -3.0, -.9), (2.7, 4.6, -4.4, -3.0), (2.45, 4.75, -5.6, -4.4)):
        slab(s, x0, top + y0, x1, top + y1, 7.66, 8.34, frame)
    s.box(2.35, top - 6.1, 7.78, 4.85, top - 5.6, 8.22, "edge", side="edge_side", cap="edge_side")
    a.paint("head", lambda x, y, w, h: lv(BRONZE, 5.4 if x < 2 else 2 if x > w - 3 else 4.6 - 2 * y / h * .6 + (-1 if h01(x // 2, y // 2, 6) < .22 else 0)))
    return s, a


# ------------------------------------------------------------------------------------------------ Titan
def titan_hilt(s, y0, y1) -> None:
    """Kantiger Knauf, dunkler Griff, eine Parierstange aus zwei gewinkelten Flügeln mit angelaufenen Enden."""
    ring(s, y0 - 1.0, .7, .92, "metal", "metal_top")
    ring(s, y0 - .3, .3, .74, "tint", "metal_top")
    hilt(s, y0, y1)
    ring(s, y1, .5, .9, "metal", "metal_top")


def titan_guard(s, y, reach) -> None:
    s.box(7.0, y, 7.2, 9.0, y + 1.1, 8.8, "guard", cap="metal")
    for sign in (1, -1):
        s.chain(8 - sign * .8, y + .5, sign * 78, [0, -sign * 26], [reach, reach * .55], (-.55, -.34), (.55, .34), (1.2, .7), "wing", "wing_edge")


TITAN_SWORD = {"grip": (0, 0, 5, 17), "metal": (5, 0, 13, 5), "metal_top": (13, 0, 19, 6), "tint": (5, 5, 13, 8), "guard": (5, 8, 15, 14), "wing": (15, 8, 20, 24),
               "wing_edge": (20, 8, 23, 24), "slot": (0, 20, 3, 60), "blade": (24, 0, 36, 60), "blade_edge": (36, 0, 39, 60)}


def titan_atlas(blade: Blade) -> Atlas:
    a = Atlas(TITAN_SWORD)
    a.paint("grip", leather(NIGHT_LEATHER, TITANIUM))
    a.paint("metal", bevel(TITANIUM))
    a.paint("metal_top", lid(TITANIUM))
    a.paint("tint", tinted)
    a.paint("guard", lambda x, y, w, h: tinted(x, y, w, h) if y in (0, h - 1) else lv(TITANIUM, 5.4 if x == 0 else 2 if x == w - 1 else 4.2 - abs(x - w / 2) * .3))
    # die Flügel: vorn (oben im Bild) angelaufen, zur Mitte hin blankes Titan
    a.paint("wing", lambda x, y, w, h: lv(ANODE, 5.6 - y * .45 - (1 if x == w - 1 else 0)) if y < h * .5 else lv(TITANIUM, 5 - x * .7))
    a.paint("wing_edge", lambda x, y, w, h: lv(ANODE, 4 - y * .3 - x * .6) if y < h * .5 else lv(TITANIUM, 3.6 - x))
    a.paint("slot", lambda x, y, w, h: lv(ANODE, (1.2, 2.2, 3.6)[x] + 1.4 * (1 - y / h)))
    a.paint("blade", blade.painter(edged(TITANIUM, 5, 3.6), 12, 60))
    a.paint("blade_edge", strip(TITANIUM, 5))
    return a


def titanium_sword():
    """Schmal und kantig: eine gerade Klinge mit schräg geschliffener Spitze und einer violett angelaufenen Kehle."""
    blade = Blade([(3.6, 4.6, 1.28, 0), (4.6, 9.0, 1.12, 0), (9.0, 14.6, 1.12, 0), (14.6, 15.4, 1.0, .12), (15.4, 16.2, .86, .26), (16.2, 17.0, .7, .42), (17.0, 17.8, .52, .6),
                   (17.8, 18.5, .34, .78), (18.5, 19.1, .16, .96)])
    a = titan_atlas(blade)
    s = Shape(a.uv())
    titan_hilt(s, -2.5, 2.0)
    titan_guard(s, 2.5, 2.5)
    blade.plates(s, "blade", 7.72, 8.28, "blade_edge")
    s.box(7.72, 5.0, 7.64, 8.1, 14.0, 8.36, "slot")
    return s, a


def titanium_dagger():
    """Dieselbe Handschrift, kurz und breit am Ansatz."""
    blade = Blade([(2.9, 3.8, 1.3, 0), (3.8, 5.0, 1.2, 0), (5.0, 7.2, 1.1, 0), (7.2, 8.1, .94, .12), (8.1, 8.9, .74, .28), (8.9, 9.6, .5, .46), (9.6, 10.2, .24, .66)])
    a = titan_atlas(blade)
    s = Shape(a.uv())
    titan_hilt(s, -2.1, 1.5)
    titan_guard(s, 2.0, 1.6)
    blade.plates(s, "blade", 7.72, 8.28, "blade_edge")
    s.box(7.72, 3.4, 7.64, 8.1, 7.0, 8.36, "slot")
    return s, a


def titanium_axe():
    """Ein kantiger Kopf mit einem Fenster darin: weniger Gewicht, gleiche Schneide; hinten ein kurzer Dorn."""
    a = tool_atlas(NIGHT_LEATHER, NIGHT_LEATHER, TITANIUM, ANODE)
    s, top = Shape(a.uv()), 16.1
    handle(s, top + .5)
    ring(s, top - 4.4, .4, .74, "band", "metal_top")
    s.box(7.15, top - 4.0, 7.15, 8.85, top + .1, 8.85, "socket", cap="metal_top")
    frame = (2.6, top - 5.6, 7.2, top + 1.1)
    for x0, x1, y0, y1 in ((5.0, 7.2, -1.0, .1), (5.0, 7.2, -4.2, -3.1), (4.3, 5.0, -4.6, .5), (3.6, 4.3, -5.0, .8)):
        slab(s, x0, top + y0, x1, top + y1, 7.7, 8.3, frame)
    s.box(3.0, top - 5.4, 7.8, 3.6, top + 1.1, 8.2, "edge", side="edge_side", cap="edge_side")
    s.box(2.7, top - 4.4, 7.84, 3.0, top + .1, 8.16, "edge", side="edge_side", cap="edge_side")
    s.chain(8.8, top - 2.0, -90, 0, [1.0, .9, .7], (-.75, -.12), (.75, .12), (1, .3), "arm", "arm_edge")
    a.paint("head", lambda x, y, w, h: lv(TITANIUM, 6 if y == 0 else 1.8 if y == h - 1 else 5 - 1.6 * y / h - (1.6 if x < 3 else 0) + (.7 if h01(x // 3, y, 4) > .8 else 0)))
    return s, a


def titanium_pickaxe():
    a = tool_atlas(NIGHT_LEATHER, NIGHT_LEATHER, TITANIUM, ANODE)
    s, top = Shape(a.uv()), 16.1
    handle(s, top + .4)
    ring(s, top - 3.1, .4, .74, "band", "metal_top")
    y = top - 1.3
    s.box(7.1, y - 1.3, 7.1, 8.9, y + 1.1, 8.9, "socket", cap="metal_top")
    for sign in (1, -1):
        s.chain(8, y, sign * 92, [0, sign * 4, sign * 22, sign * 10], [2.5, 2.3, 2.1, 1.7], (-.85, -.1), (.85, .1), (1.2, .3), "arm", "arm_edge")
    return s, a


def titanium_shovel():
    """Ein schmales, spitzes Spatenblatt mit angelaufener Schneide."""
    a = tool_atlas(NIGHT_LEATHER, NIGHT_LEATHER, TITANIUM, ANODE)
    s, top = Shape(a.uv()), 15.4
    handle(s, top)
    ring(s, top - 2.4, .4, .74, "band", "metal_top")
    ring(s, top - 2.0, 2.0, .78, "metal", "metal_top")
    leaf = Blade([(top - .3, top + .6, 2.35, 0), (top + .6, top + 3.6, 2.35, 0), (top + 3.6, top + 4.5, 2.1, 0), (top + 4.5, top + 5.4, 1.65, 0), (top + 5.4, top + 6.2, 1.1, 0),
                  (top + 6.2, top + 6.9, .5, 0)])
    leaf.plates(s, "head", 7.72, 8.28, "head_edge")
    s.box(7.65, top - .2, 7.5, 8.35, top + 3.2, 8.5, "metal", cap="metal_top")
    a.paint("head", leaf.painter(lambda d, side, t, x, y: lv(ANODE, 5.6 - side - (1 if d == 2 else 0)) if 0 < d <= 2 and t > .5
                                 else edged(TITANIUM, 5, 3.8)(d, side, t, x, y), 24, 26))
    return s, a


def titanium_hoe():
    a = tool_atlas(NIGHT_LEATHER, NIGHT_LEATHER, TITANIUM, ANODE)
    s, top = Shape(a.uv()), 16.1
    handle(s, top + .3)
    ring(s, top - 2.8, .4, .74, "band", "metal_top")
    s.box(7.15, top - 2.4, 7.15, 8.85, top + .1, 8.85, "socket", cap="metal_top")
    s.box(4.6, top - 1.5, 7.5, 7.2, top - .3, 8.5, "back", cap="metal_top")
    frame = (2.4, top - 5.4, 4.8, top - .2)
    for x0, x1, y0, y1 in ((3.4, 4.8, -2.4, -.3), (2.9, 4.6, -3.8, -2.4), (2.6, 4.4, -4.9, -3.8)):
        slab(s, x0, top + y0, x1, top + y1, 7.7, 8.3, frame)
    s.box(2.45, top - 5.5, 7.8, 4.3, top - 4.9, 8.2, "edge", side="edge_side", cap="edge_side")
    a.paint("head", lambda x, y, w, h: lv(TITANIUM, 5.8 if x < 2 else 2 if x > w - 3 else 4.8 - 1.6 * y / h))
    return s, a


# ------------------------------------------------------------------------------------------------ Rubin und Saphir
def crystal(scale, period=11):
    """Ein gewachsener Stein: links hell, rechts dunkel, schräge Schliffkanten."""
    def rule(d, side, t, x, y):
        if d == 0:
            return lv(scale, 1)
        level = (4.6 if side < -.18 else 2 if side > .18 else 5.6) + t * .8
        k = (y + int(abs(side) * 6)) % period
        level += -1.6 if k == 0 else 1 if k == 1 else 0
        return lv(scale, max(level, 5.4) if d == 1 and side < 0 else level - (.8 if d == 1 else 0))
    return rule


def inner_light(scale, period=11, seed=3):
    """Das Licht im Stein: eine Ader in der Mitte, von den Schliffkanten unterbrochen, die Schneide links, ein paar Funken."""
    def rule(d, side, t, x, y):
        if d == 0:
            return None
        if abs(side) < .17 and y % period > 1:
            return lv(scale, 6 - 2.4 * abs(t - .4))
        if d == 1 and side < 0:
            return lv(scale, 4.6)
        return lv(scale, 5) if h01(x, y, seed) < .035 else None
    return rule


def ruby_blade():
    """Eine Klinge aus einem einzigen Rubin in Gold: die Parierstange zwei Flammen, in ihrer Mitte und im Knauf ein geschliffener Stein."""
    a = Atlas({"grip": (0, 0, 5, 18), "gold": (5, 0, 13, 5), "gold_top": (13, 0, 19, 6), "gem": (5, 5, 11, 11), "guard": (5, 11, 17, 17), "flame": (0, 18, 5, 36),
               "flame_edge": (5, 18, 8, 36), "blade": (20, 0, 36, 60), "blade_edge": (36, 0, 39, 60), "light": (40, 0, 56, 60), "light_edge": (56, 0, 59, 60)})
    s = Shape(a.uv())
    s.box(7.45, -4.6, 7.45, 8.55, -3.5, 8.55, "gem", glow=True, rot=(0, 45, 0))
    ring(s, -3.7, 1.1, .98, "gold", "gold_top")
    s.box(7.36, -2.6, 7.36, 8.64, 1.9, 8.64, "grip", cap="gold_top")
    ring(s, 1.7, .5, .84, "gold", "gold_top")
    s.box(6.5, 2.2, 7.0, 9.5, 3.7, 9.0, "guard", cap="gold")
    for z0, z1 in ((6.75, 7.05), (8.95, 9.25)):
        s.box(7.45, 2.4, z0, 8.55, 3.5, z1, "gem", glow=True)
    for sign in (1, -1):
        s.chain(8 - sign * 1.3, 2.9, sign * 96, [0, -sign * 26, -sign * 30, sign * 34], [1.4, 1.2, 1.1, .9], (-.62, -.1), (.62, .1), (1.3, .4), "flame", "flame_edge")
        s.chain(8 - sign * 1.4, 3.4, sign * 40, [0, -sign * 24], [1.0, .8], (-.4, -.08), (.4, .08), (.9, .3), "flame", "flame_edge")
    blade = Blade([(3.7, 4.6, 1.0, 0), (4.6, 5.8, 1.4, 0), (5.8, 9.4, 1.55, 0), (9.4, 13.2, 1.55, 0), (13.2, 14.4, 1.46, 0), (14.4, 15.5, 1.22, 0), (15.5, 16.5, .92, 0),
                   (16.5, 17.4, .6, 0), (17.4, 18.2, .28, 0)])
    blade.plates(s, "blade", 7.6, 8.4, "blade_edge")
    blade.plates(s, "light", 7.56, 8.44, "light_edge", glow=True, grow=.02)
    a.paint("grip", leather(NIGHT_LEATHER, GOLD))
    a.paint("gold", bevel(GOLD))
    a.paint("gold_top", lid(GOLD))
    a.paint("gem", facets(RUBY_LIGHT, 3.2), glow=True)
    a.paint("guard", bevel(GOLD, 4, lambda x, y, w, h: lv(GOLD, 1.8) if y == h - 1 - abs(x - w // 2) % 4 else None))
    a.paint("flame", lambda x, y, w, h: lv(GOLD, 6 - y / h * 2.4 - x * .5 + (.8 if x == 0 else 0)))
    a.paint("flame_edge", strip(GOLD, 4))
    a.paint("blade", blade.painter(crystal(RUBY), 16, 60))
    a.paint("blade_edge", strip(RUBY, 3.6))
    a.paint("light", blade.painter(inner_light(RUBY_LIGHT), 16, 60), glow=True)
    return s, a


def sapphire_spear():
    """Ein nachtblauer Schaft mit silberner Wendel; zwei Wellen aus Silber halten einen langen Saphir."""
    a = Atlas({"shaft": (0, 0, 4, 50), "shaft_side": (4, 0, 8, 50), "grip": (8, 0, 13, 20), "silver": (13, 0, 21, 5), "silver_top": (21, 0, 27, 6), "gem": (13, 5, 19, 11),
               "wave": (8, 20, 13, 44), "wave_edge": (13, 20, 16, 44), "blade": (28, 0, 42, 46), "blade_edge": (42, 0, 45, 46), "light": (45, 0, 59, 46), "light_edge": (59, 0, 62, 46)})
    s = Shape(a.uv())
    s.box(7.5, -5.2, 7.5, 8.5, -4.2, 8.5, "gem", glow=True, rot=(0, 45, 0))
    ring(s, -4.4, 1.2, .86, "silver", "silver_top")
    s.box(7.44, -3.2, 7.44, 8.56, 15.0, 8.56, "shaft", side="shaft_side", cap="silver_top")
    s.box(7.32, 6.4, 7.32, 8.68, 11.0, 8.68, "grip", cap="silver_top")
    for y in (6.0, 11.0):
        ring(s, y, .5, .8, "silver", "silver_top")
    ring(s, 14.2, .7, .84, "silver", "silver_top")
    ring(s, 14.9, 1.3, 1.05, "silver", "silver_top")
    for sign in (1, -1):
        s.chain(8 - sign * .8, 15.4, sign * 62, [0, -sign * 34, -sign * 38, sign * 22, sign * 30], [1.1, 1.1, 1.1, 1.0, .9], (-.46, -.08), (.46, .08), (1.1, .36), "wave", "wave_edge")
    for z, tilt in ((6.75, -14), (8.65, 14)):
        s.box(7.72, 15.6, z, 8.28, 18.2, z + .6, "wave", side="wave_edge", rot=(tilt, 0, 0), pivot=(8, 15.8, z + .3))
    blade = Blade([(16.0, 16.9, .72, 0), (16.9, 17.8, 1.08, 0), (17.8, 18.8, 1.3, 0), (18.8, 19.9, 1.22, 0), (19.9, 21.0, 1.04, 0), (21.0, 22.0, .8, 0), (22.0, 22.9, .54, 0),
                   (22.9, 23.7, .28, 0)])
    blade.plates(s, "blade", 7.5, 8.5, "blade_edge")
    blade.plates(s, "light", 7.46, 8.54, "light_edge", glow=True, grow=.02)

    def shaft(dim):
        def rule(x, y, w, h):
            k = (y - x) % 12
            return lv(SILVER, 5.8 - k - dim) if k < 2 else lv(NAVY, 1.4) if k == 2 else lv(NAVY, (5.4, 4.6, 3.6, 2.6)[x] - dim - (.8 if h01(x, y // 3, 9) < .2 else 0))
        return rule
    a.paint("shaft", shaft(0))
    a.paint("shaft_side", shaft(.8))
    a.paint("grip", leather(NIGHT_LEATHER, SILVER))
    a.paint("silver", bevel(SILVER))
    a.paint("silver_top", lid(SILVER))
    a.paint("gem", facets(SAPPHIRE_LIGHT, 3.2), glow=True)
    a.paint("wave", lambda x, y, w, h: lv(SILVER, 6 - y / h * 2 - x * .7 + (.6 if x == 0 else 0) - (1 if (x + y) % 6 == 0 else 0)))
    a.paint("wave_edge", strip(SILVER, 4))
    a.paint("blade", blade.painter(crystal(SAPPHIRE, 10), 14, 46))
    a.paint("blade_edge", strip(SAPPHIRE, 3.6))
    a.paint("light", blade.painter(inner_light(SAPPHIRE_LIGHT, 10, 12), 14, 46), glow=True)
    return s, a


# ------------------------------------------------------------------------------------------------ 3D-Teile der Rüstung (armor.py)
#: Quader je Satz: Name -> (Ecke der Abwicklung u, v, Breite, Höhe, Tiefe)
CREST = {"rail": (0, 0, 2, 1, 9), "front": (24, 0, 2, 3, 3), "middle": (36, 0, 2, 4, 4), "back": (24, 8, 2, 4, 3), "tail": (36, 9, 2, 8, 2)}
FINS = {"fin": (0, 0, 1, 2, 8), "ear": (20, 0, 1, 3, 5), "plate": (0, 12, 7, 1, 7), "guard": (30, 12, 1, 4, 6)}


def crest(Part) -> dict:
    """Der Helmbusch aus Bronze: eine Schiene über dem Scheitel, darauf weinrotes Rosshaar, das im Nacken herabfällt."""
    head, c = Part("head"), CREST
    head.box(*c["rail"][:2], -1, -10.1, -4.6, 2, 1, 9, .05)
    head.add("front", (0, -10, -4.2), (-.3, 0, 0)).box(*c["front"][:2], -1, -3, -.6, 2, 3, 3)
    head.box(*c["middle"][:2], -1, -13.8, -2, 2, 4, 4, .1)
    head.add("back", (0, -10, 2.2), (.38, 0, 0)).box(*c["back"][:2], -1, -3.7, -.4, 2, 4, 3)
    head.add("tail", (0, -11.2, 4.2), (.2, 0, 0)).box(*c["tail"][:2], -1, 0, 0, 2, 8, 2, -.08)
    return {"head": {"head": head}}


def fins(Part) -> dict:
    """Titan: ein flacher Kamm, zwei schmale Finnen an den Schläfen, je zwei gewinkelte Schulterplatten."""
    head, c = Part("head"), FINS
    head.box(*c["fin"][:2], -.5, -10.7, -4.4, 1, 2, 8)
    for side in (1, -1):
        head.add("ear", (side * 4.9, -5.4, -1.6), (.32, side * .2, 0)).box(*c["ear"][:2], -.5, -2, 0, 1, 3, 5, 0, side < 0)
    arms = {}
    for name, x, side in (("left_arm", 1, 1), ("right_arm", -1, -1)):
        arm = arms[name] = Part(name)
        arm.add("plate", (x, -3.1, 0), (0, 0, side * .16)).box(*c["plate"][:2], -3.5, -1, -3.5, 7, 1, 7, .1, side < 0)
        arm.add("guard", (x + side * 3.1, -2.7, 0), (0, 0, -side * .14)).box(*c["guard"][:2], -.5, -.4, -3, 1, 4, 6, .05, side < 0)
    return {"head": {"head": head}, "chest": arms}


PARTS = {"bronze": crest, "titanium": fins}


def parts_sheet(name: str):
    """Das Bild (64 × 64) der 3D-Teile eines Satzes."""
    from PIL import Image
    from .dazu_kampf_art import metal_plate
    out = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
    for part, (u, v, w, h, d) in {"bronze": CREST, "titanium": FINS}[name].items():
        for face, (x0, y0, fw, fh) in {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h),
                                      "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}.items():
            for y in range(fh):
                for x in range(fw):
                    out.putpixel((x0 + x, y0 + y), metal_plate(name, part, face, x, y, fw, fh))
    return out


# ------------------------------------------------------------------------------------------------ Das Modell für die Hand
def elements(s: Shape, lean: float, lift=0.0) -> list:
    """Die Teile in der Schreibweise der Modelldateien, schräg gelegt um die Mitte (-45° wie das Bild eines Schwerts, +45° wie das eines Speers)."""
    cos, sin, out = math.cos(math.radians(lean)), math.sin(math.radians(lean)), []
    r = lambda *v: [round(a, 5) for a in v]
    for p in s.parts:
        x, y, z = p.pivot
        dx, dy = x - 8, y + lift - 8
        tx, ty = 8 + dx * cos - dy * sin - x, 8 + dx * sin + dy * cos - y
        face = lambda uv, flip=False: {"uv": r(uv[2], uv[1], uv[0], uv[3]) if flip else r(*uv), "texture": "#model_glow" if p.glow else "#model"}
        out.append({"from": r(p.lo[0] + tx, p.lo[1] + ty, p.lo[2]), "to": r(p.hi[0] + tx, p.hi[1] + ty, p.hi[2]),
                    "rotation": {"origin": r(x + tx, y + ty, z), "x": p.rot[0], "y": p.rot[1], "z": round(p.rot[2] + lean, 4)},
                    "faces": {"down": face(p.cap), "east": face(p.side), "north": face(p.uv, True), "south": face(p.uv), "up": face(p.cap), "west": face(p.side)},
                    **({"light_emission": 15} if p.glow else {})})
    return out


def pose(turn, at, scale) -> dict:
    """Eine Haltung für beide Hände (links gespiegelt)."""
    return {side: {"rotation": [turn[0], sign * turn[1], sign * turn[2]], "translation": list(at), "scale": [round(c, 5) for c in scale]} for side, sign in (("right", 1), ("left", -1))}


SHAPES = {f.__name__: f for f in (bronze_sword, bronze_spear, bronze_axe, bronze_pickaxe, bronze_shovel, bronze_hoe, titanium_sword, titanium_dagger, titanium_axe,
                                  titanium_pickaxe, titanium_shovel, titanium_hoe, ruby_blade, sapphire_spear)}


def model(name: str) -> tuple:
    """(Modell für die Hand, Bild, Bild des Lichts). Schwerter und Werkzeuge liegen wie die der Java-Mod (MonsterGearModels), Speere wie die von Minecraft
    (SpearHold: in der Mitte gegriffen, gleich lang)."""
    s, atlas = SHAPES[name]()
    if name.endswith("spear"):
        low, high = min(min(p.lo[1], p.hi[1]) for p in s.parts), max(max(p.lo[1], p.hi[1]) for p in s.parts)
        size = 23 / (high - low)
        parts = elements(s, 45, 8 - (low + high) / 2)
        views = {"first": pose((-20, 90, -35), (3.13, 2, .13), (1.36 * size, 1.36 * size, .68 * size)), "third": pose((5, 270, -40), (0, 2, 2), (1.7 * size, 1.7 * size, .85 * size))}
    else:
        size, shift = {"sword": (.56, 2), "blade": (.56, 2), "dagger": (.68, 0)}.get(name.split("_")[1], (.54, 3))
        parts = elements(s, -45)
        views = {"first": pose((0, -90, 25), (round(1.13 - shift, 2), 3.2, 1.13), (size,) * 3), "third": pose((0, -90, 55), (0, 4, .5), (.85,) * 3)}
    texture = f"kingdomsatwar:item/{name}"
    return {"gui_light": "front", "textures": {"model": texture + "_model", "model_glow": texture + "_model_glow", "particle": texture},
            "display": {f"{view}person_{side}hand": lay for view, sides in views.items() for side, lay in sides.items()}, "elements": parts}, atlas.img, atlas.glow
