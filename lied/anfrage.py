#!/usr/bin/env python3
"""Schreibt die Anfrage für acestep.cpp aus auftrag.json: anfrage.py ID ZIEL.json"""
import json
import pathlib
import sys

hier = pathlib.Path(__file__).resolve().parent
auftrag = json.loads((hier / "auftrag.json").read_text(encoding="utf-8"))
job = next(j for j in auftrag["jobs"] if j["id"] == sys.argv[1])
sft = "sft" in job["dit"]
anfrage = {
    "caption": auftrag["stimmen"][job["stimme"]] + (" Sung in German." if job["sprache"] == "de" else " Sung in English."),
    "lyrics": (hier / f"text_{job['sprache']}.txt").read_text(encoding="utf-8").strip(),
    "bpm": job.get("bpm", auftrag["bpm"]),
    "duration": job.get("duration", auftrag["duration"]),
    "keyscale": job.get("keyscale", auftrag["keyscale"]),
    "timesignature": auftrag["timesignature"],
    "vocal_language": job["sprache"],
    "seed": job["seed"],
    "lm_temperature": 0.85,
    "lm_cfg_scale": 2.0,
    "lm_top_p": 0.9,
    "use_cot_caption": False,
    "inference_steps": 50 if sft else 8,
    "guidance_scale": 0.0,
    "shift": 0.0,
    "output_format": "wav16",
}
pathlib.Path(sys.argv[2]).write_text(json.dumps(anfrage, ensure_ascii=False, indent=1), encoding="utf-8")
print(json.dumps(anfrage, ensure_ascii=False)[:600])
