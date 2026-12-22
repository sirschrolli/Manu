"""Alle Wesen: Aussehen (entity_looks) und Verhalten (entity_minds)."""
import json
from pathlib import Path

from .entity_looks import Look, Pictures
from .entity_table import entry

VANILLA = json.loads((Path(__file__).parent / "vanilla_ids.json").read_text(encoding="utf-8"))
#: Geschosse, die der Gegenstands-Umwandler anlegt, und Dinge, die in Bedrock Scripts und Partikel übernehmen
ELSEWHERE = {"thrown_weapon", "crafted_arrow", "ice_chunk", "gladiator_net", "storm_trident", "star_arrow", "star_web_shot"}
#: Zeichen am Boden, Lichter, Filmbilder: in Bedrock Partikel
EFFECTS = {"missing_zone", "scanline", "afterimage", "sky_bolt", "spell_fx", "seal_break", "intro_vision", "festival", "ore_glow", "starfall", "meteorite", "seat"}


def run(ctx):
    pictures = Pictures(ctx)
    looks, clips, poses, done, without = {}, {}, {}, 0, []
    for name in ctx.drawings:
        if name in ELSEWHERE or name in EFFECTS:
            continue
        identifier = VANILLA.get(name, f"kingdomsatwar:{name}")
        look = Look(ctx, pictures, name, identifier, entry(name))
        if not look.build():
            without.append(name)
            continue
        look.write()
        done += 1
        if name not in VANILLA:
            if len(look.look_keys) > 1:
                looks[name] = look.look_keys
            if look.poses:
                poses[name] = look.poses
        if look.gestures:
            clips[name] = look.gestures
        for text in look.warnings:
            ctx.warn(f"{name}: {text}")
    ctx.write("bp", "scripts/data/looks.js", "// Erzeugt von tools/kaw/entities.py: Gestalten (Nummer = Eigenschaft kingdomsatwar:look), Haltungen (Bit in kingdomsatwar:poses)\n"
              "// und Gesten (Dauer in Ticks) der Wesen.\n"
              f"export const LOOKS = {json.dumps(looks, separators=(',', ':'))};\nexport const POSES = {json.dumps(poses, separators=(',', ':'))};\n"
              f"export const CLIPS = {json.dumps(clips, separators=(',', ':'))};\n")
    if without:
        ctx.warn("ohne aufgezeichnetes Modell: " + ", ".join(without))
    ctx.report(f"{done} Wesen gezeichnet, {len(without)} ohne Modell")
