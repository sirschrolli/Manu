"""Verhört den Gesang der Liedfassungen: Was versteht man, wann beginnt welche Zeile? hoeren.py ORDNER_MIT_ARTEFAKTEN AUSGABE.json"""
import difflib, json, re, sys
from pathlib import Path
import librosa, numpy as np
from faster_whisper import WhisperModel

ein, aus = Path(sys.argv[1]), Path(sys.argv[2])
ohr = WhisperModel("large-v3-turbo", device="cpu", compute_type="int8", cpu_threads=4)
ergebnis = {}


def wort(s):
    return re.sub(r"[^\wäöüß]", "", s.lower())


for v in sorted(ein.glob("**/*_vocals.flac")):
    kennung = v.name.split("_")[0]
    anfrage = next(ein.glob(f"**/anfrage_{kennung}.json"), None)
    a = json.loads(anfrage.read_text(encoding="utf-8")) if anfrage else {}
    x, _ = librosa.load(v, sr=16000)
    stuecke, _ = ohr.transcribe(x, language="en" if kennung.startswith("en") else "de", word_timestamps=True, beam_size=5, vad_filter=False,
                                condition_on_previous_text=False)
    worte = [(w.word.strip(), round(w.start, 2), round(w.end, 2), round(w.probability, 2)) for s in stuecke for w in (s.words or [])]
    # die Zeilen des Textes im Gehörten wiederfinden
    zeilen, teil = [], ""
    for z in a.get("lyrics", "").split("\n"):
        z = z.strip()
        if z.startswith("["):
            teil = z.strip("[]").split(":")[0]
        elif z:
            zeilen.append((teil, z))
    soll = [(i, wort(w)) for i, (_, z) in enumerate(zeilen) for w in z.split()]
    ist = [wort(w[0]) for w in worte]
    m = difflib.SequenceMatcher(None, [w for _, w in soll], ist, autojunk=False)
    treffer = {}
    for b in m.get_matching_blocks():
        for k in range(b.size):
            treffer.setdefault(soll[b.a + k][0], []).append(b.b + k)
    liste = []
    for i, (teil, z) in enumerate(zeilen):
        t = treffer.get(i, [])
        liste.append(dict(teil=teil, zeile=z, verstanden=round(len(t) / len(z.split()), 2), von=worte[min(t)][1] if t else None, bis=worte[max(t)][2] if t else None,
                          dauer_worte=[[worte[k][0], worte[k][1], worte[k][2]] for k in t]))
    quote = sum(len(t) for t in treffer.values()) / max(1, len(soll))
    ergebnis[kennung] = dict(verstanden=round(quote, 3), zeilen=liste, gehoert=" ".join(w[0] for w in worte))
    print(f"===== {kennung}: {quote:.0%} verstanden", flush=True)
    for z in liste:
        print(f"  {z['teil'][:16]:16s} {z['von']}–{z['bis']} {z['verstanden']:.0%} {z['zeile']}")
    print("  gehört:", ergebnis[kennung]["gehoert"][:900], flush=True)
aus.write_text(json.dumps(ergebnis, ensure_ascii=False, indent=1), encoding="utf-8")
