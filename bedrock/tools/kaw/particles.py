"""Teilchen: die zwanzig eigenen der Java-Mod und alle von Minecraft, die ihr Quelltext benutzt, als Bedrock-Teilchen `kingdomsatwar:<name>`.

Jedes nimmt dieselben Angaben entgegen (als Molang-Variablen; `particle()` in core/fx.js setzt sie), mit derselben Bedeutung wie in Java
`ServerLevel.sendParticles`: count (wie viele), spread (Streuung um den Ort, Gauß), speed (Streuung der Geschwindigkeit, Blöcke je Tick), motion
(feste Geschwindigkeit, Blöcke je Tick), color (färbt ein), size und life (Vielfache). Ein einziger Aufruf erzeugt also die ganze Wolke – das schont das
Handy und das Netz.

Bewegung, Größe und Dauer stammen aus den Teilchen-Klassen der Java-Fassung: Schwerkraft g heißt dort je Tick −0,04·g, Reibung f je Tick mal f; hier
wird daraus eine Beschleunigung (−16·g Blöcke/s²) und ein Luftwiderstand (−20·ln f). Bilder: eigene aus textures/particle (als Streifen gepackt) oder ein
paar hier gezeichnete; bei den Teilchen von Minecraft verweist `texture` auf das Bild im Spiel, kopiert wird nichts."""
import json
import math
import re

from . import funkeln
from .common import MOD

FORMAT = "1.26.10"
SHEET = "textures/particle/particles"

R1, R2, R3, R4 = (f"variable.particle_random_{i}" for i in range(1, 5))
AGE = "(variable.particle_age / variable.particle_lifetime)"
GAUSS = "(math.random(-1, 1) + math.random(-1, 1) + math.random(-1, 1))"
#: Größe eines gewöhnlichen Teilchens in Java: 0,1 bis 0,2 (halbe Kantenlänge)
QUAD = f"(0.1 + {R3} * 0.1)"


def ticks(a, low=0.2, high=1.0, more=0):
    """Dauer in Sekunden aus der üblichen Java-Formel a / Zufall(low, high) + more (Ticks)."""
    return f"({a} / math.random({low}, {high}) + {more}) / 20"


def between(low, high):
    return f"math.random({low}, {high}) / 20"


class Sprite:
    """Ein Bild oder Bilderstreifen: `frames` > 1 läuft über die Lebensdauer ab."""

    def __init__(self, texture=SHEET, width=128, height=128, at=(0, 0), size=(8, 8), step=None, frames=1):
        self.texture, self.width, self.height, self.at, self.size, self.step, self.frames = texture, width, height, at, size, step, frames

    def uv(self):
        out = {"texture_width": self.width, "texture_height": self.height, "uv": list(self.at), "uv_size": list(self.size)}
        if self.frames > 1:
            out["flipbook"] = {"base_UV": list(self.at), "size_UV": list(self.size), "step_UV": list(self.step), "frames_per_second": 8, "max_frame": self.frames, "stretch_to_lifetime": True}
        return out


def column(texture, size, frames):
    return Sprite(texture, size, size * frames, (0, 0), (size, size), (0, size), frames)


SMOKE = Sprite(at=(56, 0), step=(-8, 0), frames=8)
SPRITES = {
    "smoke": SMOKE, "speck": Sprite(at=(f"math.floor({R1} * 7.99) * 8", 0)), "flame": Sprite(at=(0, 24)), "soul_flame": Sprite(at=(16, 24)), "lava": Sprite(at=(10, 26), size=(4, 4)),
    "splash": Sprite(at=(f"24 + math.floor({R1} * 3.99) * 8", 8)), "bubble": Sprite(at=(0, 16)), "note": Sprite(at=(0, 32)), "magic_crit": Sprite(at=(16, 32)), "heart": Sprite(at=(0, 40)),
    "angry": Sprite(at=(8, 40)), "glint": Sprite(at=(16, 40)), "glow": Sprite(at=(16, 48)), "drip": Sprite(at=(8, 56)), "spell": Sprite(at=(56, 64), step=(-8, 0), frames=8),
    "witch": Sprite(at=(56, 72), step=(-8, 0), frames=8), "crit": Sprite(at=(0, 72), step=(8, 0), frames=8), "explosion": Sprite(at=(0, 80), step=(8, 0), frames=16),
    "glitter": Sprite(at=(56, 88), step=(-8, 0), frames=8), "spark": Sprite(at=(64, 96), step=(-8, 0), frames=9),
    "letter": Sprite(at=(f"{R3} < 0.5 ? math.floor({R2} * 14.99) * 8 + 8 : math.floor({R2} * 10.99) * 8", f"{R3} < 0.5 ? 112 : 120")),
    "soul": column("textures/particle/soul", 16, 11), "sculk_soul": column("textures/particle/sculk_soul", 16, 11), "sculk_pop": column("textures/particle/sculk_charge_pop", 16, 4),
    "sonic": column("textures/particle/sonic_explosion", 32, 16), "gust": Sprite("textures/particle/gust", 384, 32, (0, 0), (32, 32), (32, 0), 12),
    "campfire": Sprite("textures/particle/campfire_smoke", 1, 12, (0, f"math.floor({R2} * 11.99)"), (1, 1)),
    "petal": Sprite("textures/particle/cherry_petal_atlas", 12, 9, (f"math.floor({R1} * 3.99) * 3", f"math.floor({R2} * 2.99) * 3"), (3, 3)),
    "leaf": Sprite("textures/particle/biome_tinted_leaves_atlas", 28, 21, (f"math.floor({R1} * 3.99) * 7", f"math.floor({R2} * 2.99) * 7"), (7, 7)),
    "pixel": Sprite("textures/particle/pixel", 1, 1, (0, 0), (1, 1)),
}

#: Material: Ausschnitt (hart), Überblenden (durchscheinend)
CUT, BLEND = "particles_alpha", "particles_blend"


def fx(sprite, life, size=QUAD, gravity=0.0, friction=0.98, keep=1.0, own=(0, 0, 0), color=(1, 1, 1), alpha=1, material=CUT, lit=True, spin=None, turn=None, collide=None, accelerate=None,
       offset=None, path=None, rate=None, most=60):
    """Eine Beschreibung. keep: Anteil der mitgegebenen Geschwindigkeit; own: eigene Geschwindigkeit (Blöcke/s, Formeln); spin/turn: Drehung am Anfang und
    je Sekunde; collide: prallt an Blöcken ab (Rückprall), „stop“: vergeht am Boden; accelerate: ersetzt Schwerkraft; path: fester Weg statt Schwung;
    rate: (Teilchen je Sekunde, Sekunden) statt alle auf einmal; most: höchstens so viele je Aufruf."""
    return dict(sprite=sprite, life=life, size=size, gravity=gravity, friction=friction, keep=keep, own=own, color=color, alpha=alpha, material=material, lit=lit, spin=spin, turn=turn,
                collide=collide, accelerate=accelerate, offset=offset, path=path, rate=rate, most=most)


