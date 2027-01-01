"""Java 2.0 Vorschau 19: der Film zum Aushungern – Lager vor der Burg, Nachschub, Ausfall, weiße Fahne, das Heer vor der eigenen Siedlung – und zu den eigenen Soldaten in 3D (40 Bilder je Sekunde, mit Ton)."""
import subprocess, sys
from pathlib import Path
sys.path.insert(0, '/home/claude/manu/tools/wesen'); sys.path.insert(0, '/tmp/vs'); sys.dont_write_bytecode = True
from ansehen import SCHRIFT
from filmton import *
from PIL import Image, ImageDraw, ImageFont
B = '/home/claude/werk/bilder_java/'
Q = dict(bel='cs5', aus='cr3', fen='cs5', ring='cw2', eig='cw2', rang='cw2', rau='cw2', ste='cv1')
for a in sys.argv[2:]:
    k, v = a.split('='); Q[k] = v
T = 'entity/troop/'; F = 'entity/folk/'; W = 'war/'; S_ = 'siege/'

def hiebe(ticks, laut=.8):
    c = []
    for i, t in enumerate(ticks):
        c += [(t - 3, T + f'swing{1 + i % 3}', .55 * laut, 1.0 + .05 * (i % 3 - 1)), (t, T + f'clash{1 + i % 4}', .85 * laut, 1.0 - .04 * (i % 3))]
        if i % 4 == 1: c += [(t + 1, F + f'soldier_hurt{1 + i % 2}', .5 * laut, .9 + .06 * (i % 4))]
    return c
def lager(a, b):
    return [(a + 3, T + 'horn_advance1', .5, .9)] + [(t, T + f'drum{1 + i % 4}', .4, 1.0) for i, t in enumerate(range(a + 10, b, 18))]
def zug(a, b):
    return [(t, T + f'chariot_roll{1 + i % 3}', .35, .8) for i, t in enumerate(range(a + 2, b, 30))] + [(a + 30, T + 'horn_scout1', .5, 1.0)]
def nacht(a, b):
    c = [(a + 2, T + 'horn_charge1', .8, 1.0), (a + 4, F + 'soldier_hurt1', .5, 1.0)]
    return c + hiebe(range(a + 14, b - 40, 11), .7) + [(b - 46, T + 'horn_retreat1', .7, 1.0)]
def fahne(a, b):
    return [(a + 6, T + 'horn_retreat1', .6, .8)]
def ring(a, b):
    return [(t, T + f'drum{1 + i % 4}', .5, .9) for i, t in enumerate(range(a + 4, b, 16))] + [(a + 20, T + 'horn_advance1', .5, .8)]
def gruss(a, b):
    return [(a + 5, T + 'swing1', .5, 1.1), (a + 20, T + 'swing2', .4, 1.0)]
def kampf(a, b):
    return [(a + 2, W + 'sturmlauf1', .4, 1.1)] + hiebe(range(a + 14, b, 6), .75)

def kampf2(a, b):
    return hiebe(range(a + 4, b, 7), .75)
def hiebe3(a, b):
    return [(a + 9, T + 'swing1', .6, .9), (a + 11, T + 'swing2', .5, 1.1), (a + 13, T + 'swing3', .5, 1.0)]
def sieger(a, b):
    return [(a + 6, F + 'soldier_hurt2', .3, .9)]

def ueberfall(a, b):
    return [(a + 2, W + 'sturmlauf1', .4, .9)] + hiebe(range(a + 18, b, 7), .8)
def gefangen(a, b):
    return [(a + 14, F + 'soldier_hurt1', .3, .8), (a + 116, 'ambient/spot/chain2', .7, 1.0), (a + 156, 'ambient/spot/chain4', .5, 1.0), (a + 190, 'ambient/spot/chain1', .45, 1.05), (a + 222, 'ambient/spot/chain5', .4, 1.0)]

