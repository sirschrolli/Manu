"""Liest alle Texte eines gebauten Pakets mit den Augen des Spielers: pruefe_texte.py ZIEL (check.py ruft es mit auf)

1. Was Scripts und JSON-Dateien nennen, gibt es, in beiden Sprachen mit denselben Platzhaltern; was ein Script mit t("…", a, b) sagt, hat so viele Plätze, wie es Werte gibt.
2. Kein Text für alle nennt Taste oder Maus; wo jemand etwas antippen soll, gibt es denselben Satz für Maus und Controller (tools/kaw/devices.py).
3. Nichts Rohes: keine Schlüssel, keine Koordinaten, kein „\\n“, kein „undefined“, keine geraden Anführungszeichen, drei Punkte sind ein „…“.
4. Jede Sprache bleibt bei sich, das Englische ist amerikanisch (tools/kaw/wording.py).
5. Alles, was man in der Hand hält, hinstellt oder im Kreativmenü sieht, hat einen Namen, und verschiedene Dinge heißen verschieden."""
import json
import os
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import augen  # noqa: E402
import klangnamen  # noqa: E402
from kaw import devices, jsonui, wording  # noqa: E402

SAMPLES = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples"))
HOLE = re.compile(r"%(?:(\d)\$)?[sd]")
#: Was nur der Spielleiter sieht, darf Koordinaten nennen – und der Spion: Wo die Burg genau steht, verraten wie in Java die gestohlenen Kriegspläne
#: (Steckbrief und Turniertafel nennen beides: die Stelle wie in Java und daneben Richtung und Entfernung)
COORDS, MASTER = re.compile(r"\b[xXzZ]:? ?%|\((?:%s, ){1,2}%s\)|\((?:bei |at )?%s,? %s,? %s\)|\b(?:bei|at) %s ?[/,] ?%s"), re.compile(r"^(?:kaw\.admin\.|kaw\.\w+\.admin\.|commands\.|kaw\.war\.spy\.where$"
    r"|gui\.kingdomsatwar\.wanted\.coords$|item\.kingdomsatwar\.wanted_poster\.camp$|tourney\.kingdomsatwar\.refused\.blocked$)")
RAW = re.compile(r"\bundefined\b|\bnull\b|\[object|\bNaN\b|\bTODO\b|\bFIXME\b|\b[Ll]orem\b|\((?:[A-Z]|F\d{1,2})\)|\bF3\b|\w\(s\)|\w/\w+e\b(?= )")
KEYISH = re.compile(r"(?<![\w/:.-])(?:kaw|gui|message|hero|item|block|entity|tile|lore|book|quest|screen|kitchen)\.[a-z_]+\.[a-z_.]+\b")
#: (gesperrt geschrieben – „K A P I T E L   I V“ – gehören zwischen zwei Wörter drei)
ODD = [(re.compile(r"(?<!\d) - "), "ein Bindestrich als Gedankenstrich"), (re.compile(r"\S(?<! [A-Z])  +\S"), "zwei Leerzeichen"), (re.compile(r"\w [,;!?](?: |$)|\w \.(?: |$)"), "ein Leerzeichen vor dem Satzzeichen"),
       (re.compile(r"\.\.\."), "drei Punkte statt „…“"), (re.compile(r"(?<!\w)(\w{2,}) \1(?!\w)"), "ein doppeltes Wort"), (re.compile(r'"'), "ein gerades Anführungszeichen"),
       (re.compile(r"[«»]"), "ein fremdes Anführungszeichen")]
