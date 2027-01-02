"""Kopfgeld und Kerker: was Räuber dafür in ihren Dateien brauchen.

  entities/bandit, bandit_archer, bandit_captain    ihr Kämpfen und Umherstreifen als Gruppe „kaw:wild“, die ein Script abschaltet, wenn sie sich ergeben;
                                                    „kaw:bound“ geht an der Kette, „kaw:gang“ bleibt beim Lager
  entities/… und pirate, pirate_captain             „kaw:alarm“: Einer hat ihn gerufen, er kommt, auch wenn er den Spieler nicht sieht
  entity/…                                          Haltungen der Hände (ergeben, gefesselt) und Sitzen wie bei den Soldaten
  textures/kaw/gui/wanted/<art>_<gesicht>           ihre Gesichter auf Pergament, für Steckbriefe und Kerkerbuch"""
import json

import numpy as np
from PIL import Image

from . import chainleash
from .war import looks, save

STEP = 57
BANDITS = ("bandit", "bandit_archer", "bandit_captain")
LIVELY = ("minecraft:behavior.melee_box_attack", "minecraft:behavior.ranged_attack", "minecraft:behavior.random_stroll", "minecraft:behavior.look_at_player", "minecraft:behavior.random_look_around",
          "minecraft:behavior.hurt_by_target", "minecraft:behavior.nearest_attackable_target", "minecraft:behavior.look_at_target", "minecraft:shooter", "minecraft:despawn", "minecraft:pushable_by_entity")


PIRATES = ("pirate", "pirate_captain")
#: Ruft einer die anderen, kommen sie auch zu einem Spieler, den sie selbst nicht sehen (Java: HurtByTargetGoal.setAlertOthers, PirateEntity.call, BanditCaptain.setTarget; hier
#: war/bounty/captive.js, `rouse`). Nach zwölf Sekunden zählt wieder nur, wen sie sehen. (Eine zweite Zielwahl neben der eigenen: Die bleibt stehen, wenn die Gruppe wieder geht.)
ALARM = {"minecraft:behavior.nearest_prioritized_attackable_target": {"priority": 1, "within_radius": 36, "must_see": False, "persist_time": 8, "entity_types": [
             {"filters": {"test": "is_family", "subject": "other", "value": "player"}, "max_dist": 36, "priority": 0}]},
         "minecraft:timer": {"looping": False, "time": 12, "time_down_event": {"event": "kaw:calm", "target": "self"}}}


def touchable(text: str) -> dict:
    return {"interactions": [{"on_interact": {"filters": {"test": "is_family", "subject": "other", "value": "player"}, "event": "kaw:touch", "target": "self"}, "interact_text": text}]}


def rallies(entity: dict) -> None:
    """Einer für alle: Wer geschlagen wird, ruft die anderen (`alert_same_type` kennt das Spiel nicht mehr)."""
    groups, events = entity.setdefault("component_groups", {}), entity.setdefault("events", {})
    groups["kaw:alarm"] = ALARM
    events["kaw:alarm"] = {"add": {"component_groups": ["kaw:alarm"]}}
    events["kaw:calm"] = {"remove": {"component_groups": ["kaw:alarm"]}}


def crews(ctx) -> None:
    for name in PIRATES:
        path = f"entities/{name}.json"
        data = json.loads((ctx.bp / path).read_text(encoding="utf-8"))
        rallies(data["minecraft:entity"])
        ctx.rewrite("bp", path, data)


