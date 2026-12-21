"""
Messwerte für gesprochene Aufnahmen (seit 1.0 Beta 17) – gemeinsam benutzt von stimme_bewerten.py und stimme_waehlen.py:

  * wer      Wortfehlerrate gegen den Text (Whisper hört ab) – versteht man jedes Wort, wurde nichts verschluckt oder erfunden?
  * mos/sig  geschätzte Hörqualität nach DNSMOS P.835 (Gesamteindruck bzw. nur die Stimme), 1 bis 5
  * p808     DNSMOS P.808, ein zweiter Gesamteindruck
  * f0       mittlere Tonhöhe (Hz), f0std  Bewegung der Stimme in Halbtönen – eine monotone Computerstimme liegt unter 2
  * rate     Wörter je Sekunde Sprechzeit, dur  Dauer in Sekunden

Benötigt: pip install faster-whisper jiwer torchmetrics onnxruntime librosa requests praat-parselmouth numpy sowie ffmpeg.
"""
from __future__ import annotations

import re
import subprocess
from functools import lru_cache
from pathlib import Path

import numpy as np


def words(s: str) -> str:
    s = s.lower().replace("ß", "ss")
    return " ".join(re.sub(r"[^\wäöü ]", " ", s).split())


def pcm(path: Path, sr: int) -> np.ndarray:
    raw = subprocess.run(["ffmpeg", "-loglevel", "error", "-i", str(path), "-f", "f32le", "-ac", "1", "-ar", str(sr), "-"],
                         check=True, capture_output=True).stdout
    return np.frombuffer(raw, dtype=np.float32).copy()


@lru_cache(maxsize=1)
def _whisper():
    from faster_whisper import WhisperModel
    return WhisperModel("medium", device="cpu", compute_type="int8")


@lru_cache(maxsize=1)
def _dnsmos():
    import torch
    from torchmetrics.audio import DeepNoiseSuppressionMeanOpinionScore
    metric = DeepNoiseSuppressionMeanOpinionScore(fs=16000, personalized=False)
    return lambda x: [float(v) for v in metric(torch.from_numpy(x))]


def hear(path: Path, lang: str) -> str:
    segments, _ = _whisper().transcribe(pcm(path, 16000), language=lang, beam_size=5)
    return " ".join(s.text for s in segments).strip()


def measure(path: Path, text: str, lang: str, heard: bool = True) -> dict:
    import jiwer
    import parselmouth
    x = pcm(path, 16000)
    dur = len(x) / 16000
    m = dict(dur=round(dur, 2))
    try:
        p808, sig, bak, ovr = _dnsmos()(x)
        m.update(p808=round(p808, 3), sig=round(sig, 3), bak=round(bak, 3), mos=round(ovr, 3))
    except Exception as e:  # noqa: BLE001 – die Bewertung geht auch ohne DNSMOS weiter
        m.update(p808=0.0, sig=0.0, bak=0.0, mos=0.0, dnsmos_error=str(e)[:200])
    pitch = parselmouth.Sound(x.astype(np.float64), sampling_frequency=16000).to_pitch(time_step=0.01, pitch_floor=50,
                                                                                       pitch_ceiling=500)
    f0 = pitch.selected_array["frequency"]
    voiced = f0[f0 > 0]
    if len(voiced) > 20:
        med = float(np.median(voiced))
        semis = 12 * np.log2(voiced / med)
        m.update(f0=round(med, 1), f0std=round(float(np.std(semis[np.abs(semis) < 18])), 2))
    else:
        m.update(f0=0.0, f0std=0.0)
    env = np.convolve(np.abs(x), np.ones(400) / 400, mode="same")
    speaking = float(np.mean(env > env.max() * 0.04)) * dur
    m["rate"] = round(len(words(text).split()) / max(0.3, speaking), 2)
    if heard:
        h = hear(path, lang)
        m["heard"] = h
        m["wer"] = round(jiwer.wer(words(text), words(h)), 3)
    return m
