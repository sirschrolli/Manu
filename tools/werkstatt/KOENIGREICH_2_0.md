# Das Königreich (Java 2.0, Fragerunde 5)

Seine Antworten vom 22.12. stehen in `WAHL_2_0.md`. Hier steht, in welcher Reihenfolge daraus etwas wird und wie es gebaut ist.
Regel wie immer: Was er nicht gewählt hat, wird nicht gebaut (kein Kronrat als Fenster, keine Münzen, keine zweite Stadt, keine Reichskarte …).

## 1. Hof halten (Vorschau 24)
Gewählt: Audienz im Thronsaal „Leute bringen Bitten, du entscheidest“ · Gericht halten „Strafe oder Gnade, das Volk merkt es sich“ · Herold „Verkündet deine Taten in allen Städten“.

- Paket `court`: `Court` (wer heute kommt, die Reihe vor dem Thron, Antworten und Urteile, Hofbuch je Spieler, Beinamen), `Pleas` (27 Bitten, nur Zahlen), `Trials` (10 Streitfälle mit je drei Zeugen),
  `Heralds` (Taten, Ausruf in der Siedlung und in Dörfern), `ListenGoal` (Bürger und Dorfbewohner laufen zusammen), `CourtierEntity` (alle Gäste und der Herold), `CourtCommand`.
- Fenster `client/army/CourtScreen`, Texte `datagen/CourtLang` (Länge prüft der Spieltest `court_texts`), Vorführungen `hof_halten` und `ausrufer` (`CourtShowcase`).
- Los geht es auf jedem Thron im eigenen Land (oder in einer eroberten Burg), bei Tag. Jeden Tag neue Leute. Manche Antwort zeigt sich erst am nächsten Tag (`Promise`).
- Zum Ausprobieren: `/kaw hof neu`, `/kaw hof bitte <id>`, `/kaw hof streit <id>`, `/kaw hof herold`.

## 2. Adel und Verrat (Vorschau 25, geplant)
Gewählt: Adelsfamilien „Bringen Truppen, stellen aber Forderungen“ · Verschwörung „Finde den Verräter am Hof“ · Attentäter „Kommen nachts, Wachen können sie stoppen“.

- Adelshäuser bieten in der Audienz ihre Treue an (Wappen, Gabe, Truppen). Alle paar Tage stellen sie eine Forderung (Fest, Geld, Amt, Partei ergreifen, Haus bauen). Treue steigt und fällt.
- Sinkt die Treue eines Hauses zu tief, plant jemand am Hof deinen Sturz: ein Brief ohne Namen, drei Verdächtige, Spuren bei den Bürgern und nachts am Brunnen. Anklage auf dem Thron.
- Wird der Verräter nicht gefunden (oder der Falsche beschuldigt), kommen nachts Attentäter (die vorhandenen `assassin` der Reiche). Soldaten in der Nähe entdecken sie.

## 3. Danach
- Feste: Erntefest „Mit Spielen, Essen und Tanz“, Jahrmarkt „Buden, Gaukler und besondere Händler“, Hofball „Gäste aus allen Reichen im Schloss“, Große Krönung „Mit Umzug, Musik und Feuerwerk“.
- Diplomatie: Handelssperren „Druck machen ohne Krieg“, Geschenke und Geiseln „Frieden sichern wie im Mittelalter“, Reiche zerfallen „Alte Reiche gehen unter, neue entstehen“.
- Gefahren: Diebesgilde „Bestehlen oder heimlich für dich arbeiten“.
- Wunder: Große Arena „Kämpfe und Turniere vor Zuschauern“, Hängende Gärten „Terrassen voller Blumen und Wasser“.
