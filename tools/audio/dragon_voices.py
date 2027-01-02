#!/usr/bin/env python3
"""
Eigene Stimmen der Drachen nach ihrem Element (4.0.5). Bis 4.0.4 teilten sich alle Drachen – die sechs Elementardrachen, Nyxar
und die eigenen Drachen des Spielers – eine Stimme aus dragon_sounds.py (Pulse durch einen großen Rachen), nur höher oder tiefer
gestimmt; die Bosse stöhnten bei Treffern sogar mit dem „Uff“ des Spielers. Jetzt hat jedes Element seine eigene Stimme, gebaut
mit den Bausteinen aus natur.py (Stimmlippen, die Puls für Puls schwingen, ein großer Rachen, Atem):

- Feuer: kräftig und rau, ein Fauchen mit knisternder Glut.
- Eis: heller und zischend, im Atem knackt das Eis.
- Blitz: schnarrend wie unter Strom, dazu Funken.
- Natur: warm und brummend, raschelndes Laub.
- Erde: die tiefste und rauste, mahlender Kies.
- Wasser: gurgelnd, ein langes Rufen wie ein Wal, Blasen.
- Schatten (Nyxar): hohl und gehaucht, mit Flüstern und weitem Hall.

Je Element: 4 Ruhe-Laute (Atem und Grollen, Schnauben, Knurren, ein ferner Ruf), 3 Schmerz, 2 Tod, 3 Gebrüll. Die Tonhöhe der
eigenen Drachen stellt das Spiel nach dem Alter ein (Schlüpfling 1,7 … Ältester 0,8); gebaut ist für einen ausgewachsenen Drachen.

Aufruf (aus dem Projektordner):
    python3 tools/audio/dragon_voices.py [--only name …] [--preview /pfad]
Ergebnis:
    src/main/resources/assets/kingdomsatwar/sounds/entity/dragon/<element>_<art><n>.ogg
    Einträge "entity.<element>_dragon.<art>" in assets/kingdomsatwar/sounds.json
"""
from __future__ import annotations

import argparse
import json
import sys
import zlib
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))

from ambience_dsp import apply_room, fade_edges, filt, rng, room, trim_tail  # noqa: E402
from dragon_sounds import fit_lufs, zap  # noqa: E402
from dsp import write_ogg  # noqa: E402
from dungeon_voices import hiss, leer  # noqa: E402
from monster_sounds import SR, bubbles, crackle, mix_at, norm, whisper  # noqa: E402
from wild_voices import eis, laub  # noqa: E402
import natur  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
SOUNDS = ROOT / "src/main/resources/assets/kingdomsatwar/sounds"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
FOLDER = "entity/dragon"


class E:
    """Ein Element: Grundton des Gebrülls (Hz), Größe des Rachens, Rauheit, Unterharmonische, Hauch, Nase, Zittern, Klangfarbe,
    Hall."""

    def __init__(self, f0: float, groesse: float, rau: float, unter: float, hauch: float, nase: float = 0.1, jitter: float = 0.04,
                 neigung: float = 0.3, hall: float = 1.0):
        self.f0, self.groesse, self.rau, self.unter, self.hauch = f0, groesse, rau, unter, hauch
        self.nase, self.jitter, self.neigung, self.hall = nase, jitter, neigung, hall


# Runde 23/24: tief (110–170 Hz) durch einen riesigen Rachen (2–2,7) hörte die Hörprobe als Furz, Motor oder Geräusch; am
# natürlichsten klang ein Gebrüll um 260 Hz durch einen mittelgroßen Rachen (1,7), rau, gehaucht, mit leichtem Zittern, darunter
# ein Knurren als Brust – die Größe kommt aus Knurren, Atem und Hall, nicht aus der Tonhöhe
ELEMENTE = {
    "fire": E(255, 1.7, 0.75, 0.15, 0.65),
    "ice": E(300, 1.55, 0.55, 0.1, 0.75),
    "lightning": E(275, 1.6, 0.9, 0.2, 0.6, jitter=0.06),
    "nature": E(235, 1.75, 0.55, 0.12, 0.65, nase=0.25),
    "earth": E(215, 1.85, 0.85, 0.2, 0.6),
    "water": E(240, 1.8, 0.5, 0.12, 0.7, nase=0.2),
    # (mit noch mehr Hall wurde aus dem Todesschrei Musik)
    "shadow": E(245, 1.7, 0.65, 0.15, 0.85, hall=1.25),
}


