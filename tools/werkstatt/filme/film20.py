"""Java 2.0 Vorschau 20: der Film zu den Walen – Sprung, Blas, Abtauchen, Winken, Rudel, unter Wasser, Gesang – und zu den Leuten im Alltag in 3D (40 Bilder je Sekunde, mit Ton)."""
import subprocess, sys
from pathlib import Path
sys.path.insert(0, '/home/claude/manu/tools/wesen'); sys.path.insert(0, '/tmp/vs'); sys.dont_write_bytecode = True
from ansehen import SCHRIFT
from filmton import *
from PIL import Image, ImageDraw, ImageFont
B = '/home/claude/werk/bilder_java/'
Q = dict(meer='cz1', tief='cx6', leu='cz2', dorf='cy5', stadt='cy3', nacht='da1')
for a in sys.argv[2:]:
    k, v = a.split('='); Q[k] = v
WA = 'entity/whale/'; SP = 'ambient/spot/'

def sprung(a, b):
    return [(66, WA + 'leap1', .9, 1.0), (107, WA + 'crash1', 1.0, .95), (a + 2, SP + 'bird_gull2', .3, 1.0)]
def blas(a, b):
    return [(4, WA + 'blow1', .9, 1.0), (a + 30, SP + 'bird_gull5', .25, 1.0)]
def fluke(a, b):
    return [(a + 8, WA + 'slap3', .25, .7)]
def rudel(a, b):
    return [(t, WA + f'blow{1 + i % 3}', .55, 1.25 + .1 * (i % 3)) for i, t in enumerate((5, 14, 27, 36))]
def orca(a, b):
    return [(29, WA + 'leap2', .8, 1.15), (62, WA + 'crash2', .85, 1.15)]
def winken(a, b):
    return [(38, WA + 'slap1', .8, 1.0), (79, WA + 'slap2', .8, .95)]
def blau(a, b):
    return [(4, WA + 'blow2', 1.0, .78)]
def tief1(a, b):
    return [(a + 6, SP + 'whale_far2', .8, .9)]
def tief2(a, b):
    return [(a + 4 + 14 * i, WA + f'clicks{1 + i % 3}', .5, 1.0) for i in range(3)]
def tief3(a, b):
    return [(a + 10, SP + 'whale_far5', .55, 1.3)]
def gesang(a, b):
    return [(a + 2, SP + 'whale_song1', 1.0, 1.0)]
def gesang2(a, b):
    return [(a + 2, SP + 'whale_song5', .9, 1.0)]
def arbeit(a, b):
    return [(t, SP + f'hammer_far{1 + i % 6}', .45, 1.0) for i, t in enumerate(range(a + 6, b, 26))]
def nichts(a, b):
    return []

