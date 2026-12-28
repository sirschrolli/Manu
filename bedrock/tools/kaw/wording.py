"""Der letzte Schliff an allen Texten, gleich woher sie kommen (aus der Java-Mod, von Hand oder erzeugt): amerikanisches Englisch wie im Spiel selbst, ein Name
für eine Sache, gerade Anführungszeichen werden typografische. tools/pruefe_texte.py meldet, was hier noch fehlt."""
import hashlib
import os
import pickle
import re
import tempfile
from pathlib import Path

#: Britisch -> amerikanisch, je Wortstamm (en_US heißt „armor“ und „color“, wie bei Minecraft). Groß- und Kleinschreibung bleibt.
STEMS = {
    **{f"{a}our": f"{a}or" for a in ("arb", "arm", "behavi", "clam", "col", "endeav", "fav", "ferv", "flav", "harb", "hon", "hum", "lab", "neighb", "od", "parl", "ranc", "rum",
                                     "savi", "splend", "succ", "tum", "val", "vap", "vig")},
    "jewellery": "jewelry", "jeweller": "jeweler", "woollen": "woolen", "marvellous": "marvelous", "smoulder": "smolder", "mould": "mold", "plough": "plow", "sceptre": "scepter",
    "spectre": "specter", "lustre": "luster", "meagre": "meager", "centre": "center", "theatre": "theater", "fibre": "fiber", "calibre": "caliber", "sabre": "saber", "sombre": "somber",
    "defence": "defense", "offence": "offense", "licence": "license", "pretence": "pretense", "cosy": "cozy", "cosier": "cozier", "storeys": "stories", "storey": "story",
    "artefact": "artifact", "programme": "program", "skilful": "skillful", "wilful": "willful", "enrol ": "enroll ", "fulfil ": "fulfill ", "manoeuvre": "maneuver", "pyjamas": "pajamas",
}
#: Hier beginnt ein Wort (hinter „§7“ und dem „\\n“ der Beschreibungen liegt für `\b` keine Wortgrenze)
START = r"(?:(?<![A-Za-zÄÖÜäöüß])|(?<=\\n))"
AMERICAN = [(re.compile(START + british, re.I), american) for british, american in STEMS.items()] + [
    (re.compile(START + r"grey(?=(?:er|est|ish|s)?\b)", re.I), "gray"),                                # „Greyhill“ und „Greystone“ sind Ortsnamen
    (re.compile(START + r"(?P<a>(?:un)?(?:travel|cancel|signal|model|label|fuel|jewel|level|quarrel|dial|counsel|marvel|ravel|tunnel|shovel|swivel|duel))l(?=(?:ed|er|ers|ing)\b)", re.I), None),
    (re.compile(START + r"(?P<a>(?:un|re)?(?:recogn|organ|real|apolog|memor|special|minim|maxim|civil|colon|emphas|sympath|terror|fertil|mobil|util|summar|author|paral))[iy]s(?=(?:e|ed|es|er|ers|ing|ation)\b)", re.I), "iz"),
]
AMERICAN.append((re.compile(START + r"distil(?=s?\b)", re.I), "distill"))
#: Ein Name für eine Sache, und was sich in der Java-Mod noch eingeschlichen hat
SAME = {
    "de_DE": [(START + r"([Jj])eder Teil(?=:| \+)", r"\1edes Teil"), (START + r"Meersilber\b", "Seesilber"), (START + r"Wegstein-Kompass\b", "Wegkompass"),
              (START + r"Endkristall\b", "Enderkristall"), (START + r"die Hoglins\b", "die Glutkeiler"), (START + r"Möhre(n?)\b", r"Karotte\1"), (r"»([^«»]*)«", r"„\1“"),
              (r"\b(mehr Schaden) (solange|wenn)\b", r"\1, \2"), (r"\bsolange du schleichst\b", "solange du geduckt bist"), (r"% Schaden im Schleichen\b", "% Schaden beim Ducken"),
              (START + r"Ganzer Satz:", "Voller Satz:"), (r"\(höchstens immer\)", "(mit allen Punkten: immer)")],
    "en_US": [(START + r"Phasit\b", "Phasite"), (START + r"Chronit\b", "Chronite"), (START + r"World Eater\b", "World-Eater"), (START + r"[Pp]rim(?:ev)?al [Ss]ea\b", "Primordial Sea"), (START + r"Wyvernit\b", "Wyvernite"),
              (START + r"Glut Fishing\b", "Ember Fishing"), (START + r"([Ss])hock wave", r"\1hockwave"), (START + r"([Mm])oon silver\b", r"\1oonsilver"), (START + r"Umbrers\b", "Umbrans"),
              (START + r"Deep Warden(?=s?\b)", "Deepwarden"), (START + r"wardens and shriekers\b", "Deepwardens and shriekers"),
              (START + r"an ancient reef warden\b", "an Ancient Reef Guardian"), (START + r"the hoglins\b", "the ember boars"), (START + r"([Tt])his town\b", r"\1his settlement"), (r"»([^«»]*)«", r"“\1”"),
              (START + r"([Nn]orth|[Ss]outh)-(east|west)", r"\1\2"), (START + r"([Vv])oid [Ww]alker", "Voidwalker"), (START + r"overworld\b", "Overworld"),
              (START + r"(shadow world|fae realm|mirror realm|deep dark)\b", lambda m: m[0].title()), (START + r"nether wastes\b", "Nether wastes"), (r"\bfor ever\b", "forever"), (START + r"([Ss])ell-sword", r"\1ellsword"),
              (START + r"Every healing heals you (\d+) ?%+ more per point", r"All healing you receive is \1% stronger per point"), (r"\(at most always\)", "(with all points: always)"),
              (r"(catch zone grows by [\d.]+ ?%+) and (?=[\d.]+ luck\b)", r"\1 and you get ")],
}
#: Texte, die nur die Java-Mod braucht (Tasten, Koordinaten, „Mod Essential“): Hier sagt sie niemand, und so taucht auch keiner aus Versehen auf
#: (auch das alte Rätsel vom Wegkreuz: Hier steht eine Weglaterne, siehe story/riddle.js)
GONE = re.compile(r"^(?:gui\.kingdomsatwar\.(?:wanted\.coords|lobby\.invite\.hint)|hero\.kingdomsatwar\.(?:great_tree|huge_tree|zero_based)|reign\.kingdomsatwar\.spy\.plans\.where"
                  r"|riddle\.kingdomsatwar\.(?:start|(?:from|name)\.wayside_cross|verse\.wayside_cross\.\d)|item\.kingdomsatwar\.wanted_poster\.camp|tourney\.kingdomsatwar\.refused\.blocked|vampire\.kingdomsatwar\.path\.reset)$")


