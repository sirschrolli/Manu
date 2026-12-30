"""
Die Klänge der anderen Welten (seit 2.0 Vorschau 8): Nether, End, Schattenwelt, Leere, Feenreich, Abgrund, Urmeer, Dungeons und Arenen – alles aus echten
Aufnahmen, nur verfremdet: Wale rückwärts, ein Chor halb so schnell, reißendes Eis als reißende Welt. Gehört zu ``aufnahmen_tabelle.py`` (dort stehen die
Kürzel ``S``, ``G``, ``E`` und ``W`` und wird am Ende beides zusammengelegt).
"""
from __future__ import annotations

from typing import Callable

import numpy as np

from aufnahme_dsp import SR, hoch, raender, schleife, tief, tonhoehe
from aufnahmen_tabelle import E, G, GROTTE, HALLE, S, SCHLUND, W, anschwellen, esc, flattern, fluestern, im_raum, koerner, lege, mische, takt

# =====================================================================================================================
# Handwerker für die anderen Welten
# =====================================================================================================================


def umgekehrt(x: np.ndarray, r) -> np.ndarray:
    """Rückwärts, weich an beiden Enden."""
    return raender(x[::-1].copy(), min(0.3, len(x) / SR * 0.3), min(0.25, len(x) / SR * 0.2))


def eins(x: np.ndarray) -> np.ndarray:
    return x / (np.sqrt(np.mean(x * x)) + 1e-9)


def gleiten(x: np.ndarray, von: float, nach: float, sekunden: float) -> np.ndarray:
    """Spielt die Aufnahme mit gleitender Geschwindigkeit ab: Etwas fällt weg oder kommt heran."""
    n = int(sekunden * SR)
    ort = np.cumsum(von * (nach / von) ** np.linspace(0, 1, n))
    ort = np.minimum(ort, len(x) - 2.0)
    i = ort.astype(int)
    return x[i] * (1 - (ort - i)) + x[i + 1] * (ort - i)


def stimme(ziel: float, dauer: float = 1.6) -> Callable:
    """Stimmt einen Ton auf diese Höhe (oder ihre Oktave): So lässt sich im Spiel damit eine Melodie spielen."""
    def f(x: np.ndarray, r) -> np.ndarray:
        n = min(len(x), SR)
        s = np.abs(np.fft.rfft(x[:n] * np.hanning(n), 4 * SR))
        k = np.fft.rfftfreq(4 * SR, 1 / SR)
        m = (k > 110) & (k < 4000)
        faktor = ziel / k[m][int(np.argmax(s[m]))]
        while faktor > 1.42:
            faktor /= 2
        while faktor < 0.71:
            faktor *= 2
        y = tonhoehe(x, faktor)[:int(dauer * SR)]
        return raender(y, 0.003, min(0.9, len(y) / SR * 0.6))
    return f


def singe(dauer=(4.4, 6.0), stimmen=((1.0, 1.0), (0.996, 0.8), (1.0055, 0.8), (2.0, 0.2)), ein: float = 1.1, aus: float = 1.9) -> Callable:
    """Zieht einen kurzen Ton zu einem langen aus mehreren Kehlen."""
    def f(einzeln: list, r) -> np.ndarray:
        t = float(r.uniform(*dauer))
        n = int(t * SR)
        y = np.zeros(n)
        q = einzeln[int(r.integers(len(einzeln)))]
        for ton, laut in stimmen:
            x = tonhoehe(q, ton)
            x = x[int(0.18 * len(x)):int(0.82 * len(x))]
            z = schleife([x], t + 0.3, int(r.integers(9000)), korn=(0.3, 0.55), blende=0.15, eben=0.5)[:n]
            y[:len(z)] += eins(z) * laut
        zeit = np.arange(n) / SR
        return y * np.minimum(1, zeit / ein) ** 1.3 * np.minimum(1, (t - zeit) / aus) ** 1.2
    return f


def trommeln(einzeln: list, r) -> np.ndarray:
    """Zwei Takte: die ersten zwei Trommeln tief auf den schweren Schlägen, die übrigen dazwischen."""
    acht = 30.0 / float(r.uniform(92, 114))
    schwer = {0, 3, 6, 8, 11, 14} if r.random() < 0.5 else {0, 4, 6, 8, 12, 15}
    teile, zeiten, laut, ton = [], [], [], []
    for i in range(16):
        if i in schwer or r.random() < 0.55:
            tiefe = i in schwer
            teile.append(einzeln[int(r.integers(2))] if tiefe else einzeln[2 + int(r.integers(len(einzeln) - 2))])
            zeiten.append(i * acht + float(r.uniform(0, 0.014)))
            laut.append(float(r.uniform(0.85, 1.0) if tiefe else r.uniform(0.6, 1.0)) * (1.1 if i % 8 == 0 else 1.0))
            ton.append(float(r.uniform(0.7, 0.74) if tiefe else r.uniform(0.86, 1.05)))
    return lege([eins(t) for t in teile], zeiten, laut, ton)


def schritt(einzeln: list, r) -> np.ndarray:
    """Ein Tritt, der die Erde hebt: fünf dumpfe Schläge zur Wahl, vier Kiesel, ganz zuletzt ein tiefer Nachhall."""
    dumpf, kiesel, tiefe = einzeln[:5], einzeln[5:9], einzeln[9]
    teile = [eins(dumpf[int(r.integers(5))]), eins(dumpf[int(r.integers(5))]), eins(tiefe[:int(2.2 * SR)])]
    zeiten, laut, ton = [0.0, float(r.uniform(0.09, 0.16)), 0.01], [1.0, 0.5, 0.5], [float(r.uniform(0.28, 0.34)), 0.4, float(r.uniform(0.8, 0.95))]
    for _ in range(int(r.integers(6, 12))):
        teile.append(eins(kiesel[int(r.integers(4))]))
        zeiten.append(0.12 + float(r.random() ** 1.8) * 1.0)
        laut.append(float(r.uniform(0.03, 0.12)))
        ton.append(float(r.uniform(0.35, 0.8)))
    return lege(teile, zeiten, laut, ton)


def schwimmzug(einzeln: list, r) -> np.ndarray:
    """Ein Zug durchs Wasser: ein weiches Rauschen, das an- und abschwillt, dazu ein wenig Wirbeln."""
    zug, wirbel = einzeln[:3], einzeln[3:]
    x = eins(tief(zug[int(r.integers(len(zug)))], 760, 2))
    if wirbel:
        w = eins(tief(wirbel[int(r.integers(len(wirbel)))], 900, 2))
        x = lege([x, w], [0.0, float(r.uniform(0.05, 0.2))], [1.0, float(r.uniform(0.2, 0.45))], [float(r.uniform(0.9, 1.1)), float(r.uniform(0.8, 1.2))])
    return raender(x, 0.14, 0.3)


