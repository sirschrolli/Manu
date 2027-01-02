"""Die Stimmen der Wesen: rp/sounds.json (Ruf, Schmerz, Tod, Schritt – das spielt das Spiel von selbst) und scripts/data/voices.js (Klänge zu Gesten
und Treffern – das spielen core/body.js und ambience/voices.js).

Welcher Laut zu wem gehört, sagt der Export (`sounds`, `ambient_interval`); Lautstärke, Stimmlage und Schritte stehen im Java-Quelltext
(getSoundVolume, getVoicePitch, playStepSound) und werden dort gelesen. Was davon abweicht, steht hier in den Tabellen."""
import json
import re

from . import untote, vanillasounds
from .common import MOD
from .entity_minds import java
from .javacode import split_choice
from .merfolk import called

VANILLA_IDS = json.loads((__import__("pathlib").Path(__file__).parent / "vanilla_ids.json").read_text(encoding="utf-8"))
#: Stimmlage, wenn Java nichts anderes sagt (dort 1 ± 0,2, die Mitte am häufigsten)
PITCH = (0.86, 1.14)

#: Was der Export nicht wissen konnte, weil es vom Zustand abhängt (ein schlafender Boss schweigt oder schnarcht, ein Schlüpfling zirpt)
FIXED = {
    "cyclops": {"ambient": "entity.cyclops.ambient"}, "minotaur": {"ambient": "entity.minotaur.ambient"},
    "troll_father": {"ambient": "entity.cave_troll.ambient"}, "clockmaker": {"ambient": "entity.hour_warden.ambient"},
    "shard_warden": {"ambient": "entity.shard_warden.ambient"}, "mimic": {"ambient": "entity.mimic.ambient"}, "village_ghost": {"ambient": "entity.village_ghost.ambient"},
    "griffin": {"ambient": "entity.griffin.growl", "ambient.in.air": "entity.griffin.screech"}, "goose": {"ambient": "entity.goose.ambient", "ambient.aggressive": "entity.goose.hiss"},
    "wild_boar": {"ambient": "entity.wild_boar.ambient", "ambient.aggressive": "entity.wild_boar.angry"},
    "snow_leopard": {"ambient": "entity.snow_leopard.ambient", "ambient.aggressive": "entity.snow_leopard.hiss", "sleep": "entity.snow_leopard.purr"},
    "bloodhound": {"ambient": "minecraft:entity.wolf_big.ambient", "ambient.worried": "minecraft:entity.wolf_big.whine", "pant": "minecraft:entity.wolf_big.panting",
                   "step": "minecraft:entity.wolf.step"},
    "rime_wolf": {"ambient": "minecraft:entity.wolf_big.ambient", "ambient.aggressive": "minecraft:entity.wolf_big.growl", "step": "minecraft:entity.wolf.step"},
    # Wer beim Zähmen seinen Reiter abwirft, sagt es ihm („mad“ spielt das Spiel selbst: getAngrySound)
    "mammoth": {"mad": "entity.mammoth.trumpet"}, "primeval_elk": {"mad": "entity.primeval_elk.angry"},
    "truffle_pig": {"step": "minecraft:entity.pig.step"}, "warhorse": {}, "bear": {"step": "minecraft:entity.polar_bear.step"},
    **{n: {"ambient": f"entity.{n}.ambient"} for n in ("brass_sentinel", "brood_mother", "chain_lord", "chorus_warden", "crypt_king", "dungeon_master", "fungal_colossus", "ghost_captain", "gorrak",
                                                      "jackal_warden", "mycelium_mother", "necromancer", "rune_warden", "sand_pharaoh", "shadow_archivist", "spider_knight", "spider_queen")},
    # Soldaten und die Krieger der Reiche schreien aus dem Script (war/army/wounds.js, war/realm/warriors.js): Nur das weiß, wer dem Namen nach eine Frau ist –
    # und niemand soll zweimal zugleich schreien
    **{n: {"hurt": "", "death": ""} for n in ("swordsman", "archer", "knight", "captain", "spearman", "crossbowman", "shieldbearer", "man_at_arms", "lancer", "engineer", "field_surgeon",
                                              "realm_footman", "realm_archer", "realm_crossbowman", "realm_knight", "realm_captain", "realm_lord")},
    # Ein Steinbild stöhnt nicht wie ein Spieler: In Java zerbröckelt es, ohne verletzt zu werden oder zu sterben (StoneStatue.crumble)
    "stone_statue": {"hurt": "", "death": ""},
    # Der Dorfgeist seufzt aus dem Script (events/ghosts.js), und nur, solange man ihn sieht
    "village_ghost": {"ambient": ""},
    # Eigene Drachen: Ihre Stimme hängt am Alter, und das Spiel kennt nur eine Stimmlage je Art – Ruf, Schmerz und Tod spielt companions/dragon/index.js (speak)
    **{f"{e}_dragon": {"ambient": "", "hurt": "", "death": ""} for e in ("fire", "ice", "lightning", "nature", "earth", "water")},
    # Drachenbosse, Erzmagier und Schrolli schreien in Java nicht bei jedem Treffer (playHurtSound). Den Abstand hält boss/core/health.js ein (RARELY)
    **{n: {"hurt": ""} for n in (*(f"{e}_dragon_boss" for e in ("fire", "ice", "lightning", "nature", "earth", "water", "shadow")),
                                 *(f"{e}_mage" for e in ("fire", "ice", "lightning", "nature", "earth", "water")), "schrolli")},
}
#: Lautstärke und Stimmlage, wo der Quelltext mehr rechnet als eine Zahl: (Lautstärke, (tief, hoch)). Drachen: ausgewachsen.
LEVELS = {**{f"{e}_dragon": (1.4, (0.85, 1.0)) for e in ("fire", "ice", "lightning", "nature", "earth", "water")},
          **{n: (None, (0.85, 1.13)) for n in ("bandit", "bandit_archer", "bandit_captain", "pirate", "pirate_captain")},
          **{n: (None, (0.92, 1.08)) for n in ("swordsman", "archer", "knight", "captain", "spearman", "crossbowman", "shieldbearer", "man_at_arms", "lancer", "engineer", "field_surgeon",
                                              "realm_footman", "realm_archer", "realm_crossbowman", "realm_knight", "realm_captain", "realm_lord", "tourney_knight")}}
