"""
Natürlichere Bausteine (seit 4.0.1).

Die älteren Skripte bauen Stimmen aus Sägezahn und festen Formanten und Aufschläge aus Rauschen und Glocken – das klingt sauber,
aber oft nach Gerät. Diese Bausteine ahmen nach, **wie** ein Klang entsteht:

* **Stimme** – ein Stimmband, das Puls für Puls schwingt (Glottis-Puls nach Klatt), mit allem, was ein Körper nicht ganz
  gleichmäßig macht: kleine Schwankungen von Periode und Stärke (Jitter, Shimmer), Hauch in der offenen Phase, Rauheit und
  Unterharmonische (zwei ungleich schwingende Stimmlippen), Knarren am Ende. Darüber ein **Vokaltrakt** aus hintereinander
  geschalteten Resonatoren, deren Formanten sich über die Zeit bewegen (Vokale gleiten ineinander) und mit der Größe des Wesens
  sinken; wahlweise eine Nase (Nasal-Pol und -Nullstelle).
* **Atem** – Ein- und Ausatmen, Schnauben: Rauschen durch denselben Trakt.
* **Aufschlag** – Modalsynthese nach Werkstoff: Stein, Holz, Metall, Knochen, Erde, Fleisch, Panzer; jeder Werkstoff mit
  eigenen Teiltonverhältnissen, Dämpfung und Rauschanteil, jede Abwandlung ein wenig anders gestimmt.
* **Schritt** – nach Gewicht, Fuß (Huf, Tatze, Fuß, Kralle) und Boden (Gras, Erde, Stein, Holz, Kies, Sand, Schnee, Wasser).
* **Raum** – Feld, Wald, Höhle, Halle, unter Wasser, nah.

Alles ist mit einem Zufallswert (seed) reproduzierbar; jede Abwandlung bekommt ihren eigenen.
"""
from __future__ import annotations

import math

import numpy as np
from scipy import signal

SR = 44100

# Formanten eines erwachsenen Menschen (F1–F4 in Hz, ungefähr nach Peterson & Barney); die Größe eines Wesens teilt sie
VOKALE: dict[str, tuple[float, float, float, float]] = {
    "a": (730, 1090, 2440, 3400), "ä": (660, 1720, 2410, 3400), "e": (530, 1840, 2480, 3500), "i": (270, 2290, 3010, 3600),
    "o": (570, 840, 2410, 3400), "u": (300, 870, 2240, 3300), "ö": (450, 1500, 2300, 3300), "ü": (290, 1650, 2200, 3300),
    "ə": (500, 1500, 2500, 3500), "ɔ": (600, 950, 2500, 3400), "ʌ": (640, 1190, 2390, 3400),
}
# Bandbreiten der Formanten (Hz) bei Größe 1 – größere Wesen haben breitere (weichere) Formanten
BANDBREITEN = (80.0, 100.0, 140.0, 200.0)


def rng(seed: int) -> np.random.Generator:
    return np.random.default_rng(seed)


# ======================================================================================================== Verläufe

def kurve(n: int, sr: int, punkte: list[tuple[float, float]], weich: bool = True) -> np.ndarray:
    """Verlauf über n Werte; punkte = [(Sekunde, Wert), …] – zwischen den Punkten weich (Kosinus) oder linear."""
    t = np.arange(n) / sr
    xs = np.array([p[0] for p in punkte], dtype=float)
    ys = np.array([p[1] for p in punkte], dtype=float)
    if not weich or len(xs) < 2:
        return np.interp(t, xs, ys)
    i = np.clip(np.searchsorted(xs, t, side="right") - 1, 0, len(xs) - 2)
    span = np.maximum(xs[i + 1] - xs[i], 1e-9)
    u = np.clip((t - xs[i]) / span, 0.0, 1.0)
    u = 0.5 - 0.5 * np.cos(np.pi * u)
    return ys[i] + (ys[i + 1] - ys[i]) * u


