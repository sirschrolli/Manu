#!/usr/bin/env python3
"""
Bausteine für echte Aufnahmen (seit 2.0): laden, entrauschen, einzelne Rufe herausschneiden, nahtlose Schleifen weben,
verfremden (tiefer, ferner, im Raum) und pegeln. Welche Aufnahme zu welchem Klang wird, steht in ``aufnahmen.py``.
"""
from __future__ import annotations

from math import gcd
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy.ndimage import uniform_filter, uniform_filter1d
from scipy.signal import butter, fftconvolve, istft, resample_poly, sosfiltfilt, stft

SR = 44100


def rng(saat: int) -> np.random.Generator:
    return np.random.default_rng(saat)


def lade(pfad: Path) -> np.ndarray:
    """Eine Aufnahme als Mono in 44,1 kHz (zwei gegenphasige Kanäle: der lautere statt der Summe)."""
    x, r = sf.read(str(pfad), always_2d=True, dtype="float64")
    if x.shape[1] > 1:
        a, b = x[:, 0], x[:, 1]
        gleich = float(np.dot(a, b) / (np.sqrt(np.dot(a, a) * np.dot(b, b)) + 1e-12))
        x = (a + b) * 0.5 if gleich > 0.25 else (a if np.dot(a, a) >= np.dot(b, b) else b)
    else:
        x = x[:, 0]
    if r != SR:
        g = gcd(r, SR)
        x = resample_poly(x, SR // g, r // g)
    return x - x.mean()


def hoch(x: np.ndarray, f: float, ordnung: int = 4) -> np.ndarray:
    return sosfiltfilt(butter(ordnung, f, "highpass", fs=SR, output="sos"), x)


def tief(x: np.ndarray, f: float, ordnung: int = 4) -> np.ndarray:
    return sosfiltfilt(butter(ordnung, min(f, SR * 0.49), "lowpass", fs=SR, output="sos"), x)


def band(x: np.ndarray, von: float, bis: float, ordnung: int = 3) -> np.ndarray:
    return sosfiltfilt(butter(ordnung, [von, min(bis, SR * 0.49)], "bandpass", fs=SR, output="sos"), x)


def entrausche(x: np.ndarray, staerke: float = 1.0, boden: float = -26.0, perzentil: float = 20.0) -> np.ndarray:
    """Nimmt das gleichmäßige Rauschen weg: Was je Tonhöhe immer da ist, gilt als Grund, und nur was herausragt, bleibt."""
    if staerke <= 0 or len(x) < 4096:
        return x
    _, _, s = stft(x, SR, nperseg=1024, noverlap=768, boundary="even")
    m = np.abs(s)
    grund = np.percentile(m, perzentil, axis=1, keepdims=True)
    grund = uniform_filter(grund, size=(5, 1)) * (1.0 + 1.6 * staerke) + 1e-9
    maske = np.clip(1.0 - (grund / np.maximum(m, 1e-9)) ** 2, 0.0, 1.0)
    maske = uniform_filter(maske, size=(3, 5))
    unten = 10 ** (boden / 20)
    _, y = istft(s * (unten + (1.0 - unten) * maske), SR, nperseg=1024, noverlap=768, boundary=True)
    return y[:len(x)] if len(y) >= len(x) else np.pad(y, (0, len(x) - len(y)))


def pegelkurve(x: np.ndarray, fenster: float = 0.012) -> np.ndarray:
    return np.sqrt(np.maximum(uniform_filter1d(x * x, max(1, int(fenster * SR)), mode="constant"), 0.0) + 1e-14)


def finde(x: np.ndarray, von: float, bis: float, *, laenge=(0.25, 4.0), pause: float = 0.35, ueber: float = 10.0) -> list[tuple[int, int, float]]:
    """Wo etwas geschieht: (Anfang, Ende, wie deutlich) – was dichter als ``pause`` beieinander liegt, gehört zusammen."""
    e = 20 * np.log10(pegelkurve(band(x, von, bis)))
    grund = np.percentile(e, 20)
    schwelle = max(grund + ueber, e.max() - 32.0)
    an = np.flatnonzero(e > schwelle)
    if not len(an):
        return []
    luecken = np.flatnonzero(np.diff(an) > int(pause * SR))
    anf = np.concatenate([[an[0]], an[luecken + 1]])
    end = np.concatenate([an[luecken], [an[-1]]])
    funde = []
    for a, b in zip(anf, end):
        while b - a > laenge[1] * SR:
            # zu lang: an der ruhigsten Stelle teilen
            m0, m1 = a + int(laenge[1] * SR * 0.55), a + int(laenge[1] * SR)
            schnitt = m0 + int(np.argmin(e[m0:m1]))
            funde.append((a, schnitt))
            a = schnitt
        funde.append((a, b))
    aus = []
    for a, b in funde:
        if (b - a) < laenge[0] * SR:
            continue
        stueck = e[a:b]
        deutlich = float(np.percentile(stueck, 85) - grund)
        if a < int(0.03 * SR) or b > len(x) - int(0.03 * SR):
            deutlich -= 14.0                    # am Rand der Aufnahme angeschnitten
        if np.abs(x[a:b]).max() > 0.985:
            deutlich -= 8.0                     # übersteuert
        aus.append((a, b, deutlich))
    return sorted(aus, key=lambda f: -f[2])


def raender(x: np.ndarray, ein: float = 0.01, aus: float = 0.08) -> np.ndarray:
    y = x.copy()
    n, m = min(len(y) // 2, int(ein * SR)), min(len(y) // 2, int(aus * SR))
    if n:
        y[:n] *= 0.5 - 0.5 * np.cos(np.linspace(0, np.pi, n))
    if m:
        y[-m:] *= 0.5 + 0.5 * np.cos(np.linspace(0, np.pi, m))
    return y


def tonhoehe(x: np.ndarray, faktor: float) -> np.ndarray:
    """Tiefer und langsamer (faktor < 1) oder höher und schneller – wie ein Tonband."""
    if abs(faktor - 1.0) < 1e-3:
        return x
    n = int(round(len(x) / faktor))
    if faktor > 1.0:
        x = tief(x, SR * 0.47 / faktor, 6)
    return np.interp(np.linspace(0, len(x) - 1, n), np.arange(len(x)), x)


def echo(rt: float, saat: int, *, dumpf: float = 4000.0, erst: float = 0.02, stufen: int = 7) -> np.ndarray:
    """Der Nachhall eines Raums: ein paar erste Rückwürfe, dann ein Ausklang, der nach oben schneller verklingt."""
    r = rng(saat)
    n = int((rt * 1.15 + erst) * SR)
    t = np.arange(n) / SR
    fahne = r.standard_normal(n)
    laut = np.exp(-6.9 * np.maximum(0.0, t - erst) / rt) * (t >= erst)
    hell = fahne * np.exp(-6.9 * np.maximum(0.0, t - erst) / (rt * 0.45))
    ir = tief(fahne * laut, dumpf * 0.45, 2) + 0.35 * tief(hell * (t >= erst), dumpf, 2)
    ir /= np.sqrt(np.sum(ir * ir)) + 1e-12
    for i in range(stufen):
        k = int((erst * 0.6 + r.uniform(0.004, 0.09) * (1 + rt * 0.3)) * SR)
        if k < n:
            ir[k] += r.choice([-1, 1]) * r.uniform(0.05, 0.16)
    return ir


def raum(x: np.ndarray, rt: float, nass: float, saat: int = 1, dumpf: float = 4000.0) -> np.ndarray:
    if nass <= 0:
        return x
    ir = echo(rt, saat, dumpf=dumpf)
    n = fftconvolve(x, ir)
    n *= np.sqrt(np.mean(x * x) + 1e-14) / (np.sqrt(np.mean(n[:len(x)] ** 2)) + 1e-12)
    trocken = np.pad(x, (0, len(n) - len(x)))
    return trocken * (1.0 - nass) + n * nass


def fern(x: np.ndarray, meter: float) -> np.ndarray:
    """Aus der Ferne: Die Luft schluckt die Höhen."""
    return tief(x, float(np.clip(16000.0 / (1.0 + meter / 28.0), 500.0, 18000.0)), 2)


def pegle(x: np.ndarray, laut: float = -20.0, spitze: float = -2.0) -> np.ndarray:
    """Auf eine Lautheit bringen: gemessen, wo wirklich etwas klingt; nichts ragt über ``spitze`` hinaus."""
    e = pegelkurve(x, 0.05)
    laut_teil = np.sqrt(np.mean(np.sort(e)[-max(1, len(e) // 4):] ** 2))
    y = x * (10 ** (laut / 20) / (laut_teil + 1e-12))
    p = np.abs(y).max()
    grenze = 10 ** (spitze / 20)
    if p > grenze:
        # einzelne Spitzen weich stauchen, statt alles leiser zu machen
        knie = grenze * 0.6
        a = np.abs(y)
        y = np.where(a > knie, np.sign(y) * (knie + (grenze - knie) * np.tanh((a - knie) / (grenze - knie))), y)
    return y


def stille_weg(x: np.ndarray, unter: float = -46.0) -> np.ndarray:
    e = 20 * np.log10(pegelkurve(x, 0.02))
    an = np.flatnonzero(e > e.max() + unter)
    return x[max(0, an[0] - int(0.01 * SR)):an[-1] + int(0.03 * SR)] if len(an) else x


def gleichmaessig(x: np.ndarray, sekunden: float = 0.8, mass: float = 0.7) -> np.ndarray:
    """Gleicht langsame Lautstärkesprünge aus (zwischen den Aufnahmen einer Schleife)."""
    e = pegelkurve(x, sekunden)
    return x * (np.median(e) / np.maximum(e, np.median(e) * 0.12)) ** mass


def schleife(teile: list[np.ndarray], sekunden: float, saat: int, *, korn=(2.2, 3.6), blende: float = 0.7, eben: float = 0.6) -> np.ndarray:
    """
    Webt aus Aufnahmen eine nahtlose Schleife: zufällige Stücke, mit gleicher Energie ineinander geblendet; das letzte läuft
    über das Ende hinaus in den Anfang.
    """
    r = rng(saat)
    n = int(sekunden * SR)
    b = int(blende * SR)
    aus = np.zeros(n)
    teile = [t for t in teile if len(t) > (korn[0] + blende) * SR * 0.6] or teile
    norm = [t / (np.sqrt(np.mean(t * t)) + 1e-12) for t in teile]
    pos, zuletzt = 0, -1
    while pos < n:
        rest = n - pos
        lang = int(r.uniform(*korn) * SR)
        if rest - lang < int(korn[0] * 0.6 * SR):
            lang = rest
        i = int(r.integers(len(norm)))
        if len(norm) > 1 and i == zuletzt:
            i = (i + 1) % len(norm)
        zuletzt = i
        q = norm[i]
        brauch = lang + b
        if len(q) < brauch:
            q = np.concatenate([q, q[::-1]])                    # (Rauschen klingt rückwärts wie vorwärts)
            while len(q) < brauch:
                q = np.concatenate([q, q])
        a = int(r.integers(0, len(q) - brauch + 1))
        s = q[a:a + brauch].copy()
        w = np.ones(brauch)
        w[:b] = np.sin(np.linspace(0, np.pi / 2, b))
        w[-b:] = np.cos(np.linspace(0, np.pi / 2, b))
        idx = (pos + np.arange(brauch)) % n
        np.add.at(aus, idx, s * w)
        pos += lang
    if eben > 0:
        e = np.sqrt(uniform_filter(aus * aus, int(1.2 * SR), mode="wrap") + 1e-14)
        aus = aus * (np.median(e) / e) ** eben
    return aus


def lagen(teile: list[np.ndarray], sekunden: float, saat: int, *, korn=(2.2, 3.6), blende: float = 0.7, eben: float = 0.6, tiefe: float = 0.6) -> np.ndarray:
    """
    Mehrere Aufnahmen gleichzeitig, jede für sich nahtlos gewebt; welche gerade vorn ist, wandert langsam (statt von einer zur nächsten
    zu springen). ``tiefe`` 0: alle immer gleich laut.
    """
    r = rng(saat)
    n = int(sekunden * SR)
    t = np.arange(n) / n
    aus, mass = np.zeros(n), np.zeros(n)
    for i, teil in enumerate(teile):
        y = schleife([teil], sekunden, saat + 31 * (i + 1), korn=korn, blende=blende, eben=eben)
        phase = i / len(teile) + r.uniform(-0.08, 0.08)
        g = 1.0 - tiefe * (0.5 - 0.5 * np.cos(2 * np.pi * (t * (1 + i % 2) + phase)))
        aus += y / (np.sqrt(np.mean(y * y)) + 1e-12) * g
        mass += g * g
    return aus / np.sqrt(mass)


def zerstreue(x: np.ndarray, weit: float, f0: float = 1000.0) -> np.ndarray:
    """Ein Knall läuft durch eine Eisdecke: hohe Töne sind schneller, der tiefe Rest kommt hinterher („piuuu“)."""
    n = len(x) + int((weit * np.sqrt(f0 / 90.0) + 0.3) * SR)
    s = np.fft.rfft(x, n)
    f = np.fft.rfftfreq(n, 1 / SR)
    k = np.maximum(f, 90.0)
    # Gruppenlaufzeit weit·sqrt(f0/f) → Phase ist ihr Integral
    s *= np.exp(-1j * 2 * np.pi * 2 * weit * np.sqrt(f0) * np.sqrt(k)) * (f > 90)
    return np.fft.irfft(s, n)


def rundblende(x: np.ndarray, sekunden: float, blende: float = 1.5) -> np.ndarray:
    """Eine lange, zusammenhängende Aufnahme zur Schleife: Das Ende blendet in den Anfang."""
    n, b = int(sekunden * SR), int(blende * SR)
    n = min(n, len(x) - b)
    y = x[:n + b].copy()
    kopf = y[:b] * np.sin(np.linspace(0, np.pi / 2, b)) + y[n:n + b] * np.cos(np.linspace(0, np.pi / 2, b))
    y[:b] = kopf
    return y[:n]


def naht(x: np.ndarray) -> float:
    """Sprung am Schleifenende im Vergleich zu gewöhnlichen Schritten (unter 1: nicht zu hören)."""
    return float(abs(x[0] - x[-1]) / (np.percentile(np.abs(np.diff(x)), 99.9) + 1e-12))
