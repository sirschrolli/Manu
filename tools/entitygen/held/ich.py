"""
Vorschau der eigenen Sicht ohne Spiel, aus dem Ordner tools:

    python3 -m entitygen.held.ich AUS.jpg CLIP[:WAFFE][,CLIP…] [roh] [SCHRITT]     je Bewegung eine Zeile, ein Bild je Tick

Dieselbe Rechnung wie in client/moves/FirstPersonMoves (Auge, Arme) und HeroPose.tame (die Waffe bleibt im Bild); ``roh`` zeigt sie ohne das Letzte.
"""
from __future__ import annotations

import math
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

from ..stage import Stage, world
from . import body
from .film import ALLE, ICH, art, bei, misch
from .rig import matrix

AUGE = np.array([0.8, -0.8, 7.0])
SCHULTER = np.array([9.5, 17.0, 6.5])
#: von hier kommt die zweite Hand an der Waffe (steiler von unten, damit die Mitte frei bleibt)
ZWEITE = np.array([1.5, 21.0, 5.0])
#: so weit (Grad) darf die Spitze von der Bildmitte weg
UNTEN, SEITE, OBEN = 9.0, 43.0, 80.0
#: Ticks, die ein Hieb schon hinter sich hat, wenn er beginnt (siehe export.SOFORT)
SOFORT = 2.1


def weich(x: float, ab: float, bis: float) -> float:
    """Bis ``ab`` unverändert, danach immer langsamer auf ``bis`` zu."""
    return x if x <= ab else ab + (bis - ab) * (1.0 - math.exp(-(x - ab) / (bis - ab)))


def dreh(a: np.ndarray, b: np.ndarray) -> np.ndarray:
    """Die kürzeste Drehung von ``a`` nach ``b`` (Einheitsvektoren)."""
    v, c = np.cross(a, b), float(a @ b)
    k = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]])
    return np.eye(3) + k + k @ k / max(1e-6, 1.0 + c)


def zahm(palm: np.ndarray, turn: np.ndarray, links: np.ndarray | None, lang: float = 14.0, nah: float = 12.0, boden: float = -0.10, rand: float = 0.74,
         seite: float = SEITE, oben: float = OBEN):
    """
    Hält Hand und Klinge im Bild: die Hand nicht zu nah (``nah``), nicht unter dem ``rand`` und nicht höher als ``boden`` (Gefälle vom Auge; lange Stangen
    und Werkzeuge bleiben unten, sonst verdecken Arme und Schaft das Ziel); die Spitze (``lang`` vor der Hand) bleibt in einem Oval um die Bildmitte.
    """
    v = palm - AUGE
    tief = -v[2]
    tief = tief if tief >= nah else nah - weich(nah - tief, 0.0, 3.0)
    runter = v[1] / tief
    runter = weich(runter, rand - 0.14, rand)
    runter = -weich(-runter, -boden - 0.16, -boden)
    seit = abs(v[0]) / tief
    seit = math.copysign(weich(seit, 0.76, 0.95), v[0])
    neu = AUGE + np.array([seit * tief, runter * tief, -tief])
    u = turn @ np.array([0.0, -1.0, 0.0])
    q = neu - AUGE
    d = q + u * lang
    d /= np.linalg.norm(d)
    # Abstand der Spitze von der Bildmitte (Winkel) und in welche Richtung; unten ist wenig Platz, zur Seite mehr, oben viel
    aus = math.hypot(d[0], d[1])
    winkel = math.degrees(math.atan2(aus, -d[2]))
    if aus > 1e-4:
        c = -d[1] / aus
        most = seite + ((oben - seite) * c if c > 0 else (seite - UNTEN) * c)
        ziel = math.radians(weich(winkel, most * 0.7, most))
        d = np.array([d[0] / aus * math.sin(ziel), d[1] / aus * math.sin(ziel), -math.cos(ziel)])
    laengs = float(d @ q)
    rest = laengs * laengs - float(q @ q) + lang * lang
    w = d * (laengs + math.sqrt(max(0.0, rest))) - q
    w /= np.linalg.norm(w)
    r = dreh(u, w)
    if links is not None:
        # die zweite Hand liegt genau am Schaft (so weit reicht der Arm von außen nicht immer)
        rel = links - palm
        a = u * float(rel @ u)
        ab = rel - a
        links = neu + r @ (a + ab * min(1.0, max(0.0, (np.linalg.norm(ab) - 4.0) / 3.0)))
    return neu, r @ turn, links


def masse(waffe: str) -> dict:
    """Wie nah und wie hoch die Hand kommen darf."""
    if waffe in ("stange", "stab"):
        return dict(nah=12.0, boden=0.62, rand=1.05)
    if waffe in ("gross", "hammer"):
        return dict(nah=13.0, boden=0.34)
    return dict(nah=14.0, boden=0.30, seite=36.0, oben=42.0) if waffe == "werkzeug" else {}


