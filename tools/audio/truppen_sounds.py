#!/usr/bin/env python3
"""
Die Klänge der Heere (2.0): Trommeln, Kriegshörner, Klingen, Schilde und der Streitwagen.

  * die Feldtrommel: ein großes Fell, straff mit Seilen gespannt, unten schnarren Darmsaiten; der Wirbel (vom leisen Rollen bis zum
    Schlag, der zum Angriff ruft);
  * das Heerhorn mit drei Signalen, die man auseinanderhalten kann: vorrücken (zwei Töne, der zweite eine Quinte höher), stürmen (drei
    kurze Stöße und ein hoher, langer), zurück (drei Töne, die fallen) – und das hellere Horn des Spähers;
  * Klingen: ein leichtes und ein schweres Sausen, Stahl auf Stahl, wenn einer pariert, Schilde, die sich zum Wall schließen;
  * der Streitwagen: Räder auf hartem Boden (Holz ächzt, die Eisenreifen mahlen, das Geschirr klirrt), die Zügel, die knallen, die Sensen,
    die durch die Luft gehen, und der Bruch (die Achse bricht, ein Rad rollt davon und fällt um).

Alles entsteht aus Rauschen und Tönen (siehe ambience_dsp.py); es werden keine Minecraft-Dateien kopiert. Niemand spricht.

Aufruf (aus dem Projektordner):
    python3 tools/audio/truppen_sounds.py [--preview /pfad] [--only name …]
Ergebnis:
    src/main/resources/assets/kingdomsatwar/sounds/entity/troop/<klang><n>.ogg
    Einträge "entity.troop.*" und "entity.chariot.*" in assets/kingdomsatwar/sounds.json
"""
from __future__ import annotations

import argparse
import json
import sys
import zlib
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))

from ambience_dsp import (apply_room, audible_bass, curve, env_ad, fade_edges, filt, fit_level, rng, room, soft_clip, trim_tail)  # noqa: E402
from creature_sounds import horn  # noqa: E402
from dsp import write_ogg  # noqa: E402
from forge_sounds import anvil_ring, impact, mix_at, thud  # noqa: E402
from hour_warden_sounds import clank, clatter, whoosh  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
OUT = ROOT / "src/main/resources/assets/kingdomsatwar/sounds/entity/troop"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
SR = 44100


def length(dur: float) -> int:
    return int(dur * SR)


def noise(r, dur: float) -> np.ndarray:
    return r.standard_normal(length(dur))


# =====================================================================================
# Trommel
# =====================================================================================

#: die Eigentöne eines runden Fells (zum Grundton) mit ihrer Stärke und wie schnell sie verklingen
SKIN = ((1.0, 1.0, 0.24), (1.59, 0.55, 0.15), (2.14, 0.36, 0.11), (2.30, 0.28, 0.10), (2.65, 0.20, 0.08), (2.92, 0.16, 0.07), (3.60, 0.10, 0.05))


def stroke(r, strength: float = 1.0, f0: float = 88.0, dur: float = 0.62) -> np.ndarray:
    """Ein Schlag: der Schlegel trifft (kurz, dumpf), das Fell schwingt und sinkt dabei im Ton, die Saiten unten schnarren mit."""
    n = length(dur)
    t = np.arange(n) / SR
    bend = 1.0 + 0.22 * strength * np.exp(-t / 0.022)
    y = np.zeros(n)
    for ratio, amp, decay in SKIN:
        phase = 2 * np.pi * np.cumsum(f0 * ratio * bend * (1 + r.uniform(-0.01, 0.01))) / SR
        y += amp * np.sin(phase + r.uniform(0, 6.28)) * np.exp(-t / (decay * (0.8 + 0.4 * strength)))
    y *= np.minimum(1.0, t / 0.0012)
    # der Anschlag des Schlegels
    y += filt(noise(r, dur), "band", [500.0, 3200.0], SR, 2) * env_ad(n, SR, 0.0004, 0.007) * 1.5 * strength
    # die Darmsaiten: Rauschen, das im Takt des Fells an- und abschwillt
    buzz = filt(noise(r, dur), "band", [1700.0, 6200.0], SR, 2) * (0.55 + 0.45 * np.sin(2 * np.pi * f0 * 1.02 * t)) * env_ad(n, SR, 0.004, 0.085)
    return (y + buzz * 0.55 * strength ** 1.3) * curve(n, [(0.0, 1.0), (0.72, 1.0), (1.0, 0.0)])


