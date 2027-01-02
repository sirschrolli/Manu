"""
Die Bewegungen der Creeper (2.0). Alle haben denselben Körper – den, den man kennt –, aber einen biegsamen Rücken aus vier Stücken und Beine mit Knien. Jede Art bewegt sich
anders: Der in der Wüste hebt die Füße hastig vom heißen Sand, der im Schnee stapft, der in der Höhle schleicht, der im Ende schwebt …

    python3 creeper_clips.py pruefen [ART …]                     kommen die Füße überall hin?
    python3 creeper_clips.py bogen AUS.jpg ART [CLIP@TICK …]     einzelne Haltungen
    python3 creeper_clips.py film AUS.mp4 [ART …] [-- CLIP …]    als Film

Knochen und Maße: siehe creeper.py. Zeiten in Ticks. Die Namen und Marken kennt auch der Server (CreeperClips.java, erzeugt von ausgeben.py zeiten).
"""
from __future__ import annotations

import math
import sys
from dataclasses import dataclass
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bewegung import Clip, Haltung, bogen_, kf, nach, sanft, treten  # noqa: E402

CLIPS: dict[str, object] = {}
TAU = 2 * math.pi
WIRBEL = ("taille", "bauch", "brust")
BEINE = ("vl", "vr", "hl", "hr")


def clips(name: str):
    def f(g):
        CLIPS[name] = g
        return g
    return f


def alle(name: str) -> dict[str, Clip]:
    return {c.name: c for c in CLIPS[name]()}


# ------------------------------------------------------------------ der Körper

def stand(h: Haltung, tief: float, x=0.0, y=0.0, z=0.0, vor=0.0, seit=0.0) -> None:
    """Die Hüfte: so viel tiefer als gestreckt, so geneigt."""
    h.schieb("huefte", seit, -tief, vor)
    h.dreh("huefte", x, y, z)


def biege(h: Haltung, x=0.0, y=0.0, z=0.0, kopf=0.0, g=(0.30, 0.36, 0.34)) -> None:
    """Krümmt den Rücken, auf seine Stücke verteilt; {@code kopf}: so viel davon nimmt der Kopf zurück (1: Er bleibt gerade)."""
    for n, k in zip(WIRBEL, g):
        h.dreh(n, x * k, y * k, z * k)
    if kopf:
        h.dreh("kopf", -x * kopf, -y * kopf, -z * kopf)


def schlaengeln(h: Haltung, c: float, x=0.0, y=0.0, z=0.0, spaet=0.5, kopf=0.8) -> None:
    """Eine Welle läuft den Rücken hinauf: Jedes Stück schwingt etwas später als das darunter, der Kopf gleicht aus."""
    s = np.zeros(3)
    for i, n in enumerate(WIRBEL):
        w = math.sin(c - spaet * (i + 1)) / 3.0
        h.dreh(n, x * w, y * w, z * w)
        s += np.array([x, y, z]) * w
    h.dreh("kopf", *(-s * kopf))


def dicke(h: Haltung, huefte=1.0, taille=1.0, bauch=1.0, brust=1.0, kopf=1.0) -> None:
    """Wie dick jedes Stück ist (jedes für sich, nicht geerbt)."""
    vor = 1.0
    for n, g in (("huefte", huefte), ("taille", taille), ("bauch", bauch), ("brust", brust), ("kopf", kopf)):
        r = g / vor
        if abs(r - 1) > 1e-5:
            h.gross(n, r, 1.0, r)
        vor = g


def kuerzer(h: Haltung, px: float) -> None:
    """Schiebt den Leib zusammen wie ein Fernrohr (kleiner 0: zieht ihn auseinander)."""
    for n in (*WIRBEL, "kopf"):
        h.schieb(n, 0, -px / 4.0, 0)
    k = 1 + 0.018 * min(1.0, max(0.0, px))                                          # (jedes Stück etwas weiter als das darin, damit sich keine Flächen überdecken)
    for n in WIRBEL:
        h.gross(n, k, 1, k)
    h.gross("kopf", 1 / k ** 3, 1, 1 / k ** 3)


def druck(h: Haltung, k: float) -> None:
    """Gestaucht (k > 0) oder gestreckt (k < 0); der Kopf macht nur wenig davon mit."""
    a, b = 1 + 0.45 * k, 1 - k
    h.gross("huefte", a, b, a)
    h.gross("kopf", a ** -0.7, b ** -0.7, a ** -0.7)


def blick(h: Haltung, augen: float, rachen: float = 0.0) -> None:
    """Wie weit das Glühen in Augen und Maul offen ist (0: Es sind nur die dunklen Löcher, die man kennt)."""
    h.s["augen"] = np.array([1.0, max(0.001, augen), 1.0])
    h.s["rachen"] = np.array([1.0, max(0.001, rachen), 1.0])


# ------------------------------------------------------------------ Bewegungen, die jeder hat

@dataclass
class Wer:
    """Was eine Art auszeichnet."""
    tief: float = 0.35
    immer: bool = False                             # glühen die Augen immer?
    bei: object = lambda h, k: None                 # was an ihm hängt, bewegt sich mit
    weich: float = 1.0                              # wie biegsam er ist
    spaeht: tuple | None = (0.0, 6.0)               # wo die Augen aus dem Versteck schauen (links, hoch); None: Man sieht sie auch so
    versteck: float = 0.62                          # so klein macht er sich darin

    def auge(self, k: float = 0.0) -> float:
        return 1.0 if self.immer else max(0.0, k)


def ruhe(a: Wer, dauer=80, hz=0.25, wiege=2.2, blickt=6.0, atem=0.022, extra=None) -> Clip:
    """Er steht und atmet: Der Atem läuft von unten nach oben, das Gewicht wandert von Bein zu Bein."""
    def fn(h):
        w = [h.welle(hz, 0.10 - 0.09 * i) for i in range(4)]
        l = h.welle(hz * 0.5)
        stand(h, a.tief + 0.14 * w[0], 0.5 * w[1], 0, wiege * 0.5 * l, 0, 0.32 * l)
        schlaengeln(h, TAU * hz * 0.5 * h.t / 20.0 * _rund(h, hz * 0.5), 0, 0, -wiege * 1.7 * a.weich, 0.45, 0.8)
        biege(h, 2.0 + 1.6 * w[2] * a.weich)
        dicke(h, 1, 1 + atem * 0.5 * w[1], 1 + atem * w[2], 1 + atem * 0.9 * w[3], 1)
        h.dreh("kopf", -1.6 + 1.8 * w[3], blickt * h.welle(hz * 0.5, 0.15), 1.6 * h.welle(hz * 0.5, 0.3))
        blick(h, a.auge())
        a.bei(h, 1.0)
        if extra:
            extra(h)
        h.fuesse()
    return Clip("ruhe", dauer, True, fn)


def _rund(h: Haltung, hz: float) -> float:
    """Faktor, mit dem eine Welle von rund hz Schwingungen je Sekunde in der Schleife genau aufgeht."""
    n = max(1, round(hz * h.dauer / 20.0))
    return n / (hz * h.dauer / 20.0)


def umsehen(a: Wer, weit=44.0, dauer=64, ruck=False) -> Clip:
    """Er sieht sich um – erst der Kopf, dann dreht sich der Leib mit."""
    def fn(h):
        art = "r" if ruck else "s"
        y = kf(h.t, (0, 0.0), (7 if ruck else 12, weit, art), (24, weit * 0.94), (34 if ruck else 40, -weit, art), (52, -weit * 0.92), (dauer, 0.0))
        z = kf(h.t, (3, 0.0), (17, weit), (27, weit), (45, -weit), (54, -weit), (dauer, 0.0))
        x = kf(h.t, (0, 0.0), (10, -7.0), (26, 5.0), (44, -5.0), (dauer, 0.0))
        stand(h, a.tief + 0.25 * bogen_(h.t / dauer), 0, z * 0.05, z * -0.03, 0, z * 0.006)
        biege(h, 3, z * 0.30, z * -0.05)
        h.dreh("kopf", x, y - z * 0.30, y * -0.09)
        blick(h, a.auge())
        a.bei(h, 1.0)
        h.fuesse()
    return Clip("umsehen", dauer, False, fn)


def gang(a: Wer, name="gang", dauer=20.0, weit=5.0, hoch=1.9, boden=0.62, folge="schritt", breit=1.0, tief=1.25, wipp=0.45, roll=3.6, nick=1.6, gier=3.0, lehn=3.0, krumm=4.0, welle=6.0,
         buckel=0.0, schwank=0.45, stauch=0.03, rutsch=1.3, einmal=False, kopf=0.8, takt=None, augen=0.0, maul=0.0, glut=1.0, extra=None, dreh=0.0) -> Clip:
    """
    Eine Gangart. Der Leib wippt, rollt und giert im Takt der Schritte, durch den Rücken läuft eine Welle ({@code welle} seitlich, {@code buckel} im Galopp), beim Auftreten staucht es
    ihn; der Kopf bleibt ruhig nach vorn gerichtet. {@code krumm}: wie weit er sich vorbeugt, {@code takt}: verzerrt die Zeit (schleichen, stocken).
    """
    def fn(h):
        ph = h.t / h.dauer
        if takt:
            ph = takt(ph)
        c = TAU * ph
        z = c if einmal else 2 * c
        stand(h, tief - wipp * math.cos(z + 0.6), lehn + nick * math.sin(z + 0.4), dreh + gier * math.sin(c), roll * math.sin(c + 0.3), 0.0, schwank * math.sin(c + 0.3))
        schlaengeln(h, c + 0.3, 0, -gier * 1.5, -welle * a.weich, 0.55, kopf)
        if buckel:
            schlaengeln(h, z + 0.4, buckel * a.weich, 0, 0, 0.35, 0.9)
        biege(h, krumm)
        h.dreh("kopf", -(krumm + lehn) * kopf - nick * 0.9 * math.sin(z - 0.4), -dreh * 0.9, 0)
        druck(h, stauch * math.cos(z + 0.6 + math.pi))
        blick(h, a.auge(augen), maul)
        h.glut = glut
        a.bei(h, 1.0)
        if extra:
            extra(h, ph)
        treten(h, ph, weit, hoch, boden, folge, breit, dreh=dreh)
    return Clip(name, dauer, True, fn, weit / boden * rutsch)


def treffer(a: Wer, stark=1.0, dauer=11, extra=None) -> Clip:
    """Getroffen: Der Schlag läuft durch ihn hindurch wie durch eine Gerte."""
    def fn(h):
        k = kf(h.t, (0, 0.0), (1.8, 1.0, "a"), (dauer - 1, 0.0)) * stark
        w = nach(h.t, 1.5, 3.4, 0.24) * stark
        stand(h, a.tief + 0.9 * k, -7 * k + w * 2, 4 * k, 5 * k, -1.1 * k)
        biege(h, (-24 * k + 15 * w) * a.weich, 6 * k, 9 * k * a.weich)
        h.dreh("kopf", -14 * k + 13 * w, -8 * k, 7 * k - w * 4)
        druck(h, 0.05 * k)
        blick(h, a.auge() * (1 - 0.8 * min(1, k)), 0.6 * k)
        h.glut = 1 + 0.5 * k
        a.bei(h, 1 + k)
        if extra:
            extra(h, k)
        h.fuesse()
    return Clip("treffer", dauer, False, fn)


