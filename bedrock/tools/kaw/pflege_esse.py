"""Die Brücken der Aschenesse (AshForge.Bridge in Java) und die Stege des Flammenheiligtums (FlameSanctum.bridge). Der Exporter kennt nur Turm, Plattform und je
einen Stummel, denn wie weit eine Brücke reicht und worin sie endet, entscheidet in Java erst das Gelände.

Aschenesse: Von allen vier Toren der Schmiede geht eine Brücke aus. Zwei enden auf einem Wachturm über der Lava, zwei hinter einem Tor in einer Stube, die in
ihrer eigenen Klippe aus Schwarzstein steckt – so stimmt es im offenen Lavameer wie mitten im Gestein. Je Spielart wechselt, welche der vier Stuben
(Glutkammer, Vorrat, Wachstube, Kerker) im Fels liegt und welche ein Turm ist.

Flammenheiligtum: Der vordere Steg endet an einer Anlegestelle, von der Stufen zur Lava führen, die beiden seitlichen gehen durch einen Torbogen und einen
Stollen im Fels hinab an ein kleines Ufer. So kommt man überhaupt hinauf.

Jeder Anbau entsteht in seinem eigenen Rahmen nach Süden (+z) und wird dann gedreht."""
from __future__ import annotations

import math
import re

from .pflege import AIR, K, M, Work, _noise_at, rule, stairs, turn

DECK, DEPTH = 9, 6
GLOW, STORE, GUARD, JAIL = range(4)
#: So lang ist eine Brücke, bis der Fels kommt oder der Wachturm (Mitte sechs weiter)
TO_ROCK, TO_TOWER = 26, 31
BS = M + "polished_blackstone_brick"


def _slab(block: str) -> str:
    return f"{block}_slab[type=top,waterlogged=false]"


def _eight(x: int, z: int) -> float:
    """Abstand im Achteck (AshForge.m)."""
    return max(abs(x), abs(z), (abs(x) + abs(z)) / 1.4)


