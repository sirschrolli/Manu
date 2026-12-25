"""Bosse: macht aus den umgewandelten Wesen Bosse, die ein Script führt (bp/scripts/boss/core).

Welche das sind und wie ihr Körper aussieht, steht in tools/kaw/bosses/<thema>.json – je Boss Trefferzonen, Maul und Halsansatz (Felder: siehe
bosse.json; mehrere Namen in einem Schlüssel bekommen denselben Eintrag). Daraus und aus den Werten der Java-Mod entstehen:

- bp/entities/<boss>.json: kein eigener Verstand mehr (das Script läuft, dreht und zielt), dafür Gruppen zum Umschalten – Boden, Luft und Geist
  (Physik), die Bossleiste und die Trefferzonen. Bedrock dreht Trefferzonen nicht mit dem Wesen, darum gibt es sie für acht Blickrichtungen
  (kaw:dreh_0 … kaw:dreh_7, im Flug kaw:dreh_0_luft …); das Script schaltet um. Mit "ai": true bleibt der eigene Verstand in der Gruppe kaw:ki.
- rp/animations, rp/entity: Gesten folgen dem Tempo des Bosses (kingdomsatwar:tempo), der Hals dem Blick (kingdomsatwar:neck).
- bp/scripts/data/bosses.js: Leben, Rüstung, Tempo, Größe und Zonen für das Script.
- die Bossleisten (bossbars.py), die Teilchen (bossart.py) und die Kampfwelten (arenas.py)."""
import json
import math
from pathlib import Path

from .rig import rnd

FOLDER = Path(__file__).parent / "bosses"
#: Bewegungen, die ihre eigene Zeit haben (Schleifen und Zustände)
STEADY = {"idle", "walk", "run", "fly", "climb", "dive", "glide", "look", "swing", "sit", "baby", "swim"}


def entries() -> dict:
    """Name -> Angaben aus allen Dateien unter tools/kaw/bosses."""
    found = {}
    for file in sorted(FOLDER.glob("*.json")):
        for names, value in json.loads(file.read_text(encoding="utf-8")).items():
            if names.startswith("_"):
                continue
            for name in names.split():
                if name in found:
                    raise ValueError(f"{name} steht zweimal in tools/kaw/bosses")
                found[name] = value
    return found


def zones(entry) -> list:
    return [{"name": z[0], "w": z[1], "h": z[2], "factor": z[3], "at": z[4], **({"air": z[5]} if len(z) > 5 and z[5] else {}), **({"head": 1} if len(z) > 6 and z[6] else {})}
            for z in entry.get("zones", [])]


def turned(point, step):
    """Ein Ort am Körper (links, oben, vorn) als Abstand in der Welt, wenn der Boss in die Richtung step · 45° blickt."""
    a = math.radians(step * 45)
    x, y, z = point
    return [rnd(x * math.cos(a) - z * math.sin(a), 2), rnd(y, 2), rnd(x * math.sin(a) + z * math.cos(a), 2)]


