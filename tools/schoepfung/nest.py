"""
Das Nest der Diebesgilde „Die Elstern“ (Java 2.0, Vorschau 34): ein riesiger, bleicher, hohler Baum voller Glänzendem; im Stamm geht es anderthalb Mal im Kreis hinab in die runde Halle unter den Wurzeln.

Maße: (0, 0, 0) ist der oberste Erdblock unter dem Baum, das Tor liegt im Süden (+z), die Halle im Norden. Was „luft“ ist, bleibt, wie es war; „hohl“ wird ausgehöhlt.
Ansehen: ``python3 -B -m tools.schoepfung.nest AUS.jpg [aussen,halle,thron,treppe,schatz,oben]``, ausgeben: ``python3 -B -m tools.schoepfung nest``.
"""
from __future__ import annotations

import math
import sys

import numpy as np

from .bloecke import NUMMER
from .grund import UNTEN, WEIT, Buehne

#: Boden der Halle (Block, auf dem man steht) und ihre Mitte
TIEF = -12
MITTE = (0.0, -15.0)
RADIUS = 11.5
TUER = 90.0                                                                                      # Süden


def _welle(w, y, *teile):
    """Unregelmäßiger Umriss: Summe einiger Wellen um den Stamm."""
    s = 0.0
    for zahl, stark, versatz, neigung in teile:
        s = s + stark * np.sin(zahl * w + versatz + neigung * y)
    return s


def stamm(b: Buehne):
    def holz(x, y, z):
        w, r = np.arctan2(z, x), np.hypot(x, z)
        aussen = np.where(y < 4, 5.9 - 0.42 * np.maximum(y, -1), 4.3 - 0.045 * (y - 4)) + _welle(w, y, (3, 0.5, 1.1, 0.05), (7, 0.32, 0.4, 0.17), (2, 0.25, 2.0, -0.08))
        innen = np.where(y <= 11, 3.15, 3.15 - 0.9 * (y - 11))
        zacke = 15.0 + _welle(w, 0, (5, 1.5, 0.3, 0), (3, 1.0, 1.9, 0))                            # der Stamm ist oben abgebrochen
        voll = (r <= aussen) & (r > innen) & (y <= zacke)
        rinde = np.sin(w * 11 + 0.5 * np.sin(y * 0.6 + w * 3)) > 0.42
        riss = (np.abs(np.sin(w * 4.0 + 0.9 + 0.06 * y)) < 0.10) & (r > aussen - 0.9)
        return [(voll, "bleich"), (voll & (rinde | riss) & (r > innen + 0.5), "rinde"), ((r <= innen) & (y >= 1) & (y <= 13), "hohl")]
    b.form((-9, -2, -9), (9, 19, 9), holz)
    # das Tor: ein Riss im Stamm, unten breit, oben spitz
    b.form((-3, 1, 2), (3, 6, 9), lambda x, y, z: [((np.abs(x - 0.25 * np.sin(y)) <= 1.75 - 0.30 * y) & (y <= 5), "hohl")])


def ast(b: Buehne, punkte, r0: float, r1: float, rinde: float = 0.35):
    """Ein krummer Ast durch diese Punkte, zum Ende hin dünner; wo er dünn wird, sind es Zweige (Zaun)."""
    p = np.array(punkte, float)
    n = len(p)
    fein = []
    for i in range(n - 1):                                                                       # weich durch die Punkte (Catmull-Rom)
        a, c, d, e = p[max(0, i - 1)], p[i], p[i + 1], p[min(n - 1, i + 2)]
        for t in np.linspace(0, 1, 9, endpoint=i == n - 2):
            fein.append(0.5 * (2 * c + (d - a) * t + (2 * a - 5 * c + 4 * d - e) * t * t + (3 * c - a - 3 * d + e) * t ** 3))
    fein = np.array(fein)
    for i in range(len(fein) - 1):
        u = i / (len(fein) - 1)
        r = r0 + (r1 - r0) * u
        was = "rinde" if b.wuerfel.random() < rinde else "bleich"
        b.rundstab(fein[i], fein[i + 1], r, was)
    return fein


def zweig(b: Buehne, von, nach):
    a, c = np.array(von, float), np.array(nach, float)
    n = int(max(np.abs(c - a))) * 2 + 1
    letzter = None
    for t in np.linspace(0, 1, n):
        q = tuple(int(round(v)) for v in a + (c - a) * t)
        if letzter is not None and sum(abs(i - j) for i, j in zip(q, letzter)) > 1:                # Zäune hängen nur an den Seiten zusammen
            x, y, z = letzter
            for schritt in ((q[0], y, z), (q[0], q[1], z)):
                b.block(*schritt, "bleichzaun", nur_luft=True)
        b.block(*q, "bleichzaun", nur_luft=True)
        letzter = q


