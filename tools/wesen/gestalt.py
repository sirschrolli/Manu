"""
Wesen aus Formen (2.0, Teil 6 und 7: Kriecher, Spinnen, Echsen). Ein Wesen besteht aus Knochen; an jedem hängt ein Körper aus Kugeln, Kapseln, Platten … (die Formen der
Küche, tools/kueche/form.py und szene.py). Daraus werden kleine Würfel (ein halber Bildpunkt, 1/32 Block), diese werden zu möglichst wenigen Vierecken zusammengefasst,
und jede sichtbare Würfelfläche bekommt ihre eigene Farbe: weiches Licht, Schatten in den Ritzen, Glanz. Was von selbst leuchtet, kommt zusätzlich in ein zweites Bild.

Maße in Bildpunkten (16 = 1 Block): x zur linken Seite des Wesens (rechts im Bild, wenn es einen ansieht), y nach oben, z nach vorn; die Füße stehen auf y = 0.
"""
from __future__ import annotations

import math
import sys
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "kueche"))
import form  # noqa: E402
from form import V, _v  # noqa: E402
from szene import GRUND, STUFEN, Szene, Teil, farben  # noqa: E402
from scipy.ndimage import binary_dilation  # noqa: E402
from voxel import _nachbarn, _rechtecke  # noqa: E402

LICHT = _v((0.0, 0.93, 0.36))
LICHT = LICHT / np.linalg.norm(LICHT)
SEITEN = (("west", 0, -1), ("east", 0, 1), ("down", 1, -1), ("up", 1, 1), ("north", 2, -1), ("south", 2, 1))


@dataclass
class Knochen:
    name: str
    eltern: str | None
    um: V                                           # Drehpunkt, in den Maßen des ganzen Wesens
    szene: Szene
    schwingt: tuple | None = None                   # (Steife, Dämpfung, Gewicht): hängt lose und schwingt nach


@dataclass
class Flosse:
    """Ein dünnes Blatt quer zu einer Achse, dessen Bild Löcher haben darf: {@code bild} [a, b, RGBA], a und b sind die beiden anderen Achsen."""
    knochen: str
    achse: int
    ebene: float
    a0: float
    b0: float
    fein: float                                     # so groß ist ein Bildpunkt darauf
    bild: np.ndarray
    bis: float = 1.0                                # nur, solange die Würfel nicht gröber sind als das


class Wesen:
    def __init__(self, name: str, **info):
        self.name, self.knochen, self.info = name, {}, info

    def k(self, name: str, eltern: str | None = None, um=(0, 0, 0), schwingt=None) -> Szene:
        """Ein neuer Knochen; zurück kommt seine Szene, in die man Formen legt."""
        assert name not in self.knochen and (eltern is None or eltern in self.knochen), (name, eltern)
        b = Knochen(name, eltern, _v(um), Szene(), schwingt)
        self.knochen[name] = b
        return b.szene

    def reihe(self) -> list[str]:
        return list(self.knochen)


@dataclass
class Netz:
    """Die Vierecke eines Wesens: {@code flaechen}: (Knochen, Seite, Ebene, a0, b0, a1, b1, u0, v0, u1, v1) – a, b sind die beiden anderen Achsen."""
    wesen: Wesen
    fein: float
    flaechen: np.ndarray
    textur: Image.Image
    leuchten: Image.Image


