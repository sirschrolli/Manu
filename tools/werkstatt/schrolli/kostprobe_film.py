# Die Kostprobe vom 1.1.2027 (neuer Entwurf von Schrolli dem Schöpfer). Modell: tools/entitygen/rulers/schrolli.py, Ansicht: kostprobe_schau.py.
"""film.py ZIELORDNER VON BIS [SCHRITT] – rechnet die Bilder VON…BIS der Kostprobe (24 je Sekunde)."""
import importlib.util
import math
import sys
from pathlib import Path

sys.path.insert(0, '/home/claude/manu')
sys.dont_write_bytecode = True
import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont
import tools.entitygen.rulers.rig as rig
import tools.entitygen.stage as stage
stage._SRC = Path('/tmp/vs/schrolli/render.c')                          # (native/render.c, nur mit 1 - ga statt 1 - ga * 0.5 und weichem Rand bei blend)
from tools.entitygen.stage import Mesh, Stage, euler, world
from tools.entitygen.rulers.moves import Clip

MODUL = next((a.split('=')[1] for a in sys.argv if a.startswith('modul=')), 'schrolli6')
spec = importlib.util.spec_from_file_location("tools.entitygen.rulers.schrolli", f"/tmp/vs/schrolli/{MODUL}.py")
S = importlib.util.module_from_spec(spec)
sys.modules["tools.entitygen.rulers.schrolli"] = S
spec.loader.exec_module(S)
R = rig.Rig
FPS = 24
W, H = 1280, 720

m = S.build()
m.pack()
m.resolve_coplanar()
MESH = Mesh(m)
TEX = {f: (Image.open(f'/tmp/vs/schrolli/tex_{f}.png').convert('RGBA'), Image.open(f'/tmp/vs/schrolli/glow_{f}.png').convert('RGBA')) for f in (1, 2, 3)}
GONE = {1: S.WHEELS + ('flames', 'sword'), 2: ('wheel3', 'flames', 'spear'), 3: ('sword',)}

# ============================================================================================= Haltungen
STEHT = R(hip=(0, 0, 0), hipr=(0, 8, 2), belly=(-1, 2, -2), chest=(-3, 4, -1), look=(3, 2, 0),
          rh=(-10.2, 1.6, -5.0), rup=(-0.05, -1.0, -0.03), redge=(0, 0, -1), relb=(-0.9, 0.6, 0.4),
          lh=(10.4, 2.6, -7.0), lup=(0, -1, 0), ledge=(0.3, 0, -1), lelb=(0.8, 0.8, 0.2), fr=(-1.8, 4.4, 8, 46, 3.4), fl=(1.8, 0.4, 6, 40, 2.2))


def stoss():
    """Der Speer: weit ausgeholt, dann ein Stoß, in den der ganze Leib geht."""
    c = Clip("stoss", STEHT, lift=0.0)
    wind = STEHT.but(hip=(-0.6, 1.0, 2.4), hipr=(-4, 38, 0), belly=(-3, 12, 0), chest=(-4, 20, 0), look=(2, 4, 0), rh=(-9.0, -3.4, 5.4), rup=(0.16, 0.05, -0.99), redge=(0, 0.99, 0.05), relb=(-0.7, 0.1, 0.8),
                     lh=(3.4, -3.6, -9.0), lup=(0.1, -0.5, -0.8), lelb=(0.9, 0.4, 0.2), fr=(-2.2, 7.4, 14, 50, 3.0), fl=(2.0, -3.4, 4, 24, 2.4))
    hit = STEHT.but(hip=(0.4, 1.6, -5.6), hipr=(16, -24, 0), belly=(8, -10, 0), chest=(12, -18, 0), look=(4, 0, 0), rh=(-2.2, -2.2, -14.6), rup=(0.10, 0.02, -1.0), redge=(0, 1, 0), relb=(-0.8, 0.4, 0.2),
                    lh=(11.4, -3.4, 5.6), lup=(0.5, -0.5, 0.7), lelb=(0.8, 0.3, 0.6), fr=(-2.0, 12.0, 10, 60, 3.6), fl=(2.2, -6.6, 4, 12, 2.6))
    c.to(13, wind, "io2").hold(3).to(4, hit, "strike").mark("hit").hold(7).to(16, STEHT, "io2")
    return c


