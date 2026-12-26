"""Schritt „hero“: der Held. Liest den Talentbaum, die Kronen, Kleinode, Fähigkeiten, das Zubehör und die Regeln der Heldenerfahrung aus dem
Quelltext der Java-Mod (nichts ist abgetippt) und schreibt Tabellen für die Scripts:

  scripts/data/hero.js          Wege, Äste, Knoten, Werte je Punkt, Formeln der Wirkungen
  scripts/data/foes.js          was ein Wesen ist (Monster, Boss, Drache, untot …) und wie viel Heldenerfahrung es bringt; Erze
  scripts/data/looting.js       was bei Bossen mit Plünderung öfter fällt
  scripts/data/accessories.js   alles Zubehör mit Platz, Seltenheit, Herkunft und Werten
  textures/kaw/gui/hero/…       Bilder der Fenster und der Heldenleiste (gezeichnet aus den Bildern der Mod, siehe hero_art.py)
"""
import json
import re
from collections import Counter

from . import dazu_kampf, hero_art, hero_pack, hero_ui, window_ui, worn_ui
from .common import BEDROCK, MOD
from .dazu_erze import PRECIOUS

JAVA = "src/main/java/io/github/sirschrolli/kingdomsatwar/"
#: Bilder von Minecraft, die in Bedrock anders heißen als der Gegenstand in Java (sonst: textures/items/<name> oder textures/blocks/<name>).
#: Es sind nur Pfade – die Bilder selbst bringt das Spiel mit.
ICONS = {
    "anvil": "blocks/anvil_top_damaged_0", "banner": "items/banner_pattern", "bell": "items/villagebell", "bone_meal": "items/dye_powder_white",
    "book": "items/book_normal", "bow": "items/bow_standby", "cactus": "blocks/cactus_side", "chipped_anvil": "blocks/anvil_top_damaged_1",
    "clock": "items/clock_item", "conduit": "blocks/conduit_base", "cooked_beef": "items/beef_cooked", "crafting_table": "blocks/crafting_table_front",
    "crossbow": "items/crossbow_standby", "deepslate": "blocks/deepslate/deepslate", "dragon_breath": "items/dragons_breath",
    "dragon_head": "kaw/item/fire_dragon_scale", "dye_red": "items/dye_powder_red", "enchanted_book": "items/book_enchanted",
    "enchanted_golden_apple": "items/apple_golden", "enchanting_table": "blocks/enchanting_table_top", "fermented_spider_eye": "items/spider_eye_fermented",
    "firework_rocket": "items/fireworks", "firework_star": "items/fireworks_charge", "fire_charge": "items/fireball", "fishing_rod": "items/fishing_rod_uncast",
    "glistering_melon_slice": "items/melon_speckled", "glow_ink_sac": "items/dye_powder_glow", "golden_apple": "items/apple_golden", "golden_axe": "items/gold_axe",
    "golden_carrot": "items/carrot_golden", "golden_sword": "items/gold_sword", "grindstone": "blocks/grindstone_side", "hay_block": "blocks/hay_block_side",
    "heart_of_the_sea": "items/heartofthesea_closed", "ink_sac": "items/dye_powder_black", "iron_door": "items/door_iron", "lapis_lazuli": "items/dye_powder_blue",
    "lava_bucket": "items/bucket_lava", "lingering_potion": "items/potion_bottle_lingering", "mangrove_roots": "blocks/mangrove_roots_side",
    "milk_bucket": "items/bucket_milk", "nautilus_shell": "items/nautilus", "oak_leaves": "blocks/leaves_oak_opaque", "oak_log": "blocks/log_oak",
    "oak_sapling": "blocks/sapling_oak", "pointed_dripstone": "blocks/pointed_dripstone_up_tip", "poppy": "blocks/flower_rose",
    "powder_snow_bucket": "items/bucket_powder_snow", "redstone": "items/redstone_dust", "scaffolding": "blocks/scaffolding_side",
    "shield": "kaw/item/dragon_shield_icon", "slime_ball": "items/slimeball", "smithing_table": "blocks/smithing_table_top", "smoker": "blocks/smoker_front_on",
    "spectral_arrow": "items/arrow", "sunflower": "blocks/double_plant_sunflower_front", "target": "blocks/target_side", "tnt": "blocks/tnt_side",
    "totem_of_undying": "items/totem", "tripwire_hook": "blocks/trip_wire_source", "tropical_fish": "items/fish_clownfish_raw",
    "tropical_fish_bucket": "items/bucket_tropical", "water_bucket": "items/bucket_water", "wither_skeleton_skull": "items/skull_pottery_sherd",
    "wooden_sword": "items/wood_sword", "wool_white": "blocks/wool_colored_white", "banner_white": "items/banner_pattern", "zombie_head": "items/rotten_flesh",
}
#: … und was in Bedrock genauso heißt, aber ein Block ist
BLOCKS = {"amethyst_cluster", "bookshelf", "cherry_sapling", "crying_obsidian", "diamond_ore", "end_rod", "end_stone", "gold_block", "hanging_roots", "heavy_core",
          "iron_bars", "iron_block", "ladder", "lapis_block", "lightning_rod", "moss_block", "netherrack", "obsidian"}


