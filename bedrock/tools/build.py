"""Baut die Bedrock-Fassung. Aufruf: build.py ZIEL [--ohne-ton] [--proben] [--packen VERSION] [--nur thema,thema] [--grund ORDNER] [--schau]

ZIEL/bp ist danach das Verhaltenspaket, ZIEL/rp das Ressourcenpaket. Die Umwandler stehen in tools/kaw, je Thema einer mit run(ctx).
Mit --grund liegt ein fertig gebautes Paket darunter: „--grund G --nur keiner“ legt nur das von Hand Geschriebene (Scripts, Texte) darüber
und braucht dafür Sekunden."""
import argparse
import importlib
import shutil
import sys
import time
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw.common import Context  # noqa: E402

# Reihenfolge zählt: Wer Bilder, Texte oder Kennungen anmeldet, kommt vor „finish“
STEPS = ["items", "equipment", "blocks", "worldgen", "recipes", "loot", "entities", "spawns", "structures", "town", "sounds", "texts"]


def main():
    p = argparse.ArgumentParser()
    p.add_argument("ziel")
    p.add_argument("--ohne-ton", action="store_true")
    p.add_argument("--proben", action="store_true")
    p.add_argument("--packen", metavar="VERSION")
    p.add_argument("--nur")
    p.add_argument("--grund")
    p.add_argument("--schau", action="store_true", help="mit Schaukasten (nur für eine Probefassung zum Anschauen)")
    a = p.parse_args()
    out = Path(a.ziel).resolve()
    for name in ("bp", "rp"):
        if (out / name).exists():
            shutil.rmtree(out / name)
    ctx = Context(out, sound=not a.ohne_ton, tests=a.proben, show=a.schau)
    only = set(a.nur.split(",")) if a.nur else None
    if a.grund:
        ctx.start_from(Path(a.grund).resolve())
    for step in STEPS:
        if only and step not in only:
            continue
        try:
            module = importlib.import_module("kaw." + step)
        except ModuleNotFoundError as e:
            if e.name != "kaw." + step:
                raise
            print(f"{step:12s} (gibt es noch nicht)")
            continue
        start = time.time()
        module.run(ctx)
        print(f"{step:12s} {time.time() - start:6.1f} s  {ctx.take_report()}")
    ctx.finish()
    print("fertig:", ctx.summary())
    if a.packen:
        ctx.pack(a.packen)


if __name__ == "__main__":
    main()
