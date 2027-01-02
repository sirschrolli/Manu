"""
Der Film der Bewegungen (Vorschau, ohne Spiel): ``python3 -m entitygen.zombies.film ZIEL.mp4`` aus dem Ordner tools. Dieselben Bewegungen und Bilder wie im
Spiel, gezeichnet mit der Schaubühne; Galle, fliegender Arm und die Hände aus dem Boden sind hier nur angedeutet.
"""
from __future__ import annotations

import math
import multiprocessing
import subprocess
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

from ..geometry import Model
from ..stage import Mesh, Stage, _floor_texture, euler
from . import body, clips
from .moves import RATE, qslerp
from .rig import matrix, quat
from .twitch import apply

W, H, FPS = 1280, 720, 25
STEP = 20.0 / FPS                            # Ticks je Bild

CLIPS = {c.name: c for c in clips.clips()}
POSES: dict = {}


def pose_at(name: str, t: float) -> dict:
    """Die Haltung einer Bewegung zum Zeitpunkt t (Ticks), zwischen zwei Bildern gemischt."""
    if name not in POSES:
        out = []
        for p in CLIPS[name].poses():
            p.pop("_world", None)
            out.append({b: (quat(r), np.zeros(3) if o is None else np.asarray(o, dtype=float), o is None) for b, (r, o) in p.items()})
        POSES[name] = out
    frames, loop = POSES[name], CLIPS[name].loop
    f = t * RATE
    if loop:
        f %= len(frames)
        i, j = int(f), (int(f) + 1) % len(frames)
    else:
        f = min(max(f, 0.0), len(frames) - 1.0)
        i = min(int(f), len(frames) - 1)
        j = min(i + 1, len(frames) - 1)
    return mix(frames[i], frames[j], f - int(f))


ADVANCE: dict = {}


def advance(name: str):
    if name not in ADVANCE:
        track = [float(s["adv"][0]) for s in CLIPS[name].states()]
        ADVANCE[name] = track if max(track) > 0.01 else None
    return ADVANCE[name]


def mix(a: dict, b: dict, k: float) -> dict:
    return {n: (qslerp(a[n][0], b[n][0], k), a[n][1] * (1 - k) + b[n][1] * k, a[n][2] and b[n][2]) for n in a}


class Actor:
    """Einer, der nacheinander etwas tut: ``acts`` = [(Beginn in Ticks, Bewegung, Tempo)]; dazwischen mischt er weich."""

    def __init__(self, look: str, acts: list, at=(0.0, 0.0), yaw: float = 0.0, lost=(), seed: int = 1, scale: float = 1.0, walk=None, flash=()):
        self.look, self.acts, self.at, self.yaw, self.lost, self.seed, self.scale, self.walk, self.flash = look, acts, at, yaw, lost, seed, scale, walk, flash

    def pose(self, t: float) -> dict:
        now = [a for a in self.acts if a[0] <= t]
        s, name, speed = now[-1]
        p = pose_at(name, (t - s) * speed)
        fade = 4.0
        if len(now) > 1 and t - s < fade:
            s0, n0, v0 = now[-2]
            u = (t - s) / fade
            p = mix(pose_at(n0, (t - s0) * v0), p, u * u * (3 - 2 * u))
        out = {n: (matrix(q), None if still else o) for n, (q, o, still) in p.items()}
        return out if name.startswith("tod") else apply(out, t, self.seed)

    def place(self, t: float):
        x, z = self.at
        if self.walk:
            v, until = self.walk
            d = v * min(t, until)
            a = math.radians(self.yaw)
            x, z = x - math.sin(a) * d, z - math.cos(a) * d
        # Bewegungen, die ihn vorwärts tragen (umwerfen)
        ahead = 0.0
        for i, (s, name, speed) in enumerate(self.acts):
            if s <= t and advance(name) is not None:
                until = self.acts[i + 1][0] if i + 1 < len(self.acts) else t
                track = advance(name)
                ahead += track[min(len(track) - 1, int((min(t, until) - s) * speed * RATE))]
        a = math.radians(self.yaw)
        return x - math.sin(a) * ahead, z - math.cos(a) * ahead

    def missing(self, t: float):
        return tuple(part for part, since in self.lost if t >= since)

    def tint(self, t: float):
        return (1.25, 0.55, 0.5) if any(0 <= t - f < 5 for f in self.flash) else (1.0, 1.0, 1.0)


