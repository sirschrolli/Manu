# Funde q-welt (Bedrock 1.0.13, Teil A)

(Die Datei von vor 1:20 ist mit der alten Umgebung verloren gegangen.)

## Gemessen auf Mojangs Server, 1.26.71
- **Schnee suchen kostet fast nichts:** ein ganzer Chunk (16 × 16 × 384) etwa 0,02 ms mit `containsBlock` oder `getBlocks`. Teuer sind Fragen je Fund: `getBlockAbove` bis zum Himmel 7 µs, mit neun Arten in `excludeTypes` schon 15 µs. Lange Filterlisten je Aufruf also meiden.
- **Gegenstände gehen im Wasser unter:** gut drei Blöcke in zwei Sekunden.
- **Spawner und Licht:** Zombie, Skelett, Spinne, Höhlenspinne, Creeper, Wüstenzombie, Eiswanderer, Moderskelett (`bogged`), Hexe, Ertrunkener, Zombiebewohner und Enderman kommen nur bei Licht 0 (je 10 bis 17 gerufen). Lohe und Silberfischchen bis 11. Magmawürfel und Kristallkrabbler auch bei 1 bis 4, darüber nicht gemessen; Magmawürfel kamen in einer anderen Probe auch bei 12. Nachts im Freien (Himmelslicht 4) ruft er Zombies.
- **Natürliche Schneegrenze** im Hügelland (`extreme_hills_mutated`): erster Schnee bei Höhe 114, ab 125 fast überall. Unsere Rechnung sagt 121.
- **Ein Probenspieler kann nur etwa alle zehn Ticks etwas benutzen.** Wer in einer Probe mehrere Dinge nacheinander tippt, muss dazwischen warten, sonst geschieht beim zweiten nichts – ohne Fehlermeldung. Mir hat das zwei Messungen verdorben.
- **Ein Probenspieler setzt Boote:** Auf Wasser getippt entsteht eins. Anders als im Blatt vermutet, lässt sich das Verbieten also prüfen.

## Dabei behoben, was nicht im Auftrag stand
- `craft/deeds.js` (Angelkönig) rechnete die Jahreszeit selbst, mit acht Tagen.
- Acht Tage nach einem Fest ist jetzt oft dasselbe dran: Liegen gebliebener Schmuck vom vorigen Mal hätte doppelt gestanden.
- Der Hilfetext versprach den Angelwettbewerb im Kalender, dort stand er nicht. Jetzt schon.

## Offen
- Auf einem echten Gerät hat das noch niemand gesehen: wie das Tauen in Stücken von 16 × 16 aussieht, wenn man auf altes Land zuläuft, und ob die Ladung der Boote ruhig treibt oder wippt.
