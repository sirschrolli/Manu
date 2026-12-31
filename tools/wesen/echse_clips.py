"""
Die Bewegungen der Geckos und Echsen (2.0, Teil 7). Sie stehen für die Spinnen, wenn jemand keine sehen mag; der Server weiß davon nichts. Darum hat jede Echse genau dieselben
Bewegungen mit denselben Längen und Marken wie ihre Spinne ({@link #pruefe}) – nur auf Echsenart: Sie schlängeln beim Gehen, züngeln, blinzeln, der Schwanz schwingt mit. Das
Gehen selbst macht wie bei den Spinnen das Spiel (client/beast/SpiderGait).

    python3 echse_clips.py bogen AUS.jpg ART [CLIP …]       jede Bewegung in acht Bildern
    python3 echse_clips.py pruefe                           Längen und Marken gegen die Spinnen
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import Clip, Haltung, bogen_, kf, nach  # noqa: E402
from echse import ARTEN, stelle  # noqa: E402
import echse_nest  # noqa: E402, F401  (die Echsen der Dungeons und die großen stehen in derselben Liste)
from echse_nest_clips import huelle, nest  # noqa: E402

DECKEL = ("tarnung", "moosdeckel")


class Wer:
    def __init__(self, w):
        self.w = w
        sp = w.info["spinne"]
        self.hoch = float(w.knochen["leib"].um[1])
        self.reich = float(np.mean([sum(v[1]) for v in sp.values()]))
        self.g = self.reich / 14.1                                                  # so viel größer als ein gewöhnlicher Gecko
        self.beine = list(sp)
        self.fuss = {k: np.array(v[2], float) for k, v in sp.items()}
        self.vorn, self.hinten = [k for k in sp if k[1] == "1"], [k for k in sp if k[1] == "2"]
        self.kz = float(w.knochen["kopf"].um[2])


def s_(k: str) -> int:
    return 1 if k[0] == "l" else -1


def frei(h: Haltung, k: str, weg, wie=1.0, streck=0.0) -> None:
    """Bein k löst sich vom Boden: Sein Fuß will {@code weg} vom Ruheplatz fort ({@code wie}: 0 steht, 1 ganz frei)."""
    h.o["f_" + k] = np.array(weg, float)
    h.s["f_" + k] = np.array([1.0 - min(1.0, max(0.0, wie)), 1.0 - streck, 1.0])


def schwanz(h: Haltung, hoch=0.0, seit=0.0, welle=0.0, hz=0.5, ph=0.0, wechsel=0.0) -> None:
    """Der Schwanz: {@code hoch} hebt ihn, {@code seit} rollt ihn zur Seite ein, {@code welle} läuft an ihm entlang, {@code wechsel} knickt ihn hin und her."""
    for i in range(1, 6):
        h.dreh(f"schwanz{i}", hoch * (1.25 - 0.15 * i), seit * (0.55 + 0.18 * i) + welle * h.welle(hz, ph - 0.14 * i) + wechsel * (1 if i % 2 else -1), 0)


def lid(h: Haltung, zu: float) -> None:
    """Die Augen: 0 offen, 1 zu."""
    h.gross("augen", 1, 1 - 0.93 * min(1.0, max(0.0, zu)), 1)


def leben(h: Haltung, a: Wer, k=1.0, zwinkert=()) -> None:
    """Was nie aufhört: Die Kehle pumpt, der Schwanz schwingt, ab und zu ein Blinzeln."""
    h.schieb("leib", 0, h.welle(0.5) * 0.10 * a.g * k, 0)
    h.gross("kiefer", 1 + 0.03 * h.welle(1.25), 1 + 0.10 * h.welle(1.25), 1)
    schwanz(h, 0, 0, 6.0 * k, 0.25)
    for t0 in zwinkert:
        lid(h, 1.4 * bogen_((h.t - t0) / 5))


def maul(h: Haltung, auf: float) -> None:
    """Das Maul: 0 zu, 1 weit offen."""
    h.dreh("kiefer", 27 * auf, 0, 0)
    h.dreh("kopf", -11 * auf, 0, 0)


def zunge(h: Haltung, k: float, x=0.0, y=0.0, lang=1.0) -> None:
    """Die Zunge: so weit ist sie draußen (0–1), wohin sie sich biegt."""
    if k <= 0.02:
        return
    h.s["zunge"] = np.array([1.0, 1.0, max(0.05, k * lang)])
    h.s["zungenspitze"] = np.array([1.0, 1.0, 1.0 / max(0.05, k * lang)])
    h.dreh("zunge", x, y, 0)


def zunge_nach(h: Haltung, a: Wer, ziel, k: float) -> None:
    """Die Zunge schnellt zum Ort {@code ziel} (k: 0 im Maul, 1 dort). Erst Kopf und Leib stellen."""
    if k <= 0.02:
        return
    m, v = h.lage("kiefer")
    p = m @ a.w.knochen["zunge"].um.astype(float) + v
    d = np.array(ziel, float) - p
    l = float(np.linalg.norm(d))
    z = d / l
    x = np.cross([0.0, 1.0, 0.0], z)
    x /= max(1e-6, np.linalg.norm(x))
    r = np.stack([x, np.cross(z, x), z], axis=1)
    f = max(0.05, k * l / a.w.info["zunge"])
    h.r["zunge"] = np.linalg.inv(m) @ r
    h.s["zunge"], h.s["zungenspitze"] = np.array([1.0, 1.0, f]), np.array([1.0, 1.0, 1.0 / f])


def alle(name: str) -> tuple:
    """Alle Bewegungen einer Art."""
    w = ARTEN[name][0]()
    a = Wer(w)
    g, hoch = a.g, a.hoch
    vorn, hinten = a.vorn, a.hinten
    stelzt = name == "dunkel"

    def zu(h, k, x, y, z, wie=1.0, streck=0.0):
        """Fuß k nach (x zur Seite hinaus, y, z) – von der Mitte aus gemessen."""
        frei(h, k, np.array([s_(k) * x, y, z]) - a.fuss[k], wie, streck)

    def ruhe(h):
        leben(h, a, 1.0, (50,))
        t = h.t
        h.dreh("kopf", h.welle(0.25) * 2, h.welle(0.25, 0.2) * 5, 0)
        for k, t0 in ((vorn[0], 24), (hinten[1], 63)):
            u = (t - t0) / 9
            if 0 < u < 1:
                frei(h, k, (0, 1.5 * g * bogen_(u), 1.0 * g * bogen_(u)), min(1.0, 3 * bogen_(u)))
        if stelzt:                                                                   # das Chamäleon wiegt sich wie ein Blatt im Wind, der Schwanz ist eingerollt
            h.schieb("leib", h.welle(0.5, 0.1) * 0.5, 0, h.welle(0.5) * 0.9)
            schwanz(h, -30, 0)

    def umsehen(h):
        leben(h, a, 0.8, (22, 74))
        t, d = h.t, h.dauer
        gier = kf(t, (0, 0), (9, 24), (34, 24), (44, -26), (d - 10, -26), (d, 0))
        h.dreh("leib", 0, gier * 0.25, 0)
        h.dreh("kopf", -5 * kf(t, (0, 0.0), (8, 1.0), (d - 8, 1.0), (d, 0.0)), gier, gier * -0.2)
        # er leckt sich übers Auge
        k = kf(t, (50, 0.0), (55, 1.0), (62, 1.0), (67, 0.0))
        maul(h, 0.35 * k)
        zunge(h, k, -78 - 14 * math.sin(t * 0.9), -26 - 14 * math.cos(t * 0.9), 1.05)
        # und züngelt
        k = kf(t, (12, 0.0), (15, 1.0), (24, 1.0), (27, 0.0))
        maul(h, 0.16 * k)
        zunge(h, k, 10 * math.sin(t * 1.6), 0, 0.9)
        if stelzt:
            schwanz(h, -30, 0)

    def schlaengeln(h, k):
        """Der Leib biegt sich im Takt der Schritte, der Kopf bleibt vorn. (Bei 0 setzt das linke Vorderbein weit vorn auf – der Takt der Füße, SpiderGait#pace.)"""
        ph = 2 * math.pi * h.t / h.dauer
        s = -math.cos(ph)
        h.dreh("leib", 0, 8 * k * s, math.sin(ph) * 1.5)
        h.dreh("huefte", 0, -15 * k * s, 0)
        h.dreh("kopf", 0, -8 * k * s, 0)
        h.schieb("leib", -0.5 * k * s * g, abs(math.sin(ph)) * 0.18 * g, 0)
        for i in range(1, 6):
            h.dreh(f"schwanz{i}", 0, -13 * k * math.cos(ph - 0.75 * i), 0)

    def gang(h):
        h.gross("kiefer", 1, 1 + 0.08 * h.welle(1.25), 1)
        schlaengeln(h, 1.0 if not stelzt else 0.35)
        if stelzt:
            schwanz(h, -30, 0)
            h.schieb("leib", 0, 0, 1.0 * math.sin(4 * math.pi * h.t / h.dauer))

    def lauf(h):
        schlaengeln(h, 1.35 if not stelzt else 0.4)
        h.schieb("leib", 0, -0.35 * g, 0)
        h.dreh("leib", 2, 0, 0)
        schwanz(h, 5 if not stelzt else -22)

    def treffer(h):
        t = h.t
        k = kf(t, (0, 0.0), (1.5, 1.0, "a"), (h.dauer, 0.0))
        h.schieb("leib", 0, -1.2 * g * k, -1.6 * g * k)
        h.dreh("leib", -8 * k, 7 * k, 8 * k)
        h.dreh("kopf", 6 * k, -14 * k, 0)
        lid(h, 1.0 * k)
        maul(h, 0.7 * k)
        schwanz(h, 10 * k, 16 * k)
        for n in a.beine:
            f = a.fuss[n]
            frei(h, n, (-f[0] * 0.2 * k, 0.5 * g * k, 0), 0.8 * k)

    def drohen(h):                                                                  # hoch aufgerichtet, Maul auf, die Kehle gebläht, der Schwanz peitscht
        leben(h, a, 0.5)
        h.dreh("leib", -15 + h.welle(1.0) * 1.5, h.welle(0.5) * 4, 0)
        h.schieb("leib", 0, 1.3 * g, 0)
        h.dreh("huefte", 10, 0, 0)
        h.dreh("kopf", 6, 0, h.welle(0.5, 0.25) * 4)
        h.gross("kiefer", 1.16 + 0.05 * h.welle(1.5), 1.30 + 0.12 * h.welle(1.5), 1)
        maul(h, 0.95)
        zunge(h, 0.75 + 0.1 * h.welle(2.0), -8 + 8 * h.welle(2.0), 0, 0.9)
        schwanz(h, 9, 0, 16, 1.0)

    def biss(h):
        t = h.t
        hol = kf(t, (0, 0.0), (4, 1.0), (6, 0.0, "e"))
        stoss = kf(t, (4, 0.0), (6.5, 1.0, "e"), (9, 0.75), (h.dauer, 0.0))
        h.schieb("leib", 0, (0.5 * hol - 0.2 * stoss) * g, (-2.8 * hol + 5.4 * stoss) * g)
        h.dreh("leib", -9 * hol + 5 * stoss, 0, 0)
        h.dreh("kopf", -10 * hol + 6 * stoss, 0, 9 * math.sin(t * 2.2) * kf(t, (7, 0.0), (8, 1.0), (h.dauer, 0.0)))
        maul(h, kf(t, (0, 0.0), (4, 1.0), (6, 1.0), (7, 0.02, "a"), (h.dauer, 0.0)))
        schwanz(h, 5 * hol, 0, 12 * max(hol, stoss), 2.0)
        for n in vorn:
            frei(h, n, (0, (1.6 * hol + 1.4 * bogen_((t - 4) / 5)) * g, (0.6 * hol + 3.6 * stoss) * g), max(hol, kf(t, (4, 0.0), (5, 1.0), (9, 1.0), (h.dauer, 0.0))), 0.2 * stoss)

    def ducken(h):
        t, d = h.t, h.dauer
        k = kf(t, (0, 0.0), (d * 0.75, 1.0), (d, 0.92))
        z = math.sin(t * 3.4) * k
        h.schieb("leib", 0.15 * z, -min(hoch * 0.36, 1.5 * g) * k, -2.4 * g * k)
        h.dreh("leib", -4 * k, 0, 0)
        h.dreh("huefte", 0, z * 5, 0)
        h.dreh("kopf", -5 * k, 0, 0)
        schwanz(h, 3 * k, 0, 9 * k, 2.0)

    def sprung(h):                                                                  # flach wie ein Flughörnchen
        h.dreh("leib", -7, 0, h.welle(1.0) * 2)
        h.dreh("kopf", -6, 0, 0)
        maul(h, 0.6)
        schwanz(h, 5, 0, 9, 1.0)
        for n in vorn:
            zu(h, n, 10.5 * g, hoch + 1.2 * g, a.fuss[n][2] + 3.5 * g, 1.0, 0.15)
        for n in hinten:
            zu(h, n, 9.5 * g, hoch + 0.2 * g, a.fuss[n][2] - 4.0 * g, 1.0, 0.15)

    def landen(h):
        t = h.t
        k = kf(t, (0, 0.5), (2.5, 1.0, "a"), (h.dauer, 0.0))
        h.schieb("leib", 0, -1.3 * g * k, 0.6 * g * k)
        h.dreh("leib", 5 * k, 0, 0)
        schwanz(h, 14 * k + 5 * nach(t, 3, 3.0, 0.3))
        lid(h, 0.8 * k)

    def tod(h):
        t = h.t
        um = kf(t, (4, 0.0), (17, 1.0, "e"), (20, 0.93), (23, 1.0))
        schlaff = kf(t, (22, 0.0), (46, 1.0))
        zuck = (math.sin(t * 1.9) * 0.6 + math.sin(t * 3.1) * 0.4) * kf(t, (16, 0.0), (22, 1.0), (50, 0.0))
        lage = 2.9 if not stelzt else 3.6
        h.dreh("leib", kf(t, (0, 0), (4, -8), (17, 3), (24, 0)), 10 * um, 172 * um)
        h.schieb("leib", 0, (lage - hoch) * kf(t, (0, 0.0), (5, -0.10), (17, 1.0, "e")) + 1.0 * g * bogen_((t - 17) / 6), 0)
        h.dreh("kopf", 6 * zuck, 16 * um * schlaff, 10 * zuck)
        maul(h, kf(t, (0, 0.0), (6, 0.9), (30, 0.5), (50, 0.55)))
        zunge(h, kf(t, (24, 0.0), (36, 1.0)), 16 * schlaff, 30 * schlaff, 0.95)
        lid(h, kf(t, (30, 0.0), (44, 1.0)))
        schwanz(h, 0, 15 * um + 6 * zuck)
        m, v = h.lage("leib")
        for i, n in enumerate(a.beine):
            f, s = a.fuss[n], s_(n)
            oben = m @ np.array([s * (6.0 + 0.8 * (i % 2)) * g, hoch - 6.5 * g + 2.2 * g * schlaff, f[2] * 0.8]) + v
            q = oben + np.array([zuck * s * 1.4, zuck * (1 if i % 2 else -1), zuck]) * g + np.array([s * -2.0 * schlaff * g, -2.0 * schlaff * g, 0])
            frei(h, n, q - f, kf(t, (1 + i * 0.4, 0.0), (6 + i * 0.4, 1.0)))

    # ---- an der Decke und an der Ranke

    def lauern(h):
        leben(h, a, 0.4, (30, 118))
        t = h.t
        h.schieb("leib", 0, -min(hoch * 0.30, 1.2 * g), 0)
        h.dreh("kopf", 6 + 3 * h.welle(0.25), h.welle(0.12) * 16, 0)
        schwanz(h, 0, 11 + 5 * h.welle(0.12, 0.3), 3, 0.25)
        k = kf(t, (70, 0.0), (74, 1.0), (84, 1.0), (88, 0.0))
        maul(h, 0.16 * k)
        zunge(h, k, 10 * math.sin(t * 1.6), 0, 0.9)

    def sturz(h):
        h.dreh("leib", 5, h.welle(1.7) * 3, h.welle(1.7, 0.2) * 4)
        maul(h, 1.0)
        zunge(h, 0.7, -8, 0, 0.9)
        schwanz(h, 9, 0, 14, 1.7)
        for i, n in enumerate(a.beine):
            z = h.welle(1.7, 0.21 * i)
            zu(h, n, 11.0 * g, hoch + (2.4 + z) * g, a.fuss[n][2] + (3.0 if n in vorn else -2.6) * g, 1.0, 0.1)

    def faden(h):                                                                   # kopfüber an einer Ranke, der Schwanz ist um sie gewunden
        leben(h, a, 0.5, (20,))
        h.dreh("leib", h.welle(0.5) * 2.0, h.welle(0.5, 0.25) * 3.0, h.welle(0.5, 0.4) * 2)
        h.dreh("kopf", -16 + 5 * h.welle(0.5, 0.1), h.welle(0.5, 0.35) * 8, 0)
        schwanz(h, 0, 0, 4, 0.5, 0, 15)
        for i, n in enumerate(hinten):
            z = h.welle(1.0, 0.5 * i)
            zu(h, n, 0.9 * g, hoch + 0.6 * g, a.fuss[n][2] - (5.0 + 1.6 * z) * g, 1.0)
        for i, n in enumerate(vorn):
            z = h.welle(0.5, 0.5 * i)
            zu(h, n, (6.4 + z) * g, hoch - (1.2 + z) * g, a.kz + (3.0 + 1.6 * z) * g, 1.0, 0.1)

    def ruecken(h):
        t, d = h.t, h.dauer
        um = kf(t, (0, 0.6), (3, 1.0, "a"), (d - 8, 1.0), (d - 1, 0.0, "e"))
        lage = 2.9 if not stelzt else 3.6
        h.dreh("leib", 3 * um, 8 * um, 180 * um + 12 * math.sin(t * 0.7) * um)
        h.schieb("leib", 0, (lage - hoch) * um + 2.4 * g * bogen_((t - d + 9) / 9), 0)
        h.dreh("huefte", 0, 14 * math.sin(t * 1.1) * um, 0)
        h.dreh("kopf", 0, 16 * math.sin(t * 0.9) * um, 0)
        maul(h, 0.5 + 0.3 * math.sin(t * 1.3))
        schwanz(h, 0, 9 * math.sin(t * 0.8) * um, 14 * um, 1.4)
        m, v = h.lage("leib")
        for i, n in enumerate(a.beine):
            f, s = a.fuss[n], s_(n)
            w1, w2 = math.sin(t * 1.25 + i * 1.7), math.cos(t * 1.05 + i * 2.3)
            q = m @ np.array([s * (7.0 + 1.8 * w1) * g, hoch - (6.4 + 1.6 * w2) * g, f[2] * 0.9 + 2.0 * w2 * g]) + v
            frei(h, n, q - f, kf(t, (0, 1.0), (d - 6, 1.0), (d, 0.0)))

    d_ = max(14.0, a.reich * 0.86 * 0.62)
    liste = [Clip("ruhe", 80, True, ruhe), Clip("umsehen", 92, False, umsehen), Clip("gang", d_, True, gang, schritt=a.reich * 0.86), Clip("lauf", d_, True, lauf, schritt=a.reich * 0.86),
             Clip("treffer", 9, False, treffer), Clip("drohen", 40, True, drohen), Clip("biss", 13, False, biss, marken={"beisst": 7}), Clip("ducken", 12, False, ducken),
             Clip("sprung", 20, True, sprung), Clip("landen", 8, False, landen), Clip("tod", 60, False, tod), Clip("lauern", 160, True, lauern), Clip("sturz", 24, True, sturz),
             Clip("faden", 40, True, faden), Clip("ruecken", 40, False, ruecken)]
    liste = huelle(name, liste) + eigene(a, w, name, zu) + nest(a, w, name, zu, (frei, schwanz, lid, leben, maul, zunge))
    return w, {c.name: c for c in liste}


# ------------------------------------------------------------------ was nur eine Art kann (Längen und Marken wie bei ihrer Spinne)

def eigene(a: Wer, w, art: str, zu) -> list[Clip]:
    g, hoch, vorn, hinten = a.g, a.hoch, a.vorn, a.hinten
    aus: list[Clip] = []

    if art == "wald":                                                                # er schüttelt sich, die Jungen springen ab
        def angriff(h):
            t = h.t
            auf = kf(t, (0, 0.0), (8, 1.0), (20, 1.0), (32, 0.0))
            zitt = kf(t, (6, 0.0), (9, 1.0), (19, 1.0), (22, 0.0)) * math.sin(t * 2.4)
            leben(h, a, 0.4)
            h.schieb("leib", zitt * 0.4 * g, 0.8 * g * auf, 0)
            h.dreh("leib", 5 * auf, zitt * 4, zitt * 13)
            h.dreh("huefte", 0, zitt * -6, zitt * -9)
            h.dreh("kopf", -10 * auf, zitt * -6, zitt * -12)
            maul(h, 0.75 * auf)
            schwanz(h, 9 * auf, 0, 14 * auf, 2.0)
            weg = kf(t, (16, 1.0), (18, 0.02), (34, 0.02))
            h.gross("brut", weg * (1 + 0.08 * zitt))
            h.schieb("brut", 0, 1.4 * g * kf(t, (14, 0.0), (17, 1.0)), 0)
        aus.append(Clip("angriff", 34, False, angriff, marken={"los": 16}))

    if art == "wueste":                                                              # der Dornteufel unter seinem Deckel
        tief = hoch + 9.5

        def ein(h, k):
            for n in a.beine:
                f = a.fuss[n]
                frei(h, n, (-f[0] * 0.45 * k, -tief * k, -f[2] * 0.25 * k), min(1.0, 1.6 * k))

        def tarnen(h):                                                               # er rüttelt sich in den Boden
            t, d = h.t, h.dauer
            sinkt = kf(t, (3, 0.0), (d - 6, 1.0))
            leben(h, a, 0.3)
            r = math.sin(t * 2.2) * (1 - sinkt)
            h.schieb("leib", r * 0.7 * g, -tief * sinkt, 0)
            h.dreh("leib", 9 * bogen_(sinkt), r * 9, r * 4)
            h.dreh("huefte", 0, r * -14, 0)
            schwanz(h, 0, 13 * sinkt, 10 * (1 - sinkt), 2.0)
            ein(h, sinkt)
            for i, n in enumerate(a.beine):
                u = bogen_((t * 0.21 + 0.5 * (i % 2)) % 1.0) * (1 - sinkt)
                f = a.fuss[n]
                if sinkt < 0.75:
                    frei(h, n, (-f[0] * 0.2 * (1 - u), 2.4 * g * u - tief * sinkt * 0.6, (-3.0 + 5.0 * u) * g * (1 if n in vorn else -1)), 1.0)
            deckel = kf(t, (d - 11, 0.0), (d - 3, 1.0))
            for n in DECKEL:
                h.zeig(n, deckel)
                h.dreh(n, -96 * (1 - kf(t, (d - 9, 0.0), (d, 1.0, "e"))), 0, 0)

        def getarnt(h):
            leben(h, a, 0.3, (92,))
            h.schieb("leib", 0, -tief, 0)
            ein(h, 1.0)
            schwanz(h, 0, 13)
            lugt = kf(h.t, (70, 0.0), (82, 1.0), (108, 1.0), (116, 0.0))
            for n in DECKEL:
                h.zeig(n, 1.0)
                h.dreh(n, -(15 + 2 * math.sin(h.t * 0.6)) * lugt, 0, 0)
            h.schieb("leib", 0, (tief - hoch - 0.8) * lugt, 1.5 * g * lugt)
            h.dreh("leib", -12 * lugt, 0, 0)
            h.dreh("kopf", 6 * lugt, 12 * math.sin(h.t * 0.25) * lugt, 0)

        def unter(h):
            h.schieb("leib", 0, -tief - 6.0 * g, 0)
            schwanz(h, 0, 13)
            for n in a.beine:
                f = a.fuss[n]
                frei(h, n, (-f[0] * 0.45, -tief - 6.0 * g, -f[2] * 0.25), 1.0)

        def hervor(h):
            t, d = h.t, h.dauer
            auf = kf(t, (0, 0.0), (4, 1.0, "e"), (9, 1.0), (15, 0.0))
            unten = kf(t, (0, 1.0), (4, 0.0, "e"))
            h.schieb("leib", 0, -tief * unten + 5.0 * g * auf, 4.0 * g * auf)
            h.dreh("leib", -28 * auf, 0, 0)
            h.dreh("huefte", 18 * auf, 0, 0)
            maul(h, 1.0 * auf)
            zunge(h, 0.9 * auf, -10, 0)
            schwanz(h, 0, 10 * unten, 8, 2.0)
            for n in DECKEL:
                h.zeig(n, kf(t, (12, 1.0), (d, 0.0)))
                h.dreh(n, -128 * kf(t, (0, 0.0), (3, 1.0, "e")) + 6 * nach(t, 3, 2.2, 0.35), 0, 0)
            for n in a.beine:
                f = a.fuss[n]
                if n in vorn:
                    zu(h, n, 6.5 * g, (hoch + 7.0) * auf - tief * unten, a.kz + 6.0 * g, kf(t, (0, 1.0), (10, 1.0), (d, 0.0)), 0.2 * auf)
                else:
                    frei(h, n, (-f[0] * 0.45 * unten, -tief * unten, -f[2] * 0.25 * unten), kf(t, (0, 1.0), (6, 0.0)))
        aus += [Clip("angriff", 20, False, tarnen, marken={"weg": 15}), Clip("tarnen", 34, False, tarnen), Clip("getarnt", 130, True, getarnt), Clip("unter", 10, True, unter),
                Clip("hervor", 20, False, hervor, marken={"treffer": 4})]

    if art == "dschungel":                                                           # ducken, mit dem Hinterteil wackeln, los
        def angriff(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (d * 0.7, 1.0), (d, 0.94))
            z = math.sin(t * 3.1) * kf(t, (4, 0.0), (7, 1.0))
            h.schieb("leib", 0, -min(hoch * 0.36, 1.4 * g) * k, -2.6 * g * k)
            h.dreh("leib", -5 * k, z * 2, 0)
            h.dreh("huefte", 7 * k, z * 9, 0)
            h.dreh("kopf", -4 * k, z * -2, 0)
            schwanz(h, 5 * k, 0, 14 * k, 2.0)
        aus.append(Clip("angriff", 12, False, angriff, marken={"los": 12}))

    if art in ("schnee", "witwe"):                                                   # tief Luft holen, die Kehle bläht sich – und spucken
        d_ = 34 if art == "witwe" else 28

        def angriff(h):
            t = h.t
            k = kf(t, (0, 0.0), (10, 1.0), (d_ - 9, 1.0), (d_, 0.0))
            hol = kf(t, (0, 0.0), (10, 1.0), (13, 0.0, "e"))
            ruck = kf(t, (12, 0.0), (14, 1.0, "e"), (20, 0.35)) * kf(t, (20, 1.0), (d_ - 4, 0.0))
            if art == "witwe":
                ruck = max(ruck, kf(t, (18, 0.0), (20, 0.9, "e"), (25, 0.0)))
            leben(h, a, 0.3)
            h.dreh("leib", -17 * k + 9 * ruck, 0, 0)
            h.dreh("huefte", 12 * k, 0, 0)
            h.schieb("leib", 0, 1.2 * g * k, (-2.4 * hol + 2.6 * ruck) * g)
            h.dreh("kopf", -20 * hol + 14 * ruck, 0, 0)
            h.gross("kiefer", 1 + 0.30 * hol, 1 + 0.65 * hol, 1 + 0.06 * hol)
            maul(h, max(0.2 * hol, 1.0 * min(1.0, 1.4 * ruck)))
            zunge(h, 0.8 * ruck, -6, 0)
            schwanz(h, 7 * k, 0, 10 * k, 1.0)
            for n in vorn:
                frei(h, n, (0, 3.0 * g * hol, 1.0 * g * hol), hol)
        aus.append(Clip("angriff", d_, False, angriff, marken={"treffer": 14}))

    if art == "sumpf":                                                               # der Basilisk: aufrecht rennen, packen, fortzerren
        def angriff(h):
            t, d = h.t, h.dauer
            k = kf(t, (0, 0.0), (8, 1.0), (d, 1.0))
            z = math.sin(t * 2.8) * k
            h.schieb("leib", 0, -min(hoch * 0.34, 1.6 * g) * k, -3.4 * g * k)
            h.dreh("leib", -8 * k, 0, 0)
            h.dreh("huefte", 0, z * 7, 0)
            maul(h, 0.4 * k)
            schwanz(h, 5 * k, 0, 12 * k, 2.0)
            for n in vorn:
                frei(h, n, (0, 2.8 * g * k, 1.0 * g * k), k)

        def stoss(h):
            h.dreh("leib", -36 + h.welle(3.0) * 3, h.welle(3.0, 0.25) * 5, 0)
            h.dreh("huefte", 20, h.welle(3.0, 0.25) * -9, 0)
            h.dreh("kopf", 22, 0, 0)
            h.schieb("leib", 0, 3.6 * g, 0.5 * g)
            maul(h, 0.9)
            schwanz(h, 4, 0, 18, 3.0)
            m, v = h.lage("leib")
            for i, n in enumerate(vorn):                                             # die Vorderbeine rudern in der Luft
                q = m @ np.array([s_(n) * (4.6 + 0.8 * h.welle(3.0, 0.5 * i)) * g, hoch - 3.2 * g, a.kz - 1.0 * g + 2.0 * h.welle(3.0, 0.5 * i + 0.25) * g]) + v
                frei(h, n, q - a.fuss[n], 1.0)

        def halten(h):
            zerrt = h.welle(1.0)
            h.schieb("leib", 0, (0.2 + 0.3 * zerrt) * g, (-2.2 + 1.2 * zerrt) * g)
            h.dreh("leib", -6 + 3 * zerrt, h.welle(0.5) * 4, 0)
            h.dreh("huefte", 0, h.welle(1.0, 0.3) * 7, 0)
            h.dreh("kopf", -4, h.welle(0.5, 0.2) * 7, h.welle(1.0, 0.3) * 9)
            maul(h, 0.38)
            schwanz(h, 6, 0, 16, 1.0)
        aus += [Clip("angriff", 13, False, angriff, marken={"los": 13}), Clip("stoss", 10, True, stoss), Clip("halten", 20, True, halten)]

    if art == "wiese":                                                               # sie richtet sich auf, ein Netz zwischen den Pfoten, und wirft es
        def angriff(h):
            t = h.t
            k = kf(t, (0, 0.0), (9, 1.0), (13, 1.0), (28, 0.0))
            wurf = kf(t, (13, 0.0), (17, 1.0, "e"), (21, 0.7), (30, 0.0))
            webt = math.sin(t * 1.8) * kf(t, (2, 0.0), (5, 1.0), (11, 0.0))
            leben(h, a, 0.3)
            h.schieb("leib", 0, (2.6 * k - 1.2 * wurf) * g, (-2.0 * k + 4.0 * wurf) * g)
            h.dreh("leib", -30 * k + 18 * wurf, 0, 0)
            h.dreh("huefte", 20 * k - 8 * wurf, 0, 0)
            h.dreh("kopf", 12 * k, 0, 0)
            maul(h, 0.5 * k)
            schwanz(h, 5 * k, 0, 9 * k, 1.0)
            for n in vorn:
                zu(h, n, (3.0 + 4.4 * k + webt) * g, (hoch + 7.0 * g) * k - 2.4 * g * wurf, a.kz + (4.0 + 5.0 * wurf) * g, max(k, wurf), 0.25)
            da = kf(t, (2, 0.0), (10, 1.0), (16.4, 1.0), (17, 0.0))
            h.zeig("netz", da)
            h.gross("netz", 0.25 + 0.75 * da, 0.25 + 0.75 * da, 1.0)
            h.schieb("netz", 0, 2.0 * g - 4.6 * g * wurf, 8.0 * g * wurf)
        aus.append(Clip("angriff", 30, False, angriff, marken={"treffer": 17}))

    if art == "bluete":                                                              # zusammengerollt wie eine Blüte
        def rolle(h, k):
            h.schieb("leib", 0, -min(hoch * 0.40, 1.7 * g) * k, 0)
            h.dreh("huefte", 0, 34 * k, 0)
            schwanz(h, 4 * k, 34 * k)
            h.dreh("kopf", 8 * k, 30 * k, 0)
            for n in a.beine:
                f = a.fuss[n]
                frei(h, n, (-f[0] * 0.42 * k, 0, -f[2] * 0.25 * k), 0.95 * k)

        def getarnt(h):
            leben(h, a, 0.15)
            rolle(h, 1.0)
            t = h.t
            lid(h, 1.0 - kf(t, (84, 0.0), (90, 0.6), (112, 0.6), (118, 0.0)))         # ein Auge auf, nur kurz

        def angriff(h):
            t = h.t
            hol = kf(t, (0, 0.0), (6, 1.0), (9, 0.0, "e"))
            zieh = kf(t, (6, 0.0), (9, 1.0, "e"), (16, 0.9), (24, 0.0))
            rolle(h, 0.55 * hol)
            h.schieb("leib", 0, 1.2 * g * bogen_((t - 6) / 6), (-1.8 * hol + 5.6 * zieh) * g)
            h.dreh("leib", -9 * hol + 3 * zieh, 0, 0)
            maul(h, kf(t, (0, 0.0), (4, 1.0), (8.5, 1.0), (9.6, 0.12, "a"), (24, 0.0)))
            for n in vorn:
                zu(h, n, (8.0 - 5.0 * zieh) * g, (3.0 * hol + (hoch + 1.0) * zieh) * g, a.kz + (3.0 + 4.0 * zieh) * g, max(0.8 * hol, zieh), 0.2)

        def halten(h):
            pumpt = h.welle(1.0)
            h.schieb("leib", 0, (0.8 + 0.3 * pumpt) * g, (4.2 + 0.5 * pumpt) * g)
            h.dreh("leib", -7 + 3 * pumpt, 0, 0)
            h.dreh("kopf", 4 + 6 * pumpt, 0, h.welle(0.5) * 7)
            maul(h, 0.30 + 0.12 * pumpt)
            schwanz(h, 5, 0, 12, 1.0)
            for n in vorn:
                zu(h, n, 2.8 * g, (hoch + 1.0 + 0.4 * pumpt) * g, a.kz + 7.0 * g, 1.0)
        aus += [Clip("getarnt", 160, True, getarnt), Clip("angriff", 24, False, angriff, marken={"treffer": 9}), Clip("halten", 20, True, halten)]

    if art == "dunkel":                                                              # fünfmal schnellt die Zunge auf den Boden, dorthin, wo der Weberknecht sticht
        orte = ((9.0, 34.0), (-10.0, 36.0), (21.0, 27.0), (-22.0, 28.0), (-3.0, 38.0))
        wann = (12, 20, 28, 36, 45)

        def angriff(h):
            t = h.t
            k = kf(t, (0, 0.0), (8, 1.0), (46, 1.0), (58, 0.0))
            schwanz(h, -30 + 6 * k, 0)
            punkte = [(0, 0.0)]
            for (x, z), t0 in zip(orte, wann):
                w_ = math.degrees(math.atan2(x, z - a.kz))
                punkte += [(t0 - 4, w_), (t0 + 3, w_)]
            gier = kf(t, *punkte, (58, 0.0))
            stoss = max(kf(t, (t0 - 2, 0.0), (t0, 1.0, "e"), (t0 + 4, 0.0)) for t0 in wann)
            h.schieb("leib", 0, -2.0 * k, (1.5 * k - 2.0 * stoss))
            h.dreh("leib", 7 * k, gier * 0.35, 0)
            h.dreh("kopf", 12 * k - 4 * stoss, gier * 0.6, 0)
            h.dreh("kiefer", 22 * max(0.25 * k, stoss), 0, 0)
            for (x, z), t0 in zip(orte, wann):
                raus = kf(t, (t0 - 2.5, 0.0), (t0, 1.0, "e"), (t0 + 1.2, 1.0), (t0 + 4, 0.0))
                if raus > 0.02:
                    zunge_nach(h, a, (x, 0.6, z), raus)
        marken = {}
        for i, ((x, z), t0) in enumerate(zip(orte, wann), 1):
            marken.update({f"stich{i}": t0, f"x{i}": int(x), f"z{i}": int(z)})
        aus.append(Clip("angriff", 58, False, angriff, marken=marken))

    if art == "tiefe":                                                               # zwei Hiebe mit dem Schwanz: Er wirbelt herum
        def angriff(h):
            t = h.t
            # so weit ist er gedreht: Der Schwanz zeigt bei 180 nach vorn. Erst links herum (der Schwanz fegt von links nach rechts), dann zurück
            w_ = kf(t, (0, 0.0), (6, 24.0), (13, -172.0, "e"), (17, -214.0), (20, -222.0), (25, -178.0, "e"), (30, -60.0), (40, 0.0))
            k = kf(t, (0, 0.0), (6, 1.0), (30, 1.0), (40, 0.0))
            c, s = math.cos(math.radians(w_)), math.sin(math.radians(w_))
            r = np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])
            h.schieb("leib", 0, -0.8 * g * k, 0)
            h.dreh("leib", 0, w_, 0)
            schwung = kf(t, (6, 0.0), (10, 1.0), (13, 0.2), (18, 0.0)) - kf(t, (20, 0.0), (23, 1.0), (25, 0.2), (31, 0.0))
            h.dreh("huefte", 0, 20 * schwung, 0)
            schwanz(h, 1.5 * k, 26 * schwung)
            h.dreh("kopf", 0, kf(t, (0, 0.0), (8, 40.0), (20, 60.0), (30, 20.0), (40, 0.0)), 0)
            maul(h, 0.5 * k)
            for i, n in enumerate(a.beine):
                f = a.fuss[n]
                q = r @ f
                frei(h, n, q - f + np.array([0, 1.6 * g * abs(math.sin(math.radians(w_) * 2 + i)) * k, 0]), 1.0 if 1 < t < 39 else 0.0)
        aus.append(Clip("angriff", 40, False, angriff, marken={"eins": 13, "zwei": 25}))

    if art == "hoehle":                                                              # er spuckt
        def angriff(h):
            t = h.t
            hol = kf(t, (0, 0.0), (8, 1.0), (10, 0.0, "e"))
            stoss = kf(t, (8, 0.0), (10, 1.0, "e"), (15, 0.8), (22, 0.0))
            h.schieb("leib", 0, (1.2 * hol + 0.2 * stoss) * g, (-2.6 * hol + 2.4 * stoss) * g)
            h.dreh("leib", -14 * hol - 2 * stoss, 0, 0)
            h.dreh("kopf", -18 * hol + 4 * stoss, 0, math.sin(t * 2.6) * 3 * stoss)
            h.gross("kiefer", 1 + 0.25 * hol, 1 + 0.6 * hol, 1)
            maul(h, max(0.15 * hol, stoss))
            zunge(h, 0.7 * stoss, -8, 0)
            schwanz(h, 8 * max(hol, stoss), 0, 10, 1.5)
        aus.append(Clip("angriff", 22, False, angriff, marken={"treffer": 10}))
    return aus