# ====================================================================================================== Bausteine

def ruf(e: E, d: float, seed: int, f0: float, kurve, vokale, laut, rau: float | None = None, knarren: float = 0.3,
        hauch: float | None = None, vibrato: float = 0.03, vibrato_hz: float = 6.5, nase: float | None = None,
        groesse: float | None = None) -> np.ndarray:
    """Die Stimme eines Drachen: Kurven relativ zur Dauer (0…1), Tonhöhe relativ zu f0; ein leichtes Zittern der großen Kehle."""
    s = natur.stimme(d, seed, f0=[(p * d, f0 * k) for p, k in kurve], vokale=[(p * d, v) for p, v in vokale],
                     groesse=e.groesse if groesse is None else groesse, nase=e.nase if nase is None else nase,
                     rau=e.rau if rau is None else rau, unter=e.unter, hauch=e.hauch if hauch is None else hauch, jitter=e.jitter,
                     shimmer=0.18, neigung=e.neigung, knarren=knarren, vibrato=vibrato, vibrato_hz=vibrato_hz,
                     lautstaerke=[(p * d, a) for p, a in laut], sr=SR)
    return filt(s, "high", 120, SR, 2)


def brust(d: float, seed: int, puls: float = 38.0, laut=None) -> np.ndarray:
    """Das Knurren aus der Brust unter dem Gebrüll (ein mittelgroßer Rachen – ein großer klang wie ein Motor)."""
    return natur.knurren(d, seed, puls=puls, groesse=1.6, hauch=0.7, nase=0.3, lautstaerke=laut, sr=SR)


def atem(e: E, d: float, seed: int, ein: bool = False, vokal: str = "a") -> np.ndarray:
    """Der Atem eines großen Rachens (ohne den tiefen Stoß, der wie eine Explosion klingt)."""
    return filt(natur.atem(d, seed, ein=ein, groesse=e.groesse + 0.1, vokal=vokal, sr=SR), "high", 200, SR, 2)


def schnauben(e: E, seed: int, d: float = 0.4) -> np.ndarray:
    return filt(natur.atem(d, seed, groesse=e.groesse + 0.1, schnauben=True, sr=SR), "high", 250, SR, 2)


def knurren(d: float, seed: int, puls: float = 32.0) -> np.ndarray:
    """Ein leises Knurren in Ruhe – mit kleinem Rachen (1,35); ein großer hörte sich wie ein Motorrad an."""
    return natur.knurren(d, seed, puls=puls, groesse=1.35, hauch=0.75, nase=0.4, sr=SR)


