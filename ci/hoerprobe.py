#!/usr/bin/env python3
"""
Hörprobe (seit 4.0.1): lässt zwei vortrainierte Netze die Klänge der Mod abhören – als Ohr für die Arbeit an den Klängen, die
ohne Kopfhörer entstehen. Nichts davon kommt in die Mod; die Netze bewerten nur.

* **AST** (Audio Spectrogram Transformer, auf AudioSet trainiert, 527 Klassen): Was meint es zu hören? Die wahrscheinlichsten
  Klassen und – als Maß für **Künstlichkeit** – die höchste Wahrscheinlichkeit unter den Klassen, die nach Technik klingen
  (Sinuston, Synthesizer, Piepen, Rauschen, Brummen …).
* **CLAP** (Klang und Text im selben Raum): Wie gut passt der Klang zu seiner Beschreibung (etwa „an owl hooting at night“),
  und klingt er eher nach einer **Aufnahme in der Natur** oder nach einem **erzeugten, elektronischen Klang**?

Läuft auf GitHub (die Netze brauchen Internet und viel Platz), siehe README; lokal genügt das Lesen des Ergebnisses.

Aufruf:
    python3 hoerprobe.py ORDNER ERGEBNIS.json
ORDNER enthält .ogg/.wav-Dateien (auch in Unterordnern) und darf eine beschreibung.json haben: {"pfad/datei.ogg": "an owl hooting"}
oder mit Zielklassen von AudioSet {"pfad/datei.ogg": {"text": "an owl hooting", "ziel": ["Owl", "Hoot"]}} – dann steht im
Ergebnis auch, wie sicher das Netz eine der Zielklassen hört („erkannt“, das Maß für die Arbeit an einem Klang) – und mit
"gegen": ["gunshots", …] (Verwechslungen), um wie viel die Beschreibung für CLAP besser passt als die stärkste davon
(„abstand“, über 0 heißt richtig verstanden) – und mit "vorbild": "andere/datei.wav" (eine echte Aufnahme im selben Ordner), wie
ähnlich CLAP die beiden Klänge findet („naehe“, Kosinus der Klangmerkmale, 1 = gleich).
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path

import numpy as np
import soundfile as sf
import torch
from scipy import signal

AST_MODEL = "MIT/ast-finetuned-audioset-10-10-0.4593"
CLAP_MODEL = "laion/clap-htsat-unfused"
# Klassen von AudioSet, die nach Technik klingen
KUENSTLICH = ("Sine wave", "Synthesizer", "Beep, bleep", "White noise", "Pink noise", "Static", "Electronic music",
              "Electronic tuner", "Hum", "Buzz", "Mains hum", "Chirp tone", "Dial tone", "Busy signal", "Theremin",
              "Electronic organ", "Video game music", "Tone", "Noise", "Sound effect", "Glitch")
NATUR = "a natural field recording of a real sound"
TECHNIK = "a synthesized electronic sound effect"


def laden(path: Path, sr: int, max_s: float = 10.0) -> np.ndarray:
    x, rate = sf.read(path, always_2d=True, dtype="float32")
    x = x.mean(axis=1)
    if rate != sr:
        g = math.gcd(rate, sr)
        x = signal.resample_poly(x, sr // g, rate // g).astype(np.float32)
    return x[: int(max_s * sr)]


def main() -> None:
    ordner, ziel = Path(sys.argv[1]), Path(sys.argv[2])
    beschreibung, ziele, gegen, vorbild = {}, {}, {}, {}
    if (ordner / "beschreibung.json").exists():
        for k, v in json.loads((ordner / "beschreibung.json").read_text(encoding="utf-8")).items():
            if isinstance(v, dict):
                beschreibung[k] = v.get("text", k)
                ziele[k] = list(v.get("ziel", []))
                gegen[k] = list(v.get("gegen", []))
                if v.get("vorbild"):
                    vorbild[k] = v["vorbild"]
            else:
                beschreibung[k] = v
    dateien = sorted(p for p in ordner.rglob("*") if p.suffix in (".ogg", ".wav"))
    torch.set_num_threads(4)

    from transformers import ASTFeatureExtractor, ASTForAudioClassification, ClapModel, ClapProcessor

    fe = ASTFeatureExtractor.from_pretrained(AST_MODEL)
    ast = ASTForAudioClassification.from_pretrained(AST_MODEL).eval()
    labels = ast.config.id2label
    kuenstlich_ids = [i for i, n in labels.items() if n in KUENSTLICH]
    clap = ClapModel.from_pretrained(CLAP_MODEL).eval()
    proc = ClapProcessor.from_pretrained(CLAP_MODEL)

    def merkmale(f) -> torch.Tensor:
        f = f if isinstance(f, torch.Tensor) else f.pooler_output
        return torch.nn.functional.normalize(f, dim=-1)

    texte = sorted({NATUR, TECHNIK} | set(beschreibung.values()) | {g for gs in gegen.values() for g in gs})
    with torch.no_grad():
        t = proc.tokenizer(texte, return_tensors="pt", padding=True)
        temb = merkmale(clap.get_text_features(**t))
    tidx = {s: i for i, s in enumerate(texte)}

    out, klangmerkmale = {}, {}
    for p in dateien:
        rel = p.relative_to(ordner).as_posix()
        with torch.no_grad():
            x16 = laden(p, 16000)
            inp = fe(x16, sampling_rate=16000, return_tensors="pt")
            prob = torch.sigmoid(ast(**inp).logits)[0].numpy()
            top = np.argsort(-prob)[:8]
            x48 = laden(p, 48000)
            a = proc.feature_extractor(x48, sampling_rate=48000, return_tensors="pt")
            aemb = merkmale(clap.get_audio_features(**a))
            sim = (aemb @ temb.T)[0].numpy()
        klangmerkmale[rel] = aemb[0]
        eintrag = {
            "ast": [[labels[int(i)], round(float(prob[i]), 3)] for i in top],
            "kuenstlich": round(float(max(prob[i] for i in kuenstlich_ids)), 3),
            "kuenstlich_klasse": labels[int(max(kuenstlich_ids, key=lambda i: prob[i]))],
            "natur": round(float(sim[tidx[NATUR]] - sim[tidx[TECHNIK]]), 4),
        }
        if rel in beschreibung:
            eintrag["passt"] = round(float(sim[tidx[beschreibung[rel]]]), 4)
            eintrag["beschreibung"] = beschreibung[rel]
            if gegen.get(rel):
                # wie viel besser die Beschreibung passt als die stärkste Verwechslung (über 0: richtig verstanden)
                staerkste = max(gegen[rel], key=lambda g: sim[tidx[g]])
                eintrag["abstand"] = round(float(sim[tidx[beschreibung[rel]]] - sim[tidx[staerkste]]), 4)
                eintrag["verwechslung"] = staerkste
        if ziele.get(rel):
            ids = [i for i, n in labels.items() if n in ziele[rel]]
            if ids:
                best = max(ids, key=lambda i: prob[i])
                eintrag["erkannt"] = round(float(prob[best]), 3)
                eintrag["erkannt_klasse"] = labels[int(best)]
        out[rel] = eintrag
        print(rel, eintrag["ast"][:3], eintrag["kuenstlich"], eintrag["natur"], eintrag.get("passt"), eintrag.get("erkannt"), flush=True)
    for rel, vb in vorbild.items():
        if rel in klangmerkmale and vb in klangmerkmale:
            out[rel]["naehe"] = round(float(klangmerkmale[rel] @ klangmerkmale[vb]), 4)
            out[rel]["vorbild"] = vb
    ziel.write_text(json.dumps(out, ensure_ascii=False, indent=1), encoding="utf-8")


if __name__ == "__main__":
    main()