def source(ctx, path: str) -> str:
    """Quelltext ohne Kommentare."""
    text = (ctx.main.parents[2] / JAVA / path).read_text(encoding="utf-8")
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    return re.sub(r"(?m)//[^\n]*$", "", text)


def split(args: str) -> list[str]:
    """Zerlegt eine Argumentliste an den Kommas der obersten Ebene."""
    out, depth, part = [], 0, ""
    for c in args:
        if c in "([{":
            depth += 1
        elif c in ")]}":
            depth -= 1
        if c == "," and depth == 0:
            out.append(part.strip())
            part = ""
        else:
            part += c
    return out + ([part.strip()] if part.strip() else [])


def body(text: str, start: int) -> str:
    """Der Inhalt der Klammer, die bei `start` beginnt."""
    depth = 0
    for i in range(start, len(text)):
        if text[i] in "({":
            depth += 1
        elif text[i] in ")}":
            depth -= 1
            if depth == 0:
                return text[start + 1:i]
    raise ValueError("Klammer nicht geschlossen")


def constants(text: str) -> dict[str, str]:
    """Die Konstanten eines Aufzählungstyps: Name -> Argumente (als Text), in der Reihenfolge des Quelltexts."""
    found, i = {}, 0
    while True:
        m = re.match(r"[\s,]*([A-Z][A-Z0-9_]*)\s*", text[i:])
        if not m:
            return found
        i += m.end()
        if i < len(text) and text[i] == "(":
            args = body(text, i)
            found[m[1]] = args
            i += len(args) + 2
        else:
            found[m[1]] = ""
        if text[i:].lstrip()[:1] == ";":
            return found


def enum(text: str, name: str) -> dict[str, str]:
    m = re.search(rf"enum {name}\b[^{{]*\{{", text)
    return constants(text[m.end():])


def numbers(text: str) -> dict[str, float]:
    """Alle Zahlen-Konstanten einer Klasse (public static final …)."""
    found = {}
    for kind, name, value in re.findall(r"static final (float|double|int|long) ([A-Z][A-Z0-9_]*) = ([^;]+);", text):
        value = re.sub(r"(?<=[0-9.])[fFdDlL]\b", "", value)
        value = re.sub(r"\b[A-Z][A-Z0-9_]*\b", lambda m: str(found.get(m[0], m[0])), value)
        if re.fullmatch(r"[-0-9.eE+*/() x A-Fa-f]+", value):
            try:
                number = eval(value, {"__builtins__": {}})      # nur Zahlen und Rechenzeichen, oben geprüft
            except (SyntaxError, NameError, TypeError):
                continue
            found[name] = int(number) if kind in ("int", "long") else round(float(number), 9)
    return found


def low(name: str | None) -> str | None:
    return None if name in (None, "null") else name.split(".")[-1].lower()


def icon(ctx, expression: str) -> str:
    """Bild eines Gegenstands aus „() -> Items.FEATHER“ oder „() -> …ModItems.MANA_CRYSTAL.get()“."""
    m = re.search(r"TarotCard\.([A-Z_]+)", expression)
    if m:
        return mod_icon(ctx, "tarot_" + m[1].lower(), "tarot_card")
    m = re.search(r"\bItems\.([A-Z_]+)(?:\.pick\(DyeColor\.([A-Z_]+)\))?", expression)
    if m and "registry" not in expression:
        name = m[1].lower() + (f"_{m[2].lower()}" if m[2] else "")
        path = ICONS.get(name) or ("blocks/" if name in BLOCKS else "items/") + name
        return "textures/" + path
    m = re.search(r"\.([A-Z_]+)\.get\(\)", expression)
    name = m[1].lower()
    return mod_icon(ctx, "blank_rune_stone" if name == "blank" else name)


