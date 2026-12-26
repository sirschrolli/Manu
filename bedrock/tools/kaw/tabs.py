"""Welcher Gegenstand in welchem Kreativ-Reiter der Java-Mod liegt.

Der Export nennt die Reiter, aber (noch) nicht ihren Inhalt. Darum liest dieses Modul ihn aus dem Quelltext: Jede Anmeldung nennt ihren Reiter
entweder selbst (item("…", …, RESOURCE_TAB)) oder über eine Hilfsmethode der Klasse (gear("…") legt in EQUIPMENT_TAB) oder danach
(EQUIPMENT_TAB.add(STORM_TRIDENT)). Steht der Inhalt einmal im Export, wird der genommen."""
import re

from .common import ROOT

SOURCE = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar"
#: Listen im Quelltext -> Reiter (Reihenfolge der Listen wie in ModCreativeTabs)
LISTS = {
    "ModBlocks.BUILDING_TAB": "building", "ModItems.RESOURCE_TAB": "resources", "ModBlocks.RESOURCE_TAB": "resources",
    "ModBlocks.DRAGON_TAB": "dragons", "ModItems.DRAGON_TAB": "dragons", "ModItems.FARMING_TAB": "farming", "ModBlocks.FARMING_TAB": "farming",
    "ModBlocks.KINGDOM_TAB": "kingdom", "ModItems.KINGDOM_TAB": "kingdom", "ModItems.EQUIPMENT_TAB": "equipment", "ModBlocks.NATURE_TAB": "nature",
    "ModBlocks.SHADOW_TAB": "shadow_world", "VoidBlocks.TAB": "the_void", "AbyssBlocks.TAB": "the_abyss", "SeaBlocks.TAB": "the_sea",
    "FaeBlocks.TAB": "the_fae_realm", "FaeBlocks.EGGS": "the_fae_realm", "ForgeBlocks.TAB": "legends", "CreatorBlocks.TAB": "creation",
    "FishingItems.TAB": "fishing", "RelicItems.TAB": "relics", "Kitchen.TAB": "kitchen",
}
#: Formen eines Baustoffs, die unter einem Namen angemeldet werden
FORMS = ("", "_stairs", "_slab", "_wall", "_fence", "_fence_gate", "_door", "_trapdoor", "_button", "_pressure_plate", "_sign", "_wall_sign",
         "_wood", "_log", "_planks", "_leaves", "_sapling")
#: Anmeldungen, deren Namen erst beim Laden entstehen: Muster der Klasse -> Reiter
ELEMENTS = ("fire", "ice", "lightning", "nature", "earth", "water")
CLASSES = {"kaw.kitchen.DishItem": "kitchen", "kaw.accessory.AccessoryItem": "equipment", "kaw.fishing.FishItem": "fishing",
           "kaw.fishing.ModFishingRodItem": "fishing", "kaw.relic.TotemItem": "relics", "kaw.relic.PowerAppleItem": "relics",
           "kaw.fortune.TarotCardItem": "equipment", "kaw.item.DragonScaleArmorItem": "equipment", "kaw.magic.SpellTabletItem": "equipment",
           "kaw.item.SealShardItem": "dragons", "kaw.kitchen.RecipeCardItem": "kitchen", "kaw.rune.RuneStoneItem": "equipment",
           "kaw.fletching.CraftedArrowItem": "equipment", "kaw.knight.ThrowingWeaponItem": "equipment"}

#: Was der Leser nicht findet (Namen aus Aufzählungen, Reiter über Zwischenvariablen)
REST = ((r"(swordsman|archer|knight|captain|spearman|crossbowman|shieldbearer|man_at_arms|lancer|engineer|field_surgeon)_spawn_egg"
         r"|wanted_poster|captain_ring|parole|charter|shackles|room_key", "kingdom"),
        (r"\w+_dragon_egg", "dragons"),
        (r".*(shadow|moonsilver|nightsteel|abyssite|soul_|night_crystal|dusk|ash_snow|umbrer).*|glimmer_(moss|vines|moth_spawn_egg)|ghostcap|pale_grass"
         r"|moon_(fern|lantern|stag_spawn_egg)|star_blossom|(shade_stalker|crystal_crawler|night_wing)_spawn_egg", "shadow_world"),
        (r".*(kelpwood|coralwood|pearlwood|abysswood).*", "the_sea"),
        (r"hood|tabard|cloak", "equipment"), (r"stained_window|secret_shelf", "building"))
#: Gibt es in Java nur noch in alten Welten – nicht im Kreativ-Inventar
HIDDEN = re.compile(r"(fire|ice|lightning|nature|earth|water)_rune")


def _clean(text: str) -> str:
    text = re.sub(r"/\*.*?\*/", " ", text, flags=re.S)
    return re.sub(r"//[^\n]*", " ", text)


def _pieces(text: str):
    """Anweisungen (bis zum Strichpunkt oder zur schließenden Klammer eines Blocks) mit dem Text davor."""
    depth, start, quote = 0, 0, False
    for i, c in enumerate(text):
        if c == '"' and text[i - 1] != "\\":
            quote = not quote
        if quote:
            continue
        if c in "([":
            depth += 1
        elif c in ")]":
            depth -= 1
        elif c == ";" and depth <= 0:
            yield text[start:i + 1]
            start = i + 1


