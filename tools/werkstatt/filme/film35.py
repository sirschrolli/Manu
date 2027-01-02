"""Java 2.0 Vorschau 35: der Film zur Großen Arena – die Stadt, der Einzug, die neun Kämpfer, die Menge, die Hatz, die Nacht, der Sieg.

    python3 film35.py ZIEL.mp4 [stadt=ar32 duell=ar29 eins=ar34 zwei=ar36 volk=ar25 sicht=ar27 hatz=ar30 nacht=ar33 fenster=ar35]
"""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
Q = dict(stadt='ar39', duell='ar29', eins='ar34', netz='ar23', zwei='ar36', volk='ar25', sicht='ar27', hatz='ar38', nacht='ar33', fenster='ar40')
for a in sys.argv[2:]:
    k, v = a.split('=')
    Q[k] = v
T = 'entity/troop/'; G = 'games/'; S_ = 'siege/'; M = 'magpie/'


def f(q, name):
    return f'{Q[q]}/{name}.mp4'


def toene(*liste):
    """(Ticks nach dem Anfang der Aufnahme, Klang, Lautstärke, Tonhöhe)"""
    return lambda a, b: [t for t in liste if a - 4 <= t[0] <= b]


def hiebe(ticks, laut=.8):
    c = []
    for i, t in enumerate(ticks):
        c += [(t - 3, T + f'swing{1 + i % 3}', .45 * laut, 1.05 + .05 * (i % 3 - 1)), (t, T + f'clash{1 + i % 4}', .6 * laut, 1.1 - .04 * (i % 3))]
    return c


einzug = toene((12, G + 'gemurmel1', .5, 1.0), (88, G + 'gitter_zu1', .7, 1.0), (88, G + 'jubel1', .6, 1.0))
gegner = toene((21, G + 'gitter1', .7, 1.0), (44, G + 'staunen1', .35, 1.0), (104, G + 'jubel2', .75, 1.0), (106, 'ambient/spot/lion_far2', .6, 1.1))
baecker = toene((11, M + 'rauch2', .8, .8), (13, M + 'rauch1', .6, .75), (16, G + 'staunen2', .35, 1.05), (38, G + 'klatschen1', .4, 1.0))
kessel = toene((6, T + 'clash3', .3, 1.5), (12, T + 'clash3', .32, 1.5), (18, T + 'clash3', .34, 1.55), (26, G + 'gong1', .8, 1.55), (26, T + 'clash1', .6, .6), (30, G + 'staunen1', .4, 1.0))
netz = toene((8, T + 'swing1', .3, .7), (18, T + 'swing2', .3, .7), (29, T + 'swing_heavy2', .6, .8), (35, 'entity/arena/gladiator_net_snare1', .8, 1.0), (40, G + 'klatschen2', .4, 1.0))
fuchs = toene((5, T + 'swing1', .35, 1.3), (14, T + 'swing2', .35, 1.35), (23, T + 'swing3', .35, 1.3), (34, T + 'swing1', .5, 1.15), (35, T + 'clash2', .5, 1.25), (6, G + 'buh1', .45, 1.0))
eber = toene((16, T + 'swing_heavy3', .7, .75), (22, S_ + 'einschlag1', .95, .9), (23, S_ + 'einsturz1', .35, 1.1), (28, G + 'staunen2', .45, .95))
nord = toene((8, T + 'swing_heavy1', .6, .9), (16, T + 'clash4', .55, .9), (22, T + 'swing_heavy2', .55, .95), (30, T + 'swing2', .4, 1.2), (36, T + 'clash2', .5, .95), (44, G + 'klatschen1', .4, 1.0))
turm = toene((7, T + 'swing_heavy1', .5, 1.1), (19, S_ + 'einschlag3', .6, 1.15), (20, T + 'clash1', .6, .95), (22, G + 'jubel3', .45, 1.0))
loewe = toene((4, 'ambient/spot/lion_far3', .9, 1.15), (17, T + 'swing_heavy1', .6, .8), (20, S_ + 'einschlag2', .9, .95), (62, T + 'swing_heavy2', .6, .8), (65, S_ + 'einschlag3', .9, .95),
              (107, T + 'swing_heavy3', .6, .8), (110, S_ + 'einschlag1', .95, .9), (24, G + 'staunen1', .5, 1.0), (112, G + 'jubel1', .7, 1.0))


fecht = toene((3, G + 'staunen1', .3, .95))
fecht2 = toene((56, T + 'swing_heavy1', .55, 1.0), (67, T + 'clash1', .7, 1.0), (69, G + 'jubel3', .4, 1.0), (76, T + 'swing_heavy3', .5, 1.05), (79, T + 'clash4', .65, .95), (88, T + 'swing2', .5, 1.0), (91, T + 'clash2', .6, 1.05))