def pruefe() -> bool:
    """Jede Echse muss dieselben Bewegungen mit denselben Längen und Marken haben wie ihre Spinne."""
    from spinne_clips import alle as spinnen
    gut = True
    for n in ARTEN:
        e, s = alle(n)[1], spinnen(n)[1]
        for c in sorted(set(e) | set(s)):
            if c not in e or c not in s:
                gut = False
                print(n, c, "fehlt bei der", "Echse" if c not in e else "Spinne")
            elif c not in ("gang", "lauf") and (e[c].dauer != s[c].dauer or e[c].schleife != s[c].schleife or (e[c].marken or {}) != (s[c].marken or {})):
                gut = False
                print(n, c, "Echse", e[c].dauer, e[c].marken, "Spinne", s[c].dauer, s[c].marken)
    print("alles gleich" if gut else "UNGLEICH")
    return gut


def main() -> None:
    if sys.argv[1] == "pruefe":
        sys.exit(0 if pruefe() else 1)
    from ansehen import bogen, portrait, wiese
    from gestalt import netz
    aus, wer, nur = sys.argv[2], sys.argv[3], sys.argv[4:]
    w, clips = alle(wer)
    nz = netz(w, w.info["fein"])
    wi, bilder, namen = wiese(), [], []
    versteckt = [n for n in w.info["verborgen"] if n in w.knochen]
    for c in clips.values():
        if nur and c.name not in nur:
            continue
        for i in range(8):
            t = c.dauer * i / (8 if c.schleife else 7)
            h = c.haltung(w, t)
            stelle(h)
            bilder.append(portrait(nz, (400, 320), 52, 12, h.pose(), hoehe=5 if wer != "dunkel" else 13, dist=4.4 if wer != "dunkel" else 5.2, boden=wi, ss=1, glut=0.3,
                                   ohne=[k for k in versteckt if float(np.max(h.s.get(k, np.zeros(3)))) < 0.02]))
            namen.append(f"{c.name} {t:.0f}")
            if h.fehlt > 1.0:
                print(c.name, round(t), "Fuß fehlt", round(h.fehlt, 1))
    bogen(bilder, 8, aus, namen, rand=3)


if __name__ == "__main__":
    main()
