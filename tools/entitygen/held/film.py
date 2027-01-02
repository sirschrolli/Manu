"""
Vorschau ohne Spiel, aus dem Ordner tools:

    python3 -m entitygen.held.film bogen AUS.jpg CLIP[:WAFFE][,CLIP…] [YAW] [BILDER]     je Bewegung eine Zeile
    python3 -m entitygen.held.film film AUS.mp4 [SZENE …]                              kleine Szenen mit Mischen und Leuchtspur
"""
from __future__ import annotations

import math
import subprocess
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

from ..stage import Stage, euler, world
from . import body, clips
from .moves import RATE, qslerp
from .rig import matrix, quat

ALLE = {c.name: c for c in clips.clips()}
POSEN: dict = {}
ICH, HAUT = body.mesh(), body.texture()


def art(name: str) -> str:
    """Welche Waffe zu einer Bewegung gehört (der Teil vor dem Unterstrich)."""
    k = name.split("_")[0]
    return k if k in body.WAFFEN else "faust"


def bei(name: str, t: float) -> dict:
    if name not in POSEN:
        out = []
        for p in ALLE[name].poses():
            p.pop("_world", None)
            out.append({b: (quat(r), np.zeros(3) if o is None else np.asarray(o, dtype=float)) for b, (r, o) in p.items()})
        POSEN[name] = out
    f, n = t * RATE, len(POSEN[name])
    if ALLE[name].loop:
        f %= n
        i, j = int(f), (int(f) + 1) % n
    else:
        f = min(max(f, 0.0), n - 1.0)
        i = min(int(f), n - 1)
        j = min(i + 1, n - 1)
    return misch(POSEN[name][i], POSEN[name][j], f - int(f))


def misch(a: dict, b: dict, k: float) -> dict:
    return {n: (qslerp(a[n][0], b[n][0], k), a[n][1] * (1 - k) + b[n][1] * k) for n in a}


def zeichne(st: Stage, pose: dict, waffe: str, at=(0.0, 0.0), yaw: float = 0.0):
    p = {b: (matrix(q), o) for b, (q, o) in pose.items()}
    m, foot = euler(0, yaw, 0), np.array([0.0, 24.0, 0.0])

    def ort(pts):
        return (np.asarray(pts) - foot) @ m.T + foot + np.array([at[0], 0.0, at[1]])
    tf = world(ICH.model, p)
    turn, pos = tf["weapon_r"]
    schatten = [st.place(ICH, p, at, yaw)[0]]

    def malen():
        st.draw(ICH, HAUT, None, p, at, yaw)
        return body.waffe(st, waffe, turn, pos, ort)
    tip = float(getattr(body.SPITZE, waffe))
    klinge = (ort(np.array([pos + turn @ np.array([0, tip * 0.45, 0])]))[0], ort(np.array([pos + turn @ np.array([0, tip, 0])]))[0])
    return schatten, malen, klinge


def bogen(aus: str, namen: list, yaw: float = 28.0, n: int = 9, w: int = 210, h: int = 230) -> None:
    font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", 13)
    im = Image.new("RGB", (n * w, len(namen) * h))
    for y, name in enumerate(namen):
        name, _, waffe = name.partition(":")
        c = ALLE[name]
        for x in range(n):
            t = c.t * x / (n if c.loop else n - 1)
            st = Stage(w, h, ss=2)
            st.camera(yaw=yaw, pitch=8, dist=5.4, target=(0, 9, 0), fov=30)
            s, malen, _ = zeichne(st, bei(name, t), waffe or art(name))
            st.floor(size=8.0, shadows=np.concatenate(s))
            malen()
            p = st.image()
            d = ImageDraw.Draw(p)
            hit = [round(v, 1) for v in c.marks.get("hit", [])]
            d.text((4, 3), f"{name} {t:.1f}" + (f" Treffer {hit}" if x == 0 and hit else ""), font=font, fill=(255, 230, 170))
            im.paste(p, (x * w, y * h))
    im.save(aus, quality=88)
    print(im.size)


def main() -> None:
    if sys.argv[1] == "bogen":
        namen = [n for n in sys.argv[3].split(",") if n]
        bogen(sys.argv[2], namen, float(sys.argv[4]) if len(sys.argv) > 4 else 28.0, int(sys.argv[5]) if len(sys.argv) > 5 else 9)


if __name__ == "__main__":
    main()
