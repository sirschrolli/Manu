"""Kampfstile der Monster: liest aus dem Java-Quelltext, wer welche Künste beherrscht und mit welchen Zahlen – nichts davon ist abgeschrieben.

  entity/combat/Family.java, MoveKind.java, Temper.java, moves/*.java   -> scripts/data/combat.js (Familien, Künste, Temperamente)
  entity/dungeon/monster/*.java                                         -> dieselbe Datei (Künste der Verlies-Monster)
  export/werte (Klassen und Werte aller Wesen)                          -> welche Klasse welches Wesen ist, Leben und Schaden
  client/combat/CombatPoses.java                                        -> rp/animations/combat.animation.json (Haltungen der Vorwarnung)

Die Künste selbst stehen in scripts/mobs/moves; sie holen sich Fristen, Reichweiten und Stärken aus den Daten."""
import json
import math
import re
from pathlib import Path

from . import combat_fx, combat_poses
from .entity_minds import BOSSES

PACKAGE = "src/main/java/io/github/sirschrolli/kingdomsatwar/"
WORD = re.compile(r"[A-Za-z_][A-Za-z_0-9]*")


def strip(text):
    """Java ohne Kommentare."""
    text = re.sub(r"/\*.*?\*/", " ", text, flags=re.S)
    return re.sub(r"//[^\n]*", " ", text)


def block(text, start):
    """Der Inhalt der geschweiften Klammer, die ab `start` als Nächstes aufgeht."""
    begin = text.index("{", start)
    depth = 0
    for i in range(begin, len(text)):
        if text[i] == "{":
            depth += 1
        elif text[i] == "}":
            depth -= 1
            if depth == 0:
                return text[begin + 1:i]
    raise ValueError("Klammer nicht geschlossen")


def split(text):
    """Teilt eine Argumentliste an den Kommas der obersten Ebene."""
    parts, depth, last = [], 0, 0
    for i, c in enumerate(text):
        if c in "([{":
            depth += 1
        elif c in ")]}":
            depth -= 1
        elif c == "," and depth == 0:
            parts.append(text[last:i].strip())
            last = i + 1
    parts.append(text[last:].strip())
    return [p for p in parts if p]


def call(text, start):
    """Argumente eines Aufrufs, dessen Klammer ab `start` aufgeht."""
    begin = text.index("(", start)
    depth = 0
    for i in range(begin, len(text)):
        depth += text[i] == "("
        depth -= text[i] == ")"
        if depth == 0:
            return split(text[begin + 1:i])
    raise ValueError("Klammer nicht geschlossen")


def number(text, constants):
    """Eine Zahl, ein Name aus den Konstanten der Klasse oder eine einfache Rechnung daraus."""
    text = re.sub(r"(?<=\d)[fFdDL]\b", "", text.strip())
    text = re.sub(r"\((?:float|int|double)\)", "", text)
    names = {m[0] for m in WORD.finditer(text)}
    if not names <= set(constants):
        return None
    try:
        value = eval(text, {"__builtins__": {}}, dict(constants))  # nur Zahlen, Konstanten und Rechenzeichen
    except Exception:
        return None
    return round(value, 5) if isinstance(value, float) else value


def constants(body):
    found = {}
    for m in re.finditer(r"static final (?:int|double|float|long)\s+([A-Z_0-9]+)\s*=\s*([^;]+);", body):
        value = number(m[2], found)
        if value is not None:
            found[m[1]] = value
    return found


def method(body, name):
    m = re.search(r"\b" + name + r"\s*\([^)]*\)\s*\{", body)
    return block(body, m.start()) if m else None


def families(text):
    return re.findall(r"Family\.([A-Z]+)", text)


def by_family(text, names, helpers):
    """„f.family == Family.A || … ? x : y“ -> {"": y, "A": x}; ein einzelner Wert -> {"": x}. `helpers`: eigene Prüfungen (flanker)."""
    m = re.match(r"(.+?)\?(.+):(.+)$", text, re.S)
    if not m:
        value = number(text, names)
        return None if value is None else {"": value}
    who = families(m[1]) or [f for h, fs in helpers.items() if h + "(" in m[1] for f in fs]
    yes, no = number(m[2], names), number(m[3], names)
    if not who or yes is None or no is None:
        return None
    return {"": no, **{f: yes for f in who}}