def smoke(scale, shade, gravity=-0.1, maximum=8, **more):
    """Rauch und Asche (BaseAshSmokeParticle)."""
    return fx("smoke", f"{ticks(maximum)} * {scale}", f"{QUAD} * {0.75 * scale} * math.min(1, {AGE} * 32)", gravity, 0.96, color=shade, **{"own": JITTER(0.24), **more})


def JITTER(a, up=0.0):
    """Der zufällige Schwung, den jedes Java-Teilchen mitbekommt: `a` Blöcke/s in jede Richtung, dazu `up` nach oben."""
    return (f"math.random(-{a}, {a})", f"math.random(-{a}, {a}) + {up}" if up else f"math.random(-{a}, {a})", f"math.random(-{a}, {a})")


def shade(low, high, r=1.0, g=1.0, b=1.0):
    base = f"({low} + {R1} * {round(high - low, 3)})"
    return tuple(base if c == 1.0 else f"{base} * {c}" for c in (r, g, b))


FADE_LATE = f"math.min(1, 1.5 - {AGE})"                                          # halb so lang voll, dann blasser (SimpleAnimatedParticle)
CLOUDY = f"math.min({AGE} / 0.15, 1) * 0.85 * (1 - math.max(0, ({AGE} - 0.55) / 0.45))"   # BossParticle, durchscheinend


#: Dicht vor der Kamera wird ein solches Teilchen kleiner und, wenn es durchscheint, blasser – ein einziges verdeckte sonst das halbe Bild (BossParticle.nearScale). In
#: Bedrock kennt nur die Quelle den Abstand zur Kamera; was streut, kommt ihr näher. Sagt ein Gerät ihn nicht (0), bleibt alles, wie es ist (wie in bossart.py).
FAR = "query.distance_from_camera"
NEAR = (f"variable.fern = {FAR} > 0.05 ? math.max({FAR} - 0.5 * variable.spread.x, 0.4) : 40; variable.klar = math.clamp((variable.fern - 1) / 2.5, 0, 1);"
        " variable.eng = variable.fern * 0.15 + math.pow(math.max(variable.fern - 5, 0), 2) * 0.5;")


def boss(low, high, start, end, friction, gravity, bright, soft, spin, upright=False, zoom=1.0):
    """Eine der Odem-Wolken (client.boss.BossParticle.Style, Werte wie dort): wächst beim Fliegen und blendet aus."""
    grow = f"({start} + {round(end - start, 3)} * (1 - (1 - {AGE}) * (1 - {AGE})))"
    turning = None if upright or not spin else f"({R4} - 0.5) * {round(spin * 20 * 180 / math.pi, 1)}"
    return dict(fx("own", between(low, high + 1), f"math.min({grow} * (0.8 + {R3} * 0.4) * {zoom}, variable.eng)", gravity, friction, alpha=f"{CLOUDY} * variable.klar" if soft else 1,
                   material=BLEND if soft else CUT, lit=not bright, spin=None if upright else f"{R2} * 360", turn=turning, most=40), near=True)


# Eigene Teilchen: Name -> (Beschreibung, Bilder). Die Bilder nennt assets/kingdomsatwar/particles/<name>.json.
OWN = {
    "boss_flame": boss(16, 26, 0.55, 2.4, 0.9, -0.012, True, False, 0.12), "boss_frost": boss(20, 32, 0.45, 1.9, 0.9, 0.004, False, True, 0.05),
    "boss_spark": boss(5, 10, 0.35, 0.7, 0.86, 0.0, True, False, 0.4), "boss_spore": boss(30, 50, 0.35, 1.6, 0.92, -0.004, False, True, 0.03),
    "boss_dust": boss(20, 32, 0.5, 2.2, 0.88, 0.012, False, True, 0.05), "boss_water": boss(12, 20, 0.45, 1.6, 0.9, 0.035, False, True, 0.08),
    "boss_shadow": boss(22, 36, 0.55, 2.6, 0.9, -0.006, False, True, 0.06), "vent_smoke": boss(40, 70, 0.4, 1.9, 0.95, -0.0025, False, True, 0.03),
    "sea_glow": boss(16, 34, 0.09, 0.05, 0.86, -0.0015, True, True, 0.0), "fae_spark": boss(20, 40, 0.11, 0.05, 0.9, -0.0025, True, True, 0.08),
    "divine_spark": boss(16, 34, 0.2, 0.06, 0.9, -0.002, True, True, 0.12), "divine_feather": boss(50, 80, 0.22, 0.2, 0.94, 0.0035, False, True, 0.25),
    "necro_flame": boss(12, 22, 0.2, 0.1, 0.9, -0.004, True, True, 0.0, upright=True),
    # Konfetti: fliegt aus dem Knall, schwebt taumelnd zu Boden, blitzt im Licht
    "confetti": fx("own", between(70, 120), f"0.045 + {R3} * 0.035", friction=0.84, own=(0, 0.8, 0), material=BLEND, lit=False, spin=f"{R2} * 360", turn=f"({R4} - 0.5) * 690",
                   color=tuple(f"({c}) * (0.75 + 0.25 * math.sin(variable.particle_age * 688 + {R1} * 360))" for c in ("PALETTE_R", "PALETTE_G", "PALETTE_B")),
                   alpha="math.min(1, (variable.particle_lifetime - variable.particle_age) / 0.75)", collide=0.0,
                   accelerate=(f"math.sin(variable.particle_age * 400 + {R2} * 360) * 2", "variable.particle_age < 0.3 ? -0.7 : -4.8", f"math.cos(variable.particle_age * 320 + {R2} * 360) * 2")),
    # Fehlerpixel: schnell gebremst, flackert, springt in andere Farben
    "glitch_pixel": fx("own", between(16, 38), f"0.05 + {R3} * 0.06", -0.004, 0.86, material=BLEND, lit=False, color=("PALETTE_R", "PALETTE_G", "PALETTE_B"),
                       alpha="math.sin(math.floor(variable.particle_age * 20) * 137 + variable.particle_random_2 * 360) < -0.93 ? 0 : math.min(1, (variable.particle_lifetime - variable.particle_age) / 0.3)"),
    "sand_grain": fx("own", between(18, 36), f"0.034 + {R3} * 0.03", 0.004, 0.99, material=BLEND, spin=f"{R2} * 360", turn=f"({R4} - 0.5) * 340", color=shade(0.92, 1.0, 1.0, 0.88, 0.66),
                     alpha=f"math.min(1, {AGE} / 0.15) * math.min(1, (1 - {AGE}) / 0.3)", most=24),
    "sand_cloud": fx("own", between(50, 90), f"(1 + {R3} * 1.2) * (1 + 0.9 * {AGE})", 0.0, 0.995, material=BLEND, spin=f"{R2} * 360", turn=f"({R4} - 0.5) * 23",
                     color=(f"math.min(1, 0.88 * SHADE)", "0.70 * SHADE", "0.47 * SHADE"), alpha=f"(0.55 + {R3} * 0.25) * math.min(1, {AGE} / 0.15) * math.min(1, (1 - {AGE}) / 0.3)", most=12),
    "snow_flurry": fx("own", between(20, 40), f"0.045 + {R3} * 0.045", 0.006, 0.99, material=BLEND, spin=f"{R2} * 360", turn=f"({R4} - 0.5) * 460", color=(0.93, 0.96, 1.0),
                      alpha=f"math.min(1, {AGE} / 0.15) * math.min(1, (1 - {AGE}) / 0.3)", most=24),
    "snow_drift": fx("own", between(50, 90), f"(1 + {R3} * 1.3) * (1 + 0.9 * {AGE})", 0.0, 0.995, material=BLEND, spin=f"{R2} * 360", turn=f"({R4} - 0.5) * 23", color=(0.93, 0.96, 1.0),
                     alpha=f"(0.34 + {R3} * 0.2) * math.min(1, {AGE} / 0.15) * math.min(1, (1 - {AGE}) / 0.3)", most=12),
    # Die Hand beim Streicheln: fünf Bilder in 240 Millisekunden, die Finger auf dem Kopf
    "pat_hand": fx("own", 0.3, 0.425, friction=1.0, material=BLEND, offset=(0, 0.29, 0), most=1),
}
#: Farben, aus denen jedes Teilchen eine würfelt (PALETTE_R … im Text oben)
PALETTES = {"confetti": [0xFF4AB8, 0xFFD24A, 0x4AE0E8, 0xA86AFF, 0xFF9AD8, 0xFFFFFF, 0x7AF0A0, 0xFF7A4A], "glitch_pixel": [0xFF2A3A, 0x3AFF6A, 0x3A7AFF, 0xF828F0, 0x28E8F8, 0xFFE02A, 0xFFFFFF]}