def drum(seed: int, i: int) -> np.ndarray:
    r = rng(seed)
    y = np.zeros(length(0.75))
    if i == 3:                                                                               # mit Vorschlag
        mix_at(y, stroke(r, 0.45, 92.0, 0.3), 0.0, 0.4)
        mix_at(y, stroke(r, 1.0, 87.0), 0.055, 1.0)
        return y
    mix_at(y, stroke(r, (1.0, 0.86, 0.94)[i], (87.0, 90.0, 85.5)[i]), 0.0, 1.0)
    return y


def drum_roll(seed: int, i: int) -> np.ndarray:
    """Der Wirbel: erst leise und dicht, dann immer stärker, am Ende zwei Schläge."""
    r = rng(seed)
    y = np.zeros(length(2.5))
    t, end = 0.0, 1.5 + 0.15 * i
    while t < end:
        u = t / end
        mix_at(y, stroke(r, 0.32 + 0.5 * u, 90.0 + r.uniform(-2, 2), 0.3), t, 0.16 + 0.62 * u ** 1.6)
        t += 0.066 - 0.014 * u + r.uniform(-0.004, 0.004)
    mix_at(y, stroke(r, 1.0, 87.0), end + 0.05, 1.0)
    mix_at(y, stroke(r, 1.0, 84.0), end + 0.31, 1.15)
    return y


# =====================================================================================
# Hörner
# =====================================================================================

def call(seed: int, base: float, notes, dur: float) -> np.ndarray:
    """Ein Signal: je Ton (Verhältnis zum Grundton, Dauer, Pause danach, Stärke, fällt er am Ende ab?). Zwei Bläser, der zweite etwas später."""
    y = np.zeros(length(dur))
    for voice, (late, tune, loud) in enumerate(((0.0, 1.0, 1.0), (0.035, 0.9935, 0.55))):
        t = late
        for k, (ratio, d, gap, strength, sag) in enumerate(notes):
            m = length(d)
            f = base * tune * ratio * curve(m, [(0.0, 0.93), (min(0.3, 0.05 / d), 1.0), (0.8, 1.0), (1.0, 0.90 if sag else 1.0)])
            t0 = np.arange(m) / SR
            f = f * (1.0 + 0.004 * np.sin(2 * np.pi * 5.2 * t0) * np.clip((t0 - 0.35) * 3, 0, 1))
            a = strength * curve(m, [(0.0, 0.0), (min(0.25, 0.045 / d), 1.0), (0.5, 0.86), (0.86, 0.92), (1.0, 0.0)])
            mix_at(y, horn(f, a, seed + 17 * voice + k), t, loud)
            t += d + gap
    return y


def horn_advance(seed: int, i: int) -> np.ndarray:
    return call(seed, (116.54, 123.47)[i % 2], [(1.0, 0.62, 0.05, 0.9, False), (1.5, 1.5, 0.0, 1.0, True)], 2.6)


def horn_charge(seed: int, i: int) -> np.ndarray:
    return call(seed, (130.81, 138.59)[i % 2], [(1.0, 0.17, 0.05, 0.9, False), (1.0, 0.17, 0.05, 0.9, False), (1.0, 0.17, 0.05, 0.95, False), (2.0, 1.55, 0.0, 1.0, False)], 2.8)


def horn_retreat(seed: int, i: int) -> np.ndarray:
    return call(seed, 116.54, [(1.5, 0.5, 0.05, 1.0, False), (1.25, 0.5, 0.05, 0.9, False), (1.0, 1.7, 0.0, 0.85, True)], 3.2)


def horn_scout(seed: int, i: int) -> np.ndarray:
    return call(seed, 207.65, [(1.0, 0.24, 0.05, 0.9, False), (1.5, 0.95, 0.0, 1.0, True)], 1.7)


# =====================================================================================
# Klingen und Schilde
# =====================================================================================

