"""Java 2.0 Vorschau 16: der Film zu den neuen Bewegungen und Waffen, mit Ton (60 Bilder je Sekunde)."""
import subprocess, sys
from pathlib import Path
sys.path.insert(0, '/home/claude/manu/tools/wesen'); sys.path.insert(0, '/tmp/vs'); sys.dont_write_bytecode = True
from ansehen import SCHRIFT
from filmton import *
from PIL import Image, ImageDraw, ImageFont
B = '/home/claude/werk/bilder_java/'
Q = dict(s1='fd1', s2='fd1', s3='fd2', lauf='fd2', rapier='nw17', stab='nw14', blas='nw15', buechse='nw17', ich='nw17', knochen='nw16', bogen='nw10', bruch='nw11', finale='nw16')
for a in sys.argv[2:]:
    k, v = a.split('='); Q[k] = v
A = 'item/arms/'; T = 'entity/troop/'; C = 'entity/castle/'; F = 'entity/folk/'; D = 'entity/dragon/'
CUT = 30

def rapier():
    c = []
    for s in (6, 52):
        h = s + 10
        c += [(s + 2, T + 'swing1', .5, 1.0), (h - 2, A + 'klinge1', .8, 1.0), (h, A + 'parade1', 1.0, 1.0), (h, T + 'clash2', .5, 1.15), (h + 10, A + 'klinge2', .7, 1.1), (h + 12, A + 'gegenstoss1', 1.0, 1.0),
              (h + 13, A + 'riss1', .9, 1.05 if s == 6 else .95), (h + 13, F + 'soldier_hurt1', .45, .9), (h + 29, A + 'scheppern1', .55, 1.0), (h + 33, A + 'scheppern2', .45, 1.1)]
    return c + [(98, A + 'klinge3', .8, 1.0), (100, A + 'gegenstoss2', 1.0, .95), (101, A + 'riss2', .8, .9), (102, F + 'soldier_death1', .45, .9), (114, A + 'scheppern3', .7, .95), (117, A + 'scheppern1', .5, .85)]

def stab():
    c = [(t, A + f'wirbel{1 + (i % 4)}', .75, 1.0 + .04 * (i % 3)) for i, t in enumerate(range(5, 58, 7))]
    c += [(9 + i * 7 + 6, A + f'abprall{1 + i % 3}', .95, 1.0 + .06 * (i % 2)) for i in range(6)]
    for h in (84, 100):
        c += [(h, T + 'swing_heavy1', .7, 1.1), (h + 3, A + 'stock1', 1.0, .9), (h + 3, 'dumpf', .8, 1.0), (h + 4, A + 'stock2', .7, .8)]
    return c

def blas():
    return [(4, A + 'klinge1', .0, 1), (34, A + 'blasen1', 1.0, 1.0), (40, 'dumpf', .35, 1.8), (42, A + 'stock3', .25, 1.5)]

def laden(s, schuss, laut=1.0):
    return [(s + 4, A + 'pulver1', .9, 1.0), (s + 12, A + 'pulver2', .7, 1.05), (s + 21, A + 'stock1', .55, 1.25), (s + 29, A + 'stock2', .6, 1.2), (s + 41, A + 'hahn1', 1.3, 1.0),
            (schuss, A + 'schuss1', laut, 1.0), (schuss, 'dumpf', .9, .7)]

def knochen(i):
    art = ['fire', 'ice', 'lightning', 'nature', 'earth', 'water'][i]
    s = 4 + i * CUT
    c = []
    for k in range(2):
        c += [(s + k * 14, T + f'swing{1 + (i + k) % 3}', .7, 1.0), (s + k * 14 + 3, 'dumpf', .7, 1.0), (s + k * 14 + 3, C + f'robber_knight_lance_hit{1 + (i + k) % 3}', .5, 1.15)]
    return c + [(s + 3, D + f'breath_{art}1', .30, 1.35, .7), (s + 17, D + f'breath_{art}2', .42, 1.2, .8)]

def bogen():
    c = []
    for i in range(3):
        for s in (3 + i * 4, 40 + i * 4):
            c += [(s + 23, 'sehne', .9, 1.0 + .05 * i), (s + 33, 'dumpf', .5, 1.2), (s + 33, D + f"breath_{['fire', 'lightning', 'nature'][i]}3", .28, 1.4, .6)]
    return c

def bruch():
    c = []
    for i in range(5):
        for k in range(3):
            t = 8 + k * 30 + i * 4
            c += [(t, T + f'clash{1 + (i + k) % 4}', .4, 1.0), (t + 1, A + f'riss{1 + (i + k) % 3}', .8, 1.1 - .08 * k), (t + 15, A + f'scheppern{1 + (i + 2 * k) % 3}', .45, .9 + .06 * i)]
    return c

