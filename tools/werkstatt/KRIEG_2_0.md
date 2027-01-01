# Version 2.0, Teil 10: Der Krieg (geplant am 31.12.2026)

## Seine Wahl (Karte, 31.12., gegen 21:08)
- **Reichskrieg – alles vier:** große Feldschlachten (zwei Heere an der Grenze, man hört sie von weitem) · er kann mitkämpfen (wem er hilft, der schuldet ihm etwas) · Burgen wechseln den Herrn (die Grenzen auf der Karte verschieben sich) ·
  beide wollen ihn kaufen (Boten bieten Gold und Land für seine Hilfe).
- **Schlachtfeld – alles vier:** Waffen, Schilde und Banner (manches kann man aufheben) · Krähen und Plünderer (nachts) · Gräber der Gefallenen (mit Namen, auch von seinen Soldaten) · nach Tagen wächst Gras darüber.
- **Mauern: „Nur an Burgen der Reiche“** – seine Siedlung bleibt immer heil.
- **Aushungern – alles vier:** Nachschub abschneiden (nach einigen Tagen gibt die Burg auf) · nächtliche Ausfälle · sie können auch ihn belagern (Essen in der Siedlung wird knapp) · Übergabe mit weißer Fahne.
- **Kanonen – alles vier:** auf seinen Türmen · auf Burgen der Reiche · auch gegen Drachen · Pulverfässer zum Rollen (sprengen Tore und Mauern).
- **Mut – alles vier:** Gegner fliehen ohne Hauptmann · auch seine Soldaten haben Angst · Banner und Trommeln machen Mut · Drachen und Kanonen machen Angst.
- **Hauptleute – alles vier:** wer entkommt, kommt stärker zurück (mit Narbe, er erinnert sich) · jeder hat eine Eigenart und eine Schwäche, die man herausfinden kann · sie steigen auf, wenn sie siegen · man kann sie anwerben.
- Aus Fragerunde 3 (22.12., Wortlaut in `WAHL_2_0.md`): „Tapfere Soldaten auszeichnen“ · „Ehrenmal mit ihren Namen in der Siedlung“ · „Triumphzug durch deine Stadt“ · Flüchtlinge „Bitten in deiner Siedlung um Aufnahme“ · Wiederaufbau „Zerstörte Dörfer mit aufbauen, bringt Ansehen“.

**Warum:** Seine Auswahl aus Fragerunde 3. In Vorschau 1 stecken davon schon: Wachhunde, Kriegshunde, Streitwagen, Fahnenträger, Kampfmagier, Meuchler, geplante Kriege (Rat, Späher, Heerlager, Wellen).
**Es fehlen:** Reiche gegen Reiche · Schlachtfelder bleiben · Mauern stürzen ein · Aushungern · Kanonen auf Türmen · Pulverfässer · Mut und Angst · Hauptleute mit Namen · Orden und Ehrungen · Gefallene ehren ·
eroberte Burgen verwalten · Flüchtlinge · Wiederaufbau · Siegesfeier.

**Regel:** Erst fragen (Karte, beantwortet), dann eine Kostprobe zeigen, dann bauen.

## Stand (1.1.2027, 3:50)
- **Schritt 1 fertig (Vorschau 17):** `war/captain/*` (Quirk, Flaw, CaptainKit, CaptainBadge, Captain, Captains, CaptainDeals, OwnCaptains), `entity/realm/troop/CaptainMind`, `war/Courage`, `war/WarDrumBlock`, Fenster `client/army/CaptainOfferScreen` und `CaptainsScreen`,
  Texte `datagen/CaptainLang`, Tests `CaptainGameTests`, Szenen `hauptleute`, `hauptleute_flucht`, `hauptleute_duell`, `hauptleute_fenster`.
- **Schritt 2 fertig (Vorschau 17):** `siege/SiegeType.CANNON`, `siege/WallCollapse` (nur Burgen der Reiche; Halt über höchstens zwei Blöcke, Schutt als Rampe, nach drei ruhigen Tagen geflickt), `siege/CastleGuns`, `siege/PowderKegEntity`, `siege/Blasts` + `client/siege/BlastFx`
  (Explosionen: Der Server schickt nur Ort, Richtung, Stärke), Formen `tools/wesen/kanone.py`, Klänge `tools/audio/kanonen_klang.py`, Tests `CannonGameTests`, Szenen `kanone_bild`, `kanone_burg`, `kanone_tor`.
  Gemessen (`truppen_tempo`, Maschine ohne Grafikkarte): Server 1 ms ohne Heer, 7 ms bei 40, 9 ms bei 80, 17 ms bei 150 Kriegern (Grenze 50 ms).
