"""
Der erste kleine Film vom Schmetterlings-Boss (Kostprobe vom 2.1.2027): Sie fliegt heran, öffnet die Flügel, die Augen glühen auf, sie fliegt weiter. Gerechnet ohne das Spiel
(tools/wesen/iridia_szene.py), Töne aus der Mod.

    python3 kostprobe_iridia.py bild AUS.jpg SEKUNDE …      python3 kostprobe_iridia.py teil AUS.mp4 VON BIS      python3 kostprobe_iridia.py ton AUS.wav
"""
import math
import subprocess
import sys
from pathlib import Path

W = Path(__file__).resolve().parents[3]
sys.path[:0] = [str(W / "tools/wesen"), str(W / "tools")]
import numpy as np  # noqa: E402

FPS = 25
LANG = 11.2
GROSS = 2.0
TON = W / "src/main/resources/assets/kingdomsatwar/sounds"


def ablauf(s):
    """Sekunde → (Clip, Tick, nächster Clip, Tick, Mischung)."""
    t = s * 20.0
    if t < 84:
        return "schweben", t, None, 0, 0
    if t < 92:
        return "schweben", t, "augen", t - 84, (t - 84) / 8
    if t < 164:
        return "augen", t - 84, None, 0, 0
    if t < 172:
        return "augen", t - 84, "schweben", t - 164, (t - 164) / 8
    return "schweben", t - 164, None, 0, 0


class Film:
    def __init__(self, w=1280, h=720, ss=2):
        import iridia_clips as ic
        import iridia_held as hd
        import iridia_schau as sch
        import iridia_szene as z
        from gestalt import netz
        from schoepfung import riesenwiese as rw
        self.z, self.R = z, sch.R
        self.w, self.h, self.ss = w, h, ss
        self.b = rw.bauen()
        self.licht = dict(rw.licht(), sonne=(-0.16, 0.90, -0.34))
        self.wesen, self.clips, self.haut = ic.alle("falter")
        self.nz = netz(self.wesen, 0.5)
        self.held = netz(hd.held(), 1.0)
        self.auge, self.ziel, self.feld = (8.5, 2.5, 17.5), (-0.6, 11.0, -7), 69
        self.grund = z.hintergrund(self.b, self.auge, self.ziel, self.licht, w, h, self.feld, ss)

    def bild(self, s):
        from bewegung import mischen, sanft
        a, ta, b, tb, k = ablauf(s)
        ha = self.clips[a].haltung(self.wesen, ta)
        pose, glut = ha.pose(), ha.glut
        if b:
            hb = self.clips[b].haltung(self.wesen, tb)
            pose, glut = mischen(pose, hb.pose(), sanft(k)), glut + (hb.glut - glut) * k
        nah = sanft(s / 4.4)
        ort = (-13.0 + 12.0 * nah + 1.2 * math.sin(s * 0.9), 15.0 - 10.8 * nah + 0.8 * math.sin(s * 1.3), -40 + 33 * nah + 2.0 * sanft((s - 8.6) / 2.4))
        yaw = 8 + 12 * nah + 5 * math.sin(s * 0.7)
        t = s * 20 - 84
        auf = sanft((t - 24) / 8) * (1 - sanft((t - 70) / 10))
        augen = 1.0 + auf * (0.42 + 0.20 * math.sin(s * 9.0))
        weicht = sanft((s - 5.2) / 1.6)
        held = self.z.Ding(self.held, None, {"arm_r": (self.R(-52 + 3 * math.sin(s * 2)), None, None), "arm_l": (self.R(-30 - 40 * weicht, 0, 12), None, None), "bein_l": (self.R(-16), None, None), "bein_r": (self.R(16), None, None),
                                                 "kopf": (self.R(-20), None, None)}, (5.4 + 0.5 * weicht, 0, 9.5 + 1.2 * weicht), 204, 0.94)
        falter = self.z.Ding(self.nz, self.haut, pose, ort, yaw, GROSS, glut=glut, augen=augen)
        return self.z.szene(self.b, self.auge, self.ziel, [falter, held], self.licht, self.w, self.h, self.feld, self.ss, weit=60.0, mitte=(-1, 3, -8), grund=self.grund)


def ton(aus):
    import soundfile as sf
    sr = 48000
    m = np.zeros((int((LANG + 0.5) * sr), 2), np.float64)

    def dazu(name, s, laut, hoch=1.0, seite=0.0):
        from scipy.signal import resample_poly
        d, r = sf.read(TON / (name + ".ogg"), always_2d=True)
        d = d.mean(axis=1)
        q = max(1, int(round(r * hoch)))
        g = math.gcd(sr, q)
        d = resample_poly(d, sr // g, q // g)
        i = int(s * sr)
        d = d[:max(0, len(m) - i)]
        m[i:i + len(d), 0] += d * laut * math.sqrt(0.5 * (1 - seite))
        m[i:i + len(d), 1] += d * laut * math.sqrt(0.5 * (1 + seite))
    for i in range(12):                                                                          # Schlag auf Schlag
        s = 0.25 + i * 1.1
        if 4.4 < s < 8.4 or s > LANG - 0.6:
            continue
        nah = min(1.0, 0.35 + s / 6)
        dazu(f"entity/beast/griffin_wings{1 + i % 3}", s, 0.75 * nah, 0.72 + 0.04 * (i % 2), -0.25 + 0.25 * nah)
        dazu(f"fae/moth_gust{1 + i % 3}", s + 0.05, 0.22 * nah, 0.9)
    dazu("fae/moth_beam_charge1", 4.5, 0.6, 0.8)
    dazu("fae/moth_scales1", 5.7, 0.7, 0.85)
    dazu("fae/moth_lullaby1", 5.9, 0.55, 0.75)
    dazu("fae/moth_scales2", 8.3, 0.4, 0.9)
    e = np.minimum(1, np.minimum(np.arange(len(m)) / (0.3 * sr), (len(m) - np.arange(len(m))) / (0.9 * sr)))
    m *= e[:, None]
    m *= 0.75 / max(1e-6, np.abs(m).max())
    sf.write(aus, m, sr, subtype="PCM_16")


if __name__ == "__main__":
    if sys.argv[1] == "ton":
        ton(sys.argv[2])
    elif sys.argv[1] == "bild":
        from PIL import Image
        f = Film(960, 540, 1)
        bs = [f.bild(float(x)) for x in sys.argv[3:]]
        g = Image.new("RGB", (960 * 2, 540 * ((len(bs) + 1) // 2)))
        for i, im in enumerate(bs):
            g.paste(im, (i % 2 * 960, i // 2 * 540))
        g.save(sys.argv[2], quality=90)
    else:
        f = Film()
        von, bis = int(sys.argv[3]), int(sys.argv[4])
        p = subprocess.Popen(["ffmpeg", "-y", "-loglevel", "error", "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{f.w}x{f.h}", "-r", str(FPS), "-i", "-", "-c:v", "libx264", "-pix_fmt", "yuv420p", "-crf", "18", "-preset", "medium",
                              sys.argv[2]], stdin=subprocess.PIPE)
        for i in range(von, bis):
            p.stdin.write(f.bild(i / FPS).tobytes())
            if i % 20 == 0:
                print(i, flush=True)
        p.stdin.close()
        p.wait()