#: Doppelte Wörter, die so gemeint sind
TWICE = re.compile(r"\b(?:Spieglein|Mirror|Jo|Ho|ho|Tick|Tack|die die|der der|das das|sie sie|had had|that that|Aua|Nein|Klopf|Knock|Los|Hopp|Toc|Dong|Ding|Pling|Tut|Hi|Ha|ha|he|He)\b", re.I)
#: Wörter, die es nur in der einen Sprache gibt
GERMAN = re.compile(r"\b(?:und|oder|nicht|ist|sind|wird|werden|mit|für|von|dein|deine|deinen|deiner|einen|einem|eine|der|das|dem|des|auf|aus|bei|nach|wenn|dann|noch|auch|nur|über|unter|kein|keine|du|dir|dich|ihr|euch|sich)\b")
ENGLISH = re.compile(r"\b(?:the|and|of|with|your|you|you're|is|are|not|from|for|this|that|these|when|where|into|its|it's|their|have|has|will|can't|don't|while|them|they)\b", re.I)
#: … und Namen, die trotzdem so heißen
FOREIGN = re.compile(r"^(?:credits|kingdomsatwar\.music|subtitles)\.|^(?:kaw\.angeln|item\.kingdomsatwar[:.]fish_)")
#: Britische Wörter, die tools/kaw/wording.py noch nicht kennt
BRITISH = re.compile(r"\b(?!(?:hour|four|our|your|tour|pour|sour|flour|detour|contour|devour|downpour|glamour|scour|dour|troubadour|amour)(?:s|ed|ing|er|ers|y|ful)?\b)\w+our(?:s|ed|ing|ful|less|able|ite|ites|er|ers|y)?\b"
                     r"|\b\w+[iy]s(?:ation|ational)\b|\b(?:un)?\w*(?:[^aeiou]e|a|o)ll(?:ed|ing|er|ers)\b", re.I)
AMERICAN = re.compile(r"\b(?:un)?(?:\w*(?:roll|call|pull|fell|bell|yell|spell|swell|smell|tell|sell|dwell|quell|shell|fall|wall|stall|small|install|recall|ball|toll|troll|scroll|poll|stroll|knoll|hall|compell|propell|expell|repell|rebell|controll|patroll|enroll|excell|impell|dispell|labell|hell|cell|well|tall)(?:ed|ing|er|ers))\b"
                      r"|\b(?:improvisation|precipitation)\b", re.I)
#: Dieselben Namen mit Absicht: Eine Reihe von Spielarten, der Block und sein Gegenstand, der Fisch und der Fisch im Eimer
KIN = re.compile(r"(?:_(?:\d+|spawn_egg|bush|crop|block|plant|icon|shot|boss|item|bucket|top|bottom|head|body|wall|lit|unlit|on|off|open|closed|left|right|long|strong|empty|full|half|double|slab_double))+$")
LONGEST = {"tip": 50, "name": 52}


def load(rp: Path) -> dict:
    return {code: dict(line.split("=", 1) for line in (rp / f"texts/{code}.lang").read_text(encoding="utf-8").splitlines() if "=" in line) for code in ("de_DE", "en_US")}


def plain(text: str) -> str:
    return re.sub("§.", "", text.replace("\\n", " ")).strip()


def holes(text: str) -> Counter:
    return Counter(m[0] for m in HOLE.finditer(text))


def places(text: str) -> int:
    """So viele Werte braucht der Text („%2$s“ allein: zwei)."""
    numbers = [int(m[1]) for m in HOLE.finditer(text) if m[1]]
    return max(numbers, default=0) or sum(holes(text).values())


#: „zwölf Sekunden“ und “12 seconds” sagen dasselbe
COUNTS = {word: n for n, words in {1: "ein eine einen einem einer one a an", 2: "zwei zweite two second", 3: "drei three", 4: "vier four", 5: "fünf five", 6: "sechs six", 7: "sieben seven", 8: "acht eight",
                                   9: "neun nine", 10: "zehn ten", 12: "zwölf twelve", 15: "fünfzehn fifteen", 20: "zwanzig twenty", 30: "dreißig thirty", 40: "vierzig forty", 60: "sechzig sixty",
                                   100: "hundert hundred"}.items() for word in words.split()}


