"""Alle Beutetabellen der Java-Mod für Bedrock: bp/loot_tables/{blocks,entities,chests,archaeology,gameplay,riddle}/….json (Namen wie in Java).

Was Bedrock nicht kann, steht hier schon ausgerechnet darin:
- Karge Truhen und Monster (loot/Lean…LootModifier): Ein Teil jedes Gewichts fällt auf „nichts“, die Stapel schrumpfen.
- Rezeptkarten und Funde der Welten (…LootModifier) als eigene Griffe in jede Truhe, Münzen als Griff bei jedem Monster.
- Dungeontruhen: je Art und Ebene eine eigene Tabelle, chests/site/dungeon_room/<art>_<ebene>.json (Ebene 0 ist die oberste). Sie sind noch nicht
  ausgedünnt: Wie karg eine Truhe dort ist, hängt auch an Manuels Stufe und am Glück – das rechnet bp/scripts/dungeon/loot.js wie Java beim Öffnen.
- Blockzustände (reif, doppelt, untere Hälfte): je Zustand eine eigene Tabelle, blocks/<name>.<zustand>.<wert>.json – welche, sagt block_tables().
- Glück (Verzauberung), Behutsamkeit, Schere und das richtige Werkzeug als match_tool.
Was erst am Gegenstand geschieht (Flüche, eigene Verzauberungen, Rezeptkarten), hinterlässt einen unsichtbaren Stempel, den
bp/scripts/items/stamps.js einlöst, sobald ein Spieler das Stück nimmt."""
import itertools
import json
import math
import re
from collections import Counter

from . import vanilla
from .common import MOD, ROOT
from .maps import KINDS

JAVA = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar"
#: Truhen von Minecraft, die in Bedrock anders heißen
CHESTS = {"shipwreck_supply": "shipwrecksupply", "shipwreck_treasure": "shipwrecktreasure", "shipwreck_map": "shipwreck", "buried_treasure": "buriedtreasure"}
#: So viel (Anteil) bleibt von einer Truhe von Minecraft, auf die eine eigene verweist (sie selbst lässt sich nicht ausdünnen)
VANILLA_SHARE = 0.6
POTIONS = {"night_vision": "nightvision", "long_night_vision": "long_nightvision"}
#: Schätze, die sich niemand nebenbei holt, werden nicht ausgedünnt (LeanLootModifier.EARNED)
EARNED = {"chests/site/mirror_treasure", "chests/site/dungeon_vault", "chests/site/dungeon_locked", "chests/site/expedition_last"}
VALUABLE = re.compile(r"minecraft:(diamond|emerald|gold_ingot|gold_block|filled_map|netherite_\w+|enchanted_book|(enchanted_)?golden_apple|experience_bottle|(diamond|emerald)_block"
                      r"|\w+_(sword|pickaxe|axe|shovel|hoe|helmet|chestplate|leggings|boots|spear)|bow|crossbow|shield|trident|mace|elytra|fishing_rod|flint_and_steel|shears|brush"
                      r"|music_disc_\w+|\w+_(template|skull|head|pattern|sherd)|totem_of_undying|heart_of_the_sea|nautilus_shell|echo_shard|recovery_compass|goat_horn|name_tag|beacon|conduit"
                      r"|dragon_breath|end_crystal|nether_star|ominous_\w+|trial_key|disc_fragment_5|carrot_on_a_stick|warped_fungus_on_a_stick)$")
#: Die füllt das Script und dünnt sie dabei selbst aus (scripts/dungeon/loot.js)
SCRIPTED = "chests/site/dungeon_"
NEEDED = {"minecraft:heart_of_the_sea", "minecraft:netherite_upgrade_smithing_template", "minecraft:trial_key", "minecraft:ominous_trial_key", "minecraft:buried_treasure_map",
          *(f"{MOD}:{n}" for n in ("dragon_compass", "abyssite_upgrade_smithing_template", "heart_crystal", "mana_crystal", "riddle_map"))}
#: Stempel der Bücher mit den Verzauberungen der Dungeons (DungeonEnchantments.ALL)
DEPTH_BOOKS = ("ench:dungeon_common", "ench:grave_rest")
#: Was Monster immer behalten (LeanDropsLootModifier.spared)
SPARED = {f"minecraft:{n}" for n in ("blaze_rod", "ender_pearl", "ghast_tear", "shulker_shell", "wither_skeleton_skull", "nether_star", "totem_of_undying", "breeze_rod", "echo_shard")}
THEMES = ("crypt", "forge", "ice", "sunken", "tomb", "nest", "fungal", "clockwork")
FLOORS = 7
#: Zu welcher Welt eine Truhe gehört (sonst: Oberwelt); die Bauwerke der Welten stehen in SiteKind.java
WORLDS = {"void_ruin": "void", "star_web": "void", "fae_ruin": "fae", "moonstone_quarry": "fae", "moon_temple": "fae", "witch_grotto": "urmeer", "soul_pen": "abyss", "clock_tower": "abyss",
          "crystal_mine": "abyss", "lighthouse": "urmeer", "kraken_maw": "urmeer", "sea_village": "urmeer", "sunken_atoll": "urmeer", "shadow_citadel": "shadow", "umbrer": "shadow",
          "old_world_ruin": "abyss", "deep_dungeon": None, "dungeon": None, "mirror": None, "starwatch": "end", "phase_sanctuary": "end", "ash_forge": "nether", "flame_sanctuary": "nether"}
