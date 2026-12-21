#!/usr/bin/env python3
"""
Schritt 1 (seit 1.0 Beta 17) – Kandidaten für die Erzählerstimme entwerfen, mit VoxCPM2 (Apache-2.0, 48 kHz).

Die Stimmen sind rein künstlich: Jede wird nur in Worten beschrieben, es gibt keine echte Person und keine fremde Aufnahme als
Vorlage. Je Beschreibung entstehen mehrere Kandidaten (Zufallswerte); stimme_bewerten.py misst sie und wählt die beste, mit der
stimme_sprechen.py danach alle Zeilen spricht.

    python3 tools/audio/narrator/stimme_entwerfen.py zielordner [--voices koenig,weiser] [--seeds 1,2,3,4]

Benötigt: pip install torch --index-url https://download.pytorch.org/whl/cpu && pip install voxcpm soundfile
(lädt beim ersten Start das Modell openbmb/VoxCPM2, etwa 5 GB; läuft auch ohne Grafikkarte, dann einige Minuten je Kandidat).
"""
from __future__ import annotations

import argparse
import json
import time
from pathlib import Path

# Der Text der Hörprobe: Erzählton, Geheimnis, eine Warnung – und genau dieser Wortlaut ist das Transkript der Vorlage.
REFERENCE_TEXT = ("Komm, setz dich ans Feuer, Wanderer. Ich will dir eine Geschichte erzählen … von Drachen und von Schatten. "
                  "Und von einem Siegel, das zu zerbrechen droht. Hör gut zu – denn diese Geschichte ist noch nicht zu Ende.")

VOICES = {
    "koenig": "An elderly man around seventy, an old king telling a legend by the fire. Deep, warm, gravelly voice with a slight "
              "rasp, slow and solemn, rich in genuine emotion, natural breathing and pauses, sounds like a real human actor",
    "erzaehler": "A mature male voice actor in his fifties narrating an epic fantasy film. Deep, resonant and intimate, calm "
                 "authority with quiet intensity, natural and human, close to the microphone",
    "weiser": "An old wise man with a soft, dark, mysterious voice, speaking quietly and intensely as if sharing an ancient "
              "secret, gentle rasp, very natural, breathy and human",
    "seherin": "A mature woman with a low, dark, velvety voice, an ancient seer telling a prophecy, calm and haunting, natural "
               "and human, full of emotion",
}


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("out")
    ap.add_argument("--voices", default=",".join(VOICES))
    ap.add_argument("--seeds", default="1,2,3,4")
    ap.add_argument("--steps", type=int, default=12)
    args = ap.parse_args()
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)

    import soundfile as sf
    import torch
    from voxcpm import VoxCPM

    torch.set_num_threads(4)
    model = VoxCPM.from_pretrained("openbmb/VoxCPM2", load_denoiser=False, optimize=False, device="cpu")
    sr = model.tts_model.sample_rate
    info = {}
    for voice in args.voices.split(","):
        for seed in (int(s) for s in args.seeds.split(",")):
            torch.manual_seed(1000 + 17 * seed)
            start = time.time()
            wav = model.generate(text=f"({VOICES[voice]}){REFERENCE_TEXT}", cfg_value=2.0, inference_timesteps=args.steps)
            name = f"cand_{voice}_{seed}.wav"
            sf.write(str(out / name), wav, sr)
            info[name] = dict(voice=voice, seed=seed, seconds=round(len(wav) / sr, 2), took=round(time.time() - start))
            print(name, info[name], flush=True)
    (out / f"entwurf_{args.voices.replace(',', '-')}.json").write_text(json.dumps(info, indent=1), encoding="utf-8")


if __name__ == "__main__":
    main()
