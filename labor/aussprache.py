"""Aussprache Laut für Laut prüfen: aussprache.py ORDNER_MIT_AUFNAHMEN ORDNER_DER_MOD ERGEBNIS.json

Ein Netz, das Laute statt Wörter hört (facebook/wav2vec2-lv-60-espeak-cv-ft, Apache-2.0), bekommt jede Aufnahme; espeak-ng sagt, welche Laute
der Text verlangt. Beides wird zur Deckung gebracht (CTC-Ausrichtung), und jedes Wort bekommt eine Note: wie viel wahrscheinlicher das Netz
andere Laute fand als die verlangten (0 = genau wie verlangt, unter -2,5 = klingt falsch). Dazu, was es stattdessen gehört hat."""
import json, re, sys, zlib
from pathlib import Path

import librosa
import numpy as np
import torch
from huggingface_hub import hf_hub_download
from phonemizer.backend import EspeakBackend
from phonemizer.separator import Separator
from transformers import Wav2Vec2ForCTC

MODELL = "facebook/wav2vec2-lv-60-espeak-cv-ft"
QUELLE, MOD, ZIEL = Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3])
HIER = Path(__file__).resolve().parent
sys.path.insert(0, str(MOD / "tools" / "audio"))
from lines import EXTRA, NARRATION, STORY  # noqa: E402
from lines_mehr import paragraphs  # noqa: E402

A = json.loads((HIER / "aussprache.json").read_text(encoding="utf-8"))
texte = {z["id"]: z for z in [dict(z, id=f"intro_{i:02d}") for i, z in enumerate(NARRATION, start=1)] + list(STORY) + list(EXTRA) + list(paragraphs())}
texte.update({k: {**texte.get(k, {}), **v} for k, v in A.get("texte", {}).items()})
vokabeln = json.load(open(hf_hub_download(MODELL, "vocab.json")))
laut_von = {i: l for l, i in vokabeln.items()}
LEER = vokabeln["<pad>"]
netz = Wav2Vec2ForCTC.from_pretrained(MODELL).eval()
torch.set_num_threads(4)
sprecher = {"de": EspeakBackend("de", language_switch="remove-flags", with_stress=False), "en": EspeakBackend("en-gb", language_switch="remove-flags", with_stress=False)}
merker = {}


def laute(wort: str, s: str) -> list[int]:
    if (wort, s) not in merker:
        p = sprecher[s].phonemize([wort], separator=Separator(phone=" ", word="|", syllable=""), strip=True)[0].replace("|", " ").split()
        ids = []
        for l in p:
            if l in vokabeln:
                ids.append(vokabeln[l])
            else:                       # zusammengesetzte Laute, die das Netz nicht kennt, in Teile zerlegen
                ids += [vokabeln[c] for c in l if c in vokabeln]
        merker[(wort, s)] = ids
    return merker[(wort, s)]


def ausrichten(logp: np.ndarray, ziel: list[int]) -> list[tuple[int, int]]:
    """Viterbi über die CTC-Zustände (leer, l1, leer, l2 …): je Laut die Spanne der Bilder, in denen er liegt."""
    n, z = len(logp), 2 * len(ziel) + 1
    zust = np.full(z, LEER); zust[1::2] = ziel
    e = logp[:, zust]
    d = np.full((n, z), -np.inf); w = np.zeros((n, z), np.int8)
    d[0, 0], d[0, 1] = e[0, 0], e[0, 1]
    darf2 = np.zeros(z, bool)
    for j in range(3, z, 2):
        darf2[j] = zust[j] != zust[j - 2]
    for t in range(1, n):
        a = d[t - 1]; b = np.concatenate([[-np.inf], a[:-1]]); c = np.where(darf2, np.concatenate([[-np.inf, -np.inf], a[:-2]]), -np.inf)
        alle = np.stack([a, b, c]); w[t] = alle.argmax(0); d[t] = alle.max(0) + e[t]
    j = z - 1 if d[-1, z - 1] >= d[-1, z - 2] else z - 2
    pfad = np.zeros(n, int)
    for t in range(n - 1, -1, -1):
        pfad[t] = j; j -= int(w[t, j])
    spannen = []
    for k in range(len(ziel)):
        wo = np.where(pfad == 2 * k + 1)[0]
        spannen.append((int(wo[0]), int(wo[-1]) + 1) if len(wo) else (-1, -1))
    return spannen


ergebnis = {}
dateien = sorted(p for p in QUELLE.rglob("*__*") if p.suffix in (".wav", ".flac"))
print(len(dateien), "Aufnahmen", flush=True)
for p in dateien:
    zid, rest = p.stem.split("__"); s = rest.split("_")[0]
    if zid not in texte or not re.fullmatch(A.get("nur", ".*"), zid):
        continue
    x, _ = librosa.load(p, sr=16000)
    if len(x) < 4000:
        continue
    text = texte[zid].get(f"{s}_tts", texte[zid][s])
    worte = [w for w in re.findall(r"[\wäöüÄÖÜß’'-]+", text) if re.search(r"\w", w)]
    je = [laute(w, s) for w in worte]
    ziel = [i for l in je for i in l]
    with torch.no_grad():
        logit = netz(torch.tensor((x - x.mean()) / (x.std() + 1e-6))[None]).logits[0]
    logp = torch.log_softmax(logit, -1).numpy()
    if 2 * len(ziel) + 1 > len(logp) * 2 or not ziel:
        continue
    sp = ausrichten(logp, ziel)
    best = logp.max(1); wahl = logp.argmax(1); liste, k = [], 0
    for w, l in zip(worte, je):
        teil = sp[k:k + len(l)]; soll = l; k += len(l)
        da = [q for q in teil if q[0] >= 0]
        if not da:
            continue
        noten = [float(np.mean(logp[a:b, i] - best[a:b])) if a >= 0 else -9.0 for (a, b), i in zip(teil, soll)]
        a, b = da[0][0], da[-1][1]; folge = [i for t, i in enumerate(wahl[max(0, a - 2):b + 2]) if i != LEER]
        roh = wahl[max(0, a - 1):b + 1]; gehoert = [laut_von[i] for t, i in enumerate(roh) if i != LEER and (t == 0 or roh[t - 1] != i)]
        liste.append(dict(wort=w, note=round(float(np.mean(noten)), 2), schlecht=round(min(noten), 2), laut=laut_von[soll[int(np.argmin(noten))]],
                          soll=" ".join(laut_von[i] for i in soll), gehoert=" ".join(gehoert), von=round(a * 0.02, 2), bis=round(b * 0.02, 2)))
    ergebnis[p.stem] = dict(id=zid, sprache=s, note=round(float(np.mean([q["note"] for q in liste])), 3), schwach=round(min(q["note"] for q in liste), 2),
                            fehler=[q["wort"] for q in liste if q["note"] < -2.5], worte=liste)
    print(p.stem, ergebnis[p.stem]["note"], ergebnis[p.stem]["schwach"], ergebnis[p.stem]["fehler"], flush=True)
ZIEL.parent.mkdir(parents=True, exist_ok=True)
ZIEL.write_text(json.dumps(ergebnis, ensure_ascii=False, indent=0), encoding="utf-8")
