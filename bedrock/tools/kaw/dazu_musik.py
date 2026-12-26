"""Die eigenen Musikstücke der Landschaften, die es nur in Bedrock gibt: komponiert in tools/musik_neuland.py, fertig gespielt in export/musik. Wann sie erklingen, entscheidet
ambience/music.js (kurz nach dem Betreten und dann im Wechsel mit der Musik des Spiels)."""
from .common import BEDROCK, MOD

PIECES = ("wisteria_vale", "dragon_graveyard")


def fill(d) -> None:
    there = [name for name in PIECES if (BEDROCK / f"export/musik/{name}.ogg").is_file()]
    for name in there:
        d.file(f"assets/{MOD}/sounds/music/{name}.ogg", (BEDROCK / f"export/musik/{name}.ogg").read_bytes())
    d.change(f"assets/{MOD}/sounds.json", lambda sounds: sounds.update({f"music.{name}": {"sounds": [{"name": f"{MOD}:music/{name}", "stream": True}]} for name in there}))
