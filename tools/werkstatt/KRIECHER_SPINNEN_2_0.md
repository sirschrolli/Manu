# Version 2.0, Teil 6: Creeper (Kriecher), danach Teil 7: Spinnen

Angefangen am 30.12.2026, 22:54. **Nur Java.** Bedrock ruht, bis er es ausdrücklich sagt. Reihenfolge von ihm: erst die Creeper, „direkt danach“ die Spinnen.

## Sein Auftrag (wörtlich, 30.12., 22:54)
„Ich möchte das die Creeper verändert werden. Neue Animationen und mehr Designs die aktuellen Designs sind eine 1/10 zudem sollen unterschiedliche Creeper unterschiedliche Attacken haben und auch anders funktionieren. Creeper sollen zudem kein blockschaden mehr machen dafür aber stärker sein.
Direkt danach möchte ich das die Spinnen noch besser werden. Die Designs sind eine 7/10 und die Animationen eine 8/10 beides soll eine 10/10 sein. Spinnen sollen auch an Decken krabbeln können und eigene Attacken und Verhaltensweisen haben.“

## Seine Wahl (Karten, 30.12., 23:00)
**Creeper**
- Designs: **jede Art ganz anders** – eigener Körper je Gegend, mal Pflanze, mal Tier, mal Stein oder Pilz.
- Neue Arten zu Wald, Wüste, Schnee, Höhle, Dschungel: **alle vier Gruppen** – Sumpf (voller Faulgas) und Küste (Tang und Muscheln, schwimmt), Berge (aus Fels, rollt) und Tiefe (Kristall mit scharfen Splittern), Nether (Magma) und Ende (teleportiert sich zu dir),
  ein **seltener Riese** (doppelt so groß, eigene Lebensleiste, gute Beute).
- Attacken: **Sprengsamen werfen** (auf Abstand, die Samen gehen am Boden hoch), **sich tarnen** (als Busch, Kaktus, Schneehaufen oder Stein warten, bis du nah bist), **packen und festhalten** (Ranken oder Arme, während die Lunte brennt). **Nicht gewählt:** zerplatzen und nachwachsen.
- „Stärker“ heißt: **zäher, mit Nachwirkung** – viel mehr Leben, und Feuer, Gift, Frost oder Dornen bleiben am Boden; in guter Rüstung überlebt man einen Volltreffer knapp.
- Kein Blockschaden, bei keinem Creeper.

**Spinnen**
- Decke: **alles** – lauern und fallen lassen, am Faden abseilen (und wieder hinauf), von oben angreifen (Netze und Gift), dich über Wände und Decken jagen.
- Attacken und Verhalten: **alles** – einspinnen (freistrampeln, ein Freund schneidet dich los), Netze als Falle in Gängen, Falltür im Boden (Sand, Moos), Brut auf dem Rücken.
- Aussehen: **alles** – mehr verschiedene Körper (Springspinne, Schwarze Witwe, Weberknecht), gruseliger und echter (Haare, glänzende Augen, bewegliche Kiefer, tropfendes Gift), schönere Muster und Farben je Gegend, unterschiedliche Größen (handgroß bis Pferd).
- Für: alle in der freien Welt, auch die in Dungeons (Eisspinne, Spinnlinge, Brutmutter), auch die Bosse (Spinnenkönigin, Spinnenritter, Sternenweberin).
- Dazu schrieb er: „Die mooslibge sind zwar ganz gut aber es sollte etwas besseres angepassteres dafür geben was auch besser aussieht“ (die Mooslinge vertreten die Spinnen im Arachnophobie-Modus). Zweite Karte, 23:03: **Geckos und Echsen** statt der Mooslinge.

## KURSWECHSEL (31.12., 00:31, wörtlich) – geht allem darüber vor
„**Die Creeper sollen nicht so aussehen… die sollen schon Standard bleiben nur verbessert**“ (Antwort auf die Kostprobe mit den ganz eigenen Körpern).
Karten dazu (01:16): **Farbe und Details** je Gegend (Wüste sandfarben mit Stacheln, Schnee weiß mit Eiszapfen, Höhle mit Leuchtpilzen …) · **3D-Haut** (dieselbe Haut wie in
Minecraft, aber die Pixel stehen leicht hervor) · Riese: **riesiger normaler Creeper** mit Moos und kleinen Bäumen auf Kopf und Rücken.
→ Die Körper aus `tools/wesen/kriecher.py` kommen nicht in die Mod. Form, Gesicht und Haut holt sich die Mod beim Start aus dem Spiel des Spielers (nichts davon liegt im Projekt oder wird
nachgezeichnet), darauf kommen Farbe, Relief, eigene Details je Gegend und neue Bewegungen. Attacken, Felder, Tarnung, Leben: bleiben wie zugesagt.
**Lehre für die Spinnen:** erst eine Kostprobe zeigen und sein Urteil abwarten, bevor viel darauf gebaut wird.

## Zugesagt
Erst eine **Kostprobe** (Bild der neuen Creeper), dann **Vorschau 11** (elf Arten und der Riese), dann **Vorschau 12** (die Spinnen samt Geckos).

## Heute (Stand Vorschau 10), damit man weiß, was sich ändert
- `entity/creature/monster/PlantCreeper` (id `creeper`, Look wald/wueste/schnee/hoehle/dschungel im NBT) erbt den Creeper von Minecraft: 20 Leben (mal 2 durch `Hardness`), Sprengkraft 3 mit Blockschaden; Schaden schwer mal 1,5 mal 1,5: aus einem Block Abstand 74 Rohschaden, in Diamantrüstung rund 62.
  Gestalt: die Quader von Minecraft mit einer Hülle aus Blättern (`CreeperGeometry`), Attacken ausgewürfelt aus FEINT, FUSE_LEAP, SPORES, VINE (`Family.KRIECHER`).
