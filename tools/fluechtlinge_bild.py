#!/usr/bin/env python3
"""Die Bilder in den Fenstern „Flüchtlinge“ und „Das Dorf wieder aufbauen“ (2.0, Teil 10): eine Familie mit Bündeln vor ihrem brennenden Dorf, und der Dorfälteste vor den Ruinen.

Der Himmel und das Dorf sind gemalt, die Leute kommen aus demselben Kleiderschrank wie im Spiel. Aufruf: python3 tools/fluechtlinge_bild.py
→ textures/gui/ruin/{familie,ruinen}.png (888 × 252 Bildpunkte, im Fenster 296 × 84)
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

WURZEL = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(WURZEL))
sys.dont_write_bytecode = True
from tools.entitygen.rulers import lords, truppen, truppen_alltag, truppen_farben as F, truppen_volk as V  # noqa: E402
from tools.entitygen.rulers.truppen_bilder import farben  # noqa: E402
from tools.entitygen.rulers.truppen_export import PEOPLE  # noqa: E402
from tools.entitygen.stage import Mesh, Stage  # noqa: E402

RES = WURZEL / "src/main/resources"
TEX = RES / "assets/kingdomsatwar/textures"
B, H, MAL = 296, 84, 3


def mische(a, b, t):
    t = float(np.clip(t, 0, 1))
    return tuple(int(round(x + (y - x) * t)) for x, y in zip(a, b))


def himmel(im, oben, mitte, unten, horizont):
    """Der Verlauf in Streifen, an den Rändern gepunktet (wie gemalt, nicht wie gedruckt)."""
    px = im.load()
    for y in range(horizont + 4):
        t = y / horizont
        for x in range(im.width):
            q = t + ((x * 7 + y * 13) % 5 - 2) * 0.008
            c = mische(oben, mitte, q * 1.7) if q < 0.59 else mische(mitte, unten, (q - 0.59) / 0.41)
            px[x, y] = tuple(v // 5 * 5 for v in c)


def huegel(im, y0, hoch, farbe, seed, welle):
    rng = np.random.default_rng(seed)
    phasen = rng.random(3) * 7
    d = ImageDraw.Draw(im)
    for x in range(im.width):
        h = sum(np.sin(x / (welle / (k + 1)) + p) / (k + 1) for k, p in enumerate(phasen)) * hoch
        d.line([(x, int(y0 - h)), (x, im.height)], fill=farbe)


def ruine(im, x, y, w, h, rng, glut, dunkel):
    """Ein abgebranntes Haus als Umriss: zackige Mauern, Balken, der Kamin, dahinter Glut."""
    d = ImageDraw.Draw(im)
    wand = mische((34, 27, 30), (70, 56, 54), 1 - dunkel)
    hell = mische(wand, (150, 96, 62), 0.35)
    kante = []
    hoehe = h * 0.55
    for i in range(w + 1):
        ecke = min(i, w - i) < 3
        hoehe += rng.integers(-2, 3)
        hoehe = float(np.clip(hoehe, h * 0.28, h * (0.95 if ecke else 0.66)))
        kante.append(hoehe if not ecke else max(hoehe, h * 0.72))
    for i in range(w):
        d.line([(x + i, y - int(kante[i])), (x + i, y)], fill=wand)
        d.point((x + i, y - int(kante[i])), fill=hell if i < w * 0.6 else wand)
    # Fenster und Tür: dahinter glüht es noch
    for i, (u, v, bw, bh) in enumerate(((0.16, 0.34, 4, 5), (0.68, 0.34, 4, 5), (0.43, 0.02, 5, 9))):
        a, b = int(x + u * w), int(y - v * h)
        for yy in range(b - bh, b):
            for xx in range(a, a + bw):
                if 0 <= xx < im.width and 0 <= yy < im.height:
                    im.putpixel((xx, yy), mische(glut, (90, 34, 20), (b - yy) / bh + rng.random() * 0.25))
    # Dachbalken
    for u in (0.2, 0.42, 0.7):
        a = int(x + u * w)
        d.line([(a, y - int(h * 0.55)), (a + int(w * 0.16), y - int(h * (0.9 + 0.12 * rng.random())))], fill=mische(wand, (20, 15, 16), 0.5), width=2)
    # Kamin
    a = int(x + w * 0.84)
    d.rectangle([a, y - int(h * 1.18), a + 4, y - 2], fill=mische(wand, (104, 90, 88), 0.4))
    d.line([(a, y - int(h * 1.18)), (a, y - 3)], fill=hell)
    d.line([(a - 1, y - int(h * 1.18)), (a + 5, y - int(h * 1.18))], fill=mische(wand, (128, 110, 104), 0.5))


def rauch(im, x, y, hoch, rng, farbe, stark):
    """Eine Rauchsäule, die der Wind nach rechts biegt."""
    lage = Image.new("RGBA", im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(lage)
    for i in range(46):
        t = i / 45
        cx = x + 26 * t ** 1.7 + rng.normal() * (1 + 5 * t)
        cy = y - hoch * t
        r = 1.4 + 7.5 * t
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=farbe + (int(stark * (1 - 0.75 * t)),))
    lage = lage.filter(ImageFilter.GaussianBlur(0.8))
    im.paste(Image.alpha_composite(im.convert("RGBA"), lage).convert("RGB"))


def boden(im, y0, farben_, rng):
    px = im.load()
    for y in range(y0, im.height):
        t = (y - y0) / (im.height - y0)
        for x in range(im.width):
            c = mische(farben_[0], farben_[1], t)
            n = rng.random()
            if n < 0.10:
                c = mische(c, farben_[2], 0.5)
            elif n > 0.95:
                c = mische(c, (20, 18, 16), 0.45)
            px[x, y] = c


def hintergrund(art: str) -> Image.Image:
    rng = np.random.default_rng(11 if art == "familie" else 23)
    im = Image.new("RGB", (B, H))
    if art == "familie":
        himmel(im, (38, 32, 62), (136, 66, 74), (244, 168, 92), 50)
        huegel(im, 47, 3.0, (96, 58, 72), 4, 60)
        for x, w, h in ((20, 24, 17), (52, 19, 13), (78, 26, 20), (226, 22, 15), (256, 27, 19)):
            ruine(im, x, 52, w, h, rng, (255, 176, 74), 0.9)
        for x, h in ((34, 44), (92, 48), (240, 40), (272, 46)):
            rauch(im, x, 42, h, rng, (46, 36, 50), 120)
        huegel(im, 54, 2.2, (58, 44, 52), 9, 44)
        boden(im, 58, ((74, 60, 50), (48, 42, 38), (112, 92, 66)), rng)
        ImageDraw.Draw(im)
    else:
        himmel(im, (98, 122, 158), (168, 184, 200), (226, 214, 192), 46)
        huegel(im, 44, 4.0, (128, 142, 150), 6, 70)
        huegel(im, 50, 3.0, (98, 116, 104), 8, 50)
        for x, w, h in ((14, 40, 27), (66, 34, 22), (196, 36, 24), (242, 42, 29)):
            ruine(im, x, 60, w, h, rng, (232, 122, 58), 0.35)
        for x, h in ((40, 40), (88, 34), (226, 38), (272, 44)):
            rauch(im, x, 46, h, rng, (92, 90, 98), 84)
        boden(im, 58, ((96, 106, 66), (66, 76, 50), (132, 124, 92)), rng)
    return im


class Leute:
    def __init__(self):
        self.models = truppen.build(), truppen.build_folk(), V.build()
        for m, _ in self.models:
            m.pack()
            m.resolve_coplanar()
        paar = lambda n: [Image.open(TEX / f"entity/troop/{n}_{p}.png").convert("RGBA") for p in "ab"]
        volk = self.models[2]
        self.coded = paar("gear"), paar("folk"), F.coded(volk[0], V.materials(), F.shadows(volk[1], [[p] for p in volk[1].pieces], F.HELD))
        self.meshes = [Mesh(m) for m, _ in self.models]
        data = json.loads((RES / "assets/kingdomsatwar/troop/troops.json").read_text())
        self.top, self.full = set(data["coversTop"]) | set(V.COVERS_TOP), set(data["coversHair"]) | set(V.COVERS_HAIR)
        self.arms = np.full((40, 20), F.KEYS.index("field"))
        self.clips = {c.name: c for c in truppen_alltag.everyday()}

    def stelle(self, st: Stage, wear: str, farbe: str, face: str, hair: str, beard: str, people: int, clip: str, bild: int, at, yaw: float, scale: float = 1.0, kopf: float = 1.0, tint=(1, 1, 1)):
        gear, folk, civil = self.models
        kleid = wear.split()
        skin, haar, eye = PEOPLE[people]
        zu, halb = any(w in self.full for w in kleid), any(w in self.top for w in kleid)
        base = ["n_neck", "face_" + face] + [w for w in kleid if w in folk[1].pieces] + (["beard_" + beard] if beard else []) + ([] if zu else ["hair_" + hair])
        hidden = F.hidden(folk[1], base) + ([f"hair_{hair}_top"] if halb and not zu else [])
        ton = farben(V.PALETTES[farbe])
        haut = dict(skin=lords.SKINS[skin], hair=lords.HAIRS[haar], eye=lords.EYES[eye])
        ps = self.clips[clip].poses()
        pose = {k: v for k, v in ps[bild % len(ps)].items() if k != "_world"}
        for mesh, pics, t, hid in ((self.meshes[0], self.coded[0], ton, F.hidden(gear[1], kleid)), (self.meshes[1], self.coded[1], haut, hidden), (self.meshes[2], self.coded[2], ton, F.hidden(civil[1], kleid))):
            st.draw(mesh, F.compose(pics, t, self.arms), None, pose=pose, at=at, yaw=yaw, scale=scale, hidden=hid, tint=tint)


ROCK = "t_bodice a_rolled n_arms n_hands b_cord s_dress l_robe"


def bild(leute: Leute, art: str) -> Image.Image:
    st = Stage(B * MAL, H * MAL, ss=2)
    grund = hintergrund(art)
    st.camera(yaw=0, pitch=3, dist=8.7, target=(0.0, 5.6, 0.0), fov=17.5)
    # Schatten unter den Füßen
    schatten = Image.new("L", (B * MAL, H * MAL), 0)
    d = ImageDraw.Draw(schatten)
    stellen = {"familie": ((-28, 6, 1.0), (-8, -3, 1.0), (7, 7, 0.66), (23, 0, 1.0), (36, 8, 0.6)), "ruinen": ((-7, 2, 1.0), (16, 6, 1.0))}[art]
    for x, z, s in stellen:
        p = st.project(np.array([[x, 24.0, z]], dtype=np.float64))[0] / 2
        r = 21 * s
        d.ellipse([p[0] - r, p[1] - r * 0.24, p[0] + r * 1.5, p[1] + r * 0.30], fill=150)
    gross = grund.resize((B * MAL, H * MAL), Image.NEAREST)
    gross = Image.composite(Image.new("RGB", gross.size, (22, 16, 18)), gross, schatten.filter(ImageFilter.GaussianBlur(3)))
    st.rgb[:] = np.asarray(gross.resize((B * MAL * 2, H * MAL * 2), Image.BILINEAR), dtype=np.float32)
    if art == "familie":
        abend = (1.06, 0.90, 0.80)
        leute.stelle(st, "t_rags a_torn n_arms n_hands b_rope l_wraps k_bundle x_bandage c_half", "erde", "m6", "short", "full", 3, "steht", 20, (-28, 6), -16, tint=abend)
        leute.stelle(st, f"{ROCK} k_bundle h_kerchief p_shawl", "stein", "f1", "long", "", 2, "geht", 12, (-8, -3), 10, tint=abend)
        leute.stelle(st, f"{ROCK} wt_doll", "moos", "f1", "tail", "", 4, "steht", 40, (7, 7), 14, scale=0.66, tint=abend)
        leute.stelle(st, "t_tunic s_tunic a_rolled n_arms n_hands b_rope l_wraps k_bundle h_hood", "flachs", "m1", "curls", "goat", 7, "steht", 70, (23, 0), 20, tint=abend)
        leute.stelle(st, "t_tunic s_tunic b_rope a_rolled n_arms n_hands l_wraps h_felt", "ocker", "f1", "curls", "", 1, "steht", 100, (36, 8), 24, scale=0.6, tint=abend)
    else:
        leute.stelle(st, "t_robe a_robe b_rope s_robe l_robe n_hands p_shawl k_keys wt_crook", "hirte", "m6", "long", "full", 6, "steht_stab", 30, (-7, 2), -14)
        leute.stelle(st, "t_tunic s_tunic b_belt a_rolled n_arms n_hands l_hose h_felt k_tools wp_hammer", "ocker", "m1", "short", "stache", 5, "werkt_hammer", 24, (16, 6), 22)
    return st.image()


def main() -> None:
    ziel = TEX / "gui/ruin"
    ziel.mkdir(parents=True, exist_ok=True)
    leute = Leute()
    for art in ("familie", "ruinen"):
        pfad = ziel / f"{art}.png"
        bild(leute, art).convert("RGB").quantize(220, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE).save(pfad, optimize=True)
        pfad.with_name(pfad.name + ".mcmeta").write_text('{\n  "texture": {\n    "blur": true,\n    "clamp": true\n  }\n}\n')
        print(pfad.name, pfad.stat().st_size)


if __name__ == "__main__":
    main()
