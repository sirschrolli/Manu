# Funde b13-kueche (Teil B: Essen nur an den Kochstellen)

(Neu angelegt am 28.12., 1:46, zuletzt 2:08; die erste Fassung ging mit dem Tausch der Umgebung um 1:20 verloren.)

## Gemessen auf Mojangs Server
- **Abschalten:** Gleiche Kennung und `"tags": ["deprecated"]`, und kein Crafter, Ofen, Räucherofen oder Lagerfeuer macht das Essen mehr (75 Rezepte im Crafter, alles Rohe in Ofen und Räucherofen, neun rohe
  Sachen auf beiden Lagerfeuern). Umpacken, Zucker, Eimer, Eisen und die Rezepte der drei Kochstellen gehen weiter. Probe tests/kueche_rezepte.js, 14/0.
- **Umwandler** tools/kaw/homecooking.py: 106 Rezepte (mit den 18 Ofenvarianten 124, wie in Java), 81 Gerichte (Herd 42, Brett 20, Ofen 19), 37 Rezepte von Minecraft abgeschaltet.
- **tests/kueche_einfach.js:** jedes Gericht 8/0, Mengen 7/0, am Herd 12/0 (Fenster, Regler, alles, aufhören, Herd abgebaut, volle Taschen), zu zweit und im Tod 4/0, kurze Minispiele 16/0 (4 bis 5 Sekunden,
  höchstens 8 Nachrichten je Sekunde), Lagerfeuer 8/0, alte Gewohnheit (Hinweis an Werkbank und Ofen, nur die Rechnung) 9/0, jedes Fenster 2/0. Letzter Lauf b13k_6, 2:09: 111 gut, 0 schlecht.
- **Namen:** localizationKey aller 76 Minecraft-Dinge der Küche steht in Mojangs en_US.lang und de_DE.lang (Blumen: tile.red_flower.…).

## Gezeichnet und angesehen (Vorschau, kein echtes Gerät)
- Fenster aller 81 Gerichte, voll und leer, deutsch und englisch; Listen, Kochbuch und Einstellung mit den echten Daten vom Server (tests/kueche_fenster.js); vier kurze Spiele; 71 Ergebnisbilder.

## Nur vermutet – braucht einen echten Spieler
- Hinweis an der Werkbank (craft/habit.js): Bedrock meldet nicht, was im Gitter liegt. Geschlossen wird aus dem, was solange im Gepäck fehlt, und gesagt wird es, wenn er sich wieder rührt.
- Lagerfeuer mit der Hand belegen (Simulierte Spieler lösen playerInteractWithBlock nicht aus) und wie die flachen Bilder darauf aussehen (Teilchen kingdomsatwar:grill_*).
- Wie sich die kurzen Spiele am Controller über den Realm anfühlen. Nur nachgerechnet (600 Spiele je Fall, 100 und 250 ms Weg): mittlerer Spieler 80 bis 99 Punkte, nichts misslungen; ungeübt 70 bis 97,
  misslungen höchstens 3 von 100 (Schneiden).

## Fehler, die dabei auffielen
- Küchenherd und Backofen ließen sich nur aus eigenen Steinen bauen, nicht aus Bruchstein (Merkmal `minecraft:stone_crafting_materials` fehlte in tools/kaw/vanilla.py). Behoben.
- Überschrift auf dem Ergebnisbild („12× Steak“) begann mit einer Ziffer: Das Gerät zeigt so etwas nicht. Behoben (`§r` davor). **Gilt für jeden Text in einem Feld am Bildschirm.**
- „−“ (U+2212) fehlt in der Grundschrift; im Fenster steht jetzt „-10“.
- `stretched()` in paper_ui.py wiederholt bei schmaler Mitte eine einzige Zeile (Streifen im unteren Brett). Im neuen Fenster umgangen (cook_ui.py: `wider`, `rows`).
- Der Crafter hat für Scripts kein `minecraft:inventory`; Proben füllen ihn mit `replaceitem block … slot.container`.
- Wer in Proben `clearAll()` ruft, bekommt binnen fünf Sekunden die Chronik zurück: Das Gepäck ändert sich also von selbst.
- „nicht mitgebaut: probe.js“ in hinweise.txt ist harmlos: Der Lückenfüller liest das Beispiel im Kommentar von tests/lib/probe.js als Import.
- pruefe_rezepte.py und herkunft.py hielten unser Essen für unerreichbar, pruefe_klaenge.py verbot Teilchen mit Gegenstandsbildern (Mojang macht es selbst: slimeball). Alle drei berichtigt.

## Mit Absicht anders als Java
- Eigenes Fenster je Gericht statt der rechten Hälfte des Kochbuchs; Zehnerschritte, „alles“ und ein Regler (Druck auf die Zahl) statt Mausrad und Umschalt.
- Von eigenen Fischen gehen die gewöhnlichen zuerst weg (kein legendärer Fisch als Filet).
- Seltsamer Eintopf: Die Blume steht im Namen des Gerichts („Verdächtige Suppe (Mohn)“).
- Auf dem Ergebnisbild steht kurz „72× Steak +8“; den ganzen Satz aus Java liest, wer die Spiele als Zeile spielt.
- „Lagerfeuer gart Essen“ steht in den Einstellungen im Spiel (Angeln und Minispiele) statt in einer Datei, gilt sofort, und das Garen macht ein Script.
- Der Hinweis an der Werkbank kommt erst, wenn das Fenster zu ist.
