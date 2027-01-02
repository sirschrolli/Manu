"""
teile.py – schreibt die Kochtische und Küchenmöbel als Blockmodelle und alles, was sich darauf bewegt oder liegt, als einzelne Teile (Vorschau 10): Spieß mit Ferkel, Gans,
Keule oder Lamm, roh und gar, Fleisch auf dem Rost, Laibe im Steinofen, Mühlstein, Stampfer, Pressen, Nudelholz, Messer, Suppe, Paddel, Kanne.

    teile.py schau AUS.png [NAME…]
    teile.py setzen [NAME…]

Blöcke: models/block/kitchen/<block>.json (vorn ist Norden). Teile: dieselbe Stelle, dazu items/kitchen_part/<teil>.json – im Spiel zeigt sie client/kitchen/StationRenderer.
"""
from __future__ import annotations

import json
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import tische  # noqa: E402
import voxel  # noqa: E402
from bloecke import ASSETS, gewendet  # noqa: E402
from buehnen import GAR, KNOCHEN_, grillstueck, ofenstueck  # noqa: E402
from tische import *  # noqa: E402,F401,F403

MOD = ASSETS / "kingdomsatwar"
#: Entwurf -> Kennung des Blocks (und seines Modells)
BLOECKE = {"kitchen_stove": "kitchen_stove", "kitchen_stove_lit": "kitchen_stove_lit", "bake_oven": "bake_oven", "bake_oven_lit": "bake_oven_lit", "cutting_board": "cutting_board",
           "grill": "grill", "cauldron": "great_cauldron", "stone_oven": "stone_oven", "spit": "roasting_spit", "dough_table": "dough_table", "mill": "hand_mill",
           "churn": "butter_churn", "fish_table": "fish_table", "confectionery": "confectionery", "cooling_barrel": "cooling_barrel", "juice_press": "juice_press",
           "herb_table": "herb_table",
           # die Möbel (Ecken: Bei Treppen heißt die linke Außenecke so, weil ihre hohe Seite links ist – die zweite Front liegt dann rechts)
           "counter_straight": "kitchen_counter", "counter_inner_left": "kitchen_counter_inner_left", "counter_inner_right": "kitchen_counter_inner_right",
           "counter_outer_right": "kitchen_counter_outer_left", "counter_outer_left": "kitchen_counter_outer_right", "wall_cabinet": "wall_cabinet", "spice_shelf": "kitchen_shelf",
           "pot_rack": "pot_rack", "sink": "kitchen_sink", "ice_chest": "ice_chest",
           "oak_table": "oak_table", "table_top": "oak_table_top", "table_edge": "oak_table_edge", "table_leg": "oak_table_leg", "oak_chair": "oak_chair", "oak_bench": "oak_bench"}
TEILE = {}


def teil(name):
    def deco(f):
        TEILE[name] = f
        return f
    return deco


for _n in ("mill_stone", "churn_dasher", "press_screw", "juice_screw"):
    TEILE[_n] = (lambda n: lambda: tische.bauen(n))(_n)

# ------------------------------------------------------------------ der Spieß
Y, Z = 13.0, 8.0
HAUT = {"raw": stoff("#e0a08c", dunkel=0.26, hell=1.0, glanz=0.7, korn=0.5, zelle=1.0, kuehl=350), "done": SCHWARTE.mit(muster=lambda p, n: (rauschen(p, 1.5, 4) - 0.5) * 2.4)}


def stange(sz, voll=True):
    sz(kapsel((-1.6, Y, Z), (17.4, Y, Z), 0.38), GUSS.mit(hell=1.6))
    sz(vereint(kapsel((17.4, Y, Z), (17.4, Y - 2.6, Z), 0.36), kapsel((17.4, Y - 2.6, Z), (19.6, Y - 2.6, Z), 0.42)), GUSS.mit(hell=1.0))
    if voll:
        for x in (2.4, 13.8):
            sz(vereint(*[kapsel((x, Y, Z), (x + 0.9 * (1 if x < 8 else -1), Y + dy, Z + dz), 0.2) for dy, dz in ((1.2, 0), (-1.2, 0), (0, 1.2), (0, -1.2))]), GUSS.mit(hell=1.2))


