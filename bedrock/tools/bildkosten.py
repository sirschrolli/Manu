#!/usr/bin/env python3
"""Was kostet jedes Wesen das Gerät in jedem Bild? bildkosten.py PAKET [ANZAHL]

Rechnet über das gebaute Paket, je Wesen und je Anlegbarem (Rüstung, Zubehör, Gehaltenes):
- Rechenschritte: alle Formeln, die immer laufen – pre_animation, Bewegungen aus „animate“, der teuerste Zustand jeder Steuerung, Render-Steuerungen
- Flächen: gezeichnete Quaderflächen des größten Modells mal Zahl der Render-Steuerungen, die zugleich an sind; dazu die Knochen
- Bilder: Speicher aller Texturen, die es laden kann (vier Byte je Bildpunkt)
und nennt die teuersten. Formeln ohne Abfrage (reine Zahlen) kosten nichts. Dazu, was unsere Menschen in Gruppen kosten – mit BEDROCK_SAMPLES (Mojangs
„bedrock-samples“) neben ebenso vielen Wesen aus Minecraft, mit demselben Maß gerechnet: Alle Zahlen sind Obergrenzen (jeder Zweig, jede Haltung zählt)."""
import json
import os
import re
import sys
from collections import Counter
from functools import lru_cache
from pathlib import Path

from PIL import Image

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw import molang, slim  # noqa: E402
from pruefe_geraet import load  # noqa: E402

#: Name -> Wesen und wie viele; „mojang“ davor: aus Mojangs eigenen Dateien
GROUPS = {
    "Dorf (25 Dorfbewohner)": {"villager": 25}, "Siedlung (25 Bürger)": {"citizen": 25}, "Kampf 10 gegen 10": {"swordsman": 5, "archer": 5, "bandit": 7, "bandit_archer": 3},
    "Reichsheer (20 Mann)": {"realm_footman": 10, "realm_archer": 6, "realm_knight": 4},
    "zum Vergleich 25 Dorfbewohner von Mojang": {"mojang minecraft:villager_v2": 25}, "zum Vergleich 20 Zombies von Mojang": {"mojang minecraft:zombie": 20},
}


@lru_cache(maxsize=None)
def price(text):
    if not isinstance(text, str):
        return 0
    try:
        return sum(slim.cost(tree) for tree in slim.Tree(text).program()) if hasattr(slim.Tree, "program") else slim.cost(slim.Tree(text).parse())
    except Exception:  # noqa: BLE001 – Unlesbares zählt nach seinen Zeichen
        return text.count("query.") + text.count("math.") + text.count("variable.") + sum(text.count(c) for c in "+*/?")


def formulas(node):
    if isinstance(node, str):
        yield node
    elif isinstance(node, dict):
        for value in node.values():
            yield from formulas(value)
    elif isinstance(node, list):
        for value in node:
            yield from formulas(value)


class Pack:
    def __init__(self, rp: Path):
        self.rp, self.animations, self.controllers, self.renders, self.models = rp, {}, {}, {}, {}
        for folder, key, into in (("animations", "animations", self.animations), ("animation_controllers", "animation_controllers", self.controllers), ("render_controllers", "render_controllers", self.renders)):
            for file in (rp / folder).rglob("*.json"):
                into.update(load(file).get(key, {}))
        for file in (rp / "models").rglob("*.json"):
            document = load(file)
            for geometry in document.get("minecraft:geometry", []):
                self.models[geometry["description"]["identifier"]] = geometry
            for name, old in document.items():                          # die alte Schreibweise, wie Mojang sie noch benutzt
                if name.startswith("geometry."):
                    self.models.setdefault(name.split(":")[0], old)

    def moves(self, name, table, depth=0):
        """Was eine Bewegung oder Steuerung je Bild kostet (von einer Steuerung der teuerste Zustand)."""
        full = table.get(name, name)
        if full in self.animations:
            return sum(map(price, formulas(self.animations[full].get("bones", {}))))
        if full in self.controllers and depth < 4:
            best = 0
            for state in self.controllers[full].get("states", {}).values():
                best = max(best, sum(self.entry(a, table, depth + 1) for a in state.get("animations", [])) + sum(map(price, formulas(state.get("transitions", [])))))
            return best
        return 0

    def entry(self, entry, table, depth=0):
        if isinstance(entry, str):
            return self.moves(entry, table, depth)
        return sum(price(when) + self.moves(name, table, depth) for name, when in entry.items())

    def faces(self, model):
        count = 0
        for bone in self.models.get(model, {}).get("bones", []):
            for cube in bone.get("cubes", []):
                uv = cube.get("uv")
                count += len(uv) if isinstance(uv, dict) else 6
            count += len(bone.get("poly_mesh", {}).get("polys", [])) if isinstance(bone.get("poly_mesh", {}).get("polys", []), list) else 0
        return count

    @lru_cache(maxsize=None)  # noqa: B019
    def memory(self, path):
        for ending in (".png", ".tga"):
            file = self.rp / f"{path}{ending}"
            if file.is_file():
                with Image.open(file) as image:
                    return image.width * image.height * 4
        return 0

    def bill(self, d):
        scripts, table = d.get("scripts", {}), {**d.get("animations", {})}
        for entry in d.get("animation_controllers", []):
            for name, full in entry.items() if isinstance(entry, dict) else [(entry, entry)]:
                table[name] = full
        before = sum(price(line) for line in scripts.get("pre_animation", []))
        moving = sum(self.entry(entry, table) for entry in scripts.get("animate", []))
        renders = [next(iter(r)) if isinstance(r, dict) else r for r in d.get("render_controllers", [])]
        drawing = sum(sum(map(price, formulas(self.renders.get(r, {})))) for r in renders) + sum(price(next(iter(r.values()))) for r in d.get("render_controllers", []) if isinstance(r, dict))
        # nur was auch gezeichnet wird: Seit jede Gestalt ihr eigenes Modell hat (kaw/weld.py), liegt das volle nur noch als Vorlage daneben
        shapes = {k.lower(): v for k, v in d.get("geometry", {}).items()}
        used = {n.lower() for r in renders for n in re.findall(r"(?i)geometry\.(\w+)", json.dumps(self.renders.get(r, {})))}
        models = [v for k, v in shapes.items() if k in used] or list(shapes.values())
        biggest = max(models, key=self.faces, default=None)
        return {"schritte": before + moving + drawing, "vorher": before, "bewegt": moving, "gezeichnet": drawing, "lagen": len(renders), "knochen": len(self.models.get(biggest, {}).get("bones", [])),
                "flaechen": self.faces(biggest), "bilder": sum(self.memory(p) for p in set(d.get("textures", {}).values()))}


