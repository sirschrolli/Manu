"""
Wie die Truppen stehen, gehen und kämpfen (seit 2.0) – je Waffe eine eigene Kampfart. Ohne Ziffer am Ende: in Ruhe (Wache, Marsch), mit
„2“ am Ende: im Kampf. Die Schläge heißen bei allen Kampfarten verschieden, damit der Server sie beim Namen nennen kann (TroopTimes).

Marken: "hit" Treffer, "shoot" Pfeil oder Bolzen fliegt, "throw" Topf fliegt, "cast" Zauber, "order" Befehl, "beat" Trommelschlag, "hook" der
Haken fasst, "roar" Gebrüll, "heal" der Verband sitzt, "horn" das Horn ertönt, "dash" Satz nach vorn, "jump" Absprung, "land" Aufprall.
"""
from __future__ import annotations

from . import brute_moves, fox_moves, knight_moves, truppen_alltag, truppen_arena_moves, truppen_diebe_moves
from .ansgar_moves import CUT
from .common_moves import common
from .kasimir_moves import LIFT, left_hand
from .mehr_moves import reactions
from .moves import Clip, breathe, gait
from .rig import Rig
from .truppen_waffen import BRACE, FULL

REST = dict(hip=(0.2, 0.1, 0.1), hipr=(0, 5, 0), belly=(0, 2, 0), chest=(1, 4, 0), look=(1, 0, 0), fr=(-2.5, 0.8, 16, 0, 0), fl=(2.5, -0.6, 12, 0, 0))
#: freie Linke hängt neben dem Leib
FREE_L = dict(lhold=0.0, lh=(7.8, 12.2, -1.8), lup=(0, -0.15, -0.99), ledge=(0, 1, 0), lelb=(0.8, 0.3, 0.7))
#: das Horn an den Lippen
HORN = dict(lh=(0.4, -6.4, -8.2), lup=(0.06, -0.30, -0.95), ledge=(0, -0.95, 0.30), lelb=(0.9, 0.3, 0.1))
FREE_R = dict(rh=(-7.8, 12.2, -1.8), rup=(0, -0.15, -0.99), redge=(0, 1, 0), relb=(-0.8, 0.3, 0.7))


def P(R: Rig) -> dict:
    return dict(rh=R.rh, rup=R.rup, redge=R.redge, lgrip=R.lgrip)


def L(R: Rig) -> dict:
    return dict(lh=R.lh, lup=R.lup, ledge=R.ledge)


def shift(R: Rig, x: float, y: float, z: float, **kw) -> Rig:
    """Der ganze Leib samt Händen um so viel versetzt (die Füße nicht)."""
    return R.but(**{**dict(hip=(R.hip[0] + x, R.hip[1] + y, R.hip[2] + z), rh=(R.rh[0] + x, R.rh[1] + y, R.rh[2] + z), lh=(R.lh[0] + x, R.lh[1] + y, R.lh[2] + z)), **kw})


def walks(rest: Rig, march: Rig, fight: Rig, run: Rig | None = None, bar: bool = False, width: float = 2.3, heavy: float = 1.0, quick: float = 1.0) -> list[Clip]:
    """Stehen, Gehen, Weichen, Seitwärts, Rennen – in Ruhe und im Kampf."""
    h = heavy
    out = [breathe("steht", rest, 64, bar=bar, amp=0.8, weapon=0.25, weight=0.9), breathe("steht2", fight, 40 * h ** 0.5, bar=bar, amp=1.3, weapon=0.7, weight=0.9)]
    out.append(gait("geht", march, 20 * h ** 0.4, 27, bar=bar, width=width * 0.9, lift=2.2, bob=0.8, sway=0.7 * h, roll=2.8 * h, twist=6, lean=2, carry=0.35))
    run = run if run is not None else march
    fast = run.but(hipr=(run.hipr[0] + 12, run.hipr[1] * 0.4, 0), belly=(run.belly[0] + 4, 2, 0), chest=(run.chest[0] + 6, run.chest[1] * 0.4, 0))
    g2 = fight.but(hipr=(fight.hipr[0], fight.hipr[1] * 0.55, 0), chest=(fight.chest[0], fight.chest[1] * 0.7, 0))
    out.append(gait("geht2", g2, 18 * h ** 0.4, 25, bar=bar, width=width, lift=2.1, bob=0.8, sway=0.7 * h, roll=2.6 * h, twist=5, lean=3, stomp=0.2 * h, carry=0.35))
    out.append(gait("weicht", march, 21, 20, bar=bar, width=width, back=True, lift=1.8, bob=0.6, sway=0.6, roll=2.0, twist=4, lean=1, carry=0.3))
    out.append(gait("weicht2", fight, 19, 21, bar=bar, width=width, back=True, lift=1.9, bob=0.6, sway=0.6, roll=2.0, twist=3, lean=1.5, carry=0.25))
    for n, sd in (("links", 1), ("rechts", -1)):
        out.append(gait(n, march, 21, 20, bar=bar, side=sd, width=width + 0.2, lift=1.7, bob=0.5, roll=1.4, twist=2, lean=1.5, carry=0.25))
        out.append(gait(n + "2", fight, 18, 21, bar=bar, side=sd, width=width + 0.2, lift=1.8, bob=0.5, roll=1.4, twist=2, lean=2, carry=0.2))
    for q, R in (("", fast), ("2", fast)):
        out.append(gait("rennt" + q, R, (11.5 if not q else 10.8) * h ** 0.3 / quick, 45 * quick, bar=bar, width=width * 0.85, lift=4.0, bob=1.4, sway=0.6, roll=2.8, twist=9, lean=4, stomp=0.3 * h, carry=0.45, plant=0.45, float_=1.2))
        if q == "":
            continue
    out = out[:-1]                                                                           # im Kampf rennt er wie auf dem Marsch: eine Bewegung genügt
    # auf der Flucht (Teil 10): tief gebeugt, die Schultern hochgezogen, so schnell die Beine tragen, die Arme rudern mit
    weg = run.but(hip=(0, 1.3, -0.9), hipr=(run.hipr[0] * 0.4 + 16, run.hipr[1] * 0.3, 0), belly=(6, 0, 0), chest=(9, run.chest[1] * 0.3, 0), look=(-10, 0, 0))
    out.append(gait("flieht", weg, 9.0 * h ** 0.25, 44, bar=bar, width=width * 0.8, lift=4.8, bob=1.9, sway=1.1, roll=4.4, twist=15, lean=6, carry=0.8, plant=0.40, float_=1.5))
    return out


def _order(B: Rig, bar: bool = False, frei: bool = True) -> Clip:
    """Der Befehl eines Hauptmanns: die Waffe hoch über den Kopf, dann weist sie nach vorn (``frei``: Die Linke lässt dabei los)."""
    c = Clip("befehl", B, bar)
    a = dict(lhold=0.0, lh=(9.8, 9.6, -2.8), lup=(0, 0, -1), lelb=(0.8, 0.4, 0.4)) if frei else {}
    z = dict(lhold=0.0, lh=(10.4, 8.4, -0.6), lup=(0, 0, -1), lelb=(0.7, 0.3, 0.6)) if frei else {}
    c.to(8, B.but(hip=(0, 0.1, 0.5), hipr=(-3, 10, 0), belly=(-5, 2, 0), chest=(-9, 10, 0), look=(-10, 0, 0), rh=(-9.8, -6.8, -3.2), rup=(-0.16, -0.98, 0.04), redge=(0.3, 0, -0.95), relb=(-0.8, -0.3, 0.2), **a))
    c.hold(5).to(4.5, B.but(hip=(0, 1.8, -1.8), hipr=(9, -14, 0), belly=(3, -6, 0), chest=(6, -16, 0), look=(2, 0, 0), rh=(-6.2, 1.2, -12.4), rup=(0.08, -0.34, -0.94), redge=(0, 0.94, -0.34), **z), "strike")
    c.mark("order", c.t - 1).hold(6).to(9, B)
    return c


def _salute(rest: Rig, mit: str = "links", bar: bool = False, low: float = 0.0) -> Clip:
    """Der Gruß der eigenen Soldaten: die Faust aufs Herz und ein knappes Nicken – oder mit dem Schwert („klinge“), aufrecht vor das Gesicht und zur Seite gesenkt."""
    c = Clip("gruesst", rest, bar)
    if mit == "klinge":
        up = rest.but(hip=(0, -0.1, 0.1), chest=(-4, 2, 0), look=(-2, 0, 0), rh=(-3.4, 0.4, -8.2), rup=(0.05, -0.995, -0.06), redge=(0.2, 0, -0.98), relb=(-0.9, 0.5, 0.1))
        low = rest.but(chest=(3, -4, 0), look=(8, 0, 0), rh=(-10.2, 9.2, -5.0), rup=(-0.52, 0.55, -0.65), redge=(0, -0.76, -0.65), relb=(-0.8, 0.4, 0.5))
        c.to(6, up, "out").hold(9).to(6, low, "out").hold(5).to(7, rest)
        return c
    hand = dict(rh=(-0.9, 1.5, -6.0), rup=(0.96, -0.12, -0.24), redge=(0, 0.2, -0.98), relb=(-0.95, 0.35, 0.1)) if mit == "rechts" else dict(
        lhold=0.0, lh=(0.9, 1.1 + low, -6.0), lup=(-0.96, -0.12, -0.24), ledge=(0, 0.2, -0.98), lelb=(0.95, 0.35, 0.1))
    up = rest.but(chest=(rest.chest[0] - 5, 0, 0), look=(-3, 0, 0), **hand)
    c.to(5, up, "snap").hold(9).to(4, up.but(look=(11, 0, 0), chest=(rest.chest[0] + 2, 0, 0))).hold(4).to(4, up).to(7, rest)
    return c


def _horn(B: Rig, **rechts) -> Clip:
    """Das Horn an den Lippen, die Waffe solange in der Rechten."""
    c = Clip("blaest", B)
    horn = B.but(**{**REST, "lhold": 0.0, **HORN, **rechts})
    c.to(7, horn.but(look=(-6, 0, 0), chest=(-3, 0, 0))).mark("horn").hold(24, horn.but(look=(-10, 0, 0), chest=(-6, 0, 0), lh=(0.4, -7.4, -7.6), lup=(0.06, -0.44, -0.90), ledge=(0, -0.9, 0.44))).to(8, B)
    c.shown("wp_horn_weapon_l", 3, 36)
    return c


def body(S: Rig, bar: bool = False, weight: float = 1.0, sit: dict | None = None, droop: dict | None = None, lying: dict | None = None, knee: dict | None = None) -> list[Clip]:
    """Getroffen werden, taumeln, knien, fallen (vornüber und auf den Rücken), jubeln."""
    out = [c for c in reactions(S, S, bar, weight, 0.0) if not c.name.endswith("2")]
    kn = knee or dict(rh=(-8.6, 14.6, -7.0), rup=(-0.5, 0.1, -0.86), redge=(0, -0.95, -0.2), lhold=0.0, lh=(5.0, 12.4, -7.4), lup=(0.2, 0, -1))
    want = ("taumelt", "kniet_nieder", "kniet", "steht_auf", "faellt")
    out += [c for c in common(S, S, kn, sit or dict(), bar=bar, droop=droop, lying=lying) if c.name in want]
    # auf den Rücken
    c = Clip("faellt2", S, bar)
    c.to(5, S.but(hip=(0.8, 1.4, 3.4), hipr=(-18, 10, 5), belly=(-10, 0, 0), chest=(-16, 6, 4), look=(-22, 8, 6), rh=(-10.6, 4.8, -1.0), rup=(-0.6, -0.5, -0.6), lhold=0.0, lh=(10.4, 4.2, -0.6), lup=(0.6, -0.5, -0.6),
                   fr=(-3.2, 5.6, 26, 0, 0), fl=(3.0, 1.0, 12, 22, 0.6)), "out", go=-8)
    c.to(7, Rig(hip=(0.4, 12.0, 6.6), hipr=(-84, 6, 3), belly=(-2, 0, 0), chest=(-2, 2, 0), look=(-78, 14, 0), rh=(-12.4, 22.0, 9.0), rup=(-0.75, 0.05, 0.66), redge=(0.66, 0, 0.75), lh=(12.2, 22.2, 10.0), lup=(0.7, 0.05, 0.7),
                ledge=(-0.7, 0, 0.7), fr=(-3.6, -2.0, 20, -30, 1.4), fl=(3.4, -4.0, 14, -46, 0.4)), "in", go=-6)
    c.shake(6, 1.1).hold(12)
    out.append(c)
    return out


# =============================================================================================
# Schwert und Schild · Langschwert · Bidenhänder · Hellebarde – vieles aus dem Fechtbuch der Herrscher
# =============================================================================================

def _take(source, names: dict) -> list[Clip]:
    out = []
    for c in source.clips():
        if c.name in names:
            c.name = names[c.name]
            out.append(c)
    missing = set(names.values()) - {c.name for c in out}
    assert not missing, missing
    return out


KS, KT = knight_moves.S, knight_moves.T


def sword() -> list[Clip]:
    rest = KS.but(**REST, rh=(-8.6, 11.4, -3.6), rup=(-0.12, 0.42, -0.90), redge=(0, -0.9, -0.42), relb=(-0.8, 0.4, 0.6), lh=(9.0, 10.6, -3.6), ledge=(0.80, 0, -0.60), lup=(0, -1, 0))
    march = rest.but(rh=(-7.2, 7.4, -5.6), rup=(-0.30, -0.82, 0.49), redge=(-0.2, -0.45, -0.87))
    out = walks(rest, march, KS, bar=True)
    out += _take(knight_moves, {"wall": "wall", "oberhau": "oberhau", "doppelhau": "doppelhau", "schildstoss": "schildstoss", "stich": "stich", "konter": "konter", "ansturm": "ansturm", "drehhau": "drehhau"})
    # Schildwall: dicht hinter dem Schild, das Schwert darüber; und der Stich daraus
    wall = KS.but(hip=(0, 3.4, 0.6), hipr=(9, 22, 0), belly=(4, 6, 0), chest=(8, 12, 0), look=(5, 0, 0), lh=(2.4, 6.6, -10.6), ledge=(0.04, 0.02, -1), lup=(0, -1, 0.0), rh=(-9.8, 1.2, -1.0), rup=(0.14, 0.02, -0.99),
                  redge=(0, 0.99, 0.02), relb=(-0.8, 0.1, 0.5), fr=(-3.2, 4.8, 34, 0, 0), fl=(2.4, -3.0, 0, 0, 0))
    out.append(breathe("schildwall", wall, 34, bar=True, amp=0.7, weapon=0.3, weight=0.3))
    c = Clip("wallstich", wall, True)
    c.to(4, wall.but(rh=(-10.4, 1.4, 2.0), chest=(6, 20, 0))).to(3, wall.but(hip=(0, 3.4, -1.0), rh=(-5.4, 0.8, -11.4), rup=(0.06, 0.12, -0.99), redge=(0, 0.99, 0.12), chest=(9, 0, 0), lh=(4.4, 6.8, -10.4), ledge=(0.2, 0, -0.98)), "strike", go=6).mark("hit", c.t - 0.7)
    c.hold(1).to(6, wall)
    out.append(c)
    c = Clip("jubelt", KS, True)
    up = KS.but(hip=(0, -0.2, 0.2), hipr=(-3, 6, 0), belly=(-4, 0, 0), chest=(-9, 4, 0), look=(-12, 0, 0), rh=(-9.6, -7.0, -2.6), rup=(-0.16, -0.98, -0.05), redge=(0.2, 0, -1), relb=(-0.8, -0.3, 0.2), fr=(-2.8, 1.0, 22, 0, 0), fl=(2.8, -1.0, 14, 0, 0))
    c.to(6, up)
    for _ in range(3):
        c.to(4, up.but(rh=(-9.6, -4.6, -3.2), hip=(0, 0.6, 0.2))).to(4, up)
    c.to(8, KS)
    out += [c, _order(KS, True, False)]
    out.append(_salute(rest, "klinge", True))
    return out + body(KS, True, 1.0, droop=dict(rup=(-0.62, 0.14, -0.77), redge=(-0.78, 0, 0.62)), lying=dict(rh=(-12.2, 21.4, -15.6), rup=(-0.72, 0.0, -0.69), redge=(-0.69, 0, 0.72)),
                      knee=dict(rh=(-8.6, 15.0, -7.6), rup=(-0.36, 0.24, -0.90), redge=(0, -0.96, -0.26), lh=(9.6, 11.4, -5.4), ledge=(0.7, 0, -0.7), lup=(0, -1, 0)))


