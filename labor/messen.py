"""Misst alle Testaufnahmen: Wortfehler (Whisper), geschätzter Höreindruck (UTMOSv2, DNSMOS), Merkmale der Stimme (Praat), und ob ein
Fälschungs-Erkenner sie für echt hält. messen.py ORDNER_MIT_WAV VORLAGEN BERICHT.json"""
import json, re, sys
from pathlib import Path
import numpy as np, soundfile as sf, librosa, parselmouth, torch

ordner, vor, ziel = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3])
auftrag = json.load(open(Path(__file__).with_name("auftrag.json"), encoding="utf-8"))
texte = {s["id"]: s["text"] for s in auftrag["saetze"]}
dateien = sorted(ordner.rglob("*__*.wav")) + sorted(vor.glob("mensch_*.wav"))


def worte(s):
    return " ".join(re.sub(r"[^\wäöü ]", " ", s.lower().replace("ß", "ss")).split())


import jiwer
from faster_whisper import WhisperModel
ohr = WhisperModel("large-v3-turbo", device="cpu", compute_type="int8", cpu_threads=4)
aus = {}
for f in dateien:
    x, _ = librosa.load(f, sr=16000)
    seg, _ = ohr.transcribe(x, language="de", beam_size=5)
    gehoert = " ".join(s.text for s in seg).strip()
    soll = texte.get(re.sub(r"^.*__|_\d+$", "", f.stem)) or f.with_suffix(".txt").read_text(encoding="utf-8")
    s = parselmouth.Sound(str(f))
    if s.n_channels > 1:
        s = s.convert_to_mono()
    p = s.to_pitch_ac(time_step=0.01, pitch_floor=50, pitch_ceiling=320).selected_array["frequency"]; v = p[p > 0]
    pp = parselmouth.praat.call(s, "To PointProcess (periodic, cc)", 50, 320)
    h = s.to_harmonicity_cc(time_step=0.01, minimum_pitch=50).values
    st = 12 * np.log2(v / np.median(v)) if len(v) else np.zeros(2)
    aus[f.name] = dict(wer=round(jiwer.wer(worte(soll), worte(gehoert)), 3), gehoert=gehoert, dauer=round(len(x) / 16000, 2),
                       f0=round(float(np.median(v)), 0) if len(v) else 0, umfang=round(float(np.percentile(st, 95) - np.percentile(st, 5)), 1),
                       hnr=round(float(np.mean(h[h > -100])), 1), jitter=round(100 * parselmouth.praat.call(pp, "Get jitter (local)", 0, 0, 0.0001, 0.02, 1.3), 2))
    print(f.name, aus[f.name], flush=True)
try:
    from torchmetrics.audio import DeepNoiseSuppressionMeanOpinionScore
    d = DeepNoiseSuppressionMeanOpinionScore(fs=16000, personalized=False)
    for f in dateien:
        x, _ = librosa.load(f, sr=16000)
        a = [float(t) for t in d(torch.from_numpy(x))]
        aus[f.name].update(p808=round(a[0], 2), sig=round(a[1], 2), dns=round(a[3], 2))
except Exception as e:  # noqa: BLE001
    print("DNSMOS geht nicht:", repr(e)[:300])
try:
    import utmosv2
    m = utmosv2.create_model(pretrained=True, device="cpu")
    for f in dateien:
        aus[f.name]["utmos"] = round(float(m.predict(input_path=str(f), device="cpu", num_workers=0, batch_size=1, num_repetitions=2, verbose=False)), 3)
        print("UTMOS", f.name, aus[f.name]["utmos"], flush=True)
except Exception as e:  # noqa: BLE001
    print("UTMOSv2 geht nicht:", repr(e)[:600])
try:
    from transformers import pipeline
    e = pipeline("antispoofing", model="Speech-Arena-2025/DF_Arena_500M_V_1", trust_remote_code=True, device="cpu")
    for f in dateien:
        x, _ = librosa.load(f, sr=16000)
        r = e(x)
        r = r[0] if isinstance(r, list) else r
        aus[f.name]["echt"] = round(float(r.get("all_scores", {}).get("bonafide", r.get("score", 0) if "bona" in str(r.get("label", "")) else 1 - r.get("score", 1))), 3)
        print("echt?", f.name, r, flush=True)
except Exception as ex:  # noqa: BLE001
    print("Erkenner geht nicht:", repr(ex)[:600])
json.dump(aus, open(ziel, "w"), ensure_ascii=False, indent=1)
gruppen = {}
for n, w in aus.items():
    gruppen.setdefault(n.split("__")[0] if "__" in n else "MENSCH", []).append(w)
for g, l in sorted(gruppen.items(), key=lambda kv: -np.mean([w.get("utmos", 0) for w in kv[1]])):
    print(f"{g:28s}", {k: round(float(np.mean([w[k] for w in l if k in w])), 2) for k in ("utmos", "echt", "p808", "sig", "dns", "wer", "f0", "umfang", "hnr", "jitter") if any(k in w for w in l)})
