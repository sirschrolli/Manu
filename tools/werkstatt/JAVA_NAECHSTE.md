# Offenes für die nächste Java-Fassung

(Neu angelegt am 28.12.2026, nachdem die Umgebung um 1:20 ausgetauscht wurde. Die alte Liste ist fort; jeder trägt nach, was er noch weiß.)

## Welt und Bauwerke (q-welt)
**Nicht der alte Wortlaut:** Von diesem Abschnitt (27.12., 23:57) kenne ich nur noch die drei Stichworte aus meiner Zusammenfassung, nicht mehr die genauen Stellen. Wer daran arbeitet, muss sie neu suchen.
- Uferdörfer (village_stilt): die Stege zwischen den Häusern.
- Stellen in Bauwerken, an die man nur springend kommt.
- Dorffeste: Seit eine Jahreszeit 32 Tage dauert, wird dasselbe Fest viermal in ihr gefeiert (alle acht Tage). Zu überlegen wäre, ob es sich dann wiederholt anfühlt.

## Bild (q-drachenbild)
Der alte Abschnitt ist fort, seine Punkte weiß ich nicht mehr einzeln. Neu gesehen am 28.12.:
- Erledigt für 1.1.1: Wappenzeichen Schwert schräg, Runen, Kreuze, Halbmond mit Stern und Fünfstern im Kreis aus den Bildern (Commits 5c46f7b0, a206fb89, 925d7947, bbbd5acc, 20070e44, db0feb54, db89a46d, 0035e89f).
- Gesehen und mit Absicht geblieben: gefüllte Fünfsterne (`block/temple/symbol_star`, `mob_effect/star_stride`, Bewertungssterne in Angel- und Küchenbuch, Sternbonbon, Sternfrucht, Seestern, Sternanis-Kekse), das Wurfnetz des Gladiators (`entity/ventor/net`, runde Maschen mit zwei dicken Hauptseilen) und der Zauberring (`entity/spell/ring`, vier dünne Speichen).
- `glass/WindowPattern.java`: Die Kommentare nennen noch „Kreuz: lateinisch“ und „gevierter Schild mit goldenem Kreuz“. Die Bilder zeigen längst einen Baum und einen Schrägbalken.

## Proben, die auf langsamen Rechnern umfallen (gesehen am 28.12.)
Derselbe Stand (e5f5d8da) bestand im Lauf 52217162140 alle 1379 Proben. Im gleichzeitigen PR-Lauf 52217173077 fielen beim ersten Mal zwei, beim zweiten Mal zwei andere. Das Spiel ist in Ordnung, die Proben warten nur nicht lange genug oder verlassen sich auf den Würfel:
- `fix11_lit_spawners` („Licht 0“): Nach 20 Ticks ist das Licht noch nicht gerechnet. Statt `runAfterDelay(20, …)` mit `startSequence().thenWaitUntil(Licht > 10)` warten.
- `realm_chorus_maw` („Er verpflanzt sich nicht“): In etwa einem von hundert Läufen landet er weniger als einen halben Block neben sich selbst. Die Schleife soll weiterversuchen, bis er wirklich woanders steht (`moved && distanceTo(from) > 0.5`), nicht nur bis `forceReplant()` wahr ist.
- `volcano_site` („0 Lavabomben“): Vermutlich ist der Chunk des Kraters unter Last noch nicht zugänglich, dann findet `getEntitiesOfClass` die frischen Bomben nicht. Vorher auf den geladenen Chunk warten oder den Ausbruch im nächsten Tick wiederholen.
- `triton_defends` („Die Wache greift den Hai nicht an“ nach 400 Ticks): Die Wache beginnt alle hundert Ticks von vorn, das reicht unter Last nicht immer. Mehr Zeit geben.
