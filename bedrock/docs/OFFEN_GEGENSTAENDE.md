# Gegenstände: was andere Themen noch daran tun, und wo sie anfassen

Alle Gegenstände der Java-Mod sind angelegt (Werte, Bild, Text, Kreativ-Gruppe, Halten in der Hand, am Leib), dazu Rezepte, Beute und Geschosse.
Hier steht, was an ihnen zu einem größeren System gehört und dort gemacht wird, und welche Schnittstellen es dafür gibt.

## Noch ohne Verhalten

| Gegenstände | gehört zu | was fehlt |
|---|---|---|
| Zauberstab, Zaubertafeln, Runen, Magietisch | Magie | Zaubern, Mana, Lernen |
| Waffen mit Künsten (Gezeitenspeer, Glutspeer, Sternenlanze, Phasenklinge, Morgenstern, Sense, Peitsche, Szepter, Bannhammer …), alle Waffen aus Dungeons | Magie | die Kunst selbst; Schaden, Reichweite, Schlagtempo, Haltbarkeit stimmen schon |
| Sturmdreizack | Magie | das Werfen; das Geschoss ist fertig: `throwTrident(player, tempo)` aus `items/shots.js`, danach `trident_back` über den Bus |
| Schilde | Magie | das Abfangen; das erhobene Bild kommt beim Schleichen von selbst |
| Rüstungssätze, Schwingen | Magie | Satzwirkung, Gleiten und Schwingenschlag (siehe unten) |
| Drachenhorn, Gezeitenhorn, Seelenglöckchen, Kompasse, Messlatte, Erzsucher | Magie | was sie beim Benutzen tun |
| Zubehör (107 Stücke), Rucksäcke, Herz- und Manakristall | Held | Plätze, Werte, Fach; sichtbar am Leib über `items/outfit.js` |
| Angeln, Köder, Fischbeutel | Handwerk | Auswerfen, Biss, Drill |
| Rezeptkarten, Speisen, Getränke, Fische | Handwerk | Lernen, Güte, Wirkung (Baustein `kingdomsatwar:eat` und `kingdomsatwar:fish` stehen am Gegenstand) |
| Runensteine, verzauberte Bücher, Verfluchtes, Tontafeln | Handwerk, Geschichte | Auftragen, Wirkung, Lesen |
| Kapuze, Wappenrock, Umhang | Held, Handwerk | Anlegen als Zubehör, Wappen vom Schneidertisch (gezeichnet wird bisher nur die Farbe) |
| Münzen, Baupläne, Zimmerschlüssel, Handelswaren | Siedlung | Kaufen, Bauen, Mieten |
| Kommandostab, Belagerungsgerät, Steckbrief, Hauptmannsring, Übungspuppe | Krieg | Befehle, Aufbau, Kopfgeld |
| Totems, Kraftäpfel, Siegelsplitter, Rätselkarte, Chronik, Expeditionsnotiz | Geschichte | Wirkung, Rätsel, Fortschritt |
| Tarotkarten, Blutfläschchen, Vulkanasche, Sternkarte | Ereignisse | Wirkung |
| Rückkehrrolle, Tiefenkompass, Meisterwürfel, Tresorschlüssel, Rissschlüssel, Windschlüssel | Dungeons | Wirkung |
| Drachen- und Pferderüstung (`*_dragon_armor`, `*_barding`) | Begleiter | Anlegen am Tier; gewöhnliche Pferde von Minecraft zeigen unsere Panzer nicht |

## Schnittstellen

**Kleider am Leib** – `items/outfit.js`: `wear(player, "hood" | "tabard" | "cloak" | "pack", stapel)` zieht an (die Farbe kommt vom Gegenstand), ohne
Stapel aus; `wearing(player)` sagt, was er trägt. Das Modul merkt es sich selbst, auch über Tod und Neustart. Gezeichnet wird es von einem unsichtbar
getragenen Teil (`kingdomsatwar:outfit` in `slot.armor.body`), dessen Schadenswert die Angaben enthält.

**Schwingen** – Bedrock gleitet nur mit `minecraft:elytra`, und sie müssen im Brustplatz liegen, bevor man in der Luft springt. Gedacht ist: Fällt
jemand mit unseren Schwingen, tauscht das Script sie gegen Elytren (`pack`/`unpack` aus `items/stack.js` merken sich das Stück als Eigenschaft
daran) und nach der Landung zurück. Währenddessen macht `wingsShown(player, 1…5)` die Elytren zu Feen-, Fehler-, Sternen-, Wyvernit- oder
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

## Anders als in Java

- Gerüstete zeigen Besatz und Wappen nur, soweit das Spiel es kann: Besatz ja, Bannermuster auf Kleidern nein.
- Getränkte Pfeile gibt es für die eigenen Tränke nicht (Bedrock kennt keine eigenen Trankarten).
- Glück verbessert Truhen und Beute nur dort, wo ein Script die Tabelle zieht (`luck(player)` aus `core/effects.js`).
- Kleidung färbt man im Kessel, nicht an der Werkbank.
- Das Netz hält über starke Langsamkeit fest; ein eigener Block kann in Bedrock niemanden festhalten.
- Kometenarmband, Messlatte und Ziffernblatt haben ein eigenes Muster an der Werkbank, weil sie in Java mit anderen Rezepten zusammenfallen.

## Nachprüfen

- `tools/haltung.py`, `tools/anprobe.py`, `tools/flugprobe.py` zeichnen Gehaltenes, Getragenes und Fliegendes nach Java und nach Bedrock nebeneinander
  (mit `--pruefen` nur die größte Abweichung).
- `tools/pruefe_gegenstaende.py PAKET` prüft Rezepte, Beute, Bilder, Texte und Attachables auf Kennungen, die es nicht gibt.
- Proben: `outfit`, `shots`, `potions`, `stack` (`tests/items.js`), `effects`.