#: Küche einer Welt (die Leere hat keine eigene)
KITCHENS = {"urmeer": "sea", "void": "any"}
FORTUNE = 3


def stamp(text: str) -> str:
    """Ein unsichtbarer Text: jede Hexziffer als Farbzeichen (bp/scripts/items/stamps.js liest ihn wieder)."""
    return "".join("§" + digit for digit in ("kaw:" + text).encode().hex())


def number(value, scale=1.0, low=None):
    """Eine Anzahl von Java (fest oder gleichverteilt) als ganze Zahl oder {min, max}."""
    if isinstance(value, dict):
        lo, hi = value.get("min", 0), value.get("max", value.get("n", 1))
    else:
        lo = hi = value
    if scale != 1.0:
        lo, hi = (max(1, math.floor(v * scale + 0.5)) if v > 1 else v for v in (lo, hi))
    lo, hi = int(math.floor(lo + 0.5)), int(math.floor(hi + 0.5))
    if low is not None:
        lo, hi = max(low, lo), max(low, hi)
    return lo if lo == hi else {"min": lo, "max": hi}


def tool(enchantment: str, low=1, high=None) -> dict:
    levels = {"range_min": low} | ({"range_max": high} if high else {})
    return {"condition": "match_tool", "enchantments": [{"enchantment": enchantment, "levels": levels}]}


SILK, SHEARS = tool("silk_touch"), {"condition": "match_tool", "item": "minecraft:shears"}
BURNING = {"condition": "entity_properties", "entity": "this", "properties": {"on_fire": True}}


def no(condition: dict) -> dict:
    """Das Gegenteil einer Bedingung."""
    if condition.get("operator"):
        return {k: v for k, v in condition.items() if k != "operator"}
    if condition["condition"] == "random_chance":
        return {"condition": "random_chance", "chance": round(1 - condition["chance"], 6)}
    return condition | {"operator": "!="}


