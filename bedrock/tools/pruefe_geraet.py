"""Stille Fehler auf dem Gerät: pruefe_geraet.py ZIEL [--alles]

Kann das Spiel eine Formel nicht ausrechnen (eine Variable, die niemand setzt; eine Eigenschaft, die das Wesen nicht hat) oder fehlt ein Bild, ein
Modell, ein Klang, schreibt es das in sein Inhaltsprotokoll – auf dem Gerät, unter Umständen in jedem Bild und für jedes Wesen. Hier auf dem Server
sieht man davon nichts, gespielt kostet es Zeit. Dieses Programm rechnet nach, was eine Zeile auslösen würde, und meldet jeden Fund als Fehler:

1. Formeln von Wesen und Attachables: jede in der Reihenfolge, in der das Spiel sie rechnet (initialize, pre_animation, animate, Bewegungen,
   Steuerungen, Zeichner). Gelesen werden darf nur, was vorher sicher gesetzt ist, was das Spiel selbst setzt (gelernt aus Mojangs eigenen Dateien)
   oder was mit „?? Wert“ abgesichert ist.
2. Teilchen: Jede Variable setzt das Teilchen selbst (creation_expression mit „variable.x = variable.x ?? Wert;“) – was ein Script mitgibt, ist
   Zugabe.
3. Dateien mit Bewegungen, die das Spiel als Ganzes verwirft, weil es eine Stelle darin nicht lesen kann (tools/formelprobe.py lässt es zusätzlich
   Mojangs Server selbst versuchen).
4. Geschosse, die nicht mit der Spitze voran flögen.
5. Fenster: jedes mit eigenem Kennzeichen, zu jedem eine Seite.
6. Verweise: Knochen, Modelle, Bewegungen, Steuerungen, Zeichner, Stoffe, Bilder, Klänge, Teilchen, Nebel, Bilder der Gegenstände und Blöcke.

Braucht Mojangs „bedrock-samples“ (Umgebungsvariable BEDROCK_SAMPLES)."""
import json
import os
import re
import sys
from collections import Counter, defaultdict
from functools import lru_cache
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import formeln  # noqa: E402

SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples"))
FORMULA = formeln.LOOKS_LIKE
#: Stoffe, die Mojangs Doku beschreibt (material-files), die Mojangs eigene Wesen im Beispielpaket aber nicht nennen
STUFFS = {"entity", "entity_alphablend", "entity_emissive_alpha", "entity_emissive_alpha_one_sided"}
#: Bilder von Minecraft, die in keiner seiner Listen stehen (nur seine Truhe benutzt sie)
PICTURES = {"textures/entity/chest/normal"}
#: Mojangs Listen nennen sie nicht, das Spiel kennt sie aber: eingebaute Modelle für Blöcke
BUILT_IN = {"minecraft:geometry.full_block", "minecraft:geometry.cross", "minecraft:geometry.full_block_v1"}

#: Geschosse, die keine Spitze haben und auch in Java stillhalten; die Kometenlanze fliegt als „sternenlanze“
STILL = {"kingdomsatwar:world_chunk", "kingdomsatwar:comet_lance"}

#: ein Merkmal (trait), das mehrere Zustände auf einmal gibt
TOGETHER = {"minecraft:corner_and_cardinal_direction": {"minecraft:corner", "minecraft:cardinal_direction"},
            "minecraft:cardinal_connections": {f"minecraft:connection_{side}" for side in ("north", "south", "east", "west")}}


def load(file: Path):
    """JSON, auch mit Kommentaren und überzähligen Kommas wie in Mojangs Dateien."""
    text = file.read_text(encoding="utf-8-sig")
    try:
        return json.loads(text)
    except ValueError:
        text = re.sub(r'("(?:\\.|[^"\\])*")|//[^\n]*|/\*.*?\*/', lambda m: m[1] or "", text, flags=re.S)
        return json.loads(re.sub(r",(\s*[}\]])", r"\1", text))


def texts(node, path=()):
    """Alle Texte in einem Baum, mit dem Weg dorthin."""
    if isinstance(node, str):
        yield path, node
    elif isinstance(node, dict):
        for k, v in node.items():
            yield from texts(v, (*path, k))
    elif isinstance(node, list):
        for i, v in enumerate(node):
            yield from texts(v, (*path, i))


def one(entry) -> tuple:
    """„name“ oder {"name": Bedingung} -> (Name, Bedingung)"""
    return (entry, None) if isinstance(entry, str) else next(iter(entry.items()))