TWO_LIE = dict(rh=(-12.0, 22.0, -15.0), rup=(-0.62, 0.02, -0.78), redge=(0.78, 0, -0.62))
TWO_KNEE = dict(rh=(-8.6, 14.8, -8.0), rup=(0.42, 0.10, -0.90), redge=(0, -0.99, -0.1), lhold=0.0, lh=(5.0, 12.4, -7.4), lup=(0.2, 0, -1))


def longsword() -> list[Clip]:
    rest = KT.but(**{**REST, **FREE_L}, rh=(-8.4, 11.2, -3.8), rup=(-0.10, 0.36, -0.93), redge=(0, -0.93, -0.36))
    march = rest.but(rh=(-7.0, 7.2, -5.8), rup=(-0.28, -0.84, 0.46), redge=(-0.2, -0.42, -0.88), lh=(6.2, 9.4, -3.4), lup=(0.3, 0, -0.95))
    out = walks(rest, march, KT)
    out += _take(knight_moves, {"zornhau": "zornhau", "halbschwert": "halbschwert", "scheitelhau": "scheitelhau", "windmuehle": "windmuehle", "unterhau": "unterhau", "wirbelhau": "wirbelhau", "befehl2": "befehl"})
    out.append(_parry(KT))
    # das Horn an die Lippen
    c = Clip("blaest", KT)
    horn = KT.but(**REST, lhold=0.0, **HORN, rh=(-9.4, 9.8, -4.6), rup=(-0.28, -0.60, -0.75), redge=(0, 0.78, -0.62))
    c.to(7, horn.but(look=(-6, 0, 0), chest=(-3, 0, 0))).mark("horn").hold(24, horn.but(look=(-10, 0, 0), chest=(-6, 0, 0), lh=(0.4, -7.4, -7.6), lup=(0.06, -0.44, -0.90), ledge=(0, -0.9, 0.44))).to(8, KT)
    c.shown("wp_horn_weapon_l", 3, 36)
    out.append(c)
    c = Clip("jubelt", KT)
    up = KT.but(hip=(0, -0.2, 0.2), hipr=(-3, 6, 0), belly=(-4, 0, 0), chest=(-9, 4, 0), look=(-12, 0, 0), rh=(-6.4, -8.0, -4.4), rup=(-0.10, -0.99, 0.0), redge=(0.2, 0, -1), relb=(-0.9, -0.3, 0.2), lelb=(0.9, -0.2, 0.2))
    c.to(7, up)
    for _ in range(2):
        c.to(5, up.but(rh=(-6.4, -5.4, -5.0), hip=(0, 0.6, 0.2))).to(5, up)
    c.to(9, KT)
    out.append(c)
    out.append(_salute(rest, "klinge"))
    return out + body(KT, weight=1.2, lying=TWO_LIE, knee=TWO_KNEE)


def _parry(B: Rig, name: str = "blockt") -> Clip:
    """Mit der Waffe in beiden Händen quer abgefangen."""
    c = Clip(name, B)
    up = B.but(hip=(B.hip[0], B.hip[1] + 0.8, B.hip[2] - 0.2), hipr=(B.hipr[0] + 3, B.hipr[1] * 0.4, 0), chest=(B.chest[0] + 2, B.chest[1] * 0.3, 0), rh=(-6.6, 0.2, -10.4), rup=(-0.92, -0.38, -0.05), redge=(0, 0, -1),
               relb=(-0.9, 0.2, 0.2), lelb=(0.9, 0.3, 0.2))
    c.to(3, up, "snap").to(2.5, up.but(hip=(B.hip[0], B.hip[1] + 1.8, B.hip[2] + 1.4), chest=(B.chest[0] - 5, B.chest[1] * 0.3, 0), look=(-4, 0, 0), rh=(-6.6, 1.6, -8.6)), "out").to(6, B)
    return c


def greatsword() -> list[Clip]:
    S = KT.but(rh=(-7.0, 7.0, -6.8), rup=(-0.42, -0.88, -0.22), lgrip=-5.4, fr=(-3.6, 3.6, 32, 0, 0), fl=(3.2, -3.4, 6, 0, 0))
    rest = S.but(**{**REST, **FREE_L, "lh": (6.4, 8.8, -3.0), "lup": (0.5, 0, -0.87), "lelb": (0.9, 0.3, 0.5)}, rh=(-6.8, 7.0, -6.2), rup=(-0.26, -0.82, 0.51), redge=(-0.2, -0.48, -0.86))
    out = walks(rest, rest, S, heavy=1.25, width=2.7)
    out += _take(knight_moves, {"zornhau": "zornhau", "scheitelhau": "scheitelhau", "windmuehle": "windmuehle", "wirbelhau": "wirbelhau", "unterhau": "unterhau"})
    out += _take(brute_moves, {"rundhieb": "rundhieb", "knieholz": "knieholz", "stampfer": "stampfer"})
    out.append(_parry(S))
    c = Clip("jubelt", S)
    up = S.but(hip=(0, -0.2, 0.2), hipr=(-4, 6, 0), belly=(-5, 0, 0), chest=(-10, 4, 0), look=(-14, 0, 0), rh=(-9.4, -7.4, -2.4), rup=(-0.14, -0.99, 0.0), redge=(0.2, 0, -1), lhold=0.0, lh=(10.6, -4.6, -3.0), lup=(0, -1, 0), lelb=(0.8, -0.2, 0.3))
    c.to(8, up).hold(6).to(5, up.but(rh=(-9.4, -5.0, -3.0), hip=(0, 0.8, 0.2))).to(5, up).hold(4).to(9, S)
    out += [c, _order(S), _horn(S, rh=(-7.4, 6.6, -6.0), rup=(-0.30, -0.80, 0.52), redge=(-0.2, -0.50, -0.84))]
    out.append(_salute(rest))
    return out + body(S, weight=1.3, lying=TWO_LIE, knee=TWO_KNEE)


def halberd() -> list[Clip]:
    S = brute_moves.S.but(hip=(0, 1.2, 0.2), hipr=(4, 22, 0), belly=(2, 6, 0), chest=(4, 12, 0), look=(3, 0, 0), rh=(-7.2, 5.6, -6.2), rup=(-0.16, -0.84, -0.52), redge=(0.2, 0.5, -0.84), lgrip=-6.6, fr=(-3.0, 3.6, 34, 0, 0), fl=(2.6, -3.4, 4, 0, 0))
    rest = S.but(**{**REST, **FREE_L}, rh=(-8.8, 9.2, -5.2), rup=(-0.02, -1, 0.02), redge=(0.2, 0, -0.98), relb=(-0.9, 0.4, 0.4))
    march = rest.but(rh=(-6.8, 6.2, -6.0), rup=(-0.14, -0.86, 0.49), redge=(-0.1, -0.48, -0.87))
    out = walks(rest, march, S, width=2.5, heavy=1.1)
    out += _take(brute_moves, {"spalter": "spalter", "rundhieb": "rundhieb", "bartgriff": "haken", "stielstoss": "stielstoss", "knieholz": "knieholz"})
    draw = S.but(hip=(-0.4, 1.8, 1.8), hipr=(3, 42, 0), belly=(1, 12, 0), chest=(2, 24, 0), look=(2, -4, 0), rh=(-7.6, 5.2, 0.6), rup=(0.16, -0.06, -0.98), redge=(0.98, 0, 0.16), relb=(-0.6, 0.0, 0.8), lgrip=8.4, lelb=(0.8, 0.6, 0.2),
                 fr=(-3.0, 4.6, 44, 0, 0), fl=(2.4, -2.8, 2, 0, 0))
    out_ = S.but(hip=(0, 3.0, -3.4), hipr=(12, 4, 0), belly=(4, 0, 0), chest=(8, -2, 0), look=(3, 0, 0), rh=(-5.2, 4.0, -8.0), rup=(0.10, -0.06, -0.99), redge=(0.99, 0, 0.10), relb=(-0.8, 0.2, 0.4), lgrip=4.6, lelb=(0.8, 0.6, 0.2),
                 fr=(-3.0, 6.2, 30, 30, 0), fl=(2.6, -7.2, 0, 0, 0))
    c = Clip("stoss", S)
    c.to(7, draw).to(3.5, out_, "strike", go=14, step=(0.0, 0.9)).mark("hit", c.t - 0.8).hold(1.5).to(5, draw.but(hip=(-0.2, 1.8, 0.8))).to(6, S)
    out.append(c)
    c = Clip("doppelstoss", S)
    c.to(6, draw).to(3, out_, "strike", go=9, step=(0.0, 0.9)).mark("hit", c.t - 0.7)
    c.to(4.5, draw.but(rh=(-7.4, 3.4, 0.4), rup=(0.14, 0.06, -0.99), fl=(2.4, -4.0, 2, 0, 0))).to(3, out_.but(rh=(-5.2, 2.0, -8.6), rup=(0.10, 0.12, -0.99)), "strike", go=11, step=(0.0, 0.9)).mark("hit", c.t - 0.7)
    c.hold(1.5).to(9, S)
    out.append(c)
    guard = S.but(hip=(0, 2.2, 0.6), hipr=(6, 38, 0), belly=(2, 8, 0), chest=(4, 16, 0), rh=(-7.4, 6.4, 2.0), rup=(0.18, -0.10, -0.98), redge=(0.98, 0, 0.18), relb=(-0.6, 0.0, 0.8), lgrip=9.0, fr=(-3.2, 4.8, 44, 0, 0), fl=(2.4, -4.2, 0, 0, 0))
    out.append(breathe("stemmt", guard, 36, amp=0.8, weapon=0.4, weight=0.4))
    out.append(_parry(S))
    c = Clip("jubelt", S)
    up = S.but(hip=(0, -0.2, 0.2), hipr=(-3, 6, 0), belly=(-4, 0, 0), chest=(-9, 4, 0), look=(-12, 0, 0), rh=(-9.4, -5.4, -4.0), rup=(-0.10, -0.99, 0.0), redge=(0.2, 0, -1), lhold=0.0, lh=(10.4, 6.4, -3.0), lup=(0, -0.4, -0.9))
    c.to(7, up)
    for _ in range(2):
        c.to(5, up.but(rh=(-9.4, -2.6, -4.6), hip=(0, 0.6, 0.2))).to(5, up)
    c.to(9, S)
    out += [c, _order(S), _horn(S, rh=(-9.0, 8.6, -5.4), rup=(-0.04, -1, 0.02), redge=(0.2, 0, -0.98))]
    out.append(_salute(rest))
    return out + body(S, weight=1.1, lying=TWO_LIE, knee=TWO_KNEE)


# =============================================================================================
# Spieß
# =============================================================================================

def pike() -> list[Clip]:
    rest = Rig(**{**REST, **FREE_L}, rh=(-8.8, 7.2, -5.4), rup=(-0.02, -1, 0.02), redge=(0, 0, -1), relb=(-0.9, 0.5, 0.4))
    march = rest.but(rh=(-7.0, 5.4, -6.4), rup=(-0.10, -0.84, 0.53), redge=(0, -0.53, -0.84))
    S = Rig(hip=(0, 1.6, 0.6), hipr=(5, 40, 0), belly=(2, 8, 0), chest=(3, 16, 0), look=(2, 0, 0), rh=(-7.6, 6.0, 4.0), rup=(0.18, -0.05, -0.98), redge=(0, 1, -0.05), relb=(-0.6, -0.1, 0.8), lgrip=12.0, lhold=1, lelb=(0.8, 0.7, 0.2),
            fr=(-3.2, 4.8, 48, 0, 0), fl=(2.2, -4.4, 0, 0, 0))
    out = walks(rest, march, S, run=S.but(rh=(-8.0, 7.4, 2.6), rup=(0.14, -0.22, -0.96), lgrip=10.5), width=2.4)
    back = S.but(hip=(-0.3, 1.8, 1.8), chest=(1, 22, 0), rh=(-7.8, 5.6, 6.8), rup=(0.18, -0.03, -0.98))
    ext = S.but(hip=(0, 2.8, -3.0), hipr=(11, 14, 0), belly=(4, 2, 0), chest=(7, 2, 0), look=(3, 0, 0), rh=(-5.4, 4.2, -6.4), rup=(0.10, -0.03, -0.99), relb=(-0.8, 0.1, 0.4), lgrip=5.0, fr=(-3.2, 6.6, 34, 30, 0), fl=(2.4, -7.0, 0, 0, 0))
    c = Clip("stoss", S)
    c.to(6, back).to(3.5, ext, "strike", go=12, step=(0.0, 0.9)).mark("hit", c.t - 0.8).hold(1.5).to(9, S)
    out.append(c)
    high = S.but(hip=(-0.3, 1.0, 1.6), chest=(-2, 24, 0), look=(3, 0, 0), rh=(-7.6, -2.8, 5.0), rup=(0.16, 0.10, -0.98), redge=(0, 1, 0.1), relb=(-0.8, -0.3, 0.5), lelb=(0.8, 0.3, 0.2), lgrip=11.0)
    c = Clip("stoss_hoch", S)
    c.to(7, high).to(3.5, ext.but(rh=(-5.8, -1.8, -6.4), rup=(0.10, 0.16, -0.98), redge=(0, 0.98, 0.16), chest=(10, 2, 0)), "strike", go=12, step=(0.0, 0.9)).mark("hit", c.t - 0.8).hold(1.5).to(9, S)
    out.append(c)
    c = Clip("doppelstoss", S)
    c.to(5, back).to(3, ext, "strike", go=8, step=(0.0, 0.9)).mark("hit", c.t - 0.7).to(4, back.but(fl=(2.2, -4.0, 0, 0, 0))).to(3, ext.but(rh=(-5.6, 6.4, -6.0), rup=(0.10, 0.08, -0.99)), "strike", go=8, step=(0.0, 0.9)).mark("hit", c.t - 0.7)
    c.hold(1).to(9, S)
    out.append(c)
    # zu nah für den Spieß: mit dem Schaft quer vor die Brust
    near = S.but(hip=(0, 1.4, 0.6), hipr=(4, 6, 0), chest=(3, 2, 0), rh=(-7.4, 5.0, -7.6), rup=(-0.30, -0.92, 0.25), redge=(0, -0.25, -0.97), lgrip=-8.0, lelb=(0.8, 0.5, 0.2), relb=(-0.9, 0.3, 0.3))
    c = Clip("schaftstoss", S)
    c.to(6, near).to(3, near.but(hip=(0, 1.8, -2.2), hipr=(10, 0, 0), chest=(8, -6, 0), rh=(-7.0, 3.2, -11.8)), "strike", go=8, step=(0.0, 0.9)).mark("hit", c.t - 0.5).shake(3, 0.5).to(9, S)
    out.append(c)
    # gestemmt: das Ende am Boden unter dem Fuß, die Spitze schräg hoch gegen Reiter
    set_ = Rig(hip=(0, 6.0, 0.8), hipr=(12, 34, 0), belly=(5, 6, 0), chest=(8, 12, 0), look=(-2, 0, 0), rh=(-4.6, 14.2, -3.6), rup=(0.06, -0.50, -0.86), redge=(0, 0.86, -0.5), relb=(-0.8, 0.0, 0.6), lgrip=9.6, lhold=1, lelb=(0.8, 0.6, 0.1),
               fr=(-2.8, 7.8, 14, 52, 0), fl=(2.4, -5.6, 0, 0, 0))
    c = Clip("stemmt_an", S)
    c.to(9, set_)
    out.append(c)
    out.append(breathe("stemmt", set_, 40, amp=0.7, weapon=0.15, weight=0.2))
    c = Clip("jubelt", rest)
    for _ in range(3):
        c.to(4, rest.but(rh=(-8.8, 3.6, -5.8), look=(-10, 0, 0), chest=(-4, 0, 0))).to(4, rest.but(look=(-6, 0, 0))).mark("land")
    c.to(5, rest)
    out.append(c)
    out.append(_salute(rest))
    return out + body(S, weight=1.0, lying=dict(rh=(-13.0, 22.4, -12.0), rup=(-0.45, 0.02, -0.89), redge=(0.89, 0, -0.45)), knee=dict(rh=(-9.4, 14.6, -6.0), rup=(-0.02, -1, 0), redge=(0, 0, -1), lhold=0.0, lh=(5.0, 12.4, -7.4), lup=(0.2, 0, -1)),
                      droop=dict(rh=(-10.0, 12.0, -4.0), rup=(-0.30, -0.55, -0.78), redge=(0, 0.8, -0.6)))


