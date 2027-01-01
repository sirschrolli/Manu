"""Java 2.0 Vorschau 23: der Film zu Flüchtlingen und Wiederaufbau."""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
T = 'entity/troop/'; V = 'entity/arena/ventor_crowd'; K = 'mystik/miss_mystik_applause1'
W, D = 'de2', 'de8'          # Flüchtlinge, Dorf
N = 'df3'                    # Aufbau und Fest mit freier Sicht
B = 'de4'                    # Bitte und Kinder


def horn(a, b):
    return [(a + 2, T + 'horn_charge1', .45, .96), (a + 40, T + 'drum1', .5, .9), (a + 52, T + 'drum2', .4, .9)]
def rauch(a, b):
    return [(a + 10, 'block/charred_crackle', 0.0, 1.0)]
def jubel(a, b):
    return [(a + 6, V + '1', .6, 1.0), (a + 44, K, .5, 1.0)]


S = [(f'{D}/film_dorf_vorher.mp4', 0, 56, 'Ein Dorf im Krieg', 'Nach einer verlorenen Schlacht zieht der Sieger durch ein Dorf', None),
     (f'{D}/film_dorf_ruine.mp4', 20, 176, 'Was übrig bleibt', 'Verkohlte Balken, Asche und ein paar Mauern', horn),
     (f'{D}/film_haus_ruine.mp4', 0, 100, 'Die Leute fliehen', 'Und sie suchen jemanden, der ihnen hilft', None),
     (f'{B}/film_flucht_weg.mp4', 0, 150, 'Sie kommen zu dir', 'Eltern, Kinder und alles, was sie tragen können', None),
     (f'{B}/film_flucht_bitte.mp4', 0, 124, 'Sie bitten um Aufnahme', 'Aufnehmen, verpflegen oder fortschicken: Du entscheidest', None),
     (f'{W}/fenster_flucht.jpg#fenster', 0, 84, 'Freie Betten? Dann bleiben sie', 'Und aus Dank erzählen sie dir, was sie vom Feind wissen', None),
     (f'{B}/film_flucht_kinder.mp4', 120, 240, 'Die Kinder spielen Fangen', 'Sie wohnen jetzt bei dir', None),
     (f'{D}/dorfaeltester.jpg', 0, 66, 'Oder du baust ihr Dorf wieder auf', 'Der Dorfälteste sagt dir, was fehlt', None),
     (f'{D}/fenster_dorf.jpg#fenster', 0, 84, 'Holz, Stein und Brot', 'Oder du bezahlst den Rest mit Münzen', None),
     (f'{N}/film_haus_aufbau.mp4', 20, 280, 'Haus für Haus', 'Die Zimmerleute bauen alles genau so auf, wie es war', None),
     (f'{N}/film_dorf_fest.mp4', 74, 236, 'Ein Fest für dich', 'Das Dorf vergisst dir das nie: weniger bezahlen, jeden Tag ein Geschenk', jubel)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film23', betten=[('ambient/loop/birds_far', .20, 0, 0), ('ambient/loop/birds_far', .22, 3, 9)],
         musik=[('music/overworld_night', .32, 4.0, 0, 5), ('music/victory', .20, 0.0, 5, None)])