def textur(name: str, d: float, seed: int, staerke=None) -> np.ndarray:
    """Was das Element mitbringt: Glut, Eis, Funken, Laub, Kies, Wasser, Flüstern."""
    n = int(d * SR)
    env = natur.kurve(n, SR, staerke or [(0, 0), (d * 0.15, 1), (d * 0.75, 0.8), (d, 0)])
    r = rng(seed)
    if name == "fire":
        y = norm(crackle(d, seed, 70, lo=1500, hi=6500)[:n]) + 0.6 * hiss(d, seed + 1, 900, 4000, wellen=2)[:n]
    elif name == "ice":
        y = norm(eis(d, seed, 35)[:n]) + 0.5 * hiss(d, seed + 1, 3000, 9000, wellen=1)[:n]
    elif name == "lightning":
        y = norm(crackle(d, seed, 140, lo=2500, hi=9000)[:n])
        for k in range(int(r.integers(2, 5))):
            z = zap(r.uniform(2500, 4000), r.uniform(600, 1200), r.uniform(0.05, 0.12), seed + 10 + k)
            mix_at(y, z, r.uniform(0, d * 0.8), r.uniform(0.4, 0.8))
    elif name == "nature":
        y = laub(d, seed, dichte=400)[:n]
    elif name == "earth":
        # mahlender Kies (ohne tiefes Grollen – das hörte die Hörprobe als Furz)
        y = norm(crackle(d, seed, 260, lo=500, hi=3500)[:n])
    elif name == "water":
        y = norm(bubbles(d, seed, 25, 150, 600, cycles=(4, 9))[:n])
    else:
        y = whisper(d, seed, [(0, 0), (0.2, 1), (0.8, 0.8), (1, 0)], rate=4.0, shift=0.9)[:n]
    y = np.pad(y, (0, max(0, n - len(y))))[:n]
    return norm(y * env)


# ====================================================================================================== Laute

def ruhe(name: str, seed: int) -> np.ndarray:
    """Vier Arten: Atem mit leisem Grollen, Schnauben und ein geschlossenes „hmm“, ein Knurren, ein ferner Ruf."""
    e = ELEMENTE[name]
    r = rng(seed)
    art = seed % 4
    if art == 0:
        d = r.uniform(1.6, 2.1)
        y = leer(d + 1.0)
        mix_at(y, 0.6 * atem(e, d * 0.45, seed, ein=True), 0.0, 1.0)
        mix_at(y, knurren(d * 0.6, seed + 1, puls=r.uniform(26, 34)), d * 0.42, 0.7)
        mix_at(y, 0.7 * atem(e, d * 0.6, seed + 2), d * 0.45, 0.8)
        mix_at(y, textur(name, d * 0.6, seed + 3), d * 0.45, 0.2)
        return y
    if art == 1:
        # ein Schnauben und ein kurzes Knurren (ein geschlossenes „hmm“ hörte die Hörprobe als Geräusch)
        d = r.uniform(0.6, 0.9)
        teile = [0.8 * schnauben(e, seed + 1), r.uniform(0.12, 0.25), knurren(d, seed, puls=r.uniform(30, 36))]
        y = natur.folge(teile + [0.4], SR)
        mix_at(y, textur(name, 0.5, seed + 3), 0.0, 0.18)
        return y
    if art == 2:
        d = r.uniform(1.1, 1.5)
        y = leer(d + 0.6)
        mix_at(y, knurren(d, seed, puls=r.uniform(30, 38)), 0.0, 1.0)
        mix_at(y, textur(name, d, seed + 3), 0.0, 0.25)
        return y
    # ein ferner Ruf; beim Wasserdrachen lang und gleitend wie ein Wal
    if name == "water":
        d = r.uniform(1.6, 2.1)
        v = ruf(e, d, seed, e.f0 * 0.9, [(0, 0.8), (0.3, 1.15), (0.6, 1.05), (1, 0.75)], [(0, "u"), (0.4, "o"), (1, "u")],
                [(0, 0), (0.2, 1), (0.75, 0.8), (1, 0)], rau=0.2, knarren=0.0, hauch=0.4, vibrato=0.012, vibrato_hz=4.5)
    else:
        # nicht zu hoch (die Eisdrachen-Stimme um 285 Hz hörte die Hörprobe als Taube)
        d = r.uniform(0.8, 1.1)
        v = ruf(e, d, seed, min(e.f0 * 0.95, 240.0), [(0, 0.85), (0.25, 1.05), (0.7, 0.95), (1, 0.7)], [(0, "o"), (0.3, "a"), (1, "ɔ")],
                [(0, 0), (0.12, 1), (0.7, 0.8), (1, 0)], rau=max(e.rau, 0.65), knarren=0.4)
    y = leer(d + 0.8)
    mix_at(y, v, 0.0, 0.85)
    mix_at(y, textur(name, d, seed + 3), 0.0, 0.2)
    return y


