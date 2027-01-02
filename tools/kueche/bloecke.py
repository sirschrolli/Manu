"""
bloecke.py – die Speisen, die als Block in der Welt stehen: das Festmahl, der Käselaib und Minecrafts Kuchen (auch mit Kerze), je Stufe ein Modell.
Schreibt nach models/block/kitchen und textures/block/kitchen (der Kuchen: assets/minecraft/models/block/cake*.json).

    bloecke.py [--schau AUS.png]
"""
from __future__ import annotations

import json
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import tafel  # noqa: E402

tafel.laden()
import voxel  # noqa: E402
from anschnitt import ROSA  # noqa: E402
from form import halbraum  # noqa: E402
from speisen import *  # noqa: E402,F401,F403
from speisen import _v  # noqa: E402
from szene import Szene, stoff  # noqa: E402

ASSETS = Path(__file__).resolve().parent.parent.parent / "src/main/resources/assets"


def gewendet(m: voxel.Modell) -> voxel.Modell:
    """Um 180° gedreht: Blöcke schauen nach Norden, die Speisen im Bild nach Süden."""
    tausch = {"north": "south", "south": "north", "east": "west", "west": "east", "up": "up", "down": "down"}
    el = []
    for e in m.elemente:
        a, b = e["from"], e["to"]
        faces = {}
        for s, f in e["faces"].items():
            f = dict(f)
            if s in ("up", "down"):
                f["rotation"] = 180
            faces[tausch[s]] = f
        el.append({"from": [round(16 - b[0], 3), a[1], round(16 - b[2], 3)], "to": [round(16 - a[0], 3), b[1], round(16 - a[2], 3)], "faces": faces})
    return voxel.Modell(el, m.textur, m.voll)


