"""
Große Dinge aus kleinen Würfeln für Schrollis Kampf (seit Vorschau 29): Eine Gestalt ist ein Gitter aus vollen und leeren Zellen mit Farbe und Leuchten je Zelle. Hier wird daraus ein
Netz aus möglichst großen Rechtecken mit einem gemeinsamen Bild – im selben Format wie Schrolli selbst (creator/<name>.mesh, gelesen von CreatorShape).
"""
from __future__ import annotations

import struct
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image

from .export import Out

ASSETS = Path(__file__).resolve().parents[3] / "src/main/resources/assets/kingdomsatwar"
TEX = ASSETS / "textures/entity/creator"


@dataclass
class Flaeche:
    """Ein Viereck: Ecke, zwei Kanten, Richtung (Modelleinheiten), dazu sein Bild (Zeilen längs b, Spalten längs a; RGBA) und sein Leuchten."""
    p: np.ndarray
    a: np.ndarray
    b: np.ndarray
    n: np.ndarray
    bild: np.ndarray
    glanz: np.ndarray
    knochen: int = 0


def _rechtecke(maske: np.ndarray, gruppe: np.ndarray | None = None):
    """Zerlegt eine Maske in Rechtecke (Zeile, Spalte, Höhe, Breite), die größten zuerst gesucht; ``gruppe``: nur Zellen mit gleicher Nummer zusammen."""
    m = maske.copy()
    h, w = m.shape
    for y in range(h):
        x = 0
        while x < w:
            if not m[y, x]:
                x += 1
                continue
            g = None if gruppe is None else gruppe[y, x]
            x1 = x + 1
            while x1 < w and m[y, x1] and (g is None or gruppe[y, x1] == g):
                x1 += 1
            y1 = y + 1
            while y1 < h and m[y1, x:x1].all() and (g is None or (gruppe[y1, x:x1] == g).all()):
                y1 += 1
            m[y:y1, x:x1] = False
            yield y, x, y1 - y, x1 - x
            x = x1


def gitter(voll: np.ndarray, farbe: np.ndarray, glanz: np.ndarray, groesse: float, mitte=(0.0, 0.0, 0.0), knochen: int = 0, schatten: bool = True) -> list[Flaeche]:
    """Die sichtbaren Flächen eines Gitters [x, y, z] (y zeigt nach unten wie im Modell). ``farbe`` [x, y, z, 3] und ``glanz`` [x, y, z] in 0–1; ``groesse``: Kantenlänge einer Zelle; ``mitte``: wo
    die Mitte des Gitters liegt."""
    n = np.array(voll.shape)
    lo = np.array(mitte, float) - n * groesse / 2
    zu = np.pad(voll, 1)
    licht = np.ones(voll.shape)
    if schatten:                                                                                    # in Winkeln ein wenig dunkler: wie viele Nachbarn sind voll?
        s = np.zeros(voll.shape)
        for dx in (-1, 0, 1):
            for dy in (-1, 0, 1):
                for dz in (-1, 0, 1):
                    s += zu[1 + dx:1 + dx + n[0], 1 + dy:1 + dy + n[1], 1 + dz:1 + dz + n[2]]
        licht = np.clip(1.16 - s / 27.0 * 0.42, 0.72, 1.06)
    out = []
    for achse in range(3):
        u, v = ((1, 2), (0, 2), (0, 1))[achse]                                                      # u: Spalten, v: Zeilen
        for weg in (-1, 1):
            shift = [slice(1, -1)] * 3
            shift[achse] = slice(1 + weg, voll.shape[achse] + 1 + weg)
            offen = voll & ~zu[tuple(shift)]
            for k in range(voll.shape[achse]):
                index = [slice(None)] * 3
                index[achse] = k
                index = tuple(index)
                maske = offen[index]
                if not maske.any():
                    continue
                c, g, l = farbe[index], glanz[index], licht[index]
                maske, c, g, l = maske.T, c.transpose(1, 0, 2), g.T, l.T                              # [v, u]
                for y, x, h, w in _rechtecke(maske):
                    p = lo.copy()
                    p[achse] += (k + (weg > 0)) * groesse
                    p[u] += x * groesse
                    p[v] += y * groesse
                    a, b, r = np.zeros(3), np.zeros(3), np.zeros(3)
                    a[u], b[v], r[achse] = w * groesse, h * groesse, weg
                    teil = np.clip(c[y:y + h, x:x + w] * l[y:y + h, x:x + w, None], 0, 1)
                    bild = np.dstack([teil, np.ones((h, w))])
                    gl = np.dstack([np.clip(c[y:y + h, x:x + w], 0, 1), g[y:y + h, x:x + w]])
                    out.append(Flaeche(p, a, b, r, bild, gl, knochen))
    return out


