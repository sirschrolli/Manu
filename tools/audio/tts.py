"""
Sprachsynthese mit Piper und die Nachbearbeitung für Erzähler- und Soldatenstimmen.

Die epische Erzählerstimme des Intros entsteht vorab (voice/chatterbox_final.py auf dem CI-Server:
Chatterbox, Stimme nach den frei gespendeten Aufnahmen von Thorsten Müller) und wird hier mit
epic_narrator_chain nachbearbeitet. Piper wird nur für die Soldaten gebraucht und erst dann geladen.
"""
from __future__ import annotations

import re
from dataclasses import dataclass
from pathlib import Path

import shutil
import subprocess
import tempfile

import numpy as np

import dsp

OUT_SR = 44100


@dataclass
class VoiceSpec:
    model: str                 # Dateiname des Modells (ohne Pfad)
    speaker: int | None = None
    length_scale: float = 1.0
    noise_scale: float = 0.667
    noise_w: float = 0.8
    pitch_semitones: float = 0.0   # Nachträgliche Tonhöhenänderung (leichtes Umfärben)


_VOICE_CACHE: dict = {}


def load_voice(models_dir: Path, name: str):
    from piper.voice import PiperVoice  # erst hier: Piper wird nur für die Soldaten gebraucht
    if name not in _VOICE_CACHE:
        _VOICE_CACHE[name] = PiperVoice.load(models_dir / name)
    return _VOICE_CACHE[name]


# Pausen zwischen Satzteilen (Sekunden)
PAUSE = {".": 0.55, "!": 0.5, "?": 0.55, ":": 0.38, "–": 0.32, ";": 0.35}


def split_segments(text: str) -> list[tuple[str, float]]:
    """Teilt einen Satz an Satzzeichen mit eigener Pause; Kommas übernimmt Piper selbst."""
    parts = re.split(r"(\s+–\s+|(?<=[.!?:;])\s+)", text.strip())
    segs: list[tuple[str, float]] = []
    buf = ""
    for p in parts:
        if not p:
            continue
        if re.fullmatch(r"\s+–\s+", p):
            if buf:
                segs.append((buf.strip(), PAUSE["–"]))
                buf = ""
        elif re.fullmatch(r"\s+", p):
            continue
        else:
            if buf:
                segs.append((buf.strip(), PAUSE.get(buf.strip()[-1], 0.3)))
            buf = p
    if buf:
        segs.append((buf.strip(), 0.0))
    return segs


def synthesize(models_dir: Path, spec: VoiceSpec, text: str) -> tuple[np.ndarray, int]:
    voice = load_voice(models_dir, spec.model)
    from piper.voice import SynthesisConfig
    cfg = SynthesisConfig(speaker_id=spec.speaker, length_scale=spec.length_scale,
                          noise_scale=spec.noise_scale, noise_w_scale=spec.noise_w, normalize_audio=False)
    pieces = []
    sr = voice.config.sample_rate
    for seg, pause in split_segments(text):
        chunks = list(voice.synthesize(seg, syn_config=cfg))
        audio = np.concatenate([c.audio_float_array for c in chunks]).astype(np.float32)
        audio = dsp.trim_silence(audio, sr, -42, 0.02)
        pieces.append(audio)
        if pause > 0:
            pieces.append(np.zeros(int(pause * sr), dtype=np.float32))
    return np.concatenate(pieces), sr


def pitch_shift(x: np.ndarray, sr: int, semitones: float) -> np.ndarray:
    """Einfaches Umfärben per Neuabtastung (verändert Tonhöhe und Dauer leicht – für kleine Werte gedacht)."""
    if abs(semitones) < 1e-3:
        return x
    factor = 2 ** (semitones / 12)
    n = int(round(len(x) / factor))
    from scipy import signal
    return signal.resample(x, n).astype(np.float32)


