"""
Die drei Bossleisten der Iridia (Java 2.0), eine je Gestalt:

  * ``iridia_raupe`` – der Rahmen ist ihr Leib: glühende Dornen auf der Oberkante, darunter ihre Beine, hinter dem Medaillon angefressene Blätter; die Füllung sind ihre Glieder, und weil
    sie im Spiel wandert, kriecht die Raupe durch die Leiste;
  * ``iridia_kokon`` – Seide: Fäden umspinnen den Rahmen, Tautropfen hängen daran, die Füllung ist das Glas der Puppe;
  * ``iridia`` – schwarzes Blei und buntes Glas: hinter dem Medaillon schlagen ihre Flügel (das echte Flügelbild), kleine Glasfalter sitzen auf der Oberkante, die Füllung ist ein
    Kirchenfenster ohne Heilige; als Spitze eines ihrer Augen.

Ansehen: ``python3 tools/iridia_leiste.py AUS.png``, schreiben: ``python3 tools/iridia_leiste.py``.
"""
from __future__ import annotations

import colorsys
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.path.insert(0, str(Path(__file__).resolve().parent / "wesen"))
sys.dont_write_bytecode = True

import bossbar_textures as B  # noqa: E402
from bossbar_textures import BAR_H, BAR_W, BAR_X, BAR_Y, CLEAR, EMB_X, EMB_Y, FRAME_H, FRAME_W, OUTLINE, c, hash01, hexc, mix, put  # noqa: E402

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar"

B.ELEMENTS["iridia"] = dict(m0="#0c0914", m1="#3c2e5e", m2="#e6c25e", acc="#ffb43a", glow="#fff2c4", deep="#140a2c", f0="#2a0f5e", f1="#2160f2", f2="#18dcc4", f3="#fff6d8",
                            silk="#f2f6ff", silk_dark="#9aa6c8", tau="#8fd8ff", gold="#f0c04a", gold_dark="#8a5a14")
B.ELEMENTS["iridia_kokon"] = dict(m0="#1c2438", m1="#66789c", m2="#f0f6ff", acc="#3ac0f0", glow="#effbff", deep="#0a1830", f0="#123a7a", f1="#1f8fd0", f2="#7fe6e0", f3="#ffffff",
                                  silk="#f6faff", silk_dark="#a4b2cc", tau="#9fe2ff", gold="#e8c25a", gold_dark="#8a6420")
B.ELEMENTS["iridia_raupe"] = dict(m0="#100b18", m1="#2b5a48", m2="#96e8b0", acc="#ff8a2e", glow="#ffe9a0", deep="#0c1c18", f0="#0a2a24", f1="#1f8a62", f2="#7ce08a", f3="#f4ffd0",
                                  dorn="#2a2036", dorn_hell="#5c4a72", glut="#ff7a24", glut_hell="#ffd86a", blatt="#4c9a2e", blatt_hell="#9ad84a", blatt_dunkel="#23561c", pink="#f05aa8", bein="#c8a878",
                                  gold="#f0b040", gold_dark="#8a5014")
B.PHASES["iridia"] = (0.44,)
B.PHASES["iridia_kokon"] = ()
B.PHASES["iridia_raupe"] = ()
B.BANNER_COLORS["iridia"] = dict(trim="#f0c04a", trim_dark="#5a3a8a", fabric="#1a1030")
B.BANNER_COLORS["iridia_kokon"] = dict(trim="#eef6ff", trim_dark="#6a86b0", fabric="#16243c")
B.BANNER_COLORS["iridia_raupe"] = dict(trim="#8ae05a", trim_dark="#2c6a3a", fabric="#14221a")


# ------------------------------------------------------------------ die Flügel

def fluegel(welcher: str, lang: float, winkel: float) -> Image.Image:
    """Ein Flügel ({@code vorn}, {@code hinten}) aus dem echten Flügelbild, verkleinert und um seine Wurzel gedreht; die Wurzel liegt in der Mitte des Bildes."""
    from iridia_fluegel import tafel
    f, _, _, orte = tafel()
    sp, ze, x0, z1, b, h = orte[welcher]
    q = Image.new("RGBA", (1200, 1200))
    q.alpha_composite(Image.fromarray(f[ze:ze + h, sp:sp + b], "RGBA"), (600 + int(x0 * 2), 600 - int(z1 * 2)))
    q = q.rotate(winkel, Image.BICUBIC, center=(600, 600))
    g = lang / (2.0 * max(b / 2, h / 2))
    n = int(600 * g) * 2
    a = np.asarray(q.resize((n, n), Image.BOX)).copy()
    a[..., 3] = np.where(a[..., 3] > 120, 255, 0)
    a[..., :3] = np.clip(128 + (a[..., :3].astype(np.float32) - 128) * 1.15 + 22, 0, 255)
    return Image.fromarray(a, "RGBA")


