"""
bauen.py – macht aus der Tafel Bilder und Modelle.

    bauen.py bogen AUS.png [NAME…]     Bilder fürs Inventar, groß nebeneinander (ohne Namen: alle, die noch keinen fertigen Stand haben)
    bauen.py modelle AUS.png [NAME…]   die 3D-Modelle
    bauen.py setzen [NAME…]            schreibt Bilder, Texturen und Modelle ins Projekt
"""
from __future__ import annotations

import json
import os
import sys
import time
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

os.environ.setdefault("OMP_NUM_THREADS", "1")
sys.path.insert(0, str(Path(__file__).resolve().parent))
import numpy as np  # noqa: E402
from PIL import Image, ImageDraw, ImageFont  # noqa: E402

import tafel  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets"


def ein_bild(name: str):
    import bild
    e = tafel.laden()[name]
    t = time.time()
    try:
        return name, bild.zeichne(e.bau(), neigung=e.neigung, drehung=e.drehung, kontrast=e.kontrast), time.time() - t
    except Exception as x:  # noqa: BLE001
        import traceback
        return name, traceback.format_exc()[-700:], time.time() - t


def ein_modell(name: str):
    import voxel
    e = tafel.laden()[name]
    t = time.time()
    try:
        return name, voxel.modell(e.bau()), time.time() - t
    except Exception as x:  # noqa: BLE001
        import traceback
        return name, traceback.format_exc()[-700:], time.time() - t


def ein_satz(name: str):
    """Alles, was ins Projekt kommt: das Bild, das Modell, die angeschnittenen Modelle, wie man es hält."""
    import anschnitt
    import bild
    import halten
    import voxel
    e = tafel.laden()[name]
    t = time.time()
    try:
        b = bild.zeichne(e.bau(), neigung=e.neigung, drehung=e.drehung, kontrast=e.kontrast)
        m = voxel.modell(e.bau())
        d = halten.display(e.halt, m)
        teile = [voxel.modell(anschnitt.angeschnitten(name, e.bau(), k, e.stufen)) for k in range(1, e.stufen)]
        return name, (b, m, d, teile), time.time() - t
    except Exception as x:  # noqa: BLE001
        import traceback
        return name, traceback.format_exc()[-900:], time.time() - t


def alle(f, namen):
    with ProcessPoolExecutor(2) as p:
        for name, was, dauer in p.map(f, namen, chunksize=4):
            if isinstance(was, str):
                print("FEHLER", name, was, flush=True)
                continue
            yield name, was, dauer


