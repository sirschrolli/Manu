"""
Kleine Bilder der Bürger für die Fenster der Siedlung (seit 2.0): Kopf und Schultern, je Beruf ein Mann und eine Frau, aus demselben Kleiderschrank wie die Leute im Spiel.
→ ``textures/gui/portrait/<beruf>_<m|f>.png`` (64×64, weich verkleinert).
"""
from __future__ import annotations

import json
import random
from pathlib import Path

import numpy as np
from PIL import Image

from ..stage import Mesh, Stage
from . import lords, truppen, truppen_alltag, truppen_farben as F, truppen_volk as V
from .truppen_export import PEOPLE

BERUFE = ("builder", "farmer", "lumberjack", "miner", "smith", "innkeeper", "merchant", "cartographer", "glassblower", "dragon_keeper",
          "steward_merchant", "steward_knight", "steward_elder", "steward_builder",
          # wer vor Gericht als Zeuge auftritt (seit Vorschau 24)
          "peasant", "baker", "butcher", "shepherd", "scribe", "mason", "herbalist", "fisher", "peddler", "mercenary", "child", "wanderer")
SIZE = 64


def farben(c: dict) -> dict:
    ton = lambda n: lords.DYES.get(n) or F.CLOTHS[n]
    return dict(field=ton(c["field"]), charge=ton(c["charge"]), border=ton(c["border"]), trim=lords.TRIMS[c["trim"]], steel=lords.STEELS[c["steel"]], leather=lords.LEATHERS[c["leather"]],
                hide=lords.LEATHERS[c["hide"]], fur=lords.FURS[c["fur"]], cloth=F.CLOTHS[c["cloth"]], gem=lords.GEMS[c["gem"]])


def run(resources: Path, only=()) -> None:
    textures = resources / "assets/kingdomsatwar/textures"
    target = textures / "gui/portrait"
    target.mkdir(parents=True, exist_ok=True)
    models = truppen.build(), truppen.build_folk(), V.build()
    for m, _ in models:
        m.pack()
        m.resolve_coplanar()
    pair = lambda n: [Image.open(textures / f"entity/troop/{n}_{p}.png").convert("RGBA") for p in "ab"]
    coded = pair("gear"), pair("folk"), pair("civil")
    gear, folk, civil = models
    meshes = [Mesh(m) for m, _ in models]
    data = json.loads((resources / "assets/kingdomsatwar/troop/troops.json").read_text())
    top, full = set(data["coversTop"]) | set(V.COVERS_TOP), set(data["coversHair"]) | set(V.COVERS_HAIR)
    arms = np.full((40, 20), F.KEYS.index("field"))
    pose = {k: v for k, v in next(c for c in truppen_alltag.everyday() if c.name == "steht").poses()[0].items() if k != "_world"}
    for role in only or BERUFE:
        for sex in "mf":
            rng = random.Random(f"{role}{sex}bild")
            outfit = V._outfit(V.ROLES[role][sex])
            wear = list(outfit["wear"])
            for row in outfit["pick"]:
                wear += [p for p in max(row, key=len).split("+") if p and p not in wear]       # der schönste Hut gehört aufs Bild
            face = rng.choice(V.FACES[sex])
            hair = rng.choice(["long", "tail", "curls"] if sex == "f" else ["short", "short", "curls", "tail"])
            beard = "" if sex == "f" else rng.choice(["full", "goat", "stache", "", "full"])
            if role in V.YOUNG:
                face, beard, hair = V.FACES["f"][0], "", "long" if sex == "f" else "curls"
            skin, tint, eye = PEOPLE[rng.randrange(len(PEOPLE))]
            tint = "grey" if role in V.OLD else tint
            closed, covered = any(w in full for w in wear), any(w in top for w in wear)
            base = ["n_neck", "face_" + face] + [w for w in wear if w in folk[1].pieces] + (["beard_" + beard] if beard else []) + ([] if closed else ["hair_" + hair])
            hidden = F.hidden(folk[1], base) + ([f"hair_{hair}_top"] if covered and not closed else [])
            tones = farben(V.PALETTES[V.ROLES[role]["palettes"][0]])
            skins = dict(skin=lords.SKINS[skin], hair=lords.HAIRS[tint], eye=lords.EYES[eye])
            stage = Stage(SIZE, SIZE, ss=4, sky=((92, 84, 62), (158, 140, 100)))
            stage.camera(yaw=24 if sex == "m" else -24, pitch=4, dist=2.75, target=(0.0, -4.2, -0.5), fov=26)
            for mesh, pics, tint_, hid in ((meshes[0], coded[0], tones, F.hidden(gear[1], wear)), (meshes[1], coded[1], skins, hidden), (meshes[2], coded[2], tones, F.hidden(civil[1], wear))):
                stage.draw(mesh, F.compose(pics, tint_, arms), None, pose=pose, hidden=hid)
            path = target / f"{role}_{sex}.png"
            stage.image().convert("RGB").save(path, optimize=True)
            path.with_name(path.name + ".mcmeta").write_text('{\n  "texture": {\n    "blur": true,\n    "clamp": true\n  }\n}\n')
    print(f"Bilder: {2 * len(BERUFE)}")


if __name__ == "__main__":
    run(Path(__file__).resolve().parents[3] / "src/main/resources")
