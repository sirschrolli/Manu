#!/usr/bin/env python3
"""Was liest ein Spieler? augen.py PROTOKOLL… --paket ORDNER [--alles] [--englisch] [--wo TEXT]

Setzt aus dem Protokoll einer Probe, die mitliest (scripts/tests/lib/augen.js), jedes Fenster und jede Nachricht wieder zusammen, übersetzt sie mit den
Sprachdateien des Pakets (und denen des Spiels) und meldet, was auf einem Handy stört: Tasten, die es dort nicht gibt, Knöpfe mit zu langen Zeilen,
Fenster, in denen man rollen muss, zu lange Titel, Schlüssel ohne Text. `--alles` zeigt auch, was in Ordnung ist."""
import argparse
import json
import os
import re
import sys
from collections import Counter
from pathlib import Path

sys.dont_write_bytecode = True
#: Maße des Fensters von Bedrock (ui/server_form.json, 225 × 200): Ein Knopf zeigt zwei Zeilen Text, was darüber hinausgeht, ist abgeschnitten. In eine Zeile passen
#: 156 Bildpunkte neben einem Bild, 190 ohne (gut 30 oder 36 Zeichen), in den Titel 205.
PICTURED, PLAIN, TITLE, LINES = 156, 190, 205, 2
#: Knöpfe ohne langes Rollen; Bildpunkte in der Zeile über der Schnellleiste (ein Handy ist rund 600 breit), im großen Titel (vierfache Schrift) und in der Zeile
#: darunter (doppelte)
BUTTONS, BAR, BIG, SMALL = 8, 540, 145, 270
#: Breite der Zeichen (samt Abstand); alle anderen 6
WIDTHS = {2: "!',.:;i|·", 3: "l`’‘", 4: " \"()*[]It{}„“”", 5: "fk<>", 7: "@~«»", 9: "—…→←↑↓↗↘↖↙★☆✔♛"}
NARROW = {c: n for n, chars in WIDTHS.items() for c in chars}
#: Tasten, Maus und Befehle, die es auf einem Handy nicht gibt (auch für tools/check.py)
KEYS = {
    "de_DE": re.compile(r"[Rr]echtsklick|[Ll]inksklick|\b[Kk]lick(?:e|en|t)?\b|\w*klicken\b|\bUmschalt(?:taste)?\b|\bStrg\b|\bShift\b|\bMaus(?:taste|rad|zeiger)?\b|\w*[Tt]aste(?:n)?\b|\bEsc\b|\bW/S\b|\bTaste [A-Z]\b|(?<![\w/])/(?:kaw|g|tell|gamemode)\b"),
    "en_US": re.compile(r"\b[Rr]ight[- ]?[Cc]lick\w*|\b[Ll]eft[- ]?[Cc]lick\w*|\b[Cc]lick(?:ing)?\b|\bCtrl\b|\bShift(?:-| ?\+|:)|\b[Mm]ouse\b|\b[Ss]pace ?bar\b|\bSpace(?:\)| or|:)|\bEsc\b|\bW/S\b|\b[Pp]ress [A-Z%]\w?\b|\b[\w-]+ key\b(?= opens)|\b(?:Inventory|chronicle|pat|ability) key\b|(?<![\w/])/(?:kaw|g|tell|gamemode)\b"),
}
#: … und was nur so ähnlich aussieht
#: (die Tasten des Helden stehen nur dort, wo jemand Tastatur und Maus hat: hero/book_key.js, hero/tree_view.js, core/hub.js, seine Einstellungen; die Minispiele haben je Gerät eine eigene Zeile, und „….maus“ liest nur, wer eine Maus hat: tools/kaw/devices.py)
FINE = re.compile(r"^(subtitles\.|sound\.|dungeon\.kingdomsatwar\.bane\.whispering_walls|instrument\.|credits"
                  r"|kaw\.hub\.tip\.keys|kaw\.story\.welcome\.key$|kaw\.hero\.(keys\.|trigger\.book|settings\.(book_key|emote)|tree\.click|worn\.click)|handwerk\.spiel\.(?:\w+\.)+[0-3]$|handwerk\.spiel\.wie\.(?:maus\.|heat$)|.+\.(?:maus|pad)$"
                  # (kommen mit, weil ein Script den Anfang des Schlüssels nennt, stehen aber nur in Javas Fenstern)
                  r"|gui\.kingdomsatwar\.(?:ability_wheel\.hint_|fishing\.hint$)|kitchen\.kingdomsatwar\.hint\.stir$|kaw\.hero\.abilities\.round\.hint$)")


