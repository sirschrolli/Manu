"""
Die Klänge des sechshundert Blöcke tiefen Urmeers (seit 2.0 Vorschau 30, seine Wahl vom 1.1.2027: „Knarren und Grollen vom Druck, ferne Rufe riesiger Tiere,
gruselig: Flüstern und Herzschlag, heiße Quellen und Blasen“). Alles aus echten Aufnahmen wie in ``welten_tabelle.py``, nur langsamer, dumpfer und mit dem langen
Nachhall eines Raums ohne Wände. Gehört zu ``aufnahmen_tabelle.py`` (dort wird am Ende alles zusammengelegt).
"""
from __future__ import annotations

import numpy as np

from aufnahmen_tabelle import E, G, S, W, fluestern, im_raum, koerner, mische, takt
from welten_tabelle import ATEM, DUMPF, FELS, STEINE, folge, herz, umgekehrt

WEITE = (7.5, 0.62, 1500.0)          # das offene Wasser der Tiefe: lang, dumpf
WAND = (4.6, 0.50, 1900.0)           # zwischen Felswänden
NAH = (2.0, 0.26, 2600.0)


def waermer(x: np.ndarray, r) -> np.ndarray:
    """Weich übersteuert: So schlägt das Herz auch auf kleinen Lautsprechern hörbar."""
    return np.tanh(3.2 * x / (np.abs(x).max() + 1e-9))


TIEF_EINZEL = {
    # ---- der Druck -----------------------------------------------------------------------------------------------------
    "deep_groan": E("Die Tiefe ächzt unter ihrer Last", "The deep groans beneath its own weight", 104,
                    [S("ms/tree_creak", 60, 3000, 3, laenge=(0.5, 3.0), pause=0.5, hoch=30, ton=0.24), G("ts/metal-knife-scrape-02", ton=0.15, ein=0.3, aus=0.9), G("ts/metal-fork-scrape-01", ton=0.17, ein=0.3, aus=0.9),
                     G("ms/scrape_02", ton=0.20, ein=0.2, aus=0.6), G("ms/scrape_04", ton=0.19, ein=0.2, aus=0.6), G("ms/scrape_05", ton=0.22, ein=0.2, aus=0.6)],
                    soll=7, raum=WEITE, fern=55, laut=-18, kurz=6.5),
    "deep_crack": E("Fels springt unter dem Druck", "Rock bursts under the pressure", 120, [G("lu/icecrack", teil=(0, 1.8)), G("ms/node_dug_ice")] + FELS + STEINE, soll=7, raum=WAND, fern=50, laut=-18,
                    reihe=koerner((1.4, 2.8), 8, ton=(0.14, 0.42), abfall=2.6, grollen=2.2), kurz=6.0),

    # ---- Riesen in der Ferne -------------------------------------------------------------------------------------------
    "leviathan_call": E("Etwas Riesiges ruft in der Tiefe", "Something colossal calls in the deep", 240,
                        [S("li/humpback", 90, 1600, 5, laenge=(1.4, 5.0), pause=0.8, ueber=7, hoch=50, ton=0.40, ein=0.5, aus=1.4), G("ms/elephant_trumpet", ton=0.19, ein=0.3, aus=0.9), G("rd/creature_roar_03", ton=0.24, ein=0.3, aus=0.8),
                         G("ms/lion_bellow", ton=0.22, ein=0.3, aus=0.9)], soll=8, raum=(9.0, 0.62, 1300.0), fern=80, laut=-16, kurz=8.0),
    "leviathan_answer": E("Ein anderer Riese antwortet", "Another giant answers", 240,
                          [S("li/humpback", 120, 2200, 6, laenge=(1.2, 4.0), pause=0.8, ueber=7, hoch=60, ton=0.56, ein=0.4, aus=1.2), S("ms/wolf_howl", 250, 1500, 1, laenge=(0.8, 4.0), pause=0.6, ton=0.26, ein=0.4, aus=0.9)],
                          soll=6, raum=(9.0, 0.66, 1700.0), fern=95, laut=-19, kurz=7.0),

    # ---- Gruseliges ----------------------------------------------------------------------------------------------------
    "deep_whisper": E("Etwas flüstert im Wasser", "Something whispers in the water", 20, ATEM, soll=8, hoechstens=8, raum=(5.5, 0.66, 1900.0), laut=-22, reihe=fluestern, nach=umgekehrt),
    "deep_heart": E("Ein Herz schlägt, tief unter dir", "A heart beats, far beneath you", 88, DUMPF, soll=4, raum=(3.2, 0.42, 700.0), laut=-16, reihe=herz, nach=waermer),

    # ---- heiße Quellen und Blasen --------------------------------------------------------------------------------------
    "vent_burst": E("Eine heiße Quelle bricht aus", "A hot spring erupts", 44,
                    [G("ts/compressed-air-spray-01", ton=0.26, ein=0.15, aus=0.9, tief=2600), G("ts/compressed-air-spray-02", ton=0.28, ein=0.2, aus=1.2, tief=2600), G("en/lava1", teil=(0, 3.0), ton=0.5, ein=0.1, aus=0.8, tief=2200),
                     S("lu/scuba", 120, 2000, 4, laenge=(0.6, 2.6), pause=0.25, ueber=6, ton=0.55)], soll=7, raum=NAH, fern=10, laut=-20),
    "vent_bubbles": E("Blasen perlen aus dem Fels", "Bubbles stream from the rock", 30, [S("lu/scuba", 150, 3000, 6, laenge=(0.3, 1.6), pause=0.25, ueber=6, ton=1.0), S("esc/4-168868-A-17", 250, 3500, 2, laenge=(0.3, 1.6), ton=0.9)],
                      soll=6, raum=(1.4, 0.18, 2400.0), laut=-23, reihe=koerner((1.8, 3.4), 9, ton=(0.55, 1.35), abfall=1.2, anlauf=0.4)),

    # ---- jede Landschaft ganz unten hat ihren eigenen Laut ------------------------------------------------------------
    "bone_knock": E("Knochen schlagen aneinander", "Bones knock together", 52, [G(f"ki/impactWood_light_00{i}", ton=0.5) for i in (0, 1, 2, 3)] + [G(f"ki/impactPlank_medium_00{i}", ton=0.42) for i in (0, 2)], soll=6, raum=WAND, fern=22,
                    laut=-22, reihe=takt((2, 5), (0.25, 0.8), schwanken=0.5, laut=(0.3, 1.0), ton=(0.72, 1.12))),
    "lantern_chime": E("Laternen läuten im Wasser", "Lanterns chime in the water", 40, [G("or/tubular_hit_0012", ton=0.5, teil=(0, 3.0)), G("or/glock_hit_0006", ton=0.34, teil=(0, 2.5)), G("or/glock_hit_0010", ton=0.3, teil=(0, 2.5)),
                       G("sp/perc_bell", ton=0.3, teil=(0, 3.0))], soll=7, raum=(6.0, 0.62, 2400.0), laut=-24, reihe=takt((2, 4), (0.5, 1.2), schwanken=0.4, laut=(0.3, 1.0), ton=(0.75, 1.13))),
    "crystal_song": E("Kristalle singen im Dunkeln", "Crystals sing in the dark", 56, [G("sp/ambi_glass_rub", ton=0.42, ein=0.9, aus=1.8), G("sp/ambi_glass_rub", ton=0.56, ein=0.8, aus=1.6), G("sp/ambi_glass_rub", ton=0.34, ein=1.0, aus=2.0),
                      G("or/gong1_hit_0002", teil=(0, 4.0), ton=0.5, ein=0.6, aus=1.6)], soll=6, raum=(7.0, 0.6, 2600.0), laut=-23),
}

