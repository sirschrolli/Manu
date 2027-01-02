"""
Bewegungen der Diebesgilde (Kampfart „dieb“, seit 2.0). Im Kampf die Messer der Attentäter; dazu mit leeren Händen: tief geduckt huschen, lauern, horchen, eine Truhe ausräumen,
den Sack schultern und damit davonlaufen, pfeifen, eine Rauchkugel werfen. Und die Elster: wie sie auf ihrem Sessel hängt, sich verbeugt, in Vögel zerfällt und wieder aufsteht.
"""
from __future__ import annotations

from . import fox_moves
from .moves import Clip, breathe, gait
from .rig import Rig

#: leere Hände, tief in den Knien, die Linke tastet voraus
LEER = Rig(hip=(0, 4.9, 0.9), hipr=(18, 14, 0), belly=(9, 4, 0), chest=(13, 6, 0), look=(4, 0, 0), rh=(-7.8, 9.4, -6.4), rup=(-0.20, -0.52, -0.83), redge=(0, 0.85, -0.53), relb=(-0.85, 0.4, 0.3),
           lhold=0.0, lh=(6.4, 7.2, -9.8), lup=(0.16, -0.62, -0.77), ledge=(0, 0.78, -0.62), lelb=(0.85, 0.4, 0.3), fr=(-2.3, 3.6, 24, 16, 0), fl=(2.2, -3.2, 4, 0, 0))
#: aufrecht, aber auf dem Sprung (so steht einer, der reden will)
STAND = Rig(hip=(0.3, 0.5, 0.3), hipr=(3, 10, 0), belly=(2, 2, 0), chest=(4, 4, 0), look=(2, 0, 0), rh=(-6.6, 11.6, -2.2), rup=(-0.1, 0.3, -0.95), redge=(0, 0.95, 0.3), relb=(-0.85, 0.4, 0.4),
            lhold=0.0, lh=(6.4, 11.4, -2.6), lup=(0.1, 0.3, -0.95), ledge=(0, 0.95, 0.3), lelb=(0.85, 0.4, 0.4), fr=(-2.3, 1.4, 20, 0, 0), fl=(2.1, -1.4, 8, 0, 0))
#: die Rechte hält den Strick des Sacks über der Schulter
STRICK = dict(rh=(-3.0, 0.2, -4.7), rup=(0.30, -0.80, 0.52), redge=(0.2, -0.5, -0.84), relb=(-0.9, 0.5, -0.1))