# ------------------------------------------------------------------ Kleinkram
def box(st: Stage, center, size, color, rot=None, light=1.0):
    """Ein einfarbiger Quader."""
    m = np.eye(3) if rot is None else rot
    h = np.asarray(size, dtype=float) / 2
    faces = [((0, 0, -1), ((-1, -1, -1), (1, -1, -1), (1, 1, -1), (-1, 1, -1)), 0.82), ((0, 0, 1), ((1, -1, 1), (-1, -1, 1), (-1, 1, 1), (1, 1, 1)), 0.7),
             ((-1, 0, 0), ((-1, -1, 1), (-1, -1, -1), (-1, 1, -1), (-1, 1, 1)), 0.62), ((1, 0, 0), ((1, -1, -1), (1, -1, 1), (1, 1, 1), (1, 1, -1)), 0.62),
             ((0, -1, 0), ((-1, -1, 1), (1, -1, 1), (1, -1, -1), (-1, -1, -1)), 1.0)]
    tex = np.zeros((2, 2, 4), np.uint8)
    tex[..., :3], tex[..., 3] = color, 255
    co = np.array([[np.asarray(center) + m @ (np.array(c) * h) for c in f[1]] for f in faces])
    st._emit(co, np.zeros((len(faces), 4, 2)) + 0.5, np.array([[f[2] * light] * 3 for f in faces]), tex, None)


def limb_mesh(side: str = "l") -> Mesh:
    """Ein abgerissener Arm (um seine Mitte drehbar)."""
    old = body.undead.build()
    old.pack()
    arm = old.bones["left_arm" if side == "l" else "right_arm"].cubes[0]
    m = Model("arm", 128, 96)
    m.bone("glied", pivot=(0, 0, 0))
    m.cube("glied", (-2, -6, -2), (4, 12, 4)).uv = arm.uv
    m.cube("glied", (-1.5, -6.5, -1.5), (3, 1, 3)).uv = (0, body.FLESH_V + 8)
    m.cube("glied", (-0.5, -8.0, -0.5), (1, 2, 1)).uv = (20, body.FLESH_V)
    return Mesh(m)


def head_mesh() -> Mesh:
    old = body.undead.build()
    old.pack()
    m = Model("kopf", 128, 96)
    m.bone("glied", pivot=(0, 0, 0))
    m.cube("glied", (-4, -4, -4), (8, 8, 8)).uv = old.bones["head"].cubes[0].uv
    m.cube("glied", (-4, -4, -4), (8, 8, 8), inflate=0.5).uv = old.bones["hat"].cubes[0].uv
    return Mesh(m)


def dummy_mesh() -> tuple[Mesh, Image.Image]:
    """Eine Übungspuppe aus Sackleinen und Stroh."""
    m = Model("puppe", 64, 64)
    m.bone("puppe", pivot=(0, 24, 0))
    for origin, size in (((-1, -10, -1), (2, 10, 2)), ((-4.5, -21, -3), (9, 12, 6)), ((-3, -28, -3), (6, 6, 6)), ((-2, -22, -2), (4, 2, 4))):
        m.cube("puppe", origin, size)
    m.pack()
    rng = np.random.default_rng(2)
    a = np.zeros((64, 64, 4), np.uint8)
    base = np.array([176, 148, 98]) + rng.integers(-22, 16, (64, 64, 1)) + rng.integers(-6, 6, (64, 64, 3))
    a[..., :3], a[..., 3] = np.clip(base, 0, 255), 255
    return Mesh(m), Image.fromarray(a, "RGBA")


