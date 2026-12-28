"""Die beiden Dinge aus Java 1.1, die der Export der Java-Mod (export/werte.tar.xz, 22.12.) noch nicht kennt: das Fassschloss und das Leere verzauberte Buch. Bilder, Rezepte und Texte stehen
schon in der Java-Mod; hier fehlt nur, was für ein Gegenstand es ist (registry/Locks.java).

Das leere Buch erklärt sich in Bedrock anders: Dessen Werkbank sieht Verzauberungen nicht, also schreibt man ab, indem man es benutzt (scripts/craft/copying.js)."""
LORE = {"color": "#A0A0A0", "italic": False}


def fill(d) -> None:
    lines = lambda name: [{"translate": f"lore.kingdomsatwar.{name}.{i}", **LORE} for i in (1, 2)]  # noqa: E731
    d.new("barrel_lock", "Fassschloss", "Barrel Lock", {"minecraft:max_stack_size": 16, "minecraft:lore": lines("barrel_lock")},
          kind=["kaw.lock.BarrelLockItem"], tooltip=lines("barrel_lock"), tab="kingdom", after="gold_coin")
    d.new("blank_enchanted_book", "Leeres verzaubertes Buch", "Blank Enchanted Book",
          {"minecraft:max_stack_size": 16, "minecraft:rarity": "uncommon", "minecraft:enchantment_glint_override": True, "minecraft:lore": lines("blank_enchanted_book")},
          kind=["kaw.enchant.BlankBookItem"], tooltip=lines("blank_enchanted_book"), tab="kingdom", after="barrel_lock")
    d.text("lore.kingdomsatwar.barrel_lock.1", "An einem Fass benutzen, dann vier Ziffern wählen", "Use it on a barrel, then choose four digits")
    d.text("lore.kingdomsatwar.blank_enchanted_book.2", "Rechtsklick: Reparatur abschreiben – mit einem Reparatur-Buch und sieben Erfahrungsfläschchen",
           "Right-click: copy Mending onto it – with a Mending book and seven bottles o' enchanting")