def kampf(a, b):
    return hiebe(range(a + 8, b - 4, 15), .7)


def brueller(klang, *wann):
    return lambda a, b: [(a + t, klang, l, h) for t, l, h in wann]


S = [(f('stadt', 'film_stadt'), 4, 176, 'Große Arena', 'Ein Wunder für deine Stadt', toene((96, G + 'jubel2', .22, 1.0))),
     (f"{Q['stadt']}/fenster_bauen2.jpg#fenster", 0, 76, '', '', None),
     (f('duell', 'film_einzug'), 12, 98, 'Durch das Tor auf den Sand', '', einzug),
     (f('duell', 'film_gegner'), 18, 150, 'Neun Kämpfer warten', 'Ganz oben auf der Leiter steht der Löwe', gegner),
     (f('eins', 'film_baecker'), 2, 62, 'Bartel der Bäcker', 'Mehl in die Augen', baecker),
     (f('eins', 'film_kessel'), 4, 56, 'Kessel-Kunz', 'Duck dich und halt dir die Ohren zu!', kessel),
     (f('netz', 'film_netz'), 6, 62, 'Netz-Jutta', '', netz),
     (f('eins', 'film_fuchs'), 1, 58, 'Reineke der Fuchs', 'Links, rechts, links', fuchs),
     (f('eins', 'film_eber'), 6, 62, 'Borke der Eber', 'Spring über die Welle!', eber),
     (f('zwei', 'film_nord'), 2, 62, 'Isgard die Nordfrau', 'Ihre Äxte kommen zurück', nord),
     (f('zwei', 'film_turm'), 1, 48, 'Veit Himmelhoch', '', turm),
     (f('zwei', 'film_fecht'), 2, 30, 'Fechtmeister Alberich', 'Wer ihn jetzt schlägt, hat verloren', fecht),
     (f('zwei', 'film_fecht'), 50, 98, '', '', fecht2),
     (f('zwei', 'film_loewe'), 1, 132, 'Leonhard der Löwe', 'Er springt dreimal', loewe),
     (f('sicht', 'film_loewe'), 0, 40, 'Und so sieht es aus, wenn du dran bist', '', loewe),
     (f('sicht', 'film_baecker'), 4, 46, '', '', baecker),
     (f('volk', 'film_jubel'), 2, 64, 'Die Gunst der Menge', 'Kämpf abwechslungsreich, dann jubeln sie dir zu', toene((1, G + 'jubel1', .9, 1.0))),
     (f('volk', 'film_buh'), 4, 62, '', 'Wer wegläuft, wird ausgebuht', toene((1, G + 'buh2', .95, 1.0))),
     (f('volk', 'film_welle'), 20, 120, '', '', toene((16, G + 'jubel3', .7, 1.0), (60, G + 'klatschen2', .5, 1.0))),
     (f('hatz', 'film_runde1'), 62, 118, 'Bestienhatz', 'Fünf Runden, auch mit Freunden', brueller('entity/monster/werewolf_snarl2', (4, .6, 1.2), (26, .7, 1.1), (44, .7, 1.25))),
     (f('hatz', 'film_runde3'), 80, 118, '', '', brueller('entity/monster/werewolf_growl2', (4, .8, .6), (24, .9, .55))),
     (f('hatz', 'film_runde4'), 78, 118, '', '', brueller('entity/wild/ice_spider_ambient2', (4, .7, 1.0), (22, .7, 1.1))),
     (f('hatz', 'film_runde5'), 82, 119, '', '', brueller('entity/beast/lindworm_bite1', (4, .6, .8), (28, .9, .85))),
     (f"{Q['fenster']}/fenster_wetten.jpg#fenster", 0, 84, 'Oder du setzt dich dazu und wettest', '', None),
     (f('nacht', 'film_oben'), 20, 130, 'Auch bei Nacht', '', toene((24, G + 'gemurmel1', .35, 1.0))),
     (f('duell', 'film_sieg'), 2, 108, 'Hier stirbt keiner', 'Und wer siegt, den feiern sie', toene((2, G + 'jubel2', .9, 1.0), (50, G + 'stampfen1', .5, 1.0)))]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film35', crf=26, hell={24: 1.35}, hart=(5, 6, 7, 8, 9, 10, 11, 12, 13, 15, 17, 18, 20, 21, 22),
         betten=[('ambient/loop/wind_leaves', .12, 0, 1), (G + 'gemurmel1', .30, 3, 23), (G + 'gemurmel1', .22, 24, None)],
         musik=[('music/overworld_day', .9, 4.0, 0, 1, .8, 1.2), ('music/battle_warrior_1', .75, 8.0, 2, 15, .6, 1.0), ('music/battle_warrior_2', .65, 20.0, 19, 22, .3, 1.2), ('music/victory', .8, 0.0, 24, None, .8, 2.0)])