ME = body.mesh()
TEX = {v: body.texture(v) for v in ("zombie_bauer", "zombie_soeldner", "zombie_moench", "husk_mumie", "husk_wuestling", "drowned_matrose", "drowned_fischer")}
ARM, HEAD = limb_mesh(), head_mesh()
DUMMY, DUMMY_TEX = dummy_mesh()
FLOOR = _floor_texture(n=1024)


class Scene:
    def __init__(self, title: str, text: str, ticks: float, actors: list, cam, extra=None, roll: float = 0.0):
        """``cam(t)`` → (yaw, pitch, Abstand, Ziel); ``extra(st, t)`` zeichnet Beiwerk und gibt schattenwerfende Flächen zurück; ``roll``: so schnell läuft der Boden mit."""
        self.title, self.text, self.ticks, self.actors, self.cam, self.extra, self.roll = title, text, ticks, actors, cam, extra, roll

    def draw(self, t: float) -> Image.Image:
        st = Stage(W, H, ss=1 if False else 2)
        yaw, pitch, dist, target = self.cam(t)
        st.camera(yaw=yaw, pitch=pitch, dist=dist, target=target, fov=32)
        shadows, jobs = [], []
        for a in self.actors:
            p, at, hid = a.pose(t), a.place(t), body.hidden(a.missing(t))
            shadows.append(st.place(ME, p, at, a.yaw, a.scale, hid)[0])
            jobs.append((a, p, at, hid))
        late = self.extra(st, t) if self.extra else ([], lambda: None)
        shadows += late[0]
        tex = FLOOR if not self.roll else np.roll(FLOOR, int(round(self.roll * t * FLOOR.shape[0] / (SIZE * 16.0))), axis=0)
        st.floor(size=SIZE, shadows=np.concatenate(shadows) if shadows else (), tex=tex)
        for a, p, at, hid in jobs:
            img, glow = TEX[a.look]
            st.draw(ME, img, glow, p, at, a.yaw, a.scale, hid, tint=a.tint(t))
        late[1]()
        im = st.image()
        d = ImageDraw.Draw(im, "RGBA")
        k = min(1.0, t / 6.0, (self.ticks - t) / 5.0)
        d.rectangle((0, H - 96, W, H), fill=(10, 12, 16, int(170 * k)))
        d.text((44, H - 88), self.title, font=BIG, fill=(255, 226, 160, int(255 * k)))
        d.text((44, H - 42), self.text, font=SMALL, fill=(226, 230, 236, int(255 * k)))
        fade = min(1.0, t / 4.0, (self.ticks - t) / 4.0)
        return im if fade >= 1 else Image.blend(Image.new("RGB", im.size, (14, 16, 20)), im, max(0.0, fade))


SIZE = 18.0


def _font(size: int, bold: bool = True):
    for name in ("DejaVuSans-Bold.ttf" if bold else "DejaVuSans.ttf",):
        try:
            return ImageFont.truetype(f"/usr/share/fonts/truetype/dejavu/{name}", size)
        except OSError:
            continue
    return ImageFont.load_default(size)


BIG, SMALL = _font(36), _font(24, False)


def still(yaw, pitch, dist, target):
    return lambda t: (yaw, pitch, dist, target)


def orbit(y0, y1, ticks, pitch, dist, target):
    return lambda t: (y0 + (y1 - y0) * t / ticks, pitch, dist, target)


def draw_limb(st, mesh, tex, center, rot):
    pose = {"glied": (rot, np.asarray(center, dtype=float))}
    st.draw(mesh, tex, None, pose)


def limb_shadow(st, mesh, center, rot):
    return st.place(mesh, {"glied": (rot, np.asarray(center, dtype=float))})[0]


