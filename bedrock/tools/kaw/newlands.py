"""Was auf dem Drachenfriedhof und im Blauregental wächst, liegt und zu finden ist – alles entsteht mit dem Chunk (Features und Vorlagen), kein Script.

Die Formen kommen aus gerippe.py und blauregen.py, der Boden und die Farben stehen in worldbiomes.py, die Blöcke in dazu_land.py. Die Bodenpflanzen kommen vor den Bäumen
und Gerippen: So stehen sie auch darunter."""
from __future__ import annotations

from . import blauregen as vale, gerippe as bones, strandgut
from .common import MOD
from .worldbiomes import where
from .worldgen import SURFACE, _one_in, _uniform, own_ground

K, M = f"{MOD}:", "minecraft:"
COLORS = ("violet", "white", "pink")
#: Gewachsener Boden der beiden Landschaften
WASTE = [K + n for n in ("red_earth", "cracked_red_earth", "bone_sand", "rust_rock")] + [f"{M}{n}" for n in ("sand", "red_sand", "dirt", "coarse_dirt", "grass_block", "gravel", "stone")]
MEADOW = [f"{M}{n}" for n in ("grass_block", "moss_block", "dirt", "coarse_dirt", "podzol", "dirt_with_roots", "clay", "gravel", "stone")]
#: Was unter einer Form verschwinden darf: Luft, Pflanzen und der Boden selbst – nie das nächste Gerippe oder der Stamm des Nachbarbaums
PLANTS = [f"{M}{n}" for n in ("air", "short_grass", "tall_grass", "fern", "large_fern", "snow_layer", "leaf_litter", "deadbush", "short_dry_grass", "tall_dry_grass", "firefly_bush", "lilac",
                              "allium", "azure_bluet", "lily_of_the_valley", "wildflowers", "pink_petals", "moss_carpet", "oxeye_daisy", "cornflower", "waterlily", "water",
                              "flowing_water", "bush")]
SOFT = PLANTS + [K + n for n in ("dragon_thorn", "bone_bloom", "fire_lily", "vale_iris", "lavender", "moonflower", "grove_bell")] + [
    f"{K}{c}_wisteria_{part}" for c in COLORS for part in ("leaves", "vines", "vines_plant", "petals")]


def lying_dragon(turn: int) -> dict:
    """Die Stücke eines ganzen Drachen, von der Mitte aus: Name -> (x, z, [Form]). `turn`: 0 liegt er nach Osten, 1 nach Süden. Zuerst das, was unter anderem liegt."""
    yaw = -90 * turn
    parts = {"gold": (0, 0, bones.hoard(turn)), "body": (0, 0, bones.arches(20, yaw, pairs=6, high=8.4, wide=5.4)), "head": (15, 0, bones.skull(21 + 3 * turn, yaw, size=1.0, sink=-1.2)),
             "tail": (-15, 0, bones.tail(21, yaw + 180, 5.6, -1.4, 2.2, 1.15)), "left": (3, 13, bones.wing(20, yaw + 200)), "right": (3, -13, bones.wing(22, yaw + 160))}
    return {part: ((along, aside) if not turn else (-aside, along)) + ([shape],) for part, (along, aside, shape) in parts.items()}


