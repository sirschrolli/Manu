"""
Die Bilder auf den Steckbriefen und im Kerkerbuch (seit 2.0): Brustbilder der neun Bandenhauptleute und der gewöhnlichen Räuber, aus denselben Modellen wie im Spiel,
gezeichnet wie mit Feder und Tinte auf vergilbtem Papier – Umrisse, Schraffuren in den Schatten, ein Hauch Rötel.

``python3 -m tools.steckbrief_bild`` schreibt assets/kingdomsatwar/textures/gui/wanted/{captain_0…8,bandit_0…2,archer_0…2}.png (je 128 × 128).
"""
from __future__ import annotations

import sys
from pathlib import Path

import numpy as np
from PIL import Image
from scipy import ndimage

from tools.entitygen.rulers import lords, truppen, truppen_farben as F, truppen_moves, truppen_raeuber as R
from tools.entitygen.stage import Mesh, Stage

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/kingdomsatwar/textures"
SIZE = 128
OVER = 4                                                        # so viel größer wird gerechnet
PAPER, INK, RED = np.array([222, 201, 158.0]), np.array([46, 32, 20.0]), np.array([150, 72, 44.0])


def _pair(name: str):
    return [Image.open(ROOT / f"entity/troop/{name}_{p}.png").convert("RGBA") for p in "ab"]


def _colors(palette: str) -> dict:
    c = R.PALETTES[palette]
    hue = lambda n: lords.DYES.get(n) or F.CLOTHS[n]  # noqa: E731
    return dict(field=hue(c["field"]), charge=hue(c["charge"]), border=hue(c["border"]), trim=lords.TRIMS[c["trim"]], steel=lords.STEELS[c["steel"]], leather=lords.LEATHERS[c["leather"]],
                hide=lords.LEATHERS[c["hide"]], fur=lords.FURS[c["fur"]], cloth=F.CLOTHS[c["cloth"]], gem=lords.GEMS[c["gem"]])


class Maler:
    def __init__(self):
        from tools.entitygen.rulers.truppen_export import PEOPLE
        self.models = truppen.build(), truppen.build_folk(), R.build()
        for m, _ in self.models:
            m.pack()
            m.resolve_coplanar()
        self.mesh = [Mesh(m) for m, _ in self.models]
        self.coded = {n: _pair(n) for n in ("gear", "folk", "rogue")}
        self.people = PEOPLE
        self.arms = np.full((40, 20), F.KEYS.index("field"))
        self.pose = {kind: {k: v for k, v in next(c for c in truppen_moves.SETS[kind]() if c.name == "steht").poses()[0].items() if k != "_world"} for kind in ("raub", "bow")}

    def bust(self, wear, folk, hair, people: int, palette: str, kind: str = "raub") -> np.ndarray:
        """Kopf und Schultern, groß gerechnet, auf durchsichtigem Grund."""
        wear = [w for w in wear if not w.startswith("wp_")]
        gear_k, folk_k, rogue_k = (k for _, k in self.models)
        skin, hue, eye = self.people[people]
        who = dict(skin=lords.SKINS[skin], hair=lords.HAIRS[hue], eye=lords.EYES[eye])
        top = any(w in truppen.COVERS_TOP or w in R.COVERS_TOP for w in wear)
        none = any(w in truppen.COVERS_HAIR or w in R.COVERS_HAIR for w in wear)
        base = ["n_neck"] + [w for w in wear if w in folk_k.pieces] + [f for f in folk if not (f.startswith("beard_") and any(w in truppen.COVERS_FACE or w in R.COVERS_FACE for w in wear))]
        if not none:
            base.append(f"hair_{hair}")
        hide = [F.hidden(gear_k, wear), F.hidden(folk_k, base) + ([f"hair_{hair}_top"] if top and hair != "bald" else []), F.hidden(rogue_k, wear)]
        tex = [F.compose(self.coded["gear"], _colors(palette), self.arms), F.compose(self.coded["folk"], who, self.arms), F.compose(self.coded["rogue"], _colors(palette), self.arms)]
        st = Stage(SIZE * OVER, SIZE * OVER, ss=1)
        st.camera(yaw=22, pitch=3, dist=2.45, target=(0.4, -4.3, 0.0), fov=32)
        for mesh, t, h in zip(self.mesh, tex, hide):
            st.draw(mesh, t, None, pose=self.pose[kind], hidden=h)
        return np.dstack([np.clip(st.rgb, 0, 255).astype(float), np.where(st.z > 0, 255.0, 0.0), st.z.astype(float)])


