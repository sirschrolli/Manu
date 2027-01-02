"""Minecrafts Minen (in der Java-Mod abgeschaltet). Bedrock hat keinen Schalter dafür, und der Erzeuger fragt hier auch kein Biom: Weder der Name noch das Merkmal „deep_dark“ hält
sie ab (gemessen auf 1.26.71). Darum setzt der Weltgenerator in jeden neuen Chunk der Oberwelt einen Merkstein ins Grundgestein, der aussieht wie dieses. Tickt der Chunk zum
ersten Mal, nimmt world/mines.js heraus, was von einer Mine darin steckt, und macht aus dem Merkstein wieder Grundgestein. Abschalten: die Konstante AWAY dort."""
from .common import MOD

STEP = 28
MARK = f"{MOD}:mine_mark"


def run(ctx) -> None:
    looks = {"*": {"texture": ctx.terrain_texture("mc_bedrock", "textures/blocks/bedrock"), "render_method": "opaque"}}
    ctx.write("bp", "blocks/mine_mark.json", {"format_version": "1.26.70", "minecraft:block": {
        "description": {"identifier": MARK, "menu_category": {"category": "none"}},
        "components": {MARK: {}, "minecraft:tick": {"interval_range": [40, 60], "looping": True}, "minecraft:geometry": "minecraft:geometry.full_block", "minecraft:material_instances": looks,
                       "minecraft:destructible_by_mining": False, "minecraft:destructible_by_explosion": False, "minecraft:movable": {"movement_type": "immovable"},
                       "minecraft:map_color": "#707070"}}})
    ctx.write("bp", "features/mine_mark.json", {"format_version": "1.21.40", "minecraft:single_block_feature": {
        "description": {"identifier": MARK}, "places_block": MARK, "enforce_placement_rules": False, "enforce_survivability_rules": False, "may_replace": ["minecraft:bedrock"]}})
    ctx.write("bp", "feature_rules/mine_mark_rule.json", {"format_version": "1.21.40", "minecraft:feature_rules": {
        "description": {"identifier": f"{MARK}_rule", "places_feature": MARK},
        "conditions": {"placement_pass": "final_pass", "minecraft:biome_filter": [{"test": "has_biome_tag", "operator": "==", "value": "overworld"}]},
        "distribution": {"iterations": 1, "x": 8, "y": -64, "z": 8}}})
    for code, name in (("de_DE", "Grundgestein"), ("en_US", "Bedrock")):
        ctx.lang[code][f"tile.{MARK}.name"] = name
    ctx.report("ein Merkstein je Chunk")