def kauern(h: Haltung, a: Wer, k: float) -> None:
    """Klein gemacht, wie er in seinem Versteck hockt (k: 0 steht, 1 ganz klein)."""
    p, q = max(0.0, k), min(0.0, k)
    stand(h, a.tief + 3.4 * p + 2.0 * q)
    kuerzer(h, 8.0 * p + 3.0 * q)
    g = 1 - (1 - a.versteck) * p
    h.gross("huefte", g, g, g)


def spaehen(h: Haltung, a: Wer) -> None:
    """Rückt das Glühen der Augen an die Vorderseite des Verstecks: Dort glimmen sie zwischen Blättern, im Schnee oder in der Muschel."""
    if a.spaeht is None:
        return
    h.gross("augen", 1.7, 1.0, 1.0)
    x, y = a.spaeht
    merk = h.w.info.setdefault("spaeht", {})
    if (x, y) not in merk:                                                          # von vorn herangetastet: Wo beginnt die Deckung?
        z = np.arange(16.0, -2.0, -0.25)
        vorn = -2.0
        for s in np.arange(-5.0, 5.01, 0.5) * a.versteck:                           # (über die ganze Breite und Höhe beider Augen, sonst schluckt eine Stufe sie halb)
            for u in np.arange(-1.5, 1.51, 0.5) * a.versteck:
                p = np.stack([np.full_like(z, x + s), np.full_like(z, y + u), z], -1).astype(np.float32)
                innen = np.flatnonzero(h.w.knochen["tarnung"].szene.abstand(p) < 0.1)
                if len(innen):
                    vorn = max(vorn, float(z[innen[0]]))
        merk[(x, y)] = vorn + 0.35
    m, t = h.lage("augen")
    ist = m @ np.array([0.0, 23.0, 3.6]) + t
    mk, _ = h.lage("kopf")
    h.schieb("augen", *(np.linalg.inv(mk) @ (np.array([x, y, merk[(x, y)]]) - ist)))


def ducken(h: Haltung, a: Wer, k: float) -> None:
    """Stellt dazu die Füße: so klein wie der Leib, ein wenig gespreizt."""
    p = max(0.0, k)
    z = {}
    for b, (_, _, fu) in h.w.info["beine"].items():
        z[b] = (-fu[0] * (1 - a.versteck) * p + (0.9 if b[1] == "l" else -0.9) * p * a.versteck, 0.0, -fu[2] * (1 - a.versteck) * p + (0.6 if b[0] == "v" else -0.6) * p * a.versteck)
    h.fuesse(z)


def verstecken(a: Wer, dauer=15, platzt=1.0, wedelt=1.0) -> list[Clip]:
    """In der Tarnung liegen (ab und zu glimmen darin zwei Augen), daraus hervorbrechen, wieder hinein."""
    def auf(h):
        t = h.t
        k = kf(t, (0, 1.0), (3, 1.12), (8, -0.62, "a"), (11.5, 0.16), (dauer, 0.0))
        kauern(h, a, k)
        w = nach(t, 7, 3.2, 0.22)
        h.dreh("huefte", 0, kf(t, (3, -40.0), (9, 0.0, "a")), w * 3)
        biege(h, kf(t, (0, 14.0), (3, 18.0), (7, -22.0, "a"), (11, 9.0), (dauer, 2.0)), 0, w * -6)
        h.dreh("kopf", kf(t, (0, 10.0), (4, 10.0), (8, -16.0, "a"), (dauer, 0.0)), 0, w * 6)
        blick(h, max(a.auge(), kf(t, (0, 0.6), (2, 1.0), (10, 1.0), (dauer, 0.0))), kf(t, (3, 0.0), (6, 1.0), (dauer, 0.0)))
        h.glut = kf(t, (0, 0.6), (6, 2.0, "a"), (dauer, 1.0))
        # die Deckung bebt, wölbt sich und platzt auf
        d = kf(t, (0, 1.0), (3, 0.86), (5.5, 1.16 * platzt, "a"), (8, 0.0, "e"))
        s = math.sin(t * 5.3) * 5.0 * kf(t, (0, 0.5), (3, 1.0), (6, 0.0))
        h.s["tarnung"] = np.array([kf(t, (0, 1.0), (3, 1.10), (5.5, 0.96 * platzt, "a"), (8, 1.25, "e")), max(0.001, d), kf(t, (0, 1.0), (3, 1.10), (5.5, 0.96 * platzt, "a"), (8, 1.25, "e"))])
        h.dreh("tarnung", s * 0.6, 0, s)
        a.bei(h, 1.0)
        ducken(h, a, k)

    def ab(h):
        t, d = h.t, dauer + 3.0
        k = kf(t, (0, 0.0), (3, -0.25), (d * 0.72, 1.06), (d, 1.0))
        kauern(h, a, k)
        biege(h, kf(t, (0, 0.0), (3, -6.0), (d * 0.7, 18.0), (d, 14.0)))
        h.dreh("huefte", 0, kf(t, (3, 0.0), (d * 0.8, 40.0)), 0)
        h.dreh("kopf", 8 * max(0, k), 0, math.sin(t * 2.2) * 3 * bogen_(t / d))
        blick(h, max(a.auge() * (1 - max(0, k)), kf(t, (0, 0.0), (6, 0.8), (d, 0.0))))
        h.glut = kf(t, (0, 1.0), (d, 0.6))
        c = kf(t, (d * 0.30, 0.0), (d * 0.86, 1.08), (d, 1.0))
        h.s["tarnung"] = np.array([0.55 + 0.45 * min(1, c), max(0.001, c), 0.55 + 0.45 * min(1, c)]) if c > 0.001 else np.full(3, 0.001)
        h.dreh("tarnung", 0, 0, math.sin(t * 3.1) * 3 * bogen_(c))
        a.bei(h, 1.0 - 0.7 * max(0, k))
        ducken(h, a, k)

    def still(h):
        kauern(h, a, 1.0)
        biege(h, 14)
        h.dreh("huefte", 0, 40, 0)
        h.dreh("kopf", 8, -40, 0)
        # zwei Augen glimmen auf, blinzeln, verschwinden
        t = h.t
        k = kf(t, (52, 0.0), (56, 1.0), (70, 1.0), (72, 0.0), (74, 1.0), (92, 1.0), (97, 0.0))
        blick(h, k * 1.7)                                                           # (im Spiel sind sie nur zwei Bildpunkte klein: So sieht man sie)
        spaehen(h, a)
        h.glut = 1.7 + 0.25 * h.welle(0.25)
        h.s["tarnung"] = np.array([1 + 0.006 * h.welle(0.25), 1 + 0.010 * h.welle(0.25, 0.2), 1 + 0.006 * h.welle(0.25)])
        h.dreh("tarnung", 0.5 * wedelt * h.welle(0.25, 0.1), 0, 0.8 * wedelt * h.welle(0.125))
        a.bei(h, 0.3)
        ducken(h, a, 1.0)
    return [Clip("tarn", 160, True, still), Clip("auf", dauer, False, auf, marken={"da": 6}), Clip("ab", dauer + 3, False, ab)]


def zuenden(a: Wer, dick=0.24, extra=None, dauer=30, ruettelt=1.0) -> Clip:
    """
    Die Lunte brennt: Er stemmt sich auf die Beine, der Druck steigt Stück für Stück in ihm hoch, Augen und Maul glühen. Das Spiel spielt es vor und zurück, je nachdem, wie weit die
    Lunte ist.
    """
    def fn(h):
        u = h.t / h.dauer
        k = sanft(u) ** 0.8
        p = 0.5 + 0.5 * math.sin(TAU * (h.t / 7.0 + (h.t / 15.0) ** 2))
        z = k ** 1.4 * ruettelt
        g = [1 + dick * w * (sanft(u * 1.75 - 0.20 * i) * 0.86 + 0.24 * k * (0.5 + 0.5 * math.sin(TAU * (h.t / 7.0 + (h.t / 15.0) ** 2) - 0.9 * i))) for i, w in enumerate((0.55, 1.0, 1.15, 0.8, 0.42))]
        stand(h, a.tief - 0.32 * k + 1.0 * bogen_(u * 2.2), -5 * k, 0, 0, -0.5 * k)
        dicke(h, *g)
        h.gross("kopf", 1, 1 + 0.10 * k + 0.03 * p * k, 1)
        kuerzer(h, 1.0 * bogen_(u * 2.2) - 1.4 * k)
        biege(h, 10 * bogen_(u * 2.2) - 11 * k * a.weich)
        h.dreh("kopf", -12 * k, math.sin(h.t * 2.1) * 2.6 * z, math.sin(h.t * 2.9) * 4.2 * z)
        h.schieb("huefte", math.sin(h.t * 4.7) * 0.30 * z, math.sin(h.t * 6.1 + 1) * 0.14 * z, math.sin(h.t * 5.3 + 2) * 0.28 * z)
        h.dreh("bauch", 0, 0, math.sin(h.t * 3.7) * 2.0 * z)
        blick(h, max(a.auge(), min(1.0, u * 4.0)), min(1.0, k * 1.2))
        h.glut = 1 + k * (0.7 + 0.6 * p)
        a.bei(h, 1 + k)
        if extra:
            extra(h, k, p)
        h.fuesse({b: ((0.7 if b[1] == "l" else -0.7) * k, 0, (0.6 if b[0] == "v" else -0.6) * k) for b in BEINE})
    return Clip("zuenden", dauer, False, fn)


def tod(a: Wer, seite=1.0, dauer=30, extra=None, liegt=2.0, kipp=86.0) -> Clip:
    """Er bäumt sich noch einmal auf, die Knie geben nach, und er schlägt der Länge nach hin – der Rücken kommt später an als die Hüfte."""
    def fn(h):
        t = h.t
        b = kf(t, (0, 0.0), (4, 1.0, "a"), (9, 0.0))
        k = kf(t, (0, 0.0), (4, 0.0), (15, 1.0, "e"), (dauer, 1.0))
        o = kf(t, (3, 0.0), (11, 1.0), (17, -0.55, "e"), (21, 0.22), (25, -0.06), (dauer, 0.0))
        w = nach(t, 16, 3.0, 0.26)
        ein = kf(t, (3, 0.0), (9, 1.0), (15, 0.0))
        stand(h, a.tief + liegt * k - 0.6 * b + 1.6 * ein, -14 * b + 5 * k, 7 * k * seite, seite * (kipp * k + w * 3), 0, seite * -2.6 * k)
        biege(h, (-22 * b + 7 * k) * a.weich, 0, seite * (-34 * max(0, o) * a.weich - 20 * min(0, o) + w * 4))
        h.dreh("kopf", -16 * b + 12 * k + w * 6, 14 * k * seite, seite * (-12 * max(0, o) + w * 7))
        blick(h, a.auge() * kf(t, (0, 1.0), (14, 1.0), (19, 0.0)) if a.immer else kf(t, (0, 0.0), (3, 1.0), (10, 0.7), (18, 0.0)), 0.7 * b)
        h.glut = kf(t, (0, 1.0), (4, 1.7), (16, 0.7), (27, 0.0))
        a.bei(h, 1 - k)
        if extra:
            extra(h, k, b)
        for n, (_, _, fu) in h.w.info["beine"].items():
            h.fuss(n, (fu[0], fu[1], fu[2] + (1.4 * b if n[0] == "v" else 0)), 1 - k)
            v = 1 if n[0] == "v" else -1
            s = 1 if n[1] == "l" else -1
            h.dreh("ober_" + n, v * -20 * k, 0, s * (12 + 5 * w) * k)
            h.dreh("unter_" + n, v * 30 * k, 0, s * -12 * k)
    return Clip("tod", dauer, False, fn)


