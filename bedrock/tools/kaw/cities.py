"""Minecrafts Endstädte (in der Java-Mod steht die Sternwarte an ihrer Stelle). Bedrock hat keinen Schalter dafür; world/cities.js räumt sie, bevor jemand hinkommt. Damit nie eine
verschwindet, die schon jemand gesehen hat, setzt der Weltgenerator in jeden neuen Chunk des Endes eine Marke: einen unsichtbaren Block ohne Widerstand in der untersten Lage der Welt.
Wo sie fehlt, ist das Land älter, und die Stadt bleibt. (Der Block ist der Platzhalter aus puzzle.py; eine eigene Kennung braucht es nicht.)"""
from .common import MOD
from .puzzle import HUSH

STEP = 29
NAME = f"{MOD}:end_mark"


def run(ctx) -> None:
    ctx.write("bp", "features/end_mark.json", {"format_version": "1.21.40", "minecraft:single_block_feature": {
        "description": {"identifier": NAME}, "places_block": HUSH[0], "enforce_placement_rules": False, "enforce_survivability_rules": False, "may_replace": ["minecraft:air"]}})
    ctx.write("bp", "feature_rules/end_mark_rule.json", {"format_version": "1.21.40", "minecraft:feature_rules": {
        "description": {"identifier": f"{NAME}_rule", "places_feature": NAME},
        "conditions": {"placement_pass": "final_pass", "minecraft:biome_filter": [{"test": "has_biome_tag", "operator": "==", "value": "the_end"}]},
        "distribution": {"iterations": 1, "x": 8, "y": 0, "z": 8}}})
    ctx.report("eine Marke je Chunk im Ende")
