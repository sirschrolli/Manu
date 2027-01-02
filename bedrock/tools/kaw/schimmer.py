"""Was von Wesen ausgeht, solange sie da sind: Schnee rieselt vom Frostgeist, Funken von den Schwingen des Sternenrochens, Asche vom Aschewicht, Feenstaub von den Feen.

In Java streut das jedes Gerät für sich (`isClientSide` im `aiStep` der Wesen). In Bedrock fehlte es bis 1.0.14: Die Scripts laufen auf dem Server, dort steht davon nichts, und je Korn
eine Nachricht an alle wäre zu teuer. Hier streut es wieder das Gerät – als Bewegung, die nur Teilchen auslöst. Das kostet weder den Realm noch die Leitung etwas.

AURA, je Wesen eine Liste von `Grain`: Zahlen wie in Java (`random.nextInt(ticks) == 0`, `getRandomX(wide)`, Höhe in Blöcken oder als Anteil der Größe). Java würfelt gleichmäßig, unsere
Teilchen streuen nach Gauß; umgerechnet ist die Streuung dieselbe."""
import re
from typing import NamedTuple

from . import rig
from .golems import Figure

STEP = 48

#: Weiter weg zeichnet auch Java keine Teilchen
NEAR = "query.distance_from_camera < 32"
NIGHT = "(query.time_of_day > 0.79 || query.time_of_day < 0.21)"


class Grain(NamedTuple):
    name: str                       # Teilchen (particles.py)
    ticks: float                    # im Mittel alle so viele Ticks eins
    wide: float = 0.0               # getRandomX(wide): so viele Breiten des Wesens nach jeder Seite
    high: tuple = (0.0, 1.0)        # von, bis: Anteil seiner Höhe …
    up: tuple | None = None         # … oder Blöcke über den Füßen
    rise: float = 0.0               # Blöcke je Tick nach oben
    when: str = ""                  # Bedingung
    color: int | None = None
    size: float = 1.0
    front: float = 0.0              # Blöcke vor der Mitte
    side: float = 0.0               # streut so viele Blöcke zur Seite statt nach `wide`
    speed: float = 0.0              # in alle Richtungen
    count: int = 1


AURA = {
    # ---- Irrlichter und Feen
    "will_o_wisp": [Grain("glow", 3, 0.6, (0.06, 0.94), rise=0.01), Grain("end_rod", 12, 0, (0.5, 0.5), rise=0.02, speed=0.006)],
    "fae_wisp": [Grain("fae_spark", 3, 0.6, (0.06, 0.94), rise=0.01), Grain("fae_spark", 12, 0, (0.5, 0.5), rise=0.02, speed=0.006)],
    "fairy": [Grain("fae_spark", 4, 0.5, (0.3, 0.9), rise=-0.01), Grain("fae_spark", 2, 1.2, (0.5, 0.5), rise=0.05, when="variable.p_dancing > 0.5")],
    "thorn_wight": [Grain("fae_spark", 5, 0.5, (0.55, 0.85), rise=0.005)],
    "moon_moth": [Grain("fae_spark", 3, 0, (0.4, 0.4), rise=-0.02)],
    "light_dove": [Grain("fae_spark", 2, 0, up=(0.1, 0.1), rise=-0.01)],
    # ---- Schattenwelt
    "glimmer_moth": [Grain("dust", 6, 0, (0.3, 0.3), rise=-0.02, color=0x8ADCFF, size=0.55)],
    "shade_stalker": [Grain("smoke", 6, 0.6, rise=0.02)],
    "soul_heron": [Grain("soul_fire_flame", 14, 0.6, up=(1.0, 1.8), rise=-0.02, when="variable.p_flying < 0.5"), Grain("soul_fire_flame", 2, 0.6, up=(1.0, 1.8), rise=-0.02, when="variable.p_flying >= 0.5")],
    "night_ram": [Grain("dust", 50, 0, up=(1.02, 1.02), color=0xD4E2FF, size=0.6, front=1.3, speed=0.012, count=4)],
    # ---- Leere und Ende
    "star_ray": [Grain("end_rod", 4, up=(0.2, 0.2), rise=-0.01, side=1.9)],
    "star_spiderling": [Grain("dust", 6, 0.6, (0.6, 0.6), color=0xB8D4FF, size=0.6, when="query.property('kingdomsatwar:moos') == 0")],
    "shard_warden": [Grain("end_rod", 4, up=(2.05, 2.05), rise=0.02, front=0.45, when="variable.p_open > 0.5")],
    "void_maw": [Grain("end_rod", 5, 0.8, up=(0.0, 0.6), rise=-0.02, when="variable.p_open < 0.5"), Grain("portal", 0.8, 0, up=(0.2, 2.2), side=2.4, speed=0.06, when="variable.p_open >= 0.5")],
    "rift_hound": [Grain("portal", 10, 0.5, up=(0.6, 1.2), speed=0.05)],
    "chorus_maw": [Grain("portal", 4, 0.4, up=(2.0, 2.0), rise=0.1, when="variable.p_open > 0.5")],
    # ---- Unterwelt
    "ash_wraith": [Grain("white_ash", 2, 0.6, (0.2, 0.9), rise=-0.02), Grain("smoke", 3, up=(0.1, 0.1), rise=-0.01, side=0.2), Grain("soul_fire_flame", 10, 0.8, (0.45, 0.45), rise=0.01)],
    "ember_wyrm": [Grain("small_flame", 6, 0.8, (0.5, 1.0), rise=0.03), Grain("smoke", 12, 0.8, (0.5, 1.0), rise=0.03)],
    # ---- Oberwelt
    "mire_shambler": [Grain("dripping_water", 6, 0.7, (0.3, 0.9), when="variable.p_sunk < 0.5")],
    "vampire": [Grain("dust", 14, 0.6, rise=0.01, color=0x6A0A14, size=0.6, when=NIGHT)],
    "ghost_hound": [Grain("white_ash", 4, 0.6, up=(0.2, 0.2))],
    "ghost_rider": [Grain("white_ash", 4.5, 0.6, (0.1, 0.7)), Grain("soul_fire_flame", 18, 0.6, (0.1, 0.7)), Grain("end_rod", 18, 0.6, (0.1, 0.7))],
    "village_ghost": [Grain("soul", 18, 0.5, up=(0.2, 1.8), rise=0.02, when="query.property('kingdomsatwar:shown') && !query.property('kingdomsatwar:farewell')"),
                      Grain("soul", 2, 0.6, rise=0.06, when="query.property('kingdomsatwar:farewell')")],
    # ---- Meer
    "glow_jellyfish": [Grain("glow", 12, 0.6, up=(0.0, 0.6), rise=0.01, when="query.is_in_water")],
    "manta_ray": [Grain("bubble", 6, up=(0.2, 0.2), rise=0.02, side=1.9, when="query.is_in_water && query.ground_speed > 1")],
    # ---- Verliese
    "deep_eel": [Grain("bubble", 3, 0.8, up=(0.0, 0.4), rise=0.02, when="query.is_in_water"), Grain("electric_spark", 10, 0.8, up=(0.0, 0.4), rise=0.02, when="!query.is_in_water")],
    "frost_spirit": [Grain("snowflake", 3, 0.6, up=(0.0, 1.4), rise=-0.03)],
    "soot_wing": [Grain("ash", 5.33, 1.2, (0.4, 0.4), rise=-0.02), Grain("small_flame", 16, 1.2, (0.4, 0.4), rise=-0.02)],
    "wailing_spirit": [Grain("white_ash", 3, 0.5, up=(0.2, 0.2), rise=-0.02)],
}


