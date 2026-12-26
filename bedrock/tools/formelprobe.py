#!/usr/bin/env python3
"""formelprobe.py PAKET ZIEL – lässt Mojangs Server alle Formeln (Molang) und Bewegungen des Ressourcenpakets lesen, denn er liest sie wie das Spiel.

Warum: Kann das Spiel in einer Datei mit Bewegungen eine einzige Formel nicht lesen, wirft es die GANZE Datei weg, und der Spieler erfährt nichts davon. In
Fassung 1.0.3 lagen deshalb alle Gegenstände falsch in der Hand, und Schwingen, Ringe und Hüte standen starr – wegen eines „?? 0.0“ hinter einem Pfeil.

Sein Ressourcenpaket liest der Server nicht, wohl aber die Bewegungen eines Verhaltenspakets. Dieses Werkzeug schreibt also ein kleines Verhaltenspaket
ZIEL/bp mit allem, was in PAKET/rp an Formeln steht:
  animations, animation_controllers          so wie sie sind; je Datei meldet sich eine zusätzliche Bewegung – schweigt sie, ist die Datei weggeworfen
  Wesen, Anhängsel, Zeichenregeln, Teilchen  jede Formel einzeln, als Drehung eines Knochens; sein Name nennt die Stelle

  bash bds.sh ZIEL/bp "" 90 > protokoll.txt         (oder tools/bds_cloud.sh NAME ZIEL 90)
  formelprobe.py --lesen protokoll.txt ZIEL         zeigt, was nicht gelesen wurde; Rückgabe: 1, wenn etwas fehlt"""
import collections
import json
import re
import shutil
import sys
from pathlib import Path

LOOKS = re.compile(r"\b(query|q|variable|v|temp|t|math|context|c|this)\b\s*\.|\bthis\b|\bnan\b", re.I)
NAMES = re.compile(r"^(textures/|geometry\.|animation\.|controller\.|minecraft:|kingdomsatwar:|sounds?/)")


def leaves(node, path=()):
    """Alle Texte einer Datei mit ihrer Stelle."""
    if isinstance(node, dict):
        for k, v in node.items():
            yield from leaves(v, (*path, str(k)))
    elif isinstance(node, list):
        for i, v in enumerate(node):
            yield from leaves(v, (*path, str(i)))
    elif isinstance(node, str):
        yield path, node


def plain(text: str) -> str:
    """Zeichenregeln wählen Bilder und Modelle aus Reihen: Davon bleibt für die Probe nur die Rechnung."""
    text = re.sub(r"\barray\.\w+\s*\[", "(", text, flags=re.I).replace("]", ")")
    return re.sub(r"\b(texture|geometry|material)\.\w+", "1.0", text, flags=re.I)


