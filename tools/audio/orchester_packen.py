"""Verdichtet die freien Orchester-Aufnahmen (VSCO 2 CE und VCSL, beide CC0) zu kleinen FLAC-Dateien mit einem Verzeichnis:
orchester_packen.py QUELLE ZIEL REGELN(vsco|vcsl)
Je Aufnahme: Stille am Anfang weg, lange Töne gekürzt, Tonhöhe nachgemessen (die Oktave im Namen ist je Quelle anders gezählt)."""
import json
import re
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy import signal

SR = 44100
NOTE = {"C": 0, "C#": 1, "Db": 1, "D": 2, "D#": 3, "Eb": 3, "E": 4, "F": 5, "F#": 6, "Gb": 6, "G": 7, "G#": 8, "Ab": 8, "A": 9, "A#": 10, "Bb": 10, "B": 11}

# Ordner -> (Instrument, Spielart, gestimmt?, längste Dauer in Sekunden)
VSCO = {
    "Strings/Violin Section/susVib": ("violins", "sus", True, 8.0), "Strings/Violin Section/Spic": ("violins", "spic", True, 1.2),
    "Strings/Violin Section/Trem": ("violins", "trem", True, 7.0), "Strings/Violin Section/Pizz": ("violins", "pizz", True, 1.8),
    "Strings/Viola Section/susvib": ("violas", "sus", True, 8.0), "Strings/Viola Section/spic": ("violas", "spic", True, 1.2),
    "Strings/Viola Section/trem": ("violas", "trem", True, 7.0),
    "Strings/Cello Section/susvib": ("celli", "sus", True, 8.0), "Strings/Cello Section/spic": ("celli", "spic", True, 1.4),
    "Strings/Cello Section/trem": ("celli", "trem", True, 7.0), "Strings/Cello Section/pizzT": ("celli", "pizz", True, 2.2),
    "Strings/Solo Contrabass/SusVib": ("bass", "sus", True, 8.0), "Strings/Solo Contrabass/Spic": ("bass", "spic", True, 1.6),
    "Strings/Solo Contrabass/Trem": ("bass", "trem", True, 7.0), "Strings/Solo Violin/Arco Vib": ("violin", "sus", True, 8.0),
    "Brass/F Horn/sus": ("horn", "sus", True, 7.0), "Brass/F Horn/stac": ("horn", "stac", True, 1.6),
    "Brass/Trumpet/sus": ("trumpet", "sus", True, 7.0), "Brass/Trumpet/stac": ("trumpet", "stac", True, 1.4),
    "Brass/Tenor Trombone/sus": ("trombone", "sus", True, 7.0), "Brass/Tenor Trombone/stac": ("trombone", "stac", True, 1.6),
    "Brass/Tuba/sus": ("tuba", "sus", True, 7.0), "Brass/Tuba/stac": ("tuba", "stac", True, 1.6),
    "Woodwinds/Flute/susvib": ("flute", "sus", True, 7.0), "Woodwinds/Oboe/Vib": ("oboe", "sus", True, 7.0),
    "Percussion/Timpani": ("timpani", "hit", True, 6.0), "Percussion": ("bassdrum", "hit", False, 6.0),
    "VSCO 1 Percussion/drums/bass": ("bassdrum1", "hit", False, 6.0), "VSCO 1 Percussion/drums/tenor": ("tenordrum", "hit", False, 3.0),
    "VSCO 1 Percussion/drums/other": ("drums", "hit", False, 4.0), "VSCO 1 Percussion/drums/snare": ("snare", "hit", False, 2.5),
    "VSCO 1 Percussion/varMetal/Gong": ("gong", "hit", False, 14.0), "VSCO 1 Percussion/varMetal/Cymbals": ("cymbal", "hit", False, 10.0),
}
VCSL = {
    "Membranophones/Struck Membranophones/Timpani 2": ("timpani2", "hit", True, 6.0),
    "Membranophones/Struck Membranophones/Bass Drum 2": ("bassdrum2", "hit", False, 7.0),
    "Membranophones/Struck Membranophones/Bass Drum 3 - Legacy": ("bassdrum3", "hit", False, 7.0),
    "Membranophones/Struck Membranophones/Tom 1": ("tom1", "hit", False, 3.0), "Membranophones/Struck Membranophones/Tom 2": ("tom2", "hit", False, 3.0),
    "Membranophones/Struck Membranophones/Frame Drum": ("framedrum", "hit", False, 3.0),
    "Chordophones/Composite Chordophones/Concert Harp": ("harp", "pluck", True, 6.0),
    "Idiophones/Struck Idiophones/Tubular Bells 2": ("tubular", "hit", True, 9.0),
    "Idiophones/Struck Idiophones/Glockenspiel": ("glock", "hit", True, 4.0),
    "Idiophones/Struck Idiophones/Suspended Cymbal 1": ("suscymbal", "hit", False, 9.0),
    "Idiophones/Struck Idiophones/Clash Cymbals 1": ("clash", "hit", False, 8.0),
    "Idiophones/Struck Idiophones/Gong 1": ("gong1", "hit", False, 14.0),
    "Chordophones/Zithers/Grand Piano, Steinway B": ("piano", "hit", True, 9.0),
    "Aerophones/Edge-blown Aerophones/Pipe Organ": ("organ", "sus", True, 7.0),
}