# =============================================================================================
# zwei Äxte
# =============================================================================================

def axes() -> list[Clip]:
    S = Rig(hip=(0, 2.4, 0.4), hipr=(9, 10, 0), belly=(5, 2, 0), chest=(8, 4, 0), look=(2, 0, 0), rh=(-10.0, 6.2, -5.4), rup=(-0.34, -0.82, -0.46), redge=(0.2, 0.42, -0.88), relb=(-0.9, 0.3, 0.5),
            lh=(9.6, 8.0, -6.8), lup=(0.34, -0.74, -0.58), ledge=(-0.2, 0.55, -0.81), lelb=(0.9, 0.3, 0.5), fr=(-3.8, 3.2, 30, 0, 0), fl=(3.6, -3.4, 10, 0, 0))
    rest = S.but(hip=(0, 0.6, 0.2), hipr=(2, 4, 0), belly=(2, 0, 0), chest=(4, 0, 0), look=(4, 0, 0), rh=(-9.0, 11.8, -3.0), rup=(-0.10, 0.40, -0.91), redge=(0, 0.91, 0.40), lh=(9.0, 11.8, -2.6), lup=(0.10, 0.36, -0.93), ledge=(0, 0.93, 0.36),
                 fr=(-3.4, 1.4, 22, 0, 0), fl=(3.4, -1.0, 18, 0, 0))
    out = walks(rest, rest, S, run=S.but(rh=(-10.4, 6.8, -2.0), rup=(-0.40, -0.70, 0.59), redge=(0, -0.6, -0.8), lh=(10.4, 7.0, -1.6), lup=(0.40, -0.68, 0.61), ledge=(0, -0.6, -0.8)), width=3.0, heavy=1.15, quick=1.08)
    RB = S.but(hip=(-0.5, 1.8, 1.0), hipr=(4, 34, 0), belly=(2, 12, 0), chest=(2, 22, -4), rh=(-11.6, -0.6, 1.4), rup=(-0.48, -0.66, 0.58), redge=(-0.5, -0.2, -0.84), relb=(-0.7, -0.1, 0.7))
    LB = S.but(hip=(0.6, 2.2, -0.6), hipr=(9, -28, 0), belly=(4, -10, 0), chest=(8, -22, 3), rh=(-5.4, 9.4, -9.4), rup=(0.20, -0.42, -0.88), redge=(0, 0.9, -0.42), lh=(11.4, 0.0, 0.8), lup=(0.50, -0.66, 0.56), ledge=(0.5, -0.2, -0.84),
               lelb=(0.7, -0.1, 0.7), fr=(-3.4, 2.4, 14, 26, 0), fl=(3.4, -5.0, 10, 0, 0))
    c = Clip("wechsel", S)
    c.to(5, RB).through(4.5, CUT + [(1.0, L(LB))], LB, go=9).mark("hit", c.t - 2.0)
    c.through(4.5, left_hand(CUT) + [LIFT, (1.0, P(RB))], RB.but(fr=(-3.8, -4.4, 20, 0, 0), fl=(3.4, 2.8, 24, 20, 0)), go=9).mark("hit", c.t - 2.0)
    c.through(4.5, CUT + [(1.0, L(LB))], LB, go=9).mark("hit", c.t - 2.0).to(9, S)
    out.append(c)
    wide = S.but(hip=(0, 1.0, 1.2), hipr=(-2, 0, 0), belly=(-3, 0, 0), chest=(-8, 0, 0), look=(0, 0, 0), rh=(-13.0, 1.2, -1.6), rup=(-0.80, -0.55, 0.24), redge=(0.2, -0.4, -0.9), relb=(-0.6, 0.0, 0.7), lh=(13.0, 1.2, -1.6), lup=(0.80, -0.55, 0.24),
                 ledge=(-0.2, -0.4, -0.9), lelb=(0.6, 0.0, 0.7))
    shut = S.but(hip=(0, 2.6, -2.6), hipr=(13, 0, 0), belly=(5, 0, 0), chest=(11, 0, 0), look=(4, 0, 0), rh=(3.4, 7.0, -12.0), rup=(0.62, -0.20, -0.76), redge=(0.6, 0.6, 0.4), relb=(-0.8, 0.4, 0.2), lh=(-3.0, 4.6, -13.2), lup=(-0.62, -0.24, -0.75),
                 ledge=(-0.6, 0.6, 0.4), lelb=(0.8, 0.3, 0.2), fl=(3.4, -5.8, 8, 0, 0), fr=(-3.6, 3.8, 20, 24, 0))
    c = Clip("kreuz", S)
    c.to(7, wide).hold(1.5).through(4, [(0.5, dict(rh=(-7.0, 2.8, -12.4), rup=(-0.40, -0.44, -0.80), redge=(0.8, 0.3, -0.5), lh=(7.2, 1.2, -12.8), lup=(0.40, -0.48, -0.78), ledge=(-0.8, 0.3, -0.5))), (1.0, {**P(shut), **L(shut)})], shut, go=12).mark("hit", c.t - 1.6)
    c.hold(2).through(9, [(0.45, dict(rh=(-6.4, 3.0, -11.6), rup=(-0.20, -0.86, -0.46), redge=(0.2, 0.4, -0.9), lh=(6.6, 3.4, -11.6), lup=(0.20, -0.86, -0.46), ledge=(-0.2, 0.4, -0.9))), (1.0, {**P(S), **L(S)})], S, ease="io")
    out.append(c)
    over = S.but(hip=(0, -2.0, 0.2), hipr=(2, 0, 0), belly=(-7, 0, 0), chest=(-12, 0, 0), look=(8, 0, 0), rh=(-7.6, -9.6, 0.4), rup=(-0.16, -0.62, 0.77), redge=(0, -0.78, -0.62), relb=(-0.9, -0.3, 0.2), lh=(7.6, -9.6, 0.4), lup=(0.16, -0.62, 0.77),
                 ledge=(0, -0.78, -0.62), lelb=(0.9, -0.3, 0.2), fr=(-3.2, 4.0, 12, 40, 3.4), fl=(3.2, -1.0, 8, 26, 5.6))
    land = S.but(hip=(0, 5.6, -1.8), hipr=(18, 0, 0), belly=(8, 0, 0), chest=(13, 0, 0), look=(16, 0, 0), rh=(-5.4, 12.4, -12.4), rup=(0.06, 0.16, -0.98), redge=(0, 0.98, 0.16), lh=(5.4, 12.4, -12.4), lup=(-0.06, 0.16, -0.98), ledge=(0, 0.98, 0.16),
                 fr=(-3.6, 4.4, 20, 30, 0), fl=(3.4, -6.4, 8, 0, 0))
    c = Clip("sprung", S)
    c.to(6, S.but(hip=(0, 5.2, 0.8), hipr=(18, 6, 0), chest=(12, 0, 0), rh=(-11.0, 9.0, 0.6), rup=(-0.40, -0.30, 0.87), redge=(0, -0.9, -0.4), lh=(10.8, 9.2, 0.4), lup=(0.40, -0.30, 0.87), ledge=(0, -0.9, -0.4)))
    c.mark("jump").to(5, over, "out", step=(0.0, 1.0)).hold(3)
    c.through(4, [(0.5, dict(rh=(-6.4, -5.6, -11.0), rup=(-0.06, -0.90, -0.44), redge=(0, 0.44, -0.9), lh=(6.4, -5.6, -11.0), lup=(0.06, -0.90, -0.44), ledge=(0, 0.44, -0.9))), (1.0, {**P(land), **L(land)})], land, step=(0.0, 0.8)).mark("hit", c.t - 0.2)
    c.shake(5, 1.4).hold(2).to(11, S)
    out.append(c)
    ext = S.but(hip=(0, 2.0, 0), hipr=(4, 0, 0), belly=(2, 0, 0), chest=(4, 0, 0), rh=(-13.2, 5.0, -3.0), rup=(-0.93, -0.18, -0.32), redge=(0.32, 0, -0.95), relb=(-0.4, 0.4, 0.6), lh=(13.2, 5.6, -2.0), lup=(0.95, -0.16, 0.26), ledge=(0.26, 0, -0.96),
                lelb=(0.4, 0.4, 0.6), fr=(-3.4, 0.6, 14, 0, 0), fl=(3.4, -0.6, 14, 0, 0))
    c = Clip("wirbel", S)
    c.to(5, RB.but(lh=(8.0, 7.4, -9.0))).to(3, ext, "in")
    t0 = c.t
    c.spin(15, 2.0, ext, ease="io", go=20, dance=1.8)
    for i in range(4):
        c.mark("hit", t0 + 3.4 + i * 2.9)
    c.to(9, S)
    out.append(c)
    c = Clip("haken", S)                                                                     # die Linke reißt den Schild weg, die Rechte schlägt nach
    hook = S.but(hip=(0, 2.4, -2.0), hipr=(10, -20, 0), chest=(9, -14, 0), lh=(3.4, 4.0, -13.6), lup=(-0.30, -0.70, -0.65), ledge=(0, 0.68, -0.73), rh=(-11.2, 2.4, 0.4), rup=(-0.44, -0.70, 0.56), redge=(-0.4, -0.3, -0.86), fl=(3.4, -5.6, 8, 0, 0))
    c.to(5, RB.but(lh=(8.6, 2.0, -8.0), lup=(0.2, -0.9, -0.38))).to(3, hook, "strike", go=8).mark("hook", c.t - 0.6)
    c.to(4, hook.but(hip=(0, 2.8, 0.8), hipr=(4, 14, 0), chest=(2, 16, 0), lh=(10.0, 7.4, -6.6), lup=(0.3, -0.7, -0.64)), "out")
    c.through(4.5, CUT + [(1.0, L(LB))], LB, go=9).mark("hit", c.t - 2.0).to(9, S)
    out.append(c)
    c = Clip("gebruell", S)
    roar = S.but(hip=(0, 1.6, 0.6), hipr=(-6, 0, 0), belly=(-9, 0, 0), chest=(-18, 0, 0), look=(-22, 0, 0), rh=(-13.4, 2.0, -2.6), rup=(-0.66, -0.74, 0.10), redge=(0.2, 0, -1), relb=(-0.6, 0.2, 0.7), lh=(13.4, 2.0, -2.6), lup=(0.66, -0.74, 0.10), ledge=(-0.2, 0, -1),
                 lelb=(0.6, 0.2, 0.7), fr=(-4.2, 2.0, 28, 0, 0), fl=(4.0, -2.0, 20, 0, 0))
    c.to(6, S.but(hip=(0, 4.0, 0.4), hipr=(16, 0, 0), chest=(16, 0, 0), look=(20, 0, 0), rh=(-7.0, 10.0, -7.4), lh=(7.0, 10.0, -7.4))).to(5, roar, "out").mark("roar")
    for i in range(5):
        c.to(2.4, roar.but(chest=(-16, 3 if i % 2 else -3, 0), look=(-20, -4 if i % 2 else 4, 0)))
    c.to(9, S)
    out.append(c)
    c = Clip("blockt", S)
    cross = S.but(hip=(0, 2.8, 0.2), rh=(-1.6, 1.6, -11.6), rup=(0.62, -0.78, -0.10), redge=(0.2, 0, -0.98), lh=(1.8, 2.4, -10.4), lup=(-0.62, -0.78, -0.10), ledge=(-0.2, 0, -0.98))
    c.to(3, cross, "snap").to(2.5, cross.but(hip=(0, 3.6, 1.6), chest=(2, 0, 0), rh=(-1.6, 3.0, -10.0), lh=(1.8, 3.8, -8.8)), "out").to(6, S)
    out.append(c)
    c = Clip("jubelt", S)
    up = roar.but(rh=(-9.6, -7.0, -2.4), rup=(-0.16, -0.98, 0.05), lh=(9.6, -7.0, -2.4), lup=(0.16, -0.98, 0.05), relb=(-0.8, -0.2, 0.3), lelb=(0.8, -0.2, 0.3), chest=(-10, 0, 0))
    c.to(6, up)
    for _ in range(2):
        c.to(4, up.but(rh=(-4.6, -5.0, -6.4), rup=(0.40, -0.90, -0.10), lh=(4.6, -5.0, -6.4), lup=(-0.40, -0.90, -0.10))).mark("clang", c.t).to(4, up)
    c.to(8, S)
    out.append(c)
    low = dict(rh=(-8.6, 15.0, -7.0), rup=(-0.4, 0.2, -0.9), redge=(0, 0.9, 0.2), lh=(8.6, 15.0, -7.0), lup=(0.4, 0.2, -0.9), ledge=(0, 0.9, 0.2))
    out.append(_order(S, False, False))
    return out + body(S, weight=1.4, knee=low, lying=dict(rh=(-12.2, 21.6, -15.6), rup=(-0.72, 0.0, -0.69), redge=(-0.69, 0, 0.72), lh=(11.4, 21.6, -15.0), lup=(0.7, 0, -0.7), ledge=(0.7, 0, 0.7)))


# =============================================================================================
# Bogen
# =============================================================================================

def _stages(c: Clip, bows, times: list[tuple[int, float, float]]) -> Clip:
    """Welche Spannung des Bogens wann zu sehen ist: [(Stufe, von, bis), …]; außerhalb die entspannte."""
    for b in bows:
        for d, t0, t1 in times:
            c.shown(f"{b}_weapon_l_d{d}", t0, t1)
        c.hidden(f"{b}_weapon_l_d0", times[0][1], times[-1][2])
    return c


BOWS = ("wp_bow", "wp_longbow")


def _archer(low: float = 0.0, seat: bool = False) -> dict:
    """Die Haltungen eines Schützen. ``low``: so viel tiefer sitzt er (im Sattel)."""
    aim = Rig(hip=(0, 0.4, 0.2), hipr=(0, 62 if not seat else 14, 0), belly=(0, 6 if not seat else 22, 0), chest=(0, 8 if not seat else 34, 0), look=(0, 0, 0), lh=(-1.2, -0.8, -16.8), lup=(0.10, -0.99, 0.0), ledge=(0.20, 0, -0.98), lelb=(0.9, 0.5, -0.1),
              rh=(-3.9, -0.8, -16.8 + BRACE + 1.0), rup=(0, -1, 0), redge=(0, 0, -1), relb=(-0.5, -0.45, 0.75), fr=(-2.4, 4.4, 62, 0, 0), fl=(1.6, -3.8, 8, 0, 0))
    n = (-0.20, 0.0, 0.98)

    def at(depth: float) -> tuple:                                                           # die Faust an der Sehne, so weit ausgezogen
        return tuple(a + b * (depth + 0.6) for a, b in zip(aim.lh, n))
    return dict(aim=aim, at=at)


