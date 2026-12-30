"""
Das 3D-Modell für Hand und Tisch: Die Szene wird in kleine Würfel von einem halben Bildpunkt (1/32 Block) zerlegt, diese werden zu möglichst wenigen Quadern
zusammengefasst, und jede sichtbare Fläche bekommt ihr eigenes Stück Textur – jeder Würfel seine Farbe, mit weichem Licht, Schatten in den Ritzen und Glanz.
Heraus kommen ein gewöhnliches Minecraft-Modell (JSON) und eine Textur.
"""
from __future__ import annotations

import json
import math
from dataclasses import dataclass

import numpy as np
from numba import njit
from PIL import Image

from form import V, _v
from szene import GRUND, STUFEN, Szene, farben

FEIN = 0.5
LICHT = _v((-0.30, 0.90, 0.32))
LICHT = LICHT / np.linalg.norm(LICHT)
SEITEN = {"west": (0, -1), "east": (0, 1), "down": (1, -1), "up": (1, 1), "north": (2, -1), "south": (2, 1)}


@njit(cache=True)
def _summe(a):
    nx, ny, nz = a.shape
    s = np.zeros((nx + 1, ny + 1, nz + 1), np.int32)
    for i in range(nx):
        for j in range(ny):
            z = 0
            for k in range(nz):
                z += a[i, j, k]
                s[i + 1, j + 1, k + 1] = z + s[i, j + 1, k + 1] + s[i + 1, j, k + 1] - s[i, j, k + 1]
    return s


@njit(cache=True)
def _in(s, x0, y0, z0, x1, y1, z1):
    return s[x1, y1, z1] - s[x0, y1, z1] - s[x1, y0, z1] - s[x1, y1, z0] + s[x0, y0, z1] + s[x0, y1, z0] + s[x1, y0, z0] - s[x0, y0, z0]


@njit(cache=True)
def _wachsen(s, form, x, y, z, folge):
    """Der größte Quader aus lauter vollen Würfeln um (x, y, z), der in der gegebenen Reihenfolge der Achsen wächst."""
    lo = np.array([x, y, z])
    hi = np.array([x + 1, y + 1, z + 1])
    for achse in folge:
        for richtung in (0, 1):
            while True:
                if richtung == 0:
                    if lo[achse] == 0:
                        break
                    lo[achse] -= 1
                else:
                    if hi[achse] == form[achse]:
                        break
                    hi[achse] += 1
                voll = (hi[0] - lo[0]) * (hi[1] - lo[1]) * (hi[2] - lo[2])
                if _in(s, lo[0], lo[1], lo[2], hi[0], hi[1], hi[2]) != voll:
                    if richtung == 0:
                        lo[achse] += 1
                    else:
                        hi[achse] -= 1
                    break
    return lo, hi


@njit(cache=True)
def _rechtecke(sichtbar, darf, saat):
    """Deckt alle sichtbaren Felder einer Ebene mit möglichst wenigen Rechtecken ab; sie dürfen auch über Felder laufen, die im Inneren liegen ({@code darf})."""
    np.random.seed(saat)
    n, m = sichtbar.shape
    form = np.array([1, n, m])
    s = _summe(darf.reshape(1, n, m))
    offen = sichtbar.copy()
    folgen = np.array([[1, 2], [2, 1]])
    aus = []
    while True:
        rest = np.argwhere(offen > 0)
        if len(rest) == 0:
            break
        so = _summe(offen.reshape(1, n, m))
        best, bw = (0, 0, 1, 1), -1
        for v in range(min(80, len(rest))):
            i, k = rest[v] if len(rest) <= 80 else rest[np.random.randint(len(rest))]
            for f in folgen:
                lo, hi = _wachsen(s, form, 0, i, k, f)
                w = _in(so, 0, lo[1], lo[2], 1, hi[1], hi[2])
                if w > bw:
                    bw, best = w, (lo[1], lo[2], hi[1], hi[2])
        # nicht größer als nötig: Ränder ohne sichtbares Feld fallen weg
        a0, b0, a1, b1 = best
        while a1 - a0 > 1 and _in(so, 0, a0, b0, 1, a0 + 1, b1) == 0:
            a0 += 1
        while a1 - a0 > 1 and _in(so, 0, a1 - 1, b0, 1, a1, b1) == 0:
            a1 -= 1
        while b1 - b0 > 1 and _in(so, 0, a0, b0, 1, a1, b0 + 1) == 0:
            b0 += 1
        while b1 - b0 > 1 and _in(so, 0, a0, b1 - 1, 1, a1, b1) == 0:
            b1 -= 1
        offen[a0:a1, b0:b1] = 0
        aus.append((a0, b0, a1, b1))
    return aus


