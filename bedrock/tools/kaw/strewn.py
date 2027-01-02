"""Truhen, in denen Karten liegen: Köhlereien, Muscheln, alte Wracks – und der Handel der Kartografen von Minecraft.

In Java nehmen unsere Köhlereien und Muscheln ihre Vorräte aus Minecrafts Truhen für verlassene Lager und Ozeanruinen, samt den Karten darin, die unsere Mod auf unsere
Bauwerke umlenkt (datagen/ModStructureTagsProvider). In Bedrock lässt sich eine solche Karte nicht umlenken: Sie zeigt auf ein Bauwerk von Minecraft, das unsere Welten
nicht bauen. Der Spieler lief ins Leere, und nach einem Herrenhaus sucht das Spiel so lange, dass der ganze Server steht (gemessen auf 1.26.71: 16 bis 21 Sekunden, wenn
jemand die geheime Truhe einer Köhlerei öffnet, 10 bis 16 Sekunden, sobald ein Dorfbewohner von Minecraft Kartograf wird).

Darum steht hier, was ein Köhler im Lager hat und was das Meer in eine Muschel spült: eigene Zusammenstellungen, so gewählt, dass im Mittel ähnlich viel darin liegt wie in
den Truhen der Java-Mod. Ausgedünnt werden sie wie jede unserer Truhen (loot.py), die Karten sind unsere (maps.py). Dieselben Truhen gelten auch unter den Namen, unter
denen Minecraft solche Karten verteilt (`write`): So ist auch sicher, wer in einer alten Welt ein Wrack öffnet, einen Kartografen trifft oder „/loot“ benutzt."""
from .common import MOD


def pool(rolls, *rows) -> dict:
    """Ein Griff: Zeilen aus (Kennung, Gewicht, Anzahl oder (von, bis), Weiteres wie in Java); None: nichts."""
    entries = []
    for name, weight, *more in rows:
        if name is None:
            entries.append({"type": "minecraft:empty", "weight": weight})
            continue
        count, *others = more or (1,)
        low, high = count if isinstance(count, tuple) else (count, count)
        entries.append({"type": "minecraft:item", "name": name if ":" in name else f"minecraft:{name}", "weight": weight,
                        "modifier": [{"type": "minecraft:set_count", "count": {"min": low, "max": high}}, *others]})
    low, high = rolls if isinstance(rolls, tuple) else (rolls, rolls)
    return {"rolls": {"min": low, "max": high}, "entries": entries}


MAGIC = {"type": "minecraft:enchant_randomly", "options": "#minecraft:on_random_loot"}
#: Unsere Karten (maps.py). Die Schatzkarte mit dem roten X fällt nie weg: Sie ist erst der Weg zu einem Schatz (LeanLootModifier.needed)
CHART, TREASURE = f"{MOD}:map_", f"{MOD}:map_treasure"
FAR = ("silent_cathedral", "trial_arena", "aqueduct", "caravanserai", "serpent_temple", "clam_field", "robber_castle")


def brew(name: str) -> tuple:
    return "potion", 1, 1, {"type": "minecraft:set_potion", "id": f"minecraft:{name}"}


#: In jeder fünften Muschel liegt, was ein Nautilus einmal trug: von hundert elf aus Kupfer, fünf aus Eisen, drei aus Gold und einer aus Diamant
HARNESS = pool(1, ("copper_nautilus_armor", 11), ("iron_nautilus_armor", 5), ("golden_nautilus_armor", 3), ("diamond_nautilus_armor", 1), (None, 80))

#: Truhe -> was außer dem darin liegt, was die Java-Mod selbst nennt (Münzen, Holzkohle, Prismarin)
STREWN = {
    "chests/site/charcoal_camp": [
        # von der Jagd
        pool((2, 3), ("arrow", 3, 4), ("bone", 3, (2, 4)), ("leather", 3, (1, 4)), ("rabbit_hide", 3, (1, 4)), ("lead", 3, (1, 3)), ("fishing_rod", 3), ("saddle", 3), ("bow", 2)),
        # am Feuer (der Wegkompass gilt als kostbar und fällt öfter weg, in Java ist er beim Ausdünnen noch ein gewöhnlicher Kompass: darum doppelt)
        pool(3, ("flint_and_steel", 1), ("white_candle", 1, (1, 3)), ("gunpowder", 1, (2, 4)), ("glass_bottle", 1, (1, 4)), ("cobweb", 1), ("bundle", 1), ("map", 2, (1, 2)),
             (f"{MOD}:waystone_compass", 2)),
        # Werkzeug und Kupferzeug
        pool(2, *((name, 1) for name in ("bucket", "shears", "spyglass", "copper_axe", "copper_sword", "copper_spear", "copper_chestplate", "copper_leggings", "copper_boots")), (None, 1)),
        # der Weg zur nächsten Köhlerei
        pool(1, (f"{CHART}charcoal_camp", 1)),
    ],
    "chests/site/charcoal_camp_secret": [
        pool(2, *map(brew, ("healing", "swiftness", "leaping", "night_vision")), (None, 1)),
        pool(5, ("gold_ingot", 1, (1, 2)), ("copper_ingot", 1, (1, 2)), ("iron_ingot", 1), ("map", 1)),
        pool(1, ("diamond", 2), (None, 3)),
        pool(1, ("iron_axe", 1), ("iron_spear", 1), ("iron_leggings", 1), ("iron_boots", 1), (None, 4)),
        pool(1, *((CHART + name, 1) for name in FAR)),
    ],
    "chests/site/clam_big": [
        pool((3, 7), ("coal", 3, (1, 4)), ("wheat", 3, (2, 3)), ("gold_nugget", 3, (1, 3)), (None, 1)),
        pool(1, ("stone_spear", 6), ("emerald", 3), (None, 11)),
        pool(1, (TREASURE, 43), ("fishing_rod", 22, 1, MAGIC), ("book", 22, 1, MAGIC), ("golden_apple", 4), ("golden_helmet", 5), ("leather_chestplate", 4)),
        HARNESS,
    ],
    "chests/site/clam_small": [
        pool((3, 7), ("coal", 2, (1, 4)), ("wheat", 2, (2, 3)), ("rotten_flesh", 1), (None, 1)),
        pool(1, ("stone_axe", 2), ("stone_spear", 2), ("emerald", 1), (None, 1)),
        pool(1, (TREASURE, 42), ("fishing_rod", 42, 1, MAGIC), ("golden_helmet", 8), ("leather_chestplate", 8)),
        HARNESS,
    ],
}
#: Ein altes Wrack, dessen Kapitän Karten zeichnete (nur in Land aus der Zeit vor dem Addon)
WRECK = [pool(1, (TREASURE, 1)), pool(3, ("paper", 6, (2, 9)), ("feather", 3, (1, 5)), ("book", 2, (1, 4)), ("clock", 1), (f"{MOD}:waystone_compass", 1))]

