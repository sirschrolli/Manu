"""
Naturgetreues Spinnen-Skelett (seit 1.0 Beta 2) – gemeinsam für die Spinnen der Mod.

Eine echte Spinne hat nur zwei Körperteile: die Kopfbrust (Prosoma) trägt Augen, Kieferklauen, Taster und alle acht Beine,
der Hinterleib (Opisthosoma) hängt an einem dünnen Stiel dahinter. Jedes Bein hat sieben Glieder; hier sind sie zu drei
Knochen zusammengefasst: Schenkel (mit Hüfte), Schiene (mit dem Knie) und Fuß (Mittelfuß und Fußglied). Die Knie stehen
über dem Rücken, die Füße setzen weit draußen auf. Die Beine liegen in ihrer eigenen -Z-Richtung: Die Hüfte dreht um y
(Fächer der Beine, Schritt vor und zurück), Knie und Fuß um x (Heben und Beugen) – so bleibt jedes Bein beim Schreiten
in seiner Ebene.

Knochen (Java: SpiderRig):
  body (Kopfbrust) > head > right_fang / left_fang, right_palp > right_palp_tip, left_palp > left_palp_tip
  body > abdomen > spinnerets
  body > <seite>_<paar>_leg > <seite>_<paar>_shin > <seite>_<paar>_foot      (seite right/left; paar front, mid_front,
                                                                              mid_back, back)
Rechts ist -x, vorn -z, unten +y; der Boden liegt bei y = 24.

Materialien, die ein Modell dazu malen muss: carapace, cephalic, sternum, eye_big, eye_small, eye_side, chelicera, fang, palp,
pedicel, abdomen, spinneret, coxa, femur, patella, tibia, metatarsus, tarsus – und mit Haaren hair_leg, hair_body.
"""
from __future__ import annotations

import math
from dataclasses import dataclass, field

from ..geometry import Model

PAIRS = ("front", "mid_front", "mid_back", "back")
SIDES = ("right", "left")


@dataclass
class Leg:
    attach: tuple[float, float, float]   # Hüfte auf der rechten Seite (x < 0); links gespiegelt
    spread: float                        # Grad: 0 = seitlich, + nach vorn, - nach hinten
    femur: float
    tibia: float
    foot: float
    lift: float                          # wie steil der Schenkel steigt (Grad)
    foot_angle: float                    # wie steil der Fuß zum Boden fällt (Grad)
    thick: tuple[float, float, float] = (1.5, 1.3, 1.0)


@dataclass
class Rig:
    ground: float = 24.0
    hair: float = 0.0                    # > 0: Haar-Hüllen um Beine und Hinterleib (so weit stehen sie ab)
    eyes: str = "wolf"                   # wolf: zwei große Augen vorn oben; tarantula: kleiner Augenhügel; orb: zwei Reihen
    fang: float = 1.0                    # Größe der Kieferklauen
    abdomen_scale: tuple[float, float, float] = (1.0, 1.0, 1.0)
    head: bool = True                    # False: kein Kopfteil mit Augen (dort sitzt etwas anderes, z. B. ein Ritter)
    legs: list[Leg] = field(default_factory=lambda: [
        Leg((-2.6, 17.3, -4.3), 58, 6.8, 6.6, 7.6, 48, 66),
        Leg((-3.0, 17.4, -2.6), 22, 6.2, 6.0, 6.6, 50, 68),
        Leg((-3.0, 17.4, -0.9), -16, 5.8, 5.6, 6.2, 52, 70),
        Leg((-2.6, 17.3, 0.6), -52, 7.2, 7.0, 8.4, 46, 64),
    ])


BODY_PIVOT = (0.0, 16.5, -2.4)
HEAD_PIVOT = (0.0, 16.0, -5.0)
ABDOMEN_PIVOT = (0.0, 16.6, 2.0)


def _rel(p, pivot):
    return tuple(p[i] - pivot[i] for i in range(3))


def _box(m: Model, bone: str, lo, hi, pivot, material, inflate=0.0, faces=None):
    """Quader zwischen zwei Ecken (Modell-Koordinaten) im Knochen mit dem Drehpunkt pivot."""
    o = _rel(lo, pivot)
    size = tuple(hi[i] - lo[i] for i in range(3))
    return m.cube(bone, o, size, material, inflate=inflate, faces=faces)


