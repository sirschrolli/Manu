"""Der Trailer vom 1.1.2027: 17,3 Sekunden, Schnitte auf den Schlägen des Sounds. Zeiten in Sekunden, Wege in Ticks der Aufnahme.
Der Sound kommt vom Nutzer und liegt nicht im Projekt (Pfad unten anpassen), die Aufnahmen macht client/dev/TrailerShowcase (los.sh)."""
SOUND = "/home/claude/werk/trailer/ton/sound.wav"
LAENGE = 17.333
MITTE = 8.0667
CRF = 18
F = 1 / 60

def _weich(x):
    x = min(1.0, max(0.0, x))
    return x * x * (3 - 2 * x)


SZENEN = [
    # ------------------------------------------------------------ düster
    (0.000, "film_burg", [(0.0, 1.2), (1.35, 26.6)], dict(teile=6, stil="nacht", zoom=(1.03, 1.12), mitte=(0.5, 0.58), licht=1.35)),
    (1.350, "film_reihe", [(0.0, 1.0), (0.70, 11.5)], dict(teile=9, stil="nacht", zoom=(1.02, 1.05))),
    (2.050, "film_hort", [(0.0, 3.0), (1.00, 39.0), (1.47, 43.6), (1.72, 49.5), (2.517, 64.0)], dict(teile=5, stil="hoehle", zoom=(1.0, 1.12), licht=lambda u, d: 1.50 - 0.15 * _weich((u - 0.50) / 0.5) + 0.20 * _weich((u - 1.52) / 0.25))),
    # ------------------------------------------------------------ es bricht los
    (4.567, "film_feuer", [(0.0, 8.6), (0.367, 18.0)], dict(teile=(9, 6, 24), stil="feuer", zoom=(1.08, 1.0), funken=0.5, blende=0.45, wischer=16)),
    (4.933, "film_sturm", [(0.0, 7.5), (0.367, 16.0)], dict(teile=(10, 1, 24), stil="glut", zoom=(1.0, 1.08), funken=0.5)),
    (5.300, "film_prall", [(0.0, 9.6), (0.367, 20.5)], dict(licht=1.2, teile=(8, 9, 31), stil="glut", zoom=(1.10, 1.0), mitte=(0.45, 0.6), funken=0.5)),
    (5.667, "film_kanone", [(0.0, 34.55), (0.25, 39.6)], dict(teile=(9, 24, 44), stil="glut", zoom=(1.0, 1.08), funken=0.4, wischer=16)),
    (5.917, "film_mauer", [(0.0, 11.0), (0.35, 19.6)], dict(teile=(9, 10, 30), stil="glut", zoom=(1.0, 1.10), funken=0.5, wischer=16)),
    (6.267, "film_sturz", [(0.0, 17.0), (0.767, 33.0)], dict(teile=(9, 13, 36), stil="glut", zoom=(1.18, 1.0), mitte=(0.5, 0.5), funken=0.6, wischer=30)),
    (7.033, "film_knall", [(0.0, 15.4), (0.15, 19.5), (1.034, 34.0)], dict(teile=(9, 12, 40), stil="feuer", zoom=(1.0, 1.12), funken=0.8, wischer=20)),
    (8.067, "film_tiefflug", [(0.0, 15.0), (0.683, 32.0)], dict(teile=(7, 8, 46), stil="glut", zoom=(1.0, 1.05), funken=0.5, blende=0.55)),
    (8.750, "film_klinge2", [(0.0, 11.4), (0.267, 18.0)], dict(teile=5, stil="glut", zoom=(1.04, 1.12), funken=0.7)),
    (9.017, "film_reiter", [(0.0, 29.5), (0.267, 36.4)], dict(teile=(8, 27, 45), stil="glut", zoom=(1.0, 1.06), funken=0.5)),
    (9.283, "film_zwei", [(0.0, 21.5), (1.134, 45.0)], dict(teile=(6, 13, 84), stil="glut", zoom=(1.16, 1.24), mitte=(0.5, 0.45), funken=0.5)),
    (10.417, "film_zwei", [(0.0, 50.0), (1.05, 72.0)], dict(teile=(6, 13, 84), stil="glut", zoom=(1.34, 1.22), mitte=(0.48, 0.55), funken=0.5)),
    (11.467, "film_wagen", [(0.0, 46.0), (0.55, 57.5)], dict(teile=(8, 42, 62), stil="glut", zoom=(1.0, 1.08), funken=0.7)),
    (12.017, "film_herr", [(0.0, 2.0), (0.533, 7.5)], dict(teile=12, stil="asche", zoom=(1.0, 1.07), funken=0.7)),
    (12.550, "film_landen", [(0.0, 25.0), (0.433, 33.5)], dict(teile=(8, 9, 38), stil="glut", zoom=(1.0, 1.05), funken=0.8)),
    (12.983, "film_bruellen", [(0.0, 9.6), (0.16, 13.0), (0.784, 25.0)], dict(teile=(8, 7, 30), stil="feuer", zoom=(1.06, 1.85), kurve=2.6, mitte=(0.515, 0.315), funken=0.6)),
    (13.767, "film_ende", [(0.0, 8.3), (0.20, 13.0), (2.70, 61.0)], dict(teile=6, stil="glut", zoom=(1.0, 1.05), funken=0.6, wischer=30)),
    # ------------------------------------------------------------ das Bild schließt sich wie ein Lid, dann noch einmal das Auge
    (16.467, "film_ende", [(0.0, 61.0), (0.50, 69.4)], dict(teile=6, stil="glut", zoom=(1.05, 1.06), funken=0.6, wischer=30)),
    (16.967, "film_hort", [(0.0, 44.0), (0.09, 48.6), (0.366, 54.0)], dict(teile=5, stil="hoehle", zoom=(1.22, 1.26))),
]

