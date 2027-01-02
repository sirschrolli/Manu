"""Was der Umwandler über einzelne Wesen wissen muss und den Aufzeichnungen nicht ansieht: welche Abfrage des Spiels welche Haltung auslöst,
wer sein Aussehen nach dem Biom wählt, was ein Schalter am Modell zeigt.

Felder je Wesen:
  look_variable   Formel für die Nummer der Gestalt (sonst die Eigenschaft kingdomsatwar:look)
  initialize, pre_animation, scale, scripts, description   wie in der Bedrock-Datei
  poses           Haltung -> Bedingung ("" = weglassen; ohne Eintrag schaltet sie ein Script über die Eigenschaft kingdomsatwar:poses)
  seconds         Haltung -> Dauer des Übergangs
  triggers        Geste -> Bedingung, die sie von selbst startet
  held            Gesten, die am Ende stehen bleiben, solange die Bedingung gilt
  parts           Teil des Modells -> Bedingung, unter der es zu sehen ist
  armor           Formel für die Nummer des Panzers (0 = keiner)
  layers          Schichten, die der Export nicht kennt: Name -> { texture, when, cubes } (siehe Look.own_layer)
  java            Klasse mit dem Modell, wie es jetzt ist (nur wenn es sich seit dem Export geändert hat)
  skip            Haltungen und Gesten, die Bedrock nicht braucht
  upright         die aufgezeichnete Lage (umgekippt, zitternd, versunken) nicht übernehmen
  rest_as         eine andere Aufzeichnung als Grundhaltung nehmen (etwa: Fische schwimmen)
  moved           Haltung -> Stärke (0 bis 1), mit der das Gerät sie selbst zeigt; ein Script darf sie daneben einschalten (siehe MOVED)
  halt            Regler -> wie weit die Fahrt schon da ist: Bei diesen ist die Ruhe in voller Fahrt aufgezeichnet (siehe Look.halted)
Flügelschläge und Schwanzschläge, die in Java eine Uhr im Wesen antreibt, stehen in entity_waves.py."""

# ---- Biome: Marken von Bedrock und eigene Biome
TAIGA = "query.entity_biome_has_any_tags('taiga')"
# (Schnee liegt auch im Hain, an verschneiten Stränden und in der Schneetaiga: Die heißt bei Bedrock nur „cold“ und „taiga“)
SNOWY = f"(query.entity_biome_has_any_tags('frozen', 'ice', 'ice_plains', 'spawns_snow_foxes') || (query.entity_biome_has_any_tags('cold') && {TAIGA}))"
DRY = "query.entity_biome_has_any_tags('desert', 'mesa', 'savanna')"
JUNGLE = "query.entity_biome_has_any_tags('jungle')"
WET = "query.entity_biome_has_any_tags('swamp', 'mangrove_swamp', 'kaw_mist_moor')"
# (nach Marken, nicht nach Kennungen: Die Oberwelt besteht aus unseren Nachbauten, kingdomsatwar:mc_roofed_forest …)
DARK = "query.entity_biome_has_any_tags('roofed', 'pale_garden')"
WOOD = f"(query.entity_biome_has_any_tags('forest', 'flower_forest', 'grove', 'kaw_primeval_forest') && !{TAIGA})"
COLD = "query.entity_biome_has_any_tags('spawns_cold_variant_farm_animals', 'spawns_white_rabbits', 'kaw_frost_peaks')"
RIVER = "query.entity_biome_has_any_tags('river')"
SOUL = "query.entity_biome_has_any_tags('soulsand_valley')"
BASALT = "query.entity_biome_has_any_tags('basalt_deltas')"
CRIMSON = "query.entity_biome_has_any_tags('crimson_forest')"
NETHER = "query.entity_biome_has_any_tags('nether')"
DEEP = "query.position(1) < 40"


def chosen(*lines):
    """Einmal je Wesen (beim ersten Bild) festgelegt: t.r ist eine Zufallszahl von 0 bis 100."""
    return {"look_variable": "variable.look", "initialize": ["variable.look = 0;", "variable.chosen = 0;"],
            "pre_animation": ["variable.chosen < 1 ? { t.r = math.random(0, 100); " + " ".join(lines) + " variable.chosen = 1; };"]}


def pick(*weights):
    """Zufall nach Gewichten: pick(60, 25, 15) -> 0, 1 oder 2."""
    text, total = str(len(weights) - 1), sum(weights)
    edge = total
    for i in range(len(weights) - 2, -1, -1):
        edge -= weights[i + 1]
        text = f"(t.r < {round(100 * edge / total, 1)} ? {i} : {text})"
    return f"variable.look = {text};"


def case(*pairs):
    """case((Bedingung, Nummer), …, sonst)"""
    text = str(pairs[-1])
    for condition, value in reversed(pairs[:-1]):
        text = f"({condition} ? {value} : {text})"
    return f"variable.look = {text};"


HUMANOID_SKIP = ["is_crouching", "is_passenger", "is_fall_flying", "crouching", "passenger", "fall_flying", "converting", "shaking"]
WALKER = {"is_aggressive": "query.has_target", "aggressive": "query.has_target", "converting": "", "drowned": "", "shaking": "", "sheared": ""}
TARGET = "query.has_target"

SADDLED, CHESTED, TAMED = "query.is_saddled", "query.is_chested", "query.is_tamed"


def when(condition, *parts):
    """Teile des Modells, die alle unter derselben Bedingung zu sehen sind (ein verborgenes Teil verbirgt in Bedrock nicht, was an ihm hängt)."""
    return {part: condition for part in parts}


ANTLERS = [f"antler_{side}{part}" for side in "lr" for part in ("", "_tine1", "_tine2", "_crown")]
WOOL = [f"wool_{part}" for part in ("head", "body", "front_left_leg", "front_right_leg", "hind_left_leg", "hind_right_leg")]