@dataclass
class Modell:
    elemente: list
    textur: Image.Image
    voll: tuple

    def json(self, textur: str, eltern: str | None = None, extra: dict | None = None) -> dict:
        j: dict = {"parent": eltern} if eltern else {}
        j["textures"] = {"t": textur, "particle": textur}
        j["elements"] = self.elemente
        if extra:
            j.update(extra)
        return j


def _raster(sz: Szene, lo: V, n: V, teile, dick: float) -> tuple[V, V]:
    g = np.stack(np.meshgrid(*[lo[i] + (np.arange(n[i], dtype=np.float32) + 0.5) * FEIN for i in range(3)], indexing="ij"), axis=-1)
    d = teile.abstand(g.reshape(-1, 3)).reshape(g.shape[:-1])
    return g, _glatt(d < dick)


def _nachbarn(v: V) -> V:
    p = np.pad(v, 1).astype(np.int8)
    return p[:-2, 1:-1, 1:-1] + p[2:, 1:-1, 1:-1] + p[1:-1, :-2, 1:-1] + p[1:-1, 2:, 1:-1] + p[1:-1, 1:-1, :-2] + p[1:-1, 1:-1, 2:]


def _glatt(v: V) -> V:
    """Schließt einzelne Löcher und nimmt einzelne Buckel weg: ruhigere Flächen, weniger Vierecke."""
    v = v | (_nachbarn(v) >= 5)
    v = v & (_nachbarn(v) >= 2)
    return v | (_nachbarn(v) >= 5)


def ohne_beiwerk(sz: Szene) -> Szene:
    """Was im Bild neben Flasche, Krug oder Säckchen liegt, kommt nicht mit in die Hand."""
    if sz.gefaess is None:
        return sz
    x, z, r = sz.gefaess
    bleibt = []
    for i, t in enumerate(sz.teile):
        a, _ = Szene([t]).raum(0.5)
        b = Szene([t]).raum(0.5)[1]
        mx, mz = (a[0] + b[0]) / 2, (a[2] + b[2]) / 2
        weit = math.hypot(mx - x, mz - z)
        if weit < r * 0.98 or a[1] > 6.0 and weit < r * 1.2:
            bleibt.append(t)
    return Szene(bleibt)


def modell(sz: Szene, dick: float = 0.07, kontrast: float = 1.0, saat: int = 1, unten: bool = True) -> Modell:
    sz = ohne_beiwerk(sz)
    lo, hi = sz.raum()
    lo = np.floor(lo / FEIN) * FEIN
    lo[1] = max(lo[1], 0.0)
    n = np.ceil((hi - lo) / FEIN).astype(int) + 1
    fest = Szene([t for t in sz.teile if t.stoff.alpha >= 255])
    klar = Szene([t for t in sz.teile if t.stoff.alpha < 255])
    lagen = []
    g, voll_f = _raster(sz, lo, n, fest, dick) if fest.teile else (None, np.zeros(tuple(n), bool))
    if fest.teile:
        lagen.append((fest, voll_f, voll_f))
    if klar.teile:
        g, voll_k = _raster(sz, lo, n, klar, dick)
        voll_k &= ~voll_f
        lagen.append((klar, voll_k, voll_f | voll_k))
    elemente, flicken = [], []
    for szene, voll, zu in lagen:
        elemente_, flicken_ = _lage(szene, voll, zu, voll_f | (voll_k if klar.teile else False), lo, kontrast, saat, unten)
        elemente += elemente_
        flicken += flicken_
    tex, orte = _packen(flicken)
    w, h = tex.size
    aus = []
    for (a, b, seiten) in elemente:
        faces = {}
        for seite, nr in seiten.items():
            x, y, fw, fh = orte[nr]
            faces[seite] = {"uv": [round(x * 16 / w, 4), round(y * 16 / h, 4), round((x + fw) * 16 / w, 4), round((y + fh) * 16 / h, 4)], "texture": "#t"}
        aus.append({"from": a, "to": b, "faces": faces})
    return Modell(aus, tex, tuple(int(v) for v in n))