def _kasten(sz: Szene, weit: float) -> tuple[V, V] | None:
    """Der Kasten, in dem etwas ist: erst grob, dann genau."""
    if not sz.teile:
        return None
    s = 1.0
    ax = az = np.arange(-weit, weit + 0.01, s, dtype=np.float32)
    ay = np.arange(-6, weit * 1.8 + 0.01, s, dtype=np.float32)
    if getattr(sz, "raum_hinweis", None) is not None:                               # wo es liegt, ist schon bekannt (lange Beine)
        ax, ay, az = (np.arange(math.floor(a), math.ceil(b) + 0.01, s, dtype=np.float32) for a, b in zip(*sz.raum_hinweis))
    g = np.stack(np.meshgrid(ax, ay, az, indexing="ij"), axis=-1)
    d = np.full(g.shape[:-1], 1e6, np.float32)
    flach = g.reshape(-1, 3)
    for t in sz.teile:
        d = np.minimum(d, t.form(flach).reshape(d.shape))
    idx = np.argwhere(d < s * 0.95)
    if not len(idx):
        return None
    lo, hi = idx.min(axis=0), idx.max(axis=0)
    return np.array([ax[lo[0]], ay[lo[1]], az[lo[2]]]) - s, np.array([ax[hi[0]], ay[hi[1]], az[hi[2]]]) + s


def _glatt(v: V) -> V:
    v = v | (_nachbarn(v) >= 5)
    v = v & (_nachbarn(v) >= 1)
    return v | (_nachbarn(v) >= 5)


def _frei(voll: V, w: int) -> list[V]:
    """Wie frei jede Würfelfläche liegt (1 offen, 0 eingeklemmt)."""
    pad = np.pad(voll, w).astype(np.float32)
    aus = []
    for _, achse, r in SEITEN:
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
        aus.append(1.0 - summe / gew)
    return aus


