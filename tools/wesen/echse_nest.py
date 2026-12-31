"""
Geckos und Echsen für die Spinnen der Dungeons und die großen (2.0, Teil 7): Eisgecko, Geckojunges, Geistergecko, Warandame, Kragenechse, Echsenritter, Sternengecko. Sie stehen in
derselben Liste wie die anderen ({@code echse.ARTEN}).

    python3 echse_nest.py schau AUS.jpg [ART…]
"""
from __future__ import annotations

import math
import random
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from echse import Echse, art, laengs, main, punkte, ringel  # noqa: E402
from formen import ei, flecken, kapsel, kristall, kugel, rau, schnitt, stoff, strang, wo  # noqa: E402
from gestalt import Wesen  # noqa: E402
from spinne_nest import _galaxie, _sterne, eiersack, krieger, schleier  # noqa: E402

NEST = ("eis", "spinnling", "weberin", "brutmutter", "koenigin", "ritter", "sternweberin", "sternling")


@art("eis", "Eisgecko (für die Eisspinne)")
def eisgecko() -> Wesen:
    """Gletscherblau; aus Nacken, Rücken und Schwanz wachsen Kristalle aus klarem Eis."""
    tief = stoff("#24507e", dunkel=0.08, hell=0.84, korn=0.4, zelle=0.8, glanz=0.4)
    blau = stoff("#5fa8dc", dunkel=0.2, hell=0.96, korn=0.3, zelle=0.8, glanz=0.5)
    eis = stoff("#bfe9fb", dunkel=0.42, hell=1.0, glanz=0.95, eigen=0.10)
    kern = stoff("#8ff0ff", dunkel=0.55, hell=1.0, glanz=0.8, eigen=0.6)
    e = Echse("echse_eis", 4.6, tief, stoff("#a9d4ee", dunkel=0.4, hell=1.0), lang=1.08, breit=1.14, kopf=1.05, beine=1.08, dick=1.15, muster=(wo(ringel(0.4, 3.8, 1.2, 0.5), blau), flecken(1.8, 0.70, eis, 4)), zehe=eis,
              auge="#7fe8ff", schimmer="#7fe8ff", weit=46)
    y, l, b = e.y, 1.08, 1.14
    rng = random.Random(5)
    for i in range(16):
        z = 6.0 * l - i * 0.95
        v = (0, 1, -1)[i % 3]
        h = (1.0 - abs(i - 6) / 13) * rng.uniform(0.85, 1.2)
        e.leib(kristall((v * 1.7, y + 2.2 - abs(v) * 0.4, z), (v * 0.45, 1.0, -0.45), 4.2 * h, 0.95 * h + 0.15, 6, 0.45), kern if i % 5 == 2 else eis, wichtig=1)
    for i in range(6):
        v = (1, -1)[i % 2]
        e.huefte(kristall((v * 1.2, y + 1.8, -5.4 * l - i * 0.9), (v * 0.4, 1.0, -0.5), 3.0 - i * 0.25, 0.8, 6, 0.45), eis)
    for g, um, ls, r0, r1 in e.glieder[:4]:
        for t in (0.25, 0.75):
            g(kristall((0, um[1] + r0 * 0.6, um[2] - ls * t), (0, 1.0, -0.6), 1.0 + r0, 0.36 + r0 * 0.16, 6, 0.5), eis)
    for v in (1, -1):
        e.kopf(kristall((v * 2.0, y + 2.4, e.kz + 1.2), (v * 0.5, 1.0, -0.8), 4.0, 0.75, 6, 0.5), eis)
    return e.w


@art("spinnling", "Geckojunges (für den Spinnling)")
def geckojunges() -> Wesen:
    """Weiß wie Milch, mit dunklen Bändern und großen roten Augen."""
    e = Echse("echse_spinnling", 3.8, stoff("#efe6d4", dunkel=0.4, hell=1.0, korn=0.25), stoff("#fff6e6", dunkel=0.6, hell=1.0), kopf=1.16, lang=0.84, beine=0.94, muster=(wo(ringel(0.0, 3.6, 1.2, 0.3), stoff("#5a4850", dunkel=0.14, hell=0.84)),),
              auge="#ff4a3a", schimmer="#ff2a20", augen=1.12)
    e.w.info["feiner"] = {"kopf": 2, "kiefer": 2, "augen": 2}
    return e.w