def mod_icon(ctx, *names: str) -> str:
    for name in names:
        found = ctx.item_textures.get("kaw." + name)
        if found:
            return found["textures"]
        if ctx.source(f"assets/{MOD}/textures/item/{name}.png"):
            return ctx.copy_texture(f"item/{name}", f"item/{name}")
    ctx.warn(f"Held: kein Bild für {names[0]}")
    return "textures/kaw/gui/hero/hub"


def js(value) -> str:
    return json.dumps(value, ensure_ascii=False, separators=(",", ":"))


def table(name: str, values: dict, comment: str) -> str:
    lines = ",\n".join(f"{js(k)}:{js(v)}" for k, v in values.items())
    return f"/** {comment} */\nexport const {name} = {{\n{lines}\n}};\n"


# ------------------------------------------------------------------------------------------------------------ Talentbaum
def tree(ctx) -> str:
    text, level = source(ctx, "hero/HeroSkill.java"), source(ctx, "hero/HeroLevel.java")
    screen, ability = source(ctx, "client/hero/TalentTreeScreen.java"), source(ctx, "hero/HeroAbility.java")
    known = numbers(text)
    level_numbers = numbers(level)
    stats, situations = {}, {}
    for name, args in enum(text, "Stat").items():
        per, picture = split(args)
        stats[low(name)] = {"per": float(per), "icon": icon(ctx, picture)}
    for name, args in enum(text, "Situation").items():
        per, picture = split(args)
        situations[low(name)] = {"per": round(float(per.rstrip("f")), 4), "icon": icon(ctx, picture)}
    arms = {}
    for name, args in enum(text, "Arm").items():
        angle, color, picture = split(args)
        arms[low(name)] = {"angle": int(angle), "color": int(color, 16) & 0xFFFFFF, "icon": icon(ctx, picture)}
    branches = {}
    for name, args in enum(text, "Branch").items():
        arm, angle, color, picture, trunk = split(args)
        branches[low(name)] = {"arm": low(arm), "angle": int(angle), "color": int(color, 16) & 0xFFFFFF, "icon": icon(ctx, picture), **({"trunk": 1} if trunk == "true" else {})}
    nodes = {}
    for name, args in constants(text[re.search(r"enum HeroSkill\b[^{]*\{", text).end():]).items():
        a = split(args)
        node = {"b": low(a[0]), "d": int(a[1]), "x": int(a[2])}
        if a[3].startswith(("Stat.", "Situation.")):
            kind = "stat" if a[3].startswith("Stat.") else "when"
            node.update({"m": int(a[4]), "p": low(a[5]), "n": int(a[6]), "l": int(a[7]), kind: low(a[3])})
        else:
            node.update({"m": int(a[3]), "p": low(a[4]), "n": int(a[5]), "l": int(a[6])})
            if low(a[7]):
                node["t"] = low(a[7])
            if int(a[8]):
                node["tier"] = int(a[8])
            node["i"] = icon(ctx, ", ".join(a[9:]))
        nodes[low(name)] = {k: v for k, v in node.items() if v is not None}
    for name, node in nodes.items():
        if node.get("p") and list(nodes).index(node["p"]) > list(nodes).index(name):
            ctx.warn(f"Held: {name} steht vor seinem Vorgänger")
    talents = {}
    for name, args in enum(level, "Talent").items():
        picture, per, mastery, color = split(args)
        talents[low(name)] = {"per": float(per), "mastery": float(mastery), "color": int(color, 16) & 0xFFFFFF, "icon": icon(ctx, picture)}
    abilities = {}
    for name, args in enum(ability, "HeroAbility").items():
        seconds, color = split(args)
        abilities[low(name)] = {"rest": int(seconds), "color": int(color, 16) & 0xFFFFFF, "icon": f"textures/kaw/gui/hero/ability/{low(name)}"}
    # Formeln der Wirkungen („+%s %% Angriffstempo“) aus dem Fenster des Baums
    rune = numbers(source(ctx, "rune/RuneForgeMenu.java"))
    everything = {**{f"HeroSkill.{k}": v for k, v in known.items()}, **{f"HeroLevel.{k}": v for k, v in level_numbers.items()},
                  **{f"RuneForgeMenu.{k}": v for k, v in rune.items()}}
    formulas = []
    switch = screen[screen.index("return switch (skill) {"):]
    for name, args in re.findall(r"case ([A-Z_]+) -> Component\.translatable\(key(.*?)\);", switch[:switch.index("default ->")], flags=re.S):
        parts = []
        for part in split(args.lstrip(", ")):
            m = re.fullmatch(r"HeroGui\.(decimal2?)\((.*)\)", part, flags=re.S)
            digits, expression = (0, part) if not m else (2 if m[1] == "decimal2" else 1, m[2])
            expression = re.sub(r"[\w.]*\b(HeroSkill|HeroLevel|RuneForgeMenu)\.([A-Z_]+)", lambda x: str(everything[f"{x[1]}.{x[2]}"]), expression)
            expression = re.sub(r"\s+", " ", expression.replace("rank", "r"))
            if re.sub(r"Math\.(min|max)|\br\b|[-0-9.e+*/(), ]", "", expression):
                ctx.warn(f"Held: Formel von {name} nicht verstanden: {expression}")
                continue
            parts.append(f"[{expression}, {digits}]")
        formulas.append(f"  {low(name)}: r => [{', '.join(parts)}],")
    ctx.write("bp", "scripts/data/tree_order.js", hero_ui.build(ctx, arms, branches, nodes, stats, situations, abilities))
    ctx.report(f"{len(nodes)} Knoten, {sum(n['m'] for n in nodes.values())} Punkte, {len(formulas)} Formeln")
    wanted = ("CURVE", "CURVE_POWER", "LEGEND_LEVEL", "LATE_GROWTH", "LEGACY_MAX_LEVEL", "MAX_LEVEL", "STEP_BASE", "STEEPER", "MASTERY", "GRAND", "GRAND_SHARE", "IMMORTAL_MINUTES",
              "RESET_PER_POINT", "KILL_SHARE", "MAX_KILL", "FOLLOWER_SHARE", "SPAWNER_EXPERIENCE", "NEW_BIOME", "CONQUEST", "FISHING_ZONE", "FISHING_LUCK",
              "FISHING_HASTE_CAP", "ARCHERY_SAVE", "MINING_DOUBLE", "WOOD_EXTRA", "FARM_REPLANT", "MASTERY_TOUGHNESS", "REGEN_PER_ARCANA")
    levels = {k: level_numbers[k] for k in wanted}
    tasks = dict(re.findall(r"case (TASK|GOAL|CHALLENGE) -> (\d+);", level))
    levels["ADVANCEMENT"] = {k.lower(): int(v) for k, v in tasks.items()}
    crystals = numbers(source(ctx, "hero/Crystals.java"))
    pat = numbers(source(ctx, "hero/HeroPat.java"))
    return "".join((
        "// Der Talentbaum, seine Werte und die Heldenstufe – erzeugt von tools/kaw/hero.py aus der Java-Mod, nicht von Hand ändern.\n",
        table("ARMS", arms, "Die acht Wege: Winkel im Baum, Farbe, Bild."),
        table("BRANCHES", branches, "Die Äste und Stämme: Weg, Winkel, Farbe, Bild."),
        table("NODES", nodes, "Alle Knoten: b Ast, d Tiefe, x Spalte, m Punkte, p Vorgänger, n so viele Punkte braucht er dort, l ab Heldenstufe, t altes Talent, "
                              "tier (1 Meisterschaft, 2 Großmeisterschaft, 3 Krone, 4 Kleinod, 5 Legende), stat kleiner Knoten, when Knoten der Lage, i Bild."),
        table("STATS", stats, "Kleine Knoten: so viel bringt ein Punkt."),
        table("SITUATIONS", situations, "Knoten der Lage: so viel mehr Schaden bringt ein Punkt."),
        table("TALENTS", talents, "Die alten Talente: je Punkt, je Punkt der Meisterschaft."),
        table("ABILITIES", abilities, "Die Fähigkeiten: so viele Sekunden ruhen sie."),
        f"/** Was die Knoten je Punkt bringen. */\nexport const PER = {js(known)};\n",
        f"/** Heldenstufe und Heldenerfahrung. */\nexport const LEVEL = {js(levels)};\n",
        f"/** Was die Kronen bringen. */\nexport const CROWN = {js(numbers(source(ctx, 'hero/HeroCrowns.java')))};\n",
        f"/** Was die Kleinode bringen. */\nexport const JEWEL = {js(numbers(source(ctx, 'hero/HeroJewels.java')))};\n",
        f"/** Was die Fähigkeiten bringen. */\nexport const POWER = {js(numbers(source(ctx, 'hero/HeroAbilities.java')))};\n",
        f"/** Herz- und Manakristalle, Streicheln. */\nexport const CRYSTAL = {js(crystals)};\nexport const PAT = {js(pat)};\n",
        "/** Zahlen für „Jetzt: …“ und „Nächster Punkt: …“: [Wert, Nachkommastellen] bei r Punkten. */\nexport const EFFECT = {\n", "\n".join(formulas), "\n};\n",
    ))