def swing(seed: int, i: int) -> np.ndarray:
    r = rng(seed)
    y = np.zeros(length(0.45))
    mix_at(y, whoosh(r, 0.26, 900.0 + 130.0 * i, 420.0, 1.2, 0.55), 0.0, 1.0)
    mix_at(y, whoosh(r, 0.22, 3200.0 + 300.0 * i, 1500.0, 1.5, 0.55), 0.02, 0.35)
    return y


def swing_heavy(seed: int, i: int) -> np.ndarray:
    r = rng(seed)
    y = np.zeros(length(0.7))
    mix_at(y, whoosh(r, 0.44, 430.0 + 45.0 * i, 170.0, 1.1, 0.6), 0.0, 1.0)
    mix_at(y, whoosh(r, 0.38, 1500.0 + 150.0 * i, 620.0, 1.4, 0.58), 0.03, 0.4)
    mix_at(y, whoosh(r, 0.3, 4200.0, 2200.0, 1.6, 0.6), 0.08, 0.10)
    return y


def clash(seed: int, i: int) -> np.ndarray:
    """Stahl auf Stahl: ein harter Schlag, die Klingen singen nach, eine Schneide schabt an der anderen entlang."""
    r = rng(seed)
    y = np.zeros(length(0.95))
    f = (1180.0, 1320.0, 1020.0, 1470.0)[i % 4]
    mix_at(y, impact(length(0.12), seed + 1, 900.0, 7000.0, 0.012), 0.0, 1.0)
    mix_at(y, anvil_ring(f, 0.8, seed + 2, decay=0.20), 0.0, 0.42)
    mix_at(y, anvil_ring(f * 1.31, 0.6, seed + 3, decay=0.13), 0.004, 0.28)
    n = length(0.17)
    scrape = filt(r.standard_normal(n), "band", [2600.0, 7800.0], SR, 2) * curve(n, [(0.0, 0.0), (0.2, 1.0), (1.0, 0.0)])
    mix_at(y, scrape * (0.7 + 0.3 * np.sin(2 * np.pi * 95.0 * np.arange(n) / SR)), 0.02, 0.22)
    return y * curve(len(y), [(0.0, 1.0), (0.45, 1.0), (0.80, 0.0), (1.0, 0.0)])


def shields(seed: int, i: int) -> np.ndarray:
    """Der Wall schließt sich: viele Schilde schlagen dicht nacheinander aneinander, Holz mit Eisenrand."""
    r = rng(seed)
    y = np.zeros(length(1.3))
    times = np.sort(np.concatenate([[0.0], r.uniform(0.02, 0.40, 8), [0.50]]))
    for k, t in enumerate(times):
        last = k == len(times) - 1
        g = 1.0 if last else r.uniform(0.4, 0.8)
        mix_at(y, thud(length(0.22), r.uniform(150.0, 210.0), 90.0, 0.055), t, g * 0.9)
        mix_at(y, impact(length(0.12), seed + 5 * k, 420.0, 2600.0, 0.016), t, g * 0.8)
        mix_at(y, clank(r, r.uniform(900.0, 1700.0), 0.25, 0.05, 0.6), t + 0.002, g * 0.20)
    return y


# =====================================================================================
# Der Streitwagen
# =====================================================================================

def roll(seed: int, i: int) -> np.ndarray:
    """Räder in voller Fahrt: das Poltern über Steine, die mahlenden Reifen, ächzendes Holz, klirrendes Geschirr."""
    r = rng(seed)
    dur = 1.1
    n = length(dur)
    t = np.arange(n) / SR
    rumble = filt(r.standard_normal(n), "band", [45.0, 190.0], SR, 2) * 1.5
    grind = filt(r.standard_normal(n), "band", [700.0, 2600.0], SR, 2) * (0.6 + 0.4 * np.sin(2 * np.pi * 9.0 * t + i)) * 0.20
    y = rumble * (0.75 + 0.25 * np.sin(2 * np.pi * 7.0 * t + i * 2.0)) + grind
    for _ in range(7):
        at = r.uniform(0.0, dur - 0.2)
        mix_at(y, thud(length(0.18), r.uniform(95.0, 150.0), 60.0, 0.05), at, r.uniform(0.5, 1.0))
        mix_at(y, impact(length(0.1), int(r.integers(1, 99999)), 260.0, 1500.0, 0.014), at, r.uniform(0.3, 0.6))
    # das Holz ächzt: ein schmales, stotterndes Knarren
    m = length(0.32)
    creak = filt((r.random(m) < 0.012).astype(float) * r.standard_normal(m) * 6.0, "band", [420.0, 1300.0], SR, 2) * curve(m, [(0.0, 0.0), (0.3, 1.0), (1.0, 0.0)])
    mix_at(y, creak, r.uniform(0.1, 0.6), 0.9)
    for _ in range(5):
        mix_at(y, clank(r, r.uniform(2400.0, 4600.0), 0.08, 0.02, 0.6), r.uniform(0.0, dur - 0.1), r.uniform(0.05, 0.12))
    return y * curve(n, [(0.0, 0.0), (0.12, 1.0), (0.82, 1.0), (1.0, 0.0)])


