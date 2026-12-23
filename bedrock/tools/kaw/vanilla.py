"""Was bei Minecraft in Bedrock anders heißt als in Java: Gegenstände, Blöcke, Merkmale (Tags)."""

#: Gegenstände und Blöcke von Minecraft, die die Mod in Rezepten und Beute nennt
RENAMED = {
    "minecraft:bricks": "minecraft:brick_block", "minecraft:cobweb": "minecraft:web", "minecraft:end_stone_bricks": "minecraft:end_bricks",
    "minecraft:lily_pad": "minecraft:waterlily", "minecraft:map": "minecraft:empty_map", "minecraft:note_block": "minecraft:noteblock",
    "minecraft:terracotta": "minecraft:hardened_clay", "minecraft:nether_bricks": "minecraft:nether_brick", "minecraft:nether_brick": "minecraft:netherbrick",
    "minecraft:red_nether_bricks": "minecraft:red_nether_brick", "minecraft:snow_block": "minecraft:snow", "minecraft:snow": "minecraft:snow_layer",
    "minecraft:magma_block": "minecraft:magma", "minecraft:melon": "minecraft:melon_block", "minecraft:jack_o_lantern": "minecraft:lit_pumpkin",
    "minecraft:dead_bush": "minecraft:deadbush", "minecraft:slime_block": "minecraft:slime", "minecraft:spawner": "minecraft:mob_spawner",
    "minecraft:stone_stairs": "minecraft:normal_stone_stairs", "minecraft:cobblestone_stairs": "minecraft:stone_stairs", "minecraft:nether_quartz_ore": "minecraft:quartz_ore",
    "minecraft:rooted_dirt": "minecraft:dirt_with_roots", "minecraft:small_dripleaf": "minecraft:small_dripleaf_block", "minecraft:item_frame": "minecraft:frame",
    "minecraft:glow_item_frame": "minecraft:glow_frame",
    "minecraft:powered_rail": "minecraft:golden_rail", "minecraft:dirt_path": "minecraft:grass_path", "minecraft:sugar_cane": "minecraft:sugar_cane",
    "minecraft:rooted_dirt": "minecraft:dirt_with_roots", "minecraft:small_dripleaf": "minecraft:small_dripleaf_block", "minecraft:item_frame": "minecraft:frame",
    "minecraft:glow_item_frame": "minecraft:glow_frame", "minecraft:light_gray_glazed_terracotta": "minecraft:silver_glazed_terracotta",
    "minecraft:stonecutter": "minecraft:stonecutter_block",
    # den Spektralpfeil gibt es in Bedrock nicht
    "minecraft:spectral_arrow": "minecraft:arrow",
}
COLORS = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"]
#: Merkmale von Minecraft in Rezepten -> das gleiche Merkmal in Bedrock (str) oder die Gegenstände, die dazugehören (Liste)
TAGS = {
    "minecraft:planks": "minecraft:planks", "minecraft:logs": "minecraft:logs", "minecraft:wool": "minecraft:wool", "minecraft:coals": "minecraft:coals",
    "minecraft:eggs": "minecraft:egg", "minecraft:wooden_slabs": "minecraft:wooden_slabs", "minecraft:banners": "minecraft:banner",
    "minecraft:dyes": [f"minecraft:{c}_dye" for c in COLORS],
    "minecraft:leaves": [f"minecraft:{w}_leaves" for w in ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "cherry", "mangrove", "pale_oak", "orange_poplar", "red_poplar",
                                                       "yellow_poplar")]
    + ["minecraft:azalea_leaves", "minecraft:azalea_leaves_flowered"],
    "minecraft:small_flowers": [f"minecraft:{f}" for f in ("dandelion", "poppy", "blue_orchid", "allium", "azure_bluet", "red_tulip", "orange_tulip", "white_tulip",
                                                         "pink_tulip", "oxeye_daisy", "cornflower", "lily_of_the_valley", "torchflower")],
    "minecraft:wooden_fences": [f"minecraft:{w}_fence" for w in ("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "cherry", "mangrove", "pale_oak", "poplar", "bamboo",
                                                                "crimson", "warped")],
    "minecraft:diamond_tool_materials": ["minecraft:diamond"], "minecraft:repairs_diamond_armor": ["minecraft:diamond"],
    "minecraft:iron_tool_materials": ["minecraft:iron_ingot"], "c:ingots/gold": ["minecraft:gold_ingot"],
}


def name(java: str) -> str:
    """Die Kennung eines Gegenstands oder Blocks in Bedrock."""
    return RENAMED.get(java, java)
