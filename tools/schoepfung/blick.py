"""Ein Blick in eine Bühne: Strahlen durch das Gitter der Blöcke, mit Sonne, Schatten, Winkelschatten, Glanz und einem gemalten Himmel. Nur für die Vorschau."""
from __future__ import annotations

import math

import numpy as np
from numba import njit, prange
from PIL import Image
from scipy.ndimage import gaussian_filter

from . import bloecke

GROB = 8


@njit(cache=True, parallel=True)
def _grob(vol, g):
    nx, ny, nz = (vol.shape[0] + g - 1) // g, (vol.shape[1] + g - 1) // g, (vol.shape[2] + g - 1) // g
    out = np.zeros((nx, ny, nz), np.uint8)
    for i in prange(vol.shape[0]):
        for j in range(vol.shape[1]):
            for k in range(vol.shape[2]):
                if vol[i, j, k]:
                    out[i // g, j // g, k // g] = 1
    return out


@njit(cache=True, fastmath=True)
def _strahl(vol, grob, dicht, ox, oy, oz, dx, dy, dz, weit, g):
    """Der erste dichte Block: (getroffen, x, y, z, Achse der Fläche, Abstand)."""
    nx, ny, nz = vol.shape
    # in den Kasten hinein
    t0, t1 = 0.0, weit
    for o, d, n in ((ox, dx, nx), (oy, dy, ny), (oz, dz, nz)):
        if abs(d) < 1e-9:
            if o < 0 or o >= n:
                return 0, 0, 0, 0, 0, 0.0
            continue
        a, b = (0 - o) / d, (n - o) / d
        if a > b:
            a, b = b, a
        t0, t1 = max(t0, a), min(t1, b)
    if t0 >= t1:
        return 0, 0, 0, 0, 0, 0.0
    t = t0 + 1e-4
    achse = 1
    ix, iy, iz = 1.0 / dx if abs(dx) > 1e-9 else 1e9, 1.0 / dy if abs(dy) > 1e-9 else 1e9, 1.0 / dz if abs(dz) > 1e-9 else 1e9
    schritt = 0
    while t < t1 and schritt < 2400:
        schritt += 1
        px, py, pz = ox + dx * t, oy + dy * t, oz + dz * t
        x, y, z = int(math.floor(px)), int(math.floor(py)), int(math.floor(pz))
        if x < 0 or y < 0 or z < 0 or x >= nx or y >= ny or z >= nz:
            return 0, 0, 0, 0, 0, 0.0
        weite = 1.0
        if not grob[x // g, y // g, z // g]:
            weite = float(g)
            x, y, z = (x // g) * g, (y // g) * g, (z // g) * g
        elif vol[x, y, z] and dicht[vol[x, y, z]] > 0.0:
            return 1, x, y, z, achse, t
        tx = ((x + (weite if dx > 0 else 0.0)) - ox) * ix if abs(dx) > 1e-9 else 1e18
        ty = ((y + (weite if dy > 0 else 0.0)) - oy) * iy if abs(dy) > 1e-9 else 1e18
        tz = ((z + (weite if dz > 0 else 0.0)) - oz) * iz if abs(dz) > 1e-9 else 1e18
        if tx <= ty and tx <= tz:
            t, achse = tx + 1e-4, 0
        elif ty <= tz:
            t, achse = ty + 1e-4, 1
        else:
            t, achse = tz + 1e-4, 2
    return 0, 0, 0, 0, 0, 0.0


@njit(cache=True, fastmath=True)
def _voll(vol, dicht, x, y, z):
    if x < 0 or y < 0 or z < 0 or x >= vol.shape[0] or y >= vol.shape[1] or z >= vol.shape[2]:
        return 0
    return 1 if dicht[vol[x, y, z]] > 0.9 else 0


@njit(cache=True, parallel=True, fastmath=True)
def _bild(vol, grob, farbe, glanz, dicht, auge, vorn, rechts, oben, w, h, tan, sonne, sonnenfarbe, umgebung, nebel, nebel_von, nebel_bis, himmel, g):
    aus = np.zeros((h, w, 3))
    leuchtet = np.zeros((h, w, 3))
    for j in prange(h):
        for i in range(w):
            u = (2.0 * (i + 0.5) / w - 1.0) * tan * w / h
            v = (1.0 - 2.0 * (j + 0.5) / h) * tan
            dx = vorn[0] + rechts[0] * u + oben[0] * v
            dy = vorn[1] + rechts[1] * u + oben[1] * v
            dz = vorn[2] + rechts[2] * u + oben[2] * v
            n = math.sqrt(dx * dx + dy * dy + dz * dz)
            dx, dy, dz = dx / n, dy / n, dz / n
            ox, oy, oz = auge[0], auge[1], auge[2]
            rest = 1.0
            r0 = g0 = b0 = 0.0
            l0 = l1 = l2 = 0.0
            weg = 0.0
            for lage in range(5):
                da, x, y, z, achse, t = _strahl(vol, grob, dicht, ox, oy, oz, dx, dy, dz, 900.0, g)
                if not da:
                    break
                weg += t
                nr = vol[x, y, z]
                f0, f1, f2 = farbe[nr, 0], farbe[nr, 1], farbe[nr, 2]
                px, py, pz = ox + dx * t, oy + dy * t, oz + dz * t
                nxx = nyy = nzz = 0.0
                if achse == 0:
                    nxx = -1.0 if dx > 0 else 1.0
                elif achse == 1:
                    nyy = -1.0 if dy > 0 else 1.0
                else:
                    nzz = -1.0 if dz > 0 else 1.0
                # ein wenig Unruhe je Block und je Bildpunkt (statt der Texturen)
                k = (x * 73856093) ^ (y * 19349663) ^ (z * 83492791)
                un = 0.965 + 0.07 * ((k & 1023) / 1023.0)
                fx, fy, fz = px - math.floor(px + nxx * -1e-3), py - math.floor(py + nyy * -1e-3), pz - math.floor(pz + nzz * -1e-3)
                k2 = (k * 31 + int(fx * 15.99) * 7919 + int(fy * 15.99) * 104729 + int(fz * 15.99) * 1299709) & 1023
                if weg < 60.0:
                    un *= 0.97 + 0.06 * (k2 / 1023.0)
                # Winkelschatten: wie viele der acht Nachbarn vor der Fläche voll sind
                ex, ey, ez = x + int(nxx), y + int(nyy), z + int(nzz)
                zu = 0.0
                for a in (-1, 0, 1):
                    for b in (-1, 0, 1):
                        if a == 0 and b == 0:
                            continue
                        if achse == 0:
                            q = _voll(vol, dicht, ex, y + a, z + b)
                            wa = fy if a > 0 else 1 - fy
                            wb = fz if b > 0 else 1 - fz
                        elif achse == 1:
                            q = _voll(vol, dicht, x + a, ey, z + b)
                            wa = fx if a > 0 else 1 - fx
                            wb = fz if b > 0 else 1 - fz
                        else:
                            q = _voll(vol, dicht, x + a, y + b, ez)
                            wa = fx if a > 0 else 1 - fx
                            wb = fy if b > 0 else 1 - fy
                        if q:
                            zu += (wa if a else 1.0) * (wb if b else 1.0) * 0.30
                ao = max(0.30, 1.0 - zu)
                seite = 1.0 if nyy > 0 else 0.55 if nyy < 0 else 0.80 if achse == 2 else 0.68
                licht = max(0.0, nxx * sonne[0] + nyy * sonne[1] + nzz * sonne[2])
                if licht > 0.0 and glanz[nr] < 0.9:
                    sd = _strahl(vol, grob, dicht, px + nxx * 0.02, py + nyy * 0.02, pz + nzz * 0.02, sonne[0], sonne[1], sonne[2], 300.0, g)
                    if sd[0]:
                        licht = 0.0
                e = glanz[nr]
                s0 = f0 * un * (umgebung[0] * seite * ao + sonnenfarbe[0] * licht)
                s1 = f1 * un * (umgebung[1] * seite * ao + sonnenfarbe[1] * licht)
                s2 = f2 * un * (umgebung[2] * seite * ao + sonnenfarbe[2] * licht)
                s0, s1, s2 = s0 * (1 - e) + f0 * e * 1.15, s1 * (1 - e) + f1 * e * 1.15, s2 * (1 - e) + f2 * e * 1.15
                ne = min(1.0, max(0.0, (weg - nebel_von) / (nebel_bis - nebel_von)))
                s0, s1, s2 = s0 + (nebel[0] - s0) * ne, s1 + (nebel[1] - s1) * ne, s2 + (nebel[2] - s2) * ne
                d = dicht[nr]
                r0 += rest * d * s0
                g0 += rest * d * s1
                b0 += rest * d * s2
                if e > 0.3:
                    l0 += rest * d * f0 * e * (1 - ne)
                    l1 += rest * d * f1 * e * (1 - ne)
                    l2 += rest * d * f2 * e * (1 - ne)
                rest *= 1.0 - d
                if rest < 0.02:
                    break
                # weiter hinter der durchsichtigen Fläche (gleiche Blöcke dahinter überspringen)
                t2 = t
                for _ in range(64):
                    t2 += 0.25
                    xx, yy, zz = int(math.floor(ox + dx * t2)), int(math.floor(oy + dy * t2)), int(math.floor(oz + dz * t2))
                    if xx < 0 or yy < 0 or zz < 0 or xx >= vol.shape[0] or yy >= vol.shape[1] or zz >= vol.shape[2] or vol[xx, yy, zz] != nr:
                        break
                ox, oy, oz = ox + dx * t2, oy + dy * t2, oz + dz * t2
                weg += t2 - t
            if rest > 0.0:
                # der Himmel: ein Bild rund um den Betrachter (Winkel, Höhe)
                hh, hw = himmel.shape[0], himmel.shape[1]
                uu = (math.atan2(dz, dx) / (2 * math.pi)) % 1.0
                vv = 0.5 - math.asin(max(-1.0, min(1.0, dy))) / math.pi
                q0, q1 = min(hh - 1, int(vv * hh)), int(uu * hw) % hw
                r0 += rest * himmel[q0, q1, 0]
                g0 += rest * himmel[q0, q1, 1]
                b0 += rest * himmel[q0, q1, 2]
            aus[j, i, 0], aus[j, i, 1], aus[j, i, 2] = r0, g0, b0
            leuchtet[j, i, 0], leuchtet[j, i, 1], leuchtet[j, i, 2] = l0, l1, l2
    return aus, leuchtet


@njit(cache=True, parallel=True, fastmath=True)
def _tiefe(vol, grob, dicht, auge, vorn, rechts, oben, w, h, tan, g):
    """Wie weit es in jedem Bildpunkt bis zum ersten undurchsichtigen Block ist (längs der Blickrichtung) und die Richtung des Strahls."""
    aus = np.full((h, w), 1e9)
    dirs = np.zeros((h, w, 3))
    for j in prange(h):
        for i in range(w):
            u = (2.0 * (i + 0.5) / w - 1.0) * tan * w / h
            v = (1.0 - 2.0 * (j + 0.5) / h) * tan
            dx = vorn[0] + rechts[0] * u + oben[0] * v
            dy = vorn[1] + rechts[1] * u + oben[1] * v
            dz = vorn[2] + rechts[2] * u + oben[2] * v
            dirs[j, i, 0], dirs[j, i, 1], dirs[j, i, 2] = dx, dy, dz
            n = math.sqrt(dx * dx + dy * dy + dz * dz)
            ox, oy, oz = auge[0], auge[1], auge[2]
            weg = 0.0
            for _ in range(40):
                da, x, y, z, achse, t = _strahl(vol, grob, dicht, ox, oy, oz, dx / n, dy / n, dz / n, 900.0, g)
                if not da:
                    break
                if dicht[vol[x, y, z]] > 0.6:
                    aus[j, i] = (weg + t) / n
                    break
                t += 0.5
                weg += t
                ox, oy, oz = ox + dx / n * t, oy + dy / n * t, oz + dz / n * t
    return aus, dirs


def tiefe(vol, auge, ziel, w, h, feld, nullpunkt):
    """Zu ``sehen``: (Tiefe längs der Blickrichtung in Blöcken, Strahlrichtungen mit Vorwärtsanteil 1, (vorn, rechts, oben))."""
    _, _, dicht = bloecke.tafeln()
    o = np.array(auge, float) + np.array(nullpunkt, float)
    vorn = np.array(ziel, float) - np.array(auge, float)
    vorn /= np.linalg.norm(vorn)
    rechts = np.cross(vorn, [0.0, 1.0, 0.0])
    rechts /= np.linalg.norm(rechts)
    oben = np.cross(rechts, vorn)
    t, d = _tiefe(vol, _grob(vol, GROB), dicht, o, vorn, rechts, oben, w, h, math.tan(math.radians(feld / 2)), GROB)
    return t, d, (vorn, rechts, oben)


def himmel_malen(oben, mitte, unten, sterne=0.0, saat=3, h=512) -> np.ndarray:
    """Ein einfacher Himmel: drei Farben übereinander, Sterne, weiche Nebel."""
    w = h * 2
    r = np.random.default_rng(saat)
    v = np.linspace(1, -1, h)[:, None]
    c = lambda s: (np.array([int(s[i:i + 2], 16) for i in (1, 3, 5)]) / 255.0) ** 2.2
    k = np.clip(v, 0, 1) ** 0.55
    k2 = np.clip(-v, 0, 1) ** 0.5
    bild = (c(mitte) * (1 - k)[..., None] + c(oben) * k[..., None]) * (1 - k2)[..., None] + c(unten) * k2[..., None]
    bild = np.repeat(bild, w, axis=1).reshape(h, w, 3)
    if sterne:
        nebel = gaussian_filter(r.standard_normal((h, w)), (30, 50), mode="wrap")
        nebel = np.clip(nebel / nebel.std() * 0.5 - 0.1, 0, 1)[..., None] * np.clip(v + 0.15, 0, 1)[..., None]
        bild = bild + nebel * c("#b060d0") * 0.35 * sterne
        s = r.random((h, w))
        bild[s > 1 - 0.0016 * sterne] += r.random((int((s > 1 - 0.0016 * sterne).sum()), 1)) * 1.1
    return bild


def sehen(vol: np.ndarray, auge, ziel, datei: str | None = None, w: int = 960, h: int = 540, feld: float = 70.0, sonne=(0.35, 0.75, 0.35), sonnenfarbe=(1.05, 0.98, 0.85),
          umgebung=(0.62, 0.62, 0.74), nebel="#f0be86", nebel_von=90.0, nebel_bis=460.0, himmel=None, nullpunkt=(0, 0, 0), schein=0.75) -> Image.Image:
    """``auge`` und ``ziel`` in Weltmaßen (``nullpunkt``: wo die Mitte der Bühne im Gitter liegt)."""
    farbe, glanz, dicht = bloecke.tafeln()
    o = np.array(auge, float) + np.array(nullpunkt, float)
    z = np.array(ziel, float) + np.array(nullpunkt, float)
    vorn = z - o
    vorn /= np.linalg.norm(vorn)
    rechts = np.cross(vorn, [0.0, 1.0, 0.0])
    rechts /= np.linalg.norm(rechts)
    oben = np.cross(rechts, vorn)
    s = np.array(sonne, float)
    s /= np.linalg.norm(s)
    if himmel is None:
        himmel = himmel_malen("#2a1c64", "#e8a878", "#f8e0b0", 1.0)
    neb = (np.array([int(nebel[i:i + 2], 16) for i in (1, 3, 5)]) / 255.0) ** 2.2
    grob = _grob(vol, GROB)
    bild, licht = _bild(vol, grob, farbe, glanz, dicht, o, vorn, rechts, oben, w, h, math.tan(math.radians(feld / 2)), s, np.array(sonnenfarbe, float), np.array(umgebung, float), neb, nebel_von,
                        nebel_bis, himmel, GROB)
    bild = bild + sum(gaussian_filter(licht, (r, r, 0)) * a for r, a in ((2, 0.30), (7, 0.30), (20, 0.25))) * schein
    bild = bild / (1.0 + 0.18 * bild)                                                              # Spitzlichter weich fangen
    im = Image.fromarray((np.clip(bild, 0, 1) ** (1 / 2.2) * 255).astype(np.uint8))
    if datei:
        im.save(datei, quality=88)
    return im