def build(pack: Path, out: Path) -> None:
    bp = out / "bp"
    shutil.rmtree(bp, ignore_errors=True)
    for name in ("animations", "animation_controllers", "entities", "scripts"):
        (bp / name).mkdir(parents=True)
    uuid = "6d6a4d64-6b1b-4f0c-9f7e-0c5a1e7dabc"
    engine = json.loads((pack / "rp/manifest.json").read_text(encoding="utf-8"))["header"]["min_engine_version"]
    (bp / "manifest.json").write_text(json.dumps({
        "format_version": 2, "header": {"name": "Formelprobe", "description": "-", "uuid": uuid + "1", "version": [1, 0, 0], "min_engine_version": engine},
        "modules": [{"type": "data", "uuid": uuid + "2", "version": [1, 0, 0]},
                    {"type": "script", "language": "javascript", "uuid": uuid + "3", "version": [1, 0, 0], "entry": "scripts/main.js"}],
        "dependencies": [{"module_name": "@minecraft/server", "version": "2.12.0"}]}), encoding="utf-8")
    call = lambda n: f"/scriptevent kaw:da {n}"  # noqa: E731
    files, plays, count = [], {}, 0
    for kind in ("animations", "animation_controllers"):
        for file in sorted((pack / "rp" / kind).rglob("*.json")):
            d, n = json.loads(file.read_text(encoding="utf-8")), len(files)
            count += sum(1 for _, text in leaves(d.get(kind, {})) if LOOKS.search(text))
            if kind == "animations":
                d["animations"][f"animation.zeuge.m{n}"] = {"animation_length": 0.05, "timeline": {"0.0": [call(n)]}}
                plays[f"m{n}"] = f"animation.zeuge.m{n}"
            else:
                d["animation_controllers"][f"controller.animation.zeuge.m{n}"] = {"initial_state": "default", "states": {"default": {"on_entry": [call(n)]}}}
                plays[f"m{n}"] = f"controller.animation.zeuge.m{n}"
            (bp / kind / f"{n}_{file.name}").write_text(json.dumps(d), encoding="utf-8")
            files.append(f"{kind}/{file.name}")
    seen, places = set(), {}
    for kind in ("attachables", "entity", "render_controllers", "particles"):
        for file in sorted((pack / "rp" / kind).rglob("*.json")):
            bones = {}
            for path, text in leaves(json.loads(file.read_text(encoding="utf-8"))):
                if not LOOKS.search(text) or NAMES.match(text) or text in seen or "arrays" in path:
                    continue
                seen.add(text)
                name = f"f{len(places)}"
                places[name] = f"{kind}/{file.name} " + "/".join(p for p in path if p not in ("description", "components", "minecraft:client_entity", "minecraft:attachable"))
                bones[name] = {"rotation": [plain(text), 0, 0]}
            if bones:
                count += len(bones)
                (bp / "animations" / f"{kind}_{file.name}").write_text(json.dumps({"format_version": "1.8.0", "animations": {
                    f"animation.probe.{kind}.{file.stem.replace('.', '_')}": {"loop": True, "bones": bones}}}), encoding="utf-8")
    keys = list(plays)
    groups = [keys[i:i + 60] for i in range(0, len(keys), 60)]
    for i, group in enumerate(groups):
        (bp / "entities" / f"zeuge{i}.json").write_text(json.dumps({"format_version": "1.21.0", "minecraft:entity": {
            "description": {"identifier": f"kaw:zeuge{i}", "is_spawnable": False, "is_summonable": True, "animations": {k: plays[k] for k in group}, "scripts": {"animate": group}},
            "components": {"minecraft:physics": {"has_gravity": False}, "minecraft:health": {"value": 20, "max": 20}}}}), encoding="utf-8")
    (out / "dateien.json").write_text(json.dumps({"files": files, "places": places}), encoding="utf-8")
    (bp / "scripts/main.js").write_text("""import { world, system } from "@minecraft/server";
const seen = new Set();
system.afterEvents.scriptEventReceive.subscribe((e) => { if (e.id === "kaw:da") seen.add(Number(e.message)); });
world.afterEvents.worldLoad.subscribe(() => {
  const d = world.getDimension("overworld");
  d.runCommand("tickingarea add circle 0 0 0 2 probe true");
  const run = system.runInterval(() => {
    try { if (!d.getBlock({ x: 0, y: 200, z: 0 })) return; } catch { return; }
    system.clearRun(run);
    for (let i = 0; i < %d; i++) d.spawnEntity("kaw:zeuge" + i, { x: 2 * i + 0.5, y: 200, z: 0.5 });
    system.runTimeout(() => {
      const missing = [];
      for (let i = 0; i < %d; i++) if (!seen.has(i)) missing.push(i);
      console.warn("[KAW] GELESEN " + seen.size + " von %d");
      for (let i = 0; i < missing.length; i += 40) console.warn("[KAW] VERWORFEN " + missing.slice(i, i + 40).join(" "));
      console.warn("[KAW] FERTIG");
    }, 80);
  }, 10);
});
""" % (len(groups), len(files), len(files)), encoding="utf-8")
    print(f"{len(files)} Dateien mit Bewegungen und Steuerungen, {count} Formeln")


def read(log: Path, out: Path) -> int:
    known = json.loads((out / "dateien.json").read_text(encoding="utf-8"))
    files, places = known["files"], known["places"]
    text = log.read_text(encoding="utf-8", errors="replace")
    done = re.search(r"\[KAW\] GELESEN (\d+) von (\d+)", text)
    if not done:
        print("Der Server ist nicht bis zum Ende gekommen")
        return 1
    print(done[0][6:])
    lost = sorted({int(n) for m in re.finditer(r"\[KAW\] VERWORFEN ([\d ]+)", text) for n in m[1].split()})
    errors = collections.OrderedDict()
    for line in text.splitlines():
        m = re.search(r"ERROR\] \[(\w+)\] (.*)", line)
        if m and not m[2].startswith("[KAW]"):
            line = re.sub(r"^\w+ \| development_behavior_packs/kaw/", "", m[2])
            place = re.match(r"animations/\S+ \| animations \| animation\.probe\.\S+ \| bones \| (f\d+) \| rotation \| (.*)", line)
            errors.setdefault(f"{places[place[1]]} | {place[2]}" if place else line, m[1])
    for n in lost:
        print("weggeworfen:", files[n])
    for line, kind in errors.items():
        print(f"[{kind}] {line}")
    return 1 if lost or errors else 0


if __name__ == "__main__":
    if sys.argv[1] == "--lesen":
        sys.exit(read(Path(sys.argv[2]), Path(sys.argv[3])))
    build(Path(sys.argv[1]), Path(sys.argv[2]))
