"""Die Bauzeichnungen der Wunder im Stadtfenster: eine Federzeichnung mit etwas Farbe, aus dem Bauplan selbst gerechnet.

    PYTHONDONTWRITEBYTECODE=1 python3 -B tools/wunder_zeichnung.py [wunder_arena …] [--schau AUS.jpg]

Schreibt ``textures/gui/wonder/NAME.png`` (472 × 220 Punkte, im Fenster halb so groß gezeichnet, damit die Striche fein sind).
"""
import importlib
import math
import sys
from pathlib import Path

import numpy as np
from numba import njit, prange
from PIL import Image, ImageDraw
from scipy.ndimage import gaussian_filter

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
sys.dont_write_bytecode = True
from tools.schoepfung import blick, bloecke                                                       # noqa: E402
from tools.schoepfung.grund import UNTEN, WEIT                                                    # noqa: E402

ZIEL = Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar/textures/gui/wonder"
W, H = 472, 220
TINTE = np.array([62, 40, 26], float)
#: Auge, Blickpunkt, Öffnung (Grad), so weit ist das Bild nach oben gerückt
BLICKE = {"wunder_arena": ((-40.0, 33.0, -66.0), (-1.0, 4.0, -4.0), 59.0), "wunder_gaerten": ((-52.0, 34.0, -78.0), (1.0, 12.3, -4.0), 62.0)}
SONNE = np.array([-0.62, 0.66, -0.42])


@njit(cache=True, parallel=True)
def _flaechen(vol, grob, dicht, auge, vorn, rechts, oben, w, h, tan, sonne, g):
    """Je Bildpunkt: Blockart, Achse der Fläche (mit Richtung), Abstand, Ort, und ob die Sonne hinkommt."""
    art = np.zeros((h, w), np.int32)
    seite = np.zeros((h, w), np.int32)
    weit = np.full((h, w), 1e9)
    ort = np.zeros((h, w, 3), np.int32)
    licht = np.zeros((h, w))
    for v in prange(h):
        for u in range(w):
            a = (2 * (u + 0.5) / w - 1) * tan
            b = (1 - 2 * (v + 0.5) / h) * tan * h / w
            dx = vorn[0] + rechts[0] * a + oben[0] * b
            dy = vorn[1] + rechts[1] * a + oben[1] * b
            dz = vorn[2] + rechts[2] * a + oben[2] * b
            n = math.sqrt(dx * dx + dy * dy + dz * dz)
            dx, dy, dz = dx / n, dy / n, dz / n
            da, x, y, z, achse, t = blick._strahl(vol, grob, dicht, auge[0], auge[1], auge[2], dx, dy, dz, 400.0, g)
            if not da:
                continue
            d = (dx, dy, dz)[achse]
            art[v, u] = vol[x, y, z]
            seite[v, u] = 1 + achse * 2 + (1 if d < 0 else 0)                                     # (d < 0: die Fläche zeigt ins Positive)
            weit[v, u] = t
            ort[v, u, 0], ort[v, u, 1], ort[v, u, 2] = x, y, z
            s = sonne[achse] * (1.0 if d < 0 else -1.0)
            if s > 0:
                px, py, pz = auge[0] + dx * t, auge[1] + dy * t, auge[2] + dz * t
                e = 0.02
                if achse == 0:
                    px += e if d < 0 else -e
                elif achse == 1:
                    py += e if d < 0 else -e
                else:
                    pz += e if d < 0 else -e
                zu, _, _, _, _, _ = blick._strahl(vol, grob, dicht, px, py, pz, sonne[0], sonne[1], sonne[2], 90.0, g)
                licht[v, u] = 0.0 if zu else s
    return art, seite, weit, ort, licht


def _kante(feld, schwelle=None):
    """Wo sich das Feld zum rechten oder unteren Nachbarn ändert."""
    k = np.zeros(feld.shape, bool)
    a, b = feld[:, 1:], feld[:, :-1]
    c, d = feld[1:], feld[:-1]
    if schwelle is None:
        k[:, 1:] |= a != b
        k[1:] |= c != d
    else:
        k[:, 1:] |= np.abs(a - b) > schwelle * np.minimum(a, b)
        k[1:] |= np.abs(c - d) > schwelle * np.minimum(c, d)
    return k