#: Hörner der Ziegen je Rasse; kingdomsatwar:horns sagt, welche noch dran sind (1 links, 2 rechts)
HORNS = {f"horn_{kind}{part}_{side}": f"query.property('kingdomsatwar:look') == {i} && math.mod(math.floor(query.property('kingdomsatwar:horns') / {bit}), 2) == 1 && !query.is_baby"
         for i, (kind, parts) in enumerate([("ibex", ("", "_mid", "_tip")), ("chamois", ("", "_tip")), ("snow", ("", "_tip")), ("domestic", ("", "_tip"))]) for part in parts for side, bit in (("l", 1), ("r", 2))}
#: Wollfarben (ColorLerper: die Farbstoffe auf drei Viertel abgedunkelt, Weiß fast ganz hell), in der Reihenfolge der Farbstoffe
FLEECE = ["e6e6e6"] + ["".join(f"{int(int(c[i:i + 2], 16) * 0.75):02x}" for i in (0, 2, 4)) for c in (
    "f9801d", "c74ebd", "3ab3da", "fed83d", "80c71f", "f38baa", "474f52", "9d9d97", "169c9c", "8932b8", "3c44aa", "835432", "5e7c16", "b02e26", "1d1d21")]


TABLE = {
    # ---- Geweih, Sattel, Packtaschen, Geschirr: im Export verborgen, im Spiel von einem Schalter abhängig
    "primeval_elk": {"parts": {**when("query.property('kingdomsatwar:bull') && !query.is_baby", "antler_l", "antler_r", "antler_l_palm", "antler_r_palm"),
                               **when(SADDLED, "saddle", "bridle"), **when(CHESTED, "chest_l", "chest_r")}},
    "mammoth": {"parts": {"saddle": SADDLED, "bags": CHESTED, **when("!query.is_baby", *(f"tusk_{side}{part}" for side in "lr" for part in ("", "_a", "_mid", "_b", "_tip")))}},
    "giant_turtle": {"parts": {"saddle": SADDLED}},
    "griffin": {"layers": {"sattel": {"texture": "griffin/griffin_saddle", "when": SADDLED, "cubes": {"body": [
        # Decke, Sitz, Vorder- und Hinterzwiesel, Bauchgurt, zwei Satteltaschen
        [0, 0, -4.5, -4.5, 0, 9, 5, 7, 0.3], [0, 12, -3.5, -6.25, 0.5, 7, 2, 6], [26, 12, -1.5, -7.5, -0.25, 3, 2, 2], [36, 12, -3, -7.75, 5, 6, 2, 2],
        [0, 20, -4.5, -4.5, 3.5, 9, 9, 1, 0.45], [44, 0, 4.4, -3.5, 5, 2, 3, 3], [44, 0, -6.4, -3.5, 5, 2, 3, 3]]}}}},
    "truffle_pig": {"parts": {"harness": TAMED}},
    "bloodhound": {"parts": {"collar": TAMED}},
    # blaugrau, weiß, braun; am Bein die Post: Briefröhrchen oder Beutel
    "carrier_pigeon": {"keep": (0, 3, 4), "parts": {"ring": TAMED, "capsule": "query.property('kingdomsatwar:cargo') == 1", "pouch": "query.property('kingdomsatwar:cargo') == 2"}},
    "basilisk": {"states": {"names": ["", "_stone"], "index": "query.property('kingdomsatwar:stone')"}},
    "owl": {"parts": {"lids": "math.mod(query.property('kingdomsatwar:poses'), 2) == 1"}},
    "deer": {"parts": when("query.property('kingdomsatwar:stag') && !query.is_baby", *ANTLERS)},
    "moon_stag": {"parts": when("query.property('kingdomsatwar:stag') && !query.is_baby", *ANTLERS)},
    "storm_gull": {"mouth": "jaw"},
    # ------------------------------------------------------------------ Hof und Weide
    # (Pilzkühe erscheinen im Spiel von selbst, Eisbär und Ozelot nur noch aus Eiern und in alten Welten)
    "cattle": {"twins": {"minecraft:mooshroom": 4}, "poses": {"head_eat_position": "query.is_grazing", "head_eat_angle": "", "flap": "", "flap_speed": "", "ramming_x_head_rot": "", "jump_completion": "",
                         "left_horn": "", "right_horn": "", "sheared": "", "saddled": ""}},
    "sheep": {"keep": (0, 1, 2), "only_grown": ("horn",), "fleece": {"parts": WOOL, "colors": FLEECE, "index": "query.property('kingdomsatwar:wool')"}, "parts": when("!query.is_sheared && !query.is_baby", *WOOL), "poses": {"head_eat_position": "query.is_grazing", "head_eat_angle": "query.is_grazing", "flap": "", "flap_speed": "", "ramming_x_head_rot": "", "jump_completion": "",
                        "left_horn": "", "right_horn": "", "sheared": "", "saddled": ""}},
    "pig": {"parts": {"saddle": SADDLED}, "poses": {"head_eat_position": "", "head_eat_angle": "", "flap": "", "flap_speed": "", "ramming_x_head_rot": "", "jump_completion": "", "left_horn": "",
                      "right_horn": "", "sheared": "", "saddled": ""}},
    "chicken": {"only_grown": ("sickle",), "poses": {"head_eat_position": "", "head_eat_angle": "", "flap": "", "flap_speed": "!query.is_on_ground", "ramming_x_head_rot": "", "jump_completion": "",
                          "left_horn": "", "right_horn": "", "sheared": "", "saddled": ""}},
    "goat": {"parts": HORNS, "poses": {"head_eat_position": "", "head_eat_angle": "", "flap": "", "flap_speed": "", "ramming_x_head_rot": "query.is_ram_attacking || query.is_charging",
                       "jump_completion": "", "left_horn": "", "right_horn": "", "sheared": "", "saddled": ""}},
    "hare": {"look_variable": "variable.look",
             "pre_animation": ["variable.look = query.variant == 1 ? 1 : (query.variant == 3 ? 4 : (query.variant == 4 ? 2 : (query.variant == 5 ? 3 : (query.variant == 99 ? 5 : 0))));"],
             "poses": {"head_eat_position": "", "head_eat_angle": "", "flap": "", "flap_speed": "", "ramming_x_head_rot": "", "jump_completion": "!query.is_on_ground",
                       "left_horn": "", "right_horn": "", "sheared": "", "saddled": ""}, "seconds": {"jump_completion": 0.12}},
    # Farbe 0 weiß, 1 creme, 2 Fuchs, 3 braun, 4 schwarz, 5 grau, 6 dunkelbraun; Abzeichen 2 und 3 sind gescheckt
    "horse": {"look_variable": "variable.look",
              # Harnische der Mod: Sie liegen im Rüstungsplatz des Pferdes (scripts/companions/beasts/horse.js)
              "own_armor": "variable.harnisch",
              "pre_animation": ["variable.look = (query.mark_variant == 2 || query.mark_variant == 3) ? 4 : (query.mark_variant == 4 ? 8 : (query.variant == 2 ? 0 : "
                                "(query.variant == 3 ? 1 : (query.variant == 4 ? 2 : (query.variant == 0 || query.variant == 5 ? 3 : (query.variant == 6 ? 6 : "
                                "(query.mark_variant == 1 ? 5 : 7)))))));",
                                "variable.harnisch = query.is_item_name_any('slot.armor.body', 'kingdomsatwar:steel_barding') ? 2 : (query.is_item_name_any('slot.armor.body', 'kingdomsatwar:chain_barding') "
                                "? 1 : (query.is_item_name_any('slot.armor.body', 'kingdomsatwar:mithril_barding') ? 3 : 0));"],
              "armor": "query.armor_texture_slot(4)",
              "poses": {"has_chest": "", "mule": "", "armored": "", "ridden": "", "animate_tail": "", "eat": "query.is_grazing", "stand": "query.is_standing", "feeding": ""}},
    "warhorse": {"armor": "query.property('kingdomsatwar:armor')",
                 "poses": {"has_chest": "", "mule": "", "armored": "", "ridden": "", "animate_tail": "", "eat": "query.is_grazing", "stand": "query.is_standing", "feeding": ""}},
    "donkey": {"parts": {"left_chest": "query.is_chested", "right_chest": "query.is_chested"},
               "poses": {"has_chest": "", "mule": "", "armored": "", "ridden": "", "animate_tail": "", "eat": "query.is_grazing", "stand": "query.is_standing", "feeding": ""}},
    "mule": {"parts": {"left_chest": "query.is_chested", "right_chest": "query.is_chested"},
             "poses": {"has_chest": "", "mule": "", "armored": "", "ridden": "", "animate_tail": "", "eat": "query.is_grazing", "stand": "query.is_standing", "feeding": ""}},
    "zombie_horse": {**chosen(pick(60, 40)), "armor": "query.armor_texture_slot(4)",
                     "poses": {"has_chest": "", "mule": "", "armored": "", "ridden": "", "animate_tail": "", "eat": "query.is_grazing", "stand": "query.is_standing", "feeding": ""}},
    "skeleton_horse": {**chosen(pick(70, 30)),
                       "poses": {"has_chest": "", "mule": "", "armored": "", "ridden": "", "animate_tail": "", "eat": "query.is_grazing", "stand": "query.is_standing", "feeding": ""}},
    # ------------------------------------------------------------------ Wildtiere
    "wolf": {"look_variable": "variable.look",
             "pre_animation": ["variable.look = query.variant == 1 || query.variant == 5 ? 1 : (query.variant == 2 ? 2 : (query.variant == 3 ? 3 : "
                               "(query.variant == 6 || query.variant == 7 ? 4 : (query.variant == 4 ? 5 : 0))));"],
             "states": {"names": ["", "_angry"], "index": "query.is_angry"}, "parts": {"collar": "query.is_tamed"},
             "poses": {"angry": "query.is_angry", "sitting": "query.is_sitting", "tail_angle": "query.is_angry", "head_roll_angle": "query.is_interested",
                       "shake_anim": "query.is_shaking_wetness", "wet_shade": ""}},
    "fox": {"mouth": "nose", "states": {"names": ["", "_sleep"], "index": "query.is_sleeping"}, "poses": {"head_roll_angle": "query.is_interested", "crouch": "query.is_stalking && query.is_on_ground", "sleeping": "query.is_sleeping",
                      "sitting": "query.is_sitting || query.property('kingdomsatwar:mode') == 1", "faceplanted": "", "pouncing": "query.is_stalking && !query.is_on_ground"}},
    # Zum Graben zieht er die Hacke vom Gürtel (sonst schlüge er mit der leeren Faust auf den Fels)
    "kobold": {"parts": {"pick": "variable.p_dig > 0.3", "pick_belt": "variable.p_dig <= 0.3"}},
    # Mund der Mimik: 1 offen, 2 kaut, 3 ein Spalt (entity_waves.py); beißt sie zu, klappt der Deckel von selbst auf. Als Truhe mit geschlossenem Deckel ist von ihr nichts da, und
    # durch den Spalt schaut nur die Zungenspitze: Zähne sieht man erst, wenn sie erwacht (MimicModel)
    "mimic": {"java": "MimicGeometry", "poses": {"lid": "query.property('kingdomsatwar:mouth') == 1 || (query.property('kingdomsatwar:mouth') == 2 && math.sin(query.life_time * 1200) > 0) || variable.attack_time > 0"},
              "seconds": {"lid": 0.12},
              # außen ist sie die Truhe von Minecraft (deren Bild, nur beim Namen genannt): Sie gleicht jeder anderen
              "layers": {"truhe": {"texture": "textures/entity/chest/normal", "size": (64, 64), "cubes": {
                  "body": [[0, 19, -7, 14, -7, 14, 10, 14]], "lid": [[0, 0, -7, -5, -14, 14, 5, 14], [0, 0, -1, -2, -15, 2, 4, 1]]}}},
              "parts": {**when("variable.p_legs > 0.01", "left_front_leg", "right_front_leg", "left_hind_leg", "right_hind_leg"), **when("variable.p_lid > 0.05", "tongue", "tongue_mid", "tongue_tip"),
                        **when("variable.p_lid > 0.005 || variable.p_legs > 0.01", "body", "lid"), **when("variable.p_lid > 0.12 || variable.p_legs > 0.01", "teeth", "lid_teeth")}},
    # Wesenszüge in der Reihenfolge des Spiels: gewöhnlich, faul, besorgt, verspielt, braun, schwach, angriffslustig
    "panda": {"look_variable": "query.variant", "more": [(f"panda/panda_{face}",) for face in ("lazy", "worried", "playful", "brown", "weak", "aggressive")],
              "poses": {"sit": "query.sit_amount > 0", "lie_on_back": "query.lie_amount > 0", "roll": "query.roll_counter > 0", "unhappy": "query.unhappy_counter > 0"}},
    # Bedrock: 0 weiß, 1 Smoking, 2 rot, 3 Siam, 4 britisch, 5 Glückskatze, 6 Perser, 7 Ragdoll, 8 getigert, 9 schwarz, 10 Jellie
    "cat": {"look_variable": "variable.look",
            "pre_animation": ["variable.look = query.variant == 1 ? 6 : (query.variant == 2 ? 1 : (query.variant == 3 ? 2 : (query.variant == 4 ? 3 : (query.variant == 5 ? 4 : "
                              "(query.variant == 6 || query.variant == 0 ? 5 : (query.variant == 9 ? 7 : (query.variant == 7 ? 5 : 0)))))));"],
            "parts": {"collar": "query.is_tamed && variable.look != 5", "collar_fluffy": "query.is_tamed && variable.look == 5"},
            "poses": {"fluffy": "", "lying_on_top_of_sleeping_player": "", "sprinting": "query.is_sprinting", "sitting": "query.is_sitting", "lie_down": "query.is_laying_down",
                      "lie_down_amount_tail": "", "relax_state_one": ""}},
    "parrot": {"look_variable": "query.variant", "poses": {"flap_angle": "!query.is_on_ground"}},
    "bee": {**chosen(f"variable.look = t.r < ({SNOWY} || {TAIGA} || query.entity_biome_has_any_tags('meadow', 'extreme_hills') ? 30 : 75) ? 0 : 1;"),
            "states": {"names": ["", "_nectar", "_angry", "_angry_nectar"], "index": "query.property('minecraft:has_nectar') + query.is_angry * 2"},
            "poses": {"roll": "", "has_stinger": "", "angry": "query.is_angry", "has_nectar": ""}},
    "bat": {**chosen(f"variable.look = ({JUNGLE} || {WET}) ? (t.r < 20 ? 0 : (t.r < 40 ? 1 : 2)) : (t.r < 50 ? 0 : (t.r < 97 ? 1 : 2));"),
            "triggers": {"fly": "!query.is_resting", "rest": "query.is_resting"}, "loops": ["fly", "rest"]},
    "armadillo": {**chosen("variable.look = t.r < (query.entity_biome_has_any_tags('savanna') ? 40 : 75) ? 0 : 1;"),
                  "parts": {"cube": "variable.rolled", "body": "!variable.rolled", "head": "!variable.rolled", "tail": "!variable.rolled"},
                  "extra_pre": ["variable.rolled = query.property('minecraft:armadillo_state') != 'unrolled';"],
                  "poses": {"hiding_in_shell": ""}, "skip": ["roll_out", "roll_up", "peek"]},
    "camel": {**chosen(f"variable.look = {SNOWY} || ({DRY} && !query.entity_biome_has_any_tags('desert')) ? 1 : 0;"),
              "poses": {"ridden": "", "jump_cooldown": ""}, "triggers": {"sit_pose": "query.is_sitting", "dash": "query.has_dash_cooldown && !query.is_on_ground"}, "held": ["sit_pose"],
              "skip": ["sit", "sit_up", "idle"]},
    "camel_husk": {**chosen(pick(60, 40)), "poses": {"ridden": "", "jump_cooldown": ""},
                   "triggers": {"sit_pose": "query.is_sitting", "dash": "query.has_dash_cooldown && !query.is_on_ground"}, "held": ["sit_pose"], "skip": ["sit", "sit_up", "idle"]},
    "llama": {"parts": when(CHESTED, "left_chest", "right_chest"), "look_variable": "query.variant", "poses": {"trader_llama": ""}, "armor": "query.armor_texture_slot(1)"},
    "trader_llama": {"look_variable": "query.variant", "poses": {"trader_llama": ""}, "armor": "query.armor_texture_slot(1)"},
    # ------------------------------------------------------------------ Untote und Nachtwesen
    "zombie": {**chosen(pick(60, 25, 15)), "poses": WALKER, "skip": HUMANOID_SKIP},
    "husk": {**chosen(pick(60, 40)), "poses": WALKER, "skip": HUMANOID_SKIP},
    "drowned": {**chosen(f"variable.look = t.r < ({RIVER} ? 30 : 65) ? 0 : 1;"), "poses": WALKER, "skip": HUMANOID_SKIP},
    # Die ersten vierzehn Berufe haben Dorfbewohner von Minecraft auch (variant); was dort „Nichtsnutz“ ist, trägt hier Bäcker, Wirt oder Händler (town/infection.js)
    "zombie_villager": {"look_variable": "variable.look", "initialize": ["variable.look = 0;"], "pre_animation": [
                            "variable.look = query.variant < 14 ? query.variant * 3 + math.mod(query.skin_id, 3) : 42 + math.mod(query.skin_id + query.mark_variant, 9);"],
                        "poses": {**WALKER, "folded": "", "rebel": "", "yielded": "", "blessing": ""}, "skip": HUMANOID_SKIP},
    "skeleton": {**chosen(pick(60, 20, 20)), "poses": {**WALKER, "holding_bow": f"{TARGET}"}, "skip": HUMANOID_SKIP},
    "stray": {"poses": {**WALKER, "holding_bow": f"{TARGET}"}, "skip": HUMANOID_SKIP},
    # Die Pilze lassen sich abscheren
    "bogged": {"poses": {**WALKER, "holding_bow": f"{TARGET}"}, "skip": HUMANOID_SKIP,
               "parts": when("!query.is_sheared", "mushrooms", "red_mushroom_1", "red_mushroom_2", "brown_mushroom_1", "brown_mushroom_2", "shelf_fungus")},
    "parched": {"poses": {**WALKER, "holding_bow": f"{TARGET}"}, "skip": HUMANOID_SKIP},
    "wither_skeleton": {**chosen(f"variable.look = {SOUL} ? 1 : 0;"), "poses": {**WALKER, "holding_bow": ""}, "skip": HUMANOID_SKIP},
    "creeper": {**chosen(case((DEEP, 3), (SNOWY, 2), (DRY, 1), (f"{JUNGLE} || {WET}", 4), 0)),
                "extra_pre": ["variable.schwellen = math.pow(math.clamp(query.swell_amount, 0, 1), 4);",
                              "variable.beben = 1 + math.sin(query.swell_amount * 5730) * query.swell_amount * 0.01;"],
                "scripts": {"scaleX": "(1 + variable.schwellen * 0.4) * variable.beben", "scaleZ": "(1 + variable.schwellen * 0.4) * variable.beben",
                            "scaleY": "(1 + variable.schwellen * 0.1) / variable.beben"},
                "overlay": {"r": 1, "g": 1, "b": 1, "a": "math.mod(math.round(query.swell_amount * 10), 2) * 0.6"}},
    # Angesehen steht er deutlich da, auf der Jagd ist er fast unsichtbar (nur die Augen glimmen), sonst durchscheinend; er geht weich ineinander über wie in Java
    "shade_stalker": {"fade": "variable.sicht", "initialize": ["variable.sicht = 0.55;"], "pre_animation": [
        "t.soll = query.property('kingdomsatwar:sight') == 2 ? 1 : (query.property('kingdomsatwar:sight') == 1 ? 0.16 : 0.55); "
        "variable.sicht = variable.sicht + (t.soll - variable.sicht) * math.min(1, query.delta_time * (t.soll > variable.sicht ? 5.75 : 1.67));"]},
    "phasmor_illusion": {"fade": "0.69"},
    "spider": {**chosen(case((SNOWY, 3), (DRY, 1), (f"{JUNGLE} || {WET}", 2), 0)),
               "poses": {"climb": "query.is_wall_climbing", "threat": TARGET, "bite": "variable.attack_time > 0", "airborne": "!query.is_on_ground"}, "seconds": {"bite": 0.12, "airborne": 0.12}},
    "cave_spider": {"poses": {"climb": "query.is_wall_climbing", "threat": TARGET, "bite": "variable.attack_time > 0", "airborne": "!query.is_on_ground"}, "seconds": {"bite": 0.12, "airborne": 0.12}},
    "slime": {**chosen(f"variable.look = {WET} && query.position(1) > 50 ? 0 : 1;"), "squish": True},
    "magma_cube": {**chosen(f"variable.look = {BASALT} ? 1 : 0;"), "squish": True, "poses": {"squish": ""}},
    # (ihr Würfel ist doppelt so fein gebaut wie der des Schleims)
    "sulfur_cube": {"squish": 0.5},
    "witch": {**chosen(f"variable.look = {WET} ? 0 : ({DARK} ? 1 : (t.r < 30 ? 0 : (t.r < 65 ? 1 : 2)));"),
              "poses": {"holding_potion": "", "drinking": "query.is_using_item", "drink": ""}, "skip": HUMANOID_SKIP},
    "phantom": {**chosen(pick(70, 30)), "poses": {"flap_time": ""}, "no_walk": True},
    "silverfish": chosen("variable.look = query.position(1) < 0 ? 1 : 0;"),
    "pillager": {**chosen(case((f"{SNOWY} || {TAIGA}", 2), (DRY, 1), 0)), "poses": {"riding": "query.is_riding", "aggressive": TARGET}, "skip": HUMANOID_SKIP},
    "vindicator": {**chosen(f"variable.look = t.r < ({SNOWY} || {TAIGA} ? 30 : 65) ? 0 : 1;"), "poses": {"riding": "query.is_riding", "aggressive": TARGET}, "skip": HUMANOID_SKIP,
                   "parts": {"arms": f"!{TARGET} && !query.is_celebrating", **when(f"{TARGET} || query.is_celebrating", "right_arm", "left_arm")}},
    "evoker": {**chosen(f"variable.look = {DARK} || t.r < 55 ? 0 : 1;"), "poses": {"casting_spell": "query.is_casting", "riding": "query.is_riding", "aggressive": ""}, "skip": HUMANOID_SKIP,
               "parts": {"arms": "!query.is_casting && !query.is_celebrating", **when("query.is_casting || query.is_celebrating", "right_arm", "left_arm")}},
    "illusioner": {"poses": {"casting_spell": "", "riding": "query.is_riding", "aggressive": TARGET}, "skip": HUMANOID_SKIP,
                   "parts": {"arms": f"!{TARGET}", "right_arm": TARGET, "left_arm": TARGET}},
    "vex": {**chosen(pick(50, 50)), "poses": {"charging": "query.is_charging"}},
    "ravager": {**chosen(f"variable.look = {DRY} || {SNOWY} ? 1 : 0;"),
                "poses": {"stunned_ticks_remaining": "query.is_stunned", "attack_ticks_remaining": "query.is_delayed_attacking || variable.attack_time > 0", "roar": "query.is_roaring"},
                "seconds": {"attack_ticks_remaining": 0.15}},
    "guardian": {"poses": {"spikes": "!query.is_moving", "tail": "", "attack_time": "", "attack_scale": ""}},
    "elder_guardian": {"poses": {"spikes": "!query.is_moving", "tail": "", "attack_time": "", "attack_scale": ""}},
    "breeze": {"triggers": {"shoot": "query.facing_target_to_range_attack", "long_jump": "query.is_jump_goal_jumping", "inhale": ""}, "skip": ["idle", "slide", "slide_back"]},
    "creaking": {"triggers": {"attack": "variable.attack_time > 0", "invulnerability": "query.hurt_time > 0"}, "skip": ["death"]},
    "warden": {"triggers": {"roar": "query.is_roaring", "sniff": "query.is_sniffing", "emerge": "query.is_emerging", "digging": "query.is_digging", "attack": "variable.attack_time > 0",
                            "sonic_boom": "query.is_sonic_boom"}, "held": ["digging"], "poses": {"tendril": "query.time_since_last_vibration_detection >= 0 && query.time_since_last_vibration_detection < 0.5", "heart": ""}},
    # ------------------------------------------------------------------ Wasser
    "cod": {**chosen("variable.look = query.entity_biome_has_any_tags('cold', 'frozen') || t.r < 55 ? 0 : 1;"), "upright": True},
    "salmon": {**chosen(f"variable.look = {RIVER} && t.r > 35 ? 1 : 0;"), "upright": True},
    # drei Stufen: schlank, halb aufgebläht, Stachelkugel
    "pufferfish": {"upright": True, "poses": {}, "look_variable": "query.variant",
                   "more": [("pufferfish/kugelfisch_mittel", "PufferMidGeometry"), ("pufferfish/kugelfisch_gross", "PufferBigGeometry")],
                   "also_moves": {"fins": {f"{side}_blue_fin": {"rotation": [0, 0, f"{sign}11.5 {other} 22.9 * math.sin(query.life_time * 229)"]}
                                           for side, sign, other in (("right", "-", "+"), ("left", "", "-"))}}},
    "tropical_fish": {"upright": True, "reef": True},
    "squid": {"poses": {"tentacle_angle": "query.is_moving"}, "seconds": {"tentacle_angle": 0.6}},
    "glow_squid": {"poses": {"tentacle_angle": "query.is_moving"}, "seconds": {"tentacle_angle": 0.6}},
    "dolphin": {**chosen("variable.look = t.r < (query.entity_biome_has_any_tags('cold', 'frozen') ? 55 : 85) ? 0 : 1;"), "poses": {"moving": "query.is_moving"}},
    "turtle": {**chosen("variable.look = t.r < (query.entity_biome_has_any_tags('warm', 'lukewarm') ? 55 : 80) ? 0 : 1;"),
               "poses": {"on_land": "!query.is_in_water", "laying_egg": "query.is_laying_egg", "has_egg": "query.is_pregnant"}, "parts": {"egg_belly": "query.is_pregnant && !query.is_baby"}},
    # Bedrock: 0 rosa, 1 cyan, 2 gold, 3 wild, 4 blau – wie in Java
    "axolotl": {"look_variable": "query.variant", "rest_as": None, "poses": {"playing_dead": "query.is_playing_dead", "in_water": "query.is_in_water", "on_ground": "query.is_on_ground"},
                "skip": ["swim", "walk", "walk_under_water", "idle_under_water", "idle_under_water_on_ground", "idle_on_ground", "play_dead"]},
    # gemäßigt, kalt, warm
    "frog": {"look_variable": "query.variant", "more": [("frog/grasfrosch",), ("frog/feuerkroete",)], "poses": {"swimming": "query.is_in_water"},
             "triggers": {"jump": "query.is_jump_goal_jumping", "croak": "query.is_croaking", "tongue": "query.is_eating_mob"}, "skip": ["swim_idle"],
             "parts": {"croaking_body": "query.is_croaking"}},
    # ------------------------------------------------------------------ Golems, Wichtel, Seltenes
    "iron_golem": {**chosen(case((SNOWY, 2), (f"{JUNGLE} || {WET} || {DARK} || query.entity_biome_has_any_tags('lush_caves', 'mega', 'kaw_primeval_forest')", 1),
                                 ("query.entity_biome_has_any_tags('beach', 'ocean', 'river')", 3), 0)),
                   "poses": {"attack_ticks_remaining": "variable.attack_animation_tick > 0"}, "seconds": {"attack_ticks_remaining": 0.15}, "no_layers": True},
    # Möhrennase und Mütze sieht man erst, wenn ihm jemand den Kürbis abschert (den Kürbis setzt golems.py auf)
    "snow_golem": {**chosen("variable.look = math.floor(t.r / 25.01);"), "parts": when("query.is_sheared", "nose", "cap")},
    "copper_golem": {"look_variable": "variable.look",
                     "pre_animation": ["t.o = query.property('minecraft:oxidation_level');", "variable.look = t.o == 'unoxidized' ? 0 : (t.o == 'exposed' ? 1 : (t.o == 'weathered' ? 2 : 3));",
                                       "variable.truhe = query.property('minecraft:chest_interaction');"],
                     "triggers": {"interaction_get_item": "variable.truhe == 'take'", "interaction_get_no_item": "variable.truhe == 'take_fail'",
                                  "interaction_drop_item": "variable.truhe == 'put'", "interaction_drop_no_item": "variable.truhe == 'put_fail'"}, "skip": ["idle"]},
    # Im dunklen Wald eher Pilzwichtel, in Wäldern Moos- und Laubwichtel, sonst alle vier
    "allay": {**chosen(f"variable.look = {DARK} ? (t.r < 20 ? 0 : (t.r < 70 ? 1 : (t.r < 85 ? 2 : 3))) : ({WOOD} ? (t.r < 35 ? 0 : (t.r < 55 ? 1 : (t.r < 90 ? 2 : 3)))"
                       " : (t.r < 30 ? 0 : (t.r < 55 ? 1 : (t.r < 80 ? 2 : 3))));"), "poses": {"dancing": "query.is_dancing", "spinning": "", "spinning_progress": "", "holding": "query.is_item_equipped", "holding_animation_progress": "query.is_item_equipped"}},
    # (`young_scale`: so klein macht das Spiel ihre Jungen – die meisten halb so groß, diese beiden nicht)
    "sniffer": {**chosen(case((COLD, 2), (DRY, 1), 0)), "young_scale": 0.45,
                "triggers": {"digging": "query.is_digging", "sniffing": "query.timer_flag_1", "rising": "query.timer_flag_2", "feeling_happy": "query.timer_flag_3", "scenting": "query.is_searching"}},
    "happy_ghast": {**chosen(f"variable.look = {DRY} ? (t.r < 45 ? 0 : (t.r < 90 ? 1 : 2)) : ({WET} || {COLD} ? (t.r < 40 ? 0 : (t.r < 55 ? 1 : 2)) : (t.r < 55 ? 0 : (t.r < 80 ? 1 : 2)));"),
                    "young_scale": 0.2375, "armor": "query.armor_texture_slot(4)", "poses": {"ridden": "query.has_rider", "leash_holder": ""}},
    "wandering_trader": {**chosen("variable.look = math.floor(t.r / 33.4);"), "poses": {"feminine": "", "working": "", "ready": "", "rebel": "", "yielded": "", "fade": "", "bob": "", "folded": "", "blessing": ""},
                         "skip": HUMANOID_SKIP},
    # ------------------------------------------------------------------ Nether und Ende
    "piglin": {**chosen(f"variable.look = t.r < 10 ? 2 : ({CRIMSON} ? 0 : 1);"), "upright": True, "poses": {"gorrak": "", "brute": "", "converting": "", "max_crossbow_chage_duration": ""}, "skip": HUMANOID_SKIP},
    "piglin_brute": {"upright": True, "poses": {"gorrak": "", "brute": "", "converting": "", "max_crossbow_chage_duration": ""}, "skip": HUMANOID_SKIP},
    "zombified_piglin": {**chosen(f"variable.look = {CRIMSON} ? 0 : 1;"), "poses": {"aggressive": "query.is_angry"}, "skip": HUMANOID_SKIP},
    "hoglin": {**chosen(f"variable.look = t.r < 8 ? 2 : ({CRIMSON} ? 0 : 1);"), "upright": True},
    "zoglin": {**chosen(f"variable.look = {CRIMSON} ? 0 : 1;"), "upright": True},
    # Außerhalb der Lava friert er und wird blass; der Ghast reißt Augen und Maul auf, bevor er feuert (wann, sagt das Spiel je nach Fassung an zwei Stellen)
    "strider": {**chosen(f"variable.look = {SOUL} || t.r < 5 ? 1 : 0;"), "poses": {"suffocating": "!query.is_in_lava", "ridden": ""}, "states": {"names": ["", "_kalt"], "index": "query.is_shaking"}},
    "ghast": {**chosen(f"variable.look = {SOUL} ? 2 : ({BASALT} || t.r < 25 ? 1 : 0);"), "poses": {"charging": "query.is_charging"},
              "states": {"names": ["", "_feuer"], "index": "(query.is_charging || (variable.ischarging ?? 0))"}},
    "blaze": chosen(f"variable.look = {SOUL} ? 1 : 0;"),
    # Beim Erwachen wächst er von anderthalb auf zwei und glüht, zuletzt flackernd
    "wither": {"poses": {"invulnerable_ticks": "", "powered": ""}, "extra_pre": [], "scale": "2 - math.clamp(query.invulnerable_ticks, 0, 220) / 440",
               "states": {"names": ["", "_erwachen"], "index": "(query.invulnerable_ticks > 80 || (query.invulnerable_ticks > 0 && math.mod(math.floor(query.invulnerable_ticks / 5), 2) == 0))"}},
    "enderman": {**chosen(f"variable.look = {NETHER} ? 1 : 0;"), "poses": {"creepy": "query.is_angry"}, "skip": HUMANOID_SKIP},
    # Klammern, Deckel und die Namen des Spiels ergänzt golems.py
    "shulker": {"look_variable": "query.variant", "poses": {"peek": "", "peekAmount": "", "y_head_rot": "", "y_body_rot": ""}},
    # ------------------------------------------------------------------ Eigene Wesen
    "wildcat": {"twins": {"minecraft:ocelot": 0}, "parts": {"collar": "query.is_tamed", "collar_fluffy": "0"}, "poses": {"lynx": "", "sprinting": "query.is_sprinting", "sitting": "query.is_sitting", "lie_down": "",
                                                                                    "lie_down_amount_tail": "", "relax_state_one": ""}},
    "bear": {"twins": {"minecraft:polar_bear": 0}, "poses": {"stand_scale": "query.is_standing || variable.attack_time > 0"}},
    "crypt_king": {"upright": True},
    # Als Phönix breitet sie Schwingen aus Feuer aus (IgnaraModel: `wings`); im Stehen sieht man sie nie, darum fehlten sie bis 1.0.11 ganz
    "ignara": {"parts": when("variable.p_phoenix > 0.02", "left_wing", "right_wing", "left_wing_tip", "right_wing_tip")},
    "vineling": {"upright": True},
    "anni_troll": {"upright": True},
    "village_ghost": {"upright": True},
}

