# Audio-Werkzeuge (Erzählerstimme, Musik, Soldaten-Stimmen)

Alle Audiodateien der Mod entstehen aus Text und Noten – es gibt keine fremden Stücke und keine eigens aufgenommenen Sprecher.
Ergebnis:

| Was | Datei(en) |
|---|---|
| Erzähler des Intros, Deutsch / Englisch (10 Zeilen) | `src/main/resources/assets/kingdomsatwar/sounds/intro/narration_de_01.ogg` … `narration_en_10.ogg` |
| Erzähler zu Kapiteln, Augenblicken und Bossen (117 Zeilen, DE/EN) | `…/sounds/story/<id>_<de\|en>.ogg`, Sprechdauern in `…/story/narration.json` |
| Vorgelesene Seiten der Chronik (11 Seiten, DE/EN) | `…/sounds/story/page_<id>_<de\|en>.ogg` |
| Intro-Musik (gestreamt) | `…/sounds/intro/intro_music.ogg` |
| Soldaten-Sprachzeilen (6 Arten, je 3 Sätze × 2 Stimmen, DE und EN) | `…/sounds/voice/soldier/<art>_<sprache>_<nr><variante>.ogg` |
| Zeitplan des Intros | `…/assets/kingdomsatwar/intro/intro.json` |
| Sound-Ereignisse | `…/assets/kingdomsatwar/sounds.json` |

## Die Erzählerstimme (seit 1.0 Beta 17: ZONOS3-Mini)

