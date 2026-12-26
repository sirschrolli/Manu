"""Name und Beschreibung der Gegenstände. Bedrock kennt keine Beschreibungszeilen im JSON; üblich ist ein mehrzeiliger Name. Damit Scripts,
Fenster und der Chat trotzdem den kurzen Namen haben, gibt es zwei Schlüssel:

    item.kingdomsatwar:steel_sword   der Name (auch für core/text.js: itemName(id))
    tip.kingdomsatwar:steel_sword    Name und Beschreibung – darauf zeigt minecraft:display_name, wenn es etwas zu beschreiben gibt

Nennt eine Beschreibung der Java-Mod Tasten oder Maus, steht in rp/texts/wortlaut.*.lang, wie man es auf einem Handy sagt."""
import re
from pathlib import Path

from .wording import polish

NAMED = {"black": "0", "dark_blue": "1", "dark_green": "2", "dark_aqua": "3", "dark_red": "4", "dark_purple": "5", "gold": "6", "gray": "7",
         "dark_gray": "8", "blue": "9", "green": "a", "aqua": "b", "red": "c", "light_purple": "d", "yellow": "e", "white": "f"}
#: Farben, auf die Farbwerte der Java-Mod gerundet werden (ohne die, die auf dem dunklen Schild nicht zu lesen sind)
CODES = {"2": 0x00AA00, "3": 0x00AAAA, "5": 0xAA00AA, "6": 0xFFAA00, "7": 0xAAAAAA, "9": 0x5555FF, "a": 0x55FF55, "b": 0x55FFFF, "c": 0xFF5555,
         "d": 0xFF55FF, "e": 0xFFFF55, "f": 0xFFFFFF, "g": 0xDDD605, "h": 0xE3D4D1, "n": 0xB4684D, "p": 0xDEB12D, "q": 0x47A036, "s": 0x2CBAA8,
         "u": 0x9A5CC6, "v": 0xEB7114}
WIDTH = 44
#: Was in Bedrock etwas anderes tut als in Java, heißt auch anders (es gibt kein Angriffstempo und keine längere Hand zum Bauen; siehe hero/worn.js)
HERE = {
    "accessory.kingdomsatwar.stat.attack_speed": ("%s %% Nahkampfschaden", "%s%% Melee Damage"),
    "accessory.kingdomsatwar.stat.block_reach": ("%s Blöcke Sammelweite", "%s Blocks Pickup Range"),
    # weder Schwerkraft noch Erschütterungen lassen sich in Bedrock ändern (scripts/gear/armor.js)
    "lore.kingdomsatwar.starwalker_armor.1": ("Jedes Teil: leichter – höher springen, sanfter landen (die Stiefel noch mehr)", "Each piece: lighter – jump higher, land softer (the boots even more)"),
    "lore.kingdomsatwar.listener_armor.3": ("Stiefel: Wollsohlen – schleichend kommst du viel schneller voran", "Boots: woollen soles – you sneak much faster"),
}
#: Eine Zeile mehr, wo man in Bedrock etwas wissen muss
ARROW = ("Mit Minecrafts eigenem Bogen: Ein gewöhnlicher Pfeil muss dabei sein", "With Minecraft's own bow: keep one plain arrow with you")
MORE = {"steel_arrow": [ARROW], "silver_arrow": [ARROW], "barbed_arrow": [ARROW], "fire_arrow": [ARROW]}

