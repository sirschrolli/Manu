# m-krieg: Krieg, Truppen, Reiche, Belagerung, Räuber, Turnier, Gruppe – Abgleich Java 1.1.1 / Bedrock (28.12.2026, ab 18:22)

Je Zeile ein Unterschied: was er sähe · Java-Datei · Bedrock-Datei · Stand (behoben in <Commit> / geht nicht, weil … / offen).
Stand der Arbeit: siehe ganz unten („Wo ich bin“).

## Funde

(Zahlen, Rezepte, Schadenswerte der Truppen, Ausbildung, Veteranen, Söldnergewichte, Proviant, Heerhaufen, Gruppe, Kombinationen, Turnier, Stechpuppe, Lanze, Diplomatie, Herrscher: Zeile für Zeile verglichen, gleich.
Alle Texte der Java-Pakete meines Bereichs gibt es auch in Bedrock – bis auf die Antworten der Verwaltungsbefehle /raid und /realms.)

| was er sähe | Java | Bedrock | Stand |
|---|---|---|---|
| Banner an Burgen, Wachtürmen, Räuberburgen und in den Dörfern: Java zeigt Turm, Rabe, Sonne, Schwan, Löwe, Adler, Wolf, Schwert, Krone; Bedrock eine Raute | war/Realm.heraldry, RealmNames | tools/kaw/banners.py (neu), war/realm/banners.js (neu), structures.py, castle.js, villages.js | in Arbeit (gebaut, wird geprüft); schon gebaute Burgen: nur unsere eigenen, unveränderten Banner werden getauscht |
| Eroberte Burg: Banner mit goldener Krone (Bedrock: Raute); als Trophäe das Reichsbanner (Bedrock: ein Schild); fehlende Bahnen hinter dem Thron hängen neu | war/RealmWar.conquer | war/realm/castle.js | in Arbeit |
| Besiegter Hauptmann lässt das Banner seines Reichs fallen (Bedrock: ein einfarbiges) | war/Disguise.onDrops | war/realm/watch.js | in Arbeit |
| Waffenrock und Schabracke mit dem Banner eines Reichs färben: das Wappen steht dabei, und nur mit genau diesem Wappen gilt man als einer der Ihren (Bedrock: jede gleiche Farbe genügte) | war/Disguise, tailoring | craft/tailor.js, war/realm/disguise.js | in Arbeit |
| Erstes Betreten eines Reichs: drei Zeilen im Chat gleich beim Titel (Bedrock: erst vor der Burg) | war/RealmWar.announceBorder | war/realm/land.js, castle.js | in Arbeit |
| Rechtsklick mit leerer Hand auf den eigenen Soldaten: Java schaltet den Befehl weiter (folgt → hält Stellung → Patrouille) und er salutiert; Bedrock öffnete ein Fenster | entity/soldier/SoldierEntity.mobInteract | war/army/windows.js | behoben in 0d00a84d (Probe „Hand: Soldat und Söldner“); das Fenster kommt geduckt mit irgendetwas in der Hand |
| Söldner: Java heuert mit einer Münze in der Hand sofort an und nennt sonst seinen Preis; Bedrock öffnete ein Fenster | SoldierEntity.offerService | war/army/windows.js | behoben in 0d00a84d |
| Kommandostab: Die Beschreibung verspricht „Ducken + Himmel: alle kehren heim“ und „Geduckt an einem Soldaten: entlassen“; es öffnete sich aber beide Male ein Fenster | army/CommandBatonItem | war/army/orders.js, windows.js | behoben in 0d00a84d |
| Belagerungsgeräte: Die Beschreibung verspricht „Ducken + leere Hand: zerlegen“, beim Planwagen „Laderaum“ und „Ducken + Axt: zerlegen“; es öffnete sich aber ein Fenster | siege/SiegeWeaponEntity, SiegeWagonEntity | war/siege/engine.js, wagon.js | behoben in 0d00a84d. Der Laderaum geht nur am echten Gerät auf (nicht prüfbar); tut er es nicht, kommt nach einer halben Sekunde das Fenster des Wagens |
| Mit einer Axt oder Leiter in der Hand ließ sich keine Waffe bemannen (Fehler in Bedrock) | – | war/siege/engine.js | behoben in 0d00a84d |
| Beim Nachladen knarrt die Winde alle 12 Ticks und klackt am Ende; in Bedrock still | siege/SiegeWeaponEntity.reloadSounds | war/siege/engine.js | behoben in 0d00a84d (Probe) |
| Risse am Tor, während der Rammbock zustößt; in Bedrock sah man nichts wachsen | siege/SiegeWeaponEntity.ramBlow | war/siege/engine.js, rp/particles/krieg | behoben in 0d00a84d (als Teilchen auf der getroffenen Seite; am Gerät ungesehen) |
| Gruppenfenster, Seite eines Mitglieds: Truppen verleihen und zurückrufen fehlte | client/group/GroupScreen | war/army/loans.js | behoben in 0d00a84d (Probe) |
| Planwagen auf und zu: Fassgeräusch fehlte | siege/SiegeWagonEntity | war/siege/wagon.js | behoben in 0d00a84d |
| Bolzentreffer: zweiter Klang (kritischer Treffer) fehlte | siege/SiegeImpacts.bolt | war/siege/impacts.js | behoben in 0d00a84d |
| Heilen am Feldherrentisch: Lederrascheln je Mann fehlte | army/Training.healAll | war/army/windows.js | behoben in 0d00a84d |
| Räuber im Lager, Piraten am Schiff: Schlägt oder beschießt man einen, kommen alle, auch die hinter dem Zelt oder unter Deck; der Hauptmann ruft beim Anblick des Spielers seine Bande. In Bedrock griff nur an, wer einen selbst sah (und die Piraten zuckten beim Ruf ihres Kapitäns alle rot auf) | HurtByTargetGoal.setAlertOthers, PirateEntity.call, BanditCaptain.setTarget | war/bounty/captive.js (`rouse`), pirates.js, mobs/beasts/outlaws.js, tools/kaw/bounty.py | in Arbeit |
| Gefangene: Java führt an einer Eisenkette, Bedrock am braunen Strick | client/renderer/ChainLeash | war/bounty/captive.js, tools/kaw/chainleash.py (neu) | in Arbeit (nur am Gerät zu sehen, gerechnet stimmt sie) |
| Räuberlager: zwei niedrige Zelte aus Wolltreppen und -stufen an denselben Stellen wie in Java, Laterne, Plätze der Bande (Bedrock: Blöcke und andere Plätze) | bounty/Hideout | war/bounty/hideout.js | in Arbeit |
| Steckbrief: wo das Lager liegt, steht mit Koordinaten darauf (Fenster und Beschreibung) | client/bounty/WantedPosterScreen, WantedPosterItem | war/bounty/board.js, gangs.js | in Arbeit |
| Am Boden: Einem Freund hilft man auf, indem man ihn mit der Benutzen-Taste festhält (Bedrock: nur geduckt daneben) | group/Downed | story/downed.js | in Arbeit (beides geht; das Halten ist nur am Gerät zu prüfen) |
| Aufstand niedergeschlagen: Glocke; Stadtkasse leeren und Tribut empfangen: Kettenklirren; Herold verkündet einen Erlass allen in der Siedlung, nicht nur den Herrschern | war/Reign.quelled, collect, decree; PlayerRealms | town/reign.js, war/realm/lords.js | in Arbeit |
| Gesandter: Sieht man ihn an, steht „Gesandter von Eisenmark“ über ihm | entity/realm/RealmEnvoyEntity | war/realm/envoy.js | in Arbeit (nur deutsch: Namensschilder kann das Spiel nicht übersetzen) |
| Reiterhieb im Galopp und Meisterstoß an der Stechpuppe klingen wie ein kritischer Treffer | knight/MountedCombat, QuintainEntity | war/knight/riding.js, quintain.js | in Arbeit |
| Turnier, „Die Bahn ist nicht frei“: die Stelle mit Koordinaten (Bedrock nannte nur Richtung und Entfernung) | tourney/Tournament | war/tourney/tournament.js | in Arbeit (beides steht da) |
| Heerhaufen und Turnier: Java zeigt eine Bossleiste, Bedrock eine Zeile mit acht Kästchen | war/RealmRaids.updateBar, tourney | war/realm/raids.js, tourney | in Arbeit (gehört mit 3102be1c und e587d29d von m-anzeige zusammen) |
| Gruppenchat umschalten (alles, was man schreibt, geht an die Gruppe) | group/Groups | story/group.js | geht nicht: In der stabilen Fassung kann ein Script nicht mitlesen, was jemand in den Chat schreibt; /kaw:g bleibt |
| Startfrage „fragen / allein / gemeinsam“ im Gruppenfenster | group/Lobby | – | kein Unterschied auf dem Realm: Auf einem eigenen Server zeigt auch Java diesen Knopf nicht |
| Freunde und Ziele leuchten durch Wände (Umriss) | client/group | – | geht nicht: Bedrock kennt keinen Umriss durch Wände |
| Das Tuch der Banner weht | – | – | geht nicht: Eigene Blöcke haben keine Bewegung |