def kiste(st: Stage, lo, hi, farbe, turn, at) -> None:
    body.WAFFEN["_"] = [(lo, hi, farbe)]
    body.waffe(st, "_", turn, at, lambda p: np.asarray(p))


def arm(st: Stage, palm: np.ndarray, turn: np.ndarray, rechts: bool, faust: bool, zwei: bool = False) -> None:
    along = palm - (ZWEITE if zwei else SCHULTER * np.array([-1.0 if rechts else 1.0, 1.0, 1.0]))
    along = along / np.linalg.norm(along)
    up = np.array([0.0, -1.0, 0.0]) if faust else turn @ np.array([0.0, -1.0, 0.0])
    up = up - along * (up @ along)
    clear = min(1.0, max(0.0, (np.linalg.norm(up) - 0.25) / 0.35))
    plain = np.array([0.0, -1.0, 0.0])
    plain = plain - along * (plain @ along)
    plain /= np.linalg.norm(plain)
    if clear < 1.0:
        up = up * clear / max(0.01, np.linalg.norm(up)) + plain * (1 - clear)
    back = -up / np.linalg.norm(up)
    m = np.stack([np.cross(along, back), along, back], axis=1)
    kiste(st, (-2, -11, -2), (2, -4.5, 2), (150, 60, 60), m, palm)
    kiste(st, (-2, -4.5, -2), (2, 1, 2), (214, 160, 124), m, palm)


def lage(name: str, ruhe: str, t: float) -> dict:
    """Die Haltung ``t`` Ticks nach dem Klick: aus der Ruhe in den Hieb, nach dem letzten Treffer gleich zurück."""
    c = ALLE[name]
    hit = c.marks.get("hit")
    ruht = bei(ruhe, t)
    if c.loop or not hit:
        return bei(name, t)
    at = max(0.0, hit[0] - SOFORT) + t
    da = bei(name, at)
    if t < 1.8:
        k = 1.0 - t / 1.8
        da = misch(da, ruht, k * k * (3 - 2 * k))
    ende = hit[-1] + 2.4
    if at > ende:
        k = max(0.0, 1.0 - (at - ende) / 5.0)
        da = misch(ruht, bei(name, ende), k * k * (3 - 2 * k))
    return da


def bogen(aus: str, namen: list, roh: bool = False, schritt: float = 1.0, w: int = 256, h: int = 144, n: int = 14) -> None:
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 11)
    im = Image.new("RGB", (n * w, len(namen) * h))
    for y, name in enumerate(namen):
        name, _, waffe = name.partition(":")
        waffe = waffe or art(name)
        ruhe = f"{'zauber' if name.startswith('zauber') else waffe}_ich"
        for x in range(n):
            t = x * schritt
            p = {b: (matrix(q), o) for b, (q, o) in lage(name, ruhe, t).items()}
            tf = world(ICH.model, p)
            turn, palm = tf["weapon_r"]
            links = tf["weapon_l"][1]
            zwei = waffe in ("gross", "hammer", "stange", "stab")
            st = Stage(w, h, ss=2)
            st.camera(yaw=180, pitch=0, dist=1.0, target=(AUGE[0], AUGE[1], AUGE[2] - 16.0), fov=70)
            st.floor(size=60.0)
            if not roh:
                lang = -float(getattr(body.SPITZE, waffe, -14.0))
                palm, turn, l2 = zahm(np.asarray(palm, float), np.asarray(turn, float), np.asarray(links, float) if zwei else None, lang, **masse(waffe))
                links = l2 if zwei else links
            arm(st, palm, turn, True, waffe == "faust")
            if zwei or waffe == "faust":
                if waffe == "faust" and not roh:
                    links = zahm(np.asarray(links, float), np.eye(3), None)[0]
                arm(st, links, turn, False, waffe == "faust", zwei)
            body.waffe(st, waffe if waffe in body.WAFFEN else "stab", turn, palm, lambda q: np.asarray(q))
            b = st.image()
            d = ImageDraw.Draw(b)
            d.line([(w / 2 - 4, h / 2), (w / 2 + 4, h / 2)], fill=(255, 255, 255))
            d.line([(w / 2, h / 2 - 4), (w / 2, h / 2 + 4)], fill=(255, 255, 255))
            d.text((3, 2), f"{name} {t:.1f}", font=font, fill=(255, 230, 170))
            im.paste(b, (x * w, y * h))
    im.save(aus, quality=88)
    print(im.size)


if __name__ == "__main__":
    bogen(sys.argv[1], [a for a in sys.argv[2].split(",") if a], "roh" in sys.argv[3:], float(sys.argv[-1]) if sys.argv[-1].replace(".", "").isdigit() else 1.0)