def flat(values):
    return values[""] if len(values) == 1 else values


def reach(text, names, helpers):
    """Abstände, in denen eine Kunst geht: [von, bis] oder je Familie."""
    local = {}
    for m in re.finditer(r"double (\w+)\s*=\s*([^;]+);", text):
        value = by_family(m[2], names, helpers)
        if value:
            local[m[1]] = value

    def span(part):
        low, high = {"": 0}, {"": 999}
        for m in re.finditer(r"dist\s*(>=|<=)\s*([\w.]+)", part):
            value = local.get(m[2]) or {"": number(m[2], names)}
            if m[1] == ">=":
                low = value
            else:
                high = value
        return {f: [low.get(f, low[""]), high.get(f, high[""])] for f in {*low, *high}}
    returned = re.findall(r"return\s+([^;]+);", text)[-1]
    m = re.match(r"(\w+)\(f\)\s*\?(.+?):(.+)$", returned, re.S)
    if m and m[1] in helpers:
        return {"": span(m[3])[""], **{f: span(m[2])[""] for f in helpers[m[1]]}}
    return span(returned)


def effects(body, names):
    """Zustände, die eine Kunst zufügt: Name -> [Ticks, Stufe] (die erste Nennung gilt)."""
    found = {}
    for m in re.finditer(r"new MobEffectInstance\((?:MobEffects|ModEffects)\.([A-Z_]+)", body):
        args = call(body, m.start())
        ticks, stage = number(args[1], names) if len(args) > 1 else None, number(args[2], names) if len(args) > 2 else 0
        if ticks is not None:
            found.setdefault(m[1].lower(), [ticks, stage or 0])
    return found


def performed(source):
    """Die Attacken der Zombies: Wann darin etwas geschieht, sagt ihre Bewegung („ZombieClip.GALLE.first("spit")“, „this.clip().length()“) – hier stehen dafür schon die Zahlen."""
    clips = {}
    for m in re.finditer(r"^\s*([A-Z_0-9]+)\(([\d.]+)F, (?:true|false), [\d.]+F, Map\.of\((.*?)\), new float", strip(source("entity/creature/zombie/ZombieClip.java")), re.M):
        clips[m[1]] = (math.ceil(float(m[2])), {k: round(float(v.split("F")[0])) for k, v in re.findall(r'"(\w+)", new float\[\] \{([^}]*)\}', m[3])})
    text = strip(source("entity/combat/moves/ZombieMoves.java"))
    out = {}
    for m in re.finditer(r"static final class (\w+) extends Performed", text):
        body = block(text, m.start())
        body = re.sub(r'ZombieClip\.([A-Z_]+)\.first\("(\w+)"\)', lambda c: str(clips[c[1]][1].get(c[2], clips[c[1]][0])), body)
        body = body.replace("this.clip().length()", str(clips[re.search(r"return ZombieClip\.([A-Z_]+);", body)[1]][0]))
        out[f"ZombieMoves.{m[1]}"] = re.sub(r"RANGE \+ ([\d.]+)", lambda c: str(constants(body)["RANGE"] + float(c[1])), body)
    return out


