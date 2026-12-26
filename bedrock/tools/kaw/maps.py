"""Karten mit einem Ziel (Schatzkarten, Sagenkarte, Seekarte, die Karten der Händler). In Java zeichnet das Spiel sie aus dem Gelände am Ziel; das
kann Bedrock für Orte, die noch niemand gesehen hat, nicht. Hier sind sie ein Blatt Pergament mit einer kleinen Zeichnung, das man offen in der Hand
hält; wohin es führt, weiß das Script (`scripts/finds/maps.js`).

Jede Karte ist ein eigener Gegenstand, damit sie heißt und aussieht wie in Java. Gemalt wird alles hier: das Pergament stammt aus der Rätselkarte der
Mod, Küste, Wald, Berge und das Zeichen am Ziel sind Bildpunkte."""
import numpy as np
from PIL import Image

from . import attach, swing
from .common import MOD

#: Name -> (Text des Namens aus Java oder (deutsch, englisch), Beschreibung aus Java oder (deutsch, englisch), Zeichen am Ziel, Landschaft, Farbe des Siegels)
KINDS = {
    "map_dig_site": (f"item.{MOD}.map.dig_site", f"lore.{MOD}.map.dig_site", "cross", "meadow", (176, 52, 40)),
    "map_dungeon": (f"item.{MOD}.map.dungeon", f"lore.{MOD}.map.dungeon", "gate", "hills", (112, 62, 150)),
    "map_village": (f"item.{MOD}.map.village", None, "houses", "meadow", (70, 118, 58)),
    "map_mage_tower": (f"item.{MOD}.map.mage_tower", None, "tower", "forest", (54, 92, 160)),
    "map_nest": (f"item.{MOD}.map.nest", None, "dragon", "peaks", (190, 84, 30)),
    "map_realm": (f"item.{MOD}.map.realm", None, "castle", "hills", (184, 142, 44)),
    "map_seal_circle": (f"item.{MOD}.map.seal_circle", None, "circle", "forest", (60, 132, 132)),
    "map_rumor": (("Karte eines Reisenden", "A Traveller's Map"), None, "cross", "forest", (120, 84, 48)),
    "map_expedition": (("Karte der Expedition", "Expedition Map"), None, "tent", "hills", (58, 116, 66)),
    "legend_map": (("Sagenkarte", "Legend Map"), None, "stone", "night", (86, 70, 140)),
    "pirate_treasure_map": (f"item.{MOD}.pirate_treasure_map", None, "island", "sea", (34, 30, 30)),
    "tide_chart": (f"item.{MOD}.tide_chart", None, "shrine", "sea", (44, 104, 142)),
    # Schatzkarten aus Köhlereien und Muschelfeldern: In Java sind es die von Minecraft, nur führen sie zu unseren Bauwerken (datagen/ModStructureTagsProvider)
    "map_charcoal_camp": (("Karte zu einer Köhlerei", "Map to a Charcoal Burners' Camp"), None, "kiln", "forest", (62, 54, 48)),
    "map_trial_arena": (("Karte zu einer Arena der Prüfungen", "Map to an Arena of Trials"), None, "arena", "hills", (176, 92, 44)),
    "map_serpent_temple": (("Karte zu einem Schlangentempel", "Map to a Serpent Temple"), None, "serpent", "forest", (66, 126, 60)),
    "map_robber_castle": (("Karte zu einer Raubritterburg", "Map to a Robber Baron's Castle"), None, "robbers", "forest", (140, 30, 26)),
    "map_aqueduct": (("Karte zu einem Wasserstollen", "Map to an Aqueduct of the Ancients"), None, "arches", "hills", (58, 108, 156)),
    "map_silent_cathedral": (("Karte zu einer Stillen Kathedrale", "Map to a Silent Cathedral"), None, "cathedral", "night", (70, 48, 104)),
    "map_caravanserai": (("Karte zu einer Karawanserei", "Map to a Caravanserai"), None, "caravans", "meadow", (198, 138, 58)),
    "map_clam_field": (("Karte zu einem Muschelfeld", "Map to a Clam Field"), None, "clam", "sea", (150, 112, 160)),
    "map_treasure": (("Schatzkarte", "Treasure Map"), None, "cross", "sea", (178, 34, 28)),
}
SIZE = 64
INK, FADED, RED = (92, 60, 32), (146, 108, 66), (178, 34, 28)
WASH = {"sea": (118, 146, 146), "wood": (126, 138, 78), "rock": (160, 132, 96), "snow": (232, 224, 204), "dusk": (112, 104, 132)}
#: Zeichen am Ziel: # Tinte, R rot, r dunkelrot, B blau, G Gold, g grün, w hell, p violett, o orange
SIGNS = {
    "cross": ["RR.....RR", "RRR...RRR", ".RRR.RRR.", "..RRRRR..", "...RRR...", "..RRRRR..", ".RRR.RRR.", "RRR...RRR", "RR.....RR"],
    "gate": ["...###...", "..#ppp#..", ".#ppppp#.", "#ppwwwpp#", "#ppwpwpp#", "#pppwppp#", "#ppppppp#", "#ppppppp#", "###ppp###"],
    "houses": ["...#.........", "..#R#....#...", ".#RRR#..#R#..", "#RRRRR##RRR#.", ".#www##RRRRR#", ".#w#w#.#www#.", ".#w#w#.#w#w#.", ".#####.#####."],
    "tower": ["....#....", "...#B#...", "...#B#...", "..#BBB#..", ".#BBBBB#.", "..#www#..", "..#wGw#..", "..#www#..", "..#w#w#..", "..#www#..", ".#######."],
    "dragon": ["#.........#..", "##.......##..", "#o#.###.#o#..", "#oo#ooo#oo#..", "#ooooooooo#..", ".#o#ooo#o#...", "..#.ooo.#.#..", "....#oo#.#o#.", ".....#oooo#..", "......####..."],
    "castle": ["G...G...G", "GG..GG..G", "#.#.#.#.#", "#########", "#w#www#w#", "#w#w#w#w#", "#www#www#", "#ww###ww#", "#########"],
    "circle": ["...#R#...", ".#.....#.", "#..###..#", "B.#GGG#.g", "..#GwG#..", "p.#GGG#.o", "#..###..#", ".#.....#.", "...#B#..."],
    "tent": [".....#.....", "....#w#....", "...#wgw#...", "..#wgggw#..", ".#wg.#.gw#.", "#wg.###.gw#", "###########"],
    "stone": ["w.w...###", ".G...#ww#", "w.w.#wpw#", "....#pwp#", "....#wpw#", "....#www#", "....#www#", "..#######"],
    "island": ["..gg.gg..", ".gg#g#gg.", "..g.#..g.", "....#....", "R.R.#....", ".R.##....", "R.RGGGG..", ".GGGGGGG."],
    "shrine": ["....B....", "..#.B.#..", "..B.B.B..", "..BBBBB..", "....B....", ".#######.", "..#w#w#..", "..#w#w#..", ".#######."],
    "kiln": ["....#....", ".....#...", "....#....", "...###...", "..#####..", ".##o#o##.", ".#######.", "##o###o##", "#########"],
    "arena": ["#.#.#.#.#", "#########", "#w#w#w#w#", "#w#w#w#w#", "#########", ".#wwwww#.", ".#wwRww#.", ".#wwwww#.", "..#####.."],
    "serpent": ["...ggg...", "..gR.gg..", "..gg.....", "...gggg..", "......gg.", "..#####g.", ".##www##.", ".#ww#ww#.", "###w#w###"],
    "robbers": ["R...R...R", "RR..RR..R", "#.#.#.#.#", "#########", "#w#####w#", "#w#rrr#w#", "###rrr###", "###rrr###", "#########"],
    "arches": ["BBBBBBBBBBB", "###########", "##..###..##", "#....#....#", "#....#....#", "#....#....#", "#....#....#"],
    "cathedral": ["..#...#..", ".###.###.", ".#w#.#w#.", ".#w###w#.", ".#w#p#w#.", ".#wpppw#.", ".#wpppw#.", ".#w###w#.", ".##www##."],
    "caravans": ["....G....", "...###...", "..#www#..", "#.#####.#", "###www###", "#w#w#w#w#", "#ww###ww#", "#ww###ww#", "#########"],
    "clam": ["..#####..", ".#w#w#w#.", "#w#w#w#w#", "#w#w#w#w#", "#ww#w#ww#", ".#w#w#w#.", "..#####..", "...BBB..."],
}
COLORS = {"#": INK, "R": RED, "r": (120, 24, 22), "B": (52, 96, 160), "G": (204, 156, 52), "g": (74, 122, 58), "w": (240, 228, 196), "p": (110, 66, 150), "o": (206, 104, 38)}
#: Wo das Ziel liegt und woher der Weg kommt (Bildpunkte)
GOAL, START = (42, 23), (12, 50)