def festmahl(k: int) -> Szene:
    """Ein großer Braten auf dem Brett, Brot, Käse, Trauben und Äpfel darum; {@code k} von vier Portionen sind gegessen (von rechts angeschnitten)."""
    from speisen_neu import SCHWARTE, aepfelchen
    sz, rng = Szene(), random.Random(3)
    y = brett(sz, 7.0, 7.0, 1.0, HOLZ_DUNKEL)
    for i, (x, z) in enumerate(((2.8, 10.6), (5.4, 11.2), (8.4, 11.4), (11.0, 10.8), (12.0, 7.4), (3.0, 5.6), (6.6, 4.8), (10.4, 5.0))):
        salatblatt(sz, (x, y + 0.2, z), 2.1, saat=i * 1.7)
    kreuz = lambda p, n: np.where((np.abs(np.sin((p[..., 0] + p[..., 2]) * 1.35)) < 0.2) | (np.abs(np.sin((p[..., 0] - p[..., 2]) * 1.35)) < 0.2), -3.2, (rauschen(p, 1.4, 4) - 0.5) * 1.6)
    braten_ = weich(1.4, ei((7.6, y + 2.6, 8.0), (4.6, 2.6, 2.9)), ei((5.0, y + 2.4, 8.2), (3.4, 2.3, 2.4)))
    schnitt_ = halbraum((12.0 - 2.0 * k - (0.6 if k == 0 else 0.0), 0, 8), (1.0, -0.08, -0.05))
    s = SCHWARTE.mit(muster=kreuz)
    if k > 0:
        s = s.mit(flecken=((lambda p, n: schnitt_(p) > -0.4, ROSA),))
    sz(schnitt(braten_, schnitt_), s)
    for i in range(9):
        x, z = 4.0 + (i % 5) * 1.6, 7.2 + (i // 5) * 1.9
        h = oben(sz, x, z)
        if h and x < 11.6 - 2.0 * k:
            sz(kugel((x, h, z), 0.28), stoff("#3a1c10", dunkel=0.05, hell=0.6), wichtig=2)
    sz(vereint(kapsel((2.6, y + 2.2, 8.4), (0.9, y + 2.2, 8.8), 0.62), kugel((0.8, y + 2.7, 8.6), 0.72), kugel((0.8, y + 1.8, 9.1), 0.72)), KNOCHEN)
    # vorn Trauben und Äpfel, hinten Brot und Käse
    if k < 3:
        aepfelchen(sz, (12.4, y, 12.4), 1.05)
    aepfelchen(sz, (3.0, y, 12.8), 0.95)
    if k < 2:
        aepfelchen(sz, (10.4, y, 13.2), 0.85, stoff("#b8c83e", dunkel=0.22, hell=1.0, glanz=0.8, kuehl=120))
    for i in range(12):
        sz(kugel((6.2 + (i % 4) * 0.95 + (i // 4) * 0.4, y + 0.6 + (i // 4) * 0.7, 13.0 - (i % 2) * 0.6 - (i // 4) * 0.2), 0.68), stoff("#6a2c8a", dunkel=0.12, hell=0.98, glanz=0.7, kuehl=290), wichtig=1.2)
    laib(sz, (4.6, y, 3.0), 3.2, 2.3, 1.7, KRUSTE.mit(hell=0.4, glanz=0.3), schnitte=2)
    if k < 3:
        sz(ohne(gedreht(kasten((11.0, y + 1.3, 3.2), (2.6, 1.3, 1.3), 0.15), (11, y, 3.2), y=-10), kugel((10.0, y + 1.9, 4.4), 0.55), kugel((12.0, y + 1.0, 4.2), 0.6), kugel((11.2, y + 2.6, 3.0), 0.45)), KAESE)
    return sz


def kaeselaib(k: int) -> Szene:
    """Der runde Laib (Halbmesser 7, 7 hoch), nach {@code k} Stücken gerade abgeschnitten."""
    from speisen_vorrat import KAESE as gelb
    sz = Szene()
    rinde = stoff("#c98a34", dunkel=0.2, hell=0.96, glanz=0.4, korn=0.5, zelle=1.4, kuehl=15)
    f = walze((8, 3.5, 8), 6.95, 3.5, 0.8)
    kern = walze((8, 3.5, 8), 6.45, 3.0, 0.5)
    stempel = lambda p, n: (n[..., 1] > 0.6) & (np.abs(np.hypot(p[..., 0] - 8, p[..., 2] - 8) - 4.2) < 0.34) | (n[..., 1] > 0.6) & (np.abs(np.hypot(p[..., 0] - 8, p[..., 2] - 8) - 1.6) < 0.3)
    if k == 0:
        sz(f, rinde.mit(flecken=((stempel, rinde.mit(hell=-2.0)),)))
        return sz
    x = 16 - (1, 4, 8, 12)[k]
    weg = halbraum((x, 0, 8), (1.0, 0, 0))
    l = vereint(*[kugel((x + 0.2, h, z), r) for h, z, r in ((2.2, 5.0, 0.8), (4.6, 7.4, 0.95), (1.8, 9.6, 0.7), (5.2, 11.0, 0.7), (3.4, 12.2, 0.55), (5.0, 4.2, 0.6))])
    sz(ohne(schnitt(f, weg), l), rinde.mit(flecken=((lambda p, n: kern(p) < 0.0, gelb.mit(hell=0.6)), (stempel, rinde.mit(hell=-2.0)))))
    return sz


def kuchen_block(k: int) -> Szene:
    """Minecrafts Kuchen: 14 × 8 × 14, nach {@code k} Bissen von Westen her zwei Bildpunkte je Bissen kürzer."""
    sz = tafel.ALLE["cake"].bau()
    lo, hi = sz.raum()
    if k:
        weg = halbraum((1.0 + 2 * k, 0, 8), (1.0, 0, 0))          # alles links davon
        sz = sz.geschnitten(weg)
    return sz


def schreibe(ns: str, name: str, m: voxel.Modell, extra: dict | None = None) -> None:
    t = ASSETS / "kingdomsatwar/textures/block/kitchen" / f"{name}.png"
    j = (ASSETS / "kingdomsatwar/models/block/kitchen" / f"{name}.json") if ns != "minecraft" else ASSETS / "minecraft/models/block" / f"{name}.json"
    voxel.schreibe(m, j, t, f"kingdomsatwar:block/kitchen/{name}", "minecraft:block/block", {"ambientocclusion": False} | (extra or {}))


def mit_kerze() -> dict:
    """Der Kuchen mit Kerze: dieselbe Torte, in der Mitte statt der Kirsche die Kerze (ihr Bild gibt jede Farbe selbst vor)."""
    sz = kuchen_block(0)
    bleibt = []
    for t in sz.teile:
        lo, hi = Szene([t]).raum(0.25)
        if max(hi[0] - lo[0], hi[2] - lo[2]) < 3.5 and abs(lo[0] + hi[0] - 16) < 1.5 and abs(lo[2] + hi[2] - 16) < 1.5:
            continue
        bleibt.append(t)
    m = voxel.modell(Szene(bleibt))
    voxel.schreibe(m, Path("/tmp/kuchen_mit_kerze.json"), ASSETS / "kingdomsatwar/textures/block/kitchen/candle_cake.png", "kingdomsatwar:block/kitchen/candle_cake")
    j = m.json("kingdomsatwar:block/kitchen/candle_cake", "minecraft:block/block", {"ambientocclusion": False})
    oben_ = max(e["to"][1] for e in m.elemente if e["from"][0] < 8.6 and e["to"][0] > 7.4 and e["from"][2] < 8.6 and e["to"][2] > 7.4)
    h = round(oben_, 2)
    seite = {"uv": [0, 8, 2, 14], "texture": "#candle"}
    j["elements"] = m.elemente + [
        {"from": [7, h, 7], "to": [9, h + 6, 9], "faces": {"north": seite, "south": seite, "west": seite, "east": seite, "up": {"uv": [0, 6, 2, 8], "texture": "#candle"}}},
        {"from": [7.5, h + 6, 8], "to": [8.5, h + 7, 8], "rotation": {"origin": [8, h + 6, 8], "axis": "y", "angle": 45}, "shade": False,
         "faces": {"north": {"uv": [0, 5, 1, 6], "texture": "#candle"}, "south": {"uv": [0, 5, 1, 6], "texture": "#candle"}}},
        {"from": [7.5, h + 6, 8], "to": [8.5, h + 7, 8], "rotation": {"origin": [8, h + 6, 8], "axis": "y", "angle": -45}, "shade": False,
         "faces": {"north": {"uv": [0, 5, 1, 6], "texture": "#candle"}, "south": {"uv": [0, 5, 1, 6], "texture": "#candle"}}}]
    return j


def main() -> None:
    bilder = []
    for k in range(4):
        end = "" if k == 0 else f"_eaten_{k}"
        m = gewendet(voxel.modell(festmahl(k)))
        schreibe("kingdomsatwar", "feast" + end, m)
        n = gewendet(voxel.modell(kaeselaib(k)))
        schreibe("kingdomsatwar", "cheese_wheel" + end, n)
        bilder += [m, n]
    for k in range(7):
        m = voxel.modell(kuchen_block(k))
        schreibe("minecraft", "cake" if k == 0 else f"cake_slice{k}", m)
        if k == 0:
            (ASSETS / "minecraft/models/block/template_cake_with_candle.json").write_text(json.dumps(mit_kerze(), separators=(",", ":")), encoding="utf8")
        bilder.append(m)
    print([len(b.elemente) for b in bilder])
    if "--schau" in sys.argv:
        import schau
        from PIL import Image
        B, H = 300, 240
        g = Image.new("RGB", (5 * (B + 4), 3 * (H + 4)))
        for i, m in enumerate(bilder):
            g.paste(schau.zeige(m.elemente, m.textur, groesse=(B, H), drehung=208 if i < 8 else -28, mass=15, mitte=(8, 3, 8)), ((i % 5) * (B + 4), (i // 5) * (H + 4)))
        g.save(sys.argv[sys.argv.index("--schau") + 1])


if __name__ == "__main__":
    main()
