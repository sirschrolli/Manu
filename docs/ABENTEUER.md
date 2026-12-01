# Abenteuer (3.1) – Technik

Der Meilenstein 3.1 bringt Abenteuer abseits von Krieg und Siedlung: Questreihen beim Gildenherold, danach das Labyrinth mit
dem Minotaurus, tiefe Kerker und Piraten. Die Schritte stehen in [FAHRPLAN.md](FAHRPLAN.md). Grundsatz wie überall: schwer und
karg – Abenteuer bringen Geschichten und Wege, nicht Schätze im Überfluss.

## Questreihen (3.1.0)

**Die Reihen** (`quest/QuestChain`, ein Enum): Kennung, Stufe wie bei den Aufträgen (1 von Anfang an, 2 ab Heldenstufe 15,
3 ab 40), ein Bild für die Karte, der Lohn am Ende (Bronze, Heldenerfahrung, Ansehen, bei den Meistern obendrein ein
Schmuckstück) und die Kapitel. Ein Kapitel (`QuestChain.Chapter`) hat eine Art (`Kind`) und seinen eigenen kleinen Lohn:

| Art | Verlangt | Erfüllt |
|---|---|---|
| `SITE` | eine Spur finden | auf 10 Blöcke heran (`FOUND`, jede Sekunde geprüft), sobald die Spur steht |
| `GANG` | eine Bande stellen | ihr Hauptmann ist gefallen (Bande `BROKEN` oder fort) – gleich, wer ihn besiegt hat |
| `BRING` | etwas zum Gildenherold bringen | „Abgeben“ an der Tafel nimmt die Waren aus dem Inventar |
| `HUNT` | Wesen erlegen (`QuestTarget`, wie ein Jagdauftrag) | der Zähler ist voll (Anzeige über der Leiste) |
| `SLAY` | einen bestimmten Gegner bezwingen | er fällt, und man ist bis 48 Blöcke weit (`SLAY_REACH`) – das zählt für jeden dort |
| `REPORT` | zum Gildenherold zurückkehren | „Abgeben“ an der Tafel |

**Der Stand** (`quest/ChainLog`, Anhang `QUEST_CHAINS` am Spieler, bleibt beim Tod): die laufende Reihe, ihr Kapitel, der Zähler,
das Ziel (`Optional<BlockPos>`), die Nummer der Bande und die geschafften Reihen. `end(true)` trägt die Reihe als geschafft ein,
`end(false)` (Aufgeben) nicht – dann kann man sie neu beginnen. Eine Reihe zur Zeit.

**Der Ablauf** (`quest/QuestChains`): `start` prüft Stufe, Zustand (`LOCKED`, `OPEN`, `ACTIVE`, `BUSY`, `DONE`) und beginnt das erste
Kapitel; `begin` bestimmt das Ziel vom Herold oder vom Ziel des vorigen Kapitels aus und erzählt das Kapitel im Chat (Kopfzeile, Text,
Ziel mit Richtung und Entfernung aus `Bounties.direction`); `complete` zahlt den Lohn des Kapitels, meldet es und beginnt das nächste
oder `finish` – Münzen, Heldenerfahrung, Ansehen, bei den Meistern ein zufälliges Schmuckstück (keine Reliquie), Fortschritte
`kingdoms/quest_chain` und `kingdoms/quest_chains` (alle). Die Aktionen kommen über die Tafel (`Quests.act`: 10 Beginnen,
11 Abgeben, 12 Aufgeben).

- **Spur** (`SITE`): ein Platz 300 bis 500 Blöcke weit auf Land (`Bounties.findCamp`, sonst geradeaus nach Osten), vorgemerkt in
  `quest/QuestSites` (Anhang `QUEST_SITES` an der Oberwelt: Ort und Zufallszahl). Gebaut wird sie erst, wenn ein Spieler bis
  96 Blöcke herankommt und die Chunks laufen (`onLevelTick`, alle 40 Ticks) – vorher gilt sie als „wartend“ und zählt nicht.
  `quest/AmbushSite` baut den umgestürzten Wagen auf einem ebenen Platz (`Hideout.find`, Bäume fällen, `Hideout.clear`): Bretter
  als Wagenboden, Falltüren als Seitenbretter, Deichsel aus Zaun, zwei Räder an der Wand des Wagens und eins flach im Gras, die
  Plane aus Teppich, Fässer, Stoffballen, Heu, eine Laterne, eine Kiste mit Brot, Faden, Papier und Weizen; Wagenspuren aus
  Trampelpfad von Westen.
- **Bande** (`GANG`): eine neue `Gang` 150 bis 300 Blöcke hinter der Spur, ihr Angebot heißt `chain:<Spieler>:<Reihe>` – so steht sie
  auf keiner Steckbrieftafel. Ihr Lager entsteht wie bei den Steckbriefen (`Bounties.materialize`), und ihr Hauptmann
  (`BanditCaptain`) lässt statt des Siegelrings die **Schatulle der Karawane** fallen (`QuestChains.questGang`). Gibt man die Reihe
  auf, wird die Bande geschlossen (`CLOSED`) und zieht ab.
- **Gegner** (`SLAY`): Der Herold nennt das nächste Bauwerk, in dem er haust (`findNearestMapStructure` mit Suchradius 24:
  Gruft, Zwergenhalle, Brutgrotte) – findet er keins, sagt er, dass er es nicht genau weiß.

**Die Tafel** (`client/quest/QuestScreen`): zwei Reiter im Band („Aufträge“, „Questreihen“). `QuestBoardPayload` trägt dazu
`ChainLog.View` – den Stand, die Heldenstufe, wie viele der verlangten Waren man bei sich hat und den Namen des Hauptmanns.
Links die Karten (Zustand, Kapitelpunkte, Lohn), rechts die gewählte Reihe: Vorgeschichte (drei Zeilen), Kapitelliste mit ✔/▶/·,
der Zielkasten mit Leiste oder Richtung und die Knöpfe Beginnen, Abgeben und ✘ (Aufgeben mit zweitem Klick). Lange Titel werden mit
„…“ gekürzt – gemessen in ihrer eigenen Schrift (fett ist breiter).

**Das Wagenrad** (`block/WagonWheelBlock`, ein `FaceAttachedHorizontalDirectionalBlock` wie ein Knopf: Boden, Wand, Decke; die Form
mit `Shapes.rotateAttachFace`). Das Modell (`datagen/AdventureModels`) liegt flach: acht Felgen, jede um k · 45° um die Mitte gedreht,
mit eisernem Reif außen, vier Stäbe als acht Speichen, die Nabe mit Kappe; die Zustände drehen es wie einen Knopf. Gegenstände:
`registry/Adventures` (Rad, Schatulle).

**Spieltests** (`gametest/ChainGameTests`): `chain_caravan` (die ganze Karawane bis zum Lohn), `chain_captain` (der Hauptmann trägt die
Schatulle), `chain_crypt` (gesperrt bis Stufe 15, die Totenwache zählt nur Untote, ein fremder Gegner zählt nicht, der Gruftkönig, der Bericht,
der Lohn), `chain_abandon` (eine Reihe zur Zeit, Aufgeben und Neubeginn) und `chain_site` (die Spur steht mit Wagen, drei Rädern und
Kiste). Vorführung: `questreihen`.
