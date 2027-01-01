"""Java 2.0 Vorschau 30: der Film zum tiefen Urmeer – hinab, die Landschaften ganz unten, Tiefenschlinger und Blitzaal.

    python3 film30.py ZIEL.mp4 [hinab=um23 graben=um16 …]
"""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
Q = dict(hinab='um24', graben='um16', garten='um19', schlot='um23', fisch='um22', aal='um20')
for a in sys.argv[2:]:
    k, v = a.split('='); Q[k] = v
SP, GU, AA = 'ambient/spot/', 'entity/gulper/', 'entity/storm_eel/'


def rufe(*was):
    """Klänge zu festen Zeiten nach dem Anfang der Szene: (Ticks danach, Klang, Lautstärke, Tonhöhe)."""
    return lambda a, b: [(a + t, k, l, h) for t, k, l, h in was]


def schlinger(a, b):
    return [(a + 2, SP + 'deep_heart1', .7, 1.2), (a + 22, SP + 'deep_heart2', .75, 1.25), (a + 40, SP + 'deep_heart3', .8, 1.3), (50, GU + 'warn1', .9, 1.0), (76, GU + 'snap1', 1.0, 1.0),
            (84, GU + 'hold1', .8, 1.0), (102, GU + 'hold2', .7, .95), (120, GU + 'hold3', .7, 1.0)]


def aal(a, b):
    return [(a + 6, AA + 'ambient1', .6, 1.0), (62, AA + 'charge1', .9, 1.0), (88, AA + 'shock1', 1.0, 1.0)]


S = [(f"{Q['hinab']}/film_hinab.mp4", 1, 228, 'Das Urmeer ist jetzt 600 Blöcke tief', 'Vom Licht in die ewige Nacht', rufe((40, SP + 'whale_far2', .5, .9), (110, SP + 'deep_groan2', .7, 1.0), (168, SP + 'deep_whisper3', .6, 1.0))),
     (f"{Q['graben']}/film_graben.mp4", 32, 88, 'Tiefseegraben', 'Felsbögen, Leuchtwiesen und Wracks', rufe((12, SP + 'leviathan_call2', .8, 1.0))),
     (f"{Q['graben']}/film_leuchttiefe.mp4", 0, 88, 'Leuchtende Tiefe', '', rufe((40, SP + 'leviathan_answer3', .6, 1.0))),
     (f"{Q['garten']}/film_laternen.mp4", 0, 88, 'Laternengärten', 'Ganz unten: vier neue Landschaften', rufe((6, SP + 'lantern_chime1', .7, 1.0), (34, SP + 'lantern_chime4', .6, 1.1), (62, SP + 'lantern_chime2', .6, .95))),
     (f"{Q['schlot']}/film_schlot.mp4", 0, 88, 'Schlotfelder', 'Ihre Blasen tragen dich bis an die Oberfläche', rufe((4, SP + 'vent_burst2', .8, 1.0), (40, SP + 'vent_bubbles3', .7, 1.0), (60, SP + 'vent_burst5', .7, .9))),
     (f"{Q['garten']}/film_knochen.mp4", 12, 88, 'Knochengründe', '', rufe((8, SP + 'bone_knock2', .8, 1.0), (36, SP + 'deep_whisper3', .8, 1.0), (60, SP + 'bone_knock5', .7, .9))),
     (f"{Q['schlot']}/film_kristall.mp4", 0, 88, 'Kristallklüfte', '', rufe((6, SP + 'crystal_song2', .8, 1.0), (48, SP + 'crystal_song5', .7, 1.0))),
     (f"{Q['fisch']}/film_schlinger.mp4", 0, 132, 'Der Tiefenschlinger', 'Er lauert, leuchtet auf und schnappt zu', schlinger),
     (f"{Q['fisch']}/film_maul.mp4", 30, 81, 'Was man zuletzt sieht', '', lambda a, b: [(50, GU + 'warn2', .9, 1.0), (76, GU + 'snap2', 1.0, 1.0)]),
     (f"{Q['aal']}/film_aal.mp4", 20, 118, 'Der Blitzaal', 'Sein Schlag lähmt alle, die nah im Wasser sind', aal)]
BETTEN = [('ambient/loop/deep_pressure', .55, 0, None), ('ambient/loop/lantern_water', .5, 3, 4), ('ambient/loop/vent_field', .6, 4, 5), ('ambient/loop/bone_water', .6, 5, 6),
          ('ambient/loop/crystal_water', .5, 6, 7), ('ambient/loop/lantern_water', .35, 7, 9), ('ambient/loop/crystal_water', .35, 9, None)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film30', crf=26, betten=BETTEN, musik=[('music/urmeer', .32, 0.0, 0, None)])
