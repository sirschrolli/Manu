#!/usr/bin/env python3
"""
Misst ein gesungenes Lied: bewerten.py ID LIED.wav ORDNER

Trennt den Gesang vom Orchester (Demucs), lässt den Gesang aufschreiben (Whisper) und vergleicht ihn mit dem Text, schätzt Tempo und
Tonart, misst Lautheit und Spitzen und fragt ein Netz nach der Klangqualität (Audiobox Aesthetics). Ergebnis: ORDNER/bericht_ID.json,
dazu Hörprobe (mp3), das Lied und seine vier Spuren (flac).
"""
import json
import pathlib
import re
import subprocess
import sys

import numpy as np
import soundfile as sf

kennung, datei, ordner = sys.argv[1], pathlib.Path(sys.argv[2]), pathlib.Path(sys.argv[3])
hier = pathlib.Path(__file__).resolve().parent
job = next(j for j in json.loads((hier / "auftrag.json").read_text(encoding="utf-8"))["jobs"] if j["id"] == kennung)
ordner.mkdir(parents=True, exist_ok=True)
bericht = {"id": kennung, **job}

x, sr = sf.read(datei, dtype="float32", always_2d=True)
bericht["sekunden"] = round(len(x) / sr, 1)
bericht["rate"] = sr
try:
    import pyloudnorm
    bericht["lufs"] = round(float(pyloudnorm.Meter(sr).integrated_loudness(x)), 1)
except Exception as fehler:  # noqa: BLE001
    bericht["lufs_fehler"] = repr(fehler)
bericht["spitze_db"] = round(float(20 * np.log10(np.abs(x).max() + 1e-9)), 2)
bericht["uebersteuert"] = int((np.abs(x) > 0.999).sum())

# Spuren trennen
subprocess.run([sys.executable, "-m", "demucs", "-n", "htdemucs", "-d", "cpu", "-j", "2", "-o", str(ordner / "spuren"), str(datei)], check=False)
spuren = next(iter((ordner / "spuren").glob("htdemucs/*")), None)
gesang = spuren / "vocals.wav" if spuren else datei

# aufschreiben und vergleichen
soll_zeilen = [z.strip() for z in (hier / f"text_{job['sprache']}.txt").read_text(encoding="utf-8").splitlines()
               if z.strip() and not z.startswith("[")]


def woerter(text: str) -> list[str]:
    return re.sub(r"[^\wäöüß' ]+", " ", text.lower().replace("’", "'")).split()


def abstand(a: list, b: list) -> int:
    zeile = list(range(len(b) + 1))
    for i, p in enumerate(a, 1):
        vor, zeile[0] = zeile[0], i
        for j, q in enumerate(b, 1):
            vor, zeile[j] = zeile[j], min(zeile[j] + 1, zeile[j - 1] + 1, vor + (p != q))
    return zeile[-1]


try:
    from faster_whisper import WhisperModel
    modell = WhisperModel("large-v3", device="cpu", compute_type="int8", cpu_threads=4)
    stuecke, _ = modell.transcribe(str(gesang), language=job["sprache"], word_timestamps=True, beam_size=5, vad_filter=False,
                                   condition_on_previous_text=False)
    worte, text = [], []
    for s in stuecke:
        text.append({"von": round(s.start, 2), "bis": round(s.end, 2), "text": s.text.strip()})
        for w in s.words or []:
            worte.append([round(w.start, 2), round(w.end, 2), w.word.strip(), round(w.probability, 2)])
    ist = woerter(" ".join(t["text"] for t in text))
    soll = woerter(" ".join(soll_zeilen))
    bericht["wortfehler"] = round(abstand(soll, ist) / max(1, len(soll)), 3)
    bericht["zeichenfehler"] = round(abstand(list(" ".join(soll)), list(" ".join(ist))) / max(1, len(" ".join(soll))), 3)
    bericht["gehoert"] = text
    bericht["worte"] = worte