def kreis(h: Haltung, namen, x=4.0, z=7.0, hz=0.5) -> None:
    """Lose Teile spielen leise vor sich hin (nachschwingen tun sie im Spiel von selbst)."""
    for i, n in enumerate(namen):
        h.dreh(n, x * h.welle(hz, i * 0.23), 0, z * h.welle(hz, i * 0.31 + 0.2))


# ================================================================== Wald: gemächlich, er wiegt sich wie ein Bäumchen im Wind

@clips("wald")
def _():
    a = Wer(bei=lambda h, k: kreis(h, ("zweig",), 4 * k, 6 * k, 0.5), spaeht=(0.6, 6.4))

    def angriff(h):
        """Wurzelgriff: Er bäumt sich auf und rammt die Vorderbeine in den Boden – unter dem Ziel brechen Wurzeln heraus."""
        t = h.t
        auf = kf(t, (0, 0.0), (10, 1.0), (14, -0.5, "e"), (27, -0.42), (38, 0.0))
        w = nach(t, 14, 4.0, 0.2)
        halt = kf(t, (13, 0.0), (15, 1.0), (28, 1.0), (36, 0.0))
        p, q = max(0, auf), max(0, -auf)
        stand(h, a.tief - 0.7 * p + 2.4 * q - w * 0.4, -25 * p + 24 * q + w * 3, 0, 1.4 * math.sin(t * 2.3) * halt, -1.6 * p + 1.0 * q)
        biege(h, -30 * p + 26 * q - w * 5, 0, 2 * math.sin(t * 2.3 + 1) * halt)
        h.dreh("kopf", 12 * p - 34 * q - w * 5, 5 * math.sin(t * 1.4) * halt, 0)
        blick(h, kf(t, (0, 0.0), (6, 1.0), (30, 1.0), (37, 0.0)), kf(t, (9, 0.0), (14, 1.0), (28, 0.7), (36, 0.0)))
        h.glut = kf(t, (0, 1.0), (10, 1.6), (14, 2.4), (28, 1.8), (38, 1.0))
        hoch = kf(t, (0, 0.0), (3, 0.0), (10, 1.0), (14, 0.0, "e"))
        vor = kf(t, (3, 0.0), (10, 1.0), (14, 1.5), (29, 1.5), (36, 0.0))
        rein = kf(t, (13, 0.0), (15, 1.0), (28, 1.0), (34, 0.0))
        a.bei(h, 1 + p)
        h.fuesse({b: ((0.5 if b == "vl" else -0.5) * hoch, 4.6 * hoch - 1.5 * rein, 1.7 * vor) for b in ("vl", "vr")})

    return [ruhe(a, wiege=3.0), umsehen(a, 42), gang(a, weit=5.2, hoch=2.0, boden=0.64, roll=4.4, welle=9.0, gier=3.6, lehn=2.0, krumm=4.0, wipp=0.4),
            gang(a, "lauf", 16.0, weit=7.0, hoch=3.0, boden=0.46, folge="trab", tief=1.9, wipp=0.8, roll=4.0, welle=8.0, nick=2.6, gier=4.0, lehn=11, krumm=12, buckel=5, stauch=0.05), treffer(a),
            *verstecken(a), Clip("angriff", 38, False, angriff, marken={"treffer": 14}), zuenden(a), tod(a)]


# ================================================================== Wüste: hastig, die Füße kommen kaum zur Ruhe auf dem heißen Sand

@clips("wueste")
def _():
    a = Wer(tief=0.45, spaeht=(0.0, 10.5))
    r = ruhe(a, 80, 0.25, wiege=2.0, blickt=9.0)
    alt = r.fn

    def fn(h):
        """Ab und zu hebt er einen Fuß vom heißen Boden."""
        alt(h)
        z = {}
        for i, b in enumerate(("vl", "hr", "vr", "hl")):
            u = (h.t - 6 - i * 19) / 10.0
            z[b] = (0, 1.25 * bogen_(u) if 0 < u < 1 else 0.0, 0.4 * bogen_(u) * (1 if b[0] == "v" else -1) if 0 < u < 1 else 0.0)
        h.fuesse(z)
    r.fn = fn

    def angriff(h):
        """Stachelsalve: Er zieht sich zusammen, zittert – und schnellt auseinander, dass die Stacheln fliegen."""
        t = h.t
        k = kf(t, (0, 0.0), (9, 1.0), (10.5, 1.06), (12.5, -1.0, "e"), (17, 0.40), (22, -0.14), (30, 0.0))
        zu, auf = max(0, k), max(0, -k)
        stand(h, a.tief + 2.3 * zu, 6 * zu - 6 * auf, 0, math.sin(t * 4.4) * 1.4 * zu)
        kuerzer(h, 4.2 * zu - 2.6 * auf)
        dicke(h, 1 + 0.10 * zu, 1 + 0.18 * zu - 0.05 * auf, 1 + 0.22 * zu - 0.07 * auf, 1 + 0.16 * zu - 0.05 * auf, 1 + 0.04 * zu)
        biege(h, 20 * zu - 24 * auf, 0, math.sin(t * 5.1) * 3 * zu)
        h.dreh("kopf", 12 * zu - 12 * auf, 0, math.sin(t * 6.3) * 2.5 * zu)
        blick(h, kf(t, (0, 0.0), (8, 0.35), (12, 1.0, "e"), (22, 1.0), (30, 0.0)), 1.0 * auf)
        h.glut = 1 + auf * 1.2 + zu * 0.3
        h.fuesse({b: ((0.8 if b[1] == "l" else -0.8) * (auf - 0.4 * zu), 0, (0.6 if b[0] == "v" else -0.6) * (auf - 0.4 * zu)) for b in BEINE})

    return [r, umsehen(a, 50, 60, True), gang(a, dauer=16.0, weit=4.2, hoch=3.0, boden=0.44, folge="trab", tief=1.2, wipp=0.75, roll=4.6, welle=7.0, gier=5.0, lehn=2.0, krumm=3.0, stauch=0.045),
            gang(a, "lauf", 14.0, weit=6.2, hoch=3.8, boden=0.38, folge="trab", tief=1.7, wipp=1.1, roll=6.0, welle=9.0, nick=3.0, gier=7.0, lehn=10, krumm=10, buckel=5, stauch=0.06),
            treffer(a, extra=lambda h, k: dicke(h, 1, 1 + 0.05 * k, 1 + 0.05 * k, 1 + 0.05 * k, 1)), *verstecken(a), Clip("angriff", 30, False, angriff, marken={"treffer": 12}),
            zuenden(a, 0.28), tod(a, -1.0)]


# ================================================================== Schnee: er stapft, schüttelt sich und rennt mit gesenktem Kopf

@clips("schnee")
def _():
    a = Wer(tief=0.4, spaeht=(-1.0, 4.6), versteck=0.52)

    def frieren(h):
        """Ein Schauer läuft über ihn."""
        k = kf(h.t, (0, 0.0), (52, 0.0), (55, 1.0), (62, 0.7), (68, 0.0), (80, 0.0))
        h.dreh("kopf", 0, math.sin(h.t * 5.6) * 5 * k, math.sin(h.t * 5.6 + 1) * 4 * k)
        h.dreh("bauch", 0, math.sin(h.t * 5.6 - 1) * 4 * k, 0)

    def angriff(h):
        """Er scharrt, senkt den Kopf wie ein Widder …"""
        t = h.t
        k = kf(t, (0, 0.0), (8, 1.0), (24, 1.0))
        s = kf(t, (4, 0.0), (7, 1.0), (10, 0.0), (13, 0.0), (16, 1.0), (19, 0.0))
        rueck = kf(t, (0, 0.0), (6, 0.5), (18, 1.0), (24, 1.5))
        stand(h, a.tief + 1.7 * k, 13 * k, 0, 2.0 * math.sin(t * 0.9) * k, -1.6 * rueck)
        biege(h, 46 * k + 4 * math.sin(t * 0.8) * k, 0, 0)
        h.dreh("kopf", 4 * k, 7 * math.sin(t * 0.66) * k, 0)
        kuerzer(h, 1.6 * k)
        blick(h, kf(t, (0, 0.0), (6, 1.0)), 0.5 * k)
        h.glut = 1 + 0.9 * k
        h.fuesse({"vl": (0, 2.6 * bogen_(s), 2.0 * math.sin(TAU * kf(t, (4, 0.0), (10, 1.0, "l"), (13, 1.0), (19, 2.0, "l"))))})

    def gesenkt(h, ph):
        biege(h, 44)
        h.dreh("kopf", 22, 0, 0)

    def stoss(h):
        """… und reißt ihn hoch, dass alles fliegt, was im Weg steht."""
        t = h.t
        k = kf(t, (0, 0.7), (3, 1.0), (6, -1.0, "a"), (10, -0.6), (18, 0.0))
        p, q = max(0, k), max(0, -k)
        stand(h, a.tief + 1.8 * p - 0.5 * q, 14 * p - 14 * q, 0, 0, 1.0 * -k)
        biege(h, 50 * p - 44 * q)
        h.dreh("kopf", 6 * p - 16 * q, 0, 0)
        kuerzer(h, 1.4 * p - 1.6 * q)
        blick(h, kf(t, (0, 1.0), (12, 1.0), (18, 0.0)), 1.0 * q)
        h.glut = kf(t, (0, 1.9), (6, 2.3), (18, 1.0))
        h.fuesse({b: (0, 3.0 * bogen_((t - 3) / 9.0), 1.2 * bogen_((t - 3) / 9.0)) for b in ("vl", "vr")})

    return [ruhe(a, wiege=1.8, extra=frieren), umsehen(a, 36), gang(a, dauer=24.0, weit=4.8, hoch=2.8, boden=0.68, tief=1.6, wipp=0.7, roll=5.6, welle=5.0, nick=2.4, gier=2.6, lehn=6.0, krumm=9.0, stauch=0.05),
            gang(a, "lauf", 16.0, weit=7.4, hoch=3.2, boden=0.42, folge="galopp", tief=2.0, wipp=1.0, roll=1.6, welle=2.0, nick=6.0, gier=1.5, lehn=9, krumm=14, buckel=12, einmal=True, stauch=0.06),
            gang(a, "sturm", 20.0, weit=8.0, hoch=3.6, boden=0.38, folge="galopp", tief=2.2, wipp=1.2, roll=1.4, welle=1.0, nick=6.0, gier=1.2, lehn=12, krumm=0, buckel=12, einmal=True, stauch=0.07, kopf=0.0,
                 augen=1.0, maul=0.6, glut=1.9, extra=gesenkt),
            treffer(a), *verstecken(a, wedelt=0.0), Clip("angriff", 24, False, angriff, marken={"los": 22}), Clip("stoss", 18, False, stoss, marken={"treffer": 5}), zuenden(a, 0.26), tod(a)]


