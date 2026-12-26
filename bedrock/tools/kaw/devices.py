"""Anweisungen für jedes Gerät. Die Texte sagen „antippen“ – das gilt am Handy. Wer mit Maus oder Controller spielt, liest dieselbe Anweisung mit dem, was er
wirklich drückt: Zu jedem Text mit „antippen“ entstehen hier „….maus“ und „….pad“, und core/text.js (`suited`) nimmt den, der zu seinem Gerät passt.

    kaw.begleiter.hint        Antippen: sitzen oder folgen
    kaw.begleiter.hint.maus   Rechtsklick: sitzen oder folgen
    kaw.begleiter.hint.pad    LT/L2: sitzen oder folgen

In einem Fenster klickt die Maus einfach (`WORLD` sagt, was draußen in der Welt geschieht). Wo die Regeln keinen guten Satz ergeben, steht der Text von Hand in
rp/texts/geraete.*.lang. Gegenstände zeigen allen denselben Text: Dort heißt es „Benutzen“ (tools/kaw/itemtext.py)."""
import re

#: Was draußen in der Welt geschieht: Dort benutzt man etwas (rechte Maustaste, linke Schultertaste). Alles andere steht in einem Fenster.
WORLD = re.compile(r"^(?:kaw\.(?:begleiter|story|tome|war)\.|kaw\.town\.(?:architect|founded|plan|start)\b|kaw\.hero\.(?:keys\.tap_pet|reward\.pat|settings\.pat)"
                   r"|gui\.kingdomsatwar\.(?:architect\.|jail\.empty|town\.(?:build\.castle_pieces|hire\.trader|plans\.empty)|waystone_compass\.(?:free_hint|hint1))"
                   r"|(?:hero|message|realm|siege)\.kingdomsatwar\.)")
#: Namen, Beschreibungen und Knöpfe des Spiels zeigen allen dasselbe; die Minispiele haben für jedes Gerät längst eigene Texte (craft/play.js)
SHARED = re.compile(r"^(?:(?:tip|item|tile|lore|action|entity|subtitles)\.|handwerk\.spiel\.|kaw\.(?:hero\.keys\.strike|war\.siege\.controls\.touch)$)")
#: Nur wer eine Tastatur hat, liest diese Texte: Hier darf die Taste stehen
KEYBOARD = re.compile(r"^kaw\.(?:hub\.tip\.keys$|story\.welcome\.key$|hero\.(?:keys\.|trigger\.book|settings\.(?:book_key|emote)|tree\.click|worn\.click))")
#: Das Banner steht draußen, auch wenn ein Fenster davon spricht
BANNER = {"de_DE": re.compile(r"\b[Tt]ippe \w+ (?:Stadtb|B)anner an\b"), "en_US": re.compile(r"\b[Tt]ap (?:your|the|a) (?:town )?banner\b")}
#: Hier wird getippt
TAP = {"de_DE": re.compile(r"\b(?:[Aa]n)?[Tt]ipp(?:en|e|t|st)?\b|\b[Tt]ipp (?=sie|ihn|es)"), "en_US": re.compile(r"\b[Tt]ap(?:ping|s)?\b")}
#: „Tipp: …“ ist ein guter Rat
ADVICE = re.compile(r"\bTipp:")

