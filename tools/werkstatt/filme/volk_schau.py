"""Kostprobe der Bürger: volk_schau.py AUS.jpg [namen…] [yaw=28] [w= h= sp=]"""
import sys, pickle, os
sys.path.insert(0, '/home/claude/manu'); sys.dont_write_bytecode = True
import numpy as np
from PIL import Image
from tools.entitygen.stage import Mesh, Stage
from tools.entitygen.rulers import truppen, truppen_volk as V, truppen_raeuber as E, truppen_farben as F, truppen_moves as M, lords
from tools.entitygen.rulers.truppen_export import PEOPLE
aus = sys.argv[1]; opt = dict(a.split('=', 1) for a in sys.argv[2:] if '=' in a); namen = [a for a in sys.argv[2:] if '=' not in a] or list(V.LEUTE)
R = '/home/claude/manu/src/main/resources/assets/kingdomsatwar/textures/entity/'
gear, folk, volk = truppen.build(), truppen.build_folk(), V.build()
for m, _ in (gear, folk, volk):
    m.pack(); m.resolve_coplanar()
paar = lambda n: [Image.open(R + f'troop/{n}_{p}.png').convert('RGBA') for p in 'ab']
pv = F.coded(volk[0], V.materials(), F.shadows(volk[1], [[p] for p in volk[1].pieces], F.HELD))
pg, pf = paar('gear'), paar('folk')
arms = np.full((40, 20), F.KEYS.index('field'))
ton = lambda n: lords.DYES.get(n) or F.CLOTHS[n]
def farben(c):
    return dict(field=ton(c['field']), charge=ton(c['charge']), border=ton(c.get('border', c['charge'])), trim=lords.TRIMS[c.get('trim', 'bronze')], steel=lords.STEELS['dark'],
                leather=lords.LEATHERS[c['leather']], hide=lords.LEATHERS[c['hide']], fur=lords.FURS[c.get('fur', 'bear')], cloth=F.CLOTHS[c['cloth']], gem=lords.GEMS['topaz'])
mg, mf, mv = Mesh(gear[0]), Mesh(folk[0]), Mesh(volk[0])
W, H = int(opt.get('w', 300)), int(opt.get('h', 430)); sp = int(opt.get('sp', 8)); ze = -(-len(namen) // sp)
bild = Image.new('RGB', (sp * W, ze * H), (40, 42, 50))
pose = {k: v for k, v in next(c for c in M.SETS[opt.get('moves', 'heal')]() if c.name == 'steht').poses()[4].items() if k != '_world'}
haelt = {k: v for k, v in next(c for c in M.SETS['scout']() if c.name == 'steht').poses()[4].items() if k != '_world'}
for i, n in enumerate(namen):
    d = V.LEUTE[n]; wear = d['wear'].split()
    helm = [w for w in wear if w.startswith('h_')]
    bedeckt = {'h_straw': 'top', 'h_kerchief': 'hair', 'h_wimple': 'hair', 'h_bake': 'top', 'h_felt': 'top', 'h_mine': 'top', 'h_fur': 'hair'}
    art = bedeckt.get(helm[0]) if helm else None
    if helm and art is None: art = 'hair' if helm[0] in truppen.COVERS_HAIR else 'top' if helm[0] in truppen.COVERS_TOP else None
    base = ['n_neck', 'face_' + d['face']] + [w for w in wear if w in folk[1].pieces] + (['beard_' + d['beard']] if d['beard'] else []) + ([] if art == 'hair' else ['hair_' + d['hair']])
    hf = F.hidden(folk[1], base) + (['hair_' + d['hair'] + '_top'] if art == 'top' and d['hair'] != 'bald' else [])
    a, b, c = PEOPLE[d['people']]
    c_ = farben(d['c'])
    tex = (F.compose(pg, c_, arms), F.compose(pf, dict(skin=lords.SKINS[a], hair=lords.HAIRS[b], eye=lords.EYES[c]), arms), F.compose(pv, c_, arms))
    lang = any(w in wear for w in ('wt_fork', 'wt_crook', 'wt_broom', 'wt_rod'))
    p = dict(haelt)
    if lang:
        import tools.entitygen.rulers.truppen_moves as T
        rest = next(x for x in T.SETS['banner']() if x.name == 'steht').poses()[4]
        p = {k: v for k, v in rest.items() if k != '_world'}
    st = Stage(W, H, sky=((96, 132, 186), (206, 214, 218)) if 'himmel' in opt else ((40, 44, 54), (74, 80, 94))); st.camera(yaw=float(opt.get('yaw', 26)), pitch=7, dist=float(opt.get('dist', 5.0)), target=(0.0, float(opt.get('ziel', 2.4)), 0.0), fov=38); st.floor()
    for mesh, t, hid in ((mg, tex[0], F.hidden(gear[1], wear)), (mf, tex[1], hf), (mv, tex[2], F.hidden(volk[1], wear))):
        st.draw(mesh, t, None, pose=p, hidden=hid)
    bild.paste(st.image().convert('RGB').resize((W, H)), (i % sp * W, i // sp * H))
if 'namen' in opt:
    from PIL import ImageDraw, ImageFont
    de = dict(builder='Baumeister', cartographer='Kartograf', dragon_keeper='Drachenpfleger', farmer='Bäuerin', glassblower='Glasbläser', innkeeper='Wirtin', lumberjack='Holzfäller', merchant='Händler', miner='Bergmann', smith='Schmied', baker='Bäcker', butcher='Metzger', herbalist='Kräuterfrau', fisher='Fischer', shepherd='Schäfer', maid='Magd')
    fett = ImageFont.truetype(opt['namen'], 30); gross = ImageFont.truetype(opt['namen'], 58); oben = 120
    ganz = Image.new('RGB', (bild.width, bild.height + oben), (38, 30, 24)); ganz.paste(bild, (0, oben)); d = ImageDraw.Draw(ganz)
    d.text((ganz.width / 2, oben / 2), 'Bürger und Dorfbewohner in 3D?', font=gross, fill=(255, 238, 208), anchor='mm')
    for i, n in enumerate(namen):
        x, y = i % sp * W + W / 2, oben + i // sp * H + H - 26
        b = d.textbbox((x, y), de[n], font=fett, anchor='mm'); d.rounded_rectangle((b[0] - 14, b[1] - 8, b[2] + 14, b[3] + 8), 12, fill=(38, 30, 24)); d.text((x, y), de[n], font=fett, fill=(255, 238, 208), anchor='mm')
    bild = ganz
bild.save(aus, quality=90); print(bild.size)