def absturz(einzeln: list, r) -> np.ndarray:
    """Etwas bricht ab und fällt – und es kommt kein Aufschlag. Die letzte Aufnahme ist Wind, die davor sind Steine."""
    *steine, wind = einzeln
    x = koerner((0.6, 1.0), 26, ton=(0.3, 0.85), abfall=1.6, grollen=1.0)(steine, r)
    a = int(r.uniform(0, max(1, len(wind) - 6 * SR)))
    fall = gleiten(eins(hoch(wind[a:], 160, 2)), 1.3, 0.34, 4.8)
    t = np.arange(len(fall)) / SR
    fall = fall * np.minimum(1, t / 0.7) * np.exp(-t / 1.5)
    zeiten = np.sort(r.uniform(0.35, 3.4, 9))
    rest = lege([eins(steine[int(r.integers(len(steine)))]) for _ in zeiten], [float(z) for z in zeiten], [float(0.5 * np.exp(-z / 1.3)) for z in zeiten],
                [float(0.8 * np.exp(-z / 2.6)) for z in zeiten])
    n = max(len(x), len(fall), len(rest))
    y = np.zeros(n)
    y[:len(x)] += eins(x) * 0.9
    y[:len(fall)] += fall * 0.55
    y[:len(rest)] += rest * 0.5
    return y


def weltriss(lang: float = 1.0) -> Callable:
    """Eis, Glas und Donner zugleich, tief wie Gebirge: drei Donner, zwei Risse im Eis, zwei Scheiben, zweimal schreiendes Metall, zuletzt ein tiefer Schlag."""
    def f(einzeln: list, r) -> np.ndarray:
        donner, eis, glas, metall, schlag = einzeln[:3], einzeln[3:5], einzeln[5:7], einzeln[7:9], einzeln[9]
        kopf = 0.55 * lang
        teile = [eins(donner[int(r.integers(3))]), eins(eis[int(r.integers(2))]), eins(eis[int(r.integers(2))]), eins(glas[int(r.integers(2))]), eins(metall[int(r.integers(2))]), eins(schlag)]
        zeiten = [kopf, kopf + 0.02, kopf + float(r.uniform(0.25, 0.7)) * lang, kopf + float(r.uniform(0.05, 0.4)), 0.0, kopf + 0.03]
        laut = [0.9, 1.0, 0.7, 0.42, 0.3, 0.9]
        ton = [float(r.uniform(0.5, 0.62)), float(r.uniform(0.3, 0.38)), float(r.uniform(0.24, 0.32)), float(r.uniform(0.3, 0.42)), float(r.uniform(0.2, 0.28)), 0.75]
        y = lege(teile, zeiten, laut, ton)
        # Trümmer, die noch lange nachrutschen
        rutsch = koerner((2.2 * lang, 3.4 * lang), 26, ton=(0.18, 0.5), abfall=1.5, anlauf=0.3)(eis + glas, r)
        a = int((kopf + 0.4) * SR)
        aus = np.zeros(max(len(y), a + len(rutsch)))
        aus[:len(y)] += y
        aus[a:a + len(rutsch)] += eins(rutsch) * 0.3
        return aus
    return f


def herz(einzeln: list, r) -> np.ndarray:
    """Drei Herzschläge, jeder doppelt."""
    weit = float(r.uniform(0.86, 1.06))
    a, b = eins(einzeln[int(r.integers(len(einzeln)))]), eins(einzeln[int(r.integers(len(einzeln)))])
    teile, zeiten, laut = [], [], []
    for i in range(3):
        teile += [a, b]
        zeiten += [i * weit, i * weit + 0.27]
        laut += [1.0, 0.62]
    return tief(lege(teile, zeiten, laut, [0.5, 0.56] * 3), 420, 2)


def blinzeln(einzeln: list, r) -> np.ndarray:
    """Es ist fort: ein Zug Luft nach innen, dann nur noch ein Klirren. Zwei Luftstöße, dann drei Steine aus Glas."""
    luft = eins(einzeln[int(r.integers(2))])[::-1]
    zug = gleiten(luft, 0.8, 2.1, min(0.5, len(luft) / SR / 1.6))
    zug = raender(zug * np.linspace(0.05, 1, len(zug)) ** 1.5, 0.05, 0.01)
    glas = eins(einzeln[2 + int(r.integers(3))])
    return lege([zug, glas, glas], [0.0, len(zug) / SR - 0.02, len(zug) / SR + float(r.uniform(0.05, 0.12))], [1.0, 0.5, 0.25], [1.0, float(r.uniform(0.6, 0.8)), 1.3])


def stottern(einzeln: list, r) -> np.ndarray:
    """Die Welt hängt: winzige Stücke echter Klänge, immer wieder von vorn."""
    teile, zeiten, laut, ton, z = [], [], [], [], 0.0
    for _ in range(int(r.integers(3, 6))):
        q = einzeln[int(r.integers(len(einzeln)))]
        n = int(r.uniform(0.018, 0.085) * SR)
        a = int(r.integers(0, max(1, len(q) - n)))
        stueck = raender(eins(q[a:a + n]), 0.001, 0.002)
        hoehe = float(r.choice([0.5, 0.75, 1.0, 1.5, 2.0]))
        for i in range(int(r.integers(3, 11))):
            teile.append(stueck)
            zeiten.append(z)
            laut.append(float(r.uniform(0.7, 1.0)))
            ton.append(hoehe * (1.0 + 0.06 * i * float(r.choice([0, 0, 1, -0.5]))))
            z += n / SR / hoehe * 1.02
        z += float(r.uniform(0.0, 0.16))
    y = lege(teile, zeiten, laut, ton)
    return np.round(y * 12) / 12 * 0.6 + y * 0.4


def ziehen(x: np.ndarray, r) -> np.ndarray:
    """Es zieht sich zusammen: rückwärts, bis zum Anschlag lauter, dann abrupt still."""
    y = x[::-1].copy()
    return raender(y * np.linspace(0.02, 1, len(y)) ** 1.8, 0.2, 0.03)


def folge(*schritte: Callable) -> Callable:
    """Mehrere Bearbeitungen einer Schleife hintereinander."""
    def f(y: np.ndarray, r, hol) -> np.ndarray:
        for s in schritte:
            y = s(y, r, hol)
        return y
    f.quellen = [q for s in schritte for q in getattr(s, "quellen", [])]
    return f


def rueckwaerts(y: np.ndarray, r, hol) -> np.ndarray:
    """Die ganze Schleife rückwärts."""
    return y[::-1].copy()


def ki(name: str, *nummern: int) -> list:
    return [f"ki/{name}_{i:03d}" for i in nummern]


