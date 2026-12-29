"""Geschichte, Aufträge, Intro, Relikte: liest die Tabellen der Java-Mod und schreibt `scripts/data/story.js` und die Texte dazu.

- Kapitel (`story/Chapter.java`), was der Erzähler sagt (in kurze Zeilen umbrochen, mit Lesedauer), Bosse und wo sie warten
- Aufträge (`quest/QuestTemplate.java`, `QuestTarget.java`) und Questreihen (`QuestChain.java`)
- Zeitplan des Intros (`intro/intro.json`)
- Totems und Äpfel der Macht (`relic/TotemKind.java`, `PowerApple.java`)
- welcher Ort welches Bauwerk ist (`command/KawPlaces.java`)
- die Bilder dazu (storyart.py)"""
from __future__ import annotations

import json
import re

from . import storyart, vanilla
from .common import BEDROCK, MOD
from .javatable import Call, Java, Lambda, Name
from .pictures import Pictures

PACKAGE = "src/main/java/io/github/sirschrolli/kingdomsatwar"
VANILLA_ENTITIES = json.loads((BEDROCK / "tools/kaw/vanilla_ids.json").read_text(encoding="utf-8"))
#: So breit ist eine Zeile des Erzählers (Zeichen): Sie muss auch auf ein Handy passen
ROW = 46


def java(ctx, path: str) -> Java:
    return Java((ctx.main.parents[2] / PACKAGE / path).read_text(encoding="utf-8"))


def text(ctx, node, code: str) -> str:
    """Ein Text der Java-Mod (`{"translate": …, "with": […]}`) als fertiger Satz."""
    if isinstance(node, str):
        return node
    if not isinstance(node, dict):
        return str(node)
    if "translate" not in node:
        return node.get("text", "")
    pattern = ctx.name(node["translate"], code)
    if pattern is None:
        pattern = VANILLA_TEXTS.get(node["translate"], {}).get(code)
    if pattern is None:
        ctx.warn(f"Text fehlt: {node['translate']}")
        return node["translate"]
    args = [text(ctx, a, code) for a in node.get("with", [])]
    pattern = re.sub(r"%(\d+)\$s", lambda m: args[int(m[1]) - 1], pattern)
    for arg in args:
        pattern = pattern.replace("%s", arg, 1)
    return pattern.replace("%%", "%")


