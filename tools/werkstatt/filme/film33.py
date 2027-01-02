"""Java 2.0 Vorschau 33: der Film zu „Reiche zerfallen“ – ein Reich wankt, beide Seiten werben, Schlacht vor der Burg, Einzug mit Bannerwelle.

    python3 film33.py ZIEL.mp4 [fenster=re11 schlacht=re4 einzug=re8]
"""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
Q = dict(fenster='re11', schlacht='re4', einzug='re8')
for a in sys.argv[2:]:
    k, v = a.split('=')
    Q[k] = v
T = 'entity/troop/'; F = 'entity/folk/'; W = 'war/'


def f(q, name):
    return f'{Q[q]}/{name}.mp4'


def hiebe(ticks, laut):
    c = []
    for i, t in enumerate(ticks):
        c += [(t - 3, T + f'swing{1 + i % 3}', .55 * laut, 1.0 + .05 * (i % 3 - 1)), (t, T + f'clash{1 + i % 4}', .85 * laut, 1.0 - .04 * (i % 3))]
        if i % 4 == 1:
            c.append((t + 1, F + f'soldier_hurt{1 + i % 2}', .5 * laut, .9 + .06 * (i % 4)))
    return c


def marsch(a, b):
    return [(a + 4, T + 'horn_advance1', .5, 1.0), (a + 2, T + 'drum_roll1', .3, 1.0)] + [(t, T + f'drum{1 + i % 4}', .42, 1.0) for i, t in enumerate(range(a + 8, b, 14))]


def kampf(a, b):
    return [(a, W + 'zusammenprall1', .9, 1.0), (a + 36, W + 'zusammenprall2', .6, .96), (a + 10, W + 'schlacht_fern1', .5, 1.0)] + hiebe(range(a + 3, b, 5), .7)


def sieg(a, b):
    return hiebe(range(a + 2, a + 30, 7), .5) + [(a + 14, T + 'horn_retreat1', .7, 1.0), (a + 30, F + 'soldier_death1', .5, .95)]


def einzug(a, b):
    return [(a + 1, T + 'horn_advance1', .7, 1.0), (a + 4, T + 'drum_roll2', .4, 1.0), (a + 26, T + 'shields1', .4, .9), (a + 176, T + 'horn_charge1', .7, 1.06)] \
        + [(t, T + f'drum{1 + i % 4}', .34, 1.0) for i, t in enumerate(range(a + 30, b, 16))]


def jubel(a, b):
    return [(a + 2, 'entity/arena/ventor_crowd1', .42, 1.0), (a + 40, 'entity/arena/ventor_crowd2', .36, 1.04)] + [(t, T + f'drum{1 + i % 4}', .4, 1.0) for i, t in enumerate(range(a, b, 12))]


def welle(a, b):
    return [(t, T + f'drum{1 + i % 4}', .26, 1.0) for i, t in enumerate(range(a, b - 40, 16))] + [(b - 30, 'entity/arena/ventor_crowd1', .2, .96)]


S = [(f"{Q['fenster']}/fenster_wankt.jpg#fenster", 0, 84, 'Ein Reich wankt', 'Missernte, Steuern, Niederlagen: Der Gesandte verrät, wie es steht', None),
     (f"{Q['fenster']}/fenster_anwaerter.jpg#fenster", 0, 100, 'Ein Anwärter will den Thron', 'Er schickt dir einen Boten …', None),
     (f"{Q['fenster']}/fenster_herrscher.jpg#fenster", 0, 84, '… und der Herrscher auch', 'Wem hilfst du?', None),
     (f('schlacht', 'film_aufmarsch'), 4, 124, 'Die Schlacht um den Thron', 'Direkt vor den Mauern der Burg', marsch),
     (f('schlacht', 'film_thronschlacht'), 236, 318, '', '', kampf),
     (f('schlacht', 'film_siegt'), 0, 92, '', '', sieg),
     (f('einzug', 'film_einzug'), 0, 206, 'Der Neue hält Einzug', 'Die alte Besatzung kniet, die Banner wechseln', einzug),
     (f('einzug', 'film_jubel'), 0, 74, '', '', jubel),
     (f('einzug', 'film_welle'), 22, 196, 'Ein neues Reich', 'Mit eigenem Namen und Wappen – und es vergisst nicht, wem du geholfen hast', welle)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film33', crf=26, betten=[('ambient/loop/birds_far', .08, 3, None)],
         musik=[('music/overworld_night', 1.1, 2.0, 0, 3, .6, 1.2), ('music/battle_warrior_1', .8, 4.0, 3, 6, .5, 1.4), ('music/victory', .8, 0.0, 6, None, .6, 2.2)])
