"""Was der Bildschirm sagt, wenn man aufsitzt. Das Spiel sucht dafür zu jedem Wesen einen Text „action.hint.exit.<Kennung>“ – einen fürs Handy, einen fürs Handy mit
Steuerkreuz (scheme) und einen für Tasten (console, dort setzt es die wirkliche Taste ein). Für eigene Wesen kennt es keinen: Dann stünde der Schlüssel selbst über der
Schnellleiste. Wer Reiter trägt, steht in seinem Verhalten (minecraft:rideable); so bekommt auch jeder Neue seinen Hinweis von selbst."""
import json

STEP = 84
SNEAK, JUMP, HIT = ":_input_key.sneak:", ":_input_key.jump:", ":_input_key.attack:"
#: (deutsch, englisch) je Eingabe: am Handy, am Handy mit Steuerkreuz, mit Tasten
DOWN = (("Zum Absteigen: Schleichen", "Sneak to get off"), ("Zum Absteigen den Knopf zum Absteigen antippen", "Tap the dismount button to get off"),
        (f"Absteigen: {SNEAK}", f"Get off: {SNEAK}"))
ABOARD = (("Schleichen: sinken, am Boden absteigen", "Sneak: sink, get off on the ground"),) * 2
DRAGON = (*ABOARD, (f"{JUMP} abheben und steigen · {SNEAK} sinken, am Boden absteigen · {HIT} Odem", f"{JUMP} take off and climb · {SNEAK} sink, get off on the ground · {HIT} breath"))
GRIFFIN = (*ABOARD, (f"{JUMP} abheben und steigen · {SNEAK} sinken, am Boden absteigen", f"{JUMP} take off and climb · {SNEAK} sink, get off on the ground"))
SEAT = (("Zum Aufstehen: Schleichen", "Sneak to stand up"), ("Zum Aufstehen den Knopf zum Absteigen antippen", "Tap the dismount button to stand up"), (f"Aufstehen: {SNEAK}", f"Stand up: {SNEAK}"))
BAT = (("Schleichen: Du wirst wieder du selbst", "Sneak to turn back"),) * 2 + ((f"Zurückverwandeln: {SNEAK}", f"Turn back: {SNEAK}"),)
OWN = {**{f"{e}_dragon": DRAGON for e in ("fire", "ice", "lightning", "nature", "earth", "water")}, "griffin": GRIFFIN, "seat": SEAT, "vampire_bat": BAT}


def carries_players(entity: dict) -> bool:
    groups = [entity.get("components", {}), *entity.get("component_groups", {}).values()]
    return any("player" in (g["minecraft:rideable"].get("family_types") or ["player"]) for g in groups if "minecraft:rideable" in g)


def run(ctx):
    count = 0
    for file in sorted((ctx.bp / "entities").glob("*.json")):
        text = file.read_text(encoding="utf-8")
        if '"minecraft:rideable"' not in text:
            continue
        entity = json.loads(text)["minecraft:entity"]
        space, name = entity["description"]["identifier"].split(":")
        if space == "minecraft" or not carries_players(entity):
            continue
        for kind, words in zip(("", "scheme.", "console."), OWN.get(name, DOWN)):
            for own in (f"{space}:{name}", name):                                       # (mit und ohne Namensraum: So oder so findet das Spiel ihn)
                ctx.text(f"action.hint.exit.{kind}{own}", *words)
        count += 1
    ctx.report(f"{count} Wesen sagen beim Aufsitzen, wie man absteigt")
