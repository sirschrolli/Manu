"""Java 2.0 Vorschau 34: der Film zur Diebesgilde „Die Elstern“ – der Beutezug, die Feder, das Nest, der Zweikampf, der Bund.

    python3 film34.py ZIEL.mp4 [zug=di21 duell=di22 nest=di26 bund=di27 nah=di28]
"""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
Q = dict(zug='di21', duell='di22', nest='di26', bund='di27', nah='di28')
for a in sys.argv[2:]:
    k, v = a.split('=')
    Q[k] = v
T = 'entity/troop/'; F = 'entity/folk/'; M = 'magpie/'; V = 'ambient/spot/bird_magpie'


def f(q, name):
    return f'{Q[q]}/{name}.mp4'


def schleicht(a, b):
    return [(a + 20, 'ambient/spot/bird_raven2', .25, .9), (a + 62, M + 'klirren3', .12, .9)]


def truhe(a, b):
    return [(a + 2, M + 'klirren4', .3, 1.0), (a + 14, M + 'klirren2', .45, 1.05), (a + 26, M + 'muenze2', .5, .95), (a + 38, M + 'klirren1', .5, 1.0), (a + 50, M + 'klirren3', .45, 1.0)]


def sack(a, b):
    return [(a + 2, T + 'swing_heavy1', .25, .8), (a + 10, M + 'klirren1', .4, .85), (a + 30, M + 'klirren2', .25, .85)]


def erwischt(a, b):
    return [(26, F + 'soldier_hurt1', .35, 1.15), (29, M + 'pfiff1', .7, 1.0), (33, M + 'rauch1', .9, 1.0), (35, M + 'rauch2', .7, .95)]


def feder(a, b):
    return [(a + 1, M + 'feder1', .9, 1.0), (a + 34, M + 'feder2', .4, 1.1)]


def voegel(stellen, laut=.5):
    return lambda a, b: [(a + t, V + str(1 + i % 5), laut, 1.0 + .03 * (i % 3 - 1)) for i, t in enumerate(stellen)]


def horst(a, b):
    return voegel((6, 44))(a, b) + [(a + 20, M + 'klirren1', .25, 1.0), (a + 60, M + 'klirren3', .2, 1.1)]


def tor(a, b):
    return [(a + 8, M + 'gloeckchen1', .28, 1.0), (a + 46, M + 'gloeckchen3', .22, 1.05)]


def halle(a, b):
    return [(a + 16, M + 'klirren3', .22, 1.0), (a + 64, M + 'klirren1', .2, .95)]


def wuerfel(a, b):
    return [(a + 6, M + 'muenze1', .35, .8), (a + 24, M + 'klirren4', .25, .9)]


def messer(a, b):
    return [(a + 12, T + 'swing1', .5, 1.2), (a + 16, T + 'clash2', .25, .7)]


def schatz(a, b):
    return [(a + 6, M + 'klirren2', .35, .9), (a + 30, M + 'muenze2', .4, .9)]


def thron(a, b):
    return [(a + 20, M + 'muenze1', .6, 1.0), (a + 30, M + 'muenze2', .35, 1.2), (a + 84, M + 'muenze1', .5, 1.0)]


def hiebe(ticks, laut=1.0):
    c = []
    for i, t in enumerate(ticks):
        c += [(t - 2, T + f'swing{1 + i % 3}', .55 * laut, 1.1 + .05 * (i % 3 - 1)), (t, T + f'clash{1 + i % 4}', .7 * laut, 1.1 - .04 * (i % 3))]
    return c


def jubel(a, b):
    return [(a + 4, 'entity/arena/ventor_crowd1', .22, 1.0)]


def duell(a, b):
    return [(36, T + 'swing_heavy2', .6, 1.0)] + hiebe((49, 54)) + jubel(a, b)


def schwarm(a, b):
    return [(144, M + 'schwarm1', .95, 1.0), (162, T + 'swing2', .5, 1.15)] + hiebe((184, 191, 196)) + [(a + 2, V + '3', .5, 1.0)]


