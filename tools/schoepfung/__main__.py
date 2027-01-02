"""``python3 -B -m tools.schoepfung hof [schau=AUS.jpg] [nah]``: baut eine Bühne; mit ``schau`` entsteht nur ein Bild, sonst die Datei fürs Spiel."""
import importlib
import sys
import time

from PIL import Image

BLICKE = {"mitte": ((0, 2.6, 22), (0, 24, -80)), "rand": ((0, 2.6, 58), (0, 18, -60)), "seite": ((-14, 2.6, 30), (70, 26, -10)), "oben": ((96, 88, 104), (0, 6, -14)), "drauf": ((0.1, 150, 1), (0, 0, 0)),
          "nische": ((6, 2.6, 10), (68, 26, 68))}

was = [a for a in sys.argv[1:] if "=" not in a]
bild = next((a.split("=")[1] for a in sys.argv[1:] if a.startswith("schau=")), None)
blicke = next((a.split("=")[1].split(",") for a in sys.argv[1:] if a.startswith("blicke=")), list(BLICKE))
for name in was:
    t = time.time()
    modul = importlib.import_module(f"tools.schoepfung.{name}")
    b = modul.bauen()
    print(name, b.zahl(), "Blöcke", round(time.time() - t, 1), "s")
    if bild:
        from . import himmel
        bilder = [b.sehen(*BLICKE[k], w=800, h=450, feld=78.0, **himmel.zu(name)) for k in blicke]
        spalten = min(2, len(bilder))
        w, h = bilder[0].size
        alles = Image.new("RGB", (w * spalten, h * ((len(bilder) + spalten - 1) // spalten)))
        for i, im in enumerate(bilder):
            alles.paste(im, (i % spalten * w, i // spalten * h))
        alles.save(bild, quality=88)
    else:
        print(name, b.schreiben())
        if hasattr(modul, "NEBENBEI"):
            print(modul.NEBENBEI(b))
