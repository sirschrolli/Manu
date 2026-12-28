"""Rezepte der eigenen Maschinen als Tabellen für die Scripts, abgelesen aus dem Java-Quelltext:
bp/scripts/data/recipes_kitchen.js (Küchenherd, Backofen, Schneidebrett), recipes_brewery.js (Braukessel, Gärfass, Brennblase, Räucherkammer),
recipes_rune.js (Runenschmiede), recipes_forge.js (Schmiedeamboss), recipes_glass.js (Glasbank); dazu recipes_titles.js (Namen der Gerichte)."""
import json
import re
import textwrap

from . import vanilla
from .common import MOD, ROOT
from .itemtext import WIDTH
from .wording import polish

JAVA = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar"
#: Wirkungen von Java, die es in Bedrock nicht gibt -> das Nächste (Glück: eigene Wirkung aus core/effects.js)
EFFECTS = {"dolphins_grace": "kingdomsatwar:dolphins_grace", "luck": "kingdomsatwar:luck", "glowing": "kingdomsatwar:glowing"}


class Names:
    """Java-Felder („Cuisine.FLOUR“, „Items.EGG“) -> Kennungen."""

    def __init__(self, ctx):
        self.known, self.found = {i.split(":")[1] for i in [*ctx.items, *ctx.blocks]}, {}
        for file in sorted((JAVA / "registry").glob("*.java")):
            for field, value in re.findall(r"static final [^=;]*?\b([A-Z][A-Z0-9_]*)\s*=\s*([^;]+);", file.read_text(encoding="utf-8")):
                for text in re.findall(r'"(\w+)"', value):
                    if text in self.known:
                        self.found[f"{file.stem}.{field}"] = f"{MOD}:{text}"
                        break

    def __call__(self, ref: str) -> str:
        ref = re.sub(r"\s|\.get\(\)|\(\)\s*->|^v\(|\)$", "", ref)
        if ref.startswith("Items."):
            return vanilla.name("minecraft:" + ref[6:].lower())
        if ref in self.found:
            return self.found[ref]
        plain = ref.split(".")[-1].lower()
        if plain in self.known:
            return f"{MOD}:{plain}"
        raise KeyError(f"unbekanntes Java-Feld {ref}")


def calls(text: str) -> list:
    """Eine Kette „a(x, f(y)).b(z)“ als [(a, [x, f(y)]), (b, [z])]."""
    found, i = [], 0
    while m := re.compile(r"\s*\.?\s*(\w+)\s*\(").match(text, i):
        depth, start, args, i = 1, m.end(), [], m.end()
        while depth:
            c = text[i]
            if c in "([{":
                depth += 1
            elif c in ")]}":
                depth -= 1
            if depth == 0 or c == "," and depth == 1:
                if text[start:i].strip():
                    args.append(text[start:i].strip())
                start = i + 1
            i += 1
        found.append((m[1], args))
    return found


def effect(java: str) -> str:
    name = java.split(".")[-1].lower()
    if java.startswith("ModEffects."):
        return f"{MOD}:{name}"
    return EFFECTS.get(name, name)


def source(path: str) -> str:
    text = (JAVA / path).read_text(encoding="utf-8")
    return re.sub(r"//[^\n]*|/\*.*?\*/", "", text, flags=re.S)


def write(ctx, kind: str, comment: str, **tables) -> None:
    text = f"// Erzeugt von tools/kaw/machines.py aus dem Java-Quelltext, nicht von Hand ändern.\n// {comment}\n"
    line = lambda v: json.dumps(v, ensure_ascii=False, separators=(",", ":"))  # noqa: E731
    for name, value in tables.items():
        if isinstance(value, list):
            value = "[\n" + ",\n".join(map(line, value)) + "\n]"
        elif isinstance(value, dict) and len(value) > 4:
            value = "{\n" + ",\n".join(f"{line(k)}:{line(v)}" for k, v in value.items()) + "\n}"
        else:
            value = line(value)
        text += f"export const {name} = {value};\n"
    ctx.write("bp", f"scripts/data/recipes_{kind}.js", text)


