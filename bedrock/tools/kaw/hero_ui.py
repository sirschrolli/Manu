"""Der Talentbaum als gezeichnetes Fenster (rp/ui/kaw_baum.json und seine Bilder).

Jeder der acht Wege ist ein eigener Baum: ein Stamm, der sich in zwei oder drei Äste teilt. Wo ein Knoten sitzt, steht hier fest; so braucht das Spiel
keine beweglichen Plätze, sondern nur, was JSON-UI sicher kann: Bilder und Knöpfe an festen Stellen. Was sich ändert (gelernt, lernbar, zu …), schickt das
Skript als Bild und Text der Formularknöpfe (hero/tree_view.js).

Gemalt wird alles selbst: Holz, Laub, Licht und Rahmen. Die Zeichen der Knoten sind Pfade auf Bilder von Minecraft oder dem Paket; sie liegen als eigene
Bilder darüber und werden nie mit eingemalt."""
import math
import random

from PIL import Image, ImageChops, ImageDraw, ImageFilter

from .hero_art import rgb, sprite

HOME = "textures/kaw/gui/baum"
#: Maße in Oberflächenpunkten: Fenster, Baumfläche darin, Spalte rechts
WINDOW = (400, 246)
TREE = (30, 4, 210, 238)
SIDE = (243, 50, 153, 192)
#: Die Mitte des Bildschirms auf der Baumfläche: Dort steht der Mauszeiger, wenn das Fenster aufgeht
MIDDLE = (WINDOW[0] / 2 - TREE[0], WINDOW[1] / 2 - TREE[1])
#: Bildpunkte je Oberflächenpunkt: große Flächen, Rahmen der Knoten
FLAT, FINE = 2, 4
#: So breit ist das Bild eines Knotenrahmens, wenn der Knoten selbst BODY breit ist (Platz für Schein, Krone und Zeichen)
BODY, FRAME = 14, 22
#: Feste Plätze im Formular (tree_view.js benutzt dieselben): 0 ist hier nicht zu sehen (nur als Liste), dann acht Wege, Stern, Neu verteilen, drei
#: Lernknöpfe, Kopfzeile, Legende, Zurück und die Knoten
FIRST_NODE = 17
STATES = ["x", "z", *(f"o{i}" for i in range(8)), *(f"f{i}" for i in range(8)), "v"]
GOLD, SILVER, NIGHT = (242, 193, 78), (206, 206, 226), (16, 13, 28)


#: Q bringt zurück
QUIT = {"$kuerzel": "button.menu_inventory_drop", "$ohne_kuerzel": False}


def shortcut(number: int) -> dict:
    """Die Zahlentasten 1 bis 9 drücken auch in unseren Fenstern: neun Knöpfe haben so ihr Kürzel (auf den Kacheln des Hauptmenüs steht es klein in der Ecke)."""
    return {"$kuerzel": f"button.slot{number}", "$ohne_kuerzel": False, "$ziffer": f"§7{number}"} if number <= 9 else {}


# ------------------------------------------------------------------------------------------------------------ Wo was sitzt
def shape(node: dict, ability: bool) -> str:
    tier = node.get("tier")
    return "wappen" if tier == 3 else "stein" if tier == 4 else "raute" if node.get("when") or ability else "rund"


def body(node: dict, trunk: bool) -> float:
    tier = node.get("tier")
    if tier in (3, 4):
        return 17 if tier == 3 else 15.5
    if node.get("when"):
        return 13
    if node.get("stat"):
        return 11
    return 15.5 if node["d"] == 1 and not trunk else 14


def layout(arm: str, branches: dict, nodes: dict) -> tuple[dict, list[str]]:
    """Mitte jedes Knotens eines Wegs auf der Baumfläche. Erst ein Leuchter (Stamm unten, Äste nach außen und hinauf), dann rücken alle auseinander,
    die sich zu nahe kämen."""
    wide, high = TREE[2:]
    limbs = sorted((b for b in branches if branches[b]["arm"] == arm and not branches[b].get("trunk")), key=lambda b: branches[b]["angle"])
    trunk = [n for n in nodes if nodes[n]["b"] == f"trunk_{arm}" and nodes[n].get("tier") != 5]
    deepest = max(nodes[n]["d"] for n in nodes if nodes[n]["b"] in limbs)
    low, top = high - 12, 23
    step = (low - top) / (len(trunk) - 1 + deepest)
    at = {n: [wide / 2 + nodes[n]["x"] * 15, low - (nodes[n]["d"] - 1) * step] for n in trunk}
    fork, three = low - (len(trunk) - 1) * step, len(limbs) == 3
    for i, limb in enumerate(limbs):
        side = i - (len(limbs) - 1) / 2
        out, gap = (67 * side, 15.0) if three else (100 * side, 19.0)
        for name, node in nodes.items():
            if node["b"] != limb:
                continue
            d, x = node["d"], node["x"]
            t = min(1.0, d / 3.2)
            lean = (3.5 * side if three else 5.5 * side) * max(0, d - 3)
            sink = abs(side) * (1 - t) * (9 if three else 14)
            at[name] = [wide / 2 + out * (1 - (1 - t) ** 2) + lean + x * gap, fork - step * d + sink - ({0: 0, 1: 5.5, 2: 2.5}[abs(x)] if d < deepest else 0)]
    home, names = {n: tuple(p) for n, p in at.items()}, list(at)
    size = {n: body(nodes[n], n in trunk) for n in names}
    for _ in range(500):
        for i, a in enumerate(names):
            for b in names[i + 1:]:
                dx, dy = at[b][0] - at[a][0], at[b][1] - at[a][1]
                gap, want = math.hypot(dx, dy) or 0.01, (size[a] + size[b]) / 2 + 2.8
                if gap < want:
                    f = (want - gap) / 2 / gap
                    at[a][0] -= dx * f
                    at[a][1] -= dy * f * 0.6
                    at[b][0] += dx * f
                    at[b][1] += dy * f * 0.6
        for n in names:                                                           # wo der Mauszeiger beim Aufgehen steht, bleibt es frei
            dx, dy = at[n][0] - MIDDLE[0], at[n][1] - MIDDLE[1]
            gap, want = math.hypot(dx, dy) or 0.01, size[n] / 2 + 5
            if gap < want:
                at[n][0] += dx * (want - gap) / gap
                at[n][1] += dy * (want - gap) / gap
        for n in names:
            edge = size[n] / 2 + 2
            at[n][0] += (home[n][0] - at[n][0]) * 0.05
            at[n][1] += (home[n][1] - at[n][1]) * 0.05
            at[n][0] = min(wide - edge, max(edge, at[n][0]))
            at[n][1] = min(high - edge, max(edge + (6 if nodes[n].get("tier") == 3 else 0), at[n][1]))
    # ganze Punkte: So liegen die Bilder scharf
    return {n: (round(p[0]), round(p[1])) for n, p in at.items()}, limbs