except Exception as fehler:  # noqa: BLE001
    bericht["whisper_fehler"] = repr(fehler)

# Tempo und Tonart
try:
    import librosa
    y = librosa.to_mono(x.T)
    y = librosa.resample(y, orig_sr=sr, target_sr=22050)
    tempo, schlaege = librosa.beat.beat_track(y=y, sr=22050)
    bericht["tempo"] = round(float(np.atleast_1d(tempo)[0]), 1)
    bericht["schlaege"] = [round(float(t), 2) for t in librosa.frames_to_time(schlaege, sr=22050)]
    chroma = librosa.feature.chroma_cqt(y=librosa.effects.harmonic(y), sr=22050).mean(axis=1)
    dur = np.array([6.35, 2.23, 3.48, 2.33, 4.38, 4.09, 2.52, 5.19, 2.39, 3.66, 2.29, 2.88])
    moll = np.array([6.33, 2.68, 3.52, 5.38, 2.60, 3.53, 2.54, 4.75, 3.98, 2.69, 3.34, 3.17])
    namen = ["C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"]
    werte = [(float(np.corrcoef(np.roll(p, k), chroma)[0, 1]), f"{namen[k]} {n}") for k in range(12) for p, n in ((dur, "Dur"), (moll, "Moll"))]
    bericht["tonart"] = [f"{n} ({w:.2f})" for w, n in sorted(werte, reverse=True)[:3]]
except Exception as fehler:  # noqa: BLE001
    bericht["librosa_fehler"] = repr(fehler)

# Klangqualität (je 10 Sekunden und im Mittel)
try:
    from audiobox_aesthetics.infer import initialize_predictor
    netz = initialize_predictor()
    teile = []
    for von in range(0, int(len(x) / sr) - 9, 10):
        pfad = ordner / f"teil_{von}.wav"
        sf.write(pfad, x[von * sr:(von + 10) * sr], sr)
        teile.append({"path": str(pfad)})
    werte = []
    for i in range(0, len(teile), 4):
        werte += netz.forward(teile[i:i + 4])
    for t in teile:
        pathlib.Path(t["path"]).unlink()
    bericht["klang"] = {k: round(float(np.mean([w[k] for w in werte])), 2) for k in werte[0]}
    bericht["klang_verlauf"] = [{k: round(float(v), 2) for k, v in w.items()} for w in werte]
except Exception as fehler:  # noqa: BLE001
    bericht["klang_fehler"] = repr(fehler)

# wie laut der Gesang gegen das Orchester steht (je Sekunde)
if spuren:
    v, vr = sf.read(spuren / "vocals.wav", dtype="float32", always_2d=True)
    n = len(v) // vr
    rms = lambda z: [round(float(20 * np.log10(np.sqrt(np.mean(z[i * vr:(i + 1) * vr] ** 2)) + 1e-6)), 1) for i in range(n)]  # noqa: E731
    bericht["gesang_db"] = rms(v)
    m = sum(sf.read(spuren / f"{s}.wav", dtype="float32", always_2d=True)[0] for s in ("drums", "bass", "other"))
    bericht["orchester_db"] = rms(m)

(ordner / f"bericht_{kennung}.json").write_text(json.dumps(bericht, ensure_ascii=False, indent=1), encoding="utf-8")
subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(datei), "-c:a", "libmp3lame", "-b:a", "192k", str(ordner / f"lied_{kennung}.mp3")], check=True)
voll = ordner / "voll"
voll.mkdir(exist_ok=True)
subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(datei), "-c:a", "flac", str(voll / f"lied_{kennung}.flac")], check=True)
if spuren:
    for s in ("vocals", "drums", "bass", "other"):
        subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", str(spuren / f"{s}.wav"), "-c:a", "flac", str(voll / f"{kennung}_{s}.flac")], check=True)
print(json.dumps({k: v for k, v in bericht.items() if k not in ("worte", "schlaege", "klang_verlauf", "gesang_db", "orchester_db")},
                 ensure_ascii=False, indent=1))