def duell2(a, b):
    return hiebe(range(a + 6, b - 6, 13), .9) + jubel(a, b)


def kniet(a, b):
    return [(a + 6, T + 'shields1', .4, 1.2), (a + 20, 'entity/arena/ventor_crowd2', .3, 1.0)]


def pfiff(a, b):
    return [(a + 1, M + 'pfiff2', .8, 1.0), (a + 8, M + 'rauch2', .3, 1.2)]


S = [(f('zug', 'film_schleicht'), 6, 96, 'Diebe in der Nacht', 'Sie haben es auf alles abgesehen, was glänzt', schleicht),
     (f('zug', 'film_truhe'), 66, 126, '', '', truhe),
     (f('zug', 'film_sack'), 78, 122, '', '', sack),
     (f('zug', 'film_erwischt'), 8, 76, 'Erwischt!', 'Schleich dich an und tipp einem auf die Schulter', erwischt),
     (f('bund', 'film_feder'), 0, 66, 'Ihre Feder kennt den Weg', 'Lass sie fliegen, und sie führt dich zu ihrem Nest', feder),
     (f('nest', 'film_baum'), 0, 84, 'Das Nest der Elstern', '', voegel((10, 38, 62))),
     (f('nest', 'film_horst'), 26, 100, '', '', horst),
     (f('nah', 'film_vogel'), 10, 60, '', '', voegel((8, 30), .8)),
     (f('nest', 'film_tor'), 24, 86, 'Bloß nichts anstoßen!', 'Nur wer sich duckt, kommt unter den Glöckchen durch', tor),
     (f('nest', 'film_halle'), 62, 168, 'Unter den Wurzeln', 'Die Halle der Diebe', halle),
     (f('nest', 'film_wuerfel'), 20, 66, '', '', wuerfel),
     (f('nest', 'film_messer'), 20, 62, '', '', messer),
     (f('nah', 'film_schlaeft'), 20, 64, '', '', None),
     (f('nest', 'film_hehler'), 20, 64, '', '', wuerfel),
     (f('nest', 'film_schatz'), 20, 80, '', '', schatz),
     (f('nest', 'film_thron'), 10, 120, 'Die Elster', 'Heuer sie an – oder fordere sie zum Zweikampf', thron),
     (f('duell', 'film_duell'), 34, 64, '', '', duell),
     (f('duell', 'film_duell'), 142, 206, 'Ihr Kniff', 'Sie zerfällt in einen Schwarm und steht woanders wieder auf', schwarm),
     (f('duell', 'film_duell2'), 100, 184, '', '', duell2),
     (f('duell', 'film_kniet'), 20, 88, 'Besiegt', '', kniet),
     (f('bund', 'film_kontakt'), 0, 34, 'Ein Pfiff genügt', 'Dann arbeiten sie heimlich für dich', pfiff),
     (f"{Q['bund']}/fenster_kontakt.jpg#fenster", 0, 100, '', '', None)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film34', crf=26, hell={0: 1.35, 1: 1.25, 2: 1.3, 3: 1.35, 4: 1.25, 9: 1.3, 10: 1.35, 11: 1.35, 12: 1.3, 13: 1.35, 14: 1.25, 15: 1.4, 16: 1.35, 17: 1.35, 18: 1.35, 19: 1.35, 20: 1.4},
         betten=[('ambient/loop/crickets_night', .16, 0, 4), ('ambient/loop/wind_leaves', .12, 4, 8), ('ambient/loop/nest_air', .10, 9, 19), ('ambient/loop/crickets_night', .14, 20, None)],
         musik=[('music/overworld_night', 1.0, 2.0, 0, 15, .8, 1.2), ('music/battle_dark_2', .8, 6.0, 16, 19, .3, 1.6), ('music/overworld_night', .9, 40.0, 20, None, .8, 2.0)])
