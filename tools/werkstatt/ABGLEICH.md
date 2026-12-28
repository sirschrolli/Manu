# Bedrock und Java: was mit Absicht anders ist

(Neu angelegt am 28.12.2026, nachdem die Umgebung um 1:20 ausgetauscht wurde. Die alte Liste bis 1.0.12 ist fort; jeder trägt für seinen Teil nach, was er noch weiß.)

## Seit 1.0.15
Am 28.12. wurden alle Gebiete neu neben Java gelegt; jeder einzelne Unterschied steht mit Fundstelle in `M_anzeige.md`, `M_bosse.md`, `M_fenster.md`, `M_geschichte.md`, `M_handwerk.md`, `M_held.md`, `M_krieg.md`, `M_siedlung.md`, `M_welten.md`, `M_wesen.md`. Hier nur, was bleibt.

### Geht in Bedrock nicht
- **Taste halten für ein Rad:** Fähigkeitenrad und Zauberkreis öffnen als Fenster (Zahlentasten wählen darin wie in Java). Der Talentbaum lässt sich nicht ziehen und zoomen: acht Blätter und „Ganzer Baum“.
- **Rollen in Listen, die nach jedem Klick neu kommen** (Handel): Pfeile zum Blättern statt Mausrad.
- **Umrisse durch Wände** (Freunde, Ziele): Zeichen über dem Kopf. Häute der Mitspieler in Fenstern: gemalte Gesichter.
- **Gefärbte Namen, Schimmer und Fluchmal je Stück** im Gepäck: Die Güte steht in der Beschreibung, Runen und Flüche als Marke in der Schnellleiste.
- **Was am Boden liegt**, zeichnet Bedrock flach aus dem Inventarbild. Banner wehen nicht.
- **Gruppenchat umschalten:** Ein Script liest den Chat in der stabilen Fassung nicht mit; `/kaw:g` bleibt.
- **Eigene Uhr je Welt:** Schattenwelt, Leere und Abgrund sind nachts dunkler als in Java; Feenreich und Spiegelreich hellt Nachtsicht auf.
- **Leben und Sprungkraft je Pferderasse**; Spektralpfeile; Rassen freigelassener Füchse und Hasen; Sprüche der Truppen.
- **Räucherkammer** zeigt, wovon am meisten darin hängt, nicht jeden Haken einzeln.

### Mit Absicht anders
- Hämmer und Sensen schwingen auf ihre Art, große Waffen sind vor den eigenen Augen etwas kleiner (seine Rückmeldung vom 27.12.); leichte Waffen haben einen Punkt mehr Schaden statt des Angriffstempos.
- Der Zauberkreis ist eine Blüte statt eines Sterns, das Zeichen für den Blitz fehlt (es sähe aus wie eine Rune).
- **Tiefe unter den eigenen Welten** (`worlds/depths.js`, `worlds/hollows.js`): fertig geschrieben, aber ausgeschaltet (`DEEPENS = false` in `worlds/deepens.js`), weil sie auch in alten Welten nachwüchse und noch niemand sie im Spiel gesehen hat. Unter dem Land ist darum nach 14 Schichten Schluss (Urmeer: 7).

### Mimiken nur in Bauwerken, Soldaten gegen Creeper, Zaubertafeln (Java 1.1.4)
- **Mimiken** (`mobs/beasts/lairs.js`, Java `MimicLairs`): jede achte volle Truhe eines Bauwerks, dieselben Ausnahmen (Dörfer, Burgen, Horte; der Umwandler liest sie aus `MimicLairs.java`). Anders: Ob eine Truhe noch voll
  ist, verrät Bedrock keinem Script. Wo schon jemand war, bevor es das gab, bleibt darum jede Truhe eine Truhe. Bauwerke, die das Spiel selbst setzt (Prüfungskammern, Antike Stätten), haben keine.
- **Creeper** (`war/fuse.js`, Java `DodgeFuseGoal`): Die Lunte sieht das Script an den Ereignissen, die jeder Creeper beim Zünden auslöst. Sie brennt aus, sobald sein Ziel sechs Blöcke fort ist (Java: sieben).
  In beiden: Wer getroffen hat, springt gleich zurück; wer noch nicht zum Hieb kam, erst nach zehn Ticks. Dabei sind alle gleich schnell, auch die Schweren. **Merksatz:** Weicht einer zu früh, schlägt er nie
  zu und tanzt ewig um den Creeper; weicht er zu spät, knallt es (dreißig Ticks).
