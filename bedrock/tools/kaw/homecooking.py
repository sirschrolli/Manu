"""Die einfache Küche (Java: kitchen/HomeCooking, HomeDish; seit Java 1.1): Kein Rezept der Werkbank, der Öfen und des Lagerfeuers ergibt mehr Essen. Aus jedem
solchen Rezept – Minecrafts und unserem – wird ein Gericht an Küchenherd, Backofen oder Schneidebrett, mit denselben Zutaten und demselben Ergebnis:
bp/scripts/data/recipes_home.js. Sortiert wird nach denselben Regeln wie in Java (`dishes`), eine Liste von Hand gibt es nur für Minecrafts Rezepte (Kennungen und
Mengen), denn deren Dateien gehören nicht zu uns.

Bedrock hat keine Stelle, an der ein Paket fremde Rezepte wegnehmen könnte. Was es gibt: Eine Datei mit derselben Kennung ersetzt Minecrafts Rezept, und eines ohne
Werkstatt („deprecated“, so legt Mojang selbst alte Rezepte still) lässt sich nirgends herstellen. Geprüft auf Mojangs Server mit Crafter, Ofen, Räucherofen und
Lagerfeuer (Probe tests/kueche_rezepte.js): kein Essen mehr, alles andere wie zuvor, keine Meldung im Protokoll."""
import json
import os
import re
from collections import OrderedDict
from pathlib import Path

from . import vanilla
from .common import MOD

