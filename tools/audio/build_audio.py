#!/usr/bin/env python3
"""
Erzeugt ALLE Audiodateien der Mod mit einem Befehl:

  * eigene Filmmusik für das Intro (intro_musik.py, gespielt vom Filmorchester)
  * Zeitplan des Intros (assets/kingdomsatwar/intro/intro.json): wann welche Zeile des Erzählers als Untertitel erscheint und wie lange
    (Lesezeiten: intro_zeiten.json) – der Erzähler spricht nicht, zu hören ist nur die Musik
  * Soldaten-Sprachzeilen (Deutsch/Englisch, je zwei Stimmfärbungen)
  * assets/kingdomsatwar/sounds.json

Aufruf (aus dem Projektordner):
    python3 tools/audio/build_audio.py --models /pfad/zu/den/modellen
oder mit Umgebungsvariable:
    KAW_AUDIO_MODELS=/pfad/zu/den/modellen python3 tools/audio/build_audio.py

Optionen:
    --only music,voices   nur einzelne Teile neu erzeugen (Standard: alles; "--only none" schreibt nur intro.json und sounds.json neu)
    --work /pfad          Ordner für Zwischendateien (MIDI, Stems, Spektrogramme, Bericht)

Benötigt: pip install piper-tts tinysoundfont mido numpy scipy soundfile pyloudnorm librosa matplotlib
          (tinysoundfont ggf. mit --no-deps installieren) sowie ffmpeg mit libvorbis.
Hinweis: Die Sprachsynthese (Soldaten) enthält Zufall; jede Neuerzeugung klingt minimal anders.
"""
from __future__ import annotations

import argparse
import json
import math
import os
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
import dsp  # noqa: E402
import filmorchester  # noqa: E402
import intro_musik  # noqa: E402
import tts  # noqa: E402
from lines import NARRATION, SOLDIER, SUBTITLES  # noqa: E402

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar"
SOUNDS = ASSETS / "sounds"
INTRO_DIR = ASSETS / "intro"
ZEITEN = Path(__file__).resolve().parent / "intro_zeiten.json"     # so viele Sekunden steht jede Zeile des Intros
SR = tts.OUT_SR
NS = "kingdomsatwar"

# --- Stimmen -------------------------------------------------------------------------------
EMOTION = {"amused": 0, "angry": 1, "disgusted": 2, "drunk": 3, "neutral": 4, "sleepy": 5, "surprised": 6, "whisper": 7}
SOLDIER_DE = {  # Variante a/b: zwei Stimmfärbungen derselben Stimme
    "a": dict(length=1.0, pitch=0.0),
    "b": dict(length=1.06, pitch=-1.6),
}
SOLDIER_EN = {  # zwei verschiedene LibriTTS-R-Sprecher
    "a": dict(speaker=248, length=0.98, pitch=0.0),   # tief, kräftig
    "b": dict(speaker=788, length=0.96, pitch=0.0),   # klar, jünger
}

BPM = 72.0
BEAT = 60.0 / BPM
BAR = 4 * BEAT
LEAD_BARS = 2                   # zwei Takte leises Vorspiel vor der ersten Zeile
FINALE_BARS = intro_musik.REFRAIN_TAKTE     # so viele Takte spielt nach der letzten Zeile das Orchester allein (seit 1.0 Beta 17) …
TITLE_BARS = 3                  # … und so viele der Schluss, über dem der Titel steht
# Was dazu zu sehen ist (client.intro.IntroScript.Scene): ab welchem Takt welches Bild und auf welchen Schlag es hinausläuft
FINALE_SCENES = [dict(scene="ride", bar=0.0), dict(scene="break", bar=1.0, hit=1.5), dict(scene="light", bar=2.0, hit=2.7), dict(scene="morning", bar=3.0)]


def ceil_to(t: float, step: float) -> float:
    return math.ceil(round(t / step, 6)) * step


# =============================================================================================
# 1. Zeitplan
# =============================================================================================

