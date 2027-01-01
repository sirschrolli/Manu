"""maenner.py AUS.jpg KOPF[,KOPF…] [ganz=0] – zeigt die Männerköpfe a–d."""
import importlib.util, sys, time
from pathlib import Path
sys.path.insert(0, '/home/claude/manu'); sys.dont_write_bytecode = True
import numpy as np
from PIL import Image
import tools.entitygen.rulers.rig as rig
from tools.entitygen.paint import paint_model
import tools.entitygen.stage as _stage
_stage._SRC = Path('/tmp/vs/schrolli/render.c')
from tools.entitygen.stage import Mesh, Stage, bake, euler, occlusion
aus, koepfe = sys.argv[1], sys.argv[2].split(',')
opt = dict(a.split('=', 1) for a in sys.argv[3:])
spec = importlib.util.spec_from_file_location("tools.entitygen.rulers.schrolli", opt.get('modul', '/tmp/vs/schrolli/schrolli7.py'))
S = importlib.util.module_from_spec(spec); sys.modules["tools.entitygen.rulers.schrolli"] = S; spec.loader.exec_module(S)
GONE = S.WHEELS + ('flames', 'sword', 'fist_l')
R = rig.Rig
RUHE = R(hip=(0, -0.38, 0), hipr=(0, 4, 0), belly=(-2, 0, 0), chest=(-5, 2, 0), look=(4, 2, 0),
         rh=(-12.2, 1.0, -5.4), rup=(-0.05, -1.0, -0.03), redge=(0, 0, -1), relb=(-0.9, 0.5, 0.4),
         lh=(11.6, 2.0, -7.4), lup=(0, -1, 0), ledge=(0.3, 0, -1), lelb=(0.9, 0.7, 0.2), fr=(-3.4, 0.9, 16, 4, 0), fl=(3.4, 0.1, 16, 4, 0))
OFFEN = {1: ((4, -13, -66), 0.04), 2: ((0, -24, -16), 0.06), 3: ((-4, -26, 30), 0.16)}


def pose(r, wings):
    with S.figure():
        p = {k: v for k, v in rig.solve(r).items() if k != '_world'}
    for k, (rot, fold) in wings.items():
        for s, sx in (('l', 1), ('r', -1)):
            p[f'w{k}_{s}'] = (euler(rot[0], rot[1] * sx, rot[2] * sx), None)
            for n, a in S.wing_pose(k, sx, fold).items():
                p[n] = (euler(*a), None)
    p['orb'] = (None, (0.0, -8.2, 0.0))
    return p


def fertig(k):
    t0 = time.time()
    m = S.build(k); m.pack(); m.resolve_coplanar()
    used = max(c.uv[1] + c.uv_size[1] for c in m.all_cubes())
    pal = dict(S.PALETTES['schrolli']); pal['hair'] = S.HAAR[k]
    img, glow = paint_model(m, S.materials('schrolli'), pal, seed=100, params=S.params(m, 'schrolli'))
    G = {"weapon_r": (2, 2), "weapon_l": (4, 4), "halo": (8, 8), "wheel1": (16, 16), "wheel2": (16, 16), "wheel3": (16, 16), "flames": (32, 32), "nose": (64, 1), "lashes": (64, 1), "brow_r": (64, 1), "brow_l": (64, 1)}
    ao = occlusion(m, None, groups=G, reach=4.0, rays=int(opt.get('rays', 20)), hidden=())
    for c in m.all_cubes():
        f = {"face": 0.45, "skin": 0.75, "hair": 0.66, "beard": 0.70, "feather": 0.72, "covert": 0.72, "covert2": 0.72}.get(c.material, 1.0)
        (u, v), (w, h) = c.uv, c.uv_size
        ao[v * m.tex_res:(v + h) * m.tex_res, u * m.tex_res:(u + w) * m.tex_res] *= f
    img = bake(img, ao, 0.66)
    print(k, len(m.all_cubes()), 'Quader', used, 'von', m.tex_h, round(time.time() - t0, 1), 's', flush=True)
    return m, img.convert('RGBA'), glow.convert('RGBA')


def bild(m, img, glow, blick, W, H, P):
    yaw, pitch, dist, target = blick
    st = Stage(W, H, ss=2, sky=((38, 50, 92), (150, 150, 176)))
    st.camera(yaw=yaw, pitch=pitch, dist=dist, target=target)
    mesh = Mesh(m)
    pts, _, _, _ = Stage.place(mesh, P, hidden=GONE)
    st.floor(14.0, pts)
    st.draw(mesh, img, glow, pose=P, hidden=GONE)
    return st.image().resize((W, H), Image.LANCZOS)


if __name__ == '__main__':
    P = pose(RUHE, OFFEN)
    reihen = []
    for k in koepfe:
        m, img, glow = fertig(k)
        if opt.get('ganz') == '1':
            reihen += [bild(m, img, glow, b, 640, 760, P) for b in ((22, 4, 8.6, (0, -3, 0)), (158, 6, 8.6, (0, -3, 2)), (0, 2, 4.2, (0, -4, 0)), (70, 4, 8.6, (0, -3, 0)))]
        else:
            reihen += [bild(m, img, glow, b, 900, 1000, P) for b in ((17, 3, 2.35, (0.4, -10.6, 0)),)]
    n = int(opt.get('n', 4))
    w, h = reihen[0].size
    b = Image.new('RGB', (w * min(n, len(reihen)), h * ((len(reihen) + n - 1) // n)))
    for i, im in enumerate(reihen):
        b.paste(im, ((i % n) * w, (i // n) * h))
    b.save(aus, quality=90); print(b.size)
