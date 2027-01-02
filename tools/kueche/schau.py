"""schau.py: zeigt fertige 3D-Modelle (JSON + Textur) mit Tiefenpuffer, schräg von oben wie auf einem Tisch, mit den Seitenhelligkeiten von Minecraft."""
from __future__ import annotations

import json
import math
from pathlib import Path

import numpy as np
from PIL import Image

HELL = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "west": 0.6, "east": 0.6}


def _ecken(a, b, seite):
    (x1, y1, z1), (x2, y2, z2) = a, b
    # Ursprung (u=0, v=0), Richtung u, Richtung v
    return {"north": ((x2, y2, z1), (x1 - x2, 0, 0), (0, y1 - y2, 0)), "south": ((x1, y2, z2), (x2 - x1, 0, 0), (0, y1 - y2, 0)),
            "west": ((x1, y2, z1), (0, 0, z2 - z1), (0, y1 - y2, 0)), "east": ((x2, y2, z2), (0, 0, z1 - z2), (0, y1 - y2, 0)),
            "up": ((x1, y2, z1), (x2 - x1, 0, 0), (0, 0, z2 - z1)), "down": ((x1, y1, z2), (x2 - x1, 0, 0), (0, 0, z1 - z2))}[seite]


NORMAL = {"north": (0, 0, -1), "south": (0, 0, 1), "west": (-1, 0, 0), "east": (1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def zeige(elemente, tex: Image.Image, groesse=(460, 400), drehung: float = 28.0, neigung: float = 32.0, mass: float = 22.0, mitte=(8.0, 3.6, 8.0), grund=(96, 78, 60), bild=None, tiefe=None) -> Image.Image:
    W, H = groesse
    a, b = math.radians(neigung), math.radians(drehung)
    vor = np.array([-math.sin(b) * math.cos(a), -math.sin(a), -math.cos(b) * math.cos(a)])
    re = np.array([math.cos(b), 0, -math.sin(b)])
    ho = np.cross(re, vor)
    t = np.asarray(tex.convert("RGBA")).astype(np.float32)
    th, tw = t.shape[:2]
    if bild is None:
        bild = np.zeros((H, W, 3), np.float32)
        bild[:] = grund
        tiefe = np.full((H, W), 1e9, np.float32)
    m = np.asarray(mitte)
    flaechen = []
    for e in elemente:
        dreh = e.get("rotation")
        if dreh and "axis" not in dreh:
            from gruppen import matrix
            r, um = matrix(dreh.get("x", 0.0), dreh.get("y", 0.0), dreh.get("z", 0.0)), np.array(dreh["origin"], float)
        for seite, f in e["faces"].items():
            n = np.array(NORMAL[seite], float)
            hell = HELL[seite]
            o, du, dv = (np.array(v, float) for v in _ecken(e["from"], e["to"], seite))
            if dreh and "axis" not in dreh:
                # frei gedrehter Quader: Minecraft nimmt die Helligkeit der Seite, der er am nächsten kommt
                n, o, du, dv = r @ n, r @ (o - um) + um, r @ du, r @ dv
                hell = HELL[max(NORMAL, key=lambda s: float(n @ np.array(NORMAL[s], float)))]
            if n @ vor >= 0:
                continue
            flaechen.append((o, du, dv, f["uv"], 1.0 if e.get("light_emission") else hell))
    durch = []
    for runde in (0, 1):
        for o, du, dv, uv, hell in (flaechen if runde == 0 else sorted(durch, key=lambda q: -((q[0] + q[1] / 2 + q[2] / 2 - m) @ vor))):
            p0 = np.array([(o - m) @ re, -((o - m) @ ho)]) * mass + (W / 2, H / 2)
            pu = np.array([du @ re, -(du @ ho)]) * mass
            pv = np.array([dv @ re, -(dv @ ho)]) * mass
            det = pu[0] * pv[1] - pu[1] * pv[0]
            if abs(det) < 1e-6:
                continue
            ecken = np.array([p0, p0 + pu, p0 + pv, p0 + pu + pv])
            x0, y0 = np.floor(ecken.min(0)).astype(int)
            x1, y1 = np.ceil(ecken.max(0)).astype(int) + 1
            x0, y0, x1, y1 = max(x0, 0), max(y0, 0), min(x1, W), min(y1, H)
            if x1 <= x0 or y1 <= y0:
                continue
            X, Y = np.meshgrid(np.arange(x0, x1) + 0.5 - p0[0], np.arange(y0, y1) + 0.5 - p0[1])
            s = (X * pv[1] - Y * pv[0]) / det
            r = (Y * pu[0] - X * pu[1]) / det
            ok = (s >= 0) & (s < 1) & (r >= 0) & (r < 1)
            if not ok.any():
                continue
            d = (o - m) @ vor + s * (du @ vor) + r * (dv @ vor)
            u = np.clip(((uv[0] + (uv[2] - uv[0]) * s) * tw / 16).astype(int), 0, tw - 1)
            v = np.clip(((uv[1] + (uv[3] - uv[1]) * r) * th / 16).astype(int), 0, th - 1)
            c = t[v, u]
            if runde == 0 and (c[..., 3][ok] < 250).any():
                durch.append((o, du, dv, uv, hell))
                continue
            z = tiefe[y0:y1, x0:x1]
            ok &= d < z - 1e-4
            al = (c[..., 3:4] / 255.0)
            ziel = bild[y0:y1, x0:x1]
            ziel[ok] = (ziel * (1 - al) + c[..., :3] * hell * al)[ok]
            if runde == 0:
                z[ok] = d[ok]
    return Image.fromarray(np.clip(bild, 0, 255).astype(np.uint8))


def datei(json_pfad: Path, png_pfad: Path, **k) -> Image.Image:
    return zeige(json.loads(json_pfad.read_text())["elements"], Image.open(png_pfad), **k)