# ------------------------------------------------------------------------------------------------------------ Feinde und Erze
#: Wesen von Minecraft, die in der Java-Mod Merkmale haben, die Bedrock nicht über Familien sagt
VANILLA_TRAITS = {
    "I": ["pillager", "vindicator", "evocation_illager", "illusioner", "witch", "ravager"],
    "T": ["cow", "pig", "sheep", "chicken", "rabbit", "goat", "horse", "donkey", "mule", "llama", "trader_llama", "camel", "wolf", "cat", "ocelot", "fox", "panda", "polar_bear",
          "bee", "turtle", "axolotl", "frog", "hoglin", "strider", "mooshroom", "parrot", "sniffer", "armadillo", "skeleton_horse", "zombie_horse", "camel_husk"],
    "A": ["spider", "cave_spider", "bee", "silverfish", "endermite"],
    "W": ["cod", "salmon", "pufferfish", "tropicalfish", "squid", "glow_squid", "dolphin", "guardian", "elder_guardian", "axolotl", "turtle", "tadpole", "nautilus", "zombie_nautilus"],
    "U": ["zombie", "husk", "drowned", "zombie_villager", "zombie_villager_v2", "zombie_pigman", "skeleton", "stray", "bogged", "wither_skeleton", "wither", "phantom", "zoglin",
          "skeleton_horse", "zombie_horse", "parched", "zombie_nautilus"],
    "B": ["ender_dragon", "wither"],
}