def crash(seed: int, i: int) -> np.ndarray:
    """Der Bruch: Die Achse bricht mit einem Knall, der Wagen schlägt auf, Bretter splittern, ein Rad rollt davon und kippt klirrend um."""
    r = rng(seed)
    y = np.zeros(length(3.2))
    mix_at(y, impact(length(0.25), seed + 1, 240.0, 5200.0, 0.022), 0.0, 1.2)
    mix_at(y, thud(length(0.7), 120.0, 38.0, 0.20), 0.05, 1.1)
    for k in range(16):
        at = 0.02 + r.exponential(0.16)
        mix_at(y, impact(length(0.14), seed + 30 + k, r.uniform(280.0, 700.0), r.uniform(1800.0, 4200.0), r.uniform(0.008, 0.028)), min(at, 1.1), r.uniform(0.25, 0.8))
        mix_at(y, thud(length(0.16), r.uniform(150.0, 320.0), 100.0, 0.03), min(at, 1.1), r.uniform(0.15, 0.5))
    mix_at(y, clatter(r, 1.0, 10, 700.0, 2200.0), 0.12, 0.5)
    # das Rad: rollt, eiert immer schneller, liegt
    t, gap = 0.75, 0.24
    while gap > 0.028:
        mix_at(y, thud(length(0.14), 170.0, 105.0, 0.032), t, 0.35 + gap)
        mix_at(y, clank(r, 820.0 + r.uniform(-60, 60), 0.2, 0.045, 0.5), t, 0.16 + 0.4 * gap)
        t += gap
        gap *= 0.84
    return y


def scythe(seed: int, i: int) -> np.ndarray:
    """Die Sensen an den Naben: zwei Klingen gehen durch die Luft, dann der Schnitt."""
    r = rng(seed)
    y = np.zeros(length(0.6))
    mix_at(y, whoosh(r, 0.18, 2600.0 + 220.0 * i, 1100.0, 1.4, 0.5), 0.0, 0.8)
    mix_at(y, whoosh(r, 0.18, 2900.0 + 220.0 * i, 1300.0, 1.4, 0.5), 0.10, 0.8)
    n = length(0.2)
    cut = filt(r.standard_normal(n), "band", [1500.0, 6800.0], SR, 2) * curve(n, [(0.0, 0.0), (0.06, 1.0), (0.3, 0.45), (1.0, 0.0)])
    mix_at(y, cut, 0.15, 0.75)
    mix_at(y, anvil_ring(1750.0 + 90.0 * i, 0.35, seed + 4, decay=0.09), 0.15, 0.16)
    return y


def reins(seed: int, i: int) -> np.ndarray:
    """Die Zügel knallen auf die Rücken: zwei Lederriemen, kurz nacheinander, ein Ring klingt."""
    r = rng(seed)
    y = np.zeros(length(0.45))
    for k, at in enumerate((0.05, 0.085 + 0.02 * i)):
        mix_at(y, impact(length(0.09), seed + k, 700.0, 6500.0, 0.009), at, 1.0 - 0.25 * k)
        mix_at(y, impact(length(0.12), seed + 9 + k, 180.0, 900.0, 0.022), at, 0.6)
    mix_at(y, whoosh(r, 0.09, 1400.0, 2800.0, 1.3, 0.8), 0.0, 0.3)
    mix_at(y, clank(r, 3100.0, 0.14, 0.03, 0.6), 0.09, 0.12)
    return y