def minds(ctx) -> None:
    for name in BANDITS:
        path = f"entities/{name}.json"
        data = json.loads((ctx.bp / path).read_text(encoding="utf-8"))
        entity = data["minecraft:entity"]
        rallies(entity)
        parts, groups, events = entity["components"], entity.setdefault("component_groups", {}), entity.setdefault("events", {})
        wild = groups.setdefault("kaw:wild", {})
        for key in LIVELY:
            if key in parts:
                wild[key] = parts.pop(key)
        parts["minecraft:variable_max_auto_step"] = {"base_value": 1.3, "controlled_value": 1.3, "jump_prevented_value": 1.3}
        groups["kaw:gang"] = {"minecraft:persistent": {}, "minecraft:home": {"restriction_radius": 12, "restriction_type": "random_movement"}, "minecraft:behavior.move_towards_home_restriction": {"priority": 5, "speed_multiplier": 1}}
        groups["kaw:yielded"] = {"minecraft:persistent": {}, "minecraft:experience_reward": {"on_death": "0"}, "minecraft:interact": touchable("action.interact.kaw.shackle")}
        groups["kaw:bound"] = {"minecraft:persistent": {}, "minecraft:pushable_by_entity": {}, "minecraft:experience_reward": {"on_death": "0"}, "minecraft:interact": touchable("action.interact.kaw.lead"), "minecraft:leashable": {"presets": [{"soft_distance": 4, "hard_distance": 9, "max_distance": 22}]}}
        groups["kaw:jailed"] = {"minecraft:persistent": {}, "minecraft:experience_reward": {"on_death": "0"}, "minecraft:loot": {"table": "loot_tables/empty.json"}}
        every = [g for g in groups if g not in ("kaw:yielded", "kaw:bound", "kaw:jailed")]
        for event in {"minecraft:entity_spawned", "kingdomsatwar:natural"} & {"minecraft:entity_spawned", *events}:
            added = events.setdefault(event, {}).setdefault("add", {}).setdefault("component_groups", [])
            if "kaw:wild" not in added:
                added.append("kaw:wild")
        events["kaw:gang"] = {"add": {"component_groups": ["kaw:gang"]}}
        events["kaw:yielded"] = {"remove": {"component_groups": every}, "add": {"component_groups": ["kaw:yielded"]}}
        events["kaw:bound"] = {"remove": {"component_groups": [*every, "kaw:yielded"]}, "add": {"component_groups": ["kaw:bound"]}}
        events["kaw:jailed"] = {"remove": {"component_groups": [*every, "kaw:yielded", "kaw:bound"]}, "add": {"component_groups": ["kaw:jailed"]}}
        events.setdefault("kaw:touch", {})
        properties = entity["description"].setdefault("properties", {})
        properties["kingdomsatwar:hands"] = {"type": "int", "range": [0, 9], "default": 0, "client_sync": True}
        properties["kingdomsatwar:rest"] = {"type": "int", "range": [0, 3], "default": 0, "client_sync": True}
        ctx.rewrite("bp", path, data)
    ctx.rewrite("bp", "loot_tables/empty.json", {"pools": []})


def portraits(ctx) -> None:
    """Ein Kopf von vorn auf vergilbtem Pergament."""
    noise = np.random.default_rng(5)
    for name in BANDITS:
        for face in range(3):
            skin = Image.open(ctx.rp / f"textures/kaw/entity/{name}/{face}.png").convert("RGBA")
            k = skin.width // 64 if skin.width in (64, 128) and skin.height == skin.width else 1
            head = skin.crop((8 * k, 8 * k, 16 * k, 16 * k))
            head.alpha_composite(skin.crop((40 * k, 8 * k, 48 * k, 16 * k)))
            sheet = np.zeros((32, 32, 4), np.uint8)
            sheet[...] = (214, 190, 142, 255)
            sheet[..., :3] = np.clip(sheet[..., :3] + noise.integers(-9, 10, (32, 32, 1)), 0, 255)
            sheet[[0, 31], :] = sheet[:, [0, 31]] = (112, 82, 46, 255)
            sheet[1, 1:31] = sheet[1:31, 1] = (232, 212, 168, 255)
            for y, x in ((0, 0), (0, 31), (31, 0), (31, 31), (0, 1), (1, 31), (30, 31), (31, 1)):
                sheet[y, x] = 0
            image = Image.fromarray(sheet, "RGBA")
            image.alpha_composite(head.resize((24, 24), 0), (4, 4))
            save(ctx, f"textures/kaw/gui/wanted/{name}_{face}", image)


def run(ctx) -> None:
    minds(ctx)
    crews(ctx)
    looks(ctx, list(BANDITS), layered=False)
    chainleash.run(ctx, BANDITS)
    portraits(ctx)
    ctx.report("drei Arten von Räubern, neun Gesichter")
