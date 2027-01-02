#!/usr/bin/env python3
"""
Echte Aufnahmen für die Umgebung (seit 2.0): Vögel, Grillen, Frösche, Wind, Wasser, Regen, Donner, Feuer und das Grundmaterial der
Höhlenklänge. Bis 1.x waren alle Umgebungsklänge am Rechner gebaut (``ambience.py``) – „klingen künstlich“ war sein Urteil.

Benutzt werden nur Aufnahmen, deren Lizenz die Weitergabe erlaubt: CC0, gemeinfrei oder CC BY (mit Namensnennung). Woher jede stammt,
steht in ``aufnahmen_quellen.tsv`` (Kürzel, Datei, Titel, Urheber, Lizenz, Fundort); dieses Skript schreibt daraus die Nennung, die mit der
Mod ausgeliefert wird (``licenses/aufnahmen/AUFNAHMEN.txt``; nicht unter ``assets/``, dort mag das Spiel keine Großbuchstaben). Die Rohdateien
selbst liegen nicht im Repository (KAW_AUFNAHMEN).

    KAW_AUFNAHMEN=/home/claude/werk/klang/roh python3 tools/audio/aufnahmen.py [--nur bird_robin,wind_leaves] [--bogen ORDNER]

Schreibt ``sounds/ambient/spot/*`` (einzelne Rufe, mono) und ``sounds/ambient/loop/*`` (nahtlose Schleifen, mono: Sie werden im Spiel
ringsum aufgestellt und haben damit eine Richtung). Die Ereignisse trägt ``ambience.py --events-only`` ein.
"""
from __future__ import annotations

import argparse
import os
import sys
import zlib
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
from scipy.signal import resample_poly

sys.path.insert(0, str(Path(__file__).resolve().parent))
from aufnahme_dsp import (SR, band, entrausche, fern, finde, gleichmaessig, hoch, lade, lagen, naht, pegle, raender, raum, rng, rundblende,  # noqa: E402
                          schleife, stille_weg, tief, tonhoehe)
from aufnahmen_tabelle import EINZEL, SCHLEIFEN  # noqa: E402
from dsp import write_ogg  # noqa: E402

HIER = Path(__file__).resolve().parent
KLANG = HIER.parent.parent / "src" / "main" / "resources" / "assets" / "kingdomsatwar" / "sounds"
NENNUNG = HIER.parent.parent / "src" / "main" / "resources" / "licenses" / "aufnahmen" / "AUFNAHMEN.txt"
ROH = Path(os.environ.get("KAW_AUFNAHMEN", "/home/claude/werk/klang/roh"))
ORCHESTER = Path(os.environ.get("KAW_ORCHESTER", "/home/claude/werk/orchester/pack"))


def quellen() -> dict[str, tuple[str, ...]]:
    aus = {}
    for zeile in (HIER / "aufnahmen_quellen.tsv").read_text(encoding="utf-8").splitlines():
        kurz, *rest = zeile.split("\t")
        aus[kurz] = tuple(rest)
    return aus


VORN = 4.0          # dB, um die alle Einzelklänge lauter sind als in der Tabelle angegeben
QUELLEN = quellen()
_schon: dict[str, np.ndarray] = {}
benutzt: set[str] = set()


def hol(kurz: str) -> np.ndarray:
    """Eine Aufnahme nach ihrem Kürzel (``or/…`` kommt aus dem freien Orchester)."""
    benutzt.add(kurz)
    if kurz not in _schon:
        pfad = ORCHESTER / f"{kurz[3:]}.flac" if kurz.startswith("or/") else ROH / QUELLEN[kurz][0]
        _schon[kurz] = lade(pfad)
    return _schon[kurz]