def kitchen(ctx, names) -> int:
    text = source("kitchen/Dishes.java")
    helpers = {"eggs()": ["Items.EGG", "Items.BROWN_EGG", "Items.BLUE_EGG"], "mushrooms()": ["Items.BROWN_MUSHROOM", "Items.RED_MUSHROOM"]}
    starters = set(re.findall(r'"(\w+)"', source("kitchen/KitchenRecipes.java").split("STARTERS = Set.of(")[1].split(";")[0]))
    dishes = []
    for start in re.finditer(r"public static final Dish \w+ = ", text):
        chain = calls(text[start.end():])
        station, (key, world, *games) = chain[0]
        dish = {"id": key.strip('"'), "world": world.lower(), "station": station, "games": [g.lower() for g in games] or ["chop"], "needs": [], "portions": 1}
        effects = []
        for call, args in chain[1:]:
            if call == "need":
                items = [names(i) for i in helpers.get(args[0], [args[0]])]
                dish["needs"].append({"items": items, "count": int(args[1]) if len(args) > 1 else 1})
            elif call == "fish":
                dish["needs"].append({"fish": args[0].split(".")[-1].lower(), "count": 1})
            elif call in ("portions", "bowls", "sticks", "bottles"):
                dish["portions"] = int(args[0])
                if call != "portions":
                    dish["vessel"] = {"bowls": "minecraft:bowl", "sticks": "minecraft:stick", "bottles": "minecraft:glass_bottle"}[call]
            elif call == "food":
                dish["nutrition"], dish["saturation"] = int(args[0]), float(args[1].rstrip("f"))
            elif call == "effect":
                effects.append([effect(args[0]), int(args[1]) * 20, int(args[2])])
            elif call == "add":
                break
        if "vessel" in dish:
            dish["needs"].append({"items": [dish["vessel"]], "count": dish["portions"]})
        if effects:
            dish["effects"] = effects
        if dish["id"] in starters:
            dish["known"] = True
        assert f"{MOD}:{dish['id']}" in ctx.items, dish["id"]
        dishes.append(dish)
    write(ctx, "kitchen", "Gerichte: needs = Zutaten (items: eine davon; fish: ein Fisch dieser Gruppe, siehe fishGroup in items/fish.js), known = von Anfang an bekannt;\n"
          "// GAMES = Minispiele [ungefähre, mindeste Dauer in s]; Güte ab 45, 70 und 90 Punkten (items/dishes.js).",
          DISHES=dishes, GAMES={"stir": [8, 7], "heat": [10, 9], "flip": [7.5, 4], "chop": [7, 4.5]})
    write(ctx, "titles", "Gericht -> Name auf Deutsch und Englisch (einen Namen in Farbe übersetzt das Spiel nicht) und wie viele Zeilen das hat, was darunter steht: kaw.dish.about.<Gericht>.1, .2 …",
          TITLES={d["id"]: title(ctx, d["id"]) for d in dishes})
    return len(dishes)


def title(ctx, dish: str) -> list:
    """[deutsch, englisch, Zeilen]: Unter einem Gericht mit eigenem Namen stehen seine festen Zeilen nicht mehr, also braucht das Script, was es ist, in Stücken von der Breite eines Schilds – in beiden
    Sprachen gleich viele, damit nirgends eine leere Zeile bleibt."""
    about = [textwrap.wrap(polish(ctx.name(f"lore.{MOD}.{dish}.1", code), code), WIDTH, break_on_hyphens=False) for code in ("de_DE", "en_US")]
    rows = max(map(len, about))
    for i, lines in enumerate(about):
        width = WIDTH
        while len(lines) < rows:
            width -= 1
            lines = textwrap.wrap(" ".join(about[i]), width, break_on_hyphens=False)
        about[i] = lines[:rows - 1] + [" ".join(lines[rows - 1:])]
    for i, (de, en) in enumerate(zip(*about), 1):
        ctx.text(f"kaw.dish.about.{dish}.{i}", de, en)
    return [ctx.name(f"item.{MOD}.{dish}"), ctx.name(f"item.{MOD}.{dish}", "en_US"), rows]