# ================================================================== Höhle: er schleicht geduckt und horcht

@clips("hoehle")
def _():
    faeden = tuple(f"faden{i}" for i in range(6))
    a = Wer(tief=0.7, immer=True, bei=lambda h, k: kreis(h, faeden, 3 * k, 4 * k, 0.4), spaeht=None)

    def horchen(h):
        h.dreh("kopf", 3 * h.welle(0.4), 5 * h.welle(0.2), 10 * h.welle(0.1, 0.3))
        h.glut = 1 + 0.25 * h.welle(0.35, 0.2)

    def schleichen(ph):
        """Zwei Schritte, dann hält er inne."""
        return ph - 0.055 * math.sin(TAU * 2 * ph) / 1.0

    def angriff(h):
        """Sporenwolke: Er presst sich zusammen wie ein Blasebalg und stößt sie aus – zweimal."""
        t = h.t
        k = kf(t, (0, 0.0), (12, 1.0), (14, 1.05), (17, -1.0, "e"), (22, 0.55), (25, -0.75, "e"), (31, 0.15), (38, 0.0))
        zu, auf = max(0, k), max(0, -k)
        stand(h, a.tief + 2.2 * zu, 4 * zu - 6 * auf)
        kuerzer(h, 4.6 * zu - 1.6 * auf)
        dicke(h, 1 + 0.08 * zu, 1 + 0.20 * zu - 0.05 * auf, 1 + 0.26 * zu - 0.08 * auf, 1 + 0.18 * zu - 0.05 * auf, 1 + 0.05 * zu)
        biege(h, 16 * zu - 22 * auf)
        h.dreh("kopf", 8 * zu - 20 * auf, 0, 0)
        h.gross("kopf", 1 + 0.08 * zu - 0.05 * auf, 1 - 0.14 * zu + 0.14 * auf, 1 + 0.08 * zu - 0.05 * auf)
        blick(h, 1 - 0.7 * zu, 1.0 * auf)
        h.glut = 1 + 0.6 * zu + 1.6 * auf
        a.bei(h, 1)
        h.fuesse()

    return [ruhe(a, 100, 0.3, wiege=1.6, blickt=3.0, extra=horchen), umsehen(a, 56, 64, True),
            gang(a, dauer=30.0, weit=5.6, hoch=1.5, boden=0.72, tief=2.0, wipp=0.25, roll=2.6, welle=4.0, nick=1.0, gier=3.4, lehn=8.0, krumm=20.0, stauch=0.02, takt=schleichen),
            gang(a, "lauf", 16.0, weit=7.6, hoch=2.4, boden=0.48, folge="trab", tief=2.2, wipp=0.6, roll=3.0, welle=6.0, nick=2.2, gier=5.0, lehn=13, krumm=20, buckel=5, stauch=0.04), treffer(a),
            *verstecken(a, 16, wedelt=0.3), Clip("angriff", 38, False, angriff, marken={"treffer": 16, "nochmal": 25}), zuenden(a), tod(a)]


# ================================================================== Dschungel: er federt und schaukelt, der Blätterkragen wippt

@clips("dschungel")
def _():
    lianen = tuple(f"liane{i}" for i in range(4))

    def bei(h, k):
        kreis(h, lianen, 4 * k, 6 * k, 0.4)
        for i in range(1, 4):
            g = 1 + 0.05 * h.welle(0.5, i * 0.3)
            h.gross(f"kapsel{i}", g)
    a = Wer(tief=0.5, bei=bei, weich=1.2, spaeht=(0.0, 6.4))

    def angriff(h):
        """Samenwurf: Er biegt sich weit zurück wie ein Katapult und schnellt vor – eine Kapsel fliegt ihm über den Kopf davon."""
        t = h.t
        k = kf(t, (0, 0.0), (6, -0.18), (17, 1.0), (18.5, 1.05), (21, -1.0, "e"), (27, 0.24), (32, -0.08), (38, 0.0))
        p, q = max(0, k), max(0, -k)
        stand(h, a.tief + 1.4 * p + 0.6 * q, -13 * p + 15 * q, 0, 0, -1.4 * p + 1.4 * q)
        biege(h, -58 * p + 54 * q)
        h.dreh("kopf", -6 * p + 4 * q, 0, 0)
        kuerzer(h, 0.8 * p - 1.2 * q)
        blick(h, kf(t, (0, 0.0), (10, 1.0), (28, 1.0), (38, 0.0)), kf(t, (17, 0.0), (21, 1.0), (30, 0.0)))
        h.glut = kf(t, (0, 1.0), (17, 1.6), (21, 2.0), (38, 1.0))
        bei(h, 1)
        # die oberste Kapsel reift, fliegt fort und wächst wieder nach
        h.gross("kapsel1", max(0.001, kf(t, (4, 1.0), (16, 1.5), (20, 1.5), (21, 0.0), (28, 0.0), (38, 1.0, "r"))))
        h.fuesse()

    def reif(h, k, p):
        for i in range(1, 4):
            h.gross(f"kapsel{i}", 1 + 0.45 * k + 0.12 * p * k)

    return [ruhe(a, wiege=3.4), umsehen(a, 46), gang(a, dauer=20.0, weit=5.6, hoch=2.4, boden=0.58, folge="pass", tief=1.5, wipp=0.7, roll=7.0, welle=13.0, nick=2.0, gier=3.0, lehn=2.0, krumm=4.0, stauch=0.05),
            gang(a, "lauf", 16.0, weit=7.6, hoch=3.6, boden=0.42, folge="galopp", tief=2.0, wipp=1.2, roll=2.4, welle=5.0, nick=6.0, gier=3.0, lehn=9, krumm=8, buckel=16, einmal=True, stauch=0.08), treffer(a, 1.2),
            *verstecken(a, 16), Clip("angriff", 38, False, angriff, marken={"pfluecken": 8, "treffer": 21}), zuenden(a, 0.24, reif), tod(a, -1.0)]


# ================================================================== Sumpf: alles an ihm wabbelt

@clips("sumpf")
def _():
    blasen_ = tuple(f"blase{i}" for i in range(1, 6))
    algen = tuple(f"alge{i}" for i in range(6))

    def blasen(h, k=1.0, gross=0.0):
        for i, b in enumerate(blasen_):
            h.gross(b, 1 + 0.08 * h.welle(0.45 + 0.05 * (i % 3), i * 0.17) * k + gross * (0.8 + 0.2 * (i % 2)))

    def bei(h, k):
        blasen(h)
        kreis(h, algen, 3 * k, 4 * k, 0.35)
        kreis(h, ("schilf",), 3 * k, 5 * k, 0.35)
    a = Wer(tief=0.7, bei=bei, weich=1.15, spaeht=(1.4, 4.4), versteck=0.52)

    def wabbeln(h, ph):
        c = TAU * 2 * ph
        dicke(h, *(1 + 0.07 * math.sin(c + 2.6 - 0.75 * i) * (1.0, 1.1, 1.1, 0.8, 0.25)[i] for i in range(5)))

    def rund(h):
        dicke(h, *(1 + 0.035 * h.welle(0.4, -0.13 * i) * (0.7, 1.0, 1.1, 0.8, 0.2)[i] for i in range(5)))

    def angriff(h):
        """Faulgas: Er pumpt sich prall und bläst eine Wolke aus, die gleich darauf zündet."""
        t = h.t
        voll = kf(t, (0, 0.0), (13, 1.0), (16, 1.08), (34, 0.0, "l"), (46, 0.0))
        aus = kf(t, (14, 0.0), (17, 1.0, "a"), (31, 1.0), (38, 0.0))
        pump = 0.5 + 0.5 * math.sin(TAU * t / 4.6)
        stand(h, a.tief + 0.5 * voll, -9 * voll + 13 * aus, 0, math.sin(t * 2.9) * 1.4 * aus)
        dicke(h, 1 + 0.12 * voll, 1 + (0.30 + 0.05 * pump) * voll, 1 + (0.36 + 0.07 * pump) * voll, 1 + 0.20 * voll, 1 + 0.03 * voll)
        kuerzer(h, 1.4 * voll - 0.6 * aus)
        biege(h, -20 * voll + 34 * aus)
        h.dreh("kopf", -4 * voll - 10 * aus, 9 * math.sin((t - 16) * 0.36) * aus, 0)
        blick(h, kf(t, (0, 0.0), (8, 1.0), (34, 1.0), (44, 0.0)), aus)
        h.glut = 1 + 0.9 * voll + 0.4 * aus
        blasen(h, 1, 0.42 * voll - 0.2 * aus)
        kreis(h, algen, 3, 4, 0.35)
        h.fuesse()

    def extra(h, k, p):
        for i, b in enumerate(blasen_):
            h.gross(b, 1 + (0.42 + 0.12 * math.sin(h.t * 1.9 + i)) * k)

    def leer(h, k, b):
        for n in blasen_:
            h.gross(n, 1 - 0.5 * k, 1 - 0.65 * k, 1 - 0.5 * k)

    return [ruhe(a, wiege=2.4, extra=rund), umsehen(a, 34), gang(a, dauer=24.0, weit=4.6, hoch=2.0, boden=0.62, folge="pass", tief=1.7, wipp=0.8, roll=8.0, welle=11.0, nick=1.6, gier=2.4, lehn=2.0, krumm=5.0,
                                                               stauch=0.07, extra=wabbeln),
            gang(a, "lauf", 18.0, weit=6.4, hoch=3.4, boden=0.42, folge="sprung", tief=2.1, wipp=1.7, roll=1.4, welle=2.0, nick=4.0, gier=1.0, lehn=6, krumm=8, buckel=12, einmal=True, stauch=0.13, extra=wabbeln),
            treffer(a, 1.1, extra=lambda h, k: dicke(h, 1, 1 + 0.12 * k, 1 + 0.16 * k, 1 + 0.10 * k, 1)), *verstecken(a, 14, wedelt=0.3), Clip("angriff", 46, False, angriff, marken={"treffer": 17, "ende": 32}),
            zuenden(a, 0.38, extra), tod(a, extra=leer)]


# ================================================================== Küste: er wogt wie Seegras in der Strömung