RISING = dict(friction=0.96, own=JITTER(0.02))
EFFECT = dict(gravity=-0.1, friction=0.96, keep=0.2, own=(f"math.random(-0.24, 0.24)", "0.4", "math.random(-0.24, 0.24)"), material=BLEND)
LEAVES = dict(friction=1.0, keep=0.5, own=("math.random(-0.3, 0.3)", "-0.4", "math.random(-0.3, 0.3)"), spin=f"{R4} * 360", turn=f"({R3} - 0.5) * 120", collide="stop",
              accelerate=(f"math.sin(variable.particle_age * 90 + {R3} * 360) * 0.5", -0.12, f"math.cos(variable.particle_age * 90 + {R3} * 360) * 0.5"))
CHIP = dict(gravity=1.0, keep=1.0, own=JITTER(1.2, 1.0), collide=0.0, color=shade(0.75, 1.0))


def toward(height):
    """Teilchen, die zu ihrem Ort hin fliegen (Zaubertisch, Portal): am Anfang um motion und Streuung versetzt, am Ende genau dort."""
    rest = f"(1 - {AGE})"
    spread = [f"(variable.motion.{a} + ({r} - 0.5) * 2 * math.max(variable.speed, 0.0))" for a, r in (("x", R1), ("y", R2), ("z", R4))]
    return [f"{spread[0]} * {rest}", f"{spread[1]} * {rest} + {height}", f"{spread[2]} * {rest}"]


