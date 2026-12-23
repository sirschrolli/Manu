"""Prüft Klänge, Stimmen, Musik, Umgebung, Teilchen, Nebel und Himmel eines gebauten Pakets, ohne dass ein Spiel läuft: pruefe_klaenge.py ZIEL [--ton] [--still]

Der Server nimmt jede Klang-, Teilchen- und Nebelkennung ohne Murren an, und das Spiel schweigt oder zeigt nichts, wenn es sie nicht gibt. Darum prüft dieses
Werkzeug selbst:
1. Klänge: jede Kennung, die Verzeichnis, Stimmen, Tabellen oder Scripts nennen, gibt es (Scripts mit Namen aus Java, wie core/sounds.js sie übersetzt); jede
   Tondatei liegt da und wird gebraucht; nichts doppelt; Größe
2. Teilchen: gegen Mojangs Schema, jede Formel wird wirklich gerechnet, jedes Bild liegt da
3. Nebel und Himmel: gegen Mojangs Schema, jede genannte Nebelkennung gibt es
4. mit --ton (braucht KAW_JAVA, dauert Minuten): jede umgerechnete Tondatei gegen ihr Original – Länge, Pegel nach dem Ohr, Spitzen, Nahtstelle der Schleifen
5. mit --still: welche eigenen Klänge noch niemand spielt (dort hört man in Java etwas und hier nichts)
Mojangs „bedrock-samples“ (BEDROCK_SAMPLES) werden nur gelesen: Verzeichnis der Klänge von Minecraft, Nebel, Schemata."""
import argparse
import json
import os
import re
import sys
from collections import Counter
from pathlib import Path

sys.dont_write_bytecode = True
sys.path.insert(0, str(Path(__file__).resolve().parent))
import check  # noqa: E402
from teilchen import cloud  # noqa: E402

SAMPLES = check.SAMPLES
MOD = "kingdomsatwar"
faults, hints = [], []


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
            i = text.find("*/", i) + 1
        else:
            out.append(c)
        i += 1
    return json.loads(re.sub(r",(\s*[}\]])", r"\1", "".join(out)))


def names_in(node):
    """Alle Klangkennungen in einem Stück von sounds.json."""
    if isinstance(node, str):
        yield node
    elif isinstance(node, list):
        for n in node:
            yield from names_in(n)
    elif isinstance(node, dict):
        if "sound" in node and isinstance(node["sound"], str):
            yield node["sound"]
        elif "default" in node or any(isinstance(v, (dict, list)) for v in node.values()):
            for k, v in node.items():
                if k not in ("volume", "pitch", "weight"):
                    yield from names_in(v)


# ---------------------------------------------------------------------------------------------------------------------------------------------- Klänge


def exported(file, name):
    """Liest eine erzeugte Tabelle `export const NAME = {…};` aus einem Script."""
    m = re.search(rf"export const {name} = (.*?);\n", file.read_text(encoding="utf-8"), re.S)
    return json.loads(m.group(1)) if m else None


