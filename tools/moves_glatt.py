"""
Räumt in fertigen Bewegungsdateien (*.moves, gelesen von RulerMotion) das Umklappen auf: War ein Ellbogen oder Knie stärker als ein rechter Winkel gebeugt, stand das
untere Glied dort um 180 Grad um sich selbst gedreht (rulers/rig.limb bis 31.12.), und zwischen zwei Bildern drehte sich alles, was daran hängt, einmal herum.
Die Haltung bleibt dieselbe, nur die halbe Drehung des Glieds verschwindet.

    python3 tools/moves_glatt.py DATEI.moves […]
"""
from __future__ import annotations

import struct
import sys
from pathlib import Path

import numpy as np

MAGIC = 0x4B524C32
GLIEDER = ("forearm_r", "forearm_l", "shin_r", "shin_l")


class Leser:
    def __init__(self, b: bytes):
        self.b, self.i = b, 0

    def r(self, f: str):
        v = struct.unpack_from(">" + f, self.b, self.i)
        self.i += struct.calcsize(">" + f)
        return v

    def utf(self) -> str:
        n, = self.r("H")
        self.i += n
        return self.b[self.i - n:self.i].decode("utf-8")


def mal(a: np.ndarray, b: np.ndarray) -> np.ndarray:
    """a · b für Quaternionen (x, y, z, w), zeilenweise."""
    ax, ay, az, aw = a.T
    bx, by, bz, bw = b.T
    return np.stack([aw * bx + ax * bw + ay * bz - az * by, aw * by - ax * bz + ay * bw + az * bx, aw * bz + ax * by - ay * bx + az * bw, aw * bw - ax * bx - ay * by - az * bz], axis=1)


def glatt(b: bytes) -> tuple[bytes, int]:
    d = Leser(b)
    assert d.r("i")[0] == MAGIC
    d.utf()
    knochen = []
    for _ in range(d.r("B")[0]):
        n = d.utf()
        eltern, = d.r("b")
        ort = d.r("fff")
        knochen.append((n, eltern, ort, d.r("b")[0]))
    bewegt = max(k[3] for k in knochen) + 1
    for _ in range(2):
        for _ in range(d.r("B")[0]):
            d.utf()
    for _ in range(d.r("B")[0]):
        d.r("B6fB")
    for _ in range(d.r("B")[0]):
        d.r("BB")
        for _ in range(d.r("B")[0]):
            d.utf()
            d.r("7f")
        d.r("8f")
    zahl, = d.r("H")
    out, geheilt = bytearray(b[:d.i]), 0
    nr = {k[0]: i for i, k in enumerate(knochen)}
    for _ in range(zahl):
        a = d.i
        d.utf()
        d.r("f")
        d.r("b")
        d.r("f")
        bilder, = d.r("H")
        for _ in range(d.r("B")[0]):
            d.utf()
            d.r("ff")
        out += b[a:d.i]
        spuren = []
        for _k in knochen:
            n = 1 if d.r("b")[0] == 0 else bilder
            spuren.append(np.array(d.r(f"{4 * n}h"), float).reshape(n, 4) / 32767)
        vorher = [s.copy() for s in spuren]
        for g in GLIEDER:
            i = nr.get(g)
            if i is None or len(spuren[i]) < 2:
                continue
            q = spuren[i]
            um = np.zeros(bilder, bool)
            for f in range(1, bilder):
                gleich = abs(float(q[f] @ q[f - 1]))
                gedreht = abs(float(mal(q[f:f + 1], np.array([[0.0, 1.0, 0.0, 0.0]]))[0] @ q[f - 1]))
                um[f] = um[f - 1] ^ (gleich < 0.45 and gedreht > 0.75)
            if um.sum() > bilder / 2:
                um = ~um
            if not um.any():
                continue
            kinder = [j for j, k in enumerate(knochen) if k[1] == i]
            if any(abs(knochen[j][2][0]) + abs(knochen[j][2][2]) > 1e-3 or knochen[j][3] >= 0 for j in kinder):
                continue                                                          # (hängt etwas neben der Achse, bleibt es, wie es ist)
            halb = np.array([[0.0, 1.0, 0.0, 0.0]])
            spuren[i] = np.where(um[:, None], mal(q, np.repeat(halb, bilder, 0)), q)
            for j in kinder:
                k = np.repeat(spuren[j], bilder, 0) if len(spuren[j]) == 1 else spuren[j]
                spuren[j] = np.where(um[:, None], mal(np.repeat(halb * [1, -1, 1, 1], bilder, 0), k), k)
            geheilt += int(np.abs(np.diff(um.astype(int))).sum())
        for alt, s in zip(vorher, spuren):
            if s is not alt:
                for f in range(1, len(s)):
                    if s[f] @ s[f - 1] < 0:
                        s[f] = -s[f]
            still = len(s) == 1 or bool(np.all(np.abs(s - s[0]) < 2e-4))
            out += struct.pack(">b", 0 if still else 1)
            werte = np.clip(np.rint((s[:1] if still else s) * 32767), -32767, 32767).astype(int).reshape(-1)
            out += struct.pack(f">{len(werte)}h", *werte)
        a = d.i
        for _ in range(bewegt):
            d.r(f"{3 * (1 if d.r('b')[0] == 0 else bilder)}h")
        out += b[a:d.i]
    assert d.i == len(b)
    return bytes(out), geheilt


if __name__ == "__main__":
    for name in sys.argv[1:]:
        p = Path(name)
        neu, n = glatt(p.read_bytes())
        if n:
            p.write_bytes(neu)
        print(p.name, "geheilt:", n)