AESTE = (
    (((0, 11, 0), (4, 16, -2), (9, 20, -4), (14, 22, -2), (18, 26, 1)), 2.6, 0.8),
    (((0, 11, 0), (-4, 16, -1), (-9, 21, -1), (-13, 27, 1), (-13, 34, 4)), 2.6, 0.7),
    (((0, 11, 0), (-2, 15, 3), (-5, 18, 6), (-7, 21, 9)), 2.1, 1.1),                             # zwei Zinken tragen das große Nest
    (((0, 11, 0), (3, 15, 3), (6, 18, 6), (9, 21, 8)), 2.1, 1.1),
    (((0, 12, 0), (-1, 19, -3), (2, 26, -6), (1, 32, -9), (-2, 37, -10)), 2.4, 0.7),
    (((3, 9, 1), (8, 11, 3), (13, 11, 6), (17, 14, 7)), 1.7, 0.7),
    (((-3, 8, -1), (-8, 10, -3), (-11, 11, -5)), 1.6, 1.0),
    (((-7, 19, -1), (-12, 21, -4), (-16, 24, -6), (-19, 28, -6)), 1.5, 0.6),
    (((2, 21, -4), (7, 27, -9), (11, 30, -13)), 1.4, 0.6),
    (((-2, 19, -3), (-6, 25, -8), (-8, 31, -12)), 1.3, 0.6),
    (((9, 20, -4), (13, 27, -6), (15, 32, -5)), 1.0, 0.5),
    (((-10, 22, -1), (-15, 24, 4), (-19, 26, 7)), 1.1, 0.5),
)
#: an jedem dünnen Ende gabelt sich der Ast: So viele Zweige, so weit
GABELN = 4
#: wo die Schnüre hängen: unter diesen Stellen der Äste (x, z)
SCHNUERE = ((8, -4), (11, -3), (14, -2), (16, 0), (18, 1), (-6, 3), (-7, 5), (-8, 7), (-6, 9), (2, 7), (3, 9), (5, 12), (6, 14), (2, -6), (1, -9), (-2, -10), (7, 3), (10, 4), (13, 6), (15, 7), (17, 7), (-7, -3),
             (-10, -5), (-9, 1), (-12, -1), (-16, -3), (-18, -4), (5, -7), (8, -10), (11, -13), (-5, -7), (-8, -12), (13, -6), (-11, 7), (-15, 9), (-17, 10), (0, 12), (1, 15), (15, -5), (4, -6))
WURZELN = ((20, 11.5, 1.6), (58, 10.0, 1.4), (128, 11.0, 1.5), (168, 12.5, 1.7), (212, 10.5, 1.4), (258, 12.0, 1.6), (305, 11.0, 1.5), (342, 9.5, 1.2))


def krone(b: Buehne):
    for punkte, r0, r1 in AESTE:
        fein = ast(b, punkte, r0, r1)
        richtung = fein[-1] - fein[-4]
        richtung /= np.linalg.norm(richtung)
        for stelle, zahl, weit in ((len(fein) - 1, GABELN, 5.0), (int(len(fein) * 0.72), 2, 4.5), (int(len(fein) * 0.5), 1, 4.0)):
            for _ in range(zahl):
                d = richtung * 0.9 + b.wuerfel.normal(0, 0.75, 3) + np.array([0, 0.45, 0])
                d /= np.linalg.norm(d)
                e = fein[stelle] + d * weit * b.wuerfel.uniform(0.7, 1.15)
                zweig(b, fein[stelle], e)
                if b.wuerfel.random() < 0.6:
                    f = e + (d + b.wuerfel.normal(0, 0.8, 3)) * 2.0
                    zweig(b, e, f)
    for grad, weit, dick in WURZELN:
        w, v = math.radians(grad), math.radians(grad + (9 if grad % 2 else -11))
        ast(b, ((math.cos(w) * 3.6, 3.2, math.sin(w) * 3.6), (math.cos(w) * 6.0, 1.6, math.sin(w) * 6.0), (math.cos(v) * weit * 0.8, 1.0, math.sin(v) * weit * 0.8), (math.cos(v) * weit, -0.8, math.sin(v) * weit)), dick, 0.6, 0.5)
    b.form((-3, 1, 2), (3, 4, 9), lambda x, y, z: [((np.abs(x) <= 1.2) & (y <= 3), "hohl")])      # keine Wurzel vor dem Tor