def check_sounds(bp, rp, with_files):
    file = rp / "sounds/sound_definitions.json"
    if not file.is_file():
        faults.append("sounds/sound_definitions.json fehlt")
        return set()
    own = json.loads(file.read_text(encoding="utf-8"))["sound_definitions"]
    theirs = set(loose(SAMPLES / "resource_pack/sounds/sound_definitions.json")["sound_definitions"]) if SAMPLES.exists() else set()
    vanilla_files = set()
    if SAMPLES.exists():
        for d in loose(SAMPLES / "resource_pack/sounds/sound_definitions.json")["sound_definitions"].values():
            vanilla_files |= {(s if isinstance(s, str) else s["name"]) for s in d.get("sounds", [])}
    known = set(own) | theirs
    for name in set(own) & theirs:
        faults.append(f"Klang {name}: überschreibt einen Klang von Minecraft")
    used_files = Counter()
    for name, d in own.items():
        if not d.get("sounds"):
            faults.append(f"Klang {name}: leer")
        if d.get("category") not in ("ambient", "block", "hostile", "music", "neutral", "player", "record", "ui", "weather", "bottle"):
            faults.append(f"Klang {name}: Kategorie {d.get('category')}")
        paths = [s if isinstance(s, str) else s["name"] for s in d.get("sounds", [])]
        for path, n in Counter(paths).items():
            if n > 1:
                faults.append(f"Klang {name}: {path} doppelt")
        for path in paths:
            if path.startswith("sounds/kaw/"):
                used_files[path] += 1
                if with_files and not (rp / f"{path}.ogg").is_file():
                    faults.append(f"Klang {name}: Datei {path}.ogg fehlt")
            elif vanilla_files and path not in vanilla_files:
                faults.append(f"Klang {name}: {path} gibt es in Minecraft nicht")
        if d.get("max_distance", 16) < d.get("min_distance", 0):
            faults.append(f"Klang {name}: max_distance < min_distance")
    if with_files:
        for f in (rp / "sounds").rglob("*.ogg"):
            if f.relative_to(rp).with_suffix("").as_posix() not in used_files:
                faults.append(f"Tondatei ohne Verwendung: {f.relative_to(rp)}")
    # wer nennt Klänge? Stimmen der Wesen, Blockklänge, Tabellen, Scripts, Wesen- und Gegenstandsdateien
    voices = rp / "sounds.json"
    if voices.is_file():
        data = json.loads(voices.read_text(encoding="utf-8"))
        for part, tree in data.items():
            for name in set(names_in(tree)):
                if name and name not in known and "query." not in name and not re.fullmatch(r"[a-z_]+", name):
                    faults.append(f"sounds.json {part}: Klang {name} gibt es nicht")
        ids = {json.loads(f.read_text(encoding="utf-8"))["minecraft:entity"]["description"]["identifier"] for f in (bp / "entities").rglob("*.json")} if (bp / "entities").is_dir() else set()
        for entity in data.get("entity_sounds", {}).get("entities", {}):
            if entity.startswith(MOD) and ids and entity not in ids:
                hints.append(f"sounds.json: Stimme für {entity}, das es im Paket nicht gibt")
        for entity in sorted(ids - set(data.get("entity_sounds", {}).get("entities", {}))):
            hints.append(f"Wesen ohne Stimme: {entity}")
    # Blockklänge: jede Art, die blocks.json nennt, kennt Minecraft oder unser sounds.json
    blocks = rp / "blocks.json"
    if blocks.is_file() and SAMPLES.exists():
        kinds = set(loose(SAMPLES / "resource_pack/sounds.json").get("block_sounds", {}))
        mine = json.loads(voices.read_text(encoding="utf-8")).get("block_sounds", {}) if voices.is_file() else {}
        for name, d in json.loads(blocks.read_text(encoding="utf-8")).items():
            if isinstance(d, dict) and d.get("sound") and d["sound"] not in kinds | set(mine):
                faults.append(f"blocks.json: Blockklang {d['sound']} gibt es nicht")
            elif isinstance(d, dict) and not d.get("sound"):
                hints.append(f"blocks.json: Block ohne Klang: {name}")
    table = bp / "scripts/data/sounds.js"
    if table.is_file():
        for java, bedrock in (exported(table, "VANILLA") or {}).items():
            if bedrock and bedrock not in known:
                faults.append(f"data/sounds.js: {java} -> {bedrock} gibt es nicht")
        listed = {f"kaw.{head}.{word}" for head, text in (exported(table, "OWN") or {}).items() for word in text.split()[::2]}
        for name in listed ^ set(own):
            faults.append(f"data/sounds.js und Verzeichnis nennen nicht dasselbe: {name}")
    # Wesen und Gegenstände dürfen auch Ereignisse nennen (item.iron_spear.use …), die sounds.json erst auf Klänge verteilt
    events = set(loose(SAMPLES / "resource_pack/sounds.json").get("individual_event_sounds", {}).get("events", {})) if SAMPLES.exists() else set()
    for area in ("entities", "items", "blocks"):
        for f in (bp / area).rglob("*.json") if (bp / area).is_dir() else ():
            for name in re.findall(r'"[a-z_]*sound[a-z_]*"\s*:\s*"([a-z0-9_.:]+)"', f.read_text(encoding="utf-8")):
                if "." in name and name not in known | events:
                    faults.append(f"{f.relative_to(bp)}: Klang {name} gibt es nicht")
    for f in sorted((bp / "scripts").rglob("*.js")):
        if "data" in f.relative_to(bp / "scripts").parts:
            continue
        for name in re.findall(r'"(kaw\.[a-z0-9_]+(?:\.[a-z0-9_]+)+)"', f.read_text(encoding="utf-8")):
            if name.split(".")[1] in ("music", "ambience", "ambient", "entity", "boss", "block", "item", "event", "spell") and name not in known and not is_text(rp, name):
                hints.append(f"{f.relative_to(bp)}: „{name}“ ist weder Klang noch Text")
    return known


