"""
Bringt die Bewegungen des Spielers in die Mod: ``python3 -m entitygen.held.export`` aus dem Ordner tools schreibt assets/kingdomsatwar/held/held.moves (gelesen
von RulerMotion, abgespielt von client/moves). Bei Hieben steht im Feld „Schrittlänge“, wie weit vorn in der Bewegung begonnen wird: So ist die Klinge gut zwei
Ticks nach dem Klick beim Gegner.
"""
from __future__ import annotations

import struct
import sys
from pathlib import Path

import numpy as np

from ..rulers.export import Out
from .clips import clips
from .rig import DRIVEN, MOVED, PIVOTS, quat

ROOT = Path(__file__).resolve().parents[3]
ZIEL = ROOT / "src/main/resources/assets/kingdomsatwar/held/held.moves"
#: so viele Ticks nach dem Klick soll die Klinge vorn sein
SOFORT = 2.1


def daten(alle) -> bytes:
    o = Out()
    o.b += struct.pack(">i", 0x4B524C32)
    o.utf("held")
    index = {b: i for i, b in enumerate(DRIVEN)}
    o.byte(len(DRIVEN))
    for b in DRIVEN:
        parent, pivot = PIVOTS[b]
        o.utf(b)
        o.byte(-1 if parent is None else index[parent])
        o.flt(*pivot)
        o.byte(MOVED.index(b) if b in MOVED else -1)
    for _ in range(4):
        o.byte(0)
    o.short(len(alle))
    for c in alle:
        poses = c.poses()
        o.utf(c.name)
        o.flt(c.t)
        o.byte(1 if c.loop else 0)
        hit = c.marks.get("hit")
        o.flt(getattr(c, "stride", 0.0) if c.loop else max(0.0, hit[0] - SOFORT) if hit else 0.0)
        o.short(len(poses))
        # wann die Klinge beim Gegner ist: das erste und das letzte Mal (danach kehren die Hände aus der eigenen Sicht zurück)
        o.byte(1 if hit else 0)
        if hit:
            o.utf("hit")
            o.flt(hit[0], hit[-1])
        for b in DRIVEN:
            q = np.array([quat(p[b][0]) for p in poses])
            for i in range(1, len(q)):
                if q[i] @ q[i - 1] < 0:
                    q[i] = -q[i]
            still = bool(np.all(np.abs(q - q[0]) < 2e-4))
            o.byte(0 if still else 1)
            o.short(*((q[:1] if still else q) * 32767).reshape(-1))
        for b in MOVED:
            v = np.array([np.zeros(3) if p[b][1] is None else np.asarray(p[b][1], dtype=float) for p in poses])
            still = bool(np.all(np.abs(v - v[0]) < 2e-3))
            o.byte(0 if still else 1)
            o.short(*((v[:1] if still else v) * 512).reshape(-1))
    return bytes(o.b)


def main() -> None:
    alle = clips()
    if len(sys.argv) > 2 and sys.argv[1] == "--stil":
        # eine der drei Fassungen zur Auswahl (stil.py): dieselbe Datei, die neuen Bewegungen ersetzen die alten gleichen Namens
        from .stil import FASSUNGEN
        neu = {c.name: c for c in FASSUNGEN[sys.argv[2]]()}
        alle = [neu.pop(c.name, c) for c in alle] + list(neu.values())
        sys.argv[1:] = [str(ZIEL.with_name(f"stil_{sys.argv[2]}.moves"))]
    b = daten(alle)
    ziel = Path(sys.argv[1]) if len(sys.argv) > 1 else ZIEL
    ziel.parent.mkdir(parents=True, exist_ok=True)
    ziel.write_bytes(b)
    print(len(alle), "Bewegungen,", len(b) // 1024, "KB,", " ".join(c.name for c in alle))


if __name__ == "__main__":
    main()