# Teilchen von Minecraft: Name wie in Java -> Beschreibung
VANILLA = {
    "flame": fx("flame", ticks(8, more=4), f"{QUAD} * (1 - {AGE} * {AGE} * 0.5)", lit=False, **RISING), "small_flame": fx("flame", ticks(8, more=4), f"{QUAD} * 0.5 * (1 - {AGE} * {AGE} * 0.5)", lit=False, **RISING),
    "soul_fire_flame": fx("soul_flame", ticks(8, more=4), f"{QUAD} * (1 - {AGE} * {AGE} * 0.5)", lit=False, **RISING),
    "copper_fire_flame": fx("flame", ticks(8, more=4), f"{QUAD} * (1 - {AGE} * {AGE} * 0.5)", lit=False, color=(0.45, 1.0, 0.6), **RISING),
    "end_rod": fx("glitter", between(60, 72), f"{QUAD} * 0.75", 0.0125, 0.91, lit=False, alpha=FADE_LATE, material=BLEND, color=(1.0, f"1 - 0.13 * {AGE}", f"1 - 0.21 * {AGE}")),
    "firework": fx("spark", between(48, 60), f"{QUAD} * 0.75", 0.1, 0.91, lit=False, alpha=FADE_LATE, material=BLEND),
    "totem_of_undying": fx("glitter", between(60, 72), f"{QUAD} * 0.75", 1.25, 0.6, lit=False, alpha=FADE_LATE, material=BLEND,
                           color=(f"{R4} < 0.25 ? 0.6 + {R1} * 0.2 : 0.1 + {R1} * 0.2", f"{R4} < 0.25 ? 0.6 + {R2} * 0.3 : 0.4 + {R2} * 0.3", f"{R3} * 0.2")),
    "reverse_portal": fx("speck", between(60, 62), f"{QUAD} * 0.8 * (1 - {AGE} * 0.67)", friction=1.0, keep=0.5, lit=False, color=shade(0.4, 1.0, 0.9, 0.3, 1.0)),
    "portal": fx("speck", between(40, 50), f"(0.05 + {R3} * 0.02) * (1 - (1 - {AGE}) * (1 - {AGE}))", lit=False, color=shade(0.4, 1.0, 0.9, 0.3, 1.0), path=toward(f"(1 - {AGE})")),
    "enchant": fx("letter", between(30, 40), f"0.02 + {R1} * 0.05", lit=False, color=shade(0.4, 1.0, 0.9, 0.9, 1.0), path=toward(f"math.sin({AGE} * 180) * 0.3")),
    "nautilus": fx("bubble", between(30, 40), f"0.03 + {R1} * 0.05", color=(0.6, 0.85, 1.0), path=toward(f"math.sin({AGE} * 180) * 0.3")),
    "lava": fx("lava", ticks(16), f"{QUAD} * 0.5 * ({R1} * 2 + 0.2) * (1 - {AGE} * {AGE})", 0.75, 0.999, own=("math.random(-1.9, 1.9)", "math.random(1, 9)", "math.random(-1.9, 1.9)"), keep=0.0, lit=False,
               collide=0.0, most=24),
    "splash": fx("splash", ticks(8), QUAD, 1.0, 0.98, own=("math.random(-0.7, 0.7)", "math.random(2, 5)", "math.random(-0.7, 0.7)"), color=(0.62, 0.78, 1.0)),
    "rain": fx("splash", ticks(8), QUAD, 1.5, 0.98, own=("math.random(-0.7, 0.7)", "math.random(2, 5)", "math.random(-0.7, 0.7)"), color=(0.62, 0.78, 1.0)),
    "fishing": fx("splash", ticks(8), QUAD, 0.0, 0.98, own=(0, "math.random(0.2, 1)", 0), color=(0.62, 0.78, 1.0)),
    "bubble": fx("bubble", ticks(8), f"{QUAD} * (0.2 + {R1} * 0.6)", -0.05, 0.85, keep=0.2, own=JITTER(0.4)), "bubble_pop": fx("bubble", 0.2, f"{QUAD} * (0.6 + {AGE})", 0.2, 1.0, alpha=f"1 - {AGE}", material=BLEND),
    "bubble_column_up": fx("bubble", ticks(40, 0.4), f"{QUAD} * (0.2 + {R1} * 0.6)", -0.4, 0.85, keep=0.2, own=JITTER(0.4)),
    "current_down": fx("bubble", between(30, 90), f"{QUAD} * (0.2 + {R1} * 0.6)", 0.05, 1.0, keep=0.0, own=("math.random(-0.4, 0.4)", "-1", "math.random(-0.4, 0.4)")),
    "snowflake": fx("smoke", ticks(16, more=2), f"0.08 + {R1} * {R2} * 0.08", 0.225, 0.93, own=JITTER(1.0), color=(0.923, 0.964, 0.999)),
    "smoke": smoke(1.0, shade(0.0, 0.3)), "large_smoke": smoke(2.5, shade(0.0, 0.3), most=40), "white_smoke": smoke(1.0, (0.729, 0.694, 0.761)),
    "ash": smoke(1.0, shade(0.0, 0.5), 0.1, 20, own=("math.random(-2, 0)", "math.random(-2, 0)", "math.random(-2, 0)")),
    "white_ash": smoke(1.0, (0.729, 0.694, 0.761), 0.0125, 20, own=("math.random(-1.6, 0.2)", "math.random(-2.2, -0.2)", "math.random(-1.6, 0.2)")),
    "cloud": fx("smoke", ticks(20, 0.3, 1.1), f"{QUAD} * 1.875 * math.min(1, {AGE} * 32)", 0.0, 0.96, own=JITTER(0.24), color=shade(0.7, 1.0), material=BLEND, most=40),
    "sneeze": fx("smoke", ticks(20, 0.3, 1.1), f"{QUAD} * 1.875 * math.min(1, {AGE} * 32)", 0.0, 0.96, own=JITTER(0.24), color=(0.22, 1.0, 0.53), alpha=0.4, material=BLEND),
    "poof": fx("smoke", ticks(16, more=2), f"0.1 + {R1} * {R2} * 0.6", -0.1, 0.9, own=JITTER(1.0), color=shade(0.7, 1.0), most=40),
    "campfire_cosy_smoke": fx("campfire", between(80, 130), f"{QUAD} * 3", 0.0, 1.0, own=(0, "math.random(0, 0.04)", 0), alpha="0.9 * math.min(1, (variable.particle_lifetime - variable.particle_age) / 2)", material=BLEND, most=12),
    "campfire_signal_smoke": fx("campfire", between(140, 180), f"{QUAD} * 3", 0.0, 1.0, own=(0, "math.random(0, 0.04)", 0), alpha="0.95 * math.min(1, (variable.particle_lifetime - variable.particle_age) / 2)", material=BLEND, most=12),
    "dust_plume": fx("smoke", ticks(7, 0.5), f"{QUAD} * 0.75 * math.min(1, {AGE} * 32)", 0.44, 0.88, own=(f"math.random(-1.6, 1.6)", "3 + math.random(-1, 1)", "math.random(-1.6, 1.6)"), color=shade(0.53, 0.73, 1.0, 0.95, 1.04)),
    "electric_spark": fx("glow", between(3, 6), f"{QUAD} * 0.75", 0.0, 0.96, keep=0.25, own=JITTER(0.6), lit=False, color=(1.0, 0.9, 1.0)),
    "glow": fx("glow", ticks(8), f"{QUAD} * 0.75", 0.0, 0.96, own=JITTER(0.24, 0.4), keep=0.2, lit=False, color=(f"{R1} < 0.5 ? 0.6 : 0.08", f"{R1} < 0.5 ? 1 : 0.4", f"{R1} < 0.5 ? 0.8 : 0.4")),
    "wax_on": fx("glow", between(10, 40), f"{QUAD} * 0.75", 0.0, 0.96, keep=0.05, own=JITTER(0.1), lit=False, color=(0.91, 0.55, 0.08)),
    "wax_off": fx("glow", between(10, 40), f"{QUAD} * 0.75", 0.0, 0.96, keep=0.05, own=JITTER(0.1), lit=False, color=(1.0, 0.9, 1.0)),
    "scrape": fx("glow", between(10, 40), f"{QUAD} * 0.75", 0.0, 0.96, keep=0.05, own=JITTER(0.1), lit=False, color=(f"{R1} < 0.5 ? 0.29 : 0.43", f"{R1} < 0.5 ? 0.58 : 0.77", f"{R1} < 0.5 ? 0.51 : 0.62")),
    "crit": fx("crit", ticks(6, 0.6, 1.4), f"{QUAD} * 0.75", 0.5, 0.7, keep=0.4, own=JITTER(0.24), color=(f"0.6 + {R1} * 0.3", f"(0.6 + {R1} * 0.3) * (1 - {AGE} * 0.25)", f"(0.6 + {R1} * 0.3) * (1 - {AGE} * 0.5)")),
    "enchanted_hit": fx("magic_crit", ticks(6, 0.6, 1.4), f"{QUAD} * 0.75", 0.5, 0.7, keep=0.4, own=JITTER(0.24), color=(f"(0.6 + {R1} * 0.3) * 0.3", f"(0.6 + {R1} * 0.3) * 0.8", f"0.6 + {R1} * 0.3")),
    "damage_indicator": fx("heart", 1.0, f"{QUAD} * 0.75", 0.5, 0.7, keep=0.4, own=("math.random(-0.24, 0.24)", "8", "math.random(-0.24, 0.24)"), color=(0.45, 0.25, 0.25), most=12),
    "sweep_attack": fx("sweep", 0.2, 1.0, 0.0, 1.0, keep=0.0, color=shade(0.4, 1.0), lit=False, most=4),
    "flash": fx("flash", 0.2, f"3.2 * math.sin({AGE} * 170 + 10)", 0.0, 1.0, keep=0.0, lit=False, alpha=f"0.6 - {AGE} * 0.45", material=BLEND, most=2),
    "explosion": fx("explosion", between(6, 10), "2 - variable.motion.x", 0.0, 1.0, keep=0.0, lit=False, color=shade(0.4, 1.0), most=16),
    "explosion_emitter": fx("explosion", between(6, 10), 2.0, 0.0, 1.0, keep=0.0, lit=False, color=shade(0.4, 1.0), offset=tuple("(math.random(-1, 1) + math.random(-1, 1)) * 2" for _ in range(3)), rate=(75, 0.4)),
    "sonic_boom": fx("sonic", 0.8, 1.5, 0.0, 1.0, keep=0.0, lit=False, most=4),
    "gust": fx("gust", between(12, 16), 1.0, 0.0, 1.0, keep=0.0, material=CUT, lit=False, most=8), "small_gust": fx("gust", between(12, 16), 0.15, 0.0, 1.0, keep=0.0, lit=False, most=16),
    "gust_emitter_large": fx("gust", between(12, 16), 1.0, 0.0, 1.0, keep=0.0, lit=False, offset=tuple("math.random(-3, 3)" for _ in range(3)), rate=(60, 0.35)),
    "gust_emitter_small": fx("gust", between(12, 16), 0.6, 0.0, 1.0, keep=0.0, lit=False, offset=tuple("math.random(-1, 1)" for _ in range(3)), rate=(20, 0.3)),
    "soul": fx("soul", ticks(8, more=4), f"{QUAD} * 1.5", material=BLEND, lit=False, **RISING), "sculk_soul": fx("sculk_soul", ticks(8, more=4), f"{QUAD} * 1.5", material=BLEND, lit=False, **RISING),
    "sculk_charge_pop": fx("sculk_pop", between(6, 10), QUAD, 0.0, 0.96, lit=False),
    "squid_ink": fx("smoke", ticks(6), 0.42, 0.0, 0.92, color=(0.04, 0.04, 0.05), alpha=FADE_LATE, material=BLEND, most=40), "glow_squid_ink": fx("smoke", ticks(6), 0.42, 0.0, 0.92, color=(0.2, 0.8, 0.6), alpha=FADE_LATE, material=BLEND, lit=False, most=40),
    "happy_villager": fx("glint", ticks(20), f"{QUAD} * (0.5 + {R1} * 0.6)", 0.0, 0.99, keep=0.02, own=JITTER(0.1)), "composter": fx("glint", between(3, 8), f"{QUAD} * (0.5 + {R1} * 0.6)", 0.0, 0.99, keep=0.02, own=JITTER(0.1)),
    "egg_crack": fx("glint", ticks(20), f"{QUAD} * (0.5 + {R1} * 0.6)", 0.0, 0.99, keep=0.02, own=JITTER(0.1)), "mycelium": fx("speck", ticks(20), f"{QUAD} * 0.4", 0.0, 0.99, keep=0.02, own=JITTER(0.1), color=shade(0.3, 0.5)),
    "dolphin": fx("speck", ticks(10), f"{QUAD} * 0.4", 0.0, 0.99, keep=0.02, own=JITTER(0.1), color=(0.3, 0.5, 1.0)),
    "heart": fx("heart", 0.8, f"{QUAD} * 1.5", 0.0, 0.86, keep=0.0, own=(0, 2, 0), most=16), "angry_villager": fx("angry", 0.8, f"{QUAD} * 1.5", 0.0, 0.86, keep=0.0, own=(0, 2, 0), offset=(0, 0.5, 0), most=16),
    "note": fx("note", 0.3, f"{QUAD} * 1.5", 0.0, 0.66, keep=0.0, own=(0, 4, 0), most=16),
    "witch": fx("witch", ticks(8), f"{QUAD} * 0.75", color=shade(0.35, 0.85, 1.0, 0.0, 1.0), **EFFECT), "entity_effect": fx("spell", ticks(8), f"{QUAD} * 0.75", **EFFECT), "spell": fx("spell", ticks(8), f"{QUAD} * 0.75", **EFFECT),
    "dust": fx("smoke", ticks(8), f"{QUAD} * 0.75 * math.min(1, {AGE} * 32)", 0.0, 0.96, keep=0.1, own=JITTER(0.24, 0.2), color=(f"0.6 + {R1} * 0.4", f"0.6 + {R1} * 0.4", f"0.6 + {R1} * 0.4")),
    "falling_dust": fx("smoke", ticks(29), f"{QUAD} * 0.675 * math.min(1, {AGE} * 32)", 0.0, 1.0, keep=0.0, spin=f"{R2} * 360", turn=f"({R4} - 0.5) * 360", accelerate=(0, "variable.particle_age < 2.3 ? -1.2 : 0", 0)),
    "trail": fx("speck", "variable.life", f"{QUAD} * 0.5", 0.0, 1.0, lit=False, most=16),
    "spore_blossom_air": fx("drip", "math.random(8, 14)", f"{QUAD} * 0.7", 0.0, 1.0, keep=0.0, own=("math.random(-0.3, 0.3)", "math.random(-0.8, -0.2)", "math.random(-0.3, 0.3)"), color=(0.32, 0.5, 0.22), most=12),
    "crimson_spore": fx("speck", ticks(32), f"{QUAD} * 0.6", 0.0, 1.0, keep=0.5, own=JITTER(0.1), color=(0.9, 0.4, 0.5)), "warped_spore": fx("speck", ticks(32), f"{QUAD} * 0.6", 0.0, 1.0, keep=0.5, own=(0, "math.random(-1.6, 0)", 0), color=(0.1, 0.1, 0.3)),
    "underwater": fx("speck", ticks(24), f"{QUAD} * 0.5", 0.0, 1.0, keep=0.0, color=(0.4, 0.4, 0.7)),
    "dripping_water": fx("drip", ticks(64, more=40), QUAD, 0.0, 1.0, keep=0.0, color=(0.2, 0.3, 1.0), accelerate=(0, "variable.particle_age < 2 ? -0.02 : -20", 0), collide="stop"),
    "falling_water": fx("drip", ticks(64), QUAD, 1.4, 0.98, keep=0.0, color=(0.2, 0.3, 1.0), collide="stop"), "dripping_dripstone_water": fx("drip", ticks(64, more=40), QUAD, 0.0, 1.0, keep=0.0, color=(0.2, 0.3, 1.0), accelerate=(0, "variable.particle_age < 2 ? -0.02 : -20", 0), collide="stop"),
    "dripping_lava": fx("drip", ticks(64, more=40), QUAD, 0.0, 1.0, keep=0.0, lit=False, color=(1.0, "0.8 / (variable.particle_age + 0.8) * 0.7 + 0.28", "0.2 / (variable.particle_age + 0.2) * 0.7 + 0.08"), accelerate=(0, "variable.particle_age < 2 ? -0.02 : -20", 0), collide="stop"),
    "falling_lava": fx("drip", ticks(64), QUAD, 1.4, 0.98, keep=0.0, lit=False, color=(1.0, 0.29, 0.08), collide="stop"),
    "cherry_leaves": fx("petal", "math.random(6, 10)", f"{R1} > 0.5 ? 0.05 : 0.075", most=16, **LEAVES), "tinted_leaves": fx("leaf", "math.random(6, 10)", f"{R1} > 0.5 ? 0.1 : 0.15", most=16, **LEAVES),
    "firefly": fx("pixel", "math.random(5, 8)", 0.0375, 0.0, 1.0, keep=0.0, own=JITTER(0.8), color=(1.0, 1.0, 0.92), material=BLEND, lit=False, most=12, alpha=f"math.clamp(math.sin({AGE} * 180) * 1.6, 0, 1) * (0.6 + 0.4 * math.sin(variable.particle_age * 260))",
                  accelerate=(f"math.sin(variable.particle_age * 140 + {R1} * 360) * 1.6", f"math.sin(variable.particle_age * 110 + {R2} * 360) * 1.2", f"math.cos(variable.particle_age * 140 + {R3} * 360) * 1.6")),
    # Splitter von Blöcken und Gegenständen: ein Krümel, eingefärbt nach dem Block
    "block": fx("chip", ticks(4, 0.1, 1.0), f"{QUAD} * 0.5", **CHIP), "item": fx("chip", ticks(4, 0.1, 1.0), f"{QUAD} * 0.5", **{**CHIP, "own": JITTER(0.24, 0.4)}),
    "item_slime": fx("chip", ticks(4, 0.1, 1.0), f"{QUAD} * 0.5", **{**CHIP, "color": shade(0.75, 1.0, 0.45, 0.8, 0.4)}), "item_cobweb": fx("chip", ticks(4, 0.1, 1.0), f"{QUAD} * 0.5", **{**CHIP, "color": shade(0.85, 1.0)}),
    "item_snowball": fx("chip", ticks(4, 0.1, 1.0), f"{QUAD} * 0.5", **{**CHIP, "color": shade(0.9, 1.0, 0.95, 0.98, 1.0)}),
    "dust_pillar": fx("chip", between(20, 40), f"{QUAD} * 0.5", 1.0, 0.98, own=(f"{GAUSS} * 0.67", f"{GAUSS} * 10", f"{GAUSS} * 0.67"), collide=0.0, color=shade(0.75, 1.0)),
    "block_crumble": fx("chip", between(1, 11), f"{QUAD} * 0.5", 1.0, 0.98, keep=0.0, color=shade(0.75, 1.0)),
}
#: Andere Namen für dasselbe („effect“ heißt hier „spell“, weil der Script-Kern schon ein Teilchen kingdomsatwar:effect hat)
SAME = {"effect": "spell", "instant_effect": "spell", "dust_color_transition": "dust", "infested": "entity_effect", "vibration": "trail", "shriek": "sonic_boom", "falling_dripstone_water": "falling_water", "dripping_dripstone_lava": "dripping_lava",
        "falling_dripstone_lava": "falling_lava", "dragon_breath": "witch", "elder_guardian": "flash", "sculk_charge": "sculk_charge_pop", "pale_oak_leaves": "tinted_leaves", "ominous_spawning": "enchant", "raid_omen": "entity_effect",
        "trial_omen": "entity_effect", "falling_spore_blossom": "spore_blossom_air", "geyser_poof": "poof"}