# ------------------------------------------------------------------------------------------------------------------------ Namen in den Scripts


def calls(text, names):
    """Alle Aufrufe `name(…)` samt ihren Argumenten als Text."""
    for m in re.finditer(rf"(?<![\w$])(?:{names})\(", text):
        depth, quote, i = 1, "", m.end()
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
            i += 1
        yield text.count("\n", 0, m.start()) + 1, text[m.end():i - 1]


SOUND_HEADS = "entity|block|item|ambient|music|intro|boss|event|ui|weather|particle"
TEMPLATE = re.compile(r"`((?:[^`\\$]|\\.|\$(?!\{)|\$\{(?:[^{}`]|\{[^{}]*\})*\})*)`")


def templates(text):
    """Alle Vorlagen `…${…}…` ohne Verschachtelung: (Stelle, Inhalt)."""
    return [(m.start(), m.group(1)) for m in TEMPLATE.finditer(text) if "${" in m.group(1)]


def spelled(template, text):
    """Alle Namen, die eine Vorlage bilden kann, als Muster: Konstanten, Tabellen und „a ? "b" : "c"“ aus derselben Datei werden eingesetzt, alles andere ist frei."""
    ways = [""]
    for piece in re.split(r"(\$\{(?:[^{}]|\{[^{}]*\})*\})", template):
        if not piece.startswith("${"):
            ways = [w + re.escape(piece) for w in ways]
            continue
        code = piece[2:-1].strip()
        values = None
        if re.fullmatch(r"\w+", code):
            m = re.search(rf'\bconst\b[^;]*?\b{code} = "([^"]*)"', text)
            values = [m.group(1)] if m else None
        elif re.fullmatch(r"(\w+)\[[^\[\]]*\]", code):
            m = re.search(rf"\bconst\b[^;]*?\b{code.split('[')[0]} = \{{([^{{}}]*)\}}", text)
            values = re.findall(r':\s*"([^"]*)"', m.group(1)) if m else None
        elif "?" in code and "?." not in code and "??" not in code:
            values = re.findall(r'[?:]\s*"([^"]*)"', code)
            values = values if len(values) == code.count("?") + 1 else None
        ways = [w + v for w in ways for v in ([re.escape(v) for v in values] if values else [r"[\w.]+"])]
    return ways




def plain_script(f):
    """Ein Script ohne seine Kommentare (Zeilen bleiben gezählt)."""
    return re.sub(r"(?m)(^|\s)//.*$", "", re.sub(r"/\*.*?\*/", lambda m: "\n" * m.group(0).count("\n"), f.read_text(encoding="utf-8"), flags=re.S))


def silent(bp, rp):
    """Eigene Klänge, die weder ein Script noch eine Tabelle, ein Wesen oder ein Block nennt; was sich aus Teilen zusammensetzen lässt, gilt als genannt."""
    own = [f"{head}.{word}" for head, text in exported(bp / "scripts/data/sounds.js", "OWN").items() for word in text.split()[::2]]
    said, shapes = set(), []
    for f in (bp / "scripts").rglob("*.js"):
        where = f.relative_to(bp / "scripts")
        if where.parts[0] in ("tests", "schau") or where.as_posix() == "data/sounds.js":
            continue
        text = plain_script(f)
        said |= {re.sub(rf"^(?:{MOD}:|minecraft:|kaw\.)", "", s) for s in re.findall(r'"([\w:.]+)"', text)}
        for _, inner in templates(text):
            fixed = re.sub(rf"^(?:{MOD}:|kaw\.)", "", re.sub(r"\$\{(?:[^{}]|\{[^{}]*\})*\}", "*", inner))
            parts = fixed.split(".")                                  # „*.roar“ und „entity.sea_witch.*“ sagen genug, „entity.*.*“ nicht
            if re.fullmatch(r"[\w.*]+", fixed) and len(parts) > 1 and ("*" not in parts[-1] or "*" not in "".join(parts[:2]) and len(parts) > 2):
                shapes.append(re.compile(re.escape(fixed).replace(r"\*", r"[\w.]+")))
    for base in (bp, rp):
        for f in base.rglob("*.json"):
            if f.name != "sound_definitions.json":
                said |= set(re.findall(r'"kaw\.([\w.]+)"', f.read_text(encoding="utf-8-sig", errors="replace")))

    def made(name):
        parts = name.split(".")
        cuts = [(".".join(parts[:k]), parts[k - 1], ".".join(parts[k:])) for k in range(1, len(parts))]
        return name in said or any(s.fullmatch(name) for s in shapes) or any(tail in said and (head in said or last in said) for head, last, tail in cuts)

    return [name for name in own if not made(name)]


