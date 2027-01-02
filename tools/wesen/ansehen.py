"""
Die Wesen ansehen, ohne das Spiel: in jeder Haltung, mit dem Licht von Minecraft, Boden und Schatten – als Bild, als Bogen oder als Film (schau.film).
Gezeichnet wird mit der Schaubühne aus tools/entitygen/stage.py.
"""
from __future__ import annotations

import math
import subprocess
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFont

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
sys.path.insert(0, str(Path(__file__).resolve().parent))
from entitygen.stage import _L0, _L1, Stage, _floor_texture, euler  # noqa: E402
from gestalt import Netz, ecken, normalen  # noqa: E402

SCHRIFT = "/usr/share/fonts/opentype/inter/Inter-{}.otf"
GRAS = None


def drehung(x=0.0, y=0.0, z=0.0) -> np.ndarray:
    """Drehung in den Maßen der Wesen (Grad): erst um z, dann um x, dann um y. x > 0 nickt nach vorn, y > 0 dreht zu seiner linken Seite, z > 0 kippt nach links … (rechtshändig)."""
    ax, ay, az = math.radians(x), math.radians(y), math.radians(z)
    cx, sx, cy, sy, cz, sz = math.cos(ax), math.sin(ax), math.cos(ay), math.sin(ay), math.cos(az), math.sin(az)
    mx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    my = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])
    mz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]])
    return my @ mx @ mz


def lagen(wesen, pose=None) -> dict:
    """Je Knochen (Matrix 3×3 samt Größe, Verschiebung): Ort im Wesen = M·p + t. {@code pose}: Knochen -> (Drehung 3×3, Versatz, Größe)."""
    aus = {}
    for n, b in wesen.knochen.items():
        r, o, s = (pose or {}).get(n, (None, None, None))
        m = np.eye(3) if r is None else np.asarray(r, float)
        if s is not None:
            m = m @ np.diag(np.broadcast_to(np.asarray(s, float), 3))
        um = b.um.astype(float)
        t = um + (0 if o is None else np.asarray(o, float)) - m @ um
        if b.eltern is not None:
            pm, pt = aus[b.eltern]
            m, t = pm @ m, pm @ t + pt
        aus[n] = (m, t)
    return aus


class Buehne(Stage):
    """Eine Schaubühne für {@link Netz}e."""

    def stellen(self, nz: Netz, pose=None, at=(0.0, 0.0), yaw=0.0, scale=1.0, hoch=0.0, ohne=()):
        lg = lagen(nz.wesen, pose)
        namen = nz.wesen.reihe()
        f = nz.flaechen
        if ohne:
            weg = np.array([namen.index(n) for n in ohne])
            f = f[~np.isin(f[:, 0].astype(int), weg)]
        pos, uv = ecken(f)
        nr = normalen(f)
        b = f[:, 0].astype(int)
        ms = np.stack([lg[n][0] for n in namen])
        ts = np.stack([lg[n][1] for n in namen])
        p = np.einsum("nij,nkj->nki", ms[b], pos) + ts[b][:, None]
        n = np.einsum("nij,nj->ni", np.stack([np.linalg.pinv(m).T for m in ms])[b], nr)
        n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-9)
        y = drehung(0, yaw, 0)
        p, n = p * scale @ y.T, n @ y.T
        p[..., 1] += hoch
        p[..., 0] += at[0]
        p[..., 2] += at[1]
        q = np.stack([p[..., 0], 24.0 - p[..., 1], -p[..., 2]], -1)
        return q, np.stack([n[:, 0], -n[:, 1], -n[:, 2]], -1), uv

    def zeige(self, nz: Netz, pose=None, at=(0.0, 0.0), yaw=0.0, scale=1.0, hoch=0.0, licht=1.0, toenung=(1.0, 1.0, 1.0), glut=1.0, ohne=()):
        q, n, uv = self.stellen(nz, pose, at, yaw, scale, hoch, ohne)
        eye = self.target - self.cam.T @ np.array([0, 0, self.dist])
        vorn = np.einsum("ni,ni->n", n, q.mean(axis=1) - eye) < 0
        hell = np.minimum(1.0, 0.4 + 0.6 * (np.maximum(0, n @ _L0) + np.maximum(0, n @ _L1))) * licht
        gl = np.asarray(nz.leuchten).copy()
        gl[..., 3] = np.clip(gl[..., 3] * glut, 0, 255).astype(np.uint8)
        self._emit(q[vorn].astype(np.float64), uv[vorn].astype(np.float64), hell[vorn][:, None] * np.array(toenung), np.asarray(nz.textur), gl)

    def boden(self, wer=(), size=14.0, tex=None):
        """{@code wer}: Weltecken der Flächen, die Schatten werfen."""
        self.floor(size, [q for w in wer for q in w[::3]], tex)


