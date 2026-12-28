"""Verhalten der Wesen (Verhaltenspaket): aus den Werten der Java-Mod – Leben, Schaden, Tempo, Ziele, Futter – werden Bausteine von Bedrock.

Was sich nicht umwandeln lässt (Künste der Bosse, Berufe, Heerwesen), machen Scripts. Ergänzungen von Hand liegen als JSON unter
tools/kaw/minds/<name>.json und werden hineingemischt: {"names": […] (ohne: der Dateiname), "components": {…}, "component_groups": {…},
"events": {…}, "properties": {…}, "remove": ["minecraft:…"], "description": {…}}. Ein Wert null löscht einen Eintrag."""
import json
import re
from functools import lru_cache
from pathlib import Path

from .common import ROOT
from .rig import rnd

FORMAT = "1.26.50"
FOLDER = Path(__file__).parent / "minds"

#: Vanilla-Wesen, deren Verhalten wir selbst schreiben, weil ihre Rasse gespeichert werden soll
OWN_MIND = {"cattle", "pig", "sheep", "chicken", "goat", "donkey", "mule", "fox"}

#: Familie nach Klasse (Teil des Klassennamens). „villager“ und „wandering_trader“ sind Beute: Wer dazugehört, den jagen Zombies und Plünderer des Spiels, auch durch Wände
#: hindurch, und unsere Räuber. In Java trifft das nur, wer von `AbstractVillager` abstammt (Umbrer, Meervolk, Koboldhändler), und die Bürger der eigenen Siedlung
#: (economy/town/TownEvents.java) – nicht die Bewohner der Dörfer: Sonst stürbe jedes Dorf in ein paar Nächten aus (tests/lang/dorf_nacht.js).
FAMILIES = [("entity.soldier.SoldierEntity", ["kaw_soldier", "mob"]), ("RealmWarriorEntity", ["kaw_realm", "mob"]), ("BanditEntity", ["kaw_bandit", "monster", "mob"]),
            ("CitizenEntity", ["kaw_citizen", "kaw_people", "villager", "mob"]), ("villager.VillagerEntity", ["kaw_villager", "kaw_people", "peasant", "mob"]),
            ("DragonBossEntity", ["kaw_dragon_boss", "kaw_boss", "monster", "mob"]), ("dragon.DragonEntity", ["kaw_dragon", "mob"]),
            ("MageBossEntity", ["kaw_mage", "kaw_boss", "monster", "mob"]), ("RealmBossEntity", ["kaw_boss", "monster", "mob"]), ("AbstractVillager", ["kaw_people", "wandering_trader", "mob"]),
            ("DungeonMonster", ["kaw_dungeon", "monster", "mob"])]
BOSSES = set("""moth_queen sea_witch soul_shepherd star_weaver hour_warden stone_keeper glutschmied ignara phasmor robber_knight ventor quetzara sordin asteria miss_mystik anni_troll
    shattered_king world_eater schrolli reef_colossus kraken rune_warden minotaur dungeon_master necromancer cyclops brood_mother crypt_king troll_father gorrak chorus_warden
    shadow_archivist void_keeper chain_lord ghost_captain thorn_queen jackal_warden sand_pharaoh spider_knight spider_queen fungal_colossus mycelium_mother brass_sentinel clockmaker
    wild_huntsman realm_lord""".split())
#: Die Hauptmänner der Räuber und Piraten sind keine Bosse (BanditCaptain.java: „Er zählt nicht zu den großen Gegnern“), sondern Feinde wie ihre Leute: doppeltes Leben,
#: Kampfstil, Witterung. Nur verschwinden sie nicht, wenn niemand in der Nähe ist (`removeWhenFarAway`)
STAYING = {"bandit_captain", "pirate_captain"}
#: Requisiten eines einzigen Angriffs (Stundenwächter, Ventor, Manuel), Geschosse und gestemmte Brocken der Bosse: Nur das Script bewegt sie, und nur, solange es läuft.
#: Sie werden nie gespeichert – schließt die Welt mittendrin, hingen sie sonst für immer reglos in der Luft
MOMENTARY = {"clock_gear", "clock_pendulum", "wind_vortex", "master_die", "boss_projectile", "magic_missile", "soul_wisp", "keeper_boulder", "troll_boulder", "phase_boulder"}
#: Menschen und Völker, die niemand angreift, solange kein Script es sagt
PEOPLE = set("""wanderer guild_herald dungeon_trader archaeologist village_ghost caravan_leader realm_envoy tourney_knight traveler fortune_teller priest goblin_trader mermaid umbrer
    umbrer_guard triton""".split())

VANILLA_FAMILY = {"iron_golem": "irongolem", "snow_golem": "snowgolem", "villager": "villager", "wandering_trader": "wandering_trader", "wolf": "wolf", "rabbit": "rabbit", "hare": "rabbit",
                  "chicken": "chicken", "goat": "goat", "fox": "fox", "sheep": "sheep", "armadillo": "armadillo", "cat": "cat", "ocelot": "ocelot", "wildcat": "ocelot",
                  "polar_bear": "polarbear", "bear": "polarbear", "turtle": "turtle", "creaking": "creaking", "phantom": "phantom", "cod": "fish", "salmon": "fish"}

