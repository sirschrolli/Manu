"""
Das Herbarium der Gärtnerin (seit Vorschau 36): ein aufgeschlagenes Album in grünem Leinen, dazu die Karten, auf denen die gepressten Blumen kleben, der gestrichelte Platz für eine, die noch
fehlt, Papierstreifen, Blättchen für den Fortschritt und das Siegel für das volle Buch. Gezeichnet in doppelter Auflösung (im Spiel halb so groß: 344 × 214).

    python3 tools/herbarium.py            schreibt textures/gui/herbarium.png
    python3 tools/herbarium.py --schau X  dazu eine vergrößerte Ansicht nach X
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

ZIEL = Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar/textures/gui/herbarium.png"
B, H = 688, 428
W = np.random.default_rng(36)


def rauschen(h: int, b: int, koernung: int, staerke: float) -> np.ndarray:
    klein = W.normal(0, 1, (h // koernung + 3, b // koernung + 3))
    bild = Image.fromarray(((klein - klein.min()) / (klein.max() - klein.min()) * 255).astype(np.uint8)).resize((b + 2 * koernung, h + 2 * koernung), Image.BICUBIC)
    a = np.asarray(bild, float)[koernung:koernung + h, koernung:koernung + b] / 255.0
    return (a - a.mean()) * staerke


def leinen(h: int, b: int) -> np.ndarray:
    y, x = np.mgrid[0:h, 0:b]
    faden = 6.0 * ((x % 4 < 2) ^ (y % 4 < 2)) - 3.0
    grund = np.stack([np.full((h, b), c, float) for c in (44, 82, 54)], -1)
    return grund + (faden + W.normal(0, 3.0, (h, b)) + rauschen(h, b, 40, 18.0))[..., None] * np.array([0.8, 1.0, 0.8])


def papier(h: int, b: int) -> np.ndarray:
    y, x = np.mgrid[0:h, 0:b]
    grund = np.stack([np.full((h, b), c, float) for c in (243, 233, 207)], -1)
    t = rauschen(h, b, 70, 15.0) + rauschen(h, b, 14, 5.0) + W.normal(0, 1.6, (h, b))
    fasern = np.zeros((h, b))
    for _ in range(260):
        a, c, l = int(W.integers(h)), int(W.integers(b - 14)), int(W.integers(4, 13))
        fasern[a, c:c + l] += W.uniform(-7, 7)
    rand = np.minimum(np.minimum(x, b - 1 - x), np.minimum(y, h - 1 - y))
    dunkel = -18.0 * np.exp(-rand / 12.0)
    return grund + (t + fasern + dunkel)[..., None] * np.array([0.85, 1.0, 1.35])


def zweig(z: ImageDraw.ImageDraw, x: float, y: float, winkel: float, lang: float, farbe, blatt: float = 9.0, biegung: float = 0.9, gegen: bool = True) -> None:
    """Ein Zweig mit Blättern, mit der Feder gezeichnet."""
    n = max(6, int(lang / 7))
    px, py = x, y
    for i in range(n):
        t = i / n
        winkel += biegung / n
        nx, ny = px + math.cos(winkel) * lang / n, py + math.sin(winkel) * lang / n
        z.line((px, py, nx, ny), fill=farbe, width=2)
        if i:
            for s in ((-1, 1) if gegen else ((-1) ** i,)):
                g = blatt * (1.0 - 0.6 * t)
                w = winkel + s * 0.95
                tx, ty = nx + math.cos(w) * g, ny + math.sin(w) * g
                qx, qy = math.cos(w + math.pi / 2) * g * 0.30, math.sin(w + math.pi / 2) * g * 0.30
                mx, my = (nx + tx) / 2, (ny + ty) / 2
                z.line((nx, ny, mx + qx, my + qy, tx, ty, mx - qx, my - qy, nx, ny), fill=farbe, width=1)
        px, py = nx, ny


def buch() -> Image.Image:
    a = np.zeros((H, B, 4))
    a[..., :3] = leinen(H, B)
    a[..., 3] = 255
    # Ecken rund
    y, x = np.mgrid[0:H, 0:B]
    for cx, cy, sx, sy in ((7, 7, -1, -1), (B - 8, 7, 1, -1), (7, H - 8, -1, 1), (B - 8, H - 8, 1, 1)):
        ecke = ((x - cx) * sx > 0) & ((y - cy) * sy > 0) & ((x - cx) ** 2 + (y - cy) ** 2 > 7.5 ** 2)
        a[ecke, 3] = 0
    rand = np.minimum(np.minimum(x, B - 1 - x), np.minimum(y, H - 1 - y))
    a[rand < 2, :3] = (22, 42, 28)
    a[(rand >= 2) & (rand < 4), :3] *= 1.28
    # der Rücken
    mitte = np.abs(x - (B - 1) / 2)
    a[mitte < 12, :3] *= 0.86
    # die Seiten: unten schauen noch ein paar Blätter hervor
    for k, v in ((3, 0.80), (2, 0.88), (1, 0.94)):
        l, o, r, u = 15 - k, 13, B - 15 + k, H - 14 + k
        a[o:u, l:r, :3] = np.array([236, 224, 196]) * v
        a[o:u, l:r, 3] = 255
        a[u - 1, l:r, :3] *= 0.84
    for links in (True, False):
        l, r = (15, B // 2) if links else (B // 2, B - 15)
        s = papier(H - 27, r - l)
        xx = np.arange(r - l)
        zum_falz = (r - l - 1 - xx) if links else xx
        s *= (1.0 - 0.30 * np.exp(-zum_falz / 9.0) - 0.10 * np.exp(-zum_falz / 34.0))[None, :, None]
        a[13:H - 14, l:r, :3] = s
    a[13:H - 14, B // 2 - 1:B // 2 + 1, :3] *= 0.62
    bild = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), "RGBA")
    # mit der Feder: Zweige in den Ecken
    lage = Image.new("RGBA", (B * 2, H * 2), (0, 0, 0, 0))
    z = ImageDraw.Draw(lage)
    tinte = (112, 92, 58, 105)
    gruen = (74, 104, 62, 120)
    zweig(z, 44, 150, -1.45, 110, gruen, 20, 1.15)
    zweig(z, B - 210, 58, 0.12, 120, tinte, 15, 0.35)
    zweig(z, B * 2 - 46, H * 2 - 140, 1.5, 96, gruen, 20, 1.2)
    zweig(z, B * 2 - 60, 60, math.pi - 0.15, 120, tinte, 16, -0.4)
    zweig(z, B - 60, H * 2 - 52, math.pi + 0.1, 110, tinte, 14, 0.3)
    bild.alpha_composite(lage.resize((B, H), Image.LANCZOS))
    # Beschläge: in jeder Ecke ein Blatt aus Messing
    z = ImageDraw.Draw(bild)
    for ex, ey in ((0, 0), (1, 0), (0, 1), (1, 1)):
        e = Image.new("RGBA", (44, 44), (0, 0, 0, 0))
        d = ImageDraw.Draw(e)
        d.polygon([(0, 0), (40, 0), (34, 7), (21, 9), (12, 12), (9, 21), (7, 34), (0, 40)], fill=(196, 152, 62, 255), outline=(92, 64, 20, 255))
        d.line((3, 3, 31, 4), fill=(244, 214, 128, 255), width=2)
        d.line((3, 3, 4, 31), fill=(244, 214, 128, 255), width=2)
        d.ellipse((6, 6, 11, 11), fill=(120, 84, 30, 255))
        if ex:
            e = e.transpose(Image.FLIP_LEFT_RIGHT)
        if ey:
            e = e.transpose(Image.FLIP_TOP_BOTTOM)
        bild.alpha_composite(e, (ex * (B - 44), ey * (H - 44)))
    # das Lesebändchen
    for i in range(46):
        w = B // 2 + 60 + int(1.5 * math.sin(i / 7))
        for dx in range(8):
            if i > 38 and abs(dx - 3.5) < (i - 38) * 0.5:
                continue
            v = 1.0 - 0.10 * abs(dx - 3)
            bild.putpixel((w + dx, H - 46 + i), (int(168 * v), int(38 * v), int(44 * v), 255)) if H - 46 + i < H else None
    return bild


def karte(nummer: int) -> Image.Image:
    """Ein Stück Karton mit ausgefranstem Rand und Schatten; jede Karte sitzt ein wenig anders."""
    gross = 4
    b, h = 60, 62
    flach = Image.new("RGBA", (b * gross, h * gross), (0, 0, 0, 0))
    z = ImageDraw.Draw(flach)
    r = np.random.default_rng(100 + nummer)
    punkte = []
    for ax, ay, bx, by in ((5, 5, b - 5, 5), (b - 5, 5, b - 5, h - 5), (b - 5, h - 5, 5, h - 5), (5, h - 5, 5, 5)):
        for t in np.linspace(0, 1, 16)[:-1]:
            punkte.append(((ax + (bx - ax) * t + r.uniform(-0.6, 0.6)) * gross, (ay + (by - ay) * t + r.uniform(-0.6, 0.6)) * gross))
    z.polygon(punkte, fill=(252, 246, 228, 255))
    flach = flach.rotate((-2.2, 1.6, -1.0, 2.6)[nummer], Image.BICUBIC)
    klein = flach.resize((b, h), Image.LANCZOS)
    schatten = Image.new("RGBA", (b, h), (66, 48, 24, 0))
    schatten.putalpha(klein.getchannel("A").filter(ImageFilter.GaussianBlur(1.6)).point(lambda v: int(v * 0.42)))
    aus = Image.new("RGBA", (b, h), (0, 0, 0, 0))
    aus.paste(schatten, (1, 2), schatten)
    k = np.asarray(klein).astype(float)
    k[..., :3] += W.normal(0, 2.0, (h, b))[..., None]
    aus.alpha_composite(Image.fromarray(np.clip(k, 0, 255).astype(np.uint8), "RGBA"))
    return aus


def platz() -> Image.Image:
    """Hier fehlt noch eine: eine gestrichelte Linie mit Bleistift."""
    b, h = 60, 62
    bild = Image.new("RGBA", (b, h), (0, 0, 0, 0))
    for i in range(0, 50):
        for x, y in ((5 + i, 5), (5 + i, h - 6)):
            if (i // 4) % 2 == 0 and x < b - 5:
                bild.putpixel((x, y), (110, 92, 66, 120))
                bild.putpixel((x, y + 1), (110, 92, 66, 52))
    for i in range(0, 52):
        for x, y in ((5, 5 + i), (b - 6, 5 + i)):
            if (i // 4) % 2 == 0 and y < h - 5:
                bild.putpixel((x, y), (110, 92, 66, 120))
                bild.putpixel((x + 1, y), (110, 92, 66, 52))
    return bild


def streifen(winkel: float) -> Image.Image:
    """Ein Papierstreifen, der den Stängel hält."""
    g = 4
    s = Image.new("RGBA", (36 * g, 20 * g), (0, 0, 0, 0))
    z = ImageDraw.Draw(s)
    z.rectangle((5 * g, 7 * g, 31 * g, 12.5 * g), fill=(236, 226, 196, 236), outline=(176, 158, 118, 255), width=g // 2)
    z.line((5 * g, 8 * g, 31 * g, 8 * g), fill=(255, 250, 236, 200), width=g // 2)
    return s.rotate(winkel, Image.BICUBIC).resize((36, 20), Image.LANCZOS)


def blaettchen(voll: bool) -> Image.Image:
    g = 6
    s = Image.new("RGBA", (16 * g, 16 * g), (0, 0, 0, 0))
    z = ImageDraw.Draw(s)
    punkte = [(8 * g + math.sin(t) * 4.6 * g * (1 - 0.35 * math.cos(t)), 8 * g - math.cos(t) * 6.8 * g) for t in np.linspace(0, 2 * math.pi, 40)]
    z.polygon(punkte, fill=(92, 148, 66, 255) if voll else (0, 0, 0, 0), outline=(44, 84, 36, 255) if voll else (128, 110, 82, 170), width=g)
    z.line((8 * g, 3 * g, 8 * g, 14.5 * g), fill=(44, 84, 36, 255) if voll else (128, 110, 82, 130), width=g // 2)
    return s.rotate(24, Image.BICUBIC).resize((16, 16), Image.LANCZOS)


def siegel() -> Image.Image:
    """Grünes Wachs, darin eine Blüte mit acht Blättern."""
    g = 4
    n = 56
    s = Image.new("RGBA", (n * g, n * g), (0, 0, 0, 0))
    z = ImageDraw.Draw(s)
    r = np.random.default_rng(5)
    m = n * g / 2
    rand = [(m + math.cos(t) * (24.5 + 1.6 * math.sin(5 * t + 1) + r.uniform(-0.4, 0.4)) * g, m + math.sin(t) * (24.5 + 1.6 * math.sin(5 * t + 1) + r.uniform(-0.4, 0.4)) * g) for t in np.linspace(0, 2 * math.pi, 90)]
    z.polygon(rand, fill=(38, 104, 58, 255), outline=(18, 58, 32, 255), width=g)
    z.ellipse((m - 18 * g, m - 18 * g, m + 18 * g, m + 18 * g), fill=(52, 128, 74, 255), outline=(24, 74, 42, 255), width=g)
    for k in range(8):
        w = k * math.pi / 4 + 0.2
        bx, by = m + math.cos(w) * 9.2 * g, m + math.sin(w) * 9.2 * g
        q = Image.new("RGBA", s.size, (0, 0, 0, 0))
        ImageDraw.Draw(q).ellipse((bx - 5.6 * g, by - 3.1 * g, bx + 5.6 * g, by + 3.1 * g), fill=(120, 190, 128, 255), outline=(24, 74, 42, 255), width=g // 2)
        s.alpha_composite(q.rotate(-math.degrees(w), Image.BICUBIC, center=(bx, by)))
    z = ImageDraw.Draw(s)
    z.ellipse((m - 4.4 * g, m - 4.4 * g, m + 4.4 * g, m + 4.4 * g), fill=(214, 184, 84, 255), outline=(24, 74, 42, 255), width=g // 2)
    z.arc((m - 21 * g, m - 21 * g, m + 21 * g, m + 21 * g), 190, 260, fill=(150, 214, 160, 220), width=g)
    return s.resize((n, n), Image.LANCZOS)


def bauen() -> Image.Image:
    aus = Image.new("RGBA", (1024, 512), (0, 0, 0, 0))
    aus.paste(buch(), (0, 0))
    for i in range(4):
        aus.paste(karte(i), (700 + 64 * i, 0))
    aus.paste(platz(), (700, 68))
    for i, w in enumerate((-24, 18, -10, 30)):
        aus.paste(streifen(w), (764 + 40 * i, 68))
    aus.paste(blaettchen(False), (764, 96))
    aus.paste(blaettchen(True), (784, 96))
    aus.paste(siegel(), (700, 140))
    return aus


if __name__ == "__main__":
    bild = bauen()
    bild.save(ZIEL, optimize=True)
    print("Herbarium", bild.size, ZIEL.stat().st_size)
    if "--schau" in sys.argv:
        grund = Image.new("RGB", bild.size, (70, 74, 84))
        grund.paste(bild, (0, 0), bild)
        grund.save(sys.argv[sys.argv.index("--schau") + 1], quality=92)
