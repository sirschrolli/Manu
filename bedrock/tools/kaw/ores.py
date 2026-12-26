"""Seltenere Erze (rules/HardWorld der Java-Mod): Nur jede zweite Erzader entsteht – bei unseren Erzen wie bei denen von Minecraft.

Kostet im Spiel nichts, denn es geschieht beim Erzeugen der Welt: Statt einer Ader steht dort jetzt „die Hälfte der Male eine Ader, sonst nichts“.
Unsere eigenen stehen schon da (Schritt „worldgen“); ihre Regeln zeigen danach auf die halbierte Fassung. Die von Minecraft liegen auch in Bedrock als
Features vor, und ein Paket darf sie ersetzen (auf 1.26.71 gemessen: gleiche Weltstelle, je Erz 45 bis 60 % der Blöcke). Die Namen stehen in Mojangs Verzeichnis
der Befehle. Die Erze des Nethers rechnet das Spiel selbst, an die kommt niemand heran."""
import json

from .common import MOD

STEP = 27
FORMAT = "1.21.40"
#: So viele der Adern entstehen noch
KEEP = 0.5
STONE = ["minecraft:stone", "minecraft:granite", "minecraft:diorite", "minecraft:andesite"]
DEEP = ["minecraft:deepslate", "minecraft:tuff"]
#: Feature von Minecraft -> Erz, Größe der Ader, wie oft ein Stück wegbleibt, das an Luft läge (Zahlen aus Java)
VEINS = {
    "coal_ore_feature": ("coal", 17, .5), "coal_ore_upper_feature": ("coal", 17, 0), "copper_ore_feature": ("copper", 10, 0), "dripstone_caves_copper_ore_feature": ("copper", 20, 0),
    "iron_ore_feature": ("iron", 9, 0), "iron_ore_small_feature": ("iron", 4, 0), "gold_ore_feature": ("gold", 9, .5), "gold_ore_lower_feature": ("gold", 9, .5),
    "gold_ore_extra_feature": ("gold", 9, 0), "redstone_ore_feature": ("redstone", 8, 0), "lapis_ore_feature": ("lapis", 7, 0), "lapis_ore_buried_feature": ("lapis", 7, 1),
    "diamond_ore_feature": ("diamond", 4, .5), "diamond_ore_large_feature": ("diamond", 12, .7), "diamond_ore_buried_feature": ("diamond", 8, 1), "emerald_ore_feature": ("emerald", 3, 0),
}
#: Diese gibt es nur einmal; alle anderen auch als „hosted_…“ (in neueren Höhlen)
SINGLE = {"dripstone_caves_copper_ore_feature", "emerald_ore_feature", "gold_ore_extra_feature"}


def run(ctx) -> None:
    def feature(full: str, kind: str, body: dict) -> str:
        ctx.write("bp", f"features/{full.split(':')[1]}.json", {"format_version": FORMAT, f"minecraft:{kind}": {"description": {"identifier": full}, **body}})
        return full

    # findet nie einen Platz: So bleibt an dieser Stelle einfach Stein
    nothing = feature(f"{MOD}:no_vein", "single_block_feature", {
        "places_block": "minecraft:stone", "enforce_placement_rules": False, "enforce_survivability_rules": False, "may_replace": ["minecraft:barrier"]})
    half = lambda full, vein: feature(full, "weighted_random_feature", {"features": [[vein, round(KEEP * 100)], [nothing, round((1 - KEEP) * 100)]]})

    for name, (ore, size, buried) in VEINS.items():
        vein = feature(f"{MOD}:vanilla_{name.removesuffix('_feature')}", "ore_feature", {
            "count": size, **({"discard_chance_on_air_exposure": buried} if buried else {}),
            "replace_rules": [{"places_block": f"minecraft:{ore}_ore", "may_replace": STONE}, {"places_block": f"minecraft:deepslate_{ore}_ore", "may_replace": DEEP}]})
        for replaced in (name,) if name in SINGLE else (name, f"hosted_{name}"):
            half(f"minecraft:{replaced}", vein)

    own = 0
    for file in sorted((ctx.bp / "feature_rules").glob("ore_*_rule.json")):
        rule = json.loads(file.read_text(encoding="utf-8"))
        description = rule["minecraft:feature_rules"]["description"]
        vein = description["places_feature"]
        if not vein.endswith("_half"):                       # (im Grundpaket steht vielleicht schon die halbierte)
            description["places_feature"] = half(f"{vein}_half", vein)
            ctx.rewrite("bp", f"feature_rules/{file.name}", rule)
        own += 1
    ctx.report(f"halb so viele Erzadern: {len(VEINS)} von Minecraft, {own} eigene")
