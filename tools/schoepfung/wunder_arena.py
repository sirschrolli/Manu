"""
Die Große Arena (Java 2.0, Wunder der Siedlung): ein steinernes Oval mit zwei Rängen, Bogengang ringsum, Sonnensegel in Rot und Weiß, dem Tor der Kämpfer im Norden (vorn, −z),
dem Tor der Bestien gegenüber und darüber der Ehrenloge.

Maße wie bei jedem Bauplan der Siedlung: vorn ist −z, y = 0 ist die erste Lage über dem Boden. Vom Kampfplatz aus wächst das Oval Ring um Ring (``ring``): 0 der Sand, 1 die Mauer,
2 der untere Umgang, 3 bis 6 die unteren Reihen, 7 der mittlere Umgang, 8 bis 10 die oberen Reihen, 11 die Galerie, 12 die Außenmauer, 13 die Gesimse.

Ansehen: ``python3 -B -m tools.schoepfung.wunder_arena AUS.jpg [aussen,innen,loge,…]``, ausgeben: ``python3 -B -m tools.schoepfung wunder_arena``.
"""
from __future__ import annotations

import math
import sys

import numpy as np

from .bloecke import NUMMER
from .grund import UNTEN, WEIT, Buehne

#: halbe Weite des Kampfplatzes und wie viele Joche der Bogengang hat
A0, B0 = 13.5, 10.5
RINGE = 13
JOCHE = 28
#: bis zu dieser Lage ist jeder Ring massiv (oberste belegte Lage)
HOCH = {1: 2, 2: 2, 3: 3, 4: 4, 5: 5, 6: 6, 7: 6, 8: 8, 9: 9, 10: 10, 11: 10, 12: 12}


class Oval:
    """Zu jedem Feld sein Ring, sein Joch und wo es darin liegt (−0.5 bis 0.5)."""

    def __init__(self, b: Buehne):
        x, z = b.x.astype(float), b.z.astype(float)
        self.ring = np.full(x.shape, 99, int)
        for k in range(RINGE, -1, -1):
            self.ring[(x / (A0 + k)) ** 2 + (z / (B0 + k)) ** 2 <= 1.0] = k
        # der Winkel, gleichmäßig nach der Länge des Umfangs (sonst wären die Joche an den Enden enger)
        t = np.linspace(-math.pi, math.pi, 7201)
        a, c = A0 + 12, B0 + 12
        weg = np.concatenate([[0], np.cumsum(np.hypot(np.diff(a * np.cos(t)), np.diff(c * np.sin(t))))])
        w = np.arctan2(z / c, x / a)
        u = np.interp(w, t, weg / weg[-1])                                                         # 0 bis 1 ringsum
        self.joch = np.floor(u * JOCHE + 0.5).astype(int) % JOCHE
        self.lage = (u * JOCHE + 0.5) % 1.0 - 0.5
        self.breit = weg[-1] / JOCHE


def schale(b: Buehne, o: Oval):
    x, z, k = b.x, b.z, o.ring
    u = b.wuerfel.random(k.shape)
    # ---- der Sand: geharkt, mit dunklen Stellen; darunter Stein
    b.flach(k == 0, -1, "sand")
    kreis = np.hypot(x, z)
    b.flach((kreis > 4.6) & (kreis <= 5.5) | (kreis <= 1.5) | (k == 0) & (np.hypot(x / A0, z / B0) > 0.93), -1, "rotsand")       # geharkt: ein Kreis für den Zweikampf

    b.flach((k >= 1) & (k <= 12), -1, "andesit")
    # ---- die Ränge: außen Stein, innen Erde (die kostet nichts, und im Hohlen würde nur Gesindel hausen)
    for ring, oben in HOCH.items():
        da = k == ring
        if ring < 12:
            b.flach(da, 0, "erde", oben - 1)
        b.flach(da, oben, "haustein" if ring in (3, 4, 5, 6) else "fichte" if ring in (8, 9, 10) else "andesit")
    b.flach(k == 1, 0, "kalkziegel", 2)                                                            # die Mauer um den Kampfplatz
    b.flach((k == 1) & (np.abs(o.lage) < 0.12), 0, "andesit", 2)
    b.flach(k == 1, 3, "gitter")
    b.flach((k == 1) & (np.abs(o.lage) < 0.12), 3, "kalkziegel")
    b.flach(k == 8, 7, "kalkziegel")                                                              # die Stufe zum oberen Rang

    # ---- der Bogengang: drei Felder breit, fünf hoch, mit Gurtbögen an jedem Pfeiler
    gang = (k >= 9) & (k <= 11)
    b.flach(gang, 0, "hohl", 4)
    b.flach(gang, 5, "kalkziegel")
    b.flach(k == 8, 0, "kalkziegel", 6)
    pfeiler = np.abs(o.lage) > 0.5 - 1.0 / o.breit
    b.flach(gang & pfeiler, 4, "haustein")
    b.flach((k == 8) & (np.abs(o.lage) < 0.5 / o.breit + 0.02), 2, "haustein")


