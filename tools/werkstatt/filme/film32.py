"""Java 2.0 Vorschau 32: der Film zur Diplomatie – Gesandtschaft mit Prunktruhe, Geschenk im Thronsaal, das Mündel, Handelssperre und Schmuggler bei Nacht.

    python3 film32.py ZIEL.mp4 [zug=em14 geschenk=em15 muendel=em16 nacht=em17]
"""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
Q = dict(zug='em14', geschenk='em15', muendel='em16', nacht='em17')
for a in sys.argv[2:]:
    k, v = a.split('=')
    Q[k] = v


def f(q, name):
    return f'{Q[q]}/{name}.mp4'


S = [(f('zug', 'film_zug'), 0, 196, 'Eine Gesandtschaft kommt', 'Reiche, die dich mögen, schicken dir Gaben', None),
     (f('zug', 'film_wartet'), 0, 76, 'Sie warten auf dich', 'Klick den Gesandten an', None),
     (f"{Q['zug']}/fenster_gabe.jpg#fenster", 0, 62, '', '', None),
     (f('zug', 'film_truhe'), 0, 104, '', '', lambda a, b: [(a + 16, 'ambient/spot/crystal_chime4', .8, 1.0), (a + 26, 'ambient/spot/fae_chime1', .5, 1.1)]),
     (f('geschenk', 'film_geschenk'), 0, 118, 'Oder du beschenkst sie', 'Beim Gesandten im Thronsaal eines Reichs', None),
     (f"{Q['geschenk']}/fenster_gesandter.jpg#fenster", 0, 84, '', '', None),
     (f('muendel', 'film_kommt'), 46, 110, 'Ein Mündel an deinem Hof', 'Jemand aus der Familie des Herrschers lebt zehn Tage bei dir', None),
     (f('muendel', 'film_bummelt'), 64, 140, '', 'Solange greift sein Reich dich nicht an', None),
     (f"{Q['muendel']}/fenster_muendel.jpg#fenster", 0, 70, 'Jedes Mündel hat Wünsche', '', None),
     (f('muendel', 'film_wunsch'), 0, 110, '', '', None),
     (f('nacht', 'film_schleichen'), 0, 176, 'Handelssperre', 'Druck machen ohne Krieg – nachts kommen Schmuggler', lambda a, b: [(a + 24, 'ambient/spot/bird_owl2', .5, 1.0), (a + 120, 'ambient/spot/wood_creak3', .35, 1.0)]),
     (f('nacht', 'film_gestellt'), 0, 70, '„Halt! Was ist in der Kiste?“', '', None),
     (f"{Q['nacht']}/fenster_schmuggler.jpg#fenster", 0, 80, '', '', None),
     (f('nacht', 'film_davon'), 0, 34, '', '', None)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film32', crf=26, betten=[('ambient/loop/birds_far', .10, 0, 10), ('ambient/loop/crickets_night', .30, 10, None)], hell={4: 1.12, 10: 1.12, 11: 1.12, 13: 1.12},
         musik=[('fair/market', .84, 0.0, 0, 4, .6, 1.0), ('fair/ball', 1.0, 1.0, 4, 6, .8, 1.0), ('fair/market', .74, 30.0, 6, 10, .8, 1.2), ('music/overworld_night', 1.3, 4.0, 10, None, 1.0, 2.0)])
