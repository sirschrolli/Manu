"""
Die Zuschauer auf den Rängen der Großen Arena (Java 2.0, Wunder): einfache Figuren aus wenigen Quadern, damit gut dreihundert zugleich jubeln können. Bild und Quader entstehen hier,
bewegt und gezeichnet werden sie im Spiel in einem Rutsch (``client/renderer/games/CrowdRenderer``).

    python3 tools/zuschauer.py                 schreibt textures/entity/crowd/zuschauer.png und crowd/figuren.json
    python3 tools/zuschauer.py --schau AUS.jpg zeigt Figuren in allen Haltungen

Maße in Bildpunkten (16 = ein Block), x nach links der Figur, y nach oben, z nach vorn. Jeder Quader gehört zu einem Gelenk (``TEILE``) und hat eine Farbe: ``haut`` und ``bunt`` sind
fertig bemalt, alles andere ist hell und wird im Spiel gefärbt (haar, rock, hose, schuh, tuch, stroh).
"""
import json
import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
from tools.entitygen.rulers import lords  # noqa: E402

ZIEL = Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar"
F = 2                                                                                             # Bildpunkte je Maß
GROSS = 512
w_ = np.random.default_rng(12)
HAUT = ("fair", "tan", "ruddy", "dark")
bild = np.zeros((GROSS, GROSS, 4), np.float32)
_zeile = [0, 0, 0]


def platz(b, h):
    """Nimmt einen freien Platz im Bild (Regale von oben nach unten)."""
    b, h = int(math.ceil(b)), int(math.ceil(h))
    if _zeile[0] + b > GROSS:
        _zeile[0], _zeile[1], _zeile[2] = 0, _zeile[1] + _zeile[2], 0
    u, v = _zeile[0], _zeile[1]
    _zeile[0] += b
    _zeile[2] = max(_zeile[2], h)
    assert v + h <= GROSS, "das Bild ist voll"
    return u, v


def rgb(x):
    return np.array([int(x[i:i + 2], 16) for i in (1, 3, 5)], np.float32) / 255


def stoff(b, h, hell=0.90, korn=0.045, falten=0.0, saum=0.0):
    """Helles Tuch: etwas Korn, unten dunkler, an den Kanten abgesetzt."""
    a = np.full((h, b), hell, np.float32) + w_.normal(0, korn, (h, b))
    a *= np.linspace(1.05, 0.90, h)[:, None]
    if falten:
        a += falten * np.sin(np.linspace(0, 2 * math.pi * max(1, b / 6), b) + w_.uniform(0, 6))[None, :]
    a[:, 0] *= 0.86
    a[:, -1] *= 0.86
    a[0] *= 1.05
    a[-1] *= 0.84
    if saum:
        a[-3:-1] *= 1 - saum
    a = np.clip(a, 0, 1)
    return np.dstack([a, a, a, np.ones_like(a)])


#: Auffaltung eines Quaders (Breite b, Höhe h, Tiefe t): Seite → (x, y, Breite, Höhe) in Maßen; „vorn“ ist +z, „links“ ist +x
def falten(b, h, t):
    return {"rechts": (0, t, t, h), "vorn": (t, t, b, h), "links": (t + b, t, t, h), "hinten": (2 * t + b, t, b, h), "oben": (t, 0, b, t), "unten": (t + b, 0, b, t)}


def quader(maler, b, h, t):
    """Bemalt einen Quader und gibt (u, v) zurück. ``maler(seite, breite, höhe)`` liefert ein Bild."""
    bb, hh, tt = (int(round(v * F)) for v in (b, h, t))
    u, v = platz(2 * (bb + tt), tt + hh)
    for seite, (x, y, w, k) in falten(bb, hh, tt).items():
        if w > 0 and k > 0:
            bild[v + y:v + y + k, u + x:u + x + w] = maler(seite, w, k)
    return u, v


# =====================================================================================
# Köpfe
# =====================================================================================

