"""Alle Gegenstände, die keine Blöcke sind: bp/items, Bild, Name und Beschreibung, Platz im Kreativ-Inventar, dazu die Fische und die Tabellen
für die Scripts (data/gear.js: was Waffen und Rüstungen über das JSON hinaus können).

Nicht hier: Gegenstände, die so heißen wie ihr Block (macht der Block-Umwandler), und Spawn-Eier (macht der Wesen-Umwandler)."""
import json
import re

from PIL import Image

from . import blows, maps, potions, tabs, vanilla
from .attach import STABS
from .blockitems import FOOD
from .common import BEDROCK, MOD
from .fish import RARITIES, VANILLA as VANILLA_FISH, Fish
from .itemmodel import ItemModels
from .itemtext import Texts

FORMAT = "1.26.70"
#: Reiter der Java-Mod -> Kategorie in Bedrock und Name der Gruppen (Schlüssel, Bild, Muster der Klasse oder Kennung, deutsch, englisch)
GROUPS = [
    # Kategorie, Reiter, Schlüssel, Bild, Muster, deutsch, englisch – die erste passende Zeile zählt
    ("equipment", "equipment", "weapons", "draconium_sword", r"tool:sword|spear|bow|crossbow|weapon", "Waffen", "Weapons"),
    ("equipment", "equipment", "tools", "steel_pickaxe", r"tool:\w+", "Werkzeuge", "Tools"),
    ("equipment", "equipment", "armor", "steel_chestplate", r"armor", "Rüstungen und Schwingen", "Armour and Wings"),
    ("equipment", "equipment", "shields", "dragon_shield", r"shield", "Schilde", "Shields"),
    ("equipment", "equipment", "projectiles", "steel_arrow", r"arrow|throwing", "Pfeile und Wurfwaffen", "Arrows and Throwing Weapons"),
    ("equipment", "equipment", "accessories", "strength_ring", r"accessory", "Zubehör", "Accessories"),
    ("equipment", "equipment", "magic", "aetherit_staff", r"magic", "Magie und Runen", "Magic and Runes"),
    ("equipment", "equipment", "equipment", "waystone_compass", r".*", "Ausrüstung", "Equipment"),
    ("equipment", "relics", "relics", "totem_creator", r".*", "Totems und Äpfel", "Totems and Apples"),
    ("items", "resources", "resources", "draconium", r".*", "Rohstoffe", "Resources"),
    ("items", "dragons", "dragons", "fire_dragon_scale", r".*", "Drachen", "Dragons"),
    ("items", "kingdom", "kingdom", "command_baton", r".*", "Königreich und Armee", "Kingdom and Army"),
    ("items", "farming", "farming", "tomato", r".*", "Nahrung", "Food"),
    ("items", "kitchen", "kitchen", "royal_fish_feast", r".*", "Küche", "Kitchen"),
    ("items", "potions", "potions", "potion_star_stride", r".*", "Tränke", "Potions"),
    ("items", "fishing", "fish", "fish_goldfish", r"fish", "Fische", "Fish"),
    ("items", "fishing", "fishing", "dragon_fishing_rod", r".*", "Angeln", "Fishing"),
    ("items", "shadow_world", "shadow_world", "shadow_essence", r".*", "Schattenwelt", "Shadow World"),
    ("items", "the_void", "the_void", "sky_iron_ingot", r".*", "Die Leere", "The Void"),
    ("items", "the_abyss", "the_abyss", "chronit", r".*", "Der Abgrund", "The Abyss"),
    ("items", "the_sea", "the_sea", "pearl", r".*", "Das Meer", "The Sea"),
    ("items", "the_fae_realm", "the_fae_realm", "fae_dust", r".*", "Das Feenreich", "The Fae Realm"),
    ("items", "legends", "legends", "molten_glob", r".*", "Legenden", "Legends"),
    ("items", "creation", "creation", "creator_spark", r".*", "Die Schöpfung", "Creation"),
]
SLOTS = {"head": ("slot.armor.head", "armor_head"), "chest": ("slot.armor.chest", "armor_torso"), "legs": ("slot.armor.legs", "armor_legs"),
         "feet": ("slot.armor.feet", "armor_feet"), "body": ("slot.armor.body", None)}
