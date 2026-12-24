"""Sicher: Nichts, was der Client rechnet, darf ins Leere greifen – das schriebe auf dem Gerät eine Zeile ins Inhaltsprotokoll, unter Umständen in jedem Bild
(tools/pruefe_geraet.py zählt nach). Läuft am Ende des Baus (common.finish).

1. Teilchen bekommen vieles vom Script (Farbe, Größe, Zahl). Damit auch dann alles gesetzt ist, wenn eines fehlt, beginnt jedes mit einem Grundwert dafür:
   `variable.size = variable.size ?? 1;`.
2. Bewegungen drehen an Knochen, die keines der Wesen hat, die sie benutzen (Kleider und Beiwerk anderer Gestalten): Diese Kanäle fallen weg.
3. Speer und Dreizack von Minecraft fragen in jedem Bild ihren Träger, wie er sie hält. Zombies, Ertrunkene, Piglins und alle eigenen Wesen mit Händen
   antworten darauf: Die Werte sind gesetzt und für andere lesbar („public“), wie bei Mojangs eigenen Wesen."""
import json
from collections import defaultdict

from formeln import particle_needs

#: was ohne Angabe 1 ist (alles andere 0): Maße, Zahl und Dauer
ONE = {"alpha", "size", "n", "count", "life", "radius", "height", "width", "range", "len", "span", "turns", "s0", "s1", "r1"}

#: danach fragen Speer (animation.spear.held_third_person) und Dreizack (controller.animation.trident.wield) ihren Träger
ASKED = ("is_brandishing_spear", "tp_melee_spear_attack_attachable_position_z", "tp_melee_spear_use_attachable_rotation_z")


def start(name: str, parts: set) -> str:
    """Der Grundwert einer Variable; eine mit Teilen (Farbe, Richtung) wie bei Mojangs Trankspritzern."""
    if not parts:
        return f"variable.{name} = variable.{name} ?? {1 if name in ONE else 0};"
    value = "1.0" if parts & set("rgb") else "0.0"
    return f"variable.{name} ?? {{ {' '.join(f'variable.{name}.{p} = {value};' for p in sorted(parts, key='rgbaxyz'.find))} }};"


def particles(ctx) -> int:
    changed = 0
    for file in sorted((ctx.rp / "particles").rglob("*.json")) if (ctx.rp / "particles").is_dir() else ():
        data = json.loads(file.read_text(encoding="utf-8"))
        needs = particle_needs(data["particle_effect"])
        if needs:
            first = data["particle_effect"]["components"].setdefault("minecraft:emitter_initialization", {})
            first["creation_expression"] = " ".join([*(start(name, needs[name]) for name in sorted(needs)), first.get("creation_expression", "")]).strip()
            ctx.write("rp", file.relative_to(ctx.rp).as_posix(), data)
            changed += 1
    return changed


def bones(ctx) -> int:
    """Kanäle an Knochen, die es bei niemandem gibt, der die Bewegung angemeldet hat. Nur die eigenen Bewegungen eines Wesens (`animation.kaw.<wesen>.…`):
    Gemeinsame (krieg, leute …) spielen Scripts auch auf Spielern, und die haben andere Knochen. Was ein Attachable bewegt, bleibt unberührt: Dort meinen
    Kanäle auch Knochen des Trägers."""
    shapes, users, worn_moves = {}, defaultdict(list), set()
    for file in (ctx.rp / "models").rglob("*.json"):
        for g in json.loads(file.read_text(encoding="utf-8")).get("minecraft:geometry", []):
            shapes[g["description"]["identifier"]] = {b["name"].lower() for b in g.get("bones", [])}
    for folder, key in (("entity", "minecraft:client_entity"), ("attachables", "minecraft:attachable")):
        for file in (ctx.rp / folder).glob("*.json") if (ctx.rp / folder).is_dir() else ():
            d = json.loads(file.read_text(encoding="utf-8"))[key]["description"]
            for move in set(d.get("animations", {}).values()):
                if folder == "attachables":
                    worn_moves.add(move)
                users[move].append((d["identifier"].split(":")[-1], list(d.get("geometry", {}).values())))
    dropped = 0
    for file in sorted((ctx.rp / "animations").rglob("*.json")):
        data, before = json.loads(file.read_text(encoding="utf-8")), dropped
        for name, move in data.get("animations", {}).items():
            worn = [g for _, own in users[name] for g in own]
            if name in worn_moves or name.split(".")[2] not in {who for who, _ in users[name]} or not move.get("bones") or any(g not in shapes for g in worn):          # (oder ein Modell von Minecraft)
                continue
            have = set().union(*(shapes[g] for g in worn))
            gone = [b for b in move["bones"] if b.lower() not in have]
            for b in gone:
                del move["bones"][b]
            dropped += len(gone)
            if not move["bones"]:          # eine leere Liste liest das Spiel nicht – und verwirft dann die ganze Datei (tools/formelprobe.py)
                del move["bones"]
        if dropped > before:
            ctx.write("rp", file.relative_to(ctx.rp).as_posix(), data)
    return dropped


def bearers(ctx) -> int:
    """Alle, die etwas in die Hand nehmen können, sagen, wie sie einen Speer halten: gar nicht besonders."""
    changed = 0
    for file in sorted((ctx.rp / "entity").glob("*.json")) if (ctx.rp / "entity").is_dir() else ():
        data = json.loads(file.read_text(encoding="utf-8"))
        d = data["minecraft:client_entity"]["description"]
        scripts = d.setdefault("scripts", {})
        if not d.get("enable_attachables") or set(ASKED) <= {k.removeprefix("variable.") for k in scripts.get("variables", {})}:
            continue
        scripts["variables"] = {**scripts.get("variables", {}), **{f"variable.{v}": "public" for v in ASKED}}
        scripts["initialize"] = [*(f"variable.{v} = 0;" for v in ASKED), *scripts.get("initialize", [])]
        ctx.write("rp", file.relative_to(ctx.rp).as_posix(), data)
        changed += 1
    return changed


def run(ctx) -> None:
    ctx.report(f"{particles(ctx)} Teilchen mit Grundwerten, {bones(ctx)} Kanäle an fehlenden Knochen entfernt, {bearers(ctx)} Wesen antworten Speer und Dreizack")
