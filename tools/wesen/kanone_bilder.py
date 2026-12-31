"""
Die Bilder fürs Inventar (Kanone, Kanonenkugel, Pulverfass) und die 3D-Modelle für die Hand (Kugel, Fass), aus denselben Formen wie die Wesen (2.0, Teil 10).

    python3 kanone_bilder.py [--schau AUS.png]
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "kueche"))
from PIL import Image  # noqa: E402

import bild  # noqa: E402
import voxel  # noqa: E402
from form import geschoben  # noqa: E402
from kanone import DINGE  # noqa: E402
from szene import Szene, Teil  # noqa: E402

ASSETS = Path(__file__).resolve().parents[2] / "src/main/resources/assets/kingdomsatwar"

#: wie man sie hält: (Drehung, Verschiebung, Größe)
HALTEN = {
    "cannonball": {
        "thirdperson_righthand": ((0, 0, 0), (0, 2.5, 1.0), 0.9), "thirdperson_lefthand": ((0, 0, 0), (0, 2.5, 1.0), 0.9),
        "firstperson_righthand": ((0, 25, 0), (0.4, 3.4, 0.4), 0.58), "firstperson_lefthand": ((0, 25, 0), (0.4, 3.4, 0.4), 0.58),
        "ground": ((0, 0, 0), (0, 3, 0), 0.9), "fixed": ((0, 0, 0), (0, 0, 0), 1.3), "head": ((0, 0, 0), (0, 13, 0), 1.2), "gui": ((30, 225, 0), (0, 0, 0), 1.6)},
    "powder_keg": {
        "thirdperson_righthand": ((75, 45, 0), (0, 2.5, 0), 0.42), "thirdperson_lefthand": ((75, 45, 0), (0, 2.5, 0), 0.42),
        "firstperson_righthand": ((0, 45, 0), (0, 1.5, 0), 0.42), "firstperson_lefthand": ((0, 225, 0), (0, 1.5, 0), 0.42),
        "ground": ((0, 0, 0), (0, 3, 0), 0.4), "fixed": ((0, 0, 0), (0, 0, 0), 0.6), "head": ((0, 0, 0), (0, 13, 0), 0.9), "gui": ((30, 225, 0), (0, 0, 0), 0.62)},
}


def szene(name: str, ohne=(), hoch: float = 0.0) -> Szene:
    """Alle Knochen zusammen, in der Mitte eines Blocks."""
    w, _ = DINGE[name]()
    sz = Szene()
    for n, b in w.knochen.items():
        if n in ohne:
            continue
        for t in b.szene.teile:
            sz.teile.append(Teil(geschoben(t.form, (8.0, hoch, 8.0)), _stoff(t.stoff, hoch), t.wichtig, t.kontur, t.geschirr))
    return sz


def _stoff(s, hoch):
    """Muster und Flecken rechnen in den Maßen des Wesens."""
    weg = (8.0, hoch, 8.0)
    muster = None if s.muster is None else (lambda p, n, m=s.muster: m(p - weg, n))
    return s.mit(muster=muster, flecken=tuple(((lambda p, n, m=m: m(p - weg, n)), _stoff(x, hoch)) for m, x in s.flecken))


def main() -> None:
    bilder = {"cannon": bild.zeichne(szene("kanone", ("lunte",)), neigung=12, drehung=-78),
              "cannonball": bild.zeichne(szene("kanonenkugel", hoch=5.0), neigung=30, drehung=20),
              "powder_keg": bild.zeichne(szene("pulverfass", ("glut",)), neigung=24, drehung=24)}
    for n, b in bilder.items():
        b.save(ASSETS / f"textures/item/{n}.png")
    modelle = {"cannonball": voxel.modell(szene("kanonenkugel", hoch=5.0)), "powder_keg": voxel.modell(szene("pulverfass", ("glut",)))}
    for n, m in modelle.items():
        display = {k: {"rotation": list(r), "translation": list(t), "scale": [s, s, s]} for k, (r, t, s) in HALTEN[n].items()}
        j = ASSETS / f"models/item/siege/{n}.json"
        t = ASSETS / f"textures/item/siege/{n}.png"
        j.parent.mkdir(parents=True, exist_ok=True)
        t.parent.mkdir(parents=True, exist_ok=True)
        voxel.schreibe(m, j, t, f"kingdomsatwar:item/siege/{n}", "minecraft:block/block", {"display": display, "gui_light": "side"})
        print(n, len(m.elemente), "Quader", m.textur.size)
    if "--schau" in sys.argv:
        import schau
        g = Image.new("RGB", (3 * 264 + 2 * 304, 300), (139, 139, 139))
        for i, b in enumerate(bilder.values()):
            x = b.resize((256, 256), Image.NEAREST)
            g.paste(x, (i * 264 + 4, 20), x)
        for i, m in enumerate(modelle.values()):
            g.paste(schau.zeige(m.elemente, m.textur, groesse=(300, 300), drehung=30, neigung=20, mass=14, mitte=(8, 7, 8)), (3 * 264 + i * 304, 0))
        g.save(sys.argv[sys.argv.index("--schau") + 1])


if __name__ == "__main__":
    main()