class Table:
    """Eine Java-Tabelle unter festen Umständen (Blockzustand, Ebene und Art des Dungeons)."""

    def __init__(self, loot, name: str, java: dict, state=None, floor=0, theme=None):
        self.loot, self.ctx, self.name, self.java = loot, loot.ctx, name, java
        self.state, self.floor, self.theme = state or {}, floor, theme
        self.decay = any(m["type"].endswith("explosion_decay") for m in self.modifiers(java))
        self.chest = name.startswith("chests/")
        self.fields = {}
        self.scripted = name.startswith(SCRIPTED)
        if self.chest and name not in EARNED and not self.scripted:
            self.lean = tuple(loot.lean[k] for k in ("drop", "drop_valuable", "keep"))
        elif name.startswith("entities/") and f"{MOD}:{name.split('/')[1]}" in loot.monsters:
            self.lean = (0.35, 0.0, 1.0)
        else:
            self.lean = None

    @staticmethod
    def modifiers(node: dict) -> list:
        found = node.get("modifier", [])
        return [m for m in (found if isinstance(found, list) else [found]) if isinstance(m, dict)]

    # ---------------------------------------------------------------- Bedingungen
    def cases(self, java) -> list:
        """Eine Bedingung als Liste von Fällen, die einander ausschließen (jeder eine Liste von Bedrock-Bedingungen); leer: trifft nie zu."""
        if java is None:
            return [[]]
        if isinstance(java, list):
            return self.cases({"type": "minecraft:all_of", "terms": java})
        if isinstance(java, str):
            return {"minecraft:tool/can_silk_touch": [[SILK]], "minecraft:tool/can_shear": [[SHEARS]]}[java]
        kind = java["type"].split(":")[1]
        if kind == "all_of":
            found = [[]]
            for term in java["terms"]:
                found = [a + b for a in found for b in self.cases(term)]
            return found
        if kind == "any_of":
            found, before = [], [[]]
            for term in java["terms"]:
                found += [a + b for a in before for b in self.cases(term)]
                before = [a + b for a in before for b in self.cases({"type": "minecraft:inverted", "term": term})]
            return found
        if kind == "inverted":
            term = java["term"]
            if isinstance(term, dict) and term["type"].endswith(("any_of", "all_of")):
                other = "all_of" if term["type"].endswith("any_of") else "any_of"
                return self.cases({"type": f"minecraft:{other}", "terms": [{"type": "minecraft:inverted", "term": t} for t in term["terms"]]})
            if isinstance(term, dict) and term["type"].endswith("inverted"):
                return self.cases(term["term"])
            if isinstance(term, dict) and term["type"].endswith("table_bonus"):
                return self.cases(term | {"chances": [1 - c for c in term["chances"]]})
            found = self.cases(term)
            if not found:
                return [[]]
            assert len(found) == 1 and len(found[0]) <= 1, f"{self.name}: Umkehrung von {term}"
            return [[no(found[0][0])]] if found[0] else []
        if kind == "random_chance":
            return [[{"condition": "random_chance", "chance": round(java["chance"], 6)}]]
        if kind == "survives_explosion":
            self.decay = True
            return [[]]
        if kind == "killed_by_player":
            return [[{"condition": "killed_by_player"}]]
        if kind == "random_chance_with_enchanted_bonus":
            return [[{"condition": "random_chance_with_looting", "chance": round(java["unenchanted_chance"], 4),
                      "looting_multiplier": round(java["enchanted_chance"]["per_level_above_first"], 4)}]]
        if kind == "match_block":
            for key, value in java.get("state", {}).items():
                self.fields.setdefault(key, set()).add(value)
            return [[]] if all(self.state.get(k) == v for k, v in java.get("state", {}).items()) else []
        if kind == "dungeon_depth":
            return [[]] if self.floor >= java.get("min_floor", 0) and java.get("theme", self.theme) == self.theme else []
        if kind == "table_bonus":
            found = []
            for level in range(FORTUNE + 1):
                chance = java["chances"][min(level, len(java["chances"]) - 1)]
                if chance > 0:
                    found.append([tool("fortune", level, level if level < FORTUNE else None) if level else no(tool("fortune"))]
                                 + ([] if chance >= 1 else [{"condition": "random_chance", "chance": round(chance, 5)}]))
            return found
        if kind == "entity_properties":
            if java["entity"] == "this" and "is_on_fire" in str(java["predicate"]):
                return [[BURNING]]
            if "killed" in str(java["predicate"]):          # der erste Sieg: eigene Tabelle (first_kills)
                return []
            return []
        raise KeyError(f"{self.name}: Bedingung {kind}")

    # ---------------------------------------------------------------- Einträge
    def item(self, java: dict, extra: list) -> list:
        """Ein Gegenstand als Einträge (mehrere, wenn die Verzauberung Glück die Anzahl ändert): [(Eintrag, Gewichtsanteil, Zusatzbedingungen)]."""
        name, functions, stamps = vanilla.name(java["name"]), [], []
        count, bonus, enchanted = 1, None, False
        if java["name"] == "minecraft:buried_treasure_map":
            name = "minecraft:map"
        for m in extra + self.modifiers(java):
            kind = m["type"].split(":")[1]
            if "condition" in m and kind != "furnace_smelt" and not self.cases(m["condition"]):
                continue
            if kind == "set_count":
                count = m["count"]
            elif kind == "enchanted_count_increase":
                functions.append({"function": "looting_enchant", "count": number(m["count"])})
            elif kind == "set_damage":
                functions.append({"function": "set_damage", "damage": {k: round(m["damage"][k], 3) for k in ("min", "max")}})
            elif kind == "enchant_with_levels":
                functions.append({"function": "enchant_with_levels", "levels": number(m["levels"]), "treasure": True})
                enchanted = True
            elif kind == "enchant_randomly":
                enchanted = True
                group = m["options"].lstrip("#").split(":")[1]
                if m["options"] == "#minecraft:on_random_loot":
                    functions.append({"function": "enchant_randomly", "treasure": True})
                else:
                    name = f"{MOD}:enchanted_tome"
                    stamps.append("ench:" + group.split("/")[-1])
            elif kind == "curse":
                stamps.append("curse")
            elif kind == "set_potion":
                potion = m["id"].split(":")[1]
                functions.append({"function": "set_potion", "id": POTIONS.get(potion, potion)})
            elif kind == "set_name":
                if match := re.search(r"clay_tablet\.(\d)", str(m["name"])):
                    name = f"{MOD}:clay_tablet_{match[1]}"
                elif match := re.search(r"item\.kingdomsatwar\.(pirate_treasure_map|tide_chart)", str(m["name"])):
                    name = f"{MOD}:{match[1]}"          # sucht sich ihr Ziel, sobald sie jemand in die Hand nimmt (scripts/finds/maps.js)
            elif kind == "exploration_map":
                if not name.startswith(MOD):
                    functions.append({"function": "exploration_map", "destination": "buriedtreasure"})
            elif kind == "furnace_smelt":
                functions.append({"function": "furnace_smelt", "conditions": [BURNING]})
            elif kind == "apply_bonus":
                bonus = m
            elif kind == "explosion_decay":
                self.decay = True
            elif kind not in ("set_lore", "filtered", "limit_count", "copy_state", "copy_components", "set_components"):
                raise KeyError(f"{self.name}: Funktion {kind}")
        if stamps:
            functions.append({"function": "set_lore", "lore": [stamp(";".join(stamps))]})
        if name not in self.loot.known and name.startswith(MOD):
            self.ctx.warn(f"Beute {self.name}: {name} gibt es nicht")
        share, scale = 1.0, 1.0
        # (was man für den Fortgang braucht, und die Schätze der Dungeons samt den Büchern der Tiefe: LeanLootModifier.needed)
        needed = java["name"] in self.loot.needed or name in self.loot.needed or any(s.startswith(DEPTH_BOOKS) for s in stamps)
        precious = enchanted or bool(VALUABLE.match(java["name"])) or name in self.loot.precious
        if self.scripted and (needed or precious):
            self.loot.kinds["NEEDED" if needed else "PRECIOUS"].add("minecraft:enchanted_book" if name == "minecraft:book" else name)
        if self.lean:
            drop, drop_valuable, keep = self.lean
            if self.chest:
                share = 1.0 if needed else 1 - (drop_valuable if precious else drop)
                scale = 1.0 if share == 1.0 else keep
            elif name not in self.loot.spared and not enchanted:
                share = 1 - drop

        def entry(amount, part, conditions):
            found = {"type": "item", "name": name}
            own = ([{"function": "set_count", "count": amount}] if amount != 1 else []) + functions
            if self.decay and self.name.startswith("blocks/"):
                own = own + [{"function": "explosion_decay"}]
            if own:
                found["functions"] = own
            return found, share * part, conditions

        if bonus is None:
            return [entry(number(count, scale), 1.0, [])]
        # Glück am Werkzeug: für jede Stufe eigene Einträge
        found = []
        for level in range(FORTUNE + 1):
            conditions = [no(tool("fortune"))] if level == 0 else [tool("fortune", level, level if level < FORTUNE else None)]
            formula = bonus["formula"].split(":")[1]
            if formula == "ore_drops":
                parts = Counter()
                for roll in range(level + 2):
                    parts[max(0, roll - 1) + 1] += 1 / (level + 2)
                found += [entry(number({"min": (count["min"] if isinstance(count, dict) else count) * k, "max": (count["max"] if isinstance(count, dict) else count) * k}), p, conditions)
                          for k, p in parts.items()]
            elif formula == "uniform_bonus_count":
                most = bonus["parameters"]["bonusMultiplier"] * level
                low, high = (count["min"], count["max"]) if isinstance(count, dict) else (count, count)
                found.append(entry(number({"min": low, "max": high + most}), 1.0, conditions))
            else:
                n, p = level + bonus["parameters"]["extra"], bonus["parameters"]["probability"]
                for k in range(n + 1):
                    found.append(entry((count if not isinstance(count, dict) else count["min"]) + k, math.comb(n, k) * p ** k * (1 - p) ** (n - k), conditions))
        return found

    def entries(self, java: dict, extra: list) -> list:
        """Ein Java-Eintrag als [(Bedrock-Eintrag oder None für nichts, Gewicht, Bedingungen)]."""
        weight, kind = java.get("weight", 1), java["type"].split(":")[1]
        found = []
        for case in self.cases(java.get("condition")):
            if kind == "empty":
                found.append((None, weight, case))
            elif kind == "loot_table":
                value = java["value"]
                if isinstance(value, dict):
                    inner = Table(self.loot, self.name, value, self.state, self.floor, self.theme).pools()
                    found.append(({"type": "loot_table", "pools": inner}, weight, case))
                    continue
                space, path = value.split(":")
                share = 1.0
                if space == "minecraft":
                    folder, _, rest = path.partition("/")
                    if path in self.loot.missing:
                        found.append((None, weight, case))
                        continue
                    path = f"{folder}/{CHESTS.get(rest, rest)}"
                    share = VANILLA_SHARE if self.chest else 1.0
                found.append(({"type": "loot_table", "name": f"loot_tables/{path}.json"}, weight * share, case))
                if share < 1:
                    found.append((None, weight * (1 - share), case))
            elif kind == "item":
                rest = Counter()
                for entry, share, conditions in self.item(java, extra):
                    found.append((entry, weight * share, case + conditions))
                    rest[json.dumps(case + conditions)] += weight * share
                if self.lean:
                    found += [(None, weight - kept, json.loads(key)) for key, kept in rest.items() if weight - kept > 1e-6]
            else:
                raise KeyError(f"{self.name}: Eintrag {kind}")
        return found

    # ---------------------------------------------------------------- Griffe
    def pool(self, rolls, conditions: list, entries: list) -> dict | None:
        """Ein Griff mit ganzzahligen Gewichten; Bedingungen, die alle Einträge teilen, stehen am Griff."""
        entries = [e for e in entries if e[1] > 1e-6]
        if not any(e[0] for e in entries):
            return None
        shared = [c for c in entries[0][2] if all(c in e[2] for e in entries)]
        merged = {}
        for entry, weight, own in entries:
            key = json.dumps([entry, [c for c in own if c not in shared]], sort_keys=True)
            merged[key] = merged.get(key, 0) + weight
        total = sum(merged.values())
        weights = {k: w for k, w in merged.items()}
        if any(abs(w - round(w)) > 1e-6 for w in weights.values()):
            weights = {k: w * 1000 / total for k, w in weights.items()}
        whole = {k: max(1, round(w)) for k, w in weights.items()}
        divisor = math.gcd(*whole.values())
        out = {}
        if conditions + shared:
            out["conditions"] = conditions + shared
        out["rolls"] = rolls
        out["entries"] = []
        for key, weight in whole.items():
            entry, own = json.loads(key)
            entry = entry or {"type": "empty"}
            if weight // divisor > 1:
                entry["weight"] = weight // divisor
            if own:
                entry["conditions"] = own
            out["entries"].append(entry)
        # ein einziger Gegenstand mit etwas Nichts daneben ist eine Wahrscheinlichkeit
        if len(out["entries"]) == 2 and rolls == 1 and out["entries"][1]["type"] == "empty" and not any("conditions" in e for e in out["entries"]):
            first = out["entries"][0]
            chance = whole[next(iter(whole))] / sum(whole.values())
            first.pop("weight", None)
            out["entries"] = [first]
            out["conditions"] = [*out.get("conditions", []), {"condition": "random_chance", "chance": round(chance, 4)}]
        return out

    def pools(self) -> list:
        found = []
        for java in self.java.get("pools", []):
            extra = self.modifiers(java)
            for case in self.cases(java.get("condition")):
                rolls = number(java.get("rolls", 1))
                if [e["type"] for e in java["entries"]] == ["minecraft:alternatives"]:
                    before = [case + c for c in self.cases(java["entries"][0].get("condition"))]
                    children = self.flat(java["entries"][0]["children"])
                    for child in children:
                        for start in before:
                            found += self.split(rolls, start, self.entries(child, extra))
                        if "condition" not in child or child is children[-1]:
                            break
                        before = [a + b for a in before for b in self.cases({"type": "minecraft:inverted", "term": child["condition"]})]
                elif len(java["entries"]) == 1:
                    found += self.split(rolls, case, self.entries(java["entries"][0], extra))
                elif pool := self.pool(rolls, case, [e for entry in java["entries"] for e in self.entries(entry, extra)]):
                    found.append(pool)
        return [self.tidy(p) for p in found]

    @classmethod
    def flat(cls, children: list) -> list:
        """Auswahl in der Auswahl: alle Möglichkeiten der Reihe nach."""
        found = []
        for child in children:
            if child["type"] == "minecraft:alternatives":
                outer = [child["condition"]] if "condition" in child else []
                for inner in cls.flat(child["children"]):
                    terms = outer + ([inner["condition"]] if "condition" in inner else [])
                    found.append({k: v for k, v in inner.items() if k != "condition"} | ({"condition": {"type": "minecraft:all_of", "terms": terms}} if terms else {}))
            else:
                found.append(child)
        return found

    def split(self, rolls, conditions: list, entries: list) -> list:
        """Ein Griff mit nur einem Java-Eintrag: je Fall (Stufe der Verzauberung Glück) ein eigener, weil sich die Fälle ausschließen."""
        cases = {}
        for entry in entries:
            cases.setdefault(json.dumps(entry[2]), []).append(entry)
        return [pool for group in cases.values() if (pool := self.pool(rolls, conditions, group))]

    @staticmethod
    def tidy(pool: dict) -> dict:
        """Doppelte Bedingungen fallen weg."""
        if "conditions" in pool:
            pool["conditions"] = [json.loads(t) for t in dict.fromkeys(json.dumps(c) for c in pool["conditions"])]
        return pool