def check_names(bp, rp, known, particles):
    """Jeder Klang und jedes Teilchen, das ein Script beim Namen nennt, muss es geben – sonst steht zur Spielzeit ein Fehler im Protokoll, oder es bleibt still."""
    table, dust = bp / "scripts/data/sounds.js", bp / "scripts/data/particles.js"
    if not table.is_file() or not dust.is_file():
        return
    own = {f"{head}.{word}" for head, text in exported(table, "OWN").items() for word in text.split()[::2]}
    vanilla, constants = exported(table, "VANILLA"), dict(exported(table, "CONSTANTS"))
    for name in vanilla:
        parts = name.split(".")
        constants.setdefault("_".join(parts), name)
        constants.setdefault("_".join(parts[1:]), name)
    java = exported(dust, "PARTICLES")
    theirs = set()
    if SAMPLES.exists():
        for f in (SAMPLES / "resource_pack/particles").glob("*.json"):
            theirs |= set(re.findall(r'"identifier"\s*:\s*"([^"]+)"', f.read_text(encoding="utf-8-sig")))

    def sound(name):
        plain = name.split(":", 1)[-1]
        if name.startswith("kaw."):
            return name in known
        if plain in own or name in known or plain in known:
            return True
        if any(e.startswith(plain + ".") for e in own):               # nur der Anfang: „entity.hour_warden“, daran hängt das Script „.roar“
            return True
        if name.startswith(f"{MOD}:"):
            return False
        if plain in vanilla:
            return True
        return bool(re.search("[A-Z]", plain)) and plain.rsplit(".", 1)[-1].lower() in constants

    def mote(name):
        if name.startswith(f"{MOD}:"):
            return name in particles
        return re.split(r"[:.]", name)[-1].lower() in java or name in theirs

    heard = [*own, *known, *vanilla, *(c.upper() for c in constants)]
    shown = [*particles, *java, *theirs]

    def fits(pattern, names):
        pattern = re.compile(pattern)
        return any(pattern.fullmatch(name) for name in names)

    seen = set()
    for f in sorted((bp / "scripts").rglob("*.js")):
        where = f.relative_to(bp / "scripts")
        if where.parts[0] in ("tests", "schau") or where.as_posix() in ("data/sounds.js", "data/particles.js"):
            continue
        text = plain_script(f)
        # Klänge: alles, was wie einer aussieht (Texte heißen anders: Dort steht die Mod oder Minecraft im Schlüssel) …
        for m in re.finditer(rf'"((?:{MOD}:|minecraft:)?(?:{SOUND_HEADS})\.[a-z0-9_]+(?:\.[a-z0-9_]+)*)"', text):
            name = m.group(1)
            if re.search(rf"\.({MOD}|minecraft)\b", name) or name in seen:
                continue
            seen.add(name)
            if not sound(name) and not is_text(rp, name):
                faults.append(f"scripts/{where}:{text.count(chr(10), 0, m.start()) + 1}: Klang {name} gibt es nicht")
        # … und die Konstanten von Java in Aufrufen
        for line, args in calls(text, r"(?:[\w.]+\.)?(?:sound|snd|soundTo|soundId|playSound)"):
            for name in re.findall(r'(?<!== )"((?:SoundEvents\.)?[A-Z][A-Z0-9_]{3,})"(?! ===)', TEMPLATE.sub("``", args)):
                if not sound(name):
                    faults.append(f"scripts/{where}:{line}: Klang {name} gibt es nicht")
        for line, args in calls(text, r"particle|fx|ring|line"):
            for name in re.findall(r'^\s*[\w.]+(?:\([^()]*\))?(?:\.\w+)*\s*,\s*"([\w:.]+)"', args):
                if "core/fx.js" in text and not mote(name) and (name.isupper() or ":" in name or re.search(r"\bparticle\b[^;]*core/fx\.js", text)):
                    faults.append(f"scripts/{where}:{line}: Teilchen {name} gibt es nicht")
        # Zusammengesetzte Namen: Jede Möglichkeit, die hier dasteht, muss zu wenigstens einem passen
        for line, args in calls(text, r"(?:[\w.]+\.)?(?:sound|snd|soundTo|soundId|playSound)"):
            for _, inner in templates(args):
                for way in spelled(inner, text):
                    plain = re.sub(rf"^(?:{MOD}|minecraft):", "", way)
                    if re.search("[a-zA-Z]", plain.replace(r"[\w.]+", "")) and not fits(plain, heard):
                        faults.append(f"scripts/{where}:{line}: Zu {way} passt kein Klang")
        for line, args in calls(text, r"particle"):
            for _, inner in templates(args):
                for way in spelled(inner, text):
                    if way.startswith(MOD) and not fits(way, shown):
                        faults.append(f"scripts/{where}:{line}: Zu {way} passt kein Teilchen")
        for line, args in calls(text, r"[\w.]*\.spawnParticle"):
            for name in re.findall(r'^\s*"([\w:.]+)"', args):
                if name not in particles | theirs:
                    faults.append(f"scripts/{where}:{line}: Teilchen {name} gibt es nicht")