for _element in ("fire", "ice", "lightning", "nature", "earth", "water"):
    # gezähmte Drachen wachsen: minecraft:scale je Stufe, der Panzer steht in einer Eigenschaft
    TABLE[f"{_element}_dragon"] = {"armor": "query.property('kingdomsatwar:armor')", "scale": "1",
                                   "pre_animation": ["variable.groesse = math.max(query.model_scale, 0.1);"]}


HORSE_ARMOR = [f"textures/entity/horse2/armor/horse_armor_{n}" for n in ("leather", "iron", "gold", "diamond", "copper", "netherite")]
LLAMA_DECOR = [f"textures/entity/llama/decor/decor_{n}" for n in ("white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "silver", "cyan", "purple", "blue", "brown", "green",
                                                                 "red", "black")]
TABLE["horse"]["armor_paths"] = TABLE["zombie_horse"]["armor_paths"] = HORSE_ARMOR
for _name in ("llama", "trader_llama"):
    TABLE[_name].update({"armor": "variable.decke", "armor_paths": LLAMA_DECOR + ["textures/entity/llama/decor/trader_llama_decor"], "armor_size": (128, 64),
                         "pre_animation": ["variable.decke = (query.mark_variant == 1 && variable.DecorTextureIndex == 0) ? 17 : variable.DecorTextureIndex;"]})
