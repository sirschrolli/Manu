# Urmeer, Schrolli und keine Ankündigungen (Wünsche vom 1.1.2027, 12:44)

Seine Nachricht, wörtlich: „Ich möchte übrigens das dass Urmeer noch deutlich tiefer geht und es dort auch bösartige Fische in einigen Biomen gibt. Und dort soll es auch nochmals eigene 3D Sounds geben. Zudem möchte ich das Schrolli der Erschöpfer vom Design abgeändert wird und bessere Attacken hat. Zudem sollen Bosse, Events usw nicht mehr angekündigt werden.“ („Erschöpfer“ = Schrolli der Schöpfer, der Gegner am Altar des Schöpfers.)

## Seine Antworten auf die Karte (1.1.2027, 12:50)

| Frage | Antwort |
|---|---|
| Wie tief soll das Urmeer werden (bisher höchstens 130 Blöcke)? | **Etwa 600 Blöcke** |
| Was passiert mit den schon besuchten Stellen auf dem Server? | **Ganzes Urmeer neu erschaffen** (er weiß: Alles, was dort gebaut wurde, ist dann weg) |
| Welche bösartigen Fische? | **Riesiger Tiefseefisch** (schnappt aus dem Dunkeln), **Fisch mit Stromschlägen** (lähmt kurz). Nicht gewählt: Schwarm mit scharfen Zähnen, Muräne |
| In welchen Biomen? | **Tiefseegraben, Leuchtende Tiefe, Tangwald, neue Biome ganz unten** (eigenes Aussehen, eigene Pflanzen, eigenes Gestein) |
| Welche neuen 3D-Sounds? | **Knarren und Grollen vom Druck, ferne Rufe riesiger Tiere, gruselig: Flüstern und Herzschlag, heiße Quellen und Blasen** |
| Wie soll Schrolli aussehen? | **Engel behalten, viel schöner** (feine Rüstung und echte 3D-Flügel) |
| Was soll an seinen Attacken besser werden? | **Echte Kampfanimationen, viel schönere Effekte, die Arena verändert sich, klüger und schwerer** (alle vier) |
| Was darf trotz „keine Ankündigungen“ bleiben? | **Alarm bei Angriff auf die eigene Siedlung** und **Bossname, wenn der Kampf beginnt**. Nicht gewählt: Zeichen in der Welt statt Text |

## Schrolli: seine Urteile

- **1.1.2027, 14:15: „Schrolli ist männlich“.** Der erste Entwurf (schlank, langes Haar, feines Gesicht) wirkte wie eine Frau. Neu (14:27 geschickt): breite Schultern, Muskelpanzer, bloße Arme, Kriegsrock, Umhang, kantiges Männergesicht; vier Köpfe zur Wahl: **A** kurz und glatt rasiert, **B** kurz mit kurzem Bart, **C** dunkles Haar mit vollem Bart, **D** weißes Haar mit langem Bart (`tools/entitygen/rulers/schrolli.py`, `build(kopf)`; Ansicht `tools/werkstatt/schrolli/maenner.py`). **Offen: welcher Kopf, und die Note.** Solange er nichts sagt: B.

- **14:32: „B passt“** (kurzes Haar, kurzer Bart). Damit darf er eingebaut werden.
- **14:33: „Er soll aber auch viele neue Attacken haben und die arenen sollen auch monströs und besser sein zudem soll er neuen loot droppen“.** Karte um 14:36, seine Antworten:

| Frage | Antwort |
|---|---|
| Neue Nahkampf-Attacken | **Speerwirbel mit Ansturm, Flügelklingen, Trugbilder** (drei Schrollis, nur einer echt), **Griff und Sturz** (packt, fliegt hoch, schmettert) – alle vier |
| Neue große Attacken | **Hände aus Licht, Weltenwurf** (die Weltkugel wird riesig und rollt), **Sturm der Elemente** (Flut, Feuer, Eis, Blitz), **Zeitumkehr** (fünf Sekunden zurück) – alle vier |
| Besondere Tricks | **Alte Bosse rufen** (Abbilder aus Licht), **Deine Waffe kopieren, Die Sonne verschlingen** (dunkel, nur Augen und Waffen sichtbar). Nicht gewählt: zum Riesen wachsen |
| Was macht die Arenen monströs? | **Viel größer** (gut doppelt so breit), **Lebende Kolosse** (Riesenstatuen am Rand erwachen und schlagen mit), **Alles zerbricht** (Teile stürzen in die Tiefe), **Ungeheuer im Hintergrund** (Weltenschlange, riesige Augen) – alle vier |
| Stil | **Himmel, Sterne, Sonne** – wie bisher, nur gewaltig, lebendig und viel schöner |
| Vierte Gestalt? | **Ja, als Sternenwesen** (nur noch Licht, Flügel und Augen, mitten im All; eigene Arena) |
| Neuer Loot | **Seine Rüstung** (Muskelpanzer, Flügelreif, Kriegsrock, Stiefel in 3D), **Speer und Lichtklinge** (eigene Kampfbewegungen und Fähigkeiten), **Die Weltkugel** (schwebt neben dir und hilft im Kampf). Nicht gewählt: geflügeltes Ross |
| Wie oft? | **Jeder Sieg ein Teil** |

## Reihenfolge

1. Vorschau 27 Jahrmarkt ausliefern (war schon fertig).
2. Vorschau 28: Ankündigungen raus, dazu die Große Krönung (liegt fertig geschrieben im Arbeitsbaum).
3. Schrolli: erst eine Kostprobe vom Aussehen zeigen, dann bauen.
4. Urmeer: 600 Blöcke tief, neue Biome ganz unten, zwei böse Fische, Klänge.

## Merkposten

- **Urmeer neu erschaffen:** Beim ersten Start mit der neuen Fassung wird der Ordner der Dimension einmal beiseitegelegt (nicht gelöscht: in den Weltordner unter `kingdomsatwar_alt/`), danach entsteht sie neu. Wer sich gerade dort aufhält, muss sicher herauskommen. Alles andere in der Welt bleibt unberührt.
- Jeder Gegner hat genau einen Spezialangriff; keine neuen Einträge in `c:bosses`; Bewegungen und Aussehen wie bei den 3D-Wesen.
- Ankündigungen: weder Chatzeile noch großer Titel, weder Boten noch Bote-Briefe für Bosse, Feste, Jahrmärkte, Angelwettbewerbe, Blutmond, Finsternis, Sternschnuppen, Turniere, Vulkane und dergleichen. Wer es wissen will, fragt `/kaw …` oder schaut in den Kalender.

## Der tiefe Ozean: Entwurf (1.1.2027, 14:30)

- **Gelände** (`urmeer/UrmeerTerrain`): Welt von −528 bis 256. Schelf um Höhe 56 (knapp die Hälfte der Fläche, alle alten Biome und Bauwerke), Steilhang zur Tiefsee-Ebene (−149), zweiter zum Abgrund (−364), Gräben bis −509 (605 Blöcke unter dem Meeresspiegel), Unterwasserberge, Felsnadeln, Grotten in den Wänden. Vorgerechnet mit `tools/werkstatt/urmeer/` (Karte und Schnitte).
- **Achtung Lava:** Minecraft füllt unter −54 jedes Meer mit Lava (fest eingebaut in `NoiseBasedChunkGenerator.createFluidPicker`); `mixin/NoiseBasedChunkGeneratorMixin` macht daraus im Urmeer Wasser.
- **Biome übereinander:** Jenseits des Schelfs bis −70 die Hochsee, darunter Tiefseegraben und Leuchtende Tiefe, unter −250 vier neue: Schlotfelder, Knochengründe, Laternengärten, Kristallklüfte.
- **Fische** (`tools/wesen/tiefsee.py`): Tiefenschlinger (neun Blöcke, lauert dunkel; leuchtet als Warnung auf, schnappt, hält fest und zerrt) und Blitzaal (vier Blöcke, ringelt sich und lädt gut eine Sekunde sichtbar auf, dann Stromstoß im Umkreis, kurze Lähmung).
- **Angeln:** An der Oberfläche der Hochsee liegt jetzt ein anderes Biom als früher über den Gräben; die Fische von Tiefseegraben und Leuchtender Tiefe müssen dort weiter beißen.
- **Altes Urmeer:** `urmeer/OldUrmeer` legt den alten Ordner beim ersten Start beiseite (`kingdomsatwar_alt/`).