@clips("kueste")
def _():
    tang = tuple(f"tang{i}" for i in range(5))
    ARM = ("arm", "arm2", "arm3")

    def bei(h, k):
        kreis(h, tang, 4 * k, 7 * k, 0.4)
        h.dreh("arm", 6 * h.welle(0.3) * k, 0, -5 * h.welle(0.3, 0.2) * k)
        h.dreh("arm2", 8 * h.welle(0.3, -0.12) * k, 0, 0)
    a = Wer(tief=0.45, bei=bei, weich=1.2, spaeht=(1.0, 3.9))

    def angriff(h):
        """Tangseil: Er holt mit dem ganzen Leib aus, wirft den Arm – und zieht, was er erwischt, zu sich heran."""
        t = h.t
        aus = kf(t, (0, 0.0), (8, 1.0), (9, 1.0), (12, -1.0, "e"), (15, -0.92), (30, -0.5), (40, 0.0))
        zug = kf(t, (14, 0.0), (18, 1.0), (22, 0.45), (26, 1.0), (31, 0.5), (40, 0.0))
        p, q = max(0, aus), max(0, -aus)
        stand(h, a.tief + 1.2 * zug, -6 * p + 6 * q - 13 * zug, 12 * aus, 0, -1.6 * zug)
        biege(h, -14 * p + 20 * q - 30 * zug, 26 * aus, 6 * aus)
        h.dreh("kopf", 6 * q + 12 * zug, -26 * aus, 0)
        h.dreh("arm", kf(t, (0, 0.0), (8, 96.0), (12, -98.0, "e"), (30, -78.0), (40, 0.0)), 0, -26 * p)
        h.dreh("arm2", kf(t, (0, 0.0), (8, 46.0), (12, -14.0, "e"), (30, -22.0), (40, 0.0)), 0, 0)
        h.dreh("arm3", kf(t, (0, 0.0), (8, 40.0), (12, 0.0, "e"), (40, 0.0)), 0, 0)
        kreis(h, tang, 4, 7, 0.4)
        h.straff = kf(t, (0, 0.2), (8, 0.7), (30, 0.7), (40, 0.0))
        blick(h, kf(t, (0, 0.0), (8, 1.0), (32, 1.0), (40, 0.0)), 0.8 * q)
        h.glut = kf(t, (0, 1.0), (12, 2.0), (30, 1.6), (40, 1.0))
        h.fuesse({"vl": (0.4 * zug, 0, 1.0 * zug), "vr": (-0.4 * zug, 0, 1.0 * zug)})

    def schwimmen(h):
        """Er schlängelt sich durchs Wasser, die Beine rudern."""
        c = TAU * h.t / h.dauer
        stand(h, a.tief - 1.0 + 0.5 * math.sin(c), 40 + 4 * math.sin(c), 0, 4 * math.sin(c + 0.8))
        schlaengeln(h, c, 16, 0, 14, 0.8, 0.8)
        h.dreh("kopf", -34, 0, 0)
        for i, b in enumerate(BEINE):
            s = 1 if b[1] == "l" else -1
            q = c + (0 if b[0] == "v" else math.pi * 0.5) + (0 if s > 0 else math.pi)
            h.dreh("ober_" + b, 34 * math.sin(q) + (18 if b[0] == "h" else -6), 0, s * 14)
            h.dreh("unter_" + b, 20 + 24 * math.sin(q - 0.9), 0, 0)
        h.dreh("arm", 46 + 12 * math.sin(c - 0.6), 0, 0)
        blick(h, 0.0)

    def extra(h, k, p):
        h.dreh("arm", -46 * k, 0, -34 * k + 8 * math.sin(h.t * 2.3) * k)
        h.dreh("arm2", -30 * k + 12 * math.sin(h.t * 2.9) * k, 0, 0)

    return [ruhe(a, wiege=4.0, blickt=5.0), umsehen(a, 44), gang(a, dauer=22.0, weit=5.4, hoch=1.9, boden=0.62, tief=1.4, wipp=0.45, roll=4.0, welle=14.0, nick=1.4, gier=6.0, lehn=2.0, krumm=4.0),
            gang(a, "lauf", 16.0, weit=7.4, hoch=2.8, boden=0.46, folge="trab", tief=2.0, wipp=0.8, roll=4.0, welle=13.0, nick=2.4, gier=8.0, lehn=10, krumm=12, buckel=6, stauch=0.05),
            Clip("schwimmen", 20, True, schwimmen, 22.0), treffer(a, 1.1), *verstecken(a, 14, wedelt=0.2), Clip("angriff", 40, False, angriff, marken={"treffer": 13, "zug": 18}), zuenden(a, 0.24, extra), tod(a)]


# ================================================================== Berge: schwer, jeder Schritt sitzt

@clips("berg")
def _():
    a = Wer(tief=0.4, weich=0.55, spaeht=(0.4, 7.4))

    def schwer(ph):
        """Der Fuß hebt sich langsam und fällt."""
        return ph + 0.03 * math.sin(TAU * 4 * ph)

    def block(h, k, dreh=0.0):
        """Er rollt sich zum Felsblock zusammen."""
        kauern(h, a, k * 1.05)
        biege(h, 30 * k)
        h.dreh("kopf", 24 * k, 0, 0)
        g = kf(k, (0.42, 0.0), (0.92, 1.0))
        h.s["tarnung"] = np.full(3, max(0.001, g))
        if dreh:
            h.dreh("tarnung", dreh, 0, 0)

    def einrollen(h):
        k = kf(h.t, (0, 0.0), (4, -0.16), (12, 1.0))
        block(h, k)
        blick(h, kf(h.t, (0, 0.0), (3, 1.0), (9, 1.0), (12, 0.0)))
        h.glut = 1 + max(0, k)
        h.schieb("tarnung", 0, 2.2 * bogen_((h.t - 5) / 7.0), 0)
        h.fuesse()

    def rollen(h):
        ph = h.t / h.dauer
        block(h, 1.0, 360 * ph)
        h.dreh("tarnung", 0, 0, 3.0 * math.sin(TAU * ph))
        h.schieb("tarnung", 0, 0.7 * abs(math.sin(TAU * ph)), 0)
        blick(h, 0.0)
        h.glut = 2.0
        h.fuesse()

    def ausrollen(h):
        k = kf(h.t, (0, 1.0), (7, -0.34, "a"), (11, 0.10), (16, 0.0))
        w = nach(h.t, 6, 3.0, 0.2)
        block(h, max(-0.4, k))
        h.dreh("huefte", w * 5, 0, w * 3)
        h.s["tarnung"] = np.array([kf(h.t, (0, 1.0), (4, 1.12), (6, 1.3)), max(0.001, kf(h.t, (0, 1.0), (4, 1.0), (6, 0.0, "e"))), kf(h.t, (0, 1.0), (4, 1.12), (6, 1.3))])
        blick(h, kf(h.t, (2, 0.0), (5, 1.0), (12, 1.0), (16, 0.0)), kf(h.t, (4, 0.0), (8, 1.0), (15, 0.0)))
        h.glut = 1 + max(0, k)
        h.fuesse()

    return [ruhe(a, 100, 0.2, wiege=1.2, blickt=4.0, atem=0.012), umsehen(a, 34, 70),
            gang(a, dauer=28.0, weit=4.6, hoch=2.2, boden=0.70, tief=1.3, wipp=0.55, roll=5.4, welle=4.0, nick=2.0, gier=2.4, lehn=3.0, krumm=3.0, stauch=0.05, takt=schwer),
            gang(a, "lauf", 18.0, weit=6.4, hoch=3.0, boden=0.50, folge="trab", tief=1.8, wipp=0.9, roll=5.0, welle=4.0, nick=3.4, gier=4.0, lehn=9, krumm=8, buckel=5, stauch=0.06), treffer(a, 0.55),
            *verstecken(a, 16, wedelt=0.0), Clip("angriff", 12, False, einrollen, marken={"los": 11}), Clip("rollen", 10, True, rollen, 54.0), Clip("ausrollen", 16, False, ausrollen), zuenden(a, 0.17), tod(a)]


# ================================================================== Tiefe: genau und ruckhaft, als wäre er aus Glas

@clips("tiefe")
def _():
    a = Wer(tief=0.35, immer=True, weich=0.7, spaeht=(-0.6, 4.6))

    def funkeln(h):
        h.glut = 1 + 0.35 * h.welle(0.4, 0.1)

    def takt(ph):
        """Er setzt jeden Schritt in einem Ruck und steht dazwischen still."""
        n = 4
        i = math.floor(ph * n)
        return (i + sanft((ph * n - i) * 1.5)) / n

    def angriff(h):
        """Kristallspeere: Er springt und schlägt mit allen vieren in den Stein; in einer Reihe schießen Kristalle hoch."""
        t = h.t
        duck = kf(t, (0, 0.0), (5, 1.0), (8, 0.0))
        flug = kf(t, (6, 0.0), (10.5, 1.0, "a"), (14, 0.0, "e"))
        k = kf(t, (12, 0.0), (14, 1.0), (28, 0.85), (38, 0.0))
        w = nach(t, 14, 4.4, 0.2)
        stand(h, a.tief + 1.8 * duck + 2.6 * k - 5.4 * flug - w * 0.4, -9 * flug + 9 * k, 0, 0)
        kuerzer(h, 2.4 * duck - 2.2 * flug + 2.2 * k + w * 0.8)
        biege(h, 12 * duck - 26 * flug + 26 * k - w * 5)
        h.dreh("kopf", -10 * duck + 6 * flug - 22 * k, 0, 0)
        blick(h, 1.0, kf(t, (6, 0.0), (14, 1.0), (28, 0.8), (36, 0.0)))
        h.glut = kf(t, (0, 1.0), (11, 1.8), (14, 2.8), (28, 1.6), (38, 1.0))
        h.fuesse({b: ((1.3 if b[1] == "l" else -1.3) * k, 5.0 * flug - 1.0 * k, (1.2 if b[0] == "v" else -1.2) * k) for b in BEINE})

    return [ruhe(a, 100, 0.2, wiege=1.4, blickt=5.0, atem=0.010, extra=funkeln), umsehen(a, 44, 64, True),
            gang(a, dauer=26.0, weit=5.0, hoch=2.2, boden=0.70, tief=1.2, wipp=0.3, roll=2.4, welle=4.0, nick=1.0, gier=2.6, lehn=3.0, krumm=3.0, stauch=0.02, takt=takt),
            gang(a, "lauf", 16.0, weit=7.0, hoch=3.0, boden=0.48, folge="trab", tief=1.8, wipp=0.7, roll=2.8, welle=5.0, nick=2.2, gier=3.4, lehn=10, krumm=10, buckel=4, stauch=0.04), treffer(a, 0.8),
            *verstecken(a, 16, wedelt=0.0), Clip("angriff", 38, False, angriff, marken={"treffer": 14}), zuenden(a, 0.16), tod(a, -1.0)]


# ================================================================== Nether: unruhig wie eine Flamme

