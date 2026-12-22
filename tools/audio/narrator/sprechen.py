#!/usr/bin/env python3
"""
Schritt 1 (seit 1.0 Beta 17) – alle Zeilen des Erzählers sprechen und bewerten (Texte: lines.py und lines_mehr.py):

    sprechen.py sprechen TEIL TEILE AUSGABE       TEIL (0 …) von TEILE: jede Zeile in mehreren Aufnahmen (Einstellungen: sprechen.json)
    sprechen.py messen   AUSGABE [BEHALTEN]       verhört (Whisper) und vermisst sie; nur die BEHALTEN besten je Zeile bleiben

Es spricht ZONOS3-Mini (https://github.com/Zyphra/ZONOS3-Mini, Apache-2.0) mit seinen mitgelieferten Stimmen „Wolfgang“ (Deutsch) und „Rupert“
(Englisch). Der Server (servers/ggml, reicht ohne Grafikkarte) steht in $ZONOS_BIN, die Netze in $ZONOS_GGUF, die Stimmen in $ZONOS_STIMMEN.
Wörter, die das Netz falsch ausspricht, stehen in sprechen.json unter „aussprache“ in Lautschrift; das versteht nur backbone-ptq-edit.gguf.
Zum Messen: pip install faster-whisper jiwer librosa soundfile praat-parselmouth. Danach: waehlen.py, dann finish.py.
"""
import json, os, re, subprocess, sys, time, urllib.error, urllib.request, zlib
from pathlib import Path

HIER = Path(__file__).resolve().parent
A = json.load(open(HIER / "sprechen.json", encoding="utf-8"))

# Was in der Regieanweisung steht (Englisch) und was der Sprecher daraus macht
REGIE = [
    (("hushed", "whisper", "whispering", "quiet", "quietly", "softly", "breath", "low", "barely"), {"delivery.whisper": 0.45}),
    (("sorrowful", "sad", "eulogy", "lonely", "moved", "tender", "farewell", "hollow"), {"emotions.sad": 2.0}),
    (("triumphant", "heroic", "joyful", "majestic", "grand", "powerful", "exhilarated", "stirring", "strength"), {"mood.arousal": 1.6, "mood.valence": 1.1}),
    (("urgent", "alarm", "alarmed", "tense", "tension", "rallying", "breathless", "battle", "dramatic"), {"mood.arousal": 1.4, "mood.valence": -0.4}),
    (("dark", "ominous", "foreboding", "grim", "menace", "dread", "horrified", "uneasy", "eerie", "unsettling"), {"mood.valence": -0.9, "mood.arousal": 0.4}),
    (("warm", "kindly", "encouraging", "hopeful", "gentle", "content", "smile", "smiling", "proud", "pleased"), {"mood.valence": 0.9}),
    (("slow", "solemn", "grave", "measured", "heavy", "declaration"), {"delivery.tempo": -0.3}),
    (("calm", "peaceful", "relieved", "wise"), {"emotions.serene": 1.2}),
    (("stern", "defiant", "scornful", "menace", "growl"), {"emotions.angry": 0.6, "mood.arousal": 0.5}),
    (("playful", "amused", "theatrical", "humor", "sly", "eccentric", "ringmaster"), {"expressive.expressive": 1.5, "mood.valence": 0.6}),
]
GRENZE = {"delivery.whisper": (0, 0.8), "emotions.sad": (0, 2.6), "mood.arousal": (-1, 2.0), "mood.valence": (-1.5, 1.5), "delivery.tempo": (-0.6, 0.4),
          "emotions.serene": (0, 1.5), "emotions.angry": (0, 0.8), "expressive.expressive": (0, 3.5), "delivery.conversational": (-1, 3)}
PAUSE = {0: "\ue003", 1: "\ue004", 2: "\ue005", 3: "\ue006"}        # rund 0,25 / 0,5 / 1 / 2 Sekunden


def zeilen() -> list[dict]:
    sys.path.insert(0, str(HIER.parent))
    from lines import EXTRA, NARRATION, STORY
    from lines_mehr import paragraphs
    aus = [dict(z, id=f"intro_{i:02d}") for i, z in enumerate(NARRATION, start=1)] + list(STORY) + list(EXTRA) + list(paragraphs())
    nur = A.get("nur")
    return [z for z in aus if not nur or re.fullmatch(nur, z["id"])]


def regler(z: dict, staerke: float) -> dict:
    """Aus der Regieanweisung (und sprechen.json, „zeilen“) die Einstellungen des Vortrags."""
    eigene = A.get("zeilen", {}).get(z["id"], {})
    summe = dict(A.get("regler", {}))
    if "regler" in eigene:
        dazu = [eigene["regler"]]
    else:
        # zählt, was vorn steht: „hushed, then …“ beginnt leise
        worte = re.findall(r"[a-z']+", z.get("style", "").lower())
        dazu = [w for namen, w in REGIE if any(n in worte for n in namen)][:3]
    for d in dazu:
        for a, b in d.items():
            summe[a] = summe.get(a, 0) + b * staerke
    return {a: round(min(max(b, GRENZE.get(a, (-9, 9))[0]), GRENZE.get(a, (-9, 9))[1]), 2) for a, b in summe.items() if abs(b) > 0.04}


