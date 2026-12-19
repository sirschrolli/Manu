#!/usr/bin/env python3
"""
Die letzten Leihgaben (4.0.9): Zauberrufe und Beschwörungen der Wesen, die bis 4.0.8 mit der Stimme des Illager-Magiers aus
Minecraft zauberten. Jeder ruft und beschwört jetzt mit seiner eigenen Stimme (aus folk_voices.py, dungeon_voices.py und
wild_voices.py), gebaut wie die Zauberrufe der Erzmagier aus 4.0.6:

- Malachor, der Nekromant: ein tiefer, rauer Ruf; seine Beschwörung raunt und steigt, die Seelen flüstern
- Manuel, der Dungeon Master: ein kräftiger Ruf, eine Beschwörung mit Bariton
- der Knochenrufer: hohl und gehaucht, seine Knochen klappern
- Morvan, der Gruftkönig: eine hohle, tiefe Beschwörung, die Krone klirrt
- der Sandpharao: ein trockener, hohler Ruf, Sand rieselt, die Binden knistern
- der Schattenarchivar: er flüstert seine Zauber, die Seiten flattern

Aufruf (aus dem Projektordner):
    python3 tools/audio/spell_voices.py [--only name …] [--preview /pfad]
Ergebnis:
    src/main/resources/assets/kingdomsatwar/sounds/entity/voice/<wesen>_<art><n>.ogg
    Einträge "entity.<wesen>.cast" und "entity.<wesen>.chant" in assets/kingdomsatwar/sounds.json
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
from dragon_sounds import fit_lufs  # noqa: E402
from dsp import write_ogg  # noqa: E402
from dungeon_voices import ketten, knochen, leer, raunen  # noqa: E402
from folk_voices import ARCHIVAR, fluester_silbe, fluestern, seiten, zischlaut  # noqa: E402
from mage_voices import M, formel, hauchlaut, silbe  # noqa: E402
from monster_sounds import SR, mix_at, norm, whisper  # noqa: E402
from wild_voices import binden, sand  # noqa: E402
import natur  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
SOUNDS = ROOT / "src/main/resources/assets/kingdomsatwar/sounds"
SOUNDS_JSON = ROOT / "src/main/resources/assets/kingdomsatwar/sounds.json"
FOLDER = "entity/voice"

# Malachor raunt um 92–104 Hz und lacht um 120 Hz (folk_voices.py); Manuel spricht um 125–150 Hz (dungeon_voices.py)
MALACHOR = M(108, 1.05, 0.45, 0.5, 0.45, False, 0.03)
MANUEL = M(128, 1.0, 0.38, 0.3, 0.3, False, 0.015)


# ====================================================================================================== Bausteine

def seelen(d: float, seed: int, staerke=None) -> np.ndarray:
    """Die Seelen flüstern."""
    return norm(whisper(d, seed, staerke or [(0, 0), (0.2, 1), (0.8, 0.8), (1, 0)], rate=4.5, shift=1.1))


def ruf(m: M, seed: int, beiwerk=None) -> np.ndarray:
    """
    Ein Zauberruf wie bei den Erzmagiern: ein kraftvolles „haa!“, „heyaa!“ oder „ho-haa!“, das fällt; weich einsetzend und knapp
    eine halbe Sekunde lang (Runde 28: kurze Rufe mit hartem Einsatz hörte die Hörprobe als Knall oder Grunzen).
    """
    r = rng(seed)
    art = seed % 3
    d = r.uniform(0.42, 0.52)
    laut = [(0, 0), (0.03, 1), (d * 0.5, 0.85), (d, 0)]
    rau = m.rau + 0.1
    if art == 0:
        teile = [0.5 * hauchlaut(m, seed, "a", 0.07), silbe(m, d, seed + 1, 1.3, 0.95, "a", "a", fmitte=1.42, hauch=0.32, rau=rau, laut=laut)]
    elif art == 1:
        teile = [0.45 * hauchlaut(m, seed, "e", 0.06), silbe(m, d, seed + 1, 1.3, 0.95, "e", "a", fmitte=1.42, hauch=0.32, rau=rau, laut=laut)]
    else:
        teile = [0.45 * hauchlaut(m, seed, "o", 0.06), silbe(m, 0.14, seed + 1, 1.05, 1.1, "o", "o", hauch=0.32), 0.05,
                 0.45 * hauchlaut(m, seed + 2, "a", 0.06), silbe(m, d * 0.85, seed + 3, 1.3, 0.95, "a", "a", fmitte=1.42, hauch=0.32,
                                                                rau=rau, laut=laut)]
    v = natur.folge(teile, SR)
    t = len(v) / SR
    y = leer(t + 0.5)
    mix_at(y, v, 0.0, 1.0)
    if beiwerk is not None:
        mix_at(y, beiwerk(t + 0.2, seed + 5, [(0, 0), (0.15, 0.5), (t, 1), (t + 0.2, 0)]), 0.05, 0.12)
    return y


def beschwoerung(m: M, seed: int, beiwerk=None) -> np.ndarray:
    """Eine Beschwörung wie bei den Erzmagiern: ein Raunen, das steigt und lauter wird und in einem langen Ruf endet."""
    r = rng(seed)
    d = r.uniform(1.2, 1.6)
    v1 = formel(m, d, seed, 0.95, 1.15, 0.5, 0.9, hauch=0.45, fluestern=0.25)
    e = r.uniform(0.5, 0.65)
    va = ["a", "o"][seed % 2]
    v2 = natur.folge([0.45 * hauchlaut(m, seed + 1, va, 0.06),
                      silbe(m, e, seed + 2, 1.24, 0.95, va, "ə", fmitte=1.4, hauch=0.35, rau=m.rau + 0.1,
                            laut=[(0, 0), (0.04, 1), (e * 0.6, 0.85), (e, 0)], knarren=0.2)], SR)
    y = leer(len(v1) / SR + len(v2) / SR + 0.9)
    mix_at(y, v1, 0.0, 0.9)
    t2 = len(v1) / SR + 0.05
    mix_at(y, v2, t2, 1.0)
    if beiwerk is not None:
        mix_at(y, beiwerk(t2 + e + 0.3, seed + 4, [(0, 0), (t2, 0.6), (t2 + e * 0.3, 1), (t2 + e + 0.3, 0)]), 0.0, 0.15)
    return y


def hohl_ruf(seed: int, f0: float, groesse: float, beiwerk=None) -> np.ndarray:
    """Ein hohler Ruf der Untoten: ein gehauchtes, raues „haa“, das fällt (raunen aus dungeon_voices.py setzt weich ein)."""
    r = rng(seed)
    d = r.uniform(0.45, 0.55)
    va = ["a", "o", "ä"][seed % 3]
    v = raunen(d, seed, f0 * r.uniform(1.0, 1.08), groesse, [(0, va), (d * 0.6, "a"), (d, "ə")], rau=0.85, knarren=0.35, atem=0.6)
    y = leer(d + 0.6)
    mix_at(y, v, 0.0, 1.0)
    if beiwerk is not None:
        mix_at(y, beiwerk(d + 0.2, seed + 5, [(0, 0), (0.1, 1), (d + 0.2, 0)]), 0.0, 0.25)
    return y


def hohl_beschwoerung(seed: int, f0: float, groesse: float, beiwerk=None) -> np.ndarray:
    """Eine hohle Beschwörung: gehauchte Silben, die steigen und lauter werden, dann ein langer, hohler Ruf."""
    r = rng(seed)
    d = r.uniform(1.1, 1.5)
    teile = []
    t = 0.0
    k = 0
    while t < d:
        x = t / d
        sd = r.uniform(0.18, 0.3)
        va, vb = r.choice(["a", "o", "u", "ʌ", "ä"]), r.choice(["ə", "u", "a"])
        s = raunen(sd, seed * 7 + k, f0 * (0.95 + 0.2 * x) * r.uniform(0.97, 1.05), groesse, [(0, va), (sd, vb)], rau=0.75, knarren=0.3,
                   atem=0.8)
        teile += [(0.5 + 0.4 * x) * s, r.uniform(0.04, 0.1)]
        t += sd + 0.07
        k += 1
    v1 = natur.folge(teile, SR)
    e = r.uniform(0.6, 0.8)
    v2 = raunen(e, seed + 3, f0 * 1.25, groesse, [(0, "o"), (e * 0.3, "a"), (e, "ə")], rau=0.8, knarren=0.4, atem=0.6)
    y = leer(len(v1) / SR + e + 0.9)
    mix_at(y, v1, 0.0, 0.85)
    t2 = len(v1) / SR + 0.05
    mix_at(y, v2, t2, 1.0)
    if beiwerk is not None:
        mix_at(y, beiwerk(t2 + e + 0.3, seed + 4, [(0, 0), (t2, 0.6), (t2 + e * 0.3, 1), (t2 + e + 0.3, 0)]), 0.0, 0.25)
    return y


def huelle(x: np.ndarray, staerke) -> np.ndarray:
    return x * natur.kurve(len(x), SR, [(p, a) for p, a in staerke])[:len(x)]


def b_knochen(d: float, seed: int, staerke) -> np.ndarray:
    r = rng(seed)
    return huelle(norm(knochen(d, seed, int(r.integers(4, 7)), 0.4)), staerke)


def b_krone(d: float, seed: int, staerke) -> np.ndarray:
    r = rng(seed)
    y = leer(d)
    mix_at(y, norm(knochen(d, seed, int(r.integers(3, 5)), 0.55)), 0.0, 0.8)
    mix_at(y, norm(ketten(0.2, seed + 1, 1, 0.25)), r.uniform(0.2, d * 0.6), 0.3)
    return huelle(y, staerke)


def b_sand(d: float, seed: int, staerke) -> np.ndarray:
    y = leer(d)
    mix_at(y, norm(sand(d, seed, 300)), 0.0, 0.8)
    mix_at(y, norm(binden(d * 0.6, seed + 1, 0.6)), d * 0.2, 0.4)
    return huelle(y, staerke)


def b_seelen(d: float, seed: int, staerke) -> np.ndarray:
    return huelle(seelen(d, seed), staerke)


# ====================================================================================================== Die Zauberer

def malachor_ruf(seed: int) -> np.ndarray:
    return ruf(MALACHOR, seed, b_seelen)


def malachor_beschwoerung(seed: int) -> np.ndarray:
    return beschwoerung(MALACHOR, seed, b_seelen)


def manuel_ruf(seed: int) -> np.ndarray:
    return ruf(MANUEL, seed)


def manuel_beschwoerung(seed: int) -> np.ndarray:
    return beschwoerung(MANUEL, seed)


def knochenrufer_ruf(seed: int) -> np.ndarray:
    return hohl_ruf(seed, 125, 1.0, b_knochen)


def knochenrufer_beschwoerung(seed: int) -> np.ndarray:
    return hohl_beschwoerung(seed, 105, 1.0, b_knochen)


def gruftkoenig_beschwoerung(seed: int) -> np.ndarray:
    # (er raunt um 62–72 Hz; so tief beschworen klang es in Runde 50 weniger natürlich als um 92 Hz)
    return hohl_beschwoerung(seed, 92, 1.35, b_krone)


def pharao_ruf(seed: int) -> np.ndarray:
    return hohl_ruf(seed, 100, 1.3, b_sand)


def pharao_beschwoerung(seed: int) -> np.ndarray:
    return hohl_beschwoerung(seed, 80, 1.3, b_sand)


def archivar_ruf(seed: int) -> np.ndarray:
    """Er flüstert einen Zauber: ein scharfes „s“, dann ein gehauchtes „haa“, die Seiten schlagen auf."""
    r = rng(seed)
    d = r.uniform(0.32, 0.42)
    va = ["a", "e", "o"][seed % 3]
    v = natur.folge([0.5 * zischlaut(seed, seed % 2 == 0), 0.02, fluester_silbe(d, seed + 1, ARCHIVAR, va, "ə")], SR)
    y = leer(len(v) / SR + 0.5)
    mix_at(y, v, 0.0, 1.0)
    mix_at(y, seiten(r.uniform(0.25, 0.35), seed + 2, 0.9), r.uniform(0.0, 0.1), 0.4)
    return y


def archivar_beschwoerung(seed: int) -> np.ndarray:
    """Er flüstert schneller und lauter und schließt mit einem geflüsterten Zauberruf. (Runde 50/51: ein langes, gehauchtes
    „aaah“ am Ende und flatternde Seiten darunter hörte die Hörprobe als Musik.)"""
    r = rng(seed)
    w = fluestern(seed, ARCHIVAR, (6, 9))
    w = w * natur.kurve(len(w), SR, [(0, 0.5), (len(w) / SR, 1.0)])
    t2 = len(w) / SR + 0.06
    e = r.uniform(0.28, 0.36)
    f = natur.folge([0.5 * zischlaut(seed + 1, True), 0.02, fluester_silbe(e, seed + 2, ARCHIVAR, "a", "ə")], SR)
    y = leer(t2 + len(f) / SR + 0.6)
    mix_at(y, w, 0.0, 0.85)
    mix_at(y, f, t2, 1.0)
    return y




# ====================================================================================================== Tabelle

# Name: (Funktion, Abwandlungen, Raum (Größe, Anteil), Pegel LUFS, Reichweite in Blöcken) – wie die Zauberrufe der Erzmagier
SYNTH = {
    "necromancer_cast": (malachor_ruf, 3, (0.9, 0.15), -14.0, 32),
    "necromancer_chant": (malachor_beschwoerung, 2, (1.2, 0.18), -14.0, 48),
    "dungeon_master_cast": (manuel_ruf, 3, (0.9, 0.15), -14.0, 32),
    "dungeon_master_chant": (manuel_beschwoerung, 2, (1.2, 0.18), -14.0, 48),
    "bone_caller_cast": (knochenrufer_ruf, 3, (0.9, 0.15), -15.0, 24),
    "bone_caller_chant": (knochenrufer_beschwoerung, 2, (1.2, 0.18), -15.0, 32),
    "crypt_king_chant": (gruftkoenig_beschwoerung, 2, (1.4, 0.2), -14.0, 48),
    "sand_pharaoh_cast": (pharao_ruf, 3, (0.9, 0.15), -14.0, 32),
    "sand_pharaoh_chant": (pharao_beschwoerung, 2, (1.2, 0.18), -14.0, 48),
    "shadow_archivist_cast": (archivar_ruf, 3, (0.9, 0.15), -16.0, 24),
    "shadow_archivist_chant": (archivar_beschwoerung, 2, (1.2, 0.18), -15.0, 32),
}
WESEN = ("necromancer", "dungeon_master", "bone_caller", "crypt_king", "sand_pharaoh", "shadow_archivist")


def event_of(name: str) -> str:
    for w in WESEN:
        if name.startswith(w + "_"):
            return f"entity.{w}.{name[len(w) + 1:]}"
    raise KeyError(name)


def files_of(name: str) -> list[str]:
    return [f"kingdomsatwar:{FOLDER}/{name}{i + 1}" for i in range(SYNTH[name][1])]


def erzeuge(name: str, i: int, fn=None) -> np.ndarray:
    fn0, _count, space, level, _reach = SYNTH[name]
    x = (fn or fn0)(7700 + i * 41 + zlib.crc32(name.encode()) % 977)
    if space is not None:
        x = apply_room(x, room(SR, space[0], 5100 + i, stereo=False, damping=6000), space[1])
    x = filt(x, "high", 60.0, SR, 2)
    x = trim_tail(x, SR, -55.0)
    x = fade_edges(x, SR, 0.002, 0.05)
    return fit_lufs(x, level)


def render(name: str, preview: Path | None) -> list[str]:
    count = SYNTH[name][1]
    out = SOUNDS / FOLDER
    out.mkdir(parents=True, exist_ok=True)
    for i in range(count):
        x = erzeuge(name, i)
        write_ogg(x.astype(np.float32), SR, out / f"{name}{i + 1}.ogg", quality=5.0)
        if preview is not None:
            from ambience import spectrogram
            spectrogram(x, SR, preview / f"{name}{i + 1}.png", f"{name}{i + 1}")
    print(f"  {name}: {count} Varianten", flush=True)
    return files_of(name)


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--preview", type=Path, help="Ordner für Spektrogramme")
    ap.add_argument("--only", nargs="*", help="nur diese Klänge neu erzeugen (Namen wie necromancer_cast oder ein ganzes Wesen)")
    args = ap.parse_args()
    if args.preview:
        args.preview.mkdir(parents=True, exist_ok=True)
    wahl = set(args.only or [])
    rendered = {}
    for name in SYNTH:
        wesen = event_of(name).split(".")[1]
        if not wahl or name in wahl or wesen in wahl:
            rendered[name] = render(name, args.preview)
        else:
            rendered[name] = files_of(name)
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    for name, files in rendered.items():
        key = event_of(name)
        old = data.get(key, {})
        data[key] = {"sounds": [{"name": f, "attenuation_distance": SYNTH[name][4]} for f in files],
                     "subtitle": old.get("subtitle", f"subtitles.kingdomsatwar.{key}")}
    SOUNDS_JSON.write_text(json.dumps(dict(sorted(data.items())), indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{len(rendered)} Klangereignisse geschrieben")


if __name__ == "__main__":
    main()