## Für andere

- m-held oder m-handwerk: Das Wappen auf dem eigenen Waffenrock und Umhang zeigt Bedrock nicht, nur die Farbe. Am Gegenstand steht es seit diesem Stand (`kaw:arms`).
- m-geschichte: `story/ambush.js` legt einen Teppich, wo Java eine weiße Wollstufe hat (1, 0, −2). m-welten: `events/expedition/camps.js` baut Zelte aus Wollblöcken; Wolltreppen und -stufen gibt es in Bedrock inzwischen.
- m-wesen: Auch Gänse, Wildschweine, Mammuts, Kentauren, Risshunde, Umbrer-Wachen, Tritonen und Riesenkrabben rufen in Java ihresgleichen, wenn man eines schlägt (`setAlertOthers`; der Umwandler merkt es sich in `entity_minds.py`, `self.alerts`, benutzt es aber nicht; `alert_same_type` kennt das Spiel nicht mehr). Der Weg über eine Gruppe „kaw:alarm“ steht in tools/kaw/bounty.py.
- m-fenster: Gesandter und Herrschaft sind noch Listen.

## Wo ich bin (20:02)
Alles Offene ist geschrieben und wird gerade auf dem Server geprüft (Lauf mkrieg_4), danach Festschreiben in zwei Teilen: Banner und alles Übrige; Bossleisten (zusammen mit m-anzeige).
