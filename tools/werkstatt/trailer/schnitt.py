"""
Der Schnitt des Trailers: setzt Aufnahmen auf die Schläge eines Sounds und rechnet jedes Bild selbst (Zoom, Wackeln, Blitz, Farbsäume, Leuchten, Farben).

    python3 schnitt.py PLAN.py ZIEL.mp4 [probe=ZEIT,ZEIT,… BILD.jpg]

Ein Plan nennt SOUND, LAENGE, SZENEN (Anfang, Datei, [(Anteil 0–1 oder Sekunde, Quelltick), …], {…}) und SCHLAEGE (Zeit, {…}).
"""
from __future__ import annotations

import importlib.util
import math
import subprocess
import sys
from functools import lru_cache
from pathlib import Path

import cv2
import numpy as np

W, H, FPS = 1920, 1080, 60
import os
CLIPS = Path(os.environ.get("CLIPS", "/home/claude/werk/trailer/clips"))
TEILE = int(os.environ.get("TEILE", "0"))
cv2.setNumThreads(1)
DIS = cv2.DISOpticalFlow_create(cv2.DISOPTICAL_FLOW_PRESET_FAST)


class Film:
    """Eine Aufnahme: ``teile`` Bilder je Tick. Liest vorwärts und merkt sich die letzten Bilder."""

    def __init__(self, name: str, teile):
        """``teile``: Bilder je Tick, oder (Bilder je Tick, von Tick, bis Tick) – außerhalb ist es dann ein Bild je Tick."""
        self.pfad = CLIPS / f"{name}.mp4"
        if not self.pfad.exists():
            # (die große Aufnahme fehlt noch: so lange tut es die kleine Probe)
            self.pfad, teile = Path("/home/claude/werk/trailer/klein") / f"{name}.mp4", 1
        self.teile, self.von, self.bis = teile if isinstance(teile, tuple) else (teile, 0, 10 ** 6)
        r = subprocess.run(["ffprobe", "-v", "error", "-count_packets", "-select_streams", "v:0", "-show_entries", "stream=nb_read_packets,width,height", "-of", "csv=p=0", str(self.pfad)],
                           capture_output=True, text=True).stdout.strip().split(",")
        self.w, self.h, self.n = int(r[0]), int(r[1]), int(r[2])
        self.bilder: dict[int, np.ndarray] = {}
        self.leser = None
        self.pos = 0
        self.fluss = None
        self.fluss_von = -1

    def _auf(self, ab: int):
        if self.leser:
            self.leser.kill()
        self.leser = subprocess.Popen(["ffmpeg", "-v", "error", "-i", str(self.pfad), "-vf", f"select=gte(n\\,{ab})", "-vsync", "0", "-f", "rawvideo", "-pix_fmt", "bgr24", "-"],
                                      stdout=subprocess.PIPE, bufsize=self.w * self.h * 3 * 4)
        self.pos = ab

    def nummer(self, tick: float) -> float:
        """Tick der Aufnahme → Nummer des Bildes (das Bild k zeigt das Ende seines Teils, daher −1)."""
        v, b, t = self.von, self.bis, self.teile
        if tick <= v:
            x = tick
        elif tick <= b:
            x = v + (tick - v) * t
        else:
            x = v + (b - v) * t + (tick - b)
        return x - 1

    def nr(self, i: int) -> np.ndarray:
        i = min(self.n - 1, max(0, i))
        if i in self.bilder:
            return self.bilder[i]
        if self.leser is None or i < self.pos or i > self.pos + 240:
            self._auf(i)
        while self.pos <= i:
            roh = self.leser.stdout.read(self.w * self.h * 3)
            if len(roh) < self.w * self.h * 3:
                break
            b = np.frombuffer(roh, np.uint8).reshape(self.h, self.w, 3)
            self.bilder[self.pos] = b
            self.pos += 1
            if len(self.bilder) > 14:
                del self.bilder[min(self.bilder)]
        return self.bilder.get(i, self.bilder[max(self.bilder)] if self.bilder else np.zeros((self.h, self.w, 3), np.uint8))

    def zwischen(self, tick: float, weite: float, hoechstens: float = 70.0) -> np.ndarray:
        """Das Bild zu einer beliebigen Zeit, dazu verwischt über ``weite`` (in Aufnahmebildern), entlang der Bewegung im Bild."""
        x = min(self.n - 1.0, max(0.0, self.nummer(tick)))
        i = min(self.n - 2, int(math.floor(x))) if self.n > 1 else 0
        rest = x - i
        a = self.nr(i)
        if self.n < 2 or (weite < 0.02 and rest < 0.02):
            return a
        b = self.nr(i + 1)
        if rest > 0.5:
            bild, rest, richtung = b, rest - 1.0, 1.0
        else:
            bild, richtung = a, 1.0
        key = i
        if self.fluss_von != key:
            g = [cv2.cvtColor(cv2.resize(k, (self.w // 2, self.h // 2), interpolation=cv2.INTER_AREA), cv2.COLOR_BGR2GRAY) for k in (a, b)]
            f = DIS.calc(g[0], g[1], None)
            f = cv2.resize(cv2.GaussianBlur(f, (0, 0), 1.2), (self.w, self.h), interpolation=cv2.INTER_LINEAR) * 2.0
            self.fluss, self.fluss_von = f, key
        if not hasattr(self, "netz"):
            gx, gy = np.meshgrid(np.arange(self.w, dtype=np.float32), np.arange(self.h, dtype=np.float32))
            self.netz = (gx, gy)
        gx, gy = self.netz
        fx, fy = self.fluss[..., 0], self.fluss[..., 1]
        if weite > 0.15:
            lang = float(np.percentile(np.abs(self.fluss[::16, ::16]).max(axis=2), 97)) * weite
            if lang > hoechstens:
                weite *= hoechstens / lang
                lang = hoechstens
            n = int(min(26, max(5, math.ceil(lang / 4.5))))
        else:
            n = 1
        summe = None
        for k in range(n):
            t = rest + (0.0 if n == 1 else (k / (n - 1) - 0.5) * weite)
            m = cv2.remap(bild, gx - fx * t, gy - fy * t, cv2.INTER_LINEAR, borderMode=cv2.BORDER_REPLICATE)
            if n == 1:
                return m
            summe = m.astype(np.uint16) if summe is None else cv2.add(summe, m.astype(np.uint16))
        return (summe // n).astype(np.uint8)

    def zu(self):
        if self.leser:
            self.leser.kill()
        self.leser, self.bilder, self.fluss_von = None, {}, -1


def rausch(t: float, s: int) -> float:
    """Weiches Zittern zwischen −1 und 1."""
    i = math.floor(t)
    f = t - i
    f = f * f * (3 - 2 * f)
    g = lambda k: math.sin((k * 127.1 + s * 311.7) * 43758.5453 % 6.2831853 * 3.0)
    return g(i) * (1 - f) + g(i + 1) * f


@lru_cache(4)
def _vignette(k: float) -> np.ndarray:
    y, x = np.mgrid[0:H, 0:W].astype(np.float32)
    d = np.sqrt(((x - W / 2) / (W / 2)) ** 2 + ((y - H / 2) / (H / 2)) ** 2 * 0.82)
    v = 1 - k * np.clip((d - 0.45) / 0.95, 0, 1) ** 1.7
    return cv2.merge([v, v, v]).astype(np.float32)


def _lut(stil: dict) -> np.ndarray:
    """Farben: Schwarz- und Weißpunkt, Kontrast, Sättigung macht ``farben``; hier je Kanal eine Kurve (Tiefen kühl, Lichter warm)."""
    x = np.linspace(0, 1, 256)
    lo, hi, gamma, kontrast = stil.get("lo", 0.02), stil.get("hi", 0.97), stil.get("gamma", 1.0), stil.get("kontrast", 0.35)
    y = np.clip((x - lo) / (hi - lo), 0, 1) ** gamma
    s = y * y * (3 - 2 * y)
    y = y * (1 - kontrast) + s * kontrast
    tief, licht = np.array(stil.get("tief", (0.035, 0.010, -0.015))), np.array(stil.get("licht", (-0.050, 0.000, 0.045)))     # (b, g, r)
    out = np.zeros((1, 256, 3), np.uint8)
    for k in range(3):
        out[0, :, k] = np.clip((y + tief[k] * (1 - y) ** 2 * np.clip(y * 5, 0, 1) + licht[k] * y ** 1.3) * 255, 0, 255)
    return out


def farben(b: np.ndarray, stil: dict, lut: np.ndarray) -> np.ndarray:
    sat = stil.get("sat", 1.12)
    if abs(sat - 1) > 1e-3:
        g = cv2.cvtColor(b, cv2.COLOR_BGR2GRAY)
        g = cv2.merge([g, g, g])
        b = cv2.addWeighted(b, sat, g, 1 - sat, 0)
    return cv2.LUT(b, lut)


STILE = {
    "nacht": dict(lo=0.0, hi=0.72, gamma=0.86, kontrast=0.45, sat=0.80, tief=(0.070, 0.022, -0.020), licht=(0.020, 0.005, 0.000), vig=0.72, glanz=0.30),
    "glut": dict(lo=0.015, hi=0.93, gamma=0.94, kontrast=0.52, sat=1.12, tief=(0.045, 0.008, -0.008), licht=(-0.045, -0.004, 0.045), vig=0.60, glanz=0.30),
    "hoehle": dict(lo=0.02, hi=0.90, gamma=1.16, kontrast=0.42, sat=1.00, tief=(0.014, 0.006, 0.004), licht=(-0.060, 0.000, 0.040), vig=1.05, glanz=1.25, schwelle=104),
    "asche": dict(lo=0.01, hi=0.88, gamma=0.95, kontrast=0.50, sat=0.72, tief=(0.050, 0.014, -0.008), licht=(-0.020, 0.000, 0.022), vig=0.80, glanz=0.30),
    "feuer": dict(lo=0.01, hi=1.00, gamma=0.94, kontrast=0.50, sat=1.08, tief=(0.035, 0.004, 0.004), licht=(-0.030, -0.012, 0.045), vig=0.62, glanz=0.34),
}


def huelle(t: float, ab: float, aus: float) -> float:
    d = t - ab
    return 0.0 if d < 0 else math.exp(-d / aus)


def gewitter(d: float) -> float:
    """Wie ein Blitz die Nacht erhellt: ein harter Schein, kurz dunkel, noch einmal hell, dann verglimmt er."""
    if d < 0:
        return 0.0
    return math.exp(-d / 0.035) + 0.85 * math.exp(-((d - 0.115) / 0.022) ** 2) + (0.55 * math.exp(-(d - 0.115) / 0.13) if d > 0.115 else 0.0)


class Schnitt:
    def __init__(self, plan):
        # alles auf ganze Bilder legen, damit Schnitt und Schlag im selben Bild sitzen
        plan.SZENEN = [(round(z * FPS) / FPS, *rest) for z, *rest in plan.SZENEN]
        plan.SCHLAEGE = [(round(z * FPS) / FPS, o) for z, o in plan.SCHLAEGE]
        self.p = plan
        self.filme: dict[str, Film] = {}
        self.wege: dict[int, object] = {}
        g = np.random.default_rng(11)
        # Funken: Ort, Tiefe, Fahrt, Flackern
        self.funken = [(g.random(), g.random(), 0.35 + 0.65 * g.random() ** 2, g.random() * 6.28, 0.6 + g.random() * 1.1, g.random()) for _ in range(130)]
        self.luts = {k: _lut(v) for k, v in STILE.items()}
        self.zufall = np.random.default_rng(4)
        self.korn = [cv2.resize(self.zufall.normal(0, 1, (H // 2, W // 2)).astype(np.float32), (W, H), interpolation=cv2.INTER_LINEAR) for _ in range(5)]

    def glut(self, t: float, stark: float, wind: float) -> np.ndarray:
        """Glühende Funken, die vor der Linse aufsteigen (halb so groß gezeichnet, dann weich vergrößert)."""
        w, h = W // 2, H // 2
        b = np.zeros((h, w, 3), np.float32)
        for k, (fx, fy, tief, ph, v, art) in enumerate(self.funken[:int(130 * min(1.0, stark))]):
            x = (fx + wind * v * t * (0.5 + tief) + 0.020 * math.sin(t * 2.1 * v + ph) * tief) % 1.0
            y = (fy - (0.10 + 0.20 * tief) * v * t + 0.012 * math.sin(t * 3.3 + ph * 2)) % 1.0
            an = 0.55 + 0.45 * math.sin(t * (7 + 9 * art) + ph * 5)
            r = 0.5 + 1.9 * tief ** 3
            farbe = (8 + 26 * art, 78 + 62 * art, 255)
            px, py = x * w, y * h
            lang = (wind * v * (0.5 + tief) * w * 0.016, -(0.10 + 0.20 * tief) * v * h * 0.016)
            cv2.line(b, (int((px - lang[0]) * 16), int((py - lang[1]) * 16)), (int((px + lang[0]) * 16), int((py + lang[1]) * 16)),
                     tuple(c * an * (0.35 + 0.75 * tief) for c in farbe), max(1, int(round(r * 1.5))), cv2.LINE_AA, 4)
        weich = cv2.GaussianBlur(b, (0, 0), 1.1) * 1.25 + cv2.GaussianBlur(b, (0, 0), 7) * 1.5
        return cv2.resize(weich, (W, H), interpolation=cv2.INTER_LINEAR)

    def film(self, name: str, teile: int) -> Film:
        if name not in self.filme:
            for f in self.filme.values():
                f.zu()
            self.filme[name] = Film(name, teile)
        return self.filme[name]

    def szene(self, t: float):
        S = self.p.SZENEN
        i = max(k for k, s in enumerate(S) if s[0] <= t + 1e-6)
        return i, S[i], (S[i + 1][0] if i + 1 < len(S) else self.p.LAENGE)

    def quelle(self, t: float):
        i, s, ende = self.szene(t)
        ab, name, weg, opt = s
        if not name:
            return None, opt, t - ab, ende - ab
        u = t - ab
        if i not in self.wege:
            xs = [w[0] for w in weg]
            ys = [w[1] for w in weg]
            # weich durch die Punkte (Tempo ändert sich ohne Ruck): monotone kubische Kurve
            if len(xs) > 2:
                from scipy.interpolate import PchipInterpolator
                self.wege[i] = PchipInterpolator(xs, ys, extrapolate=True)
            else:
                self.wege[i] = lambda v, x0=xs[0], y0=ys[0], k=(ys[1] - ys[0]) / max(1e-6, xs[1] - xs[0]): y0 + k * (v - x0)
        tick = float(self.wege[i](u))
        tempo = abs(float(self.wege[i](u + 0.5 / FPS)) - float(self.wege[i](u - 0.5 / FPS)))
        film = self.film(name, TEILE or opt.get("teile", 4))
        return film.zwischen(tick, tempo * film.teile * opt.get("blende", 0.55), opt.get("wischer", 70.0)), opt, u, ende - ab

    def bild(self, t: float, nr: int) -> np.ndarray:
        roh, opt, u, dauer = self.quelle(t)
        p = self.p
        zoom, wx, wy, dreh, blitz, saum, zieh = 1.0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0
        for zeit, o in p.SCHLAEGE:
            k = huelle(t, zeit, o.get("aus", 0.16))
            if k < 0.004:
                continue
            zoom += o.get("zoom", 0.0) * k
            w = o.get("wackeln", 0.0) * huelle(t, zeit, o.get("wackel_aus", 0.22))
            wx += w * rausch(t * 24.0, 1 + int(zeit * 7))
            wy += w * rausch(t * 24.0, 5 + int(zeit * 7))
            dreh += w * 0.030 * rausch(t * 17.0, 9 + int(zeit * 7))
            blitz += o.get("blitz", 0.0) * huelle(t, zeit + o.get("hart", 0) / FPS, o.get("blitz_aus", 0.055))
            saum += o.get("saum", 0.0) * huelle(t, zeit, 0.13)
            zieh += o.get("zieh", 0.0) * huelle(t, zeit, 0.050)
        if roh is None:
            aus = np.zeros((H, W, 3), np.uint8)
        else:
            z0, z1 = opt.get("zoom", (1.02, 1.06))
            zoom *= z0 + (z1 - z0) * (u / max(0.01, dauer)) ** opt.get("kurve", 1.0)
            # Rand, damit beim Wackeln nie Schwarz zu sehen ist
            zoom = max(zoom, 1.0 + 2.2 * (abs(wx) + abs(wy)) / H + abs(dreh) * 0.018 * 1.8)
            fx, fy = opt.get("mitte", (0.5, 0.5))
            schiefe = opt.get("dreh", 0.0) + dreh
            f = W / roh.shape[1]

            def warp(z: float, kanal=None):
                m = cv2.getRotationMatrix2D((fx * roh.shape[1], fy * roh.shape[0]), schiefe, z * f)
                m[0, 2] += fx * W - fx * roh.shape[1] + wx
                m[1, 2] += fy * H - fy * roh.shape[0] + wy
                q = roh if kanal is None else roh[:, :, kanal]
                return cv2.warpAffine(q, m, (W, H), flags=cv2.INTER_CUBIC if z * f > 1.02 else cv2.INTER_AREA, borderMode=cv2.BORDER_REFLECT)

            if zieh > 0.012:
                # zum Mittelpunkt hin verzogen: mehrere Größen übereinander
                n = 7
                summe = np.zeros((H, W, 3), np.float32)
                for k in range(n):
                    summe += warp(zoom * (1 + zieh * (k / (n - 1)))).astype(np.float32)
                aus = (summe / n).astype(np.uint8)
            elif saum > 0.0008:
                aus = cv2.merge([warp(zoom * (1 + saum), 0), warp(zoom, 1), warp(zoom * (1 - saum * 0.0 + saum * -0.9), 2)])
            else:
                aus = warp(zoom)
            wisch = opt.get("wisch", 0.0) * max(0.0, 1 - u / 0.07) + opt.get("wisch_aus", 0.0) * max(0.0, 1 - (dauer - u) / 0.07)
            if wisch > 1:
                n = int(wisch) | 1
                aus = cv2.blur(aus, (n, 1) if opt.get("quer", True) else (1, n))
        stilname = opt.get("stil", "glut")
        stil = STILE[stilname]
        aus = farben(aus, stil, self.luts[stilname])
        x = aus.astype(np.float32)
        # das Heißeste am Feuer ist weiß, nicht zitronengelb
        heiss = np.clip((np.minimum(x[..., 1], x[..., 2]) - 196.0) / 56.0, 0, 1) * 0.62
        x[..., 0] += (255.0 - x[..., 0]) * heiss
        # Leuchten der hellen Stellen
        klein = cv2.resize(aus, (W // 6, H // 6), interpolation=cv2.INTER_AREA).astype(np.float32)
        schwelle = stil.get("schwelle", 150)
        hell = np.clip(klein - schwelle, 0, 255 - schwelle) * (231.0 / (255 - schwelle))
        hell = cv2.GaussianBlur(hell, (0, 0), 9) * 0.7 + cv2.GaussianBlur(hell, (0, 0), 24) * 0.6
        x += cv2.resize(hell, (W, H), interpolation=cv2.INTER_LINEAR) * stil["glanz"]
        glut = opt.get("funken", 0.0)
        if glut > 0.01:
            x += self.glut(t, glut, opt.get("wind", 0.06))
        x *= _vignette(stil["vig"])
        x += (self.korn[nr % 5] * 2.6)[..., None]
        hellig = opt.get("licht", 1.0)
        if callable(hellig):
            hellig = hellig(u, dauer)
        x *= hellig
        schein = sum(o["gewitter"] * gewitter(t - zeit) for zeit, o in p.SCHLAEGE if "gewitter" in o)
        if schein > 0.01:
            # alles wird heller, die Lichter bleicher und kühler
            x *= 1 + schein * np.array([1.12, 1.04, 0.94], np.float32)
            x = 255 * (1 - np.exp(-x / 205.0))
        hart = False
        for zeit, o in p.SCHLAEGE:
            d = t - zeit
            if o.get("hart") and -1e-4 <= d < o["hart"] / FPS - 1e-4:
                # ein, zwei harte Bilder auf dem Schlag: erst verkehrt (weiß auf schwarz), dann schwarz auf weiß
                g = cv2.cvtColor(np.clip(x, 0, 255).astype(np.uint8), cv2.COLOR_BGR2GRAY).astype(np.float32)
                g = np.clip((g - np.percentile(g, 55)) * 5.0 + 118, 0, 255)
                if int(d * FPS + 0.1) % 2 == 0:
                    g = 255 - g
                x = np.repeat(g[..., None], 3, 2)
                hart = True
        if blitz > 0.004 and not hart:
            farbe = np.array(opt.get("blitzfarbe", (235, 244, 255)), np.float32)
            x = x * (1 - min(1.0, blitz) * 0.55) + farbe * min(1.0, blitz)
        balken = p.balken(t) if hasattr(p, "balken") else 0.0
        if balken > 0.5:
            b = int(balken)
            x[:b] = 0
            x[H - b:] = 0
        blende = p.blende(t) if hasattr(p, "blende") else 1.0
        if blende < 0.999:
            x *= blende
        return np.clip(x, 0, 255).astype(np.uint8)


def main():
    spec = importlib.util.spec_from_file_location("plan", sys.argv[1])
    plan = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(plan)
    s = Schnitt(plan)
    probe = [a for a in sys.argv[3:] if a.startswith("probe=")]
    if probe:
        zeiten = [float(z) for z in probe[0][6:].split(",")]
        sp = int(os.environ.get("SPALTEN", "4"))
        kb = int(os.environ.get("BREIT", "480"))
        kh = kb * 9 // 16
        b = np.zeros((((len(zeiten) + sp - 1) // sp) * kh, sp * kb, 3), np.uint8)
        for i, t in enumerate(zeiten):
            k = cv2.resize(s.bild(t, int(t * FPS)), (kb, kh), interpolation=cv2.INTER_AREA)
            cv2.putText(k, f"{t:.2f}", (6, 20), cv2.FONT_HERSHEY_SIMPLEX, 0.55, (0, 255, 255), 1)
            b[(i // sp) * kh:(i // sp + 1) * kh, (i % sp) * kb:(i % sp + 1) * kb] = k
        cv2.imwrite(sys.argv[2], b, [cv2.IMWRITE_JPEG_QUALITY, 88])
        return
    ziel = Path(sys.argv[2])
    teil = [a for a in sys.argv[3:] if a.startswith("teil=")]
    n = int(round(plan.LAENGE * FPS))
    if not teil:
        # zwei Hälften nebeneinander, dann ohne neues Rechnen zusammensetzen und den Ton dazu
        k = int(round(getattr(plan, "MITTE", plan.LAENGE / 2) * FPS))
        stuecke = [(0, k), (k, n)]
        namen = [ziel.with_name(f"{ziel.stem}_teil{i}.mp4") for i in range(2)]
        laufen = [subprocess.Popen([sys.executable, sys.argv[0], sys.argv[1], str(q), f"teil={a}-{b}"]) for q, (a, b) in zip(namen, stuecke)]
        if any(p.wait() for p in laufen):
            sys.exit("ein Teil ist gescheitert")
        liste = ziel.with_suffix(".txt")
        liste.write_text("".join(f"file '{q}'\n" for q in namen))
        zwischen = ziel.with_name(ziel.stem + "_werden.mp4")
        subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "concat", "-safe", "0", "-i", str(liste), "-i", plan.SOUND, "-map", "0:v", "-map", "1:a", "-c:v", "copy", "-c:a", "aac", "-b:a", "256k",
                        "-movflags", "+faststart", "-t", f"{plan.LAENGE}", str(zwischen)], check=True)
        zwischen.rename(ziel)
        print("fertig", ziel, ziel.stat().st_size // 1000, "kB")
        return
    a, b = (int(v) for v in teil[0][5:].split("-"))
    werden = ziel.with_name(ziel.stem + "_w.mp4")
    enc = subprocess.Popen(["ffmpeg", "-v", "error", "-y", "-f", "rawvideo", "-pix_fmt", "bgr24", "-s", f"{W}x{H}", "-r", str(FPS), "-i", "-", "-c:v", "libx264", "-preset", "medium", "-crf",
                            str(getattr(plan, "CRF", 19)), "-maxrate", "30M", "-bufsize", "60M", "-pix_fmt", "yuv420p", "-video_track_timescale", "60000", str(werden)], stdin=subprocess.PIPE)
    for i in range(a, b):
        enc.stdin.write(s.bild(i / FPS, i).tobytes())
        if (i - a) % 60 == 0:
            print(f"{i / FPS:.1f} s", flush=True)
    enc.stdin.close()
    if enc.wait():
        sys.exit("ffmpeg ist gescheitert")
    werden.rename(ziel)


if __name__ == "__main__":
    main()
