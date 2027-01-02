"""Java 2.0 Vorschau 24: der Film zu Audienz, Gericht und Herold."""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
T = 'entity/troop/'; V = 'entity/arena/ventor_crowd'; K = 'mystik/miss_mystik_applause1'
H, R = 'df7', 'df6'          # Hof, Herold


def jubel(a, b):
    return [(a + 4, V + '1', .45, 1.1)]
def fanfare(a, b):
    return [(a + 20, T + 'horn_charge1', .55, 1.18), (a + 52, T + 'horn_charge1', .45, 1.32)]
def menge(a, b):
    return [(a + 6, V + '1', .65, 1.0), (a + 44, K, .55, 1.0)]


S = [(f'{H}/hof_thron.jpg', 0, 60, 'Hof halten', 'Setz dich bei Tag auf deinen Thron', None),
     (f'{H}/film_hof_einzug.mp4', 20, 196, 'Und die Leute kommen', 'Jeden Tag andere, und jeder will etwas', None),
     (f'{H}/film_hof_verneigung.mp4', 0, 112, 'Man verbeugt sich', 'Oder winkt, wenn man noch klein ist', None),
     (f'{H}/fenster_hof.jpg#fenster', 0, 100, '27 verschiedene Bitten', 'Du entscheidest, was du antwortest', None),
     (f'{H}/fenster_hof_antwort.jpg#fenster', 0, 100, 'Jede Antwort hat Folgen', 'Manche zeigen sich erst am nächsten Tag', None),
     (f'{H}/film_hof_freude.mp4', 0, 130, 'Ritterin Mausebein', 'Die Stimmung in deiner Siedlung steigt', jubel),
     ('dg5/film_hof_spielmann.mp4', 0, 96, 'Auch seltsame Gäste sind dabei', 'Ein Spielmann zum Beispiel', None),
     (f'{H}/fenster_hof_spielmann.jpg#fenster', 0, 90, 'Siebzehn Strophen', '', None),
     (f'{H}/film_hof_gericht.mp4', 0, 128, 'Gericht halten', 'Zwei streiten sich, und du sollst urteilen', None),
     (f'{H}/fenster_gericht_zeuge.jpg#fenster', 0, 110, 'Drei Zeugen, zwei darfst du hören', 'Dann Geldbuße, Kerker, Gnade oder Freispruch', None),
     (f'{H}/fenster_gericht_urteil.jpg#fenster', 0, 96, 'Hattest du recht?', 'Das Volk merkt es sich und gibt dir einen Beinamen', None),
     ('dg1/film_herold_fanfare.mp4', 2, 86, 'Der Herold', 'Nach großen Taten kommt er auf den Platz', fanfare),
     (f'{R}/film_herold_rede.mp4', 0, 190, 'Er ruft aus, was du getan hast', 'In deiner Siedlung und in den Dörfern', None),
     (f'{R}/film_herold_jubel.mp4', 10, 190, 'Und alle laufen zusammen', 'Danach bezahlst du dort weniger', menge)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film24', betten=[('ambient/loop/birds_far', .14, 0, 0), ('ambient/loop/birds_far', .24, 11, 13)],
         musik=[('music/overworld_day', .30, 0.0, 0, 10), ('music/victory', .24, 0.0, 11, None)])