def dazu(img: Image.Image, teil: Image.Image, x: int, y: int) -> None:
    """Legt ein Bild mit seiner Mitte auf (x, y)."""
    l_, o = x - teil.width // 2, y - teil.height // 2
    img.alpha_composite(teil.crop((max(0, -l_), max(0, -o), teil.width, teil.height)), (max(0, l_), max(0, o)))


def fenster_frei(img: Image.Image) -> None:
    """In der Leiste selbst darf vom Rahmen nichts stehen."""
    img.paste(CLEAR, (BAR_X, BAR_Y, BAR_X + BAR_W, BAR_Y + BAR_H))


def kleiner_falter(ton: int, breit: int = 5, hoch: int = 9) -> Image.Image:
    """Ein Glasfalter von oben, beide Flügelpaare offen."""
    halb = Image.open(ASSETS / "textures/entity/iridia/falter.png").convert("RGBA").crop((32 * ton, 0, 32 * ton + 20, 30)).resize((breit, hoch), Image.BOX)
    a = np.asarray(halb).astype(np.float32).copy()
    voll = a[..., 3] > 90
    a[..., :3] = np.clip(a[..., :3] / np.maximum(a[..., 3:] / 255.0, 0.35) * 1.12 + 18, 0, 255)
    a[..., 3] = np.where(voll, 255, 0)
    halb = Image.fromarray(a.astype(np.uint8), "RGBA")
    k = Image.new("RGBA", (breit * 2 + 1, hoch + 1))
    k.alpha_composite(halb, (breit + 1, 0))
    k.alpha_composite(halb.transpose(Image.FLIP_LEFT_RIGHT), (0, 0))
    p = k.load()
    for y in range(1, hoch - 1):
        p[breit, y] = hexc("#2a1c34") if y % 2 else hexc("#5c4470")
    p[breit - 1, 0] = p[breit + 1, 0] = hexc("#e8c25a")
    return k


def deco_falter(img: Image.Image, pal: dict) -> None:
    g = {k: c(pal, k) for k in pal}
    oben, unten = BAR_Y - 3, BAR_Y + BAR_H + 2
    hinten = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    dazu(hinten, fluegel("hinten", 50, 62), EMB_X + 8, EMB_Y + 7)
    dazu(hinten, fluegel("vorn", 62, -24), EMB_X + 8, EMB_Y - 5)
    B._outline(hinten, OUTLINE)
    img.alpha_composite(hinten)
    px = img.load()
    for x in range(BAR_X + 52, BAR_X + BAR_W - 4, 15):                                            # Seidenfäden mit Tautropfen
        lang = 2 + round(hash01(x, 41) * 6)
        for k in range(lang):
            put(px, img, x, unten + 1 + k, g["silk"] if k % 3 else g["silk_dark"])
        for dx, dy, f in ((0, 0, g["tau"]), (-1, 1, g["tau"]), (0, 1, g["silk"]), (1, 1, mix(g["tau"], g["f1"], 0.5)), (0, 2, mix(g["tau"], g["f1"], 0.4))):
            put(px, img, x + dx, unten + 1 + lang + dy, f)
    tiere = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    for k, (x, ton, dreh) in enumerate(((BAR_X + 54, 1, 14), (BAR_X + 84, 2, -12), (BAR_X + 110, 0, 8), (BAR_X + 136, 3, -16), (BAR_X + 160, 4, 10))):
        f = kleiner_falter(ton, 6 if k % 2 == 0 else 5, 10 if k % 2 == 0 else 9).rotate(dreh, Image.NEAREST, expand=True)
        tiere.alpha_composite(f, (x, max(0, oben - f.height + 1)))
    B._outline(tiere, OUTLINE)
    img.alpha_composite(tiere)
    # die Spitze: ein Auge aus ihren Flügeln
    auge = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    ap = auge.load()
    mx, my = 234.5, BAR_Y + BAR_H / 2 - 0.5
    for y in range(FRAME_H):
        for x in range(222, FRAME_W):
            u, v = (x - mx) / 5.4, (y - my) / 6.9
            d = abs(u) ** 1.5 + abs(v) ** 1.9
            if d > 1.0:
                continue
            f = g["gold"] if d > 0.62 else hexc("#e8402a") if d > 0.44 else hexc("#ff9a2a") if d > 0.2 else hexc("#ffe27a")
            if abs(x - mx) < 1.0 and abs(v) < 0.62:
                f = hexc("#100818")
            put(ap, auge, x, y, f)
    put(ap, auge, 236, int(my) - 2, hexc("#ffffff"))
    B._outline(auge, OUTLINE)
    img.alpha_composite(auge)
    fenster_frei(img)


