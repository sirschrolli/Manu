"""Vier Schwingen, die in Java nur ein gefärbtes Elytrenbild sind, hier mit eigener Gestalt am Gerüst der Schöpferschwingen (wings.py): Sie falten sich, schlagen
und legen sich im Sturz an wie jene.

  star_wings       Federn aus Nachtblau mit violettem Rand; Sterne darin leuchten
  glitch_wings     Federn aus schwarz-magenta Bildfehlern, die Spitzen flimmern; ab und zu springt ein Büschel zur Seite
  fae_elytra       Nachtfalter: breite, blassgrüne Blütenblätter mit Augenflecken, hinten lange Zipfel
  wyvernit_glider  Flughaut zwischen Knochen, eisblau, der untere Rand ausgebuchtet

Alle Bilder sind hier gemalt, vier Bildpunkte je Einheit; was leuchtet, ist fast durchsichtig (Stoff entity_emissive_alpha)."""
import numpy as np

K = 4                         # Bildpunkte je Einheit
SHEET = (96, 32)
#: Größe am Rücken (die des Schöpfers haben 1.3)
SIZES = {"star_wings": 1.2, "glitch_wings": 1.2, "fae_elytra": 1.12, "wyvernit_glider": 1.25}
#: Die Fehlerschwingen springen: alle paar Sekunden steht ein Büschel einen Augenblick lang daneben
_jump = lambda every, long, far: f"(math.mod(query.life_time, {every}) < {long}) * {far}"  # noqa: E731
JUMPS = {"glitch_wings": {"loop": True, "bones": {
    "kaw_wing_l1": {"position": [_jump(3.7, .10, 1.4), _jump(5.3, .08, -1.1), 0]}, "kaw_wing_r1": {"position": [_jump(4.3, .09, -1.4), _jump(6.1, .10, 1.2), 0]},
    "kaw_wing_lp3": {"position": [_jump(2.9, .12, 1.8), 0, 0]}, "kaw_wing_rp2": {"position": [_jump(3.3, .11, -1.8), 0, 0]}}}}


def broad(kinds: list, inner, middle, hand, long, small) -> dict:
    """Ein Gerüst aus breiten Bahnen: je Arm die Arten der Bahnen von innen nach außen, `long` die sieben an der Hand, `small` was die Arme bedeckt."""
    fixed = [[0, x, .2, 1.3 - .08 * i, k, rz, -8, 0] for i, (x, rz, k) in enumerate(zip((.7, 2.2, 3.6, 5.8), (43.5, 36, 30, 22), inner))]
    fixed += [[1, x, .2, .95 - .08 * i, k, rz, -8, 0] for i, (x, rz, k) in enumerate(zip((.9, 2.8, 4.8), (3, -1, -6), middle))]
    fixed += [[2, x, -.2, .9 - .05 * i, k, rz, -8, 0] for i, (x, rz, k) in enumerate(zip((.6, 2.6), (-8, -28), hand))]
    fixed += [[2, .2, -.4, 1.72, hand[2], -72, -8, 0]]
    fixed += [[b, x, -.7, 2.45 - .05 * i, small, rz, -8, -7] for i, (b, x, rz) in enumerate(((0, .9, 30), (0, 2.4, 26), (0, 3.9, 21), (0, 5.4, 17), (0, 6.7, 13), (1, 1.1, 2), (1, 2.7, 0), (1, 4.3, -3), (1, 5.6, -6)))]
    fixed += [[b, x, -.3, -.05, small, rz, -8, 8] for b, x, rz in ((0, 1.6, 26), (0, 3.6, 20), (0, 5.6, 14), (1, 1.2, 2), (1, 3.2, -2), (1, 5.2, -6))]
    return {"KINDS": kinds, "FIXED": fixed, "PRIMARIES": [[x, 1.05 - .05 * i, k, a] for i, (x, k, a) in enumerate(zip((.1, .75, 1.4, 2.05, 2.7, 3.35, 3.9), long, (-10, -21, -32, -44, -56, -68, -80)))],
            "ARMS": [[7, 2, 2, 0, 20, -1, .1], [6, 2, 2, 0, 24, -1, .1], [4, 1, 1, 0, 28, -.5, .6]]}