ICONS = Path(__file__).with_name("vanilla_icons.json")
SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples")) / "behavior_pack"
#: Reihenfolge wie in Java: Von Ofen, Räucherofen und Lagerfeuer bleibt eines übrig
PLACES = ["smelting", "smoking", "campfire_cooking", "blasting", "crafting"]
#: Merkmale (Tags), nach denen Essensrezepte fragen, mit den Namen von Java; in Bedrock kennt der Gegenstand sein Merkmal selbst (`TAGGED`)
EGGS, MUSHROOMS = ["egg", "blue_egg", "brown_egg"], ["brown_mushroom", "red_mushroom", "shelf_mushroom"]
TAGS = {"#minecraft:eggs": EGGS, "#minecraft:mushrooms": MUSHROOMS}
TAGGED = {"#minecraft:wooden_slabs": "minecraft:wooden_slabs"}
FISH = f"#{MOD}:fish"
#: Minecrafts Rezepte für Essen, die man gart: Gericht -> (roh, Kennung in Bedrock, Erfahrung, Kennung in Java, falls sie anders heißt)
COOKED = {
    "cooked_beef": ("beef", "furnace_beef", 0.35), "cooked_chicken": ("chicken", "furnace_chicken", 0.35), "cooked_cod": ("cod", "furnace_fish", 0.35),
    "cooked_mutton": ("mutton", "furnace_mutton_raw", 0.35), "cooked_porkchop": ("porkchop", "furnace_porkchop", 0.35), "cooked_rabbit": ("rabbit", "furnace_rabbit", 0.35),
    "cooked_salmon": ("salmon", "furnace_salmon", 0.35), "baked_potato": ("potato", "furnace_potato", 0.35), "dried_kelp": ("kelp", "furnace_kelp", 0.1, "dried_kelp_from_smelting"),
}
#: … und an der Werkbank: Kennung -> ({Zutat: Anzahl}, Ergebnis, Anzahl)
CRAFTED = {
    "bread": ({"wheat": 3}, "bread", 1), "cookie": ({"wheat": 2, "cocoa_beans": 1}, "cookie", 8), "cake": ({"milk_bucket": 3, "sugar": 2, "#minecraft:eggs": 1, "wheat": 3}, "cake", 1),
    "golden_apple": ({"gold_ingot": 8, "apple": 1}, "golden_apple", 1), "golden_carrot": ({"gold_nugget": 8, "carrot": 1}, "golden_carrot", 1),
    "mushroom_stew": ({"#minecraft:mushrooms": 2, "bowl": 1}, "mushroom_stew", 1), "pumpkin_pie": ({"pumpkin": 1, "sugar": 1, "#minecraft:eggs": 1}, "pumpkin_pie", 1),
    "beetroot_soup": ({"bowl": 1, "beetroot": 6}, "beetroot_soup", 1),
    **{f"rabbit_stew_from_{m}": ({"baked_potato": 1, "cooked_rabbit": 1, "bowl": 1, "carrot": 1, m: 1}, "rabbit_stew", 1) for m in MUSHROOMS},
}
#: Seltsame Eintöpfe: Blume -> (Zahl am Gegenstand in Bedrock, Wirkung). Blumen mit derselben Wirkung sind in Java ein Gericht.
STEWS = {
    "allium": (7, "fire_resistance"), "azure_bluet": (3, "blindness"), "blue_orchid": (6, "saturation"), "closed_eyeblossom": (12, "nausea"), "cornflower": (1, "jump_boost"),
    "dandelion": (5, "saturation"), "golden_dandelion": (5, "saturation"), "lily_of_the_valley": (4, "poison"), "open_eyeblossom": (11, "blindness"), "oxeye_daisy": (8, "regeneration"),
    "poppy": (0, "night_vision"), "torchflower": (10, "night_vision"), "wither_rose": (9, "wither"), **{f"{c}_tulip": (2, "weakness") for c in ("red", "orange", "pink", "white")},
}
#: Umpacken ist kein Kochen: Diese beiden bleiben an der Werkbank (Seetangblock, Honigblock), siehe `unpacks`
STAYS = {"dried_kelp", "honey_bottle"}
#: Suppen und Kuchen lassen sich nicht stapeln: höchstens sechzehn Ladungen auf einmal, sonst vierundsechzig
SINGLE, MOST, FEW = {"mushroom_stew", "rabbit_stew", "beetroot_soup", "suspicious_stew", "cake"}, 64, 16
#: Bilder, die nicht in vanilla_icons.json stehen (unter textures/, Namen aus Mojangs item_texture.json und terrain_texture.json)
MORE_ICONS = {
    "suspicious_stew": "items/suspicious_stew", "brown_egg": "items/brown_egg", "blue_egg": "items/blue_egg", "bowl": "items/bowl", "chorus_fruit": "items/chorus_fruit", "gold_nugget": "items/gold_nugget",
    "nether_star": "items/nether_star", "glowstone_dust": "items/glowstone_dust", "enchanted_golden_apple": "items/apple_golden", "closed_eyeblossom": "blocks/eyeblossom_dormant",
    "open_eyeblossom": "blocks/eyeblossom_blooming", "torchflower": "blocks/torchflower", "wither_rose": "blocks/flower_wither_rose", "crimson_fungus": "blocks/crimson_fungus",
    "warped_fungus": "blocks/warped_fungus", "gold_block": "blocks/gold_block", "oak_slab": "blocks/planks_oak",
}


def plain(ref: str) -> str:
    return ref.removeprefix("minecraft:")


