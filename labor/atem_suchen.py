"""Sucht echte Atemzüge in den frei gespendeten Aufnahmen von Thorsten Müller (Thorsten-Voice, CC0) – der künstliche Erzähler holt
zwischen den Sätzen nie Luft, das hört man. atem_suchen.py AUSGABE [DATEIEN]"""
import io, json, sys
from pathlib import Path
import numpy as np, soundfile as sf, parselmouth, pyarrow.parquet as pq
from huggingface_hub import HfApi, hf_hub_download
from scipy import signal

aus = Path(sys.argv[1]); aus.mkdir(parents=True, exist_ok=True)
REPO = "Thorsten-Voice/TV-44kHz-Full"
alle = sorted(f for f in HfApi().list_repo_files(REPO, repo_type="dataset") if f.endswith(".parquet"))
print(alle, flush=True)
funde = []


def suche(x, sr, name):
    h = int(0.01 * sr); n = len(x) // h
    if n < 60:
        return
    e = 20 * np.log10(np.sqrt((x[:n * h].reshape(n, h) ** 2).mean(1)) + 1e-7)
    laut = np.percentile(e, 90); boden = np.percentile(e, 3)
    p = parselmouth.Sound(x, sampling_frequency=sr).to_pitch_ac(time_step=0.01, pitch_floor=60, pitch_ceiling=320).selected_array["frequency"]
    p = np.interp(np.arange(n), np.linspace(0, n - 1, len(p)), (p > 0).astype(float)) > 0.5
    still = (e < laut - 18) & ~p
    i = 0
    while i < n:
        if not still[i]:
            i += 1; continue
        j = i
        while j < n and still[j]:
            j += 1
        # innerhalb der Pause: ein weicher Buckel aus Rauschen, der sich deutlich vom Boden abhebt
        s = e[i:j]
        if j - i >= 22:
            hebt = s > boden + 9
            k = 0
            while k < len(s):
                if hebt[k]:
                    m = k
                    while m < len(s) and hebt[m]:
                        m += 1
                    if 18 <= m - k <= 75 and k > 0 and m < len(s):
                        a, b = (i + k - 3) * h, (i + m + 3) * h
                        y = x[max(0, a):b]
                        f, P = signal.welch(y, sr, nperseg=1024)
                        P = P + 1e-16
                        schwer = float((f * P).sum() / P.sum())
                        flach = float(np.exp(np.mean(np.log(P[(f > 300) & (f < 9000)]))) / P[(f > 300) & (f < 9000)].mean())
                        huelle = s[k:m]; spitz = float(np.max(np.diff(huelle))) if len(huelle) > 2 else 99
                        funde.append(dict(name=name, von=round(max(0, a) / sr, 3), dauer=round(len(y) / sr, 3), pegel=round(float(huelle.max() - laut), 1),
                                          ueber=round(float(np.percentile(huelle, 80) - boden), 1), schwer=round(schwer), flach=round(flach, 3), spitz=round(spitz, 1), y=y, sr=sr))
                    k = m
                else:
                    k += 1
        i = j


menge = int(sys.argv[2]) if len(sys.argv) > 2 else 4
wahl = [f for f in alle if "2022.10" in f][:menge] or alle[:menge]
for datei in wahl:
    pfad = hf_hub_download(REPO, datei, repo_type="dataset")
    zahl = 0
    for gruppe in pq.ParquetFile(pfad).iter_batches(batch_size=64):
        for z in gruppe.to_pylist():
            x, sr = sf.read(io.BytesIO(z["audio"]["bytes"]), dtype="float64")
            suche(x if x.ndim == 1 else x[:, 0], sr, f"{Path(datei).stem}:{zahl}")
            zahl += 1
    print(datei, zahl, "Sätze,", len(funde), "Kandidaten", flush=True)
    Path(pfad).unlink(missing_ok=True)
# ein Atemzug: 0,25–0,7 s, deutlich über dem Boden, weich an- und abschwellend, Schwerpunkt im Rauschen des Mundraums
gut = [f for f in funde if 0.24 <= f["dauer"] <= 0.75 and f["ueber"] >= 12 and f["spitz"] <= 9 and 900 <= f["schwer"] <= 6000 and -42 <= f["pegel"] <= -20]
gut.sort(key=lambda f: -(f["ueber"] + 6 * f["flach"] - 0.8 * f["spitz"]))
print(len(funde), "Kandidaten,", len(gut), "davon wie ein Atemzug", flush=True)
bericht = []
for i, f in enumerate(gut[:80]):
    sf.write(aus / f"atem_{i:02d}.wav", f["y"], f["sr"], subtype="PCM_24")
    bericht.append({k: v for k, v in f.items() if k != "y"}); print(i, bericht[-1], flush=True)
json.dump(bericht, open(aus / "atem.json", "w"), indent=1)