# Datei oder Bild, von, bis (Ticks), Titel, Untertitel, Töne
S = [(Q['bel'] + '/film_belagerung.mp4', 0, 150, 'Burgen aushungern', 'Zwei Zelte, vier Soldaten, ein Feldherrentisch: Niemand kommt mehr hinein', lager),
     (Q['fen'] + '/fenster_belagerung_2.jpg', 0, 64, 'Die Vorräte schwinden', 'Wer hungert, kämpft schwächer. Einige laufen davon', None),
     (Q['bel'] + '/film_nachschub.mp4', 20, 130, 'Nachschub abfangen', 'Einmal am Tag will ein Wagen durch. Die Ladung gehört dir', zug),
     (Q['aus'] + '/film_ausfall_2.mp4', 0, 150, 'Ausfall in der Nacht', 'Sie schleichen in dein Lager und stecken die Zelte an', nacht),
     (Q['bel'] + '/film_fahne.mp4', 0, 120, 'Die weiße Fahne', 'Ist nichts mehr zu essen da, kommt ein Herold', fahne),
     (Q['fen'] + '/fenster_herold_0.jpg', 0, 72, 'Du entscheidest', 'Die Burg, Gold und Tribut oder keine Gnade', None),
     (Q['ring'] + '/film_ring.mp4', 0, 60, 'Sie belagern auch dich', 'Posten sperren alle Wege. Mauern und Häuser bleiben heil', ring),
     (Q['ring'] + '/film_ring.mp4', 114, 190, '', '', ring),
     (Q['ring'] + '/ring_lager.jpg', 0, 50, '', '', None),
     (Q['eig'] + '/film_gruss.mp4', 0, 48, 'Deine Soldaten in 3D', 'Eigene Gesichter, Helme und Waffen', gruss),
     (Q['rang'] + '/eigene_raenge_knight.jpg', 0, 70, 'Jeder Rang ist zu sehen', 'Schärpe, Orden, Schulterstücke, Lorbeerkranz', None),
     (Q['eig'] + '/film_eigene_kampf.mp4', 0, 57, 'Echte Hiebe', 'Sie holen aus, und getroffen wird, wenn die Klinge ankommt', kampf),
     (Q['eig'] + '/film_eigene_kampf.mp4', 155, 222, '', '', kampf2),
     (Q['rau'] + '/raeuber_banditen_0.jpg', 0, 62, 'Räuber und Piraten in 3D', 'Zusammengestohlen und geflickt: Jeder sieht anders aus', None),
     (Q['rau'] + '/raeuber_piraten_0.jpg', 0, 50, '', '', None),
     (Q['rau'] + '/raeuber_kapitaen_0.jpg', 0, 50, '', '', None),
     (Q['rau'] + '/raeuber_hauptleute_0.jpg', 0, 62, 'Neun Hauptleute', 'Jeder mit eigenem Gesicht', None),
     (Q['ste'] + '/steckbrief_4_steckbrief.jpg', 0, 56, 'Der Steckbrief zeigt ihn genau so', 'Gezeichnet mit Feder und Tinte', None),
     (Q['ste'] + '/steckbrief_6_hauptmann.jpg', 0, 50, '', '', None),
     (Q['rau'] + '/film_raeuber_hiebe.mp4', 2, 32, 'Eigene Hiebe', 'Axthiebe, Messerwürfe und ein Kopfstoß, wenn du zu nah stehst', hiebe3),
     (Q['rau'] + '/film_raeuber_sturm.mp4', 20, 86, 'Der Überfall', '', ueberfall),
     (Q['rau'] + '/film_raeuber_sturm.mp4', 156, 190, '', '', sieger),
     (Q['rau'] + '/film_ergibt.mp4', 4, 250, 'Gefangen', 'Er kniet nieder und geht in Eisen an der Kette', gefangen)]