def _stille() -> list[Clip]:
    out = [gait("huscht", LEER, 23, 27, width=1.9, lift=3.5, bob=0.5, sway=0.8, roll=2.0, twist=8, lean=3, carry=0.8)]
    sack = LEER.but(hip=(0, 4.4, -0.4), hipr=(24, 8, 0), chest=(15, 4, 0), look=(0, 0, 0), **STRICK)
    out.append(gait("huscht_sack", sack, 24, 25, width=2.1, lift=3.0, bob=0.7, sway=1.2, roll=3.2, twist=6, lean=3, carry=0.25))
    lauf = LEER.but(hip=(0, 2.0, -1.0), hipr=(20, 4, 0), belly=(7, 0, 0), chest=(10, 2, 0), look=(-6, 0, 0), lh=(7.6, 7.6, -4.6), **STRICK)
    out.append(gait("rennt_sack", lauf, 10.4, 42, width=1.9, lift=4.4, bob=1.7, sway=1.1, roll=4.0, twist=9, lean=5, carry=0.35, plant=0.44, float_=1.2))
    # lauern: reglos geduckt, nur der Kopf geht langsam hin und her
    c = Clip("lauert", LEER, loop=True)
    tief = LEER.but(hip=(0, 5.8, 1.0), chest=(15, 6, 0))
    c.to(10, tief.but(look=(2, 38, 0), chest=(15, 12, 0))).hold(16).to(18, tief.but(look=(0, -40, 0), chest=(15, -4, 0))).hold(18).to(8, tief.but(look=(6, 0, 0))).to(8, LEER)
    out.append(c)
    # horchen: den Kopf gehoben, die Hand hinterm Ohr
    c = Clip("lauscht", LEER)
    ohr = LEER.but(hip=(0, 3.8, 0.8), chest=(4, 10, 0), look=(-9, 16, 0), lh=(6.0, -4.2, -2.0), lup=(0.2, -0.85, 0.5), ledge=(0.5, 0.3, 0.8), lelb=(0.95, 0.1, 0.2))
    c.to(7, ohr).hold(10).to(6, ohr.but(look=(-9, 34, 0), chest=(4, 16, 0))).hold(9).to(8, LEER)
    out.append(c)
    # sich ganz klein machen
    c = Clip("duckt", LEER)
    klein = LEER.but(hip=(0, 9.0, 0.8), hipr=(24, 0, 0), belly=(14, 0, 0), chest=(20, 0, 0), look=(10, 0, 0), rh=(-5.6, 15.4, -7.0), lh=(5.6, 15.2, -7.6), fr=(-2.8, 6.4, 16, 58, 0), fl=(2.8, -2.4, 6, 30, 0))
    c.to(4, klein, "snap").hold(26).to(8, LEER)
    out.append(c)
    # an der Truhe: knien, mit beiden Händen wühlen, über die Schulter sehen, etwas Glänzendes ansehen, einstecken
    knie = Rig(hip=(0, 7.0, 1.4), hipr=(13, 0, 0), belly=(8, 0, 0), chest=(11, 0, 0), look=(24, 0, 0), rh=(-3.6, 12.2, -11.2), rup=(-0.1, 0.62, -0.78), redge=(0, 0.78, 0.62), relb=(-0.9, 0.2, 0.3),
               lhold=0.0, lh=(3.6, 12.2, -11.2), lup=(0.1, 0.62, -0.78), ledge=(0, 0.78, 0.62), lelb=(0.9, 0.2, 0.3), fr=(-2.7, 6.4, 10, 56, 0), fl=(3.0, -3.0, 8, 0, 0))
    a = knie.but(rh=(-2.0, 14.4, -12.0), lh=(4.6, 11.4, -10.2), chest=(13, 6, 0))
    b = knie.but(rh=(-4.8, 11.2, -10.0), lh=(1.8, 14.4, -12.0), chest=(13, -6, 0))
    c = Clip("raeumt_aus", LEER)
    c.to(8, knie).mark("auf", 7)
    for _ in range(3):
        c.to(3.6, a).to(3.6, b)
    c.to(5, knie.but(chest=(6, 24, 0), belly=(6, 10, 0), look=(4, 82, 0))).hold(8).to(5, knie)
    c.to(3.6, a).to(3.6, b).to(6, knie.but(hip=(0, 6.6, 1.8), chest=(4, 0, 0), look=(12, 0, 0), lh=(1.4, 3.8, -8.4), lup=(-0.2, -0.95, -0.2), ledge=(0, 0.2, -0.98))).mark("glanz").hold(8)
    c.to(5, knie.but(chest=(12, 20, 0), look=(18, 20, 0), lh=(-3.6, 12.4, -4.4), lup=(-0.6, 0.4, -0.7))).mark("sack").to(5, knie)
    for _ in range(2):
        c.to(3.6, b).to(3.6, a)
    c.to(5, knie).to(8, LEER)
    out.append(c)
    # den vollen Sack auf den Rücken schwingen
    c = Clip("schultert", LEER)
    c.to(6, LEER.but(hip=(0, 6.4, 0.6), chest=(20, 16, 0), look=(20, 10, 0), rh=(-8.6, 15.6, -4.4), lh=(-3.0, 15.4, -6.6), rup=(-0.1, 0.8, -0.6), lup=(-0.4, 0.8, -0.4)))
    c.to(4, LEER.but(hip=(0, 2.4, 0.2), hipr=(6, 10, 0), chest=(0, 8, 0), look=(4, 0, 0), rh=(-5.6, -3.4, -3.4), rup=(0.2, -0.9, 0.3), lh=(4.2, 2.0, -7.6), relb=(-0.95, -0.1, 0.1)), "strike").mark("sack")
    c.to(6, sack)
    out.append(c)
    # zwei Finger im Mund: ein leiser Pfiff
    c = Clip("pfeift", LEER)
    mund = LEER.but(hip=(0, 3.0, 0.8), hipr=(8, 10, 0), chest=(2, 6, 0), look=(-8, 0, 0), lh=(1.0, -1.0, -5.6), lup=(-0.55, -0.70, 0.45), ledge=(0, 0.5, 0.86), lelb=(0.95, 0.5, 0.1))
    c.to(5, mund).mark("pfiff").hold(9, mund.but(chest=(-1, 6, 0), look=(-11, 0, 0))).to(6, LEER)
    out.append(c)
    # die Rauchkugel vor die eigenen Füße
    c = Clip("rauch", LEER)
    c.to(4, LEER.but(hip=(0, 2.6, 1.2), hipr=(4, 10, 0), chest=(-4, 2, 0), look=(4, 0, 0), lh=(6.6, -6.6, -4.2), lup=(0.1, -0.8, 0.6), ledge=(0, -0.6, -0.8), lelb=(0.9, -0.2, 0.2)))
    c.to(2.6, LEER.but(hip=(0, 6.6, 0.0), hipr=(22, 10, 0), chest=(20, 0, 0), look=(14, 0, 0), lh=(3.4, 15.6, -9.2), lup=(0, 0.9, -0.4), ledge=(0, 0.4, 0.9)), "strike").mark("throw", c.t - 0.6).hold(3).to(7, LEER)
    out.append(c)
    # „Kommt!“: die Linke winkt die anderen heran
    c = Clip("winkt_ran", LEER)
    w = LEER.but(hip=(0, 3.6, 0.8), chest=(6, 10, 0), look=(0, 20, 0), lh=(7.0, 0.6, -8.0), lup=(-0.1, -0.95, -0.3), ledge=(0, 0.3, -0.95))
    c.to(5, w)
    for _ in range(3):
        c.to(3.2, w.but(lh=(5.6, 1.4, -5.2), lup=(-0.2, -0.90, 0.4))).to(3.2, w)
    c.to(6, LEER)
    out.append(c)
    return out