def tag(ctx, path: str, seen=()) -> set[str]:
    """Alle Einträge eines Merkmals (Tags) der Java-Mod, „c/tags/entity_type/bosses“ – Verweise auf andere aufgelöst."""
    out = set()
    for base in ctx.bases:
        file = base / "data" / (path + ".json")
        if not file.is_file():
            continue
        for value in json.loads(file.read_text(encoding="utf-8"))["values"]:
            value = value if isinstance(value, str) else value["id"]
            if value.startswith("#"):
                space, name = value[1:].split(":", 1)
                inner = f"{space}/{'/'.join(path.split('/')[1:3])}/{name}"
                if inner not in seen:
                    out |= tag(ctx, inner, (*seen, inner))
            else:
                out.add(value)
    return out


def foes(ctx) -> str:
    renamed = json.loads((BEDROCK / "tools/kaw/vanilla_ids.json").read_text(encoding="utf-8"))
    level, hard = numbers(source(ctx, "hero/HeroLevel.java")), numbers(source(ctx, "rules/Hardness.java"))
    bosses = tag(ctx, "c/tags/entity_type/bosses") | tag(ctx, "neoforge/tags/entity_type/bosses")
    tags = {letter: tag(ctx, f"minecraft/tags/entity_type/{name}") for letter, name in (("U", "undead"), ("A", "arthropod"), ("W", "aquatic"), ("I", "illager"))}
    out = {}
    for java, e in ctx.entities.items():
        chain, faces = e["class"], e.get("interfaces", [])
        health = (e.get("attributes") or {}).get("minecraft:max_health")
        if not health:
            continue
        name = java.split(":")[1]
        flags = ""
        enemy, elemental = "Enemy" in faces, "ElementalBoss" in faces
        boss = elemental or java in bosses
        mini = any("miniboss" in c or c.endswith(".MiniBoss") for c in chain) or "MiniBoss" in faces
        if enemy:
            flags += "E"
        if boss:
            flags += "B"
        if mini:
            flags += "M"
        if any(c.endswith(".dragon.DragonEntity") for c in chain):
            flags += "D"
        if e.get("undead") or java in tags["U"]:
            flags += "U"
        if e.get("arthropod") or java in tags["A"]:
            flags += "A"
        if e.get("aquatic") or java in tags["W"]:
            flags += "W"
        if java in tags["I"]:
            flags += "I"
        if any(c.endswith("entity.animal.Animal") for c in chain):
            flags += "T"
        experience = 0
        if enemy or elemental:
            # wie HeroLevel.killExperience: die Hälfte der Lebenspunkte (mit der Härte der Mod), Bosse doppelt
            total = health * (1 + (hard["BOSS_HEALTH"] if boss or mini else hard["ENEMY_HEALTH"])) if enemy else health
            experience = min(level["MAX_KILL"], round(max(1.0, total * level["KILL_SHARE"]) * (2 if boss else 1)))
        if not flags and not experience:
            continue
        key = renamed.get(name) or java
        if isinstance(key, dict):
            key = key.get("id", java)
        if ":" not in key:
            key = "minecraft:" + key
        out[key] = [flags, experience] if experience else [flags]
    # Der Enderdrache steht nicht unter den Wesen der Java-Mod: 200 Lebenspunkte, mit der Härte der Bosse, und ein Boss zählt doppelt
    out["minecraft:ender_dragon"] = ["E", min(level["MAX_KILL"], round(200 * (1 + hard["BOSS_HEALTH"]) * level["KILL_SHARE"] * 2))]
    for letter, names in VANILLA_TRAITS.items():
        for name in names:
            entry = out.setdefault("minecraft:" + name, [""])
            if letter not in entry[0]:
                entry[0] += letter
    ores = ore_table(ctx, level)
    ctx.report(f"{len(out)} Wesen, {len(ores)} Erze")
    hardness = {k: hard[k] for k in ("ENEMY_HEALTH", "ENEMY_DAMAGE", "BOSS_HEALTH", "BOSS_DAMAGE", "NATURAL_REGENERATION", "RESPAWN_WEAKNESS_TICKS", "DEATH_WEAKNESS_DAMAGE")}
    combat = numbers(source(ctx, "rules/HardCombat.java"))
    hardness.update({k: combat[k] for k in ("FALL_DAMAGE", "ARROW_BREAK")})
    hardness.update({k: v for k, v in numbers(source(ctx, "rules/HardWorld.java")).items() if k in ("POTION_DURATION", "BREEDING", "CROP_GROWTH")})
    hardness["REFERENCE"] = numbers(source(ctx, "rules/WeaponPower.java"))["REFERENCE"]
    return "".join((
        "// Wer Feind, Boss, Drache, untot … ist und wie viel Heldenerfahrung er bringt; Erze; Zahlen der Härte – erzeugt von tools/kaw/hero.py.\n",
        table("FOES", out, "Kennung -> [Merkmale, Heldenerfahrung]. E Feind, B Boss, M Mini-Boss, D zahmer Drache, U untot, A Gliederfüßer, W Wasserwesen, I Illager, T Tier."),
        table("ORES", ores, "Kennung des Erzes -> [Heldenerfahrung, Stufe der Spitzhacke: 0 Holz, 1 Stein, 2 Eisen, 3 Diamant]."),
        f"/** Zahlen der Härte. */\nexport const HARD = {js(hardness)};\n",
    ))