def nothing(pools: list) -> float:
    """Wie wahrscheinlich eine Truhe mit diesen Griffen leer bleibt."""
    empty = 1.0
    for pool in pools:
        chance, share = drawn(pool)
        rolls = pool["rolls"]
        spread = [rolls] if isinstance(rolls, int) else range(rolls["min"], rolls["max"] + 1)
        empty *= 1 - chance + chance * sum((1 - share) ** n for n in spread) / len(spread)
    return empty


def drawn(pool: dict) -> tuple:
    """(Wahrscheinlichkeit des Griffs, Anteil der Einträge, die etwas geben)"""
    chance = math.prod(c["chance"] for c in pool.get("conditions", []) if c["condition"] == "random_chance")
    total = sum(e.get("weight", 1) for e in pool["entries"])
    return chance, sum(e.get("weight", 1) for e in pool["entries"] if e["type"] != "empty") / total


class Loot:
    def __init__(self, ctx):
        self.ctx = ctx
        self.tables = ctx.data("loot_table")
        items = ctx.items
        #: Karge Truhen (Java: loot/LeanLootModifier): so oft fällt ein Stapel weg, so oft ein kostbarer, so viel bleibt von den übrigen
        self.lean = json.loads((ctx.generated / f"data/{MOD}/loot_modifiers/lean_chests.json").read_text(encoding="utf-8"))
        #: Was in den Dungeontruhen kostbar ist und was ihnen niemand nimmt (für das Script)
        self.kinds = {"PRECIOUS": set(), "NEEDED": set()}
        self.known = set(items) | {f"{MOD}:{n}" for n in ("enchanted_tome", *(f"clay_tablet_{i}" for i in range(1, 7)), *KINDS)}
        rare = lambda c: c.get("minecraft:rarity", "common") != "common" or "minecraft:max_damage" in c  # noqa: E731
        self.precious = {i for i, item in items.items() if rare(item["components"])} | {f"{MOD}:gemstone"}
        spoils = re.findall(r'(?:weapon|armor|item|trophy|treasure)\(\s*"(\w+)"', (JAVA / "registry/DungeonSpoils.java").read_text(encoding="utf-8")) + ["dungeon_locked_chest"]
        accessories = (JAVA / "accessory/Accessory.java").read_text(encoding="utf-8")
        spoils += re.findall(r"\w+", re.search(r"case ([\w,\s]+?) -> AccessoryOrigin\.DUNGEON;", accessories)[1].lower())
        self.needed = NEEDED | {f"{MOD}:{n}" for n in spoils} | {i for i in items if i.endswith("_spell_tablet")}
        parts = re.findall(r'= part\("(\w+)"', (JAVA / "registry/MonsterGear.java").read_text(encoding="utf-8"))
        # (der Edelstein ist in Java kein seltenes Stück: Höhlentroll, Werwolf und Vampir behalten ihn nicht immer)
        self.spared = self.needed | SPARED | {f"{MOD}:{p}" for p in parts} | {i for i in items if i.endswith("_coin")} | (self.precious - {f"{MOD}:gemstone"})
        tag = json.loads((ctx.generated / f"data/{MOD}/tags/entity_type/drops_coins.json").read_text(encoding="utf-8"))["values"]
        self.monsters = {v for v in tag if isinstance(v, str)}
        self.drops_coins = [v if isinstance(v, str) else v["id"] for v in tag]
        #: Wesen, die in Bedrock die von Minecraft bleiben (nur neu gezeichnet): Sie behalten ihre eigene Beute
        self.replaced = set(json.loads((__import__("pathlib").Path(__file__).parent / "vanilla_ids.json").read_text(encoding="utf-8")))
        #: Tabellen von Minecraft, die es in Bedrock nicht gibt
        self.missing = {"entities/illusioner"}
        self.realms = {}
        for name, world in re.findall(r"^\s{4}([A-Z_]+)\(World\.(\w+)\)", (JAVA / "worldgen/site/SiteKind.java").read_text(encoding="utf-8"), re.M):
            self.realms[name.lower()] = world.lower()
        self.realms |= WORLDS
        self.jewels = {}
        for name, rest in re.findall(r'^\s{4}[A-Z_]+\("(\w+)", (AccessorySlot\.\w+, Rarity\.\w+, FOUND, \w+)', accessories, re.M):
            self.jewels.setdefault(rest.split(", ")[-1].lower(), []).append(f"{MOD}:{name}")

    # ---------------------------------------------------------------- Zusätze
    def world(self, name: str) -> str | None:
        """Zu welcher Welt eine Truhe gehört (None: Dungeons und Spiegelwelt, dort liegt nichts extra)."""
        plain = name.split("/")[-1]
        best = max((k for k in self.realms if plain.startswith(k)), key=len, default=None)
        return self.realms[best] if best else "overworld"

    def finds(self, name: str) -> list:
        """Rezeptkarten und Funde der Welt als Griffe einer Truhe."""
        world = self.world(name)
        if world is None:
            return []
        card = lambda which: {"type": "item", "name": f"{MOD}:recipe_card", "functions": [{"function": "set_lore", "lore": [stamp("card:" + which)]}]}  # noqa: E731
        chance = lambda c: [{"condition": "random_chance", "chance": c}]  # noqa: E731
        return [{"conditions": chance(0.03), "rolls": 1, "entries": [{"type": "item", "name": i} for i in self.jewels[world]]},
                {"conditions": chance(0.124), "rolls": 1, "entries": [card(KITCHENS.get(world, world)) | {"weight": 30}, card("legend")]}]

    def anchored(self, table: Table) -> list:
        """Die Griffe einer Truhe. Ganz leer bleibt in Java keine: Der größte Griff gibt beim ersten Mal sicher etwas."""
        pools = table.pools()
        if not table.lean or nothing(pools) < 0.03:
            return pools
        plain = Table(self, table.name, table.java, table.state, table.floor, table.theme)
        plain.lean = None
        if nothing(plain.pools()) > 0.02:
            return pools                # auch ohne die Kargheit mitunter leer (Krüge)
        modest = lambda p: [e for e in p["entries"] if e["type"] == "item" and e["name"] not in self.precious and not VALUABLE.match(e["name"]) and "conditions" not in e]  # noqa: E731
        free = [p for p in pools if all(c["condition"] == "random_chance" for c in p.get("conditions", [])) and modest(p)]
        if not free:
            return pools
        many = lambda n: n if isinstance(n, int) else (n["min"] + n["max"]) / 2  # noqa: E731
        main = max(free, key=lambda p: math.prod(drawn(p)) * many(p["rolls"]))
        low, high = (main["rolls"], main["rolls"]) if isinstance(main["rolls"], int) else (main["rolls"]["min"], main["rolls"]["max"])
        total, chance = sum(e.get("weight", 1) for e in main["entries"]), drawn(main)[0]
        plain = modest(main)
        better = [e for e in main["entries"] if e["type"] != "empty" and e not in plain]
        share = lambda entries: chance * sum(e.get("weight", 1) for e in entries) / total  # noqa: E731

        def grab(of_better: float, of_plain: float) -> list:
            """Einträge eines Griffs, der mit diesen Wahrscheinlichkeiten etwas Kostbares oder etwas Bescheidenes gibt (sonst nichts)."""
            found = []
            for entries, odds in ((better, of_better), (plain, of_plain)):
                whole = sum(e.get("weight", 1) for e in entries)
                found += [{**e, "weight": max(1, round(10000 * odds * e.get("weight", 1) / whole))} for e in entries if odds > 0.001]
            left = 10000 - sum(e["weight"] for e in found)
            return found + ([{"type": "empty", "weight": left}] if left > 100 else [])

        # Der sichere Griff ist einer von ihnen: Kostbares gibt er so oft wie in Java, sonst etwas Bescheidenes. Die übrigen Griffe gleichen aus, was er an
        # Bescheidenem zu viel gibt; so liegt im Schnitt genau so viel in der Truhe wie in Java.
        sure = {"rolls": 1, "entries": grab(share(better), 1 - share(better))}
        rest = [p for p in pools if p is not main]
        again = {"min": max(0, low - 1), "max": high - 1}
        if (more := many(again)) > 0:
            as_plain = (many(main["rolls"]) * share(plain) + nothing(pools) - 1 + share(better)) / more
            entries = grab(share(better) * (many(main["rolls"]) - 1) / more, min(1.0, max(0.0, as_plain)))
            if any(e["type"] != "empty" for e in entries):
                rest.append({**{k: v for k, v in main.items() if k != "conditions"}, "rolls": number(again), "entries": entries})
        return [sure, *rest]

    def write(self, path: str, pools: list) -> None:
        self.ctx.write("bp", f"loot_tables/{path}.json", {"pools": pools})

    # ---------------------------------------------------------------- Blöcke
    def tool_needed(self) -> dict:
        """Block -> Bedingung für das richtige Werkzeug (nur bei Blöcken, die ohne es nichts geben)."""
        folders = [base / "data/minecraft/tags/block" for base in self.ctx.bases]
        members = lambda path: {v if isinstance(v, str) else v["id"] for f in folders if (f / path).is_file()  # noqa: E731
                                for v in json.loads((f / path).read_text(encoding="utf-8"))["values"]}
        tools = {t: members(f"mineable/{t}.json") for t in ("pickaxe", "axe", "shovel", "hoe")}
        tiers = {t: members(f"needs_{t}_tool.json") for t in ("stone", "iron", "diamond")}
        order = ["wooden", "golden", "stone", "copper", "iron", "diamond", "netherite"]
        found = {}
        for block, value in self.ctx.blocks.items():
            if not value["needs_tool"]:
                continue
            kinds = [f"minecraft:is_{t}" for t, m in tools.items() if block in m]
            if not kinds:                                   # kein Werkzeug ist das richtige: Es gibt nie etwas
                found[block] = {"condition": "random_chance", "chance": 0}
                continue
            condition = {"condition": "match_tool", "minecraft:match_tool_filter_all" if len(kinds) == 1 else "minecraft:match_tool_filter_any": kinds}
            tier = next((t for t in ("diamond", "iron", "stone") if block in tiers[t]), None)
            if tier:
                strong = [f"minecraft:{t}_tier" for t in order[order.index(tier):]]
                if len(kinds) == 1:
                    condition["minecraft:match_tool_filter_any"] = strong
                else:
                    condition["minecraft:match_tool_filter_none"] = [f"minecraft:{t}_tier" for t in order[:order.index(tier)]]
            found[block] = condition
        return found

    def blocks(self) -> dict:
        """Schreibt die Tabellen der Blöcke; gibt je Block die Tabellen seiner Zustände zurück."""
        needed, places = self.tool_needed(), {}
        for path, java in self.tables.items():
            if not path.startswith("blocks/"):
                continue
            name = path[7:]

            def build(state):
                table = Table(self, path, java, state)
                pools = table.pools()
                if condition := needed.get(f"{MOD}:{name}"):
                    for pool in pools:
                        pool["conditions"] = [condition, *pool.get("conditions", [])]
                return table, pools

            table, _ = build({})
            fields = {k: sorted(v) for k, v in table.fields.items()}
            for state in table.fields and [{k: v[0]} for k, v in fields.items()] or []:      # Bedingungen in Bedingungen
                for k, v in build(state)[0].fields.items():
                    fields[k] = sorted(set(fields.get(k, [])) | v)
            base = build({})[1]
            self.write(path, base)
            variants = []
            for values in itertools.product(*([None, *v] for v in fields.values())):
                state = {k: v for k, v in zip(fields, values) if v is not None}
                if not state:
                    continue
                pools = build(state)[1]
                if pools != base:
                    file = f"{path}." + ".".join(f"{k}.{v}" for k, v in state.items())
                    self.write(file, pools)
                    variants.append((state, f"loot_tables/{file}.json"))
            places[name] = variants
        return places


