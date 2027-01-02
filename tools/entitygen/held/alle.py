"""Alle Hiebe des Spielers in fließender Form: Stationen aus den alten Beschreibungen, gerechnet von fluss.py."""
from __future__ import annotations

import numpy as np

from . import fluss
from .fluss import Alt, Fluss, mische

fluss.merke_abschnitte()

from . import clips as alt_clips  # noqa: E402
from . import mehr as alt_mehr  # noqa: E402

#: Waffenart: (Takt, Länge bis zur Spitze, zweischneidig, so weit ist die Deckung schon ausgeholt)
ARTEN = {"schwert": (12.5, 13, True, 0.55), "dolch": (7.7, 8, True, 0.35), "gross": (22, 21, True, 0.55), "axt": (20, 12, False, 0.55), "hammer": (25, 16, True, 0.45),
         "stange": (18, 20, True, 0.35), "rapier": (10.5, 17, True, 0.25), "stab": (14, 17, True, 0.35), "zauber": (14, 14, True, 0.35), "faust": (6, 4, True, 0.3)}


def alte() -> dict:
    out = {}
    for f in (alt_clips.schwert, alt_clips.dolch, alt_clips.gross, alt_clips.axt, alt_clips.hammer, alt_clips.stange, alt_clips.rapier, alt_clips.stab, alt_clips.faust,
              alt_mehr.zauber):
        for c in f():
            out[c.name] = c
    return out


def kette(art: str, vorrat: dict, zahl: int = 8) -> Fluss:
    takt, lang, zwei, holt = ARTEN[art]
    hiebe = [vorrat[f"{art}_{i}"] for i in range(1, 9) if f"{art}_{i}" in vorrat]
    wacht = Alt(vorrat[f"{art}_wacht"]).bei(0.0)
    erster = Alt(hiebe[0])
    # die Deckung: schon ein Stück ausgeholt, dann geht der erste Hieb ohne Umweg los
    w = mische(wacht, erster.bei(erster.ausgeholt()), holt)
    k = Fluss(art, w, takt, lang=lang, zweischneidig=zwei)
    for i, c in enumerate(hiebe):
        a = Alt(c)
        st = a.stationen(zahl, lang=lang)
        weit = float(np.linalg.norm(fluss.spitze(st[0], lang) - fluss.spitze(k.wo, lang)))
        ohne = weit < lang * 0.9
        k.hieb(c.name.split("_")[1], st[1:] if ohne else st, tau=k.tau * (1.0 if ohne else 1.22))
    return k
