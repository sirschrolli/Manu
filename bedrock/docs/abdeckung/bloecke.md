# Abdeckung: Blöcke, Pflanzen und die Landschaft der Oberwelt (bloecke)

„Fertig“ heißt: Es steht im Addon und ist mit einer Probe auf Mojangs Server geprüft (`tests/bloecke.js`, `tests/worldgen.js`). Alle 701 Blöcke der Java-Mod sind da,
jeder mit Bild, Form, Namen, Klang, Abbauzeit und Beute wie in Java (auf dem Server Block für Block verglichen); keiner ist ohne Verhalten, keiner ohne Weg im Überleben. Wie Farben, Flammen und das Leuchten im Wasser aussehen, zeigt nur ein echtes Gerät.

| Kapitel | Stand | was fehlt oder anders ist als in Java |
|---|---|---|
| Nur in Bedrock: sechs Erze, Drachenfriedhof, Blauregental | fertig | Steht nicht in der README der Java-Mod. Erze, Barren, Blöcke, Laternen, Ziegel, zwei Landschaften mit eigenem Boden, Bewuchs, Gerippen, Bäumen, Holzart, Tieren, Klang, Musik und Erfolgen (`tests/neuland.js`, `tests/worldgen.js`). |
| Neu in 3.3.9: Archäologie (Teil „Blöcke“) | fertig | Statuette, Krone, Sieb und die übrigen Blöcke; Fundstellen und Handel stehen bei den Gegenständen. |
| Neu in 3.3.7: Treibsand in freier Natur | fertig | Auch Liegengebliebenes und Pfeile sinken ein. Monster meiden ihn nicht: Bedrock lässt den Wegen der Wesen keinen eigenen Block verbieten. |
| Neu in 3.2.1: Gärten und Statuen (Teil „Statuen, Rosenbogen, Formschnitt“) | fertig | |
| Pflanzen der Schattenwelt | fertig | Der Mondfarn weicht nicht, wenn man darauf baut (man schlägt ihn zuerst weg): Bedrock ließe sonst den neuen Block gleich mit verschwinden. An Glimmer-, Sternen- und Leuchtranken klettert man wie in Java: Springen trägt hinauf (oder gegen die Wand dahinter laufen), Ducken hält, sonst rutscht man heil hinab (`blocks/touch.js`; auf dem Server gemessen, wie es sich über einen Realm anfühlt, zeigt erst ein echtes Gerät). Bedrocks eigener Baustein dafür, `minecraft:climbable`, verlangt in 1.26.70 noch den Schalter für Versuche. Tiere und Monster klettern dort nicht. |
| Die neue Oberwelt | fertig | Die acht Biome, alles, was in den Landschaften von Minecraft dazukommt, und die Bäume in neuer Gestalt – in jedem Wald und aus jedem Setzling (in Bedrock genügen dafür ihre Vorlagen: `tools/kaw/trees.py`). Laubstreu unter Eichen und Birken legt Minecraft selbst. Das sattere Grün zeigt erst ein echtes Gerät. Dazu, was Java nicht hat: Dünengras und Treibholz am Strand, Fichtenhaine und zugefrorene Teiche in der Schneeebene, leuchtende Pilze im Pilzland. Die Korallenküste liegt etwas öfter im lauwarmen Meer und seltener am Strand, weil Bedrock beim Ersetzen nicht nach der Temperatur fragen kann. Felsnadeln stehen im Tafelland mit Absicht etwas seltener (in jedem sechsten statt in jedem vierten Chunk), sonst ragten überall welche auf. |
| Das lebendige Meer (Teil „Blöcke“) | fertig | Tiefsee-Laterne und Meerespflanzen; die Tiere stehen bei den Monstern und Tieren. |
| Die Tiefe des Meeres (Landschaften und Meeresleuchten) | fertig | Das Leuchten zeigt Funken an Schwimmern, Fischen, Booten und auf bewegtem Wasser; eine brechende Welle kennt Bedrock nicht. |
| Unter Wasser: Meereshölzer und Meeresbäume | fertig | |
| Köpfe und Schädel | fertig | Siehe Gegenstände. |
| Erze und Rohstoffe | fertig | |
| Bauen und Einrichten | fertig | |