- **Schritt 5 in Arbeit (Vorschau 22, Ehre und Feier):** `war/honour/*` (Deed: fünf Heldentaten, Honours: Orden und Ehrung, FallenBook: Buch der Gefallenen, GuardianStatueBlock, MemorialTabletBlock, FireBowlBlock, Triumph: Zug, Zuschauer, Feier, MarchGoal, SpectateGoal), Bauplan `BuildingType.MEMORIAL`,
  Fenster `client/army/FallenScreen`, Modelle `tools/kueche/ehrenmal.py`, Texte `datagen/HonourLang`, Tests `HonourGameTests`, Szenen `ehrenmal`, `triumph`. Zum Ausprobieren: `/kaw orden krone|schild|baer|schwerter|turm`, `/kaw triumph sieg`, dann `/kaw triumph`.
- **Burgen verwalten fertig (Vorschau 21):** `war/holding/*` (StewardKind, Holding, Holdings, Uprisings, StewardEntity, InsurgentEntity), Fenster `client/army/HoldingScreen`, Texte `datagen/HoldingLang`, Tests `HoldingGameTests`, Szene `burg_verwalten`. Zum Ausprobieren: `/kaw burg nehmen|tag|aufstand|verrat`.
- **Schritt 4 fertig (Vorschau 19, Aushungern):** `war/leaguer/Leaguer` (eine Belagerung, gespeichert), `Leaguers` (Beginn am Feldherrentisch mit 2 Zelten und 4 Soldaten im Umkreis, höchstens 170 Blöcke vor der Burg; Vorräte 2 + Größe Tage; Hunger, Überläufer, weiße Fahne, Herold, Bedingungen),
  `SupplyTrains` (Nachschubzug: Planwagen mit Wachen, abfangbar), `Sorties` (nächtlicher Ausfall: Zelte brennen, Geschütze werden beschädigt), `war/TownLeaguer` (Stufe SIEGE eines geplanten Kriegs: Lager und drei Posten sperren die Wege, drei Tage, Essen aus dem Speicher, Lösegeld),
  Fenster `client/army/LeaguerScreen` und `TermsScreen`, Bild `tools/belagerung_bild.py`, Texte `datagen/LeaguerLang`, Tests `LeaguerGameTests`, Szenen `burg_belagerung`, `stadt_belagert`. Zum Ausprobieren: `/kaw krieg belagern` (dann `zug`, `ausfall`, `hunger`, `fahne`), `/kaw krieg ring`.
- **Schritt 3 fertig (Vorschau 18):** `war/feud/Feud` (ein Krieg: Streit, Aufmarsch, Schlacht, Pause; wer zwei Schlachten gewinnt, siegt), `Feuds` (Ablauf, Uhr der Oberwelt, Boten, Lohn, Kunde), `FieldBattle` (Aufstellung, Sturm, Leiste, erster Hieb entscheidet die Seite, eigene Leute trifft man nur schleichend = Verrat),
  `Battlefields` (Fundstücke, zertrampelte Erde, Krähen, Plünderer, Gräber, Gras), `Vassals` (Burg unter fremdem Banner; die vier Stammburgen fallen nie), `MessengerEntity`, `RealmChart` + `client/army/RealmChartScreen` (Karte der Reiche, Knopf am Feldherrentisch),
  Modelle `tools/kueche/schlachtfeld.py`, ferner Schlachtlärm `tools/audio/schlacht_klang.py`, Texte `datagen/FeudLang`, Tests `FeudGameTests`, Szenen `feld_schlacht`, `feld_danach`, `feld_bote`, `feld_karte`. Zum Ausprobieren: `/kaw krieg reiche`, `/kaw krieg schlacht`.

## Die Karte, wie sie geplant war (acht Fragen, je vier Vorschläge; Mehrfachwahl, außer bei „Mauern“)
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