_texts = {}


def is_text(rp, key):
    if not _texts:
        file = rp / "texts/de_DE.lang"
        _texts.update({line.split("=", 1)[0]: 1 for line in file.read_text(encoding="utf-8").splitlines() if "=" in line} if file.is_file() else {"-": 1})
    return key in _texts


# -------------------------------------------------------------------------------------------------------------------------------------------- Teilchen


def against(area, limit, title, value, where):
    file = check.newest(area, title, check.version(limit))
    if file is None:
        hints.append(f"kein Schema für {title}")
        return
    for e in check.fits(value, check.schema(file), file, title):
        faults.append(f"{where}: {e}")


def check_particles(bp, rp):
    vanilla_images = set()
    if SAMPLES.exists():
        for f in (SAMPLES / "resource_pack/particles").glob("*.json"):
            vanilla_images |= set(re.findall(r'"texture"\s*:\s*"([^"]+)"', f.read_text(encoding="utf-8-sig")))
    ids = set()
    for f in sorted((rp / "particles").rglob("*.json")) if (rp / "particles").is_dir() else ():
        where = f.relative_to(rp).as_posix()
        data = json.loads(f.read_text(encoding="utf-8"))
        effect = data["particle_effect"]
        name = effect["description"]["identifier"]
        if name in ids:
            faults.append(f"{where}: {name} doppelt")
        ids.add(name)
        if not name.startswith(f"{MOD}:"):
            faults.append(f"{where}: {name} gehört nicht uns")
        if SAMPLES.exists():
            against("client/particles", "1.26.70", "Particle Effect Data", effect, where)
        check.formulas(where, effect)
        image = effect["description"]["basic_render_parameters"]["texture"]
        if image.startswith("textures/kaw/"):
            if not (rp / f"{image}.png").is_file():
                faults.append(f"{where}: Bild {image} fehlt")
        elif vanilla_images and image not in vanilla_images:
            faults.append(f"{where}: {image} benutzt kein Teilchen von Minecraft")
        if where.startswith("particles/kaw/"):
            try:
                cloud(data, {"count": 5, "spread": 0.3, "speed": 0.05, "motion": (0.01, 0.02, 0), "color": (1, 0.5, 0.2), "life": 1}, (0.1, 0.6))
            except Exception as e:                                                  # noqa: BLE001 – jeder Fehler ist hier ein Befund
                faults.append(f"{where}: Formel rechnet nicht: {e!r}")
    table = bp / "scripts/data/particles.js"
    if table.is_file():
        for java, bedrock in exported(table, "PARTICLES").items():
            if f"{MOD}:{bedrock}" not in ids:
                faults.append(f"data/particles.js: {java} -> {bedrock} gibt es nicht")
    return ids