def narrator_chain(x: np.ndarray, sr: int, ir: np.ndarray, target_lufs: float = -16.0) -> np.ndarray:
    y = dsp.resample(x, sr, OUT_SR)
    y = dsp.trim_silence(y, OUT_SR, -45, 0.04)
    y = dsp.eq(y, OUT_SR, [
        ("highpass", 75, 0.707, 0),        # Rumpeln weg
        ("lowshelf", 210, 0.707, 2.0),     # Wärme
        ("peak", 3100, 1.0, -1.2),         # etwas weniger Schärfe
        ("highshelf", 7200, 0.707, -2.5),  # sanft abgerundete Höhen
        ("lowpass", 10500, 0.707, 0),
    ])
    y = dsp.compressor(y, OUT_SR, threshold_db=-24, ratio=2.2, attack=0.006, release=0.15)
    y = np.concatenate([np.zeros(int(0.03 * OUT_SR), np.float32), y, np.zeros(int(0.45 * OUT_SR), np.float32)])
    y = dsp.reverb(y, ir, wet=0.11, keep_length=True)   # dezenter Raumklang
    y = dsp.fade(y, OUT_SR, 0.01, 0.25)
    return dsp.normalize(y, OUT_SR, target_lufs, ceiling_db=-1.7)


# Epischer Erzähler: Wärme, weniger Schärfe, minimal langsamer, sanfte Kompression und Hall wie in
# einer großen Burghalle (dieselbe Kette wie bei den Hörproben, die ausgewählt wurden).
EPIC_SOX = ["gain", "-4", "highpass", "65", "lowpass", "12000", "bass", "+4", "110", "0.7q", "equalizer", "3200", "1.2q", "-1.5",
            "tempo", "-s", "0.97", "compand", "0.02,0.25", "-70,-70,-45,-28,-15,-12,0,-6", "-3", "-90", "0.05",
            "pad", "0.03", "1.6", "reverb", "42", "45", "100", "0", "22", "-5"]


# Natürlicher Erzähler: für Stimmen, die schon ausdrucksstark und menschlich klingen (Qwen3-TTS) – kein
# Zeitstrecken, nur etwas Wärme, sanfte Kompression und ein Hauch großer Halle, damit nichts künstlich wirkt.
NATURAL_SOX = ["gain", "-3", "highpass", "50", "lowpass", "14000", "equalizer", "120", "1.0q", "+2",
               "compand", "0.01,0.20", "-70,-70,-40,-30,-15,-14,0,-8", "-2", "-90", "0.05",
               "pad", "0.03", "1.4", "reverb", "24", "45", "80", "0", "12", "-7"]

# Studio-Erzähler (seit 1.0 Beta 17): für VoxCPM2, das schon mit 48 kHz klar und menschlich klingt. Nur das Nötigste wie bei
# einer echten Sprachaufnahme: Rumpeln weg, ein wenig Wärme und Nähe, Zischlaute etwas zahmer, sanft verdichtet und ein kaum
# hörbarer Raum. Die Höhen bleiben offen, damit Atem und Rauheit der Stimme erhalten bleiben.
STUDIO_SOX = ["gain", "-3", "highpass", "45", "equalizer", "140", "0.9q", "+1.5", "equalizer", "350", "1.0q", "-1.0",
              "equalizer", "6800", "2.0q", "-1.5", "compand", "0.008,0.18", "-70,-70,-45,-38,-24,-20,0,-8", "-1", "-90", "0.05",
              "pad", "0.03", "1.2", "reverb", "14", "50", "60", "0", "10", "-9"]

NARRATOR_CHAINS = {"epic": EPIC_SOX, "natural": NATURAL_SOX, "studio": STUDIO_SOX}


_NATUR_RAUM: list | None = None
_ATEM: list | None = None