def _lage(sz: Szene, voll: V, zu: V, alles: V, lo: V, kontrast: float, saat: int, unten: bool):
    """Quader und Farbflicken für einen Satz Teile. {@code zu}: Was dort liegt, verdeckt die Flächen."""
    pad = np.pad(zu, 1)
    kern = pad[1:-1, 1:-1, 1:-1]
    offen, innen = {}, {}
    for seite, (achse, r) in SEITEN.items():
        nb = np.roll(pad, -r, axis=achse)[1:-1, 1:-1, 1:-1]
        offen[seite] = voll & ~nb
        innen[seite] = kern & nb
    # Farben aller offenen Würfelflächen
    farbe = {}
    ao_feld = _freiraum(alles)
    for seite, (achse, r) in SEITEN.items():
        idx = np.argwhere(offen[seite])
        bild = np.zeros(voll.shape + (4,), np.uint8)
        if len(idx):
            nf = np.zeros(3, np.float32)
            nf[achse] = r
            p = lo + (idx + 0.5) * FEIN
            p = p.astype(np.float32)
            aussen = p + nf * FEIN * 0.5
            _, teil = sz.naechstes(p + nf * FEIN * 0.22)
            nn = sz.normale(p + nf * FEIN * 0.3, 0.3)
            nn = nn * 0.75 + nf * 0.45
            nn /= np.maximum(np.linalg.norm(nn, axis=-1, keepdims=True), 1e-6)
            wahl, um, gl = sz.stufen(teil, aussen, nn)
            eigen = np.array([s.eigen for s in sz.stoffe], np.float32)[wahl]
            ao = ao_feld[seite][idx[:, 0], idx[:, 1], idx[:, 2]]
            lam = nn @ LICHT
            hell = (lam - 0.55) * 2.5 * kontrast + (ao - 0.86) * 5.0 * kontrast
            glanz = np.where(gl > 0, np.clip((lam - (0.985 - 0.045 * gl)) / 0.02, 0, 1) * gl * 2.6 * (ao > 0.8), 0.0)
            stufe = np.clip(np.rint(GRUND + um + hell * (1 - eigen) + glanz), 1, STUFEN - 1).astype(int)
            f = farben(sz.stoffe)
            al = np.array([s.alpha for s in sz.stoffe])[wahl]
            # Glas: fast klar, nur wo es glänzt und an den Rändern kräftiger
            klar = al < 255
            al = np.where(klar, np.where(stufe >= 9, 150, np.where(np.abs(nn[:, 1]) > 0.72, 84, 52)), al)
            stufe = np.where(klar, np.maximum(stufe, 7), stufe)
            bild[idx[:, 0], idx[:, 1], idx[:, 2], :3] = f[wahl, stufe]
            bild[idx[:, 0], idx[:, 1], idx[:, 2], 3] = al
        farbe[seite] = bild
    elemente, flicken = [], []
    for seite, (achse, r) in SEITEN.items():
        if seite == "down" and not unten:
            continue
        for c in range(voll.shape[achse]):
            sicht = np.take(offen[seite], c, axis=achse)
            if not sicht.any():
                continue
            darf = sicht | np.take(innen[seite], c, axis=achse)
            fl = np.take(farbe[seite], c, axis=achse)
            ebene = float(lo[achse] + (c + (1 if r > 0 else 0)) * FEIN)
            for a0, b0, a1, b1 in _rechtecke(sicht.astype(np.int32), darf.astype(np.int32), saat):
                a, b = [0.0, 0.0, 0.0], [0.0, 0.0, 0.0]
                quer = [i for i in range(3) if i != achse]
                a[achse] = b[achse] = ebene
                a[quer[0]], b[quer[0]] = float(lo[quer[0]] + a0 * FEIN), float(lo[quer[0]] + a1 * FEIN)
                a[quer[1]], b[quer[1]] = float(lo[quer[1]] + b0 * FEIN), float(lo[quer[1]] + b1 * FEIN)
                st = fl[a0:a1, b0:b1]
                if achse == 0:                                   # [y, z]
                    st = st[::-1] if seite == "west" else st[::-1, ::-1]
                elif achse == 1:                                 # [x, z] -> [z, x]
                    st = st.transpose(1, 0, 2)
                    st = st if seite == "up" else st[::-1]
                else:                                            # [x, y] -> [y, x]
                    st = st.transpose(1, 0, 2)
                    st = st[::-1] if seite == "south" else st[::-1, ::-1]
                elemente.append(([round(v, 3) for v in a], [round(v, 3) for v in b], {seite: len(flicken)}))
                flicken.append(_fuellen(st))
    return _versetzt(elemente, flicken)


