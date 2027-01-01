"""schau.py AUS.jpg [form=1|2|3] [nah=0] [pose=steht] [neu=1] – baut den Entwurf, bemalt ihn und zeigt ihn von mehreren Seiten."""
import importlib.util
import pickle
import sys
import time
from pathlib import Path

sys.path.insert(0, '/home/claude/manu')
sys.dont_write_bytecode = True
import numpy as np
from PIL import Image
import tools.entitygen.rulers.rig as rig
from tools.entitygen.paint import paint_model
import tools.entitygen.stage as _stage
_stage._SRC = Path('/tmp/vs/schrolli/render.c')
from tools.entitygen.stage import Mesh, Stage, bake, euler, occlusion

opt0 = '/tmp/vs/schrolli/' + next((a.split('=')[1] for a in sys.argv if a.startswith('modul=')), 'schrolli5') + '.py'
spec = importlib.util.spec_from_file_location("tools.entitygen.rulers.schrolli", opt0)
S = importlib.util.module_from_spec(spec)
sys.modules["tools.entitygen.rulers.schrolli"] = S
spec.loader.exec_module(S)

aus = sys.argv[1]
opt = dict(a.split('=', 1) for a in sys.argv[2:])
form = int(opt.get('form', 1))
t0 = time.time()
m = S.build()
m.pack()
m.resolve_coplanar()
used = max(c.uv[1] + c.uv_size[1] for c in m.all_cubes())
print(f"{len(m.all_cubes())} Quader, {len(m.bones)} Knochen, Textur bis Zeile {used} von {m.tex_h}", round(time.time() - t0, 1), "s")
GONE = {1: S.WHEELS + ('flames', 'sword', 'fist_l'), 2: ('wheel3', 'flames', 'spear', 'fist_l'), 3: ('sword', 'fist_l')}
VAR = {1: 'schrolli', 2: 'schrolli_true', 3: 'schrolli_almighty'}[form]
pfad = Path(f'/tmp/vs/schrolli/tex_{form}.png')
if opt.get('neu', '1') == '1' or not pfad.exists():
    img, glow = paint_model(m, S.materials(VAR), S.PALETTES[VAR], seed=100, params=S.params(m, VAR))
    print("bemalt", round(time.time() - t0, 1), "s")
    G = {"weapon_r": (2, 2), "weapon_l": (4, 4), "halo": (8, 8), "wheel1": (16, 16), "wheel2": (16, 16), "wheel3": (16, 16), "flames": (32, 32), "nose": (64, 1), "lashes": (64, 1), "brow_r": (64, 1), "brow_l": (64, 1)}
    ao = occlusion(m, None, groups=G, reach=4.0, rays=int(opt.get('rays', 24)), hidden=())
    for c in m.all_cubes():                                                    # Haut, Haar und Federn bleiben hell
        k = {"face": 0.40, "skin": 0.6, "hair": 0.62, "feather": 0.72, "covert": 0.72, "covert2": 0.72}.get(c.material, 1.0)
        (u, v), (w, h) = c.uv, c.uv_size
        ao[v * m.tex_res:(v + h) * m.tex_res, u * m.tex_res:(u + w) * m.tex_res] *= k
    img = bake(img, ao, 0.66)
    img.save(pfad)
    glow.save(f'/tmp/vs/schrolli/glow_{form}.png')
    print("Schatten", round(time.time() - t0, 1), "s")
img = Image.open(pfad).convert('RGBA')
glow = Image.open(f'/tmp/vs/schrolli/glow_{form}.png').convert('RGBA')
mesh = Mesh(m)

R = rig.Rig
RUHE = R(hip=(0, 0, 0), hipr=(0, 8, 2), belly=(-1, 2, -2), chest=(-3, 4, -1), look=(3, 2, 0),
         rh=(-10.2, 1.6, -5.0), rup=(-0.05, -1.0, -0.03), redge=(0, 0, -1), relb=(-0.9, 0.6, 0.4),
         lh=(10.4, 2.6, -7.0), lup=(0, -1, 0), ledge=(0.3, 0, -1), lelb=(0.8, 0.8, 0.2), fr=(-1.8, 4.4, 8, 46, 3.4), fl=(1.8, 0.4, 6, 40, 2.2))
HIEB = R(hip=(0, 2.6, -2.0), hipr=(8, -22, 0), belly=(4, -8, 0), chest=(8, -14, 0), look=(4, 0, 0),
         rh=(-3.0, 1.0, -13.0), rup=(0.25, -0.25, -0.94), redge=(0.3, 0.9, -0.2), relb=(-0.9, 0.3, 0.2),
         lh=(10.5, -1.0, 2.0), lup=(0, -1, 0), ledge=(0, 0, -1), lelb=(0.8, 0.5, 0.6), fr=(-2.6, 9.5, 18, 34, 0), fl=(2.6, -7.0, 6, 0, 0))
OFFEN = {1: ((4, -13, -66), 0.04), 2: ((0, -24, -16), 0.06), 3: ((-4, -26, 30), 0.16)}
WEIT = {1: ((6, -8, -44), 0.0), 2: ((0, -10, -10), 0.0), 3: ((-6, -12, 22), 0.0)}


def pose(r, wings):
    with S.figure():
        p = {k: v for k, v in rig.solve(r).items() if k != '_world'}
    for k, (rot, fold) in wings.items():
        for s, sx in (('l', 1), ('r', -1)):
            p[f'w{k}_{s}'] = (euler(rot[0], rot[1] * sx, rot[2] * sx), None)
            for n, a in S.wing_pose(k, sx, fold).items():
                p[n] = (euler(*a), None)
    # Saum und Schleppe fallen; die Weltkugel schwebt über der offenen Hand
    p['orb'] = (None, (0.0, -8.2, 0.0))
    return p


P = {'steht': pose(RUHE, OFFEN), 'hieb': pose(HIEB, WEIT)}[opt.get('pose', 'steht')]
blicke = {'voll': [(24, 4, 8.6, (0, -3, 0)), (155, 6, 8.6, (0, -3, 2)), (70, 4, 8.6, (0, -3, 0)), (0, 2, 8.6, (0, -3, 0))],
          'nah': [(14, 2, 2.2, (0, -13, 0)), (-28, 4, 2.8, (0, -3, 0)), (160, 6, 4.2, (0, -5, 2)), (26, 6, 2.9, (0, 12, 0))]}[opt.get('art', 'voll')]
W, H = int(opt.get('w', 820)), int(opt.get('h', 860))
bild = Image.new('RGB', (W * 2, H * 2))
for i, (yaw, pitch, dist, target) in enumerate(blicke):
    st = Stage(W, H, ss=2, sky=((38, 50, 92), (150, 150, 176)))
    st.camera(yaw=yaw, pitch=pitch, dist=dist, target=target)
    pts, _, _, _ = Stage.place(mesh, P, hidden=GONE[form])
    st.floor(14.0, pts)
    st.draw(mesh, img, glow, pose=P, hidden=GONE[form])
    bild.paste(st.image().resize((W, H), Image.LANCZOS), ((i % 2) * W, (i // 2) * H))
bild.save(aus, quality=90)
print("fertig", round(time.time() - t0, 1), "s", bild.size)