@teil("spit_empty")
def _():
    sz = Szene()
    stange(sz, False)
    return sz


def spiess_(was, art):
    sz, s = Szene(), HAUT[art]
    stange(sz)
    dunkel = s.mit(hell=-1.4)
    if was == "pig":
        sz(weich(1.2, ei((9.2, Y, Z), (4.4, 2.5, 2.4)), ei((11.4, Y - 0.1, Z), (2.5, 2.4, 2.3)), ei((5.4, Y, Z), (2.4, 2.0, 1.9))), s)
        sz(weich(0.6, ei((3.0, Y + 0.1, Z), (1.9, 1.7, 1.6)), kapsel((2.2, Y - 0.1, Z), (1.0, Y - 0.3, Z), 0.95, 0.85)), s)
        for k in (-1, 1):
            sz(gedreht(vieleck((3.6, Y + 1.5, Z + k * 1.0), [(-0.9, -0.7 * k), (0.9, -0.6 * k), (0.2, 1.4 * k)], 0.24, 0.1), (3.6, Y + 1.4, Z + k), x=k * 26, z=18), s.mit(hell=-0.6))
            sz(kugel((2.2, Y + 0.9, Z + k * 1.15), 0.24), SCHWARZ, wichtig=2.2)
            for x in (6.0, 11.6):
                sz(kapsel((x, Y - 1.4, Z + k * 1.3), (x - 1.0, Y - 3.4, Z + k * 1.7), 0.85, 0.6), s)
    elif was == "goose":
        sz(weich(1.0, ei((8.6, Y, Z), (3.6, 2.5, 2.4)), ei((6.4, Y + 0.3, Z), (2.2, 2.0, 1.9))), s)
        for k in (-1, 1):
            sz(gedreht(ei((8.4, Y + 0.3, Z + k * 2.3), (2.1, 1.0, 0.6)), (8.4, Y, Z + k * 2.3), z=-14), s.mit(hell=-0.5))
            sz(weich(0.4, ei((11.0, Y - 0.9, Z + k * 1.5), (1.7, 1.2, 1.0)), kapsel((12.0, Y - 1.2, Z + k * 1.6), (13.6, Y - 1.8, Z + k * 1.7), 0.5, 0.4)), s)
            sz(kugel((13.8, Y - 1.9, Z + k * 1.7), 0.5), KNOCHEN_)
        sz(vereint(ring((8.6, Y, Z), 0.1, 0.1)), dunkel)
        for x in (7.4, 9.8):
            sz(gedreht(ring((x, Y, Z), 2.42, 0.16), (x, Y, Z), z=90), LEINEN)
    elif was == "haunch":
        sz(weich(1.4, ei((9.6, Y, Z), (3.4, 2.9, 2.8)), ei((6.4, Y, Z), (2.8, 1.9, 1.9))), s)
        sz(kapsel((4.2, Y + 0.6, Z), (2.2, Y + 1.0, Z), 0.62, 0.7), KNOCHEN_)
        kreuz = GUSS if art == "done" else dunkel
        for i in range(4):
            sz(gedreht(ring((7.4 + i * 1.5, Y, Z), (2.15, 2.5, 2.84, 2.6)[i], 0.15), (7.4 + i * 1.5, Y, Z), z=90), LEINEN if i % 2 == 0 else kreuz)
    else:
        sz(weich(1.2, ei((9.6, Y, Z), (3.6, 2.2, 2.0)), ei((5.8, Y, Z), (2.6, 1.9, 1.8))), s)
        for i in range(5):
            sz(gedreht(ring((6.2 + i * 1.15, Y, Z), 1.98 + i * 0.06, 0.2), (6.2 + i * 1.15, Y, Z), z=90), dunkel)
        for k in (-1, 1):
            for x, l in ((12.0, 1.9), (4.8, 1.6)):
                sz(kapsel((x, Y - 0.8, Z + k * 1.2), (x + (l if x > 8 else -l) * 0.7, Y - 2.6, Z + k * 1.6), 0.95, 0.5), s)
                sz(kugel((x + (l if x > 8 else -l) * 0.8, Y - 2.9, Z + k * 1.65), 0.45), KNOCHEN_)
    return sz