def bogen(aus: str, namen, spalten: int = 8, f: int = 5) -> None:
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 12)
    z = 32 * f
    b = list(alle(ein_bild, namen))
    m = Image.new("RGB", (spalten * (z + 6) + 6, ((len(b) + spalten - 1) // spalten) * (z + 20) + 6), (139, 139, 139))
    d = ImageDraw.Draw(m)
    for i, (n, x, _) in enumerate(b):
        g = x.resize((z, z), Image.NEAREST)
        px, py = 6 + (i % spalten) * (z + 6), 4 + (i // spalten) * (z + 20)
        m.paste(g, (px, py), g)
        d.text((px + 2, py + z + 2), n, font=font, fill=(20, 20, 20))
    m.save(aus)
    print(m.size, len(b), "langsam:", [(n, round(t, 1)) for n, _, t in sorted(b, key=lambda e: -e[2])[:4]])


def modelle(aus: str, namen, spalten: int = 8, B: int = 220, H: int = 190) -> None:
    import schau
    b = []
    for n, m, t in alle(ein_modell, namen):
        hoch = max(e["to"][1] for e in m.elemente)
        breit = max(max(abs(e["from"][0] - 8), abs(e["to"][0] - 8), abs(e["from"][2] - 8), abs(e["to"][2] - 8)) for e in m.elemente)
        b.append((n, len(m.elemente), m.textur.size, schau.zeige(m.elemente, m.textur, groesse=(B, H), mass=B / 24.0 * min(1.25, 7.4 / max(breit, hoch * 0.75)) * 1.35, mitte=(8, hoch * 0.42, 8))))
    m = Image.new("RGB", (spalten * (B + 4) + 4, ((len(b) + spalten - 1) // spalten) * (H + 4) + 4), (40, 34, 30))
    d = ImageDraw.Draw(m)
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 13)
    for i, (n, q, s, x) in enumerate(b):
        px, py = 4 + (i % spalten) * (B + 4), 4 + (i // spalten) * (H + 4)
        m.paste(x, (px, py))
        d.text((px + 6, py + 4), f"{n} {q}", font=font, fill=(230, 220, 200))
    m.save(aus)
    print(m.size, "Flächen im Mittel", round(np.mean([q for _, q, _, _ in b])), "höchstens", max((q, n) for n, q, _, _ in b))


def stuecke(aus: str, namen, B: int = 220, H: int = 190) -> None:
    """Zur Ansicht: jede teilbare Speise ganz und nach jedem Stück."""
    import schau
    zeilen = []
    for n, (b, m, d, teile), _ in alle(ein_satz, namen):
        hoch = max(e["to"][1] for e in m.elemente)
        breit = max(max(abs(e["from"][0] - 8), abs(e["to"][0] - 8), abs(e["from"][2] - 8), abs(e["to"][2] - 8)) for e in m.elemente)
        mass = B / 24.0 * min(1.25, 7.4 / max(breit, hoch * 0.75)) * 1.35
        zeilen.append((n, [schau.zeige(x.elemente, x.textur, groesse=(B, H), mass=mass, mitte=(8, hoch * 0.42, 8)) for x in [m] + teile]))
    m = Image.new("RGB", (2 * (4 * (B + 4) + 8), ((len(zeilen) + 1) // 2) * (H + 4)), (40, 34, 30))
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 13)
    for i, (n, x) in enumerate(zeilen):
        for k, y in enumerate(x):
            m.paste(y, ((i % 2) * (4 * (B + 4) + 8) + k * (B + 4), (i // 2) * (H + 4)))
        ImageDraw.Draw(m).text(((i % 2) * (4 * (B + 4) + 8) + 6, (i // 2) * (H + 4) + 4), n, font=font, fill=(230, 220, 200))
    m.save(aus)
    print(m.size, len(zeilen))


HALT = {"teller": "PLATE", "schuessel": "BOWL", "brett": "BOARD", "pfanne": "PAN", "laib": "LOAF", "krug": "MUG", "flasche": "BOTTLE", "glas": "JAR", "spiess": "SKEWER", "lolli": "LOLLY", "frucht": "FRUIT"}
#: liegt es am Boden, zeigt es nur sein Bild (davon liegt nach der Ernte viel herum)
BODEN_FLACH = {"frucht"}
TABELLE = ROOT / "src/main/java/io/github/sirschrolli/kingdomsatwar/kitchen/ServedTable.java"


def tabelle() -> None:
    """Schreibt ServedTable.java aus den fertigen Modellen."""
    t = tafel.laden()
    zeilen = []
    for n, e in sorted(t.items(), key=lambda q: (q[1].ziel, q[0])):
        el = json.loads((ASSETS / "kingdomsatwar/models/item/kitchen" / f"{n}.json").read_text(encoding="utf8"))["elements"]
        a, b = np.array([x["from"] for x in el]).min(0), np.array([x["to"] for x in el]).max(0)
        r = max(abs(a[0] - 8), abs(b[0] - 8), abs(a[2] - 8), abs(b[2] - 8))
        zeilen.append(f"            {e.ziel}:{n} {HALT[e.halt]} {e.stufen} {round(float(r) * 2, 1)} {round(float(b[1]), 1)}")
    text = TABELLE_KOPF + "\n".join(zeilen) + "\n" + TABELLE_FUSS
    if not TABELLE.exists() or TABELLE.read_text(encoding="utf8") != text:
        TABELLE.write_text(text, encoding="utf8")
    print(len(zeilen), "Zeilen in", TABELLE.name)


def setzen(namen) -> None:
    import voxel
    t = tafel.laden()
    mod = ASSETS / "kingdomsatwar"
    flaechen, pixel = 0, 0
    fehlt = set(namen)
    for i, (n, (b, m, d, teile), _) in enumerate(alle(ein_satz, namen)):
        e = t[n]
        fehlt.discard(n)
        if e.ziel == "minecraft":
            p = mod / "textures/item/kitchen/flat" / f"{n}.png"
            p.parent.mkdir(parents=True, exist_ok=True)
            b.save(p, optimize=True)
            q = mod / "models/item/kitchen/flat" / f"{n}.json"
            q.parent.mkdir(parents=True, exist_ok=True)
            q.write_text(json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": f"kingdomsatwar:item/kitchen/flat/{n}"}}) + "\n", encoding="utf8")
            wo = ["gui", "ground"] if e.halt in BODEN_FLACH else ["gui"]
            q = ASSETS / "minecraft/items" / f"{n}.json"
            q.parent.mkdir(parents=True, exist_ok=True)
            q.write_text(json.dumps({"model": {"type": "minecraft:select", "property": "minecraft:display_context",
                                               "cases": [{"when": wo, "model": {"type": "minecraft:model", "model": f"kingdomsatwar:item/kitchen/flat/{n}"}}],
                                               "fallback": {"type": "minecraft:model", "model": f"kingdomsatwar:item/kitchen/{n}"}}}, indent=2) + "\n", encoding="utf8")
        else:
            b.save(mod / "textures/item" / f"{n}.png", optimize=True)
        for k, x in enumerate([m] + teile):
            name = n if k == 0 else f"{n}_eaten_{k}"
            voxel.schreibe(x, mod / "models/item/kitchen" / f"{name}.json", mod / "textures/item/kitchen" / f"{name}.png", f"kingdomsatwar:item/kitchen/{name}",
                           extra={"gui_light": "side", "ambientocclusion": False, "display": d})
            flaechen += len(x.elemente)
            pixel += x.textur.size[0] * x.textur.size[1]
        if i % 40 == 0:
            print(i, n, flush=True)
    print("Flächen", flaechen, "Texturen", round(pixel / 1e6, 2), "Mio. Bildpunkte", "nicht gelungen:", sorted(fehlt))
    if not fehlt:
        tabelle()


TABELLE_KOPF = '''package io.github.sirschrolli.kingdomsatwar.kitchen;

/**
 * Alle Speisen mit eigenem 3D-Modell ({@code models/item/kitchen/<name>}): wie man sie hält, in wie viele Stücke man sie teilt, wie breit und wie hoch
 * sie sind (Bildpunkte im Modell). Gelesen von {@link Served}.
 *
 * <p>ERZEUGT von tools/kueche/bauen.py – nicht von Hand ändern.
 */
final class ServedTable {
    private ServedTable() {}

    static final String ROWS = """
'''
TABELLE_FUSS = '''            """;
}
'''


if __name__ == "__main__":
    t = tafel.laden()
    was, *rest = sys.argv[1:]
    if was == "stuecke":
        aus, *namen = rest
        stuecke(aus, namen or [n for n in t if t[n].stufen > 1])
    if was == "setzen":
        namen = [n for x in rest for n in ([x] if x in t else [k for k in t if t[k].bau.__module__ == x])]
        setzen(namen or list(t))
    if was == "tabelle":
        tabelle()
    if was in ("bogen", "modelle"):
        aus, *namen = rest
        namen = [n for x in namen for n in ([x] if x in t else [k for k in t if t[k].bau.__module__ == x])] or list(t)
        (bogen if was == "bogen" else modelle)(aus, namen)