def feuer(b: Buehne, o: Oval):
    """Feuerschalen auf jedem zweiten Pfeiler der Mauer: Auch nachts ist der Sand hell."""
    for j in range(0, JOCHE, 2):
        felder = np.argwhere((o.ring == 1) & (o.joch == j))
        i, n = min(felder, key=lambda p: abs(o.lage[p[0], p[1]]))
        x, z = int(i) - WEIT, int(n) - WEIT
        if abs(x) <= 6:                                                                            # da sind das Tor und der Zwinger
            continue
        b.block(x, 3, z, "kalkziegel")
        b.block(x, 4, z, "feuerschale")


def aussen(b: Buehne, o: Oval):
    """Die Außenmauer: unten offene Bögen, darüber Blendbögen mit Bannern, Gesimse, Zinnen."""
    k, s = o.ring, np.abs(o.lage) * o.breit                                                        # Abstand von der Mitte des Jochs in Blöcken
    mauer = k == 12
    b.flach(mauer, 0, "kalkziegel", 12)
    b.flach(mauer & (s > 1.9), 0, "haustein", 4)
    b.flach(mauer & (s > 1.9), 7, "haustein", 11)
    for y in range(0, 5):                                                                         # der Bogen: unten gut drei breit, oben rund
        b.flach(mauer & (s < (1.75 if y < 3 else 1.25 if y == 3 else 0.55)), y, "hohl")
    for y in range(7, 11):
        b.flach(mauer & (s < (1.3 if y < 9 else 0.9 if y == 9 else 0.45)), y, "steinziegel")
    # die Gesimse stehen einen Stein vor
    sims = k == 13
    b.flach(sims & (s > 1.95), 0, "haustein", 10)                                                  # an jedem Pfeiler eine Vorlage, die bis zum oberen Gesims läuft
    b.flach(sims & (s > 1.95), 0, "andesit")
    b.flach(sims & (s > 1.95), 6, "andesit")
    b.flach(sims & (s > 1.95), 12, "kalkstufe_u")
    b.flach(sims, 5, "kalkstufe_o")
    b.flach(sims, 11, "kalkstufe_o")
    b.flach(mauer, 6, "andesit")
    b.flach(mauer, 12, "andesit")
    b.flach(mauer, 13, "zinne")


def segel(b: Buehne, o: Oval):
    """Masten auf der Galerie, dazwischen Sonnensegel über dem oberen Rang: abwechselnd rot und weiß, zur Mitte hin tiefer."""
    k = o.ring
    mast = (k == 11) & (np.abs(o.lage) > 0.5 - 0.5 / o.breit)
    b.flach(mast, 11, "fichtenstamm", 16)
    farbe = o.joch % 2 == 0
    for ring, y in ((12, 17), (11, 17), (10, 16), (9, 16), (8, 15), (7, 15)):
        da = k == ring
        b.flach(da & farbe, y, "rotwolle")
        b.flach(da & ~farbe, y, "weisswolle")
    b.flach((k == 7) & (np.abs(o.lage) < 0.32), 14, "rotwolle")                                    # Zacken am vorderen Rand
    b.flach((k == 7) & (np.abs(o.lage) < 0.32) & farbe, 14, "weisswolle")
    for i, j in np.argwhere(mast):                                                                # oben auf jedem Mast weht eine Fahne
        b.block(i - WEIT, 18, j - WEIT, "fahne_rot" if o.joch[i, j] % 2 else "fahne_blau")


