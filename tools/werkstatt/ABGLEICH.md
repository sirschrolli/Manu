# Bedrock und Java: was mit Absicht anders ist

(Neu angelegt am 28.12.2026, nachdem die Umgebung um 1:20 ausgetauscht wurde. Die alte Liste bis 1.0.12 ist fort; jeder trägt für seinen Teil nach, was er noch weiß.)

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
