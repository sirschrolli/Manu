"""Gibt es jeden Klang und jedes Teilchen, das ein Script oder eine JSON-Datei beim Namen nennt – die eigenen und die des Spiels?

Zu einem falschen Namen schweigt das Spiel: kein Klang, kein Teilchen, keine Zeile im Protokoll. Darum sucht `check.py` hiermit alle Stellen ab (`faults`), und in
den Proben meldet tests/lib/names.js jeden falschen Namen, der wirklich gespielt wird (`names_module` schreibt ihm die Listen).
Die Namen des Spiels stehen in Mojangs „bedrock-samples“ (BEDROCK_SAMPLES), nur zum Nachsehen; ohne sie werden nur die eigenen geprüft."""
import json
import os
import re
from functools import lru_cache
from pathlib import Path

SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples"))
MOD = "kingdomsatwar"


def loose(path):
    """JSON mit Kommentaren und überzähligen Kommas, wie es in Mojangs Mustern vorkommt."""
    text = Path(path).read_text(encoding="utf-8-sig")
    out, i, inside = [], 0, False
    while i < len(text):
        c = text[i]
        if inside:
            out.append(c)
            if c == "\\":
                out.append(text[i + 1])
                i += 1
            elif c == '"':
                inside = False
        elif c == '"':
            inside = True
            out.append(c)
        elif text.startswith("//", i):
            i = text.find("\n", i)
            if i < 0:
                break
            continue
        elif text.startswith("/*", i):
            i = text.index("*/", i) + 2
            continue
        else:
            out.append(c)
        i += 1
    return json.loads(re.sub(r",(\s*[}\]])", r"\1", "".join(out)))


def names_in(node):
    """Alle Klangnamen in einem Zweig von sounds.json."""
    if isinstance(node, str):
        yield node
    elif isinstance(node, list):
        for value in node:
            yield from names_in(value)
    elif isinstance(node, dict):
        for key, value in node.items():
            if key not in ("volume", "pitch"):
                yield from names_in(value)


def exported(file, name):
    """Liest eine erzeugte Tabelle `export const NAME = {…};` aus einem Script."""
    m = re.search(rf"export const {name} = (.*?);\n", file.read_text(encoding="utf-8"), re.S) if file.is_file() else None
    return json.loads(m.group(1)) if m else None


@lru_cache(maxsize=1)
def game():
    """Was das Spiel mitbringt: Klänge, Klang-Ereignisse, Klangarten der Blöcke, Teilchen, Musik, Texte."""
    pack = SAMPLES / "resource_pack"
    if not pack.is_dir():
        return None
    table, events = loose(pack / "sounds.json"), set()

    def collect(node):
        for key, value in node.items() if isinstance(node, dict) else ():
            if key == "events" and isinstance(value, dict):
                events.update(value)
            collect(value)
    collect(table)
    texts = {line.split("=", 1)[0] for line in (pack / "texts/en_US.lang").read_text(encoding="utf-8-sig").splitlines() if "=" in line}
    return {
        "sounds": set(loose(pack / "sounds/sound_definitions.json")["sound_definitions"]), "events": events, "blocks": set(table.get("block_sounds", {})),
        "particles": identifiers(pack / "particles"), "music": set(loose(pack / "sounds/music_definitions.json")), "texts": texts | {t.split(".", 1)[-1] for t in texts},
    }


def identifiers(folder):
    return {n for f in folder.rglob("*.json") for n in re.findall(r'"identifier"\s*:\s*"([^"]+)"', f.read_text(encoding="utf-8-sig"))} if folder.is_dir() else set()