class Sorter:
    """Baut die Gerichte wie HomeCooking.sort und .dishes."""

    def __init__(self, ctx, tags: dict):
        self.ctx, self.tags = ctx, tags
        self.food = {name for name, item in ctx.items.items() if "minecraft:food" in item["components"]} | {f"{MOD}:feast", "minecraft:cake"}
        self.food |= {f"minecraft:{name}" for name in (*COOKED, *(result for _, result, _ in CRAFTED.values()), "suspicious_stew", "honey_bottle")}
        self.recipes = {}                     # Kennung -> {kind, parts: [Zutat, …] in der Reihenfolge des Rezepts, result, count, mark, xp, own: Name bei uns, bedrock: Kennung in Bedrock}
        for name, (raw, bedrock, xp, *java) in COOKED.items():
            self.add(f"minecraft:{java[0] if java else name}", "smelting", [raw], name, 1, xp=xp, bedrock=bedrock)
        for name, (parts, result, count) in CRAFTED.items():
            self.add(f"minecraft:{name}", "crafting", [p for p, n in parts.items() for _ in range(n)], result, count, bedrock=name)
        for flower, (number, effect) in STEWS.items():
            words = flower.split("_")
            self.add(f"minecraft:suspicious_stew_from_{flower}", "crafting", ["bowl", "#minecraft:mushrooms", "#minecraft:mushrooms", flower], "suspicious_stew", 1, mark=effect, stew=number,
                     bedrock=f"suspicious_stew_from_{'_'.join(reversed(words)) if words[-1] == 'tulip' else flower}")
        for name, java in ctx.data("recipe").items():
            kind, result = java["type"].split(":")[1], java.get("result")
            if kind == "crafting_shaped":
                parts = [java["key"][c] for row in java["pattern"] for c in row if c != " "]
            elif kind == "crafting_shapeless":
                parts = java["ingredients"]
            elif kind in PLACES:
                parts = [java["ingredient"]]
            else:
                continue
            result = {"id": result} if isinstance(result, str) else result
            self.add(f"{MOD}:{name}", "crafting" if kind.startswith("crafting") else kind, parts, result["id"], result.get("count", 1), xp=java.get("experience", 0), own=name)

    def add(self, name, kind, parts, result, count, **more) -> None:
        full = lambda ref: ref if ":" in ref else f"minecraft:{ref}"  # noqa: E731
        self.recipes[name] = {"id": name, "kind": kind, "parts": [tuple(self.members(p)) for p in parts], "result": full(result), "count": count, "mark": None, "xp": 0, "own": None, "bedrock": None, **more}

    def members(self, ref) -> list:
        """Was eine Zutat erfüllt (Kennungen von Java); ein Merkmal, das der Gegenstand selbst kennt, bleibt eines."""
        if isinstance(ref, list):
            return list(dict.fromkeys(i for one in ref for i in self.members(one)))
        if ref in TAGS:
            return [f"minecraft:{i}" for i in TAGS[ref]]
        if ref in TAGGED or ref == FISH or ref[0] == "#" and ref[1:] not in self.tags:        # (Wolle, Bretter …: Darin steckt nie Essen, `need` beschwert sich sonst)
            return [ref]
        if ref.startswith("#"):
            return list(dict.fromkeys(i for v in self.tags[ref[1:]] for i in self.members(v)))
        return [ref if ":" in ref else f"minecraft:{ref}"]

    def unpacks(self, recipe) -> bool:
        """Aus einer einzigen Sache (Flaschen zählen nicht), die man aus genau diesem Essen packt? Dann ist es Umpacken und bleibt, wo es ist."""
        food = self.ctx.items.get(recipe["result"], {}).get("components", {})
        left = food.get("minecraft:use_remainder")
        vessel = (left.get("id") if isinstance(left, dict) else left) if left else None
        packs = [p for p in recipe["parts"] if vessel not in p]
        if len(packs) != 1 or len(packs[0]) != 1:
            return False
        return any(r["kind"] == "crafting" and r["result"] == packs[0][0] and all(recipe["result"] in p for p in r["parts"]) for r in self.recipes.values())

    def moved(self) -> list:
        gone = [r for r in self.recipes.values() if r["result"] in self.food and not self.unpacks(r)]
        return sorted(gone, key=lambda r: (PLACES.index(r["kind"]), not r["id"].startswith("minecraft:"), r["id"]))

    def dish(self, recipe) -> dict:
        counts = OrderedDict()
        for part in recipe["parts"]:
            counts[part] = counts.get(part, 0) + 1
        # was am wenigsten Auswahl lässt, zuerst – sonst nähme „irgendein Pilz“ den einen weg, den das Rezept genau verlangt
        wide = lambda part: sum(99 if i[0] == "#" else 1 for i in part)  # noqa: E731
        needs = sorted(([list(part), n] for part, n in counts.items()), key=lambda need: wide(need[0]))
        name = recipe["result"].split(":")[1]
        uses = lambda *ids: any(i in part for part, _ in needs for i in ids)  # noqa: E731
        dough = "bread" in name or uses("minecraft:wheat", f"{MOD}:flour", f"{MOD}:duskgrain", "minecraft:egg")
        if recipe["kind"] != "crafting":
            # Kartoffeln, Knollen, Seetang und Zwieback kommen in den Backofen, Fleisch und Fisch in die Pfanne
            station, game = ("oven", "heat") if any(word in name for word in ("potato", "tuber", "kelp", "hardtack", "bread")) else ("stove", "flip")
        elif uses("minecraft:bowl") and "salad" not in name:
            station, game = "stove", "stir"
        elif uses("minecraft:stick") or "pancake" in name:
            station, game = "stove", "flip"
        elif dough:
            station, game = "oven", "heat"
        elif uses("minecraft:sugar") and "juice" not in name:            # Marmelade, Tee und Bonbons: im Topf
            station, game = "stove", "stir"
        else:
            station, game = "board", "chop"
        return {**recipe, "station": station, "game": game, "needs": needs, "gold": uses("minecraft:gold_ingot", "minecraft:gold_nugget")}

    @staticmethod
    def merge(dishes: list, new: dict) -> bool:
        """Dasselbe aus Ofen, Räucherofen und Lagerfeuer wird eines; und unterscheiden sich zwei nur in einer Zutat (Kaninchenragout mit braunem, rotem oder
        Holzpilz), wird daraus eines, in das jede davon passt."""
        for old in dishes:
            if (old["count"], old["result"], old["mark"], len(old["needs"])) != (new["count"], new["result"], new["mark"], len(new["needs"])):
                continue
            differs = [i for i, (a, b) in enumerate(zip(old["needs"], new["needs"])) if (set(a[0]), a[1]) != (set(b[0]), b[1])]
            if not differs:
                return True
            if len(differs) > 1 or old["needs"][differs[0]][1] != new["needs"][differs[0]][1]:
                continue
            need = old["needs"][differs[0]]
            need[0] = list(dict.fromkeys(need[0] + new["needs"][differs[0]][0]))
            old["xp"] = max(old["xp"], new["xp"])
            return True
        return False

    def dishes(self) -> list:
        found = []
        for recipe in self.moved():
            dish = self.dish(recipe)
            if not self.merge(found, dish):
                found.append(dish)
        return found