for _w in ("pig", "goose", "haunch", "lamb"):
    TEILE[f"spit_{_w}"] = (lambda w: lambda: spiess_(w, "done"))(_w)
    TEILE[f"spit_{_w}_raw"] = (lambda w: lambda: spiess_(w, "raw"))(_w)

# ------------------------------------------------------------------ Rost und Steinofen (dieselben Formen wie im Minispiel)
for _f in ("steak", "sausage", "fish", "skewer", "ribs"):
    TEILE[f"grill_{_f}_raw"] = (lambda f: lambda: grillstueck(f, "roh"))(_f)
    TEILE[f"grill_{_f}"] = (lambda f: lambda: grillstueck(f, "gar"))(_f)
for _f in ("round", "long", "flat", "pie"):
    TEILE[f"loaf_{_f}_raw"] = (lambda f: lambda: ofenstueck(f, "raw"))(_f)
    TEILE[f"loaf_{_f}"] = (lambda f: lambda: ofenstueck(f, "done"))(_f)


# ------------------------------------------------------------------ Kleines
@teil("dough")
def _():
    sz = Szene()
    sz(huckelig(ei((8, 0.6, 8), (4.2, 1.6, 4.0)), 0.14, 2.0), TEIG.mit(hell=0.7))
    return sz


@teil("rolling_pin")
def _():
    sz = Szene()
    sz(kapsel((4.0, 1.0, 8), (12.0, 1.0, 8), 1.0), HOLZ_HELL.mit(muster=maserung(1.0, 0)))
    for k in (-1, 1):
        sz(kapsel((8 + k * 5.2, 1.0, 8), (8 + k * 6.8, 1.0, 8), 0.45, 0.5), HOLZ_DUNKEL)
    return sz


@teil("knife")
def _():
    """Steht senkrecht auf der Schneide, die Spitze nach vorn (Schneide unten bei 0)."""
    sz = Szene()
    sz(vieleck_seite([(3.0, 0.2), (9.6, 0.0), (9.6, 1.9), (4.6, 1.7)]), SILBER)
    sz(kapsel((10.0, 1.3, 8), (13.6, 1.5, 8), 0.5, 0.58), HOLZ_DUNKEL)
    return sz


def vieleck_seite(punkte):
    """Eine senkrecht stehende Klinge: Vieleck in x und y, dünn in z."""
    f = vieleck((0, 0, 0), punkte, 0.22, 0.06)
    return lambda p: f(np.stack([p[..., 0], (p[..., 2] - 8), p[..., 1]], -1).astype(np.float32))


@teil("flour")
def _():
    sz = Szene()
    sz(huckelig(weich(0.6, ei((8, 0.2, 8), (3.2, 1.9, 2.6)), ei((9.2, 0.1, 8.8), (2.2, 1.0, 1.8))), 0.2, 0.7), MEHL)
    return sz


@teil("soup")
def _():
    """Die Oberfläche der Suppe, Halbmesser 6: weiß, das Spiel färbt sie."""
    sz = Szene()
    grau = stoff("#e2e2e2", dunkel=0.45, hell=1.0, glanz=0.5, kuehl=0, dreh_dunkel=0, dreh_hell=0, bunt_dunkel=0, bunt_hell=0)
    sz(walze((8, 0.4, 8), 6.0, 0.4), grau.mit(muster=lambda p, n: (rauschen(p, 1.6, 5) - 0.5) * 2.6 + np.sin(np.arctan2(p[..., 2] - 8, p[..., 0] - 8) * 3 + np.hypot(p[..., 0] - 8, p[..., 2] - 8) * 1.4) * 1.1
                                                            - np.clip(np.hypot(p[..., 0] - 8, p[..., 2] - 8) - 5.0, 0, 2) * 1.6))
    return sz