DEFAULTS = ("variable.count = variable.count ?? 1; variable.speed = variable.speed ?? 0; variable.size = variable.size ?? 1; variable.life = variable.life ?? 1; "
            "variable.spread ?? { variable.spread.x = 0; variable.spread.y = 0; variable.spread.z = 0; }; variable.motion ?? { variable.motion.x = 0; variable.motion.y = 0; variable.motion.z = 0; }; "
            "variable.color ?? { variable.color.r = 1; variable.color.g = 1; variable.color.b = 1; };")


def number(value):
    return value if isinstance(value, (int, float)) else str(value)


def times(expression, factor):
    """Ausdruck mal Variable – ohne überflüssige Rechnung, wenn er 1 ist."""
    return factor if expression in (1, 1.0) else f"({expression}) * {factor}"


def palette(name, text):
    """Setzt für PALETTE_R/G/B die Auswahl einer Farbe ein (je Teilchen eine, beim Fehlerpixel ab und zu eine andere)."""
    if not isinstance(text, str):
        return text
    colors = PALETTES.get(name)
    if colors:
        pick = f"math.floor({R1} * {len(colors) - 0.01})"
        if name == "glitch_pixel":
            pick = f"math.mod({pick} + math.floor(variable.particle_age * 1.5 + {R4}), {len(colors)})"
        for i, letter in enumerate("RGB"):
            out = str(round((colors[-1] >> (16 - 8 * i) & 255) / 255, 2))
            for k in range(len(colors) - 2, -1, -1):
                out = f"({pick} == {k} ? {round((colors[k] >> (16 - 8 * i) & 255) / 255, 2)} : {out})"
            text = text.replace(f"PALETTE_{letter}", out)
    return text.replace("SHADE", f"({R4} < 0.5 ? 1.14 + {R1} * 0.12 : 0.62 + {R1} * 0.12)")


