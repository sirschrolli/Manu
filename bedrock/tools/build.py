"""Baut die Bedrock-Fassung. Aufruf: build.py ZIEL [--ohne-ton] [--proben [name,name]] [--packen VERSION] [--nur thema,thema] [--grund ORDNER] [--schau]

ZIEL/bp ist danach das Verhaltenspaket, ZIEL/rp das Ressourcenpaket. Die Umwandler stehen in tools/kaw, je Thema einer mit run(ctx).
Mit --grund liegt ein fertig gebautes Paket darunter: „--grund G --nur keiner“ legt nur das von Hand Geschriebene (Scripts, Texte) darüber
und braucht dafür Sekunden."""
import argparse
import fcntl
import importlib
import re
import json
import os
import shutil
import subprocess
import sys
import tempfile
import time
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
try:                                                      # liest JSON fünfmal so schnell (ein Bau liest sechzehntausend Dateien); ohne geht es auch
    import orjson
    slowly = json.loads

    def loads(text, **how):
        try:
            return slowly(text, **how) if how else orjson.loads(text)
        except orjson.JSONDecodeError:                    # Kommentare, NaN, riesige Zahlen: dann eben gründlich
            return slowly(text, **how)
    json.loads = loads
except ImportError:
    pass
from kaw.common import Context  # noqa: E402

# Reihenfolge zählt: Wer Bilder, Texte oder Kennungen anmeldet, kommt vor „finish“
#: Reihenfolge der Schritte. Neue Themen müssen hier nichts ändern: Eine Zeile „STEP = 55“ im eigenen Umwandler (tools/kaw/<name>.py) genügt.
STEPS = {
    "items": 10, "equipment": 12, "blocks": 20, "worldgen": 25, "recipes": 30, "loot": 35,
    "entities": 40, "behavior": 41, "companions": 42, "bosses": 43, "combat": 44, "spawns": 45,
    "structures": 50, "town": 52, "sounds": 60, "particles": 62,
    "hero": 70, "craft": 72, "story": 74, "progress": 76, "texts": 90,
}


def steps():
    found = dict(STEPS)
    for file in (Path(__file__).parent / "kaw").glob("*.py"):
        own = re.search(r"^STEP = (\d+)", file.read_text(encoding="utf-8"), re.M)
        if own:
            found[file.stem] = int(own[1])
    return sorted(found, key=lambda name: (found[name], name))


def link_scripts(scripts: Path) -> None:
    """Passen alle Scripts zueinander (link.mjs)? Fehlt ein einziger eingeführter Name, lädt das Spiel KEIN Script. Eine Probe, die nicht passt, fällt allein durch."""
    node = shutil.which("node")
    if not node or not (scripts / "main.js").exists():
        return
    done = subprocess.run([node, "--experimental-vm-modules", "--no-warnings", str(Path(__file__).with_name("link.mjs")), str(scripts)], capture_output=True, text=True)
    if done.returncode == 0:
        return
    wrong = done.stdout.splitlines()[:-1] or [done.stderr.strip()[-600:]]
    broken = {}
    for line in wrong:
        found = re.match(r"tests/((?:lang/)?[\w-]+)\.js: (.*)", line)
        if not found:
            raise SystemExit("Scripts passen nicht zusammen (das Spiel lüde keines):\n  " + "\n  ".join(wrong[:40]))
        broken.setdefault(found[1], found[2])
    for name, why in broken.items():
        up = "../" if name.startswith("lang/") else "./"
        text = json.dumps(f"lädt nicht: {why}", ensure_ascii=False)
        (scripts / "tests" / f"{name}.js").write_text(f'import {{ probe }} from "{up}lib/probe.js";\nprobe({json.dumps(name)}, ({{ ok }}) => ok(false, {text}));\n', encoding="utf-8")
        print(f"Probe {name} lädt nicht: {why}")


def turn(whole: bool):
    """Ein Bau füllt einen Rechenkern ganz: Viele zugleich (mehrere Arbeitsbäume auf einem Rechner) bremsen sich nur aus. Wartet, bis ein Platz frei ist, und hält ihn
    bis zum Ende des Programms. Ganze Bauten haben ihren eigenen Platz, damit die kurzen auf einem Grundpaket nicht hinter ihnen warten."""
    told = False
    while True:
        for name in ("ganz",) if whole else ("0", "1"):
            f = open(Path(tempfile.gettempdir()) / f"kaw-bau-{name}.lock", "w")
            try:
                fcntl.flock(f, fcntl.LOCK_EX | fcntl.LOCK_NB)
            except OSError:
                f.close()
                continue
            try:                                                                          # Wer dran ist, soll schnell fertig werden (mit „nice“ gestartet, verhungerte er)
                os.setpriority(os.PRIO_PROCESS, 0, -5)
            except OSError:
                pass
            return f
        if not told:
            print("wartet, bis ein anderer Bau fertig ist …", flush=True)
            told = True
        time.sleep(1)


def main():
    p = argparse.ArgumentParser()
    p.add_argument("ziel")
    p.add_argument("--ohne-ton", action="store_true")
    p.add_argument("--proben", nargs="?", const="*", help="mit den Prüfungen aus bp/scripts/tests (alle oder nur die genannten Dateien)")
    p.add_argument("--packen", metavar="VERSION")
    p.add_argument("--nur")
    p.add_argument("--grund")
    p.add_argument("--schau", action="store_true", help="mit Schaukasten (nur für eine Probefassung zum Anschauen)")
    a = p.parse_args()
    if a.packen and not a.packen.startswith("1.0."):
        # Gemessen am 26.12.2026: Steht in den Akten einer Welt 1.0.3, nimmt das Spiel 1.0.4 von selbst – 1.1.0 aber gilt als ein anderes Paket. Die Welt startet dann
        # ohne Addon, und alles Eigene darin (Wesen, Gegenstände) wäre verloren.
        sys.exit(f"{a.packen}: Nur die letzte Zahl darf steigen (1.0.x), sonst finden bestehende Welten das Addon nicht mehr.")
    place = turn(not a.grund)  # noqa: F841 – offen halten, sonst ist der Platz wieder frei
    if a.packen:
        os.environ["KAW_OHNE_VORRAT"] = "1"                                               # Was hinausgeht, wird von Grund auf gezeichnet
    out = Path(a.ziel).resolve()
    for name in ("bp", "rp"):
        if (out / name).exists():
            shutil.rmtree(out / name)
    ctx = Context(out, sound=not a.ohne_ton, tests=a.proben or False, show=a.schau)
    only = set(a.nur.split(",")) if a.nur else None
    if a.grund:
        ctx.start_from(Path(a.grund).resolve())
    for step in steps():
        if only and step not in only:
            continue
        try:
            module = importlib.import_module("kaw." + step)
        except ModuleNotFoundError as e:
            if e.name != "kaw." + step:
                raise
            if step in (only or ()):
                print(f"{step:12s} (gibt es noch nicht)")
            continue
        start = time.time()
        ctx.step = step
        module.run(ctx)
        print(f"{step:12s} {time.time() - start:6.1f} s  {ctx.take_report()}")
    ctx.step = "Abschluss"
    ctx.finish()
    if ctx.amended:
        print("ergänzt:", ", ".join(f"{first or '?'} durch {later}: {n}" for (first, later), n in ctx.amended.most_common()))
    link_scripts(out / "bp/scripts")
    print("fertig:", ctx.summary())
    if a.packen:
        ctx.pack(a.packen)


if __name__ == "__main__":
    main()
