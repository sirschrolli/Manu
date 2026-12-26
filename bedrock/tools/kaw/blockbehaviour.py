"""Was unsere Blöcke von selbst tun: welcher Block welche Script-Bausteine trägt (bp/scripts/blocks/*.js) und die Tabellen dazu
(bp/scripts/data/block_rules.js).

    FIRM    Name -> welche Seiten eine volle, feste Fläche haben (Bits: oben 1, unten 2, Nord 4, Süd 8, West 16, Ost 32); fehlt er: alle
    GROWS   Name -> was wächst und wie (kind: field, water, wart, bush, sapling, vine, grass, moss, soil)
    TREES   Baum -> { count, at }: wie viele Vorlagen es gibt und wo ihre Ecke liegt, vom Setzling aus gesehen

Kein Baustein hier braucht „minecraft:tick“: Wer etwas tut, wird angestoßen (Nachbar, Zufallstick, Berührung) oder steht in einer Runde, die
nur nach den Blöcken um die Spieler schaut."""
from __future__ import annotations

import json

from .common import MOD

#: Java-Klasse -> woran der Block hält (Seiten und Zusätze: blocks/support.js)
HOLDS = {
    **dict.fromkeys(("GlowcapBlock", "CrystalClusterBlock", "GlowCoralBlock", "SeashellBlock", "PuffballBlock", "SpiderEggsBlock", "SpringPlateBlock", "AnimalTrapBlock",
                     "CrystalFormationBlock", "TownBannerBlock"), {"side": "down"}),
    "FlowerBedBlock": {"side": "down", "afloat": True}, "SeaAnemoneBlock": {"side": "down", "water": True}, "RelicBlock": {"side": "center"}, "FeastBlock": {"side": "center"},
    "CheeseWheelBlock": {"side": "center"}, "PeltRugBlock": {"side": "any"}, "AshLayerBlock": {"side": "layer"},
    **dict.fromkeys(("GardenDecorBlock", "TallDecorBlock", "RoseArchBlock"), {"side": "body"}),
    **dict.fromkeys(("GiantKelpBlock", "GiantKelpPlantBlock"), {"side": "kelp", "water": True}),
    "IcicleBlock": {"side": "up", "same": True}, "ChandelierBlock": {"side": "upcenter"}, "StarCocoonBlock": {"side": "upany"},
    "SilkStrandsBlock": {"side": "up", "same": True, "leaves": True}, "AmethystClusterBlock": {"side": "face"}, "SconceBlock": {"side": "behind"},
    **dict.fromkeys(("LanternBlock", "CocoonBlock"), {"side": "hang"}),
}
LINKS = {"WallBlock": "wall", "IronBarsBlock": "pane", "TableBlock": "table", "HugeMushroomBlock": "mushroom"}
OPENS = {"DoorBlock": "door", "TrapDoorBlock": "trapdoor", "FenceGateBlock": "gate"}
SEATS = {"oak_chair": 9, "oak_bench": 9, "throne": 8.5, "prison_bunk": 9}
#: Setzling -> Bäume (einer davon), vier im Quadrat; dark: wächst auch ohne Tageslicht
SAPLINGS = {
    "shadow_sapling": {"trees": ["shadow_tree"], "four": ["shadow_giant"]}, "glimmerwood_sapling": {"trees": ["glimmer_tree"], "four": ["glimmer_giant"]},
    "enderwood_sapling": {"trees": ["ender_tree"] * 3 + ["young_ender_tree"] * 2, "dark": True},
    "wisteria_sapling": {"trees": [f"{c}_wisteria_tree" for c in ("violet", "violet", "white", "pink")]},
    **{f"{w}_sapling": {"trees": [f"{w}_tree"], "dark": True} for w in ("kelpwood", "coralwood", "pearlwood", "abysswood")},
}
GROUND = {"shadow_grass": {"kind": "grass", "soil": "shadow_soil"}, "fae_grass": {"kind": "grass", "soil": "fae_soil"},
          **dict.fromkeys(("ender_moss", "chorus_moss", "ender_mycelium"), {"kind": "moss", "soil": "minecraft:end_stone"}), "void_moss": {"kind": "moss"},
          "shadow_farmland": {"kind": "soil", "soil": "shadow_soil"}}