- **Schildträger** gehen mit erhobenem Schild so schnell wie ohne (in Java bremst nichts; Bedrock ließ sie bis 1.0.14 schleichen).
- **Zaubertafeln** liegen in den drei Truhentabellen (Bibliothek der Magiertürme, Sturmwarte, Thron der Tiefe) nur noch mit 0,0001 %, von ihm am 28.12., 23:36 so festgelegt. Die Erzmagier geben ihre weiter in
  einem von fünf Kämpfen her. Runensteine der Zwerge sind nicht gemeint (seine Antwort: „Nur Zaubertafeln“).
- **Glück im Dungeon:** Die Truhe wird beim ersten Öffnen neu gezogen, wenn der Finder Glück hat; vorher kam nur ungefähr dazu, was fehlte (sechs von hundert zu wenig).
- **Die Zähne der Mimik** sind an der Truhe nicht zu sehen; der Spalt, durch den sie sich verrät, ist so schmal wie in Java (vorher klappte der Deckel für einen Augenblick halb auf).

### Mitgekämpft (Java 1.1.2, `core/credit.js`)
- Gleiche Regel wie `hero/KillCredit`: zwei Minuten, 128 Blöcke. Kugeln, Münzen und die Beute, die es nur für Spieler gibt, legt ein Script hin, wenn das Spiel den Treffer nicht mehr anrechnet.

## Seit 1.0.14
- **Siedlungsrand zum Bauplan** (`town/edge.js`, Java 1.1.1 `client/architect/TownEdgeLine`): dieselbe Linie, derselbe Schleier, dieselbe Regel. Anders: Der Name („Rand von …“) schwebt nicht darüber (Text in der Welt braucht auf Bedrock ein eigenes Wesen), und der Rahmen des Hauses
  bleibt grün statt golden, wenn alles passt. Ragt es hinaus, ist er rot wie bei jedem anderen Hindernis, und über der Leiste steht der Grund. Die Linie reicht 52 statt 104 Blöcke weit und baut sich von dem aus auf, der sie sieht (40 Säulen je halbe Sekunde).

## Seit 1.0.13

### Welt (q-welt)
- **Jahreszeiten:** Gras und Laub kann ein Addon zur Laufzeit nicht umfärben. „In sechs Tagen umgefärbt“ gilt darum für die fallenden Blätter: erst wenige und noch grün, vom sechsten Tag an viele in vollen Farben.
- **Tauen:** überall dort, wo das Land läuft. Ein Realm lässt nur etwa vier Chunks um jeden Spieler laufen; weiter weg sieht man alten Schnee noch, bis man näher kommt. Java räumt ihn, bevor man ihn sieht.
- **Tauen am Berg:** Acht Blöcke unter der Schneegrenze bleibt Schnee liegen. In Java schwankt die Grenze Block für Block, das verrät Bedrock nicht; so verschwindet kein natürlicher Schnee.
- **Spawner bei Licht:** Bedrocks Spawner schweigt, wenn es ihm zu hell ist, ein Script ruft dann an seiner Stelle.
  - Es hört erst 15 Sekunden hin (Java ruft sofort).
  - Bei Lohen und Silberfischchen in halbhellem Licht (1 bis 11) kann beim ersten Betreten einmal eine Welle zusätzlich kommen, höchstens vier.
  - Wer im Kreativmodus spielt, zählt nicht mit (in Java schon). Wunsch von main.
  - Wer im Käfig sitzt, lernt das Script erst, wenn einer im Dunkeln kommt. Bis dahin rät es: nach unserem Bauwerk, sonst nach Spinnweben, Netherziegeln, Endportalrahmen oder Schwarzstein, sonst Zombie. Falsch liegen kann es vor allem in Tiefendungeons, die schon vor 1.0.13 ausgeleuchtet waren: Dort sitzen Skelett, Zombie und Höhlenspinne gemischt.
- **Boote im Urmeer:** Gegenstände gehen in Bedrock im Wasser unter. Die Ladung hält ein Script oben, sie wird alle vier Minuten erneuert, damit sie nicht vergeht.
- **Rätselkarte:** Karten, die in 1.0.12 begonnen wurden, sprechen weiter vom Ring aus grober Erde, denn der liegt dort. Neue führen wie in Java zu einem X.