def tor(b: Buehne, o: Oval):
    """Vorn (−z) gehen die Kämpfer hinein: fünf breit, oben rund, mit einem Vorbau aus zwei Türmen; innen ein Fallgitter."""
    k, x, z = o.ring, b.x, b.z
    vorn = z < 0
    ax = np.abs(x)
    b.flach((ax <= 3) & vorn & (k >= 1) & (k <= 12), 0, "kalkziegel", 5)
    for y in range(0, 5):
        b.flach((ax <= (2 if y < 4 else 1)) & vorn & (k >= 1) & (k <= 13), y, "hohl")
    b.flach((ax <= 2) & vorn & (k >= 1) & (k <= 13), -1, "andesit")
    b.flach((ax <= 1) & vorn & (k >= 1) & (k <= 12), -1, "glattstein")
    # der Vorbau: zwei Türme und ein Giebel
    zf = -int(B0 + 13)
    for s in (-1, 1):
        cx = s * 5
        turm = (np.abs(x - cx) <= 1.5) & (np.abs(z - (zf + 0)) <= 1.5)
        b.flach(turm, 0, "haustein", 15)
        b.flach(turm, -1, "andesit")
        for y in (5, 11):
            b.flach((np.abs(x - cx) <= 2) & (np.abs(z - zf) <= 2) & ~turm, y, "kalkstufe_o")
        b.flach(turm, 16, "zinne")
        b.block(cx, 16, zf, "feuerschale")
        b.block(cx, 9, zf - 2, "banner_rot_n")
        b.block(cx, 4, zf - 2, "banner_rot_n")
    giebel = (ax <= 3) & (z >= zf - 1) & (z <= zf + 1)
    b.flach(giebel, 5, "andesit")
    b.flach(giebel, 6, "haustein", 12)
    b.flach(giebel & (ax <= 2), 13, "haustein")
    b.flach(giebel & (ax <= 1), 14, "haustein")
    b.flach((ax <= 3) & (z == zf - 2), 5, "kalkstufe_o")
    for y in range(0, 5):
        b.flach((ax <= (2 if y < 4 else 1)) & (z >= zf - 1) & (z <= zf + 1), y, "hohl")
    for dx in (-1, 0, 1):
        b.block(dx, 11, zf - 2, "banner_blau_n" if dx == 0 else "banner_rot_n")
    for dx in (-2, 0, 2):                                                                         # drei schmale Fenster unter dem Giebel
        for y in (7, 8):
            b.block(dx, y, zf - 1, "steinziegel")
    b.flach((ax <= 3) & (z == zf - 2), 9, "kalkstufe_o")
    # davor ein gepflasterter Platz mit zwei Feuerschalen
    platz = (ax <= 8) & (z >= zf - 7) & (z < zf + 3) & (b.v[:, -1 - UNTEN, :] == 0)
    b.flach(platz, -1, "andesit")
    b.flach(platz & (ax <= 2), -1, "glattstein")
    b.flach(platz & ((ax == 8) | (z == zf - 7)), -1, "kalkziegel")
    for s in (-1, 1):
        for y in range(0, 2):
            b.block(s * 7, y, zf - 6, "haustein")
        b.block(s * 7, 2, zf - 6, "feuerschale")


def bestien(b: Buehne, o: Oval):
    """Gegenüber (+z) kommen die Bestien heraus: ein dunkler Zwinger hinter einem Gitter, drei breit."""
    k, x, z = o.ring, b.x, b.z
    hinten = z > 0
    ax = np.abs(x)
    raum = (ax <= 4) & hinten & (k >= 2) & (k <= 7)
    b.flach((ax <= 5) & hinten & (k >= 2) & (k <= 8), 0, "steinziegel", 3)
    b.flach(raum, 0, "hohl", 3)
    b.flach(raum, -1, "grobe_erde")
    b.flach((ax <= 1) & hinten & (k == 1), 0, "gitter", 2)
    b.flach((ax == 2) & hinten & (k == 1), 0, "haustein", 3)
    b.flach((ax <= 2) & hinten & (k == 1), 3, "haustein")


