"""Verhalten der fünf Zombies seit 2.0 – die Wesen von Minecraft, aber mit eigenem Verhalten wie schon Rind, Schwein und Fuchs (entity_minds.OWN_MIND). Nur so haben sie
Eigenschaften, die jeder Mitspieler sieht (was ihnen fehlt, welche Gestalt sie haben, was sie gerade tun), einen flachen Kasten zum Kriechen und ihr eigenes Leben und Tempo.

Was sie tun, soll bleiben wie gewohnt: jagen, Türen einschlagen, in der Sonne brennen, aufheben und anziehen, was sie finden, ertrinken und erfrieren, Hühner und Pferde reiten.
Gruppen und Ereignisse heißen darum wie bei Minecraft – so finden Zombies aus alten Welten, Käfige, Spawn-Eier und die Umwandlungen des Spiels sie wieder.
Anders sind: 40 Leben im Grundwert (die Härte verdoppelt sie, mobs/hardness.js), drei Viertel des Tempos, die Witterung der Java-Fassung (48 Blöcke; vorher führte sie ein Script
heran, mobs/scent.js) und ein paar Zustände, die ihnen das Script gibt (`kaw:kriecht`, `kaw:liegt`, `kaw:gerufen`, `kaw:tot`)."""

FORMAT = "1.26.70"
#: Leben und Tempo (ZombieMotor.HEALTH, SPEED); `PACE`: so viel vom alten Tempowert bleibt – gemessen in tests/untote.js: Der Weg wächst mit dem Quadrat
HEALTH, PACE = 40, 0.866
WALK, RUN = round(0.23 * PACE, 4), round(0.35 * PACE, 4)
CHANCE = 0.1                                                     # so viele können Türen einschlagen

TIERS = ("netherite", "diamond", "iron", "golden", "copper", "stone", "wooden")
METALS = ("netherite", "diamond", "iron", "chainmail", "golden", "copper", "leather")
JOBS = ("unskilled", "farmer", "fisherman", "shepherd", "fletcher", "librarian", "cartographer", "cleric", "armorer", "weaponsmith", "toolsmith", "butcher", "leatherworker", "mason", "nitwit")
#: Die Gruppe des Maurers heißt anders als sein Beruf: Daran erkennen ihn die Dorfbewohner von Minecraft
TRADE = {"mason": "stone_mason"}
LANDS = ("desert", "jungle", "savanna", "snow", "swamp", "taiga")


# ------------------------------------------------------------------------------------------- Bausteine


def other(family, test="is_family"):
    return {"test": test, "subject": "other", "value": family}


def one_of(*tests):
    return {"any_of": list(tests)}


def all_of(*tests):
    return {"all_of": list(tests)}


def never(test):
    return {**test, "operator": "not"}


def groups(*names, **more):
    return {"add": {"component_groups": list(names)}, **more}


def swap(put, take):
    return {"add": {"component_groups": put}, "remove": {"component_groups": take}}


IS_BABY = {"test": "has_component", "value": "minecraft:is_baby"}
WET = {"test": "is_underwater"}
#: Im Pulverschnee, und kein Leder am Leib
FREEZES = all_of({"test": "in_block", "value": "minecraft:powder_snow"}, {"test": "has_equipment_tag", "domain": "armor", "operator": "not", "value": "minecraft:leather_tier"})
THAWS = one_of({"test": "in_block", "operator": "not", "value": "minecraft:powder_snow"}, {"test": "has_equipment_tag", "domain": "armor", "value": "minecraft:leather_tier"})


def wishes(first=()) -> dict:
    """Was er aufhebt und was er dafür fallen lässt: das Bessere zuerst."""
    order = list(first)
    for kinds, metals in ((("sword", "spear"), TIERS), (("helmet", "chestplate", "leggings", "boots"), METALS)):
        order += [(f"{metal}_{kind}", rank) for kind in kinds for rank, metal in enumerate(metals, 2 if first and kinds[0] == "sword" else 0)]
    order += [("turtle_helmet", 7), ("skull:0", 8), ("skull:1", 8), ("carved_pumpkin", 8)]
    return {"items": [{"item": f"minecraft:{name}", "priority": rank, "want_amount": 1, "surplus_amount": 1} for name, rank in order]}


def lance(steed=False, priority=3, speed=None, wild=None) -> dict:
    """Mit einem Speer in der Hand nimmt er Anlauf; vom Pferd aus weiter."""
    out = {"priority": priority, "track_target": True, "hijack_mount_navigation": True, "weapon_reach_multiplier": 0.5, "weapon_min_speed_multiplier": 0.2, "approach_distance": 12 if steed else 10,
           "reposition_distance": {"min": 8, "max": 9} if steed else {"min": 6, "max": 7}, "cooldown_distance": {"min": 11, "max": 13} if steed else {"min": 9, "max": 11}}
    if wild:
        out |= {"reposition_speed_multiplier": wild, "cooldown_speed_multiplier": wild, "speed_multiplier": wild}
    if speed:
        out |= {"cooldown_speed_multiplier": speed, "speed_multiplier": speed}
    return out


def experience(base):
    return {"minecraft:experience_reward": {"on_death": f"query.last_hit_by_player ? {base} + query.equipment_count * math.random(1, 3) : 0"}}