def _versetzt(elemente, flicken):
    global _NR
    basis = _NR
    _NR += len(flicken)
    return [(a, b, {s: k + basis for s, k in seiten.items()}) for a, b, seiten in elemente], [(k + basis, f) for k, f in enumerate(flicken)]


_NR = 0


def _fuellen(st: V) -> V:
    """Verdeckte Stellen eines Flickens bekommen die mittlere Farbe der sichtbaren (sonst schimmerten sie aus der Ferne durch)."""
    st = st.copy()
    leer = st[..., 3] == 0
    if leer.any():
        st[leer] = np.rint(st[~leer].reshape(-1, 4).mean(axis=0)).astype(np.uint8)
    return st


def _freiraum(voll: V) -> dict:
    """Wie frei jede Würfelfläche liegt (1 offen, 0 eingeklemmt): Anteil leerer Würfel in einer Halbkugel davor."""
    w = 4
    pad = np.pad(voll, w).astype(np.float32)
    aus = {}
    for seite, (achse, r) in SEITEN.items():
        summe, gew = np.zeros(voll.shape, np.float32), 0.0
        for i in range(-w, w + 1):
            for j in range(-w, w + 1):
                for k in range(1, w + 1):
                    d2 = i * i + j * j + k * k
                    if d2 > w * w + 1:
                        continue
                    v = [0, 0, 0]
                    v[achse] = k * r
                    v[(achse + 1) % 3], v[(achse + 2) % 3] = i, j
                    g = k / d2
                    summe += g * pad[w + v[0]:w + v[0] + voll.shape[0], w + v[1]:w + v[1] + voll.shape[1], w + v[2]:w + v[2] + voll.shape[2]]
                    gew += g
        aus[seite] = 1.0 - summe / gew
    return aus


def _packen(flicken) -> tuple[Image.Image, dict]:
    """Legt alle Flicken in eine möglichst kleine Textur (Kanten durch 16 teilbar)."""
    gleich, orte, zu = {}, {}, {}
    for nr, f in flicken:
        k = (f.shape, f.tobytes())
        if k in gleich:
            zu[nr] = gleich[k]
        else:
            gleich[k] = nr
    einzeln = [(nr, f) for nr, f in flicken if nr not in zu]
    einzeln.sort(key=lambda e: (-e[1].shape[0], -e[1].shape[1]))
    flaeche = sum(f.shape[0] * f.shape[1] for _, f in einzeln)
    for b, h in ((16, 16), (32, 16), (32, 32), (48, 32), (48, 48), (64, 48), (64, 64), (80, 64), (80, 80), (96, 80), (96, 96), (112, 96), (112, 112), (128, 112), (128, 128), (160, 128), (160, 160), (192, 160), (192, 192), (224, 192), (224, 224), (256, 224), (256, 256), (288, 256), (288, 288), (320, 320)):
        if b * h < flaeche:
            continue
        o = _regale(einzeln, b, h)
        if o is not None:
            bild = np.zeros((h, b, 4), np.uint8)
            for nr, f in einzeln:
                x, y = o[nr]
                bild[y:y + f.shape[0], x:x + f.shape[1]] = f
                orte[nr] = (x, y, f.shape[1], f.shape[0])
            for nr, wo in zu.items():
                orte[nr] = orte[wo]
            return Image.fromarray(bild, "RGBA"), orte
    raise ValueError(f"zu viel Fläche: {flaeche}")


def _regale(einzeln, b: int, h: int):
    """Einfaches Packen von links oben: jeder Flicken an die tiefste passende Stelle der Oberkante (Skyline)."""
    kante = np.zeros(b, int)
    o = {}
    for nr, f in einzeln:
        fh, fw = f.shape[:2]
        best = None
        for x in range(0, b - fw + 1):
            y = int(kante[x:x + fw].max())
            if y + fh <= h and (best is None or y < best[1]):
                best = (x, y)
        if best is None:
            return None
        o[nr] = best
        kante[best[0]:best[0] + fw] = best[1] + fh
    return o


def schreibe(m: Modell, json_pfad, png_pfad, textur: str, eltern: str | None = None, extra: dict | None = None) -> None:
    json_pfad.parent.mkdir(parents=True, exist_ok=True)
    png_pfad.parent.mkdir(parents=True, exist_ok=True)
    json_pfad.write_text(json.dumps(m.json(textur, eltern, extra), separators=(",", ":")), encoding="utf8")
    m.textur.save(png_pfad, optimize=True)