def kopf(haut, art, offen):
    r = [rgb(c) for c in lords.SKINS[haut]]
    mitte, hell, dunkel, tief = r[3], r[4], r[2], r[1]

    def maler(seite, b, h):
        a = np.zeros((h, b, 4), np.float32)
        a[..., :3] = mitte + w_.normal(0, 0.012, (h, b, 1))
        a[..., 3] = 1
        a[:, 0, :3] = a[:, 0, :3] * 0.94
        a[:, -1, :3] = a[:, -1, :3] * 0.94
        if seite == "unten":
            a[..., :3] = dunkel
        if seite in ("links", "rechts"):
            x = b // 2 - 1
            a[7:11, x:x + 3, :3] = dunkel
            a[8:10, x + 1:x + 2, :3] = tief
        if seite == "vorn":
            a[6:13, 3:13, :3] = a[6:13, 3:13, :3] * 0.5 + hell * 0.5
            y = 8 if art != "kind" else 9
            weiss, iris = np.array([.95, .94, .90]), rgb({"mann": "#4a3a26", "frau": "#3f5a3a", "alt": "#4b5f74", "kind": "#35506e"}[art])
            for x0, x1 in ((3, 6), (10, 13)):
                a[y:y + 2, x0:x1, :3] = weiss
                px = x1 - 2 if x0 < 8 else x0
                a[y:y + 2, px:px + 2, :3] = iris
                a[y - 1, x0:x1, :3] = tief if art == "frau" else dunkel
                a[y - 2 if art != "kind" else y - 3, x0:x1, :3] = (tief * 0.8 if art != "alt" else np.array([.72, .72, .72]))
            a[y + 1:y + 4, 7:9, :3] = hell
            a[y + 3, 6:10, :3] = dunkel
            lippe = np.array([.62, .26, .24]) if art == "frau" else r[2] * np.array([.95, .72, .68])
            if offen:
                a[12:15, 5:11, :3] = np.array([.24, .07, .07])
                a[12, 5:11, :3] = weiss * 0.93
                a[14, 6:10, :3] = np.array([.66, .28, .28])
            else:
                a[13, 5:11, :3] = lippe
                a[12, 4, :3] = a[12, 11, :3] = dunkel
            if art in ("frau", "kind"):
                for x0 in (2, 12):
                    a[11:13, x0:x0 + 2, :3] = a[11:13, x0:x0 + 2, :3] * 0.6 + np.array([.86, .42, .38]) * 0.4
            if art == "alt":
                a[5, 4:12, :3] = a[5, 4:12, :3] * 0.5 + dunkel * 0.5
                a[11, 2:4, :3] = a[11, 12:14, :3] = dunkel
        return np.clip(a, 0, 1)
    return quader(maler, 8, 8, 8)


def haar(stil):
    """Liegt als etwas größerer Quader um den Kopf; wo kein Haar ist, sieht man hindurch."""
    def maler(seite, b, h):
        a = stoff(b, h, 0.86, 0.06)
        a[..., :3] *= (1 + 0.16 * np.sin(np.arange(b) * 1.9 + w_.uniform(0, 6)))[None, :, None]
        y = np.arange(h)[:, None] * np.ones((1, b))
        x = np.ones((h, 1)) * np.arange(b)[None, :]
        zack = (np.arange(b) * 7 % 5 % 3)[None, :]
        weg = np.zeros((h, b), bool)
        if seite == "vorn":
            stirn = {"kurz": 4, "lang": 5, "locken": 5, "scheitel": 4, "glatze": 0, "zopf": 4}[stil]
            weg = y > stirn + zack * (0.5 if stil in ("kurz", "lang") else 1)
            if stil in ("lang", "zopf"):
                weg &= (x > 1) & (x < b - 2)
            if stil == "scheitel":
                weg = y > 2 + np.abs(x - 5) * 0.55
        elif seite in ("links", "rechts"):
            vorn = (b - 1 - x) if seite == "rechts" else x
            lang = {"kurz": 9, "lang": 17, "locken": 12, "scheitel": 11, "glatze": 9, "zopf": 12}[stil]
            weg = (y > lang - (vorn < 6) * (5 if stil != "lang" else 1) + zack * 0.5) | (stil == "glatze") & (y < 5)
        elif seite == "hinten":
            weg = (y > {"kurz": 11, "lang": 17, "locken": 14, "scheitel": 12, "glatze": 11, "zopf": 14}[stil] + zack) | (stil == "glatze") & (y < 5)
        elif seite == "oben":
            weg = np.full((h, b), stil == "glatze")
        elif seite == "unten":
            weg = np.ones((h, b), bool)
        a[..., 3] = ~weg
        return np.clip(a, 0, 1)
    return quader(maler, 8.5, 8.5, 8.5)


