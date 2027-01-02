"""
Der Bossbalken der Elster (Java 2.0, Vorschau 34): schwarzes Eisen mit Silber und Blau; hinter dem Medaillon ein Fächer aus Elsternfedern, auf der Oberkante zwei Elstern, unter der Leiste
Münzen, Schlüssel und Ringe an Schnüren, als Spitze ihr Dolch. Die Füllung schimmert blau wie eine Schwinge.

Ansehen: ``python3 tools/elster_leiste.py AUS.png``, schreiben: ``python3 tools/elster_leiste.py``.
"""
from __future__ import annotations

import math
import sys
from pathlib import Path

import numpy as np
from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
sys.dont_write_bytecode = True

import bossbar_textures as B  # noqa: E402
from bossbar_textures import BAR_H, BAR_W, BAR_X, BAR_Y, CLEAR, EMB_X, EMB_Y, FRAME_H, FRAME_W, OUTLINE, c, put  # noqa: E402

ASSETS = Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar"

B.ELEMENTS["magpie"] = dict(m0="#0b0d14", m1="#343b4c", m2="#b4bfd0", acc="#8fc4ff", glow="#f2f8ff", deep="#070a14",
                            f0="#0a1636", f1="#1d459c", f2="#4f97e6", f3="#eaf6ff",
                            schwarz="#171a24", schwarz_hell="#3c4560", blau="#2f62c8", blau_hell="#63b8e8", weiss="#eef2f8", weiss_dunkel="#a9b3c6",
                            gold="#e6b43c", gold_dark="#8a5a14", gold_light="#fff0a8", silber="#c3cede", silber_dunkel="#66728a", bronze="#b06c38", bronze_dunkel="#5c3014", schnur="#b89a68",
                            schnabel="#4a5064", auge="#f4f8ff", stein="#2f7cf0", stein_hell="#b8dcff")
B.PHASES["magpie"] = (0.5,)
B.BANNER_COLORS["magpie"] = dict(trim="#c3cede", trim_dark="#4c5870", fabric="#0e1220")


def feder(layer: Image.Image, g: dict, x0: float, y0: float, a: float, lang: int, breit: float) -> None:
    """Eine Schwungfeder: schwarz, in der Mitte weiß, an der Spitze blaugrün schimmernd."""
    lp = layer.load()
    dx, dy = math.cos(a), math.sin(a)
    for k in range(lang):
        t = k / max(1, lang - 1)
        halb = breit * math.sin(math.pi * min(1.0, 0.12 + t * 0.94)) ** 0.5
        for o in range(-int(halb + 1), int(halb + 1) + 1):
            if abs(o) > halb + 0.3:
                continue
            x, y = x0 + dx * k - dy * o, y0 + dy * k + dx * o
            if o == 0:
                farbe = g["silber_dunkel"]
            elif 0.22 < t < 0.62 and o < 0:
                farbe = g["weiss"] if o > -halb + 0.5 else g["weiss_dunkel"]
            elif t > 0.66:
                farbe = g["blau_hell"] if o < 0 else g["blau"]
            else:
                farbe = g["schwarz_hell"] if o < 0 else g["schwarz"]
            put(lp, layer, int(round(x)), int(round(y)), farbe)


VOGEL = """
.....kkk........
....kwkkk.......
.sskkkkkkk......
...kkkkwwwk.....
....kkwwbbbk....
.....kwwbbhbk...
......wwkbbhbkk.
.......w.kkkbbhb
........f...kkbb
"""


def vogel(layer: Image.Image, g: dict, x: int, y: int, links: bool) -> None:
    lp = layer.load()
    farben = {"k": g["schwarz"], "w": g["weiss"], "s": g["schnabel"], "b": g["blau"], "h": g["blau_hell"], "f": g["silber_dunkel"]}
    for j, zeile in enumerate(VOGEL.strip("\n").split("\n")):
        for i, z in enumerate(zeile):
            if z != ".":
                put(lp, layer, x + (i if links else 15 - i), y + j, farben[z] if (i, j) != (5, 1) else g["auge"])


