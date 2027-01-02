"""
Was an den Herrschern weht und schwingt (seit 2.0): Umhang, Haar, Bart, Zöpfe. Jede Kette ist eine Reihe von Knochen, an deren Enden
gedachte Gewichte hängen – sie bleiben zurück, wenn er losläuft, schwingen aus, wenn er steht, und fallen senkrecht, wie er sich auch
neigt. Grenzen je Kette halten sie aus dem Leib heraus. Das Spiel rechnet genau so (RulerCloth.java); hier dient es der Vorschau und
später den Bewegungen der Bedrock-Fassung.
"""
from __future__ import annotations

import math
from dataclasses import dataclass, field

import numpy as np

from ..stage import euler
from .rig import PIVOTS


@dataclass
class Chain:
    parent: str                                  # Knochen, an dem sie hängt
    bones: tuple                                 # von oben nach unten
    lengths: tuple                               # Länge jedes Glieds
    pitch: tuple = (-3.0, 80.0)                  # erlaubte Neigung je Glied gegen die Ruhelage (+ = nach hinten)
    roll: tuple = (-22.0, 22.0)
    stiff: float = 0.06                          # wie sehr sie zur Ruhelage zurückwill
    drag: float = 0.10                           # Luftwiderstand
    gravity: float = 1.0
    wind: float = 0.5


#: je Herrscher: was weht
CHAINS = {
    "harald": (
        Chain("chest", ("cape1", "cape2", "cape3"), (8.0, 8.2, 5.8), (-2, 44), (-16, 16), 0.05, 0.20, 1.25),
        Chain("head", ("hair1", "hair2"), (4.4, 4.2), (-6, 45), (-16, 16), 0.22, 0.14),
        Chain("head", ("beard1", "beard2", "braid"), (3.0, 1.8, 3.9), (-60, 6), (-24, 24), 0.24, 0.14),
        Chain("head", ("lock_r",), (3.4,), (-40, 30), (-14, 26), 0.2, 0.14), Chain("head", ("lock_l",), (3.4,), (-40, 30), (-26, 14), 0.2, 0.14),
        Chain("pelt", ("paw",), (5.0,), (-50, 4), (-26, 26), 0.14, 0.12),
    ),
    "morwen": (
        Chain("chest", ("cape1", "cape2", "cape3"), (8.0, 7.4, 6.0), (-2, 50), (-18, 18), 0.04, 0.18, 1.1, wind=0.8),
        Chain("chest", ("torn_cape", "torn_cape2"), (6.8, 5.2), (-2, 80), (-24, 24), 0.03, 0.12, wind=1.0),
        Chain("head", ("hair_tied", "hair_tied2"), (5.8, 5.0), (-4, 50), (-18, 18), 0.12, 0.13),
        Chain("head", ("hair_loose", "hair_loose2"), (5.6, 5.4), (-4, 70), (-26, 26), 0.06, 0.12, wind=0.9),
        Chain("head", ("lock_r",), (8.0,), (-50, 24), (-14, 26), 0.14, 0.13), Chain("head", ("lock_l",), (8.0,), (-50, 24), (-26, 14), 0.14, 0.13),
    ),
    "kasimir": (
        Chain("chest", ("cape1", "cape2", "cape3"), (7.8, 7.2, 4.2), (-2, 50), (-20, 20), 0.045, 0.17, 1.1),
        Chain("head", ("hair1",), (2.6,), (-6, 40), (-14, 14), 0.25, 0.15),
        Chain("head", ("curl_r",), (2.4,), (-26, 26), (-10, 24), 0.25, 0.15), Chain("head", ("curl_l",), (2.4,), (-26, 26), (-24, 10), 0.25, 0.15),
        Chain("hips", ("sash_end",), (7.0,), (-70, 12), (-26, 26), 0.05, 0.11),
    ),
    "ansgar": (
        Chain("chest", ("cape1", "cape2", "cape3"), (8.0, 7.2, 5.0), (-2, 52), (-18, 18), 0.04, 0.17, 1.1, wind=0.7),
        Chain("head", ("ponytail", "ponytail2"), (5.4, 4.6), (-10, 60), (-28, 28), 0.10, 0.12),
        Chain("head", ("hair_free", "hair_free2"), (3.8, 3.8), (-4, 60), (-22, 22), 0.10, 0.12),
        Chain("head", ("lock_r",), (4.2,), (-50, 26), (-14, 24), 0.18, 0.13), Chain("head", ("lock_l",), (4.2,), (-50, 26), (-24, 14), 0.18, 0.13),
    ),
}