#: Schritte, die sich nicht ablesen lassen: (Klang, Lautstärke, (tief, hoch)); None: das Spiel nimmt den Klang des Bodens. Wer schwer gerüstet ist, klirrt.
STEPS = {
    "crypt_king": ("entity.crypt_king.step", 0.6, (1, 1)), "chain_lord": ("entity.chain_lord.step", 0.7, (1, 1)), "ghost_captain": ("entity.ghost_captain.step", 0.5, (1, 1)),
    "rime_wolf": ("minecraft:entity.wolf.step", 0.2, (0.9, 0.9)), "bloodhound": ("minecraft:entity.wolf.step", 0.15, (1, 1)), "truffle_pig": ("minecraft:entity.pig.step", 0.15, (1, 1)),
    **{f"{e}_dragon": ("entity.dragon.step", 0.55, (0.85, 1.0)) for e in ("fire", "ice", "lightning", "nature", "earth", "water")},
    **{n: ("entity.soldier.armor", 0.45, (1.25, 1.5)) for n in ("knight", "captain", "shieldbearer", "lancer", "realm_knight", "realm_captain", "realm_lord", "tourney_knight")},
    "man_at_arms": ("entity.soldier.armor", 0.55, (1.05, 1.3)), "vampire": None, "bear": ("minecraft:entity.polar_bear.step", 0.15, (1, 1)),
    **{n: None for n in ("swordsman", "archer", "spearman", "crossbowman", "engineer", "field_surgeon")},
}
#: Wer auf Hufen geht
HOOVES = ("warhorse", "centaur", "robber_knight")