def tand(layer: Image.Image, g: dict, x: int, y: int, lang: int, art: int) -> None:
    """An einer Schnur: eine Münze, ein Schlüssel, ein Ring mit Stein."""
    lp = layer.load()
    for k in range(lang):
        put(lp, layer, x, y + k, g["schnur"])
    y += lang
    if art == 0:
        for j in range(-2, 3):
            for i in range(-2, 3):
                if i * i + j * j <= 5:
                    put(lp, layer, x + i, y + 2 + j, g["gold_light"] if i + j < -1 else g["gold_dark"] if i + j > 1 else g["gold"])
    elif art == 1:
        for i, j in ((-1, 0), (0, 0), (1, 0), (-1, 1), (1, 1), (-1, 2), (0, 2), (1, 2), (0, 3), (0, 4), (0, 5), (1, 5), (0, 6), (1, 6)):
            put(lp, layer, x + i, y + j, g["silber"] if i <= 0 else g["silber_dunkel"])
    else:
        for i, j in ((-1, 0), (0, 0), (1, 0), (-2, 1), (2, 1), (-2, 2), (2, 2), (-1, 3), (0, 3), (1, 3)):
            put(lp, layer, x + i, y + j, g["gold"] if j < 3 else g["gold_dark"])
        put(lp, layer, x, y + 4, g["stein"])
        put(lp, layer, x, y + 3, g["stein_hell"])