def grown(priority=2, **more):
    """Ein Erwachsener: Ein Kind darf auf ihm reiten."""
    return {"minecraft:collision_box": {"width": 0.6, "height": 1.9}, **experience(5),
            "minecraft:rideable": {"seat_count": 1, "family_types": ["baby_undead"], "seats": [{"position": [0, 1.175, -0.35], "lock_rider_rotation": 0}]},
            **({"minecraft:movement": {"value": WALK}, "minecraft:behavior.mount_pathing": {"priority": priority, "speed_multiplier": 1.25, "target_dist": 0, "track_target": True}} if priority else {}), **more}


def child(families, run=True, **more):
    """Ein Kind: halb so groß, flinker – und halb so viel Leben."""
    return {"minecraft:is_baby": {}, "minecraft:scale": {"value": 0.5}, "minecraft:collision_box": {"width": 0.98, "height": 1.96}, **experience(12), "minecraft:health": {"value": HEALTH // 2, "max": HEALTH // 2},
            **({"minecraft:movement": {"value": RUN}} if run else {}), "minecraft:type_family": {"family": families}, **more}


def seeks(near=None, far=35, wet=False, extra=(), forget=17, **more) -> dict:
    """Wen er jagt: Spieler und Golems, wenn er sie sieht; Dorfbewohner und Händler auch durch Wände; junge Schildkröten an Land. `wet`: nur nachts oder im Wasser."""
    abroad = lambda who: all_of(who, one_of({**other(True, "in_water")}, {"test": "is_daytime", "value": False})) if wet else who  # noqa: E731
    return {"priority": 2, "must_see": True, "reselect_targets": True, **({"within_radius": near} if near else {}), **({"must_see_forget_duration": forget} if forget else {}), **more, "entity_types": [
        {"filters": abroad(one_of(*map(other, ("player", "snowgolem", "irongolem", *extra)))), "max_dist": far},
        {"filters": abroad(one_of(other("villager"), other("wandering_trader"))), "max_dist": far, "must_see": False},
        {"filters": all_of(other("baby_turtle"), other(False, "in_water")), "max_dist": far}]}


def body(families, equip=2, look=8, burns=True, table=None, far=48) -> dict:
    """Was alle Zombies von Natur aus sind und tun. `far`: So weit folgen sie einer Beute (ohne das zögern sie bei weiten Zielen: Von selbst sucht das Spiel keinen so langen Weg)."""
    return {
        "minecraft:follow_range": {"value": far, "max": far},
        "minecraft:type_family": {"family": families}, "minecraft:health": {"value": HEALTH, "max": HEALTH}, "minecraft:collision_box": {"width": 0.6, "height": 1.9},
        "minecraft:breathable": {"total_supply": 15, "suffocate_time": 0, "breathes_air": True, "breathes_water": True}, "minecraft:physics": {}, "minecraft:nameable": {},
        "minecraft:pushable_by_entity": {}, "minecraft:pushable_by_block": {}, "minecraft:can_climb": {}, "minecraft:jump.static": {}, "minecraft:conditional_bandwidth_optimization": {},
        "minecraft:despawn": {"despawn_from_distance": {}}, "minecraft:is_hidden_when_invisible": {}, "minecraft:spawn_egg_interaction": {},
        "minecraft:freezing_immune": {}, "minecraft:mob_effect_immunity": {"mob_effects": ["freezing"]},
        **({"minecraft:burns_in_daylight": {}} if burns else {}), **({"minecraft:loot": {"table": f"loot_tables/entities/{table}.json"}} if table else {}),
        "minecraft:hurt_on_condition": {"damage_conditions": [{"cause": "lava", "damage_per_tick": 4, "filters": {"test": "in_lava"}}]},
        "minecraft:equip_item": {"excluded_items": [{"item": "minecraft:banner:15"}, {"item": "minecraft:wolf_armor"}, {"tags": "q.any_tag('minecraft:horse_armor', 'minecraft:nautilus_armor')"}]},
        "minecraft:behavior.equip_item": {"priority": equip}, "minecraft:behavior.look_at_player": {"priority": look, "look_distance": 6}, "minecraft:behavior.random_look_around": {"priority": look + 1},
        "minecraft:behavior.random_stroll": {"priority": look - 1, "speed_multiplier": 1},
        "minecraft:behavior.pickup_items": {"priority": look - 2, "max_dist": 3, "goal_radius": 2, "speed_multiplier": 1, "pickup_based_on_chance": True, "can_pickup_any_item": True,
                                            "excluded_items": ["minecraft:glow_ink_sac"]},
        "minecraft:behavior.stomp_turtle_egg": {"priority": look - 3, "speed_multiplier": 1, "search_range": 10, "search_height": 2, "goal_radius": 1.14, "interval": 20}}


def turning(prefix, into, sound, stops, seconds, riding=()) -> dict:
    """Eine Umwandlung: Eine Weile (Sekunden) kann er noch davonkommen (`stops`), dann zittert er und wird ein anderer (`into`: Gruppe -> wer)."""
    name = prefix.removeprefix("minecraft:convert_to_")
    out = {f"minecraft:start_{name}_transformation": {
        "minecraft:environment_sensor": {"triggers": [{"event": "minecraft:stop_transforming", "filters": stops}, *riding]},
        "minecraft:timer": {"looping": False, "time": {"min": seconds, "max": seconds}, "time_down_event": {"event": prefix}}}}
    for group, age in into.items():
        out[group] = {"minecraft:is_shaking": {}, "minecraft:transformation": {"into": age, "delay": {"value": 15}, "preserve_equipment": True, "transformation_sound": [sound]}}
    return out


def becomes(event, big, small, start) -> dict:
    """Das Ereignis dazu: ein Kind bleibt ein Kind."""
    return {event: {"sequence": [{"filters": never(IS_BABY), **swap([big], [start])}, {"filters": IS_BABY, **swap([small], [start])}]}}


def mounted(flag, family) -> list:
    """Er merkt, ob er auf einem Pferd (Dörrkamel) sitzt, und nimmt danach anders Anlauf."""
    rides = {"test": "is_vehicle_family", "value": family}
    steed = flag.removeprefix("minecraft:is_riding_")
    return [{"event": f"minecraft:on_start_riding_{steed}", "filters": all_of(rides, {"test": "bool_property", "domain": flag, "value": False})},
            {"event": f"minecraft:on_stop_riding_{steed}", "filters": all_of(never(rides), {"test": "bool_property", "domain": flag})}]


def riding_events(flag, on, off) -> dict:
    steed = flag.removeprefix("minecraft:is_riding_")
    return {f"minecraft:on_start_riding_{steed}": {**swap([on], [off]), "set_property": {flag: True}}, f"minecraft:on_stop_riding_{steed}": {**swap([off], [on]), "set_property": {flag: False}}}


def weighted(*pairs) -> dict:
    return {"randomize": [{"weight": weight, **({"trigger": what} if isinstance(what, str) else what)} for weight, what in pairs]}


DOORS = lambda group: weighted((round(CHANCE * 100), groups(group)), (round(100 - CHANCE * 100), {}))  # noqa: E731
AGES = lambda adult, baby, jockey: weighted((9500, adult), (425, baby), (75, jockey))  # noqa: E731

# ------------------------------------------------------------------------------------------- Die fünf


def zombie() -> dict:
    flag, families = "minecraft:is_riding_zombie_horse", ["zombie", "undead", "monster", "mob"]
    ride = mounted(flag, "zombiehorse")
    looks = {"minecraft:environment_sensor": {"triggers": [{"event": "minecraft:start_transforming_into_drowned", "filters": WET}, {"event": "minecraft:start_transforming_into_frostbite", "filters": FREEZES}, *ride]}}
    wakes = "minecraft:look_to_start_transformations"
    kinds = {
        "minecraft:can_break_doors": {"minecraft:annotation.break_door": {}}, "minecraft:can_have_equipment": {"minecraft:equipment": {"table": "loot_tables/entities/zombie_equipment.json"}},
        "minecraft:zombie_adult": grown(), "minecraft:zombie_baby": child(["baby_undead", *families]), "minecraft:zombie_default": {"minecraft:loot": {"table": "loot_tables/entities/zombie.json"}},
        "minecraft:zombie_jockey": {"minecraft:behavior.find_mount": {"priority": 1, "within_radius": 16, "start_delay": 15, "max_failed_attempts": 20}, "minecraft:loot": {"table": "loot_tables/entities/zombie.json"}},
        "minecraft:zombie_rider": {"minecraft:equipment": {"table": "loot_tables/entities/zombie_rider_equipment.json"}, "minecraft:loot": {"table": "loot_tables/entities/zombie_rider.json"},
                                   "minecraft:type_family": {"family": ["zombie_rider", *families]}},
        "minecraft:on_zombie_horse": {"minecraft:behavior.use_kinetic_weapon": lance(True, wild=1.4)}, "minecraft:not_on_zombie_horse": {"minecraft:behavior.use_kinetic_weapon": lance()},
        wakes: looks,
        **turning("minecraft:convert_to_drowned", {"minecraft:convert_to_drowned": "minecraft:drowned<minecraft:as_adult>", "minecraft:convert_to_baby_drowned": "minecraft:drowned<minecraft:as_baby>"},
                  "convert_to_drowned", {**WET, "value": False}, 30, ride),
        **turning("minecraft:convert_to_frostbite", {"minecraft:convert_to_frostbite": "minecraft:frostbite<minecraft:as_adult>", "minecraft:convert_to_frostbite_baby": "minecraft:frostbite<minecraft:as_baby>"},
                  "convert_to_frostbite", THAWS, 7, ride)}
    foot = ["minecraft:not_on_zombie_horse", "minecraft:can_have_equipment"]
    drown, freeze = "minecraft:start_drowned_transformation", "minecraft:start_frostbite_transformation"
    events = {
        "minecraft:entity_born": {"trigger": "minecraft:as_baby"},
        "minecraft:entity_spawned": {"sequence": [AGES("minecraft:as_adult", "minecraft:as_baby", "minecraft:as_baby_jockey"), DOORS("minecraft:can_break_doors")]},
        "minecraft:as_adult": groups("minecraft:zombie_default", "minecraft:zombie_adult", *foot), "minecraft:as_baby": groups("minecraft:zombie_default", "minecraft:zombie_baby", *foot),
        "minecraft:as_baby_jockey": groups("minecraft:zombie_baby", "minecraft:zombie_jockey", *foot),
        "minecraft:spawn_as_rider": groups("minecraft:zombie_adult", "minecraft:zombie_rider", "minecraft:on_zombie_horse", set_property={flag: True}),
        **riding_events(flag, "minecraft:on_zombie_horse", "minecraft:not_on_zombie_horse"),
        "minecraft:start_transforming_into_drowned": swap([drown], [wakes]), "minecraft:start_transforming_into_frostbite": swap([freeze], [wakes]),
        "minecraft:stop_transforming": swap([wakes], [drown, freeze]),
        **becomes("minecraft:convert_to_drowned", "minecraft:convert_to_drowned", "minecraft:convert_to_baby_drowned", drown),
        **becomes("minecraft:convert_to_frostbite", "minecraft:convert_to_frostbite", "minecraft:convert_to_frostbite_baby", freeze)}
    own = {**body(families), **looks, "minecraft:attack": {"damage": 3}, "minecraft:movement.basic": {}, "minecraft:rotation_locked_to_vehicle": {}, "minecraft:shareables": wishes(),
           "minecraft:navigation.walk": {"is_amphibious": True, "can_walk": True, "can_pass_doors": True, "can_break_doors": True}, "minecraft:offspring": {"offspring_pairs": {"minecraft:zombie": "minecraft:zombie"}},
           "minecraft:behavior.hurt_by_target": {"priority": 1, "entity_types": [{"filters": never(other("breeze"))}]}, "minecraft:behavior.melee_box_attack": {"priority": 4, "can_spread_on_fire": True},
           "minecraft:behavior.nearest_attackable_target": seeks(48, 48)}
    return {"components": own, "component_groups": kinds, "events": events, "properties": {flag: {"type": "bool", "default": False, "client_sync": False}}}


def husk() -> dict:
    flag, families = "minecraft:is_riding_camel_husk", ["husk", "zombie", "undead", "monster", "mob"]
    ride = mounted(flag, "camel_husk")
    looks = {"minecraft:environment_sensor": {"triggers": [{"event": "minecraft:start_transforming_into_zombie", "filters": WET}, {"event": "minecraft:start_transforming_into_frostbite", "filters": FREEZES}, *ride]}}
    wakes, drown, freeze = "minecraft:look_to_start_transformations", "minecraft:start_zombie_transformation", "minecraft:start_frostbite_transformation"
    big, small = "minecraft:convert_to_zombie", "minecraft:convert_to_baby_zombie"
    kinds = {
        "minecraft:can_break_doors": {"minecraft:annotation.break_door": {}}, "minecraft:zombie_husk_adult": grown(), "minecraft:zombie_husk_baby": child(["baby_undead", *families]),
        "minecraft:zombie_husk_jockey": {"minecraft:behavior.find_mount": {"priority": 0, "within_radius": 16}},
        "minecraft:zombie_husk_rider": {"minecraft:equipment": {"table": "loot_tables/entities/zombie_rider_equipment.json"}, "minecraft:loot": {"table": "loot_tables/entities/husk_rider.json"},
                                        "minecraft:type_family": {"family": ["husk_rider", *families]}},
        "minecraft:on_camel_husk": {"minecraft:behavior.use_kinetic_weapon": {**lance(True), "reposition_speed_multiplier": 4, "cooldown_speed_multiplier": 4}},
        "minecraft:not_on_camel_husk": {"minecraft:behavior.use_kinetic_weapon": lance()}, wakes: looks,
        **turning(big, {big: "minecraft:zombie<minecraft:as_adult>", small: "minecraft:zombie<minecraft:as_baby>"}, "mob.husk.convert_to_zombie", {**WET, "value": False}, 30, ride),
        **turning("minecraft:convert_to_frostbite", {}, "", THAWS, 7, ride)}
    events = {
        "minecraft:entity_born": {"trigger": "minecraft:as_baby"},
        "minecraft:entity_spawned": {"sequence": [AGES("minecraft:as_adult", "minecraft:as_baby", "minecraft:as_baby_jockey"), DOORS("minecraft:can_break_doors")]},
        "minecraft:as_adult": groups("minecraft:zombie_husk_adult", "minecraft:not_on_camel_husk"), "minecraft:as_baby": groups("minecraft:zombie_husk_baby", "minecraft:not_on_camel_husk"),
        "minecraft:as_baby_jockey": groups("minecraft:zombie_husk_baby", "minecraft:zombie_husk_jockey", "minecraft:not_on_camel_husk"),
        "minecraft:spawn_as_rider": groups("minecraft:zombie_husk_adult", "minecraft:zombie_husk_rider", "minecraft:on_camel_husk", set_property={flag: True}),
        **riding_events(flag, "minecraft:on_camel_husk", "minecraft:not_on_camel_husk"),
        "minecraft:start_transforming_into_zombie": swap([drown], [wakes]), "minecraft:start_transforming_into_frostbite": swap([freeze], [wakes]), "minecraft:stop_transforming": swap([wakes], [drown, freeze]),
        **becomes(big, big, small, drown), **becomes("minecraft:convert_to_frostbite", big, small, freeze)}
    own = {**body(families, burns=False, table="zombie"), **looks, "minecraft:attack": {"damage": 3, "effect_name": "hunger", "effect_duration": 30}, "minecraft:movement.basic": {}, "minecraft:variant": {"value": 2},
           "minecraft:rotation_locked_to_vehicle": {}, "minecraft:shareables": wishes(), "minecraft:equipment": {"table": "loot_tables/entities/zombie_equipment.json"},
           "minecraft:navigation.walk": {"is_amphibious": True, "can_pass_doors": True, "can_break_doors": True, "avoid_portals": False}, "minecraft:offspring": {"offspring_pairs": {"minecraft:husk": "minecraft:husk"}},
           "minecraft:behavior.hurt_by_target": {"priority": 1, "entity_types": [{"filters": never(other("breeze"))}]}, "minecraft:behavior.melee_box_attack": {"priority": 4, "can_spread_on_fire": True},
           "minecraft:behavior.nearest_attackable_target": seeks(48, 48, forget=None)}
    return {"components": own, "component_groups": kinds, "events": events, "properties": {flag: {"type": "bool", "default": False, "client_sync": False}}}


def drowned() -> dict:
    families = ["drowned", "zombie", "undead", "monster", "mob"]
    way = lambda swims, **more: {"minecraft:navigation.generic": {"is_amphibious": True, "can_walk": True, "can_swim": swims, "can_path_over_water": False, "can_break_doors": True, "avoid_sun": True, **more}}  # noqa: E731
    gear = lambda table: {"minecraft:equipment": {"table": f"loot_tables/entities/{table}.json", "slot_drop_chance": [{"slot": "slot.weapon.offhand", "drop_chance": 1.0}]}}  # noqa: E731
    looks = {"minecraft:environment_sensor": {"triggers": [{"event": "minecraft:start_transforming_into_zombie", "filters": FREEZES}]}}
    wakes, freeze, big, small = "minecraft:look_to_start_transformations", "minecraft:start_zombie_transformation", "minecraft:convert_to_zombie", "minecraft:convert_to_baby_zombie"
    kinds = {
        "minecraft:drowned_rider": {"minecraft:equipment": {"table": "loot_tables/entities/drowned_rider_equipment.json"}, **way(False, can_walk=False, can_break_doors=False, avoid_sun=False),
                                    "minecraft:spawn_entity": {"entities": {"spawn_entity": "minecraft:zombie_nautilus", "spawn_event": "minecraft:entity_spawned", "num_to_spawn": 1, "single_use": True,
                                                                            "min_wait_time": 0, "max_wait_time": 0}}},
        "minecraft:can_break_doors": {"minecraft:annotation.break_door": {}},
        "minecraft:baby_drowned": child(["drowned", "baby_undead", "zombie", "undead", "monster", "mob"], **{"minecraft:underwater_movement": {"value": 0.08}}),
        "minecraft:adult_drowned": {**experience(5), "minecraft:type_family": {"family": families}, "minecraft:collision_box": {"width": 0.6, "height": 1.9}},
        "minecraft:melee_equipment": gear("drowned_equipment"), "minecraft:ranged_equipment": gear("drowned_ranged_equipment"),
        "minecraft:drowned_jockey": {"minecraft:behavior.find_mount": {"priority": 1, "within_radius": 16, "start_delay": 15, "max_failed_attempts": 20}},
        "minecraft:hunter_mode": way(True), "minecraft:wander_mode": way(False),
        "minecraft:melee_mode": {"minecraft:attack": {"damage": 3}, "minecraft:behavior.melee_box_attack": {"priority": 3, "can_spread_on_fire": True, "require_complete_path": True}},
        "minecraft:ranged_mode": {"minecraft:shooter": {"def": "minecraft:thrown_trident", "sound": "item.trident.throw"},
                                  "minecraft:behavior.ranged_attack": {"priority": 3, "swing": True, "attack_interval": {"min": 1, "max": 3}, "attack_range": {"min": 0.0, "max": 10.0}}},
        "minecraft:mode_switcher": {"minecraft:target_nearby_sensor": {"inside_range": 3.0, "outside_range": 5.0, "on_inside_range": {"event": "minecraft:switch_to_melee", "target": "self"},
                                                                       "on_outside_range": {"event": "minecraft:switch_to_ranged", "target": "self"}}}, wakes: looks,
        **turning(big, {big: "minecraft:zombie<minecraft:as_adult>", small: "minecraft:zombie<minecraft:as_baby>"}, "convert_to_zombie", THAWS, 7)}
    near, far = ["minecraft:melee_equipment", "minecraft:melee_mode"], ["minecraft:mode_switcher", "minecraft:ranged_equipment", "minecraft:ranged_mode"]
    rest, adult, baby, jockey = ["minecraft:wander_mode", wakes], ["minecraft:adult_drowned"], ["minecraft:baby_drowned"], ["minecraft:baby_drowned", "minecraft:drowned_jockey"]
    events = {"minecraft:entity_born": {"trigger": "minecraft:as_baby"},
              "minecraft:as_rider": swap(["minecraft:adult_drowned", "minecraft:ranged_mode", "minecraft:drowned_rider", wakes], [*near, "minecraft:ranged_equipment", *baby, "minecraft:wander_mode", "minecraft:mode_switcher"])}
    for name, who in (("adult", adult), ("baby", baby), ("baby_jockey", jockey)):
        events[f"minecraft:as_{name}"] = groups(*near, *who, *rest)
        events[f"minecraft:as_ranged_{name}"] = groups(*far, *who, *rest)
    either = lambda name: weighted((25, f"minecraft:as_ranged_{name}"), (375, f"minecraft:as_{name}"))  # noqa: E731
    on_foot = {"filters": {"test": "is_riding", "value": False}}
    events |= {
        "minecraft:entity_spawned": {"sequence": [AGES(either("adult"), either("baby"), either("baby_jockey")), DOORS("minecraft:can_break_doors")]},
        "minecraft:has_target": {**on_foot, **swap(["minecraft:hunter_mode"], ["minecraft:wander_mode"])}, "minecraft:lost_target": {**on_foot, **swap(["minecraft:wander_mode"], ["minecraft:hunter_mode"])},
        "minecraft:switch_to_melee": swap(["minecraft:melee_mode"], ["minecraft:ranged_mode"]), "minecraft:switch_to_ranged": swap(["minecraft:ranged_mode"], ["minecraft:melee_mode"]),
        "minecraft:start_transforming_into_zombie": swap([freeze], [wakes]), "minecraft:stop_transforming": swap([wakes], [freeze]), **becomes(big, big, small, freeze)}
    own = {**body(families, equip=3, table="drowned", far=24), "minecraft:movement": {"value": WALK}, "minecraft:underwater_movement": {"value": 0.06}, "minecraft:movement.generic": {}, "minecraft:rotation_locked_to_vehicle": {},
           "minecraft:shareables": wishes([("trident", 0), ("nautilus_shell", 1)]), **way(False, using_door_annotation=True), "minecraft:offspring": {"offspring_pairs": {"minecraft:drowned": "minecraft:drowned"}},
           "minecraft:on_target_acquired": {"event": "minecraft:has_target", "target": "self"}, "minecraft:on_target_escape": {"event": "minecraft:lost_target", "target": "self"},
           "minecraft:ambient_sound_interval": {"event_name": "ambient", "event_names": [{"event_name": "ambient.in.water", "condition": "query.head_is_in_water"}], "value": 8.0, "range": 16.0},
           "minecraft:apply_knockback_rules": {"presets": [{"horizontal_power": 0.6, "vertical_power": -0.6, "vertical_velocity_cap": -0.4, "check_if_target_is_immersed_in_water": True}]},
           "minecraft:behavior.flee_sun": {"priority": 2, "speed_multiplier": 1}, "minecraft:behavior.hurt_by_target": {"priority": 1},
           "minecraft:behavior.nearest_attackable_target": seeks(12, 20, wet=True, extra=("axolotl",), persist_time=0.5)}
    own["minecraft:behavior.stomp_turtle_egg"]["priority"] = 4
    # (mit einem Speer weiß eine Wasserleiche nichts anzufangen)
    own["minecraft:behavior.pickup_items"]["excluded_items"] = [{"name": "minecraft:glow_ink_sac"}, {"tags": "q.all_tags('minecraft:is_spear')"}]
    own["minecraft:shareables"]["items"] = [i for i in own["minecraft:shareables"]["items"] if not i["item"].endswith("_spear")]
    return {"components": own, "component_groups": kinds, "events": events, "properties": {}}


def zombie_villager() -> dict:
    families = ["zombie_villager", "zombie", "undead", "monster", "mob"]
    lacks = lambda part, who="self": {"test": "has_component", "subject": who, "operator": "!=", "value": f"minecraft:{part}"}  # noqa: E731
    kinds = {
        "adult": grown(5), "baby": child(["baby_undead", *families]), "jockey": {"minecraft:behavior.find_mount": {"priority": 1, "within_radius": 16}}, "can_break_doors": {"minecraft:annotation.break_door": {}},
        "from_abandoned_village": {"minecraft:behavior.flee_sun": {"priority": 4, "speed_multiplier": 1},
                                   "minecraft:navigation.walk": {"is_amphibious": True, "can_pass_doors": True, "can_open_doors": True, "avoid_sun": True, "avoid_water": True}},
        "to_villager": {"minecraft:is_shaking": {}, "minecraft:spell_effects": {"add_effects": [{"effect": "strength", "duration": 300}, {"effect": "heal", "duration": 300}], "remove_effects": ["weakness"]},
                        "minecraft:transformation": {"into": "minecraft:villager_v2", "keep_level": True, "drop_equipment": True, "begin_transform_sound": ["remedy"], "transformation_sound": ["unfect"],
                                                     "delay": {"value": 100, "range_min": 80, "range_max": 200, "block_radius": 4, "block_chance": 0.3, "block_assist_chance": 0.01,
                                                               "block_types": ["minecraft:bed", "minecraft:iron_bars"]}}},
        **{job: {"minecraft:variant": {"value": n}, "minecraft:type_family": {"family": [TRADE.get(job, job), *families]}} for n, job in enumerate(JOBS)},
        **{f"{land}_villager": {"minecraft:mark_variant": {"value": n}} for n, land in enumerate(LANDS, 1)}, **{f"villager_skin_{n}": {"minecraft:skin_id": {"value": n}} for n in range(6)}}
    tag = lambda name: {"test": "has_biome_tag", "value": name}  # noqa: E731
    no = lambda test: {**test, "operator": "!="}  # noqa: E731
    where = {"desert": one_of(tag("desert"), tag("mesa")), "jungle": tag("jungle"), "savanna": tag("savanna"), "snow": one_of(all_of(tag("cold"), no(tag("ocean"))), tag("frozen")),
             "swamp": one_of(tag("swamp"), tag("mangrove_swamp")), "taiga": all_of(one_of(tag("taiga"), tag("extreme_hills")), no(tag("cold")))}
    any_job = lambda jobs: {"randomize": [{"weight": 1, **groups(job)} for job in jobs]}  # noqa: E731
    learned = [job for job in JOBS if job not in ("unskilled", "nitwit")]
    was = [{"filters": other(TRADE.get(job, job)), **groups(job)} for job in JOBS]
    events = {
        "from_village": {"sequence": [{"trigger": "minecraft:entity_spawned"}, groups("from_abandoned_village")]},
        "minecraft:entity_spawned": {"sequence": [{**weighted((9500, groups("adult")), (425, groups("baby")), (75, groups("baby", "jockey"))), "filters": lacks("variant")},
                                                  {**any_job(JOBS), "filters": all_of(lacks("variant"), lacks("is_baby"))}, {"trigger": "minecraft:add_biome_and_skin"}, DOORS("can_break_doors")]},
        "minecraft:become_cleric": groups("cleric"),
        "minecraft:add_biome_and_skin": {"sequence": [{"randomize": [{"weight": 1, **groups(f"villager_skin_{n}")} for n in range(6)]},
                                                      *({"filters": place, **groups(f"{land}_villager")} for land, place in where.items())]},
        "minecraft:as_baby": {"sequence": [groups("baby"), {"trigger": "minecraft:add_biome_and_skin"}]}, "minecraft:entity_born": {"trigger": "minecraft:as_baby"},
        "minecraft:spawn_skilled_adult": {"sequence": [{"filters": lacks("variant"), **groups("adult")}, {**any_job(learned), "filters": lacks("variant")}, {"trigger": "minecraft:add_biome_and_skin"}]},
        # Wer er als Dorfbewohner war, sieht man ihm noch an: Beruf, Herkunft, Gesicht
        "minecraft:entity_transformed": {"sequence": [
            {"filters": {"test": "has_component", "subject": "other", "value": "minecraft:is_baby"}, **groups("baby")},
            {"filters": all_of(lacks("variant"), lacks("is_baby", "other")), "sequence": [groups("adult"), *was]},
            {"filters": lacks("mark_variant"), "sequence": [{"filters": other(n, "is_mark_variant"), **groups(f"{land}_villager")} for n, land in enumerate(LANDS, 1)]},
            {"filters": lacks("skin_id"), "sequence": [{"filters": other(n, "is_skin_id"), **groups(f"villager_skin_{n}")} for n in range(6)]}]},
        "villager_converted": groups("to_villager")}
    own = {**body(families, equip=3, look=10, table="zombie"), "minecraft:attack": {"damage": 3}, "minecraft:movement": {"value": WALK}, "minecraft:movement.basic": {}, "minecraft:shareables": wishes(),
           "minecraft:navigation.walk": {"is_amphibious": True, "can_pass_doors": True, "can_break_doors": True, "avoid_sun": False},
           "minecraft:offspring": {"offspring_pairs": {"minecraft:zombie_villager_v2": "minecraft:zombie_villager_v2"}}, "minecraft:behavior.use_kinetic_weapon": lance(priority=6),
           "minecraft:behavior.hurt_by_target": {"priority": 1}, "minecraft:behavior.melee_box_attack": {"priority": 7, "can_spread_on_fire": True}, "minecraft:behavior.nearest_attackable_target": seeks(48, 48, forget=None),
           "minecraft:interact": {"interactions": [{"use_item": True, "interact_text": "action.interact.cure", "on_interact": {"event": "villager_converted", "target": "self", "filters": all_of(
               {"test": "has_equipment", "subject": "other", "domain": "hand", "value": "golden_apple"}, {"test": "has_component", "subject": "self", "value": "minecraft:effect.weakness"})}}]}}
    own["minecraft:behavior.stomp_turtle_egg"]["priority"] = 4
    return {"components": own, "component_groups": kinds, "events": events, "properties": {}}


def zombie_pigman() -> dict:
    families = ["zombie_pigman", "undead", "monster", "mob"]
    calm, angry = "minecraft:pig_zombie_calm", "minecraft:pig_zombie_angry"
    kinds = {
        "minecraft:pig_zombie_baby": child(["baby_undead", "baby_zombie_pigman", "undead", "monster", "mob"], run=False),
        "minecraft:pig_zombie_adult": grown(None, **{"minecraft:type_family": {"family": families}}),
        "minecraft:strider_jockey": {"minecraft:equipment": {"table": "loot_tables/entities/zombified_piglin_rider_gear.json"}},
        "minecraft:pig_zombie_jockey": {"minecraft:behavior.find_mount": {"priority": 1, "within_radius": 16, "start_delay": 15, "max_failed_attempts": 20}},
        # Wer einen von ihnen schlägt, hat alle in der Nähe gegen sich
        angry: {"minecraft:angry": {"duration": 25, "broadcast_anger": True, "broadcast_range": 20, "broadcast_anger_when_dying": False, "calm_event": {"event": "minecraft:on_calm", "target": "self"}}},
        calm: {"minecraft:on_target_acquired": {"event": "minecraft:become_angry", "target": "self"}}}
    is_baby = {"test": "has_component", "subject": "other", "value": "minecraft:is_baby"}
    events = {
        "minecraft:entity_spawned": AGES("spawn_adult", "spawn_baby", "spawn_baby_jockey"), "minecraft:entity_born": {"trigger": "minecraft:as_baby"}, "minecraft:as_baby": groups("minecraft:pig_zombie_baby", calm),
        "spawn_adult": groups("minecraft:pig_zombie_adult", calm), "spawn_baby": groups("minecraft:pig_zombie_baby", calm), "spawn_baby_jockey": groups("minecraft:pig_zombie_baby", "minecraft:pig_zombie_jockey", calm),
        "minecraft:spawn_as_strider_jockey": groups("minecraft:strider_jockey"), "minecraft:on_calm": swap([calm], [angry]), "minecraft:become_angry": swap([angry], [calm]),
        "minecraft:entity_transformed": {"sequence": [{"filters": is_baby, "trigger": "spawn_baby"}, {"filters": {**is_baby, "operator": "!="}, "trigger": "spawn_adult"}]}}
    own = {**body(families, equip=3, look=9, burns=False, table="zombie_pigman"), "minecraft:attack": {"damage": 5}, "minecraft:movement": {"value": WALK}, "minecraft:movement.basic": {}, "minecraft:fire_immune": {},
           "minecraft:shareables": wishes(), "minecraft:equipment": {"table": "loot_tables/entities/zombie_pigman_gear.json"},
           "minecraft:navigation.walk": {"is_amphibious": True, "can_pass_doors": True, "can_open_doors": True, "can_path_over_lava": True, "avoid_water": True, "avoid_portals": True},
           "minecraft:offspring": {"offspring_pairs": {"minecraft:zombie_pigman": "minecraft:zombie_pigman"}}, "minecraft:behavior.use_kinetic_weapon": lance(priority=4, speed=1.5),
           "minecraft:behavior.hurt_by_target": {"priority": 1}, "minecraft:behavior.melee_box_attack": {"priority": 5, "speed_multiplier": 1.5},
           "minecraft:behavior.mount_pathing": {"priority": 2, "speed_multiplier": 1.25, "target_dist": 0, "track_target": True}}
    own.pop("minecraft:hurt_on_condition")                                  # (Lava macht ihm nichts aus)
    del own["minecraft:behavior.pickup_items"]["excluded_items"], own["minecraft:equip_item"]["excluded_items"][0]
    return {"components": own, "component_groups": kinds, "events": events, "properties": {}}


MINDS = {"zombie": ("minecraft:zombie", zombie), "husk": ("minecraft:husk", husk), "drowned": ("minecraft:drowned", drowned), "zombie_villager": ("minecraft:zombie_villager_v2", zombie_villager),
         "zombified_piglin": ("minecraft:zombie_pigman", zombie_pigman)}


def entity(name: str, looks: int, most: int) -> dict:
    """Die ganze Datei für ein Wesen. `looks`: so viele Gestalten hat es (0: seine Gestalt steckt in Beruf und Gesicht), `most`: höchste Nummer einer Bewegung."""
    identifier, make = MINDS[name]
    mind = make()
    properties = {**mind["properties"], "kingdomsatwar:lost": {"type": "int", "range": [0, 15], "default": 0, "client_sync": True},
                  "kingdomsatwar:zug": {"type": "int", "range": [0, most], "default": 0, "client_sync": True}, "kingdomsatwar:spear": {"type": "bool", "default": False, "client_sync": False}}
    if looks > 1:
        properties["kingdomsatwar:look"] = {"type": "int", "range": [0, looks - 1], "default": 0, "client_sync": True}
    hunts = mind["components"].get("minecraft:behavior.nearest_attackable_target")
    crawl = {"minecraft:collision_box": {"width": 0.8, "height": 0.68}, "minecraft:jump.static": {"jump_power": 0.0},
             "minecraft:variable_max_auto_step": {"base_value": 1.0625, "controlled_value": 1.0625, "jump_prevented_value": 1.0625}}
    # (Nimmt man eine Gruppe wieder fort, kommt das, was sie überdeckte, nicht von selbst zurück – gemessen: Darum steht er mit einer eigenen wieder auf.)
    kinds = {**mind["component_groups"], "kaw:kriecht": crawl, "kaw:liegt": {"minecraft:collision_box": {"width": 1.1, "height": 0.68}}, "kaw:aufrecht": {"minecraft:collision_box": {"width": 0.6, "height": 1.9}},
             # Tot, aber noch nicht fort: Er dreht sich nach niemandem mehr um, und wer nach dem Nächsten schlägt, schlägt über ihn hinweg
             "kaw:tot": {"minecraft:collision_box": {"width": 0.6, "height": 0.3}, "minecraft:body_rotation_blocked": {}, "minecraft:movement": {"value": 0}},
             # Einer hat die Horde gerufen: Er kommt, auch wenn er die Beute (`BEUTE`: so heißt das Schlagwort an ihr) nicht sieht
             "kaw:gerufen": {"minecraft:behavior.nearest_attackable_target": {"priority": 1, "within_radius": 48, "must_see": False, "reselect_targets": True, "entity_types": [
                 {"filters": {"test": "has_tag", "subject": "other", "value": "kaw_beute"}, "max_dist": 48}]}},
             "kaw:ungerufen": {"minecraft:behavior.nearest_attackable_target": hunts} if hunts else {}}
    spear = {"test": "has_equipment_tag", "domain": "hand", "value": "minecraft:is_spear"}
    events = {**mind["events"], "kaw:kriecht": groups("kaw:kriecht"), "kaw:liegt": swap(["kaw:liegt"], ["kaw:aufrecht"]), "kaw:steht": swap(["kaw:aufrecht"], ["kaw:liegt"]), "kaw:tot": groups("kaw:tot"),
              "kaw:kommt": swap(["kaw:gerufen"], ["kaw:ungerufen"]), "kaw:ruht": swap(["kaw:ungerufen"], ["kaw:gerufen"]),
              "kaw:hand": {"sequence": [{"filters": spear, "set_property": {"kingdomsatwar:spear": True}}, {"filters": never(spear), "set_property": {"kingdomsatwar:spear": False}}]}}
    description = {"identifier": identifier, "spawn_category": "monster", "is_spawnable": True, "is_summonable": True, "properties": properties}
    return {"format_version": FORMAT, "minecraft:entity": {"description": description, "component_groups": kinds, "components": mind["components"], "events": events}}