AUF, ZU = "\ue000", "\ue001"          # dazwischen steht ein Wort in Lautschrift (docs/guide.md von ZONOS3: Pronunciation input)
LAUTE = {s: dict(woerter) for s, woerter in A.get("aussprache", {}).items()}


def text(z: dict, sprache: str, tausch: dict | None = None) -> str:
    """Was gesprochen wird: Lautschrift für Wörter, die das Netz sonst falsch ausspricht, und echte Pausen, wo der Satz innehält.
    TAUSCH ersetzt Laute nur in dieser Aufnahme (ö offener, wenn es sonst wie ü klingt)."""
    t = z.get(f"{sprache}_tts", z[sprache])
    kennt = dict(LAUTE.get(sprache, {}))
    for von, nach in (tausch or {}).items():
        kennt = {w: l.replace(von, nach) for w, l in kennt.items()}
    if kennt:
        t = re.sub(r"[^\W\d_]+", lambda m: AUF + kennt[m[0]] + ZU if m[0] in kennt else m[0], t)
    if A.get("pausen", True):
        t = re.sub(r"\s*…\s*", "… " + PAUSE[1] + " ", t)
        t = re.sub(r"\s+–\s+", " – " + PAUSE[0] + " ", t)
    return " ".join(t.split())


def sprechen(teil: int, teile: int, aus: Path) -> None:
    aus.mkdir(parents=True, exist_ok=True)
    alle = [(z, s) for z in zeilen() for s in A["sprachen"] if not A.get("nur_aussprache") or AUF in text(z, s)]
    # lange und kurze Zeilen gerecht verteilen
    alle.sort(key=lambda p: -len(p[0][p[1]]))
    meine = [p for i, p in enumerate(alle) if (i % (2 * teile) if i % (2 * teile) < teile else 2 * teile - 1 - i % (2 * teile)) == teil]
    G = Path(os.environ["ZONOS_GGUF"])
    backbone = next(p for p in (G / "backbone-ptq-edit.gguf", G / "backbone-f16.gguf", G / "backbone-ptq.gguf") if p.exists())
    log = open("server.log", "w")
    srv = subprocess.Popen([os.environ["ZONOS_BIN"], str(backbone), "--tts-default-voices-dir", os.environ["ZONOS_STIMMEN"], "--port", "1919"],
                           stdout=log, stderr=subprocess.STDOUT)

    def ruf(pfad, daten=None):
        r = urllib.request.Request(f"http://127.0.0.1:1919{pfad}", None if daten is None else json.dumps(daten).encode(), {"Content-Type": "application/json"})
        with urllib.request.urlopen(r, timeout=900) as a:
            return a.read()

    for _ in range(180):
        try:
            ruf("/v2/capabilities"); break
        except Exception:  # noqa: BLE001
            if srv.poll() is not None:
                sys.exit(f"Server beendet mit {srv.returncode}: " + open("server.log").read()[-2000:])
            time.sleep(2)
    laute = (json.loads(ruf("/v2/capabilities")).get("phoneme_tokens") or {}).get("symbols", [])
    for woerter in LAUTE.values():        # Zeichen, die das Netz nicht kennt (die Betonung), fallen weg; ohne Lautschrift-Netz alles
        for w, l in list(woerter.items()):
            woerter[w] = "".join(c for c in l if c in laute)
            if not woerter[w]:
                del woerter[w]
    wer = {s.get("name", s["id"]): s["id"] for s in json.loads(ruf("/v2/speakers"))["speakers"]}
    kennung = {s: next(i for a, i in wer.items() if n.lower() in a.lower()) for s, n in A["stimme"].items()}
    print(len(meine), "Zeilen,", len(A["aufnahmen"]), "Aufnahmen je Zeile", flush=True)
    for t, art in enumerate(A["aufnahmen"]):
        for z, s in meine:
            d = {"stream": False, "format": "wav", "speaker_mode": "reference", "topk": 80, **A["werte"], **art.get("werte", {}), "text": text(z, s, art.get("laute")),
                 "language": {"de": "de", "en": "en_gb"}[s], "speaker_embedding_id": kennung[s], "seed": zlib.crc32(f"{z['id']}{s}{A.get('lauf', 0)}".encode()) % 1000000 + 7919 * t}
            if z.get("slow"):
                d["condition_values"] = {**d.get("condition_values", {}), "speaking_rate": round(d.get("condition_values", {}).get("speaking_rate", 13.0) / z["slow"], 2)}
            r = regler(z, art.get("regie", 1.0))
            if r:
                d["controls"] = r
            anfang = time.time()
            try:
                wav = ruf("/v2/generate", d)
            except urllib.error.HTTPError as e:
                print("FEHLER", z["id"], s, e.code, e.read()[:300], flush=True); continue
            (aus / f"{z['id']}__{s}_{t}.wav").write_bytes(wav)
            print(z["id"], s, t, round(len(wav) / 88200, 1), "s in", round(time.time() - anfang, 1), "s", r, flush=True)
    srv.terminate()


