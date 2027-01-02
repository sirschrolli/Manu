"""Baut aus einer Szenenliste einen Film (40 Bilder je Sekunde, mit Ton). Ab Vorschau 21 benutzen alle Filmpläne diese Datei.

Szene: (Datei, von, bis, Titel, Untertitel, Töne)
  Datei   Film (.mp4, zwei Bilder je Tick) oder Bild (.jpg); „datei.mp4@2.5“ läuft zweieinhalbmal so langsam, „bild.jpg#fenster“ rückt ein Fenster groß ins Bild
  von/bis in Ticks (20 = eine Sekunde)
  Töne    Funktion (von, bis) -> [(Tick, Klang, Lautstärke, Tonhöhe)] oder None
Betten: [(Klang, Lautstärke, von Szene, bis Szene)], Musik: [(Stück, Lautstärke, ab Sekunde im Stück, von Szene, bis Szene)]; Szenen werden über ihre Nummer angegeben (None = Ende)."""
import subprocess, sys
from pathlib import Path
sys.path.insert(0, '/home/claude/manu/tools/wesen'); sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from ansehen import SCHRIFT
from filmton import Spur
from PIL import Image, ImageDraw, ImageFont
B = '/home/claude/werk/bilder_java/'


def _titel(tmp, i, t, u):
    im = Image.new('RGBA', (1280, 720), (0, 0, 0, 0)); d = ImageDraw.Draw(im)
    if t:
        hoch = 190
        for y in range(hoch): d.line((0, 720 - hoch + y, 1280, 720 - hoch + y), fill=(8, 8, 12, int(205 * (y / hoch) ** 1.0)))
        d.text((48, 592), t, font=ImageFont.truetype(SCHRIFT.format('ExtraBold'), 54), fill=(255, 240, 214, 255))
        g = 28
        while u and ImageFont.truetype(SCHRIFT.format('Medium'), g).getlength(u) > 1180: g -= 1
        d.text((50, 656), u, font=ImageFont.truetype(SCHRIFT.format('Medium'), g), fill=(226, 218, 206, 255))
    png = tmp / f't{i}.png'; im.save(png)
    return png


def _ticks(pfad):
    """Wie viele Ticks ein aufgenommener Film hat (zwei Bilder je Tick)."""
    r = subprocess.run(['ffprobe', '-v', 'error', '-select_streams', 'v:0', '-count_packets', '-show_entries', 'stream=nb_read_packets', '-of', 'csv=p=0', str(pfad)], capture_output=True, text=True)
    return int(r.stdout.strip().strip(',') or 0) // 2


def _passend(szenen):
    """Kürzt Szenen, die länger sein sollen als ihr Film: Sonst bliebe am Ende das letzte Bild stehen."""
    out = []
    for s in szenen:
        f = s[0].split('@')[0].split('#')[0]
        if f.endswith('.mp4') and Path(B + f).exists():
            hat = _ticks(B + f)
            if s[2] > hat:
                print(f'  {f}: nur {hat} Ticks, nicht {s[2]}')
                s = (s[0], min(s[1], max(0, hat - 30)), hat, *s[3:])
        out.append(s)
    return out