def bow() -> list[Clip]:
    a = _archer()
    aim, at = a["aim"], a["at"]
    rest = Rig(**{**REST, **FREE_R}, lh=(8.0, 10.6, -3.6), lup=(0.05, -0.95, -0.30), ledge=(0.24, -0.29, -0.93), lelb=(0.8, 0.5, 0.5))
    S = Rig(hip=(0, 1.0, 0.2), hipr=(2, 40, 0), belly=(1, 6, 0), chest=(2, 10, 0), look=(1, 0, 0), lh=(3.0, 7.0, -11.4), lup=(0.36, -0.90, -0.25), ledge=(0.10, -0.22, -0.97), lelb=(0.8, 0.6, 0.2),
            rh=(-3.2, 8.0, -7.6), rup=(0.2, -0.9, -0.3), redge=(0, 0.3, -0.95), relb=(-0.8, 0.4, 0.4), fr=(-2.6, 3.6, 46, 0, 0), fl=(2.0, -3.2, 6, 0, 0))
    out = walks(rest, rest, S, run=rest.but(lh=(8.6, 9.0, -3.0), lup=(0.05, -0.55, -0.83), ledge=(0.2, 0.8, -0.55)), quick=1.05)
    reach = S.but(hip=(0, 0.6, 0.2), chest=(-3, 16, 0), look=(0, 0, 0), rh=(-6.0, -2.4, 4.6), rup=(-0.3, -0.8, 0.5), redge=(-0.4, -0.4, -0.8), relb=(-0.6, -0.8, 0.0), lh=(0.0, 4.4, -13.4), lup=(0.30, -0.95, 0.0))

    def draw(name: str, up: float = 0.0, fast: float = 1.0) -> tuple[Clip, Rig]:
        """Pfeil aus dem Köcher, auf die Sehne, ausziehen. ``up``: so viel Grad nach oben (für den Pfeilregen)."""
        import math
        c = Clip(name, S)
        r = math.radians(up)

        def lift(v, w: float = 1.0):                                                         # um die Schultern nach oben gedreht
            y, z = v[1] + 1.0, v[2]
            return (v[0], y * math.cos(r) + z * math.sin(r) - 1.0, z * math.cos(r) - y * math.sin(r))

        def turn(v):
            return (v[0], v[1] * math.cos(r) + v[2] * math.sin(r), v[2] * math.cos(r) - v[1] * math.sin(r))
        base = aim.but(chest=(aim.chest[0] - up * 0.35, aim.chest[1], 0), belly=(-up * 0.25, aim.belly[1], 0), look=(-up * 0.8, 0, 0), lh=lift(aim.lh), lup=turn(aim.lup), ledge=turn(aim.ledge), rup=turn(aim.rup), redge=turn(aim.redge))
        ready = base.but(rh=lift(at(BRACE)))
        full = base.but(rh=lift(at(FULL)), hip=(0, 0.5, 0.6))
        k = fast
        c.to(5 * k, reach).hold(0.8).to(5 * k, ready, "io").hold(0.8)
        t0 = c.t
        c.to(8 * k, full, "io2")
        t1 = c.t
        step = (t1 - t0) / 5
        _stages(c, BOWS, [(1, t0 - 2.0, t0 + step * 1.4), (2, t0 + step * 1.4, t0 + step * 2.5), (3, t0 + step * 2.5, t0 + step * 3.7), (4, t0 + step * 3.7, 99999.0)])
        c.mark("ready").hold(3)
        return c, full

    def loose(name: str, full: Rig) -> Clip:
        c = Clip(name, full)
        c.hold(0.8).mark("shoot").to(1.6, full.but(rh=(full.rh[0] - 2.6, full.rh[1] - 0.4, full.rh[2] + 3.4), lh=(full.lh[0] + 0.4, full.lh[1] + 0.3, full.lh[2] - 0.6), chest=(full.chest[0] - 2, full.chest[1] + 6, 0)), "snap")
        c.to(3, full.but(rh=(full.rh[0] - 3.4, full.rh[1] + 0.4, full.rh[2] + 4.4), lup=(0.16, -0.94, -0.30), ledge=(0.2, -0.28, -0.94)), "out").to(7, S)
        _stages(c, BOWS, [(4, 0.0, 0.8), (2, 0.8, 1.2), (1, 1.2, 1.2)])
        c.hide = [h for h in c.hide if h[0] < h[1]]
        for b in BOWS:                                                                       # ab dann wieder die entspannte Sehne
            c.hide = [h for h in c.hide if h[2] != f"{b}_weapon_l_d0"]
            c.hidden(f"{b}_weapon_l_d0", 0.0, 1.2)
        return c

    c, full = draw("spannt")
    out += [c, loose("schiesst", full)]
    c, high = draw("spannt_hoch", 42.0)
    out += [c, loose("schiesst_hoch", high)]
    c, quick_ = draw("spannt_schnell", 0.0, 0.62)
    out.append(c)
    # wer ihm zu nahe kommt, bekommt den Bogen zu spüren
    c = Clip("schlaegt", S)
    c.to(5, S.but(hip=(0.3, 1.0, 1.0), hipr=(0, -10, 0), chest=(0, -20, 0), lh=(10.6, 1.0, -4.0), lup=(0.6, -0.75, 0.3), ledge=(0.3, -0.1, -0.95), rh=(-6.6, 8.0, -5.0)))
    c.to(3.5, S.but(hip=(-0.3, 1.6, -1.8), hipr=(8, 34, 0), chest=(7, 26, 0), lh=(-2.6, 5.4, -13.0), lup=(-0.75, -0.30, -0.59), ledge=(-0.6, 0.6, 0.4), rh=(-9.0, 8.0, -1.0)), "strike", go=6).mark("hit", c.t - 1.2).hold(1).to(8, S)
    out.append(c)
    c = Clip("jubelt", S)
    up = rest.but(look=(-12, 0, 0), chest=(-8, 0, 0), lh=(9.6, -6.0, -2.6), lup=(0.05, -0.99, 0.05), ledge=(0.1, 0, -0.99), lelb=(0.8, -0.2, 0.3))
    c.to(6, up).to(4, up.but(lh=(9.6, -3.6, -3.0))).to(4, up).to(4, up.but(lh=(9.6, -3.6, -3.0))).to(4, up).to(8, S)
    out.append(c)
    down = dict(rh=(-8.6, 14.6, -6.0), rup=(0, 0, -1), redge=(0, 1, 0), lh=(9.0, 12.8, -5.4), lup=(0.2, -0.75, -0.62), ledge=(0.2, 0.6, -0.76))
    out.append(_salute(rest, "rechts"))
    return out + _captive(S) + body(S, weight=0.9, knee=down, lying=dict(rh=(-11.6, 22.0, -15.6), rup=(-0.62, 0.03, -0.78), redge=(0.78, 0, -0.62), lh=(12.0, 22.0, -14.4), lup=(0.55, 0.0, -0.83), ledge=(0, -1, 0)))


# =============================================================================================
# Armbrust
# =============================================================================================

XBOWS = ("wp_crossbow", "wp_arbalest")


def crossbow() -> list[Clip]:
    """Ob sie gespannt ist, weiß das Spiel (Grundstufe d0 oder d2); nur beim Laden und Schießen sagt es die Bewegung."""
    S = Rig(hip=(0, 1.2, 0.4), hipr=(2, 40, 0), belly=(1, 8, 0), chest=(3, 14, 0), look=(2, 0, -6), rh=(-5.4, 1.4, -5.6), rup=(0.10, -0.02, -0.99), redge=(0.12, -0.99, 0.03), relb=(-0.9, 0.3, 0.3), lgrip=6.8, lhold=1, lelb=(0.8, 0.8, 0.1),
            fr=(-2.8, 4.0, 48, 0, 0), fl=(2.0, -3.6, 4, 0, 0))
    rest = S.but(**{**REST, "chest": (2, 6, 0)}, rh=(-6.6, 10.0, -5.6), rup=(0.62, 0.20, -0.76), redge=(-0.24, -0.88, -0.42), lgrip=6.4)
    march = rest.but(rh=(-6.2, 7.6, -6.4), rup=(-0.16, -0.72, 0.67), redge=(-0.1, -0.66, -0.74), lhold=0.0, **{k: v for k, v in FREE_L.items() if k != "lhold"})
    low = S.but(rh=(-6.0, 6.0, -5.6), rup=(0.24, 0.06, -0.97), redge=(0.05, -0.99, -0.05))
    out = walks(rest, march, S, run=low)
    out[1] = breathe("steht2", S, 44, amp=0.7, weapon=0.3, weight=0.5)
    c = Clip("schiesst", S)
    c.hold(1).mark("shoot").to(1.6, S.but(hip=(0, 1.2, 1.2), chest=(-3, 18, 0), look=(-2, 0, -4), rh=(-5.6, 0.6, -3.6), rup=(0.10, -0.16, -0.98), redge=(0.12, -0.98, 0.16)), "snap").to(5, S)
    for b in XBOWS:
        c.shown(f"{b}_weapon_r_d2", 0.0, 1.0).shown(f"{b}_weapon_r_d0", 1.0, 99999.0)
    out.append(c)
    # laden: Fuß in den Bügel, die Sehne mit dem ganzen Rücken hoch, Bolzen auf die Rinne
    foot = Rig(hip=(0, 2.8, 0.6), hipr=(20, 6, 0), belly=(12, 2, 0), chest=(20, 4, 0), look=(26, 0, 0), rh=(-2.6, 9.6, -8.2), rup=(0.05, 0.98, -0.20), redge=(0, -0.20, -0.98), relb=(-0.9, -0.1, 0.4), lhold=0.0, lh=(2.6, 13.4, -9.4), lup=(1, 0, 0), ledge=(0, 0, -1),
               lelb=(0.9, 0.0, 0.4), fr=(-2.6, 2.6, 24, 0, 0), fl=(1.0, -6.0, 0, 0, 1.4))
    pull = foot.but(hip=(0, 0.8, 1.6), hipr=(4, 4, 0), belly=(4, 0, 0), chest=(6, 0, 0), look=(14, 0, 0), rh=(-2.6, 6.6, -7.6), lh=(1.8, 6.2, -7.8))
    c = Clip("laedt", S)
    c.to(8, foot).hold(1)
    t0 = c.t
    c.to(9, pull, "io2").mark("click").hold(1.5)
    t1 = c.t - 1.5
    c.to(6, low.but(lhold=0.0, lh=(3.4, 12.4, -2.0), lup=(0, 0.3, -0.95), look=(12, 0, 0))).to(5, low.but(lhold=0.0, lh=(-3.0, 4.2, -10.6), lup=(0.2, 0, -0.98), look=(12, -8, 0))).to(6, S)
    for b in XBOWS:
        c.shown(f"{b}_weapon_r_d0", 0.0, t0 + 3).shown(f"{b}_weapon_r_d1", t0 + 3, t1 - 1.5).shown(f"{b}_weapon_r_d2", t1 - 1.5, 99999.0)
    out.append(c)
    c = Clip("kolben", S)
    c.to(5, S.but(hip=(0, 1.0, 1.2), chest=(-2, 26, 0), rh=(-8.0, 0.4, -3.0), rup=(-0.20, 0.30, 0.93), redge=(0, -0.95, 0.3), lgrip=-5.0))
    c.to(3, S.but(hip=(0, 1.8, -2.0), hipr=(9, 6, 0), chest=(8, -8, 0), rh=(-4.6, 3.0, -10.4), rup=(0.10, 0.20, 0.97), redge=(0, -0.98, 0.2), lgrip=-3.0), "strike", go=8).mark("hit", c.t - 0.5).hold(1).to(9, S)
    out.append(c)
    # den Setzschild vom Rücken nehmen und vor sich in den Boden stoßen
    c = Clip("stellt", S)
    c.to(7, S.but(**{**REST, "look": (4, 10, 0)}, lhold=0.0, rh=(-8.6, 9.6, -2.0), rup=(-0.1, 0.3, -0.95), lh=(6.0, -4.0, 4.0), lup=(0.5, -0.8, 0.3), lelb=(0.6, -0.8, 0.1)))
    c.to(8, S.but(hip=(0, 2.4, -1.0), hipr=(12, 0, 0), chest=(14, 0, 0), look=(16, 0, 0), lhold=0.0, rh=(-8.8, 9.8, -2.6), rup=(-0.1, 0.3, -0.95), lh=(1.0, 5.4, -12.4), lup=(0, -1, 0), lelb=(0.8, 0.2, 0.2))).mark("plant").hold(2).to(8, S)
    out.append(c)
    duck = Rig(hip=(0, 6.2, 0.8), hipr=(14, 20, 0), belly=(6, 4, 0), chest=(10, 8, 0), look=(4, 0, 0), rh=(-5.6, 9.4, -5.4), rup=(0.30, -0.20, -0.93), redge=(0.1, -0.97, 0.2), relb=(-0.9, 0.3, 0.3), lgrip=6.2, lhold=1, lelb=(0.8, 0.8, 0.1),
               fr=(-2.8, 7.8, 14, 54, 0), fl=(2.4, -4.8, 4, 0, 0))
    out.append(breathe("duckt", duck, 44, amp=0.8, weapon=0.2, weight=0.3))
    c = Clip("jubelt", S)
    up = rest.but(look=(-12, 0, 0), chest=(-8, 0, 0), rh=(-9.4, -5.6, -3.0), rup=(-0.10, -0.99, 0.05), redge=(0, 0, -1), relb=(-0.8, -0.2, 0.3), **{k: v for k, v in FREE_L.items()})
    c.to(7, up).to(4, up.but(rh=(-9.4, -3.0, -3.6))).to(4, up).to(4, up.but(rh=(-9.4, -3.0, -3.6))).to(4, up).to(8, S)
    out.append(c)
    out.append(_salute(rest))
    return out + body(S, weight=1.0, lying=TWO_LIE, knee=dict(rh=(-8.4, 14.0, -7.0), rup=(0.5, 0.2, -0.84), redge=(-0.1, -0.97, -0.2), lhold=0.0, lh=(5.0, 12.4, -7.4), lup=(0.2, 0, -1)))


# =============================================================================================
# Feuertöpfe · Heiler · Trommel · Banner · Kampfmagier · Meuchler · Späher
# =============================================================================================

def firepot() -> list[Clip]:
    S = Rig(hip=(0, 1.0, 0.2), hipr=(2, 26, 0), belly=(1, 6, 0), chest=(3, 12, 0), look=(2, 0, 0), rh=(-7.2, 6.6, -6.0), rup=(-0.06, -0.97, -0.22), redge=(0, 0.2, -0.98), relb=(-0.8, 0.6, 0.4), lh=(3.6, 6.2, -9.0), lup=(0.2, -0.5, -0.84),
            lelb=(0.8, 0.7, 0.2), fr=(-2.6, 3.4, 34, 0, 0), fl=(2.2, -3.0, 6, 0, 0))
    rest = S.but(**REST, rh=(-7.4, 9.4, -5.6), rup=(-0.05, -0.99, -0.1), lh=(6.8, 11.4, -3.4), lup=(0, -0.2, -0.98))
    out = walks(rest, rest, S)
    back = S.but(hip=(-0.6, 1.4, 1.8), hipr=(-4, 48, 0), belly=(-4, 12, 0), chest=(-10, 26, -6), look=(-2, -4, 0), rh=(-8.6, -5.0, 6.4), rup=(-0.20, -0.86, 0.47), redge=(0, -0.48, -0.88), relb=(-0.7, -0.5, 0.5), lh=(3.4, -1.0, -11.6), lup=(0, -0.6, -0.8),
                 fr=(-2.8, 4.4, 46, 0, 0), fl=(2.2, -2.4, 4, 16, 0.6))
    c = Clip("wirft", S)
    c.to(7, S.but(rh=(-3.6, 4.4, -9.4), lh=(1.6, 1.4, -9.6), lup=(-0.3, -0.7, -0.6), look=(8, -6, 0))).mark("light").hold(2)
    c.to(7, back, "io2").hold(1)
    c.through(4, [(0.5, dict(rh=(-7.4, -10.0, -4.0), rup=(-0.05, -0.90, -0.43), redge=(0, 0.43, -0.9))), (1.0, dict(rh=(-2.2, 1.6, -13.0), rup=(0.2, -0.10, -0.97), redge=(0, 0.97, -0.1)))],
              S.but(hip=(0.4, 2.4, -3.0), hipr=(14, -26, 0), belly=(6, -8, 0), chest=(14, -22, 4), look=(2, 0, 0), relb=(-0.8, 0.1, 0.4), lh=(9.4, 7.8, 0.0), lup=(0.4, 0.2, -0.9), fr=(-2.8, 5.0, 24, 34, 0), fl=(2.4, -6.6, 4, 0, 0)), go=10)
    t = c.t - 1.9
    c.mark("throw", t).hold(2)
    c.to(8, S.but(rh=(-6.4, -2.0, 4.6), rup=(-0.3, -0.8, 0.5), relb=(-0.6, -0.8, 0.0), chest=(-2, 18, 0))).hold(1)
    t2 = c.t
    c.to(8, S)
    c.hidden("wp_pot_weapon_r", t, t2)
    out.append(c)
    c = Clip("schlaegt", S)
    c.to(5, S.but(hip=(0, 0.8, 1.0), chest=(-3, 26, 0), lh=(5.0, 5.0, -6.4), rh=(-8.8, 8.6, -1.4))).to(3, S.but(hip=(0, 1.8, -2.4), hipr=(10, -8, 0), chest=(8, -18, 0), lh=(1.0, 3.6, -14.0), lup=(0.2, -0.9, -0.3), rh=(-8.6, 7.8, -3.0)), "strike", go=6).mark("hit", c.t - 0.5)
    c.hold(1).to(8, S)
    out.append(c)
    out.append(_cheer(S))
    return out + body(S, knee=dict(rh=(-7.6, 14.6, -7.4), rup=(-0.1, -0.95, -0.2), redge=(0, 0.2, -0.98), lh=(5.0, 12.4, -7.4), lup=(0.2, 0, -1)))