for _name in ("nautilus", "zombie_nautilus"):
    TABLE[_name] = {"armor": "query.armor_texture_slot(4)", "armor_size": (128, 128),
                    "armor_paths": [f"textures/entity/nautilus/armor/nautilus_armor_{n}" for n in ("copper", "iron", "gold", "diamond", "netherite")]}
TABLE["nautilus"]["scale"] = "query.is_baby ? 0.5 : 1"          # (seine Jungen macht das Spiel nicht kleiner: Mojang zeichnet ihnen ein eigenes Modell)


#: Haltungen, die das Gerät selbst erkennt: Haltung -> (Stärke von 0 bis 1, wer sie zeigt). Steht eine nirgends, schaltet sie nur ein Script (Eigenschaft kingdomsatwar:poses) –
#: bei diesen tat es nie eines: Haie schwammen auf der Seite, Meerleute lagen auf dem Bauch (so zeichnet die Java-Mod Gestrandete, und so ist die Ruhe aufgezeichnet).
MOVED = [
    ("in_water", ("query.is_in_water", 1), ("shark", "anglerfish", "manta_ray", "mermaid", "triton")),
    ("climb", "query.is_wall_climbing", ("web_weaver", "spiderling", "ice_spider", "brood_mother", "crystal_crawler")),
    ("climbing", "query.is_wall_climbing", ("crypt_crawler",)),
    # Wer schwebt, neigt sich in Fahrt vor (Java: Tempo je Tick mal sechs)
    ("drift", "math.clamp(query.ground_speed * 0.3, 0, 1)", ("ash_wraith", "wailing_spirit", "frost_spirit", "soot_wing", "deep_eel", "silt_kraken")),
    ("swim", "math.clamp(query.ground_speed / 4.4, 0, 1) * 0.75", ("sea_witch",)),
    ("flap_speed", "1 - query.is_on_ground", ("goose",)),
    ("stance", "query.has_target", ("umbrer_guard", "triton")),
    ("hunt", "query.has_target", ("vampire",)),
    # Der Priester löst beim Gehen die gefalteten Hände
    ("folded", "math.clamp(query.modified_move_speed * 2.5, 0, 1)", ("priest",)),
    # (der Bogen bleibt den ganzen Kampf über im Anschlag, nicht nur beim Spannen)
    ("aim", "query.has_target", ("centaur",)),
    # Mantel und Haar wehen mit dem Tempo
    ("speed", "math.clamp(query.ground_speed * 0.14, 0, 1)", ("dungeon_master",)),
    ("speed", "math.clamp(query.ground_speed * 0.15, 0, 1)", ("miss_mystik", "mystik_image")),
]
for _pose, _strength, _names in MOVED:
    for _name in _names:
        TABLE.setdefault(_name, {}).setdefault("moved", {})[_pose] = _strength