#: Truhen von Minecraft, in denen Karten zu seinen Bauwerken liegen -> unsere Truhe, die dort gilt. Keine eigene Tabelle darf sie nennen: Sie zöge sich selbst.
CHARTED = {"chests/abandoned_camp_common_chest": "chests/site/charcoal_camp", "chests/abandoned_camp_secret_chest": "chests/site/charcoal_camp_secret",
           "chests/underwater_ruin_big": "chests/site/clam_big", "chests/underwater_ruin_small": "chests/site/clam_small", "chests/shipwreck": None}


def spelled_out(path: str, java: dict) -> dict:
    """Eine Java-Tabelle; wo sie auf eine solche Truhe von Minecraft verweist, steht unser Inhalt."""
    pools = []
    for found in java.get("pools", []):
        borrowed = any(entry["type"] == "minecraft:loot_table" and isinstance(entry["value"], str) and entry["value"].removeprefix("minecraft:") in CHARTED for entry in found["entries"])
        pools += STREWN[path] if borrowed else [found]
    return {**java, "pools": pools}


# ------------------------------------------------------------------------------------------------ Kartografen
def offer(wants: tuple, gives: tuple, learns: int) -> dict:
    """Ein Angebot: (Kennung, Anzahl) gegen (Kennung, Anzahl); `learns`: was der Händler dabei lernt."""
    side = lambda name, count: {"item": name if ":" in name else f"minecraft:{name}", "quantity": count}  # noqa: E731
    return {"wants": [side(*wants)], "gives": [side(*gives)], "trader_exp": learns, "max_uses": 8, "reward_exp": True}


#: Was die Kartografen von Minecraft führen, Stufe für Stufe: (nötige Erfahrung, Angebote). Es gibt sie nur noch in Dörfern aus der Zeit vor dem Addon – und zwei Ticks
#: lang, wenn einer aus dem Ei schlüpft oder geheilt wird: Dann verwandelt ihn town/infection.js, doch ausgewürfelt hat das Spiel seine Waren da schon. Ohne diese
#: Tabellen stünde es trotz der Verwandlung (gemessen 19 bis 22 Sekunden, tests/karten.js). Sie kaufen, was man zum Zeichnen braucht; ihre Karten führen zu uns.
CARTOGRAPHER = [
    (0, [offer(("paper", 20), ("emerald", 1), 2), offer(("emerald", 6), ("empty_map", 1), 2)]),
    (10, [offer(("ink_sac", 8), ("emerald", 1), 8), offer(("emerald", 9), (f"{CHART}village", 1), 8)]),
    (70, [offer(("emerald", 12), (f"{CHART}serpent_temple", 1), 12), offer(("emerald", 12), (f"{CHART}trial_arena", 1), 12)]),
    (150, [offer(("emerald", 6), ("frame", 1), 15), offer(("emerald", 10), (f"{MOD}:waystone_compass", 1), 15)]),
    (250, [offer(("emerald", 16), (f"{CHART}robber_castle", 1), 20), offer(("emerald", 5), ("spyglass", 1), 20)]),
]


def cartographers() -> dict:
    """Handelstabelle -> Inhalt: der heutige Dorfbewohner und der aus frühen Fassungen von Minecraft (der lernt nicht)."""
    plain = lambda trade: {k: trade[k] for k in ("wants", "gives")}  # noqa: E731
    return {
        "economy_trades/cartographer_trades": {"tiers": [{"total_exp_required": need, "groups": [{"num_to_select": len(trades), "trades": trades}]} for need, trades in CARTOGRAPHER]},
        "cartographer_trades": {"tiers": [{"trades": [plain(trade) for trade in trades]} for _, trades in CARTOGRAPHER]},
    }


def write(loot, table) -> None:
    """Legt unsere Truhen und unseren Handel auch unter Minecrafts Namen. `table(pfad, griffe)` macht aus Griffen in Java-Form die fertigen (loot.py)."""
    for path, ours in CHARTED.items():
        loot.write(path, [{"rolls": 1, "entries": [{"type": "loot_table", "name": f"loot_tables/{ours}.json"}]}] if ours else table(path, WRECK))
    for name, trades in cartographers().items():
        loot.ctx.write("bp", f"trading/{name}.json", trades)