def bart(stil):
    def maler(seite, b, h):
        a = stoff(b, h, 0.84, 0.07)
        y = np.arange(h)[:, None] * np.ones((1, b))
        x = np.ones((h, 1)) * np.arange(b)[None, :]
        weg = np.zeros((h, b), bool)
        if seite == "vorn":
            m = np.abs(x - (b - 1) / 2)
            weg = (y > {"voll": 9, "schnauz": 3, "spitz": 9}[stil] - m * {"voll": 0.35, "schnauz": 0.1, "spitz": 1.3}[stil])
            weg |= (y >= 3) & (y <= 5) & (m < 3.2) if stil != "schnauz" else (m > 4.5)
            weg |= (y < 2) & (m < 6) if stil == "voll" else (y < 1)
        elif seite in ("hinten", "oben"):
            weg[:] = True
        elif stil != "voll":
            weg[:] = True
        a[..., 3] = ~weg
        return a
    return quader(maler, 8.5, 5.5, 2)


def haube(seite, b, h):
    """Kapuze oder Kopftuch: vorn ein ovales Loch fürs Gesicht."""
    a = stoff(b, h, 0.90, 0.04, 0.03)
    if seite == "vorn":
        y, x = np.mgrid[0:h, 0:b]
        a[..., 3] = ((x - (b - 1) / 2) / 7.0) ** 2 + ((y - h * 0.60) / 8.3) ** 2 > 1
        rand = np.abs(((x - (b - 1) / 2) / 7.0) ** 2 + ((y - h * 0.60) / 8.3) ** 2 - 1.14) < 0.16
        a[rand, :3] *= 0.80
    return a


def stroh(seite, b, h):
    a = stoff(b, h, 0.88, 0.05)
    y, x = np.mgrid[0:h, 0:b]
    a[..., :3] *= (0.92 + 0.10 * ((x + y) % 3 == 0) - 0.08 * ((x - y) % 4 == 0))[..., None]
    return np.clip(a, 0, 1)


# =====================================================================================
# Kleider
# =====================================================================================

