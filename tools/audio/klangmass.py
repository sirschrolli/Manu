#!/usr/bin/env python3
"""
Ein Maß für alle Klänge (seit 4.0.0).

Misst jede Klangdatei der Mod, ordnet jedes Klangereignis aus sounds.json einer **Art** zu und prüft, ob es im
Zielbereich dieser Art liegt. Mit --apply bringt es Ausreißer hinein: Ein Ereignis, dessen Dateien im Mittel zu laut oder zu
leise sind, wird als Ganzes verschoben (bis knapp in den Bereich); eine einzelne Abwandlung, die weit von ihren
Geschwistern abweicht, rückt näher an sie heran; nichts darf über -1 dBTP hinausragen.

Das Maß ist die **Lautheitsspitze**: die K-gewichtete Lautheit (ITU-R BS.1770) im lautesten 100-ms-Fenster. So wiegt ein
kurzer Klick oder Schritt nicht weniger, nur weil er kürzer ist als das 400-ms-Fenster der Momentan-Lautheit. Teppiche
(Umgebungsschleifen) und Musik misst es über die ganze Länge (integrierte Lautheit). Eine Lautstärke aus sounds.json zählt
mit (0,5 sind −6 dB).

Die Arten und ihre Bereiche stehen in ARTEN; was mit Absicht leise ist (Schrollis warme Klänge seit 0.76, Ticken und Summen,
kleine Geräusche der Umgebung), gehört zur Art „sanft“. Klänge aus Minecraft (Verweise „minecraft:…“) misst es nicht.

Es prüft außerdem: Jede Datei, auf die sounds.json zeigt, gibt es, jede Datei gehört zu einem Ereignis, und jedes Ereignis
außer Teppichen und Musik hat einen Untertitel mit Text in Englisch und Deutsch.

Aufruf (aus dem Projektordner):
    python3 tools/audio/klangmass.py              # Bericht: was außerhalb liegt
    python3 tools/audio/klangmass.py --check      # wie oben, Fehlercode 1, wenn etwas außerhalb liegt oder fehlt
    python3 tools/audio/klangmass.py --apply      # Ausreißer angleichen (die Dateien werden neu kodiert)
    python3 tools/audio/klangmass.py --json x.json  # alle Messwerte in eine Datei

Nach jedem Klang-Skript, das Dateien neu schreibt, einmal `--apply` laufen lassen – die Skripte pegeln nach ihren eigenen
Zielen, dieses Werkzeug hält das Ganze im Maß.
"""
from __future__ import annotations

import argparse
import json
import math
import re
import statistics
import sys
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np
import pyloudnorm
import soundfile as sf

sys.path.insert(0, str(Path(__file__).resolve().parent))
from dsp import limiter, true_peak_db, write_ogg  # noqa: E402

ROOT = Path(__file__).resolve().parent.parent.parent
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "kingdomsatwar"
SOUNDS_JSON = ASSETS / "sounds.json"
SOUNDS = ASSETS / "sounds"
LANG = ROOT / "src" / "generated" / "resources" / "assets" / "kingdomsatwar" / "lang"