# Finale: Ticks -> Bilder
HITS, ANTWORT, LETZTER, SLOW = (19, 41, 66), 90, 123, [2, 4, 5, 5, 5, 5, 5, 5, 4, 3, 2]
def bild(t):
    b = 0
    for f in range(int(t)):
        b += SLOW[f - LETZTER - 1] if LETZTER < f <= LETZTER + len(SLOW) else 1
    return b
def finale():
    c = []
    for i, h in enumerate(HITS):
        c += [(h - 4, C + f'robber_knight_swing{1 + i}', .9, .9), (h, C + 'robber_knight_smash1', .6, 1.1), (h, A + f'riss{1 + i}', 1.0, 1.05 - .08 * i), (h + 1, F + 'human_male_hurt1', .5, 1.0),
              (h + 16, A + f'scheppern{1 + i}', .6, 1.0), (h + 21, A + f'scheppern{1 + (i + 1) % 3}', .45, 1.1)]
    for i, h in enumerate((ANTWORT, ANTWORT + 14)):
        c += [(h, T + f'swing{1 + i}', .8, 1.0), (h + 3, C + f'robber_knight_lance_hit{1 + i}', .7, 1.0), (h + 3, D + f'breath_fire{1 + i}', .3, 1.3, .6), (h + 4, 'entity/voice/robber_knight_hurt1', .5, .9)]
    c += [(LETZTER - 3, T + 'swing_heavy2', .9, 1.0), (LETZTER, C + 'robber_knight_smash2', .9, .9), (LETZTER, A + 'gegenstoss1', .9, .8), (LETZTER + 34, C + 'robber_knight_fall1', 1.0, .9)]
    return [(bild(x[0]), *x[1:]) for x in c]

NAMEN = ['Feuer setzt in Brand', 'Eis friert ein', 'Blitz springt über', 'Natur vergiftet und heilt dich', 'Erde verbeult Rüstungen', 'Wasser spült Gegner fort']
def folge(waffen, a, b):
    """Je Waffe: (Takt, Hiebe, schwer?)"""
    c = []
    for i, (takt, zahl, schwer) in enumerate(waffen):
        for k in range(zahl):
            t = 12 + k * takt
            if a <= t < b - 2:
                c.append((t + 1, T + (f'swing_heavy{1 + k % 2}' if schwer else f'swing{1 + (i + k) % 3}'), .62 if schwer else .5, 1.0 + .05 * ((i * 2 + k) % 3 - 1)))
    return c
def laufhiebe(a, b):
    return [(t + j * .4, T + f'swing{1 + (k + j) % 3}', .38, .95 + .06 * j) for k, t in enumerate(range(10, 84, 13)) if a <= t < b - 2 for j in range(2)]
S = [(Q['lauf'] + '/film_lauf1.mp4', 4, 66, 'Neue Bewegungen', 'Deine Wahl B: weiche Gelenke, jeder Hieb geht in den nächsten über', laufhiebe(4, 66)),
     (Q['s1'] + '/film_schau1.mp4', 10, 66, None, 'Schwert, Großschwert, Axt', folge([(13, 5, 0), (22, 4, 1), (20, 3, 0)], 10, 66)),
     (Q['s2'] + '/film_schau2.mp4', 10, 58, None, 'Dolch, Rapier, Fäuste', folge([(8, 8, 0), (11, 6, 0), (6, 9, 0)], 10, 58)),
     (Q['s3'] + '/film_schau3.mp4', 10, 72, None, 'Kriegshammer, Hellebarde, Kampfstab', folge([(25, 3, 1), (18, 4, 0), (14, 5, 0)], 10, 72))]
S += [(Q['rapier'] + '/film_rapier.mp4', 2, 118, 'Rapier', 'Rechtsklick im richtigen Moment: pariert. Dein nächster Stich trifft doppelt', rapier()),
     (Q['stab'] + '/film_stab.mp4', 2, 122, 'Kampfstab', 'Gedrückt halten: Pfeile prallen ab. Jeder Hieb trifft alle vor dir', stab()),
     (Q['blas'] + '/film_blasrohr.mp4', 6, 150, 'Blasrohr', 'Lautlos. Der Schlafpfeil schickt Wachen ins Traumland', blas()),
     (Q['buechse'] + '/film_buechse.mp4', 0, 112, 'Donnerbüchse', 'Pulver, Schrot, Ladestock – und dann in Deckung', laden(3, 76)),
     (Q['ich'] + '/film_buechse_ich.mp4', 0, 96, None, 'So siehst du sie selbst', laden(2, 69))]