#: Geste -> Methode im Java-Quelltext, deren Klang dazugehört („@“), oder „Klang Lautstärke tief hoch“. Bosse stehen nicht hier: Ihre Angriffe spielen
#: ihre Klänge selbst zum richtigen Zeitpunkt. `_air` am Ende eines Namens (dieselbe Geste im Flug) sucht core/body.js von selbst.
GESTURES = {
    "ash_wraith": {"bolt": "@tickBolt", "cloud": "@startCloud"}, "bloodhound": {"sniff": "@takeScent", "bay": "@endTrail"}, "centaur": {"kick": "@kick"},
    "carrier_pigeon": {"call": "entity.carrier_pigeon.coo 1.3 0.9 1.1"}, "raven": {"call": "entity.raven.caw 1.3 0.9 1.1"}, "owl": {"call": "entity.owl.hoot 1.3 0.95 1.05"},
    "chorus_maw": {"lash_left": "@lash", "lash_right": "@lash", "bite": "@bite", "spit": "@spit"}, "ember_wyrm": {"spit": "@spit", "bite": "@bite"},
    "flamingo": {"call": "entity.flamingo.call 1 0.95 1.15"}, "griffin": {"screech": "@screech", "eat": "@eatFromHand"}, "kobold": {"snatch": "@snatch"},
    "mammoth": {"trumpet": "@trumpet", "stomp": "@stomp"}, "mire_shambler": {"throwing": "entity.mire_shambler.throw 1.4 0.9 1.1", "grasp": "@startGrasp", "rise": "@rise"},
    "mire_snapper": {"snap": "@snap", "hiss": "entity.mire_snapper.hiss 1 0.9 1.1"}, "night_ram": {"stomp": "@stomp"}, "primeval_elk": {"bugle": "@bugle"},
    "rift_hound": {"howl": "@startHowl"}, "shard_warden": {"slam": "@slamImpact", "volley": "entity.shard_warden.shoot 1.4 0.9 1.1", "awaken": "@awaken"},
    "snow_leopard": {"pounce": "entity.snow_leopard.hiss 1 0.9 1.1", "eat": "entity.snow_leopard.eat 0.8 1 1"}, "soul_heron": {"stab": "@strike", "buffet": "@buffet"},
    "storm_gull": {"call": "entity.storm_gull.call 1 1 1.2", "snatch": "entity.storm_gull.call 1.2 1.1 1.1"}, "thorn_wight": {"volley": "@volley"}, "thorn_queen": {"volley": "@volley"},
    "triton": {"toss": "minecraft:entity.drowned.shoot 1 0.8 1"}, "truffle_pig": {"sniff": "entity.truffle_pig.sniff 0.9 0.85 1", "found": "entity.truffle_pig.find 1 0.85 1"},
    "vampire": {"vanish": "minecraft:entity.illusioner.prepare_mirror 1 0.7 0.7", "appear": "minecraft:entity.bat.takeoff 1 0.75 0.75"}, "void_maw": {"attack": "@bite"},
    "werewolf": {"howl": "@customServerAiStep", "pounce": "@pounceAt"}, "yeti": {"roar": "entity.yeti.roar 3 0.85 0.95", "grab": "@rip", "hurl": "entity.yeti.throw 1.6 0.85 0.95"},
    "basilisk": {"attack": "@rear"},
    **{f"{e}_dragon": {"breath": f"entity.dragon.breath.{e} 2 0.9 1", "roar": f"entity.{e}_dragon.roar 2.5 0.9 1"} for e in ("fire", "ice", "lightning", "nature", "earth", "water")},
    **{f"{e}_dragon_boss": {"roar": f"entity.{e}_dragon.roar 6 0.92 1.05"} for e in ("fire", "ice", "lightning", "nature", "earth", "water", "shadow")},
}
#: Klang beim Treffer (doHurtTarget), wo ihn schon eine Geste mitbringt oder ein Boss ihn selbst spielt
#: (bei den Soldaten spielt ihn schon der Hieb selbst: war/blows.js, blow)
NO_HIT = {"chorus_maw", "ember_wyrm", "void_maw", "swordsman", "knight", "captain", "spearman", "shieldbearer", "man_at_arms", "lancer",
          *(f"{e}_dragon" for e in ("fire", "ice", "lightning", "nature", "earth", "water"))}


