"""Die sieben eigenen Tränke (je normal, lang und stark; zum Trinken, Werfen und Verweilen, dazu die Pfeile, die man damit tränkt). Bedrock kennt keine
eigenen Trankarten, darum ist jeder ein eigener Gegenstand; was er bewirkt, steht in bp/scripts/items/potions.js, tipped.js und core/effects.js."""
import json
import re

import numpy as np

from PIL import Image

from .common import MOD, ROOT
from .itemtext import wrap

JAVA = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/registry"
SHAPES = ("potion", "splash_potion", "lingering_potion")
#: Zutat aus den Welten -> Trank (aus dem seltsamen Trank)
REAGENTS = {"glow_jelly": "deep_breath", "salt": "stone_skin", "chaos_beans": "chaos_frenzy", "starfruit": "star_stride", "fae_dust": "fae_fortune",
            "ember_pepper": "ember_skin", "rose_quartz": "purification"}
# Eigene kleine Fläschchen: # Rand, g Glas, G Glanz, 1–4 Flüssigkeit von dunkel nach hell, k/K Korken, w/W Wölkchen
PICTURES = {
    "potion": """
................
......kkk.......
......KkK.......
.....#ggg#......
......#G#.......
......#g#.......
.....#gGg#......
....#23334#.....
...#2333344#....
..#223333G44#...
..#122333344#...
..#112233334#...
..#111223333#...
...#1111223#....
....#######.....
................""",
    "splash_potion": """
................
.....#####......
....#gGGgg#.....
.....#gGg#......
......#g#.......
.....#gGg#......
...##23334##....
..#2233333GG#...
.#22333333GG4#..
.#12233333334#..
.#11223333333#..
.#11122333333#..
..#111122333#...
...##11112##....
.....#####......
................""",
    "lingering_potion": """
..........ww....
....###..wWWw...
...#gGg#.wWWWw..
...#g#g#..www...
....#.#g#.......
.....#gG#.......
....#gGg#.......
...#23334#......
..#2333344#.....
.#223333G44#....
.#122333344#....
.#112233334#....
.#111223333#....
..#1111223#.....
...#######......
................""",
}


def kinds() -> list:
    """(Kennung, Grundname, Dauer in Ticks, Stufe) aus ModPotions.java."""
    text = (JAVA / "ModPotions.java").read_text(encoding="utf-8")
    return [(a, b, int(c), int(d)) for a, b, c, d in re.findall(r'potion\("(\w+)", "(\w+)", ModEffects\.\w+, (\d+), (\d+)\)', text)]


def colors() -> dict:
    """Die Farben aller eigenen Wirkungen aus ModEffects.java."""
    text = (JAVA / "ModEffects.java").read_text(encoding="utf-8")
    return {name: int(color, 16) for name, color in re.findall(r'register\("(\w+)",\s*\(\) -> new [\w.]+\((?:MobEffectCategory\.\w+, )?0x(\w+)\)', text)}


def shade(color: int, light: float) -> tuple:
    rgb = [(color >> s) & 255 for s in (16, 8, 0)]
    return tuple(int(c * light) if light <= 1 else int(c + (255 - c) * (light - 1)) for c in rgb) + (255,)


def picture(shape: str, color: int) -> Image.Image:
    palette = {".": (0, 0, 0, 0), "#": (38, 44, 58, 255), "g": (176, 198, 214, 190), "G": (244, 250, 255, 235), "k": (150, 104, 62, 255), "K": (112, 74, 42, 255),
               "1": shade(color, 0.55), "2": shade(color, 0.78), "3": shade(color, 1.0), "4": shade(color, 1.35), "w": shade(color, 1.3)[:3] + (150,),
               "W": shade(color, 1.65)[:3] + (225,)}
    rows = PICTURES[shape].strip("\n").split("\n")
    image = Image.new("RGBA", (16, 16))
    image.putdata([palette[c] for row in rows for c in row])
    return image


#: Das Teilchen der eigenen Wirkungen: ein kleiner Wirbel, der in vier Bildern vergeht (weiß, das Teilchen färbt ihn)
SWIRL = """
..WWWW.. ...ww... ........ ........
.W....W. ..w..w.. ...ww... ........
W..WW..W .w.ww.w. ...w.w.. ...w....
W.W..W.W .w.w.w.. ..w..w.. ....w...
W.W.W..W ..w...w. ...ww... ...w....
W..W..W. ..w..w.. ........ ........
.W...W.. ...ww... ........ ........
..WWW... ........ ........ ........"""