def figures(text: str, code: str) -> tuple:
    """Die Zahlen eines Textes: in Ziffern und in Worten."""
    text = re.sub(r"(?<=\d)\.(?=\d{3}\b)", "", text).replace(",", ".") if code == "de_DE" else re.sub(r"(?<=\d),(?=\d{3}\b)", "", text)
    text = HOLE.sub("", plain(text)).replace(":00", "")
    return {float(n) for n in re.findall(r"(?<![\w.])\d+(?:\.\d+)?", text)}, {COUNTS[word] for word in re.findall(r"\w+", text.lower()) if word in COUNTS}


def arguments(code: str, i: int) -> list:
    """Was zwischen der Klammer an Stelle `i` und ihrer schließenden steht, an den Kommas geteilt."""
    out, depth, start, quote = [], 0, i + 1, None
    while i < len(code):
        c = code[i]
        if quote:
            if c == "\\":
                i += 1
            elif c == quote:
                quote = None
            elif quote == "`" and code.startswith("${", i):
                deep = 0
                for i in range(i + 1, len(code)):
                    deep += {"{": 1, "}": -1}.get(code[i], 0)
                    if not deep:
                        break
        elif c in "\"'`":
            quote = c
        elif c in "([{":
            depth += 1
        elif c in ")]}":
            depth -= 1
            if not depth:
                last = code[start:i].strip()
                return out + [last] * bool(last)
        elif c == "," and depth == 1:
            out.append(code[start:i].strip())
            start = i + 1
        i += 1
    return out


def vanilla() -> set:
    """Die Schlüssel von Minecraft selbst (leer, wo Mojangs Dateien nicht liegen)."""
    file = SAMPLES / "resource_pack/texts/en_US.lang"
    return {line.split("=", 1)[0] for line in file.read_text(encoding="utf-8-sig").splitlines() if "=" in line} if file.is_file() else set()


#: So sieht ein Schlüssel von uns aus; in diesen Feldern steht in JSON-Dateien einer
KEY = re.compile(r"%?((?:kaw|gui|action|message|hero|entity|lore|tip|item|tile|block|book|hud|screen|handwerk|kitchen|title|quest|fishing|effect)\.[\w:/.-]+)")
SAYS = {"text", "$text", "interact_text", "value", "feed_text", "ride_text", "hover_text", "control_name", "$button_text", "$label_text", "minecraft:display_name"}


def said(node, field=""):
    if isinstance(node, dict):
        for key, value in node.items():
            yield from said(value, key.split("|")[0])
    elif isinstance(node, list):
        for value in node:
            yield from said(value, field)
    elif isinstance(node, str) and field in SAYS and (m := KEY.fullmatch(node)):
        yield m[1]


def files(bp: Path, rp: Path, known: set):
    """Schlüssel, die JSON-Dateien nennen: Fenster, Knöpfe an Wesen, Gespräche."""
    for folder in (rp / "ui", bp / "entities", bp / "dialogue", bp / "trading", bp / "items", bp / "blocks"):
        for file in sorted(folder.rglob("*.json")):
            for key in dict.fromkeys(said(json.loads(file.read_text(encoding="utf-8-sig")))):
                if key not in known and f"{key}.name" not in known:
                    yield f"{folder.name}/{file.name}: Text {key} gibt es nicht"


def calls(bp: Path, texts: dict, known: set):
    """t("schlüssel", a, b): Gibt es ihn, und passen die Werte zu den Plätzen im Text? (Fehlt ein Wert, steht dort nichts; ist einer zu viel, fehlt er dem Leser.)"""
    for file in sorted((bp / "scripts").rglob("*.js")):
        where = file.relative_to(bp / "scripts").as_posix()
        if where.startswith(("tests/", "schau/", "data/")):
            continue
        code = klangnamen.plain_script(file)
        for m in re.finditer(r"(?<![\w.$])(?:t|para)\(", code):
            said = arguments(code, m.end() - 1)
            key = said and re.fullmatch(r'"%?([^"]+)"', said[0])
            text = key and texts["de_DE"].get(key[1])
            if key and "." in key[1] and not {key[1], f"{key[1]}.1"} & known:
                yield f"{where}: Text {key[1]} gibt es nicht"
            if not text or any(part.startswith("...") for part in said[1:]):
                continue
            # (an der Größe eines Fischs hängt unsichtbar seine Art: fishing/stack.js, about)
            if places(text) != len(said) - 1 and key[1] != "fishing.kingdomsatwar.size":
                yield f"{where}: t(\"{key[1]}\") gibt {len(said) - 1} Werte, der Text hat {places(text)} Plätze: {plain(text)[:80]}"