class Names:
    """Alle Namen, die in diesem Paket gelten."""

    def __init__(self, bp, rp):
        g = game() or {}
        self.blind = not g
        file, music, texts, voices = rp / "sounds/sound_definitions.json", rp / "sounds/music_definitions.json", rp / "texts/de_DE.lang", rp / "sounds.json"
        self.own = set(json.loads(file.read_text(encoding="utf-8"))["sound_definitions"]) if file.is_file() else set()
        self.game = g.get("sounds", set())
        self.known = self.own | self.game
        self.voices = json.loads(voices.read_text(encoding="utf-8")) if voices.is_file() else {}
        self.events, self.blocks = g.get("events", set()), g.get("blocks", set()) | set(self.voices.get("block_sounds", {}))
        self.motes, self.game_motes = identifiers(rp / "particles"), g.get("particles", set())
        self.tunes = json.loads(music.read_text(encoding="utf-8")) if music.is_file() else {}
        self.music = g.get("music", set()) | set(self.tunes)
        self.texts = g.get("texts", set()) | ({line.split("=", 1)[0] for line in texts.read_text(encoding="utf-8").splitlines() if "=" in line} if texts.is_file() else set())
        # Namen der Java-Fassung, wie core/sounds.js und core/fx.js sie übersetzen
        table, dust = bp / "scripts/data/sounds.js", bp / "scripts/data/particles.js"
        self.java_own = {f"{head}.{word}" for head, text in (exported(table, "OWN") or {}).items() for word in text.split()[::2]}
        self.java, self.constants = exported(table, "VANILLA") or {}, dict(exported(table, "CONSTANTS") or {})
        for name in [*self.java_own, *self.java]:
            parts = name.split(".")
            self.constants.setdefault("_".join(parts), name)
            self.constants.setdefault("_".join(parts[1:]), name)
        self.java_motes = exported(dust, "PARTICLES") or {}
        self.ready = bool(self.own and self.java and self.java_motes)          # (nur einzelne Themen gebaut: dann fehlen die Tabellen)
        self.heads = {n.split(".")[0] for n in self.game}

    def sound(self, name):
        """Lässt sich dieser Name abspielen (über core/fx.js auch einer aus Java)?"""
        plain = name.split(":", 1)[-1]
        if name.startswith("kaw."):
            return name in self.own
        if plain in self.java_own or plain in self.known:
            return True
        if any(e.startswith(plain + ".") for e in self.java_own):              # nur der Anfang: „entity.hour_warden“, daran hängt das Script „.roar“
            return True
        if name.startswith(f"{MOD}:"):
            return False
        if self.blind or plain in self.java:
            return True
        return bool(re.search("[A-Z]", plain)) and plain.rsplit(".", 1)[-1].lower() in self.constants

    def mote(self, name):
        """Gibt es dieses Teilchen (über core/fx.js auch eines aus Java)?"""
        if name.startswith(f"{MOD}:"):
            return name in self.motes
        return self.blind or name in self.game_motes or re.split(r"[:.]", name)[-1].lower() in self.java_motes


# ------------------------------------------------------------------------------------------------------------------------------------------- Scripts lesen

def plain_script(file):
    """Ein Script ohne seine Kommentare (Zeilen bleiben gezählt)."""
    return re.sub(r"(?m)(^|\s)//.*$", "", re.sub(r"/\*.*?\*/", lambda m: "\n" * m.group(0).count("\n"), file.read_text(encoding="utf-8"), flags=re.S))


def calls(text, names):
    """Alle Aufrufe `name(…)`: Zeile, Name und die Argumente, jedes als Text."""
    for m in re.finditer(rf"(?<![\w$])((?:[\w$.?]+\.)?(?:{names}))\(", text):
        depth, quote, i, start, args = 1, "", m.end(), m.end(), []
        while i < len(text) and depth:
            c = text[i]
            if quote:
                if c == "\\":
                    i += 1
                elif c == quote:
                    quote = ""
            elif c in "\"'`":
                quote = c
            elif c in "([{":
                depth += 1
            elif c in ")]}":
                depth -= 1
            elif c == "," and depth == 1:
                args.append(text[start:i].strip())
                start = i + 1
            i += 1
        args.append(text[start:i - 1].strip())
        yield text.count("\n", 0, m.start()) + 1, m.group(1), args