def drift(n: int, sr: int, seed: int, tiefe: float, tempo: float = 3.0) -> np.ndarray:
    """Langsames, zufälliges Schwanken um 1 (± tiefe) – wie eine Stimme, die nie ganz still steht."""
    r = rng(seed)
    k = max(4, int(n / sr * tempo) + 4)
    pts = r.standard_normal(k)
    x = np.interp(np.linspace(0, k - 1, n), np.arange(k), pts)
    x = signal.savgol_filter(x, min(n - (1 - n % 2), max(5, (n // k) | 1)), 2) if n > 16 else x
    return 1.0 + tiefe * x / (np.std(x) + 1e-9) * 0.5


def huelle(n: int, sr: int, an: float, ab: float, form: float = 1.0) -> np.ndarray:
    """Hüllkurve: weich an (an Sekunden), weich ab (ab Sekunden); form > 1 lässt die Mitte schneller abklingen."""
    a = max(1, min(n, int(an * sr)))
    b = max(1, min(n - a, int(ab * sr)))
    e = np.ones(n)
    e[:a] = np.sin(np.linspace(0, np.pi / 2, a)) ** 2
    e[n - b:] *= np.cos(np.linspace(0, np.pi / 2, b)) ** 2
    if form != 1.0:
        e *= np.linspace(1.0, 1.0 / form, n)
    return e


# ======================================================================================================== Stimme

def glottis(f0: np.ndarray, sr: int, seed: int, *, jitter: float = 0.008, shimmer: float = 0.06, offen: float = 0.6,
            hauch: float = 0.08, rau: float = 0.0, unter: float = 0.0, neigung: float = 0.4) -> np.ndarray:
    """
    Der Glottis-Puls (Klatt/KLGLOTT88): Fluss g(t) = (t/Te)²·(1−t/Te) in der offenen Phase Te = offen·T, abgeleitet (die
    Abstrahlung an Mund und Nase); Puls für Puls mit eigener Periode (jitter, relativ) und Stärke (shimmer, log-normal).
    rau: zusätzliche, unruhige Schwankung (Grollen, Heiserkeit); unter: jeder zweite Puls schwächer und verschoben
    (Unterharmonische – zwei Stimmlippen im Streit); hauch: Atemrauschen, das im Takt der offenen Phase strömt;
    neigung: wie stark die Höhen abfallen (0 hell, 1 dumpf).
    """
    r = rng(seed)
    n = len(f0)
    out = np.zeros(n)
    fluss = np.zeros(n)
    t = 0.0
    k = 0
    while True:
        if int(t) >= n:
            break
        f = max(20.0, float(f0[int(t)]))
        T = sr / f * (1.0 + jitter * r.standard_normal() + rau * 0.6 * r.standard_normal() * (r.random() < 0.3))
        T = max(8.0, T)
        a = math.exp(shimmer * r.standard_normal() + rau * 0.5 * r.standard_normal())
        versatz = 0.0
        if unter and k % 2 == 1:
            # jeder zweite Puls schwächer und ein wenig verspätet – die Periode dazwischen bleibt
            a *= 1.0 - unter
            versatz = unter * 0.15 * T
        i = int(t + versatz)
        te = max(3.0, offen * T)
        m = int(te)
        if i + m >= n:
            break
        u = np.arange(m) / te
        g = 6.75 * u * u * (1.0 - u)                   # Fluss, Spitze 1 bei 2/3
        dg = 6.75 * (2 * u - 3 * u * u)               # Ableitung (Abstrahlung)
        out[i:i + m] += a * dg
        fluss[i:i + m] += a * g
        t += T
        k += 1
    # Neigung: ein einpoliger Tiefpass auf der Ableitung (weichere Schlusskante)
    if neigung > 0:
        p = 0.3 + 0.65 * min(1.0, neigung)
        out = signal.lfilter([1 - p], [1, -p], out)
    if hauch > 0:
        nz = r.standard_normal(n)
        nz = signal.sosfilt(signal.butter(2, [400, min(sr * 0.45, 7000)], "band", fs=sr, output="sos"), nz)
        out += hauch * nz * (0.25 + fluss / (np.max(fluss) + 1e-9)) * (np.std(out) / (np.std(nz) + 1e-9))
    return out


def _resonator_block(x: np.ndarray, sr: int, f: np.ndarray, bw: np.ndarray, block: int = 64, anti: bool = False) -> np.ndarray:
    """Ein Klatt-Resonator (oder Antiresonator), dessen Frequenz und Bandbreite sich alle block Abtastwerte ändern."""
    y = np.zeros_like(x)
    zi = np.zeros(2)
    for s in range(0, len(x), block):
        e = min(len(x), s + block)
        fc = float(np.clip(f[s], 30.0, sr * 0.45))
        r = math.exp(-math.pi * float(bw[s]) / sr)
        c = -r * r
        b = 2 * r * math.cos(2 * math.pi * fc / sr)
        a0 = 1 - b - c
        if anti:
            # Nullstelle: Umkehrung des Resonators
            seg, zi = signal.lfilter([1 / a0, -b / a0, -c / a0], [1.0], x[s:e], zi=zi)
        else:
            seg, zi = signal.lfilter([a0], [1.0, -b, -c], x[s:e], zi=zi)
        y[s:e] = seg
    return y


def vokaltrakt(quelle: np.ndarray, sr: int, vokale: list[tuple[float, str]] | str, *, groesse: float = 1.0,
               seed: int = 0, nase: float = 0.0, offen_mund: float = 1.0, f_extra: float = 1.0) -> np.ndarray:
    """
    Formt die Quelle durch einen Trakt aus vier hintereinander geschalteten Formanten. vokale: ein Vokal ("a") oder eine
    Folge [(Sekunde, Vokal), …], zwischen denen die Formanten weich gleiten. groesse: 1 ein Mensch, 2 doppelt so lang
    (Formanten halb so hoch), 0,5 ein kleines Wesen. nase: Nasal-Pol und -Nullstelle (0 aus, 1 voll). f_extra: alle
    Formanten zusätzlich verschieben (Abwandlung).
    """
    n = len(quelle)
    if isinstance(vokale, str):
        vokale = [(0.0, vokale)]
    r = rng(seed)
    wackeln = [drift(n, sr, seed + 31 * j, 0.04, 2.0) for j in range(4)]
    y = quelle
    for j in range(4):
        punkte = [(t, VOKALE[v][j] / groesse * f_extra) for t, v in vokale]
        f = kurve(n, sr, punkte) * wackeln[j] * (1 + 0.02 * r.standard_normal())
        bw = np.full(n, BANDBREITEN[j] * (0.7 + 0.3 * groesse) / max(0.3, offen_mund ** 0.5))
        y = _resonator_block(y, sr, f, bw)
    # der fünfte Formant (fest): ohne ihn fehlt der Stimme oben die Luft
    f5 = min(sr * 0.42, 4500.0 / groesse * f_extra)
    y = 0.65 * y + 0.35 * _resonator_block(y, sr, np.full(n, f5), np.full(n, 300.0 * (0.7 + 0.3 * groesse)))
    if nase > 0:
        npol = _resonator_block(y, sr, np.full(n, 270.0 / groesse ** 0.5), np.full(n, 100.0))
        nnull = _resonator_block(y, sr, np.full(n, 450.0 / groesse ** 0.5), np.full(n, 120.0), anti=True)
        y = (1 - nase) * y + nase * 0.5 * (npol + nnull)
    # Abstrahlung: leichte Anhebung der Höhen (Mund als Hochpass erster Ordnung)
    y = np.concatenate([[y[0]], np.diff(y)]) * 0.6 + y * 0.4
    return y


def stimme(dauer: float, seed: int, *, f0: list[tuple[float, float]], vokale: list[tuple[float, str]] | str,
           lautstaerke: list[tuple[float, float]] | None = None, groesse: float = 1.0, sr: int = SR, jitter: float = 0.008,
           shimmer: float = 0.06, hauch: float = 0.08, rau: float = 0.0, unter: float = 0.0, offen: float = 0.6,
           neigung: float = 0.4, nase: float = 0.0, vibrato: float = 0.0, vibrato_hz: float = 5.5, schwanken: float = 0.015,
           knarren: float = 0.0) -> np.ndarray:
    """
    Eine Stimme: Tonhöhe f0 = [(Sekunde, Hz), …] (weich verbunden, dazu ein natürliches Schwanken), Vokale, Lautstärke
    [(Sekunde, 0…1), …]. knarren: zum Ende hin zerfällt der Ton in einzelne, unregelmäßige Pulse (Stimmritzenknarren).
    """
    n = int(dauer * sr)
    f = kurve(n, sr, f0) * drift(n, sr, seed + 7, schwanken, 4.0)
    if vibrato:
        t = np.arange(n) / sr
        f *= 1 + vibrato * np.sin(2 * np.pi * vibrato_hz * t + rng(seed).uniform(0, 6.3)) * kurve(n, sr, [(0, 0.3), (dauer, 1.0)])
    if knarren:
        # zum Ende hin sinkt die Tonhöhe in den Keller, die Perioden werden unregelmäßig
        k = kurve(n, sr, [(0, 0.0), (dauer * (1 - knarren * 0.6), 0.0), (dauer, 1.0)])
        f = f * (1 - 0.55 * k)
        jitter_k = jitter + 0.08 * knarren
    else:
        jitter_k = jitter
    q = glottis(f, sr, seed, jitter=jitter_k, shimmer=shimmer, offen=offen, hauch=hauch, rau=rau, unter=unter, neigung=neigung)
    y = vokaltrakt(q, sr, vokale, groesse=groesse, seed=seed + 3, nase=nase)
    env = kurve(n, sr, lautstaerke) if lautstaerke else huelle(n, sr, 0.03, 0.08)
    y = y * env
    return y / (np.max(np.abs(y)) + 1e-9)


def atem(dauer: float, seed: int, *, ein: bool = False, groesse: float = 1.0, staerke: float = 1.0, sr: int = SR,
         vokal: str = "ə", schnauben: bool = False) -> np.ndarray:
    """Ein- oder Ausatmen durch den Trakt (beim Einatmen heller und leiser), oder ein kurzes Schnauben durch die Nüstern."""
    n = int(dauer * sr)
    r = rng(seed)
    nz = r.standard_normal(n)
    nz = signal.sosfilt(signal.butter(2, [150, 9000], "band", fs=sr, output="sos"), nz)
    if schnauben:
        env = kurve(n, sr, [(0, 0), (0.015, 1.0), (dauer * 0.35, 0.6), (dauer, 0.0)])
        nz = nz * (1 + 0.5 * np.sin(2 * np.pi * r.uniform(28, 45) * np.arange(n) / sr))   # flatternde Nüstern
    else:
        env = kurve(n, sr, [(0, 0), (dauer * (0.35 if ein else 0.15), 1.0), (dauer, 0.0)])
    y = vokaltrakt(nz * env, sr, vokal, groesse=groesse * (0.8 if ein else 1.0), seed=seed + 5, nase=0.6 if schnauben else 0.2,
                   offen_mund=0.6)
    if ein:
        y = signal.sosfilt(signal.butter(1, 900, "high", fs=sr, output="sos"), y) * 0.7
    return staerke * y / (np.max(np.abs(y)) + 1e-9)


def knurren(dauer: float, seed: int, *, puls: float = 30.0, groesse: float = 1.1, hauch: float = 0.8, nase: float = 0.5,
            vokale: list[tuple[float, str]] | None = None, lautstaerke: list[tuple[float, float]] | None = None, dicht: float = 2.2,
            sr: int = SR) -> np.ndarray:
    """
    Ein Knurren: Die Stimmlippen schlagen nur noch in langsamen, unregelmäßigen Pulsen (puls je Sekunde, um 30), dazwischen
    strömt viel Atem (hauch); der Mund fast zu (ɔ → ʌ → ɔ), etwas Nase. Die Hörprobe hört darin „Roar“ und „Grunt“, und es kommt
    echten Aufnahmen eines knurrenden großen Hundes so nahe wie diese einander (Runde 7). dicht: eine sanfte Sättigung, die die
    Spitzen der Pulse rundet – nah aufgenommenes Knurren ist dicht, sonst bliebe es bei gleicher Spitze zu leise.
    """
    d = dauer
    y = stimme(d, seed, f0=[(0, puls), (d * 0.5, puls * 1.1), (d, puls * 0.95)], vokale=vokale or [(0, "ɔ"), (d * 0.5, "ʌ"), (d, "ɔ")],
               groesse=groesse, rau=0.5, unter=0.2, hauch=hauch, jitter=0.1, shimmer=0.3, offen=0.3, neigung=0.15, nase=nase,
               lautstaerke=lautstaerke or [(0, 0), (min(0.15, d * 0.2), 1), (d * 0.85, 0.9), (d, 0)], schwanken=0.05, sr=sr)
    if dicht > 0:
        y = np.tanh(dicht * y) / math.tanh(dicht)
    return y


# ======================================================================================================== Vögel

def pfiff(dauer: float, seed: int, *, f: list[tuple[float, float]], amp: list[tuple[float, float]] | None = None,
          sr: int = SR, oberton: float = 0.15, zittern: float = 0.004, flattern: float = 0.0, flattern_hz: float = 30.0,
          hauch: float = 0.03, weich: float = 0.0) -> np.ndarray:
    """
    Eine Silbe aus der Syrinx: ein fast reiner Ton, der Frequenz [(Sekunde, Hz), …] folgt – mit feinem Zittern der Tonhöhe
    (zittern, relativ), Obertönen, die mit der Lautstärke wachsen (oberton), wahlweise einem schnellen Flattern der Lautstärke
    (flattern, Triller) und etwas Luft (hauch). weich: dämpft die Obertöne zusätzlich (Eulen, Tauben).
    """
    n = int(dauer * sr)
    r = rng(seed)
    fr = kurve(n, sr, f)
    # feines, zufälliges Zittern (ein Zufallspfad, geglättet)
    walk = np.cumsum(r.standard_normal(n)) / math.sqrt(sr)
    walk = signal.sosfilt(signal.butter(1, 40, "low", fs=sr, output="sos"), walk)
    walk = walk / (np.std(walk) + 1e-9)
    fr = fr * (1 + zittern * walk)
    a = kurve(n, sr, amp) if amp else huelle(n, sr, min(0.02, dauer * 0.2), min(0.05, dauer * 0.4))
    if flattern:
        t = np.arange(n) / sr
        a = a * (1 - flattern * (0.5 - 0.5 * np.cos(2 * np.pi * flattern_hz * t + r.uniform(0, 6.3))))
    ph = 2 * np.pi * np.cumsum(fr) / sr + r.uniform(0, 6.3)
    a2 = a ** 1.6                                     # Obertöne wachsen schneller als der Grundton
    y = a * np.sin(ph) + oberton * a2 * np.sin(2 * ph + 0.3) + oberton * 0.35 * a2 ** 1.3 * np.sin(3 * ph + 0.7)
    if hauch:
        nz = r.standard_normal(n)
        fc = float(np.median(fr))
        nz = signal.sosfilt(signal.butter(2, [fc * 0.6, min(sr * 0.45, fc * 2.2)], "band", fs=sr, output="sos"), nz)
        y += hauch * nz / (np.std(nz) + 1e-9) * a * 0.3
    if weich:
        y = signal.sosfilt(signal.butter(2, max(800.0, float(np.median(fr)) * (4 - 2.5 * weich)), "low", fs=sr, output="sos"), y)
    return y


def folge(teile: list, sr: int = SR) -> np.ndarray:
    """Klänge und Pausen hintereinander: [klang, 0.1, klang, …] (Zahlen sind Pausen in Sekunden)."""
    stuecke = []
    for t in teile:
        stuecke.append(np.zeros(int(t * sr)) if isinstance(t, (int, float)) else np.asarray(t, dtype=float))
    return np.concatenate(stuecke) if stuecke else np.zeros(1)


# ======================================================================================================== Aufschlag

# Werkstoff: Teiltöne (Verhältnis, Pegel, Abklingzeit in s bei Größe 1), Grundton-Bereich (Hz), Rauschanteil, Rauschband (Hz),
# Härte (wie kurz der Anstoß ist)
MATERIAL: dict[str, dict] = {
    "stein": dict(modi=[(1.0, 1.0, 0.018), (1.73, 0.7, 0.014), (2.32, 0.55, 0.012), (3.11, 0.4, 0.009), (3.71, 0.35, 0.008),
                        (4.6, 0.25, 0.006), (5.12, 0.2, 0.005)],
                  grund=(600, 1500), rauschen=0.9, band=(500, 8000), haerte=0.8),
    "holz": dict(modi=[(1.0, 1.0, 0.060), (1.98, 0.5, 0.040), (3.14, 0.3, 0.025), (4.51, 0.15, 0.015)],
                 grund=(220, 600), rauschen=0.30, band=(300, 4000), haerte=0.5),
    "metall": dict(modi=[(1.0, 1.0, 0.9), (2.76, 0.6, 0.6), (5.40, 0.4, 0.35), (8.93, 0.25, 0.2), (13.3, 0.12, 0.1)],
                   grund=(380, 1400), rauschen=0.15, band=(2000, 10000), haerte=0.9),
    "knochen": dict(modi=[(1.0, 1.0, 0.020), (2.9, 0.5, 0.012), (5.2, 0.25, 0.008)],
                    grund=(900, 2200), rauschen=0.45, band=(1200, 9000), haerte=0.85),
    "erde": dict(modi=[(1.0, 1.0, 0.045), (1.6, 0.4, 0.030)], grund=(55, 110), rauschen=0.65, band=(80, 1600), haerte=0.2),
    "fleisch": dict(modi=[(1.0, 1.0, 0.035), (2.1, 0.3, 0.020)], grund=(90, 180), rauschen=0.5, band=(100, 2500), haerte=0.25),
    "panzer": dict(modi=[(1.0, 1.0, 0.050), (2.45, 0.6, 0.035), (4.1, 0.35, 0.020), (6.3, 0.2, 0.012)],
                   grund=(500, 1200), rauschen=0.35, band=(800, 8000), haerte=0.75),
}


def aufschlag(material: str, seed: int, *, kraft: float = 1.0, groesse: float = 1.0, sr: int = SR, dauer: float | None = None) -> np.ndarray:
    """Ein Aufschlag auf einen Werkstoff (Modalsynthese): ein kurzer Anstoß, darauf die Teiltöne des Werkstoffs."""
    m = MATERIAL[material]
    r = rng(seed)
    f0 = r.uniform(*m["grund"]) / groesse ** 0.6
    lang = max(d for _, _, d in m["modi"]) * groesse ** 0.5 * 6
    n = int((dauer or min(3.0, max(0.12, lang))) * sr)
    t = np.arange(n) / sr
    y = np.zeros(n)
    for ratio, amp, dec in m["modi"]:
        f = f0 * ratio * (1 + 0.025 * r.standard_normal())
        if f > sr * 0.45:
            continue
        d = dec * groesse ** 0.5 * r.uniform(0.8, 1.25)
        y += amp * r.uniform(0.7, 1.0) * np.sin(2 * np.pi * f * t + r.uniform(0, 6.3)) * np.exp(-t / d)
    # der Anstoß: ein kurzer Rauschstoß, je härter, desto kürzer und heller
    stoss_n = int((0.0015 + 0.008 * (1 - m["haerte"])) * sr * groesse ** 0.3)
    nz = r.standard_normal(n)
    lo, hi = m["band"]
    nz = signal.sosfilt(signal.butter(2, [lo, min(hi, sr * 0.45)], "band", fs=sr, output="sos"), nz)
    st = np.exp(-t / max(1e-3, stoss_n / sr))
    y = y / (np.max(np.abs(y)) + 1e-9) + m["rauschen"] * nz / (np.max(np.abs(nz)) + 1e-9) * st * 2.0
    # weiche Kanten
    y *= huelle(n, sr, 0.0008, 0.01)
    return kraft * y / (np.max(np.abs(y)) + 1e-9)


# ======================================================================================================== Schritt

BODEN: dict[str, dict] = {
    "gras": dict(material="erde", rascheln=(1200, 6000, 0.08, 0.7), koerner=0, dumpf=0.6),
    "erde": dict(material="erde", rascheln=(300, 2500, 0.05, 0.4), koerner=6, dumpf=1.0),
    "stein": dict(material="stein", rascheln=(1500, 8000, 0.02, 0.25), koerner=4, dumpf=0.5),
    "holz": dict(material="holz", rascheln=(800, 5000, 0.02, 0.2), koerner=0, dumpf=0.6),
    "kies": dict(material="stein", rascheln=(1500, 9000, 0.12, 0.6), koerner=40, dumpf=0.5),
    "sand": dict(material="erde", rascheln=(600, 6000, 0.10, 0.8), koerner=12, dumpf=0.4),
    "schnee": dict(material="erde", rascheln=(500, 4500, 0.14, 0.7), koerner=30, dumpf=0.5),
    "wasser": dict(material="fleisch", rascheln=(300, 3000, 0.18, 0.9), koerner=0, dumpf=0.4),
}


def _koerner(n: int, sr: int, seed: int, anzahl: int, dauer: float, band: tuple[float, float]) -> np.ndarray:
    """Viele winzige Knackser (Kies, Schnee, Krümel), die sich über dauer verteilen."""
    r = rng(seed)
    y = np.zeros(n)
    for _ in range(anzahl):
        i = int(r.beta(1.4, 3.0) * dauer * sr)
        k = int(r.uniform(0.0006, 0.003) * sr)
        if i + k >= n:
            continue
        y[i:i + k] += r.uniform(0.3, 1.0) * r.standard_normal(k) * np.exp(-np.arange(k) / (k / 3 + 1))
    if np.any(y):
        y = signal.sosfilt(signal.butter(2, [band[0], min(band[1], sr * 0.45)], "band", fs=sr, output="sos"), y)
    return y


def _stoss(n: int, sr: int, seed: int, fc: float, dauer: float, verzug: float = 0.0) -> np.ndarray:
    """Ein dumpfer Stoß ohne Ton: tiefpassgefiltertes Rauschen, das rasch abklingt (so setzt ein Körper auf)."""
    r = rng(seed)
    t = np.arange(n) / sr - verzug
    env = np.where(t < 0, 0.0, np.minimum(1.0, np.maximum(t, 0) / 0.0015) * np.exp(-np.maximum(t, 0) / max(1e-3, dauer)))
    nz = signal.sosfilt(signal.butter(2, min(fc, sr * 0.45), "low", fs=sr, output="sos"), r.standard_normal(n))
    return nz / (np.max(np.abs(nz)) + 1e-9) * env


def schritt(seed: int, *, gewicht: float = 1.0, boden: str = "erde", fuss: str = "tatze", sr: int = SR,
            klang: float = 0.25, schleifen: float = 0.5) -> np.ndarray:
    """
    Ein Schritt: gewicht 0,1 (Katze) … 1 (Mensch) … 10 (Mammut). fuss: huf (harter Anschlag), tatze (weich, zwei Ballen),
    fuss (Ferse und Ballen), kralle (Klicken). boden wie in BODEN. Er besteht aus einem dumpfen Stoß ohne Ton (der Körper setzt
    auf), dem zweiten Aufsetzen (Ballen, Zehen), dem Geräusch des Bodens (Rascheln, Körner) und einem kurzen Schleifen, wenn
    der Fuß sich dreht; klang mischt etwas vom Werkstoff dazu (Stein und Holz klingen, Erde kaum) – zu viel davon klingt wie
    ein Klopfen an der Tür.
    """
    r = rng(seed)
    b = BODEN[boden]
    dauer = 0.14 + 0.12 * min(1.0, gewicht ** 0.3) + (0.08 if boden in ("kies", "schnee", "wasser") else 0.0)
    n = int(dauer * sr)
    schwer = min(1.0, gewicht / 6.0)
    # der Stoß: je schwerer, desto tiefer und länger
    fc = 900.0 / (1 + gewicht ** 0.6) + 120.0
    y = _stoss(n, sr, seed + 1, fc, 0.012 + 0.03 * schwer) * (0.6 + 0.4 * schwer)
    y += 0.5 * _stoss(n, sr, seed + 2, fc * 3, 0.006 + 0.008 * schwer)
    # das zweite Aufsetzen
    if fuss in ("fuss", "tatze"):
        d = r.uniform(0.03, 0.07) * (1 + 0.3 * schwer)
        y += 0.55 * _stoss(n, sr, seed + 3, fc * 1.3, 0.01 + 0.02 * schwer, verzug=d)
    if fuss == "huf":
        y += 0.6 * aufschlag("knochen" if boden != "stein" else "stein", seed + 4, groesse=0.7 + 0.2 * schwer, dauer=dauer)[:n] \
             * np.exp(-np.arange(n) / sr / 0.02)
    if fuss == "kralle":
        for j in range(int(r.integers(2, 4))):
            d = int(r.uniform(0.0, 0.035) * sr)
            y[d:] += 0.22 * aufschlag("knochen", seed + 10 + j, groesse=0.45, dauer=dauer)[:n - d]
    # etwas vom Werkstoff des Bodens (Stein klingt hell, Holz hohl)
    if klang > 0 and b["material"] in ("stein", "holz"):
        y += klang * aufschlag(b["material"], seed + 5, groesse=0.8 + 0.5 * schwer, dauer=dauer)[:n] * np.exp(-np.arange(n) / sr / 0.03)
    # der Boden: Rascheln und Körner
    lo, hi, dur, amp = b["rascheln"]
    nz = signal.sosfilt(signal.butter(2, [lo, min(hi, sr * 0.45)], "band", fs=sr, output="sos"), r.standard_normal(n))
    tt = np.arange(n) / sr
    env = np.minimum(1.0, tt / 0.004) * np.exp(-tt / max(0.01, dur / 2.0))
    y += amp * nz / (np.max(np.abs(nz)) + 1e-9) * env * (0.6 + 0.4 * schwer)
    if b["koerner"]:
        y += 0.5 * _koerner(n, sr, seed + 6, int(b["koerner"] * (0.6 + gewicht ** 0.4)), dur * 1.2, (lo, hi))
    # das Schleifen: der Fuß dreht sich und reibt kurz über den Boden
    if schleifen > 0:
        s0 = r.uniform(0.02, 0.05)
        sd = r.uniform(0.04, 0.09)
        senv = np.clip((tt - s0) / 0.01, 0, 1) * np.exp(-np.maximum(tt - s0, 0) / sd) * (tt > s0)
        sn = signal.sosfilt(signal.butter(2, [900, min(6500, sr * 0.45)], "band", fs=sr, output="sos"), r.standard_normal(n))
        y += schleifen * 0.35 * sn / (np.max(np.abs(sn)) + 1e-9) * senv
    y *= huelle(n, sr, 0.0008, 0.02)
    return y / (np.max(np.abs(y)) + 1e-9)


# ======================================================================================================== Raum

# Ort: Nachhallzeit (s), Anteil, Dämpfung der Höhen (Hz), Vorverzögerung (s)
RAEUME: dict[str, tuple[float, float, float, float]] = {
    "nah": (0.18, 0.05, 7000.0, 0.004),
    "feld": (0.35, 0.08, 6000.0, 0.012),
    "wald": (1.1, 0.16, 3500.0, 0.018),
    "hoehle": (2.4, 0.32, 4200.0, 0.025),
    "halle": (1.8, 0.24, 5000.0, 0.03),
    "wasser": (0.6, 0.25, 1400.0, 0.01),
}


def raum(x: np.ndarray, ort: str, seed: int = 0, sr: int = SR, stereo: bool = False) -> np.ndarray:
    """Hall nach Ort (eine synthetische Raumantwort mit frühen Reflexionen); unter Wasser zusätzlich dumpf."""
    rt60, wet, damp, pre = RAEUME[ort]
    r = rng(seed)
    length = int(sr * (rt60 * 1.1 + pre))
    t = np.arange(length) / sr
    decay = np.exp(-6.9078 * t / rt60)
    ch = 2 if stereo else 1
    noise = r.standard_normal((length, ch))
    lo = signal.sosfilt(signal.butter(2, damp, "low", fs=sr, output="sos"), noise, axis=0)
    hi = noise - lo
    ir = lo * decay[:, None] + hi * (decay ** 2.5)[:, None]
    p = int(pre * sr)
    ir[:p] = 0
    for k in range(10):
        d = p + int(r.uniform(0.002, 0.05) * sr)
        if d < length:
            ir[d] += r.uniform(0.4, 1.0) * (1 if r.random() > 0.5 else -1) * math.exp(-k * 0.3) * 3
    ir /= np.sqrt(np.sum(ir ** 2, axis=0, keepdims=True)) + 1e-12
    xx = x if x.ndim == 1 else x.mean(axis=1)
    if ort == "wasser":
        xx = signal.sosfilt(signal.butter(2, 1600, "low", fs=sr, output="sos"), xx)
    nass = np.stack([signal.fftconvolve(xx, ir[:, c]) for c in range(ch)], axis=1)
    out = np.zeros((len(nass), ch))
    out[:len(xx)] += xx[:, None]
    out += wet * nass / (np.max(np.abs(nass)) + 1e-9) * (np.max(np.abs(xx)) + 1e-9)
    out = out if stereo else out[:, 0]
    # die Fahne auslaufen lassen
    tail = int(0.02 * sr)
    if len(out) > tail:
        out[-tail:] *= np.linspace(1, 0, tail)[:, None] if stereo else np.linspace(1, 0, tail)
    return out


def entfernung(x: np.ndarray, meter: float, sr: int = SR) -> np.ndarray:
    """In die Ferne rücken: Die Luft schluckt die Höhen (ab ~10 m hörbar), leiser wird es im Spiel von selbst."""
    if meter <= 2:
        return x
    fc = max(1500.0, 18000.0 / (1 + meter / 18.0))
    return signal.sosfilt(signal.butter(1, fc, "low", fs=sr, output="sos"), x, axis=0)


def abwandlungen(erzeuge, anzahl: int, seed: int) -> list[np.ndarray]:
    """anzahl Abwandlungen eines Klangs: erzeuge(seed, r) bekommt je einen eigenen Zufallswert und einen eigenen Würfel."""
    return [erzeuge(seed + 1009 * i, rng(seed + 7919 * i)) for i in range(anzahl)]