def ore_table(ctx, level) -> dict:
    """Die Erze der Mod (aus ihren Merkmalen) und die von Minecraft, mit den Zahlen aus HeroLevel.oreExperience."""
    rename = {"nether_quartz_ore": "quartz_ore"}
    vanilla = {8: ["diamond_ore", "emerald_ore", "ancient_debris"], 1: ["coal_ore"], 2: ["iron_ore", "copper_ore"],
               3: ["gold_ore", "lapis_ore", "redstone_ore", "nether_gold_ore", "nether_quartz_ore"]}
    tier = {"diamond_ore": 2, "emerald_ore": 2, "ancient_debris": 3, "gold_ore": 2, "redstone_ore": 2, "iron_ore": 1, "copper_ore": 1, "lapis_ore": 1}
    out = {}
    for points, names in vanilla.items():
        for name in names:
            need = tier.get(name, 0)
            out[f"minecraft:{rename.get(name, name)}"] = [points, need]
            if name not in ("ancient_debris", "nether_gold_ore", "nether_quartz_ore"):
                out[f"minecraft:deepslate_{name}"] = [points, need]
            if name == "redstone_ore":
                out["minecraft:lit_redstone_ore"] = out["minecraft:lit_deepslate_redstone_ore"] = [points, need]
    groups = {8: ("draconium",), 5: ("gemstone", "aetherit", "wyvernit", *PRECIOUS), 1: ("carbon", "tin")}
    points = {}
    for value, names in groups.items():
        for name in names:
            for block in tag(ctx, f"c/tags/block/ores/{name}") | tag(ctx, f"{MOD}/tags/block/ores/{name}"):
                points[block] = value
    diamond = tag(ctx, "minecraft/tags/block/needs_diamond_tool")
    iron = tag(ctx, "minecraft/tags/block/needs_iron_tool")
    stone = tag(ctx, "minecraft/tags/block/needs_stone_tool")
    for block in sorted(tag(ctx, "c/tags/block/ores")):
        if block.startswith(MOD):
            out[block] = [points.get(block, 3), 3 if block in diamond else 2 if block in iron else 1 if block in stone else 0]
    return out