def need(part: list, count: int) -> dict:
    """Eine Zutat für die Scripts: {items: [Kennungen]} – dazu `tag` (ein Merkmal, das der Gegenstand selbst kennt) oder `fish` (jeder Fisch der Mod)."""
    out = {"items": [vanilla.name(i) for i in part if i[0] != "#"], "count": count}
    for ref in part:
        if ref == FISH:
            out["fish"] = "ours"
        elif ref[0] == "#":
            out["tag"] = TAGGED[ref]
    if out.get("tag") == "minecraft:wooden_slabs":
        out["items"] = ["minecraft:oak_slab"]                       # (für Bild und Namen; genommen wird jede)
    return out


def table(ctx, sorter: Sorter) -> list:
    rows, fire = [], {r["result"] for r in sorter.moved() if r["kind"] == "campfire_cooking"} | {f"minecraft:{name}" for name in COOKED}
    for dish in sorter.dishes():
        name = dish["result"].split(":")[1]
        size = ctx.items.get(dish["result"], {}).get("components", {}).get("minecraft:max_stack_size", 64)
        row = {"id": dish["id"], "station": dish["station"], "game": dish["game"], "needs": [need(part, n) for part, n in dish["needs"]], "item": vanilla.name(dish["result"]), "count": dish["count"],
               "most": FEW if name in SINGLE or size == 1 else MOST}
        if dish["xp"]:
            row["xp"] = dish["xp"]
        if dish["gold"]:
            row["gold"] = True
        if dish["result"] in fire:
            row["fire"] = True
        if "stew" in dish:
            row |= {"stew": dish["stew"], "with": dish["needs"][1][0][0]}
        rows.append(row)
    return rows


