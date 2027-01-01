"""Java 2.0 Vorschau 27: der Film zum Jahrmarkt."""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
V = 'entity/arena/ventor_crowd'
A, B, C = 'di4', 'di5', 'di3'          # Buden, Gaukler und Zelt, Abend


def jubel(t, laut=.35):
    return lambda a, b: [(a + t, V + '1', laut, 1.05), (a + t + 3, 'mystik/miss_mystik_applause1', laut, 1.0)]
def feuer(a, b):
    return [(a + 8, 'entity/nether/flame_altar_ignite1', .6, 1.0), (a + 10, 'entity/dragon/breath_fire1', .3, 1.3), (a + 26, V + '2', .3, 1.05)]


S = [(f'{A}/film_markt_platz.mp4', 20, 130, 'Jahrmarkt', 'Am Tag nach Vollmond, in den Dörfern und bei dir zu Hause', jubel(6, .2)),
     (f'{A}/film_markt_sweets.mp4', 0, 56, 'Sechs Buden mit seltenen Waren', 'Der Zuckerbäcker', None),
     (f'{A}/film_markt_arms.mp4', 0, 56, 'Der Waffenhändler', 'Mit einem Meisterstück, das es nur heute gibt', None),
     (f'{A}/film_markt_maps.mp4', 0, 56, 'Karten und Kompasse', 'Zu Orten, die kaum einer kennt', None),
     (f'{A}/film_markt_animals.mp4', 0, 56, 'Zahme Tiere', 'Such dir eines aus …', None),
     (f'{A}/film_markt_hund.mp4', 0, 50, 'Zahme Tiere', '… und es folgt dir gleich nach Hause', None),
     (f'{B}/film_markt_zelt.mp4', 4, 90, 'Die Wahrsagerin', 'Sie sieht ferne Orte, die nächsten Tage und wer dir Böses will', None),
     (f'{B}/film_markt_puppen.mp4', 100, 200, 'Puppentheater', 'Ritter gegen Drache in drei Akten', None),
     (f'{B}/film_markt_puppen2.mp4', 74, 140, 'Puppentheater', 'Und am Ende klatschen alle', jubel(34, .35)),
     (f'{C}/film_markt_stelzen.mp4@2.2', 0, 27, 'Gaukler ziehen umher', 'Auf Stelzen mitten durch die Menge', None),
     (f'{B}/film_markt_fire_eater.mp4@1.3', 14, 62, 'Gaukler ziehen umher', 'Eine Münze in den Hut, und sie zeigen etwas', feuer),
     (f'{B}/film_markt_minstrel.mp4', 4, 64, 'Musik mit Drehleier', 'Zum Umherschlendern', None),
     (f'{C}/film_markt_abend.mp4', 30, 130, 'Bis es dunkel wird', 'Dann gehen die Laternen an', None)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film27', crf=27, betten=[('ambient/loop/birds_far', .10, 0, 11)], musik=[('fair/market', .50, 0.0, 0, None)])
