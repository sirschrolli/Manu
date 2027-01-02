"""
Die besonderen Künste der Arenakämpfer (seit 2.0), jeder hat genau eine: die Mehlwolke des Bäckers, der Topfschlag des Kesselflickers, der Netzwurf der Fischerin, die Haken des Fuchses, der Baumfall des
Ebers, der Axtwurf der Nordfrau, der Stabsprung des Federhelms und die Meisterhut des Fechtmeisters. (Der Löwe springt mit dem Scheitelhau, den es schon gibt.) Sie hängen an den Kampfarten der Truppen.

Marken: "cast" das Mehl fliegt, "tap" und "gong" die Kelle trifft den Deckel, "throw" etwas fliegt aus der Hand, "catch" und ist wieder da, "hop" ein Haken, "jump" Absprung, "quake" die Erde bebt,
"auf" und "zu": dazwischen lauert er.
"""
from __future__ import annotations

import math

from .moves import Clip
from .rig import Rig


def haltung(clips: list[Clip], name: str = "steht2") -> Rig:
    """Wie er dasteht, wenn diese Bewegung beginnt."""
    return next(c for c in clips if c.name == name).frames[0][1].rig()


def halberd(clips: list[Clip]) -> list[Clip]:
    S = haltung(clips)
    out = []
    # der Bäcker: die Linke tief in den Mehlsack an der rechten Hüfte – und eine weiße Wolke im Bogen vor sich
    c = Clip("mehlwolke", S)
    sack = S.but(hip=(-0.3, 2.4, 0.8), hipr=(8, 18, 0), belly=(5, 8, 0), chest=(11, 24, 0), look=(12, -14, 0), rh=(-10.0, 3.4, -2.6), rup=(-0.22, -0.97, 0.05), redge=(0.2, 0, -0.98), lhold=0.0,
                 lh=(-3.2, 13.0, -4.8), lup=(-0.45, 0.65, -0.6), ledge=(0, 0.6, 0.8), lelb=(0.9, 0.5, 0.1))
    wurf = S.but(hip=(0.3, 2.6, -1.8), hipr=(9, -22, 0), belly=(4, -8, 0), chest=(5, -24, 0), look=(2, 8, 0), rh=(-10.6, 4.4, -1.4), rup=(-0.30, -0.95, 0.10), redge=(0.2, 0, -0.98), lhold=0.0,
                 lh=(10.2, -2.4, -9.0), lup=(0.60, -0.55, -0.58), ledge=(0, -0.6, 0.7), lelb=(0.8, 0.1, 0.4), fr=(-3.2, 4.6, 30, 20, 0), fl=(2.8, -5.4, 2, 0, 0))
    c.to(8, sack).hold(3, sack.but(lh=(-3.4, 14.2, -4.4))).to(4, wurf, "strike", go=6, step=(0.0, 0.9)).mark("cast", c.t - 2.0).hold(6, wurf.but(chest=(3, -28, 0), lh=(11.0, -3.0, -7.0))).to(10, S)
    out.append(c)
    # der Federhelm: die Hellebarde vor sich in den Sand gestemmt, daran hoch – und von oben herunter
    c = Clip("stabsprung", S)
    stemm = S.but(hip=(0, 4.6, -1.6), hipr=(16, 6, 0), belly=(6, 2, 0), chest=(12, 2, 0), look=(-4, 0, 0), rh=(-4.2, 9.2, -8.8), rup=(0.04, -0.86, 0.50), redge=(0, -0.5, -0.86), lgrip=5.0,
                  fr=(-2.8, 3.4, 16, 40, 0), fl=(2.6, -5.6, 2, 0, 0))
    hoch = S.but(hip=(0, -4.4, 0.6), hipr=(-10, 4, 0), belly=(-8, 2, 0), chest=(-14, 4, 0), look=(14, 0, 0), rh=(-6.4, -8.6, -1.4), rup=(-0.10, -0.66, 0.74), redge=(0, -0.74, -0.66), lgrip=6.5,
                 fr=(-2.8, 3.6, 10, 46, 6.0), fl=(2.8, -2.6, 6, 30, 8.0))
    runter = S.but(hip=(0, 6.2, -2.0), hipr=(20, 0, 0), belly=(9, 0, 0), chest=(15, 0, 0), look=(12, 0, 0), rh=(-4.2, 10.6, -11.0), rup=(0.05, 0.20, -0.98), redge=(0, 0.98, 0.20), lgrip=7.0,
                   fr=(-3.2, 5.2, 24, 34, 0), fl=(3.0, -6.4, 4, 0, 0))
    c.to(8, stemm).mark("jump").to(6, hoch, "out", step=(0.0, 1.0)).hold(3)
    c.through(4, [(0.5, dict(rh=(-5.6, -4.8, -10.6), rup=(-0.06, -0.86, -0.50), redge=(0, 0.50, -0.86))), (1.0, dict(rh=runter.rh, rup=runter.rup, redge=runter.redge))], runter).mark("hit", c.t - 0.2)
    c.shake(6, 1.5).hold(4).to(12, S, step=(0.2, 1.0))
    out.append(c)
    return out


