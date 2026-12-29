"""Was jeder Herrscher kann, jeder auf seine Art: taumeln, niederknien, wieder aufstehen, fallen, auf dem Thron sitzen, sich erheben."""
from __future__ import annotations

from .moves import Clip, breathe
from .rig import Rig


def common(S: Rig, T: Rig, knee: dict, sit: dict, bar: bool = False, sit_bar: bool | None = None, grace: float = 1.0, droop: dict | None = None,
           lying: dict | None = None) -> list[Clip]:
    """``S``/``T``: Kampfhaltung in der ersten und zweiten Phase; ``knee``, ``sit``: wie er dabei die Waffe hält (Felder von Rig).
    ``droop``: wohin die Waffe zeigt, wenn der Arm hängt; ``lying``: wie sie am Ende neben ihm liegt."""
    out = []
    droop = droop or {}
    lying = lying or {}
    free = dict(lhold=0.0)
    # taumeln: zurück, dann vornüber, wieder fangen
    c = Clip("taumelt", T)
    c.to(5, T.but(hip=(1.2, 1.8, 2.2), hipr=(-10, 24, 6), belly=(-8, 6, 0), chest=(-14, 14, 6), look=(-14, 16, 8), rh=(-9.4, 6.4, -1.0), rup=(-0.7, -0.6, 0.4), lh=(9.6, 7.0, 1.0),
                  lup=(0.4, -0.5, -0.75), fr=(-3.6, 6.0, 30, 0, 0), fl=(3.0, 0.6, 10, 0, 0), **free), "out", go=-9)
    c.to(8, T.but(**{**dict(hip=(-1.0, 3.6, 1.0), hipr=(18, 0, -5), belly=(10, 0, 0), chest=(16, -4, -4), look=(30, -8, -6), rh=(-9.4, 11.4, -4.6), rup=(-0.45, 0.30, -0.84), redge=(0, -0.9, -0.4),
                            lh=(6.4, 12.4, -4.0), lup=(0.3, 0.3, -0.9), fr=(-4.0, 4.4, 26, 0, 0), fl=(3.2, -2.2, 10, 0, 0)), **droop, **free}), go=-5)
    c.hold(9, c._here().but(hip=(0.8, 3.2, 0.8), look=(24, 4, 4))).to(10, T)
    out.append(c)
    # knien
    k = T.but(**{**dict(hip=(0, 8.8, 0.6), hipr=(10, 0, 0), belly=(6, 0, 0), chest=(10, 0, 0), look=(30, 0, 0), relb=(-1, 0.3, 0.2), lelb=(1, 0.3, 0.2), fr=(-2.8, 7.4, 8, 58, 0),
                      fl=(3.0, -4.6, 6, 0, 0)), **knee})
    mid = k.but(hip=(0, 3.0, 0.6), hipr=(9, 0, 0), chest=(9, 0, 0), look=(22, 0, 0), rh=tuple(v - d for v, d in zip(k.rh, (0.6, 2.4, 0.0))), fr=(-3.2, 5.4, 16, 30, 0), fl=(3.0, -4.4, 6, 0, 0))
    c = Clip("kniet_nieder", T)
    c.to(12, mid).to(12, k)
    out.append(c)
    out.append(breathe("kniet", k, 56, amp=1.4 * grace, weapon=0.0, weight=0.2))
    c = Clip("steht_auf", k)
    c.to(14, mid.but(look=(4, 0, 0))).to(14, T)
    out.append(c)
    # fallen: getroffen zurück, auf die Knie, vornüber
    c = Clip("faellt", T)
    c.to(7, T.but(hip=(0.6, 1.6, 2.4), hipr=(-10, 10, 4), belly=(-8, 0, 0), chest=(-16, 6, 4), look=(-24, 8, 4), rh=(-8.8, 8.6, -2.0), rup=(-0.6, 0.2, -0.76), lh=(8.6, 8.0, -1.0), lup=(0.5, 0.2, -0.8),
                  fr=(-3.4, 4.8, 28, 0, 0), **free), "out", go=-5)
    c.to(9, T.but(**{**dict(hip=(0, 9.0, 1.0), hipr=(12, 0, 0), belly=(8, 0, 0), chest=(16, 0, 0), look=(38, 0, 0), rh=(-9.6, 16.0, -5.4), rup=(-0.5, 0.26, -0.82), redge=(0, -0.9, -0.4), lh=(8.8, 15.8, -5.0),
                            lup=(0.5, 0.26, -0.82), ledge=(0, -0.9, -0.4), fr=(-2.8, 7.0, 8, 58, 0), fl=(3.0, 6.2, 8, 58, 0)), **droop, **free}))
    c.hold(8)
    c.to(9, Rig(**{**dict(hip=(0, 11.8, -8.0), hipr=(82, 0, 4), belly=(4, 0, 0), chest=(4, 0, 0), look=(84, 16, 0), rh=(-11.6, 22.0, -16.0), rup=(-0.62, 0.03, -0.78), redge=(0.78, 0, -0.62), lh=(10.8, 22.0, -16.0),
                          lup=(0.62, 0.03, -0.78), ledge=(-0.78, 0, -0.62), fr=(-2.8, 6.8, 10, 78, 0), fl=(3.0, 6.4, 12, 78, 0)), **lying}), "in")
    c.shake(6, 0.7).hold(10)
    out.append(c)
    # auf dem Thron: Er selbst steht (für das Spiel) auf der Sitzfläche; die Füße stehen einen halben Block tiefer davor
    b = bar if sit_bar is None else sit_bar
    down = 5.6
    s0 = S.but(**{**dict(hip=(0, 5.6, 1.2), hipr=(-4, 0, 0), belly=(0, 0, 0), chest=(1, 4, 0), look=(4, -6, 0), relb=(-1, 0.4, 0.4), lelb=(1, 0.4, 0.4), fr=(-3.0, -5.6, 12, 0, 0),
                       fl=(3.0, -4.8, 10, 0, 0)), **sit})
    s = s0.but(hip=(0, 5.6 + down, 1.2), rh=(s0.rh[0], s0.rh[1] + down, s0.rh[2]), lh=(s0.lh[0], s0.lh[1] + down, s0.lh[2]), fr=(*s0.fr[:4], -8.0), fl=(*s0.fl[:4], -8.0))
    out.append(breathe("sitzt", s, 80, bar=b, amp=1.2 * grace, weapon=0.0, weight=0.2))
    c = Clip("erhebt", s, b)
    c.to(12, s.but(hip=(0, 5.0 + down, -2.4), hipr=(24, 0, 0), belly=(6, 0, 0), chest=(8, 0, 0), look=(4, 0, 0), rh=tuple(v + d for v, d in zip(s.rh, (0.4, 0.6, -2.0)))))
    # beim Aufstehen tritt er vom Thron herunter (der Server trägt ihn um "go" nach vorn, er sinkt um die Stufe)
    c.mark("rise").to(10, s0.but(hip=(0, 0.8, -1.0), hipr=(4, 4, 0), chest=(-2, 4, 0), look=(2, 0, 0), rh=tuple(v + d for v, d in zip(s0.rh, (0.4, -3.0, -2.0))), fr=(-3.0, 0.8, 20, 0, 0),
                                 fl=(2.8, -3.0, 8, 0, 0)), go=20)
    c.to(14, S)
    out.append(c)
    return out
