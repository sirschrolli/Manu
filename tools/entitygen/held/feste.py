"""
Auf dem Fest (seit 2.0, Vorschau 26): der Spieler tanzt im Reigen mit, springt auf der Stelle, geht mit allen in die Mitte, schreitet zu zweit, steht und fliegt im Sack und
stopft beim Wettessen Kuchen in sich hinein. Die Tänze gehen im Takt der Festmusik (tools/audio/fest_music.py), genau wie die der Festgäste (rulers/truppen_alltag.py).
"""
from __future__ import annotations

import math

import numpy as np

from .clips import L, R, plus, schleife
from .moves import State
from .stil import STAND, TAU, gang

#: ein Schlag der Festmusik in Ticks
SCHLAG = 3 * 60 / 312 * 20
#: Hand in Hand mit den Nachbarn
HAND = STAND.but(hipr=(-1, 0, 0), chest=(-3, 0, 0), rh=(-12.0, 4.8, -1.8), lh=(12.0, 4.8, -1.8))
HOCH_R, HOCH_L = np.array([-9.0, -12.4, -3.0]), np.array([9.0, -12.4, -3.0])


def sanft(x: float) -> float:
    x = min(1.0, max(0.0, x))
    return x * x * (3 - 2 * x)


def reigen(name: str, dir_: int):
    """Ein Galoppschritt je Schlag: Der vordere Fuß greift aus, ein Hüpfer, der hintere schließt auf. ``dir_`` = 1: nach seiner Linken."""
    weg = 18 * 0.8

    def fuss(p: float, auf: float, dauer: float, x0: float):
        q = (p - auf) % 1.0
        if q < dauer:
            return x0 - weg * q, 0.0, 0.0
        u = (q - dauer) / (1 - dauer)
        x = x0 - weg * dauer + (weg * dauer) * (u * u * (3 - 2 * u))
        return x, 2.8 * math.sin(math.pi * u), 20 * (1 - u) ** 2

    def fn(a):
        p = a / TAU
        s = State.of(HAND)
        vx, vh, vn = fuss(p, 0.10, 0.45, 5.6)                                    # der Fuß in Laufrichtung
        hx, hh, hn = fuss(p, 0.66, 0.46, -0.4)
        luft = max(0.0, math.cos(TAU * (p - 0.605))) ** 3
        tief = max(0.0, math.cos(TAU * (p - 0.28))) ** 2
        y = -1.7 * luft + 0.9 * tief
        vorn, hinten = ("fl", "fr") if dir_ > 0 else ("fr", "fl")
        s[vorn] = np.array([vx * dir_, -0.4, 16.0, vn, vh + 1.7 * luft])
        s[hinten] = np.array([hx * dir_, 0.5, 8.0, hn, hh + 1.7 * luft])
        plus(s, hip=(0.3 * dir_ * math.sin(a), y, 0), hipr=(0, 0, 2.4 * dir_ * math.cos(a)), chest=(1.5 * tief, 0, -3.0 * dir_ * math.cos(a)))
        schwung = math.cos(2 * a + 0.5)
        plus(s, rh=(0, 0.9 * schwung, -0.5 * schwung), lh=(0, 0.9 * schwung, -0.5 * schwung))
        return s
    return schleife(name, SCHLAG, fn)


def springt():
    """Vier Schläge auf der Stelle: Hände in die Hüften, die Beine fliegen abwechselnd nach vorn; dann die Arme hoch und hin und her gedreht."""
    steh = STAND.but(hip=(0, 0.5, 0), chest=(-3, 0, 0), rh=(-6.6, 9.4, -0.2), lh=(6.6, 9.4, -0.2), fr=(-2.0, 0.0, 12, 0, 0), fl=(2.0, 0.0, 12, 0, 0))

    def fn(a):
        t = a / TAU * 8                                                          # halbe Schläge
        k, u = int(t) % 8, t - int(t)
        s = State.of(steh)
        hub = math.sin(math.pi * min(1.0, u / 0.72)) if u < 0.72 else 0.0
        oben = sanft((t - 3.7) / 0.5) * sanft((8.0 - t) / 0.5)
        plus(s, hip=(0, -1.6 * hub + 0.9 * (1 - hub) * (0.5 - 0.5 * math.cos(TAU * u)), 0))
        for f in ("fr", "fl"):
            s[f] = s[f] + np.array([0, 0, 0, 0, 1.6 * hub])
        if k < 4:
            w = math.sin(math.pi * u) ** 1.2
            f, sx = ("fr", -1) if k % 2 == 0 else ("fl", 1)
            s[f] = s[f] + np.array([0.6 * sx * w, -7.4 * w, 0, -22 * w, 3.6 * w])
            plus(s, hip=(-0.8 * sx * w, 0, 0.5 * w), hipr=(-6 * w, -9 * sx * w, -3 * sx * w), chest=(-3 * w, 10 * sx * w, 3 * sx * w))
        else:
            plus(s, chest=(-3 * oben, 24 * math.cos(math.pi * (t - 4)) * oben, 0))
        for key, h in (("rh", HOCH_R), ("lh", HOCH_L)):
            s[key] = s[key] + (h - s[key]) * oben
        return s
    return schleife("tanzt_springt", SCHLAG * 4, fn)