@teil("paddle")
def _():
    sz = Szene()
    sz(kasten((8, 1.8, 8), (1.3, 1.8, 0.36), 0.25), HOLZ_HELL)
    sz(kapsel((8, 3.2, 8), (10.4, 15.6, 8), 0.5, 0.58), HOLZ_HELL)
    return sz


@teil("spoon")
def _():
    sz = Szene()
    sz(ei((8, 0.7, 8), (1.2, 0.7, 0.9)), HOLZ_HELL)
    sz(kapsel((8, 0.9, 8), (9.6, 9.4, 8), 0.34, 0.42), HOLZ_HELL)
    return sz


@teil("can")
def _():
    sz = Szene()
    sz(drehkoerper((8, 0, 8), [(0, 0), (1.9, 0), (2.0, 0.4), (1.9, 7.0), (2.2, 7.4), (2.2, 8.0), (0.7, 8.4), (0.7, 9.0), (0, 9.1)], 0.12), ZINN)
    sz(gedreht(ring((8, 9.6, 8), 1.0, 0.2), (8, 9.6, 8), x=90), GUSS.mit(hell=1.6))
    return sz


@teil("jug")
def _():
    sz = Szene()
    sz(ohne(drehkoerper((8, 0, 8), [(0, 0), (1.5, 0), (2.2, 1.6), (1.6, 3.6), (1.9, 4.4), (0, 4.4)], 0.12), walze((8, 4.4, 8), 1.3, 1.0)), TON)
    sz(gedreht(ring((10.2, 2.4, 8), 0.95, 0.28), (10.2, 2.4, 8), x=90), TON)
    return sz


# ------------------------------------------------------------------ Werkzeug

def bauen(name: str) -> voxel.Modell:
    if name in TEILE:
        # (was sich am Spieß dreht, zeigt auch seine Unterseite: weniger gemalter Schatten)
        return gewendet(voxel.modell(TEILE[name](), kontrast=0.55 if name.startswith("spit_") else 1.0))
    entwurf = next((k for k, v in BLOECKE.items() if v == name), name)
    return gewendet(voxel.modell(tische.bauen(entwurf)))


def _eins(name):
    t = time.time()
    try:
        return name, bauen(name), time.time() - t
    except Exception:  # noqa: BLE001
        import traceback
        return name, traceback.format_exc()[-900:], time.time() - t


def alle_(namen):
    from concurrent.futures import ProcessPoolExecutor
    with ProcessPoolExecutor(2) as p:
        for n, m, t in p.map(_eins, namen):
            if isinstance(m, str):
                print("FEHLER", n, m, flush=True)
                continue
            yield n, m, t


def moebel() -> list[str]:
    return [n for n in tische.TISCHE if n not in BLOECKE and n not in TEILE and n not in ("spit_rod",)]


# was tief unten sitzt oder herabhängt, hält man höher (sonst sieht man in der eigenen Sicht nur die Spitzen davon)
HAND = {"roasting_spit": 5.0, "pot_rack": 5.0, "kitchen_shelf": 3.5, "oak_chair": 2.5, "oak_bench": 2.0}