# --------------------------------------------------------------------------------------------------------------------------------------- Nebel und Himmel


def check_fogs(bp, rp):
    ids = set()
    if SAMPLES.exists():
        for f in (SAMPLES / "resource_pack/fogs").glob("*.json"):
            ids |= {loose(f)["minecraft:fog_settings"]["description"]["identifier"]}
    for f in sorted((rp / "fogs").rglob("*.json")) if (rp / "fogs").is_dir() else ():
        where = f.relative_to(rp).as_posix()
        settings = json.loads(f.read_text(encoding="utf-8"))["minecraft:fog_settings"]
        name = settings["description"]["identifier"]
        if name in ids:
            faults.append(f"{where}: {name} doppelt")
        ids.add(name)
        for medium, d in settings.get("distance", {}).items():
            if not {"fog_start", "fog_end", "fog_color", "render_distance_type"} <= set(d):
                faults.append(f"{where}: {medium} unvollständig")
            elif d["fog_start"] >= d["fog_end"]:
                faults.append(f"{where}: {medium} beginnt nach dem Ende")
            elif not re.fullmatch(r"#[0-9A-Fa-f]{6}", d["fog_color"]):
                faults.append(f"{where}: Farbe {d['fog_color']}")
            elif d["render_distance_type"] not in ("fixed", "render"):
                faults.append(f"{where}: {d['render_distance_type']}")
    for f in sorted((rp / "biomes").rglob("*.json")) if (rp / "biomes").is_dir() else ():
        where = f.relative_to(rp).as_posix()
        data = json.loads(f.read_text(encoding="utf-8"))
        if SAMPLES.exists():
            for name, value in data["minecraft:client_biome"]["components"].items():
                file = check.newest("client/biome", name.replace(":", "_"), check.version(data["format_version"]))
                if file is None:
                    faults.append(f"{where}: {name} kennt das Schema nicht")
                    continue
                for e in check.fits(value, check.schema(file), file, name):
                    faults.append(f"{where}: {e}")
        fog = data["minecraft:client_biome"]["components"].get("minecraft:fog_appearance", {}).get("fog_identifier")
        if fog and fog not in ids:
            faults.append(f"{where}: Nebel {fog} gibt es nicht")
    for f in sorted((bp / "scripts").rglob("*.js")):
        for name in re.findall(r'"(kingdomsatwar:fog_[a-z_0-9]+)"', f.read_text(encoding="utf-8")):
            if name not in ids:
                faults.append(f"{f.relative_to(bp)}: Nebel {name} gibt es nicht")
    return ids


# ------------------------------------------------------------------------------------------------------------------------------------------------ Ton


def heard(samples, rate):
    """Pegel nach dem Ohr (Dezibel, A-bewertet) und der Anteil unter 9 kHz davon."""
    import numpy as np
    power = (np.abs(np.fft.rfft(samples, axis=0)) ** 2).mean(axis=1)
    f = np.fft.rfftfreq(len(samples), 1 / rate)
    ear = (12194 ** 2 * f ** 4 / ((f ** 2 + 20.6 ** 2) * np.sqrt((f ** 2 + 107.7 ** 2) * (f ** 2 + 737.9 ** 2)) * (f ** 2 + 12194 ** 2))) ** 2
    power = power * ear / len(samples) ** 2
    return 10 * np.log10(power.sum() + 1e-20), 10 * np.log10(power[f < 9000].sum() + 1e-20)


def compare(job):
    import numpy as np
    from kaw import audio
    path, new, old = job
    a, b = old.read_bytes(), new.read_bytes()
    ra, rb = audio.native_rate(a), audio.native_rate(b)
    kind = audio.settings(path)["kind"]
    channels = 1 if kind == "sound" else 2
    x, y = audio.samples_of(a, ra, channels), audio.samples_of(b, rb, channels)
    seconds = len(x) / ra, len(y) / rb
    scale = ra / len(x) * len(y) / rb                                     # am gekürzten Ende fehlt nur Stille: die Energie je Sekunde angleichen
    (_, low_x), (_, low_y) = heard(x, ra), heard(y, rb)
    seam = 0.0
    if kind == "loop":
        steps = np.abs(np.diff(y, axis=0)).max(axis=1)
        seam = float(np.abs(y[0] - y[-1]).max() / max(np.percentile(steps, 99.9), 1e-6))
    return path, kind, seconds, low_y - low_x + 10 * np.log10(scale), float(np.abs(x).max()), float(np.abs(y).max()), seam