STEINE = [G("rd/stones_01"), G("rd/stones_02"), G("rd/stones_03"), G("rd/stones_04")]
FELS = [G(k) for k in ki("impactMining", 0, 1, 2, 3, 4)]
DUMPF = [G(k) for k in ki("impactSoft_heavy", 0, 1, 2, 3, 4)]
RISSE = [G("ms/thunder_01", teil=(0, 5)), G("ms/thunder_02", teil=(0, 5)), G("ms/thunder_03", teil=(0, 5)), G("lu/icecrack", teil=(0, 1.8)), G("ms/node_dug_ice"),
         G("esc/3-203371-A-39", teil=(0, 2.6)), G("esc/3-203377-A-39", teil=(0, 2.6)), G("ts/metal-knife-scrape-02"), G("ts/metal-fork-scrape-01"), G("sp/misc_cineboom", teil=(3.12, 7.6))]
ATEM = [S("esc/4-205526-A-23", 400, 6000, 4, laenge=(0.3, 2.0)), S("esc/3-112557-A-23", 500, 6000, 4, laenge=(0.3, 2.0)), S("esc/2-54962-A-23", 400, 6000, 3, laenge=(0.3, 2.0))]
WEIT = (6.0, 0.64, 4200.0)

# =====================================================================================================================
# Einzelklänge
# =====================================================================================================================