# Art: (Ziel, untere Grenze, obere Grenze) in LUFS – Lautheitsspitze, bei Teppich und Musik integrierte Lautheit
ARTEN: dict[str, tuple[float, float, float]] = {
    "stimme": (-15.5, -20.0, -11.0),     # Rufe, Grunzen, Zischen, Lachen im Ruhezustand
    "gebrüll": (-12.0, -16.0, -8.5),     # Brüllen, Erwachen, Heulen, Kreischen, Hörner
    "schmerz": (-13.0, -17.0, -9.5),
    "tod": (-12.5, -16.5, -9.0),
    "angriff": (-13.0, -18.0, -8.5),     # Bisse, Hiebe, Würfe, Zauber, Aufschläge
    "schritt": (-17.5, -23.0, -12.5),
    "flügel": (-14.5, -20.0, -10.0),
    "umgebung": (-14.5, -20.5, -9.5),    # einzelne Klänge der Biome (Vögel, Knacken, Funkeln …)
    "teppich": (-23.0, -27.0, -19.5),    # Umgebungsschleifen (integriert)
    "quelle": (-18.5, -20.5, -16.0),     # Schleifen, die von einem einzigen Ding kommen und sich gegen die Teppiche behaupten müssen (integriert)
    "gerät": (-13.5, -19.5, -8.5),       # Blöcke, Gegenstände, Anzeigen
    "sanft": (-22.0, -30.0, -14.0),      # mit Absicht leise: Summen, Ticken, Schrollis warme Klänge
    "musik": (-20.0, -22.5, -17.5),      # integriert
    "erzähler": (-11.5, -14.5, -9.0),    # Erzähler des Intros und der Kapitel
    "sprache": (-11.5, -14.5, -9.0),     # Sprachzeilen der Soldaten
}
INTEGRIERT = {"teppich", "quelle", "musik"}
# das Boot über einem Taucher: ein Punkt gegen vier Schleifen ringsum (seit 2.0)
QUELLEN = {"ambient.loop.boat_wash"}
# eine Abwandlung darf so weit von ihren Geschwistern abweichen, sonst rückt sie heran (bis auf NAEHER)
STREUUNG = 4.5
NAEHER = 3.0
# Spitzenpegel nach dem Angleichen
DECKE = -1.0
# so knapp in den Bereich hinein
RAND = 0.5
# Dateien, die es nicht verändert (die Klänge von PatPat stehen unter LGPL-3.0 und bleiben, wie sie sind)
UNBERUEHRT = ("patpat/",)
# schon einmal so weit angehoben, wie es der Anschlag erlaubt: Diese harten Klänge (Klicks, Schläge mit hoher Spitze) bleiben
# etwas unter ihrem Bereich, statt dass der Begrenzer sie zerdrückt
ANSCHLAG_GEPRUEFT = {
    "entity/sea/giant_crab_pinch1.ogg", "entity/sea/giant_crab_pinch2.ogg", "entity/sea/giant_crab_death1.ogg",
    "entity/sea/reef_colossus_clack1.ogg", "entity/sea/reef_colossus_clack2.ogg", "entity/sea/reef_colossus_clack3.ogg",
    # Manuels rollende Würfel (seit 4.0.2)
    "entity/dungeon/dungeon_master_ambient3.ogg", "entity/dungeon/dungeon_master_ambient6.ogg",
    # der Tod von Kristallkriecher und Skarabäus: zerspringende Kristalle, brechender Panzer, Klicken (seit 4.0.3)
    "entity/wild/crystal_crawler_death1.ogg", "entity/wild/crystal_crawler_death2.ogg",
    "entity/wild/scarab_death1.ogg", "entity/wild/scarab_death2.ogg",
    # das Spiegelbild: ein Riss im Glas, ein Zerspringen (seit 4.0.4)
    "entity/folk/mirror_image_hurt1.ogg", "entity/folk/mirror_image_hurt2.ogg", "entity/folk/mirror_image_hurt3.ogg",
    "entity/folk/mirror_image_death1.ogg", "entity/folk/mirror_image_death2.ogg",
}

STEP = re.compile(r"(^|_)(step|steps|walk|slither|crawl|scuttle|patter|hoof|hooves)$")
WING = re.compile(r"(^|_)(flap|wings|wing|feathers|flutter|glide)$")
DEATH = re.compile(r"(^|_)(death|die)$")
HURT = re.compile(r"(^|_)hurt$")
ROAR = re.compile(r"(^|_)(roar|awaken|awake|fury|horn|scream|rage|bellow|screech|howl|war_cry|battle_cry|shriek)$")
VOICE = re.compile(r"(^|_)(ambient|idle|call|say|growl|hiss|laugh|bay|sniff|purr|chirp|cackle|whisper|moan|angry|grunt|"
                   r"squeak|bark|snort|sing|song|giggle|taunt|voice|cry|eat|hoot|coo|bleat|moo|chatter|trill|whine|yelp|"
                   r"croak|honk|caw|squawk|gurgle|grumble|mutter|sigh|breath|breathe|pant|yawn|snore)$")