def _lesser(hair: tuple, beard: tuple, *more: Chain, cape: tuple = (-2, 46)) -> tuple:
    """Was an den kleineren Herrschern weht: der Umhang, alle Haar- und Barttrachten, unter denen das Reich wählt, und Eigenes."""
    locks = {
        "long": (Chain("hair_long", ("long1", "long2"), (4.2, 4.0), (-4, 55), (-18, 18), 0.14, 0.14),),
        "tail": (Chain("hair_tail", ("tail1", "tail2"), (4.8, 4.2), (-10, 60), (-26, 26), 0.12, 0.12),),
        "braids": (Chain("hair_braids", ("braid_r", "braid_r2"), (4.9, 4.4), (-40, 30), (-12, 24), 0.14, 0.13), Chain("hair_braids", ("braid_l", "braid_l2"), (4.9, 4.4), (-40, 30), (-24, 12), 0.14, 0.13)),
        "wild": (Chain("hair_wild", ("mane1", "mane2"), (3.7, 3.8), (-4, 50), (-16, 16), 0.18, 0.14),),
        "curls": (Chain("hair_curls", ("curls1",), (3.2,), (-4, 35), (-14, 14), 0.25, 0.15),),
    }
    chins = {
        "long": (Chain("beard_long", ("beard_long1", "beard_long2"), (3.4, 3.0), (-60, 6), (-22, 22), 0.24, 0.14),),
        "fork": (Chain("beard_fork", ("beard_fork1",), (3.4,), (-50, 6), (-20, 20), 0.26, 0.15),),
    }
    out = [Chain("chest", ("cape1", "cape2", "cape3"), (6.9, 6.9, 6.2), cape, (-16, 16), 0.05, 0.19, 1.2)]
    for h in hair:
        out += locks.get(h, ())
    for b in beard:
        out += chins.get(b, ())
    return tuple(out) + more


CHAINS |= {
    "knight": _lesser(("long", "tail", "curls"), ("long",)),
    "brute": _lesser(("wild", "braids", "long", "tail"), ("long", "fork")),
    "fencer": _lesser(("long", "tail", "curls"), (), Chain("hips", ("sash1", "sash2"), (4.8, 3.4), (-60, 20), (-26, 26), 0.05, 0.11), cape=(-2, 52)),
    "fox": _lesser(("long", "tail", "curls"), (), Chain("pelt", ("brush1", "brush2", "brush3"), (3.2, 3.8, 3.8), (-10, 60), (-30, 30), 0.07, 0.12, 1.1), Chain("scarf", ("scarf_end",), (4.2,), (-50, 10), (-30, 30), 0.10, 0.12)),
}

GRAVITY = 16 * 14.0                              # Einheiten je Sekunde²
#: so weit (Grad gegen die Senkrechte) schwingt ein Glied höchstens hoch, jedes weitere ein Stück mehr
SWING_LIMIT, SWING_MORE = 56.0, 9.0


class Cloth:
    def __init__(self, model, chains):
        self.model, self.chains = model, chains
        self.state: dict = {}
        self.time = 0.0

    def step(self, world: dict, dt: float, shift=(0.0, 0.0, 0.0)) -> dict:
        """``world``: Knochen → (Drehung, Ort) im Modell; ``shift``: wo der Kämpfer steht (Einheiten). Gibt die neuen Drehungen zurück."""
        out = {}
        shift = np.asarray(shift, dtype=float)
        self.time += dt
        for ci, c in enumerate(self.chains):
            if c.parent not in world or c.bones[0] not in self.model.bones:
                continue
            pr, pp = world[c.parent]
            pp = pp + shift
            pts = self.state.get(ci)
            fresh = pts is None
            if fresh:
                pts = []
            r, base = pr, pp
            lean = math.degrees(math.acos(max(-1.0, min(1.0, float(pr[1, 1]))))) + 5.0      # der Leib lehnt sich selbst weiter vor: der Stoff liegt auf ihm
            new = []
            for i, (b, ln) in enumerate(zip(c.bones, c.lengths)):
                bone = self.model.bones[b]
                base = base + r @ np.array(bone.pivot)
                rest = euler(*bone.rotation)
                rr = r @ rest
                if fresh:
                    q = base + rr @ np.array([0, ln, 0.0])
                    old = q
                else:
                    q0, old0 = pts[i]
                    v = (q0 - old0) * (1 - c.drag) ** (dt * 40)
                    t = self.time
                    gust = np.array([math.sin(t * 1.7 + ci + i * 0.7), 0.0, math.sin(t * 2.3 + ci * 1.3 + i * 0.5)]) * c.wind * 16 * 1.2
                    q = q0 + v + (np.array([0, GRAVITY * c.gravity, 0]) + gust) * dt * dt
                    old = q0
                d = q - base
                n = np.linalg.norm(d)
                d = d / n if n > 1e-6 else rr[:, 1]
                limit = math.radians(min(180.0, max(SWING_LIMIT + SWING_MORE * i, lean)))
                side = math.hypot(d[0], d[2])
                if side > 1e-4 and d[1] < math.cos(limit):
                    d = np.array([d[0] / side * math.sin(limit), math.cos(limit), d[2] / side * math.sin(limit)])
                lo = rr.T @ d
                px = math.degrees(math.asin(max(-1.0, min(1.0, lo[2]))))
                rz = math.degrees(math.atan2(-lo[0], lo[1]))
                if abs(rz) > 90:                                        # nach oben geklappt
                    rz = math.copysign(180 - abs(rz), rz)
                    px = math.copysign(180 - abs(px), px) if abs(px) > 1e-6 else 180.0
                k = 1 - (1 - c.stiff) ** (dt * 40)
                px, rz = px * (1 - k), rz * (1 - k)
                px, rz = max(c.pitch[0], min(c.pitch[1], px)), max(c.roll[0], min(c.roll[1], rz))
                m = rest @ euler(px, 0, rz)
                r = r @ m
                q = base + r @ np.array([0, ln, 0.0])
                new.append((q, old))
                out[b] = (m, None)
            self.state[ci] = new
        return out