class Boss:
    def __init__(self, ctx, name, entry):
        self.ctx, self.name, self.entry = ctx, name, entry
        self.v = ctx.entities.get(f"kingdomsatwar:{name}")
        self.a = {k.split(":")[1]: x for k, x in (self.v or {}).get("attributes", {}).items()}
        self.scale = self.a.get("scale", 1)         # (die Maße im Export sind die der Wesensart, die Größe des Wesens kommt in Java als Wert dazu)

    def body(self) -> dict:
        """Was das Script wissen muss."""
        v, a = self.v, self.a
        return {"health": rnd(a["max_health"]), "armor": rnd(a.get("armor", 0)), "toughness": rnd(a.get("armor_toughness", 0)), "speed": rnd(a.get("movement_speed", 0.25)),
                "attack": rnd(a.get("attack_damage", 0)), "width": rnd(v["width"] * self.scale, 2), "height": rnd(v["height"] * self.scale, 2), "eye": rnd(v.get("eye", v["height"] * 0.85), 2),
                "step": rnd(a.get("step_height", 0.6), 2), "follow": rnd(a.get("follow_range", 32)), **({"xp": v["xp"]} if v.get("xp") else {}),
                "hud": int(self.entry.get("hud", 64)), **({"dark": 1} if self.entry.get("darken") else {}),
                **{k: self.entry[k] for k in ("mouth", "neck", "swims") if k in self.entry}, **({"parts": list(self.entry["parts"])} if "parts" in self.entry else {}), **({"zones": zones(self.entry)} if self.entry.get("zones") else {})}

    def change(self, pack, path, fn) -> bool:
        """Liest eine schon umgewandelte Datei, ändert sie und schreibt sie zurück."""
        file = (self.ctx.bp if pack == "bp" else self.ctx.rp) / path
        if not file.is_file():
            return False
        value = json.loads(file.read_text(encoding="utf-8"))
        if fn(value) is not False:
            self.ctx.from_base.discard(file)
            file.unlink()
            file.write_text(json.dumps(value, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
        return True

    # ---------------------------------------------------------------- Verhalten
    def mind(self, data):
        entity = data["minecraft:entity"]
        c, groups, events = entity["components"], entity.setdefault("component_groups", {}), entity.setdefault("events", {})
        properties = entity["description"].setdefault("properties", {})
        ai = {k: c.pop(k) for k in list(c) if k.startswith(("minecraft:behavior.", "minecraft:navigation.", "minecraft:movement."))}
        for key in ("minecraft:loot", "minecraft:experience_reward", "minecraft:despawn", "minecraft:hurt_on_condition"):
            c.pop(key, None)                       # Beute und Erfahrung gibt das Script (boss/core/reward.js), wenn der Boss gefallen ist
        ambient = c.pop("minecraft:ambient_sound_interval", None)
        c["minecraft:persistent"] = {}
        if self.scale != 1:
            c["minecraft:collision_box"] = {"width": rnd(self.v["width"] * self.scale, 2), "height": rnd(self.v["height"] * self.scale, 2)}
        c["minecraft:knockback_resistance"] = {"value": 1}
        c["minecraft:body_rotation_always_follows_head"] = {}
        # Rüstung, Zonen und Obergrenzen rechnet boss/core/health.js; hier nur, was einem Boss nie schadet
        c["minecraft:damage_sensor"] = {"triggers": [{"cause": cause, "deals_damage": "no"} for cause in ("fall", "suffocation", "drowning", "fly_into_wall")]}
        still = {"has_gravity": False} if not c.get("minecraft:physics", {}).get("has_gravity", True) else {}
        c["minecraft:physics"] = still
        # „ghostly“: Im Flug gleitet er durch Laub, Äste und Wände (Bosse, die immer schweben)
        air = {"has_gravity": False, **({"has_collision": False} if self.entry.get("ghostly") else {})}
        for name, physics in (("boden", {}), ("luft", air), ("geist", {"has_gravity": False, "has_collision": False})):
            groups[f"kaw:{name}"] = {"minecraft:physics": physics}
            events[f"kaw:{name}"] = {"remove": {"component_groups": [f"kaw:{n}" for n in ("boden", "luft", "geist") if n != name]}, "add": {"component_groups": [f"kaw:{name}"]}}
        # Seine Leiste kommt über den Untertitel (bossbars.py), nicht über „minecraft:boss“: Dessen Balken nennt am Gerät jeden „Unbekannt“. Die Gruppe heißt noch so,
        # weil sie in gespeicherten Welten steht; wach ist er, solange sie gilt
        groups["kaw:leiste"] = {"minecraft:ambient_sound_interval": ambient} if ambient else {}
        events["kaw:leiste_an"] = {"add": {"component_groups": ["kaw:leiste"]}}
        events["kaw:leiste_aus"] = {"remove": {"component_groups": ["kaw:leiste"]}}
        if self.entry.get("ai"):
            groups["kaw:ki"] = ai
            events["kaw:ki_an"] = {"add": {"component_groups": ["kaw:ki"]}}
            events["kaw:ki_aus"] = {"remove": {"component_groups": ["kaw:ki"]}}
        properties["kingdomsatwar:act"] = {"type": "int", "range": [0, 63], "default": 0, "client_sync": True}
        properties["kingdomsatwar:tempo"] = {"type": "float", "range": [0.5, 2.0], "default": 1.0, "client_sync": True}
        properties["kingdomsatwar:neck"] = {"type": "float", "range": [-75.0, 75.0], "default": 0.0, "client_sync": True}
        if "parts" in self.entry:
            # „parts“: Was das Script verschwinden lassen kann – Bit 0 der ganze Boss, danach je Teil eines (Knochen des Modells)
            properties["kingdomsatwar:off"] = {"type": "int", "range": [0, 2 ** (len(self.entry["parts"]) + 1) - 1], "default": 0, "client_sync": True}
        found = zones(self.entry)
        if found:
            box = c["minecraft:collision_box"]
            names = []
            for air in (False, True):
                if air and not any("air" in z for z in found):
                    continue
                for step in range(8):
                    name = f"kaw:dreh_{step}" + ("_luft" if air else "")
                    names.append(name)
                    groups[name] = {"minecraft:custom_hit_test": {"hitboxes": [{"width": box["width"], "height": box["height"], "pivot": [0, rnd(box["height"] / 2, 2), 0]}] + [
                        {"width": z["w"], "height": z["h"], "pivot": turned(z.get("air", z["at"]) if air else z["at"], step)} for z in found]}}
            for name in names:
                events[name] = {"remove": {"component_groups": [n for n in names if n != name]}, "add": {"component_groups": [name]}}

    # ---------------------------------------------------------------- Beute
    def loot(self, data):
        """Die Beute würfelt das Script (boss/core/reward.js) für jeden, der mitkämpfte – ohne den Töter. Gemessen: „killed_by_player“ schlägt dort immer fehl,
        und ein Herzkristall fiele nie. Die Bedingung ist hier ohnehin erfüllt; „mit Plünderung“ wird zur einfachen Wahrscheinlichkeit."""
        for pool in data.get("pools", []):
            for part in (pool, *pool.get("entries", [])):
                kept = []
                for c in part.get("conditions", []):
                    kind = c["condition"].split(":")[-1]
                    if kind == "random_chance_with_looting":
                        kept.append({"condition": "random_chance", "chance": c["chance"]})
                    elif kind != "killed_by_player":
                        kept.append(c)
                if "conditions" in part:
                    part["conditions"] = kept
                    if not kept:
                        del part["conditions"]

    # ---------------------------------------------------------------- Aussehen
    def moves(self, data):
        for name, clip in data["animations"].items():
            kind = name.split(".")[-1]
            if kind == "look":
                for bone in clip.get("bones", {}).values():
                    if isinstance(bone.get("rotation"), list):
                        bone["rotation"] = [x.replace("query.target_y_rotation", "(query.target_y_rotation + variable.hals)") if isinstance(x, str) else x for x in bone["rotation"]]
            elif kind not in STEADY and not kind.startswith(("mood_", "state_")) and kind != "death" and not clip.get("anim_time_update") and clip.get("loop") is not True:
                clip["anim_time_update"] = "query.anim_time + query.delta_time * query.property('kingdomsatwar:tempo')"

        for part, bones in self.entry.get("parts", {}).items():
            data["animations"][f"animation.kaw.{self.name}.off_{part}"] = {"loop": True, "bones": {bone: {"scale": 0} for bone in bones}}

    def face(self, data):
        description = data["minecraft:client_entity"]["description"]
        scripts = description.setdefault("scripts", {})
        if "variable.hals = 0;" in scripts.get("initialize", []):
            return False                           # (schon geschehen: Der Bau setzt auf ein fertiges Paket auf)
        if "parts" in self.entry:
            off = lambda i: f"math.mod(math.floor(query.property('kingdomsatwar:off') / {2 ** i}), 2)"
            description["render_controllers"] = [{name: f"({when}) && !{off(0)}" for name, when in (c if isinstance(c, dict) else {c: "1"}).items()} for c in description["render_controllers"]]
            for i, part in enumerate(self.entry["parts"], 1):
                description.setdefault("animations", {})[f"off_{part}"] = f"animation.kaw.{self.name}.off_{part}"
                scripts.setdefault("animate", []).append({f"off_{part}": off(i)})
        scripts.setdefault("initialize", []).append("variable.hals = 0;")
        scripts.setdefault("pre_animation", []).append("variable.hals = variable.hals + (query.property('kingdomsatwar:neck') - variable.hals) * math.min(1, query.delta_time * 6);")

    def build(self) -> bool:
        if not self.v or not self.change("bp", f"entities/{self.name}.json", self.mind):
            self.ctx.warn(f"Boss {self.name}: kein umgewandeltes Wesen")
            return False
        for kind in ("", ".first"):
            self.change("bp", f"loot_tables/entities/{self.name}{kind}.json", self.loot)
        if self.change("rp", f"animations/{self.name}.animation.json", self.moves):
            self.change("rp", f"entity/{self.name}.entity.json", self.face)
        return True


def run(ctx):
    from . import arenas, bossart, bossbars, mages, schrolli, welten
    schrolli.prepare(ctx)
    own = entries()
    bodies = {}
    count = 0
    for name, entry in own.items():
        boss = Boss(ctx, name, entry)
        if boss.build():
            count += 1
            bodies[name] = boss.body()
    ctx.write("bp", "scripts/data/bosses.js", "// Erzeugt von tools/kaw/bosses.py: Leben, Rüstung, Tempo, Größe und Trefferzonen der Bosse (aus den Werten der Java-Mod).\n"
              "export const BODIES = {\n" + "".join(f"  {json.dumps(k)}: {json.dumps(x, separators=(',', ':'))},\n" for k, x in bodies.items()) + "};\n")
    ctx.report(f"{count} Bosse")
    mages.run(ctx)
    bossart.run(ctx)
    bossbars.run(ctx)
    arenas.run(ctx)
    welten.run(ctx)
