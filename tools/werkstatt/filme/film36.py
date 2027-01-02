"""Java 2.0 Vorschau 36: der Film zu den Hängenden Gärten – die Stadt, Treppe und Grotte, Rosalinde pflanzt, das Herbarium, die Falter, Strauß und Krone, der Abend und die Nacht.

    python3 film36.py ZIEL.mp4 [stadt=… bau=… leben=… pflanzen=… fenster=… geschenk=…]
"""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
Q = dict(stadt='hg25', bau='hg23', leben='hg26', pflanzen='hg24', fenster='hg16', geschenk='hg27')
for a in sys.argv[2:]:
    k, v = a.split('=')
    Q[k] = v
G = 'gardens/'; A = 'ambient/spot/'


def f(q, name):
    return f'{Q[q]}/{name}.mp4'


def toene(*liste):
    """(Ticks nach dem Anfang der Aufnahme, Klang, Lautstärke, Tonhöhe)"""
    return lambda a, b: [t for t in liste if a - 4 <= t[0] <= b]


def voegel(a, b):
    namen = ('bird_blackbird2', 'bird_finch3', 'bird_blackcap1', 'bird_dove2', 'bird_cuckoo1')
    return [(a + 14 + 52 * i, A + namen[(a // 7 + i) % 5], .30, 1.0) for i in range(max(1, (b - a) // 52))]


S = [(f('stadt', 'film_stadt'), 4, 130, 'Hängende Gärten', 'Ein Wunder für deine Stadt', voegel),
     (f"{Q['stadt']}/wunder_gaerten.jpg#fenster", 0, 70, '', '', None),
     (f('bau', 'film_treppe'), 6, 146, 'Vier Terrassen voller Blumen und Wasser', '', voegel),
     (f('bau', 'film_grotte'), 6, 82, 'Neben dem Wasserfall geht es hinein', '', None),
     (f('bau', 'film_grotte'), 108, 178, 'Darunter liegt eine Grotte', '', None),
     (f"{Q['fenster']}/fenster_leer.jpg#fenster", 0, 84, 'Das ist Rosalinde', 'Sie sucht zwanzig seltene Blumen', None),
     (f('pflanzen', 'film_pflanzt'), 138, 258, 'Bring ihr eine mit', 'Dann pflanzt sie ein ganzes Beet davon', voegel),
     (f('pflanzen', 'film_pflanzt'), 342, 452, '', '', toene((344, G + 'giessen1', .7, 1.0), (401, G + 'erbluehen1', .9, 1.0))),
     (f"{Q['fenster']}/herbarium_halb.jpg#fenster", 0, 96, 'Ihr Herbarium', 'Hier steht, wer was gebracht hat und was noch fehlt', None),
     (f('pflanzen', 'film_pflanzt2'), 196, 356, 'Die seltensten wachsen weit weg', 'Im Feenreich, im Ende, im Reich der Leere', toene((222, G + 'giessen2', .6, 1.0), (264, G + 'giessen3', .6, 1.0), (311, G + 'erbluehen1', .9, 1.0))),
     (f('leben', 'film_falter'), 4, 156, 'Je mehr blüht, desto mehr Falter kommen', 'Und der Duft heilt langsam deine Wunden', voegel),
     (f('leben', 'film_giesst'), 4, 96, '', '', toene((8, G + 'giessen1', .6, 1.0), (52, G + 'giessen2', .6, 1.0))),
     (f('geschenk', 'film_strauss'), 2, 84, 'Jeden Tag ein Blumenstrauß', 'Da wird der strengste Gesandte weich', None),
     (f('geschenk', 'film_krone'), 6, 112, 'Alle zwanzig gefunden?', 'Dann bekommst du die Blütenkrone', voegel),
     (f('stadt', 'film_spaziergang'), 6, 170, 'Abends gehen deine Leute hier spazieren', '', voegel),
     (f('leben', 'film_nacht'), 4, 176, 'Und nachts kommen die Glühwürmchen', '', None),
     (f('leben', 'film_rund'), 10, 190, 'Hängende Gärten', 'Java 2.0 Vorschau 36', voegel)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film36', crf=26, hell={15: 1.5}, hart=(7, 11),
         betten=[('ambient/loop/birds_far', .22, 0, 3), ('ambient/loop/waterfall', .20, 2, 5), ('ambient/loop/stream', .22, 3, 5), ('ambient/loop/bees', .16, 6, 15), ('ambient/loop/stream', .12, 6, 15),
                 ('ambient/loop/crickets_night', .28, 15, 16), ('ambient/loop/birds_far', .20, 16, None)],
         musik=[('music/overworld_day', .9, 4.0, 0, 9, .8, 1.2), ('music/fae_realm', .8, 10.0, 9, 15, 1.0, 1.4), ('music/overworld_night', .8, 6.0, 15, 16, .8, 1.2), ('music/overworld_day', .9, 36.0, 16, None, .8, 2.5)])
