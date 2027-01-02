"""Wappen: malt die Wappen der Reiche – Feld, Zeichen und Rand wie auf den Bannern ihrer Burgen – auf Schilde, für Menüs und als Schriftzeichen.

Ein Wappen ist { field, border, layers: [(muster, farbe) …] } mit den Farbnamen und Mustern von Minecraft. Die Zeichen der Mod (Turm, Rabe, Löwe …) kommen
aus ihren Bannerbildern und werden für jede Größe eigens gerechnet: erst geglättet vergrößert, dann auf ganze Bildpunkte verkleinert."""
import json
import tarfile
from io import TextIOWrapper

import numpy as np
from PIL import Image

from .common import BEDROCK

DYES = {"white": 0xF4F1E8, "orange": 0xE8842A, "magenta": 0xB84FAE, "light_blue": 0x4FA6D8, "yellow": 0xF2C63A, "lime": 0x86BE34, "pink": 0xE58CA8, "gray": 0x4C5357, "light_gray": 0xA3A39C, "cyan": 0x1F8F92,
        "purple": 0x7440A0, "blue": 0x2F4AA8, "brown": 0x7A4E2C, "green": 0x3F7A32, "red": 0xA82A26, "black": 0x24242A, "gold": 0xE2A93B, "steel": 0x9AA3AD}
#: Das Schwert stünde aufrecht wie ein Kreuz da: Auf unseren Wappen liegt es schräg
SWORD = ["............##", "...........#+#", "..........#+# ", ".........#+#..", "........#+#...", ".......#+#....", "......#+#.....", ".#...#+#......", ".##.#+#.......", "..###+#.......", "...###........", "..#.###.......",
         ".#...###......", "#.............", ]


def rgb(name) -> np.ndarray:
    value = DYES[name] if isinstance(name, str) else name
    return np.array([value >> 16 & 255, value >> 8 & 255, value & 255], float)


def coats(ctx) -> dict:
    """Die Wappen aller Burgentwürfe (aus den aufgezeichneten Bauwerken) und das des eigenen Heers: goldene Krone auf Blau."""
    out = {"army": {"field": "blue", "border": "gold", "layers": [("kingdomsatwar:crown", "gold")]}}
    with tarfile.open(BEDROCK / "export/bauwerke.tar.xz") as archive:
        for member in archive:
            if not (member.name.startswith("./castle/") and member.name.endswith(".json")):
                continue
            data = json.load(TextIOWrapper(archive.extractfile(member), "utf-8"))
            banners = [json.dumps(b["nbt"]["patterns"]) for b in data["block_entities"] if "banner" in b["nbt"].get("id", "") and b["nbt"].get("patterns")]
            patterns = json.loads(max(set(banners), key=banners.count)) if banners else []
            border = next((p["color"] for p in patterns if p["pattern"] == "minecraft:border"), None)
            out[member.name[9:-5]] = {"field": data["info"]["field"], "border": border, "layers": [(p["pattern"], p["color"]) for p in patterns if p["pattern"] != "minecraft:border"]}
    return dict(sorted(out.items()))


def shades() -> dict:
    """In welcher Farbe ein Reich auf Karten, Wimpeln und Schabracken steht: die großen beim Namen, die kleinen nach der Farbe ihres Felds."""
    out = {}
    with tarfile.open(BEDROCK / "export/bauwerke.tar.xz") as archive:
        for member in archive:
            if member.name.startswith("./castle/") and member.name.endswith(".json"):
                info = json.load(TextIOWrapper(archive.extractfile(member), "utf-8"))["info"]
                out[member.name[9:-5] if info["great"] else info["field"]] = info["color"]
    return out