def spitze_auge(img: Image.Image, pal: dict) -> None:
    """Statt der Nieten kleine Perlen wie am Saum ihrer Flügel."""
    px = img.load()
    for x in range(BAR_X + 3, BAR_X + BAR_W - 1, 7):
        for y in (BAR_Y - 2, BAR_Y + BAR_H + 1):
            put(px, img, x, y, hexc("#fffaf0"))
            put(px, img, x + 1, y, hexc("#a88ad0"))


# ------------------------------------------------------------------ die Raupe

def blatt(layer: Image.Image, g: dict, x0: float, y0: float, a: float, lang: int, breit: float, biss: int) -> None:
    lp = layer.load()
    dx, dy = math.cos(a), math.sin(a)
    for k in range(lang * 2):
        t = k / (lang * 2 - 1)
        halb = breit * math.sin(math.pi * (0.06 + t * 0.94)) ** 0.7
        for o2 in range(-int(halb * 2 + 2), int(halb * 2 + 2) + 1):
            o = o2 / 2
            if abs(o) > halb:
                continue
            # angefressen: am Rand fehlen runde Bissen
            if any((t * lang - bt) ** 2 + (o - bo) ** 2 < 6.5 for bt, bo in ((lang * (0.3 + 0.27 * b + 0.05 * hash01(b, biss)), (halb + 0.6) * (1 if (b + biss) % 2 else -1)) for b in range(3))):
                continue
            x, y = int(round(x0 + dx * k / 2 - dy * o)), int(round(y0 + dy * k / 2 + dx * o))
            ader = abs(o) < 0.5 or (k // 2 + int(abs(o) * 1.2)) % 5 == 0
            put(lp, layer, x, y, g["blatt_hell"] if ader else g["blatt"] if o < 0 else mix(g["blatt"], g["blatt_dunkel"], 0.55))


def deco_raupe(img: Image.Image, pal: dict) -> None:
    g = {k: c(pal, k) for k in pal}
    oben, unten = BAR_Y - 3, BAR_Y + BAR_H + 2
    hinten = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    for k, (a, l_, b) in enumerate(((-24, 36, 6.0), (22, 34, 5.6), (-68, 15, 4.6), (72, 14, 4.4))):
        blatt(hinten, g, EMB_X + math.cos(math.radians(a)) * 13, EMB_Y + math.sin(math.radians(a)) * 13, math.radians(a * 0.72), l_, b, k)
    B._outline(hinten, OUTLINE)
    img.alpha_composite(hinten)
    teile = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    tp = teile.load()
    for n, x in enumerate(range(BAR_X + 44, BAR_X + BAR_W - 6, 9)):                                 # Dornen mit glühender Spitze
        h = (9, 6, 8, 5)[n % 4]
        lehne = (-0.22, 0.12, 0.22, -0.12)[n % 4]
        for k in range(h):
            xx = x + round(k * lehne)
            f = g["dorn_hell"] if k < h - 3 else g["glut"] if k < h - 1 else g["glut_hell"]
            put(tp, teile, xx, oben - k, f)
            if k < h - 4:
                put(tp, teile, xx + 1, oben - k, g["dorn"])
            if k < 2:
                put(tp, teile, xx - 1, oben - k, g["dorn"])
        if n % 2:
            put(tp, teile, x + 4, oben, g["pink"])
            put(tp, teile, x + 5, oben, g["pink"])
            put(tp, teile, x + 4, oben - 1, mix(g["pink"], g["f3"], 0.5))
    for n, x in enumerate(range(BAR_X + 46, BAR_X + BAR_W - 6, 11)):                                # stämmige Beine
        h = (5, 6, 4)[n % 3]
        for k in range(h):
            for dx in range(-2 + (k > 1), 3 - (k > 1)):
                put(tp, teile, x + dx, unten + 1 + k, g["f1"] if dx < 1 else g["f0"])
        for dx in (-2, 0, 2):
            put(tp, teile, x + dx, unten + 1 + h, g["bein"])
    # die Spitze: ein Paar Zangen
    my = BAR_Y + BAR_H // 2
    for s in (-1, 1):
        for k in range(15):
            a = k / 14
            for dick in range(3 if a < 0.6 else 2 if a < 0.85 else 1):
                r = 1.0 - dick * 0.19
                f = g["glut_hell"] if a > 0.8 else g["glut"] if a > 0.66 else (mix(g["bein"], g["f3"], 0.35), g["bein"], mix(g["bein"], g["dorn"], 0.5))[dick]
                put(tp, teile, 230 + round(8.4 * r * math.sin(a * 1.62)), my + s * round(8.2 * r * math.cos(a * 1.42) + 0.5), f)
    B._outline(teile, OUTLINE)
    img.alpha_composite(teile)
    fenster_frei(img)


def nieten_raupe(img: Image.Image, pal: dict) -> None:
    g = {k: c(pal, k) for k in pal}
    px = img.load()
    for x in range(BAR_X + 7, BAR_X + BAR_W - 2, 14):
        for y in (BAR_Y - 2, BAR_Y + BAR_H + 1):
            put(px, img, x - 1, y, g["gold_dark"])
            put(px, img, x, y, g["glut_hell"])
            put(px, img, x + 1, y, g["glut"])


# ------------------------------------------------------------------ der Kokon

def deco_kokon(img: Image.Image, pal: dict) -> None:
    g = {k: c(pal, k) for k in pal}
    unten = BAR_Y + BAR_H + 2
    hinten = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    hp = hinten.load()

    def faden(x0, y0, x1, y1, durch=0.0, hell=True):
        n = int(max(abs(x1 - x0), abs(y1 - y0)) * 1.5) + 1
        for k in range(n + 1):
            t = k / n
            x, y = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t + durch * math.sin(math.pi * t)
            put(hp, hinten, int(round(x)), int(round(y)), g["silk"] if hell or k % 3 else g["silk_dark"])

    def punkt(a, r):
        return EMB_X + 4 + 1.5 * r * math.cos(a), EMB_Y + r * math.sin(a)

    for unten_ in (False, True):                                                                    # am Medaillon ein Gespinst: gespannte Fäden, dazwischen Bögen
        winkel = [math.radians((1 if unten_ else -1) * w) for w in (34, 48, 62, 78)]
        for k, a in enumerate(winkel):
            faden(*punkt(a, 14), *punkt(a, (31, 28, 24, 22)[k] + (4 if k == 0 else 0)), 0.0, k % 2 == 0)
        for r in (22, 27):
            for a, b in zip(winkel, winkel[1:]):
                (x0, y0), (x1, y1) = punkt(a, r), punkt(b, r)
                faden(x0, y0, x1, y1, -1.4 if unten_ else 1.4, r == 22)
    for x in range(BAR_X + 62, BAR_X + BAR_W - 10, 24):                                            # Bögen über und unter der Leiste
        faden(x - 12, BAR_Y - 3, x + 12, BAR_Y - 3, -6.0 - 3.0 * hash01(x, 5), True)
        faden(x - 12, BAR_Y - 2, x + 12, BAR_Y - 2, -5.0 - 2.0 * hash01(x, 5), False)
        faden(x - 12, unten, x + 12, unten, 6.0 + 4.0 * hash01(x, 7), True)
        faden(x - 12, unten, x + 12, unten, 3.0 + 2.0 * hash01(x, 7), False)
    for x in range(BAR_X + 62, BAR_X + BAR_W - 10, 24):                                            # Tautropfen in den Bögen
        y = unten + int(6.0 + 4.0 * hash01(x, 7))
        for dx, dy, f in ((0, 0, g["tau"]), (-1, 1, g["tau"]), (0, 1, g["silk"]), (1, 1, mix(g["tau"], g["f1"], 0.5)), (0, 2, mix(g["tau"], g["f1"], 0.4))):
            put(hp, hinten, x + dx, y + dy, f)
    B._outline(hinten, (40, 52, 84, 255))
    img.alpha_composite(hinten)
    # die Spitze: eine kleine Puppe am Faden
    sp = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    p = sp.load()
    mx, my = 234, BAR_Y + BAR_H // 2
    for k in range(-11, 12):
        t = (k + 11) / 22
        halb = 3.4 * math.sin(math.pi * min(1.0, 0.16 + 0.84 * t)) ** 0.8
        for o in range(-int(halb), int(halb) + 1):
            h = 0.62 - 0.62 * t if t < 0.55 else 0.12 - 0.2 * (t - 0.55)
            r, gg, b = colorsys.hsv_to_rgb(h % 1.0, 0.72, 1.0 if o < 1 else 0.72)
            put(p, sp, mx + o, my + k, (int(r * 255), int(gg * 255), int(b * 255), 255) if (k + o) % 5 else g["silk"])
    B._outline(sp, OUTLINE)
    img.alpha_composite(sp)
    fenster_frei(img)


def faeden_drueber(img: Image.Image, pal: dict) -> None:
    """Seide, die sich um den Rahmen windet."""
    g = {k: c(pal, k) for k in pal}
    px = img.load()
    for x0 in range(BAR_X + 4, BAR_X + BAR_W - 4, 12):
        for k, y in enumerate((BAR_Y - 3, BAR_Y - 2, BAR_Y - 1)):
            put(px, img, x0 + k, y, g["silk"])
            put(px, img, x0 + k + 1, y, g["silk_dark"])
        for k, y in enumerate((BAR_Y + BAR_H, BAR_Y + BAR_H + 1, BAR_Y + BAR_H + 2)):
            put(px, img, x0 + 5 + k, y, g["silk"])
            put(px, img, x0 + 6 + k, y, g["silk_dark"])


# ------------------------------------------------------------------ Füllungen

def _glas(hue: float, hell: float, satt: float = 0.86):
    r, g, b = colorsys.hsv_to_rgb(hue % 1.0, satt, min(1.0, hell))
    return int(r * 255), int(g * 255), int(b * 255), 255


def fuellung_falter() -> Image.Image:
    """Buntes Glas in Blei: schräge Scheiben, der Farbton läuft einmal ringsum."""
    img = Image.new("RGBA", (256, BAR_H), CLEAR)
    px = img.load()
    for y in range(BAR_H):
        for x in range(256):
            s = (x + y * 0.9) % 256
            n = int(s // 16)
            in_ = s % 16
            teilung = 3 + (n * 5) % 4
            blei = in_ < 1.0 or abs(y - teilung) < 0.5
            oben = y < teilung
            hue = 0.72 - (n + (0.55 if oben else 0.0)) / 16.0
            if blei:
                px[x, y] = (24, 15, 40, 255)
                continue
            hell = 0.72 + 0.26 * (1 - y / (BAR_H - 1)) + 0.10 * math.sin((in_ - 1) / 15 * math.pi) + 0.06 * (hash01(x // 2, y // 2, 5) - 0.5)
            f = _glas(hue, hell, 0.80)
            if 3 <= in_ - y * 0.4 < 5:
                f = mix(f, (255, 255, 255, 255), 0.45)                                              # ein Glanz quer über jede Scheibe
            px[x, y] = f
    return img


def fuellung_raupe() -> Image.Image:
    """Ihre Glieder: rund, grün, mit dunklen Furchen, rosa Warzen und hellem Bauch."""
    img = Image.new("RGBA", (256, BAR_H), CLEAR)
    px = img.load()
    pal = B.ELEMENTS["iridia_raupe"]
    f0, f1, f2, f3 = (c(pal, k) for k in ("f0", "f1", "f2", "f3"))
    for y in range(BAR_H):
        v = (y - 3.0) / 6.0
        for x in range(256):
            u = (x % 16 - 7.5) / 8.0
            rund = max(0.0, 1.0 - abs(u) ** 2.6)
            licht = rund * (1.0 - 0.62 * max(0.0, v) ** 1.2) * (0.86 + 0.14 * math.cos(u * 2.0))
            col = mix(f0, mix(f1, f2, max(0.0, licht - 0.45) * 1.7), min(1.0, licht * 1.35))
            if y >= BAR_H - 3 and abs(u) < 0.78:
                col = mix(col, hexc("#c8f08a"), 0.62 - 0.2 * (y - BAR_H + 3))
            if abs(u) > 0.90:
                col = mix(f0, hexc("#100b18"), 0.7)
            if 1 <= y <= 3 and abs(x % 16 - 7.5) < 2.0:
                col = hexc("#f05aa8") if y > 1 else hexc("#ffc4e0")
            if y == 4 and x % 16 in (3, 12):
                col = hexc("#ffb43a")
            if y == 0:
                col = mix(col, f3, 0.25)
            px[x, y] = col
    return img


def fuellung_kokon() -> Image.Image:
    """Das Glas der Puppe unter der Seide: milchige Scheiben von Blau nach Bernstein, darüber weiße Fäden."""
    img = Image.new("RGBA", (256, BAR_H), CLEAR)
    px = img.load()
    for y in range(BAR_H):
        for x in range(256):
            w = 0.5 + 0.5 * math.sin(math.tau * x / 128 + 0.8 * math.sin(math.tau * (y / 18 + x / 64)))
            hue = 0.60 - 0.49 * w ** 1.2
            col = _glas(hue, 0.70 + 0.28 * (1 - y / (BAR_H - 1)), 0.62)
            if (x + 3 * y) % 32 == 0 or (x - 2 * y) % 64 == 5:
                col = (30, 34, 64, 255)
            d1, d2 = (x - y * 2.6) % 21.333, (x + y * 1.7 + 9) % 32
            if d1 < 1.0 or d2 < 1.0:
                col = (246, 250, 255, 255)
            elif d1 < 2.0 or d2 < 2.0:
                col = mix(col, (246, 250, 255, 255), 0.4)
            px[x, y] = col
    return img


FUELLUNG = {"iridia": fuellung_falter, "iridia_raupe": fuellung_raupe, "iridia_kokon": fuellung_kokon}


# ------------------------------------------------------------------ Bildnisse

def bildnis(element: str) -> Image.Image:
    """Ihr Gesicht in dieser Gestalt, aus den Formen des Spiels."""
    import iridia
    import iridia_raupe as rp
    import iridia_schau as s
    from gestalt import netz
    R = s.drehung
    if element == "iridia":
        w, haut = iridia.falter()
        nz = netz(w, 0.5)
        pose = s.aufgerichtet(steil=50, vorn=16, hinten=-6, biege=8, pfeil=8)
        blick = dict(yaw=0, pitch=3, dist=4.3, ziel=(0.0, 80.0, 18.0), fov=34.0)
        hell = 1.25
    elif element == "iridia_raupe":
        w, haut = rp.raupe(), []
        nz = netz(w, 1.0)
        pose = {"k3": (R(-10), None, None), "k2": (R(-15), None, None), "k1": (R(-14), None, None), "k0": (R(-4), None, None), "kopf": (R(38), None, None)}
        blick = dict(yaw=10, pitch=2, dist=4.5, ziel=(13.0, 64.0, 80.0), fov=34.0)
        hell = 1.0
    else:
        w, haut = rp.puppe(40), []
        nz = netz(w, 1.0)
        pose = {}
        blick = dict(yaw=10, pitch=0, dist=5.6, ziel=(0.0, 68.0, 0.0), fov=34.0)
        hell = 0.95
    blick.update(SICHT.get(element, {}))

    def bild(f):
        return np.asarray(s.falterbild(nz, haut, pose, groesse=(448, 448), himmel=(f, f), boden=False, **blick).convert("RGB").resize((448, 448))).astype(int)
    a, b = bild((255, 0, 255)), bild((0, 255, 0))
    frei = np.abs(a - b).sum(axis=2) > 130
    im = np.dstack((np.where(frei[..., None], 0, np.minimum(a, b) if False else (a + b) // 2), np.where(frei, 0, 255))).astype(np.uint8)
    return B._round_portrait(Image.fromarray(im, "RGBA"), hell)


SICHT: dict = {}


def leiste(element: str) -> Image.Image:
    img = B.bossbar(element, portrait_img=bildnis(element))
    img.paste(FUELLUNG[element](), (0, 48))
    return img


def main() -> None:
    B.DECOS.update({"iridia": deco_falter, "iridia_raupe": deco_raupe, "iridia_kokon": deco_kokon})
    B.POST.update({"iridia": spitze_auge, "iridia_raupe": nieten_raupe, "iridia_kokon": faeden_drueber})
    alle = ["iridia_raupe", "iridia_kokon", "iridia"]
    fertig = {e: leiste(e) for e in alle}
    if len(sys.argv) > 1:
        B.bossbar = lambda e, *_: fertig[e]
        B.preview(sys.argv[1], alle)
    else:
        for e, im in fertig.items():
            im.save(ASSETS / f"textures/gui/boss_bar/{e}.png")


if __name__ == "__main__":
    main()
