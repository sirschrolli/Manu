# M_anzeige – Anzeigen, Beschreibungen, Fische, Einstellungen, Tasten (28.12.2026, ab 18:24)

Je Zeile: was er sähe · Java-Datei · Bedrock-Datei · Stand. „neu“ heißt: geschrieben und gezeichnet; ob es auf dem Server lief, steht dabei.

## Schon gleich (geprüft, nichts zu tun)
- Bossleisten samt Namen, Edelsteinen, Glanz, Mini-Bossen und Herrschern: gleiche Bilder, Schrift eher schöner · `BossBarRenderer` · `tools/kaw/bossbars.py`
- Himmelswacht „IM VISIER / Jetzt landen! / BANNPFEIL / 37 m“ ist da, nur als gemalte Schrift (darum fand `TEXTE_FEHLEN` die Worte nicht) · `SkyWardHud` · `tools/kaw/skyward.py`
- Notizen der Fische: alle 8369 stehen im Fischbuch, aus 1147 Sätzen zusammengesetzt; Wort für Wort gegen Java verglichen, eine weicht ab (Glutkeiler statt Hoglins, mit Absicht) · `FishingLang` · `fishing/notes.js`, `fishing/book.js`
- Beschreibungen an Gegenständen: die festen Zeilen stehen am Namen (`tip.…`), auch bei alten Stücken, und stapeln: Totems, Münzen, Stäbe, Vermessungsstab, Zaubertafel, Buntglas … · `itemtext.py`
- Fortschrittsmeldung: ein Kärtchen für viele, zum Schluss nur die Zahl · `CollectionToast` · `progress/toast.js`

## Unterschiede und was daraus wurde
1. Heldenanzeige stand dauernd unten statt drei Sekunden oben links · `HeroHud` · `hero/hud.js`, `leiste.py` · neu; „Steht immer da“ in den Einstellungen, beim ersten Mal ein Hinweis im Chat
2. Fähigkeit neben der Schnellleiste, Zauber mit Stufe rechts, Mana mit Kosten, Nachleuchten verlorener Herzen fehlten · `AbilityHud`, `SpellHud`, `ManaHud` · ebenda · neu
3. Vampir: nur ein Anteil statt Tropfen, Tag/Nacht, Wirkung, Blutpfad · `VampireHud` · `events/vampire/hud.js` · neu
4. Gruppe: ein Textschild statt Rahmen, Gesicht, Lebensleiste, Pfeil · `GroupHud` · `story/group.js`, `mitte.py` · neu. Ein Gesicht kennt Bedrock von niemandem: acht gemalte
5. Soldat im Blick, Kombo, Aufhelfen: Zeilen statt Anzeigen · `SoldierHud`, `ComboHud`, `DownedOverlay` · `war/army/glance.js`, `story/combos.js`, `story/downed.js` · neu
6. Alle diese Anzeigen auf der Konsole halb so groß wie in Java · `large()` in `core/screen.js` · neu
7. Aufstieg und Licht der Unsterblichkeit · macht m-held
8. Heerhaufen, Turnier, Angelwettbewerb: Zeile statt Leiste oben · `ServerBossEvent` · `hero/plain_bars.js`, `mitte.py` · neu; m-krieg sendet
9. Steckbrief, Siegelring und Bausatz hatten gar keine Beschreibung: Die Zeilen waren angemeldet, aber niemand schrieb sie ans Stück · `WantedPosterItem`, `CaptainRingItem`, `SiegeKitItem` · `core/lore.js` (`keepLore`) · neu
10. Kartenblatt ohne „Benutzen: entziffern“, Kleidung ohne „Ohne Wappen“, Vermessungsstab ohne „Bereich“ · neu
11. Münzstapel („Stapel: …“) und Kristalle („Aufgenommen: 3/50“) · steht jetzt über der Schnellleiste, wenn man sie in die Hand nimmt (an den Dingen selbst stapelten sie nicht mehr) · `hero/in_hand.js` · neu
12. Welt-Einstellungen fehlten bis auf drei · `ModServerConfig` · `core/world_options.js` · neu: Armee, Handel, Ladenpause, Belagerungsschaden, Heerhaufen, Tage dazwischen, Reihenfolge, Aufhelfen, Lagerfeuer, Jahreszeit
13. Tastenseite nannte weder die Zahlen des Hauptmenüs noch Drachen, Fledermaus und Aufhelfen · `ModKeyMappings` · `hero/keys_window.js` · neu

## Geht in Bedrock nicht
- `spatialSound` (3D-Klang), `structureGap` (Bauwerke liegen auf einem festen Raster), `soldierVoices` (die Sprüche gibt es im Paket nicht), `askFirstPlayer` und `vampireModeForNewWorlds` (fragt der Warteraum)
- Namen der Tierrassen („Merinoschaf“) in Todesmeldungen: Das Spiel nennt dort die Art; ein eigener Name ginge nur mit einem Schild über dem Kopf
- Wappen mit Mustern auf Kleidung: Bedrock färbt sie nur

## Für andere
- Fischfang: nach dem Fang stehen in Java Größe, „+ Schatz“ und „→ Beutel“ im Fenster (`FishingScreen`) · main
- Rätselkarte: „Entrollt bei x / z“ (`RiddleScreen`) · m-geschichte oder m-fenster
- Turnier: „Die Bahn ist nicht frei (bei x y z)“ nennt in Bedrock die Stelle nicht (`Tournament`) · m-krieg