@art("weberin", "Geistergecko (für die Netzweberin)")
def geistergecko() -> Wesen:
    """Silberweiß mit goldenen Tupfen; vom breiten Schwanz hängen Seidenfäden."""
    silber = stoff("#d9d9e2", dunkel=0.32, hell=1.0, korn=0.3, glanz=0.5)
    gold = stoff("#d7a441", dunkel=0.26, hell=0.97, glanz=0.5)
    dunkel = stoff("#3a3240", dunkel=0.08, hell=0.8, korn=0.3)
    seide = stoff("#ffffff", dunkel=0.7, hell=1.0, eigen=0.12)
    e = Echse("echse_weberin", 4.2, silber, stoff("#f6f2ea", dunkel=0.55, hell=1.0), lang=1.06, breit=0.92, beine=1.08, dick=1.0, muster=(wo(punkte(2.4, 0.62, 6, 0.1), gold), wo(ringel(1.2, 5.0, 0.9, 0.5), dunkel)), zehe=gold,
              auge="#ffb347", schimmer="#ffb347", weit=46)
    for (g, um, ls, r0, r1), br in zip(e.glieder[1:4], (2.4, 2.8, 1.9)):
        g(ei((0, um[1], um[2] - ls * 0.5), (br, 0.7, ls * 0.6)), silber.mit(flecken=(wo(punkte(1.8, 0.5, 6, 0.1), gold),)))
        for v in (1, -1):
            schleier(e.w, f"schwanz{e.glieder.index((g, um, ls, r0, r1)) + 1}", 0, v * br * 0.8, (um[2] - ls * 0.5, um[1]), ls * 0.9, 3.4, seide, int(br * 10) + v, 0.8)
    return e.w


def junge(sz, orte, farbe, g=1.0) -> None:
    """Kleine Geckos, dicht aneinandergeschmiegt: {@code orte}: (x, y, z, Drehung)."""
    schwarz = stoff("#120f12", dunkel=0.03, hell=0.8, glanz=1.0)
    for i, (x, y, z, w) in enumerate(orte):
        c, d = np.array([x, y, z]), np.array([math.sin(w), 0.0, math.cos(w)])
        f = farbe if i % 2 else farbe.mit(hell=-1.0)
        sz(ei(tuple(c), (0.75 * g, 0.6 * g, 1.15 * g)), f)
        sz(kugel(tuple(c + d * 1.35 * g + (0, 0.15, 0)), 0.72 * g), f)
        sz(strang([tuple(c - d * 0.8 * g), tuple(c - d * 2.0 * g + (0.3, 0.1, 0)), tuple(c - d * 3.0 * g)], 0.36 * g, 0.12), f)
        for v in (1, -1):
            sz(kugel(tuple(c + d * 1.6 * g + np.array([v * 0.5 * g, 0.45 * g, 0])), 0.22 * g), schwarz, wichtig=2)
            q = np.array([d[2], 0, -d[0]]) * v
            for a in (0.5, -0.6):
                sz(kapsel(tuple(c + d * a * g), tuple(c + d * a * g + q * 1.3 * g + (0, -0.5 * g, 0)), 0.22 * g, 0.18 * g), f)


@art("brutmutter", "Warandame (für die Brutmutter)")
def warandame() -> Wesen:
    """Schwer, pflaumenfarben und schrumpelig; auf dem Rücken drängen sich ihre Jungen, um den Leib hängt ein Kranz aus Eiern."""
    lila = stoff("#5a3a66", dunkel=0.09, hell=0.84, korn=0.7, zelle=0.7)
    dunkel = stoff("#2a1a2e", dunkel=0.04, hell=0.64, korn=0.5)
    fahl = stoff("#a98a92", dunkel=0.22, hell=0.93, korn=0.3)
    ei_ = stoff("#e9e2d0", dunkel=0.42, hell=1.0, korn=0.3)
    e = Echse("echse_brutmutter", 5.6, lila, fahl, lang=1.2, breit=1.45, kopf=1.24, beine=1.18, dick=1.35, schwanz=1.12, muster=(wo(ringel(0.6, 4.6, 1.5, 0.8), dunkel), flecken(1.7, 0.72, fahl, 8)), auge="#8fe04a", schimmer="#8fe04a", augen=0.82, weit=58)
    y, l, b = e.y, 1.2, 1.45
    for i in range(5):
        v = 1 if i % 2 else -1
        eiersack(e.huefte if i > 2 else e.leib, (v * 4.6 * (0.98 if i < 3 else 0.86), y + 0.4 + 0.4 * (i % 3), 3.4 * l - i * 3.0), 1.45 - 0.08 * i, ei_, i)
    junge(e.w.k("brut", "leib", (0, y + 3.6, -0.5)), [(1.9, y + 3.7, 3.6, 0.3), (-1.8, y + 3.7, 2.2, -0.4), (1.7, y + 3.8, -0.4, 0.2), (-2.0, y + 3.7, -1.6, -0.2), (0.1, y + 4.2, 5.2, 0.0), (0.0, y + 4.3, 0.8, 0.6)],
          stoff("#d8c4a4", dunkel=0.26, hell=0.98, korn=0.3), 1.25)
    e.kamm(fahl, [(6.6 * l - i * 1.7, y + 3.4 - 0.10 * i, 0.9) for i in range(3)], 1.6, 0.5)
    return e.w


