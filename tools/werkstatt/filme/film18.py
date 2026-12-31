"""Java 2.0 Vorschau 18: der Film zu den Kriegen der Reiche – Aufmarsch, Pfeilhagel, Sturm, Getümmel, Sieg, das Feld danach, Bote und Karte (40 Bilder je Sekunde, mit Ton)."""
import subprocess, sys
from pathlib import Path
sys.path.insert(0, '/home/claude/manu/tools/wesen'); sys.path.insert(0, '/tmp/vs'); sys.dont_write_bytecode = True
from ansehen import SCHRIFT
from filmton import *
from PIL import Image, ImageDraw, ImageFont
B = '/home/claude/werk/bilder_java/'
T = 'entity/troop/'; F = 'entity/folk/'; W = 'war/'; S_ = 'siege/'

def einmarsch(a, b):
    c = [(a + 2, T + 'horn_advance1', .5, 1.0), (a, T + 'drum_roll1', .35, 1.0)]
    c += [(t, W + f'marschtritt{1 + i % 3}', .8, 1.0) for i, t in enumerate(range(a, b, 30))]
    return c + [(t, T + f'drum{1 + i % 4}', .5, 1.0) for i, t in enumerate(range(a + 6, b, 14))]
def salven(a, b):
    return [(20, T + 'horn_advance1', .45, 1.1), (24, W + 'pfeilhagel1', 1.0, 1.0), (90, W + 'pfeilhagel2', 1.0, 1.0), (156, W + 'pfeilhagel1', .9, .95), (222, W + 'pfeilhagel2', .8, 1.0)] \
        + [(t, T + f'drum{1 + i % 4}', .45, 1.0) for i, t in enumerate(range(10, 230, 16))]
def sturm(a, b):
    c = [(228, T + 'horn_charge1', .9, 1.0), (232, W + 'sturmlauf1', 1.0, 1.0), (250, W + 'sturmlauf2', .8, 1.0), (274, W + 'zusammenprall1', 1.25, 1.0), (281, W + 'zusammenprall2', 1.0, .95)]
    return c + hiebe(range(286, 344, 6), .6)
def hiebe(ticks, laut=.8):
    c = []
    for i, t in enumerate(ticks):
        c += [(t - 3, T + f'swing{1 + i % 3}', .55 * laut, 1.0 + .05 * (i % 3 - 1)), (t, T + f'clash{1 + i % 4}', .85 * laut, 1.0 - .04 * (i % 3))]
        if i % 4 == 1: c += [(t + 1, F + f'soldier_hurt{1 + i % 2}', .5 * laut, .9 + .06 * (i % 4))]
    return c
def kampf(a, b):
    return [(a, W + 'zusammenprall2', .6, 1.05), (a + 40, W + 'schlacht_fern1', .5, 1.0)] + hiebe(range(a + 3, b, 5), .8)
def sieg(a, b):
    return hiebe(range(a + 2, a + 34, 7), .7) + [(30, F + 'soldier_death1', .8, .95), (38, T + 'horn_retreat1', .8, 1.0), (56, F + 'soldier_death2', .6, 1.05)]
def danach(a, b):
    return [(a + 4, 'ambient/loop/wind_soft' if False else W + 'schlacht_fern3', .12, .8)]

# Datei oder Bild, von, bis (Ticks), Titel, Untertitel, Töne
S = [('cp1/film_einmarsch.mp4', 30, 130, 'Reiche gegen Reiche', 'Zwei Heere treffen sich an ihrer Grenze. Du hörst sie schon von Weitem', einmarsch),
     ('cp1/film_schlacht.mp4', 14, 118, 'Pfeilhagel', 'Erst fliegen drei Salven über das Feld', salven),
     ('cp1/film_schlacht.mp4', 196, 300, 'Sturm', 'Dann rennen beide Reihen los', sturm),
     ('cp1/film_schlacht.mp4', 346, 438, 'Mitten im Getümmel', 'Dein erster Hieb entscheidet, auf welcher Seite du stehst', kampf),
     ('cp1/film_sieg.mp4', 0, 104, 'Sieg', 'Die einen laufen, die anderen jubeln. Die Grenze verschiebt sich', sieg),
     ('co2/film_danach.mp4', 16, 176, 'Das Schlachtfeld', 'Waffen, Schilde und Banner bleiben liegen. Krähen kommen, nachts auch Plünderer', danach),
     ('co2/feld_grab_eigene.jpg', 0, 60, 'Gräber mit Namen', 'Auch deine eigenen Soldaten bekommen eines. Nach Tagen wächst Gras darüber', None),
     ('co2/fenster_bote_0.jpg', 0, 76, 'Beide wollen dich kaufen', 'Boten bieten dir Gold, Frieden oder Land', None),
     ('cj4/fenster_karte.jpg', 0, 70, 'Karte der Reiche', 'Am Feldherrentisch: wem gerade was gehört', None)]

def main(ziel):
    tmp = Path('/tmp/vs/film18'); tmp.mkdir(exist_ok=True)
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
        hoch = 190
        for y in range(hoch): d.line((0, 720 - hoch + y, 1280, 720 - hoch + y), fill=(8, 8, 12, int(205 * (y / hoch) ** 1.0)))
        d.text((48, 592), t, font=ImageFont.truetype(SCHRIFT.format('ExtraBold'), 54), fill=(255, 240, 214, 255))
        d.text((50, 656), u, font=ImageFont.truetype(SCHRIFT.format('Medium'), 28), fill=(226, 218, 206, 255))
        png = tmp / f't{i}.png'; im.save(png)
        aus = tmp / f'teil{i}.mp4'
        ende = min(4.2, dauer - .5)
        if f.endswith('.jpg'):
            n = int(dauer * 40)
            vor = 'crop=iw*0.6:ih*0.6,' if 'fenster' in f else ''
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
    spur.setze(0, lade('ambient/loop/birds_far'), .28)
    spur.musik('music/battle_royal_1', 0, marken[2] + 1.2, .22, ab=2.0, ein=1.2, aus=1.2)
    spur.musik('music/battle_warrior_1', marken[2] + .8, marken[5] + 1.0, .24, ab=1.0, ein=.6, aus=2.5)
    spur.musik('music/battle_royal_1', marken[5] + .8, gesamt, .14, ab=40.0, ein=2.0, aus=2.0)
    print('Ton', spur.schreibe(tmp / 'ton.wav'))
    (tmp / 'liste.txt').write_text(''.join(f"file '{p}'\n" for p in teile))
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(tmp / 'liste.txt'), '-i', str(tmp / 'ton.wav'), '-c:v', 'copy', '-c:a', 'aac', '-b:a', '160k',
                    '-shortest', '-movflags', '+faststart', ziel], check=True)
    print('fertig', ziel, f'{gesamt:.1f} s', Path(ziel).stat().st_size // 1000, 'kB', [round(m, 1) for m in marken])

if __name__ == '__main__':
    main(sys.argv[1])
