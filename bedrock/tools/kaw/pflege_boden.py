"""Dieselben Bauwerke auf anderem Boden: Der Export kennt Ausgrabung, Räuberlager und Fehlerzone nur auf der Wiese; in Java liegen sie in der Wüste im Sand, auf den
Tafelbergen im roten Sand und in der Schneeebene im Schnee (DigSite.Dig, BanditCamp.surface, ErrorZone.HOME). Hier entstehen diese Fassungen aus den
Wiesenmustern. Sie heißen „site/dig_site_sand/0“ und stehen damit hinter den alten Spielarten; welche wohin gehört, sagt looks.py."""
from __future__ import annotations

import re

from .pflege import AIR, K, M, Work, _noise_at, is_air

_PLANT = re.compile(r"minecraft:(short_grass|tall_grass|fern|large_fern|bush|oxeye_daisy|cornflower|poppy|dandelion|azure_bluet|allium|\w+_tulip|lily_of_the_valley|"
                    r"flowering_azalea|azalea|wildflowers|pink_petals|leaf_litter)(\[|$)")
#: Mauerreste der Ausgrabung: Ziegel -> (Sand, roter Sand)
_STONES = {"stone_bricks": "cut_{}sandstone", "cracked_stone_bricks": "{}sandstone", "mossy_stone_bricks": "smooth_{}sandstone", "chiseled_stone_bricks": "chiseled_{}sandstone",
           "stone_brick_wall": "{}sandstone_wall", "stone_brick_stairs": "{}sandstone_stairs", "stone_brick_slab": "cut_{}sandstone_slab",
           "mossy_stone_brick_stairs": "smooth_{}sandstone_stairs", "mossy_stone_brick_slab": "smooth_{}sandstone_slab", "mossy_stone_brick_wall": "{}sandstone_wall"}


def _dig(ground: str):
    red = "red_" if ground == "red" else ""
    sand, rock, second, third = M + red + "sand", M + red + "sandstone", M + ("orange_terracotta" if red else "smooth_sandstone"), M + ("terracotta" if red else "orange_terracotta")

    def change(work, x, y, z, state):
        name, _, props = state.partition("[")
        name = name.removeprefix(M)
        if name in _STONES:
            new = _STONES[name].format(red)
            return M + new + ("[" + props if props else "")
        if name == "suspicious_gravel":
            return state.replace("suspicious_gravel", "suspicious_sand")
        if name in ("grass_block", "dirt_path", "rooted_dirt"):
            return sand if name == "grass_block" or _noise_at(x, 1, z) < 0.6 else second
        if name == "coarse_dirt":
            return second if y < -1 else sand
        if name == "gravel":
            return third
        if name == "dirt":
            return rock if y < 0 else sand
        if name == "packed_mud":                  # in den Wänden Fels, wo gegraben wird Sand
            return sand if work.at(x, y + 1, z) and is_air(work.at(x, y + 1, z)) else rock
        return state
    return change


def _camp(ground: str):
    red = "red_" if ground == "red" else ""
    top = M + ("snow_block" if ground == "snow" else red + "sand")

    def change(work, x, y, z, state):
        name = state.partition("[")[0].removeprefix(M)
        if name == "grass_block":
            return top
        if ground == "snow":
            return state
        if name == "coarse_dirt" and y < 0:
            return M + f"smooth_{red}sandstone"
        if name in ("dirt_path", "dirt", "rooted_dirt") and y < 0:
            return M + red + "sandstone"
        return state
    return change


def _zone(ground: str):
    """In der Fehlerzone liegen Fetzen aller Landschaften: Heimat und Fremdes tauschen die Plätze."""
    home = {"sand": "sand", "red": "red_sand", "snow": "snow_block"}[ground]
    under = {"sand": "sandstone", "red": "red_sandstone", "snow": "dirt"}[ground]

    def change(work, x, y, z, state):
        name = state.partition("[")[0].removeprefix(M)
        if name == "grass_block":
            return M + home
        if name in (home, "snow_block" if ground == "snow" else home):
            return M + "grass_block[snowy=false]"
        return M + under if name == "dirt" else state
    return change


JOBS = {"dig_site": _dig, "bandit_camp": _camp, "error_zone": _zone}
#: Neuer Name -> (Muster, aus dem es entsteht, Art, Boden)
EXTRA = {f"site/{kind}_{ground}/{n}": (f"site/{kind}/{n}", kind, ground)
         for kind, grounds in {"dig_site": ("red", "sand"), "bandit_camp": ("red", "sand", "snow"), "error_zone": ("red", "sand", "snow")}.items()
         for ground in grounds for n in range(3)}


def extra(source) -> list:
    """Die Namen der abgeleiteten Muster, deren Vorbild es in dieser Quelle gibt."""
    return [name for name, (base, _, _) in EXTRA.items() if base in source]


def derive(name: str, sample):
    """Zieht dem Wiesenmuster den Boden seiner neuen Gegend an."""
    from .structures import bedded
    _, kind, ground = EXTRA[name]
    change, work = JOBS[kind](ground), Work(sample)
    todo = []
    for (cx, cy, cz) in zip(*((work.cells >= 0).nonzero())):
        x, y, z = int(cx) + work.o[0], int(cy) + work.o[1], int(cz) + work.o[2]
        state = work.java[work.cells[cx, cy, cz]]
        if _PLANT.match(state):                   # Gras und Blumen wachsen hier nicht
            new = (M + "dead_bush" if ground != "snow" and _noise_at(x, y, z) < 0.3 and "half=upper" not in state else AIR) if kind != "error_zone" else state
        else:
            new = change(work, x, y, z, state)
        if new != state:
            todo.append((x, y, z, new))
    for x, y, z, new in todo:
        work.put(x, y, z, new, True)
    sample = work.done()
    sample.name, sample.info = name, {**sample.info, "sample": f"{kind}_{ground}"}
    sample.parts = [(n, sample.info, *bedded(sample.data["palette"], o, c)) for n, _, o, c in sample.parts]
    return sample