def _cheer(S: Rig) -> Clip:
    c = Clip("jubelt", S)
    up = S.but(hip=(0, -0.1, 0.2), hipr=(-3, 4, 0), belly=(-4, 0, 0), chest=(-9, 0, 0), look=(-13, 0, 0), lhold=0.0, lh=(9.8, -6.4, -2.6), lup=(0, -1, 0), lelb=(0.8, -0.2, 0.3), fr=(-2.6, 0.8, 18, 0, 0), fl=(2.6, -0.8, 14, 0, 0))
    c.to(6, up).to(4, up.but(lh=(9.8, -4.0, -3.0))).to(4, up).to(4, up.but(lh=(9.8, -4.0, -3.0))).to(4, up).to(8, S)
    return c


def healer() -> list[Clip]:
    S = Rig(hip=(0, 0.8, 0.2), hipr=(4, 10, 0), belly=(4, 2, 0), chest=(6, 4, 0), look=(2, 0, 0), rh=(-6.0, 6.8, -8.0), rup=(-0.1, -0.97, -0.2), redge=(0, 0.2, -0.98), relb=(-0.8, 0.6, 0.4), lh=(5.6, 7.6, -7.6), lup=(0.1, -0.9, -0.4), lelb=(0.8, 0.6, 0.4),
            fr=(-2.2, 1.8, 20, 0, 0), fl=(2.2, -1.8, 8, 0, 0))
    rest = S.but(**REST, rh=(-6.6, 9.6, -5.4), lh=(6.6, 9.8, -5.0))
    out = walks(rest, rest, S, width=1.9)
    knee = Rig(hip=(0, 7.2, 0.4), hipr=(16, 0, 0), belly=(10, 0, 0), chest=(16, 0, 0), look=(26, 0, 0), rh=(-4.0, 12.6, -9.6), rup=(0.3, -0.4, -0.86), redge=(0, 0.9, -0.4), relb=(-0.9, 0.2, 0.3), lh=(4.0, 12.6, -9.6), lup=(-0.3, -0.4, -0.86), lelb=(0.9, 0.2, 0.3),
               fr=(-2.6, 7.0, 10, 56, 0), fl=(2.6, -4.6, 6, 0, 0))
    c = Clip("verbindet", S)
    c.to(9, knee)
    for i in range(4):
        c.to(3.4, knee.but(rh=(-1.6, 10.8, -10.4), lh=(3.0, 13.4, -9.4), chest=(17, -3, 0))).to(3.4, knee.but(rh=(-4.6, 13.4, -9.4), lh=(1.6, 10.8, -10.4), chest=(17, 3, 0)))
        if i in (1, 3):
            c.mark("heal")
    c.to(9, S)
    out.append(c)
    c = Clip("reicht", S)                                                                    # der Trank fliegt zu einem Verwundeten
    c.to(6, S.but(hip=(0, 1.2, 1.2), chest=(-4, 22, 0), rh=(-9.4, 6.4, 1.6), rup=(-0.3, -0.8, 0.5))).to(3.5, S.but(hip=(0, 1.4, -1.8), hipr=(10, -10, 0), chest=(8, -14, 0), rh=(-3.4, 2.4, -13.4), rup=(0.1, -0.7, -0.7)), "strike", go=4)
    t = c.t - 1.2
    c.mark("throw", t).hold(3)
    c.to(7, S.but(rh=(-6.0, 11.0, -1.0), look=(10, -8, 0))).to(6, S)
    c.hidden("wp_remedy_weapon_r", t, t + 9)
    out.append(c)
    c = Clip("schlaegt", S)
    c.to(5, S.but(chest=(0, 16, 0), rh=(-9.0, 2.0, -3.0))).to(3, S.but(hip=(0, 1.2, -1.6), chest=(9, -12, 0), rh=(-3.0, 5.0, -12.6), rup=(0, 0.2, -0.98)), "strike", go=4).mark("hit", c.t - 0.6).hold(1).to(8, S)
    out.append(c)
    out.append(_cheer(S))
    out.append(_salute(rest))
    return out + body(S, weight=0.9, knee=dict(rh=(-4.0, 12.6, -8.6), lh=(4.0, 12.6, -8.6)))


def drum() -> list[Clip]:
    S = Rig(hip=(0, 0.4, 0.6), hipr=(-3, 4, 0), belly=(-1, 2, 0), chest=(0, 4, 0), look=(2, 0, 0), rh=(-5.0, 6.4, -7.4), rup=(0.42, 0.10, -0.90), redge=(0, 0.99, 0.1), relb=(-0.9, 0.3, 0.4), lh=(6.8, 6.8, -7.0), lup=(-0.42, 0.12, -0.90), ledge=(0, 0.99, 0.12),
            lelb=(0.9, 0.3, 0.4), fr=(-2.6, 1.2, 16, 0, 0), fl=(2.6, -1.2, 12, 0, 0))
    rest = S.but(rh=(-6.0, 9.0, -6.2), lh=(7.6, 9.2, -5.8))
    out = walks(rest, rest, S)
    up_r, up_l = dict(rh=(-6.2, 1.6, -6.6), rup=(0.34, -0.72, -0.60)), dict(lh=(7.8, 1.8, -6.2), lup=(-0.34, -0.72, -0.60))
    dn_r, dn_l = dict(rh=(-4.6, 6.6, -8.0), rup=(0.46, 0.10, -0.88)), dict(lh=(6.2, 6.8, -7.8), lup=(-0.40, 0.12, -0.91))
    for name, beat in (("trommelt", 5.0), ("trommelt_schnell", 3.0)):
        c = Clip(name, S.but(**dn_r, **up_l), loop=True)
        for i in range(4 if name == "trommelt" else 8):
            right = i % 2 == 1
            c.to(beat, S.but(**(dn_r if right else up_r), **(up_l if right else dn_l), chest=(0, 6 if right else -2, 0), hip=(0, 0.7, 0.6)), "in").mark("beat", c.t - 0.2)
        out.append(c)
    c = Clip("wirbelt", S)                                                                   # der Trommelwirbel vor dem Sturm
    c.to(5, S.but(**dn_r, **dn_l))
    for i in range(14):
        a = dict(rh=(-4.8, 4.6, -7.8), rup=(0.42, -0.30, -0.86)) if i % 2 else dict(lh=(6.4, 4.8, -7.6), lup=(-0.38, -0.30, -0.88))
        c.to(1.5, S.but(**{**dn_r, **dn_l, **a}, look=(4, 0, 0)), "lin")
    c.mark("order").to(4, S.but(**up_r, **up_l, look=(-6, 0, 0), chest=(-6, 0, 0)), "out").to(2.4, S.but(**dn_r, **dn_l), "in").mark("beat", c.t).to(7, S)
    out.append(c)
    c = Clip("schlaegt", S)
    c.to(5, S.but(chest=(-2, 18, 0), rh=(-8.8, -1.0, -3.0), rup=(-0.2, -0.8, 0.5))).to(3, S.but(hip=(0, 1.0, -1.2), chest=(8, -10, 0), rh=(-3.0, 1.0, -13.0), rup=(0.1, 0.2, -0.97)), "strike", go=4).mark("hit", c.t - 0.6).to(8, S)
    out.append(c)
    out.append(_cheer(S))
    return out + body(S, weight=0.9, knee=dict(rh=(-7.6, 12.6, -8.0), rup=(0.2, 0.1, -0.97), lh=(8.0, 12.6, -7.6), lup=(-0.2, 0.1, -0.97)))


def banner() -> list[Clip]:
    rest = Rig(**{**REST, **FREE_L}, rh=(-7.6, 7.0, -7.0), rup=(-0.02, -1, 0.0), redge=(0, 0, -1), relb=(-0.9, 0.5, 0.4))
    S = Rig(hip=(0, 0.8, 0.2), hipr=(2, 18, 0), belly=(1, 4, 0), chest=(2, 8, 0), look=(1, 0, 0), rh=(-6.0, 3.6, -8.8), rup=(-0.03, -0.99, -0.12), redge=(0, 0.12, -0.99), relb=(-0.9, 0.4, 0.3), lgrip=-7.0, lhold=1, lelb=(0.8, 0.5, 0.3),
            fr=(-2.8, 2.8, 26, 0, 0), fl=(2.6, -2.8, 8, 0, 0))
    march = S.but(rh=(-5.6, 4.6, -8.6), rup=(-0.02, -0.98, -0.18), hipr=(1, 6, 0), chest=(1, 2, 0))
    out = walks(rest, march, S)
    c = Clip("schwenkt", S)                                                                  # das Banner in weiten Bögen, damit es alle sehen
    c.to(7, S.but(hip=(0.6, 0.6, 0), hipr=(0, 10, 4), chest=(-6, 10, 6), look=(-10, 0, 0), rh=(-7.6, -3.4, -7.4), rup=(-0.52, -0.85, 0.05), redge=(0.1, 0, -0.99))).mark("order")
    for i in range(3):
        s = 1 if i % 2 == 0 else -1
        c.to(8, S.but(hip=(-0.6 * s, 0.6, 0), hipr=(0, -4 * s, -4 * s), chest=(-6, 4 - 6 * s, -7 * s), look=(-10, 0, 0), rh=(-4.6 + 1.4 * -s, -3.6, -8.6), rup=(0.50 * s, -0.86, -0.05), redge=(0.0, 0.05, -0.99)), "io")
    c.to(8, S)
    out.append(c)
    c = Clip("stoss", S)
    back = S.but(hip=(-0.4, 1.6, 1.8), hipr=(3, 40, 0), belly=(1, 12, 0), chest=(2, 22, 0), rh=(-7.6, 5.4, 1.0), rup=(0.14, -0.20, -0.97), redge=(0, 0.97, -0.2), lgrip=8.0, relb=(-0.6, 0.0, 0.8), fr=(-3.0, 4.4, 44, 0, 0))
    c.to(8, back).to(3.5, back.but(hip=(0, 2.8, -3.0), hipr=(11, 6, 0), belly=(4, 0, 0), chest=(8, 0, 0), rh=(-5.2, 3.6, -7.4), rup=(0.10, -0.10, -0.99), redge=(0, 0.99, -0.1), lgrip=4.6, fl=(2.6, -7.0, 0, 0, 0), fr=(-3.0, 6.0, 30, 30, 0)), "strike", go=12,
                     step=(0.0, 0.9)).mark("hit", c.t - 0.8).hold(1.5).to(11, S)
    out.append(c)
    c = Clip("pflanzt", S)                                                                   # er stößt die Stange in den Boden: Hier weicht keiner
    c.to(7, S.but(hip=(0, -0.4, 0.2), chest=(-8, 6, 0), look=(-6, 0, 0), rh=(-6.0, -3.4, -8.6), rup=(-0.02, -1, 0.0))).to(3, S.but(hip=(0, 3.0, -0.6), hipr=(8, 8, 0), chest=(10, 4, 0), look=(4, 0, 0), rh=(-5.6, 9.2, -9.4), rup=(-0.02, -1, 0.0)), "in").mark("plant")
    c.shake(5, 0.8).hold(6, S.but(hip=(0, 1.4, 0), look=(-6, 0, 0), chest=(-3, 4, 0), rh=(-5.8, 6.4, -9.0), rup=(-0.02, -1, 0.0))).to(9, S)
    out.append(c)
    c = Clip("jubelt", S)
    c.to(6, S.but(chest=(-8, 0, 0), look=(-12, 0, 0), rh=(-6.0, -4.4, -7.6), rup=(-0.05, -1, 0)))
    for _ in range(2):
        c.to(5, S.but(chest=(-4, 0, 0), look=(-8, 0, 0), rh=(-6.0, -1.0, -8.2), rup=(0.10, -0.99, 0))).to(5, S.but(chest=(-8, 0, 0), look=(-12, 0, 0), rh=(-6.0, -4.4, -7.6), rup=(-0.10, -0.99, 0)))
    c.to(8, S)
    out.append(c)
    return out + body(S, weight=1.0, knee=dict(rh=(-8.0, 8.4, -8.0), rup=(-0.02, -1, 0), redge=(0, 0, -1), lhold=0.0, lh=(5.0, 12.4, -7.4), lup=(0.2, 0, -1)), lying=dict(rh=(-13.0, 22.4, -12.0), rup=(-0.45, 0.02, -0.89), redge=(0, -1, 0)),
                      droop=dict(rh=(-9.6, 9.0, -6.0), rup=(-0.20, -0.86, -0.47), redge=(0, 0.47, -0.88)))