def effect(name, f, sprite, prefix=MOD):
    """Baut die JSON-Datei eines Teilchens."""
    components = {"minecraft:emitter_initialization": {"creation_expression": f"{DEFAULTS} {NEAR}", "per_update_expression": NEAR} if f.get("near") else {"creation_expression": DEFAULTS}}
    if f["rate"]:
        per_second, seconds = f["rate"]
        components["minecraft:emitter_rate_steady"] = {"spawn_rate": per_second, "max_particles": 100}
        components["minecraft:emitter_lifetime_once"] = {"active_time": seconds}
    else:
        components["minecraft:emitter_rate_instant"] = {"num_particles": f"math.min(variable.count, {f['most']})"}
        components["minecraft:emitter_lifetime_once"] = {"active_time": 0.05}
    offset = [f"{GAUSS} * variable.spread.{a}" for a in "xyz"]
    if f["offset"]:
        offset = [f"{o} + {e}" if e else o for o, e in zip(offset, f["offset"])]
    components["minecraft:emitter_shape_point"] = {"offset": offset}
    components["minecraft:particle_lifetime_expression"] = {"max_lifetime": number(f["life"]) if name == "trail" else times(f["life"], "variable.life")}
    if f["path"]:
        components["minecraft:particle_motion_parametric"] = {"relative_position": f["path"]}
    else:
        keep = round(f["keep"] * 20, 3)
        speed = []
        for axis, own in zip("xyz", f["own"]):
            parts = [f"(variable.motion.{axis} + {GAUSS} * variable.speed) * {keep}"] if keep else []
            if own:
                parts.append(str(own))
            speed.append(" + ".join(parts) if parts else 0)
        components["minecraft:particle_initial_speed"] = speed
        drag = round(-20 * math.log(f["friction"]), 3) if f["friction"] < 1 else 0
        motion = {}
        if f["accelerate"]:
            motion["linear_acceleration"] = [number(a) for a in f["accelerate"]]
        elif f["gravity"]:
            motion["linear_acceleration"] = [0, round(-16 * f["gravity"], 3), 0]
        if drag:
            motion["linear_drag_coefficient"] = drag
        if f["spin"]:
            components["minecraft:particle_initial_spin"] = {"rotation": f["spin"], **({"rotation_rate": f["turn"]} if f["turn"] else {})}
        components["minecraft:particle_motion_dynamic"] = motion
        if f["collide"] is not None:
            components["minecraft:particle_motion_collision"] = {"collision_radius": 0.05, "coefficient_of_restitution": 0 if f["collide"] == "stop" else f["collide"], "collision_drag": 4,
                                                                 **({"expire_on_contact": True} if f["collide"] == "stop" else {})}
    size = palette(name, times(f["size"], "variable.size"))
    components["minecraft:particle_appearance_billboard"] = {"size": [size, size], "facing_camera_mode": "lookat_xyz", "uv": sprite.uv()}
    color = [times(palette(name, number(c)), f"variable.color.{a}") for c, a in zip(f["color"], "rgb")]
    components["minecraft:particle_appearance_tinting"] = {"color": [*color, palette(name, number(f["alpha"]))]}
    if f["lit"]:
        components["minecraft:particle_appearance_lighting"] = {}
    return {"format_version": FORMAT, "particle_effect": {"description": {"identifier": f"{prefix}:{name}", "basic_render_parameters": {"material": f["material"], "texture": sprite.texture}}, "components": components}}


