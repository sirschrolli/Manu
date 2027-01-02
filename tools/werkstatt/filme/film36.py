"""Java 2.0 Vorschau 36: der Film zu den Hängenden Gärten – die Stadt, Treppe und Grotte, Rosalinde pflanzt, das Herbarium, die Falter, Strauß und Krone, der Abend und die Nacht.

    python3 film36.py ZIEL.mp4 [stadt=… bau=… leben=… pflanzen=… fenster=… geschenk=…]
"""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
Q = dict(stadt='hg10', bau='hg3', leben='hg6', pflanzen='hg7', fenster='hg8', geschenk='hg12')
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
     (f"{Q['fenster']}/wunder_gaerten.jpg#fenster", 0, 70, '', '', None),
     (f('bau', 'film_treppe'), 6, 146, 'Vier Terrassen voller Blumen und Wasser', '', voegel),
     (f('bau', 'film_grotte'), 10, 166, 'Und hinter dem Wasserfall eine Grotte', '', None),
     (f"{Q['fenster']}/fenster_leer.jpg#fenster", 0, 84, 'Das ist Rosalinde', 'Sie sucht zwanzig seltene Blumen', None),
     (f('pflanzen', 'film_pflanzt'), 130, 250, 'Bring ihr eine mit', 'Dann pflanzt sie ein ganzes Beet davon',
      toene((159, 'entity/troop/swing1', .0, 1.0), (430, G + 'erbluehen1', .9, 1.0))),
     (f('pflanzen', 'film_pflanzt'), 372, 466, '', '', toene((374, G + 'giessen1', .7, 1.0), (424, G + 'erbluehen1', .9, 1.0))),
     (f"{Q['fenster']}/herbarium_halb.jpg#fenster", 0, 96, 'Ihr Herbarium', 'Hier steht, wer was gebracht hat und was noch fehlt', None),
     (f('pflanzen', 'film_pflanzt2'), 190, 376, 'Die seltensten wachsen weit weg', 'Im Feenreich, im Ende, im Reich der Leere', toene((262, G + 'giessen2', .6, 1.0), (306, G + 'giessen3', .6, 1.0), (343, G + 'erbluehen1', .9, 1.0))),
     (f('leben', 'film_falter'), 4, 156, 'Je mehr blüht, desto mehr Falter kommen', 'Und der Duft heilt langsam deine Wunden', voegel),
     (f('leben', 'film_giesst'), 4, 96, '', '', toene((8, G + 'giessen1', .6, 1.0), (52, G + 'giessen2', .6, 1.0))),
     (f('geschenk', 'film_strauss'), 2, 84, 'Jeden Tag ein Blumenstrauß', 'Da wird der strengste Gesandte weich', None),
     (f('geschenk', 'film_krone'), 6, 112, 'Alle zwanzig gefunden?', 'Dann bekommst du die Blütenkrone', voegel),
     (f('stadt', 'film_spaziergang'), 6, 170, 'Abends gehen deine Leute hier spazieren', '', voegel),
     (f('leben', 'film_nacht'), 4, 176, 'Und nachts kommen die Glühwürmchen', '', None),
     (f('leben', 'film_rund'), 10, 190, 'Hängende Gärten', 'Java 2.0 Vorschau 36', voegel)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film36', crf=26, hell={14: 1.5}, hart=(6, 10),
         betten=[('ambient/loop/birds_far', .22, 0, 2), ('ambient/loop/waterfall', .20, 2, 3), ('ambient/loop/stream', .22, 3, 3), ('ambient/loop/bees', .16, 5, 13), ('ambient/loop/stream', .12, 5, 13),
                 ('ambient/loop/crickets_night', .28, 14, 14), ('ambient/loop/birds_far', .20, 15, None)],
         musik=[('music/overworld_day', .9, 4.0, 0, 7, .8, 1.2), ('music/fae_realm', .8, 10.0, 8, 13, 1.0, 1.4), ('music/overworld_night', .8, 6.0, 14, 14, .8, 1.2), ('music/overworld_day', .9, 60.0, 15, None, .8, 2.5)])
