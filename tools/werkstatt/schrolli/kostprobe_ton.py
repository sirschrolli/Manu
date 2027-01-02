import sys
sys.path.insert(0, '/home/claude/manu/tools/werkstatt/filme'); sys.dont_write_bytecode = True
from filmton import Spur
g = 24.7
s = Spur(g)
s.musik('music/creation', 0.0, 14.6, .62, ab=0.0, ein=.6, aus=.8)
s.musik('music/creation_true', 14.3, 19.5, .62, ab=0.0, ein=.3, aus=.6)
s.musik('music/creation_almighty', 19.2, g, .66, ab=0.0, ein=.3, aus=1.6)
for z, k, l, h in ((0.95, 'creator/wings1', .7, .9), (1.5, 'creator/choir1', .35, 1.0), (5.55, 'creator/charge1', .4, 1.1), (6.33, 'creator/spear1', .75, 1.0), (6.45, 'creator/impact1', .6, 1.0), (8.3, 'creator/voice1', .35, 1.0),
                   (11.3, 'creator/wings2', .5, 1.0), (13.2, 'creator/wings3', .45, 1.0), (14.45, 'creator/ascend1', .45, 1.0), (16.5, 'creator/charge2', .35, 1.2), (16.95, 'creator/slash1', .75, 1.0), (17.45, 'creator/slash2', .7, 1.05),
                   (19.4, 'creator/judgment1', .4, 1.0), (20.6, 'creator/charge1', .5, .8), (21.55, 'creator/supernova1', .6, 1.0), (21.6, 'creator/wings1', .7, .8)):
    try:
        s.setze(z, k, l, h)
    except Exception as e:
        print('fehlt', k, e)
s.raum(.08)
print(s.schreibe('/tmp/vs/schrolli/ton.wav'))
