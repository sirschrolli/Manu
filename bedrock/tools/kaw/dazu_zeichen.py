"""Leuchtende Zeichen auf Wesen, die so klein wie ein Kreuz aussehen: Religiöse Zeichen zeigt die Mod nirgends.

Den Runen der Java-Mod reicht ein einziger Bildpunkt: Erlischt die Mitte, wird aus dem Kreuz ein Ring auf einem Stab – ein Zeichen, das ihre Runenschrift ohnehin kennt.
Das geschieht hier, bevor irgendein Schritt des Baus die Bilder liest (d.image verdeckt das der Java-Mod)."""
import numpy as np
from PIL import Image

#: Bilder mit eigenem Leuchten (<name>_glow.png): Runenwächter, Windgeist, Nekromant
PICTURES = ("entity/iron_golem/runenwaechter", "entity/breeze/windgeist", "entity/necromancer/necromancer")
CORNERS, ARMS = ((-1, -1), (-1, 1), (1, -1), (1, 1)), ((-1, 0), (1, 0), (0, -1), (0, 1))


def crosses(lit) -> list:
    """Mitten aller Kreuze: Die vier Nachbarn leuchten, die vier Ecken nicht (gleich, wie lang der untere Balken ist)."""
    wide = np.pad(lit, 1)
    good = wide.copy()
    for dy, dx in ARMS:
        good &= np.roll(wide, (-dy, -dx), (0, 1))
    for dy, dx in CORNERS:
        good &= ~np.roll(wide, (-dy, -dx), (0, 1))
    return [(int(y) - 1, int(x) - 1) for y, x in np.argwhere(good)]


def fill(d) -> None:
    for name in PICTURES:
        base, glow = (np.array(Image.open(d.bases[0] / f"assets/kingdomsatwar/textures/{name}{kind}.png").convert("RGBA")) for kind in ("", "_glow"))
        for y, x in crosses(glow[..., 3] > 0):
            glow[y, x] = 0
            base[y, x] = np.mean([base[y + dy, x + dx] for dy, dx in CORNERS], axis=0).round()
        d.image(name, Image.fromarray(base, "RGBA"))
        d.image(f"{name}_glow", Image.fromarray(glow, "RGBA"))
