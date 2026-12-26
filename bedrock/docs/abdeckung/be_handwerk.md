| Kapitel | Stand | was anders ist als in Java |
|---|---|---|
| Neu in 1.0 Beta 10: Noch mehr Essen | fertig | Die 14 Pflanzen wachsen auch in den eigenen Welten wild (craft/wild.js). Meisterhafte Gerichte schimmern nicht (Bedrock: Schimmer nur fest am Gegenstand), die Güte steht in der Beschreibung. |
| Neu in 1.0 Beta 9: Die große Küche | fertig | Die vier Spiele als Bild wie in Java (Topf, Backofen, Pfanne, Schneidebrett), gespielt mit Leertaste, Mausklick, WASD, Stick oder Tippen: Das Gerät bewegt Messer, Bräune, Löffel und Thermometer selbst, mit voller Bildrate; der Server sagt nur an. Etwas langsamer als in Java, weil jeder Druck übers Netz geht; wer weit weg vom Server spielt, bekommt breitere Felder. Besser als dort: Hitze halten dauert acht statt zehn Sekunden, Volltreffer in Folge klettern die Tonleiter hinauf, man hört, wenn die Hitze stimmt und der Topf umkehrt, die Sterne liegen frei, und auf großen Bildschirmen wachsen die Spiele mit. Rückweg: „einfache Anzeige“ in den Einstellungen (Textzeilen über der Schnellleiste). Dazu ein Kochbuch im Hauptmenü. Der freche Kobold gehört zu den Monstern. |
| Neu in 3.7.9: Lagerfeuer-Geschichten | fertig | Die Sagenkarte weist mit Pfeil und Entfernung (Bedrock kann ungesehenes Land nicht auf Karten zeichnen). |
| Neu in 3.7.8: Der Angelwettbewerb | fertig | Stand als Zeile über der Schnellleiste statt als Bossleiste. |
| Neu in 3.7.6: Der Fallensteller | fertig | Freigelassene Hasen und Füchse bekommen ihr Fell vom Biom. |
| Neu in 3.7.5: Der Pfeilmacher | fertig | Die Geschosse stehen in items/shots.js. |
| Neu in 3.6.3: Verfluchte Gegenstände | fertig | Kein farbiger Name und kein Schimmer, stattdessen Zeilen in der Beschreibung und violetter Dunst an der Waffe. |
| Neu in 3.6.0: Die Runenschmiede | fertig | Wahl von Stein und Stück als Liste statt mit Fächern. |
| Neu in 3.2.14: Glasbläserei | fertig | Elf Muster; das Kreuzfenster entfällt mit Absicht (keine religiösen Zeichen). Wahl als Liste. |
| Neu in 2.2.3: Schneiderei | fertig | Farbe nach Farbstoff oder Banner; das Muster des Banners erscheint nicht auf dem Stoff (Bedrock: eigene Rüstung kennt nur eine Farbe), es steht in der Beschreibung. |
| Neu in 2.2.2: Schmieden im Takt | fertig | Amboss, Hammer und Funken als Bild wie in Java, der Zeiger läuft mit voller Bildrate – etwas langsamer als dort, dafür gleicht das Spiel die Verzögerung jedes Spielers aus und merkt sie sich. |
| Neu in 2.2.1: Räucherei und Vorrat | fertig | An den Haken sieht man die Ware, die am häufigsten hängt, in vier Füllstufen statt jeden Stapel einzeln. Trichter speist ein Script (Bedrock: sie kennen eigene Behälter nicht); der untere nimmt nur Fertiges. |
| Neu in 2.2: Brauerei und Brennerei | fertig | Jeder Tipp gibt eine Zutat hinein, das Rezeptfenster alle auf einmal; ausgekippt wird im Fenster. Ist niemand da, kocht nichts über. |
| Verzauberungen | fertig | Die eigenen Verzauberungen stehen als Zeilen am Gegenstand (Bedrock kennt keine eigenen); Bücher trägt man am Amboss oder Schmiedeamboss über ein Fenster auf. |
| Angeln (seit 0.79) | fertig | Eigener Schwimmer für alle Ruten (auch die von Minecraft), weil ein Script den echten nicht lenken kann; 8.369 Arten in 400 Gestalten, die Art steht in der Beschreibung. Der Biss dauert etwas länger (Handy). Die Schnur endet an der gezeichneten Rutenspitze: in der Ich-Sicht rechnet das Gerät sie in jedem Bild nach (dafür stellt der Auswurf das Sichtfeld sanft auf 60, oder man trägt in den Einstellungen sein eigenes ein), von außen aus Körperdrehung und Haltung. Dass an der ausgeworfenen Rute kein Haken mehr hängt, sieht nur der Angler selbst. Der Drill als Bild wie in Java, links neben der Schnur, und mit Javas Werten; wer weit weg vom Server spielt, bekommt etwas Luft (bis ein Zehntel langsamer). Wie es geht, steht die ersten dreieinhalb Sekunden auf der Karte (in Java nur einen Augenblick). |
| Landwirtschaft und Nahrung | fertig | – |

## Damit die Spiele auf der PS5 über einen Realm flüssig laufen (24./25.12.)

Gemessen am Film vom Gerät: Wechselt eine Anzeige zu einem Bild, das es noch nicht geladen hat, ist sie elf Bilder lang ganz weg. Darum gilt für alle Minispiele (`tools/kaw/spiele.py`,
`craft/play.js`, `craft/games.js`):

- Die 187 Bilder der sechs Spiele stehen nach jedem Neuaufbau der Anzeige ein paar Sekunden lang als fast durchsichtige Punkte da, zusammen mit dem Vorrat der übrigen Anzeigen
  (`kaw:vorrat`, `tools/kaw/anzeigen.py`), und bleiben danach unsichtbar geladen. Kein Spiel wechselt mehr zu einem unbekannten Bild; was sich bewegt, sind feste Bilder, die verschoben
  oder beschnitten werden.
- Zeiger, Messer und Fisch bewegt das Gerät selbst. Der Server schickt nur Wendepunkte und Ergebnisse, je Sekunde eine bis neun Nachrichten: Schneiden 1,3, Wenden 0,8, Schmieden 1,6,
  Rühren 5,8, Drill 6,0, Hitze halten höchstens 8,5.
- Kommt eine Nachricht spät, gleitet der Zeiger in höchstens drei Bildpunkten je Bild (Realm: sechs) an seinen Platz, statt zu springen.
- Wie lange ein Druck bis zum Server braucht, lernt das Spiel aus den ersten Schlägen jedes Spielers und merkt es sich. Geübte treffen meisterhaft: eigene Welt 71 bis 73 %, Realm 76 bis 77 %
  (vorher 67 %); beim Schneiden erreichen auf dem Realm 72 bis 96 % mindestens neunzig Punkte (vorher 47 %).

Brauen, Knacken und Melken sind in Java keine Geschicklichkeitsspiele und hier auch nicht.