def staff() -> list[Clip]:
    S = Rig(hip=(0, 0.8, 0.2), hipr=(2, 24, 0), belly=(1, 6, 0), chest=(2, 10, 0), look=(1, 0, 0), rh=(-7.0, 4.6, -8.0), rup=(-0.10, -0.92, -0.38), redge=(0, 0.38, -0.92), relb=(-0.9, 0.4, 0.4), lh=(5.0, 6.8, -8.8), lup=(0.1, -0.8, -0.6), lelb=(0.8, 0.5, 0.3),
            fr=(-2.4, 2.8, 30, 0, 0), fl=(2.2, -2.8, 6, 0, 0))
    rest = S.but(**{**REST, **FREE_L}, rh=(-8.0, 8.2, -6.4), rup=(-0.02, -1, -0.02))
    out = walks(rest, rest.but(rh=(-7.8, 7.6, -7.2), rup=(-0.02, -0.98, -0.2), redge=(0, 0.2, -0.98)), S, width=1.9)
    # der Feuerball: der Stab fährt zurück, die Linke formt die Glut, dann ein Stoß nach vorn
    c = Clip("feuerball", S)
    c.to(9, S.but(hip=(-0.4, 1.2, 1.4), hipr=(-2, 42, 0), chest=(-4, 22, 0), rh=(-9.6, 1.4, 0.6), rup=(-0.12, -0.86, -0.50), redge=(0, 0.5, -0.86), lh=(-1.6, 0.6, -9.6), lup=(0, -0.3, -0.95))).mark("charge").hold(3)
    c.to(3.5, S.but(hip=(0, 2.0, -2.4), hipr=(9, -6, 0), belly=(3, -2, 0), chest=(7, -10, 0), rh=(-5.4, 1.0, -11.6), rup=(0.04, -0.52, -0.85), redge=(0, 0.85, -0.52), lh=(8.6, 5.4, -4.4), lup=(0.4, -0.4, -0.8), fl=(2.2, -6.0, 2, 0, 0), fr=(-2.6, 4.4, 26, 24, 0)), "strike",
         go=4).mark("cast", c.t - 0.6).hold(4).to(9, S)
    out.append(c)
    # die Flammenwand: ein Halbkreis dicht über dem Boden
    c = Clip("flammenwand", S)
    c.to(9, S.but(hip=(-0.4, 2.4, 0.8), hipr=(8, 40, 0), belly=(4, 10, 0), chest=(8, 20, 0), look=(6, -4, 0), rh=(-11.0, 7.4, -3.0), rup=(-0.80, 0.24, -0.55), redge=(0.55, 0, -0.83))).mark("charge").hold(2)
    c.through(6, [(0.5, dict(rh=(-6.6, 8.2, -11.4), rup=(-0.10, 0.34, -0.93), redge=(0.99, 0, -0.1))), (1.0, dict(rh=(3.0, 7.2, -11.4), rup=(0.80, 0.22, -0.56), redge=(0.56, 0, 0.83)))],
              S.but(hip=(0.4, 2.6, -1.0), hipr=(10, -26, 0), belly=(4, -8, 0), chest=(9, -20, 0), look=(8, 4, 0), relb=(-0.8, 0.2, 0.4), lh=(9.6, 5.0, -2.0), lup=(0.5, -0.5, -0.7))).mark("cast", c.t - 2.6)
    c.hold(3).to(11, S)
    out.append(c)
    # der Blitz: der Stab zum Himmel und herab
    c = Clip("blitz", S)
    c.to(9, S.but(hip=(0, -0.2, 0.4), hipr=(-4, 10, 0), belly=(-6, 2, 0), chest=(-12, 4, 0), look=(-20, 0, 0), rh=(-7.4, -7.6, -3.6), rup=(-0.05, -0.99, 0.10), redge=(0, -0.1, -0.99), relb=(-0.8, -0.3, 0.2), lh=(9.6, -3.0, -4.0), lup=(0.2, -0.9, -0.3), lelb=(0.8, 0.0, 0.4))).mark("charge").hold(6)
    c.to(4, S.but(hip=(0, 2.8, -1.4), hipr=(12, 4, 0), belly=(5, 0, 0), chest=(12, 0, 0), look=(8, 0, 0), rh=(-6.0, 6.0, -11.4), rup=(0.02, -0.80, -0.60), redge=(0, 0.6, -0.8), lh=(9.4, 6.0, -2.0)), "in").mark("cast", c.t).shake(4, 0.8).hold(2).to(10, S)
    out.append(c)
    # der Schutz: der Stab stößt auf den Boden, eine Glocke aus Licht über den Seinen
    c = Clip("schutz", S)
    c.to(8, S.but(hip=(0, 0, 0.2), chest=(-6, 2, 0), look=(-10, 0, 0), rh=(-6.6, 0.4, -8.6), rup=(0, -1, 0), lh=(10.6, 0.0, -4.0), lup=(0.4, -0.9, 0))).to(3, S.but(hip=(0, 1.8, 0), chest=(6, 0, 0), rh=(-6.6, 8.0, -8.8), rup=(0, -1, 0), lh=(10.6, 2.6, -5.0), lup=(0.4, -0.9, 0)), "in").mark("cast", c.t)
    c.shake(4, 0.5).hold(12).to(9, S)
    out.append(c)
    c = Clip("stoss", S)
    c.to(5, S.but(hip=(0, 1.2, 1.2), chest=(-2, 26, 0), rh=(-8.6, 4.6, -1.0), rup=(0.10, -0.30, -0.95), redge=(0, 0.95, -0.3))).to(3, S.but(hip=(0, 2.0, -2.4), hipr=(10, -4, 0), chest=(8, -8, 0), rh=(-5.0, 3.4, -12.4), rup=(0.05, -0.24, -0.97), redge=(0, 0.97, -0.24),
                                                                                                                                                                                                fl=(2.2, -6.0, 2, 0, 0)), "strike", go=8).mark("hit", c.t - 0.6).hold(1).to(9, S)
    out.append(c)
    out.append(_cheer(S))
    return out + body(S, weight=0.9, knee=dict(rh=(-7.6, 9.4, -8.0), rup=(-0.02, -1, 0), redge=(0, 0, -1), lh=(5.0, 12.4, -7.4), lup=(0.2, 0, -1)), lying=dict(rh=(-12.4, 22.2, -14.0), rup=(-0.5, 0.02, -0.86), redge=(0, -1, 0)))


def knives() -> list[Clip]:
    S = fox_moves.T
    rest = S.but(hip=(0, 0.8, 0.2), hipr=(4, 10, 0), belly=(3, 2, 0), chest=(5, 4, 0), look=(4, 0, 0), rh=(-8.0, 11.6, -2.6), rup=(-0.1, 0.45, -0.89), redge=(0, 0.89, 0.45), lh=(8.0, 11.8, -2.2), lup=(0.1, 0.42, -0.90), ledge=(0, 0.9, 0.42),
                 fr=(-2.2, 1.4, 20, 0, 0), fl=(2.0, -1.4, 10, 0, 0))
    out = walks(rest, rest, S, run=S.but(rh=(-9.6, 9.0, 1.2), rup=(-0.42, 0.02, 0.91), redge=(0, 0.95, -0.05), lh=(9.0, 8.4, -1.0), lup=(0.42, 0.02, 0.91), ledge=(0, 0.95, -0.05)), width=1.8, quick=1.12)
    # schleichen: tief, lange weiche Schritte
    low = S.but(hip=(0, 4.6, 0.6), hipr=(18, 16, 0), belly=(8, 4, 0), chest=(12, 8, 0), look=(4, 0, 0), rh=(-9.4, 9.4, -3.6), rup=(-0.40, 0.10, 0.91), redge=(0, 0.95, -0.1), lh=(6.6, 9.4, -9.0), lup=(-0.30, -0.10, -0.95), ledge=(0, 0.95, -0.1))
    out.append(gait("schleicht", low, 26, 26, width=2.0, lift=3.0, bob=0.5, sway=0.9, roll=2.2, twist=7, lean=2, carry=0.6))
    out += _take(fox_moves, {"doppelzahn": "doppelzahn", "genickstich": "genickstich", "messerwurf": "messerwurf", "wirbelklinge": "wirbelklinge", "sprungschnitt": "sprungschnitt"})
    c = Clip("blockt", S)
    up = S.but(rh=(-3.0, 1.4, -11.8), rup=(0.55, -0.82, -0.14), redge=(0, 0.1, -0.99), lh=(3.4, 2.6, -11.0), lup=(-0.55, -0.82, -0.14), ledge=(0, 0.1, -0.99))
    c.to(2.5, up, "snap").to(2.5, up.but(hip=(0, 4.0, 1.8), rh=(-3.0, 3.0, -10.2), lh=(3.4, 4.2, -9.4)), "out").to(5, S)
    out.append(c)
    out.append(_cheer(S))
    return out + body(S, weight=0.85, knee=dict(rh=(-7.6, 14.6, -7.4), rup=(-0.3, 0.2, -0.93), redge=(0, 0.95, 0.2), lh=(7.4, 14.6, -7.0), lup=(0.3, 0.2, -0.93), ledge=(0, 0.95, 0.2)),
                      lying=dict(rh=(-12.2, 21.6, -15.6), rup=(-0.72, 0.0, -0.69), redge=(-0.69, 0, 0.72), lh=(11.4, 21.6, -15.0), lup=(0.7, 0, -0.7), ledge=(0.7, 0, 0.7)))


def scout() -> list[Clip]:
    S = Rig(hip=(0, 1.4, 0.2), hipr=(4, 26, 0), belly=(2, 6, 0), chest=(4, 12, 0), look=(2, 0, 0), rh=(-9.4, 6.4, -6.0), rup=(-0.20, -0.72, -0.66), redge=(0.2, 0.66, -0.72), relb=(-0.8, 0.5, 0.5), lh=(6.0, 7.4, -7.0), lup=(0.2, -0.6, -0.78), lelb=(0.8, 0.5, 0.4),
            fr=(-2.4, 3.4, 36, 0, 0), fl=(2.0, -3.0, 4, 0, 0))
    rest = S.but(**{**REST, **FREE_L}, rh=(-8.0, 11.8, -2.6), rup=(-0.1, 0.40, -0.91), redge=(0, 0.91, 0.4))
    out = walks(rest, rest, S, run=rest.but(rh=(-8.6, 9.2, -2.4), rup=(-0.2, 0.1, -0.97)), width=1.9, quick=1.15)
    RB = S.but(hip=(-0.4, 1.4, 1.0), hipr=(2, 38, 0), belly=(0, 12, 0), chest=(0, 24, -3), rh=(-11.0, 0.4, 1.0), rup=(-0.44, -0.70, 0.56), redge=(-0.5, -0.1, -0.86), relb=(-0.6, -0.1, 0.8))
    LB = S.but(hip=(0.5, 2.0, -1.0), hipr=(8, -24, 0), belly=(4, -10, 0), chest=(7, -20, 3), lh=(10.0, 7.0, -1.4), lup=(0.4, -0.3, -0.86), relb=(-0.7, 0.5, 0.4), fr=(-2.4, 2.8, 14, 26, 0), fl=(2.2, -4.8, 6, 0, 0))
    c = Clip("hieb", S)
    c.to(5, RB).through(4.5, CUT, LB, go=8).mark("hit", c.t - 2.0).through(8, [LIFT, (1.0, P(S))], S, ease="io")
    out.append(c)
    c = Clip("stich", S)
    c.to(5, S.but(hip=(-0.3, 1.6, 1.4), hipr=(2, 42, 0), chest=(1, 28, 0), rh=(-10.0, 5.0, 2.0), rup=(0.10, -0.10, -0.99), redge=(0, 0.99, -0.1), relb=(-0.6, 0.0, 0.8)))
    c.to(3, S.but(hip=(0, 3.0, -3.4), hipr=(12, -14, 0), belly=(4, -4, 0), chest=(7, -14, 0), rh=(-4.4, 2.4, -13.8), rup=(0.06, -0.06, -0.99), redge=(0, 0.99, -0.06), relb=(-0.8, 0.2, 0.3), lh=(9.0, 6.4, 0.6), fr=(-2.6, 6.2, 26, 32, 0), fl=(2.2, -7.2, 2, 0, 0)), "strike", go=12,
         step=(0.0, 0.9)).mark("hit", c.t - 0.7).hold(1).to(8, S)
    out.append(c)
    c = Clip("spaeht", rest)                                                                 # die Hand über den Augen
    look = rest.but(hip=(0, 0.6, 0), chest=(4, 0, 0), look=(-2, 0, 0), lh=(3.0, -9.8, -6.8), lup=(1, 0, 0), ledge=(0, 0, -1), lelb=(0.9, -0.1, 0.1))
    c.to(7, look).to(12, look.but(look=(-2, 34, 0), chest=(4, 16, 0))).hold(6).to(18, look.but(look=(-2, -34, 0), chest=(4, -16, 0))).hold(6).to(9, rest)
    out.append(c)
    c = Clip("blaest", S)
    horn = S.but(**REST, **HORN)
    c.to(7, horn.but(look=(-6, 0, 0), chest=(-3, 0, 0))).mark("horn").hold(24, horn.but(look=(-10, 0, 0), chest=(-6, 0, 0), lh=(0.4, -7.4, -7.6), lup=(0.06, -0.44, -0.90), ledge=(0, -0.9, 0.44))).to(8, S)
    c.shown("wp_horn_weapon_l", 3, 36)
    out.append(c)
    out.append(_parry1(S))
    out.append(_cheer(S))
    return out + body(S, weight=0.9, knee=dict(rh=(-8.0, 14.6, -7.4), rup=(-0.3, 0.2, -0.93), redge=(0, 0.95, 0.2), lh=(5.0, 12.4, -7.4), lup=(0.2, 0, -1)),
                      lying=dict(rh=(-12.2, 21.6, -15.6), rup=(-0.72, 0.0, -0.69), redge=(-0.69, 0, 0.72)))


def _parry1(B: Rig) -> Clip:
    c = Clip("blockt", B)
    up = B.but(rh=(-6.4, 2.0, -11.4), rup=(0.50, -0.86, -0.05), redge=(-0.2, 0, -0.98))
    c.to(2.5, up, "snap").to(2.5, up.but(hip=(B.hip[0], B.hip[1] + 1.2, B.hip[2] + 1.6), rh=(-6.4, 3.4, -9.6)), "out").to(5, B)
    return c


# =============================================================================================
# im Sattel (der Ursprung liegt auf der Sitzfläche: die Füße hängen darunter)
# =============================================================================================

DOWN = 12.6
SADDLE = dict(fr=(-6.8, -1.6, 14, 0, -7.6), fl=(6.8, -1.6, 14, 0, -7.6))


def _seat(R: Rig, **kw) -> Rig:
    """Eine Haltung in den Sattel gesetzt."""
    return R.but(**{**dict(hip=(R.hip[0], DOWN + R.hip[1], R.hip[2] + 1.0), rh=(R.rh[0], R.rh[1] + DOWN, R.rh[2] + 1.0), lh=(R.lh[0], R.lh[1] + DOWN, R.lh[2] + 1.0)), **SADDLE, **kw})


def _ride(name: str, B: Rig, ticks: float, bounce: float, stride: float, nod: float = 1.0) -> Clip:
    """Reiten als Schleife: der Leib geht im Takt des Pferdes mit."""
    import math

    from .moves import RATE, State
    c = Clip(name, B, loop=True)
    c.frames = []
    n = int(ticks * RATE * 4)
    for i in range(n + 1):
        a = i / n * math.tau
        s = State.of(B)
        up = math.sin(a) * bounce
        s["hip"] = s["hip"] + [0, up, math.cos(a) * bounce * 0.4]
        s["hipr"] = s["hipr"] + [math.cos(a) * 3.0 * nod * bounce, 0, 0]
        s["chest"] = s["chest"] + [-math.sin(a - 0.7) * 3.4 * nod * bounce, 0, 0]
        s["look"] = s["look"] + [math.sin(a - 0.7) * 1.2 * nod, 0, 0]
        for k in ("rh", "lh"):
            s[k] = s[k] + [0, up * 0.9 + math.sin(a - 0.9) * bounce * 0.5, 0]
        c.frames.append((ticks * i / n, s))
    c.t = float(ticks)
    c.cur = c.frames[-1][1].copy()
    c.lead = 0.0
    c.stride = stride
    return c


def _rides(rest: Rig, fight: Rig, run: Rig) -> list[Clip]:
    out = [breathe("steht", rest, 66, amp=0.8, weapon=0.2, weight=0.3), breathe("steht2", fight, 44, amp=1.0, weapon=0.4, weight=0.3)]
    for n in ("geht", "weicht", "links", "rechts"):
        out.append(_ride(n, rest, 12, 0.35, 1.6))
        out.append(_ride(n + "2", fight, 12, 0.35, 1.6))
    out.append(_ride("rennt", rest.but(hipr=(rest.hipr[0] + 8, 0, 0), look=(0, 0, 0)), 9, 0.9, 3.4))
    out.append(_ride("rennt2", run, 9, 0.8, 3.4))
    return out


def _rider_body(S: Rig) -> list[Clip]:
    out = [c for c in reactions(S, S, False, 1.6, 0.0) if not c.name.endswith("2")]
    for n in ("faellt", "faellt2", "taumelt"):
        c = Clip(n, S)
        c.to(7, S.but(hipr=(-14, 10, 6), belly=(-10, 0, 0), chest=(-16, 8, 6), look=(-20, 8, 6), lhold=0.0), "out").to(9, S.but(hipr=(20, -10, -14), belly=(14, 0, 0), chest=(24, 0, -10), look=(34, 0, -8), lhold=0.0)).hold(10)
        out.append(c)
    return out


