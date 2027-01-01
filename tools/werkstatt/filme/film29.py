"""Java 2.0 Vorschau 29: der Film zu Schrolli – Leib, Künste, vier Arenen, der Ewige."""
import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmbau import baue
K, G, A, S4 = 'sl11', 'sl12', 'sl13', 'sl14'

S = [('sl17/film_hof.mp4', 6, 134, 'Der Hof der Schöpfung', 'Gut 260 Blöcke breit, bewacht von Kolossen', None),
     (f'{K}/film_leib.mp4', 44, 150, 'Schrolli der Schöpfer', 'Der neue Leib, mit deinem Kopf B', None),
     (f'{K}/film_speer.mp4', 0, 92, 'Speerwirbel', 'Erst der Wirbel, dann der Ansturm', None),
     (f'{K}/film_schwingen.mp4', 6, 100, 'Flügelklingen', 'Seine Schwingen schneiden', None),
     (f'{K}/film_griff.mp4', 6, 108, 'Griff und Sturz', 'Ducken halten, und du kommst frei', None),
     (f'{K}/film_haende.mp4', 10, 120, 'Hände aus Licht', 'Sie schlagen, fegen und greifen', None),
     (f'{K}/film_welt.mp4', 34, 130, 'Weltenwurf', 'Er schleudert eine ganze Welt', None),
     (f'{K}/film_elemente.mp4', 16, 164, 'Sturm der Elemente', 'Flut, Blitz, Feuer und Eis', None),
     ('sl19/film_echos.mp4', 40, 132, 'Alte Bosse', 'Als Bilder aus Licht kehren sie zurück', None),
     (f'{K}/film_kopie.mp4', 4, 100, 'Deine Waffe, riesig', 'Er kämpft mit dem, was du in der Hand hältst', None),
     (f'{A}/film_koloss_hof.mp4', 24, 108, 'Die Kolosse erwachen', 'Und schlagen mit zu', None),
     (f'{A}/film_firmament.mp4', 0, 104, 'Das Firmament', 'Zweite Gestalt, zweite Arena', None),
     (f'{G}/film_wahr.mp4', 26, 116, 'Die wahre Gestalt', '', None),
     (f'{G}/film_weltenklinge.mp4', 14, 120, 'Weltenklinge', 'Sie wächst, bis sie die halbe Arena spaltet', None),
     (f'{G}/film_finster.mp4', 14, 112, 'Er verschlingt die Sonne', 'Dann jagt er aus dem Dunkeln heran', None),
     (f'{A}/film_sonne.mp4', 0, 112, 'Auf der Sonne', 'Dritte Gestalt, dritte Arena', None),
     (f'{G}/film_allmacht.mp4', 20, 112, 'Schrolli der Allmächtige', '', None),
     (f'{A}/film_boden_sonne.mp4', 22, 112, 'Der Boden zerbricht', '', None),
     (f'{S4}/film_entfesselung.mp4', 30, 84, 'Und wenn er fällt …', '', None),
     (f'{S4}/film_entfesselung.mp4', 176, 300, 'Das All', 'Hier steht er noch einmal auf', None),
     (f'{S4}/film_stern.mp4', 24, 152, 'Schrolli der Ewige', 'Nur noch Licht, Flügel und Augen', None),
     (f'{S4}/film_umlauf.mp4', 40, 150, 'Umlauf der Welten', '', None),
     (f'{S4}/film_blick.mp4', 20, 124, 'Blick des Ewigen', 'Die Strahlen schließen sich um dich', None),
     ('sl16/film_schlangenstoss.mp4', 44, 168, 'Die Weltenschlange', 'Sie stürzt quer durch die Arena', None),
     (f'{S4}/film_schwerelos.mp4', 20, 140, 'Schwerelos', 'Ein Sprung trägt dich zehn Blöcke hoch – und unten brennt alles', None)]

if __name__ == '__main__':
    baue(sys.argv[1], S, 'film29', crf=28, musik=[('music/creation_battle', .55, 0.0, 0, 11), ('music/creation_true', .55, 0.0, 11, 15), ('music/creation_almighty', .55, 0.0, 15, 19),
                                                  ('music/creation_eternal', .6, 0.0, 19, 25)])