TOOLS = {"pickaxe", "axe", "shovel", "hoe"}
COMPOST = {"low": 30, "low_medium": 50, "medium": 65, "medium_high": 85, "always_add_one": 100}
FUEL = {"minecraft:cooking/time_coal": 80, "minecraft:cooking/time_blaze_rod": 120, "minecraft:cooking/time_wood_blocks": 15}
#: Klassen der Java-Mod, deren Gegenstände man benutzt: Auf dem Handy zeigt das Spiel dafür einen Knopf. Den bekommt nichts, was man gegen jemanden richtet (Waffen mit einer Kunst, Stäbe, Netz,
#: Basiliskenauge, Kommandostab; ebenso die Wurftränke in potions.py): Was einen Knopf hat, meldet das Spiel seit 26.20 nicht mehr, sobald das Fadenkreuz auf einem Wesen liegt, auch nicht mit Maus
#: und Tasten – im Nahkampf ging also keine Kunst los. (Am Handy tippt man damit in die Luft wie mit einem Schneeball.)
USABLE = re.compile(r"\.(CoinItem|CrystalItem|DragonHornItem|TideHornItem|SoulChimeItem|DragonCompassItem|WaystoneCompassItem|DepthCompassItem|ChronicleItem|ReturnScrollItem"
                    r"|MasterDieItem|StarChartItem|RiddleMapItem|ExpeditionNoteItem|WantedPosterItem|RecipeCardItem|TarotCardItem|ShadowHeartItem|RiftKeyItem|FaeDustItem|BlueprintItem"
                    r"|SurveyorsRodItem|SiegeKitItem|BackpackItem|FishBagItem|AccessoryItem|GarmentItem|QuintainItem|SealShardItem|ParoleItem|RoomKeyItem|VolcanicAshItem|GoalMapItem|OreSeekerItem|BlankBookItem)$")


def kind(name: str, item: dict) -> str:
    """Eine Art für die Gruppen im Kreativ-Inventar und die Auswahl der Bausteine."""
    c, chain = item["components"], " ".join(item["class"])
    if "minecraft:tool" in c:
        rules = " ".join(str(r["blocks"]) for r in c["minecraft:tool"]["rules"])
        for tool in ("pickaxe", "axe", "shovel", "hoe"):
            if f"mineable/{tool}" in rules:
                return f"tool:{tool}"
        return "tool:sword"
    for word, result in (("AccessoryItem", "accessory"), ("FishItem", "fish"), ("ShieldItem", "shield"), ("CrossbowItem", "crossbow"), ("BowItem", "bow"),
                         ("ArrowItem", "arrow"), ("ThrowingWeaponItem", "throwing"), ("magic.", "magic"), ("RuneStoneItem", "magic"), ("FishingRodItem", "rod")):
        if word in chain:
            return result
    if "minecraft:kinetic_weapon" in c:
        return "spear"
    if "minecraft:weapon" in c:
        return "weapon"
    if "minecraft:equippable" in c or name in ("hood", "cloak", "tabard"):
        return "armor"
    return ""