#: das große Nest in der Krone: Mitte, halbe Weite und Höhe; der Einschlupf schaut über das Tor nach Süden
HORST = (1.0, 24.0, 5.0)
HORST_WEIT, HORST_HOCH = 7.0, 5.6


def horst(b: Buehne):
    """Wie es Elstern bauen: eine Mulde aus Reisig und Lehm, darüber ein lockeres Dach aus Dornzweigen, seitlich der Einschlupf; drinnen brennt Licht, und es glänzt."""
    cx, cy, cz = HORST
    v, x, y, z = b.fenster((cx - 11, cy - 9, cz - 11), (cx + 11, cy + 9, cz + 11))
    dx, dy, dz = x - cx, y - cy, z - cz
    w = np.arctan2(dz, dx)
    beule = 0.05 * np.sin(5 * w + 1.3) + 0.04 * np.sin(9 * w + dy * 0.9) + 0.03 * np.sin(3 * w - dy)
    q = np.sqrt((dx / HORST_WEIT) ** 2 + (dy / HORST_HOCH) ** 2 + (dz / HORST_WEIT) ** 2) + beule
    u = b.wuerfel.random(q.shape)
    weg = np.sqrt(dx ** 2 + dy ** 2 + dz ** 2) + 1e-6
    loch = ((dx * 0.26 + (dy - 0.3) * 0.10 + dz * 0.96) / weg > 0.90) & (dy > -1.6) & (dy < 2.8)      # der Einschlupf
    holz = np.isin(v, (NUMMER["bleich"], NUMMER["rinde"]))
    v[(q < 1.02) & ~holz] = 0                                                                     # keine Zweige mitten hindurch
    mulde = (q <= 1.0) & ((q > 0.76) | (dy < -2.4)) & (dy <= 0.4) & ~(loch & (dy > -1.6)) & ~holz
    dach = (q <= 1.0) & (q > 0.82) & (dy > 0.4) & ~loch & ~holz
    for maske, stoff in ((mulde, "wurzel"), (mulde & (u < 0.30), "schlammwurzel"), (mulde & (u > 0.78), "reisigholz"), (mulde & (dy < -2.4) & (q < 0.8), "lehm"),
                         (dach & (u < 0.74), "wurzel"), (dach & (u < 0.13), "reisigholz"), (dach & (u > 0.66) & (u < 0.80), "reisigzaun")):
        v[maske] = NUMMER[stoff]
    for _ in range(120):                                                                          # überall stehen Reiser heraus
        a, h = b.wuerfel.uniform(0, math.tau), b.wuerfel.uniform(-0.75, 0.85)
        n = np.array([math.cos(a) * math.sqrt(1 - h * h), h, math.sin(a) * math.sqrt(1 - h * h)])
        if n[2] > 0.72 and abs(n[0]) < 0.6 and -0.3 < h < 0.5:
            continue
        p = np.array([cx, cy, cz]) + n * (HORST_WEIT, HORST_HOCH, HORST_WEIT) * 0.95
        quer = np.cross(n, b.wuerfel.normal(0, 1, 3))
        r = n * 0.55 + quer / np.linalg.norm(quer) * 0.85 + np.array([0, 0.12, 0])
        spitze = p + r * b.wuerfel.uniform(1.6, 3.4)
        b.rundstab(p, spitze, 0.45, "wurzel" if b.wuerfel.random() < 0.72 else "reisigholz")
    boden = int(cy - 2)
    for _ in range(40):                                                                           # was sie zusammengetragen haben
        a, r = b.wuerfel.uniform(0, math.tau), b.wuerfel.uniform(0.6, 4.6)
        i, k = round(cx + math.cos(a) * r), round(cz + math.sin(a) * r)
        if b.v[i + WEIT, boden - UNTEN, k + WEIT] == 0 and b.v[i + WEIT, boden - 1 - UNTEN, k + WEIT] in (NUMMER["lehm"], NUMMER["schlammwurzel"], NUMMER["wurzel"]):
            b.block(i, boden, k, "elsternnest" if _ < 5 else ("muenzen_2", "muenzen_1", "kelch", "muenzen_3", "muenzen_1")[_ % 5])
    oben = next((h for h in range(int(cy), int(cy + 8)) if b.v[int(cx) + WEIT, h - UNTEN, int(cz) + WEIT]), None)
    if oben is not None:                                                                          # unter dem Dach hängt eine Laterne
        b.block(cx, oben, cz, "wurzel")
        b.block(cx, oben - 1, cz, "kette")
        b.block(cx, oben - 2, cz, "laterne_h")
    b.block(cx, cy - 1, cz, "licht_14", nur_luft=True)
    dunkel = (NUMMER["wurzel"], NUMMER["schlammwurzel"], NUMMER["reisigholz"], NUMMER["lehm"])
    for n, (i, k) in enumerate(((-4, 9), (-2, 11), (1, 11), (4, 10), (6, 8), (-5, 6), (7, 4), (2, 8), (-1, 7), (5, 6))):      # und unten baumelt es
        y = next((h for h in range(12, 26) if b.v[i + WEIT, h + 1 - UNTEN, k + WEIT] in dunkel and not b.v[i + WEIT, h - UNTEN, k + WEIT]), None)
        if y is not None:
            for h in range(n % 4):
                b.block(i, y - h, k, "kette", nur_luft=True)
            b.block(i, y - n % 4, k, "tand", nur_luft=True)