def schmerz(name: str, seed: int) -> np.ndarray:
    """Ein kurzer, rauer Aufschrei: steil hinauf, dann fallend; dazu ein Stoß des Elements."""
    e = ELEMENTE[name]
    r = rng(seed)
    # (Runde 26: ein kurzes Brüllen mit Knurren darunter klang nicht natürlicher als dieser Schrei)
    d = r.uniform(0.45, 0.65)
    y = leer(d + 0.5)
    mix_at(y, ruf(e, d, seed, e.f0 * r.uniform(1.15, 1.25), [(0, 0.8), (0.15, 1.0), (0.5, 0.9), (1, 0.65)], [(0, "a"), (0.6, "a"), (1, "ə")],
                  [(0, 0), (0.05, 1), (0.4, 0.85), (1, 0)], rau=min(1.0, e.rau + 0.1), knarren=0.4, hauch=min(0.9, e.hauch + 0.1)), 0.0, 1.0)
    mix_at(y, 0.5 * atem(e, d * 0.8, seed + 1, vokal="a"), 0.0, 0.4)
    mix_at(y, textur(name, d, seed + 2, [(0, 0), (d * 0.05, 1), (d, 0)]), 0.0, 0.2)
    return y


def tod(name: str, seed: int) -> np.ndarray:
    """Ein letztes, langes Brüllen, das bricht und in ein Röcheln sinkt, ein letzter Atem; dann schlägt der Leib auf."""
    e = ELEMENTE[name]
    r = rng(seed)
    d = r.uniform(2.2, 2.7)
    y = leer(d + 2.2)
    laut = [(0, 0), (0.07, 1), (0.45, 0.85), (0.8, 0.4), (1, 0)]
    mix_at(y, ruf(e, d, seed, e.f0, [(0, 0.8), (0.15, 1.0), (0.45, 0.9), (0.75, 0.65), (1, 0.45)],
                  [(0, "o"), (0.15, "a"), (0.45, "a"), (0.75, "o"), (1, "u")], laut, knarren=0.7), 0.0, 1.0)
    mix_at(y, brust(d, seed + 5, puls=34, laut=[(p * d, a) for p, a in laut]), 0.0, 0.35)
    mix_at(y, 0.6 * atem(e, d, seed + 1, vokal="a"), 0.0, 0.3)
    mix_at(y, 0.7 * atem(e, 1.2, seed + 2, vokal="ə"), d * 0.95, 0.6)
    mix_at(y, natur.aufschlag("erde", seed + 3, kraft=1.0, groesse=3.0), d + 0.6, 0.8)
    mix_at(y, textur(name, d + 1.0, seed + 4, [(0, 0), (0.3, 0.8), (d, 0.6), (d + 1.0, 0)]), 0.0, 0.22)
    return y


def gebruell(name: str, seed: int) -> np.ndarray:
    """
    Das Brüllen: Anlauf aus der Brust, der Rachen öffnet sich weit („a“), die Stimme steigt, bricht rau und fällt; darunter der
    große Atem und ein Grollen, darüber das Element (Fauchen, Eis, Funken, Laub, Kies, Wasser, Flüstern).
    """
    e = ELEMENTE[name]
    r = rng(seed)
    d = r.uniform(2.0, 2.6)
    y = leer(d + 1.4)
    laut = [(0, 0), (0.08, 0.6), (0.2, 1), (0.75, 0.85), (0.9, 0.5), (1, 0)]
    mix_at(y, ruf(e, d, seed, e.f0 * r.uniform(0.95, 1.05), [(0, 0.7), (0.15, 0.95), (0.35, 1.0), (0.65, 0.95), (0.85, 0.8), (1, 0.6)],
                  [(0, "o"), (0.15, "a"), (0.7, "a"), (1, "ɔ")], laut, knarren=0.35), 0.0, 1.0)
    mix_at(y, brust(d, seed + 5, laut=[(p * d, a) for p, a in laut]), 0.0, 0.45)
    mix_at(y, atem(e, d, seed + 1, vokal="a"), 0.0, 0.3)
    mix_at(y, textur(name, d, seed + 3, [(0, 0), (d * 0.2, 1), (d * 0.8, 0.7), (d, 0)]), 0.0, 0.18)
    return y