def schnitte(s) -> list[np.ndarray]:
    """Die besten Stücke einer Aufnahme."""
    x = hol(s.quelle)
    if s.teil is not None:
        x = x[int(s.teil[0] * SR):int(s.teil[1] * SR)]
    roh = x
    if s.hoch:
        x = hoch(x, s.hoch)
    if s.tief:
        x = tief(x, s.tief)
    x = entrausche(x, s.rausch)
    if s.ganz:
        funde = [(0, len(x), 0.0)]
    else:
        funde = finde(roh, s.von, s.bis, laenge=s.laenge, pause=s.pause, ueber=s.ueber)[:s.n]
    aus = []
    for a, b, _ in funde:
        a, b = max(0, a - int(s.vor * SR)), min(len(x), b + int(s.nach * SR))
        aus.append(raender(tonhoehe(x[a:b], s.ton), s.ein, s.aus))
    return aus


def einzel(name: str, e) -> list[np.ndarray]:
    stuecke: list[np.ndarray] = []
    for s in e.schnitte:
        stuecke += schnitte(s)
    r = rng(zlib.crc32(name.encode()))
    if e.reihe is not None:
        # aus einzelnen Lauten eine Folge legen (Klopfen, Schritte, Tropfen)
        einzeln, stuecke = stuecke, []
        for _ in range(e.soll):
            stuecke.append(e.reihe(einzeln, r))
    k = 0
    while len(stuecke) < e.soll and stuecke:
        # zu wenige Aufnahmen: vorhandene leicht höher oder tiefer
        stuecke.append(tonhoehe(stuecke[k % len(e.schnitte or [1]) % len(stuecke)], float(r.uniform(0.91, 0.97) if k % 2 else r.uniform(1.03, 1.09))))
        k += 1
    fertig = []
    for i, x in enumerate(stuecke[:e.hoechstens]):
        if e.nach is not None:
            x = e.nach(x, r)
        if e.fern:
            x = fern(x, e.fern)
        if e.raum:
            x = raum(x, e.raum[0], e.raum[1], saat=i + 3, dumpf=e.raum[2] if len(e.raum) > 2 else 4500.0)
        x = stille_weg(x, -44.0 if e.raum else -40.0)
        if len(x) > e.kurz * SR:
            x = raender(x[:int(e.kurz * SR)], 0.0, e.kurz * 0.35)
        # die Rufe stehen deutlich vor dem Teppich aus Wind und Grillen (so gemessen in der Aufnahme aus dem Spiel)
        fertig.append(raender(pegle(x, e.laut + VORN, -1.5), 0.004, 0.05 if not e.raum else 0.2))
    return fertig


def endlos(name: str, w) -> np.ndarray:
    teile = []
    for q in w.quellen:
        # eine Quelle: Kürzel oder (Kürzel, von, bis) in Sekunden
        q, *grenzen = q if isinstance(q, tuple) else (q,)
        x = hol(q)
        von, bis = grenzen or w.teil or (0, len(x) / SR)
        x = x[int(von * SR):int(bis * SR)]
        if w.hoch:
            x = hoch(x, w.hoch, 2)
        if w.tief:
            x = tief(x, w.tief, 2)
        x = entrausche(x, w.rausch, boden=-18.0)
        x = tonhoehe(x, w.ton)
        teile.append(gleichmaessig(x, 1.0, w.eben) if w.eben else x)
    if w.lang:
        y = rundblende(teile[0], w.sekunden)
    elif len(teile) > 1 and not w.wechsel:
        y = lagen(teile, w.sekunden, zlib.crc32(name.encode()) % 9973, korn=w.korn, blende=w.blende, eben=w.eben, tiefe=w.tiefe)
    else:
        y = schleife(teile, w.sekunden, zlib.crc32(name.encode()) % 9973, korn=w.korn, blende=w.blende, eben=w.eben)
    if w.dazu is not None:
        y = w.dazu(y, rng(zlib.crc32(name.encode()) + 1), hol)
    y = y - y.mean()
    y = y * (10 ** (w.laut / 20) / (np.sqrt(np.mean(y * y)) + 1e-12))
    p = np.abs(y).max()
    if p > 0.8:
        y = np.where(np.abs(y) > 0.5, np.sign(y) * (0.5 + 0.3 * np.tanh((np.abs(y) - 0.5) / 0.3)), y)
    return y