## Der tiefe Ozean: was gebaut ist (1.1.2027, ab 20:15)

- **Gestein und Pflanzen** (`registry/DeepBlocks`, Modelle und Texturen aus `tools/wesen/tiefsee_pflanzen.py`, `tools/tiefsee_gestein.py`): Druckstein (roh, Ziegel, gemeißelt) mit Erzen, Knochensand, Laternenschlick, Tiefenkristall mit Drusen, Knochenkoralle, Glutglocke, Spiralfarn, Riesenröhrenwürmer (fahren ein, wenn man sie streift), Laternentang (wächst, alle vier Glieder eine Laterne).
- **Landschaftsbauten** (`urmeer/feature`): schwarze Raucher mit Blasensäulen bis an die Oberfläche, Walgerippe, Laternenhaine, Kristalltürme, Kristalle in den Wänden, Beete.
- **Fische** (`entity/sea/deep`, `registry/DeepFish`): **Tiefenschlinger** (130 Leben) lauert → schleicht → leuchtet 26 Ticks lang auf → schnappt (Reichweite 8,5) → hält bis zu 90 Ticks fest und zerrt in die Tiefe; 16 Schaden oder etwas Geduld befreien. **Blitzaal** (44 Leben) kreist, lädt 28 Ticks, schlägt im Umkreis von 5,5 Blöcken (acht Schaden) und lähmt ein bis zwei Sekunden (`Paralysis`: träge Arme, schwere Maus, blauer Rand).
- **Dunkelheit** (`client/sea/DeepSeaClient`, `sky/DeepLight`): Minecraft hellt jeden Wassernebel nach dreißig Sekunden bis zum Anschlag auf; die Tiefe leuchtete dadurch grell türkis und violett. Jetzt bestimmt die Höhe, wie hell der Nebel noch sein darf (Farbe der Landschaft, ganz unten ein gutes Fünftel, mit Nachtsicht 42 %), dazu ein schwaches Restlicht auf Fels und Wesen. Schlägt ein Blitzaal zu, liegt einen Augenblick lang alles hell da.
- **Köder und Strom** (`client/renderer/sea/DeepFishRenderer`, `DeepArcs`): Beim Lauern sieht man vom Schlinger fast nur sein warmes Licht, das aussieht wie die Laternen ringsum; geht es aus und leuchten die Flanken, springt er gleich. Der Aal zeichnet sein Geäst aus Lichtbogen auf jedem Bildschirm selbst.
- **Meeresschnee:** Teilchen `marine_snow` (Bilder `tools/tiefsee_flocken.py`), in jeder Landschaft der Tiefe verschieden dicht.
- **Graben und Leuchttiefe:** Die Leuchtfelder und Schlote der flachen Meere entstehen nur bis 64 Blöcke unter den Wellen; unten stehen deshalb eigene (`glow_meadows`, `vent_clusters`, `twilight_ferns`) und Felsbögen und Nadeln (`SeaArchFeature`), selten ein einsames Walgerippe. Galeonen, Taucherglocken und Forscherkuppeln liegen jetzt auch in der Tiefe (`SiteStructure.mayStand` prüft die ganze Säule, weil die Biome übereinanderliegen).
- **Herzschlag:** `client/sea/DeepSeaClient` – lauert ein Schlinger in der Nähe, hört man das eigene Herz, je näher, desto schneller (Schalter „Unheimliche Klänge“).
- **Wale:** In der Hochsee des Urmeers ziehen Blauwale, Pottwale und ab und zu Buckelwale (`WhaleKind.fits`, `WhalePods`).
- **Erzähler:** eine Zeile beim ersten Mal unter −250 (`Moments`, `urmeer_abyss`).
- **Prüfungen:** `DeepSeaGameTests` (`deep_sea_terrain|landmarks|plants|gulper|eel|old_worlds`). **Vorführung:** Szenen `tiefsee` (alle Landschaften, erst dunkel, dann mit Nachtsicht), `tiefsee_schlinger`, `tiefsee_aal`, `tiefsee_hinab`.
- **Ideen zum Fragen:** Druck, der ohne Ausrüstung schadet; eigene Beute der beiden Fische; Sogschlünde, die einen schnell nach unten bringen; etwas Großes, das ganz unten wohnt (Boss?).
