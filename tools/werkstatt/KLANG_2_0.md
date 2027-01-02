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
`AmbientSounds.java` ein, `klangmass.py --apply --nur ambient/` gleicht die Pegel an. Quellen mit Urheber und Lizenz: `aufnahmen_quellen.tsv` → `licenses/aufnahmen/AUFNAHMEN.txt` (nicht unter `assets/`: Dort mag das Spiel keine Großbuchstaben)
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
| `Chorus` | wer als Nächstes drankommt: höchstens sechs zugleich, zwei je Art, wer lange schwieg, drängt vor; nach dreieinhalb Sekunden Stille steigt die Lust |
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
`bedrock/tools/kaw/audio.py` und `sounds.py` lesen sie. Wenn es dort weitergeht: auf die neuen Namen umstellen. Seit Vorschau 8 gibt es `ambient/bed/` gar nicht mehr
(alle 21 Teppiche der fremden Welten sind jetzt einohrige Schleifen unter `ambient/loop/`, meist mit demselben Namen; `magic_grove` → `fae_air` und `fae_night`).

## Stand

**Fertig** (30.12., Vorschau 7): 135 Landschaften, 22 Höhlengegenden, 742 Dateien aus 339 freien Aufnahmen, Wege des Schalls, Echo, Regenflächen, Orte, Schalter.

**Was die Messungen im Spiel gezeigt haben** (Hörreise `klangreise_…` und die Lauschprobe `klangruhe`, die nichts ruft, sondern nur mitschreibt, was sich von allein
meldet; mit `klang` im Szenennamen steht jeder Laut als `[Klang] + …` mit Ort, Lautstärke und Dumpfheit im Protokoll):

- Am Morgen sangen acht Amseln zugleich (jede Antwort zog weitere nach sich) → `Chorus`, eine Antwort je Sänger, höchstens zwei derselben Art.
- Nachts und mittags lagen bis zu dreißig Sekunden Stille zwischen zwei Lauten → der Chor wird nach dreieinhalb Sekunden Stille bis zu viermal eifriger.
- Der Spieltest `soundscape_chorus` belauscht jede Landschaft vier Minuten lang zu jeder Tages- und Jahreszeit und druckt eine Tabelle (`MESSUNG Chor`):
  Laute je Minute, längste Stille, Arten, Anteil der häufigsten. Neue Biome dort nachsehen.
- Ein Vordach machte jede Tür zur breiten Öffnung → gezählt wird die engste Stelle des Weges (`AirField.narrowest`); geschlossene Türen dämpfen stärker.
- Pegel: ruhiger Wald am Tag lag bei −38 LUFS, für „Deutlich“ zu leise → Teppiche +3 dB, Rufe und Höhlen +2 dB (`BACKGROUND`, `LOUD`).
- Rechenzeit im Spielfenster (Hören, Landschaft, Sänger): 0,03 bis 0,14 ms je Tick, höchstens 1,1 ms (ein Tick hat 50 ms).

**Anhören kann ich nicht selbst**; geprüft wird mit Spektrogrammen, Lautheit, links/rechts beim Drehen und der Artenbestimmung (BirdNET erkennt im Spielton Specht,
Buchfink, Amsel, Möwen, Uhu). **Offen: sein Urteil** (Lautstärke, zu gruselig, welche Gegend gefällt nicht).

---

# Teil 2: Alle Dimensionen (Java 2.0 Vorschau 8)

## Auftrag (30.12., 15:45, wörtlich)

„Für alle Dimensionen“ (Antwort auf Vorschau 7; dieselben Verbesserungen für Nether, End und alle Welten der Mod)

## Seine Wahl (Karten, 15:52) – er hat alles angeklickt