def sword(clips: list[Clip]) -> list[Clip]:
    S = haltung(clips)
    # der Kesselflicker: den Deckel hoch vor das Gesicht, zweimal tippt die Kelle dagegen, dann schlägt er zu, dass es allen in den Ohren klingt
    c = Clip("topfschlag", S, True)
    vor = S.but(hip=(0, 1.4, 0.4), hipr=(2, 6, 0), belly=(0, 2, 0), chest=(-3, 4, 0), look=(-4, 4, 0), lh=(4.4, 0.6, -9.4), ledge=(-0.74, -0.05, -0.67), lup=(0, -1, 0.05), rh=(-11.4, 0.4, -2.2),
                rup=(-0.20, -0.84, -0.50), redge=(0.6, 0.3, -0.74), relb=(-0.95, 0.2, 0.2))
    an = vor.but(rh=(-10.6, 2.6, -3.8), rup=(0.58, -0.30, -0.76), redge=(0.75, 0.0, 0.58), chest=(-2, -6, 0))
    weit = vor.but(hip=(-0.3, 0.8, 1.2), hipr=(-4, 18, 0), chest=(-10, 20, 0), look=(-8, -8, 0), rh=(-13.0, -3.0, 2.6), rup=(-0.42, -0.72, 0.55), redge=(-0.5, -0.3, -0.8))
    wumm = an.but(hip=(0.2, 2.2, -1.6), hipr=(8, -14, 0), chest=(4, -20, 0), rh=(-9.8, 2.2, -5.4), lh=(5.0, 0.4, -9.8))
    c.to(7, vor).to(2.2, an, "strike").mark("tap", c.t - 0.3).to(3.6, vor).to(2.2, an, "strike").mark("tap", c.t - 0.3).to(7, weit).hold(2)
    c.to(2.8, wumm, "strike").mark("gong", c.t - 0.3).shake(9, 1.5).hold(4).to(10, S)
    return [c]