def laub(b: Buehne):
    """Ein paar letzte Blätter an den Zweigen, und von den Ästen hängt bleiches Moos."""
    zaun = np.argwhere(b.v == NUMMER["bleichzaun"])
    for i, j, k in zaun[b.wuerfel.random(len(zaun)) < 0.16]:
        for _ in range(int(b.wuerfel.integers(2, 6))):
            p = np.array([i, j, k]) + np.rint(b.wuerfel.normal(0, 0.85, 3)).astype(int)
            if b.v[tuple(p)] == 0:
                b.v[tuple(p)] = NUMMER["blatt"]
    for i, j, k in np.argwhere(np.isin(b.v, (NUMMER["bleich"], NUMMER["rinde"], NUMMER["blatt"]))):
        y = j + UNTEN
        x, z = i - WEIT, k - WEIT
        if y < 10 or b.v[i, j - 1, k] or math.hypot(x, z) < 4.5 and z > 0 or b.wuerfel.random() > 0.24:
            continue
        lang = int(min(b.wuerfel.integers(1, 6), b.wuerfel.integers(1, 6)))
        for h in range(1, lang + 1):
            if b.v[i, j - h, k] or j - h + UNTEN < 7:
                lang = h - 1
                break
        for h in range(1, lang + 1):
            b.v[i, j - h, k] = NUMMER["moos_spitze" if h == lang else "moos_h"]


def unten_frei(b: Buehne, x: int, z: int, hoch: int, tief: int) -> int | None:
    """Die unterste Stelle eines Asts über (x, z): der erste leere Block darunter."""
    for y in range(tief, hoch):
        if b.v[x + WEIT, y - UNTEN, z + WEIT] == 0 and b.v[x + WEIT, y + 1 - UNTEN, z + WEIT] in (NUMMER["bleich"], NUMMER["rinde"], NUMMER["bleichzaun"]):
            return y
    return None


def tand(b: Buehne):
    for i, (x, z) in enumerate(SCHNUERE):
        y = unten_frei(b, x, z, 40, 8)
        if y is None:
            continue
        kette = i % 3
        for k in range(kette):
            b.block(x, y - k, z, "kette")
        b.block(x, y - kette, z, "tand")
    for x, y, z in ((11, 20, -3), (-7, 22, 5), (2, 24, -5), (10, 11, 4), (-13, 20, -2)):            # Elsternnester auf den Gabeln
        for h in range(y, y + 9):
            if b.v[x + WEIT, h - UNTEN, z + WEIT] == 0 and b.v[x + WEIT, h - 1 - UNTEN, z + WEIT] in (NUMMER["bleich"], NUMMER["rinde"]):
                b.block(x, h, z, "elsternnest")
                break