def leg_angles(leg: Leg, ground: float) -> tuple[float, float, float]:
    """(Schenkel hoch, Schiene runter, Fuß runter) in Grad – so, dass die Fußspitze auf dem Boden steht."""
    hip_y = leg.attach[1]
    knee_y = hip_y - leg.femur * math.sin(math.radians(leg.lift))
    foot_drop = leg.foot * math.sin(math.radians(leg.foot_angle))
    tip_ground = ground - leg.thick[2] * 0.35
    need = tip_ground - knee_y - foot_drop
    s = max(-0.95, min(0.95, need / leg.tibia))
    return leg.lift, math.degrees(math.asin(s)), leg.foot_angle


def build_body(m: Model, rig: Rig) -> None:
    """Kopfbrust, Kopf (Augen, Kieferklauen, Taster) und Hinterleib."""
    bp = BODY_PIVOT
    m.bone("body", pivot=bp)
    # Kopfbrust: flacher, ovaler Panzer in Lagen (unten breit, oben gewölbt), darunter das Brustschild
    _box(m, "body", (-3.2, 15.3, -5.0), (3.2, 18.2, 1.2), bp, "carapace")
    _box(m, "body", (-3.7, 16.0, -4.2), (3.7, 17.9, 0.4), bp, "carapace")
    _box(m, "body", (-2.5, 14.6, -4.6), (2.5, 15.3, 0.6), bp, "carapace")
    _box(m, "body", (-2.5, 18.2, -4.4), (2.5, 18.7, 0.4), bp, "sternum")
    _box(m, "body", (-0.7, 16.2, 1.2), (0.7, 17.3, 2.5), bp, "pedicel")

    hp = HEAD_PIVOT
    m.bone("head", "body", pivot=_rel(hp, bp))
    if not rig.head:
        # ohne Kopfteil: die Brust reicht vorn bis zu den Kieferklauen
        _box(m, "head", (-2.6, 15.6, -7.0), (2.6, 18.0, -4.9), hp, "cephalic")
    else:
        # der Kopfteil: schmaler und höher als die Brust, vorn fast senkrecht (der "Clypeus" unter den Augen)
        _box(m, "head", (-2.4, 14.4, -7.4), (2.4, 17.9, -4.9), hp, "cephalic")
        _box(m, "head", (-1.9, 14.0, -7.1), (1.9, 14.4, -5.2), hp, "cephalic")
    if not rig.head:
        pass
    elif rig.eyes == "tarantula":
        # Vogelspinne: winzige Augen eng beisammen auf einem Hügel
        _box(m, "head", (-0.9, 13.4, -6.9), (0.9, 14.0, -5.5), hp, "cephalic")
        for x in (-0.55, 0.15):
            _box(m, "head", (x, 13.1, -6.8), (x + 0.4, 13.5, -6.4), hp, "eye_big")
        for x in (-0.85, 0.45):
            _box(m, "head", (x, 13.2, -6.3), (x + 0.4, 13.55, -5.9), hp, "eye_side")
        for x in (-0.75, 0.35):
            _box(m, "head", (x, 13.25, -5.95), (x + 0.4, 13.55, -5.6), hp, "eye_small")
    elif rig.eyes == "orb":
        # zwei Reihen zu vier Augen, die mittleren größer
        for x, s in ((-1.6, 0.55), (-0.75, 0.75), (0.0, 0.75), (1.05, 0.55)):
            _box(m, "head", (x, 14.6, -7.65), (x + s, 14.6 + s, -7.3), hp, "eye_big" if s > 0.6 else "eye_small")
        for x in (-1.5, 0.95):
            _box(m, "head", (x, 13.75, -6.6), (x + 0.55, 14.1, -6.0), hp, "eye_side")
    else:
        # Wolfsspinne: vorn unten vier kleine, darüber zwei große Augen, oben dahinter zwei mittlere
        for x in (-1.6, -0.7, 0.15, 1.05):
            _box(m, "head", (x, 15.9, -7.65), (x + 0.55, 16.45, -7.3), hp, "eye_small")
        for x in (-1.55, 0.45):
            _box(m, "head", (x, 14.55, -7.75), (x + 1.1, 15.65, -7.2), hp, "eye_big")
        for x in (-1.95, 1.15):
            _box(m, "head", (x, 13.65, -6.5), (x + 0.8, 14.05, -5.7), hp, "eye_side")

    # Kieferklauen: zwei kräftige Grundglieder, unten die eingeklappten Giftklauen
    f = rig.fang
    for side, sx in (("right", -1), ("left", 1)):
        pivot = (sx * 0.85, 17.4, -6.9)
        m.bone(f"{side}_fang", "head", pivot=_rel(pivot, hp), rotation=(-8, 0, 0))
        m.cube(f"{side}_fang", (-0.8 * f, 0.0, -0.85 * f), (1.6 * f, 2.6 * f, 1.6 * f), "chelicera")
        m.cube(f"{side}_fang", (-0.25 + sx * -0.25, 2.5 * f, -0.75 * f), (0.5, 1.0 * f, 0.55), "fang")
        # die Taster: kurze Beinchen neben den Klauen, vorn zum Boden geneigt
        pp = (sx * 1.95, 17.3, -6.4)
        m.bone(f"{side}_palp", "head", pivot=_rel(pp, hp), rotation=(28, -sx * 18, 0))
        m.cube(f"{side}_palp", (-0.45, -0.45, -3.0), (0.9, 0.9, 3.0), "palp")
        m.bone(f"{side}_palp_tip", f"{side}_palp", pivot=(0, 0, -3.0), rotation=(44, 0, 0))
        m.cube(f"{side}_palp_tip", (-0.42, -0.42, -2.6), (0.84, 0.84, 2.6), "palp")

    # Hinterleib: ein Ei aus Lagen (Kern, Gürtel, Kappen), hinten die Spinnwarzen
    ap = ABDOMEN_PIVOT
    sx, sy, sz = rig.abdomen_scale
    m.bone("abdomen", "body", pivot=_rel(ap, bp))

    def ab(lo, hi, mat="abdomen", inflate=0.0, faces=None):
        # vom Stiel (z = 2) aus skaliert; die Mitte in der Höhe bei y = 16.2
        lo2 = (lo[0] * sx, 16.2 + (lo[1] - 16.2) * sy, 2.0 + (lo[2] - 2.0) * sz)
        hi2 = (hi[0] * sx, 16.2 + (hi[1] - 16.2) * sy, 2.0 + (hi[2] - 2.0) * sz)
        return _box(m, "abdomen", lo2, hi2, ap, mat, inflate, faces)

    # ein Ei aus vier Quadern: breit, hoch, lang und ein runder Kern (zusammen fast ein Ellipsoid)
    cx, cy, cz = 0.0, 16.15, 7.5
    rx, ry, rz = 4.5, 3.55, 5.4
    shells = ((1.0, 0.6, 0.6), (0.6, 1.0, 0.6), (0.6, 0.6, 1.0), (0.84, 0.84, 0.84),
              (0.92, 0.92, 0.42), (0.92, 0.42, 0.92), (0.42, 0.92, 0.92))
    for fx, fy, fz in shells:
        ab((cx - rx * fx, cy - ry * fy, cz - rz * fz), (cx + rx * fx, cy + ry * fy, cz + rz * fz))
    if rig.hair:
        # Haare stehen über dem Hinterleib ab (die Hüllen sind fast ganz durchsichtig)
        for fx, fy, fz in shells[:4]:
            ab((cx - rx * fx, cy - ry * fy, cz - rz * fz), (cx + rx * fx, cy + ry * fy, cz + rz * fz), "hair_body", inflate=rig.hair)
    spin_z = 2.0 + (12.9 - 2.0) * sz
    spin_y = 16.2 + (18.1 - 16.2) * sy
    m.bone("spinnerets", "abdomen", pivot=_rel((0, spin_y, spin_z), ap), rotation=(-25, 0, 0))
    for x in (-0.8, 0.1):
        m.cube("spinnerets", (x, -0.35, 0.0), (0.7, 0.7, 1.1), "spinneret")