def plan_timeline(zeiten: dict) -> dict:
    """Zeilen auf Schläge/Takte der Musik ausrichten; Abschnittsanfänge und die letzte Zeile auf Taktanfänge."""
    t = LEAD_BARS * BAR
    lines = []
    for i, line in enumerate(NARRATION, start=1):
        first_of_section = i == 1 or NARRATION[i - 2]["section"] != line["section"]
        t = ceil_to(t, BAR if (first_of_section or i == len(NARRATION)) else BEAT)
        d_de, d_en = zeiten["de"][i - 1], zeiten["en"][i - 1]
        lines.append(dict(index=i, section=line["section"], start=round(t, 3),
                          duration={"de": round(d_de, 3), "en": round(d_en, 3)}))
        t = t + max(d_de, d_en) + line["pause"]
    last = lines[-1]
    # die letzte Zeile füllt einen Takt, dann kommen die Schlussbilder und der Schlussakkord mit dem Titel
    refrain = last["start"] + BAR
    title = refrain + FINALE_BARS * BAR
    total = title + TITLE_BARS * BAR + 1.0
    # Musikabschnitte (in Takten)
    starts = {}
    for ln in lines:
        starts.setdefault(ln["section"], ln["start"])
    order = ["world", "dragons", "wonder", "knights", "finale"]
    sections = [("intro", LEAD_BARS)]
    for k, sec in enumerate(order):
        a = starts[sec]
        b = starts[order[k + 1]] if k + 1 < len(order) else last["start"]
        sections.append((sec, int(round((b - a) / BAR))))
    return dict(lines=lines, total=round(total, 3), sections=sections, refrain=round(refrain, 3), title=round(title, 3),
                section_starts={k: round(v, 3) for k, v in starts.items()}, final_chord=round(last["start"], 3))


# =============================================================================================
# 2. Musik
# =============================================================================================

MUSIC_LUFS = -14.0      # die Musik für sich allein


def build_music(models: Path, work: Path, plan: dict) -> Path:
    """Die Filmmusik (intro_musik.py), passend zum Zeitplan der Erzählung."""
    (work / "music").mkdir(parents=True, exist_ok=True)
    mix = intro_musik.rendern(plan, models / "FluidR3_GM.sf2")
    master = filmorchester.kino_master(mix, MUSIC_LUFS, 0.2, 4.0, tiefen=1.0, hoehen=3.0)
    master = dsp.limiter(master, SR, -1.0)[:int(plan["total"] * SR)]
    ende = np.linspace(1.0, 0.0, int(0.6 * SR), dtype=np.float32)            # der letzte Nachhall verklingt ganz
    master[-len(ende):] *= ende[:, None]
    path = SOUNDS / "intro" / "intro_music.ogg"
    dsp.write_ogg(master, SR, path, quality=6)
    dsp.write_wav(master, SR, work / "music" / "intro_music.wav")
    return path


# =============================================================================================
# 3. Soldaten-Stimmen
# =============================================================================================

def build_voices(models: Path, work: Path) -> dict:
    room = dsp.impulse_response(SR, rt60=0.35, predelay=0.006, stereo=False, damping_hz=4500, seed=5)
    files: dict[str, list[str]] = {}
    for cat, data in SOLDIER.items():
        for lang in ("de", "en"):
            key = f"voice.soldier.{cat}.{lang}"
            files[key] = []
            for i, text in enumerate(data[lang], start=1):
                variants = SOLDIER_DE if lang == "de" else SOLDIER_EN
                for var, v in variants.items():
                    if lang == "de":
                        spec = tts.VoiceSpec("de_DE-thorsten_emotional-medium.onnx", EMOTION[data["emotion"]],
                                             length_scale=v["length"], noise_scale=0.6, noise_w=0.7)
                    else:
                        spec = tts.VoiceSpec("en_US-libritts_r-medium.onnx", v["speaker"], length_scale=v["length"],
                                             noise_scale=0.45, noise_w=0.5)
                    raw, sr = tts.synthesize(models, spec, text)
                    y = tts.soldier_chain(raw, sr, room, pitch=v["pitch"], target_lufs=-15.0)
                    rel = f"voice/soldier/{cat}_{lang}_{i}{var}"
                    dsp.write_ogg(y, SR, SOUNDS / f"{rel}.ogg", quality=4)
                    files[key].append(f"{NS}:{rel}")
        print(f"  Soldat {cat}: {len(files[f'voice.soldier.{cat}.de'])} + {len(files[f'voice.soldier.{cat}.en'])} Dateien",
              flush=True)
    return files


# =============================================================================================
# 4. sounds.json und intro.json
# =============================================================================================

def write_intro_json(plan: dict) -> None:
    INTRO_DIR.mkdir(parents=True, exist_ok=True)
    langs = {}
    for lang, code in (("de", "de_de"), ("en", "en_us")):
        langs[code] = {"lines": [
            {"key": f"intro.{NS}.line{ln['index']}", "start": ln["start"], "duration": ln["duration"][lang]} for ln in plan["lines"]]}
    data = {
        "music": f"{NS}:intro.music",
        "length": plan["total"],
        "title_card_start": plan["title"],
        "fallback_language": "en_us",
        "sections": [{"name": "intro", "start": 0.0}] + [
            {"name": k, "start": v} for k, v in sorted(plan["section_starts"].items(), key=lambda kv: kv[1])],
        "final_chord": plan["final_chord"],
        "finale": {"start": plan["refrain"], "bar": round(BAR, 4), "scenes": FINALE_SCENES},
        "languages": langs,
    }
    with open(INTRO_DIR / "intro.json", "w", encoding="utf-8") as f:
        json.dump(data, f, indent=2, ensure_ascii=False)
        f.write("\n")


