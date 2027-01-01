"""
Welche Aufnahme zu welchem Klang der Umgebung wird (für ``aufnahmen.py``). ``S`` schneidet Rufe aus einer Aufnahme (Tonbereich von–bis, höchstens n),
``E`` macht daraus einen Satz Einzelklänge (Untertitel, Reichweite in Blöcken), ``W`` webt eine nahtlose Schleife.
"""
from __future__ import annotations

from dataclasses import dataclass
from typing import Any, Callable

import numpy as np

from aufnahme_dsp import SR, band, fern, hoch, pegelkurve, raender, raum, tief, tonhoehe, zerstreue


@dataclass
class Schnitt:
    quelle: str
    von: float
    bis: float
    n: int = 2
    hoch: float = 0
    tief: float = 0
    laenge: tuple = (0.3, 3.6)
    pause: float = 0.35
    ueber: float = 10.0
    rausch: float = 1.0
    teil: tuple | None = None
    ton: float = 1.0
    ganz: bool = False
    vor: float = 0.03
    nach: float = 0.12
    ein: float = 0.012
    aus: float = 0.09


@dataclass
class Einzel:
    de: str
    en: str
    weit: int
    schnitte: list
    soll: int = 4
    hoechstens: int = 8
    raum: tuple | None = None
    fern: float = 0
    laut: float = -20.0
    reihe: Callable | None = None
    nach: Callable | None = None
    kurz: float = 8.0            # länger wird keiner (Sekunden)


@dataclass
class Schleife:
    quellen: list
    sekunden: float
    hoch: float = 0
    tief: float = 0
    rausch: float = 0.0
    ton: float = 1.0
    korn: tuple = (2.0, 3.4)
    blende: float = 0.8
    eben: float = 0.6
    laut: float = -26.0
    lang: bool = False           # eine lange Aufnahme am Stück (nur Anfang und Ende verblendet)
    wechsel: bool = False        # die Aufnahmen nacheinander statt alle zugleich (Wellen, ein einzelnes Insekt)
    tiefe: float = 0.6           # wie sehr die Schichten abwechselnd vortreten

    teil: tuple | None = None
    dazu: Callable | None = None


def S(quelle: str, von: float = 200, bis: float = 9000, n: int = 2, **k: Any) -> Schnitt:
    k.setdefault("hoch", von * 0.8)
    return Schnitt(quelle, von, bis, n, **k)


def G(quelle: str, **k: Any) -> Schnitt:
    """Die ganze Aufnahme (oder ihr ``teil``)."""
    return Schnitt(quelle, 60, 12000, 1, ganz=True, **k)


def E(de: str, en: str, weit: int, schnitte: list, **k: Any) -> Einzel:
    return Einzel(de, en, weit, schnitte, **k)


def W(quellen: list, sekunden: float, **k: Any) -> Schleife:
    return Schleife(quellen, sekunden, **k)


# =====================================================================================================================
# Kleine Handwerker: aus einzelnen Lauten eine Folge legen
# =====================================================================================================================

def lege(stuecke: list, zeiten: list, laut: list, ton: list) -> np.ndarray:
    teile = [tonhoehe(s, t) * v for s, v, t in zip(stuecke, laut, ton)]
    n = max(int(z * SR) + len(t) for z, t in zip(zeiten, teile)) + 1
    aus = np.zeros(n)
    for z, t in zip(zeiten, teile):
        a = int(z * SR)
        aus[a:a + len(t)] += t
    return aus


def takt(wie_oft, abstand, *, schwanken: float = 0.06, laut=(0.7, 1.0), ton=(0.96, 1.04)) -> Callable:
    """Gleichmäßige Folge (Klopfen, Spitzhacke, Schritte): immer derselbe Laut oder benachbarte."""
    def f(einzeln: list, r) -> np.ndarray:
        n = int(r.integers(wie_oft[0], wie_oft[1] + 1))
        weit = r.uniform(*abstand)
        kern = int(r.integers(len(einzeln)))
        teile = [einzeln[(kern + int(r.integers(0, 2))) % len(einzeln)] for _ in range(n)]
        zeiten = [i * weit + r.uniform(-schwanken, schwanken) * weit for i in range(n)]
        zeiten = [z - min(zeiten) for z in zeiten]
        return lege(teile, zeiten, [r.uniform(*laut) for _ in range(n)], [r.uniform(*ton) for _ in range(n)])
    return f