# ====================================================================================================== Tabelle

# Name: (Funktion, Abwandlungen, Art, Raum (Größe, Anteil), Pegel LUFS)
ARTEN = {"ambient": (ruhe, 4, (0.9, 0.12), -19.0), "hurt": (schmerz, 3, (0.8, 0.12), -15.0),
         "death": (tod, 2, (1.6, 0.2), -14.0), "roar": (gebruell, 3, (1.8, 0.2), -13.0)}
SYNTH = {f"{el}_{art}": (fn, anz, raum, pegel) for el in ELEMENTE for art, (fn, anz, raum, pegel) in ARTEN.items()}
# Reichweite (Blöcke) wie bisher beim Drachen
WEIT = {"ambient": 32, "hurt": 32, "death": 64, "roar": 96}
EVENTS = {f"entity.{el}_dragon.{art}": (f"{el}_{art}", WEIT[art]) for el in ELEMENTE for art in ARTEN}


def files_of(name: str) -> list[str]:
    return [f"kingdomsatwar:{FOLDER}/{name}{i + 1}" for i in range(SYNTH[name][1])]


def render(name: str, preview: Path | None) -> list[str]:
    fn, count, space, level = SYNTH[name]
    el = name.rsplit("_", 1)[0]
    out = SOUNDS / FOLDER
    out.mkdir(parents=True, exist_ok=True)
    for i in range(count):
        x = fn(el, 9100 + i * 61 + zlib.crc32(name.encode()) % 971)
        x = apply_room(x, room(SR, space[0] * ELEMENTE[el].hall, 5200 + i, stereo=False, damping=5500), space[1] * ELEMENTE[el].hall)
        x = filt(x, "high", 40.0, SR, 2)
        x = trim_tail(x, SR, -55.0)
        x = fade_edges(x, SR, 0.002, 0.05)
        x = fit_lufs(x, level)
        write_ogg(x.astype(np.float32), SR, out / f"{name}{i + 1}.ogg", quality=5.0)
        if preview is not None:
            from ambience import spectrogram
            spectrogram(x, SR, preview / f"{name}{i + 1}.png", f"{name}{i + 1}")
            from dsp import write_wav
            write_wav(x.astype(np.float32), SR, preview / f"{name}{i + 1}.wav")
    print(f"  {name}: {count} Varianten", flush=True)
    return files_of(name)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--preview", type=Path, help="Ordner für Spektrogramme")
    ap.add_argument("--only", nargs="*", help="nur diese Klänge neu erzeugen (Namen wie fire_roar oder ein ganzes Element: ice)")
    args = ap.parse_args()
    if args.preview:
        args.preview.mkdir(parents=True, exist_ok=True)
    wahl = set(args.only or [])
    rendered = {}
    for name in SYNTH:
        if not wahl or name in wahl or name.rsplit("_", 1)[0] in wahl:
            rendered[name] = render(name, args.preview)
        else:
            rendered[name] = files_of(name)
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    for key, (sound, reach) in EVENTS.items():
        old = data.get(key, {})
        data[key] = {"sounds": [{"name": f, "attenuation_distance": reach} for f in rendered[sound]],
                     "subtitle": old.get("subtitle", f"subtitles.kingdomsatwar.{key}")}
    SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(EVENTS)} Klangereignisse geschrieben")


if __name__ == "__main__":
    main()