def anzeige(m: voxel.Modell, flach: bool = False, hand: float = 0.0) -> dict:
    """Wie der Block im Inventar steht: so groß, dass auch Kamin und Pfosten hineinpassen, und in der Mitte. In der Hand gelten die Werte aller Blöcke;
    {@code hand} hebt ihn in der eigenen Sicht an."""
    if flach:                                           # das Brett: steiler von oben und größer
        return {"gui": {"rotation": [50, 225, 0], "translation": [0, 3, 0], "scale": [0.8, 0.8, 0.8]},
                "ground": {"translation": [0, 3, 0], "scale": [0.5, 0.5, 0.5]},
                "fixed": {"rotation": [90, 0, 0], "translation": [0, 0, -6], "scale": [0.75, 0.75, 0.75]},
                "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 3.5, 2.5], "scale": [0.4, 0.4, 0.4]},
                "firstperson_righthand": {"rotation": [10, 45, 0], "translation": [0, 5, 0], "scale": [0.45, 0.45, 0.45]},
                "firstperson_lefthand": {"rotation": [10, 225, 0], "translation": [0, 5, 0], "scale": [0.45, 0.45, 0.45]}}
    lo = [min(e["from"][i] for e in m.elemente) for i in range(3)]
    hi = [max(e["to"][i] for e in m.elemente) for i in range(3)]
    breit = ((hi[0] - lo[0]) + (hi[2] - lo[2])) * 0.7072
    hoch = (hi[1] - lo[1]) * 0.866 + breit * 0.5
    s = round(min(0.68, 15.4 / hoch, 15.4 / breit), 3)
    mitte = (hi[1] + lo[1]) / 2 - 8
    d = {"gui": {"rotation": [30, 225, 0], "translation": [0, round(-mitte * 0.866 * s, 2), 0], "scale": [s, s, s]}}
    if hand:
        for seite, dreh in (("firstperson_righthand", 45), ("firstperson_lefthand", 225)):
            d[seite] = {"rotation": [0, dreh, 0], "translation": [0, hand, 0], "scale": [0.4, 0.4, 0.4]}
    return d


def setzen(namen) -> None:
    flaechen = 0
    for n, m, _ in alle_(namen):
        extra = {"ambientocclusion": False}
        if n in BLOECKE.values() or n in moebel():
            extra["display"] = anzeige(m, n == "cutting_board", HAND.get(n, 0.0))
        j = m.json(f"kingdomsatwar:block/kitchen/{n}", "minecraft:block/block", extra)
        if n == "soup":
            for e in j["elements"]:
                for f in e["faces"].values():
                    f["tintindex"] = 0
        ziel = MOD / "models/block/kitchen" / f"{n}.json"
        ziel.parent.mkdir(parents=True, exist_ok=True)
        ziel.write_text(json.dumps(j, separators=(",", ":")), encoding="utf8")
        bild = MOD / "textures/block/kitchen" / f"{n}.png"
        bild.parent.mkdir(parents=True, exist_ok=True)
        m.textur.save(bild, optimize=True)
        if n in TEILE:
            modell = {"type": "minecraft:model", "model": f"kingdomsatwar:block/kitchen/{n}"}
            if n == "soup":
                modell["tints"] = [{"type": "minecraft:custom_model_data", "index": 0, "default": 0xD08A40}]
            q = MOD / "items/kitchen_part" / f"{n}.json"
            q.parent.mkdir(parents=True, exist_ok=True)
            q.write_text(json.dumps({"model": modell}, indent=2) + "\n", encoding="utf8")
        flaechen += len(m.elemente)
        print(n, len(m.elemente), m.textur.size, flush=True)
    print("Flächen", flaechen)


def schau_(aus, namen, B=250, H=230) -> None:
    from PIL import Image, ImageDraw, ImageFont
    import schau
    font = ImageFont.truetype("/usr/share/fonts/opentype/inter/Inter-Regular.otf", 13)
    sp = 7
    g = Image.new("RGB", (sp * (B + 4), ((len(namen) + sp - 1) // sp) * (H + 4)), (30, 26, 22))
    for i, (n, m, t) in enumerate(alle_(namen)):
        hoch = max(e["to"][1] for e in m.elemente)
        x = schau.zeige(m.elemente, m.textur, groesse=(B, H), drehung=208, neigung=28, mass=9.0 if n in BLOECKE.values() else 11.0, mitte=(8, min(10, hoch * 0.5), 8))
        ImageDraw.Draw(x).text((6, 4), f"{n} {len(m.elemente)}", font=font, fill=(240, 230, 210))
        g.paste(x, ((i % sp) * (B + 4), (i // sp) * (H + 4)))
    g.save(aus)
    print(g.size)


if __name__ == "__main__":
    was, *rest = sys.argv[1:]
    if was == "schau":
        schau_(rest[0], rest[1:] or list(BLOECKE.values()) + list(TEILE))
    if was == "setzen":
        setzen(rest or list(BLOECKE.values()) + list(TEILE))