#: Wann ein Wesen anders ruft als sonst: [(Bedingung, Ereignis)], die erste gilt. „@name“ steht für seine Haltung dieses Namens – dieselbe, nach der sich sein
#: Aussehen richtet. Hat es zu dem Ereignis keinen Laut, schweigt es. Wer eine Haltung „awake“ oder „wake“ hat, schläft ohne sie: Das ergänzt moods(), ebenso
#: die Ruhe der Bosse – wer schläft, betet oder schmiedet, schweigt, bis seine Leiste steht (Gruppe „kaw:leiste“, bosses.py),
#: und wer sich unsichtbar macht, verrät sich nicht. Nur die Magier raunen auch vorher. Die Bedingungen rechnet der Server; eine Abfrage, die er hier nicht
#: kennt, meldet er beim Start (gemessen: `query.mark_variant` und alle in dieser Tabelle kennt er hier, in `set_property` dagegen nicht).
WEAK = "query.is_tamed && query.health < query.max_health * 0.4"
MOODS = {
    "goose": [("query.has_target", "ambient.aggressive")], "wild_boar": [("query.has_target", "ambient.aggressive")], "rime_wolf": [("query.has_target", "ambient.aggressive")],
    "griffin": [("!query.is_on_ground && !query.is_in_water", "ambient.in.air")], "snow_leopard": [("query.is_tamed && @lie", "sleep"), ("query.has_target", "ambient.aggressive")],
    # (jedes dritte Mal hechelt er; ist er schwer verletzt, winselt er stattdessen)
    "bloodhound": [("@trail", "sleep"), (f"{WEAK} && math.random_integer(0, 2) == 0", "ambient.worried"), (f"!({WEAK}) && math.random_integer(0, 2) == 0", "pant")], "mimic": [("!@legs", "sleep")],
    "shard_warden": [("!@open", "sleep")], "kobold": [("@prowl", "sleep")], "mushroomling": [("@hide", "sleep")], "mire_shambler": [("@sunk", "sleep")], "giant_turtle": [("query.is_baby", "sleep")],
    "basilisk": [("@spread", "sleep")], "robber_knight": [("!@mounted", "sleep")], "ash_wraith": [("query.is_invisible", "sleep")],
    **{name: [(f"query.property('{MOD}:rest') == 1", "sleep")] for name in ("villager", "citizen")},                 # (im Bett redet keiner)
}
#: Reittiere, die aus der Hand fressen, kauen in Java mit ihrem eigenen Laut (getEatingSound); „eat“ spielt das Spiel, wenn es sie füttern lässt
EATS = {"mammoth": "entity.mammoth.eat", "primeval_elk": "entity.primeval_elk.eat"}
#: Nach der Pause (getAmbientSoundInterval) kommt der Ruf in Java mit jedem Tick wahrscheinlicher: im Mittel nach zwei Sekunden, höchstens vier
AFTER = 4.0


def rounded(value):
    return [round(value[0], 3), round(value[1], 3)] if value[1] - value[0] > 1e-6 else round(value[0], 3)