class Items:
    def __init__(self, ctx):
        self.ctx, self.models, self.texts = ctx, ItemModels(ctx), Texts(ctx)
        self.known = known_components()
        self.gear, self.missing = {}, set()
        self.tag_files = {name: [v if isinstance(v, str) else v["id"] for v in tag["values"]] for name, tag in java_tags(ctx).items()}
        self.tags_of = {}
        for tag in self.tag_files:
            if RECIPE_TAGS.search(tag):
                for member in self.members(tag):
                    self.tags_of.setdefault(member, []).append(tag)
        # Was am Schmiedetisch liegen darf und was sich im Kessel färben lässt, sagen die Rezepte
        self.dyed = set()
        for recipe in ctx.data("recipe").values():
            if recipe["type"] == "minecraft:smithing_transform":
                for place, tag in (("template", "transform_templates"), ("base", "transformable_items"), ("addition", "transform_materials")):
                    labels = self.tags_of.setdefault(recipe[place], [])
                    if f"minecraft:{tag}" not in labels:
                        labels.append(f"minecraft:{tag}")
            elif recipe["type"] == "minecraft:crafting_dye":
                self.dyed.add(recipe["target"])

    # ---------------------------------------------------------------- Merkmale (Tags)
    def members(self, tag: str) -> list:
        """Alle Gegenstände eines Java-Merkmals der Mod, Verweise aufgelöst (fremde Merkmale bleiben als „#…“ stehen)."""
        out = {}
        for value in self.tag_files.get(tag, [f"#{tag}"]):
            for found in (self.members(value[1:]) if value.startswith("#") and value[1:] in self.tag_files else [value]):
                out[found] = True
        return list(out)

    def descriptors(self, ref: str) -> list:
        """Ein Zutaten-Verweis von Java („#kingdomsatwar:steel_tool_materials“) als Gegenstände für minecraft:repairable."""
        if not ref.startswith("#"):
            return [vanilla.name(ref)]
        tag = ref[1:]
        if tag in vanilla.TAGS:
            known = vanilla.TAGS[tag]
            return [{"tags": f"q.any_tag('{known}')"}] if isinstance(known, str) else known
        return [d for member in self.members(tag) if member != ref for d in self.descriptors(member)]

    # ---------------------------------------------------------------- Bausteine
    def behavior(self, out: dict, component: str, values: dict) -> None:
        """Ein eigener Baustein – nur wenn ein Script ihn anmeldet (sonst meldet das Spiel bei jedem Start einen Fehler)."""
        if component in self.known:
            out[f"{MOD}:{component}"] = values
        else:
            self.missing.add(component)

    def components(self, name: str, item: dict) -> dict:
        c = {k.split(":")[1]: v for k, v in item["components"].items()}
        art = kind(name, item)
        chain = " ".join(item["class"])
        if name.startswith("totem_"):
            item = totem_lines(name[6:], item)
        out = {"minecraft:display_name": {"value": self.texts.add(name, item)}}
        icon = item.get("picture") or (self.tome() if name == "enchanted_tome" else self.models.icon(item.get("model", name)))
        out["minecraft:icon"] = {"textures": {"default": self.ctx.item_texture(item.get("model", name), icon or "")}}
        stack = c.get("max_stack_size", 64)
        out["minecraft:max_stack_size"] = stack
        if c.get("rarity", "common") != "common":
            out["minecraft:rarity"] = c["rarity"]
        if "is_fire" in str(c.get("damage_resistant")):
            out["minecraft:fire_resistant"] = {"value": True}
        if c.get("enchantment_glint_override"):
            out["minecraft:glint"] = True
        if fuel := c.get("cooking_fuel"):
            out["minecraft:fuel"] = {"duration": FUEL[fuel["burn_time"]]}
        if compost := c.get("compostable"):
            out["minecraft:compostable"] = {"composting_chance": COMPOST[compost["layers"].split("/")[1]]}
        if block := item.get("block"):
            out["minecraft:block_placer"] = {"block": block}
        if f"{MOD}:{name}" in self.dyed:
            out["minecraft:dyeable"] = {}
        self.food(out, c, chain)
        self.durability(out, name, c, art)
        self.combat(out, name, c, art)
        self.worn(out, name, c)
        self.shooting(out, name, art)
        labels = self.labels(name, art, c)
        if labels:
            out["minecraft:tags"] = {"tags": labels}
        if art in ("shield", "arrow") or "TotemItem" in chain or "GoalMapItem" in chain or name == "crab_claw":
            out["minecraft:allow_off_hand"] = True
        if name.startswith("clay_tablet"):
            self.behavior(out, "tablet", {})
        if "MobBucketItem" in chain:
            self.behavior(out, "mob_bucket", {"entity": f"{MOD}:{name.removesuffix('_bucket')}"})
        if any(USABLE.search(k) for k in item["class"]) and "minecraft:food" not in out or name.startswith("clay_tablet"):
            out["minecraft:interact_button"] = True
        return out

    def tome(self) -> str:
        path = "textures/kaw/item/enchanted_tome"
        image = Image.new("RGBA", (16, 16))
        image.putdata([TOME_COLORS[c] for row in TOME.strip("\n").split("\n") for c in row])
        (self.ctx.rp / path).parent.mkdir(parents=True, exist_ok=True)
        image.save(self.ctx.rp / (path + ".png"), optimize=True)
        return path

    def food(self, out, c, chain) -> None:
        eaten = c.get("consumable")
        if eaten is None:
            return
        food = c.get("food", {"nutrition": 0, "saturation": 0, "can_always_eat": True})
        entry = {"nutrition": food["nutrition"], "saturation_modifier": round(food["saturation"] / max(1, food["nutrition"]) / 2, 3)}
        if food.get("can_always_eat"):
            entry["can_always_eat"] = True
        if rest := c.get("use_remainder"):
            entry["using_converts_to"] = rest["id"]
        out["minecraft:food"] = entry
        out["minecraft:use_animation"] = "drink" if eaten.get("animation") == "drink" else "eat"
        out["minecraft:use_modifiers"] = {"use_duration": round(eaten.get("consume_seconds", 1.6), 2), "movement_modifier": 0.35}
        effects = [[e["id"].split(":")[1], e["duration"], e.get("amplifier", 0)] for effect in eaten.get("on_consume_effects", [])
                   for e in effect.get("effects", []) if effect["type"] == "minecraft:apply_effects"]
        values = {"effects": effects} if effects else {}
        if "DishItem" in chain:
            values["dish"] = True
        if values:
            self.behavior(out, "eat", values)

    def durability(self, out, name, c, art) -> None:
        if "max_damage" in c and "unbreakable" not in c:
            worn = "equippable" in c and art != "shield"
            out["minecraft:durability"] = {"max_durability": c["max_damage"], "damage_chance": {"min": 60 if worn else 0, "max": 100}}
        elif name == "backpack":            # der Schmiedetisch nimmt nur an, was sich abnutzen kann (der Balken erscheint nie)
            out["minecraft:durability"] = {"max_durability": 1000}
        if repair := c.get("repairable"):
            items = self.descriptors(repair["items"])
            out["minecraft:repairable"] = {"repair_items": [
                {"items": [f"{MOD}:{name}"], "repair_amount": "context.other->q.remaining_durability + 0.12 * q.max_durability"},
                {"items": items, "repair_amount": "q.max_durability * 0.25"}]}
        if value := c.get("enchantable"):
            slot = {"tool:sword": "sword", "tool:axe": "axe", "tool:pickaxe": "pickaxe", "tool:shovel": "shovel", "tool:hoe": "hoe", "bow": "bow", "crossbow": "crossbow",
                    "spear": "melee_spear", "rod": "fishing_rod", "weapon": "sword", "shield": "shield"}.get(art)
            if art == "armor" and "equippable" in c:
                slot = SLOTS[c["equippable"]["slot"]][1]
            if not slot and "minecraft:durability" in out:
                slot = "flintsteel"             # was sich nur abnutzt (Mystik-Deck), nimmt Haltbarkeit und Reparatur an (Java: enchantable/durability)
            if slot:
                out["minecraft:enchantable"] = {"slot": slot, "value": value["value"]}

    def combat(self, out, name, c, art) -> None:
        values = {m["type"].split(":")[1]: m["amount"] for m in c.get("attribute_modifiers", []) if m.get("slot") in ("mainhand", "hand")}
        if art.startswith("tool:") or art in ("spear", "weapon", "bow", "crossbow", "rod", "shield", "throwing") or "attack_damage" in values:
            out["minecraft:hand_equipped"] = True
        if tool := c.get("tool"):
            out["minecraft:digger"] = digger(tool, art)
            out["minecraft:can_destroy_in_creative"] = art != "tool:sword"
        if "attack_damage" not in values:
            return
        amount, interval = values["attack_damage"], 1 / (4 + values.get("attack_speed", 0))
        stab = "stab" == c.get("attack_animation", {}).get("type")
        # Bedrock kennt kein Ausholen: Schnelle Waffen schlagen dort einen Punkt härter zu als in Java (wie das Schwert von Minecraft), schwere bekommen
        # ihre Pause als Abklingzeit – dafür zählt ihr voller Java-Schaden.
        plain = art in ("tool:pickaxe", "tool:shovel", "tool:hoe") or name in ("steel_axe", "mithril_axe", "nightsteel_axe", "abyssite_axe", "draconium_axe", "bronze_axe", "titanium_axe")
        if name.endswith("_axe") and plain:
            amount, interval = amount - 3, 0.5          # die gewöhnlichen Äxte: wie bei Minecraft einen Punkt unter dem Schwert ihrer Art
        heavy = interval > 0.7 and not plain
        exact = amount + (0 if heavy and art != "spear" or art == "tool:shovel" else 1)
        out["minecraft:damage"] = {"value": max(1, int(exact + 0.5))}
        gear = {}
        if abs(exact - int(exact + 0.5)) > 0.05:
            gear["fix"] = round(exact - int(exact + 0.5), 2)
        if heavy or art == "spear":
            out["minecraft:cooldown"] = {"category": "kaw_spear" if art == "spear" else "kaw_heavy", "duration": round(interval, 2), "type": "attack"}
            out["minecraft:swing_duration"] = {"value": round(interval if art == "spear" else min(interval, 0.6), 2)}
        if stab:          # wie lange der Stoß zu sehen ist (am Schaden ändert es nichts)
            out["minecraft:swing_duration"] = {"value": round(c["attack_animation"]["duration"] / 20, 2)}
        reach = values.get("entity_interaction_range", 0) + 3
        if (span := c.get("attack_range")) or reach > 3:
            span = span or {"max_reach": reach, "max_creative_reach": reach + 2, "hitbox_margin": 0.1}
            # Knapp daneben gilt noch: Mojang gibt seinen eigenen Speeren in Bedrock dafür doppelt so viel wie in Java (0,25 statt 0,125) – was sich bewegt, steht auf dem Server nie genau
            # dort, wo man es sieht. Mit Javas Maß stachen unsere öfter vorbei als ein Holzspeer
            out["minecraft:piercing_weapon"] = {"reach": {"min": span.get("min_reach", 0), "max": span["max_reach"]},
                                                "creative_reach": {"min": span.get("min_creative_reach", 0), "max": span["max_creative_reach"]}, "hitbox_margin": max(0.25, span["hitbox_margin"])}
        if kinetic := c.get("kinetic_weapon"):
            conditions = {}
            for key in ("damage", "knockback", "dismount"):
                rule = kinetic[f"{key}_conditions"]
                conditions[f"{key}_conditions"] = {"max_duration": rule["max_duration_ticks"], **{k: rule[k] for k in ("min_speed", "min_relative_speed") if k in rule}}
            out["minecraft:kinetic_weapon"] = {"delay": kinetic["delay_ticks"], **{k: out["minecraft:piercing_weapon"][k] for k in ("reach", "creative_reach", "hitbox_margin")},
                                               "damage_multiplier": kinetic["damage_multiplier"], **conditions}
            out["minecraft:use_modifiers"] = {"use_duration": 3600, "movement_modifier": 1.0, "emit_vibrations": False, "start_sound": blows.LOWER}
        if kinetic or stab:
            out["minecraft:swing_sounds"] = dict(blows.SPEAR)
        elif noise := blows.of(name):
            out["minecraft:swing_sounds"] = noise
        if "attack_knockback" in values:
            gear["knockback"] = values["attack_knockback"]
        if gear:
            self.gear.setdefault(name, {}).update(gear)

    def worn(self, out, name, c) -> None:
        worn = c.get("equippable")
        if worn is None or worn["slot"] == "offhand":
            return
        slot = worn["slot"]
        values = {}
        for m in c.get("attribute_modifiers", []):
            values[m["type"].split(":")[1]] = round(m["amount"], 3)
        out["minecraft:wearable"] = {"slot": SLOTS[slot][0], "protection": int(values.pop("armor", 0))}
        rest = {k: v for k, v in values.items() if v}
        entry = {"slot": slot, "set": worn.get("asset_id", "").split(":")[-1] or name, "armor": out["minecraft:wearable"]["protection"], **rest}
        if "glider" in c:
            entry["glider"] = True
        # Wie das Anlegen klingt („armor.equip_…“, gear/armor.js); Schildkröte und Schuppen haben in Bedrock keinen eigenen Klang
        if (noise := worn.get("equip_sound", "")).startswith("minecraft:item.armor.equip_"):
            entry["equip"] = noise.rsplit("_", 1)[-1].replace("turtle", "generic")
        self.gear.setdefault(name, {}).update(entry)

    def shooting(self, out, name, art) -> None:
        if art in ("bow", "crossbow"):
            ammunition = [{"item": i, "use_offhand": True, "search_inventory": True, "use_in_creative": i == "minecraft:arrow"}
                          for i in (f"{MOD}:steel_arrow", f"{MOD}:silver_arrow", f"{MOD}:barbed_arrow", f"{MOD}:fire_arrow", "minecraft:arrow")]
            out["minecraft:shooter"] = {"ammunition": ammunition, "max_draw_duration": 1.0 if art == "bow" else 1.25, "scale_power_by_draw_duration": art == "bow",
                                        "charge_on_draw": art == "crossbow"}
            out["minecraft:use_modifiers"] = {"use_duration": 3600, "movement_modifier": 0.2}
            out["minecraft:use_animation"] = art
        if art == "rod":
            # Er hält sie fest, solange er die Taste hält, ohne langsamer zu werden: Nur so erfährt der Drill auf den Tick genau, wann er loslässt (scripts/craft/keys.js)
            out["minecraft:use_modifiers"] = {"use_duration": 3600, "movement_modifier": 1.0, "emit_vibrations": False}
        if projectile := PROJECTILES.get(name):
            entity, throw = projectile
            out["minecraft:projectile"] = {"projectile_entity": f"{MOD}:{entity}"}
            if throw:
                cooldown, draw = throw
                out["minecraft:throwable"] = {"do_swing_animation": draw is None} if draw is None else {
                    "scale_power_by_draw_duration": True, "min_draw_duration": draw[0], "max_draw_duration": draw[1]}
                if draw:
                    out["minecraft:use_animation"] = "spear"
                    out["minecraft:use_modifiers"] = {"use_duration": 3600, "movement_modifier": 0.35}
                if cooldown:
                    out["minecraft:cooldown"] = {"category": f"kaw_{name}", "duration": cooldown, "type": "use"}

    def labels(self, name, art, c) -> list:
        """Die Merkmale (minecraft:tags): die von Bedrock für Werkzeug und Rüstung, dazu die der Mod, die Rezepte brauchen."""
        found = []
        if name in STABS:
            found.append("minecraft:is_spear")          # Arm heben und zustoßen (attach.py)
        if art.startswith("tool:"):
            found.append("minecraft:is_" + art[5:])
            rules = str(c["tool"]["rules"])
            tier = next((t for t in ("stone", "iron", "diamond", "netherite") if f"incorrect_for_{t}_tool" in rules), None)
            found += ["minecraft:is_tool"] + ([f"minecraft:{tier}_tier"] if tier else [])
        elif art == "spear":
            found.append("minecraft:is_spear")
        elif art == "arrow":
            found.append("minecraft:arrow")
        elif "equippable" in c and art == "armor" and c["equippable"]["slot"] in ("head", "chest", "legs", "feet"):
            found.append("minecraft:is_armor")
            if "trimmed_armor" in str(self.models.definition(name)):          # nimmt am Schmiedetisch Besatz an
                found.append("minecraft:trimmable_armors")
        if "food" in c:
            found.append("minecraft:is_food")
        for tag in self.tags_of.get(f"{MOD}:{name}", []):
            found.append(tag if tag.startswith((MOD, "minecraft:")) else f"{MOD}:{tag.split(':')[1]}")
        return found