TEMPLATE = re.compile(r"`((?:[^`\\$]|\\.|\$(?!\{)|\$\{(?:[^{}`]|\{[^{}]*\})*\})*)`")
FREE = r"[\w.]+"


def templates(text):
    """Alle Vorlagen `…${…}…` ohne Verschachtelung."""
    return [m.group(1) for m in TEMPLATE.finditer(text) if "${" in m.group(1)]


def spelled(template, text):
    """Alle Namen, die eine Vorlage bilden kann, als Muster: Konstanten, Tabellen und „a ? "b" : "c"“ aus derselben Datei werden eingesetzt, alles andere ist frei."""
    ways = [""]
    for piece in re.split(r"(\$\{(?:[^{}]|\{[^{}]*\})*\})", template):
        if not piece.startswith("${"):
            ways = [w + re.escape(piece) for w in ways]
            continue
        code, values = piece[2:-1].strip(), None
        if re.fullmatch(r"\w+", code):
            m = re.search(rf'\bconst\b[^;]*?\b{code} = "([^"]*)"', text)
            values = [m.group(1)] if m else None
        elif re.fullmatch(r"(\w+)\[[^\[\]]*\]", code):
            m = re.search(rf"\bconst\b[^;]*?\b{code.split('[')[0]} = \{{([^{{}}]*)\}}", text)
            values = re.findall(r':\s*"([^"]*)"', m.group(1)) if m else None
        elif "?" in code and "?." not in code and "??" not in code:
            values = re.findall(r'[?:]\s*"([^"]*)"', code)
            values = values if len(values) == code.count("?") + 1 else None
        ways = [w + v for w in ways for v in ([re.escape(v) for v in values] if values else [FREE])]
    return ways


def said(argument):
    """Die Namen, die ein Argument nennt: "x", a ? "x" : "y" – nicht das, womit verglichen wird oder was in einen anderen Aufruf geht."""
    bare, before = TEMPLATE.sub("``", argument), None
    while bare != before:
        before, bare = bare, re.sub(r"\w\([^()]*\)", "()", bare)
    return [m.group(1) for m in re.finditer(r'"([\w.:]+)"', bare) if not re.search(r"[=!]==?\s*$|\[\s*$|\.\w+\(\s*$", bare[:m.start()]) and not re.match(r"\s*(?:[=!]==?|\])", bare[m.end():])]


def shared(file, text, scripts):
    """Was dieses Script aus core/fx.js holt: Name hier -> Name dort."""
    found = {}
    for names, path in re.findall(r'import\s*\{([^}]*)\}\s*from\s*"(\.[^"]+)"', text):
        if (file.parent / path).resolve() == (scripts / "core/fx.js").resolve():
            for name in names.split(","):
                there, _, here = name.strip().partition(" as ")
                found[(here or there).strip()] = there.strip()
    return found


OURS = "entity|block|item|ambient|music|intro|boss|event|ui|weather|particle"


