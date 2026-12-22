"""Sucht in den frei gespendeten Aufnahmen von Thorsten Müller (Thorsten-Voice, CC0: ausdrücklich für künstliche Stimmen gespendet) die
Sätze, die am ehesten nach einem Erzähler klingen: tief, ruhig, lebendig. Ergebnis in ORDNER:
  kurz.wav/.txt   ein Satz (8–13 s)            lang.wav/.txt   drei Sätze (rund 25–35 s)
  tief.wav/.txt   „lang“ wie ein Tonband langsamer abgespielt: ein größerer, älterer Mann, aber jede Schwingung echt
  mensch_*.wav    zufällige echte Aufnahmen, um die Messwerte eines Menschen zu kennen; statistik.json"""
import io, json, random, sys
from pathlib import Path
import numpy as np, soundfile as sf, parselmouth, pyarrow.parquet as pq
from huggingface_hub import HfApi, hf_hub_download
from scipy import signal

aus = Path(sys.argv[1]); aus.mkdir(parents=True, exist_ok=True)
REPO = "Thorsten-Voice/TV-44kHz-Full"
alle = sorted(f for f in HfApi().list_repo_files(REPO, repo_type="dataset") if f.endswith(".parquet"))
print(alle)


def werte(x, sr):
    s = parselmouth.Sound(x, sampling_frequency=sr)
    f = s.to_pitch_ac(time_step=0.01, pitch_floor=50, pitch_ceiling=320).selected_array["frequency"]; v = f[f > 0]
    if len(v) < 40:
        return None
    pp = parselmouth.praat.call(s, "To PointProcess (periodic, cc)", 50, 320)
    h = s.to_harmonicity_cc(time_step=0.01, minimum_pitch=50).values
    st = 12 * np.log2(v / np.median(v))
    return dict(f0=float(np.median(v)), umfang=float(np.percentile(st, 95) - np.percentile(st, 5)), hnr=float(np.mean(h[h > -100])),
                jitter=100 * parselmouth.praat.call(pp, "Get jitter (local)", 0, 0, 0.0001, 0.02, 1.3))


def lesen(datei, menge, filt):
    pfad = hf_hub_download(REPO, datei, repo_type="dataset")
    t = pq.ParquetFile(pfad); print(datei, t.metadata.num_rows, t.schema_arrow.names, flush=True)
    raus = []
    for gruppe in t.iter_batches(batch_size=64):
        for z in gruppe.to_pylist():
            if not filt(z):
                continue
            x, sr = sf.read(io.BytesIO(z["audio"]["bytes"]), dtype="float64")
            x = x if x.ndim == 1 else x[:, 0]
            w = werte(x, sr)
            if w:
                raus.append((z, x, sr, w))
            if len(raus) >= menge:
                return raus
    return raus


neutral = [f for f in alle if "2022.10" in f] or alle
saetze = []
for f in neutral[:2]:
    saetze += lesen(f, 450, lambda z: 6.0 <= float(z["durationSeconds"]) <= 13.5 and z["text"].strip()[-1:] in ".!" and not any(c.isdigit() for c in z["text"]))
gefuehl = []
for f in [f for f in alle if "Emotional" in f][:2]:
    gefuehl += lesen(f, 400, lambda z: str(z.get("style", "")).lower() in ("neutral", "whisper", "sleepy", "whispering"))
stat = {k: [round(float(np.percentile([s[3][k] for s in saetze], p)), 2) for p in (10, 50, 90)] for k in ("f0", "umfang", "hnr", "jitter")}
print("Mensch (10/50/90 %):", stat, "aus", len(saetze), "Sätzen;", len(gefuehl), "andere")
cps = np.array([len(s[0]["text"]) / float(s[0]["durationSeconds"]) for s in saetze])
f0 = np.array([s[3]["f0"] for s in saetze]); um = np.array([s[3]["umfang"] for s in saetze])
# ruhig und tief, aber mit Bewegung in der Stimme
punkte = -(f0 - f0.mean()) / f0.std() - 0.8 * (cps - cps.mean()) / cps.std() + 0.5 * (um - um.mean()) / um.std()
wahl = [saetze[i] for i in np.argsort(-punkte)[:12]]
for z, x, sr, w in wahl:
    print(round(w["f0"]), round(w["umfang"], 1), round(w["hnr"], 1), round(len(z["text"]) / float(z["durationSeconds"]), 1), z["text"])
sr = wahl[0][2]
kurz = max(wahl[:6], key=lambda s: len(s[1]) if len(s[1]) <= 13 * sr else 0)
sf.write(aus / "kurz.wav", kurz[1], sr); (aus / "kurz.txt").write_text(kurz[0]["text"], encoding="utf-8")
stille = np.zeros(int(0.45 * sr))
lang = np.concatenate([np.concatenate([s[1] / np.abs(s[1]).max() * 0.7, stille]) for s in wahl[:3]])
text = " ".join(s[0]["text"].strip() for s in wahl[:3])
sf.write(aus / "lang.wav", lang, sr); (aus / "lang.txt").write_text(text, encoding="utf-8")
tief = signal.resample_poly(lang, 100, 89)          # zwei Halbtöne tiefer und entsprechend langsamer
sf.write(aus / "tief.wav", tief, sr); (aus / "tief.txt").write_text(text, encoding="utf-8")
k = signal.resample_poly(kurz[1], 100, 89); sf.write(aus / "kurztief.wav", k, sr); (aus / "kurztief.txt").write_text(kurz[0]["text"], encoding="utf-8")
random.seed(3)
for n, s in enumerate(random.sample(saetze, 8)):
    sf.write(aus / f"mensch_{n}.wav", s[1], s[2]); (aus / f"mensch_{n}.txt").write_text(s[0]["text"], encoding="utf-8")
json.dump({"mensch": stat, "kurz": kurz[0]["text"], "lang": text}, open(aus / "statistik.json", "w"), ensure_ascii=False, indent=1)
