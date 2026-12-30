"""
malen.py – große Bilder aus denselben Formen wie die Speisen: die Bühnen der Minispiele und was darauf bewegt wird. Gemalt wird doppelt so fein wie das Fenster
(zwei Bildpunkte je Fensterpunkt), mit Licht, weichem Schatten und dunklen Kanten; ein Bild ohne Grund bleibt durchsichtig.
"""
from __future__ import annotations

import math

import numpy as np
from PIL import Image

from bild import LICHT, _kamera, _strahl
from form import V, _v
from szene import GRUND, STUFEN, Szene, farben


class Schnell(Szene):
    """
    Dieselbe Szene, für viele kleine Teile (ein Glutbett aus zweihundert Kohlen): Ein grobes Gitter merkt sich, welche Teile in der Nähe liegen; gerechnet wird nur mit
    denen, und fern von allem genügt der grobe Abstand.
    """

    def __init__(self, sz: Szene, lo, hi, fein: float = 0.5, k: int = 7):
        super().__init__(sz.teile, sz.gefaess)
        self.lo, self.fein, self.halb = _v(lo), fein, fein * 0.867
        self.n = np.maximum(np.ceil((_v(hi) - self.lo) / fein).astype(int), 1)
        self.hi = self.lo + self.n * fein
        g = np.stack(np.meshgrid(*[self.lo[i] + (np.arange(self.n[i]) + 0.5) * fein for i in range(3)], indexing="ij"), -1).astype(np.float32).reshape(-1, 3)
        k = min(k, len(sz.teile))
        d = np.full((len(g), k), 1e6, np.float32)
        w = np.full((len(g), k), -1, np.int32)
        for i, t in enumerate(sz.teile):
            e = np.concatenate([t.form(g[j:j + 400_000]) for j in range(0, len(g), 400_000)])
            m = np.flatnonzero(e < d[:, -1])
            if len(m):
                d[m, -1], w[m, -1] = e[m], i
                o = np.argsort(d[m], axis=1, kind="stable")
                d[m], w[m] = np.take_along_axis(d[m], o, 1), np.take_along_axis(w[m], o, 1)
        w[d > d[:, :1] + 2 * self.halb + 0.02] = -1
        self.d0, self.w = d[:, 0], w

    def _zelle(self, p: V):
        q = np.clip(p, self.lo, self.hi - 1e-3)
        c = np.minimum(((q - self.lo) / self.fein).astype(np.int64), self.n - 1)
        weg = np.linalg.norm(p - q, axis=-1)
        return c[..., 0] * self.n[1] * self.n[2] + c[..., 1] * self.n[2] + c[..., 2], weg

    def _nah(self, p: V):
        z, weg = self._zelle(p)
        grob = np.maximum(self.d0[z] - self.halb - weg, weg)
        nah = np.flatnonzero((self.d0[z] < self.halb * 3.0) & (weg < 0.5))
        d = grob
        wer = self.w[z, 0].copy()
        if len(nah):
            q, w = p[nah], self.w[z[nah]]
            best, bw = np.full(len(nah), 1e6, np.float32), np.zeros(len(nah), np.int32)
            reihe, spalte = np.nonzero(w >= 0)
            teil = w[reihe, spalte]
            o = np.argsort(teil, kind="stable")
            reihe, teil = reihe[o], teil[o]
            grenzen = np.flatnonzero(np.diff(teil)) + 1
            for r in np.split(np.arange(len(teil)), grenzen):
                if not len(r):
                    continue
                i, wo = teil[r[0]], reihe[r]
                e = self.teile[i].form(q[wo])
                m = e < best[wo]
                best[wo[m]], bw[wo[m]] = e[m], i
            d[nah], wer[nah] = best, bw
        return d, wer

    def abstand(self, p: V) -> V:
        f = p.reshape(-1, 3)
        return self._nah(f)[0].reshape(p.shape[:-1])

    def naechstes(self, p: V):
        f = p.reshape(-1, 3)
        d, w = self._nah(f)
        return d.reshape(p.shape[:-1]), w.reshape(p.shape[:-1])