def kragen(e: Echse, farbe, rand, streif, gross: float) -> None:
    """Der Kragen der Kragenechse: ein großer, gezackter Fächer um den Hals; angelegt liegt er am Nacken ({@code kragen} ist ein eigener Knochen)."""
    y, z = e.y + 0.9, e.kz + 0.9
    k = e.w.k("kragen", "kopf", (0, y, z))
    e.w.info["feiner"]["kragen"] = 2

    def f(p):
        x, h = p[..., 0], p[..., 1] - y
        w = np.arctan2(x, h)
        r = gross * (1.0 + 0.07 * np.abs(np.sin(w * 7.0))) * (1.0 - 0.18 * (np.cos(w) < -0.6))
        d = np.hypot(x, h)
        return np.maximum(d - r, np.maximum(1.4 - d, np.abs(p[..., 2] - z + 0.045 * d * d / gross * 2.0) - 0.36))
    muster = lambda p, n: (np.abs(np.sin(np.arctan2(p[..., 0], p[..., 1] - y) * 7.0)) < 0.30)  # noqa: E731
    aussen = lambda p, n: np.hypot(p[..., 0], p[..., 1] - y) > gross * 0.90  # noqa: E731
    k(f, farbe.mit(flecken=(wo(aussen, rand), wo(muster, streif))))


@art("koenigin", "Kragenechse (für die Spinnenkönigin)")
def kragenechse() -> Wesen:
    """Schwarz mit violettem Schimmer, eine Krone aus bleichen Dornen, Augen wie Bernstein; droht sie, stellt sie ihren gewaltigen Kragen auf."""
    schwarz = stoff("#211a29", dunkel=0.04, hell=0.80, glanz=0.6, korn=0.4, zelle=0.7)
    violett = stoff("#6a3fae", dunkel=0.14, hell=0.94, glanz=0.5, korn=0.2)
    knochen = stoff("#e4d8bc", dunkel=0.32, hell=1.0, korn=0.3)
    rot = stoff("#e01f22", dunkel=0.24, hell=0.92, eigen=0.34)
    bern = stoff("#ffb030", dunkel=0.4, hell=1.0, eigen=0.3)
    seide = stoff("#f2eee4", dunkel=0.55, hell=1.0)
    uhr = lambda p, n: (np.abs(p[..., 0]) < 0.5 + np.abs(p[..., 2] + 0.4) * 0.62) & (np.abs(p[..., 2] + 0.4) < 3.0) & (n[..., 1] > 0.3)  # noqa: E731
    e = Echse("echse_koenigin", 6.4, schwarz, stoff("#4a3560", dunkel=0.12, hell=0.9), lang=1.22, breit=1.32, kopf=1.22, beine=1.24, dick=1.2, schwanz=1.3, muster=(wo(ringel(0.8, 4.2, 1.0, 0.8), violett), wo(uhr, rot)),
              schwanzmuster=(wo(ringel(0.8, 4.2, 1.0, 0.8), violett),), zehe=violett, auge="#ffb030", schimmer="#ffb030", augen=0.95, weit=62)
    y, l = e.y, 1.22
    kragen(e, violett.mit(hell=-0.5), rot, bern, 9.2)
    kr = e.w.k("krone", "kopf", (0, y + 3.2, e.kz + 2.4))
    for i in range(7):
        w_ = math.radians(-105 + i * 35)
        h = (2.6, 3.6, 4.6, 5.8, 4.6, 3.6, 2.6)[i]
        a = np.array([math.sin(w_) * 2.2, y + 3.0, e.kz + 2.6 + math.cos(w_) * 1.7])
        d = np.array([math.sin(w_) * 0.35, 1.0, math.cos(w_) * 0.25 - 0.25])
        kr(strang([tuple(a), tuple(a + d * h * 0.5), tuple(a + d * h * 0.95 + (0, 0, -0.4))], 0.58, 0.14), knochen.mit(hell=0.6 * (i % 2)))
    e.kamm(knochen, [(5.4 * l - i * 2.0, y + 2.9 + 0.2 * math.sin(i), 1.0 + 0.3 * (i % 2)) for i in range(5)], 2.4, 0.6)
    e.kamm(knochen, [(-5.2 * l - i * 2.0, y + 2.7 - 0.3 * i, 0.9) for i in range(3)], 2.0, 0.55, e.huefte)
    for g, um, ls, r0, r1 in e.glieder[:4]:
        for t in (0.15, 0.6):
            for v in (1, -1):
                g(kapsel((v * r0 * 0.7, um[1] + r0 * 0.5, um[2] - ls * t), (v * (r0 + 1.3), um[1] + r0 + 0.9, um[2] - ls * t - 0.9), 0.42, 0.14), knochen)
    schleier(e.w, "schwanz4", 0, 0.0, (e.glieder[3][1][2] - 2.6, e.glieder[3][1][1]), 6.0, 5.0, seide, 5, 1.2)
    e.w.info["schau"] = 1.3
    return e.w