#: Merkmale der Java-Mod, die Rezepte und Scripts brauchen
RECIPE_TAGS = re.compile(r"^kingdomsatwar:(?!repairs_|.*_tool_materials|unfit_food|fish$)|^c:(drinks|crops|foods)|^minecraft:coals$")
#: Gegenstand -> (Geschoss, (Abklingzeit in s, Ausholen von–bis in s) oder None, wenn nur ein Bogen es verschießt)
PROJECTILES = {
    "steel_arrow": ("steel_arrow_shot", None), "silver_arrow": ("silver_arrow_shot", None), "barbed_arrow": ("barbed_arrow_shot", None), "fire_arrow": ("fire_arrow_shot", None),
    "throwing_knife": ("thrown_knife", (0.4, None)), "throwing_axe": ("thrown_axe", (1.1, None)), "javelin": ("thrown_javelin", (0.3, (0.5, 1.0))),
    "frost_spear": ("thrown_frost_spear", (None, (0.5, 1.0))),
    "bola": ("thrown_bola", (1.0, None)), "ice_chunk": ("ice_chunk", (0.4, None)), "gladiator_net": ("gladiator_net", (1.5, None)),
}


def digger(tool: dict, art: str) -> dict:
    """Abbautempo: ganze Zahlen; was für das Werkzeug zu hart ist, baut es wie die bloße Hand ab (und bekommt nichts)."""
    if art == "tool:sword":
        return {"use_efficiency": False, "destroy_speeds": [{"block": "minecraft:web", "speed": 15}, {"block": "minecraft:bamboo", "speed": 30},
                                                            {"block": {"tags": "q.any_tag('minecraft:is_sword_item_destructible')"}, "speed": 2}]}
    kind_ = art[5:]
    rules = str(tool["rules"])
    speed = next(r["speed"] for r in tool["rules"] if "mineable" in str(r["blocks"]))
    query = f"q.any_tag('minecraft:is_{kind_}_item_destructible')"
    if "incorrect_for_stone_tool" in rules:
        query += " && !q.any_tag('minecraft:iron_tier_destructible', 'minecraft:diamond_tier_destructible', 'minecraft:netherite_tier_destructible')"
    elif "incorrect_for_iron_tool" in rules:
        query += " && !q.any_tag('minecraft:diamond_tier_destructible', 'minecraft:netherite_tier_destructible')"
    elif "incorrect_for_diamond_tool" in rules:
        query += " && !q.any_tag('minecraft:netherite_tier_destructible')"
    return {"use_efficiency": True, "destroy_speeds": [{"block": {"tags": query}, "speed": int(speed + 0.5)}]}