def curve(at: dict, nodes: dict, name: str) -> list[tuple[float, float]]:
    """Der Zweig vom Vorgänger zu `name`: Er setzt die Richtung fort, aus der er kommt."""
    parent = nodes[name].get("p")
    (x1, y1), grand = at[name], nodes[parent].get("p") if parent in at else None
    if parent not in at:
        return [(x1, y1 + 9 * (1 - i / 10)) for i in range(11)]
    x0, y0 = at[parent]
    gx, gy = at.get(grand, (x0, y0 + 10))
    long, back = math.hypot(x1 - x0, y1 - y0), math.hypot(x0 - gx, y0 - gy) or 1
    qx, qy = x0 + (x0 - gx) / back * long * 0.5, y0 + (y0 - gy) / back * long * 0.5
    steps = max(8, round(long))
    return [((1 - t) ** 2 * x0 + 2 * t * (1 - t) * qx + t * t * x1, (1 - t) ** 2 * y0 + 2 * t * (1 - t) * qy + t * t * y1) for t in (i / steps for i in range(steps + 1))]


# ------------------------------------------------------------------------------------------------------------ Bilder
def save(ctx, name: str, image: Image.Image, home: str = HOME) -> str:
    file = ctx.rp / f"{home}/{name}.png"
    ctx._make_room(file)
    file.parent.mkdir(parents=True, exist_ok=True)
    image.save(file, optimize=True)
    return f"{home}/{name}"


def mix(a, b, f: float) -> tuple[int, int, int]:
    return tuple(round(x + (y - x) * f) for x, y in zip(a, b))


def strokes(draw, points, widths, color, zoom, shift=(0, 0)) -> None:
    for (x, y), w in zip(points, widths):
        r = w / 2 * zoom
        cx, cy = (x + shift[0] * w) * zoom, (y + shift[1] * w) * zoom
        draw.ellipse((cx - r, cy - r, cx + r, cy + r), fill=color)


def dense(points: list, zoom: float) -> list:
    out = []
    for (x0, y0), (x1, y1) in zip(points, points[1:]):
        n = max(1, round(math.hypot(x1 - x0, y1 - y0) * zoom / 2))
        out += [(x0 + (x1 - x0) * i / n, y0 + (y1 - y0) * i / n) for i in range(n)]
    return out + [points[-1]]