def baue(ziel, szenen, name, betten=(), musik=(), crf=25, hell=1.0, hart=()):
    """``hell``: so viel heller (Gammawert; auf dem Handy wirken Innenräume sonst dunkel), auch je Szene: {Nummer: Wert}; ``hart``: Nummern der Szenen, die ohne Blende an die vorige anschließen."""
    heller = hell if isinstance(hell, dict) else None
    szenen = _passend(szenen)
    tmp = Path('/tmp/vs') / name; tmp.mkdir(exist_ok=True)
    langsam = lambda f: float(f.split('@')[1]) if '@' in f else 1.0
    nackt = lambda f: f.split('@')[0].split('#')[0]
    fehlt = [f for f, *_ in szenen if not Path(B + nackt(f)).exists()]
    if fehlt:
        print('fehlt', fehlt); return
    dauern = [(b - a) / 20 * langsam(f) for f, a, b, *_ in szenen]
    gesamt = sum(dauern); spur = Spur(gesamt)
    marken = [sum(dauern[:i]) for i in range(len(szenen) + 1)]
    teile = []
    for i, (roh, a, b, t, u, cues) in enumerate(szenen):
        zeit, f, dauer, anfang = langsam(roh), nackt(roh), dauern[i], marken[i]
        if heller is not None:
            hell = heller.get(i, 1.0)
        for j, c in enumerate(cues(a, b) if cues else []):
            z, klang, laut, hoch = c[:4]
            if laut <= 0 or not a - 3 <= z < b + 10: continue
            spur.setze(anfang + (z - a) / 20 * zeit, klang, laut * .8, hoch, seite=((j * 37) % 7 - 3) * .06)
        png = _titel(tmp, i, t, u); aus = tmp / f'teil{i}.mp4'; ende = min(4.2, dauer - .5)
        if f.endswith('.jpg'):
            n = int(dauer * 40)
            vor = '#fenster' in roh
            if vor:                                                                          # das Fenster groß, der Rest unscharf dahinter
                im = Image.open(B + f).convert('RGB'); w, h = im.size
                from PIL import ImageFilter, ImageEnhance
                hinten = ImageEnhance.Brightness(im.resize((2560, 1440)).filter(ImageFilter.GaussianBlur(18))).enhance(.55)
                k = (int(w * .245), int(h * .19), int(w * .755), int(h * .805))
                vorn = im.crop(k); m = min(2300 / vorn.width, (1060 if t else 1340) / vorn.height)
                vorn = vorn.resize((int(vorn.width * m), int(vorn.height * m)), Image.LANCZOS)
                hinten.paste(vorn, ((2560 - vorn.width) // 2, 50 if t else (1440 - vorn.height) // 2))
                bildpfad = tmp / f'b{i}.png'; hinten.save(bildpfad)
                bild = f"[0:v]zoompan=z='1+0.02*on/{n}':x='iw/2-iw/zoom/2':y='ih/2-ih/zoom/2':d={n}:s=1280x720:fps=40,format=yuv420p[v];"
                ein = ['-i', str(bildpfad)]
            else:
                bild = f"[0:v]crop=iw*0.94:ih*0.94:iw*0.03:ih*0.03,scale=2560:1440,zoompan=z='1+0.05*on/{n}':x='iw/2-iw/zoom/2':y='ih/2-ih/zoom/2':d={n}:s=1280x720:fps=40,format=yuv420p[v];"
                ein = ['-i', B + f]
        else:
            weich = ',minterpolate=fps=40:mi_mode=blend' if zeit > 1 else ''
            bild = f"[0:v]trim=start_frame={a * 2}:end_frame={b * 2},setpts=N*{zeit}/40/TB{weich},fps=40,scale=1280:720{f',eq=gamma={hell}:saturation={1 + (hell - 1) * .35:.3f}' if hell != 1.0 else ''},format=yuv420p[v];"
            ein = ['-i', B + f]
        fc = (bild + f"[1:v]format=rgba,fade=t=in:st=0.1:d=0.25:alpha=1,fade=t=out:st={ende}:d=0.4:alpha=1[t];"
              f"[v][t]overlay=0:0{'' if i == 0 or i in hart else ',fade=t=in:st=0:d=0.2'}{'' if i + 1 in hart else f',fade=t=out:st={dauer - .3}:d=0.3'}[o]")
        subprocess.run(['ffmpeg', '-v', 'error', '-y', *ein, '-loop', '1', '-t', str(dauer), '-i', str(png), '-filter_complex', fc, '-map', '[o]', '-t', str(dauer), '-r', '40',
                        '-c:v', 'libx264', '-preset', 'veryfast', '-crf', str(crf), '-maxrate', '5600k', '-bufsize', '11200k', '-pix_fmt', 'yuv420p', str(aus)], check=True)
        teile.append(aus)
    spur.raum(.06)
    bis = lambda s: gesamt if s is None else marken[s]
    for klang, laut, von, ende in betten:
        z = marken[von]
        while z < bis(ende) - .3:                                                            # (Betten laufen in Schleife weiter)
            from filmton import lade, R
            l = len(lade(klang)) / R
            spur.setze(z, klang, laut, dauer=min(l, bis(ende) - z + .3)); z += l
    for stueck, laut, ab, von, ende, *blende in musik:                                       # (dahinter auf Wunsch, wie lange sie ein- und ausgeblendet wird)
        ein, aus = blende or (1.2, 2.0)
        spur.musik(stueck, marken[von], min(gesamt, bis(ende) + aus * .3), laut, ab=ab, ein=ein, aus=aus)
    print('Ton', spur.schreibe(tmp / 'ton.wav'))
    (tmp / 'liste.txt').write_text(''.join(f"file '{p}'\n" for p in teile))
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(tmp / 'liste.txt'), '-i', str(tmp / 'ton.wav'), '-c:v', 'copy', '-c:a', 'aac', '-b:a', '160k',
                    '-shortest', '-movflags', '+faststart', ziel], check=True)
    print('fertig', ziel, f'{gesamt:.1f} s', Path(ziel).stat().st_size // 1000, 'kB', [round(m, 1) for m in marken])