def main(ziel):
    tmp = Path('/tmp/vs/film19c'); tmp.mkdir(exist_ok=True)
    gesamt = sum((b - a) / 20 for _, a, b, *_ in S)
    spur = Spur(gesamt)
    anfang, teile, marken = 0.0, [], []
    for i, (f, a, b, t, u, cues) in enumerate(S):
        if not Path(B + f).exists():
            print('fehlt', f); return
        dauer = (b - a) / 20
        marken.append(anfang)
        for j, c in enumerate(cues(a, b) if cues else []):
            z, name, laut, hoch = c[:4]
            if laut <= 0 or not a - 3 <= z < b + 10: continue
            spur.setze(anfang + (z - a) / 20, name, laut * .8, hoch, seite=((j * 37) % 7 - 3) * .06)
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
            vor = 'crop=iw*0.74:ih*0.74:iw*0.13:ih*0.185,' if 'fenster' in f else 'crop=iw*0.72:ih*0.72:iw*0.14:ih*0.2,' if 'raenge' in f else 'crop=iw*0.9:ih*0.9:iw*0.05:ih*0.04,' if 'raeuber_' in f else 'crop=iw*0.56:ih*0.56:iw*0.22:ih*0.14,' if 'steckbrief_4' in f else ''
            bild = f"[0:v]{vor}scale=2560:1440,zoompan=z='1+0.05*on/{n}':x='iw/2-iw/zoom/2':y='ih/2-ih/zoom/2':d={n}:s=1280x720:fps=40,format=yuv420p[v];"
            ein = ['-i', B + f]
        else:
            bild = f"[0:v]trim=start_frame={a*2}:end_frame={b*2},setpts=N/40/TB,fps=40,scale=1280:720,format=yuv420p[v];"
            ein = ['-i', B + f]
        fc = (bild + f"[1:v]format=rgba,fade=t=in:st=0.1:d=0.25:alpha=1,fade=t=out:st={ende}:d=0.4:alpha=1[t];"
              f"[v][t]overlay=0:0{'' if i == 0 else ',fade=t=in:st=0:d=0.2'},fade=t=out:st={dauer-.3}:d=0.3[o]")
        subprocess.run(['ffmpeg', '-v', 'error', '-y', *ein, '-loop', '1', '-t', str(dauer), '-i', str(png), '-filter_complex', fc, '-map', '[o]', '-t', str(dauer), '-r', '40',
                        '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '25', '-maxrate', '5600k', '-bufsize', '11200k', '-pix_fmt', 'yuv420p', str(aus)], check=True)
        teile.append(aus); anfang += dauer
    spur.raum(.10)
    spur.setze(0, lade('ambient/loop/birds_far'), .25)
    ab = {(t or f'{i}'): marken[i] for i, (_, _, _, t, *_) in enumerate(S)}
    spur.musik('music/battle_royal_1', 0, ab['Ausfall in der Nacht'] + .6, .20, ab=2.0, ein=1.2, aus=1.2)
    spur.musik('music/battle_warrior_1', ab['Ausfall in der Nacht'] + .4, ab['Die weiße Fahne'] + .8, .22, ab=1.0, ein=.5, aus=1.5)
    spur.musik('music/battle_royal_1', ab['Die weiße Fahne'] + .6, ab['Echte Hiebe'] + .6, .18, ab=34.0, ein=1.5, aus=1.2)
    spur.musik('music/battle_warrior_1', ab['Echte Hiebe'] + .3, ab['Räuber und Piraten in 3D'] + .5, .22, ab=14.0, ein=.6, aus=1.0)
    spur.musik('music/battle_royal_1', ab['Räuber und Piraten in 3D'] + .2, ab['Eigene Hiebe'] + .5, .19, ab=58.0, ein=.8, aus=1.0)
    spur.musik('music/battle_warrior_1', ab['Eigene Hiebe'] + .2, ab['Gefangen'] + .8, .22, ab=30.0, ein=.5, aus=1.5)
    spur.musik('music/battle_royal_1', ab['Gefangen'] + .5, gesamt, .17, ab=34.0, ein=1.0, aus=2.2)
    print('Ton', spur.schreibe(tmp / 'ton.wav'))
    (tmp / 'liste.txt').write_text(''.join(f"file '{p}'\n" for p in teile))
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(tmp / 'liste.txt'), '-i', str(tmp / 'ton.wav'), '-c:v', 'copy', '-c:a', 'aac', '-b:a', '160k',
                    '-shortest', '-movflags', '+faststart', ziel], check=True)
    print('fertig', ziel, f'{gesamt:.1f} s', Path(ziel).stat().st_size // 1000, 'kB', [round(m, 1) for m in marken])

if __name__ == '__main__':
    main(sys.argv[1])