# ---------------------------------------------------------------------------------------------------------------------------------- Bilder


def strip(ctx, name):
    """Packt die Einzelbilder eines eigenen Teilchens nebeneinander in ein Bild."""
    from PIL import Image
    listed = json.loads(ctx.source(f"assets/{MOD}/particles/{name}.json").read_text(encoding="utf-8"))["textures"]
    frames = [Image.open(ctx.source(f"assets/{MOD}/textures/particle/{t.split(':')[1]}.png")).convert("RGBA") for t in listed]
    if "spark" in name:
        frames = [funkeln.rounded(frame) or frame for frame in frames]
    w, h = frames[0].size
    sheet = Image.new("RGBA", (w * len(frames), h))
    for i, frame in enumerate(frames):
        sheet.paste(frame, (i * w, 0))
    save(ctx, name, sheet)
    chosen = name in ("confetti", "glitch_pixel", "sand_grain", "sand_cloud", "snow_flurry", "snow_drift")          # hier würfelt Java ein Bild, statt sie abzuspielen
    at = (f"math.floor({R2} * {len(frames) - 0.01}) * {w}", 0) if chosen else (0, 0)
    return Sprite(f"textures/kaw/particle/{name}", w * len(frames), h, at, (w, h), (w, 0), 1 if chosen else len(frames))


def save(ctx, name, image):
    target = ctx.rp / f"textures/kaw/particle/{name}.png"
    ctx._make_room(target)
    target.parent.mkdir(parents=True, exist_ok=True)
    image.save(target, optimize=True)


def drawn(ctx):
    """Bilder, die es in Bedrock nicht gibt und die hier entstehen: Lichtblitz, Hiebbogen, Krümel."""
    import numpy as np
    from PIL import Image
    y, x = np.mgrid[-1:1:64j, -1:1:64j]
    r = np.hypot(x, y)
    glow = np.clip(1 - r, 0, 1) ** 1.6
    white = np.full(glow.shape + (4,), 255, dtype=np.uint8)
    white[..., 3] = (glow * 255).astype(np.uint8)
    save(ctx, "flash", Image.fromarray(white, "RGBA"))
    # acht Bilder eines Bogens, der von links nach rechts durchzieht und dabei dünner wird
    n, frames = 32, []
    y, x = np.mgrid[-1:1:n * 1j, -1:1:n * 1j]
    r, angle = np.hypot(x, y * 1.9), np.degrees(np.arctan2(-y * 1.9, x))
    for i in range(8):
        head, tail = 200 - i * 34, 200 - max(0, i - 2) * 34 + 10
        inside = (angle % 360 <= tail) & (angle % 360 >= head) & (r < 0.98) & (r > 0.58 + 0.04 * i)
        edge = np.clip((r - (0.58 + 0.04 * i)) / 0.3, 0, 1)
        frame = np.zeros((n, n, 4), dtype=np.uint8)
        frame[..., :3] = (205 + 50 * edge)[..., None].astype(np.uint8)
        frame[..., 3] = np.where(inside, 255, 0)
        frames.append(frame)
    save(ctx, "sweep", Image.fromarray(np.concatenate(frames, axis=1), "RGBA"))
    # Krümel: vier kantige 4×4-Muster in Grautönen, Farbe kommt vom Block
    rng = np.random.default_rng(7)
    grain = rng.integers(0, 5, (4, 16)) * 14 + 196
    chips = np.dstack([grain, grain, grain, np.full(grain.shape, 255)]).astype(np.uint8)
    save(ctx, "chip", Image.fromarray(chips, "RGBA"))
    return {"flash": Sprite("textures/kaw/particle/flash", 64, 64, (0, 0), (64, 64)), "sweep": Sprite("textures/kaw/particle/sweep", 256, 32, (0, 0), (32, 32), (32, 0), 8),
            "chip": Sprite("textures/kaw/particle/chip", 16, 4, (f"math.floor({R1} * 3.99) * 4", 0), (4, 4))}