#: Breite, Länge, Ecke im Bild (Vorder- und Rückseite liegen nebeneinander)
SKIN = [(6, 21, 20, 0), (6, 19, 32, 0), (5, 15, 44, 0), (6, 16, 54, 0), (6, 13, 66, 0), (2, 5, 78, 0), (4, 5, 82, 0)]
PETALS = [(7, 20, 20, 0), (7, 18, 34, 0), (7, 15, 48, 0), (7, 23, 62, 0), (4, 6, 76, 0), (2, 6, 84, 0)]


def tables(name: str, java: dict) -> dict:
    """Die Maße des Gerüsts; Federn wie in Java, Bahnen von hier."""
    if name == "wyvernit_glider":
        own = broad(SKIN, (4, 4, 3, 3), (3, 3, 3), (3, 3, 5), (1, 0, 0, 0, 1, 1, 2), 6)
    elif name == "fae_elytra":
        own = broad(PETALS, (3, 2, 2, 2), (1, 1, 1), (1, 0, 5), (1, 0, 0, 0, 1, 1, 2), 4)
    else:
        return java
    return {**java, **own}


# ------------------------------------------------------------------------------------------------ Bilder
def blend(a, b, t):
    """Mischt zwei Farben (oder Bilder), t von 0 bis 1."""
    t = np.clip(t, 0, 1)[..., None]
    return np.array(a, float) * (1 - t) + np.array(b, float) * t


class Canvas:
    """Farbe, Deckung und Leuchten (0 bis 1) des ganzen Bogens."""

    def __init__(self):
        size = SHEET[1] * K, SHEET[0] * K
        self.color, self.solid, self.light = np.zeros((*size, 3)), np.zeros(size, bool), np.zeros(size)

    def strip(self, kind, draw) -> None:
        """Eine Bahn, vorn und hinten: `draw(x, y, w, h, hinten)` -> Farbe, Deckung, Leuchten; x und y in Einheiten."""
        w, h, u, v = kind
        y, x = np.mgrid[0:int(h * K), 0:int(w * K)] / K + .5 / K
        for back in (0, 1):
            color, solid, light = draw(w - x if back else x, y, w, h, back)
            place = np.s_[int(v * K):int(v * K) + y.shape[0], int((u + w * back) * K):int((u + w * back) * K) + y.shape[1]]
            self.color[place], self.solid[place], self.light[place] = color * (1 if back else .9), solid, np.broadcast_to(light, y.shape)          # innen etwas dunkler

    def arms(self, low, high, light=0.0) -> None:
        """Die Arme: weich gemustert, unter den Bahnen kaum zu sehen."""
        y, x = np.mgrid[0:12 * K, 0:18 * K] / K
        place = np.s_[20 * K:32 * K, 0:18 * K]
        self.color[place] = blend(low, high, .5 + .35 * np.sin(x * 2.1) * np.cos(y * 3.3))
        self.solid[place], self.light[place] = True, light

    def images(self) -> tuple:
        """(Bild mit Leuchten, Bild ohne)"""
        rgb = np.clip(self.color, 0, 255)
        lit = np.dstack([rgb, np.where(self.solid, np.maximum(255 * (1 - self.light * .97), 3), 0)])
        plain = np.dstack([rgb, np.where(self.solid, 255, 0)])
        return tuple(np.where(self.solid[..., None], a, 0).round().astype(np.uint8) for a in (lit, plain))