def zeichnung(a: np.ndarray, seed: int) -> Image.Image:
    """Macht aus dem gerechneten Bild eine lavierte Federzeichnung: braune Tusche in wenigen Tönen, Umrisse, in den Schatten ein paar Striche."""
    n = SIZE
    small = a[..., :4].reshape(n, OVER, n, OVER, 4)
    cover = small[..., 3].mean((1, 3)) / 255.0
    rgb = (small[..., :3] * small[..., 3:]).sum((1, 3)) / np.maximum(small[..., 3:].sum((1, 3)), 1e-6)
    inside = cover > 0.5
    lum = rgb @ np.array([0.34, 0.52, 0.14]) / 255.0
    lo, hi = np.percentile(lum[inside], (2, 98))
    lum = np.where(inside, np.clip((lum - lo) / max(1e-3, hi - lo), 0, 1) ** 0.74, 1.0)
    # Umrisse: wo es in die Tiefe springt (nicht jede Falte im Stoff)
    z = a[..., 4]
    deep = np.where(z > 0, 1.0 / np.maximum(z, 1e-6), 1e3)
    jump = np.maximum.reduce([np.abs(deep - np.roll(deep, d, ax)) for d in (1, -1) for ax in (0, 1)]) > 0.045
    lines = np.clip(jump.reshape(n, OVER, n, OVER).mean((1, 3)) * 2.6, 0, 1) * (ndimage.binary_dilation(inside))
    rng = np.random.default_rng(seed)
    wobble = ndimage.gaussian_filter(rng.normal(size=(n, n)), 3.5) * 9.0
    yy, xx = np.mgrid[0:n, 0:n]
    tone = np.round(lum * 6) / 6 * 0.72 + lum * 0.28
    grain = ndimage.gaussian_filter(rng.normal(size=(n, n)), 0.8)
    paper = PAPER * (1.0 + 0.035 * grain[..., None] + 0.10 * ndimage.gaussian_filter(rng.normal(size=(n, n)), 9.0)[..., None])
    wash = (1.0 - tone) * 0.90 * inside
    hatch = inside & (lum < 0.42) & (np.floor(xx + yy + wobble) % 5 == 0)
    ink = np.clip(wash + 0.16 * hatch, 0, 0.94)
    ink = np.maximum(ink, 0.90 * lines)
    # Rötel auf Haut, Haar und Tuch, wo es rötlich ist
    warm = np.clip((rgb[..., 0] - rgb[..., 1:3].mean(-1)) / 105.0, 0, 1) * inside
    base = paper * (1 - 0.40 * warm[..., None]) + RED * 0.40 * warm[..., None]
    # hinter dem Kopf ein paar schnelle Striche
    near = ndimage.distance_transform_edt(~inside)
    back = ~inside & (np.floor(xx * 0.5 + yy + wobble * 1.4) % 7 == 0) & (near > 2) & (near < 10 + 6 * rng.random((n, n))) & (yy < n * 0.86)
    ink = np.where(back, 0.30, ink)
    out = base * (1 - ink[..., None]) + INK * ink[..., None]
    return Image.fromarray(np.clip(out, 0, 255).astype(np.uint8), "RGB")


def main(aus: str | None = None) -> None:
    maler = Maler()
    target = ROOT / "gui/wanted"
    target.mkdir(parents=True, exist_ok=True)
    bilder = {}
    for i, c in enumerate(R.CAPTAINS):
        folk = [f"face_{c['face']}", f"beard_{c['beard']}", *c["scars"].split()]
        bilder[f"captain_{i}"] = zeichnung(maler.bust(c["wear"].split(), folk, c["hair"], c["people"], c["palette"]), i)
    kerle = (("m1", "short", "full", 0), ("m3", "long", "stache", 3), ("m2", "tail", "goat", 2))
    for i, (face, hair, beard, people) in enumerate(kerle):
        wear = ("t_rags v_vest a_torn n_arms h_rag p_mantle", "t_jerkin a_shirt h_rag f_ring", "t_rags a_torn n_arms h_hood e_teeth")[i].split()
        bilder[f"bandit_{i}"] = zeichnung(maler.bust(wear, [f"face_{face}", f"beard_{beard}"], hair, people, f"bandit{i}"), 20 + i)
        wear = ("t_jerkin a_shirt h_hood k_quiver", "t_jerkin a_torn n_arms h_hood f_scarf k_quiver", "t_rags v_vest a_torn n_arms h_hood k_quiver")[i].split()
        bilder[f"archer_{i}"] = zeichnung(maler.bust(wear, [f"face_{face}", f"beard_{beard}"], hair, people, f"bandit{i}", "bow"), 30 + i)
    for name, bild in bilder.items():
        bild.save(target / f"{name}.png", optimize=True)
    if aus:
        t = Image.new("RGB", (5 * 260, 3 * 260), (90, 66, 44))
        for i, bild in enumerate(bilder.values()):
            t.paste(bild.resize((256, 256), Image.NEAREST), (i % 5 * 260 + 2, i // 5 * 260 + 2))
        t.save(aus, quality=92)
    print(len(bilder), "Bilder")


if __name__ == "__main__":
    main(*sys.argv[1:2])