def luft_holen(y: np.ndarray, seed: int) -> np.ndarray:
    """Der künstliche Sprecher holt nie Luft, und seine Pausen sind vollkommen still – ein Mensch atmet. Vor längeren Sätzen kommt darum ein
    echter, leiser Atemzug in die Pause (atem.npz: aus gemeinfreien Lesungen); sie wird dafür so lang, wie er braucht."""
    global _ATEM
    if _ATEM is None:
        with np.load(Path(__file__).with_name("atem.npz")) as d:
            _ATEM = [d[k].astype(np.float32) / 4096.0 for k in sorted(d.files)]     # an der lautesten Stelle ist der Effektivwert 1
    rng = np.random.default_rng(seed)
    h = int(0.01 * OUT_SR)
    n = len(y) // h
    e = 20 * np.log10(np.sqrt((y[:n * h].reshape(n, h) ** 2).mean(axis=1)) + 1e-7)
    laut = float(np.percentile(e, 90))
    # Sätze und Satzteile: gesprochen wird, wo es nicht mehr als 26 dB leiser ist; kurze Lücken gehören dazu
    teile: list[list[int]] = []
    for i in np.where(e > laut - 26)[0]:
        if teile and i - teile[-1][1] <= 20:
            teile[-1][1] = int(i) + 1
        else:
            teile.append([int(i), int(i) + 1])
    stuecke, zuege, bis, dazu, seit, letzter = [], [], 0, 0, 9.0, -1
    for k, (a, b) in enumerate(teile):
        pause = (a - teile[k - 1][1]) * 0.01 if k else 9.0
        dauer = (b - a) * 0.01
        if dauer >= 1.1 and seit >= 1.8 and pause >= 0.27:
            letzter = int(rng.choice([i for i in range(len(_ATEM)) if i != letzter]))
            zug = _ATEM[letzter] * dsp.undb(laut - rng.uniform(24.0, 28.0) - (2.0 if k == 0 else 0.0))
            vor, nach = rng.uniform(0.08, 0.14), rng.uniform(0.045, 0.085)
            # am Anfang kommt der Atemzug davor; sonst wird die Pause an ihrer stillsten Stelle so weit gedehnt, dass er hineinpasst
            fehlt = int(max(0.0, len(zug) / OUT_SR + nach + (vor - pause if k else 0.0)) * OUT_SR)
            naht = (teile[k - 1][1] + int(np.argmin(e[teile[k - 1][1]:a]))) * h if k else 0
            stuecke += [y[bis:naht], np.zeros(fehlt, np.float32)]
            bis, dazu, seit = naht, dazu + fehlt, 0.0
            zuege.append((a * h + dazu - int(nach * OUT_SR) - len(zug), zug))
        seit += dauer
    y = np.concatenate([*stuecke, y[bis:]]).astype(np.float32)
    for ab, zug in zuege:
        ab = max(0, ab)
        y[ab:ab + len(zug)] += zug
    # die Luft im Raum: ganz leises, dumpfes Rauschen statt vollkommener Stille zwischen den Wörtern
    from scipy import signal
    luft = signal.sosfilt(signal.butter(1, [90, 2600], "band", fs=OUT_SR, output="sos"), rng.standard_normal(len(y)))
    return y + (luft / luft.std() * dsp.undb(laut - 54.0)).astype(np.float32)