def cased(found: str, word: str) -> str:
    """`word` so groß geschrieben wie das Gefundene."""
    return word.upper() if found.isupper() and len(found) > 1 else word[:1].upper() + word[1:] if found[:1].isupper() else word


def american(text: str) -> str:
    for pattern, word in AMERICAN:
        if word is None:
            text = pattern.sub(lambda m: m["a"], text)
        elif word == "iz":
            text = pattern.sub(lambda m: m["a"] + "iz", text)
        else:
            text = pattern.sub(lambda m, word=word: cased(m[0], word), text)
    return text


def quotes(text: str, code: str) -> str:
    """"…" -> „…“ und “…”. (Hinter einem Befehl gehören die geraden dazu.)"""
    if '"' not in text or "/kingdomsatwar:" in text:
        return text
    return re.sub(r'"([^"]*)"', r"„\1“" if code == "de_DE" else r"“\1”", text)


def polish(text: str, code: str) -> str:
    for pattern, word in SAME[code]:
        text = re.sub(pattern, word, text)
    if code == "en_US":
        text = american(text)
        text = re.sub(r"(?<=[\w,!?”)])(?<!§.)(?<!\\n)…", " …", text)                                                       # wie überall in der Mod: ein Leerzeichen davor
        text = re.sub(r"(?<=[\ds]) %(?=[\s.,;:)§·\\]|$)", "%", text)                                       # „5%“, im Deutschen „5 %“
    return quotes(text.replace("...", "…"), code)


#: Gegenstände, Blöcke und Wesen heißen genau wie in der Java-Mod, auch wo sie selbst nicht einheitlich ist („Phasit Ore“, aber „Phasite Bracelet“): In diesen Texten ist die erste Zeile ein Name
NAMES = re.compile(r"^(?:tip|item|tile|block|entity)\.(?:kingdomsatwar[:.]\w+|spawn_egg\.entity\.[\w:]+|[\w:]+)(?:\.name)?$")


def finish(key: str, text: str, code: str) -> str:
    """Der Schliff an dem Text `key`; ein Name behält dabei seinen Wortlaut."""
    if not NAMES.match(key):
        return polish(text, code)
    name, line, rest = text.partition("\\n")
    return quotes(name.replace("...", "…"), code) + line + polish(rest, code)