def _elster(S: Rig) -> list[Clip]:
    out = [breathe("wartet", STAND, 62, amp=0.8, weapon=0.15, weight=1.3)]
    # eine tiefe Verbeugung, der Umhang fliegt zur Seite
    c = Clip("verbeugt", STAND)
    c.to(7, STAND.but(hip=(0.2, 0.0, 0.5), chest=(-5, 6, 0), look=(-4, 0, 0), lh=(9.4, 1.4, -5.4), lup=(0.6, -0.6, -0.5), lelb=(0.95, 0.3, 0.1)), "out")
    c.to(10, STAND.but(hip=(0, 2.8, 3.0), hipr=(22, 6, 0), belly=(16, 0, 0), chest=(18, 4, 0), look=(22, 0, 0), rh=(-1.0, 7.6, -8.2), rup=(0.8, -0.5, -0.3), relb=(-0.95, 0.3, 0.2), lh=(10.6, 10.0, 1.4), lup=(0.86, 0.2, 0.46),
                       lelb=(0.7, -0.2, 0.7), fr=(-2.2, 4.8, 24, 0, 0), fl=(2.4, -2.4, 6, 0, 0))).hold(10).to(11, STAND)
    out.append(c)
    # sie zerfällt: die Arme vor der Brust gekreuzt, dann weit auf wie Flügel, auf die Zehen
    c = Clip("schwarm", S)
    c.to(5, S.but(hip=(0, 4.6, 0.8), hipr=(16, 0, 0), belly=(8, 0, 0), chest=(16, 0, 0), look=(18, 0, 0), rh=(4.2, 5.4, -7.8), rup=(0.62, -0.74, -0.25), redge=(0, 0.3, -0.95), lh=(-4.2, 6.6, -7.4), lup=(-0.62, -0.74, -0.25), ledge=(0, 0.3, -0.95)))
    flug = S.but(hip=(0, -1.4, -0.6), hipr=(-6, 0, 0), belly=(-6, 0, 0), chest=(-10, 0, 0), look=(-16, 0, 0), rh=(-11.0, -8.8, 1.6), rup=(-0.72, -0.66, 0.2), redge=(0, 0.2, -0.98), relb=(-0.6, -0.4, 0.6),
                 lh=(11.0, -8.8, 1.6), lup=(0.72, -0.66, 0.2), ledge=(0, 0.2, -0.98), lelb=(0.6, -0.4, 0.6), fr=(-1.8, 1.0, 10, 34, 0), fl=(1.8, -0.6, 6, 34, 0))
    c.to(4, flug, "strike").mark("swarm", c.t - 1.0).hold(4)
    out.append(c)
    # und sie steht wieder auf: aus der Hocke, die Flügel falten sich
    c = Clip("erscheint", flug.but(hip=(0, 8.6, 0.6), hipr=(22, 0, 0), belly=(12, 0, 0), chest=(18, 0, 0), look=(14, 0, 0), rh=(-11.6, 9.0, 3.0), lh=(11.6, 9.0, 3.0), rup=(-0.8, 0.1, 0.6), lup=(0.8, 0.1, 0.6), fr=(-2.8, 6.0, 14, 56, 0), fl=(2.8, -3.4, 6, 0, 0)))
    c.to(5, S.but(hip=(0, 5.0, 0.4), hipr=(18, 10, 0), chest=(14, 6, 0), look=(6, 0, 0))).to(5, S)
    out.append(c)
    # auf ihrem Sessel: zurückgelehnt, ein Bein über der Lehne; sie wirft eine Münze hoch und fängt sie
    thron = Rig(hip=(0.6, 5.9, 2.6), hipr=(-14, 16, 4), belly=(10, 4, 0), chest=(8, 6, -4), look=(4, -4, 0), rh=(-7.4, 7.0, -6.2), rup=(-0.1, -0.7, -0.7), redge=(0, 0.7, -0.7), relb=(-0.95, 0.5, 0.2), lhold=0.0,
                lh=(8.4, 9.0, -1.0), lup=(0.4, -0.2, -0.9), ledge=(0, 0.95, -0.2), lelb=(0.9, 0.2, 0.4), fr=(-3.4, -6.4, 14, 0, 0), fl=(9.4, -5.4, 44, 0, 8.4))
    c = Clip("thront", thron, loop=True)
    c.to(14, thron.but(chest=(9, 7, -4), look=(5, -6, 0))).to(5, thron.but(rh=(-7.4, 8.4, -6.4)))
    c.to(2.4, thron.but(rh=(-7.4, 3.8, -6.6), look=(-10, -6, 0)), "strike").mark("coin").to(7, thron.but(rh=(-7.4, 4.6, -6.6), look=(-20, -6, 0))).to(4, thron.but(rh=(-7.4, 7.4, -6.2), look=(10, -8, 0))).mark("fang")
    c.hold(6).to(16, thron.but(look=(6, 10, 0), chest=(8, 3, -3))).hold(8).to(12, thron)
    out.append(c)
    # in der Hängematte: auf dem Rücken, die Hände hinter dem Kopf, ein Knie angewinkelt (die Hüfte liegt über dem Ursprung, die Füße zeigen nach vorn)
    matte = Rig(hip=(0, 1.0, 0.0), hipr=(-76, 0, 0), belly=(4, 0, 0), chest=(4, 0, 0), look=(-45, 12, 0), rh=(-2.8, 7.8, 16.8), rup=(0.9, 0.1, 0.4), redge=(0, 0.95, 0.3), relb=(-1.0, -0.2, -0.1),
                lhold=0.0, lh=(2.8, 8.0, 16.6), lup=(-0.9, 0.1, 0.4), ledge=(0, 0.95, 0.3), lelb=(1.0, -0.2, -0.1), fr=(-2.6, -10.8, 14, -62, 12.4), fl=(2.4, -5.6, 8, -4, 11.0))
    c = Clip("matte", matte, loop=True)
    c.to(24, matte.but(chest=(1, 0, 0), look=(-47, 12, 0), fl=(2.9, -5.6, 8, -4, 11.0))).to(30, matte).to(24, matte.but(chest=(1, 0, 0), look=(-47, 9, 0), fl=(2.0, -5.6, 8, -4, 11.0))).to(30, matte)
    out.append(c)
    c = Clip("vom_thron", thron)
    c.to(7, thron.but(hip=(0.2, 5.7, 0.0), hipr=(14, 8, 0), belly=(12, 0, 0), chest=(14, 0, 0), look=(4, 0, 0), fl=(2.4, -4.8, 8, 0, 0), fr=(-2.6, -4.2, 14, 0, 0), rh=(-7.4, 12.0, -5.0), lh=(7.4, 12.0, -5.0)))
    c.to(9, STAND.but(fl=(2.1, -4.6, 8, 0, 0), fr=(-2.3, -4.0, 20, 0, 0), hip=(0.2, 0.6, -3.6)), step=(0.0, 1.0)).to(5, STAND)
    out.append(c)
    return out


def thief() -> list[Clip]:
    from . import truppen_moves as M
    S = fox_moves.T
    return M.knives() + _stille() + _elster(S) + M._captive(LEER)