# ------------------------------------------------------------------ Beiwerk der Szenen
def scene_topple():
    def extra(st, t):
        u = max(0.0, t - 29.0)
        a = 88 * min(1.0, (u / 6.0) ** 1.7) if u > 0 else 0.0
        pose = {"puppe": (euler(a, 0, 0), None)}
        at = (0.0, -34.0)
        return [st.place(DUMMY, pose, at, 0)[0]], lambda: st.draw(DUMMY, DUMMY_TEX, None, pose, at, 0)
    return extra


DROPS = np.random.default_rng(4).random((90, 6))


def scene_bile(start: float, at, yaw: float = 0.0):
    def extra(st, t):
        def paint():
            mouth = np.array([at[0], 3.6, at[1] - 9.5])
            n = 0
            for d in DROPS:
                born = start + d[0] * 11.5
                age = t - born
                if age < 0:
                    continue
                v = np.array([(d[1] - 0.5) * 1.3, -0.35 + d[2] * 0.35, -2.5 - d[3] * 1.5])
                p = mouth + v * age + np.array([0, 0.13 * age * age, 0])
                if p[1] < 23.4:
                    s = 0.9 + d[4] * 1.3
                    box(st, p, (s, s, s), (100 + int(34 * d[5]), 122 + int(26 * d[1]), 30), euler(age * 40, age * 60 * d[2], 0))
                else:
                    n += 1
            if n:
                r = 2.0 + 13.0 * min(1.0, n / 70.0) ** 0.6
                k = 9
                for i in range(-k, k + 1):
                    for j in range(-k, k + 1):
                        q = math.hypot(i, j) / k + 0.22 * math.sin(i * 1.7 + j * 2.3)
                        if q < 0.86:
                            tone = 0.9 + 0.12 * math.sin(i * 3.1 + j * 1.3 + t * 0.2)
                            box(st, (at[0] + i * r / k, 23.86 - 0.05 * ((i + j) % 2), at[1] - 44 + j * r / k), (r / k * 1.02, 0.2, r / k * 1.02), (int(84 * tone), int(104 * tone), int(26 * tone)))
        return [], paint
    return extra


def held(actor: Actor, t: float):
    """Wo der abgerissene Arm in der rechten Hand liegt."""
    from ..stage import world
    tf = world(ME.model, actor.pose(t))
    r, p = tf["forearm_r"]
    grip = p + r @ np.array([0, 5.0, 0])
    rot = r @ euler(-78, 0, 0)
    return grip + rot @ np.array([0, 3.2, 0]), rot


def scene_arm(actor: Actor, tex):
    def extra(st, t):
        u = t - 10.0
        if 15 <= u < 30:
            c, r = held(actor, t)
        elif u >= 30:
            c0, r0 = held(actor, 10 + 29.9)
            a = u - 30
            c = c0 + np.array([-0.1 * a, 0.10 * a * a - 0.55 * a, -5.0 * a])
            r = euler(-62 * a, 0, 14) @ r0
            if c[1] > 21.8 or c[2] < -96:
                a = min(a, 14)
                c = c0 + np.array([-0.1 * a, 0, -5.0 * a])
                c[1], r = 21.9, euler(88, 24, 0)
        else:
            return [], lambda: None
        return [limb_shadow(st, ARM, c, r)], lambda: draw_limb(st, ARM, tex, c, r)
    return extra