def write_sounds_json(voice_files: dict | None) -> None:
    path = ASSETS / "sounds.json"
    data = {}
    if path.exists():
        data = json.load(open(path, encoding="utf-8"))
    data = {k: v for k, v in data.items() if not k.startswith(("intro.narration.", "story."))}      # der Erzähler spricht nicht
    data.pop("intro.music", None)
    if (SOUNDS / "intro" / "intro_music.ogg").exists():
        data["intro.music"] = {"sounds": [{"name": f"{NS}:intro/intro_music", "stream": True}], "subtitle": "subtitles.kingdomsatwar.intro.music"}
    if voice_files:
        for key, files in voice_files.items():
            cat = key.split(".")[2]
            data[key] = {"sounds": files, "subtitle": f"subtitles.kingdomsatwar.voice.soldier.{cat}"}
    ordered = dict(sorted(data.items()))
    with open(path, "w", encoding="utf-8") as f:
        json.dump(ordered, f, indent=2, ensure_ascii=False)
        f.write("\n")


# =============================================================================================
# 5. Bericht und Spektrogramme
# =============================================================================================

def report(work: Path) -> None:
    rows = []
    for p in sorted((SOUNDS / "intro").glob("*.ogg")):
        m = dsp.measure_file(p)
        rows.append(dict(file=str(p.relative_to(SOUNDS)), **m))
    with open(work / "report.json", "w") as f:
        json.dump(rows, f, indent=1)
    print(f"{'Datei':44s} {'LUFS':>7s} {'TP':>6s} {'Dauer':>6s} Kan.")
    for r in rows:
        print(f"{r['file']:44s} {r['lufs']:7.1f} {r['true_peak']:6.1f} {r['duration']:6.2f} {r['channels']}")


def spectrograms(work: Path) -> None:
    import librosa
    import librosa.display
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    mp = work / "music" / "intro_music.wav"
    if mp.exists():
        y, sr = librosa.load(mp, sr=None, mono=True)
        fig, axes = plt.subplots(2, 1, figsize=(16, 8), gridspec_kw={"height_ratios": [3, 1]})
        S = librosa.amplitude_to_db(np.abs(librosa.stft(y, n_fft=4096, hop_length=1024)), ref=np.max)
        librosa.display.specshow(S, sr=sr, hop_length=1024, x_axis="time", y_axis="log", ax=axes[0], vmin=-80, vmax=0, cmap="magma")
        axes[0].set_title("Intro-Musik")
        rms = librosa.feature.rms(y=y, frame_length=4096, hop_length=1024)[0]
        t = np.arange(len(rms)) * 1024 / sr
        axes[1].plot(t, 20 * np.log10(rms + 1e-9))
        axes[1].set_xlim(0, t[-1]); axes[1].set_ylabel("RMS dB"); axes[1].grid(True)
        plt.tight_layout()
        plt.savefig(work / "spectrogram_music.png", dpi=60)
        plt.close(fig)


# =============================================================================================

def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--models", default=os.environ.get("KAW_AUDIO_MODELS"))
    ap.add_argument("--only", default="music,voices")
    ap.add_argument("--work", default=os.environ.get("KAW_AUDIO_WORK", str(ROOT / "build" / "audio-work")))
    ap.add_argument("--spectrograms", action="store_true", help="Bilder der Spektren (braucht librosa und matplotlib)")
    args = ap.parse_args()
    if not args.models:
        sys.exit("Bitte --models oder KAW_AUDIO_MODELS angeben (Ordner mit den Piper-Stimmen und FluidR3_GM.sf2).")
    models = Path(args.models)
    work = Path(args.work)
    work.mkdir(parents=True, exist_ok=True)
    parts = set(args.only.split(","))

    plan = plan_timeline(json.loads(ZEITEN.read_text(encoding="utf-8")))
    json.dump(plan, open(work / "timeline.json", "w"), indent=1)
    print("Zeitplan:", plan["sections"], "Gesamt", plan["total"], "s")

    if "music" in parts:
        print("Musik ...")
        build_music(models, work, plan)
    write_intro_json(plan)

    voice_files = None
    if "voices" in parts:
        print("Soldaten-Stimmen ...")
        voice_files = build_voices(models, work)
    elif (ASSETS / "sounds.json").exists():
        old = json.load(open(ASSETS / "sounds.json", encoding="utf-8"))
        voice_files = {k: v["sounds"] for k, v in old.items() if k.startswith("voice.soldier.")}
    write_sounds_json(voice_files)

    report(work)
    if args.spectrograms:
        spectrograms(work)
    print("Untertitel-Schlüssel:", ", ".join(SUBTITLES))
    print("Fertig. Zwischendateien:", work)


if __name__ == "__main__":
    main()