# Datei oder Bild, von, bis (Ticks), Titel, Untertitel, Töne
S = [(Q['meer'] + '/film_wal_sprung.mp4', 56, 146, 'Wale', 'Fünf Arten ziehen durch die Ozeane', sprung),
     (Q['meer'] + '/film_wal_blas.mp4', 0, 56, 'Der Blas', 'Alle paar Minuten kommen sie zum Atmen hoch', blas),
     (Q['meer'] + '/film_wal_fluke.mp4', 10, 74, 'Abtauchen', 'Zuletzt hebt er die Fluke', fluke),
     (Q['meer'] + '/film_wal_rudel.mp4', 0, 72, 'Schwertwale', 'Sie jagen im Rudel und helfen einander', rudel),
     (Q['meer'] + '/film_wal_orca.mp4', 22, 84, '', '', orca),
     (Q['meer'] + '/film_wal_winken.mp4', 10, 92, 'Er winkt', 'Flosse und Fluke klatschen aufs Wasser, Boote schaukeln', winken),
     (Q['meer'] + '/film_wal_blau.mp4', 0, 66, 'Der Blauwal', '18 Blöcke lang, sein Blas fast zehn Blöcke hoch', blau),
     (Q['tief'] + '/film_tiefe_blauwal.mp4', 20, 104, 'Unter Wasser', '', tief1),
     (Q['tief'] + '/film_tiefe_pottwal.mp4', 24, 88, 'Der Pottwal', 'Man hört ihn klicken', tief2),
     (Q['tief'] + '/film_tiefe_narwal.mp4', 24, 88, 'Narwale', 'Sie brechen Atemlöcher ins Eis und kreuzen die Hörner', tief3),
     (Q['tief'] + '/film_tiefe_buckelwal.mp4', 40, 112, 'Der Gesang', 'Echte Aufnahmen, weit durchs Meer zu hören', gesang),
     (Q['tief'] + '/film_tiefe_gesang.mp4@2.6', 113, 139, '', '', gesang2),
     (Q['leu'] + '/film_alltag_reihe1.mp4', 4, 106, 'Die Leute in 3D', 'Bürger: jeder Beruf mit eigenen Kleidern, jeder mit eigenem Gesicht', nichts),
     (Q['leu'] + '/film_alltag_reihe2.mp4', 4, 166, 'Das Dorf', '17 Berufe, Männer und Frauen', nichts),
     (Q['leu'] + '/film_alltag_reihe3.mp4', 4, 106, 'Händler, Pilger, Priester', 'Auch wer durchs Land zieht, ist neu', nichts),
     (Q['nacht'] + '/film_alltag_blinzeln.mp4', 10, 82, 'Sie blinzeln', 'Auch deine Soldaten und die Krieger der Reiche', nichts),
     (Q['leu'] + '/film_alltag_platz.mp4', 30, 150, 'Sie leben', 'Sie reden mit den Händen, recken sich und grüßen dich', nichts),
     (Q['leu'] + '/film_alltag_arbeit.mp4', 0, 170, 'Jeder mit seinem Handgriff', 'Hämmern, hacken, Holz fällen, Glas blasen', arbeit),
     (Q['leu'] + '/film_alltag_taverne.mp4', 60, 200, 'Feierabend', 'Sie setzen sich auf Stühle und Bänke, trinken Ale und essen Brot', nichts),
     (Q['nacht'] + '/alltag_schlaf.jpg', 0, 70, 'Nacht', 'Sie schlafen in ihren Betten, ohne Hut und Waffen', None),
     (Q['leu'] + '/film_alltag_besonders.mp4', 120, 236, 'Aufruhr', 'Bei schlechter Stimmung greifen sie zum Werkzeug', nichts),
     (Q['leu'] + '/alltag_vampire.jpg', 0, 62, 'Im Vampirdorf', 'Nachts glühen ihre Augen', None),
     (Q['stadt'] + '/life_happy_village.jpg', 0, 62, '', '', None)]

