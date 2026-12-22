"""Spricht Sätze mit dem ZONOS3-Server (C++/ggml, CPU), der auch Vortrag und Stimmung steuern kann.
zonos_server.py AUFTRAG.json VARIANTE AUSGABE – der Server steht in $ZONOS_BIN, die Netze in $ZONOS_GGUF, die Stimmen in $ZONOS_STIMMEN."""
import json, os, subprocess, sys, time, urllib.request, zlib
from pathlib import Path

auftrag = json.load(open(sys.argv[1], encoding="utf-8")); name = sys.argv[2]; aus = Path(sys.argv[3]); aus.mkdir(parents=True, exist_ok=True)
v = next(a for a in auftrag["varianten"] if a["id"] == name)
PORT = 1919
G = Path(os.environ["ZONOS_GGUF"])
backbone = next(p for p in (G / "backbone-f16.gguf", G / "backbone-ptq.gguf") if p.exists())
cmd = [os.environ["ZONOS_BIN"], str(backbone), "--tts-default-voices-dir", os.environ["ZONOS_STIMMEN"], "--port", str(PORT)]
print(" ".join(cmd), flush=True)
log = open(aus.parent / f"server_{name}.log", "w")
srv = subprocess.Popen(cmd, stdout=log, stderr=subprocess.STDOUT)


def ruf(pfad, daten=None):
    r = urllib.request.Request(f"http://127.0.0.1:{PORT}{pfad}", None if daten is None else json.dumps(daten).encode(), {"Content-Type": "application/json"})
    with urllib.request.urlopen(r, timeout=900) as a:
        return a.read(), dict(a.headers)


for _ in range(180):
    try:
        k = json.loads(ruf("/v2/capabilities")[0]); break
    except Exception as e:  # noqa: BLE001
        if srv.poll() is not None:
            print(open(aus.parent / f"server_{name}.log").read()[-3000:]); sys.exit(f"Server beendet mit {srv.returncode}")
        time.sleep(2)
print({a: k.get(a) for a in ("decoders", "speaker_modes", "steer_release", "start_token", "pause_tokens")}, flush=True)
stimmen = json.loads(ruf("/v2/speakers")[0])["speakers"]
wer = {s.get("name", s["id"]): s["id"] for s in stimmen}
print(list(wer)[:40], flush=True)


def stimme(n):
    return next(i for a, i in wer.items() if n.lower() in a.lower())


grund = {"stream": False, "format": "wav", "speaker_mode": "reference", "temperature": 0.75, "top_p": 0.69, "topk": 80}
for t in range(v.get("takes", auftrag["takes"])):
    for s in auftrag["saetze"]:
        sprache = s.get("sprache", "de")
        d = {**grund, **auftrag.get("alle", {}), **v.get("werte", {}), "text": s["text"], "language": {"de": "de", "en": "en_gb"}[sprache],
             "speaker_embedding_id": stimme(v.get("stimme", {}).get(sprache) or auftrag["stimme"][sprache]),
             "seed": zlib.crc32(f"{name}{s['id']}".encode()) % 1000000 + 7919 * t}
        regler = {**v.get("regler", {})}
        for a, b in (s.get("regler", {}) if v.get("regie") else {}).items():
            regler[a] = regler.get(a, 0) + b * float(v["regie"])
        if regler:
            d["controls"] = regler
        try:
            start = time.time(); wav, kopf = ruf("/v2/generate", d)
        except urllib.error.HTTPError as e:
            print("FEHLER", name, s["id"], e.code, e.read()[:400], flush=True); continue
        (aus / f"{name}__{s['id']}_{t}.wav").write_bytes(wav)
        print(name, s["id"], t, len(wav) // 88200, "s in", round(time.time() - start, 1), "s", kopf.get("X-Decoder"), flush=True)
srv.terminate()