def wood(ctx, arm: str, at: dict, nodes: dict, branches: dict, color) -> str:
    """Stamm, Äste, Laub und die dunklen Scheiben unter den Knoten."""
    wide, high = TREE[2:]
    zoom, rng = FLAT * 3, random.Random(f"baum {arm}")
    size = (wide * FLAT, high * FLAT)
    children = {n: [c for c in at if nodes[c].get("p") == n] for n in at}

    def weight(name: str) -> int:
        return 1 + sum(weight(c) for c in children[name])

    thick = {n: 1.0 + 0.92 * math.sqrt(weight(n)) for n in at}
    # ein Schein in der Farbe des Wegs, in der Mitte der Krone am hellsten
    glow = Image.new("L", (wide // 2, high // 2))
    soft = ImageDraw.Draw(glow)
    for i in range(26, 0, -1):
        soft.ellipse((wide / 4 - i * 2.4, high * 0.2 - i * 2.2, wide / 4 + i * 2.4, high * 0.2 + i * 2.2), fill=round(70 * (1 - i / 26) ** 1.3))
    glow = glow.filter(ImageFilter.GaussianBlur(6)).resize(size, Image.BICUBIC)
    picture = Image.merge("RGBA", (*(Image.new("L", size, c) for c in mix(color, (90, 80, 170), 0.35)), glow))
    # Laub hinter dem Holz: viele kleine Blätter um die dünnen Zweige
    leaves = Image.new("RGBA", (wide * zoom // 2, high * zoom // 2))
    pen, z = ImageDraw.Draw(leaves), zoom / 2
    for name, (x, y) in at.items():
        if thick[name] > 3.6 or nodes[name]["b"].startswith("trunk_"):
            continue
        tint = rgb(branches[nodes[name]["b"]]["color"])
        for _ in range(26 if not children[name] else 15):
            a, r = rng.uniform(0, math.tau), rng.gauss(0, 7.5) + 6
            lx, ly, s = x + math.cos(a) * r, y + math.sin(a) * r * 0.85, rng.uniform(1.3, 2.7)
            shade = mix(mix(tint, (38, 70, 60), 0.45), NIGHT, rng.uniform(0.25, 0.62))
            turn = rng.uniform(0, math.pi)
            tip = (math.cos(turn) * s * 1.7, math.sin(turn) * s * 1.7)
            flat = (-math.sin(turn) * s * 0.75, math.cos(turn) * s * 0.75)
            pen.polygon([((lx + px) * z, (ly + py) * z) for px, py in (tip, flat, (-tip[0], -tip[1]), (-flat[0], -flat[1]))], fill=(*shade, rng.randint(120, 200)))
    picture.alpha_composite(leaves.resize(size, Image.LANCZOS))
    # das Holz: dunkler Rand, Farbe, ein heller Streif von links oben
    timber = Image.new("RGBA", (wide * zoom, high * zoom))
    pen = ImageDraw.Draw(timber)
    lines = []
    for name in at:
        parent = nodes[name].get("p")
        line = dense(curve(at, nodes, name), zoom)
        first = thick[name] * 1.16 if parent in at else thick[name] * 1.7
        lines.append((line, [first + (thick[name] - first) * min(1, i / len(line) * 1.6) for i in range(len(line))]))
    base = next(n for n in at if nodes[n].get("p") not in at)
    bx, by = at[base]
    for turn in (-1.0, -0.55, 0.5, 1.0):                                        # Wurzeln
        line = dense([(bx + turn * 3 * i + turn * abs(turn) * i * i * 0.55, by + 5 + i * 1.5) for i in range(6)], zoom)
        lines.append((line, [thick[base] * (0.62 - 0.5 * i / len(line)) for i in range(len(line))]))
    for add, color_, shift in ((1.3, (20, 14, 20, 255), (0, 0)), (0, (70, 50, 44, 255), (0, 0)), (None, (112, 84, 62, 255), (-0.2, -0.08))):
        for line, widths in sorted(lines, key=lambda l: -max(l[1])):
            strokes(pen, line, [w * 0.42 if add is None else w + add for w in widths], color_, zoom, shift)
    picture.alpha_composite(timber.resize(size, Image.LANCZOS))
    # die Scheiben: ein weicher Schatten, darin der dunkle Grund
    discs = Image.new("RGBA", (wide * zoom, high * zoom))
    pen = ImageDraw.Draw(discs)
    for name, (x, y) in at.items():
        r = body(nodes[name], nodes[name]["b"].startswith("trunk_")) / 2
        for more, alpha in ((1.8, 70), (1.0, 120)):
            layer = (x - r - more) * zoom, (y - r - more) * zoom, (x + r + more) * zoom, (y + r + more) * zoom
            pen.ellipse(layer, fill=(6, 4, 12, alpha))
    picture.alpha_composite(discs.resize(size, Image.LANCZOS))
    return save(ctx, f"holz_{arm}", picture)


def lights(ctx, arm: str, at: dict, nodes: dict, branches: dict) -> dict[str, dict]:
    """Die leuchtenden Zweige: jeder ein Stück eines gemeinsamen Bilds. Gibt je Knoten zurück, wo es liegt und wohin es auf der Fläche gehört."""
    zoom, pieces = FLAT * 3, []
    for name in at:
        line = curve(at, nodes, name)
        x0, y0 = math.floor(min(p[0] for p in line)) - 5, math.floor(min(p[1] for p in line)) - 5
        x1, y1 = math.ceil(max(p[0] for p in line)) + 5, math.ceil(max(p[1] for p in line)) + 5
        tint = GOLD if nodes[name].get("tier") == 3 else rgb(branches[nodes[name]["b"]]["color"])
        spot = Image.new("RGBA", ((x1 - x0) * zoom, (y1 - y0) * zoom), (*tint, 0))
        moved = dense([(x - x0, y - y0) for x, y in line], zoom)
        glow = Image.new("L", spot.size)
        strokes(ImageDraw.Draw(glow), moved, [3.4] * len(moved), 150, zoom)
        spot.putalpha(glow.filter(ImageFilter.GaussianBlur(zoom * 1.1)))
        pen = ImageDraw.Draw(spot)
        strokes(pen, moved, [1.7] * len(moved), (*mix(tint, (255, 255, 255), 0.25), 255), zoom)
        strokes(pen, moved, [0.7] * len(moved), (*mix(tint, (255, 255, 255), 0.8), 255), zoom)
        pieces.append((name, (x0, y0, x1 - x0, y1 - y0), spot.resize(((x1 - x0) * FLAT, (y1 - y0) * FLAT), Image.LANCZOS)))
    # in Reihen packen
    pieces.sort(key=lambda p: -p[2].height)
    wide, x, y, row, spots = 512, 0, 0, 0, {}
    for name, _, picture in pieces:
        if x + picture.width > wide:
            x, y, row = 0, y + row + 2, 0
        spots[name] = (x, y)
        x, row = x + picture.width + 2, max(row, picture.height)
    sheet = Image.new("RGBA", (wide, y + row))
    for name, _, picture in pieces:
        sheet.paste(picture, spots[name])
    save(ctx, f"licht_{arm}", sheet)
    return {name: {"place": place, "uv": list(spots[name]), "uv_size": [picture.width, picture.height]} for name, place, picture in pieces}


def outline(kind: str, r: float) -> list[tuple[float, float]]:
    """Umriss eines Knotens um die Mitte, oben beginnend, im Uhrzeigersinn."""
    if kind == "rund":
        return [(math.sin(a) * r, -math.cos(a) * r) for a in (i / 96 * math.tau for i in range(96))]
    corners = {"raute": 4, "wappen": 8, "stein": 6}[kind]
    turn, r = math.pi / 8 if kind == "wappen" else 0, r * (1.12 if kind == "raute" else 1.03)
    points = [(math.sin(i / corners * math.tau + turn) * r, -math.cos(i / corners * math.tau + turn) * r) for i in range(corners)]
    out = []
    for (x0, y0), (x1, y1) in zip(points, points[1:] + points[:1]):
        out += [(x0 + (x1 - x0) * i / 24, y0 + (y1 - y0) * i / 24) for i in range(24)]
    # wieder oben beginnen
    start = min(range(len(out)), key=lambda i: (round(abs(math.atan2(out[i][0], -out[i][1])), 3), i))
    return out[start:] + out[:start]


def frame(ctx, kind: str, state: str, chosen: bool) -> Image.Image:
    """Der Rahmen eines Knotens in einem Zustand (siehe STATES), auf Wunsch als gewählt hervorgehoben."""
    zoom = FINE * 4
    size, middle = FRAME * zoom, FRAME * zoom / 2
    ring = 1.75
    at = lambda points: [(middle + x * zoom, middle + y * zoom) for x, y in points]   # noqa: E731
    outer, inner = at(outline(kind, BODY / 2)), at(outline(kind, BODY / 2 - ring))
    picture = Image.new("RGBA", (size, size))
    if state[0] in "fv" or chosen:
        light = (120, 255, 140) if state[0] == "f" else (255, 214, 110)
        if chosen:
            light = (255, 255, 255)
        halo = Image.new("L", (size // 4, size // 4))
        ImageDraw.Draw(halo).polygon([(x / 4, y / 4) for x, y in at(outline(kind, BODY / 2 + (1.9 if chosen else 1.3)))], fill=255 if chosen else 215)
        halo = halo.filter(ImageFilter.GaussianBlur(FINE * 1.15)).resize((size, size), Image.BICUBIC)
        picture = Image.merge("RGBA", (*(Image.new("L", (size, size), c) for c in light), halo))
        ImageDraw.Draw(picture).polygon(inner, fill=(0, 0, 0, 0))
    pen = ImageDraw.Draw(picture)
    if state == "x":
        r = BODY / 2 * 0.72
        pen.polygon(at(outline(kind, r + 0.7)), fill=(8, 6, 14, 255))
        pen.polygon(at(outline(kind, r)), fill=(62, 55, 86, 255))
        pen.polygon(at(outline(kind, r - 0.9)), fill=(24, 20, 38, 255))
        for box in ((-1.4, -2.6, 1.4, -1.8), (0.7, -2.2, 1.5, -0.4), (-0.4, -0.7, 0.9, 0.1), (-0.4, -0.5, 0.4, 0.9), (-0.45, 1.6, 0.45, 2.5)):     # ein Fragezeichen
            pen.rectangle([middle + v * zoom for v in box], fill=(112, 104, 146, 255))
        return picture.resize((FRAME * FINE, FRAME * FINE), Image.LANCZOS)
    shut, full = state == "z", state == "v"
    rim = (86, 78, 112) if shut else GOLD if full else SILVER
    mask = Image.new("L", (size, size))
    ImageDraw.Draw(mask).polygon(outer, fill=255)
    ImageDraw.Draw(mask).polygon(inner, fill=0)
    # Metall: oben links hell, unten rechts dunkel
    slope = Image.linear_gradient("L").rotate(-35, resample=Image.BICUBIC).resize((size, size))
    metal = Image.composite(Image.new("RGB", (size, size), mix(rim, NIGHT, 0.45)), Image.new("RGB", (size, size), mix(rim, (255, 255, 255), 0.35)), slope).convert("RGBA")
    dark = Image.new("L", (size, size))
    ImageDraw.Draw(dark).polygon(at(outline(kind, BODY / 2 + 0.55)), fill=255)
    ImageDraw.Draw(dark).polygon(at(outline(kind, BODY / 2 - ring - 0.45)), fill=0)
    if shut:                                                                      # wie durch Rauchglas: Man ahnt das Zeichen darunter
        pen.polygon(inner, fill=(10, 8, 18, 172))
    picture.paste((9, 7, 14, 255), mask=dark)
    picture.paste(metal, mask=mask)
    done = int(state[1]) if state[0] in "of" else 0
    if done:                                                                      # der goldene Bogen: So viel ist schon gelernt
        points = outline(kind, 1.0)
        points = points[:max(2, round(len(points) * done / 8))]
        arc = Image.new("L", (size, size))
        pie = [(middle, middle)] + [(middle + x * size, middle + y * size) for x, y in points]
        ImageDraw.Draw(arc).polygon(pie, fill=255)
        gold = Image.composite(Image.new("RGB", (size, size), mix(GOLD, (120, 60, 10), 0.4)), Image.new("RGB", (size, size), mix(GOLD, (255, 255, 230), 0.45)), slope).convert("RGBA")
        picture.paste(gold, mask=ImageChops.multiply(arc, mask))
    if chosen:
        pen.line([*at(outline(kind, BODY / 2 + 1.1)), at(outline(kind, BODY / 2 + 1.1))[0]], fill=(255, 255, 255, 255), width=round(0.75 * zoom))
    small = picture.resize((FRAME * FINE, FRAME * FINE), Image.LANCZOS)
    pen = ImageDraw.Draw(small)
    centre = FRAME * FINE / 2
    if kind in ("wappen", "stein"):                                               # Krone und Edelstein sitzen oben auf dem Rand
        jewel = sprite(ctx, f"hero/tree/{'crown' if kind == 'wappen' else 'jewel'}")
        jewel = jewel.resize((jewel.width * 2, jewel.height * 2), Image.NEAREST)
        if shut:
            jewel = Image.blend(jewel, Image.composite(Image.new("RGBA", jewel.size, (70, 64, 92, 255)), Image.new("RGBA", jewel.size), jewel.getchannel("A")), 0.68)
        small.alpha_composite(jewel, (round(centre - jewel.width / 2), 1))
    if shut:
        lock = sprite(ctx, "hero/tree/lock")
        lock = lock.resize((lock.width * 2, lock.height * 2), Image.NEAREST)
        small.alpha_composite(lock, (round(centre + 9), round(centre + 7)))
    if state[0] == "f":                                                           # ein grünes Plus: Hier lässt sich jetzt lernen
        x, y, r = centre + 18, centre - 17, 9.5
        pen.ellipse((x - r - 2, y - r - 2, x + r + 2, y + r + 2), fill=(8, 24, 12, 255))
        pen.ellipse((x - r, y - r, x + r, y + r), fill=(58, 176, 74, 255))
        pen.rectangle((x - 6, y - 2, x + 5, y + 1), fill=(255, 255, 255, 255))
        pen.rectangle((x - 2, y - 6, x + 1, y + 5), fill=(255, 255, 255, 255))
    return small


def frames(ctx) -> int:
    count = 0
    for kind in ("rund", "raute", "wappen", "stein"):
        for state in STATES:
            learned = state == "v" or state[0] in "of" and state[1] != "0"
            for chosen in (False, True):
                if chosen and state == "x":
                    continue
                save(ctx, f"{'an' if learned else 'aus'}/{kind}_{state}{'w' if chosen else ''}", frame(ctx, kind, state, chosen))
                count += 1
        ring = Image.new("RGBA", (FRAME * FINE * 2, FRAME * FINE * 2))
        middle, zoom = FRAME * FINE, FINE * 2
        points = [(middle + x * zoom, middle + y * zoom) for x, y in outline(kind, BODY / 2 + 0.6)]
        ImageDraw.Draw(ring).line([*points, points[0], points[1]], fill=(255, 246, 205, 255), width=round(1.3 * zoom), joint="curve")
        save(ctx, f"drauf_{kind}", ring.resize((FRAME * FINE, FRAME * FINE), Image.LANCZOS))
    return count


def box(pen, area, fill, line=None, wide=2) -> None:
    pen.rounded_rectangle([v * FLAT for v in area[:2]] + [v * FLAT - 1 for v in area[2:]], radius=2 * FLAT, fill=fill, outline=line, width=wide)


def golden(wide=WINDOW[0], high=WINDOW[1]) -> tuple:
    """Dunkle Fläche mit goldenem Rand; dazu ihr Stift."""
    base = Image.new("RGB", (wide * FLAT, high * FLAT), (9, 7, 14))
    pen = ImageDraw.Draw(base)
    for i, color in enumerate(((58, 40, 16), (224, 176, 74), (150, 104, 36), (30, 22, 14))):
        pen.rectangle((2 + i, 2 + i, wide * FLAT - 3 - i, high * FLAT - 3 - i), outline=color)
    return base, pen


def buttons(wide: int, high: int) -> dict:
    """Ein grüner Knopf zum Drücken, in Ruhe und unter der Maus."""
    out = {}
    for name, fill, line in (("knopf", (44, 92, 54), (118, 190, 118)), ("knopf_an", (62, 130, 74), (255, 236, 170))):
        out[name] = image = Image.new("RGBA", (wide * FLAT, high * FLAT))
        pen = ImageDraw.Draw(image)
        box(pen, (0, 0, wide, high), fill, (12, 20, 12), 1)
        pen.rounded_rectangle((1, 1, image.width - 2, image.height - 2), radius=3, outline=line)
        pen.line((4, 3, image.width - 5, 3), fill=mix(fill, (255, 255, 255), 0.35))
    return out


def corners(pen, wide=WINDOW[0], high=WINDOW[1]) -> None:
    """Ecken mit einem roten Stein."""
    for x in (4, wide * FLAT - 14):
        for y in (4, high * FLAT - 14):
            pen.rectangle((x - 2, y - 2, x + 11, y + 11), fill=(224, 176, 74), outline=(70, 46, 16))
            pen.rectangle((x + 2, y + 2, x + 7, y + 7), fill=(176, 34, 40), outline=(92, 14, 22))
            pen.point((x + 3, y + 3), fill=(255, 170, 160))


def side_column(pen) -> None:
    """Rechts die Spalte mit Titel, Kopfzeile und Text."""
    side, wide, high = SIDE[0] * FLAT - 3, WINDOW[0] * FLAT, WINDOW[1] * FLAT
    pen.rectangle((side, 6, wide - 7, high - 7), fill=(24, 19, 38))
    pen.rectangle((side, 6, wide - 7, 52 * FLAT), fill=(34, 26, 50))
    pen.line((side - 1, 6, side - 1, high - 7), fill=(120, 88, 38))
    pen.line((side, 52 * FLAT, wide - 7, 52 * FLAT), fill=(120, 88, 38))
    pen.line((side + 8, 212 * FLAT, wide - 15, 212 * FLAT), fill=(70, 56, 92))


def window(ctx) -> None:
    """Der Rahmen um alles: links die Reiter, in der Mitte der Nachthimmel, rechts Tafel und Zeichenerklärung."""
    rng = random.Random("himmel")
    keep = lambda name, image: save(ctx, name, image, "textures/kaw/gui/fenster")   # noqa: E731
    wide, high = WINDOW
    base, pen = golden()
    x0, y0, w, h = (v * FLAT for v in TREE)
    sky = Image.new("RGB", (1, h))
    for y in range(h):
        sky.putpixel((0, y), mix((10, 9, 24), (32, 24, 54), (y / h) ** 1.4))
    base.paste(sky.resize((w, h)), (x0, y0))
    for _ in range(170):                                                          # Sterne
        x, y, bright = x0 + rng.randrange(4, w - 4), y0 + int(rng.random() ** 1.5 * (h - 30)) + 4, rng.random()
        pen.point((x, y), fill=mix((60, 56, 96), (236, 232, 255), bright ** 2))
        if bright > 0.93:
            for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                pen.point((x + dx, y + dy), fill=(96, 90, 140))
    ground = [(x0 + x, y0 + h - 16 + 9 * ((x / w - 0.5) * 2) ** 2 - 2 * math.sin(x / 31)) for x in range(0, w + 1, 4)]
    pen.polygon([*ground, (x0 + w, y0 + h), (x0, y0 + h)], fill=(15, 12, 24))
    pen.line(ground, fill=(48, 38, 70), width=1)
    pen.rectangle((3 * FLAT, 3 * FLAT, x0 - 3, high * FLAT - 7), fill=(22, 17, 34))
    pen.line((x0 - 2, 3 * FLAT, x0 - 2, high * FLAT - 7), fill=(120, 88, 38))
    side_column(pen)
    for i in range(9):
        box(pen, (6, 5 + 20 * i, 26, 23 + 20 * i), (32, 26, 50), (62, 52, 90), 1)
    for y in (198, 220):
        box(pen, (6, y, 26, y + 20), (32, 26, 50), (62, 52, 90), 1)
    corners(pen)
    keep("baum", base)
    plate = Image.new("RGB", (SIDE[2] * FLAT, SIDE[3] * FLAT), (26, 20, 42))
    pen = ImageDraw.Draw(plate)
    for i, color in enumerate(((224, 176, 74), (110, 78, 30))):
        pen.rectangle((i, i, plate.width - 1 - i, plate.height - 1 - i), outline=color)
    keep("tafel", plate)
    for name, image in buttons(47, 18).items():
        keep(name, image)
    image = Image.new("RGBA", (24 * FLAT, 22 * FLAT))                              # der gewählte Reiter: heller, mit einer Zunge zum Bild hin
    pen = ImageDraw.Draw(image)
    pen.rounded_rectangle((3, 3, 47, 40), radius=4, fill=(74, 58, 108), outline=(242, 193, 78), width=2)
    keep("reiter_an", image)
    image = Image.new("RGBA", (22 * FLAT, 20 * FLAT))
    ImageDraw.Draw(image).rounded_rectangle((1, 1, 42, 38), radius=4, outline=(255, 246, 205), width=2)
    keep("reiter_drauf", image)
    big = Image.new("RGBA", (160, 160))
    pen = ImageDraw.Draw(big)
    pen.ellipse((4, 4, 155, 155), fill=(8, 24, 12, 255))
    pen.ellipse((18, 18, 141, 141), fill=(58, 176, 74, 255))
    pen.rectangle((40, 68, 119, 91), fill=(255, 255, 255, 255))
    pen.rectangle((68, 40, 91, 119), fill=(255, 255, 255, 255))
    keep("plus", big.resize((28, 28), Image.LANCZOS))
    arrow = Image.new("RGBA", (128, 128))
    pen = ImageDraw.Draw(arrow)
    for grow, color in ((8, (20, 14, 26, 255)), (0, (236, 226, 200, 255))):
        pen.polygon([(18 - grow * 1.6, 64), (62 + grow, 20 - grow * 1.6), (62 + grow, 46 - grow), (110 + grow, 46 - grow), (110 + grow, 82 + grow), (62 + grow, 82 + grow), (62 + grow, 108 + grow * 1.6)], fill=color)
    keep("zurueck", arrow.resize((32, 32), Image.LANCZOS))
    turn = Image.new("RGBA", (128, 128))
    pen = ImageDraw.Draw(turn)
    for grow, color in ((7, (20, 14, 26, 255)), (0, (236, 150, 110, 255))):
        pen.arc((22 - grow, 22 - grow, 106 + grow, 106 + grow), 20, 300, fill=color, width=16 + 2 * grow)
        pen.polygon([(76 - grow, 6 - grow), (118 + grow * 1.5, 30), (78 - grow, 58 + grow)], fill=color)
    keep("neu", turn.resize((32, 32), Image.LANCZOS))
    compass = Image.new("RGBA", (128, 128))                                       # der ganze Stern: acht Strahlen, wie der Baum acht Wege hat
    pen = ImageDraw.Draw(compass)
    for grow, long, short, color in ((5, 62, 40, (20, 14, 26, 255)), (0, 56, 34, (242, 193, 78, 255))):
        for i in range(8):
            a, r = i * math.pi / 4, long if i % 2 == 0 else short
            tip, side_ = (64 + math.sin(a) * r, 64 - math.cos(a) * r), (math.cos(a) * (9 + grow), math.sin(a) * (9 + grow))
            pen.polygon([tip, (64 + side_[0], 64 + side_[1]), (64 - side_[0], 64 - side_[1])], fill=color)
        pen.ellipse((50 - grow, 50 - grow, 78 + grow, 78 + grow), fill=color)
    pen.ellipse((56, 56, 72, 72), fill=(60, 40, 90, 255))
    keep("stern", compass.resize((32, 32), Image.LANCZOS))


# ------------------------------------------------------------------------------------------------------------ Der ganze Stern
#: So liegt der Baum in der Java-Mod (client/hero/TalentTreeScreen): Stamm und Äste vom Mittelpunkt aus, in ihren Maßen
T_START, T_STEP, B_START, B_STEP, SIDE_BASE, SIDE_EXTRA, STAGGER, CROWN_OUT = 160, 42, 300, 50, 37, 10, (0, 18, 9), 14
STAR, STAR_ZOOM, LEVELS = 101 / 775, 3, 5


def star_places(branches: dict, nodes: dict) -> dict:
    out, middle = {}, (TREE[2] / 2, TREE[3] / 2)
    for name, node in nodes.items():
        if node.get("tier") == 5:
            continue
        about = branches[node["b"]]
        a, x = math.radians(about["angle"]), node["x"]
        if about.get("trunk"):
            r, s = T_START + (node["d"] - 1) * T_STEP, 0
        else:
            r, s = B_START + (node["d"] - 1) * B_STEP + STAGGER[min(2, abs(x))] + (CROWN_OUT if node.get("tier") == 3 else 0), x * (SIDE_BASE + SIDE_EXTRA * abs(math.cos(a)))
        out[name] = (middle[0] + (r * math.cos(a) - s * math.sin(a)) * STAR, middle[1] + (r * math.sin(a) + s * math.cos(a)) * STAR)
    return out


def star(ctx, arms: dict, branches: dict, nodes: dict) -> tuple[dict, list[str]]:
    """Alle Wege auf einmal: dunkel gemalt, darüber jeder Ast in fünf Stufen erleuchtet – je nachdem, wie viel in ihm steckt. Gibt die Seite zurück
    und die Äste in der Reihenfolge ihrer Knöpfe."""
    at, zoom, over = star_places(branches, nodes), STAR_ZOOM, 3
    middle = (TREE[2] / 2, TREE[3] / 2)
    size = lambda n: {3: 5.2, 4: 4.2}.get(nodes[n].get("tier"), 2.6 if nodes[n].get("stat") or nodes[n].get("when") else 3.4)   # noqa: E731
    order = [*(b for b in branches if branches[b].get("trunk")), *(b for b in branches if not branches[b].get("trunk"))]
    inside = {b: sorted((n for n in at if nodes[n]["b"] == b), key=lambda n: (nodes[n]["d"], abs(nodes[n]["x"]))) for b in order}

    def link(pen, name, shift, color, wide):
        x0, y0 = at.get(nodes[name].get("p"), middle)
        x1, y1 = at[name]
        pen.line([((x - shift[0]) * zoom * over, (y - shift[1]) * zoom * over) for x, y in ((x0, y0), (x1, y1))], fill=color, width=round(wide * zoom * over))

    def dot(pen, name, shift, rim, fill):
        x, y, r = (at[name][0] - shift[0]) * zoom * over, (at[name][1] - shift[1]) * zoom * over, size(name) / 2 * zoom * over
        pen.ellipse((x - r, y - r, x + r, y + r), fill=rim)
        r -= 0.55 * zoom * over
        pen.ellipse((x - r, y - r, x + r, y + r), fill=fill)

    whole = (TREE[2] * zoom, TREE[3] * zoom)
    glow = Image.new("RGBA", (TREE[2], TREE[3]))
    for arm, about in arms.items():                                               # hinter jedem Weg ein Schein in seiner Farbe
        a, spot = math.radians(about["angle"]), Image.new("L", glow.size)
        x, y = middle[0] + math.cos(a) * 60, middle[1] + math.sin(a) * 60
        ImageDraw.Draw(spot).ellipse((x - 34, y - 34, x + 34, y + 34), fill=88)
        tint = Image.new("RGBA", glow.size, (*rgb(about["color"]), 0))
        tint.putalpha(spot.filter(ImageFilter.GaussianBlur(15)))
        glow.alpha_composite(tint)
    base = glow.resize(whole, Image.BICUBIC)
    big = Image.new("RGBA", (whole[0] * over, whole[1] * over))
    pen = ImageDraw.Draw(big)
    for name in at:
        tint = rgb(branches[nodes[name]["b"]]["color"])
        link(pen, name, (0, 0), (*mix(tint, NIGHT, 0.62), 255), 0.7)
    for name in at:
        tint = rgb(branches[nodes[name]["b"]]["color"])
        dot(pen, name, (0, 0), (*mix(tint, NIGHT, 0.45), 255), (*mix(tint, NIGHT, 0.86), 255))
    hub = sprite(ctx, "hero/tree/hub").resize((22 * zoom * over,) * 2, Image.LANCZOS)
    big.alpha_composite(hub, (round(middle[0] * zoom * over - hub.width / 2), round(middle[1] * zoom * over - hub.height / 2)))
    base.alpha_composite(big.resize(whole, Image.LANCZOS))
    save(ctx, "stern", base)
    # jeder Ast als eigenes Stück, für jede Stufe auf demselben Platz eines eigenen Bilds
    areas, x, y, row = {}, 0, 0, 0
    for b in order:
        xs, ys = zip(*(at[n] for n in inside[b]), *([at.get(nodes[inside[b][0]].get("p"), middle)]))
        x0, y0, x1, y1 = math.floor(min(xs)) - 4, math.floor(min(ys)) - 4, math.ceil(max(xs)) + 4, math.ceil(max(ys)) + 4
        w, h = (x1 - x0) * zoom, (y1 - y0) * zoom
        if x + w > 512:
            x, y, row = 0, y + row + 2, 0
        areas[b] = ((x0, y0, x1 - x0, y1 - y0), (x, y), (w, h))
        x, row = x + w + 2, max(row, h)
    for level in range(1, LEVELS + 1):
        sheet = Image.new("RGBA", (512, y + row))
        for b in order:
            (x0, y0, wide, high), spot, (w, h) = areas[b]
            lit = inside[b][:max(1, round(len(inside[b]) * level / LEVELS))]
            piece = Image.new("RGBA", (w * over, h * over))
            pen, tint = ImageDraw.Draw(piece), rgb(branches[b]["color"])
            for name in lit:
                link(pen, name, (x0, y0), (*mix(tint, (255, 255, 255), 0.35), 255), 1.0)
            shine = Image.new("RGBA", piece.size, (*tint, 0))
            shine.putalpha(piece.getchannel("A").filter(ImageFilter.GaussianBlur(zoom * over * 1.2)).point(lambda v: min(255, round(v * 1.5))))
            for name in lit:
                dot(pen, name, (x0, y0), (*(GOLD if level == LEVELS else mix(tint, (255, 255, 255), 0.55)), 255), (*mix(tint, (255, 255, 255), 0.15), 255))
            shine.alpha_composite(piece)
            sheet.paste(shine.resize((w, h), Image.LANCZOS), spot)
        save(ctx, f"stern_{level}", sheet)
    ring = Image.new("RGBA", (44 * FINE, 44 * FINE))
    ImageDraw.Draw(ring).ellipse((6, 6, 44 * FINE - 7, 44 * FINE - 7), outline=(255, 236, 170, 230), width=6, fill=(255, 236, 170, 26))
    save(ctx, "stern_drauf", ring)
    items = [{f"ast{i}@kaw_gitter.sternast": {"collection_index": FIRST_NODE + len(arms) + i, "size": list(areas[b][0][2:]), "offset": list(areas[b][0][:2]),
                                              "uv": list(areas[b][1]), "uv_size": list(areas[b][2])}} for i, b in enumerate(order)]
    for i, about in enumerate(arms.values()):
        a = math.radians(about["angle"])
        r = 62 if math.hypot(middle[0] + math.cos(a) * 62 - MIDDLE[0], middle[1] + math.sin(a) * 62 - MIDDLE[1]) > 26 else 40       # nicht unter dem Mauszeiger
        x, y = round(middle[0] + math.cos(a) * r) - 22, round(middle[1] + math.sin(a) * r) - 22
        inner = [round(math.cos(a) * (22 - r)), round(math.sin(a) * (22 - r))]
        items.append({f"weg{i}@kaw_gitter.sternweg": {"collection_index": FIRST_NODE + i, "offset": [x, y], "$t": [44, 44], "$zeichen": about["icon"], "$ort": inner,
                                                      "$drauf": f"{HOME}/stern_drauf", "$drauf_mass": ["100%", "100%"],
                                                      "$weg": [SIDE[0] - TREE[0] - x, SIDE[1] - TREE[1] - y]}})
    return {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "controls": items}, order


# ------------------------------------------------------------------------------------------------------------ JSON-UI
#: Die Schultertasten eines Controllers (auf der Tastatur die eckigen Klammern) blättern
SHOULDER = {"left": {"$kuerzel": "button.menu_tab_left", "$ohne_kuerzel": False}, "right": {"$kuerzel": "button.menu_tab_right", "$ohne_kuerzel": False}}
#: So viele Reiter: acht Wege und der Stern
TABS = 9


def page(number: int, wood_: str, name: str) -> dict:
    turn = lambda side, step: {f"{side}@kaw_gitter.taste": {"size": [1, 1], "focus_enabled": False, "collection_index": 1 + (number + step) % TABS, **SHOULDER[side]}}
    return {"type": "panel", "size": list(WINDOW), "controls": [
        {"schultern": {"type": "collection_panel", "size": [1, 1], "layer": 1, "collection_name": "form_buttons", "controls": [turn("left", -1), turn("right", 1)]}},
        {"rahmen@kaw_gitter.baumrahmen": {"$reiter_ort": [4, 3 + 20 * number]}},
        {"flaeche@kaw_gitter.baumflaeche": {"$holz": wood_, "$felder": f"kaw_baum.felder_{name}", "$namen": f"kaw_baum.namen_{name}"}}]}


def tree_screen(ctx, arms: dict, branches: dict, nodes: dict, stats: dict, situations: dict, abilities: dict) -> dict:
    """Die acht Bäume. Zurück kommt, was das Skript wissen muss: die Knoten jedes Wegs in der Reihenfolge ihrer Knöpfe."""
    screen, order = {"namespace": "kaw_baum"}, {}
    left, top = TREE[:2]
    for number, (arm, about) in enumerate(arms.items()):
        at, limbs = layout(arm, branches, nodes)
        wood(ctx, arm, at, nodes, branches, rgb(about["color"]))
        light, items = lights(ctx, arm, at, nodes, branches), []
        order[arm] = list(at)
        for i, (name, (x, y)) in enumerate(at.items()):
            node = nodes[name]
            size = body(node, node["b"].startswith("trunk_"))
            kind = shape(node, name in abilities)
            tap, wide = round(size / 2) * 2, round(FRAME * size / BODY / 2) * 2
            picture = node.get("i") or (stats[node["stat"]] if node.get("stat") else situations[node["when"]])["icon"]
            px, py, pw, ph = light[name]["place"]
            items.append({f"l{i}@kaw_gitter.licht": {"collection_index": FIRST_NODE + i, "texture": f"{HOME}/licht_{arm}", "uv": light[name]["uv"], "uv_size": light[name]["uv_size"],
                                                     "size": [pw, ph], "offset": [px, py]}})
            items.append({f"k{i}@kaw_gitter.knoten": {
                "collection_index": FIRST_NODE + i, "offset": [x - tap // 2, y - tap // 2], "$t": [tap, tap], "$drauf_mass": [wide, wide], "$zeichen": picture,
                "$z": [8, 8] if size > 11.5 and kind != "raute" else [7, 7], "$drauf": f"{HOME}/drauf_{kind}", "$weg": [SIDE[0] - left - x + wide // 2, SIDE[1] - top - y + wide // 2],
            }})
        # die Namen der Äste, über ihrer Spitze
        names = []
        for limb in limbs:
            tip = min((n for n in at if nodes[n]["b"] == limb), key=lambda n: at[n][1])
            x = min(TREE[2] - 34, max(34, at[tip][0]))
            names.append({f"name_{limb}@kaw_gitter.astname": {"text": f"hero.kingdomsatwar.branch.{limb}", "color": [round(c / 255, 3) for c in mix(rgb(branches[limb]["color"]), (255, 255, 255), 0.35)],
                                                               "offset": [round(x - 34), max(0, at[tip][1] - 25)]}})
        screen[f"seite_{arm}"] = page(number, f"{HOME}/holz_{arm}", arm)
        screen[f"felder_{arm}"] = {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "controls": items}
        screen[f"namen_{arm}"] = {"type": "panel", "size": ["100%", "100%"], "controls": names}
    screen["felder_stern"], segments = star(ctx, arms, branches, nodes)
    screen["namen_stern"] = {"type": "panel", "size": [0, 0]}
    screen["seite_stern"] = page(len(arms), f"{HOME}/stern", "stern")
    icons = [*(about["icon"] for about in arms.values()), "textures/kaw/gui/fenster/stern"]
    tabs = [{f"weg{i}@kaw_gitter.reiter": {"collection_index": 1 + i, "offset": [0, 20 * i], "$t": [22, 20], "$zeichen": icon, "$weg": [SIDE[0] - 5, SIDE[1] - 4 - 20 * i],
                                                 "$drauf": "textures/kaw/gui/fenster/reiter_drauf", "$drauf_mass": ["100%", "100%"], **shortcut(i + 1)}} for i, icon in enumerate(icons)]
    screen["reiter"] = {"type": "collection_panel", "size": ["100%", "100%"], "collection_name": "form_buttons", "controls": tabs}
    ctx.write("rp", "ui/kaw_baum.json", screen)
    return order, segments


def build(ctx, arms, branches, nodes, stats, situations, abilities) -> str:
    """Zeichnet alles und gibt data/tree_order.js zurück."""
    window(ctx)
    count = frames(ctx)
    order, segments = tree_screen(ctx, arms, branches, nodes, stats, situations, abilities)
    ctx.report(f"Baumfenster mit {sum(map(len, order.values()))} Knoten und {count} Rahmen")
    lines = ",\n".join(f'  {arm}: "{" ".join(names)}".split(" ")' for arm, names in order.items())
    shapes = {name: shape(node, name in abilities) for name, node in nodes.items()}
    special = " ".join(f"{n}:{s}" for n, s in shapes.items() if s != "rund")
    return ("// Welcher Knoten auf welchem Platz des Baumfensters sitzt (rp/ui/kaw_baum.json) – erzeugt von tools/kaw/hero_ui.py, nicht von Hand ändern.\n"
            f"/** Der erste Knopf, der ein Knoten ist. */\nexport const FIRST_NODE = {FIRST_NODE};\n"
            f"/** Weg -> seine Knoten in der Reihenfolge der Knöpfe. */\nexport const ORDER = {{\n{lines},\n}};\n"
            f'/** Die Äste und Stämme des ganzen Sterns, in der Reihenfolge ihrer Knöpfe (nach den acht Wegen). */\nexport const SEGMENTS = "{" ".join(segments)}".split(" ");\n'
            f"/** So viele Stufen hat ihr Licht. */\nexport const LEVELS = {LEVELS};\n"
            f'const special = Object.fromEntries("{special}".split(" ").map(pair => pair.split(":")));\n'
            "/** Umriss eines Knotens: rund, raute (Lage und Fähigkeit), wappen (Krone), stein (Kleinod). */\nexport const shapeOf = name => special[name] ?? \"rund\";\n")