class Pack:
    """Was ein Ressourcenpaket anmeldet."""

    def __init__(self, rp: Path):
        self.rp = rp
        self.animations = self.gather("animations", "animations")
        self.controllers = self.gather("animation_controllers", "animation_controllers")
        self.renderers = self.gather("render_controllers", "render_controllers")
        self.geometries = {}
        for file in sorted((rp / "models").rglob("*.json")):
            data = load(file)
            for g in data.get("minecraft:geometry", []):
                self.geometries[g["description"]["identifier"].lower()] = {b["name"].lower(): b for b in g.get("bones", [])}
            for key, g in data.items():          # alte Schreibweise: geometry.kind:geometry.eltern
                if key.startswith("geometry."):
                    name, _, parent = key.lower().partition(":")
                    self.geometries[name] = {**self.geometries.get(parent, {}), **{b["name"].lower(): b for b in g.get("bones", [])}}
        self.particles = {}
        for file in sorted((rp / "particles").rglob("*.json")):
            effect = load(file)["particle_effect"]
            self.particles[effect["description"]["identifier"]] = effect
        self.fogs = {load(f)["minecraft:fog_settings"]["description"]["identifier"] for f in (rp / "fogs").rglob("*.json")}
        self.looks = self.described("entity", "minecraft:client_entity")
        self.worn = self.described("attachables", "minecraft:attachable")
        self.item_pictures = self.table("textures/item_texture.json", "texture_data")
        self.block_pictures = self.table("textures/terrain_texture.json", "texture_data")
        self.sounds = self.table("sounds/sound_definitions.json", "sound_definitions")
        self.music = self.table("sounds/music_definitions.json")
        self.noises = self.table("sounds.json")

    def gather(self, folder: str, key: str) -> dict:
        found = {}
        for file in sorted((self.rp / folder).rglob("*.json")):
            found |= {k.lower(): v for k, v in load(file).get(key, {}).items()}
        return found

    def described(self, folder: str, key: str) -> dict:
        found = {}
        for file in sorted((self.rp / folder).rglob("*.json")):
            d = load(file)[key]["description"]
            found.setdefault(d["identifier"], d)
        return found

    def table(self, path: str, key=None) -> dict:
        file = self.rp / path
        if not file.is_file():
            return {}
        data = load(file)
        return data.get(key, data) if key else data


