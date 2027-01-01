"""Java 2.0 Vorschau 31: der Film zum Hofball – Einzug, Schreittanz und Springtanz im Takt der Musik, Gespräche, der vergiftete Kelch, ein Streit.

    python3 film31.py ZIEL.mp4 [tanz=ba6 einzug=ba4 …] [film_schreiten=32.1 …]

Bei welchem Achtel jede Tanzaufnahme beginnt, steht im Protokoll der Aufnahme („film_… beginnt bei Achtel …“); danach richtet sich, ab welcher Sekunde die Musik einsetzt.
"""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
Q = dict(saal='ba6', einzug='ba7', gaeste='ba7', tanz='ba6', gastgeber='ba8', kelch='ba8', streit='ba8')
ACHTEL = dict(film_schreiten=32.0, film_drehen=64.0, film_verbeugen=240.0, film_springtanz=256.0, film_tausch=285.76, film_wirbel=315.52, film_schluss=352.72, film_gastgeber=96.0, film_mittanz=300.64)
for a in sys.argv[2:]:
    k, v = a.split('=')
    (ACHTEL if k in ACHTEL else Q).__setitem__(k, float(v) if k in ACHTEL else v)
BALL = 'fair/ball'
STIMME = 'entity/human_male/yes'


def tanz(q, name, bis, titel, unter=''):
    return (f'{Q[q]}/{name}.mp4', 0, bis, titel, unter, None)


S = [(f"{Q['saal']}/film_saal.mp4", 0, 104, 'Der Hofball', 'Heute Abend ist dein Thronsaal geschmückt', None),
     (f"{Q['einzug']}/film_einzug.mp4", 20, 270, 'Die Herrscher aller Reiche kommen zu dir', 'Der Herold ruft ihre Namen aus', None),
     (f"{Q['einzug']}/film_verneigt.mp4", 10, 130, 'Jeder in den Farben seines Reichs', '', None),
     tanz('tanz', 'film_schreiten', 228, 'Der Schreittanz', 'Schritt für Schritt zur Musik'),
     tanz('tanz', 'film_drehen', 112, ''),
     tanz('gastgeber', 'film_gastgeber', 150, 'Tanz selbst mit', 'Klick einen Gast an und bitte ihn zum Tanz'),
     tanz('tanz', 'film_verbeugen', 114, ''),
     tanz('tanz', 'film_springtanz', 130, 'Der Springtanz'),
     tanz('tanz', 'film_tausch', 106, ''),
     tanz('gastgeber', 'film_mittanz', 130, ''),
     tanz('tanz', 'film_wirbel', 106, ''),
     tanz('tanz', 'film_schluss', 232, ''),
     (f"{Q['gaeste']}/film_reden.mp4", 0, 110, 'Reden, loben, verhandeln', 'Jedes Reich merkt sich, wie du zu ihm bist', None),
     (f"{Q['gaeste']}/gespraech.jpg#fenster", 0, 90, '', '', None),
     (f"{Q['kelch']}/film_kelch.mp4", 0, 110, 'Dieser Mundschenk gehört nicht zu dir …', '', None),
     (f"{Q['kelch']}/film_gefasst.mp4", 0, 110, '„Trink du zuerst!“', '', None),
     (f"{Q['streit']}/film_streit.mp4", 0, 130, 'Zwei Herrscher, ein Streit', 'Du hast das letzte Wort', None),
     (f"{Q['streit']}/film_versoehnt.mp4", 0, 80, '', '', None)]
TAENZE = [i for i, s in enumerate(S) if s[0].split('/')[1][:-4] in ACHTEL]
MUSIK = [(BALL, .8, ACHTEL[S[i][0].split('/')[1][:-4]] * 60 / 168, i, i + 1) for i in TAENZE] + [(BALL, .34, 0.0, 0, 3), (BALL, .30, 64 * 60 / 168, len(S) - 6, None)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film31', crf=25, musik=MUSIK)
