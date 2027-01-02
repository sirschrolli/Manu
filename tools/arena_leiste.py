"""
Die Leisten der neun Arenakämpfer (Java 2.0, Große Arena) und der Lorbeerzweig für die Gunst der Menge. Alle neun haben denselben Rahmen – Bronze, hinter dem Medaillon ein Fächer aus Lorbeer, auf der
Oberkante das rot-weiße Sonnensegel, als Spitze ein Schwert –, aber jeder sein eigenes Gesicht und seine eigene Farbe.

Ansehen: ``python3 tools/arena_leiste.py AUS.png [NAME …]``, schreiben: ``python3 tools/arena_leiste.py``.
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

#: je Kämpfer: die vier Töne der Füllung (dunkel bis hell)
FARBEN = {
    "baecker": ("#4a2c10", "#a8702c", "#e6b466", "#fff0cc"), "kessel": ("#3c1a0c", "#a2502a", "#e68a54", "#ffdcb8"), "netz": ("#062a2e", "#127a7c", "#40c0b0", "#d0fff0"),
    "fuchs": ("#4a1c04", "#c25a10", "#ff9a3c", "#ffe6c0"), "eber": ("#2c120e", "#7c3024", "#c05a44", "#ffcaba"), "nord": ("#0c1e3c", "#2c62a8", "#78b4ec", "#e8f6ff"),
    "turm": ("#101c54", "#3048b8", "#f0c040", "#fff6c8"), "fecht": ("#1c0408", "#84101c", "#dc3c48", "#ffd0d0"), "loewe": ("#4a3004", "#b88410", "#ffd24a", "#fffae0"),
}
GRUND = dict(m0="#1c1008", m1="#6e4420", m2="#d89a54", acc="#ffd98a", glow="#fff6d8", deep="#120a04", laub="#7c8c2c", laub_hell="#c8cc5c", laub_dunkel="#3c4a18", gold="#e6b43c", gold_dark="#8a5a14",
             gold_light="#fff0a8", rot="#b02a2e", rot_dunkel="#6c141c", weiss="#f2ece0", weiss_dunkel="#b8ac98", stahl="#c8d0dc", stahl_dunkel="#68748a", schnur="#a88a54")
for _n, (_a, _b, _c, _d) in FARBEN.items():
    B.ELEMENTS[f"arena_{_n}"] = dict(GRUND, f0=_a, f1=_b, f2=_c, f3=_d)
    B.PHASES[f"arena_{_n}"] = (0.45,)
    B.BANNER_COLORS[f"arena_{_n}"] = dict(trim="#e6b43c", trim_dark="#6e4420", fabric=_a)


def blatt(layer: Image.Image, g: dict, x0: float, y0: float, a: float, lang: int, breit: float, gold: bool = False) -> None:
    """Ein Lorbeerblatt: in der Mitte die Rippe, eine Hälfte heller."""
    lp = layer.load()
    dx, dy = math.cos(a), math.sin(a)
    hell, mitte, dunkel = (g["gold_light"], g["gold"], g["gold_dark"]) if gold else (g["laub_hell"], g["laub"], g["laub_dunkel"])
    for k in range(lang):
        t = k / max(1, lang - 1)
        halb = breit * math.sin(math.pi * min(1.0, 0.10 + t * 0.9)) ** 0.8
        for o in range(-int(halb + 1), int(halb + 1) + 1):
            if abs(o) <= halb + 0.25:
                put(lp, layer, int(round(x0 + dx * k - dy * o)), int(round(y0 + dy * k + dx * o)), dunkel if o == 0 else hell if o < 0 else mitte)


def deco(img: Image.Image, pal: dict) -> None:
    g = {k: c(pal, k) for k in pal}
    oben, unten = BAR_Y - 3, BAR_Y + BAR_H + 2
    hinten = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    for k in range(15):                                                                           # der Kranz hinter dem Medaillon, unten offen
        a = math.radians(-236 + k * 20.9)
        for s in (-1, 1):
            blatt(hinten, g, EMB_X + math.cos(a) * 12, EMB_Y + math.sin(a) * 12, a + s * 0.42, 8 if (k + s) % 2 else 7, 1.5, k in (3, 7, 11))
    B._outline(hinten, OUTLINE)
    img.alpha_composite(hinten)
    segel = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)                                          # das Sonnensegel: Bogen an Bogen, rot und weiß
    sp = segel.load()
    bogen = 14
    for x in range(BAR_X + 4, BAR_X + BAR_W - 4):
        i, r = divmod(x - BAR_X - 4, bogen)
        u = (r + 0.5) / bogen * 2 - 1
        tief = 3.2 * (1 - u * u)
        for k in range(int(round(2 + tief))):
            rot = i % 2 == 0
            rand = k >= int(round(2 + tief)) - 1
            put(sp, segel, x, oben - 6 + k, (g["rot_dunkel"] if rand else g["rot"]) if rot else (g["weiss_dunkel"] if rand else g["weiss"]))
        if r == 0:                                                                               # die Masten mit Kugel
            for k in range(-2, 6):
                put(sp, segel, x, oben - 6 + k, g["gold_dark"] if k >= 0 else g["gold_light"])
    B._outline(segel, OUTLINE)
    img.alpha_composite(segel)
    zweige = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)                                          # unter der Leiste zwei Zweige, die aufeinander zulaufen
    mitte = BAR_X + BAR_W // 2
    for s in (-1, 1):
        for k in range(9):
            x = mitte + s * (8 + k * 8)
            blatt(zweige, g, x, unten + 2, math.pi / 2 - s * 1.05 if s < 0 else math.pi / 2 + 1.05, 6, 1.1, k % 4 == 0)
            zp = zweige.load()
            for j in range(8):
                put(zp, zweige, x + s * j, unten + 1, g["schnur"])
    zp = zweige.load()
    for j in range(-3, 4):
        for k in range(4 - abs(j) // 2):
            put(zp, zweige, mitte + j, unten + 1 + k, g["rot"] if k else g["rot_dunkel"])
    B._outline(zweige, OUTLINE)
    img.alpha_composite(zweige)
    schwert = Image.new("RGBA", (FRAME_W, FRAME_H), CLEAR)
    dp = schwert.load()
    my = BAR_Y + BAR_H // 2
    for k in range(7):
        h = 2 if k < 4 else 1 if k < 6 else 0
        for o in range(-h, h + 1):
            put(dp, schwert, 234 + k, my + o, g["weiss"] if o < 0 else g["stahl"] if o == 0 else g["stahl_dunkel"])
    for o in range(-6, 7):
        put(dp, schwert, 232, my + o, g["gold"] if abs(o) < 5 else g["gold_dark"])
        put(dp, schwert, 233, my + o, g["gold_light"] if o < 0 else g["gold_dark"])
    put(dp, schwert, 232, my, g["rot"])
    put(dp, schwert, 233, my, g["rot"])
    B._outline(schwert, OUTLINE)
    img.alpha_composite(schwert)


def nieten(img: Image.Image, pal: dict) -> None:
    g = {k: c(pal, k) for k in pal}
    px = img.load()
    for x in range(BAR_X + 6, BAR_X + BAR_W - 2, 22):
        if abs(x - (BAR_X + BAR_W // 2)) < 7:
            continue
        for y in (BAR_Y - 2, BAR_Y + BAR_H + 1):
            put(px, img, x - 1, y, g["gold_dark"])
            put(px, img, x, y, g["gold_light"])
            put(px, img, x + 1, y, g["gold"])


_fuellung = B.fill_value


def fuellung(element: str, x: int, y: int) -> float:
    """Wie poliertes Blech: schräge Glanzlichter, in der Mitte ein heller Grat."""
    if not element.startswith("arena_"):
        return _fuellung(element, x, y)
    s = (x - y * 1.3) % 16.0
    if abs(y - (BAR_H - 1) / 2) < 0.6:
        return 0.90
    return 0.40 + 0.20 * math.cos(math.tau * s / 16.0) + 0.10 * math.sin(math.tau * x / 64.0) + (0.22 if s < 2.0 else 0.0) - 0.06 * abs(y - 4)


def gesichter(namen: list[str]) -> dict:
    """Die Köpfe aus dem Spiel, jeder in seinen Farben."""
    from tools.entitygen.rulers import lords, truppen, truppen_arena as A, truppen_farben as F, truppen_moves as M
    from tools.entitygen.stage import Mesh, Stage
    import json
    gear, folk, own = truppen.build(), truppen.build_folk(), A.build()
    for m, _ in (gear, folk, own):
        m.pack()
        m.resolve_coplanar()
    paar = lambda n: [Image.open(ASSETS / f"textures/entity/troop/{n}_{p}.png").convert("RGBA") for p in "ab"]  # noqa: E731
    arms = np.full((40, 20), F.KEYS.index("field"))
    ton = lambda n: lords.DYES.get(n) or F.CLOTHS[n]  # noqa: E731
    leute = json.loads((ASSETS / "troop/troops.json").read_text())["people"]
    netze = [Mesh(m) for m, _ in (gear, folk, own)]
    out = {}
    for n in namen:
        p, f = A.PALETTES[n], A.FIGHTERS[n]
        farben = dict(field=ton(p["field"]), charge=ton(p["charge"]), border=ton(p["border"]), trim=lords.TRIMS[p["trim"]], steel=lords.STEELS[p["steel"]], leather=lords.LEATHERS[p["leather"]],
                      hide=lords.LEATHERS[p["hide"]], fur=lords.FURS[p["fur"]], cloth=F.CLOTHS.get(p["cloth"]) or ton(p["cloth"]), gem=lords.GEMS[p["gem"]])
        haut, haar, auge = leute[f["people"]]
        wear = [x for x in f["wear"].split() if not x.startswith("wp_")]
        base = ["n_neck", "face_" + f["face"]] + [x for x in wear if x in ("n_hands", "n_arms", "n_chest")] + (["beard_" + f["beard"]] if f["beard"] else []) + f["scars"].split()
        if not any(x in truppen.COVERS_HAIR + A.COVERS_HAIR for x in wear):
            base.append("hair_" + f["hair"])
        teile = ((netze[0], F.compose(paar("gear"), farben, arms), F.hidden(gear[1], wear)),
                 (netze[1], F.compose(paar("folk"), dict(skin=lords.SKINS[haut], hair=lords.HAIRS[haar], eye=lords.EYES[auge]), arms), F.hidden(folk[1], base)),
                 (netze[2], F.compose(paar("arena"), farben, arms), F.hidden(own[1], wear)))
        pose = {k: v for k, v in {x.name: x for x in M.SETS[f["moves"]]()}["steht"].poses()[6].items() if k != "_world"}

        def bild(himmel):
            st = Stage(448, 448, sky=(himmel, himmel))
            hoch = {"turm": -7.0, "kessel": -5.2, "loewe": -4.6, "baecker": -5.0}.get(n, -4.4)
            st.camera(yaw=332, pitch=3, dist={"turm": 2.3, "loewe": 1.75, "eber": 1.7, "fuchs": 1.7}.get(n, 1.55), target=(0.0, hoch, -1.0), fov=38)
            for mesh, tex, weg in teile:
                st.draw(mesh, tex, None, pose=pose, hidden=weg)
            return np.asarray(st.image().convert("RGB").resize((448, 448))).astype(int)
        a, b = bild((255, 0, 255)), bild((0, 255, 0))
        frei = np.abs(a - b).sum(axis=2) > 24
        out[f"arena_{n}"] = B._round_portrait(Image.fromarray(np.dstack((a, np.where(frei, 0, 255))).astype(np.uint8), "RGBA"), 1.5)
    return out


def zweig() -> Image.Image:
    """Der Lorbeerzweig für die Gunst der Menge: 122 × 16, dreimal untereinander – welk, vergoldet, und nur der Glanz."""
    bild = Image.new("RGBA", (128, 64), CLEAR)
    toene = [dict(laub_hell="#6a6450", laub="#4c4838", laub_dunkel="#2c2a20", schnur="#3c382c", band="#5a3030", band_d="#3c2020"),
             dict(laub_hell="#fff0a8", laub="#e8b43c", laub_dunkel="#94601a", schnur="#a8742a", band="#d03038", band_d="#8a1a24")]
    for zeile, t in enumerate(toene):
        lage = Image.new("RGBA", (128, 16), CLEAR)
        f = {k: tuple(int(v[i:i + 2], 16) for i in (1, 3, 5)) + (255,) for k, v in t.items()}
        ton = dict(h=f["laub_hell"], m=f["laub"], d=f["laub_dunkel"])
        lp = lage.load()

        def setze(x, y, farbe):
            if 0 <= x < 128 and 0 <= y < 16:
                lp[x, y] = farbe
        for s in (-1, 1):
            px = lambda x: 61 + s * x - (s < 0)  # noqa: E731
            for x in range(6, 55):
                setze(px(x), 7, f["schnur"])
            for k in range(6):                                                                    # Blatt um Blatt, oben und unten versetzt
                for j, reihe in enumerate((".....hh", "...hhmm", ".hhmmmd", "hmmmdd.", "mdd....")):
                    for i, z in enumerate(reihe):
                        if z != ".":
                            setze(px(7 + 8 * k + i), 2 + j, ton[z])
                            setze(px(11 + 8 * k + i) if k < 5 or i < 4 else -1, 12 - j, ton[{"h": "m", "m": "m" if j else "d", "d": "d"}[z]])
            for j, reihe in enumerate((".hhm.", "hmmmd", ".ddd.")):                                # an der Spitze eines geradeaus
                for i, z in enumerate(reihe):
                    if z != ".":
                        setze(px(54 + i), 6 + j, ton[z])
        for j in range(-4, 5):                                                                    # in der Mitte das Band
            for k in range(-3 + abs(j) // 2, 4 - abs(j) // 2):
                if 0 <= 61 + j < 128:
                    lp[61 + j, 7 + k] = f["band_d"] if abs(j) > 2 or k > 1 else f["band"]
        for j, k in ((-5, 4), (-6, 5), (-6, 6), (-7, 7), (5, 4), (6, 5), (6, 6), (7, 7)):
            lp[61 + j, 7 + k] = f["band_d"]
        fest = lage.copy()
        B._outline(lage, (16, 10, 4, 255))
        bild.alpha_composite(lage, (0, zeile * 16))
        if zeile == 1:
            hell = np.asarray(fest).copy()
            hell[..., :3] = 255
            hell[..., 3] = (hell[..., 3] > 0) * 190
            bild.alpha_composite(Image.fromarray(hell, "RGBA"), (0, 32))
    return bild


def main() -> None:
    namen = [a for a in sys.argv[1:] if a in FARBEN] or list(FARBEN)
    for n in FARBEN:
        B.DECOS[f"arena_{n}"] = deco
        B.POST[f"arena_{n}"] = nieten
    B.fill_value = fuellung
    koepfe = gesichter(namen)
    alt = B.portrait
    B.portrait = lambda element: koepfe[element] if element in koepfe else alt(element)
    if len(sys.argv) > 1 and sys.argv[1].endswith(".png"):
        B.preview(sys.argv[1], [f"arena_{n}" for n in namen])
        z = zweig()
        z.resize((128 * 5, 64 * 5), Image.NEAREST).save(sys.argv[1].replace(".png", "_zweig.png"))
        return
    for n in namen:
        B.bossbar(f"arena_{n}").save(ASSETS / f"textures/gui/boss_bar/arena_{n}.png")
    (ASSETS / "textures/gui/arena").mkdir(parents=True, exist_ok=True)
    zweig().save(ASSETS / "textures/gui/arena/gunst.png")
    print("geschrieben:", len(namen))


if __name__ == "__main__":
    main()
