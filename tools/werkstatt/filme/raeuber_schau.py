"""Vorschau der Räuber: raeuber_schau.py AUS.jpg ROLLE:PALETTE[:NUMMER] … [pose=clip@bild] [moves=art]"""
import sys, math, os
sys.path.insert(0, '/home/claude/manu'); sys.dont_write_bytecode = True
import numpy as np
from PIL import Image
from tools.entitygen.stage import Mesh, Stage
from tools.entitygen.rulers import truppen, truppen_raeuber as E, truppen_farben as F, truppen_moves as M, lords
aus = sys.argv[1]
opt = dict(a.split('=', 1) for a in sys.argv[2:] if '=' in a)
wer = [a for a in sys.argv[2:] if '=' not in a] or ['bandit:bandit0:0', 'bandit:bandit1:1', 'bandit:bandit2:2', 'bandit:bandit0:3', 'bandit_archer:bandit1:1', 'bandit_captain:captain:0',
      'pirate:pirate0:0', 'pirate:pirate1:1', 'pirate:pirate2:2', 'pirate:pirate0:3', 'pirate_captain:corsair:0', 'bandit:bandit1:5']
R = '/home/claude/manu/src/main/resources/assets/kingdomsatwar/textures/entity/'
gear, folk, own = truppen.build(), truppen.build_folk(), E.build()
for m, _ in (gear, folk, own):
    m.pack(); m.resolve_coplanar()
def paar(n): return [Image.open(R + f'troop/{n}_{p}.png').convert('RGBA') for p in 'ab']
arms = np.full((40, 20), F.KEYS.index('field'))
def ton(n): return lords.DYES.get(n) or F.CLOTHS[n]
def farben(p):
    c = E.PALETTES[p]
    return dict(field=ton(c['field']), charge=ton(c['charge']), border=ton(c['border']), trim=lords.TRIMS[c['trim']], steel=lords.STEELS[c['steel']],
                leather=lords.LEATHERS[c['leather']], hide=lords.LEATHERS[c['hide']], fur=lords.FURS[c['fur']], cloth=F.CLOTHS[c['cloth']], gem=lords.GEMS[c['gem']])
leute = [dict(skin=lords.SKINS[a], hair=lords.HAIRS[b], eye=lords.EYES[c]) for a, b, c in (("fair", "brown", "blue"), ("tan", "black", "brown"), ("ruddy", "chestnut", "brown"), ("pale", "blond", "blue"))]
tg = {p: F.compose(paar('gear'), farben(p), arms) for p in {w.split(':')[1] for w in wer}}
to = {p: F.compose(paar('rogue'), farben(p), arms) for p in tg}
tf = [F.compose(paar('folk'), l, arms) for l in leute]
mg, mf, mo = Mesh(gear[0]), Mesh(folk[0]), Mesh(own[0])
W, H = int(opt.get('w', 330)), int(opt.get('h', 470))
sp = min(len(wer), int(opt.get('sp', 6))); ze = (len(wer) + sp - 1) // sp
seiten = [float(x) for x in opt.get('yaw', '28,205').split(',')]
if 'strip' in opt:
    namen = opt['strip'].split(','); n = int(opt.get('n', 9)); r, pal, nr = (wer[0] + ':0').split(':')[:3]; nr = int(nr)
    wear = E.dress(r, nr); hg = F.hidden(gear[1], wear); ho = F.hidden(own[1], wear)
    helm = next((x for x in wear if x.startswith('h_')), '')
    hf = F.hidden(folk[1], ['n_neck', 'face_m1', 'hair_short', 'beard_full'] + [x for x in wear if x in ('n_hands', 'n_arms', 'n_chest')]) + (['hair_short_top'] if helm in E.COVERS_TOP else [])
    art = opt.get('moves', 'bow' if 'archer' in r else 'raub'); cs = {x.name: x for x in M.SETS[art]()}
    b = Image.new('RGB', (n * W, len(namen) * H))
    for y, name in enumerate(namen):
        ps = cs[name].poses()
        for x in range(n):
            st = Stage(W, H); st.camera(yaw=float(opt.get('yaw', 35)), pitch=8, dist=float(opt.get('dist', 6.2)), target=(0.0, 4.0, -3.0), fov=38); st.floor()
            q = {k: v for k, v in ps[round(x * (len(ps) - 1) / (n - 1))].items() if k != '_world'}
            for mesh, tex, hid in ((mg, tg[pal], hg), (mf, tf[0], hf), (mo, to[pal], ho)):
                st.draw(mesh, tex, None, pose=q, hidden=hid)
            b.paste(st.image().convert('RGB').resize((W, H)), (x * W, y * H))
    b.save(aus, quality=90); print(b.size); sys.exit()
bild = Image.new('RGB', (sp * W, ze * H * len(seiten)), (40, 42, 50))
clip, nr = (opt.get('pose', 'steht@6') + '@6').split('@')[:2]
posen = {}
def haltung(art):
    if art not in posen:
        cs = {x.name: x for x in M.SETS[art]()}
        posen[art] = (cs.get(clip) or cs['steht']).poses()[int(nr)]
    return posen[art]
for i, w in enumerate(wer):
    r, pal, n = (w + ':0').split(':')[:3]; n = int(n)
    wear = E.dress(r, n)
    hg = F.hidden(gear[1], wear); ho = F.hidden(own[1], wear)
    helm = next((x for x in wear if x.startswith('h_')), '')
    top = helm in truppen.COVERS_TOP or helm in E.COVERS_TOP
    base = ['n_neck'] + [x for x in wear if x in ('n_hands', 'n_arms', 'n_chest')] + ['face_' + truppen.FACES[(n * 3 + i) % 6]]
    hair = ('short', 'tail', 'long', 'wild')[(n + i) % 4]
    if helm not in truppen.COVERS_HAIR: base.append('hair_' + hair)
    if 'f_scarf' not in wear and helm not in truppen.COVERS_FACE: base.append('beard_' + truppen.BEARD[(n + i) % 4])
    if i % 3 == 0: base.append(('scar_cheek', 'scar_eye', 'scar_brow')[i // 3 % 3])
    hf = F.hidden(folk[1], base) + (['hair_' + hair + '_top'] if top else [])
    art = opt.get('moves', 'bow' if 'archer' in r else 'raub' if 'raub' in M.SETS else 'scout')
    p = {k: v for k, v in haltung(art).items() if k != '_world'}
    for v, yaw in enumerate(seiten):
        st = Stage(W, H); st.camera(yaw=yaw, pitch=float(opt.get('pitch', 8)), dist=float(opt.get('dist', 4.9)), target=(0.0, float(opt.get('ziel', 3.0)), 0.0), fov=38); st.floor()
        for mesh, tex, hid in ((mg, tg[pal], hg), (mf, tf[(n + i) % 4], hf), (mo, to[pal], ho)):
            st.draw(mesh, tex, None, pose=p, hidden=hid)
        bild.paste(st.image().convert('RGB').resize((W, H)), (i % sp * W, (i // sp * len(seiten) + v) * H))
bild.save(aus, quality=90); print(bild.size)
