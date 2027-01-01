"""
Bewegungen der bösen Fische aus dem tiefen Urmeer (tiefsee.py). Anders als die Wale schlagen sie mit dem Schwanz zur Seite, die Welle läuft vom Kopf nach hinten.

  schlinger   lauern (fast reglos im Dunkeln), schwimmen, jagen, warnen (die Lichter gehen an, das Maul klappt auf), schnappen, halten (er schüttelt, was er hat), loslassen, biss
  blitzaal    ruhe, schwimmen, jagen, laden (er ringelt sich, der Blitz flackert), entladen, biss

    python3 tiefsee_clips.py bogen AUS.jpg [ART]
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import Clip, Haltung, bogen_, kf, nach  # noqa: E402
from tiefsee import ARTEN  # noqa: E402

SEITEN = ((1, "l"), (-1, "r"))
GLIEDER = {"schlinger": 5, "blitzaal": 6}


def welle(h: Haltung, ph: float, k: float, n: int, kopf: float = 2.2, erst: float = 4.0, letzt: float = 13.0, versatz: float = 0.13) -> None:
    """Die Schwimmwelle zur Seite: am Kopf klein, am Schwanz groß, jedes Glied ein wenig später (``ph`` 0–1)."""
    f = 2 * math.pi
    h.dreh("leib", 0, -kopf * k * math.sin(f * (ph + 0.10)), 0)
    h.schieb("leib", 0.9 * k * math.sin(f * (ph + 0.32)), 0, 0)
    for i in range(1, n + 1):
        u = (i - 1) / max(1, n - 1)
        h.dreh(f"glied{i}", 0, (erst + (letzt - erst) * u) * k * math.sin(f * (ph - versatz * i)), 0)


def brust(h: Haltung, heben: float, streichen: float = 0.0, drehen: float = 0.0) -> None:
    for s, n in SEITEN:
        h.dreh("flosse_" + n, drehen, s * streichen, s * heben)


def schlinger() -> list[Clip]:
    n = GLIEDER["schlinger"]

    def lauern(h):                                                                              # er steht im Dunkeln, nur der Köder schwingt
        welle(h, h.t / h.dauer * 2, 0.24, n)
        h.dreh("kiefer", 7 + 3 * h.welle(0.17))
        h.dreh("leib", 2 * h.welle(0.17, 0.2))
        brust(h, 9 * h.welle(0.33), 5 * h.welle(0.33, 0.25), 9 * h.welle(0.33, 0.15))
        h.glut = 0.05

    def schwimmen(h):
        welle(h, h.t / h.dauer, 1.0, n)
        h.dreh("kiefer", 4 + 2 * h.welle(0.33))
        brust(h, -6 + 6 * math.sin(2 * math.pi * h.t / h.dauer), 12)
        h.glut = 0.12

    def jagen(h):
        welle(h, h.t / h.dauer, 1.45, n, kopf=3.0)
        h.dreh("kiefer", 15 + 4 * math.sin(4 * math.pi * h.t / h.dauer))
        h.dreh("leib", -3)
        brust(h, -14, 26)
        h.glut = 0.45 + 0.2 * math.sin(4 * math.pi * h.t / h.dauer)

    def warnen(h):                                                                              # die Lichter laufen an, das Maul klappt weit auf, der Leib zieht sich zum S
        t = h.t
        a = kf(t, (0, 0.0), (8, 0.25), (20, 1.0, "a"), (26, 1.0))
        s = kf(t, (0, 0.0), (14, 1.0), (26, 1.15))
        h.dreh("kiefer", 7 + 60 * a + 2.0 * h.zittern(7.0))
        h.dreh("leib", -14 * a, 5 * s, 0)
        h.schieb("leib", 0, 0, -6 * s)
        for i, w in enumerate((-13, -18, 4, 24, 20), 1):
            h.dreh(f"glied{i}", 3 * a, w * s, 0)
        brust(h, 26 * a, -18 * a, -16 * a)
        h.glut = kf(t, (0, 0.05), (4, 0.9), (7, 0.25), (11, 1.0), (14, 0.5), (18, 1.0), (26, 1.0))

    def schnappen(h):
        t = h.t
        s = kf(t, (0, 1.15), (5, 0.0, "e"), (20, 0.0))
        h.dreh("kiefer", kf(t, (0, 67), (3, 76), (6.5, 74), (8, -3, "e"), (12, 2), (20, 6)))
        h.dreh("leib", kf(t, (0, -14), (5, -20, "a"), (8, 10, "e"), (13, 0), (20, 0)), 5 * s, 0)
        h.schieb("leib", 0, 0, kf(t, (0, -6), (6, 11, "e"), (12, 4), (20, 0)))
        for i, w in enumerate((-13, -18, 4, 24, 20), 1):
            h.dreh(f"glied{i}", 0, w * s + kf(t, (0, 0), (5, 0), (9, -5 * i * 0.5), (20, 0)) + 2.5 * nach(t, 8, 3.0, 0.14) * (1 if i % 2 else -1), 0)
        brust(h, kf(t, (0, 26), (5, -24, "e"), (20, 0)), kf(t, (0, -18), (5, 34, "e"), (20, 8)))
        h.glut = kf(t, (0, 1.0), (8, 1.0), (20, 0.5))

    def halten(h):                                                                              # er hat etwas im Maul und wirft den Kopf hin und her
        f = 2 * math.pi * h.t / h.dauer
        h.dreh("kiefer", 19 + 4 * math.sin(2 * f))
        h.dreh("leib", 4 * math.sin(2 * f + 0.6), 19 * math.sin(f), 13 * math.sin(f + 0.7))
        for i in range(1, n + 1):
            h.dreh(f"glied{i}", 0, (-9 - 3.0 * i) * math.sin(f - 0.55 * i), 0)
        brust(h, 20 * math.sin(f + 1.0), 10)
        h.glut = 0.75 + 0.25 * math.sin(2 * f)

    def loslassen(h):
        t = h.t
        h.dreh("kiefer", kf(t, (0, 19), (4, 46, "a"), (9, 30), (16, 7)))
        h.dreh("leib", kf(t, (0, 0), (4, -9), (16, 0)))
        welle(h, t / 32, 0.8, n)
        h.glut = kf(t, (0, 0.8), (16, 0.2))

    def biss(h):
        t = h.t
        welle(h, t / 40, 0.7, n)
        h.dreh("kiefer", kf(t, (0, 5), (7, 42, "a"), (9.5, -2, "e"), (16, 5)))
        h.dreh("leib", kf(t, (0, 0), (7, -11, "a"), (10, 7, "e"), (16, 0)), 0, kf(t, (0, 0), (9, 10), (16, 0)))
        h.glut = kf(t, (0, 0.3), (8, 0.8), (16, 0.3))

    def treffer(h):
        a = kf(h.t, (0, 1.0), (4, -0.5), (12, 0.0))
        h.dreh("leib", -4 * a, 7 * a, 6 * a)
        for i in range(1, n + 1):
            h.dreh(f"glied{i}", 0, -7 * a * (1 if i < 3 else 1.5), 0)
        h.dreh("kiefer", 16 * bogen_(h.t / 12))
        h.glut = 0.9

    def tod(h):                                                                                 # die Lichter flackern und gehen aus, er rollt auf die Seite und sinkt
        t = h.t
        a = kf(t, (0, 0.0), (80, 1.0))
        h.dreh("leib", 8 * a, 10 * a, 158 * a)
        for i in range(1, n + 1):
            h.dreh(f"glied{i}", 7 * a, (8 - 3 * i) * a + 3 * h.welle(0.25, 0.1 * i) * (1 - a), 0)
        h.dreh("kiefer", 5 + 34 * kf(t, (0, 0.0), (10, 1.0, "a"), (90, 0.85)))
        brust(h, 28 * a, 12 * a)
        h.glut = max(0.0, kf(t, (0, 1.0), (40, 0.3), (70, 0.0))) * (0.55 + 0.45 * (1 if math.sin(t * 1.9) + math.sin(t * 0.7) > 0 else 0))

    return [Clip("ruhe", 120, True, lauern), Clip("lauern", 120, True, lauern), Clip("schwimmen", 60, True, schwimmen), Clip("jagen", 26, True, jagen), Clip("warnen", 26, False, warnen),
            Clip("schnappen", 20, False, schnappen, marken={"treffer": 7}), Clip("halten", 18, True, halten), Clip("loslassen", 16, False, loslassen),
            Clip("biss", 16, False, biss, marken={"treffer": 9}), Clip("treffer", 12, False, treffer), Clip("tod", 100, False, tod)]


def blitzaal() -> list[Clip]:
    n = GLIEDER["blitzaal"]
    w_ = dict(kopf=5.0, erst=9.0, letzt=19.0, versatz=0.145)

    def ruhe(h):
        welle(h, h.t / h.dauer * 2, 0.55, n, **w_)
        h.dreh("kiefer", 3 + 3 * h.welle(0.25))
        brust(h, 14 * h.welle(1.0), 8, 12 * h.welle(1.0, 0.25))
        h.glut = 0.45 + 0.10 * h.welle(0.25)

    def schwimmen(h):
        welle(h, h.t / h.dauer, 1.0, n, **w_)
        brust(h, -6, 18)
        h.glut = 0.5

    def jagen(h):
        welle(h, h.t / h.dauer, 1.25, n, **w_)
        h.dreh("kiefer", 9)
        brust(h, -12, 40)
        h.glut = 0.7

    def laden(h):                                                                               # er ringelt sich um seine Mitte; der Blitz springt an und aus, immer schneller
        t = h.t
        a = kf(t, (0, 0.0), (14, 1.0), (28, 1.08))
        h.dreh("leib", -5 * a, 26 * a, 0)
        for i, w in enumerate((30, 34, 34, 32, 28, 24), 1):
            h.dreh(f"glied{i}", 0, w * a + 1.6 * h.zittern(8.0, i) * a, 0)
        h.dreh("kiefer", 15 * a + 3 * h.zittern(9.0) * a)
        brust(h, 34 * a, -10 * a, 20 * a)
        takt = math.sin(2 * math.pi * (0.06 * t + 0.0075 * t * t))                              # (das Flackern wird schneller)
        h.glut = min(1.0, 0.35 + 0.65 * a * (0.5 + 0.5 * takt)) if t < 24 else 1.0

    def entladen(h):
        t = h.t
        a = kf(t, (0, 1.08), (2, -0.16, "e"), (6, 0.06), (18, 0.0))
        h.dreh("leib", -5 * a, 26 * a, 0)
        for i, w in enumerate((30, 34, 34, 32, 28, 24), 1):
            h.dreh(f"glied{i}", 0, w * a + kf(t, (0, 0.0), (2, 7.0), (18, 0.0)) * h.zittern(12.0, i * 1.7), 0)
        h.dreh("kiefer", kf(t, (0, 16), (2, 30, "e"), (18, 3)))
        brust(h, kf(t, (0, 34), (2, -20, "e"), (18, 0)), 14)
        h.glut = kf(t, (0, 1.0), (7, 1.0), (10, 0.35), (12, 0.8), (18, 0.25))

    def biss(h):
        t = h.t
        welle(h, t / 24, 0.8, n, **w_)
        h.dreh("kiefer", kf(t, (0, 4), (5, 34, "a"), (7, -2, "e"), (12, 3)))
        h.dreh("leib", kf(t, (0, 0), (5, -10), (7, 8, "e"), (12, 0)))
        h.glut = 0.7

    def treffer(h):
        a = kf(h.t, (0, 1.0), (3, -0.6), (10, 0.0))
        h.dreh("leib", 0, 12 * a, 10 * a)
        for i in range(1, n + 1):
            h.dreh(f"glied{i}", 0, -12 * a, 0)
        h.glut = 0.9

    def tod(h):
        t = h.t
        a = kf(t, (0, 0.0), (50, 1.0))
        h.dreh("leib", 6 * a, 0, 170 * a)
        for i in range(1, n + 1):
            h.dreh(f"glied{i}", 5 * a, (11 - 4 * i) * a + 9 * (1 - a) * h.zittern(5.0, i), 0)
        h.dreh("kiefer", 22 * a)
        brust(h, 30 * a)
        h.glut = max(0.0, kf(t, (0, 1.0), (26, 0.4), (44, 0.0))) * (1 if h.zittern(9.0) > -0.3 else 0.2)

    return [Clip("ruhe", 80, True, ruhe), Clip("schwimmen", 26, True, schwimmen), Clip("jagen", 15, True, jagen), Clip("laden", 28, False, laden), Clip("entladen", 18, False, entladen, marken={"treffer": 2}),
            Clip("biss", 12, False, biss, marken={"treffer": 7}), Clip("treffer", 10, False, treffer), Clip("tod", 70, False, tod)]


def alle(name: str) -> tuple:
    return ARTEN[name][0](), {c.name: c for c in {"schlinger": schlinger, "blitzaal": blitzaal}[name]()}


# Wohin sich der Leib beim Blicken biegt: In der Kurve legt sich der Schwanz herum
BLICK = {"schlinger": {"glied1": (0.22, 0.0), "glied2": (0.26, 0.0), "glied3": (0.26, 0.0), "glied4": (0.22, 0.0)},
         "blitzaal": {"glied1": (0.18, 0.0), "glied2": (0.20, 0.0), "glied3": (0.20, 0.0), "glied4": (0.18, 0.0), "glied5": (0.16, 0.0)}}


def bogen(aus: str, arten) -> None:
    from PIL import Image, ImageDraw
    from ansehen import Buehne
    from gestalt import netz
    reihen = []
    for a in arten or list(ARTEN):
        w, clips = alle(a)
        nz = netz(w, fein=1.0 if a == "schlinger" else 0.5)
        L = w.info["laengen"][0]
        for c in clips.values():
            reihe = []
            for i in range(6):
                t = c.dauer * (i / 6 if c.schleife else i / 5)
                h = Haltung(w, t, c.dauer, c.schleife)
                c.fn(h)
                b = Buehne(330, 220, sky=((14, 40, 66), (5, 12, 26)))
                b.camera(yaw=58, pitch=24, dist=L / 16 * 1.5, target=(0, 24.0, -26 if a == "schlinger" else -4), fov=32)
                b.zeige(nz, h.pose(), licht=1.2)
                im = b.image().convert("RGB")
                if i == 0:
                    ImageDraw.Draw(im).text((8, 6), f"{a} {c.name} {c.dauer:.0f}", fill=(255, 235, 190))
                reihe.append(im)
            reihen.append(reihe)
    W, H = reihen[0][0].size
    s = Image.new("RGB", (6 * W, len(reihen) * H))
    for y, r in enumerate(reihen):
        for x, im in enumerate(r):
            s.paste(im, (x * W, y * H))
    s.save(aus, quality=86)
    print(aus, s.size)


if __name__ == "__main__":
    bogen(sys.argv[2], sys.argv[3:])
