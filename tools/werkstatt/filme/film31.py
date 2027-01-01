"""Java 2.0 Vorschau 31: der Film zum Hofball – Einzug, Schreittanz und Springtanz im Takt der Musik, Gespräche, der vergiftete Kelch, ein Streit.

    python3 film31.py ZIEL.mp4 [tanz=ba6 einzug=ba4 …] [film_schreiten=32.1 …]

Bei welchem Achtel jede Tanzaufnahme beginnt, steht im Protokoll der Aufnahme („film_… beginnt bei Achtel …“); danach richtet sich, ab welcher Sekunde die Musik einsetzt.
"""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
Q = dict(saal='ba9', einzug='ba10', gaeste='ba10', tanz='ba9', gastgeber='ba12', mittanz='ba11', kelch='ba11', streit='ba11')
ACHTEL = dict(film_schreiten=31.92, film_drehen=64.12, film_springtanz=255.78, film_tausch=285.88, film_wirbel=315.28, film_schluss=352.66, film_gastgeber=95.90, film_mittanz=300.72)
for a in sys.argv[2:]:
    k, v = a.split('=')
    (ACHTEL if k in ACHTEL else Q).__setitem__(k, float(v) if k in ACHTEL else v)
BALL = 'fair/ball'


def tanz(q, name, bis, titel, unter=''):
    return (f'{Q[q]}/{name}.mp4', 0, bis, titel, unter, None)


# (die Tanzszenen schließen in der Musik aneinander an: 228 Ticks sind 32 Achtel, 106 zwei Takte des Springtanzes)
S = [(f"{Q['saal']}/film_saal.mp4", 0, 96, 'Der Hofball', 'Heute Abend ist dein Thronsaal geschmückt', None),
     (f"{Q['einzug']}/film_einzug.mp4", 96, 326, 'Die Herrscher aller Reiche kommen zu dir', 'Der Herold ruft ihre Namen aus',
      lambda a, b: [(a + 6, 'entity/troop/horn_advance1', .5, 1.12), (a + 60, 'entity/folk/human_male_yes1', .35, .95), (a + 160, 'entity/folk/human_male_yes2', .35, .95)]),
     (f"{Q['einzug']}/film_verneigt.mp4", 96, 198, 'Jeder in den Farben seines Reichs', '', None),
     tanz('tanz', 'film_schreiten', 228, 'Der Schreittanz', 'Schritt für Schritt im Takt der Musik'),
     tanz('tanz', 'film_drehen', 114, ''),
     tanz('tanz', 'film_springtanz', 106, 'Der Springtanz'),
     tanz('tanz', 'film_tausch', 106, ''),
     tanz('mittanz', 'film_mittanz', 106, 'Tanz selbst mit', 'Klick einen Gast an und bitte ihn zum Tanz'),
     tanz('tanz', 'film_wirbel', 106, ''),
     (f"{Q['tanz']}/film_schluss.mp4", 0, 232, '', '', lambda a, b: [(178, 'mystik/miss_mystik_applause1', .9, 1.0)]),
     (f"{Q['gaeste']}/film_reden.mp4", 0, 120, 'Reden, loben, verhandeln', 'Jedes Reich merkt sich, wie du zu ihm bist', None),
     (f"{Q['gaeste']}/gespraech.jpg#fenster", 0, 80, '', '', None),
     (f"{Q['kelch']}/film_kelch.mp4", 0, 110, 'Dieser Mundschenk gehört nicht zu dir …', '', None),
     (f"{Q['kelch']}/film_gefasst.mp4", 0, 84, '„Trink du zuerst!“', '', None),
     (f"{Q['streit']}/film_streit.mp4", 0, 130, 'Zwei Herrscher, ein Streit', 'Alle schauen zu, und du hast das letzte Wort', None),
     (f"{Q['streit']}/film_versoehnt.mp4", 0, 80, '', '', None)]
TAENZE = [i for i, s in enumerate(S) if s[0].split('/')[1][:-4] in ACHTEL]
MUSIK = [(BALL, 1.7, ACHTEL[S[i][0].split('/')[1][:-4]] * 60 / 168, i, i + 1, .05, .12) for i in TAENZE[:-1]] + [(BALL, 1.7, ACHTEL['film_schluss'] * 60 / 168, TAENZE[-1], TAENZE[-1] + 1, .05, 1.6),
         (BALL, .75, 4 * 60 / 168, 0, 3, .8, .25), (BALL, .55, 128 * 60 / 168, TAENZE[-1] + 1, None, 1.0, 2.5)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film31', crf=25, musik=MUSIK, hell=1.16, hart=TAENZE[1:])
