# Version 2.0, Teil 10: Der Krieg (geplant am 31.12.2026, noch nichts gebaut)

**Warum:** Seine Auswahl aus Fragerunde 3. In Vorschau 1 stecken davon schon: Wachhunde, Kriegshunde, Streitwagen, Fahnenträger, Kampfmagier, Meuchler, geplante Kriege (Rat, Späher, Heerlager, Wellen).
**Es fehlen:** Reiche gegen Reiche · Schlachtfelder bleiben · Mauern stürzen ein · Aushungern · Kanonen auf Türmen · Pulverfässer · Mut und Angst · Hauptleute mit Namen · Orden und Ehrungen · Gefallene ehren ·
eroberte Burgen verwalten · Flüchtlinge · Wiederaufbau · Siegesfeier.

**Regel:** Erst fragen (Karte unten), dann eine Kostprobe zeigen, dann bauen. Der Teil beginnt erst, wenn die Bewegungen (Teil 9) gefallen und Vorschau 16 draußen ist.

## Die Karte (acht Fragen, je vier Vorschläge; Mehrfachwahl, außer bei „Mauern“)
1. **Reichskrieg** – Wenn zwei Reiche gegeneinander kämpfen, was soll passieren? · Feldschlachten zum Zusehen · Du kannst dich einmischen · Burgen wechseln den Herrn · Beide wollen dich kaufen
2. **Schlachtfeld** – Was bleibt nach einer großen Schlacht liegen? · Waffen, Schilde, Banner · Krähen und Plünderer · Gräber der Gefallenen · Gras wächst nach Tagen darüber
3. **Mauern** (eine Antwort) – Wo dürfen Mauern einstürzen? · Nur an Burgen der Reiche · Auch deine Stadtmauer, Baumeister flicken sie · Auch Häuser, Baumeister flicken sie · Überall, du reparierst selbst
4. **Aushungern** – · Du belagerst Burgen, bis sie aufgeben · Sie wagen nachts Ausfälle · Sie belagern auch dich · Übergabe mit weißer Fahne
5. **Kanonen** – · Auf deinen Türmen · Auf Burgen der Reiche · Auch gegen Drachen · Pulverfässer zum Rollen
6. **Mut** – · Gegner fliehen, wenn ihr Hauptmann fällt · Auch deine Soldaten bekommen Angst · Banner, Trommel und du machen Mut · Drachen und Kanonen machen Angst
7. **Hauptleute** – · Wer entkommt, kommt stärker wieder · Jeder hat eine Eigenart und eine Schwäche · Sie steigen auf, wenn sie siegen · Du kannst sie anwerben
8. **Burgen** – Was willst du mit einer eroberten Burg tun? · Vogt einsetzen · Steuern und Vorräte · Besatzung aufstellen · Ausbauen und schmücken
(Orden, Grabmal, Flüchtlinge, Wiederaufbau und Siegesfeier hat er schon gewählt; Einzelheiten zeigt die Kostprobe.)

## Was schon da ist (Anknüpfungspunkte)
- `war/WarPlans` (Ablauf eines geplanten Kriegs), `WarState.War` (gespeichert; neue Felder immer mit Vorgabe lesen, damit alte Welten laufen), `WarCamp` (merkt sich, was vorher da war: `Placed`, dieselbe Art passt für Schlachtfelder), `Muster` (wen ein Reich schickt), `Threat`, `WarLessons`, `RealmMap`/`RealmBorders`
  (Grenzen, wem gehört welches Feld), `RealmState` (Zustand je Reich), `Dynasty` (Urteil über Herrscher), `Diplomacy` (Abmachungen).
- `entity/realm/troop/TroopCommand` (Plan des Hauptmanns, Rückzug bei halber Stärke) und `Engagement`: Hier gehören Mut und Angst hin.
- `siege/SiegeImpacts`: Steinkugeln reißen schon Löcher; Siedlungen der Spieler, das Reichsbanner und `siege_proof` sind geschützt; Einstellung `siegeBlockDamage`. Einstürzende Mauern bauen darauf auf.
- `war/Reign` (Steuern, Aufstand, Lehensdörfer), `war/RealmWar.conquer` (Eroberung, Tribut in der Schatztruhe): Anfang der Burgverwaltung.
- `army/Veterancy`, `army/Garrison`: Rang und Besatzung der eigenen Leute, Anfang für Orden und Grabmal.
- Donnerbüchse (`arms/BlunderbussItem`) und Klänge `sounds/item/arms`: Pulver, Knall und Rauch gibt es schon, die Kanone klingt danach.

## Reihenfolge, wenn er geantwortet hat
1. Mut und Angst, Hauptleute mit Namen (Verhalten, wenig Neues zu zeichnen). 2. Kanonen, Pulverfässer, einstürzende Mauern (eine Kostprobe als Film). 3. Reiche gegen Reiche, Schlachtfelder. 4. Aushungern, Burgen verwalten.
5. Danach: Orden, Grabmal, Flüchtlinge, Wiederaufbau, Siegesfeier. Jeder Schritt mit Spieltests und Leistungsmessung (`truppen_tempo`).