def treppe(b: Buehne):
    """Anderthalb Umdrehungen hinab, 24 halbe Stufen; in der Mitte eine Kette mit Laternen."""
    ende = TIEF + 1

    def schacht(x, y, z):
        r = np.hypot(x, z)
        u = b.wuerfel.random(r.shape)
        wand = (r > 3.15) & (r <= 4.7) & (y <= 0)
        return [(wand, "wurzelerde"), (wand & (u < 0.34), "schlammwurzel"), (wand & (u > 0.72), "bleich"), (wand & (u > 0.90), "rinde"), ((r <= 3.15) & (y <= 0), "hohl")]
    b.form((-6, TIEF, -6), (6, 0, 6), schacht)
    b.form((-5, TIEF, -5), (5, TIEF, 5), lambda x, y, z: [(np.hypot(x, z) <= 4.7, "lehm")])
    for x in range(-3, 4):
        for z in range(-3, 4):
            r = math.hypot(x, z)
            if r > 3.3 or (x == 0 and z == 0):
                continue
            g = (math.degrees(math.atan2(z, x)) - TUER) % 360.0                                    # vom Tor aus im Uhrzeigersinn (nach Westen) hinab
            for k in range(2):
                t = g + 360.0 * k
                if t < 24.0 or g > 336.0 and k == 0 and t < 24.0:
                    hoehe = 0.0
                else:
                    hoehe = -round((t - 24.0) / 516.0 * 24.0) / 2.0
                if t > 548.0 or 1 + hoehe < ende:
                    continue
                oben = 1.0 + hoehe                                                                  # so hoch steht man
                y = math.floor(oben - 1e-6) if oben % 1 else int(oben) - 1
                b.block(x, y, z, "bleichstufe_u" if oben % 1 else "bleichstufe_o")
    for x, z in ((-1, 3), (0, 3), (1, 3), (-1, 4), (0, 4), (1, 4), (0, 5), (-1, 5), (1, 5), (0, 2), (1, 2)):   # die Schwelle
        b.block(x, 0, z, "bleichbrett")
    for y in range(TIEF + 4, 13):
        b.block(0, y, 0, "laterne_h" if y in (TIEF + 4, -3, 2, 7) else "kette")


def halle(b: Buehne):
    mx, mz = MITTE
    u = b.rauschen(2.2, 11)

    def raum(x, y, z):
        dx, dz = x - mx, z - mz
        w = np.arctan2(dz, dx)
        rr = RADIUS + _welle(w, 0, (3, 0.5, 0.7, 0), (5, 0.4, 2.0, 0), (9, 0.25, 0.0, 0))
        hoch = 8.4 + 0.5 * np.sin(x * 0.7) * np.cos(z * 0.6)
        innen = (dx / rr) ** 2 + (dz / rr) ** 2 + ((y - TIEF) / hoch) ** 2
        aussen = (dx / (rr + 1.9)) ** 2 + (dz / (rr + 1.9)) ** 2 + ((y - TIEF) / (hoch + 1.7)) ** 2
        zufall = b.wuerfel.random(x.shape)
        schale = (aussen <= 1.0) & (y >= TIEF - 1)
        return [(schale, "wurzelerde"), (schale & (zufall < 0.30), "grobe_erde"), (schale & (zufall > 0.62), "lehm"), (schale & (zufall > 0.88), "stein"), (schale & (zufall < 0.07), "schlammwurzel"),
                ((innen <= 1.0) & (y > TIEF), "hohl")]
    b.form((mx - 15, TIEF - 1, mz - 15), (mx + 15, 0, mz + 15), raum)

    def kammer(cx, cz, rx, ry, rz):
        def fn(x, y, z):
            q = ((x - cx) / rx) ** 2 + ((z - cz) / rz) ** 2 + ((y - TIEF) / ry) ** 2
            p = ((x - cx) / (rx + 1.6)) ** 2 + ((z - cz) / (rz + 1.6)) ** 2 + ((y - TIEF) / (ry + 1.5)) ** 2
            zufall = b.wuerfel.random(x.shape)
            leer = np.isin(b.fenster((cx - rx - 3, TIEF - 1, cz - rz - 3), (cx + rx + 3, TIEF + ry + 3, cz + rz + 3))[0], (NUMMER["hohl"],))
            wand = (p <= 1.0) & ~leer & (y >= TIEF - 1)
            return [(wand, "wurzelerde"), (wand & (zufall < 0.35), "lehm"), (wand & (zufall > 0.8), "stein"), ((q <= 1.0) & (y > TIEF), "hohl")]
        b.form((cx - rx - 3, TIEF - 1, cz - rz - 3), (cx + rx + 3, TIEF + ry + 3, cz + rz + 3), fn)
    kammer(mx - 14.5, mz + 1.0, 5.6, 5.6, 4.8)                                                     # Schlafkammer
    kammer(mx + 15.0, mz + 1.0, 5.6, 5.8, 4.8)                                                     # Schatzkammer

    # ---- der Boden: Lehm, in der Mitte Dielen im Kreis, darauf der Teppich (schwarz, weiß, blau: die Farben einer Elster)
    dx, dz = b.x - mx, b.z - mz
    r, w = np.hypot(dx, dz), np.degrees(np.arctan2(dz, dx)) % 360
    grund = (b.v[:, TIEF + 1 - UNTEN, :] == NUMMER["hohl"]) | (r < 9)
    grund |= np.hypot(b.x, b.z) <= 3.2
    b.misch(grund, TIEF, [("lehm", 0.5), ("grobe_erde", 0.3), ("wurzelerde", 0.2)])
    b.flach(grund & (u > 0.66), TIEF, "stein")
    b.flach(r <= 6.4, TIEF, "dunkelbrett")
    b.flach((r <= 6.4) & (r > 5.5), TIEF, "bleichbrett")
    b.flach((np.abs(b.x) <= 1.3) & (b.z <= -3) & (b.z >= mz + 5), TIEF, "bleichbrett")
    for innen, aussen, farbe in ((0.0, 2.3, "blau"), (2.3, 3.3, "weiss"), (3.3, 4.7, "schwarz")):  # (kein Kreuz in der Mitte)
        b.flach((r >= innen) & (r < aussen) & (b.v[:, TIEF + 1 - UNTEN, :] == NUMMER["hohl"]), TIEF + 1, f"teppich_{farbe}")

    # ---- die Wurzeln des Baums wachsen durch die Decke bis auf den Boden
    for grad, weit, dick in ((38, 8.2, 1.15), (142, 8.2, 1.2), (222, 8.6, 1.25), (318, 8.6, 1.2), (200, 9.6, 0.75)):                                                              # (keine vor den Kammern und dem Bogen)
        q = math.radians(grad)
        px, pz = mx + math.cos(q) * weit, mz + math.sin(q) * weit
        ast(b, ((mx + math.cos(q) * weit * 0.45, TIEF + 8.5, mz + math.sin(q) * weit * 0.45), (mx + math.cos(q) * weit * 0.86, TIEF + 6.0, mz + math.sin(q) * weit * 0.86), (px, TIEF + 3.0, pz),
                (px + math.cos(q) * 0.5, TIEF + 0.6, pz + math.sin(q) * 0.5)), dick * 1.15, dick, 0.5)
        for k in range(5):                                                                       # Ausläufer am Boden
            a = q + k * 1.256
            b.rundstab((px, TIEF + 1, pz), (px + math.cos(a) * 1.9 * dick, TIEF + 0.5, pz + math.sin(a) * 1.9 * dick), 0.5, "rinde" if k % 2 else "bleich")