class Voices:
    def __init__(self, ctx, java, ranges):
        self.ctx, self.java, self.ranges = ctx, java, ranges

    def name(self, sound: str) -> str | None:
        """Kennung in Bedrock; None, wenn es den Klang nicht gibt."""
        plain = sound.split(":", 1)[-1]
        if sound.startswith("minecraft:"):
            return vanillasounds.bedrock(plain)
        if plain not in self.ranges:
            self.ctx.warn(f"Stimme: Klang {plain} gibt es nicht")
            return None
        return "kaw." + plain

    def loud(self, sound: str, volume: float) -> float:
        reach = self.ranges.get(sound.split(":", 1)[-1], 16) if not sound.startswith("minecraft:") else 16
        return round(max(volume, reach / 16), 2) if volume >= 1 else round(volume, 3)

    def call(self, found: str, volume: float, loud: float):
        """Der Ruf, den ein Wesen von selbst hören lässt. Manche Klangdatei ist für mehr Weite gemacht (Eule 64, Rabe 48 Blöcke), aber in Java schickt der Server
        den Ruf nur 16 Blöcke mal Lautstärke weit – sonst riefe hier ein ganzer Wald voller Eulen statt der einen im nächsten Baum. Lauter und weiter klingt der
        Laut, wenn ein Script ihn spielt; darum hat der Ruf dann seine eigene Angabe („….ruf“). Nah bleibt er fast so laut wie dort, erst am Rand verklingt er."""
        near = round(16 * max(volume, 1))
        if not found.startswith("kaw.") or 16 * loud < 1.2 * near:
            return found, loud
        self.ctx.sound_definitions[found + ".ruf"] = {**self.ctx.sound_definitions[found], "min_distance": round(0.6 * near, 1), "max_distance": near}
        return found + ".ruf", round(volume, 3)

    # ------------------------------------------------------------------------------------------ sounds.json
    def entry(self, name: str, value: dict) -> dict:
        chain = value["class"]
        from .javacode import span
        volume = span(self.java.returned(chain, "getSoundVolume") or "1.0")
        pitch = span(self.java.returned(chain, "getVoicePitch") or "")
        volume, pitch = (volume or (1.0, 1.0))[1], pitch or PITCH
        fixed = LEVELS.get(name)
        if fixed:
            volume, pitch = fixed[0] or volume, fixed[1]
        events = {}
        sounds = {k: v for k, v in (value.get("sounds") or {}).items()}
        for event, sound in {**sounds, **{k: v if ":" in v or not v else f"{MOD}:{v}" for k, v in FIXED.get(name, {}).items() if k != "step"}}.items():
            found = self.name(sound) if sound else ""
            if not found:
                events[event] = ""
                continue
            found, loud = self.call(found, volume, self.loud(sound, volume)) if event.startswith("ambient") else (found, self.loud(sound, volume))
            events[event] = {"sound": found, "volume": loud, "pitch": rounded(pitch)}
        step = self.step(name, chain)
        if step is not None:
            events["step"] = step
        return {"volume": 1.0, "pitch": 1.0, "events": events}

    def step(self, name: str, chain):
        if name in STEPS:
            found = STEPS[name]
            if found is None:
                return None
            sound, volume, pitch = found
        else:
            body = self.java.method(chain, "playStepSound")
            if body is None:
                return None
            played = self.java.played(body)
            if not played:
                return "" if not body.strip() else None
            sound, volume, pitch = played[0]
            volume, pitch = (volume or (0.3, 0.3))[1], pitch or (1, 1)
        found = self.name(sound)
        return {"sound": found, "volume": round(volume, 3), "pitch": rounded(pitch)} if found else None

    def women(self, name: str, value: dict) -> str | None:
        """Molang-Bedingung für die Gestalten mit Frauenstimme: In Java ist es je Beruf oder Rang das letzte Gesicht."""
        if name == "wandering_trader":                   # ein Wesen des Spiels ohne eigene Eigenschaft: Sein Bild richtet sich nach dem Namen (merfolk.py), die Stimme auch
            return f"({called()})"
        file = self.ctx.bp / "scripts/data/looks.js"
        if not file.exists():
            return None
        found = re.search(r"export const LOOKS = (\{.*?\});\n", file.read_text(encoding="utf-8"), re.S)
        looks = json.loads(found.group(1)).get(name) if found else None
        if not looks or not all(len(k) == 1 and re.fullmatch(r"(?:\w+/)?\d+", k[0]) for k in looks):
            return None
        # Drei schlichte Gesichter hat auch der Karawanenführer, aber keine Frau darunter: Das weiß nur die Klasse
        if "/" not in looks[0][0] and "boolean isFeminine()" not in java(value["class"][0]):
            return None
        faces = [int(k[0].split("/")[-1]) for k in looks]
        n = max(faces) + 1
        if faces != [i % n for i in range(len(faces))]:
            return None
        # (der Export zählt bei Bürgern und Dorfbewohnern ein Gesicht zu viel: Das vierte ist noch einmal das Bild des dritten, und das ist die Frau)
        pictures = json.loads((self.ctx.rp / f"entity/{name}.entity.json").read_text(encoding="utf-8"))["minecraft:client_entity"]["description"]["textures"]
        picture = [pictures["default" if i == 0 else f"look{i}"] for i in range(len(faces))]
        last = n - 1
        while last and all(picture[g + last] == picture[g + last - 1] for g in range(0, len(faces), n)):
            last -= 1
        return f"math.mod(query.property('{MOD}:look'), {n}) >= {last}"

    def poses(self) -> dict:
        """Die Haltungen aller Wesen: Name -> Haltung -> ihr Bit in der Eigenschaft „poses“ (looks.js)."""
        file = self.ctx.bp / "scripts/data/looks.js"
        found = re.search(r"export const POSES = (\{.*?\});\n", file.read_text(encoding="utf-8"), re.S) if file.exists() else None
        return json.loads(found.group(1)) if found else {}

    def posed(self, name: str, pose: str) -> str:
        """Molang: Nimmt es gerade diese Haltung ein?"""
        return f"math.mod(math.floor(query.property('{MOD}:poses') / {2 ** self.poses()[name][pose]}), 2) == 1"

    def entities(self) -> dict:
        out = {}
        for key, value in self.ctx.entities.items():
            name = key.split(":")[1]
            if "sounds" not in value:
                continue
            own = any((s or "").startswith(MOD) for s in value["sounds"].values())
            if name in VANILLA_IDS and not own:
                continue                                 # klingt wie bei Minecraft, und das Wesen hat dessen Kennung
            entry = self.entry(name, value)
            soldier = any(s and s.endswith(("soldier.hurt", "human_male.hurt")) for s in value["sounds"].values())
            women = self.women(name, value) if soldier and any(v for k, v in entry["events"].items() if k in ("hurt", "death")) else None
            if women:
                other = json.loads(json.dumps(entry).replace("entity.human_male.", "entity.human_female.").replace("entity.soldier.hurt", "entity.human_female.hurt")
                                   .replace("entity.soldier.death", "entity.human_female.death"))
                entry = {**entry, "variants": {"key": f"{women} ? 'woman' : 'man'", "map": {"woman": other, "man": {k: v for k, v in entry.items()}}}}
            if name == "giant_turtle":                   # getroffen im Panzer: der dumpfe Laut des Panzers statt des Schmerzes
                shell = {**entry, "events": {**entry["events"], "hurt": {**entry["events"]["hurt"], "sound": self.name("entity.giant_turtle.hide")}}}
                entry = {**entry, "variants": {"key": f"{self.posed(name, 'hiding')} ? 'shell' : 'open'", "map": {"shell": shell, "open": dict(entry)}}}
            if name == "villager" and women:
                # Ein Dorfbewohner, der zum Vampir geworden ist, faucht und klagt wie einer
                bitten = self.entry(name, {**value, "sounds": {k: v for k, v in self.ctx.entities[f"{MOD}:vampire"]["sounds"].items() if k in value["sounds"]}})
                entry["variants"] = {"key": f"query.property('{MOD}:vampire') == 1 ? 'vampire' : ({entry['variants']['key']})", "map": {**entry["variants"]["map"], "vampire": bitten}}
            if name in EATS:
                entry["events"]["eat"] = {"sound": self.name(EATS[name]), "volume": 1.0, "pitch": [0.9, 1.1]}      # (AbstractHorse.eating: so laut wie jedes Pferd)
            out[VANILLA_IDS.get(name, f"{MOD}:{name}").removeprefix("minecraft:")] = entry
        return out

    def moods(self) -> int:
        """Rufabstand und Stimmung in den Wesen selbst (minecraft:ambient_sound_interval). Trifft keine Bedingung zu, spielt das Spiel `event_name` –
        und ohne eigene Angabe immer noch „ambient“."""
        poses, count = self.poses(), 0
        for file in sorted((self.ctx.bp / "entities").glob("*.json")):
            data = json.loads(file.read_text(encoding="utf-8"))
            parts = data["minecraft:entity"].get("components", {})
            name = data["minecraft:entity"]["description"]["identifier"].split(":")[1]
            boss = "minecraft:mark_variant" in data["minecraft:entity"].get("component_groups", {}).get("kaw:leiste", {})     # (beim Wilden Jäger ist die Gruppe leer)
            interval = (self.ctx.entities.get(f"{MOD}:{name}") or {}).get("ambient_interval") or (80 if boss else 0)
            if "minecraft:ambient_sound_interval" not in parts or not interval:
                continue
            own = poses.get(name, {})
            rules = MOODS.get(name)
            if not rules and boss and not name.endswith("_mage"):
                hidden = f" || math.mod(query.property('{MOD}:off'), 2) == 1" if f"{MOD}:off" in data["minecraft:entity"]["description"].get("properties", {}) else ""
                rules = [(f"query.mark_variant != 1 || query.is_invisible{hidden}", "sleep")]
            elif not rules:
                rules = [(f"!@{p}", "sleep") for p in ("awake", "wake") if p in own][:1]
            missing = [p for condition, _ in rules for p in re.findall(r"@(\w+)", condition) if p not in own]
            if missing:
                self.ctx.warn(f"Stimme: {name} hat keine Haltung {', '.join(missing)}")
                rules = []
            bit = lambda m: f"math.mod(math.floor(query.property('{MOD}:poses') / {2 ** own[m.group(1)]}), 2)"      # noqa: E731
            wanted = {"event_name": "ambient", "value": round(interval / 20, 1), "range": AFTER}
            if rules:
                wanted["event_names"] = [{"condition": re.sub(r"@(\w+)", bit, condition), "event_name": event} for condition, event in rules]
            if parts["minecraft:ambient_sound_interval"] != wanted:
                parts["minecraft:ambient_sound_interval"] = wanted
                self.ctx.rewrite("bp", f"entities/{file.name}", data)
                count += 1
        return count

    # ------------------------------------------------------------------------------------------ voices.js
    def spec(self, name: str, text: str):
        """[Klang, Lautstärke, tief, hoch] zu einer Zeile aus GESTURES."""
        if text.startswith("@"):
            chain = self.ctx.entities[f"{MOD}:{name}"]["class"]
            played = self.java.played(self.java.method(chain, text[1:]) or "")
            if not played:
                self.ctx.warn(f"Geste: {name} hat in {text[1:]} keinen Klang")
                return None
            sound, volume, pitch = played[0]
            volume, pitch = (volume or (1, 1))[1], pitch or PITCH
        else:
            sound, volume, low, high = text.split()
            volume, pitch = float(volume), (float(low), float(high))
        if self.name(sound) is None:
            return None
        return [sound.removeprefix(MOD + ":"), round(volume, 2), round(pitch[0], 2), round(pitch[1], 2)]

    def gestures(self) -> dict:
        out = {}
        for name, table in GESTURES.items():
            found = {gesture: s for gesture, text in table.items() if (s := self.spec(name, text))}
            if found:
                out[name] = found
        return out

    def hits(self) -> dict:
        """Was man hört, wenn ein Wesen im Nahkampf trifft (doHurtTarget)."""
        out = {}
        for key, value in self.ctx.entities.items():
            name = key.split(":")[1]
            if name in NO_HIT or "sounds" not in value:
                continue
            body = self.java.method(value["class"], "doHurtTarget")
            played = self.java.played(body) if body else []
            if played:
                sound, volume, pitch = played[0]
                if self.name(sound):
                    pitch = pitch or (LEVELS[name][1] if name in LEVELS else PITCH)
                    out[name] = [sound.removeprefix(MOD + ":"), round((volume or (1, 1))[1], 2), round(pitch[0], 2), round(pitch[1], 2)]
        return out