def in_scripts(bp, names):
    """Scripts: jeder Name in einem Aufruf, in `sound:` und überhaupt alles, was wie ein Klang aussieht."""
    scripts, out = bp / "scripts", []
    heard, seen = [*names.java_own, *names.known, *names.java, *(c.upper() for c in names.constants)], [*names.motes, *names.java_motes, *names.game_motes]
    heads = "|".join(sorted(names.heads | set(OURS.split("|"))))
    for f in sorted(scripts.rglob("*.js")):
        where = f.relative_to(scripts).as_posix()
        if where.startswith(("tests/", "schau/")) or where in ("data/sounds.js", "data/particles.js", "data/keys.js", "data/names.js"):
            continue
        text, bad = plain_script(f), {}
        ours = shared(f, text, scripts)

        def named(*there):
            """Unter welchen Namen dieses Script diese Funktionen aus core/fx.js kennt (auch `particle as p`)."""
            return "".join(f"|{here}" for here, name in ours.items() if name in there)

        def ours_only(way):                                                                    # ohne Mojangs Muster lässt sich nur prüfen, was uns gehört
            return not names.blind or re.match(rf"{MOD}:|kaw\\\.", way)

        def line_of(m):
            return text.count("\n", 0, m.start()) + 1

        def check(line, name, kind="Klang"):
            if not (names.sound if kind == "Klang" else names.mote)(name):
                bad.setdefault((line, name), f"{kind} {name} gibt es nicht")

        for m in re.finditer(rf'"((?:{MOD}:|minecraft:)?(?:{heads})(?:\.[a-z0-9_]+)+)"', text):
            name = m.group(1)
            if not re.search(rf"\.({MOD}|minecraft)\b", name) and name not in names.texts:      # (Texte heißen auch so: „tile.bed.occupied“)
                check(line_of(m), name)
        for m in re.finditer(r'\bsound"?\s*:\s*"([\w.:]*[.A-Z][\w.:]*)"', text):
            check(line_of(m), m.group(1))
        for m in re.finditer(r'"(minecraft:[a-z0-9_]+_(?:particle|emitter))"', text):
            check(line_of(m), m.group(1), "Teilchen")
        for line, call, args in calls(text, r"\w*[sS]ound|soundTo|soundId|soundReach|snd|playMusic|queueMusic" + named("sound", "soundTo", "soundId")):
            # Wo der Name steht: bei sound(welt, name, …) aus core/fx.js an zweiter, bei x.playSound(name, …) an erster Stelle; Konstanten aus Java überall
            place = 1 if ours.get(call) in ("sound", "soundTo") else 0 if "." in call or ours.get(call) == "soundId" or call in ("soundId", "soundReach") else None
            for i, arg in enumerate(args):
                for name in said(arg):
                    if i == place or re.fullmatch(r"(?:SoundEvents\.)?[A-Z][A-Z0-9_]{3,}", name):
                        check(line, name)
                for inner in templates(arg):
                    for way in spelled(inner, text):
                        plain = re.sub(rf"^(?:{MOD}:|minecraft:|SoundEvents\\.)", "", way)
                        if ours_only(way) and re.search("[a-zA-Z]", plain.replace(FREE, "")) and not any(re.fullmatch(plain, n) for n in heard):
                            bad.setdefault((line, way), f"Zu {way} passt kein Klang")
        for line, call, args in calls(text, r"\w*[pP]article|ring|line" + named("particle", "ring", "line")):
            place = 1 if ours.get(call) in ("particle", "ring", "line") else 0 if call.endswith(".spawnParticle") else None
            if place is None or place >= len(args):
                continue
            for name in said(args[place]):
                if place or name not in names.motes | names.game_motes:                         # spawnParticle selbst kennt keine Namen aus Java
                    check(line, name if place else name + " ", "Teilchen")
            for inner in templates(args[place]):
                for way in spelled(inner, text):
                    if ours_only(way) and re.search("[a-zA-Z]", way.replace(FREE, "")) and not any(re.fullmatch(way, n) for n in seen):
                        bad.setdefault((line, way), f"Zu {way} passt kein Teilchen")
        for m in re.finditer(r"[\"'`]/?(playsound|particle) ([\w.:]+)", text):                  # als Befehl
            if ours_only(m.group(2)) and m.group(2) not in (names.known if m.group(1) == "playsound" else names.motes | names.game_motes):
                bad.setdefault((line_of(m), m.group(2)), f"{m.group(1)} {m.group(2)}: gibt es nicht")
        out += [f"scripts/{where}:{line}: {message}" for (line, _), message in sorted(bad.items())]
    return out


# ---------------------------------------------------------------------------------------------------------------------------------------------------- JSON

def all_json(folder):
    for f in sorted(folder.rglob("*.json")) if folder.is_dir() else ():
        yield f, json.loads(f.read_text(encoding="utf-8-sig"))