def wiese(n: int = 512, farbe=(96, 116, 62), saat: int = 5) -> np.ndarray:
    rng = np.random.default_rng(saat)
    k = 14 * 16
    t = rng.random((k, k)) * 26 - 13 + np.asarray(Image.fromarray(rng.random((28, 28)).astype(np.float32)).resize((k, k), Image.BICUBIC)) * 22 - 11
    a = np.zeros((k, k, 4), np.uint8)
    for i, c in enumerate(farbe):
        a[..., i] = np.clip(c + t * (1.0, 1.0, 0.7)[i], 0, 255)
    a[..., 3] = 255
    return np.asarray(Image.fromarray(a).resize((k * 4, k * 4), Image.NEAREST))


def portrait(nz: Netz, groesse=(420, 460), yaw=28.0, pitch=10.0, pose=None, himmel=((58, 62, 74), (112, 118, 130)), hoehe=None, dist=None, boden=None, ss=2, glut=1.0,
             licht=1.0, ohne=()) -> Image.Image:
    b = Buehne(*groesse, ss=ss, sky=himmel)
    h = float(ecken(nz.flaechen)[0][..., 1].max()) if hoehe is None else hoehe
    b.camera(yaw=0, pitch=pitch, dist=(h / 16.0 * 1.55 + 1.3) if dist is None else dist, target=(0.0, 24.0 - h * 0.47, 0.0))
    q, _, _ = b.stellen(nz, pose, yaw=yaw)
    b.boden([q], tex=boden)
    b.zeige(nz, pose, yaw=yaw, glut=glut, licht=licht, ohne=ohne)
    return b.image()


def bogen(bilder, spalten: int, aus, namen=None, rand=6, grund=(24, 24, 28)) -> None:
    w, h = bilder[0].size
    z = (len(bilder) + spalten - 1) // spalten
    g = Image.new("RGB", (spalten * (w + rand) + rand, z * (h + rand) + rand), grund)
    d = ImageDraw.Draw(g)
    for i, im in enumerate(bilder):
        x, y = rand + (i % spalten) * (w + rand), rand + (i // spalten) * (h + rand)
        g.paste(im, (x, y))
        if namen:
            f = ImageFont.truetype(SCHRIFT.format("Bold"), 22)
            b = d.textlength(namen[i], font=f)
            d.rounded_rectangle((x + 8, y + h - 38, x + 22 + b, y + h - 8), 6, fill=(20, 18, 16))
            d.text((x + 15, y + h - 36), namen[i], font=f, fill=(248, 236, 208))
    g.save(aus, quality=92)
    print(aus, g.size)


def film(aus, bild, bilder: int, fps: int = 25) -> None:
    """{@code bild(i)} gibt Bild Nummer i als PIL-Bild."""
    p = None
    for i in range(bilder):
        im = bild(i)
        if p is None:
            p = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{im.width}x{im.height}", "-r", str(fps), "-i", "-",
                                  "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "20", str(aus)], stdin=subprocess.PIPE)
        p.stdin.write(im.tobytes())
    p.stdin.close()
    p.wait()
    print(aus, bilder, "Bilder")