def texts(paket: Path, code: str) -> dict:
    out = {}
    spiel = Path(os.environ.get("BEDROCK_SAMPLES", "/home/claude/mojang/bedrock-samples")) / f"resource_pack/texts/{code}.lang"
    for file in (spiel, paket / f"rp/texts/{code}.lang"):
        if file.is_file():
            for line in file.read_text(encoding="utf-8-sig").splitlines():
                if "=" in line and not line.startswith("#"):
                    key, value = line.split("=", 1)
                    out[key] = value.split("\t#")[0]
    return out


class Reader:
    def __init__(self, book: dict):
        self.book, self.missing = book, Counter()

    def read(self, part) -> str:
        if part is None:
            return ""
        if not isinstance(part, dict):
            return str(part)
        if "rawtext" in part:
            return "".join(self.read(p) for p in part["rawtext"])
        if "translate" in part:
            key = part["translate"].lstrip("%")
            pattern = self.book.get(key)
            if pattern is None:
                self.missing[key] += 1
                pattern = part["translate"]
            given = part.get("with", [])
            values = [self.read(v) for v in (given.get("rawtext", []) if isinstance(given, dict) else given)]
            queue = iter(values)
            return re.sub(r"%%|%(?:(\d)\$)?[sd]", lambda m: "%" if m[0] == "%%" else values[int(m[1]) - 1] if m[1] and int(m[1]) <= len(values) else next(queue, "") if not m[1] else "", pattern)
        return str(part.get("text", ""))


def plain(text: str) -> str:
    return re.sub("§.", "", text)


def pixels(text: str) -> int:
    """Breite einer Zeile in Bildpunkten; fette Schrift (§l) ist einen breiter, unsere Bildzeichen sind etwa so breit wie hoch."""
    total, bold, i = 0, False, 0
    while i < len(text):
        c = text[i]
        if c == "§" and i + 1 < len(text):
            bold = text[i + 1] == "l" or bold and text[i + 1] != "r"
            i += 2
            continue
        total += (10 if 0xE000 <= ord(c) < 0xF900 else NARROW.get(c, 6)) + bold
        i += 1
    return total


def wrapped(text: str, limit: int) -> int:
    """Auf wie viele Zeilen das Spiel den Text umbricht."""
    count = 0
    for line in text.split("\n"):
        count, now = count + 1, 0
        for word in line.split(" "):
            wide = pixels(word)
            if now and now + 4 + wide > limit:
                count, now = count + 1, wide
            else:
                now += wide + (4 if now else 0)
    return count


def collect(files) -> list:
    out = []
    for file in files:
        parts = {}
        for line in Path(file).read_text(encoding="utf-8", errors="replace").splitlines():
            m = re.search(r"\[KAW\] AUGE (\d+) (\d+)/(\d+) (.*)$", line)
            if not m:
                continue
            parts.setdefault(int(m[1]), {})[int(m[2])] = m[4]
            if len(parts[int(m[1])]) == int(m[3]):
                own = parts.pop(int(m[1]))
                try:
                    out.append(json.loads("".join(own[i] for i in sorted(own))))
                except ValueError as error:
                    print("!! unlesbar:", error, "".join(own[i] for i in sorted(own))[:120])
    return out


def touched(view: dict) -> dict:
    """Dasselbe Fenster am Handy: Wer mitliest, hat eine Maus und bekommt die Texte dafür („….maus“, tools/kaw/devices.py) – Tasten stören nur im Text für alle."""
    return json.loads(re.sub(r'\.(?:maus|pad)(?=")', "", json.dumps(view, ensure_ascii=False)))