TAME = {  # Zähmen: Futter und Aussicht je Versuch
    "mushroomling": (["red_mushroom", "brown_mushroom"], 0.33), "mimic": (["gold_ingot"], 0.33), "truffle_pig": (["brown_mushroom"], 0.33),
    "bloodhound": (["beef", "porkchop", "mutton", "chicken", "rabbit", "cooked_beef", "cooked_porkchop", "cooked_mutton", "cooked_chicken", "cooked_rabbit"], 0.25),
    "snow_leopard": (["mutton", "rabbit", "kingdomsatwar:venison"], 0.33), "ember_salamander": (["magma_cream"], 0.33), "raven": (["gold_nugget"], 0.2), "owl": (["rabbit"], 0.2),
    "carrier_pigeon": (["wheat_seeds", "melon_seeds", "pumpkin_seeds", "beetroot_seeds", "torchflower_seeds", "pitcher_pod"], 0.33), "griffin": (["rabbit", "chicken"], 0.17),
    "giant_turtle": (["seagrass", "kelp"], 0.2)}

#: Reiten: Sitz (x, y, z), Plätze. Höhe: ein Fünftel unter dem, was Java `passengerAttachments` nennt – so sitzt auch bei Minecraft der Reiter in beiden Fassungen gleich auf dem Rücken
RIDE = {"warhorse": [[0, 1.3, -0.2]], "mammoth": [[0, 3.05, 0.1], [0, 3.05, -0.9]], "primeval_elk": [[0, 1.62, -0.1]], "giant_turtle": [[0, 1.05, 0]], "griffin": [[0, 1.55, -0.15]]}

#: Gegenstände, die in Bedrock anders heißen
ITEMS = {"minecraft:golden_sword": "minecraft:golden_sword"}


def item(name):
    name = ITEMS.get(name, name)
    return name


def has_egg(ctx, name) -> bool:
    return bool(ctx.source(f"assets/kingdomsatwar/textures/item/{name}_spawn_egg.png"))


#: Bis Fassung 1.0.3 lag auch von diesen Wesen ein Ei im Kreativmenü, obwohl sie in Java keins haben – ohne Namen und Bild. Dort steht es nicht mehr; wer eins in
#: einer Truhe hat, soll es aber behalten: Einen Gegenstand, den es nicht mehr gibt, wirft das Spiel beim Laden wortlos weg. Rechts steht, wessen Bild es trägt.
OLD_EGGS = {
    "shadow_dragon_boss": "ender_dragon", "fire_dragon_boss": "fire_dragon", "ice_dragon_boss": "ice_dragon", "lightning_dragon_boss": "lightning_dragon",
    "nature_dragon_boss": "nature_dragon", "earth_dragon_boss": "earth_dragon", "water_dragon_boss": "water_dragon", "realm_lord": "captain", "realm_captain": "captain",
    "realm_knight": "knight", "realm_footman": "man_at_arms", "realm_archer": "archer", "realm_crossbowman": "crossbowman", "realm_envoy": "traveler", "tourney_knight": "knight",
    "bandit_captain": "bandit", "caravan_leader": "wandering_trader", "goblin_trader": "kobold", "dungeon_master": "dungeon_trader", "wanderer": "traveler", "citizen": "villager",
    "warhorse": "horse", "moon_moth": "glimmer_moth", "star_spiderling": "spiderling", "vineling": "thorn_wight", "stone_statue": "stone_keeper", "mage_image": "mirror_image",
    "phasmor_illusion": "phasmor"}


def old_eggs(ctx):
    """Die alten Eier: Sie tun, was sie immer taten, stehen aber in keinem Menü."""
    for name, look in OLD_EGGS.items():
        full, key = f"kingdomsatwar:{name}", f"item.kingdomsatwar:{name}_spawn_egg"
        title = ctx.entities[full]["name"]
        ctx.text(key, f"{ctx.name(title)}-Spawn-Ei", f"{ctx.name(title, 'en_US')} Spawn Egg")
        picture = ctx.item_texture(f"{look}_spawn_egg", ctx.copy_texture(f"item/{look}_spawn_egg", f"item/{look}_spawn_egg"))
        ctx.write("bp", f"items/{name}_spawn_egg.json", {"format_version": "1.26.70", "minecraft:item": {
            "description": {"identifier": f"{full}_spawn_egg", "menu_category": {"category": "none"}},
            "components": {"minecraft:display_name": {"value": key}, "minecraft:icon": {"textures": {"default": picture}}, "minecraft:entity_placer": {"entity": full}}}})


def merge(base, more):
    """Mischt `more` in `base`; null löscht."""
    for key, value in more.items():
        if value is None:
            base.pop(key, None)
        elif isinstance(value, dict) and isinstance(base.get(key), dict):
            merge(base[key], value)
        else:
            base[key] = merge({}, value) if isinstance(value, dict) else value
    return base


def shift(components, groups, data):
    """`"move": {"kaw:awake": [Bausteine]}` in einer Datei: Sie gelten nur, solange die Gruppe da ist (wer ruht, hat keine Ziele und dreht auch den Kopf nicht)."""
    for group, names in data.get("move", {}).items():
        for name in names:
            if name in components:
                groups.setdefault(group, {})[name] = components.pop(name)


