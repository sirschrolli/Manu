"""Tonspur für Filme: Klänge der Mod an ihren Platz gesetzt, Musik darunter."""
import subprocess
from pathlib import Path
import numpy as np
from scipy import signal
R = 44100
K = Path('/home/claude/manu/src/main/resources/assets/kingdomsatwar/sounds')
_mem = {}

def lade(name, stereo=False):
    k = (name, stereo)
    if k not in _mem:
        p = K / (name + '.ogg')
        if not p.exists():
            raise FileNotFoundError(p)
        roh = subprocess.run(['ffmpeg', '-v', 'error', '-i', str(p), '-ac', '2' if stereo else '1', '-ar', str(R), '-f', 'f32le', '-'], capture_output=True, check=True).stdout
        a = np.frombuffer(roh, np.float32).astype(np.float64)
        _mem[k] = a.reshape(-1, 2) if stereo else a
    return _mem[k]

def hoehe(x, f):
    if abs(f - 1) < 1e-3:
        return x
    n = int(len(x) / f)
    t = np.arange(n) * f
    return np.interp(t, np.arange(len(x)), x)

def sehne(seed=0):
    """Eine Bogensehne: kurzer Schnapp, tiefer Nachklang, Pfeilwind."""
    r = np.random.default_rng(seed)
    n = int(R * 0.45); t = np.arange(n) / R
    s = np.sin(2 * np.pi * (95 + 60 * np.exp(-t * 40)) * t) * np.exp(-t * 16) * 0.8
    s += r.standard_normal(n) * np.exp(-t * 130) * 0.5
    b, a = signal.butter(2, [900 / (R / 2), 5200 / (R / 2)], 'band')
    s += signal.lfilter(b, a, r.standard_normal(n)) * np.exp(-((t - 0.07) / 0.06) ** 2) * 0.5
    return s / np.max(np.abs(s)) * 0.8

def dumpf(seed=0, tief=70, l=0.16):
    r = np.random.default_rng(seed)
    n = int(R * 0.35); t = np.arange(n) / R
    s = np.sin(2 * np.pi * (tief + 60 * np.exp(-t * 45)) * t) * np.exp(-t / (l * 0.45))
    b, a = signal.butter(2, 1600 / (R / 2))
    s += signal.lfilter(b, a, r.standard_normal(n)) * np.exp(-t * 60) * 0.6
    return s / np.max(np.abs(s)) * 0.8

class Spur:
    def __init__(self, dauer):
        self.n = int(dauer * R)
        self.a = np.zeros((self.n + R * 4, 2))
    def setze(self, zeit, klang, laut=1.0, f=1.0, seite=0.0, dauer=None):
        x = lade(klang) if isinstance(klang, str) else klang
        x = hoehe(x, f)
        if dauer is not None and len(x) > dauer * R:
            x = x[:int(dauer * R)].copy()
            k = min(len(x), int(0.12 * R)); x[-k:] *= np.linspace(1, 0, k)
        i = int(zeit * R)
        if i < 0:
            x = x[-i:]; i = 0
        m = min(len(x), len(self.a) - i)
        if m <= 0: return
        w = (seite + 1) * np.pi / 4
        self.a[i:i + m, 0] += x[:m] * laut * np.cos(w) * 1.2
        self.a[i:i + m, 1] += x[:m] * laut * np.sin(w) * 1.2
    def musik(self, name, von, bis, laut, ab=0.0, ein=1.0, aus=1.5):
        x = lade(name, True)[int(ab * R):]
        n = min(int((bis - von) * R), len(x))
        h = np.ones(n)
        e, u = int(ein * R), int(aus * R)
        h[:e] = np.linspace(0, 1, e) ** 2; h[-u:] *= np.linspace(1, 0, u) ** 1.5
        i = int(von * R); n = min(n, len(self.a) - i)
        self.a[i:i + n] += x[:n] * h[:n, None] * laut
    def huelle(self, von, bis, faktor, weich=0.1):
        """Alles bisher Gesetzte leiser (für die Zeitlupe)."""
        t = np.arange(len(self.a)) / R
        k = np.clip((t - von) / weich, 0, 1) * np.clip((bis - t) / weich, 0, 1)
        self.a *= (1 - (1 - faktor) * k)[:, None]
    def tief(self, von, bis, grenze=700, weich=0.12):
        """Dumpf wie unter Wasser (Zeitlupe)."""
        b, a = signal.butter(2, grenze / (R / 2))
        d = signal.lfilter(b, a, self.a, axis=0)
        t = np.arange(len(self.a)) / R
        k = (np.clip((t - von) / weich, 0, 1) * np.clip((bis - t) / (weich * 4), 0, 1))[:, None]
        self.a = self.a * (1 - k) + d * k * 1.25
    def raum(self, anteil=0.10):
        """Ein Hauch Widerhall von der Burgmauer."""
        aus = np.zeros_like(self.a)
        for v, g, s in ((0.067, 0.5, 0), (0.113, 0.38, 1), (0.171, 0.25, 0), (0.236, 0.16, 1)):
            i = int(v * R); aus[i:, s] += self.a[:-i, 1 - s] * g
        b, a = signal.butter(1, 2400 / (R / 2))
        self.a += signal.lfilter(b, a, aus, axis=0) * anteil * 2
    def schreibe(self, pfad, ziel=0.89):
        x = self.a[:self.n].copy()
        # sanfter Begrenzer
        e = np.maximum(np.abs(x).max(1), 1e-6)
        k = signal.lfilter([1 - np.exp(-1 / (0.002 * R))], [1, -np.exp(-1 / (0.002 * R))], np.maximum.reduceat(e, np.arange(0, len(e), 32)).repeat(32)[:len(e)])
        x *= (np.minimum(1.0, ziel / np.maximum(k, 1e-6)))[:, None]
        x = np.tanh(x / ziel * 0.95) * ziel
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(R), '-ac', '2', '-i', '-', '-c:a', 'pcm_s16le', str(pfad)], input=x.astype(np.float32).tobytes(), check=True)
        return float(np.sqrt((x ** 2).mean())), float(np.abs(x).max())