def worte(s: str) -> str:
    s = re.sub(r"[\ue000-\uf8ff]", " ", s.lower().replace("ß", "ss"))
    return " ".join(re.sub(r"[^\wäöü ]", " ", s).split())


def messen(aus: Path, behalten: int) -> None:
    import jiwer, librosa, numpy as np, parselmouth, soundfile as sf
    from faster_whisper import WhisperModel
    ohr = WhisperModel("large-v3-turbo", device="cpu", compute_type="int8", cpu_threads=4)
    texte = {z["id"]: z for z in zeilen()}
    namen = " ".join(A.get("namen", []))
    werte = {}
    for f in sorted(aus.glob("*__*.wav")):
        zid, rest = f.stem.split("__"); s = rest.split("_")[0]
        x, _ = librosa.load(f, sr=16000)
        seg, _ = ohr.transcribe(x, language=s, beam_size=5, initial_prompt=namen or None)
        seg = list(seg); gehoert = " ".join(q.text for q in seg).strip()
        soll = texte[zid].get(f"{s}_tts", texte[zid][s])
        k = parselmouth.Sound(str(f)); k = k.convert_to_mono() if k.n_channels > 1 else k
        p = k.to_pitch_ac(time_step=0.01, pitch_floor=50, pitch_ceiling=320).selected_array["frequency"]; v = p[p > 0]
        pp = parselmouth.praat.call(k, "To PointProcess (periodic, cc)", 50, 320)
        h = k.to_harmonicity_cc(time_step=0.01, minimum_pitch=50).values
        st = 12 * np.log2(v / np.median(v)) if len(v) > 5 else np.zeros(6)
        paar = (p[1:] > 0) & (p[:-1] > 0); sprung = np.abs(12 * np.log2(p[1:][paar] / p[:-1][paar])) if paar.any() else np.zeros(1)
        werte[f.name] = dict(id=zid, sprache=s, wer=round(jiwer.wer(worte(soll), worte(gehoert)), 3), gehoert=gehoert, dauer=round(len(x) / 16000, 2),
                             sicher=round(float(np.mean([q.avg_logprob for q in seg])) if seg else -9, 2),
                             f0=round(float(np.median(v)), 1) if len(v) else 0, umfang=round(float(np.percentile(st, 95) - np.percentile(st, 5)), 1),
                             hnr=round(float(np.mean(h[h > -100])), 1), spruenge=round(100 * float(np.mean(sprung > 1.0)), 1), stehend=round(100 * float(np.mean(sprung < 0.02)), 1),
                             jitter=round(100 * parselmouth.praat.call(pp, "Get jitter (local)", 0, 0, 0.0001, 0.02, 1.3), 2))
    tief = {s: float(np.median([w["f0"] for w in werte.values() if w["sprache"] == s] or [110])) for s in ("de", "en")}
    for n, w in werte.items():
        # verständlich zuerst, dann so nah wie möglich an den Messwerten echter Sprecher (Thorsten: Jitter 2,7–3,6 %, HNR 8,7–11,4 dB, Umfang
        # 11,6–14,4 Halbtöne); springende und stehende Töne klingen nach Maschine, eine höhere Lage passt nicht zum Erzähler
        w["note"] = round(-10.0 * w["wer"] - 0.5 * abs(w["jitter"] - 3.15) / 0.4 - 0.4 * abs(w["hnr"] - 10.3) / 1.4 - 0.4 * abs(w["umfang"] - 13.0) / 2.0
                          - 0.5 * max(0, w["f0"] - tief[w["sprache"]]) / 8.0 - 0.1 * max(0, w["spruenge"] - 4) - 0.04 * max(0, w["stehend"] - 8)
                          + 2.0 * min(0, w["sicher"] + 0.35), 3)
        print(n, {k: v for k, v in w.items() if k not in ("id", "sprache")}, flush=True)
    gruppen = {}
    for n, w in werte.items():
        gruppen.setdefault((w["id"], w["sprache"]), []).append(n)
    for g in gruppen.values():
        for n in sorted(g, key=lambda n: -werte[n]["note"])[behalten:]:
            (aus / n).unlink()
            werte[n]["weg"] = True
    for n in list(werte):
        if not werte[n].get("weg"):
            x, sr = sf.read(aus / n); sf.write(aus / (n[:-4] + ".flac"), x, sr, subtype="PCM_16"); (aus / n).unlink()
    json.dump(werte, open(aus / "bericht.json", "w"), ensure_ascii=False, indent=1)


if __name__ == "__main__":
    if sys.argv[1] == "sprechen":
        sprechen(int(sys.argv[2]), int(sys.argv[3]), Path(sys.argv[4]))
    else:
        messen(Path(sys.argv[2]), int(sys.argv[3]) if len(sys.argv) > 3 else 2)