S += [(Q['knochen'] + '/film_knochen.mp4', i * CUT, (i + 1) * CUT, 'Waffen aus Drachenknochen' if i == 0 else None, NAMEN[i], knochen(i)) for i in range(6)]
S += [(Q['bogen'] + '/film_bogen.mp4', 6, 92, None, 'Auch die Bögen tragen die Kraft ihres Drachen', bogen()),
      (Q['bruch'] + '/film_bruch.mp4', 2, 112, 'Rüstung bricht', 'Schultern, Helm, Schild: Stück für Stück', bruch()),
      (Q['finale'] + '/film_finale.mp4', 0, bild(LETZTER + 62), 'Der Todesstoß', 'Deine Rüstung bricht auch. Und wenn ein Boss fällt, steht die Zeit fast still', finale())]

def main(ziel):
    tmp = Path('/tmp/vs/film16'); tmp.mkdir(exist_ok=True)
    gesamt = sum((b - a) / 20 for _, a, b, *_ in S)
    spur = Spur(gesamt)
    anfang, teile, null, marken = 0.0, [], {}, {}
    for i, (f, a, b, t, u, cues) in enumerate(S):
        if not Path(B + f).exists():
            print('fehlt', f); return
        dauer = (b - a) / 20
        marken[f.split('_', 1)[1][:-4]] = marken.get(f.split('_', 1)[1][:-4], anfang)
        for j, c in enumerate(cues):
            z, name, laut, hoch = c[:4]
            if laut <= 0 or not a - 3 <= z < b + 10: continue
            x = sehne(j) if name == 'sehne' else dumpf(j) if name == 'dumpf' else name
            spur.setze(anfang + (z - a) / 20, x, laut * .8, hoch, seite=((j * 37) % 7 - 3) * .06, dauer=c[4] if len(c) > 4 else None)
        im = Image.new('RGBA', (1280, 720), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
        hoch = 190 if t else 110
        for y in range(hoch): d.line((0, 720 - hoch + y, 1280, 720 - hoch + y), fill=(8, 8, 12, int(190 * (y / hoch) ** 1.1)))
        if t: d.text((48, 592), t, font=ImageFont.truetype(SCHRIFT.format('ExtraBold'), 54), fill=(255, 240, 214, 255))
        d.text((50, 656), u, font=ImageFont.truetype(SCHRIFT.format('Medium'), 30), fill=(226, 218, 206, 255))
        png = tmp / f't{i}.png'; im.save(png)
        aus = tmp / f'teil{i}.mp4'
        ende = min(3.6 if t else 3.0, dauer - .5)
        folgt = i + 1 < len(S) and S[i + 1][3] is None
        fc = (f"[0:v]trim=start_frame={a*3}:end_frame={b*3},setpts=N/60/TB,fps=60,scale=1280:720,format=yuv420p[v];"
              f"[1:v]format=rgba,fade=t=in:st=0.1:d=0.25:alpha=1,fade=t=out:st={ende}:d=0.4:alpha=1[t];"
              f"[v][t]overlay=0:0{'' if i == 0 or t is None else ',fade=t=in:st=0:d=0.25'}{'' if folgt else f',fade=t=out:st={dauer-.35}:d=0.35'}[o]")
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', B + f, '-loop', '1', '-t', str(dauer), '-i', str(png), '-filter_complex', fc, '-map', '[o]', '-t', str(dauer), '-r', '60',
                        '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '26', '-maxrate', '5200k', '-bufsize', '10400k', '-pix_fmt', 'yuv420p', str(aus)], check=True)
        teile.append(aus); anfang += dauer
    fin = marken['finale']
    spur.raum(.10)
    spur.setze(0, lade('ambient/loop/birds_far'), .35)
    spur.musik('music/battle_warrior_1', 0, fin + .2, .20, ab=1.0, ein=1.2, aus=1.2)
    spur.musik('music/battle_royal_1', fin - .3, gesamt, .26, ab=4.0, ein=.6, aus=2.0)
    z = fin + bild(LETZTER) / 20
    spur.tief(z + .08, z + 2.2, 520); spur.huelle(z + .1, z + 2.0, .55, .15)
    spur.setze(z, A + 'todesstoss1', 1.0)
    print('Ton', spur.schreibe(tmp / 'ton.wav'))
    (tmp / 'liste.txt').write_text(''.join(f"file '{p}'\n" for p in teile))
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(tmp / 'liste.txt'), '-i', str(tmp / 'ton.wav'), '-c:v', 'copy', '-c:a', 'aac', '-b:a', '160k',
                    '-shortest', '-movflags', '+faststart', ziel], check=True)
    print('fertig', ziel, f'{gesamt:.1f} s', Path(ziel).stat().st_size // 1000, 'kB', marken)

if __name__ == '__main__':
    main(sys.argv[1])