def hieb():
    """Die Klinge aus Licht: ein Bogen von rechts oben nach links unten, dann zurück."""
    c = Clip("hieb", STEHT, lift=0.0)
    wind = STEHT.but(hip=(-0.4, 0.4, 1.6), hipr=(-4, 34, 0), belly=(-4, 12, 0), chest=(-8, 22, 4), look=(0, 4, 0), rh=(-9.8, -11.0, 3.0), rup=(-0.45, -0.72, 0.53), redge=(-0.5, -0.2, -0.85), relb=(-0.9, -0.1, 0.5),
                     lh=(5.6, -4.0, -9.0), lup=(0.2, -0.6, -0.7), fr=(-2.2, 6.4, 12, 48, 3.0), fl=(2.0, -2.4, 4, 26, 2.4))
    c.to(12, wind, "io2").hold(2)
    cut = STEHT.but(hip=(0.4, 1.8, -4.4), hipr=(12, -34, 0), belly=(6, -12, 0), chest=(10, -24, -4), look=(4, 0, 0), relb=(-0.7, 0.5, 0.2), lh=(10.8, -3.0, 4.6), lup=(0.5, -0.5, 0.7), lelb=(0.8, 0.3, 0.6),
                    fr=(-2.0, 10.0, 10, 56, 3.4), fl=(2.2, -5.4, 4, 14, 2.6))
    c.through(6, [(0.45, dict(rh=(-4.0, -4.0, -12.4), rup=(-0.10, -0.42, -0.90), redge=(0.75, 0.55, -0.35))), (1.0, dict(rh=(5.2, 3.6, -9.6), rup=(0.86, 0.30, -0.42), redge=(0.35, 0.3, 0.88)))], cut).mark("hit")
    c.hold(3)
    back = cut.but(hipr=(6, 22, 0), belly=(2, 8, 0), chest=(4, 16, 0), hip=(-0.2, 1.2, -5.0))
    c.through(7, [(0.5, dict(rh=(-2.0, -1.6, -13.2), rup=(0.20, -0.20, -0.96), redge=(-0.9, 0.1, -0.2))), (1.0, dict(rh=(-10.4, -5.4, -6.0), rup=(-0.82, -0.42, -0.38), redge=(-0.3, -0.3, 0.9)))], back)
    c.hold(3).to(15, STEHT, "io2")
    return c


def macht():
    """Er zieht alles an sich, dann gehen die Arme auf, und die Schwingen brennen."""
    c = Clip("macht", STEHT, lift=0.0)
    eng = STEHT.but(hip=(0, 1.6, 0.6), hipr=(10, 0, 0), belly=(10, 0, 0), chest=(16, 0, 0), look=(20, 0, 0), rh=(-4.4, -2.0, -8.8), rup=(-0.25, -0.95, -0.15), lh=(4.6, 0.6, -8.8), lup=(0, -1, 0), fr=(-1.6, 3.4, 6, 40, 4.6), fl=(1.6, 1.0, 6, 40, 4.2))
    weit = STEHT.but(hip=(0, -1.4, -0.4), hipr=(-6, 0, 0), belly=(-8, 0, 0), chest=(-14, 0, 0), look=(-12, 0, 0), rh=(-14.6, -6.6, -2.4), rup=(-0.24, -0.97, -0.06), relb=(-0.8, 0.5, 0.4), lh=(14.4, -6.4, -3.0), lup=(0.2, -0.95, 0), lelb=(0.8, 0.5, 0.4),
                     fr=(-1.6, 3.8, 6, 58, 3.0), fl=(1.6, 2.6, 6, 58, 3.4))
    c.to(14, eng, "io2").hold(5).to(6, weit, "strike").mark("hit").hold(26, weit).to(16, STEHT, "io2")
    return c


