"""Alle Wesen: Aussehen (entity_looks) und Verhalten (entity_minds)."""
import json
import multiprocessing
import os
from pathlib import Path

from . import entity_minds
from .entity_looks import Look, Pictures
from .entity_meshes import MeshLook
from .entity_table import entry

VANILLA = json.loads((Path(__file__).parent / "vanilla_ids.json").read_text(encoding="utf-8"))
#: Geschosse, die der Gegenstands-Umwandler anlegt, und Dinge, die in Bedrock Scripts und Partikel übernehmen
ELSEWHERE = {"thrown_weapon", "crafted_arrow", "ice_chunk", "gladiator_net", "storm_trident", "star_arrow", "star_web_shot"}
#: Zeichen am Boden, Lichter, Filmbilder: in Bedrock Partikel
EFFECTS = {"missing_zone", "scanline", "afterimage", "sky_bolt", "spell_fx", "seal_break", "intro_vision", "festival", "ore_glow", "starfall", "meteorite", "seat"}


class Drawn:
    """Was das Verhalten vom Aussehen wissen muss."""

    def __init__(self, look_keys, poses):
        self.look_keys, self.poses = look_keys, poses


def draw(ctx, pictures, name):
    """Zeichnet ein Wesen (läuft in einem eigenen Prozess) und gibt nur das Nötige zurück."""
    before = len(ctx.warnings), set(ctx.item_textures)
    identifier = VANILLA.get(name, f"kingdomsatwar:{name}")
    look = Look(ctx, pictures, name, identifier, entry(name))
    ok = look.build()
    if not ok:                 # Geschosse und Lichter ohne Gliedermodell
        look = MeshLook(ctx, pictures, name, identifier)
        ok = look.build()
    if ok:
        look.write()
    return {"name": name, "ok": ok, "looks": look.look_keys, "poses": look.poses, "clips": look.gestures, "warnings": ctx.warnings[before[0]:] + [f"{name}: {w}" for w in look.warnings],
            "items": {k: v for k, v in ctx.item_textures.items() if k not in before[1]}}


_worker = {}


def _start(ctx):
    _worker["ctx"], _worker["pictures"] = ctx, Pictures(ctx)


def _draw(name):
    return draw(_worker["ctx"], _worker["pictures"], name)


def run(ctx):
    names = [n for n in ctx.drawings if n not in ELSEWHERE and n not in EFFECTS]
    ctx.models            # einmal auspacken, bevor sich die Arbeit teilt
    workers = int(os.environ.get("KAW_WORKERS", "2"))
    if workers > 1:
        with multiprocessing.get_context("fork").Pool(workers, _start, (ctx,), maxtasksperchild=60) as pool:
            results = list(pool.imap(_draw, names, 4))
    else:
        _start(ctx)
        results = [_draw(n) for n in names]
    looks, clips, poses, done, without = {}, {}, {}, 0, []
    drawn = {}
    for r in results:
        name = r["name"]
        ctx.warnings += r["warnings"]
        ctx.item_textures.update(r["items"])
        if not r["ok"]:
            without.append(name)
            continue
        drawn[name] = Drawn(r["looks"], r["poses"])
        done += 1
        if name not in VANILLA or name in entity_minds.OWN_MIND:
            if len(r["looks"]) > 1:
                looks[name] = r["looks"]
            if r["poses"]:
                poses[name] = r["poses"]
        if r["clips"]:
            clips[name] = r["clips"]
    ctx.write("bp", "scripts/data/looks.js", "// Erzeugt von tools/kaw/entities.py: Gestalten (Nummer = Eigenschaft kingdomsatwar:look), Haltungen (Bit in kingdomsatwar:poses)\n"
              "// und Gesten (Dauer in Ticks) der Wesen.\n"
              f"export const LOOKS = {json.dumps(looks, separators=(',', ':'))};\nexport const POSES = {json.dumps(poses, separators=(',', ':'))};\n"
              f"export const CLIPS = {json.dumps(clips, separators=(',', ':'))};\n")
    if without:
        ctx.warn("ohne aufgezeichnetes Modell: " + ", ".join(without))
    entity_minds.run(ctx, VANILLA, drawn, ELSEWHERE | EFFECTS)
    kinds = sorted(json.loads(f.read_text(encoding="utf-8"))["minecraft:entity"]["description"]["identifier"] for f in (ctx.bp / "entities").glob("*.json"))
    ctx.write("bp", "scripts/data/kinds.js", f"// Erzeugt: Kennungen aller Wesen, deren Verhalten im Paket steht.\nexport const KINDS = {json.dumps(kinds, separators=(',', ':'))};\n")
    ctx.report(f"{done} Wesen gezeichnet, {len(without)} ohne Modell")