def pairs(node, key=""):
    """Jeder Text in einem JSON-Baum mit seinem Schlüssel (in Listen mit dem der Liste)."""
    if isinstance(node, dict):
        for k, value in node.items():
            yield from pairs(value, k)
    elif isinstance(node, list):
        for value in node:
            yield from pairs(value, key)
    elif isinstance(node, str):
        yield key, node


def moments(node, part):
    """Kurznamen in `sound_effects` und `particle_effects` einer Animation oder eines Reglers."""
    if isinstance(node, dict):
        for key, value in node.items():
            if key == part:
                yield from (n for k, n in pairs(value) if k == "effect")
            else:
                yield from moments(value, part)
    elif isinstance(node, list):
        for value in node:
            yield from moments(value, part)


def in_json(bp, rp, names):
    out = []

    def report(file, pack, message):
        out.append(f"{file.relative_to(pack).as_posix()}: {message}")
    # Verhalten: An diesen Stellen erwartet das Spiel ein Klang-Ereignis (wie sounds.json sie nennt), keinen Klang – „random.glass“ bliebe dort stumm.
    # Gegenstände nennen seit Format 1.26.50 umgekehrt den Klang selbst, auch eigene (Mojangs Schema: SoundEventName statt LevelSoundEvent)
    for area in ("entities", "items", "blocks"):
        for f, data in all_json(bp / area):
            for key, name in dict.fromkeys(pairs(data)):
                if area == "items" and key in ("attack_hit", "attack_miss", "attack_critical_hit", "start_sound", "sound_event"):
                    if not names.blind and name not in names.known:
                        report(f, bp, f"{key}: Klang {name} gibt es nicht" + (" (das ist ein Ereignis; hier gehört ein Klang aus sound_definitions.json hin)" if name in names.events else ""))
                elif re.search(r"(^|_)sounds?($|_)", key) and not names.blind and name not in names.events:
                    report(f, bp, f"{key}: Ereignis {name} gibt es nicht" + (" (das ist ein Klang; hier gehört ein Ereignis aus sounds.json hin)" if name in names.known else ""))
                elif re.search(r"(^|_)particle(_|$)", key) and ":" in name and not names.mote(name):
                    report(f, bp, f"{key}: Teilchen {name} gibt es nicht")
    # Aussehen: Wesen nennen Klänge und Teilchen mit einem Kurznamen, ihre Animationen nur diesen
    short = {}
    for folder in ("animations", "animation_controllers"):
        for f, data in all_json(rp / folder):
            for id_, part in data.get(folder, {}).items():
                short[id_] = {kind: set(moments(part, kind)) for kind in ("sound_effects", "particle_effects")}
    for folder in ("entity", "attachables"):
        for f, data in all_json(rp / folder):
            d = next((v["description"] for v in data.values() if isinstance(v, dict) and "description" in v), {})
            for name in d.get("sound_effects", {}).values():
                if not (name in names.known if name.startswith("kaw.") or not names.blind else True):
                    report(f, rp, f"Klang {name} gibt es nicht")
            for part in ("particle_effects", "particle_emitters"):
                for name in d.get(part, {}).values():
                    if not (name in names.motes | names.game_motes or names.blind and not name.startswith(MOD)):
                        report(f, rp, f"Teilchen {name} gibt es nicht")
            controllers = [n for c in d.get("animation_controllers", []) for n in (c.values() if isinstance(c, dict) else [c])]
            for id_ in [*d.get("animations", {}).values(), *controllers]:
                for part, used in short.get(id_, {}).items():
                    for name in sorted(used - set(d.get(part, {}))):
                        report(f, rp, f"{id_} nennt „{name}“, das in {part} fehlt")
    for f, data in all_json(rp / "biomes"):
        for key, name in pairs(data):
            # (ein leerer Name heißt: hier soll keine Musik spielen – so steht es auch im Wirrwald des Spiels)
            if key == "music_definition" and name and name not in names.music and not (names.blind and not name.startswith("kaw_")):
                report(f, rp, f"Musik {name} gibt es nicht")
    for id_, tune in names.tunes.items():
        if not names.sound(tune.get("event_name", "")):
            out.append(f"sounds/music_definitions.json {id_}: Klang {tune.get('event_name')} gibt es nicht")
    for part, tree in names.voices.items():
        for name in sorted(set(names_in(tree))):
            if name and "query." not in name and not re.fullmatch(r"[a-z_]+", name) and not (name in names.known or names.blind and not name.startswith("kaw.")):
                out.append(f"sounds.json {part}: Klang {name} gibt es nicht")
    blocks = rp / "blocks.json"
    for id_, d in json.loads(blocks.read_text(encoding="utf-8")).items() if blocks.is_file() and not names.blind else ():
        if isinstance(d, dict) and d.get("sound") and d["sound"] not in names.blocks:
            out.append(f"blocks.json {id_}: Klangart {d['sound']} gibt es nicht")
    for f, data in all_json(rp / "particles"):
        for key, name in pairs(data.get("particle_effect", {}).get("events", {})):
            if key == "effect" and not names.mote(name) or key == "event_name" and not names.sound(name):
                report(f, rp, f"{name} gibt es nicht")
    for f, data in all_json(rp / "ui"):
        for key, name in pairs(data):
            if key.endswith("sound_name") and not name.startswith("$") and not names.sound(name):
                report(f, rp, f"Klang {name} gibt es nicht")
    for f in sorted((bp / "functions").rglob("*.mcfunction")) if (bp / "functions").is_dir() else ():
        for what, name in re.findall(r"(?m)\b(playsound|particle) ([\w.:]+)", f.read_text(encoding="utf-8")):
            if not (names.sound if what == "playsound" else names.mote)(name):
                report(f, bp, f"{what} {name}: gibt es nicht")
    return out