def skin(canvas: Canvas) -> None:
    """Flughaut: vorn an jeder Bahn ein Knochen, dahinter die Haut mit feinen Adern, unten ausgebuchtet."""
    deep, pale, bone, shade = (52, 92, 134), (142, 188, 222), (226, 238, 246), (150, 176, 198)
    canvas.arms(shade, bone)

    def draw(x, y, w, h, back):
        x, t = w - x, y / h          # der Knochen liegt an der Seite, die von hinten frei bleibt
        color = blend(deep, pale, .15 + .75 * t + .12 * np.sin(x * 1.7 + y * .5))
        vein = np.abs(np.sin(x * 1.15 - y * .42)) < .10 + .05 * (1 - t)
        color = np.where(vein[..., None], color * .74, color)
        middle, thick = w * .30, .62 * (1 - .55 * t)
        ridge = np.abs(x - middle) < thick
        color = np.where(ridge[..., None], blend(shade, bone, 1 - np.abs(x - middle) / thick), color)
        away = np.clip(np.abs(x - middle) / (w - middle), 0, 1)
        rim = h * (1 - .20 * np.sin(np.minimum(away * 1.25, 1) * np.pi / 2) ** .8)          # die Haut hängt zwischen den Knochen durch
        rim = np.where(x < middle, h * (1 - .16 * (middle - x) / middle), rim)
        solid = (y < rim) | ridge & (y < h - .1)
        color = np.where(((rim - y < .55) & ~ridge)[..., None], blend(pale, (206, 232, 248), np.ones_like(x)), color)
        return color, solid, np.zeros_like(x)
    for kind in SKIN[:5]:
        canvas.strip(kind, draw)
    canvas.strip(SKIN[5], lambda x, y, w, h, back: (blend(bone, (120, 140, 160), y / h), np.abs(x - w / 2) < (w / 2) * (1 - y / h) ** .7 + .12, np.zeros_like(x)))
    canvas.strip(SKIN[6], lambda x, y, w, h, back: (blend((104, 146, 184), (190, 218, 238), .5 + .5 * np.cos(np.hypot(x - w / 2, y % 1.7 - .2) * 3)),
                                                    np.abs(x - w / 2) < (w / 2 - .1) * np.sqrt(np.clip(1.02 - (y / h) ** 3, 0, 1)), np.zeros_like(x)))


def petals(canvas: Canvas) -> None:
    """Nachtfalter: blassgrün, zum Ansatz violett, Augenflecken und Tropfen am Saum leuchten."""
    leaf, light, dusk, gold, rose = (88, 184, 152), (206, 250, 224), (112, 66, 158), (255, 214, 110), (255, 122, 172)
    canvas.arms((86, 50, 124), dusk)

    def petal(eye, tail=False):
        def draw(x, y, w, h, back):
            t, side = y / h, (x - w / 2) / (w / 2)
            wide = np.sin(np.clip(t * 1.06, 0, 1) ** .62 * np.pi) ** .55 if not tail else np.where(t < .55, np.sin(np.clip(t / .55 * .86, 0, 1) ** .62 * np.pi) ** .5, .30 - .16 * t + .10 * np.sin(t * 9))
            wide = np.maximum(wide, np.where(t < .3, .72, 0)) * (.97 + .03 * np.sin(y * 2.4))
            solid = np.abs(side - (np.sin((t - .5) * 5) * .22 if tail else 0) * (t > .5)) < wide
            color = blend(leaf, light, .25 + .55 * t + .20 * np.cos(side * 5))
            color = np.where((np.abs(np.sin(side * 7 + t * 2)) < .16)[..., None], color * .86, color)          # Adern
            color = blend(color, dusk, np.clip(1 - t * 5.2, 0, 1))
            edge = wide - np.abs(side)
            color = np.where((edge < .13)[..., None], blend(dusk, (182, 128, 220), t), color)
            glow = np.zeros_like(x)
            if eye:
                r = np.hypot(x - w * .5, (y - h * eye) * .8)
                for radius, tone, shine in ((1.75, dusk, 0), (1.35, gold, .35), (.85, rose, .55), (.38, (255, 246, 214), .9)):
                    color, glow = np.where((r < radius)[..., None], np.array(tone, float), color), np.where(r < radius, shine, glow)
            drops = (np.hypot((x % 1.75) - .87, y - h * .93) < .30) & (edge > .1)
            return np.where(drops[..., None], np.array((236, 255, 220.0)), color), solid, np.where(drops, .85, glow) * solid
        return draw
    for kind, eye, tail in zip(PETALS[:4], (.62, .55, 0, .30), (False, False, False, True)):
        canvas.strip(kind, petal(eye, tail))
    canvas.strip(PETALS[4], lambda x, y, w, h, back: (blend(dusk, (176, 128, 214), y / h), np.abs(x - w / 2) < (w / 2) * np.sin(np.clip(y / h * .9 + .1, 0, 1) * np.pi) ** .5, np.zeros_like(x)))
    canvas.strip(PETALS[5], lambda x, y, w, h, back: (blend(dusk, gold, (y / h) ** 2), np.abs(x - w / 2) < .5 + .4 * (y / h > .78), np.where(y / h > .78, .7, 0)))


