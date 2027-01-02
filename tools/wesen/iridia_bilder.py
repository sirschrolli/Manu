"""
Die kleinen Bilder zu Iridia: die gläsernen Falter ihres Gefolges, Blütenblätter für den Wirbelsturm, der Dorn, das Fenster aus Glasflügeln, das sich vor den Augen schließt, und der Bann.

    python3 iridia_bilder.py            schreibt textures/entity/iridia/*.png und textures/gui/iridia/*.png
    python3 iridia_bilder.py schau AUS.png
"""
from __future__ import annotations

import colorsys
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent))
from iridia_fluegel import Form, _leiter, _rausch, fertig, male, tafel  # noqa: E402

WURZEL = Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingdomsatwar/textures"
TOENE = 5


def falter() -> Image.Image:
    """Fünf gläserne Falter nebeneinander, je 32×32: die Flügel einer Seite (links der Leib, oben vorn)."""
    f, _, _, orte = tafel()
    aus = Image.new("RGBA", (32 * TOENE, 32))
    teile = {}
    for n, (sp, ze, x0, z1, b, h) in orte.items():
        teile[n] = (Image.fromarray(f[ze:ze + h, sp:sp + b], "RGBA"), x0, z1)
    # beide Flügel in ein Bild: x 0 … 128 nach außen, z 84 … −138
    gross = Image.new("RGBA", (256 + 16, 444 + 16))
    for n in ("hinten", "vorn"):
        im, x0, z1 = teile[n]
        gross.alpha_composite(im, (int((x0 + 2) * 2), int((84 - z1) * 2)))
    for t in range(TOENE):
        import cv2
        a = np.asarray(gross)
        hsv = cv2.cvtColor(a[..., :3], cv2.COLOR_RGB2HSV).astype(np.float32)
        hsv[..., 0] = (hsv[..., 0] + (0, 30, 62, 104, 146)[t]) % 180                                # der Farbton wandert
        hsv[..., 1] = np.clip(hsv[..., 1] * 1.05, 0, 255)
        hsv[..., 2] = np.where(hsv[..., 2] > 70, np.clip(hsv[..., 2] * 1.25 + 18, 0, 255), hsv[..., 2] * 1.6)
        im = Image.fromarray(np.dstack([cv2.cvtColor(hsv.astype(np.uint8), cv2.COLOR_HSV2RGB), a[..., 3]]), "RGBA")
        k = im.resize((19, 32), Image.BOX)
        kk = np.asarray(k).copy()
        kk[..., 3] = np.where(kk[..., 3] > 96, 255, 0)
        # kräftige dunkle Kante, sonst verliert er sich
        voll = kk[..., 3] > 0
        rand = voll & ~(np.roll(voll, 1, 0) & np.roll(voll, -1, 0) & np.roll(voll, 1, 1) & np.roll(voll, -1, 1))
        rand[:, 0] = False
        kk[rand, :3] = (26, 18, 40)
        aus.paste(Image.fromarray(kk, "RGBA"), (32 * t + 1, 0))
    return aus


def bluete() -> Image.Image:
    """Fünf Blütenblätter, je 16×16."""
    aus = Image.new("RGBA", (80, 16))
    p = np.zeros((16, 80, 4), np.uint8)
    for i, (hell, dunkel) in enumerate((("#ffb4d8", "#e2568e"), ("#ffffff", "#c4cfe6"), ("#8fc0ff", "#3560d8"), ("#ffd95e", "#ee8a1c"), ("#ff6a5a", "#b01828"))):
        h, d = (np.array([int(c[k:k + 2], 16) for k in (1, 3, 5)], float) for c in (hell, dunkel))
        for y in range(16):
            for x in range(16):
                u, v = (x - 7.5) / 7.5, (y - 7.5) / 7.5
                breit = 0.62 * math.sin(math.pi * min(1.0, max(0.0, (v + 1) / 2 * 0.94 + 0.05))) ** 0.75
                if abs(u) < breit:
                    k = min(1.0, max(0.0, 0.5 - 0.5 * v + 0.35 * (1 - abs(u) / max(breit, 0.01)) - (0.35 if abs(u) < 0.07 else 0)))
                    c = d + (h - d) * k
                    if abs(u) > breit - 0.16:
                        c = d * 0.85
                    p[y, i * 16 + x] = (*np.clip(c, 0, 255).astype(int), 255)
    return Image.fromarray(p, "RGBA")


def wind() -> Image.Image:
    """Windfäden (96×64, in der Breite nahtlos)."""
    rng = np.random.default_rng(6)
    a = np.zeros((64, 96), np.float32)
    x = np.arange(96)
    for _ in range(26):
        m, y, l_, s = rng.uniform(0, 96), rng.uniform(0, 64), rng.uniform(8, 26), rng.uniform(0.35, 1.0)
        d = (x - m + 48) % 96 - 48
        k = np.exp(-(d / l_) ** 2) * s
        for o, g in ((0, 1.0), (1, 0.55)):
            a[int(y + o) % 64] = np.maximum(a[int(y + o) % 64], k * g)
    aus = np.zeros((64, 96, 4), np.uint8)
    aus[..., :3] = 255
    aus[..., 3] = np.clip(a * 235 + 14, 0, 255)
    return Image.fromarray(aus, "RGBA")