def extras():
    found = {}
    for file in sorted(FOLDER.glob("*.json")) if FOLDER.is_dir() else ():
        data = json.loads(file.read_text(encoding="utf-8"))
        for name in data.pop("names", None) or [file.stem]:
            found.setdefault(name, []).append(data)
    return found


@lru_cache(None)
def java(name: str) -> str:
    """Quelltext einer Klasse der Java-Mod (leer bei denen von Minecraft)."""
    file = ROOT / "src/main/java/io/github/sirschrolli" / (re.sub(r"^kaw\b", "kingdomsatwar", name.split("$")[0]).replace(".", "/") + ".java")
    return file.read_text(encoding="utf-8") if file.exists() else ""


def family(name):
    return {"test": "is_family", "subject": "other", "value": name}


#: Wen ein Wesen nicht angreift, auch wenn ihn dessen Hieb oder Pfeil trifft: die eigenen Leute (Java nennt sie im Konstruktor von HurtByTargetGoal; der Export kennt sie nicht).
#: Sonst erschlügen sich Räuber gegenseitig, sobald einer daneben schießt
SPARES = {"vineling": ("vineling", "kaw_boss"), "centaur": ("centaur",), "triton": ("mermaid", "triton"), "vampire": ("vampire",), "bandit": ("kaw_bandit",), "bandit_archer": ("kaw_bandit",),
          "bandit_captain": ("kaw_bandit",), "umbrer_guard": ("umbrer", "umbrer_guard", "shadow_archivist"), "star_spiderling": ("star_weaver", "star_spiderling")}


