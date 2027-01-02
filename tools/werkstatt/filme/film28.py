"""Java 2.0 Vorschau 28: der Film zur Großen Krönung."""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
V = 'entity/arena/ventor_crowd'
SAAL, ZUG, NACHT, MANTEL = 'dk8', 'dk9', 'dk5', 'dk1'


def jubel(t, laut=.35):
    return lambda a, b: [(a + t, V + '1', laut, 1.05), (a + t + 3, 'mystik/miss_mystik_applause1', laut, 1.0)]


S = [(f'{SAAL}/film_krone_saal.mp4', 20, 84, 'Die Große Krönung', 'Setz dich mit deiner Krone auf den Thron, und es beginnt', None),
     (f'{SAAL}/film_krone_saal.mp4', 146, 226, 'Der Herold spricht', 'Über dich und was du geschafft hast', None),
     (f'{SAAL}/film_krone_saal.mp4', 372, 530, 'Der Page bringt die Krone', 'Leibwache, Adel und Gesandte stehen Spalier', None),
     (f'{SAAL}/film_krone_saal.mp4', 578, 704, 'Und dann bist du König', 'Alle knien', jubel(72, .3)),
     (f'{SAAL}/film_krone_saal.mp4', 768, 866, 'Ein Dach aus Schwertern', 'Darunter gehst du hinaus', None),
     (f'{ZUG}/film_krone_tor.mp4', 130, 220, 'Der Umzug', 'Vier Mann tragen den Himmel über dir', jubel(8, .25)),
     (f'{ZUG}/film_krone_zug.mp4', 50, 150, 'Der Umzug', 'Leibwache und Gäste folgen dir durch die Siedlung', None),
     (f'{ZUG}/film_krone_oben.mp4', 152, 246, 'Der Umzug', 'Von allen Seiten fliegen Blumen', None),
     (f'{ZUG}/film_krone_nah.mp4', 20, 90, 'Der Krönungsmantel', 'Mit Hermelin und Schleppe; du darfst ihn behalten', None),
     (f'{MANTEL}/film_mantel.mp4', 20, 90, 'Der Krönungsmantel', 'Er weht, fällt und schleift wie echter Stoff', None),
     (f'{ZUG}/film_krone_banner.mp4', 30, 110, 'Am Banner', 'Hier feiern alle mit dir', jubel(4, .35)),
     (f'{NACHT}/film_nacht_thema.mp4', 6, 130, 'Wenn es dunkel wird', 'Feuerwerk über deiner Siedlung', None),
     (f'{NACHT}/film_nacht_dicht.mp4', 10, 110, 'Feuerwerk', 'Im Takt der Musik', None),
     (f'{NACHT}/film_nacht_drache.mp4', 40, 250, 'Ein Drache aus Funken', 'Er fliegt eine Runde und wird zur Krone', None),
     (f'{NACHT}/film_nacht_krone.mp4', 0, 90, 'Deine Krone am Himmel', '', None),
     (f'{NACHT}/film_nacht_finale.mp4', 0, 130, 'Das Finale', '', jubel(70, .3))]

if __name__ == '__main__':
    # (die Nacht läuft genau auf ihrer Musik: Jede Szene beginnt an der Stelle des Stücks, an der sie aufgenommen ist)
    nacht = [(11, 150 + 6), (12, 540 + 10), (13, 800 + 40), (14, 1050), (15, 1226)]
    baue(sys.argv[1], S, 'film28', crf=27, musik=[('crown/rite', .62, 1.0, 0, 2), ('crown/rite', .62, 18.6, 2, 3), ('crown/rite', .66, 28.9, 3, 5), ('crown/march', .58, 0.0, 5, 11)]
         + [('crown/night', .62, t / 20, i, i + 1) for i, t in nacht])