def rider() -> list[Clip]:
    S = _seat(Rig(hipr=(6, 8, 0), belly=(2, 4, 0), chest=(4, 8, 0), look=(1, 0, 0), rh=(-8.6, 5.0, -3.0), rup=(0.06, -0.24, -0.97), redge=(0, 0.97, -0.24), relb=(-0.8, 0.1, 0.6), lh=(3.6, 7.0, -8.6), lup=(0.2, -0.8, -0.5), lelb=(0.8, 0.6, 0.3)))
    rest = _seat(Rig(hipr=(1, 0, 0), chest=(1, 2, 0), look=(1, 0, 0), rh=(-9.6, 8.4, -3.4), rup=(-0.04, -0.99, -0.06), redge=(0, 0.06, -0.99), relb=(-0.8, 0.3, 0.6), lh=(3.4, 7.6, -8.2), lup=(0.2, -0.8, -0.5), lelb=(0.8, 0.6, 0.3)))
    couch = S.but(hipr=(16, 4, 0), belly=(6, 0, 0), chest=(8, 4, 0), look=(0, 0, 0), rh=(-7.0, 4.2 + DOWN, -4.0), rup=(0.05, -0.02, -0.99), redge=(0, 0.99, -0.02), relb=(-0.9, 0.2, 0.4))
    out = _rides(rest, S, couch)
    c = Clip("lanzenstoss", couch)                                                           # der Aufprall: Die Lanze ruckt vor und zurück
    c.to(4, couch.but(chest=(4, 14, 0), rh=(-7.6, 4.4 + DOWN, -1.0))).to(3, couch.but(hipr=(20, -6, 0), chest=(14, -10, 0), rh=(-6.0, 3.8 + DOWN, -10.6)), "strike").mark("hit", c.t - 0.8).shake(4, 1.2).to(9, S)
    out.append(c)
    c = Clip("hochstoss", S)                                                                 # von oben auf Fußvolk herab
    c.to(6, S.but(hipr=(-2, 14, 0), chest=(-8, 20, 0), rh=(-9.4, -3.4 + DOWN, 0.0), rup=(0.06, 0.28, -0.96), redge=(0, 0.96, 0.28), relb=(-0.7, -0.4, 0.5))).to(3.5, S.but(hipr=(14, -6, 0), chest=(14, -10, 0), rh=(-6.4, 2.6 + DOWN, -9.6), rup=(0.04, 0.42, -0.91), redge=(0, 0.91, 0.42)),
                                                                                                                                                                             "strike").mark("hit", c.t - 0.8).hold(1).to(9, S)
    out.append(c)
    c = Clip("jubelt", S)
    c.to(7, rest.but(chest=(-8, 0, 0), look=(-10, 0, 0), rh=(-9.4, -3.0 + DOWN, -3.0))).to(5, rest.but(rh=(-9.4, 0.0 + DOWN, -3.0))).to(5, rest.but(chest=(-8, 0, 0), rh=(-9.4, -3.0 + DOWN, -3.0))).to(9, S)
    out.append(c)
    out.append(_salute(rest, low=DOWN))
    return out + _rider_body(S)


def riderbow() -> list[Clip]:
    a = _archer(seat=True)
    aim, at = a["aim"], a["at"]
    S = _seat(Rig(hipr=(4, 14, 0), belly=(2, 8, 0), chest=(3, 14, 0), look=(1, 0, 0), lh=(4.0, 5.4, -10.6), lup=(0.36, -0.90, -0.25), ledge=(0.10, -0.22, -0.97), lelb=(0.8, 0.6, 0.2), rh=(-3.4, 7.0, -7.6), rup=(0.2, -0.9, -0.3), redge=(0, 0.3, -0.95), relb=(-0.8, 0.4, 0.4)))
    rest = _seat(Rig(hipr=(1, 0, 0), chest=(1, 2, 0), look=(1, 0, 0), lh=(8.6, 8.0, -4.4), lup=(0.05, -0.95, -0.30), ledge=(0.24, -0.29, -0.93), lelb=(0.8, 0.5, 0.5), rh=(-2.6, 7.6, -8.2), rup=(-0.2, -0.8, -0.5), relb=(-0.8, 0.6, 0.3)))
    out = _rides(rest, S, S.but(hipr=(10, 10, 0)))
    ready, full = _seat(aim.but(rh=at(BRACE))), _seat(aim.but(rh=at(FULL)))
    c = Clip("spannt", S)
    c.to(5, S.but(chest=(-3, 18, 0), rh=(-6.0, -2.4 + DOWN, 5.4), rup=(-0.3, -0.8, 0.5), redge=(-0.4, -0.4, -0.8), relb=(-0.6, -0.8, 0.0))).hold(0.8).to(5, ready).hold(0.8)
    t0 = c.t
    c.to(8, full, "io2")
    step = (c.t - t0) / 5
    _stages(c, BOWS, [(1, t0 - 2.0, t0 + step * 1.4), (2, t0 + step * 1.4, t0 + step * 2.5), (3, t0 + step * 2.5, t0 + step * 3.7), (4, t0 + step * 3.7, 99999.0)])
    c.mark("ready").hold(3)
    out.append(c)
    c = Clip("schiesst", full)
    c.hold(0.8).mark("shoot").to(1.6, full.but(rh=(full.rh[0] - 2.6, full.rh[1] - 0.4, full.rh[2] + 3.4), chest=(full.chest[0] - 2, full.chest[1] + 6, 0)), "snap").to(9, S)
    for b in BOWS:
        c.shown(f"{b}_weapon_l_d4", 0.0, 0.8).shown(f"{b}_weapon_l_d2", 0.8, 1.2).hidden(f"{b}_weapon_l_d0", 0.0, 1.2)
    out.append(c)
    c = Clip("jubelt", S)
    c.to(7, rest.but(chest=(-8, 0, 0), look=(-10, 0, 0), lh=(9.6, -4.0 + DOWN, -2.0))).to(5, rest.but(lh=(9.6, -1.0 + DOWN, -2.4))).to(5, rest.but(chest=(-8, 0, 0), lh=(9.6, -4.0 + DOWN, -2.0))).to(9, S)
    out.append(c)
    return out + _rider_body(S)


# =============================================================================================
# auf dem Streitwagen: der Lenker (der Ursprung liegt unter seinen Füßen; er fährt, statt zu gehen)
# =============================================================================================

def reins() -> list[Clip]:
    """Breitbeinig hinter der Brustwehr, die Zügel in beiden Fäusten; in voller Fahrt federt er in den Knien und legt sich vor."""
    G = dict(rup=(-0.24, -0.80, -0.55), redge=(0, 0.55, -0.83), relb=(-0.9, 0.5, 0.3), lhold=0.0, lup=(0.24, -0.80, -0.55), ledge=(0, 0.55, -0.83), lelb=(0.9, 0.5, 0.3))
    rest = Rig(hip=(0, 0.7, 0.5), hipr=(2, 0, 0), belly=(1, 0, 0), chest=(2, 0, 0), look=(1, 0, 0), rh=(-2.9, 5.6, -8.4), lh=(2.9, 5.6, -8.4), fr=(-3.6, 1.8, 16, 0, 0), fl=(3.6, -1.6, 10, 0, 0), **G)
    S = rest.but(hip=(0, 2.0, 0.9), hipr=(9, 0, 0), belly=(4, 0, 0), chest=(5, 0, 0), look=(1, 0, 0), rh=(-2.9, 5.0, -9.6), lh=(2.9, 5.0, -9.6), fr=(-3.8, 2.6, 18, 0, 0), fl=(3.8, -2.4, 10, 0, 0))
    fast = S.but(hip=(0, 2.9, 0.9), hipr=(15, 0, 0), belly=(6, 0, 0), chest=(7, 0, 0), look=(-1, 0, 0), rh=(-3.0, 4.6, -10.8), lh=(3.0, 4.6, -10.8))
    out = [breathe("steht", rest, 62, amp=0.8, weapon=0.2, weight=0.4), breathe("steht2", S, 40, amp=1.0, weapon=0.4, weight=0.4)]
    for n in ("geht", "weicht", "links", "rechts"):
        out.append(_ride(n, rest, 12, 0.35, 1.6))
        out.append(_ride(n + "2", S, 12, 0.35, 1.6))
    out += [_ride("rennt", S, 9, 0.7, 3.4), _ride("rennt2", fast, 8, 0.8, 3.2)]
    c = Clip("treibt", fast)                                                                 # die Zügel knallen auf die Rücken der Rosse
    c.to(3.5, fast.but(chest=(-2, 0, 0), look=(-3, 0, 0), rh=(-3.4, -1.6, -9.4), lh=(3.4, -1.6, -9.4)), "out")
    c.to(2.2, fast.but(chest=(12, 0, 0), hip=(0, 3.4, 0.6), rh=(-2.8, 7.6, -11.0), lh=(2.8, 7.6, -11.0)), "strike").mark("snap", c.t - 0.6).to(5, fast)
    out.append(c)
    c = Clip("reisst", S)                                                                    # er wirft sich zurück und reißt an den Zügeln
    c.to(4, S.but(hip=(0, 2.4, 2.4), hipr=(-10, 0, 0), belly=(-6, 0, 0), chest=(-10, 0, 0), look=(-4, 0, 0), rh=(-3.6, 5.6, -5.6), lh=(3.6, 5.6, -5.6), relb=(-0.9, 0.3, 0.7), lelb=(0.9, 0.3, 0.7)), "snap").shake(5, 0.8).to(8, S)
    out.append(c)
    return out + body(S)


# =============================================================================================
# Der Gesandte: kein Krieger
# =============================================================================================

def court() -> list[Clip]:
    """Er steht aufrecht neben dem Thron, die gerollte Urkunde vor der Brust, die Linke auf dem Rücken; er verneigt sich, redet mit den Händen und liest vor."""
    S = Rig(hip=(0.3, 0.0, 0.2), hipr=(-1, 6, 0), belly=(-1, 2, 0), chest=(-2, 3, 0), look=(1, -3, 0), rh=(-3.6, 8.6, -7.6), rup=(0.50, -0.83, -0.24), redge=(-0.20, 0.16, -0.97), relb=(-0.9, 0.5, 0.3),
            lhold=0.0, lh=(5.6, 11.6, 4.8), lup=(-0.80, 0.10, 0.59), ledge=(0, 1, 0), lelb=(0.95, 0.2, 0.4), fr=(-2.0, -0.7, 20, 0, 0), fl=(2.1, 0.9, 14, 0, 0))
    march = S.but(lh=(7.8, 12.0, -1.0), lup=(0, -0.15, -0.99), lelb=(0.8, 0.3, 0.7))
    out = walks(S, march, S, width=1.8)
    open_l = dict(lup=(0.35, 0.10, -0.93), ledge=(0.2, 0.97, 0.1), lelb=(0.9, 0.6, 0.3))      # die offene Hand, Fläche nach oben

    c = Clip("verneigt", S)
    c.to(8, S.but(hip=(0.4, -0.1, 0.6), chest=(-6, 9, 0), look=(-4, -6, 0), lh=(8.8, 2.4, -6.4), lup=(0.4, -0.5, -0.77), lelb=(0.95, 0.4, 0.1)), "out")
    low = S.but(hip=(0, 2.4, 3.2), hipr=(20, 8, 0), belly=(16, 0, 0), chest=(20, 5, 0), look=(24, 0, 0), rh=(-4.0, 11.4, -9.0), rup=(0.55, -0.62, -0.56), lh=(10.4, 11.4, -2.6), lup=(0.86, 0.30, -0.40), lelb=(0.7, -0.2, 0.7),
                fr=(-2.2, 5.0, 26, 0, 0), fl=(2.4, -2.4, 6, 0, 0))
    c.to(10, low).hold(10).to(12, S.but(look=(-2, 0, 0))).to(5, S)
    out.append(c)

    c = Clip("spricht_a", S)                                                                 # „Seht her“: die offene Hand, dreimal im Takt seiner Rede
    g = S.but(chest=(0, -6, 0), look=(2, 4, 2), lh=(7.0, 3.4, -10.4), **open_l)
    c.to(9, g).to(6, g.but(lh=(7.0, 5.8, -10.6), look=(5, 3, 0))).to(6, g.but(lh=(8.8, 2.4, -9.8), chest=(-1, -10, 0))).to(7, g.but(lh=(7.8, 5.6, -10.4), look=(5, 0, -3))).to(7, g.but(lh=(11.2, 2.0, -7.4), chest=(-3, -16, 0), look=(0, 8, 3)))
    c.hold(8).to(11, S)
    out.append(c)

    c = Clip("spricht_b", S)                                                                 # er tippt auf die Urkunde: So steht es geschrieben
    t0 = S.but(rh=(-2.6, 7.4, -9.0), rup=(0.30, -0.93, -0.20), look=(10, 6, 0), lh=(3.6, 5.0, -10.4), lup=(-0.80, 0.20, -0.56), ledge=(0.1, 0.95, 0.3), lelb=(0.9, 0.5, 0.2))
    c.to(9, t0)
    for _ in range(3):
        c.to(3, t0.but(lh=(4.8, 4.4, -10.6), look=(8, 6, 0))).to(2.4, t0, "in")
    c.to(8, S.but(chest=(-1, -8, 0), look=(0, 2, 0), lh=(6.4, 3.0, -9.6), lup=(0.10, -0.42, -0.90), lelb=(0.9, 0.5, 0.2))).hold(6).to(11, S)
    out.append(c)

    c = Clip("spricht_c", S)                                                                 # beide Hände auseinander: Was soll man machen?
    g = S.but(hip=(0, 0.1, 0.4), chest=(-3, 0, 0), look=(2, 0, 7), rh=(-8.4, 7.4, -6.2), rup=(-0.42, -0.60, -0.68), lh=(8.4, 7.2, -6.4), **open_l)
    c.to(9, g).to(7, g.but(rh=(-9.4, 6.0, -5.4), lh=(9.6, 5.8, -5.6), look=(-3, 0, -6), chest=(-5, 0, 0))).hold(6).to(7, g.but(look=(3, -6, 0))).to(11, S)
    out.append(c)

    c = Clip("liest", S)                                                                     # er rollt die Urkunde auf, liest und rollt sie wieder zusammen
    near = S.but(rh=(-1.8, 7.0, -9.0), rup=(0.10, -0.97, -0.22), redge=(0, 0.22, -0.97), look=(16, 0, 0), lh=(2.6, 6.6, -9.4), lup=(-0.10, -0.97, -0.22), ledge=(0, 0.22, -0.97), lelb=(0.9, 0.5, 0.2))
    wide = near.but(rh=(-3.6, 5.4, -9.6), rup=(0.0, -0.95, -0.31), redge=(0, 0.31, -0.95), lh=(3.6, 5.4, -9.6), lup=(0.0, -0.95, -0.31), ledge=(0, 0.31, -0.95), look=(18, 5, 0), chest=(1, 0, 0))
    c.to(10, near)
    a = c.t
    c.to(7, wide)
    for i in range(4):
        c.to(9, wide.but(look=(17 + 1.5 * i, -6, 0))).to(5, wide.but(look=(18 + 1.5 * i, 6, 0)))
    c.to(7, wide.but(look=(2, 0, 0), rh=(-3.6, 6.0, -9.4), lh=(3.6, 6.0, -9.4))).hold(9)
    c.to(7, near)
    b = c.t
    c.to(11, S)
    c.shown("wp_charter_weapon_r_d1", a + 1.5, b - 1.0).hidden("wp_charter_weapon_r_d0", a + 1.5, b - 1.0)
    out.append(c)

    c = Clip("erschrickt", S)                                                                # jemand greift ihn an: Hände hoch, weg
    up = S.but(hip=(0, 1.6, 2.6), hipr=(-10, 14, 0), belly=(-6, 4, 0), chest=(-10, 10, 0), look=(-6, -14, 6), rh=(-6.6, -0.8, -7.4), rup=(-0.30, -0.95, 0.0), relb=(-0.9, 0.7, 0.2), lh=(6.8, -1.6, -7.8), lup=(0.2, -0.95, -0.2),
               ledge=(0, 0.2, -0.97), lelb=(0.9, 0.7, 0.2), fr=(-2.6, 4.6, 24, 0, 0), fl=(2.6, 0.4, 8, 0, 0))
    c.to(4, up, "out", go=-6)
    for i in range(3):
        c.to(3.5, up.but(look=(-4, 12 if i % 2 else -14, -4), rh=(-6.8, 0.2, -7.2), lh=(7.0, -0.6, -7.6))).to(3.5, up)
    c.to(9, S)
    out.append(c)
    return [c for c in out if c.name not in ("steht2", "geht2", "weicht2", "links2", "rechts2")] + [c for c in body(S, weight=0.8, knee=dict(rh=(-4.0, 12.6, -8.6), lh=(4.0, 12.6, -8.6))) if c.name in ("taumelt", "faellt", "faellt2")]


# =============================================================================================
# Räuber und Piraten: kein Fechtbuch, nur böse Erfahrung
# =============================================================================================