def grundton(x: np.ndarray, nominal: int) -> tuple[float, float]:
    """Misst die Tonhöhe nahe der Note aus dem Namen; auch eine Oktave darüber und darunter kommt in Frage."""
    m = x.mean(axis=1)
    a = min(len(m) // 3, int(0.35 * SR))
    y = m[a:a + int(1.6 * SR)]
    if len(y) < 4096:
        y = m[int(0.02 * SR):]
    n = 1 << 18
    s = np.abs(np.fft.rfft(y * np.hanning(len(y)), n))
    f = np.fft.rfftfreq(n, 1 / SR)
    s = np.log1p(s / (np.median(s) + 1e-9))
    beste = (-1.0, 0.0)
    for okt in (-12, 0, 12, 24):
        f0 = 440.0 * 2 ** ((nominal + okt - 69) / 12)
        for cent in range(-60, 61, 4):
            g = f0 * 2 ** (cent / 1200)
            wert = 0.0
            for h in range(1, 9):
                if g * h > 9000:
                    break
                i = int(round(g * h * n / SR))
                wert += s[max(0, i - 2):i + 3].max() / h ** 0.35
                # Unterton-Strafe: Energie genau zwischen den Teiltönen spricht für eine Oktave tiefer
                k = int(round(g * (h - 0.5) * n / SR))
                wert -= 0.55 * s[max(0, k - 2):k + 3].max() / h ** 0.35
            if wert > beste[0]:
                beste = (wert, g)
    return beste[1], beste[0]


def eine(args):
    pfad, instr, art, gestimmt, laenge, ziel, nr = args
    try:
        x, sr = sf.read(pfad, dtype="float32", always_2d=True)
    except Exception as e:  # noqa: BLE001
        return {"fehler": f"{pfad}: {e}"}
    if sr != SR:
        x = signal.resample_poly(x, SR, sr, axis=0).astype(np.float32)
    if x.shape[1] > 2:
        x = x[:, :2]
    spitze = float(np.abs(x).max())
    if spitze < 1e-4 or len(x) < 500:
        return None
    laut = np.abs(x).max(axis=1)
    an = int(np.argmax(laut > spitze * (0.02 if art != "sus" else 0.012)))
    x = x[max(0, an - int(0.004 * SR)):]
    n = int(laenge * SR)
    if len(x) > n:
        x = x[:n]
        f = int(0.25 * SR)
        x[-f:] *= np.linspace(1, 0, f)[:, None]
    name = Path(pfad).stem
    e = {"instr": instr, "art": art, "name": name}
    v = re.search(r"_v(\d)|_vl(\d)", name)
    e["v"] = int(next(g for g in v.groups() if g)) if v else 0
    if gestimmt:
        note = re.findall(r"(?<![A-Za-z])([A-G][#b]?)(\d)(?!\d)", name)
        if note:
            nominal = 12 * (int(note[-1][1]) + 2) + NOTE[note[-1][0]]
        elif "impani" in name:
            nominal = 48
        else:
            return {"fehler": f"ohne Note: {name}"}
        f0, guete = grundton(x, nominal)
        e.update(nominal=nominal, midi=round(69 + 12 * float(np.log2(f0 / 440.0)), 3), guete=round(guete, 1))
    kern = x[int(0.05 * SR):int(1.2 * SR)] if len(x) > int(0.3 * SR) else x
    e["rms"] = round(float(20 * np.log10(np.sqrt(np.mean(kern ** 2)) + 1e-9)), 1)
    e["spitze"] = round(float(20 * np.log10(np.abs(x).max() + 1e-9)), 1)
    e["dauer"] = round(len(x) / SR, 2)
    datei = f"{instr}_{art}_{nr:04d}.flac"
    x = x / max(1e-6, float(np.abs(x).max())) * 0.97
    e["faktor"] = round(spitze, 5)
    sf.write(Path(ziel) / datei, x, SR, subtype="PCM_16")
    e["datei"] = datei
    return e


if __name__ == "__main__":
    quelle, ziel, regeln = Path(sys.argv[1]), Path(sys.argv[2]), {"vsco": VSCO, "vcsl": VCSL}[sys.argv[3]]
    ziel.mkdir(parents=True, exist_ok=True)
    arbeit = []
    for ordner, (instr, art, gestimmt, laenge) in regeln.items():
        dateien = sorted((quelle / ordner).glob("*.wav")) if ordner == "Percussion" or ordner.endswith("Timpani 2") else sorted((quelle / ordner).rglob("*.wav"))
        for i, p in enumerate(dateien):
            if instr == "piano" and "_vl2_" in p.name:
                continue
            arbeit.append((str(p), instr, art, gestimmt, laenge, str(ziel), i))
    print(len(arbeit), "Aufnahmen")
    with ProcessPoolExecutor(2) as pool:
        alle = [e for e in pool.map(eine, arbeit, chunksize=8) if e]
    fehler = [e["fehler"] for e in alle if "fehler" in e]
    gut = [e for e in alle if "fehler" not in e]
    json.dump(gut, open(ziel / f"verzeichnis_{sys.argv[3]}.json", "w"), indent=0)
    print(len(gut), "gut,", len(fehler), "nicht:", fehler[:8])