@clips("glut")
def _():
    FL = ("flamme1", "flamme2", "flamme3")

    def flammen(h, k=1.0, neig=0.0):
        for i, b in enumerate(FL):
            s = 1 + 0.18 * h.welle(3.1 + i * 0.7, i * 0.3) + 0.11 * h.welle(5.3 + i, i * 0.21)
            h.gross(b, 1 + 0.06 * h.welle(2.7, i * 0.4), max(0.05, s * k), 1 + 0.06 * h.welle(2.3, i * 0.2))
            h.dreh(b, neig + 5 * h.welle(2.0, i * 0.3), 0, 8 * h.welle(1.6 + 0.4 * i, i * 0.25))
    a = Wer(tief=0.5, immer=True, bei=lambda h, k: flammen(h, 0.8 + 0.2 * k), spaeht=(0.0, 5.4))

    def zucken(h):
        h.glut = 1 + 0.22 * h.welle(0.9, 0.1)
        h.dreh("bauch", 0, 0, 1.6 * h.zittern(1.4))

    def angriff(h):
        """Er brüllt, die Flamme schießt hoch …"""
        t = h.t
        k = kf(t, (0, 0.0), (5, -0.7), (10, 1.0, "a"), (16, 1.0), (22, 0.3))
        p, q = max(0, k), max(0, -k)
        z = math.sin(t * 5.0) * p
        stand(h, a.tief + 1.8 * q - 0.2 * p, -7 * p + 6 * q, 0, z * 1.2, -0.6 * p)
        kuerzer(h, 2.4 * q - 1.8 * p)
        biege(h, 24 * q - 26 * p, 0, z * 2)
        h.dreh("kopf", 10 * q - 22 * p, 0, z * 3)
        dicke(h, 1, 1 + 0.06 * p, 1 + 0.12 * p, 1 + 0.12 * p, 1)
        flammen(h, 1 + 1.0 * p)
        blick(h, 1.0, p)
        h.glut = 1 + 1.4 * p
        h.fuesse({b: ((0.8 if b[1] == "l" else -0.8) * p, 0, (0.5 if b[0] == "v" else -0.5) * p) for b in BEINE})

    def brand(h, ph):
        flammen(h, 1.4, -46)

    def extra(h, k, p):
        for b in FL:
            h.gross(b, 1 + 0.35 * k, 1 + 1.1 * k, 1 + 0.35 * k)

    def aus(h, k, b):
        for n in FL:
            h.gross(n, max(0.02, 1 - 0.95 * k))

    return [ruhe(a, 80, 0.45, wiege=2.0, blickt=8.0, extra=zucken), umsehen(a, 48, 60, True),
            gang(a, dauer=16.0, weit=5.4, hoch=2.2, boden=0.54, folge="trab", tief=1.5, wipp=0.6, roll=3.4, welle=7.0, nick=1.8, gier=5.0, lehn=5.0, krumm=8.0, stauch=0.04),
            gang(a, "lauf", 14.0, weit=7.6, hoch=3.2, boden=0.42, folge="trab", tief=2.0, wipp=0.9, roll=3.6, welle=7.0, nick=3.0, gier=6.0, lehn=14, krumm=16, buckel=6, stauch=0.05, maul=0.5),
            gang(a, "sturm", 20.0, weit=8.2, hoch=3.6, boden=0.36, folge="galopp", tief=2.2, wipp=1.2, roll=1.8, welle=2.0, nick=6.0, gier=1.6, lehn=20, krumm=22, buckel=14, einmal=True, stauch=0.07, maul=1.0,
                 glut=2.0, extra=brand),
            treffer(a), *verstecken(a, 14, wedelt=0.0), Clip("angriff", 22, False, angriff, marken={"los": 18}), zuenden(a, 0.26, extra), tod(a, extra=aus)]


# ================================================================== Ende: er schwebt, und seine Stücke halten nur lose zusammen

@clips("leere")
def _():
    SC = ("scherbe1", "scherbe2", "scherbe3", "scherbe4")
    ORT = {"scherbe1": (6.8, 1.4), "scherbe2": (-7.0, -1.0), "scherbe3": (6.2, -2.6), "scherbe4": (-6.4, 2.2)}

    def kreisen(h, k=1.0, winkel=0.0, weit=0.0, hoch=0.0):
        """Die Splitter ziehen ihre Bahn um ihn."""
        for i, (b, (x, z)) in enumerate(ORT.items()):
            r, w = math.hypot(x, z) + weit, math.atan2(z, x) + math.radians(winkel) * (1 if i % 2 else 0.8)
            h.schieb(b, math.cos(w) * r - x, 1.0 * h.welle(0.25, i * 0.27) * k + hoch, math.sin(w) * r - z)
            h.dreh(b, 0, math.degrees(w) * -1.0 + 40 * h.welle(0.125, i * 0.2), 12 * h.welle(0.25, i * 0.33))

    def lose(h, auf=0.0, k=1.0):
        """Der Leib atmet in Stücken; {@code auf}: so weit (Bildpunkte) gehen sie auseinander, dazwischen sieht man die Leere."""
        for i, n in enumerate((*WIRBEL, "kopf")):
            h.schieb(n, 0, auf * 0.25 + (0.16 + 0.16 * h.welle(0.25, -0.12 * i)) * k, 0)
        o = sanft(auf / 3.0)
        h.s["kern"] = np.array([o, 1 + auf / 12.0, o]) if o > 0.01 else np.full(3, 0.001)

    def beine(h, zieh=0.0, k=1.0):
        """Sie hängen und pendeln nach."""
        for i, b in enumerate(BEINE):
            s = 1 if b[1] == "l" else -1
            h.dreh("ober_" + b, zieh * 0.7 + 7 * h.welle(0.25, i * 0.25) * k, 0, s * (4 + 3 * h.welle(0.25, i * 0.2)) * k)
            h.dreh("unter_" + b, zieh * 0.6 + 9 * h.welle(0.25, i * 0.25 - 0.12) * k + (8 if b[0] == "v" else -6), 0, 0)

    def schweb(h, hoch=2.2, k=1.0):
        h.schieb("huefte", 0, hoch + 0.8 * h.welle(0.25) * k, 0)

    a = Wer(tief=0.0, immer=True, spaeht=(0.2, 5.6))

    def ruhe_(h):
        schweb(h)
        h.dreh("huefte", 1.5 * h.welle(0.25, 0.2), 0, 1.6 * h.welle(0.125))
        schlaengeln(h, TAU * h.t / h.dauer, 0, 0, 6, 0.5, 0.8)
        lose(h)
        h.dreh("kopf", 2 * h.welle(0.25, 0.3), 7 * h.welle(0.125), 3 * h.welle(0.125, 0.2))
        kreisen(h)
        beine(h)
        blick(h, 1.0)
        h.glut = 1 + 0.25 * h.welle(0.5)

    def umsehen_(h):
        y = kf(h.t, (0, 0.0), (12, 76.0), (26, 76.0), (44, -76.0), (54, -76.0), (70, 0.0))
        schweb(h)
        biege(h, 0, y * 0.35, y * 0.05)
        h.dreh("kopf", -4, y * 0.65, y * 0.10)
        lose(h, 0.5)
        kreisen(h)
        beine(h)
        blick(h, 1.0)

    def gleiten(name, dauer, lehn, krumm, weg, hz):
        def fn(h):
            c = TAU * h.t / h.dauer
            schweb(h, 2.4)
            h.dreh("huefte", lehn + 2.0 * math.sin(c), 0, 3.0 * math.sin(c + 0.4))
            schlaengeln(h, c, 8, 4, 9, 0.7, 0.8)
            biege(h, krumm)
            h.dreh("kopf", -(lehn + krumm) * 0.85, 0, 0)
            lose(h, 0.4)
            kreisen(h, 1.0, 0, -0.6)
            beine(h, lehn * 1.5 + 6)
            blick(h, 1.0)
        return Clip(name, dauer, True, fn, weg)

    def getroffen(h):
        k = kf(h.t, (0, 0.0), (1.8, 1.0, "a"), (11, 0.0))
        w = nach(h.t, 1.5, 3.4, 0.24)
        schweb(h)
        h.schieb("huefte", 0, 0.6 * k, -1.6 * k)
        h.dreh("huefte", -10 * k, 8 * k, 6 * k)
        biege(h, -20 * k + 12 * w, 0, 8 * k)
        h.dreh("kopf", -10 * k + 10 * w, -12 * k, 8 * k)
        lose(h, 3.4 * k)
        kreisen(h, 1.0, 30 * k, 2.4 * k)
        beine(h, -22 * k)
        blick(h, 1 - 0.7 * k)
        h.glut = 1 + k

    def tarn(h, k):
        p = max(0.0, k)
        schweb(h, 2.2 * (1 - p) - 4.4 * p + 2.0 * max(0, -k), 1 - p)
        kuerzer(h, 8.0 * p - 3.0 * max(0, -k))
        g = 1 - (1 - a.versteck) * p
        h.gross("huefte", g, g, g)
        for b in SC:
            x, z = ORT[b]
            y = h.w.knochen[b].um[1]
            h.schieb(b, -x * 0.8 * p, -(y - 4.0) * p, -z * 0.8 * p)
            h.gross(b, max(0.001, 1 - p))

    def still(h):
        tarn(h, 1.0)
        biege(h, 14)
        t = h.t
        blick(h, kf(t, (52, 0.0), (56, 1.7), (70, 1.7), (72, 0.0), (74, 1.7), (92, 1.7), (97, 0.0)))
        spaehen(h, a)
        h.glut = 1.7 + 0.25 * h.welle(0.25)
        h.zeig("tarnung", 1.0)
        beine(h, 0, 0.3)

    def auf(h):
        t = h.t
        k = kf(t, (0, 1.0), (3, 1.10), (8, -0.6, "a"), (12, 0.12), (16, 0.0))
        tarn(h, k)
        h.dreh("huefte", 0, kf(t, (3, -120.0), (11, 0.0, "a")), 0)
        lose(h, 5.0 * bogen_((t - 4) / 11.0), kf(t, (8, 0.0), (16, 1.0)))
        kreisen(h, kf(t, (8, 0.0), (16, 1.0)), 160 * (1 - sanft(t / 16.0)), 3.0 * bogen_((t - 3) / 13.0))
        beine(h, 0, sanft((t - 5) / 8.0))
        blick(h, kf(t, (0, 0.5), (3, 1.0)), kf(t, (3, 0.0), (6, 1.0), (15, 0.0)))
        h.glut = kf(t, (0, 0.6), (7, 2.4, "a"), (16, 1.0))
        d = kf(t, (0, 1.0), (3, 0.86), (5.5, 1.16, "a"), (8, 0.0, "e"))
        g = kf(t, (0, 1.0), (3, 1.08), (8, 1.25, "e"))
        h.s["tarnung"] = np.array([g, max(0.001, d), g])

    def ab(h):
        t = h.t
        k = kf(t, (0, 0.0), (3, -0.2), (13, 1.05), (18, 1.0))
        tarn(h, k)
        biege(h, 14 * max(0, k))
        kreisen(h, 1 - max(0, min(1, k)), 200 * sanft(t / 14.0))
        lose(h, 0.0, 1 - max(0, min(1, k)))
        beine(h, 0, 1 - 0.7 * max(0, min(1, k)))
        blick(h, 1 - sanft((t - 6) / 10.0))
        h.glut = kf(t, (0, 1.0), (18, 0.6))
        c = kf(t, (6, 0.0), (15, 1.08), (18, 1.0))
        h.s["tarnung"] = np.array([0.55 + 0.45 * min(1, c), max(0.001, c), 0.55 + 0.45 * min(1, c)]) if c > 0.001 else np.full(3, 0.001)

    def angriff(h):
        """Sog: Seine Stücke gehen auseinander, dazwischen klafft die Leere und reißt alles heran – dann schlagen sie wieder zusammen."""
        t = h.t
        k = kf(t, (0, 0.0), (6, -0.22), (13, 1.0, "a"), (44, 1.14), (47, -0.24, "e"), (51, 0.08), (56, 0.0))
        p, q = max(0.0, k), max(0.0, -k)
        schweb(h, 2.2 + 1.2 * p)
        h.dreh("huefte", -5 * p, 0, 2 * math.sin(t * 2.7) * p)
        biege(h, -8 * p, 0, 3 * math.sin(t * 1.9) * p)
        h.dreh("kopf", -12 * p, 0, math.sin(t * 1.9 + 1) * 5 * p)
        # jedes Stück dreht sich für sich
        d = kf(t, (6, 0.0), (47, 360.0), (56, 360.0))
        for i, n in enumerate(("taille", "bauch", "brust")):
            h.dreh(n, 0, math.sin(math.radians(d * 2 + i * 70)) * 24 * p, 0)
        lose(h, 11.0 * p, 1.0)
        kuerzer(h, 2.4 * q)
        kreisen(h, 1.0, d * 3, 2.4 * p - 2.0 * q)
        beine(h, 0, 1 + p)
        blick(h, 1.0, p)
        h.glut = 1 + 1.8 * p * (1 + 0.16 * math.sin(t * 1.4))

    def zuend(h):
        u = sanft(h.t / h.dauer) ** 0.8
        z = u ** 1.4
        schweb(h, 2.2 + 1.4 * u)
        h.dreh("huefte", -4 * u, 0, math.sin(h.t * 4.1) * 1.6 * z)
        h.schieb("huefte", math.sin(h.t * 4.7) * 0.3 * z, 0, math.sin(h.t * 5.3) * 0.3 * z)
        lose(h, (6.0 + 2.0 * math.sin(h.t * 1.5)) * u)
        dicke(h, 1 + 0.06 * u, 1 + 0.14 * u, 1 + 0.18 * u, 1 + 0.12 * u, 1 + 0.08 * u)
        for i, n in enumerate(WIRBEL):
            h.dreh(n, 0, math.sin(h.t * 1.7 + i * 2.1) * 10 * z, 0)
        kreisen(h, 1.0, h.t * 26 * u, 1.6 * u)
        beine(h, 0, 1 + u)
        h.dreh("kopf", -12 * u, 0, math.sin(h.t * 2.9) * 5 * z)
        blick(h, 1.0, min(1.0, u * 1.2))
        h.glut = 1 + 1.6 * u

    def sterben(h):
        t = h.t
        k = kf(t, (0, 0.0), (5, 0.0), (16, 1.0, "e"), (30, 1.0))
        b = kf(t, (0, 0.0), (4, 1.0, "a"), (9, 0.0))
        w = nach(t, 16, 3.0, 0.26)
        schweb(h, 2.2 * (1 - k), 1 - k)
        h.schieb("huefte", 0, -2.0 * k, 0)
        lose(h, 5.0 * b, 1 - k)
        # die Stücke fallen übereinander
        h.dreh("huefte", 0, 0, 5 * k)
        for n, (x, y, z, d) in {"taille": (1.6, -1.0, 0.8, 14), "bauch": (-2.6, -1.4, -1.0, -22), "brust": (3.0, -1.6, 0.6, 30), "kopf": (-2.4, -2.0, 1.6, -34)}.items():
            h.schieb(n, x * k, y * k, z * k)
            h.dreh(n, 0, d * k, d * 0.6 * k + w * 4)
        h.dreh("kopf", 24 * k - 16 * b, 0, 0)
        for i, n in enumerate(SC):
            h.schieb(n, 0, -(h.w.knochen[n].um[1] - 1.2) * kf(t, (4 + i, 0.0), (14 + i, 1.0, "e")), 0)
            h.dreh(n, 0, 0, 80 * k * (1 if i % 2 else -1))
        beine(h, 0, 1 - k)
        for n in BEINE:
            s = 1 if n[1] == "l" else -1
            h.dreh("ober_" + n, 0, 0, s * 46 * k)
        blick(h, 1 - k)
        h.glut = kf(t, (0, 1.0), (4, 2.0), (17, 0.6), (27, 0.0))

    def weg(h):
        """Weg: Er zieht sich zu einem Faden zusammen."""
        k = kf(h.t, (0, 0.0), (6, 1.0, "e"))
        schweb(h)
        lose(h, 5.0 * k)
        kreisen(h, 1.0, 200 * k, -5.0 * k)
        beine(h)
        h.gross("huefte", 1 - 0.94 * k, 1 + 0.5 * k, 1 - 0.94 * k)
        h.dreh("huefte", 0, 200 * k, 0)
        blick(h, 1.0, k)
        h.glut = 1 + 2 * k

    def da(h):
        k = kf(h.t, (0, 1.0), (6, -0.10, "a"), (10, 0.0))
        p, q = max(0, k), max(0, -k)
        schweb(h)
        lose(h, 5.0 * p)
        kreisen(h, 1.0, -200 * p, -5.0 * p + 2.0 * bogen_(h.t / 10.0))
        beine(h)
        h.gross("huefte", 1 - 0.94 * p + 0.8 * q, 1 + 0.5 * k, 1 - 0.94 * p + 0.8 * q)
        h.dreh("huefte", 0, -200 * p, 0)
        blick(h, 1.0, p)
        h.glut = 1 + 2 * p

    return [Clip("ruhe", 80, True, ruhe_), Clip("umsehen", 70, False, umsehen_), gleiten("gang", 40, 6, 6, 26.0, 0.5), gleiten("lauf", 24, 14, 16, 34.0, 1.0), Clip("treffer", 11, False, getroffen),
            Clip("tarn", 160, True, still), Clip("auf", 16, False, auf, marken={"da": 6}), Clip("ab", 18, False, ab), Clip("angriff", 56, False, angriff, marken={"treffer": 13, "schluss": 47}),
            Clip("weg", 6, False, weg), Clip("da", 10, False, da), Clip("zuenden", 30, False, zuend), Clip("tod", 30, False, sterben)]