with S.figure():
    CLIPS = {n: f().poses() for n, f in (("stoss", stoss), ("hieb", hieb), ("macht", macht))}
    RUHE = Clip("ruhe", STEHT).hold(1).poses()[0]
LEN = {n: len(p) / 40.0 for n, p in CLIPS.items()}

# ============================================================================================= Schwingen: Lage der Wurzeln und wie weit gefaltet
OFFEN = {1: (4, -13, -66, 0.04), 2: (0, -24, -16, 0.06), 3: (-4, -26, 30, 0.16)}
ZU = {1: (14, -46, -52, 0.86), 2: (8, -52, -20, 0.90), 3: (0, -46, 24, 0.90)}
HINTEN = {1: (-6, -50, -40, 0.22), 2: (-4, -54, -6, 0.24), 3: (-4, -50, 30, 0.30)}
WEIT = {1: (6, -4, -58, 0.0), 2: (0, -8, -14, 0.0), 3: (-6, -12, 24, 0.0)}


def misch(a, b, u):
    return {k: tuple(x + (y - x) * u for x, y in zip(a[k], b[k])) for k in a}


def io(u):
    u = min(1.0, max(0.0, u))
    return u * u * (3 - 2 * u)


def puls(t, a, b, c, d):
    """0 vor a, 1 zwischen b und c, 0 nach d."""
    return io((t - a) / max(1e-6, b - a)) * (1 - io((t - c) / max(1e-6, d - c)))


CHAINS = [("chest", [f"cloak_{s}{i}" for i in (1, 2, 3, 4)], 3, 0.9) for s in "rl"] + [("head", [f"{n}{i + 1}" for i in range(c)], 4, 0.8) for n, c in (("hair", 5), ("hairr", 4), ("hairl", 4))] + \
         [("head", [f"lock_{s}", f"lock_{s}2", f"lock_{s}3"], 0, 0.6) for s in "rl"] + [(f"forearm_{s}", [f"sleeve_{s}", f"sleeve_{s}2"], 6, 1.0) for s in "rl"] + \
         [("hips", [f"robe_{s}", f"robe_{s}2"], 4, 0.8) for s in "rl"] + [("hips", [f"robe_f{s}", f"robe_f{s}2"], 2, 0.6) for s in "rl"]