# Name: (Funktion, Varianten, Raum (Nachhall s, Anteil), Ziel-Pegel dBFS)
SYNTH = {
    "drum": (drum, 4, (0.9, 0.14), -15.0),
    "drum_roll": (drum_roll, 2, (1.2, 0.2), -14.0),
    "horn_advance": (horn_advance, 2, (2.6, 0.38), -13.5),
    "horn_charge": (horn_charge, 2, (2.6, 0.38), -13.0),
    "horn_retreat": (horn_retreat, 1, (2.8, 0.42), -14.0),
    "horn_scout": (horn_scout, 1, (2.4, 0.36), -14.5),
    "swing": (swing, 3, (0.5, 0.08), -21.0),
    "swing_heavy": (swing_heavy, 3, (0.6, 0.10), -18.5),
    "clash": (clash, 4, (0.8, 0.14), -17.0),
    "shields": (shields, 2, (0.9, 0.16), -15.5),
    "chariot_roll": (roll, 3, (0.5, 0.08), -19.0),
    "chariot_crash": (crash, 2, (1.0, 0.18), -13.5),
    "chariot_scythe": (scythe, 3, (0.5, 0.08), -17.5),
    "chariot_reins": (reins, 2, (0.6, 0.12), -18.0),
}

# Ereignis: (Klang, Reichweite)
EVENTS = {
    "entity.troop.drum": ("drum", 40), "entity.troop.drum_roll": ("drum_roll", 56), "entity.troop.horn_advance": ("horn_advance", 80),
    "entity.troop.horn_charge": ("horn_charge", 88), "entity.troop.horn_retreat": ("horn_retreat", 88), "entity.troop.horn_scout": ("horn_scout", 72),
    "entity.troop.swing": ("swing", 16), "entity.troop.swing_heavy": ("swing_heavy", 20), "entity.troop.clash": ("clash", 24),
    "entity.troop.shields": ("shields", 32), "entity.chariot.roll": ("chariot_roll", 28), "entity.chariot.crash": ("chariot_crash", 48),
    "entity.chariot.scythe": ("chariot_scythe", 24), "entity.chariot.reins": ("chariot_reins", 24),
}

# sehr tiefe Klänge bekommen Obertöne ihres Basses, damit man sie auch auf kleinen Lautsprechern hört
AUDIBLE = {"drum", "drum_roll", "chariot_roll", "chariot_crash", "shields"}


def files_of(name: str) -> list[str]:
    return [f"kingdomsatwar:entity/troop/{name}{i + 1}" for i in range(SYNTH[name][1])]


def render(name: str, preview: Path | None) -> list[str]:
    fn, count, space, level = SYNTH[name]
    for i in range(count):
        x = fn(20260 + i * 37 + zlib.crc32(name.encode()) % 997, i)
        x = apply_room(x, room(SR, space[0], 3100 + i, stereo=False, damping=6000), space[1])
        x = fade_edges(trim_tail(x, SR, -55.0), SR, 0.001, 0.06)
        if name in AUDIBLE:
            x = audible_bass(x, SR)
        x = soft_clip(fit_level(x, level, -2.0))
        write_ogg(x.astype(np.float32), SR, OUT / f"{name}{i + 1}.ogg", quality=5.0)
        if preview is not None:
            from ambience import spectrogram
            spectrogram(x, SR, preview / f"{name}{i + 1}.png", f"{name}{i + 1}")
    print(f"  {name}: {count} Varianten")
    return files_of(name)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--preview", type=Path, help="Ordner für Spektrogramme")
    ap.add_argument("--only", nargs="*", help="nur diese Klänge neu erzeugen (die übrigen Dateien bleiben)")
    args = ap.parse_args()
    if args.preview:
        args.preview.mkdir(parents=True, exist_ok=True)
    OUT.mkdir(parents=True, exist_ok=True)
    rendered = {name: render(name, args.preview) if not args.only or name in args.only else files_of(name) for name in SYNTH}
    events = {}
    for key, (name, reach) in EVENTS.items():
        entries = [{"name": f, "attenuation_distance": reach} for f in rendered[name]]
        events[key] = {"sounds": entries, "subtitle": f"subtitles.kingdomsatwar.{key}"}
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8")) if SOUNDS_JSON.exists() else {}
    data.update(events)
    SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(events)} Klangereignisse geschrieben")


if __name__ == "__main__":
    main()
