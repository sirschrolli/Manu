"""Klänge: alle Ereignisse aus assets/kingdomsatwar/sounds.json der Java-Mod als sound_definitions, dazu die Klangdateien (klein gerechnet von
audio.py), die Stimmen der Wesen (rp/sounds.json) und die Tabellen für core/sounds.js und core/body.js.

- „kingdomsatwar:entity.fire_dragon.roar“ heißt in Bedrock `kaw.entity.fire_dragon.roar`, die Datei liegt unter `sounds/kaw/…`.
- Verweist die Java-Mod auf eine Klangdatei von Minecraft, verweist die Bedrock-Fassung auf dieselbe Datei im Spiel (vanillasounds.py).
- Reichweite: In Java hört man einen Klang 16 Blöcke weit, mal seine Lautstärke. In Bedrock steht sie als `max_distance` in der Definition; abspielen
  muss man ihn dann mit der Lautstärke `Reichweite / 16`, sonst schickt der Server ihn nicht so weit (das macht `sound()` in core/fx.js).
- Laden: Was hier steht, packt das Gerät beim ersten Abspielen ganz aus und behält es – ein langer Klang ist dann ein Ruck. Darum spielt das Spiel alles ab
  STREAM Sekunden unterwegs von der Platte (`stream`), wie Mojang es bei seinen Umgebungsschleifen und der Musik macht, und jeder Laut hat nur wenige
  Spielarten. (tools/check.py prüft das am fertigen Paket.)"""
import json

from . import audio, music, vanillasounds, voices
from .common import BEDROCK, MOD
from .javacode import JavaCode

#: Sprüche der Soldaten: Seit 0.79 schweigen die Truppen (Einstellung soldierVoices, ab Werk aus) – in Bedrock gibt es sie nicht
SILENT = ("voice.soldier.",)
#: Höchstens so viele Spielarten je Laut (nur eigene Dateien; auf Dateien von Minecraft zu verweisen kostet nichts). Jede ist beim ersten Mal ein neuer Klang
#: für das Gerät; die Tonhöhe schwankt ohnehin bei jedem Abspielen. Was Wesen ständig von sich geben, darf eine mehr haben.
VARIANTS, CHATTER = 2, 3
#: Ab so vielen Sekunden wird gestreamt
STREAM = 3.0
#: Wem ein Laut gehört, wenn es kein Wesen dieses Namens gibt
CATEGORY = {"dragon": "neutral", "soldier": "neutral", "human_male": "neutral", "human_female": "neutral", "goblin": "neutral", "nyxar": "hostile", "bandit": "hostile", "wild_hunt": "hostile",
            "mirror_image": "hostile", "schrolli": "hostile"}
FARTHEST = 160


def category(ctx, event: str) -> str:
    kind = event.split(".")[0]
    if kind == "music" or kind == "intro":
        return "music"
    if kind == "ambient":
        return "ambient"
    if kind == "block":
        return "block"
    if kind in ("item", "hero"):
        return "player"
    if kind == "boss":
        return "hostile"
    name = event.split(".")[1]
    if name in CATEGORY:
        return CATEGORY[name]
    entity = ctx.entities.get(f"{MOD}:{name}")
    if entity is None:
        return "hostile" if name.endswith(("_dragon", "_mage")) else "neutral"
    return "hostile" if entity.get("category") == "MONSTER" or "Enemy" in entity.get("interfaces", []) else "neutral"


def pick(files: list, event: str) -> list:
    """Höchstens VARIANTS eigene Dateien, gleichmäßig über die Liste verteilt (Nachbarn ähneln sich oft)."""
    most = CHATTER if event.endswith(".ambient") else VARIANTS
    if len(files) <= most:
        return files
    return [files[round(i * (len(files) - 1) / (most - 1))] for i in range(most)]


def streaming(ctx, path: str, flat: bool) -> dict:
    """Lange Klänge kommen von der Platte statt in den Speicher. Eine Schleife oder ein Musikstück läuft nie zweimal zugleich (sie überblenden nur mit anderen),
    ein Schrei schon: Zwei Drachen dürfen zugleich brüllen."""
    source = ctx.source(f"assets/{MOD}/sounds/{path}.ogg")
    if source is None:
        return {}
    return {"stream": True, "allow_concurrent_streaming": not flat} if flat or audio.length(source.read_bytes())[0] >= STREAM else {}