- Stimmung: **jede Welt passend** (Feenreich schön, Schattenwelt und Abgrund richtig gruselig)
- **Nether:** ferne Schreie (etwas klagt und brüllt hinter den Wänden) · Festung und Bastion (Ketten, Feuer, Trommeln der Piglins) · der Fels lebt (Risse, Beben,
  Steinschlag, Glut rieselt) · Seelen flüstern (im Seelensandtal rings um einen)
- **End:** Sog der Leere (am Rand der Inseln lauter, aus dieser Richtung) · Endermen in der Ferne (Schnarren, Verschwinden) · die Inseln ächzen (Stein reibt, Brocken
  fallen ins Nichts) · Endstädte klingen eigen (Purpur summt, Glöckchen, etwas klappert)
- **Schattenwelt, Leere, Abgrund:** etwas verfolgt dich (Schritte und Atem, bis du dich umdrehst) · Riesen ziehen vorbei (große Flügel, schwere Schritte, weit weg) ·
  die Welt reißt auf (Beben und Risse, danach Totenstille) · Stimmen rufen (Flüstern, rückwärts gesungene Lieder)
- **Feenreich, Urmeer:** Feenchor bei Nacht (leiser Gesang zwischen den Bäumen) · Pflanzen klingen (Blumen und Pilze läuten, wenn man vorbeigeht) · Leben unter
  Wasser (Riffe knistern, Wale antworten einander) · etwas Großes unter dir (zieht in der Tiefe vorbei)
- **Dungeons:** Boss durch die Wände (je näher, desto deutlicher) · Fallen vorher hören (Klicken und Zischen aus ihrer Richtung) · etwas hinter der Tür (Scharren,
  Schnaufen aus dem nächsten Raum) · tiefer ist schlimmer (jede Ebene unheimlicher)
- **Boss-Arenen:** reagiert auf den Kampf (wilder, je weniger Leben der Boss hat) · Stille nach dem Sieg · jede ganz eigen · **leise** (Musik und Treffer bleiben vorn)

**Dazu um 15:49 (wörtlich):** „Auch die Standard Sounds von Minecraft sollen 3D sein“ → alles, was Minecraft selbst flach abspielt (Aufnahmen in Stereo wie die
Schallplatten, Nether-Schleifen und -Zurufe, Unterwasser, Höhlenstimmung), bekommt einen echten Ort; zugesagt für Vorschau 8.

**Dazu um 16:12 (wörtlich):** „Auch unter Wasser soll es neue 3d Sounds geben“ – Karten (16:20):

- Stimmung: **oben schön, tief gruselig**
- Leben: Wale singen (andere antworten) · Delfine (klicken, pfeifen, schwimmen vorbei) · Riffe knistern (wo wirklich Korallen stehen) · Fischschwärme huschen vorbei
- Tiefe: etwas Großes unter dir · Gesang aus Ruinen (Tempel, versunkene Häuser) · der Druck knackt. **Nicht** gewählt: Wracks ächzen
- Du selbst und oben: Blasen und Schwimmzüge · Regen und Donner von oben (dumpf) · Boote über dir. **Nicht** gewählt: Herzschlag bei Luftnot
- Gewässer: Flüsse (Strömung, Kiesel) · Sümpfe (Schlamm gluckst, dumpfe Frösche) · Eismeer (Eis knackt und singt über einem) · geflutete Höhlen (hohl, Tropfen von oben)

Versprochen (15:54): die künstlichen Hintergrundklänge dieser Welten werden durch verfremdete echte Aufnahmen ersetzt und kommen rings um einen aus einer Richtung;
„heute Abend als Java 2.0 Vorschau 8“, wieder mit Hörprobe.

## Bauplan Teil 2

**Klänge:** `tools/audio/welten_tabelle.py` (54 Sätze Einzelklänge, 41 Schleifen), alles aus verfremdeten freien Aufnahmen; zusammengelegt mit `aufnahmen_tabelle.py`. Die 21
beidohrigen Teppiche (`ambient.bed.*`) gibt es nicht mehr, `AmbienceProfile.Bed` ist immer ein Ring aus vier Schleifen. `indoor` sagt, wie viel davon drinnen bleibt:
ab 0,3 kommt es dort aus den vier Richtungen, in die es am weitesten geht (`AirField.reaches`), sonst wie der Wind durch Tür und Fenster.