# ------------------------------------------------------------------------------------------------ „1 Punkt“, nicht „1 Punkte“
#: Mehrzahl -> Einzahl, wo sie gleich hinter der Zahl steht. Ganze Sätze („%s Soldaten folgen dir“) stehen von Hand in rp/texts/einzahl.*.lang
NOUNS = {
    "de_DE": {"Herzen": "Herz", "Blöcke": "Block", "Blöcken": "Block", "Punkte": "Punkt", "Punkten": "Punkt", "Talentpunkte": "Talentpunkt", "Tage": "Tag", "Tagen": "Tag", "Minuten": "Minute",
              "Sekunden": "Sekunde", "Stufen": "Stufe", "Mahlzeiten": "Mahlzeit", "Rationen": "Ration", "Geschäfte": "Geschäft", "Schritte": "Schritt", "Pläne": "Plan", "Fische": "Fisch",
              "Leitern": "Leiter", "Ebenen": "Ebene", "Lagen": "Lage", "Betten": "Bett", "Tropfen": "Tropfen"},
    "en_US": {"hearts": "heart", "Hearts": "Heart", "blocks": "block", "Blocks": "Block", "points": "point", "days": "day", "minutes": "minute", "seconds": "second", "levels": "level", "meals": "meal",
              "rations": "ration", "trades": "trade", "paces": "pace", "steps": "step", "plans": "plan", "fish": "fish", "ladders": "ladder", "floors": "floor", "layers": "layer", "beds": "bed",
              "drops": "drop", "deals": "deal"},
}
#: („etwa 300 Blöcke“ ist nie einer)
COUNTED = {code: re.compile(r"(?<!etwa )(?<!about )(%(?:1\$)?s (?:§.)*(?:more |talent )?)(" + "|".join(sorted(nouns, key=len, reverse=True)) + r")\b") for code, nouns in NOUNS.items()}
#: Hier hängt ein Tätigkeitswort an der Mehrzahl: Das braucht einen eigenen Satz
PLURAL = re.compile(r"\b(?:sind|haben|fehlen|stehen|folgen|kehren|hungern|hören|dienen|greifen|steigen|sitzen|halten|patrouillieren|waren|werden|are|have|were|follow|return|stand|serve|heed|attack|hold|patrol)\b")


def counts(code: str, text: str) -> bool:
    """Steht die erste Zahl des Textes gleich vor ihrem Hauptwort („%s Punkte frei“)? Nur nach der ersten richtet sich core/text.js."""
    found = COUNTED[code].search(text)
    return bool(found) and "%" not in text[:found.start()].replace("%2$s", "") and not PLURAL.search(text)


def singles(ctx) -> list:
    """Zu jedem Text mit einer Anzahl den für genau eins („….one“); core/text.js nimmt ihn, wenn die erste Zahl unter den Werten eine Eins ist. Gibt die Schlüssel zurück."""
    for texts in ctx.lang.values():
        for key in [key for key in texts if GONE.match(key)]:
            del texts[key]
    german = ctx.lang["de_DE"]
    keys = {key[:-4] for key in german if key.endswith(".one") and key[:-4] in german}
    for key in sorted(german):
        if key not in keys and not key.endswith(".one") and not key.startswith(("tip.", "item.kingdomsatwar:", "lore.", "kaw.a.")) and all(counts(code, texts.get(key, "")) for code, texts in ctx.lang.items()):
            for code, texts in ctx.lang.items():
                texts[f"{key}.one"] = COUNTED[code].sub(lambda m, code=code: m[1] + NOUNS[code][m[2]], texts[key], count=1)
            keys.add(key)
    return sorted(keys)


class Known(dict):
    """Schon geschliffene Texte, über den Bau hinaus gemerkt (KAW_CACHE): Fünfzigtausend zu schleifen dauert eine halbe Minute, und von einem Bau zum nächsten ändern sich hundert. Hängt an
    dieser Datei: Ändert sich eine Regel, wird alles neu geschliffen."""

    def __init__(self):
        super().__init__()
        folder = Path(os.environ.get("KAW_CACHE") or Path(tempfile.gettempdir()) / "kaw_cache")
        self.file = folder / f"wortlaut_{hashlib.sha256(Path(__file__).read_bytes()).hexdigest()[:12]}.pickle"
        try:
            self.update(pickle.loads(self.file.read_bytes()))
        except (OSError, EOFError, pickle.UnpicklingError):
            pass
        self.before = len(self)

    def __missing__(self, what):
        code, named, text = what
        self[what] = found = finish("item.kingdomsatwar.x" if named else "", text, code)
        return found

    def keep(self) -> None:
        if len(self) == self.before:
            return
        self.file.parent.mkdir(parents=True, exist_ok=True)
        part = self.file.with_suffix(f".{os.getpid()}")
        part.write_bytes(pickle.dumps(dict(self), protocol=5))
        os.replace(part, self.file)


def run(ctx) -> None:
    from .itemtext import WORDS                                                      # „Rechtsklick“ und „Schleichen“ in den Beschreibungen: Die Fenster zeigen sie Zeile für Zeile
    known = Known()
    for code, texts in ctx.lang.items():
        for key in [key for key in texts if key.startswith("lore.")]:
            for pattern, word in WORDS[code]:
                texts[key] = re.sub(pattern, word, texts[key])
        texts.update({key: better for key, text in texts.items() if (better := known[code, bool(NAMES.match(key)), text]) != text})
    known.keep()
