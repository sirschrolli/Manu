#!/usr/bin/env python3
"""
Schritt 4 (seit 1.0 Beta 17) – je Zeile des Erzählers den besten Take wählen (Ersatz für pick_takes.py).

Zuerst zählt, dass jedes Wort zu verstehen ist (Whisper), dann der Klang (DNSMOS) und eine lebendige, nicht monotone Stimme;
abgeschnittene, gedehnte oder deutlich zu tiefe/hohe Aufnahmen verlieren. Die Gewinner landen wie bisher als
<ordner>/lines/narration_raw_<de|en>_<NN>.wav und <ordner>/lines/story_raw_<id>_<de|en>.wav (für finish.py), der Bericht als
<ordner>/takes_report.json.

    python3 tools/audio/narrator/stimme_waehlen.py [ordner] [--shard i/n] [--mehr]

--mehr wählt statt Intro und Kapiteln die Zeilen aus lines_mehr.py (Augenblicke, Bosse, Seiten der Chronik).
"""
from __future__ import annotations

import argparse
import json
import shutil
import statistics
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))
sys.path.insert(0, str(HERE))
from lines import EXTRA, NARRATION, STORY, paragraphs  # noqa: E402
from stimme_messen import measure  # noqa: E402


def jobs(more: bool) -> list[tuple[str, str, str, str]]:
    """(Dateiname ohne Take, Sprache, Text, Zieldatei)"""
    out = []
    for lang in ("de", "en"):
        if more:
            for line in EXTRA + paragraphs():
                out.append((f"story_{line['id']}_{lang}", lang, line.get(f"{lang}_tts", line[lang]), f"story_raw_{line['id']}_{lang}.wav"))
            continue
        for i, line in enumerate(NARRATION, start=1):
            out.append((f"{lang}_{i:02d}", lang, line[lang], f"narration_raw_{lang}_{i:02d}.wav"))
        for line in STORY:
            out.append((f"story_{line['id']}_{lang}", lang, line[lang], f"story_raw_{line['id']}_{lang}.wav"))
    return out


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("folder", nargs="?", default="build/narrator")
    ap.add_argument("--shard", default="0/1")
    ap.add_argument("--mehr", action="store_true")
    args = ap.parse_args()
    folder = Path(args.folder)
    shard, shards = (int(v) for v in args.shard.split("/"))
    takes = folder / "takes"
    lines_out = folder / "lines"
    lines_out.mkdir(parents=True, exist_ok=True)
    everything = jobs(args.mehr)
    # Tonhöhe der Stimme über alle Takes: eine Aufnahme, die plötzlich höher oder tiefer klingt, passt nicht dazu
    report, missing = {}, []
    measured = {}
    for name, lang, text, target in everything[shard::shards]:
        files = sorted(takes.glob(f"{name}_[0-9].wav"))
        if not files:
            missing.append(name)
            continue
        measured[name] = [(f, measure(f, text, lang)) for f in files]
    pitches = [m["f0"] for rows in measured.values() for _, m in rows if m["f0"] > 0]
    voice = statistics.median(pitches) if pitches else 100.0
    for name, lang, text, target in everything[shard::shards]:
        if name not in measured:
            continue
        rows = measured[name]
        typical = statistics.median([m["dur"] for _, m in rows])
        for _, m in rows:
            stretch = abs(m["dur"] - typical) / max(1.0, typical)
            m["score"] = round(m["mos"] + 0.4 * m["p808"] + 0.2 * min(m["f0std"], 4.5) - 9.0 * m["wer"]
                               - 1.5 * max(0.0, stretch - 0.2) - 0.05 * max(0.0, abs(m["f0"] - voice) - 12), 3)
        rows.sort(key=lambda r: -r[1]["score"])
        best, m = rows[0]
        shutil.copy(best, lines_out / target)
        report[name] = {"take": best.name, **m, "all": [(f.name, r["score"], r["wer"], r["mos"], r["dur"]) for f, r in rows]}
        print(name, best.name, "Wertung", m["score"], "WER", m["wer"], "MOS", m["mos"], "|", m["heard"], flush=True)
    suffix = f"_{shard}" if shards > 1 else ""
    (folder / f"takes_report{suffix}.json").write_text(json.dumps(report, indent=1, ensure_ascii=False), encoding="utf-8")
    if missing:
        sys.exit("Es fehlen Takes für: " + ", ".join(missing))


if __name__ == "__main__":
    main()
