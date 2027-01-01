"""Java 2.0 Vorschau 29: der Film zu Schrollis Beute – Rüstung, Himmelsspeer, Lichtklinge und Weltkugel."""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue

S = [('be9/film_sieben.mp4', 6, 146, 'Schrollis Beute', 'Jeder Sieg lässt ein neues Stück fallen', None),
     ('be4/film_ruestung_rund.mp4', 0, 149, 'Die Rüstung des Schöpfers', 'Flügelreif, Muskelpanzer, Kriegsrock, Flügelstiefel', None),
     ('be4/film_ruestung_lauf.mp4', 0, 91, 'Flügelstiefel', 'In der Luft noch einmal springen, nie wieder Fallschaden', None),
     ('be5/film_speer_hiebe.mp4', 0, 103, 'Himmelsspeer', 'Schwer, lang und unzerbrechlich', None),
     ('be10/film_speer_wirbel.mp4', 0, 73, 'Rechte Taste halten: Wirbel', 'Geschosse prallen ab, alles ringsum wird getroffen', None),
     ('be11/film_speer_ansturm.mp4', 0, 42, 'Loslassen: Ansturm', 'Mitten durch die Gegner hindurch', None),
     ('be5/film_speer_wurf.mp4', 0, 48, 'Schleichen + rechte Taste: Wurf', 'Er kehrt in deine Hand zurück', None),
     ('be6/film_klinge_hiebe.mp4', 0, 91, 'Lichtklinge', 'Jeder dritte Hieb schickt eine Sichel aus Licht', None),
     ('be6/film_klinge_welt.mp4', 4, 64, 'Schleichen + rechte Taste: Weltenklinge', 'Sie wächst auf vierzehn Blöcke', None),
     ('be11/film_klinge_ich.mp4', 0, 128, 'Aus deiner Sicht', '', None),
     ('be9/film_kugel.mp4', 4, 148, 'Weltkugel', 'Sie schwebt neben dir und wirft kleine Welten', None),
     ('be10/film_kugel_rollt.mp4', 2, 70, 'Schleichen + rechte Taste', 'Sie wird riesig und überrollt alles', None)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film29b', crf=27, musik=[('music/creation_battle', .5, 0.0, 0, 12)])