def definitions(ctx, loudness: dict):
    """Liest sounds.json; gibt (Name -> Reichweite, benutzte Klangdateien) zurück und trägt die Definitionen ein."""
    source = json.loads(ctx.source(f"assets/{MOD}/sounds.json").read_text(encoding="utf-8"))
    ranges, wanted = {}, []
    for event, java in source.items():
        if event.startswith(SILENT):
            continue
        entries = [{"name": s} if isinstance(s, str) else dict(s) for s in java["sounds"]]
        own = pick([e for e in entries if e["name"].startswith(MOD + ":")], event)
        kind = event.split(".")[0]
        far = max(e.get("attenuation_distance", 16) for e in entries)
        reach = min(FARTHEST, round(max(far, 16 * min(loudness.get(f"{MOD}:{event}", 1), 6))))
        flat = kind in ("music", "intro") or event.startswith("ambient.bed.")
        sounds = []
        for entry in entries:
            if entry["name"].startswith(MOD + ":"):
                if entry not in own:
                    continue
                path = entry["name"].split(":", 1)[1]
                wanted.append(path)
                sound = {"name": f"sounds/kaw/{path}", **streaming(ctx, path, flat)}
            else:
                path = vanillasounds.file(entry["name"].split(":", 1)[-1])
                if path is None:
                    ctx.warn(f"{event}: Klang von Minecraft ohne Gegenstück: {entry['name']}")
                    continue
                sound = {"name": path}
            for key in ("volume", "pitch", "weight"):
                if entry.get(key, 1) != 1:
                    sound[key] = entry[key]
            if flat:
                sound["is3D"] = False
            sounds.append(sound)
        if not sounds:
            ctx.warn(f"{event}: kein Klang übrig")
            continue
        # Auf Geräten mit wenig Speicher lädt das Spiel nur, was hier steht: von jedem Laut einer, die Klangteppiche gar nicht
        if not event.startswith("ambient."):
            sounds[0]["load_on_low_memory"] = True
        definition = {"category": category(ctx, event), "sounds": sounds}
        if not flat:
            definition["max_distance"] = reach
            ranges[event] = reach
        else:
            ranges[event] = 0
        if java.get("subtitle"):
            definition["subtitle"] = java["subtitle"]
        ctx.sound_definitions["kaw." + event] = definition
    return ranges, wanted


def table(ranges: dict) -> str:
    """Reichweiten als kurze Tabelle: { "entity.fire_dragon": "hurt 32 roar 96", … }"""
    groups = {}
    for event, reach in ranges.items():
        head, _, tail = event.rpartition(".")
        groups.setdefault(head, []).append(f"{tail} {reach}")
    return json.dumps({k: " ".join(v) for k, v in groups.items()}, separators=(",", ":"))


def vanilla_table(java: JavaCode, ctx, own) -> dict:
    """Alle Klänge von Minecraft, die der Java-Quelltext, ein Wesen oder eines unserer Scripts nennt -> Kennung in Bedrock (die feste Tabelle ganz, damit
    auch künftige Aufrufe passen)."""
    names = {java.vanilla_name(c) for c in vanillasounds.used(java.base)}
    names |= {n for n in vanillasounds.in_scripts(BEDROCK / "bp/scripts") if n not in own and not any(e.startswith(n + ".") for e in own) and n not in vanillasounds.names()}
    for entity in ctx.entities.values():
        names |= {s.split(":", 1)[1] for s in (entity.get("sounds") or {}).values() if s and s.startswith("minecraft:")}
    names |= set(vanillasounds.EXACT)
    found = {n: vanillasounds.bedrock(n) for n in sorted(names)}
    for n in [n for n, v in found.items() if v is None]:
        if "." in n:
            ctx.warn(f"Klang von Minecraft ohne Gegenstück: {n}")
        del found[n]
    return found


def run(ctx):
    java = JavaCode(ctx.main.parents[2])
    ranges, wanted = definitions(ctx, java.loudness)
    ctx.write("bp", "scripts/data/sounds.js", "// Erzeugt von tools/kaw/sounds.py: eigene Klänge mit ihrer Reichweite in Blöcken (0: überall gleich laut) und die Klänge von Minecraft,\n"
              "// Kennung der Java-Fassung -> Kennung in Bedrock („“: dort stumm).\n"
              f"export const OWN = {table(ranges)};\nexport const VANILLA = {json.dumps(vanilla_table(java, ctx, ranges), separators=(',', ':'))};\n"
              f"export const CONSTANTS = {json.dumps(vanillasounds.CONSTANTS, separators=(',', ':'))};\n")
    voices.run(ctx, java, ranges)
    music.run(ctx, java, ranges)
    if ctx.with_sound:
        size = audio.convert(ctx, wanted)
        ctx.report(f"{len(wanted)} Klangdateien, {size / 1e6:.1f} MB")
    ctx.report(f"{len(ranges)} Klänge")