def loge(b: Buehne, o: Oval):
    """Über dem Tor der Bestien: die Ehrenloge mit drei Thronen, rotem Teppich und einem Dach auf vier Säulen."""
    k, x, z = o.ring, b.x, b.z
    ax = np.abs(x)
    da = (ax <= 5) & (z > 0) & (k >= 2) & (k <= 7)
    b.flach(da, 4, "haustein")
    for y in range(5, 16):
        b.flach(da, y, "hohl")
    b.flach(da & (k >= 2), 4, "fichte")
    b.flach(da & (ax <= 1), 5, "teppich_rot")
    b.flach((ax <= 5) & (z > 0) & (k == 1), 4, "kalkziegel")
    b.flach((ax <= 5) & (z > 0) & (k == 1), 5, "kalkstufe_u")
    zv, zh = int(B0 + 2), int(B0 + 7)
    for dx, was in ((0, 0), (-3, 1), (3, 1)):
        b.block(dx, 5, zh - 2, "thron_n")
    b.flach((ax <= 5) & (z == zh), 5, "kalkziegel", 6)
    for sx in (-5, 5):
        for zz in (zv, zh - 1):
            for y in range(5, 11):
                b.block(sx, y, zz, "fichtenstamm")
    dach = (ax <= 6) & (z >= zv - 1) & (z <= zh)
    b.flach(dach, 11, "rotwolle")
    b.flach(dach & (ax <= 4) & (z >= zv) & (z <= zh - 1), 12, "goldwolle")
    b.flach(dach & (ax <= 2) & (z >= zv + 1) & (z <= zh - 2), 13, "rotwolle")
    b.flach(dach & (z == zv - 1) & (np.abs(x) % 2 == 0), 10, "goldwolle")
    for dx in (-4, -2, 0, 2, 4):
        b.block(dx, 3, int(B0), "banner_blau_n" if dx % 4 == 0 else "banner_rot_n") if abs(dx) > 2 else None


def treppen(b: Buehne, o: Oval):
    """An beiden Enden (±x) steigt ein Gang durch den oberen Rang zum mittleren Umgang; von dort führen Stufen hinunter und hinauf."""
    k, x, z = o.ring, b.x, b.z
    az = np.abs(z)
    for s, rauf in ((-1, "o"), (1, "w")):
        seite = (np.sign(x) == s) & (az <= 1)
        for i, ring in enumerate((12, 11, 10, 9, 8, 7)):
            feld = seite & (k == ring)
            b.flach(feld, 0, "kalkziegel", max(0, i - 1))
            b.flach(feld, i, f"treppe_kalk_{rauf}u")
            b.flach(feld, i + 1, "hohl", i + 3)
        for ring, runter in ((6, 6), (5, 5), (4, 4), (3, 3)):
            b.flach(seite & (k == ring), runter, f"treppe_kalk_{'w' if s < 0 else 'o'}u")
        # neben dem Gang die Stufen zum oberen Rang
        rand = (np.sign(x) == s) & (az == 2)
        b.flach(rand & (k == 7), 7, f"treppe_kalk_{'w' if s < 0 else 'o'}u")
    # Stufen zwischen den Reihen, vorn und hinten je zwei
    for s in (-1, 1):
        for mitte in (-8, 8):
            feld = (np.sign(z) == s) & (np.abs(x - mitte) <= 0.5)
            for ring in (3, 4, 5, 6):
                b.flach(feld & (k == ring), HOCH[ring], f"treppe_kalk_{'n' if s < 0 else 's'}u")