EFFECTS = {
    "speed": ("Schnelligkeit", "Speed"), "slowness": ("Langsamkeit", "Slowness"), "haste": ("Eile", "Haste"), "mining_fatigue": ("Abbaulähmung", "Mining Fatigue"),
    "strength": ("Stärke", "Strength"), "weakness": ("Schwäche", "Weakness"), "jump_boost": ("Sprungkraft", "Jump Boost"), "nausea": ("Übelkeit", "Nausea"),
    "regeneration": ("Regeneration", "Regeneration"), "resistance": ("Resistenz", "Resistance"), "fire_resistance": ("Feuerresistenz", "Fire Resistance"),
    "water_breathing": ("Unterwasseratmung", "Water Breathing"), "invisibility": ("Unsichtbarkeit", "Invisibility"), "blindness": ("Blindheit", "Blindness"),
    "night_vision": ("Nachtsicht", "Night Vision"), "hunger": ("Hunger", "Hunger"), "poison": ("Vergiftung", "Poison"), "wither": ("Verdorren", "Wither"),
    "health_boost": ("Extraherzen", "Health Boost"), "absorption": ("Absorption", "Absorption"), "luck": ("Glück", "Luck"), "slow_falling": ("Sanfter Fall", "Slow Falling"),
    "conduit_power": ("Meereskraft", "Conduit Power"), "dolphins_grace": ("Gunst des Delfins", "Dolphin's Grace"), "levitation": ("Schwebekraft", "Levitation"),
    "darkness": ("Dunkelheit", "Darkness"), "glowing": ("Leuchten", "Glowing"), "instant_health": ("Heilung", "Instant Health"),
}
OTHER = {"item.minecraft.smithing_template.applies_to": ("Passt zu:", "Applies to:"), "item.minecraft.smithing_template.ingredients": ("Material:", "Ingredient:")}
ROMAN = ["", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"]
#: Auf Handy und Konsole gibt es keinen Rechtsklick – und geduckt wird hier überall, geschlichen nirgends. Ein Wort kann auch gleich hinter einem Farbcode
#: beginnen („§8Schleichen“: Zwischen der 8 und dem S liegt für `\b` keine Wortgrenze).
WORD = r"(?:(?<=§.)|\b)"
WORDS = {
    "de_DE": [(r"Rechtsklick", "Benutzen"), (r"Linksklick", "Schlagen"), (WORD + r"(?:[Bb]eim|[Ii]m) Schleichen\b", "geduckt"), (WORD + r"Schleichen\b", "Ducken"),
              (WORD + r"Schleichend\b", "Geduckt"), (WORD + r"schleichend\b", "geduckt"), (WORD + r"schleichen:", "ducken:")],
    "en_US": [(r"Right[- ][Cc]lick(ing)?", "Use"), (r"right[- ]click(ing)?", "use"), (r"Left[- ][Cc]lick", "Hit"), (r"left[- ]click", "hit")],
}
WORDING = {code: dict(line.split("=", 1) for line in (Path(__file__).resolve().parents[2] / f"rp/texts/wortlaut.{code}.lang").read_text(encoding="utf-8").splitlines()
                      if "=" in line and not line.startswith("#")) for code in ("de_DE", "en_US")}
#: Zeilen, die nur den Zustand eines frischen Stücks zeigen (0 von 27 Plätzen …) – den zeigen später die Scripts
STATE = re.compile(r"^\s*(\d+ / \d+|Stufe \d|Level \d|Seelen: \d|Souls: \d|Wegsteine: \d|Waystones: \d|Ladungen: \d|Charges: \d|Kein Ziel|No target|Mana: |▶|Zauber:$|Spells:$|Ohne Wappen"
                   r"|No crest|Without a coat of arms|Umschalt halten|Hold Shift|Ein leerer Steckbrief|A blank|Einfach$|Simple$)")


def nearest(color: str) -> str:
    """Der Farbcode, der einer Farbe („gray“, „#A0A0A0“) am nächsten kommt."""
    if color in NAMED:
        return NAMED[color]
    value = int(color.lstrip("#"), 16)
    rgb = [value >> 16 & 255, value >> 8 & 255, value & 255]

    def far(code):
        c = CODES[code]
        d = [rgb[0] - (c >> 16 & 255), rgb[1] - (c >> 8 & 255), rgb[2] - (c & 255)]
        return 2 * d[0] ** 2 + 4 * d[1] ** 2 + 3 * d[2] ** 2
    return min(CODES, key=far)


#: Die Namen der sechzehn Farben (in Java Texte von Minecraft)
DYES = {"white": ("Weiß", "White"), "orange": ("Orange", "Orange"), "magenta": ("Magenta", "Magenta"), "light_blue": ("Hellblau", "Light Blue"), "yellow": ("Gelb", "Yellow"),
        "lime": ("Hellgrün", "Lime"), "pink": ("Rosa", "Pink"), "gray": ("Grau", "Gray"), "light_gray": ("Hellgrau", "Light Gray"), "cyan": ("Türkis", "Cyan"),
        "purple": ("Violett", "Purple"), "blue": ("Blau", "Blue"), "brown": ("Braun", "Brown"), "green": ("Grün", "Green"), "red": ("Rot", "Red"), "black": ("Schwarz", "Black")}


class Texts:
    def __init__(self, ctx):
        self.ctx = ctx

    def _key(self, key: str, code: str) -> str:
        if key in HERE:
            return HERE[key][0 if code == "de_DE" else 1]
        if key in WORDING[code]:
            return WORDING[code][key]
        found = self.ctx.java_lang[code].get(key)
        if found is not None:
            return found
        i = 0 if code == "de_DE" else 1
        if key in OTHER:
            return OTHER[key][i]
        if m := re.fullmatch(r"effect\.minecraft\.(\w+)", key):
            return EFFECTS[m[1]][i]
        if m := re.fullmatch(r"enchantment\.level\.(\d+)", key):
            return ROMAN[int(m[1])]
        if m := re.fullmatch(r"potion\.potency\.(\d+)", key):
            return ROMAN[int(m[1]) + 1]
        if m := re.fullmatch(r"color\.minecraft\.(\w+)", key):
            return DYES[m[1]][i]
        self.ctx.warn(f"Text ohne Übersetzung: {key}")
        return key

    def resolve(self, part, code: str, color="7") -> str:
        """Ein Textbaustein von Java als Text mit Farbcodes; Tasten ergeben „\\0“ (gibt es hier nicht)."""
        if not isinstance(part, dict):
            return "".join(self.resolve(p, code, color) for p in part) if isinstance(part, list) else str(part)
        own = nearest(part["color"]) if "color" in part else color
        text = part.get("text", "")
        if "keybind" in part:
            text = "\0"
        elif "own" in part:                      # nur hier: ein eigener Text, (deutsch, englisch)
            text = " " + part["own"][0 if code == "de_DE" else 1]
        elif "translate" in part:
            values = [self.resolve(w, code, own) for w in part.get("with", [])]
            queue, key = iter(values), part["translate"]
            if values and f"{key}.one" in WORDING[code] and re.fullmatch(r"[+-]?1", plain(values[0])):     # „+1 Herz“, „+2 Herzen“
                key += ".one"

            def fill(m):
                if m[0] == "%%":
                    return "%"
                return values[int(m[1]) - 1] if m[1] else next(queue, "")
            text = re.sub(r"%%|%(?:(\d)\$)?[sd]", fill, self._key(key, code))
        text = "".join([text] + [self.resolve(e, code, own) for e in part.get("extra", [])])
        return f"§{own}{text}§{color}" if own != color else text

    def lines(self, item: dict, code: str) -> list:
        """Die Beschreibung ohne das, was Bedrock selbst anzeigt (Schaden, Rüstung) oder was sich ändert."""
        out, attributes = [], False
        for part in item.get("tooltip", []):
            key = part.get("translate", "") if isinstance(part, dict) else ""
            flat = str(part)
            if key.startswith("item.modifiers."):
                attributes = True
                continue
            if attributes and ("attribute.modifier" in flat or "neoforge.modifier" in flat):
                continue
            if part == "" or key in ("item.minecraft.smithing_template", "item.unbreakable"):
                continue
            text = self.resolve(part, code)
            for pattern, word in WORDS[code]:
                text = re.sub(pattern, word, text)
            text = polish(text, code)                                        # vor dem Umbrechen: „10 %“ soll nicht auseinanderfallen
            text = re.sub(r"\(0(\d:\d\d)\)", r"(\1)", text)            # „(1:30)“ wie an den Tränken, nicht „(01:30)“
            if code == "de_DE":
                text = re.sub(r"(\d)\.(\d\d?)(?!\d)", r"\1,\2", text)    # „Sättigung 12,8“; „1.000“ bleibt
            # „Benutzen: anlegen · [Taste]: Zubehör“ -> nur, was es hier gibt
            text = " · ".join(p for p in text.split(" · ") if "\0" not in p)
            text = re.sub(r"[\u16a0-\u16ff]+ ?", "", text)       # Runenzeichen hat die Schrift nicht
            plain = re.sub("§.", "", text)
            if not plain.strip() or STATE.search(plain):
                continue
            out += [re.sub("(§.)+$", "", line) for line in wrap(text)]
        return out

    def add(self, name: str, item: dict, extra=()) -> str:
        """Meldet die Texte an und gibt den Schlüssel für minecraft:display_name zurück. `extra`: weitere Zeilen, je (deutsch, englisch)."""
        short, long = f"item.kingdomsatwar:{name}", f"tip.kingdomsatwar:{name}"
        names, tips = {}, {}
        for i, code in enumerate(("de_DE", "en_US")):
            names[code] = item["names"][i] if "names" in item else self._key(item["name"], code)
            lines = self.lines(item, code) + [part for line in (*extra, *MORE.get(name, ())) for part in wrap(polish(line[i], code))]
            tips[code] = "\\n".join([names[code]] + [line if line.startswith("§") else "§7" + line for line in lines])
        self.ctx.text(short, names["de_DE"], names["en_US"])
        if tips["de_DE"] == names["de_DE"]:
            return short
        self.ctx.text(long, tips["de_DE"], tips["en_US"])
        return long


def wrap(text: str) -> list:
    """Bricht lange Zeilen um; die Farbe läuft in der nächsten Zeile weiter."""
    lines, line, width, color = [], "", 0, ""
    indent = re.match(r"(?:§.)*( *)", text)[1]
    for word in text.split(" "):
        size = len(re.sub("§.", "", word))
        if width and width + 1 + size > WIDTH and plain(line):
            lines.append(line)
            line, width = color + indent, len(indent)
            line += word
            width += size
        else:
            line, width = (line + " " + word, width + 1 + size) if lines or line or width else (word, size)
        codes = re.findall("§.", word)
        if codes:
            color = codes[-1]
    lines.append(line)
    return lines


def plain(text: str) -> str:
    return re.sub("§.", "", text).strip()
