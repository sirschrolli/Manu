"""Unsere eigenen Wirkungen am Bildschirm (Blutung, Steinhaut, Ausgeruht …): oben rechts, wo Java sie zeigt, jede mit ihrem Java-Bild. Minecraft zeichnet dort nur seine
eigenen Zustände (als Spalte am rechten Rand); unsere kennt es nicht, und wer eine hatte, las es bisher nur einmal kurz über der Schnellleiste.

    kaw:wirk    w200000000000010     je Wirkung (Reihenfolge ORDER) 2 zu sehen, 1 halb durchsichtig (sie läuft aus und blinkt), 0 nicht da

KEIN BILDWECHSEL: fünfzehn feste Bilder in einer Reihe; was nicht da ist, nimmt keinen Platz ein. Vorgeladen werden sie mit den übrigen (`stock` in anzeigen.py). Wer was hat,
schickt scripts/hero/hud.js aus core/effects.js."""
import json

from PIL import Image

from .anzeigen import cut, own, picture, read
from .common import MOD

STEP = 71
#: Von links nach rechts: erst die guten, ganz außen die schlechten (roter Rahmen; in Java die zweite Reihe)
GOOD = ("well_rested", "second_life", "fae_fortune", "purification", "star_stride", "chaos_frenzy", "ember_skin", "stone_skin", "deep_breath", "garlic_breath")
BAD = ("dented_armor", "flight_ban", "petrifying", "petrified", "bleeding")
ORDER = GOOD + BAD
FOLDER, SIDE = "textures/kaw/gui/wirk", 22


def sign(ctx, name: str) -> Image.Image:
    """Das Bild der Java-Mod auf einem dunklen Schildchen mit farbigem Rand (Java: ein grauer Rahmen), damit man es auch vor hellem Himmel erkennt."""
    icon = Image.open(ctx.source(f"assets/{MOD}/textures/mob_effect/{name}.png")).convert("RGBA")
    if name == "purification":                                   # die beiden Funken sind dort kleine Kreuze: hier Punkte
        for x, y in ((3, 2), (15, 15)):
            for dx, dy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
                icon.putpixel((x + dx, y + dy), (0, 0, 0, 0))
            for dx in (0, 1):
                for dy in (0, 1):
                    icon.putpixel((x + dx, y + dy), (255, 255, 255, 255))
    rim, light = ((150, 46, 44), (206, 84, 70)) if name in BAD else ((74, 88, 128), (122, 142, 188))
    out, last = Image.new("RGBA", (SIDE, SIDE)), SIDE - 1
    for y in range(SIDE):
        for x in range(SIDE):
            edge, corner = min(x, y, last - x, last - y), min(x, last - x) + min(y, last - y)
            if corner == 0:
                continue
            color = (13, 10, 16, 255) if edge == 0 or corner == 2 and edge == 1 else (*(light if y == 1 else rim), 255) if edge == 1 else (22, 18, 32, 200)
            out.putpixel((x, y), color)
    out.alpha_composite(icon, ((SIDE - icon.width) // 2, (SIDE - icon.height) // 2))
    return out


def signs(**place) -> dict:
    """Die Reihe selbst; `place`: wo sie hängt (rechts bündig, sie wächst nach links)."""
    row = [{name: picture(f"{FOLDER}/{name}", [SIDE, SIDE], 1, visible=False, alpha="#alpha", property_bag={"#n": 0, "#alpha": 0}, bindings=[
        read("wirk", cut(i, i + 1), "#n"), own("(0 < #n)", "#visible"), own("(.5 * #n)", "#alpha")])} for i, name in enumerate(ORDER, 1)]
    return {"type": "stack_panel", "orientation": "horizontal", "size": ["100%c", SIDE], "layer": 2, **place, "controls": row}


def run(ctx) -> None:
    for name in ORDER:
        file = ctx.rp / f"{FOLDER}/{name}.png"
        ctx._make_room(file)
        file.parent.mkdir(parents=True, exist_ok=True)
        sign(ctx, name).save(file)
    ctx.write("bp", "scripts/data/effect_signs.js", "// Erzeugt von tools/kaw/wirkzeichen.py: welche eigenen Wirkungen der Bildschirm zeigt, in dieser Reihenfolge (Feld kaw:wirk) – nicht von Hand ändern.\n"
              f"export const SIGNS = {json.dumps(ORDER)};\n")
    ctx.report(f"{len(ORDER)} Zeichen")