class Checker:
    def __init__(self, out: Path):
        self.bp, self.rp = out / "bp", out / "rp"
        self.ours, self.theirs = Pack(self.rp), Pack(SAMPLES / "resource_pack")
        self.problems = defaultdict(list)          # Art -> [Text]
        self.each_frame = Counter()
        self.queries, self.functions = self.words()
        self.properties = self.read_properties()
        self.their_paths = {re.sub(r"\.(png|tga)$", "", p).lower() for f in (SAMPLES / "resource_pack").rglob("*.json") for p in re.findall(r"textures/[\w/.\- ]+\w", f.read_text(encoding="utf-8-sig", errors="replace"))}
        self.stuffs = STUFFS | {m for pack in (self.theirs,) for d in (*pack.looks.values(), *pack.worn.values()) for m in d.get("materials", {}).values()}
        self.wearers, self.owned = defaultdict(set), set()

    # ---------------------------------------------------------------- Listen
    @staticmethod
    def words() -> tuple:
        data = load(SAMPLES / "metadata/molang_modules/mojang-molang-queries.json")
        # nur, was es noch gibt und was auch außerhalb des Weltenbaus gilt
        now = lambda e: "version_ranges" not in e or any("last_version" not in r and "default" in r.get("query_sets", ["default"]) for r in e["version_ranges"])  # noqa: E731
        read = lambda key: {e["name"].lower().split(".", 1)[1]: (e.get("min_args", 0), e.get("max_args")) for e in data[key] if now(e)}  # noqa: E731
        queries = read("queries")
        # Hier nennt das Verzeichnis höchstens eine Angabe. Gemeint sind ein Platz und dahinter die Marken: So steht es im Text daneben, und so fragt Mojangs eigener Speer
        queries.update({name: (2, None) for name in ("equipped_item_any_tag", "equipped_item_all_tags")})
        return queries, read("math_functions")

    def read_properties(self) -> dict:
        """Kennung -> Eigenschaften des Wesens (unsere Datei geht vor)."""
        found = {}
        for root in (SAMPLES / "behavior_pack", self.bp):
            for file in (root / "entities").rglob("*.json"):
                d = load(file)["minecraft:entity"]["description"]
                found[d["identifier"]] = set(d.get("properties") or {})
        return found

    def fail(self, kind: str, text: str, frame=False) -> None:
        if text not in self.problems[kind]:
            self.problems[kind].append(text)
            self.each_frame[kind] += frame

    # ---------------------------------------------------------------- Formeln
    def steps(self, where: str, text) -> tuple:
        if not isinstance(text, str) or not text.strip():
            return ()
        try:
            return formeln.trace(text)
        except formeln.Broken as e:
            self.fail("Formel nicht lesbar", f"{where}: {e} in „{text[:90]}“", True)
            return ()

    def words_right(self, where: str, step: formeln.Step) -> None:
        """Gibt es die Abfrage, und stimmt die Zahl der Angaben?"""
        known = self.queries if step.space == "query" else self.functions
        if step.name not in known:
            self.fail("Abfrage gibt es nicht", f"{where}: {step.space}.{step.name}", True)
            return
        low, high = known[step.name]
        if len(step.args) < low or high is not None and len(step.args) > high:
            self.fail("Zahl der Angaben", f"{where}: {step.space}.{step.name} mit {len(step.args)} statt {low}{'' if high == low else f' bis {high}' if high is not None else ' oder mehr'}", True)

    #: So fragt eine Bedingung, ob ein Spieler der Träger ist
    PLAYER = re.compile(r"(?<![!\w.])(c|context)\.is_first_person|owner_identifier\s*==\s*'minecraft:player'")

    def follow(self, where: str, steps, known: set, properties=None, frame=True, context=(), player=False) -> None:
        """Geht eine Formel durch und merkt sich, was sie setzt; `known` wächst dabei. `player`: Der Träger ist sicher ein Spieler."""
        temp, maybe = set(), set()
        for s in steps:
            root = s.name.split(".")[0]
            if s.owner is not None:
                if s.space == "variable" and not player and s.name not in self.asked() and not any(w.name in ("is_first_person", "owner_identifier") for w in s.when):
                    self.fail("Träger wird nicht gefragt, ob er ein Spieler ist", f"{where}: {s.owner}->{s.space}.{s.name}", frame)
            elif s.act == "call":
                self.words_right(where, s)
                if s.space == "query" and s.name in ("property", "has_property") and properties is not None and s.args and s.args[0]:
                    guarded = any(w.name == "has_property" and w.args[:1] == s.args[:1] for w in s.when) or s.name == "has_property"
                    if s.args[0] not in properties and not guarded:
                        self.fail("Eigenschaft fehlt", f"{where}: {s.args[0]}", frame)
            elif s.act == "write":
                own = temp if s.space == "temp" else known
                if s.sure or root in own:
                    own.add(root)
                    maybe.discard(root)
                else:
                    maybe.add(root)          # nur in einem Zweig: danach steht es vielleicht nicht da
            elif s.space == "temp" and root not in temp | maybe and not s.safe:
                self.fail("temp ohne Setzen", f"{where}: temp.{s.name}", frame)
            elif s.space == "variable" and root in maybe and not s.safe and s.sure:
                self.fail("Variable vielleicht nie gesetzt", f"{where}: variable.{s.name}", frame)
            elif s.space == "variable" and root not in known | maybe and not s.safe:
                self.fail("Variable setzt niemand", f"{where}: variable.{s.name}", frame)
            elif s.space == "context" and root not in context and not s.safe:
                self.fail("Kontext gibt es hier nicht", f"{where}: context.{s.name}", frame)

    # ---------------------------------------------------------------- Wesen und Attachables
    def picked(self, d: dict, packs) -> tuple:
        """Was ein Wesen an Bewegungen und Steuerungen wirklich benutzt: [(kurzer Name, Kennung, Bedingung)], dazu Fehlendes."""
        names = d.get("animations", {})
        controllers = [one(e) if isinstance(e, dict) else (e, None) for e in d.get("animation_controllers", [])]
        found, open_, seen = [], [], set()
        for entry in d.get("scripts", {}).get("animate", []):
            short, when = one(entry)
            open_.append((short, names.get(short), when))
        open_ += [(short, long or short, None) for short, long in controllers]
        while open_:
            short, long, when = open_.pop(0)
            found.append((short, long, when))
            if long is None or long.lower() in seen:
                continue
            seen.add(long.lower())
            data = next((p.controllers[long.lower()] for p in packs if long.lower() in p.controllers), None)
            for state in (data or {}).get("states", {}).values():
                for entry in state.get("animations", []):
                    inner, _ = one(entry)
                    open_.append((inner, names.get(inner), None))
        return found

    def scope(self, name: str, d: dict, packs, known: set, properties, context) -> None:
        """Alle Formeln eines Wesens in der Reihenfolge des Spiels."""
        scripts = d.get("scripts", {})
        together = lambda value: value if isinstance(value, str) else "".join(value or [])  # noqa: E731
        walk = lambda where, text, own, frame=True, player=False: self.follow(  # noqa: E731
            f"{name} {where}", self.steps(f"{name} {where}", text), own, properties=properties, frame=frame, context=context, player=player)
        walk("initialize", together(scripts.get("initialize")), known, False)
        walk("pre_animation", together(scripts.get("pre_animation")), known)
        walk("parent_setup", together(scripts.get("parent_setup")), set(known))
        for key in ("scale", "scalex", "scaley", "scalez", "scaleX", "scaleY", "scaleZ", "should_update_bones_and_effects_offscreen", "should_update_effects_offscreen"):
            if key in scripts:
                walk(key, str(scripts[key]), known)
        for short, long, when in self.picked(d, packs):
            if when is not None:
                walk(f"animate {short}", str(when), set(known))
            if long is None:
                self.fail("Bewegung nicht angemeldet", f"{name}: {short}", True)
                continue
            move = next((p.animations[long.lower()] for p in packs if long.lower() in p.animations), None)
            rule = next((p.controllers[long.lower()] for p in packs if long.lower() in p.controllers), None)
            if move is None and rule is None:
                self.fail("Bewegung fehlt", f"{name}: {long}", True)
            elif move is not None:
                own, player = set(known), bool(self.PLAYER.search(str(when or "")))
                for path, text in texts({k: v for k, v in move.items() if k not in ("bones", "sound_effects", "particle_effects", "timeline")}):
                    if FORMULA.search(text):
                        walk(f"{long} {path[0]}", text, own, player=player)
                for bone, channels in move.get("bones", {}).items():
                    for path, text in texts(channels):
                        if path[-1] not in ("lerp_mode",):
                            walk(f"{long} {bone}", text, own, player=player)
                self.effects(name, d, long, move)
            else:
                for state, values in rule.get("states", {}).items():
                    own = set(known) | {v.lower() for v in values.get("variables", {})}
                    for path, text in texts(values):
                        if path[0] in ("animations", "transitions", "variables", "on_entry", "on_exit", "blend_transition") and FORMULA.search(text) and not text.startswith("/"):
                            walk(f"{long} {state}", text, own)
                self.effects(name, d, long, rule)
        for entry in d.get("render_controllers", []):
            key, when = one(entry)
            if when is not None:
                walk(f"Zeichner {key}", str(when), set(known))
            data = next((p.renderers[key.lower()] for p in packs if key.lower() in p.renderers), None)
            if data is None:
                self.fail("Zeichner fehlt", f"{name}: {key}", True)
                continue
            self.renderer(name, d, key, data, lambda text: walk(key, text, set(known)))

    def renderer(self, name: str, d: dict, key: str, data: dict, walk) -> None:
        arrays = {}
        for box in data.get("arrays", {}).values():
            arrays |= {k.lower(): v for k, v in box.items()}
        for path, text in texts(data):
            if path[0] == "arrays":
                continue
            if path[0] in ("geometry", "materials", "textures", "part_visibility", "color", "overlay_color", "is_hurt_color", "on_fire_color", "uv_anim", "ignore_lighting", "light_color_multiplier"):
                walk(text)
        whole = json.dumps(data)
        for word in set(re.findall(r"(?i)\barray\.(\w+)", whole)):
            if f"array.{word.lower()}" not in arrays:
                self.fail("Liste fehlt", f"{name}: {key} Array.{word}", True)
        for kind, box in (("texture", "textures"), ("geometry", "geometry"), ("material", "materials")):
            have = {k.lower() for k in d.get(box, {})}
            for word in set(re.findall(rf"(?i)\b{kind}\.(\w+)", whole)):
                if word.lower() not in have:
                    self.fail("Zeichner nennt Unbekanntes", f"{name}: {key} {kind}.{word}", True)

    def effects(self, name: str, d: dict, where: str, node: dict) -> None:
        """Teilchen und Klänge, die eine Bewegung oder Steuerung auslöst."""
        for path, text in texts(node):
            if path[-1] != "effect":
                continue
            kind = "particle_effects" if "particle_effects" in path else "sound_effects"
            if text not in d.get(kind, {}):
                self.fail("Wirkung nicht angemeldet", f"{name}: {where} {kind[:-8]} {text}")

    def references(self, name: str, d: dict, packs) -> None:
        for short, path in d.get("textures", {}).items():
            if not self.picture(path):
                self.fail("Bild fehlt", f"{name}: {path}")
        shapes = {}
        for g in d.get("geometry", {}).values():
            data = next((p.geometries[g.lower()] for p in packs if g.lower() in p.geometries), None)
            if data is None:
                self.fail("Modell fehlt", f"{name}: {g}")
            shapes |= data or {}
        for m in d.get("materials", {}).values():
            if m not in self.stuffs:
                self.fail("Stoff kennt Mojang nicht", f"{name}: {m}")
        for effect in d.get("particle_effects", {}).values():
            if not any(effect in p.particles for p in packs):
                self.fail("Teilchen fehlt", f"{name}: {effect}")
        for sound in d.get("sound_effects", {}).values():
            if not any(sound in p.sounds for p in packs):
                self.fail("Klang fehlt", f"{name}: {sound}")
        egg = d.get("spawn_egg", {}).get("texture")
        if egg and egg not in self.ours.item_pictures and egg not in self.theirs.item_pictures:
            self.fail("Bild fehlt", f"{name}: Ei {egg}")
        for long in set(d.get("animations", {}).values()):          # welche Knochen jemand hat, der diese Bewegung benutzt; gemeinsame spielen Scripts auch auf Spielern
            own = not name.startswith("@") and long.count(".") > 2 and long.split(".")[2] == name.split(":")[-1]
            self.wearers[long.lower()] |= set(shapes) or {"*"}
            if own:
                self.owned.add(long.lower())

    def holders(self, name: str, d: dict, packs) -> None:
        """Wer etwas in die Hand nehmen kann, braucht die Knochen, an die Attachables sich hängen (ein Wesen von Minecraft die, die es dort hat)."""
        need, vanilla = {"rightitem", "leftitem"}, self.theirs.looks.get(name)
        if vanilla:
            need &= set().union(*(self.theirs.geometries.get(g.lower(), {}) for g in vanilla.get("geometry", {}).values()))
        have = set().union(*(next((p.geometries[g.lower()] for p in packs if g.lower() in p.geometries), {}) for g in d.get("geometry", {}).values()))
        if need - have:
            self.fail("Hand fehlt", f"{name}: {', '.join(sorted(need - have))}")
        shown = {k.lower().removeprefix("variable.").removeprefix("v.") for k in d.get("scripts", {}).get("variables", {})}
        for asked in sorted(self.asked() - shown):          # Speer und Dreizack von Minecraft lesen das von jedem, der sie hält
            self.fail("Träger verrät nicht", f"{name}: variable.{asked}", True)

    @lru_cache(maxsize=None)
    def asked(self) -> set:
        """Was Mojangs Attachables von außen gesehen bei ihrem Träger lesen („fp_“ gibt es nur mit eigenen Augen, also nur beim Spieler)."""
        found = set()
        for node in (*self.theirs.animations.values(), *self.theirs.controllers.values()):
            for text in formeln.formulas(node):
                if "owning_entity" in text:
                    found |= {s.name for s in formeln.trace(text) if s.owner == "context.owning_entity" and s.space == "variable" and not s.name.startswith("fp_")}
        return found

    def picture(self, path: str) -> bool:
        plain = re.sub(r"\.(png|tga)$", "", path)
        # (die Geschirre der Wolkenqualle nennt keine Liste Mojangs, die Bilder liegen aber in seinem Paket)
        return any((home / (plain + end)).is_file() for home in (self.rp, SAMPLES / "resource_pack") for end in (".png", ".tga", ".texture_set.json")) or plain.lower() in self.their_paths or plain in PICTURES

    def by_the_game(self, d: dict, context) -> set:
        """Variablen, die Mojangs eigene Datei liest, ohne sie zu setzen: Die setzt das Spiel."""
        quiet = Checker.__new__(Checker)
        quiet.problems, quiet.each_frame, quiet.queries, quiet.functions, quiet.theirs = defaultdict(list), Counter(), self.queries, self.functions, self.theirs
        quiet.scope("", d, (self.theirs,), set(), None, context)
        return {line.rsplit("variable.", 1)[1].split(".")[0] for line in quiet.problems["Variable setzt niemand"]}

    def check_noises(self) -> None:
        """Klänge an Gegenständen: Ab Format 1.26.50 gelten nur Namen aus sound_definitions.json. Die Ereignisse aus sounds.json (item.iron_spear.use) blieben stumm."""
        known = {*self.ours.sounds, *self.theirs.sounds}
        for file in sorted((self.bp / "items").rglob("*.json")):
            parts = load(file)["minecraft:item"]["components"]
            named = [*parts.get("minecraft:swing_sounds", {}).values(), *(parts.get(c, {}).get(k) for c, k in (("minecraft:use_modifiers", "start_sound"), ("minecraft:record", "sound_event")))]
            for name in named:
                if name and name not in known:
                    self.fail("Klang gibt es nicht", f"{file.stem}: {name}")

    def check_moves(self) -> None:
        """Bewegungen, an denen das Spiel scheitert: Es verwirft dann die ganze Datei. So lagen in 1.0.3 alle Gegenstände falsch in der Hand."""
        for name, move in self.ours.animations.items():
            if move.get("bones") == {}:
                self.fail("Datei wird verworfen", f"{name}: leere Liste von Knochen")
            for bone, channels in move.get("bones", {}).items():
                for channel, values in channels.items():
                    if channel == "lerp_mode" or not isinstance(values, dict):
                        continue
                    for time, value in values.items():
                        if any(not isinstance(v, list) for v in ([v for k, v in value.items() if k in ("pre", "post")] if isinstance(value, dict) else [value])):
                            self.fail("Datei wird verworfen", f"{name}: {bone}.{channel} bei {time} braucht drei Werte in einer Reihe")
            for formula in formeln.formulas(move):
                self.steps(name, formula)

    def check_looks(self) -> None:
        packs = (self.ours, self.theirs)
        inside = {"is_first_person", "item_slot", "owning_entity", "player_offhand_arm_height"}
        worn = {"is_enchanted"}.union(*(self.by_the_game(d, inside) for d in self.theirs.worn.values()))
        for name, d in self.ours.looks.items():
            vanilla = self.theirs.looks.get(name)
            known = {"attack_time"} | (self.by_the_game(vanilla, inside) if vanilla else set())
            self.scope(name, d, packs, known, self.properties.get(name, set()), ())
            self.references(name, d, packs)
            if d.get("enable_attachables"):
                self.holders(name, d, packs)
        for name, d in self.ours.worn.items():
            self.scope(f"@{name}", d, packs, set(worn), set(), inside)
            self.references(f"@{name}", d, packs)
        for long, have in self.wearers.items():
            for bone in self.ours.animations.get(long, {}).get("bones", {}):
                if long in self.owned and "*" not in have and bone.lower() not in have:
                    self.fail("Bewegung an fehlendem Knochen", f"{long} {bone}")

    # ---------------------------------------------------------------- Teilchen
    def check_particles(self) -> None:
        for name, effect in self.ours.particles.items():
            parts, d = effect.get("components", {}), effect["description"]
            look = d.get("basic_render_parameters", {})
            if not self.picture(look.get("texture", "textures/particle/particles")):
                self.fail("Bild fehlt", f"Teilchen {name}: {look['texture']}")
            for root, bits in formeln.particle_needs(effect).items():
                self.fail("Variable setzt niemand", f"Teilchen {name}: variable.{root}{' (' + ', '.join(sorted(bits)) + ')' if bits else ''}", True)
            for text in formeln.formulas(parts):
                for s in self.steps(name, text):
                    if s.act == "call":
                        self.words_right(f"Teilchen {name}", s)
            for path, text in texts(effect.get("events", {})):
                if path[-1] == "effect" and not any(text in p.particles for p in (self.ours, self.theirs)):
                    self.fail("Teilchen fehlt", f"Teilchen {name}: {text}")

    # ---------------------------------------------------------------- Gegenstände und Blöcke
    def item_picture(self, key: str) -> bool:
        return key in self.ours.item_pictures or key in self.theirs.item_pictures

    def block_picture(self, key: str) -> bool:
        return key in self.ours.block_pictures or key in self.theirs.block_pictures

    def shape(self, name: str) -> dict | None:
        return next((p.geometries[name.lower()] for p in (self.ours, self.theirs) if name.lower() in p.geometries), {} if name in BUILT_IN else None)

    def check_blocks(self) -> None:
        for file in sorted((self.bp / "blocks").rglob("*.json")):
            block = load(file)["minecraft:block"]
            d = block["description"]
            name, states = d["identifier"], set(d.get("states", {}))
            for trait in d.get("traits", {}).values():
                for state in trait.get("enabled_states", []):
                    state = state if ":" in state else f"minecraft:{state}"
                    states |= TOGETHER.get(state, {state})
            sets = [(name, block.get("components", {}))]
            for p in block.get("permutations", []):
                self.block_formula(f"{name} Bedingung", p.get("condition", ""), states)
                sets.append((name, p.get("components", {})))
            for where, parts in sets:
                shape = parts.get("minecraft:geometry")
                if shape:
                    identifier = shape if isinstance(shape, str) else shape["identifier"]
                    bones = self.shape(identifier)
                    if bones is None:
                        self.fail("Modell fehlt", f"Block {where}: {identifier}")
                    for bone, when in (shape.get("bone_visibility", {}) if isinstance(shape, dict) else {}).items():
                        if bones is not None and bone.lower() not in bones:
                            self.fail("Knochen fehlt", f"Block {where}: {identifier} {bone}")
                        self.block_formula(f"{where} Knochen {bone}", when, states)
                for box in ("minecraft:material_instances", "minecraft:destruction_particles"):
                    value = parts.get(box, {})
                    for path, text in texts(value):
                        if path[-1] == "texture" and not self.block_picture(text):
                            self.fail("Bild fehlt", f"Block {where}: {text}")

    def block_formula(self, where: str, text, states: set) -> None:
        if not isinstance(text, str):
            return
        steps = self.steps(where, text)
        self.follow(where, steps, set(), frame=False)
        for s in steps:
            if s.name in ("block_state", "has_block_state") and s.args and s.args[0] and s.args[0] not in states:
                self.fail("Zustand fehlt", f"Block {where}: {s.args[0]}")

    def check_items(self) -> None:
        for file in sorted((self.bp / "items").rglob("*.json")):
            item = load(file)["minecraft:item"]
            name = item["description"]["identifier"]
            icon = item.get("components", {}).get("minecraft:icon")
            for key in [icon] if isinstance(icon, str) else (icon or {}).get("textures", {}).values():
                if not self.item_picture(key):
                    self.fail("Bild fehlt", f"Gegenstand {name}: {key}")

    def check_tables(self) -> None:
        """item_texture, terrain_texture, bewegte Bilder, blocks.json, sounds.json, Oberfläche, Nebel, Biome."""
        for table, label in ((self.ours.item_pictures, "item_texture"), (self.ours.block_pictures, "terrain_texture")):
            for key, entry in table.items():
                for path, text in texts(entry):
                    if text.startswith("textures/") and not self.picture(text):
                        self.fail("Bild fehlt", f"{label} {key}: {text}")
        file = self.rp / "textures/flipbook_textures.json"
        for entry in load(file) if file.is_file() else []:
            if not self.picture(entry["flipbook_texture"]):
                self.fail("Bild fehlt", f"bewegtes Bild: {entry['flipbook_texture']}")
            if not self.block_picture(entry["atlas_tile"]):
                self.fail("Bild fehlt", f"bewegtes Bild ohne Platz in terrain_texture: {entry['atlas_tile']}")
        file = self.rp / "textures/textures_list.json"
        for path in load(file) if file.is_file() else []:
            if not self.picture(path):
                self.fail("Bild fehlt", f"textures_list: {path}")
        stock = {**self.theirs.noises.get("block_sounds", {}), **self.ours.noises.get("block_sounds", {})}
        file = self.rp / "blocks.json"
        for name, entry in (load(file) if file.is_file() else {}).items():
            if not isinstance(entry, dict):
                continue
            for path, text in texts(entry.get("textures", {})):
                if not self.block_picture(text):
                    self.fail("Bild fehlt", f"blocks.json {name}: {text}")
            if "sound" in entry and entry["sound"] not in stock:
                self.fail("Klang fehlt", f"blocks.json {name}: {entry['sound']}")
        for path, text in texts(self.ours.noises):
            if (path[-1] == "sound" or path[-2:-1] == ("events",)) and text and text not in self.ours.sounds and text not in self.theirs.sounds:
                self.fail("Klang fehlt", f"sounds.json {'/'.join(map(str, path[:-1]))}: {text}")
        for file in sorted((self.rp / "ui").rglob("*.json")):
            for path, text in texts(load(file)):
                begun = str(path[-1]).startswith("$") and any((self.rp / text).parent.glob(Path(text + "x").name[:-1] + "*"))          # der Anfang eines Namens, den Rest setzt die Oberfläche dazu
                if text.startswith("textures/") and "$" not in text and "#" not in text and not begun and not self.picture(text):
                    self.fail("Bild fehlt", f"{file.name} {'/'.join(map(str, path[-3:]))}: {text}")
        for file in sorted((self.rp / "biomes").rglob("*.json")):
            for path, text in texts(load(file)):
                if path[-1] == "fog_identifier" and text not in self.ours.fogs | self.theirs.fogs:
                    self.fail("Nebel fehlt", f"{file.name}: {text}")
                if "ambient_sounds" in str(path) and path[-1] in ("addition", "loop", "mood", "sound", "asset") and text not in self.ours.sounds and text not in self.theirs.sounds:
                    self.fail("Klang fehlt", f"{file.name}: {text}")
                if path[-1] == "music_definition" and text and text not in self.ours.music and text not in self.theirs.music:      # (leer: keine Musik)
                    self.fail("Klang fehlt", f"{file.name}: {text}")
            air = (load(file).get("minecraft:client_biome") or {}).get("components", {}).get("minecraft:precipitation") or {}
            if len(air) > 1:
                self.fail("Zu viel in der Luft", f"{file.name}: {', '.join(air)} (ein Biom verträgt nur eine Art)")
        for name, entry in self.ours.music.items():
            event = entry.get("event_name") if isinstance(entry, dict) else None
            if event and event not in self.ours.sounds and event not in self.theirs.sounds:
                self.fail("Klang fehlt", f"music_definitions {name}: {event}")

    # ---------------------------------------------------------------- Oberfläche, Verdeckung, Scripts
    def check_screens(self) -> None:
        """Jede Vorlage („name@raum.vorlage“) muss es geben."""
        known = defaultdict(set)
        files = [(own, f) for own, root in ((False, SAMPLES / "resource_pack"), (True, self.rp)) for f in sorted((root / "ui").rglob("*.json")) if not f.name.startswith("_")]
        screens = [(own, f, load(f)) for own, f in files]
        for _, _, data in screens:
            known[data.get("namespace")] |= {k.split("@")[0] for k in data if k != "namespace"}
        def look(file, space, node):  # noqa: E306
            if isinstance(node, dict):
                for key, value in node.items():
                    ref = key.partition("@")[2]
                    if ref and "$" not in ref:
                        room, _, name = ref.rpartition(".")
                        if name not in known[room or space]:
                            self.fail("Vorlage fehlt", f"{file.name}: {key}")
                    look(file, space, value)
            elif isinstance(node, list):
                for value in node:
                    look(file, space, value)
        for own, file, data in screens:
            if own:
                look(file, data.get("namespace") or file.stem.removesuffix("_screen"), data)

    def check_pages(self) -> None:
        """Jedes gezeichnete Fenster hat sein eigenes Kennzeichen, und zu jedem gibt es in jeder Größe genau eine Seite. Teilten sich zwei eines, ginge bei dem einen das
        Fenster des anderen auf; fehlte die Seite, sähe man Mojangs grauen Kasten mit den Zeichen im Titel."""
        script, file = self.bp / "scripts/data/windows.js", self.rp / "ui/kaw_fenster.json"
        if not script.is_file() or not file.is_file():
            return
        text = script.read_text(encoding="utf-8")
        table = lambda name: json.loads(found[1]) if (found := re.search(rf"\b{name} = (\{{.*?\}})", text)) else {}          # noqa: E731
        veil, sizes, marks = re.search(r'\bVEIL = "(.*?)"', text)[1], table("SIZE"), table("PAGES")
        spreader = next(c["verteiler"] for c in load(file)["fenster"]["controls"] if "verteiler" in c)
        book, roles, owners, users = spreader["property_bag"], spreader["factory"]["control_ids"], defaultdict(list), defaultdict(list)
        for name, mark in [*marks.items(), *((f"{dark} auf Pergament", mark) for dark, mark in table("PAPER").items())]:
            owners[mark].append(name)
            for size, sign in sizes.items():
                key = f"#{veil}{sign}{mark}"
                if not (key in book or any(k.startswith(key) for k in book)) and (name != "size" or size == "normal"):
                    self.fail("Seite fehlt", f"{name} ({mark}) in Größe {size}")
        for key, (role, *_) in book.items():
            users[roles.get(role)].append(key[1:])
        for what, found in (("Kennzeichen doppelt vergeben", owners), ("Zwei Kennzeichen, eine Seite", users)):
            for one, several in found.items():
                if len(several) > 1 or one is None:
                    self.fail(what, f"{one}: {', '.join(several)}")

    def check_culling(self) -> None:
        """Verdeckte Flächen: Jede Regel nennt Knochen, Quader und Seite eines Modells, das der Block wirklich zeigt."""
        rules, users = {}, defaultdict(set)
        for file in (self.rp / "block_culling").rglob("*.json"):
            data = load(file)["minecraft:block_culling_rules"]
            rules[data["description"]["identifier"]] = data["rules"]
        for file in sorted((self.bp / "blocks").rglob("*.json")):
            block = load(file)["minecraft:block"]
            for parts in [block.get("components", {}), *(p.get("components", {}) for p in block.get("permutations", []))]:
                shape = parts.get("minecraft:geometry")
                if isinstance(shape, dict) and "culling" in shape:
                    users[shape["culling"]].add(shape["identifier"])
        for name, shapes in users.items():
            if name not in rules and not name.startswith("minecraft:"):
                self.fail("Verdeckung fehlt", name)
            for shape in shapes - BUILT_IN:          # deren Quader stehen nirgends
                bones = self.shape(shape) or {}
                for rule in rules.get(name, []):
                    part = rule["geometry_part"]
                    cubes = bones.get(part["bone"].lower(), {}).get("cubes", [])
                    if part.get("cube", 0) >= len(cubes):
                        self.fail("Verdeckung zeigt ins Leere", f"{name}: {shape} {part['bone']} Quader {part.get('cube')}")

    def check_scripts(self) -> None:
        """Bewegungen, die ein Script spielt, und die Bedingungen, wann sie enden."""
        for file in sorted((self.bp / "scripts").rglob("*.js")):
            where = file.relative_to(self.bp / "scripts").as_posix()
            if where.startswith(("tests/", "schau/", "data/")):
                continue
            text = re.sub(r"(?m)^\s*(//|\*|/\*).*$", "", file.read_text(encoding="utf-8"))
            for quote, name in re.findall(r"([\"'`])(animation\.kaw\.[\w.]*)", text):
                whole = f"{quote}{name}{quote}" in text
                if not (name in self.ours.animations if whole else any(a.startswith(name) for a in self.ours.animations)):
                    self.fail("Bewegung fehlt", f"{where}: {name}")
            for quote, stop in re.findall(r"stopExpression: ([\"'])(.*?)\1", text):
                self.follow(f"{where} stopExpression", self.steps(where, stop), set())

    def check_played(self) -> None:
        """Bewegungen, die niemand anmeldet, spielt ein Script (`animation.kaw.<wesen>.<bewegung>` auf diesem Wesen, der Rest auf Spielern und Leuten):
        Sie dürfen nur voraussetzen, was es dort gibt."""
        for name, move in self.ours.animations.items():
            if name in self.wearers:
                continue
            owner = f"kingdomsatwar:{name.split('.')[2]}"
            known = {"attack_time"} | ({"is_first_person"} if name.startswith("animation.kaw.arms.") else set())          # die laufen nur auf Spielern (gear/arms.js)
            for formula in formeln.formulas(move):
                self.follow(name, self.steps(name, formula), set(known), properties=self.properties.get(owner, set()))

    def check_held(self) -> None:
        """Attachables für Gegenstände, die es nicht gibt, und Klänge, die Gegenstände nennen."""
        ids = set()
        sounds = {*self.ours.sounds, *self.theirs.sounds}
        for file in (self.bp / "items").rglob("*.json"):
            item = load(file)["minecraft:item"]
            ids.add(item["description"]["identifier"])
            for path, text in texts(item.get("components", {})):
                # Seit Format 1.26.50 stehen hier Klänge aus sound_definitions.json. Ein Ereignis aus sounds.json (item.iron_spear.use) bliebe stumm
                if "sound" in str(path[-1]) or "minecraft:swing_sounds" in path:
                    if text not in sounds:
                        self.fail("Klang fehlt", f"Gegenstand {item['description']['identifier']}: {text}")
        for name in self.ours.worn:
            if name.startswith("kingdomsatwar:") and name.removesuffix(".player") not in ids:
                self.fail("Attachable ohne Gegenstand", name)

    def check_shots(self) -> None:
        """Ein eigenes Geschoss dreht das Spiel schon mit der Gier seines Leibs, den Pfeil von Minecraft nicht (eine eigene Klasse): Was mit dessen Formel zielt oder zur
        Kamera schaut, flöge schräg, außer nach Norden und Süden (tools/kaw/shots.py: AIM, FACE). Und ohne jede Bewegung zeigte es immer in dieselbe Richtung."""
        for file in (self.bp / "entities").rglob("*.json"):
            entity = load(file)["minecraft:entity"]
            name = entity["description"]["identifier"]
            if "minecraft:projectile" not in entity.get("components", {}) or "runtime_identifier" in entity["description"] or name not in self.ours.looks:
                continue
            moves = self.ours.looks[name].get("animations", {})
            if not moves and name not in STILL:
                self.fail("Geschoss ohne Richtung", name)
            for key, long in moves.items():
                for _, text in texts(self.ours.animations.get(long.lower(), {})):
                    if "query.target_y_rotation" in text or "query.camera_rotation(1)" in text and "query.body_y_rotation" not in text:
                        self.fail("Geschoss fliegt schräg", f"{name} {key}: {text}")

    def run(self) -> dict:
        self.check_shots()
        self.check_moves()
        self.check_noises()
        self.check_looks()
        self.check_particles()
        self.check_blocks()
        self.check_items()
        self.check_tables()
        self.check_screens()
        self.check_pages()
        self.check_culling()
        self.check_scripts()
        self.check_played()
        self.check_held()
        return self.problems


def main() -> int:
    checker = Checker(Path(sys.argv[1]))
    problems = checker.run()
    full = "--alles" in sys.argv
    for kind, lines in sorted(problems.items(), key=lambda e: -len(e[1])):
        print(f"{kind}: {len(lines)}" + (f", davon {checker.each_frame[kind]} in jedem Bild" if checker.each_frame[kind] else ""))
        for line in lines if full else lines[:6]:
            print(f"    {line}")
    total = sum(map(len, problems.values()))
    print(f"{total} stille Fehler auf dem Gerät" if total else "keine stillen Fehler auf dem Gerät")
    return 1 if total else 0


if __name__ == "__main__":
    raise SystemExit(main())