def groups(bills):
    """Was unsere Menschen in Gruppen je Bild kosten, neben Mojangs eigenen Wesen."""
    samples, theirs = Path(os.environ.get("BEDROCK_SAMPLES", "/nirgends")) / "resource_pack", {}
    if samples.is_dir():
        pack = Pack(samples)
        for file in sorted((samples / "entity").glob("*.json")):
            d = load(file).get("minecraft:client_entity", {}).get("description")
            if d and not any(old in file.name for old in (".v1.", "_v1.")):
                theirs[f"mojang {d['identifier']}"] = pack.bill(d)
    for title, members in GROUPS.items():
        known = [(bills.get(("entity", name)) or theirs.get(name), n) for name, n in members.items()]
        if all(b for b, _ in known):
            steps, layers, faces, bones = (sum(b[key] * n for b, n in known) for key in ("schritte", "lagen", "flaechen", "knochen"))
            print(f"== {title}: höchstens {steps} Schritte je Bild, {bones} Knochen, {layers} Zeichenaufträge, {faces} Flächen im größten Modell")


def main():
    rp, most = Path(sys.argv[1]) / "rp", int(sys.argv[2]) if len(sys.argv) > 2 else 10
    pack, bills = Pack(rp), {}
    for folder, key in (("entity", "minecraft:client_entity"), ("attachables", "minecraft:attachable")):
        for file in (rp / folder).rglob("*.json"):
            d = load(file).get(key, {}).get("description")
            if d:
                bills[(folder, d["identifier"].replace("kingdomsatwar:", ""))] = pack.bill(d)
    for folder, title in (("entity", "Wesen"), ("attachables", "Anlegbares")):
        own = {name: b for (f, name), b in bills.items() if f == folder}
        if not own:
            continue
        steps = sorted(b["schritte"] for b in own.values())
        print(f"== {title}: {len(own)}; Schritte je Bild: Mitte {steps[len(steps) // 2]}, neun von zehn unter {steps[len(steps) * 9 // 10]}, zusammen {sum(steps)}; Bilder {sum(b['bilder'] for b in own.values()) / 1e6:.0f} MB")
        for key, unit in (("schritte", "Schritte"), ("flaechen", "Flächen"), ("knochen", "Knochen"), ("bilder", "Bilder")):
            top = sorted(own.items(), key=lambda item: -item[1][key])[:most]
            print(f"   {unit}: " + ", ".join(f"{name} {b[key] if key != 'bilder' else round(b[key] / 1e6, 1)}{' MB' if key == 'bilder' else ''}"
                                             + (f" ({b['vorher']}+{b['bewegt']}+{b['gezeichnet']})" if key == "schritte" else f" ×{b['lagen']}" if key == "flaechen" else "") for name, b in top))
    groups(bills)
    whole = Counter()
    for file in (rp / "textures").rglob("*.png"):
        with Image.open(file) as image:
            whole["/".join(file.relative_to(rp / "textures").parts[:2])] += image.width * image.height * 4
    print("== Bilder ausgepackt: " + ", ".join(f"{name} {n / 1e6:.0f} MB" for name, n in whole.most_common(12)) + f"; zusammen {sum(whole.values()) / 1e6:.0f} MB")


if __name__ == "__main__":
    main()
