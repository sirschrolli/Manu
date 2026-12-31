"""Java 2.0 Vorschau 17: der Film zu Hauptleuten, Mut und Angst, Kanonen, einstürzenden Mauern und Pulverfässern, mit Ton (40 Bilder je Sekunde)."""
import subprocess, sys
from pathlib import Path
sys.path.insert(0, '/home/claude/manu/tools/wesen'); sys.path.insert(0, '/tmp/vs'); sys.dont_write_bytecode = True
from ansehen import SCHRIFT
from filmton import *
from PIL import Image, ImageDraw, ImageFont
B = '/home/claude/werk/bilder_java/'
Q = dict(reihe='ce3', duell='cf3', flucht='cc3', burg='cf1', tor='cf2')
TREFFER = dict(duell=[], flucht=[12, 22])
for a in sys.argv[2:]:
    k, v = a.split('=')
    if k.startswith('t_'): TREFFER[k[2:]] = [float(x) for x in v.split(',')]
    else: Q[k] = v
T = 'entity/troop/'; F = 'entity/folk/'; S_ = 'siege/'; C = 'entity/castle/'

def reihe():
    return [(4, T + 'drum_roll1', .5, 1.0), (30, T + 'horn_advance1', .45, 1.0)] + [(t, T + f'drum{1 + i % 4}', .55, 1.0) for i, t in enumerate(range(8, 124, 14))]
def hiebe(ticks, laut=.8):
    c = []
    for i, t in enumerate(ticks):
        c += [(t - 3, T + f'swing{1 + i % 3}', .6 * laut, 1.0 + .05 * (i % 3 - 1)), (t, T + f'clash{1 + i % 4}', .9 * laut, 1.0 - .04 * (i % 3)), (t, 'dumpf', .5 * laut, 1.0)]
    return c
def flucht():
    return hiebe(TREFFER['flucht'], .7) + [(26, F + 'soldier_death1', .9, .95), (26, 'dumpf', 1.0, .8), (32, T + 'horn_retreat1', .8, 1.0), (30, F + 'soldier_hurt1', .5, 1.1), (36, F + 'soldier_hurt2', .5, .95)]
def burg():
    c = []
    for i, t in enumerate((23, 29.5, 35.5, 95, 101)):
        nah = 1.0 if t < 60 else .8
        c += [(t, S_ + f'kanone{1 + i % 3}', nah, 1.0 - .03 * (i % 3)), (t + 6, S_ + f'einschlag{1 + i % 3}', .75, 1.0)]
    return c + [(4, S_ + 'wischer1', .5, 1.0), (14, S_ + 'ansetzen1', .6, 1.0), (38, S_ + 'knirschen1', .9, 1.0), (46, S_ + 'einsturz1', 1.2, 1.0), (62, S_ + 'einsturz2', .9, .95), (112, S_ + 'knirschen3', .5, 1.0)]
def tor():
    return [(2, S_ + 'fasstritt1', .9, 1.0), (4, S_ + 'fassrollen1', .8, 1.0), (12, S_ + 'fasstritt2', .9, 1.05), (14, S_ + 'fassrollen2', .8, 1.05), (4, S_ + 'lunte1', .6, 1.0), (40, S_ + 'lunte2', .7, 1.0),
            (66, S_ + 'lunte1', .8, 1.05), (87, S_ + 'fassknall1', 1.2, 1.0), (88, S_ + 'fassknall2', .8, .85), (94, S_ + 'knirschen2', .6, 1.0), (104, S_ + 'einsturz1', 1.1, .95)]

S = [(Q['reihe'] + '/film_reihe.mp4', 6, 128, 'Hauptleute mit Namen', 'Jeder hat eine Eigenart und eine Schwäche. Wer dir entkommt, kommt stärker zurück', reihe()),
     (Q['duell'] + '/film_duell.mp4', 2, 130, 'Zweikampf', 'Er fordert dich heraus: Seine Leute bilden den Ring und mischen sich nicht ein', hiebe(TREFFER['duell'])),
     (Q['flucht'] + '/film_flucht.mp4', 6, 112, 'Mut und Angst', 'Fällt ihr Hauptmann, laufen sie davon', flucht()),
     (Q['burg'] + '/film_bresche.mp4', 0, 208, 'Drachenkanonen', 'Unten treffen: Was keinen Halt mehr hat, stürzt ein. Nur an Burgen der Reiche', burg()),
     (Q['tor'] + '/film_tor.mp4', 6, 149, 'Pulverfässer', 'Hinrollen, anzünden, weglaufen', tor())]