#: Ab welchem Tempo (Blöcke je Sekunde) der Mantel ganz weht: der Kehrwert steht hier
for _name, _share in {"ignara": 0.31, "ventor": 0.125, "sordin": 0.33, "phasmor": 0.31, "phasmor_illusion": 0.31, "robber_knight": 0.11}.items():
    TABLE.setdefault(_name, {})["halt"] = {"drift": f"query.ground_speed * {_share}"}


def entry(name):
    """Eintrag eines Wesens mit den Vorgaben, die für alle gelten."""
    found = dict(TABLE.get(name, {}))
    found["pre_animation"] = list(found.get("pre_animation", [])) + list(found.pop("extra_pre", []))
    if squish := found.pop("squish", False):
        found["pre_animation"] += [
            "variable.druck = query.previous_squish_value + (query.current_squish_value - query.previous_squish_value) * query.frame_alpha;",
            "variable.sprung = 1 / (variable.druck / (query.variant * 0.5 + 1) + 1);"]
        size = "query.variant" if squish is True else f"query.variant * {squish}"
        found["scripts"] = {"scaleX": f"variable.sprung * {size}", "scaleY": f"{size} / variable.sprung", "scaleZ": f"variable.sprung * {size}"}
        found["scale"] = "1"
    if not found["pre_animation"]:
        del found["pre_animation"]
    return found