# ================================================================== Der Riese: dasselbe, nur zehnmal so schwer

@clips("riese")
def _():
    ranken = tuple(f"ranke{i}" for i in range(1, 5))
    a = Wer(tief=0.45, bei=lambda h, k: kreis(h, ranken, 2 * k, 3 * k, 0.25), weich=0.7)

    def takt(ph):
        return ph + 0.035 * math.sin(TAU * 4 * ph)

    def stampfen(h):
        """Erdstoß: Er bäumt sich auf, hängt einen Augenblick in der Luft – und fällt mit dem ganzen Gewicht auf die Vorderbeine."""
        t = h.t
        k = kf(t, (0, 0.0), (5, -0.24), (15, 1.0), (17.5, 1.03), (21, -0.8, "e"), (29, -0.5), (44, 0.0))
        w = nach(t, 21, 2.6, 0.14)
        p, q = max(0, k), max(0, -k)
        stand(h, a.tief - 1.1 * p + 2.8 * q - w * 0.7, -30 * p + 15 * q + w * 3, 0, 0, -2.6 * p + 1.0 * q)
        biege(h, -30 * p + 26 * q - w * 6)
        h.dreh("kopf", 14 * p - 26 * q - w * 5, 0, 0)
        kuerzer(h, -1.0 * p + 2.4 * q + 0.8 * w)
        blick(h, kf(t, (0, 0.0), (9, 1.0), (34, 1.0), (43, 0.0)), kf(t, (8, 0.0), (15, 1.0), (28, 1.0), (40, 0.0)))
        h.glut = kf(t, (0, 1.0), (16, 1.7), (21, 2.6), (44, 1.0))
        a.bei(h, 1)
        hoch = kf(t, (2, 0.0), (15, 1.0), (17, 1.0), (21, 0.0, "e"))
        vor = kf(t, (4, 0.0), (15, 1.0), (32, 0.8), (42, 0.0))
        h.fuesse({b: ((0.5 if b == "vl" else -0.5) * hoch, 6.4 * hoch, 1.6 * vor) for b in ("vl", "vr")})

    def wurzeln(h):
        """Wurzelwald: Er stemmt sich in den Boden; rings um ihn brechen Wurzeln hervor."""
        t = h.t
        k = kf(t, (0, 0.0), (6, -0.3), (16, 1.0), (22, 1.15), (40, 1.0), (54, 0.0))
        r = kf(t, (18, 0.0), (23, 1.0, "a"), (40, 0.85), (54, 0.0))
        p, q = max(0, k), max(0, -k)
        z = math.sin(t * 2.2) * p
        stand(h, a.tief + 2.5 * p - 0.3 * q, 7 * p - 5 * q, 0, 1.1 * z)
        kuerzer(h, 3.0 * p - 1.4 * r)
        dicke(h, 1 + 0.05 * p, 1 + 0.09 * p, 1 + 0.10 * p, 1 + 0.06 * p, 1)
        biege(h, 26 * p - 46 * r, 0, 1.6 * math.sin(t * 1.9) * p)
        h.dreh("kopf", 8 * p - 14 * r, 0, 2 * math.sin(t * 1.9 + 1) * p)
        blick(h, kf(t, (0, 0.0), (10, 1.0), (44, 1.0), (53, 0.0)), r)
        h.glut = 1 + 1.6 * kf(t, (4, 0.0), (22, 1.0), (40, 0.8), (54, 0.0)) * (1 + 0.2 * math.sin(t * 1.3))
        a.bei(h, 1)
        h.fuesse({b: ((1.2 if b[1] == "l" else -1.2) * p, -1.2 * p, (1.1 if b[0] == "v" else -1.1) * p) for b in BEINE})

    def samen(h):
        """Samenregen: Er schüttelt sich, dass die Lampensamen fliegen."""
        t = h.t
        k = kf(t, (0, 0.0), (8, 1.0), (36, 1.0), (48, 0.0))
        c = t * 1.25
        stand(h, a.tief + 1.2 * k, -4 * k, 6 * math.sin(c) * k, 6 * math.sin(c + 0.7) * k, 0, 0.9 * math.sin(c) * k)
        schlaengeln(h, c, 0, 26 * k, 20 * k, 0.6, 0.2)
        h.dreh("kopf", -10 * k, 0, 0)
        blick(h, kf(t, (0, 0.0), (8, 1.0), (38, 1.0), (47, 0.0)), 0.8 * k)
        h.glut = 1 + 0.8 * k
        a.bei(h, 1)
        h.fuesse()

    def bruellen(h):
        """Er wird wütend."""
        t = h.t
        k = kf(t, (0, 0.0), (12, -0.8), (20, 1.0, "a"), (48, 1.0), (62, 0.0))
        p, q = max(0, k), max(0, -k)
        z = math.sin(t * 4.3) * p
        stand(h, a.tief + 2.2 * q, 6 * q - 5 * p, 0, z * 0.6, -0.8 * p)
        kuerzer(h, 3.0 * q - 1.8 * p)
        biege(h, 30 * q - 26 * p, 0, z * 1.6)
        h.dreh("kopf", 12 * q - 26 * p, 10 * math.sin(t * 0.34) * p, z * 1.6)
        dicke(h, 1, 1 + 0.05 * p, 1 + 0.10 * p, 1 + 0.10 * p, 1 + 0.03 * p)
        blick(h, kf(t, (6, 0.0), (14, 1.0), (52, 1.0), (61, 0.0)), p)
        h.glut = 1 + 1.8 * p
        a.bei(h, 1 + p)
        h.fuesse()

    def hocken(h, k):
        """Im Boden versunken, bis nur noch die Kuppe mit den Bäumchen herausschaut."""
        p = max(0.0, k)
        stand(h, a.tief + 7.4 * p, 0, 0, 0)
        kuerzer(h, 9.4 * p - 1.6 * max(0, -k))

    def auftauchen(h):
        """Er erhebt sich aus dem Waldboden: Was eben noch ein Hügel war, steht auf."""
        t = h.t
        k = kf(t, (0, 1.0), (14, 0.95), (38, 0.10), (47, -0.35), (54, 0.10), (62, 0.0))
        w = sanft(t / 6.0) * (1 - sanft((t - 38) / 14.0))
        r = math.sin(t * 3.9) * w
        hocken(h, k)
        h.dreh("huefte", r * 0.5, 0, r * 0.8 + 4 * math.sin(t * 0.22) * max(0, k))
        biege(h, 14 * max(0, k) - 20 * bogen_((t - 36) / 20.0), 0, r * 1.2)
        h.dreh("kopf", 6 * max(0, k) - 12 * bogen_((t - 34) / 24.0), 0, r)
        blick(h, kf(t, (0, 0.0), (18, 0.0), (24, 1.0), (50, 1.0), (61, 0.0)), bogen_((t - 34) / 26.0))
        h.glut = kf(t, (0, 0.4), (16, 0.5), (28, 1.4), (46, 2.2), (62, 1.0))
        a.bei(h, 0.5)
        d = kf(t, (0, 1.0), (12, 1.04), (40, 0.0))
        h.s["tarnung"] = np.array([1 + 0.10 * (1 - d), max(0.001, d * (1 + 0.02 * r)), 1 + 0.10 * (1 - d)])
        h.dreh("tarnung", 0, 0, r * 0.8)
        h.fuesse({b: ((1.0 if b[1] == "l" else -1.0) * max(0, k), -5.4 * max(0, k), (1.0 if b[0] == "v" else -1.0) * max(0, k)) for b in BEINE})

    def huegel(h):
        hocken(h, 1.0)
        biege(h, 14)
        h.dreh("kopf", 6, 0, 0)
        blick(h, 0.0)
        h.glut = 0.45 + 0.10 * h.welle(0.125)
        h.s["tarnung"] = np.array([1.0, 1 + 0.012 * h.welle(0.125), 1.0])
        h.schieb("kopf", 0, 0.12 * h.welle(0.125), 0)
        a.bei(h, 0.3)
        h.fuesse({b: ((1.0 if b[1] == "l" else -1.0), -5.4, (1.0 if b[0] == "v" else -1.0)) for b in BEINE})

    def sterben(h):
        """Er sinkt in zwei Rucken zusammen und wird wieder ein Hügel."""
        t = h.t
        b = kf(t, (0, 0.0), (12, 1.0), (22, 0.5), (30, 0.0))
        k = kf(t, (0, 0.0), (18, 0.0), (34, 0.5, "e"), (44, 0.5), (60, 1.0, "e"), (80, 1.0))
        w = nach(t, 34, 2.4, 0.2) * 0.6 + nach(t, 60, 2.2, 0.14)
        g = kf(t, (58, 0.0), (76, 1.0))                                             # zuletzt wächst die Erde über ihn: Er ist wieder ein Hügel
        stand(h, a.tief + 3.6 * k - 0.6 * b + 3.8 * g, (-16 * b + 5 * k + w * 3) * (1 - g), 0, (7 * k + w * 3) * (1 - g), -1.4 * b)
        kuerzer(h, 5.4 * k - 1.4 * b + 0.8 * w + 4.0 * g)
        biege(h, -30 * b + (32 - 18 * g) * k - 5 * w, 0, 16 * k * (1 - g))
        h.dreh("kopf", -18 * b + (20 - 14 * g) * k + w * 6, 0, 10 * k * (1 - g))
        h.s["tarnung"] = np.array([0.7 + 0.3 * g, max(0.001, g), 0.7 + 0.3 * g])
        blick(h, kf(t, (0, 0.0), (6, 1.0), (54, 1.0), (62, 0.0)), kf(t, (4, 0.0), (12, 1.0), (26, 0.6), (36, 0.0)))
        h.glut = kf(t, (0, 1.0), (12, 2.6), (34, 1.4), (60, 0.8), (78, 0.0))
        a.bei(h, 1 - k)
        h.fuesse({n: ((2.2 if n[1] == "l" else -2.2) * k * (1 - g), -4.0 * g, (2.4 if n[0] == "v" else -2.4) * k * (1 - g)) for n in BEINE})

    return [ruhe(a, 120, 0.17, wiege=1.4, blickt=5.0, atem=0.016), umsehen(a, 34, 80),
            gang(a, dauer=30.0, weit=5.2, hoch=2.2, boden=0.70, tief=1.4, wipp=0.5, roll=4.2, welle=6.0, nick=1.6, gier=2.6, lehn=2.0, krumm=4.0, stauch=0.04, takt=takt),
            gang(a, "lauf", 24.0, weit=6.8, hoch=2.8, boden=0.52, folge="trab", tief=1.9, wipp=0.8, roll=4.0, welle=6.0, nick=2.6, gier=3.4, lehn=8, krumm=9, buckel=5, stauch=0.05, maul=0.5), treffer(a, 0.4),
            Clip("tarn", 160, True, huegel), Clip("auf", 62, False, auftauchen, marken={"da": 24}), Clip("angriff", 44, False, stampfen, marken={"treffer": 21}),
            Clip("wurzeln", 54, False, wurzeln, marken={"treffer": 22}), Clip("samen", 48, False, samen, marken={"los": 10, "ende": 34}), Clip("bruellen", 62, False, bruellen, marken={"los": 20}),
            zuenden(a, 0.12), Clip("tod", 80, False, sterben)]