WELT_EINZEL = {
    # ---- Nether --------------------------------------------------------------------------------------------------------
    "nether_scream": E("Etwas schreit hinter dem Feuer", "Something screams beyond the fire", 144, [G("ms/undead_moan_01", ton=0.7, aus=0.5), G("ms/undead_moan_03", ton=0.78, aus=0.5), G("ms/undead_moan_04", ton=0.66, aus=0.4),
                       S("ms/peacock_02", 600, 5000, 1, laenge=(0.4, 3.0), ton=0.48), G("ms/elephant_trumpet", ton=0.5, aus=0.6), S("esc/1-26806-A-1", 500, 4000, 1, laenge=(0.6, 3.4), ton=0.4), S("esc/3-107219-A-1", 500, 4000, 1, laenge=(0.6, 3.4), ton=0.36), S("ms/coyote_howl", 400, 3000, 1, laenge=(0.6, 3.6), pause=0.6, ton=0.42), S("ms/hyena_02", 300, 4000, 1, laenge=(0.4, 3.0), ton=0.5)],
                       soll=8, raum=SCHLUND, fern=85, laut=-21),
    "nether_crack": E("Der Fels reißt", "The rock splits", 88, FELS + STEINE + [G("lu/icecrack", teil=(0, 1.4))], soll=7, raum=GROTTE, fern=22, laut=-19, reihe=koerner((1.2, 2.2), 15, ton=(0.26, 0.8), abfall=2.8, grollen=1.5)),
    "ember_fall": E("Glut rieselt", "Embers trickle down", 28, STEINE + [G("ms/fire_crackle", teil=(0, 0.8))], soll=6, raum=(1.8, 0.24), laut=-25, reihe=koerner((1.6, 2.8), 42, ton=(0.9, 1.9), abfall=1.1, anlauf=0.4)),
    "chain": E("Ketten klirren", "Chains rattle", 48, [G("rd/chain_01"), G("rd/chain_02"), G("rd/chain_03"), G("ts/handcuffs-metal-open-01"), G("ts/handcuffs-metal-lock-02")], soll=7, raum=GROTTE, fern=25, laut=-23,
               reihe=koerner((0.9, 2.0), 12, ton=(0.4, 0.7), abfall=1.3, anlauf=0.12, haufen=0.9)),
    "piglin_drum": E("Trommeln der Piglins", "Piglin drums", 160, [G("or/bassdrum1_hit_0010"), G("or/bassdrum3_hit_0014"), G("or/tom1_hit_0001"), G("or/tom2_hit_0001"), G("or/framedrum_hit_0014"), G("or/framedrum_hit_0006")], soll=6, raum=SCHLUND, fern=70,
                     laut=-19, reihe=trommeln),
    "piglin_grunt": E("Ein Grunzen hinter der Mauer", "A grunt behind the wall", 56, [S("esc/1-208757-A-2", 100, 3000, 2, laenge=(0.3, 1.8), hoch=70, ton=0.72), S("esc/2-158746-A-2", 90, 3000, 2, laenge=(0.3, 1.8), hoch=70, ton=0.7),
                      S("esc/5-103415-A-2", 120, 3000, 2, laenge=(0.3, 1.8), hoch=70, ton=0.7), S("esc/3-253081-A-2", 90, 2500, 1, laenge=(0.3, 1.8), hoch=70, ton=0.75)], soll=7, raum=GROTTE, fern=35, laut=-22),
    "hammer_far": E("Jemand schmiedet, weit weg", "Someone is forging, far away", 88, [G("ts/metal-hammer-hit-01", teil=(0, 1.5), ton=0.8), G("ts/metal-hammer-hit-02", teil=(0, 1.4), ton=0.85), G("ki/impactMetal_medium_000", ton=0.7), G("ki/impactMetal_medium_002", ton=0.72)],
                    soll=6, raum=GROTTE, fern=55, laut=-21, reihe=takt((2, 5), (0.6, 0.98), schwanken=0.07, ton=(0.92, 1.0))),
    "soul_whisper": E("Seelen flüstern", "Souls whisper", 40, ATEM, soll=9, hoechstens=9, raum=(5.0, 0.6, 5200.0), laut=-24, reihe=fluestern, nach=umgekehrt),

    # ---- End -----------------------------------------------------------------------------------------------------------
    "end_chatter": E("Etwas schnarrt in der Ferne", "Something chitters in the distance", 96, [G("ms/raccoon_chatter", ton=0.55), G("ms/raccoon_chatter_baby_01", ton=0.5), G("ms/raccoon_chatter_baby_02", ton=0.52), S("ms/gorilla_grunt", 300, 3000, 3, laenge=(0.3, 1.6), ton=1.25)],
                     soll=8, raum=(4.5, 0.55, 5200.0), fern=30, laut=-22, nach=umgekehrt),
    "end_blink": E("Etwas verschwindet", "Something vanishes", 80, [G("ms/woosh_02"), G("ms/woosh_03"), G("rd/item_gem_02"), G("rd/item_gem_03"), G("rd/item_gem_04")], soll=6, raum=(3.8, 0.52, 8000.0), laut=-22, reihe=blinzeln),
    "void_fall": E("Ein Brocken stürzt ins Nichts", "A boulder drops into nothing", 104, FELS + STEINE + [G("ms/wind", teil=(0, 15))], soll=6, raum=(5.0, 0.5, 3200.0), fern=28, laut=-20, reihe=absturz),
    "purpur_chime": E("Purpur klingt", "Purpur rings", 44, [G("or/tubular_hit_0012", ton=0.75, teil=(0, 3.0)), G("or/glock_hit_0006", ton=0.5, teil=(0, 2.5)), G("sp/perc_bell", ton=0.4, teil=(0, 3.0)), G("sp/ambi_glass_rub", teil=(0.2, 2.6), ton=0.8, ein=0.6, aus=1.2)], soll=7,
                      raum=(5.5, 0.6, 7000.0), laut=-26, reihe=takt((1, 3), (0.4, 0.9), schwanken=0.4, laut=(0.3, 1.0), ton=(0.72, 1.1))),
    "shulker_clack": E("Etwas klappert in seiner Schale", "Something clatters in its shell", 36, [G(k, ton=1.2) for k in ki("impactWood_light", 0, 1, 2, 3)] + [G(k, ton=1.5) for k in ki("impactPlank_medium", 0, 2)], soll=7, raum=HALLE, laut=-24,
                       reihe=takt((2, 6), (0.09, 0.2), schwanken=0.3, ton=(0.86, 1.15))),

    # ---- Schattenwelt, Leere, Abgrund ----------------------------------------------------------------------------------
    "giant_step": E("Ein riesiger Schritt", "A gigantic footstep", 176, DUMPF + STEINE + [G("sp/misc_cineboom", teil=(3.14, 6.0))], soll=8, raum=(4.2, 0.42, 1900.0), fern=55, laut=-17, reihe=schritt, kurz=5.0),
    "giant_breath": E("Etwas Riesiges atmet", "Something gigantic breathes", 144, [S("esc/1-53444-A-28", 40, 1500, 3, laenge=(0.6, 2.6), hoch=30, ton=0.34), S("esc/3-130998-B-28", 40, 1200, 2, laenge=(0.6, 2.6), hoch=30, ton=0.36), S("esc/4-191297-A-28", 40, 1200, 2, laenge=(0.6, 2.6), hoch=30, ton=0.34)],
                      soll=6, raum=(4.6, 0.5, 1600.0), fern=60, laut=-20),
    "world_crack": E("Die Welt reißt auf", "The world tears open", 256, RISSE, soll=4, raum=(6.0, 0.45, 5200.0), laut=-14, reihe=weltriss(1.0), kurz=8.0),
    "world_swell": E("Etwas zieht sich zusammen", "Something draws together", 176, [G("ms/thunder_02", teil=(0.0, 3.4), ton=0.72), G("or/suscymbal_hit_0004", teil=(0, 3.2), ton=0.7), G("or/gong1_hit_0002", teil=(0, 3.4), ton=0.8), G("sp/ambi_dark_woosh", ton=0.8)], soll=4,
                     raum=(3.0, 0.3, 3000.0), laut=-20, nach=ziehen),
    "reverse_song": E("Ein Lied läuft rückwärts", "A song runs backwards", 144, [S("li/robin", 1500, 7000, 2, laenge=(0.6, 4.0), pause=0.6, ton=0.36), G("sp/ambi_choir", ton=0.62), G("sp/ambi_choir", ton=0.74), S("ms/wolf_howl", 300, 1800, 1, laenge=(1.0, 4.5), pause=1.0, ton=0.95), S("ms/parrot_whistle", 900, 6000, 1, laenge=(0.5, 3.0), ton=0.4),
                      S("li/humpback", 90, 2400, 2, laenge=(1.6, 4.5), pause=0.8, ueber=7, hoch=70, ton=1.3)], soll=8, raum=WEIT, laut=-22, nach=umgekehrt),

    # ---- Feenreich -----------------------------------------------------------------------------------------------------
    "fae_choir": E("Feen singen", "Fae voices sing", 80, [G("sp/ambi_choir")], soll=4, raum=(5.5, 0.55, 8000.0), laut=-25, reihe=singe()),
    "plant_chime": E("Eine Blume klingt", "A flower chimes", 12, [G("or/harp_pluck_0017"), G("or/glock_hit_0012"), G("or/harp_pluck_0014"), G("or/glock_hit_0000")], soll=4, hoechstens=4, raum=(2.4, 0.32, 9000.0), laut=-25, nach=stimme(523.25)),
    "mushroom_hum": E("Ein Pilz brummt", "A mushroom hums", 12, [G("or/celli_pizz_0015"), G("or/celli_pizz_0014"), G("or/celli_pizz_0046"), G("or/celli_pizz_0000")], soll=4, hoechstens=4, raum=(1.8, 0.25, 2600.0), laut=-23, nach=stimme(196.0, 1.1)),

    # ---- Meer ----------------------------------------------------------------------------------------------------------
    "whale_song": E("Ein Wal singt", "A whale sings", 160, [S("li/humpback", 90, 2400, 8, laenge=(1.4, 5.0), pause=0.8, ueber=7, hoch=60, ton=0.92, ein=0.2, aus=0.6)], soll=8, raum=(5.0, 0.5, 3400.0), laut=-20),
    "deep_giant": E("Etwas Riesiges gleitet unter dir", "Something vast glides beneath you", 112, [S("li/humpback", 90, 1400, 3, laenge=(1.6, 5.0), pause=0.8, ueber=7, hoch=60, ton=0.3, ein=0.6, aus=1.4), G("ms/lion_bellow", ton=0.24, ein=0.8, aus=1.6), G("ms/whale", ton=0.34, ein=0.6, aus=1.4)], soll=5,
                    raum=(5.5, 0.5, 1300.0), fern=60, laut=-18),
    "sub_creak": E("Der Druck der Tiefe knackt", "The pressure of the deep creaks", 72, [G("lu/icecrack", teil=(0, 1.6), ton=0.3), S("ms/tree_creak", 60, 3000, 2, laenge=(0.5, 3.0), pause=0.5, hoch=40, ton=0.34), S("esc/4-160036-A-33", 50, 2500, 2, laenge=(0.4, 2.4), hoch=40, ton=0.34)], soll=6,
                   raum=(4.8, 0.5, 2000.0), fern=45, laut=-21, kurz=5.0),
    "dive_bubbles": E("Blasen steigen auf", "Bubbles rise", 24, [S("lu/scuba", 150, 3000, 6, laenge=(0.4, 2.4), pause=0.25, ueber=6, ton=1.25), S("esc/4-168868-A-17", 250, 3500, 2, laenge=(0.3, 1.8), ton=0.8)], soll=7, laut=-24),

    "fish_dart": E("Ein Fischschwarm huscht vorbei", "A shoal of fish darts by", 30,
                   [S("esc/3-164592-A-15", 200, 6000, 2, laenge=(0.15, 0.9)), S("esc/3-164593-A-15", 200, 6000, 2, laenge=(0.15, 0.9)), S("esc/3-164594-A-15", 200, 6000, 2, laenge=(0.15, 0.9)),
                    S("esc/3-164595-A-15", 200, 6000, 2, laenge=(0.15, 0.9))],
                   soll=7, raum=(1.6, 0.2, 1500.0), fern=14, laut=-25, reihe=koerner((0.7, 1.3), 34, ton=(0.7, 1.5), abfall=1.05, anlauf=0.35, haufen=0.9)),
    "swim_stroke": E("Ein Schwimmzug", "A swimming stroke", 12,
                     [G("ms/woosh_01", ton=0.42, ein=0.12, aus=0.3), G("ms/woosh_02", ton=0.4, ein=0.12, aus=0.3), G("ms/woosh_04", ton=0.4, ein=0.12, aus=0.3),
                      S("esc/3-164593-A-15", 90, 900, 1, laenge=(0.2, 0.9), ton=0.6), S("esc/3-164595-A-15", 90, 900, 1, laenge=(0.2, 0.9), ton=0.55)],
                     soll=8, raum=(1.2, 0.12, 700.0), laut=-29, kurz=1.2, reihe=schwimmzug),
    "pebble_roll": E("Kiesel rollen am Grund", "Pebbles roll along the bed", 24, STEINE, soll=7, raum=(1.8, 0.25, 1800.0), fern=12, laut=-25,
                     reihe=koerner((0.6, 1.5), 17, ton=(0.45, 0.95), abfall=1.15, anlauf=0.25)),
    "ruin_song": E("Gesang aus der Tiefe", "Singing from the deep", 72, [G("sp/ambi_choir")], soll=6, raum=(6.5, 0.7, 1900.0), fern=30, laut=-24,
                   reihe=singe((4.6, 6.6), ((0.667, 1.0), (0.6655, 0.8), (1.0, 0.45), (1.334, 0.22)), ein=1.5, aus=2.4)),

    # ---- Dungeons ------------------------------------------------------------------------------------------------------
    "boss_breath": E("Etwas Mächtiges atmet hinter der Mauer", "Something mighty breathes beyond the wall", 72, [S("esc/3-151557-B-28", 40, 2000, 3, laenge=(0.6, 2.6), hoch=32, ton=0.46), S("esc/2-114609-B-28", 40, 1500, 2, laenge=(0.6, 2.6), hoch=32, ton=0.44),
                     G("ms/leopard_saw_01", teil=(0, 2.4), ton=0.42, aus=0.5), G("ms/leopard_saw_03", teil=(0, 2.4), ton=0.42, aus=0.5), S("esc/5-261464-A-23", 100, 5000, 2, laenge=(0.6, 2.4), hoch=40, ton=0.4)], soll=8, raum=GROTTE, fern=26, laut=-19),
    "boss_heart": E("Ein Herz schlägt hinter der Mauer", "A heart beats beyond the wall", 56, DUMPF, soll=4, raum=(1.6, 0.2, 900.0), laut=-19, reihe=herz),
    "trap_tick": E("Etwas klickt im Boden", "Something clicks beneath the floor", 18, [G("rd/lock_01"), G("rd/lock_02"), G("rd/lock_03"), G("ms/watch_tick", teil=(0, 0.3), ton=0.7)], soll=6, raum=(1.4, 0.2), laut=-24, reihe=takt((3, 6), (0.2, 0.34), schwanken=0.05, ton=(0.76, 0.9))),
    "trap_hiss": E("Es zischt aus der Wand", "A hiss from the wall", 18, [G("ts/compressed-air-spray-01", ton=0.5, ein=0.12, aus=0.4), G("ts/compressed-air-spray-02", teil=(0, 1.3), ton=0.52, ein=0.15, aus=0.6), S("ms/cobra_01", 1500, 9000, 2, laenge=(0.3, 1.8), ton=0.8)], soll=5, raum=(1.5, 0.2),
                   laut=-26),
    "door_scratch": E("Etwas kratzt nebenan", "Something scratches next door", 36, [G("ts/handsaw-knife-scrape-01", ton=0.6), G("ts/handsaw-knife-scrape-02", ton=0.55), G("ms/scrape_02", ton=0.9), G("ms/scrape_04", ton=0.9), G("ms/scrape_08", ton=0.85)], soll=7, raum=HALLE, fern=15, laut=-21,
                      reihe=takt((2, 5), (0.28, 0.6), schwanken=0.2, ton=(0.8, 1.05))),
    "door_snort": E("Ein Schnaufen von nebenan", "A snort from next door", 44, [G("ms/leopard_snort", ton=0.66, aus=0.2), S("ms/gorilla_grunt", 300, 3000, 2, laenge=(0.3, 1.6), ton=0.6), G("ms/bear_01", ton=0.66, aus=0.3), S("esc/2-166644-A-2", 100, 3000, 2, laenge=(0.3, 1.6), hoch=60, ton=0.6)],
                    soll=7, raum=HALLE, fern=24, laut=-21),
    "dungeon_moan": E("Ein Stöhnen in den Gängen", "A moan in the halls", 104, [G("ms/undead_moan_01", ton=0.86, aus=0.4), G("ms/undead_moan_02", ton=0.8, aus=0.4), G("ms/undead_moan_03", ton=0.88, aus=0.4), G("ms/undead_moan_04", ton=0.82, aus=0.3)], soll=7, raum=GROTTE, fern=65, laut=-21),

    # ---- Bis 2.0 Vorschau 7 am Rechner gebaut, jetzt aus Aufnahmen -------------------------------------------------------
    "crystal_chime": E("Kristalle klingen", "Crystals chime", 32, [G("rd/item_gem_02", ton=0.6), G("rd/item_gem_04", ton=0.55), G("ki/impactGlass_light_000", ton=0.8), G("or/glock_hit_0006", ton=0.75, teil=(0, 2.0)), G("or/glock_hit_0011", ton=0.7, teil=(0, 2.0))], soll=7, raum=(4.4, 0.5, 9000.0),
                       laut=-25, reihe=takt((2, 5), (0.12, 0.5), schwanken=0.5, laut=(0.25, 1.0), ton=(0.7, 1.35))),
    "dragon_far": E("Ein Drache brüllt in der Ferne", "A dragon roars in the distance", 176, [G("ms/lion_bellow", ton=0.42, aus=0.5), G("ms/tiger_roar_01", ton=0.4, aus=0.5), G("ms/leopard_roar_02", ton=0.36, aus=0.5), G("ms/leopard_roar_04", ton=0.38, aus=0.5), G("ms/gorilla_roar", ton=0.38, aus=0.5),
                    G("rd/creature_roar_03", ton=0.55, aus=0.4), G("ms/elephant_trumpet", ton=0.32, aus=0.8)], soll=7, raum=(4.8, 0.5, 3400.0), fern=70, laut=-17),
    "dragon_wings": E("Gewaltige Schwingen schlagen", "Vast wings beat", 72, [G("ms/woosh_01", ton=0.5), G("ms/woosh_04", ton=0.3)], soll=5, fern=20, laut=-19, reihe=flattern(1.7, (3.0, 4.4))),
    "shadow_call": E("Etwas ruft aus den Schatten", "Something calls from the shadows", 128, [S("ms/coyote_howl", 400, 3000, 1, laenge=(0.6, 3.6), pause=0.6, ton=0.46), S("esc/3-107219-A-1", 500, 4000, 1, laenge=(0.6, 3.4), ton=0.27), S("lu/wolves", 300, 1800, 1, laenge=(1.0, 4.0), pause=0.8, ton=0.5), S("ms/wolf_howl", 300, 1800, 1, laenge=(1.0, 4.5), pause=1.0, ton=0.42), S("ms/peacock_02", 600, 5000, 1, laenge=(0.4, 3.0), ton=0.4)], soll=6,
                     raum=SCHLUND, fern=60, laut=-20),
    "soul_voices": E("Verlorene Stimmen murmeln", "Lost voices murmur", 56, ATEM, soll=7, hoechstens=7, raum=(5.5, 0.65, 4200.0), laut=-23, reihe=lambda e, r: lege([fluestern(e, r) for _ in range(3)], [0.0, float(r.uniform(0.3, 0.9)), float(r.uniform(0.8, 1.6))], [1.0, 0.7, 0.5], [0.8, 0.66, 0.92])),
    "soul_wail": E("Eine Seele klagt", "A soul laments", 96, [G("ms/undead_moan_01", ton=0.92, aus=0.4), G("ms/undead_moan_03", ton=0.96, aus=0.4), S("ms/coyote_howl", 400, 3000, 1, laenge=(0.6, 3.6), pause=0.6, ton=0.7), S("lu/wolves", 300, 1800, 2, laenge=(1.0, 4.0), pause=0.8, ton=0.8)], soll=7, raum=(5.5, 0.65, 3600.0), fern=25, laut=-22),
    "sparkle": E("Es glitzert in der Luft", "The air glitters", 18, [G("or/glock_hit_0014", teil=(0, 0.6)), G("or/glock_hit_0016", teil=(0, 0.6)), G("rd/item_gem_04", teil=(0, 0.4)), G("sp/elec_chime", teil=(0, 0.6))], soll=7, raum=(2.8, 0.45, 12000.0), laut=-28,
                 reihe=koerner((0.8, 1.7), 11, ton=(1.0, 2.2), abfall=1.0, anlauf=0.3)),
    "star_song": E("Sterne singen", "Stars sing", 128, [G("sp/ambi_glass_rub", ton=0.5, ein=1.0, aus=1.8), G("sp/ambi_glass_rub", ton=0.75, ein=0.8, aus=1.4), S("li/humpback", 90, 2400, 3, laenge=(1.4, 5.0), pause=0.8, ueber=7, hoch=70, ton=2.1, ein=0.3, aus=0.8)], soll=6, raum=(7.0, 0.7, 9000.0), laut=-25,
                   nach=umgekehrt),
    "steam_vent": E("Dampf zischt aus einer Spalte", "Steam hisses from a vent", 40, [G("ts/compressed-air-spray-01", ton=0.42, ein=0.15, aus=0.6), G("ts/compressed-air-spray-02", ton=0.45, ein=0.3, aus=1.4), G("ts/compressed-air-spray-02", teil=(0.3, 1.9), ton=0.36, ein=0.4, aus=1.6)], soll=6,
                    raum=(1.6, 0.22), laut=-23),
    "void_choir": E("Ein Chor aus dem Nichts", "A choir out of nowhere", 144, [G("sp/ambi_choir")], soll=5, raum=(7.0, 0.68, 3800.0), laut=-23, reihe=singe((5.0, 7.0), ((0.5, 1.0), (0.4985, 0.8), (0.75, 0.45), (0.25, 0.6)), 1.6, 2.6)),
    "warped_creak": E("Verzerrtes Holz ächzt", "Warped wood groans", 40, [S("ms/tree_creak", 60, 4000, 3, laenge=(0.5, 3.0), pause=0.5, hoch=40, ton=0.8), S("esc/5-191497-A-33", 250, 4000, 2, laenge=(0.4, 2.4), ton=0.5), S("esc/2-91912-A-33", 250, 4000, 2, laenge=(0.4, 2.4), ton=0.48)], soll=7,
                      raum=(3.4, 0.44), laut=-23, nach=umgekehrt),
    "world_tear": E("Ein Riss geht durch die Welt", "A rift runs through the world", 160, RISSE, soll=5, raum=(5.0, 0.5, 3600.0), fern=60, laut=-19, reihe=weltriss(0.55), kurz=5.0),
    "zap": E("Es knistert elektrisch", "Electricity crackles", 28, [G("ts/paralyzer-discharge-01", ton=0.62), G("ts/paralyzer-discharge-02", ton=0.58), G("ts/paralyzer-discharge-01", ton=0.46), G("ts/paralyzer-discharge-02", teil=(0.2, 1.1), ton=0.75)], soll=6, raum=(1.3, 0.16, 12000.0), laut=-24),
    "glitch_far": E("Die Welt stottert", "The world stutters", 64, [G("li/robin", teil=(0, 3)), G("or/tubular_hit_0010", teil=(0, 2)), G("ms/clock_tick", teil=(0, 2)), G("sp/ambi_choir"), G("rd/item_gem_04"), G("ts/paralyzer-discharge-02")], soll=8, raum=(2.2, 0.28, 9000.0), laut=-24, reihe=stottern),
}