TIEF_SCHLEIFEN = {
    # der Druck von Hunderten Blöcken Wasser: kaum ein Ton, mehr ein Gefühl; ab und zu arbeitet der Fels
    "deep_pressure": W(["sp/ambi_drone", "sp/ambi_dark_woosh", "en/water2"], 48, hoch=22, tief=240, ton=0.38, korn=(5.0, 7.0), blende=2.4, eben=0.8, laut=-26,
                       dazu=folge(mische(("ms/tree_creak", 0.20, 0.45, 2), ("lu/icecrack", 0.18, 0.35, 3)), im_raum(6.0, 0.5))),
    "vent_field": W(["en/lava1", "bl/stream", "en/water4"], 38, hoch=28, tief=820, ton=0.40, eben=0.45, korn=(3.2, 5.0), blende=1.4, laut=-26,
                    dazu=mische(("lu/scuba", 0.5, 0.55, 6), ("ts/compressed-air-spray-02", 0.25, 0.30, 3), ("esc/4-182839-A-17", 0.35, 0.4, 4))),
    "bone_water": W(["ms/wind", "sp/ambi_haunted_hum"], 44, hoch=28, tief=430, ton=0.38, korn=(4.5, 6.5), blende=2.2, laut=-28,
                    dazu=folge(mische(("ms/undead_moan_03", 0.24, 0.35, 3), ("ki/impactWood_light_001", 0.36, 0.5, 6)), im_raum(5.5, 0.55))),
    "lantern_water": W(["sp/ambi_glass_hum", "sp/ambi_choir", "en/water2"], 44, hoch=60, tief=1250, ton=0.46, korn=(4.0, 6.0), blende=2.0, laut=-29,
                       dazu=folge(mische(("or/glock_hit_0010", 0.4, 0.24, 7), ("or/harp_pluck_0012", 0.5, 0.2, 5)), im_raum(5.5, 0.55))),
    "crystal_water": W(["sp/ambi_glass_rub", "sp/ambi_glass_hum"], 44, hoch=70, tief=1700, ton=0.40, korn=(3.4, 5.4), blende=2.0, laut=-29,
                       dazu=folge(mische(("or/tubular_hit_0010", 0.34, 0.25, 4), ("lu/icecrack", 0.3, 0.3, 3)), im_raum(6.0, 0.55))),
}