def _captive(S: Rig) -> list[Clip]:
    """Gefangen: Er wirft die Waffe fort und kniet mit erhobenen Händen; dann bindet man sie ihm auf den Rücken, er trottet an der Kette und hockt schließlich auf der Pritsche."""
    hands = dict(rup=(-0.14, -0.98, -0.12), redge=(0.2, 0.1, -0.97), relb=(-0.95, 0.5, 0.1), lhold=0.0, lup=(0.14, -0.98, -0.12), ledge=(-0.2, 0.1, -0.97), lelb=(0.95, 0.5, 0.1))
    down = Rig(hip=(0, 9.0, 1.2), hipr=(1, 0, 0), belly=(-1, 0, 0), chest=(0, 0, 0), look=(8, 0, 0), rh=(-8.4, 0.8, -2.2), lh=(8.4, 0.8, -2.2), fr=(-2.8, 7.2, 8, 58, 0), fl=(3.0, 6.6, 8, 58, 0), **hands)
    back = dict(rh=(-2.5, 10.4, 4.9), rup=(0.84, 0.22, 0.50), redge=(0.1, 0.9, -0.4), relb=(-0.95, 0.05, 0.45), lhold=0.0, lh=(2.5, 10.4, 4.9), lup=(-0.84, 0.22, 0.50), ledge=(-0.1, 0.9, -0.4), lelb=(0.95, 0.05, 0.45))
    bound = Rig(hip=(0, 0.6, 0.5), hipr=(4, 0, 0), belly=(4, 0, 0), chest=(9, 0, 0), look=(15, 0, 0), fr=(-1.9, 1.0, 12, 0, 0), fl=(1.9, -0.8, 10, 0, 0), **back)
    out = []
    c = Clip("ergibt", S)
    c.to(5, S.but(hip=(0, 1.0, 1.6), hipr=(-4, 0, 0), belly=(-3, 0, 0), chest=(-6, 0, 0), look=(-4, 0, 0), rh=(-10.4, 4.4, -5.4), lh=(10.2, 4.0, -5.4), **hands), "out")
    c.to(8, S.but(hip=(0, 4.6, 1.4), hipr=(4, 0, 0), chest=(2, 0, 0), look=(4, 0, 0), rh=(-9.2, -3.6, -2.8), lh=(9.2, -3.8, -2.8), fr=(-2.9, 5.6, 14, 30, 0), fl=(3.0, 1.0, 8, 0, 0), **hands))
    c.to(7, down).hold(3)
    out.append(c)
    out.append(breathe("ergeben", down, 30, amp=1.7, weapon=0.35, weight=0.5))
    c = Clip("gebunden", down)                                                               # die Hände werden ihm nach hinten gerissen, er muss aufstehen
    c.to(7, down.but(chest=(10, 0, 0), look=(18, 0, 0), rh=(-7.4, 14.6, 3.2), lh=(7.4, 14.6, 3.2), rup=(0.3, 0.6, 0.74), lup=(-0.3, 0.6, 0.74), relb=(-0.8, 0, 0.6), lelb=(0.8, 0, 0.6)))
    c.to(6, down.but(chest=(13, 0, 0), look=(20, 0, 0), **{**back, "rh": (-2.5, 19.0, 5.6), "lh": (2.5, 19.0, 5.6)})).hold(3)
    c.to(8, bound.but(hip=(0.4, 4.6, 0.8), hipr=(12, 0, 0), fr=(-2.4, 5.0, 14, 32, 0), fl=(2.4, -2.6, 8, 0, 0), rh=(-2.5, 14.6, 5.4), lh=(2.5, 14.6, 5.4))).to(8, bound)
    out.append(c)
    out.append(breathe("gefesselt", bound, 58, amp=0.9, weapon=0.1, weight=0.9))
    out.append(gait("gefesselt_geht", bound, 19, 17, width=1.8, lift=1.3, bob=0.8, sway=1.0, roll=3.2, twist=4, lean=2, plant=0.66, carry=0.1))
    # auf der Kante der Pritsche, die Füße knapp über dem Boden (RogueRenderer hebt ihn auf die Höhe der Pritsche)
    sit = bound.but(hip=(0, 6.2, 1.6), hipr=(-4, 0, 0), belly=(8, 0, 0), chest=(14, 0, 0), look=(20, 0, 0), rh=(-2.4, 16.4, 5.4), lh=(2.4, 16.4, 5.4), fr=(-2.3, -5.6, 10, 0, 0), fl=(2.4, -5.1, 8, 0, 0))
    out.append(breathe("sitzt", sit, 66, amp=1.0, weapon=0.1, weight=0.3))
    return out


def robber() -> list[Clip]:
    """Räuber: geduckt und breitbeinig, die Waffe tief an der Seite, die Linke vorn. In Ruhe liegt sie über der Schulter."""
    S = Rig(hip=(0, 2.3, 0.5), hipr=(10, 22, 0), belly=(4, 6, 0), chest=(9, 11, 0), look=(1, 0, 0), rh=(-10.6, 6.2, -4.0), rup=(-0.34, -0.78, -0.52), redge=(0.2, 0.50, -0.84), relb=(-0.8, 0.3, 0.6),
            lhold=0.0, lh=(7.4, 5.4, -8.8), lup=(0.30, -0.62, -0.72), ledge=(0, 0.76, -0.65), lelb=(0.85, 0.5, 0.2), fr=(-3.2, 4.0, 34, 0, 0), fl=(2.8, -3.4, 6, 0, 0))
    rest = S.but(**{**REST, **FREE_L, "hipr": (1, 6, 0), "chest": (3, 5, 0)}, rh=(-7.0, 5.6, -5.4), rup=(-0.16, -0.60, 0.78), redge=(0.1, -0.79, -0.60), relb=(-0.85, 0.5, 0.2))
    low = rest.but(rh=(-8.2, 11.4, -3.2), rup=(-0.12, 0.34, -0.93), redge=(0, -0.93, -0.34), relb=(-0.8, 0.3, 0.6))
    out = walks(rest, rest, S, run=low.but(rh=(-8.8, 9.0, -2.6), rup=(-0.24, 0.1, -0.97), redge=(0, 0.99, 0.1)), width=2.2, quick=1.1)
    RB = S.but(hip=(-0.5, 1.6, 1.3), hipr=(3, 42, 0), belly=(0, 14, 0), chest=(0, 26, -4), rh=(-11.6, -0.8, 1.6), rup=(-0.46, -0.66, 0.60), redge=(-0.5, -0.15, -0.85), relb=(-0.6, -0.1, 0.8), lh=(8.6, 6.4, -6.6))
    LB = S.but(hip=(0.6, 2.4, -1.2), hipr=(10, -28, 0), belly=(4, -12, 0), chest=(9, -24, 4), lh=(10.4, 6.4, -0.6), lup=(0.4, -0.4, -0.82), relb=(-0.7, 0.5, 0.4), fr=(-2.8, 2.6, 14, 28, 0), fl=(2.6, -5.4, 6, 0, 0))
    c = Clip("hieb", S)                                                                      # weit ausgeholt, quer durch, der Schwung dreht ihn fast um
    c.to(6, RB).hold(1).through(4.5, CUT, LB, go=10).mark("hit", c.t - 2.0).hold(1.5).through(9, [LIFT, (1.0, P(S))], S, ease="io")
    out.append(c)
    over = S.but(hip=(0, -0.4, 0.8), hipr=(-5, 8, 0), belly=(-6, 0, 0), chest=(-13, 6, 0), look=(8, 0, 0), rh=(-7.4, -9.4, 0.2), rup=(-0.16, -0.60, 0.78), redge=(0, -0.79, -0.61), relb=(-0.9, -0.3, 0.2), lh=(8.6, 1.4, -8.4))
    land = S.but(hip=(0, 4.4, -2.0), hipr=(17, -8, 0), belly=(7, 0, 0), chest=(13, -8, 0), look=(12, 0, 0), rh=(-5.2, 10.6, -12.2), rup=(0.05, 0.10, -0.99), redge=(0, 0.99, 0.10), relb=(-0.85, 0.3, 0.3), lh=(9.6, 8.8, -1.0),
                 lup=(0.3, 0.1, -0.95), fr=(-3.0, 4.6, 22, 30, 0), fl=(3.0, -5.8, 6, 0, 0))
    c = Clip("hackt", S)                                                                     # wie auf ein Scheit Holz
    c.to(7, over).hold(1.5).through(4, [(0.5, dict(rh=(-6.6, -5.0, -11.0), rup=(-0.06, -0.90, -0.44), redge=(0, 0.44, -0.90))), (1.0, P(land))], land, go=8, step=(0.0, 0.7)).mark("hit", c.t - 1.2)
    c.shake(4, 1.0).hold(2.5).to(10, S)
    out.append(c)
    c = Clip("stich", S)
    c.to(5, S.but(hip=(-0.3, 1.8, 1.6), hipr=(3, 44, 0), chest=(1, 30, 0), rh=(-10.2, 5.4, 2.0), rup=(0.10, -0.10, -0.99), redge=(0, 0.99, -0.1), relb=(-0.6, 0.0, 0.8)))
    c.to(3, S.but(hip=(0, 3.2, -3.6), hipr=(13, -16, 0), belly=(4, -4, 0), chest=(8, -16, 0), rh=(-4.4, 2.8, -13.8), rup=(0.06, -0.04, -0.99), redge=(0, 0.99, -0.04), relb=(-0.8, 0.2, 0.3), lh=(9.6, 6.8, 1.0), fr=(-2.8, 6.4, 26, 32, 0),
                  fl=(2.8, -6.6, 4, 0, 0)), "strike", go=8, step=(0.0, 0.9)).mark("hit", c.t - 0.7).hold(1).to(8, S)
    out.append(c)
    c = Clip("kopfstoss", S)                                                                 # er packt zu und rammt ihm die Stirn ins Gesicht
    c.to(5, S.but(hip=(0, 2.0, 1.4), hipr=(0, 6, 0), belly=(-6, 0, 0), chest=(-12, 2, 0), look=(-16, 0, 0), lh=(4.2, 2.6, -11.4), lup=(-0.3, -0.5, -0.8), rh=(-10.4, 9.0, -1.0), rup=(-0.3, 0.3, -0.9), redge=(0, -0.9, -0.3)))
    c.to(2.6, S.but(hip=(0, 3.4, -4.6), hipr=(20, 0, 0), belly=(10, 0, 0), chest=(20, 0, 0), look=(22, 0, 0), lh=(5.0, 5.6, -7.0), lup=(-0.3, -0.4, -0.86), rh=(-10.8, 9.4, 0.6), rup=(-0.3, 0.3, -0.9), redge=(0, -0.9, -0.3),
                    fr=(-3.0, 6.0, 24, 30, 0), fl=(2.8, -6.2, 6, 0, 0)), "strike", go=6).mark("hit", c.t - 0.5)
    c.shake(4, 0.9).to(9, S)
    out.append(c)
    c = Clip("wurf", S)                                                                      # ein Messer aus dem Gürtel, mit der Linken über die Schulter
    c.to(4, S.but(lh=(4.4, 9.8, -4.8), lup=(-0.4, 0.3, -0.86), look=(6, 0, 0), chest=(10, 4, 0)))
    c.to(5, S.but(hip=(0.5, 1.4, 1.4), hipr=(2, -30, 0), belly=(-4, -10, 0), chest=(-7, -24, 4), look=(2, 0, 0), lh=(10.0, -6.6, 2.6), lup=(0.2, -0.62, 0.76), ledge=(0, -0.77, -0.63), lelb=(0.8, 0.0, 0.5), fr=(-3.0, 4.6, 30, 0, 0),
                     fl=(2.8, -2.0, 4, 0, 0)))
    c.to(3, S.but(hip=(0, 2.8, -2.2), hipr=(12, 30, 0), belly=(5, 8, 0), chest=(11, 24, 0), look=(2, 0, 0), lh=(4.0, 3.4, -13.6), lup=(0, -0.1, -0.99), ledge=(0, 0.99, -0.1), lelb=(0.8, 0.3, 0.3), rh=(-10.8, 7.6, 0.6), fl=(2.8, -5.6, 4, 0, 0)), "strike", go=5)
    c.mark("throw", c.t - 1.4).hold(2).to(8, S)
    out.append(c)
    dig = Rig(hip=(0, 7.4, 0.6), hipr=(18, 0, 0), belly=(10, 0, 0), chest=(17, 0, 0), look=(24, 0, 0), rh=(-8.8, 15.0, -5.4), rup=(-0.4, 0.2, -0.9), redge=(0, -0.9, -0.2), relb=(-0.9, 0.2, 0.3), lhold=0.0, lh=(3.6, 18.4, -9.6),
              lup=(-0.1, 0.5, -0.86), ledge=(0, 0.86, 0.5), lelb=(0.9, 0.2, 0.3), fr=(-2.6, 7.0, 10, 56, 0), fl=(2.8, -4.6, 6, 0, 0))
    c = Clip("wuehlt", rest)                                                                 # er durchwühlt, was da liegt, hebt etwas hoch, beißt darauf, steckt es ein
    c.to(9, dig)
    for i in range(3):
        c.to(3.2, dig.but(lh=(1.4, 18.8, -11.0), chest=(19, -4, 0))).to(3.2, dig.but(lh=(5.0, 18.0, -8.6), chest=(17, 3, 0)))
    c.to(6, dig.but(hip=(0, 6.8, 0.8), chest=(6, 0, 0), look=(10, 0, 0), lh=(1.6, 3.6, -7.2), lup=(-0.3, -0.9, -0.3), ledge=(0, 0.3, -0.95))).hold(6).to(5, dig.but(chest=(12, 8, 0), lh=(5.6, 13.6, -2.6))).to(9, rest)
    out.append(c)
    c = Clip("jubelt", S)                                                                    # die Waffe in die Höhe, den Kopf im Nacken: Er lacht
    up = S.but(hip=(0, 0.2, 0.6), hipr=(-4, 6, 0), belly=(-6, 0, 0), chest=(-11, 4, 0), look=(-14, 0, 0), rh=(-9.8, -6.8, -2.8), rup=(-0.16, -0.98, 0.0), redge=(0.2, 0, -1), relb=(-0.8, -0.3, 0.2), lh=(10.0, 9.4, -3.4),
               lup=(0.7, 0.2, -0.7), fr=(-3.0, 1.0, 24, 0, 0), fl=(3.0, -1.0, 16, 0, 0))
    c.to(6, up)
    for _ in range(3):
        c.to(3.4, up.but(rh=(-9.8, -4.6, -3.4), hip=(0, 0.8, 0.5), chest=(-7, 4, 0), look=(-9, 0, 0))).to(3.4, up)
    c.to(8, S)
    out.append(c)
    out.append(_order(S, False, False))
    return out + _captive(S) + body(S, weight=1.05, knee=dict(rh=(-8.6, 15.0, -7.6), rup=(-0.36, 0.24, -0.90), redge=(0, -0.96, -0.26), lhold=0.0, lh=(5.0, 12.4, -7.4), lup=(0.2, 0, -1)),
                                    lying=dict(rh=(-12.2, 21.6, -15.6), rup=(-0.72, 0.0, -0.69), redge=(-0.69, 0, 0.72)))


SETS = {"alltag": truppen_alltag.everyday, "raub": robber, "sword": sword, "long": longsword, "great": greatsword, "halberd": halberd, "pike": pike, "axes": axes, "bow": bow, "xbow": crossbow, "pot": firepot, "heal": healer, "drum": drum, "banner": banner, "staff": staff, "knives": knives, "scout": scout,
        "rider": rider, "riderbow": riderbow, "reins": reins, "court": court, "dieb": truppen_diebe_moves.thief}
#: seit es die Große Arena gibt: dazu die Künste ihrer Kämpfer
SETS.update({art: truppen_arena_moves.dazu(art, SETS[art]) for art in truppen_arena_moves.KUENSTE})
#: Kampfarten im Sattel: Der Boden liegt tiefer
MOUNTED = ("rider", "riderbow")
#: so tief darf die Waffe in den Boden (Einheiten)
GROUND = {
    "alltag": truppen_alltag.GROUND,
    "sword": {"faellt": 1.0}, "long": {"scheitelhau": 1.4, "unterhau": 0.8, "faellt": 1.0}, "great": {"scheitelhau": 1.6, "unterhau": 1.0, "stampfer": 1.0, "knieholz": 0.6, "baumfall": 3.0}, "halberd": {"spalter": 2.0, "knieholz": 0.6, "stabsprung": 2.0},
    "axes": {"sprung": 1.6}, "raub": {"hackt": 0.8, "wuehlt": 0.8, "faellt": 1.0, "faellt2": 1.0}, "pike": {"stemmt": 1.6, "stemmt_an": 1.6}, "banner": {"pflanzt": 2.4}, "staff": {"schutz": 0.8, "blitz": 0.8}, "knives": {"sprungschnitt": 2.0}, "bow": {"schlaegt": 0.6},
}