#: Was ein Totem in der zweiten Hand an den Werten seines Trägers ändert. Java schreibt das selbst an den Gegenstand, Bedrock nicht (items/relics.js)
TOTEMS = {"storm": ("+15 % Lauftempo, +10 % Nahkampfschaden", "+15% speed, +10% melee damage"), "stone": ("+3 Rüstung, +2 Härte, 40 % weniger Rückstoß",
          "+3 armor, +2 toughness, 40% less knockback"), "frost": ("+2 Rüstung", "+2 armor"), "tide": ("Du schwimmst schneller", "You swim faster"),
          "void": ("Kein Fallschaden", "No fall damage"), "creator": ("+5 Herzen", "+5 hearts")}


def totem_lines(name: str, item: dict) -> dict:
    """Ergänzt die Beschreibung eines Totems um seine Werte, vor dem, was beim Tod geschieht."""
    tooltip = list(item.get("tooltip", []))
    at = next((i for i, part in enumerate(tooltip) if isinstance(part, dict) and part.get("translate") == f"totem.{MOD}.death"), None)
    if name not in TOTEMS or at is None:
        return item
    head = [] if any(isinstance(p, dict) and p.get("translate") == f"totem.{MOD}.offhand" for p in tooltip) else [{**tooltip[at], "translate": f"totem.{MOD}.offhand"}]
    tooltip[at:at] = [*head, {"color": "gray", "own": TOTEMS[name]}]
    return {**item, "tooltip": tooltip}