VINES = {"glow_vines": {"side": "Down", "rate": 0.08}, "glimmer_vines": {"side": "Down", "rate": 0.08}, "star_vines": {"side": "Down", "rate": 0.06},
         **{f"{c}_wisteria_vines": {"side": "Down", "rate": 0.05} for c in ("violet", "white", "pink")},
         "giant_kelp": {"side": "Up", "rate": 0.14, "water": True}}
FALLS = {"ash_block", "rubble", "abyssal_sand", "shadow_sand", "drift_sand"}
#: Was man einfach überbaut (in Java „replaceable“). Riesentang und Leuchtalgen fehlen: Das Wasser um sie herum spülte sie sonst fort (beobachtet).
#: Auch der Mondfarn fehlt: Räumt das Spiel einen zweiteiligen Block beiseite, verschwindet der neue gleich mit.
REPLACED = {"shadow_sprouts", "pale_grass", "fae_sprouts", "ender_fern", "fresh_ash", *(f"{c}_wisteria_petals" for c in ("violet", "white", "pink"))}
#: Was Strom spürt
CONSUMER = {"minecraft:redstone_consumer": {"min_power": 0}}


def _faces(boxes: list) -> int:
    """Welche Seiten eines Blocks ein einzelner Kasten ganz bedeckt."""
    bits = 0
    for box in boxes:
        if box == "?":
            continue
        lo, hi = box[:3], box[3:]
        for bit, axis, end in ((1, 1, 16), (2, 1, 0), (4, 2, 0), (8, 2, 16), (16, 0, 0), (32, 0, 16)):
            flat = [k for k in range(3) if k != axis]
            if (hi[axis] >= 16 if end else lo[axis] <= 0) and all(lo[k] <= 0 and hi[k] >= 16 for k in flat):
                bits |= bit
    return bits


def _fruit(ctx, name: str) -> str:
    """Was der Strauch trägt: der erste Gegenstand seiner Beutetabelle."""
    text = ctx.source(f"data/{MOD}/loot_table/blocks/{name}.json").read_text(encoding="utf-8")

    def first(node):
        if isinstance(node, dict):
            if str(node.get("type", "")).endswith(":item") and "name" in node:
                return node["name"]
            node = list(node.values())
        if isinstance(node, list):
            for part in node:
                found = first(part)
                if found:
                    return found
        return None

    return first(json.loads(text)).split(":")[1]


def growth(ctx, name: str, classes: set) -> dict | None:
    if name in SAPLINGS:
        return {"kind": "sapling", **SAPLINGS[name]}
    if name in GROUND:
        return GROUND[name]
    if name in VINES:
        return {"kind": "vine", **VINES[name]}
    if classes & {"BerryBushBlock", "SoulBerryBushBlock", "SeaGrapeBlock"}:
        return {"kind": "bush", "fruit": _fruit(ctx, name)}
    if "NetherWartBlock" in classes:
        return {"kind": "wart"}
    if "CropBlock" in classes:
        return {"kind": "water"} if "RiceBlock" in classes else {"kind": "field", **({"dark": True} if "ShadowTuberBlock" in classes else {})}
    return None