class Mind:
    def __init__(self, ctx, name, identifier, look):
        self.ctx, self.name, self.identifier, self.look = ctx, name, identifier, look
        self.v = ctx.entities[f"kingdomsatwar:{name}"]
        self.a = {k.split(":")[1]: x for k, x in self.v.get("attributes", {}).items()}
        self.chain = self.v.get("class", [])
        self.c, self.groups, self.events, self.properties = {}, {}, {}, {}
        self.boss = name in BOSSES or any("DragonBossEntity" in c or "MageBossEntity" in c for c in self.chain) and name != "mage_image"

    def isa(self, part):
        return any(part in c for c in self.chain)

    def never(self, method: str) -> bool:
        """Sagt die Java-Klasse (die nächste in der Kette, die davon spricht) hierzu immer nein? `canFreeze`, `causeFallDamage`, `isPushable` … oder tut sie nichts?"""
        for name in self.chain:
            if found := re.search(rf"(?:boolean|void) {method}\([^)]*\)\s*\{{(.*?)\}}", java(name), re.S):
                return found[1].strip() in ("return false;", "")
        return False

    def tagged(self, tag: str) -> bool:
        """Führt die Java-Mod dieses Wesen in einem Etikett von Minecraft (tags/entity_type)?"""
        file = self.ctx.source(f"data/minecraft/tags/entity_type/{tag}.json")
        return bool(file) and f"kingdomsatwar:{self.name}" in json.loads(file.read_text(encoding="utf-8"))["values"]

    # ------------------------------------------------------------------ Grundwerte

    def basics(self):
        v, a, c = self.v, self.a, self.c
        families = ["kaw", self.name]
        for part, more in FAMILIES:
            if self.isa(part):
                families += more
                break
        else:
            families += ["monster", "mob"] if "Enemy" in v.get("interfaces", []) else ["mob"]
        if self.boss and "kaw_boss" not in families:
            families.append("kaw_boss")
        if self.name in PEOPLE:
            families += ["kaw_people", "villager"] if self.isa("AbstractVillager") else ["kaw_people"]
        if self.isa("villager.VillagerEntity"):
            families.remove("villager")                                    # (so heißt auch das Wesen selbst)
        for key in ("undead", "arthropod", "aquatic"):
            if v.get(key):
                families.append(key)
        if self.identifier.startswith("minecraft:"):
            families.append(self.identifier.split(":")[1])
        c["minecraft:type_family"] = {"family": list(dict.fromkeys(families))}
        c["minecraft:collision_box"] = {"width": rnd(v["width"], 2), "height": rnd(v["height"], 2)}
        health = a.get("max_health", 20)
        c["minecraft:health"] = {"value": rnd(health), "max": rnd(health)}
        speed = a.get("movement_speed", 0.25)
        c["minecraft:movement"] = {"value": rnd(speed)}
        if a.get("attack_damage"):
            c["minecraft:attack"] = {"damage": rnd(a["attack_damage"])}
        reach = max(16, a.get("follow_range", 16))
        c["minecraft:follow_range"] = {"value": rnd(reach), "max": rnd(max(reach, 32))}
        if a.get("knockback_resistance"):
            c["minecraft:knockback_resistance"] = {"value": rnd(a["knockback_resistance"])}
        if a.get("attack_knockback"):
            self.properties_note = a["attack_knockback"]
        if v.get("fire_immune"):
            c["minecraft:fire_immune"] = {}
        c["minecraft:physics"] = {} if not v.get("no_gravity") else {"has_gravity": False}
        if not self.boss and not self.never("isPushable"):
            c["minecraft:pushable_by_entity"] = {}
        c["minecraft:pushable_by_block"] = {}
        c["minecraft:jump.static"] = {}
        c["minecraft:nameable"] = {}
        c["minecraft:conditional_bandwidth_optimization"] = {}
        step = a.get("step_height", 0.6)
        if step > 0.65:
            c["minecraft:variable_max_auto_step"] = {"base_value": rnd(step + 0.0625, 4), "controlled_value": rnd(step + 0.0625, 4), "jump_prevented_value": rnd(step + 0.0625, 4)}
        if "aquatic" in families and v.get("breathes_water") and self.isa("WaterAnimal"):
            c["minecraft:breathable"] = {"total_supply": 15, "suffocate_time": 0, "breathes_water": True, "breathes_air": False}
        else:
            c["minecraft:breathable"] = {"total_supply": 15, "suffocate_time": 0, **({"breathes_water": True} if v.get("breathes_water") or v.get("undead") else {})}
        c["minecraft:hurt_on_condition"] = {"damage_conditions": [{"filters": {"test": "in_lava", "subject": "self", "operator": "==", "value": True}, "cause": "lava", "damage_per_tick": 4}]}
        if v.get("fire_immune"):
            del c["minecraft:hurt_on_condition"]
        triggers = []             # (seine Rüstung rechnet das Script, wie in Java: mobs/armor.js)
        if self.isa("SoaringBird") or self.isa("DragonEntity") or self.boss or self.v.get("navigation") == "FlyingPathNavigation" or self.name in ("goat", "chicken") \
                or self.never("causeFallDamage") or self.never("checkFallDamage") or self.tagged("fall_damage_immune"):
            triggers.append({"cause": "fall", "deals_damage": "no"})
        if self.never("canFreeze") or self.tagged("freeze_immune_entity_types"):
            triggers.append({"cause": "freezing", "deals_damage": "no"})
        if self.tagged("powder_snow_walkable_mobs"):
            c["minecraft:can_stand_on_powder_snow"] = {}
        if triggers:
            c["minecraft:damage_sensor"] = {"triggers": triggers}
        if v.get("loot") and self.ctx.source("data/kingdomsatwar/loot_table/" + v["loot"].split(":")[1] + ".json"):
            # (Arten mit Vanilla-Kennung behalten auch die Beute von Minecraft)
            own = self.identifier.startswith("kingdomsatwar:")
            c["minecraft:loot"] = {"table": f"loot_tables/entities/{self.name if own else self.identifier.split(':')[1]}.json"}
        if v.get("xp"):
            c["minecraft:experience_reward"] = {"on_death": f"query.last_hit_by_player ? {v['xp']} : 0"}
        elif self.isa("animal.Animal"):
            c["minecraft:experience_reward"] = {"on_death": "query.last_hit_by_player ? math.random_integer(1, 3) : 0", "on_bred": "math.random_integer(1, 7)"}
        if v.get("ambient_interval"):
            seconds = v["ambient_interval"] / 20
            c["minecraft:ambient_sound_interval"] = {"event_name": "ambient", "value": rnd(seconds, 1), "range": rnd(seconds * 1.5, 1)}
        self.staying()
        self.moving()
        self.holding()

    def staying(self):
        c = self.c
        stays = self.boss or self.name in STAYING
        if self.v["category"] in ("MONSTER", "AMBIENT", "WATER_AMBIENT", "WATER_CREATURE") and not stays:
            c["minecraft:despawn"] = {"despawn_from_distance": {}}
        elif stays or self.v["category"] == "MISC" or self.isa("SoldierEntity"):
            c["minecraft:persistent"] = {}
        if self.isa("PathfinderMob") and not self.boss and "Enemy" not in self.v.get("interfaces", []) and not self.never("canBeLeashed"):
            c["minecraft:leashable"] = {}

    def moving(self):
        c, kind, control = self.c, self.v.get("navigation"), self.v.get("move_control")
        doors = any(g["class"][0].endswith("OpenDoorGoal") for g in self.v.get("goals", []) if isinstance(g, dict))
        if kind == "FlyingPathNavigation" or self.name in ("star_ray", "wailing_spirit", "soot_wing", "night_wing", "fae_wisp", "will_o_wisp", "fairy"):
            c["minecraft:navigation.hover"] = {"can_path_from_air": True, "can_path_over_water": True, "can_pass_doors": True, "can_sink": False, "avoid_damage_blocks": True}
            c["minecraft:movement.hover"] = {}
            c["minecraft:can_fly"] = {}
            c["minecraft:flying_speed"] = {"value": rnd(self.a.get("flying_speed", 0.1) * (0.4 if self.isa("DragonEntity") else 1))}
            c["minecraft:physics"] = {"has_gravity": False}
        elif kind == "WaterBoundPathNavigation":
            c["minecraft:navigation.swim"] = {"can_path_over_water": False, "can_swim": True, "can_walk": False, "can_sink": False, "avoid_damage_blocks": True}
            c["minecraft:movement.sway"] = {"sway_amplitude": 0}
            c["minecraft:underwater_movement"] = {"value": rnd(max(0.08, min(0.3, self.c["minecraft:movement"]["value"] * 0.3)))}
            c["minecraft:physics"] = {"has_gravity": False}
        elif kind in ("AmphibiousPathNavigation", "FrogPathNavigation", "TurtlePathNavigation"):
            c["minecraft:navigation.generic"] = {"is_amphibious": True, "can_path_over_water": False, "can_swim": True, "can_walk": True, "can_sink": True, "avoid_damage_blocks": True}
            c["minecraft:movement.amphibious"] = {"max_turn": 15}
            c["minecraft:underwater_movement"] = {"value": rnd(max(0.1, self.c["minecraft:movement"]["value"] * 0.5))}
        elif kind == "WallClimberNavigation":
            c["minecraft:navigation.climb"] = {"can_path_over_water": True, "avoid_damage_blocks": True}
            c["minecraft:movement.basic"] = {}
            c["minecraft:can_climb"] = {}
        else:
            c["minecraft:navigation.walk"] = {"can_path_over_water": True, "avoid_damage_blocks": True, "can_pass_doors": True, **({"can_open_doors": True} if doors else {}),
                                              **({"avoid_water": True} if "minecraft:fire_immune" in c and not self.boss else {})}
            c["minecraft:movement.basic"] = {}
        if doors:
            c["minecraft:annotation.open_door"] = {}

    def holding(self):
        """Ausrüstung: als Beutetabelle, wie Bedrock es verlangt."""
        gear = {k: x for k, x in self.v.get("equipment", {}).items() if k in ("mainhand", "offhand", "head", "chest", "legs", "feet")}
        if not gear:
            return
        path = f"loot_tables/equipment/{self.name}.json"
        self.ctx.write("bp", path, {"pools": [{"rolls": 1, "entries": [{"type": "item", "name": item(x), "weight": 1}]} for x in gear.values()]})
        self.c["minecraft:equipment"] = {"table": path, "slot_drop_chance": [{"slot": f"slot.{s}", "drop_chance": self.falls(j)} for j, s in
                                         (("MAINHAND", "weapon.mainhand"), ("OFFHAND", "weapon.offhand"), ("HEAD", "armor.head"), ("CHEST", "armor.chest"), ("LEGS", "armor.legs"),
                                          ("FEET", "armor.feet"))]}

    def falls(self, slot: str) -> float:
        """Wie oft ein Stück seiner Ausrüstung liegen bleibt: die Zahl der nächsten Klasse, die davon spricht (`setDropChance`), sonst die 8,5 % von Minecraft. Drei Waffen fallen
        per Script: die der Mini-Bosse (boss/hueter/mini.js, `weapon`) und das Schwert der Herrscher (war/realm/castle.js)."""
        if self.name in ("crypt_king", "gorrak", "realm_lord"):
            return 0
        for name in self.chain:
            if found := re.search(rf"setDropChance\((?:slot|EquipmentSlot\.{slot}), ([\d.]+)f\)", java(name)):
                return float(found[1])
        return 0.085

    # ------------------------------------------------------------------ Ziele

    def who(self, goal):
        """Filter für die Ziele eines Java-Ziels: [(Filter, Beschreibung)]."""
        whom, hits = goal.get("whom", ""), goal.get("hits", [])
        if whom.endswith(("player.Player", "ServerPlayer")):
            return family("player")
        if whom.endswith("SoldierEntity"):
            return family("kaw_soldier")
        if whom.endswith("dragon.DragonEntity"):
            return family("kaw_dragon")
        if whom.endswith("AbstractVillager"):
            return {"any_of": [family("villager"), family("wandering_trader")]}
        if whom.endswith("villager.VillagerEntity"):
            return family("kaw_people")
        if whom.endswith("BanditEntity"):
            return family("kaw_bandit")
        if whom.endswith("AbstractFish"):
            return family("fish")
        if len(hits) > 60:
            if any(h.endswith(":cow") or h.endswith(":cattle") for h in hits):
                return {"all_of": [family("mob"), {"none_of": [family("monster"), family("kaw_people"), family("player")]}]}
            return {"all_of": [family("monster"), {"none_of": [family("creeper"), family("kaw_friend")]}]}
        names = sorted({VANILLA_FAMILY.get(h.split(":")[1], h.split(":")[1]) for h in hits})
        if not names:
            return None
        return family(names[0]) if len(names) == 1 else {"any_of": [family(n) for n in names]}

    def goals(self):
        c = self.c
        targets = []
        for goal in self.v.get("goals", []):
            if not isinstance(goal, dict):
                continue
            p, f = goal["priority"], goal["fields"]
            kinds = [k.split(".")[-1] for k in goal["class"]]
            speed = rnd(f.get("speedModifier", 1.0), 2)
            has = lambda n: n in kinds
            if has("FloatGoal"):
                self.add("float", {"priority": p})
            elif has("MeleeAttackGoal") or has("ZombieAttackGoal"):
                self.add("melee_box_attack", {"priority": p, "speed_multiplier": speed or 1, "track_target": True, "cooldown_time": 1,
                                              "horizontal_reach": 0.8 if self.v["width"] < 1.6 else 1.4})
            elif has("RangedAttackGoal") or has("RangedBowAttackGoal") or has("RangedCrossbowAttackGoal"):
                ticks = f.get("attackIntervalMax", f.get("attackIntervalMin", 40))
                radius = f.get("attackRadius") or (f.get("attackRadiusSqr", 225) ** 0.5)
                self.add("ranged_attack", {"priority": p, "attack_interval": {"min": rnd(max(20, ticks) / 20, 1), "max": rnd(max(20, ticks) / 20 + 1, 1)},
                                           "attack_range": {"min": 0, "max": rnd(min(24, radius), 1)}, "speed_multiplier": speed or 1})
                c.setdefault("minecraft:shooter", {"def": "minecraft:arrow"})
            elif has("WaterAvoidingRandomFlyingGoal") or has("RandomFloatAroundGoal"):
                self.add("random_hover", {"priority": p, "xz_dist": 8, "y_dist": 4, "y_offset": -1, "interval": 1, "hover_height": {"min": 1, "max": 4}})
            elif has("RandomSwimmingGoal"):
                self.add("random_swim", {"priority": p, "speed_multiplier": speed, "xz_dist": 16, "y_dist": 6, "interval": 0 if f.get("interval", 0) < 20 else f["interval"]})
            elif has("RandomStrollGoal"):
                self.add("random_stroll", {"priority": p, "speed_multiplier": speed, "xz_dist": 10, "y_dist": 7, "interval": f.get("interval", 120)})
            elif has("LookAtPlayerGoal"):
                self.add("look_at_player", {"priority": p, "look_distance": f.get("lookDistance", 8), "probability": f.get("probability", 0.02)})
            elif has("RandomLookAroundGoal"):
                self.add("random_look_around", {"priority": p})
            elif has("PanicGoal") and not self.isa("Bosses"):
                self.add("panic", {"priority": p, "speed_multiplier": speed})
            elif has("BreedGoal"):
                self.add("breed", {"priority": p, "speed_multiplier": speed})
            elif has("TemptGoal") and goal.get("items"):
                self.add("tempt", {"priority": p, "speed_multiplier": speed, "items": [item(i) for i in goal["items"][:24]]})
            elif has("FollowParentGoal"):
                self.add("follow_parent", {"priority": p, "speed_multiplier": speed})
            elif has("AvoidEntityGoal"):
                who = self.who(goal)
                if who:
                    far = rnd(f.get("maxDist", 8))
                    entry = {"filters": who, "max_dist": far, "walk_speed_multiplier": rnd(f.get("walkSpeedModifier", 1)), "sprint_speed_multiplier": rnd(f.get("sprintSpeedModifier", 1.2))}
                    # (gemessen: ohne max_dist am Ziel selbst – sonst drei Blöcke – zögern sie sekundenlang)
                    self.add("avoid_mob_type", {"priority": p, "max_dist": 0, "max_flee": 0, "sprint_distance": 7, "entity_types": []})
                    avoid = c["minecraft:behavior.avoid_mob_type"]
                    avoid["entity_types"].append(entry)
                    avoid["max_dist"] = max(avoid["max_dist"], far)
                    avoid["max_flee"] = rnd(avoid["max_dist"] + 4)
            elif has("OpenDoorGoal"):
                self.add("open_door", {"priority": p, "close_door_after": True})
            elif has("MoveTowardsRestrictionGoal"):
                self.add("move_towards_home_restriction", {"priority": p, "speed_multiplier": speed})
                c.setdefault("minecraft:home", {"restriction_radius": 16, "restriction_type": "random_movement"})
            elif has("LeapAtTargetGoal"):
                self.add("leap_at_target", {"priority": p, "yd": rnd(f.get("yd", 0.4)), "must_be_on_ground": True})
            elif has("RestrictSunGoal"):
                self.add("restrict_sun", {"priority": p})
            elif has("FleeSunGoal"):
                self.add("flee_sun", {"priority": p, "speed_multiplier": speed})
            elif has("SitWhenOrderedToGoal"):
                self.sitting = p
            elif has("FollowOwnerGoal"):
                self.following = {"priority": p, "speed_multiplier": speed, "start_distance": rnd(f.get("startDistance", 10)), "stop_distance": rnd(f.get("stopDistance", 2))}
            elif has("RunAroundLikeCrazyGoal"):
                self.crazy = p
        for goal in self.v.get("targets", []):
            if not isinstance(goal, dict):
                continue
            kinds = [k.split(".")[-1] for k in goal["class"]]
            p, f = goal["priority"], goal["fields"]
            if "HurtByTargetGoal" in kinds:
                spared = [{"test": "is_family", "subject": "other", "operator": "!=", "value": kin} for kin in SPARES.get(self.name, ())]
                self.add("hurt_by_target", {"priority": p, **({"entity_types": [{"filters": {"all_of": spared}, "max_dist": 64}]} if spared else {})})
                self.alerts = bool(f.get("alertSameType", False))
            elif "OwnerHurtByTargetGoal" in kinds:
                self.owner = True
                self.tame_goals["minecraft:behavior.owner_hurt_by_target"] = {"priority": p}
            elif "OwnerHurtTargetGoal" in kinds:
                self.tame_goals["minecraft:behavior.owner_hurt_target"] = {"priority": p}
            elif "NearestAttackableTargetGoal" in kinds or goal.get("whom") and "TargetGoal" in kinds:
                who = self.who(goal)
                if who:
                    targets.append((p, who, bool(f.get("mustSee", True))))
        # Soldaten und Reiter greifen Spieler nur auf Befehl an, Bosse wachen selbst (Script)
        if self.isa("SoldierEntity") or self.name in PEOPLE or self.isa("CitizenEntity") or self.isa("villager.VillagerEntity"):
            targets = [t for t in targets if t[1] != family("player")]
        if targets:
            targets.sort(key=lambda t: t[0])
            distance = self.c["minecraft:follow_range"]["value"]
            self.add("nearest_attackable_target", {"priority": targets[0][0], "must_see": True, "must_see_forget_duration": 8, "reselect_targets": True, "within_radius": distance,
                                                   "entity_types": [{"filters": who, "max_dist": distance, "priority": i} for i, (_, who, _) in enumerate(targets)]})
        if self.boss and "minecraft:behavior.look_at_target" not in c:
            self.add("look_at_target", {"priority": 3})

    def add(self, name, value):
        self.c.setdefault(f"minecraft:behavior.{name}", value)

    # ------------------------------------------------------------------ Tiere

    def animals(self):
        c, v = self.c, self.v
        food = [item(i) for i in v.get("food") or []]
        baby = self.isa("animal.Animal")
        if self.isa("DragonEntity") or not self.isa("AgeableMob"):
            baby = False
        if baby:                                             # (Härte der Welt: Junge wachsen halb so schnell, Eltern warten doppelt so lange wie in Java üblich)
            self.groups["kaw:baby"] = {"minecraft:is_baby": {}, "minecraft:scale": {"value": 0.5},
                                       "minecraft:ageable": {"duration": 2400, "feed_items": food or ["wheat"], "grow_up": {"event": "minecraft:ageable_grow_up", "target": "self"}}}
            self.groups["kaw:adult"] = {"minecraft:scale": {"value": 1}}
            if food:
                self.groups["kaw:adult"]["minecraft:breedable"] = {"require_tame": bool(self.name in TAME), "breed_items": food[:32], "breeds_with": {self.identifier: {}}, "breed_cooldown": 600}
                inherit = {"property_inheritance": {"kingdomsatwar:look": {}}} if self.look and len(self.look.look_keys) > 1 else {}
                c["minecraft:offspring"] = {"offspring_pairs": {self.identifier: self.identifier}, **inherit}
            self.events["minecraft:entity_born"] = {"add": {"component_groups": ["kaw:baby"]}}
            self.events["minecraft:ageable_grow_up"] = {"remove": {"component_groups": ["kaw:baby"]}, "add": {"component_groups": ["kaw:adult"]}}
            chance = 5 if self.isa("animal.Animal") else 0
            self.events["minecraft:entity_spawned"] = {"randomize": [{"weight": 100 - chance, "add": {"component_groups": ["kaw:adult"]}},
                                                                     *([{"weight": chance, "add": {"component_groups": ["kaw:baby"]}}] if chance else [])]}
        if self.name in TAME:
            items, chance = TAME[self.name]
            tame = {"minecraft:is_tamed": {}, "minecraft:persistent": {}}
            if getattr(self, "sitting", None) is not None or self.name in ("griffin",):
                tame["minecraft:sittable"] = {}
                tame["minecraft:behavior.stay_while_sitting"] = {"priority": 1}
            if getattr(self, "following", None):
                tame["minecraft:behavior.follow_owner"] = self.following
            tame.update(self.tame_goals)
            self.groups["kaw:wild"] = {"minecraft:tameable": {"probability": chance, "tame_items": items, "tame_event": {"event": "minecraft:on_tame", "target": "self"}}}
            self.groups["kaw:tame"] = tame
            self.events["minecraft:on_tame"] = {"remove": {"component_groups": ["kaw:wild"]}, "add": {"component_groups": ["kaw:tame"]}}
            first = self.events.get("minecraft:entity_spawned")
            if first:
                for option in first["randomize"]:
                    option["add"]["component_groups"].append("kaw:wild")
            else:
                self.events["minecraft:entity_spawned"] = {"add": {"component_groups": ["kaw:wild"]}}

    def riding(self):
        if self.name in RIDE:
            seats = RIDE[self.name]
            self.c["minecraft:rideable"] = {"seat_count": len(seats), "family_types": ["player"], "interact_text": "action.interact.ride.horse",
                                            "seats": [{"position": s, "min_rider_count": i, "max_rider_count": len(seats)} if len(seats) > 1 else {"position": s} for i, s in enumerate(seats)]}

    # ------------------------------------------------------------------ Schreiben

    def build(self, more):
        self.tame_goals = {}
        self.basics()
        self.goals()
        self.animals()
        self.riding()
        if self.look and len(self.look.look_keys) > 1:
            self.properties["kingdomsatwar:look"] = {"type": "int", "range": [0, len(self.look.look_keys) - 1], "default": 0, "client_sync": True}
        if self.look and self.look.poses:
            self.properties["kingdomsatwar:poses"] = {"type": "int", "range": [0, 2 ** (max(self.look.poses.values()) + 1) - 1], "default": 0, "client_sync": True}
        if self.isa("dragon.DragonEntity") or self.name == "warhorse":
            self.properties["kingdomsatwar:armor"] = {"type": "int", "range": [0, 12], "default": 0, "client_sync": True}
        # Im Kreativmenü liegt nur, was in Java ein Ei mit Bild und Namen hat (sonst stünde dort ein roher Schlüssel); der Spielleiter ruft alles andere selbst
        description = {"identifier": self.identifier, "is_spawnable": self.identifier.startswith("minecraft:") or has_egg(self.ctx, self.name), "is_summonable": True}
        entity = {"description": description, "component_groups": self.groups, "components": self.c, "events": self.events}
        for data in more:
            for name in data.get("remove", []):
                self.c.pop(name, None)
            shift(self.c, self.groups, data)
            merge(self.properties, data.get("properties", {}))
            merge(description, data.get("description", {}))
            for part in ("components", "component_groups", "events"):
                merge(entity[part], data.get(part, {}))
        if self.properties:
            description["properties"] = self.properties
        self.ctx.write("bp", f"entities/{self.name}.json", {"format_version": FORMAT, "minecraft:entity": {k: x for k, x in entity.items() if x or k == "components"}})