def scale_of(f):
    """So groß zeichnet das Gerät das Modell (die Stellen am Knochen wachsen mit)."""
    found = re.match(r"\s*(\d+(?:\.\d+)?)", str(f.scripts.get("scale", 1)))
    return float(found[1]) if found else 1.0


def script(grain, width, spread):
    say = {"count": grain.count, "spread.x": grain.side * 0.577 or grain.wide * width * 0.577, "spread.y": spread, "spread.z": 0 if grain.side else grain.wide * width * 0.577,
           "motion.x": 0, "motion.y": grain.rise, "motion.z": 0, "speed": grain.speed, "size": grain.size}
    if grain.color is not None:
        say.update({f"color.{c}": (grain.color >> shift & 255) / 255 for c, shift in (("r", 16), ("g", 8), ("b", 0))})
    return " ".join(f"variable.{name} = {rig.rnd(x, 4)};" for name, x in say.items())


def give(f, grains, width, height):
    size, root = scale_of(f), next(b for b in f.model()["bones"] if b["name"] == "root")
    for i, grain in enumerate(grains):
        low, high = grain.up or (grain.high[0] * height, grain.high[1] * height)
        spot, key = f"aura_{i}", f"aura_{grain.name}"
        # (die Wurzel jeder Fassung des Modells: Schon verschweißte Gestalten haben ihre eigene)
        for model in f.models:
            for bone in model["bones"]:
                if bone["name"] == root["name"]:
                    bone.setdefault("locators", {})[spot] = rig.vec(0, (low + high) * 8 / size, -grain.front * 16 / size)
        f.look.setdefault("particle_effects", {})[key] = f"kingdomsatwar:{grain.name}"
        puff = {"effect": key, "locator": spot, "bind_to_actor": False, "pre_effect_script": script(grain, width, (high - low) * 0.289)}
        when = f"{NEAR} && ({grain.when})" if "||" in grain.when else f"{NEAR} && {grain.when}" if grain.when else NEAR
        f.play(spot, None, when=when, animation_length=rig.rnd(max(grain.ticks, 1) / 20), particle_effects={"0.0": {**puff}})


def breath(f):
    """Heult der Werwolf, steigt sein Atem in der kalten Nachtluft auf."""
    howl = f.animations.get(f"animation.kaw.{f.name}.howl")
    if not howl:
        return
    head = next(b for b in f.model()["bones"] if b["name"] == "head")
    for model in f.models:
        for bone in model["bones"]:
            if bone["name"] == "head":
                bone.setdefault("locators", {})["atem"] = rig.vec(head["pivot"][0], head["pivot"][1] + 4, head["pivot"][2] - 14)
    f.look.setdefault("particle_effects", {})["atem"] = "kingdomsatwar:white_smoke"
    steam = {"effect": "atem", "locator": "atem", "bind_to_actor": False, "pre_effect_script": "variable.count = 1; variable.motion.x = 0; variable.motion.y = 0.03; variable.motion.z = 0;"}
    howl["particle_effects"] = {f"{0.4 + 0.3 * i:.1f}": dict(steam) for i in range(int(howl.get("animation_length", 2) / 0.3) - 2)}


def run(ctx):
    done = 0
    for name, grains in AURA.items():
        f, body = Figure(ctx, name), ctx.entities.get(f"kingdomsatwar:{name}")
        if f.ready and body:
            give(f, grains, body["width"], body["height"])
            f.save()
            done += 1
    f = Figure(ctx, "werewolf")
    if f.ready:
        breath(f)
        f.save()
    ctx.report(f"von {done} Wesen rieselt, glimmt oder tropft es")