def deco(img: Image.Image, pal: dict) -> None:
    g = {k: c(pal, k) for k in pal}
    oben, unten = BAR_Y - 3, BAR_Y + BAR_H + 2
    hinten = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    for k in range(13):                                                                           # der Fächer hinter dem Medaillon
        a = math.radians(-205 + k * 19)
        feder(hinten, g, EMB_X + math.cos(a) * 11, EMB_Y + math.sin(a) * 11, a, 11 if k % 2 else 9, 1.9)
    B._outline(hinten, OUTLINE)
    img.alpha_composite(hinten)
    schnuere = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)                                       # was unter der Leiste hängt
    for k, x in enumerate(range(BAR_X + 10, BAR_X + BAR_W - 8, 17)):
        tand(schnuere, g, x + (k * 5) % 4, unten + 1, 1 + (k * 7) % 4, (k * 2 + k // 3) % 3)
    B._outline(schnuere, OUTLINE)
    img.alpha_composite(schnuere)
    voegel = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    vogel(voegel, g, BAR_X + 34, oben - 8, True)
    vogel(voegel, g, BAR_X + 132, oben - 8, False)
    for x in (BAR_X + 12, BAR_X + 64, BAR_X + 116, BAR_X + 164):                                   # zwischen ihnen einzelne Federn
        feder(voegel, g, x, oben - 1, math.radians(-150 if x < BAR_X + 90 else -30), 11, 1.3)
    B._outline(voegel, OUTLINE)
    img.alpha_composite(voegel)
    # die Spitze: ihr Dolch
    dolch = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    dp = dolch.load()
    my = BAR_Y + BAR_H // 2
    for k in range(6):
        h = 2 if k < 2 else 1 if k < 4 else 0
        for o in range(-h, h + 1):
            put(dp, dolch, 234 + k, my + o, g["weiss"] if o < 0 else g["silber"] if o == 0 else g["silber_dunkel"])
    for o in range(-6, 7):
        put(dp, dolch, 232, my + o, g["gold"] if abs(o) < 5 else g["gold_dark"])
        put(dp, dolch, 233, my + o, g["gold_light"] if o < 0 else g["gold_dark"])
    put(dp, dolch, 232, my, g["stein_hell"])
    put(dp, dolch, 233, my, g["stein"])
    B._outline(dolch, OUTLINE)
    img.alpha_composite(dolch)


def nieten(img: Image.Image, pal: dict) -> None:
    """Statt der Nieten kleine blaue Steine in Silber."""
    g = {k: c(pal, k) for k in pal}
    px = img.load()
    for x in range(BAR_X + 6, BAR_X + BAR_W - 2, 22):
        if abs(x - (BAR_X + BAR_W // 2)) < 7:
            continue
        for y in (BAR_Y - 2, BAR_Y + BAR_H + 1):
            put(px, img, x - 1, y, g["silber_dunkel"])
            put(px, img, x, y, g["stein_hell"])
            put(px, img, x + 1, y, g["stein"])


_fuellung = B.fill_value


def fuellung(element: str, x: int, y: int) -> float:
    """Wie eine Schwinge: schräge Fahnen, zwischen ihnen dunkle Spalten, und ein Schimmer, der hindurchläuft."""
    if element != "magpie":
        return _fuellung(element, x, y)
    s = (x + abs(y - (BAR_H - 1) / 2) * 1.6) % 8.0
    schimmer = 0.5 + 0.5 * math.sin(math.tau * x / 64.0 + y * 0.35)
    if s < 1.0:
        return 0.16
    if abs(y - (BAR_H - 1) / 2) < 0.6:
        return 0.94
    return 0.38 + 0.34 * schimmer + (0.14 if s < 2.4 else 0.0)


def bildnis() -> Image.Image:
    """Ihr Kopf mit der Schnabelmaske, in ihren Farben."""
    from tools.entitygen.geometry import Model
    from tools.entitygen.rulers import lords, truppen, truppen_diebe as D, truppen_farben as F, truppen_moves as M, truppen_raeuber as E
    from tools.entitygen.rulers.rig import skeleton
    from tools.entitygen.stage import Mesh, Stage
    eigen = Model("thief", 512, 512)
    eigen.tex_res = 2
    skeleton(eigen)
    kit = truppen.Kit(eigen)
    E.hang(kit)
    gear, folk = truppen.build(), truppen.build_folk()
    for m in (gear[0], folk[0], eigen):
        m.pack()
        m.resolve_coplanar()
    mats = E.materials()
    mats.update(D.materials())
    paar = lambda n: [Image.open(ASSETS / f"textures/entity/troop/{n}_{p}.png").convert("RGBA") for p in "ab"]  # noqa: E731
    po = F.coded(eigen, mats, F.shadows(kit, [[p] for p in kit.pieces], F.HELD))
    arms = np.full((40, 20), F.KEYS.index("field"))
    ton = lambda n: lords.DYES.get(n) or F.CLOTHS[n]  # noqa: E731
    p = {**E.PALETTES, **D.PALETTES}["elster"]
    farben = dict(field=ton(p["field"]), charge=ton(p["charge"]), border=ton(p["border"]), trim=lords.TRIMS[p["trim"]], steel=lords.STEELS[p["steel"]], leather=lords.LEATHERS[p["leather"]],
                  hide=lords.LEATHERS[p["hide"]], fur=lords.FURS[p["fur"]], cloth=F.CLOTHS.get(p["cloth"]) or ton(p["cloth"]), gem=lords.GEMS[p["gem"]])
    leute = dict(skin=lords.SKINS["fair"], hair=lords.HAIRS["black"], eye=lords.EYES["grey"])
    roles = {**E.ROLES, **D.ROLES}
    E.ROLES = roles
    wear = E.dress("magpie", 0)
    teile = ((Mesh(gear[0]), F.compose(paar("gear"), farben, arms), F.hidden(gear[1], wear)),
             (Mesh(folk[0]), F.compose(paar("folk"), leute, arms), F.hidden(folk[1], ["n_neck", "face_f1"])),
             (Mesh(eigen), F.compose(po, farben, arms), F.hidden(kit, wear)))
    pose = {k: v for k, v in {x.name: x for x in M.SETS["dieb"]()}["wartet"].poses()[6].items() if k != "_world"}

    def bild(himmel):
        st = Stage(448, 448, sky=(himmel, himmel))
        st.camera(yaw=332, pitch=3, dist=1.5, target=(0.0, -4.0, -1.0), fov=38)                   # (die Mitte des Kopfs liegt über dem Hals: y zählt nach unten)
        for mesh, tex, weg in teile:
            st.draw(mesh, tex, None, pose=pose, hidden=weg)
        return np.asarray(st.image().convert("RGB").resize((448, 448))).astype(int)
    a, b = bild((255, 0, 255)), bild((0, 255, 0))
    frei = np.abs(a - b).sum(axis=2) > 24
    im = np.dstack((a, np.where(frei, 0, 255))).astype(np.uint8)
    return B._round_portrait(Image.fromarray(im, "RGBA"), 1.55)


def main() -> None:
    B.DECOS["magpie"] = deco
    B.POST["magpie"] = nieten
    B.fill_value = fuellung
    gesicht = bildnis()
    alt = B.portrait
    B.portrait = lambda element: gesicht if element == "magpie" else alt(element)
    if len(sys.argv) > 1:
        B.preview(sys.argv[1], ["magpie"])
    else:
        B.bossbar("magpie").save(ASSETS / "textures/gui/boss_bar/magpie.png")


if __name__ == "__main__":
    main()