#: So breit ist eine Zeile über der Schnellleiste, bevor sie umbricht (tools/kaw/hud: kaw_zeile, max_size), und so viele darf eine Meldung haben: Sie steht mitten im Kampf im Bild
BAR, ROWS = 440, 2


def bars(bp: Path, texts: dict):
    """Meldungen über der Schnellleiste (für Werte rechnen wir einen mittellangen Namen)."""
    found = set()
    for file in sorted((bp / "scripts").rglob("*.js")):
        if file.relative_to(bp / "scripts").parts[0] in ("tests", "schau", "data"):
            continue
        code = klangnamen.plain_script(file)
        for m in re.finditer(r"(?<![\w.$])(?:actionbar|hint|note)\(", code):
            for key in re.findall(r"\bt\([\"`]([^\"`]+)[\"`]", " ".join(arguments(code, m.end() - 1)[1:])):
                if "${" not in key:
                    found |= {key + more for more in ("", ".maus", ".pad", ".one")}
                elif key.split("${")[0].count(".") > 1:
                    pattern = re.compile(re.sub(r"\\\$\\\{.*?\\\}", r"[\\w/-]+", re.escape(key)))
                    found |= {one for one in texts["de_DE"] if pattern.fullmatch(one)}
    for code, own in texts.items():
        for key in sorted(found & own.keys()):
            if (wide := jsonui.width(HOLE.sub("Wegelagerer", plain(own[key])))) > BAR * ROWS:
                yield f"{code}: Text {key} braucht über der Schnellleiste mehr als {ROWS} Zeilen ({wide:.0f} von {BAR * ROWS} Punkten): {plain(own[key])[:90]}"


def names(bp: Path, texts: dict, known: set):
    """Namen der Gegenstände, Blöcke und Eier: Es gibt sie, sie passen auf ihr Schild, und zwei verschiedene Dinge heißen nicht gleich."""
    called = {code: defaultdict(set) for code in texts}
    for kind, folder in (("item", "items"), ("block", "blocks")):
        for file in sorted((bp / folder).rglob("*.json")):
            thing = json.loads(file.read_text(encoding="utf-8"))[f"minecraft:{kind}"]
            name, shown = thing["description"]["identifier"], thing.get("components", {}).get("minecraft:display_name")
            key = (shown.get("value") if isinstance(shown, dict) else shown) or (f"tile.{name}.name" if kind == "block" else f"item.{name}")
            if key not in texts["de_DE"]:
                if key not in known and thing.get("components", {}).get("minecraft:selection_box") is not False:       # (eine unsichtbare Marke ohne Rahmen sieht niemand)
                    yield f"{name}: Name {key} fehlt"
                continue
            for code, own in texts.items():
                first = plain(own.get(key, "").split("\\n")[0])
                if len(first) > LONGEST["name"]:
                    yield f"{code}: Name von {name} ist {len(first)} Zeichen lang: {first}"
                called[code][first].add(name.split(":")[1])
    for file in sorted((bp / "entities").rglob("*.json")):
        what = json.loads(file.read_text(encoding="utf-8"))["minecraft:entity"]["description"]
        if what.get("is_spawnable") and what["identifier"].startswith("kingdomsatwar:") and f"item.spawn_egg.entity.{what['identifier']}.name" not in texts["de_DE"]:
            yield f"{what['identifier']}: liegt im Kreativmenü (is_spawnable), aber sein Ei hat keinen Namen"
    for code, found in called.items():
        for name, things in found.items():
            stems = {re.sub(r"^(?:(?:splash_|lingering_)?potion|tipped_arrow)_(?:long_|strong_)?|^embedded_", "", KIN.sub("", KIN.sub("", one))) for one in things}
            if name and len(stems) > 1 and not SAME_NAME.search(" ".join(sorted(things))) and not all(any(a != b and (a.startswith(b) or b.startswith(a)) for b in stems) for a in stems):
                yield f"{code}: „{name}“ heißen verschiedene Dinge: {', '.join(sorted(things)[:5])}"