def pictures(rows: list) -> dict:
    """Die Bilder der Dinge von Minecraft, die darin vorkommen (die unseren kennt core/icons.js)."""
    known, out = json.loads(ICONS.read_text(encoding="utf-8")), {}
    for name in dict.fromkeys(i for row in rows for i in (row["item"], row.get("with"), *(i for n in row["needs"] for i in n["items"])) if i and i.startswith("minecraft:")):
        short = plain(name)
        out[short] = MORE_ICONS.get(short) or known[short].removeprefix("textures/")
    return out


def switch_off(ctx, moved: list) -> int:
    """Minecrafts Essensrezepte: dieselbe Kennung, aber keine Werkstatt, die es kann. Was darin steht, ist gleich – es muss nur eines sein, das es gibt."""
    names = [r["bedrock"] for r in moved if r["bedrock"]]
    for recipe in moved:
        if not recipe["bedrock"]:
            continue
        body = {"description": {"identifier": f"minecraft:{recipe['bedrock']}"}, "tags": ["deprecated"], "unlock": {"context": "None"}}
        if recipe["kind"] == "crafting":
            kind, more = "recipe_shapeless", {"ingredients": ["minecraft:bowl"], "result": "minecraft:bowl"}
        else:
            raw = vanilla.name(recipe["parts"][0][0])
            kind, more = "recipe_furnace", {"input": raw, "output": raw}
        ctx.write("bp", f"recipes/minecraft_{recipe['bedrock']}.json", {"format_version": "1.26.70", f"minecraft:{kind}": {**body, **more}})
    missing = forgotten(set(names) | STAYS)
    if missing:
        ctx.warn(f"Minecraft kann noch Essen herstellen, das hier niemand abschaltet: {', '.join(missing)}")
    return len(names)


def forgotten(known: set) -> list:
    """Kennt Minecraft inzwischen Essen, das hier fehlt? (Nur, wo Mojangs Beispiele zum Nachsehen liegen.)"""
    if not (SAMPLES / "recipes").is_dir():
        return []
    food = {re.search(r'"identifier"\s*:\s*"([^"]+)"', text)[1] for f in (SAMPLES / "items").glob("*.json") if '"minecraft:food"' in (text := f.read_text(encoding="utf-8"))} | {"minecraft:cake"}
    out = []
    for file in sorted((SAMPLES / "recipes").glob("*.json")):
        text = file.read_text(encoding="utf-8")
        if re.search(r'"tags"\s*:\s*\[\s*"deprecated"', text) or not (made := re.search(r'"(?:result|output)"\s*:\s*(.*)', text, re.S)):
            continue
        name = re.search(r'"identifier"\s*:\s*"(?:minecraft:)?([^"]+)"', text)[1]
        if name not in known and any(re.sub(r"(:\w+):\d+$", r"\1", i) in food for i in re.findall(r'"(minecraft:[\w:]+)"', made[1].split('"priority"')[0])[:1]):
            out.append(name)
    return out


def stews(ctx, rows: list) -> None:
    """Ein seltsamer Eintopf trägt seine Wirkung als Zahl; Scripts können sie nicht setzen, eine Beutetabelle schon (scripts/craft/home.js holt ihn sich dort)."""
    for number in sorted({row["stew"] for row in rows if "stew" in row}):
        ctx.write("bp", f"loot_tables/{MOD}/kitchen/stew_{number}.json", {"pools": [{"rolls": 1, "entries": [
            {"type": "item", "name": "minecraft:suspicious_stew", "weight": 1, "functions": [{"function": "set_data", "data": number}]}]}]})