def simple(ctx, name, identifier, look, more):
    """Wesen ohne Verstand: Geschosse, Fahrzeuge, Zahnräder. Geschosse bekommen den Baustein projectile, der Rest steht still."""
    v = ctx.entities.get(f"kingdomsatwar:{name}")
    if v is None:
        return False
    chain = " ".join(v.get("class", []))
    c = {"minecraft:type_family": {"family": ["kaw", name, "inanimate"]}, "minecraft:collision_box": {"width": rnd(max(0.1, v["width"]), 2), "height": rnd(max(0.1, v["height"]), 2)},
         "minecraft:conditional_bandwidth_optimization": {}}
    if "Projectile" in chain or "Arrow" in chain:
        c["minecraft:projectile"] = {"on_hit": {"remove_on_hit": {}}, "power": 1.6, "gravity": 0.0 if "Hurting" in chain else 0.05, "inertia": 1, "anchor": "eye_height", "offset": [0, -0.1, 0]}
        c["minecraft:physics"] = {}
    else:
        c["minecraft:health"] = {"value": 60, "max": 60}
        c["minecraft:physics"] = {}
        c["minecraft:pushable_by_block"] = {}
        if name not in MOMENTARY:
            c["minecraft:persistent"] = {}
        c["minecraft:knockback_resistance"] = {"value": 1}
    if name in MOMENTARY:
        c["minecraft:transient"] = {}
    properties = {}
    if look and len(look.look_keys) > 1:
        properties["kingdomsatwar:look"] = {"type": "int", "range": [0, len(look.look_keys) - 1], "default": 0, "client_sync": True}
    description = {"identifier": identifier, "is_spawnable": False, "is_summonable": True}
    entity = {"description": description, "component_groups": {}, "components": c, "events": {}}
    for data in more:
        for key in data.get("remove", []):
            c.pop(key, None)
        merge(properties, data.get("properties", {}))
        merge(description, data.get("description", {}))
        for part in ("components", "component_groups", "events"):
            merge(entity[part], data.get(part, {}))
    if properties:
        description["properties"] = properties
    ctx.write("bp", f"entities/{name}.json", {"format_version": FORMAT, "minecraft:entity": {k: x for k, x in entity.items() if x or k == "components"}})
    return True