def _tabs_in(piece: str, name: str) -> list:
    found = []
    for owner, tab in re.findall(r"(?:\b(\w+)\.)?\b([A-Z_]*TAB|EGGS)\b", piece):
        key = f"{owner or name}.{tab}"
        if key in LISTS:
            found.append(key)
    return found


def _bodies(text: str):
    """(Name, Rumpf) aller statischen Methoden einer Klasse."""
    for m in re.finditer(r"\bstatic\s[^;={]*?\b(\w+)\s*\(([^;{]*?)\)\s*\{", text):
        depth, i = 1, m.end()
        while depth and i < len(text):
            depth += {"{": 1, "}": -1}.get(text[i], 0)
            i += 1
        yield m.group(1), text[m.end():i]


def read(ctx) -> dict:
    """Reiter -> Kennungen (ohne Namensraum) in der Reihenfolge der Java-Mod; ein Gegenstand kann in mehreren Reitern stehen."""
    if any(tab.get("items") for tab in ctx.tabs):
        return {tab["id"].split(":")[1]: [i.split(":")[1] for i in tab["items"]] for tab in ctx.tabs}
    ids = [i.split(":")[1] for i in ctx.items]
    known, order = set(ids), {name: i for i, name in enumerate(ids)}
    found = {key: set() for key in LISTS}
    texts = {f.stem: _clean(f.read_text(encoding="utf-8")) for f in sorted((SOURCE / "registry").glob("*.java"))}
    # Hilfsmethoden: welche Listen füllt ihr Rumpf, und hängen sie „_spawn_egg“ an? (auch über andere Hilfsmethoden)
    helpers, eggs, bodies = {}, set(), {}
    for name, text in texts.items():
        for method, body in _bodies(text):
            bodies.setdefault((name, method), []).append(body)
    for _ in range(4):
        for (name, method), parts in bodies.items():
            keys = helpers.setdefault((name, method), set())
            for body in parts:
                keys.update(_tabs_in(body, name))
                if '"_spawn_egg"' in body:
                    eggs.add((name, method))
                for owner, call in re.findall(r"(?:\b(\w+)\.)?\b(\w+)\s*\(", body):
                    keys |= helpers.get((owner or name, call), set())
    constants = {}

    def names_in(piece: str, egg: bool) -> set:
        out = set()
        for literal in re.findall(r'"([a-z0-9_]+)"', piece):
            if literal == "_spawn_egg":
                continue
            if literal.startswith("_"):
                out |= {i for i in ids if i.endswith(literal) and i[:-len(literal)] in ELEMENTS}
            else:
                out |= {literal + form for form in FORMS if literal + form in known}
                if literal.endswith("s") and literal[:-1] + "_stairs" in known:      # „red_roof_tiles“ -> „red_roof_tile_stairs“
                    out |= {literal[:-1] + form for form in FORMS if literal[:-1] + form in known}
                if egg and literal + "_spawn_egg" in known:
                    out.add(literal + "_spawn_egg")
        return out

    for name, text in texts.items():
        for method, body in _bodies(text):      # die Rümpfe der Hilfsmethoden selbst melden nichts an
            text = text.replace(body, "}") if (name, method) in helpers and method != "static" else text
        for piece in _pieces(text):
            calls = [(owner or name, call) for owner, call in re.findall(r"(?:\b(\w+)\.)?\b(\w+)\s*\(", piece)]
            names = names_in(piece, any(c in eggs for c in calls))
            keys = set(_tabs_in(piece, name))      # nennt die Anmeldung den Reiter selbst, zählt nur der
            if not keys:
                for call in calls:
                    keys |= helpers.get(call, set())
            m = re.search(r"\b([A-Z][A-Z0-9_]*)\s*=\s*[^=]", piece)
            if m and names:
                constants[name, m.group(1)] = names
            for key in keys:
                found[key] |= names
            for owner, tab, constant in re.findall(r"(?:\b(\w+)\.)?\b([A-Z_]*TAB)\.add\((\w+)\)", piece):
                key = f"{owner or name}.{tab}"
                if key in LISTS:
                    found[key] |= constants.get((name, constant), set())
    tabs = {tab["id"].split(":")[1]: [] for tab in ctx.tabs}
    placed = set()
    for key, tab in LISTS.items():
        for name in sorted(found[key], key=order.get):
            if name not in tabs[tab]:
                tabs[tab].append(name)
                placed.add(name)
    for name in ids:
        if name in placed:
            continue
        chain = ctx.items[f"kingdomsatwar:{name}"]["class"]
        tab = next((CLASSES[c] for c in chain if c in CLASSES), None) or next((t for pattern, t in REST if re.fullmatch(pattern, name)), None)
        if HIDDEN.fullmatch(name):
            tab = None
        if tab:
            tabs[tab].append(name)
            placed.add(name)
    tabs["_ohne"] = [name for name in ids if name not in placed]
    return tabs