def java_tags(ctx) -> dict:
    """Alle Gegenstands-Merkmale, die die Java-Mod füllt (eigene, „c:“ und „minecraft:“)."""
    found = {}
    for base in ctx.bases[1:]:
        for folder in sorted((base / "data").iterdir()):
            for file in sorted((folder / "tags/item").rglob("*.json")):
                tag = json.loads(file.read_text(encoding="utf-8"))
                old = found.setdefault(f"{folder.name}:{file.relative_to(folder / 'tags/item').with_suffix('').as_posix()}", {"values": []})
                old.update({**tag, "values": old["values"] + [v for v in tag["values"] if v not in old["values"]]})
    return found


def known_components() -> set:
    """Welche Bausteine für Gegenstände die Scripts anmelden (core/components.js: item("kingdomsatwar:…", …))."""
    found = set()
    for file in (BEDROCK / "bp/scripts").rglob("*.js"):
        found |= set(re.findall(r'\bitem\(\s*"kingdomsatwar:(\w+)"', file.read_text(encoding="utf-8")))
    return found


#: Ein verschlossenes Buch mit goldener Schließe (selbst gezeichnet)
TOME = """
................
...#########....
..#vvvvvvvvv#...
..#vVVVVVVVv#...
..#vVyyyyyVv#...
..#vVyVwVyVvgg..
..#vVywWwyVvgG#.
..#vVywwwyVvgG#.
..#vVybwwyVvgg#.
..#vVyVbVyVv#p#.
..#vVyyyyyVv#p#.
..#vVVVVVVVv#p#.
..#vvvvvvvvv#p#.
...##########p#.
....ppppppppp#..
.....########..."""
TOME_COLORS = {".": (0, 0, 0, 0), "#": (30, 16, 44, 255), "v": (74, 34, 108, 255), "V": (102, 52, 146, 255), "y": (214, 166, 64, 255), "g": (190, 140, 48, 255),
               "G": (250, 214, 116, 255), "b": (84, 150, 226, 255), "w": (150, 220, 255, 255), "W": (240, 252, 255, 255), "p": (226, 214, 184, 255)}