def swirl() -> Image.Image:
    image = Image.new("RGBA", (32, 8))
    for y, row in enumerate(SWIRL.strip("\n").split("\n")):
        for x, c in enumerate(row.replace(" ", "")):
            if c != ".":
                image.putpixel((x, y), (255, 255, 255, 255 if c == "W" else 200))
    return image


#: Die Härte der Welt kürzt jeden Trank (hero/rules/hardness.js, RULES.POTION). In Java steht auf der Flasche schon die kurze Zeit (HardWorld, POTION_DURATION_SCALE) – hier auch.
HARD = 0.5


def clock(ticks: int) -> str:
    """So lange wirkt es wirklich, wie es auf der Flasche steht."""
    ticks = int(ticks * HARD)
    return f"{ticks // 1200}:{ticks // 20 % 60:02d}"


def bottle(ctx, shape: str, base: str) -> str:
    """Das Bild eines Tranks (legt es an, wenn es noch fehlt)."""
    path = f"textures/kaw/item/potion/{shape}_{base}"
    file = ctx.rp / (path + ".png")
    if not file.exists():
        file.parent.mkdir(parents=True, exist_ok=True)
        picture(shape, colors()[base]).save(file, optimize=True)
    return path


def dipped(ctx, base: str) -> str:
    """Ein getränkter Pfeil: unser Stahlpfeil, die Spitze in der Farbe des Tranks."""
    path = f"textures/kaw/item/potion/tipped_arrow_{base}"
    file = ctx.rp / (path + ".png")
    ctx._make_room(file)
    file.parent.mkdir(parents=True, exist_ok=True)
    image = np.asarray(Image.open(ctx.source(f"assets/{MOD}/textures/item/steel_arrow.png")).convert("RGBA")).copy()
    h, w = image.shape[:2]
    y, x = np.mgrid[0:h, 0:w]
    tip = (x - y > w * 0.25) & (image[..., 3] > 0)
    light = image[..., :3].astype(float).mean(-1) / 255
    for row, column in zip(*np.nonzero(tip)):
        image[row, column] = shade(colors()[base], 0.35 + 1.15 * light[row, column])
    Image.fromarray(image, "RGBA").save(file)
    return path


