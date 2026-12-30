# Klänge 2.0 (Java 2.0 Vorschau 7)

## Auftrag (30.12., 12:27, wörtlich)

„Verbesser alle 3D Sounds und füge mehr hinzu. Zudem mache Höhlensounds und für jedes Biom welche.“

## Seine Wahl (Karten, 12:33)

- Was stört: klingen künstlich, Richtung unklar, wiederholen sich zu oft (nicht: zu leise)
- Herkunft: echte Aufnahmen (freie Aufnahmen aus der Natur); Fantasiewelten baue ich weiter selbst
- Höhlen: Natur (Tropfen mit Hall, Luftzug, rieselnde Steine, Wasser), Tiere (Fledermäuse, Krabbeln), Unheimliches (Schritte hinter dir, Flüstern, Klopfen
  im Fels), ferne Gefahr (Grollen, einstürzende Gänge, Monster weit weg)
- Grusel: je tiefer, desto schlimmer (oben ruhig, im Tiefenschiefer richtig unheimlich)
- Jede Gegend eigene Höhlen (unter der Wüste rieselt Sand, unter Schnee knackt Eis, unter dem Dschungel tropft und zirpt es)
- Biome richten sich nach Tageszeit, Wetter, Jahreszeit und Umgebung (Vogel im echten Baum, Frosch am echten Wasser)
- Neu in 3D: Tiere ziehen vorbei, Regen überall anders, Echo in den Bergen, Wasser/Lava/Feuer von ihrem Ort
- Lautstärke: „Deutlich“ (gut zu hören, Kämpfe und Musik bleiben vorn)

Versprochen: kommt als „Java 2.0 Vorschau 7“ in den Chat, dazu Hörproben.

## Bauplan

**Aufnahmen** (`tools/audio/`): `aufnahmen_tabelle.py` sagt, was aus welcher Aufnahme wird (Einzelklänge `ambient.spot.*`, Schleifen `ambient.loop.*`, alle
einohrig), `aufnahmen.py` schneidet, entrauscht und webt sie (`aufnahme_dsp.py`), `ambience.py --events-only` trägt sie in `sounds.json` und
`AmbientSounds.java` ein, `klangmass.py --apply --nur ambient/` gleicht die Pegel an. Quellen mit Urheber und Lizenz: `aufnahmen_quellen.tsv` → `sounds/AUFNAHMEN.txt`
(liegt der Mod bei). Nur CC0, gemeinfrei oder CC BY; nichts mit BY-SA, NC oder unklarer Herkunft. Die Rohdateien liegen außerhalb: `/home/claude/werk/klang/roh`
(Umgebungsvariable `KAW_AUFNAHMEN`). Geprüft wird mit Bilderbögen (`--bogen`) und BirdNET (`/home/claude/werk/klang/bestimme.py`): Es erkennt die Arten in den Schnitten.

**Allgemeiner Teil** (`world/ambience/`, ohne Spielfenster, darum im Spieltest prüfbar):

| Klasse | Aufgabe |
|---|---|
| `AirField` | Flut durch die Luft vom Ohr aus: Türen, Fenster, Gänge, Öffnungen ins Freie, Weg und Richtung zu jeder Stelle |
| `Surroundings` | tastet die Landschaft ab: Bäume, Wasser, Wasserfälle, Bäche, Brandung, Lava, Feuer, worauf es regnet |
| `Matter` | woraus ein Block ist (nach dem Namen, gilt auch für fremde Mods) |
| `Habitat` | sucht echte Plätze: Krone, Stamm, Ufer, Blume, Fels, Eis … |
| `Voice`, `Voices` | alle Stimmen: Klang, Platz, Entfernung, wann, Strophen, Pausen, Antwort |
| `When`, `Moment`, `RainAhead` | Tageszeit, Jahreszeit, Regen, Stille kurz davor (der Server sagt es an) |
| `AmbienceProfile(s)` | jedes Biom: Teppiche, Stimmen, Höhlen darunter; keine zwei Biome sind gleich |
| `CaveFlavor` | Höhlenklänge je Gegend, `scare`: wie unheimlich (Tiefe, Dunkelheit) |

**Spielfenster**: `client/ambience/`: `BiomeAmbience` (Dirigent), `Surround` (vier Schleifen ringsum, drinnen an Tür und Fenster), `Singers`, `Places`, `RainSounds`,
`CaveAmbience`, `LoopVoice`, `SpotVoice`. `client/sound/`: `Hearing` (Weg zum Ohr), `SpatialSound` (Hall, Dämpfung, Nachführen), `Echoes`, `Repeat`, `Heard`.
Schalter: „3D-Klang“, Regler „Biom-Klänge“, neu „Unheimliches in Höhlen“.

**Prüfen**: `TESTS='kingdomsatwar:soundscape_* kingdomsatwar:biome_ambience kingdomsatwar:acoustics_*'`; Hörreise mit echter Aufnahme aus dem Spiel:
`TON=1 bash tools/werkstatt/java_cloud.sh NAME "klangreise_wald+hoehle_unten"` → `bilder_java/NAME/*.opus` (die Klänge von Minecraft selbst fehlen dort).

## Folgen für Bedrock (ruht, erst wenn er es sagt)

Viele alte Klangdateien (`ambient/bed/wind_*`, `surf_*`, `lagoon`, `bog`, `lava`, `ice`, `drips`; `ambient/spot/rumble`, `drip`, `whisper`, `deep_moan` …) gibt es nicht mehr;
`bedrock/tools/kaw/audio.py` und `sounds.py` lesen sie. Wenn es dort weitergeht: auf die neuen Namen umstellen.

## Stand