def build_legs(m: Model, rig: Rig) -> None:
    """Die acht Beine, je Schenkel > Schiene > Fuß; Knie über dem Rücken, die Fußspitzen auf dem Boden."""
    bp = BODY_PIVOT
    for pair, leg in zip(PAIRS, rig.legs):
        up, down, steep = leg_angles(leg, rig.ground)
        tf, tt, tm = leg.thick
        for side in SIDES:
            sx = -1 if side == "right" else 1
            yaw = (90.0 - leg.spread) * (1 if side == "right" else -1)
            hip = (leg.attach[0] * (1 if side == "right" else -1), leg.attach[1], leg.attach[2])
            name = f"{side}_{pair}"
            m.bone(f"{name}_leg", "body", pivot=_rel(hip, bp), rotation=(-up, yaw, 0))
            # Hüfte (dicker, kurz) und Schenkel
            m.cube(f"{name}_leg", (-tf * 0.62, -tf * 0.62, -1.6), (tf * 1.24, tf * 1.24, 1.6), "coxa")
            m.cube(f"{name}_leg", (-tf / 2, -tf / 2, -leg.femur), (tf, tf, leg.femur - 1.4), "femur")
            if rig.hair:
                m.cube(f"{name}_leg", (-tf / 2, -tf / 2, -leg.femur), (tf, tf, leg.femur - 1.4), "hair_leg", inflate=rig.hair)
            m.bone(f"{name}_shin", f"{name}_leg", pivot=(0, 0, -leg.femur), rotation=(up + down, 0, 0))
            # Knie (Patella): ein dickeres Gelenk, dann die Schiene
            m.cube(f"{name}_shin", (-tt * 0.6, -tt * 0.62, -1.3), (tt * 1.2, tt * 1.2, 1.5), "patella")
            m.cube(f"{name}_shin", (-tt / 2, -tt / 2, -leg.tibia), (tt, tt, leg.tibia - 1.2), "tibia")
            if rig.hair:
                m.cube(f"{name}_shin", (-tt / 2, -tt / 2, -leg.tibia), (tt, tt, leg.tibia - 1.2), "hair_leg", inflate=rig.hair)
            m.bone(f"{name}_foot", f"{name}_shin", pivot=(0, 0, -leg.tibia), rotation=(steep - down, 0, 0))
            meta = leg.foot * 0.64
            m.cube(f"{name}_foot", (-tm / 2, -tm / 2, -meta), (tm, tm, meta), "metatarsus")
            m.cube(f"{name}_foot", (-tm * 0.36, -tm * 0.36, -leg.foot), (tm * 0.72, tm * 0.72, leg.foot - meta + 0.1), "tarsus")
            if rig.hair:
                m.cube(f"{name}_foot", (-tm / 2, -tm / 2, -meta), (tm, tm, meta), "hair_leg", inflate=rig.hair * 0.8)


