# Kingdoms at War für Bedrock

Die Bedrock-Fassung von Version 1.0 (gewünscht am 22. Dezember 2026). Bedrock kann keine Java-Mods laden: Hier entsteht dasselbe Spiel
noch einmal als **Addon** – ein Verhaltenspaket (`bp`) und ein Ressourcenpaket (`rp`), zusammen `KingdomsAtWar-Bedrock-<Version>.mcaddon`.

Ziel: Minecraft Bedrock **1.26.70** und neuer, ohne Experimente, auf Handy, PC und Konsole (dort über einen Server oder Realm).

## Wie es entsteht

| Ordner | Inhalt |
|---|---|
| `export/` | Was die Java-Mod über sich selbst sagt: `werte.tar.xz` (Gegenstände, Blöcke, Wesen, Kreativ-Reiter), `modelle.tar.xz` (Modelle aller Wesen und ihre abgetasteten Bewegungen), `bilder.tar.xz` (was das Spiel je Wesen und Gestalt wirklich zeichnet, dazu alle Angriffe). Geschrieben von `client/dev/BedrockExport.java` und `BedrockScenes.java` (Szenen `bedrock_werte`, `bedrock_modelle`, `bedrock_bilder`). |
| `tools/build.py` | Baut alles: liest `export/`, die fertigen Daten und Bilder der Java-Mod (`src/main/resources`, `src/generated/resources`) und die Ordner `bp/` und `rp/`. |
| `tools/kaw/*.py` | Die Umwandler, je Thema einer, jeder mit `run(ctx)`. |
| `bp/`, `rp/` | Von Hand Geschriebenes – Scripts, Sonderfälle, Fenster, Partikel. Es kommt zuletzt und gewinnt gegen Umgewandeltes. |
| `tools/check.py` | Prüft das fertige Paket ohne Spiel: Verweise (Bilder, Modelle, Animationen, Kennungen, Texte) und die JSON-Schemata von Mojang. |
| `tools/haltung.py`, `anprobe.py`, `flugprobe.py` | Zeichnen, wie ein Gegenstand in der Hand, am Leib oder im Flug sitzt – nach Java und nach dem gebauten Paket nebeneinander; `--pruefen` nennt die größte Abweichung. |
| `tools/pruefe_gegenstaende.py` | Prüft Rezepte, Beute und Attachables auf Kennungen, die es nicht gibt. Was Gegenstände anderen Themen anbieten: `docs/OFFEN_GEGENSTAENDE.md`. |
| `tools/bds.sh` | Startet den Bedrock-Server von Mojang mit den Paketen und meldet, was im Protokoll steht (läuft nur in der Cloud). |

    python3 bedrock/tools/build.py ZIEL [--ohne-ton] [--nur items,blocks]   # -> ZIEL/bp, ZIEL/rp (und mit --packen das .mcaddon)
    python3 bedrock/tools/check.py ZIEL
    python3 bedrock/tools/build.py ZIEL --grund FERTIGES_PAKET --nur keiner --proben   # nur Scripts und Texte darüberlegen (unter einer Sekunde)
    python3 bedrock/tools/vorschau.py ZIEL cave_troll,fire_dragon BILD.png --bewegung "idle@0|walk@2|roar@0.6"   # Wesen ansehen ohne Spiel

## Regeln

- **Kennungen** wie in der Java-Mod: `kingdomsatwar:<name>`. Modelle `geometry.kaw.<name>`, Animationen `animation.kaw.<wesen>.<bewegung>`,
  Steuerungen `controller.animation.kaw.…`, `controller.render.kaw.…`, Partikel `kingdomsatwar:<name>`, Bilder unter `textures/kaw/…`.
- **Umgewandeltes nicht von Hand ändern** und nicht ins Repository legen – der Umwandler wird verbessert. Sonderfälle stehen in `bp/` und `rp/`.
- **Texte** immer über Sprachdateien (`rp/texts/<thema>.de_DE.lang`, `<thema>.en_US.lang`; aus der Java-Mod Übernommenes nennt `<thema>.keys`), in Scripts
  als `t("…")`, mehrzeilig als `para("…")`. Deutsch und Englisch sind Pflicht.
- **Oberfläche** (JSON-UI): Jedes Thema schreibt seine Fenster in eine eigene Datei `rp/ui/kaw_<thema>.json` (Namensraum `kaw_<thema>`; der Bau trägt sie in
  `_ui_defs.json` ein) und hängt sie über `rp/ui/<bildschirm>.<thema>.part.json` in den Bildschirm von Minecraft ein (nur `modifications` und eigene
  Steuerelemente, nie ein ganzer Bildschirm) – der Bau mischt alle Stücke zu einer Datei.
