# Gegenprobe: Mehrere Spieler (be_kampf)

Geprüft am 26.12. mit zwei bis fünf simulierten Spielern auf Mojangs Server (1.26.71) und durch Lesen gegen den Java-Quelltext. „Probe“ heißt gemessen, „gelesen“ heißt nur im Quelltext
verglichen. Neue Proben: `tests/mehrspieler_kampf.js`, `tests/mehrspieler_kommen.js`, `tests/mehrspieler_dinge.js`, für lange Laufzeit `tests/lang/dauer_daten.js`. Ein simulierter Spieler bekommt bei
jedem Beitritt eine neue Kennung; `tests/lib/wieder.js` trägt ihm darum seine alten Daten nach, ehe er zurückkommt.

## Das Wichtigste: Treffer mehrerer Spieler

Nach jedem Treffer nimmt das Spiel zehn Ticks lang keinen weiteren an, gleich von wem. Vier Freunde an einem Gegner richteten deshalb genau so viel aus wie einer. Zuerst bekam darum jeder Spieler gegen
jedes Wesen sein eigenes Fenster; damit fielen Bosse zu viert aber doppelt so schnell wie in Java. Seit dem 27.12. gilt die Regel von dort (`group/Combos.java`): Schlagen Freunde abwechselnd zu, zählt der
Hieb ganz, mit dem die Kombo wechselt, höchstens alle vier Ticks einer; jeder andere zählt im Fenster nur mit seinem Überschuss (`core/combat.js`, `core/window.js`, `story/combos.js`). Das gilt für Hiebe,
Pfeile und alles aus Scripts. Jeder schlägt zehnmal zu, versetzt um drei Ticks (`tests/mehrspieler_kampf.js`):

| Spieler | gezählte Hiebe, wie das Spiel es hält | hier | in Java | Schaden hier |
|---|---|---|---|---|
| 1 | 10 | 10 | 10 | 70,0 |
| 2 | 10 | 15 | 15 | 121,6 |
| 4 | 10 | 19 | 19 | 173,1 |

Gegen Spieler gilt weiter die Sperre des Spiels, wie in Java. Rüstung und Widerstand des Ziels rechnet das Script bei einem solchen Treffer selbst. Was ein Monster trägt, verrät das Spiel nicht; es wird aus
dem letzten Hieb gelernt, den das Spiel selbst gerechnet hat. Bis dahin zählt der Treffer ohne Rüstung.

Wer so tötet, gilt als Täter: Im Labor traf Anna mit Wurfspeer, Wurfbeil, Wurfmesser und Frostspeer 24-mal eine Kuh, die Bert im selben Augenblick schlug. 24-mal zählte der Sieg für Anna, 24-mal gab es Erfahrung.

## README, Satz für Satz

| Kapitel | geprüft durch | gefunden und behoben | offen |
|---|---|---|---|
| Mehrspieler: Jeder hat seinen Helden, sein Heer, seine Siedlungen, sein Fangbuch, sein Intro; Chronik, Bosse und Reiche gemeinsam; `pvp false` | Probe (fort und zurück), gelesen | – | – |
| Gemeinsam kämpfen (1.11.6) | Probe (Hiebe, Boss, Herrscher) | Mitstreiter wurde schon, wer in der Nähe stand; jetzt nur, wer trifft oder getroffen wird. Spätere machten den Boss nicht stärker; jetzt je 35 %, der Anteil seiner Leiste bleibt. Der Herrscher eines Reichs war kein gemeinsamer Kampf; jetzt hat er Leiste, wächst mit und gibt jedem eigene Beute. Sein Schwert und die Meldung seines Falls fehlten. | – |
| Rat der Mitregenten | Probe (abgesetzt bei offenem Fenster), gelesen | Wer bei offenem Fenster abgesetzt wurde, konnte darin weiter Steuern ändern und anwerben. | – |
| Reiche der Spieler (3.0.3) | Probe (krieg_herrschen), gelesen | – | Annehmen im Chat geht auf Bedrock nicht, nur im Fenster. |
| Herrschen (3.0.4) | gelesen | – | – |
| Ritterturniere, Heerlager, Burgmodule | gelesen | – | – |
| Questreihen (3.1.0) | gelesen | Ein Sieg über einen Boss konnte bei einem Mitstreiter doppelt zählen. | – |
| Labyrinth, Tiefe Kerker | gelesen | – | – |
| Piraten (3.1.3) | Probe (Schatz) | „Tote reden nicht“ bekam jeder, der die Truhe anfasste; jetzt nur, wer sie als Erster öffnet. | – |
| Allein oder gemeinsam, Warteraum (Beta 17) | Probe `start`, gelesen | – | Adresse kopieren, Heimnetz öffnen und Essential gibt es auf Bedrock nicht. |
| Gruppe, Aufhelfen, gemeinsame Aufträge, Kombo, Truppen leihen | Probe (gruppe, Aufhelfen, Gefallene finden) | Weit weg sah niemand, wo ein Gefallener liegt (in Java leuchtet er durch Wände); jetzt stehen bis 96 Blöcke Name, Pfeil, Entfernung und Zeit am Bildschirm. | – |
| Todeszähler | gelesen | – | In der Spielerliste steht nur die Zahl (Anzeigetafel), nicht „☠ 3“ hinter dem Namen. |
| 50 % schlafen | gelesen, `held_regeln` | – | – |
| Fähigkeiten treffen nie Mitspieler | gelesen | – | – |
| Arkane Sphäre und Kampfdimensionen | Probe (Kampfwelt verlassen, gegenprobe_kampfwelt) | – | – |