def haltung(form, t, clip=None, tc=0.0, flug=None, wind=0.0, amp=1.0):
    """Alle Knochen zur Zeit ``t``; ``clip``/``tc``: Angriff und seine Zeit; ``flug``: Lage der Schwingen; ``wind``: wie sehr der Stoff nach hinten weht."""
    if clip is None:
        p = dict(RUHE)
    else:
        f = min(len(CLIPS[clip]) - 1.001, max(0.0, tc * 40.0))
        p = dict(CLIPS[clip][int(f)])
    p.pop('_world', None)
    atem = math.sin(t * 1.7)
    p['chest'] = (p['chest'][0] @ euler(-1.2 * atem, 0, 0), p['chest'][1])
    p['head'] = (p['head'][0] @ euler(1.0 * atem, 2.0 * math.sin(t * 0.6), 0), p['head'][1])
    schweb = -5.5 + 1.1 * math.sin(t * 1.9)
    p['root'] = (euler(0, 0, 0), np.array([0.0, schweb, 0.0]))
    flug = flug or OFFEN
    om = 2 * math.pi * 0.52
    for k in (1, 2, 3):
        rx, ry, rz, fold = flug[k]
        ph = om * t - 0.55 * (k - 1)
        a = amp * (1 - 0.6 * fold)
        rz = rz + a * (13, 10, 7)[k - 1] * math.sin(ph)
        ry = ry - a * 7 * math.cos(ph)
        fo = min(1.0, max(0.0, fold + a * (0.03 + 0.07 * max(0.0, math.cos(ph + 0.5)))))
        for s, sx in (('l', 1), ('r', -1)):
            p[f'w{k}_{s}'] = (euler(rx, ry * sx, rz * sx), None)
            for n, ang in S.wing_pose(k, sx, fo).items():
                lag = 0.0
                if '_p' in n or '_s' in n[3:]:
                    i = int(n[-1])
                    lag = a * 5.0 * math.sin(ph - 0.9 - 0.10 * i)
                elif n.endswith('_c'):
                    lag = a * 9.0 * math.sin(ph - 0.7)
                elif n.endswith('_b'):
                    lag = a * 6.0 * math.sin(ph - 0.35)
                p[n] = (euler(ang[0], ang[1], ang[2] + lag * sx), None)
    for s in "ab":
        pass
    p['halo_rays'] = (euler(0, 0, 9 * t), None)
    p['halo_in'] = (euler(0, 0, -14 * t), None)
    for j, (tx, tz, v) in enumerate(((62, 20, 34), (70, -24, -27), (80, 6, 21))):
        p[f'wheel{j + 1}'] = (euler(tx + 9 * math.sin(t * 0.7 + j * 2), 0, tz + 11 * math.cos(t * 0.6 + j * 1.7)), np.array([0.0, 9.0, 0.0]))
        p[f'wheel{j + 1}t'] = (euler(0, 0, v * t), None)
    for i in range(18):
        h = 0.85 + 0.35 * math.sin(t * 11 + i * 2.1) * math.sin(t * 7.3 + i * 1.3)
        p[f'flame{i}b'] = (euler(9 + 5 * math.sin(t * 8 + i), 0, 6 * math.sin(t * 9 + i * 1.9)) @ np.diag([1.0, h, 1.0]), None)
    # Stoff und Haar: jedes Glied hängt, weht und kommt ein wenig später
    w = world(m, p)
    for c, (parent, bones, base, weich) in enumerate(CHAINS):
        pr = w[parent][0]
        for i, b in enumerate(bones):
            rest = euler(*m.bones[b].rotation)
            lage = pr @ rest
            schwung = (5 + 3 * i) * weich * math.sin(t * 2.3 - 0.75 * i + c * 0.9) * 0.5 + base + wind * (1.0 - 0.10 * i)
            seit = 2.0 * weich * math.sin(t * 1.7 - 0.6 * i + c)
            ziel = np.array([math.sin(math.radians(seit)), 1.0, math.tan(math.radians(min(72.0, max(-20.0, schwung))))])
            y = ziel / np.linalg.norm(ziel)
            if parent in ('hips', 'chest', 'head') and i == 0:
                y = y * 0.6 + lage[:, 1] * 0.4
                y /= np.linalg.norm(y)
            x = lage[:, 0] - y * float(lage[:, 0] @ y)
            x /= np.linalg.norm(x)
            r = np.stack([x, y, np.cross(x, y)], axis=1)
            p[b] = (pr.T @ r, None)
            pr = r
    for i, b in enumerate(('skirt_b', 'skirt_b2', 'train1', 'train2')):
        d = 4 * math.sin(t * 2.1 - 0.7 * i) * 0.6 + wind * 0.55 + (4 if i > 1 else 0)
        base = p[b][0] if b in p else euler(*m.bones[b].rotation)
        p[b] = (base @ euler(d, 1.5 * math.sin(t * 1.3 - i), 0), p[b][1] if b in p else None)
    for i, b in enumerate(('skirt_f', 'skirt_f2')):
        p[b] = (p[b][0] @ euler(2.0 * math.sin(t * 2.0 - 0.8 * i) + wind * 0.3, 0, 0), p[b][1])
    # die Weltkugel schwebt über der Hand; im Angriff weicht sie hinter die Schulter aus
    w = world(m, p)
    q, at = w['weapon_l']
    hand = at + np.array([0.0, -8.0 - 0.5 * math.sin(t * 2.2), 0.0])
    fern = w['chest'][1] + np.array([15.0, -12.0, 2.0])
    u = 0.0 if clip is None else puls(tc, 0.0, 0.45, LEN[clip] - 0.7, LEN[clip])
    if clip == 'macht':
        u = 0.0
    ort = hand * (1 - u) + fern * u
    p['orb'] = (q.T @ euler(0, 24 * t, 0), q.T @ (ort - at))
    p['orb_ring'] = (euler(20 + 8 * math.sin(t), -24 * t, 14), None)
    p['moon'] = (euler(-14, 50 + 46 * t, 0), None)
    return p