def packen(flaechen: list[Flaeche], breite: int = 256) -> tuple[list, np.ndarray, np.ndarray]:
    """Legt alle Bilder in Regale; Ergebnis: je Fläche (u, v, w, h), das Bild, das Leuchten (RGBA, 0–255). Gleiche Bilder teilen sich den Platz."""
    plaetze = [None] * len(flaechen)
    gleich: dict[bytes, int] = {}
    folge = sorted(range(len(flaechen)), key=lambda i: (-flaechen[i].bild.shape[0], -flaechen[i].bild.shape[1]))
    x = y = regal = 0
    neu = []
    for i in folge:
        f = flaechen[i]
        h, w = f.bild.shape[:2]
        b = (np.round(f.bild * 255).astype(np.uint8).tobytes() + np.round(f.glanz * 255).astype(np.uint8).tobytes()) + bytes((h, w & 255))
        if b in gleich:
            plaetze[i] = plaetze[gleich[b]]
            continue
        assert w <= breite, w
        if x + w > breite:
            x, y = 0, y + regal
            regal = 0
        regal = max(regal, h)
        plaetze[i] = (x, y, w, h)
        gleich[b] = i
        neu.append(i)
        x += w
    hoch = y + regal
    bild = np.zeros((hoch, breite, 4), np.uint8)
    glanz = np.zeros((hoch, breite, 4), np.uint8)
    for i in neu:
        u, v, w, h = plaetze[i]
        bild[v:v + h, u:u + w] = np.round(flaechen[i].bild * 255)
        glanz[v:v + h, u:u + w] = np.round(flaechen[i].glanz * 255)
    return plaetze, bild, glanz


#: was im letzten Byte eines Vierecks steht: 1, 2, 4 – es leuchtet in der ersten, zweiten, dritten Gestalt; 8 – es ist nur Licht (ohne festes Bild); 16 – es ist Nacht (siehe stern.py)
NUR_LICHT, NACHT = 8, 16