def main(ziel):
    tmp = Path('/tmp/vs/film20'); tmp.mkdir(exist_ok=True)
    langsam = lambda f: float(f.split('@')[1]) if '@' in f else 1.0                       # (datei@2.5: zweieinhalbmal so langsam)
    gesamt = sum((b - a) / 20 * langsam(f) for f, a, b, *_ in S)
    spur = Spur(gesamt)
    anfang, teile, marken = 0.0, [], []
    for i, (f, a, b, t, u, cues) in enumerate(S):
        zeit = langsam(f); f = f.split('@')[0]
        if not Path(B + f).exists():
            print('fehlt', f); return
        dauer = (b - a) / 20 * zeit
        marken.append(anfang)
        for j, c in enumerate(cues(a, b) if cues else []):
            z, name, laut, hoch = c[:4]
            if laut <= 0 or not a - 3 <= z < b + 10: continue
            spur.setze(anfang + (z - a) / 20 * zeit, name, laut * .8, hoch, seite=((j * 37) % 7 - 3) * .06)
        im = Image.new('RGBA', (1280, 720), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
        if t:
            hoch = 190
            for y in range(hoch): d.line((0, 720 - hoch + y, 1280, 720 - hoch + y), fill=(8, 8, 12, int(205 * (y / hoch) ** 1.0)))
            d.text((48, 592), t, font=ImageFont.truetype(SCHRIFT.format('ExtraBold'), 54), fill=(255, 240, 214, 255))
            d.text((50, 656), u, font=ImageFont.truetype(SCHRIFT.format('Medium'), 28), fill=(226, 218, 206, 255))
        png = tmp / f't{i}.png'; im.save(png)
        aus = tmp / f'teil{i}.mp4'
        ende = min(4.2, dauer - .5)
        if f.endswith('.jpg'):
            n = int(dauer * 40)
            vor = 'crop=iw*0.84:ih*0.84:iw*0.08:ih*0.10,' if 'vampire' in f else 'crop=iw*0.94:ih*0.94:iw*0.03:ih*0.03,'
            bild = f"[0:v]{vor}scale=2560:1440,zoompan=z='1+0.05*on/{n}':x='iw/2-iw/zoom/2':y='ih/2-ih/zoom/2':d={n}:s=1280x720:fps=40,format=yuv420p[v];"
            ein = ['-i', B + f]
        else:
            weich = f",minterpolate=fps=40:mi_mode=blend" if zeit > 1 else ''
            bild = f"[0:v]trim=start_frame={a*2}:end_frame={b*2},setpts=N*{zeit}/40/TB{weich},fps=40,scale=1280:720,format=yuv420p[v];"
            ein = ['-i', B + f]
        fc = (bild + f"[1:v]format=rgba,fade=t=in:st=0.1:d=0.25:alpha=1,fade=t=out:st={ende}:d=0.4:alpha=1[t];"
              f"[v][t]overlay=0:0{'' if i == 0 else ',fade=t=in:st=0:d=0.2'},fade=t=out:st={dauer-.3}:d=0.3[o]")
        subprocess.run(['ffmpeg', '-v', 'error', '-y', *ein, '-loop', '1', '-t', str(dauer), '-i', str(png), '-filter_complex', fc, '-map', '[o]', '-t', str(dauer), '-r', '40',
                        '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '25', '-maxrate', '5600k', '-bufsize', '11200k', '-pix_fmt', 'yuv420p', str(aus)], check=True)
        teile.append(aus); anfang += dauer
    spur.raum(.06)
    ab = {(t or f'{i}'): marken[i] for i, (_, _, _, t, *_) in enumerate(S)}
    meer, land = ab['Unter Wasser'], ab['Die Leute in 3D']
    for t in range(0, int(meer) + 1, 30):
        spur.setze(t, 'ambient/loop/lapping', .30, dauer=min(30.0, meer - t + .4))
    spur.setze(0, 'ambient/loop/gulls_far', .22, dauer=meer)
    spur.setze(meer, 'ambient/loop/deep_water', .40, dauer=land - meer + .3)
    spur.setze(land, 'ambient/loop/birds_far', .22)
    spur.musik('music/urmeer', 0, land + .8, .26, ab=4.0, ein=1.2, aus=1.8)
    spur.musik('music/overworld_day', land + .2, gesamt, .24, ab=6.0, ein=1.2, aus=2.4)
    print('Ton', spur.schreibe(tmp / 'ton.wav'))
    (tmp / 'liste.txt').write_text(''.join(f"file '{p}'\n" for p in teile))
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(tmp / 'liste.txt'), '-i', str(tmp / 'ton.wav'), '-c:v', 'copy', '-c:a', 'aac', '-b:a', '160k',
                    '-shortest', '-movflags', '+faststart', ziel], check=True)
    print('fertig', ziel, f'{gesamt:.1f} s', Path(ziel).stat().st_size // 1000, 'kB', [round(m, 1) for m in marken])

if __name__ == '__main__':
    main(sys.argv[1])