def mitte():
    """Vier Schläge hinein, die Arme gehen hoch, vier Schläge wieder heraus."""
    def fn(a):
        t = a / TAU * 8
        x = t if t < 4 else 8 - t
        s = State.of(HAND)
        h = sanft(x / 4)
        for f, sx, ph in (("fr", -1, 0.0), ("fl", 1, math.pi)):
            w = math.pi * x + ph
            s[f] = np.array([2.2 * sx, -3.4 * math.cos(w), 9.0, 12 * max(0.0, -math.sin(w)), 2.3 * max(0.0, -math.sin(w))])
        plus(s, hip=(0, 0.5 - 0.5 * abs(math.sin(math.pi * x)), 0), chest=(-4 * h, 3 * math.cos(math.pi * x), 0))
        for key, ziel in (("rh", HOCH_R), ("lh", HOCH_L)):
            s[key] = s[key] + (ziel - s[key]) * h
        return s
    return schleife("tanzt_mitte", SCHLAG * 8, fn)


def paar():
    """Zu zweit umeinander: die rechten Hände auf Schulterhöhe aneinander, aufrecht, langsame Schritte."""
    def arme(s, a, mitte_, last):
        s["rh"] = np.array([-12.2, -2.0 + 0.4 * mitte_, -3.2])
        s["lh"] = np.array([6.6, 9.4, -0.2])
    return gang("tanzt_paar", STAND.but(hipr=(-2, -4, 0), chest=(-4, -14, 0)), 26, 20, 0.62, hub=1.6, ferse=1.0, neig=0, federn=0.6, tief=0.1, dreh=4, gegen=2, wiege=0.5, kipp=1.4, breit=1.6, zeh=22,
                arme=arme, kopf=0.2)


def sack():
    """Im Sack: stehen (die Hände halten ihn vor dem Bauch fest) und fliegen."""
    steh = STAND.but(hip=(0, 0.9, 0.2), hipr=(4, 0, 0), chest=(5, 0, 0), rh=(-5.2, 7.8, -5.2), lh=(5.2, 7.8, -5.2), fr=(-1.3, 0.0, 2, 0, 0), fl=(1.3, 0.0, 2, 0, 0))

    def steht(a):
        s = State.of(steh)
        plus(s, hip=(0.25 * math.sin(a), 0.45 * (0.5 - 0.5 * math.cos(2 * a)), 0), chest=(1.5 * math.cos(2 * a), 2.0 * math.sin(a), 1.4 * math.sin(a)))
        return s

    def fliegt(a):
        s = State.of(steh.but(hipr=(2, 0, 0), chest=(-1, 0, 0), free=1.0, legr=(-26, 1, 46), legl=(-26, -1, 46), rh=(-5.4, 6.6, -5.0), lh=(5.4, 6.6, -5.0)))
        plus(s, legr=(5 * math.sin(a), 0, 6 * math.cos(a)), legl=(5 * math.sin(a), 0, 6 * math.cos(a)), chest=(0, 2 * math.sin(a), 0))
        return s
    return [schleife("sack_steht", 26, steht), schleife("sack_fliegt", 12, fliegt)]


def wettessen():
    """Über den Tisch gebeugt, abwechselnd mit beiden Händen vom Teller in den Mund."""
    tisch = STAND.but(hip=(0, 0.6, 1.4), hipr=(13, 0, 0), chest=(17, 0, 0), fr=(-2.5, 1.4, 14, 0, 0), fl=(2.5, 0.6, 12, 0, 0))
    unten, mund = np.array([3.2, 4.6, -12.4]), np.array([1.6, -3.6, -6.8])

    def fn(a):
        s = State.of(tisch)
        for key, sx, ph in (("rh", R, 0.0), ("lh", L, math.pi)):
            k = 0.5 - 0.5 * math.cos(a + ph)
            k = k * k * (3 - 2 * k)
            p = unten + (mund - unten) * k
            s[key] = np.array([sx * p[0], p[1], p[2] - 1.6 * math.sin(math.pi * k)])
        plus(s, chest=(2.0 * math.cos(2 * a), 5 * math.sin(a), 0), hip=(0, 0.2 * math.cos(2 * a), 0))
        return s
    return schleife("wettisst", 9, fn)


#: der Hofball (tools/audio/fest_music.py, hofball): ein halber Takt des Schreittanzes (vier Achtel bei 168 in der Minute) und ein ganzer Takt des Springtanzes, in Ticks
HALBTAKT = 4 * 60 / 168 * 20
SPRINGTAKT = 6 * 0.62 * 60 / 168 * 20


