# Gegenstände: wo ihr Verhalten steht, und wo andere Themen anfassen

Alle Gegenstände der Java-Mod sind angelegt (Werte, Bild, Text, Kreativ-Gruppe, Halten in der Hand, am Leib), dazu Rezepte, Beute und Geschosse. Was an
ihnen zu einem größeren System gehört, steht dort. Offen ist nichts mehr: Jede Klasse von Gegenständen, die in Java etwas tut, hat in Bedrock ihr Script.

## Wer was macht

| Gegenstände | Script (`bp/scripts/…`) |
|---|---|
| Zauberstab, Zaubertafeln, Runen, Magietisch | `magic/` |
| Waffen mit Künsten, Schilde, Rüstungssätze, Schwingen, Bögen, Sturmdreizack | `gear/` (Werte der Teile: `gear/armor.js` aus `data/gear.js`) |
| Gezeitenhorn, Seelenglöckchen, Erzspürer, Meisterwürfel, Rissschlüssel, Windschlüssel, Leuchtfeuer | `gear/things.js`, `gear/tools.js`, `gear/beacon.js` |
| Drachenhorn, Drachen- und Pferderüstung, Drachenkompass | `companions/` |
| Zubehör, Rucksäcke, Herz- und Manakristalle, Kapuze, Wappenrock, Umhang | `hero/` (am Leib gezeigt von `items/outfit.js`) |
| Angeln, Köder, Fischbeutel, Fische | `fishing/` |
| Rezeptkarten, Speisen, Getränke, Runensteine, verzauberte Bücher, Verfluchtes, Stoffe | `craft/` |
| Münzen, Baupläne, Zimmerschlüssel, Handelswaren, Vermessungsstab | `town/` (Münzen: `core/coins.js`, Handelsfenster: `core/trade.js`) |
| Kommandostab, Belagerungsgerät, Steckbriefe, Hauptmannsring, Stechpuppe | `war/` |
| Siegelsplitter, Rätselkarte, Chronik, Wegsteine | `story/` |
| Totems, Äpfel der Macht, eigene Tränke, getränkte Pfeile, Leuchtqualle im Eimer | `items/` |
| Schatz-, See-, Sagen- und Ortskarten, Tontafeln, Münzen und Tafeln beim Archäologen | `finds/` |
| Tarotkarten, Blutfläschchen, Vulkanasche, Sternkarte, Expeditionsnotiz | `events/` |
| Rückkehrrolle, Tiefenkompass, Tresorschlüssel | `dungeon/` |

## Schnittstellen

**Kleider am Leib** – `items/outfit.js`: `wear(player, "hood" | "tabard" | "cloak" | "pack", stapel)` zieht an (die Farbe kommt vom Gegenstand), ohne
Stapel aus; `wearing(player)` sagt, was er trägt. Das Modul merkt es sich selbst, auch über Tod und Neustart. Was zu sehen ist, steht als Zahl im
Schadenswert eines Teils, das kein Fenster zeigt (`kingdomsatwar:outfit` in `slot.armor.body`). Gezeichnet wird es vom Brustpanzer, wenn einer getragen
wird (unsere, die von Minecraft, Schwingen, Elytra – `Armor.clothe` in `tools/kaw/armor.py`), sonst vom Kleider-Teil selbst; nie von beiden.

**Schwung beim Benutzen** – `core/arm.js`: `wave(player)` lässt den Arm einmal ausholen, wie es Java bei jedem Benutzen tut (Bedrock nur beim Schlagen und
Abbauen). Aufrufen, sobald etwas gewirkt hat; doppelt schwingt er nicht. Was über `gearItem` läuft, tut es von selbst, wenn `use` Ticks zurückgibt.

**Schwingen** – Bedrock gleitet nur mit `minecraft:elytra`, und sie müssen im Brustplatz liegen, bevor man in der Luft springt. Fällt jemand mit unseren
Schwingen, tauscht `gear/wings.js` sie gegen Elytren (`pack`/`unpack` aus `items/stack.js` merken sich das Stück als Eigenschaft daran) und nach der
Landung zurück. Währenddessen macht `wingsShown(player, 1…5)` die Elytren zu Feen-, Fehler-, Sternen-, Wyvernit- oder
Schöpferschwingen.

**Geschosse** – `tools/kaw/shots.py`, Wirkung in `items/shots.js` (nur für Geschosse von Spielern; Monster und Bosse bestimmen selbst, was sie
anrichten). Einzeln benutzbar: `snare`, `spin`, `gust`, `chill`, `entangle`, `isBane`. Eigenschaften: `kingdomsatwar:look` (Eisbrocken 1 = der große
des Yetis, Sternenpfeil 1 = Netzpfeil), `:held`, `:stuck`, `:returning`, `:wrapped`. Schaden eigener Geschosse zählt im Namen des Werfers
(`core/damage.js`), sonst gäbe es weder Erfahrung noch Beute.