@art("ritter", "Echsenritter (für den Spinnenritter)")
def echsenritter() -> Wesen:
    """Der Krieger mit Lanze und Schild, hier auf dem Leib einer gepanzerten Gürtelechse."""
    schwarz = stoff("#2a2530", dunkel=0.04, hell=0.78, glanz=0.5, korn=0.4)
    stahl = stoff("#3a3442", dunkel=0.06, hell=0.88, glanz=0.9, korn=0.2)
    rand = stoff("#8d7a56", dunkel=0.2, hell=0.96, glanz=0.8)
    knochen = stoff("#cdbf9f", dunkel=0.28, hell=0.98)
    e = Echse("echse_ritter", 6.6, schwarz, stoff("#6d6066", dunkel=0.2, hell=0.92), lang=1.16, breit=1.24, kopf=1.14, beine=1.28, dick=1.2, schwanz=1.0, auge="#ff3a2a", schimmer="#ff3a2a", augen=0.85, weit=58)
    y, l = e.y, 1.16
    for i in range(6):                                                               # Panzerschienen, eine über der anderen
        z = 6.6 * l - i * 2.5
        rr = (3.3, 4.6, 4.9, 4.8, 4.5, 3.9)[i]
        sz = e.leib if i < 4 else e.huefte
        sz(schnitt(ei((0, y + 0.3, z), (rr, 3.5 * (0.82, 1.0, 1.05, 1.0, 0.95, 0.85)[i], 1.75)), lambda p: (y + 0.4) - p[..., 1]), stahl.mit(flecken=(wo(lambda p, n, z=z: p[..., 2] < z - 0.95, rand),)))
        for v in (1, -1):
            sz(strang([(v * rr * 0.86, y + 1.6, z), (v * (rr + 0.9), y + 2.3, z - 0.6), (v * (rr + 1.5), y + 3.4, z - 1.4)], 0.55, 0.14), knochen)
    for g, um, ls, r0, r1 in e.glieder[:4]:
        g(schnitt(ei((0, um[1] + 0.2, um[2] - ls * 0.45), (r0 + 0.5, r0 + 0.55, ls * 0.44)), lambda p, m=um[1]: m - p[..., 1]), stahl.mit(flecken=(wo(lambda p, n, z=um[2] - ls * 0.75: p[..., 2] < z, rand),)))
    q = e.kf
    e.kopf(schnitt(ei((0, y + 1.6, e.kz + 3.6 * q), (3.3 * q, 2.5 * q, 4.4 * q)), lambda p: (y + 2.5 * q) - p[..., 1]), stahl)
    e.kopf(strang([(0, y + 3.4 * q, e.kz + 6.6 * q), (0, y + 4.8 * q, e.kz + 5.6 * q), (0, y + 6.4 * q, e.kz + 5.8 * q)], 0.7, 0.14), knochen)
    krieger(e.w, "leib", (0, y + 2.4, 1.2), echse=True)
    e.w.info["schau"] = 1.3
    return e.w


