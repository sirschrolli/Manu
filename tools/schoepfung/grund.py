"""Bausteine für die Bühnen: ein Gitter um die Mitte (0, 0, 0 ist der mittlere Block des Bodens), darin Ringe, Säulen, Bögen, Kuppeln, Strahlen."""
from __future__ import annotations

import gzip
import math
import struct
from pathlib import Path

import numpy as np
from scipy.ndimage import gaussian_filter

from .bloecke import NAMEN, NUMMER, zustand

WEIT = 136
UNTEN, OBEN = -48, 112
ZIEL = Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingdomsatwar/creator"


class Buehne:
    def __init__(self, name: str, saat: int = 5):
        self.name = name
        self.v = np.zeros((2 * WEIT, OBEN - UNTEN, 2 * WEIT), np.uint16)
        a = np.arange(-WEIT, WEIT)
        self.x, self.z = np.meshgrid(a, a, indexing="ij")
        self.r = np.hypot(self.x, self.z)
        self.grad = np.degrees(np.arctan2(self.z, self.x)) % 360.0                                # 0 Osten, 90 Süden, 180 Westen, 270 Norden
        self.wuerfel = np.random.default_rng(saat)
        self.zufall = self.wuerfel.random(self.x.shape)

    # ------------------------------------------------------------------ Flächen
    def flach(self, maske: np.ndarray, y, was: str, y1=None):
        """Eine Lage (oder von ``y`` bis ``y1`` einschließlich) überall dort, wo die Maske (Draufsicht) wahr ist."""
        for h in range(int(y), int(y if y1 is None else y1) + 1):
            if UNTEN <= h < OBEN:
                self.v[:, h - UNTEN, :][maske] = NUMMER[was]

    def misch(self, maske: np.ndarray, y, stoffe: list[tuple[str, float]], y1=None):
        """Wie ``flach``, aber gemischt (Anteile)."""
        for h in range(int(y), int(y if y1 is None else y1) + 1):
            if not UNTEN <= h < OBEN:
                continue
            w = self.wuerfel.random(maske.shape)
            unter = 0.0
            lage = self.v[:, h - UNTEN, :]
            for was, teil in stoffe:
                lage[maske & (w >= unter) & (w < unter + teil)] = NUMMER[was]
                unter += teil

    # ------------------------------------------------------------------ Körper
    def block(self, x: int, y: int, z: int, was: str, nur_luft: bool = False):
        i, j, k = int(x) + WEIT, int(y) - UNTEN, int(z) + WEIT
        if 0 <= i < self.v.shape[0] and 0 <= j < self.v.shape[1] and 0 <= k < self.v.shape[2] and (not nur_luft or not self.v[i, j, k]):
            self.v[i, j, k] = NUMMER[was]

    def fenster(self, lo, hi):
        """Ein Ausschnitt des Gitters mit den Weltmaßen seiner Blöcke: (Ausschnitt, x, y, z)."""
        a = [max(0, int(math.floor(lo[0])) + WEIT), max(0, int(math.floor(lo[1])) - UNTEN), max(0, int(math.floor(lo[2])) + WEIT)]
        b = [min(self.v.shape[0], int(math.ceil(hi[0])) + WEIT + 1), min(self.v.shape[1], int(math.ceil(hi[1])) - UNTEN + 1), min(self.v.shape[2], int(math.ceil(hi[2])) + WEIT + 1)]
        if any(q <= p for p, q in zip(a, b)):
            return self.v[:0, :0, :0], *(np.zeros((0, 0, 0)),) * 3
        x, y, z = np.meshgrid(np.arange(a[0], b[0]) - WEIT, np.arange(a[1], b[1]) + UNTEN, np.arange(a[2], b[2]) - WEIT, indexing="ij")
        return self.v[a[0]:b[0], a[1]:b[1], a[2]:b[2]], x, y, z

    def form(self, lo, hi, fn):
        """``fn(x, y, z)`` liefert eine Liste (Maske, Stoff); spätere überdecken frühere."""
        v, x, y, z = self.fenster(lo, hi)
        if v.size:
            for maske, was in fn(x, y, z):
                v[maske] = NUMMER[was]

    def rundstab(self, a, b, r: float, was: str, r2: float | None = None):
        """Ein runder Stab von ``a`` nach ``b`` (am Ende so dick wie ``r2``)."""
        a, b = np.array(a, float), np.array(b, float)
        m = max(r, r2 or r) + 1
        ab = b - a
        l2 = max(1e-6, float(ab @ ab))
        e = r if r2 is None else r2

        def fn(x, y, z):
            t = np.clip(((x - a[0]) * ab[0] + (y - a[1]) * ab[1] + (z - a[2]) * ab[2]) / l2, 0, 1)
            d = np.sqrt((x - a[0] - t * ab[0]) ** 2 + (y - a[1] - t * ab[1]) ** 2 + (z - a[2] - t * ab[2]) ** 2)
            return [(d <= r + (e - r) * t, was)]
        self.form(np.minimum(a, b) - m, np.maximum(a, b) + m, fn)

    # ------------------------------------------------------------------ Muster
    def linie(self, maske: np.ndarray, x0, z0, x1, z1, breit: float):
        dx, dz = x1 - x0, z1 - z0
        l2 = max(1e-6, dx * dx + dz * dz)
        t = np.clip(((self.x - x0) * dx + (self.z - z0) * dz) / l2, 0, 1)
        maske |= np.hypot(self.x - x0 - t * dx, self.z - z0 - t * dz) <= breit

    def sternbilder(self, r0: float, r1: float, zahl: int, saat: int = 9, sterne=(5, 7)) -> tuple[np.ndarray, np.ndarray]:
        """In jedem von ``zahl`` Feldern ein Sternbild: (feine Linien, Sterne)."""
        w = np.random.default_rng(saat)
        linien, punkte = np.zeros(self.x.shape, bool), np.zeros(self.x.shape, bool)
        for k in range(zahl):
            mitte = (k + 0.5) * 360.0 / zahl
            n = int(w.integers(*sterne))
            orte = []
            for i in range(n):
                u = (i + 0.5) / n
                g = math.radians(mitte + (u - 0.5) * 360.0 / zahl * 0.72 + w.uniform(-1.5, 1.5))
                r = (r0 + r1) / 2 + w.uniform(-0.36, 0.36) * (r1 - r0)
                orte.append((math.cos(g) * r, math.sin(g) * r))
            for (ax, az), (bx, bz) in zip(orte, orte[1:]):
                self.linie(linien, ax, az, bx, bz, 0.55)
            if n > 5:
                a, b = orte[1], orte[3]
                self.linie(linien, *a, *b, 0.55)
            for i, (px, pz) in enumerate(orte):
                punkte |= np.abs(self.x - px) + np.abs(self.z - pz) <= (1.9 if i % 3 == 1 else 1.1)
        return linien, punkte

    def rauschen(self, weite: float, saat: int) -> np.ndarray:
        n = gaussian_filter(np.random.default_rng(saat).standard_normal(self.x.shape), weite, mode="wrap")
        return np.clip(0.5 + n / n.std() * 0.22, 0, 1)

    def hohl(self, schale: int = 2):
        """Nimmt heraus, was niemand sieht: alles, was rundum {schale} Blöcke dick von festem Stein umgeben ist."""
        from scipy.ndimage import binary_erosion, generate_binary_structure
        from .bloecke import tafeln
        fest = tafeln()[2][self.v] > 0.95
        self.v[binary_erosion(fest, generate_binary_structure(3, 1), iterations=schale)] = 0

    # ------------------------------------------------------------------ Ausgabe
    def zahl(self) -> int:
        return int((self.v > 0).sum())

    def schreiben(self, ziel: Path = ZIEL) -> dict:
        """``<name>.stage``: gzip; Weiten, die Zustände, dann je belegtem Würfel von 16³ seine Lage und 4096 Nummern (y, z, x)."""
        benutzt = [0, *(int(i) for i in np.unique(self.v) if i)]
        assert len(benutzt) < 256                                                                 # (in einer Ausgabe; die Liste aller Stoffe darf länger sein)
        neu = np.zeros(len(NAMEN), np.uint8)
        for i, nr in enumerate(benutzt):
            neu[nr] = i
        v = neu[self.v]
        aus = bytearray(struct.pack(">IhhhH", 0x4B535431, -WEIT, UNTEN, -WEIT, len(benutzt)))
        for nr in benutzt:
            t = zustand(nr).encode()
            aus += struct.pack(">H", len(t)) + t
        teile = []
        for i in range(v.shape[0] // 16):
            for j in range(v.shape[1] // 16):
                for k in range(v.shape[2] // 16):
                    w = v[i * 16:i * 16 + 16, j * 16:j * 16 + 16, k * 16:k * 16 + 16]
                    if w.any():
                        teile.append(struct.pack(">BBB", i, j, k) + w.transpose(1, 2, 0).tobytes())
        aus += struct.pack(">H", len(teile)) + b"".join(teile)
        ziel.mkdir(parents=True, exist_ok=True)
        pfad = ziel / f"{self.name}.stage"
        with open(pfad, "wb") as f:
            f.write(gzip.compress(bytes(aus), 9, mtime=0))
        return {"Blöcke": self.zahl(), "Würfel": len(teile), "Arten": len(benutzt) - 1, "KB": round(pfad.stat().st_size / 1024)}

    def sehen(self, auge, ziel, datei=None, **kw):
        from .blick import sehen
        return sehen(self.v, auge, ziel, datei, nullpunkt=(WEIT + 0.5, -UNTEN + 1.0, WEIT + 0.5), **kw)


def polar(r: float, grad: float) -> tuple[float, float]:
    w = math.radians(grad)
    return math.cos(w) * r, math.sin(w) * r


def winkel(a: np.ndarray, b: float) -> np.ndarray:
    """Unterschied zweier Winkel, −180 bis 180."""
    return (a - b + 180.0) % 360.0 - 180.0
