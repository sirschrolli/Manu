# Abdeckung: Gegenstände, Funde, Golems und Köpfe (gegenstaende)

| Kapitel | Stand | was anders ist als in Java |
|---|---|---|
| Neu in 1.0 Beta 12: Richtig in der Hand, schöne Burgen | fertig | Nur „Richtig in der Hand“ (die Burgen: Bauwerke). Haltung aller Gegenstände in eigener Sicht und mit F5 nachgerechnet, auch mitten im Schlag, beim Stoß und im Anlauf mit der Lanze (`tools/haltung.py`, Bewegungen in `tools/kaw/swing.py`). |
| Neu in 1.0 Beta 2: Spinnen wie echte | fertig | Nur der Arachnophobie-Modus: Alle zehn Spinnen können Mooslinge sein. Der Schalter gilt für die ganze Welt (Einstellungen der Chronik, Spielleiter), nicht für jeden einzeln; „Klassisch“ entfällt. |
| Neu in 3.3.9: Archäologie | fertig | Die Karte zu einer anderen Grabung zeigt Richtung und Entfernung und ein Bild statt des gezeichneten Geländes. |
| Golems und Wichtel | fertig | Die Gestalt (Land, Farbe des Schals, Mütze der Wichtel) wählt jedes Gerät selbst: Bedrock lässt an Minecrafts Wesen keine eigenen Angaben zu. Eisenwächter gehen nicht zu Fuß ins Dorf zurück, wenn sie sich verlaufen haben: Ungesehen stehen sie wieder am Platz. |
| Das Nether-Volk | fertig | Nur Schreinlinge (siebzehn Farben, an jeder Wand, Deckel) und der Sternenfresser: Seine Hals- und Schwanzglieder sehen alle gleich aus, und die Sterne leuchten nicht eigens – das Spiel setzt seinen Drachen selbst zusammen. |
| Köpfe und Schädel | fertig | |
| Totems und Äpfel der Macht (seit 0.80) | fertig | Beim Tod ein Titel mit Teilchen und Klang statt des großen Bilds. „Angriffstempo“ wird zu Schaden. Den Träger des Schattentotems bemerken die Monster der Mod erst aus halber Entfernung; die von Minecraft lassen sich darin nicht ändern. |
| Rüstungen in 3D (seit 0.95) | fertig | Die Kupferrüstung hat ein eigenes Bild: Wo Bedrock das seine hat, steht nirgends. |

Anders als in Java, weil es so schöner ist:

- **Schwingen** falten sich im Stehen und Gehen, öffnen sich beim Springen, schlagen in der Luft und legen sich im Sturz an (`tools/kaw/wings.py`). Sternen-, Fehler-, Feen- und
  Wyvernschwingen sind in Java gefärbte Elytren; hier hat jedes Paar seine eigene Gestalt (`tools/kaw/wingart.py`), im Flug dieselbe wie am Rücken.
- **Umhang, Wappenrock, Schweife, Federbüsche** fallen und wehen in mehreren Gliedern, in Java sind sie starr. Die Räder des Schöpfers schweben um die Beine statt durch die Schwingen.
- **Eigene Sicht:** Nichts verdeckt mehr als 9 % des Bildes, nichts kommt dem Fadenkreuz nahe (`tools/kaw/sight.py`); in Java füllte ein Turmschild fast ein Viertel. Hämmer holen
  weit aus, Sensen mähen, Speere stechen.
- **Von außen** heben sich die Arme beim Spannen, Laden, Ausholen, Zaubern und Decken (`gear/arms.js`).
- **Beim Benutzen** schwingt der Arm wie in Java (`core/arm.js`); von selbst täte Bedrock das nur beim Schlagen und Abbauen. Der Kriegshammer fährt nach dem Erdstoß sichtbar nieder.
- **Klang der Schläge:** Hämmer, Sensen und Dolche klingen nach ihrer Art (`tools/kaw/blows.py`), in Java klingt jede Waffe gleich.

Das Gezeitenhorn nimmt das Herz des Meeres aus dem Gepäck: In die andere Hand lässt Bedrock es nicht.
Zerrissene Schwingen haben kein eigenes Bild (Bedrock kann es nicht wechseln): Wer mit ihnen fällt, liest, womit er sie flickt.

Von mir außerdem: getränkte Pfeile der eigenen Tränke, die Leuchtqualle im Eimer, Schatz-, See- und Sagenkarten, das gemeinsame Handelsfenster.