def pike(clips: list[Clip]) -> list[Clip]:
    S = haltung(clips)
    # die Fischerin: das Netz von der Schulter, zweimal über dem Kopf herum, dann fliegt es
    c = Clip("netzwurf", S)
    G = S.but(hip=(0, 1.2, 0.8), hipr=(0, -6, 0), belly=(-2, -2, 0), chest=(-4, -6, 0), look=(-4, 4, 0), rh=(-10.0, 8.0, -3.0), rup=(-0.10, -0.98, -0.16), redge=(0, 0.16, -0.98), relb=(-0.9, 0.4, 0.3), lhold=0.0,
              lh=(5.4, 1.0, -3.8), lup=(0, -0.7, -0.7), ledge=(0.7, 0, -0.7), lelb=(0.95, 0.2, 0.2), fr=(-3.2, 4.0, 40, 0, 0), fl=(2.6, -3.4, 4, 0, 0))
    c.to(6, G)
    for i in range(1, 9):
        a = 2 * math.pi * i / 4 + math.pi * 0.5
        c.to(2.6 if i > 1 else 4.0, G.but(lh=(6.6 + 2.8 * math.cos(a), -11.4, -2.6 + 2.8 * math.sin(a)), lup=(-0.84 * math.cos(a), -0.54, -0.84 * math.sin(a)), ledge=(-math.sin(a), 0, math.cos(a)), lelb=(0.95, -0.2, 0.2),
                                          chest=(-7 + 2 * math.sin(a), -6 + 5 * math.cos(a), 0), look=(-6, 4, 0)), "lin")
    wurf = S.but(hip=(0, 3.0, -2.8), hipr=(12, 26, 0), belly=(5, 8, 0), chest=(12, 22, 0), look=(2, -6, 0), rh=(-10.4, 7.6, 0.6), rup=(-0.16, -0.96, 0.24), redge=(0, -0.24, -0.97), lhold=0.0,
                 lh=(4.4, -1.6, -13.4), lup=(-0.05, -0.35, -0.93), ledge=(0.9, 0, -0.1), lelb=(0.9, 0.2, 0.2), fr=(-3.2, 5.6, 36, 20, 0), fl=(2.4, -6.4, 0, 0, 0))
    c.to(3.4, wurf, "strike", go=7, step=(0.0, 0.9)).mark("throw", c.t - 1.6).hold(5, wurf.but(lh=(3.6, 1.0, -13.8))).to(10, S)
    c.shown("wp_wurfnetz_weapon_l", 5.0, c.marks["throw"][0])
    return [c]


def knives(clips: list[Clip]) -> list[Clip]:
    from .truppen_moves import _salute
    S = haltung(clips)
    out = [_salute(haltung(clips, "steht"), "rechts")]
    # der Fuchs schlägt Haken: links, rechts, links – und sticht mit beiden Messern zu
    c = Clip("haken", S)
    tief = S.but(hip=(0, 5.6, 0.4), hipr=(18, 8, 0), belly=(8, 2, 0), chest=(14, 2, 0), look=(-6, 0, 0), rh=(-9.6, 8.6, 2.0), rup=(-0.45, -0.10, 0.88), redge=(0, -0.95, -0.1), lh=(9.6, 8.6, 2.0),
                 lup=(0.45, -0.10, 0.88), ledge=(0, -0.95, -0.1), relb=(-0.8, -0.1, 0.6), lelb=(0.8, -0.1, 0.6), fr=(-3.0, 3.6, 24, 30, 0), fl=(3.0, -3.6, 4, 0, 0))
    for i in range(3):
        s = 1 if i % 2 == 0 else -1
        c.to(3.0 if i else 5.0, tief.but(hipr=(18, 8, -7 * s), chest=(14, 2, -8 * s))).mark("hop")
        c.to(4, tief.but(hip=(1.4 * s, -1.2, 0), hipr=(6, 6, 12 * s), belly=(0, 0, 0), chest=(4, 0, 12 * s), rh=(-11.6, 3.0, 3.4), lh=(11.6, 3.0, 3.4), fr=(-3.4, 2.6, 24, 40, 4.0), fl=(3.4, -2.6, 4, 30, 5.0)), "out", step=(0.0, 1.0))
        c.to(2, tief, "in", step=(0.0, 1.0))
    stich = S.but(hip=(0, 3.8, -3.6), hipr=(16, 0, 0), belly=(6, 0, 0), chest=(12, 0, 0), look=(0, 0, 0), rh=(-3.8, 3.4, -12.6), rup=(0.10, -0.06, -0.99), redge=(0.3, 0.95, 0), lh=(3.8, 5.0, -12.4),
                  lup=(-0.10, -0.06, -0.99), ledge=(-0.3, 0.95, 0), fr=(-3.0, 6.4, 24, 30, 0), fl=(2.8, -7.4, 2, 0, 0))
    c.to(3, tief.but(rh=(-8.6, 6.0, 1.0), rup=(-0.1, 0.0, -0.99), redge=(0, 1, 0), lh=(8.6, 6.0, 1.0), lup=(0.1, 0.0, -0.99), ledge=(0, 1, 0)))
    c.to(3, stich, "strike", go=14, step=(0.0, 0.9)).mark("hit", c.t - 0.7).hold(3).to(10, S)
    out.append(c)
    return out


