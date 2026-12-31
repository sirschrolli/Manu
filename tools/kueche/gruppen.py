"""
gruppen.py – ein Modell aus mehreren starren Gruppen, jede für sich gerade gebaut und dann als Ganzes gedreht. Seit 1.21.11 darf ein Quader im Modell um alle drei Achsen
beliebig gedreht sein (erst x, dann y, dann z). So bleibt ein schräg steckendes Schwert ein sauberes Schwert und wird nicht zur Treppe aus Würfeln.
"""
from __future__ import annotations

from dataclasses import dataclass, replace

import numpy as np

import voxel
from szene import Szene


@dataclass
class Gruppe:
    szene: Szene
    x: float = 0.0
    y: float = 0.0
    z: float = 0.0
    um: tuple = (8.0, 0.0, 8.0)             # darum wird gedreht
    schieb: tuple = (0.0, 0.0, 0.0)         # und danach verschoben
    fein: float = 0.5
    dick: float = 0.07
    leuchtet: int = 0


def matrix(x: float, y: float, z: float) -> np.ndarray:
    a, b, c = np.radians((x, y, z))
    rx = np.array([[1, 0, 0], [0, np.cos(a), -np.sin(a)], [0, np.sin(a), np.cos(a)]])
    ry = np.array([[np.cos(b), 0, np.sin(b)], [0, 1, 0], [-np.sin(b), 0, np.cos(b)]])
    rz = np.array([[np.cos(c), -np.sin(c), 0], [np.sin(c), np.cos(c), 0], [0, 0, 1]])
    return rz @ ry @ rx


def winkel(r: np.ndarray) -> tuple[float, float, float]:
    """Die drei Winkel (erst x, dann y, dann z) zu einer Drehung."""
    y = np.degrees(np.arcsin(np.clip(-r[2, 0], -1.0, 1.0)))
    return float(np.degrees(np.arctan2(r[2, 1], r[2, 2]))), float(y), float(np.degrees(np.arctan2(r[1, 0], r[0, 0])))


def darin(g: Gruppe, x: float = 0.0, y: float = 0.0, z: float = 0.0) -> Gruppe:
    """Dieselbe Gruppe, vorher noch in sich gedreht (um denselben Punkt): die Speichen in einem Rad, das schräg liegt."""
    a, b, c = winkel(matrix(g.x, g.y, g.z) @ matrix(x, y, z))
    return replace(g, x=round(a, 3), y=round(b, 3), z=round(c, 3))


def zusammen(gruppen) -> voxel.Modell:
    flicken, roh, nr = [], [], 0
    for g in gruppen:
        alt, voxel.FEIN = voxel.FEIN, g.fein
        try:
            m = voxel.modell(g.szene, g.dick)
        finally:
            voxel.FEIN = alt
        tex = np.asarray(m.textur.convert("RGBA"))
        th, tw = tex.shape[:2]
        for e in m.elemente:
            seiten = {}
            for s, f in e["faces"].items():
                u0, v0, u1, v1 = f["uv"]
                nr += 1
                flicken.append((nr, tex[round(v0 * th / 16):round(v1 * th / 16), round(u0 * tw / 16):round(u1 * tw / 16)]))
                seiten[s] = nr
            a = [round(e["from"][i] + g.schieb[i], 3) for i in range(3)]
            b = [round(e["to"][i] + g.schieb[i], 3) for i in range(3)]
            if min(a) < -16 or max(b) > 32:
                raise ValueError(f"ragt aus dem Rahmen: {a} bis {b}")
            roh.append((a, b, seiten, g))
    tex, orte = voxel._packen(flicken)
    w, h = tex.size
    elemente = []
    for a, b, seiten, g in roh:
        e = {"from": a, "to": b}
        if g.x or g.y or g.z:
            d = {"origin": [round(g.um[i] + g.schieb[i], 3) for i in range(3)]}
            d.update({k: v for k, v in (("x", g.x), ("y", g.y), ("z", g.z)) if v})
            e["rotation"] = d
        if g.leuchtet:
            e["light_emission"] = g.leuchtet
        e["faces"] = {}
        for s, n in seiten.items():
            x, y, fw, fh = orte[n]
            e["faces"][s] = {"uv": [round(x * 16 / w, 4), round(y * 16 / h, 4), round((x + fw) * 16 / w, 4), round((y + fh) * 16 / h, 4)], "texture": "#t"}
        elemente.append(e)
    return voxel.Modell(elemente, tex, (0, 0, 0))