# =====================================================================================================================
# Schleifen: Was in diesen Welten ringsum in der Luft liegt (einohrig, im Spiel vierfach aufgestellt)
# =====================================================================================================================

WIND16 = esc("16", "2-109371-A", "2-109371-C", "2-104952-A")
SCHNARCH = esc("28", "3-130998-B", "1-53444-A", "4-191297-A")
TICKEN = esc("38", "1-21934-A", "1-21935-A", "2-131943-A", "2-140147-A", "3-142593-A", "4-175945-A", "4-181035-A", "3-170377-A")

WELT_SCHLEIFEN = {
    # ---- Nether und End ------------------------------------------------------------------------------------------------
    "soul_air": W(["ms/wind", "lu/wind"], 40, hoch=60, tief=2400, ton=0.62, korn=(3.6, 5.4), blende=1.8, laut=-29, dazu=folge(mische(("ms/undead_moan_01", 0.5, 0.32, 4), ("ms/undead_moan_03", 0.45, 0.28, 3)), im_raum(4.5, 0.55))),
    "void_pull": W(["sp/ambi_dark_woosh", "sp/ambi_swoosh", "ms/wind"], 30, hoch=30, tief=1100, ton=0.7, korn=(2.4, 3.8), blende=1.4, eben=0.75, laut=-25, dazu=im_raum(3.0, 0.3)),
    "purpur_hum": W(["sp/ambi_glass_hum"], 28, hoch=90, ton=0.5, korn=(3.5, 5.0), blende=1.8, laut=-31, dazu=folge(mische(("or/tubular_hit_0012", 0.75, 0.3, 4), ("sp/ambi_glass_rub", 0.5, 0.2, 2)), im_raum(3.5, 0.4))),
    # ---- Schattenwelt --------------------------------------------------------------------------------------------------
    "shadow_forest": W(["bl/wind", "lu/wind"] + esc("16", "3-136608-A"), 40, hoch=45, tief=1700, ton=0.55, korn=(3.8, 5.6), blende=2.0, laut=-28, dazu=mische(("ms/tree_creak", 0.45, 0.4, 3), ("ms/owl_hoot", 0.4, 0.26, 2), ("esc/4-205526-A-23", 0.45, 0.28, 3))),
    "shadow_wastes": W(["ms/wind"] + WIND16, 42, hoch=42, tief=2300, ton=0.58, korn=(3.6, 5.2), blende=1.8, laut=-27, dazu=mische(("ms/undead_moan_02", 0.3, 0.3, 3), ("sp/ambi_haunted_hum", 0.6, 0.5, 2))),
    "shadow_crystal": W(["sp/ambi_glass_hum"], 40, hoch=85, ton=0.75, korn=(3.4, 5.2), blende=2.0, laut=-30, dazu=folge(mische(("sp/ambi_glass_rub", 0.5, 0.3, 3), ("or/glock_hit_0010", 0.5, 0.25, 5), ("lu/wind", 0.6, 0.55, 2)), im_raum(4.0, 0.45))),
    "shadow_marsh": W(esc("4", "4-99193-A", "4-99193-B", "5-237499-A"), 36, hoch=110, tief=3400, ton=0.5, eben=0.4, korn=(3.0, 4.6), blende=1.2, laut=-29, dazu=mische(("lu/wind", 0.5, 0.7, 2), ("esc/4-168155-A-15", 0.5, 0.35, 5))),
    "shadow_peaks": W(["ms/wind"] + esc("16", "3-117504-A", "3-117504-B"), 40, hoch=42, ton=0.66, korn=(3.2, 4.8), blende=1.6, laut=-26, dazu=mische(("sp/ambi_dark_woosh", 0.6, 0.5, 3))),
    "shadow_glimmer": W(["bl/summer-night"], 40, hoch=320, ton=0.5, eben=0.4, korn=(4.0, 6.0), blende=1.6, laut=-31, dazu=mische(("sp/ambi_glass_hum", 1.0, 0.7, 3), ("or/glock_hit_0012", 1.0, 0.22, 7))),
    "shadow_sea": W(["bl/waves"], 48, hoch=38, tief=2600, ton=0.62, eben=0.1, korn=(6.0, 8.0), blende=2.0, laut=-26, dazu=mische(("li/humpback", 0.4, 0.28, 2), ("sp/ambi_drone", 0.4, 0.4, 2))),
    "shadow_isles": W(["lu/wind"] + esc("16", "4-163609-A", "4-163608-B"), 38, hoch=55, ton=0.74, korn=(3.0, 4.6), blende=1.6, laut=-28, dazu=mische(("ms/woosh_04", 0.3, 0.55, 4))),
    "shadow_depths": W(["sp/ambi_haunted_hum", "sp/ambi_dark_woosh", "lu/wind"], 46, hoch=28, tief=900, ton=0.46, korn=(4.5, 6.5), blende=2.2, laut=-28, dazu=mische(("ms/undead_moan_03", 0.28, 0.34, 3), ("ki/impactSoft_heavy_001", 0.3, 0.7, 6))),
    "whispers": W(esc("23", "4-205526-A", "3-112557-A", "2-54962-A", "3-112557-B", "4-205526-B"), 30, hoch=620, tief=5200, ton=0.92, eben=0.0, korn=(0.8, 1.6), blende=0.3, laut=-34, dazu=im_raum(3.6, 0.5)),
    # ---- Leere ---------------------------------------------------------------------------------------------------------
    "void_hum": W(["sp/ambi_drone", "sp/ambi_lunar_land", "sp/ambi_haunted_hum"], 48, hoch=28, tief=1300, ton=0.42, korn=(5.0, 7.0), blende=2.4, laut=-28, dazu=mische(("or/gong1_hit_0002", 0.3, 0.45, 3), ("or/bass_sus_0003", 0.25, 0.4, 2))),
    "void_wind": W(["sp/ambi_swoosh", "ms/woosh_01", "ms/woosh_03"], 40, hoch=38, tief=1900, ton=0.3, korn=(3.0, 5.0), blende=1.7, laut=-29, dazu=im_raum(5.0, 0.55)),
    "void_crystal": W(["sp/ambi_glass_rub", "sp/ambi_glass_hum"], 40, hoch=120, korn=(2.4, 4.0), blende=1.5, laut=-31, dazu=folge(mische(("or/glock_hit_0008", 0.5, 0.3, 6), ("sp/perc_bell", 0.35, 0.2, 4)), im_raum(5.0, 0.5))),
    "void_ruins": W(["sp/ambi_choir"], 44, hoch=60, tief=1700, ton=0.4, korn=(2.4, 3.4), blende=1.4, laut=-30, dazu=folge(mische(("ms/scrape_02", 0.3, 0.3, 4), ("or/tubular_hit_0010", 0.3, 0.25, 3)), im_raum(5.0, 0.55))),
    "void_stardust": W(["sp/ambi_lunar_land"], 40, hoch=420, ton=0.8, korn=(3.0, 5.0), blende=1.7, laut=-32, dazu=folge(mische(("or/glock_hit_0014", 1.2, 0.3, 10), ("sp/elec_chime", 0.5, 0.2, 3)), im_raum(4.0, 0.5))),
    "void_remnants": W(["bl/birds"], 42, hoch=420, tief=3200, ton=0.7, eben=0.4, korn=(4.0, 6.0), blende=1.4, laut=-31, dazu=folge(mische(("esc/3-139109-A-46", 0.6, 0.45, 2), ("esc/4-156827-A-46", 0.7, 0.35, 2), ("bl/summer-night", 0.7, 0.4, 2)), rueckwaerts, im_raum(5.0, 0.6))),
    # ---- Feenreich -----------------------------------------------------------------------------------------------------
    "fae_air": W(["bl/birds"], 42, hoch=1700, ton=1.32, eben=0.4, korn=(3.6, 5.6), blende=1.0, laut=-32, dazu=folge(mische(("or/harp_pluck_0020", 1.0, 0.4, 8), ("or/glock_hit_0010", 1.0, 0.22, 6), ("sp/ambi_glass_hum", 1.5, 0.45, 2)), im_raum(2.8, 0.4))),
    "fae_night": W(["bl/summer-night"], 40, hoch=900, ton=1.25, eben=0.4, korn=(4.0, 6.0), blende=1.2, laut=-32, dazu=folge(mische(("sp/ambi_choir", 1.0, 0.5, 5), ("or/harp_pluck_0012", 1.0, 0.3, 6)), im_raum(3.2, 0.42))),
    # ---- Abgrund -------------------------------------------------------------------------------------------------------
    "abyss_chaos": W(["ms/thunder_01", "ms/thunder_02", "ms/thunder_03", "sp/ambi_dark_woosh"], 48, hoch=28, tief=1700, ton=0.45, korn=(3.6, 5.6), blende=2.0, eben=0.75, laut=-26,
                     dazu=mische(("ts/metal-knife-scrape-02", 0.2, 0.35, 4), ("lu/icecrack", 0.3, 0.45, 5), ("ms/undead_moan_01", 0.25, 0.3, 3))),
    "earth_rumble": W(esc("19", "4-161519-A", "2-39945-A", "3-123224-A"), 40, hoch=24, tief=340, ton=0.4, korn=(4.0, 6.0), blende=2.0, eben=0.8, laut=-27),
    "storm_charge": W(["ts/paralyzer-discharge-02", "sp/ambi_soft_buzz"], 24, hoch=60, tief=4200, ton=0.46, korn=(0.5, 0.9), blende=0.2, laut=-31, dazu=mische(("esc/2-39945-A-19", 0.5, 1.0, 2))),
    # ---- Unter Wasser --------------------------------------------------------------------------------------------------
    "under_sea": W(["en/water1", "en/water2", "en/water3", "en/water4"], 38, hoch=36, tief=560, ton=0.55, korn=(3.6, 5.6), blende=1.8, laut=-28, dazu=mische(("lu/scuba", 0.6, 0.35, 3), ("li/humpback", 0.7, 0.2, 1))),
    "deep_water": W(["sp/ambi_drone", "sp/ambi_dark_woosh", "en/water2"], 44, hoch=24, tief=300, ton=0.5, korn=(4.5, 6.5), blende=2.2, laut=-28, dazu=folge(mische(("li/humpback", 0.35, 0.35, 2), ("lu/icecrack", 0.25, 0.3, 3)), im_raum(4.0, 0.45))),
    "river_under": W(["bl/stream", "en/water1", "en/water4"], 34, hoch=42, tief=950, ton=0.58, eben=0.4, korn=(3.0, 4.6), blende=1.4, laut=-27, dazu=mische(("esc/4-174797-A-15", 0.5, 0.3, 5))),
    "swamp_under": W(["esc/4-182839-A-17", "esc/3-142349-A-17", "en/water2"], 32, hoch=38, tief=640, ton=0.34, eben=0.35, korn=(2.6, 4.2), blende=1.2, laut=-29,
                     dazu=mische(("esc/3-156907-A-15", 0.35, 0.5, 5))),
    "rain_under": W(esc("10", "2-73260-A", "2-117625-A", "2-82367-A"), 26, hoch=70, tief=1300, ton=0.62, korn=(2.6, 4.2), blende=1.0, laut=-27, dazu=im_raum(1.6, 0.25)),
    "boat_wash": W(["bl/boat"], 28, hoch=50, tief=1700, ton=0.8, eben=0.3, korn=(3.6, 5.2), blende=1.0, laut=-27),
    # ---- Dungeons ------------------------------------------------------------------------------------------------------
    "crypt_air": W(["lu/wind"] + esc("16", "2-104952-A"), 42, hoch=38, tief=760, ton=0.6, korn=(3.6, 5.4), blende=1.8, laut=-30, dazu=folge(mische(("ms/undead_moan_04", 0.45, 0.32, 2), ("esc/3-166326-A-15", 0.7, 0.25, 4)), im_raum(4.0, 0.5))),
    "forge_air": W(["bl/fireplace", "ms/fire_crackle"], 34, hoch=28, tief=1600, ton=0.45, korn=(2.6, 4.2), blende=1.2, laut=-27, dazu=mische(("ts/metal-hammer-hit-02", 0.5, 0.6, 4), ("esc/1-53444-A-28", 0.6, 0.5, 3), ("en/lava1", 1.2, 0.7, 2))),
    "ice_air": W(["sp/ambi_glass_hum"] + esc("16", "3-117504-A"), 40, hoch=75, tief=2800, ton=0.6, korn=(3.4, 5.2), blende=1.8, laut=-31, dazu=folge(mische(("lu/icecrack", 0.4, 0.45, 4), ("sp/ambi_glass_rub", 0.4, 0.25, 2)), im_raum(4.0, 0.4))),
    "sunken_air": W(esc("11", "5-200461-A", "5-200461-B"), 38, hoch=34, tief=760, ton=0.55, eben=0.35, korn=(3.4, 4.8), blende=1.2, laut=-29, dazu=folge(mische(("esc/2-64963-A-15", 0.8, 0.35, 5), ("li/humpback", 0.4, 0.25, 1)), im_raum(4.0, 0.5))),
    "tomb_air": W(["lu/desertwind"], 40, hoch=55, tief=1000, ton=0.55, korn=(3.6, 5.4), blende=1.8, laut=-31, dazu=mische(("ms/node_step_sand.1", 0.8, 0.35, 8), ("sp/ambi_haunted_hum", 0.5, 0.55, 2))),
    "nest_air": W(esc("7", "5-198278-B", "5-198278-C") + ["ms/bees"], 34, hoch=55, tief=1900, ton=0.38, korn=(2.6, 4.2), blende=1.2, laut=-30, dazu=mische(("esc/4-181707-A-32", 0.8, 0.45, 8), ("ms/cicada_04", 0.3, 0.3, 3))),
    "fungal_air": W(SCHNARCH, 40, hoch=36, tief=1100, ton=0.36, eben=0.35, korn=(3.6, 5.4), blende=1.6, laut=-31, dazu=folge(mische(("esc/2-64963-A-15", 0.9, 0.35, 7), ("esc/4-182839-A-17", 0.5, 0.4, 3)), im_raum(2.6, 0.4))),
    "clock_air": W(TICKEN, 30, hoch=140, ton=0.8, eben=0.0, rausch=0.8, korn=(3.0, 4.6), blende=0.4, laut=-31, dazu=folge(mische(("ts/metal-hammer-hit-01", 0.4, 0.4, 2), ("ms/scrape_05", 0.4, 0.3, 3)), im_raum(3.0, 0.42))),
    # ---- Arenen --------------------------------------------------------------------------------------------------------
    "maw_air": W(SCHNARCH, 42, hoch=24, tief=560, ton=0.25, eben=0.3, korn=(4.0, 6.0), blende=1.6, laut=-27, dazu=mische(("ki/impactSoft_heavy_002", 0.3, 1.1, 14), ("esc/4-182839-A-17", 0.3, 0.6, 4))),
    "error_air": W(["sp/ambi_soft_buzz", "ts/paralyzer-discharge-02", "sp/ambi_lunar_land"], 28, hoch=50, tief=4200, ton=0.7, eben=0.3, korn=(0.15, 0.6), blende=0.04, laut=-31, dazu=mische(("esc/3-155568-A-32", 1.6, 0.3, 4), ("sp/ambi_choir", 0.3, 0.4, 2))),
    "creation_air": W(["sp/ambi_choir"], 42, hoch=120, ton=0.8, korn=(1.0, 1.4), blende=0.5, laut=-31, dazu=folge(mische(("or/harp_pluck_0016", 1.0, 0.35, 8), ("or/glock_hit_0012", 1.0, 0.22, 6)), im_raum(4.0, 0.5))),
}
