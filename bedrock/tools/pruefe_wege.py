"""Ist alles zu bekommen?  pruefe_wege.py ZIEL [--weg kennung,…] [--java ORDNER] [--schwach]

Geht jeden Gegenstand und jeden Block eines gebauten Pakets durch und sucht einen Weg im Überleben, der von vorn bis hinten zu gehen ist:
  Welt      Bauwerke, die der Weltplan wirklich setzt (world/generated), Features, das Land der eigenen Welten, von Scripts Gesetztes – abgebaut mit der Hand
  Beute     Tabellen, die jemand würfelt: Truhen in gesetzten Bauwerken, Wesen, die erscheinen, Blöcke, Scripts
  Handel    Läden, deren Händler es gibt; Scripts, die etwas hergeben; Rezepte und Maschinen (pruefe_rezepte.py), deren Zutaten man bekommt
Jede Voraussetzung muss selbst erreichbar sein – auch die Welt, in der etwas liegt (WELTEN: was ihr Tor verlangt). Kreise fallen dadurch von selbst auf.

Dazu die Gegenrichtung: Tabellen, Händler und Scripts, die etwas nennen, das es nicht gibt, und Tabellen, die niemand würfelt.
--weg nennt den Weg zu einer Kennung Schritt für Schritt, --java zu jeder Lücke die Stellen der Java-Mod, --schwach auch Wege, die nur vermutet sind.
Was mit Absicht nicht zu bekommen ist, steht mit Grund in NIE. Endet mit 1, wenn etwas fehlt."""
from __future__ import annotations

import argparse
import json
import re
import sys
from collections import defaultdict
from functools import lru_cache
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
from kaw_scripts import Scripts  # noqa: E402
from kaw.structures import read_sites  # noqa: E402
from pruefe_rezepte import MOD, NEVER, Pack, js_const, load  # noqa: E402

ELEMENTS = ("fire", "ice", "lightning", "nature", "earth", "water")
#: Was das Tor einer Welt verlangt (worlds/gates.js, story/seal.js): jede Zeile eine Voraussetzung, darin mehrere Möglichkeiten
WELTEN = {
    "overworld": [], "nether": [], "end": [], "mirror": [],
    "fae": [[MOD + "fae_dust"], [MOD + "moonstone_bricks"]],
    "shadow": [[f"{MOD}{e}_seal_shard"] for e in ELEMENTS],
    "void": [[MOD + "shadow_heart"]],
    "abyss": [["@welt/void"], ["@wesen/kingdomsatwar:shattered_king", MOD + "rift_key"]],
    "urmeer": [["minecraft:heart_of_the_sea"]],
}
#: Welche Welt ein Script unter worlds/ baut (flora.js, ores.js, wild.js: alle)
LAND = {"fae": "fae", "shadow": "shadow", "void": "void", "abyss": "abyss", "urmeer": "urmeer"}
GIVES = re.compile(r"new ItemStack\(|\b(?:spawnItem|addItem|setItem|give|hand|leave|drop\w*|gift|reward|present|spill|bring|loot)\(")
SETS = re.compile(r"\b(?:setType|setPermutation|setBlock\w*|resolve|fillBlocks|set|put|place|block|own)\(|\b(?:setblock|fill) ")
SPAWNS = re.compile(r"\b(?:spawn(?!Item|Xp|Particle)\w*|summon\w*|call\w*|arrive)\(")
NOT = re.compile(r"(?:[!=]==?|\bcase|\bincludes\(|\bstartsWith\(|\bendsWith\()\s*$")


