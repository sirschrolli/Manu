"""Java 2.0 Vorschau 26: der Film zum Dorffest mit Tanz und Spielen."""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
T = 'entity/troop/'; V = 'entity/arena/ventor_crowd'
R, S_, H = 'dh6', 'dh4', 'dh5'          # Reigen, Spiele, Hufeisen
#: ein Schlag der Musik in Ticks; die Tänze sind alle gleich weit nach einem Schlag aufgenommen, also bleibt der Takt, wenn jede Tanzszene ganze Schläge dauert
SCHLAG = 60 / 104 * 20
beats = lambda n: round(n * SCHLAG * 2) / 2


def jubel(t, laut=.35):
    return lambda a, b: [(a + t, V + '1', laut, 1.05), (a + t + 3, 'mystik/miss_mystik_applause1', laut, 1.0)]
def lukas(a, b):
    return [(a + 101, 'forge/glutschmied_clang2', .55, .55), (a + 108, 'entity/shadow/soul_shepherd_bell1', .9, 1.5), (a + 112, V + '1', .45, 1.05), (a + 114, 'mystik/miss_mystik_applause1', .4, 1.0)]
def hufeisen(a, b):
    out = []
    for i, t in enumerate((21, 81, 141)):
        out += [(a + t + 1, 'item/minute_hand_jump1', .25, 1.2), (a + t + 16, f'forge/glutschmied_clang{1 + i}', .5, 1.5)]
    return out + [(a + 160, V + '2', .4, 1.05)]
def mampf(a, b):
    return [(a + 6 + i * 9, f'entity/beast/mimic_munch{1 + i % 2}', .22, 1.5 + .1 * (i % 3)) for i in range(int((b - a) / 9) - 1)]
def hopp(a, b):
    return [(a + 168, V + '1', .45, 1.05), (a + 171, 'mystik/miss_mystik_applause1', .4, 1.0)]
def feuer(a, b):
    return [(a + 19, 'entity/nether/flame_altar_ignite1', .7, 1.0), (a + 21, 'entity/dragon/breath_fire1', .35, 1.3), (a + 34, V + '2', .35, 1.05)]


S = [(f'{R}/film_fest_platz.mp4', 30, 150, 'Dorffest mit Tanz und Spielen', 'In jedem Dorf – und in deiner eigenen Siedlung', jubel(4, .22)),
     (f'{R}/film_fest_spielleute.mp4', 0, beats(8), 'Spielleute spielen auf', 'Flöte, Trommel und Fiedel', None),
     (f'{R}/film_fest_reigen.mp4', 0, beats(20), 'Reih dich ein!', 'Tänzer anklicken und mittanzen, Schleichen hört auf', None),
     (f'{R}/film_fest_mitte.mp4', 0, beats(12), 'Alle zur Mitte', 'Hand in Hand, genau im Takt der Musik', None),
     (f'{R}/film_fest_springt.mp4', 0, beats(10), 'Und jetzt springen!', 'Ringsum klatschen die Leute mit', jubel(70, .25)),
     (f'{S_}/film_fest_lukas.mp4', 0, 168, 'Hau den Lukas', 'Schlag zu, wenn das Licht ganz oben ist', lukas),
     (f'{H}/film_fest_hufeisen.mp4', 0, 188, 'Hufeisenwerfen', 'Drei Würfe auf den Pflock, ausholen wie beim Bogen', hufeisen),
     (f'{S_}/film_fest_sack.mp4', 0, 214, 'Sackhüpfen', 'Spring im richtigen Moment, auch gegen deine Freunde', hopp),
     (f'{S_}/film_fest_essen.mp4', 0, 128, 'Wettessen', 'Wer zuerst seinen Kuchenberg geschafft hat', mampf),
     (f'{S_}/film_fest_jongleur.mp4', 0, 92, 'Gaukler ziehen von Fest zu Fest', 'Ein Jongleur mit drei Bällen …', None),
     (f'{S_}/film_fest_feuer.mp4@1.6', 46, 112, '… und ein Feuerspeier', 'Wer gewinnt, bekommt Lebkuchenherz, Blumenkranz oder Hufeisen', feuer)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film26', crf=27, betten=[('ambient/loop/birds_far', .12, 0, None)], musik=[('fair/dance', .50, 8.6, 0, 5), ('fair/dance', .26, 43.4, 5, None)])