def wrap(line: str, rows: int, limit=0) -> list:
    """Bricht einen Satz in höchstens `rows` möglichst gleich lange Zeilen um; ein Gedankenstrich steht nie am Anfang einer Zeile."""
    words = re.sub(r" ([–…]) ", "\u00a0\\1 ", line).split(" ")
    limit = limit or max(1, len(line) // rows)
    while True:
        out, row = [], ""
        for word in words:
            if row and len(row) + 1 + len(word) > limit:
                out.append(row)
                row = word
            else:
                row = f"{row} {word}".strip(" ")
        out.append(row)
        if len(out) <= rows:
            return [r.replace("\u00a0", " ") for r in out]
        limit += 1


def spoken(ctx, key: str, java_key: str, width=ROW) -> int:
    """Übernimmt einen Satz des Erzählers in Zeilen umbrochen – in beiden Sprachen gleich viele, damit der Kasten im Bild gleich hoch ist."""
    both = [ctx.name(java_key), ctx.name(java_key, "en_US")]
    rows = 1
    while any(max(map(len, wrap(line, rows))) > width for line in both):
        rows += 1
    ctx.text(key, *("\n".join((wrap(line, rows) + [""] * rows)[:rows]).rstrip("\n") for line in both))
    return max(map(len, both))


def field_id(value) -> str:
    """`Items.IRON_INGOT` -> minecraft:iron_ingot, `Minerals.SALT.get()` -> kingdomsatwar:salt, `Blocks.WOOL.pick(WHITE)` -> minecraft:white_wool."""
    if isinstance(value, Lambda):
        value = value.body
    if isinstance(value, Call) and value.name == "pick":
        return f"minecraft:{value.args[0].last.lower()}_{value.target.last.lower()}"
    if isinstance(value, Call) and value.name == "get":
        return f"{MOD}:{value.target.last.lower()}"
    if isinstance(value, Name):
        return vanilla.name(f"minecraft:{value.last.lower()}")
    raise ValueError(f"unbekannter Gegenstand: {value}")


def entity_id(name: str) -> str:
    """Kennung eines Wesens in Bedrock („cattle“ -> minecraft:cow)."""
    space, _, short = name.rpartition(":")
    return VANILLA_ENTITIES.get(short) or (f"minecraft:{short}" if space == "minecraft" else f"{MOD}:{short}")


# ---------------------------------------------------------------------------------------------------------------- Geschichte
def chapters(ctx) -> list:
    """Die Kapitel und ihre Ziffern; dazu als `kaw.card.<kapitel>`, was über ihrer Titelkarte steht: „K A P I T E L   I I I“ (wie `ChapterCardOverlay.label`)."""
    found = [[e.args[0], e.args[1]] for e in java(ctx, "story/Chapter.java").enum("Chapter")]
    label = f"chapter.{MOD}.label"
    for name, numeral in found:
        key = {"prolog": f"{label}.prolog", "end": f"{label}.epilog"}.get(name, label)
        ctx.text(f"kaw.card.{name}", *(" ".join(ctx.name(key, code).replace("%s", numeral).upper()) for code in ("de_DE", "en_US")))
    return found


def narration(ctx) -> dict:
    """Jede Zeile des Erzählers: umbrochen als `kaw.narr.<name>`; zurück kommt, wie lange man daran liest (Ticks, wie `StoryNarration`)."""
    times = {}
    start = f"story.{MOD}.narration."
    for key in ctx.java_lang["de_DE"]:
        if key.startswith(start):
            name = key[len(start):]
            times[name] = round(20 * (2 + spoken(ctx, f"kaw.narr.{name}", key) / 14))
    return times


def bosses(ctx) -> tuple[dict, dict]:
    """Die Bosse nach Gruppen, wo sie warten (als Text `kaw.boss.<name>.where`) und welcher Satz des Erzählers zu wem gehört."""
    data = {k: v for k, v in ctx.data("advancement/bestiary").items() if k.startswith("seen_")}
    source = java(ctx, "advancement/BestiaryTab.java")
    groups, lines = {}, {}
    current = {}
    for variable, call in source.statements("bosses", "Tab tab"):
        if isinstance(call, Call) and call.name == "group":
            current[variable] = call.args[0]
            groups[call.args[0]] = []
        elif isinstance(call, Call) and call.name == "faced":
            boss = call.args[1]
            short = boss.split(":")[-1]
            where = data[f"seen_{short}"]["display"]["description"]["with"][0]
            ctx.text(f"kaw.boss.{short}.where", text(ctx, where, "de_DE"), text(ctx, where, "en_US"))
            groups[current[call.args[0].path]].append(entity_id(boss))
    # die Leisten der Bosse heißen anders als ihre Wesen („boss.….fire“ = Pyrrhon): Der Name des Wesens steckt im Namen der Leiste
    told = [k.split(".")[-1][5:] for k in ctx.java_lang["de_DE"] if k.startswith(f"story.{MOD}.narration.boss_")]
    known = {e.split(":")[-1]: e for group in groups.values() for e in group}
    for name in told:
        if name in known or name in ("realm_lord", "wither", "ender_dragon") or name.startswith("ruler_"):      # (ruler_…: die Herrscher der Reiche, realm/lordbar.js)
            lines[name] = name
            continue
        title = ctx.name(f"boss.{MOD}.{name}") or ""
        owners = [e for e in known if (own := ctx.name(f"entity.{MOD}.{e}") or "?") in title or title and title in own]
        if owners:
            lines.setdefault(max(owners, key=lambda e: len(ctx.name(f"entity.{MOD}.{e}"))), name)
        elif not name.startswith("schrolli_"):
            ctx.warn(f"Erzähler: wessen Satz ist boss_{name}?")
    lines["schrolli"] = "schrolli"
    return groups, {f"{'minecraft' if e in ('ender_dragon', 'wither') else MOD}:{e}": f"boss_{line}" for e, line in sorted(lines.items())}


def places(ctx) -> dict:
    """Bauwerk (wie in `place_entered`) -> Name des Orts (`place.kingdomsatwar.…`)."""
    source = java(ctx, "command/KawPlaces.java")
    structures = {}
    for line in re.findall(r'ResourceKey<Structure> (\w+) = ResourceKey\.create\(Registries\.STRUCTURE, KingdomsAtWar\.id\("(\w+)"\)\)',
                           (ctx.main.parents[2] / PACKAGE / "worldgen/lair/ModStructures.java").read_text(encoding="utf-8")):
        structures[line[0]] = line[1]
    found = {}
    for call in source.calls("siteKind"):
        kind = next((a for a in call.args if isinstance(a, Name) and a.path.startswith("SiteKind.")), None)
        if kind:
            found[kind.last.lower()] = call.args[0]
    for match in re.findall(r'new Site\("(\w+)", [\w.]+, ModStructures\.(\w+)', source.text):
        if match[1] in structures:
            found[structures[match[1]]] = match[0]
        elif match[1] == "site":
            found["error_zone"] = "fehlerzone"
    for kind, place in re.findall(r'shadowSite\("(\w+)", ShadowSiteStructure\.Kind\.(\w+)', source.text):
        found[{"TEMPLE": "moon_temple", "MINE": "crystal_mine", "RUIN": "old_world_ruin"}.get(place, place.lower())] = kind
    for file in sorted((ctx.main.parents[2] / PACKAGE / "worldgen/site").glob("*.java")):
        for kind, place in re.findall(r'new Wonders\.Wonder\(SiteKind\.(\w+),\s*"(\w+)"', file.read_text(encoding="utf-8")):
            found[kind.lower()] = place
    for element, place in (("fire", "vulkankrater"), ("ice", "gletscherkessel"), ("lightning", "sturmgipfel"), ("nature", "uralter_hain"), ("earth", "felsschlucht"),
                           ("water", "versunkene_grotte")):
        found[f"{element}_dragon_lair"] = place
    for element, place in (("fire", "feuer"), ("ice", "eis"), ("lightning", "blitz"), ("nature", "natur"), ("earth", "erde"), ("water", "wasser")):
        found[f"{element}_mage_tower"] = f"magierturm_{place}"
    for style, place in (("clay", "lehmdorf"), ("nordic", "nordisches_dorf"), ("stilt", "pfahldorf"), ("timber", "fachwerkdorf"), ("vampire", "vampirdorf")):
        found[f"village_{style}"] = place
    # Die drei Lichtungen im Feenreich heißen in Java nur in ihrem Merkmal so
    found |= {"mondhain": "mondhain", "moonstone_quarry": "mondsteinbruch", "mystik_stage": "zauberbuehne"}
    for structure, place in list(found.items()):
        if ctx.name(f"place.{MOD}.{place}") is None:
            ctx.warn(f"Ort ohne Namen: {structure} = {place}")
            del found[structure]
    return dict(sorted(found.items()))


# ---------------------------------------------------------------------------------------------------------------- Aufträge
#: Merkmale, nach denen ein Auftrag fragt („beliebige Stämme“)
TAGS = {"ItemTags.LOGS": "minecraft:logs", "ItemTags.WOOL": "minecraft:wool"}


def kinds_in(criterion: dict) -> list:
    """Alle Wesen, die eine Bedingung nennt."""
    return re.findall(r'"minecraft:entity_type": "([\w:]+)"', json.dumps(criterion))


def quests(ctx) -> dict:
    targets = {}
    for entry in java(ctx, "quest/QuestTarget.java").enum("QuestTarget"):
        world = entry.args[1]
        targets[entry.name] = [entry.args[0], {"OVERWORLD": "minecraft:overworld", "NETHER": "minecraft:nether", "END": "minecraft:the_end", "SHADOW_WORLD": f"{MOD}:shadow_world",
                                               "FAE_REALM": f"{MOD}:fae_realm", "THE_VOID": f"{MOD}:the_void", "THE_ABYSS": f"{MOD}:the_abyss",
                                               "LEVEL": f"{MOD}:urmeer"}[world.last] if world else None, field_id(entry.args[2])]
    templates = []
    for entry in java(ctx, "quest/QuestTemplate.java").enum("QuestTemplate"):
        name, tier, item, tag, target, low, high = entry.args
        templates.append([name, tier, field_id(item) if item else None, TAGS[tag.path] if tag else None, targets[target.last][0] if target else None, low, high])
    chains = []
    for entry in java(ctx, "quest/QuestChain.java").enum("QuestChain"):
        name, tier, icon, coins, experience, reputation, bonus, parts = entry.args
        steps = []
        for part in parts:
            kind, a = part.name, part.args
            step = {"id": a[0], "kind": kind}
            if kind in ("site", "gang"):
                step.update(amount=1, coins=a[1], xp=a[2])
            elif kind == "bring":
                step.update(item=field_id(a[1]), amount=a[2], coins=a[3], xp=a[4])
            elif kind == "hunt":
                step.update(target=targets[a[1].last][0], amount=a[2], coins=a[3], xp=a[4])
            elif kind == "slay":
                step.update(foe=entity_id(a[1].body.target.last.lower()), lair=a[2], amount=1, coins=a[3], xp=a[4])
            else:
                step.update(amount=1, coins=0, xp=0)
            steps.append(step)
        chains.append({"id": name, "tier": tier, "icon": field_id(icon), "coins": coins, "xp": experience, "reputation": reputation, "bonus": bonus, "steps": steps})
    source = java(ctx, "quest/Quests.java").text
    numbers = {name: [float(x.rstrip("f")) if "." in x else int(x) for x in re.findall(r"[\d.]+f?", re.search(rf"{name} = \{{([^}}]*)\}}", source)[1])]
               for name in ("COINS", "EXPERIENCE", "REPUTATION", "BONUS_CHANCE")}
    # die Mini-Bosse nennt der Fortschritt, der sie alle verlangt
    keepers = [entity_id(name) for criterion in ctx.data("advancement/bosses")["miniboss_all"]["criteria"].values() for name in kinds_in(criterion)]
    return {"minibosses": keepers, "targets": {v[0]: v[1:] for v in targets.values()}, "templates": templates, "chains": chains, "coins": numbers["COINS"], "xp": numbers["EXPERIENCE"],
            "reputation": numbers["REPUTATION"], "bonus": numbers["BONUS_CHANCE"]}


def quest_icons(ctx, quests: dict) -> dict:
    """Ware oder Beute -> Bild für die Auftragstafel."""
    pictures = Pictures(ctx)
    found = {item: item for item in (t[2] for t in quests["templates"]) if item}
    found |= {name: icon for name, (_, icon) in quests["targets"].items()} | {"minecraft:logs": "minecraft:oak_log", "minecraft:wool": "minecraft:white_wool"}
    return {name: "textures/" + pictures.path(icon) for name, icon in found.items()}


def jewels(ctx) -> list:
    """Schmuck von der Werkbank: Nur ihn gibt die Gilde als Geschenk (nichts aus Truhen, Dungeons oder von Bossen)."""
    source = java(ctx, "accessory/Accessory.java")
    begin, end = source.body("origin")
    dungeon = {t[1] for t in source.tokens[begin:end] if t[0] == "word" and t[1].isupper()}
    found = []
    for e in source.enum("Accessory"):
        origin = e.args[3].last if len(e.args) > 3 and isinstance(e.args[3], Name) else ""
        if origin not in ("CRAFTED", "FOUND", "BOSS", "RELIC", "DUNGEON", "TRADED", "BOUGHT"):
            origin = "DUNGEON" if e.name in dungeon else "RELIC" if e.args[2].last == "EPIC" else "CRAFTED"
        if origin == "CRAFTED":
            found.append(f"{MOD}:{e.args[0]}")
    return found


# ---------------------------------------------------------------------------------------------------------------- Relikte
def effects(source: Java, method: str) -> dict:
    """`case EMBER -> List.of(effect(MobEffects.X, Sekunden, Stufe), …)` je Konstante."""
    begin, end = source.body(method)
    found, current = {}, None
    i = begin
    while i < end:
        word = source.tokens[i][1]
        if word == "case":
            current = found.setdefault(source.tokens[i + 1][1].lower(), [])
        elif word == "effect" and source.tokens[i + 1][1] == "(" and current is not None:
            from .javatable import Reader
            args, i = Reader(source, i + 1).arguments()
            own = args[0].path.startswith("ModEffects")
            current.append([("" if not own else f"{MOD}:") + args[0].last.lower(), args[1], args[2]])
            continue
        i += 1
    return found


def relics(ctx) -> dict:
    kinds = java(ctx, "relic/TotemKind.java")
    given = effects(kinds, "reviveEffects")
    totems = {e.args[0]: {"health": e.args[1], "charges": e.args[2], "color": e.args[3], "effects": given[e.args[0]]} for e in kinds.enum("TotemKind")}
    source = java(ctx, "relic/PowerApple.java")
    eaten = effects(source, "effects")
    apples = {e.args[0]: {"color": e.args[1], "effects": eaten[e.name.lower()]} for e in source.enum("PowerApple")}
    return {"totems": totems, "apples": apples}


# ---------------------------------------------------------------------------------------------------------------- Intro
def intro(ctx) -> dict:
    """Die Zeiten des Intros (Sekunden). Untertitel stehen auf dem Server für alle gleich lang: so lange wie in der langsameren Sprache."""
    data = json.loads(ctx.source(f"assets/{MOD}/intro/intro.json").read_text(encoding="utf-8"))
    both = [data["languages"][code]["lines"] for code in ("de_de", "en_us")]
    lines = []
    for i, (de, en) in enumerate(zip(*both), 1):
        spoken(ctx, f"kaw.intro.{i}", de["key"], 52)
        lines.append([de["start"], round(max(de["duration"], en["duration"]), 2)])
    return {"length": data["length"], "title": data["title_card_start"], "lines": lines, "sections": {s["name"]: s["start"] for s in data["sections"]}, "finale": data["finale"]}


# ---------------------------------------------------------------------------------------------------------------- Vanilla-Namen
#: Namen von Minecraft, die in Texten der Mod vorkommen (Übersetzungen des Projekts, nicht aus dem Spiel)
VANILLA_TEXTS: dict = {}


def run(ctx) -> None:
    storyart.run(ctx)
    groups, lines = bosses(ctx)
    given = quests(ctx)
    story = {"chapters": chapters(ctx), "lines": narration(ctx), "bosses": groups, "bossLines": lines, "places": places(ctx), "quests": given, "questIcons": quest_icons(ctx, given), "jewels": jewels(ctx),
             "relics": relics(ctx), "intro": intro(ctx)}
    ctx.write("bp", "scripts/data/story.js", "// Umgewandelt aus der Java-Mod (tools/kaw/story.py) – nicht von Hand ändern.\nexport const STORY = "
              + json.dumps(story, ensure_ascii=False, separators=(",", ":")) + ";\n")
    ctx.report(f"{len(story['chapters'])} Kapitel, {len(story['lines'])} Zeilen des Erzählers, {sum(map(len, groups.values()))} Bosse, {len(story['places'])} Orte, "
               f"{len(story['quests']['templates'])} Aufträge, {len(story['quests']['chains'])} Questreihen, {len(story['jewels'])} Schmuckstücke")