def netz(w: Wesen, fein: float = 0.5, dick: float = 0.07, kontrast: float = 1.0, saat: int = 1, tiefe: float = 5.0, ohne_puppe: bool = False) -> Netz:
    weit = w.info.get("weit", 24)
    raeume = {n: _kasten(b.szene, weit) for n, b in w.knochen.items()}
    da = [r for r in raeume.values() if r is not None]
    lo = np.floor(np.min([a for a, _ in da], axis=0) / fein) * fein
    hi = np.max([b for _, b in da], axis=0)
    hohl = w.info.get("hohl")
    spiegel = w.info.get("spiegel", {})                                               # Knochen, die nur das Spiegelbild eines anderen sind (rechte Beine, rechter Flügel)
    if spiegel:
        lo[0] = -math.ceil(max(abs(lo[0]), abs(hi[0])) / fein) * fein
        hi[0] = -lo[0] - fein                                                         # (genau symmetrisch: Feld i liegt Feld n − 1 − i gegenüber)
    n = np.ceil((hi - lo) / fein).astype(int) + 1
    alles = np.zeros(tuple(n), bool)
    fuer_sich = {*w.info.get("verborgen", ()), *w.info.get("einzeln", ())}
    feiner = w.info.get("feiner", {}) if fein <= w.info.get("fein", 0.5) else {}       # Knochen, die von Nahem in kleineren Würfeln gebaut sind (Gesichter)
    voll, blicke = {}, {}
    for name, b in w.knochen.items():
        if raeume[name] is None:
            continue
        a = np.floor((raeume[name][0] - lo) / fein).astype(int).clip(0)
        e = np.minimum(np.ceil((raeume[name][1] - lo) / fein).astype(int) + 1, n)
        m = feiner.get(name, 1)
        g = np.stack(np.meshgrid(*[lo[i] + (np.arange(a[i] * m, e[i] * m, dtype=np.float32) + 0.5) * fein / m for i in range(3)], indexing="ij"), axis=-1)
        d = b.szene.abstand(g.reshape(-1, 3).astype(np.float32)).reshape(g.shape[:-1])
        blick = fein > 0.75 * w.info.get("fein", 0.5) * 2 and name in ("augen", "licht")
        v = _glatt(d < (0.34 if blick else dick * fein / m * 2))                   # aus der Ferne: die Augen größer
        voll[name] = (a * m, e * m, v)
        blicke[name] = blick
        if name not in fuer_sich:
            grob = v if m == 1 else v.reshape(e[0] - a[0], m, e[1] - a[1], m, e[2] - a[2], m).mean((1, 3, 5)) > 0.35
            alles[a[0]:e[0], a[1]:e[1], a[2]:e[2]] |= grob
            if name in spiegel.values():
                alles[n[0] - e[0]:n[0] - a[0], a[1]:e[1], a[2]:e[2]] |= grob[::-1]
    ww = max(2, int(round(2.0 / fein)))
    frei = _frei(alles, ww)
    hoch = max(1e-6, float(hi[1]))
    flaechen, flicken = [], []
    grund = fein
    for nr, name in enumerate(w.reihe()):
        if name not in voll:
            continue
        a, e, v = voll[name]
        sz = w.knochen[name].szene
        m = feiner.get(name, 1)
        fein = grund / m
        allein = _frei(v, ww) if name in fuer_sich or m > 1 else None               # verborgene Teile werfen auf die anderen keinen Schatten – und umgekehrt
        pad = np.pad(v, 1)
        for s, (seite, achse, r) in enumerate(SEITEN):
            nb = np.roll(pad, -r, axis=achse)[1:-1, 1:-1, 1:-1]
            offen, innen = v & ~nb, v & nb
            idx = np.argwhere(offen)
            if not len(idx):
                continue
            bild = np.zeros(v.shape + (4,), np.uint8)
            glut = np.zeros(v.shape + (4,), np.uint8)
            nf = np.zeros(3, np.float32)
            nf[achse] = r
            p = (lo + (a + idx + 0.5) * fein).astype(np.float32)
            aussen = p + nf * fein * 0.5
            _, teil = sz.naechstes(p + nf * fein * 0.22)
            if ohne_puppe and getattr(sz, "puppe", None):                           # die Gliederpuppe trägt nur die Einzelheiten: Ihre Haut kommt erst im Spiel dazu
                bleibt = ~np.isin(teil, sorted(sz.puppe))
                weg = idx[~bleibt]
                offen[weg[:, 0], weg[:, 1], weg[:, 2]] = False
                idx, teil, p, aussen = idx[bleibt], teil[bleibt], p[bleibt], aussen[bleibt]
                if not len(idx):
                    continue
            leib = w.info.get("leib", {}).get(name)                                 # was darunter liegt (Rüstung über einem Leib): Flächen, die darin stecken, sieht niemand
            if leib is not None:
                bleibt = leib(aussen) > 0.0
                weg = idx[~bleibt]
                offen[weg[:, 0], weg[:, 1], weg[:, 2]] = False
                idx, teil, p, aussen = idx[bleibt], teil[bleibt], p[bleibt], aussen[bleibt]
                if not len(idx):
                    continue
            nn = sz.normale(p + nf * fein * 0.3, 0.3)
            nn = nn * 0.78 + nf * 0.42
            nn /= np.maximum(np.linalg.norm(nn, axis=-1, keepdims=True), 1e-6)
            wahl, um, gl = sz.stufen(teil, aussen, nn)
            eigen = np.array([q.eigen for q in sz.stoffe], np.float32)[wahl]
            i = a + idx
            ao = frei[s][i[:, 0], i[:, 1], i[:, 2]] if allein is None else allein[s][idx[:, 0], idx[:, 1], idx[:, 2]]
            if m > 1 and name not in fuer_sich:
                ao = np.minimum(ao, 0.25 + 0.75 * frei[s][i[:, 0] // m, i[:, 1] // m, i[:, 2] // m])
            lam = nn @ LICHT
            hell = (lam - 0.42) * 2.3 * kontrast + (ao - 0.84) * tiefe * kontrast + (p[:, 1] / hoch - 0.5) * 0.9
            glanz = np.where(gl > 0, np.clip((lam - (0.97 - 0.05 * gl)) / 0.03, 0, 1) * gl * 2.4 * (ao > 0.75), 0.0)
            stufe = np.clip(np.rint(GRUND + um + hell * (1 - eigen) + glanz), 0, STUFEN - 1).astype(int)
            f = farben(sz.stoffe)
            bild[idx[:, 0], idx[:, 1], idx[:, 2], :3] = f[wahl, stufe]
            bild[idx[:, 0], idx[:, 1], idx[:, 2], 3] = 255
            schein = np.array([q.schein or (0, 0, 0, 0) for q in sz.stoffe], np.float32)[wahl]     # leuchtet im Dunkeln in einer eigenen Farbe (Augen, die Licht zurückwerfen)
            glut[idx[:, 0], idx[:, 1], idx[:, 2], :3] = np.where(schein[:, 3:] > 0, schein[:, :3], f[wahl, stufe])
            glut[idx[:, 0], idx[:, 1], idx[:, 2], 3] = np.clip(np.where(schein[:, 3] > 0, schein[:, 3], eigen) * 255, 0, 255).astype(np.uint8)
            for c in range(v.shape[achse]):
                sicht = np.take(offen, c, axis=achse)
                if not sicht.any():
                    continue
                darf = sicht | np.take(innen, c, axis=achse)
                if hohl:                                                            # große, runde Leiber: ein Rechteck deckt nur den Rand ab, nicht das ganze Innere (sonst wird das Bild zu groß)
                    darf &= binary_dilation(sicht, np.ones((2 * hohl + 1, 2 * hohl + 1), bool))
                fl, gt = np.take(bild, c, axis=achse), np.take(glut, c, axis=achse)
                quer = [q for q in range(3) if q != achse]
                ebene = float(lo[achse] + (a[achse] + c + (1 if r > 0 else 0)) * fein)
                oa, ob = lo[quer[0]] + a[quer[0]] * fein, lo[quer[1]] + a[quer[1]] * fein
                for a0, b0, a1, b1 in _rechtecke(sicht.astype(np.int32), darf.astype(np.int32), saat):
                    st, gs = fl[a0:a1, b0:b1].copy(), gt[a0:a1, b0:b1].copy()
                    leer = st[..., 3] == 0
                    if leer.any():
                        st[leer] = np.rint(st[~leer].reshape(-1, 4).mean(axis=0)).astype(np.uint8)
                        gs[leer] = 0
                    gs[gs[..., 3] == 0] = 0
                    vz = 0.9 * fein if blicke[name] else 0.0                       # … und ein wenig weiter vorn, damit keine Höhlenkante sie verdeckt
                    za, zb = (vz if quer[0] == 2 else 0.0), (vz if quer[1] == 2 else 0.0)
                    flaechen.append([nr, s, ebene + (vz if achse == 2 else 0.0), oa + a0 * fein + za, ob + b0 * fein + zb, oa + a1 * fein + za, ob + b1 * fein + zb])
                    flicken.append((st, gs))
    fein = grund
    # Spiegelbilder: dieselben Flicken, nur andersherum aufgelegt (a0 > a1 heißt: das Bild läuft rückwärts)
    if spiegel:
        nummer = {name: i for i, name in enumerate(w.reihe())}
        von = {nummer[a]: nummer[b] for b, a in spiegel.items()}
        for i in range(len(flaechen)):
            f = flaechen[i]
            if f[0] in von:
                s = f[1]
                g = [von[f[0]], {0: 1, 1: 0}.get(s, s), -f[2] if s < 2 else f[2], *f[3:]]
                if s >= 2:
                    g[3], g[5] = -f[3], -f[5]
                flaechen.append(g)
                flicken.append(flicken[i])
    # Flossen: dünne Blätter mit Löchern (Haare, Flügel), von beiden Seiten zu sehen
    for fo in w.info.get("flossen", ()):
        if fein > fo.bis:
            continue
        na, nb = fo.bild.shape[:2]
        for s, (_, achse, r) in enumerate(SEITEN):
            if achse == fo.achse:
                flaechen.append([w.reihe().index(fo.knochen), s, fo.ebene + r * 0.01, fo.a0, fo.b0, fo.a0 + na * fo.fein, fo.b0 + nb * fo.fein])
                flicken.append((fo.bild, np.zeros((na, nb, 4), np.uint8)))
    tex, glow, orte = _packen(flicken)
    fl = np.array([f + list(orte[i]) for i, f in enumerate(flaechen)], np.float32)
    return Netz(w, fein, fl, tex, glow)


def _packen(flicken) -> tuple[Image.Image, Image.Image, list]:
    """Alle Flicken in eine möglichst kleine Textur; gleiche Flicken teilen sich den Platz."""
    gleich, zu, einzeln = {}, {}, []
    for i, (st, gs) in enumerate(flicken):
        k = (st.shape, st.tobytes(), gs.tobytes())
        if k in gleich:
            zu[i] = gleich[k]
        else:
            gleich[k] = i
            einzeln.append(i)
    einzeln.sort(key=lambda i: (-flicken[i][0].shape[0], -flicken[i][0].shape[1]))
    flaeche = sum(flicken[i][0].shape[0] * flicken[i][0].shape[1] for i in einzeln)
    breit = max(flicken[i][0].shape[1] for i in einzeln)
    for b, h in ((64, 64), (128, 64), (128, 128), (256, 128), (256, 256), (512, 256), (512, 512), (1024, 512), (1024, 1024)):
        if b * h < flaeche or b < breit:
            continue
        kante, o, passt = np.zeros(b, int), {}, True
        for i in einzeln:
            fh, fw = flicken[i][0].shape[:2]
            if fw == 1:
                hoehen = kante
            else:
                hoehen = np.max(np.lib.stride_tricks.sliding_window_view(kante, fw), axis=1)
            x = int(np.argmin(hoehen))
            y = int(hoehen[x])
            if y + fh > h:
                passt = False
                break
            o[i] = (x, y)
            kante[x:x + fw] = y + fh
        if not passt:
            continue
        bild, glut = np.zeros((h, b, 4), np.uint8), np.zeros((h, b, 4), np.uint8)
        for i in einzeln:
            (x, y), (st, gs) = o[i], flicken[i]
            fh, fw = st.shape[:2]
            bild[y:y + fh, x:x + fw] = st
            glut[y:y + fh, x:x + fw, :3] = gs[..., :3] * (gs[..., 3:] > 0)
            glut[y:y + fh, x:x + fw, 3] = gs[..., 3]
        orte = []
        for i in range(len(flicken)):
            x, y = o[zu.get(i, i)]
            fh, fw = flicken[i][0].shape[:2]
            orte.append((x, y, x + fw, y + fh))
        return Image.fromarray(bild, "RGBA"), Image.fromarray(glut, "RGBA"), orte
    raise ValueError(f"zu viel Fläche: {flaeche}")


def ecken(f: np.ndarray) -> tuple[np.ndarray, np.ndarray]:
    """Je Viereck die vier Ecken (Ort) und ihre Stelle im Bild. Ein Flicken liegt als [a, b] im Bild: a nach unten, b nach rechts."""
    n = len(f)
    pos, uv = np.zeros((n, 4, 3), np.float32), np.zeros((n, 4, 2), np.float32)
    achse = np.array([a for _, a, _ in SEITEN])[f[:, 1].astype(int)]
    q0 = np.where(achse == 0, 1, 0)
    q1 = np.where(achse == 2, 1, 2)
    i = np.arange(n)
    for e, (a, b, u, v) in enumerate(((3, 4, 7, 8), (3, 6, 9, 8), (5, 6, 9, 10), (5, 4, 7, 10))):
        pos[i, e, achse] = f[:, 2]
        pos[i, e, q0] = f[:, a]
        pos[i, e, q1] = f[:, b]
        uv[:, e, 0], uv[:, e, 1] = f[:, u], f[:, v]
    return pos, uv


def normalen(f: np.ndarray) -> np.ndarray:
    aus = np.zeros((len(f), 3), np.float32)
    s = f[:, 1].astype(int)
    aus[np.arange(len(f)), np.array([a for _, a, _ in SEITEN])[s]] = np.array([r for _, _, r in SEITEN])[s]
    return aus