def bogen(b: Buehne):
    """Der Bogen von der Treppe in die Halle: erst, wenn Halle und Schacht stehen (der Schacht hat eine Wand)."""
    def fn(x, y, z):
        offen = (np.abs(x) <= 1.9) & (y - TIEF <= 4.3 - 0.35 * np.abs(x) ** 1.5) & (np.hypot(x, z) > 2.9)
        rahmen = (np.abs(x) <= 2.9) & (y - TIEF <= 5.4 - 0.35 * np.abs(x) ** 1.3) & (z <= -4) & (z >= -6)
        return [(rahmen & ~offen, "rinde"), (offen, "hohl")]
    b.form((-3, TIEF + 1, -8), (3, TIEF + 6, -3), fn)


def einrichten(b: Buehne):
    mx, mz = MITTE
    # ---- das Podest der Elster im Norden, dahinter ein Kranz aus Wurzeln
    tx, tz = mx, mz - 8.6
    r = np.hypot(b.x - tx, b.z - tz)
    frei = b.v[:, TIEF + 1 - UNTEN, :] != 0
    b.flach((r <= 4.6) & frei, TIEF + 1, "dunkelstufe_u")
    b.flach((r <= 3.4) & frei, TIEF + 1, "dunkelbrett")
    for h in range(1, 9):
        for g in range(-78, 79, 3):
            if h > 7 - abs(g) * 0.03 and b.wuerfel.random() < 0.55:
                continue
            a = math.radians(-90 + g)
            weit = 4.3 - 0.10 * h
            x, z = round(tx + math.cos(a) * weit), round(tz + math.sin(a) * weit * 0.72)
            if b.wuerfel.random() < 0.86:
                b.block(x, TIEF + 1 + h, z, "wurzel" if (g + h) % 4 else "bleich")
    for x in (-3, 3):                                                                            # zwei blaue Laternen
        for h in range(TIEF + 6, TIEF + 10):
            if b.v[x + WEIT, h - UNTEN, int(tz) + 1 + WEIT] == NUMMER["hohl"]:
                b.block(x, h, int(tz) + 1, "kette")
        b.block(x, TIEF + 5, int(tz) + 1, "seelenlaterne_h")

    for x, z in ((-3, int(tz) + 2), (3, int(tz) + 2), (-3, int(tz) - 1), (3, int(tz) - 1)):          # Kerzen zu beiden Seiten ihres Sessels
        if b.v[x + WEIT, TIEF + 2 - UNTEN, z + WEIT] == NUMMER["hohl"] and b.v[x + WEIT, TIEF + 1 - UNTEN, z + WEIT] == NUMMER["dunkelbrett"]:
            b.block(x, TIEF + 2, z, "kerzen")

    # ---- Licht: Laternen an Ketten unter der Decke
    for x, z, h in ((-4, -12, 6), (5, -16, 5), (-3, -19, 6), (3, -9, 5), (-14, -14, 4), (15, -14, 4)):
        y = TIEF + h
        while y < 0 and b.v[x + WEIT, y + 1 - UNTEN, z + WEIT] == NUMMER["hohl"]:
            b.block(x, y + 1, z, "kette")
            y += 1
        b.block(x, TIEF + h, z, "laterne_h")

    # ---- Fässer, Kerzen, Münzen an den Wänden
    for i, (g, weit) in enumerate(((60, 9.9), (66, 9.0), (74, 10.1), (118, 9.6), (125, 10.2), (160, 8.9), (200, 9.0), (208, 9.9), (236, 9.9), (300, 10.0), (308, 9.2), (340, 9.1), (24, 9.4))):
        x, z = round(mx + math.cos(math.radians(g)) * weit), round(mz + math.sin(math.radians(g)) * weit)
        if b.v[x + WEIT, TIEF + 1 - UNTEN, z + WEIT] != NUMMER["hohl"]:
            continue
        b.block(x, TIEF + 1, z, "fass" if i % 3 else "fass_s")
        oben = b.v[x + WEIT, TIEF + 2 - UNTEN, z + WEIT] == NUMMER["hohl"]
        if oben:
            b.block(x, TIEF + 2, z, ("kerzen", "fass", "kelch", "kerzen", "muenzen_2")[i % 5])
            if i % 5 == 1 and b.v[x + WEIT, TIEF + 3 - UNTEN, z + WEIT] == NUMMER["hohl"]:
                b.block(x, TIEF + 3, z, "kerzen")
    # ---- die Schatzkammer: ein Gitter mit offener Tür, dahinter Haufen von Münzen und die Truhe mit dem Diebesgut
    gx = int(mx + 10)
    for z in range(int(mz) - 4, int(mz) + 7):
        for y in range(TIEF + 1, TIEF + 7):
            if b.v[gx + WEIT, y - UNTEN, z + WEIT] == NUMMER["hohl"] and not (z in (int(mz) + 1, int(mz) + 2) and y <= TIEF + 3):
                b.block(gx, y, z, "gitter")
    for x in range(gx + 1, gx + 11):
        for z in range(int(mz) - 5, int(mz) + 7):
            if b.v[x + WEIT, TIEF + 1 - UNTEN, z + WEIT] != NUMMER["hohl"]:
                continue
            d = math.hypot(x - (gx + 6.5), (z - (mz + 1)) * 0.9)
            an_wand = sum(b.v[x + i + WEIT, TIEF + 1 - UNTEN, z + j + WEIT] not in (NUMMER["hohl"],) and not (x + i == gx) for i, j in ((1, 0), (0, 1), (0, -1)))
            h = int(round(1.2 * an_wand + 3.4 * (d / 5.0) - 1.6 + b.wuerfel.random() * 1.8))
            if abs(z - (mz + 1)) <= 1.0 and x < gx + 8:
                h = min(h, 1 if b.wuerfel.random() < 0.3 else 0)
            if h > 0:
                b.block(x, TIEF + 1, z, f"muenzen_{min(7, h)}")
    b.block(gx + 8, TIEF + 1, int(mz) + 1, "truhe_wr")                                            # (eine Doppeltruhe: die nördliche Hälfte ist die rechte)
    b.block(gx + 8, TIEF + 1, int(mz) + 2, "truhe_wl")
    # ---- Pfosten für die Hängematten (vier Blöcke auseinander)
    for x, z in ((-17, -12), (-13, -11), (-17, -16), (-13, -17)):
        for y in range(TIEF + 1, TIEF + 4):
            b.block(x, y, z, "bleichzaun")

    # ---- Glänzendes unter der Decke der Halle, dazwischen feine Wurzeln
    n = 0
    for _ in range(900):
        a, q = b.wuerfel.random() * math.tau, math.sqrt(b.wuerfel.random()) * 10.5
        x, z = round(mx + math.cos(a) * q), round(mz + math.sin(a) * q)
        y = next((h for h in range(0, TIEF + 3, -1) if b.v[x + WEIT, h - UNTEN, z + WEIT] == NUMMER["hohl"]), None)
        if y is None or b.v[x + WEIT, y + 1 - UNTEN, z + WEIT] in (0, NUMMER["kette"], NUMMER["hohl"]):
            continue
        if n < 20 and y >= TIEF + 5:
            b.block(x, y, z, "kette" if y > TIEF + 6 else "tand")
            if y > TIEF + 6:
                b.block(x, y - 1, z, "tand")
            n += 1
        elif _ % 3 == 0:
            b.block(x, y, z, "haengewurzel")

    # ---- die Glöckchen: so tief gespannt, dass nur wer sich duckt, darunter durchkommt (je eine Reihe)
    for x in (-1, 0, 1):
        b.block(x, 2, 5, "glocke_x")                                                              # im Tor
        b.block(x, TIEF + 2, -5, "glocke_x")                                                      # am Fuß der Treppe
    for z in (int(mz) + 1, int(mz) + 2):
        b.block(gx, TIEF + 2, z, "glocke_z")                                                      # vor dem Schatz


