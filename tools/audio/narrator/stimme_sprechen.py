#!/usr/bin/env python3
"""
Schritt 3 (seit 1.0 Beta 17) – alle Zeilen des Erzählers mit der gewählten Stimme sprechen (VoxCPM2, Apache-2.0, 48 kHz).

Die Vorlage (chosen.wav aus stimme_bewerten.py) gibt die Stimme vor; je Zeile sagt "style" aus lines.py, wie er sie spricht –
geheimnisvoll, drohend, stolz … So klingt der Erzähler überall gleich und trotzdem lebendig. Jede Zeile entsteht in mehreren
Takes; stimme_waehlen.py nimmt danach den besten. Zuerst entsteht von jeder Zeile ein Take, dann der zweite und so weiter – läuft
die Zeit ab (--minutes), fehlen höchstens Wiederholungen.

    python3 tools/audio/narrator/stimme_sprechen.py --ref chosen.wav [--out ordner] [--takes 4] [--shard i/n]
                                                   [--only intro|story|sample|mehr] [--minutes 240]

Ohne --only entstehen Intro und Kapitel; "mehr" sind die Zeilen aus lines_mehr.py (Augenblicke, Bosse, Seiten der Chronik).

Ergebnis: <ordner>/takes/<de|en>_<NN>_<k>.wav (Intro) und <ordner>/takes/story_<id>_<de|en>_<k>.wav (Kapitel).
"""
from __future__ import annotations

import argparse
import sys
import time
import zlib
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
from lines import EXTRA, NARRATION, STORY, paragraphs  # noqa: E402

# Diese Zeilen reichen für eine Hörprobe (--only sample)
SAMPLE = ("de_01", "de_02", "de_07", "story_nyxar_de")


def tasks(only: str | None) -> list[tuple[str, str, str]]:
    """Alle Aufgaben: (Dateiname ohne Take, Text, Stil)."""
    out = []
    for lang in ("de", "en"):
        if only in (None, "intro", "sample"):
            for i, line in enumerate(NARRATION, start=1):
                out.append((f"{lang}_{i:02d}", line.get(f"{lang}_tts", line[lang]), line.get("style", "")))
        if only in (None, "story", "sample"):
            for line in STORY:
                out.append((f"story_{line['id']}_{lang}", line.get(f"{lang}_tts", line[lang]), line.get("style", "")))
        if only == "mehr":
            for line in EXTRA + paragraphs():
                out.append((f"story_{line['id']}_{lang}", line.get(f"{lang}_tts", line[lang]), line.get("style", "")))
    return [t for t in out if only != "sample" or t[0] in SAMPLE]


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--ref", required=True)
    ap.add_argument("--out", default="build/narrator")
    ap.add_argument("--takes", type=int, default=4)
    ap.add_argument("--shard", default="0/1")
    ap.add_argument("--only", choices=["intro", "story", "sample", "mehr"], default=None)
    ap.add_argument("--minutes", type=float, default=240.0)
    ap.add_argument("--steps", type=int, default=12)
    args = ap.parse_args()
    shard, shards = (int(v) for v in args.shard.split("/"))
    todo = tasks(args.only)[shard::shards]
    out = Path(args.out) / "takes"
    out.mkdir(parents=True, exist_ok=True)
    print(f"Teil {shard + 1} von {shards}: {len(todo)} Zeilen zu je {args.takes} Takes", flush=True)

    import soundfile as sf
    import torch
    from voxcpm import VoxCPM

    torch.set_num_threads(4)
    model = VoxCPM.from_pretrained("openbmb/VoxCPM2", load_denoiser=False, optimize=False, device="cpu")
    sr = model.tts_model.sample_rate
    begin = time.time()
    for k in range(args.takes):
        for name, text, style in todo:
            if (time.time() - begin) / 60 > args.minutes:
                print("Zeit abgelaufen", flush=True)
                return
            target = out / f"{name}_{k}.wav"
            if target.exists():
                continue
            # der letzte Take ohne Regieanweisung: falls das Modell sie einmal mitspricht, bleibt immer eine saubere Aufnahme
            prompt = text if (k == args.takes - 1 and args.takes > 1) or not style else f"({style}){text}"
            torch.manual_seed(zlib.crc32(name.encode()) % 100000 + 7919 * k)
            start = time.time()
            wav = model.generate(text=prompt, reference_wav_path=args.ref, cfg_value=2.0, inference_timesteps=args.steps)
            sf.write(str(target), wav, sr)
            print(f"{name} Take {k}: {len(wav) / sr:.2f} s in {time.time() - start:.0f} s", flush=True)


if __name__ == "__main__":
    main()