def arrows(ctx, write) -> None:
    """Pfeile, die ein Achtel so lang wirken wie der Trank (wie in Minecraft; die Härte der Welt halbiert auch das, items/tipped.js); getränkt werden acht mit einem Verweiltrank."""
    table = {}
    for name, base, ticks, level in kinds():
        item, key = f"tipped_arrow_{name}", f"item.minecraft.tipped_arrow.effect.{MOD}.{base}"
        texts = []
        for code in ("de_DE", "en_US"):
            effect = ctx.name(f"effect.{MOD}.{base}", code) + (" II" if level else "")
            texts.append(f"{ctx.name(key, code)}\\n§9{effect} ({clock(ticks // 8)})")
        ctx.text(f"tip.{MOD}:{item}", *texts)
        ctx.text(f"item.{MOD}:{item}", ctx.name(key), ctx.name(key, "en_US"))
        write(item, {"minecraft:display_name": {"value": f"tip.{MOD}:{item}"}, "minecraft:icon": {"textures": {"default": ctx.item_texture(f"tipped_arrow_{base}", dipped(ctx, base))}},
                     "minecraft:max_stack_size": 64, "minecraft:tags": {"tags": ["minecraft:arrow"]}, "minecraft:allow_off_hand": True}, None, None)
        table[item] = [base, max(1, ticks // 8), level]
    ctx.write("bp", "scripts/data/tipped.js", "// Erzeugt von tools/kaw/potions.py: getränkter Pfeil -> [Wirkung, Ticks, Stufe].\nexport const TIPPED = " + json.dumps(table, separators=(",", ":")) + ";\n")


def thrown_pictures(ctx) -> dict:
    """Die Bilder geworfener Tränke: „splash_potion_stone_skin“ -> Bild."""
    bases = dict.fromkeys(base for _, base, _, _ in kinds())
    return {f"{shape}_{base}": bottle(ctx, shape, base) for shape in SHAPES[1:] for base in bases}


def run(ctx, write) -> list:
    """Schreibt die Gegenstände; gibt ihre Namen zurück (für die Gruppe im Kreativ-Inventar)."""
    names = []
    particle = ctx.rp / "textures/kaw/particle/effect.png"
    particle.parent.mkdir(parents=True, exist_ok=True)
    swirl().save(particle, optimize=True)
    for shape in SHAPES:
        for name, base, ticks, level in kinds():
            item = f"{shape}_{name}"
            key = f"item.minecraft.{shape}.effect.{MOD}.{base}"
            path = bottle(ctx, shape, base)
            texts = []
            for code in ("de_DE", "en_US"):
                effect = ctx.name(f"effect.{MOD}.{base}", code) + (" II" if level else "")
                texts.append(f"{ctx.name(key, code)}\\n§9{effect} ({clock(ticks // 4 if shape == 'lingering_potion' else ticks)})" + "".join(f"\\n§7{line}" for line in wrap(ctx.name(f"effect.{MOD}.{base}.description", code))))
            ctx.text(f"tip.{MOD}:{item}", *texts)
            ctx.text(f"item.{MOD}:{item}", ctx.name(key), ctx.name(key, "en_US"))
            components = {
                "minecraft:display_name": {"value": f"tip.{MOD}:{item}"}, "minecraft:icon": {"textures": {"default": ctx.item_texture(f"{shape}_{base}", path)}},
                "minecraft:max_stack_size": 1, "minecraft:tags": {"tags": [f"{MOD}:potions"]}}
            values = {"effect": base, "ticks": ticks, "level": level}
            if shape == "potion":
                components |= {"minecraft:food": {"nutrition": 0, "saturation_modifier": 0, "can_always_eat": True, "using_converts_to": "minecraft:glass_bottle"},
                               "minecraft:use_animation": "drink", "minecraft:use_modifiers": {"use_duration": 1.6, "movement_modifier": 0.35}}
            else:                       # (ohne Knopf fürs Handy: Mit ihm flöge er nicht, sobald das Fadenkreuz auf jemandem liegt, siehe USABLE in items.py)
                values["lingering"] = shape == "lingering_potion"
            write(item, components, "potion" if shape == "potion" else "throw_potion", values)
            names.append(item)
    arrows(ctx, write)
    return names


def dipping(ctx):
    """An der Werkbank: acht Pfeile rings um einen Verweiltrank."""
    for name, *_ in kinds():
        lingering = f"{MOD}:lingering_potion_{name}"
        yield f"tipped_arrow_{name}", {"pattern": ["AAA", "APA", "AAA"], "key": {"A": {"item": "minecraft:arrow"}, "P": {"item": lingering}}, "unlock": [{"item": lingering}],
                                       "result": {"item": f"{MOD}:tipped_arrow_{name}", "count": 8}}, "recipe_shaped"


def recipes(ctx):
    """Braurezepte: (Name, Inhalt, Art). Aus dem seltsamen Trank entsteht unser Trank, in jeder der drei Flaschen; Schwarzpulver und Drachenatem machen aus einem fertigen
    Wurf- und Verweiltrank. „potion_type:awkward“ meint in Bedrock nur den Trinktrank. Wurf- und Verweiltrank erkennt es an der Zahl 4 hinter dem Namen: Ohne sie nähme es
    jede solche Flasche, auch eine mit Wasser (beides auf dem Server nachgesehen, tests/brauen.js)."""
    def mix(name, start, reagent, end):
        return f"brew_{name}", {"input": start, "reagent": reagent, "output": end}, "recipe_brewing_mix"

    known = {name for name, *_ in kinds()}
    for reagent, base in REAGENTS.items():
        yield mix(base, "minecraft:potion_type:awkward", f"{MOD}:{reagent}", f"{MOD}:potion_{base}")
        for shape in SHAPES[1:]:
            yield mix(f"awkward_{shape}_{base}", f"minecraft:{shape}:4", f"{MOD}:{reagent}", f"{MOD}:{shape}_{base}")
        for shape in SHAPES:
            for prefix, dust in (("long", "minecraft:redstone"), ("strong", "minecraft:glowstone_dust")):
                yield mix(f"{shape}_{prefix}_{base}", f"{MOD}:{shape}_{base}", dust, f"{MOD}:{shape}_{prefix}_{base}")
    for name in sorted(known):
        yield mix(f"thrown_{name}", f"{MOD}:potion_{name}", "minecraft:gunpowder", f"{MOD}:splash_potion_{name}")
        yield mix(f"lingering_{name}", f"{MOD}:splash_potion_{name}", "minecraft:dragon_breath", f"{MOD}:lingering_potion_{name}")