- `WildSpider` (wald/wueste/dschungel/schnee), `WildCaveSpider`, Eisspinne, Spinnling, Weberin, Brutmutter (Mini-Boss), Königin, Ritter, Sternenweberin und ihre Kleinen. Beine setzen sich einzeln (`client/renderer/monster/SpiderRig`), Attacken SPIT, LUNGE, BITE, SKITTER, LEECH.

---

# Bauplan der Kriecher (Vorschau 11)

**Werkstatt `tools/wesen/`** (Bildpunkte, 16 = 1 Block; x links des Wesens, y oben, z vorn). Formen aus Abstandsfunktionen (`formen.py`) werden zu Würfelflächen mit gemalter,
beschatteter Oberfläche (`gestalt.py`); Bewegungen sind kleine Python-Funktionen je Bild (`bewegung.py`), Beine über Beinrechnung mit festen Füßen.

| Datei | Inhalt |
|---|---|
| `kriecher.py` | die elf Arten und der Riese; `python3 kriecher.py schau AUS.jpg [ART…]` |
| `kriecher_clips.py` | alle Bewegungen; `pruefen` (rutschen die Füße?), `bogen AUS.jpg ART [CLIP@TICK…]`, `film AUS.mp4 [ART…]` |
| `felder.py` | elf Felder am Boden, Wurzelgriff, Samen, Stachel, Kristallspeer, Tangseil, Blasen im Faulgas |
| `ausgeben.py` | `kriecher`, `felder` → `assets/kingdomsatwar/beast/*.beast` und `textures/entity/beast/*`; `zeiten` → `CreeperClips.java` |

**Spielfenster `client/beast/`** (für alle künftigen Wesen): `BeastShape` (liest `.beast`), `BeastCube` (viele Vierecke, Abgewandtes fällt weg), `BeastPose`, `BeastAnimator`
(Schritte, Überblendung, Federn, Blick, Blinzeln, Zerplatzen), `BeastModel(s)`, `BeastRenderer` (Grundlage jedes Zeichners), `BeastView`. Feinheit nach Entfernung: 13 und 36 Blöcke.

**Server `entity/creature/creeper/`:** `CreeperMotor` (was er gerade tut: `CreeperAct`), `CreeperGoals` (Tarnen, Zünden, Abstand halten, Verfolgen), `Detonation` (nur Lebewesen, keine Blöcke,
keine Gegenstände), `Aftermath` (Feld je Art), `CreeperShot`, `RootSnare`, `CrystalSpear`, `KelpRope`, `GasCloud`. Attacken: `combat/moves/CreeperMoves`, je Art eine Familie `KRIECHER_*`.
Der Knall läuft über `CreeperMixin` → `PlantCreeper.burst()`.

| Art | Attacke | bleibt zurück | Tarnung | Verhalten |
|---|---|---|---|---|
| wald | Wurzeln halten fest | Dornenranken | Baumstumpf | |
| wueste | Stachelfächer | Stachelfeld (sticht, wer läuft) | Kaktus | wer ihn schlägt, sticht sich |
| schnee | stürmt mit den Hörnern | Eis und Frost | Schneehaufen | läuft mit brennender Lunte weiter |
| hoehle | Sporen: blind und vergiftet | Pilzfeld | Pilz | blind: hört nur (schleichen!) |
| dschungel | wirft Sprengsamen | Säurepfütze | zugeklappte Falle | hält Abstand |
| sumpf | Faulgas, das zündet | Morast mit Stichflammen | im Schlamm | schwimmt |
| kueste | Tangseil zieht heran | Seeigel und Quallen | Schneckenhaus | schwimmt |
| berg | rollt als Fels, Pfeile prallen ab | Geröll | Felsblock | |
| tiefe | Reihe Kristallspeere | Splitter | Kristall im Fels | Pfeile prallen oft ab |
| glut | rennt hindurch, der Boden brennt | Lavafeld | erloschener Fels | feuerfest, Nether |
| leere | Sog | Riss, der zieht | Haufen Endstein | taucht hinter einem auf, End |

**Urkriecher** (`entity/miniboss/UrkriecherEntity`): schläft als Hügel, `world/HillLairs` legt ihn sehr selten auf eine Waldlichtung (auch in alten Welten). Erdstoß mit Welle zum Überspringen,
Wurzelwald, Samenregen, Gebrüll (ruft Waldkriecher). Feuer 1,5-fach, Äxte 1,25-fach. Eigene Leiste: `tools/bossbar_textures.py` (Bildnis aus der Werkstatt: `WESEN_PORTRAIT`).

**Klänge:** `tools/audio/kriecher_klang.py` (aus denselben freien Aufnahmen; Nennung über `kriecher_quellen.txt`). **Eier:** `tools/items_eggs_kriecher.py`.

**Prüfen:** `TESTS='kingdomsatwar:creeper_* kingdomsatwar:urkriecher_*'`; Bilder `kriecher`, Filme `film_kriecher_angriff1–4`, `film_kriecher_knall1–3`, `film_kriecher_gang`,
`film_kriecher_tarnung`, `film_kriecher_riese`.

## Folgen für Bedrock (ruht, erst wenn er es sagt)
Alles hier ist neu (Gestalten, Attacken, Felder, Riese). Die alten Kriechertexturen `textures/entity/creeper/` und `CreeperGeometry` gibt es nicht mehr.