def male(sz: Szene, breite: int, hoehe: int, je: float, mitte=(8.0, 0.0, 8.0), neigung: float = 60.0, drehung: float = 0.0, fein: int = 2, licht: V = LICHT, kontrast: float = 1.0,
         umriss: bool = True, kante: float = 1.0, vorn: float = 26.0, hinten: float = 60.0, weich: bool = True, schein=None, raum=None) -> Image.Image:
    """
    {@code je}: Einheiten (Sechzehntel eines Blocks) je Bildpunkt; {@code mitte}: der Ort, der in der Bildmitte liegt. {@code weich}: Farbstufen weich statt hart (für große
    Flächen schöner). {@code schein}: ((Ort, Farbe, Reichweite, Stärke), …) – Feuerschein, der auf alles fällt.
    {@code raum}: (kleinste, größte Ecke) des Kastens, in dem alles liegt – dann geht es bei vielen Teilen viel schneller.
    """
    vor, rechts, hoch = _kamera(neigung, drehung)
    m = _v(mitte)
    klar = [t for t in sz.teile if t.stoff.alpha < 255]
    alles = sz
    sz = Szene([t for t in sz.teile if t.stoff.alpha >= 255]) if klar else sz
    if raum is not None:
        sz = Schnell(sz, *raum)
    W, H = breite * fein, hoehe * fein
    a = ((np.arange(W, dtype=np.float32) + 0.5) / fein - breite / 2) * je
    b = -((np.arange(H, dtype=np.float32) + 0.5) / fein - hoehe / 2) * je
    X, Y = np.meshgrid(a, b)
    o = (m + X[..., None] * rechts + Y[..., None] * hoch - vor * vorn).astype(np.float32).reshape(-1, 3)
    weit = vorn + hinten
    teile = []
    N0 = 220_000
    for i in range(0, len(o), N0):
        teile.append(_strahl(sz, o[i:i + N0], vor, weit))
    p, t, treffer = (np.concatenate(x) for x in zip(*teile))
    idx = np.flatnonzero(treffer)
    n_px = breite * hoehe
    bild = np.zeros((n_px, 4), np.float32)
    f = farben_von = None
    if len(idx):
        q = p[idx]
        _, teil = sz.naechstes(q)
        nn = sz.normale(q)
        wahl, um, gl = sz.stufen(teil, q, nn)
        f = farben(sz.stoffe)
        eigen = np.array([s.eigen for s in sz.stoffe], np.float32)[wahl]
        ao = np.concatenate([sz.verdeckt(q[i:i + N0], nn[i:i + N0]) for i in range(0, len(q), N0)])
        sch = np.concatenate([sz.schatten(q[i:i + N0] + nn[i:i + N0] * 0.08, licht) for i in range(0, len(q), N0)])
        lam = np.clip(nn @ licht, -0.2, 1.0)
        h = licht - vor
        h = h / np.linalg.norm(h)
        glz = np.clip(nn @ h, 0.0, 1.0)
        hell = (lam * (0.40 + 0.60 * sch) - 0.70) * 5.2 * kontrast + (ao - 0.90) * 4.6
        stufe = GRUND + um + hell * (1.0 - eigen)
        stufe = stufe + np.where(gl > 0, np.clip((glz - (0.965 - 0.05 * gl)) / 0.035, 0.0, 1.0) * gl * 5.0 * sch, 0.0)
        # Kanten: was dicht hinter etwas anderem liegt, wird dunkler
        td = np.full(W * H, 1e6, np.float32)
        td[idx] = t[idx]
        td = td.reshape(H, W)
        dunkel = np.zeros((H, W), np.float32)
        kont = np.zeros(W * H, bool)
        kont[idx] = np.array([x.kontur for x in sz.teile])[teil]
        kont = kont.reshape(H, W)
        for dy, dx, w in ((0, 1, 1.0), (0, -1, 0.8), (1, 0, 0.7), (-1, 0, 1.0)):
            for s in range(1, fein + 1):
                nt, nk = np.roll(np.roll(td, dy * s, 0), dx * s, 1), np.roll(np.roll(kont, dy * s, 0), dx * s, 1)
                dunkel = np.maximum(dunkel, np.where(nk & (nt < 1e5) & (td - nt > max(0.7, je * 1.6)), 1.5 * w * kante, 0.0))
        stufe = np.clip(stufe - dunkel.reshape(-1)[idx], 0.0, STUFEN - 1.0)
        if weich:
            u = np.floor(stufe).astype(int)
            r = (stufe - u)[:, None]
            r = np.clip((r - 0.25) * 2.0, 0.0, 1.0)                 # Stufen bleiben erkennbar, gehen aber ineinander über
            farbe = f[wahl, u] * (1 - r) + f[wahl, np.minimum(u + 1, STUFEN - 1)] * r
        else:
            farbe = f[wahl, np.rint(stufe).astype(int)]
        if schein is not None:
            for ort, fc, reich, stark in schein:
                d = np.linalg.norm(q - _v(ort), axis=-1)
                zu = np.clip(((_v(ort) - q) * nn).sum(-1) / np.maximum(d, 1e-3), 0.0, 1.0) * 0.8 + 0.2
                kraft = stark * zu / (1.0 + (d / reich) ** 2) * (1 - eigen)
                farbe = farbe + (np.asarray(fc, np.float32) * (0.25 + farbe / 255.0 * 0.75) - 0.0) * kraft[:, None]
        z = (idx // W // fein) * breite + (idx % W) // fein
        for k in range(3):
            bild[:, k] = np.bincount(z, weights=np.clip(farbe[:, k], 0, 255), minlength=n_px)
        bild[:, 3] = np.bincount(z, minlength=n_px)
    voll = bild[:, 3].copy()
    bild[:, :3] /= np.maximum(voll, 1)[:, None]
    bild[:, 3] = np.clip(voll / (fein * fein), 0, 1) * 255
    bild = bild.reshape(hoehe, breite, 4)
    if klar:
        bild = _klar(bild, alles, klar, o, vor, weit, breite, hoehe, fein, licht, t if len(idx) else None, treffer)
    if umriss and (bild[..., 3] < 250).any():
        bild = _umriss(bild)
    return Image.fromarray(np.clip(np.rint(bild), 0, 255).astype(np.uint8), "RGBA")


def _klar(bild, alles, klar, o, vor, weit, breite, hoehe, fein, licht, t0, treffer0):
    """Glas, Eis und Wasser über das fertige Bild: am Rand kräftig, in der Mitte durchsichtig, mit Glanzlicht."""
    g = Szene(klar)
    p, t, treffer = _strahl(g, o, vor, weit)
    if t0 is not None:
        treffer &= ~treffer0 | (t < t0)
    idx = np.flatnonzero(treffer)
    if not len(idx):
        return bild
    q = p[idx]
    _, teil = g.naechstes(q)
    n = g.normale(q)
    rand = 1.0 - np.abs(n @ vor)
    h = licht - vor
    h = h / np.linalg.norm(h)
    glanz = np.clip((np.clip(n @ h, 0, 1) - 0.955) / 0.03, 0, 1)
    f = np.array([[c[:3] for c in x.stoff.leiter] for x in klar], np.float32)
    al = np.array([x.stoff.alpha / 255.0 for x in klar], np.float32)[teil]
    farbe = np.where((rand < 0.72)[:, None], f[teil, 8], f[teil, 4])
    farbe = np.where((glanz > 0.45)[:, None], f[teil, STUFEN - 1], farbe)
    staerke = np.clip(np.where(glanz > 0.45, 0.9, al * (0.55 + 0.75 * rand ** 2)), 0, 0.95)
    W = breite * fein
    z = (idx // W // fein) * breite + (idx % W) // fein
    N = breite * hoehe
    cnt = np.bincount(z, minlength=N)
    decke = (np.bincount(z, weights=staerke, minlength=N) / (fein * fein)).reshape(hoehe, breite)
    fm = np.stack([np.bincount(z, weights=farbe[:, k] * staerke, minlength=N) for k in range(3)], -1)
    fm = (fm / np.maximum(np.bincount(z, weights=staerke, minlength=N), 1e-4)[:, None]).reshape(hoehe, breite, 3)
    a0 = bild[..., 3] / 255.0
    aus = decke + a0 * (1 - decke)
    bild[..., :3] = (fm * decke[..., None] + bild[..., :3] * (a0 * (1 - decke))[..., None]) / np.maximum(aus, 1e-4)[..., None]
    bild[..., 3] = aus * 255
    return bild


def _umriss(bild: V) -> V:
    """Ein weicher dunkler Rand in der Farbe dessen, was daran grenzt."""
    an = bild[..., 3] > 110
    aus = bild.copy()
    H, W = an.shape
    farbe, zahl = np.zeros((H, W, 3), np.float32), np.zeros((H, W), np.float32)
    for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        nb = np.roll(np.roll(an, dy, 0), dx, 1)
        c = np.roll(np.roll(bild[..., :3], dy, 0), dx, 1)
        if dy == -1:
            nb[-1] = False
        if dy == 1:
            nb[0] = False
        if dx == -1:
            nb[:, -1] = False
        if dx == 1:
            nb[:, 0] = False
        farbe += c * nb[..., None]
        zahl += nb
    rand = ~an & (zahl > 0)
    c = farbe / np.maximum(zahl, 1)[..., None] * 0.30
    aus[rand, :3] = c[rand]
    aus[rand, 3] = np.maximum(aus[rand, 3], 225)
    return aus


def beschnitten(im: Image.Image) -> tuple[Image.Image, tuple[int, int]]:
    """Schneidet den leeren Rand weg und sagt, um wie viel (links, oben)."""
    k = im.getchannel("A").getbbox() or (0, 0, 1, 1)
    return im.crop(k), (k[0], k[1])


def sparsam(im: Image.Image, farben_: int = 256) -> Image.Image:
    """Dasselbe Bild mit höchstens so vielen Farben (kleine Dateien)."""
    if im.mode == "RGBA" and im.getchannel("A").getextrema()[0] < 255:
        return im.quantize(farben_, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE)
    return im.convert("RGB").quantize(farben_, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