SCHLAEGE = [
    (0.050, dict(gewitter=1.9, blitz=0.10, zoom=0.02, wackeln=4)),
    (1.350, dict(gewitter=1.5, blitz=0.06, zoom=0.03, wackeln=5)),
    (3.567, dict(zoom=0.03, wackeln=3, wackel_aus=0.3)),
    (4.567, dict(blitz=0.9, blitz_aus=0.05, zoom=0.14, wackeln=26, wackel_aus=0.25, saum=0.010, hart=2)),
    (4.933, dict(blitz=0.12, zoom=0.08, wackeln=14, zieh=0.05)),
    (5.300, dict(blitz=0.10, zoom=0.08, wackeln=16, saum=0.006)),
    (5.667, dict(blitz=0.40, zoom=0.10, wackeln=20, saum=0.008)),
    (5.917, dict(blitz=0.10, zoom=0.07, wackeln=20)),
    (6.267, dict(blitz=0.10, zoom=0.08, wackeln=10, zieh=0.06)),
    (7.033, dict(blitz=1.0, blitz_aus=0.06, zoom=0.18, wackeln=34, wackel_aus=0.34, saum=0.014, hart=2)),
    (8.067, dict(blitz=0.35, zoom=0.12, wackeln=22, wackel_aus=0.28, zieh=0.06, saum=0.006)),
    (8.750, dict(blitz=0.10, zoom=0.08, wackeln=12)),
    (9.017, dict(blitz=0.10, zoom=0.07, wackeln=14, zieh=0.05)),
    (9.283, dict(blitz=0.40, zoom=0.12, wackeln=24, wackel_aus=0.3, saum=0.010)),
    (10.417, dict(blitz=0.25, zoom=0.10, wackeln=20, saum=0.007)),
    (11.067, dict(zoom=0.05, wackeln=10)),
    (11.467, dict(blitz=0.45, zoom=0.13, wackeln=28, wackel_aus=0.3, saum=0.010)),
    (12.550, dict(blitz=0.25, zoom=0.12, wackeln=30, wackel_aus=0.35)),
    (12.983, dict(blitz=0.10, zoom=0.07, wackeln=14, wackel_aus=0.5, saum=0.006)),
    (13.767, dict(blitz=1.0, blitz_aus=0.08, zoom=0.14, wackeln=26, wackel_aus=0.4, saum=0.010, hart=2)),
    (14.600, dict(zoom=0.03, wackeln=6)),
    (16.040, dict(zoom=0.04, wackeln=8)),
]


def balken(t):
    """Schmale Kinobalken im düsteren Teil; mit dem ersten Schlag reißen sie auf, am Ende schließen sie sich wie ein Lid."""
    if t < 4.567:
        return 138
    if t < 4.70:
        return 138 * (1 - _weich((t - 4.567) / 0.10))
    if 16.467 <= t < 16.967:
        return 540 * _weich((t - 16.52) / 0.36)
    if t >= 16.967:
        return 138
    return 0


def blende(t):
    if t < 0.045:
        return 0.0
    if t > 17.24:
        return 1 - _weich((t - 17.24) / 0.08)
    return 1.0
