"""Krieg und Reiche: was sich aus der Java-Mod umwandeln lässt – Angriffswerte der Waffen in der Hand eines Soldaten."""
import json

STEP = 53

#: Was eine Waffe von Minecraft einem Wesen in Java an Angriff gibt (Attribut, ohne den Grundwert)
VANILLA = {"wooden_sword": 3, "golden_sword": 3, "stone_sword": 4, "copper_sword": 4, "iron_sword": 5, "diamond_sword": 6, "netherite_sword": 7,
           "wooden_axe": 6, "golden_axe": 6, "stone_axe": 8, "copper_axe": 8, "iron_axe": 8, "diamond_axe": 8, "netherite_axe": 9, "mace": 5, "trident": 8,
           "wooden_spear": 0, "golden_spear": 0, "stone_spear": 1, "copper_spear": 1, "iron_spear": 2, "diamond_spear": 3, "netherite_spear": 4}


def attack(ctx) -> dict:
    out = {f"minecraft:{name}": value for name, value in VANILLA.items()}
    for name, item in ctx.items.items():
        for modifier in item["components"].get("minecraft:attribute_modifiers", []):
            if modifier.get("type") == "minecraft:attack_damage" and modifier.get("slot") in (None, "mainhand", "any", "hand"):
                out[name if ":" in name else f"kingdomsatwar:{name}"] = modifier["amount"]
    return out


def run(ctx):
    values = attack(ctx)
    ctx.write("bp", "scripts/data/war.js", "// Erzeugt von tools/kaw/war.py: was eine Waffe einem Kämpfer an Angriff gibt.\n"
              f"export const ATTACK = {json.dumps(values, separators=(',', ':'))};\n")
    ctx.report(f"{len(values)} Waffen")