def feathers(name: str, java: np.ndarray, kinds: list) -> tuple:
    """Die Federn des Schöpfers neu gefärbt: Hell und Dunkel bleiben, die goldenen Spitzen werden zu Licht."""
    canvas = Canvas()
    grid = java[:SHEET[1] * K, :SHEET[0] * K].astype(int)          # oben links liegen Federn und Arme, der Rest gehört zu Rad und Heiligenschein
    solid = grid[..., 3] > 0
    tone = grid[..., :3].mean(-1)
    shade = np.clip((tone - 175) / 75, 0, 1)
    gold = np.clip((grid[..., 0] - grid[..., 2] - 30) / 90, 0, 1) * solid          # 0 bis 1: wie sehr Spitze
    y, x = np.mgrid[0:solid.shape[0], 0:solid.shape[1]]
    along, across = np.zeros(solid.shape), x.copy()          # wie weit unten an seiner Feder; Spalte darauf, hinten gespiegelt: So liegt vorn und hinten dasselbe an einer Stelle
    for w, h, u, v in kinds:
        area = np.s_[int(v * K):int((v + h) * K), int(u * K):int((u + 2 * w) * K)]
        along[area] = (y[area] - v * K) / (h * K)
        across[area] = np.minimum(x[area] - u * K, 2 * w * K - 1 - (x[area] - u * K))
    rng = np.random.default_rng(7)
    if name == "star_wings":
        color = blend((14, 14, 52), (72, 62, 150), .15 + .55 * shade + .35 * along)
        rim = solid & ~(np.roll(solid, 1, 1) & np.roll(solid, -1, 1) & np.roll(solid, -1, 0))
        color = np.where(rim[..., None], blend((60, 44, 128), (150, 112, 226), along), color)
        color = blend(color, (190, 226, 255), gold)
        light = .85 * gold
        for size, share, glow in ((1, .012, .7), (2, .010, .95)):          # kleine und große Sterne
            spots = np.repeat(np.repeat(rng.random((solid.shape[0] // size + 1, solid.shape[1] // size + 1)) < share, size, 0), size, 1)[:solid.shape[0], :solid.shape[1]]
            spots &= solid & (gold < .2)
            color, light = np.where(spots[..., None], (236, 240, 255.0), color), np.where(spots, glow, light)
    else:
        field = ((across // 6 + y // 8) % 2).astype(bool)          # zwei Spalten je Feder: das Muster eines fehlenden Bilds
        color = np.where(field[..., None], blend((150, 0, 132), (255, 36, 224), .2 + .8 * shade), blend((8, 5, 16), (46, 30, 64), shade))
        shift = rng.random(solid.shape[0] // 2 + 1)[y // 2] < .05          # einzelne Zeilen reißen auf
        color = np.where(shift[..., None], np.roll(color, 5, 1), color)
        line = shift & (rng.random(solid.shape) < .5)
        color, light = np.where(line[..., None], (96, 240, 255.0), color), np.where(line, .7, .25 * field)
        color, light = blend(color, (110, 246, 255), gold), np.maximum(light, .9 * gold)
    canvas.color, canvas.solid, canvas.light = color, solid & (y < 32 * K) & (x < 42 * K), light
    return canvas.images()


def twin(image: np.ndarray, kinds: list) -> np.ndarray:
    """Jede Bahn innen wie außen. Schimmert etwas Verzaubertes, zeichnet das Spiel beide Seiten, und die liegen genau aufeinander: Verschiedene Bilder flimmerten."""
    out = image.copy()
    for w, h, u, v in kinds:
        rows = np.s_[int(v * K):int((v + h) * K)]
        out[rows, int(u * K):int((u + w) * K)] = out[rows, int((u + w) * K):int((u + 2 * w) * K)][:, ::-1]
    return out


def paint(name: str, java: np.ndarray, kinds: list) -> tuple:
    """(Bild mit Leuchten, Bild ohne); `java`: der Bogen des Schöpfers."""
    if name in ("star_wings", "glitch_wings"):
        lit, plain = feathers(name, java, kinds)
    else:
        canvas = Canvas()
        (skin if name == "wyvernit_glider" else petals)(canvas)
        lit, plain = canvas.images()
    return lit, twin(plain, kinds)