def sheet(ctx) -> Image.Image:
    """Das leere Pergament, 64 × 64: das Blatt der Rätselkarte ohne Windrose und Siegel."""
    page = Image.open(ctx.source(f"assets/{MOD}/textures/gui/riddle_map.png")).convert("RGBA").crop((1, 0, 240, 212))
    for box, source in (((18, 18, 64, 64), (70, 18)), ((190, 8, 230, 56), (140, 8))):          # eine leere Stelle darüberkopieren
        page.paste(page.crop((*source, source[0] + box[2] - box[0], source[1] + box[3] - box[1])), box[:2])
    a = np.asarray(page.resize((62, 56), Image.BOX)).astype(float)
    out = np.zeros((SIZE, SIZE, 4))
    out[4:60, 1:63] = a
    out[..., 3] = np.where(out[..., 3] > 110, 255, 0)
    out[out[..., 3] == 0] = 0
    return Image.fromarray(out.round().astype(np.uint8), "RGBA")


def noise(seed: int, step: int) -> np.ndarray:
    """Weiche Zufallsfläche zwischen 0 und 1."""
    grid = np.random.default_rng(seed).random((SIZE // step + 3, SIZE // step + 3))
    at = np.arange(SIZE) / step
    i, f = at.astype(int), at % 1
    f = f * f * (3 - 2 * f)
    rows = grid[i][:, i] * (1 - f) + grid[i][:, i + 1] * f
    below = grid[i + 1][:, i] * (1 - f) + grid[i + 1][:, i + 1] * f
    return rows * (1 - f[:, None]) + below * f[:, None]


class Drawing:
    def __init__(self, page: Image.Image, seed: int):
        self.a = np.asarray(page).astype(float).copy()
        self.inside = np.zeros((SIZE, SIZE), bool)
        self.inside[7:57, 5:59] = True
        self.inside &= self.a[..., 3] > 0
        self.taken = np.zeros((SIZE, SIZE), bool)
        self.random = np.random.default_rng(seed)
        self.seed = seed

    def wash(self, where, color, strength=0.45) -> None:
        where = where & self.inside
        self.a[where, :3] = self.a[where, :3] * (1 - strength) + np.array(color) * strength

    def dot(self, x, y, color, strength=1.0) -> None:
        if 0 <= x < SIZE and 0 <= y < SIZE and self.inside[y, x]:
            self.a[y, x, :3] = self.a[y, x, :3] * (1 - strength) + np.array(color) * strength

    def keep_free(self, x0, y0, x1, y1) -> None:
        self.taken[max(0, y0):y1, max(0, x0):x1] = True

    def land(self, scene: str) -> None:
        """Küste, Wald, Berge – je nach Gegend."""
        big, small = noise(self.seed, 16), noise(self.seed + 1, 6)
        height = big * 0.75 + small * 0.25
        yy, xx = np.mgrid[0:SIZE, 0:SIZE]
        if scene == "sea":
            far = np.hypot(xx - GOAL[0], (yy - GOAL[1]) * 1.1)
            sea = (height * 16 + far > 21) & ~((xx < 15 + small * 7) & (yy > 40 - small * 6))
        else:
            sea = height + (xx - 10) * 0.004 < 0.31
            sea &= np.hypot(xx - GOAL[0], yy - GOAL[1]) > 12
            sea &= np.hypot(xx - START[0], yy - START[1]) > 6
        self.sea = sea
        if scene == "night":
            self.wash(np.ones_like(sea), WASH["dusk"], 0.26)
        self.wash(sea, WASH["sea"], 0.62)
        # Uferlinie mit Tinte, davor zwei feine Wasserlinien
        edge = sea & ~(np.roll(sea, 1, 0) & np.roll(sea, -1, 0) & np.roll(sea, 1, 1) & np.roll(sea, -1, 1))
        for y, x in np.argwhere(edge & self.inside):
            self.dot(x, y, INK, 0.75)
        wood = ~sea & (noise(self.seed + 2, 9) > {"forest": 0.42, "night": 0.5, "meadow": 0.66, "hills": 0.62}.get(scene, 2))
        self.wash(wood, WASH["wood"], 0.4)
        rock = ~sea & (noise(self.seed + 3, 10) > {"peaks": 0.42, "hills": 0.6}.get(scene, 2)) & ~wood
        self.wash(rock, WASH["rock"], 0.35)
        self.stamp(rock, ["..#..", ".#w#.", "#w.f#"], 6, 5)
        self.stamp(wood, [".#.", "#g#", "###"], 5, 4)
        self.stamp(sea, ["#.#", ".#."] if scene != "sea" else ["#..#", ".##."], 9, 7, 0.4)

    def stamp(self, where, rows, dx, dy, strength=0.8) -> None:
        """Kleine Zeichen im Raster, etwas verschoben, damit es nicht wie ein Muster aussieht."""
        for j, y in enumerate(range(9, 54, dy)):
            for x in range(8 + (j % 2) * dx // 2, 55, dx):
                x0, y0 = x + int(self.random.integers(-1, 2)), y + int(self.random.integers(0, 2))
                h, w = len(rows), len(rows[0])
                box = (slice(y0, y0 + h), slice(x0, x0 + w))
                if where[box].shape != (h, w) or not where[box].all() or self.taken[box].any() or not self.inside[box].all():
                    continue
                for a, row in enumerate(rows):
                    for b, c in enumerate(row):
                        if c != ".":
                            self.dot(x0 + b, y0 + a, {"f": FADED}.get(c, COLORS.get(c, INK)), strength)

    def route(self) -> None:
        """Der Weg: rote Striche in einem Bogen vom Rand zum Ziel."""
        a, b = np.array(START, float), np.array(GOAL, float)
        bend = (a + b) / 2 + np.array([-9, -6])
        last, drawn = None, 0
        for t in np.linspace(0, 0.84, 200):
            p = (1 - t) ** 2 * a + 2 * t * (1 - t) * bend + t * t * b
            at = (int(round(p[0])), int(round(p[1])))
            if at == last:
                continue
            last, drawn = at, drawn + 1
            if drawn % 5 < 3:
                self.dot(*at, RED, 0.9)
        for dx in range(3):
            for dy in range(3):
                self.dot(START[0] - 1 + dx, START[1] - 1 + dy, WASH["snow"] if dx == dy == 1 else INK)

    def rose(self) -> None:
        """Ein Pfeil nach Norden unten rechts."""
        for j, row in enumerate(["...R...", "..RRR..", ".RRRRR.", "...#...", ".f.#.f.", "f..#..f", ".f.#.f.", "..fff.."]):
            for i, c in enumerate(row):
                if c != ".":
                    self.dot(50 + i, 46 + j, FADED if c == "f" else COLORS[c], 0.85)

    def sign(self, name: str) -> None:
        rows = SIGNS[name]
        x0, y0 = GOAL[0] - len(rows[0]) // 2, GOAL[1] - len(rows) // 2
        for j, row in enumerate(rows):
            for i, c in enumerate(row):
                if c != ".":
                    self.dot(x0 + i, y0 + j, COLORS[c])

    def seal(self, color) -> None:
        """Ein Tropfen Siegellack unten links am Rand."""
        for j, row in enumerate([".###.", "#o###", "##o##", "#####", ".###."]):
            for i, c in enumerate(row):
                if c != ".":
                    k = 1.35 if c == "o" else 1.0 if j < 3 else 0.78
                    self.dot(48 + i, 8 + j, tuple(min(255, v * k) for v in color))

    def image(self) -> Image.Image:
        return Image.fromarray(self.a.clip(0, 255).round().astype(np.uint8), "RGBA")


def picture(page: Image.Image, name: str) -> Image.Image:
    _, _, sign, scene, wax = KINDS[name]
    d = Drawing(page, 11 + 7 * list(KINDS).index(name))
    w, h = len(SIGNS[sign][0]), len(SIGNS[sign])
    d.keep_free(GOAL[0] - w // 2 - 3, GOAL[1] - h // 2 - 3, GOAL[0] + w // 2 + 4, GOAL[1] + h // 2 + 4)
    d.keep_free(47, 44, 60, 56)
    d.keep_free(46, 6, 55, 15)
    d.land(scene)
    d.route()
    d.rose()
    d.sign(sign)
    d.seal(wax)
    return d.image()


#: Das kleine Bild im Inventar: ein offenes Blatt mit eingerolltem Rand (selbst gezeichnet)
ICON = """
................
..##########....
.#hhhhhhhhhh#...
.#bbbbbbbbbbb#..
..#ppppppppppp#.
..#ppppppppppp#.
..#ppppppppppp#.
..#ppppppppppp#.
..#ppppppppppp#.
..#ppppppppppp#.
..#ppppppppppp#.
..#ppppppppppp#.
.#hhhhhhhhhhh#..
.#bbbbbbbbbbbb#.
..############..
................"""
SMALL = {
    "cross": ["R...R", ".R.R.", "..R..", ".R.R.", "R...R"], "gate": [".###.", "#ppp#", "#pwp#", "#ppp#", "#ppp#"], "houses": ["..R..", ".RRR.", "RRRRR", ".w#w.", ".w#w."],
    "tower": ["..B..", ".BBB.", ".#w#.", ".#w#.", "#####"], "dragon": ["o...o", "oo.oo", "ooooo", ".ooo.", "..o.."], "castle": ["#.#.#", "#####", "#w#w#", "##G##", "##G##"],
    "circle": [".R.B.", "o...g", "..G..", "p...R", ".B.o."], "tent": ["..#..", ".#g#.", "#ggg#", "#g#g#", "#####"], "stone": [".##..", "#ww#.", "#pw#.", "#ww#G", "#####"],
    "island": [".gRg.", "g.#.g", "..#..", ".GGG.", "BGGGB"], "shrine": ["B.B.B", "BBBBB", "..B..", ".#B#.", "#####"],
    "kiln": ["..#..", "..#..", ".###.", "#o#o#", "#####"], "arena": ["#.#.#", "#####", "#w#w#", ".#R#.", ".###."], "serpent": [".ggg.", ".gR..", "..gg.", "#..g#", "#####"],
    "robbers": ["R...R", "#.#.#", "#####", "#rrr#", "#rrr#"], "arches": ["BBBBB", "#####", "#.#.#", "#.#.#", "#.#.#"], "cathedral": ["#...#", "#.#.#", "#ppp#", "#ppp#", "##w##"],
    "caravans": ["..G..", ".###.", "#www#", "#w#w#", "#w#w#"], "clam": [".###.", "#w#w#", "#w#w#", ".#w#.", "..#.."],
}


def icon(name: str) -> Image.Image:
    _, _, sign, scene, _ = KINDS[name]
    paper = {"#": (84, 54, 28, 255), "h": (246, 232, 192, 255), "b": (196, 160, 104, 255), "p": (228, 206, 156, 255), ".": (0, 0, 0, 0)}
    if scene == "sea":
        paper["p"] = (164, 186, 178, 255)
    elif scene == "night":
        paper["p"] = (176, 164, 178, 255)
    image = Image.new("RGBA", (16, 16))
    image.putdata([paper[c] for row in ICON.strip("\n").split("\n") for c in row])
    # ein paar Striche Weg, rechts davon das Zeichen
    for x, y in ((4, 10), (5, 9), (4, 7), (5, 6)) if sign != "cross" else ((4, 10), (5, 9)):
        image.putpixel((x, y), (*(RED if sign != "island" else INK), 255))
    for j, row in enumerate(SMALL[sign]):
        for i, c in enumerate(row):
            if c != ".":
                image.putpixel((7 + i, 5 + j), (*COLORS[c], 255))
    return image


# ------------------------------------------------------------------------------------------------ Gegenstände (für items.py) und Halten (für equipment.py)
def items(ctx) -> dict:
    """Name -> (Beschreibung wie im Export, Gegenstand, hinter dem er im Kreativ-Inventar steht)"""
    found = {}
    for name, (title, lore, *_) in KINDS.items():
        entry = {"class": ["kaw.finds.GoalMapItem"], "components": {"minecraft:max_stack_size": 1}, "tooltip": [{"translate": lore}] if lore else [], "picture": picture_path(ctx, name)}
        entry["names" if isinstance(title, tuple) else "name"] = title
        found[name] = (entry, "waystone_compass")
    return found


def picture_path(ctx, name: str) -> str:
    path = f"textures/kaw/item/{name}"
    (ctx.rp / path).parent.mkdir(parents=True, exist_ok=True)
    icon(name).save(ctx.rp / (path + ".png"), optimize=True)
    return path


def blade() -> list:
    """Das Blatt: drei Streifen, leicht gebogen wie Papier, das man in der Mitte hält. Die Zeichnung sieht, wer es hält (Süden); außen ist es leer."""
    cubes, third = [], SIZE / 3
    for i, angle in enumerate((-14, 0, 14)):
        x = -8 + i * 16 / 3
        cube = {"origin": attach.vec([x, 0, 0]), "size": attach.vec([16 / 3, 16, 0.12]), "uv": {
            # von Süden gesehen läuft x nach links, von Norden nach rechts
            "south": {"uv": attach.vec([SIZE - (i + 1) * third, 0]), "uv_size": attach.vec([third, SIZE])}, "north": {"uv": attach.vec([SIZE + i * third, 0]), "uv_size": attach.vec([third, SIZE])}}}
        if angle:
            cube["pivot"], cube["rotation"] = attach.vec([-8 / 3 if i == 0 else 8 / 3, 0, 0]), [0, angle, 0]
        cubes.append(cube)
    return cubes


#: Wie das Blatt vor dem Auge steht (Java-Maß: Blöcke, x rechts, y oben, z nach hinten) und wie in der Hand von außen
def view(side: str) -> np.ndarray:
    s = 1 if side == "right" else -1
    from .itemrender import move, turn
    return move(0.46 * s, -0.36, -0.86) @ turn("y", -16 * s) @ turn("x", -18)


def hold(ctx, equipment) -> None:
    """Attachables: alle Karten teilen Modell und Haltung."""
    geometry = f"geometry.kaw.item.goal_map"
    ctx.write("rp", "models/entity/item/goal_map.geo.json", {"format_version": "1.16.0", "minecraft:geometry": [attach.geometry(geometry, attach.in_hand(blade()), (SIZE * 2, SIZE))]})
    from .equipment import SPOTS
    animate, animations = [], {}
    for spot, (when, side) in SPOTS.items():
        s = 1 if side == "right" else -1
        lay = attach.first({"scale": [0.52] * 3}, side, extra=view(side)) if spot.startswith("first") else \
            attach.third({"translation": [0, 3, 3], "rotation": [38, 0, 0], "scale": [0.62] * 3}, side)
        animations[spot] = equipment.holds.add(attach.as_bone(lay), f"goal_map.{spot}")
        animate.append({spot: when})
    swing.strike({"animations": animations, "scripts": {"animate": animate}}, SPOTS, "goal_map", "map", equipment.holds.animations)
    page = sheet(ctx)
    for name in KINDS:
        path = f"textures/kaw/item3d/{name}"
        target = ctx.rp / (path + ".png")
        target.parent.mkdir(parents=True, exist_ok=True)
        both = Image.new("RGBA", (SIZE * 2, SIZE))
        both.paste(picture(page, name), (0, 0))
        both.paste(page, (SIZE, 0))
        both.quantize(96, dither=Image.Dither.NONE).save(target, optimize=True)
        ctx.write("rp", f"attachables/{name}.json", {"format_version": "1.26.50", "minecraft:attachable": {"description": {
            "identifier": f"{MOD}:{name}", "materials": {"default": "entity_alphatest", "enchanted": "entity_alphatest_glint"},
            "textures": {"default": path, "enchanted": "textures/misc/enchanted_item_glint"}, "geometry": {"default": geometry},
            "animations": animations, "scripts": {"animate": animate}, "render_controllers": ["controller.render.item_default"]}}})
        # dasselbe Bild quadratisch und allein, für das Fenster
        window = ctx.rp / f"textures/kaw/ui/{name}.png"
        window.parent.mkdir(parents=True, exist_ok=True)
        picture(page, name).quantize(64, dither=Image.Dither.NONE).save(window, optimize=True)
