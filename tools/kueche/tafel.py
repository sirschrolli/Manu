"""Die Tafel: alle Speisen mit ihrer Form und wie man sie ansieht und hält. Einträge machen die Dateien speisen_*.py."""
from __future__ import annotations

from dataclasses import dataclass
from typing import Callable

from szene import Szene


@dataclass
class Eintrag:
    name: str
    bau: Callable[[], Szene]
    halt: str = "teller"            # wie man es in der Hand trägt: teller, schuessel, brett, pfanne, flasche, krug, spiess, frucht, laib, glas
    neigung: float = 36.0           # Blick von oben im Bild fürs Inventar
    drehung: float = 0.0
    ziel: str = "kingdomsatwar"     # Namensraum: minecraft für Minecrafts eigenes Essen
    kontrast: float = 1.0
    stufen: int = 0                 # in so vielen Stücken kann man es am Tisch essen (0: auf einmal)


ALLE: dict[str, Eintrag] = {}


def speise(name: str, halt: str = "teller", **k):
    def deco(f):
        assert name not in ALLE, name
        ALLE[name] = Eintrag(name, f, halt, **k)
        return f
    return deco


def laden() -> dict[str, Eintrag]:
    import importlib
    for m in ("speisen_oberwelt", "speisen_welten", "speisen_vorrat", "speisen_minecraft", "speisen_neu"):
        try:
            importlib.import_module(m)
        except ModuleNotFoundError as e:
            if e.name != m:
                raise
    return ALLE
