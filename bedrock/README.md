# Kingdoms at War für Bedrock

Die Bedrock-Fassung von Version 1.0 (gewünscht am 22. Dezember 2026). Bedrock kann keine Java-Mods laden: Hier entsteht dasselbe Spiel
noch einmal als **Addon** – ein Verhaltenspaket (`bp`) und ein Ressourcenpaket (`rp`), zusammen `KingdomsAtWar-Bedrock-<Version>.mcaddon`.

Ziel: Minecraft Bedrock **1.26.70** und neuer, ohne Experimente, auf Handy, PC und Konsole (dort über einen Server oder Realm).

## Wie es entsteht

| Ordner | Inhalt |
|---|---|
| `export/` | Was die Java-Mod über sich selbst sagt: `werte.tar.xz` (Gegenstände, Blöcke, Wesen, Kreativ-Reiter), `modelle.tar.xz` (Modelle aller Wesen und ihre abgetasteten Bewegungen). Geschrieben von `client/dev/BedrockExport.java` (Szene `bedrock`). |
| `tools/build.py` | Baut alles: liest `export/`, die fertigen Daten und Bilder der Java-Mod (`src/main/resources`, `src/generated/resources`) und die Ordner `bp/` und `rp/`. |
| `tools/kaw/*.py` | Die Umwandler, je Thema einer, jeder mit `run(ctx)`. |
| `bp/`, `rp/` | Von Hand Geschriebenes – Scripts, Sonderfälle, Fenster, Partikel. Es kommt zuletzt und gewinnt gegen Umgewandeltes. |
| `tools/check.py` | Prüft das fertige Paket ohne Spiel: Verweise (Bilder, Modelle, Animationen, Kennungen, Texte) und die JSON-Schemata von Mojang. |
| `tools/bds.sh` | Startet den Bedrock-Server von Mojang mit den Paketen und meldet, was im Protokoll steht (läuft nur in der Cloud). |

    python3 bedrock/tools/build.py ZIEL [--ohne-ton] [--nur items,blocks]   # -> ZIEL/bp, ZIEL/rp (und mit --packen das .mcaddon)
    python3 bedrock/tools/check.py ZIEL

## Regeln

- **Kennungen** wie in der Java-Mod: `kingdomsatwar:<name>`. Modelle `geometry.kaw.<name>`, Animationen `animation.kaw.<wesen>.<bewegung>`,
  Steuerungen `controller.animation.kaw.…`, `controller.render.kaw.…`, Partikel `kingdomsatwar:<name>`, Bilder unter `textures/kaw/…`.
- **Umgewandeltes nicht von Hand ändern** und nicht ins Repository legen – der Umwandler wird verbessert. Sonderfälle stehen in `bp/` und `rp/`.
- **Texte** immer über Sprachdateien (`de_DE`, `en_US`), in Scripts als `{ translate: … }`. Deutsch und Englisch sind Pflicht.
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
| `core/menu.js` | Fenster (`list`, `form`, `confirm`), die warten, bis der Spieler frei ist |
| `core/kinds.js` | `kind(id, { tick, spawn, hurt, die, interact })` – Verhalten je Wesensart; kennt alle geladenen Wesen ohne ständiges Suchen |
| `core/components.js` | eigene Bausteine für Gegenstände und Blöcke (`item("kingdomsatwar:…", {...})`, `block(...)`) |
| `core/vec.js`, `core/fx.js`, `core/combat.js` | Rechnen mit Orten, Partikel und Klänge, Schaden und Stöße |

Am Ende des Ladens schreibt `main.js` `[KAW] FERTIG` ins Protokoll; darauf wartet die Probe in der Cloud. Eigene Prüfungen liegen unter
`bp/scripts/tests/` und laufen nur, wenn das Paket mit `--proben` gebaut wurde.