# ------------------------------------------------------------------------------------------------------------ Zubehör
def lore(ctx, name: str) -> int:
    """Übernimmt die Beschreibungszeilen eines Gegenstands für unsere Fenster (am Gegenstand selbst stecken sie im Namen); gibt ihre Zahl zurück."""
    n = 0
    while (key := f"lore.{MOD}.{name}.{n + 1}") in ctx.java_lang["de_DE"]:
        ctx.text(key, ctx.java_lang["de_DE"][key], ctx.java_lang["en_US"].get(key, key))
        n += 1
    return n


def accessories(ctx) -> str:
    text, slots, stat = (source(ctx, f"accessory/{n}.java") for n in ("Accessory", "AccessorySlot", "AccessoryStat"))
    places = {}
    for name, args in enum(slots, "AccessorySlot").items():
        key, first, count = split(args)
        places[key.strip('"')] = [int(first), int(count)]
    kinds = {}
    for name, args in enum(stat, "AccessoryStat").items():
        a = split(args)
        kinds[name] = {"key": a[0].strip('"'), "format": a[3].split(".")[1].lower(), "low": a[4] == "true"}
    dungeon = {low(n) for n in re.findall(r"[A-Z_]+", re.search(r"return switch \(this\) \{\s*case (.*?) -> AccessoryOrigin\.DUNGEON", text, flags=re.S)[1])}
    out = {}
    for name, args in enum(text, "Accessory").items():
        a = split(args)
        identifier, slot, rarity = a[0].strip('"'), low(a[1]), low(a[2])
        rest = a[3:]
        origin = world = None
        if rest[0] in ("CRAFTED", "FOUND", "BOSS", "MERCHANT", "RELIC", "DUNGEON"):
            origin, world, rest = rest[0].lower(), rest[1].lower(), rest[2:]
        if origin is None:
            origin = "dungeon" if low(name) in dungeon else "relic" if rarity == "epic" else "crafted"
        values = {kinds[rest[i]]["key"]: float(rest[i + 1]) for i in range(0, len(rest), 2)}
        out[identifier] = {"slot": slot, "rarity": rarity, "origin": origin, **({"world": world} if world else {}), "lore": lore(ctx, identifier), "stats": values}
        if f"{MOD}:{identifier}" not in ctx.items:
            ctx.warn(f"Zubehör ohne Gegenstand: {identifier}")
    for name, (slot, _, _, rarity, values, _) in dazu_kampf.JEWELS.items():                                                       # was es nur in Bedrock gibt
        out[name] = {"slot": slot, "rarity": rarity, "origin": "crafted", "lore": lore(ctx, name), "stats": values}
    kinds |= {name: {"key": name, "format": form, "low": False} for name, (form, *_) in dazu_kampf.STATS.items()}
    worn = numbers(source(ctx, "accessory/WornAccessories.java"))
    spoils = numbers(source(ctx, "dungeon/spoils/SpoilsEvents.java"))
    meteor = numbers(source(ctx, "item/sky/MeteorGear.java"))
    ctx.report(f"{len(out)} Zubehörteile")
    ctx.write("bp", "scripts/data/worn_places.js", worn_ui.build(ctx, places))
    return "".join((
        "// Alles Zubehör – erzeugt von tools/kaw/hero.py aus der Java-Mod, nicht von Hand ändern.\n",
        table("ACCESSORIES", out, "Name -> Platz, Seltenheit, Herkunft (crafted, relic, dungeon, found, boss, merchant), Welt, Zahl der Beschreibungszeilen, Werte."),
        table("GARMENTS", {name: lore(ctx, name) for name in ("hood", "tabard", "cloak", "backpack", "large_backpack")}, "Kleidung und Rucksäcke: Zahl der Beschreibungszeilen."),
        table("SLOTS", places, "Plätze: [erster Platz, wie viele]."),
        table("STAT_KINDS", {v["key"]: {"format": v["format"], **({"low": 1} if v["low"] else {})} for v in kinds.values()}, "Wie ein Wert gezeigt wird; low: weniger ist besser."),
        f"/** Zahlen der Sonderwirkungen. */\nexport const WORN = {js({**worn, **spoils, **meteor})};\n",
    ))