def scene_hands(at):
    spots = [(-9, -6, 20, 0), (8, -8, -30, 2), (-3, 9, 60, 1), (9, 6, -70, 3), (-11, 3, 100, 2)]

    def extra(st, t):
        jobs = [(DUMMY, DUMMY_TEX, None)]
        out, paints = [st.place(DUMMY, None, at, 0)[0]], [lambda: st.draw(DUMMY, DUMMY_TEX, None, None, at, 0)]
        for i, (x, z, yaw, delay) in enumerate(spots):
            a = t - 10 - 22 - delay
            if a <= 0:
                continue
            up = min(1.0, a / 5.0)
            up = 1 - (1 - up) ** 3
            down = max(0.0, (a - 34) / 8)
            grab = min(1.0, max(0.0, (a - 4) / 6))
            sway = math.sin(a * 0.9 + i) * 7
            dx, dz = -x, -z
            lean = euler(0, math.degrees(math.atan2(-dx, -dz)), 0) @ euler(180 + 26 * grab + sway * 0.6, 0, sway)
            c = np.array([at[0] + x, 31.5 - 12.0 * (up - down), at[1] + z]) + np.array([dx, 0, dz]) * 0.22 * grab
            paints.append(lambda c=c, r=lean: draw_limb(st, ARM, TEX["zombie_bauer"][0], c, r))
            if a < 14:
                rng = np.random.default_rng(i)
                for q in rng.random((9, 4)):
                    b = np.array([(q[0] - 0.5) * 1.5, -1.6 - q[1] * 1.4, (q[2] - 0.5) * 1.5])
                    pos = np.array([at[0] + x, 23.4, at[1] + z]) + b * a + np.array([0, 0.16 * a * a, 0])
                    if pos[1] < 23.6:
                        paints.append(lambda pos=pos, q=q: box(st, pos, (1.2 + q[3],) * 3, (92, 68, 46), euler(a * 30, a * 44, 0)))
        return out, lambda: [p() for p in paints]
    return extra


def scene_loose(jobs):
    """Abgefallene Teile: [(Netz, Bild, Beginn, Ort, Geschwindigkeit, Drehung, Ruhelage, Höhe am Boden)]"""
    def extra(st, t):
        out, paints = [], []
        for mesh, tex, start, at, v, spin, rest, low in jobs:
            a = t - start
            if a < 0:
                continue
            c = np.array(at, dtype=float) + np.array(v, dtype=float) * a + np.array([0, 0.16 * a * a, 0])
            r = euler(*(np.array(spin) * a))
            if c[1] >= low:
                hit = (-v[1] + math.sqrt(v[1] ** 2 + 0.64 * (low - at[1]))) / 0.32
                c = np.array(at, dtype=float) + np.array(v, dtype=float) * hit
                c[1], r = low, euler(*rest)
            out.append(limb_shadow(st, mesh, c, r))
            paints.append(lambda m=mesh, x=tex, c=c, r=r: draw_limb(st, m, x, c, r))
        return out, lambda: [p() for p in paints]
    return extra