def restless(bp):
    """Bosse, die im Schlaf rufen: Ohne Bedingung spielt das Spiel immer „ambient“ (voices.py, moods). Nur die Magier raunen schon, ehe sie erwachen."""
    out = []
    for f, data in all_json(bp / "entities"):
        entity = data.get("minecraft:entity", {})
        voice = entity.get("components", {}).get("minecraft:ambient_sound_interval")
        if voice and "minecraft:mark_variant" in entity.get("component_groups", {}).get("kaw:leiste", {}) and not f.stem.endswith("_mage") and not voice.get("event_names"):
            out.append(f"{f.relative_to(bp).as_posix()}: Boss ruft auch im Schlaf")
    return out


def faults(bp, rp):
    """Alle Stellen, die einen Klang oder ein Teilchen nennen, das es nicht gibt, und Bosse, die im Schlaf reden."""
    names = Names(bp, rp)
    return restless(bp) + (in_scripts(bp, names) + in_json(bp, rp, names) if names.ready else [])


# ------------------------------------------------------------------------------------------------------------------------------------------------ Weiteres

def silent(bp, rp):
    """Eigene Klänge, die weder ein Script noch eine Tabelle, ein Wesen oder ein Block nennt; was sich aus Teilen zusammensetzen lässt, gilt als genannt."""
    own = sorted(Names(bp, rp).java_own)
    named, shapes = set(), []
    for f in (bp / "scripts").rglob("*.js"):
        where = f.relative_to(bp / "scripts")
        if where.parts[0] in ("tests", "schau") or where.as_posix() in ("data/sounds.js", "data/names.js"):
            continue
        text = plain_script(f)
        named |= {re.sub(rf"^(?:{MOD}:|minecraft:|kaw\.)", "", s) for s in re.findall(r'"([\w:.]+)"', text)}
        for inner in templates(text):
            fixed = re.sub(rf"^(?:{MOD}:|kaw\.)", "", re.sub(r"\$\{(?:[^{}]|\{[^{}]*\})*\}", "*", inner))
            parts = fixed.split(".")                                  # „*.roar“ und „entity.sea_witch.*“ sagen genug, „entity.*.*“ nicht
            if re.fullmatch(r"[\w.*]+", fixed) and len(parts) > 1 and ("*" not in parts[-1] or "*" not in "".join(parts[:2]) and len(parts) > 2):
                shapes.append(re.compile(re.escape(fixed).replace(r"\*", FREE)))
    for base in (bp, rp):
        for f in base.rglob("*.json"):
            if f.name != "sound_definitions.json":
                named |= set(re.findall(r'"kaw\.([\w.]+)"', f.read_text(encoding="utf-8-sig", errors="replace")))

    def made(name):
        parts = name.split(".")
        cuts = [(".".join(parts[:k]), parts[k - 1], ".".join(parts[k:])) for k in range(1, len(parts))]
        return name in named or any(s.fullmatch(name) for s in shapes) or any(tail in named and (head in named or last in named) for head, last, tail in cuts)

    return [name for name in own if not made(name)]