## Kommen, gehen, sterben

Mit Proben gedeckt: Wer mitten im Kampf, im Dungeon, beim Zusehen, im Zelt oder am Boden geht, behält Gepäck, Rüstung, Held, Gruppe und Aufträge, ist danach nirgends gefangen und hat keine Taste gesperrt. Endet
der Kampf ohne ihn oder stürzt der Dungeon ein, findet er beim Wiederkommen heim. Ist niemand mehr da, endet der Kampf von selbst.

Gefunden und behoben: Wer erst am Boden lag oder im Dungeon starb, bekam keine Todesmeldung („von einer Felskugel überrollt“), weil der Tod dort später kommt als der Treffer.

Nur gelesen: Minispiele, Intro, Sarg, Versteinerung und der Drache geben ihre Sperren beim Beitritt frei; vom Belagerungsgerät steigt man wie von einem Reittier. **Nicht gemessen** ist ein echter Neustart des
Servers mitten im Kampf mit mehreren Spielern.

## Zwei Spieler am selben Ding

| Ding | Ergebnis |
|---|---|
| Händler | Der Zweite konnte mehr kaufen, als noch da war. Jetzt zählt der Vorrat im Augenblick des Kaufs, bezahlt wird nur, was man bekommt. |
| Baustelle, Söldner, Steckbrief, Altar, Schlund, Schatztruhe | Nur einer bekommt es, nur einer zahlt; durch den Schlund kommen alle in denselben Dungeon. |
| Truhe, Kochstelle, Schmiede | Die Plätze verwaltet das Spiel selbst. Gelesen, nicht gemessen. |
| Zubehörfenster, Rucksack | Hängen am Spieler; ein Fremder öffnet einen hingestellten Rucksack nicht. Gelesen. |

## Rechte

Werkzeuge des Spielleiters gibt es nur im Kreativmodus, Befehle an anderen nur mit Rechten des Spielleiters. In einer fremden Siedlung heuert, baut und ändert niemand etwas, der nicht Herr oder Mitregent ist; Krone, Rat und
Name bleiben beim Herrn. Einstellungen gelten je Spieler. Für die ganze Welt gilt nur „Die Geschichte geht der Reihe nach“, das stellt der Gastgeber.

## Lange Laufzeit

Gemessen nach 10 574 Ereignissen in einem Lauf:

| Was | Male | bleibt gespeichert |
|---|---|---|
| Blöcke auf Zeit, Blöcke der Bosse | 4 500 | 45 Zeichen |
| Soldaten geworben und gefallen | 1 500 | 38 Zeichen |
| Gruppen, Aufträge, Siege | 3 900 | nichts |
| Rucksack geöffnet und geschlossen | 200 | eine Fassung (ältere gehen nach drei Minuten) |
| Dungeons betreten und eingestürzt | 150 | 2 Zeichen, vorher 67 601 |
| Steckbriefe über sechzig Wochen, die Hälfte nie eingelöst | 300 Tafeln | 18 837 Zeichen, begrenzt |
| neues Land | 24 Kacheln zu 256 × 256 | 87 Zeichen je Kachel |
| **zusammen** | | **24 906 Zeichen in 29 Einträgen**, vorher 92 596 |

Wesen und geladene Gebiete blieben gleich. Behoben:
- Verschüttete Dungeons verlassen das Buch, sobald niemand mehr von dort heimkehren muss.
- Steckbriefe, die niemand einlöst, behält Java für immer. Hier gehen ab hundert Banden die ältesten, frühestens nach acht Wochen; wer den Steckbrief noch hat, liest „Von dieser Bande weiß niemand“.

Mit der Welt wächst nur, was erkundet oder begonnen wird: neues Land und Dungeons, die noch offen stehen.

## Entschieden

- Die Krieger der Reiche haben jetzt wie in Java doppeltes Leben, der Herrscher ein Viertel mehr und 15 % mehr Schaden.
- Die Rückzahlung einer abgebrochenen Baustelle richtet sich nach dem Preis, den der Abbrechende heute zahlen würde. Das ist in Java genauso, darum bleibt es.

## Fehler der Proben, nicht des Spiels

- Die Zuschauerin eines Bosskampfs hatte einen Stapel im Inventar: Es war die Chronik, die jeder zu Beginn bekommt.
- `besondere`, „web_weaver.web_trap“: Ein Magmawurf aus einer früheren Kunst hatte den Platz des Spielers angezündet, und das Feuer brannte im Labor noch mindestens dreizehn Versuche lang. In ein Feuer setzt niemand ein Netz. Die Probe räumt
  jetzt auch Feuer weg.
- `items`, „wer wirft, hat getötet“: war einmal rot. Vermutlich lief das Huhn aus der Wurfbahn; der Täter stimmte im Labor jedes Mal. Die Probe hält es jetzt fest.