def scenes() -> list[Scene]:
    v = 22 / 18                                                                  # so weit kommt er je Tick
    walk = [Actor("zombie_bauer", [(-7, "geht", 1.0)], (-39, 6), seed=3), Actor("zombie_soeldner", [(-2, "geht_l", 1.0)], (-13, -6), seed=8),
            Actor("husk_mumie", [(-12, "geht", 1.0)], (13, 6), seed=13), Actor("drowned_matrose", [(-15, "geht_l", 1.0)], (39, -4), seed=21)]
    out = [Scene("Der neue Gang", "Ein Bein schleift nach, und immer wieder zuckt etwas", 104, walk, orbit(6, 24, 104, 10, 8.0, (0, 10, 0)), roll=v),
           Scene("Der neue Gang", "Von der Seite: Das gesunde Bein tritt vor, das kranke scharrt hinterher", 100, [Actor("zombie_soeldner", [(-7, "geht", 1.0)], (0, 0), seed=3)],
                 orbit(80, 66, 100, 7, 4.6, (0, 12, 0)), roll=v)]
    hit = [Actor("zombie_soeldner", [(-40, "steht", 1), (8, "hieb", 1), (28, "hieb_l", 1), (50, "doppelhieb", 1), (76, "steht", 1), (92, "biss", 1), (113, "steht", 1)], (-20, 0), 8, seed=2),
           Actor("husk_wuestling", [(-10, "steht2", 1), (20, "doppelhieb", 1), (46, "biss", 1), (68, "steht2", 1), (80, "hieb", 1), (99, "hieb_l", 1), (117, "steht2", 1)], (2, 0), 0, seed=4),
           Actor("drowned_fischer", [(-70, "steht", 1), (2, "biss", 1), (23, "steht", 1), (36, "hieb_l", 1), (56, "steht", 1), (64, "doppelhieb", 1), (92, "steht", 1), (104, "hieb", 1)], (24, 0), -8, seed=6)]
    out.append(Scene("Schlagen und beißen", "Weit ausholen, beide Arme nieder oder mit den Zähnen", 124, hit, still(18, 8, 6.4, (2, 9, 0))))
    out.append(Scene("Umwerfen", "Er bäumt sich auf und lässt sich mit dem ganzen Körper auf dich fallen", 92, [Actor("zombie_soeldner", [(-20, "steht", 1), (10, "umwerfen", 1), (69, "steht", 1)], (0, 8), seed=2)],
                     still(62, 9, 6.6, (0, 11, -16)), scene_topple()))
    out.append(Scene("Galle spucken", "Er würgt, dann bleibt eine faulige Pfütze liegen, in der du langsam wirst", 86, [Actor("zombie_bauer", [(-20, "steht", 1), (10, "galle", 1), (54, "steht", 1)], (0, 14), seed=9)],
                     still(58, 11, 6.6, (0, 11, -14)), scene_bile(10 + CLIPS["galle"].marks["spit"][0], (0, 14))))
    thrower = Actor("zombie_bauer", [(-20, "steht", 1), (10, "armwurf", 1), (56, "steht", 1)], (0, 0), lost=(("arm_l", 25),), seed=12)
    out.append(Scene("Arm abreißen und werfen", "Danach hat er nur noch einen", 84, [thrower], still(38, 8, 5.6, (0, 10, -8)), scene_arm(thrower, TEX["zombie_bauer"][0])))
    out.append(Scene("Hände aus dem Boden", "Er rammt die Arme in die Erde, und unter dir greift etwas nach deinen Füßen", 92,
                     [Actor("zombie_moench", [(-20, "steht", 1), (10, "erdhaende", 1), (69, "steht", 1)], (0, 26), seed=15)], still(56, 12, 7.4, (0, 13, -6)), scene_hands((0, -34))))
    horde = [Actor("husk_wuestling", [(-20, "steht", 1), (8, "horde", 1), (59, "steht", 1)], (0, -12), 6, seed=7)]
    for i, (look, x, z, yaw) in enumerate((("zombie_bauer", -30, 70, 0), ("zombie_moench", 32, 78, 0), ("drowned_matrose", -52, 96, -4), ("zombie_soeldner", 54, 92, 4))):
        horde.append(Actor(look, [(-9 - 5 * i, "geht" if i % 2 else "geht_l", 1.0)], (x, z), yaw, seed=30 + i, walk=(v, 999)))
    out.append(Scene("Die Horde rufen", "Sein Stöhnen lockt alle Zombies der Umgebung an", 104, horde, still(10, 13, 9.4, (0, 10, 4))))
    f = 30
    hits = [Actor("zombie_bauer", [(-30, "steht", 1), (10, "taumelt_vorn", 1), (28, "steht", 1), (58, "arm_ab_l", 1), (74, "steht", 1)], (-20, 0), 20, lost=(("arm_l", 58),), seed=2, flash=(10, 58)),
            Actor("husk_mumie", [(-10, "steht2", 1), (22, "taumelt_rechts", 1), (40, "steht2", 1), (72, "taumelt_vorn", 1), (90, "steht2", 1)], (2, 0), 0, seed=4, flash=(22, 72)),
            Actor("drowned_matrose", [(-60, "steht", 1), (34, "taumelt_hinten", 1), (52, "steht", 1), (82, "taumelt_links", 1), (100, "steht", 1)], (24, 0), -20, seed=6, flash=(34, 82))]
    out.append(Scene("Treffer", "Er taumelt, stolpert oder knickt weg, und manchmal fällt ein Arm ab", 108, hits, still(14, 8, 6.4, (2, 9, 0)),
                     scene_loose([(ARM, TEX["zombie_bauer"][0], 58, (-13, 8, -1), (0.75, -1.0, -0.5), (31, 12, 20), (90, 40, 0), 21.9)])))
    crawler = Actor("zombie_bauer", [(-20, "steht", 1), (10, "beine_ab", 1), (34, "kriecht", 1.0), (92, "kriecht_hieb", 1), (108, "kriecht", 1.0)], (0, 20), 0, lost=(("legs", 12),), seed=11, flash=(10,))
    base = crawler.place

    def creep(t):
        go = 19 / 26 * (max(0.0, min(t, 92) - 34) + max(0.0, t - 108))
        return base(t)[0], base(t)[1] - go
    crawler.place = creep
    leg = TEX["zombie_bauer"][0]
    out.append(Scene("Weiterkriechen", "Ohne Beine zieht er sich an den Händen weiter", 134, [crawler], lambda t: (52, 10, 5.4, (0, 14, creep(t)[1] - 8)),
                     scene_loose([(ARM, leg, 12, (-3, 16, 18), (-0.7, -0.5, 0.5), (12, 20, 24), (90, -30, 0), 21.9), (ARM, leg, 12, (3, 16, 22), (0.6, -0.7, 0.8), (-14, 10, -22), (90, 50, 0), 21.9)])))
    deaths = []
    for i, (look, name, seed) in enumerate((("zombie_soeldner", "tod_vorn", 2), ("drowned_fischer", "tod_knie", 3), ("zombie_bauer", "tod_kopf", 4), ("husk_mumie", "tod_dreh", 5), ("zombie_moench", "tod_hinten", 6))):
        s = 10 + i * 15
        deaths.append(Actor(look, [(-30 - 9 * i, "steht", 1), (s, name, 1)], (-72 + 36 * i, 0), 0, lost=(("head", s + 2),) if name == "tod_kopf" else (), seed=seed, flash=(s,)))
    out.append(Scene("Verschiedene Tode", "Vornüber, auf die Knie, ohne Kopf, im Fallen gedreht oder rücklings", 128, deaths, still(8, 15, 12.4, (0, 14, 0)),
                     scene_loose([(HEAD, TEX["zombie_bauer"][0], 42, (0, -3, 0), (0.55, -0.9, -0.9), (24, 6, 17), (86, 30, 0), 20.0)])))
    return out


