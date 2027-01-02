"""hoerprobe.py AUS.mp4 STUECKE.json [STÜCK:SEKUNDE] – Hörprobe hochkant fürs Handy: oben Bilder des Ortes, unten ein Rundblick von oben, der zeigt, was gerade von wo
klingt (aus der Mitschrift [SPUR] des Laufs, client/sound/Trace), dazu der Ton, wie ihn das Spiel ausgibt. Mit STÜCK:SEKUNDE nur ein Einzelbild zum Ansehen.

Aufnehmen: TON=1 TONRATE=128 bash tools/werkstatt/java_cloud.sh NAME "klangreise_wald+strand"  (Orte: SoundscapeShowcase.STOPS, haus, wasserfall, echo, hoehle_…)
STUECKE.json: {"fett": Schriftdatei, "fein": Schriftdatei, "stuecke": [{"titel", "text", "ort": "wald", "log": ".../bds/NAME.java.log", "ton": ".../NAME/wald.opus",
  "bilder": ["….jpg"], "ab": 2.0, "bis": 14.6, "db": 9.8, "wechsel": [4.4], "namen": {"opening": "Regen durch die Tür"}}]}  (db: so, dass es auf etwa −19 LUFS kommt)"""
import json, math, re, subprocess, sys, tempfile
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageFont
aus, J = sys.argv[1], json.loads(Path(sys.argv[2]).read_text(encoding='utf8'))
NUR = sys.argv[3] if len(sys.argv) > 3 else None      # „STÜCK:SEKUNDE“: nur ein Einzelbild
W, H, FPS, BH = 1080, 1400, 25, 620
S = 2                                                  # Überabtastung des Rundblicks
CX, CY, R = 540, 1068, 256
F = lambda p, n: ImageFont.truetype(J[p], n)
TITEL, TEXT, NAME, KLEIN = F('fett', 62), F('fein', 35), F('fett', 33 * S), F('fein', 25 * S)
GRUND = (17, 19, 23)
FARBEN = {'tier': (255, 205, 96), 'natur': (150, 214, 160), 'wasser': (110, 182, 255), 'grusel': (255, 104, 92), 'echo': (205, 178, 255)}
NAMEN = [  # Anfang des Klangs → was es ist
    ('bird_blackbird', 'Amsel', 'tier'), ('bird_songthrush', 'Singdrossel', 'tier'), ('bird_robin', 'Rotkehlchen', 'tier'), ('bird_wren', 'Zaunkönig', 'tier'), ('bird_finch', 'Buchfink', 'tier'),
    ('bird_tit', 'Meise', 'tier'), ('bird_warbler', 'Zilpzalp', 'tier'), ('bird_blackcap', 'Mönchsgrasmücke', 'tier'), ('bird_whitethroat', 'Grasmücke', 'tier'), ('bird_reedbunting', 'Rohrammer', 'tier'),
    ('bird_starling', 'Stare', 'tier'), ('bird_pipit', 'Pieper', 'tier'), ('bird_cuckoo', 'Kuckuck', 'tier'), ('bird_dove', 'Taube', 'tier'), ('bird_quail', 'Wachtel', 'tier'), ('woodpecker', 'Specht', 'tier'),
    ('bird_greenwoodpecker', 'Grünspecht', 'tier'), ('bird_jay', 'Eichelhäher', 'tier'), ('bird_magpie', 'Elster', 'tier'), ('bird_crow', 'Krähe', 'tier'), ('bird_rooks', 'Saatkrähen', 'tier'), ('bird_raven', 'Rabe', 'tier'),
    ('bird_chough', 'Dohlen', 'tier'), ('bird_vulture', 'Geier', 'tier'), ('bird_gull', 'Möwe', 'tier'), ('gull', 'Möwe', 'tier'), ('bird_duck', 'Ente', 'tier'), ('bird_peacock', 'Pfau', 'tier'), ('bird_parrot', 'Papageien', 'tier'),
    ('bird_jungle', 'Urwaldvogel', 'tier'), ('bird_owl', 'Uhu', 'tier'), ('bird_goose', 'Gänse', 'tier'), ('bird_redstart', 'Rotschwanz', 'tier'), ('bird_', 'Vogel', 'tier'), ('cricket', 'Grille', 'tier'), ('grasshopper', 'Heuschrecke', 'tier'),
    ('cicada', 'Zikade', 'tier'), ('frog_deep', 'Kröte', 'tier'), ('frog', 'Frosch', 'tier'), ('fireflies', 'Glühwürmchen', 'tier'), ('wolf_howl', 'Wölfe', 'tier'), ('coyote', 'Kojoten', 'tier'), ('fox', 'Fuchs', 'tier'),
    ('squirrel', 'Eichhörnchen', 'tier'), ('lion', 'Löwe', 'tier'), ('hyena', 'Hyäne', 'tier'), ('elephant', 'Elefant', 'tier'), ('monkey', 'Affen', 'tier'), ('jaguar', 'Jaguar', 'tier'), ('snake_rattle', 'Klapperschlange', 'tier'),
    ('snake', 'Schlange', 'tier'), ('goat', 'Ziege', 'tier'), ('seal', 'Robben', 'tier'), ('dolphin', 'Delfine', 'tier'), ('turtle', 'Schildkröte', 'tier'), ('bee', 'Biene', 'tier'), ('bumblebee', 'Hummel', 'tier'), ('fly', 'Fliege', 'tier'),
    ('beetle', 'Käfer', 'tier'), ('wing', 'Flügelschlag', 'tier'), ('bat', 'Fledermaus', 'tier'), ('undergrowth', 'Rascheln im Gebüsch', 'natur'), ('leaves', 'Laub', 'natur'), ('grass', 'Gras', 'natur'), ('wood_creak', 'Knarrender Ast', 'natur'),
    ('twig', 'Knackender Zweig', 'natur'), ('snow_slide', 'Schnee rutscht', 'natur'), ('sand', 'Rieselnder Sand', 'natur'), ('desert', 'Dürres Gebüsch', 'natur'), ('pebbles', 'Steinchen', 'natur'), ('ice', 'Eis', 'natur'), ('tree_drip', 'Tropfen vom Baum', 'wasser'),
    ('water', 'Wasser', 'wasser'), ('fish', 'Fisch springt', 'wasser'), ('bubbles', 'Blasen', 'wasser'), ('bog', 'Moor', 'wasser'), ('surf', 'Brandung', 'wasser'), ('waterfall', 'Wasserfall', 'wasser'), ('river', 'Fluss', 'wasser'), ('stream', 'Bach', 'wasser'),
    ('lapping', 'Ufer', 'wasser'), ('opening', 'Regen durch die Tür', 'wasser'), ('window', 'dumpf durchs Fenster', 'wasser'), ('lava', 'Lava', 'grusel'), ('fire', 'Feuer', 'grusel'), ('thunder', 'Donner', 'natur'), ('dragon', 'Drache', 'grusel'), ('echo', 'Echo', 'echo'), ('step', 'Schritte', 'grusel'),
    ('cave_drip', 'Tropfen', 'wasser'), ('cave_trickle', 'Rinnsal', 'wasser'), ('cave_pebble', 'Steinchen', 'natur'), ('cave_wind', 'Luftzug', 'natur'), ('cave_sand', 'Rieselnder Sand', 'natur'), ('cave_ice', 'Eis', 'natur'), ('cave_frog', 'Frosch', 'tier'),
    ('cave_cricket', 'Höhlengrille', 'tier'), ('cave_rat', 'Ratte', 'tier'), ('cave_scuttle', 'Krabbeln', 'tier'), ('cave_knock', 'Klopfen im Fels', 'grusel'), ('cave_roar', 'Brüllen', 'grusel'), ('cave_growl', 'Knurren', 'grusel'), ('cave_whisper', 'Flüstern', 'grusel'),
    ('cave_collapse', 'Ein Gang stürzt ein', 'grusel'), ('cave_rockfall', 'Steinschlag', 'natur'), ('cave_breath', 'Atmen', 'grusel'), ('cave_wail', 'Klagen', 'grusel'), ('cave_strings', 'Etwas summt', 'grusel'), ('cave_bones', 'Knochen', 'grusel'), ('cave_bell', 'Glocke', 'grusel'), ('cave_wood', 'Altes Holz', 'natur'), ('cave_sea', 'Die See im Fels', 'wasser'), ('cave_wings', 'Flügel', 'tier'), ('cave_gurgle', 'Gurgeln', 'wasser'), ('cave_steps', 'Schritte', 'grusel'), ('cave_rumble', 'Grollen', 'grusel'), ('cave', 'Höhle', 'grusel'),
    # die anderen Welten und unter Wasser (seit 2.0 Vorschau 8)
    ('nether_scream', 'Schrei', 'grusel'), ('nether_crack', 'Der Fels reißt', 'natur'), ('nether_groan', 'Stöhnen', 'grusel'), ('ember_fall', 'Glut rieselt', 'natur'), ('chain', 'Ketten', 'natur'), ('hammer_far', 'Schmiedehammer', 'natur'),
    ('piglin_drum', 'Trommeln', 'grusel'), ('piglin_grunt', 'Grunzen', 'grusel'), ('soul_whisper', 'Seelen flüstern', 'grusel'), ('soul_wail', 'Seele klagt', 'grusel'), ('soul_voices', 'Stimmen', 'grusel'), ('basalt', 'Fels bröckelt', 'natur'),
    ('steam_vent', 'Dampf', 'natur'), ('lava_glug', 'Lava', 'grusel'), ('end_chatter', 'Enderman', 'grusel'), ('end_blink', 'Verschwindet', 'grusel'), ('end_call', 'Ruf', 'grusel'), ('void_fall', 'Brocken stürzt', 'natur'), ('void_pull', 'Sog der Leere', 'wasser'),
    ('purpur_chime', 'Purpur klingt', 'natur'), ('shulker_clack', 'Shulker', 'tier'), ('giant_step', 'Riesenschritt', 'grusel'), ('giant_breath', 'Riese atmet', 'grusel'), ('world_swell', 'Es zieht sich zusammen', 'grusel'), ('world_crack', 'Die Welt reißt', 'grusel'),
    ('world_tear', 'Riss', 'grusel'), ('reverse_song', 'Lied rückwärts', 'grusel'), ('shadow_call', 'Ruf', 'grusel'), ('shadow_owl', 'Schattenkauz', 'grusel'), ('shadow_raven', 'Schattenrabe', 'grusel'), ('warped_creak', 'Verzerrtes Holz', 'natur'),
    ('fae_choir', 'Fee singt', 'echo'), ('fae_bird', 'Feenvogel', 'tier'), ('fae_chime', 'Glöckchen', 'echo'), ('sparkle', 'Glitzern', 'echo'), ('plant_chime', 'Blume', 'echo'), ('mushroom_hum', 'Pilz', 'echo'), ('crystal_chime', 'Kristall', 'echo'),
    ('amethyst', 'Kristall', 'echo'), ('star_song', 'Sterne', 'echo'), ('void_song', 'Gesang', 'echo'), ('void_choir', 'Ferner Chor', 'echo'), ('rock_grind', 'Stein reibt', 'natur'), ('glitch_far', 'Es stottert', 'grusel'), ('zap', 'Funken', 'natur'),
    ('whale', 'Wal', 'tier'), ('fish_dart', 'Fischschwarm', 'tier'), ('dive_bubbles', 'Blasen', 'wasser'), ('swim_stroke', 'Schwimmzug', 'wasser'), ('pebble_roll', 'Kiesel', 'natur'), ('sub_creak', 'Der Druck knackt', 'grusel'), ('ruin_song', 'Gesang aus der Ruine', 'echo'),
    ('deep_giant', 'Etwas Großes', 'grusel'), ('reef', 'Riff knistert', 'natur'), ('boat_wash', 'Boot', 'natur'), ('boss_breath', 'Der Wächter atmet', 'grusel'), ('boss_heart', 'Sein Herz', 'grusel'), ('door_scratch', 'Kratzen an der Tür', 'grusel'),
    ('door_snort', 'Schnaufen nebenan', 'grusel'), ('dungeon_moan', 'Stöhnen', 'grusel'), ('pale_moss', 'Rascheln', 'natur'), ('mc.', 'Minecraft', 'natur'), ('clock', 'Uhrwerk', 'natur'),
    ('abyss_shards', 'Splitter', 'echo'), ('eyeblossom', 'Augenblüte', 'natur'), ('trap_hiss', 'Falle zischt', 'grusel'), ('trap_tick', 'Falle tickt', 'grusel')]