#: Wege, die sich nicht von selbst verraten: (Muster, Voraussetzungen, Script, was dort stehen muss, wie). Verschwindet die Stelle, ist auch der Weg fort.
WEGE = [
    (r"aetherit_staff_\w+", [[MOD + "aetherit_staff"]], "magic/staff.js", "nameFor = (rank, spell)", "der Stab steigt auf und lernt Zauber"),
    (r"may_punch|stick_bread|candy_apple|candied_almonds", [["@ort/village_timber", "@ort/village_clay", "@ort/village_nordic"]], "events/festival.js", "hand(player, new ItemStack(item, amount))", "Leckerei auf dem Dorffest"),
    (r"caravan_casket", [["@wesen/kingdomsatwar:bandit_captain"]], "story/chains.js", "spawnItem(new ItemStack(next.item", "Auftragskette „Die Karawane“"),
    (r"(?:army|robber|r\d+|eisenmark|rabenstein|dornfels|silberau)_banner", [["@ort/realm_castle"]], "war/realm/castle.js", "bannerStack(realm.design)", "Reichsbanner einer eroberten Burg; an Burgen und Türmen abzunehmen"),
    (r"@wesen/kingdomsatwar:(?:archer|captain|crossbowman|engineer|field_surgeon|lancer|man_at_arms|shieldbearer|spearman|swordsman|knight)", [], "war/army/men.js", "spawnEntity(`kingdomsatwar:${me.t}`", "Soldat im Dienst"),
    (r"@wesen/kingdomsatwar:(?:ballista|battering_ram|catapult|siege_tower|trebuchet)", [], "war/siege/kits.js", "spawnEntity(type.entity", "aus dem Bausatz"),
    # die Schlüssel zu den Welten: hier zählt, wo der Drache haust
    *[(f"@wesen/kingdomsatwar:{e}_dragon_boss", [[f"@ort/{e}_dragon_lair"]], "boss/lairs.js", "summonBoss(", "erwacht in seinem Nest") for e in ELEMENTS],
    *[(f"{e}_seal_shard", [[f"@wesen/kingdomsatwar:{e}_dragon_boss"]], "boss/dragons/common.js", "_seal_shard`", "Siegelscherbe des besiegten Drachen") for e in ELEMENTS],
    (r"@wesen/kingdomsatwar:shadow_dragon_boss", [["@ort/shadow_citadel"]], "boss/lairs.js", "summonBoss(", "Nyxar auf seinem Thron"),
    (r"shadow_heart", [["@wesen/kingdomsatwar:shadow_dragon_boss"]], "boss/dragons/nyxar.js", "shadow_heart", "Nyxars Herz"),
]
#: Tabellen, deren Namen ein Script ganz aus Bausteinen zusammensetzt: (Muster, Voraussetzungen, Script, was dort stehen muss)
TAFELN = [
    (r"chests/site/dungeon_(?:room|treasure|secret|vault|locked)/\w+", [["@ort/dungeon"]], "dungeon/loot.js", "chests/site/${kind}/${theme}_${depth}"),
    (r"chests/site/expedition_\w+", [["@welt/overworld"]], "events/expedition/index.js", "chests/site/${name}"),
    (r"kingdomsatwar/trade/\w+", [["@welt/overworld"]], "core/trade.js", "kingdomsatwar/trade/${more.l}"),
]
#: Wo ein Händler zu Hause ist, wenn nicht in der Oberwelt
HEIMAT = {"mermaid": "urmeer", "umbrer": "shadow"}
#: Wofür nur die Wege oben gelten (und Tabellen, Rezepte): Ein Script nennt sie auch, sagt aber nicht, was man dafür schon erreicht haben muss
STRENG = re.compile(r"(?:\w+_seal_shard|shadow_heart|rift_key|fae_dust|moonstone_bricks)|@wesen/kingdomsatwar:\w+_dragon_boss")
#: Mit Absicht nicht zu bekommen: Muster -> Grund
NIE = {
    r"outfit": "zeigt nur, was jemand trägt (items/outfit.js)",
    r"brew_must": "Grundform; im Spiel heißt jeder Sud (brew_must_ale …)",
    r"clay_tablet": "Grundform; gefunden werden clay_tablet_1 bis _6",
    r"charter": "hält nur der Gesandte in der Hand, auch in Java",
    r"lance_(?:army|black|blue|green|purple|red|white|yellow|eisenmark|rabenstein|dornfels|silberau)": "tragen nur Ritter; der Spieler hat knight_lance",
    r"shield_army": "tragen nur die eigenen Soldaten",
    r"shield_(?:r\d+|eisenmark|rabenstein|dornfels|silberau)": "tragen nur die Krieger der Reiche (wer eine Burg erobert, nimmt ihr Banner mit)",
    r"\w+_spawn_egg": "gibt es nur im Kreativmodus, auch in Java",
    r"(?:fire|ice|lightning|nature|earth|water)_rune": "Runen früherer Fassungen, auch in Java nirgends mehr zu finden",
}
#: Beutetabellen von Minecraft, die Bauwerke und Scripts nennen (auf dem Server nachgesehen)
VANILLA = re.compile(r"chests/(?:bastion_(?:bridge|hoglin_stable|other|treasure)|trial_chambers/(?:reward(?:_ominous)?|supply)|desert_pyramid|jungle_temple|ancient_city"
                     r"|ruined_portal|woodland_mansion|igloo_chest|abandoned_mineshaft|nether_bridge|shipwrecksupply|shipwrecktreasure|buriedtreasure"
                     r"|pillager_outpost|simple_dungeon|end_city_treasure)|gameplay/fishing/(?:junk|fish|treasure)"
                     r"|entities/(?:(?:cold|warm)_ocean_ruins|desert_pyramid|trail_ruins)_brushable_block(?:_common|_rare)?|pots/trial_chambers/corridor"
                     r"|spawners/(?:ominous/)?trial_chamber/(?:consumables|key|items_to_drop_when_ominous)")
#: Tabellen, die niemand würfelt, und warum das stimmt
UNGENUTZT = {
    r"gameplay/monster_coins": "mobs/spoils.js würfelt die Münze selbst",
    r"entities/village_ghost": "leer",
    r"equipment/\w+": "Rüstzeug der Soldaten, das Scripts anlegen",
    r"entities/illusioner": "der Gaukler kommt auch in Java nur aus dem Ei",
    r"chests/(?:abandoned_camp_(?:common|secret)_chest|underwater_ruin_(?:big|small)|shipwreck)": "gelten statt der gleichnamigen von Minecraft (tools/kaw/strewn.py)",
}