- **Eigene Zeichen** (`rp/font/glyph_XX.png`): E0 und E1 gehören Minecraft. Frei: E2 Handwerk, E3 Held, E4 Bosse, E5 Geschichte, E6 Siedlung, E7 Krieg, E8 Magie,
  E9 Ereignisse, EA Dungeons, EB Klänge/Umgebung.
- **Umgewandelte Dateien ergänzen**, ohne den Umwandler anzufassen: `bp/<ordner>/<thema>.patch.json` mit `{"datei andere_datei": { … }}` – Objekte werden vereint, `null` löscht.
- **Kommentare** auf Deutsch, wie im Rest des Projekts.
- **Keine Dateien von Minecraft** ins Paket (auch keine Bilder oder Klänge von dort); wo die Java-Mod Klänge von Minecraft nutzt, verweist das
  Addon auf die gleichnamigen Klänge des Bedrock-Spiels.
- **Balance** wie in Java: schwer, Belohnungen karg; Herzkristalle nie sicher.
- **Leistung:** Ein Handy muss es schaffen. Nichts läuft in jedem Tick über alle Wesen; Bilder klein halten; Scripts verteilen Arbeit mit
  `system.runJob`.

## Scripts

`bp/scripts/main.js` lädt den Kern und danach die Themen. Jedes Thema ist ein Ordner mit `index.js`, das sich beim Laden selbst anmeldet.

| Kern | wozu |
|---|---|
| `core/time.js` | `every(ticks, fn)`, `later(ticks, fn)`, `job(generator)` – Fehler landen mit Namen im Protokoll statt alles anzuhalten |
| `core/store.js` | dauerhafte Daten als JSON: `world`, je Spieler, je Wesen; große Daten werden auf mehrere Eigenschaften verteilt |
| `core/text.js` | `t(key, ...args)`, `tell(player, …)`, `actionbar`, `title` |
| `core/hub.js` | das Hauptmenü (Gegenstand „Chronik“); jedes Thema meldet seine Einträge mit `menuEntry` an |
| `core/menu.js` | Fenster (`list`, `form`, `confirm`), die warten, bis der Spieler frei ist |
| `core/stats.js` | was einen Spieler stärker macht: jede Quelle (Talente, Zubehör, Rüstung, Speisen …) meldet ihre Werte mit `setStats`, hier werden sie zusammengezählt und angewendet |
| `core/coins.js` | Münzen: `pay`, `give`, `total`, `price` (als Text) – dazu `count`, `take`, `hand` für jeden Gegenstand |
| `core/kinds.js` | `kind(id, { tick, spawn, hurt, die, interact })` – Verhalten je Wesensart; kennt alle geladenen Wesen ohne ständiges Suchen |
| `core/components.js` | eigene Bausteine für Gegenstände und Blöcke (`item("kingdomsatwar:…", {...})`, `block(...)`) |
| `core/bus.js` | Nachrichten zwischen den Themen (`emit`, `on`); die Liste der Namen steht oben in der Datei |
| `core/damage.js` | der eine Weg für allen Schaden: `onDamage(name, reihenfolge, fn)`, `afterDamage(name, fn)` – nie selbst `entityHurt` abonnieren |
| `core/effects.js` | Wirkungen, die Bedrock nicht kennt (Steinhaut, Blutung, Versteinerung …): `apply`, `give`, `level`, `clear`, `luck` |
| `core/temporary.js` | `placeForAWhile(dimension, ort, block, ticks)` – Blöcke auf Zeit, die auch nach einem Neustart wieder verschwinden |
| `core/body.js` | Gesten, Haltungen und Gestalten der Wesen (`play`, `pose`, `look`) |
| `core/vec.js`, `core/fx.js`, `core/combat.js` | Rechnen mit Orten, Partikel und Klänge, Schaden und Stöße |
| `data/*.js` | erzeugt: `looks.js` (Gestalten, Haltungen, Gesten), `kinds.js` (alle Kennungen) |