def smooth(a: np.ndarray) -> np.ndarray:
    """Scale3x: verdreifacht ein Bild und rundet dabei die Treppen der Schrägen ab."""
    p = np.pad(a, ((1, 1), (1, 1), (0, 0)), "edge")
    A, B, C, D, E, F, G, H, I = (p[y:y + a.shape[0], x:x + a.shape[1]] for y in range(3) for x in range(3))
    same = lambda u, v: np.all(u == v, axis=2, keepdims=True)
    out = np.repeat(np.repeat(a, 3, 0), 3, 1).copy()
    core = ~same(B, H) & ~same(D, F)
    pick = lambda cond, value: np.where(core & cond, value, E)
    out[0::3, 0::3] = pick(same(D, B), D)
    out[0::3, 1::3] = pick(same(D, B) & ~same(E, C) | same(B, F) & ~same(E, A), B)
    out[0::3, 2::3] = pick(same(B, F), F)
    out[1::3, 0::3] = pick(same(D, B) & ~same(E, G) | same(D, H) & ~same(E, A), D)
    out[1::3, 2::3] = pick(same(B, F) & ~same(E, I) | same(H, F) & ~same(E, C), F)
    out[2::3, 0::3] = pick(same(D, H), D)
    out[2::3, 1::3] = pick(same(D, H) & ~same(E, I) | same(H, F) & ~same(E, G), H)
    out[2::3, 2::3] = pick(same(H, F), F)
    return out


class Emblems:
    """Die Zeichen als Graubilder (hell = volle Farbe) in jeder gewünschten Größe."""

    def __init__(self, ctx):
        self.ctx, self.known = ctx, {}

    def raw(self, name: str) -> np.ndarray:
        if name == "sword":
            tone = {"#": (255, 255), "+": (205, 255)}
            return np.array([[(*(tone.get(c, (0, 0))[:1] * 3), tone.get(c, (0, 0))[1]) for c in row.ljust(14, ".")[:14]] for row in SWORD], np.uint8)
        image = Image.open(self.ctx.source(f"assets/kingdomsatwar/textures/entity/banner/{name}.png")).convert("RGBA").crop((1, 1, 21, 41))
        return np.array(image.crop(image.getbbox()))

    def sized(self, name: str, width: int, height: int) -> np.ndarray:
        """(h, w, 2): Helligkeit und Deckung, so groß, wie es in das Feld passt."""
        key = (name, width, height)
        if key not in self.known:
            raw = self.raw(name)
            big = smooth(smooth(raw)).astype(float)
            f = min(width / raw.shape[1], height / raw.shape[0])
            w, h = max(1, round(raw.shape[1] * f)), max(1, round(raw.shape[0] * f))
            shade, cover = big[..., :1] * (big[..., 3:] > 0), big[..., 3:]
            small = np.array(Image.fromarray(np.concatenate([shade, cover], 2).astype(np.uint8), "LA").resize((w, h), Image.BOX), float)
            alpha = small[..., 1] >= 118
            tone = np.where(small[..., 1] > 0, small[..., 0] / np.maximum(small[..., 1], 1) * 255, 0)
            if name == "crown":                                            # die Steine im Reif: drei dunkle Tupfen (in Java liest sich der mittlere als Kreuz)
                band, top = np.zeros_like(alpha), round(h * 0.72)
                band[top:h - 1, 1:w - 1] = True
                tone[band] = np.median(tone[band & alpha])
                alpha |= band
                size, middle = max(1, round(h / 11)), top + (h - 1 - top) // 2
                for x in (0.24, 0.5, 0.76):
                    left = round(w * x - size / 2)
                    tone[middle:middle + size, left:left + size] = 120
            self.known[key] = np.stack([np.clip(np.round(tone / 32) * 32, 96, 255) / 255, alpha.astype(float)], 2)
        return self.known[key]


def shape(name: str, w: int, h: int):
    """Teilungen und Balken als Formel: wo sie auf einem Feld dieser Größe decken – `None`, wenn es keine ist, sondern ein Zeichen."""
    yy, xx = np.mgrid[0:h, 0:w]
    u, v = (xx + 0.5) / w, (yy + 0.5) / h
    return {"stripe_downright": np.abs(u - v) < 0.17, "stripe_downleft": np.abs(1 - u - v) < 0.17, "stripe_center": np.abs(u - 0.5) < 0.17, "stripe_top": v < 0.32, "half_horizontal": v < 0.47,
            "circle": (u - 0.5) ** 2 + ((v - 0.44) * h / w) ** 2 < 0.29 ** 2, "half_vertical": u < 0.5, "stripe_middle": np.abs(v - 0.44) < 0.14,
            "chevron": np.abs(v - 0.34 - np.abs(u - 0.5) * 0.62) < 0.11, "rhombus": np.abs(u - 0.5) / 0.42 + np.abs(v - 0.44) / 0.3 < 1,
            "squares": (np.floor(u * 4) + np.floor(v * 4 * max(1, round(h / w)))) % 2 == 0}.get(name)


