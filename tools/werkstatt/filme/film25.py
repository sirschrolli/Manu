"""Java 2.0 Vorschau 25: der Film zu Adelshäusern, Verschwörung und Attentätern."""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
T = 'entity/troop/'; V = 'entity/arena/ventor_crowd'
A, N = 'dg3', 'dg6'          # Adel, Nacht


def horn(a, b):
    return [(a + 4, T + 'horn_charge1', .40, 1.0)]
def herz(a, b):
    return [(a + 6, T + 'drum1', .35, .7), (a + 30, T + 'drum1', .35, .7), (a + 54, T + 'drum1', .4, .7)]
def alarm(a, b):
    return [(a + 2, T + 'horn_charge1', .55, 1.1), (a + 30, T + 'drum1', .5, .95), (a + 42, T + 'drum2', .45, .95), (a + 54, T + 'drum1', .5, .95), (a + 66, T + 'drum2', .45, .95)]


S = [(f'{A}/film_adel_leute.mp4', 0, 196, 'Adel und Verrat', 'Adelshäuser kommen an deinen Hof', horn),
     (f'{A}/fenster_adel_eid.jpg#fenster', 0, 104, 'Sie bieten dir ihre Treue an', 'Zehn Häuser, jedes mit eigenem Wappen und eigenen Soldaten', None),
     (f'{A}/film_adel_eid.mp4', 0, 120, 'Ein Knie, ein Eid', 'Ihre Soldaten gehören jetzt zu deinem Heer', None),
     (f'{A}/fenster_adel.jpg#fenster', 0, 110, 'Jedes Haus schickt dir etwas', 'Geld, Wild, Holz und Stein, Erfahrung oder Übung für dein Heer', None),
     (f'{A}/fenster_adel_wappen.jpg#fenster', 0, 104, 'Aber sie wollen auch etwas', 'Und oft haben sie Streit miteinander', None),
     (f'{A}/fenster_adel_wappen_antwort.jpg#fenster', 0, 96, 'Deine Antwort ändert ihre Treue', 'Wer sich ärgert, tuschelt bald in den Ecken', None),
     (f'{N}/film_verrat_treffen.mp4', 0, 232, 'Jemand will dich stürzen', 'Schleich dich nachts an und hör zu', herz),
     (f'{N}/fenster_verrat.jpg#fenster', 0, 124, 'Wer ist der Verräter?', 'Drei Hinweise, drei Verdächtige – klag den Richtigen an', None),
     (f'{N}/film_verrat_anschlag.mp4', 0, 390, 'Attentäter!', 'Deine Soldaten sehen sie kommen und schlagen Alarm', alarm)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film25', betten=[('ambient/loop/birds_far', .10, 0, 2)],
         musik=[('music/overworld_day', .26, 4.0, 0, 5), ('music/overworld_night', .34, 4.0, 6, 7), ('music/battle_warrior_1', .22, 0.0, 8, None)])