def moves(source):
    """Alle Künste mit ihren Zahlen, Schlüssel wie in MoveKind."""
    kinds = strip(source("entity/combat/MoveKind.java"))
    bodies = {}
    for group in ("Melee", "Ranged", "Special"):
        text = strip(source(f"entity/combat/moves/{group}Moves.java"))
        for m in re.finditer(r"static final class (\w+) extends Move", text):
            bodies[f"{group}Moves.{m[1]}"] = block(text, m.start())
    bodies |= performed(source)
    base = strip(source("entity/combat/Move.java"))
    usual = {"windup": int(re.search(r"return (\d+);", method(base, "windup"))[1]), "recover": int(re.search(r"return (\d+);", method(base, "recover"))[1]),
             "cooldown": [int(x) for x in re.search(r"return (\d+) \+ random\.nextInt\((\d+)\)", method(base, "cooldown")).groups()]}
    out = {}
    for m in re.finditer(r"^\s*([A-Z_]+)\(\"([^\"]+)\", (true|false), (true|false), Pose\.(\w+), (\w+\.\w+)::new\)", kinds, re.M):
        body = bodies[m[6]]
        names = constants(body)
        helpers = {}
        for h in re.finditer(r"boolean (\w+)\(Fight f\)\s*\{", body):
            helpers[h[1]] = families(block(body, h.start()))
        entry = {"title": m[2], "control": m[3] == "true", "root": m[4] == "true", "pose": m[5]}
        text = method(body, "windup")
        entry["windup"] = flat(by_family(re.search(r"return ([^;]+);", text)[1], names, helpers)) if text else usual["windup"]
        text = method(body, "recover")
        entry["recover"] = usual["recover"]
        if text:
            special = re.search(r"f\.n == -?\d+ \? (\d+) : (\d+)", text)
            entry["recover"] = [int(special[2]), int(special[1])] if special else number(re.search(r"return ([^;]+);", text)[1], names)
        text = method(body, "cooldown")
        entry["cooldown"] = [int(x) for x in re.search(r"return (\d+) \+ random\.nextInt\((\d+)\)", text).groups()] if text else usual["cooldown"]
        ready = method(body, "ready")
        entry["reach"] = flat(reach(ready, names, helpers))
        entry["ground"], entry["sight"] = "onGround()" in ready or "able(f)" in ready, "sees(" in ready or "able(f)" in ready
        level = re.search(r"Math\.abs\([^)]*\)[^)]*\)\s*<\s*([\d.]+)", ready)
        if level:
            entry["level"] = float(level[1])
        for flag, sign in (("big", "Family.big("), ("calm", "calm(")):
            if sign in ready:
                entry[flag] = True
        text = method(body, "tracks")
        if text:
            entry["tracks"] = text.strip()[len("return "):].rstrip(";").strip()
        hits = [[number(x, names) for x in call(body, h.start())[1:]] for h in re.finditer(r"f\.strike\(", body)]
        if hits:
            entry["strike"] = hits[0]
        shoves = [[number(x, names) for x in call(body, h.start())[1:]] for h in re.finditer(r"f\.knock\(", body)]
        if shoves:
            entry["knock"] = shoves[0]
        entry["num"] = {k: v for k, v in names.items()}
        found = effects(body, names)
        if found:
            entry["effects"] = found
        out[m[1]] = entry
    # „t < windup - 4“ und Ähnliches: ab wann die Richtung feststeht, als Abstand zum Ende der Vorwarnung
    for entry in out.values():
        text = entry.pop("tracks", None)
        if text is None:
            continue
        names = {**entry["num"], "windup": 0}
        m = re.match(r"t < (.+)$", re.sub(r"this\.windup\(f\)", "windup", text))
        if "windup" in m[1] or "WINDUP" in m[1]:
            entry["lock"] = -number(m[1].replace("WINDUP", "0"), names)
        else:
            entry["lock"] = entry["windup"] - number(m[1], names)
    return out


def family_table(source):
    text = strip(source("entity/combat/Family.java"))
    table, color, own = {}, {}, False
    for m in re.finditer(r"^\s*([A-Z]+)\(0x([0-9A-Fa-f]+), Kind\.(\w+), List\.of\(([^)]*)\)\)", text, re.M):
        own = own or m[1] == "WERWOLF"
        table[m[1]] = {"color": int(m[2], 16), "kind": m[3], "pool": split(m[4]), "own": own}
    for m in re.finditer(r"RANGED_(\w+) = List\.of\(([^)]*)\)", text):
        table[m[1]]["ranged"] = split(m[2])
    order = []
    for m in re.finditer(r"if \(((?:\s*(?:\|\|)?\s*mob instanceof [\w.]+)+)\)\s*\{\s*return (\w+);", method(text, "of")):
        order.append(([x.split(".")[-1] for x in re.findall(r"instanceof ([\w.]+)", m[1])], None if m[2] == "null" else m[2]))
    always = re.search(r"case ([A-Z, ]+) -> true", method(text, "ranged"))
    archers = re.findall(r"[A-Z]+", always[1])
    pace = re.findall(r"instanceof (\w+)", method(text, "ownPace"))
    return table, order, archers, pace