**Fische** – `scripts/fishing/species.js` (erzeugt von `tools/kaw/fish.py`): alle 8.369 Arten als Textzeilen, die Bedeutung der Spalten steht oben in
der Datei; 400 Gegenstände, jede Art nennt ihren. Welche Art jemand gefangen hat, steht als Übersetzungsschlüssel `fish.kingdomsatwar.<art>` in der
Beschreibung des Fischs, so stapeln sich gleiche Arten.

**Beute** – `world.getLootTableManager().getLootTable("chests/castle_ruin")` und `generateLootFromTable`. Was eine Beutetabelle in Bedrock nicht kann
(Rezeptkarten einer Welt, eigene Verzauberungen, Flüche), steht als unsichtbare Zeile in der Beschreibung (`kaw:card:…`, `kaw:ench:…`, `kaw:curse`) und
wird beim Aufheben eingelöst. `scripts/data/loot.js`: Münzen von Monstern, Beute beim ersten Sieg.

**Waffen und Rüstungen** – `scripts/data/gear.js`: was das JSON nicht ausdrückt (halbe Schadenspunkte `fix`, Härte, Rückstoßschutz, Satz, `glider`).

**Tränke** – `items/potions.js`: die sieben eigenen Tränke, `splash` und `linger` für andere.

**Pfeile** – `arrowKind(gegenstand, geschoss, pfeil => …)` aus `gear/bows.js`: ein weiterer Pfeil für den Bogen und die Armbrust von Minecraft.

**Karten** – `chart(art, { from, away, skip })` aus `finds/maps.js` gibt eine Karte zum nächsten Bauwerk dieser Art, `mapTo(art, ort, { label })` eine zu
einem bestimmten Ort. **Handel** – `openTrade(player, händler, { kind … })` aus `core/trade.js`. **Bilder für Fenster** – `iconOf(kennung)` aus
`core/icons.js`.

**Letzte Rettung** – Reihenfolge tödlicher Treffer in `onDamage`: 295 Letztes Gefecht, 295.3 Totem, 295.6 Zweites Leben, 296 Licht der Unsterblichkeit.
Wer danach drankommt, fragt nicht mehr, ob jemand gerettet wurde. Nachricht: `saved { player, by }`.

## Anders als in Java

- Gerüstete zeigen Besatz und Wappen nur, soweit das Spiel es kann: Besatz ja; das Wappen auf Umhang und Wappenrock wählt man am Schneidertisch, statt es vom Banner zu nehmen.
- Getränkte Pfeile der eigenen Tränke fliegen von Minecrafts Bogen und Armbrust; Sternen-, Reif- und Meteorbogen verschießen, was sie immer verschießen.
- Karten zeigen Richtung und Entfernung statt eines gezeichneten Geländes (Bedrock lässt Scripts keine Karten zeichnen).
- Glück verbessert Truhen und Beute nur dort, wo ein Script die Tabelle zieht (`luck(player)` aus `core/effects.js`).
- Kleidung färbt man im Kessel, nicht an der Werkbank.
- Das Netz hält über starke Langsamkeit fest; ein eigener Block kann in Bedrock niemanden festhalten.
- Das Gezeitenhorn nimmt das Herz des Meeres aus dem Gepäck statt aus der anderen Hand (dorthin lässt Bedrock nur, was `minecraft:allow_off_hand` trägt).
- Kometenarmband, Messlatte und Ziffernblatt haben ein eigenes Muster an der Werkbank, weil sie in Java mit anderen Rezepten zusammenfallen.

## Nachprüfen

- `tools/haltung.py`, `tools/anprobe.py`, `tools/flugprobe.py` zeichnen Gehaltenes, Getragenes und Fliegendes nach Java und nach Bedrock nebeneinander
  (mit `--pruefen` nur die größte Abweichung); `haltung.py PAKET BILD.png steel_sword --schlag` zeigt sechs Augenblicke eines Schlags.
- Nur auf einem echten Gerät zu sehen: dass ein Attachable mitten im Schlag `variable.attack_time` des Spielers liest (`c.owning_entity->v.…`, so macht es
  der Speer von Minecraft mit seinen Werten). Läse es sie nicht, schlüge die Waffe wie vor 1.0.3 mit der Faust.
- Kleider ohne Brustpanzer: Ob ein Gerät den Platz `slot.armor.body` bei Spielern zeichnet, steht nirgends sicher (Mojang nennt ihn für `minecraft:attachable`
  und für Spieler, zeigt aber kein Beispiel). Dass der Wert darin ankommt, zeigt der Film vom 24.12. (5,3 bis 7,4 s: Die Elytra im Gleitflug trägt die
  Schwingen des Schöpfers, das steht nur dort). Blick am Gerät: Rucksack anlegen, keinen Brustpanzer, von außen ansehen. Ist nichts zu sehen, bleibt für den
  leeren Brustplatz nur ein sichtbares Stück „Kleidung“ darin (ohne Schutz, macht jedem Brustpanzer Platz).
- `tools/pruefe_gegenstaende.py PAKET` prüft Rezepte, Beute, Bilder, Texte und Attachables auf Kennungen, die es nicht gibt.
- Proben: `outfit`, `shots`, `potions`, `stack` (`tests/items.js`), `effects`.