def bauen() -> Buehne:
    b = Buehne("nest", 21)
    stamm(b)
    krone(b)
    horst(b)
    halle(b)
    treppe(b)
    bogen(b)
    stamm_innen = b.fenster((-4, 1, -4), (4, 13, 4))
    v, x, y, z = stamm_innen
    leer = (np.hypot(x, z) <= 3.1) & np.isin(v, (NUMMER["bleich"], NUMMER["rinde"])) & (y <= 11)
    v[leer] = NUMMER["hohl"]
    for yy in range(3, 13):
        b.block(0, yy, 0, "laterne_h" if yy in (7,) else "kette")
    einrichten(b)
    tand(b)
    laub(b)
    # ---- die Halle ist nicht stockfinster: Zwischen den Laternen hängt noch etwas Licht, das niemand sieht
    for x, y, z, hell in ((0, 4, -15, 14), (-6, 4, -11, 14), (6, 4, -11, 14), (-6, 4, -19, 14), (6, 4, -19, 14), (0, 4, -21, 14), (0, 4, -7, 14), (-15, 2, -14, 12), (15, 3, -14, 14), (11, 3, -14, 12), (-11, 3, -14, 12),
                          (-3, 2, -22, 14), (3, 2, -22, 14)):
        if b.v[x + WEIT, TIEF + y - UNTEN, z + WEIT] == NUMMER["hohl"]:
            b.block(x, TIEF + y, z, f"licht_{hell}")
    return b


