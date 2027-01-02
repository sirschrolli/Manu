"""Vorschau der eigenen Soldaten: eigen_schau.py AUS.jpg [rang] [rollen…]"""
import sys, math
sys.path.insert(0, '/home/claude/manu'); sys.dont_write_bytecode = True
import numpy as np
from PIL import Image
from tools.entitygen.stage import Mesh, Stage
from tools.entitygen.rulers import truppen, truppen_eigen as E, truppen_farben as F, truppen_moves as M, lords
aus = sys.argv[1]; rang = int(sys.argv[2]) if len(sys.argv) > 2 else 0
rollen = sys.argv[3:] or list(E.ROLES)
R = '/home/claude/manu/src/main/resources/assets/kingdomsatwar/textures/entity/'
gear, folk, own = truppen.build(), truppen.build_folk(), E.build()
for m, _ in (gear, folk, own):
    m.pack(); m.resolve_coplanar()
def paar(n): return [Image.open(R + f'troop/{n}_{p}.png').convert('RGBA') for p in 'ab']
crown = Image.open(R + 'banner/crown.png').convert('RGBA') if __import__('os').path.exists(R + 'banner/crown.png') else None
arms = np.full((40, 20), F.KEYS.index('field'))
if crown is not None:
    s = max(1, crown.width // 64); a = np.asarray(crown)[..., 3]
    for y in range(40):
        for x in range(20):
            if a[(1 + y) * s + s // 2, (1 + x) * s + s // 2] > 127: arms[y, x] = F.KEYS.index('charge')
T = lambda t, k: lords.__dict__[t][k]
farben = dict(field=lords.DYES['blue'], charge=lords.DYES['yellow'], border=lords.DYES['yellow'], trim=lords.TRIMS['gold'], steel=lords.STEELS['bright'], leather=lords.LEATHERS['brown'],
              hide=lords.LEATHERS['brown'], fur=lords.FURS['white'], cloth=F.CLOTHS['grey'], gem=lords.GEMS['sapphire'])
eigen = dict(farben, cloth=lords.DYES['purple'])
leute = [dict(skin=lords.SKINS[a], hair=lords.HAIRS[b], eye=lords.EYES[c]) for a, b, c in (("fair", "brown", "blue"), ("pale", "blond", "blue"), ("tan", "black", "brown"), ("ruddy", "chestnut", "brown"))]
tg = F.compose(paar('gear'), farben, arms); to = F.compose(paar('own'), eigen, arms)
tf = [F.compose(paar('folk'), l, arms) for l in leute]
mg, mf, mo = Mesh(gear[0]), Mesh(folk[0]), Mesh(own[0])
W, H = 330, 470
sp = min(len(rollen), 6); ze = (len(rollen) + sp - 1) // sp
bild = Image.new('RGB', (sp * W, ze * H * 2), (40, 42, 50))
posen = {}
def haltung(art):
    if art not in posen:
        c = [x for x in M.SETS[art]() if x.name == 'steht'][0]
        posen[art] = c.poses()[6]
    return posen[art]
for i, r in enumerate(rollen):
    wear = E.dress(r, i, rang); d = E.ROLES[r]
    hg = F.hidden(gear[1], wear); ho = F.hidden(own[1], wear)
    helm = next((w for w in wear if w.startswith('h_')), '')
    base = ['n_neck'] + [w for w in wear if w in ('n_hands', 'n_arms', 'n_chest')]
    if helm not in truppen.CLOSED:
        base.append('face_' + truppen.FACES[i % 8])
        if helm not in truppen.COVERS_HAIR: base.append('hair_short')
    hf = F.hidden(folk[1], base)
    p = {k: v for k, v in haltung(d['moves']).items() if k != '_world'}
    for v, yaw in enumerate((28, 205)):
        st = Stage(W, H); st.camera(yaw=yaw, pitch=8, dist=4.9, target=(0.0, 3.0 if r != 'lancer' else 0, 0.0), fov=38); st.floor()
        for mesh, tex, hid in ((mg, tg, hg), (mf, tf[i % 4], hf), (mo, to, ho)):
            st.draw(mesh, tex, None, pose=p, hidden=hid)
        bild.paste(st.image().convert('RGB').resize((W, H)), (i % sp * W, (i // sp * 2 + v) * H))
bild.save(aus, quality=90); print(bild.size)