Der Nutzer hat sie aus mehreren Hörproben gewählt: die künstliche Stimme „Wolfgang“ (Deutsch, im Englischen „Rupert“), die zum freien
Sprachmodell [ZONOS3-Mini](https://github.com/Zyphra/ZONOS3-Mini) von Zyphra (Apache-2.0) gehört. Drei Schritte, die Skripte liegen in
`narrator/`:

1. `sprechen.py sprechen` – der Server des Modells spricht jede Zeile fünfmal: erzählend statt vorlesend (`delivery.conversational`),
   dazu ein wenig Stimmung aus der Regieanweisung der Zeile (`style` in `lines.py`). Einstellungen: `sprechen.json`.
   Wörter, die das Modell im Deutschen falsch ausspricht (langes ö klang wie ü, „See“ englisch), stehen dort unter `aussprache` in
   Lautschrift; das versteht nur das Netz `gguf/backbone-ptq-edit.gguf`. Kontrolliert wird die Aussprache mit einem Lauterkenner
   (`wav2vec2-lv-60-espeak-cv-ft`) gegen espeak-ng und mit den Formanten der ö-Laute.
2. `sprechen.py messen` – Whisper hört alles ab, und Praat misst Tonhöhe, Umfang, Jitter und Rauheit; am besten ist, was fehlerfrei zu
   verstehen ist und den Messwerten echter Sprecher am nächsten kommt. `waehlen.py` legt die besten Aufnahmen zurecht.
3. `finish.py` – die fertigen Dateien. Die Aufnahmen bleiben **fast unbearbeitet** (`tts.natur_narrator_chain`): Verdichter, Zischlaut-Filter
   und Hall hatten vorher wie „Autotune“ geklungen. Dazu kommt, was der Maschine fehlt: vor längeren Sätzen ein leiser, echter **Atemzug**
   (`atem.npz`, 14 Atemzüge aus gemeinfreien LibriVox-Lesungen des Sprechers „Karlsson“) und die Stille eines kleinen Raums.

Ohne Grafikkarte dauert das Sprechen etwa zwölfmal so lang wie die Aufnahme; verteilt auf 18 Rechner von GitHub waren alle 306 Aufnahmen
in 45 Minuten fertig. Musik und Zeitplan entstehen danach lokal: `build_audio.py --only music --work <ordner>` mit einer Kopie von
`narrator/narration_timing.json` in `<ordner>`.

Ohne vorab gesprochene Zeilen spricht `build_audio.py` den Erzähler als Ersatz mit Piper (siehe unten).

## Benötigt

* Python 3 mit `pip install piper-tts mido numpy scipy soundfile pyloudnorm librosa matplotlib`
  und `pip install --no-deps tinysoundfont` (ohne `--no-deps` will es PyAudio installieren, das hier nicht gebraucht wird)
* `ffmpeg` mit libvorbis
* Ein Ordner mit den Modellen (werden **nicht** im Repository gespeichert):
  * `de_DE-thorsten_emotional-medium.onnx` + `.onnx.json` – deutsche Soldaten (Emotionen „neutral“ und „angry“)
  * `en_US-libritts_r-medium.onnx` + `.onnx.json` – englische Soldaten (und der Piper-Ersatz für den Erzähler)
  * `de_DE-thorsten-high.onnx` + `.onnx.json` – nur für den Piper-Ersatz des Erzählers
  * `FluidR3_GM.sf2` – Soundfont für die Musik (Chor, Celesta, Orgel, Flächen, Klavier)
* Das Filmorchester (`KAW_ORCHESTER`): [VSCO 2 Community Edition](https://github.com/sgossner/VSCO-2-CE) und
  [VCSL](https://github.com/sgossner/VCSL) von Versilian Studios (CC0), mit `orchester_packen.py` verkleinert

  Die Stimmen gibt es unter <https://huggingface.co/rhasspy/piper-voices> (Ordner `de/de_DE/thorsten/high`,
  `de/de_DE/thorsten_emotional/medium`, `en/en_US/libritts_r/medium`), den Soundfont z. B. im
  Debian/Ubuntu-Paket `fluid-soundfont-gm` (`/usr/share/sounds/sf2/FluidR3_GM.sf2`).

## Erzeugen

```bash
python3 tools/audio/build_audio.py --models /pfad/zu/den/modellen
# oder
KAW_AUDIO_MODELS=/pfad/zu/den/modellen python3 tools/audio/build_audio.py
```

Optionen:

* `--only narration,music,voices` – nur einzelne Teile neu erzeugen. Wird nur die Musik neu gebaut,
  nimmt das Skript die gespeicherten Längen der Erzählerzeilen aus dem Arbeitsordner.
* `--work /pfad` – Ordner für Zwischendateien (Standard: `build/audio-work`): MIDI-Datei der Musik,
  einzelne Instrumentenspuren, Spektrogramme, Messbericht `report.json`, Zeitplan `timeline.json`.

Die Sprachsynthese enthält Zufall – jede Neuerzeugung klingt minimal anders. Darum wird der Zeitplan in `intro.json`
immer passend zu den neuen Dateien berechnet.

## Wie es funktioniert

* **Texte:** `lines.py` (Erzähler und Soldaten). Angezeigter Text und gesprochener Text können sich
  unterscheiden (Schlüssel `de_tts` / `en_tts`), falls ein Wort falsch ausgesprochen wird.
* **Soldaten:** Piper, mit eigenen Pausen an Doppelpunkt, Gedankenstrich und Satzende; dazu sanfter EQ, leichte Kompression und ein
  Hauch Raum (`tts.soldier_chain`), Lautheit **-15 LUFS**, True Peak unter -1,5 dBTP. Der Erzähler liegt bei **-16 LUFS**.
* **Piper-Erzähler (Ersatz):** Deutsch Thorsten, Englisch LibriTTS-R-Sprecher **680** (ausgewählt mit `select_speaker.py` aus über 220
  gemessenen Sprechern).
* **Musik des Intros:** `intro_musik.py` – Filmmusik in d-Moll, 72 Schläge in der Minute, deren Strophe und Refrain in jedem Abschnitt
  anders wiederkehren; nach dem letzten Wort vier Takte volles Orchester zu den Schlussbildern, dann der Titel in **D-Dur**. Gesungen wird
  nicht. Es spielt das **Filmorchester** (`filmorchester.py`: echte, freie Orchester-Aufnahmen, dazu tiefe Schläge, dunkle Rufe und
  anschwellende Becken), gemischt im Raum (`raumklang.py`: jedes Instrument an seinem Platz, gefiltert wie an einem echten Kopf). Während
  gesprochen wird, bleibt die Musik im Hintergrund (höchstens -24,5 LUFS), in den Pausen darf sie aufblühen.
* **Zeitplan:** Jede Zeile beginnt auf einem Schlag der Musik, jeder neue Abschnitt und die letzte
  Zeile auf einem Taktanfang. Deutsch und Englisch verwenden dieselben Startzeiten (jeweils genug
  Platz für die längere der beiden Fassungen), so passt eine einzige Musik zu beiden Sprachen.

## Lizenzen und Danksagung (für die README)

> **Erzählerstimme:** erzeugt mit dem freien Sprachmodell [ZONOS3-Mini](https://github.com/Zyphra/ZONOS3-Mini) von Zyphra (Apache-2.0)
> und seinen Stimmen „Wolfgang“ und „Rupert“; die Atemzüge stammen aus gemeinfreien LibriVox-Lesungen des Sprechers „Karlsson“.
> **Soldatenstimmen:** erzeugt mit der freien Sprachsynthese [Piper](https://github.com/rhasspy/piper).
> Deutsche Stimmen: [Thorsten-Voice](https://github.com/thorstenMueller/Thorsten-Voice) von Thorsten Müller (CC0).
> Englische Stimmen: Piper-Stimme „libritts_r“, trainiert auf [LibriTTS-R](https://www.openslr.org/141/)
> (CC BY 4.0, Y. Koizumi u. a.; Sprecher 680, 248 und 788).
> **Musik:** eigene Kompositionen, gespielt mit den Orchester-Aufnahmen „VSCO 2 Community Edition“ und „Versilian Community Sample
> Library“ von Versilian Studios (CC0) und dem Soundfont FluidR3_GM von Frank Wen (MIT-Lizenz).
> **Raumklang der Musik:** Messungen am Kunstkopf KEMAR von Bill Gardner und Keith Martin (MIT Media Lab, 1994).

## Umgebungsklänge der Biome (`ambience.py`)

`ambience.py` erzeugt alle Klangteppiche und Einzelklänge der Biome ohne Aufnahmen – nur aus Rauschen und Tönen
(Bausteine in `ambience_dsp.py`): Wind mit Böen und Pfeifen, Laub und Schilf, Grillen, Grashüpfer, Hummeln, Vogelstimmen
(Amsel, Meise, Fink, Kuckuck, Specht, Waldkauz, Nachtigall, Krähe, Möwe, Brachvogel, Rohrdommel, Bussard, Lerche), Frösche
und Unken, Brandung, Lagune, Moor, Glut, Lava, Eis, Gewitter, Höhlentropfen, das Dröhnen und Flüstern der Schattenwelt.
Die Teppiche sind kreisförmig berechnet (Rauschen, Steuerkurven, Ereignisse und Hall laufen über das Ende hinaus wieder am
Anfang weiter) und schließen deshalb ohne Naht.

```bash
python3 tools/audio/ambience.py                     # alles neu (etwa eine Minute)
python3 tools/audio/ambience.py --only leaves,bird_owl --preview /tmp/spektren
```

Es schreibt die `.ogg`-Dateien nach `…/sounds/ambient/`, die Einträge `ambient.bed.*`/`ambient.spot.*` in `sounds.json`
und `registry/AmbientSounds.java`. Welche Klänge wo erklingen, steht in `world/ambience/AmbienceProfiles.java`.

## Stimmen der Wesen der Leere (`void_creatures.py`)

`void_creatures.py` erzeugt die Stimmen der vier Wesen der Leere aus denselben Bausteinen: das nasse Gurgeln und das
anschwellende Ansaugen des Leerenschlunds, das kristallene Summen, Erwachen und Aufladen des Splitterwächters, das
zerhackte Knistern, Flackern, Zerfallen und Springen des Zerrlings (Körner, die springen und sich wiederholen, grob
abgetastet) und die gleitenden Rufe des Sternenrochens. Dazu der **Zerbrochene König**: ein tiefes, trauerndes
Summen wie von einem fernen Chor (Sägezahn durch Vokal-Formanten), brechender Marmor mit kurzem Stöhnen, ein gewaltiger,
rauer Schrei, das Erwachen (Trümmer klicken immer schneller zusammen, ein Chor schwillt an und bricht hell auf), das
schwere Fauchen des Wischhiebs, der Schwerkraftbruch (ein schwebendes Anschwellen, nach 2,1 Sekunden ein donnernder
Schlag – genau, wenn die Hände zusammenschlagen), das Brausen des Sternenstrahls und sein Zerfallen in einer Kaskade aus
zerspringendem Kristall. Wo Vanilla-Klänge passen (Biss, Schritte, splitternder Amethyst, Treffer), verweist
`sounds.json` nur auf sie.

```bash
python3 tools/audio/void_creatures.py [--preview /tmp/spektren]
```

Es schreibt die `.ogg`-Dateien nach `…/sounds/entity/void/` und die Einträge `entity.<wesen>.<klang>` in `sounds.json`.

## Klänge der Wesen und Bosse (seit 1.1.3/1.1.4)

Jedes Klangereignis gehört genau **einem** Skript; es schreibt nur seine eigenen Einträge in `sounds.json` (die
Untertitel bleiben). Alle Klang-Skripte kennen `--only name …` (nur diese Klänge neu, die übrigen Dateien bleiben) und
die meisten `--preview /pfad` (Spektrogramme und `.wav` zum Prüfen).

| Skript | Wesen |
|---|---|
| `dragon_sounds.py` | die Drachen (das Zirpen der Schlüpflinge, Wachsen, Schwingen, Schritte, Biss, Fressen, Atem aller sechs Elemente, das Ei) |
| `dragon_voices.py` (seit 4.0.5) | die Stimmen der Drachen nach ihrem Element – Feuer, Eis, Blitz, Natur, Erde, Wasser und Schatten (Nyxar) – je Ruhe, Schmerz, Tod und Gebrüll (`sounds/entity/dragon/<element>_*`) |
| `boss_voices.py` (seit 4.0.7) | die Stimmen der Bosse in Menschengestalt – Zyklop, Malleus, Zerbrochener König, Phasmor, Seelenhirte, Raubritter, Kantor, Ignara, Meerhexe, MissMystik, Asteria (`sounds/entity/voice/`; ihre übrigen Klänge bleiben bei ihren Skripten) |
| `spell_voices.py` (seit 4.0.9) | Zauberrufe und Beschwörungen der Zauberer, die bis 4.0.8 mit der Stimme des Illager-Magiers zauberten – Malachor, Manuel, Knochenrufer, Gruftkönig, Sandpharao, Schattenarchivar (`sounds/entity/voice/`, gebaut wie die der Erzmagier aus `mage_voices.py`) |
| `creature_voices.py` (seit 4.0.8) | die Stimmen der Ungeheuer – Mottenkönigin, Quetzara, Steinhüter, Yeti, Basilisk, Sternenweberin, Weltenfresser, Riffkoloss, Kraken, Höhlentroll (mit Schnarchen und Gebrüll des Trollvaters), Scherbenwächter und seine Splitter, Irrlicht (`sounds/entity/voice/`; die großen mit den Stimmen der Drachen aus `dragon_voices.py`; ihre übrigen Klänge bleiben bei ihren Skripten) |
| `mage_voices.py` (seit 4.0.6) | die Stimmen der sechs Erzmagier – Ignatius, Fulgor, Gorvan, Isolde, Sylvana, Marena – je Ruhe (geraunte Formeln, „hm“, Atemzug, Geflüster), Schmerz, Tod, Zauberruf und Beschwörung (`sounds/entity/mage/<element>_*`) |
| `sea_boss_sounds.py` | Kraken (Biss, Tinte, Schlag, Woge, Strudel), Karkinos, Nyxar (die Stimmen von Kraken und Karkinos seit 4.0.8 in `creature_voices.py`) |
| `creature_sounds.py` | Höhlentroll, Lindwurm, Hirsch, Urelch, Gans, Flamingo (Schmerz, Tod), Moorschnapper, Hai, Anglerfisch, Mantarochen, Riesenkrabbe (Schritt), Leuchtqualle (Schmerz, Tod), Leerenschlund (Biss, Schmerz, Tod), Kommandostab |
| `dungeon_voices.py` (seit 4.0.2) | die 23 Wesen der Dungeons und Kerker – Spinnen, Gruft, Dornwicht, Pilze, Uhrwerk, Schlackengolem, Runenwächter, Hammerknecht, Gorrak, Manuel – je Ruhe, Schmerz, Tod und Schritt (`sounds/entity/dungeon/`), Manuels Lachen |
| `wild_voices.py` (seit 4.0.3) | 20 Wesen aus Wildnis, Wüste und Meer – Asterion (dazu Gebrüll und Schnarchen), Sandpharao, Sandgeist, Skarabäus, Schakalwächter (dazu Heulen), Eisspinne, Frostgeist, Frostpanzer, Korallengolem, Muschelkrieger, Tiefenaal, Schlickkrake, Mondfalter, Nachtschwinge, Rußschwinge, Funkenkobold, Rankling, Kristallkriecher, Gartenhüter (dazu Schrei), Sternspinnling (`sounds/entity/wild/`) |
| `folk_voices.py` (seit 4.0.4) | die Menschen – eine Männer- und eine Frauenstimme (Ruhe, Schmerz, Tod, Ja, Nein), Soldaten (seit 4.0.6 mit Kampfschrei), Banditen – und die Wesen der Nacht: Vampir, Malachor (dazu Lachen), Schattenarchivar, Schattenpirscher, Klagegeist (dazu Schrei), die Geister im Geisterdorf, Kapitän Schwarzflut, Umbrer, Goblin-Händler, Spiegelbild (`sounds/entity/folk/`) |
| `monster_sounds.py`, `beast_sounds.py`, `sea_creatures.py`, `void_creatures.py`, `kraken_sounds.py` und die Skripte der Bosse | die übrigen eigenen Klänge |
| `../sound_events.py` | Verweise auf Klänge von Minecraft, wo sie gut passen (Wildschwein, Schneeleopard, Rüstung der Soldaten …) |

**Lautheit:** Die neueren Skripte pegeln nach Lautheit (`fit_lufs` in `dragon_sounds.py`, LUFS mit sanftem Begrenzer),
die älteren nach Effektivwert (`fit_level`); sehr kurze, harte Klänge, die dabei zu leise blieben, stehen dort in `LUFS`.

**Kleine Lautsprecher:** Sehr tiefe Klänge (schwere Schritte, Aufschläge, Gebrüll riesiger Wesen) verlieren auf Laptops,
Fernsehern und manchen Kopfhörern fast alles. Die Skripte führen sie in `AUDIBLE`; `ambience_dsp.audible_bass` gibt
ihnen dann so viele Obertöne ihres Basses, dass oberhalb von 200 Hz höchstens 8 dB Lautheit verloren gehen – das Ohr hört
den tiefen Grundton daraus wieder hinzu.

## Ein Maß für alle Klänge (`klangmass.py`, seit 4.0.0)

Jedes Skript pegelt nach seinen eigenen Zielen. Damit am Ende nichts zu laut oder zu leise ist, misst `klangmass.py` jede
Klangdatei, ordnet jedes Ereignis aus `sounds.json` einer **Art** zu und prüft, ob es im Bereich dieser Art liegt:

| Art | Ziel | Bereich | was |
|---|---|---|---|
| Stimme | −15,5 | −20 … −11 | Rufe, Grunzen, Zischen, Lachen |
| Gebrüll | −12 | −16 … −8,5 | Brüllen, Erwachen, Heulen, Kreischen, Hörner |
| Schmerz | −13 | −17 … −9,5 | |
| Tod | −12,5 | −16,5 … −9 | |
| Angriff | −13 | −18 … −8,5 | Bisse, Hiebe, Würfe, Zauber, Aufschläge |
| Schritt | −17,5 | −23 … −12,5 | |
| Flügel | −14,5 | −20 … −10 | |
| Umgebung | −14,5 | −20,5 … −9,5 | einzelne Klänge der Biome |
| Teppich | −23 | −27 … −19,5 | Umgebungsschleifen (integriert) |
| Gerät | −13,5 | −19,5 … −8,5 | Blöcke, Gegenstände |
| Sanft | −22 | −30 … −14 | mit Absicht leise: Summen, Ticken, Schrollis warme Klänge |
| Musik | −20 | −22,5 … −17,5 | integriert |
| Erzähler, Sprache | −11,5 | −14,5 … −9 | nur geprüft, nie verändert |

Gemessen wird die **Lautheitsspitze** in LUFS: die K-gewichtete Lautheit (BS.1770) im lautesten 100-ms-Fenster – so zählt ein
kurzer Klick oder Schritt nicht weniger, nur weil er kürzer ist als das 400-ms-Fenster der Momentan-Lautheit. Teppiche und
Musik misst es über die ganze Länge.

```bash
python3 tools/audio/klangmass.py            # Bericht
python3 tools/audio/klangmass.py --check    # Fehlercode 1, wenn etwas außerhalb liegt, fehlt oder keinen Untertitel hat
python3 tools/audio/klangmass.py --apply    # Ausreißer angleichen
```

`--apply` verschiebt ein Ereignis, das im Mittel außerhalb liegt, als Ganzes knapp in seinen Bereich, holt einzelne
Abwandlungen heran, die mehr als 4,5 dB von ihren Geschwistern abweichen, und begrenzt jede Datei auf −1 dBTP; die Datei wird
dafür einmal neu kodiert. Die Klänge von PatPat (LGPL-3.0) bleiben unberührt. **Nach jedem Skript, das Klänge neu schreibt:
einmal `--apply`.**

Wie weit man ein Wesen hört, regelt der Code: `getSoundVolume()` über 1 verlängert die Reichweite (16 Blöcke mal Lautstärke),
ohne den Klang lauter zu machen. Seit 4.0.0 gilt: große Wesen (Mammut, Höhlentroll, Minotaurus, Splitter- und Runenwächter,
die Mini-Bosse) 1,6, größere (Yeti, Riesenschildkröte, Urelch, Zentaur, Werwolf, Leerenschlund) 1,3, die Drachen-Bosse 3,0.

## Natürlichere Bausteine (`natur.py`, seit 4.0.1)

Die älteren Skripte bauen Stimmen aus Sägezahn oder Pulsen durch feste Formanten – das klingt sauber, aber oft nach Gerät.
`natur.py` ahmt nach, **wie** ein Klang entsteht, und jedes Skript kann es mit `import natur` nutzen:

| Baustein | was |
|---|---|
| `stimme(dauer, seed, f0=[(s, Hz)…], vokale=[(s, "a")…], …)` | Stimmlippen Puls für Puls (Glottis nach Klatt) mit Jitter, Shimmer, Hauch, Rauheit, Unterharmonischen und Knarren am Ende; darüber ein Vokaltrakt aus gleitenden Formanten, der mit `groesse` wächst, wahlweise mit Nase |
| `knurren(dauer, seed, puls=30, …)` | langsame, unregelmäßige Pulse mit viel Atem, der Mund fast zu – Werwolf, Greif |
| `atem(…)` | Ein- und Ausatmen, Schnauben |
| `pfiff(dauer, seed, f=[(s, Hz)…], …)` | eine Silbe aus der Syrinx: fast reiner Ton mit Zittern, Obertönen, die mit der Lautstärke wachsen, Flattern und Luft – Eule, Kuckuck, Nachtigall |
| `aufschlag(werkstoff, seed)` | Modalsynthese: Stein, Holz, Metall, Knochen, Erde, Fleisch, Panzer |
| `schritt(seed, gewicht, boden, fuss)` | Stoß ohne Ton, zweites Aufsetzen, Rascheln und Körner des Bodens, Schleifen |
| `raum(x, ort)`, `entfernung(x, meter)` | Hall nach Ort (Feld, Wald, Höhle, Halle, unter Wasser); die Luft schluckt in der Ferne die Höhen |
| `folge([klang, pause, …])` | Klänge und Pausen hintereinander |

Bewährte Einstellungen stehen in den Skripten: Eule, Kuckuck, Nachtigall, Krähe, Möwe, Rohrdommel (`ambience.py`), Uhu, Rabe,
Flamingo, Greif (`beast_sounds.py`), Hirsch und Höhlentroll (`creature_sounds.py`), Werwolf (`monster_sounds.py`), die Wesen
der Dungeons (`dungeon_voices.py`).

**Was sich bei den Dungeon-Stimmen (4.0.2) bewährt hat** – die Hörprobe hat jeden Fehlgriff benannt:

* **Metall** nicht als Glocke: ein kurzes Klirren mit unharmonischen Teiltönen (1 : 1,59 : 2,27 : 3,13), die in etwa 20 ms
  verklingen (`klirr`), schwere Teile dumpf (`blech`) – lange, harmonische Teiltöne hört es als „Ding“ oder Telefon.
* **Ticken** gleichmäßig als Tick – Tack mit zwei Tonhöhen und etwas Nachklang; unregelmäßige Klicks klingen nach Regen oder
  Fingerschnippen. Surrende Zahnräder als Rauschen mit Zahn-Modulation, nicht als Ton – Töne hört es als Musik.
* **Knochen** trocken und tief gedämpft (`knochenschlag`), sonst klingen sie wie Glas.
* **Holz** knarrt mit Resonatoren bei 35 bis 120 Hz und wenig Zittern (`holzknarren`) – zu tief und zu unruhig klingt es wie
  Rülpsen.
* **Nasses** (Pilze): ein Riss mit Matsch statt eines Wischers nach oben – der klingt wie eine Peitsche.
* **Federn und Brocken** nicht nachklingen lassen: eine Feder als reiner Ton oder Steine, die ausklingen, hört es als Musik
  (eine Tonfolge wie auf dem Xylophon) – unharmonische Teiltöne und eine kurze Hüllkurve.
* **Schreie** rau und hauchig, nicht tief mit Unterharmonischen – sonst wird aus dem Schmerzschrei einer Spinne ein Rülpsen.

**Und bei Wildnis, Wüste und Meer (4.0.3, `wild_voices.py`):**

* Ein **Knurren** aus `natur.knurren` hört die Hörprobe bei einem großen Wesen (Werwolf, Greif) als Knurren, bei einem kleineren
  Kopf (Schakal) als **Rülpsen** – auch nasal oder rollend. Hecheln und ein kurzes Fauchen durch die Zähne gehen.
* Ein **Schnauben** ohne seinen tiefen Stoß (Hochpass 250 Hz), sonst „Explosion“; ein **Zischen** gleichmäßig, ohne das
  Flattern der Nüstern, sonst „Krähe“.
* **Tiefe Stimmen** (unter 100 Hz) mit Rauheit werden schnell zu „Bauchgrummeln“ oder „Furz“; lieber 110–190 Hz.
* **Laub** aus vielen kleinen Knacksern (`laub`), nicht aus gleitendem Bandrauschen; **Zweige** kurz (12 ms), sonst eine Tonfolge.
* Ein **Knackser-Schauer** auf einen Schlag gelegt klingt wie ein Feuerwerk.
* Was mit Absicht hart bleibt (Manuels Würfel), steht in `klangmass.py` unter `ANSCHLAG_GEPRUEFT`.

**Und bei Menschen und Wesen der Nacht (4.0.4, `folk_voices.py`):**

* **Flüstern** ist Atem ohne Stimme: Rauschen durch den Trakt (`fluester_silbe`), ab und zu ein „s“ oder „sch“. `natur.stimme`
  mit `hauch` nahe 1 flüstert nicht – die Stimmlippen schwingen weiter, nur mit Rauschen darüber, und lange Folgen davon hört
  die Hörprobe als **Musik**; gefiltertes Rauschen allein (`whisper`) als Geräusch.
* Kurze, nasale Silben mit klarem Einsatz („ja“, „nä“) werden bei kleinen Köpfen und hohen Stimmen zur **Ente**: ein hörbares
  „h“ davor (`natur.atem`, 40–50 ms) und hellere Vokale („e“ statt „a“) helfen.
* Ein **durchgehendes Gleiten** der Tonhöhe auf einem gesummten „m“ klingt wie eine Feder („Boing“) – fragend erst am Ende
  hinauf; ein dumpfer Aufschlag nach einem langen Ton wird zur **Trommel**.
* Weiches Lachen braucht einen **weichen Einsatz** (sonst „Klopfen“), ein Klagegeist einen gleichmäßigen Atem statt Stößen
  (sonst „Krähe“).

**Und bei den Drachen (4.0.5, `dragon_voices.py`):**

* **Groß klingt nicht tief:** Ein Gebrüll um 110–170 Hz durch einen riesigen Rachen (`groesse` 2–2,7) hörte die Hörprobe als
  Furz, Motorrad oder Geräusch – die alte Stimme (Pulse um 50–140 Hz) als Motor und Explosion. Am natürlichsten klang ein Gebrüll
  um 220–300 Hz durch einen mittelgroßen Rachen (1,5–1,9), rau (0,5–0,9), stark gehaucht (0,6–0,85), mit wenig Unterharmonischen
  (0,1–0,2) und einem leichten Zittern (3 % bei 6,5 Hz); die Größe kommt von einem Knurren darunter (`natur.knurren`, Rachen 1,6),
  dem Atem und dem Hall.
* Ein **Knurren in Ruhe** mit kleinem Rachen (1,35); mit großem (1,7 und mehr) klang es wie ein Motorrad.
* Ein **geschlossenes „hmm“** hörte die Hörprobe als Geräusch, ein **hoher Ruf** um 285 Hz als Taube; tiefes Grollen (braunes
  Rauschen) unter dem Kies der Erde als Furz.
* Mit **viel Hall** wird aus einem langen Todesschrei Musik.

**Und bei den Erzmagiern (4.0.6, `mage_voices.py`; der Kampfschrei in `folk_voices.py`):**

* **Kein Rauschen als Zauber:** Ein steigendes oder fallendes Rauschen unter der Stimme (der „Zauber“) hörte die Hörprobe als
  schwappendes Wasser, Geräusch, Knall oder Explosion. Die Magie tragen das Element (leise, 0,1–0,14) und die Stimme selbst.
* **Rufe nicht zu kurz:** Ein „ha!“ von 0,26–0,34 s mit hartem Einsatz (12 ms) klang wie Knall oder Grunzen; mit 0,42–0,52 s,
  weichem Einsatz (30 ms) und einem „h“ davor hört sie es als Sprechen.
* **Frauenstimmen nicht rau und nicht lange hoch:** Ein hohes „hya“ oder ein Todesschrei, der lange um 350–400 Hz bleibt, klang
  wie eine Krähe – gleich ob rau oder gehaucht; ein Schrei, der bald fällt, nicht. Mit 192 Hz und großem Trakt (0,9) hörte sie
  eine Frau als Mann (jetzt 200 Hz, 0,86).
* **Tiefe Stimmen weich einsetzen:** Gorvans Silben (95 Hz) mit hartem Einsatz, ein kurzes „m“ oder ein „h“ vor dem Ruf klangen
  wie ein Knall; weicher Einsatz (45 ms), Hochpass 110 Hz und kein Kies darunter halfen.
* **Viele Blasen** klingen nach Geräusch – Wasser darf rauschen (Bandrauschen in Wellen) mit nur wenigen Blasen.
* **Ein Kampfschrei braucht Silben:** Ein einziger, lang gehaltener Vokal – tief und rau – hörte sie als Hund, hoch geschrien als
  Krähe; zwei Silben („hu-raah!“), die zweite um 210 Hz und kaum rau, als Sprechen.

**Und bei den Bossen in Menschengestalt (4.0.7, `boss_voices.py`):**

* **Keine Rüstung, keine Glocke unter der Stimme:** Jeder Ton einer Plattenrüstung – auch gedämpft und mit Kettenhemd – hörte die
  Hörprobe als Glocke („Ding“), mehrere im Takt als Musik, dumpfe Schläge nacheinander als Trommel. Wer Rüstung trägt, klingt nur
  mit seiner Stimme; wer fällt, fällt auf Erde (`aufschlag("erde")`).
* **Steine nicht im Takt:** Gleiche Brocken (`stein`) in gleichem Abstand klangen wie Musik, ein einzelner unter einem Schmerz wie
  eine Explosion – lieber rieselnder Staub (`sand`) und wenige Brocken in unregelmäßigem Abstand.
* **Ein großes Wesen brüllt wie ein Tier:** Malleus' menschlich tiefes Brüllen (120–200 Hz) klang wie ein Geräusch; wie die
  Drachen (um 200 Hz, weiter Rachen 1,55, rau 0,75, gehaucht 0,65, Zittern, Knurren und Atem darunter) natürlich (−0,17 statt −0,32).
* **Kein „h“ aus einem großen Rachen vor einem kurzen Ruf:** Der Wurf des Zyklopen mit einem „h“ davor oder höher gerufen hörte
  sie als Furz (bis 0,91); als langes Grunzen wie vor Schmerz, nur mit offenem Mund, als Grunzen und Stöhnen.
* **Eine gesummte Melodie ist Musik:** Hoch und nasal klang sie wie eine Mücke, tiefer immer noch wie Musik – für die Ruhe lieber
  „hm“, „mh-hm“ oder einen Seufzer; ein fragendes „hm?“ um 270 Hz wurde zum „Boing“.
* **Hohl heißt nicht nur Atem:** Ein Klagen oder Schrei fast nur aus Hauch (`hohl`) hörte sie als Schnauben oder gar nicht als
  Stimme – im Schrei mehr Stimme (`hauch` 0,6) und den Atem daneben.

**Und bei den Ungeheuern (4.0.8, `creature_voices.py`):**

* **Große Ungeheuer rufen wie Drachen:** Weltenfresser, Kraken, Riffkoloss, Steinhüter, Yeti und Trolle mit `dragon_voices.ruf`
  und eigenem Grundton (195–235 Hz) klangen am natürlichsten (Riffkoloss in Ruhe −0,05, Gebrüll −0,07); tiefer (175 Hz) durch
  einen größeren Rachen mit großem Hall hörte die Hörprobe als Explosion oder Fahrzeug. Größe kommt aus Knurren, Atem und Hall.
* **Kein kurzes, tiefes Brummen:** `koralle_brummen` um 90 Hz als Schmerz klang wie ein Furz (bis 0,67) – lieber ein kurzer,
  rauer Aufschrei wie bei den Drachen, darunter das Beiwerk (Splitter, Knirschen).
* **Steine klingen nach Musik, auch rasch verklingend:** Im Tod lieber ein Aufschlag auf Erde und rieselnder Staub. Und kein
  Kies unter einem langen Schrei – das ist Rauschen.
* **Blasen nicht unter einem Walruf** (Magenknurren), ein Schritt im Schnee nicht als Fall eines Körpers (Explosion).
* **Flügelschläge langsam:** 14–18 Schläge je Sekunde unter einem Schrei klangen wie ein Maschinengewehr, 6–12 natürlicher.
* **Ein Verlöschen weich einsetzen:** ein Luftstoß mit hartem Einsatz war eine Peitsche, ein weiches „fff“ (Atem durch „u“,
  60 ms Einsatz) ein Seufzer.
* **Schritte:** Der Schritt des Steinhüters (dumpfer Aufprall und Geröll, `keeper_sounds.step`) klang am natürlichsten (−0,04);
  Schritte aus `natur.schritt` auf Kies, Erde oder Stein hörte sie als Knall, die der Steinwesen als Klopfen an der Tür.

**Und bei den Zauberern (4.0.9, `spell_voices.py`):**

* **Geflüstert ohne langen Atem am Ende:** Eine geflüsterte Beschwörung, die in einem langen „aaah“ endet, mit gleichmäßig
  flatternden Seiten darunter, hörte die Hörprobe als Musik; endet sie in einem kurzen geflüsterten Ruf („s“ und „haa“), ohne
  Seiten, als Sprechen.
* **Hohle Stimmen nicht zu tief:** Die hohle Beschwörung aus `raunen` klang um 92 Hz natürlicher als um 78 Hz.

## Musik der Welten (`world_music.py`, seit 4.0.10)

Neun Stücke, je etwa zwei Minuten, für die Oberwelt (Tag und Nacht), den Nether, das End und die fünf Welten der Mod – im Code
komponiert wie die Musik des Intros (`intro_musik.py`) und der Schöpfung (`creator_music.py`), seit 1.0 Beta 17 vom Filmorchester gespielt:

```bash
python3 tools/audio/world_music.py --sf2 /usr/share/sounds/sf2/FluidR3_GM.sf2 [--only nether end …] [--pruefen]
    [--out ORDNER --wav ORDNER --keine-json]   # zum Probehören außerhalb der Mod
```

Akkordfolgen und Melodien stehen als Text in der Partitur (`"D | G | Bm | A"`, `"A4:1 D5:1 F#5:1.5 E5:.5 | …"`); `--pruefen`
prüft vor dem Spielen jeden Takt auf seine Länge, jede lange Melodienote auf ihren Akkord und alle gehaltenen Töne auf
Reibungen (kleine Sekunde, kleine None). Im Spiel wählt `client/music/WorldMusic` sie im Wechsel mit der Musik von Minecraft
(siehe docs/BURG.md).

**Was die Hörprobe dabei lehrte (Runde 53 bis 56):**

* **Soloinstrumente statt Streichersatz:** Melodien in Flöte, Cello, Horn, Englischhorn, Oboe oder der langsamen Geige lagen
  weit von „billiger MIDI-Musik“, Melodien im Streichersatz („Strings“) und mit Celesta in Oktaven nah daran.
* **Keine Orgel, keine Synthesizer-Flächen:** Die Kirchenorgel hörte sie als Hammondorgel; Halo-Fläche und Vibraphon klangen
  nach Computerspiel. Langsame Streicher, ein hohes Klavier und Celesta tragen die Leere besser.
* **Kräftig anschlagen, leise mischen:** Ein leise angeschlagenes Klavier wählt im Soundfont die dumpfen Proben und klingt wie
  ein E-Piano; da die Mischung jede Spur ohnehin auf ihren Pegel bringt, schlagen Klavier und Solisten kräftiger an.
* **Kein Tiefbass-Dröhnen:** Taiko, Bass und Tuba bekommen einen Hochpass, sonst lagen unter 80 Hz nur 4–6 dB unter der
  Gesamtenergie (Nether, Abgrund).
* **Die Beschreibung muss stimmen:** Der Abstand zur Verwechslung hängt an der Beschreibung – nach dem Umbesetzen sank er
  scheinbar, bis die Beschreibung die neuen Instrumente nannte. Die Nähe zur Verwechslung selbst (passt − abstand) ist das
  ehrlichere Maß.

## Musik der Kämpfe (`battle_music.py`, seit 4.0.11)

Fünf Kampfthemen in je zwei Stufen und ein Siegesklang, mit den Hilfen der Weltmusik (`world_music.Stueck`, dazu Schlagzeug-Spuren
mit dem Orchester-Set):

```bash
python3 tools/audio/battle_music.py --sf2 /usr/share/sounds/sf2/FluidR3_GM.sf2 [--only battle_dragon_1 victory …] [--pruefen]
    [--out ORDNER --wav ORDNER --keine-json]
```

Stufe 2 hat dieselbe Form wie Stufe 1, nur schneller und voller – so klingt der Wechsel mitten im Kampf wie ein Einsatz des
Orchesters. Im Spiel wählt `client/music/BattleMusic` das Thema nach der Bossleiste (siehe docs/BURG.md).

**Was die Hörprobe dabei lehrte (Runde 57 bis 59):**

* **Trompeten nicht über die Hörner:** Eine Oktave über dem Thema klangen sie grell und nach Videospiel; in der Lage der Hörner
  machen sie den Klang voller, ohne zu schreien.
* **Marschtrommel sparsam:** Eine kleine Trommel in jedem Takt mit Fanfare hörte sie als Videospielmusik; in jedem zweiten Takt,
  dazwischen nur Basstrommel und ein Schlag auf die Vier, und Pauken statt mehr Trommel in Stufe 2.
* **Kein Dauerfeuer in der Tiefe:** Taiko in Achteln oder Sechzehnteln über tiefem Blech grollte wie ein Motor; wenige
  Schläge und unten etwas weniger reichen für die Wucht.

## Hörprobe (`hoerprobe.py`, seit 4.0.1)

Die Klänge entstehen ohne Kopfhörer. Als Ohr dienen zwei vortrainierte Netze, die auf GitHub laufen (sie brauchen Internet und
viel Platz; lokal genügt das Lesen des Ergebnisses):

* **AST** (auf AudioSet trainiert, 527 Klassen): Was meint es zu hören? „erkannt“ ist die Wahrscheinlichkeit der Zielklassen
  (etwa „Owl“, „Hoot“), „kuenstlich“ die der Klassen, die nach Technik klingen (Sinuston, Synthesizer, Sound effect …).
* **CLAP** (Klang und Text im selben Raum): „natur“ – klingt es eher nach einer Aufnahme draußen als nach einem erzeugten
  Klang? „abstand“ – passt die Beschreibung besser als die stärkste Verwechslung („gunshots“, „a car horn“ …)? „naehe“ – wie
  ähnlich ist es einer echten Aufnahme (Kosinus der Klangmerkmale)?

```bash
python3 hoerprobe.py ORDNER ERGEBNIS.json   # ORDNER mit .ogg/.wav und beschreibung.json
```

`beschreibung.json`: `{"datei.wav": {"text": "an owl hooting", "ziel": ["Owl", "Hoot"], "gegen": ["a whistle"], "vorbild": "echt.wav"}}`.
Zum Eichen hat die Arbeit an 4.0.1 auch Schritte und Knurren von Minecraft mitbewerten lassen – nur auf GitHub geladen, nur
Zahlen zurück, nichts davon liegt im Repo. Dabei zeigte sich: Auch echte Schritt-Aufnahmen erkennt AST kaum als „Walk,
footsteps“ (eher „Knock“ oder „Sound effect“); für Schritte zählen deshalb „naehe“ und „natur“. Zwei echte Aufnahmen
derselben Art auf verschiedenem Boden kommen auf eine Nähe um 0,7 – so nah liegen die Schritte der Mod schon, sie blieben.