class NewLands:
    def __init__(self, land):
        self.land, self.world = land, land.world
        self.feature = land.world.feature

    # ------------------------------------------------------------------------------------------------ Werkzeug
    def form(self, name: str, shapes: list, soils: list, weights=None) -> str:
        """Schreibt die Spielarten einer Form als Vorlagen; das Feature `<name>_at` setzt eine davon mit dem Fuß auf seine Stelle, `<name>` sucht dazu festen Boden."""
        low = self.land.templates(name, [(t, *t.merged()) for t in shapes])
        some = [[self.feature(f"{name}_{n}", "structure_template_feature", {"structure_name": f"kaw:feature/{name}_{n}", "adjustment_radius": 0, "facing_direction": "south", "constraints": {
            "block_intersection": {"block_allowlist": SOFT + soils}}}), (weights or [1] * len(shapes))[n]] for n in range(len(shapes))]
        at = self.feature(f"{name}_at", "scatter_feature", {"places_feature": self.feature(f"{name}_any", "weighted_random_feature", {"features": some}), "distribution": {
            "iterations": 1, "coordinate_eval_order": "xzy", **{axis: int(v) for axis, v in zip("xyz", low)}}})
        self.land.kinds[name] = at
        return self.land.grounded(name, at, soils)

    def rule(self, name: str, places: str, biome: str, step: str, count=1, chance: int | None = None, flat: tuple | None = None, y=SURFACE, **spot) -> None:
        """Eine Regel: `count` mal je Chunk oder in einem von `chance` Chunks; `flat`: (so viel darf es steigen, so viel fallen, in dieser Entfernung)."""
        from .landscape import _level, _only
        self.world.rule(f"{name}_rule", places, where("kaw:" + biome), step, {
            "iterations": count, **({"scatter_chance": _one_in(chance)} if chance else {}), "coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16),
            "y": _only(y, _level(flat)), **spot})

    def green(self, name: str, biome: str, blocks: list, soils: list, count, tries: int, reach: int, chance: int | None = None) -> None:
        """Bodenpflanzen in Grüppchen: [(Block, Gewicht) …]; hohe bekommen ihre obere Hälfte."""
        one = self.land.standing(name, blocks, soils)
        self.rule(name, self.world.patch(f"{name}_patch", one, tries, reach), biome, "before_surface_pass", count, chance)

    def ground(self, name: str, block: str, replaces: list, tries: int, reach: int) -> str:
        """Färbt den Boden ringsum: ersetzt den obersten Block, zur Mitte hin dichter."""
        one = self.feature(f"{name}_block", "single_block_feature", {"places_block": block, "enforce_placement_rules": False, "enforce_survivability_rules": False, "may_replace": replaces})
        down = self.feature(f"{name}_top", "scatter_feature", {"places_feature": one, "distribution": {"iterations": 1, "x": 0, "y": -1, "z": 0}})
        spot = self.land.grounded(f"{name}_spot", down, replaces)
        bell = {"distribution": "gaussian", "extent": [-reach, reach]}
        return self.feature(name, "scatter_feature", {"places_feature": spot, "distribution": {"iterations": tries, "coordinate_eval_order": "xzy", "x": bell, "z": bell, "y": 0}})

    def together(self, name: str, first: str, *more: str) -> str:
        """Erst das eine; nur wenn es einen Platz fand, auch der Rest."""
        rest = more[0] if len(more) == 1 else self.feature(f"{name}_rest", "aggregate_feature", {"features": list(more)})
        return self.feature(name, "sequence_feature", {"features": [first, rest]})

    # ------------------------------------------------------------------------------------------------ Drachenfriedhof
    def graveyard(self) -> None:
        here = "dragon_graveyard"
        self.green("grave_grass", here, [(f"{M}short_dry_grass", 6), (f"{M}tall_dry_grass", 3), (f"{M}deadbush", 1)], WASTE, 3, 16, 7)
        self.green("grave_thorns", here, [(K + "dragon_thorn", 1)], WASTE, 1, 14, 5, chance=2)
        self.green("grave_lilies", here, [(K + "fire_lily", 1)], WASTE, 1, 9, 5, chance=9)
        # Knochensand und Knochenblüten rund um jedes Gerippe
        sand = self.ground("grave_sand", K + "bone_sand", [K + "red_earth", K + "cracked_red_earth"], 70, 9)
        blooms = self.land.scattered("grave_blooms", [(K + "bone_bloom", 1)], 7, 8, WASTE, wet=False)
        yaws = lambda n, step, start=0: [start + k * step for k in range(n)]  # noqa: E731
        kinds = {
            "dragon_skull": ([bones.skull(k, a, pitch=(4, 7, -3, 9, 2, 5)[k], roll=(0, 5, -4, 8, -9, 3)[k], sink=(-1.2, -0.6, -1, 0.4, 0, -1.2)[k]) for k, a in enumerate(yaws(6, 61, 20))], 14),
            "dragon_ribs": ([bones.cage(k, a, pairs=(7, 6, 7, 6, 7, 5)[k], high=(9, 8, 10, 7.5, 9.5, 8.5)[k]) for k, a in enumerate(yaws(6, 33, 8))], 19),
            "dragon_arches": ([bones.arches(k, a, drop=(0.9, 4, -3, 6, 2, 0)[k]) for k, a in enumerate(yaws(6, 31, 15))], 19),
            "dragon_tail": ([bones.tail(k, a, (3.4, 2, 5, 1.2, 4, 2.6)[k], (-1.2, -1, -1.4, 0.2, -1, -1.2)[k]) for k, a in enumerate(yaws(6, 59, 5))], 15),
            "dragon_claw": ([bones.claw(k, a) for k, a in enumerate(yaws(4, 95, 10))], 24),
            "dragon_wing": ([bones.wing(k, a) for k, a in enumerate(yaws(6, 61, 12))], 20),
        }
        for name, (shapes, chance) in kinds.items():
            places = self.together(f"grave_{name}", self.form(name, shapes, WASTE), sand, blooms)
            self.rule(f"grave_{name}", places, here, "surface_pass", chance=chance, flat=(2, 2, 5))
        self.rule("grave_shards", self.form("bone_shards", [bones.tusk(k) for k in range(6)], WASTE), here, "surface_pass", chance=4, flat=(2, 2, 3))
        self.dragon(here, sand, blooms)
        self.rule("grave_spires", self.form("rust_spire", [bones.spire(k) for k in range(6)], WASTE), here, "surface_pass", chance=8, flat=(3, 3, 3))
        self.rule("grave_boulders", self.form("rust_boulder", [bones.boulder(k) for k in range(6)], WASTE), here, "surface_pass", chance=3, flat=(2, 2, 2))
        self.rule("grave_trees", self.form("withered_tree", [bones.dead_tree(k) for k in range(6)], WASTE), here, "surface_pass", chance=3, flat=(2, 3, 2))

    def dragon(self, here: str, sand: str, blooms: str) -> None:
        """Ein ganzer Drache, wie er niedersank, gut vierzig Blöcke lang (lying_dragon). Jedes Stück steht auf seinem eigenen Grund."""
        lays = []
        for turn in (0, 1):
            pieces = []
            for part, (x, z, shapes) in lying_dragon(turn).items():
                self.form(f"lying_dragon_{part}_{turn}", shapes, WASTE)
                pieces.append(self.feature(f"lying_dragon_{part}_{turn}_there", "scatter_feature", {"places_feature": f"{K}lying_dragon_{part}_{turn}_at", "distribution": {
                    "iterations": 1, "coordinate_eval_order": "xzy", "x": x, "z": z, "y": own_ground(f"{SURFACE} - v.originy")}}))
            lays.append([self.feature(f"lying_dragon_{turn}", "aggregate_feature", {"features": [*pieces, sand, blooms]}), 1])
        whole = self.feature("lying_dragon", "weighted_random_feature", {"features": lays})
        self.rule("grave_lying_dragon", whole, here, "surface_pass", chance=36, flat=(2, 2, 14), x=8, z=8)

    # ------------------------------------------------------------------------------------------------ Blauregental
    def vale(self) -> None:
        here, water = "wisteria_vale", (1, 1, 6)
        self.green("vale_grass", here, [(f"{M}short_grass", 12), (f"{M}fern", 2), (f"{M}tall_grass", 1)], MEADOW, 6, 32, 7)
        for name, blocks, count, tries, reach, chance in (
                ("vale_lilac", [(f"{M}lilac", 1)], 1, 12, 5, 4), ("vale_lavender", [(K + "lavender", 1)], 1, 26, 5, 5), ("vale_irises", [(K + "vale_iris", 1)], 1, 14, 5, 4),
                ("vale_flowers", [(f"{M}allium", 3), (f"{M}azure_bluet", 3), (f"{M}lily_of_the_valley", 2), (f"{M}cornflower", 1)], 1, 22, 7, 2),
                ("vale_bells", [(K + "grove_bell", 1)], 1, 12, 5, 7), ("vale_moonflowers", [(K + "moonflower", 1)], 1, 8, 5, 12), ("vale_fireflies", [(f"{M}firefly_bush", 1)], 1, 5, 6, 3)):
            self.green(name, here, blocks, MEADOW, count, tries, reach, chance)
        self.rule("vale_ponds", self.form("vale_pond", [vale.pond(n) for n in range(5)], MEADOW), here, "before_surface_pass", chance=5, flat=water)
        self.rule("vale_bridges", self.form("vale_bridge", [vale.pond(20, True), vale.pond(21, True)], MEADOW), here, "before_surface_pass", chance=22, flat=water)
        self.rule("vale_arbors", self.form("vale_arbor", [vale.arbor(n) for n in range(3)], MEADOW), here, "before_surface_pass", chance=34, flat=(1, 1, 4))
        self.rule("vale_boulders", self.form("rune_boulder", [vale.rune_boulder(n) for n in range(5)], MEADOW), here, "before_surface_pass", chance=6, flat=(2, 2, 2))
        # Violett steht überall, dazwischen ganze Haine in Weiß und Rosa (das Rauschen teilt das Tal auf)
        noise = "q.noise(v.originx / 90.0, v.originz / 90.0)"
        often = {"violet": f"math.abs({noise}) < 0.32 ? math.random_integer(1, 3) : math.random_integer(0, 1)", "white": f"{noise} < -0.22 ? math.random_integer(1, 2) : 0",
                 "pink": f"{noise} > 0.22 ? math.random_integer(1, 2) : 0"}
        for color in COLORS:
            tree = self.form(f"{color}_wisteria_tree", [vale.tree(color, n) for n in range(6)], MEADOW, [3, 2, 3, 2, 3, 2])
            carpet = self.land.scattered(f"{color}_petals", [(f"{K}{color}_wisteria_petals", 1)], 26, 8, MEADOW, wet=False)
            self.rule(f"vale_{color}_trees", self.together(f"vale_{color}_grove", tree, carpet), here, "surface_pass", often[color], flat=(3, 4, 2))
            self.rule(f"vale_{color}_bushes", self.form(f"{color}_wisteria_bush", [vale.bush(color, n) for n in range(3)], MEADOW), here, "surface_pass",
                      often[color].replace("random_integer(1, 3)", "random_integer(0, 1)").replace("random_integer(1, 2)", "random_integer(0, 1)"), flat=(2, 2, 2))

    # ------------------------------------------------------------------------------------------------ Minecrafts kahle Landschaften
    def bare_lands(self) -> None:
        """Strand, Schneeebene und Pilzland sind in Minecraft leer: ein wenig Dünengras und Treibholz, Fichtenhaine und zugefrorene Teiche, nachts leuchtende Pilze."""
        from .landscape import GROUND, SEA, SHAPES, _level, _only
        spot = {"coordinate_eval_order": "xzy", "x": _uniform(0, 16), "z": _uniform(0, 16)}
        noise = lambda wide: f"q.noise(v.originx / {wide}.0, v.originz / {wide}.0)"  # noqa: E731
        dune = self.land.scattered("beach_grass", [(f"{M}short_dry_grass", 3), (f"{M}tall_dry_grass", 2)], 11, 5, [f"{M}sand"], wet=False)
        self.world.rule("beach_grass_rule", dune, where("beach"), "final_pass", {
            "iterations": f"{noise(48)} > -0.1 ? 2 : 0", **spot, "y": f"{SURFACE} > {SEA} ? {SURFACE} : -999"})
        sand = [f"{M}{n}" for n in ("sand", "gravel", "sandstone", "dirt", "grass_block")]
        self.world.rule("beach_driftwood_rule", self.form("driftwood", [strandgut.driftwood(n) for n in range(6)], sand), where("beach"), "surface_pass", {
            "iterations": 1, "scatter_chance": _one_in(4), **spot, "y": _only(SURFACE, ("", f"{SURFACE} >= {SEA} && {SURFACE} <= {SEA + 3}"), _level((1, 1, 2)))})
        # Schneeebene: Haine junger Fichten, wo das Rauschen hoch steht, dazwischen Büsche und hie und da ein Teich
        snow = where("snowy_plains")
        for name, shape, count in (("snowy_groves", "young_spruce", f"{noise(110)} > 0.25 ? 2 : 0"), ("snowy_bushes", "spruce_bush", f"{noise(110)} > 0.05 ? 1 : 0")):
            path, kinds = next((p, v[1]) for p, v in SHAPES.items() if v[0] == shape)
            self.world.rule(f"{name}_rule", self.land.grounded(name, self.land.shape(path, shape, kinds), GROUND), snow, "surface_pass", {
                "iterations": count, **spot, "y": _only(SURFACE, _level((2, 3, 2)))})
        earth = [f"{M}{n}" for n in ("grass_block", "dirt", "coarse_dirt", "gravel", "stone", "snow", "podzol", "ice", "packed_ice")]
        self.world.rule("snowy_ponds_rule", self.form("ice_pond", [strandgut.ice_pond(n) for n in range(5)], earth), snow, "before_surface_pass", {
            "iterations": 1, "scatter_chance": _one_in(16), **spot, "y": _only(SURFACE, _level((1, 1, 6), True))})
        # Pilzland
        glow = self.land.scattered("mushroom_glow", [(K + "glowcap", 4), (f"{M}brown_mushroom", 1), (f"{M}red_mushroom", 1)], 9, 5, [f"{M}mycelium"], wet=False)
        self.world.rule("mushroom_glow_rule", glow, where("mushroom_fields"), "final_pass", {"iterations": 1, "scatter_chance": _one_in(2), **spot, "y": SURFACE})

    def run(self) -> None:
        self.graveyard()
        self.vale()
        self.bare_lands()