def abdomen_frame(rig: Rig) -> tuple[tuple[float, float, float], tuple[float, float, float]]:
    """Mitte und Halbachsen des Hinterleibs (Modell-Koordinaten) – für Muster darauf."""
    sx, sy, sz = rig.abdomen_scale
    centre = (0.0, 16.2 + (16.15 - 16.2) * sy, 2.0 + (7.5 - 2.0) * sz)
    return centre, (4.5 * sx, 3.55 * sy, 5.4 * sz)


def build(rig: Rig, name: str, tex_w: int = 128, tex_h: int = 128, tex_res: int = 4) -> Model:
    m = Model(name, tex_w, tex_h)
    m.tex_res = tex_res
    m.world_faces = True
    build_body(m, rig)
    build_legs(m, rig)
    return m


def leg_along(ctx) -> float:
    """0 am Gelenk, 1 an der Spitze eines Beinglieds (die Glieder liegen in -z)."""
    oz = ctx.cube.origin[2]
    d = ctx.cube.size[2]
    lz = ctx.local[2]
    return 0.0 if d <= 0 else max(0.0, min(1.0, (oz + d - lz) / d))


def rel_x(ctx) -> float:
    """-1 .. 1 quer über einen Quader (für Muster auf Rücken und Bauch)."""
    ox = ctx.cube.origin[0]
    w = ctx.cube.size[0]
    return 0.0 if w <= 0 else ((ctx.local[0] - ox) / w) * 2.0 - 1.0
