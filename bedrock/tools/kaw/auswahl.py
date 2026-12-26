"""Was man im Kreativ-Inventar aussuchen kann, obwohl es erst durch Angaben am Stück entsteht: jeder Bauplan (Gebäude und Entwurf) und jede Rezeptkarte.

In den Reitern der Java-Mod liegen sie als Stapel mit Angaben. Bedrock kennt in seinem Kreativ-Inventar nur Kennungen. Darum steht dort für jeden Eintrag ein
Stellvertreter (menu_plan_house_4, menu_card_goulash): Er heißt und sieht aus wie das Stück, für das er steht, und wird dazu, sobald ein Spieler ihn hat
(scripts/craft/stamps.js: filled). Sonst kommt er nirgends vor, weder in Beute noch in Rezepten."""
import json
import re
import tarfile

from .common import BEDROCK, MOD
from .itemtext import wrap
from .town import ARCHIVE, RETIRED

STEP = 91       # nach allem, was Gegenstände auflistet: Stellvertreter gehören in keine andere Liste
#: Gruppe -> (hinter welcher sie steht, das unbeschriebene Stück, deutsch, englisch)
GROUPS = {"blueprints": ("kingdom", "blueprint", "Baupläne", "Blueprints"), "recipe_cards": ("kitchen", "recipe_card", "Rezeptkarten", "Recipe Cards")}
CODES = ("de_DE", "en_US")


def text(ctx, code: str, key: str, *values) -> str:
    """Ein Text der Java-Mod, Platzhalter der Reihe nach gefüllt."""
    found = ctx.name(key, code)
    assert found, f"Text fehlt: {key}"
    for value in values:
        found = found.replace("%s", str(value), 1)
    return found


def plans() -> list:
    """[(Gebäude, Entwurf, der wievielte, von wie vielen)] in der Reihenfolge der Java-Mod (town/types.js nennt die Gebäude in derselben)."""
    source = (BEDROCK / "bp/scripts/town/types.js").read_text(encoding="utf-8").split("export const BUILDINGS = {")[1].split("\n};")[0]
    with tarfile.open(ARCHIVE) as tar:
        drawn = [m.groups() for m in (re.fullmatch(r"plans/(\w+?)_(\d+)\.json", name) for name in tar.getnames()) if m]
    out = []
    for kind in re.findall(r"^  (\w+): \{", source, re.M):
        numbers = sorted(int(n) for k, n in drawn if k == kind and int(n) >= RETIRED.get(kind, 0))
        out += [(kind, n, i + 1, len(numbers)) for i, n in enumerate(numbers)]
    return out


def dishes(ctx) -> list:
    """Die Gerichte, die man erst von einer Karte lernt."""
    source = (ctx.bp / "scripts/data/recipes_kitchen.js").read_text(encoding="utf-8")
    return [d for d in json.loads(source.split("export const DISHES = ")[1].split("\n];")[0] + "]") if not d.get("known")]


def run(ctx) -> None:
    entries = {key: [] for key in GROUPS}

    def add(group: str, name: str, words, components: dict) -> None:
        """`words`: je Sprache Name und Zeile darunter."""
        full = f"{MOD}:{name}"
        ctx.text(f"item.{full}", *(title for title, _ in words))
        ctx.text(f"tip.{full}", *("\\n".join([title, *(wrap(line) if line else [])]) for title, line in words))
        picture = json.loads((ctx.bp / f"items/{GROUPS[group][1]}.json").read_text(encoding="utf-8"))
        ctx.write("bp", f"items/{name}.json", {"format_version": picture["format_version"], "minecraft:item": {
            "description": {"identifier": full, "menu_category": {"category": "items"}},
            "components": {"minecraft:display_name": {"value": f"tip.{full}"}, "minecraft:icon": picture["minecraft:item"]["components"]["minecraft:icon"],
                           "minecraft:max_stack_size": 1, **components}}})
        entries[group].append(full)

    for kind, n, at, of in plans():
        words, lore = [], f"item.{MOD}.blueprint."
        for code in CODES:
            design, castle = f"building.{MOD}.{kind}.design.{n}", kind == "castle"
            title = text(ctx, code, lore + "castle.piece", text(ctx, code, design)) if castle else text(ctx, code, lore + "of", text(ctx, code, f"building.{MOD}.{kind}"))
            words.append((title, "§7" + text(ctx, code, lore + ("castle.design" if castle else "design"), text(ctx, code, design), at, of) if of > 1 else ""))
        add("blueprints", f"menu_plan_{kind}_{n}", words, {"minecraft:rarity": "uncommon"})
    for dish in dishes(ctx):
        key = f"item.{MOD}.recipe_card."
        add("recipe_cards", f"menu_card_{dish['id']}", [(text(ctx, code, key + "named", text(ctx, code, f"item.{MOD}.{dish['id']}")), "§7" + text(
            ctx, code, key + "where", text(ctx, code, f"kitchen.{MOD}.station.{dish['station']}"), text(ctx, code, f"kitchen.{MOD}.world.{dish['world']}"))) for code in CODES], {})

    for key, (behind, plain, de, en) in GROUPS.items():
        # Das unbeschriebene Stück (irgendein Rezept, der erste Entwurf) gibt es weiter, nur nicht mehr im Kreativ-Inventar: In Java liegt es dort auch nicht
        empty = json.loads((ctx.bp / f"items/{plain}.json").read_text(encoding="utf-8"))
        empty["minecraft:item"]["description"]["menu_category"] = {"category": "none"}
        ctx.rewrite("bp", f"items/{plain}.json", empty)
        name = f"{MOD}:group.{key}"
        ctx.text(name, f"Kingdoms at War: {de}", f"Kingdoms at War: {en}")
        for category in ctx.catalog:
            category["groups"] = [g for g in category["groups"] if g["group_identifier"]["name"] != name]     # (aus dem Grundpaket)
            for group in category["groups"]:
                group["items"] = [i for i in group["items"] if i != f"{MOD}:{plain}"]
        place, at = next((c["groups"], i + 1) for c in reversed(ctx.catalog) if c["category_name"] == "items"
                         for i, g in enumerate(c["groups"]) if g["group_identifier"]["name"] == f"{MOD}:group.{behind}")
        place.insert(at, {"group_identifier": {"icon": entries[key][0], "name": name}, "items": entries[key]})
    ctx.report(f"{len(entries['blueprints'])} Baupläne und {len(entries['recipe_cards'])} Rezeptkarten einzeln im Kreativ-Inventar")