# ------------------------------------------------------------------ Prüfen und Ansehen

def pruefen(arten) -> None:
    from creeper import ARTEN
    for a in arten:
        w = ARTEN[a][0]()
        for c in alle(a).values():
            z = np.linspace(0, c.dauer, 41)
            f = [round(c.haltung(w, t).fehlt, 2) for t in z]
            m = max(f)
            if m > 0.35:
                print(f"{a:10s} {c.name:10s} Fuß fehlt {m} bei {z[f.index(m)]:.1f}")
            if c.schleife:                                                          # geht die Schleife auf?
                p, q = c.fn, Haltung(w, 0, c.dauer, True)
                p(q)
                r = Haltung(w, c.dauer, c.dauer, True)
                p(r)
                for n in w.reihe():
                    d = abs(q.r.get(n, np.eye(3)) - r.r.get(n, np.eye(3))).max() + abs(q.o.get(n, np.zeros(3)) - r.o.get(n, np.zeros(3))).max()
                    if d > 0.02:
                        print(f"{a:10s} {c.name:10s} Schleife springt bei {n}: {d:.3f}")
                        break
    print("geprüft:", *arten)


def _netz(art: str, fein=1.0):
    from creeper import ARTEN
    from gestalt import netz
    w = ARTEN[art][0]()
    return w, netz(w, fein)


def bogen(aus: str, art: str, was) -> None:
    from ansehen import bogen as blatt, portrait, wiese
    w, nz = _netz(art, 0.5 if len(was) and len(was) < 9 else 1.0)
    cl = alle(art)
    if not was:
        was = []
        for c in cl.values():
            n = {"gang": 4, "lauf": 4, "sturm": 3, "angriff": 6, "zuenden": 3, "tod": 4, "auf": 4, "tarn": 1, "ab": 2, "ruhe": 1, "treffer": 1, "umsehen": 1}.get(c.name, 3)
            was += [f"{c.name}@{c.dauer * (i if c.schleife else i + (0.5 if n == 1 else 0)) / max(1, n if c.schleife or n == 1 else n - 1):.1f}" for i in range(n)]
    b, wi = [], wiese()
    for s in was:
        n, t = s.split("@")
        h = cl[n].haltung(w, float(t))
        b.append(portrait(nz, (300, 330), 34, 10, h.pose(), hoehe=30, dist=4.3, boden=wi, glut=h.glut, ss=1))
    blatt(b, 8, aus, was)


def zeige_film(aus: str, arten, namen) -> None:
    from PIL import Image
    from ansehen import film, portrait, wiese
    alle_ = [(*_netz(a), alle(a)) for a in arten]
    wi = wiese()
    sp = min(4, len(arten))
    ze = (len(arten) + sp - 1) // sp
    g = 300

    def lang(c):
        return c.dauer * (1 if not c.schleife or c.dauer >= 60 else 3)

    dauer = int(max(sum(lang(cl.get(n) or cl["ruhe"]) for n in namen) for _, _, cl in alle_))

    def bild(i):
        im = Image.new("RGB", (sp * g, ze * g))
        for j, (w, nz, cl) in enumerate(alle_):
            t = float(i)
            for n in namen:
                c = cl.get(n) or cl["ruhe"]
                if t < lang(c) or n == namen[-1]:
                    break
                t -= lang(c)
            h = c.haltung(w, t)
            im.paste(portrait(nz, (g, g), 34, 10, h.pose(), hoehe=30, dist=4.3, boden=wi, glut=h.glut, ss=1), (j % sp * g, j // sp * g))
        return im
    film(aus, bild, dauer, 20)


if __name__ == "__main__":
    was_ = sys.argv[1]
    if was_ == "pruefen":
        pruefen(sys.argv[2:] or list(CLIPS))
    elif was_ == "bogen":
        bogen(sys.argv[2], sys.argv[3], sys.argv[4:])
    elif was_ == "film":
        rest = sys.argv[3:]
        i_ = rest.index("--") if "--" in rest else len(rest)
        zeige_film(sys.argv[2], rest[:i_] or list(CLIPS), rest[i_ + 1:] or ("ruhe", "gang", "lauf", "angriff", "zuenden"))
