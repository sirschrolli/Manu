#!/usr/bin/env python3
"""
Klänge der neuen Waffen von 2.0 (Teil 9): Donnerbüchse (Schuss, Pulver, Ladestock, Hahn, nasses Pulver), Blasrohr, Rapier (Klinge hoch, Parade, Gegenstoß),
Kampfstab (Wirbel, Abpraller), brechende Rüstung (Riss, Aufprall) und die Zeitlupe beim Todesstoß. Alles aus Rauschen und Tönen gerechnet (ambience_dsp.py),
keine fremden Aufnahmen.

    python3 tools/audio/waffen_klang.py                 schreibt sounds/item/arms/*.ogg und die Einträge in sounds.json
    python3 tools/audio/waffen_klang.py --bild AUS.png  zeichnet Wellen und Klangfarben (zum Prüfen ohne Ohren)
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.dont_write_bytecode = True

from ambience_dsp import apply_room, audible_bass, curve, env_ad, env_asr, filt, glide, peak_db, rng, room, tone  # noqa: E402
from dsp import write_ogg  # noqa: E402

WURZEL = Path(__file__).resolve().parent.parent.parent / "src/main/resources/assets/kingdomsatwar"
ORDNER = "item/arms"
SR = 44100


def n(s: float) -> int:
    return int(s * SR)


def rausch(laenge: int, saat: int) -> np.ndarray:
    return rng(saat).standard_normal(laenge)


def dazu(y: np.ndarray, x: np.ndarray, start: float, laut: float = 1.0) -> None:
    s = n(start)
    m = max(0, min(len(x), len(y) - s))
    y[s:s + m] += x[:m] * laut


def fertig(x: np.ndarray, spitze: float = -1.2, hall: float = 0.0, rt: float = 0.5, saat: int = 1, echo: float | None = None, unten: float = 32.0) -> np.ndarray:
    if hall:
        x = apply_room(x, room(SR, rt, saat, predelay=0.012, damping=4200.0, echo=echo, echo_gain=0.5), hall)
    x = filt(x, "high", unten, SR, 2)
    # das leise Ende abschneiden und ausblenden
    hoch = np.abs(x) > np.max(np.abs(x)) * 0.0012
    x = x[:min(len(x), len(x) - int(np.argmax(hoch[::-1])) + n(0.02))]
    r = min(len(x) // 4, n(0.06))
    x[-r:] *= np.linspace(1.0, 0.0, r) ** 1.5
    x[:24] *= np.linspace(0.0, 1.0, 24)
    return x * 10 ** ((spitze - peak_db(x)) / 20)


def metall(toene, dauer: float, fall: float, saat: int, hart: float = 0.0006) -> np.ndarray:
    """Angeschlagenes Metall: viele Teiltöne, die sich reiben; die hohen sterben zuerst."""
    r, m = rng(saat), n(dauer)
    t, y = np.arange(m) / SR, np.zeros(m)
    for f, a in toene:
        for schweb in (0.0, r.uniform(1.5, 6.0)):
            g = f * r.uniform(0.985, 1.015) + schweb
            if g < SR * 0.45:
                y += a * 0.5 * np.sin(2 * np.pi * g * t + r.uniform(0, 6.28)) * np.exp(-t / (fall * (900.0 / g) ** 0.55 * r.uniform(0.8, 1.2)))
    return y * env_ad(m, SR, hart)


def holz(f: float, saat: int, fall: float = 0.035) -> np.ndarray:
    m = n(0.35)
    y = sum(a * tone(glide(m, f * k, f * k * 0.96), env_ad(m, SR, 0.0008, fall * b), SR, harmonics=((1, 1.0),)) for k, a, b in ((1.0, 1.0, 1.0), (2.32, 0.5, 0.6), (4.1, 0.25, 0.4)))
    return y + 0.35 * filt(rausch(m, saat), "band", [f * 1.5, f * 7], SR, 2) * env_ad(m, SR, 0.0005, 0.008)


# ------------------------------------------------------------------ Donnerbüchse

def schuss(v: int) -> np.ndarray:
    m, y = n(1.6), np.zeros(n(1.6))
    # die Pfanne zischt einen Wimpernschlag früher auf
    dazu(y, filt(rausch(n(0.10), 11 + v), "band", [1800, 9000], SR, 2) * env_ad(n(0.10), SR, 0.004, 0.035), 0.0, 0.22)
    # der Knall: ein breiter Stoß, übersteuert wie am Ohr
    stoss = rausch(m, 21 + v) * env_ad(m, SR, 0.0007, 0.030 + 0.004 * v)
    stoss += 1.3 * filt(rausch(m, 31 + v), "low", 1500, SR, 2) * env_ad(m, SR, 0.001, 0.075)
    dazu(y, np.tanh(2.8 * stoss), 0.028, 1.5)
    # der Bauch: ein Schlag in die Brust, der nach unten wegsackt
    dazu(y, tone(glide(m, 128 - 9 * v, 36, 0.45), env_ad(m, SR, 0.002, 0.22), SR, harmonics=((1, 1.0), (2, 0.45), (3, 0.18))), 0.030, 0.75)
    # Rauch und Feuer: das Fauchen danach
    dazu(y, filt(rausch(m, 41 + v), "band", [160, 760], SR, 2) * env_ad(m, SR, 0.012, 0.26), 0.035, 0.8)
    # das Schrot pfeift davon
    r = rng(51 + v)
    for _ in range(9):
        k = n(r.uniform(0.05, 0.12))
        f = r.uniform(2600, 5200)
        dazu(y, filt(rausch(k, int(r.integers(1e6))), "band", [f * 0.85, f * 1.2], SR, 2) * env_ad(k, SR, 0.004, 0.03), r.uniform(0.04, 0.15), 0.35)
    y = np.tanh(1.25 * y)
    return audible_bass(fertig(y, -0.8, 0.55, 1.9, 61 + v, echo=0.31), SR)


def pulver(v: int) -> np.ndarray:
    """Körner rieseln in den Lauf, das Schrot klackert hinterher."""
    m, y, r = n(0.85), np.zeros(n(0.85)), rng(70 + v)
    y += 0.5 * filt(rausch(m, 71 + v), "band", [3200, 9500], SR, 2) * curve(m, [(0, 0), (0.12, 1), (0.45, 0.8), (0.62, 0), (1, 0)]) * (0.6 + 0.4 * np.abs(filt(rausch(m, 72 + v), "low", 38, SR, 2)) * 9).clip(0, 1.4)
    for _ in range(9):
        dazu(y, metall(((r.uniform(2300, 4200), 1.0), (r.uniform(5200, 7600), 0.5)), 0.12, 0.02, int(r.integers(1e6))), r.uniform(0.42, 0.72), r.uniform(0.25, 0.6))
    return fertig(y, -5.0, 0.12, 0.3, 73)


def stock(v: int) -> np.ndarray:
    """Ein Stoß mit dem Ladestock: Er schabt durch den Lauf und schlägt unten auf."""
    y = np.zeros(n(0.55))
    m = n(0.16)
    dazu(y, filt(rausch(m, 80 + v), "band", [900, 3800], SR, 2) * curve(m, [(0, 0), (0.7, 1), (1, 0.2)]), 0.0, 0.30)
    dazu(y, holz(210 - 14 * v, 81 + v, 0.045), 0.15, 0.9)
    dazu(y, metall(((640, 1.0), (1490, 0.6), (2710, 0.4), (4300, 0.2)), 0.35, 0.06, 82 + v), 0.15, 0.35)
    return fertig(y, -3.5, 0.15, 0.3, 83)


def hahn(v: int) -> np.ndarray:
    """Der Hahn rastet ein: zwei trockene Klicks."""
    y = np.zeros(n(0.4))
    for i, (t, f, a) in enumerate(((0.0, 2100, 0.6), (0.075, 1500, 1.0))):
        dazu(y, metall(((f, 1.0), (f * 1.71, 0.7), (f * 2.9, 0.5), (f * 4.3, 0.3)), 0.2, 0.016, 90 + v * 3 + i), t, a)
        dazu(y, holz(380, 95 + i, 0.012), t, a * 0.5)
    return fertig(y, -5.0, 0.12, 0.3, 96)


def nass(v: int) -> np.ndarray:
    """Der Feuerstein schlägt, das Pulver zischt nur."""
    m, y = n(0.75), np.zeros(n(0.75))
    dazu(y, hahn(v), 0.0, 0.8)
    k = n(0.55)
    dazu(y, filt(rausch(k, 101 + v), "band", [2400, 8000], SR, 2) * curve(k, [(0, 0), (0.05, 1), (0.3, 0.45), (0.55, 0.3), (1, 0)]), 0.10, 0.55)
    return fertig(y, -5.0, 0.12, 0.3, 102)


# ------------------------------------------------------------------ Blasrohr, Rapier, Stab

def blasen(v: int) -> np.ndarray:
    """„Pfft“ durch ein langes Rohr: ein Hauch, hohl gefärbt, dann der Pfeil in der Luft."""
    m = n(0.34)
    x = filt(rausch(m, 110 + v), "band", [250, 5200], SR, 2) * env_ad(m, SR, 0.010, 0.045)
    rohr = sum(filt(x, "band", [f * 0.94, f * 1.06], SR, 1) * a for f, a in ((190 + 8 * v, 2.6), (560 + 20 * v, 1.7), (930, 1.0), (1310, 0.6)))
    y = 0.45 * x + rohr
    dazu(y, filt(rausch(n(0.2), 120 + v), "band", [2600, 6000], SR, 2) * env_asr(n(0.2), SR, 0.05, 0.12), 0.05, 0.16)
    return fertig(y, -4.0)


def klinge(v: int) -> np.ndarray:
    """Eine schmale Klinge fährt hoch: ein kurzes, helles Pfeifen mit einem Hauch Stahl."""
    m = n(0.30)
    y = np.zeros(m)
    for i in range(24):
        a, b = int(i / 24 * m), int(min(24, i + 2) / 24 * m)
        u = i / 23
        f = 1500 + 3200 * np.sin(np.pi * min(1.0, u * 1.15)) ** 1.2
        y[a:b] += (filt(rausch(b - a + 400, 130 + v * 40 + i), "band", [f * 0.86, f * 1.16], SR, 2)[400:] * np.hanning(b - a)) * np.sin(np.pi * u) ** 1.4
    dazu(y, metall(((3150, 1.0), (4720, 0.7), (6900, 0.5)), 0.28, 0.09, 140 + v), 0.05, 0.10)
    return fertig(y, -5.5, 0.08, 0.3, 141)


def parade(v: int) -> np.ndarray:
    """Stahl auf Stahl: ein harter, heller Schlag, der singt und an der Klinge entlangschabt."""
    y = np.zeros(n(1.5))
    f = (1180, 1290, 1075)[v % 3]
    dazu(y, metall(((f, 1.0), (f * 1.53, 0.9), (f * 2.41, 0.9), (f * 3.17, 0.7), (f * 4.36, 0.6), (f * 5.9, 0.4), (f * 7.7, 0.25)), 1.3, 0.34, 150 + v), 0.0, 1.0)
    dazu(y, filt(rausch(n(0.05), 153 + v), "high", 2500, SR, 2) * env_ad(n(0.05), SR, 0.0004, 0.006), 0.0, 1.1)
    k = n(0.16)
    dazu(y, filt(rausch(k, 156 + v), "band", [3800, 9800], SR, 2) * curve(k, [(0, 0.2), (0.25, 1), (1, 0)]), 0.02, 0.35)
    return fertig(y, -2.0, 0.22, 0.7, 159)


def gegenstoss(v: int) -> np.ndarray:
    """Der Gegenstoß sitzt: die Klinge zischt, trifft, ein tiefer Stoß darunter."""
    y = np.zeros(n(0.8))
    dazu(y, klinge(v), 0.0, 0.6)
    dazu(y, tone(glide(n(0.3), 190, 60, 0.5), env_ad(n(0.3), SR, 0.002, 0.07), SR, harmonics=((1, 1.0), (2, 0.4))), 0.09, 1.0)
    dazu(y, filt(rausch(n(0.12), 160 + v), "band", [500, 3600], SR, 2) * env_ad(n(0.12), SR, 0.0008, 0.022), 0.09, 0.9)
    dazu(y, metall(((2260, 1.0), (3610, 0.8), (5480, 0.5)), 0.5, 0.12, 163 + v), 0.095, 0.28)
    return fertig(y, -2.0, 0.16, 0.5, 166)


def wirbel(v: int) -> np.ndarray:
    """Der Stab dreht sich: ein weiches, tiefes „Wumm“, das heran- und wieder fortschwingt."""
    m, y = n(0.36), np.zeros(n(0.36))
    for i in range(18):
        a, b = int(i / 18 * m), int(min(18, i + 2) / 18 * m)
        u = i / 17
        f = (240 + 40 * v) + 620 * np.sin(np.pi * u) ** 1.5
        y[a:b] += filt(rausch(b - a + 600, 170 + v * 30 + i), "band", [f * 0.62, f * 1.5], SR, 1)[600:] * np.hanning(b - a) * np.sin(np.pi * u) ** 1.3
    return fertig(y, -7.0)


def abprall(v: int) -> np.ndarray:
    """Ein Geschoss prallt am Stab ab: Holz, ein Klirren der Stahlkappe, ein Surren im Fortfliegen."""
    y = np.zeros(n(0.8))
    dazu(y, holz(430 + 40 * v, 180 + v, 0.03), 0.0, 1.0)
    dazu(y, metall(((1870, 1.0), (3010, 0.7), (4650, 0.5)), 0.5, 0.10, 183 + v), 0.002, 0.45)
    k = n(0.42)
    f = glide(k, 1500 + 90 * v, 620, 0.8)
    dazu(y, tone(f * (1 + 0.03 * np.sin(2 * np.pi * 42 * np.arange(k) / SR)), env_asr(k, SR, 0.02, 0.3), SR, harmonics=((1, 1.0), (2, 0.5), (3, 0.3))), 0.03, 0.10)
    return fertig(y, -2.5, 0.16, 0.5, 186)


# ------------------------------------------------------------------ Rüstung, Zeitlupe

def riss(v: int) -> np.ndarray:
    """Blech reißt: ein Knacks, ein Kreischen, Splitter klirren hinterher."""
    y, r = np.zeros(n(1.2)), rng(190 + v)
    f = (520, 610, 455)[v % 3]
    dazu(y, metall(((f, 1.0), (f * 1.83, 1.0), (f * 2.62, 0.9), (f * 4.09, 0.7), (f * 6.3, 0.5)), 0.9, 0.13, 191 + v), 0.0, 0.8)
    dazu(y, np.tanh(3.0 * filt(rausch(n(0.09), 194 + v), "band", [700, 7000], SR, 2)) * env_ad(n(0.09), SR, 0.0005, 0.016), 0.0, 1.1)
    k = n(0.13)
    kreisch = tone(glide(k, 1500 + 120 * v, 2700, 1.4) * (1 + 0.02 * np.sin(2 * np.pi * 95 * np.arange(k) / SR)), curve(k, [(0, 0), (0.2, 1), (1, 0)]), SR, harmonics=((1, 1.0), (2, 0.7), (3, 0.5), (4, 0.4)))
    dazu(y, kreisch, 0.02, 0.22)
    for _ in range(7):
        g = r.uniform(1700, 4200)
        dazu(y, metall(((g, 1.0), (g * 1.6, 0.6), (g * 2.7, 0.4)), 0.25, 0.05, int(r.integers(1e6))), r.uniform(0.12, 0.62), r.uniform(0.10, 0.34))
    return fertig(y, -1.8, 0.2, 0.6, 199)


def scheppern(v: int) -> np.ndarray:
    """Ein Helm schlägt auf Stein auf, hohl und blechern, und hüpft noch einmal."""
    y = np.zeros(n(1.0))
    f = (390, 455, 340)[v % 3]
    for i, (t, a) in enumerate(((0.0, 1.0), (0.135, 0.42), (0.225, 0.22), (0.285, 0.12))):
        dazu(y, metall(((f, 1.0), (f * 1.47, 0.9), (f * 2.23, 0.9), (f * 3.4, 0.7), (f * 5.2, 0.45), (f * 8.1, 0.25)), 0.6, 0.10, 200 + v * 5 + i), t, a)
        dazu(y, filt(rausch(n(0.03), 220 + v * 5 + i), "band", [900, 6000], SR, 2) * env_ad(n(0.03), SR, 0.0004, 0.004), t, a * 0.9)
    return fertig(y, -3.0, 0.16, 0.5, 240)


def todesstoss() -> np.ndarray:
    """Die Zeit bleibt fast stehen: ein tiefer Schlag, alles sackt nach unten, dann nur noch ein Atem und ein Herz."""
    m, y = n(2.3), np.zeros(n(2.3))
    dazu(y, tone(glide(m, 96, 31, 0.35), env_ad(m, SR, 0.004, 0.55), SR, harmonics=((1, 1.0), (2, 0.5), (3, 0.22), (4, 0.1))), 0.0, 1.3)
    dazu(y, filt(rausch(m, 250), "low", 420, SR, 2) * env_ad(m, SR, 0.003, 0.16), 0.0, 1.0)
    # ein Ton rutscht zwei Oktaven ab, wie ein Tonband, das jemand anhält
    k = n(1.5)
    dazu(y, tone(glide(k, 420, 88, 0.55), curve(k, [(0, 0), (0.04, 1), (0.5, 0.45), (1, 0)]), SR, harmonics=((1, 1.0), (1.5, 0.5), (2, 0.45), (3.02, 0.2))), 0.02, 0.22)
    dazu(y, filt(rausch(m, 251), "band", [180, 900], SR, 2) * curve(m, [(0, 0.1), (0.3, 1), (0.7, 0.6), (1, 0)]), 0.0, 0.16)
    for t, a in ((0.62, 1.0), (0.80, 0.62), (1.42, 0.8), (1.60, 0.5)):
        dazu(y, tone(glide(n(0.24), 74, 43, 0.6), env_ad(n(0.24), SR, 0.006, 0.07), SR, harmonics=((1, 1.0), (2, 0.6), (3, 0.3))), t, a * 0.95)
    return audible_bass(fertig(np.tanh(1.1 * y), -1.5, 0.3, 1.6, 252), SR)


#: Ereignis: (Funktion, wie viele Fassungen, so weit zu hören)
KLAENGE = {
    "item.blunderbuss.fire": ("schuss", schuss, 3, 80), "item.blunderbuss.powder": ("pulver", pulver, 2, 12), "item.blunderbuss.ram": ("stock", stock, 3, 16),
    "item.blunderbuss.cock": ("hahn", hahn, 2, 12), "item.blunderbuss.wet": ("nass", nass, 2, 16),
    "item.blowgun.blow": ("blasen", blasen, 3, 8),
    "item.rapier.raise": ("klinge", klinge, 3, 12), "item.rapier.parry": ("parade", parade, 3, 24), "item.rapier.riposte": ("gegenstoss", gegenstoss, 2, 20),
    "item.battle_staff.whirl": ("wirbel", wirbel, 4, 16), "item.battle_staff.deflect": ("abprall", abprall, 3, 20),
    "item.armor.crack": ("riss", riss, 3, 20), "item.armor.clatter": ("scheppern", scheppern, 3, 16),
}


def alles() -> dict[str, np.ndarray]:
    out = {f"{datei}{i + 1}": fn(i) for datei, fn, zahl, _ in KLAENGE.values() for i in range(zahl)}
    out["todesstoss1"] = todesstoss()
    return out


def eintraege() -> dict[str, dict]:
    e = {name: dict(sounds=[dict(name=f"kingdomsatwar:{ORDNER}/{datei}{i + 1}", attenuation_distance=weit) for i in range(zahl)], subtitle=f"subtitles.kingdomsatwar.{name}")
         for name, (datei, _, zahl, weit) in KLAENGE.items()}
    e["ui.final_blow"] = dict(sounds=[f"kingdomsatwar:{ORDNER}/todesstoss1"])
    return e


def bild(klaenge: dict[str, np.ndarray], ziel: str) -> None:
    from PIL import Image, ImageDraw
    from scipy import signal
    breit, hoch, spalten = 300, 150, 5
    zeilen = (len(klaenge) + spalten - 1) // spalten
    blatt = Image.new("RGB", (breit * spalten, hoch * zeilen), (20, 22, 28))
    z = ImageDraw.Draw(blatt)
    for i, (name, y) in enumerate(klaenge.items()):
        f, t, s = signal.spectrogram(y, SR, nperseg=1024, noverlap=768)
        db = np.clip((10 * np.log10(s + 1e-12) + 95) / 70, 0, 1)
        reihen = np.searchsorted(f, np.geomspace(40, 16000, hoch - 40)).clip(0, len(f) - 1)
        img = Image.fromarray((db[reihen][::-1] * 255).astype(np.uint8)).resize((breit - 8, hoch - 44))
        x0, y0 = i % spalten * breit + 4, i // spalten * hoch + 4
        blatt.paste(Image.merge("RGB", (img, img.point(lambda v: int(v * 0.75)), img.point(lambda v: 40 + v // 4))), (x0, y0 + 14))
        kurve = np.abs(y[:len(y) // (breit - 8) * (breit - 8)].reshape(breit - 8, -1)).max(axis=1)
        for x, a in enumerate(kurve):
            z.line((x0 + x, y0 + hoch - 18 - a * 12, x0 + x, y0 + hoch - 18 + a * 12), fill=(120, 200, 140))
        z.text((x0, y0), f"{name}  {len(y) / SR:.2f}s {peak_db(y):.1f}dB", fill=(230, 230, 230))
    blatt.save(ziel)


def main(argv: list[str]) -> None:
    klaenge = alles()
    if argv and argv[0] == "--bild":
        bild(klaenge, argv[1])
        return
    for name, y in klaenge.items():
        write_ogg(y, SR, WURZEL / "sounds" / ORDNER / f"{name}.ogg", 5.0)
    pfad = WURZEL / "sounds.json"
    daten = json.loads(pfad.read_text(encoding="utf-8"))
    daten.update(eintraege())
    pfad.write_text(json.dumps(dict(sorted(daten.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(len(klaenge), "Klänge,", len(eintraege()), "Einträge")


if __name__ == "__main__":
    main(sys.argv[1:])