def main(ziel):
    tmp = Path('/tmp/vs/film17'); tmp.mkdir(exist_ok=True)
    gesamt = sum((b - a) / 20 for _, a, b, *_ in S)
    spur = Spur(gesamt)
    anfang, teile, marken = 0.0, [], {}
    for i, (f, a, b, t, u, cues) in enumerate(S):
        if not Path(B + f).exists():
            print('fehlt', f); return
        dauer = (b - a) / 20
        marken[f.split('_', 1)[1][:-4]] = anfang
        for j, c in enumerate(cues):
            z, name, laut, hoch = c[:4]
            if laut <= 0 or not a - 3 <= z < b + 10: continue
            x = dumpf(j) if name == 'dumpf' else name
            spur.setze(anfang + (z - a) / 20, x, laut * .8, hoch, seite=((j * 37) % 7 - 3) * .06, dauer=c[4] if len(c) > 4 else None)
        im = Image.new('RGBA', (1280, 720), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
        hoch = 190
        for y in range(hoch): d.line((0, 720 - hoch + y, 1280, 720 - hoch + y), fill=(8, 8, 12, int(190 * (y / hoch) ** 1.1)))
        d.text((48, 592), t, font=ImageFont.truetype(SCHRIFT.format('ExtraBold'), 54), fill=(255, 240, 214, 255))
        d.text((50, 656), u, font=ImageFont.truetype(SCHRIFT.format('Medium'), 28), fill=(226, 218, 206, 255))
        png = tmp / f't{i}.png'; im.save(png)
        aus = tmp / f'teil{i}.mp4'
        ende = min(4.2, dauer - .5)
        fc = (f"[0:v]trim=start_frame={a*2}:end_frame={b*2},setpts=N/40/TB,fps=40,scale=1280:720,format=yuv420p[v];"
              f"[1:v]format=rgba,fade=t=in:st=0.1:d=0.25:alpha=1,fade=t=out:st={ende}:d=0.4:alpha=1[t];"
              f"[v][t]overlay=0:0{'' if i == 0 else ',fade=t=in:st=0:d=0.25'},fade=t=out:st={dauer-.35}:d=0.35[o]")
        subprocess.run(['ffmpeg', '-v', 'error', '-y', '-i', B + f, '-loop', '1', '-t', str(dauer), '-i', str(png), '-filter_complex', fc, '-map', '[o]', '-t', str(dauer), '-r', '40',
                        '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '25', '-maxrate', '5600k', '-bufsize', '11200k', '-pix_fmt', 'yuv420p', str(aus)], check=True)
        teile.append(aus); anfang += dauer
    spur.raum(.10)
    spur.setze(0, lade('ambient/loop/birds_far'), .30)
    spur.musik('music/battle_royal_1', 0, marken['flucht'] + 1.0, .20, ab=2.0, ein=1.2, aus=1.5)
    spur.musik('music/battle_warrior_1', marken['flucht'] + .4, gesamt, .20, ab=1.0, ein=1.0, aus=2.0)
    print('Ton', spur.schreibe(tmp / 'ton.wav'))
    (tmp / 'liste.txt').write_text(''.join(f"file '{p}'\n" for p in teile))
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(tmp / 'liste.txt'), '-i', str(tmp / 'ton.wav'), '-c:v', 'copy', '-c:a', 'aac', '-b:a', '160k',
                    '-shortest', '-movflags', '+faststart', ziel], check=True)
    print('fertig', ziel, f'{gesamt:.1f} s', Path(ziel).stat().st_size // 1000, 'kB', marken)

if __name__ == '__main__':
    main(sys.argv[1])