def schreibe(x: np.ndarray, ziel: Path, guete: float, schleife: bool) -> None:
    """Wo über 9 kHz nichts mehr klingt, reicht die halbe Abtastrate: halb so viel Speicher im Spiel."""
    s = np.abs(np.fft.rfft(x)) ** 2
    f = np.fft.rfftfreq(len(x), 1 / SR)
    if s[f > 9000].sum() < s.sum() * 2e-6:
        if schleife:
            # zwei Runden hintereinander umrechnen und die zweite nehmen: So bleibt die Naht glatt
            h = resample_poly(np.concatenate([x, x]), 1, 2)
            x = h[len(h) // 2:]
        else:
            x = resample_poly(x, 1, 2)
        write_ogg(np.clip(x, -0.98, 0.98).astype(np.float32), SR // 2, ziel, quality=guete + 1.0)
    else:
        write_ogg(x.astype(np.float32), SR, ziel, quality=guete)


def genannte() -> set[str]:
    """Alle Kürzel, die in der Tabelle vorkommen."""
    aus = {s.quelle for e in EINZEL.values() for s in e.schnitte}
    for w in SCHLEIFEN.values():
        aus |= {q[0] if isinstance(q, tuple) else q for q in w.quellen} | set(getattr(w.dazu, "quellen", []))
    # was andere Werkzeuge aus denselben Aufnahmen bauen (kriecher_klang.py …), schreiben sie in ihre eigene Liste
    for liste in Path(__file__).resolve().parent.glob("*_quellen.txt"):
        aus |= set(liste.read_text(encoding="utf-8").split())
    return aus


def nennung() -> str:
    zeilen = ["Echte Aufnahmen in Kingdoms at War – Dragon Warfare", "Recordings used in Kingdoms at War – Dragon Warfare", "",
              "Die Umgebungsklänge der Mod entstehen aus diesen freien Aufnahmen (geschnitten, entrauscht, verfremdet und gemischt).",
              "The ambient sounds of the mod are made from these free recordings (cut, denoised, altered and mixed).", "",
              "CC0: https://creativecommons.org/publicdomain/zero/1.0/  ·  CC BY 3.0: https://creativecommons.org/licenses/by/3.0/  ·  "
              "CC BY 4.0: https://creativecommons.org/licenses/by/4.0/  ·  CC BY 2.0: https://creativecommons.org/licenses/by/2.0/", ""]
    gruppen: dict[str, set[str]] = {}
    for k in sorted(genannte()):
        if k.startswith("or/"):
            continue
        _, titel, wer, liz, link = QUELLEN[k]
        gruppen.setdefault("CC BY 3.0" if liz == "CC BY" else liz, set()).add(f"„{titel}“ – {wer} – {link}")
    for liz in sorted(gruppen):
        zeilen += [f"[{liz}]"] + [f"  {z}" for z in sorted(gruppen[liz])] + [""]
    if any(k.startswith("or/") for k in genannte()):
        zeilen += ["[CC0]", "  Gongs, Trommeln, Glocken und Streicher: VSCO 2 Community Edition und Versilian Community Sample Library – Versilian Studios", ""]
    zeilen.append("Viele dieser Aufnahmen stammen aus den Sammlungen ESC-50 (K. J. Piczak), „Sound Pack for Luanti“ (AntumDeluge), „Ambience Redo“ (TenPlus1), "
                  "„Blanket“ (R. Mardojai) und Sonic Pi.")
    return "\n".join(zeilen) + "\n"


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--nur", default="", help="nur diese Klänge (Komma-getrennt, auch Anfänge mit *)")
    ap.add_argument("--bogen", type=Path, help="Ordner für Bilderbögen (Spektrogramme)")
    ap.add_argument("--ziel", type=Path, default=KLANG, help="anderer Ausgabeordner (zum Probieren)")
    ap.add_argument("--anteil", default="0/1", help="nur jeder n-te Klang, für mehrere Prozesse nebeneinander: 0/2 und 1/2")
    ap.add_argument("--nennung", action="store_true", help="nur AUFNAHMEN.txt schreiben")
    args = ap.parse_args()
    args.ziel.mkdir(parents=True, exist_ok=True)
    if args.nennung or args.ziel == KLANG:
        NENNUNG.parent.mkdir(parents=True, exist_ok=True)
        NENNUNG.write_text(nennung(), encoding="utf-8")
    if args.nennung:
        return
    dran, von = (int(z) for z in args.anteil.split("/"))
    stelle = {n: i for i, n in enumerate(sorted([*EINZEL, *SCHLEIFEN], key=lambda n: zlib.crc32(n.encode())))}
    nur = [n for n in args.nur.split(",") if n]

    def will(n: str) -> bool:
        return stelle[n] % von == dran and (not nur or any(n == m or m.endswith("*") and n.startswith(m[:-1]) for m in nur))

    bilder = []
    for name, e in EINZEL.items():
        if not will(name):
            continue
        fertig = einzel(name, e)
        for i, x in enumerate(fertig):
            schreibe(x, args.ziel / "ambient" / "spot" / f"{name}{i + 1}.ogg", 3.0, False)
            bilder.append((f"{name}{i + 1}", x))
        for alt in range(len(fertig) + 1, 40):
            (args.ziel / "ambient" / "spot" / f"{name}{alt}.ogg").unlink(missing_ok=True)
        print(f"  {name}: {len(fertig)} × {min(len(x) for x in fertig) / SR:.1f}–{max(len(x) for x in fertig) / SR:.1f} s" if fertig else f"  {name}: NICHTS GEFUNDEN", flush=True)
    for name, w in SCHLEIFEN.items():
        if not will(name):
            continue
        x = endlos(name, w)
        schreibe(x, args.ziel / "ambient" / "loop" / f"{name}.ogg", 2.5, True)
        bilder.append((name, x))
        print(f"  Schleife {name}: {len(x) / SR:.0f} s, Naht {naht(x):.2f}", flush=True)
    if args.bogen:
        bogen(bilder, args.bogen, f"_{dran}" if von > 1 else "")


def bogen(bilder: list, ordner: Path, zusatz: str = "") -> None:
    import matplotlib
    matplotlib.use("Agg")
    import matplotlib.pyplot as plt
    ordner.mkdir(parents=True, exist_ok=True)
    for seite in range(0, len(bilder), 48):
        fig, achsen = plt.subplots(8, 6, figsize=(19, 17), dpi=62)
        for a in achsen.flat:
            a.axis("off")
        for a, (name, x) in zip(achsen.flat, bilder[seite:seite + 48]):
            a.axis("on")
            if len(x) < 2048:
                x = np.pad(x, (0, 2048 - len(x)))
            p, _, _ = plt.mlab.specgram(x, NFFT=1024, Fs=SR, noverlap=512)
            oben = 10 * np.log10(p.max() + 1e-20)
            a.specgram(x, NFFT=1024, Fs=SR, noverlap=512, cmap="magma", vmin=oben - 65, vmax=oben)
            a.set_ylim(0, 11000)
            a.set_title(f"{name} {len(x) / SR:.1f}s", fontsize=9, pad=2)
            a.tick_params(labelsize=6)
        fig.tight_layout(pad=0.4)
        fig.savefig(ordner / f"bogen{zusatz}_{seite // 48 + 1}.jpg", pil_kwargs={"quality": 78})
        plt.close(fig)


if __name__ == "__main__":
    main()