@lru_cache(None)
def template(text: str):
    """Eine Vorlage (`kingdomsatwar:${art}_trophy`) als Muster und wie viel davon feststeht."""
    out, fixed, i = "", "", 0
    while i < len(text):
        if text.startswith("${", i):
            depth, i = 1, i + 2
            while depth and i < len(text):
                depth += (text[i] == "{") - (text[i] == "}")
                i += 1
            out += r"[\w./-]+"
        else:
            out, fixed, i = out + re.escape(text[i]), fixed + text[i], i + 1
    return re.compile(out + "$"), fixed


class Ways(Pack):
    def __init__(self, out):
        super().__init__(out)
        self.rules = []                                     # (Ziel, [[Möglichkeit, …], …], Beschreibung)
        self.weak = defaultdict(set)
        self.gone = []                                      # Genanntes, das es nicht gibt
        self.asked = {}                                     # Tabelle -> wer sie würfeln will
        self.code = Scripts(self.bp / "scripts")
        self.entities = {}
        for file in (self.bp / "entities").glob("*.json"):
            entity = load(file)["minecraft:entity"]
            self.entities[entity["description"]["identifier"]] = file.read_text("utf-8")
        self.loot = self.tables()

    def add(self, goal, needs, how):
        self.rules.append((goal, needs, how))

    # ------------------------------------------------------------------------------------------------ Welt
    def placed(self, file, need, how):
        """Was in einem gesetzten Bauwerk steht: Blöcke, Truhen, Wesen."""
        raw = file.read_bytes()
        for name in set(re.findall(rb"kingdomsatwar:[a-z0-9_]+", raw)):
            name = name.decode()
            if name in self.blocks:
                self.add("@block/" + name, need, how)
            elif name in self.entities:
                self.add("@wesen/" + name, need, how)
        for table in set(re.findall(rb"loot_tables/([\w/.-]+)\.json", raw)):
            self.add("@tabelle/" + table.decode(), need, how)
            self.asked.setdefault(table.decode(), how)

    def world_plan(self):
        rules = js_const(self.bp / "scripts/world/generated/rules.js", "RULES")
        sites = read_sites((self.bp / "scripts/world/generated/sites.js").read_text(encoding="utf-8"))
        # (Truhen in den Loren und Booten der Bauwerke: In der Tabelle stehen die Bewohner als Text, den `Scripts` nicht liest)
        for table in sorted(set(re.findall(r'"loot": "([\w/.-]+)"', json.dumps(sites)))):
            self.add("@tabelle/" + table, [], "Fahrzeug in einem Bauwerk")
        planned = {name for w in rules["worlds"].values() for _, names in w["biomes"].values() for name in names if isinstance(name, str)} | set(rules["alone"])
        for w in rules["worlds"].values():
            for part in ("deep", "shore"):
                planned |= {n for n in re.findall(r"[a-z_]+", json.dumps(w.get(part)))}
        for name, needs in WELTEN.items():
            self.add("@welt/" + name, needs, "Tor" if needs else "von Anfang an")
        files = defaultdict(list)
        root = self.bp / "structures/kaw"
        variants = {v["name"] for site in sites.values() for v in site["variants"]}
        for file in root.rglob("*.mcstructure"):
            name = re.sub(r"_\d+$", "", file.relative_to(root).as_posix()[:-12])
            while name not in variants and name.rpartition("/")[0] in variants:       # die Häuser eines Dorfs: <dorf>/<teil>_<n>
                name = name.rpartition("/")[0]
            files[name].append(file)
        self.idle, self.gone = [], getattr(self, "gone", [])
        whole = [file for name in [n for n in files if n.startswith("gen/")] for file in files.pop(name)]
        used = set()
        self.generated(whole, sites)
        for name, site in sites.items():
            how = f"Bauwerk {name}"
            if name in planned or self.said(name):
                self.add("@ort/" + name, [["@welt/" + site["world"]]], f"{how} ({site['world']})")
            else:
                self.idle.append(name)
            for variant in site["variants"]:
                used.add(variant["name"])
                for file in files.get(variant["name"], []):
                    self.placed(file, [["@ort/" + name]], how)
                for person in variant.get("people", []):
                    self.add("@wesen/" + person[0], [["@ort/" + name]], how)
        # was kein Bauplatz ist: Features und was ein Script beim Namen nennt
        features = {}
        for file in (self.bp / "features").glob("*.json"):
            data = load(file)
            body = next(v for k, v in data.items() if k.startswith("minecraft:"))
            features[body["description"]["identifier"]] = json.dumps(body)
        live, queue = set(), [load(f)["minecraft:feature_rules"]["description"]["places_feature"] for f in (self.bp / "feature_rules").glob("*.json")]
        while queue:
            name = queue.pop()
            if name in features and name not in live:
                live.add(name)
                queue += re.findall(r'"([\w:.-]+)"', features[name])
        natural = "\n".join(features[n] for n in live)
        shapes = set(re.findall(r'"of":"(\w+)"', (self.bp / "scripts/data/flora.js").read_text("utf-8")))
        for name in set(re.findall(r"kingdomsatwar:[a-z0-9_]+", natural)) & set(self.blocks):
            self.add("@block/" + name, [], "Feature in der Oberwelt, im Nether oder im End")
        for name, found in files.items():
            if name in used:
                continue
            if "kaw:" + name in natural or any("kaw:" + f.relative_to(root).as_posix()[:-12] in natural for f in found):
                for file in found:
                    self.placed(file, [], f"Feature {name}")
            elif name.startswith("feature/") and any(re.fullmatch(rf"{shape}(_\d+)?", name[8:]) for shape in shapes):
                for file in found:                            # worlds/flora.js
                    self.placed(file, [["@welt/" + w for w in LAND.values()]], f"Form {name[8:]} der eigenen Welten")
            elif (where := self.said_path(name + "_0", True) or self.said_path(name, True)):
                for file in found:
                    self.placed(file, [], f"{name} ({where})")
            else:
                self.idle.append(name)

    def generated(self, templates, sites):
        """Die ganzen Vorlagen setzt der Weltgenerator: vom Satz (structure_sets) über das Bauwerk und seine Auswahl bis zu jedem Stück, das ein Verbinder in einer Vorlage nennt.
        Was so nicht erreicht wird, steht nirgends; was genannt wird und fehlt, lässt das Spiel stillschweigend weg."""
        def parts(folder, kind):
            found = [load(f)["minecraft:" + kind] for f in sorted((self.bp / "worldgen" / folder).glob("*.json"))]
            return {data["description"]["identifier"]: data for data in found}
        sets, structures, pools = parts("structure_sets", "structure_set"), parts("structures", "jigsaw"), parts("template_pools", "template_pool")
        tags = {tag for f in (self.bp / "biomes").rglob("*.json") for tag in load(f)["minecraft:biome"]["components"].get("minecraft:tags", {}).get("tags", [])}
        there, reached, queue, seen = {"kaw/" + f.relative_to(self.bp / "structures/kaw").as_posix()[:-12]: f for f in templates}, set(), [], set()
        for name, data in sets.items():
            for lot in data["structures"]:
                if lot["structure"] not in structures:
                    self.gone.append(f"Satz {name}: Bauwerk {lot['structure']}")
                    continue
                body = structures[lot["structure"]]
                queue.append((body["start_pool"], f"Bauwerk {lot['structure']}"))
                for test in re.findall(r'"value": "(\w+)"', json.dumps(body.get("biome_filters", []))):
                    if test.startswith("kaw_") and test not in tags:
                        self.gone.append(f"Bauwerk {lot['structure']}: Merkmal {test} trägt keine Landschaft")
        while queue:
            pool, whence = queue.pop()
            if pool in seen or pool == "minecraft:empty":
                continue
            seen.add(pool)
            if pool not in pools:
                self.gone.append(f"{whence}: Auswahl {pool}")
                continue
            for element in pools[pool]["elements"]:
                place = element["element"].get("location")
                if not place:
                    continue
                if place not in there:
                    self.gone.append(f"Auswahl {pool}: Vorlage {place}")
                    continue
                reached.add(place)
                queue += [(target.decode(), f"Vorlage {place}") for target in re.findall(rb"target_pool..(kingdomsatwar:[a-z0-9_]+)", there[place].read_bytes(), re.S)]
        for place, file in there.items():
            kind = re.sub(r"_\d+(_below)?(_t\d+)?$", "", file.stem)
            if place in reached:
                self.placed(file, [["@ort/" + kind]] if kind in sites else [], f"Bauwerk {kind} (Weltgenerator)")
            else:
                self.idle.append(place.removeprefix("kaw/"))
        self.idle += [name.split(":")[1] + " (Bauwerk in keinem Satz)" for name in structures if not any(lot["structure"] == name for data in sets.values() for lot in data["structures"])]

    def lands(self):
        """Das Land der eigenen Welten: Jeder Block, den eines ihrer Scripts nennt."""
        biomes = {}
        for w, data in js_const(self.bp / "scripts/world/generated/rules.js", "RULES")["worlds"].items():
            for biome in data["biomes"]:
                biomes[biome.split(":")[1]] = w
        for name, module in self.code.modules.items():
            if not (name.startswith("worlds/") or name in ("craft/wild.js", "data/flora.js")):
                continue
            own = LAND.get(name[7:-3]) if name.startswith("worlds/") else None
            for statement in module.statements:
                if statement not in self.code.live:
                    continue
                w = own
                for line in statement.text.split("\n"):
                    head = re.match(r"\s*(\w+): [\[{]", line)
                    if own is None and head:
                        w = biomes.get(head[1]) or (head[1] if head[1] in WELTEN else w)
                    for word in re.findall(r"[\"'`](?:kingdomsatwar:)?([a-z0-9_]+)[\"'`|]", line):
                        if MOD + word in self.blocks:
                            self.add("@block/" + MOD + word, [["@welt/" + w]] if w else [["@welt/" + x for x in LAND.values()]], f"Land von {name}")

    # ------------------------------------------------------------------------------------------------ Scripts
    @property
    def spoken(self):
        """Alle Zeichenketten lebender Programme (ohne Datentabellen): (Anweisung, Zeile, Text)."""
        if not hasattr(self, "_spoken"):
            self._spoken = [(s, n, w) for s in self.code.live if not s.module.name.startswith("data/") for n, w in s.words if w]
            self._exact = defaultdict(list)
            for s, n, w in self._spoken:
                self._exact[w].append(f"{s.module.name}:{n}")
            # auch mitten in einem Befehl: loot spawn … loot "kaw/war/banner_${farbe}"
            for s, n, w in list(self._spoken):
                if " " in w and "/" in w:
                    for part in re.findall(r"[\w./:-]*(?:\$\{[^}]*\}[\w./:-]*)*", w):
                        if "/" in part and part != w:
                            self._exact[part].append(f"{s.module.name}:{n}")
            self._loose = sorted({w for w in self._exact if "${" in w and "/" in w and not re.search(r"\s", re.sub(r"\$\{.*?\}", "", w))})
        return self._spoken

    def said(self, name):
        self.spoken
        return (self._exact.get(name) or [None])[0]

    def said_path(self, path, loose=False):
        """Nennt ein lebendes Programm diesen Pfad – wörtlich oder als Vorlage, die außer dem Ordner noch etwas festlegt (`loose`: der Ordner genügt)?"""
        self.spoken
        for full in (path, "kaw:" + path, "loot_tables/" + path, path + ".json", f"loot_tables/{path}.json"):
            if full in self._exact:
                return self._exact[full][0]
        for w in self._loose:
            pattern, fixed = template(w.removeprefix("kaw:").removeprefix("loot_tables/").removesuffix(".json"))
            last = template(w.rpartition("/")[2].removesuffix(".json"))[1].replace(".first", "").strip("_.")
            if (loose or len(last) >= 3) and len(fixed.strip("/_.")) >= len(path.split("/")[0]) and pattern.fullmatch(path):
                return self._exact[w][0]
        return None

    def named(self, word, pool):
        """Welche Kennungen aus `pool` eine Zeichenkette meint (auch ohne Namensraum, auch als Vorlage)."""
        word = word.split("|")[0].strip()
        if "${" in word:
            if "/" in word or " " in word:
                return []
            pattern, fixed = template(word if ":" in word else MOD + word)
            return [i for i in pool if pattern.fullmatch(i)] if len(fixed.replace(MOD, "").strip("_")) >= 3 else []
        full = word if ":" in word else MOD + word
        return [full] if full in pool else []

    def meant(self, statement, text, pool, depth=3, seen=None):
        """Kennungen in einem Stück Programm und in den Konstanten, die es nennt."""
        seen = seen if seen is not None else set()
        out = set()
        piece = type(statement)(statement.module, statement.line, text)
        for m in re.finditer(r"\"(?:\\.|[^\"\\\n])*\"|'(?:\\.|[^'\\\n])*'|`(?:\\.|[^`\\])*`", text):
            if not NOT.search(text[max(0, m.start() - 14):m.start()]):
                out.update(self.named(m[0][1:-1], pool))
        if depth:
            for s in self.code.uses(piece):
                # Konstanten und kleine Helfer („const ring = gang => paper(RING, gang)“), aber keine Datentabellen: Die nennen alles
                small = s.constant or s.text.count("\n") <= 5
                if small and s not in seen and not s.module.name.startswith("data/"):
                    seen.add(s)
                    out |= self.meant(s, s.text, pool, depth - 1, seen)
        return out

    def lairs(self):
        """Horte der Weltenbosse (boss/welten/lairs.js): Der Block steht in der Welt und ruft seinen Boss."""
        self.housed = set()
        for name, module in self.code.modules.items():
            if name.startswith("boss/welten/"):
                for s in module.statements:
                    for block, boss in re.findall(r"""^  (\w+): \{ boss: "(\w+)\"""", s.text, re.M) + re.findall(r"""^lair\("(\w+)", \{\s*boss: "(\w+)\"""", s.text, re.M):
                        self.housed.add("@wesen/" + MOD + boss)
                        self.add("@wesen/" + MOD + boss, [["@block/" + MOD + block]], f"Hort {block} ({name})")

    def scripts_give(self):
        strict = lambda name: name in self.housed or STRENG.fullmatch(name.removeprefix(MOD)) is not None
        for statement in self.code.live:
            name = statement.module.name
            if name.startswith(("data/", "admin/")) or name.endswith("/admin.js"):
                continue
            for verb, pool, mark in ((GIVES, self.goods, ""), (SETS, self.blocks, "@block/"), (SPAWNS, self.entities, "@wesen/")):
                if not verb.search(statement.text) or verb is SETS and (name.startswith("worlds/") or name == "craft/wild.js"):
                    continue                                 # (das Land der eigenen Welten: lands() sagt, in welcher)
                sure = set()
                for n, line in enumerate(statement.text.split("\n")):
                    if verb.search(line):
                        for found in self.meant(statement, line, pool):
                            sure.add(found)
                            if not strict(mark + found):
                                self.add(mark + found, [], f"Script {name}:{statement.line + n}")
                for found in self.meant(statement, statement.text, pool) - sure:
                    if strict(mark + found):
                        continue
                    if verb is GIVES:
                        self.weak[mark + found].add(f"{name}:{statement.line}")
                    else:                                    # wer einen Block setzt oder ein Wesen ruft, nennt es oft ein paar Zeilen vorher
                        self.add(mark + found, [], f"Script {name}:{statement.line}")

    def scripts_name(self):
        """Nennt ein lebendes Programm Gegenstände, Wesen, Tabellen oder Bauwerke, die es nicht gibt?"""
        structures = {"kaw:" + f.relative_to(self.bp / "structures/kaw").as_posix()[:-12] for f in (self.bp / "structures/kaw").rglob("*.mcstructure")}
        areas = {s[4:].split("/")[0] for s in structures}
        tables = {p[len("loot_tables/"):-len(".json")] for p in self.loot}
        folders = {t.split("/")[0] for t in tables}
        for statement, line, word in self.spoken:
            where = f"{statement.module.name}:{line}"
            pattern, fixed = template(word) if "${" in word else (None, word)
            hit = lambda pool: word in pool if pattern is None else any(map(pattern.fullmatch, pool))
            if word.startswith("kaw:") and word[4:].split("/")[0] in areas and "/" in word and re.fullmatch(r"kaw:[\w/${}.()\[\]? :\"'-]+", word):
                if not hit(structures) and not hit({re.sub(r"_\d+$", "", s) for s in structures}):
                    self.gone.append(f"Script {where}: Bauwerk {word}")
            elif re.fullmatch(r"(?:loot_tables/)?(\w+)/[\w/${}.-]+", word) and (word.removeprefix("loot_tables/").split("/")[0] in folders):
                path = word.removeprefix("loot_tables/").removesuffix(".json")
                pattern = template(path)[0] if "${" in path else None
                if not (path in tables if pattern is None else any(map(pattern.fullmatch, tables))) and not any(t.startswith(path + "/") or t.startswith(path + "_") for t in tables):
                    self.asked.setdefault(path, "Script " + where)
        for statement in self.code.live:
            if statement.module.name.startswith("data/"):
                continue
            for verb, known, what in ((r"new ItemStack\(", lambda n: self.exists(n), "Gegenstand"), (r"spawnEntity\(", lambda n: n in self.entities or n.startswith("minecraft:"), "Wesen")):
                for name in re.findall(verb + r"[\"']((?:kingdomsatwar|minecraft):\w+)[\"']", statement.text):
                    if not known(name):
                        self.gone.append(f"Script {statement.module.name}:{statement.line}: {what} {name}")

    # ------------------------------------------------------------------------------------------------ Beute
    def tables_used(self):
        self.unrolled = []
        for path, items in self.loot.items():
            short = path[len("loot_tables/"):-len(".json")]
            for item in items:
                self.add(item, [["@tabelle/" + short]], f"Tabelle {short}")
                if not self.exists(item):
                    self.gone.append(f"Tabelle {short}: {item}")
            for other in self.nested.get(path, ()):
                self.add("@tabelle/" + other[len("loot_tables/"):-len(".json")], [["@tabelle/" + short]], f"in Tabelle {short}")
                if other not in self.loot and not other.startswith("loot_tables/entities/") and (self.bp / other).suffix and not self.vanilla_table(other):
                    self.gone.append(f"Tabelle {short}: verweist auf {other}")
            where = self.said_path(short)
            if where:
                self.add("@tabelle/" + short, [], f"Script {where}")
            for pattern, needs, script, mark in TAFELN:
                if re.fullmatch(pattern, short) and any(mark in s.text for s in self.code.modules[script].statements if s in self.code.live):
                    self.add("@tabelle/" + short, needs, f"Script {script}")
        for name, text in self.entities.items():
            for table in re.findall(r"loot_tables/([\w/.-]+)\.json", text):
                self.add("@tabelle/" + table, [["@wesen/" + name]], f"Beute von {name.split(':')[1]}")
        # Bosse würfeln selbst (boss/core/reward.js): entities/<name>, beim ersten Mal dazu entities/<name>.first
        bossy = "\n".join(s.text for s in self.code.live if s.module.name.startswith("boss/"))
        for name, text in self.entities.items():
            if '"kaw_boss"' in text and re.search(rf"\b{name.split(':')[1]}\b", bossy):
                self.add("@tabelle/entities/" + name.split(":")[1], [["@wesen/" + name]], f"Boss {name.split(':')[1]}")
        for name in js_const(self.bp / "scripts/data/loot.js", "FIRST_KILLS"):
            self.add(f"@tabelle/entities/{name}.first", [["@wesen/" + MOD + name]], f"erster Sieg über {name}")
        for name, block in self.blocks.items():
            whole = [block.get("components", {}), *(p.get("components", {}) for p in block.get("permutations", []))]
            if not any(c.get("minecraft:destructible_by_mining", True) is not False for c in whole[:1]):
                continue
            for table in {c["minecraft:loot"] for c in whole if "minecraft:loot" in c}:
                self.add("@tabelle/" + table[len("loot_tables/"):-len(".json")], [["@block/" + name]], f"abgebaut: {name.split(':')[1]}")

    def vanilla_table(self, path):
        return VANILLA.fullmatch(path.removeprefix("loot_tables/").removesuffix(".json")) is not None

    # ------------------------------------------------------------------------------------------------ Wesen, Handel, Setzen
    def creatures(self):
        for file in (self.bp / "spawn_rules").glob("*.json"):
            self.add("@wesen/" + load(file)["minecraft:spawn_rules"]["description"]["identifier"], [], "läuft in der Oberwelt, im Nether oder im End")
        worlds = {b.split(":")[1]: w for w, data in js_const(self.bp / "scripts/world/generated/rules.js", "RULES")["worlds"].items() for b in data["biomes"]}
        part = None
        for line in (self.bp / "scripts/data/spawns.js").read_text("utf-8").split("\n"):
            part = (re.match(r"export const (\w+)", line) or [None, part])[1]
            key = re.match(r'\s+"?(\w+)"?: \{', line)
            for name in re.findall(r'\["(kingdomsatwar:\w+)", *\d', line) if key else ():
                where = f"@ort/{key[1]}" if part == "SITES" else "@welt/" + worlds.get(key[1], "overworld")
                self.add("@wesen/" + name, [[where]], f"erscheint in {key[1]} (data/spawns.js)")

    def trades(self):
        offers = js_const(self.bp / "scripts/data/town_trades.js", "OFFERS")
        traders = js_const(self.bp / "scripts/data/town_trades.js", "TRADERS")
        for who, levels in traders.items():
            for number in {n for level in levels for n in level}:
                give, _, get, *_ = offers[number]
                for side in (give, get):
                    # die Chronik der Umbrer macht town/wares.js selbst: Das Spiel kennt kein beschriebenes Buch
                    if isinstance(side, list) and not self.exists(side[0]) and side[0] != "minecraft:written_book":
                        self.gone.append(f"Händler {who}: {side[0]}")
                if isinstance(get, list):
                    home = [["@welt/" + HEIMAT.get(who.split("/")[0], "overworld")]]
                    self.add(get[0], home + [[give[0]]] if isinstance(give, list) else home, f"Händler {who}")

    def player_places(self):
        for name, item in self.items.items():
            block = item.get("components", {}).get("minecraft:block_placer", {}).get("block")
            block = block.get("name") if isinstance(block, dict) else block
            if block in self.blocks:
                self.add("@block/" + block, [[name]], "selbst gesetzt")
        for name in self.blocks:
            if name not in self.items:
                self.add("@block/" + name, [[name]], "selbst gesetzt")

    def places_by_hand(self):
        """Was Regeln außerhalb der Scripts und Tabellen folgen lässt: Dungeonräume, Blumentöpfe, Fische – und die festen Wege."""
        rooms = self.code.modules["dungeon/generated/blocks.js"].statements
        for name in {n for s in rooms for n in re.findall(r'\["(\w+)",', s.text) if MOD + n in self.blocks}:
            self.add("@block/" + MOD + name, [["@ort/dungeon"]], "Raum eines Dungeons")
        for name, block in self.blocks.items():
            if "minecraft:flower_pottable" in block.get("components", {}):
                self.add("@block/" + name.replace(MOD, MOD + "potted_"), [[name]], "in einen Blumentopf gesetzt")
        worlds = {b: w for w, data in js_const(self.bp / "scripts/world/generated/rules.js", "RULES")["worlds"].items() for b in data["biomes"]}
        file = self.bp / "scripts/fishing/species.js"
        items, biomes, waters = (js_const(file, n) for n in ("ITEMS", "BIOMES", "HABITATS"))
        for line in re.findall(r"^[a-z0-9_]+,\d,[^\n`]+", file.read_text("utf-8"), re.M):
            cells = line.split(",")
            if cells[6][0] == "h":
                found = {waters[int(n)] for n in cells[6][1:].split("+")}
                home = [["@welt/" + (h if h in WELTEN else "nether" if h.startswith("lava") else "overworld") for h in found]]
            else:
                home = [["@welt/" + worlds.get(biomes[int(cells[6])], "overworld")]]
            self.add(items[int(cells[13])], home, f"geangelt: {cells[0]}")
        self.vanished = []
        every = self.goods | {"@wesen/" + e for e in self.entities}
        for pattern, needs, script, mark, how in WEGE:
            module = self.code.modules.get(script)
            if module is None or not any(mark in s.text for s in module.statements if s in self.code.live):
                self.vanished.append(f"{script}: „{mark}“ ({how})")
                continue
            for name in every:
                if re.fullmatch(pattern, name.removeprefix(MOD)):
                    self.add(name, needs, f"{how} ({script})")

    def solve(self):
        self.goods = set(self.items) | set(self.blocks)
        self.crafting()
        self.machines()
        self.world_plan()
        self.lands()
        self.creatures()
        self.trades()
        self.player_places()
        self.places_by_hand()
        self.tables_used()
        self.lairs()
        self.scripts_give()
        self.scripts_name()
        for name, parts, results, more in self.recipes:
            for result in results + more:
                if result:
                    self.add(result, parts, name)
        self.good, left = {}, list(self.rules)
        ready = lambda x: x in self.good or x[0] == "#" or x.startswith("minecraft:") and x not in NEVER
        while True:
            fresh = [r for r in left if r[0] not in self.good and all(any(map(ready, options)) for options in r[1])]
            if not fresh:
                return
            for goal, needs, how in fresh:
                self.good.setdefault(goal, (needs, how))
            left = [r for r in left if r[0] not in self.good]

    def way(self, name, depth=0, seen=None):
        seen = seen if seen is not None else set()
        if name not in self.good:
            print("  " * depth + f"{name}: kein Weg" + (f" (vermutet: {', '.join(sorted(self.weak[name])[:4])})" if self.weak.get(name) else ""))
            return
        needs, how = self.good[name]
        print("  " * depth + f"{name}: {how}")
        if name in seen or depth > 8:
            return
        seen.add(name)
        for options in needs:
            pick = next((o for o in options if o in self.good), None)
            if pick:
                self.way(pick, depth + 1, seen)