def great(clips: list[Clip]) -> list[Clip]:
    S = haltung(clips)
    # der Eber: den Baum ganz langsam hoch über den Kopf – und dann fällt er
    c = Clip("baumfall", S)
    hoch = S.but(hip=(-0.2, -0.6, 1.8), hipr=(-6, 12, 0), belly=(-8, 4, 0), chest=(-15, 8, 0), look=(4, 0, 0), rh=(-6.8, -9.8, 0.6), rup=(-0.10, -0.52, 0.85), redge=(0, -0.85, -0.52), relb=(-0.9, -0.2, 0.3),
                 fr=(-3.8, 4.0, 34, 0, 0), fl=(3.4, -3.2, 6, 0, 0))
    runter = S.but(hip=(0, 7.2, -2.4), hipr=(24, 0, 0), belly=(11, 0, 0), chest=(17, 0, 0), look=(10, 0, 0), rh=(-3.6, 12.6, -10.8), rup=(0.06, 0.20, -0.98), redge=(0, 0.98, 0.20), relb=(-0.9, 0.2, 0.3),
                   fr=(-3.8, 5.6, 28, 32, 0), fl=(3.4, -6.8, 4, 0, 0))
    c.to(5, S.but(hip=(-0.6, 3.4, 1.0), hipr=(8, 30, 0), chest=(10, 22, 0), rh=(-10.6, 8.0, 0.4), rup=(-0.50, -0.20, 0.84), redge=(0, -0.95, -0.2)))
    c.to(9, hoch).hold(6, hoch.but(chest=(-18, 8, 0), rh=(-6.8, -10.4, 1.4)))
    c.through(4.5, [(0.5, dict(rh=(-5.8, -4.6, -11.0), rup=(-0.06, -0.88, -0.46), redge=(0, 0.46, -0.88))), (1.0, dict(rh=runter.rh, rup=runter.rup, redge=runter.redge))], runter, go=8).mark("hit", c.t - 0.2)
    c.mark("quake", c.t - 0.2).shake(9, 2.2).hold(8).to(14, S, step=(0.2, 1.0))
    return [c]