def tempers(source):
    text = strip(source("entity/combat/Temper.java"))
    weights = {m[1]: int(m[2]) for m in re.finditer(r"^\s*([A-Z]+)\((\d+)\)", text, re.M)}
    tempo = {m[1]: float(m[2]) for m in re.finditer(r"case ([A-Z]+) -> ([\d.]+)f", text)}
    fight = constants(strip(source("entity/combat/Fight.java")))
    combat = constants(strip(source("entity/combat/Combat.java")))
    return {k: [w, tempo[k]] for k, w in weights.items()}, {**{k: fight[k] for k in ("FRENZY_AT", "FRENZY_SPEED_BONUS", "FRENZY_DAMAGE_BONUS", "FIRST_DELAY")}, **{k: combat[k] for k in ("GUARD_BLOCK", "GUARD_ANGLE")}}


#: Was eine Waffe von Minecraft in der Hand eines Monsters dazugibt (Java-Fassung)
WEAPONS = {"wooden_sword": 3, "stone_sword": 4, "golden_sword": 3, "iron_sword": 5, "diamond_sword": 6, "stone_axe": 8, "iron_axe": 8, "golden_axe": 6, "mace": 5, "iron_spear": 2, "trident": 8}


def weapon(ctx, v):
    """Angriffsschaden der Waffe, die ein Wesen trägt."""
    item = v.get("equipment", {}).get("mainhand", "")
    if item.startswith("minecraft:"):
        return WEAPONS.get(item.split(":")[1], 0)
    for change in ctx.items.get(item, {}).get("components", {}).get("minecraft:attribute_modifiers", []):
        if "attack_damage" in str(change.get("type", change.get("attribute", ""))):
            return change.get("amount", 0)
    return 0


#: Dieselben Waffen in Bedrock (dort zählt der Schaden der Waffe anders)
BEDROCK_WEAPONS = {"iron_axe": 5, "iron_sword": 6, "stone_sword": 5, "golden_sword": 4, "golden_axe": 3, "mace": 6}


def bodies(ctx, enemies):
    """Ergänzt das Verhalten der eigenen Monster: Sie wittern doppelt so weit wie ihr Grundwert (höchstens 48 Blöcke), und der gewöhnliche Hieb mit
    Waffe richtet so viel an wie in Java. Beides wird aus den Java-Werten gerechnet – ein zweiter Lauf über dasselbe Paket ändert nichts."""
    count = 0
    for full, v in ctx.entities.items():
        name = full.split(":")[1]
        file = ctx.bp / f"entities/{name}.json"
        if full not in enemies or not file.exists():
            continue
        entity = json.loads(file.read_text(encoding="utf-8"))
        parts = entity["minecraft:entity"]["components"]
        base = v["attributes"].get("minecraft:follow_range", 16)
        far = max(16, min(48, base * 2)) if base < 48 else base
        parts["minecraft:follow_range"] = {"value": far, "max": far}
        search = parts.get("minecraft:behavior.nearest_attackable_target")
        if search:
            search["within_radius"] = far
            for entry in search["entity_types"]:
                if "kaw_dim" not in json.dumps(entry):          # (wer im Dämmer steht, wird später bemerkt: magic.py legt das nach uns fest)
                    entry["max_dist"] = far
        held = v.get("equipment", {}).get("mainhand", "")
        if held and "minecraft:attack" in parts:
            item = ctx.bp / f"items/{held.split(':')[1]}.json"
            extra = BEDROCK_WEAPONS.get(held.split(":")[1], 0) if held.startswith("minecraft:") else \
                json.loads(item.read_text(encoding="utf-8"))["minecraft:item"]["components"].get("minecraft:damage", {}).get("value", 0) if item.exists() else 0
            parts["minecraft:attack"]["damage"] = max(0, enemies[full][1] - extra)
        ctx.rewrite("bp", f"entities/{name}.json", entity)
        count += 1
    return count