# ============================================================================================= Kulisse
def boden(form):
    n = 1024
    y, x = np.mgrid[0:n, 0:n] / n - 0.5
    rng = np.random.default_rng(form)
    r = np.hypot(x, y)
    fliese = (((x * 16) % 1 < 0.02) | ((y * 16) % 1 < 0.02)).astype(float)
    korn = rng.random((n // 8, n // 8)).repeat(8, 0).repeat(8, 1)
    kachel = rng.random((16, 16))[(np.floor((y + 0.5) * 16).astype(int)).clip(0, 15), (np.floor((x + 0.5) * 16).astype(int)).clip(0, 15)]
    hell, dunkel, gold = {1: ((222, 220, 226), (150, 150, 168), (236, 190, 84)), 2: ((58, 40, 104), (22, 12, 48), (150, 220, 250)), 3: ((120, 44, 18), (52, 12, 6), (255, 190, 70))}[form]
    v = 0.55 + 0.25 * kachel + 0.12 * korn
    img = np.array(dunkel)[None, None] * (1 - v[..., None]) + np.array(hell)[None, None] * v[..., None]
    img = img * (1 - 0.45 * fliese[..., None])
    for rad, br in ((0.10, 0.004), (0.155, 0.006), (0.168, 0.002), (0.26, 0.004)):
        k = (np.abs(r - rad) < br)[..., None]
        img = np.where(k, np.array(gold)[None, None], img)
    a = np.degrees(np.arctan2(y, x))
    strahl = ((r > 0.105) & (r < 0.149) & (np.abs(((a + 7.5) % 15) - 7.5) < 0.9 + 14 * (0.149 - r)))[..., None]
    img = np.where(strahl, np.array(gold)[None, None] * 0.92, img)
    img *= (1 - 0.75 * np.clip((r - 0.2) / 0.3, 0, 1))[..., None]
    return np.dstack([np.clip(img, 0, 255).astype(np.uint8), np.full((n, n), 255, np.uint8)])


BODEN = {f: boden(f) for f in (1, 2, 3)}
HIMMEL = {1: ((34, 52, 110), (216, 186, 150)), 2: ((10, 6, 34), (96, 44, 128)), 3: ((38, 6, 8), (226, 96, 26))}
rng = np.random.default_rng(5)
STERNE = np.column_stack([rng.random(420) * 3.2, rng.random(420) ** 1.3 * 0.9, rng.random(420)])
FUNKEN = rng.random((90, 6))
FARBE = {1: (255, 226, 150), 2: (196, 200, 255), 3: (255, 170, 70)}


def himmel(st, form, yaw, t):
    st.rgb[:] = 0
    oben, unten = (np.array(c, dtype=np.float32) for c in HIMMEL[form])
    u = np.linspace(0, 1, st.H, dtype=np.float32)[:, None] ** 1.5
    st.rgb[:] = (oben * (1 - u) + unten * u)[:, None, :]
    st.z[:] = 0
    for x, y, h in STERNE:
        px = ((x + yaw / 70.0) % 3.2) * st.W / 1.6
        if px >= st.W - 4:
            continue
        py = y * st.H * 0.8
        b = (0.35 + 0.65 * h) * (0.75 + 0.25 * math.sin(t * 3 + x * 40)) * (1 - y) * (0.55 if form == 1 else 1.0)
        s = 2 if h < 0.8 else 4
        st.rgb[int(py):int(py) + s, int(px):int(px) + s] += np.array([225, 230, 255], dtype=np.float32) * b


_yy, _xx = np.mgrid[0:128, 0:128] / 63.5 - 1
_d = np.clip(1 - np.hypot(_xx, _yy), 0, 1)
SCHEIN = np.zeros((128, 128, 4), np.uint8)
SCHEIN[..., :3] = 255
SCHEIN[..., 3] = np.clip((_d ** 2.4 + np.clip((_d - 0.62) * 3, 0, 1) * 0.45) * 255, 0, 255)


def schild(st, orte, gr, farben, deck):
    """Kleine Lichter, die immer zum Betrachter schauen (addiert)."""
    re, ho = st.cam[0], st.cam[1]
    n = len(orte)
    o = np.asarray(orte)
    g = np.asarray(gr)[:, None]
    co = np.stack([o + (-re - ho) * g, o + (re - ho) * g, o + (re + ho) * g, o + (-re + ho) * g], axis=1)
    uv = np.tile(np.array([[[0, 0], [128, 0], [128, 128], [0, 128]]], dtype=float), (n, 1, 1))
    tex = SCHEIN
    for i in range(n):
        st._emit(co[i:i + 1], uv[i:i + 1], np.array([farben[i]]) / 255.0, tex, None, blend=2, opacity=float(deck[i]))


def ring(st, mitte, radius, breite, farbe, deck):
    n = 48
    a = np.linspace(0, 2 * math.pi, n + 1)
    co, uv = [], []
    for i in range(n):
        q = [(math.cos(a[i]), math.sin(a[i])), (math.cos(a[i + 1]), math.sin(a[i + 1]))]
        co.append([(mitte[0] + q[0][0] * radius, 23.7, mitte[2] + q[0][1] * radius), (mitte[0] + q[1][0] * radius, 23.7, mitte[2] + q[1][1] * radius),
                   (mitte[0] + q[1][0] * (radius - breite), 23.7, mitte[2] + q[1][1] * (radius - breite)), (mitte[0] + q[0][0] * (radius - breite), 23.7, mitte[2] + q[0][1] * (radius - breite))])
        uv.append([(0, 0), (16, 0), (16, 31.9), (0, 31.9)])
    tex = np.zeros((32, 16, 4), np.uint8)
    tex[..., :3] = 255
    tex[..., 3] = (np.linspace(1, 0, 32)[:, None] ** 1.5 * 255).astype(np.uint8)
    st._emit(np.array(co), np.array(uv, dtype=float), np.tile(np.array([farbe]) / 255.0, (n, 1)), tex, None, blend=2, opacity=deck)


# ============================================================================================= Ablauf
SZENEN = [
    # (Dauer, Gestalt, Angriff, Zeit des Angriffs in der Szene, Kamera von, Kamera bis (Gier, Neigung, Abstand, Blick), Titel, Untertitel)
    (5.0, 1, None, 0.0, (38, -4, 7.4, (0, -2, 0)), (6, 2, 8.4, (0, -7, 0)), "Schrolli der Schöpfer", "Kostprobe: der neue Entwurf"),
    (3.2, 1, "stoss", 0.5, (62, 5, 9.4, (0, -5, -8)), (42, 4, 8.6, (0, -5, -8)), "Der Speer", ""),
    (3.0, 1, None, 0.0, (28, 0, 2.5, (0, -18, 0)), (-14, -2, 2.9, (0, -15, 0)), "", ""),
    (3.2, 1, None, 0.0, (128, 8, 8.4, (0, -6, 0)), (196, 6, 8.8, (0, -7, 0)), "Sechs Schwingen", "jede Feder einzeln"),
    (4.9, 2, "hieb", 1.7, (-34, 0, 8.4, (0, -6, -2)), (-4, 3, 9.0, (0, -5, -5)), "Die Wahre Gestalt", "wenn er zum ersten Mal fällt"),
    (5.4, 3, "macht", 1.1, (18, 2, 8.0, (0, -5, 0)), (-10, -3, 9.6, (0, -9, 0)), "Der Allmächtige", "sein letztes Gesicht"),
]
DAUER = sum(s[0] for s in SZENEN)
FONT = '/usr/share/fonts/opentype/inter/'
F1 = ImageFont.truetype(FONT + 'Inter-SemiBold.otf', 46)
F2 = ImageFont.truetype(FONT + 'Inter-Regular.otf', 25) if Path(FONT + 'Inter-Regular.otf').exists() else ImageFont.truetype(FONT + 'Inter-SemiBold.otf', 24)


def spur(form, clip, t0, tc, fl):
    """Der Weg der Spitze durch die Luft in den letzten Augenblicken."""
    b0, b1 = (-27.0, -44.6) if form != 2 else (-7.0, -42.0)
    a, b = [], []
    for i in range(13):
        q = tc - 0.17 + 0.17 * i / 12
        if q < 0:
            continue
        p = {k: v for k, v in CLIPS[clip][min(len(CLIPS[clip]) - 1, int(q * 40))].items() if k != '_world'}
        p['root'] = (euler(0, 0, 0), np.array([0.0, -5.5 + 1.1 * math.sin(t0 * 1.9), 0.0]))
        r, o = world(m, p)['weapon_r']
        a.append(o + r @ np.array([0, b0, 0]))
        b.append(o + r @ np.array([0, b1, 0]))
    return a, b


def bild(n):
    t = n / FPS
    z = 0.0
    for s in SZENEN:
        if t < z + s[0] - 1e-9 or s is SZENEN[-1]:
            break
        z += s[0]
    dauer, form, clip, ab, ka, kb, titel, unter = s
    u = (t - z) / dauer
    e = io(u) * 0.7 + u * 0.3
    yaw, pitch, dist = (a + (b - a) * e for a, b in zip(ka[:3], kb[:3]))
    ziel = tuple(a + (b - a) * e for a, b in zip(ka[3], kb[3]))
    tc = t - z - ab
    an = clip is not None and 0 <= tc < LEN[clip]
    flug, wind, amp = OFFEN, 4.0, 1.0
    if s is SZENEN[0]:
        k = io((t - 0.7) / 1.5)
        flug = misch(ZU, OFFEN, k)
        amp = io((t - 1.6) / 1.4)
        wind = 4 + 16 * puls(t, 0.8, 1.3, 1.6, 2.6)
    if an and clip in ('stoss', 'hieb'):
        k = puls(tc, 0.55, 0.85, 1.05 if clip == 'stoss' else 1.5, LEN[clip] - 0.1)
        v = puls(tc, 0.0, 0.5, 0.6, 0.8)
        flug = misch(misch(OFFEN, WEIT, v), HINTEN, k)
        wind = 4 + 44 * k
        amp = 1 - 0.8 * max(k, v)
    if an and clip == 'macht':
        v = puls(tc, 0.0, 0.7, 0.9, 1.1)
        k = puls(tc, 0.95, 1.2, 2.5, LEN[clip])
        flug = misch(misch(OFFEN, ZU, v * 0.8), WEIT, k)
        wind = 4 + 26 * k
        amp = 1 - 0.7 * max(v, k * 0.6)
    p = haltung(form, t, clip if an else None, tc if an else 0.0, flug, wind, amp)
    st = Stage(W, H, ss=2)
    st.camera(yaw=yaw, pitch=pitch, dist=dist, target=ziel, fov=40.0)
    himmel(st, form, yaw, t)
    pts, *_ = Stage.place(MESH, p, hidden=GONE[form] + ('fist_l',))
    st.floor(26.0, pts, tex=BODEN[form])
    st.draw(MESH, TEX[form][0], TEX[form][1], pose=p, hidden=GONE[form] + ('fist_l',))
    # aufsteigende Funken
    orte, gr, fa, de = [], [], [], []
    for a, b, c, d, f, g in FUNKEN:
        k = (t * (0.05 + 0.07 * d) + c) % 1.0
        w = a * 2 * math.pi + t * 0.25
        rr = 12 + 46 * b
        orte.append((math.cos(w) * rr, 24 - 78 * k, math.sin(w) * rr))
        gr.append(0.35 + 0.55 * f)
        fa.append(FARBE[form])
        de.append(0.75 * math.sin(math.pi * k) * (0.5 + 0.5 * math.sin(t * 4 + g * 30)))
    schild(st, orte, gr, fa, de)
    # Schein um Kranz, Stein und Klinge
    w = world(m, p)
    punkte = [(w['halo'][1], 21.0, 0.16), (w['sunstone0'][1] + w['chest'][0] @ np.array([0, 0, -4.0]), 4.2, 0.30)]
    if form == 3:
        punkte += [(w['flames'][1] + np.array([0, -4.0, 0]), 12.0, 0.45)]
    schild(st, [q[0] for q in punkte], [q[1] for q in punkte], [FARBE[form]] * len(punkte), [q[2] for q in punkte])
    if an and clip in ('stoss', 'hieb'):
        a, b = spur(form, clip, t, tc, flug)
        schnell = max((np.linalg.norm(np.array(b[i + 1]) - b[i]) for i in range(len(b) - 1)), default=0)
        if schnell > 1.2:
            st.ribbon(a, b, (190, 226, 255) if form == 1 else (214, 190, 255), min(0.62, schnell / 6))
        th = 0.95 if clip == 'stoss' else 0.95
        k = (tc - th) / 0.7
        if 0 < k < 1:
            ring(st, (0, 0, -24), 6 + 60 * (1 - (1 - k) ** 2), 7, (170, 214, 255) if form == 1 else (200, 160, 255), (1 - k) * 0.9)
            schild(st, [w['weapon_r'][1] + w['weapon_r'][0] @ np.array([0, -40.0, 0])], [26 * (1 - k)], [(200, 228, 255) if form == 1 else (220, 190, 255)], [0.9 * (1 - k)])
    if an and clip == 'macht':
        for j in range(3):
            k = (tc - 1.15 - 0.22 * j) / 1.1
            if 0 < k < 1:
                ring(st, (0, 0, 0), 8 + 88 * (1 - (1 - k) ** 2), 10, (255, 160, 60), (1 - k) * 0.9)
        k = (tc - 1.12) / 0.8
        if 0 < k < 1:
            schild(st, [w['chest'][1]], [70 * (1 - k) + 10], [(255, 190, 100)], [0.95 * (1 - k)])
    img = st.image()
    # ein Hauch Überstrahlung, wie ihn im Spiel die Lichthöfe geben
    a = np.asarray(img).astype(np.float32)
    hell = np.clip(a - 196, 0, 60) * 1.3
    blur = Image.fromarray(hell.astype(np.uint8)).filter(ImageFilter.GaussianBlur(11))
    a = np.clip(a + np.asarray(blur).astype(np.float32) * 0.85, 0, 255)
    img = Image.fromarray(a.astype(np.uint8))
    lokal = t - z
    if titel:
        al = puls(lokal, 0.35, 0.8, dauer - 0.9, dauer - 0.4)
        if al > 0.01:
            lay = Image.new('RGBA', img.size, (0, 0, 0, 0))
            d = ImageDraw.Draw(lay)
            for dx, dy, c in ((2, 2, (0, 0, 0, int(190 * al))), (0, 0, (255, 240, 205, int(255 * al)))):
                d.text((48 + dx, H - 118 + dy), titel, font=F1, fill=c)
                if unter:
                    d.text((50 + dx, H - 62 + dy), unter, font=F2, fill=c)
            img = Image.alpha_composite(img.convert('RGBA'), lay).convert('RGB')
    # Schnitte: kurz ins Helle
    blend = max(0.0, 1 - lokal / 0.25) if z > 0 else max(0.0, 1 - lokal / 0.5)
    ende = max(0.0, (t - (DAUER - 0.6)) / 0.6)
    if blend > 0:
        img = Image.blend(img, Image.new('RGB', img.size, (255, 250, 235) if z > 0 else (0, 0, 0)), blend * (0.85 if z > 0 else 1.0))
    if ende > 0:
        img = Image.blend(img, Image.new('RGB', img.size, (0, 0, 0)), min(1.0, ende))
    return img


if __name__ == '__main__':
    ziel = Path(sys.argv[1])
    ziel.mkdir(exist_ok=True)
    von, bis = int(sys.argv[2]), int(sys.argv[3])
    schritt = int(sys.argv[4]) if len(sys.argv) > 4 and sys.argv[4].isdigit() else 1
    bis = min(bis, int(DAUER * FPS))
    for n in range(von, bis, schritt):
        bild(n).save(ziel / f'{n:04d}.jpg', quality=94)
    print('fertig', von, bis, 'von', int(DAUER * FPS))
