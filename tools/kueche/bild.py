"""
Das feine Bild fürs Inventar (32 × 32): Die Szene wird schräg von vorn angesehen, jeder Bildpunkt bekommt genau einen Stoff und eine Stufe seiner Farbleiter –
klare Flächen wie von Hand gezeichnet, kein Verwischen –, dazu ein dunkler Umriss in der Farbe dessen, was daran grenzt.
"""
from __future__ import annotations

import math

import numpy as np
from PIL import Image

from form import V, _v
from szene import GRUND, STUFEN, Szene, farben

LICHT = _v((-0.50, 0.80, 0.42))
LICHT = LICHT / np.linalg.norm(LICHT)


def _kamera(neigung: float, drehung: float) -> tuple[V, V, V]:
    a, b = math.radians(neigung), math.radians(drehung)
    vor = _v((-math.sin(b) * math.cos(a), -math.sin(a), -math.cos(b) * math.cos(a)))
    rechts = _v((math.cos(b), 0.0, -math.sin(b)))
    hoch = np.cross(rechts, vor)
    return vor, rechts, hoch


def _strahl(sz: Szene, o: V, vor: V, weit: float) -> tuple[V, V, V]:
    """Läuft alle Sehstrahlen entlang, bis sie auf etwas treffen."""
    p = o.copy()
    t = np.zeros(len(p), np.float32)
    aktiv, treffer = np.arange(len(p)), np.zeros(len(p), bool)
    for _ in range(110):
        d = sz.abstand(p[aktiv])
        hit = d < 0.02
        treffer[aktiv[hit]] = True
        weiter = ~hit & (t[aktiv] < weit)
        aktiv, d = aktiv[weiter], d[weiter]
        if not len(aktiv):
            break
        s = np.maximum(d * 0.72, 0.02)
        t[aktiv] += s
        p[aktiv] += s[:, None] * vor
    return p, t, treffer