@art("sternweberin", "Sternengecko (für die Sternenweberin)")
def sternengecko() -> Wesen:
    """Ein Gecko aus Nachthimmel: von Sternen übersät, auf dem Rücken eine Galaxie, Kristalle wachsen ihm aus Nacken und Schwanz."""
    nacht = stoff("#161a44", dunkel=0.05, hell=0.80, glanz=0.6, korn=0.3)
    stern = stoff("#e8f4ff", dunkel=0.85, hell=1.0, eigen=0.95)
    blau = stoff("#6fc0ff", dunkel=0.6, hell=1.0, eigen=0.85)
    rosa = stoff("#d79bff", dunkel=0.6, hell=1.0, eigen=0.8)
    kr = stoff("#a9d4ff", dunkel=0.42, hell=1.0, glanz=1.0, eigen=0.42)
    m = np.array([0.0, 8.0, 1.0])
    kern = lambda p, n: (np.hypot(p[..., 0], p[..., 2] - m[2]) < 0.95) & (n[..., 1] > 0.2)  # noqa: E731
    e = Echse("echse_sternweberin", 6.2, nacht, stoff("#2c2f66", dunkel=0.1, hell=0.85), lang=1.24, breit=1.36, kopf=1.24, beine=1.26, dick=1.2, schwanz=1.35, muster=(wo(kern, stern), wo(_galaxie(m, 5.6), blau), wo(_galaxie(m + (0.4, 0, 0.3), 6.0), rosa.mit(hell=-0.6)), wo(_sterne(0.55, 0.06, 5), stern)),
              schwanzmuster=(wo(_sterne(0.55, 0.09, 5), stern),), zehe=blau, auge="#e8f4ff", schimmer="#e8f4ff", weit=64)
    y, l = e.y, 1.24
    for i in range(5):
        for v in (1, -1):
            z = 6.4 * l - i * 3.2
            sz = e.leib if z > -4.4 * l else e.huefte
            sz(kristall((v * 3.2, y + 1.9, z), (v * 0.8, 1.0, -0.4), 4.4 - abs(i - 1.5) * 0.7, 0.85, 6, 0.4), kr, wichtig=1)
    for g, um, ls, r0, r1 in e.glieder[:4]:
        g(kristall((0, um[1] + r0 * 0.6, um[2] - ls * 0.5), (0, 1.0, -0.5), 1.6 + r0, 0.4 + r0 * 0.2, 6, 0.45), kr)
    for v in (1, -1):
        e.kopf(kristall((v * 2.2, y + 3.0, e.kz + 1.4), (v * 0.5, 1.0, -0.8), 4.6, 0.85, 6, 0.45), kr)
    licht = stoff("#cfe8ff", dunkel=0.85, hell=1.0, eigen=0.9)
    schleier(e.w, "schwanz5", 0, 0.0, (e.glieder[4][1][2] - 3.6, e.glieder[4][1][1]), 5.0, 6.0, licht, 5, 0.8)
    e.w.info["schau"] = 1.3
    return e.w


@art("sternling", "Sternenjunges (für den Sternspinnling)")
def sternenjunges() -> Wesen:
    """Ein Splitter Nachthimmel mit Schwanz."""
    nacht = stoff("#1b2050", dunkel=0.06, hell=0.84, glanz=0.5, korn=0.3)
    stern = stoff("#e8f4ff", dunkel=0.85, hell=1.0, eigen=0.95)
    blau = stoff("#6fc0ff", dunkel=0.6, hell=1.0, eigen=0.85)
    e = Echse("echse_sternling", 3.8, nacht, stoff("#3a3f7c", dunkel=0.12, hell=0.88), kopf=1.12, lang=0.86, beine=0.96, muster=(wo(_sterne(0.55, 0.10, 5), stern), wo(laengs(0.0, 0.42, 0.0, 0.2), blau)), zehe=blau, auge="#e8f4ff", schimmer="#e8f4ff",
              augen=1.05)
    e.w.info["feiner"] = {"kopf": 2, "kiefer": 2, "augen": 2}
    return e.w


if __name__ == "__main__":
    if len(sys.argv) == 3:
        sys.argv += list(NEST)
    main()
