"""Eine kleine Heldenfigur für die Schaubilder: so groß wie ein Spieler, damit man sieht, wie winzig er auf der Riesenwiese ist."""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from formen import kasten, stoff, wo  # noqa: E402
from gestalt import Wesen  # noqa: E402

HAUT = stoff("#d9a67c", dunkel=0.35, hell=0.95)
HAAR = stoff("#5a3a22", dunkel=0.2, hell=0.7, korn=0.8)
ROCK = stoff("#2f6fc4", dunkel=0.25, hell=0.95, korn=0.3)
HOSE = stoff("#4a4038", dunkel=0.2, hell=0.8, korn=0.3)
STAHL = stoff("#c9d2dc", dunkel=0.3, hell=1.0, glanz=0.8)
UMHANG = stoff("#c22a2a", dunkel=0.22, hell=0.9, korn=0.3)
GURT = stoff("#8a5a2a", dunkel=0.25, hell=0.9)
GOLD = stoff("#f0bf3e", dunkel=0.3, hell=1.0, glanz=0.8)
AUGE = stoff("#2a3a6a", dunkel=0.1, hell=0.6)


def held() -> Wesen:
    w = Wesen("held", weit=40, verborgen=[], einzeln=[], spinne={}, fein=1.0, feiner={}, hoch=32.0)
    k = w.k("leib", None, (0, 12, 0))
    k(kasten((0, 18, 0), (4, 6, 2)), ROCK.mit(flecken=(wo(lambda p, n: abs(p[..., 1] - 13.0) < 1.0, GURT), wo(lambda p, n: (abs(p[..., 0]) < 1.0) & (p[..., 1] > 14), GOLD))))
    k(kasten((0, 14.0, -2.9), (4, 9.5, 0.5)), UMHANG)
    h = w.k("kopf", "leib", (0, 24, 0))
    h(kasten((0, 28, 0), (4, 4, 4)), HAUT.mit(flecken=(wo(lambda p, n: (p[..., 2] > 3.5) & (abs(p[..., 1] - 27.5) < 0.6) & (abs(abs(p[..., 0]) - 2.0) < 1.0), AUGE), wo(lambda p, n: (p[..., 1] > 30) | (p[..., 2] < 0) & (p[..., 1] > 25), HAAR))))
    for v, n in ((1, "l"), (-1, "r")):
        a = w.k("arm_" + n, "leib", (v * 5, 22, 0))
        a(kasten((v * 6, 18, 0), (2, 6, 2)), HAUT.mit(flecken=(wo(lambda p, n_: p[..., 1] > 17, ROCK), wo(lambda p, n_: p[..., 1] < 15, GURT))))
        b = w.k("bein_" + n, None, (v * 2, 12, 0))
        b(kasten((v * 2, 6, 0), (2, 6, 2)), HOSE.mit(flecken=(wo(lambda p, n_: p[..., 1] < 4, GURT),)))
    s = w.k("schwert", "arm_r", (-6, 13, 0))
    s(kasten((-6, 13, 12), (0.5, 1.5, 11)), STAHL)
    s(kasten((-6, 13, 1.5), (0.8, 3.0, 0.8)), GOLD)
    s(kasten((-6, 13, -1.5), (0.6, 0.8, 2.5)), GURT)
    d = w.k("schild", "arm_l", (8, 16, 0))
    d(kasten((8.6, 16, 1), (0.6, 6, 4)), STAHL.mit(flecken=(wo(lambda p, n: (abs(p[..., 1] - 16) < 4.5) & (abs(p[..., 2] - 1) < 2.6), ROCK), wo(lambda p, n: (abs(p[..., 1] - 16) < 1.6) & (abs(p[..., 2] - 1) < 1.6), GOLD))))
    return w