def extras(ctx) -> dict:
    """Gegenstände, die in Java nur durch Angaben am Stapel entstehen: die sechs Tontafeln, das Buch mit einer Verzauberung der Mod, die Karten (maps.py).
    Name -> (Beschreibung wie im Export, Gegenstand, hinter dem er im Kreativ-Inventar steht)"""
    found = {}
    tablet = ctx.items[f"{MOD}:clay_tablet"]
    for n in range(1, 7):
        lines = [k for k in (f"lore.{MOD}.clay_tablet.{n}.{i}" for i in range(1, 9)) if ctx.name(k)]
        found[f"clay_tablet_{n}"] = ({**tablet, "name": f"item.{MOD}.clay_tablet.{n}", "model": "clay_tablet", "tooltip": [
            {"translate": f"lore.{MOD}.clay_tablet.number", "with": [n, 6], "color": "gray"}, *({"translate": k, "color": "#D2BE96"} for k in lines)]}, "clay_tablet")
    found["enchanted_tome"] = ({"class": ["kaw.magic.EnchantedTome"], "name": "", "names": ("Verzaubertes Buch", "Enchanted Book"), "tooltip": [], "components": {
        "minecraft:max_stack_size": 1, "minecraft:rarity": "rare", "minecraft:enchantment_glint_override": True}}, "aetherit_staff")
    return found | maps.items(ctx)


def mine(ctx) -> list:
    """Die Gegenstände dieses Umwandlers (Kennung ohne Namensraum)."""
    return [full.split(":")[1] for full, item in ctx.items.items()
            if item.get("block") != full and not any("SpawnEggItem" in c or "FishItem" in c for c in item["class"])]


def write(ctx, name: str, components: dict, category: str | None) -> None:
    description = {"identifier": f"{MOD}:{name}"}
    if category:                    # dieselbe wie im Katalog, sonst meldet das Spiel jeden Gegenstand einzeln
        description["menu_category"] = {"category": category}
    ctx.write("bp", f"items/{name}.json", {"format_version": FORMAT, "minecraft:item": {"description": description, "components": components}})


