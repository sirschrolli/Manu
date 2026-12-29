"""
Das Zucken: Alle paar Sekunden ruckt etwas an einem Zombie – der Kopf, ein Arm, der ganze Rumpf –, bei jedem etwas anderes und zu einer anderen
Zeit. Es liegt über jeder Bewegung und ist darum nicht eingebacken; dieselbe Rechnung steht im Spiel in ``ZombieAnimator.twitch``.
"""
from __future__ import annotations

import math

import numpy as np

from ..stage import euler

SLOT = 30                                    # höchstens ein Zucken in so vielen Ticks
KINDS = ("head", "head", "arm_r", "arm_l", "chest")


def _hash(seed: int, k: int) -> int:
    h = (seed * 0x9E3779B1 + k * 0x85EBCA77 + 0x5F356495) & 0xFFFFFFFF
    h ^= h >> 15
    h = h * 0x2C1B3C6D & 0xFFFFFFFF
    h ^= h >> 12
    h = h * 0x297A2D39 & 0xFFFFFFFF
    return h ^ h >> 15


def twitch(t: float, seed: int) -> dict[str, tuple[float, float, float]]:
    """Zusätzliche Drehungen (Grad) je Knochen zum Zeitpunkt ``t`` (Ticks)."""
    k = math.floor(t / SLOT)
    h = _hash(seed, k)
    if h % 7 == 0:
        return {}
    d = t - k * SLOT - (h >> 3) % (SLOT - 12)
    if d <= 0 or d > 11:
        return {}
    e = math.exp(-d / 1.9) * math.sin(d * 1.9) * 1.5 * (0.7 + ((h >> 9) % 64) / 128.0)
    side = 1.0 if h >> 16 & 1 else -1.0
    kind = KINDS[(h >> 18) % len(KINDS)]
    if kind == "head":
        return {"head": (7 * e, 26 * e * side, -17 * e * side), "jaw": (20 * abs(e), 0, 0), "chest": (0, 3 * e * side, 0)}
    if kind == "chest":
        return {"chest": (9 * e, 10 * e * side, 6 * e), "head": (-10 * e, -6 * e * side, 8 * e * side), "arm_r": (-10 * e, 0, 6 * e), "arm_l": (-7 * e, 0, -6 * e)}
    fore = "fore" + kind
    x = -1.0 if kind == "arm_r" else 1.0
    return {kind: (-26 * e, 0, 12 * e * -x), fore: (-20 * e, 0, 0), "chest": (2 * e, 5 * e * x, 0), "head": (0, 5 * e * -x, 6 * e)}


def apply(pose: dict, t: float, seed: int) -> dict:
    out = dict(pose)
    for bone, angles in twitch(t, seed).items():
        r, off = out[bone]
        out[bone] = (np.asarray(r) @ euler(*angles), off)
    return out
