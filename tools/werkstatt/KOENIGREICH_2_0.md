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

## 2. Adel und Verrat (Vorschau 25)
Gewählt: Adelsfamilien „Bringen Truppen, stellen aber Forderungen“ · Verschwörung „Finde den Verräter am Hof“ · Attentäter „Kommen nachts, Wachen können sie stoppen“.

- `court/Nobles`: zehn Häuser (Wappen, Gabe, Leute, Preis des Eids), höchstens drei schwören; Abgaben jeden Tag, alle paar Tage eine Forderung in der Audienz, Treue 0 bis 100.
- `court/Plots`: Sinkt die Treue eines Hauses zu tief, gibt es drei Verdächtige und drei Hinweise (Brief, Zeuge, nächtliches Treffen zum Anschleichen). Anklage auf dem Thron. Wird der Verräter nicht gefunden, kommen nachts zwei Attentäter; eigene Soldaten in der Nähe schlagen Alarm.
- Fenster `client/army/NobleScreen` (`/kaw adel`), Texte `datagen/NobleLang`, Vorführungen `adel` und `verrat`, Spieltests `noble_oath`, `noble_plot`, `court_door`.

## 3. Dorffest mit Tanz und Spielen (Vorschau 26)
Gewählt: Erntefest „Mit Spielen, Essen und Tanz“ (gilt für alle vier Dorffeste und an Festtagen auch für die eigene Siedlung, rund um ihr Banner).

- `festival/fair/Fair` gehört zu einem Festplatz (`FestivalEntity`): sucht ebene, freie Stellen (`Ground`), baut nichts, verschwindet mit ihm. Wer dazugehört, wird nicht gespeichert.
- Reigen (`Ring`, `Choreography`): acht Festgäste, drei Spielleute, Musik `fair.dance`; Server und Spiel rechnen dieselben Schritte nach dem Takt. Wer mittanzt (`Revel`, allen zugeschickt), wird von seinem eigenen Spiel geführt (`client/festival/RevelClient`), Schleichen hört auf.
- Spiele: Hau den Lukas (`Striker`, Glühwürmchen), Sackhüpfen (`SackRace`, Takt beim Springen), Hufeisenwerfen (`Horseshoes`, `HorseshoeItem`, `HorseshoeEntity`), Wettessen (`PieContest`). Der erste Sieg je Spiel und Festtag bringt einen Preis (Lebkuchenherz, Blumenkranz, Hufeisen) und neun Bronze. Keine Rangliste (abgelehnt).
- Zum Ausprobieren: `/kaw fest an` (oder `/kaw fest maifest|sonnwendfest|erntedankfest|lichterfest`), dann zu einem Dorf oder zum eigenen Banner.

## 4. Jahrmarkt (Vorschau 27)
Gewählt: „Buden, Gaukler und besondere Händler“. Am Tag nach Vollmond von 7 bis 20 Uhr, in den Dörfern und rund um das eigene Banner; am Abend davor wird er angesagt.

- `festival/fair/Market` gehört zu einem Marktplatz (`MarketEntity`), `Markets` kennt den Kalender, `Gathering` ist die gemeinsame Grundlage mit dem Dorffest. Sechs Buden (`Stalls`: Zuckerbäcker, Gewürze, Waffen mit einem Meisterstück, Tiere, Tuch, Karten), das Zelt der Wahrsagerin (`Oracle`: Karten, ferne Orte, die nächsten Tage, wer einem Böses will) und das Puppentheater (`PuppetPlay`).
- Die Händler (`KeeperEntity`) rufen, reden und verkaufen über das gewohnte Handelsfenster; gezähmte Tiere kommen aus `Pets`. Gespräche laufen über `network/TalkPayload` und `client/army/TalkScreen` (auch für spätere Gespräche gedacht).
- Gaukler: Jongleur, Akrobat (Rad), Feuerspeier, Stelzenläufer; eine Münze in den Hut, und sie zeigen etwas. Spielleute mit Drehleier (`fair.market`).
- Zum Ausprobieren: `/kaw jahrmarkt an`. Vorführungen `marktbuden`, `marktgaukler`, `marktzelt`, Spieltests `market_*`.

## 5. Danach
- Feste: Große Krönung „Mit Umzug, Musik und Feuerwerk“ (Vorschau 28, in Arbeit), Hofball „Gäste aus allen Reichen im Schloss“.
- Diplomatie: Handelssperren „Druck machen ohne Krieg“, Geschenke und Geiseln „Frieden sichern wie im Mittelalter“, Reiche zerfallen „Alte Reiche gehen unter, neue entstehen“.
- Gefahren: Diebesgilde „Bestehlen oder heimlich für dich arbeiten“.
- Wunder: Große Arena „Kämpfe und Turniere vor Zuschauern“, Hängende Gärten „Terrassen voller Blumen und Wasser“.