def axes(clips: list[Clip]) -> list[Clip]:
    from .truppen_moves import _salute
    S = haltung(clips)
    out = [_salute(haltung(clips, "steht"), "rechts")]
    # die Nordfrau: erst fliegt die rechte Axt, dann die linke; beide kommen zurück, und sie fängt sie
    c = Clip("axtwurf", S)
    rw = S.but(hip=(-0.6, 1.8, 1.4), hipr=(0, 34, 0), belly=(-2, 12, 0), chest=(-4, 24, -4), look=(0, 0, 0), rh=(-10.6, -7.4, 2.6), rup=(-0.25, -0.60, 0.76), redge=(0, -0.78, -0.6), relb=(-0.7, -0.5, 0.5),
               fr=(-3.8, 4.4, 36, 0, 0), fl=(3.4, -3.6, 4, 0, 0))
    rr = S.but(hip=(0.4, 2.8, -2.2), hipr=(12, -24, 0), belly=(5, -8, 0), chest=(12, -22, 2), look=(2, 0, 0), rh=(-2.6, 1.4, -13.0), rup=(0.10, -0.10, -0.99), redge=(0, 0.99, -0.1),
               lh=(11.0, 4.0, 0.6), fr=(-3.6, 5.6, 24, 30, 0), fl=(3.4, -6.4, 4, 0, 0))
    lw = S.but(hip=(0.6, 1.8, 0.6), hipr=(0, -34, 0), belly=(-2, -12, 0), chest=(-4, -24, 4), look=(0, 0, 0), lh=(10.6, -7.4, 2.6), lup=(0.25, -0.60, 0.76), ledge=(0, -0.78, -0.6), lelb=(0.7, -0.5, 0.5),
               rh=(-6.0, 6.0, -9.0), fr=(-3.4, -3.6, 20, 0, 0), fl=(3.8, 4.4, 24, 10, 0))
    lr = S.but(hip=(-0.4, 2.8, -2.2), hipr=(12, 24, 0), belly=(5, 8, 0), chest=(12, 22, -2), look=(2, 0, 0), lh=(2.6, 1.4, -13.0), lup=(-0.10, -0.10, -0.99), ledge=(0, 0.99, -0.1),
               rh=(-11.0, 4.0, 0.6), fr=(-3.4, -6.4, 20, 0, 0), fl=(3.6, 5.6, 14, 30, 0))
    bereit = S.but(hip=(0, 3.4, 0.2), hipr=(8, 0, 0), belly=(3, 0, 0), chest=(4, 0, 0), look=(-2, 0, 0), rh=(-9.4, 3.0, -8.4), rup=(-0.2, -0.75, -0.6), redge=(0, 0.6, -0.8), lh=(9.4, 3.0, -8.4), lup=(0.2, -0.75, -0.6),
                   ledge=(0, 0.6, -0.8), fr=(-4.2, 2.8, 30, 0, 0), fl=(4.2, -2.8, 8, 0, 0))
    c.to(7, rw).to(3.2, rr, "strike", go=5, step=(0.0, 0.9)).mark("throw", c.t - 1.4).to(6, lw).to(3.2, lr, "strike", go=5, step=(0.0, 0.9)).mark("throw", c.t - 1.4)
    c.to(7, bereit).hold(10, bereit.but(hip=(0, 4.0, 0.2)))
    c.to(3, bereit.but(rh=(-8.0, -1.4, -10.4), chest=(0, -8, 0)), "out").mark("catch").to(4, bereit.but(rh=(-11.0, 4.0, -3.4), chest=(4, 16, 0)))
    c.to(3, bereit.but(lh=(8.0, -1.4, -10.4), chest=(0, 8, 0)), "out").mark("catch").to(4, bereit.but(lh=(11.0, 4.0, -3.4), chest=(4, -16, 0))).to(8, S)
    for hand, weg, da in zip("rl", c.marks["throw"], c.marks["catch"]):
        c.hidden(f"wp_axes_weapon_{hand}", weg, da)
    out.append(c)
    return out


def longsword(clips: list[Clip]) -> list[Clip]:
    S = haltung(clips)
    # der Fechtmeister: das Heft hoch neben der Schläfe, die Spitze auf den Gegner – wer ihn jetzt schlägt, hat schon verloren
    c = Clip("meisterhut", S)
    hut = S.but(hip=(-0.2, 2.6, 1.0), hipr=(4, 32, 0), belly=(1, 8, 0), chest=(0, 14, 0), look=(2, -2, 0), rh=(-6.6, -5.2, -3.6), rup=(0.20, 0.10, -0.97), redge=(0.1, -0.99, -0.08), relb=(-0.9, 0.0, 0.3),
                fr=(-3.2, 5.0, 46, 0, 0), fl=(2.6, -4.6, 0, 0, 0))
    c.to(6, hut).mark("auf").hold(11, hut.but(hip=(-0.2, 3.2, 1.0), chest=(2, 14, 0))).hold(11, hut).hold(10, hut.but(hip=(-0.2, 3.2, 1.0), chest=(2, 14, 0))).mark("zu").to(9, S)
    return [c]


#: Kampfart → ihre Künste
KUENSTE = {"halberd": halberd, "sword": sword, "pike": pike, "knives": knives, "great": great, "axes": axes, "long": longsword}


def dazu(art: str, mache):
    """Die Bewegungen einer Kampfart und die Künste dazu."""
    def alle() -> list[Clip]:
        clips = mache()
        return clips + KUENSTE[art](clips)
    return alle