def block_tables(ctx) -> dict:
    """Für den Block-Umwandler: Block (ohne Namensraum) -> [(Zustand in Java, Tabelle)]. Ohne passenden Zustand gilt loot_tables/blocks/<name>.json;
    Blöcke, die hier fehlen, geben in Java nichts. Muss vor dem Schreiben der Blöcke gefragt werden; geschrieben wird in run()."""
    if not hasattr(ctx, "_block_loot"):
        ctx._block_loot = Loot(ctx).blocks()
    return ctx._block_loot


def run(ctx) -> None:
    loot, done = Loot(ctx), Counter()
    done["Blöcke"] = len(block_tables(ctx))
    coins = Table(loot, "gameplay/monster_coins", loot.tables["gameplay/monster_coins"]).pools()
    firsts = {}
    for path, java in loot.tables.items():
        folder, _, rest = path.partition("/")
        if folder == "blocks" or path == "gameplay/froglights":        # Froschlichter gibt es bei den Fröschen von Minecraft von selbst
            continue
        if folder == "entities" and rest.split("/")[0] in loot.replaced:
            continue
        if path.startswith("chests/site/dungeon_"):
            # je Ebene eine gemeinsame Tabelle, dazu je Art eine kleine, die auf sie verweist
            own = [p for p in java["pools"] if '"theme"' in json.dumps(p)]
            common = {**java, "pools": [p for p in java["pools"] if p not in own]}
            for floor in range(FLOORS):
                loot.write(f"{path}/{floor}", loot.anchored(Table(loot, path, common, floor=floor)))
                for theme in THEMES:
                    extra = Table(loot, path, {**java, "pools": own}, floor=floor, theme=theme).pools()
                    loot.write(f"{path}/{theme}_{floor}", [{"rolls": 1, "entries": [{"type": "loot_table", "name": f"loot_tables/{path}/{floor}.json"}]}, *extra])
            done["Dungeontruhen"] += 1
            continue
        pools = loot.anchored(Table(loot, path, java)) if folder == "chests" else Table(loot, path, java).pools()
        if folder == "chests" and path not in EARNED:
            pools += loot.finds(path)
        if folder == "entities":
            if f"{MOD}:{rest}" in loot.monsters:
                pools += [{**p, "conditions": [{"condition": "killed_by_player"}, *p["conditions"]]} for p in coins]
            for pool in java.get("pools", []):
                # (die Statistik „minecraft:killed“, nicht „minecraft:killed_by_player“ – das hieße nur, dass ein Spieler ihn besiegt hat)
                if '"minecraft:killed"' in json.dumps(pool.get("condition")):
                    firsts.setdefault(rest, []).append({**pool, "condition": None})
        loot.write(path, pools)
        done[{"entities": "Wesen", "chests": "Truhen"}.get(folder, "andere")] += 1
    # Der erste Sieg über einen Erzmagier (und Schrolli) lässt sicher etwas fallen: eigene Tabelle, die das Script des Wesens dazugibt
    for name, pools in firsts.items():
        loot.write(f"entities/{name}.first", Table(loot, f"entities/{name}", {"pools": pools}).pools())
    ctx.write("bp", "scripts/data/loot.js", "// Erzeugt von tools/kaw/loot.py: Wesen, deren erster Tod von Spielerhand sicher etwas gibt (loot_tables/entities/<name>.first.json).\n"
              f"export const FIRST_KILLS = {json.dumps(sorted(firsts))};\n"
              "/** Karge Truhen (Java: loot/LeanLootModifier): so oft fällt ein Stapel weg, so oft ein kostbarer, so viel bleibt von den übrigen. */\n"
              f"export const LEAN = {json.dumps({'drop': loot.lean['drop'], 'precious': loot.lean['drop_valuable'], 'keep': loot.lean['keep']})};\n"
              "/** In den Dungeontruhen: was kostbar ist – und was ihnen niemand nimmt, weil man es braucht oder weil es ihr eigener Schatz ist. */\n"
              + "".join(f"export const {name} = new Set({json.dumps(sorted(kinds))});\n" for name, kinds in loot.kinds.items()))
    ctx.report(", ".join(f"{n} {k}" for k, n in done.items()) + " mit Beutetabelle")