def brewery(ctx, names) -> int:
    text = source("brewing/BrewKind.java")
    families = {k: names(v) for k, v in re.findall(r"(\w+)\(\(\) -> ([\w.]+\.get\(\))\)", text.split("enum Family")[1].split(";")[0])}
    brews = []
    for name, color, ticks, family, ages, drink, rest in re.findall(
            r"([A-Z_]+)\(0x(\w+), (\d+), Family\.(\w+), (\w+), \(\) -> ([\w.]+\.get\(\)),\s*((?:ing\(\(\) -> [\w.]+(?:\(\))?, \d+\)[,\s]*)+)", text):
        needs = {names(item): int(n) for item, n in re.findall(r"ing\(\(\) -> ([\w.]+(?:\(\))?), (\d+)\)", rest)}
        brews.append({"id": name.lower(), "color": int(color, 16), "ticks": int(ticks), "ages": ages == "true", "drink": names(drink), "spirit": families[family],
                      "family": family.lower(), "needs": needs})
    assert len(brews) == 8 and all(b["needs"] for b in brews), brews
    text = source("brewing/Drinks.java")
    lists = {k: v for k, v in re.findall(r"List<MobEffectInstance> (\w+) = List\.of\((new MobEffectInstance\([^;]+)\);", text)}
    drinks = {}
    for item, strength, effects in re.findall(r"map\.put\(([\w.]+\.get\(\)), new Drink\((\d+), (.+?)\)\);", text):
        effects = lists.get(effects, effects)
        drinks[names(item)] = {"strength": int(strength), "effects": [[effect(e), int(t), int(a)] for e, t, a in re.findall(r"MobEffectInstance\(([\w.]+), (\d+), (\d+)\)", effects)]}
    assert len(drinks) == 13 and all(d["effects"] for d in drinks.values()), drinks
    text = source("registry/Pantry.java").split("Item smoked(")[1]
    smoked = {}
    for group, result in re.findall(r"List\.of\(([^)]*(?:\(\)[^)]*)*)\)\) \{\s*map\.put\(meat, ([\w.()]+)\);", text):
        smoked |= {names(i): f"{MOD}:{result.split('.')[0].lower()}" for i in group.split(",")}
    smoked |= {names(i): f"{MOD}:{r.split('.')[0].lower()}" for i, r in re.findall(r"map\.put\((\w+\.\w+(?:\.get\(\))?), ([\w.()]+)\);", text)}
    assert len(smoked) == 9 and all(v in ctx.items for v in smoked.values()), smoked
    write(ctx, "brewery", "BREWS: Braukessel (needs = Zutaten für drei Flaschen, ticks = Kochzeit; gärt im Fass in 24.000 Ticks zu drink, ages: reift dort weiter,\n"
          "// die Brennblase macht aus zwei Flaschen einer family in 600 Ticks einen spirit); DRINKS: Rausch und Wirkungen bei drei Sternen; SMOKED: Räucherkammer.",
          BREWS=brews, DRINKS=drinks, SMOKED=smoked)
    return len(brews)


def runes(ctx, names) -> int:
    text = source("rune/Rune.java")
    found = {}
    for name, color, kind, item in re.findall(r'^\s{4}([A-Z]+)\("[^"]+", 0x(\w+), Kind\.(\w+), \(\) -> ([\w.]+)\)', text, re.M):
        found[name.lower()] = {"stone": f"{MOD}:{name.lower()}_rune_stone", "color": int(color, 16), "kind": kind.lower(), "catalyst": names(item)}
    assert len(found) == 8 and all(r["stone"] in ctx.items for r in found.values()), found
    write(ctx, "rune", "Runen: stone wird in eine Nahkampfwaffe (weapon) oder ein Rüstungsteil (armor) gesetzt, kostet COST Stufen (je Punkt Runenkunde weniger, nie unter MIN_COST).",
          RUNES=found, COST=5, MIN_COST=2)
    return len(found)


def forge(ctx) -> int:
    from .items import Items
    items = Items(ctx)
    materials = {}
    for full, item in ctx.items.items():
        c = item["components"]
        weapon = any(m["type"].endswith("attack_damage") and m["amount"] > 0 for m in c.get("minecraft:attribute_modifiers", []) if m.get("slot") == "mainhand")
        armor = c.get("minecraft:equippable", {}).get("slot") in ("head", "chest", "legs", "feet")
        if "minecraft:repairable" in c and "minecraft:max_damage" in c and (weapon or armor):
            materials[full] = items.descriptors(c["minecraft:repairable"]["items"])
    text = source("smithing/ForgeQuality.java")
    keys = ("id", "damage", "armor", "toughness", "mining", "durability")
    grades = [dict(zip(keys, [name.lower(), *(float(v.strip(" f")) for v in values.split(","))]))
              for name, values in re.findall(r"(NONE|SOLID|FINE|MASTER|LEGENDARY)\(((?:[\d.]+f,\s*){4}[\d.]+f)", text)]
    assert len(grades) == 5, grades
    write(ctx, "forge", "Schmiedeamboss: MATERIALS = womit ein Stück geschmiedet wird (je Gang eines davon), GRADES = Güten (durability: Anteil mehr Haltbarkeit).",
          MATERIALS=materials, GRADES=grades)
    return len(materials)


def glass(ctx) -> int:
    text = source("glass/WindowPattern.java")
    patterns = [{"id": a.lower(), "ground": b.lower(), "figure": c.lower()} for a, b, c in re.findall(r"^\s{4}([A-Z]+)\(DyeColor\.(\w+), DyeColor\.(\w+)\)", text, re.M)]
    write(ctx, "glass", "Glasbank: je Muster aus einer Glasscheibe und zwei Farbstoffen (Grund und Motiv) BATCH Fenster je Griff.", PATTERNS=patterns, BATCH=4)
    return len(patterns)


def run(ctx) -> None:
    names = Names(ctx)
    counts = {"Gerichte": kitchen(ctx, names), "Sude": brewery(ctx, names), "Runen": runes(ctx, names), "Schmiedestücke": forge(ctx), "Fenster": glass(ctx)}
    ctx.report("Maschinen: " + ", ".join(f"{n} {k}" for k, n in counts.items()))