def koerner(dauer, dichte, *, ton=(0.5, 1.2), abfall: float = 2.2, anlauf: float = 0.05, grollen: float = 0.0, haufen: float = 0.5) -> Callable:
    """Geröll, Sand, Kiesel: viele kleine Körner echter Steine, erst dicht, dann auslaufend."""
    def f(einzeln: list, r) -> np.ndarray:
        t = r.uniform(*dauer)
        n = max(3, int(dichte * t * r.uniform(0.8, 1.2)))
        orte = np.sort(t * (r.random(n) ** abfall))
        schub = np.cumsum(r.random(n) < haufen * 0.2)
        zeiten = [float(o + 0.05 * (schub[i] % 5)) for i, o in enumerate(orte)]
        laut = [float((0.25 + 0.75 * r.random() ** 2) * np.exp(-1.6 * z / t) * min(1.0, 0.3 + z / max(anlauf, 1e-3))) for z in zeiten]
        teile = [einzeln[int(r.integers(len(einzeln)))] for _ in range(n)]
        x = lege(teile, zeiten, laut, [float(r.uniform(*ton)) for _ in range(n)])
        if grollen > 0:
            tiefer = tief(tonhoehe(x[:int(len(x) * 0.45)], 0.32), 170, 3)
            tiefer = raender(tiefer[:len(x) + SR // 2], 0.02, 0.8)
            y = np.zeros(max(len(x), len(tiefer)))
            y[:len(x)] += x
            y[:len(tiefer)] += tiefer * grollen * np.sqrt(np.mean(x * x)) / (np.sqrt(np.mean(tiefer * tiefer)) + 1e-12)
            x = raender(y, 0.01, 0.5)
        return x
    return f


def fluestern(einzeln: list, r) -> np.ndarray:
    """Aus echtem Atem ein Flüstern ohne Worte: Silben mit wandernden Vokalen."""
    vokale = [(730, 1090, 2440), (530, 1840, 2480), (270, 2290, 3010), (570, 840, 2410), (300, 870, 2240), (490, 1350, 1690)]
    teile, zeiten, z = [], [], 0.0
    for _ in range(int(r.integers(3, 7))):
        q = einzeln[int(r.integers(len(einzeln)))]
        n = int(r.uniform(0.14, 0.42) * SR)
        if len(q) <= n + 10:
            q = np.concatenate([q, q[::-1], q])
        a = int(r.integers(0, len(q) - n))
        s = q[a:a + n] / (np.sqrt(np.mean(q[a:a + n] ** 2)) + 1e-9)
        v, w = vokale[int(r.integers(6))], vokale[int(r.integers(6))]
        blende = np.linspace(0, 1, n)
        y = sum(g * (band(s, f * 0.88, f * 1.13, 2) * (1 - blende) + band(s, h * 0.88, h * 1.13, 2) * blende)
                for f, h, g in zip(v, w, (0.7, 1.0, 0.8)))
        if r.random() < 0.6:                                        # ein scharfer Laut davor oder danach (s, sch, ch)
            k = min(n, int(r.uniform(0.09, 0.17) * SR))
            f = r.uniform(2600, 5200)
            hauch = band(r.standard_normal(k + 400), f, f * 1.7, 2)[200:200 + k] * np.hanning(k)
            a = 0 if r.random() < 0.6 else n - k
            y[a:a + k] += hauch * r.uniform(0.35, 0.7) * np.sqrt(np.mean(y * y)) / (np.sqrt(np.mean(hauch * hauch)) + 1e-9)
        teile.append(raender(y, 0.03, 0.07))
        zeiten.append(z)
        z += n / SR * r.uniform(0.75, 1.0) + (r.uniform(0.1, 0.35) if r.random() < 0.3 else 0.0)
    return lege(teile, zeiten, [r.uniform(0.6, 1.0) for _ in teile], [1.0] * len(teile))


def anschwellen(x: np.ndarray, r) -> np.ndarray:
    """Rückwärts: Es kommt aus dem Nichts und reißt ab."""
    y = raender(x[::-1].copy(), 0.4, 0.03)
    return np.concatenate([y, raender(x[:int(1.2 * SR)] * 0.35, 0.002, 0.9)])


def saiten(einzeln: list, r) -> np.ndarray:
    """Ein dichter Haufen tiefer Streicher, der an- und abschwillt."""
    n = int(r.uniform(3.6, 5.4) * SR)
    y = np.zeros(n)
    for ton in (1.0, 1.06, 0.94, 0.5):
        q = tonhoehe(einzeln[int(r.integers(len(einzeln)))], ton * 0.75)
        while len(q) < n:
            q = np.concatenate([q[:-2000] if len(q) > 4000 else q, q])
        y += q[:n] / (np.sqrt(np.mean(q[:n] ** 2)) + 1e-9)
    return tief(y * np.sin(np.linspace(0, np.pi, n)) ** 1.6, 1800, 2)


def flattern(schlaege: float, dauer=(1.6, 2.6)) -> Callable:
    """Flügelschläge aus kurzen echten Luftstößen."""
    def f(einzeln: list, r) -> np.ndarray:
        t = r.uniform(*dauer)
        zeiten, z = [], 0.0
        while z < t:
            zeiten.append(z)
            z += r.uniform(0.85, 1.15) / schlaege
        n = len(zeiten)
        huelle = np.sin(np.linspace(0.25, np.pi - 0.25, n)) ** 0.7
        return lege([einzeln[int(r.integers(len(einzeln)))] for _ in range(n)], zeiten, [float(h * r.uniform(0.6, 1.0)) for h in huelle],
                    [float(r.uniform(0.9, 1.15)) for _ in range(n)])
    return f


def piuuu(einzeln: list, r) -> np.ndarray:
    """Ein See aus Eis singt: ein Riss, der durch die ganze Decke läuft."""
    aus = np.zeros(int(3.2 * SR))
    z = 0.0
    for i in range(int(r.integers(1, 4))):
        q = einzeln[int(r.integers(len(einzeln)))]
        a = int(np.argmax(np.abs(q)))
        riss = raender(q[max(0, a - 200):a + int(0.05 * SR)].copy(), 0.001, 0.03)
        y = zerstreue(hoch(riss, 180, 2), r.uniform(0.10, 0.24), 1000.0) * r.uniform(0.5, 1.0)
        b = int(z * SR)
        m = min(len(y), len(aus) - b)
        aus[b:b + m] += y[:m]
        z += r.uniform(0.12, 0.7)
    return aus


def mische(*andere: tuple) -> Callable:
    """Legt leisere, verfremdete Aufnahmen unter eine Schleife: (Kürzel, Tonhöhe, Anteil, wie oft)."""
    def f(y: np.ndarray, r, hol) -> np.ndarray:
        n = len(y)
        grund = np.sqrt(np.mean(y * y)) + 1e-12
        for kurz, ton, teil, oft in andere:
            x = tonhoehe(hol(kurz), ton)
            x = raender(x[:n // 2], 0.25 * len(x[:n // 2]) / SR, 0.4 * len(x[:n // 2]) / SR)
            x = x / (np.sqrt(np.mean(x * x)) + 1e-12) * grund * teil
            for i in range(oft):
                a = int((i + r.uniform(0, 0.8)) / oft * n)
                np.add.at(y, (a + np.arange(len(x))) % n, x * r.uniform(0.6, 1.0))
        return y
    f.quellen = [a[0] for a in andere]
    return f


def im_raum(rt: float, nass: float) -> Callable:
    """Hall über das Schleifenende hinweg."""
    def f(y: np.ndarray, r, hol) -> np.ndarray:
        n = len(y)
        z = raum(np.concatenate([y, y]), rt, nass, 5)
        return z[n:2 * n]
    return f


def esc(n: str, *namen: str) -> list[str]:
    return [f"esc/{x}-{n}" for x in namen]


def weit_weg(meter: float, rt: float, nass: float) -> Callable:
    """Ein ganzer Chor in der Ferne: gedämpft und verhallt, über die Naht hinweg."""
    def f(y: np.ndarray, r, hol) -> np.ndarray:
        n = len(y)
        z = raum(fern(np.concatenate([y, y]), meter), rt, nass, 9)
        return z[n:2 * n]
    return f


HALLE = (2.6, 0.36)
GROTTE = (3.4, 0.45)
SCHLUND = (5.0, 0.6, 2600.0)

# =====================================================================================================================
# Einzelklänge
# =====================================================================================================================

EINZEL: dict[str, Einzel] = {
    # ---- Vögel ---------------------------------------------------------------------------------------------------------
    "bird_blackbird": E("Amsel singt", "Blackbird sings", 56, [S("esc/3-156581-B-14", 1700, 6500, 3), S("esc/3-156581-A-14", 1700, 5000, 2), S("esc/2-108760-A-14", 1500, 4000, 2)], soll=6),
    "bird_songthrush": E("Singdrossel singt", "Song thrush sings", 60, [S("esc/2-122616-A-14", 2200, 7000, 4), S("esc/4-187769-B-14", 1800, 6000, 3)], soll=6),
    "bird_robin": E("Rotkehlchen perlt", "Robin sings", 44, [S("lu/robin", 2800, 9500, 3), S("li/robin", 2800, 9500, 1)], soll=6),
    "bird_wren": E("Zaunkönig schmettert", "Wren sings", 48, [S("esc/1-54918-A-14", 3000, 9000, 3, laenge=(0.6, 4.2)), S("esc/1-54918-B-14", 3000, 9000, 1), S("esc/3-155578-A-14", 2200, 8000, 2, laenge=(0.8, 3.0))], soll=6),
    "bird_finch": E("Buchfink schmettert", "Chaffinch sings", 48, [S("esc/5-242490-A-14", 2000, 7000, 2), S("esc/5-242491-A-14", 2000, 7000, 2)], soll=6),
    "bird_tit": E("Blaumeise ruft", "Blue tit calls", 40, [S("esc/2-108761-A-14", 3500, 9500, 4)], soll=6),
    "bird_warbler": E("Zilpzalp ruft seinen Namen", "Chiffchaff sings", 44, [S("esc/3-155579-A-14", 2500, 7500, 4, laenge=(0.5, 3.2))], soll=6),
    "bird_blackcap": E("Mönchsgrasmücke plaudert", "Blackcap warbles", 44, [S("esc/3-155577-A-14", 1800, 7000, 4)], soll=5),

    "bird_whitethroat": E("Grasmücke zetert im Gestrüpp", "Whitethroat scolds", 40, [S("esc/4-159609-A-14", 2000, 8000, 3), S("esc/4-159609-B-14", 2000, 8000, 3)], soll=6),
    "bird_redstart": E("Rotschwanz knirscht vom Fels", "Redstart calls from the rocks", 44, [S("esc/4-216211-A-14", 3500, 8500, 3), S("esc/5-243459-B-14", 3000, 8000, 2, hoch=2600), S("esc/5-243459-A-14", 3300, 8000, 1, hoch=2600)], soll=6),
    "bird_pipit": E("Bergpieper steigt singend auf", "Water pipit sings", 48, [S("esc/5-243449-A-14", 4000, 8000, 3), S("esc/5-243450-A-14", 4000, 8500, 3)], soll=6),
    "bird_chough": E("Alpendohle pfeift", "Alpine chough whistles", 72, [S("esc/5-243448-A-14", 1800, 6500, 5)], soll=6, raum=(1.8, 0.18)),
    "bird_starling": E("Stare schwatzen", "Starlings chatter", 40, [S("esc/4-223125-A-14", 4500, 9500, 4, laenge=(0.8, 3.0), pause=0.5, ueber=4.0, hoch=2200, rausch=1.3)], soll=5),
    "bird_dove": E("Türkentaube gurrt", "Collared dove coos", 48, [S("ms/pigeon", 350, 900, 1, laenge=(0.5, 2.0), pause=0.6)], soll=5),
    "bird_greenwoodpecker": E("Grünspecht lacht", "Green woodpecker laughs", 64, [S("esc/2-108760-B-14", 3200, 8000, 1, laenge=(0.6, 3.0), pause=0.5, hoch=2200)], soll=4),
    "woodpecker": E("Specht trommelt", "Woodpecker drums", 64, [S("ms/woodpecker_peck", 500, 4000, 2, laenge=(0.25, 2.0), pause=0.4)], soll=6, raum=(0.9, 0.12)),
    "bird_reedbunting": E("Rohrammer ruft", "Reed bunting calls", 40, [S("esc/3-155583-A-14", 2800, 8500, 4)], soll=5),
    "bird_woodthrush": E("Walddrossel flötet", "Wood thrush flutes", 64, [S("bl/birds", 1700, 6500, 8, laenge=(0.7, 3.2), pause=0.4)], soll=8, raum=(1.4, 0.16)),
    "bird_cardinal": E("Kardinal pfeift", "Cardinal whistles", 52, [S("lu/cardinal", 1800, 5000, 2), S("ms/bird_01", 1800, 5000, 1), S("ms/bird_02", 1800, 5000, 1), S("ms/bird_03", 1800, 5000, 1)], soll=6),
    "bird_jay": E("Häher warnt", "Jay calls", 56, [S("lu/bluejay", 1800, 6500, 4)], soll=5),
    "bird_crow": E("Krähe krächzt", "Crow caws", 64, [S("esc/1-75162-A-9", 800, 4000, 2), S("esc/1-96950-A-9", 800, 4000, 2), S("esc/1-96950-B-9", 800, 4000, 2), S("esc/3-124925-A-9", 800, 4000, 1),
                                                       S("esc/4-159426-A-9", 700, 4000, 1)], soll=8, laut=-19.5),
    "bird_raven": E("Rabe ruft dunkel", "Raven croaks", 80, [S("esc/3-121348-A-9", 800, 4000, 2, ton=0.72), S("esc/4-136381-A-9", 700, 4000, 2, ton=0.7), S("lu/craw", 800, 4000, 2, ton=0.74)], soll=6, raum=(1.6, 0.2)),
    "bird_rooks": E("Saatkrähen streiten", "Rooks quarrel", 64, [G("esc/5-261325-A-9", teil=(0.1, 2.55), hoch=600, ein=0.1, aus=0.2), G("esc/5-261325-A-9", teil=(2.55, 4.95), hoch=600, ein=0.1, aus=0.2), G("esc/3-112397-A-9", teil=(1.1, 3.0), hoch=700, ein=0.1, aus=0.2),
                                                                  G("esc/3-112397-A-9", teil=(2.9, 4.6), hoch=700, ein=0.1, aus=0.2)], soll=7),
    "bird_magpie": E("Elster schackert", "Magpie rattles", 48, [S("esc/2-109231-B-9", 1500, 7000, 4)], soll=5),
    "bird_gull": E("Möwe kreischt", "Gull cries", 72, [S("ms/seagull_01", 700, 5500, 3), S("ms/seagulls", 700, 5500, 4), S("ms/seagull_02", 700, 5500, 1), S("lu/seagull", 700, 5000, 2)], soll=8),
    "bird_owl": E("Eule ruft", "Owl hoots", 72, [S("ms/owl_hoot", 250, 1200, 1, laenge=(0.5, 3.0), pause=0.8), S("lu/hornedowl", 250, 1200, 1, laenge=(0.5, 3.5), pause=0.9)], soll=6, raum=(1.6, 0.2)),
    "bird_goose": E("Graugänse rufen", "Geese honk", 80, [S("ms/goose", 700, 6000, 5)], soll=6),
    "bird_duck": E("Ente quakt", "Duck quacks", 40, [G("ms/duck_quack_02"), G("ms/duck_quack_03")], soll=5, raum=(0.7, 0.1), reihe=takt((2, 4), (0.24, 0.34))),
    "bird_quail": E("Wachtel schlägt", "Quail calls", 44, [G("ms/quail", hoch=900)], soll=5),
    "bird_peacock": E("Pfau schreit", "Peacock cries", 80, [S("ms/peacock_01", 700, 5000, 2, laenge=(0.4, 3.2)), S("ms/peacock_02", 900, 5000, 2)], soll=5),
    "bird_parrot": E("Papageien zanken", "Parrots squabble", 52, [G("ms/parrot_01"), G("ms/parrot_02"), G("ms/parrot_03"), G("ms/parrot_whistle"), G("ms/parrot_chirp")], soll=7,
                     raum=(1.0, 0.13), reihe=takt((2, 4), (0.35, 0.6), schwanken=0.2, ton=(0.92, 1.06))),
    "bird_jungle": E("Ein Regenwaldvogel ruft", "A rainforest bird calls", 64, [S("esc/1-38559-A-14", 1500, 6500, 4), S("esc/1-38560-A-14", 1800, 6500, 4)], soll=8, raum=(1.0, 0.14)),

    "bird_canary": E("Ein kleiner Sänger trillert", "A small songbird trills", 44, [S("ms/canary_01", 2000, 8000, 3, laenge=(0.5, 3.4)), S("ms/canary_02", 2000, 8000, 2, laenge=(0.5, 3.4)), S("ms/canary_03", 2000, 8000, 2, laenge=(0.5, 3.4))], soll=6),
    "bird_vulture": E("Ein Geier krächzt", "A vulture rasps", 64, [G("ms/vulture")], soll=4, raum=(1.4, 0.16)),

    # ---- Insekten, Frösche ---------------------------------------------------------------------------------------------
    "cricket": E("Grille zirpt", "Cricket chirps", 20, [S("ms/cricket", 3500, 7000, 3, laenge=(0.3, 2.6), pause=0.5), S("lu/cricket", 3500, 7000, 2, laenge=(0.3, 2.6), pause=0.5),
                                                       S("esc/3-162786-A-13", 2200, 6000, 2, laenge=(0.4, 2.4)), S("esc/5-216213-A-13", 2000, 6000, 2, laenge=(0.3, 2.2))], soll=8, laut=-24),
    "grasshopper": E("Heuschrecke schnarrt", "Grasshopper rasps", 18, [S("ms/grasshopper", 5000, 14000, 2), S("esc/2-110613-A-13", 7000, 15000, 3, laenge=(0.3, 2.2)), S("esc/1-57316-A-13", 6000, 15000, 2, laenge=(0.4, 2.4))], soll=7, laut=-25),
    "cicada": E("Zikade sägt im Baum", "Cicada rasps in a tree", 36, [G("ms/cicada_05", ein=0.5, aus=0.9), G("ms/cicada_06", ein=0.4, aus=0.9), G("ms/cicada_07", ein=0.4, aus=0.8), G("ms/cicada_02", ein=0.3, aus=0.6)], soll=6, laut=-24),
    "frog": E("Laubfrosch quakt", "Tree frog croaks", 36, [S("esc/1-15689-A-4", 1500, 3000, 3), S("esc/1-15689-B-4", 1500, 3000, 2), S("ms/frog", 1400, 3500, 1), S("esc/3-71964-A-4", 1500, 3200, 2)], soll=8),
    "frog_water": E("Wasserfrösche keckern", "Water frogs cackle", 40, [S("esc/1-17970-A-4", 900, 3500, 3), S("esc/5-237499-A-4", 700, 3500, 3), S("esc/4-130584-A-4", 700, 3500, 2)], soll=7),
    "frog_deep": E("Eine Unke ruft aus dem Tümpel", "A toad calls from the pool", 44, [S("lu/wooden_frog", 700, 2000, 2, ton=0.6), S("esc/5-237499-A-4", 700, 3500, 2, ton=0.55), S("esc/4-99193-A-4", 800, 3000, 2, ton=0.6)], soll=6, raum=(0.8, 0.12)),

    # ---- Säugetiere und andere -----------------------------------------------------------------------------------------
    "wolf_howl": E("Wolf heult in der Ferne", "Distant wolf howls", 112, [S("ms/wolf_howl", 300, 1800, 1, laenge=(1.0, 5.0), pause=1.0), S("lu/wolves", 300, 1800, 1, laenge=(1.0, 5.0), pause=1.2)], soll=6, raum=(3.6, 0.34), fern=70),
    "coyote": E("Kojote jault in der Ferne", "Distant coyote yips", 96, [S("ms/coyote_howl", 500, 3000, 1, laenge=(0.6, 3.0), pause=0.7), S("lu/coyote", 500, 3000, 1, laenge=(0.6, 3.0), pause=0.7)], soll=5, raum=(3.0, 0.3), fern=60),
    "squirrel": E("Eichhörnchen schimpft", "Squirrel chatters", 32, [S("ms/squirrel_01", 2000, 10000, 1), S("ms/squirrel_02", 2000, 10000, 2, laenge=(0.3, 2.4), pause=0.5), S("ms/squirrel_03", 1600, 9000, 2, laenge=(0.3, 2.8), pause=0.5)], soll=6),
    "snake_rattle": E("Klapperschlange warnt", "Rattlesnake rattles", 18, [S("ms/snake_rattle", 3000, 9000, 1, laenge=(0.8, 2.4)), G("ms/snake_rattle", teil=(1.4, 3.3), hoch=2000, ein=0.05, aus=0.3)], soll=4, laut=-24),
    "hyena": E("Hyäne lacht in der Nacht", "Hyena laughs in the night", 88, [G("ms/hyena_01"), G("ms/hyena_02"), G("ms/hyena_03")], soll=5, raum=(2.2, 0.26), fern=60, reihe=takt((1, 3), (0.9, 1.3))),
    "monkey": E("Affen zetern in den Kronen", "Monkeys chatter in the canopy", 72, [G("ms/monkey_01"), G("ms/monkey_02"), G("ms/monkey_03")], soll=6, raum=(1.3, 0.18), reihe=takt((1, 3), (0.8, 1.5), schwanken=0.2, ton=(0.9, 1.08))),
    "jaguar_far": E("Eine große Katze sägt in der Nacht", "A big cat rasps in the night", 80, [G("ms/jaguar_saw"), G("ms/leopard_saw_01"), G("ms/leopard_saw_02")], soll=5, raum=(1.8, 0.24), fern=60),
    "elephant_far": E("Ein Elefant trompetet in der Ferne", "An elephant trumpets far away", 128, [G("ms/elephant_trumpet")], soll=3, raum=(2.8, 0.3), fern=100),
    "snake_hiss": E("Eine Schlange zischt", "A snake hisses", 14, [G("ms/cobra_01"), G("ms/cobra_02")], soll=4, laut=-25),
    "lion_far": E("Ein Löwe brüllt weit draußen", "A lion roars far off", 112, [G("ms/lion_bellow"), G("ms/leopard_saw_03")], soll=4, raum=(3.0, 0.32), fern=110, reihe=takt((2, 4), (1.3, 1.8), ton=(0.8, 0.95))),
    "seal": E("Robben bellen", "Seals bark", 72, [G("ms/sea_lion_01"), G("ms/sea_lion_02"), G("ms/sea_lion_03")], soll=5, fern=20, reihe=takt((2, 4), (0.8, 1.2))),
    "whale_far": E("Ein Buckelwal singt", "A humpback whale sings", 144, [S("li/humpback", 90, 2400, 7, laenge=(1.6, 6.0), pause=0.8, ueber=7, hoch=70, ein=0.15, aus=0.7), G("ms/whale", ein=0.1, aus=0.5)], soll=7, raum=(3.4, 0.35)),

    # ---- Bäume, Boden, Wasser ------------------------------------------------------------------------------------------
    "wood_creak": E("Baum knarrt", "Tree creaks", 36, [S("ms/tree_creak", 60, 4000, 3, laenge=(0.5, 3.2), pause=0.5, hoch=50), S("esc/5-191497-A-33", 250, 4000, 2, laenge=(0.4, 2.6)), S("esc/4-128659-A-33", 300, 8000, 1, laenge=(0.3, 2.6)),
                                                          S("esc/5-177779-A-33", 200, 6000, 1, laenge=(0.3, 2.6))], soll=7, laut=-22),
    "twig_snap": E("Ast knackt", "Twig snaps", 28, [S("bl/fireplace", 800, 9000, 8, laenge=(0.01, 0.2), pause=0.05, nach=0.05, ton=0.6, rausch=0.7), S("esc/4-182369-A-12", 800, 9000, 5, laenge=(0.01, 0.2), pause=0.05, nach=0.05, ton=0.6, rausch=0.7)], soll=7, raum=(0.8, 0.14), laut=-23,
                   reihe=takt((1, 3), (0.05, 0.16), schwanken=0.5, laut=(0.3, 1.0), ton=(0.7, 1.0))),
    "undergrowth": E("Etwas raschelt im Unterholz", "Something rustles in the undergrowth", 24, [S("esc/4-218304-B-25", 600, 8000, 6, laenge=(0.08, 0.6), pause=0.06), S("ms/leaves_01", 1200, 9000, 2, laenge=(0.2, 1.0), pause=0.1),
                                                                                            S("ms/leaves_02", 1200, 9000, 2, laenge=(0.2, 1.0), pause=0.1)], soll=7, reihe=takt((3, 6), (0.18, 0.42), schwanken=0.4, laut=(0.35, 1.0), ton=(0.9, 1.15)), laut=-24),
    "leaves_dry": E("Trockenes Laub weht", "Dry leaves tumble", 24, [G("ms/leaves_01", hoch=700, ein=0.2, aus=0.5), G("ms/leaves_02", hoch=700, ein=0.2, aus=0.5)], soll=6, laut=-24),
    "snow_slide": E("Schnee rutscht vom Ast", "Snow slides off a branch", 28, [G("ms/node_step_snow.1"), G("ms/node_step_snow.2"), G("ms/node_step_snow.3"), G("ms/node_step_snow.5")], soll=5, laut=-23,
                    reihe=koerner((0.7, 1.2), 26, ton=(0.5, 0.9), abfall=1.3, anlauf=0.2)),
    "pebbles": E("Steine rieseln", "Pebbles fall", 36, [G("ms/node_dig_gravel.1"), G("ms/node_dig_gravel.2"), G("ms/node_dug_gravel.1"), G("ms/node_dug_gravel.2"), G("ms/node_dug_gravel.3")], soll=7, raum=(1.6, 0.22), laut=-22,
                 reihe=koerner((0.8, 1.8), 14, ton=(0.6, 1.3), abfall=1.5)),
    "ice_crack": E("Eis knackt", "Ice cracks", 72, [S("lu/icecrack", 100, 9000, 4, laenge=(0.15, 2.2), pause=0.3), G("ms/node_dug_ice"), G("ms/node_dig_ice.1", ton=0.6)], soll=7, raum=(2.4, 0.32)),
    "ice_creak": E("Eis ächzt", "Ice groans", 72, [S("esc/1-51805-A-33", 900, 6000, 2, ton=0.3), S("esc/1-51805-B-33", 900, 6000, 2, ton=0.26), S("esc/1-51805-G-33", 300, 6000, 1, ton=0.34)], soll=6, raum=(3.4, 0.42), fern=30),
    "ice_sing": E("Das Eis singt", "The ice sings", 96, [S("lu/icecrack", 100, 9000, 6, laenge=(0.02, 1.2), pause=0.1), G("ms/node_dug_ice"), G("ms/node_dig_ice.1"), G("ms/node_dig_ice.2")], soll=7, raum=(3.2, 0.34), laut=-22, reihe=piuuu),
    "bog_burp": E("Das Moor gluckst", "The bog gurgles", 22, [S("esc/4-168155-A-15", 250, 2500, 4, laenge=(0.05, 0.9), pause=0.08, ton=0.55), S("esc/1-90797-A-15", 250, 3500, 4, laenge=(0.05, 0.9), pause=0.08, ton=0.45), S("esc/5-261433-A-15", 100, 2500, 3, laenge=(0.05, 0.9), pause=0.08, ton=0.5)], soll=7, laut=-22,
                  reihe=takt((1, 4), (0.12, 0.4), schwanken=0.4, laut=(0.4, 1.0), ton=(0.75, 1.15))),
    "rock_grind": E("Fels schabt auf Fels", "Rock grinds on rock", 56, [G(f"ms/scrape_0{i}", ton=0.46) for i in range(1, 9)], soll=7, raum=(3.2, 0.36), fern=30, laut=-21),
    "fish_jump": E("Ein Fisch springt", "A fish jumps", 32, [S("esc/3-164592-A-15", 200, 6000, 1), S("esc/3-164593-A-15", 200, 6000, 1), S("esc/3-164594-A-15", 200, 6000, 1), S("esc/3-164595-A-15", 200, 6000, 1), G("lu/big_splash", ton=1.15)], soll=6, laut=-22),
    "water_plop": E("Es plumpst ins Wasser", "Something plops into the water", 28, [S("esc/3-160119-A-15", 200, 6000, 2, laenge=(0.08, 1.0)), S("esc/5-261433-A-15", 100, 2500, 2, laenge=(0.08, 0.8)), S("esc/1-90797-A-15", 250, 3500, 3, laenge=(0.08, 0.8))], soll=6, laut=-23),
    "tree_drip": E("Es tropft von den Blättern", "Drops fall from the leaves", 16, [S("esc/5-257349-A-15", 1500, 12000, 6, laenge=(0.03, 0.4), pause=0.05, nach=0.05), S("esc/4-197871-A-15", 1500, 10000, 4, laenge=(0.03, 0.4), pause=0.05, nach=0.05)], soll=8, laut=-26,
                   reihe=takt((1, 4), (0.12, 0.5), schwanken=0.45, laut=(0.4, 1.0), ton=(0.8, 1.25))),
    "thunder_far": E("Donner in der Ferne", "Distant thunder", 176, [G(f"esc/{q}-19", ein=0.3, aus=1.4) for q in ("1-24524-A", "2-39441-A", "2-39945-A", "2-39945-B", "3-123224-A", "3-144891-A", "4-156993-A", "4-161519-A")]
                     + [G("ms/thunder_03", ein=0.3, aus=1.5), G("ms/thunder_01", ein=0.1, aus=1.2)], soll=9, hoechstens=10, raum=(3.0, 0.24), fern=150, laut=-19),

    # ---- Vorbeiziehende (kurz, sie bewegen sich im Spiel) --------------------------------------------------------------
    "wing_small": E("Flügel schwirren vorbei", "Small wings whir past", 20, [G("ms/woosh_02"), G("ms/woosh_04", ton=1.5)], soll=6, laut=-25, reihe=flattern(17, (0.8, 1.5))),
    "wing_flock": E("Ein Schwarm zieht vorbei", "A flock passes", 32, [G("ms/woosh_02", ton=0.9), G("ms/woosh_04"), G("ms/woosh_01", ton=1.6)], soll=5, laut=-24, reihe=flattern(34, (2.4, 3.6))),
    "wing_large": E("Schwere Flügel schlagen", "Heavy wings beat", 40, [G("ms/woosh_01", ton=0.8), G("ms/woosh_04", ton=0.42)], soll=5, laut=-22, reihe=flattern(3.4, (2.0, 3.2))),
    "bat_wings": E("Fledermäuse flattern vorbei", "Bats flutter past", 24, [G("ms/woosh_02", ton=0.7), G("ms/woosh_04", ton=0.95)], soll=6, laut=-23, reihe=flattern(13, (1.0, 1.8))),
    "bat_squeak": E("Fledermäuse fiepen", "Bats squeak", 28, [S("ms/bat_01", 2000, 12000, 2, laenge=(0.1, 1.4), pause=0.2), S("ms/bat_02", 2000, 12000, 2, laenge=(0.1, 1.6), pause=0.2), S("ms/bat_03", 2000, 12000, 2, laenge=(0.1, 1.4), pause=0.2),
                                                          S("lu/bats", 2500, 10500, 3, laenge=(0.1, 1.4), pause=0.2)], soll=8, raum=(1.8, 0.22), laut=-24),

    # ---- Höhlen: Natur -------------------------------------------------------------------------------------------------
    "cave_drip": E("Ein Tropfen fällt", "A drop falls", 32, [S("esc/2-64963-A-15", 1000, 6000, 3, laenge=(0.03, 0.8), pause=0.08), S("esc/1-23094-A-15", 1200, 6000, 2, laenge=(0.03, 0.8), pause=0.08), S("esc/4-188293-A-15", 600, 3000, 2, laenge=(0.03, 0.8), pause=0.1),
                                                          S("esc/3-156907-A-15", 200, 2000, 2, laenge=(0.03, 0.8), pause=0.1), S("esc/3-166326-A-15", 900, 5000, 3, laenge=(0.03, 1.0), pause=0.1), S("lu/drippingwater1", 1500, 9000, 1, laenge=(0.03, 0.5)),
                                                          S("lu/drippingwater2", 400, 3000, 1, laenge=(0.03, 0.9))], soll=12, hoechstens=14, raum=HALLE, laut=-23),
    "cave_trickle": E("Wasser rinnt durch den Fels", "Water trickles through the rock", 28, [G("esc/2-124564-A-15", teil=(0.2, 3.6), ein=0.4, aus=0.8), G("esc/3-142349-A-17", teil=(0.5, 3.8), ein=0.5, aus=0.9), G("esc/5-205589-B-17", teil=(0.5, 3.5), ein=0.5, aus=0.9)], soll=5,
                      raum=HALLE, fern=25, laut=-25),
    "cave_gurgle": E("Es gluckst im Gestein", "The rock gurgles", 32, [G("esc/4-182839-A-17", teil=(0.4, 3.4), ton=0.6, ein=0.3, aus=0.8), G("esc/4-168868-A-17", teil=(0.5, 3.2), ton=0.55, ein=0.3, aus=0.8), S("esc/4-168155-A-15", 250, 2500, 3, ton=0.7)], soll=6, raum=HALLE,
                     fern=45, laut=-23),
    "cave_pebble": E("Ein Stein löst sich", "A stone comes loose", 36, [G("ms/node_dig_gravel.1"), G("ms/node_dig_gravel.2"), G("ms/node_dug_gravel.1"), G("ms/node_dug_gravel.2")], soll=7, raum=HALLE, laut=-22, reihe=koerner((0.7, 1.5), 7, ton=(0.55, 1.15), abfall=1.2)),
    "cave_wind": E("Ein Luftzug heult durch die Gänge", "A draught howls through the tunnels", 56, [G("ms/wind", teil=(2, 7), ein=1.4, aus=2.0, ton=0.85), G("ms/wind", teil=(9, 14.5), ein=1.5, aus=2.0, ton=0.75), G("lu/wind", teil=(1, 7), ein=1.5, aus=2.0),
                                                                                                    G("esc/2-109374-A-16", ein=1.3, aus=1.8, ton=0.9)], soll=6, raum=GROTTE, fern=30, laut=-23),
    "cave_rockfall": E("Geröll poltert in einem Gang", "Rubble tumbles in a passage", 72, [G("ms/node_dig_gravel.1"), G("ms/node_dig_gravel.2"), G("ms/node_dug_gravel.2"), G("ms/node_dug_gravel.3")], soll=6, raum=GROTTE, fern=40, laut=-20,
                       reihe=koerner((1.6, 2.8), 46, ton=(0.28, 0.8), abfall=1.7, grollen=0.8)),
    # ---- Höhlen: Tiere -------------------------------------------------------------------------------------------------
    "cave_scuttle": E("Etwas krabbelt über den Fels", "Something scuttles over the rock", 24, [S("esc/4-181707-A-32", 1200, 9000, 3, laenge=(0.35, 1.5), pause=0.22, ton=1.5), S("esc/4-181708-A-32", 700, 9000, 3, laenge=(0.35, 1.5), pause=0.22, ton=1.5),
                                                                                                S("esc/3-155568-A-32", 600, 9000, 2, laenge=(0.35, 1.5), pause=0.22, ton=1.6)], soll=7, raum=(1.6, 0.24), laut=-24),
    "cave_cricket": E("Eine Höhlengrille zirpt", "A cave cricket chirps", 24, [S("ms/cricket", 3500, 7000, 2, laenge=(0.3, 2.0), pause=0.5, ton=0.8), S("esc/5-216216-A-13", 3500, 6000, 2, laenge=(0.3, 2.0), ton=0.85), S("esc/5-216213-A-13", 2000, 6000, 2, laenge=(0.3, 2.0), ton=0.9)], soll=6, raum=HALLE, laut=-26),
    "cave_rat": E("Eine Ratte quiekt", "A rat squeaks", 20, [G("ms/raccoon_chatter", ton=1.7), G("ms/raccoon_chatter_baby_01", ton=1.7), G("ms/raccoon_chatter_baby_02", ton=1.8)], soll=5, raum=(1.4, 0.2), laut=-25),
    "cave_frog": E("Ein Grottenolm quakt", "An olm croaks in the dark", 32, [S("lu/wooden_frog", 700, 2000, 2, ton=0.8), S("esc/1-15689-A-4", 1500, 3000, 2, ton=0.75)], soll=5, raum=GROTTE, laut=-24),
    # ---- Höhlen: unheimlich ---------------------------------------------------------------------------------------------
    "cave_steps": E("Schritte in der Ferne", "Footsteps in the distance", 44, [S("esc/1-155858-E-25", 100, 4000, 3, laenge=(0.8, 3.4), pause=1.1), S("esc/1-155858-D-25", 200, 4000, 2, laenge=(0.8, 3.4), pause=1.1), S("esc/1-155858-C-25", 200, 4000, 2, laenge=(0.8, 3.4), pause=1.1)], soll=7,
                    raum=GROTTE, fern=35, laut=-23),
    "cave_knock": E("Es klopft im Fels", "Something knocks inside the rock", 40, [S("esc/1-103999-A-30", 60, 2500, 3, laenge=(0.04, 0.5), pause=0.09), S("esc/2-140841-A-30", 120, 2500, 3, laenge=(0.04, 0.5), pause=0.09), S("esc/5-218981-A-30", 60, 2500, 3, laenge=(0.04, 0.5), pause=0.09)], soll=7,
                    raum=HALLE, fern=60, laut=-21, reihe=takt((2, 5), (0.32, 0.75), ton=(0.6, 0.72))),
    "cave_whisper": E("Jemand flüstert", "Someone whispers", 20, [S("esc/4-205526-A-23", 400, 6000, 4, laenge=(0.3, 2.0)), S("esc/3-112557-A-23", 500, 6000, 4, laenge=(0.3, 2.0)), S("esc/2-54962-A-23", 400, 6000, 3, laenge=(0.3, 2.0))], soll=9, hoechstens=9, raum=(2.4, 0.38), laut=-25,
                      reihe=fluestern),
    "cave_breath": E("Etwas atmet neben dir", "Something breathes beside you", 12, [S("esc/5-261464-A-23", 100, 5000, 4, laenge=(0.4, 2.4), pause=0.3, hoch=60, ton=0.72), S("esc/4-205526-A-23", 400, 5000, 2, laenge=(0.4, 2.2), hoch=80, ton=0.6), S("esc/3-112557-A-23", 400, 5000, 2, laenge=(0.4, 2.0), hoch=80, ton=0.6)], soll=6,
                     raum=(1.1, 0.16), laut=-25),
    "cave_growl": E("Ein Knurren aus dem Dunkel", "A growl from the dark", 48, [S("ms/leopard_growl_01", 100, 2500, 2, laenge=(0.8, 3.0), hoch=45, ton=0.62), G("ms/leopard_growl_02", teil=(0.1, 2.9), ton=0.62, aus=0.5), G("ms/leopard_snarl_01", teil=(0.3, 3.0), ton=0.58, aus=0.5),
                                                                                  G("ms/tiger_snarl_01", ton=0.6, aus=0.4), G("ms/bear_02", ton=0.6, aus=0.4)], soll=7, raum=GROTTE, fern=45, laut=-21),
    "cave_snore": E("Etwas Großes schnarcht", "Something large is snoring", 48, [S("esc/3-151557-A-28", 40, 1200, 2, laenge=(0.6, 2.6), hoch=35, ton=0.45), S("esc/1-20545-A-28", 40, 1200, 2, laenge=(0.6, 2.6), hoch=35, ton=0.5), S("esc/4-183882-A-28", 60, 1500, 1, laenge=(0.6, 2.6), hoch=35, ton=0.48)], soll=5,
                    raum=GROTTE, fern=50, laut=-22),
    "cave_wail": E("Ein Klagen in der Tiefe", "A wail in the deep", 128, [S("ms/peacock_01", 600, 5000, 2, laenge=(0.4, 3.0), ton=0.42), G("ms/undead_moan_01", ton=0.62), G("ms/undead_moan_03", ton=0.6), G("ms/undead_moan_04", ton=0.55), S("lu/coyote", 400, 3000, 1, laenge=(0.5, 3.0), pause=0.8, ton=0.4)], soll=7,
                   raum=SCHLUND, fern=130, laut=-21),
    "cave_dread": E("Die Dunkelheit schwillt an", "The darkness swells", 96, [G("or/gong1_hit_0002", teil=(0, 6), ton=0.6), G("or/suscymbal_hit_0004", teil=(0, 4), ton=0.45), G("or/gong_hit_0010", teil=(0, 5), ton=0.5)], soll=5, raum=SCHLUND, fern=60, laut=-23, nach=anschwellen),
    "cave_strings": E("Etwas ist hier", "Something is here", 96, [G("or/celli_trem_0004"), G("or/celli_trem_0012"), G("or/bass_trem_0005")], soll=5, raum=SCHLUND, fern=70, laut=-25, reihe=saiten),
    "cave_drum": E("Trommeln in der Tiefe", "Drums in the deep", 160, [G("or/bassdrum1_hit_0010"), G("or/bassdrum3_hit_0014")], soll=5, raum=SCHLUND, fern=150, laut=-19, reihe=takt((2, 5), (0.62, 0.95), schwanken=0.03, ton=(0.7, 0.8))),
    "cave_bell": E("Eine versunkene Glocke schlägt", "A sunken bell tolls", 144, [G("or/tubular_hit_0005", ton=0.4), G("or/tubular_hit_0010", ton=0.38), G("or/tubular_hit_0015", ton=0.36)], soll=4, raum=SCHLUND, fern=110, laut=-22),
    # ---- Höhlen: ferne Gefahr -------------------------------------------------------------------------------------------
    "cave_rumble": E("Der Berg grollt", "The mountain rumbles", 144, [G(f"esc/{q}-19", ein=0.8, aus=1.6, ton=0.42, tief=1100) for q in ("1-24524-A", "2-39945-A", "3-123224-A", "4-161519-A", "4-156993-A")], soll=6, raum=SCHLUND, fern=190, laut=-19),
    "cave_collapse": E("Weit weg stürzt ein Gang ein", "Far off, a tunnel collapses", 144, [G("ms/node_dig_gravel.1"), G("ms/node_dig_gravel.2"), G("ms/node_dug_gravel.2"), G("esc/4-174797-A-15", teil=(0.0, 1.2))], soll=5, raum=SCHLUND, fern=100, laut=-18,
                       reihe=koerner((3.6, 5.2), 60, ton=(0.2, 0.6), abfall=1.4, anlauf=0.5, grollen=1.6)),
    "cave_roar_far": E("Ein Brüllen hallt durch die Tiefe", "A roar echoes through the deep", 144, [G("ms/leopard_roar_01", ton=0.5, aus=0.5), G("ms/leopard_roar_03", ton=0.5, aus=0.4), G("ms/leopard_roar_05", ton=0.46, aus=0.5), G("ms/tiger_roar_01", ton=0.5, aus=0.4), G("ms/gorilla_roar", ton=0.5, aus=0.4),
                                                                                              G("ms/lion_bellow", ton=0.55, aus=0.4)], soll=7, raum=SCHLUND, fern=120, laut=-19),
    "cave_bones": E("Knochen klappern im Dunkeln", "Bones rattle in the dark", 40, [G("ms/skeleton_bones"), G("ms/skeleton_bones", ton=0.8)], soll=5, raum=GROTTE, fern=35, laut=-23, reihe=takt((1, 2), (0.5, 0.9), ton=(0.85, 1.05))),
    "cave_scrape": E("Etwas schleift über den Stein", "Something drags across the stone", 48, [G(f"ms/scrape_0{i}", ton=0.7) for i in (1, 3, 5, 7)], soll=6, raum=GROTTE, fern=45, laut=-23, reihe=takt((1, 3), (0.9, 1.5), schwanken=0.15, ton=(0.85, 1.0))),
    "cave_pick": E("Jemand schlägt Stein, weit weg", "Someone mines, far away", 80, [G("ms/node_dig_cracky.1"), G("ms/node_dig_cracky.2"), G("ms/node_dig_cracky.3")], soll=6, raum=GROTTE, fern=70, laut=-21, reihe=takt((3, 7), (0.55, 0.9), schwanken=0.05, ton=(0.86, 1.0))),
    # ---- Höhlen unter den Gegenden ---------------------------------------------------------------------------------------
    "cave_sand": E("Sand rieselt von der Decke", "Sand trickles from the ceiling", 28, [G("ms/node_step_sand.1"), G("ms/node_step_sand.2"), G("ms/node_step_sand.3"), G("ms/node_dug_gravel.1", ton=1.4)], soll=6, raum=(1.5, 0.2), laut=-25, reihe=koerner((1.6, 3.0), 60, ton=(1.0, 2.0), abfall=1.1, anlauf=0.4)),
    "cave_wood": E("Grubenholz ächzt", "Mine timbers groan", 40, [S("ms/tree_creak", 60, 4000, 2, laenge=(0.5, 3.0), pause=0.5, hoch=40, ton=0.66), S("esc/5-191497-A-33", 250, 4000, 2, laenge=(0.4, 2.4), ton=0.6), S("esc/2-91912-A-33", 250, 4000, 2, laenge=(0.4, 2.4), ton=0.62), S("esc/4-160036-A-33", 50, 2500, 2, laenge=(0.4, 2.4), hoch=40, ton=0.75)], soll=7,
                    raum=HALLE, laut=-22),
    "cave_ice": E("Das Eis im Berg arbeitet", "Ice shifts inside the mountain", 72, [S("lu/icecrack", 100, 9000, 3, laenge=(0.15, 2.0), pause=0.3, ton=0.6), G("ms/node_dug_ice", ton=0.55), S("esc/1-51805-A-33", 900, 6000, 2, ton=0.2), S("esc/1-51805-B-33", 900, 6000, 1, ton=0.18)], soll=7, raum=GROTTE, fern=25, laut=-22),
    "cave_sea": E("Das Meer drückt in den Fels", "The sea surges into the rock", 56, [G("esc/5-200461-A-11", ein=0.9, aus=1.6), G("esc/5-200461-B-11", ein=0.9, aus=1.6), G("esc/1-39901-A-11", ein=0.9, aus=1.5), G("esc/1-39901-B-11", ein=0.9, aus=1.5)], soll=5, raum=GROTTE, fern=45, laut=-22),
    "cave_crystal": E("Kristalle singen leise", "Crystals ring softly", 36, [G("or/glock_hit_0003", ton=0.8), G("or/glock_hit_0008", ton=0.7), G("or/glock_hit_0012", ton=0.75), G("sp/ambi_glass_rub", teil=(0.3, 3.0), ein=0.8, aus=1.4)], soll=6, raum=GROTTE, laut=-26),
    "lava_glug": E("Lava blubbert", "Lava bubbles", 28, [S("en/lava1", 40, 3000, 4, laenge=(0.3, 2.6), pause=0.15, hoch=35, rausch=0.4, ton=1.9), S("en/lava2", 40, 3000, 4, laenge=(0.3, 2.6), pause=0.15, hoch=35, rausch=0.4, ton=1.9),
                                               S("esc/4-168155-A-15", 250, 2500, 3, laenge=(0.05, 0.9), ton=0.4)], soll=8, laut=-22),

    # ---- Fantasiewelten: aus echten Aufnahmen verfremdet -----------------------------------------------------------------
    "fae_bird": E("Ein Feenvogel flötet", "A fae bird flutes", 56, [S("bl/birds", 1700, 6500, 6, laenge=(0.7, 3.0), pause=0.4, ton=1.22)], soll=7, raum=(3.2, 0.42, 9000.0)),
    "fae_chime": E("Glöckchen klingen im Wind", "Chimes ring in the wind", 40, [G("or/glock_hit_0004", ton=1.0), G("or/glock_hit_0007", ton=1.0), G("or/glock_hit_0010", ton=1.0), G("or/glock_hit_0014", ton=1.0)], soll=6, raum=(3.0, 0.4, 9000.0), laut=-26,
                   reihe=takt((3, 7), (0.16, 0.36), schwanken=0.4, laut=(0.3, 1.0), ton=(0.84, 1.26))),
    "shadow_owl": E("Etwas ruft wie eine Eule", "Something calls like an owl", 88, [S("ms/owl_hoot", 250, 1200, 1, laenge=(0.5, 3.0), pause=0.8, ton=0.55), S("lu/hornedowl", 250, 1200, 1, laenge=(0.5, 3.5), pause=0.9, ton=0.6)], soll=5, raum=SCHLUND, fern=40, laut=-22),
    "shadow_raven": E("Ein Schattenrabe krächzt", "A shadow raven croaks", 80, [S("esc/3-121348-A-9", 800, 4000, 2, ton=0.52), S("lu/craw", 800, 4000, 2, ton=0.5), S("esc/4-159426-A-9", 700, 4000, 1, ton=0.52)], soll=6, raum=(4.0, 0.5), laut=-22),
    "void_song": E("Ein Gesang ohne Sänger", "A song without a singer", 144, [S("li/humpback", 90, 2400, 5, laenge=(1.6, 5.0), pause=0.8, ueber=7, hoch=70, ton=0.55, ein=0.3, aus=0.8)], soll=6, raum=(7.0, 0.7, 5000.0), laut=-23, nach=lambda x, r: x[::-1].copy()),
    "end_call": E("Ein Ruf aus dem Nichts", "A call out of nowhere", 128, [S("lu/coyote", 400, 3000, 1, laenge=(0.5, 3.0), pause=0.8, ton=0.62), S("ms/wolf_howl", 300, 1800, 1, laenge=(1.0, 4.5), pause=1.0, ton=0.55), S("ms/peacock_01", 600, 5000, 1, laenge=(0.4, 3.0), ton=0.5)], soll=6, raum=(6.5, 0.68, 6000.0), laut=-23,
                  nach=lambda x, r: x[::-1].copy()),
    "abyss_shards": E("Scherben der Welt klirren", "Shards of the world clatter", 72, [S("esc/2-141563-A-39", 800, 14000, 2, laenge=(0.3, 2.4), ton=0.6), S("esc/3-203371-A-39", 800, 14000, 1, laenge=(0.3, 3.0), ton=0.55), S("esc/3-203374-A-39", 800, 14000, 1, laenge=(0.3, 2.5), ton=0.62), S("esc/3-203377-A-39", 800, 14000, 1, laenge=(0.3, 2.5), ton=0.6)],
                      soll=6, raum=(4.6, 0.5, 7000.0), laut=-23),
    "nether_groan": E("Der Nether stöhnt", "The Nether groans", 144, [G("ms/leopard_growl_01", teil=(0.5, 4.5), ton=0.38, ein=0.6, aus=1.0), G("ms/gorilla_snarl_02", ton=0.32, ein=0.3, aus=0.8), G("ms/undead_moan_02", ton=0.38, ein=0.3, aus=0.8)], soll=5, raum=SCHLUND, fern=130, laut=-20),
    "clock_far": E("Ein Uhrwerk tickt", "Clockwork ticks", 28, [G("ms/watch_tick"), G("ms/clock_tick")], soll=3, raum=(1.8, 0.24), laut=-27),
}

# =====================================================================================================================
# Schleifen
# =====================================================================================================================

SCHLEIFEN: dict[str, Schleife] = {
    # ---- Wind ----------------------------------------------------------------------------------------------------------
    "wind_light": W(esc("16", "1-51035-A", "1-51036-A"), 30, hoch=110, laut=-29),
    "wind_leaves": W(esc("16", "3-136608-A", "1-51036-A", "1-51037-A"), 32, hoch=160, laut=-28),
    "wind_bamboo": W(esc("16", "1-69760-A"), 24, hoch=140, laut=-28, dazu=mische(("ms/tree_creak", 1.7, 0.7, 3))),
    "wind_desert": W(["lu/desertwind"], 30, hoch=110, laut=-28, korn=(3.0, 4.5)),
    "wind_rocks": W(esc("16", "4-163609-A", "4-163609-B", "4-163608-B"), 30, hoch=55, laut=-27),
    "wind_snow": W(esc("16", "3-117504-A", "3-117504-B", "5-217186-A", "5-217186-B", "5-217186-C"), 34, hoch=60, laut=-27),
    "wind_howl": W(["ms/wind"] + esc("16", "2-109371-A", "2-109371-C", "2-109371-D"), 36, hoch=60, laut=-26, korn=(3.0, 4.2)),
    "wind_sea": W(esc("16", "3-246513-A", "3-246513-B", "1-51037-A"), 30, hoch=90, laut=-28),
    "wind_grass": W(["bl/wind"] + esc("16", "1-51037-A"), 30, hoch=130, laut=-28),
    # ---- Wasser --------------------------------------------------------------------------------------------------------
    "stream": W(["bl/stream"], 40, hoch=140, lang=True, eben=0.4, teil=(8, 60), laut=-25),
    "river": W(["bl/stream", "en/water1", "en/water2", "en/water3", "en/water4"], 30, hoch=90, tief=5200, ton=0.8, laut=-25),
    "waterfall": W(["lu/waterfall"] + esc("10", "3-157615-A", "1-50060-A"), 26, hoch=70, laut=-24, tiefe=0.3),
    "surf_gentle": W(["bl/waves"], 48, hoch=60, lang=True, eben=0.0, teil=(5, 80), laut=-25),
    "surf_heavy": W(esc("11", "2-132157-A", "2-132157-B", "4-195497-A", "4-195497-B", "4-167063-A", "4-167063-B", "4-167063-C"), 44, hoch=45, eben=0.15, korn=(3.4, 4.2), blende=0.9, laut=-24, wechsel=True),
    "lapping": W(["bl/boat"], 32, hoch=110, lang=True, eben=0.3, laut=-26),
    "sea_cave": W(esc("11", "5-200461-A", "5-200461-B", "1-39901-A", "1-39901-B"), 34, hoch=50, eben=0.2, korn=(3.2, 4.2), blende=0.9, laut=-26, wechsel=True, dazu=im_raum(2.6, 0.35)),
    # ---- Regen ---------------------------------------------------------------------------------------------------------
    "rain_light": W(["ms/rain_light"], 24, hoch=180, korn=(3.0, 5.0), laut=-27),
    "rain_heavy": W(["ms/rain_heavy_01", "ms/rain_heavy_02"], 26, hoch=120, korn=(3.0, 5.0), laut=-24),
    "rain_leaves": W(["ms/rain_medium"] + esc("10", "3-157149-A", "2-81731-A"), 28, hoch=260, laut=-25),
    "rain_roof": W(esc("10", "2-72970-A", "2-82367-A", "1-17367-A"), 26, hoch=90, tief=6500, laut=-25),
    "rain_metal": W(esc("10", "2-73260-A", "3-140774-A"), 22, hoch=60, laut=-25),
    "rain_glass": W(esc("10", "2-73027-A"), 22, hoch=150, laut=-26),
    "rain_tent": W(esc("10", "2-117625-A"), 22, hoch=80, laut=-26),
    "rain_water": W(esc("10", "5-202898-A"), 22, hoch=200, laut=-26),
    # ---- Tiere ---------------------------------------------------------------------------------------------------------
    "crickets_night": W(["bl/summer-night"], 38, hoch=700, lang=True, eben=0.4, teil=(2, 48), laut=-29),
    "crickets_field": W(esc("13", "1-57316-A", "1-57318-A"), 26, hoch=3200, laut=-31),
    "crickets_warm": W(esc("13", "4-195707-A", "4-163697-A", "5-210540-A"), 32, hoch=1800, laut=-30),
    "cicadas": W(["ms/cicada_04", "ms/cicada_08", "ms/cicada_06"], 34, hoch=1800, laut=-31, korn=(1.8, 2.8)),
    "frogs": W(esc("4", "2-32515-A", "2-32515-B", "2-32515-C", "2-32515-D", "2-32834-A", "4-99644-B", "4-99644-C", "4-99644-D"), 36, hoch=650, eben=0.4, korn=(3.0, 4.2), laut=-28),
    "frogs_deep": W(esc("4", "4-99193-A", "4-99193-B", "5-237499-A"), 30, hoch=350, eben=0.3, korn=(3.0, 4.2), laut=-29),
    "bees": W(["ms/bees", "ms/bee"] + esc("7", "1-73585-A"), 16, hoch=120, laut=-28, korn=(1.6, 2.4)),
    "bee": W([("ms/bee", 0, 1.9), ("esc/5-233787-A-7", 1.8, 5.0)], 9, hoch=90, laut=-26, rausch=0.5, korn=(1.2, 1.7), blende=0.4, wechsel=True, eben=0.3),
    "bumblebee": W([("ms/bumble_bee_02", 0, 3.4), ("esc/2-99955-A-7", 0, 2.8), ("esc/2-99955-C-7", 0, 2.8)], 10, hoch=70, laut=-26, rausch=0.5, korn=(1.6, 2.2), blende=0.4, wechsel=True, eben=0.3),
    "fly": W([("esc/4-130891-A-7", 1.85, 3.9)], 7, hoch=150, laut=-28, rausch=0.5, korn=(1.0, 1.5), blende=0.3, eben=0.3),
    "flies": W(esc("7", "5-198278-B", "5-198278-C"), 14, hoch=160, laut=-30),
    "beetle": W([("ms/bumble_bee_02", 0, 3.4), ("esc/2-99955-A-7", 0, 2.8)], 8, hoch=50, laut=-26, rausch=0.5, ton=0.7, korn=(1.6, 2.2), blende=0.4, wechsel=True, eben=0.3),
    # ---- Weit weg: viele zugleich ---------------------------------------------------------------------------------------
    "birds_far": W([f"esc/{q}-14" for q in ("1-54918-B", "3-155577-A", "3-155579-A", "4-223125-A", "2-122616-A", "4-187769-B", "2-108761-A", "5-242490-A", "2-108760-A")], 40, hoch=1500, rausch=0.8, eben=0.3, korn=(3.6, 4.4), blende=0.5, laut=-31, tiefe=0.7,
                   dazu=weit_weg(60, 1.6, 0.3)),
    "jungle_far": W(["esc/1-38559-A-14", "esc/1-38560-A-14", "ms/cicada_08", "lu/bats"], 40, hoch=1200, eben=0.4, korn=(1.1, 2.4), blende=0.6, laut=-31, dazu=weit_weg(40, 1.4, 0.25)),
    "gulls_far": W(["ms/seagulls", "ms/seagull_01"], 34, hoch=700, rausch=0.8, eben=0.0, korn=(2.4, 3.6), blende=0.4, laut=-32, tiefe=0.8, dazu=weit_weg(70, 1.8, 0.3)),
    # ---- Feuer --------------------------------------------------------------------------------------------------------
    "fire": W(["bl/fireplace"], 20, hoch=60, lang=True, eben=0.2, laut=-27),
    "lava": W(["en/lava1", "en/lava2"], 24, hoch=35, tief=5200, ton=1.7, eben=0.4, laut=-25, dazu=mische(("esc/4-161519-A-19", 0.45, 0.7, 2), ("esc/4-168155-A-15", 0.35, 0.5, 3))),
    # ---- Höhlen -------------------------------------------------------------------------------------------------------
    "cave_draft": W(["lu/wind", "ms/wind"] + esc("16", "2-109374-A", "2-104952-A", "2-104952-B"), 40, hoch=45, tief=900, ton=0.82, korn=(3.4, 5.0), blende=1.4, laut=-29, dazu=im_raum(2.8, 0.4)),
    "cave_deep": W(["lu/wind"] + esc("16", "5-157204-A", "5-157204-B"), 44, hoch=28, tief=420, ton=0.5, korn=(4.5, 6.5), blende=2.0, laut=-28, dazu=mische(("or/gong1_hit_0002", 0.35, 0.5, 3), ("esc/4-161519-A-19", 0.36, 0.6, 2))),
    "cave_dread": W(["sp/ambi_haunted_hum", "sp/ambi_drone", "sp/ambi_dark_woosh"], 48, hoch=30, tief=1400, ton=0.5, korn=(4.5, 6.5), blende=2.2, laut=-29, dazu=mische(("or/celli_trem_0004", 0.42, 0.4, 4), ("or/suscymbal_hit_0004", 0.36, 0.12, 2))),
    "drips": W(esc("15", "3-166326-A", "2-64963-A", "1-23094-A", "5-262641-A"), 30, hoch=300, eben=0.0, korn=(3.0, 4.2), laut=-33, rausch=0.8, dazu=im_raum(3.0, 0.45)),
    # ---- Unter Wasser ------------------------------------------------------------------------------------------------
    "reef": W(esc("12", "1-17742-A", "5-193473-A", "5-193473-B"), 24, hoch=2600, eben=0.3, laut=-31),
}

# =====================================================================================================================
# Nether, End und die Welten der Mod stehen in einer eigenen Tabelle (erst hier, denn sie braucht die Helfer von oben)
# =====================================================================================================================

from welten_tabelle import WELT_EINZEL, WELT_SCHLEIFEN  # noqa: E402

EINZEL.update(WELT_EINZEL)
SCHLEIFEN.update(WELT_SCHLEIFEN)

from tiefsee_tabelle import TIEF_EINZEL, TIEF_SCHLEIFEN  # noqa: E402

EINZEL.update(TIEF_EINZEL)
SCHLEIFEN.update(TIEF_SCHLEIFEN)