def check_audio(rp, source):
    import multiprocessing
    root, sounds = rp / "sounds/kaw", Path(source) / f"src/main/resources/assets/{MOD}/sounds"
    jobs = [(f.relative_to(root).with_suffix("").as_posix(), f, sounds / f.relative_to(root)) for f in sorted(root.rglob("*.ogg"))]
    with multiprocessing.get_context("fork").Pool(int(os.environ.get("KAW_WORKERS", "2"))) as pool:
        rows = pool.map(compare, jobs, 16)
    for path, kind, (old, new), level, peak_old, peak_new, seam in rows:
        if kind != "sound" and abs(old - new) > 0.001 or new > old + 0.05 or new < old * 0.25:
            faults.append(f"Ton {path}: {old:.3f} s -> {new:.3f} s")
        if abs(level) > (2 if kind == "sound" else 1):
            faults.append(f"Ton {path}: Pegel {level:+.1f} dB")
        if peak_new > 1.005 or peak_new < peak_old * 0.5:
            faults.append(f"Ton {path}: Spitze {peak_old:.2f} -> {peak_new:.2f}")
        if seam > 2.5:
            faults.append(f"Ton {path}: Sprung an der Nahtstelle ({seam:.1f}-mal so groß wie sonst)")
    levels = sorted(r[3] for r in rows)
    print(f"Ton: {len(rows)} Dateien verglichen, {sum(r[2][0] for r in rows):.0f} s -> {sum(r[2][1] for r in rows):.0f} s; Pegel unter 9 kHz im Mittel "
          f"{sum(levels) / len(levels):+.2f} dB, zwischen {levels[0]:+.2f} und {levels[-1]:+.2f}; lauteste Spitze {max(r[5] for r in rows):.2f}")


def main():
    a = argparse.ArgumentParser()
    a.add_argument("ziel")
    a.add_argument("--ton", action="store_true", help="Tondateien mit den Originalen vergleichen")
    a.add_argument("--quelle", default=os.environ.get("KAW_JAVA", ""))
    a.add_argument("--still", action="store_true", help="eigene Klänge nennen, die noch niemand spielt")
    a = a.parse_args()
    out = Path(a.ziel)
    bp, rp = out / "bp", out / "rp"
    files = list((rp / "sounds").rglob("*.ogg"))
    known = check_sounds(bp, rp, bool(files))
    particles = check_particles(bp, rp)
    check_names(bp, rp, known, particles)
    fogs = check_fogs(bp, rp)
    if a.ton:
        check_audio(rp, a.quelle)
    faults.extend(check.problems)
    size = sum(f.stat().st_size for f in files) / 1e6
    if size > 45:
        faults.append(f"Klänge zusammen {size:.1f} MB (höchstens 45)")
    print(f"{len(known)} Klangkennungen, {len(files)} Tondateien ({size:.1f} MB), {len(particles)} Teilchen, {len(fogs)} Nebel")
    print(f"{len(faults)} Fehler, {len(hints)} Hinweise")
    for text, n in Counter(faults).most_common(60):
        print(f"  {text}" + (f" ({n} ×)" if n > 1 else ""))
    for text in list(dict.fromkeys(hints))[:40]:
        print(f"      Hinweis: {text}")
    if a.still:
        groups = {}
        for name in silent(bp, rp):
            head, _, rest = name.partition(".")
            who, _, what = rest.partition(".")
            groups.setdefault(f"{head}.{who}", []).append(what or "(selbst)")
        print(f"Noch von niemandem gespielt: {sum(map(len, groups.values()))}")
        for who in sorted(groups):
            print(f"  {who}: {', '.join(groups[who])}")
    sys.exit(1 if faults else 0)


if __name__ == "__main__":
    main()