def embers(ctx, rows: list) -> None:
    """Für die Einstellung „Lagerfeuer gart Essen“: Was auf dem Feuer liegt, als flach liegendes Bild (so groß wie in Minecraft), das scripts/craft/grill.js jede Sekunde auffrischt."""
    icons = pictures(rows)
    for row in (row for row in rows if "fire" in row):
        raw = (row["needs"][0]["items"] or ["minecraft:cod"])[0]                       # (Fische der Mod: eine Liste ohne Namen; auf dem Feuer sehen alle aus wie einer)
        short = "fish" if "fish" in row["needs"][0] else raw.split(":")[1]
        picture = f"textures/{icons[raw.split(':')[1]]}" if raw.startswith("minecraft:") else ctx.item_textures[f"kaw.{short}"]["textures"]
        ctx.write("rp", f"particles/grill_{short}.particle.json", {"format_version": "1.10.0", "particle_effect": {
            "description": {"identifier": f"{MOD}:grill_{short}", "basic_render_parameters": {"material": "particles_alpha", "texture": picture}},
            "components": {
                "minecraft:emitter_rate_instant": {"num_particles": 1}, "minecraft:emitter_lifetime_once": {"active_time": 0.05}, "minecraft:emitter_shape_point": {},
                "minecraft:particle_initial_speed": 0, "minecraft:particle_initial_spin": {"rotation": "variable.turn"}, "minecraft:particle_lifetime_expression": {"max_lifetime": 1.05},
                "minecraft:particle_appearance_billboard": {"size": [0.1875, 0.1875], "facing_camera_mode": "emitter_transform_xz", "uv": {"texture_width": 16, "texture_height": 16, "uv": [0, 0], "uv_size": [16, 16]}},
                "minecraft:particle_appearance_lighting": {}}}})


def sweep(ctx, rows: list) -> None:
    """Liegt ein älteres Paket darunter (build.py --grund), sind darin noch Rezepte für dieses Essen: fort damit."""
    made = {row["item"] for row in rows}
    for file in sorted(f for f in ctx.from_base if f.parent == ctx.bp / "recipes"):
        found = re.search(r'"(?:result|output)":(.*)', file.read_text(encoding="utf-8"))
        if found and any(i in made for i in re.findall(r'"(\w+:\w+)"', found[1])[:1]):
            ctx._make_room(file)


def run(ctx, tags: dict) -> set:
    """Schreibt Gerichte und abgeschaltete Rezepte; gibt zurück, welche unserer eigenen Rezepte (Namen) es nicht mehr gibt."""
    sorter = Sorter(ctx, tags)
    moved, rows = sorter.moved(), table(ctx, sorter)
    sweep(ctx, rows)
    line = lambda v: json.dumps(v, ensure_ascii=False, separators=(",", ":"))  # noqa: E731
    ctx.write("bp", "scripts/data/recipes_home.js", "// Erzeugt von tools/kaw/homecooking.py aus den Rezepten, nicht von Hand ändern.\n"
              "// Die einfache Küche: needs = Zutaten je Ladung (items: eine davon; tag: jede mit diesem Merkmal; fish: jeder Fisch der Mod), item × count = was eine Ladung gibt,\n"
              "// most = so viele Ladungen höchstens auf einmal, xp = Erfahrung je Ladung, gold: keine Zugabe, stew: Zahl des seltsamen Eintopfs, with: seine Blume,\n"
              "// fire: Das gart auch das Lagerfeuer, wenn die Welt es erlaubt (scripts/craft/grill.js).\n"
              f"export const HOME = [\n{(',' + chr(10)).join(map(line, rows))}\n];\n"
              f"/** Bilder der Dinge von Minecraft darin (unter textures/). */\nexport const HOME_ICONS = {line(pictures(rows))};\n")
    stews(ctx, rows)
    embers(ctx, rows)
    off = switch_off(ctx, moved)
    ctx.report(f"einfache Küche: {len(moved)} Rezepte, {len(rows)} Gerichte, {off} von Minecraft abgeschaltet")
    return {r["own"] for r in moved if r["own"]}
