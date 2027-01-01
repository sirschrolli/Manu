# Der Hofball (Java 2.0 Vorschau 31)

Seine Wahl (Karte R5): **Hofball – „Gäste aus allen Reichen im Schloss“.** Angefangen am 1.1.2027, 22:35.

## Was man erlebt
1. **Einladen:** Der Burgherr setzt sich auf seinen Thron; alle fünf Tage fragt ihn sein Hof, ob er heute Abend einen Ball geben will (Zeile zum Anklicken, oder `/kaw hofball`). Kostet ein paar Silber je Paar.
   Bei Sonnenuntergang kommen die Gäste, sobald er im Saal ist.
2. **Einzug:** Die Türen gehen auf, der Herold ruft Namen aus, Paar für Paar schreitet Hand in Hand durch den Saal, verneigt sich vor dem Thron und stellt sich auf. Es kommen die Herrscher aller Reiche, die man kennt
   (nicht im Krieg, nicht erobert), in den Farben ihres Reichs, mit Gemahlin oder Gemahl; sind es wenige, kommen die eigenen Adelshäuser dazu.
3. **Tanz:** Schreittanz und Springtanz zur Musik `fair.ball` (139 Sekunden), Paare auf einer ovalen Bahn. Der Gastgeber kann jeden Gast auffordern und tanzt dann mit ihm.
4. **Gespräche:** Kompliment (das richtige Lob trifft die Stärke des Reichs, das falsche seine Schwäche), Neuigkeiten, Geschenk, Vertrag aushandeln, zum Tanz bitten.
5. **Zwischenfall:** der **vergiftete Kelch** (ein fremder Mundschenk; aus dem Kelch steigen grüne Bläschen) oder ein **Streit** zweier Herrscher, den man schlichten muss.
6. **Abschied:** Wer sich wohlgefühlt hat, lässt ein Geschenk da.

## Neu: Wohlwollen
Jedes Reich merkt sich, wie es zum Spieler steht: −100 bis 100 (`war/Goodwill`, gespeichert beim Vertrag in `RealmState.Pact`), jeden Tag ein Punkt zurück zur Mitte. Fünf Stufen: erbost, kühl, höflich, freundlich, herzlich.
- Verträge und Frieden kosten bis zu 40 % weniger (oder 30 % mehr).
- Wer freundlich gesinnt ist, plant keinen Feldzug gegen den Spieler.
- Herzlich: Bündnis ohne Wartezeit, zwei Krieger mehr Waffenhilfe.
Darauf bauen später Geschenke und Geiseln, Handelssperren und die zerfallenden Reiche auf.

## Technik
- Kleider: `tools/entitygen/rulers/truppen_ball.py` (Kleid mit Schleppe, Hennin, Hörnerhaube, Schapel, Grafenreif, Houppelande, Tablett, Kelch), Bewegungen `truppen_alltag.ball()`. Ärmel, Schleier und Tablett hängen an Ketten (`truppen_export.FLAGS["alltag"]`).
- Der Tanz wird aus dem Schlag der Musik gerechnet (`festival/ball/BallDance`), auf dem Server und in jedem Spiel gleich, wie der Reigen (`festival/fair/Choreography`).
  Bahn: zwei Geraden (Länge S) und zwei Halbkreise (Radius R); innen der Herr, außen die Dame, er hält ihre Linke in seiner Rechten.
- Ablauf: `festival/ball/Balls` (läuft gerade, Buch der Bälle), `BallNight` (ein Abend), `BallTalks` (Gespräche über `TalkPayload`), `BallTrouble` (Zwischenfälle).
- Festschmuck: `festival/ball/BallDecor` – Kerzenleuchter und Rosengirlanden sind Wesen (`FairProp.CANDLES`, `ROSES`), das Licht sind unsichtbare Lichtblöcke; wo sie stehen, merkt sich das Buch der Bälle (`Balls.Book`), damit nach einem Absturz nichts zurückbleibt.
- Beim Streit treten alle zurück und schauen zu (`BallNight.makeRoom`).
- Film: `tools/werkstatt/filme/film31.py`; die Tanzszenen schließen in der Musik aneinander an (im Protokoll steht, bei welchem Achtel jede beginnt).

**Geschickt am 2.1.2027, 0:35 (Vorschau 31).** Offen: seine Note.