def paint(emblems: Emblems, coat: dict, w: int, h: int, center=None, room=None) -> np.ndarray:
    """Ein rechteckiges Feld mit dem Wappen (h, w, 3) – ohne Rand und Schatten."""
    out = np.tile(rgb(coat["field"]), (h, w, 1))
    for pattern, color in coat["layers"]:
        name, value = pattern.split(":")[1], rgb(color)
        whole = shape(name, w, h)
        if whole is not None:
            out[whole] = value
            continue
        rw, rh = room or (round(w * 0.68), round(h * 0.56))
        mark = emblems.sized(name, rw, rh)
        cx, cy = center or (w / 2, h * 0.42)
        x0, y0 = round(cx - mark.shape[1] / 2), round(cy - mark.shape[0] / 2)
        solid = np.zeros((h + 2, w + 2), bool)
        solid[y0 + 1:y0 + 1 + mark.shape[0], x0 + 1:x0 + 1 + mark.shape[1]] = mark[..., 1] > 0
        # ein dunkler Saum hebt das Zeichen vom Feld ab
        rim = (solid[:-2, 1:-1] | solid[2:, 1:-1] | solid[1:-1, :-2] | solid[1:-1, 2:]) & ~solid[1:-1, 1:-1]
        out[rim] *= 0.62
        tone = np.zeros((h, w))
        tone[y0:y0 + mark.shape[0], x0:x0 + mark.shape[1]] = mark[..., 0]
        inside = solid[1:-1, 1:-1]
        out[inside] = value * tone[inside][:, None]
    return out


def outline(w: int, h: int, straight=0.5, point=1.0) -> list:
    """Halbe Breite je Zeile eines Dreieckschilds: oben gerade, unten in einem Bogen zur Spitze."""
    rows = []
    for y in range(h):
        t = max(0.0, (y + 0.5 - h * straight) / (h * (1 - straight)))
        rows.append(max(1, round(w / 2 * (1 - t ** 1.9) ** (0.78 * point))))
    return rows


def shield(emblems: Emblems, coat: dict, w: int, h: int, rows: list, rim=2, center=None, room=None) -> np.ndarray:
    """Das Wappen in Schildform (h, w, 4): mit Rand aus Metall (oder in der Farbe des Reichs), Wölbung und Licht von links oben."""
    face = paint(emblems, coat, w, h, center, room)
    yy, xx = np.mgrid[0:h, 0:w]
    half = np.array(rows)[:, None]
    inside = np.abs(xx + 0.5 - w / 2) < half
    # Abstand zum Rand, in Bildpunkten
    depth, left = np.zeros((h, w), int), inside.copy()
    while left.any():
        depth += left
        p = np.pad(left, 1)
        left = left & p[:-2, 1:-1] & p[2:, 1:-1] & p[1:-1, :-2] & p[1:-1, 2:]
    edge = rgb(coat["border"] or "steel")
    light = 1.06 - 0.26 * ((xx + 0.5) / w - 0.35) ** 2 * 2 - 0.2 * (yy / h) ** 1.5
    seed = np.random.default_rng(7)
    face = face * light[..., None] * (1 + seed.normal(0, 0.018, (h, w)))[..., None]
    band = (depth > 0) & (depth <= rim)
    glint = np.where((xx + 0.5 < w / 2) & (yy < h * 0.6) | (yy < rim), 1.14, 0.84)
    face[band] = (edge * glint[..., None])[band]
    face[depth == 1] *= 0.8
    face[depth == rim + 1] *= 0.76                                        # der Schatten des Rands auf dem Feld
    # Niete auf dem Rand
    if rim >= 2:
        for y in range(3, h - 4, 7):
            for x in (w // 2 - rows[y] + 1, w // 2 + rows[y] - 2):
                face[y, x] = edge * 1.28
    return np.dstack([np.clip(face, 0, 255), np.where(inside, 255, 0)]).astype(np.uint8)