def armor(ctx, ids):
    """Rüstung der eigenen Wesen: [Punkte, Härte]. Ohne die Soldaten, Krieger der Reiche, Turnierritter und Bosse: Die rechnen in ihren eigenen Gerüsten damit."""
    others = ("SoldierEntity", "RealmWarriorEntity", "DragonBossEntity", "MageBossEntity", "TourneyKnight")
    out = {}
    for full, v in ctx.entities.items():
        name, points = full.split(":")[1], v.get("attributes", {}).get("minecraft:armor", 0)
        if points and name not in ids and name not in BOSSES - {"wild_huntsman"} and not any(part in " ".join(v.get("class", [])) for part in others):
            out[full] = [points, v["attributes"].get("minecraft:armor_toughness", 0)]
    return out


def firm(ctx, bedrock):
    """Standfestigkeit aller Wesen (KNOCKBACK_RESISTANCE, 0 bis 1), auch der von Minecraft: So viel kürzen sie die Züge und Stöße, die das Script selbst rechnet."""
    values = {bedrock(full.split(":")[1]): v.get("attributes", {}).get("minecraft:knockback_resistance", 0) for full, v in ctx.entities.items()}
    return {full: round(value, 3) for full, value in values.items() if value}


def simple(chain):
    return [c.split(".")[-1] for c in chain]


def skills(source, names, entities, warn):
    """Künste der Verlies-Monster: die SKILLS-Listen ihrer Klassen (Name, Abklingzeit, von, bis, Vorwarnung, Erholung, Sicht, fest)."""
    out = {}
    for name in names:
        java = entities[f"kingdomsatwar:{name}"]["class"][0].split(".")[-1]
        text = source(f"entity/dungeon/monster/{java}.java", None)
        if text is None:
            continue
        text = strip(text)
        found = constants(text)
        rows = []
        for m in re.finditer(r"new Skill(?:<[^>]*>)?\(", text):
            args = call(text, m.start())
            values = [number(a, found) for a in args[1:6]]
            if None in values:
                warn(f"Kunst {java} {args[0]}: {args[1:6]}")
                continue
            rows.append({"name": args[0].strip('"').split(".")[-1], "cooldown": values[0], "reach": [values[1], values[2]], "windup": values[3], "recover": values[4],
                         "sight": args[6] == "true", "root": args[7] == "true"})
        out[name] = {"skills": rows, "num": found}
    return out


