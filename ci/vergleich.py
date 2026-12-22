"""
Runde 5, nur auf GitHub: lädt einige Schritt- und Knurrlaute von Minecraft (nur zum Vergleich, sie landen nirgends im Repo) und
reiht sie genauso zu einem Gang wie die eigenen Klänge – als Eichung: Erkennt das Netz echte Aufnahmen als Schritte? Dazu
Kennzahlen jeder Aufnahme (Hüllkurve, Spektrum, Tonhöhe, Pulsrate) als merkmale.json, nur Zahlen.
Aufruf: vergleich.py vergleich.json KLANGORDNER MERKMALE.json
"""
import json
import math
import os
import sys
import urllib.request

import numpy as np
import soundfile as sf
from scipy import signal

sys.path.insert(0, os.path.dirname(__file__))
from gang import SR, bett, gang  # noqa: E402

hashes = json.load(open(sys.argv[1]))
klang = sys.argv[2]
ziel_merkmale = sys.argv[3]
LAGER = os.environ.get("VANILLA_DIR", "/tmp/vanilla")
os.makedirs(LAGER, exist_ok=True)


def holen(gruppe):
    xs = []
    for h in hashes[gruppe]:
        p = f"{LAGER}/{h}.ogg"
        if not os.path.exists(p):
            urllib.request.urlretrieve(f"https://resources.download.minecraft.net/{h[:2]}/{h}", p)
        x, rate = sf.read(p, always_2d=True, dtype="float64")
        x = x.mean(axis=1)
        if rate != SR:
            g = math.gcd(rate, SR)
            x = signal.resample_poly(x, SR // g, rate // g)
        xs.append((x, rate))
    return xs


def merkmale(x, rate):
    n = len(x)
    out = {"dauer": round(n / SR, 3), "rate": rate}
    fr = int(0.005 * SR)
    rms = np.array([np.sqrt(np.mean(x[i:i + fr] ** 2)) + 1e-9 for i in range(0, n - fr, fr)])
    db = 20 * np.log10(rms / rms.max())
    out["huelle_db_5ms"] = [round(float(v), 1) for v in db[:120]]
    out["spitze_bei_ms"] = int(np.argmax(rms) * 5)
    f, pxx = signal.welch(x, SR, nperseg=4096)
    mitten = [50 * 2 ** (k / 3) for k in range(25)]  # 50 Hz … 12,7 kHz
    baender = []
    for fc in mitten:
        m = (f >= fc / 2 ** (1 / 6)) & (f < fc * 2 ** (1 / 6))
        baender.append(10 * np.log10(np.sum(pxx[m]) + 1e-20))
    baender = np.array(baender) - max(baender)
    out["terz_hz"] = [round(v) for v in mitten]
    out["terz_db"] = [round(float(v), 1) for v in baender]
    # Schwerpunkt über die Zeit (10 ms)
    fr2 = int(0.01 * SR)
    cs = []
    for i in range(0, min(n - fr2, 60 * fr2), fr2):
        seg = x[i:i + fr2] * np.hanning(fr2)
        sp = np.abs(np.fft.rfft(seg, 2048))
        ff = np.fft.rfftfreq(2048, 1 / SR)
        cs.append(float(np.sum(ff * sp) / (np.sum(sp) + 1e-12)))
    out["schwerpunkt_hz_10ms"] = [round(c) for c in cs]
    out["scheitel"] = round(float(np.max(np.abs(x)) / (np.sqrt(np.mean(x ** 2)) + 1e-12)), 2)
    # Tonhöhe (Autokorrelation, 40 ms Fenster, 20 ms Schritt) und wie periodisch
    th = []
    w = int(0.04 * SR)
    for i in range(0, n - w, int(0.02 * SR)):
        seg = x[i:i + w] - np.mean(x[i:i + w])
        if np.sqrt(np.mean(seg ** 2)) < 0.02 * np.max(np.abs(x)):
            continue
        ac = np.correlate(seg, seg, "full")[w - 1:]
        ac = ac / (ac[0] + 1e-12)
        lo, hi = int(SR / 600), int(SR / 40)
        k = lo + int(np.argmax(ac[lo:hi]))
        th.append([round(SR / k, 1), round(float(ac[k]), 2)])
    out["tonhoehe_hz_periodizitaet"] = th[:80]
    # Pulsrate: Spektrum der Hüllkurve (1 kHz), Spitze zwischen 4 und 80 Hz
    env = np.abs(signal.hilbert(x))
    env = signal.resample_poly(env, 1000, SR)
    env = env - np.mean(env)
    if len(env) > 256:
        sp = np.abs(np.fft.rfft(env * np.hanning(len(env))))
        ff = np.fft.rfftfreq(len(env), 1 / 1000)
        m = (ff >= 4) & (ff <= 80)
        out["pulsrate_hz"] = round(float(ff[m][np.argmax(sp[m])]), 1)
    return out


SCHRITT = ["Walk, footsteps", "Run", "Shuffle"]
GEGEN = ["gunshots", "fireworks", "knocking on a door", "a drum being hit", "machine gun fire", "applause", "rain on a roof"]
WOLF = ["Growling", "Dog", "Canidae, dogs, wolves", "Snarl", "Animal"]
GEGEN_KNURR = ["a person grunting", "a man burping", "an engine idling", "a cat purring"]
# name: (Gruppe, Abstand, Ort, Muster, Beschreibung, Ziel, Gegen, auch mit Bett)
GAENGE = {
    "v_kies": ("step/gravel", 0.55, "feld", None, "footsteps walking on gravel", SCHRITT, GEGEN, True),
    "v_gras": ("step/grass", 0.5, "feld", None, "footsteps walking on grass", SCHRITT, GEGEN, True),
    "v_schnee": ("step/snow", 0.6, "feld", None, "footsteps in snow", SCHRITT, GEGEN, False),
    "v_holz": ("step/wood", 0.55, "halle", None, "footsteps walking on a wooden floor", SCHRITT, GEGEN, True),
    "v_stein": ("step/stone", 0.55, "feld", None, "footsteps walking on stone", SCHRITT, GEGEN, False),
    "v_sand": ("step/sand", 0.55, "feld", None, "footsteps walking on sand", SCHRITT, GEGEN, False),
    "v_kuh": ("mob/cow/step", 0.45, "feld", None, "a cow walking", SCHRITT + ["Cattle, bovinae"], GEGEN, True),
    "v_pferd_holz": ("mob/horse/wood", 0.0, "feld", [0.13, 0.32], "a horse walking on wood", ["Clip-clop", "Horse", "Walk, footsteps"],
                     GEGEN, False),
    "v_pferd_weich": ("mob/horse/soft", 0.0, "feld", [0.13, 0.32], "a horse walking on soft ground",
                      ["Clip-clop", "Horse", "Walk, footsteps"], GEGEN, False),
    "v_ravager": ("mob/ravager/step", 0.9, "feld", None, "heavy footsteps of a giant beast", SCHRITT + ["Thump, thud"],
                  GEGEN + ["an explosion", "thunder"], False),
    "v_baer": ("mob/polarbear/step", 0.5, "feld", None, "a bear walking", SCHRITT, GEGEN, False),
    "v_wolf": ("mob/wolf/step", 0.35, "feld", None, "a dog walking", SCHRITT, GEGEN, False),
    "v_zombie": ("mob/zombie/step", 0.55, "feld", None, "footsteps", SCHRITT, GEGEN, False),
    "v_golem": ("mob/irongolem/walk", 0.9, "feld", None, "heavy metal footsteps", SCHRITT + ["Thump, thud"], GEGEN, False),
    "v_sniffer": ("mob/sniffer/step", 0.8, "feld", None, "heavy footsteps of a large animal", SCHRITT + ["Thump, thud"], GEGEN, False),
}
KNURREN = {
    "v_knurr_gross": ("mob/wolf/big/growl", "a dog growling", WOLF, GEGEN_KNURR),
    "v_knurr_klassisch": ("mob/wolf/classic/growl", "a dog growling", WOLF, GEGEN_KNURR),
    "v_knurr_wuetend": ("mob/wolf/angry/growl", "a dog growling", WOLF, GEGEN_KNURR),
    "v_hoglin": ("mob/hoglin/angry", "a wild boar grunting angrily", ["Pig", "Oink", "Grunt", "Animal"], GEGEN_KNURR),
    "v_eisbaer_warnung": ("mob/polarbear/warning", "a bear roaring", ["Roar", "Growling", "Animal"], GEGEN_KNURR),
}

besch_pfad = os.path.join(klang, "beschreibung.json")
besch = json.load(open(besch_pfad, encoding="utf-8"))
alle_merkmale = {}


def speichern(name, x, text, ziel, gegen):
    x = np.asarray(x, dtype=float)
    x = x / (np.max(np.abs(x)) + 1e-9) * 0.7
    sf.write(os.path.join(klang, name + ".wav"), x, SR)
    besch[name + ".wav"] = {"text": text, "ziel": ziel, "gegen": gegen}


for i, (name, (gruppe, abstand, ort, muster, text, ziel, gegen, mit_bett)) in enumerate(GAENGE.items()):
    xs = holen(gruppe)
    alle_merkmale[gruppe] = [merkmale(x, rate) for x, rate in xs]
    folge = [x for x, _ in xs]
    while len(folge) < 8:
        folge = folge + folge
    y = gang(folge[:8], abstand, 9000 + i, ort, muster)
    speichern(name, y, text, ziel, gegen)
    if mit_bett:
        speichern(name + "_b", bett(y, 9100 + i), text, ziel, gegen)
for i, (name, (gruppe, text, ziel, gegen)) in enumerate(KNURREN.items()):
    xs = holen(gruppe)
    alle_merkmale[gruppe] = [merkmale(x, rate) for x, rate in xs]
    teile = []
    for x, _ in xs:
        teile += [x / (np.max(np.abs(x)) + 1e-9), 0.4]
    from natur import folge as folge_n, raum  # noqa: E402
    speichern(name, raum(folge_n(teile), "feld", 9200 + i), text, ziel, gegen)

# Eichung der Nähe: zwei echte Aufnahmen derselben Art auf verschiedenem Boden (so nah kommt „verwandt, aber anders“)
KREUZ = {"v_kies": "v_schnee", "v_gras": "v_sand", "v_holz": "v_stein", "v_kuh": "v_baer", "v_ravager": "v_sniffer", "v_wolf": "v_zombie",
         "v_pferd_holz": "v_pferd_weich", "v_knurr_klassisch": "v_knurr_gross", "v_knurr_wuetend": "v_knurr_gross"}
for a, b in KREUZ.items():
    if a + ".wav" in besch and b + ".wav" in besch:
        besch[a + ".wav"]["vorbild"] = b + ".wav"
json.dump(besch, open(besch_pfad, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
json.dump(alle_merkmale, open(ziel_merkmale, "w", encoding="utf-8"), ensure_ascii=False)
print(len(GAENGE) + len(KNURREN), "Vergleichsklänge,", sum(len(v) for v in alle_merkmale.values()), "Aufnahmen vermessen")