**Proben** (`bp/scripts/tests/*.js`, nur mit `--proben` im Paket) laufen auf Mojangs Server nacheinander ab, mit einem echten simulierten
Spieler: `probe("thema", async ({ ok, equal, player, wait }) => { const { me, act } = await player(); … })` – Beispiel `tests/core.js`, was er
kann, steht in `tools/spieler/scripts/main.js`. Fenster beantwortet man mit `answers(me, ["Text des Knopfs", …])`. Gemessen auf 1.26.71: Der
Schaden in `core/damage.js` ist schon nach der Rüstung gerechnet; das Lauftempo setzt das Spiel bei jedem Losrennen zurück (darum `core/stats.js`).
**Falle:** Im Ereignis vor dem Schaden (`onDamage`) hat das Spiel ihn vom Leben des Ziels schon abgezogen. Wer dort „wäre das tödlich?“, „unter einem
Drittel?“ oder „volles Leben?“ wissen will, nimmt `hit.health` (das Leben vor dem Treffer; tödlich ist `hit.amount >= hit.health`). `applyKnockback` gibt
waagerecht nur das 0,4-Fache weiter. Listen in Ereignissen (`entityItemPickup.items`, `entityItemDrop.items`) lassen sich nicht durchlaufen (`for … of` bricht
ab): immer durch `several(…)` aus `core/several.js` schicken. Eigene Geschosse nennen als Angreifer sich selbst – `core/damage.js` setzt dafür den Werfer ein. Finger weg von
`minecraft:storage_item` (Inhalt geht verloren, Server stürzt ab).

**Sparsam sein.** Das Spiel läuft auf Handys: Dort rechnet ein Kern Welt und Skripte zugleich, drei- bis fünfmal langsamer als der Server in der Cloud. Die Probe
`leistung` misst, was die Skripte kosten (`TESTS=leistung probe.sh NAME 300`; die Zeilen `[PROFIL]` nennen Themen, Zeitgeber und Funktionen in Millisekunden je
Tick). Richtwerte: je Thema höchstens 0,15 ms in Ruhe, kein einzelner Schritt über 10 ms; große Arbeit verteilt `job`. Zeitgeber nur so oft wie nötig (`every(10…40)`,
jeder Tick nur, wo man es sieht), Spieler über `everyone()` (`core/everyone.js`) statt `world.getAllPlayers()`, Wesen über `kind(…)`/`all(…)` statt
`getEntities()`. Bewegte Blockbilder laufen immer alle und kosten auch ungesehen: nur, wo es nicht ohne geht.

## Wesen

`tools/kaw/entities.py` legt alle Wesen an: Aussehen (`entity_looks.py`), Verhalten (`entity_minds.py`).

- **Kennungen**: Wesen, die es auch in Minecraft gibt (Wiedergänger, Rind, Gerippe …), behalten in Bedrock die Vanilla-Kennung und bekommen nur unser
  Aussehen – so bleibt alles, was das Spiel mit ihnen kann (Tabelle: `tools/kaw/vanilla_ids.json`). Alle anderen heißen wie in Java `kingdomsatwar:…`.
- **Gestalt** (Rasse, Beruf, Rang, Spielart): Eigenschaft `kingdomsatwar:look`; die Nummern stehen in `scripts/data/looks.js` (`LOOKS`).
- **Haltungen** (sitzt, wütend, kniet, betet …): Bits der Eigenschaft `kingdomsatwar:poses` (`POSES`). **Gesten** (Biss, Brüllen, `attack_7` …): `CLIPS` mit ihrer
  Dauer in Ticks. Scripts benutzen dafür `core/body.js`: `play(wesen, "attack_7")`, `pose(wesen, "sit", true)`, `look(wesen, "smith/1")`.
- **Welche Abfrage des Spiels welche Haltung auslöst**, steht in `tools/kaw/entity_table.py` – dort nachbessern, nicht im Ergebnis.
- **Verhalten ergänzen**: `tools/kaw/minds/<name>.json` wird in das umgewandelte Verhalten gemischt (Bausteine, Gruppen, Ereignisse; `null` löscht). Eine Datei
  kann mit `"names": [...]` für mehrere Wesen gelten.
- **Familien** für Filter: `kaw` (alle), der Name selbst (`cave_troll`), dazu `kaw_soldier`, `kaw_realm`, `kaw_bandit`, `kaw_people`, `kaw_citizen`, `kaw_villager`,
  `kaw_dragon`, `kaw_boss`, `kaw_mage`, `kaw_dungeon`, `monster`, `undead`, `arthropod`, `aquatic`.
- Bosse und Künste sind Scripts: Das JSON gibt ihnen Leben, Schaden, Laufen, Zielen und den einfachen Hieb.