def schmuck(b: Buehne, o: Oval):
    k = o.ring
    mitte = np.abs(o.lage) * o.breit < 0.5
    for i, j in np.argwhere((k == 0) & mitte):                                                    # an der Mauer hängen innen die Wappentücher
        x, z = i - WEIT, j - WEIT
        joch = o.joch[i, j]
        if joch % 2 or abs(x) < 4:
            continue
        seite = ("o" if x < 0 else "w") if abs(x) / A0 > abs(z) / B0 else ("s" if z < 0 else "n")
        dahinter = {"w": (1, 0), "o": (-1, 0), "n": (0, 1), "s": (0, -1)}[seite]
        if b.v[i + dahinter[0], 2 - UNTEN, j + dahinter[1]] in (NUMMER["kalkziegel"], NUMMER["andesit"]):
            b.block(x, 2, z, f"banner_{'rot' if joch % 4 else 'blau'}_{seite}")
    gesehen = set()                                                                               # Laternen im Bogengang
    for i, j in np.argwhere((k == 10) & mitte):
        if o.joch[i, j] not in gesehen and b.v[i, 4 - UNTEN, j] == NUMMER["hohl"] and b.v[i, 5 - UNTEN, j] not in (0, NUMMER["hohl"]):      # (sie braucht etwas, woran sie hängt)
            gesehen.add(o.joch[i, j])
            b.block(i - WEIT, 4, j - WEIT, "laterne_h")
    # an jedem zweiten Pfeiler außen ein Banner im Blendbogen
    for i, j in np.argwhere((k == 13) & mitte):
        x, z = i - WEIT, j - WEIT
        if abs(x) < 9 and z < 0 or b.v[i, 10 - UNTEN, j]:
            continue
        seite = ("w" if x < 0 else "o") if abs(x) / (A0 + 13) > abs(z) / (B0 + 13) else ("n" if z < 0 else "s")
        dahinter = {"w": (1, 0), "o": (-1, 0), "n": (0, 1), "s": (0, -1)}[seite]
        if b.v[i + dahinter[0], 10 - UNTEN, j + dahinter[1]] in (NUMMER["steinziegel"], NUMMER["kalkziegel"], NUMMER["haustein"]):
            b.block(x, 10, z, f"banner_{'rot' if o.joch[i, j] % 2 else 'blau'}_{seite}")


def bauen() -> Buehne:
    b = Buehne("wunder_arena", 33)
    o = Oval(b)
    schale(b, o)
    aussen(b, o)
    segel(b, o)
    bestien(b, o)
    loge(b, o)
    treppen(b, o)
    tor(b, o)
    schmuck(b, o)
    feuer(b, o)
    return b


BLICKE = {"aussen": ((-30, 16, -52), (0, 5, -2)), "vorn": ((0, 3, -48), (0, 8, 0)), "innen": ((0, 2.0, -9), (0, 6, 14)), "rang": ((-17, 9.5, -9), (8, 3, 4)), "oben": ((26, 44, -44), (0, 0, 0)),
          "gang": ((-19.5, 2.0, 8.5), (-14, 2.2, 15)), "loge": ((-5, 6.5, 3), (1, 7, 15)), "seite": ((52, 10, 12), (0, 6, 0))}


def ansehen(b: Buehne, name: str, w: int = 800, h: int = 450):
    from .blick import himmel_malen, sehen
    v = b.v.copy()
    wiese = (v[:, -1 - UNTEN, :] == 0) & (np.hypot(b.x, b.z) <= 90)
    v[:, -1 - UNTEN, :][wiese] = NUMMER["kupfer_gruen"]
    auge, ziel = BLICKE[name]
    return sehen(v, auge, ziel, None, w=w, h=h, feld=70, nullpunkt=(WEIT + 0.5, -UNTEN, WEIT + 0.5), himmel=himmel_malen("#3f78c8", "#a8cdf0", "#e6f0f8", 0.0), nebel="#c8ddf0", nebel_von=120, nebel_bis=500,
                 umgebung=(0.66, 0.70, 0.80))


if __name__ == "__main__":
    from PIL import Image
    bau = bauen()
    namen = sys.argv[2].split(",") if len(sys.argv) > 2 else list(BLICKE)
    bilder = [ansehen(bau, n) for n in namen]
    alles = Image.new("RGB", (1600, 450 * ((len(bilder) + 1) // 2)))
    for i, im in enumerate(bilder):
        alles.paste(im, (i % 2 * 800, i // 2 * 450))
    alles.save(sys.argv[1], quality=88)
    print(bau.zahl(), "Blöcke")
