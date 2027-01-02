"""Arachnophobie-Modus: Jede Spinne kann ein Moosling sein – ein Moosball mit Stummelfüßen (MooslingRenderer und MooslingModel der Java-Mod). Dieser Schritt
gibt jeder Spinne die zweite Gestalt; welche zu sehen ist, sagt `variable.moos`. Eigene Spinnen tragen dafür die Eigenschaft kingdomsatwar:moos
(bp/entities/helfer.patch.json), die beiden von Minecraft ein Stück Moosteppich in der zweiten Hand (Eigenschaften kann man ihnen nicht geben);
beides setzt scripts/helpers/mosslings.js."""
from . import armor
from .entity_looks import CUTOUT, GLOWING, Pictures
from .golems import Figure

STEP = 49

#: Spinne -> (Bild unter textures/entity/moosling, leuchtet etwas?, Zeichen obenauf, Größe gegenüber dem, was die Beschreibung schon vergrößert)
KINDS = {
    "spider": ("moosling", False, "sprout", 1.0), "cave_spider": ("moosling_hoehle", True, "sprout", 0.7), "brood_mother": ("moosling", False, "sprout", 1.0),
    "ice_spider": ("moosling_frost", True, "crystals", 1 / 1.3), "spiderling": ("moosling_klein", False, "sprout", 0.45), "web_weaver": ("moosling_weberin", False, "knit_cap", 0.95),
    "spider_queen": ("moosling_koenigin", False, "crown", 1.35), "spider_knight": ("moosling_ritter", False, "rider", 1.15),
    "star_spiderling": ("moosling_stern", True, "crystals", 0.6 / 0.34), "star_weaver": ("moosling_stern", True, "crystals", 2.6 / 2),
}
EXTRAS = {"sprout", "crown", "knit_cap", "crystals", "rider"}
MARK = "query.is_item_name_any('slot.weapon.offhand', 'minecraft:moss_carpet')"
OWN = "query.property('kingdomsatwar:moos')"
#: Laufend hüpft und watschelt er, die Füße abwechselnd gehoben; stehend atmet er. (`variable.moos_f` ist seine Größe.)
SPEED, STEPS = "math.min(1, query.modified_move_speed * 1.5)", "math.sin(query.modified_distance_moved * 51.6)"
MOTION = {
    "kaw_moos_head": {"position": [0, f"math.abs({STEPS}) * {SPEED} * 1.8 * variable.moos_f", 0], "rotation": ["query.target_x_rotation", "query.target_y_rotation", f"{STEPS} * {SPEED} * 6.9"],
                      "scale": [breath := f"1 + math.sin(query.life_time * 103) * 0.025 * (1 - {SPEED})", f"1 - math.sin(query.life_time * 103) * 0.025 * (1 - {SPEED})", breath]},
    "kaw_moos_front": {"position": [0, f"math.max(0, {STEPS}) * {SPEED} * 1.5 * variable.moos_f", 0]},
    "kaw_moos_back": {"position": [0, f"math.max(0, -{STEPS}) * {SPEED} * 1.5 * variable.moos_f", 0]},
    # (was der Reiter der Spinne in Händen hält, verschwindet mit ihm)
    "rightItem": {"scale": 0}, "leftItem": {"scale": 0},
    "kaw_moos_sprout": {"rotation": [0, 0, f"math.sin(query.life_time * 80.2) * 4.6 + {STEPS} * {SPEED} * 11.5"]},
}


def shape(extra, size):
    """Der Moosball mit einem Zeichen obenauf, um die Füße herum vergrößert."""
    root, picture = armor.read_geometry("MooslingGeometry")
    bones = [{"name": "kaw_moos", "pivot": [0, 0, 0]}]
    for part in root.parts:
        name = {"head": "kaw_moos_head", "body0": "kaw_moos_front", "body1": "kaw_moos_back"}.get(part.name)
        if not name or part.empty:
            continue
        part.name = name
        part.parts = [p for p in part.parts if p.name not in EXTRAS or p.name == extra]
        for p in part.parts:
            if p.name == "sprout":
                p.name = "kaw_moos_sprout"
        bones += armor.bones(part, "kaw_moos", (0, 24 * (1 - size), 0), name + "_", size)
    return bones, picture


def run(ctx):
    pictures, count = Pictures(ctx), 0
    for name, (picture, glows, extra, size) in KINDS.items():
        f = Figure(ctx, name)
        if not f.ready:
            continue
        bones, across = shape(extra, size)
        f.look["geometry"]["moos"] = f.add_model(f"geometry.kaw.{name}_moos", bones, across)
        base, glow = (f"kingdomsatwar:textures/entity/moosling/{picture}{end}.png" for end in ("", "_glow"))
        f.look["textures"]["moos"] = pictures.glowing(f"moosling/{picture}", base, glow) if glows else pictures.plain(f"moosling/{picture}", base)
        f.look["materials"]["moos"] = GLOWING if glows else CUTOUT
        # Was die Spinne sonst zeichnet, bleibt dann aus
        order = []
        for entry in f.look["render_controllers"]:
            key, rule = (entry, None) if isinstance(entry, str) else next(iter(entry.items()))
            if key.endswith(".moos"):
                continue
            rule = "!variable.moos" if rule in (None, "!variable.moos") else rule if "variable.moos" in rule else f"!variable.moos && ({rule})"
            order.append({key: rule})
        f.look["render_controllers"] = order
        f.layer("moos", f.look["textures"]["moos"], geometry="moos", material="moos", when="variable.moos")
        lines = [line for line in f.scripts.get("pre_animation", []) if not line.startswith("variable.moos")]
        f.scripts["pre_animation"] = [f"variable.moos = {OWN if f.look['identifier'].startswith('kingdomsatwar:') else MARK};", f"variable.moos_f = {size:.4g};"] + lines
        f.look.setdefault("animations", {})["moos"] = "animation.kaw.moosling.move"
        f.scripts["animate"] = [e for e in f.scripts.get("animate", []) if e != {"moos": "variable.moos"}] + [{"moos": "variable.moos"}]
        f.save()
        count += 1
    ctx.rewrite("rp", "animations/moosling.animation.json", {"format_version": "1.8.0", "animations": {"animation.kaw.moosling.move": {"loop": True, "bones": MOTION}}})
    ctx.report(f"{count} Spinnen können Mooslinge sein")
