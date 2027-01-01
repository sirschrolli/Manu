"""Java 2.0 Vorschau 21: der Film zu den eroberten Burgen – Statthalter, Steuern, Burgmannen, Aufstand."""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
T = 'entity/troop/'; F = 'entity/folk/'; W = 'war/'
A, C = 'db3', 'db6'

def hiebe(ticks, laut=.8):
    c = []
    for i, t in enumerate(ticks):
        c += [(t - 3, T + f'swing{1 + i % 3}', .55 * laut, 1.0 + .05 * (i % 3 - 1)), (t, T + f'clash{1 + i % 4}', .85 * laut, 1.0 - .04 * (i % 3))]
        if i % 4 == 1: c += [(t + 1, F + f'soldier_hurt{1 + i % 2}', .5 * laut, .9 + .06 * (i % 4))]
    return c
def horn(a, b):
    return [(a + 4, T + 'horn_advance1', .5, .9)]
def aufstand(a, b):
    return [(a + 1, T + 'horn_charge1', .7, .9), (a + 3, W + 'sturmlauf1', .5, 1.05)] + hiebe(range(a + 12, b, 7), .8)
def gibt_auf(a, b):
    return [(26, F + 'soldier_hurt1', .35, 1.05), (47, F + 'soldier_hurt2', .35, .95)]

S = [(f'{A}/burg_wachen.jpg', 0, 62, 'Deine eroberte Burg', 'Ab jetzt gehört sie dir wirklich: Du kannst sie verwalten', horn),
     (f'{C}/burgfenster_bewerber.jpg#fenster', 0, 84, 'Setz einen Statthalter ein', 'Kaufmann, Ritter, Dorfälteste oder Baumeister: Jeder kann etwas anderes', None),
     (f'{A}/film_burg_vogt.mp4', 60, 118, 'Am Thron', 'Ein Klick auf den Statthalter öffnet das Burgfenster', None),
     (f'{C}/film_burg_vogt.mp4', 0, 50, '', '', None),
     (f'{C}/burgfenster_verwalten.jpg#fenster', 0, 96, 'Steuern, Kasse, Burgmannen', 'Hohe Steuern bringen Geld, aber die Stimmung sinkt. Ein Fest hilft', None),
     (f'{C}/film_burg_wache.mp4@1.4', 18, 66, 'Burgmannen', 'Sie halten Wache auf den Mauern', None),
     (f'{A}/film_burg_aufstand.mp4', 36, 176, 'Aufstand!', 'Ist die Stimmung schlecht, kommen sie mit Mistgabeln und Fackeln', aufstand),
     (f'{C}/film_burg_aufgeben.mp4', 14, 108, 'Bauern geben auf', 'Besiegte werfen ihr Werkzeug weg und gehen heim', gibt_auf),
     (f'{A}/burg_aufstand_thron.jpg', 0, 70, 'Am Thron wartet ihr Anführer', 'Besieg ihn und befreie deinen Statthalter', None),
     (f'{C}/burgfenster_aufstand.jpg#fenster', 0, 78, 'Oder gib nach', 'Geld für Brot und milde Steuern, dann ist Ruhe', None),
     (f'{C}/burgfenster_bewerber_5.jpg#fenster', 0, 74, 'Der alte Herrscher als Statthalter', 'Hast du ihn begnadigt, bewirbt er sich auch', None),
     (f'{C}/burgfenster_verrat.jpg#fenster', 0, 74, 'Aber hält er seinen Schwur?', 'Manche holen sich ihre Burg zurück', None)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film21', betten=[('ambient/loop/birds_far', .22, 0, 6), ('ambient/loop/crickets_night', .2, 6, None)],
         musik=[('music/battle_royal_1', .24, 2.0, 0, 6), ('music/battle_warrior_1', .26, 4.0, 6, 8), ('music/overworld_night', .26, 4.0, 8, None)])
