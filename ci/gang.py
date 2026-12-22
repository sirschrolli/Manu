"""Gemeinsam für Runde 5: Schritte zu einem Gang reihen (gleich für eigene Klänge und Vergleichsaufnahmen) und ein leises Bett
aus Umgebungsrauschen, damit zwischen den Schritten keine digitale Stille steht."""
import numpy as np
from scipy import signal

import natur as N

SR = N.SR


def gang(schritte, abstand, seed, ort, muster=None):
    r = N.rng(seed)
    teile = []
    for k, s in enumerate(schritte):
        s = np.asarray(s, dtype=float)
        s = s / (np.max(np.abs(s)) + 1e-9)
        teile.append(s * (0.8 + 0.2 * r.random()))
        a = abstand if not muster else muster[k % len(muster)]
        teile.append(max(0.01, a * r.uniform(0.93, 1.07) - len(s) / SR))
    return N.raum(N.folge(teile), ort, seed)


def bett(x, seed, pegel_db=-42.0):
    """Leises Draußen-Rauschen (rosa, dumpf, mit langsamem Wind) unter x, x vorher auf Spitze 0,7 gebracht."""
    x = np.asarray(x, dtype=float)
    x = x / (np.max(np.abs(x)) + 1e-9) * 0.7
    r = N.rng(seed)
    n = len(x)
    w = r.standard_normal(n)
    # rosa: 1/f über eine Kette einfacher Tiefpässe
    b, a = [0.049922035, -0.095993537, 0.050612699, -0.004408786], [1, -2.494956002, 2.017265875, -0.522189400]
    p = signal.lfilter(b, a, w)
    p = signal.sosfilt(signal.butter(2, 2500, "low", fs=SR, output="sos"), p)
    wind = 1 + 0.4 * np.sin(2 * np.pi * 0.23 * np.arange(n) / SR + r.uniform(0, 6.3))
    p = p * wind
    p = p / (np.sqrt(np.mean(p ** 2)) + 1e-12) * 10 ** (pegel_db / 20)
    return x + p