EIGEN = {}

def heisst(klang):
    k = klang if klang.startswith('mc.') else klang.split('.')[-1]
    if k in EIGEN:
        return EIGEN[k], 'wasser' if 'Regen' in EIGEN[k] else 'natur'
    for anfang, name, art in sorted(NAMEN, key=lambda n: -len(n[0])):
        if k.startswith(anfang):
            return name, art
    return k, 'natur'

class Spur:
    def __init__(self, datei, ort):
        z = [l.split('[SPUR] ')[1].split() for l in open(datei, encoding='utf8', errors='replace') if '[SPUR] ' in l]
        von = next(e for e in z if e[0] == 'von' and e[2] == ort)
        self.null = int(von[1]); t = lambda e: (int(e[1]) - self.null) / 1000.0
        self.blick = [(t(e), *map(float, e[2:6])) for e in z if e[0] == 'b']
        self.laute = [(t(e), e[2], *map(float, e[3:8])) for e in z if e[0] == '+']
        self.flug = [(t(e), e[2], *map(float, e[3:6]), e[6]) for e in z if e[0] == '~']
        self.stet = [(t(e), e[2], *map(float, e[3:7])) for e in z if e[0] == 'o']
        self.zeiten = np.array([b[0] for b in self.blick])
    def sicht(self, t):
        i = int(np.clip(np.searchsorted(self.zeiten, t), 1, len(self.blick) - 1)); a, b = self.blick[i - 1], self.blick[i]
        f = float(np.clip((t - a[0]) / max(1e-3, b[0] - a[0]), 0, 1))
        dreh = (b[4] - a[4] + 180) % 360 - 180
        return [a[k] + (b[k] - a[k]) * f for k in (1, 2, 3)] + [a[4] + dreh * f]
    def punkte(self, t):
        """(Name, Art, rechts, vorn, Entfernung, Alter, Stärke)"""
        ox, oy, oz, yaw = self.sicht(t); y = math.radians(yaw); aus = []
        def dazu(klang, x, yy, z, alter, stark):
            name, art = heisst(klang); dx, dz = x - ox, z - oz
            aus.append((name, art, dx * -math.cos(y) + dz * -math.sin(y), dx * -math.sin(y) + dz * math.cos(y), math.sqrt(dx * dx + dz * dz + (yy - oy) ** 2), alter, stark))
        fliegt = {}
        for e in self.flug:
            if e[0] <= t and t - e[0] < 0.18:
                fliegt[e[5]] = e
        starts = {}
        for e in self.flug:
            starts.setdefault(e[5], e[0])
        for k, e in fliegt.items():
            dazu(e[1], *e[2:5], t - starts[k], 1.0)
        steht = {}
        for e in self.stet:
            if e[0] <= t and t - e[0] < 0.9 and e[5] > 0.05:
                steht[(e[1], round(e[2] / 6), round(e[4] / 6))] = e
        beste = {}
        for e in steht.values():
            if e[1] not in beste or beste[e[1]][5] < e[5]:
                beste[e[1]] = e
        for e in beste.values():
            dazu(e[1], *e[2:5], -1, 0.55)
        for e in self.laute:
            dauer = 1.0 if 'drip' in e[1] else 0.7 if e[1] == 'step' else 1.5 if e[1] == 'echo' else 2.3
            if 0 <= t - e[0] < dauer and not any(f[1] == e[1] and abs(starts[f[5]] - e[0]) < 0.3 for f in self.flug if f[0] <= t + 0.2 and t - f[0] < 0.3):
                a = t - e[0]
                dazu(e[1], *e[2:5], a, min(1.0, (dauer - a) / 0.5))
        return aus