def dorn() -> Image.Image:
    """Der Dorn: 8 breit, 32 lang; oben die glühende Spitze."""
    p = np.zeros((32, 8, 4), np.uint8)
    rng = np.random.default_rng(2)
    for y in range(32):
        for x in range(8):
            t = y / 31
            c = np.array([255, 120, 50]) * (1 - min(1, t * 4)) + np.array([40, 32, 58]) * min(1, t * 4)
            c = c * (0.75 + 0.5 * (1 - abs(x - 3.5) / 4)) + rng.uniform(-8, 8)
            if 22 < y < 26:
                c = np.array([232, 180, 60]) * (0.7 + 0.5 * (1 - abs(x - 3.5) / 4))
            p[y, x] = (*np.clip(c, 0, 255).astype(int), 255)
    return Image.fromarray(p, "RGBA")


def fenster() -> Image.Image:
    """Ein Fenster aus Glasflügeln (512×256): außen laufen die Adern zusammen, in der Mitte ist die Kante, an der sich beide Hälften treffen; zwei Augen sehen heraus."""
    f = Form("fenster", (-2.0, 4.0), [(-2, 66, 1), (126, 66, 1), (126, -66, 1), (-2, -66, 1)],
             (58.0, 44.0, 32.0, 21.0, 11.0, 1.0, -9.0, -19.0, -30.0, -42.0, -56.0), (0.26, 0.44, 0.60, 0.74, 0.87),
             ((0.0, "#2a0f5e"), (0.16, "#4326c4"), (0.32, "#2160f2"), (0.46, "#14a8ec"), (0.58, "#18dcc4"), (0.70, "#9af07a"), (0.80, "#ffd84a"), (0.90, "#ff8a2e"), (1.0, "#f0304e")),
             (76.0, 4.0, 28.0, -17.0), 7.0)
    d = male(f, 12)
    d["saum"] &= False
    d["perle"] &= False
    bild, _, _ = fertig(d)
    x0, z1 = d["x0"], d["z1"]
    a = bild[int((z1 - 64) * 2):int((z1 - 64) * 2) + 256, int((0 - x0) * 2):int((0 - x0) * 2) + 256].copy()
    a = np.pad(a, ((0, 256 - a.shape[0]), (0, 256 - a.shape[1]), (0, 0)), mode="edge")
    a[..., 3] = 255
    a[:, -3:, :3] = (20, 14, 34)
    return Image.fromarray(np.concatenate([a, a[:, ::-1]], axis=1), "RGBA")                     # beide Hälften nebeneinander


def bann() -> Image.Image:
    """Der Bann (256×256): ein Strudel in den Farben ihrer Flügel, in der Mitte frei, zum Rand hin dicht."""
    y, x = np.mgrid[0:256, 0:256]
    u, v = (x - 127.5) / 127.5, (y - 127.5) / 127.5
    r, w = np.hypot(u, v), np.arctan2(v, u)
    arm = 0.5 + 0.5 * np.sin(w * 5 + np.log(np.maximum(r, 0.02)) * 9.0)
    farbe = _leiter(((0.0, "#4326c4"), (0.25, "#14a8ec"), (0.5, "#f436c0"), (0.75, "#ffb43a"), (1.0, "#4326c4")), (w / (2 * math.pi) + 0.5 + r * 0.9) % 1.0)
    farbe = farbe * (0.55 + 0.65 * arm)[..., None]
    a = np.clip((r - 0.28) / 0.72, 0, 1) ** 1.3 * (0.45 + 0.55 * arm)
    aus = np.dstack([np.clip(farbe, 0, 255), np.clip(a * 255, 0, 255)]).astype(np.uint8)
    # auf grobe Bildpunkte
    k = Image.fromarray(aus, "RGBA").resize((128, 128), Image.BOX).resize((256, 256), Image.NEAREST)
    return k


ALLES = {"entity/iridia/falter.png": falter, "entity/iridia/bluete.png": bluete, "entity/iridia/dorn.png": dorn, "entity/iridia/wind.png": wind, "gui/iridia/fenster.png": fenster, "gui/iridia/bann.png": bann}

if __name__ == "__main__":
    bilder = {n: f() for n, f in ALLES.items()}
    if len(sys.argv) > 2 and sys.argv[1] == "schau":
        g = Image.new("RGBA", (1100, 620), (120, 160, 190, 255))
        g.alpha_composite(bilder["entity/iridia/falter.png"].resize((160 * 5, 32 * 5), Image.NEAREST), (10, 10))
        g.alpha_composite(bilder["entity/iridia/bluete.png"].resize((80 * 5, 16 * 5), Image.NEAREST), (10, 180))
        g.alpha_composite(bilder["entity/iridia/dorn.png"].resize((40, 160), Image.NEAREST), (820, 10))
        f = bilder["gui/iridia/fenster.png"]
        g.alpha_composite(f.resize((640, 320), Image.NEAREST), (10, 280))
        g.alpha_composite(bilder["gui/iridia/bann.png"].resize((400, 400), Image.NEAREST), (680, 200))
        g.convert("RGB").save(sys.argv[2])
    else:
        for n, im in bilder.items():
            z = WURZEL / n
            z.parent.mkdir(parents=True, exist_ok=True)
            im.save(z, optimize=True)
            print(n, im.size, z.stat().st_size)
