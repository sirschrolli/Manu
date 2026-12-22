"""Spricht die Testsätze mit einem Sprachprogramm: sprechen.py VARIANTE VORLAGEN_ORDNER AUSGABE_ORDNER"""
import json, sys, time, zlib
from pathlib import Path
import numpy as np, soundfile as sf

name, vor, aus = sys.argv[1], Path(sys.argv[2]), Path(sys.argv[3]); aus.mkdir(parents=True, exist_ok=True)
auftrag = json.load(open(Path(__file__).with_name("auftrag.json"), encoding="utf-8"))
v = next(a for a in auftrag["varianten"] if a["id"] == name)
saetze, takes = auftrag["saetze"], v.get("takes", auftrag["takes"])
ref = v.get("vorlage"); refwav = str(vor / f"{ref}.wav") if ref else None
reftext = (vor / f"{ref}.txt").read_text(encoding="utf-8") if ref else None
motor = v["motor"]
import torch
torch.set_num_threads(4)

if motor == "zonos":
    from transformers import AutoModel
    m = AutoModel.from_pretrained("Zyphra/ZONOS3-Mini-hf", trust_remote_code=True, dtype=torch.float32)
    quelle = {"voice": v["stimme"]} if "stimme" in v else {}
    if ref:
        x, sr = sf.read(refwav, dtype="float32", always_2d=True)
        quelle = {"speaker_embedding": m.embed_speaker(x.T, sr)}
    extra = {k: v[k] for k in ("speaker_cfg_scale", "temperature", "top_p", "condition_values") if k in v}

    def sprich(text, stil, saat):
        o = m.generate(text, language="de", seed=saat, **quelle, **extra)
        return np.asarray(o.waveform).reshape(-1), o.sampling_rate
elif motor == "chatterbox":
    from chatterbox.mtl_tts import ChatterboxMultilingualTTS
    m = ChatterboxMultilingualTTS.from_pretrained(device="cpu", t3_model="v3")

    def sprich(text, stil, saat):
        torch.manual_seed(saat)
        w = m.generate(text, language_id="de", audio_prompt_path=refwav, exaggeration=v.get("ausdruck", 0.6), cfg_weight=v.get("cfg", 0.35),
                       temperature=v.get("temperatur", 0.8))
        return w.squeeze().numpy(), m.sr
elif motor == "qwen":
    from qwen_tts import Qwen3TTSModel
    m = Qwen3TTSModel.from_pretrained("Qwen/Qwen3-TTS-12Hz-1.7B-Base", device_map="cpu", dtype=torch.float32)
    vorlage = m.create_voice_clone_prompt(ref_audio=refwav, ref_text=reftext, x_vector_only_mode=False)

    def sprich(text, stil, saat):
        torch.manual_seed(saat)
        w, sr = m.generate_voice_clone(text=text, language="German", voice_clone_prompt=vorlage)
        return w[0], sr
elif motor == "vox":
    from voxcpm import VoxCPM
    m = VoxCPM.from_pretrained("openbmb/VoxCPM2", load_denoiser=False, optimize=False, device="cpu")

    def sprich(text, stil, saat):
        torch.manual_seed(saat)
        if v.get("art") == "fortsetzen":        # klingt der Vorlage am ähnlichsten: Das Modell spricht nach ihr weiter
            w = m.generate(text=text, prompt_wav_path=refwav, prompt_text=reftext, reference_wav_path=refwav, cfg_value=v.get("cfg", 2.0),
                           inference_timesteps=v.get("schritte", 14))
        else:
            w = m.generate(text=(f"({stil})" if v.get("stil") else "") + text, reference_wav_path=refwav, cfg_value=v.get("cfg", 2.0),
                           inference_timesteps=v.get("schritte", 14))
        return np.asarray(w).reshape(-1), m.tts_model.sample_rate

for k in range(takes):
    for s in saetze:
        t = time.time()
        try:
            w, sr = sprich(s["text"], s.get("stil", ""), zlib.crc32(f"{name}{s['id']}".encode()) % 100000 + 7919 * k)
        except Exception as e:  # noqa: BLE001
            print("FEHLER", name, s["id"], k, repr(e)[:400], flush=True); continue
        sf.write(aus / f"{name}__{s['id']}_{k}.wav", np.asarray(w, np.float32), sr)
        print(name, s["id"], k, round(len(w) / sr, 1), "s in", round(time.time() - t), "s", flush=True)