def java_ways(root: Path, names) -> dict:
    """Wo die Java-Mod einen Gegenstand hergibt: Rezepte, Beutetabellen, sonst Stellen im Programm."""
    found = {n: [] for n in names}
    data = root / "src/generated/resources/data"
    for file in sorted(data.rglob("*.json")):
        path = file.relative_to(data).as_posix()
        kind = "Rezept" if "/recipe/" in path else "Beute" if "/loot_table/" in path else None
        if not kind:
            continue
        text = file.read_text("utf-8")
        for name in names:
            if f'"{name}"' in text and len(found[name]) < 6 and (kind == "Beute" or f'"id": "{name}"' in text):
                found[name].append(f"{kind} {path.split('/', 2)[2][:-5]}")
    code = {f.name: f.read_text("utf-8", "replace") for f in (root / "src/main/java").rglob("*.java") if "gametest" not in f.parts and "datagen" not in f.parts and "client" not in f.parts}
    for name in names:
        word = re.compile(rf"new ItemStack\([^;]*\b{name.split(':')[1].upper()}\b")
        found[name] += [f"Programm {file}" for file, text in code.items() if word.search(text)][:4]
    return found


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("ziel", type=Path)
    parser.add_argument("--weg")
    parser.add_argument("--java", type=Path)
    parser.add_argument("--schwach", action="store_true")
    args = parser.parse_args()
    ways = Ways(args.ziel)
    ways.solve()
    if args.weg:
        for name in args.weg.split(","):
            ways.way(name if ":" in name or name[0] == "@" else MOD + name)
        return 0
    never = {n: why for n in ways.goods for pattern, why in NIE.items() if re.fullmatch(pattern, n.removeprefix(MOD))}
    standing = {n for n in ways.blocks if n not in ways.good and "@block/" + n in ways.good}
    lost = sorted(n for n in ways.goods if n not in ways.good and n not in standing and n not in never)
    java = java_ways(args.java, lost) if args.java else {}
    bad = 0

    def gap(kind, text):
        nonlocal bad
        bad += 1
        print(f"{kind:15} {text}")
    for name in lost:
        hint = "; ".join(java.get(name, ())) or ("in Java auch nirgends" if args.java else "")
        gap("KEIN WEG", f"{name.removeprefix(MOD):30} {hint}" + (f"  (vermutet: {', '.join(sorted(ways.weak[name])[:3])})" if ways.weak.get(name) else ""))
    for text in ways.vanished:
        gap("WEG FORT", text)
    for text in dict.fromkeys(ways.gone):
        gap("GIBT ES NICHT", text)
    for table, how in sorted(ways.asked.items()):
        if f"loot_tables/{table}.json" not in ways.loot and not VANILLA.fullmatch(table) and "${" not in table:
            gap("GIBT ES NICHT", f"{how}: Tabelle {table}")
    for path in sorted(ways.loot):
        short = path[len("loot_tables/"):-len(".json")]
        shape = short.split(".")[0]                                   # blocks/castle_door: benutzt wird blocks/castle_door.half.lower
        if "@tabelle/" + short in ways.good or not ways.loot[path] or any(re.fullmatch(p, short) for p in UNGENUTZT) or short.startswith("blocks/") and (
                shape != short or any(g.startswith(f"@tabelle/{short}.") for g in ways.good) or MOD + short[7:] in ways.good):
            continue
        gap("NIE GEWÜRFELT", short)
    alive = set(js_const(ways.bp / "scripts/data/kinds.js", "KINDS"))
    for name in sorted(alive & set(ways.entities)):
        if "@wesen/" + name not in ways.good and not any(re.fullmatch(p, "entities/" + name.removeprefix(MOD)) for p in UNGENUTZT) and any(table in ways.loot and ways.loot[table] for table in (f"loot_tables/entities/{name.removeprefix(MOD)}.json",)):
            gap("ERSCHEINT NIE", name.removeprefix(MOD))
    for name in ways.idle:
        gap("STEHT NIRGENDS", f"Bauwerk {name}")
    if args.schwach:
        for name, why in sorted(never.items()):
            print(f"{'mit Absicht':15} {name.removeprefix(MOD):30} {why}")
        print("nur in der Welt:", ", ".join(sorted(n.removeprefix(MOD) for n in standing)))
    got = len(ways.goods) - len(lost) - len(never) - len(standing)
    print(f"{len(ways.goods)} Dinge: {got} zu bekommen, {len(standing)} stehen nur in der Welt, {len(never)} mit Absicht nie, {len(lost)} ohne Weg; {bad} Lücken")
    return 1 if bad else 0


if __name__ == "__main__":
    sys.exit(main())