class Anything(dict):
    """Molang-Variablen für eine Schätzung: was niemand setzt, ist 1."""

    def __missing__(self, key):
        return 1.0

    def __contains__(self, key):
        return True

    def get(self, key, default=None):
        return self[key]


def weights(folder, load=lambda f: json.loads(f.read_text(encoding="utf-8-sig"))):
    """Je eigenem Teilchen: wie viele ein Aufruf bringt und wie lange sie leben, als [fest, je `count`, fest, je `life`] – geschätzt, denn manches steht erst im Spiel fest."""
    from kaw import molang
    found = {}
    for f in sorted(folder.rglob("*.json")) if folder.is_dir() else ():
        effect = load(f)["particle_effect"]
        parts = effect["components"]

        def value(expression, **known):
            if isinstance(expression, (int, float)):
                return float(expression)
            try:
                return float(molang.run(str(expression), Anything({f"variable.{k}": v for k, v in known.items()} | known)))
            except Exception:                                                       # noqa: BLE001 – eine Schätzung genügt
                return 1.0
        amount = lambda n: (value(parts["minecraft:emitter_rate_instant"].get("num_particles", 10), count=n, n=n) if "minecraft:emitter_rate_instant" in parts  # noqa: E731
                            else value(parts.get("minecraft:emitter_rate_steady", {}).get("spawn_rate", 1), count=n, n=n) * value(parts.get("minecraft:emitter_lifetime_once", {}).get("active_time", 1), count=n, n=n))
        last = lambda t: value(parts.get("minecraft:particle_lifetime_expression", {}).get("max_lifetime", 1), life=t)  # noqa: E731
        found[effect["description"]["identifier"]] = [round(v, 2) for v in (amount(0), amount(1) - amount(0), last(0), last(1) - last(0))]
    return found


def names_module(bp, rp):
    """Nur für Proben: alle Klänge und Teilchen, die es gibt (tests/lib/names.js vergleicht damit, was wirklich gespielt wird)."""
    names = Names(bp, rp)
    heavy = {**(weights(SAMPLES / "resource_pack/particles", loose) if names.game_motes else {}), **weights(rp / "particles")}

    def listed(words):
        return f'new Set({json.dumps(chr(10).join(sorted(words)))}.split("\\n"))' if words else "new Set()"
    return ("// Erzeugt (nur Proben): alle Klänge und Teilchen, die es gibt, eigene und die des Spiels.\n"
            f"export const SOUNDS = {listed(names.known if names.game else ())};\nexport const PARTICLES = {listed(names.motes | names.game_motes if names.game_motes else ())};\n"
            f"/** Teilchen -> [Zahl, je count, Dauer, je life] (geschätzt). */\nexport const WEIGHTS = {json.dumps(heavy, separators=(',', ':'))};\n")