# mit Absicht leise (siehe oben); vor allen anderen Regeln
SANFT = [re.compile(p) for p in (
    r"^entity\.(schrolli|seraphling)\.",                 # Schrolli der Schöpfer: warme, leisere Klänge (seit 0.76)
    r"^(block|item)\.creator_",                          # sein Altar und sein Zepter
    r"(^|[._])(tick|hum)$",                              # Ticken, Summen
    r"^ambient\.spot\.(pebbles|twig_snap|leaf_rustle|drip|creak)$",
    r"^block\.fae_portal\.ambient$",
    r"^entity\.hour_warden\.ambient$",                   # sein ruhiges Tick-Tack
)]


def art(key: str) -> str:
    """Die Art eines Klangereignisses nach seinem Namen."""
    if key.startswith("music."):
        return "musik"
    if key.startswith(("intro.", "story.")):
        return "erzähler"
    if key.startswith("voice."):
        return "sprache"
    if key in QUELLEN:
        return "quelle"
    if key.startswith(("ambient.bed.", "ambient.loop.")):
        return "teppich"
    if any(p.search(key) for p in SANFT):
        return "sanft"
    if key.startswith("ambient."):
        return "umgebung"
    if key.startswith(("item.", "block.", "hero.", "boss.")):
        return "gerät"
    last = key.split(".")[-1]
    for rule, name in ((STEP, "schritt"), (WING, "flügel"), (DEATH, "tod"), (HURT, "schmerz"), (ROAR, "gebrüll"),
                       (VOICE, "stimme")):
        if rule.search(last):
            return name
    return "angriff"


# ---------------------------------------------------------------------------------------------------------- Messen

_METERS: dict[int, pyloudnorm.Meter] = {}


def _k_power(x: np.ndarray, sr: int) -> np.ndarray:
    meter = _METERS.setdefault(sr, pyloudnorm.Meter(sr))
    y = x.astype(np.float64)
    for f in meter._filters.values():  # noqa: SLF001 – die K-Filter von pyloudnorm
        y = np.stack([f.apply_filter(y[:, c]) for c in range(y.shape[1])], axis=1)
    return np.sum(y ** 2, axis=1)


