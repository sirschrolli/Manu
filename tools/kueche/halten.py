"""
halten.py – wie man jede Speise trägt, isst, in den Rahmen hängt und auf den Boden wirft: rechnet für jedes Modell die „display“-Angaben aus seiner
Form (Maße, Boden, Griff) und der Haltung des Arms aus und zeigt sie ohne Minecraft von außen und aus den eigenen Augen.

    halten.py AUS.png [NAME…]          Vorschau (ohne Namen: für jede Art zu halten ein Beispiel)

Haltungen (client/kitchen/ServePose): Teller, Schüssel, Brett, Pfanne trägt man auf der flachen Hand vor sich her (Arm {SERVIEREN}° nach vorn), Krug, Kelch und
Flasche hält man vor der Brust ({KRUG}°), alles andere wie jeden Gegenstand am hängenden Arm (18°).
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent))
from schau import HELL, NORMAL, _ecken  # noqa: E402

SERVIEREN, KRUG, HAENGEND = 74.0, 52.0, 18.0
#: Drehung des Arms zur Körpermitte (Grad)
EINWAERTS = {SERVIEREN: 14.0, KRUG: 22.0, HAENGEND: 0.0}
ARM = {"teller": SERVIEREN, "schuessel": SERVIEREN, "brett": SERVIEREN, "pfanne": SERVIEREN, "laib": SERVIEREN, "krug": KRUG, "flasche": KRUG, "glas": KRUG, "spiess": HAENGEND, "frucht": HAENGEND,
       "lolli": HAENGEND}


def rx(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[1, 0, 0], [0, c, -s], [0, s, c]])


def ry(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, 0, s], [0, 1, 0], [-s, 0, c]])


def rz(a):
    c, s = math.cos(a), math.sin(a)
    return np.array([[c, -s, 0], [s, c, 0], [0, 0, 1]])


def xyz(w):
    """Drehung wie in den Modellen von Minecraft (rotationXYZ)."""
    a, b, c = (math.radians(v) for v in w)
    return rx(a) @ ry(b) @ rz(c)


def winkel(m) -> list[float]:
    """Die drei Winkel zu einer Drehmatrix (rotationXYZ)."""
    b = math.asin(max(-1.0, min(1.0, m[0, 2])))
    if abs(m[0, 2]) < 0.9999:
        a, c = math.atan2(-m[1, 2], m[2, 2]), math.atan2(-m[0, 1], m[0, 0])
    else:
        a, c = math.atan2(m[2, 1], m[1, 1]), 0.0
    return [round(math.degrees(v), 2) for v in (a, b, c)]


#: vom Arm zum Gegenstand (ItemInHandLayer): X −90°, Y 180°, dann (1, 2, −10) Pixel
HAND = rx(math.radians(-90)) @ ry(math.radians(180))
HAND_T = np.array([1.0, 2.0, -10.0])


def _arm(arm: float, ein: float):
    """Drehung des rechten Arms im Modell (y nach unten): erst nach vorn, dann zur Mitte."""
    return ry(math.radians(-ein)) @ rx(math.radians(-arm))


#: in Weltrichtung: Modellraum der Figur hat y nach unten und x gespiegelt
WELT = np.diag([-1.0, -1.0, 1.0])


def masse(m) -> tuple[np.ndarray, np.ndarray]:
    a = np.array([e["from"] for e in m.elemente], float)
    b = np.array([e["to"] for e in m.elemente], float)
    return a.min(0), b.max(0)


def _anzeige(drehung, wohin, fest, s) -> dict:
    """display-Angabe: Drehung (Matrix), und der Punkt {@code fest} des Modells kommt nach {@code wohin} (Pixel im Raum des Gegenstands)."""
    t = np.asarray(wohin, float) - drehung @ ((np.asarray(fest, float) - 8.0) * s)
    return {"rotation": winkel(drehung), "translation": [round(float(v), 3) for v in np.clip(t, -80, 80)], "scale": [round(s, 4)] * 3}


def in_der_hand(halt: str, lo, hi):
    """(Drehung, wohin, Punkt des Modells, Maßstab) für die rechte Hand von außen."""
    arm = ARM[halt]
    a = _arm(arm, 0.0)
    # im Raum des Gegenstands aufrecht in der Welt, das Gesicht des Gerichts nach vorn (von der Figur weg)
    aufrecht = np.linalg.inv(WELT @ a @ HAND)
    mitte = (lo + hi) / 2
    groesse = hi - lo
    boden = np.array([8.0, 0.0, 8.0])
    if halt in ("teller", "schuessel", "brett", "laib"):
        s = {"teller": 0.54, "schuessel": 0.52, "brett": 0.52, "laib": 0.5}[halt]
        # das Gericht ruht auf der offenen Hand, die Mitte etwas über den Fingerspitzen
        return aufrecht @ ry(math.pi), np.array([0.0, 0.35, -1.6]), boden, s
    if halt == "pfanne":
        # am Stiel gefasst: er zeigt im Modell nach rechts (+x) und kommt zur Hand hin
        s = 0.56
        return aufrecht @ ry(math.radians(-90)), np.array([0.0, 0.5, 0.6]), np.array([hi[0] - 1.6, max(lo[1], 0) + 2.2, 8.0]), s
    if halt in ("krug", "flasche", "glas"):
        s = {"krug": 0.62, "flasche": 0.6, "glas": 0.56}[halt]
        # die Faust um die Mitte des Gefäßes, der Henkel (rechts im Bild) zur Hand
        dreh = ry(math.radians(180 if halt != "krug" else -70))
        fass = np.array([8.0, min(hi[1] * (0.42 if halt == "flasche" else 0.4), 4.6), 8.0])
        return aufrecht @ dreh, np.array([0.0, 1.9 if halt == "krug" else 1.3, -1.0]), fass, s
    if halt == "spiess":
        # der Griff liegt im Modell vorn links, die Spitze hinten rechts: in der Faust schräg nach oben und vorn
        s = 0.62
        r = _richtung(np.array([1.0, 0.0, -1.0]), np.array([0.0, 0.70, -0.71]))
        return np.linalg.inv(WELT @ a @ HAND) @ r, np.array([0.0, 0.6, 0.2]), np.array([3.0, 1.7, 13.0]), s
    if halt == "lolli":
        s = 0.6
        return aufrecht @ rx(math.radians(-30)), np.array([0.0, 0.6, 0.2]), np.array([7.8, 1.2, 8.0]), s
    s = min(0.62, 6.6 / max(float(groesse.max()), 1.0))
    return aufrecht @ ry(math.radians(200)), np.array([0.0, 1.1, -0.6]), mitte, s


def _richtung(von, nach):
    """Eine Drehung, die {@code von} auf {@code nach} bringt (die Oberseite des Modells bleibt möglichst zum Betrachter hin)."""
    f = von / np.linalg.norm(von)
    t = nach / np.linalg.norm(nach)
    oben = np.array([0.0, 1.0, 0.0])
    r1 = np.cross(oben, f)
    A = np.stack([f, oben, np.cross(f, oben)], axis=1)
    seite = np.array([1.0, 0.0, 0.0])
    q = np.cross(seite, t)
    q /= np.linalg.norm(q)
    B = np.stack([t, -q if (-q)[2] > 0 else q, np.zeros(3)], axis=1)
    B[:, 2] = np.cross(B[:, 0], B[:, 1])
    return B @ np.linalg.inv(A)


#: aus den eigenen Augen: rechts unten, erst um (0,56 −0,52 −0,72) Blöcke verschoben
AUGE = np.array([0.56, -0.52, -0.72]) * 16


def aus_den_augen(halt: str, lo, hi):
    """(Drehung, wohin – Pixel im Blickraum: x rechts, y oben, z zum Betrachter –, Punkt des Modells, Maßstab)."""
    mitte = (lo + hi) / 2
    boden = np.array([8.0, 0.0, 8.0])
    if halt in ("teller", "schuessel", "brett", "laib"):
        s = {"teller": 0.62, "schuessel": 0.6, "brett": 0.58, "laib": 0.55}[halt]
        return rx(math.radians(14)) @ ry(math.radians(-14)), np.array([7.6, -7.4, -14.5]), boden, s
    if halt == "pfanne":
        return rx(math.radians(14)) @ ry(math.radians(-52)), np.array([9.4, -7.0, -10.5]), np.array([hi[0] - 1.6, max(lo[1], 0) + 1.2, 8.0]), 0.58
    if halt in ("krug", "flasche", "glas"):
        s = {"krug": 0.66, "flasche": 0.66, "glas": 0.58}[halt]
        return rx(math.radians(10)) @ ry(math.radians({"krug": -34, "flasche": -14, "glas": -14}[halt])), np.array([8.4, {"krug": -8.6, "flasche": -8.8, "glas": -8.2}[halt], -13.8]), boden, s
    if halt == "spiess":
        r = rx(math.radians(8)) @ _richtung(np.array([1.0, 0.0, -1.0]), np.array([-0.42, 0.88, -0.24]))
        return r, np.array([10.0, -8.8, -12.5]), np.array([3.0, 1.7, 13.0]), 0.62
    if halt == "lolli":
        return rx(math.radians(10)) @ rz(math.radians(10)), np.array([9.4, -9.0, -12.8]), np.array([7.8, 0.6, 8.0]), 0.62
    s = min(0.66, 7.0 / max(float((hi - lo).max()), 1.0))
    return rx(math.radians(16)) @ ry(math.radians(-24)), np.array([8.0, -5.8, -13.2]), mitte, s


def display(halt: str, m) -> dict:
    """Alle „display“-Angaben für ein Modell."""
    lo, hi = masse(m)
    mitte = (lo + hi) / 2
    gr = float((hi - lo).max())
    liegt = halt in ("teller", "schuessel", "brett", "pfanne", "laib")
    r, w, p, s = in_der_hand(halt, lo, hi)
    aus = {"thirdperson_righthand": _anzeige(r, w, p, s)}
    r, w, p, s = aus_den_augen(halt, lo, hi)
    aus["firstperson_righthand"] = _anzeige(r, w - AUGE, p, s)
    boden = np.array([mitte[0], 0.0, mitte[2]])
    aus["ground"] = _anzeige(np.eye(3), (0.0, -5.0, 0.0), boden, min(0.55, 8.0 / gr))
    # im Rahmen sieht man auf das Gericht hinab; Krüge und Flaschen stehen aufrecht
    if liegt or halt == "frucht" and hi[1] - lo[1] < 0.55 * max(hi[0] - lo[0], hi[2] - lo[2]) or halt == "spiess":
        aus["fixed"] = _anzeige(rx(math.radians(-72)) @ ry(math.pi), (0.0, 0.0, -1.0), mitte, min(1.0, 14.5 / gr))
    else:
        aus["fixed"] = _anzeige(rx(math.radians(-8)) @ ry(math.pi), (0.0, 0.0, -1.0), mitte, min(1.0, 13.5 / gr))
    aus["on_shelf"] = _anzeige(ry(math.pi), (0.0, 0.0, 0.0), mitte, min(1.15, 17.0 / gr))
    aus["gui"] = _anzeige(rx(math.radians(30)) @ ry(math.radians(20)), (0.0, 0.0, 0.0), mitte, min(1.0, 14.0 / gr))
    return aus


# ================================================================== Vorschau

class Kamera:
    """Lochkamera mit Tiefenpuffer; Einheit Block."""

    def __init__(self, w: int, h: int, feld: float, auge, ziel, grund=(118, 158, 206)):
        self.w, self.h = w, h
        f = (h / 2) / math.tan(math.radians(feld) / 2)
        X, Y = np.meshgrid(np.arange(w) + 0.5 - w / 2, np.arange(h) + 0.5 - h / 2)
        self.f = f
        self.strahl = np.stack([X / f, -Y / f, -np.ones_like(X)], -1)
        self.auge = np.asarray(auge, float)
        v = np.asarray(ziel, float) - self.auge
        v /= np.linalg.norm(v)
        r = np.cross(v, (0, 1, 0))
        r /= np.linalg.norm(r)
        self.basis = np.stack([r, np.cross(r, v), -v])
        self.bild = np.zeros((h, w, 3), np.float32)
        self.bild[:] = grund
        self.tiefe = np.full((h, w), 1e9, np.float32)
        self.klar = []

    def flaeche(self, o, du, dv, uv, tex, hell, klar=False):
        """o, du, dv in der Welt; uv in 0–16; tex: RGBA-Feld oder Farbe."""
        o_ = self.basis @ (np.asarray(o, float) - self.auge)
        a, b = self.basis @ np.asarray(du, float), self.basis @ np.asarray(dv, float)
        ecken = np.array([o_, o_ + a, o_ + b, o_ + a + b])
        if (ecken[:, 2] > -0.05).any():
            return
        n = np.cross(a, b)
        px = np.stack([ecken[:, 0] / -ecken[:, 2] * self.f + self.w / 2, -ecken[:, 1] / -ecken[:, 2] * self.f + self.h / 2], -1)
        x0, y0 = np.maximum(np.floor(px.min(0)).astype(int), 0)
        x1, y1 = np.minimum(np.ceil(px.max(0)).astype(int) + 1, (self.w, self.h))
        if x1 <= x0 or y1 <= y0:
            return
        st = self.strahl[y0:y1, x0:x1]
        nenner = st @ n
        nenner = np.where(np.abs(nenner) < 1e-9, 1e-9, nenner)
        t = (o_ @ n) / nenner
        p = st * t[..., None] - o_
        s = (p @ a) / max(a @ a, 1e-12)
        r = (p @ b) / max(b @ b, 1e-12)
        ok = (t > 0) & (s >= 0) & (s < 1) & (r >= 0) & (r < 1)
        if not ok.any():
            return
        if isinstance(tex, tuple):
            c = np.zeros(s.shape + (4,), np.float32)
            c[:] = tex + (255,)
        else:
            th, tw = tex.shape[:2]
            u = np.clip(((uv[0] + (uv[2] - uv[0]) * s) * tw / 16).astype(int), 0, tw - 1)
            v = np.clip(((uv[1] + (uv[3] - uv[1]) * r) * th / 16).astype(int), 0, th - 1)
            c = tex[v, u]
            if not klar and (c[..., 3][ok] < 250).any():
                self.klar.append((float(np.mean(ecken[:, 2])), (o, du, dv, uv, tex, hell)))
                return
        z = self.tiefe[y0:y1, x0:x1]
        ok &= t < z - 1e-5
        al = c[..., 3:4] / 255.0
        ziel = self.bild[y0:y1, x0:x1]
        ziel[ok] = (ziel * (1 - al) + c[..., :3] * hell * al)[ok]
        if not klar:
            z[ok] = t[ok]

    def modell(self, m, drehung, versatz):
        """Das Modell (Pixel, Mitte 8, 8, 8 = Ursprung), Punkt p -> drehung @ (p - 8) / 16 + versatz (Blöcke)."""
        tex = np.asarray(m.textur.convert("RGBA")).astype(np.float32)
        spiegel = np.linalg.det(drehung) < 0
        for e in m.elemente:
            for seite, f in e["faces"].items():
                o, du, dv = (np.array(v, float) for v in _ecken(e["from"], e["to"], seite))
                n = drehung @ np.array(NORMAL[seite], float)
                o_ = drehung @ ((o - 8.0) / 16) + versatz
                if n @ (self.auge - o_) <= 0:
                    continue
                n /= np.linalg.norm(n)
                # Minecraft beleuchtet Gegenstände von zwei Seiten oben
                hell = min(1.0, 0.4 + 0.6 * max(0, n @ np.array([0.16, 0.81, -0.56])) + 0.6 * max(0, n @ np.array([-0.16, 0.81, 0.56])))
                self.flaeche(o_, drehung @ du / 16, drehung @ dv / 16, f["uv"], tex, hell)

    def fertig(self) -> Image.Image:
        for _, a in sorted(self.klar, key=lambda q: q[0]):
            self.flaeche(*a, klar=True)
        return Image.fromarray(np.clip(self.bild, 0, 255).astype(np.uint8))


HAUT, HEMD, HOSE, HAAR = (198, 150, 118), (58, 120, 142), (62, 62, 120), (72, 46, 30)


def _kasten(k: Kamera, a, b, farbe, r, t):
    for seite in NORMAL:
        o, du, dv = (np.array(v, float) for v in _ecken(a, b, seite))
        n = r @ np.array(NORMAL[seite], float)
        o_ = (r @ o + t) / 16
        welt = lambda v: WELT @ v + np.array([0, 1.501, 0])
        n_ = WELT @ n
        if n_ @ (k.auge - welt(o_)) <= 0:
            continue
        hell = min(1.0, 0.4 + 0.6 * max(0, n_ @ np.array([0.16, 0.81, -0.56])) + 0.6 * max(0, n_ @ np.array([-0.16, 0.81, 0.56])))
        k.flaeche(welt(o_), WELT @ (r @ du) / 16, WELT @ (r @ dv) / 16, (0, 0, 16, 16), farbe, hell)


def figur(k: Kamera, m, halt: str, d: dict, arm_plus: float = 0.0):
    eins = np.eye(3)
    arm = ARM[halt]
    _kasten(k, (-4, -8, -4), (4, 0, 4), HAUT, eins, np.zeros(3))
    _kasten(k, (-4.3, -8.3, -4.3), (4.3, -4.5, 4.3), HAAR, eins, np.zeros(3))
    _kasten(k, (-4, 0, -2), (4, 12, 2), HEMD, eins, np.zeros(3))
    _kasten(k, (-2, 0, -2), (2, 12, 2), HOSE, eins, np.array([-1.9, 12, 0]))
    _kasten(k, (-2, 0, -2), (2, 12, 2), HOSE, eins, np.array([1.9, 12, 0]))
    _kasten(k, (-1, -2, -2), (3, 10, 2), HAUT, eins, np.array([5, 2, 0]))
    r = _arm(arm + arm_plus, EINWAERTS[arm])
    t = np.array([-5.0, 2.0, 0.0])
    _kasten(k, (-3, -2, -2), (1, 10, 2), HAUT, r, t)
    _kasten(k, (-3.2, -2.2, -2.2), (1.2, 3, 2.2), HEMD, r, t)
    # der Gegenstand in der Hand
    q = d["thirdperson_righthand"]
    rr = r @ HAND @ xyz(q["rotation"]) * q["scale"][0]
    tt = t + r @ (HAND @ (HAND_T + np.array(q["translation"], float)))
    k.modell(m, WELT @ rr, WELT @ (tt / 16) + np.array([0, 1.501, 0]))


def aussen(m, halt, d, seite=-28.0, w=230, h=250, hoch=1.5, arm_plus=0.0) -> Image.Image:
    a = math.radians(seite)
    # die Figur blickt nach −z
    auge = np.array([math.sin(a) * -3.4, hoch, -math.cos(a) * 3.4])
    k = Kamera(w, h, 40, auge, (0, 1.0, -0.1), (126, 164, 208))
    figur(k, m, halt, d, arm_plus)
    return k.fertig()


def innen(m, halt, d, w=444, h=250, links=False) -> Image.Image:
    k = Kamera(w, h, 70, (0, 0, 0), (0, 0, -1), (126, 164, 208))
    k.bild[h // 2:] = (112, 146, 82)
    q = d["firstperson_righthand"]
    i = -1 if links else 1
    dreh = [q["rotation"][0], q["rotation"][1] * i, q["rotation"][2] * i]
    v = np.array([0.56 * i, -0.52, -0.72]) + np.array([q["translation"][0] * i, q["translation"][1], q["translation"][2]]) / 16
    k.modell(m, xyz(dreh) * q["scale"][0], v)
    return k.fertig()


BEISPIELE = ("fish_meuniere", "roast_goose", "goulash", "tarte_flambee", "fried_potatoes", "strong_beer", "spiced_wine", "ale", "sauerkraut", "knights_skewer", "stick_bread", "candy_apple", "apple",
             "carrot", "cooked_beef", "bread", "farmhouse_bread", "flour", "wheat", "honey_bottle")

if __name__ == "__main__":
    import tafel
    import voxel
    t = tafel.laden()
    aus, *namen = sys.argv[1:]
    namen = namen or list(BEISPIELE)
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 13)
    kacheln = []
    for n in namen:
        e = t[n]
        m = voxel.modell(e.bau())
        d = display(e.halt, m)
        b = [aussen(m, e.halt, d), aussen(m, e.halt, d, 78), innen(m, e.halt, d)]
        z = Image.new("RGB", (sum(x.width for x in b) + 8, b[0].height), (30, 30, 30))
        x0 = 0
        for x in b:
            z.paste(x, (x0, 0))
            x0 += x.width + 2
        ImageDraw.Draw(z).text((6, 4), f"{n} ({e.halt})", font=font, fill=(255, 255, 255), stroke_width=2, stroke_fill=(0, 0, 0))
        kacheln.append(z)
    sp = 2
    w, h = kacheln[0].size
    bild = Image.new("RGB", (sp * (w + 6), ((len(kacheln) + sp - 1) // sp) * (h + 6)), (20, 20, 20))
    for i, z in enumerate(kacheln):
        bild.paste(z, ((i % sp) * (w + 6), (i // sp) * (h + 6)))
    bild.save(aus)
    print(bild.size)