def rumpf(art):
    def maler(seite, b, h):
        a = stoff(b, h, 0.91, 0.035, 0.03 if seite in ("vorn", "hinten") else 0)
        if seite in ("vorn", "hinten"):
            m = b // 2
            if art == "schnuerung" and seite == "vorn":
                a[2:16, m - 2:m + 2, :3] = 0.99
                for y in range(3, 15, 3):
                    a[y, m - 2:m + 2, :3] = 0.45
                a[2:16, [m - 3, m + 2], :3] *= 0.7
            if art == "knoepfe" and seite == "vorn":
                a[1:-4, m, :3] *= 0.72
                for y in range(3, h - 5, 4):
                    a[y, m - 1:m + 1, :3] = 0.32
            if art == "streifen":
                a[:, 2::5, :3] *= 0.66
            if art == "weste" and seite == "vorn":
                for y in range(0, h - 5):
                    k = max(1, 5 - y // 3)
                    a[y, m - k:m + k, :3] = 1.0
                    a[y, [m - k - 1, m + k], :3] *= 0.62
            if art == "schuerze" and seite == "vorn":
                a[5:, 3:-3, :3] = 1.0
                a[5:, [3, -4], :3] = 0.78
                a[5, 3:-3, :3] = 0.78
            if art == "kragen":
                for y in range(0, 5):
                    a[y, 1 + y // 2:b - 1 - y // 2, :3] = 1.0
                a[5, 3:-3, :3] *= 0.66
            a[h - 6:h - 4, :, :3] = np.array([.42, .33, .26])                                    # Gürtel
            if seite == "vorn":
                a[h - 7:h - 3, m - 2:m + 1, :3] = np.array([.88, .76, .46])
        else:
            a[h - 6:h - 4, :, :3] = np.array([.42, .33, .26]) if seite in ("links", "rechts") else a[h - 6:h - 4, :, :3]
        return np.clip(a, 0, 1)
    return quader(maler, 8, 12, 4.4)


def tuch(falte=0.03, saum=0.0, hell=0.90):
    return lambda seite, b, h: stoff(b, h, hell, 0.04, falte if seite not in ("oben", "unten") else 0, saum if seite not in ("oben", "unten") else 0)


def hand(haut):
    r = rgb(lords.SKINS[haut][3])

    def maler(seite, b, h):
        a = np.ones((h, b, 4), np.float32)
        a[..., :3] = r * (0.97 + w_.normal(0, 0.02, (h, b, 1)))
        a[-1, :, :3] *= 0.86
        return np.clip(a, 0, 1)
    return quader(maler, 3.4, 2.4, 3.4)


def bauen():
    q = {"kopf": {h: {a: [kopf(h, a, False), kopf(h, a, True)] for a in ("mann", "frau", "alt", "kind")} for h in HAUT}}
    q["haar"] = {s: haar(s) for s in ("kurz", "lang", "locken", "scheitel", "glatze", "zopf")}
    q["bart"] = {s: bart(s) for s in ("voll", "schnauz", "spitz")}
    q["haube"] = quader(haube, 9.2, 9.4, 9.2)
    q["krempe"] = quader(stroh, 13.5, 1, 13.5)
    q["hut"] = quader(stroh, 8.8, 3.4, 8.8)
    q["kappe"] = quader(tuch(0.02, 0.25), 9.2, 3.2, 9.2)
    q["rumpf"] = {a: rumpf(a) for a in ("schlicht", "schnuerung", "knoepfe", "streifen", "weste", "schuerze", "kragen")}
    q["schoss"] = quader(tuch(0.05, 0.14), 8.8, 6, 5)
    q["kleid_o"] = quader(tuch(0.05), 8.8, 7, 5.4)
    q["kleid_u"] = quader(tuch(0.06, 0.22), 9.0, 6.6, 5.2)
    q["arm"] = quader(tuch(0.03), 3.9, 6.6, 3.9)
    q["puff"] = quader(tuch(0.07), 4.8, 4.6, 4.8)
    q["unterarm"] = quader(tuch(0.02, 0.2), 3.5, 5.8, 3.5)
    q["hand"] = {h: hand(h) for h in HAUT}
    q["schenkel"] = quader(tuch(0.02), 3.9, 6.8, 4.0)
    q["wade"] = quader(tuch(0.02), 3.7, 6.0, 3.7)
    q["schuh"] = quader(tuch(0.0, 0.3, 0.80), 4.0, 2.0, 6.0)
    q["wimpel"] = quader(lambda s, b, h: stoff(b, h, 0.93, 0.03, 0.05), 9, 5.5, 0.0)
    q["stab"] = quader(tuch(0.0), 0.8, 14, 0.8)
    return q


#: Gelenke, dazu welcher Quader wo sitzt: Name → (Gelenk, x, y, z, Breite, Höhe, Tiefe, Farbe)
TEILE = {
    "kopf": ("kopf", -4, 0, -4, 8, 8, 8, "haut"), "haar": ("kopf", -4.25, -0.2, -4.25, 8.5, 8.5, 8.5, "haar"), "bart": ("kopf", -4.25, -1.6, 2.4, 8.5, 5.5, 2, "haar"),
    "haube": ("kopf", -4.6, -0.8, -4.6, 9.2, 9.4, 9.2, "tuch"), "krempe": ("kopf", -6.75, 6.2, -6.75, 13.5, 1, 13.5, "stroh"), "hut": ("kopf", -4.4, 6.8, -4.4, 8.8, 3.4, 8.8, "stroh"),
    "kappe": ("kopf", -4.6, 6.0, -4.6, 9.2, 3.2, 9.2, "tuch"), "rumpf": ("rumpf", -4, 0, -2.2, 8, 12, 4.4, "rock"), "schoss": ("schoss", -4.4, -5.0, -2.5, 8.8, 6, 5, "rock"),
    "kleid_o": ("schoss", -4.4, -6.2, -2.7, 8.8, 7, 5.4, "rock"), "kleid_u": ("wade_r", -2.45, -6.3, -2.6, 9.0, 6.6, 5.2, "rock"),
    "arm": ("arm", -1.95, -5.6, -1.95, 3.9, 6.6, 3.9, "rock"), "puff": ("arm", -2.4, -3.4, -2.4, 4.8, 4.6, 4.8, "rock"), "unterarm": ("unterarm", -1.75, -5.4, -1.75, 3.5, 5.8, 3.5, "aermel"),
    "hand": ("unterarm", -1.7, -7.6, -1.7, 3.4, 2.4, 3.4, "haut"), "schenkel": ("schenkel", -1.95, -6.4, -2.0, 3.9, 6.8, 4.0, "hose"), "wade": ("wade", -1.85, -5.2, -1.85, 3.7, 6.0, 3.7, "hose"),
    "schuh": ("wade", -2.0, -6.6, -2.2, 4.0, 2.0, 6.0, "schuh"), "wimpel": ("unterarm", 0.4, -19.5, 0.0, 9, 5.5, 0.0, "fahne"), "stab": ("unterarm", -0.4, -20, -0.4, 0.8, 14, 0.8, "stab"),
}


def schreiben(q):
    p = ZIEL / "textures/entity/crowd"
    p.mkdir(parents=True, exist_ok=True)
    Image.fromarray((np.clip(bild, 0, 1) * 255).astype(np.uint8)).save(p / "zuschauer.png", optimize=True)
    d = ZIEL / "crowd"
    d.mkdir(parents=True, exist_ok=True)
    (d / "figuren.json").write_text(json.dumps({"bild": GROSS, "fein": F, "platz": q, "teile": {k: list(v) for k, v in TEILE.items()}}, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print("zuschauer.png", (p / "zuschauer.png").stat().st_size // 1000, "kB, belegt bis Zeile", _zeile[1] + _zeile[2])


# =====================================================================================
# Vorschau (dieselbe Rechnung wie im Spiel)
# =====================================================================================

def drehx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def drehy(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def drehz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def gelenke(sitzt, arme, neigt=0.06, blick=(0.0, 0.0)):
    """``arme``: je Seite (heben, spreizen, beugen) im Bogenmaß; positiv heben = nach vorn oben."""
    g = {}
    t = 1.52 * sitzt
    hy, hz = 12 + (2.4 - 12) * sitzt, -0.5 + 1.5 * sitzt
    h = np.array([0, hy, hz])
    r = drehx(neigt)
    g["rumpf"] = (r, h)
    g["kopf"] = (r @ drehy(blick[0]) @ drehx(blick[1] - neigt), h + r @ np.array([0, 12, 0]))
    l = drehx(-t * 0.96)
    g["schoss"] = (l, h)
    for s, n in ((-1, "r"), (1, "l")):
        a, w, b = arme[0 if s < 0 else 1]
        ra = r @ drehz(s * w) @ drehx(-a)
        o = h + r @ np.array([s * 5.7, 10.6, 0])
        g["arm_" + n] = (ra, o)
        g["unterarm_" + n] = (ra @ drehx(-b), o + ra @ np.array([0, -5.3, 0]))
        b1 = drehz(s * 0.05 * sitzt) @ drehx(-t)
        o = h + np.array([s * 2.05, 0.4, 0])
        g["schenkel_" + n] = (b1, o)
        g["wade_" + n] = (b1 @ drehx(t * 0.97), o + b1 @ np.array([0, -6.0, 0]))
    return g


FARBE = {"haar": [lords.HAIRS[k][3] for k in ("brown", "black", "blond", "chestnut", "grey", "red")],
         "rock": ["#9c3b34", "#3f5d8c", "#5d7a45", "#b08a3e", "#7a5234", "#d8cfb8", "#6b4a78", "#47808a", "#c06a3c", "#8d8d92"],
         "hose": ["#5b4632", "#3d3a3c", "#6e6a5a", "#4a5568", "#7c5b3b"], "schuh": ["#4a3222", "#2e2420", "#6b4a2e"], "stroh": ["#e0c070"], "stab": ["#8a6a44"]}


def figur(q, nr):
    r = np.random.default_rng(nr)
    wahl = lambda l: l[int(r.integers(len(l)))]
    art = wahl(["mann", "mann", "frau", "frau", "alt", "kind"])
    haut = wahl(HAUT)
    teile = [("kopf", q["kopf"][haut][art])]
    kopfputz = wahl(["nichts", "nichts", "haube", "stroh", "kappe"])
    stil = {"frau": wahl(["lang", "zopf", "locken"]), "alt": wahl(["glatze", "kurz"]), "kind": wahl(["kurz", "scheitel"])}.get(art, wahl(["kurz", "scheitel", "locken"]))
    if kopfputz != "haube":
        teile.append(("haar", q["haar"][stil]))
    if art in ("mann", "alt") and r.random() < 0.6:
        teile.append(("bart", q["bart"][wahl(["voll", "schnauz", "spitz"])]))
    if kopfputz == "haube":
        teile.append(("haube", q["haube"]))
    if kopfputz == "stroh":
        teile += [("krempe", q["krempe"]), ("hut", q["hut"])]
    if kopfputz == "kappe":
        teile.append(("kappe", q["kappe"]))
    teile.append(("rumpf", q["rumpf"][wahl(list(q["rumpf"]))]))
    kleid = art == "frau" and r.random() < 0.8
    teile += [("kleid_o", q["kleid_o"]), ("kleid_u", q["kleid_u"])] if kleid else [("schoss", q["schoss"])]
    teile += [("arm", q["arm"]), ("unterarm", q["unterarm"]), ("hand", q["hand"][haut]), ("schenkel", q["schenkel"]), ("wade", q["wade"]), ("schuh", q["schuh"])]
    if kleid:
        teile.append(("puff", q["puff"]))
    if r.random() < 0.2:
        teile += [("stab", q["stab"]), ("wimpel", q["wimpel"])]
    f = {k: rgb(wahl(v)) for k, v in FARBE.items()}
    f["tuch"] = rgb(wahl(FARBE["rock"]))
    f["fahne"] = rgb(wahl(["#a12722", "#35399d", "#e8e4d8"]))
    f["aermel"] = f["rock"] if r.random() < 0.6 else rgb("#ddd6c4")
    return teile, f, 0.72 if art == "kind" else 1.0


def zeigen(q, aus):
    w, h = 1680, 900
    farb = np.zeros((h, w, 3), np.float32) + np.linspace(0.62, 0.40, h)[:, None, None]
    tiefe = np.full((h, w), 1e9, np.float32)
    posen = [("sitzt", 1, ((0.6, 0.05, 0.9), (0.6, 0.05, 0.9)), 0), ("klatscht", 1, ((1.15, -0.28, 0.9), (1.15, -0.28, 0.9)), 0), ("staunt", 0.75, ((2.5, 0.25, 2.0), (2.5, 0.25, 2.0)), 1),
             ("jubelt", 0, ((2.9, 0.22, 0.2), (2.8, 0.28, 0.3)), 1), ("winkt", 0.1, ((2.85, 0.35, 0.3), (0.3, 0.1, 0.5)), 1), ("buht", 0.35, ((2.2, 0.15, 1.5), (0.5, 0.1, 0.8)), 1)]
    kam = drehx(0.16) @ drehy(-0.42)
    zoom = 5.0
    for i in range(36):
        spalte, reihe = i % 12, i // 12
        name, sitzt, arme, offen = posen[i % 6]
        teile, farben, gross = figur(q, 100 + i)
        g = gelenke(sitzt, arme, 0.05, (0.15 * math.sin(i), -0.05))
        mitte = np.array([80 + spalte * 138, 250 + reihe * 290])
        for n, uv in teile:
            gelenk, x, y, z, b, hh, t, farbe = TEILE[n]
            if n == "kopf":
                uv = uv[offen]
            for seite_ in (("_r", "_l") if gelenk in ("arm", "unterarm", "schenkel", "wade") else ("",)):
                if n in ("wimpel", "stab") and seite_ == "_l":
                    continue
                r, o = g[gelenk + seite_]
                f = farben.get(farbe, np.ones(3))
                malen(farb, tiefe, r, o, (x, y, z), (b, hh, t), uv, f, kam, mitte, zoom * gross)
    Image.fromarray((np.clip(farb, 0, 1) * 255).astype(np.uint8)).save(aus, quality=90)


def malen(farb, tiefe, r, o, ecke, mass, uv, farbe, kam, mitte, zoom):
    bb, hh, tt = (int(round(v * F)) for v in mass)
    for seite, (fx, fy, fw, fh) in falten(bb, hh, tt).items():
        if fw == 0 or fh == 0:
            continue
        x0, y0, z0 = ecke
        x1, y1, z1 = x0 + mass[0], y0 + mass[1], z0 + mass[2]
        p, du, dv, n = {"vorn": ((x0, y1, z1), (1, 0, 0), (0, -1, 0), (0, 0, 1)), "hinten": ((x1, y1, z0), (-1, 0, 0), (0, -1, 0), (0, 0, -1)), "links": ((x1, y1, z1), (0, 0, -1), (0, -1, 0), (1, 0, 0)),
                        "rechts": ((x0, y1, z0), (0, 0, 1), (0, -1, 0), (-1, 0, 0)), "oben": ((x0, y1, z0), (1, 0, 0), (0, 0, 1), (0, 1, 0)), "unten": ((x0, y0, z1), (1, 0, 0), (0, 0, -1), (0, -1, 0))}[seite]
        m = kam @ r
        nn = m @ np.array(n, float)
        if nn[2] <= 0.02 and mass[2] > 0:
            continue
        licht = 0.62 + 0.38 * max(0.0, float((r @ np.array(n, float)) @ np.array([0.25, 0.85, 0.46])))
        k = 1.0 / F
        stuetz = 3
        uu, vv = np.meshgrid((np.arange(fw * stuetz) + 0.5) / stuetz, (np.arange(fh * stuetz) + 0.5) / stuetz)
        pkt = (kam @ (r @ np.array(p, float) + o))[:, None, None] + (m @ np.array(du, float))[:, None, None] * uu * k + (m @ np.array(dv, float))[:, None, None] * vv * k
        sx = np.round(mitte[0] + pkt[0] * zoom).astype(int)
        sy = np.round(mitte[1] - pkt[1] * zoom).astype(int)
        texel = bild[uv[1] + fy + vv.astype(int), uv[0] + fx + uu.astype(int)]
        gut = (texel[..., 3] > 0.5) & (sx >= 0) & (sx < farb.shape[1] - 1) & (sy >= 0) & (sy < farb.shape[0] - 1)
        for ax in (0, 1):
            for ay in (0, 1):
                xs, ys, zs = sx[gut] + ax, sy[gut] + ay, -pkt[2][gut]
                vorn = zs < tiefe[ys, xs] + 1e-3
                tiefe[ys[vorn], xs[vorn]] = zs[vorn]
                farb[ys[vorn], xs[vorn]] = (texel[gut][:, :3] * farbe * licht)[vorn]


if __name__ == "__main__":
    platz_ = bauen()
    if "--schau" in sys.argv:
        zeigen(platz_, sys.argv[sys.argv.index("--schau") + 1])
        Image.fromarray((np.clip(bild, 0, 1) * 255).astype(np.uint8)).save("/tmp/vs/zuschauer_bild.png")
    else:
        schreiben(platz_)