def grund():
    b = Image.new('RGB', (W * S, (H - BH) * S), GRUND); d = ImageDraw.Draw(b); cx, cy = CX * S, (CY - BH) * S
    d.ellipse([cx - R * S, cy - R * S, cx + R * S, cy + R * S], fill=(26, 29, 35), outline=(62, 68, 80), width=2 * S)
    for f in (0.36, 0.68):
        d.ellipse([cx - R * f * S, cy - R * f * S, cx + R * f * S, cy + R * f * S], outline=(44, 49, 58), width=S)
    # Blickfeld nach vorn
    keil = Image.new('RGBA', b.size, (0, 0, 0, 0)); ImageDraw.Draw(keil).pieslice([cx - R * S, cy - R * S, cx + R * S, cy + R * S], 235, 305, fill=(255, 255, 255, 16)); b.paste(keil, (0, 0), keil)
    d = ImageDraw.Draw(b)
    d.polygon([(cx, cy - 20 * S), (cx - 13 * S, cy + 13 * S), (cx, cy + 6 * S), (cx + 13 * S, cy + 13 * S)], fill=(240, 242, 246))
    d.text((W * S // 2, (H - BH - 22) * S), 'Die Zahl sagt, wie viele Blöcke es weg ist', font=KLEIN, fill=(110, 117, 130), anchor='mm')
    return b

BODEN = grund()

def mische(c, a):
    return tuple(round(GRUND[i] + (c[i] - GRUND[i]) * a) for i in range(3))

def rundblick(punkte):
    b = BODEN.copy(); d = ImageDraw.Draw(b); cx, cy = CX * S, (CY - BH) * S; belegt = []
    for name, art, rechts, vorn, weit, alter, stark in sorted(punkte, key=lambda p: -p[5]):
        flach = max(0.01, math.hypot(rechts, vorn)); r = R * min(0.93, weit / (weit + 13.0)); x = cx + rechts / flach * r * S; yy = cy - vorn / flach * r * S
        c = FARBEN[art]; g = 11 * S
        if alter >= 0:
            for w in (0.0, 0.55):
                a = (alter - w) / 0.9
                if 0 <= a < 1:
                    q = g + 46 * S * a; d.ellipse([x - q, yy - q, x + q, yy + q], outline=mische(c, (1 - a) * 0.8 * stark), width=3 * S)
        else:
            for q in (18, 27):
                d.ellipse([x - q * S, yy - q * S, x + q * S, yy + q * S], outline=mische(c, 0.35), width=2 * S)
        d.ellipse([x - g, yy - g, x + g, yy + g], fill=mische(c, max(0.25, stark)))
        text = name if name in ('Echo', 'Schritte') or 'Tür' in name or 'Fenster' in name else f'{name} · {max(1, round(weit))}'; breit = d.textlength(text, font=NAME); links = x > cx
        tx = x - g - 12 * S - breit if links and x - g - breit > 20 * S and x > cx + 90 * S and x + breit + 40 * S > W * S else x + g + 12 * S
        tx = max(16 * S, min(tx, W * S - breit - 16 * S)); ty = yy
        for _ in range(8):
            if all(abs(ty - o[1]) > 38 * S or tx > o[0] + o[2] or o[0] > tx + breit for o in belegt):
                break
            ty += 40 * S
        belegt.append((tx, ty, breit))
        d.text((tx, ty), text, font=NAME, fill=mische((255, 255, 255), max(0.3, stark)) if alter >= 0 else (206, 212, 222), anchor='lm')
    for text, x, yy in (('vorn', cx, cy - R * S - 20 * S), ('links', cx - (R + 62) * S, cy), ('rechts', cx + (R + 68) * S, cy)):
        if all(abs(yy - o[1]) > 34 * S or x - 60 * S > o[0] + o[2] or o[0] > x + 60 * S for o in belegt):
            d.text((x, yy), text, font=KLEIN, fill=(128, 135, 148), anchor='mm')
    return b.resize((W, H - BH), Image.BILINEAR)

def bilder(s):
    aus = []
    for p in s['bilder']:
        b = Image.open(p).convert('RGB'); hell = np.asarray(b.convert('L')).mean()
        if hell < 80:
            g = max(0.55, (hell / 80) ** 0.45); b = b.point([round(255 * (i / 255) ** g) for i in range(256)] * 3)
        f = max(W * 1.05 / b.width, BH * 1.05 / b.height); aus.append(b.resize((round(b.width * f), round(b.height * f)), Image.LANCZOS))
    return aus

def rahmen(s, spur, bs, t, n):
    k = len(bs); gr = [0.0] + (s.get('wechsel') or [n / k * j for j in range(1, k)]) + [n]; i = max(j for j in range(k) if t >= gr[j]); je = gr[i + 1] - gr[i]; teil = (t - gr[i]) / je
    def ausschnitt(j, teil):
        b = bs[j]; dx, dy = b.width - W, b.height - BH; x = round(dx * (0.5 + (teil - 0.5) * (0.9 if j % 2 else -0.9))); return b.crop((x, dy // 2, x + W, dy // 2 + BH))
    oben = ausschnitt(i, teil)
    rest = (1 - teil) * je
    if i + 1 < k and rest < 0.7:
        oben = Image.blend(oben, ausschnitt(i + 1, 0.0), 1 - rest / 0.7)
    f = Image.new('RGB', (W, H), GRUND); f.paste(oben, (0, 0)); f.paste(rundblick(spur.punkte(s['ab'] + t)), (0, BH))
    d = ImageDraw.Draw(f); d.text((48, BH + 66), s['titel'], font=TITEL, fill=(255, 255, 255), anchor='ls'); d.text((50, BH + 116), s['text'], font=TEXT, fill=(196, 203, 214), anchor='ls')
    hell = min(1.0, t / 0.4, (n - t) / 0.4)
    return f if hell >= 1 else Image.blend(Image.new('RGB', (W, H), GRUND), f, max(0.0, hell))

T = Path(tempfile.mkdtemp()); teile = []
for i, s in enumerate(J['stuecke']):
    if NUR and int(NUR.split(':')[0]) != i:
        continue
    EIGEN.clear(); EIGEN.update(s.get('namen', {}))
    spur = Spur(s['log'], s['ort']); bs = bilder(s); n = s['bis'] - s['ab']
    if NUR:
        rahmen(s, spur, bs, float(NUR.split(':')[1]), n).save(aus); break
    ziel = T / f'{i}.mp4'
    p = subprocess.Popen(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'rawvideo', '-pix_fmt', 'rgb24', '-s', f'{W}x{H}', '-r', str(FPS), '-i', '-', '-ss', f"{s['ab']:.2f}", '-t', f'{n:.2f}', '-i', s['ton'],
        '-filter_complex', f"[1:a]volume={s.get('db', 0)}dB,alimiter=limit=0.82:level=0,afade=in:st=0:d=0.4,afade=out:st={n - 0.6:.2f}:d=0.6[a]", '-map', '0:v', '-map', '[a]', '-c:v', 'libx264', '-preset', 'medium', '-crf', '24',
        '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '192k', '-ar', '44100', str(ziel)], stdin=subprocess.PIPE)
    for k in range(round(n * FPS)):
        p.stdin.write(rahmen(s, spur, bs, k / FPS, n).tobytes())
    p.stdin.close(); p.wait(); teile.append(ziel); print(s['titel'], f'{n:.1f} s', flush=True)
if teile:
    (T / 'l.txt').write_text(''.join(f"file '{p}'\n" for p in teile))
    subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(T / 'l.txt'), '-c', 'copy', '-movflags', '+faststart', aus], check=True)
    print(aus, round(Path(aus).stat().st_size / 1e6, 1), 'MB')