def carry(ctx, entities: dict) -> int:
    """Wer groß ist, den hört man weit: In Java trägt eine Stimme 16 Blöcke mal ihre Lautstärke (getSoundVolume), auch wenn die Klangdatei weniger vorsieht."""
    count = 0
    for entry in entities.values():
        for part in (entry, *entry.get("variants", {}).get("map", {}).values()):
            for event in part["events"].values():
                definition = ctx.sound_definitions.get(event["sound"], {}) if isinstance(event, dict) else {}
                if event and event["volume"] > 1 and definition.get("max_distance", 999) < round(16 * event["volume"]):
                    definition["max_distance"] = round(16 * event["volume"])
                    count += 1
    return count


def run(ctx, java, ranges):
    assert split_choice("a ? b : c") == ("a", "b", "c")
    voices = Voices(ctx, java, ranges)
    entities = voices.entities()
    far = carry(ctx, entities)
    hooves = {f"{MOD}:{n}": {"events": {"gallop": {"default": "mob.horse.gallop"}, "heavy.step": {"default": "mob.horse.wood"}, "step": {"default": "mob.horse.soft", "wood": "mob.horse.wood"}},
                             "pitch": [0.9, 1.1], "volume": 0.45} for n in HOOVES}
    for key in hooves:
        if key in entities:
            entities[key]["events"].pop("step", None)
    entities.update(untote.voices())
    ctx.write("rp", "sounds.json", {"entity_sounds": {"entities": entities}, "interactive_sounds": {"entity_sounds": {"entities": hooves}}})
    changed = voices.moods()
    gestures, hits = voices.gestures(), voices.hits()
    line = lambda d: json.dumps(d, separators=(",", ":"))
    ctx.write("bp", "scripts/data/voices.js", "// Erzeugt von tools/kaw/voices.py: je Wesen der Klang zu einer Geste und der eines Treffers im Nahkampf – [Klang, Lautstärke, tiefste, höchste Stimmlage].\n"
              f"export const VOICES = {line(gestures)};\nexport const HITS = {line(hits)};\n")
    ctx.report(f"{len(entities)} Wesen mit Stimme ({changed} Rufabstände angepasst, {far} Stimmen tragen weiter), {len(hits)} Trefferklänge")