def schreiben(name: str, knochen: list, flaechen: list[Flaeche], farben: dict | None = None, breite: int = 256, nacht=()) -> dict:
    """``knochen``: [(Name, Eltern oder −1, Ort, Quaternion)], Eltern zuerst. Schreibt creator/<name>.mesh und die Bilder (``farben``: Endung → Funktion, die Bild und Leuchten umfärbt).
    ``nacht``: Nummern der Knochen, deren Vierecke aus Nacht sind."""
    plaetze, bild, glanz = packen(flaechen, breite)
    o = Out()
    o.b += struct.pack(">i", 0x4B534348)
    o.short(len(knochen))
    liste = [[] for _ in knochen]
    gross = [float(np.sqrt(np.linalg.norm(f.a) * np.linalg.norm(f.b))) for f in flaechen]
    for i, f in enumerate(flaechen):
        liste[f.knochen].append(i)
    anfang = 0
    for (b, eltern, ort, q), l in zip(knochen, liste):
        l.sort(key=lambda i: -gross[i])
        o.utf(b)
        o.short(eltern)
        o.flt(*ort, *q)
        o.b += struct.pack(">ii", anfang, len(l))
        anfang += len(l)
    o.short(breite, bild.shape[0])
    o.b += struct.pack(">i", anfang)
    for l in liste:
        for i in l:
            f = flaechen[i]
            u, v, w, h = plaetze[i]
            p, a, b = f.p.copy(), f.a, f.b.copy()
            v0, v1 = v, v + h
            if np.cross(a, b) @ f.n > 0:                                                              # alle Flächen laufen gleich herum
                p, b, v0, v1 = p + b, -b, v1, v0
            assert np.abs(np.concatenate([p, p + a + b])).max() < 127.9, (name, p)
            o.short(*(p * 256), *(a * 256), *(b * 256), *(f.n * 32767))
            o.short(u, v0, u + w, v1)
            o.short(gross[i] * 256)
            g = glanz[v:v + h, u:u + w, 3]
            o.byte((7 if g.size and g.max() > 40 and g.mean() > 10 else 0) | (NACHT if f.knochen in nacht else 0) | (NUR_LICHT if bild[v:v + h, u:u + w, 3].max() < 26 else 0))
    ziel = ASSETS / "creator" / f"{name}.mesh"
    ziel.parent.mkdir(parents=True, exist_ok=True)
    ziel.write_bytes(bytes(o.b))
    TEX.mkdir(parents=True, exist_ok=True)
    for endung, fn in (farben or {"": lambda a, b: (a, b)}).items():
        x, y = fn(bild.copy(), glanz.copy())
        Image.fromarray(x, "RGBA").save(TEX / f"{name}{endung}.png", optimize=True)
        Image.fromarray(y, "RGBA").save(TEX / f"{name}{endung}_glow.png", optimize=True)
    return {"Knochen": len(knochen), "Flächen": anfang, "Bild": bild.shape[:2], "KB": len(o.b) // 1024}


def schau(flaechen: list[Flaeche], aus: str, blicke=((30, 12),), breite: int = 640, abstand: float = 6.0, ziel=(0, 0, 0), himmel=((26, 32, 60), (110, 112, 150)), lagen=None) -> None:
    """Vorschau mit Tiefenpuffer. ``lagen``: je Knochen (Drehung 3×3, Ort) – sonst Ruhelage."""
    from .. import stage as st
    eigen = Path("/tmp/vs/schrolli/render.c")
    if eigen.exists():
        st._SRC = eigen
    plaetze, bild, glanz = packen(flaechen)
    bilder = []
    for yaw, pitch in blicke:
        s = st.Stage(breite, breite, ss=2, sky=himmel)
        s.camera(yaw=yaw, pitch=pitch, dist=abstand, target=ziel)
        co, uv, nn = [], [], []
        for f, (u, v, w, h) in zip(flaechen, plaetze):
            r, t = (np.eye(3), np.zeros(3)) if lagen is None else lagen[f.knochen]
            e = np.array([f.p, f.p + f.a, f.p + f.a + f.b, f.p + f.b]) @ r.T + t
            co.append(e)
            uv.append([(u, v), (u + w, v), (u + w, v + h), (u, v + h)])
            nn.append(r @ f.n)
        co, uv, nn = np.array(co), np.array(uv, float), np.array(nn)
        auge = s.target - s.cam.T @ np.array([0, 0, s.dist])
        vorn = np.einsum("ni,ni->n", nn, co.mean(axis=1) - auge) < 0
        licht = np.minimum(1.0, 0.4 + 0.6 * (np.maximum(0, nn @ st._L0) + np.maximum(0, nn @ st._L1)))
        s._emit(co[vorn], uv[vorn], np.repeat(licht[vorn, None], 3, axis=1), bild, glanz)
        bilder.append(s.image())
    o = Image.new("RGB", (breite * len(bilder), breite))
    for i, b in enumerate(bilder):
        o.paste(b, (i * breite, 0))
    o.save(aus, quality=90)
