"""Echte Atemzüge tiefer Männerstimmen aus gemeinfreien LibriVox-Lesungen. atem_librivox.py AUSGABE"""
import json, subprocess, sys, urllib.parse, urllib.request
from pathlib import Path
import numpy as np, soundfile as sf, parselmouth
from scipy import signal

aus = Path(sys.argv[1]); aus.mkdir(parents=True, exist_ok=True)
SUCHE = [("Undine", "karlsson"), ("Faust", "karlsson"), ("Froschm", "karlsson"), ("Hund von Baskerville", "karlsson"), ("Moby Dick", "stewart wills"),
         ("Time Machine", ""), ("Zarathustra", "")]
KOPF = {"User-Agent": "Mozilla/5.0 (Kingdoms at War mod, breath sample search)"}


def hol(url, ziel=None):
    with urllib.request.urlopen(urllib.request.Request(url, headers=KOPF), timeout=120) as r:
        d = r.read()
    if ziel:
        Path(ziel).write_bytes(d)
    return d


funde, leser = [], {}


def suche(x, sr, name):
    h = int(0.01 * sr); n = len(x) // h
    e = 20 * np.log10(np.sqrt((x[:n * h].reshape(n, h) ** 2).mean(1)) + 1e-7)
    p = parselmouth.Sound(x, sampling_frequency=sr).to_pitch_ac(time_step=0.01, pitch_floor=60, pitch_ceiling=320).selected_array["frequency"]
    leser[name] = dict(f0=round(float(np.median(p[p > 0])), 1), laut=round(float(np.percentile(e, 90)), 1), boden=round(float(np.percentile(e, 3)), 1))
    print(name, leser[name], flush=True)
    st = np.interp(np.arange(n), np.linspace(0, n - 1, len(p)), (p > 0).astype(float)) > 0.5
    laut, boden = np.percentile(e, 90), np.percentile(e, 3)
    still = (e < laut - 16) & ~st
    i = 0
    while i < n:
        if not still[i]:
            i += 1; continue
        j = i
        while j < n and still[j]:
            j += 1
        s = e[i:j]
        if 35 <= j - i <= 250:
            hebt = s > boden + 8
            k = 0
            while k < len(s):
                if not hebt[k]:
                    k += 1; continue
                m = k
                while m < len(s) and hebt[m]:
                    m += 1
                # frei stehend: davor und danach ist es still
                if 20 <= m - k <= 70 and k >= 3 and m <= len(s) - 3:
                    a, b = (i + k - 3) * h, (i + m + 3) * h
                    y = x[max(0, a):b]; huelle = s[k:m]
                    f, P = signal.welch(y, sr, nperseg=1024); P = P + 1e-16; band = (f > 300) & (f < 9000)
                    funde.append(dict(name=name, bei=round(a / sr, 2), dauer=round(len(y) / sr, 3), pegel=round(float(huelle.max() - laut), 1), f0=leser[name]["f0"],
                                      ueber=round(float(np.percentile(huelle, 80) - boden), 1), schwer=round(float((f * P).sum() / P.sum())),
                                      flach=round(float(np.exp(np.mean(np.log(P[band]))) / P[band].mean()), 3), sprung=round(float(np.max(np.abs(np.diff(huelle)))), 1), y=y, sr=sr))
                k = m
        i = j


for titel, wer in SUCHE:
    try:
        b = json.loads(hol("https://librivox.org/api/feed/audiobooks/?title=%5E" + urllib.parse.quote(titel) + "&format=json&extended=1&limit=30"))["books"]
    except Exception as ex:  # noqa: BLE001
        print(titel, "geht nicht:", repr(ex)[:200]); continue
    zahl = 0
    for buch in b:
        for ab in buch.get("sections") or []:
            namen = " ".join(r.get("display_name", "") for r in ab.get("readers") or []).lower()
            if (wer and wer not in namen) or zahl >= 3 or not ab.get("listen_url"):
                continue
            if not wer and buch.get("language") not in ("German", "English"):
                continue
            url = ab["listen_url"]
            for u in (url.replace("_64kb.mp3", "_128kb.mp3"), url):
                try:
                    hol(u, "/tmp/a.mp3"); break
                except Exception as ex:  # noqa: BLE001
                    print("  ", u, repr(ex)[:120])
            else:
                continue
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-ss", "40", "-t", "900", "-i", "/tmp/a.mp3", "-ac", "1", "-ar", "44100", "/tmp/a.wav"], check=False)
            x, sr = sf.read("/tmp/a.wav"); zahl += 1
            print(buch["title"], "|", namen, "|", buch.get("language"), "|", u, round(len(x) / sr), "s", flush=True)
            suche(x, sr, f"{buch['title'][:20]}|{namen[:20]}|{ab.get('section_number')}")
gut = [f for f in funde if 0.26 <= f["dauer"] <= 0.75 and f["ueber"] >= 11 and f["sprung"] <= 7 and 900 <= f["schwer"] <= 6000 and -44 <= f["pegel"] <= -18]
gut.sort(key=lambda f: -(f["ueber"] + 12 * f["flach"] - f["sprung"] - 0.06 * max(0, f["f0"] - 105)))
print(len(funde), "Kandidaten,", len(gut), "davon wie ein Atemzug", flush=True)
bericht = []
for i, f in enumerate(gut[:90]):
    sf.write(aus / f"atem_{i:02d}.wav", f["y"], f["sr"], subtype="PCM_24")
    bericht.append({k: v for k, v in f.items() if k != "y"}); print(i, bericht[-1], flush=True)
json.dump(dict(leser=leser, atem=bericht), open(aus / "atem.json", "w"), indent=1)