def _glas(bild: V, an: V, alles: Szene, klar: list, o: V, vor: V, weit: float, groesse: int, fein: int, tiefe: V, licht: V) -> V:
    """Legt Glas über das fertige Bild: am Rand kräftig, in der Mitte fast durchsichtig, dazu ein Glanzlicht. Gibt zurück, wo jetzt etwas ist."""
    g = Szene(klar)
    p, t, treffer = _strahl(g, o, vor, weit)
    idx = np.flatnonzero(treffer)
    q = p[idx]
    _, teil = g.naechstes(q)
    n = g.normale(q)
    kante = 1.0 - np.abs(n @ vor)
    h = licht - vor
    h = h / np.linalg.norm(h)
    glanz = np.clip((np.clip(n @ h, 0, 1) - 0.955) / 0.03, 0, 1)
    N, k = groesse * groesse, len(klar)
    zelle = (idx // (groesse * fein) // fein) * groesse + (idx % (groesse * fein)) // fein
    voll = np.bincount(zelle, minlength=N) / (fein * fein)
    cnt = np.maximum(np.bincount(zelle, minlength=N), 1)
    def mittel(w):
        return (np.bincount(zelle, weights=w, minlength=N) / cnt).reshape(groesse, groesse)
    ka, gl, ti = mittel(kante), mittel(glanz), mittel(t[idx])
    wer = np.bincount(zelle * k + teil, minlength=N * k).reshape(N, k).argmax(axis=1).reshape(groesse, groesse)
    da = (voll >= 0.42).reshape(groesse, groesse)
    for y, x in np.argwhere(da):
        s = klar[wer[y, x]].stoff
        farbe = np.array(s.leiter[8][:3], np.float32) if ka[y, x] < 0.72 else np.array(s.leiter[4][:3], np.float32)
        staerke = 0.86 if gl[y, x] > 0.45 else 0.62 if ka[y, x] > 0.72 else 0.24 + 0.35 * ka[y, x] ** 2
        if gl[y, x] > 0.45:
            farbe = np.array(s.leiter[-1][:3], np.float32)
        if an[y, x] and tiefe[y, x] < ti[y, x]:
            continue
        if an[y, x]:
            bild[y, x, :3] = np.rint(bild[y, x, :3] * (1 - staerke) + farbe * staerke)
        else:
            bild[y, x, :3], bild[y, x, 3] = farbe, int(round(255 * min(1.0, staerke + 0.12)))
    return da


def zeichne(sz: Szene, groesse: int = 32, neigung: float = 36.0, drehung: float = 0.0, fein: int = 5, rand: int = 1, umriss: bool = True, fuellen: float = 1.0,
            licht: V = LICHT, kontrast: float = 1.0) -> Image.Image:
    vor, rechts, hoch = _kamera(neigung, drehung)
    klar = [t for t in sz.teile if t.stoff.alpha < 255]
    alles, sz = sz, Szene([t for t in sz.teile if t.stoff.alpha >= 255]) if klar else sz
    lo, hi = alles.raum()
    # der Ausschnitt: so groß, dass alles gerade hineinpasst
    g = np.stack(np.meshgrid(*[np.arange(lo[i], hi[i] + 0.3, 0.4) for i in range(3)], indexing="ij"), axis=-1).astype(np.float32).reshape(-1, 3)
    innen = g[alles.abstand(g) < 0.12]
    u, v = innen @ rechts, innen @ hoch
    mitte = ((u.min() + u.max()) / 2, (v.min() + v.max()) / 2)
    spanne = max(u.max() - u.min(), v.max() - v.min()) + 0.35
    frei = groesse - 2 * rand
    je = spanne / (frei * fuellen)                                      # Einheiten je Bildpunkt
    n = groesse * fein
    a = (np.arange(n, dtype=np.float32) + 0.5) / fein - groesse / 2
    X, Y = np.meshgrid(a * je + mitte[0], -a * je + mitte[1])
    tief = float((innen @ vor).min()) - 2.0
    weit = float((innen @ vor).max()) - tief + 2.0
    o = X[..., None] * rechts + Y[..., None] * hoch + vor * tief
    p, t, treffer = _strahl(sz, o.reshape(-1, 3), vor, weit)
    idx = np.flatnonzero(treffer)
    q = p[idx]
    _, teil = sz.naechstes(q)
    nn = sz.normale(q)
    wahl, um, gl = sz.stufen(teil, q, nn)
    eigen = np.array([s.eigen for s in sz.stoffe], np.float32)[wahl]
    ao = sz.verdeckt(q, nn)
    sch = sz.schatten(q + nn * 0.08, licht)
    lam = np.clip(nn @ licht, -0.2, 1.0)
    h = licht - vor
    h = h / np.linalg.norm(h)
    glz = np.clip(nn @ h, 0.0, 1.0)
    hell = (lam * (0.40 + 0.60 * sch) - 0.70) * 5.2 * kontrast + (ao - 0.90) * 4.6
    stufe = GRUND + um + hell * (1.0 - eigen)
    stufe = stufe + np.where(gl > 0, np.clip((glz - (0.965 - 0.05 * gl)) / 0.035, 0.0, 1.0) * gl * 5.0 * sch, 0.0)
    # auf Bildpunkte bringen
    N = groesse * groesse
    zelle = (idx // n // fein) * groesse + (idx % n) // fein
    voll = np.bincount(zelle, minlength=N) / (fein * fein)
    wichtig = np.array([x.wichtig for x in sz.teile], np.float32)[teil]
    k = len(sz.stoffe)
    stimmen = np.bincount(zelle * k + wahl, weights=wichtig, minlength=N * k).reshape(N, k)
    sieger = stimmen.argmax(axis=1)
    passt = wahl == sieger[zelle]
    cnt = np.maximum(np.bincount(zelle[passt], minlength=N), 1)
    mittel = np.bincount(zelle[passt], weights=stufe[passt], minlength=N) / cnt
    tiefe = np.bincount(zelle[passt], weights=t[idx][passt], minlength=N) / cnt
    kont = np.bincount(zelle[passt], weights=np.array([x.kontur for x in sz.teile], np.float32)[teil][passt], minlength=N) / cnt > 0.5
    an = (voll >= 0.42).reshape(groesse, groesse)
    st_ = mittel.reshape(groesse, groesse)
    ti = np.where(an, tiefe.reshape(groesse, groesse), 1e6)
    si = sieger.reshape(groesse, groesse)
    kn = kont.reshape(groesse, groesse)
    # Kanten innen: Was hinter einer Kante liegt, wird dort dunkler
    dunkel = np.zeros_like(st_)
    for dy, dx, w in ((0, 1, 1.0), (0, -1, 0.8), (1, 0, 0.7), (-1, 0, 1.0)):
        nb_t, nb_s, nb_a, nb_k = (np.roll(np.roll(z, dy, 0), dx, 1) for z in (ti, si, an, kn))
        kante = an & nb_a & nb_k & (ti - nb_t > max(0.9, je * 1.6))
        dunkel = np.maximum(dunkel, np.where(kante, 1.6 * w, 0.0))
    stufen = np.clip(np.rint(st_ - dunkel), 1, STUFEN - 1).astype(int)
    f = farben(sz.stoffe)
    al = np.array([s.alpha for s in sz.stoffe])
    bild = np.zeros((groesse, groesse, 4), np.uint8)
    ys, xs = np.nonzero(an)
    bild[ys, xs, :3] = f[si[ys, xs], stufen[ys, xs]]
    bild[ys, xs, 3] = al[si[ys, xs]]
    if klar:
        da = _glas(bild, an, alles, klar, o.reshape(-1, 3), vor, weit, groesse, fein, ti, licht)
        gstoff = np.full((groesse, groesse), -1)
        gstoff[da & ~an] = 1
    if umriss:
        # ein Umriss außen herum, in der dunkelsten Stufe des Nachbarn; oben links, wo das Licht herkommt, etwas heller
        for y in range(groesse):
            for x in range(groesse):
                if an[y, x] or klar and da[y, x]:
                    continue
                best = None
                for dy, dx, lo_ in ((-1, 0, 0), (0, -1, 0), (0, 1, 1), (1, 0, 1)):
                    yy, xx = y + dy, x + dx
                    if 0 <= yy < groesse and 0 <= xx < groesse and an[yy, xx]:
                        best = (si[yy, xx], lo_) if best is None or lo_ > best[1] else best
                if best is not None:
                    bild[y, x, :3] = f[best[0], best[1]]
                    bild[y, x, 3] = 255
                elif klar and any(0 <= y + dy < groesse and 0 <= x + dx < groesse and da[y + dy, x + dx] for dy, dx in ((-1, 0), (0, -1), (0, 1), (1, 0))):
                    bild[y, x, :3] = klar[0].stoff.leiter[1][:3]
                    bild[y, x, 3] = 235
    return Image.fromarray(bild, "RGBA")