#: Schaden eines Hiebs mit den Waffen und Werkzeugen von Minecraft (Bedrock: ein Punkt der Faust ist dabei; gemessen am Eisenschwert)
TIERS = ("wooden", "golden", "stone", "copper", "iron", "diamond", "netherite")
VANILLA = {"sword": (5, 5, 6, 6, 7, 8, 9), "axe": (4, 4, 5, 5, 6, 7, 8), "pickaxe": (3, 3, 4, 4, 5, 6, 7), "shovel": (2, 2, 3, 3, 4, 5, 6), "hoe": (3, 3, 4, 4, 5, 6, 7)}


def weapons(ctx) -> str:
    """Schaden je Waffe: Bedrock verrät ihn einem Script nicht. Die Waffen der Mod stehen mit ihrem Wert im fertigen Gegenstand (Schritt „items“)."""
    out = {f"minecraft:{tier}_{tool}": damage for tool, row in VANILLA.items() for tier, damage in zip(TIERS, row)}
    out |= {"minecraft:trident": 9, "minecraft:mace": 6}
    for file in sorted((ctx.bp / "items").glob("*.json")):
        item = json.loads(file.read_text(encoding="utf-8"))["minecraft:item"]
        damage = item["components"].get("minecraft:damage")
        if damage is not None:
            out[item["description"]["identifier"]] = (damage["value"] if isinstance(damage, dict) else damage) + 1
    return ("// Erzeugt von tools/kaw/hero.py: Schaden eines Hiebs je Waffe (ohne Verzauberung und Zuschläge); was hier fehlt, schlägt zu wie eine Faust (1).\n"
            + "export const WEAPONS = " + json.dumps(out, separators=(",", ":")) + ";\n")


def looting(ctx) -> str:
    """Was bei den Bossen mit Plünderung öfter fällt. Ihre Beute würfelt ein Script (boss/core/reward.js), und die gebauten Tabellen kennen dafür nur noch eine einfache
    Wahrscheinlichkeit (tools/kaw/bosses.py, `loot`): Der Zuschlag steht allein in Javas Tabellen."""
    out, java = {}, ctx.data("loot_table")
    for file in sorted((ctx.bp / "entities").rglob("*.json")):
        text = file.read_text(encoding="utf-8")
        if '"kaw_boss"' not in text:
            continue
        name = json.loads(text)["minecraft:entity"]["description"]["identifier"].split(":")[1]
        pools = java.get(f"entities/{name}", {}).get("pools", [])
        given = Counter(entry.get("name") for pool in pools for entry in pool["entries"])
        for pool in pools:
            condition = pool.get("condition") or {}
            for c in condition.get("terms", [condition]):
                if c.get("type") == "minecraft:random_chance_with_enchanted_bonus":
                    (entry,), base, more = pool["entries"], c["unenchanted_chance"], c["enchanted_chance"]["per_level_above_first"]
                    if abs(base + more - c["enchanted_chance"]["base"]) > 1e-4:
                        raise ValueError(f"Plünderung bei {name}: wächst nicht gleichmäßig, das kann boss/core/reward.js noch nicht")
                    out.setdefault(name, []).append([entry["name"], round(base, 4) if given[entry["name"]] == 1 else 0, round(more, 4)])
    return ("// Erzeugt von tools/kaw/hero.py: Was bei Bossen mit Plünderung öfter fällt – [Gegenstand, Wahrscheinlichkeit ohne (0: Er kommt auch aus einem anderen Wurf), so viel mehr je Stufe]\n"
            + "export const LUCKY = " + json.dumps(out, separators=(",", ":")) + ";\n")


def run(ctx) -> None:
    ctx.write("bp", "scripts/data/weapons.js", weapons(ctx))
    ctx.write("bp", "scripts/data/looting.js", looting(ctx))
    ctx.write("bp", "scripts/data/hero.js", tree(ctx))
    ctx.write("bp", "scripts/data/foes.js", foes(ctx))
    ctx.write("bp", "scripts/data/accessories.js", accessories(ctx))
    ctx.write("bp", "scripts/data/windows.js", window_ui.build(ctx))
    hero_art.draw(ctx)
    hero_pack.build(ctx)