| Klasse (allgemein) | Aufgabe |
|---|---|
| `Realm` | welche Welt, wie unheimlich (`scare`, im Dungeon je Ebene schlimmer), welche seltenen Ereignisse wie oft |
| `Happening` | die Ereignisse: Beben, Brocken, Endermen, Verfolger, Riese, Riss (danach Totenstille), Stimmen, Feenchor, Riese der Tiefe |
| `Landmark`, `Landmarks` | erkennt Festung, Bastion, Endstadt, Ruine, Riff an ihren Blöcken und merkt sich, wo sie stehen |
| `Waters` | welches Gewässer, wie tief; `AmbienceProfiles.under(…)` und `gloom()` sagen, was dort klingt |
| `PlantTone` | Blumen und Pilze, gestimmt auf eine Pentatonik, jede nach ihrem Platz |
| `Surroundings.Kind.VOID`, `View.hollow` | der Rand der Inseln: Sog der Leere |
| `CaveFlavor` (`NETHER` … `GEARS`, `walls`, `Where.DOOR`) | Nether und Dungeons sind „Höhlen“ mit eigenen Lauten; `walls`: gilt auch zwischen gemauerten Wänden |

| Klasse (Spielfenster) | Aufgabe |
|---|---|
| `Happenings`, `Stalker`, `Plants`, `Diving`, `DungeonSounds` | Abläufe, Schritte hinter einem, Pflanzen, unter Wasser, der Wächter hinter der Wand |
| `OpenAir` | Minecrafts flache Klänge: Schleifen als Ring, Zurufe und Höhlenstimmung an einer wirklichen Stelle |
| `SpatialSound` | `AL_SOURCE_SPATIALIZE_SOFT` für Aufnahmen in Stereo; `sunk`: Quelle unter Wasser (beim Tauchen klar, vom Ufer aus dumpf; die Welt darüber beim Tauchen sehr dumpf) |
| `Hearing` | die Flut läuft jetzt auch in Welten mit Decke (Nether, Dungeons): Dort kommt der Schall um Ecken |
| `BiomeAmbience` | `EXTRAS` (Gewässer, Tiefe, Orte), Totenstille (`still`), in Arenen leise und mit der Wut des Bosses (`rage`) wilder, nach dem Sieg Stille |

**Server:** `DungeonTraps.warn` (Klicken und Zischen kurz vorher, je Spieler die nächste Falle; nicht beim Fluch der stummen Fallen), `DungeonWorlds.echo` → `DungeonEchoPayload` (wo der
Wächter wartet, alle zwei Sekunden). Beides freiwillige Nachrichten. Schalter „Unheimliche Klänge“ (früher „Unheimliches in Höhlen“, Schlüssel `caveScares` unverändert) gilt überall.

**Prüfen:** Spieltests `soundscape_worlds`, `soundscape_marks`, `dungeon_journey`; Hörreise `klangwelten_nether+riff+…` (Orte: `WorldSoundShowcase.STOPS`, dazu `gruft`, `arena`, `mc`),
Lauschprobe `klangweltruhe_…` (ruft nichts, eine Minute je Welt).

## Stand Teil 2

**Fertig und als Vorschau 8 geschickt** (30.12., 18:28; Commit 10cad7c4, Lauf 52798636148, 1470 Spieltests grün), dazu „Java 2.0 Vorschau 8 Hörprobe.mp4“. Gemessen im Spiel, **selbst angehört hat es niemand**:

- Hörreisen durch alle Welten (`kw…` bis `kz…`): jeder gerufene Klang und jedes Ereignis fand einen Platz, keine Fehler; Rechenzeit 0,04 bis 0,2 ms je Tick, höchstens 4,4 ms. Lautheit −22 bis −36 LUFS (Leere, Gruft und Nether am lautesten,
  Riff und Blumenwiese am leisesten; Arena −19 mit dem Kampf).
- In allen Welten zwischen 4 und 19 Rufe je Minute (`soundscape_chorus` druckt die Tafel), eine Minute Lauschen ohne Zutun: Nether 21, Schattenwelt 24 Klänge; End und Leere wurden danach dichter gemacht.
- Minecrafts Stereo-Aufnahmen (Wither, Drachentod, Endportal, Ziegenhorn, Schallplatte) zehn Blöcke rechts: rechtes Ohr rund 3 dB lauter, sie haben jetzt eine Richtung.
- Unter Wasser: Regen ist in zwei Blöcken Tiefe das Lauteste (−33 LUFS) und deckt Kiesel zu. Ein gerudertes Boot hebt sich mit rund 5 dB aus dem Fluss; dafür hat `boat_wash` in `klangmass.py` ein eigenes Ziel („quelle“).
- Blumen: durch dichte Wiesen zuerst drei bis vier Töne je Sekunde, dann ausgedünnt auf knapp zwei und leiser (`Plants.busy`); vorher waren es fast sieben.
- **Speicher:** Alle 1105 Umgebungsklänge zusammen sind entpackt 455 MB, und Minecraft gibt nichts davon wieder her. `client/sound/SoundMemory` vergisst, was vier Minuten nicht klang (in den Hörreisen nach 20 Sekunden). Probe kz9: 78 Aufnahmen
  mit 75 MB vergessen, kein Fehler von OpenAL, Wiederkehrendes klang ganz normal.
- Der Feenchor richtet sich nach der Nacht der Oberwelt, weil im Feenreich immer Dämmerung ist.

**Stellschrauben:** Raten der Ereignisse in `Realm.happenings`, Lautstärken `LOUD` in `Happenings`, `Diving`, `CaveAmbience`, Teppiche in `AmbienceProfiles` (`everywhere`), Arena-Pegel `ARENA` in `BiomeAmbience`, Dumpfheit unter Wasser in `SpatialSound.filter`.

## Teil 3: die Tiefe des Urmeers (1.1.2027, Vorschau 30)

Seine Wahl (Karte vom 1.1., 12:48): Knarren und Grollen vom Druck, ferne Rufe riesiger Tiere, Flüstern und Herzschlag, heiße Quellen und Blasen. Tabelle `tools/audio/tiefsee_tabelle.py`, gebaut mit `tiefsee_klang.py`:

- **Teppiche** (`ambient/loop`): `deep_pressure` (überall ab der Dämmerzone), `vent_field`, `bone_water`, `lantern_water`, `crystal_water` – je Landschaft einer.
- **Einzelrufe** (`ambient/spot`): `deep_groan`, `deep_crack` (Fels und Druck), `leviathan_call` und `leviathan_answer` (zwei Riesen rufen sich über den Horizont zu), `deep_whisper`, `deep_heart`, `vent_burst`, `vent_bubbles`, `bone_knock`, `lantern_chime`, `crystal_song`.
- **Die Fische:** je Art Ruf, Warnung oder Aufladen, Schnappen oder Schlag, Treffer und Tod (`entity/gulper`, `entity/storm_eel`), alle mit Ort im Raum.
- **Das eigene Herz:** Lauert ein Tiefenschlinger in der Nähe (30 Blöcke), schlägt `deep_heart` ohne Ort im Raum, alle 36 bis 14 Ticks, je näher, desto schneller (`client/sea/DeepSeaClient`, Schalter „Unheimliche Klänge“).
- Gewässer: `Waters.TWILIGHT|VENTS|BONES|LANTERNS|CRYSTALS`; Lautheit mit `klangmass.py --check` geprüft, selbst angehört hat es niemand.
