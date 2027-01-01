"""Java 2.0 Vorschau 22: der Film zu Orden, Ehrenmal und Triumphzug."""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
T = 'entity/troop/'; F = 'entity/folk/'; V = 'entity/arena/ventor_crowd'; K = 'mystik/miss_mystik_applause1'
O, Z, E = 'dd2', 'dd1', 'dd5'


def trommeln(a, b, laut=.5):
    return [(t, T + f'drum{1 + (i % 4)}', laut * (1.0 if i % 4 == 0 else .62), 1.0 + (.06 if i % 4 == 2 else 0)) for i, t in enumerate(range(a + 1, b, 5))]
def ehrung(a, b):
    return [(34, 'entity/folk/soldier_hurt1', 0.0, 1.0), (108, K, .5, 1.0), (126, V + '1', .55, 1.05)]
def strasse(a, b):
    return [(a + 2, T + 'horn_advance1', .55, 1.0), (a + 24, V + '1', .6, 1.0), (a + 110, V + '2', .6, 1.02)] + trommeln(a, b, .42)
def rand(a, b):
    return [(a + 8, V + '2', .6, .98)] + trommeln(a, b, .72)
def platz(a, b):
    return [(a + 4, V + '1', .55, 1.0), (a + 60, T + 'horn_scout1', .4, 1.05)] + trommeln(a, b, .5)
def feier(a, b):
    return [(a + 2, T + 'horn_advance2', .6, 1.0), (a + 8, V + '1', .8, 1.0), (a + 30, K, .7, 1.0)]
def feuerwerk(a, b):
    c = [(a + 4, V + '2', .7, 1.0), (a + 50, K, .6, 1.0)]
    return c


S = [(f'{O}/orden_verdient.jpg', 0, 66, 'Eine Heldentat', 'Wer dir das Leben rettet oder einen Hauptmann besiegt, hat einen Orden verdient', None),
     (f'{O}/film_orden.mp4', 14, 148, 'Zeichne deine Soldaten aus', 'Er kniet nieder, und seine Kameraden jubeln', ehrung),
     (f'{O}/orden_kette.jpg', 0, 84, 'Fünf Orden', 'Jeder macht ihn zäher, stärker und mutiger. Alle sehen die Kette', None),
     (f'{O}/film_ehrenmal.mp4@1.15', 0, 130, 'Das Ehrenmal', 'Ein neues Bauwerk für deine Siedlung', None),
     (f'{O}/ehrenmal_tafeln.jpg', 0, 84, 'Niemand wird vergessen', 'Auf den Tafeln stehen die Namen deiner Gefallenen', None),
     (f'{O}/fenster_gefallene.jpg#fenster', 0, 84, 'Das Buch der Gefallenen', 'Mit Rang, Orden, Tag und wie es geschah', None),
     (f'{O}/ehrenmal_nacht.jpg', 0, 60, 'Leg Blumen nieder', 'Dann kämpfen deine Leute an diesem Tag mutiger', None),
     (f'{Z}/film_triumph_strasse.mp4', 0, 168, 'Der Triumphzug', 'Nach einem Sieg feiert dich deine ganze Siedlung', strasse),
     (f'{Z}/film_triumph_rand.mp4', 26, 104, 'Banner und Trommeln voran', 'Deine Soldaten folgen dir in Zweierreihen', rand),
     (f'{Z}/film_triumph_platz.mp4', 8, 128, 'Einmal um den Platz', 'Die Leute laufen mit, klatschen und werfen Blumen', platz),
     (f'{E}/film_triumph_feier.mp4', 22, 108, 'Am Banner', 'Hier endet der Zug', feier),
     (f'{E}/film_triumph_feuerwerk.mp4', 0, 112, 'Ein Fest für alle', 'Danach sind Stadt und Heer tagelang guter Dinge', feuerwerk)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film22', betten=[('ambient/loop/birds_far', .22, 0, 6), ('ambient/loop/crickets_night', .22, 6, 7), ('ambient/loop/birds_far', .14, 7, 10)],
         musik=[('music/victory', .20, 0.0, 0, 3), ('music/overworld_night', .30, 6.0, 3, 7), ('music/battle_royal_1', .22, 2.0, 7, None)])
