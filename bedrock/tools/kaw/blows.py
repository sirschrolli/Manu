"""Wie ein Schlag klingt: je Waffenart ein eigener Luftzug, wenn er danebengeht, und ein eigener Treffer (`minecraft:swing_sounds`).

In Java klingt jede Waffe gleich. Hier rauscht ein Hammer tief und dumpft beim Treffer, eine Sense zieht weit durch, ein Dolch zischt kurz; Schwerter und
Werkzeuge behalten die Klänge von Minecraft. Ab Gegenstandsformat 1.26.50 gelten Namen aus sound_definitions.json, auch eigene – andere sind stumm
(tools/pruefe_geraet.py sieht nach). Die eigenen sind Klangdateien der Mod in anderer Höhe und Lautstärke: keine Datei kommt dazu."""
import json

from . import sounds, swing, vanillasounds
from .common import MOD

SPEAR = {"attack_miss": "item.spear.attack_miss", "attack_hit": "item.spear.attack_hit"}
#: Wenn ein Reiter oder Läufer die Lanze senkt
LOWER = "item.spear.use"
#: Klingen, die man mit beiden Händen führt, und kurze, mit denen man schnell zusticht
GREAT = {"abyssite_greatsword"}
QUICK = {"nightsteel_dagger", "titanium_dagger", "tide_dagger", "throwing_knife", "serpent_fang", "venom_fang", "ember_fang", "ember_fang_blade", "claw_blade", "werewolf_claw", "crab_claw"}
#: Name -> (Vorlage: Ereignis der Mod oder Dateien von Minecraft, Tonhöhen, Lautstärke, Untertitel)
OWN = {
    "heavy.swing": ("entity.robber_knight.swing", (.94, 1.04), .32, "weak"), "heavy.hit": ("item.morning_star.smash", (1.12, 1.24), .36, "strong"),
    "heavy.critical": ("item.morning_star.smash", (.92, .98), .5, "crit"),
    "wide.swing": ("entity.phasmor.swing", (1.0, 1.12), .32, "weak"), "wide.hit": ("entity.griffin.strike", (.78, .86), .5, "strong"),
    "quick.swing": ("mob/player/attack/weak", (1.3, 1.42), .2, "weak"), "quick.hit": ("entity.griffin.strike", (1.12, 1.24), .36, "strong")}


def group(name: str) -> str:
    return "heavy" if name in swing.HEAVY else "wide" if name in swing.MOWING | GREAT else "quick" if name in QUICK else ""


def of(name: str) -> dict | None:
    """Was in `minecraft:swing_sounds` eines Gegenstands steht; nichts: die Klänge von Minecraft."""
    art = group(name)
    if not art:
        return None
    return {"attack_miss": f"kaw.item.{art}.swing", "attack_hit": f"kaw.item.{art}.hit", **({"attack_critical_hit": f"kaw.item.{art}.critical"} if f"{art}.critical" in OWN else {})}


def run(ctx) -> None:
    """Trägt die eigenen Klänge ein."""
    java = json.loads(ctx.source(f"assets/{MOD}/sounds.json").read_text(encoding="utf-8"))
    for name, (model, pitches, volume, subtitle) in OWN.items():
        if model in java:          # dieselben Spielarten, die auch das Ereignis selbst behält: Nur ihre Dateien liegen im Paket
            files = [f"sounds/kaw/{e['name'].split(':')[1]}" for e in sounds.pick([{"name": s} if isinstance(s, str) else s for s in java[model]["sounds"]], model)]
        else:
            files = [f for i in range(1, 5) if (f := vanillasounds.file(f"{model}{i}"))]
        assert files, f"{name}: keine Klangdatei zu {model}"
        ctx.sound_definitions[f"kaw.item.{name}"] = {
            "category": "player", "max_distance": 16, "subtitle": f"subtitles.entity.player.attack.{subtitle}",
            "sounds": [{"name": file, "volume": volume, "pitch": pitch, **({"load_on_low_memory": True} if i + k == 0 else {})} for i, file in enumerate(files) for k, pitch in enumerate(pitches)]}