def spitze(x: np.ndarray, sr: int, window: float = 0.1) -> float:
    """Lautheitsspitze: K-gewichtete Lautheit im lautesten Fenster (Standard 100 ms, Schritt ein Viertel davon)."""
    p = _k_power(x, sr)
    win = max(1, int(window * sr))
    if len(p) < win:
        p = np.concatenate([p, np.zeros(win - len(p))])
    c = np.concatenate([[0.0], np.cumsum(p)])
    starts = np.arange(0, len(p) - win + 1, max(1, win // 4))
    ms = (c[starts + win] - c[starts]) / win
    return float(-0.691 + 10 * math.log10(float(ms.max()) + 1e-12))


def integriert(x: np.ndarray, sr: int) -> float:
    meter = _METERS.setdefault(sr, pyloudnorm.Meter(sr))
    if len(x) < int(0.4 * sr):
        return spitze(x, sr, 0.4)
    return float(meter.integrated_loudness(x.astype(np.float64)))


@dataclass
class Datei:
    path: Path
    rel: str
    sr: int = 0
    dauer: float = 0.0
    spitze: float = 0.0
    integriert: float = 0.0
    true_peak: float = 0.0
    nutzer: list[tuple[str, float]] = field(default_factory=list)   # (Ereignis, Lautstärke in dB)


def messen(datei: Datei) -> None:
    x, sr = sf.read(datei.path, always_2d=True, dtype="float32")
    datei.sr = sr
    datei.dauer = len(x) / sr
    datei.spitze = spitze(x, sr)
    datei.integriert = integriert(x, sr)
    datei.true_peak = true_peak_db(x, sr)


# ---------------------------------------------------------------------------------------------------------- Ereignisse

@dataclass
class Ereignis:
    key: str
    art: str
    dateien: list[tuple[Datei, float]]   # (Datei, Lautstärke aus sounds.json in dB)
    untertitel: str | None

    def werte(self) -> list[float]:
        integ = self.art in INTEGRIERT
        return [(d.integriert if integ else d.spitze) + vol for d, vol in self.dateien]

    def mitte(self) -> float:
        return statistics.median(self.werte())


def laden() -> tuple[dict[str, Ereignis], dict[str, Datei], list[str]]:
    data = json.loads(SOUNDS_JSON.read_text(encoding="utf-8"))
    dateien: dict[str, Datei] = {}
    ereignisse: dict[str, Ereignis] = {}
    fehlen: list[str] = []
    for key, entry in data.items():
        liste = []
        for s in entry.get("sounds", []):
            if isinstance(s, dict) and s.get("type") == "event":
                continue
            name = s if isinstance(s, str) else s["name"]
            if not name.startswith("kingdomsatwar:"):
                continue
            rel = name.split(":", 1)[1] + ".ogg"
            path = SOUNDS / rel
            if not path.exists():
                fehlen.append(f"{key}: {rel}")
                continue
            vol = float(s.get("volume", 1.0)) if isinstance(s, dict) else 1.0
            vol_db = 20 * math.log10(vol) if vol > 0 else -60.0
            d = dateien.setdefault(rel, Datei(path, rel))
            d.nutzer.append((key, vol_db))
            liste.append((d, vol_db))
        if liste:
            ereignisse[key] = Ereignis(key, art(key), liste, entry.get("subtitle"))
    return ereignisse, dateien, fehlen


# ---------------------------------------------------------------------------------------------------------- Angleichen

def vorschlag(ereignisse: dict[str, Ereignis]) -> dict[str, tuple[float, list[str]]]:
    """Je Datei die Verstärkung in dB, die sie ins Maß bringt (mit den Gründen)."""
    plan: dict[str, tuple[float, list[str]]] = {}
    for ev in ereignisse.values():
        if ev.art in ("erzähler", "sprache"):
            continue
        _, lo, hi = ARTEN[ev.art]
        mitte = ev.mitte()
        g_ev = (lo + RAND - mitte) if mitte < lo else (hi - RAND - mitte) if mitte > hi else 0.0
        neue_mitte = mitte + g_ev
        integ = ev.art in INTEGRIERT
        for d, vol in ev.dateien:
            if d.rel.startswith(UNBERUEHRT):
                continue
            wert = (d.integriert if integ else d.spitze) + vol + g_ev
            g = g_ev
            grund = [f"{ev.key}: {ev.art} {mitte:.1f} → {neue_mitte:.1f}"] if g_ev else []
            if wert - neue_mitte > STREUUNG:
                g += neue_mitte + NAEHER - wert
                grund.append(f"{ev.key}: Abwandlung {wert - neue_mitte:+.1f} dB über den anderen")
            elif neue_mitte - wert > STREUUNG:
                g += neue_mitte - NAEHER - wert
                grund.append(f"{ev.key}: Abwandlung {neue_mitte - wert:.1f} dB unter den anderen")
            if abs(g) < 0.05 and d.true_peak <= DECKE + 0.3:
                continue
            if g > 0 and d.true_peak >= DECKE - 0.3 and d.rel in ANSCHLAG_GEPRUEFT:
                # lauter ginge nur, wenn der Begrenzer den Anschlag (Klicks, Schläge) zerdrückt – so bleibt er
                continue
            if d.rel in plan and abs(plan[d.rel][0] - g) > 0.5:
                # eine Datei in zwei Ereignissen, die Verschiedenes wollen: lieber nicht anfassen
                plan[d.rel] = (float("nan"), plan[d.rel][1] + grund + [f"{ev.key}: widerspricht – bleibt"])
                continue
            plan[d.rel] = (g, grund or [f"{ev.key}: Spitze {d.true_peak:.1f} dBTP"])
    return plan


def anwenden(datei: Datei, gain_db: float) -> float:
    """Verstärkt die Datei um gain_db – nimmt der Begrenzer dabei Spitzen weg, wird nachgelegt, bis das Ziel erreicht ist –
    und kodiert sie einmal neu. Gibt den neuen Spitzenpegel zurück."""
    x, sr = sf.read(datei.path, always_2d=True, dtype="float32")
    integ = any(art(k) in INTEGRIERT for k, _ in datei.nutzer)
    mass = integriert if integ else spitze
    ziel = mass(x, sr) + gain_db
    g = gain_db
    y = x
    for _ in range(4):
        y = (x * (10 ** (g / 20))).astype(np.float32)
        if true_peak_db(y, sr) > DECKE:
            y = limiter(y, sr, DECKE - 0.2)
        fehlt = ziel - mass(y, sr)
        if abs(fehlt) < 0.2 or fehlt < 0 and g <= gain_db:
            break
        g += fehlt
    write_ogg(y if y.shape[1] > 1 else y[:, 0], sr, datei.path, quality=6.0)
    return true_peak_db(y, sr)


# ---------------------------------------------------------------------------------------------------------- Prüfen

def untertitel_pruefen(ereignisse: dict[str, Ereignis]) -> list[str]:
    en = json.loads((LANG / "en_us.json").read_text(encoding="utf-8"))
    de = json.loads((LANG / "de_de.json").read_text(encoding="utf-8"))
    out = []
    for ev in ereignisse.values():
        if ev.art in INTEGRIERT or ev.key.startswith(("intro.", "story.")):
            continue
        if not ev.untertitel:
            out.append(f"{ev.key}: kein Untertitel")
        elif ev.untertitel not in en or ev.untertitel not in de:
            out.append(f"{ev.key}: Untertitel {ev.untertitel} ohne Text")
    return out


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--apply", action="store_true", help="Ausreißer angleichen (Dateien neu kodieren)")
    ap.add_argument("--check", action="store_true", help="Fehlercode 1, wenn etwas außerhalb liegt oder fehlt")
    ap.add_argument("--json", type=Path, help="alle Messwerte in diese Datei schreiben")
    ap.add_argument("--nur", default="", help="nur Dateien, deren Pfad so beginnt, angleichen (ambient/)")
    args = ap.parse_args()

    ereignisse, dateien, fehlen = laden()
    for d in dateien.values():
        messen(d)
    alle = {p.relative_to(SOUNDS).as_posix() for p in SOUNDS.rglob("*.ogg")}
    verwaist = sorted(alle - set(dateien))
    untertitel = untertitel_pruefen(ereignisse)
    plan = vorschlag(ereignisse)

    if args.json:
        args.json.write_text(json.dumps({
            "dateien": {r: {"dauer": round(d.dauer, 3), "spitze": round(d.spitze, 2), "integriert": round(d.integriert, 2),
                            "true_peak": round(d.true_peak, 2), "nutzer": [k for k, _ in d.nutzer]} for r, d in sorted(dateien.items())},
            "ereignisse": {k: {"art": e.art, "mitte": round(e.mitte(), 2)} for k, e in sorted(ereignisse.items())},
        }, ensure_ascii=False, indent=1), encoding="utf-8")

    # Bericht
    arten: dict[str, list[float]] = {}
    for ev in ereignisse.values():
        arten.setdefault(ev.art, []).append(ev.mitte())
    print(f"{len(dateien)} Dateien in {len(ereignisse)} Ereignissen gemessen")
    for name, (ziel, lo, hi) in ARTEN.items():
        werte = sorted(arten.get(name, []))
        if not werte:
            continue
        draussen = sum(1 for w in werte if w < lo or w > hi)
        print(f"  {name:9s} {len(werte):4d} Ereignisse, Mitte {statistics.median(werte):6.1f} (Ziel {ziel:5.1f}, {lo:5.1f} … {hi:5.1f}),"
              f" außerhalb {draussen}")
    aendern = {r: g for r, g in plan.items() if not math.isnan(g[0]) and r.startswith(args.nur)}
    bleibt = {r: g for r, g in plan.items() if math.isnan(g[0])}
    print(f"anzugleichen: {len(aendern)} Dateien" + (f", {len(bleibt)} widersprüchlich (bleiben)" if bleibt else ""))
    for rel, (g, gruende) in sorted(aendern.items(), key=lambda t: t[1][0]):
        print(f"  {g:+5.1f} dB  {rel}  ({'; '.join(gruende)})")
    for rel, (_, gruende) in bleibt.items():
        print(f"  bleibt  {rel}  ({'; '.join(gruende)})")
    for f in fehlen:
        print("fehlt:", f)
    for v in verwaist:
        print("ohne Ereignis:", v)
    for u in untertitel:
        print("Untertitel:", u)

    if args.apply and aendern:
        for rel, (g, _) in aendern.items():
            tp = anwenden(dateien[rel], g)
            print(f"  angeglichen {rel}: {g:+.1f} dB, Spitze {tp:.1f} dBTP")
        print(f"{len(aendern)} Dateien angeglichen")
        return 0
    if args.check and (aendern or fehlen or untertitel):
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
