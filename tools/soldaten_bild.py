"""
Die Köpfe der eigenen Soldaten im Heerfenster (seit 2.0): je Art ein Soldat und eine Soldatin, aus denselben Modellen wie im Spiel, vor blauem Tuch.

``python3 -m tools.soldaten_bild`` schreibt assets/kingdomsatwar/textures/gui/soldier/<art>_<m|f>.png (je 72 × 72).
"""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np
from PIL import Image

from tools.entitygen.rulers import lords, truppen, truppen_eigen as E, truppen_farben as F, truppen_moves
from tools.entitygen.stage import Mesh, Stage

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar/textures"
SIZE, OVER = 72, 4


def _pair(name: str):
    return [Image.open(ROOT / f"entity/troop/{name}_{p}.png").convert("RGBA") for p in "ab"]


def main(aus: str | None = None) -> None:
    from tools.entitygen.rulers.truppen_export import PEOPLE
    gear, folk, own = truppen.build(), truppen.build_folk(), E.build()
    for m, _ in (gear, folk, own):
        m.pack()
        m.resolve_coplanar()
    mesh = [Mesh(m) for m, _ in (gear, folk, own)]
    blue = dict(field=lords.DYES["blue"], charge=lords.DYES["yellow"], border=lords.DYES["yellow"], trim=lords.TRIMS["gold"], steel=lords.STEELS["bright"], leather=lords.LEATHERS["brown"],
                hide=lords.LEATHERS["brown"], fur=lords.FURS["white"], cloth=F.CLOTHS["grey"], gem=lords.GEMS["sapphire"])
    arms = np.full((40, 20), F.KEYS.index("field"))
    tex_gear, tex_own = F.compose(_pair("gear"), blue, arms), F.compose(_pair("own"), dict(blue, cloth=lords.DYES["purple"]), arms)
    target = ROOT / "gui/soldier"
    target.mkdir(parents=True, exist_ok=True)
    yy, xx = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1.0)
    cloth = np.array([44, 66, 128.0]) * (1.10 - 0.55 * np.hypot(xx - 0.4, yy - 0.3))[..., None] * (1 + 0.05 * np.sin(xx * 22 + np.sin(yy * 5)))[..., None]
    bilder = {}
    for i, (role, d) in enumerate(E.ROLES.items()):
        for female in (False, True):
            n = i * 2 + female
            wear = [w for w in E.dress(role, 0) if not w.startswith("wp_")]
            helm = next((w for w in wear if w.startswith("h_")), "")
            hair = ("tail", "long", "curls")[n % 3] if female else ("short", "short", "curls", "tail")[n % 4]
            base = ["n_neck"] + [w for w in wear if w in folk[1].pieces]
            if helm not in truppen.CLOSED:
                base.append("face_" + (("f1", "f2")[i % 2] if female else ("m1", "m2", "m3", "m8", "m6")[i % 5]))
                if helm not in truppen.COVERS_HAIR:
                    base.append("hair_" + hair)
                if not female and helm not in truppen.COVERS_FACE and i % 2 == 0:
                    base.append("beard_" + ("full", "stache", "goat")[i % 3])
            hide = [F.hidden(gear[1], wear), F.hidden(folk[1], base) + ([f"hair_{hair}_top"] if helm in truppen.COVERS_TOP else []), F.hidden(own[1], wear)]
            skin, hue, eye = PEOPLE[(n * 5 + 1) % len(PEOPLE)]
            tex = [tex_gear, F.compose(_pair("folk"), dict(skin=lords.SKINS[skin], hair=lords.HAIRS[hue], eye=lords.EYES[eye]), arms), tex_own]
            pose = {k: v for k, v in next(c for c in truppen_moves.SETS[d["moves"]]() if c.name == "steht").poses()[0].items() if k != "_world"}
            low = 9.0 if d["moves"] in truppen_moves.MOUNTED else 0.0
            st = Stage(SIZE * OVER, SIZE * OVER, ss=1)
            st.camera(yaw=24, pitch=3, dist=2.05, target=(0.3, -4.4 + low, 0.0), fov=32)
            for me, t, h in zip(mesh, tex, hide):
                st.draw(me, t, None, pose=pose, hidden=h)
            rgb = np.clip(st.rgb, 0, 255).reshape(SIZE, OVER, SIZE, OVER, 3)
            there = (st.z > 0).reshape(SIZE, OVER, SIZE, OVER, 1).astype(float)
            cover = there.mean((1, 3))
            front = (rgb * there).sum((1, 3)) / np.maximum(there.sum((1, 3)), 1e-6)
            out = np.clip(front * 1.12, 0, 255) * cover + cloth * (1 - cover)
            bilder[f"{role}_{'f' if female else 'm'}"] = Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGB")
    for name, bild in bilder.items():
        bild.save(target / f"{name}.png", optimize=True)
    if aus:
        t = Image.new("RGB", (11 * 150, 2 * 150), (90, 66, 44))
        for i, bild in enumerate(bilder.values()):
            t.paste(bild.resize((144, 144), Image.NEAREST), (i // 2 * 150 + 3, i % 2 * 150 + 3))
        t.save(aus, quality=92)
    print(len(bilder), "Bilder")


if __name__ == "__main__":
    main(*sys.argv[1:2])