def run(ctx):
    root = ctx.main.parents[2]
    raise_missing = object()

    def source(path, default=raise_missing):
        file = root / PACKAGE / path
        if not file.is_file():
            if default is raise_missing:
                raise FileNotFoundError(file)
            return default
        return file.read_text(encoding="utf-8")

    ids = json.loads((Path(__file__).parent / "vanilla_ids.json").read_text(encoding="utf-8"))
    bedrock = lambda name: ids.get(name, f"kingdomsatwar:{name}")
    table, order, archers, pace = family_table(source)
    kinds = moves(source)
    temper, rules = tempers(source)
    member, enemies, steady = {}, {}, []
    marked = {v.split(":")[1] for v in json.loads(ctx.source("data/c/tags/entity_type/bosses.json").read_text(encoding="utf-8"))["values"] if isinstance(v, str) and ":" in v}
    for full, v in ctx.entities.items():
        if "attributes" not in v:
            continue
        name = full.split(":")[1]
        chain, faces = simple(v.get("class", [])), v.get("interfaces", [])
        stats = {k.split(":")[1]: x for k, x in v["attributes"].items()}
        boss = name in BOSSES or name in marked or {"MiniBoss", "ElementalBoss"} & {*faces, *chain}
        if "Enemy" in faces and not boss:
            enemies[bedrock(name)] = [stats.get("max_health", 20), round(stats.get("attack_damage", 0) + weapon(ctx, v), 2)]
        for classes, family in order:
            if set(classes) & {*chain, *faces}:
                if family and "Enemy" in faces:
                    member[bedrock(name)] = family
                    if set(pace) & set(chain):
                        steady.append(bedrock(name))
                break
    # Der Export kennt die Zombies noch mit dem Leben von Minecraft: Seit 2.0 haben sie ihr eigenes
    life = float(re.search(r"double HEALTH = ([\d.]+)", source("entity/creature/zombie/ZombieMotor.java")).group(1))
    for name, family in member.items():
        if family == "UNTOTE":
            enemies[name][0] = life
    for family in table.values():
        for kind in {*family["pool"], *family.get("ranged", [])}:
            assert kind in kinds, kind
    dungeon = skills(source, [n.split(":")[1] for n, v in ctx.entities.items() if any(c.endswith("DungeonMonster") for c in v.get("class", []))], ctx.entities, ctx.warn)
    java = {bedrock(n): n for n in (x.split(":")[1] for x in ctx.entities) if bedrock(n) != f"kingdomsatwar:{n}"}
    pools = [(java.get(b) or b.split(":")[1], f, dict.fromkeys(table[f]["pool"] + table[f].get("ranged", []))) for b, f in member.items()]
    armed, odd = combat_poses.build(ctx, pools, kinds)
    combat_fx.build(ctx)
    ctx.report(f"{bodies(ctx, enemies)} eigene Monster wittern weiter")
    data = {
        "FAMILIES": table, "MEMBERS": member, "ARCHERS": archers, "STEADY": steady, "MOVES": kinds, "TEMPERS": temper, "RULES": rules,
        "ENEMIES": enemies, "DUNGEON": dungeon, "ARMED": armed, "ODD": odd, "JAVA": {k: v for k, v in java.items() if k in enemies}, "ARMOR": armor(ctx, ids),
        "FIRM": firm(ctx, bedrock)}
    about = {"FAMILIES": "Familien: Farbe, Art, Künste zur Auswahl", "MEMBERS": "Wesen -> Familie", "ARCHERS": "Familien, die immer aus der Ferne kämpfen",
             "STEADY": "Wesen mit eigenem Tempo (Temperament und Raserei ändern es nicht)",
             "MOVES": "Künste: Vorwarnung, Erholung, Wartezeit [fest, dazu bis zu], Reichweite, Hieb [Stärke, Stoß, Ersatzschaden], Konstanten der Klasse",
             "TEMPERS": "Temperamente: [Gewicht, Tempo]", "RULES": "Zahlen aus Fight und Combat", "ENEMIES": "alle Monster außer Bossen: [Leben, Schaden mit Waffe] ohne Härte",
             "DUNGEON": "Künste der Verlies-Monster", "ARMED": "Wesen mit eigenen Haltungen (animation.kaw.<name>.c_<kunst>); die übrigen teilen sich animation.kaw.combat.<kunst>_<vorwarnung>",
             "ODD": "Wesen, deren Körper anders aufgehängt ist: Ihre Haltung trägt den Namen am Ende", "JAVA": "Bedrock-Kennung -> Name in der Java-Mod",
             "ARMOR": "Angewachsene Rüstung: [Punkte, Härte] (mobs/armor.js)", "FIRM": "Standfestigkeit: Anteil, um den Züge und Stöße kürzer ausfallen (mobs/armor.js)"}
    text = "// Erzeugt von tools/kaw/combat.py aus dem Quelltext der Java-Mod (entity/combat, entity/dungeon/monster).\n"
    text += "".join(f"/** {about[k]} */\nexport const {k} = {json.dumps(v, ensure_ascii=False, separators=(',', ':'))};\n" for k, v in data.items())
    ctx.write("bp", "scripts/data/combat.js", text)
    ctx.report(f"{len(member)} Wesen in {len({*member.values()})} Familien, {len(kinds)} Künste, {len(dungeon)} Verlies-Monster mit {sum(len(d['skills']) for d in dungeon.values())} Künsten, {len(enemies)} Feinde")