#: Eine Reihe in vielen Farben oder Größen: dieselbe Sache (und Brustplatte und Rossharnisch aus Stahl, die in der Java-Mod beide „Stahlharnisch“ heißen)
#: Zauberbücher heißen wie bei Minecraft alle gleich; welche Verzauberung darin steckt, steht in der zweiten Zeile (tools/kaw/tomes.py)
#: Banner heißen wie bei Minecraft nach ihrem Grund; welches Wappen darauf ist, steht in der zweiten Zeile (tools/kaw/banners.py)
SAME_NAME = re.compile(r"\bfish_|\bbook_\w+_\d\b|\baetherit_staff|\bstained_window|\bwindow_|\blance_|\bshield_|\bsugar_cap|_banner\b|^steel_barding steel_chestplate$")


def check(bp: Path, rp: Path) -> list:
    texts, bad = load(rp), []
    de, en = texts["de_DE"], texts["en_US"]
    for only, name in ((set(de) - set(en), "en_US"), (set(en) - set(de), "de_DE")):
        bad += [f"{name}: Text {key} fehlt" for key in sorted(only)[:10]]
    for key in sorted(set(de) & set(en)):
        if holes(de[key]) != holes(en[key]):
            bad.append(f"Text {key}: Platzhalter verschieden: {plain(de[key])[:70]!r} / {plain(en[key])[:70]!r}")
        (a, said), (b, told) = figures(de[key], "de_DE"), figures(en[key], "en_US")
        if (off := a - b - told | b - a - said) and not key.startswith(("fish.", "credits.")):
            bad.append(f"Text {key}: deutsch und englisch nennen verschiedene Zahlen ({', '.join(f'{n:g}' for n in sorted(off))}): {plain(de[key])[:70]!r} / {plain(en[key])[:70]!r}")
    for code, own in texts.items():
        for key, text in own.items():
            told = plain(text)
            found = code in augen.KEYS and not augen.FINE.match(key) and augen.KEYS[code].search(told)
            if found:
                bad.append(f"{code}: Text {key} nennt eine Taste („{found[0]}“): {told[:90]}")
            if odd := jsonui.foreign(text.replace("\\n", "")):
                bad.append(f"{code}: Text {key} kippt ganz in die dünne Ersatzschrift wegen „{odd}“ (core/text.js, LETTERS): {told[:90]}")
            if "\\n" in text and not key.startswith(("tip.", "item.")):          # nur Namen von Gegenständen brechen dort um
                bad.append(f"{code}: Text {key} zeigt im Spiel „\\n“ statt eines Umbruchs: {told[:90]}")
            if key.endswith(".one") and (whole := own.get(key[:-4])) and places(text) > places(whole):
                bad.append(f"{code}: {key} hat mehr Platzhalter als {key[:-4]}")
            bare, tap = key.removesuffix(".maus").removesuffix(".pad"), devices.TAP[code].search(devices.ADVICE.sub("", told))
            if key != bare:
                if bare not in own:
                    bad.append(f"{code}: {key} gibt es nur für ein Gerät, der Text für alle fehlt")
                elif holes(own[bare]) != holes(text):
                    bad.append(f"{code}: {key} hat andere Platzhalter als {bare}")
                elif tap and key.endswith(".maus"):
                    bad.append(f"{code}: {key} sagt an der Maus „{tap[0]}“ (von Hand in rp/texts/geraete.{code}.lang): {told[:110]}")
            elif tap and not devices.SHARED.match(key) and f"{key}.maus" not in own:
                bad.append(f"{code}: {key} sagt allen „{tap[0]}“, auch an Maus und Controller: {told[:90]}")
            elif tap and re.match(r"tip\.|item\.|lore\.", key):
                bad.append(f"{code}: {key} steht an einem Gegenstand und sagt „{tap[0]}“ – dort heißt es „Benutzen“ (rp/texts/wortlaut.{code}.lang): {told[:90]}")
            if COORDS.search(told) and not MASTER.match(key):
                bad.append(f"{code}: Text {key} nennt Koordinaten (Entfernung und Richtung: war/compass.js): {told[:90]}")
            if raw := RAW.search(told) or KEYISH.search(told):
                bad.append(f"{code}: Text {key} ist roh („{raw[0]}“): {told[:90]}")
            for line in map(plain, text.split("\\n")):
                for pattern, what in ODD:
                    if (m := pattern.search(line)) and not (what == "ein doppeltes Wort" and TWICE.search(m[0])) and "/kingdomsatwar:" not in line:
                        bad.append(f"{code}: Text {key}: {what} („{m[0].strip()}“): {line[:90]}")
            other = (GERMAN if code == "en_US" else ENGLISH).findall(told)
            if len(set(other)) > 1 and not FOREIGN.match(key) or code == "en_US" and re.search("[äöüÄÖÜß]", told) and not UMLAUTS.search(told):
                bad.append(f"{code}: Text {key} ist in der falschen Sprache ({', '.join(sorted(set(other))) or 'Umlaut'}): {told[:90]}")
            if "/kingdomsatwar:" not in text and (better := wording.finish(key, text, code)) != text:
                bad.append(f"{code}: {key} hat den Schliff verpasst (tools/kaw/wording.py): {told[:80]!r} -> {plain(better)[:80]!r}")
            prose = plain(text.partition("\\n")[2]) if wording.NAMES.match(key) else told      # (Namen heißen wie in der Java-Mod)
            if code == "en_US" and (m := BRITISH.search(prose)) and not AMERICAN.search(m[0]):
                bad.append(f"en_US: Text {key} ist britisch („{m[0]}“, tools/kaw/wording.py): {told[:90]}")
            if key.startswith("tip."):
                for line in text.split("\\n")[1:]:
                    if len(plain(line)) > LONGEST["tip"]:
                        bad.append(f"{code}: {key} hat eine Zeile mit {len(plain(line))} Zeichen (tools/kaw/itemtext.py, wrap): {plain(line)[:90]}")
    for code, own in texts.items():                                              # zwei Fortschritte mit demselben Titel kann in der Liste niemand auseinanderhalten
        titles = defaultdict(list)
        for key, text in own.items():
            if key.startswith("kaw.a.") and f"{key}.d" in own:
                titles[plain(text)].append(key[6:])
        bad += [f"{code}: {len(same)} Fortschritte heißen „{title}“: {', '.join(same)}" for title, same in titles.items() if len(same) > 1]
    theirs = vanilla()
    if theirs:
        known = theirs | set(de)
        bad += [*calls(bp, texts, known), *files(bp, rp, known), *names(bp, texts, known), *bars(bp, texts)]
    return bad


#: Namen und Speisen, die auch englisch so geschrieben werden
UMLAUTS = re.compile(r"Meunière|Flambée|Hélène|Käsespätzle|Glühwein|Röst|Fürst")


def main() -> None:
    out = Path(sys.argv[1])
    bad = check(out / "bp", out / "rp")
    for line in bad:
        print(line)
    print(f"{len(bad)} Fehler in den Texten")
    raise SystemExit(bool(bad))


if __name__ == "__main__":
    main()