TOUCH = {                                                                  # wer für alle „klicken“ geschrieben hat, meint „antippen“
    "de_DE": [(r"\banklicken\b", "antippen"), (r"\bAnklicken\b", "Antippen"), (r"\bangeklickt\b", "angetippt"), (r"\bklicke?\b", "tippe"), (r"\bKlicke?\b(?!:)", "Tippe"), (r"\bKlick:", "Antippen:")],
    "en_US": [(r"\bclick\b", "tap"), (r"\bClick\b", "Tap")],
}
THING = r"(?!mit\b|auf\b|um\b|damit\b)([^,:.–]+?)"
CLICK = {                                                                  # ein Fenster, die Maus
    "de_DE": [(r"\bAntippen:", "Klick:"), (r"\bantippen\b", "anklicken"), (r"\bAntippen\b", "Anklicken"), (r"\btippe\b", "klicke"), (r"\bTippe\b", "Klicke")],
    "en_US": [(r"\btap\b", "click"), (r"\bTap\b", "Click")],
}
PRESS = {                                                                  # ein Fenster, der Controller
    "de_DE": [(rf"\btippe {THING} an\b", r"wähle \1 aus"), (rf"\bTippe {THING} an\b", r"Wähle \1 aus"), (r"\btippe (hier )?auf ", r"wähle \1"),
              (r"\btippe an(?=,)", "wähle aus"), (r"\bTippe an(?=,)", "Wähle aus"), (r"\bantippen\b", "drücken"),
              (r"\bAntippen\b", "Drücken"), (r"\btippe\b", "drücke"), (r"\bTippe\b", "Drücke")],
    "en_US": [(r"\btap (?=a\b|an\b|the\b|one\b|someone\b|what\b|your\b)", "select "), (r"\bTap (?=a\b|an\b|the\b|one\b|someone\b|what\b|your\b)", "Select "), (r"\btap\b", "press"), (r"\bTap\b", "Press")],
}
USE = {                                                                    # draußen, die Maus
    "de_DE": [(rf"\btippe {THING} an (?=und\b)", r"klicke \1 mit rechts an "), (rf"\bTippe {THING} an (?=und\b)", r"Klicke \1 mit rechts an "),
              (r"\b[Gg]educkt antippen\b", "Ducken + Rechtsklick"), (r"\bDucken \+ [Aa]ntippen\b", "Ducken + Rechtsklick"),
              (rf"\b[Tt]ippe mit (de[mr] \w+) {THING} an\b", r"Rechtsklick mit \1 auf \2"), (rf"\b[Tt]ippe {THING} an\b", r"Rechtsklick auf \1"),
              (r"\b[Aa]ntippen(?=:| zum\b| mit\b|$)", "Rechtsklick")],
    "en_US": [(r"\btap with it\b", "right-click"), (r"\btap\b", "right-click"), (r"\bTap\b", "Right-click")],
}
TRIGGER = {                                                                # draußen, der Controller: aus dem Text für die Maus
    "de_DE": [(r"\bklicke ([^,:.–]+?) mit rechts an\b", r"benutze \1 mit LT/L2"), (r"\bKlicke ([^,:.–]+?) mit rechts an\b", r"Benutze \1 mit LT/L2"), (r"\b(?:die )?rechte Maustaste\b", "LT/L2"), (r"\b(N|n)och ein Rechtsklick\b", r"\1och einmal LT/L2"), (r"\b(?:[Ee]in(?:em)? )?Rechtsklick\b", "LT/L2")],
    "en_US": [(r"\b([Ss])neak and right-click(?=:)", r"\1neak + LT/L2"), (r"\+ right-click\b", "+ LT/L2"), (r"\band right-click(?=:)", "and press LT/L2"),
              (r"\b[Rr]ight-click(?=:)", "LT/L2"),
              (r"\bright-click (?=the\b|a\b|an\b|it\b|any\b|two\b|your\b)", "press LT/L2 on "), (r"\bRight-click (?=the\b|a\b|an\b|it\b|any\b|two\b|your\b)", "Press LT/L2 on "),
              (r"\bright-click\b", "press LT/L2"), (r"\bRight-click\b", "Press LT/L2")],
}


def turned(text: str, rules: list) -> str:
    for pattern, word in rules:
        text = re.sub(pattern, word, text)
    return text


def outside(key: str, text: str, code: str) -> bool:
    return bool(WORLD.match(key) or BANNER[code].search(text))


def variants(key: str, text: str, code: str) -> dict:
    """Derselbe Satz für Maus und Controller."""
    if outside(key, text, code):
        mouse = turned(text, USE[code])
        return {".maus": mouse, ".pad": turned(mouse, TRIGGER[code])}
    return {".maus": turned(text, CLICK[code]), ".pad": turned(text, PRESS[code])}


def run(ctx) -> list:
    """Ergänzt die Texte beider Sprachen und gibt die Schlüssel zurück, die es für Maus und Controller eigens gibt. Was von Hand geschrieben ist, bleibt."""
    for code, texts in ctx.lang.items():
        for key, text in texts.items():
            if re.search("[Kk]lick" if code == "de_DE" else r"\b[Cc]lick\b", text) and not re.search("[Rr]echtsklick|[Ll]inksklick|[Rr]ight-|[Ll]eft-", text) \
                    and not (SHARED.match(key) or KEYBOARD.match(key) or key.endswith((".maus", ".pad"))):
                texts[key] = turned(text, TOUCH[code])
    keys = {key for code, texts in ctx.lang.items() for key, text in texts.items()
            if not SHARED.match(key) and not key.endswith((".maus", ".pad")) and TAP[code].search(ADVICE.sub("", text))}
    keys |= {key.rsplit(".", 1)[0] for texts in ctx.lang.values() for key in texts if key.endswith((".maus", ".pad"))}
    for key in sorted(keys):
        for code, texts in ctx.lang.items():
            if key not in texts:
                ctx.warn(f"Text für Maus und Controller, aber keiner für alle: {key} ({code})")
                texts[key] = texts.get(f"{key}.maus", key)
            by_rule = variants(key, texts[key], code)
            mouse = texts.setdefault(f"{key}.maus", by_rule[".maus"])
            texts.setdefault(f"{key}.pad", turned(mouse, TRIGGER[code]) if outside(key, texts[key], code) else by_rule[".pad"])
    return sorted(keys)