SCENES = scenes()


def frame(job) -> bytes:
    s, i = job
    return SCENES[s].draw(i * STEP).tobytes()


def main(target: str, only: str = "", sheet: bool = False):
    jobs = [(s, i) for s, sc in enumerate(SCENES) if not only or str(s) in only.split(",") for i in range(int(sc.ticks / STEP))]
    if sheet:                                                                    # nur ein Bild alle zwanzig Ticks, als Bogen
        jobs = [j for j in jobs if j[1] % 20 == 10]
    with multiprocessing.get_context("fork").Pool(2) as pool:
        if sheet:
            w = 5
            tiles = [Image.frombytes("RGB", (W, H), b).resize((W // 3, H // 3), Image.LANCZOS) for b in pool.imap(frame, jobs, chunksize=2)]
            out = Image.new("RGB", (W // 3 * w, H // 3 * math.ceil(len(tiles) / w)))
            for i, im in enumerate(tiles):
                out.paste(im, (i % w * (W // 3), i // w * (H // 3)))
            out.save(target)
            return
        ff = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-c:v", "libx264", "-pix_fmt", "yuv420p",
                               "-crf", "20", "-preset", "medium", "-movflags", "+faststart", target], stdin=subprocess.PIPE)
        for b in pool.imap(frame, jobs, chunksize=4):
            ff.stdin.write(b)
        ff.stdin.close()
        ff.wait()


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2] if len(sys.argv) > 2 else "", len(sys.argv) > 3)