def run(ctx, vanilla, looks, skip):
    more = extras()
    count = 0
    for full, v in ctx.entities.items():
        name = full.split(":")[1]
        if name in skip or name in vanilla and name not in OWN_MIND:
            continue
        identifier = vanilla.get(name, full)
        look = looks.get(name)
        if "attributes" in v and v.get("goals") is not None:
            Mind(ctx, name, identifier, look).build(more.get(name, []))
        else:
            simple(ctx, name, identifier, look, more.get(name, []))
        ctx.text_from(f"entity.{full}.name", v["name"])
        if has_egg(ctx, name) and name not in vanilla:
            ctx.text_from(f"item.spawn_egg.entity.{full}.name", f"item.kingdomsatwar.{name}_spawn_egg")
        count += 1
    for name, identifier in vanilla.items():
        ctx.text_from(f"entity.{identifier.split(':')[1]}.name", f"entity.kingdomsatwar.{name}")
        ctx.text_from(f"item.spawn_egg.entity.{identifier.split(':')[1]}.name", f"item.kingdomsatwar.{name}_spawn_egg")
    # Eisbär, Ozelot und Pilzkuh tragen die Gestalt unserer Tiere (entity_table.py: „twins“), also auch deren Namen
    for twin, name in (("polar_bear", "bear"), ("ocelot", "wildcat"), ("mooshroom", "cattle")):
        ctx.text_from(f"entity.{twin}.name", f"entity.kingdomsatwar.{name}")
        ctx.text_from(f"item.spawn_egg.entity.{twin}.name", f"item.kingdomsatwar.{name}_spawn_egg")
    old_eggs(ctx)
    ctx.report(f"{count} mit Verhalten")