def judge(view: dict, reader: Reader, code: str) -> tuple:
    """(Zeilen zum Zeigen, Beanstandungen)"""
    bad, show, read = [], [], reader.read
    everything = []
    if view["k"] == "fenster":
        title = read(view.get("title"))
        show.append(f"┌ {title}")
        everything.append(title)
        if pixels(title) > TITLE:
            bad.append(f"Titel zu lang: {plain(title)}")
        if view.get("body") is not None:
            body = read(view["body"])
            everything.append(body)
            show += [f"│ {line}" for line in body.split("\n")]
            if body.count("\n") > 16 and view.get("entries"):
                bad.append(f"{body.count(chr(10)) + 1} Zeilen Text vor den Knöpfen")
        taps = 0
        for entry in view.get("entries", []):
            if entry.get("divider"):
                show.append("├──")
                continue
            text = read(entry.get("header") if entry.get("header") is not None else entry.get("text"))
            if entry.get("info") is not None:
                text += "\n" + read(entry["info"])
            everything.append(text)
            if entry.get("tap"):
                taps += 1
                show += [f"│ [{'▪' if entry.get('icon') else ' '}] {text}".replace("\n", "\n│       ")]
                need = wrapped(text, PICTURED if entry.get("icon") else PLAIN)
                if need > LINES:
                    bad.append(f"Knopf braucht {need} Zeilen: {plain(text)!r}")
            else:
                show.append(f"│ {text}")
        if taps > BUTTONS:
            bad.append(f"{taps} Knöpfe")
        for field in view.get("fields", []):
            label = read(field.get("label"))
            options = [read(o) for o in field.get("options") or []]
            everything += [label, *options]
            show.append(f"│ <{field['type']}> {label} {' | '.join(options)}")
            if any(pixels(o) > PLAIN for o in options):
                bad.append(f"Auswahl zu lang: {plain(max(options, key=pixels))}")
        for name in ("submit", "yes", "no"):
            if view.get(name) is not None:
                text = read(view[name])
                everything.append(text)
                show.append(f"│ ({name}) {text}")
                if wrapped(text, PLAIN) > LINES:
                    bad.append(f"Knopf zu lang: {plain(text)}")
    else:
        text, more = read(view.get("text")), read(view.get("more"))
        everything += [text, more]
        show.append(f"{view['k']}: {text}" + (f"  //  {more}" if more else ""))
        if view["k"] == "bar" and any(pixels(line) > BAR for line in text.split("\n")):
            bad.append(f"Leiste zu lang: {plain(text)}")
        if view["k"] == "title":
            if any(pixels(line) > BIG for line in text.split("\n")):
                bad.append(f"großer Titel zu lang: {plain(text)}")
            if any(pixels(line) > SMALL for line in more.split("\n")):
                bad.append(f"Untertitel zu lang: {plain(more)}")
    for text in everything:
        for m in re.finditer(r"\bundefined\b|\bNaN\b|\[object", plain(text)):
            bad.append(f"kein Text: {plain(text)[max(0, m.start() - 40):m.end() + 10]!r}")
        for m in KEYS[code].finditer(plain(text)):
            bad.append(f"Taste „{m[0]}“: {plain(text)[max(0, m.start() - 40):m.end() + 40]!r}")
    return show, bad


def main() -> None:
    p = argparse.ArgumentParser()
    p.add_argument("protokoll", nargs="+")
    p.add_argument("--paket", required=True)
    p.add_argument("--alles", action="store_true")
    p.add_argument("--englisch", action="store_true")
    p.add_argument("--wo", default="")
    a = p.parse_args()
    views = [v for v in collect(a.protokoll) if a.wo.lower() in v.get("w", "").lower()]
    total = 0
    for code in ("en_US",) if a.englisch else ("de_DE", "en_US"):
        reader, last = Reader(texts(Path(a.paket), code)), None
        print(f"===== {code}: {len(views)} Fenster und Nachrichten")
        told = set()
        for view in views:
            show, bad = judge(view, reader, code)
            if (touch := touched(view)) != view:
                bad = [b for b in bad if not b.startswith("Taste ")] + [b for b in judge(touch, reader, code)[1] if b.startswith("Taste ")]
            bad = [b for b in dict.fromkeys(bad) if b not in told]
            told.update(bad)
            total += len(bad)
            if not bad and not (a.alles and code == ("en_US" if a.englisch else "de_DE")):
                continue
            if view.get("w") != last:
                last = view.get("w")
                print(f"\n### {last}")
            if a.alles:
                print("\n".join(show))
            else:
                print(show[0])
            for b in bad:
                print("   !!", b)
        for key, n in reader.missing.most_common(40):
            print(f"!! kein Text: {key} ({n}×)")
    print(f"{total} Beanstandungen")


if __name__ == "__main__":
    main()