def components(ctx, name: str, block: dict, classes: set) -> dict:
    """Die Script-Bausteine eines Blocks."""
    out = {}

    def put(baustein: str, **values):
        out[f"{MOD}:{baustein}"] = values

    held = next((HOLDS[c] for c in HOLDS if c in classes), None)
    if name.removesuffix("_plant") in VINES and "side" not in (held or {}):
        held = {"side": "up", "same": True, "leaves": True}
    if classes & {"SeaGrapeBlock", "RiceBlock"}:
        held = {"side": "any", "water": True}      # auf welchem Boden, sagt minecraft:placement_filter
    if held:
        put("holds", **held)
    for table, baustein in ((LINKS, "links"), (OPENS, "opens")):
        kind = next((k for c, k in table.items() if c in classes), None)
        if kind and name != "secret_shelf":
            put(baustein, kind=kind)
            if baustein == "opens":
                out.update(CONSUMER)
    grows = growth(ctx, name, classes)
    if grows:
        if grows["kind"] != "moss" or "soil" in grows:
            put("grows")
        if grows["kind"] == "bush":
            put("fruit")
        if grows["kind"] == "soil":
            put("trampled")
            out["minecraft:entity_fall_on"] = {"min_fall_distance": 0.6}
    if name.removesuffix("_plant") in VINES:
        put("vine")
    if name.endswith(("_log", "_wood")) and "RotatedPillarBlock" in classes:
        put("trunk")
    if "LeavesBlock" in classes:
        put("leaves")
    if name in FALLS:
        put("falls")
    if name in REPLACED:
        out["minecraft:replaceable"] = {}
    if name in SEATS:
        put("seat", height=SEATS[name])
    if "FlowerPotBlock" in classes:
        put("pot")
    if name == "puffball":
        put("puffs")
    if name == "spring_plate":
        put("spring")
    if name == "spider_eggs":
        put("eggs")
    if name == "silk_cocoon":
        put("cocoon")
    if classes & {"SecretStoneBlock", "StepStoneBlock", "SecretShelfBlock"}:
        put("secret", kind="stone" if "SecretStoneBlock" in classes else "step" if "StepStoneBlock" in classes else "shelf")
        out.update(CONSUMER)
    if "SecretSwitchBlock" in classes:
        put("switch", kind="book" if name == "loose_book" else "sconce")
    return out


#: Hier gibt ein Script die Beute (mit Muster und Farben)
BY_SCRIPT = {"stained_window"}


def unsilky(ctx) -> list:
    """Blöcke, bei denen Behutsamkeit nichts ändert (Felder, Kristalle, doppelte Stufen, angeschnittene Speisen) oder deren Beute ein Script gibt. Bedrock
    lässt mit Behutsamkeit jeden eigenen Block als er selbst fallen; blocks/silk.js gibt für diese hier, was die Beutetabelle sagt."""
    def gifts(node, kept):
        """Jeder Gegenstand der Tabelle: (Name, braucht er Behutsamkeit?, liegt er genau einmal und immer da?)."""
        if isinstance(node, list):
            for n in node:
                yield from gifts(n, kept)
        elif isinstance(node, dict):
            text = json.dumps({k: v for k, v in node.items() if k in ("condition", "conditions", "modifier", "functions")})
            kept = (kept[0] or "silk_touch" in text, kept[1] and not any(w in text for w in ("match_block", "block_state", "set_count", "random_chance", "table_bonus", "copy_")))
            if node.get("type") == "minecraft:item" and "name" in node:
                yield node["name"], *kept
            for k in ("pools", "entries", "children"):
                yield from gifts(node.get(k, []), kept)

    out = []
    for full, block in ctx.blocks.items():
        name, source = full.split(":")[1], ctx.source(f"data/{MOD}/loot_table/blocks/{full.split(':')[1]}.json")
        found = list(gifts(json.loads(source.read_text(encoding="utf-8")), (False, True))) if source else []
        own = [g for g in found if g[0] == full]
        if block["hardness"] >= 0 and (name in BY_SCRIPT or not any(silk for _, silk, _ in own) and not (len(found) == 1 and own and own[0][2])):
            out.append(name)
    return out


def write(ctx, trees: dict | None = None) -> None:
    """Die Tabellen für die Scripts."""
    firm, grows = {}, {}
    for full, block in ctx.blocks.items():
        name, classes = full.split(":")[1], {c.rsplit(".", 1)[-1].rsplit("$", 1)[-1] for c in block["class"]}
        sides = [_faces(look["collision"]) for look in block["looks"]]
        least = sides[0]
        for s in sides:
            least &= s
        if least != 63 and not classes & {"SlabBlock", "StairBlock"}:
            firm[name] = least
        found = growth(ctx, name, classes)
        if found:
            grows[name] = found
    line = lambda v: json.dumps(v, separators=(",", ":"), ensure_ascii=False)  # noqa: E731
    ctx.write("bp", "scripts/data/block_rules.js", "// Erzeugt von tools/kaw/blockbehaviour.py: feste Seiten, was wächst, die Baumvorlagen (siehe dort).\n"
              f"export const FIRM = {line(firm)};\nexport const GROWS = {line(grows)};\nexport const TREES = {line(trees or {})};\n"
              f"export const UNSILKY = {line(unsilky(ctx))};\n")
