"""
Die Flügel von Iridia, dem Schmetterlings-Boss (2.0, sein Wunsch vom 2.1.2027: „wunderschön und böse – leuchtende Flügel wie buntes Glas, aber mit Raubtieraugen und Klauen“).

Jeder Flügel ist ein Fenster aus buntem Glas: Adern aus dunklem Blei laufen vom Leib zum Rand, dazwischen sitzen Scheiben, deren Farbe vom tiefen Violett über Blau und Türkis
zu Gold und Rubin wandert; auf jedem Flügel öffnet sich ein Raubtierauge mit schmaler Pupille. Gemalt wird einmal je Seite (Vorder- und Hinterflügel nebeneinander auf einem Bild),
im Spiel scheint das Licht hindurch. Maße in Bildpunkten (16 = 1 Block): x vom Leib nach außen, z nach vorn.

    python3 iridia_fluegel.py AUS.png
"""
from __future__ import annotations

import math
import sys
from dataclasses import dataclass
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

JE = 2.0                                            # so viele Farbpunkte je Bildpunkt


def spline(pts, n: int = 14):
    """Geschlossene, weiche Linie durch die Punkte (Catmull-Rom); ein Punkt mit drittem Wert 1 ist eine Ecke."""
    p = [(a[0], a[1]) for a in pts]
    ecke = [len(a) > 2 and a[2] for a in pts]
    aus = []
    m = len(p)
    for i in range(m):
        a, b, c, d = (np.array(p[(i + k) % m], float) for k in (-1, 0, 1, 2))
        if ecke[i]:
            a = b
        if ecke[(i + 1) % m]:
            d = c
        for j in range(n):
            t = j / n
            aus.append(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    return np.array(aus)


@dataclass
class Form:
    name: str
    wurzel: tuple                                   # hier laufen die Adern zusammen
    rand: list                                      # Umriss
    adern: tuple                                    # Winkel der Adern am Rand (Grad, 0 = nach außen, 90 = nach vorn)
    ringe: tuple                                    # Querstreben: Anteil am Weg zum Rand
    farben: tuple                                   # ((Anteil, Farbe), …)
    auge: tuple                                     # (x, z, Halbmesser, Neigung)
    bogen: float = 0.0                              # so sehr krümmen sich die Adern


VORN = Form("vorn", (1.0, 1.0),
            [(2, 7, 1), (26, 27), (58, 52), (92, 73), (117, 80), (128, 74), (126, 57), (116, 36), (109, 14), (100, -6), (84, -15), (56, -12), (28, -7), (2, -4, 1)],
            (36.0, 31.0, 26.0, 20.0, 13.5, 6.5, 0.0, -6.0), (0.30, 0.52, 0.70, 0.84),
            ((0.0, "#2a0f5e"), (0.18, "#4326c4"), (0.36, "#2160f2"), (0.52, "#14a8ec"), (0.66, "#18dcc4"), (0.78, "#9af07a"), (0.86, "#ffd84a"), (0.93, "#ff8a2e"), (1.0, "#f0304e")),
            (84.0, 29.0, 16.5, 20.0), 9.0)

HINTEN = Form("hinten", (1.0, -3.0),
              [(2, 1, 1), (26, 0), (60, -5), (88, -15), (101, -33), (99, -55), (89, -72), (79, -85), (76, -103), (80, -122), (76, -134), (67, -134), (62, -121), (61, -101), (53, -86), (38, -79), (20, -62),
               (8, -36), (2, -14, 1)],
              (-3.0, -12.0, -21.0, -30.0, -39.5, -48.5, -56.0, -64.0), (0.30, 0.50, 0.68, 0.84),
              ((0.0, "#12308e"), (0.16, "#1a6ae6"), (0.32, "#12b6e2"), (0.46, "#3f6cf4"), (0.58, "#8a36ee"), (0.70, "#d42cd0"), (0.81, "#ff3a80"), (0.90, "#ff8436"), (1.0, "#ffc83e")),
              (65.0, -43.0, 19.0, 16.0), -10.0)


def _rgb(c: str):
    return np.array([int(c[i:i + 2], 16) for i in (1, 3, 5)], np.float32)


def _leiter(stufen, t):
    o = np.array([s for s, _ in stufen], np.float32)
    f = np.stack([_rgb(c) for _, c in stufen])
    t = np.clip(t, 0, 1)
    i = np.clip(np.searchsorted(o, t, side="right") - 1, 0, len(o) - 2)
    k = ((t - o[i]) / np.maximum(o[i + 1] - o[i], 1e-6))[..., None]
    return f[i] * (1 - k) + f[i + 1] * k


def _hash(*a):
    h = np.zeros(np.broadcast(*a).shape, np.uint32)
    for i, v in enumerate(a):
        h = h ^ (np.asarray(v).astype(np.int64).astype(np.uint32) * np.uint32((73856093, 19349663, 83492791, 2654435761)[i % 4]))
        h = (h ^ (h >> np.uint32(13))) * np.uint32(1274126177)
    return ((h ^ (h >> np.uint32(16))) & np.uint32(0xFFFF)).astype(np.float32) / 65535.0


def _rausch(x, y, zelle, saat):
    gx, gy = x / zelle, y / zelle
    ix, iy = np.floor(gx), np.floor(gy)
    fx, fy = gx - ix, gy - iy
    fx, fy = fx * fx * (3 - 2 * fx), fy * fy * (3 - 2 * fy)
    s = np.full_like(ix, saat)
    a, b, c, d = _hash(ix, iy, s), _hash(ix + 1, iy, s), _hash(ix, iy + 1, s), _hash(ix + 1, iy + 1, s)
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def male(f: Form, saat: int = 1):
    """Ein Flügel: (Farbe RGBA, Leuchten RGBA, Nullpunkt x0, z1). Bildzeile = von vorn nach hinten, Spalte = von innen nach außen."""
    umriss = spline(f.rand)
    x0, z1 = math.floor(umriss[:, 0].min()) - 2, math.ceil(umriss[:, 1].max()) + 2
    b, h = int((umriss[:, 0].max() - x0 + 3) * JE), int((z1 - umriss[:, 1].min() + 3) * JE)
    gross = 4
    im = Image.new("L", (b * gross, h * gross), 0)
    ImageDraw.Draw(im).polygon([((x - x0) * JE * gross, (z1 - z) * JE * gross) for x, z in umriss], fill=255)
    maske = np.asarray(im.resize((b, h), Image.BOX)) > 127
    # Abstand zum Rand (in Farbpunkten)
    from scipy.ndimage import distance_transform_edt
    rand = distance_transform_edt(np.pad(maske, 1))[1:-1, 1:-1]
    Y, X = np.mgrid[0:h, 0:b]
    x, z = (X + 0.5) / JE + x0, z1 - (Y + 0.5) / JE
    wx, wz = f.wurzel
    dx, dz = x - wx, z - wz
    r = np.hypot(dx, dz)
    w = np.degrees(np.arctan2(dz, dx))
    # wie weit es in dieser Richtung bis zum Rand ist
    uw = np.degrees(np.arctan2(umriss[:, 1] - wz, umriss[:, 0] - wx))
    ur = np.hypot(umriss[:, 0] - wx, umriss[:, 1] - wz)
    gitter = np.arange(-120.0, 121.0, 0.5)
    weit = np.array([max([ur[i] for i in range(len(uw)) if abs(uw[i] - g) < 1.6] or [np.nan]) for g in gitter])
    gut = ~np.isnan(weit)
    weit = np.interp(gitter, gitter[gut], weit[gut])
    aus = np.interp(w, gitter, weit)
    rho = np.clip(r / np.maximum(aus, 1.0), 0, 1.2)
    # die Adern: am Rand bei ihren Winkeln, zur Wurzel hin leicht gekrümmt
    ww = w - f.bogen * np.clip(1 - rho, 0, 1) ** 1.6
    grenzen = np.array(sorted(f.adern))
    fach = np.searchsorted(grenzen, ww)
    abstand = np.full(x.shape, 1e9, np.float32)
    fern = np.full(x.shape, 1e9, np.float32)
    for i, g in enumerate(grenzen):
        d = np.abs(ww - g) * math.pi / 180 * np.maximum(r, 2.0) * JE
        kurz = i % 2 == 1                                                                  # jede zweite Ader beginnt erst in der Mitte (sonst wäre die Wurzel schwarz)
        abstand = np.minimum(abstand, np.where((not kurz) | (rho > 0.33), d, 1e9))
        fern = np.minimum(fern, d)
    dicke = 1.15 + 1.0 * np.clip(1 - rho * 1.6, 0, 1)                                      # zur Wurzel hin kräftiger
    blei = abstand < dicke
    fach_innen = np.searchsorted(grenzen[::2], ww) * 2 + 100
    fach = np.where(rho > 0.33, fach, fach_innen)
    blei |= (np.abs(rho - 0.33) * aus * JE < 1.25) & (rho < 1)
    # die Querstreben: je Fach ein wenig versetzt, in der Mitte gewölbt
    ring = np.zeros(x.shape, int)
    aussen_ = np.searchsorted(grenzen, ww)
    links = np.concatenate([[grenzen[0] - 12], grenzen])[np.clip(aussen_, 0, len(grenzen))]
    rechts = np.concatenate([grenzen, [grenzen[-1] + 12]])[np.clip(aussen_, 0, len(grenzen))]
    quer = np.clip((ww - links) / np.maximum(rechts - links, 1e-3), 0, 1)
    for i, s in enumerate(f.ringe):
        ver = (_hash(fach, np.full_like(fach, i), np.full_like(fach, saat)) - 0.5) * (0.11 if i < 3 else 0.05)
        wo = s + ver + 0.030 * np.sin(np.pi * quer) * (1 if i % 2 == 0 else -1)
        if i == 0:
            wo = np.where(rho > 0.33, 0.33, np.minimum(wo, 0.24))
            ring += rho > wo
            blei |= (np.abs(rho - wo) * aus * JE < 1.1) & (rho < 0.33)
            continue
        ring += rho > wo
        nah = np.abs(rho - wo) * aus * JE
        blei |= nah < 1.1
    # Farbe je Scheibe: Mitte des Fachs auf der Leiter, mit eigenem Ton; im Glas Schlieren und ein schräger Glanz
    mitte = np.concatenate([[0.0], f.ringe, [1.0]])
    m0, m1 = mitte[np.clip(ring, 0, len(f.ringe))], mitte[np.clip(ring + 1, 0, len(f.ringe) + 1)]
    eigen = _hash(fach, ring, np.full_like(ring, saat + 7))
    t = 0.62 * (m0 + m1) / 2 + 0.38 * rho + (eigen - 0.5) * 0.15
    farbe = _leiter(f.farben, t)
    hell = 0.80 + 0.30 * _hash(fach, ring, np.full_like(ring, saat + 11))
    schlieren = _rausch(x + z * 0.6, z * 0.35, 5.0, saat + 3) - 0.5
    innen = np.minimum(abstand - dicke, 9.0) / 9.0                                        # in der Mitte der Scheibe am hellsten
    hell = hell * (0.80 + 0.28 * np.clip(innen, 0, 1)) + schlieren * 0.22
    glanz = ((x * 0.5 + z) % 23.0 < 2.2) & (_hash(fach, ring, np.full_like(ring, saat + 5)) > 0.45) & (innen > 0.15)
    farbe = farbe * hell[..., None]
    farbe = np.where(glanz[..., None], farbe * 0.62 + 255 * 0.38, farbe)
    leucht = np.full(x.shape, 0.34, np.float32) + 0.16 * np.clip(innen, 0, 1)
    alpha = np.full(x.shape, 214.0, np.float32)
    # der dunkle Saum mit seinen Lichtperlen
    saum = (rand < 2.6 + np.clip((rho - 0.30) * 12.0, 0, 1) * (3.9 + 2.5 * _rausch(x, z, 7.0, saat + 21)))
    kante = rand < 2.6
    bogenlaenge = np.cumsum(np.r_[0, np.hypot(*np.diff(umriss, axis=0).T)])
    perle = np.zeros(x.shape, bool)
    wertig = np.zeros(x.shape, np.float32)
    for s in np.arange(6.0, bogenlaenge[-1], 6.4):
        i = int(np.searchsorted(bogenlaenge, s))
        px, pz = umriss[min(i, len(umriss) - 1)]
        if math.hypot(px - wx, pz - wz) < 46:
            continue
        v = np.array([wx - px, wz - pz]) * 0.0
        # nach innen: Richtung, in der der Randabstand wächst
        j, k = int((z1 - pz) * JE), int((px - x0) * JE)
        best, bd = None, -1
        for a in np.arange(0, 2 * math.pi, 0.3):
            jj, kk = int(j + math.sin(a) * 4.5), int(k + math.cos(a) * 4.5)
            if 0 <= jj < h and 0 <= kk < b and rand[jj, kk] > bd:
                bd, best = rand[jj, kk], (kk, jj)
        if best is None:
            continue
        d = np.hypot(X - best[0], Y - best[1])
        perle |= d < 1.75
    dunkel = np.array([20, 14, 34], np.float32)
    # das Auge
    ax, az, ar, an = f.auge
    ca, sa = math.cos(math.radians(an)), math.sin(math.radians(an))
    ex, ez = (x - ax) * ca + (z - az) * sa, -(x - ax) * sa + (z - az) * ca                 # ex längs, ez quer
    lid = (np.abs(ex / ar) ** 1.62 + np.abs(ez / (ar * 0.74)) ** 1.62) ** (1 / 1.62)        # mandelförmig, der äußere Winkel höher: ein böser Blick
    er = np.hypot(ex, ez) / ar
    spalt = np.abs(ex) < ar * 0.17 * np.sqrt(np.clip(1 - (ez / (ar * 0.66)) ** 2, 0, 1))
    strahl = 0.5 + 0.5 * np.sin(np.arctan2(ez, ex) * 15.0 + _rausch(x, z, 3.0, saat) * 2.5)
    relief = np.roll(blei, (1, 1), (0, 1)) & ~np.roll(blei, (-1, -1), (0, 1)) & blei         # das Blei fängt auf einer Seite Licht
    return dict(form=f, x0=x0, z1=z1, maske=maske, farbe=farbe, leucht=leucht, alpha=alpha, blei=blei, saum=saum, kante=kante, perle=perle, dunkel=dunkel, lid=lid, er=er, spalt=spalt, strahl=strahl,
                ex=ex, ez=ez, ar=ar, rho=rho, x=x, z=z, rand=rand, relief=relief)


def fertig(d, pfau=None):
    """Setzt die Teile zusammen: (Farbe, Leuchten) als RGBA; dazu, was nur die Augen leuchten lässt. ``pfau``: statt des Raubtierauges ein runder Fleck wie beim Tagpfauenauge (drei Farben)."""
    f, l, a = d["farbe"].copy(), d["leucht"].copy(), d["alpha"].copy()
    dunkel = d["dunkel"]
    blei = d["blei"] | d["saum"] | d["kante"]
    hauch = np.clip(0.9 + 0.5 * (_rausch(d["x"], d["z"], 2.0, 5) - 0.5), 0, 2)[..., None]
    f[blei] = (dunkel * hauch)[blei]
    f[d["relief"] & ~d["saum"]] = (58, 46, 88)
    l[blei] = 0.0
    a[blei] = 255
    f[d["perle"]] = (206, 246, 255)
    l[d["perle"]] = 0.85
    a[d["perle"]] = 255
    # Auge: Ring aus Blei, Gold, Rubin, Bernstein mit Strahlen, schwarzer Spalt, ein Glanzpunkt
    lid, ar = d["lid"], d["ar"]
    if pfau is not None:
        er = np.hypot(d["ex"], d["ez"]) / ar
        for bis, farbe, gl in ((1.10, dunkel, 0.0), (0.98, _rgb(pfau[0]), 0.6), (0.76, _rgb(pfau[1]), 0.6), (0.50, _rgb(pfau[2]), 0.3)):
            m = er < bis
            f[m], l[m] = farbe, gl
        pkt = np.hypot(d["ex"] + ar * 0.20, d["ez"] - ar * 0.20) < ar * 0.15
        f[pkt], l[pkt] = (255, 255, 250), 1.0
        a[er < 1.10] = 255
        weg = ~d["maske"]
        bild = np.zeros((*f.shape[:2], 4), np.uint8)
        bild[..., :3] = np.clip(f, 0, 255)
        bild[..., 3] = np.where(weg, 0, a)
        glut = bild.copy()
        glut[..., 3] = np.where(weg, 0, np.clip(l * 255, 0, 255))
        glut[glut[..., 3] == 0] = 0
        return bild, glut, np.zeros_like(bild)
    im = lid < 1.34
    f[im], l[im], a[im] = dunkel, 0.0, 255
    for bis, farbe, gl in ((1.22, (255, 214, 92), 0.55), (1.10, (232, 62, 46), 0.50), (1.00, None, 0.0)):
        m = lid < bis
        if farbe is None:
            f[m], l[m] = dunkel, 0.0
        else:
            f[m], l[m] = farbe, gl
    iris = lid < 0.91
    er = np.clip(d["er"], 0, 1)
    bern = np.array([255, 176, 24], np.float32) * (1 - er[..., None]) + np.array([255, 92, 18], np.float32) * er[..., None]
    bern = bern * (0.78 + 0.34 * d["strahl"])[..., None]
    bern = np.where((er < 0.42)[..., None], np.array([255, 232, 120], np.float32) * (0.86 + 0.2 * d["strahl"])[..., None], bern)
    f[iris] = bern[iris]
    l[iris] = 0.95
    sp = d["spalt"] & iris
    f[sp], l[sp] = (12, 6, 16), 0.0
    pkt = np.hypot(d["ex"] + ar * 0.30, d["ez"] - ar * 0.30) < ar * 0.12
    f[pkt & iris], l[pkt & iris] = (255, 255, 246), 1.0
    a[lid < 1.34] = 255
    weg = ~d["maske"]
    bild = np.zeros((*f.shape[:2], 4), np.uint8)
    bild[..., :3] = np.clip(f, 0, 255)
    bild[..., 3] = np.where(weg, 0, a)
    glut = np.zeros_like(bild)
    glut[..., :3] = bild[..., :3]
    glut[..., 3] = np.where(weg, 0, np.clip(l * 255, 0, 255))
    glut[glut[..., 3] == 0] = 0
    nur = np.zeros_like(bild)
    nur[..., :3] = bild[..., :3]
    nur[..., 3] = np.where(weg | (lid >= 1.22) | sp, 0, 255)
    nur[nur[..., 3] == 0] = 0
    return bild, glut, nur


def tafel(vorn=VORN, hinten=HINTEN, pfau=None):
    """Beide Flügel einer Seite auf einem Bild: (Farbe, Leuchten, Augen, {Name: (Spalte, Zeile, x0, z1)})."""
    teile = [(f.name, d, *fertig(d, pfau)) for f, d in ((vorn, male(vorn, 3)), (hinten, male(hinten, 8)))]
    b = sum(t[2].shape[1] for t in teile) + 2
    h = max(t[2].shape[0] for t in teile)
    aus = [np.zeros((h, b, 4), np.uint8) for _ in range(3)]
    orte, sp = {}, 0
    for n, d, *bilder in teile:
        for z, q in zip(aus, bilder):
            z[:q.shape[0], sp:sp + q.shape[1]] = q
        orte[n] = (sp, 0, d["x0"], d["z1"], bilder[0].shape[1], bilder[0].shape[0])
        sp += bilder[0].shape[1] + 2
    return (*aus, orte)


if __name__ == "__main__":
    f, g, n, orte = tafel()
    print(f.shape, orte)
    grund = Image.new("RGBA", (f.shape[1], f.shape[0]), (150, 190, 226, 255))
    grund.alpha_composite(Image.fromarray(f, "RGBA"))
    grund.resize((f.shape[1] * 3, f.shape[0] * 3), Image.NEAREST).convert("RGB").save(sys.argv[1])