def zeichnen(name: str) -> Image.Image:
    b = importlib.import_module(f"tools.schoepfung.{name}").bauen()
    v = b.v
    auge, ziel, feld = BLICKE[name]
    sonne = SONNE / np.linalg.norm(SONNE)
    dicht = bloecke.tafeln()[2].copy()
    zierrat = [n for n in bloecke.NAMEN if n.startswith(("banner_", "fahne_", "feuerschale"))]     # (die sind keine Würfel: sie werden unten von Hand gezeichnet)
    for n in zierrat:
        dicht[bloecke.NUMMER[n]] = 0.0
    v_dicht = v.copy()
    v_dicht[np.isin(v, [bloecke.NUMMER[n] for n in zierrat])] = 0
    e = np.array(auge, float)
    vorn = np.array(ziel, float) - e
    vorn /= np.linalg.norm(vorn)
    rechts = np.cross(vorn, [0.0, 1.0, 0.0])
    rechts /= np.linalg.norm(rechts)
    oben = np.cross(rechts, vorn)
    w, h = W * 2, H * 2
    im_gitter = e + np.array([WEIT, -UNTEN, WEIT], float)
    grob = blick._grob(v_dicht, blick.GROB)
    art, seite, weit, ort, licht = _flaechen(v_dicht, grob, dicht, im_gitter, vorn, rechts, oben, w, h, math.tan(math.radians(feld / 2)), sonne, blick.GROB)
    da = art > 0
    # ---- die Striche
    umriss = _kante(np.where(da, weit, 1e6), 0.045)
    knick = _kante(seite) & da
    stufe = (_kante(ort[..., 0]) & np.isin(seite, (1, 2)) | _kante(ort[..., 1]) & np.isin(seite, (3, 4)) | _kante(ort[..., 2]) & np.isin(seite, (5, 6))) & da
    stoff = _kante(art) & da
    rng = np.random.default_rng(35)
    strich = np.zeros((h, w))
    strich = np.maximum(strich, 1.0 * gaussian_filter(umriss.astype(float), 0.9) * 2.6)
    strich = np.maximum(strich, 0.8 * gaussian_filter((knick | stufe).astype(float), 0.6) * 1.9)
    strich = np.maximum(strich, 0.42 * gaussian_filter(stoff.astype(float), 0.6) * 1.9)
    # ---- die Fugen: alle paar Steine ein kurzer Strich, sonst wird es zu unruhig
    fuge = (_kante(ort[..., 0]) | _kante(ort[..., 1]) | _kante(ort[..., 2])) & da
    koerner = gaussian_filter(rng.standard_normal((h, w)), 7)
    strich = np.maximum(strich, 0.22 * gaussian_filter((fuge & (koerner > koerner.std() * 0.55)).astype(float), 0.5) * 1.8)
    # ---- Schraffur: im Schatten schräg, im tiefen Schatten über Kreuz
    yy, xx = np.mgrid[0:h, 0:w].astype(float)
    wackel = gaussian_filter(rng.standard_normal((h, w)), 14) * 26
    s1 = np.abs(((xx + yy * 0.9 + wackel) / 7.0) % 1.0 - 0.5) * 2
    s2 = np.abs(((xx - yy * 1.1 + wackel) / 8.0) % 1.0 - 0.5) * 2
    hell = np.where(da, licht + np.where(np.isin(seite, (4,)), 0.10, 0.0), 1.0)
    hell = gaussian_filter(hell, 1.0)
    schatten = np.clip((0.34 - hell) / 0.34, 0, 1)
    strich = np.maximum(strich, np.clip((0.40 - s1) * 3.2, 0, 1) * 0.50 * schatten * da)
    tief = np.clip((0.10 - hell) / 0.10, 0, 1)
    strich = np.maximum(strich, np.clip((0.34 - s2) * 3.2, 0, 1) * 0.34 * tief * da)
    strich = np.clip(strich, 0, 1)
    # ---- die Farbe: dünn darübergelegt, nur wo es bunt ist etwas kräftiger
    farben = np.array([bloecke._T[n][1] if n in bloecke._T else (0, 0, 0) for n in bloecke.NAMEN], float)
    f = farben[art]
    grau = f.mean(-1, keepdims=True)
    bunt = np.clip((f.max(-1) - f.min(-1)) / 120.0, 0, 1)
    wasch = gaussian_filter(np.where(da, 0.20 + 0.52 * bunt, 0.0), 1.2)
    f = grau + (f - grau) * 1.05
    f = f * (0.80 + 0.34 * np.clip(hell, 0, 1)[..., None])
    for c in range(3):
        f[..., c] = gaussian_filter(np.where(da, f[..., c], 200.0), 1.4)
    wasch *= 0.86 + 0.14 * np.clip(gaussian_filter(rng.standard_normal((h, w)), 9) * 22, -1, 1)
    a = strich + wasch * (1 - strich)
    rgb = (TINTE * strich[..., None] + f * (wasch * (1 - strich))[..., None]) / np.maximum(a, 1e-4)[..., None]
    # ---- der Boden: ein paar Striche Gras, damit sie nicht schwebt
    bild = Image.fromarray(np.dstack([np.clip(rgb, 0, 255), np.clip(a, 0, 1) * 255]).round().astype(np.uint8), "RGBA")
    gras = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(gras)
    unten = np.array([np.max(np.nonzero(da[:, i])[0]) if da[:, i].any() else -1 for i in range(w)])
    for i in range(6, w - 6, 9):
        if unten[i] < 0:
            continue
        y = unten[i] + rng.uniform(2, 20)
        x = i + rng.uniform(-4, 4)
        for k in range(int(rng.integers(1, 4))):
            d.line((x + k * 3, y, x + k * 3 + rng.uniform(-2, 2), y - rng.uniform(3, 7)), fill=(74, 62, 34, 150), width=1)
    for i in range(0, w, 1):
        if unten[i] >= 0 and rng.random() < 0.75:
            d.point((i, unten[i] + 1), fill=(62, 40, 26, 200))
    bild = Image.alpha_composite(gras, bild)
    # ---- Tücher, Fahnen und Feuer
    tan = math.tan(math.radians(feld / 2))

    def auf(p):
        """Ein Punkt der Bühne auf dem Blatt, dazu sein Abstand."""
        q = np.array(p, float) - e
        t = q @ vorn
        return ((q @ rechts) / t / tan + 1) * w / 2, (1 - (q @ oben) / t / tan * w / h) * h / 2, float(np.linalg.norm(q))

    def frei(p):
        x, y, t = auf(p)
        return 0 <= x < w and 0 <= y < h and weit[int(y), int(x)] > t - 1.2

    lage = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(lage)
    tinte = (*TINTE.astype(int), 235)
    for n in zierrat:
        farbe = bloecke._T[n][1]
        bunt = tuple(int(c * 0.82 + 40) for c in farbe)
        for i, j, k in np.argwhere(v == bloecke.NUMMER[n]):
            x, y, z = i - WEIT, j + UNTEN, k - WEIT
            if n.startswith("banner_"):
                wohin = {"n": (0, 0, -1), "s": (0, 0, 1), "w": (-1, 0, 0), "o": (1, 0, 0)}[n[-1]]
                # das Tuch hängt an der Wand dahinter, gut anderthalb Steine lang
                mx, mz = x + 0.5 - wohin[0] * 0.42, z + 0.5 - wohin[2] * 0.42
                qx, qz = abs(wohin[2]) * 0.44, abs(wohin[0]) * 0.44
                if np.dot(e - np.array([mx, y, mz]), wohin) <= 0 or not frei((mx + wohin[0] * 0.1, y + 0.3, mz + wohin[2] * 0.1)):
                    continue
                ecken = [auf((mx - qx, y + 0.95, mz - qz))[:2], auf((mx + qx, y + 0.95, mz + qz))[:2], auf((mx + qx, y - 0.85, mz + qz))[:2], auf((mx - qx, y - 0.85, mz - qz))[:2]]
                d.polygon(ecken, fill=(*bunt, 205))
                d.line(ecken + ecken[:1], fill=tinte, width=2)
            elif n.startswith("fahne_"):
                if not frei((x + 0.5, y + 1.2, z + 0.5)):
                    continue
                fuss, spitze = auf((x + 0.5, y, z + 0.5))[:2], auf((x + 0.5, y + 3.1, z + 0.5))[:2]
                mitte = auf((x + 0.5, y + 2.1, z + 0.5))[:2]
                lang = (spitze[1] - fuss[1]) * -0.75
                welle = rng.uniform(-2.5, 2.5)
                d.line((fuss, spitze), fill=tinte, width=2)
                wimpel = [spitze, (spitze[0] + lang * 0.5, spitze[1] + 2 + welle), (spitze[0] + lang, spitze[1] + 7), (spitze[0] + lang * 0.5, spitze[1] + 10 + welle), mitte]
                d.polygon(wimpel, fill=(*bunt, 215))
                d.line(wimpel + wimpel[:1], fill=tinte, width=1)
            else:
                if not frei((x + 0.5, y + 0.6, z + 0.5)):
                    continue
                (a0, b0, _), (_, b1, _) = auf((x + 0.5, y, z + 0.5)), auf((x + 0.5, y + 1.0, z + 0.5))
                g = b0 - b1
                flamme = [(a0 - g * 0.42, b1 + g * 0.45), (a0 - g * 0.30, b1 - g * 0.15), (a0 - g * 0.12, b1 + g * 0.05), (a0 + g * 0.05, b1 - g * 0.75), (a0 + g * 0.22, b1 - g * 0.05),
                          (a0 + g * 0.36, b1 - g * 0.25), (a0 + g * 0.42, b1 + g * 0.45)]
                d.polygon(flamme, fill=(226, 132, 44, 225))
                d.line(flamme, fill=tinte, width=1)
                d.chord((a0 - g * 0.55, b1 + g * 0.05, a0 + g * 0.55, b1 + g * 0.95), 0, 180, fill=(96, 84, 62, 235), outline=tinte)
                d.line((a0, b1 + g * 0.9, a0, b0), fill=tinte, width=2)
    bild = Image.alpha_composite(bild, lage)
    return bild.resize((W, H), Image.LANCZOS)


def main() -> None:
    namen = [a for i, a in enumerate(sys.argv[1:], 1) if not a.startswith("--") and sys.argv[i - 1] != "--schau"] or list(BLICKE)
    for n in namen:
        im = zeichnen(n)
        if "--schau" in sys.argv:                                                                 # auf Pergament, doppelt so groß
            p = Image.new("RGBA", (W + 40, H + 40), (232, 212, 168, 255))
            p.alpha_composite(im, (20, 20))
            p.convert("RGB").resize(((W + 40) * 2, (H + 40) * 2), Image.LANCZOS).save(sys.argv[sys.argv.index("--schau") + 1], quality=92)
            continue
        ZIEL.mkdir(parents=True, exist_ok=True)
        im.save(ZIEL / f"{n}.png")
        print(n, im.size)


if __name__ == "__main__":
    main()