BLICKE = {"aussen": ((16, 4, 38), (0, 18, 0)), "halle": ((0.3, TIEF + 3.4, -6.5), (0.0, TIEF + 2.6, -24)), "thron": ((2.5, TIEF + 2.8, -15.0), (0, TIEF + 3.4, -24)), "treppe": ((2.0, 2.6, 2.2), (-1.5, -4.0, -1.5)),
          "schatz": ((4, TIEF + 2.8, -14.0), (17, TIEF + 1.6, -14)), "tor": ((3.5, 2.6, 13), (0, 4.0, 0)), "zurueck": ((0, TIEF + 4.0, -23), (0, TIEF + 2.6, -4)), "krone": ((-22, 14, 16), (0, 22, 0)), "horst": ((7, 24.5, 24), (1, 23.5, 5)), "vorn": ((-9, 3, 36), (0, 18, 0))}


def ansehen(b: Buehne, name: str, w: int = 800, h: int = 450):
    """Für die Vorschau kommt ein Stück Wiese und Erde drumherum; unter der Erde leuchtet nur, was leuchtet."""
    from .blick import himmel_malen
    v = b.v.copy()
    erde = (v == 0)
    erde[:, 1 - UNTEN:, :] = False
    erde[:, :-20 - UNTEN, :] = False
    erde &= (np.hypot(b.x, b.z) <= 70)[:, None, :]
    v[erde] = NUMMER["grobe_erde"]
    wiese = b.v[:, 0 - UNTEN, :] == 0
    wiese[np.hypot(b.x, b.z) > 70] = False
    v[:, 0 - UNTEN, :][wiese] = NUMMER["kupfer_gruen"]
    from .blick import sehen
    drin = BLICKE[name][0][1] < 1
    art = dict(umgebung=(0.62, 0.55, 0.48), sonnenfarbe=(0.5, 0.42, 0.3), himmel=himmel_malen("#101018", "#181820", "#202028")) if drin else dict(himmel=himmel_malen("#0c1230", "#28386a", "#54689a", 1.0), umgebung=(0.42, 0.48, 0.66),
                                                                                                                                            sonnenfarbe=(0.62, 0.70, 0.95), nebel="#54689a")
    return sehen(v, *BLICKE[name], w=w, h=h, feld=78.0, nullpunkt=(WEIT + 0.5, -UNTEN, WEIT + 0.5), **art)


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
