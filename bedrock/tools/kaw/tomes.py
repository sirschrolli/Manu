"""Zauberbücher im Kreativ-Inventar: für jede Verzauberung der Mod und jede Stufe eines, mit Namen und Beschreibung, in einer eigenen Gruppe. In Java macht das Spiel das
von selbst. Bedrock kennt keine eigenen Verzauberungen; welche in einem Buch steckt, merkt sich dort der Gegenstand (craft/enchant.js) – und so einer lässt sich nicht ins
Kreativ-Inventar legen. Darum liegt dort je Verzauberung und Stufe ein eigener Gegenstand (`book_dragonslayer_3`), und im Gepäck wird er sofort zum richtigen Buch
(craft/stamps.js). Das leere Buch, das sich irgendeine Verzauberung aussucht, steht nicht mehr dort."""
import json

from .common import MOD
from .itemtext import wrap

STEP = 13
GROUP, TOME = f"{MOD}:group.enchanted_books", f"{MOD}:enchanted_tome"
NAMES = {"de_DE": "Verzaubertes Buch", "en_US": "Enchanted Book"}
ROMAN = ("", "I", "II", "III", "IV", "V")


def books(ctx) -> list:
    """[(Kennung ohne Namensraum, Verzauberung, Stufe, höchste Stufe)], die Flüche zuletzt."""
    java = ctx.data("enchantment")
    order = sorted(java, key=lambda name: (name.endswith("_curse"), ctx.name(f"enchantment.{MOD}.{name}")))
    return [(f"book_{name}_{level}", name, level, java[name]["max_level"]) for name in order for level in range(1, java[name]["max_level"] + 1)]


def run(ctx) -> None:
    found = books(ctx)
    icon = ctx.item_texture("enchanted_tome", "textures/kaw/item/enchanted_tome")
    for item, name, level, most in found:
        texts, plain = [], []
        for code, book in NAMES.items():
            magic = ctx.name(f"enchantment.{MOD}.{name}", code) + (f" {ROMAN[level]}" if most > 1 else "")
            about = "".join(f"\\n§8{line}" for line in wrap(ctx.name(f"enchantment.{MOD}.{name}.desc", code)))
            texts.append(f"{book}\\n{'§c' if name.endswith('_curse') else '§7'}{magic}{about}")
            plain.append(f"{book}: {magic}")
        ctx.text(f"tip.{MOD}:{item}", *texts)
        ctx.text(f"item.{MOD}:{item}", *plain)
        ctx.write("bp", f"items/{item}.json", {"format_version": "1.26.70", "minecraft:item": {
            "description": {"identifier": f"{MOD}:{item}", "menu_category": {"category": "equipment"}},
            "components": {"minecraft:display_name": {"value": f"tip.{MOD}:{item}"}, "minecraft:icon": {"textures": {"default": icon}}, "minecraft:max_stack_size": 1, "minecraft:rarity": "rare",
                           "minecraft:glint": True}}})
    # Das leere Buch gibt es weiter (Beute, Händler und alte Welten), nur nicht mehr im Kreativ-Inventar
    empty = json.loads((ctx.bp / "items/enchanted_tome.json").read_text(encoding="utf-8"))
    empty["minecraft:item"]["description"]["menu_category"] = {"category": "none"}
    ctx.rewrite("bp", "items/enchanted_tome.json", empty)
    ctx.text(GROUP, "Kingdoms at War: Verzauberte Bücher", "Kingdoms at War: Enchanted Books")
    for category in ctx.catalog:
        category["groups"] = [g for g in category["groups"] if g["group_identifier"]["name"] != GROUP]
        for group in category["groups"]:
            group["items"] = [i for i in group["items"] if i != TOME]
    shelf = [c for c in ctx.catalog if c["category_name"] == "equipment"][-1]["groups"]
    place = next((i for i, g in enumerate(shelf) if g["group_identifier"]["name"] == f"{MOD}:group.magic"), len(shelf) - 1) + 1
    shelf.insert(place, {"group_identifier": {"icon": f"{MOD}:{found[0][0]}", "name": GROUP}, "items": [f"{MOD}:{item}" for item, *_ in found]})
    ctx.report(f"{len(found)} Bücher für {len({name for _, name, *_ in found})} Verzauberungen")