def ball() -> list:
    """Auf dem Hofball (wie truppen_alltag.ball): zu zweit schreiten, der Herr hält die Linke der Dame hoch in seiner Rechten; umeinander gehen; der Springtanz."""
    aufrecht = STAND.but(hipr=(-2, 0, 0), chest=(-5, 0, 0))
    huefte_r, huefte_l, rock_r, rock_l = (-6.5, 9.8, -0.4), (6.5, 9.8, -0.4), (-9.6, 8.6, -2.2), (9.6, 8.6, -2.2)
    hoch_r, hoch_l, innen = (-11.8, 0.6, -5.4), (11.8, 0.6, -5.4), (-12.4, -2.0, -3.2)
    out = []

    def haltend(r, l):
        def arme(s, a, mitte_, last):
            s["rh"] = np.array(r) + np.array([0, 0.3 * mitte_, 0])
            s["lh"] = np.array(l) + np.array([0, 0.3 * mitte_, 0])
        return arme

    for name, r, l, blick in (("schreitet_m", hoch_r, huefte_l, -12), ("schreitet_f", rock_r, hoch_l, 12)):
        steht = aufrecht.but(rh=r, lh=l, look=(0, blick, 0))
        out.append(gang(name, steht, HALBTAKT, 18, 0.62, hub=1.5, ferse=0.9, neig=0, federn=0.6, tief=0.1, dreh=2, gegen=1.5, wiege=0.4, kipp=1.0, breit=1.5, zeh=20, arme=haltend(r, l), kopf=0.2))

        def ruht(a, steht=steht):
            s = State.of(steht)
            plus(s, hip=(0.2 * math.sin(a), 0.25 - 0.25 * math.cos(2 * a), 0), chest=(0.8 * math.cos(2 * a), 0, 0.5 * math.sin(a)))
            return s
        out.append(schleife(name + "_steht", HALBTAKT * 2, ruht))
    for name, l in (("umkreist_m", huefte_l), ("umkreist_f", rock_l)):
        out.append(gang(name, aufrecht.but(hipr=(-2, -4, 0), chest=(-4, -14, 0)), HALBTAKT, 20, 0.62, hub=1.6, ferse=1.0, neig=0, federn=0.6, tief=0.1, dreh=3, gegen=1.5, wiege=0.5, kipp=1.3, breit=1.6,
                        zeh=22, arme=haltend(innen, l), kopf=0.2))
    for name, r, l, wurf, luft in (("springt_m", huefte_r, huefte_l, 1.0, 5.2), ("springt_f", rock_r, rock_l, 0.62, 2.8)):
        steht = aufrecht.but(hip=(0, 0.5, 0), rh=r, lh=l)

        def hupft(a, steht=steht, wurf=wurf, luft=luft):
            t = a / TAU * 6                                                      # sechs Achtel: vier Beinwürfe, dann ein hoher Sprung
            s = State.of(steht)
            if t < 4:
                k, u = int(t), t - int(t)
                w = math.sin(math.pi * u) ** 1.2
                hub = luft * 0.3 * (math.sin(math.pi * u / 0.72) if u < 0.72 else 0.0)
                f, sx = ("fr", -1) if k % 2 == 0 else ("fl", 1)
                plus(s, hip=(-0.8 * sx * w, 0.5 * (1 - w) - hub, 0.5 * w), hipr=(-6 * w * wurf, -8 * sx * w, -2 * sx * w), chest=(-2 * w, 8 * sx * w, 2 * sx * w))
                for g in ("fr", "fl"):
                    s[g] = s[g] + np.array([0, 0, 0, 0, hub])
                s[f] = s[f] + np.array([0.5 * sx * w, -8.0 * wurf * w, 0, -25 * wurf * w, 4.8 * wurf * w])
            else:
                x = (t - 4) / 2
                v = min(1.0, max(0.0, (x - 0.24) / 0.52))
                hub = luft * 4 * v * (1 - v)
                duck = 1.9 * (math.exp(-((x - 0.13) / 0.10) ** 2) + math.exp(-((x - 0.86) / 0.09) ** 2))
                plus(s, hip=(0, duck - hub, 0), hipr=(2.2 * duck, 0, 0), chest=(-4 * math.sin(math.pi * v), 0, 0))
                for g, z in (("fr", -2.4), ("fl", 2.6)):
                    s[g] = s[g] + np.array([0, z * math.sin(math.pi * v), 0, 26 * math.sin(math.pi * v), hub + 0.8 * math.sin(math.pi * v)])
            return s
        out.append(schleife(name, SPRINGTAKT, hupft))
    return out


def feste() -> list:
    return [reigen("tanzt_reigen", 1), reigen("tanzt_reigen2", -1), springt(), mitte(), paar(), *sack(), wettessen(), *ball()]