class Frame:
    """Ein Anbau in seinem eigenen Rahmen (er wächst nach +z): Blöcke, Daten und Wachen, die `lay` gedreht ins Muster legt."""
    LOOT = ""

    def __init__(self, seed: int):
        self.seed, self.blocks, self.nbt, self.guards = seed, {}, {}, []

    # ---- Baustoffe
    def noise(self, x, y, z) -> float:
        return _noise_at(x + 31 * self.seed, y, z + 57 * self.seed)

    def brick(self, x, y, z) -> str:
        return M + ("nether_bricks" if self.noise(x, y, z) < 0.8 else "cracked_nether_bricks")

    def black(self, x, y, z) -> str:
        n = self.noise(x, y + 500, z)
        return (BS + "s") if n < 0.6 else M + "cracked_polished_blackstone_bricks" if n < 0.84 else M + ("blackstone" if n < 0.96 else "gilded_blackstone")

    def rubble(self, x, y, z) -> str:
        n = self.noise(x, y + 900, z)
        return M + "blackstone" if n < 0.48 else M + "basalt[axis=y]" if n < 0.76 else BS + "s" if n < 0.94 else M + "magma_block"

    def cliff(self, x, y, z) -> str:
        """Der Fels um eine Stube: Schwarzstein und Bündel aus Basaltsäulen, hier und da Netherstein; an der Lava glüht er."""
        if y < 1 and self.noise(x, y + 77, z) < 0.1:
            return M + "magma_block"
        bundle, vein = self.noise(x // 3, 300, z // 3), self.noise(x // 4, y // 5 + 350, z // 4)
        if bundle > 0.6:
            return M + "basalt[axis=y]"
        n = self.noise(x, y + 40, z)
        return M + ("netherrack" if vein > 0.86 else "smooth_basalt" if n > 0.88 else "blackstone")

    # ---- Setzen
    def set(self, x, y, z, state):
        self.blocks[x, y, z] = state
        self.nbt.pop((x, y, z), None)

    def at(self, x, y, z) -> str:
        return self.blocks.get((x, y, z), "")

    def lantern(self, x, y, z, hanging: bool):
        self.set(x, y, z, f"{M}soul_lantern[hanging={str(hanging).lower()},waterlogged=false]")

    def hang(self, x, top, z, chain: int):
        for i in range(chain):
            self.set(x, top - i, z, M + "iron_chain[axis=y,waterlogged=false]")
        self.lantern(x, top - chain, z, True)

    def wall(self, x, y, z):
        self.set(x, y, z, BS + "_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")

    def brazier(self, x, y, z):
        self.wall(x, y, z)
        self.set(x, y + 1, z, M + "soul_campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")

    def chest(self, x, y, z, facing: str):
        self.set(x, y, z, f"{M}chest[facing={facing},type=single,waterlogged=false]")
        self.nbt[x, y, z] = {"id": M + "chest", "LootTable": self.LOOT}

    def spawner(self, x, y, z):
        self.set(x, y, z, M + "spawner")
        self.nbt[x, y, z] = "spawner"

    def down(self, x, top, z, edge: bool):
        for y in range(top, -DEPTH - 1, -1):
            self.set(x, y, z, self.black(x, y, z) if edge else self.rubble(x, y, z))

    # ---- Ins Muster
    def lay(self, work: Work, quarters: int, spawner: dict, guard: dict):
        def spun(x, z):
            for _ in range(quarters):
                x, z = -z, x
            return x, z
        for (x, y, z), state in self.blocks.items():
            a, c = spun(x, z)
            work.put(a, y, c, turn(state, quarters), True)
        for (x, y, z), nbt in self.nbt.items():
            a, c = spun(x, z)
            work.data(a, y, c, dict(spawner) if nbt == "spawner" else nbt)
        for x, y, z, yaw in self.guards:
            a, c = spun(x - 0.5, z - 0.5)
            work.sample.data["entities"].append({**guard, "part": 0, "pos": [a + 0.5, float(y), c + 0.5], "yaw": (yaw + 90 * quarters) % 360})


class Wing(Frame):
    """Eine Brücke der Aschenesse."""
    LOOT = "kingdomsatwar:chests/site/ash_forge"

    def __init__(self, seed: int, kind: int, rock: bool):
        super().__init__(seed)
        self.kind, self.rock = kind, rock
        self.build()

    def build(self):
        length = TO_ROCK if self.rock else TO_TOWER
        last = length - 1 if self.rock else length
        piers = list(range(22, last - 2, 8))
        if self.rock:
            self.crag(length)
        for z in range(13, last + 1):
            self.span(z, length, piers)
        for p in piers:
            for z in (p, p + 1):
                for x in range(-3, 4):
                    self.down(x, DECK - 2, z, abs(x) == 3)
        if self.rock:
            self.portal(length)
            self.tunnel(length + 1, length + 4)
            self.chamber(length + 5)
        else:
            self.watchtower(length + 6)

    def span(self, z, length, piers):
        """Ein Querschnitt: Deck mit Mittellinie, Brüstung mit Laternenpfosten, darunter die Bögen."""
        support = length if self.rock else length + 2
        dist = min([z - 12, support - z] + [p - z if z < p else z - p - 1 if z > p + 1 else 0 for p in piers])
        for x in range(-4, 5):
            ax = abs(x)
            if ax == 4:
                self.set(x, DECK - 1, z, _slab(BS))
                continue
            self.set(x, DECK - 1, z, M + "nether_bricks")
            self.set(x, DECK, z, BS + "s" if ax == 3 else M + "chiseled_nether_bricks" if x == 0 and z % 4 == 0 else self.brick(x, DECK, z))
            for y in range(DECK + 1, DECK + 6):
                self.set(x, y, z, AIR)
            if ax == 3:
                self.wall(x, DECK + 1, z)
                if z % 6 == 0:
                    self.wall(x, DECK + 2, z)
                    self.lantern(x, DECK + 3, z, False)
            if dist in (1, 2):
                self.set(x, DECK - 2, z, M + "nether_bricks")
                self.set(x, DECK - 3, z, M + "nether_bricks" if dist == 1 else _slab(M + "nether_brick"))
            elif dist == 3:
                self.set(x, DECK - 2, z, _slab(M + "nether_brick"))

    def crag(self, z0):
        """Die Klippe, in der die Stube steckt: Sie steigt mit Absätzen aus der Lava, zur Brücke hin steil, obenauf stehen Bündel von Basaltsäulen."""
        z1, tops = z0 + 17, {}
        for x in range(-13, 14):
            for z in range(z0, z1 + 8):
                d = math.hypot(max(0, abs(x) - 6), max(0, z - z1, z0 + 3 - z if abs(x) > 3 else 0))
                wobble = 4.5 * (self.noise(x // 4, 5, z // 4) - 0.5) + 1.8 * (self.noise(x // 2, 6, z // 2) - 0.5)
                top = DECK + 10.5 - 0.8 * d ** 1.9 + (wobble if d else abs(wobble) * 0.6)
                if z <= z0 + 1:
                    top = min(top, DECK + 8 + wobble / 2)
                if self.noise(x // 3, 300, z // 3) > 0.6 and d < 4:       # die Säulenbündel ragen heraus
                    top += 1 + int(3.5 * self.noise(x // 3, 310, z // 3))
                if top >= -1:
                    tops[x, z] = int(max(top, DECK + 9)) if abs(x) <= 6 and z0 + 5 <= z <= z1 else int(top)
        for (x, z), top in tops.items():
            for y in range(-DEPTH, top + 1):
                self.set(x, y, z, self.cliff(x, y, z))

    def portal(self, z):
        """Wo die Brücke auf Fels trifft: ein Tor mit Rahmen, Schlussstein und zwei Feuerschalen."""
        for x in range(-3, 4):
            for y in range(DECK - 1, DECK + 7):
                ax, inside = abs(x), abs(x) <= 2 and DECK + 1 <= y <= DECK + 4
                if inside and ax == 2 and y == DECK + 4:
                    self.set(x, y, z, stairs(BS + "_stairs", "west" if x < 0 else "east", "top", "straight"))
                elif inside:
                    self.set(x, y, z, AIR)
                else:
                    self.set(x, y, z, BS + "s" if y == DECK else self.black(x, y, z))
        self.set(0, DECK + 6, z, M + "chiseled_polished_blackstone")
        for x in (-4, 4):
            self.set(x, DECK, z - 1, BS + "s")
            self.brazier(x, DECK + 1, z - 1)

    def tunnel(self, z0, z1):
        """Ein gemauerter Stollen ins Gestein."""
        for z in range(z0, z1 + 1):
            for x in range(-3, 4):
                ax = abs(x)
                for y in range(DECK - 1, DECK + 6):
                    if y == DECK and ax <= 2:
                        self.set(x, y, z, M + "polished_blackstone")
                    elif ax == 3 or y in (DECK - 1, DECK, DECK + 5):
                        self.set(x, y, z, self.brick(x, y, z))
                    elif ax == 2 and y == DECK + 4:
                        self.set(x, y, z, stairs(M + "nether_brick_stairs", "west" if x < 0 else "east", "top", "straight"))
                    else:
                        self.set(x, y, z, AIR)
        self.lantern(0, DECK + 4, (z0 + z1) // 2, True)

    def chamber(self, c0):
        """Die Stube im Fels: ein gewölbter Raum mit vier Basaltsäulen; was darin ist, hängt von der Brücke ab."""
        c1 = c0 + 12
        for x in range(-6, 7):
            for z in range(c0, c1 + 1):
                for y in range(DECK - 1, DECK + 8):
                    if abs(x) == 6 or z in (c0, c1) or y in (DECK - 1, DECK + 7):
                        self.set(x, y, z, self.black(x, y, z) if y in (DECK - 1, DECK + 7) else self.brick(x, y, z))
                    elif y == DECK:
                        self.set(x, y, z, BS + "s" if (x + z) % 4 == 0 and abs(x) <= 3 else M + "polished_blackstone")
                    elif y == DECK + 6 and (abs(x) == 5 or z in (c0 + 1, c1 - 1)):
                        self.set(x, y, z, _slab(M + "nether_brick"))
                    else:
                        self.set(x, y, z, AIR)
        for x in range(-2, 3):
            for y in range(DECK + 1, DECK + 5):
                if abs(x) < 2 or y < DECK + 4:
                    self.set(x, y, c0, AIR)
        if self.kind != JAIL:
            for px in (-4, 4):
                for pz in (c0 + 3, c0 + 9):
                    for y in range(DECK + 1, DECK + 6):
                        self.set(px, y, pz, M + "polished_basalt[axis=y]")
                    self.set(px, DECK + 6, pz, M + "chiseled_polished_blackstone")
        # über den Ecken brennt es matt hinter Gittern: Licht, das aus dem Fels kommt
        for x in (-6, 6):
            for z in (c0 + 4, c0 + 8):
                self.set(x, DECK + 3, z, M + "iron_bars[east=false,north=true,south=true,waterlogged=false,west=false]")
                self.set(x + (1 if x > 0 else -1), DECK + 3, z, M + "magma_block")
        (self.glow, self.store, self.guard, self.jail)[self.kind](c0, c1)

    def glow(self, c0, c1):
        """Glutkammer: der dritte gebundene Glutgeist, umgeben von Feuerschalen."""
        for dx in (-1, 0, 1):
            for dz in (-1, 0, 1):
                self.set(dx, DECK, c0 + 6 + dz, M + ("gilded_blackstone" if dx or dz else "magma_block"))
        self.spawner(0, DECK + 1, c0 + 6)
        self.brazier(-3, DECK + 1, c0 + 6)
        self.brazier(3, DECK + 1, c0 + 6)
        self.chest(5, DECK + 1, c1 - 1, "west")
        self.hang(0, DECK + 6, c0 + 2, 1)
        self.hang(0, DECK + 6, c1 - 2, 1)

    def store(self, c0, c1):
        """Vorratskammer: Fässer an den Wänden, zwei Truhen, ein Leuchtpilz an der Kette."""
        for x in (-5, 5):
            for z in range(c0 + 1, c1):
                if z in (c0 + 3, c0 + 9):
                    continue
                if z == c0 + 6:
                    self.chest(x, DECK + 1, z, "east" if x < 0 else "west")
                    continue
                self.set(x, DECK + 1, z, M + "barrel[facing=up,open=false]")
                if self.noise(x, DECK + 2, z) < 0.5:
                    self.set(x, DECK + 2, z, f"{M}barrel[facing={'east' if x < 0 else 'west'},open=false]")
        for z in (c0 + 3, c0 + 9):
            self.set(0, DECK + 6, z, M + "iron_chain[axis=y,waterlogged=false]")
            self.set(0, DECK + 5, z, M + "shroomlight")

    def guard(self, c0, c1):
        """Wachstube: ein Feuer mit Bänken, ein Schleifstein, eine Truhe – und zwei Wachen."""
        self.set(0, DECK + 1, c0 + 6, M + "soul_campfire[facing=north,lit=true,signal_fire=false,waterlogged=false]")
        for x, z, facing in ((0, c0 + 4, "north"), (0, c0 + 8, "south"), (-2, c0 + 6, "west"), (2, c0 + 6, "east")):
            self.set(x, DECK + 1, z, stairs(BS + "_stairs", facing, "bottom", "straight"))
        self.set(4, DECK + 1, c0 + 1, M + "grindstone[face=floor,facing=west]")
        self.chest(-5, DECK + 1, c1 - 1, "east")
        self.hang(0, DECK + 6, c0 + 2, 1)
        self.hang(0, DECK + 6, c1 - 2, 1)
        self.guards += [(3.5, DECK + 1, c0 + 7.5, 200), (-2.5, DECK + 1, c0 + 5.5, 20)]

    def jail(self, c0, c1):
        """Kerker: drei Zellen hinter Gittern (eine Tür ist aufgebrochen), Gebeine und Ketten, die Truhe des Wärters."""
        for z in range(c0 + 1, c1):
            for y in range(DECK + 1, DECK + 4):
                self.set(2, y, z, M + "iron_bars[east=false,north=true,south=true,waterlogged=false,west=false]")
        for z in (c0 + 4, c0 + 8):
            for x in range(3, 6):
                for y in range(DECK + 1, DECK + 6):
                    self.set(x, y, z, self.brick(x, y, z))
        for y in (DECK + 1, DECK + 2):
            self.set(2, y, c0 + 6, AIR)
        for z in (c0 + 2, c0 + 6, c0 + 10):
            self.set(4, DECK + 1, z, M + "bone_block[axis=z]")
            for y in range(DECK + 3, DECK + 6):
                self.set(5, y, z, M + "iron_chain[axis=y,waterlogged=false]")
        self.set(4, DECK + 2, c0 + 10, M + "skeleton_skull[powered=false,rotation=4]")
        self.nbt[4, DECK + 2, c0 + 10] = {"id": M + "skull"}
        self.chest(-5, DECK + 1, c0 + 2, "east")
        self.wall(-5, DECK + 1, c0 + 4)
        self.lantern(-5, DECK + 2, c0 + 4, False)
        self.hang(-2, DECK + 6, c0 + 8, 1)
        self.hang(-2, DECK + 6, c0 + 3, 1)

    def watchtower(self, c):
        """Der Wachturm über der Lava: eine achteckige Plattform auf einem Pfeiler, mit Zinnen und einem Feuer."""
        for x in range(-6, 7):
            for z in range(c - 6, c + 7):
                mm = _eight(x, z - c)
                if mm > 5:
                    continue
                if mm <= 4:
                    self.down(x, DECK - 2, z, mm > 3)
                else:
                    self.set(x, DECK - 2, z, _slab(BS))
                self.set(x, DECK - 1, z, M + "nether_bricks")
                self.set(x, DECK, z, M + "chiseled_polished_blackstone" if mm <= 1.5 else BS + "s")
                for y in range(DECK + 1, DECK + 6):
                    self.set(x, y, z, AIR)
                if mm > 4 and not (z - c <= -4 and abs(x) <= 2):
                    self.set(x, DECK + 1, z, M + "nether_bricks")
                    if (x + z - c) % 2 == 0:
                        self.set(x, DECK + 2, z, M + "nether_bricks")
        for x, z in ((3, 3), (-3, 3), (3, -3), (-3, -3)):
            if self.at(x, DECK + 1, c + z) == M + "nether_bricks":
                self.lantern(x, DECK + 2, c + z, False)
        if self.kind == GLOW:
            self.set(0, DECK, c, M + "magma_block")
            self.spawner(0, DECK + 1, c)
        else:
            self.brazier(0, DECK + 1, c)
        if self.kind in (STORE, JAIL):
            self.chest(3, DECK + 1, c + 1, "west")


#: Je Spielart: welche der Stuben (Glutkammer, Vorrat, Wachstube, Kerker) im Fels liegen; die übrigen sind Wachtürme
ROOMS = ((GLOW, GUARD), (STORE, JAIL))


def _facade(work: Work) -> None:
    """Der Turm war ringsum dunkel und glatt: Hinter den Gittern der Fenster glüht es jetzt, und zwischen den Geschossen hängen die Fahnen des Aschenkönigs."""
    flame = {"id": M + "banner", "patterns": [{"pattern": "minecraft:gradient_up", "color": "orange"}, {"pattern": "minecraft:triangles_bottom", "color": "red"}, {"pattern": "minecraft:border", "color": "black"}]}
    for quarter in range(4):
        def at(a, d):
            x, z = a, d
            for _ in range(quarter):
                x, z = -z, x
            return x, z
        side = ("south", "west", "north", "east")[quarter]
        for a in (-3, 3):
            for low in (21, 39):
                x, z = at(a, 12)
                if work.name(x, low, z) == "iron_bars":
                    x, z = at(a, 11)
                    if work.free(x, low, z):
                        work.put(x, low, z, M + "shroomlight")
        for a in (-4, 0, 4):
            x, z = at(a, 13)
            bx, bz = at(a, 12)
            if work.free(x, 34, z) and work.free(x, 33, z) and work.full(bx, 34, bz) and work.put(x, 34, z, f"{M}black_wall_banner[facing={side}]"):
                work.data(x, 34, z, dict(flame))


@rule(r"site/ash_forge/\d+")
def forge(sample):
    variant = int(sample.name.rsplit("/", 1)[1])
    sample.parts = sample.parts[:1]                     # ohne den Stummel des Exports
    data = sample.data
    data["block_entities"] = [e for e in data["block_entities"] if e.get("part", 0) == 0]
    spawner = next(e["nbt"] for e in data["block_entities"] if e["nbt"].get("id") == M + "mob_spawner")
    guard = next(e for e in data["entities"] if e["id"] == K + "wither_skeleton")
    work, towers = Work(sample, grow=34), []
    for kind in range(4):
        rock = kind in ROOMS[variant % len(ROOMS)]
        Wing(10 * variant + kind + 1, kind, rock).lay(work, kind, spawner, guard)
        if not rock:
            x, z = 0, TO_TOWER + 6
            for _ in range(kind):
                x, z = -z, x
            towers.append([x, z])
    _facade(work)
    sample = work.done()
    # build.js schmilzt auch um die Wachtürme eine Höhle ins Gestein; offene Lava braucht nur die Mitte (spot.js)
    sample.info |= {"towers": towers, "core": 24}
    return sample


# ---------------------------------------------------------------------------------------------------------------- das Flammenheiligtum
#: Im Muster: Höhe des Bodens, auf dem man steht, und die Oberfläche des Lavasees
WALK, LAKE = 8, 3
RADIUS, LANDING, CLIFF = 14, 24, 26


class Pier(Frame):
    """Ein Steg des Flammenheiligtums."""

    def __init__(self, seed: int, cliff: bool):
        super().__init__(seed)
        if cliff:
            self.crag()
        self.walkway(CLIFF if cliff else LANDING)
        if cliff:
            self.gallery()
        else:
            self.landing()

    def walkway(self, last):
        """Drei Blöcke breit, mit Brüstung und Laternen, alle acht Blöcke ein Pfeiler bis in die Lava."""
        for z in range(RADIUS - 1, last + 1):
            for x in range(-2, 3):
                self.set(x, WALK - 1, z, M + "chiseled_polished_blackstone" if x == 0 and z % 4 == 0 else BS + "s")
                self.set(x, WALK - 2, z, M + "polished_blackstone")
                for y in range(WALK, WALK + 4):
                    if abs(x) <= 1 or y > WALK:
                        self.set(x, y, z, AIR)
                if z > RADIUS and abs(x) == 2:
                    self.set(x, WALK, z, M + "polished_blackstone_wall[east=none,north=low,south=low,up=true,waterlogged=false,west=none]")
                    if z % 6 == 3:
                        self.set(x, WALK + 1, z, M + "lantern[hanging=false,waterlogged=false]")
            if z % 8 == 4:
                for x in range(-1, 2):
                    for y in range(-DEPTH, WALK - 2):
                        self.set(x, y, z, M + "basalt[axis=y]")

    def landing(self):
        """Die Anlegestelle: eine Plattform mit Feuerschale, zu beiden Seiten Stufen hinab zu einem Floß aus Stein auf der Lava."""
        c = LANDING + 3
        for z in range(LANDING + 1, LANDING + 6):
            for x in range(-2, 3):
                self.set(x, WALK - 1, z, BS + "s")
                self.set(x, WALK - 2, z, M + "polished_blackstone")
                for y in range(WALK, WALK + 4):
                    self.set(x, y, z, AIR)
                if (abs(x) == 2 and abs(z - c) > 1) or z == LANDING + 5:
                    self.set(x, WALK, z, M + "polished_blackstone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
        for x in (-2, 2):
            for z in (LANDING + 1, LANDING + 5):
                self.set(x, WALK + 1, z, M + "lantern[hanging=false,waterlogged=false]")
        for x in range(-1, 2):
            for y in range(-DEPTH, WALK - 2):
                self.set(x, y, c, M + "basalt[axis=y]")
        self.set(0, WALK, LANDING + 4, M + "netherrack")
        self.set(0, WALK + 1, LANDING + 4, M + "fire[age=0,east=false,north=false,south=false,up=false,west=false]")
        for side in (-1, 1):
            for k in range(WALK - LAKE - 1):                    # Stufe für Stufe hinab
                x, y = side * (3 + k), WALK - 1 - k
                for z in range(c - 1, c + 2):
                    self.set(x, y, z, stairs(BS + "_stairs", "east" if side < 0 else "west", "bottom", "straight"))
                    for u in range(y + 1, y + 4):
                        self.set(x, u, z, AIR)
                    for d in range(LAKE - 1, y):
                        self.set(x, d, z, M + "polished_blackstone")
            foot = 3 + WALK - LAKE - 1
            for x in range(foot, foot + 4):
                for z in range(c - 2, c + 3):
                    self.set(side * x, LAKE, z, BS + "s" if x == foot + 3 or abs(z - c) == 2 else M + "polished_blackstone")
                    self.set(side * x, LAKE - 1, z, M + "blackstone")
                    if x == foot + 3 and abs(z - c) == 2:
                        self.set(side * x, LAKE + 1, z, M + "polished_blackstone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
                        self.set(side * x, LAKE + 2, z, M + "lantern[hanging=false,waterlogged=false]")

    def crag(self):
        """Der Fels mit dem Stollen, dahinter ein flaches Ufer."""
        tops = {}
        for x in range(-12, 13):
            for z in range(CLIFF, CLIFF + 20):
                d = math.hypot(max(0, abs(x) - 3), max(0, CLIFF + 2 - z if abs(x) > 2 else 0, z - CLIFF - 6))
                wobble = 4 * (self.noise(x // 4, 5, z // 4) - 0.5) + 1.8 * (self.noise(x // 2, 6, z // 2) - 0.5)
                top = WALK + 7 - 0.55 * d ** 1.8 + wobble
                if self.noise(x // 3, 300, z // 3) > 0.6 and d < 5:
                    top += 1 + int(3 * self.noise(x // 3, 310, z // 3))
                shore = math.hypot(x, 1.2 * (z - CLIFF - 13)) + 2.4 * (self.noise(x // 2, 12, z // 2) - 0.5)
                if shore < 6.5:
                    top = max(top, LAKE)
                if top >= LAKE - 1:
                    tops[x, z] = int(max(top, WALK + 4)) if abs(x) <= 2 and z <= CLIFF + 6 else int(top)
        for (x, z), top in tops.items():
            for y in range(-DEPTH, top + 1):
                self.set(x, y, z, self.cliff(x, y - LAKE, z))

    def gallery(self):
        """Der Torbogen am Fels, der Stollen dahinter und die Stufen hinab ans Ufer."""
        z0, z1 = CLIFF, CLIFF + 6
        for y in range(WALK, WALK + 4):
            for x in (-2, 2):
                self.set(x, y, z0, M + "chiseled_polished_blackstone" if y == WALK + 3 else BS + "s")
        for x in (-1, 0, 1):
            self.set(x, WALK + 3, z0, M + "gilded_blackstone" if x == 0 else stairs(BS + "_stairs", "west" if x < 0 else "east", "top", "straight"))
        for z in range(z0 + 1, z1 + 1):
            for x in range(-1, 2):
                self.set(x, WALK - 1, z, BS + "s")
                for y in range(WALK, WALK + 3):
                    self.set(x, y, z, AIR)
            if (z - z0) % 4 == 3:
                self.set(0, WALK + 3, z, BS + "s")
                self.set(0, WALK + 2, z, M + "lantern[hanging=true,waterlogged=false]")
        for k in range(WALK - LAKE - 1):
            z, y = z1 + 1 + k, WALK - 1 - k
            for x in range(-1, 2):
                self.set(x, y, z, stairs(BS + "_stairs", "north", "bottom", "straight"))
                for u in range(y + 1, WALK + 3):
                    self.set(x, u, z, AIR)
                for d in range(LAKE, y):
                    self.set(x, d, z, M + "polished_blackstone")
        # vor der letzten Stufe bleibt das Ufer frei; eine Laterne weist den Pilgern den Weg
        foot = z1 + WALK - LAKE
        for z in range(foot, foot + 3):
            for x in range(-1, 2):
                for u in range(LAKE + 1, WALK + 1):
                    self.set(x, u, z, AIR)
        for x in (-2, 2):
            self.set(x, LAKE, foot, BS + "s")
            self.set(x, LAKE + 1, foot, M + "polished_blackstone_wall[east=none,north=none,south=none,up=true,waterlogged=false,west=none]")
            self.set(x, LAKE + 2, foot, M + "lantern[hanging=false,waterlogged=false]")
            for u in range(LAKE + 3, LAKE + 6):
                if self.at(x, u, foot):
                    self.set(x, u, foot, AIR)


@rule(r"site/flame_sanctuary/\d+")
def sanctuary(sample):
    variant = int(sample.name.rsplit("/", 1)[1])
    sample.parts = sample.parts[:1]
    sample.data["block_entities"] = [e for e in sample.data["block_entities"] if e.get("part", 0) == 0]
    work = Work(sample, grow=26)
    for side in (1, 3):                                 # die Brüstung öffnet sich auch zu den Seiten
        for x in (-RADIUS, -RADIUS + 1, RADIUS - 1, RADIUS):
            for z in (-1, 0, 1):
                if work.name(x, WALK, z).endswith("_wall"):
                    work.put(x, WALK, z, AIR, True)
        Pier(10 * variant + side, True).lay(work, side, {}, {})
    Pier(10 * variant, False).lay(work, 0, {}, {})
    sample = work.done()
    # Der Lavasee des Musters liegt vier Blöcke über seinem Boden (FlameSanctum.LIFT): So viel tiefer setzt spot.js es ins Lavameer.
    sample.info |= {"lift": LAKE + 1, "core": 24}
    return sample