def natur_narrator_chain(x: np.ndarray, sr: int, target_lufs: float = -16.0) -> np.ndarray:
    """Der Erzähler (seit 1.0 Beta 17 „Wolfgang“ aus ZONOS3-Mini): fast unbearbeitet, damit er nach einem Menschen klingt. Er holt Luft
    (:func:`luft_holen`), Rumpeln kommt weg, eine Spur Wärme und ein kleiner, holzgetäfelter Raum mit leisen, dumpfen Echos dazu – kein
    Verdichten, kein Zähmen der Zischlaute, kein Hall. Genau das hatte vorher wie „Autotune“ geklungen. Das Ergebnis ist Stereo."""
    global _NATUR_RAUM
    from scipy import signal
    y = dsp.resample(np.asarray(x, np.float32), sr, OUT_SR)
    y = y if y.ndim == 1 else y[:, 0]
    y = dsp.trim_silence(y, OUT_SR, -45, 0.04).reshape(-1)
    y = luft_holen(dsp.fade(y, OUT_SR, 0.008, 0.02).reshape(-1), len(y))
    y = dsp.eq(y, OUT_SR, [("highpass", 40, 0.707, 0), ("lowshelf", 150, 0.707, 1.5), ("highshelf", 9000, 0.707, -1.0)]).reshape(-1)
    y = np.concatenate([np.zeros(int(0.03 * OUT_SR), np.float32), dsp.fade(y, OUT_SR, 0.03, 0.02), np.zeros(int(0.7 * OUT_SR), np.float32)])
    if _NATUR_RAUM is None:
        rng = np.random.default_rng(2)
        n = int(0.32 * OUT_SR)
        _NATUR_RAUM = []
        for _ in range(2):
            echo = np.zeros(n)
            for _ in range(26):
                t = int(rng.uniform(0.007, 0.28) * OUT_SR)
                echo[t] += rng.choice([-1, 1]) * np.exp(-t / OUT_SR * 17) * rng.uniform(0.5, 1.0)
            _NATUR_RAUM.append(signal.sosfilt(signal.butter(1, 3800, "low", fs=OUT_SR, output="sos"), echo))
    aus = np.stack([y + 0.10 * signal.oaconvolve(y, echo)[:len(y)] for echo in _NATUR_RAUM], axis=1)
    aus = dsp.fade(aus.astype(np.float32), OUT_SR, 0.0, 0.25)
    aus = aus * dsp.undb(target_lufs - dsp.lufs(aus, OUT_SR))
    return dsp.limiter(aus, OUT_SR, -1.2)


def epic_narrator_chain(x: np.ndarray, sr: int, target_lufs: float = -16.0, style: str = "epic") -> np.ndarray:
    """Nachbearbeitung der vorab erzeugten Erzählerzeilen (benötigt sox); style = "epic", "natural", "studio" oder "natur" (ohne sox)."""
    if style == "natur":
        return natur_narrator_chain(x, sr, target_lufs)
    if shutil.which("sox") is None:
        raise RuntimeError("Für die epische Erzählerstimme wird 'sox' benötigt (z. B. apt install sox).")
    y = dsp.resample(x, sr, OUT_SR)
    y = dsp.trim_silence(y, OUT_SR, -45, 0.04)
    with tempfile.TemporaryDirectory() as tmp:
        src, dst = Path(tmp) / "in.wav", Path(tmp) / "out.wav"
        dsp.write_wav(y, OUT_SR, src)
        subprocess.run(["sox", str(src), "-r", str(OUT_SR), "-c", "1", str(dst), *NARRATOR_CHAINS[style]], check=True)
        y, _ = dsp.read_wav(dst)
    y = dsp.fade(y, OUT_SR, 0.01, 0.4)
    return dsp.normalize(y, OUT_SR, target_lufs, ceiling_db=-1.7)


def soldier_chain(x: np.ndarray, sr: int, ir: np.ndarray, pitch: float = 0.0, target_lufs: float = -15.0) -> np.ndarray:
    y = pitch_shift(x, sr, pitch)
    y = dsp.resample(y, sr, OUT_SR)
    y = dsp.trim_silence(y, OUT_SR, -42, 0.02)
    y = dsp.eq(y, OUT_SR, [
        ("highpass", 90, 0.707, 0),
        ("lowshelf", 180, 0.707, 1.5),
        ("peak", 2200, 0.9, 1.5),          # mehr Präsenz/Durchsetzungskraft im Spiel
        ("highshelf", 8000, 0.707, -2.0),
        ("lowpass", 11000, 0.707, 0),
    ])
    y = dsp.compressor(y, OUT_SR, threshold_db=-22, ratio=3.0, attack=0.004, release=0.1)
    y = np.concatenate([y, np.zeros(int(0.12 * OUT_SR), np.float32)])
    y = dsp.reverb(y, ir, wet=0.05, keep_length=True)
    y = dsp.fade(y, OUT_SR, 0.004, 0.06)
    return dsp.normalize(y, OUT_SR, target_lufs, ceiling_db=-1.6)