# ---------------------------------------------------------------------------------------------------------------------------------- Farben der Blöcke

#: Mittlere Farbe der Blöcke von Minecraft, die der Quelltext in Splittern nennt (am Boden liest core/fx.js die Farbe des Blocks selbst)
BLOCK_COLORS = {
    "stone": 0x7D7D7D, "cobblestone": 0x7A7A7A, "mossy_cobblestone": 0x6E775E, "stone_bricks": 0x7A7979, "sand": 0xDBCFA3, "red_sand": 0xBE6721, "sandstone": 0xD8CB9B, "smooth_sandstone": 0xDFD6AA, "gravel": 0x837F7E,
    "dirt": 0x866043, "coarse_dirt": 0x77553B, "rooted_dirt": 0x90674C, "grass_block": 0x6B8F48, "podzol": 0x5B3F18, "mycelium": 0x6F6265, "mud": 0x3C393C, "clay": 0xA0A6B3, "snow_block": 0xF9FEFE, "powder_snow": 0xF8FDFD,
    "ice": 0x91B7FD, "packed_ice": 0x8DB4FA, "blue_ice": 0x74A7FD, "glass": 0xD6E6EA, "glowstone": 0xAB8354, "iron_block": 0xDCDCDC, "gold_block": 0xF6D03D, "copper_block": 0xC06B4F, "redstone_block": 0xAF1805, "oak_planks": 0xA2834F,
    "spruce_planks": 0x735531, "dark_oak_planks": 0x432B14, "oak_log": 0x6D5533, "bone_block": 0xE5E1CF, "deepslate": 0x505052, "tuff": 0x6C6D66, "blackstone": 0x2A2329, "basalt": 0x49494E, "netherrack": 0x622626,
    "nether_wart_block": 0x730302, "magma_block": 0x8E3F1F, "soul_sand": 0x513E33, "soul_soil": 0x4C3A2F, "obsidian": 0x0F0B19, "crying_obsidian": 0x200A3C, "end_stone": 0xDBDE9E, "end_stone_bricks": 0xDADF9F,
    "prismarine": 0x639C97, "prismarine_bricks": 0x63AB9E, "dripstone_block": 0x866C5D, "amethyst_block": 0x8662BF, "cobweb": 0xE4E9EA, "mushroom_stem": 0xCBC4B9, "red_mushroom_block": 0xC82F2D, "brown_mushroom_block": 0x95704F,
    "fire_coral_block": 0xA4232F, "brain_coral_block": 0xCF5B9F, "tube_coral_block": 0x3157CE, "bubble_coral_block": 0xA51AA2, "chorus_flower": 0x977997, "chorus_plant": 0x5E395E, "purpur_block": 0xAA7EAA,
    "moss_block": 0x596E2D, "oak_leaves": 0x4A7A2E, "azalea_leaves": 0x5A732C, "spruce_leaves": 0x3D5E3D, "mangrove_roots": 0x4A3B26, "hanging_roots": 0xA1735C, "sweet_berry_bush": 0x2F5E38, "white_wool": 0xE9ECEC, "sculk": 0x0D1217,
    "warped_nylium": 0x2B7265, "crimson_nylium": 0x831F1F, "hay_block": 0xA68B0C, "bricks": 0x976153, "water": 0x3F76E4, "lava": 0xD45A12, "terracotta": 0x985E44, "quartz_block": 0xEBE5DE, "chiseled_bookshelf": 0xB19058,
}


def own_block_colors(ctx) -> dict:
    """Mittlere Farbe der eigenen Blöcke, die der Quelltext in Splittern nennt."""
    from .javacode import JavaCode, strip_comments
    import numpy as np
    from PIL import Image
    names = set()
    for file in JavaCode(ctx.main.parents[2]).base.rglob("*.java"):
        text = file.read_text(encoding="utf-8")
        if "BlockParticleOption(" in text:
            names |= {n.lower() for n in re.findall(r"BlockParticleOption\([^;]{0,160}?Blocks\w*\.([A-Z][A-Z_0-9]+)", strip_comments(text))}
    found = {}
    for name in sorted(names):
        for path in (name, name + "_top", name + "_side", name.removesuffix("_block"), name + "s"):
            source = ctx.source(f"assets/{MOD}/textures/block/{path}.png")
            if source:
                pixels = np.asarray(Image.open(source).convert("RGBA"), dtype=float).reshape(-1, 4)
                r, g, b = (pixels[:, :3] * pixels[:, 3:]).sum(0) / max(1.0, pixels[:, 3].sum())
                found[f"{MOD}:{name}"] = int(r) << 16 | int(g) << 8 | int(b)
                break
        else:
            color = (ctx.blocks.get(f"{MOD}:{name}") or {}).get("map_color")
            if color:
                found[f"{MOD}:{name}"] = int(color[1:], 16)
    return found


def run(ctx):
    sprites = {**SPRITES, **drawn(ctx)}
    names = {}
    for name, f in OWN.items():
        ctx.write("rp", f"particles/kaw/{name}.particle.json", effect(name, f, strip(ctx, name)))
        names[name] = name
    for name, f in VANILLA.items():
        ctx.write("rp", f"particles/kaw/{name}.particle.json", effect(name, f, sprites[f["sprite"]]))
        names[name] = name
    names.update(SAME)
    used = set()
    from .javacode import JavaCode
    for file in JavaCode(ctx.main.parents[2]).base.rglob("*.java"):
        used |= {n.lower() for n in re.findall(r"\bParticleTypes\.([A-Z][A-Z_0-9]+)", file.read_text(encoding="utf-8"))}
    for missing in sorted(used - set(names)):
        ctx.warn(f"Teilchen von Minecraft ohne Gegenstück: {missing}")
    colors = {f"minecraft:{k}": v for k, v in BLOCK_COLORS.items()} | own_block_colors(ctx)
    line = lambda d: json.dumps(d, separators=(",", ":"))      # noqa: E731
    ctx.write("bp", "scripts/data/particles.js", "// Erzeugt von tools/kaw/particles.py: Teilchen der Java-Fassung (ohne Namensraum) -> unser Bedrock-Teilchen `kingdomsatwar:<name>`, dazu die\n"
              "// Farbe der Splitter je Block (0xRRGGBB).\n"
              f"export const PARTICLES = {line(names)};\nexport const BLOCK_COLORS = {line(colors)};\n")
    ctx.report(f"{len(OWN)} eigene und {len(VANILLA)} von Minecraft nachgebaute Teilchen, {len(colors)} Blockfarben")
