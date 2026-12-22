"""Schneidet aus dem gesungenen Lied den doppelten Refrain für das Intro und merkt sich, wann was gesungen wird (seit 1.0 Beta 17).

Das Lied („Flieg, Drache, flieg“, eigener Text) ist mit dem freien Musikmodell ACE-Step 1.5 (MIT-Lizenz) gesungen und gespielt: deutsch von
einem Barden (Zufallszahl 1202), englisch von einer Sängerin (2101), beide 72 Schläge je Minute in d-Moll wie die Filmmusik des Intros
(intro_musik.py). Gebraucht werden das ganze Lied (lied_de05.flac) und die abgetrennte Gesangsspur (de05_vocals.flac).

  python3 tools/audio/lied_refrain.py ORDNER_DE ORDNER_EN ZIEL      – schreibt ZIEL/refrain_de.wav, ZIEL/refrain_en.wav und gesang.json
  python3 tools/audio/build_audio.py … --parts music --song ZIEL"""
import json
import sys
from pathlib import Path

import numpy as np
import soundfile

sys.path.insert(0, str(Path(__file__).resolve().parent))
import dsp  # noqa: E402
from intro_musik import REFRAIN_TAKTE, SR, TAKT, VORLAUF  # noqa: E402

# Wo im Lied der Refrain beginnt (der erste volle Schlag; „Flieg,“ ist Auftakt) und was wann gesungen wird (Sekunden im Lied, am Gesang
# gemessen). Die Bilder wechseln mit den Zeilen; „hit“: der Schlag, auf den ein Bild hinausläuft (alles in Takten ab dem Refrain).
FASSUNGEN = {
    "de": dict(kennung="de05", ab=141.28,
               zeilen=[(140.16, 143.2), (143.24, 146.4), (146.58, 149.88), (149.9, 153.1), (153.4, 156.5), (156.54, 159.85), (159.9, 163.2), (163.24, 167.6)],
               bilder=[("ride", -0.34), ("watch", 0.5), ("break", 1.5, 2.0), ("light", 2.52, 3.22), ("charge", 3.5), ("dawn", 4.5), ("morning", 5.5, 7.22)]),
    "en": dict(kennung="en01", ab=158.28,
               zeilen=[(157.46, 163.2), (163.98, 170.0), (170.76, 175.7), (175.86, 184.6)],
               bilder=[("ride", -0.25), ("watch", 1.7), ("break", 3.7, 4.7), ("light", 5.3, 6.98), ("morning", 7.08)]),
}


def ausschnitt(ordner: Path, f: dict) -> np.ndarray:
    """Der Refrain mit VORLAUF Sekunden davor (blendet sich unter die Musik ein); mit dem letzten Takt übernimmt das Orchester des Intros,
    nur die Stimme klingt noch aus."""
    def lade(name: str, bis: float) -> np.ndarray:
        sr = soundfile.info(ordner / name).samplerate
        x, _ = soundfile.read(ordner / name, start=int((f["ab"] - VORLAUF) * sr), stop=int(bis * sr), dtype="float32", always_2d=True)
        return x if sr == SR else dsp.resample(x, sr, SR)
    ende = f["ab"] + REFRAIN_TAKTE * TAKT
    ganz, stimme = lade(f"lied_{f['kennung']}.flac", ende + 0.16), lade(f"{f['kennung']}_vocals.flac", ende + 1.7)
    ein = int(1.35 * SR)
    ganz[:ein] *= np.sin(np.linspace(0, np.pi / 2, ein, dtype=np.float32))[:, None]
    aus = int(0.16 * SR)
    huelle = np.cos(np.linspace(0, np.pi / 2, aus, dtype=np.float32))
    ganz[-aus:] *= huelle[:, None]
    # der Nachklang der letzten Silbe: genau dort beginnen, wo das Ganze verklingt
    y = np.zeros((max(len(ganz), len(stimme)), 2), np.float32)
    y[:len(ganz)] = ganz
    a = len(ganz) - aus
    nach = stimme[a:].copy()
    nach[:aus] *= np.sqrt(np.maximum(0.0, 1.0 - huelle ** 2))[:, None]
    nach *= (np.linspace(1.0, 0.0, len(nach), dtype=np.float32) ** 1.5)[:, None]
    y[a:a + len(nach)] += nach
    return y


def main() -> None:
    ordner = {"de": Path(sys.argv[1]), "en": Path(sys.argv[2])}
    ziel = Path(sys.argv[3])
    ziel.mkdir(parents=True, exist_ok=True)
    zeiten = {}
    for sprache, f in FASSUNGEN.items():
        y = ausschnitt(ordner[sprache], f)
        soundfile.write(ziel / f"refrain_{sprache}.wav", y * 0.7, SR, subtype="PCM_24")
        zeiten[sprache] = dict(verses=[[round(a - f["ab"], 3), round(b - f["ab"], 3)] for a, b in f["zeilen"]],
                               scenes=[dict(scene=b[0], bar=b[1], **({"hit": b[2]} if len(b) > 2 else {})) for b in f["bilder"]])
        print(sprache, round(len(y) / SR, 2), "s", round(dsp.lufs(y * 0.7, SR), 1), "LUFS")
    with open(Path(__file__).with_name("gesang.json"), "w", encoding="utf-8") as datei:
        json.dump(zeiten, datei, indent=1)
        datei.write("\n")


if __name__ == "__main__":
    main()
