#!/usr/bin/env python3
"""
Wertet die Aufzeichnungen des Skript-Profils aus („script profiler start/stop“, Dateien *.cpuprofile): Wie viel Rechenzeit je Tick kostet welches Thema,
welcher Zeitgeber, welche Funktion? Aufruf: profil.py ORDNER "Name|Name|…" (Namen der Szenen in der Reihenfolge der Aufzeichnung).
Die Pause bis zum nächsten Tick rechnet das Spiel der zuletzt gelaufenen Funktion zu; solche Schritte (um 50 ms) zählen hier nicht mit.
"""
import json
import sys
from collections import Counter, defaultdict
from pathlib import Path

PAUSE = 30.0


def place(frame: dict) -> str:
    """Datei, in der eine Funktion steht, ab dem Ordner scripts; Aufrufe ins Spiel haben keine."""
    url = frame.get("url", "").replace("\\", "/")
    return url.split("scripts/")[-1] if url else ""


def label(frame: dict) -> str:
    return f"{place(frame)}:{frame.get('lineNumber', 0) + 1} {(frame.get('functionName') or '?').splitlines()[0][:30]}"


def report(file: Path, name: str) -> None:
    profile = json.loads(file.read_text(encoding="utf-8"))
    nodes = {n["id"]: n for n in profile["nodes"]}
    parent = {child: n["id"] for n in profile["nodes"] for child in n.get("children", ())}
    ticks = (profile["endTime"] - profile["startTime"]) / 50_000
    own, longest = defaultdict(float), Counter()
    for node, delta in zip(profile["samples"], profile["timeDeltas"]):
        ms = delta / 1000
        if ms < PAUSE:
            own[node] += ms
            longest[node] = max(longest[node], ms)
    themes, starters, functions = Counter(), Counter(), Counter()
    for node, ms in own.items():
        chain, at = [], node
        while at is not None:
            chain.append(nodes[at]["callFrame"])
            at = parent.get(at)
        if chain[0].get("functionName") in ("(root)", "(idle)"):
            continue
        written = [f for f in chain if place(f)]
        if not written:
            continue
        # Aufrufe ins Spiel zählen bei der Funktion, aus der sie kommen
        functions[label(written[0]) + ("" if place(chain[0]) else f" > {chain[0].get('functionName')}")] += ms
        outside = [f for f in written if not place(f).startswith("core/")]
        themes[place(outside[0]).split("/")[0] if outside else "core"] += ms
        starters[label(outside[-1] if outside else written[-1])] += ms
    print(f"[PROFIL] {name}: Skripte {sum(own.values()) / ticks:.2f} ms je Tick")
    for title, counter, count in (("Themen", themes, 20), ("Zeitgeber und Ereignisse", starters, 24), ("Funktionen", functions, 24)):
        print(f"[PROFIL]   {title}: " + " | ".join(f"{k} {v / ticks:.3f}" for k, v in counter.most_common(count)))
    print("[PROFIL]   längste Einzelschritte: " + " | ".join(f"{label(nodes[n]['callFrame']).lstrip(':0 ')} {ms:.0f} ms" for n, ms in longest.most_common(5) if ms > 3))


def main() -> None:
    names = [n.strip() for n in sys.argv[2].split("|") if n.strip()] if len(sys.argv) > 2 else []
    files = sorted(Path(sys.argv[1]).rglob("*.cpuprofile"), key=lambda f: f.stat().st_mtime)
    # Laufen mehrere Fassungen nacheinander (Ordner „reihe“), liegen die Aufzeichnungen der früheren noch da: Die Namen gehören zu den letzten
    files = files[-len(names):] if names else files
    if not files:
        print("[PROFIL] keine Aufzeichnung gefunden")
    for i, file in enumerate(files):
        try:
            report(file, names[i] if i < len(names) else file.name)
        except (KeyError, ValueError, TypeError) as error:
            print(f"[PROFIL] {file.name}: {error!r}; Anfang: {file.read_text(encoding='utf-8')[:300]}")


main()