def fishes(ctx, items: Items, fish: Fish, places: dict) -> None:
    """Die Gegenstände der Fische."""
    for full, group in fish.groups.items():
        name = full.split(":")[1]
        de, en = fish.names(group)
        ctx.text(f"item.{full}", de, en)
        texture = ctx.item_texture(name, ctx.copy_texture(f"item/fish/{group['picture']}", f"item/fish/{group['picture']}"))
        first = group["species"][0]
        level = RARITIES.index(first.rarity) if not first.biome else 0
        components = {
            "minecraft:display_name": {"value": f"item.{full}"}, "minecraft:icon": {"textures": {"default": texture}}, "minecraft:max_stack_size": 64,
            "minecraft:food": {"nutrition": first.nutrition if not first.biome else 2, "saturation_modifier": first.saturation, "can_always_eat": True},
            "minecraft:use_animation": "eat", "minecraft:use_modifiers": {"use_duration": 1.6, "movement_modifier": 0.35},
            "minecraft:tags": {"tags": ["minecraft:is_food", "minecraft:is_fish", f"{MOD}:fish"]},
        }
        if group["legendary"]:
            components["minecraft:rarity"], components["minecraft:glint"] = "epic", True
        elif level:
            components["minecraft:rarity"] = ["common", "uncommon", "rare", "epic"][level]
        # was in Lava lebt, verbrennt nicht – auch wenn die Gestalt es mit Wasserfischen teilt (FishSpecies.ofLava; die von Hand benannten sagen es mit ihrem Lebensraum)
        if any("L" in s.media or any(h.startswith("LAVA") for h in s.habitats) for s in group["species"]):
            components["minecraft:fire_resistant"] = {"value": True}
        items.behavior(components, "fish", {})
        write(ctx, name, components, places.get(name))
    for s in fish.species:
        ctx.text(f"fish.{MOD}.{s.id}", s.de, s.en)
    ctx.write("bp", "scripts/fishing/species.js", fish.script())
    ctx.write("bp", "scripts/data/fish_names.js", fish.titles())


def catalog(ctx, kinds: dict, fish: Fish, brews: list, after: dict) -> dict:
    """Die Gruppen im Kreativ-Inventar (und im Rezeptbuch) nach den Reitern der Java-Mod. Gibt je Gegenstand seine Kategorie zurück."""
    groups = {row[2]: [] for row in GROUPS}
    placed = {}
    for tab, names in [*tabs.read(ctx).items(), ("potions", brews)]:
        names = [n for name in names for n in (name, *after.get(name, []))]
        if tab == "fishing":
            names = [n for n in names if n in kinds] + [full.split(":")[1] for full in fish.groups]
        for name in names:
            if name in placed or name not in kinds and name not in FOOD and tab not in ("fishing", "potions"):
                continue
            row = next((r for r in GROUPS if r[1] == tab and re.fullmatch(r[4], kinds.get(name, "fish"))), None)
            if row:
                groups[row[2]].append(f"{MOD}:{name}")
                placed[name] = row[0]
    for category in ("equipment", "items"):
        entries = []
        for cat, _, key, icon, _, de, en in GROUPS:
            if cat == category and groups[key]:
                ctx.text(f"{MOD}:group.{key}", f"Kingdoms at War: {de}", f"Kingdoms at War: {en}")
                entries.append({"group_identifier": {"icon": f"{MOD}:{icon}", "name": f"{MOD}:group.{key}"}, "items": groups[key]})
        ctx.catalog.append({"category_name": category, "groups": entries})
    ctx.report(f"{len(placed)} in {sum(1 for g in groups.values() if g)} Gruppen")
    return placed


def run(ctx) -> None:
    items, fish, more = Items(ctx), Fish(ctx), extras(ctx)
    source = {name: ctx.items[f"{MOD}:{name}"] for name in mine(ctx)} | {name: item for name, (item, _) in more.items()}
    kinds = {name: kind(name, item) for name, item in source.items()}
    after = {}
    for name, (_, place) in more.items():
        after.setdefault(place, []).append(name)
    brews = [f"{shape}_{brew[0]}" for shape in (*potions.SHAPES, "tipped_arrow") for brew in potions.kinds()]
    places = catalog(ctx, kinds, fish, brews, after)
    for name, item in source.items():
        write(ctx, name, items.components(name, item), places.get(name))
    fishes(ctx, items, fish, places)

    def brew(name, components, behavior, values):
        if behavior:
            items.behavior(components, behavior, values)
        write(ctx, name, components, places[name])

    potions.run(ctx, brew)
    blows.run(ctx)
    ctx.write("bp", "scripts/data/gear.js", "// Was Waffen und Rüstungen über ihr JSON hinaus können – erzeugt von tools/kaw/items.py, nicht von Hand ändern.\n"
              "export const GEAR = " + json.dumps(items.gear, ensure_ascii=False, separators=(",", ":")).replace('},"', '},\n"') + ";\n")
    ctx.report(f"{len(source)} Gegenstände, {len(fish.groups)} Fische für {len(fish.species)} Arten")
    if items.missing:
        ctx.warn("Bausteine ohne Script: " + ", ".join(sorted(items.missing)))
